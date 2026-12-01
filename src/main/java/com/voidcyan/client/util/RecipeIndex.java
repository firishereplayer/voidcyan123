package com.voidcyan.client.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;

/**
 * Recipe lookup that reads vanilla recipe JSONs straight out of the game jar (works on any server,
 * unlike the recipe book which only knows unlocked recipes).
 */
public final class RecipeIndex {
   /**
    * One recipe. For a shaped crafting recipe, slots is its pattern row by row (width x height, an empty list for a gap);
    * otherwise it is the ingredients in order. xp and time (ticks) are only set for cooking.
    */
   public record Recipe(String type, String result, int count, List<List<String>> slots, int width, int height, float xp, int time) {
      public boolean shaped() {
         return this.width > 0;
      }
   }

   private static List<Recipe> all;
   private static Map<String, List<Recipe>> byResult;
   private static final Map<String, List<Item>> TAGS = new HashMap<>();

   private RecipeIndex() {
   }

   private static synchronized List<Recipe> all() {
      if (all != null) return all;
      List<Recipe> out = new ArrayList<>();
      try {
         Path root = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getRootPaths().get(0);
         Path dir = root.resolve("data/minecraft/recipe");
         if (!Files.isDirectory(dir)) dir = root.resolve("data/minecraft/recipes");
         try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
               if (!f.toString().endsWith(".json")) continue;
               try {
                  Recipe r = parse(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
                  if (r != null) out.add(r);
               } catch (Exception ignored) {
               }
            }
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not read recipes: " + e);
      }

      // Crafting first, then the furnaces, smithing and the stonecutter, each sorted by result so pages read in order
      out.sort((p, q) -> {
         int c = Integer.compare(order(p.type()), order(q.type()));
         return c != 0 ? c : p.result().compareTo(q.result());
      });
      Map<String, List<Recipe>> idx = new HashMap<>();
      for (Recipe r : out) idx.computeIfAbsent(r.result(), k -> new ArrayList<>()).add(r);
      byResult = idx;
      all = out;
      return out;
   }

   private static int order(String type) {
      return switch (type) {
         case "crafting_shaped", "crafting_shapeless", "crafting_transmute" -> 0;
         case "smelting" -> 1;
         case "blasting" -> 2;
         case "smoking" -> 3;
         case "campfire_cooking" -> 4;
         case "smithing_transform" -> 5;
         default -> 6;
      };
   }

   private static String resultId(JsonElement e) {
      if (e == null) return null;
      if (e.isJsonPrimitive()) return e.getAsString();
      JsonObject o = e.getAsJsonObject();
      if (o.has("id")) return o.get("id").getAsString();
      if (o.has("item")) return o.get("item").getAsString();
      return null;
   }

   private static List<String> alternatives(JsonElement e) {
      List<String> out = new ArrayList<>();
      if (e == null || e.isJsonNull()) return out;
      if (e.isJsonPrimitive()) {
         out.add(e.getAsString());
      } else if (e.isJsonArray()) {
         for (JsonElement x : e.getAsJsonArray()) out.addAll(alternatives(x));
      } else if (e.isJsonObject()) {
         JsonObject o = e.getAsJsonObject();
         if (o.has("item")) out.add(o.get("item").getAsString());
         else if (o.has("tag")) out.add("#" + o.get("tag").getAsString());
      }

      return out;
   }

   private static Recipe parse(JsonObject o) {
      String type = o.has("type") ? o.get("type").getAsString().replace("minecraft:", "") : "";
      List<List<String>> slots = new ArrayList<>();
      int width = 0, height = 0, time = 0;
      float xp = 0.0F;
      switch (type) {
         case "crafting_shaped" -> {
            JsonObject key = o.getAsJsonObject("key");
            List<String> rows = new ArrayList<>();
            for (JsonElement row : o.getAsJsonArray("pattern")) rows.add(row.getAsString());
            height = rows.size();
            for (String r : rows) width = Math.max(width, r.length());
            for (String r : rows) {
               for (int c = 0; c < width; c++) {
                  String ch = c < r.length() ? String.valueOf(r.charAt(c)) : " ";
                  slots.add(!" ".equals(ch) && key.has(ch) ? alternatives(key.get(ch)) : new ArrayList<>());
               }
            }
         }
         case "crafting_shapeless" -> {
            for (JsonElement e : o.getAsJsonArray("ingredients")) slots.add(alternatives(e));
         }
         case "crafting_transmute" -> {
            slots.add(alternatives(o.get("input")));
            slots.add(alternatives(o.get("material")));
         }
         case "smelting", "blasting", "smoking", "campfire_cooking" -> {
            slots.add(alternatives(o.get("ingredient")));
            if (o.has("experience")) xp = o.get("experience").getAsFloat();
            time = o.has("cookingtime") ? o.get("cookingtime").getAsInt() : switch (type) {
               case "smelting" -> 200;
               case "campfire_cooking" -> 600;
               default -> 100;
            };
         }
         case "stonecutting" -> slots.add(alternatives(o.get("ingredient")));
         case "smithing_transform" -> {
            slots.add(alternatives(o.get("template")));
            slots.add(alternatives(o.get("base")));
            slots.add(alternatives(o.get("addition")));
         }
         default -> {
            return null;
         }
      }

      String res = resultId(o.get("result"));
      int count = 1;
      if (o.has("result") && o.get("result").isJsonObject() && o.getAsJsonObject("result").has("count")) count = o.getAsJsonObject("result").get("count").getAsInt();
      if (res == null || slots.stream().allMatch(List::isEmpty)) return null;
      return new Recipe(type, res.replace("minecraft:", ""), count, slots, width, height, xp, time);
   }

