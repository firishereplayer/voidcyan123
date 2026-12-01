package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;

/**
 * Hats as pixel-cube models (see Voxels) in head space: pixels, y down, -z where the player faces. The head is the
 * 8x8x8 box x, z in [-4, 4), y in [-8, 0); the skin's hat layer reaches half a pixel further out. Built once per style.
 * The Propeller Cap's blades are a separate part that spins around SPIN_PIVOT.
 */
final class HatParts {
   interface Sink {
      /** Four corners (x, y, z), ARGB color and the outward normal. */
      void quad(float[] a, float[] b, float[] c, float[] d, int argb, float nx, float ny, float nz);
   }

   static final float[] SPIN_PIVOT = {0.0F, -12.5F / 16.0F, 0.0F};

   @SuppressWarnings("unchecked")
   private static final List<float[]>[] MODELS = new List[Cosmetics.HATS.length];
   private static List<float[]> blades;

   private HatParts() {
   }

   static List<float[]> model(int style) {
      return Tints.quads(Tints.HAT, style, rawModel(style));
   }

   private static List<float[]> rawModel(int style) {
      if (MODELS[style] == null) {
         Voxels v = new Voxels();
         build(style, v);
         List<float[]> q = new ArrayList<>();
         v.mesh(q, null);
         MODELS[style] = q;
      }
      return MODELS[style];
   }

   /** The spinning part (Propeller Cap), or null. */
   static List<float[]> spin(int style) {
      return Tints.quads(Tints.HAT, style, rawSpin(style));
   }

   private static List<float[]> rawSpin(int style) {
      if (style != 8) return null;
      if (blades == null) {
         Voxels v = new Voxels();
         v.box(0, -13, -1, 6, -12, 1, c(0xFFFFD24A));
         v.box(-6, -13, -1, 0, -12, 1, c(0xFF3AC060));
         v.box(-1, -14, -1, 1, -12, 1, c(0xFFE0302A));
         blades = new ArrayList<>();
         v.mesh(blades, null);
      }
      return blades;
   }

   /** Emits the hat (and its blades at rest) as quads, for the wardrobe icons. */
   static void emit(int style, Sink s) {
      for (float[] q : model(style)) emit(q, s);
      List<float[]> sp = spin(style);
      if (sp != null) for (float[] q : sp) emit(q, s);
   }

