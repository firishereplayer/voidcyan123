package com.voidcyan.client.cosmetic;

/**
 * The World collection's headwear as pixel-cube models, in HatParts' head space: the head is x, z in [-4, 4), y in
 * [-8, 0), the face at z = -4; cloth sits one pixel out (x or z of -5 or 4, y = -9 over the top).
 */
final class WorldHats {
   private WorldHats() {
   }

   private static boolean inHead(int x, int z) {
      return x >= -4 && x < 4 && z >= -4 && z < 4;
   }

   private static boolean corner(int x, int z) {
      return (x == -5 || x == 4) && (z == -5 || z == 4);
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 31, y * 7, z - 5) < chance ? b : a;
   }

   static void build(int style, Voxels v) {
      switch (style) {
         case Cosmetics.HAT_KIPPAH -> {
            // Kippah: a small round cap on the crown, a little toward the back, with a woven band near its edge
            for (int x = -4; x < 4; x++) {
               for (int z = -4; z < 4; z++) {
                  float dx = x + 0.5F, dz = z + 0.5F - 0.8F;
                  float r = (float)Math.sqrt(dx * dx + dz * dz);
                  if (r >= 3.4F) continue;
                  int col = r > 2.3F ? ((int)Math.floor((Math.atan2(dz, dx) + Math.PI) * 2.6) & 1) == 0 ? 0xFFF2F2F2 : 0xFF3A5AB0
                     : pick(x, -9, z, 0xFF1E2E6A, 0xFF24366E, 0.3F);
                  v.set(x, -9, z, col);
                  // A slight rise in the middle
                  if (r < 1.9F) v.set(x, -10, z, pick(x, -10, z, 0xFF1E2E6A, 0xFF24366E, 0.3F));
               }
            }
         }
         case Cosmetics.HAT_KUFI -> {
            // Kufi: a round white crocheted cap over the top of the head, an embroidered band round the bottom
            v.box(-5, -10, -5, 5, -5, 5, (x, y, z, t) -> {
               if (inHead(x, z) && y >= -8 || corner(x, z)) return 0;
               if (y == -10 && !(x >= -3 && x < 3 && z >= -3 && z < 3)) return 0;
               if (y == -6) return ((x + z) & 1) == 0 ? 0xFFD8B860 : 0xFFF4F2EA;
               return ((x + y + z) & 1) == 0 ? 0xFFF6F4EE : 0xFFE6E2D6;
            });
         }
         case Cosmetics.HAT_KEFFIYEH -> {
            // Keffiyeh: a red-and-white checked headscarf over the top, sides and back, held by a black double agal
            v.box(-5, -9, -5, 5, 4, 5, (x, y, z, t) -> {
               if (y == -9) return corner(x, z) ? 0 : shemagh(x, y, z);
               if (inHead(x, z)) return 0;
               boolean front = z == -5, side = x == -5 || x == 4, back = z == 4;
               // Open for the face: only the forehead band and the edges beside the face at the front
               if (front && !side) return y == -8 ? shemagh(x, y, z) : 0;
               int bottom = back ? 3 : z <= -3 ? 0 : 1;
               if (y > bottom) return 0;
               // A fringe of tassels along the hem
               if (y == bottom && ((side ? z : x) & 1) == 1) return 0;
               return y == bottom ? 0xFFE8E4DA : shemagh(x, y, z);
            });
            v.ring(0.0F, 0.0F, -10, -9, 3.3F, 4.6F, (x, y, z, t) -> 0xFF141418);
            v.ring(0.0F, 0.0F, -11, -10, 3.0F, 4.2F, (x, y, z, t) -> 0xFF22222A);
         }
         case Cosmetics.HAT_TURBAN -> {
            // Turban: layers of cloth wound round the head, rising to a peak over the forehead; the layers cross in a V at
            // the front and slope down along the sides to the back of the neck
            v.box(-5, -12, -5, 5, -2, 5, (x, y, z, t) -> {
               if (inHead(x, z) && y >= -8 || corner(x, z)) return 0;
               int bottom = z <= -4 ? -6 : z >= 3 ? -3 : -5;
               if (y > bottom) return 0;
               float dx = x + 0.5F, dz = z + 0.5F + 1.2F;
               float rr = (float)Math.sqrt(dx * dx + dz * dz * 0.7F);
               int top = rr < 1.6F ? -12 : rr < 3.4F ? -11 : rr < 4.8F ? -10 : -9;
               if (y < top) return 0;
               boolean outside = z == -5 || z == 4 || x == -5 || x == 4;
               // The top: plain cloth
               if (y == top && !outside) return pick(x, y, z, 0xFF2E4290, 0xFF283B84, 0.35F);
               int slope = z == -5 ? (int)Math.floor(Math.abs(dx) * 0.5F) : (int)Math.floor(2.25F - (z + 5) * 0.5F);
               int fold = Math.floorMod(y + slope, 3);
               // A dark crease, then two lighter bands of cloth
               return fold == 0 ? 0xFF141B3E : fold == 1 ? 0xFF2A3C88 : 0xFF3A50A8;
            });
         }
         case Cosmetics.HAT_HIJAB -> {
            // Hijab: soft cloth over the head, framing the face, wrapped under the chin and resting on the shoulders
            v.box(-5, -9, -5, 5, 3, 5, (x, y, z, t) -> {
               if (y == -9) return corner(x, z) ? 0 : hijab(x, y, z);
               if (inHead(x, z) && y < 0) return 0;
               boolean front = z == -5, side = x == -5 || x == 4, back = z == 4;
               if (y < 0) {
                  if (front && !side) return y == -8 ? hijab(x, y, z) : 0;
                  return hijab(x, y, z);
               }
               // Under the chin and round the neck: a layer under the head's front, a fold over the top of the chest
               if (y == 0) return z <= -3 || side || back ? hijab(x, y, z) : 0;
               if (y == 1) return back || z == -3 && x >= -4 && x < 4 || side && z >= 2 ? hijab(x, y, z) : 0;
               return back ? hijab(x, y, z) : 0;
            });
         }
         case Cosmetics.HAT_FEZ -> {
            // Fez: a red felt cap with a flat top and a black tassel falling over the back
            v.frustum(0.0F, 0.0F, -8, -13, 4.2F, 3.2F, (x, y, z, t) -> y == -13 ? 0xFF9A1418 : pick(x, y, z, 0xFFB81C22, 0xFFA8181E, 0.3F));
            int[][] cord = {{0, -14, -1}, {0, -14, 0}, {0, -14, 1}, {0, -14, 2}, {0, -13, 3}, {0, -12, 4}, {0, -11, 4}};
            for (int[] p : cord) v.set(p[0], p[1], p[2], 0xFF141414);
            v.box(-1, -10, 4, 2, -8, 5, (x, y, z, t) -> ((x + y) & 1) == 0 ? 0xFF1E1E1E : 0xFF2C2C2C);
         }
         case Cosmetics.HAT_CONICAL -> {
            // Conical Hat: a wide woven straw cone
            v.frustum(0.0F, 0.0F, -8, -14, 9.4F, 0.6F, (x, y, z, t) -> {
               float dx = x + 0.5F, dz = z + 0.5F;
               int ring = (int)Math.sqrt(dx * dx + dz * dz);
               return (ring & 1) == 0 ? 0xFFE6CC80 : 0xFFD4B66A;
            });
         }
         default -> {
         }
      }
   }

   /** The keffiyeh's pattern: a lattice of thin red lines crossing on white, across whichever face the cell is on. */
   private static int shemagh(int x, int y, int z) {
      int a = x == -5 || x == 4 ? z : x;
      int b = y == -9 ? z : y;
      return Math.floorMod(a + b, 4) == 0 || Math.floorMod(a - b, 4) == 0 ? 0xFFC8202A : 0xFFF2F0EA;
   }

   private static int hijab(int x, int y, int z) {
      return pick(x, y, z, 0xFF5E4A72, 0xFF6A5480, 0.3F);
   }
}
