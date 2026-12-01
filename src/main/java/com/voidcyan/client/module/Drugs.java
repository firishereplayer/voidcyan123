package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/**
 * Drugs: the Sunflower Field theme and meadow, and a trip.
 *
 * - The world changes color: the sky light and ambient light (the lightmap's colors) drift through the rainbow, so
 *   every block, mob and player is lit in shifting colors; the fog cycles too, and grass, leaves and water are
 *   painted in rainbow stripes across the land (applied when chunks build).
 * - The view sways, rolls, tilts, stretches and breathes (applied to the projection like view bobbing, so it works on
 *   VulkanMod and with shaders), with rainbow strips and a color wash over the screen.
 * - Random weird things happen every so often: barrel rolls, the world turning upside down, stretching, fisheye,
 *   strobing colors, a tilted world, tunnel vision, particle bursts, odd sounds, and hallucinations (a rainbow sheep,
 *   a giant chicken, a flying pig...) drifting past and popping.
 */
public final class Drugs {
   public static final String[] THEMES = {"None", "Sunflower Field"};
   public static boolean enabled = false;
   public static int theme = 0;
   /** Sunflower petals amount (1-100) and the area around you (blocks). */
   public static int rate = 30;
   public static int radius = 14;
   public static boolean trippy = true;
   /** Strengths (0-100) and how fast it all moves (10-200, 100 = normal). */
   public static int wobble = 80;
   public static int fovPulse = 50;
   public static int rainbow = 40;
   public static int colorShift = 30;
   public static int worldColors = 70;
   public static boolean rainbowTerrain = true;
   public static int weirdness = 60;
   public static boolean hallucinations = true;
   public static int speed = 100;
   private static long lastNanos;

   private Drugs() {
   }

   public static void setEnabled(boolean on) {
      enabled = on;
   }

   public static boolean trippy() {
      return trippy;
   }

   public static void setTrippy(boolean on) {
      trippy = on;
   }

   /** WorldThemes type of the selected theme while on, or -1. */
   public static int themeType() {
      return enabled && theme > 0 ? WorldThemes.SUNFLOWER : -1;
   }

   /** Falling pieces the theme drops (run by World Environment's particle simulation), or -1. */
   public static int pieceType() {
      return -1;
   }

   public static void render(WorldRenderContext ctx) {
      WorldThemes.update(themeType());
      MinecraftClient client = MinecraftClient.getInstance();
      if (!enabled || client.world == null || client.player == null || ctx.matrices() == null || ctx.consumers() == null) {
         if (!enabled) WorldThemes.reset();
         lastNanos = 0L;
         return;
      }
      if (client.isPaused()) {
         lastNanos = 0L;
         return;
      }
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      WorldThemes.render(themeType(), false, ctx.matrices(), ctx.consumers(), client.world, client.player.getEntityPos(), client.gameRenderer.getCamera(), dt,
         (float)(System.currentTimeMillis() % 3_600_000L) / 1000.0F, radius, MathHelper.clamp(rate, 1, 100));
      renderHallucinations(ctx, client);
   }

   // ---- trip ----

