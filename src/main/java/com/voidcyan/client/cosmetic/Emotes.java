package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

/**
 * Emotes: short poses with props, played on your own model in third person (the emote menu key, or /emote). The pose
 * goes on top of the vanilla model like the animation packs; the props (rifle, bills, car) are pixel-cube models
 * drawn with it. Walking, jumping, sneaking or getting hit ends the emote. Only you see it for now: emotes aren't
 * sent to other players yet.
 */
public final class Emotes {
   public static final String[] NAMES = {"AK Spray", "Money Spread", "Maybach Bounce", "Dab", "Jumping Jacks", "Meditate", "Air Guitar", "Handheld Gaming", "Couch Gamer",
      "Rage Quit", "Aura Farming", "Throne", "Horse Dance", "Low Cortisol", "Fart", "Twerk"};
   public static final String[] SUBS = {"Pull out a rifle and spray", "Flick a stack of bills everywhere", "Sit on the hood of a bouncing black Maybach",
      "The classic", "Warm-up time", "Float cross-legged, at peace", "Shred an invisible guitar",
      "Play a pocket console with snap-on grips", "Sit down with a gamepad and its glowing light bar", "Lose the match, throw the controller",
      "Arms crossed, aura rising", "Hold court on a golden throne", "Ride an invisible horse to the beat", "Kick back on a lounger, zero stress",
      "Check nobody's looking, then let one rip", "Drop low and shake it to the beat"};
   private static final float[] SECONDS = {6.0F, 6.0F, 8.0F, 1.8F, 5.0F, 12.0F, 6.0F, 10.0F, 10.0F, 6.5F, 10.0F, 12.0F, 8.0F, 14.0F, 6.5F, 8.5F};
   /** How far the Maybach's body (and you on it) bounces, in skin pixels. */
   private static final float BOUNCE = 3.0F;
   public static final int AK = 0, MONEY = 1, JEEP = 2, DAB = 3, JACKS = 4, MEDITATE = 5, GUITAR = 6, HANDHELD = 7, COUCH = 8, RAGE = 9, AURA = 10, THRONE = 11, HORSE = 12, CHILL = 13, FART = 14, TWERK = 15;
   /** Rage Quit: mashing until WIND_UP, the controller over your head until THROW, then it flies. */
   private static final float WIND_UP = 3.4F, THROW = 3.7F;
   private static final int[] TUNE = {0, 4, 7, 12, 7, 4, 2, 5, 9, 12, 9, 5, 4, 7, 11, 14};

   /** The key that opens the emote menu (GLFW code; 0 = none). */
   public static int key = GLFW.GLFW_KEY_B;
   private static boolean keyWasDown;
   /** The Emotes module: off = no wheel key and no /emote. */
   public static boolean enabled = true;
   /** The wheel: the emote in each of its slots, clockwise from the top (-1 = empty). Set in the wardrobe. */
   public static final int SLOTS = 8;
   public static final int[] wheel = {0, 1, 2, 3, 4, 5, 6, 7};
   /** Models drawn in menus (the wheel, the wardrobe stage) and the emote each of them plays on a loop. */
   private static final java.util.Map<Object, Integer> PREVIEWS = new java.util.WeakHashMap<>();

   /** Makes this render state (a menu model, never the one in the world) play an emote on a loop; -1 stops it. */
   public static void preview(Object state, int emote) {
      if (emote < 0 || emote >= NAMES.length) PREVIEWS.remove(state);
      else PREVIEWS.put(state, emote);
   }

   public static String keyName() {
      if (key < GLFW.GLFW_KEY_SPACE) return "None";
      return net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
   }

   private static int active = -1;
   private static long startNs;
   private static int ticks, hurtAtStart;
   /** The camera before the emote, when the emote switched it to third person. */
   private static Perspective before;
   /** The emote turned the camera into a freelook camera: the mouse orbits it round you instead of turning you. */
   private static boolean cam;

   /** True while an emote owns a freelook-style camera. */
   public static boolean freeCam() {
      return active >= 0 && cam;
   }

   private static List<float[]> rifle, flash, car, wheels;
   /** The three controllers, flat with the face up (-y) and the grips toward you (+z); +x is your left hand's side. */
   private static List<float[]> handheld, pad, padBar, rage, rageGlow;
   private static final List<List<float[]>> SCREEN = new ArrayList<>();

   private Emotes() {
   }

   public static boolean playing() {
      return active >= 0;
   }

   /** The clock the menu previews run on. */
   private static float loopTime() {
      return (float)(System.nanoTime() / 1.0E9 % 600.0);
   }

   /** UiShotTest only: when 0 or more, the emote clock stands still at this many seconds. */
   public static float testTime = -1.0F;

   /** Seconds into the emote. */
   private static float time() {
      return testTime >= 0.0F ? testTime : (System.nanoTime() - startNs) / 1.0E9F;
   }

