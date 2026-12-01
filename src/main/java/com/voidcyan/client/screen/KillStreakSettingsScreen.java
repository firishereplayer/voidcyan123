package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudCards;
import com.voidcyan.client.module.KillStreak;
import net.minecraft.client.gui.screen.Screen;

public class KillStreakSettingsScreen extends BaseSettingsScreen {
   public KillStreakSettingsScreen(Screen parent) {
      super(parent, "Kill Streak Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Show");
      this.addBoolean("Hide At Zero", () -> KillStreak.hideWhenZero, v -> KillStreak.hideWhenZero = v);
      this.desc("Only shows once you have a kill. The streak clears when you die.");
      this.addBoolean("Best Streak", () -> KillStreak.showBest, v -> KillStreak.showBest = v);
      this.desc("Your best streak on this server.");
      this.addBoolean("Streak Names", () -> KillStreak.milestones, v -> KillStreak.milestones = v);
      this.desc("Double, Triple, On Fire, Unstoppable...");

      this.addSection("Look");
      this.addEnum("Theme", HudCards.THEMES, () -> KillStreak.theme, v -> KillStreak.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> KillStreak.opacity, v -> KillStreak.opacity = v);
      this.addButton("Position", "Reset", () -> {
         KillStreak.x = 10;
         KillStreak.y = 170;
         KillStreak.scale = 1.0F;
      });
      this.desc("Drag it in Edit HUD.");
   }
}
