package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optimize Chest Lids: chests and ender chests stay closed (no opening animation). */
@Mixin({ChestBlockEntity.class, EnderChestBlockEntity.class})
public class OptimizeChestLidMixin {
   @Inject(method = "getAnimationProgress", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noLidAnimation(float tickDelta, CallbackInfoReturnable<Float> cir) {
      if (OptimizeManager.optimizeChestLids) cir.setReturnValue(0.0F);
   }
}
