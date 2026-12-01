package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.Animations;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animation packs: poses your model (and the wardrobe stage's) after vanilla has. */
@Mixin(PlayerEntityModel.class)
public class PlayerAnimMixin {
   @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
   private void voidcyan$animationPack(PlayerEntityRenderState state, CallbackInfo ci) {
      if (com.voidcyan.client.cosmetic.Emotes.applies(state)) com.voidcyan.client.cosmetic.Emotes.apply((PlayerEntityModel)(Object)this, state);
      else Animations.apply((PlayerEntityModel)(Object)this, state);
      com.voidcyan.client.cosmetic.Transform.pose((PlayerEntityModel)(Object)this, state);
   }
}
