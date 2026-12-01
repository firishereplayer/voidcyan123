package com.voidcyan.client.screen;

import com.voidcyan.client.module.CustomSky;
import net.minecraft.client.gui.screen.Screen;

/** Titled "... Settings" so the base screen adds the Toggle Keybind row. */
public class CustomSkySettingsScreen extends BaseSettingsScreen {
   public CustomSkySettingsScreen(Screen parent) {
      super(parent, "Custom Sky Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> CustomSky.enabled, val -> CustomSky.enabled = val);
      this.addButton("360 Sky Preview", "Open", () -> this.client.setScreen(new SkyPreviewScreen(this)));
      this.addBoolean("Different Day And Night", () -> CustomSky.dayNight, val -> CustomSky.dayNight = val);
      this.addDropdown("Sky", () -> CustomSky.SKIES, () -> CustomSky.SKIES[CustomSky.sky], val -> CustomSky.sky = index(val));
      this.shownIf(() -> !CustomSky.dayNight);
      this.addDropdown("Day Sky", () -> CustomSky.SKIES, () -> CustomSky.SKIES[CustomSky.daySky], val -> CustomSky.daySky = index(val));
      this.shownIf(() -> CustomSky.dayNight);
      this.addDropdown("Night Sky", () -> CustomSky.SKIES, () -> CustomSky.SKIES[CustomSky.nightSky], val -> CustomSky.nightSky = index(val));
      this.shownIf(() -> CustomSky.dayNight);
      this.addBoolean("Meteor Shower", () -> CustomSky.meteors, val -> CustomSky.meteors = val);
      this.addButton("Meteor Shower Settings", "Open", () -> this.client.setScreen(new MeteorShowerSettingsScreen(this)));
      this.addBoolean("Sky Slowly Rotates", () -> CustomSky.rotate, val -> CustomSky.rotate = val);
      this.addBoolean("Fog Matches Sky", () -> CustomSky.fogMatch, val -> CustomSky.fogMatch = val);
   }

   private static int index(String name) {
      for (int i = 0; i < CustomSky.SKIES.length; i++) if (CustomSky.SKIES[i].equals(name)) return i;
      return 0;
   }
}
