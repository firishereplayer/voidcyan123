package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudCards;
import com.voidcyan.client.module.KillFeed;
import net.minecraft.client.gui.screen.Screen;

public class KillFeedSettingsScreen extends BaseSettingsScreen {
   public KillFeedSettingsScreen(Screen parent) {
      super(parent, "Kill Feed Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Feed");
      this.addIntSlider("Max Rows", 1, 10, () -> KillFeed.maxEntries, v -> KillFeed.maxEntries = v);
      this.addIntSliderFormatted("Show For", 2, 30, () -> KillFeed.seconds, v -> KillFeed.seconds = v, v -> v + "s");
      this.desc("How long each kill stays in the list.");
      this.addBoolean("Only Kills By Players", () -> KillFeed.onlyPlayers, v -> KillFeed.onlyPlayers = v);
      this.desc("Leaves out falls, lava, mobs and other deaths.");
      this.addBoolean("Highlight You", () -> KillFeed.highlightYou, v -> KillFeed.highlightYou = v);
      this.desc("Rows with your kills or deaths get the theme colour.");
      this.addBoolean("Weapon Icons", () -> KillFeed.icons, v -> KillFeed.icons = v);
      this.desc("The item that did it, between the two names.");

      this.addSection("Look");
      this.addEnum("Animation", HudCards.ANIMATIONS, () -> KillFeed.animation, v -> KillFeed.animation = v);
      this.addEnum("Theme", HudCards.THEMES, () -> KillFeed.theme, v -> KillFeed.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> KillFeed.opacity, v -> KillFeed.opacity = v);
      this.addButton("Position", "Reset", () -> {
         KillFeed.x = 10;
         KillFeed.y = 120;
         KillFeed.scale = 1.0F;
      });
      this.desc("Drag it in Edit HUD. On the right side of the screen the rows line up on the right.");
   }
}
