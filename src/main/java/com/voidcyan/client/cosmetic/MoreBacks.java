package com.voidcyan.client.cosmetic;

/**
 * The second batch of back items (see BackParts, which hands styles from BackParts.MORE on to here), plus things worn
 * at the neck and the waist. One of each design: colors are changed with the color picker (see Tints).
 * Body space as in BackParts: pixels, y down from the neck (0) to the waist (12), the back is z = 2, the front z = -2.
 * Some items have moving parts (up to two), each with its own animation flags and pivot.
 */
final class MoreBacks {
   static final String[] NAMES = {"Bunny Pack", "Teddy Pack", "Ice Cream Pack", "Gift Box", "Lantern", "Skateboard", "Kite Shield", "Round Shield",
      "Crystal Shield", "Lava Shield", "Glitch Screen", "Storm Staff", "Balloon", "Bow Tie", "Tie", "Pickaxe Necklace", "Heart Locket", "Moon Belt",
      "Karate Belt", "Gem Belt", "Swim Ring", "Fox Tail", "Dino Tail", "Galaxy Tail"};
   private static final int BUNNY = 0, TEDDY = 1, ICE_CREAM = 2, GIFT = 3, LANTERN = 4, SKATE = 5, KITE = 6, ROUND = 7, CRYSTAL = 8, LAVA = 9, GLITCH = 10,
      STAFF = 11, BALLOON = 12, BOW_TIE = 13, TIE = 14, PICK_NECKLACE = 15, LOCKET = 16, MOON_BELT = 17, KARATE = 18, GEM_BELT = 19, SWIM_RING = 20,
      FOX_TAIL = 21, DINO_TAIL = 22, GALAXY_TAIL = 23;
   /** Animation flags of a moving part. */
   static final int SPIN_Z = 1, SPIN_Y = 2, BOB = 4, PULSE = 8, FLICKER = 16, SWAY = 32, GLITCHY = 64;

   private MoreBacks() {
   }

   /** Worn on the front or all around (neck and belt items): pushed out over a chestplate instead of back over a cape. */
   static boolean front(int i) {
      return i >= BOW_TIE && i <= SWIM_RING;
   }

   static String slot(int i) {
      if (i >= BOW_TIE && i <= LOCKET) return "Neck";
      if (i >= MOON_BELT && i <= SWIM_RING) return "Belt";
      if (i >= FOX_TAIL) return "Tail";
      return "Back";
   }

   static int anims(int i) {
      return switch (i) {
         case STAFF -> 2;
         case LANTERN, CRYSTAL, LAVA, GLITCH, BALLOON, LOCKET, MOON_BELT, GEM_BELT, FOX_TAIL, DINO_TAIL, GALAXY_TAIL -> 1;
         default -> 0;
      };
   }

   static int flags(int i, int k) {
      return switch (i) {
         case LANTERN -> FLICKER;
         case CRYSTAL, LAVA, LOCKET, MOON_BELT, GEM_BELT -> PULSE;
         case GLITCH -> FLICKER | GLITCHY;
         case STAFF -> k == 0 ? PULSE : SPIN_Y | FLICKER;
         case BALLOON -> BOB;
         case GALAXY_TAIL -> SWAY | PULSE;
         default -> SWAY;
      };
   }

