package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** Three circles that expand outward from the spot where the local player jumped. */
public final class JumpEffectRenderer {
   private static final int RINGS = 3;
   private static final float RING_DELAY = 0.2F;

   private static final class Burst {
      final double x, y, z;
      final long born;
      final int style;
      final int rgb;
      final float size;
      final float duration;

      Burst(double x, double y, double z, int style, int rgb, float size, float duration) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.born = System.currentTimeMillis();
         this.style = style;
         this.rgb = rgb;
         this.size = size;
         this.duration = duration;
      }
   }

   private static final List<Burst> BURSTS = new ArrayList<>();
   private static boolean wasOnGround = true;

   private JumpEffectRenderer() {
   }

   public static void render(WorldRenderContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      VertexConsumerProvider consumers = context.consumers();
      if (player == null || client.world == null) {
         BURSTS.clear();
         wasOnGround = true;
         return;
      }

      float tickDelta = client.getRenderTickCounter().getTickProgress(false);
      boolean onGround = player.isOnGround();
      if (wasOnGround && !onGround && player.getVelocity().y > 0.2 && !player.isTouchingWater() && !player.isGliding()) {
         Vec3d p = player.getLerpedPos(tickDelta);
         int rgb = PlayerEffectRenderer.pickColor(VoidCyanClient.jumpEffectUseTheme, VoidCyanClient.jumpEffectRed, VoidCyanClient.jumpEffectGreen, VoidCyanClient.jumpEffectBlue);
         BURSTS.add(new Burst(p.x, p.y, p.z, VoidCyanClient.jumpEffectStyle, rgb, Math.max(1.0F, VoidCyanClient.jumpEffectSize), Math.max(0.3F, VoidCyanClient.jumpEffectDuration)));
      }

      wasOnGround = onGround;
      if (BURSTS.isEmpty() || consumers == null) return;

      Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
      MatrixStack matrices = context.matrices();
      long now = System.currentTimeMillis();
      BURSTS.removeIf(b -> (now - b.born) / 1000.0F > b.duration + RING_DELAY * (RINGS - 1) + 0.05F);

      for (Burst b : BURSTS) {
         EffectStyles.Style st = EffectStyles.jump(b.style);
         boolean glows = EffectStyles.jumpGlows(b.style);
         // Neon rings: a soft translucent base so they read on bright ground, then an additive pass for the glow.
         // Each pass finishes before the next buffer is taken: switching layers ends the previous buffer.
         drawRings(b, consumers.getBuffer(RenderLayers.entityTranslucent(st.texture())), matrices, cam, now, glows ? 0.45F : 1.0F, false);
         if (glows) drawRings(b, consumers.getBuffer(RenderLayers.eyes(st.texture())), matrices, cam, now, 1.0F, true);
      }
   }

   private static void drawRings(Burst b, VertexConsumer vc, MatrixStack matrices, Vec3d cam, long now, float alphaScale, boolean additive) {
      float age = (now - b.born) / 1000.0F;
      float cr = (b.rgb >> 16 & 255) / 255.0F;
      float cg = (b.rgb >> 8 & 255) / 255.0F;
      float cb = (b.rgb & 255) / 255.0F;
      for (int i = 0; i < RINGS; i++) {
         float t = (age - i * RING_DELAY) / b.duration;
         if (t <= 0.0F || t >= 1.0F) continue;
         float ease = 1.0F - (1.0F - t) * (1.0F - t);
         float half = b.size * 0.5F * (0.12F + 0.88F * ease);
         float alpha = (float)Math.pow(1.0F - t, 1.4F) * Math.min(1.0F, t * 8.0F) * 0.95F * alphaScale;
         // Additive blending ignores alpha, so fade by darkening the color instead.
         float k = additive ? alpha : 1.0F;
         matrices.push();
         matrices.translate(b.x - cam.x, b.y - cam.y + 0.03 + i * 0.004 + (additive ? 0.002 : 0.0), b.z - cam.z);
         matrices.multiply(new Quaternionf().rotationY((i % 2 == 0 ? 1.0F : -1.0F) * t * 2.2F));
         PlayerEffectRenderer.drawFlat(vc, matrices.peek().getPositionMatrix(), half, cr * k, cg * k, cb * k, alpha);
         matrices.pop();
      }
   }
}
