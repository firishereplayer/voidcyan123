package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ShieldTweaks;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shield Fixes: in third person the arm only takes the blocking pose once the shield really blocks. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerArmPoseMixin {
   @Inject(
      method = "getArmPose(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/Hand;)Lnet/minecraft/client/render/entity/model/BipedEntityModel$ArmPose;",
      at = @At("RETURN"),
      cancellable = true,
      require = 0
   )
   private static void voidcyan$realBlockPose(PlayerLikeEntity player, ItemStack stack, Hand hand, CallbackInfoReturnable<BipedEntityModel.ArmPose> cir) {
      if (cir.getReturnValue() == BipedEntityModel.ArmPose.BLOCK && ShieldTweaks.hideUntilBlocking(player, stack)) {
         cir.setReturnValue(BipedEntityModel.ArmPose.ITEM);
      }
   }
}
