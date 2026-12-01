package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.LimbParts;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your hand cosmetic on the first-person arm (drawn when the hand is empty, like the arm itself). */
@Mixin(PlayerEntityRenderer.class)
public abstract class HandCosmeticMixin {
   @Inject(method = "renderArm", at = @At("TAIL"))
   private void voidcyan$handCosmetic(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
      PlayerEntityRenderer self = (PlayerEntityRenderer)(Object)this;
      LimbParts.firstPerson(matrices, queue, light, arm, arm == ((net.minecraft.client.render.entity.model.PlayerEntityModel)self.getModel()).leftArm);
   }
}
