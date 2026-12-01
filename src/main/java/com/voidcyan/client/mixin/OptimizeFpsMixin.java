package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optimize tab: unfocused FPS cap. */
@Mixin(InactivityFpsLimiter.class)
public class OptimizeFpsMixin {
   @Inject(method = "update", at = @At("RETURN"), cancellable = true)
   private void voidcyan$unfocusedFps(CallbackInfoReturnable<Integer> cir) {
      int cap = OptimizeManager.unfocusedFps;
      if (cap > 0 && !MinecraftClient.getInstance().isWindowFocused()) cir.setReturnValue(Math.min(cir.getReturnValue(), cap));
      // AFK: no input for 30s
      int afk = OptimizeManager.afkFps;
      if (afk > 0 && OptimizeManager.isAfk()) cir.setReturnValue(Math.min(cir.getReturnValue(), afk));
   }

   /** Any keyboard / mouse input resets the AFK timer. */
   @Inject(method = "onInput", at = @At("HEAD"))
   private void voidcyan$input(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
      OptimizeManager.lastInputAt = System.currentTimeMillis();
   }

}
