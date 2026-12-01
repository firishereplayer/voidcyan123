package com.voidcyan.client.screen;

import com.voidcyan.client.module.IslandHud;
import net.minecraft.client.gui.screen.Screen;

public class IslandSettingsScreen extends BaseSettingsScreen {
   public IslandSettingsScreen(Screen parent) {
      super(parent, "Dynamic Island");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> IslandHud.enabled, val -> IslandHud.enabled = val);
      this.addBoolean("Pop Up On Module Toggle", () -> IslandHud.popups, val -> IslandHud.popups = val);
      this.addBoolean("Time", () -> IslandHud.showTime, val -> IslandHud.showTime = val);
      this.addBoolean("24 Hour Clock", () -> IslandHud.clock24, val -> IslandHud.clock24 = val);
      this.addBoolean("Ping", () -> IslandHud.showPing, val -> IslandHud.showPing = val);
      this.addBoolean("FPS", () -> IslandHud.showFps, val -> IslandHud.showFps = val);
      this.addBoolean("Modules On", () -> IslandHud.showModules, val -> IslandHud.showModules = val);
      this.addBoolean("CPS", () -> IslandHud.showCps, val -> IslandHud.showCps = val);
      this.addBoolean("RAM", () -> IslandHud.showMemory, val -> IslandHud.showMemory = val);
      this.addBoolean("Server", () -> IslandHud.showServer, val -> IslandHud.showServer = val);
      this.addBoolean("Coordinates", () -> IslandHud.showCoords, val -> IslandHud.showCoords = val);
      this.addSlider("Scale", 0.5F, 1.6F, () -> IslandHud.scale, val -> IslandHud.scale = val);
      this.addIntSlider("Height From Top", 0, 120, () -> IslandHud.offsetY, val -> IslandHud.offsetY = val);
   }
}
