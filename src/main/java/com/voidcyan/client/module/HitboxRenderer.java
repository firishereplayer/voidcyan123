package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

public class HitboxRenderer {
   private static float crystalAlphaProgress = 0.0F;

   /** Draws only the corner brackets of the box: each of the 12 edges contributes a short segment at both ends. */
   private static void drawCorners(MatrixStack matrices, VertexConsumer vc, Box box, int color, float width, float fraction) {
      double[] xs = {box.minX, box.maxX};
      double[] ys = {box.minY, box.maxY};
      double[] zs = {box.minZ, box.maxZ};
      for (int i = 0; i < 2; i++) {
         for (int j = 0; j < 2; j++) {
            for (int k = 0; k < 2; k++) {
               double x = xs[i], y = ys[j], z = zs[k];
               double sx = i == 0 ? 1.0 : -1.0;
               double sy = j == 0 ? 1.0 : -1.0;
               double sz = k == 0 ? 1.0 : -1.0;
               segment(matrices, vc, x, y, z, x + sx * (box.maxX - box.minX) * fraction, y, z, color, width);
               segment(matrices, vc, x, y, z, x, y + sy * (box.maxY - box.minY) * fraction, z, color, width);
               segment(matrices, vc, x, y, z, x, y, z + sz * (box.maxZ - box.minZ) * fraction, color, width);
            }
         }
      }
   }

   private static void segment(MatrixStack matrices, VertexConsumer vc, double x1, double y1, double z1, double x2, double y2, double z2, int color, float width) {
      MatrixStack.Entry entry = matrices.peek();
      float nx = (float)(x2 - x1);
      float ny = (float)(y2 - y1);
      float nz = (float)(z2 - z1);
      float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (len < 1.0E-6F) return;
      nx /= len;
      ny /= len;
      nz /= len;
      vc.vertex(entry, (float)x1, (float)y1, (float)z1).color(color).normal(entry, nx, ny, nz).lineWidth(width);
      vc.vertex(entry, (float)x2, (float)y2, (float)z2).color(color).normal(entry, nx, ny, nz).lineWidth(width);
   }

   public static void renderAll(WorldRenderContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null && client.player != null) {
         if (VoidCyanClient.hitboxShowCrystal) {
            crystalAlphaProgress = crystalAlphaProgress + (1.0F - crystalAlphaProgress) * 0.18F;
            if (crystalAlphaProgress > 0.999F) {
               crystalAlphaProgress = 1.0F;
            }
         } else {
            crystalAlphaProgress = crystalAlphaProgress - crystalAlphaProgress * 0.1F;
            if (crystalAlphaProgress < 0.001F) {
               crystalAlphaProgress = 0.0F;
            }
         }

         MatrixStack matrices = context.matrices();
         VertexConsumerProvider consumers = context.consumers();
         if (consumers != null) {
            VertexConsumer vertexConsumer = consumers.getBuffer(RenderLayers.linesTranslucent());
            Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
            int a = 255;
            int r = VoidCyanClient.hitboxRed;
            int g = VoidCyanClient.hitboxGreen;
            int b = VoidCyanClient.hitboxBlue;
            int color = a << 24 | r << 16 | g << 8 | b;
            int crystalAlpha = (int)(crystalAlphaProgress * 255.0F);
            int crystalColor = crystalAlpha << 24
               | VoidCyanClient.crystalHitboxRed << 16
               | VoidCyanClient.crystalHitboxGreen << 8
               | VoidCyanClient.crystalHitboxBlue;
            float thickness = VoidCyanClient.hitboxThickness;
            boolean renderCrystals = crystalAlphaProgress > 0.0F;

            for (Entity entity : client.world.getEntities()) {
               boolean isPlayer = entity instanceof PlayerEntity;
               boolean isCrystal = entity instanceof EndCrystalEntity;
               if ((isPlayer || isCrystal && renderCrystals) && (entity != client.getCameraEntity() || !client.options.getPerspective().isFirstPerson())) {
                  double distance = entity.squaredDistanceTo(client.player);
                  double maxDistanceSquared = VoidCyanClient.customHitboxRange * VoidCyanClient.customHitboxRange;
                  if (!(distance > maxDistanceSquared)) {
                     int finalColor;
                     if (isCrystal) {
                        finalColor = crystalColor;
                     } else if (VoidCyanClient.isCustomHitboxDynamic) {
                        boolean isTargeted = false;
                        if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() == entity) {
                           isTargeted = true;
                        }

                        finalColor = isTargeted ? -65536 : -16777216;
                     } else {
                        finalColor = color;
                     }

                     Box box = entity.getBoundingBox().offset(-cameraPos.x, -cameraPos.y, -cameraPos.z);
                     if (VoidCyanClient.hitboxCornersOnly) {
                        drawCorners(matrices, vertexConsumer, box, finalColor, thickness, VoidCyanClient.hitboxCornerLength);
                     } else {
                        VoxelShape shape = VoxelShapes.cuboid(box);
                        VertexRendering.drawOutline(matrices, vertexConsumer, shape, 0.0, 0.0, 0.0, finalColor, thickness);
                     }
                  }
               }
            }
         }
      }
   }
}
