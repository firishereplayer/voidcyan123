package com.voidcyan.client.screen;

import com.voidcyan.client.cosmetic.Cosmetics;
import com.voidcyan.client.cosmetic.ForceAura;
import net.minecraft.client.gui.screen.Screen;

/** Force Aura: the 3D aura around you (and how you see other VoidCyan players' auras). */
public class ForceAuraSettingsScreen extends BaseSettingsScreen {
   public ForceAuraSettingsScreen(Screen parent) {
      super(parent, "Force Aura Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Force Aura", () -> Cosmetics.forceEnabled, v -> Cosmetics.forceEnabled = v);
      this.addDropdown("Style", ForceAura::names, () -> ForceAura.STYLES[ForceAura.own(Cosmetics.forceStyle)], v -> {
         for (int i = 0; i < ForceAura.STYLES.length; i++) if (ForceAura.STYLES[i].equals(v)) Cosmetics.forceStyle = i;
      });
      this.desc("Other VoidCyan players see your aura too.");
      this.addSection("Look");
      this.addSlider("Size", 0.5F, 2.0F, () -> Cosmetics.forceSize, v -> Cosmetics.forceSize = v);
      this.desc("Galaxy at size 1 reaches 1.4 blocks out.");
      this.addIntSliderFormatted("Transparency", 0, 95, () -> Cosmetics.forceTransparency, v -> Cosmetics.forceTransparency = v, v -> v + "%");
      this.addSlider("Speed", 0.2F, 3.0F, () -> Cosmetics.forceSpeed, v -> Cosmetics.forceSpeed = v);
      this.addBoolean("Use Cosmetic Color", () -> Cosmetics.forceCosmeticColor, v -> Cosmetics.forceCosmeticColor = v);
      this.desc("Off: each style's own colors (fire orange, ice blue...). On: your cosmetic color.");
      this.addBoolean("Show In First Person", () -> Cosmetics.showInFirstPerson, v -> Cosmetics.showInFirstPerson = v);
   }
}
