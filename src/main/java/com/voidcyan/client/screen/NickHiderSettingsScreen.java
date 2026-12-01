package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** Nick Hider: the name shown instead of yours, and its color. */
public class NickHiderSettingsScreen extends BaseSettingsScreen {
   public NickHiderSettingsScreen(Screen parent) {
      super(parent, "Nick Hider Settings");
   }

   @Override
   protected void buildSettings() {
      this.addInputField("Replacement Name", () -> VoidCyanClient.nickHiderReplacementName, v -> {
         VoidCyanClient.nickHiderReplacementName = v;
         VoidCyanClient.updateNameProtectMappings(this.client);
      });
      this.addBoolean("Use Custom Color", () -> VoidCyanClient.nickHiderUseCustomColor, v -> {
         VoidCyanClient.nickHiderUseCustomColor = v;
         VoidCyanClient.updateNameProtectMappings(this.client);
      });
      this.addColorPicker("Name Color", () -> VoidCyanClient.nickHiderColor & 0xFFFFFF, v -> {
         VoidCyanClient.nickHiderColor = v & 0xFFFFFF;
         VoidCyanClient.updateNameProtectMappings(this.client);
      });
      this.shownIf(() -> VoidCyanClient.nickHiderUseCustomColor);
   }
}
