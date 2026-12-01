package com.voidcyan.client.cosmetic;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

/**
 * Demon horns and tail as tapered tubes along a curve, in model space: blocks, y pointing down, -z is where the
 * player faces. Horns are relative to the head part (top of the head at y = -0.5), the tail to the body part
 * (neck at y = 0, waist at 0.75, back at z = 0.125). The wardrobe icons are painted from the same curves.
 */
final class DemonParts {
   static final int SEG = 14;

   private DemonParts() {
   }

   /** {x, y, z, radius} at t (0 base, 1 tip) of the horn on side s (+1 / -1). */
   static float[] horn(int style, int s, float t) {
      switch (style) {
         case 1 -> {
            // Ram: curls back, down past the ear and forward again
            double th = t * 1.75 * Math.PI;
            float r = 0.17F * (1.0F - 0.4F * t);
            return new float[]{s * (0.24F + 0.10F * t), -0.30F - r * (float)Math.cos(th), 0.06F + r * (float)Math.sin(th), 0.068F * (1.0F - t) + 0.02F};
         }
         case 4 -> {
            // Reaper: long and black, out of the temples, sweeping back and curling up at the tip
            return new float[]{s * (0.24F + 0.22F * t), -0.40F - 0.30F * t - 0.22F * t * t, -0.02F + 0.34F * t - 0.06F * t * t, 0.075F * (1.0F - t) + 0.012F};
         }
         case 2 -> {
            // Imp: two little red nubs
            return new float[]{s * (0.14F + 0.05F * t), -0.5F - 0.17F * t, -0.14F - 0.04F * t + 0.06F * t * t, 0.045F * (1.0F - t) + 0.008F};
         }
         default -> {
            // Demon (and the taller Hellfire): out, up, then sweeping back
            float k = style == 3 ? 1.3F : 1.0F;
            return new float[]{s * (0.16F + k * (0.20F * t + 0.05F * t * t)), -0.48F - k * (0.38F * t - 0.06F * t * t), -0.08F + k * 0.30F * t * t,
               (style == 3 ? 0.085F : 0.075F) * (1.0F - t) + 0.012F};
         }
      }
   }

   static int hornColor(int style, float t, int k) {
      int c = switch (style) {
         case 1 -> CosmeticTextures.mix(0x5A4A36, 0xD8CBB0, t);
         case 2 -> CosmeticTextures.mix(0x8A1010, 0xFF4A3A, t);
         case 3 -> CosmeticTextures.mix(0x0C0606, 0x2A0808, t);
         case 4 -> t < 0.8F ? CosmeticTextures.mix(0x0A0A0E, 0x26262E, t / 0.8F) : CosmeticTextures.mix(0x26262E, 0x8A8A96, (t - 0.8F) / 0.2F);
         default -> t < 0.85F ? CosmeticTextures.mix(0x1A0A0C, 0x4A0A10, t) : CosmeticTextures.mix(0x4A0A10, 0xC01818, (t - 0.85F) / 0.15F);
      };
      // Ridges
      if (style != 2 && (k & 1) == 0) c = CosmeticTextures.shade(c, 0.8F);
      return c;
   }

   /** Glow drawn over the horn (additive), or 0. Hellfire tips burn; the rest only for its cracks. */
   static int hornGlow(int style, float t, int k) {
      if (style == 4) return t > 0.86F ? CosmeticTextures.mix(0x3AD8FF, 0xC8F8FF, (t - 0.86F) / 0.14F) : 0;
      if (style != 3) return 0;
      if (t > 0.6F) return CosmeticTextures.mix(0xFF4A10, 0xFFD84A, (t - 0.6F) / 0.4F);
      return k % 3 == 1 ? CosmeticTextures.shade(0xFF4A10, 0.45F) : 0;
   }

   /** {x, y, z, radius} of the tail at t; sways with time and swings more while walking. */
   static float[] tail(float t, float time, float swing) {
      float sway = ((float)Math.sin(time * 2.2F + t * 2.6F) * 0.10F + swing) * t;
      return new float[]{sway, 0.70F + 0.68F * t - 0.58F * t * t, 0.12F + 0.62F * t + 0.04F * (float)Math.sin(time * 1.7F + t * 3.0F) * t,
         0.034F * (1.0F - t) + 0.012F};
   }

   static int tailColor(int style, float t) {
      return switch (style) {
         case 1 -> CosmeticTextures.mix(0x0E0406, 0x3A080C, t);
         case 2 -> CosmeticTextures.mix(0x0C0606, 0x2A0808, t);
         default -> CosmeticTextures.mix(0x140608, 0x5A0C10, t);
      };
   }

   static int spadeColor(int style) {
      return style == 1 ? 0x6A0A10 : style == 2 ? 0x1A0606 : 0x8A1018;
   }

   // ---- drawing ----

   @SuppressWarnings("unchecked")
   private static final java.util.List<float[]>[] HORN_MODELS = new java.util.List[Cosmetics.HORNS.length];
   @SuppressWarnings("unchecked")
   private static final java.util.List<float[]>[] HORN_GLOW = new java.util.List[Cosmetics.HORNS.length];

   /** Both horns as pixel cubes along their curves (built once). */
   static java.util.List<float[]> hornModel(int style) {
      if (HORN_MODELS[style] == null) {
         Voxels v = new Voxels();
         for (int s = -1; s <= 1; s += 2) {
            float[][] pts = new float[SEG + 1][];
            for (int k = 0; k <= SEG; k++) {
               float[] p = horn(style, s, k / (float)SEG);
               pts[k] = new float[]{p[0] * 16.0F, p[1] * 16.0F, p[2] * 16.0F, Math.max(0.9F, p[3] * 16.0F)};
            }
            v.tube(pts, (x, y, z, t) -> {
               int k = Math.round(t * SEG);
               int g = hornGlow(style, t, k);
               if (g != 0 && t > 0.6F) return 0xFE000000 | g;
               return 0xFF000000 | hornColor(style, t, Math.floorMod(y, 2) == 0 ? 0 : 1);
            });
         }
         java.util.List<float[]> q = new java.util.ArrayList<>(), g = new java.util.ArrayList<>();
         v.mesh(q, g);
         HORN_MODELS[style] = q;
         HORN_GLOW[style] = g;
      }
      return HORN_MODELS[style];
   }

