package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** 3D UI settings: how far the container panel is turned and how strong the perspective is. */
public class ThreeDUiSettingsScreen extends BaseSettingsScreen {
   public ThreeDUiSettingsScreen(Screen parent) {
      super(parent, "3D UI");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Style", com.voidcyan.client.module.ThreeDUi.STYLES, () -> VoidCyanClient.threeDUiStyle, val -> VoidCyanClient.threeDUiStyle = val);
      this.addBoolean("Third Person While Open", () -> VoidCyanClient.threeDUiThirdPerson, val -> VoidCyanClient.threeDUiThirdPerson = val);
      this.shownIf(() -> VoidCyanClient.threeDUiStyle == 0);
      this.addBoolean("Player Faces You", () -> VoidCyanClient.threeDUiFacing, val -> VoidCyanClient.threeDUiFacing = val);
      this.shownIf(() -> VoidCyanClient.threeDUiStyle == 0 && VoidCyanClient.threeDUiThirdPerson);
      this.addBoolean("Tilted", () -> VoidCyanClient.tiltedGuis, val -> VoidCyanClient.tiltedGuis = val);
      this.desc("Turns the panel at an angle. Shared with the other GUIs' 3D models");
      this.addIntSlider("Turn Angle", -45, 45, () -> VoidCyanClient.threeDUiAngle, val -> VoidCyanClient.threeDUiAngle = val);
      this.shownIf(() -> VoidCyanClient.tiltedGuis);
      // Lower = stronger perspective (camera closer to the panel)
      this.addIntSlider("Camera Distance", 80, 400, () -> VoidCyanClient.threeDUiDepth, val -> VoidCyanClient.threeDUiDepth = val);
      this.addBoolean("Lean Toward Mouse", () -> VoidCyanClient.threeDUiFollowMouse, val -> VoidCyanClient.threeDUiFollowMouse = val);
      this.shownIf(() -> VoidCyanClient.tiltedGuis);
      this.addBoolean("Swing In On Open", () -> VoidCyanClient.threeDUiAnimate, val -> VoidCyanClient.threeDUiAnimate = val);
   }
}
