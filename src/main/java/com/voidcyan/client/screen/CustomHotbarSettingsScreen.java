package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CustomHotbar;
import net.minecraft.client.gui.screen.Screen;

public class CustomHotbarSettingsScreen extends BaseSettingsScreen {
   public CustomHotbarSettingsScreen(Screen parent) {
      super(parent, "Custom Hotbar Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Hotbar Style", CustomHotbar.HOTBAR_STYLES,
         () -> Math.max(0, Math.min(CustomHotbar.HOTBAR_STYLES.length - 1, VoidCyanClient.customHotbarStyle)), val -> VoidCyanClient.customHotbarStyle = val);
      this.desc("Vanilla, Modern, Minimal, Boxed, Glow, Vanilla+, Floating (the selected slot rises) or Neon (colour-cycling selection).");
      this.addBoolean("Smooth Selection", () -> VoidCyanClient.customHotbarSmooth, val -> VoidCyanClient.customHotbarSmooth = val);
      this.desc("The selection slides between slots instead of jumping.");
      this.addBoolean("Total Item Counts", () -> VoidCyanClient.customHotbarTotals, val -> VoidCyanClient.customHotbarTotals = val);
      this.desc("Small number in the top-left of a slot: how many of that item you have in your whole inventory.");
      this.addBoolean("Low Durability Warning", () -> VoidCyanClient.customHotbarDurabilityWarn, val -> VoidCyanClient.customHotbarDurabilityWarn = val);
      this.desc("A slot flashes red when its tool or weapon is under 10% durability.");
      this.addBoolean("Theme Bar Colors", () -> VoidCyanClient.customHotbarThemeBars, val -> VoidCyanClient.customHotbarThemeBars = val);
      this.desc("Off: red health, amber food, steel armor, green XP. On: every bar uses your theme colour.");
      this.addBoolean("Damage Trail", () -> VoidCyanClient.customHotbarDamageTrail, val -> VoidCyanClient.customHotbarDamageTrail = val);
      this.desc("Health you just lost stays white on the bar for a moment, then drains.");
      this.addBoolean("Always Show Offhand", () -> VoidCyanClient.customHotbarShowOffhand, val -> VoidCyanClient.customHotbarShowOffhand = val);
      this.addBoolean("Show Keybinds", () -> VoidCyanClient.customHotbarKeybinds, val -> VoidCyanClient.customHotbarKeybinds = val);
      this.desc("The key for each slot in its top-right corner.");
      this.addTransparency("Background Transparency", 0, 100, () -> VoidCyanClient.customHotbarOpacity, val -> VoidCyanClient.customHotbarOpacity = val);
   }
}
