package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

/** Hotbar Keys: the key bound to each hotbar slot, drawn in the slot's top-left corner. */
public final class HotbarKeys {
   private HotbarKeys() {
   }

   public static void render(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.player.isSpectator() || mc.options.hudHidden) return;
      int left = c.getScaledWindowWidth() / 2 - 91;
      int top = c.getScaledWindowHeight() - 22;
      float scale = Math.max(0.4F, Math.min(1.0F, VoidCyanClient.hotbarKeysScale));
      int color = 0xFF000000 | VoidCyanClient.hotbarKeysColor & 0xFFFFFF;
      KeyBinding[] keys = mc.options.hotbarKeys;
      for (int i = 0; i < 9 && i < keys.length; i++) {
         String label = keys[i].getBoundKeyLocalizedText().getString();
         if (label.length() > 3) label = label.substring(0, 3);
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(left + i * 20 + 3, top + 3);
         c.getMatrices().scale(scale, scale);
         c.drawText(mc.textRenderer, label, 0, 0, color, VoidCyanClient.hotbarKeysShadow);
         c.getMatrices().popMatrix();
      }
   }
}
