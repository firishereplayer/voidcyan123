package com.voidcyan.client.cosmetic;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/**
 * The Angel Extended wings: big, wide-open wings built from long pointed feathers in three rows (long primaries at the
 * back, then secondaries, then short coverts on top, under a smooth leading edge), warm gold at the roots fading to
 * cream white at the tips, with a soft golden glow round them. Built from real geometry instead of the 32 pixel
 * sprite the other wings use, which can't show feathers this long and thin.
 *
 * <p>In the wing's plane like the sprite wings: x out from the spine (times side), y down, the shoulder joint at the
 * origin, in units of the wing size; depth (z, toward the back) in blocks.
 */
final class AngelWings {
   private AngelWings() {
   }

   /** How much bigger than the sprite wings. */
   static final float SCALE = 1.4F;

   /** Feathers in each row: primaries, secondaries, coverts. */
   private static final int[] COUNT = {22, 17, 14};
   /** Root, middle and tip color of each row. */
   private static final int[][] STOPS = {{0xD3862A, 0xF2B640, 0xFFEFC2}, {0xDC9232, 0xF5C24E, 0xFFF1CC}, {0xE6A23A, 0xF8CC60, 0xFFF4D6}};
   private static final int EDGE_TOP = 0xFCE28E, EDGE_LOW = 0xE9A23C, GLOW = 0xFFE7A0;
   /** A feather's outline: half width (of its widest) at points along it, pointed at the tip. */
   private static final float[] PROFILE_S = {0.0F, 0.25F, 0.7F, 0.9F, 1.0F};
   private static final float[] PROFILE_W = {0.45F, 1.0F, 0.85F, 0.45F, 0.0F};
   /** How far a feather curls down toward its tip (radians). */
   private static final float DROOP = 0.12F;
   private static final int FULL = GlowShapes.FULL_BRIGHT;
   /** The -y axis normal (straight up in the world, the brightest side for the entity lighting). */
   private static final int UP = 9;
   /** Half the gap between the two copies of each face (blocks). */
   private static final float EPS = 0.002F;

   private static final FastXf XF = new FastXf();
   private static final float[] F = new float[6];

   // ---- the shape ----

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   /** The wing bone, t from the shoulder (0) to the wrist (1): out and up, leveling off toward the end. */
   private static float boneX(float t) {
      return 0.03F + 0.82F * t;
   }

   private static float boneY(float t) {
      float u = 1.0F - t;
      return -0.4F * (1.0F - u * u) + 0.08F * t * t * t * t;
   }

   private static float primAngle(float t) {
      return lerp(1.25F, 0.12F, (float)Math.pow(t, 0.8));
   }

   private static float primLen(float t) {
      return lerp(0.46F, 0.6F, t);
   }

   /** Feather i of a row into f: {root x, root y, angle (from straight out, toward down), length, half width, depth}. */
   private static void feather(int row, int i, float[] f) {
      float k = i / (float)(COUNT[row] - 1);
      float t, ang, len, hw;
      if (row == 0) {
         t = k;
         ang = primAngle(t);
         len = primLen(t);
         hw = 0.045F;
      } else if (row == 1) {
         t = 0.9F * k;
         ang = primAngle(t) + 0.03F;
         len = 0.62F * primLen(t);
         hw = 0.042F;
      } else {
         t = 0.95F * k;
         ang = lerp(0.95F, 0.15F, t);
         len = lerp(0.16F, 0.24F, t);
         hw = 0.04F;
      }
      f[0] = boneX(t);
      f[1] = boneY(t);
      f[2] = ang;
      f[3] = len;
      f[4] = hw;
      // Each row on top of the one before (seen from behind), and each feather a hair over the last
      f[5] = (row == 0 ? 0.0F : row == 1 ? 0.026F : 0.048F) + i * 0.001F;
   }

   /** The angle a feather is drawn at right now: the fan breathing a little and every feather stirring on its own. */
   private static float liveAngle(int row, int i, float ang, float time) {
      float breathe = 1.0F + 0.035F * MathHelper.sin(time * 1.3F);
      return ang * breathe + MathHelper.sin(time * 2.2F + i * 0.7F + row * 1.9F) * 0.018F;
   }

   private static float profile(float s) {
      for (int k = 1; k < PROFILE_S.length; k++) {
         if (s <= PROFILE_S[k]) return lerp(PROFILE_W[k - 1], PROFILE_W[k], (s - PROFILE_S[k - 1]) / (PROFILE_S[k] - PROFILE_S[k - 1]));
      }
      return 0.0F;
   }

