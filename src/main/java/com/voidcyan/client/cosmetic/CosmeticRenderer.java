package com.voidcyan.client.cosmetic;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Draws companions in the world: yours and other VoidCyan players' (hats, wings and the rest ride on the player model,
 * see CosmeticFeatureRenderer; capes go through the skin, see CosmeticCapeMixin).
 */
public final class CosmeticRenderer {
   private static final Quaternionf Q = new Quaternionf();
   /** Where each player's companion floats (it trails behind them). */
   private static final java.util.Map<Integer, Vec3d> COMPANIONS = new java.util.HashMap<>();
   private static long lastNanos;

   private CosmeticRenderer() {
   }

   public static void render(WorldRenderContext ctx) {
      MinecraftClient client = MinecraftClient.getInstance();
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (client.player == null || client.world == null || matrices == null || consumers == null) {
         COMPANIONS.clear();
         return;
      }
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      float time = (float)((now / 1.0E9) % 3600.0);
      float tickDelta = client.getRenderTickCounter().getTickProgress(false);
      boolean firstPerson = client.options.getPerspective().isFirstPerson() && !Cosmetics.showInFirstPerson;
      Camera camera = client.gameRenderer.getCamera();
      Vec3d cam = camera.getCameraPos();
      java.util.Set<Integer> seen = new java.util.HashSet<>();
      for (net.minecraft.entity.player.PlayerEntity p : client.world.getPlayers()) {
         Loadout l = CosmeticSync.loadoutFor(p);
         if (l == null || l.companion < 0 || p.isInvisible() || p.isSpectator()) continue;
         boolean pet = l.companion >= PetParts.FIRST;
         // Pets walk beside you, so they show in first person too
         if (p == client.player && firstPerson && !pet) continue;
         seen.add(p.getId());
         Vec3d pos = p.getLerpedPos(tickDelta);
         float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, p.lastBodyYaw, p.bodyYaw);
         if (pet) {
            // On the shoulder it's part of the player model (CosmeticFeatureRenderer)
            if (l.petSpot != 1) PetParts.render(matrices, consumers, client.world, p.getId(), l.companion - PetParts.FIRST, pos, bodyYaw, cam, time, dt);
            continue;
         }
         // In the color that player chose (yours for players that didn't send one)
         renderCompanion(matrices, consumers, camera, p.getId(), l.companion, pos, cam, bodyYaw, time, dt, l.tint());
      }
      COMPANIONS.keySet().retainAll(seen);
      PetParts.forget(seen);
   }

   private static void renderCompanion(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, int id, int style, Vec3d pos, Vec3d cam,
                                       float bodyYaw, float time, float dt, int accent) {
      double yaw = Math.toRadians(-bodyYaw);
      // Hovers over your right shoulder, a little behind; lags behind when you move.
      double ox = -0.85, oz = -0.35;
      Vec3d target = new Vec3d(pos.x + ox * Math.cos(yaw) + oz * Math.sin(yaw), pos.y + 2.05, pos.z - ox * Math.sin(yaw) + oz * Math.cos(yaw));
      Vec3d companionPos = COMPANIONS.get(id);
      if (companionPos == null || companionPos.squaredDistanceTo(target) > 64.0) companionPos = target;
      float k = 1.0F - (float)Math.exp(-3.5F * dt);
      companionPos = companionPos.add(target.subtract(companionPos).multiply(k));
      COMPANIONS.put(id, companionPos);
      double bob = Math.sin(time * 2.0 + id) * 0.08;

      matrices.push();
      matrices.translate(companionPos.x - cam.x, companionPos.y - cam.y + bob, companionPos.z - cam.z);
      VertexConsumer lines = consumers.getBuffer(RenderLayers.linesTranslucent());
      int lineCol = 0xE6000000 | accent;
      matrices.push();
      matrices.multiply(Q.rotationYXZ(time * 1.1F, time * 0.7F, 0.3F));
      switch (style) {
         case 1 -> GlowShapes.cube(lines, matrices.peek(), 0.13F, lineCol, 2.5F);
         case 2 -> GlowShapes.octa(lines, matrices.peek(), 0.16F, lineCol, 2.5F);
         case 3 -> {
            GlowShapes.ring(lines, matrices.peek(), 0.2F, 24, lineCol, 2.0F);
            matrices.multiply(Q.rotationX((float)Math.PI / 2));
            GlowShapes.ring(lines, matrices.peek(), 0.16F, 20, 0xB0000000 | accent, 2.0F);
         }
         default -> {
         }
      }
      matrices.pop();

      // Glow + core always face the camera.
      VertexConsumer glow = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.glow()));
      matrices.push();
      matrices.multiply(camera.getRotation());
      float pulse = 0.85F + 0.15F * (float)Math.sin(time * 3.0);
      GlowShapes.quad(glow, matrices.peek(), 0.42F * pulse, 0.42F * pulse, 0x99000000 | accent, GlowShapes.FULL_BRIGHT);
      GlowShapes.quad(glow, matrices.peek(), style == 0 ? 0.16F : 0.1F, style == 0 ? 0.16F : 0.1F, 0xFFFFFFFF, GlowShapes.FULL_BRIGHT);
      matrices.pop();
      if (style == 0) {
         // Wisp: three sparks circling the core.
         for (int i = 0; i < 3; i++) {
            double a = time * 2.4 + i * Math.PI * 2 / 3;
            matrices.push();
            matrices.translate(Math.cos(a) * 0.24, Math.sin(a * 1.3) * 0.08, Math.sin(a) * 0.24);
            matrices.multiply(camera.getRotation());
            GlowShapes.quad(glow, matrices.peek(), 0.07F, 0.07F, 0xFF000000 | accent, GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      }
      matrices.pop();
   }
}
