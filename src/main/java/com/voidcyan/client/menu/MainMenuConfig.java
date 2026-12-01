package com.voidcyan.client.menu;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Every option of the custom main menu. Each public static int, boolean or String field below is saved to
 * config/voidcyan-mainmenu.properties under its own name, and its starting value is the default Reset goes back to.
 */
public final class MainMenuConfig {
   public static final String[] LAYOUTS = {"Dock", "Center Card", "Spotlight", "Tile Grid", "Taskbar", "Big Play", "Icon Dock", "Sidebar"};
   public static final String[] LAYOUT_DESCS = {
      "Title top left, news card on the right, a dock of big buttons at the bottom",
      "Title in the middle, a glass card with three big tiles and a row under them",
      "Centered title and a news strip, the dock at the bottom",
      "Centered title over a grid of equal tiles",
      "Title top left, news on the right, a full-width bar at the bottom",
      "One big Singleplayer tile with the rest around it",
      "A huge glowing title and an icon-only dock with labels on hover",
      "A glass sidebar on the left with every button stacked"
   };
   public static final String[] MOTIONS = {"Off", "Drift", "Zoom Pulse", "Pan", "Sway"};
   public static final String[] PARTICLES = {"Auto", "None", "Twinkling Stars", "Shooting Stars", "Fireflies", "Snow", "Rain", "Bubbles", "Embers", "Sparkles"};
   public static final String[] COLOR_MODES = {"Scene", "Client Theme", "Custom"};
   public static final String[] ACCENT_MODES = {"Client Theme", "Custom", "Rainbow"};
   public static final String[] HOVERS = {"Lift", "Glow", "Grow", "Slide", "Fill", "Underline"};
   public static final String[] INTROS = {"None", "Fade", "Rise", "Zoom", "Cascade"};
   public static final String[] LABELS = {"Icons + Labels", "Icons Only", "Labels Only"};
   public static final String[] TITLE_STYLES = {"Gradient", "Solid", "Rainbow", "Wave", "Pulse"};
   public static final String[] SPLASH_MODES = {"VoidCyan", "Custom", "Off", "Minecraft's"};
   public static final String[] CLOCKS = {"Off", "24 Hour", "12 Hour"};
   public static final String[] TRANSITIONS = {"Fade", "Slide", "Zoom", "Cut"};

   // ---- Main menu ----
   public static boolean enabled = true;
   public static int layout = 0;
   public static int scale = 100;
   public static boolean bgOnMenus = true;
   public static boolean tutorialSeen = false;

   // ---- Background ----
   public static int background = 1;
   public static int motion = 1;
   public static int motionSpeed = 100;
   public static int parallax = 40;
   public static int brightness = 100;
   public static int tintColor = 0x00E5FF;
   public static int tintStrength = 0;
   public static int vignette = 35;
   public static int blur = 0;
   public static int gradTop = 0x0B0820;
   public static int gradBottom = 0x00303A;
   public static boolean gradAnimate = true;

   // ---- Particles ----
   public static int particles = 0;
   public static int particleAmount = 100;
   public static int particleSpeed = 100;
   public static int particleSize = 100;
   public static int particleColorMode = 0;
   public static int particleColor = 0x9FF6FF;
   public static boolean particleMouse = true;

   // ---- Your images ----
   public static String imageName = "";
   public static int slideshow = 0;
   public static boolean shuffle = false;
   public static int transition = 0;

   // ---- Look ----
   public static int accentMode = 0;
   public static int accentColor = 0x00E5FF;
   public static int panelOpacity = 58;
   public static boolean glassBlur = true;
   public static int roundness = 100;
   public static int glow = 60;
   public static int border = 55;
   public static int hoverStyle = 0;
   public static int animSpeed = 100;
   public static int intro = 4;
   public static int labels = 0;
   public static int iconSize = 100;
   public static int textSize = 100;
   /** Use the client font; when off, fontCode picks one (ClientFonts code, 0 = Minecraft). */
   public static boolean fontFollow = true;
   public static int fontCode = 0;
   public static boolean titleShadow = true;
   public static boolean quitRed = true;
   public static boolean sounds = true;

   // ---- Title ----
   public static boolean showTitle = true;
   public static String titleText = "VoidCyan";
   public static int titleSize = 100;
   public static int titleStyle = 0;
   public static int titleColor = 0xFFFFFF;
   public static boolean showLogo = true;
   public static int titleGlow = 50;
   public static int splashMode = 0;
   public static String splashText = "Tuned for the void!";
   public static int splashColor = 0xFFEB5A;
   public static boolean splashBounce = true;
   public static boolean showVersion = true;

   // ---- Panels ----
   public static boolean showNews = true;
   public static String newsTitle = "What's new";
   public static String newsText = "Custom main menu backgrounds|Bigger emote wheel with preview|Attack Aura and Force Aura split|New twerk emote";
   public static boolean showProfile = true;
   public static boolean showCorner = true;
   public static boolean showCopyright = true;
   public static boolean showRealms = true;
   public static boolean showMods = true;
   public static int clock = 0;

   // ---- Layout editor ----
   /** Where each part of each layout was moved and how big it is; MenuEdits reads and writes it. */
   public static String layoutEdits = "";

   private static final Map<String, Object> DEFAULTS = new LinkedHashMap<>();
   private static boolean loaded;

   static {
      for (Field f : fields()) {
         try {
            DEFAULTS.put(f.getName(), f.get(null));
         } catch (IllegalAccessException ignored) {
         }
      }
   }

