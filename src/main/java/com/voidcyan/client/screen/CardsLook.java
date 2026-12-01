package com.voidcyan.client.screen;

import java.util.Properties;

/**
 * Everything you can change about the Cards GUI. Every public static int / boolean / String here is saved
 * (prefix "cardsLook.") and belongs to the Cards GUI alone. A color of -1 means "automatic": it follows the
 * main colors. New options: add the field, add it to the end of CODE_ORDER, list it in CardsGuiScreen.
 */
public final class CardsLook {
   private CardsLook() {}

   // ---- main colors ----
   /** 0 = follow the client theme color, 1 = use {@link #accent}. */
   public static int accentMode = 0;
   public static int accent = 0x4FD1C5;
   public static int background = 0x06080A;
   /** Bottom color of the backdrop (-1 = one flat color). */
   public static int background2 = -1;
   public static int backgroundOpacity = 86;
   public static int surface = 0x0F1215;
   public static int surfaceOpacity = 100;
   public static int text = 0xEDEDEF;

   // ---- card colors (-1 = automatic) ----
   public static int cardOnColor = -1;
   public static int borderColor = -1;
   public static int borderOnColor = -1;
   public static int titleColor = -1;
   public static int descColor = -1;
   public static int categoryColor = -1;
   public static int statusOnColor = -1;
   public static int iconBoxColor = -1;
   public static int iconBoxOnColor = -1;
   public static int iconColor = -1;
   public static int iconOnColor = -1;
   public static int toggleOnColor = -1;
   public static int toggleOffColor = -1;
   public static int knobColor = -1;
   public static int buttonColor = -1;
   public static int buttonTextColor = -1;
   public static int shadowColor = 0x000000;
   public static int glowColor = -1;

   // ---- colors around the cards (-1 = automatic) ----
   public static int dockColor = -1;
   public static int dockActiveColor = -1;
   public static int dockTextColor = -1;
   public static int dockOpacity = 100;
   public static int headingColor = -1;
   public static int subColor = -1;
   public static int chipColor = -1;
   public static int chipTextColor = -1;
   public static int searchColor = -1;

   // ---- card ----
   public static int cardWidth = 170;
   public static int cardHeight = 216;
   public static int radius = 10;
   public static int padding = 12;
   public static boolean border = true;
   public static boolean shadow = true;
   public static int shadowSize = 10;
   public static int shadowStrength = 30;
   public static boolean glow = false;
   public static int glowSize = 12;
   public static int glowStrength = 40;
   /** How an enabled card stands out: 0 outline, 1 bar on top, 2 filled with the accent, 3 nothing. */
   public static int enabledStyle = 3;
   public static int hoverLift = 0;

   // ---- card content ----
   public static boolean showIcons = true;
   public static int iconBox = 24;
   public static int iconBoxRadius = 7;
   public static int iconSize = 12;
   public static boolean showCategory = false;
   public static boolean showStatus = false;
   public static int titleScale = 100;
   public static boolean showDescription = true;
   /** 0 = as many lines as fit. */
   public static int descLines = 0;
   public static int descScale = 100;
   /** 0 = left, 1 = centered. */
   public static int textAlign = 0;
   /** 0 switch, 1 ON / OFF button, 2 checkbox, 3 radio, 4 square switch. */
   public static int toggleStyle = 0;
   public static int toggleScale = 100;
   /** 0 bottom left, 1 bottom right, 2 top right. */
   public static int togglePosition = 0;
   /** Clicking the card itself toggles the module (otherwise only the switch does). */
   public static boolean clickToggles = true;
   /** Settings button: 0 text, 1 gear, 2 wide, 3 hidden (right click still opens the settings). */
   public static int buttonStyle = 0;
   public static int buttonRadius = 6;

   // ---- carousel ----
   /** Distance between cards in percent of the card width. */
   public static int spread = 96;
   public static int sideScale = 84;
   public static int sideFade = 55;
   public static int tilt = 0;
   public static int sideCards = 3;
   public static int focusScale = 100;
   /** Side cards drop (or rise) along a curve. */
   public static int arc = 0;
   public static int carouselOffset = 0;
   /** Going past the last card comes back to the first. */
   public static boolean loop = false;

   // ---- category dock ----
   /** 0 = bottom, 1 = top. */
   public static int dockPosition = 0;
   /** 0 one pill, 1 separate buttons, 2 underlined text. */
   public static int dockStyle = 0;
   public static int dockHeight = 24;
   public static int dockRadius = 8;
   public static int dockOffset = 10;
   public static boolean dockLabels = true;
   public static boolean dockIcons = true;
   public static boolean dockCounts = true;

