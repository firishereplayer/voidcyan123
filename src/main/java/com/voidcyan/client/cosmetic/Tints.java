package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Your own colors for a cosmetic: each item's colors are sorted into up to MAX groups (Color 1 is the one it uses
 * most), and any group can be swapped for a color you pick. Shading is kept: a darker or lighter cell of the group
 * becomes a darker or lighter cell of the new color. Only your own cosmetics are recolored (see on).
 */
public final class Tints {
   public static final int MAX = 9;
   public static final String HAT = "hat", HELMET = "helmet", CHEST = "chest", LEGS = "legs", HANDS = "hands", BOOTS = "boots", BACK = "back", WINGS = "wings", PET = "pet";

   /** Off while another player's cosmetics are drawn, and while the original colors are read. */
   public static boolean on = true;
   /** Bumped on every change: recolored copies and icons made before it are stale. */
   public static int version;

   private static final Map<String, int[]> PICKED = new HashMap<>();
   private static final Map<String, Palette> PALETTES = new HashMap<>();
   private static final Map<List<float[]>, List<float[]>> QUADS = new IdentityHashMap<>();
   private static final Map<String, int[]> PIXELS = new HashMap<>();
   private static int cacheVersion;

   /** The groups of one item: each group's main color and how much of the item it covers, and which group each color is in. */
   public record Palette(int[] main, int[] weight, Map<Integer, Integer> groupOf) {
   }

   private Tints() {
   }

   private static String key(String kind, int style) {
      return kind + "." + style;
   }

   public static boolean has(String kind, int style) {
      return PICKED.containsKey(key(kind, style));
   }

   /** The color picked for a group, or -1 (the original). */
   public static int picked(String kind, int style, int group) {
      int[] t = PICKED.get(key(kind, style));
      return t == null ? -1 : t[group];
   }

   public static void set(String kind, int style, int group, int rgb) {
      String k = key(kind, style);
      int[] t = PICKED.computeIfAbsent(k, x -> blank());
      t[group] = rgb < 0 ? -1 : rgb & 0xFFFFFF;
      boolean any = false;
      for (int v : t) any |= v >= 0;
      if (!any) PICKED.remove(k);
      changed();
   }

   public static void reset(String kind, int style) {
      PICKED.remove(key(kind, style));
      changed();
   }

   private static void changed() {
      version++;
      CosmeticTextures.forgetMeshIcons();
   }

   private static int[] blank() {
      int[] t = new int[MAX];
      java.util.Arrays.fill(t, -1);
      return t;
   }

   // ---- applying ----

   private static void fresh() {
      if (cacheVersion != version) {
         QUADS.clear();
         PIXELS.clear();
         cacheVersion = version;
      }
   }

   /** The quads in your colors (the same list when there's nothing to change). */
   static List<float[]> quads(String kind, int style, List<float[]> raw) {
      if (!on || raw == null || raw.isEmpty()) return raw;
      int[] t = PICKED.get(key(kind, style));
      if (t == null) return raw;
      fresh();
      return QUADS.computeIfAbsent(raw, r -> {
         Palette p = palette(kind, style);
         List<float[]> out = new ArrayList<>(r.size());
         for (float[] q : r) {
            float[] c = q.clone();
            int col = Float.floatToRawIntBits(q[12]);
            c[12] = Float.intBitsToFloat(col & 0xFF000000 | recolor(col & 0xFFFFFF, p, t));
            out.add(c);
         }
         return out;
      });
   }

   static ArmorParts.Part part(String kind, int style, ArmorParts.Part raw) {
      if (!on || !PICKED.containsKey(key(kind, style))) return raw;
      return new ArmorParts.Part(quads(kind, style, raw.base()), quads(kind, style, raw.pulse()));
   }

   static BackParts.Part part(String kind, int style, BackParts.Part raw) {
      if (raw == null || !on || !PICKED.containsKey(key(kind, style))) return raw;
      return new BackParts.Part(quads(kind, style, raw.quads()), quads(kind, style, raw.glow()));
   }

   /** The wing sprite in your colors (the same array when there's nothing to change). */
   static int[] wingPixels(int style, int[] raw) {
      if (!on) return raw;
      int[] t = PICKED.get(key(WINGS, style));
      if (t == null) return raw;
      fresh();
      return PIXELS.computeIfAbsent(key(WINGS, style), k -> {
         Palette p = palette(WINGS, style);
         int[] out = raw.clone();
         for (int i = 0; i < out.length; i++) if (out[i] >>> 24 != 0) out[i] = out[i] & 0xFF000000 | recolor(out[i] & 0xFFFFFF, p, t);
         return out;
      });
   }

