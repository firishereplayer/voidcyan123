package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class DonutRegionsSettingsScreen extends BaseSettingsScreen {
   public DonutRegionsSettingsScreen(Screen parent) {
      super(parent, "DonutRegions Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Show Legend", () -> VoidCyanClient.donutRegionsShowLegend, val -> VoidCyanClient.donutRegionsShowLegend = val);
      this.addBoolean("Show Coordinates", () -> VoidCyanClient.donutRegionsShowCoords, val -> VoidCyanClient.donutRegionsShowCoords = val);
   }
}
