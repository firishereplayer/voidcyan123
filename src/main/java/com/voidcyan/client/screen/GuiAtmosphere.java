package com.voidcyan.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.VoidCyanClient;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Animated click-GUI backdrops: marble veins and drifting mist with a per-theme effect layer
 * (lightning, embers, snow...), parallax depth that follows the cursor, and a cursor light
 * that lights up whatever it passes over.
 */
public final class GuiAtmosphere {
   public static final String[] NAMES = {
      "Black Granite", "Ruby", "Amethyst", "Ocean", "Emerald", "Gold", "Frost", "Inferno", "Midnight", "Sakura"
   };

   private static final int LIGHTNING = 0, EMBERS = 1, STARS = 2, BUBBLES = 3, FIREFLIES = 4, DUST = 5, SNOW = 6, PETALS = 7;

   /** base, vein, mist, accent, effect, vein alpha, mist alpha. */
   private static final int[][] THEMES = {
      {0x0A0A0C, 0xD6DAE3, 0x9AA1AC, 0xE9EDF6, LIGHTNING, 190, 105},
      {0x110508, 0xD0283E, 0x7A1022, 0xFF5466, EMBERS, 170, 120},
      {0x0B0614, 0xA066FF, 0x4E2490, 0xC79BFF, STARS, 160, 125},
      {0x03101A, 0x3297CF, 0x0D4C72, 0x62CCFF, BUBBLES, 160, 125},
      {0x03110B, 0x33C47F, 0x0C5636, 0x63FFB4, FIREFLIES, 160, 120},
      {0x110C03, 0xDDAE40, 0x6A4A10, 0xFFD76E, DUST, 175, 110},
      {0x08101A, 0xC6EAFF, 0x557F9E, 0xE2F5FF, SNOW, 170, 125},
      {0x140503, 0xFF6E1E, 0x88290A, 0xFFA040, EMBERS, 170, 125},
      {0x04050D, 0x4456A0, 0x18214E, 0x93ABFF, STARS, 150, 130},
      {0x13090F, 0xFFA3C8, 0x7A3A5A, 0xFFBEDA, PETALS, 160, 120}
   };

   private static Identifier veins;
   private static Identifier mist;
   private static Identifier light;

   private static final int MAX_P = 70;
   private static final float[] PX = new float[MAX_P], PY = new float[MAX_P], PVX = new float[MAX_P], PVY = new float[MAX_P];
   private static final float[] PLIFE = new float[MAX_P], PSIZE = new float[MAX_P], PSEED = new float[MAX_P];
   private static int particleTheme = -1;
   private static final Random RNG = new Random();
   private static long lastNanos;

   private static final int MAX_BOLT = 48;
   private static final float[] BX = new float[MAX_BOLT], BY = new float[MAX_BOLT];
   private static int boltLen;
   private static int branchFrom;
   private static final float[] BRX = new float[16], BRY = new float[16];
   private static int branchLen;
   private static float boltAge = 99.0F;
   private static float nextBolt = 2.0F;

   // Smoothed cursor for parallax, -1..1 across the window.
   private static float camX, camY;

   private GuiAtmosphere() {
   }

   /** Square, Cool and 3D click GUIs (not the Orbit wheel or its classic skin). */
   public static boolean available() {
      return VoidCyanClient.guiType != 2 && !GuiStyle.orbitSkin;
   }

   public static boolean active() {
      return available() && VoidCyanClient.guiAtmosphereEnabled && VoidCyanClient.guiAtmosphere > 0;
   }

   private static int theme() {
      return Math.max(0, Math.min(THEMES.length - 1, VoidCyanClient.guiAtmosphere - 1));
   }

   /** Cursor light color: the user pick, or the theme accent when set to auto (-1). */
   public static int cursorRgb() {
      return VoidCyanClient.guiCursorLightColor < 0 ? accent() : VoidCyanClient.guiCursorLightColor & 0xFFFFFF;
   }

   /** Smoothed cursor offset (-1..1) used for parallax. */
   static float camX() {
      return camX;
   }

   static float camY() {
      return camY;
   }

   public static int accent() {
      return THEMES[theme()][3];
   }

   // ---- textures ----

