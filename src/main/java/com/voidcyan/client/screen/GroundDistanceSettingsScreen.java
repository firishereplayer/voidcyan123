package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.HudCards;
import net.minecraft.client.gui.screen.Screen;

public class GroundDistanceSettingsScreen extends BaseSettingsScreen {
   public GroundDistanceSettingsScreen(Screen parent) {
      super(parent, "Ground Distance Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Only In Air", () -> VoidCyanClient.groundDistOnlyInAir, val -> VoidCyanClient.groundDistOnlyInAir = val);
      this.addBoolean("Label", () -> VoidCyanClient.groundDistLabel, val -> VoidCyanClient.groundDistLabel = val);
      this.addBoolean("Fall Colors", () -> VoidCyanClient.groundDistColors, val -> VoidCyanClient.groundDistColors = val);
      this.addIntSlider("Decimals", 0, 2, () -> VoidCyanClient.groundDistDecimals, val -> VoidCyanClient.groundDistDecimals = val);
      this.addEnum("Theme", HudCards.THEMES, () -> VoidCyanClient.groundDistTheme, val -> VoidCyanClient.groundDistTheme = val);
      this.addTransparency("Background Transparency", 0, 100, () -> VoidCyanClient.groundDistOpacity, val -> VoidCyanClient.groundDistOpacity = val);
   }
}
