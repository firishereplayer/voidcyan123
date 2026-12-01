package com.voidcyan.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * VoidCyan's own icon set, drawn in code from simple shapes (no image files). Each icon is a white mask tinted
 * when drawn, painted at three sizes so it stays crisp from tiny sidebar icons up to the Orbit hub.
 */
public final class VcIcons {
   public static final int CUBES = 0, CAMERA = 1, BRUSH = 2, GEAR = 3, PEOPLE = 4, BOXES = 5, CHART = 6, NOTES = 7, CALC = 8, SEARCH = 9,
      PERSON = 10, BOLT = 11, SHIRT = 12, SPARKLE = 13, CUBE_AXES = 14, SHIELD = 15, MONITOR = 16, GAUGE = 17, CLOUDS = 18, SPEAKER = 19,
      BOUNCE = 20, WINDOW = 21, CHIP = 22, POWER = 23, GLOBE = 24, ACCESS = 25, IMAGE = 26, PLAY = 27, CHEVRON = 28, VMARK = 29,
      CLOCK = 30, FOLDER = 31;
   private static final int COUNT = 32, COLS = 8, ROWS = 4;
   private static final int[] LEVELS = {24, 48, 96};
   private static final Identifier[] ATLAS = new Identifier[LEVELS.length];

   private VcIcons() {
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_icons", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   /** Draws icon `id` in a size x size box, tinted with argb. */
   public static void draw(DrawContext c, int id, int x, int y, int size, int argb) {
      if (id < 0 || id >= COUNT || size <= 0) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      drawAt(c, id, x, y, size, size * (mc.getWindow() == null ? 2.0F : (float)mc.getWindow().getScaleFactor()), argb);
   }

   /** draw() when the matrix already works in screen pixels: size is the on-screen size. */
   public static void drawPx(DrawContext c, int id, int x, int y, int size, int argb) {
      if (id < 0 || id >= COUNT || size <= 0) return;
      drawAt(c, id, x, y, size, size, argb);
   }

   private static void drawAt(DrawContext c, int id, int x, int y, int size, float px, int argb) {
      int level = LEVELS.length - 1;
      for (int i = 0; i < LEVELS.length; i++) {
         if (LEVELS[i] >= px * 0.9F) {
            level = i;
            break;
         }
      }
      int cell = LEVELS[level];
      Identifier atlas = atlas(level);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, atlas, x, y, id % COLS * cell, id / COLS * cell, size, size, cell, cell, cell * COLS, cell * ROWS, argb);
   }

   private static Identifier atlas(int level) {
      if (ATLAS[level] == null) {
         int cell = LEVELS[level];
         NativeImage img = new NativeImage(cell * COLS, cell * ROWS, true);
         int ss = 4;
         for (int id = 0; id < COUNT; id++) {
            int ox = id % COLS * cell, oy = id / COLS * cell;
            for (int py = 0; py < cell; py++) {
               for (int px = 0; px < cell; px++) {
                  int hits = 0;
                  for (int sy = 0; sy < ss; sy++) {
                     for (int sx = 0; sx < ss; sx++) {
                        // 6% padding around every icon
                        float x = ((px + (sx + 0.5F) / ss) / cell - 0.06F) / 0.88F;
                        float y = ((py + (sy + 0.5F) / ss) / cell - 0.06F) / 0.88F;
                        if (in(id, x, y)) hits++;
                     }
                  }
                  img.setColorArgb(ox + px, oy + py, hits * 255 / (ss * ss) << 24 | 0xFFFFFF);
               }
            }
         }
         ATLAS[level] = Identifier.of("voidcyan", "icons/set_" + cell);
         MinecraftClient.getInstance().getTextureManager().registerTexture(ATLAS[level], new Smooth(img));
      }
      return ATLAS[level];
   }

   // ---- shape helpers (unit square, y down) ----

   private static float dist(float x, float y, float ax, float ay, float bx, float by) {
      float dx = bx - ax, dy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
      float ex = ax + dx * t - x, ey = ay + dy * t - y;
      return (float)Math.sqrt(ex * ex + ey * ey);
   }

   private static boolean seg(float x, float y, float ax, float ay, float bx, float by, float w) {
      return dist(x, y, ax, ay, bx, by) <= w / 2.0F;
   }