   static void emit(float[] q, Sink s) {
      int argb = Float.floatToRawIntBits(q[12]);
      // Icons are drawn with one flat color per face: a shaded face (see Voxels.mesh) takes the average of its corners
      if (q.length > 17) argb = argb & 0xFF000000 | CosmeticTextures.shade(argb & 0xFFFFFF, (q[17] + q[18] + q[19] + q[20]) / 4.0F);
      s.quad(new float[]{q[0], q[1], q[2]}, new float[]{q[3], q[4], q[5]}, new float[]{q[6], q[7], q[8]}, new float[]{q[9], q[10], q[11]},
         argb, q[13], q[14], q[15]);
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 31, y * 7, z - 5) < chance ? b : a;
   }

   private static void build(int style, Voxels v) {
      switch (style) {
         case 0 -> {
            // Top Hat
            v.ring(0, 0, -9, -8, 0, 7.4F, c(0xFF141418));
            v.frustum(0, 0, -9, -17, 4.7F, 4.95F, (x, y, z, t) -> y == -10 || y == -11 ? 0xFFB01A1A : 0xFF1E1E24);
         }
         case 1 -> {
            // Crown
            v.ring(0, 0, -11, -8, 3.7F, 4.9F, (x, y, z, t) -> {
               if (y == -8) return 0xFFD99A10;
               double a = Math.atan2(z + 0.5, x + 0.5);
               float r2 = (x + 0.5F) * (x + 0.5F) + (z + 0.5F) * (z + 0.5F);
               if (y == -10 && r2 > 16.0F) {
                  if (Math.abs(a + Math.PI / 2) < 0.25) return 0xFFE0182A;
                  if (Math.abs(a) < 0.25 || Math.abs(Math.abs(a) - Math.PI) < 0.25) return 0xFF2A6AE0;
                  if (Math.abs(a - Math.PI / 2) < 0.25) return 0xFF2AC060;
               }
               return 0xFFFFC830;
            });
            for (int k = 0; k < 8; k++) {
               double a = k * Math.PI / 4 + Math.PI / 8;
               int x = (int)Math.floor(Math.cos(a) * 4.2), z = (int)Math.floor(Math.sin(a) * 4.2);
               v.set(x, -12, z, 0xFFFFC830);
               v.set(x, -13, z, 0xFFFFD866);
               v.set(x, -14, z, 0xFFFFF6D0);
            }
         }
         case 2 -> {
            // Witch Hat: wide brim, cone bending back
            v.ring(0, 0, -9, -8, 0, 9.0F, c(0xFF20162E));
            v.tube(new float[][]{{0, -9.5F, 0, 4.8F}, {0, -12.5F, 0.3F, 3.6F}, {0, -15, 1.2F, 2.4F}, {0, -17, 2.8F, 1.4F}, {0, -18, 5.0F, 0.6F}},
               (x, y, z, t) -> y == -10 ? 0xFF8A5AC0 : pick(x, y, z, 0xFF2C2040, 0xFF34264C, 0.3F));
            v.box(-1, -11, -6, 1, -9, -4, c(0xFFFFD24A));
         }
         case 3 -> {
            // Cowboy Hat: brim curls up at the sides, dented crown
            v.ring(0, 0, -9, -8, 0, 9.6F, (x, y, z, t) -> 0xFF8A5A2A);
            for (int x = -10; x < 10; x++) {
               for (int z = -10; z < 10; z++) {
                  float dx = x + 0.5F, dz = z + 0.5F;
                  float r = (float)Math.sqrt(dx * dx + dz * dz);
                  if (r <= 9.6F && r > 7.6F && Math.abs(dx) > 5.0F) v.set(x, -10, z, 0xFF7A4E24);
               }
            }
            v.frustum(0, 0, -9, -14, 4.7F, 4.3F, (x, y, z, t) -> y == -10 ? 0xFF3A2410 : 0xFF946232);
            for (int z = -3; z < 3; z++) v.remove(0, -14, z);
            for (int z = -3; z < 3; z++) v.remove(-1, -14, z);
         }
         case 4 -> {
            // Party Hat
            int[] cols = {0xFFFF5AA8, 0xFF3AD8E8, 0xFFFFD24A};
            v.frustum(0.5F, 0, -8, -16, 3.7F, 0.4F, (x, y, z, t) -> cols[Math.floorMod(y, 6) / 2]);
            v.ellipsoid(0.5F, -16.8F, 0, 1.4F, 1.4F, 1.4F, c(0xFFFFFFFF));
         }
         case 5 -> {
            // Beanie: knitted stripes hugging the head, cuff, pom-pom
            v.box(-5, -11, -5, 5, -4, 5, (x, y, z, t) -> {
               boolean head = x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8;
               if (head) return 0;
               boolean corner = (x == -5 || x == 4) && (z == -5 || z == 4);
               if (y == -11 && (x <= -4 || x >= 3 || z <= -4 || z >= 3)) return 0;
               if (y == -10 && corner) return 0;
               if (y >= -6) return 0xFF1A4AA0;
               return Math.floorMod(y, 2) == 0 ? 0xFF2A6AD0 : 0xFFF0F0F0;
            });
            v.ellipsoid(0, -12.3F, 0, 1.9F, 1.6F, 1.9F, c(0xFFF4F4F4));
         }
         case 6 -> {
            // Cat Ears
            for (int side = -1; side <= 1; side += 2) {
               int cx = side < 0 ? -3 : 2;
               for (int y = -9; y >= -12; y--) {
                  int h = -9 - y;
                  int w = h < 2 ? 3 : h < 3 ? 2 : 1;
                  int x0 = side < 0 ? cx : cx + 3 - w;
                  for (int x = x0; x < x0 + w; x++) {
                     for (int z = -1; z < 1; z++) v.set(x, y, z, z == -1 && h < 2 && x == cx + 1 ? 0xFFFF9AB8 : 0xFF2A2A30);
                  }
               }
            }
         }
         case 7 -> {
            // Headphones
            float[][] arc = new float[13][];
            for (int k = 0; k <= 12; k++) {
               double th = Math.PI * k / 12.0;
               arc[k] = new float[]{(float)Math.cos(th) * 5.3F, -3.6F - (float)Math.sin(th) * 5.6F, 0.0F, 0.75F};
            }
            v.tube(arc, c(0xFF1E1E24));
            for (int side = -1; side <= 1; side += 2) {
               float x0 = side < 0 ? -6 : 4;
               int outerX = side < 0 ? -6 : 5;
               v.box(x0, -6, -2, x0 + 2, -1, 2, (x, y, z, t) -> {
                  boolean outer = x == outerX;
                  return outer && y >= -5 && y < -2 && z >= -1 && z < 1 ? 0xFF00E5FF : 0xFF26262E;
               });
            }
         }
         case 8 -> {
            // Propeller Cap (blades are the spin part)
            v.box(-5, -10, -5, 5, -8, 5, (x, y, z, t) -> {
               if (y == -10 && (x <= -4 || x >= 3) && (z <= -4 || z >= 3)) return 0;
               if (x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8) return 0;
               return x < 0 ? (z < 0 ? 0xFFE0302A : 0xFF3AC060) : (z < 0 ? 0xFFFFD24A : 0xFF2A7AE0);
            });
            v.box(-4, -9, -8, 4, -8, -5, c(0xFF2A7AE0));
            v.box(-1, -12, -1, 1, -10, 1, c(0xFF8A8A92));
         }
         case 9 -> {
            // Viking Helmet
            v.ellipsoid(0, -5, 0, 5.4F, 5.6F, 5.4F, (x, y, z, t) -> {
               if (y >= -5) return 0;
               if (y == -6) return (Math.floorMod(x + z, 3) == 0 ? 0xFFD8A040 : 0xFFA0702A);
               return pick(x, y, z, 0xFF8A8E96, 0xFF9CA0A8, 0.4F);
            });
            v.box(-1, -6, -7, 1, -2, -5, c(0xFFA0702A));
            for (int side = -1; side <= 1; side += 2) {
               float s = side;
               v.tube(new float[][]{{s * 4.5F, -8, 0, 1.7F}, {s * 7.2F, -9.5F, -0.4F, 1.4F}, {s * 8.8F, -12, -0.8F, 1.0F}, {s * 9.3F, -14.8F, -1.0F, 0.5F}},
                  (x, y, z, t) -> CosmeticTextures.mix(0xD8CBB0, 0xF4ECD8, t) | 0xFF000000);
            }
         }
         case 10 -> {
            // Flower Crown
            v.ring(0, 0, -9, -8, 3.6F, 5.0F, c(0xFF3A8A2A));
            int[] petals = {0xFFFF8AB8, 0xFFFFFFFF, 0xFFFFD24A, 0xFFB08AFF, 0xFFFF6A5A};
            for (int k = 0; k < 8; k++) {
               double a = k * Math.PI / 4;
               int x = (int)Math.floor(Math.cos(a) * 4.4), z = (int)Math.floor(Math.sin(a) * 4.4);
               int p = petals[k % petals.length];
               v.set(x + 1, -9, z, p);
               v.set(x - 1, -9, z, p);
               v.set(x, -9, z + 1, p);
               v.set(x, -9, z - 1, p);
               v.set(x, -10, z, 0xFFFFC830);
            }
         }
         case 11 -> {
            // Clown Wig: rainbow puffs around a bald-ish top, and a red nose
            int[] rainbow = {0xFFFF3A3A, 0xFFFF9A2A, 0xFFFFE03A, 0xFF4AD04A, 0xFF3A8AFF, 0xFFB04AFF};
            Voxels.Color rb = (x, y, z, t) -> {
               if (z < -3 && x >= -4 && x < 4 && y > -9) return 0;
               double a = Math.atan2(z + 0.5, x + 0.5);
               int i = (int)Math.floor((a + Math.PI) / (Math.PI * 2) * 6 + (y + 20) * 0.15) % 6;
               return rainbow[Math.floorMod(i, 6)];
            };
            v.ellipsoid(-5.6F, -6.0F, 0.8F, 3.3F, 3.6F, 3.6F, rb);
            v.ellipsoid(5.6F, -6.0F, 0.8F, 3.3F, 3.6F, 3.6F, rb);
            v.ellipsoid(0, -6.5F, 4.8F, 4.2F, 3.8F, 2.6F, rb);
            v.ellipsoid(-3.6F, -9.6F, 1.5F, 3.0F, 2.6F, 3.0F, rb);
            v.ellipsoid(3.6F, -9.6F, 1.5F, 3.0F, 2.6F, 3.0F, rb);
            nose(v);
         }
         case 12 -> {
            // Clown Hat: little polka-dot cone with pom-poms, plus the nose
            v.ring(0.5F, 0, -9, -8, 0, 3.8F, c(0xFFFFE03A));
            v.tube(new float[][]{{0.5F, -9, 0, 3.3F}, {1.2F, -12.5F, 0, 2.1F}, {2.2F, -15.5F, 0, 0.7F}},
               (x, y, z, t) -> Voxels.hash(x, y, z) > 0.8F ? 0xFFFFFFFF : 0xFFE0302A);
            v.ellipsoid(2.5F, -16.3F, 0, 1.3F, 1.3F, 1.3F, c(0xFF3A8AFF));
            v.ellipsoid(-3.0F, -10.0F, -2.5F, 1.1F, 1.1F, 1.1F, c(0xFF4AD04A));
            v.ellipsoid(3.8F, -10.0F, -2.0F, 1.1F, 1.1F, 1.1F, c(0xFFB04AFF));
            nose(v);
         }
         case 13 -> {
            // Jester Hat: two-color band, three floppy points with bells
            v.ring(0, 0, -10, -8, 3.7F, 5.0F, (x, y, z, t) -> (x < 0) == (z < 0) ? 0xFFE0302A : 0xFFFFD24A);
            float[][][] points = {
               {{-3, -10, 0, 2.0F}, {-6.5F, -13, 0, 1.5F}, {-10, -12.5F, 0, 1.1F}, {-11.2F, -9.5F, 0, 0.7F}},
               {{3, -10, 0, 2.0F}, {6.5F, -13, 0, 1.5F}, {10, -12.5F, 0, 1.1F}, {11.2F, -9.5F, 0, 0.7F}},
               {{0, -10, 1, 2.0F}, {0, -14, 2.5F, 1.5F}, {0, -15.5F, 5.5F, 1.1F}, {0, -13.5F, 8.2F, 0.7F}}
            };
            int[] cols = {0xFFE0302A, 0xFFFFD24A, 0xFF7A3AD0};
            for (int i = 0; i < 3; i++) {
               int col = cols[i];
               v.tube(points[i], c(col));
               float[] tip = points[i][3];
               v.ellipsoid(tip[0], tip[1] + 1.2F, tip[2], 1.1F, 1.1F, 1.1F, c(0xFFFFC830));
            }
         }
         case 14 -> {
            // Santa Hat
            v.tube(new float[][]{{0, -10, 0.3F, 4.5F}, {0, -13, 1, 3.3F}, {0.5F, -15.5F, 2.8F, 2.1F}, {1.5F, -16.5F, 5.2F, 1.3F}, {2.4F, -15.2F, 7.2F, 0.8F}},
               (x, y, z, t) -> pick(x, y, z, 0xFFD0181A, 0xFFB01214, 0.3F));
            v.ring(0, 0, -10, -8, 3.6F, 5.3F, (x, y, z, t) -> pick(x, y, z, 0xFFF4F4F4, 0xFFE2E2E2, 0.35F));
            v.ellipsoid(2.6F, -14.8F, 8.0F, 1.8F, 1.8F, 1.8F, c(0xFFF6F6F6));
         }
         case 15 -> {
            // Chef Hat
            v.frustum(0, 0, -8, -11, 4.8F, 4.8F, c(0xFFF2F2F2));
            v.ellipsoid(0, -13.6F, 0, 5.9F, 3.4F, 5.9F, (x, y, z, t) -> {
               double a = Math.atan2(z + 0.5, x + 0.5);
               return Math.abs(Math.sin(a * 4)) < 0.2 ? 0xFFDCDCDC : 0xFFFAFAFA;
            });
         }
         case 16 -> {
            // Pirate Hat: tricorne with upturned gold-trimmed walls and a skull
            v.frustum(0, 0, -8, -12, 4.7F, 4.5F, c(0xFF1A1A1E));
            float[][] tri = {{0, -8.4F}, {-8.2F, 5.8F}, {8.2F, 5.8F}};
            for (int x = -10; x < 10; x++) {
               for (int z = -10; z < 8; z++) {
                  float px = x + 0.5F, pz = z + 0.5F;
                  float d = triDist(px, pz, tri);
                  if (d > 0.0F) continue;
                  v.set(x, -9, z, 0xFF16161A);
                  if (d > -1.6F) {
                     v.set(x, -10, z, 0xFF16161A);
                     v.set(x, -11, z, 0xFFD4A82A);
                  }
               }
            }
            int[][] skull = {{0, 1, 1, 0}, {1, 2, 2, 1}, {1, 1, 1, 1}, {0, 1, 1, 0}};
            for (int r = 0; r < 4; r++) {
               for (int col = 0; col < 4; col++) {
                  if (skull[r][col] > 0) v.set(col - 2, -12 + r, -6, skull[r][col] == 2 ? 0xFF1A1A1E : 0xFFF2F2F2);
               }
            }
         }
         case 17 -> {
            // Graduation Cap
            v.box(-5, -10, -5, 5, -8, 5, (x, y, z, t) -> x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8 ? 0 : 0xFF1C1C22);
            v.box(-8, -11, -8, 8, -10, 8, c(0xFF22222A));
            v.set(0, -12, 0, 0xFFFFC830);
            for (int k = 1; k <= 7; k++) v.set(k, -11 - (k < 7 ? 1 : 0), -k, 0xFFFFC830);
            for (int y = -11; y <= -6; y++) v.set(7, y, -8, 0xFFFFC830);
            v.box(6, -6, -9, 9, -4, -7, c(0xFFFFD24A));
         }
         case 18 -> {
            // Sombrero
            for (int x = -12; x < 12; x++) {
               for (int z = -12; z < 12; z++) {
                  float dx = x + 0.5F, dz = z + 0.5F;
                  float r = (float)Math.sqrt(dx * dx + dz * dz);
                  if (r > 11.2F) continue;
                  int y = r > 10.2F ? -11 : r > 9.0F ? -10 : -9;
                  int col = r > 9.0F ? ((int)(Math.atan2(dz, dx) * 6) & 1) == 0 ? 0xFFD0302A : 0xFF3A9A3A : ((int)r & 1) == 0 ? 0xFFE8C46A : 0xFFD8B05A;
                  v.set(x, y, z, col);
               }
            }
            v.frustum(0, 0, -9, -15, 4.8F, 3.6F, (x, y, z, t) -> y == -10 || y == -11
               ? (((int)(Math.atan2(z + 0.5, x + 0.5) * 4 + y) & 1) == 0 ? 0xFFD0302A : 0xFF3A9A3A)
               : (Math.floorMod(y, 2) == 0 ? 0xFFE8C46A : 0xFFD8B05A));
         }
         case 19 -> {
            // Bunny Ears: leaning out, pink on the inside
            for (int side = -1; side <= 1; side += 2) {
               for (int y = -9; y >= -17; y--) {
                  int lean = (-9 - y) / 3;
                  int x0 = side < 0 ? -4 - lean : 1 + lean;
                  for (int x = x0; x < x0 + 3; x++) {
                     for (int z = -1; z < 1; z++) {
                        boolean inner = z == -1 && x == x0 + 1 && y <= -10 && y >= -16;
                        v.set(x, y, z, inner ? 0xFFFFA6C4 : 0xFFF6F6F6);
                     }
                  }
               }
            }
         }
         case 20 -> {
            // Mushroom Cap: red dome with white spots
            v.ellipsoid(0, -8.2F, 0, 7.2F, 4.6F, 7.2F, (x, y, z, t) -> {
               if (y >= -8) return 0;
               if (y == -9) return 0xFFF0E0C0;
               double a = Math.atan2(z + 0.5, x + 0.5);
               int cell = (int)Math.floor((a + Math.PI) * 2.2) * 7 + (y + 20) / 2;
               return Voxels.hash(cell, 3, 9) > 0.62F && Voxels.hash(x, y, z) > 0.25F ? 0xFFF6F6F6 : 0xFFD0201A;
            });
         }
         case 21 -> {
            // Baseball Cap: a red crown with a button on top, a white logo, a strap gap at the back and a brim out front
            v.box(-5, -10, -5, 5, -6, 5, (x, y, z, t) -> {
               if (x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8) return 0;
               boolean ex = x == -5 || x == 4, ez = z == -5 || z == 4;
               if (y == -10 && (x <= -4 || x >= 3 || z <= -4 || z >= 3)) return 0;
               if (y == -9 && ex && ez) return 0;
               if (z == 4 && y == -7 && (x == -1 || x == 0)) return 0;
               if (z == -5 && (y == -9 && (x == -2 || x == 1) || y == -8 && (x == -1 || x == 0))) return 0xFFF4F4F4;
               return Voxels.hash(x + 3, y * 5, z) < 0.35F ? 0xFFB01C24 : 0xFFC02028;
            });
            v.box(-1, -11, -1, 1, -10, 1, c(0xFF8A1018));
            v.box(-4, -7, -9, 4, -6, -5, (x, y, z, t) -> (x == -4 || x == 3) && z == -9 ? 0 : z == -9 ? 0xFF8A1018 : 0xFFA01820);
         }
         case Cosmetics.HAT_SPIKY -> {
            // Spiky Hair: golden spikes swept up and back, locks over the forehead
            hair(v, new float[][]{{0, -9, -2, 0, -17.5F, 0, 2.2F}, {-2.5F, -9, -1, -4.5F, -16, 1.5F, 2.0F}, {2.5F, -9, -1, 4.5F, -16, 1.5F, 2.0F},
                  {-1, -9, 2, -1.5F, -16, 4.5F, 2.0F}, {1.5F, -9, 1.5F, 2.5F, -15.5F, 5, 2.0F}, {-3.5F, -8, 2.5F, -7.5F, -13, 4, 1.8F},
                  {3.5F, -8, 2.5F, 7.5F, -13, 4, 1.8F}, {-4, -6, 0, -8.5F, -9, -0.5F, 1.5F}, {4, -6, 0, 8.5F, -9, -0.5F, 1.5F}, {0, -6, 4, 0, -9, 8.5F, 1.8F},
                  {-2.5F, -4, 4, -3.5F, -5, 8, 1.5F}, {2.5F, -4, 4, 3.5F, -5, 8, 1.5F}, {0, -9, -3.5F, -0.5F, -14, -5.5F, 1.6F}},
               new int[][]{{-4, -7}, {-4, -6}, {-3, -7}, {-1, -7}, {-1, -6}, {-1, -5}, {0, -7}, {2, -7}, {2, -6}, {3, -7}}, 0xFFFFD43A, 0xFFE8A818, 0xFFFFE680);
         }
         case Cosmetics.HAT_WILD -> {
            // Wild Hair: messy black spikes sticking out every way
            hair(v, new float[][]{{0, -9, -2, 1, -15, -3, 2.0F}, {-3, -9, -1, -7, -13, -2, 2.0F}, {3, -9, -1, 7, -13, -2, 2.0F}, {-2, -9, 2, -5, -14, 4, 2.0F},
                  {2, -9, 2, 5, -14, 4, 2.0F}, {0, -9, 1, 0, -15.5F, 3, 2.0F}, {-4, -6, 1, -9, -8, 2, 1.6F}, {4, -6, 1, 9, -8, 2, 1.6F},
                  {-3, -4, 4, -6, -3, 8, 1.6F}, {3, -4, 4, 6, -3, 8, 1.6F}, {0, -7, 4, 0, -8, 9, 1.8F}},
               new int[][]{{-4, -7}, {-4, -6}, {-4, -5}, {-2, -7}, {-2, -6}, {0, -7}, {1, -7}, {1, -6}, {1, -5}, {3, -7}, {3, -6}}, 0xFF1A1A22, 0xFF101016,
               0xFF30303C);
         }
         case Cosmetics.HAT_STRAW -> {
            // Straw Sun Hat: a woven straw brim drooping at the edge, a round crown with a red band
            Voxels.Color straw = (x, y, z, t) -> (x + y + z & 1) == 0 ? 0xFFE8CC78 : 0xFFDCBC66;
            v.ring(0, 0, -9, -8, 0, 7.6F, straw);
            v.ring(0, 0, -8, -7, 7.6F, 9.6F, (x, y, z, t) -> (x + z & 1) == 0 ? 0xFFD4B460 : 0xFFC8A452);
            v.frustum(0, 0, -9, -14, 4.8F, 4.2F, (x, y, z, t) -> y == -10 || y == -11 ? 0xFFC81E1E : straw.at(x, y, z, t));
         }
         case Cosmetics.HAT_HEADBAND -> {
            // Ninja Headband: a dark cloth band round the forehead, a blank steel plate riveted on, tails knotted at the back
            v.box(-5, -7, -5, 5, -5, 5, (x, y, z, t) -> x >= -4 && x < 4 && z >= -4 && z < 4 ? 0 : pick(x, y, z, 0xFF1E2A4A, 0xFF24325A, 0.3F));
            v.box(-3, -8, -6, 3, -4, -5, (x, y, z, t) -> (x == -3 || x == 2) && (y == -8 || y == -5) ? 0xFF6A707A
               : y == -8 ? 0xFFDDE2E8 : pick(x, y, z, 0xFFB8BEC8, 0xFFAAB0BA, 0.3F));
            v.box(-1, -7, 5, 1, -5, 6, c(0xFF18223E));
            int[][] tails = {{-1, -5, 6}, {-1, -4, 7}, {-1, -3, 7}, {-1, -2, 8}, {0, -5, 7}, {0, -4, 7}, {0, -3, 8}, {0, -2, 8}, {0, -1, 9}};
            for (int[] p : tails) v.set(p[0], p[1], p[2], p[0] == 0 ? 0xFF24325A : 0xFF1E2A4A);
         }
         case Cosmetics.HAT_SPIDER -> {
            // Spider Hat: a big hairy spider sitting on your head, red eyes to the front, legs hooked over the sides
            Voxels.Color black = (x, y, z, t) -> Voxels.hash(x + 1, y * 3, z) < 0.3F ? 0xFF2A2228 : 0xFF18141A;
            v.ellipsoid(0.0F, -10.4F, 1.8F, 2.8F, 2.0F, 3.0F, (x, y, z, t) -> y == -12 && (x == -1 || x == 0) && z >= 1 && z <= 2 ? 0xFFB01818 : black.at(x, y, z, t));
            v.box(-2, -11, -3, 2, -8, 0, black);
            v.set(-1, -10, -4, 0xFFE02020);
            v.set(0, -10, -4, 0xFFE02020);
            v.set(-2, -9, -4, 0xFFA01818);
            v.set(1, -9, -4, 0xFFA01818);
            for (int side = -1; side <= 1; side += 2) {
               for (int k = 0; k < 4; k++) {
                  float z = -2.5F + k * 1.6F, dz = (k - 1.5F) * 0.8F;
                  v.tube(new float[][]{{side * 1.8F, -9.5F, z, 0.55F}, {side * 4.6F, -11.0F, z + dz, 0.55F}, {side * 5.4F, -8.5F, z + dz * 1.5F, 0.5F},
                     {side * 5.2F, -5.5F, z + dz * 1.8F, 0.45F}}, black);
               }
            }
         }
         case Cosmetics.HAT_WHITE -> {
            // White Flame Hair: big white hair rising like flames, curling at the tips
            hair(v, new float[][]{{0, -9, -2, 0.5F, -18, -1, 2.4F}, {-2.5F, -9, -1, -5, -17, 0, 2.2F}, {2.5F, -9, -1, 5, -17, 0, 2.2F}, {-1, -9, 2, -2.5F, -17, 4, 2.2F},
                  {1.5F, -9, 1.5F, 3, -16.5F, 4.5F, 2.2F}, {-3.5F, -8, 2.5F, -8, -14, 4, 2.0F}, {3.5F, -8, 2.5F, 8, -14, 4, 2.0F}, {-4, -6, 0, -9, -11, -1, 1.8F},
                  {4, -6, 0, 9, -11, -1, 1.8F}, {0, -6, 4, 0, -12, 9, 2.0F}, {-2.5F, -4, 4, -4.5F, -8, 8.5F, 1.7F}, {2.5F, -4, 4, 4.5F, -8, 8.5F, 1.7F},
                  {0, -9, -3.5F, -1.5F, -15, -6, 1.8F}, {-2, -9, -3, -4, -14, -5, 1.5F}, {2, -9, -3, 4, -14, -5, 1.5F}},
               new int[][]{{-4, -7}, {-4, -6}, {-3, -7}, {-1, -7}, {-1, -6}, {0, -7}, {2, -7}, {2, -6}, {3, -7}}, 0xFFF6F6FA, 0xFFDCDCE8, 0xFFFFFFFF);
         }
         case Cosmetics.HAT_SILVER -> {
            // Silver Hair: spiky silver hair, calm and sharp
            hair(v, new float[][]{{0, -9, -2, 1, -15, -3, 2.0F}, {-3, -9, -1, -7, -13, -2, 2.0F}, {3, -9, -1, 7, -13, -2, 2.0F}, {-2, -9, 2, -5, -14, 4, 2.0F},
                  {2, -9, 2, 5, -14, 4, 2.0F}, {0, -9, 1, 0, -15.5F, 3, 2.0F}, {-4, -6, 1, -9, -8, 2, 1.6F}, {4, -6, 1, 9, -8, 2, 1.6F},
                  {-3, -4, 4, -6, -3, 8, 1.6F}, {3, -4, 4, 6, -3, 8, 1.6F}, {0, -7, 4, 0, -8, 9, 1.8F}},
               new int[][]{{-4, -7}, {-4, -6}, {-4, -5}, {-2, -7}, {-2, -6}, {0, -7}, {1, -7}, {1, -6}, {1, -5}, {3, -7}, {3, -6}}, 0xFFC8CCDA, 0xFF9AA0B8,
               0xFFF0F4FF);
         }
         case Cosmetics.HAT_EMBER -> {
            // Ember Hair: spiky hair burning orange, bright at the tips
            hair(v, new float[][]{{0, -9, -2, 0, -17, 0, 2.2F}, {-2.5F, -9, -1, -4.5F, -16, 1.5F, 2.0F}, {2.5F, -9, -1, 4.5F, -16, 1.5F, 2.0F},
                  {-1, -9, 2, -1.5F, -16, 4.5F, 2.0F}, {1.5F, -9, 1.5F, 2.5F, -15.5F, 5, 2.0F}, {-4, -6, 0, -8.5F, -9, -0.5F, 1.5F}, {4, -6, 0, 8.5F, -9, -0.5F, 1.5F},
                  {0, -6, 4, 0, -9, 8.5F, 1.8F}, {-2.5F, -4, 4, -3.5F, -5, 8, 1.5F}, {2.5F, -4, 4, 3.5F, -5, 8, 1.5F}},
               new int[][]{{-4, -7}, {-4, -6}, {-2, -7}, {-1, -7}, {-1, -6}, {1, -7}, {2, -7}, {2, -6}, {3, -7}}, 0xFFFF8A1A, 0xFFD85A10, 0xFFFFE07A);
         }
         case Cosmetics.HAT_MAID -> {
            // Maid Headband: a frilled white lace band standing up across the crown, a black ribbon threaded through it,
            // running down over the ears and tied in a little bow on each side
            int[] lace = {0xFFC0C4CE, 0xFFE0E2EA, 0xFFF6F7FB, 0xFFFFFFFF};
            int ribbon = 0xFF15151C, ribbonLight = 0xFF2C2C38;
            v.box(-4, -9, -2, 4, -8, 0, (x, y, z, t) -> z == -1 ? ribbon : lace[(x & 1) == 0 ? 2 : 1]);
            v.box(-4, -10, -2, 4, -9, -1, (x, y, z, t) -> lace[(x & 1) == 0 ? 3 : 1]);
            for (int x : new int[]{-3, -1, 0, 2}) v.set(x, -11, -2, lace[x == -1 || x == 0 ? 3 : 2]);
            for (int side : new int[]{-5, 4}) {
               v.box(side, -9, -2, side + 1, -5, 0, (x, y, z, t) -> z == -1 ? ribbon : lace[(y & 1) == 0 ? 2 : 0]);
               // The bow over the ear: two loops, a knot, two short tails
               int bx = side < 0 ? side - 1 : side + 1;
               for (int y = -7; y <= -5; y++) {
                  v.set(bx, y, -3, y == -6 ? ribbonLight : ribbon);
                  v.set(bx, y, 0, y == -6 ? ribbonLight : ribbon);
               }
               v.set(bx, -6, -2, ribbon);
               v.set(bx, -6, -1, ribbon);
               v.set(bx, -5, -2, ribbonLight);
               v.set(bx, -4, -2, ribbon);
               v.set(bx, -5, -1, ribbon);
               v.set(bx, -4, -1, ribbonLight);
               v.set(bx, -3, -1, ribbon);
            }
         }
         default -> {
            WorldHats.build(style, v);
         }
      }
   }

   /**
    * Hair: a cap over the top, sides and back of the head, locks over the forehead ({x, y} on the front), and spikes
    * ({base x, y, z, tip x, y, z, base radius}) that taper to a lighter tip.
    */
   private static void hair(Voxels v, float[][] spikes, int[][] locks, int base, int dark, int tip) {
      Voxels.Color col = (x, y, z, t) -> t > 0.72F ? tip : Voxels.hash(x + 3, y * 5, z - 7) < 0.3F ? dark : base;
      v.box(-5, -10, -5, 5, 0, 5, (x, y, z, t) -> {
         boolean inX = x >= -4 && x < 4, inZ = z >= -4 && z < 4;
         if (inX && inZ && y >= -8) return 0;
         if (y == -10 && !(inX && inZ)) return 0;
         boolean front = z == -5, sideX = x == -5 || x == 4, backZ = z == 4;
         if (front && y > -8) return 0;
         if (sideX && !backZ && y > (z <= -2 ? -5 : -2)) return 0;
         return Voxels.hash(x + 3, y * 5, z - 7) < 0.3F ? dark : base;
      });
      for (int[] l : locks) v.set(l[0], l[1], -5, Voxels.hash(l[0], l[1], 5) < 0.3F ? dark : base);
      for (float[] s : spikes) v.tube(new float[][]{{s[0], s[1], s[2], s[6]}, {s[3], s[4], s[5], 0.35F}}, col);
   }

   private static void nose(Voxels v) {
      v.ellipsoid(0, -3.4F, -5.0F, 1.4F, 1.4F, 1.2F, c(0xFFFF2020));
   }

   /** Signed distance to a triangle in the xz plane (negative inside). */
   private static float triDist(float px, float pz, float[][] t) {
      float best = Float.MAX_VALUE;
      boolean inside = true;
      for (int i = 0; i < 3; i++) {
         float[] a = t[i], b = t[(i + 1) % 3];
         float ex = b[0] - a[0], ez = b[1] - a[1];
         float cross = ex * (pz - a[1]) - ez * (px - a[0]);
         if (cross > 0) inside = false;
         float s = Math.max(0.0F, Math.min(1.0F, ((px - a[0]) * ex + (pz - a[1]) * ez) / (ex * ex + ez * ez)));
         float dx = a[0] + ex * s - px, dz = a[1] + ez * s - pz;
         best = Math.min(best, (float)Math.sqrt(dx * dx + dz * dz));
      }
      return inside ? -best : best;
   }
}
