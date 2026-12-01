package com.voidcyan.client.module;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public class ChatBubbleRenderer {
   private record Bubble(String text, long expireAt) {
   }

   private static final Map<String, Bubble> BUBBLES = new ConcurrentHashMap<>();

   public static void addMessage(String playerName, String text) {
      if (playerName == null || text == null || text.isBlank()) return;
      if (text.length() > 60) text = text.substring(0, 57) + "...";
      BUBBLES.put(playerName.toLowerCase(Locale.ROOT), new Bubble(text, System.currentTimeMillis() + 5000L));
   }

   // Matches the real profile name and the displayed (possibly NameProtect-replaced) name
   private static Bubble bubbleFor(PlayerEntity player) {
      Bubble b = BUBBLES.get(player.getGameProfile().name().toLowerCase(Locale.ROOT));
      return b != null ? b : BUBBLES.get(player.getName().getString().toLowerCase(Locale.ROOT));
   }

   public static void renderAll3D(WorldRenderContext ctx) {
      if (BUBBLES.isEmpty()) return;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null) return;
      Camera camera = client.gameRenderer.getCamera();
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (camera == null || matrices == null || consumers == null) return;
      Vec3d cameraPos = camera.getCameraPos();
      TextRenderer tr = client.textRenderer;
      long now = System.currentTimeMillis();
      float tickDelta = client.getRenderTickCounter().getTickProgress(true);

      for (PlayerEntity player : client.world.getPlayers()) {
         if (player == client.player && client.options.getPerspective().isFirstPerson()) continue;
         // Same rules as vanilla name tags: none on invisible players, and not through walls while sneaking
         if (player.isInvisibleTo(client.player)) continue;
         Bubble bubble = bubbleFor(player);
         if (bubble == null || bubble.expireAt() < now) continue;
         Vec3d pos = player.getLerpedPos(tickDelta);
         matrices.push();
         matrices.translate(pos.x - cameraPos.x, pos.y - cameraPos.y + player.getHeight() + 0.8, pos.z - cameraPos.z);
         matrices.multiply(camera.getRotation());
         // Same orientation as vanilla nametags; a negative X scale mirrors the text and it gets back-face culled
         matrices.scale(0.025F, -0.025F, 0.025F);
         Text text = Text.literal(bubble.text());
         int width = tr.getWidth(text);
         long left = bubble.expireAt() - now;
         int alpha = left < 500L ? (int)(255 * left / 500L) : 255;
         int textColor = Math.max(alpha, 8) << 24 | 0xFFFFFF;
         int bg = (int)(0x90 * alpha / 255.0F) << 24;
         if (!player.isSneaky()) {
            tr.draw(text, -width / 2.0F, 0.0F, Math.max(alpha / 4, 8) << 24 | 0xFFFFFF, false, matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.SEE_THROUGH, bg, 0xF000F0);
         }
         tr.draw(text, -width / 2.0F, 0.0F, textColor, false, matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
         matrices.pop();
      }

      BUBBLES.entrySet().removeIf(e -> e.getValue().expireAt() < now);
   }
}
