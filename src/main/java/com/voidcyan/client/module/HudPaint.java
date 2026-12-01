package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.SettingsStyle;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * The HUD's look, taken from the settings windows: flat dark panels with smooth rounded corners and a hairline outline,
 * text and dimmed labels in the menu's colors, accent only for small details. Follows the menu style when it changes.
 * Shapes never overlap one with the exact same bounds (the GUI drops the second one), so bars are drawn in pieces.
 */
public final class HudPaint {
   private HudPaint() {
   }

   // ---- palette (the settings windows') ----

   public static int text() {
      return 0xFF000000 | SettingsStyle.textColor & 0xFFFFFF;
   }

   public static int muted() {
      return 0xFF000000 | SettingsStyle.mutedColor & 0xFFFFFF;
   }

   public static int track() {
      return 0xFF000000 | SettingsStyle.trackColor & 0xFFFFFF;
   }

   public static int accent() {
      return 0xFF000000 | SettingsStyle.accent(VoidCyanClient.getPrimaryColor());
   }

   /** Panel background at the given opacity (0..255). */
   public static int panel(int opacity) {
      return MathHelper.clamp(opacity, 0, 255) << 24 | SettingsStyle.bgColor & 0xFFFFFF;
   }

   /** The windows' hairline outline. */
   public static int hairline(float mul) {
      int a = Math.max(18, SettingsStyle.pct(SettingsStyle.outlineOpacity));
      return (int)(a * MathHelper.clamp(mul, 0.0F, 1.0F)) << 24 | SettingsStyle.outlineColor & 0xFFFFFF;
   }

   /** A faint wash of the text color, like the menus' input fields and slots. */
   public static int field(float mul) {
      return (int)((SettingsStyle.overlay(12) >>> 24) * MathHelper.clamp(mul, 0.0F, 1.0F)) << 24 | SettingsStyle.textColor & 0xFFFFFF;
   }

   // ---- color math ----

   public static int alpha(int argb, float mul) {
      return (int)((argb >>> 24) * MathHelper.clamp(mul, 0.0F, 1.0F)) << 24 | argb & 0xFFFFFF;
   }

   public static int withAlpha(int rgb, int a) {
      return MathHelper.clamp(a, 0, 255) << 24 | rgb & 0xFFFFFF;
   }

