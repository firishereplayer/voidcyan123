package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;

/**
 * Halos as pixel-cube rings (see Voxels) in head space, floating about four pixels over the head and drawn full
 * bright. Ring, Double, Thorns and Stars are white and take the cosmetic color when drawn; Demon, Golden Rays and
 * Crown of Light keep their own colors.
 */
final class HaloParts {
   @SuppressWarnings("unchecked")
   private static final List<float[]>[] MODELS = new List[Cosmetics.HALOS.length];

   private HaloParts() {
   }

   /** True for halos drawn in their own colors rather than the cosmetic color. */
   static boolean fixedColor(int style) {
      return style >= Cosmetics.HALO_DEMON && style < Cosmetics.HALO_HOLO;
   }

   static List<float[]> model(int style) {
      if (MODELS[style] == null) {
         Voxels v = new Voxels();
         build(style, v);
         List<float[]> q = new ArrayList<>();
         v.mesh(q, null);
         MODELS[style] = q;
      }
      return MODELS[style];
   }

   static void emit(int style, HatParts.Sink s) {
      for (float[] q : model(style)) HatParts.emit(q, s);
   }

   private static final int Y = -13;

   /** A one-cube-thick ring of radius r at height y. */
   private static void ring(Voxels v, float r, int y, int color) {
      int n = (int)Math.ceil(r) + 1;
      for (int x = -n; x < n; x++) {
         for (int z = -n; z < n; z++) {
            float dx = x + 0.5F, dz = z + 0.5F;
            float d = (float)Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(d - r) <= 0.55F) v.set(x, y, z, color);
         }
      }
   }

   /** A ring of radius r broken into `dashes` arcs, each filling `duty` of its share of the circle. */
   private static void dashedRing(Voxels v, float r, int y, int color, int dashes, float duty) {
      int n = (int)Math.ceil(r) + 1;
      for (int x = -n; x < n; x++) {
         for (int z = -n; z < n; z++) {
            float dx = x + 0.5F, dz = z + 0.5F;
            float d = (float)Math.sqrt(dx * dx + dz * dz);
            double f = (Math.atan2(dz, dx) / (Math.PI * 2) + 1.0) * dashes % 1.0;
            if (Math.abs(d - r) <= 0.55F && f < duty) v.set(x, y, z, color);
         }
      }
   }

   /**
    * Pixel Holo: drawn see-through and full bright, with a bright band sweeping around the ring and a short flicker now
    * and then, like a hologram. tint is the cosmetic color.
    */
   static void drawHolo(List<float[]> quads, net.minecraft.client.render.VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry e, int tint, float time) {
      float sweep = time * 2.4F, flicker = holoFlicker(time);
      for (float[] q : quads) {
         float cx = (q[0] + q[3] + q[6] + q[9]) / 4.0F, cz = (q[2] + q[5] + q[8] + q[11]) / 4.0F;
         double d = Math.atan2(cz, cx) - sweep;
         d = Math.atan2(Math.sin(d), Math.cos(d));
         float band = (float)Math.exp(-d * d * 2.5);
         int base = Float.floatToRawIntBits(q[12]);
         float k = (base & 255) / 255.0F;
         int r = (int)(((tint >> 16 & 255) * k) * (1.0F - band * 0.6F) + 255 * band * 0.6F);
         int g = (int)(((tint >> 8 & 255) * k) * (1.0F - band * 0.6F) + 255 * band * 0.6F);
         int b = (int)(((tint & 255) * k) * (1.0F - band * 0.6F) + 255 * band * 0.6F);
         int a = (int)((0x88 + band * 0x70) * flicker);
         int col = a << 24 | r << 16 | g << 8 | b;
         for (int i = 0; i < 4; i++) {
            vc.vertex(e, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(col).texture(0.5F, 0.5F).overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV)
               .light(0xF000F0).normal(e, q[13], q[14], q[15]);
         }
      }
   }

   /** 1, dipping briefly about every four seconds (a hologram losing signal). */
   static float holoFlicker(float time) {
      float t = time % 4.3F;
      return t < 0.08F || t > 0.14F && t < 0.19F ? 0.45F : 1.0F;
   }

   /** Cells at angle a, radius r (pixels), height y. */
   private static void at(Voxels v, double a, float r, int y, int color) {
      v.set((int)Math.floor(Math.cos(a) * r), y, (int)Math.floor(Math.sin(a) * r), color);
   }

   private static void build(int style, Voxels v) {
      int white = 0xFFFFFFFF, soft = 0xFFE4E4E4;
      switch (style) {
         case 1 -> {
            ring(v, 5.0F, Y, white);
            ring(v, 3.3F, Y - 1, soft);
         }
         case 2 -> {
            ring(v, 4.6F, Y, white);
            for (int k = 0; k < 12; k++) {
               double a = k * Math.PI / 6;
               at(v, a, 5.6F, Y - (k & 1), soft);
               at(v, a, 6.5F, Y - (k & 1), white);
            }
         }
         case 3 -> {
            ring(v, 4.6F, Y, white);
            for (int k = 0; k < 4; k++) {
               double a = k * Math.PI / 2 + Math.PI / 4;
               int x = (int)Math.floor(Math.cos(a) * 4.6), z = (int)Math.floor(Math.sin(a) * 4.6);
               v.set(x, Y - 1, z, white);
               v.set(x, Y - 2, z, white);
               v.set(x + 1, Y - 1, z, soft);
               v.set(x - 1, Y - 1, z, soft);
               v.set(x, Y - 1, z + 1, soft);
               v.set(x, Y - 1, z - 1, soft);
            }
         }
         case Cosmetics.HALO_DEMON -> {
            ring(v, 4.6F, Y, 0xFFB01A14);
            for (int k = 0; k < 8; k++) {
               double a = k * Math.PI / 4;
               at(v, a, 4.6F, Y - 1, 0xFFE02A1A);
               at(v, a, 4.6F, Y - 2, 0xFFFF5A2A);
            }
         }
         case 5 -> {
            // Golden Rays
            ring(v, 4.6F, Y, 0xFFFFC830);
            for (int k = 0; k < 8; k++) {
               double a = k * Math.PI / 4 + Math.PI / 8;
               at(v, a, 5.7F, Y, 0xFFFFD866);
               at(v, a, 6.8F, Y, 0xFFFFF0B0);
            }
         }
         case 6 -> {
            // Crown of Light: pillars of light rising from a gold ring
            ring(v, 4.6F, Y, 0xFFFFD24A);
            for (int k = 0; k < 10; k++) {
               double a = k * Math.PI / 5;
               int h = 1 + (k % 3 == 0 ? 2 : k % 2);
               for (int i = 1; i <= h; i++) at(v, a, 4.6F, Y - i, i == h ? 0xFFFFFFFF : 0xFFFFF0C0);
            }
         }
         case Cosmetics.HALO_PIXEL_HOLO -> {
            // A dashed outer ring around a solid inner one, with ticks between them
            dashedRing(v, 5.4F, Y, white, 10, 0.62F);
            ring(v, 3.6F, Y, soft);
            for (int k = 0; k < 4; k++) at(v, k * Math.PI / 2, 4.5F, Y, white);
         }
         default -> ring(v, 4.6F, Y, white);
      }
   }
}
