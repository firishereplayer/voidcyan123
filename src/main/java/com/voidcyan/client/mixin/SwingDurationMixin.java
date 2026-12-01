package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item Animations "Swing Duration": makes your own swing animation slower or faster (visual only). */
@Mixin(LivingEntity.class)
public class SwingDurationMixin {
   @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
   private void voidcyan$swingDuration(CallbackInfoReturnable<Integer> cir) {
      if (!VoidCyanClient.isItemAnimationsEnabled || VoidCyanClient.itemAnimationSwingDuration == 100) return;
      if ((Object)this != MinecraftClient.getInstance().player) return;
      cir.setReturnValue(Math.max(1, Math.round(cir.getReturnValue() * VoidCyanClient.itemAnimationSwingDuration / 100.0F)));
   }
}
