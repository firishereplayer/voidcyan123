package com.voidcyan.client.screen;

import java.util.Properties;
import java.util.Random;

/**
 * Everything about how the module settings windows look: colors, shapes, controls, text, header/footer and motion,
 * plus a set of ready-made themes. Every public static int/boolean field here is saved to the config as "ss.<name>"
 * and is part of the shareable style code.
 */
public final class SettingsStyle {
   private SettingsStyle() {
   }

   // ---- Colors ----
   /** 0 theme color, 1 custom accent, 2 rainbow. */
   public static int accentMode = 0;
   public static int accentColor = 0x5AA9FF;
   public static int rainbowSpeed = 6;
   public static int bgColor = 0x111216;
   public static int bgOpacity = 97;
   public static int textColor = 0xE8EAF0;
   public static int mutedColor = 0x7D8392;
   public static int trackColor = 0x2A2D36;
   public static int knobColor = 0xF4F5F8;
   public static int outlineColor = 0xFFFFFF;
   public static int outlineOpacity = 9;
   public static int dividerOpacity = 5;
   public static int hoverStrength = 5;
   public static int backdropColor = 0x05060A;
   public static int backdropDim = 62;

   // ---- Shape ----
   public static int windowRadius = 14;
   public static int controlRadius = 6;
   public static int windowWidth = 370;
   public static int maxHeight = 92;
   /** Size of the whole window (text and controls too), in percent; snapped so text stays sharp. */
   public static int size = 100;
   /** Size picked on a slider inside a settings window; applied when the mouse is released so the window doesn't resize mid-drag. */
   static int pendingSize = -1;
   /** 0 center, 1 left, 2 right. */
   public static int position = 0;
   /** 0 compact, 1 normal, 2 roomy, 3 spacious. */
   public static int density = 1;
   /** 0 lines, 1 cards, 2 plain, 3 zebra, 4 boxed. */
   public static int rowStyle = 0;
   public static int shadow = 63;
   public static boolean outline = true;
   public static boolean accentLine = false;
   public static boolean accentGlow = false;

   // ---- Controls ----
   /** 0 pill, 1 large pill, 2 square, 3 checkbox, 4 radio, 5 ON/OFF text. */
   public static int toggleStyle = 0;
   /** 0 line, 1 thick, 2 bar, 3 thin, 4 stepped. */
   public static int sliderStyle = 0;
   /** 0 circle, 1 square, 2 ring, 3 capsule. */
   public static int knobStyle = 0;
   /** 0 plain, 1 badge, 2 accent, 3 hidden. */
   public static int valueStyle = 0;
   public static int segmentMax = 4;
   public static int dropdownWidth = 140;
   public static boolean rowClickToggles = true;
   public static boolean showHex = true;

   // ---- Text ----
   /** 0 normal, 1 UPPERCASE, 2 lowercase. */
   public static int labelCase = 0;
   public static boolean boldLabels = false;
   public static boolean textShadow = false;
   public static boolean rowDescriptions = true;

   // ---- Header & footer ----
   /** 0 left, 1 center. */
   public static int titleAlign = 0;
   public static boolean largeTitle = false;
   public static boolean titleIcon = false;
   public static boolean moduleDescription = true;
   public static boolean headerLine = true;
   public static boolean closeButton = true;
   public static boolean styleButton = true;
   public static boolean footer = true;

   // ---- Motion ----
   /** 0 slide up, 1 fade, 2 zoom, 3 slide in, 4 drop, 5 none. */
   public static int openAnim = 0;
   public static int animSpeed = 100;
   public static boolean stagger = true;
   public static boolean hoverEffects = true;
   public static int scrollSmooth = 25;
   public static boolean edgeFade = true;
   /** 0 hidden, 1 thin, 2 wide. */
   public static int scrollbar = 1;

   /** Index into PRESETS, or -1 once something was changed by hand. */
   public static int preset = 0;

