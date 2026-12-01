package com.voidcyan.client.screen;

import com.voidcyan.client.module.CustomSky;
import net.minecraft.client.gui.screen.Screen;

/** Meteor Shower: a sub module of Custom Sky that also works on the normal sky, so it's on its own. */
public class MeteorShowerSettingsScreen extends BaseSettingsScreen {
   public MeteorShowerSettingsScreen(Screen parent) {
      super(parent, "Meteor Shower Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> CustomSky.meteors, val -> CustomSky.meteors = val);
      this.addIntSlider("Amount", 1, 20, () -> CustomSky.meteorAmount, val -> CustomSky.meteorAmount = val);
      this.addEnum("Color", CustomSky.METEOR_COLORS, () -> CustomSky.meteorColor, val -> CustomSky.meteorColor = val);
      this.addIntSliderFormatted("Size", 25, 300, () -> CustomSky.meteorSize, val -> CustomSky.meteorSize = val, v -> v + "%");
      this.addIntSliderFormatted("Speed", 25, 300, () -> CustomSky.meteorSpeed, val -> CustomSky.meteorSpeed = val, v -> v + "%");
      this.addBoolean("Only At Night (Normal Sky)", () -> CustomSky.meteorNightOnly, val -> CustomSky.meteorNightOnly = val);
   }
}