   private static int grad(int[] st, float s) {
      return s < 0.55F ? CosmeticTextures.mixRgb(st[0], st[1], s / 0.55F) : CosmeticTextures.mixRgb(st[1], st[2], (s - 0.55F) / 0.45F);
   }

   private static int scale(int c, float k) {
      return Math.min(255, (int)((c >> 16 & 255) * k)) << 16 | Math.min(255, (int)((c >> 8 & 255) * k)) << 8 | Math.min(255, (int)((c & 255) * k));
   }

   private static float hash(int n) {
      n = n * 1103515245 + 12345;
      n ^= n >>> 13;
      n *= 0x5bd1e995;
      return ((n >>> 8) & 1023) / 1023.0F;
   }

   // ---- your colors ----

   private static int lutVersion = Integer.MIN_VALUE;
   private static boolean lutOn;
   private static final int[][] LUT = new int[3][3];
   private static int edgeTop, edgeLow, glow;

   /** The colors in your picks from the colors panel, worked out again only when they change. */
   private static void refresh() {
      if (lutVersion == Tints.version && lutOn == Tints.on) return;
      int style = Cosmetics.WING_ANGEL_EXT;
      for (int r = 0; r < 3; r++) {
         for (int k = 0; k < 3; k++) LUT[r][k] = Tints.nearest(Tints.WINGS, style, STOPS[r][k]);
      }
      edgeTop = Tints.nearest(Tints.WINGS, style, EDGE_TOP);
      edgeLow = Tints.nearest(Tints.WINGS, style, EDGE_LOW);
      glow = Tints.nearest(Tints.WINGS, style, GLOW);
      lutVersion = Tints.version;
      lutOn = Tints.on;
   }

   // ---- drawing ----

   /** The feathers and the leading edge, into a solid (white texture) layer. */
   static void draw(VertexConsumer vc, MatrixStack.Entry e, int side, float size, float time) {
      refresh();
      XF.set(e, false);
      float s = size * SCALE;
      float[] f = F;
      for (int row = 0; row < 3; row++) {
         int[] st = LUT[row];
         for (int i = 0; i < COUNT[row]; i++) {
            feather(row, i, f);
            float shade = 0.92F + 0.12F * hash(row * 31 + i);
            drawFeather(vc, f, liveAngle(row, i, f[2], time), side, s, st, shade);
         }
      }
      drawEdge(vc, side, s);
      drawGlints(vc, side, s, time);
   }

   /** Now and then a long feather's tip catches the light: a small white four-point star. */
   private static void drawGlints(VertexConsumer vc, int side, float s, float time) {
      float[] f = F;
      int white = 0xFFFFFFFF;
      for (int i = 0; i < COUNT[0]; i++) {
         float tw = MathHelper.sin(time * (1.8F + 1.4F * hash(i * 7 + 3)) + i * 1.7F);
         if (tw <= 0.86F) continue;
         float k = (tw - 0.86F) / 0.14F;
         feather(0, i, f);
         float ta = liveAngle(0, i, f[2], time) + DROOP;
         float x = f[0] + MathHelper.cos(ta) * f[3] * 0.97F, y = f[1] + MathHelper.sin(ta) * f[3] * 0.97F;
         float r = 0.045F * (0.5F + 0.5F * k), w = r * 0.22F, z = 0.07F;
         quad(vc, side, s, z, x, y - r, white, x + w, y, white, x, y + r, white, x - w, y, white);
         quad(vc, side, s, z + 0.001F, x - r, y, white, x, y - w, white, x + r, y, white, x, y + w, white);
      }
   }

   private static void drawFeather(VertexConsumer vc, float[] f, float ang, int side, float s, int[] st, float shade) {
      float len = f[3], hw = f[4], z = f[5];
      float pLx = 0, pLy = 0, pCx = 0, pCy = 0, pRx = 0, pRy = 0;
      int pCol = 0, pEdge = 0;
      for (int k = 0; k < PROFILE_S.length; k++) {
         float at = PROFILE_S[k];
         float a = ang + DROOP * at * at;
         float cs = MathHelper.cos(a), sn = MathHelper.sin(a);
         float cx = f[0] + len * at * cs, cy = f[1] + len * at * sn;
         float w = hw * PROFILE_W[k];
         float lx = cx - sn * w, ly = cy + cs * w, rx = cx + sn * w, ry = cy - cs * w;
         // A bright shaft down the middle, darker toward the edges: the seams between feathers
         int col = 0xFF000000 | scale(grad(st, at), shade), edge = 0xFF000000 | scale(col, 0.72F);
         if (k > 0) {
            quad(vc, side, s, z, pLx, pLy, pEdge, pCx, pCy, pCol, cx, cy, col, lx, ly, edge);
            quad(vc, side, s, z, pCx, pCy, pCol, pRx, pRy, pEdge, rx, ry, edge, cx, cy, col);
         }
         pLx = lx;
         pLy = ly;
         pCx = cx;
         pCy = cy;
         pRx = rx;
         pRy = ry;
         pCol = col;
         pEdge = edge;
      }
   }

