package com.voidcyan.client.mixin;

import com.voidcyan.client.module.WorldThemes;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** World themes and Drugs' rainbow land: grass, leaf and water tints (applied when chunks build, so a change rebuilds them once). */
@Mixin(BiomeColors.class)
public abstract class WorldThemeColorMixin {
   private static boolean drugs(int kind, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      if (pos == null || !com.voidcyan.client.module.Drugs.terrainActive()) return false;
      cir.setReturnValue(0xFF000000 | com.voidcyan.client.module.Drugs.terrainColor(kind, pos));
      return true;
   }

   @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true)
   private static void voidcyan$themeGrass(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      if (drugs(0, pos, cir)) return;
      if (WorldThemes.active < 0 || pos == null) return;
      int c = WorldThemes.grass(pos);
      if (c >= 0) cir.setReturnValue(0xFF000000 | c);
   }

   @Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true)
   private static void voidcyan$themeFoliage(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      if (drugs(1, pos, cir)) return;
      if (WorldThemes.active < 0 || pos == null) return;
      int c = WorldThemes.foliage(pos);
      if (c >= 0) cir.setReturnValue(0xFF000000 | c);
   }

   @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true)
   private static void voidcyan$themeWater(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      if (com.voidcyan.client.more.WorldChange.neutralTint) {
         cir.setReturnValue(0xFFFFFFFF);
         return;
      }
      if (drugs(2, pos, cir)) return;
      if (WorldThemes.active < 0 || pos == null) return;
      int c = WorldThemes.water(pos);
      if (c >= 0) cir.setReturnValue(0xFF000000 | c);
   }

   @Inject(method = "getDryFoliageColor", at = @At("HEAD"), cancellable = true)
   private static void voidcyan$themeDryFoliage(BlockRenderView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      if (drugs(1, pos, cir)) return;
      if (WorldThemes.active < 0 || pos == null) return;
      int c = WorldThemes.foliage(pos);
      if (c >= 0) cir.setReturnValue(0xFF000000 | c);
   }
}
