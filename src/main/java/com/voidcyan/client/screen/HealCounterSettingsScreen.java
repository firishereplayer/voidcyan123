package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.HudCards;
import net.minecraft.client.gui.screen.Screen;

public class HealCounterSettingsScreen extends BaseSettingsScreen {
   public HealCounterSettingsScreen(Screen parent) {
      super(parent, "Heal Counter Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Healing Potions", () -> VoidCyanClient.healCounterPotions, val -> VoidCyanClient.healCounterPotions = val);
      this.desc("Counts potions of Healing (normal, splash and lingering).");
      this.addBoolean("Soups", () -> VoidCyanClient.healCounterSoups, val -> VoidCyanClient.healCounterSoups = val);
      this.desc("Counts mushroom, rabbit, beetroot and suspicious stews.");
      this.addBoolean("Hide When Empty", () -> VoidCyanClient.healCounterHideEmpty, val -> VoidCyanClient.healCounterHideEmpty = val);
      this.addEnum("Theme", HudCards.THEMES, () -> VoidCyanClient.healCounterTheme, val -> VoidCyanClient.healCounterTheme = val);
      this.addTransparency("Background Transparency", 0, 100, () -> VoidCyanClient.healCounterOpacity, val -> VoidCyanClient.healCounterOpacity = val);
   }
}
