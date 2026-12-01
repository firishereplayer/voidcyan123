package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;

/**
 * Back items as pixel-cube models (see Voxels) in body space: pixels, y down from the neck (0) to the waist (12),
 * -z forward; the back is the plane z = 2 and the head fills x, z in [-4, 4) above y = 0, so anything reaching up
 * over the shoulders leans back or off to the side. Swords and tools run diagonally with the handle over the right
 * shoulder (-x). The Floating Rings are a part that spins around the z axis through SPIN_PIVOT.
 */
final class BackParts {
   /** Static quads and their glowing faces. */
   record Part(List<float[]> quads, List<float[]> glow) {
   }

   static final float[] SPIN_PIVOT = {0.0F, 5.5F / 16.0F, 6.5F / 16.0F};

   /** The first style built by MoreBacks. */
   static final int MORE = 23;
   private static final Part[] MODELS = new Part[Cosmetics.BACKS.length];
   private static final Part[][] ANIMS = new Part[Cosmetics.BACKS.length][];

   private BackParts() {
   }

   static Part model(int style) {
      return Tints.part(Tints.BACK, style, rawModel(style));
   }

   private static Part rawModel(int style) {
      if (MODELS[style] == null) {
         Voxels v = new Voxels();
         if (style >= MORE) MoreBacks.build(style - MORE, v);
         else build(style, v);
         MODELS[style] = part(v);
      }
      return MODELS[style];
   }

   /** How many moving parts the item has. */
   static int anims(int style) {
      return style == 7 ? 1 : style >= MORE ? MoreBacks.anims(style - MORE) : 0;
   }

   /** How moving part k moves (MoreBacks.SPIN_Z and friends). */
   static int animFlags(int style, int k) {
      return style >= MORE ? MoreBacks.flags(style - MORE, k) : MoreBacks.SPIN_Z;
   }

   /** The point moving part k turns around, in blocks. */
   static float[] animPivot(int style, int k) {
      if (style < MORE) return SPIN_PIVOT;
      float[] p = MoreBacks.pivot(style - MORE, k);
      return new float[]{p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F};
   }

   /** Worn on the front or all around (neck and belt items). */
   static boolean front(int style) {
      return style >= MORE && MoreBacks.front(style - MORE);
   }

   /** Moving part k, in your colors. */
   static Part anim(int style, int k) {
      return Tints.part(Tints.BACK, style, rawAnim(style, k));
   }

   private static Part rawAnim(int style, int k) {
      int n = anims(style);
      if (k >= n) return null;
      if (ANIMS[style] == null) ANIMS[style] = new Part[n];
      if (ANIMS[style][k] == null) {
         Voxels v = new Voxels();
         if (style >= MORE) {
            MoreBacks.buildAnim(style - MORE, k, v);
         } else {
            float cx = 0.0F, cy = 5.5F, cz = 6.5F;
            // Two dashed glowing rings, one flat to the back and one tilted, so the spin shows
            ring(v, cx, cy, cz, 6.5F, 0.0F, 0xFE00E5FF, 10);
            ring(v, cx, cy, cz, 4.6F, 1.0F, 0xFE9A5AFF, 8);
            v.ellipsoid(cx, cy, cz, 1.1F, 1.1F, 1.1F, (x, y, z, t) -> 0xFEE8FCFF);
         }
         ANIMS[style][k] = part(v);
      }
      return ANIMS[style][k];
   }

   private static Part part(Voxels v) {
      List<float[]> q = new ArrayList<>(), g = new ArrayList<>();
      v.mesh(q, g);
      return new Part(q, g);
   }

