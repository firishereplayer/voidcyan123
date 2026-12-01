package com.voidcyan.client.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

/**
 * Set transformations: press Transform and you rise up spinning while the set builds onto you from the boots up, the
 * wings unfold last and it all ends in a burst of light, particles and sound. Press it again and you transform back:
 * the set comes off from the wings down and what you wore before comes back in the burst. Works for the sets with a
 * transformation and for your saved sets (My Sets). Only for you (in the world and on your wardrobe stage).
 */
public final class Transform {
   public static final long DURATION = 3400L;
   /** When each piece appears, as a fraction of the transformation. */
   static final float BOOTS = 0.30F, LEGS = 0.38F, CHEST = 0.46F, HANDS = 0.50F, HEAD = 0.58F, TAIL = 0.64F, AURA = 0.66F, WINGS = 0.72F, PET = 0.80F,
      FINAL = 0.86F;

   /** The look of a set's transformation: its three colors, the particles that swirl in and burst out, the sounds. */
   public record Theme(String set, int c1, int c2, int c3, ParticleEffect swirl, ParticleEffect burst, SoundEvent start, SoundEvent end, float endPitch,
                       float endVolume) {
   }

   /** What you transform into: an id ("set:Warden", "my:3"), its name, its pieces and its look. */
   public record Target(String id, String name, int[] outfit, Theme theme) {
   }

   /** The key that transforms you in the world (G). */
   public static int key = GLFW.GLFW_KEY_G;

   /** Dev visual test: holds the transformation at this point (-1 = off). */
   public static float testFreeze = -1.0F;

   private static Theme[] themes;
   /** The transformation playing now (null = none), and whether it's the one back. */
   private static Target target;
   private static boolean reverse, restored;
   /** The set you're transformed into ("" = none) and what you wore before it (null = not known: its pieces just come off). */
   private static String into = "";
   private static int[] before;
   /** The last set you transformed into: the key transforms you into it again. */
   private static String last = "";
   private static long start;
   private static int fired;
   private static Perspective savedPerspective;
   private static boolean keyWas;

   private Transform() {
   }

   private static Theme[] themes() {
      if (themes == null) {
         themes = new Theme[]{
            new Theme("Warden", 0x0AE0E8, 0x0A6A70, 0xC8FFFF, ParticleTypes.SCULK_SOUL, ParticleTypes.SCULK_CHARGE_POP, SoundEvents.ENTITY_WARDEN_HEARTBEAT,
               SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.0F, 0.7F),
            new Theme("Kitsune", 0x5AB8FF, 0xFF8AC8, 0xFFFFFF, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.CHERRY_LEAVES, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
               SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 1.2F, 0.9F),
            new Theme("Dragon", 0xFF7A1A, 0xFFD24A, 0xFF3A0A, ParticleTypes.FLAME, ParticleTypes.LAVA, SoundEvents.ITEM_FIRECHARGE_USE,
               SoundEvents.ENTITY_ENDER_DRAGON_FLAP, 0.8F, 1.0F),
            new Theme("Ender Dragon", 0xC838E8, 0xFF8AF8, 0xFFE0FF, ParticleTypes.REVERSE_PORTAL, ParticleTypes.END_ROD, SoundEvents.BLOCK_BEACON_ACTIVATE,
               SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.0F, 0.45F),
            new Theme("Wind", 0xBFF4F4, 0xFFFFFF, 0x6AC8D0, ParticleTypes.WHITE_ASH, ParticleTypes.GUST, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(),
               SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 0.8F, 1.0F),
            new Theme("Power Fighter", 0xFFD028, 0xFFF4A0, 0xFFFFFF, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.END_ROD, SoundEvents.BLOCK_BEACON_POWER_SELECT,
               SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.6F, 0.35F),
            new Theme("Shinobi", 0x3A9AFF, 0xC8E8FF, 0x2A2C36, ParticleTypes.SMOKE, ParticleTypes.POOF, SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR,
               SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.4F, 0.7F),
            new Theme("Straw Captain", 0x2A8AE0, 0xE8CC78, 0xC81E1E, ParticleTypes.CLOUD, ParticleTypes.SPLASH, SoundEvents.ENTITY_PLAYER_SPLASH,
               SoundEvents.BLOCK_BELL_USE, 1.0F, 1.0F),
            new Theme("White Sun", 0xFFFFFF, 0xE0D4FF, 0xFFB0C8, ParticleTypes.CLOUD, ParticleTypes.POOF, SoundEvents.ENTITY_WARDEN_HEARTBEAT,
               SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.7F, 1.0F),
            new Theme("Silver Calm", 0xC8D8FF, 0xFFFFFF, 0x7A8AFF, ParticleTypes.END_ROD, ParticleTypes.FIREWORK, SoundEvents.BLOCK_CONDUIT_ACTIVATE,
               SoundEvents.BLOCK_BEACON_ACTIVATE, 1.6F, 0.8F),
            new Theme("Final Flame", 0xFF7A1A, 0xFFD24A, 0xD02020, ParticleTypes.FLAME, ParticleTypes.FLAME, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE,
               SoundEvents.ENTITY_BLAZE_SHOOT, 0.6F, 0.9F),
            new Theme("Pumpkin King", 0xFF8A1A, 0x5AE04A, 0x2A1A3A, ParticleTypes.WITCH, ParticleTypes.SOUL, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON,
               SoundEvents.ENTITY_WITCH_CELEBRATE, 0.9F, 1.0F),
            new Theme("Reaper", 0x5AE8FF, 0xC8F8FF, 0x14141C, ParticleTypes.SOUL, ParticleTypes.LARGE_SMOKE, SoundEvents.ENTITY_WITHER_AMBIENT,
               SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, 1.0F)};
      }
      return themes;
   }

