package com.voidcyan.client.cosmetic;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pixel-cube models: shapes are filled into a grid of 1-skin-pixel cubes (1/16 block) and only the faces that touch
 * air become quads, each cube's color nudged a little so it reads like a Minecraft texture. Coordinates are pixels in
 * the part's space (y down, -z forward); a cell (x, y, z) fills [x, x + 1) on each axis.
 *
 * <p>Faces are shaded where cells meet: a corner tucked in next to raised cells is drawn darker (ambient occlusion,
 * baked once into the mesh), so plates, belts, ribs and trims read as raised instead of painted on.
 */
final class Voxels {
   interface Color {
      /** ARGB for the cell; t runs 0..1 along a tube (0 for other shapes). 0 leaves it empty; alpha 0xFE makes it glow. */
      int at(int x, int y, int z, float t);
   }

   private final Map<Long, Integer> cells = new HashMap<>();
   private final Set<Long> glow = new HashSet<>();

   private static long key(int x, int y, int z) {
      return ((long)(x & 0xFFFFF) << 40) | ((long)(y & 0xFFFFF) << 20) | (z & 0xFFFFF);
   }

   void set(int x, int y, int z, int argb) {
      if (argb == 0) return;
      long k = key(x, y, z);
      if (argb >>> 24 == 0xFE) {
         this.glow.add(k);
         argb |= 0xFF000000;
      } else {
         this.glow.remove(k);
      }
      this.cells.put(k, argb);
   }

   void remove(int x, int y, int z) {
      this.cells.remove(key(x, y, z));
      this.glow.remove(key(x, y, z));
   }

   boolean has(int x, int y, int z) {
      return this.cells.containsKey(key(x, y, z));
   }

   /** Cells inside the body part the model is worn on: always hidden behind it, so faces turned toward them are left out. */
   private int[] core;

   /** The body part's inside, [x0, x1) x [y0, y1) x [z0, z1): a box one cell in from the skin, so faces round openings stay. */
   Voxels core(int x0, int y0, int z0, int x1, int y1, int z1) {
      this.core = new int[]{x0, y0, z0, x1, y1, z1};
      return this;
   }

   private boolean inCore(int x, int y, int z) {
      int[] c = this.core;
      return c != null && x >= c[0] && x < c[3] && y >= c[1] && y < c[4] && z >= c[2] && z < c[5];
   }

   // ---- shapes (pixel units, tested at cell centers) ----

   /** Solid cone / cylinder around a vertical axis: radius rb at height yb (bottom) to rt at yt (top, more negative). */
   void frustum(float cx, float cz, float yb, float yt, float rb, float rt, Color col) {
      float r = Math.max(rb, rt);
      for (int y = (int)Math.floor(yt); y <= (int)Math.ceil(yb); y++) {
         float yc = y + 0.5F;
         if (yc < yt || yc > yb) continue;
         float t = (yb - yc) / Math.max(1.0E-4F, yb - yt);
         float rr = rb + (rt - rb) * t;
         for (int x = (int)Math.floor(cx - r - 1); x <= (int)Math.ceil(cx + r); x++) {
            for (int z = (int)Math.floor(cz - r - 1); z <= (int)Math.ceil(cz + r); z++) {
               float dx = x + 0.5F - cx, dz = z + 0.5F - cz;
               if (dx * dx + dz * dz <= rr * rr) this.set(x, y, z, col.at(x, y, z, t));
            }
         }
      }
   }

   /** Flat ring between radius rIn and rOut, heights y0 (top) to y1. */
   void ring(float cx, float cz, float y0, float y1, float rIn, float rOut, Color col) {
      for (int y = (int)Math.floor(y0); y <= (int)Math.ceil(y1); y++) {
         float yc = y + 0.5F;
         if (yc < y0 || yc > y1) continue;
         for (int x = (int)Math.floor(cx - rOut - 1); x <= (int)Math.ceil(cx + rOut); x++) {
            for (int z = (int)Math.floor(cz - rOut - 1); z <= (int)Math.ceil(cz + rOut); z++) {
               float dx = x + 0.5F - cx, dz = z + 0.5F - cz;
               float d2 = dx * dx + dz * dz;
               if (d2 <= rOut * rOut && d2 >= rIn * rIn) this.set(x, y, z, col.at(x, y, z, 0.0F));
            }
         }
      }
   }

