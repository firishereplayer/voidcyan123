package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize tab: max new particles per tick (every particle, from any source, goes through here). */
@Mixin(ParticleManager.class)
public class OptimizeParticleCapMixin {
   @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
   private void voidcyan$particleCap(Particle particle, CallbackInfo ci) {
      if (!com.voidcyan.client.cosmetic.DemonAura.spawning && !OptimizeManager.allowParticle()) ci.cancel();
   }
}
