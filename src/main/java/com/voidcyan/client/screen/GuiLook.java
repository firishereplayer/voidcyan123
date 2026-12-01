package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;
import java.util.Random;

/**
 * How the main ClickGUI looks: window size, transparency and glow, module buttons, toggles, category buttons and text,
 * plus ready-made themes. Every public static int/boolean field is saved as "gl.<name>" and is part of the style code.
 */
public final class GuiLook {
   private GuiLook() {
   }

   // ---- Window ----
   public static int windowWidth = 62;
   public static int windowHeight = 72;
   public static int windowOpacity = 93;
   public static int windowRadius = 12;
   public static int outlineOpacity = 22;
   public static int sidebarOpacity = 100;
   public static int backdropDim = 0;

   // ---- Glow ----
   /** 0 theme color, 1 custom, 2 rainbow, 3 off. */
   public static int glowMode = 0;
   public static int glowColor = 0x5AA9FF;
   public static int glowStrength = 100;
   public static int glowSize = 14;
   public static boolean glowPulse = false;

   // ---- Module buttons ----
   /** 0 = automatic. */
   public static int cardHeight = 0;
   public static int cardGap = 8;
   /** 0 = automatic (two in Cool, one otherwise). */
   public static int columns = 0;
   /** -1 = automatic per GUI type. */
   public static int cardRadius = -1;
   /** 0 classic, 1 outline, 2 glow, 3 side bar, 4 solid, 5 underline. */
   public static int enabledStyle = 0;
   public static int hoverLift = 2;
   public static boolean hoverGlow = false;
   public static boolean cardDescriptions = true;
   public static boolean accentNames = true;

   // ---- Toggles & buttons ----
   public static int toggleScale = 100;
   /** 0 pill, 1 square, 2 checkbox, 3 radio. */
   public static int toggleStyle = 0;
   public static int buttonRadius = 4;
   public static int buttonPadding = 11;
   public static int buttonOpacity = 100;

   // ---- Text ----
   public static boolean textShadow = true;
   public static int titleScale = 160;

   // ---- Per-part sizes, roundness, transparency and colors (-1 = automatic) ----
   public static int windowColor = -1;
   public static int sidebarWidth = 150;
   public static int sidebarRadius = -1;
   public static int sidebarColor = -1;
   public static int sidebarDivider = -1;
   public static int catButtonHeight = 23;
   public static int catButtonSpacing = 4;
   public static int catButtonRadius = 4;
   public static int catButtonOpacity = 100;
   public static int catIconSize = 15;
   public static int logoSize = 24;
   public static int logoRadius = -1;
   /** Corners of the box behind the logo and name (when it has a background). */
   public static int brandRadius = 6;
   public static int profileRadius = 5;
   public static int profileOpacity = 100;
   public static int profileBorder = 100;
   public static int profileColor = -1;
   public static int pageButtonSize = 15;
   public static int pageButtonRadius = 4;
   public static int contentRadius = 10;
   public static int contentOpacity = 100;
   public static int contentColor = -1;
   /** 0 = automatic (a third of the width, at most 240). */
   public static int searchWidth = 0;
   public static int searchHeight = 20;
   public static int searchRadius = 5;
   public static int searchOpacity = 100;
   public static int searchBorder = 100;
   public static int searchColor = -1;
   public static int chipHeight = 18;
   public static int chipColor = -1;
   public static int cardBorder = 2;
   public static int cardColor = -1;
   public static int cardOnColor = -1;
   public static int toggleWidth = 40;
   public static int toggleHeight = 16;
   public static int toggleRadius = -1;
   public static int knobSize = 100;
   public static int toggleOnColor = -1;
   public static int toggleOffColor = -1;
   public static int knobColor = -1;
   public static int scrollbarWidth = 4;
   public static int scrollbarRadius = -1;
   public static int scrollbarOpacity = 100;
   public static int scrollbarColor = -1;

