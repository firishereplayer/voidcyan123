package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.CosmeticSync;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The V badge in front of the name tag of players who run VoidCyan. */
@Mixin(EntityRenderer.class)
public class VoidCyanBadgeMixin {
   @Inject(method = "updateRenderState", at = @At("TAIL"))
   private void voidcyan$badge(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo ci) {
      if (state.displayName != null && entity instanceof PlayerEntity p && CosmeticSync.showBadges && CosmeticSync.isVoidCyan(p)) {
         state.displayName = CosmeticSync.withBadge(state.displayName);
      }
   }
}
