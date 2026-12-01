package com.voidcyan.client.mixin;

import com.voidcyan.client.module.KillEffects;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Kill Effects: the real (dying) body isn't drawn while its kill effect plays. */
@Mixin(EntityRenderManager.class)
public class KillEffectHideMixin {
   @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
   private <E extends Entity> void voidcyan$hideVictim(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
      if (KillEffects.hides(entity)) cir.setReturnValue(false);
   }
}
