package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Player Effect: spinning magic circle under the player's feet, plus the jump rings and hit particles. */
public final class PlayerEffectRenderer {
   public static final int FULL_BRIGHT = 15728880;

   private PlayerEffectRenderer() {
   }

   public static void renderAll(WorldRenderContext context) {
      if (VoidCyanClient.playerEffectGround) renderGround(context);
      if (VoidCyanClient.jumpEffectEnabled) JumpEffectRenderer.render(context);
      if (VoidCyanClient.hitParticlesEnabled) HitParticleManager.render(context);
   }

   /** Theme color (works with rainbow too) or the user's own color, as 0xRRGGBB. */
   public static int pickColor(boolean useTheme, int r, int g, int b) {
      return useTheme ? VoidCyanClient.getPrimaryColor() & 0xFFFFFF : r << 16 | g << 8 | b;
   }

   private static void renderGround(WorldRenderContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      VertexConsumerProvider consumers = context.consumers();
      if (client.player == null || client.world == null || consumers == null) return;

      Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
      MatrixStack matrices = context.matrices();
      float tickDelta = client.getRenderTickCounter().getTickProgress(false);
      // Real-time clock (wrapped) instead of world time: big server world times lose float precision and stall on lag
      double secs = (System.nanoTime() % 3_600_000_000_000L) / 1.0E9;
      float time = (float)(secs % 3600.0);
      float pulse = 0.88F + 0.12F * (float)Math.sin(time * 2.4F);
      int rgb = pickColor(VoidCyanClient.playerEffectUseTheme, VoidCyanClient.playerEffectRed, VoidCyanClient.playerEffectGreen, VoidCyanClient.playerEffectBlue);
      float r = (rgb >> 16 & 255) / 255.0F;
      float g = (rgb >> 8 & 255) / 255.0F;
      float b = (rgb & 255) / 255.0F;
      float a = Math.max(0.05F, Math.min(1.0F, VoidCyanClient.playerEffectOpacity)) * pulse;
      float half = Math.max(0.4F, VoidCyanClient.playerEffectSize) / 2.0F;
      float angle = (float)((secs * VoidCyanClient.playerEffectSpin * 0.9) % (Math.PI * 2.0));
      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(EffectStyles.circle(VoidCyanClient.playerEffectStyle).texture()));

      for (PlayerEntity player : client.world.getPlayers()) {
         if (player.isRemoved() || !player.isAlive() || player.isSpectator()) continue;
         if (player != client.player && !VoidCyanClient.playerEffectOthers) continue;

         Vec3d pos = player.getLerpedPos(tickDelta);
         matrices.push();
         matrices.translate(pos.x - cam.x, pos.y - cam.y + 0.02, pos.z - cam.z);
         matrices.multiply(new Quaternionf().rotationY(angle));
         drawFlat(vc, matrices.peek().getPositionMatrix(), half, r, g, b, a);
         matrices.pop();
      }
   }

   /** A flat textured square on the XZ plane (double sided so it shows from below too). */
   public static void drawFlat(VertexConsumer vc, Matrix4f mat, float h, float r, float g, float b, float a) {
      quad(vc, mat, h, r, g, b, a, 1.0F);
      quad(vc, mat, h, r, g, b, a, -1.0F);
   }

   private static void quad(VertexConsumer vc, Matrix4f mat, float h, float r, float g, float b, float a, float ny) {
      float s = ny > 0 ? 1.0F : -1.0F;
      vertex(vc, mat, -h, -h * s, 0.0F, 0.0F, r, g, b, a, ny);
      vertex(vc, mat, -h, h * s, 0.0F, 1.0F, r, g, b, a, ny);
      vertex(vc, mat, h, h * s, 1.0F, 1.0F, r, g, b, a, ny);
      vertex(vc, mat, h, -h * s, 1.0F, 0.0F, r, g, b, a, ny);
   }

   private static void vertex(VertexConsumer vc, Matrix4f mat, float x, float z, float u, float v, float r, float g, float b, float a, float ny) {
      vc.vertex(mat, x, 0.0F, z).color(r, g, b, a).texture(u, v).overlay(0, 10).light(FULL_BRIGHT).normal(0.0F, ny, 0.0F);
   }
}
