package com.voidcyan.client.mixin;

import com.voidcyan.client.module.HudAnim;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** HUD Animations: fades whatever a HUD element draws while it animates in or out (HudAnim.alpha, normally 1). */
@Mixin(DrawContext.class)
public class HudAnimAlphaMixin {
   @ModifyVariable(
      method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;IIIIILjava/lang/Integer;)V",
      at = @At("HEAD"), argsOnly = true, ordinal = 4
   )
   private int voidcyan$fillAlpha(int color) {
      return HudAnim.mulAlpha(color);
   }

   @ModifyVariable(
      method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;IIIIILjava/lang/Integer;)V",
      at = @At("HEAD"), argsOnly = true
   )
   private Integer voidcyan$fillAlpha2(Integer color) {
      return color == null || HudAnim.alpha >= 1.0F ? color : Integer.valueOf(HudAnim.mulAlpha(color));
   }

   @ModifyVariable(
      method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V",
      at = @At("HEAD"), argsOnly = true, ordinal = 2
   )
   private int voidcyan$textAlpha(int color) {
      return HudAnim.mulAlpha(color);
   }

   @ModifyVariable(
      method = "drawTexturedQuad(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/textures/GpuTextureView;Lnet/minecraft/client/gl/GpuSampler;IIIIFFFFI)V",
      at = @At("HEAD"), argsOnly = true, ordinal = 4
   )
   private int voidcyan$quadAlpha(int color) {
      return HudAnim.mulAlpha(color);
   }

   @ModifyVariable(
      method = "drawTiledTexturedQuad(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/textures/GpuTextureView;Lnet/minecraft/client/gl/GpuSampler;IIIIIIFFFFI)V",
      at = @At("HEAD"), argsOnly = true, ordinal = 6
   )
   private int voidcyan$tiledAlpha(int color) {
      return HudAnim.mulAlpha(color);
   }
}