   static java.util.List<float[]> hornGlowModel(int style) {
      hornModel(style);
      return HORN_GLOW[style];
   }

   static void drawTail(VertexConsumer vc, MatrixStack.Entry e, int style, float time, float swing, int light, boolean glow) {
      float[] prev = tail(0.0F, time, swing);
      float[] last = prev;
      for (int k = 1; k <= SEG; k++) {
         float t0 = (k - 1) / (float)SEG, t = k / (float)SEG;
         float[] p = tail(t, time, swing);
         if (glow) {
            if (style == 2 && t > 0.7F) {
               int g = 0xFF000000 | CosmeticTextures.mix(0xFF4A10, 0xFFC040, (t - 0.7F) / 0.3F);
               tube(vc, e, prev, p, prev[3] * 1.2F, p[3] * 1.2F, g, g, 0xF000F0);
            }
         } else {
            tube(vc, e, prev, p, prev[3], p[3], 0xFF000000 | tailColor(style, t0), 0xFF000000 | tailColor(style, t), light);
            // Spiked: little thorns along the top
            if (style == 1 && k % 3 == 0 && k < SEG) {
               float[] tip = {p[0], p[1] - 0.07F, p[2] + 0.025F};
               tube(vc, e, p, tip, 0.018F, 0.002F, 0xFF3A080C, 0xFF8A1A1A, light);
            }
         }
         last = prev;
         prev = p;
      }
      // Spade at the tip, flat across the tail's direction
      boolean spadeGlow = style == 2;
      if (glow != spadeGlow) return;
      int col = 0xFF000000 | (spadeGlow ? 0xFF7A1A : spadeColor(style));
      Vector3f d = new Vector3f(prev[0] - last[0], prev[1] - last[1], prev[2] - last[2]).normalize();
      Vector3f u = new Vector3f(d).cross(0.0F, 1.0F, 0.0F);
      if (u.lengthSquared() < 1.0E-5F) u.set(1.0F, 0.0F, 0.0F);
      u.normalize();
      Vector3f n = new Vector3f(d).cross(u).normalize();
      float size = style == 1 ? 1.15F : 1.0F;
      float[][] pts = {{0.13F, 0.0F}, {0.0F, 0.075F}, {0.03F, 0.0F}, {0.0F, -0.075F}};
      int lit = spadeGlow ? 0xF000F0 : light;
      for (int side = -1; side <= 1; side += 2) {
         float off = side * 0.008F;
         for (int i = 0; i < 4; i++) {
            float a = pts[i][0] * size, b = pts[i][1] * size;
            FastXf.put(vc, e, prev[0] + d.x * a + u.x * b + n.x * off, prev[1] + d.y * a + u.y * b + n.y * off, prev[2] + d.z * a + u.z * b + n.z * off, col, 0.5F, 0.5F, lit,
               n.x * side, n.y * side, n.z * side);
         }
      }
   }

   /** Square tube from a to b, radius ra to rb, colored ca to cb (ARGB). */
   private static void tube(VertexConsumer vc, MatrixStack.Entry e, float[] a, float[] b, float ra, float rb, int ca, int cb, int light) {
      Vector3f d = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
      if (d.lengthSquared() < 1.0E-9F) return;
      d.normalize();
      Vector3f u = Math.abs(d.y) < 0.9F ? new Vector3f(d).cross(0.0F, 1.0F, 0.0F) : new Vector3f(d).cross(1.0F, 0.0F, 0.0F);
      u.normalize();
      Vector3f v = new Vector3f(d).cross(u).normalize();
      float[][] dirs = {{u.x, u.y, u.z}, {v.x, v.y, v.z}, {-u.x, -u.y, -u.z}, {-v.x, -v.y, -v.z}};
      // Corner i sits between side i and side i + 1
      float[][] ca4 = new float[4][3], cb4 = new float[4][3];
      for (int i = 0; i < 4; i++) {
         float[] p = dirs[i], q = dirs[(i + 1) % 4];
         for (int j = 0; j < 3; j++) {
            ca4[i][j] = a[j] + (p[j] + q[j]) * ra;
            cb4[i][j] = b[j] + (p[j] + q[j]) * rb;
         }
      }
      for (int i = 0; i < 4; i++) {
         float[] n = dirs[(i + 1) % 4];
         float[] a0 = ca4[i], a1 = ca4[(i + 1) % 4], b1 = cb4[(i + 1) % 4], b0 = cb4[i];
         vert(vc, e, a0, ca, light, n);
         vert(vc, e, a1, ca, light, n);
         vert(vc, e, b1, cb, light, n);
         vert(vc, e, b0, cb, light, n);
      }
      float[] na = {-d.x, -d.y, -d.z}, nb = {d.x, d.y, d.z};
      for (int i = 3; i >= 0; i--) vert(vc, e, ca4[i], ca, light, na);
      for (int i = 0; i < 4; i++) vert(vc, e, cb4[i], cb, light, nb);
   }

   private static void vert(VertexConsumer vc, MatrixStack.Entry e, float[] p, int argb, int light, float[] n) {
      FastXf.put(vc, e, p[0], p[1], p[2], argb, 0.5F, 0.5F, light, n[0], n[1], n[2]);
   }
}