   /** The transformation of a set (SetParts.SETS index), or null when it has none. */
   public static Theme theme(int setIndex) {
      if (setIndex < 0 || setIndex >= SetParts.SETS.length) return null;
      for (Theme t : themes()) if (t.set().equals(SetParts.SETS[setIndex].name())) return t;
      return null;
   }

   public static boolean has(int setIndex) {
      return theme(setIndex) != null;
   }

   // ---------------- what you transform into ----------------

   /** A set's transformation (null when the set has none). */
   public static Target setTarget(int setIndex) {
      Theme t = theme(setIndex);
      if (t == null) return null;
      SetParts.Set s = SetParts.SETS[setIndex];
      return new Target("set:" + s.name(), s.name(), Outfit.of(s), t);
   }

   /** A saved set's transformation: the look of the set it's most like, or sparkles in your cosmetic color. */
   public static Target savedTarget(SavedSets.Saved s) {
      return new Target("my:" + s.id, s.name, s.outfit, themeFor(s.outfit));
   }

   private static Theme themeFor(int[] o) {
      Theme best = null;
      int bestScore = 1;
      for (int i = 0; i < SetParts.SETS.length; i++) {
         Theme t = theme(i);
         if (t == null) continue;
         int[] so = Outfit.of(SetParts.SETS[i]);
         int score = 0;
         for (int k = 0; k < Outfit.COUNT; k++) if (so[k] >= 0 && so[k] == o[k]) score++;
         if (score > bestScore) {
            bestScore = score;
            best = t;
         }
      }
      if (best != null) return best;
      int c = Cosmetics.accent() & 0xFFFFFF;
      int light = ((c >> 16 & 255) + 255) / 2 << 16 | ((c >> 8 & 255) + 255) / 2 << 8 | ((c & 255) + 255) / 2;
      return new Theme("Custom", c, light, 0xFFFFFF, ParticleTypes.END_ROD, ParticleTypes.FIREWORK, SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,
         SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.8F);
   }