   private static boolean tripping() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return enabled && trippy && mc.world != null && mc.player != null;
   }

   private static float time() {
      return (float)((System.currentTimeMillis() % 3_600_000L) / 1000.0 * (speed / 100.0));
   }

   /** Fully saturated rainbow color at `h` (wraps), as 0xRRGGBB. */
   public static int hue(float h) {
      return MathHelper.hsvToRgb(h - MathHelper.floor(h), 0.85F, 1.0F) & 0xFFFFFF;
   }

   private static int hsv(float h, float s, float v) {
      return MathHelper.hsvToRgb(h - MathHelper.floor(h), s, v) & 0xFFFFFF;
   }

   // ---- random events ----

   private static final int BARREL_ROLL = 0, UPSIDE_DOWN = 1, STRETCH = 2, FISHEYE = 3, STROBE = 4, HALLUCINATION = 5, SOUND = 6, BURST = 7, TILT = 8,
      TUNNEL = 9;
   private static final float[] EVENT_SECONDS = {1.8F, 3.6F, 2.6F, 2.2F, 1.6F, 0.1F, 0.1F, 0.1F, 4.5F, 3.0F};
   private static final Random RNG = new Random();
   private static int event = -1;
   private static long eventStart, nextEventAt;
   private static float eventSign = 1.0F;

   /** 0 outside the current event of this kind; inside it, eases in and out (0..1..0). */
   private static float env(int kind) {
      if (event != kind) return 0.0F;
      float t = (System.currentTimeMillis() - eventStart) / 1000.0F, d = EVENT_SECONDS[kind];
      if (t >= d) return 0.0F;
      float in = Math.min(1.0F, t / 0.45F), out = Math.min(1.0F, (d - t) / 0.45F);
      return smooth(Math.min(in, out));
   }

   /** Progress 0..1 through the current event of this kind (-1 when not running). */
   private static float progress(int kind) {
      if (event != kind) return -1.0F;
      float t = (System.currentTimeMillis() - eventStart) / 1000.0F / EVENT_SECONDS[kind];
      return t >= 1.0F ? -1.0F : t;
   }

   private static float smooth(float x) {
      x = MathHelper.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   /** Every client tick: rolls the dice for the next weird thing, and rebuilds chunks when the rainbow land toggles. */
   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      updateTerrainKey(mc);
      if (!tripping() || mc.isPaused()) return;
      long now = System.currentTimeMillis();
      if (event >= 0 && now - eventStart > EVENT_SECONDS[event] * 1000.0F) event = -1;
      if (weirdness <= 0) return;
      if (nextEventAt == 0L) nextEventAt = now + 4000L;
      if (now >= nextEventAt && event < 0) {
         int kind = RNG.nextInt(EVENT_SECONDS.length);
         if (kind == HALLUCINATION && !hallucinations) kind = BURST;
         startEvent(mc, kind);
         // More weirdness = more often (about every 5 s at 100, every 30 s at 10)
         float w = weirdness / 100.0F;
         long gap = (long)((5000.0F + 25000.0F * (1.0F - w)) * (0.6F + RNG.nextFloat() * 0.8F));
         nextEventAt = now + gap;
      }
      // Now and then a few rainbow motes drift around you anyway
      if (RNG.nextFloat() < 0.15F * weirdness / 100.0F) ambientMote(mc);
   }

   private static void startEvent(MinecraftClient mc, int kind) {
      event = kind;
      eventStart = System.currentTimeMillis();
      eventSign = RNG.nextBoolean() ? 1.0F : -1.0F;
      switch (kind) {
         case HALLUCINATION -> spawnHallucination(mc);
         case SOUND -> weirdSound(mc);
         case BURST -> burst(mc);
         default -> {
         }
      }
   }

   private static final SoundEvent[] SOUNDS = {SoundEvents.ENTITY_CAT_AMBIENT, SoundEvents.ENTITY_GHAST_AMBIENT, SoundEvents.ENTITY_VILLAGER_AMBIENT,
      SoundEvents.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundEvents.ENTITY_FROG_AMBIENT, SoundEvents.ENTITY_PARROT_AMBIENT,
      SoundEvents.ENTITY_PLAYER_LEVELUP, SoundEvents.ENTITY_ENDERMAN_AMBIENT, SoundEvents.ENTITY_AXOLOTL_IDLE_AIR, SoundEvents.ENTITY_DOLPHIN_AMBIENT};

   private static void weirdSound(MinecraftClient mc) {
      SoundEvent s = SOUNDS[RNG.nextInt(SOUNDS.length)];
      // Way too high or way too low
      float pitch = RNG.nextBoolean() ? 0.5F + RNG.nextFloat() * 0.2F : 1.7F + RNG.nextFloat() * 0.3F;
      mc.getSoundManager().play(PositionedSoundInstance.ui(s, pitch, 0.35F));
   }

   private static void burst(MinecraftClient mc) {
      ClientWorld w = mc.world;
      Vec3d p = mc.player.getEntityPos();
      for (int i = 0; i < 46; i++) {
         double a = RNG.nextDouble() * Math.PI * 2.0, r = 0.6 + RNG.nextDouble() * 2.2, y = p.y + 0.2 + RNG.nextDouble() * 2.4;
         double x = p.x + Math.cos(a) * r, z = p.z + Math.sin(a) * r;
         switch (i % 5) {
            case 0 -> w.addParticleClient(ParticleTypes.NOTE, x, y, z, RNG.nextDouble(), 0.0, 0.0);
            case 1 -> w.addParticleClient(ParticleTypes.HEART, x, y, z, 0.0, 0.05, 0.0);
            case 2 -> w.addParticleClient(ParticleTypes.END_ROD, x, y, z, (RNG.nextDouble() - 0.5) * 0.1, 0.05, (RNG.nextDouble() - 0.5) * 0.1);
            default -> w.addParticleClient(new DustParticleEffect(hue(RNG.nextFloat()), 1.6F), x, y, z, 0.0, 0.05, 0.0);
         }
      }
   }

   private static void ambientMote(MinecraftClient mc) {
      Vec3d p = mc.player.getEntityPos();
      double a = RNG.nextDouble() * Math.PI * 2.0, r = 1.5 + RNG.nextDouble() * 3.0;
      mc.world.addParticleClient(new DustParticleEffect(hue(RNG.nextFloat()), 1.2F), p.x + Math.cos(a) * r, p.y + 0.5 + RNG.nextDouble() * 2.0,
         p.z + Math.sin(a) * r, 0.0, 0.02, 0.0);
   }

   // ---- hallucinations: client-only mobs drifting past (never added to the world) ----

   private record Halluc(Entity entity, Vec3d from, Vec3d to, long start, float seconds, float scale, float spin, float bob) {
   }

   private static final List<Halluc> HALLUCS = new ArrayList<>();
   @SuppressWarnings("rawtypes")
   private static final EntityType[] MOBS = {EntityType.PIG, EntityType.CHICKEN, EntityType.SHEEP, EntityType.CAT, EntityType.AXOLOTL, EntityType.FROG,
      EntityType.FOX, EntityType.BEE, EntityType.PARROT, EntityType.COW, EntityType.ALLAY, EntityType.SQUID, EntityType.DOLPHIN, EntityType.RABBIT};

   private static void spawnHallucination(MinecraftClient mc) {
      try {
         Entity e = MOBS[RNG.nextInt(MOBS.length)].create(mc.world, SpawnReason.LOAD);
         if (e == null) return;
         // Sheep are always jeb_ (rainbow)
         if (e.getType() == EntityType.SHEEP || RNG.nextFloat() < 0.15F) e.setCustomName(Text.literal("jeb_"));
         Vec3d eye = mc.player.getEyePos(), look = mc.player.getRotationVec(1.0F);
         Vec3d side = new Vec3d(-look.z, 0.0, look.x).normalize();
         double dist = 5.0 + RNG.nextDouble() * 4.0;
         Vec3d mid = eye.add(look.x * dist, look.y * dist * 0.3 - 0.4, look.z * dist);
         double span = 5.0 + RNG.nextDouble() * 3.0;
         Vec3d from = mid.add(side.multiply(-span * eventSign)).add(0.0, RNG.nextDouble() * 2.0 - 0.5, 0.0);
         Vec3d to = mid.add(side.multiply(span * eventSign)).add(0.0, RNG.nextDouble() * 2.5 - 0.5, 0.0);
         float scale = RNG.nextFloat() < 0.4F ? 2.0F + RNG.nextFloat() * 1.5F : 0.7F + RNG.nextFloat() * 0.8F;
         HALLUCS.add(new Halluc(e, from, to, System.currentTimeMillis(), 5.5F + RNG.nextFloat() * 2.5F, scale, (RNG.nextFloat() - 0.5F) * 300.0F, RNG.nextFloat() * 6.0F));
         if (HALLUCS.size() > 4) HALLUCS.remove(0);
      } catch (Throwable ignored) {
      }
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void renderHallucinations(WorldRenderContext ctx, MinecraftClient mc) {
      if (HALLUCS.isEmpty()) return;
      long now = System.currentTimeMillis();
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      MatrixStack m = ctx.matrices();
      HALLUCS.removeIf(h -> {
         float t = (now - h.start()) / 1000.0F;
         if (t > h.seconds() && mc.world != null) {
            // Pop!
            Vec3d at = h.to();
            for (int i = 0; i < 18; i++) {
               mc.world.addParticleClient(new DustParticleEffect(hue(RNG.nextFloat()), 1.8F), at.x + RNG.nextGaussian() * 0.4, at.y + 0.5 + RNG.nextGaussian() * 0.4,
                  at.z + RNG.nextGaussian() * 0.4, 0.0, 0.0, 0.0);
            }
            return true;
         }
         return false;
      });
      for (Halluc h : HALLUCS) {
         float t = (now - h.start()) / 1000.0F;
         float u = smooth(t / h.seconds());
         Vec3d pos = h.from().lerp(h.to(), u).add(0.0, Math.sin(t * 2.2F + h.bob()) * 0.4, 0.0);
         try {
            Entity e = h.entity();
            e.setPosition(pos);
            EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(e);
            EntityRenderState st = r.createRenderState();
            r.updateRenderState(e, st, 1.0F);
            st.light = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(pos.add(0.0, 0.5, 0.0)));
            st.displayName = null;
            st.shadowPieces.clear();
            st.age = t * 20.0F;
            if (st instanceof LivingEntityRenderState ls) {
               ls.bodyYaw = h.spin() * t;
               ls.relativeHeadYaw = (float)Math.sin(t * 3.0F) * 40.0F;
               ls.limbSwingAnimationProgress = t * 14.0F;
               ls.limbSwingAmplitude = 1.0F;
               ls.deathTime = 0.0F;
            }
            float pop = Math.min(1.0F, t / 0.4F) * Math.min(1.0F, (h.seconds() - t) / 0.4F);
            float s = h.scale() * Math.max(0.01F, pop) * (1.0F + 0.15F * (float)Math.sin(t * 5.0F));
            m.push();
            m.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float)Math.sin(t * 1.7F) * 25.0F));
            m.scale(s, s, s);
            mc.getEntityRenderDispatcher().render(st, ctx.worldState().cameraRenderState, 0.0, 0.0, 0.0, m, ctx.commandQueue());
            m.pop();
         } catch (Throwable ignored) {
         }
      }
   }

   // ---- the view ----

   /** Sway, roll, tilt and stretch the view (called where vanilla tilts it when you're hurt), plus the events. */
   public static void wobble(MatrixStack m) {
      if (!tripping()) return;
      float s = wobble / 100.0F, t = time();
      float roll = ((float)Math.sin(t * 0.9) * 14.0F + (float)Math.sin(t * 2.3) * 5.0F + (float)Math.sin(t * 0.31) * 8.0F) * s;
      float pitch = ((float)Math.sin(t * 0.7 + 1.0) * 6.0F + (float)Math.sin(t * 1.9) * 2.0F) * s;
      float yaw = ((float)Math.cos(t * 0.8) * 6.0F + (float)Math.sin(t * 2.7 + 2.0) * 2.0F) * s;
      float bx = 1.0F + ((float)Math.sin(t * 1.3) * 0.16F + (float)Math.sin(t * 3.1) * 0.05F) * s;
      float by = 1.0F + ((float)Math.cos(t * 1.1) * 0.16F + (float)Math.cos(t * 2.6 + 1.0) * 0.05F) * s;
      // Events
      float br = progress(BARREL_ROLL);
      if (br >= 0.0F) roll += 360.0F * smooth(br) * eventSign;
      roll += 180.0F * env(UPSIDE_DOWN) * eventSign;
      float tilt = env(TILT);
      roll += 28.0F * tilt * eventSign;
      pitch += 12.0F * tilt;
      float st = env(STRETCH);
      if (st > 0.0F) {
         float w = (float)Math.sin(t * 9.0F);
         bx *= 1.0F + 0.55F * st * w;
         by *= 1.0F - 0.32F * st * w;
      }
      m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
      m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
      // The picture drifts around a little too
      m.translate((float)Math.sin(t * 0.6) * 0.04F * s, (float)Math.cos(t * 0.5) * 0.03F * s, 0.0F);
      m.scale(bx, by, 1.0F);
   }

   /** FOV multiplier: breathes in and out; the fisheye event blows it way up. */
   public static float fovScale() {
      if (!tripping()) return 1.0F;
      float s = fovPulse / 100.0F, t = time();
      float f = 1.0F + ((float)Math.sin(t * 0.8) * 0.22F + (float)Math.sin(t * 2.1) * 0.05F) * s;
      return f * (1.0F + 0.75F * env(FISHEYE));
   }

   /** Rainbow strips, glowing edges, a hue-cycling color wash, strobes and tunnel vision over the screen (under the hotbar). */
   public static void renderOverlay(DrawContext c) {
      if (!tripping()) return;
      int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
      float t = time();
      if (rainbow > 0) {
         float s = rainbow / 100.0F;
         int n = 48;
         for (int k = 0; k < n; k++) {
            int x0 = k * w / n, x1 = (k + 1) * w / n;
            float u = k / (float)n;
            float wave = (float)Math.sin(u * 6.0 + t * 1.7) * 0.12F;
            float base = u * 1.4F + t * 0.22F;
            int al = (int)(255.0F * s * (0.15F + 0.09F * (float)Math.sin(u * 9.0 + t * 2.3)));
            c.fillGradient(x0, 0, x1, h, al << 24 | hue(base + wave), al << 24 | hue(base + 0.45F - wave));
         }
         int edge = Math.max(1, Math.round(h * 0.24F * s * (0.75F + 0.25F * (float)Math.sin(t * 2.0))));
         int ea = (int)(210.0F * s);
         c.fillGradient(0, 0, w, edge, ea << 24 | hue(t * 0.4F), hue(t * 0.4F));
         c.fillGradient(0, h - edge, w, h, hue(t * 0.4F + 0.5F), ea << 24 | hue(t * 0.4F + 0.5F));
      }
      if (colorShift > 0) {
         float s = colorShift / 100.0F;
         int al = (int)(255.0F * s * (0.22F + 0.12F * (float)Math.sin(t * 1.3)));
         c.fill(0, 0, w, h, al << 24 | hue(t * 0.15F));
      }
      float strobe = env(STROBE);
      if (strobe > 0.0F) {
         long ms = System.currentTimeMillis();
         c.fill(0, 0, w, h, (int)(120.0F * strobe) << 24 | hue((ms / 90L) * 0.17F));
      }
      float tunnel = env(TUNNEL);
      if (tunnel > 0.0F) {
         // Rainbow walls closing in from all four sides
         int n = 24;
         int depthX = Math.round(w * 0.32F * tunnel), depthY = Math.round(h * 0.32F * tunnel);
         for (int i = 0; i < n; i++) {
            float k = 1.0F - i / (float)n;
            int col = (int)(235.0F * k * k * tunnel) << 24 | hue(t * 0.5F + i * 0.03F);
            int dx = depthX * i / n, dx1 = depthX * (i + 1) / n, dy = depthY * i / n, dy1 = depthY * (i + 1) / n;
            c.fill(dx, dy, dx1, h - dy, col);
            c.fill(w - dx1, dy, w - dx, h - dy, col);
            c.fill(dx1, dy, w - dx1, dy1, col);
            c.fill(dx1, h - dy1, w - dx1, h - dy, col);
         }
      }
   }

   // ---- world colors ----

   /** The lightmap's sky light color: drifts through the rainbow, flashing during a strobe. */
   public static Vector3fc skyLight(Vector3fc vanilla) {
      if (!tripping() || worldColors <= 0) return vanilla;
      float k = worldColors / 100.0F, t = time();
      float h = t * 0.07F;
      if (env(STROBE) > 0.0F) h = (System.currentTimeMillis() / 90L) * 0.17F;
      int c = hsv(h, 0.9F, 1.0F);
      float lum = Math.max(vanilla.x(), Math.max(vanilla.y(), vanilla.z()));
      float r = (c >> 16 & 255) / 255.0F * lum * 1.15F, g = (c >> 8 & 255) / 255.0F * lum * 1.15F, b = (c & 255) / 255.0F * lum * 1.15F;
      return new Vector3f(MathHelper.lerp(k, vanilla.x(), r), MathHelper.lerp(k, vanilla.y(), g), MathHelper.lerp(k, vanilla.z(), b));
   }

   /** The lightmap's ambient color: the opposite hue, so caves and shadows glow in another color. */
   public static Vector3fc ambientColor(Vector3fc vanilla) {
      if (!tripping() || worldColors <= 0) return vanilla;
      int c = hsv(time() * 0.07F + 0.5F, 0.9F, 1.0F);
      return new Vector3f((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F);
   }

   /** True while the lightmap colors shift every frame (it has to be rebuilt each tick). */
   public static boolean tintsLightmap() {
      return tripping() && worldColors > 0;
   }

   /** How much of the ambient color mixes in (0 normally in the overworld). */
   public static float ambientFactor(float vanilla) {
      if (!tripping() || worldColors <= 0) return vanilla;
      return Math.max(vanilla, 0.22F * worldColors / 100.0F);
   }

   /** Fog fades through the rainbow too. */
   public static Vector4f fogColor(Vector4f vanilla) {
      if (!tripping() || worldColors <= 0) return null;
      int c = hsv(time() * 0.07F + 0.15F, 0.75F, 1.0F);
      float k = 0.65F * worldColors / 100.0F;
      return new Vector4f(MathHelper.lerp(k, vanilla.x, (c >> 16 & 255) / 255.0F), MathHelper.lerp(k, vanilla.y, (c >> 8 & 255) / 255.0F),
         MathHelper.lerp(k, vanilla.z, (c & 255) / 255.0F), vanilla.w);
   }

   // ---- rainbow land (grass, leaves, water), baked into chunks ----

   private static boolean terrainOn;

   public static boolean terrainActive() {
      return terrainOn;
   }

   /** 0 = grass, 1 = foliage, 2 = water; the rainbow color at this block, or -1 when off. */
   public static int terrainColor(int kind, BlockPos pos) {
      if (!terrainOn) return -1;
      float h = pos.getX() * 0.045F + pos.getZ() * 0.03F + pos.getY() * 0.02F;
      return switch (kind) {
         case 1 -> hsv(h + 0.33F, 0.7F, 0.9F);
         case 2 -> hsv(h + 0.5F, 0.8F, 1.0F);
         default -> hsv(h, 0.65F, 0.95F);
      };
   }

   private static void updateTerrainKey(MinecraftClient mc) {
      boolean want = enabled && trippy && rainbowTerrain;
      if (want == terrainOn) return;
      terrainOn = want;
      if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();
   }

   // ---- config ----

   private static int pInt(Properties p, String key, int def) {
      try {
         return Integer.parseInt(p.getProperty(key, String.valueOf(def)).trim());
      } catch (Exception e) {
         return def;
      }
   }

   /** Call after FlowerField / CustomSky load: older configs had these spread over World Environment and their own modules. */
   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("drugs", "false"));
      int t = pInt(p, "drugsTheme", 0);
      // Only the sunflower theme is left; the old ones (rain, autumn, winter, ...) turn off
      theme = t == 1 ? 1 : 0;
      rate = MathHelper.clamp(pInt(p, "drugsRate", 30), 1, 100);
      radius = MathHelper.clamp(pInt(p, "drugsRadius", 14), 6, 40);
      trippy = Boolean.parseBoolean(p.getProperty("drugsTrippy", "true"));
      wobble = MathHelper.clamp(pInt(p, "drugsWobble2", 80), 0, 100);
      fovPulse = MathHelper.clamp(pInt(p, "drugsFov2", 50), 0, 100);
      rainbow = MathHelper.clamp(pInt(p, "drugsRainbow", 40), 0, 100);
      colorShift = MathHelper.clamp(pInt(p, "drugsColorShift", 30), 0, 100);
      worldColors = MathHelper.clamp(pInt(p, "drugsWorldColors", 70), 0, 100);
      rainbowTerrain = Boolean.parseBoolean(p.getProperty("drugsRainbowLand", "true"));
      weirdness = MathHelper.clamp(pInt(p, "drugsWeirdness", 60), 0, 100);
      hallucinations = Boolean.parseBoolean(p.getProperty("drugsHallucinations", "true"));
      speed = MathHelper.clamp(pInt(p, "drugsSpeed", 100), 10, 200);
      if (!p.containsKey("drugs")) {
         // World Environment type 7 (Sunflower Field) moved here.
         if (VoidCyanClient.worldEnvType == 7) {
            enabled = VoidCyanClient.isWorldEnvEnabled;
            theme = 1;
            VoidCyanClient.worldEnvType = 1;
            VoidCyanClient.isWorldEnvEnabled = false;
         } else if (VoidCyanClient.worldEnvType >= 6) {
            VoidCyanClient.worldEnvType = 1;
         }
         if (FlowerField.enabled) enabled = true;
      }
   }

   public static void save(Properties p) {
      p.setProperty("drugs", String.valueOf(enabled));
      p.setProperty("drugsTheme", String.valueOf(theme));
      p.setProperty("drugsRate", String.valueOf(rate));
      p.setProperty("drugsRadius", String.valueOf(radius));
      p.setProperty("drugsTrippy", String.valueOf(trippy));
      p.setProperty("drugsWobble2", String.valueOf(wobble));
      p.setProperty("drugsFov2", String.valueOf(fovPulse));
      p.setProperty("drugsRainbow", String.valueOf(rainbow));
      p.setProperty("drugsColorShift", String.valueOf(colorShift));
      p.setProperty("drugsWorldColors", String.valueOf(worldColors));
      p.setProperty("drugsRainbowLand", String.valueOf(rainbowTerrain));
      p.setProperty("drugsWeirdness", String.valueOf(weirdness));
      p.setProperty("drugsHallucinations", String.valueOf(hallucinations));
      p.setProperty("drugsSpeed", String.valueOf(speed));
   }
}
