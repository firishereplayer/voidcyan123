package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.EntityRenderStateAccessor;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntityRenderer.class})
public class HitColorMixin {
   @Inject(
      method = {"getOverlay"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private static void voidcyan$getOverlay(LivingEntityRenderState state, float whiteOverlayProgress, CallbackInfoReturnable<Integer> cir) {
      if (state instanceof EntityRenderStateAccessor accessor) {
         int id = accessor.voidcyan$getEntityId();
         if (id != -1) {
            // Totem pop / damage / hit flash / Hurt Time colors each have their own overlay row (see VoidCyanClient)
            boolean hurt = (cir.getReturnValue() >> 16 & 65535) == OverlayTexture.getV(true);
            int row = VoidCyanClient.overlayRowFor(id, hurt, false, false);
            if (row >= 0) cir.setReturnValue(OverlayTexture.packUv(OverlayTexture.getU(whiteOverlayProgress), row));
         }
      }
   }
}
