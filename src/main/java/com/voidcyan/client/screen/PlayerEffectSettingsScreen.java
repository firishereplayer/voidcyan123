package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class PlayerEffectSettingsScreen extends BaseSettingsScreen {
   public PlayerEffectSettingsScreen(Screen parent) {
      super(parent, "Player Effect Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Style", com.voidcyan.client.module.PlayerEffectRenderer.STYLE_NAMES, () -> VoidCyanClient.playerEffectStyle, val -> VoidCyanClient.playerEffectStyle = val);
      this.addBoolean("Use Theme Color", () -> VoidCyanClient.playerEffectUseTheme, val -> VoidCyanClient.playerEffectUseTheme = val);
      this.addColorPicker("Circle Color", () -> VoidCyanClient.playerEffectRed << 16 | VoidCyanClient.playerEffectGreen << 8 | VoidCyanClient.playerEffectBlue, rgb -> {
         VoidCyanClient.playerEffectRed = rgb >> 16 & 255;
         VoidCyanClient.playerEffectGreen = rgb >> 8 & 255;
         VoidCyanClient.playerEffectBlue = rgb & 255;
      });
      this.addSlider("Size", 0.8F, 6.0F, () -> VoidCyanClient.playerEffectSize, val -> VoidCyanClient.playerEffectSize = val);
      this.addSlider("Spin Speed", 0.0F, 5.0F, () -> VoidCyanClient.playerEffectSpin, val -> VoidCyanClient.playerEffectSpin = val);
      this.addSlider("Opacity", 0.1F, 1.0F, () -> VoidCyanClient.playerEffectOpacity, val -> VoidCyanClient.playerEffectOpacity = val);
      this.addBoolean("Show On Others", () -> VoidCyanClient.playerEffectOthers, val -> VoidCyanClient.playerEffectOthers = val);
   }
}
