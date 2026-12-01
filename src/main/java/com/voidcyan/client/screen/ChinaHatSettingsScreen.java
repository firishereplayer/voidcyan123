package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ChinaHatRenderer;
import net.minecraft.client.gui.screen.Screen;

public class ChinaHatSettingsScreen extends BaseSettingsScreen {
   public ChinaHatSettingsScreen(Screen parent) {
      super(parent, "China Hat Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Look");
      this.addEnum("Style", ChinaHatRenderer.STYLES, () -> VoidCyanClient.chinaHatStyle, val -> VoidCyanClient.chinaHatStyle = val);
      this.addBoolean("Theme Color", () -> VoidCyanClient.chinaHatThemeColor, val -> VoidCyanClient.chinaHatThemeColor = val);
      this.addColorPicker("Hat Color", () -> VoidCyanClient.chinaHatRed << 16 | VoidCyanClient.chinaHatGreen << 8 | VoidCyanClient.chinaHatBlue, rgb -> {
         VoidCyanClient.chinaHatRed = rgb >> 16 & 255;
         VoidCyanClient.chinaHatGreen = rgb >> 8 & 255;
         VoidCyanClient.chinaHatBlue = rgb & 255;
      });
      this.shownIf(() -> !VoidCyanClient.chinaHatThemeColor && VoidCyanClient.chinaHatStyle != ChinaHatRenderer.RAINBOW);
      this.addColorPicker("Second Color", () -> VoidCyanClient.chinaHatColor2, rgb -> VoidCyanClient.chinaHatColor2 = rgb & 0xFFFFFF);
      this.shownIf(() -> !VoidCyanClient.chinaHatThemeColor
         && (VoidCyanClient.chinaHatStyle == ChinaHatRenderer.GRADIENT || VoidCyanClient.chinaHatStyle == ChinaHatRenderer.STRIPES));
      this.addIntSlider("Transparency", 0, 95, () -> VoidCyanClient.chinaHatTransparency, val -> VoidCyanClient.chinaHatTransparency = val);
      this.addBoolean("Glowing Edge", () -> VoidCyanClient.chinaHatRim, val -> VoidCyanClient.chinaHatRim = val);
      this.addBoolean("Full Bright", () -> VoidCyanClient.chinaHatFullBright, val -> VoidCyanClient.chinaHatFullBright = val);

      this.addSection("Shape");
      this.addSlider("Size", 0.5F, 2.0F, () -> VoidCyanClient.chinaHatSize, val -> VoidCyanClient.chinaHatSize = val);
      this.addSlider("Height", 0.4F, 2.5F, () -> VoidCyanClient.chinaHatHeight, val -> VoidCyanClient.chinaHatHeight = val);
      this.addIntSlider("Spin Speed", 0, 100, () -> VoidCyanClient.chinaHatSpin, val -> VoidCyanClient.chinaHatSpin = val);

      this.addSection("Who");
      this.addEnum("Show On", ChinaHatRenderer.SHOW_ON, () -> VoidCyanClient.chinaHatShowOn, val -> VoidCyanClient.chinaHatShowOn = val);
   }
}
