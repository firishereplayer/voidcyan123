package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.PlayerTrailManager;
import net.minecraft.client.gui.screen.Screen;

public class PlayerTrailSettingsScreen extends BaseSettingsScreen {
   public PlayerTrailSettingsScreen(Screen parent) {
      super(parent, "Player Trail Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.TRAIL));
      this.addSection("Trail");
      this.addEnum("Style", PlayerTrailManager.STYLES, () -> Math.floorMod(VoidCyanClient.playerTrailStyle, PlayerTrailManager.STYLES.length),
         val -> VoidCyanClient.playerTrailStyle = val);
      this.addEnum("Anchor", new String[]{"Head", "Middle", "Feet"}, () -> VoidCyanClient.playerTrailAnchor, val -> VoidCyanClient.playerTrailAnchor = val);
      this.addColorPicker("Color", () -> VoidCyanClient.playerTrailColor, rgb -> {
         VoidCyanClient.playerTrailColor = rgb;
         VoidCyanClient.playerTrailColorR = rgb >> 16 & 255;
         VoidCyanClient.playerTrailColorG = rgb >> 8 & 255;
         VoidCyanClient.playerTrailColorB = rgb & 255;
      });
      this.addSlider("Duration", 0.5F, 30.0F, () -> VoidCyanClient.playerTrailDuration, val -> VoidCyanClient.playerTrailDuration = val);
      this.addBoolean("Show Others", () -> VoidCyanClient.playerTrailShowOthers, val -> VoidCyanClient.playerTrailShowOthers = val);
      this.addBoolean("Show Self", () -> VoidCyanClient.playerTrailShowSelf, val -> VoidCyanClient.playerTrailShowSelf = val);
      this.addSection("Teleports");
      this.addBoolean("Hide Teleports", () -> VoidCyanClient.playerTrailHideTeleports, val -> VoidCyanClient.playerTrailHideTeleports = val);
      this.desc("No line across ender pearls, /tp, respawns and other teleports.");
      this.addIntSlider("Teleport Distance", 2, 64, () -> VoidCyanClient.playerTrailTeleportDistance, val -> VoidCyanClient.playerTrailTeleportDistance = val);
      this.desc("A jump this far in one step counts as a teleport (other players, short pearls).");
      this.addBoolean("Clear Trail On Teleport", () -> VoidCyanClient.playerTrailClearOnTeleport, val -> VoidCyanClient.playerTrailClearOnTeleport = val);
      this.desc("Start the trail over instead of leaving a gap.");
   }
}
