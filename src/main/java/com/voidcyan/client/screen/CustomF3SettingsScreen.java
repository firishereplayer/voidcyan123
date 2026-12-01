package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CustomF3Manager;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;

/** Custom F3: pick which lines the F3 debug screen shows. */
public class CustomF3SettingsScreen extends BaseSettingsScreen {
   public CustomF3SettingsScreen(Screen parent) {
      super(parent, "Custom F3 Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Custom F3 Enabled", () -> VoidCyanClient.isCustomF3Enabled, val -> {
         VoidCyanClient.isCustomF3Enabled = val;
         CustomF3Manager.syncAllToVanillaProfile(this.client);
      });
      this.desc("While on, F3 only shows the lines you turn on below.");
      this.addButton("All Lines", "Show All", () -> {
         for (Identifier id : CustomF3Manager.entries()) CustomF3Manager.setEntryEnabled(id, true);
      });
      this.addButton("No Lines", "Hide All", () -> {
         for (Identifier id : CustomF3Manager.entries()) CustomF3Manager.setEntryEnabled(id, false);
      });
      this.addButton("Vanilla Lines", "Reset", CustomF3Manager::resetToDefault);

      this.addSection("What F3 Shows");
      for (Identifier id : CustomF3Manager.entries()) {
         this.addBoolean(CustomF3Manager.formatEntryName(id), () -> CustomF3Manager.isEntryEnabled(id), val -> CustomF3Manager.setEntryEnabled(id, val));
      }
   }
}
