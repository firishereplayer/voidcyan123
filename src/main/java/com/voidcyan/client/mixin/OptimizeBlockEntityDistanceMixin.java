package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.OptimizeManager;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Optimize tab: block entity render distance (only ever shortens vanilla's 64 blocks). */
@Mixin(BlockEntityRenderManager.class)
public class OptimizeBlockEntityDistanceMixin {
   @WrapOperation(
      method = "getRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;isInRenderDistance(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/util/math/Vec3d;)Z")
   )
   private boolean voidcyan$blockEntityDistance(BlockEntityRenderer<BlockEntity, ?> renderer, BlockEntity be, Vec3d cam, Operation<Boolean> original) {
      return original.call(renderer, be, cam) && OptimizeManager.blockEntityInRange(be, cam) && !OptimizeManager.blockEntityHidden(be, cam);
   }
}
