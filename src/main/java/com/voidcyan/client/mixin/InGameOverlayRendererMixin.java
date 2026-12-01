package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({InGameOverlayRenderer.class})
public class InGameOverlayRendererMixin {
   /** Fire overlay: off, or Low Fire (moved down by a number of GUI pixels and resized). */
   @WrapMethod(method = "renderFireOverlay")
   private static void voidcyan$fireOverlay(MatrixStack matrices, VertexConsumerProvider vertexConsumers, Sprite sprite, Operation<Void> original) {
      if (!VoidCyanClient.isFireEnabled) return;
      if (!VisualTweaks.lowFire) {
         original.call(matrices, vertexConsumers, sprite);
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      // The flames are drawn half a block in front of the camera with the hand projection (70 degrees, or Hand FOV):
      // one GUI pixel there is tan(fov / 2) / scaled height
      double fov = Math.toRadians(VisualTweaks.handFov ? VisualTweaks.handFovValue : 70.0);
      float px = (float)(Math.tan(fov / 2.0) / Math.max(1, mc.getWindow().getScaledHeight()));
      float s = Math.max(20, Math.min(200, VisualTweaks.fireScale)) / 100.0F;
      matrices.push();
      // Scale around the bottom edge of the screen so smaller flames stay at the bottom
      float bottom = (float)Math.tan(fov / 2.0) * 0.5F;
      matrices.translate(0.0F, -VisualTweaks.fireLower * px - bottom, 0.0F);
      matrices.scale(s, s, 1.0F);
      matrices.translate(0.0F, bottom, 0.0F);
      original.call(matrices, vertexConsumers, sprite);
      matrices.pop();
   }

   /** Low Fire opacity and color (vanilla draws the flames white at 90%). */
   @WrapOperation(
      method = "renderFireOverlay",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumer;color(FFFF)Lnet/minecraft/client/render/VertexConsumer;"),
      require = 0
   )
   private static VertexConsumer voidcyan$fireColor(VertexConsumer vc, float r, float g, float b, float a, Operation<VertexConsumer> original) {
      if (VisualTweaks.lowFire) {
         a = Math.max(0, Math.min(100, VisualTweaks.fireOpacity)) / 100.0F;
         if (VisualTweaks.fireTint) {
            int c = VisualTweaks.fireTintColor;
            r *= (c >> 16 & 255) / 255.0F;
            g *= (c >> 8 & 255) / 255.0F;
            b *= (c & 255) / 255.0F;
         }
      }

      return original.call(vc, r, g, b, a);
   }

   @Inject(
      method = {"renderUnderwaterOverlay"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void onRenderUnderwaterOverlay(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
      if (!VoidCyanClient.isWaterFogEnabled) {
         ci.cancel();
      }
   }
}
