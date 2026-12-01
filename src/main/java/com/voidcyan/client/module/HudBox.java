package com.voidcyan.client.module;

import com.voidcyan.client.screen.SettingsStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * The panel behind the text HUD modules (FPS Counter, CPS, Armor Status...), drawn like the settings windows: a flat
 * rounded panel in the menu's background color with its hairline outline, dimmed labels next to the values. Each module
 * keeps its own background transparency (and color), border on/off and corner size. Keys are the module names, so each
 * module's settings screen shows its own panel settings.
 */
public final class HudBox {
   public static final class Style {
      /** 0 = solid, 100 = no background. */
      public int bgTransparency = 50;
      /** 0 = the menus' background color. */
      public int bgColor = 0x000000;
      public boolean border = true;
      /** On: the menus' hairline. Off: borderColor. */
      public boolean borderTheme = true;
      public int borderColor = 0xFFFFFF;
      public int borderWidth = 1;
      /** Corner size in pixels (0 = square). */
      public int roundness = 5;
      /** No background and no border at all: just the text/icons. */
      public boolean transparent = false;
   }

   private static final String[] MODULES = {
      "FPS Counter", "Coordinates", "CPS", "Compass", "Armor Status", "Stats HUD", "Combo Counter", "Notifications", "Ping Display",
      "ReachDisplay", "SpeedDisplay", "BiomeDisplay", "EntityCounter", "IRL Clock", "TotemCounter", "ArrowCounter", "Pack Display",
      "TPS Display", "FPS Graph", "Server Info", "Stopwatch", "Potion Status"
   };
   private static final Map<String, Style> STYLES = new LinkedHashMap<>();

   static {
      for (String m : MODULES) STYLES.put(m, new Style());
   }

   private HudBox() {
   }

   /** The module has box settings. */
   public static boolean has(String module) {
      return STYLES.containsKey(module);
   }

   public static Style style(String module) {
      return STYLES.computeIfAbsent(module, k -> new Style());
   }

   /** Background and border, corners (x0, y0) to (x1, y1) like DrawContext.fill. */
   public static void draw(DrawContext c, String module, int x0, int y0, int x1, int y1) {
      background(c, module, x0, y0, x1, y1);
      border(c, module, x0, y0, x1, y1);
   }

   public static final int MAX_ROUNDNESS = 16;

   private static int radius(Style s) {
      return MathHelper.clamp(s.roundness, 0, MAX_ROUNDNESS);
   }

   private static int opacity(Style s) {
      return Math.round((100 - MathHelper.clamp(s.bgTransparency, 0, 100)) * 2.55F);
   }

   /** The background is solid enough to carry text without a shadow. */
   public static boolean solid(String module) {
      Style s = style(module);
      return !s.transparent && opacity(s) >= 128;
   }

   public static void background(DrawContext c, String module, int x0, int y0, int x1, int y1) {
      Style s = style(module);
      int a = opacity(s);
      if (a <= 0 || s.transparent) return;
      int rgb = s.bgColor == 0 ? SettingsStyle.bgColor : s.bgColor;
      HudPaint.rect(c, x0, y0, x1 - x0, y1 - y0, radius(s), a << 24 | rgb & 0xFFFFFF, !s.border);
   }

   public static void border(DrawContext c, String module, int x0, int y0, int x1, int y1) {
      Style s = style(module);
      if (!s.border || s.transparent) return;
      int col = s.borderTheme ? HudPaint.hairline(1.0F) : 0xC0000000 | s.borderColor & 0xFFFFFF;
      HudPaint.outline(c, x0, y0, x1 - x0, y1 - y0, radius(s), col);
   }

   /**
    * HUD text: "Label: value" is drawn as a dimmed label and the value in valueColor (text without a label is all
    * valueColor). Returns the drawn width.
    */
   public static int text(DrawContext c, TextRenderer tr, String module, String text, int x, int y, int valueColor) {
      boolean solid = solid(module);
      int cut = text.indexOf(": ");
      if (cut < 0) {
         HudPaint.text(c, tr, text, x, y, valueColor, solid);
         return tr.getWidth(text);
      }
      String label = text.substring(0, cut), value = text.substring(cut + 2);
      HudPaint.text(c, tr, label, x, y, HudPaint.muted(), solid);
      int vx = x + tr.getWidth(label) + 4;
      HudPaint.text(c, tr, value, vx, y, valueColor, solid);
      return vx - x + tr.getWidth(value);
   }

   /** Width text() draws: the ": " becomes a 4px gap. */
   public static int textWidth(TextRenderer tr, String text) {
      int cut = text.indexOf(": ");
      if (cut < 0) return tr.getWidth(text);
      return tr.getWidth(text.substring(0, cut)) + 4 + tr.getWidth(text.substring(cut + 2));
   }

   // ---- config ----

   private static String prefix(String module) {
      return "hb." + module.replace(" ", "") + ".";
   }

   public static void load(Properties p) {
      for (Map.Entry<String, Style> e : STYLES.entrySet()) {
         String k = prefix(e.getKey());
         Style s = e.getValue();
         try {
            s.bgTransparency = MathHelper.clamp(Integer.parseInt(p.getProperty(k + "bgTransparency", "50").trim()), 0, 100);
            s.bgColor = Integer.parseInt(p.getProperty(k + "bgColor", "0").trim()) & 0xFFFFFF;
            s.borderColor = Integer.parseInt(p.getProperty(k + "borderColor", String.valueOf(0xFFFFFF)).trim()) & 0xFFFFFF;
            s.borderWidth = MathHelper.clamp(Integer.parseInt(p.getProperty(k + "borderWidth", "1").trim()), 1, 4);
            // Older configs only had Rounded Corners on (7px) or off (5px)
            String old = Boolean.parseBoolean(p.getProperty(k + "rounded", "false")) ? "7" : "5";
            s.roundness = MathHelper.clamp(Integer.parseInt(p.getProperty(k + "roundness", old).trim()), 0, MAX_ROUNDNESS);
         } catch (NumberFormatException ignored) {
         }
         s.border = Boolean.parseBoolean(p.getProperty(k + "border", "true"));
         s.borderTheme = Boolean.parseBoolean(p.getProperty(k + "borderTheme", "true"));
         s.transparent = Boolean.parseBoolean(p.getProperty(k + "transparent", "false"));
      }
   }

   public static void save(Properties p) {
      for (Map.Entry<String, Style> e : STYLES.entrySet()) {
         String k = prefix(e.getKey());
         Style s = e.getValue();
         p.setProperty(k + "bgTransparency", String.valueOf(s.bgTransparency));
         p.setProperty(k + "bgColor", String.valueOf(s.bgColor));
         p.setProperty(k + "border", String.valueOf(s.border));
         p.setProperty(k + "borderTheme", String.valueOf(s.borderTheme));
         p.setProperty(k + "borderColor", String.valueOf(s.borderColor));
         p.setProperty(k + "borderWidth", String.valueOf(s.borderWidth));
         p.setProperty(k + "roundness", String.valueOf(s.roundness));
         p.setProperty(k + "transparent", String.valueOf(s.transparent));
      }
   }
}
