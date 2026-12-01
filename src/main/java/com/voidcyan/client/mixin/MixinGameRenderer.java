package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {GameRenderer.class},
   priority = 1100
)
public class MixinGameRenderer {
   @Shadow
   private float fovMultiplier;
   @Shadow
   private float lastFovMultiplier;

   @Inject(
      method = {"getFov"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void getZoomFov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
      float fov = cir.getReturnValueF();
      if (changingFov && VoidCyanClient.isCustomFovEnabled) {
         float base = net.minecraft.client.MinecraftClient.getInstance().options.getFov().getValue();
         float mult = net.minecraft.util.math.MathHelper.lerp(tickDelta, this.lastFovMultiplier, this.fovMultiplier);
         // What vanilla put on top of the FOV setting: sprint / speed / bow (mult), then underwater / death (rest)
         float rest = base * mult > 0.0F ? fov / (base * mult) : 1.0F;
         float dyn = VisualTweaks.dynamicFov ? 1.0F + (mult - 1.0F) * VisualTweaks.dynamicFovStrength / 100.0F : 1.0F;
         fov = VoidCyanClient.customFov * dyn * (VisualTweaks.fovEffects ? rest : 1.0F);
         cir.setReturnValue(fov);
      } else if (!changingFov && VisualTweaks.handFov) {
         // Held item and screen overlays (vanilla always draws them at 70)
         fov = VisualTweaks.handFovValue;
         cir.setReturnValue(fov);
      }

      if (VoidCyanClient.isZoomEnabled) {
         long nowNs = System.nanoTime();
         double dt = voidcyan$lastZoomNs == 0L ? 0.016 : Math.min(0.1, (nowNs - voidcyan$lastZoomNs) / 1.0E9);
         voidcyan$lastZoomNs = nowNs;
         double target = com.voidcyan.client.FeatureModules.zoomTarget(Math.max(2.0, VoidCyanClient.zoomLevel), VoidCyanClient.zoomActive, dt);
         double cur = Math.max(1.0, VoidCyanClient.currentZoomMultiplier);
         if (VoidCyanClient.zoomSmoothAnimation) {
            double speed = Math.max(0.01, Math.min(1.0, VoidCyanClient.zoomAnimationSpeed));
            // Interpolate in log space so 1x -> 1000x feels even.
            double next = Math.exp(Math.log(cur) + (Math.log(target) - Math.log(cur)) * speed);
            VoidCyanClient.currentZoomMultiplier = Math.abs(Math.log(target) - Math.log(next)) < 0.002 ? target : next;
         } else {
            VoidCyanClient.currentZoomMultiplier = target;
         }

         if (VoidCyanClient.currentZoomMultiplier > 1.001) {
            cir.setReturnValue(Math.max(0.05F, (float)(fov / VoidCyanClient.currentZoomMultiplier)));
         }
      } else {
         VoidCyanClient.currentZoomMultiplier = 1.0;
      }

      float trip = com.voidcyan.client.module.Drugs.fovScale();
      if (trip != 1.0F) cir.setReturnValue(cir.getReturnValueF() * trip);
   }

   private static long voidcyan$lastZoomNs = 0L;

   /** Dev screenshot test: take pending screenshots once the frame is fully drawn (also right under VulkanMod). */
   @Inject(method = "render", at = @At("TAIL"), require = 0)
   private void voidcyan$frameEnd(net.minecraft.client.render.RenderTickCounter counter, boolean tick, CallbackInfo ci) {
      com.voidcyan.client.screen.UiShotTest.frameEnd();
      com.voidcyan.client.screen.PerfTest.frameEnd();
      com.voidcyan.client.module.Benchmark.frameEnd();
   }

   /** Counts frames so motion blur runs once per frame whichever hook reaches it first. */
   @Inject(method = "render", at = @At("HEAD"), require = 0)
   private void voidcyan$frameStart(net.minecraft.client.render.RenderTickCounter counter, boolean tick, CallbackInfo ci) {
      com.voidcyan.client.MotionBlurRenderer.frame++;
   }

   /**
    * Motion blur after the world, before the hand. This is vanilla code that renderers like VulkanMod keep, unlike
    * Fabric's end-of-world event, which they can skip.
    */
   @Inject(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderHand(FZLorg/joml/Matrix4f;)V"), require = 0)
   private void voidcyan$motionBlur(net.minecraft.client.render.RenderTickCounter counter, CallbackInfo ci) {
      com.voidcyan.client.MotionBlurRenderer.capture();
   }

   @Inject(
      method = {"tiltViewWhenHurt"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onTiltViewWhenHurt(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
      // Drugs: the screen sways and stretches (before Hurtcam may skip the rest)
      com.voidcyan.client.module.Drugs.wobble(matrices);
      com.voidcyan.client.more.MoreModules.shake(matrices, tickDelta);
      if (com.voidcyan.client.more.MoreModules.hurtCam(matrices, tickDelta)) {
         ci.cancel();
         return;
      }
      if (!VoidCyanClient.isHurtcamEnabled) {
         ci.cancel();
      }
   }
}