   // ---- Square GUI extras ----
   /** 0 client theme color, 1 custom, 2 rainbow: the accent of the whole ClickGUI. */
   public static int accentMode = 0;
   public static int accentColor = 0x3FD7E6;
   public static boolean squareBlur = true;
   public static int squareDim = 47;
   public static int topSheen = 100;
   /** 0 fill + outline, 1 fill, 2 outline, 3 side bar, 4 text only, 5 underline, 6 glow. */
   public static int catSelectStyle = 0;
   public static int catHover = 100;
   public static boolean catIcons = true;
   public static boolean catLabel = true;
   public static int catTop = 70;
   public static boolean showBrand = true;
   public static String brandName = "VoidCyan";
   public static String brandSub = "v1.0.0";
   public static int profileHeight = 76;
   public static boolean playerHead = true;
   public static boolean playerName = true;
   public static boolean showSearch = true;
   public static boolean showSortButtons = true;
   public static String pageTitle = "";
   public static int namePadding = 16;
   public static int nameColor = -1;
   public static int descColor = -1;
   public static int descOpacity = 55;
   public static boolean showChevron = true;
   /** Effect on the module under the mouse (HOVER_STYLES) and its color (-1 = the glow / theme color). */
   public static int hoverStyle = 0;
   public static int hoverColor = -1;
   /** How names of modules that are on are colored (NAME_ON_MODES) and the colors Custom, Gradient and Flow use. */
   public static int nameOnMode = 0;
   public static int nameOnColor = 0xFFD35A;
   public static int nameOnColor2 = 0xFF5AD7;

   // ---- Effects: a line around the window, and particles, vignette and glow behind it ----
   /** EDGE_STYLES, 0 = no line. */
   public static int edgeLine = 0;
   public static int edgeThickness = 1;
   /** -1 = the accent. */
   public static int edgeColor = -1;
   public static int edgeOpacity = 80;
   /** GuiParticles.KINDS, 0 = off. */
   public static int bgParticles = 0;
   public static int bgParticleCount = 40;
   public static int bgParticleSpeed = 100;
   public static int bgParticleSize = 100;
   /** -1 = follows the particle kind and the accent. */
   public static int bgParticleColor = -1;
   public static int bgParticleOpacity = 70;
   public static int bgParticleWind = 0;
   /** Darker screen edges, 0..100. */
   public static int bgVignette = 0;
   /** Soft accent light in the middle, 0..60. */
   public static int bgGlow = 0;

   /** Index into PRESETS, or -1 once something was changed by hand. */
   public static int preset = 0;

   public static final String[] GLOW_MODES = {"Theme Color", "Custom", "Rainbow", "Off"};
   public static final String[] ENABLED_STYLES = {"Classic", "Outline", "Glow", "Side Bar", "Solid", "Underline"};
   public static final String[] ACCENT_MODES = {"Theme Color", "Custom", "Rainbow"};
   public static final String[] CAT_STYLES = {"Fill + Outline", "Fill", "Outline", "Side Bar", "Text Only", "Underline", "Glow"};
   public static final String[] TOGGLE_STYLES = {"Pill", "Square", "Checkbox", "Radio"};
   public static final String[] PRESETS = {"Default", "Glow", "Glass", "Minimal", "Compact", "Big Buttons", "Solid", "Bubbly", "Sharp", "Neon Pulse"};
   public static final String[] HOVER_STYLES = {"Classic", "Accent Border", "Side Bar", "Underline", "Fill Sweep", "Gradient", "Shine", "Corners", "Outline Pulse", "Neon", "Trace", "Scale Up", "Shadow Drop"};
   public static final int HOVER_SCALE = 11;
   public static final String[] NAME_ON_MODES = {"Theme Color", "Custom", "Rainbow", "Gradient", "Flow"};
   public static final String[] EDGE_STYLES = {"Off", "Solid", "Pulse", "Rainbow", "Shimmer", "Corners"};

