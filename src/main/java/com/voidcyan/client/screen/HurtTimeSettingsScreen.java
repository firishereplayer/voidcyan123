package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class HurtTimeSettingsScreen extends BaseSettingsScreen {
   public HurtTimeSettingsScreen(Screen parent) {
      super(parent, "Hurt Time Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> VoidCyanClient.isHurtTimeEnabled, val -> VoidCyanClient.isHurtTimeEnabled = val);
      this.addBoolean("Players", () -> VoidCyanClient.hurtTimePlayers, val -> VoidCyanClient.hurtTimePlayers = val);
      this.addBoolean("Mobs", () -> VoidCyanClient.hurtTimeMobs, val -> VoidCyanClient.hurtTimeMobs = val);
      this.addBoolean("Self", () -> VoidCyanClient.hurtTimeSelf, val -> VoidCyanClient.hurtTimeSelf = val);
      this.addBoolean("Show Over Armor", () -> VoidCyanClient.hurtTimeArmor, val -> VoidCyanClient.hurtTimeArmor = val);
      this.addTransparency("Transparency", 0, 255, () -> VoidCyanClient.hurtTimeAlpha, val -> {
         VoidCyanClient.hurtTimeAlpha = val;
         VoidCyanClient.updateHitColorTexture();
      });
      this.addColorPicker("Color", () -> VoidCyanClient.hurtTimeColor, rgb -> {
         VoidCyanClient.hurtTimeColor = rgb & 0xFFFFFF;
         VoidCyanClient.updateHitColorTexture();
      });
   }
}