   public static final String[] ACCENT_MODES = {"Theme Color", "Custom", "Rainbow"};
   public static final String[] POSITIONS = {"Center", "Left", "Right"};
   public static final String[] DENSITIES = {"Compact", "Normal", "Roomy", "Spacious"};
   public static final String[] ROW_STYLES = {"Lines", "Cards", "Plain", "Zebra", "Boxed"};
   public static final String[] TOGGLE_STYLES = {"Pill", "Large Pill", "Square", "Checkbox", "Radio", "ON / OFF"};
   public static final String[] SLIDER_STYLES = {"Line", "Thick", "Bar", "Thin", "Stepped"};
   public static final String[] KNOB_STYLES = {"Circle", "Square", "Ring", "Capsule"};
   public static final String[] VALUE_STYLES = {"Plain", "Badge", "Accent", "Hidden"};
   public static final String[] LABEL_CASES = {"Normal", "UPPERCASE", "lowercase"};
   public static final String[] ALIGNS = {"Left", "Center"};
   public static final String[] OPEN_ANIMS = {"Slide Up", "Fade", "Zoom", "Slide In", "Drop", "None"};
   public static final String[] SCROLLBARS = {"Hidden", "Thin", "Wide"};
   public static final String[] PRESETS = {
      "VoidCyan", "Midnight", "OLED", "Glass", "Paper", "Terminal", "Sakura", "Sunset", "Ocean", "Nord", "Dracula", "Catppuccin",
      "Retro", "Neon", "Compact", "Mono"
   };

   // ---- derived values used while drawing ----

   public static int rowHeight() {
      return new int[]{30, 36, 42, 48}[Math.max(0, Math.min(3, density))];
   }

   /** Vertical shift of a row's content so it stays centered at any density. */
   public static int rowPad() {
      return (rowHeight() - 36) / 2;
   }

   public static int accent(int themeRgb) {
      return switch (accentMode) {
         case 1 -> accentColor & 0xFFFFFF;
         case 2 -> java.awt.Color.HSBtoRGB((System.currentTimeMillis() * Math.max(1, rainbowSpeed) / 40 % 3600) / 3600.0F, 0.7F, 1.0F) & 0xFFFFFF;
         default -> themeRgb & 0xFFFFFF;
      };
   }

   public static int bg() {
      return Math.round(Math.max(0, Math.min(100, bgOpacity)) * 2.55F) << 24 | bgColor & 0xFFFFFF;
   }

   public static boolean lightBg() {
      return luma(bgColor) > 140;
   }

   /** Translucent wash of the text color: hover fills, field backgrounds, dividers. */
   public static int overlay(int a) {
      // Light themes need a little more ink for the same visual weight
      if (lightBg()) a = a * 3 / 2;
      return Math.max(0, Math.min(255, a)) << 24 | textColor & 0xFFFFFF;
   }

   public static int pct(int percent) {
      return Math.round(Math.max(0, Math.min(100, percent)) * 2.55F);
   }

   public static int luma(int rgb) {
      return ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10;
   }

   public static float speed() {
      return Math.max(0.25F, animSpeed / 100.0F);
   }

   public static String cased(String s) {
      return switch (labelCase) {
         case 1 -> s.toUpperCase();
         case 2 -> s.toLowerCase();
         default -> s;
      };
   }

   // ---- presets ----

