package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class InvHudSettingsScreen extends BaseSettingsScreen {
   public InvHudSettingsScreen(Screen parent) {
      super(parent, "Inventory Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Show Borders", () -> VoidCyanClient.invHudShowBorders, val -> VoidCyanClient.invHudShowBorders = val);
      this.addIntSlider("Border Thickness", 0, 5, () -> VoidCyanClient.invHudBorderThickness, val -> VoidCyanClient.invHudBorderThickness = val);
      this.addBoolean("Border Glow", () -> VoidCyanClient.invHudGlow, val -> VoidCyanClient.invHudGlow = val);
      this.addBoolean("Show Hotbar", () -> VoidCyanClient.invHudShowHotbar, val -> VoidCyanClient.invHudShowHotbar = val);
      this.addBoolean("Show Item Count", () -> VoidCyanClient.invHudShowItemCount, val -> VoidCyanClient.invHudShowItemCount = val);
      this.addBoolean("Transparent Background", () -> VoidCyanClient.invHudTransparent, val -> VoidCyanClient.invHudTransparent = val);
      this.addBoolean("Container Search Bar", () -> VoidCyanClient.isContainerSearchEnabled, val -> VoidCyanClient.isContainerSearchEnabled = val);
      this.desc("Search bar above containers; everything that doesn't match is darkened.");
      this.addIntSlider("Search Darkness", 10, 100, () -> VoidCyanClient.containerSearchDarkness, val -> VoidCyanClient.containerSearchDarkness = val);
      this.addBoolean("Recipe Book On Right", () -> VoidCyanClient.inventoryRecipeRight, val -> VoidCyanClient.inventoryRecipeRight = val);
      this.desc("Shows the crafting recipe book on the right side of your inventory.");
   }
}
