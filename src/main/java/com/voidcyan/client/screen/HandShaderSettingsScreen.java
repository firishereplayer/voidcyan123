package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class HandShaderSettingsScreen extends BaseSettingsScreen {
   public HandShaderSettingsScreen(Screen parent) {
      super(parent, "Hand Shader Settings");
   }

   private static String[] styles() {
      String[] o = com.voidcyan.client.module.PlayerShaderFill.STYLES.clone();
      o[0] = "Gradient";
      return o;
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> VoidCyanClient.isHandShaderEnabled, val -> VoidCyanClient.isHandShaderEnabled = val);
      this.addBoolean("Arm", () -> VoidCyanClient.handShaderArm, val -> VoidCyanClient.handShaderArm = val);
      this.addBoolean("Items", () -> VoidCyanClient.handShaderItems, val -> VoidCyanClient.handShaderItems = val);
      this.addDropdown("Style", HandShaderSettingsScreen::styles, () -> styles()[VoidCyanClient.handShaderStyle], v -> {
         String[] o = styles();
         for (int i = 0; i < o.length; i++) if (o[i].equals(v)) VoidCyanClient.handShaderStyle = i;
      });
      this.desc("Gradient: your two colors. The others fill your arm and items with a Player Shader pattern (glass, frost, plasma...).");
      this.addColorPicker("Color", () -> VoidCyanClient.handShaderColor, rgb -> VoidCyanClient.handShaderColor = rgb & 0xFFFFFF);
      this.addBoolean("Gradient", () -> VoidCyanClient.handShaderGradient, val -> VoidCyanClient.handShaderGradient = val);
      this.addColorPicker("Gradient Top", () -> VoidCyanClient.handShaderColor2, rgb -> VoidCyanClient.handShaderColor2 = rgb & 0xFFFFFF);
      this.addTransparency("Fill Transparency", 0, 255, () -> VoidCyanClient.handShaderAlpha, val -> VoidCyanClient.handShaderAlpha = val);
      this.addBoolean("Outline", () -> VoidCyanClient.handShaderOutline, val -> VoidCyanClient.handShaderOutline = val);
      this.addSlider("Line Width", 1.0F, 6.0F, () -> VoidCyanClient.handShaderLineWidth, val -> VoidCyanClient.handShaderLineWidth = val);
      this.addBoolean("Rainbow", () -> VoidCyanClient.handShaderRainbow, val -> VoidCyanClient.handShaderRainbow = val);
      this.addBoolean("Keep Texture", () -> VoidCyanClient.handShaderTextured, val -> VoidCyanClient.handShaderTextured = val);
   }
}