   private static void defaults() {
      accentMode = 0;
      accentColor = 0x5AA9FF;
      rainbowSpeed = 6;
      bgColor = 0x111216;
      bgOpacity = 97;
      textColor = 0xE8EAF0;
      mutedColor = 0x7D8392;
      trackColor = 0x2A2D36;
      knobColor = 0xF4F5F8;
      outlineColor = 0xFFFFFF;
      outlineOpacity = 9;
      dividerOpacity = 5;
      hoverStrength = 5;
      backdropColor = 0x05060A;
      backdropDim = 62;
      windowRadius = 14;
      controlRadius = 6;
      windowWidth = 370;
      maxHeight = 92;
      size = 100;
      position = 0;
      density = 1;
      rowStyle = 0;
      shadow = 63;
      outline = true;
      accentLine = false;
      accentGlow = false;
      toggleStyle = 0;
      sliderStyle = 0;
      knobStyle = 0;
      valueStyle = 0;
      segmentMax = 4;
      dropdownWidth = 140;
      rowClickToggles = true;
      showHex = true;
      labelCase = 0;
      boldLabels = false;
      textShadow = false;
      rowDescriptions = true;
      titleAlign = 0;
      largeTitle = false;
      titleIcon = false;
      moduleDescription = true;
      headerLine = true;
      closeButton = true;
      styleButton = true;
      footer = true;
      openAnim = 0;
      animSpeed = 100;
      stagger = true;
      hoverEffects = true;
      scrollSmooth = 25;
      edgeFade = true;
      scrollbar = 1;
   }

   private static void palette(int bg, int text, int muted, int track, int knob, int accent) {
      bgColor = bg;
      textColor = text;
      mutedColor = muted;
      trackColor = track;
      knobColor = knob;
      if (accent >= 0) {
         accentMode = 1;
         accentColor = accent;
      }
   }

