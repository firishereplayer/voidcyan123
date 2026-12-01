package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ShieldTweaks;
import net.minecraft.client.render.item.property.bool.UsingItemProperty;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shield Fixes: a shield keeps its lowered model until it really blocks (it can't block for 0.25 s after raising). */
@Mixin(UsingItemProperty.class)
public class UsingItemPropertyMixin {
   @Inject(method = "test", at = @At("RETURN"), cancellable = true, require = 0)
   private void voidcyan$realBlock(ItemStack stack, ClientWorld world, LivingEntity entity, int seed, ItemDisplayContext context, CallbackInfoReturnable<Boolean> cir) {
      if (cir.getReturnValueZ() && ShieldTweaks.hideUntilBlocking(entity, stack)) cir.setReturnValue(false);
   }
}
