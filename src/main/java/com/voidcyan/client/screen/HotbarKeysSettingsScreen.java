package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class HotbarKeysSettingsScreen extends BaseSettingsScreen {
   public HotbarKeysSettingsScreen(Screen parent) {
      super(parent, "Hotbar Keys Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSlider("Scale", 0.4F, 1.0F, () -> VoidCyanClient.hotbarKeysScale, val -> VoidCyanClient.hotbarKeysScale = val);
      this.addBoolean("Shadow", () -> VoidCyanClient.hotbarKeysShadow, val -> VoidCyanClient.hotbarKeysShadow = val);
      this.addColorPicker("Color", () -> VoidCyanClient.hotbarKeysColor, val -> VoidCyanClient.hotbarKeysColor = val & 0xFFFFFF);
   }
}
