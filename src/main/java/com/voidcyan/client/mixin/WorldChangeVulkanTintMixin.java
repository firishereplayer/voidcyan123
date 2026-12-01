package com.voidcyan.client.mixin;

import com.voidcyan.client.more.WorldChange;
import net.minecraft.block.Block;
import net.minecraft.client.color.block.BlockColorProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World Change with VulkanMod: its chunk builder asks its own registry for a block's color provider and skips
 * BlockColors.getColor, so the same "no biome tint" answer is given here. Does nothing without VulkanMod.
 */
@Pseudo
@Mixin(targets = "net.vulkanmod.render.chunk.build.color.BlockColorRegistry")
public abstract class WorldChangeVulkanTintMixin {
   private static final BlockColorProvider VOIDCYAN$NEUTRAL = (state, world, pos, tintIndex) -> -1;

   @Inject(method = "getBlockColor", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
   private void voidcyan$neutral(Block block, CallbackInfoReturnable<BlockColorProvider> cir) {
      if (WorldChange.neutralTint && cir.getReturnValue() != null && WorldChange.bakedBlock(block)) cir.setReturnValue(VOIDCYAN$NEUTRAL);
   }
}
