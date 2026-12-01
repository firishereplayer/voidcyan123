package com.voidcyan.client.more;

/**
 * Hand-designed block textures for every World Change theme. Each handled block is drawn from
 * scratch on a 16x16 design grid in the theme's own art style. From the original sprite only the
 * transparency (so cutout shapes like flowers keep their outline) and, for animated liquids, the
 * brightness ripple of each frame are reused. Blocks not listed here keep the theme repaint.
 */
final class WorldChangeTextures {
   private WorldChangeTextures() {
   }

   private static final int K_GRASS_TOP = 0, K_GRASS_SIDE = 1, K_GRASS_OVER = 2, K_SNOW_SIDE = 3, K_DIRT = 4, K_STONE = 5,
      K_COBBLE = 6, K_DEEP = 7, K_BRICKS = 8, K_SAND = 9, K_GRAVEL = 10, K_LOG = 11, K_LOG_TOP = 12, K_PLANKS = 13,
      K_LEAVES = 14, K_WATER = 15, K_LAVA = 16, K_ORE = 17, K_GLASS = 18, K_SNOW = 19, K_ICE = 20, K_PLANT = 21, K_FLOWER = 22,
      K_GENERIC = 23;

   private static final int DIRT_SEED = 0x5EED1;

   /** Returns the theme's own texture for this sprite, or null when the sprite has no custom design. */
   static int[] make(int theme, int[] src, int w, int h, String path, int cat, int seed) {
      int kind = kind(path, cat);
      // These themes restyle every block, not just the listed ones
      if (kind < 0 && (theme == WorldChange.CYBER || theme == WorldChange.FIRESTORM || theme == WorldChange.RAINSTORM)) kind = K_GENERIC;
      if (kind < 0 || w < 4 || h < 4 || src.length < w * h) return null;
      // The side overlay is drawn on top of the side with the same UVs, so it gets the exact same picture
      if (kind == K_GRASS_OVER) kind = K_GRASS_SIDE;
      C c = new C(theme, kind, src, w, h, path, cat, seed);
      // Cyber and Firestorm draw their own plant shapes, so every pixel of a plant sprite is painted
      boolean free = kind == K_PLANT && theme == WorldChange.CYBER
         || kind == K_LEAVES && theme == WorldChange.CYBER;
      int[] out = new int[w * h];
      int sx = Math.max(1, w / 16), sy = Math.max(1, h / 16);
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int i = y * w + x;
            if ((src[i] >>> 24) < 8 && !free) {
               out[i] = src[i];
               continue;
            }
            int col = draw(c, kind, Math.min(15, x / sx), Math.min(15, y / sy), i);
            int a = col >>> 24;
            out[i] = a == 1 ? col & 0xFFFFFF : a == 2 ? 0xFF000000 | col & 0xFFFFFF : (src[i] >>> 24) < 8 ? 0 : src[i] & 0xFF000000 | col & 0xFFFFFF;
         }
      }
      return out;
   }

   /** Cyber far-away mips lean toward the brightest pixel; small plants do not, so a meadow stays dark in the distance. */
   static boolean glowMips(String path, int cat) {
      int k = kind(path, cat);
      return k != K_PLANT && k != K_FLOWER;
   }

   private static int kind(String p, int cat) {
      int k = switch (p) {
         case "grass_block_top" -> K_GRASS_TOP;
         case "grass_block_side" -> K_GRASS_SIDE;
         case "grass_block_side_overlay" -> K_GRASS_OVER;
         case "grass_block_snow" -> K_SNOW_SIDE;
         case "dirt", "coarse_dirt", "rooted_dirt", "packed_mud", "mud" -> K_DIRT;
         case "stone", "smooth_stone", "andesite", "diorite", "granite", "tuff", "calcite", "polished_andesite", "polished_diorite",
            "polished_granite", "netherrack", "end_stone", "dripstone_block" -> K_STONE;
         case "cobblestone", "mossy_cobblestone", "cobbled_deepslate", "blackstone" -> K_COBBLE;
         case "deepslate", "deepslate_top", "polished_deepslate" -> K_DEEP;
         case "sand", "red_sand" -> K_SAND;
         case "gravel" -> K_GRAVEL;
         case "snow", "powder_snow" -> K_SNOW;
         case "ice", "packed_ice", "blue_ice" -> K_ICE;
         case "glass", "tinted_glass" -> K_GLASS;
         case "water_still", "water_flow", "water_overlay" -> K_WATER;
         case "lava_still", "lava_flow" -> K_LAVA;
         case "short_grass", "fern", "tall_grass_top", "tall_grass_bottom", "large_fern_top", "large_fern_bottom", "bush",
            "short_dry_grass", "tall_dry_grass", "dead_bush" -> K_PLANT;
         default -> -1;
      };
      if (k >= 0) return k;
      if (p.endsWith("_ore")) return K_ORE;
      if (p.endsWith("_log_top") || p.endsWith("crimson_stem_top") || p.endsWith("warped_stem_top")) return K_LOG_TOP;
      if (p.endsWith("_log") || p.endsWith("crimson_stem") || p.endsWith("warped_stem")) return K_LOG;
      if (p.endsWith("_planks")) return K_PLANKS;
      if (p.endsWith("_leaves")) return K_LEAVES;
      if (p.endsWith("bricks")) return K_BRICKS;
      if (p.endsWith("_stained_glass")) return K_GLASS;
      if (cat == WorldChange.FLOWER && !p.contains("pot") && !p.contains("leaves")) return K_FLOWER;
      return -1;
   }

   private static int draw(C c, int k, int x, int y, int i) {
      if (k == K_SNOW_SIDE) {
         int f = 3 + drip(c, x, 0, 2, 0.45f, 61);
         k = y < f ? K_SNOW : K_DIRT;
      }
      int col = switch (c.theme) {
         case WorldChange.SUNFLOWER -> sun(c, k, x, y, i);
         case WorldChange.ERROR -> err(c, k, x, y, i);
         case WorldChange.CYBER -> cyber(c, k, x, y, i);
         case WorldChange.BLUEPRINT -> bp(c, k, x, y, i);
         case WorldChange.CANDY -> candy(c, k, x, y, i);
         case WorldChange.FROST -> frost(c, k, x, y, i);
         case WorldChange.INK -> ink(c, k, x, y, i);
         case WorldChange.TERMINAL -> term(c, k, x, y, i);
         case WorldChange.GOLDEN -> gold(c, k, x, y, i);
         case WorldChange.MODERN -> modern(c, k, x, y, i);
         case WorldChange.FIRESTORM -> fire(c, k, x, y, i);
         case WorldChange.RAINSTORM -> rain(c, k, x, y, i);
         default -> c.src[i];
      };
      if ((col >>> 24) == 1 || (col >>> 24) == 2) return col;
      boolean keepPalette = c.theme == WorldChange.ERROR || c.theme == WorldChange.TERMINAL || c.theme == WorldChange.BLUEPRINT
         || c.theme == WorldChange.CYBER || c.theme == WorldChange.FIRESTORM || c.theme == WorldChange.RAINSTORM;
      boolean ground = k == K_DIRT || k == K_STONE || k == K_COBBLE || k == K_DEEP || k == K_BRICKS || k == K_SAND || k == K_GRAVEL;
      // Variants (granite, red sand, mossy cobble...) keep a hint of their own colour so they stay tellable apart
      if (ground && c.var > 0 && !keepPalette) {
         float v = c.theme == WorldChange.FIRESTORM ? (lum(col) < 0.2f ? c.var * 0.6f : 0f)
            : c.theme == WorldChange.RAINSTORM ? c.var * 0.45f : c.var;
         if (v > 0f) col = lerp(col, tintTo(col, c.avg), v);
      }
      if (k == K_GLASS && !c.path.equals("glass") && c.theme != WorldChange.ERROR) col = lerp(col, tintTo(col, c.avg), 0.65f);
      return col;
   }

   // ---------------------------------------------------------------- Sunflower Field

   private static int sun(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP -> {
            int b = bloom(c, x, y, 0.55f);
            if (b == 1) return 0xC8660E;
            if (b == 2) return 0xFFD23A;
            if (b == 3) return 0xFFFFFF;
            float t = vn(x, y, 4, c.seed) * 0.6f + vn(x, y, 8, c.seed + 3) * 0.4f;
            int col = ramp(t, 0x4A9228, 0x66B236, 0x84C744, 0xA4D856);
            if (Math.floorMod(x + y * 2, 5) == 0 && r(c, x >> 1, y, 1) > 0.5f) col = lerp(col, 0xDDF29A, 0.3f);
            if (Math.floorMod(x * 2 - y, 7) == 0 && r(c, x, y >> 1, 2) > 0.6f) col = mul(col, 0.86f);
            return col;
         }
         case K_GRASS_SIDE -> {
            int f = 4 + drip(c, x, 0, 2, 0.5f, 13);
            if (y < f) {
               int col = ramp(y / (float) (f - 1), 0xA4D856, 0x84C744, 0x5A9E30);
               if (y == 1 && rnd(x, 7, c.seed) > 0.86f) col = 0xFFD23A;
               return col;
            }
            if (y == f) return 0x4E3018;
            return sun(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            float t = vn(x, y, 4, c.seed) * 0.7f + r(c, x, y, 2) * 0.3f;
            int col = ramp(t, 0x5E3A1E, 0x7E5230, 0x9A6A3C);
            if (r(c, x, y, 3) > 0.93f) return 0xCDB596;
            if (r(c, x, y - 1, 3) > 0.93f) return 0x4E2E16;
            return col;
         }
         case K_STONE -> {
            float t = vn(x, y, 4, c.seed) * 0.6f + r(c, x, y, 2) * 0.4f;
            int col = ramp(t, 0x928470, 0xAA9C84, 0xC0B298);
            if (y % 5 == 4 && r(c, x >> 2, y, 4) > 0.35f) col = mul(col, 0.86f);
            if (vn(x, y, 4, c.seed + 9) > 0.72f) col = lerp(col, 0x7AA040, 0.7f);
            return col;
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.75f) return 0x56483A;
            int col = ramp(rnd(c.v.id, 0, c.seed + 5), 0x988A76, 0xB4A68E, 0xC8BCA2);
            if (c.v.dx < -0.6f && c.v.dy < -0.6f && c.v.f1 < 2.2f) col = lerp(col, 0xFFF4DC, 0.35f);
            if (c.v.dy < -1.3f && rnd(c.v.id, 1, c.seed) > 0.5f) col = lerp(col, 0x7AA040, 0.75f);
            if (c.v.dx > 0.8f && c.v.dy > 0.8f) col = mul(col, 0.85f);
            return col;
         }
         case K_DEEP -> {
            int m = y & 3;
            int col = m == 0 ? 0x6A5E52 : m == 3 ? 0x3E342C : 0x544840;
            return mul(col, 0.9f + 0.2f * r(c, x, y, 2));
         }
         case K_BRICKS -> {
            int b = brick(c, x, y, 8, 4);
            if (b < 0) return 0xEADAB8;
            int col = lerp(0xB85434, 0xD2703E, rnd(b, 0, c.seed));
            if (c.ly == 0) col = lerp(col, 0xFFD0A0, 0.3f);
            if (c.ly == 2) col = mul(col, 0.85f);
            return mul(col, 0.95f + 0.1f * r(c, x, y, 3));
         }
         case K_SAND -> {
            if (r(c, x, y, 2) > 0.95f) return 0xFFF4CC;
            return lerp(0xEAC874, 0xF6DC96, r(c, x, y, 1) * 0.6f + vn(x, y, 4, c.seed) * 0.4f);
         }
         case K_GRAVEL -> {
            if (vor(c, x, y, 6, 0) < 0.6f) return 0x4E4236;
            int col = ramp(rnd(c.v.id, 0, c.seed), 0x7E705E, 0xA09080, 0xC2B29C);
            if (c.v.dx < -0.3f && c.v.dy < -0.3f) col = lerp(col, 0xFFFFFF, 0.2f);
            return col;
         }
         case K_LOG -> {
            int base = wood(c, 0x9A6430), m = x & 3;
            int col = m == 0 ? mul(base, 0.68f) : m == 1 ? lerp(base, 0xF0B860, 0.25f) : base;
            col = mul(col, 0.88f + 0.24f * vn(x, y, 4, c.seed));
            if (r(c, x, y, 4) > 0.94f) col = lerp(col, 0xFFD880, 0.5f);
            return col;
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return mul(wood(c, 0x9A6430), 0.8f);
            float rr = rad(x, y);
            if (rr < 1.2f) return wood(c, 0xF4C878);
            return ((int) (rr * 1.1f) & 1) == 0 ? wood(c, 0xE8B060) : wood(c, 0xCC9240);
         }
         case K_PLANKS -> {
            int board = y >> 2, ly = y & 3, jx = joint(c, board), base = wood(c, 0xD49A4C);
            if (ly == 3 || x == jx) return mul(base, 0.55f);
            int col = mul(base, 0.86f + 0.24f * vn(x, y, 2, 16, c.seed + board));
            if (ly == 0) col = lerp(col, 0xFFE0A0, 0.18f);
            if (r(c, x, y, 5) > 0.96f) col = mul(col, 0.8f);
            return col;
         }
         case K_LEAVES -> {
            if (r(c, x, y, 3) > 0.965f) return 0xFFD23A;
            float t = vn(x, y, 4, c.seed) * 0.65f + r(c, x, y, 2) * 0.35f;
            return leaf(c, ramp(t, 0x3A8228, 0x62B236, 0x8ECB4A, 0xC8E46A));
         }
         case K_WATER -> {
            float l = c.l[i];
            int col = lerp(0x2A86B4, 0x5CBAD8, l);
            return l > 0.82f ? lerp(col, 0xFFE8A0, 0.55f) : col;
         }
         case K_LAVA -> {
            return ramp(c.l[i], 0x8A1A0A, 0xE0480E, 0xFF9A20, 0xFFE070);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? sun(c, K_DEEP, x, y, i) : sun(c, K_STONE, x, y, i));
            if (slot(c, x, y, 4, 4) >= 0) {
               int lx = c.lx, ly = c.ly;
               if ((lx == 0 || lx == 3) && (ly == 0 || ly == 3)) return base;
               if (lx == 0 || ly == 0 || lx == 3 || ly == 3) return lx + ly < 3 ? 0xFFE27A : 0xC88A1E;
               return lx == 1 && ly == 1 ? c.gemHi : c.gem;
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? 0xE0A040 : 0xFFF0C8;
         }
         case K_SNOW -> {
            if (r(c, x, y, 2) > 0.95f) return 0xFFFFFF;
            return lerp(0xF6EAD2, 0xFFF8EA, vn(x, y, 4, c.seed));
         }
         case K_ICE -> {
            if (vor(c, x, y, 3, 0) < 0.5f) return 0xE8F8FF;
            return lerp(0x9AD4E4, 0xC4E8F0, vn(x, y, 4, c.seed));
         }
         case K_PLANT -> {
            boolean e = c.edge(i);
            if (e && y < 4 && r(c, x, y, 7) > 0.6f) return 0xFFD860;
            int col = lerp(0xB8E060, 0x3E8A2A, plantT(c, y));
            return e ? mul(col, 0.8f) : col;
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (greenish(s)) return sun(c, K_PLANT, x, y, i);
            return lerp(jewel(s, 0.6f, 1f), 0xFFD040, 0.3f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- Error

   private static int err(C c, int k, int x, int y, int i) {
      boolean glitch = rnd(y, 0, c.seed + 11) > 0.84f;
      int xs = glitch ? (x + 1 + (int) (rnd(y, 1, c.seed + 11) * 5)) & 15 : x;
      int col = errBase(c, k, xs, y, i);
      if (glitch) col = cg(col) << 16 | cb(col) << 8 | cr(col);
      if (r(c, x, y, 13) > 0.988f) col = 0xFFFFFF;
      return col;
   }

   private static int errBase(C c, int k, int x, int y, int i) {
      int a = 0xF800F8, b = 0x000000, s = 8;
      switch (k) {
         case K_GRASS_TOP -> a = 0x3AFF3A;
         case K_GRASS_SIDE -> {
            if (y < 4) {
               a = 0x3AFF3A;
               s = 2;
            } else a = 0x8A4A1A;
         }
         case K_DIRT -> a = 0x8A4A1A;
         case K_COBBLE -> s = 4;
         case K_DEEP -> a = 0x6A00A0;
         case K_BRICKS -> {
            a = 0xE02020;
            s = 4;
         }
         case K_SAND -> {
            a = 0xFFE040;
            s = 4;
         }
         case K_GRAVEL -> {
            a = 0x9A9A9A;
            s = 2;
         }
         case K_LOG -> {
            return ((x >> 2) & 1) == 0 ? 0xF800F8 : 0;
         }
         case K_LOG_TOP -> {
            return ((int) cheb(x, y) & 1) == 0 ? 0xF800F8 : 0;
         }
         case K_PLANKS -> {
            return ((y >> 2) & 1) == 0 ? 0xFF8A00 : 0;
         }
         case K_LEAVES -> {
            a = 0x22CC22;
            s = 4;
         }
         case K_WATER -> {
            a = c.l[i] > 0.7f ? 0x80A0FF : 0x2040FF;
            s = 4;
         }
         case K_LAVA -> {
            a = c.l[i] > 0.7f ? 0xFFE040 : 0xFF6A00;
            s = 4;
         }
         case K_ORE -> {
            if (x >= 3 && y >= 1 && glyphOn('?', Math.floorDiv(x - 3, 2), Math.floorDiv(y - 1, 2))) {
               return lum(c.gem) < 0.25f ? 0xFFFFFF : c.gem;
            }
         }
         case K_GLASS -> {
            a = 0x00FFFF;
            s = 4;
         }
         case K_SNOW -> a = 0xFFFFFF;
         case K_ICE -> a = 0x80C0FF;
         case K_PLANT -> {
            if (c.edge(i)) return 0xF800F8;
            a = 0x22CC22;
            s = 2;
         }
         case K_FLOWER -> {
            if (c.edge(i)) return 0xF800F8;
            a = greenish(c.src[i]) ? 0x22CC22 : 0xF800F8;
            s = 2;
         }
         default -> {
         }
      }
      return ((x / s + y / s) & 1) == 0 ? a : b;
   }

   // ---------------------------------------------------------------- Cyber (glowing wireframe grid)

   /** Alpha byte 1 on a painted colour: the pixel turns fully see-through (its rgb still shows where a layer ignores alpha). */
   static final int CLEAR = 0x01000000;

   /** Alpha byte 2 on a painted colour: the pixel turns fully solid, even where the original sprite was see-through. */
   static final int SOLID = 0x02000000;

   private static final int CY_BG = 0x03070C, CY_LINE = 0x2EF2FF, CY_TRACE = 0x19C9DD, CY_PAD = 0x5FFAFF, CY_VIA = 0xBFFFFF,
      CY_MINT = 0x34FFD2, CY_PINK = 0xFF5AD8;

   /** Circuit board on the ground: '-' trace, 'o' pad ring, '@' pad hole, '*' via. Kept sparse so the block grid reads first. */
   private static final String[] CY_BOARD = {
      "................",
      "................",
      "..*----.........",
      ".......-........",
      "........-.......",
      ".........-----*.",
      "................",
      "...ooo..........",
      "...o@o------....",
      "...ooo......-...",
      ".............-..",
      ".....*.......-..",
      ".....-.......*..",
      ".....-..........",
      "......-----*....",
      "................"
   };

   /** Distance to the nearest edge of the 16 grid. */
   private static int ed(int x, int y) {
      return Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
   }

   /** The glowing outline every face gets (brighter at the corners), or -1 off it. */
   private static int rim(int x, int y, int line) {
      if (ed(x, y) != 0) return -1;
      return (x == 0 || x == 15) && (y == 0 || y == 15) ? lerp(line, 0xFFFFFF, 0.75f) : line;
   }

   /** Soft bloom just inside the outline. */
   private static int halo(int x, int y, int col, int line) {
      return ed(x, y) == 1 ? lerp(col, line, 0.13f) : col;
   }

   /** Plain blocks glow cyan; coloured ones (wool, concrete, terracotta...) in their own hue so they stay tellable apart. */
   private static int cyLine(C c) {
      return sat(c.avg) < 0.45f ? CY_LINE : hsv(hue(c.avg), 0.8f, 1f);
   }

   /** A sharp brightness step to the next pixel: the original's own detail lines. */
   private static boolean detail(C c, int i) {
      int x = i % c.w, y = i / c.w;
      float l = lum(c.src[i]);
      if (x + 1 < c.w && (c.src[i + 1] >>> 24) >= 8 && Math.abs(l - lum(c.src[i + 1])) > 0.16f) return true;
      return y + 1 < c.h && (c.src[i + c.w] >>> 24) >= 8 && Math.abs(l - lum(c.src[i + c.w])) > 0.16f;
   }

   private static boolean cyNear(int x, int y) {
      return x > 0 && CY_BOARD[y].charAt(x - 1) != '.' || x < 15 && CY_BOARD[y].charAt(x + 1) != '.'
         || y > 0 && CY_BOARD[y - 1].charAt(x) != '.' || y < 15 && CY_BOARD[y + 1].charAt(x) != '.';
   }

   /** Top pixel of a blade or petal in a cut-out sprite: the one above it is see-through. */
   private static boolean tip(C c, int i) {
      int x = i % c.w, y = i / c.w;
      return y == 0 || (c.src[(y - 1) * c.w + x] >>> 24) < 8;
   }

   /** Layout seed shared by the top and bottom half of a two-block plant, so their blades line up. */
   private static int bladeSeed(C c) {
      return c.path.replace("_top", "").replace("_bottom", "").hashCode();
   }

   /** Column of blade b (of n) at design row y; the top half of a tall plant carries on from its bottom half. */
   private static int bladeX(C c, int b, int n, int y) {
      int s = bladeSeed(c);
      float base = 1.5f + (b + 0.2f + rnd(b, 0, s) * 0.6f) * 13f / n;
      float lean = (rnd(b, 1, s) - 0.5f) * 0.45f;
      float up = 15 - y + (c.path.endsWith("_top") ? 16 : 0);
      return Math.round(base + up * lean);
   }

   private static boolean bladeLit(C c, int b, int n, int x, int y, boolean thick) {
      if (y < 0) return false;
      // How high each blade reaches; the bottom half of a tall plant is all stem
      int top = c.path.endsWith("_bottom") ? 0 : 1 + (int) (rnd(b, 2, bladeSeed(c)) * 7);
      if (y < top) return false;
      int bx = bladeX(c, b, n, y);
      return x == bx || thick && x == bx + 1 && plantT(c, y) > 0.78f;
   }

   /**
    * Our own thin blades for grass and ferns, drawn instead of the original's dense tuft: -1 off them, else the blade
    * index, with c.lx = 1 on a blade's tip pixel.
    */
   private static int blade(C c, int n, int x, int y, boolean thick) {
      for (int b = 0; b < n; b++) {
         if (!bladeLit(c, b, n, x, y, thick)) continue;
         c.lx = c.path.endsWith("_bottom") || bladeLit(c, b, n, bladeX(c, b, n, y - 1), y - 1, false) ? 0 : 1;
         return b;
      }
      return -1;
   }

   private static int cyber(C c, int k, int x, int y, int i) {
      int line = CY_LINE, bg = CY_BG;
      switch (k) {
         case K_GRASS_TOP -> {
            int e = rim(x, y, line);
            if (e >= 0) return e;
            return halo(x, y, lerp(bg, 0x061420, vn(x, y, 2, c.seed) * 0.6f), line);
         }
         case K_LEAVES -> {
            // Just the outline of each leaf block: trees become glowing wire boxes
            int glow = c.wood == 7 ? CY_PINK : greenish(c.avg) ? CY_MINT : CY_LINE;
            // Dimmer than solid blocks with bright corners, so a whole tree reads as one wireframe, not a tangle
            if (ed(x, y) == 0) return SOLID | ((x == 0 || x == 15) && (y == 0 || y == 15) ? lerp(glow, 0xFFFFFF, 0.5f) : lerp(bg, glow, 0.55f));
            if (r(c, x, y, 2) > 0.988f) return SOLID | lerp(glow, 0xFFFFFF, 0.4f);
            return CLEAR | bg;
         }
         case K_GLASS -> {
            int e = rim(x, y, line);
            return e >= 0 ? e : CLEAR | bg;
         }
         case K_PLANT -> {
            // Grass and small plants vanish: a meadow is just the clean grid
            return CLEAR | bg;
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (greenish(s)) return c.edge(i) ? lerp(bg, CY_MINT, 0.3f) : CLEAR | bg;
            int n = sat(s) < 0.18f ? 0xE8F4FF : hsv(hue(s), 0.85f, 1f);
            return c.edge(i) ? n : lerp(bg, n, 0.35f);
         }
         case K_WATER -> {
            float l = c.l[i];
            int col = lerp(0x03121A, 0x0A2A36, l);
            if ((x & 7) == 0 || (y & 7) == 0) col = lerp(col, line, 0.35f);
            return l > 0.8f ? lerp(col, 0x9FFBFF, (l - 0.8f) * 2.5f) : col;
         }
         case K_LAVA -> {
            int col = ramp(c.l[i], 0x5A0A3A, 0xFF2BD6, 0xFFB01E);
            return (x & 7) == 0 || (y & 7) == 0 ? lerp(col, 0xFFFFFF, 0.25f) : col;
         }
         case K_ORE -> {
            int base = cyber(c, c.deep ? K_DEEP : K_STONE, x, y, i);
            if (slot(c, x, y, 4, 4) >= 0) {
               boolean dark = lum(c.gem) < 0.25f;
               int g = dark ? 0x8A8AA0 : jewel(c.gem, 0.75f, 1f);
               int lx = c.lx, ly = c.ly;
               if ((lx == 1 || lx == 2) && (ly == 1 || ly == 2)) return dark ? 0xC8C8D8 : lerp(g, 0xFFFFFF, 0.55f);
               return (lx == 0 || lx == 3) && (ly == 0 || ly == 3) ? lerp(bg, g, 0.45f) : g;
            }
            return base;
         }
         case K_SNOW -> {
            int e = rim(x, y, 0xBFF6FF);
            if (e >= 0) return e;
            int col = (x & 3) == 2 && (y & 3) == 2 ? lerp(0x0C1A20, 0xBFF6FF, 0.35f) : 0x0C1A20;
            return halo(x, y, col, 0xBFF6FF);
         }
         case K_ICE -> {
            int e = rim(x, y, 0x7FE8FF);
            if (e >= 0) return e;
            int col = Math.floorMod(x + y, 6) == 0 ? lerp(0x06222E, 0x7FE8FF, 0.25f) : 0x06222E;
            return halo(x, y, col, 0x7FE8FF);
         }
         default -> {
         }
      }
      if (k == K_GENERIC) {
         line = cyLine(c);
         float l = c.l[i];
         if (c.cat == WorldChange.LIGHT) return lerp(line, 0xFFFFFF, 0.35f + 0.65f * l);
         if (c.cut) return c.edge(i) ? line : lerp(bg, line, 0.1f + 0.15f * l);
      }
      // Solid blocks: black with a glowing outline and a faint pattern of their own
      int e = rim(x, y, line);
      if (e >= 0) return e;
      int col = lerp(bg, 0x08192A, vn(x, y, 2, c.seed) * 0.6f);
      switch (k) {
         case K_DIRT, K_GRASS_SIDE -> {
            if (k == K_GRASS_SIDE && y == 2) col = lerp(bg, line, 0.28f);
            else if (r(c, x, y, 3) > 0.965f) col = lerp(bg, line, 0.16f);
         }
         case K_STONE -> {
            if (r(c, x, y, 3) > 0.975f) col = lerp(bg, line, 0.18f);
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.55f) col = lerp(bg, line, 0.18f);
         }
         case K_GRAVEL -> {
            if (vor(c, x, y, 6, 0) < 0.55f) col = lerp(bg, line, 0.16f);
         }
         case K_DEEP -> {
            if ((y & 3) == 3) col = lerp(bg, line, 0.16f);
         }
         case K_BRICKS -> {
            if (brick(c, x, y, 8, 4) < 0) col = lerp(bg, line, 0.26f);
         }
         case K_SAND -> {
            if ((x & 3) == 2 && (y & 3) == 2) col = lerp(bg, line, 0.16f);
         }
         case K_LOG -> {
            if (x % 4 == 0) col = lerp(bg, line, 0.16f);
         }
         case K_LOG_TOP -> {
            int ring = (int) cheb(x, y);
            if (ring == 0) col = lerp(line, 0xFFFFFF, 0.5f);
            else if (ring == 3) col = lerp(bg, line, 0.4f);
         }
         case K_PLANKS -> {
            if ((y & 3) == 3) col = lerp(bg, line, 0.26f);
         }
         case K_GENERIC -> col = detail(c, i) ? lerp(bg, line, 0.24f) : lerp(col, line, 0.03f * c.l[i]);
         default -> {
         }
      }
      return halo(x, y, col, line);
   }

   // ---------------------------------------------------------------- Firestorm

   /**
    * Lava brightness along a block border, from a corner (0) to the middle of a side (7): the same on every side of
    * every block, so molten ground joins up seamlessly however the game turns each block.
    */
   private static final float[] FS_EDGE = {0.5f, 0.56f, 0.62f, 0.55f, 0.46f, 0.42f, 0.48f, 0.54f};

   /**
    * How far crust reaches in from a block border, from a corner (0) to the middle of a side (7). Every side of every
    * block has the same pattern, so these become blobs sitting across the seams instead of a lava line along them.
    */
   private static final int[] FS_CRUST = {0, 0, 1, 2, 2, 1, 0, 0};

   /**
    * Molten ground: dark cooled crust plates floating on bright flowing lava. The block border is always open lava, so
    * blocks join up seamlessly. s picks the layout, cover grows the plates, cool dims the lava.
    */
   private static int molten(C c, int x, int y, int s, float cover, float cool) {
      int seed = c.seed + s;
      int e = ed(x, y), along = Math.min(x, 15 - x) <= Math.min(y, 15 - y) ? y : x, a = Math.min(along, 15 - along);
      // A few organic blobs a block from layered noise, kept off the border...
      float n = vn(x, y, 4, seed) * 0.6f + vn(x, y, 8, seed + 1) * 0.3f + vn(x, y, 16, seed + 2) * 0.1f;
      float k = (n - cover) * 14f - (e == 0 ? 9f : e == 1 ? 1.5f : e == 2 ? 0.5f : 0f);
      // ...plus the shared border blobs. k: pixels into the crust, positive inside
      k = Math.max(k, FS_CRUST[a] - e - 0.5f);
      if (k > 0f) {
         // Crust: dark rock, a dull red glow just inside its rim and the odd hot speck
         int crust = ramp(vn(x, y, 6, seed + 5) * 0.6f + r(c, x, y, 1) * 0.4f, 0x160806, 0x24100A, 0x36190E);
         if (k < 0.7f) return lerp(crust, 0x6A1806, 0.5f);
         return r(c, x, y, 4) > 0.984f ? 0xB8300A : crust;
      }
      float d = -k;
      if (d < 0.6f && e != 0) return lerp(0xD04010, 0xF4641A, d / 0.6f);
      // Open lava: hot everywhere, hottest in the middle of the pools, the border following the shared edge pattern
      float f = 0.4f + vn(x, y, 4, seed + 7) * 0.16f + vn(x, y, 8, seed + 8) * 0.1f + clamp01((d - 1.4f) / 4f) * 0.3f;
      float w = e == 0 ? 1f : e == 1 ? 0.45f : 0f;
      f += (FS_EDGE[a] - f) * w;
      return ramp(clamp01(f - cool), 0xE0480E, 0xFF8A1C, 0xFFB43A, 0xFFE07A);
   }

   /**
    * Fine magma for faces that never rotate: small crust crumbs on bright lava with no block-sized shapes, so a whole
    * floor of it reads as one field instead of a repeating tile. Tileable noise only, so it has no seams.
    */
   private static int lavaLake(C c, int x, int y) {
      int seed = c.seed + 31;
      float n = vn(x, y, 8, seed) * 0.7f + vn(x, y, 16, seed + 1) * 0.3f;
      float k = (n - 0.56f) * 12f;
      if (k > 0f) {
         int crust = ramp(vn(x, y, 8, seed + 5) * 0.5f + r(c, x, y, 1) * 0.5f, 0x160806, 0x24100A, 0x36190E);
         return k < 0.6f ? lerp(crust, 0x7A1C06, 0.5f) : crust;
      }
      float d = -k;
      if (d < 0.5f) return lerp(0xD04010, 0xF4641A, d / 0.5f);
      float f = 0.4f + vn(x, y, 8, seed + 8) * 0.2f + clamp01((d - 1f) / 3f) * 0.3f;
      return ramp(clamp01(f), 0xE0480E, 0xFF8A1C, 0xFFB43A, 0xFFE07A);
   }

   /** Scorched earth: dark ash with faint glowing cracks. */
   private static int ash(C c, int x, int y) {
      float e = vor(c, x, y, 4, 3);
      int col = lerp(0x1A100C, 0x34221A, vn(x, y, 4, c.seed) * 0.7f + r(c, x, y, 1) * 0.3f);
      if (e < 0.35f) return lerp(0xC8380A, 0x6A1406, e / 0.35f);
      if (e < 0.7f) return lerp(0x4A1006, col, (e - 0.35f) / 0.35f);
      return r(c, x, y, 2) > 0.975f ? 0xE0581A : col;
   }

   /** The original block as if lit only by a burning sky: darker, warmer and a little less saturated. */
   private static int scorch(int s, float k) {
      int d = mul(s, k);
      return lerp(d, tintTo(d, 0xB4521E), 0.3f);
   }

   /**
    * Firestorm keeps every block recognisable: the flowing lava is drawn over the ground near the player, the burning
    * sky does the rest. Water turns to lava, flowers and lights stay vivid against the dark.
    */
   private static int fire(C c, int k, int x, int y, int i) {
      int s = c.src[i];
      float l = c.l[i];
      switch (k) {
         case K_WATER -> {
            return ramp(l, 0x8A1A06, 0xE0480E, 0xFF9A20, 0xFFE070);
         }
         case K_LAVA -> {
            return ramp(l, 0xC03008, 0xFF7A18, 0xFFC040, 0xFFF0B0);
         }
         case K_LEAVES -> {
            return scorch(s, 0.34f);
         }
         case K_GRASS_TOP, K_GRASS_SIDE, K_PLANT -> {
            // Grass stays green, just dark under the fire light
            int d = mul(s, 0.46f);
            return lerp(d, tintTo(d, 0x9A5A20), 0.1f);
         }
         case K_FLOWER -> {
            if (greenish(s)) return fire(c, K_PLANT, x, y, i);
            if (sat(s) < 0.12f && lum(s) < 0.45f) return scorch(s, 0.5f);
            if (sat(s) < 0.2f) return mul(lerp(s, 0xFFF0D8, 0.25f), 0.95f);
            // Petals glow out of the dark: full colour, a touch warmer
            int v = lerp(s, hsv(hue(s), Math.max(0.7f, sat(s)), 1f), 0.45f);
            return mul(v, 0.92f);
         }
         case K_ORE -> {
            if (sat(s) > 0.28f || c.path.contains("coal") && lum(s) < 0.2f) return mul(s, c.path.contains("coal") ? 1f : 0.85f);
            return scorch(s, 0.46f);
         }
         case K_LOG, K_LOG_TOP, K_PLANKS -> {
            return scorch(s, 0.42f);
         }
         default -> {
         }
      }
      if (c.cat == WorldChange.LIGHT) return s;
      return scorch(s, 0.46f);
   }

   // ---------------------------------------------------------------- Rainstorm

   /** Soaked under a night storm: darker, cooler, a touch greyer. */
   private static int wet(int col) {
      int d = mul(col, 0.31f);
      return lerp(d, tintTo(d, 0x3A2E88), 0.36f);
   }

   /** Soaked plants keep their green, only darker and a little cooler. */
   private static int wetGreen(int col) {
      int d = mul(col, 0.36f);
      return lerp(d, tintTo(d, 0x2C4A80), 0.16f);
   }

   /** Storm light catching the brightest bits of a wet surface. */
   private static int sheen(C c, int x, int y, int i, int col) {
      float l = c.l[i];
      return l > 0.8f ? lerp(col, 0x7CA8C0, (l - 0.8f) * 0.9f) : col;
   }

   /**
    * Rainstorm keeps every block recognisable and just soaks it; the puddles, ripples and rain are drawn on top. Water
    * goes dark teal, flowers and lights stay vivid.
    */
   private static int rain(C c, int k, int x, int y, int i) {
      int s = c.src[i];
      switch (k) {
         case K_WATER -> {
            return lerp(0x0A2530, 0x1E5A68, c.l[i]);
         }
         case K_LAVA -> {
            return s;
         }
         case K_ORE -> {
            if (sat(s) > 0.28f) return mul(s, 0.8f);
         }
         case K_FLOWER -> {
            if (!greenish(s) && !(sat(s) < 0.12f && lum(s) < 0.45f)) {
               // Petals stay vivid: the brightest colour in the rainy night
               return sat(s) < 0.2f ? mul(lerp(s, 0xF4FAFC, 0.2f), 0.85f) : mul(lerp(s, hsv(hue(s), Math.max(0.75f, sat(s)), 1f), 0.4f), 0.85f);
            }
            if (greenish(s)) return wetGreen(s);
         }
         case K_GRASS_TOP, K_GRASS_SIDE, K_PLANT, K_LEAVES -> {
            if (k == K_GRASS_SIDE && !greenish(s)) return sheen(c, x, y, i, wet(s));
            return wetGreen(s);
         }
         default -> {
         }
      }
      if (c.cat == WorldChange.LIGHT) return s;
      return sheen(c, x, y, i, wet(s));
   }

   // ---------------------------------------------------------------- Blueprint

   private static final int BP_BG = 0x1B4C98, BP_MINOR = 0x2457A3, BP_MAJOR = 0x3A74C4, BP_LINE = 0xEAF2FF, BP_SOFT = 0x8DB6EA;

   private static int bp(C c, int k, int x, int y, int i) {
      int g = x == 0 || y == 0 ? BP_MAJOR : (x & 3) == 0 || (y & 3) == 0 ? BP_MINOR : BP_BG;
      switch (k) {
         case K_GRASS_TOP -> {
            int cx = x >> 2, cy = y >> 2;
            if (rnd(cx, cy, c.seed) > 0.45f) {
               int dx = x - (cx << 2) - 1, dy = y - (cy << 2) - 1;
               if (dy == 0 && (dx == 0 || dx == 2) || dy == 1 && dx == 1) return BP_LINE;
            }
            return g;
         }
         case K_GRASS_SIDE -> {
            int f = 4 + drip(c, x, 1, 2, 0.4f, 31);
            if (y < f) return Math.floorMod(x + y, 3) == 0 ? BP_SOFT : g;
            if (y == f) return BP_LINE;
            return bp(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            float p = r(c, x, y, 1);
            return p > 0.97f ? BP_LINE : p > 0.86f ? BP_SOFT : g;
         }
         case K_STONE -> {
            boolean in = x >= 2 && x <= 13 && y >= 2 && y <= 13;
            if (in && (x == 2 || x == 13 || y == 2 || y == 13)) return BP_LINE;
            if (in && x + y > 16 && Math.floorMod(x - y, 3) == 0) return BP_SOFT;
            return g;
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.7f) return BP_LINE;
            if (rnd(c.v.id, 0, c.seed) > 0.5f && Math.floorMod(x + y, 3) == 0) return BP_SOFT;
            return g;
         }
         case K_DEEP -> {
            if (y % 3 == 0) return BP_SOFT;
            if ((x == 0 || x == 15) && (y & 1) == 0) return BP_LINE;
            return g;
         }
         case K_BRICKS -> {
            return brick(c, x, y, 8, 4) < 0 ? BP_LINE : g;
         }
         case K_SAND -> {
            return Math.floorMod(x + y * 3, 5) == 0 ? BP_SOFT : g;
         }
         case K_GRAVEL -> {
            return vor(c, x, y, 6, 0) < 0.55f ? BP_SOFT : g;
         }
         case K_LOG -> {
            if (x == 1 || x == 14) return BP_LINE;
            if (x == 7 && (y & 3) != 3) return BP_SOFT;
            if ((y & 7) == 0 && (x <= 2 || x >= 13)) return BP_LINE;
            return g;
         }
         case K_LOG_TOP -> {
            float rr = rad(x, y);
            if (Math.abs(rr - 6.5f) < 0.5f || Math.abs(rr - 3.5f) < 0.45f) return BP_LINE;
            if ((x == 7 || y == 7) && ((x + y) & 1) == 0) return BP_SOFT;
            return g;
         }
         case K_PLANKS -> {
            int board = y >> 2, ly = y & 3, jx = joint(c, board);
            if (ly == 3 || x == jx) return BP_LINE;
            if (ly == 1 && (x == Math.floorMod(jx + 2, 16) || x == Math.floorMod(jx - 2, 16))) return BP_LINE;
            return g;
         }
         case K_LEAVES -> {
            vor(c, x, y, 4, 0);
            if (Math.abs(c.v.f1 - 1.8f) < 0.5f) return BP_LINE;
            return c.v.f1 < 1.2f ? BP_SOFT : g;
         }
         case K_WATER -> {
            float l = c.l[i];
            int wy = Math.floorMod(y + Math.round((float) Math.sin(x * Math.PI / 4) * 1.2f), 4);
            if (wy == 0) return l > 0.7f ? BP_LINE : BP_SOFT;
            return lerp(0x123C7E, 0x2160AE, l);
         }
         case K_LAVA -> {
            float l = c.l[i];
            if (Math.floorMod(x + y, 4) == 0) return lerp(0xFF9A70, 0xFFE0C0, l);
            return lerp(0x5A1824, 0xB03024, l);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? bp(c, K_DEEP, x, y, i) : bp(c, K_STONE, x, y, i));
            if (slot(c, x, y, 5, 5) >= 0) {
               int d = Math.abs(c.lx - 2) + Math.abs(c.ly - 2);
               if (d == 2) return BP_LINE;
               if (d < 2) return lum(c.gem) < 0.25f ? 0x202838 : c.gem;
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? BP_LINE : 0xB8D2F4;
         }
         case K_SNOW -> {
            return r(c, x, y, 1) > 0.6f ? BP_LINE : 0x6A9AD8;
         }
         case K_ICE -> {
            return vor(c, x, y, 3, 0) < 0.6f ? BP_LINE : 0x3A7ED0;
         }
         case K_PLANT, K_FLOWER -> {
            if (c.edge(i)) return BP_LINE;
            if (k == K_FLOWER && !greenish(c.src[i])) return 0xC8DCFF;
            return Math.floorMod(x + y, 3) == 0 ? BP_SOFT : 0x2A62B0;
         }
         default -> {
         }
      }
      return g;
   }

   // ---------------------------------------------------------------- Candy

   private static final int[] SPRINKLE = {0xFF4F8B, 0x4FC3FF, 0xFFE14F, 0x7CFF6B, 0xB07CFF, 0xFFFFFF};
   private static final int[] CANDY_WOOD = {0xF03A4A, 0x5FD8A8, 0x4F9BFF, 0xFF9A2E, 0xFF6FB5, 0x9A5CE0, 0xE0304A, 0xFF9AD0, 0xD03AA0,
      0x2EC8B0, 0xC8B0F0, 0x7CD860};
   private static final int[] GUM = {0xFF5A8A, 0x5AD0FF, 0xFFD24A, 0x8AE05A, 0xB07AFF, 0xFF9A4A};
   private static final int[] PASTEL = {0xEADCFF, 0xD2F0FF, 0xFFE0F0, 0xFFF2CF};

   private static int candy(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP -> {
            int sp = sprinkle(c, x, y, 0.07f);
            if (sp >= 0) return sp;
            float t = vn(x, y, 4, c.seed) * 0.7f + vn(x, y, 8, c.seed + 2) * 0.3f;
            int col = lerp(0xFF94C4, 0xFFC6DF, t);
            return t > 0.78f ? lerp(col, 0xFFFFFF, 0.35f) : col;
         }
         case K_GRASS_SIDE -> {
            int f = 3 + drip(c, x, 1, 5, 0.55f, 21);
            if (y < f) {
               if (y == 1) {
                  int sp = sprinkle(c, x, 0, 0.12f);
                  if (sp >= 0) return sp;
               }
               int col = lerp(0xFFB6D6, 0xFF8FC0, y / (float) Math.max(1, f));
               if (y == 0) col = lerp(col, 0xFFFFFF, 0.3f);
               else if ((x & 1) == 0) col = lerp(col, 0xFFFFFF, 0.18f);
               return col;
            }
            if (y == f) return 0x5A2E1C;
            return candy(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            if (y == 7) return 0xFFF2E2;
            if (y == 8) return 0xF0628E;
            float p = r(c, x, y, 1);
            if (p > 0.86f) return 0x5A301E;
            if (p < 0.07f) return 0x9C6242;
            return mul(0x7A4630, 0.94f + 0.12f * vn(x, y, 4, c.seed));
         }
         case K_STONE -> {
            int lx = x & 7, ly = y & 7, cube = (x >> 3) + (y >> 3) * 2;
            int col = PASTEL[(int) (rnd(cube, 0, c.seed) * 4) & 3];
            if (lx == 0 || ly == 0) col = lerp(col, 0xFFFFFF, 0.45f);
            else if (lx == 7 || ly == 7) col = mul(col, 0.8f);
            return r(c, x, y, 2) > 0.9f ? lerp(col, 0xFFFFFF, 0.7f) : col;
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.7f) return 0xFFF0F6;
            int col = GUM[(int) (rnd(c.v.id, 0, c.seed) * GUM.length) % GUM.length];
            col = mul(col, 0.8f + 0.25f * clamp01(1 - c.v.f1 / 3.5f));
            if (c.v.dx < -0.4f && c.v.dy < -0.4f && c.v.f1 < 1.6f) col = lerp(col, 0xFFFFFF, 0.6f);
            return col;
         }
         case K_DEEP -> {
            int lx = x & 7, ly = y & 3;
            if (lx == 0 || ly == 0) return 0x6E3A22;
            if (lx == 7 || ly == 3) return 0x2C1208;
            return 0x4A2414;
         }
         case K_BRICKS -> {
            if (brick(c, x, y, 8, 4) < 0) return 0xFFF4E4;
            return c.ly == 0 ? 0xFFB8D6 : c.ly == 2 ? 0xE8709E : 0xFF8AB8;
         }
         case K_SAND -> {
            float p = r(c, x, y, 2);
            if (p > 0.95f) return 0xFFFFFF;
            if (p > 0.93f) return SPRINKLE[(int) (r(c, x, y, 3) * 6) % 6];
            return lerp(0xE6BE7E, 0xF2D49A, r(c, x, y, 1));
         }
         case K_GRAVEL -> {
            if (vor(c, x, y, 5, 0) < 0.55f) return 0xFFFFFF;
            int col = lerp(PASTEL[c.v.id & 3], GUM[c.v.id % 6], 0.35f);
            return c.v.dx < -0.3f && c.v.dy < -0.3f ? lerp(col, 0xFFFFFF, 0.5f) : col;
         }
         case K_LOG -> {
            int col = Math.floorMod(x + y, 8) < 3 ? CANDY_WOOD[c.wood] : 0xFFF6F2;
            if (x == 0 || x == 15) col = mul(col, 0.78f);
            else if (x == 1 || x == 14) col = mul(col, 0.9f);
            else if (x == 4 || x == 5) col = lerp(col, 0xFFFFFF, 0.35f);
            return col;
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return 0xFFE2EC;
            float rr = rad(x, y);
            if (rr < 1.2f) return 0xFFFFFF;
            double a = Math.atan2(y - 7.5, x - 7.5) + rr * 0.45;
            int seg = (int) Math.floor(a / (Math.PI / 3));
            return (seg & 1) == 0 ? CANDY_WOOD[c.wood] : 0xFFF6F2;
         }
         case K_PLANKS -> {
            int ly = y & 3;
            if (ly == 3) return 0xFFF4E0;
            int col = (x & 3) == 0 ? 0xC8904E : ly == 0 ? 0xF6CA8A : 0xE8B070;
            return lerp(col, CANDY_WOOD[c.wood], 0.12f);
         }
         case K_LEAVES -> {
            float t = vn(x, y, 4, c.seed) * 0.7f + vn(x, y, 8, c.seed + 5) * 0.3f;
            int col = c.wood == 7 || !greenish(c.avg) ? lerp(0xFFB0E0, 0xFF7AC0, t) : lerp(0xFFB0E0, 0xB0D8FF, t);
            if (t > 0.7f) return lerp(col, 0xFFFFFF, 0.4f);
            return t < 0.28f ? mul(col, 0.9f) : col;
         }
         case K_WATER -> {
            float l = c.l[i];
            return l > 0.82f ? 0xFFE6F0 : lerp(0xDC4278, 0xFF86B6, l);
         }
         case K_LAVA -> {
            return ramp(c.l[i], 0x6A3010, 0xC87028, 0xF0A848, 0xFFE0A0);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? candy(c, K_DEEP, x, y, i) : candy(c, K_STONE, x, y, i));
            if (slot(c, x, y, 4, 4) >= 0) {
               int lx = c.lx, ly = c.ly;
               if ((lx == 0 || lx == 3) && (ly == 0 || ly == 3)) return base;
               int gm = lum(c.gem) < 0.25f ? 0x2A2028 : lerp(c.gem, 0xFFFFFF, 0.15f);
               if (lx == 1 && ly == 1) return lerp(gm, 0xFFFFFF, 0.65f);
               return ly == 3 || lx == 3 ? mul(gm, 0.75f) : gm;
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? 0xFF9AD4 : 0xFFD6F0;
         }
         case K_SNOW -> {
            return lerp(0xF6EADC, 0xFFFBF4, vn(x, y, 4, c.seed));
         }
         case K_ICE -> {
            if (r(c, x, y, 2) > 0.93f) return 0xFFFFFF;
            return lerp(0x7CC8FF, 0xA6DCFF, vn(x, y, 4, c.seed));
         }
         case K_PLANT -> {
            return c.edge(i) ? 0x2E9A60 : lerp(0x9AF0B0, 0x3FBF7A, plantT(c, y));
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (greenish(s)) return candy(c, K_PLANT, x, y, i);
            return lerp(jewel(s, 0.7f, 1f), 0xFFFFFF, 0.3f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- Frost

   private static int frost(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP, K_SNOW -> {
            float p = r(c, x, y, 2);
            if (p > 0.96f) return 0xFFFFFF;
            if (p > 0.93f) return 0xBDEEFF;
            float t = vn(x, y, 4, c.seed);
            return t < 0.22f ? 0xC6D6EA : lerp(0xD6E4F2, 0xF8FCFF, t);
         }
         case K_GRASS_SIDE -> {
            int f = 3 + drip(c, x, 0, 1, 0.5f, 23);
            if (y < f) return y == f - 1 ? 0xC8D8EA : frost(c, K_SNOW, x, y, i);
            if (rnd(x, 3, c.seed) > 0.5f) {
               int len = 2 + (int) (rnd(x, 4, c.seed) * 4);
               if (y < f + len) return lerp(0xE0F6FF, 0x84C8EA, (y - f) / (float) len);
            }
            return frost(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            if (r(c, x, y, 3) > 0.95f) return 0xDDF2FF;
            int col = lerp(0x3C4658, 0x56627A, vn(x, y, 4, c.seed) * 0.6f + r(c, x, y, 1) * 0.4f);
            return vor(c, x, y, 3, 5) < 0.55f ? lerp(col, 0x9AD6F0, 0.7f) : col;
         }
         case K_STONE -> {
            int b = brick(c, x, y, 8, 4);
            if (b < 0) return 0xEEF6FF;
            if (r(c, x, y, 5) > 0.93f) return 0xE2F6FF;
            int col = mul(lerp(0xB2E0F6, 0x6AB0DE, c.ly / 2f), 0.94f + 0.12f * rnd(b, 0, c.seed));
            if (c.ly == 0 && (c.lx == 0 || r(c, x, y, 4) > 0.5f)) col = lerp(col, 0xFFFFFF, 0.45f);
            return col;
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.7f) return 0x4A86BA;
            int col = lerp(0x78BCE6, 0xBCE6F8, rnd(c.v.id, 0, c.seed));
            return c.v.dx < -0.5f && c.v.dy < -0.5f && c.v.f1 < 2f ? lerp(col, 0xFFFFFF, 0.5f) : col;
         }
         case K_DEEP -> {
            if ((y & 3) == 2 && r(c, x >> 2, y, 2) > 0.75f) return 0x6AB0E0;
            return mul((y & 3) == 0 ? 0x2E5A88 : 0x1E3A5E, 0.9f + 0.2f * r(c, x, y, 1));
         }
         case K_BRICKS -> {
            int b = brick(c, x, y, 8, 4);
            if (b < 0) return 0x8CA6C0;
            return mul(c.ly == 0 ? 0xFFFFFF : c.ly == 2 ? 0xD2DEEA : 0xF0F5FA, 0.97f + 0.05f * rnd(b, 0, c.seed));
         }
         case K_SAND -> {
            float p = r(c, x, y, 2);
            if (p > 0.9f) return 0xA8C4E0;
            if (p > 0.86f) return 0xFFFFFF;
            return lerp(0xDCE6F0, 0xEEF4FA, r(c, x, y, 1));
         }
         case K_GRAVEL -> {
            if (vor(c, x, y, 6, 0) < 0.55f) return 0x5E86A8;
            int col = lerp(0x9ACCE8, 0xD6EEFA, rnd(c.v.id, 0, c.seed));
            return c.v.dx < -0.3f && c.v.dy < -0.3f ? lerp(col, 0xFFFFFF, 0.4f) : col;
         }
         case K_LOG -> {
            int base = wood(c, 0x6C7C92), m = x & 3;
            int col = m == 0 ? mul(base, 0.7f) : m == 1 ? lerp(base, 0xC8DCEC, 0.25f) : base;
            col = mul(col, 0.9f + 0.2f * vn(x, y, 2, 8, c.seed));
            return vn(x, y, 4, c.seed + 7) > 0.64f ? lerp(col, 0xEEF8FF, 0.8f) : col;
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return lerp(wood(c, 0x6C7C92), 0xEEF8FF, 0.5f);
            float rr = rad(x, y);
            if (rr < 1.2f) return wood(c, 0x8AA2B8);
            return ((int) (rr * 1.2f) & 1) == 0 ? wood(c, 0xC4D6E6) : wood(c, 0xA2B8CC);
         }
         case K_PLANKS -> {
            int board = y >> 2, ly = y & 3, jx = joint(c, board);
            if (ly == 3 || x == jx) return 0x3A4A5E;
            if (ly == 0 && rnd(x, board, c.seed + 3) > 0.25f) return 0xF2F8FF;
            return mul(wood(c, 0x8C9CB2), 0.88f + 0.2f * vn(x, y, 2, 16, c.seed + board));
         }
         case K_LEAVES -> {
            if (r(c, x, y, 3) < 0.07f) return 0x2E5E7C;
            int col = leaf(c, lerp(0x4E8CAE, 0x9CD2E6, vn(x, y, 4, c.seed)));
            return vn(x, y, 8, c.seed + 4) > 0.62f ? lerp(col, 0xF4FBFF, 0.75f) : col;
         }
         case K_WATER -> {
            float l = c.l[i];
            int col = lerp(0x1C5896, 0x4A98D6, l);
            return l > 0.82f ? lerp(col, 0xE0F6FF, 0.6f) : col;
         }
         case K_LAVA -> {
            return ramp(c.l[i], 0x0A2A5A, 0x1E78D0, 0x6AD8FF, 0xF2FFFF);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? frost(c, K_DEEP, x, y, i) : frost(c, K_STONE, x, y, i));
            if (slot(c, x, y, 5, 5) >= 0 && Math.abs(c.lx - 2) + Math.abs(c.ly - 2) * 0.75f <= 2.2f) {
               if (c.lx == 1 && c.ly == 1) return 0xFFFFFF;
               return c.lx < 2 ? c.gemHi : c.lx == 2 ? c.gem : c.gemLo;
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? 0xCFEFFF : 0xF4FCFF;
         }
         case K_ICE -> {
            if (vor(c, x, y, 3, 0) < 0.5f) return 0xE4F7FF;
            return lerp(0x6AB4E4, 0x9AD2F2, vn(x, y, 4, c.seed));
         }
         case K_PLANT -> {
            int col = lerp(0xEEF8FF, 0x4A88A8, plantT(c, y));
            return c.edge(i) ? lerp(col, 0xFFFFFF, 0.5f) : col;
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (greenish(s)) return frost(c, K_PLANT, x, y, i);
            return lerp(jewel(s, 0.5f, 1f), 0xE8F4FF, 0.35f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- Ink Sketch

   private static final int PAPER = 0xF2E8D2, INK = 0x2A2420, INK_SOFT = 0x6E6458;

   private static int wash(C c, int x, int y, int pig, int s) {
      float t = vn(x, y, 4, c.seed + s) * 0.7f + vn(x, y, 8, c.seed + s + 1) * 0.3f;
      int col = lerp(PAPER, pig, 0.32f + 0.5f * t);
      if (t > 0.56f && t < 0.6f) col = lerp(col, pig, 0.25f);
      return r(c, x, y, 50 + s) > 0.95f ? mul(col, 0.96f) : col;
   }

   private static int ink(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP -> {
            int cx = x >> 2, cy = y >> 2;
            if (rnd(cx, cy, c.seed + 9) > 0.5f) {
               int dx = x - (cx << 2) - 1, dy = y - (cy << 2) - 1;
               if (dy == 0 && (dx == 0 || dx == 2) || dy == 1 && dx == 1) return INK_SOFT;
            }
            return wash(c, x, y, 0x6EAE4E, 0);
         }
         case K_GRASS_SIDE -> {
            int f = 3 + drip(c, x, 0, 2, 0.4f, 27);
            if (y < f) return wash(c, x, y, 0x6EAE4E, 0);
            if (y == f) return r(c, x, y, 5) > 0.12f ? INK : wash(c, x, y, 0x6EAE4E, 0);
            return ink(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            return r(c, x, y, 1) > 0.9f ? INK_SOFT : wash(c, x, y, 0xA8824E, 3);
         }
         case K_STONE -> {
            if ((x == 0 || y == 0) && r(c, x, y, 4) > 0.1f) return INK_SOFT;
            if (x + y > 18 && Math.floorMod(x - y, 3) == 0) return INK_SOFT;
            return wash(c, x, y, 0x9A9890, 6);
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.7f) return INK;
            if (c.v.dy > 0.7f && Math.floorMod(x + y, 3) == 0) return INK_SOFT;
            return wash(c, x, y, 0x8E8C86, 6);
         }
         case K_DEEP -> {
            if (x + y > 16 && Math.floorMod(x - y, 3) == 0) return INK;
            if (Math.floorMod(x + y, 3) == 0) return INK_SOFT;
            return wash(c, x, y, 0x55555E, 8);
         }
         case K_BRICKS -> {
            if (brick(c, x, y, 8, 4) < 0) return r(c, x, y, 2) > 0.12f ? INK : PAPER;
            return wash(c, x, y, 0xB4583E, 10);
         }
         case K_SAND -> {
            return r(c, x, y, 1) > 0.94f ? INK_SOFT : wash(c, x, y, 0xE6CC88, 12);
         }
         case K_GRAVEL -> {
            return vor(c, x, y, 6, 0) < 0.5f ? INK_SOFT : wash(c, x, y, 0x9A948A, 14);
         }
         case K_LOG -> {
            if ((x & 3) == 1 && rnd(x, y / 3, c.seed + 2) > 0.25f) return INK;
            if (x >= 12 && ((x + y) & 1) == 0) return INK_SOFT;
            return wash(c, x, y, wood(c, 0x8A6040), 16);
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return INK;
            float rr = rad(x, y);
            if (rr % 2.2f < 0.45f && rr > 0.8f) return INK_SOFT;
            return wash(c, x, y, wood(c, 0xD8B48A), 18);
         }
         case K_PLANKS -> {
            int board = y >> 2, ly = y & 3, jx = joint(c, board);
            if (ly == 3 || x == jx) return INK;
            if (ly == 1 && r(c, x, y, 3) > 0.72f) return INK_SOFT;
            return wash(c, x, y, wood(c, 0xC89E6A), 20);
         }
         case K_LEAVES -> {
            vor(c, x, y, 4, 22);
            if (Math.abs(c.v.f1 - 1.9f) < 0.45f && c.v.dy > 0) return INK;
            return wash(c, x, y, leaf(c, 0x5E9E48), 22);
         }
         case K_WATER -> {
            float l = c.l[i];
            if (l > 0.86f) return PAPER;
            int wy = Math.floorMod(y + Math.round((float) Math.sin(x * Math.PI / 4)), 5);
            if (wy == 0 && rnd(x / 3, y, c.seed) > 0.2f) return INK_SOFT;
            return lerp(PAPER, 0x4A80C0, 0.3f + 0.5f * l);
         }
         case K_LAVA -> {
            int wx = Math.floorMod(x + Math.round((float) Math.sin(y * Math.PI / 4) * 1.5f), 6);
            return wx == 0 ? INK : lerp(0xF2A262, 0xD43C1E, c.l[i]);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? ink(c, K_DEEP, x, y, i) : ink(c, K_STONE, x, y, i));
            if (slot(c, x, y, 5, 5) >= 0) {
               int d = Math.abs(c.lx - 2) + Math.abs(c.ly - 2);
               if (d == 2) return INK;
               if (d < 2) return lerp(PAPER, lum(c.gem) < 0.25f ? 0x3A3A40 : c.gem, 0.78f);
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? INK : 0xC6D8E2;
         }
         case K_SNOW -> {
            return r(c, x, y, 1) > 0.95f ? INK_SOFT : lerp(0xF8F4EC, 0xFFFFFF, vn(x, y, 4, c.seed));
         }
         case K_ICE -> {
            return vor(c, x, y, 3, 0) < 0.45f ? INK : wash(c, x, y, 0x8CC4E4, 24);
         }
         case K_PLANT -> {
            return c.edge(i) ? INK : lerp(PAPER, 0x6EAE4E, 0.65f - 0.25f * plantT(c, y));
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (c.edge(i)) return INK;
            if (greenish(s)) return lerp(PAPER, 0x6EAE4E, 0.6f);
            return lerp(PAPER, jewel(s, 0.6f, 0.95f), 0.65f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- Retro Terminal

   private static final int T_BG = 0x020A04, T_DIM = 0x0C4A1E, T_MID = 0x1E9A44, T_HI = 0x4CFF7E, T_AMB = 0xFFB024;
   private static final String GLYPHS = "#\":.;|O=*~$+%&H/?w,";
   private static final int[][] GLYPH = {
      {0x0A, 0x1F, 0x0A, 0x0A, 0x1F, 0x0A, 0x00},
      {0x1B, 0x1B, 0x09, 0x12, 0x00, 0x00, 0x00},
      {0x00, 0x0C, 0x0C, 0x00, 0x0C, 0x0C, 0x00},
      {0x00, 0x00, 0x00, 0x00, 0x00, 0x0C, 0x0C},
      {0x00, 0x0C, 0x0C, 0x00, 0x0C, 0x04, 0x08},
      {0x04, 0x04, 0x04, 0x04, 0x04, 0x04, 0x04},
      {0x0E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E},
      {0x00, 0x00, 0x1F, 0x00, 0x1F, 0x00, 0x00},
      {0x00, 0x15, 0x0E, 0x1F, 0x0E, 0x15, 0x00},
      {0x00, 0x00, 0x08, 0x15, 0x02, 0x00, 0x00},
      {0x04, 0x0F, 0x14, 0x0E, 0x05, 0x1E, 0x04},
      {0x00, 0x04, 0x04, 0x1F, 0x04, 0x04, 0x00},
      {0x18, 0x19, 0x02, 0x04, 0x08, 0x13, 0x03},
      {0x0C, 0x12, 0x14, 0x08, 0x15, 0x12, 0x0D},
      {0x11, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11},
      {0x01, 0x02, 0x02, 0x04, 0x08, 0x08, 0x10},
      {0x0E, 0x11, 0x01, 0x02, 0x04, 0x00, 0x04},
      {0x00, 0x00, 0x11, 0x11, 0x15, 0x15, 0x0A},
      {0x00, 0x00, 0x00, 0x00, 0x0C, 0x04, 0x08}
   };

   private static boolean glyphOn(char ch, int gx, int gy) {
      int k = GLYPHS.indexOf(ch);
      if (k < 0 || gx < 0 || gy < 0 || gx > 4 || gy > 6) return false;
      return (GLYPH[k][gy] >> (4 - gx) & 1) != 0;
   }

   private static int term(C c, int k, int x, int y, int i) {
      int col = termBase(c, k, x, y, i);
      return (y & 1) == 1 ? mul(col, 0.74f) : col;
   }

   private static int termBase(C c, int k, int x, int y, int i) {
      int cell = (x >> 3) + (y >> 3) * 2;
      String chars;
      int fg = T_HI, bg = T_BG;
      boolean dither = false;
      switch (k) {
         case K_GRASS_TOP -> {
            chars = "w\"w,";
            bg = 0x031A0A;
            dither = true;
         }
         case K_GRASS_SIDE -> {
            if (y < 3) return ((x + y) & 1) == 0 ? T_MID : T_DIM;
            if (y == 3) return T_HI;
            chars = ":.:.";
            fg = T_MID;
         }
         case K_DIRT -> {
            chars = ":.:.";
            fg = T_MID;
         }
         case K_STONE -> {
            chars = "####";
            fg = T_MID;
         }
         case K_COBBLE -> {
            chars = "%#%#";
            fg = T_MID;
         }
         case K_DEEP -> {
            chars = "&&&&";
            fg = 0x188A3A;
         }
         case K_BRICKS -> chars = "HHHH";
         case K_SAND -> {
            chars = "....";
            bg = 0x041A0A;
            dither = true;
         }
         case K_GRAVEL -> {
            chars = ";,;,";
            fg = T_MID;
         }
         case K_LOG -> {
            if (x == 0 || x == 15) return T_MID;
            chars = "||||";
         }
         case K_LOG_TOP -> chars = "OOOO";
         case K_PLANKS -> {
            chars = "====";
            fg = T_MID;
         }
         case K_LEAVES -> {
            chars = "*w*w";
            dither = true;
         }
         case K_WATER -> {
            float l = c.l[i];
            chars = "~~~~";
            fg = lerp(0x1E9A80, 0x8CFFE0, l);
            bg = lerp(T_BG, 0x04261E, l);
         }
         case K_LAVA -> {
            float l = c.l[i];
            chars = "~~~~";
            fg = lerp(0xC06A10, 0xFFE070, l);
            bg = lerp(0x140600, 0x3A1A04, l);
         }
         case K_ORE -> {
            boolean gemCell = cell == Math.floorMod(c.seed, 4) || cell == Math.floorMod(c.seed >> 4, 4);
            chars = gemCell ? "$$$$" : c.deep ? "&&&&" : "####";
            fg = gemCell ? (lum(c.gem) < 0.25f ? 0xD0D0D0 : c.gem) : c.deep ? 0x188A3A : T_MID;
         }
         case K_GLASS -> {
            return T_HI;
         }
         case K_SNOW -> {
            chars = "****";
            fg = 0xE0FFE8;
         }
         case K_ICE -> {
            chars = "////";
            fg = 0x9AFFE0;
            bg = 0x041A14;
         }
         case K_PLANT -> {
            return c.edge(i) ? T_HI : T_MID;
         }
         case K_FLOWER -> {
            if (greenish(c.src[i])) return c.edge(i) ? T_HI : T_MID;
            return c.edge(i) ? 0xFFD060 : T_AMB;
         }
         default -> chars = "????";
      }
      char ch = chars.charAt(cell);
      if (glyphOn(ch, (x & 7) - 1, y & 7)) return mul(fg, 0.78f + 0.22f * rnd(cell, 0, c.seed));
      if (dither && ((x + y) & 1) == 0) return lerp(bg, fg, 0.16f);
      if (r(c, x, y, 9) > 0.95f) return lerp(bg, fg, 0.3f);
      return bg;
   }

   // ---------------------------------------------------------------- Golden

   private static final int G_SH = 0x4A2E06, G_DARK = 0x86560E, G_MID = 0xD49C1E, G_LIGHT = 0xFFD862, G_HI = 0xFFF3C2;

   private static int gold(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP -> {
            int cx = x >> 3, cy = y >> 3;
            if (rnd(cx, cy, c.seed + 4) > 0.35f) {
               int ax = (cx << 3) + 2 + (int) (rnd(cx, cy, c.seed + 5) * 3), ay = (cy << 3) + 2 + (int) (rnd(cx, cy, c.seed + 6) * 3);
               float d = Math.abs(x - ax - 1.5f) + Math.abs(y - ay - 1.5f);
               if (d <= 2.1f && d > 1.4f) return 0x6E7010;
               if (d <= 1.4f) return 0xF2E070;
            }
            if (r(c, x, y, 4) > 0.96f) return G_HI;
            return mul(lerp(0xA0AE28, 0xD8C840, vn(x, y, 4, c.seed)), 0.94f + 0.1f * rnd(y, 0, c.seed + 3));
         }
         case K_GRASS_SIDE -> {
            int f = 4 + ((x & 3) == 1 || (x & 3) == 2 ? 1 : 0);
            if (y < f - 1) return mul(lerp(0xA0AE28, 0xD8C840, vn(x, y, 4, c.seed + 1)), 0.94f + 0.1f * rnd(y, 0, c.seed + 3));
            if (y == f - 1) return 0x6E5A0C;
            int col = gold(c, K_DIRT, x, y, i);
            return y == f ? mul(col, 0.75f) : col;
         }
         case K_DIRT -> {
            float e = vor(c, x, y, 4, 0);
            if (e < 0.45f) return 0x4E3010;
            return ramp(clamp01((c.v.dx + c.v.dy) / 5f + 0.5f), 0x5E3C16, 0x8A5A24, 0xB07A34);
         }
         case K_STONE -> {
            if (x == 0 || y == 0) return G_HI;
            if (x == 15 || y == 15) return G_DARK;
            if ((x == 7 || x == 8) && (y == 7 || y == 8)) return x == 7 && y == 7 ? 0xFF8090 : 0xD01830;
            int d = (int) (Math.abs(x - 7.5f) + Math.abs(y - 7.5f));
            int col = lerp(0xC4901A, 0xE6B230, 0.3f + 0.5f * rnd(y, 0, c.seed));
            if (d % 4 == 0) return 0x8A5A10;
            return d % 4 == 1 ? lerp(col, G_LIGHT, 0.4f) : col;
         }
         case K_COBBLE -> {
            if (vor(c, x, y, 4, 0) < 0.65f) return G_SH;
            if (c.v.dx < -0.4f && c.v.dy < -0.4f && c.v.f1 < 1.6f) return G_HI;
            int col = ramp(clamp01(1 - c.v.f1 / 3.6f), G_DARK, G_MID, G_LIGHT);
            return c.v.dx > 0.9f && c.v.dy > 0.9f ? mul(col, 0.8f) : col;
         }
         case K_DEEP -> {
            int m = y & 3;
            return mul(m == 0 ? 0x9A6C26 : m == 3 ? 0x2E1C08 : 0x5E3E14, 0.92f + 0.16f * r(c, x, y, 1));
         }
         case K_BRICKS -> {
            if (brick(c, x, y, 8, 4) < 0) return 0x3A2408;
            if (c.lx == 0 && c.ly == 1) return G_LIGHT;
            return c.ly == 0 ? G_HI : c.ly == 2 ? G_DARK : G_MID;
         }
         case K_SAND -> {
            return r(c, x, y, 2) > 0.93f ? G_HI : lerp(0xE8C460, 0xF6DC86, r(c, x, y, 1));
         }
         case K_GRAVEL -> {
            if (vor(c, x, y, 6, 0) < 0.55f) return G_SH;
            return ramp(clamp01(1 - c.v.f1 / 2.6f), G_DARK, G_MID, G_LIGHT);
         }
         case K_LOG -> {
            int m = x & 3, n = y & 7;
            int col = n == 0 ? G_SH : n == 1 ? G_HI : m == 0 ? G_DARK : m == 1 ? G_LIGHT : m == 2 ? G_MID : 0xB8841A;
            return lerp(col, tintTo(col, c.avg), 0.22f);
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return lerp(G_DARK, tintTo(G_DARK, c.avg), 0.2f);
            float rr = rad(x, y);
            if (rr < 1.6f) return x == 7 && y == 7 ? 0xFF9AA8 : 0xC81830;
            return ((int) (rr * 1.1f) & 1) == 0 ? G_MID : G_LIGHT;
         }
         case K_PLANKS -> {
            int board = y >> 2, ly = y & 3, jx = joint(c, board);
            if (ly == 3 || x == jx) return G_SH;
            if (ly == 1 && (x == Math.floorMod(jx + 1, 16) || x == Math.floorMod(jx - 1, 16))) return G_HI;
            int col = mul(ly == 0 ? G_LIGHT : G_MID, 0.92f + 0.12f * vn(x, y, 2, 16, c.seed + board));
            return lerp(col, tintTo(col, c.avg), 0.2f);
         }
         case K_LEAVES -> {
            int col;
            if (r(c, x, y, 3) > 0.95f) col = G_HI;
            else if (Math.floorMod(x + y, 5) == 0) col = 0x9A6E10;
            else col = lerp(0xC0901A, 0xFFD848, vn(x, y, 4, c.seed));
            return greenish(c.avg) ? col : lerp(col, tintTo(col, c.avg), 0.5f);
         }
         case K_WATER -> {
            float l = c.l[i];
            int col = lerp(0x132868, 0x2A4CAA, l);
            if (Math.floorMod(x + y, 8) == 0) col = lerp(col, 0x5A7AD0, 0.3f);
            return l > 0.8f ? lerp(col, G_LIGHT, 0.7f) : col;
         }
         case K_LAVA -> {
            return ramp(c.l[i], 0x6A2800, 0xE07800, 0xFFC830, 0xFFF6C0);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? gold(c, K_DEEP, x, y, i) : gold(c, K_STONE, x, y, i));
            if (slot(c, x, y, 5, 5) >= 0) {
               int lx = c.lx, ly = c.ly;
               if ((lx == 0 || lx == 4) && (ly == 0 || ly == 4)) return base;
               if (lx == 0 || ly == 0 || lx == 4 || ly == 4) return lx + ly < 4 ? G_HI : G_DARK;
               if (lx + ly <= 2) return c.gemHi;
               return lx + ly >= 5 ? c.gemLo : c.gem;
            }
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? G_MID : 0xFFEFB0;
         }
         case K_SNOW -> {
            return r(c, x, y, 2) > 0.95f ? G_LIGHT : lerp(0xFFF2D8, 0xFFFAEE, vn(x, y, 4, c.seed));
         }
         case K_ICE -> {
            return vor(c, x, y, 3, 0) < 0.5f ? G_HI : lerp(0xF2D88A, 0xFFE9B0, vn(x, y, 4, c.seed));
         }
         case K_PLANT -> {
            int col = lerp(G_LIGHT, 0x8A6010, plantT(c, y));
            return c.edge(i) ? mul(col, 0.75f) : col;
         }
         case K_FLOWER -> {
            int s = c.src[i];
            return greenish(s) ? gold(c, K_PLANT, x, y, i) : jewel(s, 0.85f, 0.95f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- Modern

   private static final int[] TERRAZZO_SAND = {0xB8A890, 0xF6F2EA, 0x9A8A70, 0xD0B890};
   private static final int[] TERRAZZO_GRAY = {0x2A2A2A, 0xF0F0F0, 0x6A6A6A, 0xC8C8C8};
   private static final int[] MODERN_LEAF = {0x4E9A3A, 0x5FB045, 0x72C452};

   private static int modern(C c, int k, int x, int y, int i) {
      switch (k) {
         case K_GRASS_TOP -> {
            return mul(x < 8 ? 0x66B845 : 0x579E39, 0.97f + 0.06f * r(c, x, y, 1));
         }
         case K_GRASS_SIDE -> {
            if (y < 3) return mul(x < 8 ? 0x66B845 : 0x579E39, 0.97f + 0.06f * r(c, x, y, 1));
            if (y == 3) return 0x3A4A2C;
            return modern(c, K_DIRT, x, y, i);
         }
         case K_DIRT -> {
            return r(c, x, y, 2) > 0.94f ? 0x625B53 : mul(0x4E4842, 0.95f + 0.1f * r(c, x, y, 1));
         }
         case K_STONE -> {
            if (x == 15 || y == 15) return 0x989CA0;
            if (x == 0 || y == 0) return 0xCACED2;
            boolean hx = x == 3 || x == 12, hy = y == 3 || y == 12;
            if (hx && hy) return 0x6E7276;
            if ((x == 4 || x == 13) && hy || hx && (y == 4 || y == 13)) return 0xA4A8AC;
            if (r(c, x, y, 2) > 0.975f) return 0x8E9296;
            return mul(0xB6BABE, 0.97f + 0.06f * r(c, x, y, 1));
         }
         case K_COBBLE -> {
            int lx = x & 7, ly = y & 7;
            if (lx == 7 || ly == 7) return 0x7E8286;
            int col = mul(0xA6AAAE, 0.92f + 0.16f * rnd((x >> 3) + (y >> 3) * 2, 0, c.seed));
            if (lx == 0 || ly == 0) col = lerp(col, 0xFFFFFF, 0.15f);
            return mul(col, 0.98f + 0.04f * r(c, x, y, 1));
         }
         case K_DEEP -> {
            if (brick(c, x, y, 16, 8) < 0) return 0x2A2D31;
            return c.ly == 0 ? 0x4C5057 : mul(0x3E4248, 0.96f + 0.08f * r(c, x, y, 1));
         }
         case K_BRICKS -> {
            int b = brick(c, x, y, 16, 4);
            if (b < 0) return 0xEFECE6;
            return mul(0xC9C2B8, (0.94f + 0.12f * rnd(b, 0, c.seed)) * (0.98f + 0.04f * r(c, x, y, 1)));
         }
         case K_SAND -> {
            if (r(c, x, y, 1) > 0.9f) return TERRAZZO_SAND[(int) (r(c, x, y, 2) * 4) & 3];
            return mul(0xE4DAC6, 0.98f + 0.04f * r(c, x, y, 3));
         }
         case K_GRAVEL -> {
            if (r(c, x, y, 1) > 0.78f) return TERRAZZO_GRAY[(int) (r(c, x, y, 2) * 4) & 3];
            return mul(0xA8A8A6, 0.97f + 0.06f * r(c, x, y, 3));
         }
         case K_LOG -> {
            int col = mul(wood(c, 0xA8784A), 0.92f + 0.14f * vn(x, y, 8, 2, c.seed));
            if (x % 5 == 2) col = mul(col, 0.9f);
            return x == 0 || x == 15 ? mul(col, 0.82f) : col;
         }
         case K_LOG_TOP -> {
            if (cheb(x, y) > 6.6f) return mul(wood(c, 0xA8784A), 0.75f);
            return mul(wood(c, 0xD0A878), 0.94f + 0.08f * (float) Math.sin(rad(x, y) * 2.2f));
         }
         case K_PLANKS -> {
            int board = y >> 3, ly = y & 7, jx = board == 0 ? 11 : 4, base = wood(c, 0xC8986A);
            if (ly == 7 || x == jx) return mul(base, 0.62f);
            int col = mul(base, 0.93f + 0.12f * vn(x, y, 2, 16, c.seed + board));
            return ly == 0 ? lerp(col, 0xFFFFFF, 0.08f) : col;
         }
         case K_LEAVES -> {
            int up = (x & 3) > (y & 3) ? 1 : 0;
            return leaf(c, MODERN_LEAF[(int) (rnd((x >> 2) * 2 + up, y >> 2, c.seed) * 3) % 3]);
         }
         case K_WATER -> {
            float l = c.l[i];
            int col = lerp(0x2C9CCE, 0x5AC6EA, l);
            if ((x & 7) == 0 || (y & 7) == 0) col = mul(col, 0.93f);
            return l > 0.78f ? lerp(col, 0xEAFAFF, 0.55f) : col;
         }
         case K_LAVA -> {
            return ramp(Math.round(c.l[i] * 3) / 3f, 0xC83A10, 0xF0661A, 0xFFA030, 0xFFE070);
         }
         case K_ORE -> {
            int base = nb(c, c.deep ? modern(c, K_DEEP, x, y, i) : modern(c, K_STONE, x, y, i));
            if (slot(c, x, y, 3, 3) >= 0) return c.lx == 0 || c.ly == 0 ? c.gemHi : c.gem;
            return base;
         }
         case K_GLASS -> {
            return frame(c, i) ? 0x4A4E54 : 0xDDEFF8;
         }
         case K_SNOW -> {
            return mul(0xF4F6F8, 0.98f + 0.03f * r(c, x, y, 1));
         }
         case K_ICE -> {
            return Math.floorMod(x - y, 16) < 2 ? 0xE8F6FC : 0xC4E2F0;
         }
         case K_PLANT -> {
            int col = plantT(c, y) < 0.5f ? 0x6CC050 : 0x4E9A3A;
            return c.edge(i) ? mul(col, 0.85f) : col;
         }
         case K_FLOWER -> {
            int s = c.src[i];
            if (greenish(s)) return modern(c, K_PLANT, x, y, i);
            if (sat(s) < 0.18f) return 0xF4F4F2;
            return hsv(Math.round(hue(s) / 30f) * 30f, 0.65f, 0.95f);
         }
         default -> {
         }
      }
      return c.src[i];
   }

   // ---------------------------------------------------------------- shared shapes

   /** Small flower dots on a meadow: 0 none, 1 centre, 2 yellow petal, 3 white petal. */
   private static int bloom(C c, int x, int y, float chance) {
      int cx = x >> 3, cy = y >> 3;
      if (rnd(cx, cy, c.seed + 41) > chance) return 0;
      int ax = (cx << 3) + 2 + (int) (rnd(cx, cy, c.seed + 42) * 4), ay = (cy << 3) + 2 + (int) (rnd(cx, cy, c.seed + 43) * 4);
      int d = Math.abs(x - ax) + Math.abs(y - ay);
      if (d == 0) return 1;
      if (d == 1) return rnd(cx, cy, c.seed + 44) > 0.7f ? 3 : 2;
      return 0;
   }

   /** Two-pixel sprinkles scattered over frosting, or -1. */
   private static int sprinkle(C c, int x, int y, float dens) {
      int s = c.seed + 101;
      for (int k = 0; k < 3; k++) {
         int ax = (k == 1 ? x - 1 : x) & 15, ay = (k == 2 ? y - 1 : y) & 15;
         if (rnd(ax, ay, s) < 1 - dens) continue;
         boolean horiz = rnd(ax, ay, s + 1) > 0.5f;
         if (k == 1 && !horiz || k == 2 && horiz) continue;
         return SPRINKLE[(int) (rnd(ax, ay, s + 2) * SPRINKLE.length) % SPRINKLE.length];
      }
      return -1;
   }

   /** How many extra rows a top band hangs down in column x (2^wbits wide drips). */
   private static int drip(C c, int x, int wbits, int max, float p, int s) {
      int col = (x & 15) >> wbits;
      if (rnd(col, 0, c.seed + s) >= p) return 0;
      return 1 + (int) (rnd(col, 1, c.seed + s) * max);
   }

   private static final int[][] SLOTS = {{2, 2}, {9, 3}, {3, 9}, {10, 10}};

   /** Finds which ore gem slot covers (x, y); sets c.lx/c.ly to the local position. */
   private static int slot(C c, int x, int y, int sw, int sh) {
      int skip = Math.floorMod(c.seed >> 3, 5);
      for (int s = 0; s < SLOTS.length; s++) {
         if (s == skip) continue;
         int lx = x - SLOTS[s][0] - (int) (rnd(s, 1, c.seed) * 2), ly = y - SLOTS[s][1] - (int) (rnd(s, 2, c.seed) * 2);
         if (lx >= 0 && ly >= 0 && lx < sw && ly < sh) {
            c.lx = lx;
            c.ly = ly;
            return s;
         }
      }
      return -1;
   }

   /** Running-bond bricks: -1 on mortar, else a brick id; sets c.lx/c.ly inside the brick. */
   private static int brick(C c, int x, int y, int bw, int bh) {
      int row = y / bh, xx = Math.floorMod(x + (row & 1) * (bw / 2), 16);
      c.lx = xx % bw;
      c.ly = y % bh;
      if (c.lx == bw - 1 || c.ly == bh - 1) return -1;
      return row * 16 + xx / bw;
   }

   private static int joint(C c, int board) {
      return Math.floorMod(board * 7 + 3 + (int) (rnd(board, 0, c.seed) * 4), 16);
   }

   private static float rad(int x, int y) {
      float dx = x - 7.5f, dy = y - 7.5f;
      return (float) Math.sqrt(dx * dx + dy * dy);
   }

   private static float cheb(int x, int y) {
      return Math.max(Math.abs(x - 7.5f), Math.abs(y - 7.5f));
   }

   private static float plantT(C c, int y) {
      if (c.path.endsWith("_bottom")) return 0.5f + y / 30f;
      if (c.path.endsWith("_top")) return y / 30f;
      return y / 15f;
   }

   private static boolean frame(C c, int i) {
      int x = i % c.w, y = i / c.w;
      return x == 0 || y == 0 || x == c.w - 1 || y == c.h - 1;
   }

   /** Theme wood colour nudged toward the real wood type so oak, birch, dark oak... stay different. */
   private static int wood(C c, int base) {
      float f = Math.max(0.6f, Math.min(1.5f, lum(c.avg) / 0.45f));
      return mul(lerp(base, tintTo(base, c.avg), 0.45f), 0.5f + 0.5f * f);
   }

   private static int leaf(C c, int col) {
      return lerp(col, tintTo(col, c.avg), greenish(c.avg) ? 0.15f : 0.6f);
   }

   /** Nether ores sit in reddish rock. */
   private static int nb(C c, int base) {
      return c.nether ? lerp(base, tintTo(base, 0x8A3030), 0.55f) : base;
   }

   private static int jewel(int s, float satMin, float v) {
      float sv = sat(s);
      return hsv(hue(s), sv < 0.18f ? sv : Math.max(sv, satMin), v);
   }

   private static int woodIdx(String p) {
      if (p.contains("dark_oak")) return 5;
      if (p.contains("pale_oak")) return 10;
      if (p.contains("birch")) return 1;
      if (p.contains("spruce")) return 2;
      if (p.contains("jungle")) return 3;
      if (p.contains("acacia")) return 4;
      if (p.contains("mangrove")) return 6;
      if (p.contains("cherry")) return 7;
      if (p.contains("crimson")) return 8;
      if (p.contains("warped")) return 9;
      if (p.contains("bamboo")) return 11;
      return 0;
   }

   private static int gemOf(String p) {
      if (p.contains("coal")) return 0x2B2B30;
      if (p.contains("iron")) return 0xE2B89A;
      if (p.contains("copper")) return 0xE07A48;
      if (p.contains("gold")) return 0xFFD83A;
      if (p.contains("redstone")) return 0xFF2E2E;
      if (p.contains("lapis")) return 0x2E58E0;
      if (p.contains("diamond")) return 0x4FF0F0;
      if (p.contains("emerald")) return 0x22E06A;
      if (p.contains("quartz")) return 0xF2ECE4;
      return -1;
   }

   private static int vividAvg(int[] src, int fallback) {
      float sr = 0, sg = 0, sb = 0, n = 0;
      for (int c : src) {
         if ((c >>> 24) < 8) continue;
         float s = sat(c);
         if (s < 0.35f) continue;
         sr += cr(c) * s;
         sg += cg(c) * s;
         sb += cb(c) * s;
         n += s;
      }
      return n < 1 ? fallback : rgb(sr / n, sg / n, sb / n);
   }

   // ---------------------------------------------------------------- noise

   private static final class V {
      float f1, f2, dx, dy;
      int id;
   }

   /** Tileable cell noise with n x n cells over the 16 grid. */
   private static void vor(V v, float x, float y, int n, int s) {
      float cell = 16f / n;
      int cx = (int) Math.floor(x / cell), cy = (int) Math.floor(y / cell);
      v.f1 = v.f2 = 1e9f;
      for (int oy = -1; oy <= 1; oy++) {
         for (int ox = -1; ox <= 1; ox++) {
            int ix = cx + ox, iy = cy + oy, wx = Math.floorMod(ix, n), wy = Math.floorMod(iy, n);
            float px = (ix + 0.2f + 0.6f * rnd(wx, wy, s)) * cell, py = (iy + 0.2f + 0.6f * rnd(wx, wy, s + 17)) * cell;
            float dx = x - px, dy = y - py, d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < v.f1) {
               v.f2 = v.f1;
               v.f1 = d;
               v.id = wy * n + wx;
               v.dx = dx;
               v.dy = dy;
            } else if (d < v.f2) v.f2 = d;
         }
      }
   }

   /** Cell noise at design pixel (x, y); returns the edge distance (small = on a crack). */
   private static float vor(C c, int x, int y, int n, int s) {
      vor(c.v, x + 0.5f, y + 0.5f, n, c.seed + s);
      return c.v.f2 - c.v.f1;
   }

   /** Tileable value noise with nx x ny cells over the 16 grid. */
   private static float vn(float x, float y, int nx, int ny, int s) {
      float fx = x * nx / 16f, fy = y * ny / 16f;
      int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
      float tx = fx - ix, ty = fy - iy;
      tx = tx * tx * (3 - 2 * tx);
      ty = ty * ty * (3 - 2 * ty);
      int x0 = Math.floorMod(ix, nx), x1 = Math.floorMod(ix + 1, nx), y0 = Math.floorMod(iy, ny), y1 = Math.floorMod(iy + 1, ny);
      float a = rnd(x0, y0, s), b = rnd(x1, y0, s), cc = rnd(x0, y1, s), d = rnd(x1, y1, s);
      return a + (b - a) * tx + (cc - a) * ty + (a - b - cc + d) * tx * ty;
   }

   private static float vn(float x, float y, int n, int s) {
      return vn(x, y, n, n, s);
   }

   private static int hash(int x, int y, int s) {
      int h = x * 374761393 + y * 668265263 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      return h ^ h >>> 16;
   }

   private static float rnd(int x, int y, int s) {
      return (hash(x, y, s) & 0xFFFF) / 65535f;
   }

   private static float r(C c, int x, int y, int k) {
      return rnd(x & 15, y & 15, c.seed + k * 7919);
   }

   // ---------------------------------------------------------------- colour

   private static int cr(int c) {
      return c >> 16 & 0xFF;
   }

   private static int cg(int c) {
      return c >> 8 & 0xFF;
   }

   private static int cb(int c) {
      return c & 0xFF;
   }

   private static int c255(float v) {
      return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + 0.5f);
   }

   private static int rgb(float r, float g, float b) {
      return c255(r) << 16 | c255(g) << 8 | c255(b);
   }

   private static float clamp01(float v) {
      return v < 0 ? 0 : v > 1 ? 1 : v;
   }

   private static int lerp(int a, int b, float t) {
      t = clamp01(t);
      return rgb(cr(a) + (cr(b) - cr(a)) * t, cg(a) + (cg(b) - cg(a)) * t, cb(a) + (cb(b) - cb(a)) * t);
   }

   private static int mul(int c, float f) {
      return rgb(cr(c) * f, cg(c) * f, cb(c) * f);
   }

   private static int ramp(float t, int... cs) {
      t = clamp01(t) * (cs.length - 1);
      int k = Math.min(cs.length - 2, (int) t);
      return lerp(cs[k], cs[k + 1], t - k);
   }

   private static float lum(int c) {
      return (0.299f * cr(c) + 0.587f * cg(c) + 0.114f * cb(c)) / 255f;
   }

   private static boolean greenish(int c) {
      return cg(c) > cr(c) + 6 && cg(c) > cb(c);
   }

   /** ref's hue and saturation at col's brightness. */
   private static int tintTo(int col, int ref) {
      float f = lum(col) / Math.max(0.04f, lum(ref));
      return rgb(cr(ref) * f, cg(ref) * f, cb(ref) * f);
   }

   private static float hue(int c) {
      int r = cr(c), g = cg(c), b = cb(c), mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
      if (mx == mn) return 0;
      float d = mx - mn, h;
      if (mx == r) h = (g - b) / d;
      else if (mx == g) h = (b - r) / d + 2;
      else h = (r - g) / d + 4;
      h *= 60;
      return h < 0 ? h + 360 : h;
   }

   private static float sat(int c) {
      int mx = Math.max(cr(c), Math.max(cg(c), cb(c))), mn = Math.min(cr(c), Math.min(cg(c), cb(c)));
      return mx == 0 ? 0 : (mx - mn) / (float) mx;
   }

   private static int hsv(float h, float s, float v) {
      h = ((h % 360) + 360) % 360 / 60f;
      int k = (int) h;
      float f = h - k, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
      float rr = v, gg = p, bb = q;
      switch (k) {
         case 0 -> {
            rr = v;
            gg = t;
            bb = p;
         }
         case 1 -> {
            rr = q;
            gg = v;
            bb = p;
         }
         case 2 -> {
            rr = p;
            gg = v;
            bb = t;
         }
         case 3 -> {
            rr = p;
            gg = q;
            bb = v;
         }
         case 4 -> {
            rr = t;
            gg = p;
            bb = v;
         }
         default -> {
         }
      }
      return rgb(rr * 255, gg * 255, bb * 255);
   }

   // ---------------------------------------------------------------- per-sprite context

   private static final class C {
      final int theme, kind, w, h, seed, wood, avg, gem, gemHi, gemLo, cat;
      final String path;
      final int[] src;
      final float[] l;
      final float var;
      final boolean deep, nether, cut;
      final V v = new V();
      int lx, ly;

      C(int theme, int kind, int[] src, int w, int h, String path, int cat, int seed) {
         this.theme = theme;
         this.cat = cat;
         this.kind = kind;
         this.src = src;
         this.w = w;
         this.h = h;
         this.path = path;
         // The grass side, its overlay, the snowy side and plain dirt share one seed so they line up
         this.seed = kind == K_GRASS_SIDE || kind == K_SNOW_SIDE || path.equals("dirt") ? DIRT_SEED : seed;
         l = new float[w * h];
         float mn = 1, mx = 0, sr = 0, sg = 0, sb = 0;
         int n = 0;
         boolean holes = false;
         for (int i = 0; i < l.length; i++) {
            int c = src[i];
            if ((c >>> 24) < 8) {
               holes = true;
               continue;
            }
            float v = lum(c);
            l[i] = v;
            mn = Math.min(mn, v);
            mx = Math.max(mx, v);
            sr += cr(c);
            sg += cg(c);
            sb += cb(c);
            n++;
         }
         float span = Math.max(0.04f, mx - mn);
         for (int i = 0; i < l.length; i++) l[i] = clamp01((l[i] - mn) / span);
         avg = n == 0 ? 0x808080 : rgb(sr / n, sg / n, sb / n);
         cut = holes;
         wood = woodIdx(path);
         deep = path.startsWith("deepslate_");
         nether = path.startsWith("nether_");
         var = switch (path) {
            case "stone", "smooth_stone", "smooth_stone_slab_side", "cobblestone", "deepslate", "deepslate_top", "stone_bricks", "bricks", "sand", "gravel", "dirt",
               "grass_block_side", "grass_block_side_overlay", "grass_block_snow" -> 0f;
            default -> 0.35f;
         };
         int g = gemOf(path);
         if (g < 0) g = vividAvg(src, avg);
         gem = g;
         boolean dark = lum(g) < 0.25f;
         gemHi = dark ? 0x8A8A96 : lerp(g, 0xFFFFFF, 0.45f);
         gemLo = dark ? 0x141418 : mul(g, 0.6f);
      }

      /** True when a neighbouring pixel inside the sprite is see-through (outline of a cutout). */
      boolean edge(int i) {
         int x = i % w, y = i / w;
         return hole(x - 1, y) || hole(x + 1, y) || hole(x, y - 1) || hole(x, y + 1);
      }

      private boolean hole(int x, int y) {
         return x >= 0 && y >= 0 && x < w && y < h && (src[y * w + x] >>> 24) < 8;
      }
   }
}
