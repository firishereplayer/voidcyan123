package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.FreelookSettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Freelook "Show Own Nametag": vanilla never labels the camera entity (you), so say yes here while freelooking. */
@Mixin(LivingEntityRenderer.class)
public class FreelookNametagMixin {
   @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
   private void voidcyan$ownNametag(LivingEntity entity, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null && entity == client.player && MinecraftClient.isHudEnabled()
         && VoidCyanClient.isFreelookEnabled && VoidCyanClient.freelookShowOwnNametag
         && (VoidCyanClient.freelookActive || client.currentScreen instanceof FreelookSettingsScreen)) {
         cir.setReturnValue(true);
      }
   }
}
