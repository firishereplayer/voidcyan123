package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.EntityRenderStateAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.state.ArmorStandEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
   private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V";

   @Redirect(
      method = RENDER,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/command/RenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
      )
   )
   private <S> void voidcyan$redirectSubmitModel(
      RenderCommandQueue queue,
      Model<? super S> model,
      S state,
      MatrixStack matrices,
      RenderLayer renderLayer,
      int light,
      int overlay,
      int color,
      Sprite sprite,
      int outlineColor,
      ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlayCommand
   ) {
      if (VoidCyanClient.playerModelHideArmor
         && com.voidcyan.client.util.PlayerModelManager.isFeatureEnabled()
         && com.voidcyan.client.util.PlayerModelManager.hasModel()
         && state instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState ps) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.player != null && (ps.id == mc.player.getId() || VoidCyanClient.playerModelOthers)) return;
      }

      // The armor layers were swapped to overlay-capable ones (below) when a color applies; point them at its row
      int row = voidcyan$armorRow(state);
      int finalOverlay = row >= 0 ? OverlayTexture.packUv(OverlayTexture.getU(0.0F), row) : overlay;
      queue.submitModel(model, state, matrices, renderLayer, light, finalOverlay, color, sprite, outlineColor, crumblingOverlayCommand);
   }

   /** Overlay row for this entity's armor this frame, or -1 for none. */
   @Unique
   private static int voidcyan$armorRow(Object state) {
      if (!(state instanceof EntityRenderStateAccessor accessor)) return -1;
      int id = accessor.voidcyan$getEntityId();
      if (id == -1) return -1;
      boolean hurt = state instanceof LivingEntityRenderState ls && ls.hurt;
      return VoidCyanClient.overlayRowFor(id, hurt, true, state instanceof ArmorStandEntityRenderState);
   }

   /*
    * Vanilla's armor shaders are built without the color overlay (armor never flashes red), so a tint can't show on them.
    * While a color applies, the armor and its trim are drawn with the regular entity layer, which has the overlay.
    */

   @WrapOperation(
      method = RENDER,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayers;armorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;")
   )
   private RenderLayer voidcyan$tintableArmor(Identifier texture, Operation<RenderLayer> original, @Local(argsOnly = true) Object state) {
      return voidcyan$armorRow(state) >= 0 ? RenderLayers.entityCutoutNoCull(texture) : original.call(texture);
   }

   @WrapOperation(
      method = RENDER,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TexturedRenderLayers;getArmorTrims(Z)Lnet/minecraft/client/render/RenderLayer;")
   )
   private RenderLayer voidcyan$tintableTrim(boolean decal, Operation<RenderLayer> original, @Local(argsOnly = true) Object state) {
      return voidcyan$armorRow(state) >= 0 ? RenderLayers.entityCutoutNoCull(TexturedRenderLayers.ARMOR_TRIMS_ATLAS_TEXTURE) : original.call(decal);
   }
}
