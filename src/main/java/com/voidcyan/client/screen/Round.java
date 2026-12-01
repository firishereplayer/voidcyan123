package com.voidcyan.client.screen;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Anti-aliased rounded shapes for GUI code. Corner textures are baked at the real on-screen pixel size (radius times
 * GUI scale), so circles and pills stay smooth at every GUI scale instead of turning into stair steps.
 */
public final class Round {
   private static final Map<Long, Identifier> CACHE = new HashMap<>();

   private Round() {
   }

   private static int scale() {
      return Math.max(1, (int)Math.round(MinecraftClient.getInstance().getWindow().getScaleFactor()));
   }

   /** White disc of radius rp pixels, or a ring of thickPx pixels when thickPx > 0; 4x4 supersampled edge. */
   private static Identifier disc(int rp, int thickPx) {
      long key = (long)rp << 20 | thickPx;
      Identifier id = CACHE.get(key);
      if (id != null) return id;
      int size = rp * 2;
      NativeImage img = new NativeImage(size, size, true);
      for (int y = 0; y < size; y++) {
         for (int x = 0; x < size; x++) {
            int hits = 0;
            for (int sy = 0; sy < 4; sy++) {
               for (int sx = 0; sx < 4; sx++) {
                  float px = x + (sx + 0.5F) / 4.0F - rp, py = y + (sy + 0.5F) / 4.0F - rp;
                  float d = (float)Math.sqrt(px * px + py * py);
                  if (d <= rp && (thickPx <= 0 || d >= rp - thickPx)) hits++;
               }
            }
            img.setColorArgb(x, y, (hits * 255 / 16) << 24 | 0xFFFFFF);
         }
      }
      id = Identifier.of("voidcyan", "round/" + rp + "_" + thickPx);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "voidcyan_round", img));
      CACHE.put(key, id);
      return id;
   }

   private static void corners(DrawContext c, Identifier t, int x, int y, int w, int h, int r, int rp, int argb) {
      int ts = rp * 2;
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x, y, 0, 0, r, r, rp, rp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + w - r, y, rp, 0, r, r, rp, rp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x, y + h - r, 0, rp, r, r, rp, rp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + w - r, y + h - r, rp, rp, r, r, rp, rp, ts, ts, argb);
   }

   /** Filled rounded rectangle with smooth corners. */
   public static void rect(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
      r = Math.min(r, Math.min(w, h) / 2);
      if (r <= 0) {
         c.fill(x, y, x + w, y + h, argb);
         return;
      }
      int rp = r * scale();
      corners(c, disc(rp, 0), x, y, w, h, r, rp, argb);
      c.fill(x + r, y, x + w - r, y + h, argb);
      c.fill(x, y + r, x + r, y + h - r, argb);
      c.fill(x + w - r, y + r, x + w, y + h - r, argb);
   }

   /** One GUI pixel wide rounded outline. */
   public static void outline(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
      r = Math.min(r, Math.min(w, h) / 2);
      if (r > 0) {
         int s = scale(), rp = r * s;
         corners(c, disc(rp, s), x, y, w, h, r, rp, argb);
      }
      c.fill(x + r, y, x + w - r, y + 1, argb);
      c.fill(x + r, y + h - 1, x + w - r, y + h, argb);
      c.fill(x, y + Math.max(r, 1), x + 1, y + h - Math.max(r, 1), argb);
      c.fill(x + w - 1, y + Math.max(r, 1), x + w, y + h - Math.max(r, 1), argb);
   }

   /** Soft shadow texture: zero inside a circle of radius rp, fading out over sp pixels beyond it. */
   private static Identifier shadowTex(int rp, int sp) {
      long key = 1L << 62 | (long)rp << 20 | sp;
      Identifier id = CACHE.get(key);
      if (id != null) return id;
      int k = rp + sp, size = k * 2;
      NativeImage img = new NativeImage(size, size, true);
      for (int y = 0; y < size; y++) {
         for (int x = 0; x < size; x++) {
            float dx = x + 0.5F - k, dy = y + 0.5F - k;
            float d = (float)Math.sqrt(dx * dx + dy * dy) - rp;
            float t = d <= 0.0F ? 0.0F : Math.max(0.0F, 1.0F - d / sp);
            img.setColorArgb(x, y, (int)(Math.pow(t, 2.2) * 255.0) << 24 | 0xFFFFFF);
         }
      }
      id = Identifier.of("voidcyan", "round/shadow_" + rp + "_" + sp);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "voidcyan_round", img));
      CACHE.put(key, id);
      return id;
   }

   /**
    * Soft shadow (or glow, in any color) around a rounded rectangle, spreading s GUI pixels outward. Nothing is drawn
    * under the rectangle itself, so it never shows through a see-through window.
    */
   public static void shadow(DrawContext c, int x, int y, int w, int h, int r, int s, int argb) {
      if (w <= 0 || h <= 0 || s <= 0 || (argb >>> 24) == 0) return;
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      int g = scale(), rp = r * g, sp = s * g, kp = rp + sp, ts = kp * 2, k = r + s;
      Identifier t = shadowTex(rp, sp);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x - s, y - s, 0, 0, k, k, kp, kp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + w - r, y - s, kp, 0, k, k, kp, kp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x - s, y + h - r, 0, kp, k, k, kp, kp, ts, ts, argb);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + w - r, y + h - r, kp, kp, k, k, kp, kp, ts, ts, argb);
      // Edges: a 1px slice of the falloff stretched along each side
      if (w > 2 * r) {
         c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + r, y - s, kp - 1, 0, w - 2 * r, s, 1, sp, ts, ts, argb);
         c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + r, y + h, kp - 1, ts - sp, w - 2 * r, s, 1, sp, ts, ts, argb);
      }

      if (h > 2 * r) {
         c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x - s, y + r, 0, kp - 1, s, h - 2 * r, sp, 1, ts, ts, argb);
         c.drawTexture(RenderPipelines.GUI_TEXTURED, t, x + w, y + r, ts - sp, kp - 1, s, h - 2 * r, sp, 1, ts, ts, argb);
      }
   }

   /** Fully rounded ends (radius = half the height). */
   public static void pill(DrawContext c, int x, int y, int w, int h, int argb) {
      rect(c, x, y, w, h, h / 2, argb);
   }

   /** Circle of diameter d with its top-left at x, y. */
   public static void circle(DrawContext c, int x, int y, int d, int argb) {
      rect(c, x, y, d, d, d / 2, argb);
   }
}
