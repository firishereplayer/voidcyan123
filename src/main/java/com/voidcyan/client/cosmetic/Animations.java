package com.voidcyan.client.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * Animation packs: your own idle, walk, run and swim moves, posed on top of the vanilla model each frame (see
 * PlayerAnimMixin). Attacking, using items, riding, gliding, sleeping and sneaking keep the vanilla poses.
 */
public final class Animations {
   public static final String[] PACKS = {"Ninja", "Zombie", "Robot", "Swagger", "Hero", "Bouncy", "Elegant", "Old Timer", "Fly"};
   public static final String[] SUBS = {"Low stance, arms-back run", "Arms out, shambling", "Stiff steps, beeping", "Cool bounce, wide swing",
      "Hands on hips, flying run", "Hops everywhere", "Catwalk, graceful arms", "Hunched shuffle", "Hover, glide, superhero flight"};
   public static final String[] MODES = {"Idle", "Walk", "Run", "Swim"};
   public static final int IDLE = 0, WALK = 1, RUN = 2, SWIM = 3;
   /** The Fly pack: it also takes over creative flight and elytra gliding. */
   public static final int FLY = 8;

   public static boolean enabled = false;
   public static int pack = 0;
   /** The wardrobe stage: the render state it draws, the pack it shows (-1 = yours) and the move it plays. */
   public static Object stageState;
   public static int stagePack = -1, stageMode = WALK;

   private Animations() {
   }

   /** Called after the vanilla model is posed. */
   public static void apply(PlayerEntityModel m, PlayerEntityRenderState s) {
      boolean stage = s == stageState;
      int p;
      int mode;
      float t = s.age / 20.0F;
      if (stage) {
         // stagePack: a hovered pack, -2 = "None" hovered, -1 = yours
         p = stagePack >= 0 ? stagePack : stagePack == -2 || !enabled ? -1 : pack;
         mode = stageMode;
      } else {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (!enabled || mc.player == null || s.id != mc.player.getId()) return;
         p = pack;
         if (s.hasVehicle || s.isGliding && p != FLY || s.sleepingDirection != null || s.isInSneakingPose || s.usingRiptide) return;
         Entity e = mc.world == null ? null : mc.world.getEntityById(s.id);
         boolean sprint = e != null && e.isSprinting();
         boolean flying = e instanceof net.minecraft.entity.player.PlayerEntity pe && pe.getAbilities().flying;
         mode = s.isSwimming ? SWIM : s.limbSwingAmplitude < 0.08F ? IDLE : sprint ? RUN : WALK;
         // Flying with the Fly pack: superhero flight when moving; gliding is already lying flat, like swimming
         if (p == FLY && flying && mode == WALK) mode = RUN;
         if (p == FLY && s.isGliding) mode = SWIM;
      }
      if (p < 0 || p >= PACKS.length) return;
      // Arms stay vanilla while attacking or using an item
      boolean arms = s.handSwingProgress <= 0.0F && !s.isUsingItem;
      float w = s.limbSwingAnimationProgress * 0.6662F, amp = Math.min(1.0F, s.limbSwingAmplitude);
      Pose q = new Pose(m, arms);
      switch (p) {
         case 0 -> ninja(q, mode, t, w, amp);
         case 1 -> zombie(q, mode, t, w, amp);
         case 2 -> robot(q, mode, t, w, amp);
         case 3 -> swagger(q, mode, t, w, amp);
         case 4 -> hero(q, mode, t, w, amp);
         case 5 -> bouncy(q, mode, t, w, amp);
         case 6 -> elegant(q, mode, t, w, amp);
         case 7 -> oldTimer(q, mode, t, w, amp);
         default -> fly(q, mode, t, w, amp);
      }
   }

   /** The model's parts, with the arms left alone when they're busy. */
   private record Pose(PlayerEntityModel m, boolean arms) {
      void arm(boolean right, float pitch, float yaw, float roll) {
         if (!this.arms) return;
         ModelPart a = right ? this.m.rightArm : this.m.leftArm;
         a.pitch = pitch;
         a.yaw = yaw;
         a.roll = right ? roll : -roll;
      }

      void leg(boolean right, float pitch, float yaw, float roll) {
         ModelPart l = right ? this.m.rightLeg : this.m.leftLeg;
         l.pitch = pitch;
         l.yaw = right ? yaw : -yaw;
         l.roll = right ? roll : -roll;
      }

