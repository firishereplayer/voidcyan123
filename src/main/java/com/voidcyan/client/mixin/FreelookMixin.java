package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Mouse.class})
public class FreelookMixin {
   /** Auto freelook in a container: the cursor position turns the camera around you (runs every frame; updateMouse doesn't while a screen is open). */
   @Inject(method = "tick", at = @At("HEAD"))
   private void voidcyan$followCursor(CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!VoidCyanClient.freelookAuto || !VoidCyanClient.freelookAutoFollow || mc.currentScreen == null || mc.getWindow() == null) return;
      Mouse mouse = (Mouse)(Object)this;
      double nx = mouse.getX() / Math.max(1, mc.getWindow().getWidth()) * 2.0 - 1.0;
      double ny = mouse.getY() / Math.max(1, mc.getWindow().getHeight()) * 2.0 - 1.0;
      VoidCyanClient.freelookYaw = VoidCyanClient.freelookAutoBaseYaw + (float)(nx * 70.0);
      VoidCyanClient.freelookPitch = Math.max(-90.0F, Math.min(90.0F, VoidCyanClient.freelookAutoBasePitch + (float)(ny * 35.0)));
   }

   @Shadow
   private double cursorDeltaX;
   @Shadow
   private double cursorDeltaY;

   @Inject(
      method = {"updateMouse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onUpdateMouse(double timeDelta, CallbackInfo ci) {
      // The benchmark keeps the view still so every scene shows the same thing
      if (com.voidcyan.client.module.Benchmark.running()) {
         this.cursorDeltaX = 0.0;
         this.cursorDeltaY = 0.0;
         ci.cancel();
         return;
      }
      if (VoidCyanClient.isFreelookEnabled || com.voidcyan.client.cosmetic.Emotes.freeCam()) {
         if (VoidCyanClient.freelookActive || com.voidcyan.client.cosmetic.Emotes.freeCam()) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
               double cursorDeltaX = this.cursorDeltaX;
               double cursorDeltaY = this.cursorDeltaY;
               double sensitivity = (Double)client.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
               double scale = sensitivity * sensitivity * sensitivity * 8.0 * 0.15;
               VoidCyanClient.freelookYaw += (float)(cursorDeltaX * scale);
               VoidCyanClient.freelookPitch += (float)(cursorDeltaY * scale);
               VoidCyanClient.freelookPitch = Math.max(-90.0F, Math.min(90.0F, VoidCyanClient.freelookPitch));
               this.cursorDeltaX = 0.0;
               this.cursorDeltaY = 0.0;
               ci.cancel();
            }
         }
      }
   }
}
