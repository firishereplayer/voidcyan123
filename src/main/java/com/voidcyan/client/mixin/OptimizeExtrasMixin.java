package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize tab: hides block break / mining particles and explosion particles. */
@Mixin(ClientWorld.class)
public class OptimizeExtrasMixin {
   @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noBreakParticles(BlockPos pos, net.minecraft.block.BlockState state, CallbackInfo ci) {
      if (OptimizeManager.hideBlockParticles) ci.cancel();
   }

   @Inject(method = "spawnBlockBreakingParticle", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noMiningParticles(BlockPos pos, Direction direction, CallbackInfo ci) {
      if (OptimizeManager.hideBlockParticles) ci.cancel();
   }

   /** Explosion debris (the blocks flying out). */
   @Inject(method = "addBlockParticleEffects", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noExplosionDebris(CallbackInfo ci) {
      if (OptimizeManager.hideExplosionParticles) ci.cancel();
   }

   @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;ZZDDDDDD)V", at = @At("HEAD"), cancellable = true)
   private void voidcyan$noExplosionParticles(ParticleEffect effect, boolean force, boolean canSpawnOnMinimal, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
      if (OptimizeManager.hideExplosionParticles && (effect.getType() == ParticleTypes.EXPLOSION || effect.getType() == ParticleTypes.EXPLOSION_EMITTER)) ci.cancel();
      else if (!OptimizeManager.particleInRange(x, y, z)) ci.cancel();
   }
}
