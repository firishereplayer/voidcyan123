package com.voidcyan.client.screen;

import com.voidcyan.client.FeatureModules;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import net.minecraft.client.gui.screen.Screen;

public class VisualSettingsScreen extends BaseSettingsScreen {
   public VisualSettingsScreen(Screen parent) {
      super(parent, "Visual Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Custom FOV");
      this.addBoolean("Custom FOV", () -> VoidCyanClient.isCustomFovEnabled, val -> VoidCyanClient.isCustomFovEnabled = val);
      this.addIntSlider("FOV", 10, 300, () -> VoidCyanClient.customFov, val -> VoidCyanClient.customFov = val);
      this.addBoolean("Dynamic FOV", () -> VisualTweaks.dynamicFov, val -> VisualTweaks.dynamicFov = val);
      this.desc("Sprinting, speed effects and bows still change the custom FOV.");
      this.addIntSlider("Dynamic Strength (%)", 0, 200, () -> VisualTweaks.dynamicFovStrength, val -> VisualTweaks.dynamicFovStrength = val);
      this.shownIf(() -> VisualTweaks.dynamicFov);
      this.addBoolean("Underwater & Death Effects", () -> VisualTweaks.fovEffects, val -> VisualTweaks.fovEffects = val);
      this.desc("Keeps the zoom-in underwater and while dying.");
      this.addBoolean("Hand FOV", () -> VisualTweaks.handFov, val -> VisualTweaks.handFov = val);
      this.desc("Its own FOV for your hand, held item and screen overlays (vanilla: 70).");
      this.addIntSlider("Hand FOV Angle", 30, 150, () -> VisualTweaks.handFovValue, val -> VisualTweaks.handFovValue = val);
      this.shownIf(() -> VisualTweaks.handFov);

      this.addSection("Motion Blur");
      this.addBoolean("Motion Blur", () -> FeatureModules.on[FeatureModules.MBLUR], val -> {
         FeatureModules.on[FeatureModules.MBLUR] = val;
         VoidCyanClient.markConfigDirty();
      });
      this.desc("Works with OpenGL and with VulkanMod.");
      this.addSlider("Strength", 1.0F, 10.0F, () -> FeatureModules.blurStrength, val -> {
         FeatureModules.blurStrength = val;
         VoidCyanClient.markConfigDirty();
      });

      this.addSection("Menu Blur");
      this.addBoolean("Menu Blur", () -> FeatureModules.on[FeatureModules.MENUBLUR], val -> {
         FeatureModules.on[FeatureModules.MENUBLUR] = val;
         VoidCyanClient.markConfigDirty();
      });
   }
}
