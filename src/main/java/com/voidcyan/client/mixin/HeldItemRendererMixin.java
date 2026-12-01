package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ItemAnimations;
import com.voidcyan.client.module.ShieldTweaks;
import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HeldItemRenderer.class})
public class HeldItemRendererMixin {
   @Inject(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;push()V",
         shift = Shift.AFTER
      )},
      cancellable = false
   )
   private void onAfterMatrixPush(
      AbstractClientPlayerEntity player,
      float tickProgress,
      float pitch,
      Hand hand,
      float swingProgress,
      ItemStack item,
      float equipProgress,
      MatrixStack matrices,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      com.voidcyan.client.FeatureModules.applyBlockHit(player, hand, item, matrices);
      // Low Shield: move / shrink your shield out of the way (toward the screen edge for positive side values)
      if (VisualTweaks.lowShield && ShieldTweaks.isShield(item)) {
         Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
         float side = arm == Arm.RIGHT ? 1.0F : -1.0F;
         matrices.translate(side * VisualTweaks.shieldSide * 0.006F, VisualTweaks.shieldHeight * 0.006F, 0.0F);
         float s = Math.max(30, Math.min(200, VisualTweaks.shieldScale)) / 100.0F;
         if (s != 1.0F) matrices.scale(s, s, s);
      }

      boolean isMainHand = hand == Hand.MAIN_HAND;
      // The View Model module switch turns it on; the per-hand switches pick which hands it moves
      boolean vmEnabled = VoidCyanClient.isViewModelEnabled && (isMainHand ? VoidCyanClient.isMainHandViewModelEnabled : VoidCyanClient.isOffHandViewModelEnabled);
      if (vmEnabled) {
         String itemId = Registries.ITEM.getId(item.getItem()).toString();
         // An item override is used while its Override switch is on; otherwise the hand values apply
         VoidCyanClient.ViewModelSettings settings = (isMainHand ? VoidCyanClient.mainHandItemOverrides : VoidCyanClient.offHandItemOverrides).get(itemId);
         if (settings == null || !settings.enabled) {
            settings = isMainHand ? VoidCyanClient.mainHandGlobal : VoidCyanClient.offHandGlobal;
         }

         if (settings.enabled) {
            matrices.translate(settings.x, settings.y, settings.z);
            if (settings.rotX != 0.0F) {
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(settings.rotX));
            }

            if (settings.rotY != 0.0F) {
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(settings.rotY));
            }

            if (settings.rotZ != 0.0F) {
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(settings.rotZ));
            }

            if (settings.scale != 1.0F) {
               matrices.scale(settings.scale, settings.scale, settings.scale);
            }
         }
      }
   }

   @WrapOperation(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V",
         ordinal = 2
      )}
   )
   private void onSwingArm(
      HeldItemRenderer instance,
      float swingProgress,
      MatrixStack matrices,
      int armX,
      Arm arm,
      Operation<Void> original,
      @Local(ordinal = 0,argsOnly = true) AbstractClientPlayerEntity player,
      @Local(ordinal = 0,argsOnly = true) Hand hand,
      @Local(ordinal = 3,argsOnly = true) float equipProgress
   ) {
      if (!VoidCyanClient.isItemAnimationsEnabled || VoidCyanClient.itemAnimationMode == 0) {
         original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
      } else if (hand != Hand.MAIN_HAND) {
         original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
      } else {
         int i = arm == Arm.RIGHT ? 1 : -1;
         float baseY = -0.52F + equipProgress * -0.6F;
         matrices.translate(-i * 0.56F, -baseY, 0.72F);
         boolean animated = ItemAnimations.applyAnimation(matrices, i, swingProgress);
         if (!animated) {
            matrices.translate(i * 0.56F, baseY, -0.72F);
            original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
         }
      }
   }
}
