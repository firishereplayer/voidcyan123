package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.PlayerEffectRenderer;
import net.minecraft.client.gui.screen.Screen;

public class GroundCircleSettingsScreen extends BaseSettingsScreen {
   public GroundCircleSettingsScreen(Screen parent) {
      super(parent, "Player Effect - Ground Circle");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.GROUND));
      this.addSection("Ground Circle");
      this.addBoolean("Enabled", () -> VoidCyanClient.playerEffectGround, val -> VoidCyanClient.playerEffectGround = val);
      this.addButton("Style", EffectStyles.circle(VoidCyanClient.playerEffectStyle).name(), () -> this.client.setScreen(
         new ImagePickerScreen(this, "Ground Circle Style", EffectStyles.CIRCLES,
            () -> VoidCyanClient.playerEffectStyle, val -> VoidCyanClient.playerEffectStyle = val,
            () -> PlayerEffectRenderer.pickColor(VoidCyanClient.playerEffectUseTheme, VoidCyanClient.playerEffectRed, VoidCyanClient.playerEffectGreen, VoidCyanClient.playerEffectBlue))));
      this.addBoolean("Use Theme Color", () -> VoidCyanClient.playerEffectUseTheme, val -> VoidCyanClient.playerEffectUseTheme = val);
      this.addColorPicker("Circle Color", () -> VoidCyanClient.playerEffectRed << 16 | VoidCyanClient.playerEffectGreen << 8 | VoidCyanClient.playerEffectBlue, rgb -> {
         VoidCyanClient.playerEffectRed = rgb >> 16 & 255;
         VoidCyanClient.playerEffectGreen = rgb >> 8 & 255;
         VoidCyanClient.playerEffectBlue = rgb & 255;
      });
      this.addSlider("Size", 0.8F, 6.0F, () -> VoidCyanClient.playerEffectSize, val -> VoidCyanClient.playerEffectSize = val);
      this.addSlider("Spin Speed", 0.0F, 5.0F, () -> VoidCyanClient.playerEffectSpin, val -> VoidCyanClient.playerEffectSpin = val);
      this.addTransparency("Transparency", 0.1F, 1.0F, () -> VoidCyanClient.playerEffectOpacity, val -> VoidCyanClient.playerEffectOpacity = val);
      this.addBoolean("Show On Others", () -> VoidCyanClient.playerEffectOthers, val -> VoidCyanClient.playerEffectOthers = val);
   }
}