   /** Any color in your colors, by the group of the item's closest color (for items drawn from a few colors of their own). */
   static int nearest(String kind, int style, int rgb) {
      if (!on) return rgb;
      int[] t = PICKED.get(key(kind, style));
      if (t == null) return rgb;
      Palette p = palette(kind, style);
      int best = -1, bestD = Integer.MAX_VALUE;
      for (Map.Entry<Integer, Integer> en : p.groupOf().entrySet()) {
         int c = en.getKey();
         int dr = (c >> 16 & 255) - (rgb >> 16 & 255), dg = (c >> 8 & 255) - (rgb >> 8 & 255), db = (c & 255) - (rgb & 255);
         int d = dr * dr + dg * dg + db * db;
         if (d < bestD) {
            bestD = d;
            best = en.getValue();
         }
      }
      if (best < 0 || best >= t.length || t[best] < 0) return rgb;
      return shift(rgb, p.main()[best], t[best]);
   }

   private static int recolor(int rgb, Palette p, int[] t) {
      Integer g = p.groupOf().get(rgb);
      if (g == null || g >= t.length || t[g] < 0) return rgb;
      return shift(rgb, p.main()[g], t[g]);
   }

   /** The new color, as much darker or lighter than target as rgb is than its group's main color. */
   private static int shift(int rgb, int main, int target) {
      float k = luma(rgb) / Math.max(4.0F, luma(main));
      if (k <= 1.0F) return scale(target, Math.max(0.15F, k));
      return mix(target, 0xFFFFFF, Math.min(1.0F, (k - 1.0F) * 0.7F));
   }

   private static float luma(int c) {
      return 0.299F * (c >> 16 & 255) + 0.587F * (c >> 8 & 255) + 0.114F * (c & 255);
   }

   private static int scale(int c, float k) {
      return Math.min(255, (int)((c >> 16 & 255) * k)) << 16 | Math.min(255, (int)((c >> 8 & 255) * k)) << 8 | Math.min(255, (int)((c & 255) * k));
   }

