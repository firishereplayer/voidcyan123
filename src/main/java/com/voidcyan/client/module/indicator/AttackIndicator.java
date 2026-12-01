package com.voidcyan.client.module.indicator;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import java.awt.Color;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Attack Indicator: a glowing marker on the entity you're fighting. It locks on (fades, shrinks and spins into place),
 * glides over when you switch targets, pops and flashes when your target takes a hit, and fades out after you lose it.
 * Everything is drawn emissive (always bright, no shading) with soft glow, and only on targets you can see.
 */
public class AttackIndicator {
   public static final Identifier LEGACY = Identifier.of("voidcyan", "textures/target_render/legacy.png");
   private static final Identifier SCIFI = Identifier.of("voidcyan", "textures/target_render/scifi.png");
   private static final Identifier SIMPLE = Identifier.of("voidcyan", "textures/target_render/simple.png");
   private static final Identifier BO = Identifier.of("voidcyan", "textures/target_render/bo.png");
   private static final Identifier MARKER = Identifier.of("voidcyan", "textures/target_render/marker.png");
   private static final Identifier SKULL = Identifier.of("voidcyan", "textures/target_render/skull.png");
   public static final Identifier AMOGUS = Identifier.of("voidcyan", "textures/target_render/amongus.png");
   private static final Identifier VEGAS = Identifier.of("voidcyan", "textures/target_render/vegas.png");
   private static final Identifier JEKA = Identifier.of("voidcyan", "textures/target_render/jeka.png");
   private static final int LIGHT = 15728880;
   /** The flash color a hit mixes in. */
   private static final Color HIT = new Color(255, 64, 64);

   // ---- targeting ----
   private static Entity lastTargetEntity = null;
   private static long lastTargetUpdateTime = 0L;

   // ---- animation ----
   /** What's drawn: the target, or the last one while it fades out. */
   private static Entity shown;
   /** 0..1: fades and locks on when a target is found, back to 0 when it's lost. */
   private static float appear;
   /** 1 right after the target takes a hit, then fades. */
   private static float hitPulse;
   private static int prevHurt;
   /** Switching targets: the marker glides from slideFrom (0..1). */
   private static Vec3d slideFrom;
   private static float slide = 1.0F;
   private static long lastFrameNs;
   /** Seconds (real time; world time loses precision on servers). */
   private static float time;
   private static float roll;
   private static float plusRoll;

   // =====================================================================================
   // Colors
   // =====================================================================================

   public static Color getColor(float position) {
      Color base = baseColor(position);
      return hitPulse > 0.0F ? mix(base, HIT, hitPulse * 0.85F) : base;
   }

