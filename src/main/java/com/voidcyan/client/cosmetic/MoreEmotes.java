package com.voidcyan.client.cosmetic;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * The emotes after the first ten (Aura Farming, Throne, Horse Dance, Low Cortisol, Fart, Twerk): their poses, props and sounds.
 * Emotes hands over to here for every emote its own switches don't cover. Same model space as Emotes: skin pixels,
 * y down with the ground at 24, facing -z, +x on your left.
 */
final class MoreEmotes {
   private MoreEmotes() {
   }

   /** Horse Dance: one beat, in seconds (an original 132 bpm groove). */
   private static final float BEAT = 60.0F / 132.0F;
   /** Low Cortisol: how far the lounger leans you back (radians), and the height of your hips on it. */
   private static final float RECLINE = -1.0F, HIP_Y = 18.0F;
   /** Where the mug stands on the side table (its rim), for the steam. */
   private static final float MUG_X = 11.0F, MUG_Z = -2.5F, MUG_TOP = 11.0F;
   /** Model pixels to blocks: the player model is drawn at 15/16 size. */
   private static final double PX = 0.9375 / 16.0;
   private static final int[] GROOVE = {0, 7, 12, 7, 3, 10, 15, 10, 5, 12, 17, 12, 7, 3, 2, 3};
   private static final int[] LULLABY = {0, 4, 7, 11, 12, 11, 7, 4, 5, 9, 12, 16, 14, 12, 9, 5};
   private static int lastHalf = -1;
   /** Fart: when it goes off (seconds in), and the whole emote's length (the menu preview loops it). */
   private static final float FART_AT = 1.6F, FART_LEN = 6.5F;
   /** The innocent whistle afterwards (semitones over the flute's low end; -1 = a rest). */
   private static final int[] WHISTLE = {12, 16, 19, -1, 16, 12, 14, -1, 11, 14, 12, -1, -1, -1, -1, -1};
   private static boolean blown;
   /** Twerk: one beat, in seconds (an original 128 bpm bounce), and its bass line (semitones; -1 = a rest). */
   private static final float TWERK_BEAT = 60.0F / 128.0F;
   private static final int[] BOUNCE_BASS = {0, -1, 0, 3, -1, 5, 3, -1, 0, -1, 0, 7, -1, 5, 3, 2};
   private static int lastTwerk = -1;

   private static final int GOLD = 0xFFE8B83A, GOLD_L = 0xFFF5D466, GOLD_D = 0xFFB8862A, WOOD = 0xFF3B2416, FRAME = 0xFFF2F0EA;

   private static List<float[]> flameTall, flameShort, auraRing, throne, scepter, lounger, shades, gas, stink;

   // =====================================================================================
   // Poses
   // =====================================================================================

