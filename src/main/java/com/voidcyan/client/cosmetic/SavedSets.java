package com.voidcyan.client.cosmetic;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;

/**
 * My Sets: outfits you saved from what you had on, worn again in one click (and transformed into, like the sets).
 * Each one keeps everything about the look too: colors, sizes, wing flap, aura settings and so on.
 */
public final class SavedSets {
   public static final int MAX = 40;

   /** One saved outfit. The id stays the same when it's renamed (the Transform key remembers sets by it). */
   public static final class Saved {
      public final int id;
      public String name;
      public int[] outfit;
      /** Every look setting when it was saved (Cosmetics.saveLook), packed; null for sets saved before outfits kept them. */
      String look;

      Saved(int id, String name, int[] outfit, String look) {
         this.id = id;
         this.name = name;
         this.outfit = outfit;
         this.look = look;
      }

      public boolean hasLook() {
         return this.look != null;
      }
   }

   public static final List<Saved> LIST = new ArrayList<>();
   private static int nextId = 1;

   private SavedSets() {
   }

   /** Saves what you have on as a new set, or null when you have nothing on (or there are too many). */
   public static Saved saveCurrent() {
      int[] o = Outfit.current();
      if (Outfit.pieces(o) == 0 || LIST.size() >= MAX) return null;
      int n = LIST.size() + 1;
      while (byName("My Set " + n) != null) n++;
      Saved s = new Saved(nextId++, "My Set " + n, o, capture());
      LIST.add(s);
      return s;
   }

   /** Saves what you have on now over an outfit (keeps its name). False when you have nothing on. */
   public static boolean overwrite(Saved s) {
      int[] o = Outfit.current();
      if (Outfit.pieces(o) == 0) return false;
      s.outfit = o;
      s.look = capture();
      return true;
   }

   /** Puts the whole outfit on: its pieces and every setting it was saved with. */
   public static void apply(Saved s) {
      if (s.look == null) {
         Outfit.wear(s.outfit);
         return;
      }
      Properties p = new Properties();
      try {
         String text = new String(Base64.getUrlDecoder().decode(s.look), StandardCharsets.UTF_8);
         for (String line : text.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) p.setProperty(line.substring(0, eq), line.substring(eq + 1));
         }
      } catch (IllegalArgumentException e) {
         Outfit.wear(s.outfit);
         return;
      }
      Cosmetics.loadLook(p);
   }

   private static String capture() {
      Properties p = new Properties();
      Cosmetics.saveLook(p);
      StringBuilder sb = new StringBuilder();
      for (String k : new TreeSet<>(p.stringPropertyNames())) sb.append(k).append('=').append(p.getProperty(k).replace('\n', ' ')).append('\n');
      return Base64.getUrlEncoder().withoutPadding().encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
   }

   public static Saved byId(int id) {
      for (Saved s : LIST) if (s.id == id) return s;
      return null;
   }

   private static Saved byName(String name) {
      for (Saved s : LIST) if (s.name.equalsIgnoreCase(name)) return s;
      return null;
   }

   public static boolean worn(Saved s) {
      return Outfit.worn(s.outfit);
   }

   /** Puts the set on, or takes its pieces off when it's already on. */
   public static void toggle(Saved s) {
      if (worn(s)) Outfit.takeOff(s.outfit);
      else apply(s);
   }

   public static void delete(Saved s) {
      LIST.remove(s);
      Transform.forget("my:" + s.id);
   }

   /** Names: no line breaks or separators, at most 24 characters. */
   public static String clean(String name) {
      String n = name.replaceAll("[\\r\\n|]", "").strip();
      return n.length() > 24 ? n.substring(0, 24) : n;
   }

   public static void load(Properties p) {
      LIST.clear();
      nextId = 1;
      int count;
      try {
         count = Integer.parseInt(p.getProperty("cosMySets", "0").trim());
      } catch (NumberFormatException e) {
         count = 0;
      }
      for (int i = 0; i < count && LIST.size() < MAX; i++) {
         String v = p.getProperty("cosMySet." + i);
         if (v == null) continue;
         String[] parts = v.split("\\|", 3);
         if (parts.length < 3) continue;
         try {
            int id = Integer.parseInt(parts[0].trim());
            int[] o = Outfit.decode(parts[2]);
            if (o == null || byId(id) != null) continue;
            String name = clean(parts[1]);
            String look = p.getProperty("cosMySetLook." + i);
            LIST.add(new Saved(id, name.isEmpty() ? "My Set" : name, o, look == null || look.isBlank() ? null : look.trim()));
            nextId = Math.max(nextId, id + 1);
         } catch (NumberFormatException ignored) {
         }
      }
   }

   public static void save(Properties p) {
      for (String k : p.stringPropertyNames()) if (k.startsWith("cosMySet.") || k.startsWith("cosMySetLook.")) p.remove(k);
      p.setProperty("cosMySets", String.valueOf(LIST.size()));
      for (int i = 0; i < LIST.size(); i++) {
         Saved s = LIST.get(i);
         p.setProperty("cosMySet." + i, s.id + "|" + clean(s.name) + "|" + Outfit.encode(s.outfit));
         if (s.look != null) p.setProperty("cosMySetLook." + i, s.look);
      }
   }
}
