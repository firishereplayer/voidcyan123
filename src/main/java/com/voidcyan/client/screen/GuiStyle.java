package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Shared visual language for the redesigned VoidCyan click GUI:
 * rounded floating window, pill buttons/chips/badges, pill sliders,
 * thin rounded scrollbar and soft glow accents in the theme color.
 */
public final class GuiStyle {
   private GuiStyle() {}

   // ---- Core geometry ------------------------------------------------------

   /** Sidebar width; the ClickGUI sets it from GuiLook every frame. */
   public static int SIDEBAR_W = 150;
   /** Window corner radius; the ClickGUI sets it from GuiLook every frame. */
   public static int WINDOW_RADIUS = 12;

   /** Cool profile: real rounded corners, gradients and pill controls. */
   public static boolean cool() {
      return VoidCyanClient.guiType == 1;
   }


   public static boolean square() {
      return (VoidCyanClient.guiType == 0 || VoidCyanClient.guiType == 3) && !orbitSkin;
   }

   /** Every GUI type draws rounded corners (Orbit included, also when it opens the classic window). */
   public static boolean rounded() {
      return VoidCyanClient.guiType <= 5;
   }

   /** True while the classic window is shown from the Orbit wheel (no sidebar, deep-purple skin). */
   public static boolean orbitSkin = false;
   /** While {@link #orbitSkin} is on: the color the window is tinted towards (the host GUI's surface). */
   public static int hostTint = 0x1E1236;
   /** While {@link #orbitSkin} is on: what the button that goes back to the host GUI says. */
   public static String hostLabel = "< ORBIT";

   /** Pulls dark base colors toward the Orbit purple while that skin is active. */
   public static int pal(int rgb) {
      return orbitSkin ? blend(rgb, hostTint, 0.85F) : rgb;
   }

