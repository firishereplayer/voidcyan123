package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optimize tab: clouds off (without touching your video settings). */
@Mixin(GameOptions.class)
public class OptimizeCloudsMixin {
   @Inject(method = "getCloudRenderModeValue", at = @At("RETURN"), cancellable = true)
   private void voidcyan$noClouds(CallbackInfoReturnable<CloudRenderMode> cir) {
      if (OptimizeManager.hideClouds) cir.setReturnValue(CloudRenderMode.OFF);
   }
}