   /** The target with this id, or null when it's gone. */
   public static Target resolve(String id) {
      if (id == null || id.isEmpty()) return null;
      if (id.startsWith("set:")) {
         String name = id.substring(4);
         for (int i = 0; i < SetParts.SETS.length; i++) if (SetParts.SETS[i].name().equals(name)) return setTarget(i);
         return null;
      }
      if (id.startsWith("my:")) {
         try {
            SavedSets.Saved s = SavedSets.byId(Integer.parseInt(id.substring(3)));
            return s == null ? null : savedTarget(s);
         } catch (NumberFormatException e) {
            return null;
         }
      }
      return null;
   }

   private static int setIndex(Target t) {
      if (!t.id().startsWith("set:")) return -1;
      for (int i = 0; i < SetParts.SETS.length; i++) if (t.id().equals("set:" + SetParts.SETS[i].name())) return i;
      return -1;
   }

   public static boolean worn(Target t) {
      int i = setIndex(t);
      return i >= 0 ? SetParts.worn(SetParts.SETS[i]) : Outfit.worn(t.outfit());
   }

   private static void wear(Target t) {
      int i = setIndex(t);
      if (i >= 0) {
         if (!SetParts.worn(SetParts.SETS[i])) SetParts.toggle(SetParts.SETS[i]);
      } else {
         Outfit.wear(t.outfit());
      }
   }

   private static void takeOff(Target t) {
      int i = setIndex(t);
      if (i >= 0) {
         if (SetParts.worn(SetParts.SETS[i])) SetParts.toggle(SetParts.SETS[i]);
      } else {
         Outfit.takeOff(t.outfit());
      }
   }

   /** The set you're transformed into (and still have on), or null. */
   public static Target transformed() {
      if (into.isEmpty()) return null;
      Target t = resolve(into);
      if (t == null || !worn(t)) {
         // Taken off or changed in the wardrobe since: you're not transformed any more
         into = "";
         before = null;
         return null;
      }
      return t;
   }

   /** A set with a transformation (or a saved set) you have on, or null. */
   private static Target wornTarget() {
      for (int i = 0; i < SetParts.SETS.length; i++) if (has(i) && SetParts.worn(SetParts.SETS[i])) return setTarget(i);
      for (SavedSets.Saved s : SavedSets.LIST) if (SavedSets.worn(s)) return savedTarget(s);
      return null;
   }

   /** You're transformed into this one. */
   public static boolean isInto(Target t) {
      Target cur = transformed();
      return t != null && cur != null && cur.id().equals(t.id());
   }

   /** What the Transform key or button does now ("Transform Back", "Transform", "Transform: Wind"), or null for nothing. */
   public static String action() {
      if (transformed() != null) return "Transform Back";
      if (wornTarget() != null) return "Transform";
      Target l = resolve(last);
      return l == null ? null : "Transform: " + l.name();
   }

   /** The Transform key: back when you're transformed, else into the set you have on, else into the last one. */
   public static void press(boolean camera) {
      if (active()) return;
      if (transformed() != null) {
         back(camera);
         return;
      }
      Target t = wornTarget();
      if (t == null) t = resolve(last);
      if (t != null) {
         start(t, camera);
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) mc.player.sendMessage(Text.literal("Right-click a set in the Wardrobe to transform into it"), true);
   }

   /** A set card's Transform: back when you're transformed into it, else into it. */
   public static void toggle(Target t, boolean camera) {
      if (t == null || active()) return;
      if (isInto(t)) back(camera);
      else start(t, camera);
   }

   /** Puts the set on (if it isn't) and transforms into it. camera: switch to the front view for it (in the world). */
   public static void start(Target t, boolean camera) {
      if (t == null) return;
      if (target != null) finish();
      if (!worn(t)) {
         before = Outfit.current();
         wear(t);
      } else if (!t.id().equals(into)) {
         before = null;
      }
      into = t.id();
      last = t.id();
      begin(t, false, camera);
      sound(t.theme().start(), t.theme().set().equals("Ender Dragon") ? 0.6F : 1.0F, 0.9F);
      save();
   }

   /** Transforms back out of the set you're transformed into. */
   public static void back(boolean camera) {
      Target t = transformed();
      if (t == null) return;
      if (target != null) finish();
      begin(t, true, camera);
      sound(t.theme().start(), t.theme().set().equals("Ender Dragon") ? 0.5F : 0.8F, 0.9F);
   }