   private static int inset(int r, int row) {
      double d = r - row - 0.5;
      return (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - d * d)));
   }

   /** Rectangle; corners are rounded only in the Cool profile. */
   public static void roundedRect(DrawContext context, int x, int y, int width, int height, int radius, int argb) {
      if (width <= 0 || height <= 0 || ((argb >>> 24) & 0xFF) <= 0) return;
      int r = rounded() ? Math.min(radius, Math.min(width, height) / 2) : 0;
      if (r <= 0) {
         context.fill(x, y, x + width, y + height, argb);
         return;
      }
      for (int i = 0; i < r; i++) {
         int in = inset(r, i);
         context.fill(x + in, y + i, x + width - in, y + i + 1, argb);
         context.fill(x + in, y + height - 1 - i, x + width - in, y + height - i, argb);
      }
      context.fill(x, y + r, x + width, y + height - r, argb);
   }

   /** 1px outline; rounded only in the Cool profile. */
   public static void roundedOutline(DrawContext context, int x, int y, int width, int height, int radius, int argb) {
      if (width <= 0 || height <= 0 || ((argb >>> 24) & 0xFF) <= 0) return;
      int r = rounded() ? Math.min(radius, Math.min(width, height) / 2) : 0;
      for (int i = 0; i < r; i++) {
         int in = inset(r, i);
         int span = Math.max(1, (i + 1 < r ? inset(r, i + 1) : 0) - in);
         if (i == 0) span = width - in * 2;
         for (int yy : new int[]{y + i, y + height - 1 - i}) {
            context.fill(x + in, yy, x + in + span, yy + 1, argb);
            context.fill(x + width - in - span, yy, x + width - in, yy + 1, argb);
         }
      }
      context.fill(x + r, y, x + width - r, y + 1, argb);
      context.fill(x + r, y + height - 1, x + width - r, y + height, argb);
      context.fill(x, y + Math.max(r, 1), x + 1, y + height - Math.max(r, 1), argb);
      context.fill(x + width - 1, y + Math.max(r, 1), x + width, y + height - Math.max(r, 1), argb);
   }

   /** Solid rounded rect with a 1px border of a different color. */
   public static void roundedBordered(
      DrawContext context, int x, int y, int width, int height, int radius, int fillArgb, int borderArgb
   ) {
      roundedRect(context, x, y, width, height, radius, borderArgb);
      roundedRect(context, x + 1, y + 1, width - 2, height - 2, Math.max(0, radius - 1), fillArgb);
   }

   /** Softer 2px border variant. */
   public static void roundedBordered2(
      DrawContext context, int x, int y, int width, int height, int radius, int fillArgb, int borderArgb
   ) {
      roundedRect(context, x, y, width, height, radius, borderArgb);
      roundedRect(context, x + 2, y + 2, width - 4, height - 4, Math.max(0, radius - 2), fillArgb);
   }

   // ---- Window --------------------------------------------------------------

   /**
    * Draws the full GUI window: soft outer glow, dark rounded body.
    * Returns nothing; caller draws content inside.
    */
   public static void drawWindow(DrawContext context, int x, int y, int width, int height, int primaryRgb, float openProgress) {
      int a = (int)(openProgress * 255.0F);
      if (a <= 4) return;
      int r = Math.max(0, WINDOW_RADIUS);
      // Outer glow in the chosen color, strength and size; it only spreads outward, so it never shows through the window
      int glow = GuiLook.glowRgb(primaryRgb);
      if (glow >= 0 && GuiLook.glowSize > 0) {
         int ga = Math.min(255, (int)(a * 0.42F * GuiLook.glowFactor()));
         Round.shadow(context, x, y, width, height, r, GuiLook.glowSize, ga << 24 | glow);
      }

      // The main GUI's window, restyled in the GUI Customizer (only while ClickGuiScreen draws it)
      if (GuiParts.cur == GuiParts.WINDOW && GuiParts.bg(context, GuiParts.WINDOW, x, y, width, height, r,
         (int)(a * Math.max(0, Math.min(100, GuiLook.windowOpacity)) / 100.0F) << 24 | GuiLook.or(GuiLook.windowColor, pal(0x0C0A12)),
         (int)(a * Math.max(0, Math.min(100, GuiLook.outlineOpacity)) / 100.0F) << 24 | (primaryRgb & 0xFFFFFF), openProgress)) return;

      // Body: dark base + faint top sheen.
      int body = (int)(a * Math.max(0, Math.min(100, GuiLook.windowOpacity)) / 100.0F) << 24 | GuiLook.or(GuiLook.windowColor, pal(0x0C0A12));
      Round.rect(context, x, y, width, height, r, body);
      if (cool() || square()) {
         int tint = (int)Math.min(255.0F, a * (square() ? 0.10F : 0.16F) * Math.max(0, GuiLook.topSheen) / 100.0F) << 24 | (primaryRgb & 0xFFFFFF);
         context.fillGradient(x + r, y + 1, x + width - r, y + height / 3, tint, 0);
         if (cool()) context.fill(x + Math.max(r * 2, 12), y, x + width - Math.max(r * 2, 12), y + 2, a << 24 | (primaryRgb & 0xFFFFFF));
      }

      // Hairline window outline, tinted by theme.
      int outline = (int)(a * Math.max(0, Math.min(100, GuiLook.outlineOpacity)) / 100.0F) << 24 | (primaryRgb & 0xFFFFFF);
      Round.outline(context, x, y, width, height, r, outline);
      Round.outline(context, x + 1, y + 1, width - 2, height - 2, Math.max(0, r - 1), ((int)(a * 0.10F)) << 24);
   }

   public static void drawContentWell(DrawContext context, int x, int y, int width, int height, int primaryRgb, float openProgress) {
      int a = (int)(openProgress * 255.0F);
      if (a <= 4) return;
      if (square()) return;

      int well = (int)(a * 0.55F) << 24 | pal(0x120E1A);
      roundedRect(context, x, y, width, height, 10, well);
      int edge = (int)(a * 0.10F) << 24 | (primaryRgb & 0xFFFFFF);
      roundedOutline(context, x, y, width, height, 10, edge);
   }

   // ---- Text helpers ---------------------------------------------------------

   public static void text(DrawContext context, TextRenderer tr, String s, int x, int y, int argb) {
      // A part restyled in the GUI Customizer draws its text with its own font, color and size
      if (GuiParts.cur >= 0 && GuiParts.text(context, tr, s, x, y, argb, GuiLook.textShadow, false)) return;
      context.drawText(tr, Text.literal(s), x, y, argb, GuiLook.textShadow);
   }

   /** Text whose letters each get a color from rgbAt(index, count); alpha is 0..255. Part fonts and sizes still apply. */
   public static void textLetters(DrawContext context, TextRenderer tr, String s, int x, int y, int alpha, java.util.function.IntBinaryOperator rgbAt) {
      int[] cps = s.codePoints().toArray();
      net.minecraft.text.MutableText t = Text.empty();
      for (int i = 0; i < cps.length; i++) {
         int rgb = rgbAt.applyAsInt(i, cps.length) & 0xFFFFFF;
         t.append(Text.literal(new String(Character.toChars(cps[i]))).styled(st -> st.withColor(rgb)));
      }
      int argb = Math.max(0, Math.min(255, alpha)) << 24 | 0xFFFFFF;
      if (GuiParts.cur >= 0 && GuiParts.text(context, tr, t, x, y, argb, GuiLook.textShadow, false)) return;
      context.drawText(tr, t, x, y, argb, GuiLook.textShadow);
   }

   public static void textCentered(DrawContext context, TextRenderer tr, String s, int cx, int y, int argb) {
      if (GuiParts.cur >= 0 && GuiParts.text(context, tr, s, cx, y, argb, GuiLook.textShadow, true)) return;
      context.drawText(tr, Text.literal(s), cx - tr.getWidth(s) / 2, y, argb, GuiLook.textShadow);
   }

   // ---- Pills / chips ----------------------------------------------------------

   /** Pill-shaped toggle chip; returns true when hovered. */
   public static boolean chip(
      DrawContext context,
      TextRenderer tr,
      String label,
      int x,
      int y,
      boolean active,
      float hover,
      int primaryRgb,
      float alpha
   ) {
      int w = chipWidth(tr, label);
      int h = Math.max(10, GuiLook.chipHeight);
      int cr = Math.max(0, Math.min(9, GuiLook.buttonRadius));
      float op = Math.max(0, Math.min(100, GuiLook.buttonOpacity)) / 100.0F;
      int a = (int)(alpha * 255.0F);
      if (a <= 4) return false;

      int bg;
      int border;
      int fg;
      if (square()) {
         if (active) {
            bg = (int)(a * 0.26F) << 24 | (primaryRgb & 0xFFFFFF);
            border = (int)(a * 0.85F) << 24 | (primaryRgb & 0xFFFFFF);
            fg = a << 24 | 0xFFFFFF;
         } else {
            bg = (int)(a * (0.10F + hover * 0.08F)) << 24 | GuiLook.or(GuiLook.chipColor, 0xFFFFFF);
            border = (int)(a * (0.10F + hover * 0.14F)) << 24 | 0xFFFFFF;
            fg = (int)(a * (0.65F + hover * 0.3F)) << 24 | 0xFFFFFF;
         }

         if (!partChip(context, x, y, w, h, cr, active, primaryRgb, fadeAlpha(border, op), alpha)) roundedBordered(context, x, y, w, h, cr, fadeAlpha(bg, op), fadeAlpha(border, op));
         text(context, tr, label, x + GuiLook.buttonPadding, y + (h - 8) / 2, fg);
         return true;
      }

      if (active) {
         // Active chips fill completely with the theme color; text stays dark but soft, never harsh black.
         bg = a * 95 / 100 << 24 | (primaryRgb & 0xFFFFFF);
         border = a << 24 | (primaryRgb & 0xFFFFFF);
         fg = a << 24 | 0x3A3544;
      } else {
         bg = a * (45 + (int)(hover * 25)) / 100 << 24 | GuiLook.or(GuiLook.chipColor, 0x1C1724);
         border = a * (18 + (int)(hover * 30)) / 100 << 24 | 0xFFFFFF;
         fg = a * (60 + (int)(hover * 35)) / 100 << 24 | 0xFFFFFF;
      }

      if (!partChip(context, x, y, w, h, cr, active, primaryRgb, fadeAlpha(border, op), alpha)) roundedBordered(context, x, y, w, h, cr, fadeAlpha(bg, op), fadeAlpha(border, op));
      text(context, tr, label, x + GuiLook.buttonPadding, y + (h - 8) / 2, fg);
      return true;
   }

   /** Sort buttons restyled in the GUI Customizer draw with their material instead. */
   private static boolean partChip(DrawContext c, int x, int y, int w, int h, int r, boolean active, int primaryRgb, int border, float alpha) {
      if (GuiParts.cur != GuiParts.SORT) return false;
      int a = (int)(alpha * 255.0F);
      int fill = (int)(a * 0.8F) << 24 | (active ? blend(0x12151C, primaryRgb, 0.35F) & 0xFFFFFF : 0x12151C);
      return GuiParts.bg(c, GuiParts.SORT, x, y, w, h, r, fill, active ? a << 24 | primaryRgb & 0xFFFFFF : border, alpha);
   }

   public static int chipWidth(TextRenderer tr, String label) {
      return tr.getWidth(label) + Math.max(4, GuiLook.buttonPadding) * 2;
   }

   static int fadeAlpha(int argb, float k) {
      return (int)(((argb >>> 24) & 0xFF) * k) << 24 | (argb & 0xFFFFFF);
   }


   // ---- Controls ---------------------------------------------------------------

   private static boolean bright(int rgb) {
      return ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10 > 170;
   }

   /** Squared toggle switch: ON = full theme track, light knob on the right; OFF = dark track, knob left. */
   public static void toggleSwitch(DrawContext context, int x, int y, int width, int height, boolean enabled, float anim, int primaryRgb, float alpha) {
      int a = (int)(alpha * 255.0F);
      if (a <= 4) return;
      // Size and shape come from the GUI style; the switch stays right-aligned and centered in its box
      int w = Math.max(8, Math.round(width * GuiLook.toggleWK())), h = Math.max(6, Math.round(height * GuiLook.toggleHK()) & ~1);
      x = x + width - w;
      y = y + (height - h) / 2;
      int prgb = primaryRgb & 0xFFFFFF;
      int on = a * 95 / 100 << 24 | GuiLook.or(GuiLook.toggleOnColor, prgb);
      int off = square() ? a << 24 | GuiLook.or(GuiLook.toggleOffColor, 0x232630) : rounded() ? a << 24 | GuiLook.or(GuiLook.toggleOffColor, 0x3A3448) : a * 70 / 100 << 24 | GuiLook.or(GuiLook.toggleOffColor, 0x2A2533);
      float t = Math.max(0.0F, Math.min(1.0F, anim));
      switch (GuiLook.toggleStyle) {
         case 2 -> {
            int bx = x + w - h, r = Math.max(1, h / 5);
            if (enabled) {
               Round.rect(context, bx, y, h, h, GuiLook.toggleRadius >= 0 ? Math.min(GuiLook.toggleRadius, h / 2) : r, on);
               checkMark(context, bx, y, h, a << 24 | (bright(GuiLook.or(GuiLook.toggleOnColor, prgb)) ? 0x14161D : 0xFFFFFF));
            } else {
               Round.rect(context, bx, y, h, h, r, a * 40 / 100 << 24);
               Round.outline(context, bx, y, h, h, r, a * 55 / 100 << 24 | 0xFFFFFF);
            }
         }
         case 3 -> {
            int bx = x + w - h;
            int on2 = GuiLook.or(GuiLook.toggleOnColor, prgb);
            Round.outline(context, bx, y, h, h, h / 2, enabled ? a << 24 | on2 : a * 55 / 100 << 24 | 0xFFFFFF);
            int dd = Math.round(h * 0.5F * t * Math.max(20, Math.min(100, GuiLook.knobSize)) / 100.0F) & ~1;
            if (dd > 0) Round.circle(context, bx + (h - dd) / 2, y + (h - dd) / 2, dd, a << 24 | on2);
         }
         default -> {
            boolean sq = GuiLook.toggleStyle == 1;
            int r = GuiLook.toggleRadius >= 0 ? Math.min(GuiLook.toggleRadius, h / 2) : sq ? Math.min(3, h / 4) : h / 2;
            Round.rect(context, x, y, w, h, r, enabled ? on : off);
            int knobD = Math.max(2, Math.round((h - 4) * Math.max(20, Math.min(100, GuiLook.knobSize)) / 100.0F) & ~1);
            int ky = y + (h - knobD) / 2;
            int knobX = (int)(x + 2 + (w - knobD - 4) * t);
            int kr = GuiLook.toggleRadius >= 0 ? Math.min(knobD / 2, Math.max(0, r - 1)) : sq ? Math.max(0, r - 1) : knobD / 2;
            // Light knob is clearly visible on both the dark OFF track and the theme-colored ON track.
            int knob = GuiLook.knobColor >= 0 ? GuiLook.knobColor & 0xFFFFFF : enabled ? (bright(GuiLook.or(GuiLook.toggleOnColor, prgb)) ? 0x232733 : 0xF5F2F8) : 0x8E93A3;
            Round.rect(context, knobX, ky + 1, knobD, knobD, kr, a * 35 / 100 << 24);
            Round.rect(context, knobX, ky, knobD, knobD, kr, a << 24 | knob);
         }
      }
   }

   /** Check mark inside a d x d box. */
   static void checkMark(DrawContext c, int bx, int by, int d, int argb) {
      float[][] seg = {{0.24F, 0.52F, 0.42F, 0.70F}, {0.42F, 0.70F, 0.76F, 0.30F}};
      int th = Math.max(1, d / 8);
      for (float[] p : seg) {
         int n = Math.max(2, Math.round(d * 0.6F));
         for (int i = 0; i <= n; i++) {
            float q = i / (float)n;
            int px = bx + Math.round((p[0] + (p[2] - p[0]) * q) * d), py = by + Math.round((p[1] + (p[3] - p[1]) * q) * d);
            c.fill(px, py, px + th, py + th + 1, argb);
         }
      }
   }

   /**
    * Pill slider with gradient-free fill and glowing handle.
    * trackWidth is the interactive width; returns the computed handle x for reuse.
    */
   public static int slider(
      DrawContext context,
      int x,
      int y,
      int trackWidth,
      float ratio,
      int primaryRgb,
      float alpha,
      boolean hover
   ) {
      ratio = Math.max(0.0F, Math.min(1.0F, ratio));
      int a = (int)(alpha * 255.0F);
      if (a <= 4) return x;
      int trackH = 6;
      int trackY = y;
      roundedRect(context, x, trackY, trackWidth, trackH, trackH / 2, (int)(a * 0.22F) << 24 | 0xFFFFFF);

      int fillW = (int)(trackWidth * ratio);
      if (fillW > 0) {
         int fillCol = (int)(a * 0.95F) << 24 | (primaryRgb & 0xFFFFFF);
         roundedRect(context, x, trackY, Math.max(fillW, trackH), trackH, trackH / 2, fillCol);
      }

      int handleD = 10 + (hover ? 4 : 0);
      int handleX = x + fillW - handleD / 2;
      int glowA = (int)(a * (hover ? 0.35F : 0.18F));
      if (glowA > 3) {
         Round.circle(context, handleX - 3, trackY + trackH / 2 - handleD / 2 - 3, handleD + 6, glowA << 24 | (primaryRgb & 0xFFFFFF));
      }

      Round.circle(context, handleX, trackY + trackH / 2 - handleD / 2, handleD, a << 24 | 0xF4F1F8);
      return handleX;
   }

   /** Thin rounded scrollbar; thumb position derived from scroll offsets. */
   public static void scrollbar(DrawContext context, int x, int y, int trackH, int scroll, int maxScroll, int primaryRgb, float alpha) {
      int a = (int)(alpha * 255.0F);
      if (a <= 4 || maxScroll <= 0 || trackH < 24) return;
      int sw = Math.max(1, GuiLook.scrollbarWidth), sx = x + 4 - sw;
      int sr = GuiLook.scrollbarRadius >= 0 ? Math.min(GuiLook.scrollbarRadius, sw / 2) : sw / 2;
      float op = Math.max(0, Math.min(100, GuiLook.scrollbarOpacity)) / 100.0F;
      Round.rect(context, sx, y, sw, trackH, sr, (int)(a * 0.10F * op) << 24 | 0xFFFFFF);

      int thumbH = Math.max(24, trackH * trackH / (trackH + maxScroll));
      int thumbY = y + (int)((float)scroll / maxScroll * (trackH - thumbH));
      Round.rect(context, sx, thumbY, sw, thumbH, sr, (int)(a * 0.75F * op) << 24 | GuiLook.or(GuiLook.scrollbarColor, primaryRgb & 0xFFFFFF));
   }

   public static boolean inRect(double mx, double my, int x, int y, int w, int h) {
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
   }

   /** Linear blend of two RGB colors. */
   public static int blend(int rgbA, int rgbB, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int ar = (rgbA >> 16) & 0xFF;
      int ag = (rgbA >> 8) & 0xFF;
      int ab = rgbA & 0xFF;
      int br = (rgbB >> 16) & 0xFF;
      int bg = (rgbB >> 8) & 0xFF;
      int bb = rgbB & 0xFF;
      return (int)(ar + (br - ar) * t) << 16 | (int)(ag + (bg - ag) * t) << 8 | (int)(ab + (bb - ab) * t);
   }

   // ---- Logo -------------------------------------------------------------------


   /** Draws the bundled mod logo with a vector fallback so it remains visible at every GUI scale. */
   public static void drawLogo(DrawContext context, int x, int y, int size, int primaryRgb, float alpha) {
      int a = (int)(alpha * 255.0F);
      if (a <= 4) return;
      int theme = a << 24 | (primaryRgb & 0xFFFFFF);
      int radius = GuiLook.logoRadius >= 0 ? Math.min(GuiLook.logoRadius, size / 2) : Math.max(4, size / 4);
      roundedRect(context, x, y, size, size, radius, a * 60 / 100 << 24 | 0x0C0A14);
      roundedOutline(context, x, y, size, size, radius, a * 70 / 100 << 24 | (primaryRgb & 0xFFFFFF));
      // Crisp theme-colored "V" mark: two diagonal strokes meeting at the bottom center.
      int stroke = Math.max(2, size / 5);
      int top = y + size / 4;
      int bottom = y + size * 3 / 4;
      int leftX = x + size / 4;
      int rightX = x + size * 3 / 4 - stroke;
      for (int i = 0; i <= bottom - top; i++) {
         int yy = top + i;
         int lx = leftX + i / 2;
         int rx = rightX - i / 2;
         context.fill(lx, yy, lx + stroke, yy + 1, theme);
         context.fill(rx, yy, rx + stroke, yy + 1, theme);
      }
   }

   /**
    * Sidebar / section icon by index (all from VcIcons): 0 modules, 1 screenshots, 2 brush, 3 gear, 4 people, 5 config boxes,
    * 6 stats, 7 notes, 8 calculator, 9 search, 10 player, 11 bolt, 12 shirt, 13 sparkle, 14 3D cube, 15 shield, 16 monitor,
    * 17 FPS gauge, 18 clouds, 19 speaker, 20 bounce, 21 layout window, 22 chip, 23 power. Index = VcIcons id.
    */
   public static void sidebarIcon(DrawContext context, int index, int x, int y, int size, int argb) {
      VcIcons.draw(context, index, x, y, size, argb);
   }

   /** Page icon for a GUI tab (0 Modules ... 8 Cosmetics). Always draws; kept boolean for the old call sites. */
   public static boolean tabIcon(DrawContext context, int tab, int x, int y, int size, int argb) {
      int[] icons = {VcIcons.CUBES, VcIcons.CAMERA, VcIcons.BRUSH, VcIcons.GEAR, VcIcons.PEOPLE, VcIcons.BOXES, VcIcons.CHART, VcIcons.WINDOW, VcIcons.SHIRT};
      if (tab < 0 || tab >= icons.length) return false;
      VcIcons.draw(context, icons[tab], x, y, size, argb);
      return true;
   }

   /** Module category icons: 0 All, 1 Combat, 2 Items, 3 World, 4 HUD, 5 Player, 6 Active, 7 Visual. */
   public static void categoryIcon(DrawContext context, int index, int x, int y, int size, int argb) {
      int[] icons = {VcIcons.CUBES, VcIcons.SHIELD, VcIcons.BOXES, VcIcons.CLOUDS, VcIcons.WINDOW, VcIcons.BOUNCE, VcIcons.POWER, VcIcons.CUBE_AXES};
      VcIcons.draw(context, icons[Math.max(0, Math.min(icons.length - 1, index))], x, y, size, argb);
   }

   /** Draws a simple white glyph from a 5x5 char map, used for sidebar icon buttons. */
   public static void glyph(DrawContext context, int x, int y, int scale, char[][] map, int argb) {
      for (int row = 0; row < map.length; row++) {
         for (int col = 0; col < map[row].length; col++) {
            if (map[row][col] == '#') {
               context.fill(x + col * scale, y + row * scale, x + (col + 1) * scale, y + (row + 1) * scale, argb);
            }
         }
      }
   }

   // Glyph maps (5 wide)
   public static final char[][] GLYPH_SEARCH = {
      {'.', '#', '#', '#', '.'},
      {'#', '.', '.', '.', '#'},
      {'#', '.', '.', '.', '#'},
      {'#', '.', '.', '.', '#'},
      {'.', '#', '.', '.', '.'}
   };
}
