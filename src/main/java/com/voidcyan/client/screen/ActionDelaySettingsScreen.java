package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ActionDelay;
import com.voidcyan.client.module.HudCards;
import net.minecraft.client.gui.screen.Screen;

public class ActionDelaySettingsScreen extends BaseSettingsScreen {
   public ActionDelaySettingsScreen(Screen parent) {
      super(parent, "Action Delay Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Tracking Mode", ActionDelay.MODES, () -> VoidCyanClient.actionDelayMode, val -> VoidCyanClient.actionDelayMode = val);
      this.addBoolean("Track Place", () -> VoidCyanClient.actionDelayPlace, val -> VoidCyanClient.actionDelayPlace = val);
      this.addBoolean("Track Break", () -> VoidCyanClient.actionDelayBreak, val -> VoidCyanClient.actionDelayBreak = val);
      this.addBoolean("Track Attack", () -> VoidCyanClient.actionDelayAttack, val -> VoidCyanClient.actionDelayAttack = val);
      this.addBoolean("Track Use", () -> VoidCyanClient.actionDelayUse, val -> VoidCyanClient.actionDelayUse = val);
      this.addEnum("Theme", HudCards.THEMES, () -> VoidCyanClient.actionDelayTheme, val -> VoidCyanClient.actionDelayTheme = val);
      this.addEnum("Animation", HudCards.ANIMATIONS, () -> VoidCyanClient.actionDelayAnimation, val -> VoidCyanClient.actionDelayAnimation = val);
      this.addIntSlider("Max History", 1, 10, () -> VoidCyanClient.actionDelayMaxHistory, val -> VoidCyanClient.actionDelayMaxHistory = val);
      this.addIntSlider("Fade Delay (s)", 1, 30, () -> VoidCyanClient.actionDelayFadeDelay, val -> VoidCyanClient.actionDelayFadeDelay = val);
      this.addTransparency("Background Transparency", 0, 100, () -> VoidCyanClient.actionDelayOpacity, val -> VoidCyanClient.actionDelayOpacity = val);
      this.addBoolean("Dynamic Latency Colors", () -> VoidCyanClient.actionDelayDynamicColors, val -> VoidCyanClient.actionDelayDynamicColors = val);
      this.addBoolean("Item Icons", () -> VoidCyanClient.actionDelayIcons, val -> VoidCyanClient.actionDelayIcons = val);
      this.addBoolean("Action Labels", () -> VoidCyanClient.actionDelayLabels, val -> VoidCyanClient.actionDelayLabels = val);
   }
}
