package com.voidcyan.client.screen;

import java.util.Properties;

/**
 * Everything you can change about the Standard Client GUI. Every public static int / boolean / String here is saved
 * (prefix "stdLook.") and belongs to this GUI alone. A color of -1 means "automatic": it follows the main colors.
 * New options: add the field, add it to the end of CODE_ORDER, list it in StandardGuiScreen.
 */
public final class StandardLook {
   private StandardLook() {}

   // ---- main colors ----
   /** 0 = follow the client theme color, 1 = use {@link #accent}. */
   public static int accentMode = 0;
   public static int accent = 0x3B82F6;
   public static int background = 0x000000;
   /** Bottom color of the backdrop (-1 = one flat color). */
   public static int background2 = -1;
   public static int backgroundOpacity = 55;
   public static int window = 0x111113;
   public static int windowOpacity = 98;
   public static int tile = 0x1A1A1D;
   public static int tileOpacity = 100;
   public static int text = 0xEDEDEF;

   // ---- window colors (-1 = automatic) ----
   public static int borderColor = -1;
   public static int shadowColor = 0x000000;
   public static int headerColor = -1;
   public static int statusColor = -1;
   public static int chipColor = -1;
   public static int chipTextColor = -1;
   public static int searchColor = -1;
   public static int scrollbarColor = -1;

   // ---- tab colors (-1 = automatic) ----
   public static int tabColor = -1;
   public static int tabActiveColor = -1;
   public static int tabTextColor = -1;
   public static int tabActiveTextColor = -1;
   public static int sidebarColor = -1;

   // ---- tile colors (-1 = automatic) ----
   public static int tileOnColor = -1;
   public static int tileHoverColor = -1;
   public static int tileBorderColor = -1;
   public static int tileOnBorderColor = -1;
   public static int nameColor = -1;
   public static int nameOnColor = -1;
   public static int descColor = -1;
   public static int iconBoxColor = -1;
   public static int iconBoxOnColor = -1;
   public static int iconColor = -1;
   public static int iconOnColor = -1;
   public static int toggleOnColor = -1;
   public static int toggleOffColor = -1;
   public static int knobColor = -1;
   public static int gearColor = -1;

   // ---- window ----
   /** Percent of the screen. */
   public static int windowWidth = 82;
   public static int windowHeight = 84;
   /** Where the window sits: -100 = left / top edge, 0 = centered, 100 = right / bottom edge. */
   public static int offsetX = 0;
   public static int offsetY = 0;
   public static int radius = 10;
   public static int padding = 12;
   public static boolean border = true;
   public static boolean shadow = true;
   public static int shadowSize = 16;
   public static int shadowStrength = 40;
   public static int headerHeight = 18;
   public static boolean headerDivider = true;
   public static boolean showBrand = true;
   public static String brandText = "VoidCyan";
   public static boolean showSearch = true;
   public static int searchWidth = 180;
   public static boolean buttonLabels = true;
   public static int chipRadius = 7;
   /** The "3 of 12 on" line. */
   public static boolean showStatus = true;

   // ---- categories ----
   /** 0 = tabs on top, 1 = sidebar. */
   public static int tabsPosition = 1;
   public static boolean tabCounts = true;
   /** 0 pills, 1 underline, 2 boxed, 3 text only. */
   public static int tabStyle = 0;
   public static int tabHeight = 18;
   public static int tabGap = 5;
   public static int tabRadius = 6;
   public static boolean tabIcons = true;
   /** 0 left, 1 center, 2 fill the width. */
   public static int tabAlign = 0;
   public static int sidebarWidth = 112;
   public static int sidebarRow = 22;
   /** 0 left, 1 right. */
   public static int sidebarSide = 0;

