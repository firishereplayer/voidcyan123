package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor Hider: skips the chosen armor pieces. */
@Mixin(ArmorFeatureRenderer.class)
public class MoreArmorHiderMixin {
   @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$hideArmor(
      MatrixStack matrices, OrderedRenderCommandQueue queue, ItemStack stack, EquipmentSlot slot, int light, BipedEntityRenderState state, CallbackInfo ci
   ) {
      if (MoreModules.hideArmor(state, slot)) ci.cancel();
   }
}