   /** Starts an emote (or stops it, if it is the one playing). Returns why it can't, or null. */
   public static String play(int emote) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return "Join a world first.";
      if (!enabled) return "Turn on the Emotes module first.";
      if (emote < 0 || emote >= NAMES.length) return "No such emote.";
      if (mc.player.isSpectator() || mc.player.isSleeping() || mc.player.hasVehicle() || mc.player.isGliding() || mc.player.isSwimming()) {
         return "You can't emote right now.";
      }
      if (active == emote) {
         stop();
         return null;
      }
      stop();
      active = emote;
      startNs = System.nanoTime();
      ticks = 0;
      hurtAtStart = mc.player.hurtTime;
      if (mc.options.getPerspective().isFirstPerson()) {
         before = mc.options.getPerspective();
         mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
      }
      if (!(com.voidcyan.client.VoidCyanClient.isFreelookEnabled && com.voidcyan.client.VoidCyanClient.freelookActive)) {
         cam = true;
         com.voidcyan.client.VoidCyanClient.freelookYaw = mc.player.getYaw();
         com.voidcyan.client.VoidCyanClient.freelookPitch = 0.0F;
      }
      if (emote == JEEP && mc.inGameHud != null) {
         mc.inGameHud.setOverlayMessage(Text.literal("IT'S JUMPIN'!").formatted(Formatting.GOLD, Formatting.BOLD), false);
      }
      String banner = emote == AURA ? "+1000 AURA" : emote == THRONE ? "ALL HAIL" : emote == CHILL ? "Cortisol levels: low" : null;
      if (banner != null && mc.inGameHud != null) {
         mc.inGameHud.setOverlayMessage(Text.literal(banner).formatted(emote == THRONE ? Formatting.GOLD : Formatting.AQUA, Formatting.BOLD), false);
      }
      return null;
   }

   /** By number (1-15) or name ("ak", "money spread"...). */
   public static String playByName(String name) {
      String n = name.trim().toLowerCase(Locale.ROOT);
      if (n.equals("stop")) {
         stop();
         return null;
      }
      try {
         return play(Integer.parseInt(n) - 1);
      } catch (NumberFormatException ignored) {
      }
      for (int i = 0; i < NAMES.length; i++) if (NAMES[i].toLowerCase(Locale.ROOT).equals(n)) return play(i);
      for (int i = 0; i < NAMES.length; i++) if (NAMES[i].toLowerCase(Locale.ROOT).contains(n)) return play(i);
      return "No emote called \"" + name + "\". Try: " + String.join(", ", NAMES);
   }

   public static void stop() {
      if (active < 0) return;
      active = -1;
      cam = false;
      MinecraftClient mc = MinecraftClient.getInstance();
      // Back to your own camera, unless you changed it yourself in the meantime
      if (before != null && mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) mc.options.setPerspective(before);
      before = null;
   }

   /** Every client tick: the menu key, what ends an emote, and its sounds and particles. */
   public static void tick(MinecraftClient mc) {
      long window = mc.getWindow().getHandle();
      boolean down = enabled && key > 0 && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
      if (down && !keyWasDown && mc.currentScreen == null && mc.player != null) mc.setScreen(new com.voidcyan.client.screen.EmoteScreen());
      keyWasDown = down;
      if (active < 0) return;
      if (!enabled) {
         stop();
         return;
      }
      if (mc.player == null || mc.world == null) {
         active = -1;
         cam = false;
         before = null;
         return;
      }
      var o = mc.options;
      boolean moved = o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed() || o.jumpKey.isPressed()
         || o.sneakKey.isPressed();
      if (moved || time() > SECONDS[active] || mc.player.hurtTime > hurtAtStart || mc.player.isDead() || mc.player.hasVehicle() || mc.player.isGliding()
         || mc.player.isSwimming() || mc.options.getPerspective().isFirstPerson()) {
         stop();
         return;
      }
      hurtAtStart = Math.min(hurtAtStart, mc.player.hurtTime);
      ticks++;
      float yaw = mc.player.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
      Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0.0, MathHelper.cos(yaw));
      Vec3d p = mc.player.getEntityPos();
      if (active == AK && time() > 0.5F) {
         if (ticks % 2 == 0) {
            mc.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.3F, 1.7F + (ticks % 3) * 0.08F);
            Vec3d m = p.add(fwd.multiply(1.35)).add(0.0, 1.32, 0.0);
            mc.world.addParticleClient(ParticleTypes.SMOKE, m.x, m.y, m.z, fwd.x * 0.08, 0.02, fwd.z * 0.08);
            mc.world.addParticleClient(ParticleTypes.CRIT, m.x, m.y, m.z, fwd.x * 0.9 + (Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.2,
               fwd.z * 0.9 + (Math.random() - 0.5) * 0.3);
         }
      } else if (active == MONEY && ticks % 6 == 0) {
         mc.player.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 0.5F, 1.5F);
      } else if (active == JEEP && ticks % 9 == 0) {
         mc.player.playSound(SoundEvents.BLOCK_PISTON_EXTEND, 0.25F, 0.6F);
      } else if (active == MEDITATE && ticks % 3 == 0) {
         double a = Math.random() * Math.PI * 2.0;
         mc.world.addParticleClient(ParticleTypes.ENCHANT, p.x + Math.cos(a) * 1.1, p.y + 1.6, p.z + Math.sin(a) * 1.1, -Math.cos(a) * 0.9, -0.6, -Math.sin(a) * 0.9);
      } else if (active == GUITAR && ticks % 5 == 0) {
         mc.world.addParticleClient(ParticleTypes.NOTE, p.x + fwd.x * 0.5, p.y + 1.9, p.z + fwd.z * 0.5, (ticks % 24) / 24.0, 0.0, 0.0);
      } else if (active == HANDHELD && ticks % 4 == 0) {
         // A little chiptune out of the handheld's speakers
         int n = TUNE[ticks / 4 % TUNE.length];
         mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 0.22F, (float)Math.pow(2.0, (n - 6) / 12.0));
      } else if (active == COUCH && ticks % 3 == 0) {
         mc.player.playSound(SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, 0.12F, 1.7F + (ticks % 4) * 0.1F);
      } else if (active == RAGE) {
         float tt = time();
         if (tt < WIND_UP && ticks % 2 == 0) mc.player.playSound(SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, 0.18F, 1.6F + (ticks % 5) * 0.12F);
         if (tt >= THROW + 0.38F && tt < THROW + 0.38F + 0.05F) {
            Vec3d hit = p.add(fwd.multiply(0.95));
            mc.player.playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 0.6F, 1.3F);
            for (int i = 0; i < 6; i++) {
               mc.world.addParticleClient(ParticleTypes.CRIT, hit.x, hit.y + 0.1, hit.z, (Math.random() - 0.5) * 0.4, 0.25, (Math.random() - 0.5) * 0.4);
            }
         }
         if (tt >= THROW && ticks % 7 == 0) {
            mc.world.addParticleClient(ParticleTypes.ANGRY_VILLAGER, p.x + (Math.random() - 0.5) * 0.5, p.y + 2.2, p.z + (Math.random() - 0.5) * 0.5, 0.0, 0.0, 0.0);
         }
      } else if (active >= AURA) {
         MoreEmotes.tick(active, mc, p, fwd, ticks, time());
      }
   }

   /** True when this render state is you, mid-emote: the animation pack stands back. */
   public static boolean applies(PlayerEntityRenderState s) {
      if (PREVIEWS.containsKey(s)) return true;
      MinecraftClient mc = MinecraftClient.getInstance();
      return active >= 0 && mc.player != null && s.id == mc.player.getId() && s != Animations.stageState;
   }

   // =====================================================================================
   // Poses (after the vanilla model is posed; angles in radians, offsets in skin pixels)
   // =====================================================================================

   static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   static void arm(ModelPart a, float pitch, float yaw, float roll, float k) {
      a.pitch = MathHelper.lerp(k, a.pitch, pitch);
      a.yaw = MathHelper.lerp(k, a.yaw, yaw);
      a.roll = MathHelper.lerp(k, a.roll, roll);
   }

   static void lift(PlayerEntityModel m, float px) {
      for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) p.originY -= px;
   }

   /** Sitting: thighs forward, knees apart. */
   private static void sit(PlayerEntityModel m, float spread, float k) {
      arm(m.rightLeg, -1.42F, spread, 0.0F, k);
      arm(m.leftLeg, -1.42F, -spread, 0.0F, k);
   }

   public static void apply(PlayerEntityModel m, PlayerEntityRenderState s) {
      if (!applies(s)) return;
      Integer pv = PREVIEWS.get(s);
      int em = pv != null ? pv : active;
      float t = pv != null ? loopTime() : time();
      // Eases in at the start and out at the end, so the pose never snaps (a menu preview just loops)
      float k = pv != null ? 1.0F : ease(t / 0.25F) * ease((SECONDS[em] - t) / 0.25F);
      switch (em) {
         case AK -> {
            float kick = t > 0.5F ? MathHelper.sin(t * 75.0F) * 0.05F : 0.0F;
            float sweep = MathHelper.sin(t * 1.7F) * 0.45F * k;
            // Both hands on the rifle, sweeping left and right from the hips up
            m.body.yaw += sweep;
            m.head.yaw += sweep * 0.6F;
            arm(m.rightArm, -1.5F + kick, -0.2F + sweep, 0.0F, k);
            arm(m.leftArm, -1.45F + kick, 0.62F + sweep, 0.0F, k);
            m.rightArm.originZ += 5.0F * MathHelper.sin(sweep);
            m.leftArm.originZ -= 5.0F * MathHelper.sin(sweep);
            arm(m.rightLeg, 0.0F, 0.0F, 0.14F, k);
            arm(m.leftLeg, 0.0F, 0.0F, -0.14F, k);
            m.head.pitch += kick * 0.5F;
         }
         case MONEY -> {
            // The stack held out in the left hand; the right hand flicks bills off it
            float flick = MathHelper.sin(t * 13.0F);
            arm(m.leftArm, -1.25F, 0.35F, 0.0F, k);
            arm(m.rightArm, -1.3F + flick * 0.28F, -0.55F - flick * 0.3F, 0.0F, k);
            m.body.yaw += MathHelper.sin(t * 2.2F) * 0.12F * k;
            m.head.pitch += 0.12F * k;
            m.head.roll += MathHelper.sin(t * 4.4F) * 0.1F * k;
            lift(m, Math.abs(MathHelper.sin(t * 4.4F)) * 0.8F * k);
         }
         case JEEP -> {
            float hop = Math.abs(MathHelper.sin(t * 6.5F));
            // Sat on the front of the hood, legs out over the grille; one hand on the knee, the other pumping with the bounce
            arm(m.rightLeg, -1.3F, 0.14F, 0.0F, k);
            arm(m.leftLeg, -1.3F, -0.14F, 0.0F, k);
            arm(m.leftArm, -0.85F, 0.3F, 0.0F, k);
            arm(m.rightArm, -2.6F - hop * 0.4F, -0.2F, 0.4F, k);
            m.head.pitch += (0.08F - 0.2F * hop) * k;
            lift(m, (6.0F + hop * BOUNCE) * k);
         }
         case DAB -> {
            // Face into the left elbow, right arm thrown out and up
            arm(m.leftArm, -1.95F, -1.0F, 0.0F, k);
            arm(m.rightArm, 0.0F, 0.0F, 2.05F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.5F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, 0.55F);
            m.body.roll += -0.16F * k;
            arm(m.rightLeg, 0.0F, 0.0F, 0.2F, k);
         }
         case JACKS -> {
            // Arms up and legs out on the jump, back in on the landing
            float j = 0.5F - 0.5F * MathHelper.cos(t * 9.0F);
            arm(m.rightArm, 0.0F, 0.0F, 0.2F + j * 2.5F, k);
            arm(m.leftArm, 0.0F, 0.0F, -0.2F - j * 2.5F, k);
            arm(m.rightLeg, 0.0F, 0.0F, j * 0.42F, k);
            arm(m.leftLeg, 0.0F, 0.0F, -j * 0.42F, k);
            lift(m, j * 3.0F * k);
         }
         case MEDITATE -> {
            sit(m, 0.75F, k);
            arm(m.rightArm, -0.62F, 0.0F, 0.55F, k);
            arm(m.leftArm, -0.62F, 0.0F, -0.55F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.1F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, 0.0F);
            lift(m, (2.0F + MathHelper.sin(t * 1.6F) * 1.2F) * k);
         }
         case HANDHELD -> {
            // Holding the grips wide, thumbs going, head down at the screen and bobbing to the tune
            hold(m, -0.1F, t, 0.035F, k);
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.55F + MathHelper.sin(t * 6.3F) * 0.06F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, 0.0F);
            m.body.roll += MathHelper.sin(t * 3.15F) * 0.04F * k;
         }
         case COUCH -> {
            // Sat cross-legged on the floor, leaning into the game
            sit(m, 0.38F, k);
            hold(m, 0.2F, t, 0.04F, k);
            float lean = MathHelper.sin(t * 1.3F) * 0.12F * k;
            m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.35F);
            m.head.yaw = MathHelper.lerp(k, m.head.yaw, 0.0F);
            m.head.roll += lean;
            m.body.roll += lean * 0.5F;
            lift(m, -10.0F * k);
         }
         case RAGE -> {
            if (t < WIND_UP) {
               // Mashing harder and harder
               float heat = t / WIND_UP;
               hold(m, 0.2F, t, 0.03F + heat * 0.08F, k);
               m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.45F);
               m.head.yaw = MathHelper.lerp(k, m.head.yaw, MathHelper.sin(t * 31.0F) * 0.04F * heat);
               m.body.pitch += 0.08F * heat * k;
            } else if (t < THROW) {
               // Controller up over the head...
               float w = ease((t - WIND_UP) / (THROW - WIND_UP));
               arm(m.rightArm, MathHelper.lerp(w, -1.0F, -2.9F), MathHelper.lerp(w, -0.2F, -0.1F), 0.0F, k);
               arm(m.leftArm, MathHelper.lerp(w, -1.0F, -2.9F), MathHelper.lerp(w, 0.2F, 0.1F), 0.0F, k);
               m.head.pitch = MathHelper.lerp(k, m.head.pitch, MathHelper.lerp(w, 0.45F, -0.3F));
               m.body.pitch += -0.12F * w * k;
            } else {
               // ...slammed down, then fists at the sides, shaking the head
               float d = ease((t - THROW) / 0.15F);
               arm(m.rightArm, MathHelper.lerp(d, -2.9F, -0.25F), 0.0F, 0.18F, k);
               arm(m.leftArm, MathHelper.lerp(d, -2.9F, -0.25F), 0.0F, -0.18F, k);
               m.head.pitch = MathHelper.lerp(k, m.head.pitch, 0.3F);
               m.head.yaw = MathHelper.lerp(k, m.head.yaw, MathHelper.sin(t * 13.0F) * 0.4F * d);
               m.body.pitch += 0.18F * d * k;
            }
         }
         case GUITAR -> {
            // Left hand up on the neck, right hand strumming at the belt, head banging
            float strum = MathHelper.sin(t * 17.0F);
            arm(m.leftArm, -1.05F, 0.2F, -0.75F, k);
            arm(m.rightArm, -0.75F + strum * 0.22F, -0.7F, 0.0F, k);
            m.head.pitch += (0.2F + MathHelper.sin(t * 8.5F) * 0.32F) * k;
            m.body.pitch += -0.14F * k;
            m.body.roll += MathHelper.sin(t * 4.25F) * 0.08F * k;
            arm(m.rightLeg, 0.12F, 0.0F, 0.16F, k);
            arm(m.leftLeg, -0.12F, 0.0F, -0.16F, k);
         }
         default -> MoreEmotes.apply(em, m, t, k);
      }
   }

   /** Both hands out in front holding a controller; yaw > 0 brings them together, mash jiggles the thumbs. */
   private static void hold(PlayerEntityModel m, float in, float t, float mash, float k) {
      arm(m.rightArm, -1.0F + MathHelper.sin(t * 23.0F) * mash, -in, 0.0F, k);
      arm(m.leftArm, -1.0F + MathHelper.sin(t * 19.0F + 1.3F) * mash, in, 0.0F, k);
   }

   // =====================================================================================
   // Props
   // =====================================================================================

   static List<float[]> mesh(Voxels v) {
      List<float[]> out = new ArrayList<>();
      v.mesh(out, null);
      return out;
   }

   private static void build() {
      if (rifle != null) return;
      // In the right arm's space: +y runs down the arm (forward once it's raised), +z is down then
      Voxels v = new Voxels();
      v.box(-2, -5, -2, 0, 5, 1, (x, y, z, t) -> 0xFF8A5A2B);
      v.box(-2, 5, -3, 0, 14, 0, (x, y, z, t) -> 0xFF2C2C31);
      v.box(-2, 7, 0, 0, 9, 4, (x, y, z, t) -> 0xFF8A5A2B);
      v.box(-2, 11, 0, 0, 14, 6, (x, y, z, t) -> y == 13 && z > 2 ? 0xFF3A3A40 : 0xFF1C1C20);
      v.box(-2, 14, -3, 0, 20, 0, (x, y, z, t) -> 0xFF9A6630);
      v.box(-2, 20, -3, 0, 21, 0, (x, y, z, t) -> 0xFF2C2C31);
      v.box(-1, 21, -2, 0, 29, -1, (x, y, z, t) -> 0xFF3A3A40);
      v.box(-1, 27, -4, 0, 28, -2, (x, y, z, t) -> 0xFF1C1C20);
      v.box(-1, 6, -4, 0, 8, -3, (x, y, z, t) -> 0xFF1C1C20);
      rifle = mesh(v);
      v = new Voxels();
      v.box(-2, 29, -3, 1, 31, 0, (x, y, z, t) -> 0xFFFFF2B0);
      v.box(-3, 31, -4, 2, 33, 1, (x, y, z, t) -> (x + y + z & 1) == 0 ? 0xFFFFB030 : 0);
      v.box(-1, 33, -2, 0, 36, -1, (x, y, z, t) -> 0xFFFF8A20);
      flash = mesh(v);
      // The Maybach, in the model's space: the ground is y = 24, forward is -z. You sit on the front of the hood,
      // so the nose is just ahead of you and the rest of the car runs out behind. Body and wheels are separate
      // meshes: the body bounces on its air suspension, the wheels stay on the road.
      final int black = 0xFF0C0C0F, sheen = 0xFF1D1D24, chrome = 0xFFC9CED6, glass = 0xFF18222E, dim = 0xFF050506;
      v = new Voxels();
      // Lower body, with the wheel arches cut out and a chrome line along the sill and the shoulder
      v.box(-14, 8, -4, 14, 20, 67, (x, y, z, t) -> {
         boolean outer = x < -11 || x >= 11;
         if (outer && y >= 11 && (Math.abs(z - 9) < 8 || Math.abs(z - 53) < 8)) return 0;
         if (outer && y == 18) return chrome;
         if (y == 8 && z < 16) return Math.abs(x) < 2 || x == -2 ? sheen : black;
         return y == 9 ? sheen : black;
      });
      // Nose, a touch lower than the hood
      v.box(-14, 9, -7, 14, 20, -4, (x, y, z, t) -> y == 9 ? sheen : black);
      // Cabin: raked windscreen, roof, rear window; dark glass between the pillars
      Voxels.Color cabin = (x, y, z, t) -> {
         boolean pillar = (z >= 39 && z < 41) || (z >= 54 && z < 57) || (z < 25 || z >= 63) && (x < -11 || x >= 11);
         return y >= 0 && y < 7 && !pillar ? glass : y == -2 ? sheen : black;
      };
      v.box(-13, 5, 16, 13, 8, 19, cabin);
      v.box(-13, 2, 19, 13, 8, 22, cabin);
      v.box(-13, -1, 22, 13, 8, 25, cabin);
      v.box(-13, -2, 25, 13, 8, 63, cabin);
      v.box(-13, 0, 63, 13, 8, 65, cabin);
      v.box(-13, 3, 65, 13, 8, 67, cabin);
      // Chrome window surround, mirrors
      v.box(-14, 7, 16, -13, 8, 66, (x, y, z, t) -> chrome);
      v.box(13, 7, 16, 14, 8, 66, (x, y, z, t) -> chrome);
      v.box(-17, 5, 17, -14, 8, 20, (x, y, z, t) -> black);
      v.box(14, 5, 17, 17, 8, 20, (x, y, z, t) -> black);
      // The tall pinstripe grille with its chrome frame and star, headlights, lower intakes
      v.box(-7, 10, -8, 7, 18, -7, (x, y, z, t) -> x == -7 || x == 6 || y == 10 || y == 17 ? chrome
         : (x == -1 || x == 0) && (y == 13 || y == 14) ? 0xFFFFFFFF : (x & 1) == 0 ? chrome : dim);
      v.box(-13, 10, -8, -8, 13, -7, (x, y, z, t) -> y == 12 ? 0xFFBFD8FF : 0xFFF4FAFF);
      v.box(8, 10, -8, 13, 13, -7, (x, y, z, t) -> y == 12 ? 0xFFBFD8FF : 0xFFF4FAFF);
      v.box(-13, 18, -8, 13, 19, -7, (x, y, z, t) -> chrome);
      v.box(-13, 15, -8, -8, 18, -7, (x, y, z, t) -> dim);
      v.box(8, 15, -8, 13, 18, -7, (x, y, z, t) -> dim);
      // Tail: light bar, chrome strip, exhaust tips
      v.box(-13, 10, 67, 13, 12, 68, (x, y, z, t) -> Math.abs(x) < 5 && x != -5 ? 0xFF7A0C0C : 0xFFE01818);
      v.box(-13, 13, 67, 13, 14, 68, (x, y, z, t) -> chrome);
      v.box(-11, 18, 67, -7, 20, 68, (x, y, z, t) -> chrome);
      v.box(7, 18, 67, 11, 20, 68, (x, y, z, t) -> chrome);
      car = mesh(v);
      // Big polished dish wheels
      v = new Voxels();
      for (int zc : new int[]{9, 53}) {
         final int c = zc;
         Voxels.Color wheel = (x, y, z, t) -> {
            float dy = y + 0.5F - 17.5F, dz = z + 0.5F - c;
            float r = MathHelper.sqrt(dy * dy + dz * dz);
            if (r > 6.6F) return 0;
            boolean face = x == -14 || x == 13;
            if (!face || r > 4.6F) return 0xFF121214;
            return r < 1.2F ? 0xFF2A2A30 : r > 3.6F ? 0xFFE6EAF0 : (Math.abs(dy) < 0.6F || Math.abs(dz) < 0.6F) ? 0xFFE6EAF0 : chrome;
         };
         v.box(-14, 11, c - 7, -10, 24, c + 7, wheel);
         v.box(10, 11, c - 7, 14, 24, c + 7, wheel);
      }
      wheels = mesh(v);
      buildControllers();
   }

   private static void buildControllers() {
      // Handheld: a slim tablet with a grip snapped onto each side (lime on the left, violet on the right)
      Voxels v = new Voxels();
      v.box(-5, 0, -3, 5, 1, 3, (x, y, z, t) -> 0xFF16171B);
      v.box(5, 0, -3, 8, 2, 3, (x, y, z, t) -> x == 7 && (z == -3 || z == 2) ? 0 : 0xFF86D94E);
      v.box(-8, 0, -3, -5, 2, 3, (x, y, z, t) -> x == -8 && (z == -3 || z == 2) ? 0 : 0xFF9A62E0);
      final int knob = 0xFF202226;
      v.box(6, -1, -2, 7, 0, -1, (x, y, z, t) -> knob);
      for (int[] c : new int[][]{{6, 0}, {5, 1}, {7, 1}, {6, 2}, {-7, -2}, {-8, -1}, {-6, -1}, {-7, 0}, {-7, 1}}) {
         v.box(c[0], -1, c[1], c[0] + 1, 0, c[1] + 1, (x, y, z, t) -> knob);
      }
      handheld = mesh(v);
      // Its screen: 8 x 4 pixels of a tiny runner game, one mesh per frame
      for (int f = 0; f < 8; f++) {
         final int ob = 7 - f;
         final boolean jump = ob >= 1 && ob <= 3;
         final int cloud = f / 2;
         v = new Voxels();
         v.box(-4, -1, -2, 4, 0, 2, (x, y, z, t) -> {
            int col = x + 4, row = z + 2;
            if (row == 3) return 0xFF4CB848;
            if (col == 2 && (jump ? row <= 1 : row >= 1)) return row == (jump ? 0 : 1) ? 0xFFFFD27A : 0xFF3A6FE0;
            if (col == ob && row == 2) return 0xFFE04848;
            if (row == 0 && (col + cloud) % 8 >= 5 && (col + cloud) % 8 <= 6) return 0xFFF2F6FF;
            return 0xFF7EC8F0;
         });
         SCREEN.add(mesh(v));
      }
      // Couch gamepad: midnight shell, paler grips, a touch panel with a light bar at its top edge, sticks side by side
      final int shell = 0xFF1F2433, grip = 0xFF2C3349, trig = 0xFF141720, btn = 0xFFCDD4E2;
      v = new Voxels();
      v.box(-4, 0, -3, 4, 2, 2, (x, y, z, t) -> shell);
      v.box(-7, 0, -3, -4, 2, 5, (x, y, z, t) -> (x == -7 && z == 4) ? 0 : grip);
      v.box(4, 0, -3, 7, 2, 5, (x, y, z, t) -> (x == 6 && z == 4) ? 0 : grip);
      v.box(-7, 0, -4, -4, 1, -3, (x, y, z, t) -> trig);
      v.box(4, 0, -4, 7, 1, -3, (x, y, z, t) -> trig);
      v.box(-3, -1, -2, 3, 0, 0, (x, y, z, t) -> 0xFF3A4462);
      v.box(5, -1, -2, 6, 0, 1, (x, y, z, t) -> 0xFF8A93A8);
      v.box(4, -1, -1, 7, 0, 0, (x, y, z, t) -> 0xFF8A93A8);
      for (int[] c : new int[][]{{-6, -2}, {-7, -1}, {-5, -1}, {-6, 0}}) v.box(c[0], -1, c[1], c[0] + 1, 0, c[1] + 1, (x, y, z, t) -> btn);
      Voxels.Color stick = (x, y, z, t) -> y == -2 ? 0xFF9AA3B8 : 0xFF0E1016;
      v.box(1, -2, 1, 3, 0, 3, stick);
      v.box(-3, -2, 1, -1, 0, 3, stick);
      pad = mesh(v);
      v = new Voxels();
      v.box(-3, -1, -3, 3, 0, -2, (x, y, z, t) -> 0xFFFFFFFF);
      padBar = mesh(v);
      // Rage controller: charcoal, sticks offset (left one high, right one low), a glowing round button up top
      final int coal = 0xFF26282C, coalGrip = 0xFF1C1E21, pale = 0xFFB8BEC8;
      v = new Voxels();
      v.box(-4, 0, -3, 4, 2, 2, (x, y, z, t) -> coal);
      v.box(-7, 0, -3, -4, 2, 5, (x, y, z, t) -> (x == -7 && z == 4) ? 0 : coalGrip);
      v.box(4, 0, -3, 7, 2, 5, (x, y, z, t) -> (x == 6 && z == 4) ? 0 : coalGrip);
      v.box(-7, 0, -4, -4, 1, -3, (x, y, z, t) -> 0xFF101113);
      v.box(4, 0, -4, 7, 1, -3, (x, y, z, t) -> 0xFF101113);
      Voxels.Color stick2 = (x, y, z, t) -> y == -2 ? 0xFF4A4E56 : 0xFF0C0D0F;
      v.box(4, -2, -2, 6, 0, 0, stick2);
      v.box(-3, -2, 1, -1, 0, 3, stick2);
      v.box(2, -1, 0, 3, 0, 3, (x, y, z, t) -> 0xFF4A4E56);
      v.box(1, -1, 1, 4, 0, 2, (x, y, z, t) -> 0xFF4A4E56);
      for (int[] c : new int[][]{{-6, -2}, {-7, -1}, {-5, -1}, {-6, 0}}) v.box(c[0], -1, c[1], c[0] + 1, 0, c[1] + 1, (x, y, z, t) -> pale);
      rage = mesh(v);
      v = new Voxels();
      v.box(-1, -1, -3, 1, 0, -1, (x, y, z, t) -> 0xFFFFFFFF);
      rageGlow = mesh(v);
   }

   /** Moves the matrices to the controller held in both hands (model space, pixels / 16). */
   private static void toHands(MatrixStack matrices, float drop, float t, float mash, float k) {
      matrices.translate(0.0F, (8.6F + drop) / 16.0F, -8.6F / 16.0F);
      matrices.multiply(new Quaternionf().rotationXYZ(-0.65F + MathHelper.sin(t * 21.0F) * mash, 0.0F, MathHelper.sin(t * 17.0F) * mash));
      matrices.scale(k, k, k);
   }

   /** The $100 bill picture (480 x 194) every thrown bill is drawn with. */
   private static final net.minecraft.util.Identifier BILL_TEX = net.minecraft.util.Identifier.of("voidcyan", "textures/misc/hundred_bill.png");
   /** Half the bill's length and width, in skin pixels before scaling (keeps the picture's 480:194 shape). */
   private static final float BILL_HX = 12.0F, BILL_HZ = 12.0F * 194.0F / 480.0F;

   /** One flat textured bill on the y = 0 plane, centred on the origin; seen from both sides. */
   private static void drawBill(MatrixStack.Entry e, net.minecraft.client.render.VertexConsumer vc, int light) {
      float x = BILL_HX / 16.0F, z = BILL_HZ / 16.0F;
      int ov = net.minecraft.client.render.OverlayTexture.DEFAULT_UV;
      vc.vertex(e, -x, 0.0F, -z).color(-1).texture(0.0F, 0.0F).overlay(ov).light(light).normal(e, 0.0F, -1.0F, 0.0F);
      vc.vertex(e, -x, 0.0F, z).color(-1).texture(0.0F, 1.0F).overlay(ov).light(light).normal(e, 0.0F, -1.0F, 0.0F);
      vc.vertex(e, x, 0.0F, z).color(-1).texture(1.0F, 1.0F).overlay(ov).light(light).normal(e, 0.0F, -1.0F, 0.0F);
      vc.vertex(e, x, 0.0F, -z).color(-1).texture(1.0F, 0.0F).overlay(ov).light(light).normal(e, 0.0F, -1.0F, 0.0F);
   }

   /** The cut paper edges (512 x 128) and the mustard strap (256 x 64) of the held stack. */
   private static final net.minecraft.util.Identifier EDGE_TEX = net.minecraft.util.Identifier.of("voidcyan", "textures/misc/bill_edge.png");
   private static final net.minecraft.util.Identifier STRAP_TEX = net.minecraft.util.Identifier.of("voidcyan", "textures/misc/bill_strap.png");
   /** The held stack in the left arm's space, in skin pixels: long side across the fist (x), short side along the arm (y), thickness in z (top at Z0). */
   private static final float SX0 = -2.6F, SX1 = 4.6F, SY0 = 11.0F - 3.6F * 194.0F / 480.0F, SY1 = 11.0F + 3.6F * 194.0F / 480.0F, SZ0 = -3.2F, SZ1 = 0.0F;
   /** Half the strap's width along x, and how far it sits proud of the paper. */
   private static final float STRAP_HW = 0.7F, STRAP_OUT = 0.04F;

   /** One textured quad, corners in skin pixels, uv given per corner. */
   private static void quad(MatrixStack.Entry e, net.minecraft.client.render.VertexConsumer vc, int light, float[] p, float[] uv, float nx, float ny, float nz) {
      int ov = net.minecraft.client.render.OverlayTexture.DEFAULT_UV;
      for (int i = 0; i < 4; i++) {
         vc.vertex(e, p[i * 3] / 16.0F, p[i * 3 + 1] / 16.0F, p[i * 3 + 2] / 16.0F).color(-1).texture(uv[i * 2], uv[i * 2 + 1]).overlay(ov).light(light).normal(e, nx, ny, nz);
      }
   }

   /** Part of the held stack: 0 = the bill on top and bottom, 1 = the paper edges round the sides, 2 = the strap round the middle. */
   private static void drawStack(MatrixStack.Entry e, net.minecraft.client.render.VertexConsumer vc, int light, int part) {
      float x0 = SX0, x1 = SX1, y0 = SY0, y1 = SY1, z0 = SZ0, z1 = SZ1;
      if (part == 0) {
         // The bill's long side runs along x, its top edge toward the hand (y0)
         quad(e, vc, light, new float[]{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, new float[]{0, 0, 0, 1, 1, 1, 1, 0}, 0, 0, -1);
         quad(e, vc, light, new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, new float[]{1, 0, 0, 0, 0, 1, 1, 1}, 0, 0, 1);
      } else if (part == 1) {
         // Sheets stack in z, so the texture's rows (v) run through the thickness; u runs along the edge
         float ul = (x1 - x0) / 10.0F, us = (y1 - y0) / 8.0F, vt = 0.6F;
         quad(e, vc, light, new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, new float[]{0, 0, ul, 0, ul, vt, 0, vt}, 0, -1, 0);
         quad(e, vc, light, new float[]{x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, new float[]{0.25F, 0, 0.25F, vt, 0.25F + ul, vt, 0.25F + ul, 0}, 0, 1, 0);
         quad(e, vc, light, new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, new float[]{0.6F, 0, 0.6F, vt, 0.6F + us, vt, 0.6F + us, 0}, -1, 0, 0);
         quad(e, vc, light, new float[]{x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}, new float[]{0.1F, 0.4F, 0.1F + us, 0.4F, 0.1F + us, 0.4F + vt, 0.1F, 0.4F + vt}, 1, 0, 0);
      } else {
         // A band round the middle of the long side: over the top, down both sides, under the bottom; u runs round the band
         float cx = (x0 + x1) / 2.0F, a = cx - STRAP_HW, b = cx + STRAP_HW, o = STRAP_OUT;
         float ya = y0 - o, yb = y1 + o, za = z0 - o, zb = z1 + o;
         float top = (yb - ya), side = (zb - za), all = 2.0F * (top + side);
         float u1 = top / all, u2 = (top + side) / all, u3 = (2.0F * top + side) / all;
         quad(e, vc, light, new float[]{a, ya, za, a, yb, za, b, yb, za, b, ya, za}, new float[]{0, 0, u1, 0, u1, 1, 0, 1}, 0, 0, -1);
         quad(e, vc, light, new float[]{a, yb, za, a, yb, zb, b, yb, zb, b, yb, za}, new float[]{u1, 0, u2, 0, u2, 1, u1, 1}, 0, 1, 0);
         quad(e, vc, light, new float[]{a, yb, zb, a, ya, zb, b, ya, zb, b, yb, zb}, new float[]{u2, 0, u3, 0, u3, 1, u2, 1}, 0, 0, 1);
         quad(e, vc, light, new float[]{a, ya, zb, a, ya, za, b, ya, za, b, ya, zb}, new float[]{u3, 0, 1, 0, 1, 1, u3, 1}, 0, -1, 0);
      }
   }

   private static float rnd(int i, int k) {
      float v = MathHelper.sin(i * 12.9898F + k * 78.233F) * 43758.547F;
      return v - (float)Math.floor(v);
   }

   /** Called from the cosmetics feature renderer, in the model's space. */
   public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, PlayerEntityModel model) {
      if (!applies(state)) return;
      build();
      Integer pv = PREVIEWS.get(state);
      int em = pv != null ? pv : active;
      float t = pv != null ? loopTime() : time();
      float k = pv != null ? 1.0F : ease(t / 0.25F) * ease((SECONDS[em] - t) / 0.25F);
      RenderLayer solid = RenderLayers.entityCutoutNoCull(CosmeticTextures.white());
      switch (em) {
         case AK -> {
            matrices.push();
            model.rightArm.applyTransform(matrices);
            matrices.scale(k, k, k);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(rifle, vc, e, light, false));
            if (t > 0.5F && (int)(t * 24.0F) % 2 == 0) queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(flash, vc, e, light, 0xFFFFFF, true));
            matrices.pop();
         }
         case MONEY -> {
            matrices.push();
            model.leftArm.applyTransform(matrices);
            matrices.scale(k, k, k);
            queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(BILL_TEX), (e, vc) -> drawStack(e, vc, light, 0));
            queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(EDGE_TEX), (e, vc) -> drawStack(e, vc, light, 1));
            queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(STRAP_TEX), (e, vc) -> drawStack(e, vc, light, 2));
            matrices.pop();
            // Bills thrown off the stack: out and up, then fluttering down
            RenderLayer billLayer = RenderLayers.entityCutoutNoCull(BILL_TEX);
            int n = 14;
            for (int i = 0; i < n; i++) {
               float raw = t * 0.9F + i / (float)n;
               int round = (int)Math.floor(raw);
               float a = raw - round;
               if (t - a / 0.9F < 0.3F) continue;
               float vx = (rnd(i, round) - 0.5F) * 40.0F, vz = -10.0F - rnd(i, round + 7) * 22.0F, vy = -16.0F - rnd(i, round + 3) * 10.0F;
               float px = 4.0F + vx * a, py = 1.0F + vy * a + 34.0F * a * a, pz = -9.0F + vz * a;
               float s = 0.7F * k * Math.min(1.0F, (1.0F - a) * 5.0F);
               if (s <= 0.01F) continue;
               matrices.push();
               matrices.translate(px / 16.0F, py / 16.0F, pz / 16.0F);
               matrices.multiply(new Quaternionf().rotationXYZ(a * 9.0F + i, a * 6.0F + i * 2.0F, MathHelper.sin(a * 14.0F + i) * 0.9F));
               matrices.scale(s * 0.3F, s * 0.3F, s * 0.3F);
               queue.submitCustom(matrices, billLayer, (e, vc) -> drawBill(e, vc, light));
               matrices.pop();
            }
         }
         case JEEP -> {
            float hop = Math.abs(MathHelper.sin(t * 6.5F));
            // Grows in around you from the ground under your feet; then the body bounces with you while the wheels stay down
            matrices.push();
            matrices.translate(0.0F, 1.5F, 0.0F);
            matrices.scale(k, k, k);
            matrices.translate(0.0F, -1.5F, 0.0F);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(wheels, vc, e, light, false));
            matrices.translate(0.0F, -hop * BOUNCE / 16.0F, 0.0F);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(car, vc, e, light, false));
            matrices.pop();
         }
         case HANDHELD -> {
            matrices.push();
            toHands(matrices, 0.0F, t, 0.02F, k);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(handheld, vc, e, light, false));
            // The screen lies on the tablet's face, lit, a frame every sixth of a second
            List<float[]> frame = SCREEN.get((int)(t * 6.0F) % SCREEN.size());
            matrices.scale(1.0F, 0.15F, 1.0F);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(frame, vc, e, light, 0xFFFFFF, true));
            matrices.pop();
         }
         case COUCH -> {
            matrices.push();
            toHands(matrices, 10.0F * k, t, 0.025F, k);
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(pad, vc, e, light, false));
            // The light bar slowly cycles colour
            int bar = java.awt.Color.HSBtoRGB(t * 0.12F % 1.0F, 0.75F, 1.0F) & 0xFFFFFF;
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(padBar, vc, e, light, bar, true));
            matrices.pop();
         }
         case RAGE -> {
            matrices.push();
            if (t < WIND_UP) {
               toHands(matrices, 0.0F, t, 0.02F + t / WIND_UP * 0.06F, k);
            } else if (t < THROW) {
               float w = ease((t - WIND_UP) / (THROW - WIND_UP));
               matrices.translate(0.0F, MathHelper.lerp(w, 8.6F, -8.5F) / 16.0F, MathHelper.lerp(w, -8.6F, -3.0F) / 16.0F);
               matrices.multiply(new Quaternionf().rotationX(MathHelper.lerp(w, -0.65F, -2.2F)));
               matrices.scale(k, k, k);
            } else {
               // Thrown down in front of you, spinning twice, landing face up with one small bounce
               float u = t - THROW, land = 0.38F;
               float f = Math.min(1.0F, u / land);
               float y, z;
               if (u < land) {
                  y = -8.5F + 30.0F * u + 135.0F * u * u;
                  z = -3.0F - 32.0F * u;
               } else {
                  float b = (u - land) / 0.22F;
                  y = 23.0F - (b < 1.0F ? MathHelper.sin(b * MathHelper.PI) * 2.5F : 0.0F);
                  z = -3.0F - 32.0F * land - Math.min(1.0F, b) * 2.0F;
               }
               matrices.translate(0.0F, y / 16.0F, z / 16.0F);
               matrices.multiply(new Quaternionf().rotationXYZ(-2.2F * (1.0F - f) - f * MathHelper.PI * 4.0F, 0.0F, f * 0.5F * (1.0F - f) * 4.0F));
               matrices.scale(k, k, k);
            }
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(rage, vc, e, light, false));
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(rageGlow, vc, e, light, 0xFF8A20, true));
            matrices.pop();
         }
         default -> MoreEmotes.render(em, matrices, queue, light, model, t, k, solid);
      }
   }

   public static void load(java.util.Properties p) {
      try {
         key = Integer.parseInt(p.getProperty("emoteKey", String.valueOf(GLFW.GLFW_KEY_B)));
      } catch (NumberFormatException e) {
         key = GLFW.GLFW_KEY_B;
      }
      enabled = Boolean.parseBoolean(p.getProperty("emotesEnabled", "true"));
      String[] w = p.getProperty("emoteWheel", "").split(",");
      if (w.length == SLOTS) {
         for (int i = 0; i < SLOTS; i++) {
            try {
               int e = Integer.parseInt(w[i].trim());
               wheel[i] = e >= 0 && e < NAMES.length ? e : -1;
            } catch (NumberFormatException e) {
               wheel[i] = -1;
            }
         }
      }
   }

   public static void save(java.util.Properties p) {
      p.setProperty("emoteKey", String.valueOf(key));
      p.setProperty("emotesEnabled", String.valueOf(enabled));
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < SLOTS; i++) sb.append(i == 0 ? "" : ",").append(wheel[i]);
      p.setProperty("emoteWheel", sb.toString());
   }
}
