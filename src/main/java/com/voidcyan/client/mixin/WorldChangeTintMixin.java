package com.voidcyan.client.mixin;

import com.voidcyan.client.more.WorldChange;
import net.minecraft.block.BlockState;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World Change: grass, leaves, vines and the like get their color painted into the texture while a theme is on, so
 * the biome tint is turned off for them (white) instead of tinting the themed texture a second time.
 */
@Mixin(BlockColors.class)
public abstract class WorldChangeTintMixin {
   @Inject(method = "getColor", at = @At("HEAD"), cancellable = true)
   private void voidcyan$worldChangeTint(BlockState state, BlockRenderView world, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
      if (WorldChange.neutralTint && state != null && WorldChange.bakedBlock(state.getBlock())) cir.setReturnValue(-1);
   }
}