   // ---- top bar and labels ----
   public static boolean showTitle = true;
   public static int titleSize = 150;
   public static boolean showSubtitle = true;
   public static boolean showBrand = true;
   public static String brandText = "VoidCyan";
   public static boolean showSearch = true;
   public static int searchWidth = 200;
   public static int barHeight = 18;
   public static int chipRadius = 7;
   public static boolean buttonLabels = true;
   public static boolean arrows = true;
   /** 0 round, 1 square, 2 plain. */
   public static int arrowStyle = 0;
   public static int arrowSize = 16;
   /** 0 = next to the counter, 1 = beside the middle card. */
   public static int arrowPosition = 0;
   public static boolean counter = true;
   /** 0 number, 1 dots, 2 bar. */
   public static int counterStyle = 0;
   /** 0 rise, 1 fade, 2 zoom, 3 deal. */
   public static int openAnimation = 0;
   /** 0 grid of small cards, 1 carousel of big cards, 2 deck (fanned cards with a category dock). */
   public static int layout = 2;
   public static int gridMinWidth = 176;
   public static int gridCardHeight = 68;
   public static int gridGap = 10;
   /** Saved looks older than this are replaced by the new defaults once. */
   public static int lookVersion = 4;

   public static int uiScale = 100;
   public static int animationSpeed = 100;

   // ---- Background effects (drawn behind the GUI) ----
   /** GuiParticles.KINDS: 0 off, 1 petals, 2 snow, 3 stars, 4 embers, 5 bubbles, 6 fireflies. */
   public static int particles = 6;
   public static int particleCount = 18;
   public static int particleSpeed = 100;
   public static int particleSize = 60;
   /** -1 = follows the particle kind and the accent. */
   public static int particleColor = -1;
   public static int particleOpacity = 70;
   public static int particleWind = 0;
   /** Darker screen edges, 0..100. */
   public static int vignette = 55;
   /** Soft accent light in the middle, 0..60. */
   public static int backGlow = 10;

   public static final String[] PRESETS = {"Default", "Slate", "Paper", "Midnight", "Compact", "Neon", "Minimal"};

   /** Order of the options inside a share code. Never reorder or remove: new options go at the end. */
   private static final String[] CODE_ORDER = {
      "accentMode", "accent", "background", "backgroundOpacity", "surface", "surfaceOpacity", "text", "cardWidth", "cardHeight", "radius",
      "spread", "sideScale", "sideFade", "tilt", "sideCards", "border", "shadow", "glow", "showDescription", "showIcons",
      "toggleStyle", "clickToggles", "dockPosition", "dockLabels", "arrows", "counter", "uiScale", "animationSpeed",
      "background2", "cardOnColor", "borderColor", "borderOnColor", "titleColor", "descColor", "categoryColor", "statusOnColor",
      "iconBoxColor", "iconBoxOnColor", "iconColor", "iconOnColor", "toggleOnColor", "toggleOffColor", "knobColor", "buttonColor",
      "buttonTextColor", "shadowColor", "glowColor", "dockColor", "dockActiveColor", "dockTextColor", "dockOpacity", "headingColor",
      "subColor", "chipColor", "chipTextColor", "searchColor", "padding", "shadowSize", "shadowStrength", "glowSize", "glowStrength",
      "enabledStyle", "hoverLift", "iconBox", "iconBoxRadius", "iconSize", "showCategory", "showStatus", "titleScale", "descLines",
      "descScale", "textAlign", "toggleScale", "togglePosition", "buttonStyle", "buttonRadius", "focusScale", "arc", "carouselOffset",
      "loop", "dockStyle", "dockHeight", "dockRadius", "dockOffset", "dockIcons", "dockCounts", "showTitle", "titleSize", "showSubtitle",
      "showBrand", "brandText", "showSearch", "searchWidth", "barHeight", "chipRadius", "buttonLabels", "arrowStyle", "arrowSize",
      "arrowPosition", "counterStyle", "openAnimation", "layout", "gridMinWidth", "gridCardHeight", "gridGap", "particles", "particleCount", "particleSpeed", "particleSize", "particleColor", "particleOpacity", "particleWind", "vignette", "backGlow"
   };

   /** The values above, as they are before anything is loaded. */
   private static final Properties DEFAULTS = new Properties();

   static {
      StyleFields.save(CardsLook.class, "", DEFAULTS);
   }

   /** What the defaults were before look version 3 (option, old value). */
   private static final Object[] V2 = {"background", 0x0B0D12, "backgroundOpacity", 78, "surface", 0x171A21, "surfaceOpacity", 96,
      "text", 0xF2F4F8, "dockOpacity", 96, "radius", 12, "shadowStrength", 38, "glow", true, "enabledStyle", 0, "iconBox", 28,
      "iconBoxRadius", 8, "showCategory", true, "showStatus", true, "titleScale", 125, "dockHeight", 26, "dockRadius", 13,
      "chipRadius", 13, "gridCardHeight", 66, "gridGap", 8};

