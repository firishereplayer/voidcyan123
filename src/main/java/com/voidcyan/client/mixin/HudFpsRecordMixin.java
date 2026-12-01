package com.voidcyan.client.mixin;

import com.voidcyan.client.module.HudFrameCache;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD FPS Limit: records what the HUD adds to the GUI render state so it can be replayed on the next frames. */
@Mixin(GuiRenderState.class)
public class HudFpsRecordMixin {
   @Inject(method = "createNewRootLayer", at = @At("HEAD"))
   private void voidcyan$rootLayer(CallbackInfo ci) {
      HudFrameCache.onRootLayer((GuiRenderState)(Object)this);
   }

   @Inject(method = "applyBlur", at = @At("HEAD"))
   private void voidcyan$blur(CallbackInfo ci) {
      HudFrameCache.onBlur((GuiRenderState)(Object)this);
   }

   @Inject(method = "goUpLayer", at = @At("HEAD"))
   private void voidcyan$upLayer(CallbackInfo ci) {
      HudFrameCache.onUpLayer((GuiRenderState)(Object)this);
   }

   @Inject(method = "addItem", at = @At("HEAD"))
   private void voidcyan$item(ItemGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onItem((GuiRenderState)(Object)this, e);
   }

   @Inject(method = "addText", at = @At("HEAD"))
   private void voidcyan$text(TextGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onText((GuiRenderState)(Object)this, e);
   }

   @Inject(method = "addSpecialElement", at = @At("HEAD"))
   private void voidcyan$special(SpecialGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onSpecial((GuiRenderState)(Object)this, e);
   }

   @Inject(method = "addSimpleElement", at = @At("HEAD"))
   private void voidcyan$simple(SimpleGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onSimple((GuiRenderState)(Object)this, e);
   }

   @Inject(method = "addSimpleElementToCurrentLayer", at = @At("HEAD"))
   private void voidcyan$simpleCurrent(TexturedQuadGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onSimpleCurrent((GuiRenderState)(Object)this, e);
   }

   @Inject(method = "addPreparedTextElement", at = @At("HEAD"))
   private void voidcyan$preparedText(SimpleGuiElementRenderState e, CallbackInfo ci) {
      HudFrameCache.onPreparedText((GuiRenderState)(Object)this, e);
   }
}
