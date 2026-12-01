package com.voidcyan.client.module.damagehearts;

import com.voidcyan.client.VoidCyanClient;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

public class HeartRenderer {
   private static final Identifier HEART_TEX = Identifier.of("voidcyan", "textures/gui/heart.png");

   public static void renderAll3D(WorldRenderContext ctx) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null && client.world != null) {
         Camera camera = client.gameRenderer.getCamera();
         if (camera != null) {
            Vec3d cameraPos = camera.getCameraPos();
            Quaternionf cameraRotation = camera.getRotation();
            MatrixStack matrices = ctx.matrices();
            VertexConsumerProvider consumers = ctx.consumers();
            if (matrices != null && consumers != null) {
               DamageHeartsModule.isEnabled = VoidCyanClient.isDamageHeartsEnabled;
               List<FloatingHeart> hearts = DamageHeartsModule.getHeartManager().getHearts();
               if (!hearts.isEmpty()) {
                  for (FloatingHeart heart : hearts) {
                     if (!(heart.alpha <= 0.01F)) {
                        double dx = heart.position.x - cameraPos.x;
                        double dy = heart.position.y - cameraPos.y;
                        double dz = heart.position.z - cameraPos.z;
                        double sqDist = dx * dx + dy * dy + dz * dz;
                        if (!(sqDist > 4096.0)) {
                           double dist = Math.sqrt(sqDist);
                           float maxOffset = (float)Math.max(0.01, dist - 0.2);
                           float offset = Math.min(0.6F, maxOffset);
                           double renderX = dx;
                           double renderY = dy;
                           double renderZ = dz;
                           float distanceScale = 1.0F;
                           if (dist > 0.001) {
                              renderX = dx - dx / dist * offset;
                              renderY = dy - dy / dist * offset;
                              renderZ = dz - dz / dist * offset;
                              distanceScale = (float)((dist - offset) / dist);
                           }

                           if (heart.number) {
                              if (DamageHeartsModule.showNumeric) {
                                 // Newer numbers sit a little nearer the camera and shrink to match, so they look the same
                                 // but always draw over older ones
                                 float fresh = 1.0F - Math.min(1.0F, Math.max(0.0F, (System.currentTimeMillis() - heart.spawnTime) / Math.max(1.0F, heart.lifetime)));
                                 double rd = Math.sqrt(renderX * renderX + renderY * renderY + renderZ * renderZ);
                                 float keep = rd > 0.5 ? (float)(1.0 - Math.min(0.35 * fresh, rd - 0.3) / rd) : 1.0F;
                                 matrices.push();
                                 matrices.translate(renderX * keep, renderY * keep, renderZ * keep);
                                 matrices.multiply(cameraRotation);
                                 float ts = 0.03F * DamageHeartsModule.numberScale * distanceScale * keep;
                                 matrices.scale(ts, -ts, ts);
                                 HitNumberRenderer.draw(matrices.peek().getPositionMatrix(), consumers, heart, DamageHeartsModule.numberStyle);
                                 matrices.pop();
                              }
                              continue;
                           }

                           matrices.push();
                           matrices.translate(renderX, renderY, renderZ);
                           matrices.multiply(cameraRotation);
                           long age = System.currentTimeMillis() - heart.spawnTime;
                           float popScale = 1.0F;
                           if (age < 150L) {
                              popScale = 1.0F + (1.0F - (float)age / 150.0F) * 0.5F;
                           }

                           float baseScale = 0.35F * heart.scale * popScale * DamageHeartsModule.heartScale * distanceScale;
                           matrices.scale(baseScale, baseScale, baseScale);
                           VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(HEART_TEX));
                           float u1 = 0.0F;
                           float v1 = 0.0F;
                           float u2 = 1.0F;
                           float v2 = 1.0F;
                           float halfSize = 0.5F;
                           Entry entry = matrices.peek();
                           vc.vertex(entry, -halfSize, -halfSize, 0.0F)
                              .color(1.0F, 1.0F, 1.0F, heart.alpha)
                              .texture(u1, v2)
                              .overlay(OverlayTexture.DEFAULT_UV)
                              .light(15728880)
                              .normal(0.0F, 1.0F, 0.0F);
                           vc.vertex(entry, halfSize, -halfSize, 0.0F)
                              .color(1.0F, 1.0F, 1.0F, heart.alpha)
                              .texture(u2, v2)
                              .overlay(OverlayTexture.DEFAULT_UV)
                              .light(15728880)
                              .normal(0.0F, 1.0F, 0.0F);
                           vc.vertex(entry, halfSize, halfSize, 0.0F)
                              .color(1.0F, 1.0F, 1.0F, heart.alpha)
                              .texture(u2, v1)
                              .overlay(OverlayTexture.DEFAULT_UV)
                              .light(15728880)
                              .normal(0.0F, 1.0F, 0.0F);
                           vc.vertex(entry, -halfSize, halfSize, 0.0F)
                              .color(1.0F, 1.0F, 1.0F, heart.alpha)
                              .texture(u1, v1)
                              .overlay(OverlayTexture.DEFAULT_UV)
                              .light(15728880)
                              .normal(0.0F, 1.0F, 0.0F);
                           matrices.pop();
                        }
                     }
                  }

                  if (consumers instanceof Immediate immediate) {
                     immediate.draw();
                  }
               }
            }
         }
      }
   }
}
