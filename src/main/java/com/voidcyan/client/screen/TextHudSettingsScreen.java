package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** Custom Text: your own line of text on the HUD, its color and background. */
public class TextHudSettingsScreen extends BaseSettingsScreen {
   public TextHudSettingsScreen(Screen parent) {
      super(parent, "Custom Text Settings");
   }

   @Override
   protected void buildSettings() {
      this.addInputField("Text", () -> VoidCyanClient.textHudString, v -> VoidCyanClient.textHudString = v);
      this.addColorPicker("Text Color", () -> VoidCyanClient.textHudTextColor & 0xFFFFFF, v -> VoidCyanClient.textHudTextColor = 0xFF000000 | v);
      this.addSection("Background");
      this.addTransparency("Background Transparency", 0, 255, () -> VoidCyanClient.textHudBgAlpha, v -> VoidCyanClient.textHudBgAlpha = v);
      this.addColorPicker("Background Color", () -> VoidCyanClient.textHudBgColor & 0xFFFFFF, v -> VoidCyanClient.textHudBgColor = v & 0xFFFFFF);
   }
}