   // ---- tiles ----
   /** 0 = as many as fit. */
   public static int columns = 0;
   /** With automatic columns: how wide a tile wants to be. */
   public static int minTileWidth = 172;
   public static int tileHeight = 46;
   public static int tileGap = 6;
   public static int tileRadius = 6;
   public static int tilePadding = 8;
   public static boolean showDescription = true;
   public static int descLines = 1;
   public static int nameScale = 100;
   public static int descScale = 100;
   public static boolean showIcons = true;
   public static int iconBox = 22;
   public static int iconBoxRadius = 5;
   public static int iconSize = 12;
   public static boolean showGear = true;
   /** 0 switch, 1 filled tile, 2 checkbox, 3 ON / OFF button, 4 radio, 5 square switch, 6 hidden. */
   public static int toggleStyle = 0;
   public static int toggleScale = 100;
   /** 0 right, 1 left. */
   public static int togglePosition = 0;
   /** How an enabled tile stands out: 0 outline, 1 bar on the side, 2 glow, 3 underline, 4 tint, 5 nothing. */
   public static int enabledStyle = 5;
   public static int hoverLift = 0;
   public static int hoverBrighten = 4;
   /** Enabled modules are listed before the others. */
   public static boolean enabledFirst = false;
   public static boolean alphabetical = false;
   public static int scrollbarWidth = 3;

   /** 0 rise, 1 fade, 2 zoom, 3 slide down. */
   public static int openAnimation = 0;
   public static int uiScale = 100;
   /** Saved looks older than this are replaced by the new defaults once. */
   public static int lookVersion = 3;
   public static int animationSpeed = 100;

   // ---- Background effects (drawn behind the GUI) ----
   /** GuiParticles.KINDS: 0 off, 1 petals, 2 snow, 3 stars, 4 embers, 5 bubbles, 6 fireflies. */
   public static int particles = 0;
   public static int particleCount = 40;
   public static int particleSpeed = 100;
   public static int particleSize = 100;
   /** -1 = follows the particle kind and the accent. */
   public static int particleColor = -1;
   public static int particleOpacity = 70;
   public static int particleWind = 0;
   /** Darker screen edges, 0..100. */
   public static int vignette = 0;
   /** Soft accent light in the middle, 0..60. */
   public static int backGlow = 0;

   public static final String[] PRESETS = {"Default", "Graphite", "Light", "Dense", "Sidebar", "Glass", "Terminal"};

   /** Order of the options inside a share code. Never reorder or remove: new options go at the end. */
   private static final String[] CODE_ORDER = {
      "accentMode", "accent", "background", "backgroundOpacity", "window", "windowOpacity", "tile", "text", "windowWidth", "windowHeight",
      "radius", "border", "shadow", "tabsPosition", "tabCounts", "columns", "tileHeight", "tileGap", "tileRadius", "showDescription",
      "showIcons", "toggleStyle", "enabledFirst", "uiScale", "animationSpeed",
      "background2", "tileOpacity", "borderColor", "shadowColor", "headerColor", "statusColor", "chipColor", "chipTextColor", "searchColor",
      "scrollbarColor", "tabColor", "tabActiveColor", "tabTextColor", "tabActiveTextColor", "sidebarColor", "tileOnColor", "tileHoverColor",
      "tileBorderColor", "tileOnBorderColor", "nameColor", "nameOnColor", "descColor", "iconBoxColor", "iconBoxOnColor", "iconColor",
      "iconOnColor", "toggleOnColor", "toggleOffColor", "knobColor", "gearColor", "offsetX", "offsetY", "padding", "shadowSize",
      "shadowStrength", "headerHeight", "headerDivider", "showBrand", "brandText", "showSearch", "searchWidth", "buttonLabels", "chipRadius",
      "showStatus", "tabStyle", "tabHeight", "tabGap", "tabRadius", "tabIcons", "tabAlign", "sidebarWidth", "sidebarRow", "sidebarSide",
      "minTileWidth", "tilePadding", "descLines", "nameScale", "descScale", "iconBox", "iconBoxRadius", "iconSize", "showGear",
      "toggleScale", "togglePosition", "enabledStyle", "hoverLift", "hoverBrighten", "alphabetical", "scrollbarWidth", "openAnimation", "particles", "particleCount", "particleSpeed", "particleSize", "particleColor", "particleOpacity", "particleWind", "vignette", "backGlow"
   };

   /** The values above, as they are before anything is loaded. */
   private static final Properties DEFAULTS = new Properties();

   static {
      StyleFields.save(StandardLook.class, "", DEFAULTS);
   }

   /** What the defaults were before look version 3 (option, old value). */
   private static final Object[] V2 = {"window", 0x14161B, "windowOpacity", 97, "tile", 0x1E2128, "text", 0xF2F4F8, "shadowStrength", 45,
      "chipRadius", 13, "tabRadius", 9, "tileRadius", 7, "iconBoxRadius", 6, "enabledStyle", 1, "hoverBrighten", 7, "descScale", 75, "descLines", 2};

