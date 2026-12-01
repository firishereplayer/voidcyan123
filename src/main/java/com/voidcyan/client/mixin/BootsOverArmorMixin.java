package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.cosmetic.Cosmetics;
import com.voidcyan.client.cosmetic.Loadout;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Helmet, chestplate, leggings and boot cosmetics show instead of the real armor piece (Cosmetics Over Armor in the wardrobe settings). */
@Mixin(EquipmentRenderer.class)
public class BootsOverArmorMixin {
   @Inject(
      method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void voidcyan$bootsCosmetic(EquipmentModel.LayerType layer, RegistryKey<?> asset, Model<?> model, Object state, ItemStack stack, MatrixStack matrices,
                                       OrderedRenderCommandQueue queue, int light, Identifier texture, int outline, int color, CallbackInfo ci) {
      if (!Cosmetics.overArmor || !(state instanceof PlayerEntityRenderState ps)) return;
      // Only the armor layers: an elytra is a chest item too
      if (layer != EquipmentModel.LayerType.HUMANOID && layer != EquipmentModel.LayerType.HUMANOID_LEGGINGS) return;
      EquippableComponent eq = stack.get(DataComponentTypes.EQUIPPABLE);
      if (eq == null) return;
      Loadout l = CosmeticSync.loadoutForId(ps.id);
      if (l == null) return;
      int worn = switch (eq.slot()) {
         case HEAD -> l.helmet;
         case CHEST -> l.chest;
         case LEGS -> l.legs;
         case FEET -> l.boots;
         default -> -1;
      };
      if (worn >= 0) ci.cancel();
   }
}
