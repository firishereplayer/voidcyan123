package com.voidcyan.client.mixin;

import com.voidcyan.client.module.WorldThemes;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Winter / Autumn draw small plants as snow or leaf litter: keep those patches on the block grid (no random offset). */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class WorldThemeOffsetMixin {
   @Inject(method = "getModelOffset", at = @At("HEAD"), cancellable = true)
   private void voidcyan$gridAligned(BlockPos pos, CallbackInfoReturnable<Vec3d> cir) {
      int theme = WorldThemes.active;
      if (theme != WorldThemes.WINTER && theme != WorldThemes.AUTUMN_WOODS) return;
      BlockState s = (BlockState)(Object)this;
      if (s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.FERN) || s.isOf(Blocks.SHORT_DRY_GRASS) || s.isOf(Blocks.BUSH)
         || theme == WorldThemes.WINTER && (s.isOf(Blocks.DEAD_BUSH) || s.isIn(BlockTags.SMALL_FLOWERS))) {
         cir.setReturnValue(Vec3d.ZERO);
      }
   }
}
