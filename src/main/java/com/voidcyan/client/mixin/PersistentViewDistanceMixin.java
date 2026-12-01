package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import com.voidcyan.client.module.PersistentChunks;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Don't Unload My Chunks: render kept/cached chunks out to your own render distance (vanilla caps it to the server's).
 * Optimize tab: View Distance Cap shortens whatever comes out of that.
 */
@Mixin(GameOptions.class)
public abstract class PersistentViewDistanceMixin {
   @Inject(method = "getClampedViewDistance", at = @At("RETURN"), cancellable = true)
   private void voidcyan$unclamp(CallbackInfoReturnable<Integer> cir) {
      int vanilla = cir.getReturnValue();
      int v = PersistentChunks.on() ? ((GameOptions)(Object)this).getViewDistance().getValue() : vanilla;
      v = OptimizeManager.capViewDistance(v);
      if (v != vanilla) cir.setReturnValue(v);
   }
}