   void box(float x0, float y0, float z0, float x1, float y1, float z1, Color col) {
      for (int x = (int)Math.floor(x0); x < (int)Math.ceil(x1); x++) {
         for (int y = (int)Math.floor(y0); y < (int)Math.ceil(y1); y++) {
            for (int z = (int)Math.floor(z0); z < (int)Math.ceil(z1); z++) {
               if (x + 0.5F >= x0 && x + 0.5F <= x1 && y + 0.5F >= y0 && y + 0.5F <= y1 && z + 0.5F >= z0 && z + 0.5F <= z1) this.set(x, y, z, col.at(x, y, z, 0.0F));
            }
         }
      }
   }

   void ellipsoid(float cx, float cy, float cz, float rx, float ry, float rz, Color col) {
      for (int x = (int)Math.floor(cx - rx - 1); x <= (int)Math.ceil(cx + rx); x++) {
         for (int y = (int)Math.floor(cy - ry - 1); y <= (int)Math.ceil(cy + ry); y++) {
            for (int z = (int)Math.floor(cz - rz - 1); z <= (int)Math.ceil(cz + rz); z++) {
               float dx = (x + 0.5F - cx) / rx, dy = (y + 0.5F - cy) / ry, dz = (z + 0.5F - cz) / rz;
               if (dx * dx + dy * dy + dz * dz <= 1.0F) this.set(x, y, z, col.at(x, y, z, 0.0F));
            }
         }
      }
   }

   /** Round tube through points {x, y, z, radius}; t is the position along it (0 start, 1 end). */
   void tube(float[][] pts, Color col) {
      float total = 0.0F;
      float[] lens = new float[pts.length];
      for (int i = 1; i < pts.length; i++) {
         float dx = pts[i][0] - pts[i - 1][0], dy = pts[i][1] - pts[i - 1][1], dz = pts[i][2] - pts[i - 1][2];
         total += (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         lens[i] = total;
      }
      float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
      for (float[] p : pts) {
         minX = Math.min(minX, p[0] - p[3]);
         maxX = Math.max(maxX, p[0] + p[3]);
         minY = Math.min(minY, p[1] - p[3]);
         maxY = Math.max(maxY, p[1] + p[3]);
         minZ = Math.min(minZ, p[2] - p[3]);
         maxZ = Math.max(maxZ, p[2] + p[3]);
      }
      for (int x = (int)Math.floor(minX) - 1; x <= (int)Math.ceil(maxX); x++) {
         for (int y = (int)Math.floor(minY) - 1; y <= (int)Math.ceil(maxY); y++) {
            for (int z = (int)Math.floor(minZ) - 1; z <= (int)Math.ceil(maxZ); z++) {
               float px = x + 0.5F, py = y + 0.5F, pz = z + 0.5F;
               float bestT = -1.0F;
               for (int i = 1; i < pts.length; i++) {
                  float[] a = pts[i - 1], b = pts[i];
                  float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
                  float l2 = dx * dx + dy * dy + dz * dz;
                  float s = l2 < 1.0E-6F ? 0.0F : Math.max(0.0F, Math.min(1.0F, ((px - a[0]) * dx + (py - a[1]) * dy + (pz - a[2]) * dz) / l2));
                  float ex = a[0] + dx * s - px, ey = a[1] + dy * s - py, ez = a[2] + dz * s - pz;
                  // At least ~1 cell thick so diagonal runs stay connected
                  float r = Math.max(0.85F, a[3] + (b[3] - a[3]) * s);
                  if (ex * ex + ey * ey + ez * ez <= r * r) {
                     float t = total <= 0.0F ? 0.0F : (lens[i - 1] + (lens[i] - lens[i - 1]) * s) / total;
                     bestT = Math.max(bestT, t);
                  }
               }
               if (bestT >= 0.0F) this.set(x, y, z, col.at(x, y, z, bestT));
            }
         }
      }
   }

   // ---- mesh ----

   private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

   static float hash(int x, int y, int z) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177;
      h = (h ^ (h >>> 13)) * 1103515245;
      return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0F;
   }

