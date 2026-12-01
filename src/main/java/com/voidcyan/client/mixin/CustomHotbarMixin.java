package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CustomHotbar;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.bar.Bar;
import net.minecraft.client.gui.hud.bar.ExperienceBar;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Hotbar: replaces the vanilla status bars and XP bar with the stats panel, and optionally restyles the hotbar. */
@Mixin(InGameHud.class)
public class CustomHotbarMixin {
   private static boolean voidcyan$replacesBars() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return CustomHotbar.on() && mc.interactionManager != null && mc.interactionManager.hasStatusBars();
   }

   @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
   private void voidcyan$statsPanel(DrawContext context, CallbackInfo ci) {
      if (!CustomHotbar.on()) return;
      CustomHotbar.renderPanel(context);
      ci.cancel();
   }

   @WrapOperation(method = "renderMainHud", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/bar/Bar;renderBar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
   private void voidcyan$hideXpBar(Bar bar, DrawContext context, RenderTickCounter tick, Operation<Void> original) {
      if (bar instanceof ExperienceBar && voidcyan$replacesBars()) return;
      original.call(bar, context, tick);
   }

   @WrapOperation(method = "renderMainHud", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/bar/Bar;drawExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;I)V"))
   private void voidcyan$hideXpLevel(DrawContext context, TextRenderer tr, int level, Operation<Void> original) {
      if (voidcyan$replacesBars()) return;
      original.call(context, tr, level);
   }

   @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
   private void voidcyan$styledHotbar(DrawContext context, RenderTickCounter tick, CallbackInfo ci) {
      if (!CustomHotbar.on() || VoidCyanClient.customHotbarStyle <= 0) return;
      CustomHotbar.renderHotbar((InGameHud)(Object)this, context, tick);
      ci.cancel();
   }

   @Inject(method = "renderHotbar", at = @At("RETURN"))
   private void voidcyan$vanillaKeybinds(DrawContext context, RenderTickCounter tick, CallbackInfo ci) {
      if (!CustomHotbar.on() || VoidCyanClient.customHotbarStyle > 0) return;
      CustomHotbar.drawVanillaExtras(context);
      if (VoidCyanClient.customHotbarKeybinds) CustomHotbar.drawVanillaKeybinds(context);
   }

   /** Held item name and action bar text move up so the taller panel doesn't cover them. */
   @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"))
   private void voidcyan$liftItemName(DrawContext context, CallbackInfo ci) {
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(0.0F, -CustomHotbar.textLift());
   }

   @Inject(method = "renderHeldItemTooltip", at = @At("RETURN"))
   private void voidcyan$liftItemNameEnd(DrawContext context, CallbackInfo ci) {
      context.getMatrices().popMatrix();
   }

   @Inject(method = "renderOverlayMessage", at = @At("HEAD"))
   private void voidcyan$liftActionBar(DrawContext context, RenderTickCounter tick, CallbackInfo ci) {
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(0.0F, -CustomHotbar.textLift());
   }

   @Inject(method = "renderOverlayMessage", at = @At("RETURN"))
   private void voidcyan$liftActionBarEnd(DrawContext context, RenderTickCounter tick, CallbackInfo ci) {
      context.getMatrices().popMatrix();
   }
}