   private static boolean circle(float x, float y, float cx, float cy, float r) {
      return (x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r;
   }

   private static boolean ring(float x, float y, float cx, float cy, float r, float w) {
      float d = (float)Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
      return Math.abs(d - r) <= w / 2.0F;
   }

   /** Ring between angles a0..a1 (degrees, 0 = right, clockwise because y is down). */
   private static boolean arc(float x, float y, float cx, float cy, float r, float w, float a0, float a1) {
      if (!ring(x, y, cx, cy, r, w)) {
         // Round caps
         double r0 = Math.toRadians(a0), r1 = Math.toRadians(a1);
         return circle(x, y, cx + (float)Math.cos(r0) * r, cy + (float)Math.sin(r0) * r, w / 2) || circle(x, y, cx + (float)Math.cos(r1) * r, cy + (float)Math.sin(r1) * r, w / 2);
      }
      float a = (float)Math.toDegrees(Math.atan2(y - cy, x - cx));
      if (a < a0) a += 360.0F;
      return a >= a0 && a <= a1 || a - 360.0F >= a0 && a - 360.0F <= a1;
   }

   /** Outline of an ellipse (half-axes a, b), about w thick. */
   private static boolean ellipseRing(float x, float y, float cx, float cy, float a, float b, float w) {
      float dx = x - cx, dy = y - cy;
      float f = dx * dx / (a * a) + dy * dy / (b * b) - 1.0F;
      float gx = 2.0F * dx / (a * a), gy = 2.0F * dy / (b * b);
      float g = (float)Math.sqrt(gx * gx + gy * gy);
      return g > 1.0E-4F && Math.abs(f) / g <= w / 2.0F;
   }

   private static boolean rrect(float x, float y, float x0, float y0, float x1, float y1, float r) {
      if (x < x0 || x > x1 || y < y0 || y > y1) return false;
      float cx = Math.max(x0 + r, Math.min(x1 - r, x)), cy = Math.max(y0 + r, Math.min(y1 - r, y));
      return circle(x, y, cx, cy, r);
   }

   private static boolean frame(float x, float y, float x0, float y0, float x1, float y1, float r, float w) {
      return rrect(x, y, x0, y0, x1, y1, r) && !rrect(x, y, x0 + w, y0 + w, x1 - w, y1 - w, Math.max(0.0F, r - w));
   }

   private static boolean poly(float x, float y, float... p) {
      boolean in = false;
      for (int i = 0, j = p.length - 2; i < p.length; j = i, i += 2) {
         if ((p[i + 1] > y) != (p[j + 1] > y) && x < (p[j] - p[i]) * (y - p[i + 1]) / (p[j + 1] - p[i + 1]) + p[i]) in = !in;
      }
      return in;
   }

   /** Quadratic curve A-C-B as a stroke. */
   private static boolean curve(float x, float y, float ax, float ay, float cx, float cy, float bx, float by, float w) {
      float px = ax, py = ay;
      for (int i = 1; i <= 20; i++) {
         float t = i / 20.0F, u = 1.0F - t;
         float qx = u * u * ax + 2 * u * t * cx + t * t * bx, qy = u * u * ay + 2 * u * t * cy + t * t * by;
         if (seg(x, y, px, py, qx, qy, w)) return true;
         px = qx;
         py = qy;
      }
      return false;
   }

   /** Isometric cube outline (radius s), with the three inner edges. */
   private static boolean cubeLines(float x, float y, float cx, float cy, float s, float w) {
      float h = s * 0.866F;
      float[] v = {cx, cy - s, cx + h, cy - s / 2, cx + h, cy + s / 2, cx, cy + s, cx - h, cy + s / 2, cx - h, cy - s / 2};
      for (int i = 0; i < 6; i++) {
         int j = (i + 1) % 6;
         if (seg(x, y, v[i * 2], v[i * 2 + 1], v[j * 2], v[j * 2 + 1], w)) return true;
      }
      return seg(x, y, cx, cy, cx, cy + s, w) || seg(x, y, cx, cy, cx - h, cy - s / 2, w) || seg(x, y, cx, cy, cx + h, cy - s / 2, w);
   }

   private static boolean cubeSolid(float x, float y, float cx, float cy, float s) {
      float h = s * 0.866F;
      return poly(x, y, cx, cy - s, cx + h, cy - s / 2, cx + h, cy + s / 2, cx, cy + s, cx - h, cy + s / 2, cx - h, cy - s / 2);
   }

   /** Filled cube with its three faces split by thin gaps. */
   private static boolean cubeFaces(float x, float y, float cx, float cy, float s, float gap) {
      return cubeSolid(x, y, cx, cy, s) && !(seg(x, y, cx, cy, cx, cy + s, gap) || seg(x, y, cx, cy, cx - s * 0.866F, cy - s / 2, gap)
         || seg(x, y, cx, cy, cx + s * 0.866F, cy - s / 2, gap));
   }

   private static boolean shieldShape(float x, float y, float k) {
      float cx = 0.5F, dx = Math.abs(x - cx) / k;
      float yy = 0.5F + (y - 0.52F) / k;
      float top = 0.06F + 0.1F * Math.min(1.0F, dx / 0.38F);
      if (yy < top || dx > 0.38F) return false;
      if (yy <= 0.52F) return true;
      float t = (yy - 0.52F) / 0.42F;
      return t <= 1.0F && dx <= 0.38F * (float)Math.sqrt(Math.max(0.0F, 1.0F - t * t)) * (1.0F - 0.25F * t);
   }

   private static boolean cloud(float x, float y, float ox, float oy, float k) {
      float lx = (x - ox) / k, ly = (y - oy) / k;
      return circle(lx, ly, 0.0F, 0.0F, 0.17F) || circle(lx, ly, 0.17F, -0.08F, 0.21F) || circle(lx, ly, 0.36F, 0.03F, 0.15F)
         || rrect(lx, ly, -0.12F, 0.0F, 0.5F, 0.17F, 0.08F);
   }

   private static boolean in(int id, float x, float y) {
      if (x < 0 || y < 0 || x > 1 || y > 1) return false;
      final float w = 0.085F;
      switch (id) {
         case CUBES:
            return cubeLines(x, y, 0.5F, 0.28F, 0.21F, 0.07F) || cubeLines(x, y, 0.29F, 0.68F, 0.21F, 0.07F) || cubeLines(x, y, 0.71F, 0.68F, 0.21F, 0.07F);
         case CAMERA:
            return frame(x, y, 0.08F, 0.28F, 0.92F, 0.84F, 0.11F, w) || rrect(x, y, 0.32F, 0.16F, 0.58F, 0.32F, 0.05F)
               || ring(x, y, 0.5F, 0.56F, 0.16F, w) || circle(x, y, 0.5F, 0.56F, 0.06F) || circle(x, y, 0.77F, 0.42F, 0.04F);
         case BRUSH: {
            // Work in a frame turned 45 degrees: the brush head points to the top right.
            float u = (x - 0.5F) * 0.7071F + (y - 0.5F) * 0.7071F, v = -(x - 0.5F) * 0.7071F + (y - 0.5F) * 0.7071F;
            float bx = v, by = u;
            boolean head = rrect(bx, by, -0.17F, -0.5F, 0.17F, -0.12F, 0.05F) && !(Math.abs(bx) < 0.02F && by < -0.3F)
               && !(Math.abs(bx - 0.09F) < 0.018F && by < -0.36F) && !(Math.abs(bx + 0.09F) < 0.018F && by < -0.36F);
            boolean neck = rrect(bx, by, -0.17F, -0.07F, 0.17F, 0.06F, 0.03F) || poly(bx, by, -0.17F, 0.05F, 0.17F, 0.05F, 0.08F, 0.16F, -0.08F, 0.16F);
            boolean handle = seg(bx, by, 0.0F, 0.12F, 0.0F, 0.34F, 0.16F) || circle(bx, by, 0.0F, 0.36F, 0.12F);
            return (head || neck || handle) && !circle(bx, by, 0.0F, 0.37F, 0.04F);
         }
         case GEAR: {
            float dx = x - 0.5F, dy = y - 0.5F;
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            double a = Math.atan2(dy, dx) + 0.2;
            float tooth = Math.max(0.0F, Math.min(1.0F, (float)Math.cos(a * 8.0) * 2.2F + 0.4F));
            return d <= 0.33F + 0.12F * tooth && d >= 0.14F;
         }
         case PEOPLE: {
            boolean front = circle(x, y, 0.5F, 0.38F, 0.13F) || (y <= 0.92F && (x - 0.5F) * (x - 0.5F) / 0.08F + (y - 0.9F) * (y - 0.9F) / 0.08F <= 1.0F);
            boolean frontPad = circle(x, y, 0.5F, 0.38F, 0.18F) || (y <= 0.95F && (x - 0.5F) * (x - 0.5F) / 0.11F + (y - 0.9F) * (y - 0.9F) / 0.11F <= 1.0F);
            boolean back = false;
            for (int s = -1; s <= 1; s += 2) {
               float cx = 0.5F + s * 0.27F;
               back |= circle(x, y, cx, 0.28F, 0.1F) || (y <= 0.74F && (x - cx) * (x - cx) / 0.04F + (y - 0.74F) * (y - 0.74F) / 0.06F <= 1.0F);
            }
            return front || back && !frontPad;
         }
         case BOXES:
            return cubeFaces(x, y, 0.5F, 0.3F, 0.2F, 0.035F) || (cubeFaces(x, y, 0.29F, 0.68F, 0.2F, 0.035F) || cubeFaces(x, y, 0.71F, 0.68F, 0.2F, 0.035F))
               && !cubeSolid(x, y, 0.5F, 0.3F, 0.235F);
         case CHART: {
            boolean bars = rrect(x, y, 0.16F, 0.62F, 0.25F, 0.9F, 0.04F) || rrect(x, y, 0.36F, 0.54F, 0.45F, 0.9F, 0.04F)
               || rrect(x, y, 0.56F, 0.46F, 0.65F, 0.9F, 0.04F) || rrect(x, y, 0.76F, 0.36F, 0.85F, 0.9F, 0.04F);
            boolean arrow = curve(x, y, 0.08F, 0.5F, 0.55F, 0.46F, 0.78F, 0.16F, 0.07F)
               || poly(x, y, 0.94F, 0.04F, 0.86F, 0.28F, 0.66F, 0.12F);
            return bars || arrow;
         }
         case NOTES:
            return frame(x, y, 0.18F, 0.08F, 0.82F, 0.92F, 0.08F, w) || seg(x, y, 0.32F, 0.32F, 0.68F, 0.32F, 0.06F)
               || seg(x, y, 0.32F, 0.5F, 0.68F, 0.5F, 0.06F) || seg(x, y, 0.32F, 0.68F, 0.55F, 0.68F, 0.06F);
         case CALC: {
            if (frame(x, y, 0.18F, 0.06F, 0.82F, 0.94F, 0.09F, w) || rrect(x, y, 0.3F, 0.17F, 0.7F, 0.36F, 0.03F)) return true;
            for (int r = 0; r < 3; r++) for (int col = 0; col < 3; col++) {
               if (rrect(x, y, 0.3F + col * 0.14F, 0.46F + r * 0.14F, 0.38F + col * 0.14F, 0.54F + r * 0.14F, 0.02F)) return true;
            }
            return false;
         }
         case SEARCH:
            return ring(x, y, 0.42F, 0.42F, 0.25F, 0.09F) || seg(x, y, 0.61F, 0.61F, 0.88F, 0.88F, 0.12F);
         case PERSON:
            return circle(x, y, 0.5F, 0.28F, 0.17F) || y <= 0.94F && (x - 0.5F) * (x - 0.5F) / 0.1F + (y - 0.94F) * (y - 0.94F) / 0.2F <= 1.0F
               && !circle(x, y, 0.5F, 0.28F, 0.22F);
         case BOLT:
            return poly(x, y, 0.6F, 0.04F, 0.2F, 0.58F, 0.46F, 0.58F, 0.36F, 0.96F, 0.8F, 0.4F, 0.54F, 0.4F, 0.68F, 0.04F);
         case SHIRT:
            return poly(x, y, 0.34F, 0.1F, 0.42F, 0.1F, 0.5F, 0.2F, 0.58F, 0.1F, 0.66F, 0.1F, 0.94F, 0.3F, 0.82F, 0.48F, 0.72F, 0.42F,
               0.72F, 0.92F, 0.28F, 0.92F, 0.28F, 0.42F, 0.18F, 0.48F, 0.06F, 0.3F);
         case SPARKLE: {
            float dx = Math.abs(x - 0.42F) / 0.4F, dy = Math.abs(y - 0.56F) / 0.4F;
            float ex = Math.abs(x - 0.8F) / 0.15F, ey = Math.abs(y - 0.2F) / 0.15F;
            return Math.sqrt(dx) + Math.sqrt(dy) <= 1.0F || Math.sqrt(ex) + Math.sqrt(ey) <= 1.0F;
         }
         case CUBE_AXES:
            return cubeLines(x, y, 0.5F, 0.56F, 0.25F, 0.07F) || seg(x, y, 0.5F, 0.31F, 0.5F, 0.12F, 0.07F) || circle(x, y, 0.5F, 0.04F, 0.04F)
               || seg(x, y, 0.28F, 0.69F, 0.13F, 0.78F, 0.07F) || circle(x, y, 0.05F, 0.83F, 0.04F)
               || seg(x, y, 0.72F, 0.69F, 0.87F, 0.78F, 0.07F) || circle(x, y, 0.95F, 0.83F, 0.04F);
         case SHIELD: {
            boolean outline = shieldShape(x, y, 1.0F) && !shieldShape(x, y, 0.84F);
            boolean inner = shieldShape(x, y, 0.7F);
            boolean check = seg(x, y, 0.37F, 0.52F, 0.47F, 0.63F, 0.075F) || seg(x, y, 0.47F, 0.63F, 0.65F, 0.4F, 0.075F);
            return outline || inner && !check;
         }
         case MONITOR:
            return frame(x, y, 0.06F, 0.12F, 0.94F, 0.7F, 0.09F, w) || seg(x, y, 0.43F, 0.7F, 0.38F, 0.86F, 0.07F) || seg(x, y, 0.57F, 0.7F, 0.62F, 0.86F, 0.07F)
               || seg(x, y, 0.28F, 0.88F, 0.72F, 0.88F, 0.075F);
         case GAUGE: {
            if (arc(x, y, 0.5F, 0.62F, 0.38F, 0.09F, 180.0F, 360.0F)) return true;
            for (int i = 0; i <= 4; i++) {
               double a = Math.toRadians(180.0 + i * 45.0);
               float c = (float)Math.cos(a), s = (float)Math.sin(a);
               if (seg(x, y, 0.5F + c * 0.22F, 0.62F + s * 0.22F, 0.5F + c * 0.28F, 0.62F + s * 0.28F, 0.055F)) return true;
            }
            double n = Math.toRadians(305.0);
            return seg(x, y, 0.5F, 0.62F, 0.5F + (float)Math.cos(n) * 0.25F, 0.62F + (float)Math.sin(n) * 0.25F, 0.065F) || circle(x, y, 0.5F, 0.62F, 0.075F)
               || rrect(x, y, 0.2F, 0.78F, 0.8F, 0.88F, 0.05F);
         }
         case CLOUDS: {
            boolean front = cloud(x, y, 0.2F, 0.6F, 1.0F);
            boolean frontPad = cloud(x, y, 0.2F, 0.6F, 1.0F) || cloud(x, y, 0.17F, 0.58F, 1.12F);
            boolean back = cloud(x, y, 0.46F, 0.38F, 0.8F) && !cloud(x, y, 0.47F, 0.39F, 0.62F);
            return front || back && !frontPad;
         }
         case SPEAKER:
            return rrect(x, y, 0.06F, 0.36F, 0.24F, 0.64F, 0.04F) || poly(x, y, 0.22F, 0.36F, 0.46F, 0.14F, 0.46F, 0.86F, 0.22F, 0.64F)
               || arc(x, y, 0.5F, 0.5F, 0.2F, 0.075F, -45.0F, 45.0F) || arc(x, y, 0.5F, 0.5F, 0.36F, 0.075F, -50.0F, 50.0F);
         case BOUNCE:
            return curve(x, y, 0.06F, 0.5F, 0.3F, 0.4F, 0.42F, 0.88F, 0.075F) || curve(x, y, 0.42F, 0.88F, 0.5F, 0.36F, 0.72F, 0.32F, 0.075F)
               || circle(x, y, 0.8F, 0.3F, 0.12F) || seg(x, y, 0.62F, 0.12F, 0.7F, 0.16F, 0.05F) || seg(x, y, 0.93F, 0.12F, 0.9F, 0.17F, 0.05F);
         case WINDOW:
            return frame(x, y, 0.06F, 0.14F, 0.94F, 0.86F, 0.1F, 0.075F) || seg(x, y, 0.08F, 0.32F, 0.92F, 0.32F, 0.07F)
               || circle(x, y, 0.64F, 0.23F, 0.032F) || circle(x, y, 0.74F, 0.23F, 0.032F) || circle(x, y, 0.84F, 0.23F, 0.032F)
               || frame(x, y, 0.17F, 0.43F, 0.45F, 0.76F, 0.05F, 0.065F) || rrect(x, y, 0.54F, 0.44F, 0.83F, 0.55F, 0.05F)
               || frame(x, y, 0.54F, 0.63F, 0.83F, 0.75F, 0.05F, 0.055F);
         case CHIP: {
            if (frame(x, y, 0.22F, 0.22F, 0.78F, 0.78F, 0.07F, 0.07F) || rrect(x, y, 0.38F, 0.38F, 0.62F, 0.62F, 0.03F)) return true;
            for (int i = 0; i < 3; i++) {
               float p = 0.34F + i * 0.16F;
               if (seg(x, y, p, 0.06F, p, 0.2F, 0.06F) || seg(x, y, p, 0.8F, p, 0.94F, 0.06F) || seg(x, y, 0.06F, p, 0.2F, p, 0.06F) || seg(x, y, 0.8F, p, 0.94F, p, 0.06F)) return true;
            }
            return false;
         }
         case POWER:
            return arc(x, y, 0.5F, 0.55F, 0.32F, 0.09F, -60.0F, 240.0F) || seg(x, y, 0.5F, 0.08F, 0.5F, 0.48F, 0.095F);
         case GLOBE: {
            if (!circle(x, y, 0.5F, 0.5F, 0.46F)) return false;
            return ring(x, y, 0.5F, 0.5F, 0.42F, 0.075F) || ellipseRing(x, y, 0.5F, 0.5F, 0.18F, 0.42F, 0.07F) || seg(x, y, 0.08F, 0.5F, 0.92F, 0.5F, 0.07F)
               || seg(x, y, 0.16F, 0.3F, 0.84F, 0.3F, 0.06F) || seg(x, y, 0.16F, 0.7F, 0.84F, 0.7F, 0.06F);
         }
         case ACCESS:
            return ring(x, y, 0.5F, 0.5F, 0.42F, 0.07F) || circle(x, y, 0.5F, 0.27F, 0.075F) || seg(x, y, 0.27F, 0.41F, 0.73F, 0.41F, 0.075F)
               || seg(x, y, 0.5F, 0.41F, 0.5F, 0.6F, 0.085F) || seg(x, y, 0.5F, 0.6F, 0.38F, 0.78F, 0.075F) || seg(x, y, 0.5F, 0.6F, 0.62F, 0.78F, 0.075F);
         case IMAGE:
            return frame(x, y, 0.06F, 0.14F, 0.94F, 0.86F, 0.09F, 0.075F) || circle(x, y, 0.7F, 0.34F, 0.075F)
               || poly(x, y, 0.14F, 0.79F, 0.38F, 0.47F, 0.55F, 0.66F, 0.66F, 0.55F, 0.86F, 0.79F);
         case PLAY:
            return poly(x, y, 0.28F, 0.14F, 0.86F, 0.5F, 0.28F, 0.86F) || seg(x, y, 0.28F, 0.14F, 0.28F, 0.86F, 0.06F);
         case CHEVRON:
            return seg(x, y, 0.2F, 0.37F, 0.5F, 0.67F, 0.11F) || seg(x, y, 0.5F, 0.67F, 0.8F, 0.37F, 0.11F);
         case VMARK:
            return seg(x, y, 0.16F, 0.18F, 0.5F, 0.84F, 0.17F) || seg(x, y, 0.84F, 0.18F, 0.5F, 0.84F, 0.17F);
         case CLOCK:
            return ring(x, y, 0.5F, 0.5F, 0.4F, 0.08F) || seg(x, y, 0.5F, 0.5F, 0.5F, 0.25F, 0.08F) || seg(x, y, 0.5F, 0.5F, 0.68F, 0.6F, 0.08F);
         case FOLDER:
            return frame(x, y, 0.06F, 0.28F, 0.94F, 0.84F, 0.07F, 0.075F) || rrect(x, y, 0.06F, 0.16F, 0.44F, 0.34F, 0.05F);
         default:
            return false;
      }
   }
}
