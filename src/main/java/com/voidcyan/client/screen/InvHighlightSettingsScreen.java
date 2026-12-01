package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** Inv Highlight: which items get a colored highlight in your inventory, and the color. */
public class InvHighlightSettingsScreen extends BaseSettingsScreen {
   public InvHighlightSettingsScreen(Screen parent) {
      super(parent, "Inv Highlight Settings");
   }

   @Override
   protected void buildSettings() {
      this.addInputField("Item IDs", () -> VoidCyanClient.invHighlightItems, v -> VoidCyanClient.invHighlightItems = v);
      this.desc("Comma-separated, e.g. minecraft:totem_of_undying, minecraft:golden_apple");
      this.addColorPicker("Highlight Color", () -> (VoidCyanClient.invHighlightRed & 255) << 16 | (VoidCyanClient.invHighlightGreen & 255) << 8 | VoidCyanClient.invHighlightBlue & 255, rgb -> {
         VoidCyanClient.invHighlightRed = rgb >> 16 & 255;
         VoidCyanClient.invHighlightGreen = rgb >> 8 & 255;
         VoidCyanClient.invHighlightBlue = rgb & 255;
      });
   }
}
