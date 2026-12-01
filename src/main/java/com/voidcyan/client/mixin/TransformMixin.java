package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.Transform;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Set transformations: you rise and spin (the model and everything worn on it). */
@Mixin(LivingEntityRenderer.class)
public class TransformMixin {
   @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V",
      at = @At("TAIL"))
   private void voidcyan$transform(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight, CallbackInfo ci) {
      Transform.body(state, matrices);
   }
}