   /** How bright a face's corner is with 0 to 3 of the three cells around it (one step out from the face) empty. */
   private static final float[] SHADE = {0.6F, 0.74F, 0.88F, 1.0F};

   /** A cell that casts shade on its neighbours' faces: glowing cells give light, they don't block it. */
   private boolean shades(int x, int y, int z) {
      long k = key(x, y, z);
      return this.cells.containsKey(k) && !this.glow.contains(k);
   }

   /**
    * Faces touching air, as quads {12 corner coords (blocks), color bits, normal xyz, glow} and, for faces with a
    * shaded corner, four more numbers: each corner's brightness (see SHADE). Glowing cells' faces go to both lists so
    * they can be drawn lit and then again additively.
    */
   void mesh(List<float[]> out, List<float[]> glowOut) {
      for (Map.Entry<Long, Integer> e : this.cells.entrySet()) {
         long k = e.getKey();
         int x = (int)(k >> 40 << 44 >> 44), y = (int)(k >> 20 << 44 >> 44), z = (int)(k << 44 >> 44);
         int c = e.getValue();
         float j = 0.95F + hash(x, y, z) * 0.08F;
         int col = (c & 0xFF000000) | CosmeticTextures.shade(c & 0xFFFFFF, j);
         boolean g = this.glow.contains(k);
         for (int[] d : DIRS) {
            if (this.has(x + d[0], y + d[1], z + d[2]) || this.inCore(x + d[0], y + d[1], z + d[2])) continue;
            float[] q = face(x, y, z, d, col, g);
            if (!g) q = this.shaded(q, x, y, z, d);
            out.add(q);
            if (g && glowOut != null) glowOut.add(q);
         }
      }
   }

   /** The face with its corners' brightness added, when any corner sits next to a raised cell. */
   private float[] shaded(float[] q, int x, int y, int z, int[] d) {
      int bx = x + d[0], by = y + d[1], bz = z + d[2];
      float[] ao = new float[4];
      boolean any = false;
      for (int i = 0; i < 4; i++) {
         // Which corner of the cell this is, as a step along each axis
         int sx = Math.round(q[i * 3] * 16.0F) == x ? -1 : 1, sy = Math.round(q[i * 3 + 1] * 16.0F) == y ? -1 : 1, sz = Math.round(q[i * 3 + 2] * 16.0F) == z ? -1 : 1;
         boolean s1, s2, corner;
         if (d[0] != 0) {
            s1 = this.shades(bx, by + sy, bz);
            s2 = this.shades(bx, by, bz + sz);
            corner = this.shades(bx, by + sy, bz + sz);
         } else if (d[1] != 0) {
            s1 = this.shades(bx + sx, by, bz);
            s2 = this.shades(bx, by, bz + sz);
            corner = this.shades(bx + sx, by, bz + sz);
         } else {
            s1 = this.shades(bx + sx, by, bz);
            s2 = this.shades(bx, by + sy, bz);
            corner = this.shades(bx + sx, by + sy, bz);
         }
         int open = s1 && s2 ? 0 : 3 - (s1 ? 1 : 0) - (s2 ? 1 : 0) - (corner ? 1 : 0);
         ao[i] = SHADE[open];
         any |= open < 3;
      }
      if (!any) return q;
      float[] r = java.util.Arrays.copyOf(q, 21);
      // The quad is split corner 0 to corner 2: turn it so that split runs along the brighter pair, or the shade smears
      int turn = ao[0] + ao[2] < ao[1] + ao[3] ? 1 : 0;
      for (int i = 0; i < 4; i++) {
         int from = (i + turn) % 4;
         r[i * 3] = q[from * 3];
         r[i * 3 + 1] = q[from * 3 + 1];
         r[i * 3 + 2] = q[from * 3 + 2];
         r[17 + i] = ao[from];
      }
      return r;
   }