   /** What the defaults were before look version 4, when the Deck became the default layout. */
   private static final Object[] V3 = {"layout", 0, "background", 0x09090B, "backgroundOpacity", 82, "surface", 0x161618, "dockCounts", false,
      "particles", 0, "particleCount", 40, "particleSize", 100, "vignette", 0, "backGlow", 0};

   public static void reset() {
      StyleFields.load(CardsLook.class, "", DEFAULTS);
   }

   /** A built-in look. Your UI scale stays. */
   public static void applyPreset(int i) {
      int scale = uiScale;
      reset();
      uiScale = scale;
      switch (i) {
         case 1 -> {
            background = 0x10141A;
            surface = 0x222A35;
            text = 0xE6EBF2;
            radius = 6;
            iconBoxRadius = 4;
            buttonRadius = 3;
            chipRadius = 4;
            dockRadius = 5;
            glow = false;
            toggleStyle = 1;
         }
         case 2 -> {
            accentMode = 1;
            accent = 0x2F6FED;
            background = 0xD9DDE3;
            backgroundOpacity = 70;
            surface = 0xFAFAFB;
            surfaceOpacity = 100;
            text = 0x16181D;
            glow = false;
            sideFade = 40;
            shadowStrength = 22;
         }
         case 3 -> {
            accentMode = 1;
            accent = 0x8B7CF6;
            background = 0x050508;
            background2 = 0x14102A;
            backgroundOpacity = 90;
            surface = 0x0E0E14;
            surfaceOpacity = 100;
            radius = 16;
            tilt = 5;
            arc = 10;
            spread = 100;
            enabledStyle = 0;
            glow = true;
            showCategory = true;
            showStatus = true;
         }
         case 4 -> {
            cardWidth = 136;
            cardHeight = 112;
            radius = 8;
            padding = 10;
            showDescription = false;
            sideCards = 4;
            spread = 104;
            sideScale = 90;
            dockLabels = false;
            dockHeight = 22;
            toggleStyle = 2;
            buttonStyle = 1;
            showSubtitle = false;
         }
         case 5 -> {
            accentMode = 1;
            accent = 0x39FF9E;
            background = 0x04060A;
            background2 = 0x061A14;
            backgroundOpacity = 88;
            surface = 0x0A1210;
            surfaceOpacity = 100;
            text = 0xE8FFF4;
            enabledStyle = 1;
            glowSize = 20;
            glowStrength = 70;
            glow = true;
            showCategory = true;
            showStatus = true;
            radius = 4;
            iconBoxRadius = 2;
            buttonRadius = 2;
            chipRadius = 3;
            dockStyle = 2;
            toggleStyle = 4;
            counterStyle = 2;
            arrowStyle = 1;
            openAnimation = 3;
         }
         case 6 -> {
            background = 0x0D0E10;
            backgroundOpacity = 84;
            surface = 0x17181B;
            surfaceOpacity = 100;
            cardWidth = 150;
            cardHeight = 176;
            textAlign = 1;
            showCategory = false;
            showStatus = false;
            border = false;
            glow = false;
            enabledStyle = 3;
            togglePosition = 2;
            toggleStyle = 3;
            buttonStyle = 2;
            dockStyle = 1;
            dockLabels = true;
            dockIcons = false;
            showBrand = false;
            buttonLabels = false;
            counterStyle = 1;
            arrowStyle = 2;
            arrowPosition = 1;
            openAnimation = 1;
         }
         default -> {}
      }
   }

   /** Short share code: the closest built-in look plus what differs. */
   public static String exportCode() {
      return StyleFields.shortCode(CardsLook.class, "VCC-", CODE_ORDER, PRESETS.length, CardsLook::applyPreset);
   }

   /** Applies a code from exportCode(); false when the text is not one. */
   public static boolean importCode(String code) {
      return StyleFields.applyShortCode(CardsLook.class, "VCC-", CODE_ORDER, PRESETS.length, CardsLook::applyPreset, code) != -2;
   }

   public static void save(Properties props) {
      StyleFields.save(CardsLook.class, "cardsLook.", props);
   }

   /** Loads the saved look. Ranges are put right by the screen (AltGuiScreen.sanitize) from its option list. */
   public static void load(Properties props) {
      lookVersion = 0;
      StyleFields.load(CardsLook.class, "cardsLook.", props);
      if (lookVersion < 2) {
         // The old default look: start over from the new one, keeping only the UI scale
         int scale = uiScale;
         reset();
         uiScale = scale;
      } else {
         // Older looks: what was left at a default takes the new one, what you changed stays
         if (lookVersion == 2) StyleFields.upgrade(CardsLook.class, DEFAULTS, V2);
         if (lookVersion <= 3) StyleFields.upgrade(CardsLook.class, DEFAULTS, V3);
      }
      lookVersion = 4;
      uiScale = Math.max(60, Math.min(160, uiScale));
      animationSpeed = Math.max(25, Math.min(300, animationSpeed));
      if (brandText == null) brandText = "";
   }
}