   public static void reset() {
      StyleFields.load(StandardLook.class, "", DEFAULTS);
   }

   /** A built-in look. Your UI scale stays. */
   public static void applyPreset(int i) {
      int scale = uiScale;
      reset();
      uiScale = scale;
      switch (i) {
         case 1 -> {
            window = 0x1B1B1D;
            tile = 0x262628;
            text = 0xE8E8EA;
            radius = 4;
            tileRadius = 3;
            iconBoxRadius = 2;
            chipRadius = 3;
            tabRadius = 3;
            toggleStyle = 1;
            shadow = false;
         }
         case 2 -> {
            accentMode = 1;
            accent = 0x2563EB;
            background = 0x1A1D22;
            backgroundOpacity = 45;
            window = 0xF4F5F7;
            windowOpacity = 100;
            tile = 0xFFFFFF;
            text = 0x15171C;
            shadowStrength = 30;
         }
         case 3 -> {
            tileHeight = 28;
            tileGap = 3;
            tileRadius = 5;
            tilePadding = 6;
            iconBox = 18;
            iconBoxRadius = 4;
            iconSize = 10;
            showDescription = false;
            minTileWidth = 130;
            windowWidth = 86;
            windowHeight = 86;
            toggleStyle = 2;
            enabledStyle = 1;
         }
         case 4 -> {
            tabsPosition = 1;
            windowWidth = 80;
         }
         case 5 -> {
            accentMode = 1;
            accent = 0x7DD3FC;
            background = 0x0A1220;
            background2 = 0x1B1036;
            backgroundOpacity = 60;
            window = 0x1A2233;
            windowOpacity = 72;
            tile = 0x2A3550;
            tileOpacity = 70;
            radius = 16;
            tileRadius = 12;
            iconBoxRadius = 12;
            tabStyle = 1;
            tabAlign = 1;
            enabledStyle = 2;
            headerDivider = true;
            openAnimation = 2;
         }
         case 6 -> {
            accentMode = 1;
            accent = 0x33FF66;
            background = 0x000000;
            backgroundOpacity = 80;
            window = 0x050805;
            windowOpacity = 100;
            tile = 0x0B120B;
            text = 0xB6FFC8;
            radius = 0;
            tileRadius = 0;
            iconBoxRadius = 0;
            chipRadius = 0;
            tabRadius = 0;
            tabStyle = 2;
            shadow = false;
            showIcons = false;
            toggleStyle = 5;
            enabledStyle = 3;
            tileHeight = 36;
            tileGap = 4;
            descLines = 1;
            brandText = "> voidcyan";
            openAnimation = 1;
         }
         default -> {}
      }
   }

   /** Short share code: the closest built-in look plus what differs. */
   public static String exportCode() {
      return StyleFields.shortCode(StandardLook.class, "VCS-", CODE_ORDER, PRESETS.length, StandardLook::applyPreset);
   }

   /** Applies a code from exportCode(); false when the text is not one. */
   public static boolean importCode(String code) {
      return StyleFields.applyShortCode(StandardLook.class, "VCS-", CODE_ORDER, PRESETS.length, StandardLook::applyPreset, code) != -2;
   }

   public static void save(Properties props) {
      StyleFields.save(StandardLook.class, "stdLook.", props);
   }

   /** Loads the saved look. Ranges are put right by the screen (AltGuiScreen.sanitize) from its option list. */
   public static void load(Properties props) {
      lookVersion = 0;
      StyleFields.load(StandardLook.class, "stdLook.", props);
      if (lookVersion < 2) {
         // The old default look: start over from the new one, keeping only the UI scale
         int scale = uiScale;
         reset();
         uiScale = scale;
      } else if (lookVersion == 2) {
         // Version 2 looks: what was left at a default takes the new one, what you changed stays
         StyleFields.upgrade(StandardLook.class, DEFAULTS, V2);
      }
      lookVersion = 3;
      uiScale = Math.max(60, Math.min(160, uiScale));
      animationSpeed = Math.max(25, Math.min(300, animationSpeed));
      if (brandText == null) brandText = "";
   }
}