   static void apply(int em, PlayerEntityModel m, float t, float k) {
      switch (em) {
         case Emotes.AURA -> {
            // Arms crossed, chin up, feet planted wide: just standing there while the aura builds, floating a little
            Emotes.arm(m.rightArm, -1.05F, -0.85F, 0.0F, k);
            Emotes.arm(m.leftArm, -0.9F, 0.85F, 0.0F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, -0.18F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, MathHelper.sin(t * 0.55F) * 0.3F);
            m.head.roll = MathHelper.lerp(k, m.head.roll, 0.0F);
            m.body.pitch += -0.04F * k;
            Emotes.arm(m.rightLeg, 0.0F, 0.0F, 0.12F, k);
            Emotes.arm(m.leftLeg, 0.0F, 0.0F, -0.12F, k);
            Emotes.lift(m, (1.5F + MathHelper.sin(t * 1.8F) * 0.8F) * k);
         }
         case Emotes.THRONE -> {
            // Sat back on the throne: knees apart, right forearm on the armrest, the scepter upright in the left hand
            Emotes.arm(m.rightLeg, -1.42F, 0.22F, 0.0F, k);
            Emotes.arm(m.leftLeg, -1.42F, -0.22F, 0.0F, k);
            Emotes.arm(m.rightArm, -0.6F, 0.0F, 0.38F, k);
            Emotes.arm(m.leftArm, -0.75F, 0.0F, 0.0F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, -0.1F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, MathHelper.sin(t * 0.45F) * 0.35F);
            m.head.roll += 0.05F * k;
            Emotes.lift(m, -3.0F * k);
         }
         case Emotes.HORSE -> {
            float beat = t / BEAT, half = t / (BEAT * 0.5F);
            int h = (int)half;
            float step = MathHelper.sin((half - h) * MathHelper.PI);
            // The gallop: left, left, right, right, a little hop on every half beat
            boolean leftUp = h / 2 % 2 == 0;
            Emotes.arm(m.rightLeg, leftUp ? 0.0F : -0.65F * step, 0.0F, 0.14F, k);
            Emotes.arm(m.leftLeg, leftUp ? -0.65F * step : 0.0F, 0.0F, -0.14F, k);
            Emotes.lift(m, step * 1.6F * k);
            m.body.pitch += 0.08F * k;
            m.head.pitch += (0.05F + step * 0.12F) * k;
            // Four beats holding the reins with the wrists crossed, then four swinging a lasso overhead (one turn a beat)
            float b = beat % 8.0F;
            float mix = Emotes.ease((b - 3.7F) / 0.3F) * Emotes.ease((8.0F - b) / 0.3F);
            float w = beat * MathHelper.PI * 2.0F, bob = step * 0.15F;
            Emotes.arm(m.rightArm, MathHelper.lerp(mix, -1.0F - bob, -2.75F + MathHelper.cos(w) * 0.25F), MathHelper.lerp(mix, -0.72F, 0.0F),
               MathHelper.lerp(mix, 0.0F, 0.25F + MathHelper.sin(w) * 0.25F), k);
            Emotes.arm(m.leftArm, -0.9F - bob, MathHelper.lerp(mix, 0.72F, 0.4F), 0.0F, k);
            m.body.yaw += MathHelper.sin(beat * MathHelper.PI) * 0.12F * mix * k;
         }
         case Emotes.CHILL -> {
            // Stretched out on the lounger: legs out and crossed at the ankles, hands behind the head, gazing up
            Emotes.arm(m.rightLeg, -1.72F, -0.3F, 0.0F, k);
            Emotes.arm(m.leftLeg, -1.58F, 0.3F, 0.0F, k);
            Emotes.arm(m.rightArm, -3.72F, 0.34F, 0.0F, k);
            Emotes.arm(m.leftArm, -3.72F, -0.34F, 0.0F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.15F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, MathHelper.sin(t * 0.4F) * 0.2F);
            m.head.roll = MathHelper.lerp(k, m.head.roll, 0.0F);
            Emotes.lift(m, -6.0F * k);
            recline(m, RECLINE * k);
         }
         case Emotes.TWERK -> {
            // Feet wide, sat low, leaning forward with hands on the knees; the hips pop on every half beat and sway on the beat.
            // After eight beats one hand goes up and waves while you glance back over your shoulder, then back to the knees.
            float beat = t / TWERK_BEAT, half = beat * 2.0F;
            float pop = Math.abs(MathHelper.sin(half * MathHelper.PI));
            float sway = MathHelper.sin(beat * MathHelper.PI);
            float wave = Emotes.ease((beat - 8.0F) / 0.6F) * Emotes.ease((14.0F - beat) / 0.6F);
            float lean = 0.6F + 0.17F * pop;
            Emotes.arm(m.rightLeg, -0.3F, 0.12F, 0.44F + sway * 0.06F, k);
            Emotes.arm(m.leftLeg, -0.3F, -0.12F, -0.44F + sway * 0.06F, k);
            // Hands down on the knees (pitched against the lean, which recline adds back on)
            Emotes.arm(m.leftArm, -0.3F - lean * 0.5F, 0.1F, -0.06F, k);
            Emotes.arm(m.rightArm, MathHelper.lerp(wave, -0.3F - lean * 0.5F, -2.7F - lean + MathHelper.sin(t * 9.0F) * 0.15F), -0.1F,
               MathHelper.lerp(wave, 0.06F, 0.35F + MathHelper.sin(t * 9.0F) * 0.3F), k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, -lean * 0.8F + pop * 0.08F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, wave * 0.9F + MathHelper.sin(beat * MathHelper.PI * 0.5F) * 0.15F);
            m.head.roll = MathHelper.lerp(k, m.head.roll, sway * 0.08F);
            m.body.roll += sway * 0.09F * k;
            m.body.yaw += sway * 0.07F * k;
            Emotes.lift(m, (-1.6F + pop * 0.55F) * k);
            recline(m, lean * k);
         }
         case Emotes.FART -> {
            // Glance right and left to check nobody's near, lean over with a leg up, let it go (a shudder, then relief),
            // fan it away holding your nose, then hands behind your back, whistling, like it wasn't you
            float u = t % FART_LEN;
            float s1 = Emotes.ease((u - 0.95F) / 0.35F), s2 = Emotes.ease((u - FART_AT - 0.6F) / 0.4F), s3 = Emotes.ease((u - 4.2F) / 0.4F);
            float back = Emotes.ease((u - FART_LEN + 0.35F) / 0.35F);
            float relief = Emotes.ease((u - FART_AT) / 0.12F);
            float d = u - FART_AT, shake = d > 0.0F && d < 0.5F ? 1.0F - d / 0.5F : 0.0F;
            float fan = MathHelper.sin(u * 16.0F);
            Emotes.arm(m.rightArm, stage(s1, s2, s3, back, 0.1F, -0.55F, 0.75F + fan * 0.35F, 0.3F), stage(s1, s2, s3, back, 0.0F, 0.25F, 0.0F, 0.0F),
               stage(s1, s2, s3, back, 0.1F, 0.0F, 0.3F, -0.2F), k);
            Emotes.arm(m.leftArm, stage(s1, s2, s3, back, 0.1F, -0.55F, -2.25F, 0.3F), stage(s1, s2, s3, back, 0.0F, -0.25F, 0.6F, 0.0F),
               stage(s1, s2, s3, back, -0.1F, 0.0F, 0.0F, 0.2F), k);
            // The right leg lifted out to the side for it
            float leg = s1 * (1.0F - s2) * (1.0F - back);
            Emotes.arm(m.rightLeg, -0.15F * leg, 0.0F, 0.08F + 0.5F * leg, k);
            Emotes.arm(m.leftLeg, 0.0F, 0.0F, -0.08F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, stage(s1, s2, s3, back, 0.05F, MathHelper.lerp(relief, 0.3F, -0.3F), 0.05F, -0.28F));
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, stage(s1, s2, s3, back, MathHelper.sin(u * 5.0F) * 0.75F, 0.0F, -0.3F, MathHelper.sin(u * 1.3F) * 0.4F));
            m.head.roll = MathHelper.lerp(k, m.head.roll, 0.0F);
            m.body.yaw += -0.2F * s2 * (1.0F - s3) * k;
            m.body.roll += MathHelper.sin(u * 70.0F) * 0.05F * shake * k;
            // A shudder as it goes, then rocking on your heels while you whistle
            Emotes.lift(m, (Math.abs(MathHelper.sin(u * 35.0F)) * 0.8F * shake + Math.max(0.0F, MathHelper.sin(u * 4.5F)) * 0.5F * s3 * (1.0F - back)) * k);
            recline(m, 0.38F * leg * k);
         }
         default -> {
         }
      }
   }

   /** Fart: a value through its four stages (look round, lean over, fan, whistle), back to the first as a menu loop ends. */
   private static float stage(float s1, float s2, float s3, float back, float a, float b, float c, float d) {
      float v = MathHelper.lerp(s3, MathHelper.lerp(s2, MathHelper.lerp(s1, a, b), c), d);
      return MathHelper.lerp(back, v, a);
   }

   /** Leans everything above the hips back by a (radians; negative leans back), turning it round the hip joint. */
   private static void recline(PlayerEntityModel m, float a) {
      float hy = m.rightLeg.originY, hz = m.rightLeg.originZ;
      float cos = MathHelper.cos(a), sin = MathHelper.sin(a);
      for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm}) {
         float dy = p.originY - hy, dz = p.originZ - hz;
         p.originY = hy + dy * cos - dz * sin;
         p.originZ = hz + dy * sin + dz * cos;
         p.pitch += a;
      }
   }

   // =====================================================================================
   // Props
   // =====================================================================================

   static void render(int em, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityModel model, float t, float k, RenderLayer solid) {
      build();
      switch (em) {
         case Emotes.AURA -> {
            // A ring of flame tongues round you, slowly turning, each flickering on its own; cyan shading into violet
            int n = 14;
            for (int i = 0; i < n; i++) {
               float a = i * MathHelper.PI * 2.0F / n + t * 0.7F;
               float flicker = 0.55F + 0.45F * (0.5F + 0.5F * MathHelper.sin(t * 7.0F + i * 2.3F));
               int tint = java.awt.Color.HSBtoRGB(0.5F + 0.13F * (1.0F + MathHelper.sin(t * 0.9F + i * 0.45F)), 0.65F, 1.0F) & 0xFFFFFF;
               List<float[]> tongue = i % 2 == 0 ? flameTall : flameShort;
               matrices.push();
               matrices.translate(MathHelper.cos(a) * 10.0F / 16.0F, 24.0F / 16.0F, MathHelper.sin(a) * 10.0F / 16.0F);
               matrices.multiply(new Quaternionf().rotationXYZ(MathHelper.sin(t * 4.0F + i) * 0.12F, 0.0F, MathHelper.cos(t * 3.3F + i * 1.7F) * 0.12F));
               matrices.scale(k, k * flicker, k);
               queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(tongue, vc, e, light, tint, true));
               matrices.pop();
            }
            float pulse = k * (1.0F + MathHelper.sin(t * 3.0F) * 0.06F);
            int ringTint = java.awt.Color.HSBtoRGB(0.5F + 0.13F * (1.0F + MathHelper.sin(t * 0.9F)), 0.55F, 1.0F) & 0xFFFFFF;
            matrices.push();
            matrices.translate(0.0F, 23.9F / 16.0F, 0.0F);
            matrices.multiply(new Quaternionf().rotationY(-t * 0.35F));
            matrices.scale(pulse, 1.0F, pulse);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(auraRing, vc, e, light, ringTint, true));
            matrices.pop();
         }
         case Emotes.THRONE -> {
            // Grows in round you from the ground, like the Maybach
            matrices.push();
            matrices.translate(0.0F, 1.5F, 0.0F);
            matrices.scale(k, k, k);
            matrices.translate(0.0F, -1.5F, 0.0F);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(throne, vc, e, light, false));
            matrices.pop();
            // The scepter in the left fist, kept upright whatever the arm does
            matrices.push();
            model.leftArm.applyTransform(matrices);
            matrices.translate(1.0F / 16.0F, 9.0F / 16.0F, 0.0F);
            matrices.multiply(new Quaternionf().rotationX(-model.leftArm.pitch));
            matrices.scale(k, k, k);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(scepter, vc, e, light, false));
            matrices.pop();
         }
         case Emotes.CHILL -> {
            matrices.push();
            matrices.translate(0.0F, 1.5F, 0.0F);
            matrices.scale(k, k, k);
            matrices.translate(0.0F, -1.5F, 0.0F);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(lounger, vc, e, light, false));
            matrices.pop();
            if (k > 0.6F) {
               // Shades on, a touch bigger than the head so they sit over the skin's outer layer
               matrices.push();
               model.head.applyTransform(matrices);
               matrices.translate(0.0F, -4.0F / 16.0F, 0.0F);
               matrices.scale(1.13F, 1.13F, 1.13F);
               matrices.translate(0.0F, 4.0F / 16.0F, 0.0F);
               queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(shades, vc, e, light, false));
               matrices.pop();
            }
         }
         case Emotes.FART -> {
            float u = t % FART_LEN, d = u - FART_AT;
            float fade = k * Emotes.ease((FART_LEN - 0.1F - u) / 0.6F);
            if (d > 0.0F && fade > 0.01F) {
               // The cloud: puffs blown out behind you, swelling as they drift up and back, then hanging there
               for (int i = 0; i < 11; i++) {
                  float a = d - i * 0.04F;
                  if (a <= 0.0F) continue;
                  float rx = Voxels.hash(i, 3, 11) - 0.5F, ry = Voxels.hash(i, 5, 13), rz = Voxels.hash(i, 7, 17);
                  float go = 1.0F - (float)Math.exp(-a * 3.5F);
                  float x = rx * 17.0F * go + MathHelper.sin(u * 0.9F + i) * 0.8F;
                  float y = 12.5F - (2.0F + ry * 7.0F) * go - a * 0.6F;
                  float z = 4.0F + (5.0F + rz * 9.0F) * go + a * 0.4F;
                  float sc = (0.3F + 1.05F * (1.0F - (float)Math.exp(-a * 5.0F)) + a * 0.05F) * (0.7F + ry * 0.5F) * fade;
                  matrices.push();
                  matrices.translate(x / 16.0F, y / 16.0F, z / 16.0F);
                  matrices.multiply(new Quaternionf().rotationY(i * 1.3F + a * 0.4F));
                  matrices.scale(sc, sc, sc);
                  queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(gas, vc, e, light, false));
                  matrices.pop();
               }
               // Wavy stink lines rising off it, each fading out at the top and starting again
               float on = Emotes.ease((d - 0.35F) / 0.3F) * fade;
               for (int i = 0; on > 0.01F && i < 3; i++) {
                  float rise = (u * 0.8F + i * 0.37F) % 1.0F;
                  float sl = on * MathHelper.sin(rise * MathHelper.PI);
                  matrices.push();
                  matrices.translate((i - 1) * 5.0F / 16.0F, (6.0F - rise * 8.0F) / 16.0F, (11.0F + (i % 2) * 2.0F) / 16.0F);
                  matrices.multiply(new Quaternionf().rotationXYZ(0.0F, -0.3F + i * 0.3F, MathHelper.sin(u * 3.0F + i) * 0.2F));
                  matrices.scale(sl, sl, sl);
                  queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(stink, vc, e, light, false));
                  matrices.pop();
               }
            }
         }
         default -> {
         }
      }
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int grey(int g) {
      g = MathHelper.clamp(g, 0, 255);
      return 0xFF000000 | g << 16 | g << 8 | g;
   }

   private static int gold(int x, int y, int z) {
      float h = Voxels.hash(x, y, z);
      return h < 0.2F ? GOLD_L : h > 0.85F ? GOLD_D : GOLD;
   }

   /** Deep red velvet, quilted in diamonds with a gold stud at every crossing. */
   private static int velvet(int u, int v) {
      int a = Math.floorMod(u + v, 4), b = Math.floorMod(u - v, 4);
      if (a == 0 && b == 0) return 0xFFF0C850;
      if (a == 0 || b == 0) return 0xFF7A0C1E;
      return 0xFFA81830;
   }

   private static int marble(int x, int y, int z, boolean trim) {
      if (trim) return gold(x, y, z);
      float h = Voxels.hash(x * 3, y, z * 5);
      return h < 0.12F ? 0xFFC8C4BC : h < 0.5F ? 0xFFEAE6DE : 0xFFF4F1EA;
   }

   /** The throne back: 20 wide, straight up to y -6, then an arched top reaching y -15. */
   private static boolean inBack(int x, int y) {
      float cx = x + 0.5F, cy = y + 0.5F;
      if (Math.abs(cx) > 10.0F || cy > 19.0F) return false;
      if (cy >= -6.0F) return true;
      float ex = cx / 10.0F, ey = (cy + 6.0F) / 9.0F;
      return ex * ex + ey * ey <= 1.0F;
   }

   /** Teal and white stripes across the lounger's cushion. */
   private static int stripe(int u) {
      return Math.floorMod(u, 4) < 2 ? 0xFF2BB5B0 : 0xFFF4F4EC;
   }

   /** A point in your leaned-back frame on the lounger (ly up your back, lz behind it) in model space: {y, z}. */
   private static float[] leaned(float ly, float lz) {
      float ca = MathHelper.cos(RECLINE), sa = MathHelper.sin(RECLINE);
      return new float[]{HIP_Y + ly * ca - lz * sa, ly * sa + lz * ca};
   }

   private static void build() {
      if (flameTall != null) return;
      // ---- Aura: two flame tongues (white to grey, tinted when drawn) and the rune ring on the ground ----
      Voxels v = new Voxels();
      v.frustum(0.0F, 0.0F, 0.0F, -21.0F, 2.8F, 0.45F, (x, y, z, tt) -> grey(255 - (int)(tt * 90.0F)));
      flameTall = Emotes.mesh(v);
      v = new Voxels();
      v.frustum(0.0F, 0.0F, 0.0F, -13.0F, 2.2F, 0.4F, (x, y, z, tt) -> grey(250 - (int)(tt * 80.0F)));
      flameShort = Emotes.mesh(v);
      v = new Voxels();
      v.ring(0.0F, 0.0F, -1.0F, 0.0F, 10.0F, 11.2F, c(0xFFFFFFFF));
      v.ring(0.0F, 0.0F, -1.0F, 0.0F, 6.5F, 7.4F, c(0xFFC8C8C8));
      for (int i = 0; i < 12; i++) {
         float a = i * MathHelper.PI / 6.0F, rx = MathHelper.cos(a) * 8.7F, rz = MathHelper.sin(a) * 8.7F;
         v.box(rx - 0.7F, -1.0F, rz - 0.7F, rx + 0.7F, 0.0F, rz + 0.7F, c(0xFFE0E0E0));
      }
      auraRing = Emotes.mesh(v);

      // ---- Throne: marble steps, a red runner, a velvet seat, gold-capped armrests and a tall arched back with a crown ----
      v = new Voxels();
      v.box(-16.0F, 23.0F, -17.0F, 16.0F, 24.0F, 12.0F, (x, y, z, tt) -> marble(x, y, z, x == -16 || x == 15 || z == -17 || z == 11));
      v.box(-13.0F, 22.0F, -12.0F, 13.0F, 23.0F, 10.0F, (x, y, z, tt) -> marble(x, y, z, x == -13 || x == 12 || z == -12 || z == 9));
      v.box(-5.0F, 22.0F, -17.0F, 5.0F, 23.0F, -12.0F, (x, y, z, tt) -> x == -5 || x == 4 ? GOLD : 0xFFA81830);
      v.box(-5.0F, 21.0F, -12.0F, 5.0F, 22.0F, -8.0F, (x, y, z, tt) -> x == -5 || x == 4 ? GOLD : 0xFFA81830);
      // Seat: a dark base with gold bands, the velvet cushion on top
      v.box(-9.0F, 19.0F, -8.0F, 9.0F, 22.0F, 6.0F, (x, y, z, tt) -> {
         if (y == 19 || y == 21) return gold(x, y, z);
         return z == -8 && Math.floorMod(x, 3) == 0 ? GOLD : WOOD;
      });
      v.box(-8.0F, 17.0F, -8.0F, 8.0F, 19.0F, 5.0F, (x, y, z, tt) -> z == -8 && y == 17 ? GOLD : velvet(x, z));
      // A velvet pad behind your back, between you and the throne back
      v.box(-6.0F, 4.0F, 2.0F, 6.0F, 17.0F, 5.0F, (x, y, z, tt) -> velvet(x, y));
      // Armrests: a velvet-topped plank on a dark side panel, a gold ball on the front end
      for (int s : new int[]{-1, 1}) {
         float x0 = s < 0 ? -13.0F : 8.0F, x1 = x0 + 5.0F;
         v.box(x0, 14.0F, -10.0F, x1, 16.0F, 5.0F, (x, y, z, tt) -> y == 14 && x > x0 + 0.5F && x < x1 - 1.5F ? velvet(x, z) : gold(x, y, z));
         v.box(x0 + 1.0F, 16.0F, -9.0F, x1 - 1.0F, 22.0F, 5.0F, (x, y, z, tt) -> z == -9 && (y == 16 || y == 21) ? GOLD : WOOD);
         v.ellipsoid(x0 + 2.5F, 14.5F, -10.5F, 2.0F, 2.0F, 2.0F, (x, y, z, tt) -> gold(x, y, z));
      }
      // The back: a gold frame round quilted velvet in front, dark wood behind
      for (int x = -10; x < 10; x++) {
         for (int y = -15; y < 19; y++) {
            if (!inBack(x, y)) continue;
            boolean edge = !inBack(x - 2, y) || !inBack(x + 2, y) || !inBack(x, y - 2);
            for (int z = 5; z < 8; z++) v.set(x, y, z, edge ? gold(x, y, z) : z == 5 ? velvet(x, y) : WOOD);
         }
      }
      // A crown on top: a band with three points and a ruby
      v.box(-3.0F, -17.0F, 5.0F, 3.0F, -15.0F, 8.0F, (x, y, z, tt) -> gold(x, y, z));
      for (int[] p : new int[][]{{-3, -18}, {2, -18}, {-1, -18}, {0, -18}, {-1, -19}, {0, -19}}) v.set(p[0], p[1], 6, gold(p[0], p[1], 6));
      v.set(-1, -16, 4, 0xFEC0102A);
      v.set(0, -16, 4, 0xFEC0102A);
      v.set(-1, -20, 6, 0xFEE02040);
      v.set(0, -20, 6, 0xFEE02040);
      throne = Emotes.mesh(v);

      // ---- Scepter: a banded gold rod, a collar and a glowing ruby orb (held round the middle; up is -y) ----
      v = new Voxels();
      v.box(-1.0F, -12.0F, -1.0F, 1.0F, 4.0F, 1.0F, (x, y, z, tt) -> y == -6 || y == 0 || y == 3 ? GOLD_D : GOLD);
      v.box(-2.0F, -13.0F, -2.0F, 2.0F, -12.0F, 2.0F, c(GOLD_L));
      v.ellipsoid(0.0F, -15.5F, 0.0F, 2.4F, 2.4F, 2.4F, (x, y, z, tt) -> y <= -17 && x < 0 && z < 0 ? 0xFEFF7080 : 0xFEC0102A);
      v.set(-1, -18, -1, GOLD_L);
      v.set(0, -18, 0, GOLD_L);
      v.box(-1.0F, -20.0F, -1.0F, 1.0F, -18.0F, 1.0F, c(GOLD));
      scepter = Emotes.mesh(v);

      // ---- Lounger: a striped seat and leg rest, a back leaning at your angle, a neck roll, and a side table with a mug ----
      v = new Voxels();
      v.box(-6.0F, 20.0F, -14.0F, 6.0F, 22.0F, 2.0F, (x, y, z, tt) -> y == 21 || x == -6 || x == 5 ? FRAME : stripe(z));
      float ca = MathHelper.cos(RECLINE), sa = MathHelper.sin(RECLINE);
      for (int x = -6; x < 6; x++) {
         for (int y = 4; y < 23; y++) {
            for (int z = -3; z < 16; z++) {
               float dy = y + 0.5F - HIP_Y, dz = z + 0.5F;
               float ly = dy * ca + dz * sa, lz = -dy * sa + dz * ca;
               if (ly < -12.0F || ly > 2.5F || lz < 2.0F || lz > 4.2F) continue;
               v.set(x, y, z, x == -6 || x == 5 || lz > 3.4F ? FRAME : stripe((int)Math.floor(ly)));
            }
         }
      }
      float[] roll = leaned(-13.2F, 5.0F);
      v.tube(new float[][]{{-5.0F, roll[0], roll[1], 1.8F}, {5.0F, roll[0], roll[1], 1.8F}}, (x, y, z, tt) -> Math.floorMod(x, 3) == 0 ? 0xFF2BB5B0 : 0xFFF4F4EC);
      // Legs: four short ones under the seat, two struts holding up the back
      for (int x : new int[]{-6, 4}) {
         for (int z : new int[]{-14, 0}) v.box(x, 22.0F, z, x + 2.0F, 24.0F, z + 2.0F, c(FRAME));
      }
      float[] strut = leaned(-9.0F, 4.2F);
      for (float x : new float[]{-5.0F, 4.0F}) {
         v.tube(new float[][]{{x, strut[0], strut[1], 0.8F}, {x, 23.5F, strut[1] + 1.5F, 0.8F}}, c(FRAME));
      }
      // Side table on your left, a mug of something warm on it
      v.box(9.0F, 15.0F, -5.0F, 14.0F, 16.0F, 0.0F, c(0xFFB08A5A));
      v.box(11.0F, 16.0F, -3.0F, 12.0F, 23.0F, -2.0F, c(0xFF8A6A42));
      v.box(9.0F, 23.0F, -4.5F, 14.0F, 24.0F, -0.5F, c(0xFF8A6A42));
      v.frustum(MUG_X, MUG_Z, 15.0F, MUG_TOP, 1.6F, 1.6F, (x, y, z, tt) -> {
         float dx = x + 0.5F - MUG_X, dz = z + 0.5F - MUG_Z;
         if (y == (int)MUG_TOP && dx * dx + dz * dz < 1.0F) return 0xFF4A2A14;
         return y == 13 ? 0xFF2BB5B0 : 0xFFE8E4DC;
      });
      for (int[] p : new int[][]{{13, 12}, {14, 12}, {14, 13}, {14, 14}, {13, 14}}) v.set(p[0], p[1], -3, 0xFFE8E4DC);
      lounger = Emotes.mesh(v);

      // ---- Shades, in head space: the face is at z -4, the eyes at y -4 ----
      v = new Voxels();
      int frame = 0xFF18181C, lens = 0xFF0C0C10, shine = 0xFF6A7A90;
      v.box(-4.0F, -5.0F, -5.0F, -1.0F, -2.0F, -4.0F, (x, y, z, tt) -> x == -4 && y == -5 ? shine : lens);
      v.box(1.0F, -5.0F, -5.0F, 4.0F, -2.0F, -4.0F, (x, y, z, tt) -> x == 1 && y == -5 ? shine : lens);
      v.box(-5.0F, -6.0F, -5.0F, 5.0F, -5.0F, -4.0F, c(frame));
      v.set(-1, -5, -5, frame);
      v.set(0, -5, -5, frame);
      v.set(-5, -5, -5, frame);
      v.set(4, -5, -5, frame);
      v.box(-5.0F, -6.0F, -4.0F, -4.0F, -5.0F, 3.0F, c(frame));
      v.box(4.0F, -6.0F, -4.0F, 5.0F, -5.0F, 3.0F, c(frame));
      shades = Emotes.mesh(v);

      // ---- Fart: one lumpy green puff (drawn several times over) and a wavy stink line ----
      v = new Voxels();
      Voxels.Color gasCol = (x, y, z, tt) -> {
         float h = Voxels.hash(x, y, z);
         if (y <= -2) return h < 0.5F ? 0xFFC6E28E : 0xFFB2D67C;
         return h < 0.3F ? 0xFF7FA648 : h < 0.75F ? 0xFF93BC58 : 0xFFA4C866;
      };
      v.ellipsoid(0.0F, 0.0F, 0.0F, 3.2F, 2.7F, 3.2F, gasCol);
      v.ellipsoid(2.2F, -1.4F, 0.6F, 2.2F, 2.0F, 2.2F, gasCol);
      v.ellipsoid(-2.0F, -0.9F, -0.8F, 2.4F, 2.1F, 2.3F, gasCol);
      v.ellipsoid(0.4F, 1.2F, -1.8F, 2.0F, 1.6F, 2.0F, gasCol);
      gas = Emotes.mesh(v);
      v = new Voxels();
      for (int y = 0; y > -9; y--) v.set(Math.round(MathHelper.sin(y * 0.9F) * 1.3F), y, 0, 0xFF6E9A3C);
      stink = Emotes.mesh(v);
   }

   // =====================================================================================
   // Sounds and particles (every client tick while one of these plays)
   // =====================================================================================

   static void tick(int em, MinecraftClient mc, Vec3d p, Vec3d fwd, int ticks, float t) {
      Vec3d left = new Vec3d(fwd.z, 0.0, -fwd.x);
      switch (em) {
         case Emotes.AURA -> {
            if (ticks == 1) mc.player.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.5F, 1.4F);
            if (ticks % 2 == 0) {
               double a = Math.random() * Math.PI * 2.0, r = 0.45 + Math.random() * 0.25;
               mc.world.addParticleClient(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(a) * r, p.y + 0.1 + Math.random() * 0.4, p.z + Math.sin(a) * r, 0.0,
                  0.05 + Math.random() * 0.04, 0.0);
            }
            if (ticks % 5 == 0) {
               mc.world.addParticleClient(ParticleTypes.END_ROD, p.x + (Math.random() - 0.5) * 1.2, p.y + Math.random() * 1.8, p.z + (Math.random() - 0.5) * 1.2, 0.0,
                  0.03, 0.0);
            }
            if (ticks % 30 == 15) mc.player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.6F, 0.8F + (float)Math.random() * 0.5F);
         }
         case Emotes.THRONE -> {
            if (ticks == 1) mc.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.35F, 1.0F);
            if (ticks % 6 == 0) {
               Vec3d s = p.add(left.multiply((Math.random() - 0.5) * 1.6)).add(fwd.multiply(-0.3 + (Math.random() - 0.5) * 0.4));
               mc.world.addParticleClient(ParticleTypes.WAX_ON, s.x, p.y + 0.5 + Math.random() * 1.8, s.z, 0.0, 0.0, 0.0);
            }
         }
         case Emotes.HORSE -> {
            // An original groove: kick on the beat, snare on two and four, hats in between, a chip arpeggio over the top
            if (ticks == 1) lastHalf = -1;
            int h = (int)(t / (BEAT * 0.5F));
            if (h != lastHalf) {
               lastHalf = h;
               if (h % 4 == 0) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.55F, 0.6F);
               else if (h % 4 == 2) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value(), 0.4F, 1.0F);
               else mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 0.3F, 1.3F);
               mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 0.18F, (float)Math.pow(2.0, (GROOVE[h % GROOVE.length] - 7) / 12.0));
               if (h % 2 == 0) mc.world.addParticleClient(ParticleTypes.POOF, p.x, p.y + 0.05, p.z, 0.0, 0.01, 0.0);
            }
         }
         case Emotes.CHILL -> {
            // A slow, soft arpeggio, and steam curling off the mug
            if (ticks % 10 == 0) {
               mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), 0.16F, (float)Math.pow(2.0, (LULLABY[ticks / 10 % LULLABY.length] - 12) / 12.0));
            }
            if (ticks % 7 == 0) {
               Vec3d mug = p.add(left.multiply(MUG_X * PX)).add(fwd.multiply(-MUG_Z * PX)).add(0.0, (24.0 - MUG_TOP) * PX, 0.0);
               mc.world.addParticleClient(ParticleTypes.WHITE_SMOKE, mug.x, mug.y, mug.z, 0.0, 0.015, 0.0);
            }
            if (ticks % 40 == 20) mc.world.addParticleClient(ParticleTypes.NOTE, p.x - fwd.x * 0.6, p.y + 1.3, p.z - fwd.z * 0.6, (ticks % 24) / 24.0, 0.0, 0.0);
         }
         case Emotes.TWERK -> {
            // An original bounce beat: kick on every beat, a snare on two and four, hats on the offbeats, a bass line under it
            if (ticks == 1) lastTwerk = -1;
            int h = (int)(t / (TWERK_BEAT * 0.5F));
            if (h != lastTwerk) {
               lastTwerk = h;
               if (h % 2 == 0) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.6F, 0.55F);
               if (h % 4 == 2) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value(), 0.4F, 1.1F);
               if (h % 2 == 1) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 0.25F, 1.5F);
               int n = BOUNCE_BASS[h % BOUNCE_BASS.length];
               if (n >= 0) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.5F, (float)Math.pow(2.0, (n - 6) / 12.0));
               if (h % 4 == 0) mc.world.addParticleClient(ParticleTypes.NOTE, p.x, p.y + 2.0, p.z, (h % 24) / 24.0, 0.0, 0.0);
               if (h % 2 == 0) {
                  Vec3d hips = p.add(fwd.multiply(-5.0 * PX)).add(0.0, 10.0 * PX, 0.0);
                  mc.world.addParticleClient(ParticleTypes.POOF, hips.x, p.y + 0.05, hips.z, 0.0, 0.01, 0.0);
               }
            }
         }
         case Emotes.FART -> {
            if (ticks == 1) blown = false;
            float d = t - FART_AT;
            Vec3d butt = p.add(fwd.multiply(-4.0 * PX)).add(0.0, 11.0 * PX, 0.0);
            if (d >= 0.0F && !blown) {
               blown = true;
               mc.player.playSound(SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, 0.7F, 0.55F);
               if (mc.inGameHud != null) mc.inGameHud.setOverlayMessage(Text.literal("*PFFFRRT*").formatted(Formatting.GREEN, Formatting.BOLD), false);
               for (int i = 0; i < 10; i++) {
                  mc.world.addParticleClient(ParticleTypes.SNEEZE, butt.x, butt.y, butt.z, -fwd.x * 0.12 + (Math.random() - 0.5) * 0.08, 0.02 + Math.random() * 0.03,
                     -fwd.z * 0.12 + (Math.random() - 0.5) * 0.08);
               }
            }
            // The sputter: a low raspberry, dropping in pitch as it runs out
            if (d >= 0.0F && d < 0.6F && ticks % 2 == 0) {
               mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(), 0.55F * (1.0F - d), 0.62F - d * 0.2F + (float)Math.random() * 0.05F);
            }
            if (d > 0.2F && d < 4.0F && ticks % 4 == 0) {
               Vec3d g = butt.add(fwd.multiply(-0.45)).add((Math.random() - 0.5) * 0.6, 0.1 + Math.random() * 0.4, (Math.random() - 0.5) * 0.6);
               mc.world.addParticleClient(ParticleTypes.SNEEZE, g.x, g.y, g.z, 0.0, 0.01, 0.0);
            }
            // Whistling like it wasn't you
            if (t > 4.4F) {
               if (t - 0.05F <= 4.4F && mc.inGameHud != null) mc.inGameHud.setOverlayMessage(Text.literal("Excuse me.").formatted(Formatting.GRAY, Formatting.ITALIC), false);
               if (ticks % 4 == 0) {
                  int n = WHISTLE[ticks / 4 % WHISTLE.length];
                  if (n >= 0) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(), 0.22F, (float)Math.pow(2.0, (n - 12) / 12.0));
               }
               if (ticks % 10 == 0) mc.world.addParticleClient(ParticleTypes.NOTE, p.x + fwd.x * 0.3, p.y + 2.1, p.z + fwd.z * 0.3, (ticks % 24) / 24.0, 0.0, 0.0);
            }
         }
         default -> {
         }
      }
   }
}
