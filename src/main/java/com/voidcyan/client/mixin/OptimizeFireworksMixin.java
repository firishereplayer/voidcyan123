package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize Fireworks: skips the firework burst particles (the rockets are hidden in OptimizeEntityMixin). */
@Mixin(ClientWorld.class)
public class OptimizeFireworksMixin {
   @Inject(method = "addFireworkParticle", at = @At("HEAD"), cancellable = true)
   private void voidcyan$optimizeFireworks(CallbackInfo ci) {
      if (OptimizeManager.optimizeFireworks) ci.cancel();
   }
}
