package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.render.WeatherRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize tab "Hide Weather": no rain/snow drawn, and no rain splashes or rain sounds. */
@Mixin(WeatherRendering.class)
public class OptimizeWeatherMixin {
   @Inject(method = "renderPrecipitation", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noPrecipitation(CallbackInfo ci) {
      if (OptimizeManager.hideWeather) ci.cancel();
   }

   @Inject(method = "addParticlesAndSound", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noRainParticles(CallbackInfo ci) {
      if (OptimizeManager.hideWeather) ci.cancel();
   }
}