   public static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
      int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
      return (int)(aa + (ba - aa) * t) << 24 | (int)(ar + (br - ar) * t) << 16 | (int)(ag + (bg - ag) * t) << 8 | (int)(ab + (bb - ab) * t);
   }

   // ---- text ----

   /** Text like the menus draw it; a shadow is added when the panel behind is too see-through to carry it. */
   public static void text(DrawContext c, TextRenderer tr, String s, int x, int y, int argb, boolean solidBehind) {
      c.drawText(tr, Text.literal(s), x, y, argb, !solidBehind || com.voidcyan.client.screen.GuiLook.textShadow);
   }

   // ---- shapes ----

   /** How far in from the side row i of an r-radius corner starts. */
   private static float edge(int r, int i) {
      float dy = r - i - 0.5F;
      return r - (float)Math.sqrt(Math.max(0.0F, r * r - dy * dy));
   }

   /** One row of a rounded shape: the solid span plus (when soft) the half-covered edge pixels. */
   private static void row(DrawContext c, int x, int y, int w, float in, int argb, boolean soft) {
      int full = (int)Math.ceil(in);
      float cover = full - in;
      if (w - 2 * full > 0) c.fill(x + full, y, x + w - full, y + 1, argb);
      if (soft && cover > 0.05F && full > 0) {
         int edge = alpha(argb, cover);
         c.fill(x + full - 1, y, x + full, y + 1, edge);
         c.fill(x + w - full, y, x + w - full + 1, y + 1, edge);
      }
   }

   /** Flat rounded rectangle with smooth corners. */
   public static void rect(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      rect(c, x, y, w, h, r, argb, true);
   }

   /**
    * Flat rounded rectangle. soft = false leaves out the corners' half-covered edge pixels, for a rectangle that gets an
    * outline on top (the outline's arc covers them, and two 1px shapes on the same pixel would make the GUI drop one).
    */
   public static void rect(DrawContext c, int x, int y, int w, int h, int r, int argb, boolean soft) {
      if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      for (int i = 0; i < r; i++) {
         float in = edge(r, i);
         row(c, x, y + i, w, in, argb, soft);
         row(c, x, y + h - 1 - i, w, in, argb, soft);
      }
      if (h - 2 * r > 0) c.fill(x, y + r, x + w, y + h - r, argb);
   }

   private static final java.util.Map<Integer, int[][]> ARCS = new java.util.HashMap<>();

   /**
    * The pixels of a 1px quarter circle of radius r (top-left corner, {x, y, coverage 0..255}): the ring between r - 1
    * and r from the corner's center, so it sits right on rect()'s edge and meets the straight sides with no step.
    */
   private static int[][] arc(int r) {
      return ARCS.computeIfAbsent(r, k -> {
         java.util.List<int[]> out = new java.util.ArrayList<>();
         float mid = k - 0.5F;
         for (int py = 0; py < k; py++) {
            for (int px = 0; px < k; px++) {
               float dx = k - (px + 0.5F), dy = k - (py + 0.5F);
               float cover = 1.0F - Math.abs((float)Math.sqrt(dx * dx + dy * dy) - mid);
               if (cover > 0.1F) out.add(new int[]{px, py, Math.min(255, Math.round(cover * 255.0F))});
            }
         }
         return out.toArray(new int[0][]);
      });
   }

   /** 1px rounded outline: straight sides and smooth corner arcs, no pixel drawn twice. */
   public static void outline(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      if (w <= 1 || h <= 1 || (argb >>> 24) == 0) return;
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      if (r > 0) {
         for (int[] p : arc(r)) {
            int col = alpha(argb, p[2] / 255.0F);
            int lx = x + p[0], rx = x + w - 1 - p[0], ty = y + p[1], by = y + h - 1 - p[1];
            c.fill(lx, ty, lx + 1, ty + 1, col);
            c.fill(rx, ty, rx + 1, ty + 1, col);
            c.fill(lx, by, lx + 1, by + 1, col);
            c.fill(rx, by, rx + 1, by + 1, col);
         }
      }
      if (w - 2 * r > 0) {
         c.fill(x + r, y, x + w - r, y + 1, argb);
         c.fill(x + r, y + h - 1, x + w - r, y + h, argb);
      }
      if (h - 2 * r > 0) {
         c.fill(x, y + r, x + 1, y + h - r, argb);
         c.fill(x + w - 1, y + r, x + w, y + h - r, argb);
      }
   }

   /** A settings-window panel: flat background and the hairline outline. */
   public static void panel(DrawContext c, int x, int y, int w, int h, int r, int bg, int line) {
      rect(c, x, y, w, h, r, bg, (line >>> 24) == 0);
      outline(c, x, y, w, h, r, line);
   }

   /**
    * Pill-shaped bar split into colored parts side by side (no part drawn over another): stops are the fractions where
    * each part ends, the last one should be 1.
    */
   public static void bar(DrawContext c, int x, int y, int w, int h, float[] stops, int[] colors) {
      int r = h / 2;
      for (int i = 0; i < h; i++) {
         int k = Math.min(i, h - 1 - i);
         int in = k < r ? Math.round(edge(r, k)) : 0;
         int x0 = x + in, x1 = x + w - in, prev = x0;
         for (int s = 0; s < stops.length && prev < x1; s++) {
            int end = s == stops.length - 1 ? x1 : MathHelper.clamp(x + Math.round(w * MathHelper.clamp(stops[s], 0.0F, 1.0F)), x0, x1);
            if (end > prev && (colors[s] >>> 24) != 0) c.fill(prev, y + i, end, y + i + 1, colors[s]);
            prev = Math.max(prev, end);
         }
      }
   }

   /** Progress bar: color up to frac, track after. */
   public static void bar(DrawContext c, int x, int y, int w, int h, float frac, int color, int track) {
      bar(c, x, y, w, h, new float[]{frac, 1.0F}, new int[]{color, track});
   }
}