   /** The smooth rounded leading edge along the bone, over the roots of the feathers. */
   private static void drawEdge(VertexConsumer vc, int side, float s) {
      int top = 0xFF000000 | edgeTop, low = 0xFF000000 | edgeLow, mid = 0xFF000000 | CosmeticTextures.mixRgb(edgeTop, 0xFFFFFF, 0.35F);
      float z = 0.068F;
      int n = 14;
      float px = 0, pTop = 0, pMid = 0, pLow = 0;
      for (int k = 0; k <= n; k++) {
         float t = k / (float)n;
         float x = boneX(t), y = boneY(t);
         float yTop = y - 0.035F * (1.0F - 0.5F * t), yMid = y + 0.005F, yLow = y + 0.075F * (1.0F - 0.55F * t);
         if (k > 0) {
            quad(vc, side, s, z, px, pTop, top, x, yTop, top, x, yMid, mid, px, pMid, mid);
            quad(vc, side, s, z, px, pMid, mid, x, yMid, mid, x, yLow, low, px, pLow, low);
         }
         px = x;
         pTop = yTop;
         pMid = yMid;
         pLow = yLow;
      }
   }

   /**
    * A quad seen properly from both sides. These layers light the back of a face as if it faced away from the light
    * (dark), so it goes in twice: a copy just behind facing back and a copy just in front facing forward, and from
    * either side the nearer one is the one facing you.
    */
   private static void quad(VertexConsumer vc, int side, float s, float z, float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2,
                            float x3, float y3, int c3) {
      float ax = side * x0 * s, ay = y0 * s, bx = side * x1 * s, by = y1 * s, cx = side * x2 * s, cy = y2 * s, dx = side * x3 * s, dy = y3 * s;
      float turn = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
      if (Math.abs(turn) < 1.0E-9F) turn = (cx - ax) * (dy - ay) - (cy - ay) * (dx - ax);
      boolean towardBack = turn > 0.0F;
      for (int copy = 0; copy < 2; copy++) {
         boolean back = copy == 0;
         float zz = back ? z + EPS : z - EPS;
         if (back == towardBack) {
            XF.vertex(vc, ax, ay, zz, c0, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, bx, by, zz, c1, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, cx, cy, zz, c2, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, dx, dy, zz, c3, 0.5F, 0.5F, FULL, UP);
         } else {
            XF.vertex(vc, dx, dy, zz, c3, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, cx, cy, zz, c2, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, bx, by, zz, c1, 0.5F, 0.5F, FULL, UP);
            XF.vertex(vc, ax, ay, zz, c0, 0.5F, 0.5F, FULL, UP);
         }
      }
   }

   /** The glow, into a see-through layer (no depth writes) on the soft round glow texture: a halo behind, bloom along the long feathers. */
   static void drawGlow(VertexConsumer vc, MatrixStack.Entry e, int side, float size, float time) {
      refresh();
      XF.set(e, com.voidcyan.client.module.PlayerShaderFill.inWorld());
      float s = size * SCALE;
      float pulse = 0.85F + 0.15F * MathHelper.sin(time * 1.7F);
      // Behind the feathers: a wide halo round the whole wing and a warmer one round its middle
      glowQuad(vc, side, s, 0.7F, -0.02F, -0.08F, 1.25F, 1.0F, -0.016F, alpha(0.3F * pulse) | glow);
      glowQuad(vc, side, s, 0.6F, 0.05F, 0.15F, 0.85F, 0.7F, -0.014F, alpha(0.3F * pulse) | CosmeticTextures.mixRgb(glow, LUT[0][1], 0.5F));
      // Bloom down every long feather, just behind it, so it shows round the edges as a golden haze
      float[] f = F;
      for (int i = 0; i < COUNT[0]; i++) {
         feather(0, i, f);
         float a = liveAngle(0, i, f[2], time) + DROOP * 0.3F;
         float cs = MathHelper.cos(a), sn = MathHelper.sin(a);
         glowQuad(vc, side, s, f[0] + cs * f[3] * 0.7F, f[1] + sn * f[3] * 0.7F, a, f[3] * 0.75F, 0.16F, -0.008F, alpha(0.28F * pulse) | glow);
      }
   }