      /** Leans the body forward (the legs move back under it, like sneaking). */
      void lean(float a) {
         this.m.body.pitch += a;
         float dz = 12.0F * MathHelper.sin(a), dy = 12.0F * (1.0F - MathHelper.cos(a));
         for (ModelPart l : new ModelPart[]{this.m.rightLeg, this.m.leftLeg}) {
            l.originZ += dz;
            l.originY -= dy;
         }
         this.m.rightArm.originZ += 2.0F * MathHelper.sin(a);
         this.m.leftArm.originZ += 2.0F * MathHelper.sin(a);
      }

      /** Lifts the whole model (a hop or a bob), in pixels. */
      void lift(float px) {
         for (ModelPart p : new ModelPart[]{this.m.head, this.m.body, this.m.rightArm, this.m.leftArm, this.m.rightLeg, this.m.leftLeg}) p.originY -= px;
      }

      /** Moves the whole model forward (-) or back (+), in pixels. */
      void shift(float dz) {
         for (ModelPart p : new ModelPart[]{this.m.head, this.m.body, this.m.rightArm, this.m.leftArm, this.m.rightLeg, this.m.leftLeg}) p.originZ += dz;
      }

      void sway(float yaw, float roll) {
         this.m.body.yaw += yaw;
         this.m.body.roll += roll;
         // The arms follow the shoulders round
         float c = MathHelper.cos(yaw), sn = MathHelper.sin(yaw);
         this.m.rightArm.originZ += 5.0F * sn;
         this.m.leftArm.originZ -= 5.0F * sn;
         this.m.rightArm.originX = -5.0F * c;
         this.m.leftArm.originX = 5.0F * c;
         this.m.rightArm.yaw += yaw;
         this.m.leftArm.yaw += yaw;
      }

      void head(float pitch, float yaw, float roll) {
         this.m.head.pitch += pitch;
         this.m.head.yaw += yaw;
         this.m.head.roll += roll;
      }
   }

   private static float sin(float v) {
      return MathHelper.sin(v);
   }

   private static float cos(float v) {
      return MathHelper.cos(v);
   }

   /** Both legs kicking up and down quickly (swimming). */
   private static void flutter(Pose q, float t, float speed, float size) {
      q.leg(true, sin(t * speed) * size, 0.0F, 0.05F);
      q.leg(false, -sin(t * speed) * size, 0.0F, 0.05F);
   }

   // ---------------- the packs ----------------

