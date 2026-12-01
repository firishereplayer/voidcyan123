package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.SkinChanger;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skin Changer: your player wears the picked skin (only on your side). */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class SkinChangerMixin {
   @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
   private void voidcyan$skinChanger(CallbackInfoReturnable<SkinTextures> cir) {
      if (!SkinChanger.enabled) return;
      MinecraftClient client = MinecraftClient.getInstance();
      if (!client.isOnThread() || (Object)this != client.player) return;
      cir.setReturnValue(SkinChanger.apply(cir.getReturnValue()));
   }
}