   private static int alpha(float a) {
      return MathHelper.clamp((int)(a * 255.0F), 0, 255) << 24;
   }

   /** A glow rectangle centered on (cx, cy), its long side at angle ang. */
   private static void glowQuad(VertexConsumer vc, int side, float s, float cx, float cy, float ang, float hl, float hw, float z, int argb) {
      float ux = MathHelper.cos(ang), uy = MathHelper.sin(ang), nx = -uy, ny = ux;
      // Corners a b c d go round one way in the wing's plane; side mirrors that, and the camera may be on either side
      boolean ccw = (ux * ny - uy * nx) * side > 0.0F;
      if (ccw == glowTowardBack(z)) {
         gv(vc, side, s, cx - ux * hl - nx * hw, cy - uy * hl - ny * hw, z, argb, 0.0F, 0.0F);
         gv(vc, side, s, cx + ux * hl - nx * hw, cy + uy * hl - ny * hw, z, argb, 1.0F, 0.0F);
         gv(vc, side, s, cx + ux * hl + nx * hw, cy + uy * hl + ny * hw, z, argb, 1.0F, 1.0F);
         gv(vc, side, s, cx - ux * hl + nx * hw, cy - uy * hl + ny * hw, z, argb, 0.0F, 1.0F);
      } else {
         gv(vc, side, s, cx - ux * hl + nx * hw, cy - uy * hl + ny * hw, z, argb, 0.0F, 1.0F);
         gv(vc, side, s, cx + ux * hl + nx * hw, cy + uy * hl + ny * hw, z, argb, 1.0F, 1.0F);
         gv(vc, side, s, cx + ux * hl - nx * hw, cy + uy * hl - ny * hw, z, argb, 1.0F, 0.0F);
         gv(vc, side, s, cx - ux * hl - nx * hw, cy - uy * hl - ny * hw, z, argb, 0.0F, 0.0F);
      }
   }

   private static void gv(VertexConsumer vc, int side, float s, float x, float y, float z, int argb, float u, float v) {
      XF.vertex(vc, side * x * s, y * s, z, argb, u, v, FULL, UP);
   }

   /** Which way glow quads turn: toward the camera when it's known (in the world), else toward the back. */
   private static boolean glowTowardBack(float z) {
      return !XF.cull || XF.cz > z;
   }

   // ---- the flat picture (menu icon, and the colors the color picker offers) ----

   /** The wing as a sprite, sprite coordinates like the other wings (x 0 spine to 1 tip, y down, the joint at y 0.3). */
   static int sample(float x, float y) {
      float px = x * 1.5F, py = (y - 0.3F) * 1.5F;
      // The leading edge on top
      float t = (px - 0.03F) / 0.82F;
      if (t >= 0.0F && t <= 1.0F) {
         float by = boneY(t);
         float yTop = by - 0.035F * (1.0F - 0.5F * t), yLow = by + 0.075F * (1.0F - 0.55F * t);
         if (py >= yTop && py <= yLow) {
            float k = (py - yTop) / (yLow - yTop);
            return 0xFF000000 | (k < 0.5F ? CosmeticTextures.mixRgb(EDGE_TOP, CosmeticTextures.mixRgb(EDGE_TOP, 0xFFFFFF, 0.35F), k * 2.0F)
               : CosmeticTextures.mixRgb(CosmeticTextures.mixRgb(EDGE_TOP, 0xFFFFFF, 0.35F), EDGE_LOW, k * 2.0F - 1.0F));
         }
      }
      float[] f = new float[6];
      for (int row = 2; row >= 0; row--) {
         for (int i = COUNT[row] - 1; i >= 0; i--) {
            feather(row, i, f);
            float a = f[2] + DROOP * 0.3F;
            float cs = (float)Math.cos(a), sn = (float)Math.sin(a);
            float dx = px - f[0], dy = py - f[1];
            float along = (dx * cs + dy * sn) / f[3];
            if (along < 0.0F || along > 1.0F) continue;
            float half = f[4] * profile(along);
            float across = Math.abs(-dx * sn + dy * cs);
            if (across > half) continue;
            float shade = 0.92F + 0.12F * hash(row * 31 + i);
            int c = scale(grad(STOPS[row], along), shade);
            float edge = across / Math.max(1.0E-4F, half);
            if (edge > 0.6F) c = scale(c, 1.0F - 0.28F * Math.min(1.0F, (edge - 0.6F) / 0.4F));
            return 0xFF000000 | c;
         }
      }
      return 0;
   }
}
