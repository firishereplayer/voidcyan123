package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.mixin.accessor.PlayerLikeEntityAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Watches other players' skin-layer byte for VoidCyan's bit (see CosmeticSync). */
@Mixin(Entity.class)
public class SyncTrackedDataMixin {
   @Inject(method = "onTrackedDataSet", at = @At("HEAD"))
   private void voidcyan$parts(TrackedData<?> data, CallbackInfo ci) {
      if (!((Object)this instanceof PlayerEntity p) || data != PlayerLikeEntityAccessor.voidcyan$partsId()) return;
      if (p.getEntityWorld() == null || !p.getEntityWorld().isClient()) return;
      CosmeticSync.onParts(p, p.getDataTracker().get(PlayerLikeEntityAccessor.voidcyan$partsId()));
   }
}
