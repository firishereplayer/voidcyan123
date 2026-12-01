package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ThreeDUi;
import net.minecraft.client.Mouse;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 3D UI: the mouse position is mapped back from the turned panel, so you click the slot you see. */
@Mixin(Mouse.class)
public class ThreeDUiMouseMixin {
   @Shadow
   private double x;
   @Shadow
   private double y;

   @Inject(method = "getScaledX", at = @At("RETURN"), cancellable = true, require = 0)
   private void voidcyan$x(Window window, CallbackInfoReturnable<Double> cir) {
      if (ThreeDUi.mapsMouse()) cir.setReturnValue(ThreeDUi.flatX(cir.getReturnValueD()));
   }

   @Inject(method = "getScaledY", at = @At("RETURN"), cancellable = true, require = 0)
   private void voidcyan$y(Window window, CallbackInfoReturnable<Double> cir) {
      if (ThreeDUi.mapsMouse()) cir.setReturnValue(ThreeDUi.flatY(Mouse.scaleX(window, this.x), cir.getReturnValueD()));
   }
}