   private static int mix(int a, int b, float t) {
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   // ---- the groups ----

   public static Palette palette(String kind, int style) {
      return PALETTES.computeIfAbsent(key(kind, style), k -> build(colors(kind, style)));
   }

   /** Every color of the item with how many faces (or pixels) use it, read with your colors off. */
   private static Map<Integer, Integer> colors(String kind, int style) {
      boolean was = on;
      on = false;
      Map<Integer, Integer> count = new HashMap<>();
      try {
         List<List<float[]>> lists = new ArrayList<>();
         switch (kind) {
            case HAT -> {
               lists.add(HatParts.model(style));
               lists.add(HatParts.spin(style));
            }
            case HELMET -> {
               ArmorParts.Part p = ArmorParts.helmet(style);
               lists.add(p.base());
               lists.add(p.pulse());
               if (style == ArmorParts.WARDEN) lists.add(ArmorParts.tendril().base());
            }
            case CHEST -> {
               lists.add(ArmorParts.chestBody(style).base());
               lists.add(ArmorParts.chestBody(style).pulse());
               lists.add(ArmorParts.chestArm(style, false).base());
               lists.add(ArmorParts.chestArm(style, false).pulse());
            }
            case LEGS -> {
               lists.add(ArmorParts.legsBody(style).base());
               lists.add(ArmorParts.legsBody(style).pulse());
               lists.add(ArmorParts.leg(style).base());
               lists.add(ArmorParts.leg(style).pulse());
            }
            case HANDS -> {
               lists.add(LimbParts.hand(style, false, false));
               lists.add(LimbParts.hand(style, false, true));
            }
            case BOOTS -> lists.add(LimbParts.boot(style));
            case BACK -> {
               BackParts.Part p = BackParts.model(style);
               lists.add(p.quads());
               lists.add(p.glow());
               for (int k = 0; k < BackParts.anims(style); k++) {
                  BackParts.Part s = BackParts.anim(style, k);
                  lists.add(s.quads());
                  lists.add(s.glow());
               }
            }
            case PET -> {
               if (style >= PetParts.FIRST) {
                  PetParts.Model m = PetParts.model(style - PetParts.FIRST);
                  lists.add(m.body());
                  lists.add(m.wingL());
                  lists.add(m.wingR());
                  lists.add(m.lid());
               }
            }
            case WINGS -> {
               for (int c : CosmeticTextures.wingPixels(style)) if (c >>> 24 != 0) count.merge(c & 0xFFFFFF, 1, Integer::sum);
            }
            default -> {
            }
         }
         for (List<float[]> l : lists) {
            if (l == null) continue;
            for (float[] q : l) count.merge(Float.floatToRawIntBits(q[12]) & 0xFFFFFF, 1, Integer::sum);
         }
      } finally {
         on = was;
      }
      return count;
   }

   /** Colors of one hue go together (grays by how dark they are); the smallest groups join their closest until MAX are left. */
   private static Palette build(Map<Integer, Integer> count) {
      Map<Integer, List<Integer>> byKey = new HashMap<>();
      for (int c : count.keySet()) byKey.computeIfAbsent(bucket(c), k -> new ArrayList<>()).add(c);
      List<List<Integer>> groups = new ArrayList<>(byKey.values());
      while (groups.size() > MAX) {
         int small = 0;
         for (int i = 1; i < groups.size(); i++) if (weight(groups.get(i), count) < weight(groups.get(small), count)) small = i;
         List<Integer> g = groups.remove(small);
         int ms = main(g, count), best = 0;
         float bd = Float.MAX_VALUE;
         for (int i = 0; i < groups.size(); i++) {
            float d = dist(ms, main(groups.get(i), count));
            if (d < bd) {
               bd = d;
               best = i;
            }
         }
         groups.get(best).addAll(g);
      }
      groups.sort((x, y) -> Integer.compare(weight(y, count), weight(x, count)));
      int[] main = new int[groups.size()], weight = new int[groups.size()];
      Map<Integer, Integer> groupOf = new HashMap<>();
      for (int i = 0; i < groups.size(); i++) {
         main[i] = main(groups.get(i), count);
         weight[i] = weight(groups.get(i), count);
         for (int c : groups.get(i)) groupOf.put(c, i);
      }
      return new Palette(main, weight, groupOf);
   }

   private static int bucket(int c) {
      float[] hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
      if (hsv[1] < 0.2F || hsv[2] < 0.12F) return 100 + (hsv[2] < 0.3F ? 0 : hsv[2] < 0.7F ? 1 : 2);
      return Math.round(hsv[0] * 12.0F) % 12;
   }

   private static int weight(List<Integer> g, Map<Integer, Integer> count) {
      int w = 0;
      for (int c : g) w += count.get(c);
      return w;
   }

   /** The group's most used color. */
   private static int main(List<Integer> g, Map<Integer, Integer> count) {
      int best = g.get(0);
      for (int c : g) if (count.get(c) > count.get(best)) best = c;
      return best;
   }

   private static float dist(int a, int b) {
      int dr = (a >> 16 & 255) - (b >> 16 & 255), dg = (a >> 8 & 255) - (b >> 8 & 255), db = (a & 255) - (b & 255);
      return dr * dr + dg * dg + db * db;
   }

   // ---- config ----

   public static void load(Properties p) {
      PICKED.clear();
      for (String name : p.stringPropertyNames()) {
         if (!name.startsWith("cosTint.")) continue;
         String[] v = p.getProperty(name, "").split(",");
         int[] t = blank();
         boolean any = false;
         for (int i = 0; i < Math.min(MAX, v.length); i++) {
            try {
               t[i] = Integer.parseInt(v[i].trim());
               any |= t[i] >= 0;
            } catch (NumberFormatException ignored) {
            }
         }
         if (any) PICKED.put(name.substring("cosTint.".length()), t);
      }
      version++;
   }

   public static void save(Properties p) {
      p.stringPropertyNames().stream().filter(n -> n.startsWith("cosTint.")).toList().forEach(p::remove);
      for (Map.Entry<String, int[]> e : PICKED.entrySet()) {
         StringBuilder sb = new StringBuilder();
         for (int i = 0; i < MAX; i++) sb.append(i == 0 ? "" : ",").append(e.getValue()[i]);
         p.setProperty("cosTint." + e.getKey(), sb.toString());
      }
   }
}