   private static void ninja(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // A low fighting stance: knees out, one hand guarding in front, breathing
            float br = sin(t * 2.2F) * 0.04F;
            q.lean(0.18F + br * 0.5F);
            q.head(-0.18F, 0.0F, 0.0F);
            q.arm(true, -0.35F + br, 0.25F, 0.15F);
            q.arm(false, -1.25F - br, 0.55F, 0.05F);
            q.leg(true, -0.15F, 0.2F, 0.16F);
            q.leg(false, 0.15F, 0.2F, 0.16F);
            q.lift(-0.6F);
         }
         case WALK -> {
            // Sneaking along, low and quiet, hands ready
            q.lean(0.22F);
            q.head(-0.2F, 0.0F, 0.0F);
            q.arm(true, -0.4F + sin(w) * 0.25F * amp, 0.15F, 0.12F);
            q.arm(false, -0.9F - sin(w) * 0.25F * amp, 0.35F, 0.08F);
            q.leg(true, cos(w) * 1.0F * amp, 0.0F, 0.06F);
            q.leg(false, -cos(w) * 1.0F * amp, 0.0F, 0.06F);
            q.lift(-0.5F);
         }
         case RUN -> {
            // The ninja run: leaning hard, both arms straight back
            q.lean(0.5F);
            q.head(-0.5F, 0.0F, 0.0F);
            q.arm(true, 1.35F + sin(w) * 0.08F, 0.0F, 0.12F);
            q.arm(false, 1.35F - sin(w) * 0.08F, 0.0F, 0.12F);
            q.leg(true, cos(w) * 1.5F * amp - 0.2F, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 1.5F * amp - 0.2F, 0.0F, 0.0F);
         }
         default -> {
            // Streamlined: arms straight ahead, legs flutter fast
            q.arm(true, -3.0F, 0.0F, -0.1F);
            q.arm(false, -3.0F, 0.0F, -0.1F);
            flutter(q, t, 18.0F, 0.35F);
         }
      }
   }

   private static void zombie(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Arms held out, head lolling, swaying on the spot
            q.sway(sin(t * 0.9F) * 0.08F, sin(t * 0.7F) * 0.04F);
            q.head(0.15F + sin(t * 1.3F) * 0.05F, 0.0F, 0.22F + sin(t * 0.8F) * 0.08F);
            q.arm(true, -1.5F + sin(t * 1.1F) * 0.08F, -0.05F, 0.05F);
            q.arm(false, -1.45F + sin(t * 1.1F + 1.0F) * 0.08F, 0.05F, 0.05F);
         }
         case WALK -> {
            // Shambling: stiff short steps, the body rocking side to side
            q.sway(sin(w) * 0.12F, sin(w) * 0.08F * amp);
            q.head(0.2F, 0.0F, 0.25F + sin(w) * 0.1F);
            q.arm(true, -1.5F + sin(w) * 0.15F * amp, -0.05F, 0.05F);
            q.arm(false, -1.5F - sin(w) * 0.15F * amp, 0.05F, 0.05F);
            q.leg(true, cos(w) * 0.6F * amp, 0.1F, 0.05F);
            q.leg(false, -cos(w) * 0.45F * amp, 0.1F, 0.05F);
         }
         case RUN -> {
            // Lurching after you, arms grabbing up and down
            q.lean(0.3F);
            q.head(-0.1F, sin(w * 0.5F) * 0.2F, 0.2F);
            q.arm(true, -1.6F + sin(w * 2.0F) * 0.4F, -0.1F, 0.1F);
            q.arm(false, -1.6F - sin(w * 2.0F) * 0.4F, 0.1F, 0.1F);
            q.leg(true, cos(w) * 1.2F * amp, 0.0F, 0.05F);
            q.leg(false, -cos(w) * 1.2F * amp, 0.0F, 0.05F);
         }
         default -> {
            // Clumsy dog paddle
            q.arm(true, -2.4F + sin(t * 6.0F) * 0.45F, 0.0F, 0.1F);
            q.arm(false, -2.4F - sin(t * 6.0F) * 0.45F, 0.0F, 0.1F);
            flutter(q, t, 6.0F, 0.25F);
         }
      }
   }

   /** A wave cut into steps, for the robot's jerky moves. */
   private static float steps(float v, int n) {
      return Math.round(v * n) / (float)n;
   }

   private static void robot(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Standing to attention; the head scans left and right in clicks, a tiny buzz now and then
            float buzz = sin(t * 60.0F) * (sin(t * 0.7F) > 0.9F ? 0.02F : 0.0F);
            q.head(0.0F, steps(sin(t * 0.6F), 2) * 0.5F, buzz);
            q.arm(true, 0.0F, 0.0F, 0.04F);
            q.arm(false, 0.0F, 0.0F, 0.04F);
            q.leg(true, 0.0F, 0.0F, 0.0F);
            q.leg(false, 0.0F, 0.0F, 0.0F);
         }
         case WALK, RUN -> {
            // Stiff stepped strides: arms and legs snap between positions
            boolean run = mode == RUN;
            float s = steps(sin(w), run ? 2 : 3) * amp;
            if (run) q.lean(0.12F);
            q.head(0.0F, 0.0F, 0.0F);
            q.arm(true, -s * (run ? 1.2F : 0.7F), 0.0F, 0.04F);
            q.arm(false, s * (run ? 1.2F : 0.7F), 0.0F, 0.04F);
            q.leg(true, s * (run ? 1.0F : 0.6F), 0.0F, 0.0F);
            q.leg(false, -s * (run ? 1.0F : 0.6F), 0.0F, 0.0F);
            q.lift(Math.abs(s) * 0.5F);
         }
         default -> {
            // Propeller arms
            q.arm(true, -t * 9.0F % MathHelper.TAU, 0.0F, 0.1F);
            q.arm(false, -(t * 9.0F + MathHelper.PI) % MathHelper.TAU, 0.0F, 0.1F);
            q.leg(true, 0.0F, 0.0F, 0.0F);
            q.leg(false, 0.0F, 0.0F, 0.0F);
         }
      }
   }

   private static void swagger(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Leaning back on one leg, nodding to a beat, arms loose at the sides
            q.sway(0.12F, 0.05F);
            q.head(sin(t * 5.0F) * 0.1F - 0.05F, -0.15F, 0.08F);
            q.arm(true, 0.1F, 0.0F, 0.18F + sin(t * 5.0F) * 0.03F);
            q.arm(false, -0.05F, 0.0F, 0.1F);
            q.leg(true, -0.08F, 0.15F, 0.12F);
            q.leg(false, 0.05F, 0.1F, 0.02F);
         }
         case WALK, RUN -> {
            // A bouncy strut: shoulders roll, arms swing low and wide
            float k = mode == RUN ? 1.4F : 1.0F;
            q.sway(sin(w) * 0.18F * amp, sin(w) * 0.05F * amp);
            q.head(-0.05F, -sin(w) * 0.1F, sin(w * 2.0F) * 0.05F);
            q.arm(true, sin(w) * 0.7F * k * amp, 0.0F, 0.2F);
            q.arm(false, -sin(w) * 0.7F * k * amp, 0.0F, 0.2F);
            q.leg(true, cos(w) * 1.1F * k * amp, 0.12F, 0.06F);
            q.leg(false, -cos(w) * 1.1F * k * amp, 0.12F, 0.06F);
            q.lift(Math.abs(sin(w)) * 1.2F * amp);
            if (mode == RUN) q.lean(0.2F);
         }
         default -> {
            // Lazy backstroke, one arm at a time
            q.arm(true, -t * 4.0F % MathHelper.TAU, 0.0F, 0.15F);
            q.arm(false, -(t * 4.0F + MathHelper.PI) % MathHelper.TAU, 0.0F, 0.15F);
            flutter(q, t, 8.0F, 0.2F);
         }
      }
   }

   private static void hero(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Hands on hips, chest out, chin up, cape-worthy
            float br = sin(t * 1.8F) * 0.03F;
            q.m().body.pitch -= 0.06F;
            q.head(-0.18F, 0.0F, 0.0F);
            q.arm(true, 0.35F, -0.25F, 0.75F + br);
            q.arm(false, 0.35F, 0.25F, 0.75F + br);
            q.leg(true, 0.0F, 0.12F, 0.12F);
            q.leg(false, 0.0F, 0.12F, 0.12F);
         }
         case WALK -> {
            // Big confident strides
            q.head(-0.1F, 0.0F, 0.0F);
            q.arm(true, sin(w) * 1.0F * amp, 0.0F, 0.1F);
            q.arm(false, -sin(w) * 1.0F * amp, 0.0F, 0.1F);
            q.leg(true, cos(w) * 1.3F * amp, 0.0F, 0.04F);
            q.leg(false, -cos(w) * 1.3F * amp, 0.0F, 0.04F);
         }
         case RUN -> {
            // Ready for take-off: one fist up ahead, the other arm back
            q.lean(0.35F);
            q.head(-0.35F, 0.0F, 0.0F);
            q.arm(true, -2.9F, 0.1F, -0.05F);
            q.arm(false, 0.7F, 0.0F, 0.15F);
            q.leg(true, cos(w) * 1.5F * amp, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 1.5F * amp, 0.0F, 0.0F);
         }
         default -> {
            // Flying through the water, both fists forward, legs together
            q.arm(true, -3.1F, 0.1F, 0.05F);
            q.arm(false, -3.1F, -0.1F, 0.05F);
            q.leg(true, sin(t * 3.0F) * 0.05F, 0.0F, 0.0F);
            q.leg(false, sin(t * 3.0F) * 0.05F, 0.0F, 0.0F);
         }
      }
   }

   private static void bouncy(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Can't stand still: little hops on the spot, arms flapping
            float hop = Math.abs(sin(t * 4.0F));
            q.lift(hop * 1.6F);
            q.head(-hop * 0.1F, 0.0F, sin(t * 2.0F) * 0.1F);
            q.arm(true, -0.2F, 0.0F, 0.3F + hop * 0.5F);
            q.arm(false, -0.2F, 0.0F, 0.3F + hop * 0.5F);
            q.leg(true, 0.0F, 0.0F, 0.08F - hop * 0.08F);
            q.leg(false, 0.0F, 0.0F, 0.08F - hop * 0.08F);
         }
         case WALK, RUN -> {
            // Skipping along, arms swinging high
            float k = mode == RUN ? 1.5F : 1.0F;
            q.lift(Math.abs(sin(w)) * 2.5F * k * amp);
            q.head(-0.08F, 0.0F, sin(w) * 0.12F);
            q.arm(true, sin(w) * 1.4F * k * amp, 0.0F, 0.35F);
            q.arm(false, -sin(w) * 1.4F * k * amp, 0.0F, 0.35F);
            q.leg(true, cos(w) * 1.1F * k * amp, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 1.1F * k * amp, 0.0F, 0.0F);
         }
         default -> {
            // Frog kicks and breaststroke
            float c = sin(t * 5.0F);
            q.arm(true, -2.8F, -0.6F * c, 0.4F + 0.4F * c);
            q.arm(false, -2.8F, 0.6F * c, 0.4F + 0.4F * c);
            q.leg(true, 0.2F, 0.3F, 0.35F * (1.0F + c));
            q.leg(false, 0.2F, 0.3F, 0.35F * (1.0F + c));
         }
      }
   }

   private static void elegant(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Poised: one hand across the chest, chin raised, a slow graceful sway
            q.head(-0.12F, 0.1F, -0.08F);
            q.sway(sin(t * 0.8F) * 0.05F, 0.0F);
            q.arm(true, -0.05F, 0.0F, 0.08F);
            q.arm(false, -0.75F, 0.65F, 0.0F);
            q.leg(true, 0.0F, 0.0F, -0.06F);
            q.leg(false, 0.08F, 0.25F, 0.02F);
         }
         case WALK -> {
            // The catwalk: one foot in front of the other, hips swaying
            q.head(-0.1F, 0.0F, 0.0F);
            q.sway(sin(w) * 0.12F * amp, 0.0F);
            q.m().body.roll += sin(w) * 0.06F * amp;
            q.arm(true, sin(w) * 0.35F * amp, 0.0F, 0.12F);
            q.arm(false, -sin(w) * 0.35F * amp, 0.0F, 0.12F);
            q.leg(true, cos(w) * 0.9F * amp, -0.1F, -0.1F);
            q.leg(false, -cos(w) * 0.9F * amp, -0.1F, -0.1F);
         }
         case RUN -> {
            // Gliding along with arms held out like a dancer
            q.head(-0.15F, 0.0F, 0.0F);
            q.arm(true, -0.3F + sin(w) * 0.2F, 0.0F, 1.1F + sin(w) * 0.15F);
            q.arm(false, -0.3F - sin(w) * 0.2F, 0.0F, 1.1F - sin(w) * 0.15F);
            q.leg(true, cos(w) * 1.2F * amp, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 1.2F * amp, 0.0F, 0.0F);
            q.lift(Math.abs(sin(w)) * 0.8F);
         }
         default -> {
            // Synchronized swimming: arms sweeping up overhead in turn, toes pointed
            q.arm(true, -2.2F + sin(t * 3.0F) * 0.9F, 0.0F, 0.5F + cos(t * 3.0F) * 0.4F);
            q.arm(false, -2.2F - sin(t * 3.0F) * 0.9F, 0.0F, 0.5F - cos(t * 3.0F) * 0.4F);
            flutter(q, t, 4.0F, 0.12F);
         }
      }
   }

   private static void oldTimer(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Hunched over, catching breath, a hand on the back
            float br = sin(t * 1.4F) * 0.03F;
            q.lean(0.32F + br);
            q.head(-0.2F, 0.0F, 0.05F);
            q.arm(true, 0.55F, 0.4F, 0.25F);
            q.arm(false, 0.1F + br, 0.0F, 0.05F);
            q.lift(-0.5F);
         }
         case WALK -> {
            // A slow shuffle, tiny steps
            q.lean(0.3F);
            q.head(-0.25F, 0.0F, 0.0F);
            q.arm(true, 0.55F, 0.4F, 0.25F);
            q.arm(false, sin(w) * 0.15F * amp, 0.0F, 0.05F);
            q.leg(true, cos(w) * 0.45F * amp, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 0.45F * amp, 0.0F, 0.0F);
            q.lift(-0.5F);
         }
         case RUN -> {
            // Hobbling as fast as possible, elbows flapping
            q.lean(0.4F);
            q.head(-0.35F, sin(w) * 0.1F, 0.0F);
            q.arm(true, -0.3F + sin(w * 2.0F) * 0.3F, 0.0F, 0.6F);
            q.arm(false, -0.3F - sin(w * 2.0F) * 0.3F, 0.0F, 0.6F);
            q.leg(true, cos(w) * 0.8F * amp, 0.0F, 0.0F);
            q.leg(false, -cos(w) * 0.8F * amp, 0.0F, 0.0F);
         }
         default -> {
            // Slow doggy paddle, head up
            q.head(-0.5F, 0.0F, 0.0F);
            q.arm(true, -2.0F + sin(t * 3.0F) * 0.3F, 0.0F, 0.1F);
            q.arm(false, -2.0F - sin(t * 3.0F) * 0.3F, 0.0F, 0.1F);
            flutter(q, t, 3.0F, 0.15F);
         }
      }
   }

   private static void fly(Pose q, int mode, float t, float w, float amp) {
      switch (mode) {
         case IDLE -> {
            // Hovering a little off the ground: bobbing, arms floating out, legs dangling one a little back
            float bob = sin(t * 2.2F);
            q.lift(5.0F + bob);
            q.arm(true, 0.12F + bob * 0.05F, 0.0F, 0.45F + bob * 0.06F);
            q.arm(false, 0.12F + bob * 0.05F, 0.0F, 0.45F + bob * 0.06F);
            q.leg(true, 0.08F + sin(t * 2.2F + 0.6F) * 0.06F, 0.0F, 0.04F);
            q.leg(false, 0.35F + sin(t * 2.2F + 1.2F) * 0.06F, 0.0F, 0.04F);
         }
         case WALK -> {
            // Walking on air: a normal stride, but floating off the ground and bobbing with each step, toes pointed down
            float bob = Math.abs(sin(w)) * 0.8F;
            q.lean(0.06F);
            q.lift(5.0F + bob);
            q.arm(true, -cos(w) * 0.7F * amp, 0.0F, 0.1F);
            q.arm(false, cos(w) * 0.7F * amp, 0.0F, 0.1F);
            q.leg(true, 0.12F + cos(w) * 0.75F * amp, 0.0F, 0.02F);
            q.leg(false, 0.12F - cos(w) * 0.75F * amp, 0.0F, 0.02F);
         }
         case RUN -> {
            // Superhero flight: body flat out, one fist punched forward, the other arm along the side, legs together
            float a = 1.15F;
            q.lean(a);
            q.lift(4.0F + sin(t * 3.0F) * 0.6F);
            // The body hangs back from the neck: bring it forward so it's centered where you stand
            q.shift(-6.0F);
            q.arm(true, -MathHelper.PI + a + 0.05F, 0.0F, 0.12F);
            q.arm(false, a + 0.1F, 0.0F, 0.08F);
            q.leg(true, a + 0.05F + sin(t * 9.0F) * 0.04F, 0.0F, 0.02F);
            q.leg(false, a + 0.2F - sin(t * 9.0F) * 0.04F, 0.0F, 0.02F);
         }
         default -> {
            // Already lying flat (swimming, or gliding with an elytra): the same superhero pose
            q.arm(true, -MathHelper.PI + 0.15F, 0.0F, 0.1F);
            q.arm(false, 0.15F, 0.0F, 0.1F);
            q.leg(true, 0.05F + sin(t * 6.0F) * 0.08F, 0.0F, 0.02F);
            q.leg(false, 0.12F - sin(t * 6.0F) * 0.08F, 0.0F, 0.02F);
         }
      }
   }

   // ---------------- config ----------------

   public static void load(java.util.Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("cosAnim", "false"));
      try {
         pack = Math.max(0, Math.min(PACKS.length - 1, Integer.parseInt(p.getProperty("cosAnimPack", "0"))));
      } catch (NumberFormatException e) {
         pack = 0;
      }
   }

   public static void save(java.util.Properties p) {
      p.setProperty("cosAnim", String.valueOf(enabled));
      p.setProperty("cosAnimPack", String.valueOf(pack));
   }
}
