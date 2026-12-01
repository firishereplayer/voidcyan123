package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class CustomHitboxSettingsScreen extends BaseSettingsScreen {
   public CustomHitboxSettingsScreen(Screen parent) {
      super(parent, "Custom Hitbox Settings");
   }

   @Override
   protected void buildSettings() {
      this.addIntSlider("Render Range", 10, 100, () -> VoidCyanClient.customHitboxRange, val -> VoidCyanClient.customHitboxRange = val);
      this.addColorPicker("Hitbox Color", () -> VoidCyanClient.hitboxRed << 16 | VoidCyanClient.hitboxGreen << 8 | VoidCyanClient.hitboxBlue, rgb -> {
         VoidCyanClient.hitboxRed = rgb >> 16 & 255;
         VoidCyanClient.hitboxGreen = rgb >> 8 & 255;
         VoidCyanClient.hitboxBlue = rgb & 255;
      });
      this.addSlider("Hitbox Thickness", 0.5F, 5.0F, () -> VoidCyanClient.hitboxThickness, val -> VoidCyanClient.hitboxThickness = val);
      this.addBoolean("Corners Only", () -> VoidCyanClient.hitboxCornersOnly, val -> VoidCyanClient.hitboxCornersOnly = val);
      this.addSlider("Corner Length", 0.1F, 0.5F, () -> VoidCyanClient.hitboxCornerLength, val -> VoidCyanClient.hitboxCornerLength = val);
      this.addBoolean("Hitbox Dynamic", () -> VoidCyanClient.isCustomHitboxDynamic, val -> VoidCyanClient.isCustomHitboxDynamic = val);
      this.addBoolean("Show Crystal Hitbox", () -> VoidCyanClient.hitboxShowCrystal, val -> VoidCyanClient.hitboxShowCrystal = val);
      this.addColorPicker("Crystal Hitbox Color", () -> VoidCyanClient.crystalHitboxRed << 16 | VoidCyanClient.crystalHitboxGreen << 8 | VoidCyanClient.crystalHitboxBlue, rgb -> {
         VoidCyanClient.crystalHitboxRed = rgb >> 16 & 255;
         VoidCyanClient.crystalHitboxGreen = rgb >> 8 & 255;
         VoidCyanClient.crystalHitboxBlue = rgb & 255;
      });
   }
}
