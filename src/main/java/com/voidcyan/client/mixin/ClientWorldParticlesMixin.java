package com.voidcyan.client.mixin;

import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block break / mining particles are made directly (not through a particle effect), so "minecraft:block" is checked here. */
@Mixin(ClientWorld.class)
public class ClientWorldParticlesMixin {
   @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$breakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
      if (VisualTweaks.particleHidden(ParticleTypes.BLOCK)) ci.cancel();
   }

   @Inject(method = "spawnBlockBreakingParticle", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$miningParticles(BlockPos pos, Direction direction, CallbackInfo ci) {
      if (VisualTweaks.particleHidden(ParticleTypes.BLOCK)) ci.cancel();
   }
}
