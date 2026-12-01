package com.voidcyan.client.mixin;

import com.voidcyan.client.module.WorldThemes;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World themes that swap how blocks look (client only; the blocks themselves don't change):
 * Sunflower Field draws every flower as a sunflower, Winter turns grass snowy and small plants into snow,
 * Autumn Woods turns grass plants into fallen leaves.
 */
@Mixin(BlockModels.class)
public abstract class WorldThemeModelMixin {
   @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
   private void voidcyan$themeModels(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
      if (com.voidcyan.client.more.WorldChange.sunflowerGrass && state != null && !state.isOf(Blocks.SUNFLOWER)) {
         BlockModels me = (BlockModels)(Object)this;
         if (state.isIn(BlockTags.SMALL_FLOWERS) || state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.FERN) || state.isOf(Blocks.BUSH)) {
            cir.setReturnValue(me.getModel(Blocks.SUNFLOWER.getDefaultState().with(TallPlantBlock.HALF, DoubleBlockHalf.UPPER)));
            return;
         }
         if (state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.LARGE_FERN) || state.isOf(Blocks.LILAC) || state.isOf(Blocks.ROSE_BUSH) || state.isOf(Blocks.PEONY)) {
            cir.setReturnValue(me.getModel(Blocks.SUNFLOWER.getDefaultState().with(TallPlantBlock.HALF, state.get(TallPlantBlock.HALF))));
            return;
         }
      }
      int theme = WorldThemes.active;
      if (theme < 0 || state == null) return;
      BlockModels self = (BlockModels)(Object)this;
      if (theme == WorldThemes.SUNFLOWER) {
         if (state.isOf(Blocks.SUNFLOWER)) return;
         if (state.isIn(BlockTags.SMALL_FLOWERS)) {
            // A one-block flower becomes the flower head half of a sunflower.
            cir.setReturnValue(self.getModel(Blocks.SUNFLOWER.getDefaultState().with(TallPlantBlock.HALF, DoubleBlockHalf.UPPER)));
         } else if (state.isOf(Blocks.LILAC) || state.isOf(Blocks.ROSE_BUSH) || state.isOf(Blocks.PEONY)) {
            cir.setReturnValue(self.getModel(Blocks.SUNFLOWER.getDefaultState().with(TallPlantBlock.HALF, state.get(TallPlantBlock.HALF))));
         }
      } else if (theme == WorldThemes.WINTER) {
         if (state.contains(Properties.SNOWY) && !state.get(Properties.SNOWY)) {
            // Grass, podzol and mycelium get their snow-covered look
            cir.setReturnValue(self.getModel(state.with(Properties.SNOWY, true)));
         } else if (groundPlant(state)) {
            cir.setReturnValue(self.getModel(Blocks.SNOW.getDefaultState().with(SnowBlock.LAYERS, 2)));
         }
      } else if (theme == WorldThemes.AUTUMN_WOODS) {
         if (state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.FERN) || state.isOf(Blocks.SHORT_DRY_GRASS) || state.isOf(Blocks.BUSH)) {
            BlockState litter = Blocks.LEAF_LITTER.getDefaultState();
            if (litter.contains(Properties.SEGMENT_AMOUNT)) litter = litter.with(Properties.SEGMENT_AMOUNT, 4);
            cir.setReturnValue(self.getModel(litter));
         }
      }
   }

   /** One-block plants that sit on the ground: buried by snow in Winter. */
   private static boolean groundPlant(BlockState s) {
      return s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.FERN) || s.isOf(Blocks.DEAD_BUSH) || s.isOf(Blocks.SHORT_DRY_GRASS) || s.isOf(Blocks.BUSH)
         || s.isOf(Blocks.LEAF_LITTER) || s.isOf(Blocks.PINK_PETALS) || s.isOf(Blocks.WILDFLOWERS) || s.isIn(BlockTags.SMALL_FLOWERS);
   }
}