   private static float[] face(int x, int y, int z, int[] d, int col, boolean glow) {
      float s = 1.0F / 16.0F;
      float x0 = x * s, x1 = (x + 1) * s, y0 = y * s, y1 = (y + 1) * s, z0 = z * s, z1 = (z + 1) * s;
      float[] v;
      if (d[0] == 1) v = new float[]{x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1};
      else if (d[0] == -1) v = new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
      else if (d[1] == 1) v = new float[]{x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
      else if (d[1] == -1) v = new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
      else if (d[2] == 1) v = new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
      else v = new float[]{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0};
      return new float[]{v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], Float.intBitsToFloat(col), d[0], d[1], d[2], glow ? 1 : 0};
   }

   /** Draws quads from mesh() (solid colors on a white texture); glowing faces are full bright. */
   static void draw(List<float[]> quads, net.minecraft.client.render.VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry e, int light, boolean glowPass) {
      draw(quads, vc, e, light, 0xFFFFFF, glowPass);
   }

   private static final FastXf XF = new FastXf();

   /** Same, colors multiplied by tint (0xRRGGBB); fullBright lights every face. */
   static void draw(List<float[]> quads, net.minecraft.client.render.VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry e, int light, int tint,
                    boolean fullBright) {
      float tr = (tint >> 16 & 255) / 255.0F, tg = (tint >> 8 & 255) / 255.0F, tb = (tint & 255) / 255.0F;
      // In the world, faces turned away from the camera are always hidden behind the mesh's own front faces: skip them
      FastXf f = XF.set(e, com.voidcyan.client.module.PlayerShaderFill.inWorld());
      float m00 = f.m00, m01 = f.m01, m02 = f.m02, m10 = f.m10, m11 = f.m11, m12 = f.m12, m20 = f.m20, m21 = f.m21, m22 = f.m22;
      float m30 = f.m30, m31 = f.m31, m32 = f.m32;
      float[] axis = f.axis;
      boolean cull = f.cull;
      float cx = f.cx, cy = f.cy, cz = f.cz;
      int overlay = net.minecraft.client.render.OverlayTexture.DEFAULT_UV;
      long skipped = 0L;
      for (float[] q : quads) {
         float nx = q[13], ny = q[14], nz = q[15];
         if (cull && (cx - q[0]) * nx + (cy - q[1]) * ny + (cz - q[2]) * nz <= 0.0F) {
            skipped++;
            continue;
         }
         int col = Float.floatToRawIntBits(q[12]);
         if (tint != 0xFFFFFF) {
            col = col & 0xFF000000 | (int)((col >> 16 & 255) * tr) << 16 | (int)((col >> 8 & 255) * tg) << 8 | (int)((col & 255) * tb);
         }
         int lit = fullBright || q[16] != 0.0F ? 0xF000F0 : light;
         int a = FastXf.axisIndex(nx, ny, nz);
         float tnx = axis[a], tny = axis[a + 1], tnz = axis[a + 2];
         // Corners shaded by the cells around them (see mesh); a mesh drawn full bright is pure light and stays flat
         boolean ao = q.length > 17 && !fullBright;
         int cr = col >> 16 & 255, cg = col >> 8 & 255, cb = col & 255, ca = col & 0xFF000000;
         for (int i = 0; i < 12; i += 3) {
            float x = q[i], y = q[i + 1], z = q[i + 2];
            int c = col;
            if (ao) {
               float s = q[17 + i / 3];
               c = ca | (int)(cr * s) << 16 | (int)(cg * s) << 8 | (int)(cb * s);
            }
            vc.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, c, 0.5F, 0.5F, overlay, lit,
               tnx, tny, tnz);
         }
      }
      FastXf.culled += skipped;
      FastXf.drawn += quads.size() - skipped;
   }
}
