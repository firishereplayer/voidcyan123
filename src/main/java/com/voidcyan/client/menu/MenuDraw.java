package com.voidcyan.client.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Drawing helpers for the main menu. Everything here works in whatever space the matrix is in; the menu itself draws in
 * real screen pixels so rounded corners get a one-pixel anti-aliased edge.
 */
public final class MenuDraw {
   private static final int N = 1 << 20;
   private static Identifier vignette, streak, star, bubble, ring;

   private MenuDraw() {
   }

   static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   static Identifier register(String name, NativeImage img) {
      Identifier id = Identifier.of("voidcyan", "menu/" + name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Smooth("voidcyan_menu_" + name, img));
      return id;
   }

   /** A textured quad with exact float UVs (0..1) and a tint color. */
   public static void quad(DrawContext ctx, Identifier id, int x, int y, int w, int h, float u0, float v0, float u1, float v1, int argb) {
      if (w <= 0 || h <= 0 || id == null || (argb >>> 24) == 0) return;
      ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, u0 * N, v0 * N, w, h, Math.round((u1 - u0) * N), Math.round((v1 - v0) * N), N, N, argb);
   }

   public static float clamp01(float f) {
      return f < 0.0F ? 0.0F : Math.min(f, 1.0F);
   }

   /** Multiplies the alpha of an ARGB color. */
   public static int alpha(int argb, float a) {
      int al = Math.round((argb >>> 24) * clamp01(a));
      return al << 24 | argb & 0xFFFFFF;
   }

   /** An RGB color with the given alpha (0..1). */
   public static int rgba(int rgb, float a) {
      return Math.round(255.0F * clamp01(a)) << 24 | rgb & 0xFFFFFF;
   }

   public static int lerp(int a, int b, float t) {
      t = clamp01(t);
      int aa = a >>> 24, ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
      int ba = b >>> 24, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
      return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
   }

   /** Horizontal inset of a rounded corner of radius r on the row d rows in from the edge. */
   static float inset(float r, int d) {
      if (d >= r) return 0.0F;
      float yy = r - d - 0.5F;
      return r - (float)Math.sqrt(Math.max(0.0F, r * r - yy * yy));
   }

   private static void px(DrawContext ctx, int x, int y, int argb, float cover) {
      if (cover <= 0.004F) return;
      ctx.fill(x, y, x + 1, y + 1, alpha(argb, cover));
   }

   /** One row from a to b (floats) with partly covered end pixels. */
   public static void span(DrawContext ctx, float a, float b, int y, int argb) {
      if (b <= a) return;
      int ia = (int)Math.floor(a), ib = (int)Math.floor(b);
      if (ia == ib) {
         px(ctx, ia, y, argb, b - a);
         return;
      }
      int fa = ia + 1, fb = ib;
      float cl = ia + 1 - a;
      if (cl >= 0.996F) fa = ia;
      else px(ctx, ia, y, argb, cl);
      float cr = b - ib;
      if (cr >= 0.996F) fb = ib + 1;
      else px(ctx, ib, y, argb, cr);
      if (fb > fa) ctx.fill(fa, y, fb, y + 1, argb);
   }

   /** Filled rounded rectangle with smooth corners. */
   public static void rrect(DrawContext ctx, int x0, int y0, int x1, int y1, float r, int argb) {
      int w = x1 - x0, h = y1 - y0;
      if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
      float rr = Math.max(0.0F, Math.min(r, Math.min(w, h) / 2.0F));
      int cr = (int)Math.ceil(rr);
      if (cr == 0) {
         ctx.fill(x0, y0, x1, y1, argb);
         return;
      }
      for (int i = 0; i < cr; i++) {
         int top = y0 + i, bot = y1 - 1 - i;
         if (top > bot) break;
         float in = inset(rr, i);
         span(ctx, x0 + in, x1 - in, top, argb);
         if (bot != top) span(ctx, x0 + in, x1 - in, bot, argb);
      }
      if (y1 - cr > y0 + cr) ctx.fill(x0, y0 + cr, x1, y1 - cr, argb);
   }

   /** Rounded outline t pixels thick. */
   public static void outline(DrawContext ctx, int x0, int y0, int x1, int y1, float r, int t, int argb) {
      int w = x1 - x0, h = y1 - y0;
      if (w <= 0 || h <= 0 || t <= 0 || (argb >>> 24) == 0) return;
      if (t * 2 >= Math.min(w, h)) {
         rrect(ctx, x0, y0, x1, y1, r, argb);
         return;
      }
      float rr = Math.max(0.0F, Math.min(r, Math.min(w, h) / 2.0F));
      float ri = Math.max(0.0F, rr - t);
      int m = Math.max((int)Math.ceil(rr), t + (int)Math.ceil(ri));
      for (int y = y0; y < y1; y++) {
         int d = Math.min(y - y0, y1 - 1 - y);
         if (d >= m) {
            if (y == y0 + m) {
               ctx.fill(x0, y0 + m, x0 + t, y1 - m, argb);
               ctx.fill(x1 - t, y0 + m, x1, y1 - m, argb);
            }
            continue;
         }
         float o = inset(rr, d);
         if (d < t) {
            span(ctx, x0 + o, x1 - o, y, argb);
            continue;
         }
         float i = t + inset(ri, d - t);
         span(ctx, x0 + o, x0 + i, y, argb);
         span(ctx, x1 - i, x1 - o, y, argb);
      }
   }

   /** Soft glow just outside a rectangle, g pixels wide. */
   public static void glow(DrawContext ctx, int x0, int y0, int x1, int y1, int g, int argb) {
      if (g <= 0 || (argb >>> 24) == 0 || x1 <= x0 || y1 <= y0) return;
      Identifier t = CosmeticTextures.glow();
      int w = x1 - x0, h = y1 - y0;
      quad(ctx, t, x0 - g, y0 - g, g, g, 0.0F, 0.0F, 0.5F, 0.5F, argb);
      quad(ctx, t, x1, y0 - g, g, g, 0.5F, 0.0F, 1.0F, 0.5F, argb);
      quad(ctx, t, x0 - g, y1, g, g, 0.0F, 0.5F, 0.5F, 1.0F, argb);
      quad(ctx, t, x1, y1, g, g, 0.5F, 0.5F, 1.0F, 1.0F, argb);
      quad(ctx, t, x0, y0 - g, w, g, 0.5F, 0.0F, 0.5F, 0.5F, argb);
      quad(ctx, t, x0, y1, w, g, 0.5F, 0.5F, 0.5F, 1.0F, argb);
      quad(ctx, t, x0 - g, y0, g, h, 0.0F, 0.5F, 0.5F, 0.5F, argb);
      quad(ctx, t, x1, y0, g, h, 0.5F, 0.5F, 1.0F, 0.5F, argb);
   }

   /** Filled circle with a smooth edge. */
   public static void circle(DrawContext ctx, float cx, float cy, float r, int argb) {
      if (r <= 0.0F) return;
      int y0 = (int)Math.floor(cy - r), y1 = (int)Math.ceil(cy + r);
      for (int y = y0; y < y1; y++) {
         float yc = y + 0.5F - cy;
         float half2 = r * r - yc * yc;
         if (half2 <= 0.0F) {
            continue;
         }
         float half = (float)Math.sqrt(half2);
         float cover = Math.min(1.0F, r - Math.abs(yc) + 0.5F);
         span(ctx, cx - half, cx + half, y, cover >= 1.0F ? argb : alpha(argb, cover));
      }
   }

   /** Ring (circle outline) t pixels thick. */
   public static void ringOutline(DrawContext ctx, float cx, float cy, float r, float t, int argb) {
      int y0 = (int)Math.floor(cy - r), y1 = (int)Math.ceil(cy + r);
      float ri = Math.max(0.0F, r - t);
      for (int y = y0; y < y1; y++) {
         float yc = y + 0.5F - cy;
         float o2 = r * r - yc * yc;
         if (o2 <= 0.0F) continue;
         float o = (float)Math.sqrt(o2);
         float i2 = ri * ri - yc * yc;
         if (i2 <= 0.0F) {
            span(ctx, cx - o, cx + o, y, argb);
         } else {
            float i = (float)Math.sqrt(i2);
            span(ctx, cx - o, cx - i, y, argb);
            span(ctx, cx + i, cx + o, y, argb);
         }
      }
   }

   /** Horizontal gradient from left color to right color, drawn in vertical strips. */
   public static void hgradient(DrawContext ctx, int x0, int y0, int x1, int y1, int left, int right) {
      int w = x1 - x0;
      if (w <= 0 || y1 <= y0) return;
      int steps = Math.max(1, Math.min(w, 48));
      for (int i = 0; i < steps; i++) {
         int a = x0 + w * i / steps, b = x0 + w * (i + 1) / steps;
         if (b > a) ctx.fill(a, y0, b, y1, lerp(left, right, (i + 0.5F) / steps));
      }
   }

   /** A line from (x0,y0) to (x1,y1), t pixels thick, drawn as a rotated strip. */
   public static void line(DrawContext ctx, float x0, float y0, float x1, float y1, float t, int argb) {
      float dx = x1 - x0, dy = y1 - y0;
      float len = (float)Math.sqrt(dx * dx + dy * dy);
      if (len < 0.01F) return;
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.translate(x0, y0);
      m.rotate((float)Math.atan2(dy, dx));
      m.scale(len / 64.0F, t / 4.0F);
      ctx.fill(0, -2, 64, 2, argb);
      m.popMatrix();
   }

   // ---- generated sprites ----

   public static Identifier vignette() {
      if (vignette == null) {
         int S = 128;
         NativeImage img = new NativeImage(S, S, true);
         for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
               float dx = (x + 0.5F) / S * 2.0F - 1.0F, dy = (y + 0.5F) / S * 2.0F - 1.0F;
               float d = (float)Math.sqrt(dx * dx + dy * dy) / 1.4142F;
               float a = clamp01((d - 0.35F) / 0.65F);
               a = a * a * (3.0F - 2.0F * a);
               img.setColorArgb(x, y, Math.round(a * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         vignette = register("vignette", img);
      }
      return vignette;
   }

   /** 64x8 streak, transparent at the left end and brightest at the right (the head). */
   public static Identifier streak() {
      if (streak == null) {
         NativeImage img = new NativeImage(64, 8, true);
         for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 64; x++) {
               float along = (float)Math.pow((x + 0.5F) / 64.0F, 1.6F);
               float across = 1.0F - Math.abs(y + 0.5F - 4.0F) / 4.0F;
               float a = along * (float)Math.pow(clamp01(across), 1.4F);
               img.setColorArgb(x, y, Math.round(a * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         streak = register("streak", img);
      }
      return streak;
   }

   /** Four-pointed sparkle. */
   public static Identifier star() {
      if (star == null) {
         int S = 48;
         NativeImage img = new NativeImage(S, S, true);
         for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
               float dx = (x + 0.5F) / S * 2.0F - 1.0F, dy = (y + 0.5F) / S * 2.0F - 1.0F;
               float ax = Math.abs(dx), ay = Math.abs(dy);
               float a = (float)(Math.exp(-dy * dy * 160.0) * Math.pow(Math.max(0.0F, 1.0F - ax), 2.0)
                  + Math.exp(-dx * dx * 160.0) * Math.pow(Math.max(0.0F, 1.0F - ay), 2.0)
                  + Math.exp(-(dx * dx + dy * dy) * 14.0) * 0.7);
               img.setColorArgb(x, y, Math.round(clamp01(a) * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         star = register("star", img);
      }
      return star;
   }

   /** Bubble: a thin bright ring with a small highlight. */
   public static Identifier bubble() {
      if (bubble == null) {
         int S = 48;
         NativeImage img = new NativeImage(S, S, true);
         for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
               float dx = (x + 0.5F) / S * 2.0F - 1.0F, dy = (y + 0.5F) / S * 2.0F - 1.0F;
               float d = (float)Math.sqrt(dx * dx + dy * dy);
               float a = (float)Math.exp(-Math.pow((d - 0.82F) / 0.07F, 2.0)) * 0.95F;
               if (d < 0.82F) a += 0.10F;
               float hx = dx + 0.35F, hy = dy + 0.38F;
               a += (float)Math.exp(-(hx * hx + hy * hy) * 60.0) * 0.9F;
               if (d > 0.98F) a = 0.0F;
               img.setColorArgb(x, y, Math.round(clamp01(a) * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         bubble = register("bubble", img);
      }
      return bubble;
   }

   /** Soft hollow ring, for the logo glow and focus halos. */
   public static Identifier ring() {
      if (ring == null) {
         int S = 64;
         NativeImage img = new NativeImage(S, S, true);
         for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
               float dx = (x + 0.5F) / S * 2.0F - 1.0F, dy = (y + 0.5F) / S * 2.0F - 1.0F;
               float d = (float)Math.sqrt(dx * dx + dy * dy);
               float a = (float)Math.exp(-Math.pow((d - 0.7F) / 0.18F, 2.0));
               img.setColorArgb(x, y, Math.round(clamp01(a) * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         ring = register("ring", img);
      }
      return ring;
   }
}