   private static void begin(Target t, boolean back, boolean camera) {
      target = t;
      reverse = back;
      restored = false;
      start = System.currentTimeMillis();
      fired = 0;
      MinecraftClient mc = MinecraftClient.getInstance();
      savedPerspective = null;
      if (camera && mc.player != null) {
         savedPerspective = mc.options.getPerspective();
         mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
      }
   }

   /** Transforming back: the set comes off and what you wore before goes back on (at the burst). */
   private static void restore() {
      if (restored || target == null) return;
      restored = true;
      if (before != null) Outfit.wear(before);
      else takeOff(target);
      before = null;
      into = "";
      save();
   }

   /** A saved set was deleted: the key forgets it. */
   public static void forget(String id) {
      if (into.equals(id)) {
         into = "";
         before = null;
      }
      if (last.equals(id)) last = "";
   }

   private static void save() {
      com.voidcyan.client.VoidCyanClient.saveConfig();
   }

   /** Ends a transformation now. */
   public static void stop() {
      if (target != null) finish();
   }

   private static void finish() {
      if (reverse) restore();
      target = null;
      reverse = false;
      if (savedPerspective != null) {
         MinecraftClient.getInstance().options.setPerspective(savedPerspective);
         savedPerspective = null;
      }
   }

   /** How far the transformation is (0 to 1), or -1 when you're not transforming. */
   public static float progress() {
      if (target == null) return -1.0F;
      if (testFreeze >= 0.0F) return testFreeze;
      float p = (System.currentTimeMillis() - start) / (float)DURATION;
      if (p >= 1.0F) {
         finish();
         return -1.0F;
      }
      return Math.max(0.0F, p);
   }

   public static boolean active() {
      return progress() >= 0.0F;
   }

   public static Theme current() {
      return target == null ? null : target.theme();
   }

   /** The transformation playing is the one back. */
   public static boolean reversing() {
      return target != null && reverse;
   }

   /** Your model (in the world or on the stage) while you're transforming. */
   static boolean isFor(LivingEntityRenderState s) {
      MinecraftClient mc = MinecraftClient.getInstance();
      return target != null && mc.player != null && s instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState ps && ps.id == mc.player.getId()
         && active();
   }

   // ---------------- the motion ----------------

