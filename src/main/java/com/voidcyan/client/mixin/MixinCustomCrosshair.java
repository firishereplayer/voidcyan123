package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({InGameHud.class})
public class MixinCustomCrosshair {
   @Inject(
      method = {"renderCrosshair"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      if (VoidCyanClient.isCustomCrosshairEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.options.getPerspective().isFirstPerson()) {
            ci.cancel();
            this.renderCustomCrosshair(context, client);
         }
      }
   }

   private void renderCustomCrosshair(DrawContext context, MinecraftClient client) {
      int screenW = client.getWindow().getScaledWidth();
      int screenH = client.getWindow().getScaledHeight();
      int cx = screenW / 2;
      int cy = screenH / 2;
      if (VoidCyanClient.crosshairElytra) drawElytra(context, client, cx, cy);
      // Aiming at a player / crystal, cart or charged anchor / a picked mob: that group's own crosshair
      com.voidcyan.client.module.CrosshairTargets.Group target = com.voidcyan.client.module.CrosshairTargets.current(client);
      if (target != null) {
         com.voidcyan.client.module.CrosshairStyle.drawTarget(context, cx, cy, target);
         return;
      }
      com.voidcyan.client.module.CrosshairStyle.draw(context, cx, cy);
   }

   /** Elytra indicator: while gliding, a small elytra and its durability under the crosshair (red and blinking when nearly broken). */
   private static void drawElytra(DrawContext context, MinecraftClient client, int cx, int cy) {
      if (client.player == null || !client.player.isGliding()) return;
      net.minecraft.item.ItemStack chest = client.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST);
      if (chest.isEmpty()) return;
      int y = cy + 14;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(cx - 4.0F, (float)y);
      context.getMatrices().scale(0.5F, 0.5F);
      context.drawItem(chest, 0, 0);
      context.getMatrices().popMatrix();
      if (!chest.isDamageable()) return;
      int left = chest.getMaxDamage() - chest.getDamage();
      int pct = left * 100 / Math.max(1, chest.getMaxDamage());
      int col = pct > 50 ? 0xFF6CFF6C : pct > 20 ? 0xFFFFD040 : 0xFFFF4A4A;
      // Blinks in the last 10%
      if (pct <= 10 && System.currentTimeMillis() / 300L % 2L == 0L) col = 0xFFFFFFFF;
      String t = pct + "%";
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(cx - client.textRenderer.getWidth(t) * 0.35F, y + 10.0F);
      context.getMatrices().scale(0.7F, 0.7F);
      context.drawTextWithShadow(client.textRenderer, t, 0, 0, col);
      context.getMatrices().popMatrix();
   }
}
