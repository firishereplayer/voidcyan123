package com.voidcyan.client.module;

import com.voidcyan.client.cosmetic.CosmeticTextures;
import net.minecraft.util.math.MathHelper;

/**
 * The newer kill effects' motion: where each skin cube of the victim goes and how it looks over time, and how the whole
 * body moves before it breaks up. Shared by the effect in the world (KillEffects) and the menu preview (KillFxPreview),
 * so both always match. Positions are in the victim's local frame: blocks, +X their left, Y up from their feet, +Z forward.
 */
public final class KillFxExtra {
   public static final int FIRST = 12;
   public static final int FIREWORK = 12, LIGHTNING = 13, MATRIX = 14, TORNADO = 15, MELT = 16, CONFETTI = 17, EXPLOSION = 18, GLITCH = 19, INFERNO = 20,
      BUBBLES = 21;
   static final String[] NAMES = {"Firework", "Lightning", "Matrix", "Tornado", "Lava Melt", "Confetti", "Explosion", "Glitch", "Inferno", "Bubbles"};
   static final float[] DURATION = {3.0F, 2.6F, 2.8F, 2.8F, 3.0F, 3.2F, 2.4F, 2.2F, 2.8F, 3.0F};
   private static final int[] CONFETTI_COLORS = {0xFF3A5A, 0xFFD23A, 0x3AD8FF, 0x7AFF5A, 0xC85AFF, 0xFF8A2A};
   /** How high the firework launches them before it bursts. */
   public static final float FIREWORK_LIFT = 3.0F;

   private KillFxExtra() {
   }

   /** A repeatable 0..1 random number for this cube (seed) and purpose (k). */
   static float rnd(float seed, float k) {
      float v = MathHelper.sin(seed * 127.1F + k * 311.7F) * 43758.547F;
      return v - (float)Math.floor(v);
   }

   private static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   /** How long the real-looking body stays before the cubes take over. */
   public static float bodyUntil(int kind) {
      return switch (kind) {
         case FIREWORK -> 0.75F;
         case LIGHTNING -> 0.45F;
         case MATRIX -> 0.3F;
         case TORNADO -> 0.35F;
         case MELT -> 0.2F;
         case CONFETTI -> 0.15F;
         case EXPLOSION -> 0.4F;
         case GLITCH -> 0.12F;
         case INFERNO -> 0.5F;
         default -> 0.25F;
      };
   }

   /** The whole body before it breaks up: {lift (blocks), spin (degrees), scale}. */
   public static float[] body(int kind, float t) {
      if (kind == FIREWORK) return new float[]{FIREWORK_LIFT * ease(t / 0.75F) * ease(t / 0.75F), t * 540.0F, 1.0F};
      // Swells and shivers like lit TNT
      if (kind == EXPLOSION) return new float[]{0.0F, 0.0F, 1.0F + 0.12F * MathHelper.clamp(t / 0.4F, 0.0F, 1.0F) + 0.03F * MathHelper.sin(t * 70.0F)};
      return new float[]{0.0F, 0.0F, 1.0F};
   }

   /** When a bubble pops (Bubbles), for this cube. */
   public static float popTime(float seed) {
      return bodyUntil(BUBBLES) + 0.5F + rnd(seed, 1) * 1.9F;
   }

