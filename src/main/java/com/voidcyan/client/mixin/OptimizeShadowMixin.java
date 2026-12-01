package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize Shadows: entities skip their ground shadow. */
@Mixin(EntityRenderer.class)
public class OptimizeShadowMixin {
   @Inject(method = "updateShadow(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;)V", at = @At("TAIL"))
   private void voidcyan$noShadow(Entity entity, EntityRenderState state, CallbackInfo ci) {
      if (OptimizeManager.optimizeShadows) {
         state.shadowRadius = 0.0F;
         state.shadowPieces.clear();
      }
   }
}