   private static float smooth(float v) {
      v = MathHelper.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   private static float smoother(float v) {
      v = MathHelper.clamp(v, 0.0F, 1.0F);
      return v * v * v * (v * (v * 6.0F - 15.0F) + 10.0F);
   }

   /** How high you float (blocks): up while the set builds, a hover, then down after the burst. */
   static float lift(float p) {
      float up = smooth((p - 0.08F) / 0.32F);
      float down = smooth((p - FINAL - 0.02F) / 0.12F);
      return (0.55F * up + MathHelper.sin(p * 30.0F) * 0.03F * up) * (1.0F - down);
   }

   /** Three whole turns, speeding up then slowing to face the same way again just before the burst. */
   static float spin(float p) {
      return MathHelper.TAU * 3.0F * smoother((p - 0.06F) / (FINAL - 0.06F));
   }

   /** Lifts and spins the whole model (LivingEntityRenderer.setupTransforms, before the model is flipped: +y is up). */
   public static void body(LivingEntityRenderState s, MatrixStack m) {
      if (!isFor(s)) return;
      float p = progress();
      m.translate(0.0F, lift(p), 0.0F);
      m.multiply(new Quaternionf().rotationY(spin(p)));
   }

   /**
    * The pose: arms crossed and head bowed at first, then rising the arms open up into a V and the head goes back; at
    * the burst they snap out wide, and it all eases back to normal at the end.
    */
   public static void pose(PlayerEntityModel m, LivingEntityRenderState s) {
      if (!isFor(s)) return;
      float p = progress();
      float w = smooth(p / 0.08F) * (1.0F - smooth((p - 0.9F) / 0.1F));
      float open = smooth((p - 0.1F) / 0.5F);
      float snap = smooth((p - FINAL + 0.02F) / 0.05F);
      float roll = MathHelper.lerp(snap, MathHelper.lerp(open, -0.35F, 2.3F), 1.4F);
      float pitch = MathHelper.lerp(open, -0.9F, 0.0F) * (1.0F - snap);
      set(m.rightArm, w, pitch, 0.0F, roll);
      set(m.leftArm, w, pitch, 0.0F, -roll);
      set(m.rightLeg, w, 0.12F, 0.0F, 0.04F);
      set(m.leftLeg, w, 0.12F, 0.0F, -0.04F);
      m.head.pitch = MathHelper.lerp(w, m.head.pitch, MathHelper.lerp(open, 0.4F, -0.35F) * (1.0F - snap));
      m.head.yaw = MathHelper.lerp(w, m.head.yaw, 0.0F);
   }

   private static void set(ModelPart part, float w, float pitch, float yaw, float roll) {
      part.pitch = MathHelper.lerp(w, part.pitch, pitch);
      part.yaw = MathHelper.lerp(w, part.yaw, yaw);
      part.roll = MathHelper.lerp(w, part.roll, roll);
   }

   // ---------------- the set appearing ----------------

   /** When a slot's piece appears in a transformation. */
   private static float at(int slot) {
      return switch (slot) {
         case Outfit.BOOTS -> BOOTS;
         case Outfit.LEGS -> LEGS;
         case Outfit.CHEST -> CHEST;
         case Outfit.HANDS -> HANDS;
         case Outfit.TAIL -> TAIL;
         case Outfit.AURA -> AURA;
         case Outfit.WINGS, Outfit.CAPE, Outfit.BACK -> WINGS;
         case Outfit.PET -> PET;
         default -> HEAD;
      };
   }

   /** Transforming back the pieces go in the opposite order: the pet first, the boots last. */
   private static float off(float at) {
      return BOOTS + PET - at;
   }

   /** Your loadout with the set's pieces that haven't appeared yet (or have gone, transforming back) taken off. */
   static Loadout mask(Loadout l) {
      float p = progress();
      if (p < 0.0F || target == null || reverse && restored) return l;
      int[] o = target.outfit();
      Loadout m = l.copy();
      for (int k = 0; k < Outfit.COUNT; k++) {
         if (o[k] < 0) continue;
         if (reverse ? p >= off(at(k)) : p < at(k)) Outfit.clear(m, k);
      }
      return m;
   }

   /** The aura's particles wait for it to appear (and stop when it goes, transforming back). */
   public static boolean hidesAura() {
      float p = progress();
      if (p < 0.0F || target == null || target.outfit()[Outfit.AURA] < 0) return false;
      return reverse ? !restored && p >= off(AURA) : p < AURA;
   }

   /** The wings unfold from nothing with a little overshoot (and fold away transforming back). */
   static float wingScale() {
      float p = progress();
      if (p < 0.0F || target == null) return 1.0F;
      if (reverse) return restored ? 1.0F : smooth((off(WINGS) - p) / 0.1F);
      float k = MathHelper.clamp((p - WINGS) / 0.14F, 0.0F, 1.0F);
      float c = 1.70158F, k1 = k - 1.0F;
      return Math.max(0.0F, 1.0F + (c + 1.0F) * k1 * k1 * k1 + c * k1 * k1);
   }

   // ---------------- particles, sounds, the key ----------------

   private static void sound(SoundEvent e, float pitch, float volume) {
      MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, volume));
   }

   /** Every client tick: the key, and the particles and sounds of a transformation in the world. */
   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean down = key >= GLFW.GLFW_KEY_SPACE && mc.currentScreen == null && mc.player != null
         && GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
      if (down && !keyWas && !active()) press(true);
      keyWas = down;

      float p = progress();
      // Transforming back, your own outfit comes back at the burst (even with the game paused behind the wardrobe)
      if (reverse && p >= FINAL) restore();
      if (p < 0.0F || mc.player == null || mc.world == null || mc.isPaused()) return;
      Theme t = current();
      PlayerEntity pl = mc.player;
      ClientWorld w = mc.world;
      Random r = pl.getRandom();
      double x = pl.getX(), y = pl.getY() + lift(p), z = pl.getZ();
      DemonAura.spawning = true;
      try {
         if (p > 0.04F && p < FINAL) {
            // Swirling in to you
            for (int i = 0; i < 3; i++) {
               double a = r.nextDouble() * Math.PI * 2.0, rad = 1.4 + r.nextDouble() * 0.5;
               double px = x + Math.cos(a) * rad, pz = z + Math.sin(a) * rad, py = y + r.nextDouble() * 2.2;
               w.addImportantParticleClient(t.swirl(), px, py, pz, -Math.cos(a) * rad * 0.1 - Math.sin(a) * 0.08, 0.03, -Math.sin(a) * rad * 0.1 + Math.cos(a) * 0.08);
            }
         }
         // A puff and a chime as each piece appears, rising in pitch (transforming back: as each goes, falling)
         float[] at = reverse ? new float[]{off(WINGS), off(HEAD), off(CHEST), off(LEGS), off(BOOTS)} : new float[]{BOOTS, LEGS, CHEST, HEAD, WINGS};
         double[] height = reverse ? new double[]{1.3, 1.75, 1.1, 0.6, 0.1} : new double[]{0.1, 0.6, 1.1, 1.75, 1.3};
         for (int i = 0; i < at.length; i++) {
            if (p < at[i] || (fired & 1 << i) != 0) continue;
            fired |= 1 << i;
            for (int k = 0; k < 14; k++) {
               double a = k / 14.0 * Math.PI * 2.0;
               w.addImportantParticleClient(ParticleTypes.END_ROD, x + Math.cos(a) * 0.45, y + height[i], z + Math.sin(a) * 0.45, Math.cos(a) * 0.08, 0.0,
                  Math.sin(a) * 0.08);
            }
            sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, reverse ? 1.52F - i * 0.18F : 0.8F + i * 0.18F, 0.8F);
         }
         if (p >= FINAL && (fired & 64) == 0) {
            // The burst
            fired |= 64;
            sound(t.end(), reverse ? t.endPitch() * 0.85F : t.endPitch(), t.endVolume());
            sound(reverse ? SoundEvents.BLOCK_BEACON_DEACTIVATE : SoundEvents.ENTITY_PLAYER_LEVELUP, reverse ? 1.2F : 1.4F, 0.5F);
            for (int k = 0; k < 48; k++) {
               double a = r.nextDouble() * Math.PI * 2.0, sp = 0.25 + r.nextDouble() * 0.35, up = (r.nextDouble() - 0.3) * 0.3;
               w.addImportantParticleClient(t.burst(), x, y + 1.0, z, Math.cos(a) * sp, up, Math.sin(a) * sp);
            }
            for (int k = 0; k < 24; k++) {
               double a = k / 24.0 * Math.PI * 2.0;
               w.addImportantParticleClient(t.swirl(), x + Math.cos(a) * 0.6, pl.getY() + 0.1, z + Math.sin(a) * 0.6, Math.cos(a) * 0.35, 0.02,
                  Math.sin(a) * 0.35);
            }
            switch (t.set()) {
               case "Warden" -> w.addImportantParticleClient(ParticleTypes.SONIC_BOOM, x, y + 1.2, z, 0.0, 0.0, 0.0);
               case "Wind" -> {
                  for (int k = 0; k < 3; k++) w.addImportantParticleClient(ParticleTypes.GUST, x + (r.nextDouble() - 0.5) * 2.0, y + 0.5 + k * 0.6,
                     z + (r.nextDouble() - 0.5) * 2.0, 0.0, 0.0, 0.0);
               }
               case "Power Fighter" -> {
                  // A shockwave of sparks flying out along the ground
                  for (int k = 0; k < 40; k++) {
                     double a = k / 40.0 * Math.PI * 2.0;
                     w.addImportantParticleClient(ParticleTypes.ELECTRIC_SPARK, x, pl.getY() + 0.2, z, Math.cos(a) * 0.9, 0.05, Math.sin(a) * 0.9);
                  }
               }
               case "White Sun" -> {
                  // Two more drumbeats and a ring of cloud rolling out
                  sound(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.6F, 1.0F);
                  sound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.2F, 0.8F);
                  for (int k = 0; k < 32; k++) {
                     double a = k / 32.0 * Math.PI * 2.0;
                     w.addImportantParticleClient(ParticleTypes.CLOUD, x, pl.getY() + 0.3, z, Math.cos(a) * 0.45, 0.02, Math.sin(a) * 0.45);
                  }
               }
               case "Final Flame" -> {
                  for (int k = 0; k < 36; k++) {
                     double a = k / 36.0 * Math.PI * 2.0;
                     w.addImportantParticleClient(ParticleTypes.FLAME, x, pl.getY() + 0.2, z, Math.cos(a) * 0.4, 0.03, Math.sin(a) * 0.4);
                  }
               }
               case "Pumpkin King" -> {
                  sound(SoundEvents.ENTITY_SPIDER_AMBIENT, 0.8F, 0.8F);
                  for (int k = 0; k < 20; k++) w.addImportantParticleClient(ParticleTypes.SOUL_FIRE_FLAME, x + (r.nextDouble() - 0.5) * 1.5, pl.getY() + 0.1,
                     z + (r.nextDouble() - 0.5) * 1.5, 0.0, 0.08 + r.nextDouble() * 0.06, 0.0);
               }
               case "Reaper" -> {
                  // A scythe sweep all the way round, then soul flames rising from the ground
                  sound(SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 0.7F, 1.0F);
                  for (int k = 0; k < 12; k++) {
                     double a = k / 12.0 * Math.PI * 2.0;
                     w.addImportantParticleClient(ParticleTypes.SWEEP_ATTACK, x + Math.cos(a) * 1.3, y + 0.9, z + Math.sin(a) * 1.3, 0.0, 0.0, 0.0);
                  }
                  for (int k = 0; k < 24; k++) w.addImportantParticleClient(ParticleTypes.SOUL_FIRE_FLAME, x + (r.nextDouble() - 0.5) * 1.6, pl.getY() + 0.1,
                     z + (r.nextDouble() - 0.5) * 1.6, 0.0, 0.06 + r.nextDouble() * 0.06, 0.0);
               }
               case "Shinobi" -> {
                  // A big puff of smoke, as if you swapped places with a log
                  for (int k = 0; k < 30; k++) w.addImportantParticleClient(ParticleTypes.CLOUD, x + (r.nextDouble() - 0.5) * 1.2, y + r.nextDouble() * 2.0,
                     z + (r.nextDouble() - 0.5) * 1.2, (r.nextDouble() - 0.5) * 0.1, 0.02, (r.nextDouble() - 0.5) * 0.1);
               }
               default -> {
               }
            }
         }
      } finally {
         DemonAura.spawning = false;
      }
   }

   /** The key's name for buttons ("None" when unbound). */
   public static String keyName() {
      if (key < GLFW.GLFW_KEY_SPACE) return "None";
      return net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
   }

   public static void load(java.util.Properties p) {
      try {
         key = Integer.parseInt(p.getProperty("cosTransformKey", String.valueOf(GLFW.GLFW_KEY_G)));
      } catch (NumberFormatException e) {
         key = GLFW.GLFW_KEY_G;
      }
      last = p.getProperty("cosTransformLast", "");
      into = p.getProperty("cosTransformInto", "");
      before = Outfit.decode(p.getProperty("cosTransformBefore", ""));
   }

   public static void save(java.util.Properties p) {
      p.setProperty("cosTransformKey", String.valueOf(key));
      p.setProperty("cosTransformLast", last);
      p.setProperty("cosTransformInto", into);
      p.setProperty("cosTransformBefore", before == null ? "" : Outfit.encode(before));
   }
}
