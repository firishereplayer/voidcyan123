package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.Drugs;
import com.voidcyan.client.module.FlowerField;
import net.minecraft.client.gui.screen.Screen;

/** Everything in the Drugs module; titled "... Settings" so the base screen adds its Toggle Keybind row too. */
public class DrugsSettingsScreen extends BaseSettingsScreen {
   public DrugsSettingsScreen(Screen parent) {
      super(parent, "Drugs Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> Drugs.enabled, val -> Drugs.enabled = val);

      // Trippy screen
      this.addBoolean("Trippy Screen", () -> Drugs.trippy, val -> Drugs.trippy = val);
      this.addIntSlider("Screen Wobble %", 0, 100, () -> Drugs.wobble, val -> Drugs.wobble = val);
      this.addIntSlider("Breathing FOV %", 0, 100, () -> Drugs.fovPulse, val -> Drugs.fovPulse = val);
      this.addIntSlider("Rainbow %", 0, 100, () -> Drugs.rainbow, val -> Drugs.rainbow = val);
      this.addIntSlider("Color Shift %", 0, 100, () -> Drugs.colorShift, val -> Drugs.colorShift = val);
      this.addIntSlider("World Colors %", 0, 100, () -> Drugs.worldColors, val -> Drugs.worldColors = val);
      this.addBoolean("Rainbow Land (grass, leaves, water)", () -> Drugs.rainbowTerrain, val -> Drugs.rainbowTerrain = val);
      this.addIntSlider("Random Weird Stuff %", 0, 100, () -> Drugs.weirdness, val -> Drugs.weirdness = val);
      this.addBoolean("Hallucinations (fake mobs)", () -> Drugs.hallucinations, val -> Drugs.hallucinations = val);
      this.addIntSlider("Trip Speed %", 10, 200, () -> Drugs.speed, val -> Drugs.speed = val);

      // Sunflower field: the world theme and the meadow
      this.addBoolean("Sunflower Field Theme", () -> Drugs.theme == 1, val -> Drugs.theme = val ? 1 : 0);
      this.addIntSlider("Petals", 1, 100, () -> Drugs.rate, val -> Drugs.rate = val);
      this.addIntSlider("Petal Radius", 6, 40, () -> Drugs.radius, val -> Drugs.radius = val);
      this.addBoolean("Flower Field", () -> FlowerField.enabled, FlowerField::setEnabled);
      this.addKeybind("Flower Field Key", () -> VoidCyanClient.getModuleKey("Flower Field"), val -> VoidCyanClient.setModuleKey("Flower Field", val));
      this.addEnum("Flowers", FlowerField.STYLES, () -> FlowerField.style, val -> FlowerField.style = val);
      this.addIntSlider("Flower Amount %", 0, 100, () -> FlowerField.flowerChance, val -> FlowerField.flowerChance = val);
      this.addIntSlider("Grass Density", 1, 4, () -> FlowerField.density, val -> FlowerField.density = val);
      this.addIntSlider("Meadow Radius", 6, 40, () -> FlowerField.radius, val -> FlowerField.radius = val);
      this.addBoolean("Meadow Everywhere (off = grass and dirt only)", () -> FlowerField.everywhere, val -> FlowerField.everywhere = val);
   }
}
