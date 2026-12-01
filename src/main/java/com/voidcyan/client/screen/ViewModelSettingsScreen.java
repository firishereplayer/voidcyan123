package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** View Model: per-hand position, rotation and scale of the first-person item, in the standard settings layout. */
public class ViewModelSettingsScreen extends BaseSettingsScreen {
   public ViewModelSettingsScreen(Screen parent) {
      super(parent, "View Model Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Main Hand", () -> VoidCyanClient.isMainHandViewModelEnabled, val -> VoidCyanClient.isMainHandViewModelEnabled = val);
      this.desc("Moves the item in your main hand.");
      this.addHand(true);
      this.addBoolean("Off Hand", () -> VoidCyanClient.isOffHandViewModelEnabled, val -> VoidCyanClient.isOffHandViewModelEnabled = val);
      this.desc("Moves the item in your off hand.");
      this.addHand(false);
      this.addButton("Per-Item Overrides", "Open", () -> this.client.setScreen(new ViewModelItemPickerScreen(this)));
   }

   private VoidCyanClient.ViewModelSettings hand(boolean main) {
      return main ? VoidCyanClient.mainHandGlobal : VoidCyanClient.offHandGlobal;
   }

   private void addHand(boolean main) {
      String p = main ? "" : "Off ";
      this.addSlider(p + "X", -1.0F, 1.0F, () -> this.hand(main).x, v -> this.hand(main).x = v);
      this.addSlider(p + "Y", -1.0F, 1.0F, () -> this.hand(main).y, v -> this.hand(main).y = v);
      this.addSlider(p + "Z", -1.0F, 1.0F, () -> this.hand(main).z, v -> this.hand(main).z = v);
      this.addSlider(p + "Rot X", -180.0F, 180.0F, () -> this.hand(main).rotX, v -> this.hand(main).rotX = v);
      this.addSlider(p + "Rot Y", -180.0F, 180.0F, () -> this.hand(main).rotY, v -> this.hand(main).rotY = v);
      this.addSlider(p + "Rot Z", -180.0F, 180.0F, () -> this.hand(main).rotZ, v -> this.hand(main).rotZ = v);
      this.addSlider(p + "Scale", 0.05F, 3.0F, () -> this.hand(main).scale, v -> this.hand(main).scale = v);
      this.addButton(main ? "Reset Main Hand" : "Reset Off Hand", "Reset", () -> {
         VoidCyanClient.ViewModelSettings fresh = new VoidCyanClient.ViewModelSettings();
         if (main) VoidCyanClient.mainHandGlobal = fresh;
         else VoidCyanClient.offHandGlobal = fresh;
         VoidCyanClient.saveConfig();
      });
   }
}
