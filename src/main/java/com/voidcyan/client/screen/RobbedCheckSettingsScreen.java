package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.RobbedCheck;
import net.minecraft.client.gui.screen.Screen;

public class RobbedCheckSettingsScreen extends BaseSettingsScreen {
   public RobbedCheckSettingsScreen(Screen parent) {
      super(parent, "Did I Get Robbed Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Show Added Items", () -> VoidCyanClient.robbedShowAdded, val -> VoidCyanClient.robbedShowAdded = val);
      this.desc("Also show items someone put in since you last closed it.");
      this.addButton("Saved Containers", "Clear", RobbedCheck::clearAll);
      this.desc("Forget every remembered container on this server.");
   }
}