   private static Color baseColor(float position) {
      String mode = VoidCyanClient.targetIndicatorColorMode;
      if (mode == null) mode = "RAINBOW";
      switch (mode.toUpperCase()) {
         case "1 COLOR", "ONE COLOR" -> {
            int c = VoidCyanClient.targetIndicatorColor1;
            return new Color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF);
         }
         case "2 COLORS", "TWO COLORS" -> {
            position %= 1.0F;
            if (position < 0.0F) position += 1.0F;
            float t = (float)(Math.sin(position * Math.PI * 2.0) * 0.5 + 0.5);
            int c1 = VoidCyanClient.targetIndicatorColor1;
            int c2 = VoidCyanClient.targetIndicatorColor2;
            return OklabUtils.interpolate(new Color(c1 >> 16 & 0xFF, c1 >> 8 & 0xFF, c1 & 0xFF), new Color(c2 >> 16 & 0xFF, c2 >> 8 & 0xFF, c2 & 0xFF), t);
         }
         case "HEALTH" -> {
            // Green at full health, through yellow, to red when nearly dead
            float hp = 1.0F;
            if (shown instanceof LivingEntity le && le.getMaxHealth() > 0.0F) hp = MathHelper.clamp(le.getHealth() / le.getMaxHealth(), 0.0F, 1.0F);
            return Color.getHSBColor(0.33F * hp, 0.85F, 1.0F);
         }
         default -> {
            position %= 1.0F;
            if (position < 0.0F) position += 1.0F;
            return Color.getHSBColor(position, 0.85F, 1.0F);
         }
      }
   }

   public static Color injectAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), MathHelper.clamp(alpha, 0, 255));
   }

   private static Color mix(Color a, Color b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return new Color((int)(a.getRed() + (b.getRed() - a.getRed()) * t), (int)(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
         (int)(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
   }

   private static int argb(Color c, float a) {
      return (int)(MathHelper.clamp(a, 0.0F, 1.0F) * 255.0F) << 24 | c.getRGB() & 0xFFFFFF;
   }

   public static Identifier getTargetRenderTexture() {
      if (VoidCyanClient.attackIndicatorLegacyTexture == null) return LEGACY;
      return switch (VoidCyanClient.attackIndicatorLegacyTexture.toUpperCase()) {
         case "MARKER" -> MARKER;
         case "BO", "RETICLE" -> BO;
         case "SIMPLE" -> SIMPLE;
         case "SCIFI", "TECH" -> SCIFI;
         case "JEKA", "START", "STAR", "BADGE" -> JEKA;
         case "AMONGUS" -> AMOGUS;
         case "SKULL" -> SKULL;
         case "VEGAS", "WEIRD", "NEON" -> VEGAS;
         default -> LEGACY;
      };
   }

   // =====================================================================================
   // Targeting (what you're looking at, within reach, and visible)
   // =====================================================================================

   private static boolean updateOrKeepTarget() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || !VoidCyanClient.attackIndicatorEnabled) return false;
      long currentTime = System.currentTimeMillis();
      double maxReach = VoidCyanClient.targetIndicatorMaxReach;
      if (VoidCyanClient.targetIndicatorHitReachOnly) maxReach = client.player.isCreative() ? 4.5 : 3.0;

      Entity currentTarget = getTargetedEntity(client, maxReach);
      if (VoidCyanClient.attackIndicatorOnlyPlayers && !(currentTarget instanceof PlayerEntity)) currentTarget = null;
      // Skip only holograms/floating text; NPC bots (often removed from the tab list after spawning) stay targetable
      if (currentTarget instanceof net.minecraft.entity.decoration.ArmorStandEntity || currentTarget instanceof net.minecraft.entity.decoration.DisplayEntity) {
         currentTarget = null;
      }

      if (currentTarget != null && client.player.canSee(currentTarget) && !currentTarget.isInvisibleTo(client.player)) {
         lastTargetEntity = currentTarget;
         lastTargetUpdateTime = currentTime;
      } else if (!VoidCyanClient.attackIndicatorAlwaysActive) {
         lastTargetEntity = null;
         return false;
      }

      if (lastTargetEntity != null) {
         if (currentTime - lastTargetUpdateTime > (long)(VoidCyanClient.attackIndicatorLiveTime * 1000.0F) || lastTargetEntity.isRemoved()) {
            lastTargetEntity = null;
            return false;
         }
         if (!client.player.canSee(lastTargetEntity) || lastTargetEntity.isInvisibleTo(client.player)) return false;
         if (VoidCyanClient.attackIndicatorOnlyPlayers && !(lastTargetEntity instanceof PlayerEntity)) {
            lastTargetEntity = null;
            return false;
         }
      }
      return lastTargetEntity != null;
   }

   private static Entity getTargetedEntity(MinecraftClient client, double maxDistance) {
      Entity cameraEntity = client.getCameraEntity();
      if (cameraEntity == null || client.world == null) return null;
      Vec3d start = cameraEntity.getCameraPosVec(1.0F);
      Vec3d rot = cameraEntity.getRotationVec(1.0F);
      Vec3d end = start.add(rot.x * maxDistance, rot.y * maxDistance, rot.z * maxDistance);
      Box box = cameraEntity.getBoundingBox().stretch(rot.multiply(maxDistance)).expand(1.0, 1.0, 1.0);
      Entity closestEntity = null;
      double closestDist = maxDistance * maxDistance;
      for (Entity entity : client.world.getOtherEntities(cameraEntity, box, e -> {
         if (e.isSpectator()) return false;
         if (e instanceof EndCrystalEntity || e instanceof TntEntity) return true;
         return VoidCyanClient.attackIndicatorAllowNonLiving || e instanceof LivingEntity;
      })) {
         Optional<Vec3d> optional = entity.getBoundingBox().expand(0.3).raycast(start, end);
         if (optional.isPresent()) {
            double dist = start.squaredDistanceTo(optional.get());
            if (dist < closestDist) {
               closestEntity = entity;
               closestDist = dist;
            }
         }
      }
      return closestEntity;
   }

   // =====================================================================================
   // Frame: animation state, then the style
   // =====================================================================================

   public static void renderTarget(WorldRenderContext context) {
      MinecraftClient mc = MinecraftClient.getInstance();
      MatrixStack matrices = context.matrices();
      VertexConsumerProvider consumers = context.consumers();
      long now = System.nanoTime();
      float dt = lastFrameNs == 0L ? 0.0F : Math.min(0.1F, (now - lastFrameNs) / 1.0E9F);
      lastFrameNs = now;
      time = (float)(now / 1_000_000L % 3_600_000L) / 1000.0F;
      float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
      boolean smooth = VoidCyanClient.attackIndicatorSmooth;

      Entity target = updateOrKeepTarget() ? lastTargetEntity : null;
      if (target != null) {
         if (target != shown) {
            if (shown != null && !shown.isRemoved() && appear > 0.2F && smooth) {
               // Another target while one is shown: glide over instead of starting again
               slideFrom = feet(shown, tickDelta);
               slide = 0.0F;
            } else {
               appear = 0.0F;
               slide = 1.0F;
            }
            shown = target;
            prevHurt = target instanceof LivingEntity le ? le.hurtTime : 0;
         }
         appear = smooth ? Math.min(1.0F, appear + dt / 0.22F) : 1.0F;
      } else {
         appear = smooth ? Math.max(0.0F, appear - dt / 0.3F) : 0.0F;
      }
      if (shown == null || appear <= 0.0F || shown.isRemoved() || mc.world == null) {
         if (appear <= 0.0F || shown != null && shown.isRemoved()) shown = null;
         return;
      }

      if (shown instanceof LivingEntity le) {
         if (le.hurtTime > prevHurt && VoidCyanClient.attackIndicatorHitFlash) hitPulse = 1.0F;
         prevHurt = le.hurtTime;
      }
      hitPulse = Math.max(0.0F, hitPulse - dt / 0.35F);
      slide = Math.min(1.0F, slide + dt / 0.22F);
      roll = (roll + dt * 90.0F * VoidCyanClient.attackIndicatorLegacyRollSpeed / 100.0F) % 360.0F;
      if (VoidCyanClient.targetIndicatorSpinning) plusRoll = (plusRoll + dt * 180.0F * VoidCyanClient.targetIndicatorSpinSpeed) % 360.0F;
      if (matrices == null || consumers == null) return;

      Camera cam = mc.gameRenderer.getCamera();
      String style = VoidCyanClient.attackIndicatorStyle == null ? "CLASSIC" : VoidCyanClient.attackIndicatorStyle.toUpperCase();
      switch (style) {
         case "SOUL", "ORBS", "ORB" -> drawOrbFamily(matrices, consumers, cam, tickDelta);
         case "SPIRAL" -> drawSpiral(matrices, consumers, cam, tickDelta);
         case "TOPKA", "LINES", "SCANNER", "HOLOGRAM" -> drawHologram(matrices, consumers, cam, tickDelta);
         case "PLUS" -> drawPlus(matrices, consumers, cam, tickDelta);
         case "LOCKON", "LOCK-ON", "BRACKETS" -> drawLockOn(matrices, consumers, cam, tickDelta);
         case "HELIX" -> drawHelix(matrices, consumers, cam, tickDelta);
         case "ATOM" -> drawAtom(matrices, consumers, cam, tickDelta);
         case "SIGIL" -> drawSigil(matrices, consumers, cam, tickDelta);
         case "CROWN" -> drawCrown(matrices, consumers, cam, tickDelta);
         case "CAGE" -> drawCage(matrices, consumers, cam, tickDelta);
         case "VORTEX" -> drawVortex(matrices, consumers, cam, tickDelta);
         case "PULSE" -> drawPulse(matrices, consumers, cam, tickDelta);
         case "SCOPE" -> drawScope(matrices, consumers, cam, tickDelta);
         default -> drawClassic(matrices, consumers, cam, tickDelta);
      }
   }

   // ---- animation helpers ----

   private static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private static float fade() {
      float a = MathHelper.clamp(appear, 0.0F, 1.0F);
      return a * a * (3.0F - 2.0F * a);
   }

   private static float alpha() {
      return MathHelper.clamp(VoidCyanClient.targetIndicatorOpacity, 0.0F, 1.0F) * fade();
   }

   /** Size multiplier: starts a bit bigger and settles when locking on; a hit makes it jump. */
   private static float pop() {
      return (1.0F + 0.35F * (1.0F - ease(appear))) * (1.0F + 0.22F * hitPulse * hitPulse);
   }

   /** Where the target's feet are drawn (gliding over from the last target). */
   private static Vec3d feet(Entity e, float td) {
      Vec3d p = e.getLerpedPos(td);
      if (slide < 1.0F && slideFrom != null) p = slideFrom.lerp(p, ease(slide));
      return p;
   }

   // Vertical offset from the entity's centre for the chosen marker position (Above / Middle / Under)
   private static double markerYOffset(Entity e) {
      String p = VoidCyanClient.targetIndicatorPosition;
      if ("ABOVE".equalsIgnoreCase(p)) return e.getHeight() / 2.0 + 0.45;
      if ("UNDER".equalsIgnoreCase(p)) return -e.getHeight() / 2.0 + 0.1;
      return 0.0;
   }

   /** The marker point relative to the camera. */
   private static Vec3d centerRel(Entity e, float td, Camera cam) {
      return feet(e, td).add(0.0, e.getHeight() / 2.0 + markerYOffset(e), 0.0).subtract(cam.getCameraPos());
   }

   /** A flat marker is moved toward the camera to the front of the target, so its body doesn't cut through it: {x, y, z, scale}. */
   private static float[] towardCamera(Vec3d rel, Entity t) {
      double dist = rel.length();
      if (dist < 0.001) return new float[]{(float)rel.x, (float)rel.y, (float)rel.z, 1.0F};
      float offset = (float)Math.min(t.getWidth() / 2.0F + 0.15F, Math.max(0.01, dist - 0.2));
      return new float[]{(float)(rel.x - rel.x / dist * offset), (float)(rel.y - rel.y / dist * offset), (float)(rel.z - rel.z / dist * offset),
         (float)((dist - offset) / dist)};
   }

   // ---- drawing helpers ----

   /** Emissive (always bright, no shading) and see-through. */
   private static RenderLayer core() {
      return RenderLayers.eyes(CosmeticTextures.white());
   }

   private static RenderLayer soft() {
      return RenderLayers.eyes(CosmeticTextures.glow());
   }

   private static void v(VertexConsumer vc, Entry e, float x, float y, float z, int argb, float u, float w) {
      // The matrix math by hand and one bulk vertex call: this runs for every vertex of every indicator, every frame
      org.joml.Matrix4f m = e.getPositionMatrix();
      org.joml.Matrix3f n = e.getNormalMatrix();
      float nx = n.m10(), ny = n.m11(), nz = n.m12();
      float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (len > 0.0F) {
         nx /= len;
         ny /= len;
         nz /= len;
      }
      vc.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
         argb, u, w, OverlayTexture.DEFAULT_UV, LIGHT, nx, ny, nz);
   }

   /** A quad seen from both sides. */
   private static void quad(VertexConsumer vc, Entry e, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
      float dx, float dy, float dz, int ca, int cb, int cc, int cd) {
      v(vc, e, ax, ay, az, ca, 0.0F, 1.0F);
      v(vc, e, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, e, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, e, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, e, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, e, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, e, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, e, ax, ay, az, ca, 0.0F, 1.0F);
   }

   /** Rectangle in the local XY plane, corners colored bottom-left, bottom-right, top-right, top-left. */
   private static void rect(VertexConsumer vc, Entry e, float x0, float y0, float x1, float y1, int c0, int c1, int c2, int c3) {
      quad(vc, e, x0, y0, 0.0F, x1, y0, 0.0F, x1, y1, 0.0F, x0, y1, 0.0F, c0, c1, c2, c3);
   }

   /** A soft round glow facing the camera at a camera-relative point. */
   private static void glowAt(VertexConsumerProvider vcp, Camera cam, float x, float y, float z, float size, int argb) {
      if (!VoidCyanClient.attackIndicatorGlow || argb >>> 24 == 0) return;
      MatrixStack s = new MatrixStack();
      s.translate(x, y, z);
      s.multiply(cam.getRotation());
      rect(vcp.getBuffer(soft()), s.peek(), -size, -size, size, size, argb, argb, argb, argb);
   }

   /** Ring in the local XZ plane with a color sweep; glow adds a soft wide band around it. */
   private static void ring(VertexConsumerProvider vcp, Entry e, float r, float band, int segs, float shift, float a, boolean glow) {
      VertexConsumer vc = vcp.getBuffer(core());
      for (int s = 0; s < segs; s++) {
         float a1 = (float)(s * Math.PI * 2.0 / segs), a2 = (float)((s + 1) * Math.PI * 2.0 / segs);
         float c1 = MathHelper.cos(a1), s1 = MathHelper.sin(a1), c2 = MathHelper.cos(a2), s2 = MathHelper.sin(a2);
         int k1 = argb(getColor(s / (float)segs + shift), a), k2 = argb(getColor((s + 1) / (float)segs + shift), a);
         float in = r - band / 2.0F, out = r + band / 2.0F;
         quad(vc, e, c1 * in, 0.0F, s1 * in, c2 * in, 0.0F, s2 * in, c2 * out, 0.0F, s2 * out, c1 * out, 0.0F, s1 * out, k1, k2, k2, k1);
         if (glow && VoidCyanClient.attackIndicatorGlow) {
            // Soft halo: from the ring's middle out to clear on both sides
            int g1 = argb(getColor(s / (float)segs + shift), a * 0.35F), g2 = argb(getColor((s + 1) / (float)segs + shift), a * 0.35F);
            int z1 = g1 & 0xFFFFFF, z2 = g2 & 0xFFFFFF;
            float gin = r - band * 2.5F, gout = r + band * 2.5F;
            quad(vc, e, c1 * r, 0.0F, s1 * r, c2 * r, 0.0F, s2 * r, c2 * gout, 0.0F, s2 * gout, c1 * gout, 0.0F, s1 * gout, g1, g2, z2, z1);
            quad(vc, e, c1 * gin, 0.0F, s1 * gin, c2 * gin, 0.0F, s2 * gin, c2 * r, 0.0F, s2 * r, c1 * r, 0.0F, s1 * r, z1, z2, g2, g1);
         }
      }
   }

   /** A straight line in the local XZ plane. */
   private static void lineXZ(VertexConsumer vc, Entry e, float x1, float z1, float x2, float z2, float w, int c1, int c2) {
      float dx = x2 - x1, dz = z2 - z1, len = MathHelper.sqrt(dx * dx + dz * dz);
      if (len < 1.0E-5F) return;
      float nx = -dz / len * w / 2.0F, nz = dx / len * w / 2.0F;
      quad(vc, e, x1 - nx, 0.0F, z1 - nz, x2 - nx, 0.0F, z2 - nz, x2 + nx, 0.0F, z2 + nz, x1 + nx, 0.0F, z1 + nz, c1, c2, c2, c1);
   }

   /** Camera-relative position of the current matrix origin. */
   private static Vector3f here(MatrixStack m) {
      return m.peek().getPositionMatrix().transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
   }

   // =====================================================================================
   // Styles
   // =====================================================================================

   /** Classic: the textured marker, glowing, rolling, colors sweeping around it. */
   private static void drawClassic(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      float[] o = towardCamera(centerRel(t, td, cam), t);
      float half = VoidCyanClient.attackIndicatorLegacyScale / 100.0F * VoidCyanClient.targetIndicatorLineLength * pop();
      float a = alpha();
      float sweep = time * 20.0F % 72.0F / 72.0F;
      Color c0 = getColor(wave((float)(Math.PI / 4), sweep));
      Color c1 = getColor(wave((float)(Math.PI * 3.0 / 4.0), sweep));
      Color c2 = getColor(wave((float)(Math.PI * 5.0 / 4.0), sweep));
      Color c3 = getColor(wave((float)(Math.PI * 7.0 / 4.0), sweep));
      glowAt(vcp, cam, o[0], o[1], o[2], half * 1.9F * o[3], argb(mix(c0, c2, 0.5F), a * 0.4F));
      m.push();
      m.translate(o[0], o[1], o[2]);
      m.multiply(cam.getRotation());
      // Locking on spins it in
      m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll + (1.0F - ease(appear)) * 120.0F));
      m.scale(o[3], o[3], o[3]);
      rect(vcp.getBuffer(RenderLayers.eyes(getTargetRenderTexture())), m.peek(), -half, -half, half, half, argb(c0, a), argb(c1, a), argb(c2, a), argb(c3, a));
      m.pop();
   }

   /** Plus: a neon cross with a bright core line and a glowing centre. */
   private static void drawPlus(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      float[] o = towardCamera(centerRel(t, td, cam), t);
      float half = 0.55F * VoidCyanClient.targetIndicatorLineLength * pop();
      float th = 0.1F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float sweep = time * 0.25F;
      Color c0 = getColor(sweep), c1 = getColor(sweep + 0.25F), c2 = getColor(sweep + 0.5F), c3 = getColor(sweep + 0.75F);
      glowAt(vcp, cam, o[0], o[1], o[2], half * 1.5F * o[3], argb(mix(c0, c2, 0.5F), a * 0.35F));
      m.push();
      m.translate(o[0], o[1], o[2]);
      m.multiply(cam.getRotation());
      m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(plusRoll + (1.0F - ease(appear)) * 90.0F));
      m.scale(o[3], o[3], o[3]);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      // Soft outer arms, then a thin bright line along their middle
      rect(vc, e, -half, -th, half, th, argb(c0, a * 0.55F), argb(c1, a * 0.55F), argb(c1, a * 0.55F), argb(c0, a * 0.55F));
      rect(vc, e, -th, -half, th, half, argb(c2, a * 0.55F), argb(c2, a * 0.55F), argb(c3, a * 0.55F), argb(c3, a * 0.55F));
      float core = th * 0.35F;
      int w = argb(mix(c0, Color.WHITE, 0.6F), a);
      rect(vc, e, -half * 0.94F, -core, half * 0.94F, core, w, w, w, w);
      rect(vc, e, -core, -half * 0.94F, core, half * 0.94F, w, w, w, w);
      m.pop();
   }

   /** Lock-On: corner brackets framing the whole target that fly in and close around it, with a pulsing centre diamond. */
   private static void drawLockOn(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      float[] o = towardCamera(centerRel(t, td, cam), t);
      float len = VoidCyanClient.targetIndicatorLineLength;
      float settle = ease(appear);
      float spread = 1.0F + 0.7F * (1.0F - settle) - 0.12F * hitPulse;
      float hw = (t.getWidth() * 0.5F + 0.28F) * len * spread, hh = (t.getHeight() * 0.5F + 0.22F) * len * spread;
      float arm = Math.min(hw, hh) * 0.5F;
      float th = 0.04F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      m.push();
      m.translate(o[0], o[1], o[2]);
      m.multiply(cam.getRotation());
      m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((1.0F - settle) * 45.0F));
      m.scale(o[3], o[3], o[3]);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
      for (int i = 0; i < 4; i++) {
         int sx = corners[i][0], sy = corners[i][1];
         Color c = getColor(i / 4.0F + time * 0.25F);
         float cx = sx * hw, cy = sy * hh;
         float xa = Math.min(cx, cx - sx * arm), xb = Math.max(cx, cx - sx * arm);
         float ya = Math.min(cy, cy - sy * arm), yb = Math.max(cy, cy - sy * arm);
         if (VoidCyanClient.attackIndicatorGlow) {
            int g = argb(c, a * 0.25F);
            rect(vc, e, xa - th * 1.5F, cy - th * 2.0F, xb + th * 1.5F, cy + th * 2.0F, g, g, g, g);
            rect(vc, e, cx - th * 2.0F, ya - th * 1.5F, cx + th * 2.0F, yb + th * 1.5F, g, g, g, g);
         }
         int k = argb(c, a);
         rect(vc, e, xa, cy - th / 2.0F, xb, cy + th / 2.0F, k, k, k, k);
         rect(vc, e, cx - th / 2.0F, ya, cx + th / 2.0F, yb, k, k, k, k);
      }
      // Centre diamond, breathing
      float d = (0.05F + 0.015F * MathHelper.sin(time * 5.0F)) * len * (1.0F + 0.6F * hitPulse);
      Color cc = getColor(time * 0.3F);
      int k = argb(mix(cc, Color.WHITE, 0.4F), a);
      quad(vc, e, 0.0F, -d, 0.0F, d, 0.0F, 0.0F, 0.0F, d, 0.0F, -d, 0.0F, 0.0F, k, k, k, k);
      m.pop();
      glowAt(vcp, cam, o[0], o[1], o[2], 0.18F * len * o[3], argb(cc, a * 0.5F));
   }

   /** Orbs / Amethyst / Rings / Runes around the target. */
   private static void drawOrbFamily(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d c = centerRel(t, td, cam);
      String type = VoidCyanClient.targetIndicatorOrbType != null ? VoidCyanClient.targetIndicatorOrbType.toUpperCase() : "ORBS";
      boolean above = "ABOVE".equalsIgnoreCase(VoidCyanClient.targetIndicatorPosition);
      float bob = above ? MathHelper.sin(time * 2.5F) * 0.08F : 0.0F;
      m.push();
      m.translate(c.x, c.y + bob, c.z);
      float s = pop();
      m.scale(s, s, s);
      switch (type) {
         case "AMETHYST", "SHARDS", "CRYSTAL" -> drawAmethyst(m, vcp, cam, t);
         case "RINGS", "RING", "HALO" -> drawRings(m, vcp, t);
         case "RUNES", "RUNE" -> drawRunes(m, vcp, cam, t);
         default -> drawOrbs(m, vcp, cam, t);
      }
      m.pop();
   }

   /** Orbs: glowing spheres circling the target; Floating gives them tilted, atom-like orbits and comet tails. */
   private static void drawOrbs(MatrixStack m, VertexConsumerProvider vcp, Camera cam, Entity t) {
      int count = MathHelper.clamp(VoidCyanClient.orbCount, 1, 20);
      boolean floating = VoidCyanClient.orbFloating;
      float radius = (t.getWidth() * 0.5F + 0.42F) * VoidCyanClient.targetIndicatorLineLength;
      float size = 0.11F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      Vector3f o = here(m);
      float sc = pop();
      for (int i = 0; i < count; i++) {
         Color col = getColor(i / (float)count + time * 0.15F);
         float tilt = floating ? (i % 3 - 1) * 0.55F : 0.0F;
         for (int k = floating ? 6 : 0; k >= 0; k--) {
            float ang = (float)(i * Math.PI * 2.0 / count + time * (floating ? 1.6F : 0.5F)) - k * 0.12F;
            float x = MathHelper.cos(ang) * radius, z = MathHelper.sin(ang) * radius;
            float y = MathHelper.sin(ang) * radius * MathHelper.sin(tilt) + (floating ? MathHelper.sin(time * 2.4F + i) * 0.05F : 0.0F);
            z *= MathHelper.cos(tilt);
            float px = o.x + x * sc, py = o.y + y * sc, pz = o.z + z * sc;
            if (k > 0) {
               // Comet tail: smaller and fainter further back
               glowAt(vcp, cam, px, py, pz, size * sc * (1.5F - k * 0.17F), argb(col, a * 0.3F * (1.0F - k / 7.0F)));
            } else {
               glowAt(vcp, cam, px, py, pz, size * sc * 3.4F, argb(col, a * 0.5F));
               // Solid round core (drawn even with Glow off, it's the orb itself): white-hot middle, colored rim
               MatrixStack s = new MatrixStack();
               s.translate(px, py, pz);
               s.multiply(cam.getRotation());
               Entry e = s.peek();
               VertexConsumer vc = vcp.getBuffer(core());
               int mid = argb(mix(col, Color.WHITE, 0.7F), a), rim = argb(col, a);
               float r = size * sc;
               for (int q = 0; q < 16; q++) {
                  float q1 = (float)(q * Math.PI * 2.0 / 16), q2 = (float)((q + 1) * Math.PI * 2.0 / 16);
                  quad(vc, e, 0.0F, 0.0F, 0.0F, MathHelper.cos(q1) * r, MathHelper.sin(q1) * r, 0.0F, MathHelper.cos(q2) * r, MathHelper.sin(q2) * r, 0.0F,
                     0.0F, 0.0F, 0.0F, mid, rim, rim, mid);
               }
            }
         }
      }
   }

   /** Rings: a gyroscope of three glowing rings turning on different axes. */
   private static void drawRings(MatrixStack m, VertexConsumerProvider vcp, Entity t) {
      float len = VoidCyanClient.targetIndicatorLineLength;
      float r = (t.getWidth() * 0.5F + 0.4F) * len;
      float band = 0.03F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float[][] axes = {{0.0F, 1.0F, 18.0F}, {1.0F, -1.4F, 62.0F}, {2.0F, 0.9F, -58.0F}};
      for (float[] ax : axes) {
         m.push();
         m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 40.0F * ax[1] + ax[0] * 60.0F));
         m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(ax[2]));
         ring(vcp, m.peek(), r * (1.0F - ax[0] * 0.12F), band, 48, ax[0] * 0.33F + time * 0.2F, a, true);
         m.pop();
      }
   }

   /** Runes: a glowing magic circle (two rings, a turning six-point star, rune ticks and four orbiting sparks). */
   private static void drawRunes(MatrixStack m, VertexConsumerProvider vcp, Camera cam, Entity t) {
      float len = VoidCyanClient.targetIndicatorLineLength;
      float r = (t.getWidth() * 0.5F + 0.55F) * len;
      float band = 0.028F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      m.push();
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 25.0F));
      ring(vcp, m.peek(), r, band, 56, time * 0.15F, a, true);
      ring(vcp, m.peek(), r * 0.8F, band * 0.7F, 48, time * 0.15F + 0.3F, a * 0.85F, false);
      VertexConsumer vc = vcp.getBuffer(core());
      Entry e = m.peek();
      // Six-point star inside the inner ring
      float rs = r * 0.8F;
      for (int tri = 0; tri < 2; tri++) {
         for (int k = 0; k < 3; k++) {
            float a1 = (float)(tri * Math.PI / 3.0 + k * Math.PI * 2.0 / 3.0), a2 = (float)(tri * Math.PI / 3.0 + (k + 1) * Math.PI * 2.0 / 3.0);
            int c1 = argb(getColor(k / 3.0F + tri * 0.5F + time * 0.2F), a * 0.9F), c2 = argb(getColor((k + 1) / 3.0F + tri * 0.5F + time * 0.2F), a * 0.9F);
            lineXZ(vc, e, MathHelper.cos(a1) * rs, MathHelper.sin(a1) * rs, MathHelper.cos(a2) * rs, MathHelper.sin(a2) * rs, band * 0.8F, c1, c2);
         }
      }
      m.pop();
      // Rune ticks between the rings, turning the other way
      m.push();
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-time * 40.0F));
      e = m.peek();
      for (int k = 0; k < 16; k++) {
         float ang = (float)(k * Math.PI * 2.0 / 16);
         float c = MathHelper.cos(ang), s = MathHelper.sin(ang);
         int col = argb(getColor(k / 16.0F + time * 0.2F), a * (k % 2 == 0 ? 0.9F : 0.5F));
         float in = r * 0.84F, out = r * (k % 2 == 0 ? 0.96F : 0.92F);
         lineXZ(vc, e, c * in, s * in, c * out, s * out, band * 0.7F, col, col);
      }
      m.pop();
      // Four sparks orbiting on the outer ring
      Vector3f o = here(m);
      float sc = pop();
      for (int k = 0; k < 4; k++) {
         float ang = (float)(k * Math.PI / 2.0) + time * 1.3F;
         Color col = getColor(k / 4.0F + time * 0.2F);
         glowAt(vcp, cam, o.x + MathHelper.cos(ang) * r * sc, o.y, o.z + MathHelper.sin(ang) * r * sc, 0.13F * sc, argb(mix(col, Color.WHITE, 0.3F), a * 0.9F));
      }
   }

   /** Amethyst: faceted crystals around the target, glowing from inside. */
   private static void drawAmethyst(MatrixStack m, VertexConsumerProvider vcp, Camera cam, Entity t) {
      int count = MathHelper.clamp(VoidCyanClient.amethystFloatCount, 1, 20);
      boolean floating = VoidCyanClient.amethystFloating;
      float radius = t.getWidth() * 0.5F + 0.45F + count * 0.02F;
      float spread = t.getHeight() * 0.35F;
      float a = alpha();
      for (int k = 0; k < count; k++) {
         double ang = k * (Math.PI * 2.0 / count) + (floating ? time * 0.9 : 0.0);
         float y = count > 1 && !floating ? (float)Math.sin(k * 2.399) * spread * 0.6F : 0.0F;
         if (floating) y = (float)Math.sin(time * 2.2 + k * 1.7) * spread;
         Color col = getColor(k / (float)count + time * 0.1F);
         m.push();
         m.translate(Math.cos(ang) * radius, y, Math.sin(ang) * radius);
         Vector3f p = here(m);
         glowAt(vcp, cam, p.x, p.y, p.z, 0.28F * pop(), argb(col, a * 0.45F));
         m.scale(0.42F, 0.42F, 0.42F);
         crystal(m, vcp.getBuffer(core()), col, a, VoidCyanClient.targetIndicatorLineThickness, VoidCyanClient.targetIndicatorLineLength, time + k * 0.37F);
         m.pop();
      }
   }

   private static void crystal(MatrixStack m, VertexConsumer vc, Color color, float alpha, float thickness, float length, float tm) {
      m.push();
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(tm * 50.0F % 360.0F));
      m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(14.0F));
      float w = 0.28F * thickness * 0.65F, h = 0.5F * length;
      Entry e = m.peek();
      int sides = 6;
      for (int i = 0; i < sides; i++) {
         float a1 = (float)(i * Math.PI * 2.0 / sides), a2 = (float)((i + 1) * Math.PI * 2.0 / sides);
         float x1 = MathHelper.cos(a1) * w, z1 = MathHelper.sin(a1) * w, x2 = MathHelper.cos(a2) * w, z2 = MathHelper.sin(a2) * w;
         // Light top facets, darker bottom ones, alternating so the facets read
         int top = argb(mix(color, Color.WHITE, i % 2 == 0 ? 0.45F : 0.2F), alpha);
         int bottom = argb(mix(color, Color.BLACK, i % 2 == 0 ? 0.15F : 0.35F), alpha);
         int tip = argb(mix(color, Color.WHITE, 0.7F), alpha);
         quad(vc, e, 0.0F, h, 0.0F, x1, 0.0F, z1, x2, 0.0F, z2, x2, 0.0F, z2, tip, top, top, top);
         quad(vc, e, 0.0F, -h, 0.0F, x2, 0.0F, z2, x1, 0.0F, z1, x1, 0.0F, z1, bottom, bottom, bottom, bottom);
      }
      m.pop();
   }

   /** Spiral: three glowing ribbons winding around the target, with a bright head running up each. */
   private static void drawSpiral(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.3F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float w = 0.07F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      int steps = 72;
      float turns = 1.25F;
      m.push();
      m.translate(f.x, f.y, f.z);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      float[][] heads = new float[3][];
      int[] headColors = new int[3];
      for (int strand = 0; strand < 3; strand++) {
         float head = (time * 0.45F + strand / 3.0F) % 1.0F;
         for (int j = 0; j < steps; j++) {
            float t0 = j / (float)steps, t1 = (j + 1) / (float)steps;
            float a0 = (float)(strand * Math.PI * 2.0 / 3.0 + t0 * turns * Math.PI * 2.0 + time * 1.8F);
            float a1 = (float)(strand * Math.PI * 2.0 / 3.0 + t1 * turns * Math.PI * 2.0 + time * 1.8F);
            float y0 = t0 * h, y1 = t1 * h;
            // Brightest at the running head, fading behind it
            float b0 = (float)Math.pow(1.0F - (head - t0 + 1.0F) % 1.0F, 2.2), b1 = (float)Math.pow(1.0F - (head - t1 + 1.0F) % 1.0F, 2.2);
            Color c0 = getColor(t0 * 0.6F + strand / 3.0F + time * 0.1F), c1 = getColor(t1 * 0.6F + strand / 3.0F + time * 0.1F);
            int k0 = argb(c0, a * (0.15F + 0.85F * b0)), k1 = argb(c1, a * (0.15F + 0.85F * b1));
            float x0 = MathHelper.cos(a0) * r, z0 = MathHelper.sin(a0) * r, x1 = MathHelper.cos(a1) * r, z1 = MathHelper.sin(a1) * r;
            quad(vc, e, x0, y0, z0, x1, y1, z1, x1, y1 + w, z1, x0, y0 + w, z0, k0, k1, k1, k0);
         }
         float ah = (float)(strand * Math.PI * 2.0 / 3.0 + head * turns * Math.PI * 2.0 + time * 1.8F);
         heads[strand] = new float[]{(float)f.x + MathHelper.cos(ah) * r, (float)f.y + head * h + w / 2.0F, (float)f.z + MathHelper.sin(ah) * r};
         headColors[strand] = argb(mix(getColor(head * 0.6F + strand / 3.0F + time * 0.1F), Color.WHITE, 0.3F), a * 0.9F);
      }
      m.pop();
      // Glowing heads last: switching to the glow layer ends the ribbon buffer
      for (int k = 0; k < 3; k++) glowAt(vcp, cam, heads[k][0], heads[k][1], heads[k][2], 0.16F * sc, headColors[k]);
   }

   /** Hologram: a glowing scan band sweeping up and down the target, with faint rings at its feet and head and flickering scan lines. */
   private static void drawHologram(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.2F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float a = alpha();
      float speed = VoidCyanClient.attackIndicatorTopkaSpeed / 100.0F;
      float phase = time * Math.max(0.05F, speed) % 1.0F;
      float tri = phase < 0.5F ? phase * 2.0F : 2.0F - phase * 2.0F;
      boolean up = phase < 0.5F;
      float y = tri * h;
      float trail = 0.35F * VoidCyanClient.targetIndicatorLineThickness;
      m.push();
      m.translate(f.x, f.y, f.z);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      int segs = 48;
      for (int s = 0; s < segs; s++) {
         float a1 = (float)(s * Math.PI * 2.0 / segs), a2 = (float)((s + 1) * Math.PI * 2.0 / segs);
         float x1 = MathHelper.cos(a1) * r, z1 = MathHelper.sin(a1) * r, x2 = MathHelper.cos(a2) * r, z2 = MathHelper.sin(a2) * r;
         Color c1 = getColor(s / (float)segs + time * 0.2F), c2 = getColor((s + 1) / (float)segs + time * 0.2F);
         // The band: bright at the scan line, fading out behind its movement
         float ty = up ? y - trail : y + trail;
         int k1 = argb(c1, a * 0.75F), k2 = argb(c2, a * 0.75F);
         quad(vc, e, x1, ty, z1, x2, ty, z2, x2, y, z2, x1, y, z1, k1 & 0xFFFFFF, k2 & 0xFFFFFF, k2, k1);
         // Scan line itself
         int b1 = argb(mix(c1, Color.WHITE, 0.45F), a), b2 = argb(mix(c2, Color.WHITE, 0.45F), a);
         quad(vc, e, x1, y - 0.012F, z1, x2, y - 0.012F, z2, x2, y + 0.012F, z2, x1, y + 0.012F, z1, b1, b2, b2, b1);
         // Faint rings at feet and head
         int f1 = argb(c1, a * 0.3F), f2 = argb(c2, a * 0.3F);
         quad(vc, e, x1, 0.0F, z1, x2, 0.0F, z2, x2, 0.03F, z2, x1, 0.03F, z1, f1, f2, f2, f1);
         quad(vc, e, x1, h - 0.03F, z1, x2, h - 0.03F, z2, x2, h, z2, x1, h, z1, f1, f2, f2, f1);
      }
      // Flickering vertical scan lines
      for (int k = 0; k < 12; k++) {
         float ang = (float)(k * Math.PI * 2.0 / 12) + time * 0.4F;
         float flick = 0.08F + 0.12F * Math.max(0.0F, MathHelper.sin(time * 7.0F + k * 2.3F));
         float x = MathHelper.cos(ang) * r, z = MathHelper.sin(ang) * r, dx = -MathHelper.sin(ang) * 0.008F, dz = MathHelper.cos(ang) * 0.008F;
         int c = argb(getColor(k / 12.0F + time * 0.2F), a * flick);
         quad(vc, e, x - dx, 0.0F, z - dz, x + dx, 0.0F, z + dz, x + dx, h, z + dz, x - dx, h, z - dz, c, c, c, c);
      }
      m.pop();
   }

   /** Helix: two glowing ribbons winding up around the target like a DNA strand, white-hot in the middle, with sparks running along them. */
   private static void drawHelix(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.32F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float w = 0.035F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      int steps = 96;
      float turns = 2.0F;
      float spin = time * 1.6F;
      m.push();
      m.translate(f.x, f.y, f.z);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      for (int strand = 0; strand < 2; strand++) {
         float off = (float)(strand * Math.PI) + spin;
         for (int j = 0; j < steps; j++) {
            float t0 = j / (float)steps, t1 = (j + 1) / (float)steps;
            float a0 = off + t0 * turns * MathHelper.TAU, a1 = off + t1 * turns * MathHelper.TAU;
            // Thinner and fainter at both ends, so it starts and ends in a point
            float e0 = MathHelper.sin(t0 * MathHelper.PI), e1 = MathHelper.sin(t1 * MathHelper.PI);
            float r0 = r * (0.75F + 0.25F * e0), r1 = r * (0.75F + 0.25F * e1);
            float x0 = MathHelper.cos(a0) * r0, z0 = MathHelper.sin(a0) * r0, x1 = MathHelper.cos(a1) * r1, z1 = MathHelper.sin(a1) * r1;
            float y0 = 0.05F + t0 * (h + 0.1F), y1 = 0.05F + t1 * (h + 0.1F);
            Color c0 = getColor(t0 * 0.5F + strand * 0.5F + time * 0.1F), c1 = getColor(t1 * 0.5F + strand * 0.5F + time * 0.1F);
            float f0 = 0.25F + 0.75F * e0, f1 = 0.25F + 0.75F * e1;
            if (VoidCyanClient.attackIndicatorGlow) {
               int g0 = argb(c0, a * 0.22F * f0), g1 = argb(c1, a * 0.22F * f1);
               quad(vc, e, x0, y0 - w * 2.5F, z0, x1, y1 - w * 2.5F, z1, x1, y1 + w * 2.5F, z1, x0, y0 + w * 2.5F, z0, g0 & 0xFFFFFF, g1 & 0xFFFFFF, g1, g0);
               quad(vc, e, x0, y0 + w * 2.5F, z0, x1, y1 + w * 2.5F, z1, x1, y1 + w * 5.0F, z1, x0, y0 + w * 5.0F, z0, g0, g1, g1 & 0xFFFFFF, g0 & 0xFFFFFF);
            }
            int k0 = argb(mix(c0, Color.WHITE, 0.75F), a * f0), k1 = argb(mix(c1, Color.WHITE, 0.75F), a * f1);
            quad(vc, e, x0, y0 + w * 2.0F, z0, x1, y1 + w * 2.0F, z1, x1, y1 + w * 3.0F, z1, x0, y0 + w * 3.0F, z0, k0, k1, k1, k0);
         }
      }
      m.pop();
      // Sparks running up each strand, and a soft glow along it
      for (int strand = 0; strand < 2; strand++) {
         float off = (float)(strand * Math.PI) + spin;
         for (int k = 0; k < 3; k++) {
            float tt = (time * 0.35F + k / 3.0F + strand * 0.17F) % 1.0F;
            float ang = off + tt * turns * MathHelper.TAU, rr = r * (0.75F + 0.25F * MathHelper.sin(tt * MathHelper.PI));
            float px = (float)f.x + MathHelper.cos(ang) * rr, py = (float)f.y + 0.05F + tt * (h + 0.1F) + w * 2.5F, pz = (float)f.z + MathHelper.sin(ang) * rr;
            Color col = getColor(tt * 0.5F + strand * 0.5F + time * 0.1F);
            float fadeEnds = MathHelper.sin(tt * MathHelper.PI);
            glowAt(vcp, cam, px, py, pz, 0.17F * sc, argb(mix(col, Color.WHITE, 0.4F), a * 0.8F * fadeEnds));
            star(vcp, cam, px, py, pz, 0.13F * sc, argb(Color.WHITE, a * fadeEnds));
         }
      }
   }

   /** Atom: three tilted orbits around the target with a bright electron and its comet tail racing along each. */
   private static void drawAtom(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d c = feet(t, td).add(0.0, t.getHeight() / 2.0, 0.0).subtract(cam.getCameraPos());
      float sc = pop();
      float r = Math.max(t.getHeight() * 0.5F, t.getWidth()) * 0.95F * VoidCyanClient.targetIndicatorLineLength;
      float band = 0.03F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float[][] orbits = {{0.0F, 68.0F, 1.0F}, {60.0F, -66.0F, -1.25F}, {120.0F, 74.0F, 0.85F}};
      Vector3f p = new Vector3f();
      float[][] pts = new float[orbits.length * 8][];
      int[] cols = new int[pts.length];
      float[] sizes = new float[pts.length];
      int n = 0;
      m.push();
      m.translate(c.x, c.y, c.z);
      m.scale(sc, sc, sc);
      for (int i = 0; i < orbits.length; i++) {
         float[] o = orbits[i];
         m.push();
         m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(o[0] + time * 14.0F));
         m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(o[1]));
         ring(vcp, m.peek(), r, band, 64, i / 3.0F + time * 0.15F, a * 0.9F, true);
         Color col = getColor(i / 3.0F + time * 0.15F);
         for (int k = 7; k >= 0; k--) {
            float ang = time * 2.6F * o[2] + i * 2.1F - k * 0.09F * Math.signum(o[2]);
            m.peek().getPositionMatrix().transformPosition(MathHelper.cos(ang) * r, 0.0F, MathHelper.sin(ang) * r, p);
            pts[n] = new float[]{p.x, p.y, p.z, k};
            cols[n] = k == 0 ? argb(mix(col, Color.WHITE, 0.5F), a * 0.9F) : argb(col, a * 0.35F * (1.0F - k / 8.0F));
            sizes[n++] = k == 0 ? 0.2F * sc : 0.13F * sc * (1.0F - k / 9.0F);
         }
         m.pop();
      }
      m.pop();
      // Electrons last: switching to the glow layer ends the ring buffer
      for (int i = 0; i < n; i++) {
         glowAt(vcp, cam, pts[i][0], pts[i][1], pts[i][2], sizes[i], cols[i]);
         if (pts[i][3] == 0.0F) star(vcp, cam, pts[i][0], pts[i][1], pts[i][2], 0.17F * sc, argb(Color.WHITE, a));
      }
   }

   // ---- Newer styles ----

   /** A regular polygon outline (n corners on radius r, turned by rot) in the local XZ plane, colors sweeping along it. */
   private static void polygon(VertexConsumer vc, Entry e, float r, int n, float rot, float w, float a, float shift) {
      for (int k = 0; k < n; k++) {
         float a1 = rot + k * MathHelper.TAU / n, a2 = rot + (k + 1) * MathHelper.TAU / n;
         int c1 = argb(getColor(k / (float)n + shift + time * 0.2F), a), c2 = argb(getColor((k + 1) / (float)n + shift + time * 0.2F), a);
         lineXZ(vc, e, MathHelper.cos(a1) * r, MathHelper.sin(a1) * r, MathHelper.cos(a2) * r, MathHelper.sin(a2) * r, w, c1, c2);
      }
   }

   /**
    * A line between two local points as a ribbon turned toward the camera (widths and colors at each end). (ox, oy, oz) is
    * where the local origin is relative to the camera.
    */
   private static void beam(VertexConsumer vc, Entry e, float ox, float oy, float oz, float ax, float ay, float az, float bx, float by, float bz, float wa, float wb,
      int ca, int cb) {
      float dx = bx - ax, dy = by - ay, dz = bz - az;
      float vx = -(ox + (ax + bx) / 2.0F), vy = -(oy + (ay + by) / 2.0F), vz = -(oz + (az + bz) / 2.0F);
      float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
      float sl = MathHelper.sqrt(sx * sx + sy * sy + sz * sz);
      if (sl < 1.0E-6F) return;
      sx /= sl;
      sy /= sl;
      sz /= sl;
      quad(vc, e, ax - sx * wa, ay - sy * wa, az - sz * wa, bx - sx * wb, by - sy * wb, bz - sz * wb, bx + sx * wb, by + sy * wb, bz + sz * wb,
         ax + sx * wa, ay + sy * wa, az + sz * wa, ca, cb, cb, ca);
   }

   /** A standing band around the local origin at height y (so it shows from the side too); glow adds a soft fade above and below. */
   private static void hoop(VertexConsumer vc, Entry e, float r, float y, float half, int segs, float shift, float a, boolean glow) {
      for (int s = 0; s < segs; s++) {
         float a1 = s * MathHelper.TAU / segs, a2 = (s + 1) * MathHelper.TAU / segs;
         float x1 = MathHelper.cos(a1) * r, z1 = MathHelper.sin(a1) * r, x2 = MathHelper.cos(a2) * r, z2 = MathHelper.sin(a2) * r;
         Color c1 = getColor(s / (float)segs + shift), c2 = getColor((s + 1) / (float)segs + shift);
         int k1 = argb(c1, a), k2 = argb(c2, a);
         quad(vc, e, x1, y - half, z1, x2, y - half, z2, x2, y + half, z2, x1, y + half, z1, k1, k2, k2, k1);
         if (glow && VoidCyanClient.attackIndicatorGlow) {
            int g1 = argb(c1, a * 0.3F), g2 = argb(c2, a * 0.3F), n1 = g1 & 0xFFFFFF, n2 = g2 & 0xFFFFFF;
            float spread = half * 5.0F;
            quad(vc, e, x1, y + half, z1, x2, y + half, z2, x2, y + spread, z2, x1, y + spread, z1, g1, g2, n2, n1);
            quad(vc, e, x1, y - spread, z1, x2, y - spread, z2, x2, y - half, z2, x1, y - half, z1, n1, n2, g2, g1);
         }
      }
   }

   /** Sigil: a turning seal under the target and a small one over its head, joined by four beams with sparks running up them. */
   private static void drawSigil(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.55F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float band = 0.028F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float top = h + 0.3F, rt = r * 0.5F, spin = time * 22.0F;
      float ox = (float)f.x, oy = (float)f.y + 0.02F, oz = (float)f.z;
      m.push();
      m.translate(ox, oy, oz);
      // The ground seal: two rings and an eight-point star made of two squares
      m.push();
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
      ring(vcp, m.peek(), r, band, 64, time * 0.15F, a, true);
      ring(vcp, m.peek(), r * 0.74F, band * 0.7F, 56, time * 0.15F + 0.4F, a * 0.8F, false);
      VertexConsumer vc = vcp.getBuffer(core());
      polygon(vc, m.peek(), r * 0.74F, 4, 0.0F, band * 0.8F, a * 0.9F, 0.0F);
      polygon(vc, m.peek(), r * 0.74F, 4, MathHelper.PI / 4.0F, band * 0.8F, a * 0.9F, 0.5F);
      m.pop();
      // The small seal over the head, turning the other way
      m.push();
      m.translate(0.0F, top, 0.0F);
      m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-spin * 1.6F));
      ring(vcp, m.peek(), rt, band * 0.8F, 48, time * 0.15F + 0.2F, a * 0.9F, true);
      polygon(vc, m.peek(), rt * 0.92F, 3, 0.0F, band * 0.7F, a * 0.8F, 0.2F);
      m.pop();
      // Four beams from the star's corners up to the head seal
      Entry e = m.peek();
      float base = (float)Math.toRadians(-spin), rb = r * 0.74F;
      float[][] sparks = new float[4][];
      int[] sparkCols = new int[4];
      for (int k = 0; k < 4; k++) {
         float ang = base + k * MathHelper.PI / 2.0F, ca = MathHelper.cos(ang), sa = MathHelper.sin(ang);
         Color col = getColor(k / 4.0F + time * 0.15F);
         beam(vc, e, ox, oy, oz, ca * rb, 0.0F, sa * rb, ca * rt, top, sa * rt, band * 0.45F, band * 0.3F, argb(col, a * 0.5F), argb(col, a * 0.08F));
         float u = (time * 0.6F + k / 4.0F) % 1.0F;
         float rr = rb + (rt - rb) * u;
         sparks[k] = new float[]{ox + ca * rr, oy + top * u, oz + sa * rr};
         sparkCols[k] = argb(mix(col, Color.WHITE, 0.4F), a * 0.85F * MathHelper.sin(u * MathHelper.PI));
      }
      m.pop();
      // Sparks last: switching to the glow layer ends the seal buffer
      for (int k = 0; k < 4; k++) glowAt(vcp, cam, sparks[k][0], sparks[k][1], sparks[k][2], 0.13F * sc, sparkCols[k]);
   }

   /** Crown: a ring of glowing spikes floating over the target's head, turning slowly and bobbing, a gem shining on each tall tip. */
   private static void drawCrown(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float len = VoidCyanClient.targetIndicatorLineLength;
      float r = (t.getWidth() * 0.4F + 0.12F) * len * sc;
      float a = alpha();
      float y0 = h + 0.22F + 0.05F * MathHelper.sin(time * 2.2F);
      float spin = time * 0.6F;
      float band = 0.012F + 0.01F * VoidCyanClient.targetIndicatorLineThickness;
      int n = 8;
      m.push();
      m.translate(f.x, f.y, f.z);
      m.push();
      m.multiply(RotationAxis.POSITIVE_Y.rotation(-spin));
      VertexConsumer vc = vcp.getBuffer(core());
      hoop(vc, m.peek(), r, y0, band, 40, time * 0.15F, a, true);
      m.pop();
      Entry e = m.peek();
      float[][] tips = new float[n][];
      int[] tipCols = new int[n];
      for (int k = 0; k < n; k++) {
         float ac = spin + k * MathHelper.TAU / n, hw = MathHelper.PI / n * 0.75F;
         float sh = (k % 2 == 0 ? 0.26F : 0.15F) * len * sc;
         float bx1 = MathHelper.cos(ac - hw) * r, bz1 = MathHelper.sin(ac - hw) * r, bx2 = MathHelper.cos(ac + hw) * r, bz2 = MathHelper.sin(ac + hw) * r;
         float tx = MathHelper.cos(ac) * r * 1.04F, tz = MathHelper.sin(ac) * r * 1.04F, ty = y0 + band + sh;
         Color col = getColor(k / (float)n + time * 0.15F);
         int foot = argb(col, a * 0.85F), tip = argb(mix(col, Color.WHITE, 0.6F), a);
         quad(vc, e, bx1, y0 + band, bz1, bx2, y0 + band, bz2, tx, ty, tz, tx, ty, tz, foot, foot, tip, tip);
         tips[k] = new float[]{(float)f.x + tx, (float)f.y + ty, (float)f.z + tz};
         tipCols[k] = argb(mix(col, Color.WHITE, 0.4F), a * 0.9F);
      }
      m.pop();
      // Gems last: switching to the glow layer ends the crown buffer
      for (int k = 0; k < n; k++) glowAt(vcp, cam, tips[k][0], tips[k][1], tips[k][2], (k % 2 == 0 ? 0.1F : 0.07F) * sc, tipCols[k]);
      for (int k = 0; k < n; k += 2) star(vcp, cam, tips[k][0], tips[k][1], tips[k][2], 0.11F * sc, argb(Color.WHITE, a * (0.6F + 0.4F * MathHelper.sin(time * 3.0F + k))));
   }

   /** Cage: glowing bars around the target between two rings, a light running up each bar one after another, slowly turning. */
   private static void drawCage(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight() + 0.15F;
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.28F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float bw = 0.008F + 0.007F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float spin = time * 0.35F;
      int n = 10;
      float ox = (float)f.x, oy = (float)f.y, oz = (float)f.z;
      m.push();
      m.translate(ox, oy, oz);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      hoop(vc, e, r, bw * 1.5F, bw * 1.5F, 48, time * 0.15F, a, false);
      hoop(vc, e, r, h - bw * 1.5F, bw * 1.5F, 48, time * 0.15F + 0.3F, a, true);
      hoop(vc, e, r, h * 0.5F, bw, 48, time * 0.15F + 0.6F, a * 0.3F, false);
      float[][] lights = new float[n][];
      int[] lightCols = new int[n];
      for (int k = 0; k < n; k++) {
         float ang = spin + k * MathHelper.TAU / n;
         float cx = MathHelper.cos(ang) * r, cz = MathHelper.sin(ang) * r;
         Color col = getColor(k / (float)n + time * 0.15F);
         int bar = argb(col, a * 0.45F);
         beam(vc, e, ox, oy, oz, cx, 0.0F, cz, cx, h, cz, bw, bw, bar, bar);
         // The light running up it, each bar a little after the one before
         float u = ((time * 0.8F - k / (float)n) % 1.0F + 1.0F) % 1.0F;
         float y = u * h;
         beam(vc, e, ox, oy, oz, cx, Math.max(0.0F, y - 0.4F), cz, cx, y, cz, bw * 1.6F, bw * 1.6F, argb(col, 0.0F), argb(mix(col, Color.WHITE, 0.5F), a));
         lights[k] = new float[]{ox + cx, oy + y, oz + cz};
         lightCols[k] = argb(col, a * 0.7F * MathHelper.sin(u * MathHelper.PI));
      }
      m.pop();
      for (int k = 0; k < n; k++) glowAt(vcp, cam, lights[k][0], lights[k][1], lights[k][2], 0.12F * sc, lightCols[k]);
   }

   /** Vortex: streaks of light whirling up around the target in a funnel that opens toward the top. */
   private static void drawVortex(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight() + 0.35F;
      float sc = pop();
      float r0 = (t.getWidth() * 0.5F + 0.2F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float w = 0.008F + 0.008F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      int n = 14, steps = 14;
      m.push();
      m.translate(f.x, f.y, f.z);
      Entry e = m.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      float[][] heads = new float[n][];
      int[] headCols = new int[n];
      for (int k = 0; k < n; k++) {
         float seed = k * MathHelper.TAU / n;
         float head = (time * 0.42F + k * 0.618034F) % 1.0F;
         float ends = MathHelper.sin(head * MathHelper.PI);
         Color col = getColor(k / (float)n + time * 0.12F);
         float px = 0.0F, py = 0.0F, pz = 0.0F;
         for (int j = 0; j <= steps; j++) {
            float u = head - j * 0.013F;
            if (u < 0.0F) break;
            float rr = r0 * (0.55F + 0.85F * u);
            float ang = seed + time * 2.4F - (head - u) * 5.7F;
            float x = MathHelper.cos(ang) * rr, y = u * h, z = MathHelper.sin(ang) * rr;
            if (j == 0) {
               heads[k] = new float[]{(float)f.x + x, (float)f.y + y, (float)f.z + z};
               headCols[k] = argb(mix(col, Color.WHITE, 0.4F), a * 0.8F * ends);
            } else {
               float f0 = 1.0F - (j - 1) / (float)steps, f1 = 1.0F - j / (float)steps;
               int c0 = argb(mix(col, Color.WHITE, 0.35F * f0), a * f0 * ends), c1 = argb(col, a * f1 * ends);
               float w0 = w * (0.4F + 0.6F * f0), w1 = w * (0.4F + 0.6F * f1);
               quad(vc, e, px, py - w0, pz, x, y - w1, z, x, y + w1, z, px, py + w0, pz, c0, c1, c1, c0);
            }
            px = x;
            py = y;
            pz = z;
         }
      }
      // A tight ring of light at the feet where the funnel starts
      m.translate(0.0F, 0.02F, 0.0F);
      ring(vcp, m.peek(), r0 * 0.55F, w * 2.0F, 40, time * 0.12F, a * 0.5F, true);
      m.pop();
      for (int k = 0; k < n; k++) if (heads[k] != null) glowAt(vcp, cam, heads[k][0], heads[k][1], heads[k][2], 0.1F * sc, headCols[k]);
   }

   /** Pulse: a heartbeat; rings ripple out over the ground from the target's feet and a bright ring rises up it on each beat. */
   private static void drawPulse(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      Vec3d f = feet(t, td).subtract(cam.getCameraPos());
      float h = t.getHeight();
      float sc = pop();
      float r = (t.getWidth() * 0.5F + 0.25F) * VoidCyanClient.targetIndicatorLineLength * sc;
      float band = 0.03F * VoidCyanClient.targetIndicatorLineThickness;
      float a = alpha();
      float q = time / 1.2F % 1.0F;
      m.push();
      m.translate(f.x, f.y + 0.03, f.z);
      for (int i = 0; i < 3; i++) {
         float p = (q + i / 3.0F) % 1.0F;
         ring(vcp, m.peek(), r * (0.6F + 1.6F * p), band * (1.5F - p), 64, i / 3.0F + time * 0.1F, a * (float)Math.pow(1.0F - p, 1.6F), true);
      }
      ring(vcp, m.peek(), r, band * 0.8F, 56, time * 0.1F, a * 0.35F, false);
      float rise = 1.0F - (1.0F - q) * (1.0F - q) * (1.0F - q);
      hoop(vcp.getBuffer(core()), m.peek(), r, rise * h, band * 0.6F, 56, time * 0.1F + 0.5F, a * 0.9F * MathHelper.sin(q * MathHelper.PI), true);
      m.pop();
      float flash = (1.0F - q) * (1.0F - q) * (1.0F - q);
      glowAt(vcp, cam, (float)f.x, (float)f.y + h * 0.5F, (float)f.z, (0.5F + 0.4F * flash) * sc, argb(getColor(time * 0.1F), a * 0.3F * flash));
   }

   /** Scope: a reticle facing you on the target: four arcs turning one way, ticks turning the other, a split crosshair and a beating dot. */
   private static void drawScope(MatrixStack m, VertexConsumerProvider vcp, Camera cam, float td) {
      Entity t = shown;
      float[] o = towardCamera(centerRel(t, td, cam), t);
      float sc = pop();
      float rad = (Math.max(t.getWidth(), t.getHeight() * 0.5F) * 0.7F + 0.12F) * VoidCyanClient.targetIndicatorLineLength * sc * o[3];
      float th = (0.012F + 0.008F * VoidCyanClient.targetIndicatorLineThickness) * o[3];
      float a = alpha();
      float lock = (1.0F - ease(appear)) * 2.5F;
      Color c0 = getColor(time * 0.15F), c1 = getColor(time * 0.15F + 0.5F);
      glowAt(vcp, cam, o[0], o[1], o[2], rad * 1.5F, argb(mix(c0, c1, 0.5F), a * 0.22F));
      m.push();
      m.translate(o[0], o[1], o[2]);
      m.multiply(cam.getRotation());
      VertexConsumer vc = vcp.getBuffer(core());
      // Four arcs
      m.push();
      m.multiply(RotationAxis.POSITIVE_Z.rotation(time * 0.9F + lock));
      Entry e = m.peek();
      float in = rad - th / 2.0F, out = rad + th / 2.0F;
      for (int q = 0; q < 4; q++) {
         float a0 = q * MathHelper.PI / 2.0F + 0.18F, a1 = (q + 1) * MathHelper.PI / 2.0F - 0.18F;
         for (int s = 0; s < 10; s++) {
            float b0 = a0 + (a1 - a0) * s / 10.0F, b1 = a0 + (a1 - a0) * (s + 1) / 10.0F;
            int k0 = argb(getColor(q / 4.0F + s / 40.0F + time * 0.15F), a), k1 = argb(getColor(q / 4.0F + (s + 1) / 40.0F + time * 0.15F), a);
            float x0 = MathHelper.cos(b0), y0 = MathHelper.sin(b0), x1 = MathHelper.cos(b1), y1 = MathHelper.sin(b1);
            quad(vc, e, x0 * in, y0 * in, 0.0F, x1 * in, y1 * in, 0.0F, x1 * out, y1 * out, 0.0F, x0 * out, y0 * out, 0.0F, k0, k1, k1, k0);
         }
      }
      m.pop();
      // Ticks inside, turning the other way
      m.push();
      m.multiply(RotationAxis.POSITIVE_Z.rotation(-time * 1.4F - lock));
      e = m.peek();
      for (int k = 0; k < 12; k++) {
         float ang = k * MathHelper.TAU / 12.0F, cs = MathHelper.cos(ang), sn = MathHelper.sin(ang);
         float r0 = rad * 0.62F, r1 = rad * (k % 3 == 0 ? 0.8F : 0.72F), hw = th * 0.35F;
         int col = argb(getColor(k / 12.0F + time * 0.15F), a * 0.85F);
         quad(vc, e, cs * r0 - sn * hw, sn * r0 + cs * hw, 0.0F, cs * r1 - sn * hw, sn * r1 + cs * hw, 0.0F, cs * r1 + sn * hw, sn * r1 - cs * hw, 0.0F,
            cs * r0 + sn * hw, sn * r0 - cs * hw, 0.0F, col, col, col, col);
      }
      m.pop();
      // A crosshair with a gap in the middle, bright near the middle and fading out
      e = m.peek();
      float gap = rad * 0.18F, reach = rad * 1.18F, hw = th * 0.4F;
      int bright = argb(mix(c0, Color.WHITE, 0.4F), a), dim = argb(c0, a * 0.15F);
      rect(vc, e, gap, -hw, reach, hw, bright, dim, dim, bright);
      rect(vc, e, -reach, -hw, -gap, hw, dim, bright, bright, dim);
      rect(vc, e, -hw, gap, hw, reach, bright, bright, dim, dim);
      rect(vc, e, -hw, -reach, hw, -gap, dim, dim, bright, bright);
      m.pop();
      float beat = 0.5F + 0.5F * MathHelper.sin(time * 6.0F);
      glowAt(vcp, cam, o[0], o[1], o[2], rad * 0.14F * (1.0F + 0.4F * beat), argb(mix(c0, Color.WHITE, 0.5F), a * (0.6F + 0.4F * beat)));
   }

   /** A four-point sparkle facing the camera (camera-relative point). */
   private static void star(VertexConsumerProvider vcp, Camera cam, float x, float y, float z, float size, int argb) {
      if (argb >>> 24 == 0) return;
      MatrixStack s = new MatrixStack();
      s.translate(x, y, z);
      s.multiply(cam.getRotation());
      s.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(time * 60.0F));
      Entry e = s.peek();
      VertexConsumer vc = vcp.getBuffer(core());
      float th = size * 0.09F;
      int clear = argb & 0xFFFFFF;
      quad(vc, e, -size, 0.0F, 0.0F, 0.0F, -th, 0.0F, size, 0.0F, 0.0F, 0.0F, th, 0.0F, clear, argb, clear, argb);
      quad(vc, e, 0.0F, -size, 0.0F, th, 0.0F, 0.0F, 0.0F, size, 0.0F, -th, 0.0F, 0.0F, clear, argb, clear, argb);
   }

   static float wave(float angle, float offset) {
      float pos = (float)(angle / (Math.PI * 2) + offset) % 1.0F;
      return MathHelper.clamp(1.0F - MathHelper.abs(pos - 0.5F) * 2.0F, 0.0F, 1.0F);
   }

   private static class OklabUtils {
      public static float[] srgbToOklab(Color color) {
         float r = srgbChannelToLinear(color.getRed() / 255.0F);
         float g = srgbChannelToLinear(color.getGreen() / 255.0F);
         float b = srgbChannelToLinear(color.getBlue() / 255.0F);
         float l = 0.41222146F * r + 0.53633255F * g + 0.051445995F * b;
         float m = 0.2119035F * r + 0.6806995F * g + 0.10739696F * b;
         float s = 0.08830246F * r + 0.28171885F * g + 0.6299787F * b;
         float l_ = (float)Math.cbrt(l);
         float m_ = (float)Math.cbrt(m);
         float s_ = (float)Math.cbrt(s);
         float L = 0.21045426F * l_ + 0.7936178F * m_ - 0.004072047F * s_;
         float a = 1.9779985F * l_ - 2.4285922F * m_ + 0.4505937F * s_;
         float b_ = 0.025904037F * l_ + 0.78277177F * m_ - 0.80867577F * s_;
         return new float[]{L, a, b_};
      }

      public static Color oklabToSrgb(float[] oklab) {
         float l_ = oklab[0] + 0.39633778F * oklab[1] + 0.21580376F * oklab[2];
         float m_ = oklab[0] - 0.105561346F * oklab[1] - 0.06385417F * oklab[2];
         float s_ = oklab[0] - 0.08948418F * oklab[1] - 1.2914855F * oklab[2];
         float l = l_ * l_ * l_;
         float m = m_ * m_ * m_;
         float s = s_ * s_ * s_;
         float r = 4.0767417F * l - 3.3077116F * m + 0.23096994F * s;
         float g = -1.268438F * l + 2.6097574F * m - 0.34131938F * s;
         float b = -0.0041960864F * l - 0.7034186F * m + 1.7076147F * s;
         return new Color(clamp(linearToSrgbChannel(r)), clamp(linearToSrgbChannel(g)), clamp(linearToSrgbChannel(b)));
      }

      private static float srgbChannelToLinear(float c) {
         return c <= 0.04045F ? c / 12.92F : (float)Math.pow((c + 0.055F) / 1.055F, 2.4F);
      }

      private static float linearToSrgbChannel(float c) {
         return c <= 0.0031308F ? c * 12.92F : 1.055F * (float)Math.pow(c, 0.4166666666666667) - 0.055F;
      }

      private static int clamp(float v) {
         return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
      }

      public static Color interpolate(Color a, Color b, float t) {
         float[] labA = srgbToOklab(a);
         float[] labB = srgbToOklab(b);
         float[] labResult = new float[3];
         for (int i = 0; i < 3; i++) labResult[i] = labA[i] + (labB[i] - labA[i]) * t;
         return oklabToSrgb(labResult);
      }
   }
}