   public static void applyPreset(int index) {
      defaults();
      preset = Math.max(0, Math.min(PRESETS.length - 1, index));
      switch (preset) {
         case 1 -> { // Midnight
            palette(0x0D1220, 0xDCE3F2, 0x6E7A96, 0x1E2638, 0xF2F5FB, 0x5B8CFF);
            outlineColor = 0x8FA8FF;
            outlineOpacity = 12;
            backdropColor = 0x020410;
         }
         case 2 -> { // OLED
            palette(0x000000, 0xFFFFFF, 0x8A8A8A, 0x222222, 0xFFFFFF, 0xFFFFFF);
            bgOpacity = 100;
            outlineOpacity = 14;
            shadow = 0;
            backdropDim = 88;
            backdropColor = 0x000000;
            dividerOpacity = 8;
         }
         case 3 -> { // Glass
            palette(0x1A1D28, 0xF2F4FA, 0x9AA2B8, 0x3A3F52, 0xFFFFFF, -1);
            bgOpacity = 70;
            outlineOpacity = 22;
            windowRadius = 18;
            controlRadius = 9;
            rowStyle = 1;
            shadow = 80;
            backdropDim = 35;
            hoverStrength = 8;
            openAnim = 2;
         }
         case 4 -> { // Paper (light)
            palette(0xF5F6F8, 0x1B1D22, 0x6B7080, 0xD5D8DF, 0xFFFFFF, 0x2F6BFF);
            bgOpacity = 100;
            outlineColor = 0x000000;
            outlineOpacity = 10;
            backdropColor = 0x000000;
            backdropDim = 40;
            shadow = 45;
            dividerOpacity = 6;
         }
         case 5 -> { // Terminal
            palette(0x030703, 0x7CFF8A, 0x3E8A48, 0x123016, 0x7CFF8A, 0x39FF6A);
            bgOpacity = 100;
            windowRadius = 0;
            controlRadius = 0;
            outlineColor = 0x39FF6A;
            outlineOpacity = 35;
            toggleStyle = 5;
            sliderStyle = 2;
            knobStyle = 1;
            valueStyle = 2;
            labelCase = 1;
            titleIcon = false;
            shadow = 0;
            openAnim = 5;
            stagger = false;
            backdropColor = 0x000000;
            backdropDim = 85;
         }
         case 6 -> { // Sakura
            palette(0x1E1418, 0xFFE6EF, 0xB98A9C, 0x3A2730, 0xFFFFFF, 0xFF8FB8);
            windowRadius = 18;
            controlRadius = 9;
            rowStyle = 1;
            outlineColor = 0xFF8FB8;
            outlineOpacity = 18;
            accentGlow = true;
            toggleStyle = 1;
         }
         case 7 -> { // Sunset
            palette(0x1C1220, 0xFFE9DC, 0xB38C8C, 0x35233A, 0xFFF4EC, 0xFF8A4C);
            accentLine = true;
            accentGlow = true;
            outlineColor = 0xFF8A4C;
            outlineOpacity = 16;
            valueStyle = 1;
         }
         case 8 -> { // Ocean
            palette(0x0B1A20, 0xD8F3F7, 0x6E9AA5, 0x173039, 0xF0FDFF, 0x2FD3C8);
            rowStyle = 3;
            outlineColor = 0x2FD3C8;
            outlineOpacity = 14;
            knobStyle = 2;
         }
         case 9 -> { // Nord
            palette(0x2E3440, 0xECEFF4, 0x8F9BB3, 0x434C5E, 0xECEFF4, 0x88C0D0);
            bgOpacity = 100;
            windowRadius = 10;
            controlRadius = 4;
            outlineOpacity = 6;
            rowStyle = 4;
         }
         case 10 -> { // Dracula
            palette(0x282A36, 0xF8F8F2, 0x8A90B4, 0x44475A, 0xF8F8F2, 0xBD93F9);
            bgOpacity = 100;
            outlineColor = 0xBD93F9;
            outlineOpacity = 20;
            valueStyle = 2;
            toggleStyle = 1;
         }
         case 11 -> { // Catppuccin
            palette(0x1E1E2E, 0xCDD6F4, 0x7F849C, 0x313244, 0xF5E0DC, 0xCBA6F7);
            bgOpacity = 100;
            windowRadius = 16;
            controlRadius = 8;
            rowStyle = 1;
            outlineOpacity = 7;
            knobStyle = 2;
         }
         case 12 -> { // Retro
            palette(0x2B2B2B, 0xFFFFFF, 0xA0A0A0, 0x555555, 0xC6C6C6, -1);
            bgOpacity = 100;
            windowRadius = 0;
            controlRadius = 0;
            outlineColor = 0x000000;
            outlineOpacity = 100;
            toggleStyle = 2;
            sliderStyle = 2;
            knobStyle = 1;
            textShadow = true;
            rowStyle = 4;
            shadow = 0;
            openAnim = 5;
            stagger = false;
            hoverEffects = false;
         }
         case 13 -> { // Neon
            palette(0x0A0612, 0xF2E9FF, 0x8C7AA8, 0x24163A, 0xFFFFFF, 0xFF2BD6);
            outlineColor = 0xFF2BD6;
            outlineOpacity = 40;
            accentGlow = true;
            accentLine = true;
            valueStyle = 2;
            knobStyle = 2;
            sliderStyle = 1;
            titleIcon = true;
            openAnim = 2;
         }
         case 14 -> { // Compact
            density = 0;
            windowWidth = 320;
            rowDescriptions = false;
            moduleDescription = false;
            footer = false;
            windowRadius = 10;
            controlRadius = 5;
            stagger = false;
            animSpeed = 160;
         }
         case 15 -> { // Mono
            palette(0x141414, 0xEDEDED, 0x808080, 0x2C2C2C, 0xEDEDED, 0xEDEDED);
            bgOpacity = 100;
            outlineOpacity = 12;
            windowRadius = 8;
            controlRadius = 4;
            labelCase = 1;
            valueStyle = 1;
            toggleStyle = 2;
         }
         default -> {
         }
      }
   }

