package com.voidcyan.client.util;

import java.util.Properties;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Client font: swaps Minecraft's default font for a display one (bundled TTF, SIL Open Font License / Apache)
 * everywhere: VoidCyan's menus, chat, the HUD and every Minecraft screen. Text that asks for the default font is redirected in TextRenderer, so widths and
 * drawing both use the new font and every layout still lines up.
 */
public final class ClientFonts {
   /** Shown in this order, grouped by style: tech, pixel and retro, display, hand drawn and graffiti, horror, gothic. */
   public static final String[] NAMES = {"Minecraft",
      "Orbitron", "Audiowide", "Michroma", "Unbounded", "Russo One", "Chakra Petch", "Oxanium", "Zen Dots", "Turret Road", "Wallpoet", "Black Ops One",
      "VT323", "Press Start 2P", "Silkscreen", "Pixelify Sans", "Jacquard 24", "Doto", "Share Tech Mono", "Major Mono", "Special Elite",
      "Bebas Neue", "Teko", "Bungee", "Bungee Shade", "Rampart One", "Monoton", "Faster One", "Righteous", "Fascinate", "Graduate", "Comfortaa", "Luckiest Guy", "Frijole", "Bangers",
      "Permanent Marker", "Rock Salt", "Sedgwick Ave", "Lacquer", "Caveat", "Pacifico", "Lobster", "Shojumaru",
      "Creepster", "Nosifer", "Butcherman",
      "Unifraktur", "Pirata One", "New Rocker", "Metal Mania", "Cinzel", "Rye"};
   private static final String[] IDS = {null,
      "orbitron", "audiowide", "michroma", "unbounded", "russo_one", "chakra_petch", "oxanium", "zen_dots", "turret_road", "wallpoet", "black_ops",
      "vt323", "press_start", "silkscreen", "pixelify", "jacquard", "doto", "share_tech_mono", "major_mono", "special_elite",
      "bebas_neue", "teko", "bungee", "bungee_shade", "rampart", "monoton", "faster_one", "righteous", "fascinate", "graduate", "comfortaa", "luckiest_guy", "frijole", "bangers",
      "permanent_marker", "rock_salt", "sedgwick", "lacquer", "caveat", "pacifico", "lobster", "shojumaru",
      "creepster", "nosifer", "butcherman",
      "unifraktur", "pirata", "new_rocker", "metal_mania", "cinzel", "rye"};
   /**
    * The number each font is saved as. It never changes, so configs, share codes and part settings keep their font when the list is
    * reordered. Removed fonts' numbers are never reused (they load as Minecraft's font).
    */
   private static final int[] CODES = {0,
      18, 27, 40, 39, 37, 21, 22, 49, 50, 51, 52,
      24, 25, 26, 53, 54, 55, 42, 56, 57,
      35, 36, 38, 58, 59, 60, 61, 28, 62, 63, 16, 64, 65, 46,
      66, 67, 68, 69, 44, 43, 45, 70,
      71, 72, 73,
      74, 75, 76, 77, 48, 78};
   /** First index of each style group, and its name (for pickers that label the groups). */
   public static final int[] GROUP_START = {0, 1, 12, 21, 35, 43, 46};
   public static final String[] GROUP_NAMES = {"Default", "Tech", "Pixel & Retro", "Display", "Hand Drawn", "Horror", "Gothic"};
   private static final StyleSpriteSource.Font[] SOURCES = new StyleSpriteSource.Font[NAMES.length];
   /** Same glyphs as the default font under another name, so it is never swapped (previews of Minecraft's font). */
   private static final StyleSpriteSource.Font VANILLA = new StyleSpriteSource.Font(Identifier.of("voidcyan", "minecraft"));

   public static int font = 0;
   /** Off: the font only shows in VoidCyan's own menus; chat, the HUD, the world and Minecraft's screens keep Minecraft's font. */
   public static boolean everywhere = true;
   /** Above 0 while the HUD or the world is drawn (reset every frame), where a menus-only font doesn't apply. */
   public static int outside;
   private static Object lastScreen;
   private static boolean lastOurs;

   static {
      for (int i = 1; i < NAMES.length; i++) SOURCES[i] = new StyleSpriteSource.Font(Identifier.of("voidcyan", IDS[i]));
   }

   private ClientFonts() {
   }

   /** The saved number of font index `i` (-1, "no font", stays -1). */
   public static int code(int i) {
      return i >= 0 && i < CODES.length ? CODES[i] : -1;
   }

   /** The font index saved as `code`; `missing` for -1 and for fonts that were removed. */
   public static int fromCode(int code, int missing) {
      if (code < 0) return missing;
      for (int i = 0; i < CODES.length; i++) if (CODES[i] == code) return i;
      return missing;
   }

   public static int fromCode(int code) {
      return fromCode(code, 0);
   }

   /** Index of the font called `name`, or 0. */
   public static int indexOf(String name) {
      for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equalsIgnoreCase(name)) return i;
      return 0;
   }

   /** Name of the style group font `i` belongs to. */
   public static String group(int i) {
      for (int g = GROUP_START.length - 1; g >= 0; g--) if (i >= GROUP_START[g]) return GROUP_NAMES[g];
      return GROUP_NAMES[0];
   }

   public static void step(int dir) {
      font = (font + dir + NAMES.length) % NAMES.length;
   }

   /** The font to use instead of the default one, or null to keep Minecraft's (no font, or menus only and not in a VoidCyan menu). */
   public static StyleSpriteSource replacement() {
      if (font <= 0) return null;
      if (everywhere) return SOURCES[font];
      return outside == 0 && inOurMenu() ? SOURCES[font] : null;
   }

   /** A VoidCyan screen is open (its own text, tooltips and clicks; the HUD and world behind it are counted as outside). */
   private static boolean inOurMenu() {
      Object s = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
      if (s != lastScreen) {
         lastScreen = s;
         lastOurs = s != null && s.getClass().getName().startsWith("com.voidcyan.");
      }
      return lastOurs;
   }

   /** `s` drawn in font `i` (for previews; Minecraft's font is the default, which follows the setting). */
   public static Text sample(int i, String s) {
      if (i <= 0 || i >= NAMES.length) return Text.literal(s).styled(st -> st.withFont(VANILLA));
      return Text.literal(s).styled(st -> st.withFont(SOURCES[i]));
   }

   /** sample() cut with ".." so it fits maxW, measured in that font. */
   public static Text sampleFit(net.minecraft.client.font.TextRenderer tr, int i, String s, int maxW) {
      Text t = sample(i, s);
      if (tr.getWidth(t) <= maxW) return t;
      String cut = s;
      while (cut.length() > 1 && tr.getWidth(sample(i, cut.stripTrailing() + "..")) > maxW) cut = cut.substring(0, cut.length() - 1);
      return sample(i, cut.stripTrailing() + "..");
   }

   public static void load(Properties p) {
      try {
         font = fromCode(Integer.parseInt(p.getProperty("clientFont", "0").trim()));
         everywhere = !"false".equals(p.getProperty("clientFontEverywhere", "true").trim());
      } catch (Exception ignored) {
      }
   }

   public static void save(Properties p) {
      p.setProperty("clientFont", String.valueOf(code(font)));
      p.setProperty("clientFontEverywhere", String.valueOf(everywhere));
   }
}