   /** Every quad of the item (rings at rest), for the wardrobe icons. */
   static void emit(int style, HatParts.Sink s) {
      for (float[] q : model(style).quads()) HatParts.emit(q, s);
      for (int k = 0; k < anims(style); k++) for (float[] q : anim(style, k).quads()) HatParts.emit(q, s);
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   // ---- items ----

   private static void build(int style, Voxels v) {
      switch (style) {
         case 0 -> {
            // Katana in its black sheath, handle over the right shoulder
            v.tube(new float[][]{{5.5F, 12.5F, 2.6F, 1.0F}, {-3.8F, -0.6F, 3.9F, 1.0F}}, (x, y, z, t) -> t < 0.05F ? 0xFFD4A82A : pick(x, y, z, 0xFF16161C, 0xFF24242E));
            v.ellipsoid(-4.2F, -1.2F, 4.0F, 1.6F, 1.6F, 0.9F, c(0xFFD4A82A));
            v.tube(new float[][]{{-4.6F, -1.8F, 4.1F, 0.9F}, {-7.0F, -5.2F, 4.6F, 0.9F}}, (x, y, z, t) -> t > 0.88F ? 0xFFD4A82A
               : Math.floorMod(x + y, 2) == 0 ? 0xFFB01A1A : 0xFF1A1A1E);
         }
         case 1 -> sword(v, new float[]{5.0F, 14.0F, 2.6F}, new float[]{-7.0F, -6.5F, 5.0F}, 3.2F, 7.0F,
            0xFF3ACAD0, 0xFF9AF0F0, false, 0xFF2A1A3A, 0xFF5A3A1A, 0xFFFFC830);
         case 2 -> {
            // Twin Swords, crossed
            sword(v, new float[]{5.0F, 12.5F, 2.6F}, new float[]{-6.5F, -4.5F, 4.4F}, 2.1F, 5.0F, 0xFFC8C8D2, 0xFFF4F4F8, false, 0xFF5A5A66, 0xFF6A4A2A, 0xFF8A8A96);
            sword(v, new float[]{-5.0F, 12.5F, 3.6F}, new float[]{6.5F, -4.5F, 5.4F}, 2.1F, 5.0F, 0xFFC8C8D2, 0xFFF4F4F8, false, 0xFF5A5A66, 0xFF6A4A2A, 0xFF8A8A96);
         }
         case 3 -> {
            // Scythe: long dark shaft, curved blade over the head
            v.tube(new float[][]{{6.0F, 14.0F, 2.6F, 0.9F}, {-5.0F, -8.5F, 5.2F, 0.9F}}, (x, y, z, t) -> Math.floorMod(x + y, 3) == 0 ? 0xFF2A1E16 : 0xFF3A2A20);
            v.tube(new float[][]{{-5.0F, -8.5F, 5.2F, 1.5F}, {-1.0F, -10.6F, 5.2F, 1.4F}, {3.0F, -10.2F, 5.2F, 1.2F}, {6.5F, -7.6F, 5.2F, 0.9F},
               {8.6F, -4.0F, 5.2F, 0.6F}}, (x, y, z, t) -> t > 0.8F ? 0xFEB06AFF : CosmeticTextures.mix(0x4A4E5A, 0xC8CCD8, t) | 0xFF000000);
            v.ellipsoid(-5.0F, -8.5F, 5.2F, 1.3F, 1.3F, 1.0F, c(0xFF6A6E7A));
         }
         case 4 -> {
            // Backpack with a bedroll and straps over the shoulders
            v.box(-4, 1, 2, 4, 11, 6, (x, y, z, t) -> y < 4 ? 0xFF6A4426 : pick(x, y, z, 0xFF7A5230, 0xFF84593A));
            v.box(-2.5F, 6, 6, 2.5F, 10, 7, c(0xFF8A5E38));
            v.box(-1, 3, 6, 1, 5, 7, c(0xFFD4A82A));
            v.tube(new float[][]{{-4.6F, 0.2F, 4.0F, 1.5F}, {4.6F, 0.2F, 4.0F, 1.5F}}, (x, y, z, t) -> x == -3 || x == 2 ? 0xFF4A3018 : 0xFF4A6A3A);
            for (int sx : new int[]{-3, 2}) {
               v.box(sx, -1, -3, sx + 1, 0, 3, c(0xFF4A3018));
               v.box(sx, 0, -3, sx + 1, 7, -2, c(0xFF4A3018));
            }
         }
         case 5 -> {
            // Jetpack: twin tanks, nozzles and flames
            for (int side = -1; side <= 1; side += 2) {
               float cx = side * 2.3F;
               v.frustum(cx, 4.3F, 10.5F, 1.0F, 2.0F, 2.0F, (x, y, z, t) -> y == 3 || y == 8 ? 0xFFE07A1A : pick(x, y, z, 0xFF9AA0A8, 0xFFA8AEB6));
               v.ellipsoid(cx, 1.0F, 4.3F, 2.0F, 1.2F, 2.0F, c(0xFFB4BAC2));
               v.frustum(cx, 4.3F, 12.0F, 10.5F, 1.6F, 1.2F, c(0xFF3A3A40));
               v.frustum(cx, 4.3F, 14.5F, 12.0F, 0.6F, 1.4F, (x, y, z, t) -> y >= 13 ? 0xFEFFD24A : 0xFEFF7A1A);
            }
            v.box(-1, 3, 2, 1, 8, 4, c(0xFF6A7078));
         }
         case 6 -> {
            // Quiver of arrows
            v.tube(new float[][]{{4.0F, 11.5F, 3.2F, 1.7F}, {-3.0F, -0.5F, 4.4F, 1.6F}}, (x, y, z, t) -> t > 0.85F || t < 0.1F ? 0xFF4A3018 : 0xFF7A5230);
            int[] feather = {0xFFF4F4F4, 0xFFD0302A, 0xFFF4F4F4, 0xFF3A8AFF};
            float[][] offs = {{-0.8F, 0.0F}, {0.8F, 0.3F}, {0.0F, -0.8F}, {0.2F, 0.9F}};
            for (int k = 0; k < 4; k++) {
               float ox = offs[k][0], oz = offs[k][1];
               int fc = feather[k];
               v.tube(new float[][]{{-3.0F + ox, -0.5F, 4.4F + oz, 0.5F}, {-5.6F + ox, -5.0F - k * 0.4F, 4.9F + oz, 0.5F}},
                  (x, y, z, t) -> t > 0.55F ? fc : 0xFF8A6A3A);
            }
            v.tube(new float[][]{{-4.0F, 0.5F, -2.6F, 0.6F}, {4.0F, 11.5F, -2.6F, 0.6F}}, c(0xFF4A3018));
         }
         case 7 -> {
            // Floating Rings: all in the spinning part
         }
         case 8 -> {
            // Electric guitar
            v.ellipsoid(2.0F, 9.0F, 3.4F, 3.7F, 3.2F, 1.0F, (x, y, z, t) -> x <= 0 && y >= 8 ? 0xFFF0F0F0 : 0xFFC0201A);
            v.ellipsoid(1.2F, 5.8F, 3.4F, 2.8F, 2.4F, 1.0F, c(0xFFC0201A));
            v.tube(new float[][]{{0.5F, 5.0F, 3.6F, 0.8F}, {-5.6F, -6.0F, 4.6F, 0.8F}}, (x, y, z, t) -> Math.floorMod(y, 2) == 0 ? 0xFF8A6A3A : 0xFF6A4426);
            v.ellipsoid(-6.3F, -7.6F, 4.7F, 1.4F, 1.7F, 0.8F, c(0xFF2A1A14));
         }
         case 9 -> {
            // Round shield: wooden planks, iron rim and boss
            for (int x = -6; x < 6; x++) {
               for (int y = 0; y < 12; y++) {
                  float dx = x + 0.5F, dy = y + 0.5F - 6.0F;
                  float r = (float)Math.sqrt(dx * dx + dy * dy);
                  if (r > 5.8F) continue;
                  int col = r > 4.8F ? 0xFF8A8E96 : r < 1.4F ? 0xFFB8BCC4 : Math.floorMod(x, 3) == 0 ? 0xFF7A4E24 : 0xFF8A5A2A;
                  v.set(x, y, 2, col);
                  if (r > 4.8F || r < 1.4F) v.set(x, y, 3, col);
               }
            }
         }
         case 10 -> {
            // Turtle shell
            v.ellipsoid(0.0F, 6.0F, 2.0F, 5.2F, 6.8F, 3.8F, (x, y, z, t) -> {
               if (z < 2) return 0;
               if (z == 2) return 0xFF6A5A2A;
               int px = Math.floorDiv(x + 1, 3), py = Math.floorDiv(y + (Math.floorMod(px, 2) == 0 ? 0 : 1), 3);
               boolean seam = Math.floorMod(x + 1, 3) == 0 || Math.floorMod(y + (Math.floorMod(px, 2) == 0 ? 0 : 1), 3) == 0;
               return seam ? 0xFF2A5A2A : Voxels.hash(px, py, 4) > 0.5F ? 0xFF3A8A3A : 0xFF4A9A44;
            });
         }
         case 11 -> {
            // Battle axe with two blades
            float[] a = {5.0F, 13.5F, 2.6F}, b = {-5.0F, -6.0F, 4.6F};
            v.tube(new float[][]{{a[0], a[1], a[2], 0.9F}, {b[0], b[1], b[2], 0.9F}}, (x, y, z, t) -> Math.floorMod(x + y, 3) == 0 ? 0xFF4A3018 : 0xFF6A4426);
            shaped(v, a, b, (s, d, dz, len) -> {
               float u = (s - 1.0F) * len + 2.0F;
               float ad = Math.abs(d);
               if (Math.abs(dz) > 0.6F || ad < 0.8F || ad > 4.6F) return 0;
               if (Math.abs(u) > 1.0F + (ad - 0.8F) * 0.7F) return 0;
               return ad > 3.8F ? 0xFFE0E4EC : 0xFFA8ACB4;
            });
         }
         case 12 -> sword(v, new float[]{5.0F, 14.0F, 2.6F}, new float[]{-7.0F, -6.5F, 5.0F}, 3.2F, 6.0F,
            0xFF14101A, 0xFEFF2A1A, true, 0xFF3A0A0E, 0xFF1A1A1E, 0xFEFF4A2A);
         case 13 -> {
            // Trident
            float[] a = {4.0F, 13.5F, 2.6F}, b = {-4.5F, -6.0F, 4.6F};
            v.tube(new float[][]{{a[0], a[1], a[2], 0.8F}, {b[0], b[1], b[2], 0.8F}}, c(0xFF2A8A7A));
            shaped(v, a, b, (s, d, dz, len) -> {
               float u = (s - 1.0F) * len;
               float ad = Math.abs(d);
               if (Math.abs(dz) > 0.6F) return 0;
               if (u >= -0.5F && u <= 0.6F && ad <= 2.6F) return 0xFF3AA89A;
               boolean prong = ad <= 0.55F || Math.abs(ad - 2.2F) <= 0.5F;
               if (prong && u > 0.6F && u <= (ad <= 0.55F ? 5.0F : 3.6F)) return u > (ad <= 0.55F ? 4.0F : 2.6F) ? 0xFF9AF0E0 : 0xFF4AC8B8;
               return 0;
            });
         }
         case 14 -> {
            // Diamond pickaxe
            float[] a = {5.0F, 13.0F, 2.6F}, b = {-4.5F, -5.5F, 4.6F};
            v.tube(new float[][]{{a[0], a[1], a[2], 0.85F}, {b[0], b[1], b[2], 0.85F}}, (x, y, z, t) -> Math.floorMod(x + y, 3) == 0 ? 0xFF5A3A1A : 0xFF7A5230);
            shaped(v, a, b, (s, d, dz, len) -> {
               float u = (s - 1.0F) * len;
               if (Math.abs(dz) > 0.6F || Math.abs(d) > 6.0F) return 0;
               float bend = d * d * 0.09F;
               if (u > 0.8F - bend || u < -1.0F - bend) return 0;
               return Math.abs(d) > 4.8F ? 0xFF9AF0F0 : u > 0.0F - bend ? 0xFF4AD8DE : 0xFF2AA8B0;
            });
         }
         case 15 -> sword(v, new float[]{5.0F, 14.0F, 2.6F}, new float[]{-7.0F, -6.5F, 5.0F}, 3.2F, 7.0F,
            0xFFFFF4D8, 0xFEFFE27A, false, 0xFFD4A82A, 0xFFF4F4F4, 0xFEFFF0B0);
         case 16 -> {
            // Harp: golden frame, silver strings
            int gold = 0xFFE0B030;
            v.tube(new float[][]{{-3.5F, 11.5F, 3.0F, 1.1F}, {3.5F, 1.0F, 3.0F, 1.1F}}, (x, y, z, t) -> Math.floorMod(x + y, 3) == 0 ? 0xFFC8962A : gold);
            v.tube(new float[][]{{3.5F, 1.0F, 3.0F, 0.9F}, {1.0F, 0.6F, 3.0F, 0.9F}, {-1.5F, 1.4F, 3.0F, 0.9F}, {-4.0F, 0.8F, 3.0F, 0.9F}}, c(gold));
            v.tube(new float[][]{{-4.0F, 0.8F, 3.0F, 0.9F}, {-4.4F, 6.0F, 3.0F, 0.9F}, {-3.5F, 11.5F, 3.0F, 0.9F}}, c(0xFFF0C850));
            for (int x = -3; x <= 2; x++) {
               float top = 1.0F + (x < -1 ? 0.6F : 0.0F);
               float bottom = 11.5F - (x + 3.5F) * (10.5F / 7.0F);
               for (int y = (int)Math.ceil(top + 0.6F); y < (int)Math.floor(bottom); y++) v.set(x, y, 3, 0xFFE8EAF0);
            }
         }
         case Cosmetics.BACK_STAFF -> {
            // Cloud Staff: a long red lacquered staff with banded gold caps
            v.tube(new float[][]{{7.0F, 15.0F, 2.6F, 0.9F}, {-6.5F, -9.0F, 5.2F, 0.9F}}, (x, y, z, t) -> {
               if (t < 0.09F || t > 0.91F) return Math.abs(t - 0.5F) > 0.47F ? 0xFFF4D060 : 0xFFE0B030;
               if (t < 0.11F || t > 0.89F) return 0xFFB08018;
               return Voxels.hash(x, y * 3, z) < 0.3F ? 0xFFA81414 : 0xFFC41C1C;
            });
         }
         case Cosmetics.BACK_CLEAVER -> {
            // Giant Cleaver: a huge broad blade with a flat spine, a bright edge and a wrapped grip over the shoulder
            shaped(v, new float[]{5.5F, 15.0F, 2.6F}, new float[]{-6.5F, -6.5F, 5.0F}, (s, d, dz, len) -> {
               if (s < 0.0F || s > 1.0F) return 0;
               if (s <= 0.70F) {
                  if (Math.abs(dz) > 0.6F || d < -1.6F || d > 3.6F) return 0;
                  if (s < 0.06F && d > 3.6F - (0.06F - s) * 60.0F) return 0;
                  return d > 2.6F ? 0xFFE8ECF2 : d < -0.8F ? 0xFF6E747E : Voxels.hash((int)(s * 40), (int)d, 3) < 0.25F ? 0xFF9AA0AA : 0xFFAAB0BA;
               }
               if (s <= 0.74F) return d >= -2.0F && d <= 4.0F && Math.abs(dz) <= 0.9F ? 0xFF2A2A30 : 0;
               if (s <= 0.95F) return Math.abs(d) <= 0.6F && Math.abs(dz) <= 0.6F ? (Math.floorMod((int)(s * len), 2) == 0 ? 0xFF2A2A30 : 0xFFE8E4DA) : 0;
               return Math.abs(d) <= 1.0F && Math.abs(dz) <= 0.8F ? 0xFF8A909A : 0;
            });
         }
         case Cosmetics.BACK_SWORDS -> {
            // Three Swords: three sheathed katanas fanned across the back, each with its own color
            katana(v, new float[]{6.0F, 13.0F, 2.6F}, new float[]{-3.8F, -0.6F, 3.4F}, new float[]{-7.0F, -5.2F, 4.0F}, 0xFF1A2A5A, 0xFFE8E4DA, 0xFF1A2A5A);
            katana(v, new float[]{1.0F, 14.5F, 3.8F}, new float[]{-1.0F, -1.5F, 4.6F}, new float[]{-2.0F, -7.5F, 5.2F}, 0xFF4A1A6A, 0xFF16161C, 0xFFB08AD8);
            katana(v, new float[]{-5.5F, 12.5F, 5.0F}, new float[]{3.6F, -0.8F, 5.6F}, new float[]{6.6F, -5.0F, 6.0F}, 0xFF16161C, 0xFFB01A1A, 0xFF16161C);
         }
         case Cosmetics.BACK_SHURIKEN -> {
            // Giant Shuriken: four swept steel blades round a hub, flat on the back
            float cx = 0.0F, cy = 5.5F;
            for (int x = -9; x < 9; x++) {
               for (int y = -4; y < 15; y++) {
                  float dx = x + 0.5F - cx, dy = y + 0.5F - cy;
                  float r = (float)Math.sqrt(dx * dx + dy * dy);
                  if (r > 8.6F) continue;
                  if (r < 1.0F) continue;
                  if (r < 2.2F) {
                     v.set(x, y, 3, 0xFF3A3E46);
                     v.set(x, y, 2, 0xFF3A3E46);
                     continue;
                  }
                  float a = (float)Math.atan2(dy, dx);
                  boolean blade = false, edge = false;
                  for (int k = 0; k < 4; k++) {
                     float c = k * (float)Math.PI / 2.0F + r * 0.09F;
                     float da = (float)Math.abs(Math.IEEEremainder(a - c, Math.PI * 2.0));
                     float half = 0.62F * (1.0F - r / 9.5F) + 0.05F;
                     if (da < half) {
                        blade = true;
                        edge = da > half - 0.16F || r > 7.6F;
                     }
                  }
                  if (blade) v.set(x, y, 3, edge ? 0xFFE8ECF2 : r < 3.4F ? 0xFF6E747E : 0xFFA8AEB8);
               }
            }
            // A leather strap holding it on
            v.tube(new float[][]{{-4.0F, 0.5F, -2.6F, 0.6F}, {4.0F, 11.5F, -2.6F, 0.6F}}, c(0xFF4A3018));
         }
         case Cosmetics.BACK_BROOM -> {
            // Witch Broom: a crooked dark stick, a bound bundle of straw at the bottom
            v.tube(new float[][]{{3.4F, 8.8F, 3.2F, 0.7F}, {0.0F, 3.0F, 3.8F, 0.7F}, {-3.0F, -2.5F, 4.2F, 0.7F}, {-6.5F, -8.5F, 4.8F, 0.75F}},
               (x, y, z, t) -> Voxels.hash(x, y, z) < 0.2F ? 0xFF2A1A10 : 0xFF4A3018);
            v.tube(new float[][]{{3.2F, 8.4F, 3.2F, 1.1F}, {4.6F, 10.8F, 3.0F, 1.6F}, {6.6F, 15.0F, 2.8F, 2.6F}},
               (x, y, z, t) -> t < 0.14F ? 0xFF6A2A9A : Voxels.hash(x, y, z) < 0.35F ? 0xFFB08A3A : 0xFFD0AA50);
         }
         case Cosmetics.BACK_COFFIN -> {
            // Coffin: dark wood, wide at the shoulders, a silver cross on the lid
            for (int y = -1; y <= 14; y++) {
               float hw = y <= 3 ? 2.5F + (y + 1) * 0.5F : 4.5F - (y - 3) * (2.0F / 11.0F);
               for (int x = -5; x < 5; x++) {
                  float d = Math.abs(x + 0.5F);
                  if (d > hw) continue;
                  boolean edge = d > hw - 1.0F || y == -1 || y == 14;
                  for (int z = 2; z <= 3; z++) v.set(x, y, z, edge ? 0xFF5A3A22 : Voxels.hash(x, y * 3, z) < 0.3F ? 0xFF3A2416 : 0xFF46301E);
               }
            }
            for (int y = 1; y <= 9; y++) v.set(-1, y, 4, 0xFFC8CCD4);
            for (int y = 1; y <= 9; y++) v.set(0, y, 4, 0xFFB0B4BC);
            for (int x = -3; x <= 2; x++) v.set(x, 3, 4, x == -3 || x == 2 ? 0xFFB0B4BC : 0xFFC8CCD4);
         }
         default -> {
         }
      }
   }

   /** A sheathed katana: the sheath from its end to the mouth, a guard, a wrapped grip out to the handle's end. */
   private static void katana(Voxels v, float[] end, float[] mouth, float[] handle, int sheath, int wrap, int wrapDark) {
      v.tube(new float[][]{{end[0], end[1], end[2], 0.95F}, {mouth[0], mouth[1], mouth[2], 0.95F}}, (x, y, z, t) -> t < 0.05F ? 0xFFD4A82A : pick(x, y, z, sheath, CosmeticTextures.shade(sheath & 0xFFFFFF, 1.25F) | 0xFF000000));
      float dx = handle[0] - mouth[0], dy = handle[1] - mouth[1], dz = handle[2] - mouth[2];
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      float gx = mouth[0] + dx / len * 0.6F, gy = mouth[1] + dy / len * 0.6F, gz = mouth[2] + dz / len * 0.6F;
      v.ellipsoid(gx, gy, gz, 1.5F, 1.5F, 0.9F, c(0xFFD4A82A));
      v.tube(new float[][]{{gx + dx / len * 0.7F, gy + dy / len * 0.7F, gz + dz / len * 0.7F, 0.85F}, {handle[0], handle[1], handle[2], 0.85F}},
         (x, y, z, t) -> t > 0.9F ? 0xFFD4A82A : Math.floorMod(x + y, 2) == 0 ? wrap : wrapDark);
   }

   private static int pick(int x, int y, int z, int a, int b) {
      return Voxels.hash(x + 7, y * 3, z - 11) < 0.3F ? b : a;
   }

   // ---- helpers ----

   private interface Shape {
      /** Color at s (0..1 from a to b, beyond 1 past b), d across (in the xy plane), dz through; 0 = empty. */
      int at(float s, float d, float dz, float len);
   }

   /** Fills cells by their position in the frame of the line a to b (across = in the back's plane, through = depth). */
   private static void shaped(Voxels v, float[] a, float[] b, Shape shape) {
      float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      float[] dir = {dx / len, dy / len, dz / len};
      // across = dir x z, through = across x dir
      float[] across = {dir[1], -dir[0], 0.0F};
      float al = (float)Math.sqrt(across[0] * across[0] + across[1] * across[1]);
      across[0] /= al;
      across[1] /= al;
      float[] thr = {across[1] * dir[2] - across[2] * dir[1], across[2] * dir[0] - across[0] * dir[2], across[0] * dir[1] - across[1] * dir[0]};
      float pad = 8.0F;
      int x0 = (int)Math.floor(Math.min(a[0], b[0]) - pad), x1 = (int)Math.ceil(Math.max(a[0], b[0]) + pad);
      int y0 = (int)Math.floor(Math.min(a[1], b[1]) - pad), y1 = (int)Math.ceil(Math.max(a[1], b[1]) + pad);
      int z0 = (int)Math.floor(Math.min(a[2], b[2]) - 3), z1 = (int)Math.ceil(Math.max(a[2], b[2]) + 3);
      for (int x = x0; x <= x1; x++) {
         for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
               float px = x + 0.5F - a[0], py = y + 0.5F - a[1], pz = z + 0.5F - a[2];
               float s = (px * dir[0] + py * dir[1] + pz * dir[2]) / len;
               float d = px * across[0] + py * across[1] + pz * across[2];
               float t = px * thr[0] + py * thr[1] + pz * thr[2];
               int col = shape.at(s, d, t, len);
               if (col != 0) v.set(x, y, z, col);
            }
         }
      }
   }

   /** A sword from its tip (a) to its pommel (b): blade, crossguard, wrapped grip and pommel. */
   private static void sword(Voxels v, float[] tip, float[] pommel, float bladeW, float guardW, int core, int edge, boolean glowRunes, int guard, int grip,
                             int knob) {
      shaped(v, tip, pommel, (s, d, dz, len) -> {
         float ad = Math.abs(d);
         if (s < 0.0F || s > 1.0F) return 0;
         if (s <= 0.70F) {
            float hw = bladeW / 2.0F * Math.min(1.0F, 0.25F + s / 0.14F);
            if (ad > hw || Math.abs(dz) > 0.55F) return 0;
            if (ad > hw - 0.9F) return edge;
            if (glowRunes && Math.floorMod((int)(s * len), 3) == 0) return 0xFEFF4A2A;
            return core;
         }
         if (s <= 0.74F) return ad <= guardW / 2.0F && Math.abs(dz) <= 0.9F ? guard : 0;
         if (s <= 0.94F) return ad <= 0.6F && Math.abs(dz) <= 0.6F ? (Math.floorMod((int)(s * len), 2) == 0 ? grip : CosmeticTextures.shade(grip & 0xFFFFFF, 1.3F) | 0xFF000000) : 0;
         return ad <= 1.0F && Math.abs(dz) <= 0.8F ? knob : 0;
      });
   }

   /** A dashed ring in the back's plane, tilted by `tilt` radians around the vertical axis. */
   private static void ring(Voxels v, float cx, float cy, float cz, float r, float tilt, int color, int dashes) {
      int steps = 160;
      for (int i = 0; i < steps; i++) {
         double a = i * Math.PI * 2 / steps;
         if (((int)(a / (Math.PI * 2) * dashes * 2) & 1) == 1) continue;
         float lx = (float)Math.cos(a) * r, ly = (float)Math.sin(a) * r;
         float x = cx + lx * (float)Math.cos(tilt), z = cz + lx * (float)Math.sin(tilt), y = cy + ly;
         v.set((int)Math.floor(x), (int)Math.floor(y), (int)Math.floor(z), color);
      }
   }
}
