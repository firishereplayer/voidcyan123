package com.voidcyan.client.cosmetic;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

/** Small wireframe / billboard helpers shared by the companion and the environment orbs. */
public final class GlowShapes {
   public static final int FULL_BRIGHT = 15728880;

   private GlowShapes() {
   }

   public static void line(VertexConsumer vc, MatrixStack.Entry e, float x1, float y1, float z1, float x2, float y2, float z2, int argb, float width) {
      float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 1.0E-5F) return;
      dx /= len;
      dy /= len;
      dz /= len;
      vc.vertex(e, x1, y1, z1).color(argb).normal(e, dx, dy, dz).lineWidth(width);
      vc.vertex(e, x2, y2, z2).color(argb).normal(e, dx, dy, dz).lineWidth(width);
   }

   private static final float[][] CUBE = {
      {-1, -1, -1}, {1, -1, -1}, {1, -1, 1}, {-1, -1, 1}, {-1, 1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}
   };
   private static final int[][] CUBE_EDGES = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   private static final float[][] OCTA = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
   private static final int[][] OCTA_EDGES = {{0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {1, 3}, {1, 4}, {1, 5}, {2, 4}, {4, 3}, {3, 5}, {5, 2}};

   public static void cube(VertexConsumer vc, MatrixStack.Entry e, float h, int argb, float width) {
      for (int[] ed : CUBE_EDGES) {
         float[] a = CUBE[ed[0]], b = CUBE[ed[1]];
         line(vc, e, a[0] * h, a[1] * h, a[2] * h, b[0] * h, b[1] * h, b[2] * h, argb, width);
      }
   }

   public static void octa(VertexConsumer vc, MatrixStack.Entry e, float h, int argb, float width) {
      for (int[] ed : OCTA_EDGES) {
         float[] a = OCTA[ed[0]], b = OCTA[ed[1]];
         line(vc, e, a[0] * h, a[1] * h * 1.3F, a[2] * h, b[0] * h, b[1] * h * 1.3F, b[2] * h, argb, width);
      }
   }

   /** Circle in the local XZ plane. */
   public static void ring(VertexConsumer vc, MatrixStack.Entry e, float r, int segments, int argb, float width) {
      float px = r, pz = 0;
      for (int i = 1; i <= segments; i++) {
         double a = Math.PI * 2 * i / segments;
         float x = (float)Math.cos(a) * r, z = (float)Math.sin(a) * r;
         line(vc, e, px, 0, pz, x, 0, z, argb, width);
         px = x;
         pz = z;
      }
   }

   /** Latitude / longitude wire sphere. */
   public static void sphere(VertexConsumer vc, MatrixStack.Entry e, float r, int argb, float width) {
      int seg = 16;
      for (int lat = -1; lat <= 1; lat++) {
         float y = r * 0.5F * lat;
         float rr = (float)Math.sqrt(Math.max(0.0F, r * r - y * y));
         float px = rr, pz = 0;
         for (int i = 1; i <= seg; i++) {
            double a = Math.PI * 2 * i / seg;
            float x = (float)Math.cos(a) * rr, z = (float)Math.sin(a) * rr;
            line(vc, e, px, y, pz, x, y, z, argb, width);
            px = x;
            pz = z;
         }
      }
      for (int m = 0; m < 4; m++) {
         double phi = Math.PI * m / 4;
         float cx = (float)Math.cos(phi), cz = (float)Math.sin(phi);
         float py = r, pr = 0;
         for (int i = 1; i <= seg; i++) {
            double a = Math.PI * 2 * i / seg;
            float y = (float)Math.cos(a) * r, rr = (float)Math.sin(a) * r;
            line(vc, e, cx * pr, py, cz * pr, cx * rr, y, cz * rr, argb, width);
            py = y;
            pr = rr;
         }
      }
   }

   /** Double-sided textured square in the local XY plane (call after facing the camera for a billboard). */
   public static void quad(VertexConsumer vc, MatrixStack.Entry e, float hw, float hh, int argb, int light) {
      vc.vertex(e, -hw, -hh, 0).color(argb).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, hw, -hh, 0).color(argb).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, hw, hh, 0).color(argb).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, -hw, hh, 0).color(argb).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, -hw, hh, 0).color(argb).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, hw, hh, 0).color(argb).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, hw, -hh, 0).color(argb).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, -hw, -hh, 0).color(argb).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
   }

   /** Double-sided textured rectangle from (x0, y0) to (x1, y1) in the local XY plane with explicit UVs. */
   public static void rect(VertexConsumer vc, MatrixStack.Entry e, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb, int light) {
      vc.vertex(e, x0, y1, 0).color(argb).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, x1, y1, 0).color(argb).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, x1, y0, 0).color(argb).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, x0, y0, 0).color(argb).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      vc.vertex(e, x0, y0, 0).color(argb).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, x1, y0, 0).color(argb).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, x1, y1, 0).color(argb).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
      vc.vertex(e, x0, y1, 0).color(argb).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, -1);
   }
}
