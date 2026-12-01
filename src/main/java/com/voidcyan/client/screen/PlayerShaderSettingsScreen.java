package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.PlayerShaderFill;
import net.minecraft.client.gui.screen.Screen;

public class PlayerShaderSettingsScreen extends BaseSettingsScreen {
   public PlayerShaderSettingsScreen(Screen parent) {
      super(parent, "Player Shader Settings");
   }

   private static int pick(String[] opts, String v) {
      for (int i = 0; i < opts.length; i++) if (opts[i].equals(v)) return i;
      return 0;
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> VoidCyanClient.isPlayerShaderEnabled, val -> VoidCyanClient.isPlayerShaderEnabled = val);
      this.addDropdown("Style", () -> PlayerShaderFill.STYLES, () -> PlayerShaderFill.STYLES[PlayerShaderFill.style],
         v -> PlayerShaderFill.style = pick(PlayerShaderFill.STYLES, v));
      this.desc("Glow: an outline in your color. The others fill players with a pattern (walls still hide them).");
      this.addDropdown("Mode", () -> PlayerShaderFill.MODES, () -> PlayerShaderFill.MODES[PlayerShaderFill.mode],
         v -> PlayerShaderFill.mode = pick(PlayerShaderFill.MODES, v));
      this.shownIf(PlayerShaderFill::fills);
      this.desc("3D: the pattern sticks to the player and moves with them. 2D: it stays still on your screen and players move through it.");
      this.addIntSliderFormatted("Pattern Size", 50, 200, () -> PlayerShaderFill.patternSize, v -> PlayerShaderFill.patternSize = v, v -> v + "%");
      this.shownIf(PlayerShaderFill::fills);
      this.addIntSliderFormatted("Transparency", 0, 90, () -> PlayerShaderFill.transparency, v -> PlayerShaderFill.transparency = v, v -> v + "%");
      this.shownIf(PlayerShaderFill::fills);
      this.addBoolean("Fade Toward Feet", () -> PlayerShaderFill.fade, v -> PlayerShaderFill.fade = v);
      this.shownIf(PlayerShaderFill::fills);
      this.addBoolean("Animated", () -> PlayerShaderFill.animated, v -> PlayerShaderFill.animated = v);
      this.shownIf(PlayerShaderFill::fills);
      this.desc("Galaxy, lava, void, holo, plasma, aurora and liquid glass flow; crystals and glass get a shine running up the body.");
      this.addBoolean("Outline Glow", () -> PlayerShaderFill.outline, v -> PlayerShaderFill.outline = v);
      this.shownIf(PlayerShaderFill::fills);

      this.addSection("Color");
      this.addBoolean("Use My Color", () -> PlayerShaderFill.ownColor, v -> PlayerShaderFill.ownColor = v);
      this.shownIf(() -> PlayerShaderFill.fills() && !"Rainbow".equals(PlayerShaderFill.STYLES[PlayerShaderFill.style]));
      this.desc("Off: each pattern's own colors (gold diamonds, orange lava...). On: the pattern in the color below.");
      this.addBoolean("Rainbow", () -> VoidCyanClient.playerShaderRainbow, val -> VoidCyanClient.playerShaderRainbow = val);
      this.addColorPicker("Color", () -> VoidCyanClient.playerShaderColor, rgb -> VoidCyanClient.playerShaderColor = rgb & 0xFFFFFF);
      this.shownIf(() -> !VoidCyanClient.playerShaderRainbow);

      this.addSection("Players");
      this.addBoolean("Self (F5)", () -> VoidCyanClient.playerShaderSelf, val -> VoidCyanClient.playerShaderSelf = val);
      this.addIntSliderFormatted("Range", 1, VoidCyanClient.PLAYER_SHADER_ANY, () -> VoidCyanClient.playerShaderRange, val -> VoidCyanClient.playerShaderRange = val,
         v -> v >= VoidCyanClient.PLAYER_SHADER_ANY ? "∞" : v == 1 ? "1 block" : v + " blocks");
      this.desc("Only players this close get the shader; ∞ for any distance the game draws them.");
   }
}
