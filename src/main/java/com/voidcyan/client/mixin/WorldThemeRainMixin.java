package com.voidcyan.client.mixin;

import com.voidcyan.client.module.WorldThemes;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rainy Day theme: it is always storming on your screen (the server weather is untouched). */
@Mixin(World.class)
public abstract class WorldThemeRainMixin {
   @Inject(method = "getRainGradient", at = @At("RETURN"), cancellable = true)
   private void voidcyan$forceRain(float delta, CallbackInfoReturnable<Float> cir) {
      if (WorldThemes.forceRain() && (Object)this instanceof ClientWorld) cir.setReturnValue(1.0F);
   }

   /** Storm darkness too, so the sky and the world go gloomy like a real downpour. */
   @Inject(method = "getThunderGradient", at = @At("RETURN"), cancellable = true)
   private void voidcyan$gloom(float delta, CallbackInfoReturnable<Float> cir) {
      if (WorldThemes.forceRain() && (Object)this instanceof ClientWorld) cir.setReturnValue(Math.max(cir.getReturnValueF(), 0.85F));
   }
}
