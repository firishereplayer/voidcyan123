package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.Random;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * Environment layer for the 3D GUI: things falling through the window behind the content.
 * Each piece tumbles in 3D by squashing one axis with cos(flip), so bills and leaves turn over as they fall.
 */
final class Environment {
   private static final int OFF = 0, MONEY = 1, SAKURA = 2, RAIN = 3, AUTUMN = 4, SNOW = 5, LIGHTNING = 6, DEEP_MIST = 7;
   private static final int MAX = 70;
   private static final float[] X = new float[MAX], Y = new float[MAX], VX = new float[MAX], VY = new float[MAX];
   private static final float[] ROT = new float[MAX], VROT = new float[MAX], FLIP = new float[MAX], VFLIP = new float[MAX];
   private static final float[] SIZE = new float[MAX], PHASE = new float[MAX];
   private static final int[] COLOR = new int[MAX], KIND = new int[MAX];
   private static final float[] SPLASH_X = new float[24], SPLASH_T = new float[24];
   private static int splashNext;
   private static int current = -1;
   private static final Random RNG = new Random();

   private static final int[] AUTUMN_COLORS = {0xFFFFFF, 0xFFD2C4, 0xFFF0C8, 0xF0D8C0, 0xFFE4D0};
   private static final int[] SAKURA_COLORS = {0xFFFFFF, 0xFFF0F4, 0xFFE6EE, 0xFFFAFC};

   private Environment() {
   }

   private static int count(int env) {
      return switch (env) {
         case MONEY -> 34;
         case SAKURA -> 46;
         case RAIN -> 70;
         case AUTUMN -> 30;
         case SNOW -> 60;
         default -> 0;
      };
   }

   private static void spawn(int i, int env, boolean anywhere) {
      X[i] = RNG.nextFloat() * 1.1F - 0.05F;
      Y[i] = anywhere ? RNG.nextFloat() : -0.06F - RNG.nextFloat() * 0.1F;
      ROT[i] = RNG.nextFloat() * 6.283F;
      FLIP[i] = RNG.nextFloat() * 6.283F;
      PHASE[i] = RNG.nextFloat() * 100.0F;
      KIND[i] = 0;
      switch (env) {
         case MONEY -> {
            KIND[i] = RNG.nextFloat() < 0.3F ? 1 : 0;
            VX[i] = (RNG.nextFloat() - 0.5F) * 0.03F;
            VY[i] = 0.06F + RNG.nextFloat() * 0.05F;
            VROT[i] = (RNG.nextFloat() - 0.5F) * 2.0F;
            VFLIP[i] = 2.0F + RNG.nextFloat() * 3.0F;
            SIZE[i] = KIND[i] == 1 ? 5.0F + RNG.nextFloat() * 2.0F : 16.0F + RNG.nextFloat() * 8.0F;
         }
         case SAKURA, AUTUMN -> {
            VX[i] = 0.02F + RNG.nextFloat() * 0.03F;
            VY[i] = env == SAKURA ? 0.045F + RNG.nextFloat() * 0.04F : 0.05F + RNG.nextFloat() * 0.05F;
            VROT[i] = (RNG.nextFloat() - 0.5F) * 3.0F;
            VFLIP[i] = 1.5F + RNG.nextFloat() * 2.5F;
            SIZE[i] = env == SAKURA ? 6.0F + RNG.nextFloat() * 4.0F : 9.0F + RNG.nextFloat() * 5.0F;
            COLOR[i] = env == SAKURA ? SAKURA_COLORS[RNG.nextInt(SAKURA_COLORS.length)] : AUTUMN_COLORS[RNG.nextInt(AUTUMN_COLORS.length)];
         }
         case RAIN -> {
            VX[i] = -0.08F;
            VY[i] = 0.9F + RNG.nextFloat() * 0.5F;
            SIZE[i] = 10.0F + RNG.nextFloat() * 12.0F;
         }
         case SNOW -> {
            VX[i] = (RNG.nextFloat() - 0.5F) * 0.02F;
            VY[i] = 0.025F + RNG.nextFloat() * 0.04F;
            SIZE[i] = 2.0F + RNG.nextFloat() * 3.5F;
         }
         default -> {
         }
      }
   }

   private static int argb(int a, int rgb) {
      return Math.max(0, Math.min(255, a)) << 24 | rgb & 0xFFFFFF;
   }

   private static long lastNanos;

