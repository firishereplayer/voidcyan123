package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.WorldEnvironment;
import net.minecraft.client.gui.screen.Screen;

public class WorldEnvironmentSettingsScreen extends BaseSettingsScreen {
   public WorldEnvironmentSettingsScreen(Screen parent) {
      super(parent, "World Environment Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Type", WorldEnvironment.TYPES, () -> VoidCyanClient.worldEnvType, val -> VoidCyanClient.worldEnvType = val);
      this.addIntSlider("Amount", 1, 100, () -> VoidCyanClient.worldEnvRate, val -> VoidCyanClient.worldEnvRate = val);
      this.desc("How much falls. For Lightning and Storm it also sets how often lightning strikes.");
      this.addIntSlider("Radius", 6, 40, () -> VoidCyanClient.worldEnvRadius, val -> VoidCyanClient.worldEnvRadius = val);
      this.addIntSliderFormatted("Size", 25, 300, () -> VoidCyanClient.worldEnvSize, val -> VoidCyanClient.worldEnvSize = val, v -> v + "%");
      this.addIntSliderFormatted("Wind", 0, 100, () -> VoidCyanClient.worldEnvWind, val -> VoidCyanClient.worldEnvWind = val, v -> v == 0 ? "Calm" : v + "%");
      this.desc("A slowly turning, gusty wind. Storm and Blizzard blow much harder.");
      this.addBoolean("Sounds", () -> VoidCyanClient.worldEnvSounds, val -> VoidCyanClient.worldEnvSounds = val);
      this.desc("Rain on the ground (muffled under a roof), thunder, fire crackle for Embers and firefly chirps at night.");
      this.addBoolean("Puddles", () -> VoidCyanClient.worldEnvPuddles, val -> VoidCyanClient.worldEnvPuddles = val);
      this.desc("Puddles slowly fill up on open ground while it rains. They mirror the sky, ripple with the drops, flash with lightning and dry up after.");
      this.shownIf(() -> VoidCyanClient.worldEnvType == 2 || VoidCyanClient.worldEnvType == 6);

      this.addSection("Atmosphere");
      this.addEnum("Fog", WorldEnvironment.FOG_MODES, () -> VoidCyanClient.worldEnvFogMode, val -> VoidCyanClient.worldEnvFogMode = val);
      this.desc("Auto: each weather sets its own fog and sky, like a gray overcast for rain or a white-out for Blizzard. Custom: your own radius and color.");
      this.addIntSlider("Fog Radius", 4, 256, () -> VoidCyanClient.worldEnvFogRadius, val -> VoidCyanClient.worldEnvFogRadius = val);
      this.shownIf(() -> VoidCyanClient.worldEnvFogMode == 2);
      this.addColorPicker("Fog Color", () -> VoidCyanClient.worldEnvFogColor, rgb -> VoidCyanClient.worldEnvFogColor = rgb & 0xFFFFFF);
      this.shownIf(() -> VoidCyanClient.worldEnvFogMode == 2);

      this.addSection("More");
      this.addButton("Sunflower Field & Trippy Screen", "Drugs", () -> this.client.setScreen(new DrugsSettingsScreen(this)));
   }
}
