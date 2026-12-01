package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ShaderFx;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand Shader: recolors everything HeldItemRenderer submits while ShaderFx.inHand is set. */
@Mixin(BatchingRenderCommandQueue.class)
public abstract class ShaderQueueMixin {
   @Inject(method = "submitItem", at = @At("HEAD"), cancellable = true)
   private void voidcyan$shadeItem(
      MatrixStack matrices, ItemDisplayContext ctx, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads,
      RenderLayer layer, ItemRenderState.Glint glint, CallbackInfo ci
   ) {
      if (ShaderFx.handActive() && VoidCyanClient.handShaderItems) {
         ci.cancel();
         ShaderFx.submitItem((RenderCommandQueue)(Object)this, matrices, light, overlay, tints, quads, layer);
      }
   }

   @Inject(method = "submitModel", at = @At("HEAD"))
   private <S> void voidcyan$outlineModel(
      Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int light, int overlay, int tint, Sprite sprite, int outline,
      ModelCommandRenderer.CrumblingOverlayCommand crumbling, CallbackInfo ci
   ) {
      ShaderFx.outlinePart((RenderCommandQueue)(Object)this, matrices, model.getRootPart(), false);
   }

   @Inject(method = "submitModelPart", at = @At("HEAD"), cancellable = true)
   private void voidcyan$shadeArmPart(
      ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay, Sprite sprite, boolean sheeted, boolean glint, int tint,
      ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline, CallbackInfo ci
   ) {
      if (ShaderFx.submitArm((RenderCommandQueue)(Object)this, matrices, part, light)) ci.cancel();
   }

   @ModifyVariable(method = "submitModel", at = @At("HEAD"), argsOnly = true, ordinal = 2)
   private int voidcyan$shadeModel(int tint) {
      return ShaderFx.tint(tint, false);
   }

   @ModifyVariable(method = "submitModel", at = @At("HEAD"), argsOnly = true)
   private RenderLayer voidcyan$fillModel(RenderLayer layer) {
      return ShaderFx.layer(layer, false);
   }

   @ModifyVariable(method = "submitModelPart", at = @At("HEAD"), argsOnly = true, ordinal = 2)
   private int voidcyan$shadeArm(int tint) {
      return ShaderFx.tint(tint, true);
   }

   @ModifyVariable(method = "submitModelPart", at = @At("HEAD"), argsOnly = true)
   private RenderLayer voidcyan$fillArm(RenderLayer layer) {
      return ShaderFx.layer(layer, true);
   }
}
