package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class WatermarkSettingsScreen extends BaseSettingsScreen {
   public WatermarkSettingsScreen(Screen parent) {
      super(parent, "Watermark Settings");
   }

   @Override
   protected void buildSettings() {
      // Only the in-game HUD one; the watermark on open menus always shows
      this.addBoolean("Show In Game", () -> VoidCyanClient.isWatermarkEnabled, val -> VoidCyanClient.isWatermarkEnabled = val);
      this.addBoolean("Animated Color", () -> VoidCyanClient.watermarkAnimatedColor, val -> VoidCyanClient.watermarkAnimatedColor = val);
      this.addBoolean("Use Theme Color", () -> VoidCyanClient.watermarkUseThemeColor, val -> VoidCyanClient.watermarkUseThemeColor = val);
      this.addEnum("In-Game Position", new String[]{"Custom (Drag)", "Top Left", "Top Right", "Bottom Left", "Bottom Right"}, () -> VoidCyanClient.watermarkCorner, val -> VoidCyanClient.watermarkCorner = val);
      this.addEnum("Main Menu Logo", new String[]{"Off", "Top Left", "Top Right", "Bottom Left", "Bottom Right"}, () -> VoidCyanClient.menuLogoCorner, val -> VoidCyanClient.menuLogoCorner = val);
   }
}
