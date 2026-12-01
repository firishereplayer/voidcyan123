package com.voidcyan.client.screen;

import com.voidcyan.client.module.NowPlaying;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Titled "... Settings" so the base screen adds the Toggle Keybind row. */
public class NowPlayingSettingsScreen extends BaseSettingsScreen {
   public NowPlayingSettingsScreen(Screen parent) {
      super(parent, "Now Playing Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new StatusRow());

      this.addSection("Now Playing");
      this.addBoolean("Spotify Only", () -> NowPlaying.spotifyOnly, val -> NowPlaying.spotifyOnly = val);
      this.desc("Off: any app in Windows' media controls (browsers, Apple Music, YouTube...).");
      this.addBoolean("Hide When Nothing Plays", () -> NowPlaying.hideWhenIdle, val -> NowPlaying.hideWhenIdle = val);
      this.addBoolean("Cover Art", () -> NowPlaying.cover, val -> NowPlaying.cover = val);
      this.addBoolean("Progress Bar", () -> NowPlaying.progress, val -> NowPlaying.progress = val);
      this.addBoolean("Lyric Line", () -> NowPlaying.hudLyric, val -> NowPlaying.hudLyric = val);
      this.desc("The line being sung, under the song.");
      this.addIntSlider("Width", 130, 300, () -> NowPlaying.width, val -> NowPlaying.width = val);
      this.addIntSliderFormatted("Card Size", 40, 300, () -> Math.round(NowPlaying.scale * 100.0F), val -> NowPlaying.scale = val / 100.0F, v -> v + "%");
      this.desc("How big the song card on your screen is.");

      this.addSection("Lyrics In The Sky");
      this.addBoolean("Sky Lyrics", () -> NowPlaying.skyLyrics, val -> NowPlaying.skyLyrics = val);
      this.desc("Synced lyrics written across the sky, drifting after where you look.");
      this.addEnum("Where", NowPlaying.LYRIC_PLACES, () -> NowPlaying.skyPlace, val -> NowPlaying.skyPlace = val);
      this.desc("Moving: in the sky, following where you look. Sky: fixed in one spot in the sky. World: 3D text standing in the world in front of you, staying in place.");
      this.addIntSliderFormatted("Lyrics Size", 20, 300, () -> NowPlaying.skySize, val -> NowPlaying.skySize = val, v -> v + "%");
      this.desc("Smaller or bigger lyrics, in Moving, Sky and World, with or without 3D Text.");
      this.addBoolean("Next Line", () -> NowPlaying.skyNextLine, val -> NowPlaying.skyNextLine = val);
      this.addBoolean("Song Name", () -> NowPlaying.skySongIntro, val -> NowPlaying.skySongIntro = val);
      this.desc("Shows the song and artist when a song starts.");
      this.addBoolean("Shadow", () -> NowPlaying.skyShadow, val -> NowPlaying.skyShadow = val);
      this.addBoolean("3D Text", () -> NowPlaying.sky3D, val -> NowPlaying.sky3D = val);
      this.desc("Thick block letters with depth.");
      this.addEnum("Line Animation", NowPlaying.LYRIC_ANIMS, () -> NowPlaying.skyAnim, val -> NowPlaying.skyAnim = val);
      this.desc("How each new line comes in.");
      this.addBoolean("Highlight Sung Word", () -> NowPlaying.skyHighlight, val -> NowPlaying.skyHighlight = val);
      this.desc("Karaoke: the word being sung lights up, sung words take the lyric color.");
      this.addBoolean("Scattered Words", () -> NowPlaying.skyScatter, val -> NowPlaying.skyScatter = val);
      this.desc("Each word sits a little higher or lower, tilted and sized its own way.");
      this.addEnum("Lines", NowPlaying.LYRIC_LINES, () -> NowPlaying.skyLines, val -> NowPlaying.skyLines = val);
      this.desc("One: just the line being sung. Two: the next line shows under it, popping up and fading in.");
      this.addBoolean("Float", () -> NowPlaying.skyFloat, val -> NowPlaying.skyFloat = val);
      this.desc("The lyrics gently bob up and down (and sway with 3D Text).");
      this.addBoolean("Show Through Blocks", () -> NowPlaying.skyThroughBlocks, val -> NowPlaying.skyThroughBlocks = val);
      this.desc("Off: blocks, players and items in front of the lyrics cover them. On: always drawn on top.");
      this.addIntSliderFormatted("Height", 0, 70, () -> NowPlaying.skyHeight, val -> NowPlaying.skyHeight = val, v -> v + "°");
      this.addBoolean("Theme Color", () -> NowPlaying.skyThemeColor, val -> NowPlaying.skyThemeColor = val);
      this.addColorPicker("Color", () -> NowPlaying.skyColor, val -> NowPlaying.skyColor = val & 0xFFFFFF);
      this.shownIf(() -> !NowPlaying.skyThemeColor);
      this.addIntSliderFormatted(
         "Lyrics Timing", -3000, 3000, () -> NowPlaying.lyricsOffset, val -> NowPlaying.lyricsOffset = Math.round(val / 50.0F) * 50,
         v -> v == 0 ? "On time" : (v > 0 ? "+" : "") + v + " ms"
      );
      this.desc("+ shows lyrics earlier, - later.");
      this.addButton("Lyrics", "Find Again", NowPlaying::reloadLyrics);
      this.desc("Lyrics come from lrclib.net (only the song, artist, album and length are sent).");

      this.addSection("Controls");
      this.addButton("Song", "Play / Pause", () -> NowPlaying.command("toggle"));
      this.addButton("Previous Song", "Previous", () -> NowPlaying.command("prev"));
      this.addButton("Next Song", "Next", () -> NowPlaying.command("next"));
      this.addKeybind("Play / Pause Key", () -> NowPlaying.keyToggle, val -> NowPlaying.keyToggle = val);
      this.addKeybind("Next Song Key", () -> NowPlaying.keyNext, val -> NowPlaying.keyNext = val);
      this.addKeybind("Previous Song Key", () -> NowPlaying.keyPrev, val -> NowPlaying.keyPrev = val);
   }

   /** What's playing right now and whether lyrics were found. */
   private static final class StatusRow implements CustomRow {
      @Override
      public int height() {
         return 22;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         String s = NowPlaying.status();
         if (tr().getWidth(s) > w - 16) s = tr().trimToWidth(s, w - 16 - tr().getWidth("…")) + "…";
         text(ctx, s, x + (w - tr().getWidth(s)) / 2, y + 7, muted());
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         return false;
      }
   }
}
