package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.HudCards;
import net.minecraft.client.gui.screen.Screen;

public class ItemNotificationsSettingsScreen extends BaseSettingsScreen {
   public ItemNotificationsSettingsScreen(Screen parent) {
      super(parent, "Item Notifications Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Item Icon", () -> VoidCyanClient.itemNotifIcon, val -> VoidCyanClient.itemNotifIcon = val);
      this.addBoolean("Name", () -> VoidCyanClient.itemNotifName, val -> VoidCyanClient.itemNotifName = val);
      this.addBoolean("Amount", () -> VoidCyanClient.itemNotifAmount, val -> VoidCyanClient.itemNotifAmount = val);
      this.addBoolean("Enchants", () -> VoidCyanClient.itemNotifEnchants, val -> VoidCyanClient.itemNotifEnchants = val);
      this.addBoolean("Durability", () -> VoidCyanClient.itemNotifDurability, val -> VoidCyanClient.itemNotifDurability = val);
      this.addBoolean("Merge Same Items", () -> VoidCyanClient.itemNotifMerge, val -> VoidCyanClient.itemNotifMerge = val);
      this.addIntSlider("Duration (s)", 1, 10, () -> VoidCyanClient.itemNotifDuration, val -> VoidCyanClient.itemNotifDuration = val);
      this.addIntSlider("Max Shown", 1, 10, () -> VoidCyanClient.itemNotifMax, val -> VoidCyanClient.itemNotifMax = val);
      this.addEnum("Theme", HudCards.THEMES, () -> VoidCyanClient.itemNotifTheme, val -> VoidCyanClient.itemNotifTheme = val);
      this.addEnum("Animation", HudCards.ANIMATIONS, () -> VoidCyanClient.itemNotifAnimation, val -> VoidCyanClient.itemNotifAnimation = val);
      this.addTransparency("Background Transparency", 0, 100, () -> VoidCyanClient.itemNotifOpacity, val -> VoidCyanClient.itemNotifOpacity = val);
   }
}
