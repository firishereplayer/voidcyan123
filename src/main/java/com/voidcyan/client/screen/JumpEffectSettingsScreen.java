package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.PlayerEffectRenderer;
import net.minecraft.client.gui.screen.Screen;

public class JumpEffectSettingsScreen extends BaseSettingsScreen {
   public JumpEffectSettingsScreen(Screen parent) {
      super(parent, "Player Effect - Jump Effect");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.JUMP));
      this.addSection("Jump Effect");
      this.addBoolean("Enabled", () -> VoidCyanClient.jumpEffectEnabled, val -> VoidCyanClient.jumpEffectEnabled = val);
      com.voidcyan.client.module.JumpTextures.ensure();
      this.addButton("Style", EffectStyles.jump(VoidCyanClient.jumpEffectStyle).name(), () -> this.client.setScreen(
         new ImagePickerScreen(this, "Jump Effect", EffectStyles.JUMPS,
            () -> VoidCyanClient.jumpEffectStyle, val -> VoidCyanClient.jumpEffectStyle = val,
            () -> PlayerEffectRenderer.pickColor(VoidCyanClient.jumpEffectUseTheme, VoidCyanClient.jumpEffectRed, VoidCyanClient.jumpEffectGreen, VoidCyanClient.jumpEffectBlue))));
      this.addBoolean("Use Theme Color", () -> VoidCyanClient.jumpEffectUseTheme, val -> VoidCyanClient.jumpEffectUseTheme = val);
      this.addColorPicker("Circle Color", () -> VoidCyanClient.jumpEffectRed << 16 | VoidCyanClient.jumpEffectGreen << 8 | VoidCyanClient.jumpEffectBlue, rgb -> {
         VoidCyanClient.jumpEffectRed = rgb >> 16 & 255;
         VoidCyanClient.jumpEffectGreen = rgb >> 8 & 255;
         VoidCyanClient.jumpEffectBlue = rgb & 255;
      });
      this.addSlider("Size", 1.0F, 10.0F, () -> VoidCyanClient.jumpEffectSize, val -> VoidCyanClient.jumpEffectSize = val);
      this.addSlider("Duration", 0.4F, 2.5F, () -> VoidCyanClient.jumpEffectDuration, val -> VoidCyanClient.jumpEffectDuration = val);
   }
}
