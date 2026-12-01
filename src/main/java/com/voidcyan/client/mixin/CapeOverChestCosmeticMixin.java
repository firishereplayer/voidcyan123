package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.cosmetic.Loadout;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A chestplate cosmetic pushes the cape back off the body like a real chestplate does. */
@Mixin(CapeFeatureRenderer.class)
public class CapeOverChestCosmeticMixin {
   @ModifyExpressionValue(
      method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/entity/feature/CapeFeatureRenderer;hasCustomModelForLayer(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;)Z",
         ordinal = 1
      )
   )
   private boolean voidcyan$chestCosmetic(boolean armor, @Local(argsOnly = true) PlayerEntityRenderState state) {
      if (armor) return true;
      Loadout l = CosmeticSync.loadoutForId(state.id);
      return l != null && l.chest >= 0;
   }
}
