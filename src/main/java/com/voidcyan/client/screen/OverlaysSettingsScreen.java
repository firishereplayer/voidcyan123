package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.client.gui.screen.Screen;

public class OverlaysSettingsScreen extends BaseSettingsScreen {
   public OverlaysSettingsScreen(Screen parent) {
      super(parent, "On-Screen Overlays");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Low Shield");
      this.addBoolean("Low Shield", () -> VisualTweaks.lowShield, val -> VisualTweaks.lowShield = val);
      this.desc("Moves, shrinks and fades your shield in first person.");
      this.addIntSlider("Height", -100, 100, () -> VisualTweaks.shieldHeight, val -> VisualTweaks.shieldHeight = val);
      this.desc("Below 0 lowers the shield, above 0 raises it.");
      this.addIntSlider("Side Offset", -100, 100, () -> VisualTweaks.shieldSide, val -> VisualTweaks.shieldSide = val);
      this.desc("Above 0 moves it toward the edge of the screen.");
      this.addIntSlider("Size (%)", 30, 150, () -> VisualTweaks.shieldScale, val -> VisualTweaks.shieldScale = val);
      this.addTransparency("Transparency (%)", 5, 100, () -> VisualTweaks.shieldOpacity, val -> VisualTweaks.shieldOpacity = val);
      this.addBoolean("Tint", () -> VisualTweaks.shieldTint, val -> VisualTweaks.shieldTint = val);
      this.addColorPicker("Tint Color", () -> VisualTweaks.shieldTintColor, val -> VisualTweaks.shieldTintColor = val);
      this.shownIf(() -> VisualTweaks.shieldTint);

      this.addSection("Shield Status");
      this.addBoolean("Shield Status", () -> VisualTweaks.shieldStatus, val -> VisualTweaks.shieldStatus = val);
      this.desc("Colors your shield by whether it can block right now.");
      this.addColorPicker("Ready", () -> VisualTweaks.statusReadyColor, val -> VisualTweaks.statusReadyColor = val);
      this.addBoolean("Show Raising", () -> VisualTweaks.statusShowRaising, val -> VisualTweaks.statusShowRaising = val);
      this.desc("Its own color for the 0.25 s before a raised shield blocks.");
      this.addColorPicker("Raising", () -> VisualTweaks.statusRaisingColor, val -> VisualTweaks.statusRaisingColor = val);
      this.shownIf(() -> VisualTweaks.statusShowRaising);
      this.addColorPicker("Blocking", () -> VisualTweaks.statusBlockingColor, val -> VisualTweaks.statusBlockingColor = val);
      this.addColorPicker("Disabled", () -> VisualTweaks.statusDisabledColor, val -> VisualTweaks.statusDisabledColor = val);
      this.desc("After an axe disables your shield.");
      this.addBoolean("Fade While Recovering", () -> VisualTweaks.statusSmooth, val -> VisualTweaks.statusSmooth = val);
      this.desc("Blends from Disabled back to Ready as the cooldown runs out.");
      this.addIntSlider("Color Strength (%)", 10, 100, () -> VisualTweaks.statusStrength, val -> VisualTweaks.statusStrength = val);

      this.addSection("Shield Fixes");
      this.addBoolean("Shield Fixes", () -> VisualTweaks.shieldFixes, val -> VisualTweaks.shieldFixes = val);
      this.desc("Built-in fixes for how shields look and sound.");
      this.addBoolean("Show Real Block Delay", () -> VisualTweaks.fixBlockDelay, val -> VisualTweaks.fixBlockDelay = val);
      this.desc("A shield only looks raised once it really blocks (0.25 s after raising).");
      this.addBoolean("Fix Other Players' Shields", () -> VisualTweaks.fixOthers, val -> VisualTweaks.fixOthers = val);
      this.desc("Their shield and arm pose show when they really block.");
      this.addBoolean("Block Sound", () -> VisualTweaks.fixBlockSound, val -> VisualTweaks.fixBlockSound = val);
      this.desc("Plays the block sound on hits to your raised shield if the server sends none.");
      this.addBoolean("Shield Disabled Sound", () -> VisualTweaks.fixDisableSound, val -> VisualTweaks.fixDisableSound = val);
      this.desc("Plays the break sound when your shield gets disabled if the server sends none.");

      this.addSection("Low Fire");
      this.addBoolean("Fire Overlay", () -> VoidCyanClient.isFireEnabled, val -> VoidCyanClient.isFireEnabled = val);
      this.addBoolean("Low Fire", () -> VisualTweaks.lowFire, val -> VisualTweaks.lowFire = val);
      this.desc("Moves the burning flames down so you can see.");
      this.addIntSlider("Lower By (px)", 0, 200, () -> VisualTweaks.fireLower, val -> VisualTweaks.fireLower = val);
      this.addIntSlider("Size (%)", 20, 150, () -> VisualTweaks.fireScale, val -> VisualTweaks.fireScale = val);
      this.addTransparency("Transparency (%)", 0, 100, () -> VisualTweaks.fireOpacity, val -> VisualTweaks.fireOpacity = val);
      this.addBoolean("Tint", () -> VisualTweaks.fireTint, val -> VisualTweaks.fireTint = val);
      this.addColorPicker("Fire Color", () -> VisualTweaks.fireTintColor, val -> VisualTweaks.fireTintColor = val);
      this.shownIf(() -> VisualTweaks.fireTint);

      this.addSection("Screen Overlays");
      this.addBoolean("Pumpkin Overlay", () -> VoidCyanClient.isPumpkinEnabled, val -> VoidCyanClient.isPumpkinEnabled = val);
      this.addBoolean("Nether Portal Overlay", () -> VoidCyanClient.isPortalEnabled, val -> VoidCyanClient.isPortalEnabled = val);
      this.addBoolean("Hurtcam", () -> VoidCyanClient.isHurtcamEnabled, val -> VoidCyanClient.isHurtcamEnabled = val);
      this.addBoolean("Water Fog", () -> VoidCyanClient.isWaterFogEnabled, val -> VoidCyanClient.isWaterFogEnabled = val);
   }
}