   /** Falls across the whole screen, over the GUI (atmosphere switch on). */
   static void render(DrawContext c, int w, int h, float open, int mouseX, int mouseY, int wx, int wy, int ww, int wh) {
      int env = VoidCyanClient.guiEnvironment;
      if (!GuiAtmosphere.available() || !VoidCyanClient.guiAtmosphereEnabled || env <= OFF || env > DEEP_MIST || open <= 0.02F) return;
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      int x = 0, y = 0;
      int a = (int)(open * 255) * VoidCyanClient.guiEnvOpacity / 100;
      float camX = GuiAtmosphere.camX(), camY = GuiAtmosphere.camY();
      if (env == DEEP_MIST) return; // drawn behind the content by renderBackground

      if (env == LIGHTNING) return; // drawn behind the content by renderBackground

      com.voidcyan.client.module.EnvTextures.ensure();
      int n = count(env);
      if (current != env) {
         current = env;
         for (int i = 0; i < MAX; i++) spawn(i, env, true);
         for (int i = 0; i < SPLASH_T.length; i++) SPLASH_T[i] = 9.0F;
      }

      Matrix3x2fStack m = c.getMatrices();
      for (int i = 0; i < n; i++) {
         PHASE[i] += dt;
         float sway = env == SAKURA || env == AUTUMN ? (float)Math.sin(PHASE[i] * 1.6F) * 0.05F : env == MONEY ? (float)Math.sin(PHASE[i] * 1.2F) * 0.03F : 0.0F;
         X[i] += (VX[i] + sway) * dt;
         Y[i] += VY[i] * dt;
         ROT[i] += VROT[i] * dt;
         FLIP[i] += VFLIP[i] * dt;
         if (Y[i] > 1.06F || X[i] < -0.1F || X[i] > 1.1F) {
            if (env == RAIN && Y[i] > 1.0F) {
               SPLASH_X[splashNext] = X[i];
               SPLASH_T[splashNext] = 0.0F;
               splashNext = (splashNext + 1) % SPLASH_X.length;
            }
            spawn(i, env, false);
            continue;
         }

         // Nearer (bigger) pieces move more with the cursor: depth.
         float depth = SIZE[i] / 12.0F;
         float px = x + X[i] * w + camX * 10.0F * depth;
         float py = y + Y[i] * h + camY * 8.0F * depth;
         float flip = (float)Math.cos(FLIP[i]);
         switch (env) {
            case MONEY -> {
               m.pushMatrix();
               m.translate(px, py);
               m.rotate(ROT[i]);
               m.scale(Math.max(0.12F, Math.abs(flip)), 1.0F);
               if (KIND[i] == 1) coin(c, SIZE[i], flip, a);
               else bill(c, SIZE[i], flip, a);
               m.popMatrix();
            }
            case SAKURA -> {
               m.pushMatrix();
               m.translate(px, py);
               m.rotate(ROT[i]);
               m.scale(Math.max(0.15F, Math.abs(flip)), 1.0F);
               petal(c, SIZE[i], COLOR[i], a);
               m.popMatrix();
            }
            case AUTUMN -> {
               m.pushMatrix();
               m.translate(px, py);
               m.rotate(ROT[i]);
               m.scale(Math.max(0.15F, Math.abs(flip)), 1.0F);
               leaf(c, SIZE[i], COLOR[i], flip, a);
               m.popMatrix();
            }
            case RAIN -> {
               m.pushMatrix();
               m.translate(px, py);
               m.rotate(0.09F);
               c.fill(0, 0, 1, (int)SIZE[i], argb(a * 70 / 255, 0xBFD8FF));
               c.fill(0, (int)SIZE[i] - 2, 1, (int)SIZE[i], argb(a * 140 / 255, 0xE4EEFF));
               m.popMatrix();
            }
            case SNOW -> {
               int s = Math.max(1, Math.round(SIZE[i]));
               GuiStyle.roundedRect(c, (int)px, (int)py, s, s, s / 2, argb(a * (120 + (int)(SIZE[i] * 25)) / 255, 0xFFFFFF));
            }
            default -> {
            }
         }
      }

      if (env == RAIN) {
         for (int i = 0; i < SPLASH_T.length; i++) {
            if (SPLASH_T[i] > 0.35F) continue;
            SPLASH_T[i] += dt;
            float t = SPLASH_T[i] / 0.35F;
            int sx = (int)(x + SPLASH_X[i] * w), sy = y + h - 4;
            int spread = 1 + (int)(t * 5);
            int al = (int)(a * 0.5F * (1.0F - t));
            c.fill(sx - spread, sy - (int)(t * 3), sx - spread + 1, sy - (int)(t * 3) + 1, argb(al, 0xDCE8FF));
            c.fill(sx + spread, sy - (int)(t * 3), sx + spread + 1, sy - (int)(t * 3) + 1, argb(al, 0xDCE8FF));
            c.fill(sx - spread, sy, sx + spread + 1, sy + 1, argb(al / 2, 0xDCE8FF));
         }
      }
   }

