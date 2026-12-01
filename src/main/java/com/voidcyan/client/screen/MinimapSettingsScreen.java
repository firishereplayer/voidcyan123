package com.voidcyan.client.screen;

import com.voidcyan.client.module.Minimap;
import com.voidcyan.client.module.WorldMap;
import net.minecraft.client.gui.screen.Screen;

/** Titled "... Settings" so the base screen adds the Toggle Keybind row. */
public class MinimapSettingsScreen extends BaseSettingsScreen {
   private long clearArmedAt;

   public MinimapSettingsScreen(Screen parent) {
      super(parent, "Minimap Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Minimap");
      this.addIntSlider("Size", 60, 220, () -> Minimap.size, val -> Minimap.size = val);
      this.addEnum("Zoom", new String[]{"128 blocks", "64 blocks", "42 blocks", "32 blocks"}, () -> Minimap.zoom - 1, val -> Minimap.zoom = val + 1);
      this.addBoolean("Round", () -> Minimap.round, val -> Minimap.round = val);
      this.addBoolean("Turn With You (off = north up)", () -> Minimap.rotate, val -> Minimap.rotate = val);
      this.addBoolean("Cave View Underground", () -> Minimap.caves, val -> Minimap.caves = val);
      this.addBoolean("Players", () -> Minimap.players, val -> Minimap.players = val);
      this.addBoolean("Player Names", () -> Minimap.names, val -> Minimap.names = val);
      this.addBoolean("Mobs (red = hostile)", () -> Minimap.mobs, val -> Minimap.mobs = val);
      this.addBoolean("Waypoints", () -> Minimap.waypoints, val -> Minimap.waypoints = val);
      this.addBoolean("Coordinates", () -> Minimap.coords, val -> Minimap.coords = val);

      this.addSection("World Map");
      this.addKeybind("World Map Key", () -> WorldMap.key, val -> WorldMap.key = val);
      this.desc("Opens the map of everywhere you've been.");
      this.addBoolean("Record Explored Chunks", () -> WorldMap.record, val -> WorldMap.record = val);
      this.desc("Saved per server and dimension, kept after you leave or restart.");
      this.addButton("World Map", "Open", () -> {
         if (this.client != null && this.client.world != null) this.client.setScreen(new WorldMapScreen());
      });
      this.addButton("This Server & Dimension", "Clear Map", () -> {
         if (System.currentTimeMillis() - this.clearArmedAt > 3000L) {
            this.clearArmedAt = System.currentTimeMillis();
            if (this.client != null && this.client.player != null) {
               this.client.player.sendMessage(net.minecraft.text.Text.literal("Click Clear Map again to erase this map"), true);
            }
            return;
         }
         this.clearArmedAt = 0L;
         WorldMap.clearHere();
      });
      this.desc("Erases the map of the server and dimension you're in (click twice).");
   }
}