   /** Random but readable: dark or light base, a vivid accent and random shapes and controls. */
   public static void randomize() {
      Random r = new Random();
      defaults();
      boolean light = r.nextInt(5) == 0;
      float hue = r.nextFloat();
      int base = java.awt.Color.HSBtoRGB(hue, 0.25F + r.nextFloat() * 0.3F, light ? 0.96F : 0.06F + r.nextFloat() * 0.08F) & 0xFFFFFF;
      int text = light ? 0x1B1D22 : java.awt.Color.HSBtoRGB(hue, 0.08F, 0.95F) & 0xFFFFFF;
      int muted = GuiStyle.blend(text, base, 0.45F);
      int track = GuiStyle.blend(base, text, light ? 0.18F : 0.14F);
      int accent = java.awt.Color.HSBtoRGB((hue + 0.3F + r.nextFloat() * 0.4F) % 1.0F, 0.6F + r.nextFloat() * 0.35F, 1.0F) & 0xFFFFFF;
      palette(base, text, muted, track, light ? 0xFFFFFF : 0xF4F5F8, accent);
      outlineColor = r.nextBoolean() ? accent : text;
      outlineOpacity = 6 + r.nextInt(30);
      bgOpacity = 75 + r.nextInt(26);
      windowRadius = r.nextInt(5) * 5;
      controlRadius = Math.min(9, windowRadius / 2);
      rowStyle = r.nextInt(ROW_STYLES.length);
      toggleStyle = r.nextInt(TOGGLE_STYLES.length);
      sliderStyle = r.nextInt(SLIDER_STYLES.length);
      knobStyle = r.nextInt(KNOB_STYLES.length);
      valueStyle = r.nextInt(3);
      density = r.nextInt(3);
      accentLine = r.nextBoolean();
      accentGlow = r.nextInt(3) == 0;
      titleIcon = r.nextBoolean();
      titleAlign = r.nextInt(4) == 0 ? 1 : 0;
      openAnim = r.nextInt(5);
      labelCase = r.nextInt(5) == 0 ? 1 : 0;
      preset = -1;
   }

   // ---- persistence and sharing ----

   public static void save(Properties props) {
      StyleFields.save(SettingsStyle.class, "ss.", props);
   }

   public static void load(Properties props) {
      StyleFields.load(SettingsStyle.class, "ss.", props);
   }

   /** Never reorder: share codes point at options by their place in this list. New options go at the end. */
   private static final String[] CODE_ORDER = {
      "accentMode", "accentColor", "rainbowSpeed", "bgColor", "bgOpacity", "textColor", "mutedColor", "trackColor", "knobColor", "outlineColor",
      "outlineOpacity", "dividerOpacity", "hoverStrength", "backdropColor", "backdropDim", "windowRadius", "controlRadius", "windowWidth", "maxHeight",
      "size", "position", "density", "rowStyle", "shadow", "outline", "accentLine", "accentGlow", "toggleStyle", "sliderStyle", "knobStyle",
      "valueStyle", "segmentMax", "dropdownWidth", "rowClickToggles", "showHex", "labelCase", "boldLabels", "textShadow", "rowDescriptions",
      "titleAlign", "largeTitle", "titleIcon", "moduleDescription", "headerLine", "closeButton", "styleButton", "footer", "openAnim", "animSpeed",
      "stagger", "hoverEffects", "scrollSmooth", "edgeFade", "scrollbar"
   };

   /** Short shareable code: the closest theme plus what differs (a plain theme is about 6 characters). */
   public static String exportCode() {
      return StyleFields.shortCode(SettingsStyle.class, "VCS-", CODE_ORDER, PRESETS.length, SettingsStyle::applyPreset);
   }

   /** Applies a code from exportCode() (or a long one from earlier versions); false when the text is not one. */
   public static boolean importCode(String code) {
      int r = StyleFields.applyShortCode(SettingsStyle.class, "VCS-", CODE_ORDER, PRESETS.length, SettingsStyle::applyPreset, code);
      if (r != -2) {
         preset = r;
         return true;
      }

      if (!StyleFields.importCode(SettingsStyle.class, "ss.", "VCSTYLE:", code)) return false;
      preset = -1;
      return true;
   }
}