   /** Textured piece centered on the origin (the matrix already holds the tumble). */
   private static void sprite(DrawContext c, net.minecraft.util.Identifier tex, int w, int h, int tint, int a) {
      c.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, tex, -w / 2, -h / 2, 0.0F, 0.0F, w, h, w, h, argb(a, tint));
   }

   private static void bill(DrawContext c, float size, float flip, int a) {
      int w = Math.max(4, Math.round(size * 1.3F));
      sprite(c, com.voidcyan.client.module.EnvTextures.BILL, w, Math.max(2, Math.round(w * com.voidcyan.client.module.EnvTextures.BILL_ASPECT)), flip < 0 ? 0xD8E0D8 : 0xFFFFFF, a * 240 / 255);
   }

   private static void coin(DrawContext c, float size, float flip, int a) {
      int s = Math.max(3, Math.round(size * 2));
      sprite(c, com.voidcyan.client.module.EnvTextures.COIN, s, s, flip < 0 ? 0xD8C8A0 : 0xFFFFFF, a);
   }

   private static void petal(DrawContext c, float size, int color, int a) {
      int s = Math.max(4, Math.round(size * 2.4F));
      sprite(c, com.voidcyan.client.module.EnvTextures.SAKURA, s, s, color, a * 240 / 255);
   }

   private static void leaf(DrawContext c, float size, int color, float flip, int a) {
      int s = Math.max(4, Math.round(size * 2.2F));
      sprite(c, com.voidcyan.client.module.EnvTextures.MAPLE, s, s, flip < 0 ? darker(color) : color, a * 240 / 255);
   }

   private static int darker(int rgb) {
      return (rgb >> 16 & 255) * 3 / 4 << 16 | (rgb >> 8 & 255) * 3 / 4 << 8 | (rgb & 255) * 3 / 4;
   }

   // ---- lightning: bolts inside the GUI window (no screen flash) ----

   private static final int BOLT_MAX = 40, BRANCH_MAX = 3, BRANCH_LEN = 12;
   private static final float[] BX = new float[BOLT_MAX], BY = new float[BOLT_MAX];
   private static final float[][] BRX = new float[BRANCH_MAX][BRANCH_LEN], BRY = new float[BRANCH_MAX][BRANCH_LEN];
   private static int boltLen, branches;
   private static float boltAge = 99.0F, nextBolt = 0.6F;

   private static void newBolt() {
      float px = 0.1F + RNG.nextFloat() * 0.8F, py = -0.02F;
      float drift = (RNG.nextFloat() - 0.5F) * 0.5F;
      float end = 0.6F + RNG.nextFloat() * 0.4F;
      boltLen = 0;
      while (boltLen < BOLT_MAX && py < end) {
         BX[boltLen] = px;
         BY[boltLen] = py;
         boltLen++;
         px += drift * 0.03F + (RNG.nextFloat() - 0.5F) * 0.06F;
         py += 0.02F + RNG.nextFloat() * 0.035F;
      }

      branches = boltLen > 8 ? 1 + RNG.nextInt(BRANCH_MAX) : 0;
      for (int b = 0; b < branches; b++) {
         int from = 2 + RNG.nextInt(Math.max(1, boltLen - 6));
         float bx = BX[from], by = BY[from], dir = RNG.nextBoolean() ? 1.0F : -1.0F;
         for (int k = 0; k < BRANCH_LEN; k++) {
            BRX[b][k] = bx;
            BRY[b][k] = by;
            bx += dir * (0.012F + RNG.nextFloat() * 0.03F);
            by += 0.012F + RNG.nextFloat() * 0.025F;
         }
      }
   }

   private static void segment(DrawContext c, float x1, float y1, float x2, float y2, int core, int mid, int halo) {
      float dx = x2 - x1, dy = y2 - y1;
      int steps = Math.max(1, (int)Math.max(Math.abs(dx), Math.abs(dy)));
      for (int s = 0; s <= steps; s++) {
         int px = Math.round(x1 + dx * s / steps), py = Math.round(y1 + dy * s / steps);
         c.fill(px - 5, py - 5, px + 6, py + 6, halo);
         c.fill(px - 2, py - 2, px + 3, py + 3, mid);
         c.fill(px - 1, py - 1, px + 1, py + 1, core);
      }
   }

   private static void lightning(DrawContext c, int x, int y, int w, int h, float dt, int a) {
      boltAge += dt;
      nextBolt -= dt;
      if (nextBolt <= 0.0F) {
         newBolt();
         boltAge = 0.0F;
         // 1.25 strikes per second on average.
         nextBolt = 0.65F + RNG.nextFloat() * 0.3F;
      }

      if (boltAge > 0.7F || boltLen < 2) return;
      // Strike, flicker, second strike, then fade.
      float f = boltAge < 0.07F ? 1.0F : boltAge < 0.13F ? 0.3F : boltAge < 0.2F ? 0.95F : Math.max(0.0F, 1.0F - (boltAge - 0.2F) / 0.5F);
      int core = argb((int)(a * f), 0xFFFFFF);
      int mid = argb((int)(a * 0.8F * f), 0xC8DCFF);
      int halo = argb((int)(a * 0.16F * f), 0x9CC0FF);
      for (int i = 1; i < boltLen; i++) segment(c, x + BX[i - 1] * w, y + BY[i - 1] * h, x + BX[i] * w, y + BY[i] * h, core, mid, halo);
      int bcore = argb((int)(a * 0.7F * f), 0xFFFFFF);
      for (int b = 0; b < branches; b++) {
         for (int k = 1; k < BRANCH_LEN; k++) segment(c, x + BRX[b][k - 1] * w, y + BRY[b][k - 1] * h, x + BRX[b][k] * w, y + BRY[b][k] * h, bcore, mid, halo);
      }
   }

   private static long lastBgNanos;

   /** Background pass (behind cards and text): Deep Mist and Lightning inside the GUI window. */
   static void renderBackground(DrawContext c, float open, int mouseX, int mouseY, int wx, int wy, int ww, int wh) {
      int env = VoidCyanClient.guiEnvironment;
      if (!GuiAtmosphere.available() || !VoidCyanClient.guiAtmosphereEnabled || (env != DEEP_MIST && env != LIGHTNING) || open <= 0.02F) return;
      long now = System.nanoTime();
      float dt = lastBgNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastBgNanos) / 1.0E9F);
      lastBgNanos = now;
      c.enableScissor(wx + 1, wy + 1, wx + ww - 1, wy + wh - 1);
      int a = (int)(open * 255) * VoidCyanClient.guiEnvOpacity / 100;
      if (env == DEEP_MIST) deepMist(c, wx, wy, ww, wh, dt, a, mouseX, mouseY);
      else lightning(c, wx, wy, ww, wh, dt, a);
      c.disableScissor();
   }

   // ---- deep mist: dark storm smoke drifting left inside the window, stirred by the cursor ----

   private static final int CLOUDS = 18;
   private static final float[] CX = new float[CLOUDS], CY = new float[CLOUDS], CSPEED = new float[CLOUDS], CSIZE = new float[CLOUDS];
   private static final float[] OX = new float[CLOUDS], OY = new float[CLOUDS], OVX = new float[CLOUDS], OVY = new float[CLOUDS];
   private static final int[] CVAR = new int[CLOUDS];
   private static final boolean[] CFLIP = new boolean[CLOUDS];
   private static final float[] CROT = new float[CLOUDS], CSPIN = new float[CLOUDS];
   private static final Integer[] ORDER = new Integer[CLOUDS];
   private static boolean mistReady;
   private static float mistTime;

   private static void newCloud(int i, boolean anywhere) {
      CX[i] = anywhere ? RNG.nextFloat() * 1.3F - 0.15F : 1.2F + RNG.nextFloat() * 0.3F;
      CY[i] = RNG.nextFloat() * 1.1F - 0.05F;
      // Size doubles as depth: bigger puffs are nearer, drift faster and are denser.
      CSIZE[i] = 200.0F + RNG.nextFloat() * 240.0F;
      CSPEED[i] = 0.008F + CSIZE[i] / 440.0F * 0.03F;
      CVAR[i] = RNG.nextInt(com.voidcyan.client.module.EnvTextures.SMOKE.length);
      CROT[i] = RNG.nextFloat() * 6.283F;
      CSPIN[i] = (RNG.nextFloat() - 0.5F) * 0.12F;
      CFLIP[i] = RNG.nextBoolean();
      OX[i] = OY[i] = OVX[i] = OVY[i] = 0.0F;
   }

   private static void deepMist(DrawContext c, int x, int y, int w, int h, float dt, int a, int mouseX, int mouseY) {
      com.voidcyan.client.module.EnvTextures.ensure();
      if (!mistReady) {
         for (int i = 0; i < CLOUDS; i++) {
            newCloud(i, true);
            ORDER[i] = i;
         }
         mistReady = true;
      }

      mistTime += dt;
      float scale = Math.max(0.45F, w / 900.0F);
      // Thin haze along the bottom so the clouds sit in some atmosphere.
      int band = h / 3;
      c.fillGradient(x, y + h - band, x + w, y + h, 0, argb(a * 55 / 255, 0x9AA2AE));
      GuiAtmosphere.mistBand(c, x, y + h - band, w, band, (int)(mistTime * 18), 0, 4, argb(a * 60 / 255, 0xB4BBC6));

      // Far (small) clouds first so near ones overlap them.
      java.util.Arrays.sort(ORDER, (p, q) -> Float.compare(CSIZE[p], CSIZE[q]));
      float k = (float)Math.exp(-3.2F * dt);
      Matrix3x2fStack m = c.getMatrices();
      for (int idx = 0; idx < CLOUDS; idx++) {
         int i = ORDER[idx];
         CX[i] -= CSPEED[i] * dt;
         float cw = CSIZE[i] * scale, ch = cw;
         CROT[i] += CSPIN[i] * dt;
         float cx = x + CX[i] * w + OX[i], cy = y + CY[i] * h + OY[i];
         if (cx < x - cw) {
            newCloud(i, false);
            continue;
         }

         // Cursor pushes the cloud away; a spring pulls it back onto its drift path.
         float dx = cx - mouseX, dy = cy - mouseY;
         float ex = dx / (cw * 0.42F), ey = dy / (ch * 0.42F);
         float d = (float)Math.sqrt(ex * ex + ey * ey);
         if (d < 1.0F && d > 0.001F) {
            float force = (1.0F - d) * 1300.0F;
            // Stirring also makes the smoke curl.
            CSPIN[i] += (dx * OVY[i] - dy * OVX[i] > 0 ? 1 : -1) * (1.0F - d) * 0.6F * dt;
            float len = (float)Math.sqrt(dx * dx + dy * dy) + 0.001F;
            OVX[i] += dx / len * force * dt;
            OVY[i] += dy / len * force * dt;
         }

         OVX[i] += -OX[i] * 4.5F * dt;
         OVY[i] += -OY[i] * 4.5F * dt;
         OVX[i] *= k;
         OVY[i] *= k;
         OX[i] += OVX[i] * dt;
         OY[i] += OVY[i] * dt;

         // Gentle bob, a little squash while being pushed, and lean in the direction it is shoved.
         float bob = (float)Math.sin(mistTime * 0.5F + i * 1.3F) * 2.0F * scale;
         float push = Math.min(1.0F, (float)Math.sqrt(OVX[i] * OVX[i] + OVY[i] * OVY[i]) / 400.0F);
         float depth = (CSIZE[i] - 200.0F) / 240.0F;
         CSPIN[i] *= (float)Math.exp(-0.4F * dt);
         int alpha = (int)(a * (0.72F + depth * 0.26F) * (1.0F - push * 0.15F));
         int tint = depth < 0.4F ? 0x9EA4AE : 0xC6CBD3;
         m.pushMatrix();
         m.translate(cx, cy + bob);
         m.rotate(CROT[i]);
         m.scale((CFLIP[i] ? -1.0F : 1.0F) * (1.0F + push * 0.08F), 1.0F - push * 0.06F);
         int iw = Math.round(cw), ih = Math.round(ch);
         c.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.module.EnvTextures.SMOKE[CVAR[i]], -iw / 2, -ih / 2, 0.0F, 0.0F, iw, ih, iw, ih, argb(alpha, tint));
         m.popMatrix();
      }
   }
}
