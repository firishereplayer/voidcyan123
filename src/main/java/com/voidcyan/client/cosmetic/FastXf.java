package com.voidcyan.client.cosmetic;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A matrix entry's numbers copied out once per mesh draw, so every vertex goes through plain float math. The entry's own
 * vertex / normal helpers do the same math through JOML objects for every single vertex, which was most of the cost of
 * drawing the voxel cosmetics.
 *
 * <p>Also knows where the camera is in the mesh's own space, for skipping faces that point away from it (only valid
 * while the world is drawn: GUI previews use a flat projection with no camera point).
 */
public final class FastXf {
   float m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32;
   /** The six axis normals (+x, -x, +y, -y, +z, -z) through the normal matrix, normalized, three floats each. */
   final float[] axis = new float[18];
   /** Camera position in model space, when cull is true. */
   float cx, cy, cz;
   boolean cull;

   /** Faces skipped / drawn since the counters were last reset (dev benchmark). */
   public static long culled, drawn;

   FastXf set(MatrixStack.Entry e, boolean wantCull) {
      Matrix4f m = e.getPositionMatrix();
      m00 = m.m00();
      m01 = m.m01();
      m02 = m.m02();
      m10 = m.m10();
      m11 = m.m11();
      m12 = m.m12();
      m20 = m.m20();
      m21 = m.m21();
      m22 = m.m22();
      m30 = m.m30();
      m31 = m.m31();
      m32 = m.m32();
      Matrix3f n = e.getNormalMatrix();
      axis(0, n.m00(), n.m01(), n.m02());
      axis(6, n.m10(), n.m11(), n.m12());
      axis(12, n.m20(), n.m21(), n.m22());
      cull = false;
      if (wantCull) {
         // Camera at the origin after the matrix: in model space it is -A^-1 * t, A^-1's rows being the columns' cross products / det
         float c12x = m11 * m22 - m12 * m21, c12y = m12 * m20 - m10 * m22, c12z = m10 * m21 - m11 * m20;
         float c20x = m21 * m02 - m22 * m01, c20y = m22 * m00 - m20 * m02, c20z = m20 * m01 - m21 * m00;
         float c01x = m01 * m12 - m02 * m11, c01y = m02 * m10 - m00 * m12, c01z = m00 * m11 - m01 * m10;
         float det = m00 * c12x + m01 * c12y + m02 * c12z;
         if (Math.abs(det) > 1.0E-12F) {
            cx = -(c12x * m30 + c12y * m31 + c12z * m32) / det;
            cy = -(c20x * m30 + c20y * m31 + c20z * m32) / det;
            cz = -(c01x * m30 + c01y * m31 + c01z * m32) / det;
            cull = true;
         }
      }
      return this;
   }

   private void axis(int i, float x, float y, float z) {
      float len = (float)Math.sqrt(x * x + y * y + z * z);
      if (len > 0.0F) {
         x /= len;
         y /= len;
         z /= len;
      }
      axis[i] = x;
      axis[i + 1] = y;
      axis[i + 2] = z;
      axis[i + 3] = -x;
      axis[i + 4] = -y;
      axis[i + 5] = -z;
   }

   /** One vertex in model space, with the axis normal at index ax (see axisIndex). */
   void vertex(net.minecraft.client.render.VertexConsumer vc, float x, float y, float z, int argb, float u, float v, int light, int ax) {
      // Step by step, not the one-call bulk vertex(): that one can store the color with red and blue swapped under some renderers
      vc.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32).color(argb).texture(u, v)
         .overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV).light(light).normal(axis[ax], axis[ax + 1], axis[ax + 2]);
   }

   /** One vertex with any normal, straight from the entry (for meshes that aren't axis-aligned). */
   static void put(net.minecraft.client.render.VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, int argb, float u, float v, int light, float nx,
                   float ny, float nz) {
      Matrix4f m = e.getPositionMatrix();
      Matrix3f n = e.getNormalMatrix();
      float tx = n.m00() * nx + n.m10() * ny + n.m20() * nz, ty = n.m01() * nx + n.m11() * ny + n.m21() * nz, tz = n.m02() * nx + n.m12() * ny + n.m22() * nz;
      float len = (float)Math.sqrt(tx * tx + ty * ty + tz * tz);
      if (len > 0.0F) {
         tx /= len;
         ty /= len;
         tz /= len;
      }
      vc.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32())
         .color(argb).texture(u, v).overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV).light(light).normal(tx, ty, tz);
   }

   /** Index into axis for a ±1 axis normal. */
   static int axisIndex(float nx, float ny, float nz) {
      return nx > 0.0F ? 0 : nx < 0.0F ? 3 : ny > 0.0F ? 6 : ny < 0.0F ? 9 : nz > 0.0F ? 12 : 15;
   }
}