   /** Every item an ingredient slot accepts, tags expanded (cached; empty for a gap). */
   public static List<Item> items(List<String> alts) {
      if (alts.isEmpty()) return List.of();
      if (alts.size() == 1 && !alts.get(0).startsWith("#")) {
         Item it = Registries.ITEM.get(Identifier.of(alts.get(0)));
         return it == null || it == Items.AIR ? List.of() : List.of(it);
      }
      String key = String.join("|", alts);
      List<Item> got = TAGS.get(key);
      if (got != null && !got.isEmpty()) return got;
      Set<Item> out = new LinkedHashSet<>();
      for (String a : alts) {
         if (a.startsWith("#")) {
            var tag = Registries.ITEM.getOptional(TagKey.of(RegistryKeys.ITEM, Identifier.of(a.substring(1))));
            if (tag.isPresent()) for (RegistryEntry<Item> e : tag.get()) out.add(e.value());
         } else {
            Item it = Registries.ITEM.get(Identifier.of(a));
            if (it != null && it != Items.AIR) out.add(it);
         }
      }
      List<Item> list = List.copyOf(out);
      // Tags load when you join a world: don't cache an empty answer from the title screen
      if (!list.isEmpty()) TAGS.put(key, list);
      return list;
   }

   /** A readable name for a slot that takes several items: its tag ("any planks"), or how many it takes. */
   public static String slotLabel(List<String> alts) {
      if (alts.size() == 1 && alts.get(0).startsWith("#")) {
         String p = Identifier.of(alts.get(0).substring(1)).getPath();
         return "Any " + p.replace('_', ' ').replace('/', ' ');
      }
      return "Any of " + items(alts).size();
   }

   /** Resolves one ingredient slot to a displayable item (first alternative; tags use their first member). */
   public static Item firstItem(List<String> alts) {
      List<Item> it = items(alts);
      return it.isEmpty() ? Items.AIR : it.get(0);
   }

   public static List<Recipe> making(Item item) {
      all();
      return byResult.getOrDefault(Registries.ITEM.getId(item).getPath(), List.of());
   }

   /** Whether anything makes this item. */
   public static boolean craftable(Item item) {
      return !making(item).isEmpty();
   }

   public static List<Recipe> using(Item item) {
      List<Recipe> out = new ArrayList<>();
      Set<Recipe> seen = new HashSet<>();
      for (Recipe r : all()) {
         for (List<String> s : r.slots()) {
            if (!s.isEmpty() && items(s).contains(item) && seen.add(r)) {
               out.add(r);
               break;
            }
         }
      }

      return out;
   }

   public static String typeLabel(String type) {
      return switch (type) {
         case "crafting_shaped", "crafting_shapeless", "crafting_transmute" -> "Crafting";
         case "smelting" -> "Furnace";
         case "blasting" -> "Blast Furnace";
         case "smoking" -> "Smoker";
         case "campfire_cooking" -> "Campfire";
         case "stonecutting" -> "Stonecutter";
         case "smithing_transform" -> "Smithing";
         default -> type;
      };
   }

   /** The block you make this recipe at, for its icon. */
   public static Item station(String type) {
      return switch (type) {
         case "smelting" -> Items.FURNACE;
         case "blasting" -> Items.BLAST_FURNACE;
         case "smoking" -> Items.SMOKER;
         case "campfire_cooking" -> Items.CAMPFIRE;
         case "stonecutting" -> Items.STONECUTTER;
         case "smithing_transform" -> Items.SMITHING_TABLE;
         default -> Items.CRAFTING_TABLE;
      };
   }
}
