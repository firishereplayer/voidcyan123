package com.voidcyan.client.screen;

import com.voidcyan.client.cosmetic.Cosmetics;
import net.minecraft.client.gui.screen.Screen;

/** Pets: where yours goes (right-click a pet in the wardrobe). */
public class PetSettingsScreen extends BaseSettingsScreen {
   public PetSettingsScreen(Screen parent) {
      super(parent, "Pet Settings");
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   @Override
   protected void buildSettings() {
      this.addDropdown("Spot", () -> Cosmetics.PET_SPOTS, () -> Cosmetics.PET_SPOTS[Math.max(0, Math.min(Cosmetics.PET_SPOTS.length - 1, Cosmetics.petSpot))], v -> {
         for (int i = 0; i < Cosmetics.PET_SPOTS.length; i++) if (Cosmetics.PET_SPOTS[i].equals(v)) Cosmetics.petSpot = i;
      });
      this.desc("Near your legs it walks (or hovers) beside you. On your shoulder it rides along like a parrot. Other VoidCyan players see it the same way.");
   }
}