   private MainMenuConfig() {
   }

   private static Iterable<Field> fields() {
      java.util.List<Field> out = new java.util.ArrayList<>();
      for (Field f : MainMenuConfig.class.getDeclaredFields()) {
         int m = f.getModifiers();
         if (!Modifier.isStatic(m) || Modifier.isFinal(m) || !Modifier.isPublic(m)) continue;
         Class<?> t = f.getType();
         if (t == int.class || t == boolean.class || t == String.class) out.add(f);
      }
      return out;
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan-mainmenu.properties");
   }

   /** Reads the file once; later calls do nothing. */
   public static void ensureLoaded() {
      if (loaded) return;
      loaded = true;
      Path p = file();
      if (!Files.exists(p)) return;
      Properties props = new Properties();
      try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
         props.load(r);
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not read the main menu config: " + e);
         return;
      }
      for (Field f : fields()) {
         String v = props.getProperty(f.getName());
         if (v == null) continue;
         try {
            if (f.getType() == int.class) f.setInt(null, Integer.parseInt(v.trim()));
            else if (f.getType() == boolean.class) f.setBoolean(null, Boolean.parseBoolean(v.trim()));
            else f.set(null, v);
         } catch (Exception ignored) {
         }
      }
      // Older configs knew fewer scenes; keep their Your Images / Panorama / Gradient / Random choice pointing at the same thing.
      int knew = MenuBackgrounds.OLD_SCENES;
      try {
         String s = props.getProperty("bgScenes");
         if (s != null) knew = Integer.parseInt(s.trim());
      } catch (Exception ignored) {
      }
      if (knew < MenuBackgrounds.SCENES && background >= knew) background += MenuBackgrounds.SCENES - knew;
      clamp();
   }

   public static void save() {
      clamp();
      Properties props = new Properties();
      for (Field f : fields()) {
         try {
            props.setProperty(f.getName(), String.valueOf(f.get(null)));
         } catch (IllegalAccessException ignored) {
         }
      }
      props.setProperty("bgScenes", String.valueOf(MenuBackgrounds.SCENES));
      try {
         Files.createDirectories(file().getParent());
         try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            props.store(w, "VoidCyan main menu");
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not save the main menu config: " + e);
      }
   }

   /** Every option back to its default, except whether the tutorial was seen. */
   public static void reset() {
      boolean seen = tutorialSeen;
      for (Field f : fields()) {
         try {
            f.set(null, DEFAULTS.get(f.getName()));
         } catch (IllegalAccessException ignored) {
         }
      }
      tutorialSeen = seen;
      save();
   }

   private static void clamp() {
      layout = Math.floorMod(layout, LAYOUTS.length);
      background = Math.max(0, Math.min(MenuBackgrounds.CHOICES - 1, background));
      motion = Math.floorMod(motion, MOTIONS.length);
      particles = Math.floorMod(particles, PARTICLES.length);
      particleColorMode = Math.floorMod(particleColorMode, COLOR_MODES.length);
      transition = Math.floorMod(transition, TRANSITIONS.length);
      accentMode = Math.floorMod(accentMode, ACCENT_MODES.length);
      hoverStyle = Math.floorMod(hoverStyle, HOVERS.length);
      intro = Math.floorMod(intro, INTROS.length);
      labels = Math.floorMod(labels, LABELS.length);
      titleStyle = Math.floorMod(titleStyle, TITLE_STYLES.length);
      splashMode = Math.floorMod(splashMode, SPLASH_MODES.length);
      clock = Math.floorMod(clock, CLOCKS.length);
      scale = Math.max(50, Math.min(150, scale));
      roundness = Math.max(0, Math.min(200, roundness));
      animSpeed = Math.max(0, Math.min(300, animSpeed));
      brightness = Math.max(0, Math.min(150, brightness));
      iconSize = Math.max(50, Math.min(200, iconSize));
      textSize = Math.max(50, Math.min(200, textSize));
      titleSize = Math.max(50, Math.min(200, titleSize));
      particleAmount = Math.max(0, Math.min(300, particleAmount));
      particleSpeed = Math.max(0, Math.min(300, particleSpeed));
      particleSize = Math.max(25, Math.min(300, particleSize));
      slideshow = Math.max(0, Math.min(120, slideshow));
      if (titleText == null) titleText = "";
      if (splashText == null) splashText = "";
      if (newsTitle == null) newsTitle = "";
      if (newsText == null) newsText = "";
      if (imageName == null) imageName = "";
      if (layoutEdits == null) layoutEdits = "";
   }

   /** The accent color the menu uses (opaque ARGB). */
   public static int accent() {
      return switch (accentMode) {
         case 1 -> 0xFF000000 | accentColor;
         case 2 -> 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb((System.currentTimeMillis() % 6000L) / 6000.0F, 0.75F, 1.0F) & 0xFFFFFF;
         default -> 0xFF000000 | com.voidcyan.client.VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      };
   }

   /** The ClientFonts index the menu draws with. */
   public static int fontIndex() {
      return fontFollow ? com.voidcyan.client.util.ClientFonts.font : com.voidcyan.client.util.ClientFonts.fromCode(fontCode, 0);
   }

   public static String[] news() {
      java.util.List<String> out = new java.util.ArrayList<>();
      for (String s : newsText.split("\\|")) if (!s.isBlank()) out.add(s.trim());
      return out.toArray(new String[0]);
   }
}
