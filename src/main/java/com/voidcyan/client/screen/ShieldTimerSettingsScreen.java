package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudCards;
import com.voidcyan.client.module.ShieldTimer;
import net.minecraft.client.gui.screen.Screen;

public class ShieldTimerSettingsScreen extends BaseSettingsScreen {
   public ShieldTimerSettingsScreen(Screen parent) {
      super(parent, "Shield Timer Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Show");
      this.addBoolean("Above Heads", () -> ShieldTimer.aboveHeads, v -> ShieldTimer.aboveHeads = v);
      this.desc("A small timer over each player whose shield is down.");
      this.addBoolean("HUD Card", () -> ShieldTimer.hudCard, v -> ShieldTimer.hudCard = v);
      this.desc("A card listing every disabled shield. Drag it in Edit HUD.");
      this.addBoolean("Your Own Shield", () -> ShieldTimer.showOwn, v -> ShieldTimer.showOwn = v);
      this.desc("Also time your shield when someone disables it.");
      this.addBoolean("Ping When Ready", () -> ShieldTimer.readyPing, v -> ShieldTimer.readyPing = v);
      this.desc("A soft bell when an enemy's shield works again.");

      this.addSection("Look");
      this.addEnum("Theme", HudCards.THEMES, () -> ShieldTimer.theme, v -> ShieldTimer.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> ShieldTimer.opacity, v -> ShieldTimer.opacity = v);
      this.addButton("Position", "Reset", () -> {
         ShieldTimer.x = 10;
         ShieldTimer.y = 220;
         ShieldTimer.scale = 1.0F;
      });
      this.desc("Drag it in Edit HUD.");
   }
}