   /**
    * One skin cube at time t, starting from (px, py, pz): {x, y, z, scale, alpha, spin, color (int bits), how much of that
    * color (0..1), full bright (0 or 1)}, or null when it isn't drawn.
    */
   public static float[] cube(int kind, float px, float py, float pz, float seed, float t) {
      float t0 = bodyUntil(kind);
      if (t < t0) return null;
      float d = t - t0;
      float lx = px, ly = py, lz = pz, scale = 1.0F, alpha = 1.0F, rot = 0.0F, mix = 0.0F, bright = 0.0F;
      int color = 0;
      switch (kind) {
         case FIREWORK -> {
            // Bursts from where the rocket took them: colored sparks flying out, slowing, falling, fading
            float dx = px + (rnd(seed, 3) - 0.5F) * 0.7F, dy = py - 1.0F + (rnd(seed, 4) - 0.5F) * 0.7F, dz = pz + (rnd(seed, 5) - 0.5F) * 0.7F;
            float len = Math.max(0.05F, (float)Math.sqrt(dx * dx + dy * dy + dz * dz));
            float sp = 3.5F + rnd(seed, 1) * 3.0F;
            float dist = sp * (1.0F - (float)Math.exp(-2.2F * d)) / 2.2F;
            lx = px + dx / len * dist;
            lz = pz + dz / len * dist;
            ly = py + FIREWORK_LIFT + dy / len * dist - 1.6F * d * d;
            color = java.awt.Color.HSBtoRGB((float)Math.floor(rnd(seed, 2) * 6.0F) / 6.0F, 0.7F, 1.0F) & 0xFFFFFF;
            mix = 0.9F;
            bright = 1.0F;
            alpha = MathHelper.clamp(1.0F - (d - 0.9F) / 0.9F, 0.0F, 1.0F);
            scale = 1.0F - Math.min(0.6F, d * 0.35F);
            rot = d * 6.0F;
         }
         case LIGHTNING -> {
            // Charred black (a few embers still glowing), then crumbling from the top down into ash
            float charred = MathHelper.clamp((t - 0.25F) / 0.4F, 0.0F, 1.0F);
            boolean ember = rnd(seed, 3) < 0.22F && t < 1.3F;
            color = ember ? 0xFF6A10 : 0x1A1612;
            mix = ember ? 0.85F : charred * 0.9F;
            bright = ember ? 1.0F : 0.0F;
            float release = 0.9F + (1.0F - py / 2.0F) * 0.5F + rnd(seed, 4) * 0.25F;
            float e = t - release;
            if (e > 0.0F) {
               ly = Math.max(0.03F, py - 4.5F * e * e);
               lx = px + (rnd(seed, 5) - 0.5F) * e * 0.8F;
               lz = pz + (rnd(seed, 6) - 0.5F) * e * 0.8F;
               scale = MathHelper.clamp(1.0F - e * 0.6F, 0.0F, 1.0F);
               alpha = MathHelper.clamp(1.0F - (e - 0.6F) / 0.6F, 0.0F, 1.0F);
               rot = e * 3.0F;
            }
         }
         case MATRIX -> {
            // Turns into glowing green code, then streams straight down into the ground
            color = 0x2AFF6A;
            mix = MathHelper.clamp(d / 0.35F, 0.0F, 1.0F) * 0.8F;
            bright = 1.0F;
            float e = t - (t0 + 0.2F + rnd(seed, 1) * 0.9F);
            alpha = MathHelper.sin(t * 40.0F + seed * 50.0F) > -0.6F ? 1.0F : 0.35F;
            if (e > 0.0F) {
               ly = py - e * 2.6F;
               if (ly < 0.0F) return null;
            }
         }
         case TORNADO -> {
            // Spun up into a widening vortex
            float e = Math.max(0.0F, d - rnd(seed, 1) * 0.35F);
            float r0 = (float)Math.sqrt(px * px + pz * pz), a0 = (float)Math.atan2(pz, px);
            float ang = a0 + e * (6.0F + rnd(seed, 2) * 4.0F) + e * e * 4.0F;
            float rad = r0 + e * 0.7F + (e > 0.0F ? 0.15F : 0.0F);
            lx = MathHelper.cos(ang) * rad;
            lz = MathHelper.sin(ang) * rad;
            ly = py + e * 0.9F + e * e * 1.4F;
            scale = MathHelper.clamp(1.0F - (e - 1.2F) / 0.9F, 0.0F, 1.0F);
            alpha = scale;
            rot = e * 7.0F;
            color = 0x8C8478;
            mix = Math.min(0.5F, e * 0.4F);
         }
         case MELT -> {
            // Slumps and spreads into a glowing lava puddle that cools into a dark crust
            float m = ease((d - rnd(seed, 1) * 0.25F) / 1.3F);
            ly = Math.max(0.02F, py * (1.0F - m));
            lx = px * (1.0F + m * 1.6F) + (rnd(seed, 2) - 0.5F) * m * 0.6F;
            lz = pz * (1.0F + m * 1.6F) + (rnd(seed, 3) - 0.5F) * m * 0.6F;
            scale = 1.0F - m * 0.35F;
            float crust = MathHelper.clamp((t - 2.0F) / 0.7F, 0.0F, 1.0F);
            color = CosmeticTextures.mixRgb(0xFF6A10, 0x3A1A10, crust);
            mix = Math.min(1.0F, m * 1.2F);
            bright = crust < 0.5F && m > 0.2F ? 1.0F : 0.0F;
            alpha = MathHelper.clamp(1.0F - (t - 2.5F) / 0.5F, 0.0F, 1.0F);
         }
         case CONFETTI -> {
            // Pops into bright confetti that flies up and flutters down
            float vy = 3.0F + rnd(seed, 1) * 2.5F, ang = rnd(seed, 2) * MathHelper.TAU, hs = 0.8F + rnd(seed, 3) * 1.4F;
            float d1 = (vy + 0.8F) / 5.0F;
            float y = d < d1 ? py + vy * d - 2.5F * d * d : py + vy * d1 - 2.5F * d1 * d1 - 0.8F * (d - d1);
            float out = Math.min(d, 1.2F);
            ly = Math.max(0.02F, y);
            lx = px + MathHelper.cos(ang) * hs * out + MathHelper.sin(d * 5.0F + seed * 20.0F) * 0.15F;
            lz = pz + MathHelper.sin(ang) * hs * out + MathHelper.cos(d * 5.0F + seed * 20.0F) * 0.15F;
            scale = 0.7F;
            color = CONFETTI_COLORS[(int)(rnd(seed, 4) * CONFETTI_COLORS.length) % CONFETTI_COLORS.length];
            mix = 1.0F;
            bright = 1.0F;
            alpha = MathHelper.clamp(1.0F - (t - 2.5F) / 0.7F, 0.0F, 1.0F);
            rot = d * (8.0F + rnd(seed, 5) * 8.0F);
         }
         case EXPLOSION -> {
            // Blown apart: scorched chunks thrown out hard, falling and skidding, a few still burning
            float dx = px + (rnd(seed, 3) - 0.5F) * 0.6F, dy = py - 1.0F + 0.4F + (rnd(seed, 4) - 0.5F) * 0.6F, dz = pz + (rnd(seed, 5) - 0.5F) * 0.6F;
            float len = Math.max(0.05F, (float)Math.sqrt(dx * dx + dy * dy + dz * dz));
            float sp = 7.0F + rnd(seed, 1) * 6.0F;
            float dist = sp * (1.0F - (float)Math.exp(-3.0F * d)) / 3.0F;
            lx = px + dx / len * dist;
            lz = pz + dz / len * dist;
            ly = Math.max(0.03F, py + dy / len * dist - 6.0F * d * d);
            boolean burning = rnd(seed, 2) < 0.2F && d < 0.6F;
            color = burning ? 0xFF8A20 : 0x2A2A2A;
            mix = burning ? 0.85F : 0.5F;
            bright = burning ? 1.0F : 0.0F;
            alpha = MathHelper.clamp(1.0F - (d - 0.9F) / 0.9F, 0.0F, 1.0F);
            rot = d * (6.0F + rnd(seed, 6) * 6.0F);
         }
         case GLITCH -> {
            // RGB-split jitter in bursts, flickering, then wiped away stripe by stripe
            float step = (float)Math.floor(t / 0.07F);
            boolean on = rnd(seed + step * 0.13F, 1) < 0.35F;
            if (on) lx = px + (rnd(seed + step, 2) - 0.5F) * 0.35F;
            color = rnd(seed, 3) < 0.5F ? 0xFF2A5A : 0x2AF4FF;
            mix = on ? 0.8F : 0.15F;
            bright = on ? 1.0F : 0.0F;
            if (rnd(seed + step, 4) < 0.12F) return null;
            float stripe = (float)Math.floor(py * 8.0F);
            float e = t - (0.9F + rnd(stripe * 1.7F, 5) * 0.9F);
            if (e > 0.0F) {
               lx += e * 3.0F * ((int)stripe % 2 == 0 ? 1.0F : -1.0F);
               scale = 1.0F - e * 4.0F;
               if (scale <= 0.0F) return null;
            }
         }
         case INFERNO -> {
            // Burns from the feet up: glowing orange, then ash, rising away as embers
            float release = t0 + (py / 2.0F) * 0.6F + rnd(seed, 1) * 0.3F;
            float e = t - release;
            float burn = MathHelper.clamp((t - 0.2F - (py / 2.0F) * 0.5F) / 0.6F, 0.0F, 1.0F);
            color = CosmeticTextures.mixRgb(0xFF7A1A, 0x2A2420, MathHelper.clamp(e / 0.8F, 0.0F, 1.0F));
            mix = burn;
            bright = e < 0.6F && burn > 0.3F ? 1.0F : 0.0F;
            if (e > 0.0F) {
               ly = py + e * 0.9F + e * e * 0.4F;
               lx = px + MathHelper.sin(e * 4.0F + seed * 20.0F) * 0.12F * e;
               scale = MathHelper.clamp(1.0F - e / 1.3F, 0.0F, 1.0F);
               alpha = scale;
               rot = e * 3.0F;
            }
         }
         case BUBBLES -> {
            // Each piece floats up wobbling in its own bubble until it pops
            if (t > popTime(seed)) return null;
            ly = py + d * (0.5F + rnd(seed, 2) * 0.5F) + MathHelper.sin(d * 3.0F + seed * 10.0F) * 0.05F;
            lx = px * (1.0F + d * 0.25F) + MathHelper.sin(d * 2.2F + seed * 30.0F) * 0.12F;
            lz = pz * (1.0F + d * 0.25F) + MathHelper.cos(d * 2.2F + seed * 30.0F) * 0.12F;
            color = 0xA8E8FF;
            mix = 0.3F;
            rot = MathHelper.sin(d * 2.0F + seed) * 0.6F;
         }
         default -> {
            return null;
         }
      }
      if (scale <= 0.02F || alpha <= 0.02F) return null;
      return new float[]{lx, ly, lz, scale, alpha, rot, Float.intBitsToFloat(color), mix, bright};
   }
}