   // ---- derived ----

   /** The ClickGUI accent color for this frame (opaque ARGB). */
   public static int accent() {
      return 0xFF000000 | switch (accentMode) {
         case 1 -> accentColor & 0xFFFFFF;
         case 2 -> java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 8000L / 8000.0F, 0.7F, 1.0F) & 0xFFFFFF;
         default -> VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      };
   }

   /** Glow color for this frame, or -1 when glow is off. */
   public static int glowRgb(int themeRgb) {
      return switch (glowMode) {
         case 1 -> glowColor & 0xFFFFFF;
         case 2 -> java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 6000L / 6000.0F, 0.75F, 1.0F) & 0xFFFFFF;
         case 3 -> -1;
         default -> themeRgb & 0xFFFFFF;
      };
   }

   /** 0..2 glow strength for this frame (breathes when Pulse is on). */
   public static float glowFactor() {
      float k = Math.max(0, glowStrength) / 100.0F;
      if (glowPulse) k *= 0.6F + 0.4F * (float)Math.sin(System.currentTimeMillis() / 450.0);
      return k;
   }

   public static float toggleK() {
      return Math.max(0.4F, Math.min(2.5F, toggleScale / 100.0F));
   }

   /** Width and height multipliers for a toggle drawn in a box of the stock 40 x 16 proportions. */
   public static float toggleWK() {
      return toggleK() * Math.max(8, toggleWidth) / 40.0F;
   }

   public static float toggleHK() {
      return toggleK() * Math.max(6, toggleHeight) / 16.0F;
   }

   /** Search bar width for a header of the given width. */
   public static int searchW(int width) {
      return searchWidth > 0 ? Math.min(width - 40, searchWidth) : Math.min(240, width / 3);
   }

   /** A color option, or the fallback when it is on automatic. */
   public static int or(int custom, int fallback) {
      return custom >= 0 ? custom & 0xFFFFFF : fallback;
   }

   /** Color of the hover effects: the hover color, else the glow color, else the theme. */
   public static int hoverRgb(int themeRgb) {
      if (hoverColor >= 0) return hoverColor & 0xFFFFFF;
      int g = glowRgb(themeRgb);
      return g >= 0 ? g : themeRgb & 0xFFFFFF;
   }

   /** Names of modules that are on change color letter by letter (Rainbow, Gradient, Flow). */
   public static boolean nameOnPerLetter() {
      return nameOnMode >= 2;
   }

   /** Color of letter i (of n) in the name of a module that is on. */
   public static int nameOnRgb(int themeRgb, int i, int n) {
      long now = System.currentTimeMillis();
      return switch (nameOnMode) {
         case 1 -> nameOnColor & 0xFFFFFF;
         case 2 -> java.awt.Color.HSBtoRGB(now % 4000L / 4000.0F - i * 0.035F, 0.6F, 1.0F) & 0xFFFFFF;
         case 3 -> GuiStyle.blend(nameOnColor & 0xFFFFFF, nameOnColor2 & 0xFFFFFF, n <= 1 ? 0.0F : i / (float)(n - 1)) & 0xFFFFFF;
         case 4 -> GuiStyle.blend(nameOnColor & 0xFFFFFF, nameOnColor2 & 0xFFFFFF, 0.5F + 0.5F * (float)Math.sin(now / 420.0 - i * 0.45)) & 0xFFFFFF;
         default -> themeRgb & 0xFFFFFF;
      };
   }

   // ---- presets ----

   private static void defaults() {
      load(DEFAULTS);
      VoidCyanClient.guiCardOpacity = 58;
   }

   public static void applyPreset(int index) {
      defaults();
      preset = Math.max(0, Math.min(PRESETS.length - 1, index));
      switch (preset) {
         case 1 -> { // Glow
            glowStrength = 190;
            glowSize = 22;
            enabledStyle = 2;
            hoverGlow = true;
            hoverStyle = 9;
         }
         case 2 -> { // Glass
            windowOpacity = 68;
            sidebarOpacity = 55;
            outlineOpacity = 40;
            windowRadius = 18;
            cardRadius = 14;
            glowStrength = 60;
            VoidCyanClient.guiCardOpacity = 35;
         }
         case 3 -> { // Minimal
            glowMode = 3;
            outlineOpacity = 10;
            enabledStyle = 3;
            cardRadius = 6;
            textShadow = false;
            hoverLift = 0;
            accentNames = false;
         }
         case 4 -> { // Compact
            cardHeight = 30;
            catButtonHeight = 18;
            catButtonSpacing = 2;
            searchHeight = 16;
            chipHeight = 14;
            titleScale = 130;
            cardGap = 4;
            cardDescriptions = false;
            toggleScale = 80;
            columns = 2;
            windowRadius = 8;
            cardRadius = 6;
         }
         case 5 -> { // Big Buttons
            cardHeight = 60;
            catButtonHeight = 30;
            searchHeight = 26;
            chipHeight = 24;
            pageButtonSize = 18;
            titleScale = 200;
            cardGap = 10;
            toggleScale = 140;
            buttonPadding = 16;
            cardRadius = 14;
         }
         case 6 -> { // Solid
            windowOpacity = 100;
            glowMode = 3;
            enabledStyle = 4;
            VoidCyanClient.guiCardOpacity = 100;
         }
         case 7 -> { // Bubbly
            windowRadius = 24;
            catButtonRadius = 12;
            searchRadius = 10;
            pageButtonRadius = 8;
            profileRadius = 14;
            contentRadius = 20;
            toggleHeight = 18;
            cardRadius = 22;
            buttonRadius = 9;
            glowSize = 20;
            hoverLift = 4;
            toggleScale = 115;
         }
         case 8 -> { // Sharp
            windowRadius = 0;
            catButtonRadius = 0;
            searchRadius = 0;
            pageButtonRadius = 0;
            profileRadius = 0;
            contentRadius = 0;
            scrollbarRadius = 0;
            cardRadius = 0;
            buttonRadius = 0;
            toggleStyle = 1;
            enabledStyle = 1;
            glowSize = 8;
            hoverStyle = 7;
         }
         case 9 -> { // Neon Pulse
            glowMode = 2;
            glowPulse = true;
            glowStrength = 220;
            glowSize = 24;
            enabledStyle = 2;
            hoverGlow = true;
            outlineOpacity = 45;
            hoverStyle = 8;
         }
         default -> {
         }
      }
   }

   public static void randomize() {
      Random r = new Random();
      defaults();
      windowOpacity = 60 + r.nextInt(41);
      windowRadius = r.nextInt(5) * 6;
      outlineOpacity = 5 + r.nextInt(45);
      sidebarOpacity = 50 + r.nextInt(51);
      glowMode = r.nextInt(4);
      glowColor = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.7F, 1.0F) & 0xFFFFFF;
      glowStrength = 40 + r.nextInt(180);
      glowSize = 6 + r.nextInt(22);
      glowPulse = r.nextInt(3) == 0;
      cardHeight = r.nextBoolean() ? 0 : 30 + r.nextInt(31);
      cardGap = 2 + r.nextInt(12);
      columns = r.nextInt(4);
      cardRadius = r.nextInt(5) * 5;
      enabledStyle = r.nextInt(ENABLED_STYLES.length);
      hoverLift = r.nextInt(5);
      hoverGlow = r.nextBoolean();
      hoverStyle = r.nextInt(HOVER_STYLES.length);
      toggleScale = 80 + r.nextInt(61);
      toggleStyle = r.nextInt(TOGGLE_STYLES.length);
      buttonRadius = r.nextInt(10);
      buttonPadding = 7 + r.nextInt(12);
      preset = -1;
   }

   // ---- persistence and sharing ----

   public static void save(Properties props) {
      StyleFields.save(GuiLook.class, "gl.", props);
   }

   public static void load(Properties props) {
      StyleFields.load(GuiLook.class, "gl.", props);
   }

   /** Never reorder: share codes point at options by their place in this list. New options go at the end. */
   private static final String[] CODE_ORDER = {
      "windowWidth", "windowHeight", "windowOpacity", "windowRadius", "outlineOpacity", "sidebarOpacity", "backdropDim", "glowMode", "glowColor",
      "glowStrength", "glowSize", "glowPulse", "cardHeight", "cardGap", "columns", "cardRadius", "enabledStyle", "hoverLift", "hoverGlow",
      "cardDescriptions", "accentNames", "toggleScale", "toggleStyle", "buttonRadius", "buttonPadding", "buttonOpacity", "textShadow", "titleScale",
      "windowColor", "sidebarWidth", "sidebarRadius", "sidebarColor", "sidebarDivider", "catButtonHeight", "catButtonSpacing", "catButtonRadius",
      "catButtonOpacity", "catIconSize", "logoSize", "logoRadius", "profileRadius", "profileOpacity", "profileBorder", "profileColor",
      "pageButtonSize", "pageButtonRadius", "contentRadius", "contentOpacity", "contentColor", "searchWidth", "searchHeight", "searchRadius",
      "searchOpacity", "searchBorder", "searchColor", "chipHeight", "chipColor", "cardBorder", "cardColor", "cardOnColor", "toggleWidth",
      "toggleHeight", "toggleRadius", "knobSize", "toggleOnColor", "toggleOffColor", "knobColor", "scrollbarWidth", "scrollbarRadius",
      "scrollbarOpacity", "scrollbarColor", "accentMode", "accentColor", "squareBlur", "squareDim", "topSheen", "catSelectStyle", "catHover",
      "catIcons", "catLabel", "catTop", "showBrand", "brandName", "brandSub", "profileHeight", "playerHead", "playerName", "showSearch",
      "showSortButtons", "pageTitle", "namePadding", "nameColor", "descColor", "descOpacity", "showChevron", "hoverStyle", "hoverColor", "nameOnMode", "nameOnColor", "nameOnColor2", "brandRadius",
      "edgeLine", "edgeThickness", "edgeColor", "edgeOpacity", "bgParticles", "bgParticleCount", "bgParticleSpeed", "bgParticleSize",
      "bgParticleColor", "bgParticleOpacity", "bgParticleWind", "bgVignette", "bgGlow"
   };

   /** Short shareable code: the closest theme plus what differs (a plain theme is about 6 characters). */
   /**
    * The GUI share code: "VCG-" + this class's options, then "." + everything else that makes up the look (theme
    * colors and rainbow, GUI type and scale, opacities, animation, 3D atmosphere and environment, font, and the
    * settings window style), each only when it differs from the default.
    */
   public static String exportCode() {
      // Trying each theme for the shortest code also sets the button opacity; put it back afterwards
      int keepOpacity = VoidCyanClient.guiCardOpacity;
      String code = StyleFields.shortCode(GuiLook.class, "VCG-", CODE_ORDER, PRESETS.length, GuiLook::applyPreset);
      VoidCyanClient.guiCardOpacity = keepOpacity;
      String extras = exportExtras();
      return extras.isEmpty() ? code : code + "." + extras;
   }

   /** Applies a code from exportCode() (or a long one from earlier versions); false when the text is not one. */
   public static boolean importCode(String code) {
      code = code == null ? "" : code.trim();
      int dot = code.indexOf('.');
      String extras = null;
      if (code.startsWith("VCG-") && dot > 0) {
         extras = code.substring(dot + 1);
         code = code.substring(0, dot);
      }
      int r = StyleFields.applyShortCode(GuiLook.class, "VCG-", CODE_ORDER, PRESETS.length, GuiLook::applyPreset, code);
      if (r != -2) {
         preset = r;
         if (extras != null) importExtras(extras);
         VoidCyanClient.guiType = Math.max(0, Math.min(PerGuiStyles.TYPES - 1, VoidCyanClient.guiType));
         PerGuiStyles.adopt();
         return true;
      }

      if (!StyleFields.importCode(GuiLook.class, "gl.", "VCGUI:", code)) return false;
      preset = -1;
      return true;
   }

   // ---- the rest of the look, outside this class ----

   private record Extra(java.util.function.IntSupplier get, java.util.function.IntConsumer set, int def) {
   }

   private static int rgb(int r, int g, int b) {
      return (r & 255) << 16 | (g & 255) << 8 | b & 255;
   }

   /** Never reorder: codes store which of these differ from the default by position. New ones go at the end. */
   private static final Extra[] EXTRAS = {
      new Extra(() -> rgb(VoidCyanClient.primaryColorR, VoidCyanClient.primaryColorG, VoidCyanClient.primaryColorB), v -> {
         VoidCyanClient.primaryColorR = v >> 16 & 255;
         VoidCyanClient.primaryColorG = v >> 8 & 255;
         VoidCyanClient.primaryColorB = v & 255;
      }, 0x00FFFF),
      new Extra(() -> rgb(VoidCyanClient.secondaryColorR, VoidCyanClient.secondaryColorG, VoidCyanClient.secondaryColorB), v -> {
         VoidCyanClient.secondaryColorR = v >> 16 & 255;
         VoidCyanClient.secondaryColorG = v >> 8 & 255;
         VoidCyanClient.secondaryColorB = v & 255;
      }, 0xFF00FF),
      new Extra(() -> VoidCyanClient.rgbChromaEnabled ? 1 : 0, v -> VoidCyanClient.rgbChromaEnabled = v != 0, 0),
      new Extra(() -> VoidCyanClient.rgbSpeed, v -> VoidCyanClient.rgbSpeed = v, 5),
      new Extra(() -> VoidCyanClient.guiType, v -> VoidCyanClient.guiType = v, 0),
      new Extra(() -> Math.round(VoidCyanClient.clickGuiScale * 100.0F), v -> VoidCyanClient.clickGuiScale = Math.max(50, Math.min(400, v)) / 100.0F, 170),
      new Extra(() -> VoidCyanClient.guiAnimationDurationMs, v -> VoidCyanClient.guiAnimationDurationMs = v, 300),
      new Extra(() -> VoidCyanClient.guiBgOpacity, v -> VoidCyanClient.guiBgOpacity = v, 128),
      new Extra(() -> VoidCyanClient.clickGuiBgEnabled ? 1 : 0, v -> VoidCyanClient.clickGuiBgEnabled = v != 0, 1),
      new Extra(() -> VoidCyanClient.guiAtmosphere, v -> VoidCyanClient.guiAtmosphere = v, 1),
      new Extra(() -> VoidCyanClient.guiAtmosphereEnabled ? 1 : 0, v -> VoidCyanClient.guiAtmosphereEnabled = v != 0, 0),
      new Extra(() -> VoidCyanClient.guiCursorLight ? 1 : 0, v -> VoidCyanClient.guiCursorLight = v != 0, 1),
      new Extra(() -> VoidCyanClient.guiParallax ? 1 : 0, v -> VoidCyanClient.guiParallax = v != 0, 1),
      new Extra(() -> VoidCyanClient.guiCursorLightColor, v -> VoidCyanClient.guiCursorLightColor = v, -1),
      new Extra(() -> VoidCyanClient.guiEnvironment, v -> VoidCyanClient.guiEnvironment = v, 0),
      new Extra(() -> VoidCyanClient.guiAtmoOpacity, v -> VoidCyanClient.guiAtmoOpacity = v, 100),
      new Extra(() -> VoidCyanClient.guiEnvOpacity, v -> VoidCyanClient.guiEnvOpacity = v, 100),
      new Extra(() -> VoidCyanClient.guiCardOpacity, v -> VoidCyanClient.guiCardOpacity = Math.max(0, Math.min(100, v)), 58),
      new Extra(() -> com.voidcyan.client.util.ClientFonts.code(com.voidcyan.client.util.ClientFonts.font), v -> com.voidcyan.client.util.ClientFonts.font = com.voidcyan.client.util.ClientFonts.fromCode(v), 0),
   };

   private static void varint(java.io.ByteArrayOutputStream o, int v) {
      while ((v & ~0x7F) != 0) {
         o.write(v & 0x7F | 0x80);
         v >>>= 7;
      }
      o.write(v);
   }

   private static int readVarint(byte[] b, int[] pos) {
      int v = 0, shift = 0;
      while (true) {
         int x = b[pos[0]++] & 0xFF;
         v |= (x & 0x7F) << shift;
         if ((x & 0x80) == 0) return v;
         shift += 7;
      }
   }

   /**
    * Bytes: a mask of which extras differ (bit per EXTRAS entry, then one bit for the theme name and one for the
    * settings window style), then those values (zigzag varints), the theme name (length + UTF-8) and the settings
    * window code's bytes (length + bytes). Base64url; "" when everything is default.
    */
   private static String exportExtras() {
      java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
      long mask = 0;
      for (int i = 0; i < EXTRAS.length; i++) {
         int v = EXTRAS[i].get().getAsInt();
         if (v == EXTRAS[i].def()) continue;
         mask |= 1L << i;
         varint(body, v << 1 ^ v >> 31);
      }
      String theme = VoidCyanClient.colorTheme == null ? "" : VoidCyanClient.colorTheme;
      if (!theme.equals("Cyan")) {
         mask |= 1L << EXTRAS.length;
         byte[] t = theme.getBytes(java.nio.charset.StandardCharsets.UTF_8);
         varint(body, t.length);
         body.writeBytes(t);
      }
      String ss = SettingsStyle.exportCode();
      if (ss.startsWith("VCS-")) {
         byte[] s = java.util.Base64.getUrlDecoder().decode(ss.substring(4));
         mask |= 1L << EXTRAS.length + 1;
         varint(body, s.length);
         body.writeBytes(s);
      }
      if (mask == 0) return "";
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      varint(out, (int)mask);
      out.writeBytes(body.toByteArray());
      return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
   }

   private static void importExtras(String s) {
      try {
         byte[] b = java.util.Base64.getUrlDecoder().decode(s);
         int[] pos = {0};
         int mask = readVarint(b, pos);
         // Missing extras go back to their defaults, so the result looks exactly like the shared GUI
         for (int i = 0; i < EXTRAS.length; i++) {
            if ((mask & 1 << i) != 0) {
               int z = readVarint(b, pos);
               EXTRAS[i].set().accept(z >>> 1 ^ -(z & 1));
            } else {
               EXTRAS[i].set().accept(EXTRAS[i].def());
            }
         }
         if ((mask & 1 << EXTRAS.length) != 0) {
            int n = readVarint(b, pos);
            VoidCyanClient.colorTheme = new String(b, pos[0], n, java.nio.charset.StandardCharsets.UTF_8);
            pos[0] += n;
         } else {
            VoidCyanClient.colorTheme = "Cyan";
         }
         if ((mask & 1 << EXTRAS.length + 1) != 0) {
            int n = readVarint(b, pos);
            byte[] ss = java.util.Arrays.copyOfRange(b, pos[0], pos[0] + n);
            SettingsStyle.importCode("VCS-" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ss));
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] GUI code extras unreadable: " + e);
      }
   }

   /** Every option's declared value; defaults() restores from it, so new options never get missed. */
   private static final Properties DEFAULTS = new Properties();

   static {
      save(DEFAULTS);
   }
}
