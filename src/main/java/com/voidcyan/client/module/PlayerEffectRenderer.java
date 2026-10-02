package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Renders a slowly spinning magic circle flat on the ground under a player's feet. */
public final class PlayerEffectRenderer {
   private static final Identifier[] CIRCLES = {
      Identifier.of("voidcyan", "textures/misc/magic_circle.png"),
      Identifier.of("voidcyan", "textures/misc/magic_circle_hex.png"),
      Identifier.of("voidcyan", "textures/misc/magic_circle_ouro.png")
   };
   public static final String[] STYLE_NAMES = {"Arcane", "Hexagram", "Ouroboros"};
   private static final int FULL_BRIGHT = 15728880;

   private PlayerEffectRenderer() {
   }

   public static void renderAll(WorldRenderContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      VertexConsumerProvider consumers = context.consumers();
      if (client.player == null || client.world == null || consumers == null) return;

      Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
      MatrixStack matrices = context.matrices();
      float tickDelta = client.getRenderTickCounter().getTickProgress(false);
      float time = (client.world.getTime() + tickDelta) / 20.0F;
      float pulse = 0.88F + 0.12F * (float)Math.sin(time * 2.4F);
      int rgb = VoidCyanClient.playerEffectUseTheme
         ? VoidCyanClient.getPrimaryColor()
         : VoidCyanClient.playerEffectRed << 16 | VoidCyanClient.playerEffectGreen << 8 | VoidCyanClient.playerEffectBlue;
      float r = (rgb >> 16 & 255) / 255.0F;
      float g = (rgb >> 8 & 255) / 255.0F;
      float b = (rgb & 255) / 255.0F;
      float a = Math.max(0.05F, Math.min(1.0F, VoidCyanClient.playerEffectOpacity)) * pulse;
      float half = Math.max(0.4F, VoidCyanClient.playerEffectSize) / 2.0F;
      float angle = time * VoidCyanClient.playerEffectSpin * 0.9F;
      RenderLayer layer = RenderLayers.entityTranslucent(CIRCLES[Math.floorMod(VoidCyanClient.playerEffectStyle, CIRCLES.length)]);
      VertexConsumer vc = consumers.getBuffer(layer);

      for (PlayerEntity player : client.world.getPlayers()) {
         if (player.isRemoved() || !player.isAlive() || player.isSpectator()) continue;
         if (player != client.player && !VoidCyanClient.playerEffectOthers) continue;

         Vec3d pos = player.getLerpedPos(tickDelta);
         matrices.push();
         matrices.translate(pos.x - cam.x, pos.y - cam.y + 0.02, pos.z - cam.z);
         matrices.multiply(new Quaternionf().rotationY(angle));
         Matrix4f mat = matrices.peek().getPositionMatrix();
         // Top face (normal up) and a flipped bottom face so it is visible from below too.
         quad(vc, mat, half, r, g, b, a, 1.0F);
         quad(vc, mat, half, r, g, b, a, -1.0F);
         matrices.pop();
      }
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