   /** The point a part turns around, in pixels. */
   static float[] pivot(int i, int k) {
      return switch (i) {
         case STAFF -> new float[]{-5.5F, -10.5F, 4.5F};
         case BALLOON -> new float[]{-3.0F, 1.0F, 3.0F};
         case FOX_TAIL, DINO_TAIL, GALAXY_TAIL -> new float[]{0.0F, 10.0F, 2.5F};
         default -> new float[]{0.0F, 6.0F, 3.0F};
      };
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 3, y * 7, z - 5) < chance ? b : a;
   }

   /** The parts that stay still. */
   static void build(int i, Voxels v) {
      switch (i) {
         case BUNNY -> {
            // A plush bunny on your back: a soft body, long ears over the shoulders, stitched X eyes and a little nose
            straps(v, 0xFF2A2A2E);
            v.box(-3, 1, 2, 3, 10, 5, (x, y, z, t) -> {
               if (z == 4 && y == 4 && (x == -2 || x == 1)) return 0xFFF0F0F0;
               if (z == 4 && y == 5 && (x == -1 || x == 0)) return 0xFFF08AB0;
               if (z == 4 && y == 7 && x >= -1 && x <= 0) return 0xFFF0F0F0;
               return pick(x, y, z, 0xFF1E1E22, 0xFF26262A, 0.3F);
            });
            for (int x : new int[]{-3, 2}) v.box(x, -5, 3, x + 1, 1, 4, (xx, y, z, t) -> y > -4 && y < 0 ? 0xFFF08AB0 : 0xFF1E1E22);
            v.box(-1, 10, 3, 1, 11, 5, c(0xFFF0F0F0));
         }
         case TEDDY -> {
            // A teddy bear head pack: round ears, a pale muzzle and button eyes
            straps(v, 0xFF5A3A22);
            v.ellipsoid(0.0F, 5.5F, 3.6F, 3.4F, 3.6F, 1.8F, (x, y, z, t) -> {
               if (z >= 4 && y == 4 && (x == -2 || x == 1)) return 0xFF141414;
               if (z >= 4 && y >= 6 && y <= 7 && x >= -1 && x <= 0) return y == 6 ? 0xFF2A1A12 : 0xFFE8CCA0;
               return pick(x, y, z, 0xFFA8743E, 0xFF986836, 0.35F);
            });
            for (int x : new int[]{-3, 2}) v.box(x, 1, 3, x + 1, 3, 5, (xx, y, z, t) -> z == 4 ? 0xFFE8CCA0 : 0xFF986836);
         }
         case ICE_CREAM -> {
            // An ice cream cone pack: a waffle cone with three scoops and a cherry on top
            straps(v, 0xFFE8A0C0);
            v.frustum(0.0F, 3.5F, 12.0F, 5.0F, 0.6F, 2.6F, (x, y, z, t) -> Math.floorMod(x + y, 2) == 0 ? 0xFFD8A060 : 0xFFC08848);
            int[] scoops = {0xFFFFB0D0, 0xFFF4EAD0, 0xFF7A4A2A};
            for (int k = 0; k < 3; k++) {
               int col = scoops[k];
               v.ellipsoid(0.0F, 4.0F - k * 2.6F, 3.5F, 2.8F - k * 0.3F, 1.7F, 2.2F, (x, y, z, t) -> Voxels.hash(x, y, z) < 0.12F ? 0xFF6AD8FF : col);
            }
            v.set(0, -4, 3, 0xFFE0202A);
            v.set(0, -5, 3, 0xFF3A7A2A);
         }
         case GIFT -> {
            // A wrapped gift box with a ribbon cross and a big bow
            straps(v, 0xFFD0202A);
            v.box(-3, 1, 2, 3, 9, 6, (x, y, z, t) -> x == 0 || x == -1 || y == 5 ? 0xFFF4D040 : pick(x, y, z, 0xFFD0202A, 0xFFC01A24, 0.3F));
            for (int s : new int[]{-1, 1}) v.tube(new float[][]{{0.0F, 0.5F, 4.0F, 0.6F}, {s * 2.0F, -1.0F, 4.0F, 0.9F}, {s * 0.8F, 0.0F, 4.0F, 0.6F}}, c(0xFFF4D040));
         }
         case LANTERN -> {
            // A lantern hanging off a hook over the shoulder; its flame flickers (the moving part)
            v.tube(new float[][]{{-3.0F, -1.0F, 2.5F, 0.45F}, {-3.0F, -2.5F, 4.0F, 0.45F}, {-3.0F, -1.5F, 5.5F, 0.45F}, {-3.0F, 1.0F, 5.5F, 0.4F}}, c(0xFF3A3A40));
            v.box(-5, 1, 4, -1, 2, 8, c(0xFF2A2A30));
            v.box(-5, 7, 4, -1, 8, 8, c(0xFF2A2A30));
            for (int[] p : new int[][]{{-5, 4}, {-2, 4}, {-5, 7}, {-2, 7}}) v.box(p[0], 2, p[1], p[0] + 1, 7, p[1] + 1, c(0xFF2A2A30));
         }
         case SKATE -> {
            // A skateboard strapped flat to the back: grip tape facing out, kicked-up ends and four wheels
            v.box(-2, -2, 3, 2, 14, 4, (x, y, z, t) -> y == -2 || y == 13 ? 0xFFE04A2A : Math.floorMod(y, 5) == 0 ? 0xFF3A3A44 : 0xFF1E1E24);
            v.box(-2, -3, 4, 2, -2, 5, c(0xFFE04A2A));
            v.box(-2, 14, 4, 2, 15, 5, c(0xFFE04A2A));
            for (int y : new int[]{0, 11}) for (int x : new int[]{-3, 2}) v.box(x, y, 4, x + 1, y + 2, 6, c(0xFFF4F0E0));
            v.box(-3, 5, 2, 3, 6, 3, c(0xFF2A2A2E));
         }
         case KITE -> {
            // A kite shield: pointed at the bottom, a steel rim and a cross on the face
            v.box(-4, 0, 3, 4, 12, 4, (x, y, z, t) -> {
               float half = y < 6 ? 4.0F : 4.0F - (y - 5) * 0.6F;
               if (Math.abs(x + 0.5F) > half) return 0;
               boolean rim = Math.abs(x + 0.5F) > half - 1.0F || y == 0;
               if (rim) return 0xFFB8BEC8;
               if (x == -1 || x == 0 || y == 4) return 0xFFF0E8D0;
               return pick(x, y, z, 0xFF2A4A9A, 0xFF24408A, 0.3F);
            });
            v.box(-1, 3, 2, 1, 6, 3, c(0xFF4A3020));
         }
         case ROUND -> {
            // A round wooden shield with iron bands and a domed boss
            v.box(-6, -1, 3, 6, 11, 4, (x, y, z, t) -> {
               float dx = x + 0.5F, dy = y - 4.5F, d = dx * dx + dy * dy;
               if (d > 36.0F) return 0;
               if (d > 26.0F) return 0xFF8A8E96;
               return Math.floorMod(x, 3) == 0 ? 0xFF7A5230 : pick(x, y, z, 0xFF9A6A3E, 0xFF8A5E36, 0.3F);
            });
            v.ellipsoid(-0.5F, 4.5F, 4.4F, 1.6F, 1.6F, 1.0F, c(0xFFB8BEC8));
         }
         case CRYSTAL -> {
            // A crystal shield: a dark frame holding glowing crystals (the moving part pulses)
            v.box(-4, 0, 3, 4, 12, 4, (x, y, z, t) -> {
               float half = y < 7 ? 4.0F : 4.0F - (y - 6) * 0.7F;
               if (Math.abs(x + 0.5F) > half) return 0;
               return Math.abs(x + 0.5F) > half - 1.0F || y == 0 ? 0xFF2A2440 : pick(x, y, z, 0xFF3A3260, 0xFF2E2850, 0.3F);
            });
         }
         case LAVA -> {
            // A lava shield: black obsidian, molten cracks glowing through (the moving part pulses)
            v.box(-5, 0, 3, 5, 11, 4, (x, y, z, t) -> {
               float half = 5.0F - Math.max(0, y - 6) * 0.8F;
               if (Math.abs(x + 0.5F) > half) return 0;
               return pick(x, y, z, 0xFF1A1418, 0xFF241A1E, 0.4F);
            });
         }
         case GLITCH -> {
            // A screen on the back in a dark bezel, showing a glitching face (the moving part flickers and jumps)
            straps(v, 0xFF1A1A1E);
            v.box(-4, 1, 2, 4, 10, 4, (x, y, z, t) -> pick(x, y, z, 0xFF1A1A20, 0xFF222228, 0.3F));
         }
         case STAFF -> {
            // A storm staff across the back: a dark shaft wound with copper, a claw crown holding a storm orb
            v.tube(new float[][]{{5.0F, 14.0F, 3.0F, 0.75F}, {-5.0F, -7.5F, 4.4F, 0.75F}}, (x, y, z, t) -> Math.floorMod(Math.round(t * 30), 5) == 0 ? 0xFFC87A3A : 0xFF2A2230);
            for (int k = 0; k < 4; k++) {
               double a = k * Math.PI / 2 + 0.4;
               float cx = (float)Math.cos(a) * 1.6F, cz = (float)Math.sin(a) * 1.6F;
               v.tube(new float[][]{{-5.2F, -8.0F, 4.4F, 0.4F}, {-5.5F + cx, -10.0F, 4.5F + cz, 0.4F}, {-5.5F + cx * 0.6F, -12.5F, 4.5F + cz * 0.6F, 0.3F}},
                  c(0xFFD8B04A));
            }
         }
         case BALLOON -> {
            // Nothing still: the balloon and its string float together
         }
         case BOW_TIE -> {
            // A bow tie at the collar
            v.box(-3, 0, -3, 3, 3, -2, (x, y, z, t) -> {
               if (x == -1 || x == 0) return 0xFFB01A2A;
               int w = Math.abs(x + 0.5F) > 2.0F ? 3 : 2;
               if (y == 0 && w == 2 || y == 2 && w == 2) return 0;
               return pick(x, y, z, 0xFFD0202E, 0xFFC01C2A, 0.3F);
            });
         }
         case TIE -> {
            // A long tie with a knot at the collar and a pointed end
            v.box(-1, 0, -3, 1, 2, -2, c(0xFF1A3A8A));
            v.box(-1, 2, -3, 1, 9, -2, (x, y, z, t) -> Math.floorMod(y - x, 3) == 0 ? 0xFF2A5AC8 : 0xFF1E46A8);
            v.set(-1, 9, -3, 0xFF1E46A8);
         }
         case PICK_NECKLACE -> {
            // A thin dark cord and a little pickaxe pendant
            necklace(v, 0xFF2A2420, 5);
            v.box(-2, 5, -3, 2, 6, -2, c(0xFF9AA4B0));
            v.box(0, 6, -3, 1, 9, -2, c(0xFF7A5230));
            v.set(-2, 6, -3, 0xFF9AA4B0);
            v.set(1, 6, -3, 0xFF9AA4B0);
         }
         case LOCKET -> {
            // A gold chain with a heart locket (the heart's glow pulses)
            necklace(v, 0xFFE8C04A, 5);
         }
         case MOON_BELT -> belt(v, 0xFF1E1E26, 0xFF2A2A34);
         case KARATE -> {
            // A martial arts belt: a knot at the front and two hanging ends
            belt(v, 0xFF141414, 0xFF1E1E1E);
            v.box(-1, 10, -4, 1, 12, -3, c(0xFF1E1E1E));
            v.box(-2, 12, -4, -1, 15, -3, c(0xFF141414));
            v.box(1, 12, -4, 2, 14, -3, c(0xFF141414));
         }
         case GEM_BELT -> belt(v, 0xFF5A3A22, 0xFF4E3220);
         case SWIM_RING -> {
            // A striped swim ring around the waist
            for (int y = 9; y <= 12; y++) {
               float grow = y == 9 || y == 12 ? 0.5F : 1.4F;
               for (int x = -9; x <= 8; x++) {
                  for (int z = -7; z <= 6; z++) {
                     float dx = (x + 0.5F) / 5.4F, dz = (z + 0.5F) / 3.4F, e = (float)Math.sqrt(dx * dx + dz * dz);
                     if (e < 1.0F || e > 1.0F + grow * 0.5F) continue;
                     double ang = Math.atan2(z + 0.5, x + 0.5);
                     v.set(x, y, z, Math.floorMod((int)Math.floor(ang / (Math.PI / 4)), 2) == 0 ? 0xFFF4F4F4 : 0xFFF04A3A);
                  }
               }
            }
         }
         default -> {
            // The tails move as one piece
         }
      }
   }

   /** The moving parts. */
   static void buildAnim(int i, int k, Voxels v) {
      switch (i) {
         case LANTERN -> {
            v.box(-4, 2, 5, -2, 7, 7, (x, y, z, t) -> 0x60F0D890 | 0xFE000000);
            v.ellipsoid(-3.0F, 5.0F, 6.0F, 0.9F, 1.6F, 0.9F, (x, y, z, t) -> y <= 4 ? 0xFEFFF0A0 : 0xFEFF9A2A);
         }
         case CRYSTAL -> {
            int[] cols = {0xFE7AF0FF, 0xFE4AC0FF, 0xFEB08AFF};
            float[][] gems = {{-1.5F, 3.5F, 1.6F}, {1.5F, 4.5F, 1.4F}, {0.0F, 8.0F, 1.3F}, {-2.0F, 7.0F, 0.9F}, {2.0F, 1.8F, 0.9F}};
            for (int g = 0; g < gems.length; g++) {
               int col = cols[g % 3];
               float[] gp = gems[g];
               v.ellipsoid(gp[0], gp[1], 4.6F, gp[2], gp[2] * 1.4F, 0.9F, (x, y, z, t) -> Voxels.hash(x, y, z) < 0.25F ? 0xFEE8FCFF : col);
            }
         }
         case LAVA -> {
            // Cracks wandering down the face
            for (int y = 0; y < 11; y++) {
               int x = (int)Math.round(Math.sin(y * 0.9) * 2.5) - 1;
               v.set(x, y, 4, y % 3 == 0 ? 0xFEFFD04A : 0xFEFF6A10);
               if (y % 4 == 1) v.set(x + 1, y, 4, 0xFEFF8A1A);
            }
            for (int x = -4; x < 4; x++) if (Voxels.hash(x, 5, 1) < 0.6F) v.set(x, 4 + Math.floorMod(x, 2), 4, 0xFEFF7A1A);
         }
         case GLITCH -> {
            v.box(-3, 2, 4, 3, 9, 5, (x, y, z, t) -> {
               if ((y == 4 || y == 5) && (x == -2 || x == 1)) return 0xFEFFFFFF;
               if (y == 7 && x >= -2 && x <= 1) return 0xFEFFFFFF;
               float h = Voxels.hash(x, y, 77);
               return h < 0.15F ? 0xFEFF2AD8 : h < 0.3F ? 0xFE2AF0FF : 0xFE141820;
            });
         }
         case STAFF -> {
            if (k == 0) {
               v.ellipsoid(-5.5F, -10.5F, 4.5F, 1.8F, 1.8F, 1.8F, (x, y, z, t) -> Voxels.hash(x, y, z) < 0.3F ? 0xFEFFFFFF : 0xFE8AE0FF);
            } else {
               // Three arcs of lightning around the orb
               for (int a = 0; a < 3; a++) {
                  double base = a * Math.PI * 2 / 3;
                  for (int s = 0; s < 7; s++) {
                     double ang = base + s * 0.28;
                     float r = 3.2F + (s % 2 == 0 ? 0.0F : 0.9F);
                     int x = (int)Math.floor(-5.5F + Math.cos(ang) * r), z = (int)Math.floor(4.5F + Math.sin(ang) * r);
                     int y = (int)Math.floor(-10.5F + (s % 3 - 1) * 1.2F);
                     v.set(x, y, z, s % 2 == 0 ? 0xFEFFFFFF : 0xFE7AD0FF);
                  }
               }
            }
         }
         case BALLOON -> {
            // A heart-shaped balloon high over the right shoulder on a long string
            for (int y = -18; y <= 0; y++) v.set(-3, y, 3, 0xFFE8E8E8);
            v.box(-8, -30, 2, 3, -19, 5, (x, y, z, t) -> {
               float hx = (x + 2.5F) / 5.0F, hy = -(y + 23.5F) / 5.0F;
               float q = hx * hx + hy * hy - 1.0F;
               if (q * q * q - hx * hx * hy * hy * hy > 0.0F) return 0;
               if (y <= -27 && x <= -4 && z == 2) return 0xFFFFC8D4;
               return pick(x, y, z, 0xFFF0304A, 0xFFE02840, 0.3F);
            });
         }
         case LOCKET -> {
            v.box(-2, 5, -4, 2, 9, -2, (x, y, z, t) -> {
               float hx = (x + 0.5F) / 2.0F, hy = -(y - 6.5F) / 2.0F;
               float q = hx * hx + hy * hy - 1.0F;
               if (q * q * q - hx * hx * hy * hy * hy > 0.0F) return 0;
               return y == 6 && x == -2 ? 0xFEFFF0F4 : 0xFEFF4A7A;
            });
         }
         case MOON_BELT -> {
            // A glowing crescent buckle
            int[][] moon = {{-1, 9}, {-2, 10}, {-2, 11}, {-1, 12}, {0, 12}, {-1, 10}, {-1, 11}};
            for (int[] p : moon) v.set(p[0], p[1], -4, 0xFEF0F4FF);
         }
         case GEM_BELT -> {
            int[] cols = {0xFEFF3A5A, 0xFE3AE0FF, 0xFE6AFF6A, 0xFEFFD03A};
            for (int g = 0; g < 4; g++) v.set(-4 + g * 2 + 1, 10, -4, cols[g]);
            for (int g = 0; g < 4; g++) v.set(-4 + g * 2 + 1, 10, 3, cols[3 - g]);
         }
         case FOX_TAIL -> v.tube(new float[][]{{0.0F, 10.0F, 2.5F, 1.2F}, {0.0F, 11.5F, 6.0F, 2.4F}, {0.0F, 9.0F, 10.0F, 2.6F}, {0.0F, 5.0F, 12.0F, 1.6F},
            {0.0F, 2.5F, 12.0F, 0.6F}}, (x, y, z, t) -> t > 0.78F ? 0xFFF8F4EE : pick(x, y, z, 0xFFE8782A, 0xFFD86C24, 0.35F));
         case DINO_TAIL -> {
            v.tube(new float[][]{{0.0F, 10.0F, 2.5F, 2.2F}, {0.0F, 12.5F, 7.0F, 1.7F}, {0.0F, 14.5F, 12.0F, 1.1F}, {0.0F, 15.5F, 16.0F, 0.5F}},
               (x, y, z, t) -> pick(x, y, z, 0xFF4A9A3A, 0xFF3E8A30, 0.35F));
            for (int s = 0; s < 5; s++) v.set(0, 8 + s, 4 + s * 2, 0xFFE8D040);
         }
         default -> {
            // Galaxy Tail: a long glowing tail of night sky with stars
            v.tube(new float[][]{{0.0F, 10.0F, 2.5F, 1.4F}, {0.0F, 12.0F, 6.0F, 1.6F}, {1.5F, 11.0F, 10.0F, 1.3F}, {0.5F, 7.0F, 12.5F, 0.9F},
               {-0.5F, 4.0F, 12.0F, 0.4F}}, (x, y, z, t) -> {
                  float h = Voxels.hash(x, y, z);
                  if (h > 0.9F) return 0xFEFFFFFF;
                  return h < 0.35F ? 0xFE6A3ACA : h < 0.6F ? 0xFE3A2A8A : 0xFE2A5AC8;
               });
         }
      }
   }

   /** Two shoulder straps over the front, for packs. */
   private static void straps(Voxels v, int col) {
      for (int x : new int[]{-3, 2}) {
         v.box(x, -1, -3, x + 1, 0, 3, c(col));
         v.box(x, 0, -3, x + 1, 7, -2, c(col));
      }
   }

   /** A chain around the neck dipping in a V to the chest, depth deep pixels. */
   private static void necklace(Voxels v, int col, int deep) {
      for (int x = -4; x < 4; x++) {
         float d = Math.abs(x + 0.5F);
         int y = Math.round((3.5F - d) / 3.5F * (deep - 1));
         v.set(x, y, -3, col);
      }
      for (int x : new int[]{-4, 3}) v.set(x, -1, -3, col);
      for (int z = -3; z <= 2; z++) for (int x : new int[]{-5, 4}) v.set(x, -1, z, col);
      for (int x = -4; x < 4; x++) v.set(x, -1, 2, col);
   }

   /** A belt all the way around the waist. */
   private static void belt(Voxels v, int col, int col2) {
      for (int y = 10; y < 12; y++) {
         for (int x = -5; x <= 4; x++) {
            for (int z = -3; z <= 2; z++) {
               if (x != -5 && x != 4 && z != -3 && z != 2) continue;
               v.set(x, y, z, pick(x, y, z, col, col2, 0.3F));
            }
         }
      }
   }
}
