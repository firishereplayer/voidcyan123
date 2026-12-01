package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.GuiStyle;
import net.minecraft.client.gui.DrawContext;

/** Shared look for the card style HUDs (Item Notifications, Action Delay, Ground Distance): themes + enter/exit animations. */
public final class HudCards {
   public static final String[] THEMES = {"Client", "Modern Dark", "Translucent", "Slate Outline", "Minimal"};
   public static final String[] ANIMATIONS = {"Slide", "Pop", "Fade", "Instant"};
   private static final long IN_MS = 220L;
   private static final long OUT_MS = 300L;

   private HudCards() {
   }

   private static int a(int argb, float mul) {
      return (int)((argb >>> 24) * Math.max(0.0F, Math.min(1.0F, mul))) << 24 | argb & 0xFFFFFF;
   }

   /** Card background for a theme; opacity 0..100 scales the fill, fade 0..1 scales everything. */
   public static void card(DrawContext c, int x, int y, int w, int h, int theme, int opacity, float fade) {
      float o = opacity / 100.0F * fade;
      switch (theme) {
         case 1 -> { // Modern Dark
            GuiStyle.roundedRect(c, x, y, w, h, 3, a(0xFF16181D, o));
            GuiStyle.roundedOutline(c, x, y, w, h, 3, a(0x40FFFFFF, fade));
         }
         case 2 -> GuiStyle.roundedRect(c, x, y, w, h, 3, a(0xFF000000, o * 0.75F)); // Translucent
         case 3 -> { // Slate Outline
            c.fill(x, y, x + w, y + h, a(0xFF4A5A80, o));
            int line = a(0xFFB4C0DC, fade);
            c.fill(x, y, x + w, y + 1, line);
            c.fill(x, y + h - 1, x + w, y + h, line);
            c.fill(x, y + 1, x + 1, y + h - 1, line);
            c.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
         }
         case 4 -> c.fill(x, y + 2, x + 2, y + h - 2, a(VoidCyanClient.getPrimaryColor() | 0xFF000000, fade)); // Minimal: accent bar only
         default -> { // Client: dark glass + theme colour outline
            GuiStyle.roundedRect(c, x, y, w, h, 4, a(0xFF0E0E12, o));
            GuiStyle.roundedOutline(c, x, y, w, h, 4, a(VoidCyanClient.getPrimaryColor() | 0xFF000000, fade));
         }
      }
   }

   /** Returns {offsetX, scale, alpha} for an entry of the given age with the given time left. */
   public static float[] anim(int mode, long age, long left) {
      float in = Math.min(1.0F, age / (float)IN_MS);
      float out = Math.min(1.0F, Math.max(0.0F, left / (float)OUT_MS));
      float easeIn = 1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in);
      float easeOut = out * out;
      return switch (mode) {
         case 0 -> new float[]{-(1.0F - easeIn) * 40.0F - (1.0F - easeOut) * 40.0F, 1.0F, Math.min(easeIn, easeOut)}; // Slide
         case 1 -> { // Pop: overshoot in, shrink out
            float s = in < 1.0F ? 0.6F + 0.4F * easeIn + (float)Math.sin(in * Math.PI) * 0.12F : 1.0F;
            yield new float[]{0.0F, s * (0.7F + 0.3F * easeOut), Math.min(easeIn, easeOut)};
         }
         case 2 -> new float[]{0.0F, 1.0F, Math.min(easeIn, easeOut)}; // Fade
         default -> new float[]{0.0F, 1.0F, left > 0L ? 1.0F : 0.0F}; // Instant
      };
   }

   /** Text colour with the card fade applied (kept above the alpha the font treats as opaque). */
   public static int text(int rgb, float fade) {
      return Math.max(8, (int)(255 * Math.max(0.0F, Math.min(1.0F, fade)))) << 24 | rgb & 0xFFFFFF;
   }

   /** Green / yellow / orange / red for a latency in ms. */
   public static int latencyColor(long ms) {
      if (ms < 50L) return 0x55FF55;
      if (ms < 100L) return 0xFFFF55;
      if (ms < 200L) return 0xFFAA00;
      return 0xFF5555;
   }
}