   /** Linear-filtered, repeating texture so scaled-up noise stays smooth and can scroll forever. */
   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_atmosphere", image);
         this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
      }
   }

   private static Identifier register(String name, NativeImage image) {
      Identifier id = Identifier.of("voidcyan", "atmosphere/" + name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Smooth(image));
      return id;
   }

   private static float hash(int x, int y) {
      int h = x * 374761393 + y * 668265263;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 0xFFFFFF) / 16777215.0F;
   }

   /** Value noise that wraps every `period` cells, so the textures tile seamlessly. */
   private static float noise(float x, float y, int period) {
      int x0 = (int)Math.floor(x), y0 = (int)Math.floor(y);
      float fx = x - x0, fy = y - y0;
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      int ax = Math.floorMod(x0, period), bx = Math.floorMod(x0 + 1, period);
      int ay = Math.floorMod(y0, period), by = Math.floorMod(y0 + 1, period);
      float top = hash(ax, ay) + (hash(bx, ay) - hash(ax, ay)) * fx;
      float bot = hash(ax, by) + (hash(bx, by) - hash(ax, by)) * fx;
      return top + (bot - top) * fy;
   }

   private static float fbm(float u, float v, int base, int octaves) {
      float sum = 0.0F, amp = 0.5F, norm = 0.0F;
      for (int o = 0; o < octaves; o++) {
         int p = base << o;
         sum += noise(u * p, v * p, p) * amp;
         norm += amp;
         amp *= 0.5F;
      }
      return sum / norm;
   }

   private static void ensureTextures() {
      if (veins != null) return;
      int n = 256;
      NativeImage v = new NativeImage(n, n, false);
      NativeImage m = new NativeImage(n, n, false);
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            float u = (float)x / n, w = (float)y / n;
            float warp = fbm(u, w, 4, 5);
            // Two families of thin cracks; integer frequencies keep them tileable.
            float a = 1.0F - Math.abs((float)Math.sin(Math.PI * 2 * (u * 2 + w) + warp * 9.0F));
            float b = 1.0F - Math.abs((float)Math.sin(Math.PI * 2 * (u - w * 3) + fbm(w, u, 4, 4) * 11.0F));
            float vein = Math.max(Math.max((float)Math.pow(a, 18), (float)Math.pow(b, 26) * 0.8F), Math.max((float)Math.pow(a, 5), (float)Math.pow(b, 7)) * 0.22F);
            float cloud = fbm(u + 0.37F, w + 0.11F, 4, 4);
            float va = Math.min(1.0F, vein + Math.max(0.0F, cloud - 0.45F) * 0.5F);
            v.setColorArgb(x, y, (int)(va * 255) << 24 | 0xFFFFFF);
            float f = fbm(u, w, 3, 5);
            float t = Math.max(0.0F, Math.min(1.0F, (f - 0.38F) / 0.4F));
            m.setColorArgb(x, y, (int)(t * t * (3 - 2 * t) * 255) << 24 | 0xFFFFFF);
         }
      }

      int s = 64;
      NativeImage l = new NativeImage(s, s, false);
      for (int y = 0; y < s; y++) {
         for (int x = 0; x < s; x++) {
            float dx = (x + 0.5F) / s * 2 - 1, dy = (y + 0.5F) / s * 2 - 1;
            float d = dx * dx + dy * dy;
            float a = d >= 1.0F ? 0.0F : (float)Math.exp(-d * 4.0F) * (1.0F - d);
            l.setColorArgb(x, y, (int)(a * 255) << 24 | 0xFFFFFF);
         }
      }

      veins = register("veins", v);
      mist = register("mist", m);
      light = register("light", l);
   }

   // ---- drawing helpers ----

   private static int argb(int alpha, int rgb) {
      return Math.max(0, Math.min(255, alpha)) << 24 | rgb & 0xFFFFFF;
   }

   /** Tiles `tex` over a rect at `scale` screen pixels per texel, scrolled by (ox, oy) screen pixels. */
   private static void tile(DrawContext c, Identifier tex, int x, int y, int w, int h, int ox, int oy, int originX, int originY, int scale, int color) {
      if (w <= 0 || h <= 0) return;
      int size = 256 * scale;
      c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, (float)(x - originX + ox), (float)(y - originY + oy), w, h, size, size, color);
   }

   /** Same layer over the window minus its rounded corners (middle band plus top/bottom strips). */
   private static void layer(DrawContext c, Identifier tex, int x, int y, int w, int h, int r, int ox, int oy, int scale, int color) {
      tile(c, tex, x, y + r, w, h - r * 2, ox, oy, x, y, scale, color);
      tile(c, tex, x + r, y, w - r * 2, r, ox, oy, x, y, scale, color);
      tile(c, tex, x + r, y + h - r, w - r * 2, r, ox, oy, x, y, scale, color);
   }


   /** Tiled drifting mist over a rect, for Environment effects. */
   static void mistBand(DrawContext c, int x, int y, int w, int h, int ox, int oy, int scale, int color) {
      ensureTextures();
      tile(c, mist, x, y, w, h, ox, oy, x, y, scale, color);
   }

   private static void glow(DrawContext c, float cx, float cy, float size, int color) {
      int s = Math.max(2, Math.round(size));
      c.drawTexture(RenderPipelines.GUI_TEXTURED, light, Math.round(cx - s / 2.0F), Math.round(cy - s / 2.0F), 0.0F, 0.0F, s, s, s, s, color);
   }

   // ---- main backdrop ----

   /** Draws the backdrop inside the click-GUI window (call right after the window body). */
   public static void render(DrawContext c, int x, int y, int w, int h, int mouseX, int mouseY, float open) {
      if (!active() || open <= 0.02F) return;
      ensureTextures();
      int[] t = THEMES[theme()];
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      float time = (float)(System.currentTimeMillis() % 3_600_000L) / 1000.0F;

      float tx = VoidCyanClient.guiParallax ? Math.max(-1.0F, Math.min(1.0F, (mouseX - (x + w / 2.0F)) / (w / 2.0F))) : 0.0F;
      float ty = VoidCyanClient.guiParallax ? Math.max(-1.0F, Math.min(1.0F, (mouseY - (y + h / 2.0F)) / (h / 2.0F))) : 0.0F;
      float k = 1.0F - (float)Math.exp(-dt * 6.0F);
      camX += (tx - camX) * k;
      camY += (ty - camY) * k;

      int r = GuiStyle.rounded() ? GuiStyle.WINDOW_RADIUS : 0;
      int a = (int)(open * 255);
      GuiStyle.roundedRect(c, x, y, w, h, GuiStyle.WINDOW_RADIUS, argb((int)(a * 0.97F), t[0]));
      int la = a * VoidCyanClient.guiAtmoOpacity / 100;

      // Far layer: marble veins, barely moving. Mid/near: two mist sheets drifting opposite ways.
      // Each layer shifts with the cursor by a different amount, which is what sells the depth.
      layer(c, veins, x, y, w, h, r, (int)(time * 2 + camX * 6), (int)(camY * 6), 3, argb(t[5] * la / 255, t[1]));
      layer(c, mist, x, y, w, h, r, (int)(time * 9 + camX * 16), (int)(time * 2 + camY * 12), 3, argb(t[6] * la / 255, t[2]));
      layer(c, mist, x, y, w, h, r, (int)(-time * 14 + camX * 30 + 97), (int)(-time * 3 + camY * 22 + 41), 4, argb(t[6] * la / 300, t[2]));

      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      effects(c, t, x, y, w, h, dt, la);
      if (VoidCyanClient.guiCursorLight && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h) {
         glow(c, mouseX, mouseY, 360, argb(a * 28 / 255, cursorRgb()));
         glow(c, mouseX, mouseY, 140, argb(a * 34 / 255, cursorRgb()));
      }

      // Soft vignette so the content reads on top.
      // Split at the corner radius so the gradient never fills the rounded corners.
      int q = h / 4;
      int top = a * 70 / 255, bottom = a * 90 / 255;
      int topMid = top * (q - r) / Math.max(1, q), bottomMid = bottom * (q - r) / Math.max(1, q);
      c.fillGradient(x + r, y, x + w - r, y + r, argb(top, 0), argb(topMid, 0));
      c.fillGradient(x, y + r, x + w, y + q, argb(topMid, 0), 0);
      c.fillGradient(x, y + h - q, x + w, y + h - r, 0, argb(bottomMid, 0));
      c.fillGradient(x + r, y + h - r, x + w - r, y + h, argb(bottomMid, 0), argb(bottom, 0));
      c.disableScissor();
   }

   // ---- effects ----

   private static void spawn(int i, int fx, boolean anywhere) {
      PX[i] = RNG.nextFloat();
      PSEED[i] = RNG.nextFloat() * 100.0F;
      PLIFE[i] = 0.0F;
      switch (fx) {
         case EMBERS, DUST, BUBBLES -> {
            PY[i] = anywhere ? RNG.nextFloat() : 1.05F;
            PVX[i] = (RNG.nextFloat() - 0.5F) * 0.02F;
            PVY[i] = -(fx == EMBERS ? 0.06F + RNG.nextFloat() * 0.1F : fx == DUST ? 0.015F + RNG.nextFloat() * 0.03F : 0.04F + RNG.nextFloat() * 0.05F);
            PSIZE[i] = fx == EMBERS ? 3 + RNG.nextFloat() * 5 : fx == DUST ? 2 + RNG.nextFloat() * 3 : 4 + RNG.nextFloat() * 7;
         }
         case SNOW, PETALS -> {
            PY[i] = anywhere ? RNG.nextFloat() : -0.05F;
            PVX[i] = (fx == PETALS ? 0.03F : 0.0F) + (RNG.nextFloat() - 0.5F) * 0.02F;
            PVY[i] = fx == SNOW ? 0.03F + RNG.nextFloat() * 0.05F : 0.04F + RNG.nextFloat() * 0.04F;
            PSIZE[i] = fx == SNOW ? 2 + RNG.nextFloat() * 4 : 3 + RNG.nextFloat() * 3;
         }
         default -> {
            PY[i] = RNG.nextFloat();
            PVX[i] = (RNG.nextFloat() - 0.5F) * (fx == FIREFLIES ? 0.04F : 0.0F);
            PVY[i] = (RNG.nextFloat() - 0.5F) * (fx == FIREFLIES ? 0.04F : 0.0F);
            PSIZE[i] = fx == FIREFLIES ? 5 + RNG.nextFloat() * 6 : 1.5F + RNG.nextFloat() * 3.5F;
            PLIFE[i] = anywhere ? RNG.nextFloat() * 6 : 0.0F;
         }
      }
   }

   private static void effects(DrawContext c, int[] t, int x, int y, int w, int h, float dt, int a) {
      int fx = t[4];
      int count = switch (fx) {
         case LIGHTNING -> 0;
         case EMBERS -> theme() == 7 ? 60 : 38;
         case STARS -> 55;
         case SNOW -> 60;
         default -> 34;
      };
      if (particleTheme != theme()) {
         particleTheme = theme();
         for (int i = 0; i < MAX_P; i++) spawn(i, fx, true);
         boltAge = 99.0F;
      }

      for (int i = 0; i < count; i++) {
         PLIFE[i] += dt;
         PX[i] += PVX[i] * dt;
         PY[i] += PVY[i] * dt;
         float sway = (float)Math.sin(PLIFE[i] * 1.7F + PSEED[i]);
         float px = x + (PX[i] + sway * (fx == PETALS || fx == SNOW || fx == EMBERS ? 0.012F : 0.0F) + camX * 0.02F * PSIZE[i] / 4) * w;
         float py = y + (PY[i] + camY * 0.02F * PSIZE[i] / 4) * h;
         if (PY[i] < -0.08F || PY[i] > 1.08F || PX[i] < -0.08F || PX[i] > 1.08F) {
            spawn(i, fx, false);
            continue;
         }

         switch (fx) {
            case EMBERS -> {
               float life = Math.max(0.0F, 1.0F - (1.0F - PY[i]) * 0.9F);
               glow(c, px, py, PSIZE[i] * 4, argb((int)(a * 0.85F * life), t[3]));
               c.fill((int)px, (int)py, (int)px + 1, (int)py + 1, argb((int)(a * life), 0xFFF0C0));
            }
            case STARS -> {
               float tw = 0.5F + 0.5F * (float)Math.sin(PLIFE[i] * (1.5F + PSEED[i] % 2) + PSEED[i]);
               c.fill((int)px, (int)py, (int)px + 1, (int)py + 1, argb((int)(a * (0.3F + tw * 0.7F)), 0xFFFFFF));
               if (PSIZE[i] > 3.5F) glow(c, px + 0.5F, py + 0.5F, PSIZE[i] * 3, argb((int)(a * 0.7F * tw), t[3]));
            }
            case BUBBLES -> {
               int s = (int)PSIZE[i];
               GuiStyle.roundedOutline(c, (int)px, (int)py, s, s, s / 2, argb(a * 70 / 255, t[3]));
               c.fill((int)px + s / 4, (int)py + s / 4, (int)px + s / 4 + 1, (int)py + s / 4 + 1, argb(a * 160 / 255, 0xFFFFFF));
            }
            case FIREFLIES -> {
               PVX[i] += (float)Math.sin(PLIFE[i] * 0.9F + PSEED[i]) * 0.02F * dt;
               PVY[i] += (float)Math.cos(PLIFE[i] * 0.7F + PSEED[i]) * 0.02F * dt;
               float pulse = 0.35F + 0.65F * Math.max(0.0F, (float)Math.sin(PLIFE[i] * 1.3F + PSEED[i]));
               glow(c, px, py, PSIZE[i] * 4, argb((int)(a * 0.9F * pulse), t[3]));
               c.fill((int)px, (int)py, (int)px + 1, (int)py + 1, argb((int)(a * pulse), 0xFFFFFF));
            }
            case DUST -> glow(c, px, py, PSIZE[i] * 2.5F, argb((int)(a * 0.8F * (0.5F + 0.5F * sway)), t[3]));
            case SNOW -> {
               glow(c, px, py, PSIZE[i] * 2.2F, argb(a * 210 / 255, 0xFFFFFF));
            }
            case PETALS -> {
               int s = (int)PSIZE[i];
               boolean flip = Math.sin(PLIFE[i] * 2.4F + PSEED[i]) > 0;
               int pw = flip ? s : Math.max(1, s / 2), ph = flip ? Math.max(1, s / 2) : s;
               GuiStyle.roundedRect(c, (int)px, (int)py, pw + 1, ph + 1, 1, argb(a * 200 / 255, t[3]));
            }
            default -> {
            }
         }
      }

      if (fx == LIGHTNING) lightning(c, t, x, y, w, h, dt, a);
   }

   // ---- lightning ----

   private static void newBolt() {
      float px = 0.15F + RNG.nextFloat() * 0.7F, py = -0.02F;
      float dir = (RNG.nextFloat() - 0.5F) * 0.6F;
      boltLen = 0;
      while (boltLen < MAX_BOLT && py < 1.02F) {
         BX[boltLen] = px;
         BY[boltLen] = py;
         boltLen++;
         px += dir * 0.03F + (RNG.nextFloat() - 0.5F) * 0.07F;
         py += 0.025F + RNG.nextFloat() * 0.04F;
      }

      branchFrom = boltLen > 6 ? 2 + RNG.nextInt(boltLen / 2) : 0;
      branchLen = 0;
      if (branchFrom > 0) {
         float bx = BX[branchFrom], by = BY[branchFrom];
         float bd = RNG.nextBoolean() ? 1.0F : -1.0F;
         while (branchLen < BRX.length) {
            BRX[branchLen] = bx;
            BRY[branchLen] = by;
            branchLen++;
            bx += bd * (0.02F + RNG.nextFloat() * 0.04F);
            by += 0.015F + RNG.nextFloat() * 0.03F;
         }
      }
   }

   private static void segment(DrawContext c, float x1, float y1, float x2, float y2, int core, int halo) {
      float dx = x2 - x1, dy = y2 - y1;
      int steps = Math.max(1, (int)Math.max(Math.abs(dx), Math.abs(dy)));
      for (int s = 0; s <= steps; s++) {
         int px = Math.round(x1 + dx * s / steps), py = Math.round(y1 + dy * s / steps);
         c.fill(px - 1, py - 1, px + 2, py + 2, halo);
         c.fill(px, py, px + 1, py + 1, core);
      }
   }

   private static void lightning(DrawContext c, int[] t, int x, int y, int w, int h, float dt, int a) {
      boltAge += dt;
      nextBolt -= dt;
      if (nextBolt <= 0.0F) {
         newBolt();
         boltAge = 0.0F;
         nextBolt = 2.5F + RNG.nextFloat() * 4.5F;
      }

      if (boltAge > 0.9F || boltLen < 2) return;
      // Bright strike, a quick flicker, then a fading afterglow.
      float f = boltAge < 0.08F ? 1.0F : boltAge < 0.14F ? 0.35F : boltAge < 0.22F ? 0.9F : Math.max(0.0F, 1.0F - (boltAge - 0.22F) / 0.68F);
      if (boltAge < 0.25F) GuiStyle.roundedRect(c, x, y, w, h, GuiStyle.WINDOW_RADIUS, argb((int)(a * 0.10F * f), t[3]));
      int core = argb((int)(a * f), 0xFFFFFF);
      int halo = argb((int)(a * 0.22F * f), t[3]);
      for (int i = 1; i < boltLen; i++) {
         segment(c, x + BX[i - 1] * w, y + BY[i - 1] * h, x + BX[i] * w, y + BY[i] * h, core, halo);
      }

      int bcore = argb((int)(a * f * 0.6F), 0xFFFFFF);
      for (int i = 1; i < branchLen; i++) {
         segment(c, x + BRX[i - 1] * w, y + BRY[i - 1] * h, x + BRX[i] * w, y + BRY[i] * h, bcore, halo);
      }

      glow(c, x + BX[0] * w, y + BY[0] * h + 6, 120, argb((int)(a * 0.35F * f), t[3]));
   }

   // ---- cursor light on cards ----

   /** Lights a card from the cursor: a soft spot on its surface and a brighter edge on the side nearest the cursor. */
   public static void cardLight(DrawContext c, int x, int y, int w, int h, int radius, int mouseX, int mouseY, float alpha) {
      if (!active() || !VoidCyanClient.guiCursorLight || light == null) return;
      float dx = Math.max(Math.max(x - mouseX, 0), mouseX - (x + w));
      float dy = Math.max(Math.max(y - mouseY, 0), mouseY - (y + h));
      float d = (float)Math.sqrt(dx * dx + dy * dy);
      float near = Math.max(0.0F, 1.0F - d / 70.0F);
      if (near <= 0.0F) return;
      int acc = cursorRgb();
      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      glow(c, mouseX, mouseY, 220, argb((int)(alpha * 60 * near), acc));
      c.disableScissor();
      GuiStyle.roundedOutline(c, x, y, w, h, radius, argb((int)(alpha * 120 * near), acc));
   }


   // ---- picker card (shown under GUI Type while the 3D type is selected) ----

   public static final String[] ENV_NAMES = {"Off", "Money", "Sakura", "Rain", "Autumn", "Snow", "Lightning", "Deep Mist"};
   private static final int COLS = 5;
   private static final int TILE_H = 46;
   private static final int GAP = 6;
   private static final int GRID_Y = 30;
   private static final int ENV_Y = GRID_Y + 2 * TILE_H + GAP + 12;
   private static final int OPACITY_Y = ENV_Y + 62;
   public static final int CARD_H = OPACITY_Y + 30;

   /** Click results for the caller: nothing hit, handled, or open the cursor light color picker. */
   public static final int MISS = 0, HANDLED = 1, PICK_CURSOR_COLOR = 2;

   private static int tileW(int width) {
      return (width - 24 - (COLS - 1) * GAP) / COLS;
   }

   /** Small live preview of a theme (veins + mist + accent glow), no particles. */
   private static void preview(DrawContext c, int theme, int x, int y, int w, int h, float alpha) {
      ensureTextures();
      int[] t = THEMES[theme];
      float time = (float)(System.currentTimeMillis() % 3_600_000L) / 1000.0F;
      int a = (int)(alpha * 255);
      c.fill(x, y, x + w, y + h, argb(a, t[0]));
      tile(c, veins, x, y, w, h, (int)(time * 2) + theme * 37, theme * 53, x, y, 1, argb(t[5] * a / 255, t[1]));
      tile(c, mist, x, y, w, h, (int)(time * 8) + theme * 29, theme * 17, x, y, 2, argb(t[6] * a / 255, t[2]));
      glow(c, x + w * 0.75F, y + h * 0.3F, h * 1.6F, argb(a * 50 / 255, t[3]));
   }

   /** Card height for the current state: just the header row while the switch is off. */
   public static int cardHeight() {
      return VoidCyanClient.guiAtmosphereEnabled ? CARD_H : COLLAPSED_H;
   }

   public static final int COLLAPSED_H = 28;

   /** Header controls, right to left: master switch, color swatch, Cursor Light, 3D Depth. */
   private static int[] header(TextRenderer tr, int x, int width) {
      int swW = 40;
      int switchX = x + width - 12 - swW;
      int sw = 18;
      int swX = switchX - 8 - sw;
      int lightW = GuiStyle.chipWidth(tr, "Cursor Light");
      int lx = swX - 6 - lightW;
      int depthW = GuiStyle.chipWidth(tr, "3D Depth");
      int dx = lx - 6 - depthW;
      return new int[]{swX, sw, lx, lightW, dx, depthW, switchX, swW};
   }

   /** Chip position {x, y offset}; wraps to a second row when the card is too narrow. */
   private static int[] envPos(TextRenderer tr, int x, int width, int i) {
      int cx = x + 12, row = 0;
      for (int k = 0; k <= i; k++) {
         int cw = GuiStyle.chipWidth(tr, ENV_NAMES[k]);
         if (cx + cw > x + width - 12 && cx > x + 12) {
            cx = x + 12;
            row++;
         }
         if (k == i) return new int[]{cx, row * 22};
         cx += cw + 5;
      }
      return new int[]{cx, 0};
   }

   public static void drawPicker(DrawContext c, TextRenderer tr, int x, int y, int width, int mouseX, int mouseY, float alpha) {
      int a = (int)(alpha * 255);
      int primary = VoidCyanClient.getPrimaryColor();
      GuiStyle.text(c, tr, "Atmosphere", x + 12, y + 10, argb(a, 0xFFFFFF));
      int[] hd = header(tr, x, width);
      int chipY = y + 5;
      boolean on = VoidCyanClient.guiAtmosphereEnabled;
      GuiStyle.toggleSwitch(c, hd[6], chipY + 1, hd[7], 16, on, on ? 1.0F : 0.0F, primary, alpha);
      if (!on) return;
      GuiStyle.chip(c, tr, "Cursor Light", hd[2], chipY, VoidCyanClient.guiCursorLight, GuiStyle.inRect(mouseX, mouseY, hd[2], chipY, hd[3], 18) ? 1 : 0, primary, alpha);
      GuiStyle.chip(c, tr, "3D Depth", hd[4], chipY, VoidCyanClient.guiParallax, GuiStyle.inRect(mouseX, mouseY, hd[4], chipY, hd[5], 18) ? 1 : 0, primary, alpha);

      // Cursor light color swatch (left click: pick, right click: back to the theme color).
      boolean swHov = GuiStyle.inRect(mouseX, mouseY, hd[0], chipY, hd[1], 18);
      GuiStyle.roundedRect(c, hd[0], chipY, hd[1], 18, 5, argb(a, cursorRgb()));
      GuiStyle.roundedOutline(c, hd[0], chipY, hd[1], 18, 5, argb(a * (swHov ? 255 : 110) / 255, 0xFFFFFF));
      if (VoidCyanClient.guiCursorLightColor < 0) GuiStyle.textCentered(c, tr, "A", hd[0] + hd[1] / 2 + 1, chipY + 5, argb(a * 200 / 255, 0x101010));
      if (swHov) {
         String tip = VoidCyanClient.guiCursorLightColor < 0 ? "Light color: theme (click to pick)" : "Light color (right click: theme)";
         GuiStyle.text(c, tr, tip, hd[0] + hd[1] - tr.getWidth(tip), chipY + 21, argb(a * 200 / 255, 0xFFFFFF));
      }

      int tw = tileW(width);
      for (int i = 0; i < NAMES.length; i++) {
         int tx = x + 12 + i % COLS * (tw + GAP);
         int ty = y + GRID_Y + i / COLS * (TILE_H + GAP);
         boolean sel = VoidCyanClient.guiAtmosphere == i + 1;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, tx, ty, tw, TILE_H);
         c.enableScissor(tx + 1, ty + 1, tx + tw - 1, ty + TILE_H - 1);
         preview(c, i, tx + 1, ty + 1, tw - 2, TILE_H - 2, alpha);
         c.fillGradient(tx, ty + TILE_H - 18, tx + tw, ty + TILE_H, 0, argb(a * 170 / 255, 0));
         c.disableScissor();
         int acc = THEMES[i][3];
         GuiStyle.roundedOutline(c, tx, ty, tw, TILE_H, 6, sel ? argb(a, acc) : argb(a * (hov ? 110 : 45) / 255, 0xFFFFFF));
         if (sel) GuiStyle.roundedOutline(c, tx - 1, ty - 1, tw + 2, TILE_H + 2, 7, argb(a * 70 / 255, acc));
         GuiStyle.roundedRect(c, tx + 6, ty + TILE_H - 11, 5, 5, 2, argb(a, acc));
         String name = NAMES[i];
         if (tr.getWidth(name) > tw - 18) name = name.substring(name.indexOf(' ') + 1);
         GuiStyle.text(c, tr, name, tx + 14, ty + TILE_H - 13, argb(a * (sel || hov ? 255 : 200) / 255, 0xFFFFFF));
      }

      int ey = y + ENV_Y;
      GuiStyle.text(c, tr, "Environment", x + 12, ey, argb(a * 200 / 255, 0xFFFFFF));
      ey += 13;
      for (int i = 0; i < ENV_NAMES.length; i++) {
         int[] ep = envPos(tr, x, width, i);
         int ex = ep[0];
         int ew = GuiStyle.chipWidth(tr, ENV_NAMES[i]);
         GuiStyle.chip(c, tr, ENV_NAMES[i], ex, ey + ep[1], VoidCyanClient.guiEnvironment == i, GuiStyle.inRect(mouseX, mouseY, ex, ey + ep[1], ew, 18) ? 1 : 0, primary, alpha);
      }

      int third = (width - 24) / 3;
      int sy = y + OPACITY_Y;
      opacitySlider(c, tr, "Background", VoidCyanClient.guiAtmoOpacity, x + 12, sy, third - 12, mouseX, mouseY, primary, alpha);
      opacitySlider(c, tr, "Environment", VoidCyanClient.guiEnvOpacity, x + 12 + third, sy, third - 12, mouseX, mouseY, primary, alpha);
      opacitySlider(c, tr, "Modules", VoidCyanClient.guiCardOpacity, x + 12 + third * 2, sy, third - 12, mouseX, mouseY, primary, alpha);
   }

   private static void opacitySlider(DrawContext c, TextRenderer tr, String label, int value, int x, int y, int w, int mouseX, int mouseY, int primary, float alpha) {
      int a = (int)(alpha * 255);
      GuiStyle.text(c, tr, label, x, y, argb(a * 200 / 255, 0xFFFFFF));
      String v = value + "%";
      GuiStyle.text(c, tr, v, x + w - tr.getWidth(v), y, argb(a, 0xFFFFFF));
      GuiStyle.slider(c, x, y + 13, w, value / 100.0F, primary, alpha, GuiStyle.inRect(mouseX, mouseY, x, y + 8, w, 16));
   }

   // Opacity slider drag state (set on click, updated by ClickGuiScreen.mouseDragged).
   private static int dragWhich = -1, dragX, dragW;

   private static void setOpacity(int which, double mx) {
      int v = (int)Math.round(Math.max(0.0, Math.min(1.0, (mx - dragX) / dragW)) * 100.0);
      if (which == 0) VoidCyanClient.guiAtmoOpacity = v;
      else if (which == 1) VoidCyanClient.guiEnvOpacity = v;
      else VoidCyanClient.guiCardOpacity = v;
   }

   public static boolean dragSlider(double mx) {
      if (dragWhich < 0) return false;
      setOpacity(dragWhich, mx);
      return true;
   }

   public static void releaseSlider() {
      dragWhich = -1;
   }

   public static int clickPicker(TextRenderer tr, double mx, double my, int button, int x, int y, int width) {
      int ix = (int)mx, iy = (int)my;
      int[] hd = header(tr, x, width);
      int chipY = y + 5;
      if (GuiStyle.inRect(ix, iy, hd[6], chipY, hd[7], 18)) {
         VoidCyanClient.guiAtmosphereEnabled = !VoidCyanClient.guiAtmosphereEnabled;
         if (VoidCyanClient.guiAtmosphereEnabled && VoidCyanClient.guiAtmosphere <= 0) VoidCyanClient.guiAtmosphere = 1;
         VoidCyanClient.saveConfig();
         return HANDLED;
      }

      if (!VoidCyanClient.guiAtmosphereEnabled) return MISS;

      int third = (width - 24) / 3;
      int sy = y + OPACITY_Y;
      for (int s = 0; s < 3; s++) {
         int sx = x + 12 + s * third;
         if (GuiStyle.inRect(ix, iy, sx, sy + 8, third - 12, 16)) {
            dragWhich = s;
            dragX = sx;
            dragW = third - 12;
            setOpacity(s, mx);
            return HANDLED;
         }
      }
      if (GuiStyle.inRect(ix, iy, hd[0], chipY, hd[1], 18)) {
         if (button == 1) {
            VoidCyanClient.guiCursorLightColor = -1;
            VoidCyanClient.saveConfig();
            return HANDLED;
         }
         return PICK_CURSOR_COLOR;
      }

      if (GuiStyle.inRect(ix, iy, hd[2], chipY, hd[3], 18)) {
         VoidCyanClient.guiCursorLight = !VoidCyanClient.guiCursorLight;
      } else if (GuiStyle.inRect(ix, iy, hd[4], chipY, hd[5], 18)) {
         VoidCyanClient.guiParallax = !VoidCyanClient.guiParallax;
      } else {
         int hit = -1;
         int tw = tileW(width);
         for (int i = 0; i < NAMES.length; i++) {
            if (GuiStyle.inRect(ix, iy, x + 12 + i % COLS * (tw + GAP), y + GRID_Y + i / COLS * (TILE_H + GAP), tw, TILE_H)) hit = i;
         }

         if (hit >= 0) {
            VoidCyanClient.guiAtmosphere = hit + 1;
         } else {
            for (int i = 0; i < ENV_NAMES.length; i++) {
               int[] ep = envPos(tr, x, width, i);
               if (GuiStyle.inRect(ix, iy, ep[0], y + ENV_Y + 13 + ep[1], GuiStyle.chipWidth(tr, ENV_NAMES[i]), 18)) hit = i;
            }
            if (hit < 0) return MISS;
            VoidCyanClient.guiEnvironment = hit;
         }
      }

      VoidCyanClient.saveConfig();
      return HANDLED;
   }
}
