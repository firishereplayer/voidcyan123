package com.voidcyan.client.cosmetic;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

/**
 * One wing as a pixel-art sprite extruded one pixel thick, the way Minecraft builds held items: the texture on the
 * front and back, and a side face along every pixel edge that borders a transparent pixel (colored by that pixel).
 */
final class WingModel {
   private WingModel() {
   }

   private static final FastXf XF = new FastXf();

   /** In the wing's plane: x from 0 out to side * size, y (down) from -0.3 * size to 0.7 * size. */
   static void draw(VertexConsumer vc, MatrixStack.Entry e, int[] px, int side, float size, int color, int light, boolean flatOnly) {
      XF.set(e, com.voidcyan.client.module.PlayerShaderFill.inWorld());
      int n = CosmeticTextures.WING_RES;
      float p = size / n, t = p * 0.5F;
      float x1 = side * size, y0 = -0.3F * size, y1 = 0.7F * size;
      vert(vc, e, 0, y0, -t, 0, 0, color, light, 0, 0, -1);
      vert(vc, e, x1, y0, -t, 1, 0, color, light, 0, 0, -1);
      vert(vc, e, x1, y1, -t, 1, 1, color, light, 0, 0, -1);
      vert(vc, e, 0, y1, -t, 0, 1, color, light, 0, 0, -1);
      vert(vc, e, 0, y0, t, 0, 0, color, light, 0, 0, 1);
      vert(vc, e, 0, y1, t, 0, 1, color, light, 0, 0, 1);
      vert(vc, e, x1, y1, t, 1, 1, color, light, 0, 0, 1);
      vert(vc, e, x1, y0, t, 1, 0, color, light, 0, 0, 1);
      if (flatOnly) return;
      // The edges: {i0, j0, i1, j1 on the pixel grid, u, v, which way it faces}, found once per sprite
      if (EDGES.size() > 64) EDGES.clear();
      float[] edges = EDGES.computeIfAbsent(px, k -> edges(k, n));
      for (int k = 0; k < edges.length; k += 7) {
         float ax = side * edges[k] * p, ay = y0 + edges[k + 1] * p, bx = side * edges[k + 2] * p, by = y0 + edges[k + 3] * p;
         int dir = (int)edges[k + 6];
         float nx = dir == 2 ? -side : dir == 3 ? side : 0.0F, ny = dir == 0 ? -1.0F : dir == 1 ? 1.0F : 0.0F;
         side(vc, e, ax, ay, bx, by, t, edges[k + 4], edges[k + 5], color, light, nx, ny, 0.0F);
      }
   }

   /** Sprite pixels to their edge faces (sprites are cached, so the same array means the same picture). */
   private static final java.util.Map<int[], float[]> EDGES = new java.util.IdentityHashMap<>();

   private static float[] edges(int[] px, int n) {
      float[] out = new float[n * n * 4 * 7];
      int c = 0;
      for (int j = 0; j < n; j++) {
         for (int i = 0; i < n; i++) {
            if (!solid(px, n, i, j)) continue;
            float u = (i + 0.5F) / n, v = (j + 0.5F) / n;
            if (!solid(px, n, i, j - 1)) c = edge(out, c, i, j, i + 1, j, u, v, 0);
            if (!solid(px, n, i, j + 1)) c = edge(out, c, i, j + 1, i + 1, j + 1, u, v, 1);
            if (!solid(px, n, i - 1, j)) c = edge(out, c, i, j, i, j + 1, u, v, 2);
            if (!solid(px, n, i + 1, j)) c = edge(out, c, i + 1, j, i + 1, j + 1, u, v, 3);
         }
      }
      return java.util.Arrays.copyOf(out, c);
   }

   private static int edge(float[] out, int c, int i0, int j0, int i1, int j1, float u, float v, int dir) {
      out[c] = i0;
      out[c + 1] = j0;
      out[c + 2] = i1;
      out[c + 3] = j1;
      out[c + 4] = u;
      out[c + 5] = v;
      out[c + 6] = dir;
      return c + 7;
   }

   private static boolean solid(int[] px, int n, int i, int j) {
      return i >= 0 && j >= 0 && i < n && j < n && (px[j * n + i] >>> 24) >= 128;
   }

   /** A face standing on the edge (ax, ay) to (bx, by), spanning the thickness. */
   private static void side(VertexConsumer vc, MatrixStack.Entry e, float ax, float ay, float bx, float by, float t, float u, float v, int color, int light,
                            float nx, float ny, float nz) {
      // Turned away from the camera: hidden behind the wing's own front or back
      if (XF.cull && (XF.cx - ax) * nx + (XF.cy - ay) * ny + XF.cz * nz <= 0.0F) return;
      vert(vc, e, ax, ay, -t, u, v, color, light, nx, ny, nz);
      vert(vc, e, bx, by, -t, u, v, color, light, nx, ny, nz);
      vert(vc, e, bx, by, t, u, v, color, light, nx, ny, nz);
      vert(vc, e, ax, ay, t, u, v, color, light, nx, ny, nz);
   }

   private static void vert(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
      FastXf f = XF;
      int a = FastXf.axisIndex(nx, ny, nz);
      vc.vertex(f.m00 * x + f.m10 * y + f.m20 * z + f.m30, f.m01 * x + f.m11 * y + f.m21 * z + f.m31, f.m02 * x + f.m12 * y + f.m22 * z + f.m32, color, u, v,
         OverlayTexture.DEFAULT_UV, light, f.axis[a], f.axis[a + 1], f.axis[a + 2]);
   }
}
