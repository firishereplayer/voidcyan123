package com.voidcyan.client.screen;

import com.voidcyan.client.FeatureModules;
import com.voidcyan.client.MotionBlurRenderer;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import org.lwjgl.glfw.GLFW;

/**
 * Dev-only visual test. When the file "voidcyan-uitest" exists in the game folder, the client runs a fixed list of
 * scenes at 1920x1080 / GUI scale 3, saves a screenshot of each to screenshots/uitest_*.png, puts the styles back and
 * quits. Scenes can wait for a condition (like a world being loaded). Does nothing in normal play.
 */
public final class UiShotTest {
   private record Scene(String name, Runnable setup, BooleanSupplier ready) {
   }

   private static final List<Scene> SCENES = new ArrayList<>();
   private static final Properties savedStyle = new Properties();
   private static int tick, scene = -1, wait;
   private static boolean done;
   /** Turn the player every tick (motion blur test). */
   private static boolean spin;
   private static int savedR, savedG, savedB, savedCardOpacity, savedFont;
   private static String savedFolded = "";
   private static boolean savedHalo, savedFovOn;
   private static int savedFov;
   private static int savedHaloStyle;
   /** Screenshot asked for by the tick, taken at the end of the next frame. */
   private static String pendingShot;
   private static float savedGuiScale = 1.7F;
   private static boolean shotTaken;

   /** End of every frame (GameRenderer.render TAIL): the frame is fully drawn, so the screenshot shows it. */
   public static void frameEnd() {
      if (pendingShot == null) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      ScreenshotRecorder.saveScreenshot(mc.runDirectory, pendingShot, mc.getFramebuffer(), 1, msg -> {});
      pendingShot = null;
      shotTaken = true;
   }

   private UiShotTest() {
   }

   /** A screenshot of the next finished frame (for the other dev tests). */
   static void shot(String fileName) {
      pendingShot = fileName;
   }

   public static void init() {
      File trigger = new File(MinecraftClient.getInstance().runDirectory, "voidcyan-uitest");
      if (!trigger.exists()) {
         // Any other dev launch: the saved spot and size too (DevWindowMixin already opened it there)
         if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) {
            final int[] devTick = {0};
            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
               if (++devTick[0] == 1) placeWindow(mc);
            });
         }
         return;
      }
      try {
         String mode = java.nio.file.Files.readString(trigger.toPath());
         phase2 = mode.contains("phase2");
         gallery = mode.contains("gallery");
         fixMode = mode.contains("fix");
         combatHud = mode.contains("combathud");
         hitMarkerTest = mode.contains("hitmarker");
         overlayFillTest = mode.contains("overlayfill");
         newGui = mode.contains("newgui");
         onboard = mode.contains("onboard");
         emoteTest = mode.contains("emotetest");
         fartTest = mode.contains("farttest");
         wingTest = mode.contains("wingtest");
         custTest = mode.contains("custtest");
         previewTest = mode.contains("previewtest");
         circleTest = mode.contains("circletest");
         auraTest = mode.contains("auratest");
         aura2Test = mode.contains("aura2test");
         wheelTest = mode.contains("wheeltest");
         menuTest = mode.contains("menutest");
         menuEditTest = mode.contains("menuedit");
         guiStyleTest = mode.contains("guistyletest");
         moreTest = mode.contains("moretest");
      } catch (Exception ignored) {
      }
      ClientTickEvents.END_CLIENT_TICK.register(UiShotTest::tick);
      placeWindow(MinecraftClient.getInstance());
   }

   /**
    * Puts the test window on the rectangle in run/voidcyan-uitest-window.txt ("x y w h", screen pixels, the visible
    * frame included), so it opens out of the way instead of in the middle of the screen.
    */
   /** Returns the window's new client size {w, h}, or null when there is no rectangle to use. */
   /** The saved test window rectangle, for the other dev tests (PerfTest). */
   static void placeWindowForTests(MinecraftClient mc) {
      placeWindow(mc);
   }

   private static int[] placeWindow(MinecraftClient mc) {
      if (mc == null || mc.getWindow() == null) return null;
      File f = new File(mc.runDirectory, "voidcyan-uitest-window.txt");
      if (!f.exists()) return null;
      try {
         String[] p = java.nio.file.Files.readString(f.toPath()).trim().split("\\s+");
         int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), w = Integer.parseInt(p[2]), h = Integer.parseInt(p[3]);
         long handle = mc.getWindow().getHandle();
         int[] l = new int[1], t = new int[1], r = new int[1], b = new int[1];
         GLFW.glfwGetWindowFrameSize(handle, l, t, r, b);
         // The frame GLFW reports includes Windows' invisible resize border; the rectangle is the visible frame
         int inv = Math.max(0, l[0] - 1);
         // (Windows has that border on the left, right and bottom only; the title bar's top edge is visible)
         int fl = l[0] - inv, ft = t[0], fr = r[0] - inv, fb = b[0] - inv;
         int cw = Math.max(320, w - fl - fr), ch = Math.max(240, h - ft - fb);
         // "voidcyan-gallery" in the game folder: full HD shots for the project page, still at the saved spot
         if (new File(mc.runDirectory, "voidcyan-gallery").exists()) {
            cw = 1920;
            ch = 1080;
         }
         GLFW.glfwSetWindowPos(handle, x + fl, y + ft);
         GLFW.glfwSetWindowSize(handle, cw, ch);         return new int[]{cw, ch};
      } catch (Exception ignored) {
         return null;
      }
   }

   private static void theme(int rgb) {
      VoidCyanClient.primaryColorR = rgb >> 16 & 255;
      VoidCyanClient.primaryColorG = rgb >> 8 & 255;
      VoidCyanClient.primaryColorB = rgb & 255;
   }

   private static void add(String name, Runnable setup) {
      SCENES.add(new Scene(name, setup, () -> true));
   }

   private static void add(String name, Runnable setup, BooleanSupplier ready) {
      SCENES.add(new Scene(name, setup, ready));
   }

   /** Now Playing test track without the media helper or a lyrics lookup: a stand-in process and an empty title. */
   private static void fakeTrack() {
      try {
         Class<?> np = com.voidcyan.client.module.NowPlaying.class;
         java.lang.reflect.Field helper = np.getDeclaredField("helper");
         helper.setAccessible(true);
         if (helper.get(null) == null) {
            helper.set(null, new Process() {
               public java.io.OutputStream getOutputStream() { return java.io.OutputStream.nullOutputStream(); }
               public java.io.InputStream getInputStream() { return java.io.InputStream.nullInputStream(); }
               public java.io.InputStream getErrorStream() { return java.io.InputStream.nullInputStream(); }
               public int waitFor() { return 0; }
               public int exitValue() { return 0; }
               public void destroy() { }
               public boolean isAlive() { return true; }
            });
         }
         Class<?> tc = Class.forName("com.voidcyan.client.module.NowPlaying$Track");
         java.lang.reflect.Constructor<?> ctor = tc.getDeclaredConstructors()[0];
         ctor.setAccessible(true);
         long now = System.currentTimeMillis();
         java.lang.reflect.Field track = np.getDeclaredField("track");
         track.setAccessible(true);
         if (track.get(null) == null) track.set(null, ctor.newInstance("Spotify.exe", "", "", "", 4, 0L, 180000L, now, "", now));
         java.lang.reflect.Field last = np.getDeclaredField("lastLine");
         last.setAccessible(true);
         last.setLong(null, now);
      } catch (Exception e) {
         System.out.println("[PSTEST] fake track failed: " + e);
      }
   }

   private static void armorSet(int s) {
      com.voidcyan.client.cosmetic.Cosmetics.helmetEnabled = com.voidcyan.client.cosmetic.Cosmetics.chestEnabled = com.voidcyan.client.cosmetic.Cosmetics.legsEnabled = true;
      com.voidcyan.client.cosmetic.Cosmetics.helmetStyle = com.voidcyan.client.cosmetic.Cosmetics.chestStyle = com.voidcyan.client.cosmetic.Cosmetics.legsStyle = s;
   }

   private static long lyricsT0;

   /** Holds the sky lyrics part way through a line change (ms since it started). */
   private static void freezeLyricChange(long ms) {
      try {
         Class<?> np = com.voidcyan.client.module.NowPlaying.class;
         java.lang.reflect.Field at = np.getDeclaredField("idxChangedAt");
         at.setAccessible(true);
         at.setLong(null, System.currentTimeMillis() - ms);
         java.lang.reflect.Field shown = np.getDeclaredField("shownIdx"), prev = np.getDeclaredField("prevIdx");
         shown.setAccessible(true);
         prev.setAccessible(true);
         prev.setInt(null, Math.max(0, shown.getInt(null) - 1));
      } catch (Exception e) {
         System.out.println("[PSTEST] freeze failed: " + e);
      }
   }

   /** A fresh test track with synced lyrics, a new line every 2 s; returns when the song started. */
   private static long fakeLyrics() {
      return fakeLyrics(true);
   }

   /** fresh = false: just keeps the test song and its lyrics going (call every tick). */
   private static long fakeLyrics(boolean fresh) {
      try {
         Class<?> np = com.voidcyan.client.module.NowPlaying.class;
         java.lang.reflect.Field track = np.getDeclaredField("track");
         track.setAccessible(true);
         if (fresh) track.set(null, null);
         long t0 = System.currentTimeMillis();
         fakeTrack();
         Class<?> lc = Class.forName("com.voidcyan.client.module.NowPlaying$Line");
         java.lang.reflect.Constructor<?> ctor = lc.getDeclaredConstructors()[0];
         ctor.setAccessible(true);
         String[] words = {"Lights go down in the city", "We keep on running tonight", "Never gonna look back now", "Stars are falling all around"};
         java.util.List<Object> lines = new java.util.ArrayList<>();
         for (int i = 0; i < 300; i++) lines.add(ctor.newInstance(i * 2000L, words[i % words.length]));
         java.lang.reflect.Field ly = np.getDeclaredField("lyrics");
         ly.setAccessible(true);
         if (!fresh && ((java.util.List<?>)ly.get(null)).size() == lines.size()) return t0;
         ly.set(null, lines);
         java.lang.reflect.Field st = np.getDeclaredField("lyricState");
         st.setAccessible(true);
         java.lang.reflect.Field syn = np.getDeclaredField("SYNCED");
         syn.setAccessible(true);
         st.set(null, syn.get(null));
         java.lang.reflect.Field lf = np.getDeclaredField("lyricsFor");
         lf.setAccessible(true);
         return t0;
      } catch (Exception e) {
         System.out.println("[PSTEST] fake lyrics failed: " + e);
         return System.currentTimeMillis();
      }
   }

   /** "gallery" in the trigger file: a short list of good-looking shots of the main features, for the project page. */
   private static boolean gallery;

   private static void view(MinecraftClient mc, float yaw, float pitch, int fov) {
      mc.setScreen(null);
      mc.options.hudHidden = true;
      com.voidcyan.client.VoidCyanClient.customFov = fov;
      mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
      com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
      com.voidcyan.client.VoidCyanClient.freelookPitch = pitch;
      com.voidcyan.client.VoidCyanClient.freelookActive = true;
   }

   private static ClickGuiScreen gui(MinecraftClient mc) {
      mc.options.hudHidden = false;
      com.voidcyan.client.VoidCyanClient.freelookActive = false;
      if (!(mc.currentScreen instanceof ClickGuiScreen)) mc.setScreen(new ClickGuiScreen(null));
      return (ClickGuiScreen)mc.currentScreen;
   }

   /** "newgui" in the trigger file: the Cards and Standard Client GUI types with their presets and Customize panel. */
   private static boolean newGui;
   /** "onboard" in the trigger file: every page of the first-launch tour, then the Player Effect and Attack Aura previews. */
   private static boolean onboard;
   private static boolean emoteTest;
   private static boolean fartTest;
   private static boolean wingTest;
   /** "custtest" in the trigger file: the GUI Customizer's right-click panel and its side preview screen. */
   private static boolean custTest;
   private static boolean wheelTest;
   private static boolean previewTest;
   private static boolean circleTest;
   private static boolean auraTest;
   private static boolean aura2Test;
   /** "menutest" in the trigger file: the custom main menu in every layout, its editor, the tour and the GUI section. */
   private static boolean menuTest, menuEditTest;
   /** "guistyletest" in the trigger file: each GUI's style editor with the live preview beside it, Customizability > GUI Styles, full screen previews. */
   private static boolean guiStyleTest;
   /** "moretest" in the trigger file: the newer modules' pages and their in-world effects (see MoreShotTest). */
   private static boolean moreTest;

   static void addScene(String name, Runnable setup, BooleanSupplier ready) {
      add(name, setup, ready);
   }

   private static void onboardScene(String name, Runnable setup) {
      add(name, () -> {
         setup.run();
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
   }

   /** The layout editor: outlines, a picked part, moved and resized parts, hidden ones, and the title screen after. */
   private static void buildMenuEditTest(MinecraftClient mc) {
      final String keepEdits = com.voidcyan.client.menu.MainMenuConfig.layoutEdits;
      final int[] keep = {com.voidcyan.client.menu.MainMenuConfig.layout, com.voidcyan.client.menu.MainMenuConfig.background,
         com.voidcyan.client.menu.MainMenuConfig.splashMode, com.voidcyan.client.menu.MainMenuConfig.tutorialSeen ? 1 : 0, mc.options.getGuiScale().getValue()};
      add("me00_settings_side", () -> {
         com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = true;
         com.voidcyan.client.menu.MainMenuConfig.layout = 0;
         com.voidcyan.client.menu.MainMenuConfig.background = 1;
         com.voidcyan.client.menu.MainMenuConfig.layoutEdits = "";
         guiScale(mc, 1);
         mc.setScreen(new com.voidcyan.client.menu.MainMenuSettingsScreen(new TitleScreen()));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("me01_edit_open", () -> {
         guiScale(mc, 2);
         mc.setScreen(new com.voidcyan.client.menu.MenuEditScreen(new TitleScreen()));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("me02_pick_title", () -> {
         ((com.voidcyan.client.menu.MenuEditScreen)mc.currentScreen).uiTestPick(com.voidcyan.client.menu.MenuEdits.TITLE);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("me03_title_moved", () -> {
         com.voidcyan.client.menu.MenuEdits.set(0, com.voidcyan.client.menu.MenuEdits.TITLE, 380, 120, 160);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("me04_buttons_moved", () -> {
         com.voidcyan.client.menu.MenuEdits.set(0, com.voidcyan.client.menu.MenuEdits.BUTTONS, 0, -60, 80);
         ((com.voidcyan.client.menu.MenuEditScreen)mc.currentScreen).uiTestPick(com.voidcyan.client.menu.MenuEdits.BUTTONS);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("me05_hidden", () -> {
         com.voidcyan.client.menu.MenuEdits.toggleHidden(0, com.voidcyan.client.menu.MenuEdits.SPLASH);
         com.voidcyan.client.menu.MenuEdits.toggleHidden(0, com.voidcyan.client.menu.MenuEdits.ICONS_L);
         ((com.voidcyan.client.menu.MenuEditScreen)mc.currentScreen).uiTestPick(com.voidcyan.client.menu.MenuEdits.NEWS);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("me06_title_screen", () -> {
         mc.setScreen(new TitleScreen());
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("me07_sidebar_edit", () -> {
         com.voidcyan.client.menu.MainMenuConfig.layout = 7;
         com.voidcyan.client.menu.MenuEdits.set(7, com.voidcyan.client.menu.MenuEdits.PROFILE, -40, 300, 130);
         mc.setScreen(new com.voidcyan.client.menu.MenuEditScreen(new TitleScreen()));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("me08_sidebar_pick", () -> {
         ((com.voidcyan.client.menu.MenuEditScreen)mc.currentScreen).uiTestPick(com.voidcyan.client.menu.MenuEdits.PROFILE);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("me09_narrow_scale3", () -> {
         guiScale(mc, 3);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("me99_restore", () -> {
         if (com.voidcyan.client.menu.MenuEdits.isHidden(0, com.voidcyan.client.menu.MenuEdits.SPLASH)) com.voidcyan.client.menu.MenuEdits.toggleHidden(0, com.voidcyan.client.menu.MenuEdits.SPLASH);
         com.voidcyan.client.menu.MainMenuConfig.layoutEdits = keepEdits;
         com.voidcyan.client.menu.MainMenuConfig.layout = keep[0];
         com.voidcyan.client.menu.MainMenuConfig.background = keep[1];
         com.voidcyan.client.menu.MainMenuConfig.splashMode = keep[2];
         com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = keep[3] == 1;
         com.voidcyan.client.menu.MainMenuConfig.save();
         guiScale(mc, keep[4]);
         mc.setScreen(new TitleScreen());
      });
   }

   private static void buildMenuTest(MinecraftClient mc) {
      if (menuEditTest) {
         buildMenuEditTest(mc);
         return;
      }
      final int[] keep = {com.voidcyan.client.menu.MainMenuConfig.layout, com.voidcyan.client.menu.MainMenuConfig.background,
         com.voidcyan.client.menu.MainMenuConfig.enabled ? 1 : 0, com.voidcyan.client.menu.MainMenuConfig.tutorialSeen ? 1 : 0};
      add("mm00_tour_pill", () -> {
         com.voidcyan.client.menu.MainMenuConfig.enabled = true;
         com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = false;
         com.voidcyan.client.menu.MainMenuConfig.layout = 0;
         com.voidcyan.client.menu.MainMenuConfig.background = 1;
         mc.setScreen(new TitleScreen());
         waitTicks = 0;
      }, () -> ++waitTicks > 50);
      final int[][] looks = {{0, 1}, {1, 0}, {2, 2}, {3, 3}, {4, 4}, {5, 5}, {6, 6}, {7, 7}, {0, 8}, {1, 9}, {2, com.voidcyan.client.menu.MenuBackgrounds.GRADIENT}};
      for (int i = 0; i < looks.length; i++) {
         final int lay = looks[i][0], bg = looks[i][1];
         add(String.format("mm%02d_layout%d_bg%d", 10 + i, lay, bg), () -> {
            com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = true;
            com.voidcyan.client.menu.MainMenuConfig.layout = lay;
            com.voidcyan.client.menu.MainMenuConfig.background = bg;
            mc.setScreen(new TitleScreen());
            waitTicks = 0;
         }, () -> ++waitTicks > 50);
      }
      for (int s = com.voidcyan.client.menu.MenuBackgrounds.OLD_SCENES; s < com.voidcyan.client.menu.MenuBackgrounds.SCENES; s++) {
         final int bg = s, lay = s % com.voidcyan.client.menu.MainMenuConfig.LAYOUTS.length;
         add(String.format("mmscene%02d_%s_layout%d", bg, com.voidcyan.client.menu.MenuBackgrounds.KEYS[bg], lay), () -> {
            com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = true;
            com.voidcyan.client.menu.MainMenuConfig.layout = lay;
            com.voidcyan.client.menu.MainMenuConfig.background = bg;
            mc.setScreen(new TitleScreen());
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("mm30_other_menu", () -> {
         com.voidcyan.client.menu.MainMenuConfig.layout = 0;
         com.voidcyan.client.menu.MainMenuConfig.background = 1;
         mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(new TitleScreen(), mc.options));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      final int[] scrolls = {0, 330, 700, 1100, 1500, 1900, 2400, 2900, 3400, 99999};
      for (int i = 0; i < scrolls.length; i++) {
         final int sc = scrolls[i];
         add(String.format("mm%02d_editor_%d", 40 + i, sc), () -> {
            if (!(mc.currentScreen instanceof com.voidcyan.client.menu.MainMenuSettingsScreen)) mc.setScreen(new com.voidcyan.client.menu.MainMenuSettingsScreen(new TitleScreen()));
            ((BaseSettingsScreen)mc.currentScreen).uiTestScroll(sc);
            waitTicks = 0;
         }, () -> ++waitTicks > 20);
      }
      for (int i = 0; i < 6; i++) {
         final int step = i;
         add(String.format("mm%02d_tour_step%d", 60 + i, i + 1), () -> {
            if (!(mc.currentScreen instanceof com.voidcyan.client.menu.MainMenuTutorialScreen)) mc.setScreen(new com.voidcyan.client.menu.MainMenuTutorialScreen(new TitleScreen()));
            ((com.voidcyan.client.menu.MainMenuTutorialScreen)mc.currentScreen).uiTestStep(step);
            waitTicks = 0;
         }, () -> ++waitTicks > 20);
      }
      add("mm70_gui_customizability", () -> {
         mc.setScreen(new ClickGuiScreen(null));
         ((ClickGuiScreen)mc.currentScreen).uiTestCustomizability("Main Menu", 0);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("mm71_gui_customizability_rows", () -> {
         ((ClickGuiScreen)mc.currentScreen).uiTestCustomizability("Main Menu", 220);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      final int[] keepGui = {com.voidcyan.client.VoidCyanClient.guiType, mc.options.getGuiScale().getValue()};
      final int[] types = {0, 1};
      for (int i = 0; i < types.length; i++) {
         final int ty = types[i];
         add(String.format("mm%02d_gui_from_title_type%d", 80 + i, ty), () -> {
            com.voidcyan.client.VoidCyanClient.guiType = ty;
            mc.setScreen(new ClickGuiScreen(new TitleScreen()));
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      final int[] sideScrolls = {0, 900, 2000};
      for (int i = 0; i < sideScrolls.length; i++) {
         final int sc = sideScrolls[i];
         add(String.format("mm%02d_editor_side_%d", 85 + i, sc), () -> {
            com.voidcyan.client.VoidCyanClient.guiType = keepGui[0];
            if (mc.options.getGuiScale().getValue() != 1) guiScale(mc, 1);
            if (!(mc.currentScreen instanceof com.voidcyan.client.menu.MainMenuSettingsScreen)) mc.setScreen(new com.voidcyan.client.menu.MainMenuSettingsScreen(new TitleScreen()));
            ((BaseSettingsScreen)mc.currentScreen).uiTestScroll(sc);
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
      }
      add("mm89_scale_back", () -> {
         guiScale(mc, keepGui[1]);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("mm99_restore", () -> {
         com.voidcyan.client.menu.MainMenuConfig.layout = keep[0];
         com.voidcyan.client.menu.MainMenuConfig.background = keep[1];
         com.voidcyan.client.menu.MainMenuConfig.enabled = keep[2] == 1;
         com.voidcyan.client.menu.MainMenuConfig.tutorialSeen = keep[3] == 1;
         com.voidcyan.client.menu.MainMenuConfig.save();
         mc.setScreen(new TitleScreen());
      });
   }

   private static void buildGuiStyleTest(MinecraftClient mc) {
      final int[] keep = {VoidCyanClient.guiType, mc.options.getGuiScale().getValue(), GuiLook.edgeLine, GuiLook.bgParticles, GuiLook.bgGlow, GuiLook.bgVignette};
      add("gs00_scale", () -> {
         guiScale(mc, 1);
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      final int[] kinds = {1, 2, 4, 5};
      final int[] scrolls = {0, 700};
      for (int k : kinds) {
         for (int sc : scrolls) {
            add(String.format("gs%d_editor_%s_%d", k, GuiPreview.name(k).replace(' ', '_'), sc), () -> {
               if (k == 1) {
                  GuiLookScreen.uiTestPage(10);
                  GuiLook.edgeLine = 4;
                  GuiLook.bgParticles = 3;
                  GuiLook.bgGlow = 25;
                  GuiLook.bgVignette = 40;
               }
               if (sc == 0) mc.setScreen(GuiPreview.editorScreen(new TitleScreen(), k));
               ((BaseSettingsScreen)mc.currentScreen).uiTestScroll(sc);
               waitTicks = 0;
            }, () -> ++waitTicks > 40);
         }
      }
      add("gs50_narrow", () -> {
         guiScale(mc, 2);
         mc.setScreen(GuiPreview.editorScreen(new TitleScreen(), 4));
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      for (int i = 0; i < 4; i++) {
         final int pick = i;
         add("gs6" + i + "_custom_gui_styles_pick" + i, () -> {
            ClickGuiScreen.uiTestGuiPreviewPick(pick);
            if (!(mc.currentScreen instanceof ClickGuiScreen)) mc.setScreen(new ClickGuiScreen(new TitleScreen()));
            ((ClickGuiScreen)mc.currentScreen).uiTestCustomizability("GUI Styles", -1);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("gs64_custom_gui_styles_rows", () -> {
         ((ClickGuiScreen)mc.currentScreen).uiTestCustomizability("GUI Styles", 300);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      final int[] full = {1, 2, 4, 5};
      for (int k : full) {
         add("gs7" + k + "_full_" + GuiPreview.name(k).replace(' ', '_'), () -> {
            mc.setScreen(new GuiPreview.Full(new TitleScreen(), k));
            waitTicks = 0;
         }, () -> ++waitTicks > 50);
      }
      add("gs99_restore", () -> {
         VoidCyanClient.guiType = keep[0];
         guiScale(mc, keep[1]);
         GuiLook.edgeLine = keep[2];
         GuiLook.bgParticles = keep[3];
         GuiLook.bgGlow = keep[4];
         GuiLook.bgVignette = keep[5];
         GuiLookScreen.uiTestPage(0);
         ClickGuiScreen.uiTestGuiPreviewPick(0);
         mc.setScreen(new TitleScreen());
      });
   }

   private static void buildOnboard(MinecraftClient mc) {
      final String[] style = {VoidCyanClient.attackIndicatorStyle};
      final int[] font = {com.voidcyan.client.util.ClientFonts.font};
      final boolean[] every = {com.voidcyan.client.util.ClientFonts.everywhere};
      final OnboardingScreen[] tour = new OnboardingScreen[1];
      onboardScene("ob00_welcome", () -> {
         tour[0] = new OnboardingScreen(mc.currentScreen);
         mc.setScreen(tour[0]);
         tour[0].uiTestGo(-1, -1, 0);
      });
      onboardScene("ob01_type", () -> tour[0].uiTestGo(0, -1, 1));
      onboardScene("ob02_interest", () -> tour[0].uiTestGo(0, 3, 2));
      onboardScene("ob03_picks_crystal", () -> tour[0].uiTestGo(0, 3, 3));
      onboardScene("ob03b_picks_sword", () -> tour[0].uiTestGo(1, 3, 3));
      onboardScene("ob03c_picks_survival", () -> tour[0].uiTestGo(2, 3, 3));
      onboardScene("ob03d_picks_chill", () -> tour[0].uiTestGo(3, 3, 3));
      onboardScene("ob04b_font_outfit", () -> {
         com.voidcyan.client.util.ClientFonts.font = 3;
         com.voidcyan.client.util.ClientFonts.everywhere = true;
         tour[0].uiTestGo(0, 3, 4);
      });
      onboardScene("ob04c_font_menus_only", () -> {
         com.voidcyan.client.util.ClientFonts.font = 18;
         com.voidcyan.client.util.ClientFonts.everywhere = false;
         tour[0].uiTestGo(0, 3, 4);
      });
      for (int i = 4; i <= 10; i++) {
         final int page = i;
         onboardScene(String.format("ob%02d_page", i), () -> {
            com.voidcyan.client.util.ClientFonts.font = font[0];
            com.voidcyan.client.util.ClientFonts.everywhere = every[0];
            tour[0].uiTestGo(0, 3, page);
         });
      }
      onboardScene("ob11_aura_force", () -> {
         VoidCyanClient.attackIndicatorStyle = "AURA";
         tour[0].uiTestGo(0, 3, 7);
      });
      onboardScene("ob12_ground_settings", () -> mc.setScreen(new GroundCircleSettingsScreen(null)));
      onboardScene("ob13_aura_settings", () -> {
         VoidCyanClient.attackIndicatorStyle = style[0];
         mc.setScreen(new TargetIndicatorSettingsScreen(null));
      });
      onboardScene("ob14_effect_hub", () -> mc.setScreen(new PlayerEffectSettingsScreen(null)));
      // A small window (854 x 480 at GUI scale 2): the tour is scaled down to fit instead of squeezed
      onboardScene("ob20_small_welcome", () -> {
         GLFW.glfwSetWindowSize(mc.getWindow().getHandle(), 854, 480);
         mc.setScreen(tour[0]);
         tour[0].uiTestGo(-1, -1, 0);
      });
      onboardScene("ob21_small_type", () -> tour[0].uiTestGo(0, -1, 1));
      onboardScene("ob23_small_picks", () -> tour[0].uiTestGo(1, 3, 3));
      for (int i = 4; i <= 10; i++) {
         final int page = i;
         onboardScene(String.format("ob%02d_small_page", 20 + i), () -> tour[0].uiTestGo(0, 3, page));
      }
      add("ob99_restore", () -> {
         placeWindow(mc);
         VoidCyanClient.attackIndicatorStyle = style[0];
         com.voidcyan.client.util.ClientFonts.font = font[0];
         com.voidcyan.client.util.ClientFonts.everywhere = every[0];
         mc.setScreen(new TitleScreen());
      });
   }

   private static void altScene(String name, Runnable setup) {
      add(name, () -> {
         setup.run();
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
   }

   private static void buildNewGui(MinecraftClient mc) {
      final Properties looks = new Properties();
      final int[] type = new int[1];
      altScene("ng01_cards", () -> {
         CardsLook.save(looks);
         StandardLook.save(looks);
         type[0] = VoidCyanClient.guiType;
         VoidCyanClient.guiType = 4;
         CardsLook.reset();
         mc.setScreen(new CardsGuiScreen());
      });
      altScene("ng01b_cards_deck_combat", () -> {
         // The Deck in the middle of a category, cards on both sides
         if (mc.currentScreen instanceof CardsGuiScreen s) {
            s.setCategory(1);
            s.sel = Math.max(0, s.visible().size() / 2);
         }
      });
      altScene("ng02_cards_customize", () -> {
         ClickGuiScreen g = new ClickGuiScreen(mc.currentScreen);
         g.uiTestCustomizability("Cards GUI", -1);
         mc.setScreen(g);
      });
      altScene("ng03_cards_minimal", () -> {
         mc.setScreen(new CardsGuiScreen());
         CardsLook.applyPreset(6);
      });
      altScene("ng04_cards_midnight", () -> CardsLook.applyPreset(3));
      altScene("ng05_cards_compact_top", () -> {
         CardsLook.applyPreset(4);
         CardsLook.dockPosition = 1;
      });
      altScene("ng06_cards_neon", () -> CardsLook.applyPreset(5));
      altScene("ng07_cards_custom", () -> {
         CardsLook.reset();
         CardsLook.accentMode = 1;
         CardsLook.accent = 0xF59E0B;
         CardsLook.background2 = 0x2A1245;
         CardsLook.arc = 24;
         CardsLook.toggleStyle = 2;
         CardsLook.togglePosition = 2;
         CardsLook.dockStyle = 2;
         CardsLook.dockCounts = true;
         CardsLook.counterStyle = 1;
         CardsLook.arrowStyle = 1;
         CardsLook.textAlign = 1;
         CardsLook.buttonStyle = 2;
         CardsLook.glow = true;
         CardsLook.titleScale = 150;
         CardsLook.brandText = "My Client";
      });
      altScene("ng08_standard", () -> {
         VoidCyanClient.guiType = 5;
         CardsLook.reset();
         StandardLook.reset();
         mc.setScreen(new StandardGuiScreen());
      });
      altScene("ng09_standard_customize", () -> {
         ClickGuiScreen g = new ClickGuiScreen(mc.currentScreen);
         g.uiTestCustomizability("Standard Client GUI: Tiles", -1);
         mc.setScreen(g);
      });
      altScene("ng10_standard_sidebar", () -> {
         mc.setScreen(new StandardGuiScreen());
         StandardLook.applyPreset(4);
      });
      altScene("ng11_standard_dense", () -> StandardLook.applyPreset(3));
      altScene("ng12_standard_glass", () -> StandardLook.applyPreset(5));
      altScene("ng13_standard_terminal_search", () -> {
         StandardLook.applyPreset(6);
         ((AltGuiScreen)mc.currentScreen).search = "hud";
      });
      altScene("ng14_standard_custom", () -> {
         ((AltGuiScreen)mc.currentScreen).search = "";
         StandardLook.reset();
         StandardLook.accentMode = 1;
         StandardLook.accent = 0xEC4899;
         StandardLook.tabStyle = 2;
         StandardLook.tabAlign = 2;
         StandardLook.tabIcons = true;
         StandardLook.toggleStyle = 3;
         StandardLook.togglePosition = 1;
         StandardLook.enabledStyle = 1;
         StandardLook.columns = 4;
         StandardLook.tileHeight = 58;
         StandardLook.descLines = 3;
         StandardLook.nameScale = 115;
         StandardLook.windowWidth = 92;
         StandardLook.windowHeight = 90;
         StandardLook.headerDivider = true;
         StandardLook.brandText = "My Client";
      });
      altScene("ng15_done", () -> {
         mc.setScreen(null);
         CardsLook.load(looks);
         StandardLook.load(looks);
         VoidCyanClient.guiType = type[0];
         VoidCyanClient.isCustomFovEnabled = false;
         VoidCyanClient.isFreelookEnabled = false;
         VoidCyanClient.freelookActive = false;
         mc.options.hudHidden = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
      });
   }

   /** "fix" in the trigger file: chat (Edit HUD Chat), waypoints looked at straight on, potion status and FPS counter. */
   private static boolean fixMode;
   /** "fix combathud": Pop Tags, Shield Timer, Kill Feed and Kill Streak. */
   private static boolean combatHud;
   /** "fix hitmarker": Hit Marker settings and each damage number style on a dummy. */
   private static boolean hitMarkerTest;
   /** "fix overlayfill": Block Overlay's Fill Style patterns on a block, one shot each. */
   private static boolean overlayFillTest;

   private static void aimAt(MinecraftClient mc, double x, double y, double z) {
      net.minecraft.util.math.Vec3d eye = mc.player.getEyePos();
      double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
      mc.player.setYaw((float)(-Math.toDegrees(Math.atan2(dx, dz))));
      mc.player.setPitch((float)(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
   }

   /** Fix mode: only the Armor Status scenes. */
   private static boolean armorOnly = true;
   /** Fix mode: only the World Environment scenes. */
   private static boolean envOnly = true;
   /** Fix mode: only the 3D UI scenes. */
   private static boolean threeDOnly = false;
   /** Fix mode: only the Meteor Shower scenes. */
   private static boolean meteorOnly = false;

   private static void buildOverlayFill(MinecraftClient mc) {
      final net.minecraft.util.math.BlockPos bp = new net.minecraft.util.math.BlockPos(0, 200, 2);
      add("of0_settings", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.FeatureModules.overlayFillStyle = 1;
         mc.setScreen(new FeatureSettingsScreen(null, "Block Overlay"));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("of0_settings_fill", () -> {
         mc.currentScreen.mouseScrolled(mc.getWindow().getScaledWidth() / 2.0, mc.getWindow().getScaledHeight() / 2.0, 0.0, -4.0);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("of1_cobweb", () -> {
         mc.setScreen(null);
         mc.options.hudHidden = true;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 199, 0), net.minecraft.block.Blocks.BARRIER.getDefaultState());
         sp.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(35.0F);
         for (var e : mc.getServer().getOverworld().getEntitiesByClass(net.minecraft.entity.LivingEntity.class, new net.minecraft.util.math.Box(-6, 190, -6, 6, 210, 10), x -> !(x instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
         mc.getServer().getOverworld().setBlockState(bp, net.minecraft.block.Blocks.STONE.getDefaultState());
         com.voidcyan.client.FeatureModules.on[com.voidcyan.client.FeatureModules.OVERLAY] = true;
         com.voidcyan.client.FeatureModules.overlayMode = 1;
         com.voidcyan.client.FeatureModules.overlayOutline = true;
         com.voidcyan.client.FeatureModules.overlayFill = true;
         com.voidcyan.client.FeatureModules.overlayFillAlpha = 40;
         com.voidcyan.client.FeatureModules.overlayFillStyle = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("of2_telescope", () -> {
         com.voidcyan.client.FeatureModules.overlayFillStyle = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("of3_nebula", () -> {
         com.voidcyan.client.FeatureModules.overlayFillStyle = 3;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("of4_stars", () -> {
         com.voidcyan.client.FeatureModules.overlayFillStyle = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("of5_plasma", () -> {
         com.voidcyan.client.FeatureModules.overlayFillStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("of6_done", () -> {
         mc.getServer().getOverworld().setBlockState(bp, net.minecraft.block.Blocks.AIR.getDefaultState());
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 199, 0), net.minecraft.block.Blocks.AIR.getDefaultState());
         com.voidcyan.client.FeatureModules.overlayFillStyle = 0;
         mc.options.hudHidden = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void buildCombatHud(MinecraftClient mc) {
      add("k1_totem_settings", () -> {
         com.voidcyan.client.module.PopTags.enabled = true;
         mc.setScreen(new TotemCounterSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("k2_shield_settings", () -> {
         mc.setScreen(new ShieldTimerSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("k3_feed_settings", () -> {
         mc.setScreen(new KillFeedSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("k4_streak_settings", () -> {
         mc.setScreen(new KillStreakSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("k5_edit_hud", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.module.ShieldTimer.enabled = true;
         com.voidcyan.client.module.KillFeed.enabled = true;
         com.voidcyan.client.module.KillStreak.enabled = true;
         mc.setScreen(new EditHudScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("k6_pop_tag_world", () -> {
         view(mc, 155.0F, 8.0F, 52);
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = true;
         com.voidcyan.client.module.PopTags.onPop(mc.player);
         com.voidcyan.client.module.PopTags.onPop(mc.player);
         com.voidcyan.client.module.KillStreak.onKill();
         com.voidcyan.client.module.KillStreak.onKill();
         waitTicks = 0;
      }, () -> ++waitTicks > 4);
      add("k7_done", () -> {
         com.voidcyan.client.module.ShieldTimer.enabled = false;
         com.voidcyan.client.module.KillFeed.enabled = false;
         com.voidcyan.client.module.KillStreak.enabled = false;
         com.voidcyan.client.module.KillStreak.onDeath();
         com.voidcyan.client.module.PopTags.onDeath(mc.player);
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static net.minecraft.entity.LivingEntity hitDummy(MinecraftClient mc) {
      for (net.minecraft.entity.Entity e : mc.world.getEntities()) {
         if (e != mc.player && e instanceof net.minecraft.entity.player.PlayerEntity p) return p;
      }
      return null;
   }

   /** The Maid set, the four newest emotes part way through (some from a second side) and the Horsefly and Cat Owl pets. */
   private static void buildEmoteTest(MinecraftClient mc) {
      final float[][] maid = {{155, 8}, {25, 8}};
      for (int i = 0; i < maid.length; i++) {
         final float yaw = maid[i][0];
         final boolean first = i == 0;
         add("em0_maid_" + (int)yaw, () -> {
            if (first) {
               // Dry land round you (the test spot is a pond), a clear day
               net.minecraft.util.math.BlockPos f = mc.player.getBlockPos();
               for (String c : new String[]{"fill " + (f.getX() - 8) + " " + f.getY() + " " + (f.getZ() - 8) + " " + (f.getX() + 8) + " " + (f.getY() + 1) + " " + (f.getZ() + 8) + " grass_block replace water",
                  "tp @a " + (f.getX() + 0.5) + " " + (f.getY() + 2) + " " + (f.getZ() + 0.5), "weather clear 99999", "time set 6000"}) {
                  mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), c);
               }
               clearCosmetics();
               com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
               for (com.voidcyan.client.cosmetic.SetParts.Set set : com.voidcyan.client.cosmetic.SetParts.SETS) {
                  if (set.name().equals("Maid")) com.voidcyan.client.cosmetic.SetParts.toggle(set);
               }
            }
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            waitTicks = 0;
         }, () -> ++waitTicks > (first ? 40 : 8));
      }
      // {emote (-1 = keep the one playing), camera yaw, ticks to wait, seconds into the emote (its clock is held there)}
      final float[][] shots = {{com.voidcyan.client.cosmetic.Emotes.AURA, 155, 12, 5.0F}, {-1, 200, 6, 5.0F}, {com.voidcyan.client.cosmetic.Emotes.THRONE, 155, 12, 6.0F},
         {-1, 105, 6, 6.0F}, {com.voidcyan.client.cosmetic.Emotes.HORSE, 155, 12, 1.0F}, {-1, 155, 6, 2.6F}, {-1, 110, 6, 2.75F},
         {com.voidcyan.client.cosmetic.Emotes.CHILL, 140, 12, 7.0F}, {-1, 95, 6, 7.0F}};
      final int[] spot = {0};
      for (int i = 0; i < shots.length; i++) {
         final int em = (int)shots[i][0], yaw = (int)shots[i][1], wait = (int)shots[i][2];
         final float at = shots[i][3];
         add("em" + (i + 1) + "_" + (em >= 0 ? com.voidcyan.client.cosmetic.Emotes.NAMES[em].toLowerCase().replace(' ', '_') : "more") + "_" + yaw, () -> {
            if (em >= 0) {
               clearCosmetics();
               com.voidcyan.client.cosmetic.Emotes.stop();
               com.voidcyan.client.cosmetic.Emotes.play(em);
            }
            com.voidcyan.client.cosmetic.Emotes.testTime = at;
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            waitTicks = 0;
         }, () -> ++waitTicks > wait);
      }
      for (String pet : new String[]{"Horsefly", "Cat Owl"}) {
         add("em9_pet_" + pet.toLowerCase().replace(' ', '_'), () -> {
            com.voidcyan.client.cosmetic.Emotes.testTime = -1.0F;
            com.voidcyan.client.cosmetic.Emotes.stop();
            clearCosmetics();
            // Beside your legs (the dev config may have it on your shoulder), seen from in front and to your right
            if (pet.equals("Horsefly")) spot[0] = com.voidcyan.client.cosmetic.Cosmetics.petSpot;
            com.voidcyan.client.cosmetic.Cosmetics.petSpot = 0;
            com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.PET, java.util.Arrays.asList(com.voidcyan.client.cosmetic.Cosmetics.COMPANIONS).indexOf(pet));
            com.voidcyan.client.VoidCyanClient.freelookYaw = 210.0F;
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("em_done", () -> {
         com.voidcyan.client.cosmetic.Emotes.testTime = -1.0F;
         com.voidcyan.client.cosmetic.Emotes.stop();
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = spot[0];
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void buildWingTest(MinecraftClient mc) {
      // {camera yaw, camera pitch, time of day}: from behind by day, at an angle, from the side, from the front, behind at night
      final int[][] shots = {{0, 8, 6000}, {35, 14, 6000}, {90, 4, 6000}, {155, 8, 6000}, {0, 8, 18000}, {320, 22, 18000}};
      for (int i = 0; i < shots.length; i++) {
         final int yaw = shots[i][0], pitch = shots[i][1], tod = shots[i][2];
         final boolean first = i == 0;
         add("wing" + (i + 1) + "_" + yaw + "_" + tod, () -> {
            if (first) {
               net.minecraft.util.math.BlockPos f = mc.player.getBlockPos();
               for (String c : new String[]{"fill " + (f.getX() - 8) + " " + f.getY() + " " + (f.getZ() - 8) + " " + (f.getX() + 8) + " " + (f.getY() + 1) + " " + (f.getZ() + 8) + " grass_block replace water",
                  "tp @a " + (f.getX() + 0.5) + " " + (f.getY() + 2) + " " + (f.getZ() + 0.5), "weather clear 99999"}) {
                  // On the server's own thread: from this one it can trip the world's thread check
                  mc.getServer().execute(() -> mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), c));
               }
               clearCosmetics();
               com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.WINGS, com.voidcyan.client.cosmetic.Cosmetics.WING_ANGEL_EXT);
            }
            mc.getServer().execute(() -> mc.getServer().getOverworld().setTimeOfDay(tod));
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            com.voidcyan.client.VoidCyanClient.freelookPitch = pitch;
            waitTicks = 0;
         }, () -> ++waitTicks > (first ? 40 : 10));
      }
      add("wing_done", () -> {
         clearCosmetics();
         mc.getServer().execute(() -> mc.getServer().getOverworld().setTimeOfDay(6000L));
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static GuiCustomizerPanel custPanelOf(Object screen, String field) {
      try {
         java.lang.reflect.Field f = screen.getClass().getDeclaredField(field);
         f.setAccessible(true);
         return (GuiCustomizerPanel)f.get(screen);
      } catch (Exception e) {
         System.out.println("[PSTEST] no customizer panel: " + e);
         return null;
      }
   }

   /** Cosmetics > Emotes: the wheel filling the tab, the emote picker on a slot, the same at a bigger GUI scale, then the in-game wheel. */
   private static void buildWheelTest(MinecraftClient mc) {
      final float[] scale = {VoidCyanClient.clickGuiScale};
      final ClickGuiScreen[] gui = new ClickGuiScreen[1];
      altScene("ew01_emotes_tab", () -> {
         VoidCyanClient.clickGuiScale = 1.0F;
         gui[0] = new ClickGuiScreen(null);
         mc.setScreen(gui[0]);
         gui[0].uiTestCosmetics(27);
      });
      altScene("ew02_picker", () -> gui[0].uiTestEmotePicker(2));
      altScene("ew03_big_scale", () -> {
         VoidCyanClient.clickGuiScale = 1.4F;
         gui[0] = new ClickGuiScreen(null);
         mc.setScreen(gui[0]);
         gui[0].uiTestCosmetics(27);
      });
      altScene("ew04_big_scale_picker", () -> gui[0].uiTestEmotePicker(5));
      altScene("ew05_wheel_screen", () -> {
         VoidCyanClient.clickGuiScale = scale[0];
         mc.setScreen(new EmoteScreen());
      });
      add("ew06_done", () -> {
         VoidCyanClient.clickGuiScale = scale[0];
         mc.setScreen(null);
      });
   }

   private static void buildCustomizerTest(MinecraftClient mc) {
      final Properties saved = new Properties();
      final int[] type = new int[1];
      final ClickGuiScreen[] gui = new ClickGuiScreen[1];
      altScene("cust01_gui", () -> {
         GuiParts.save(saved);
         type[0] = VoidCyanClient.guiType;
         VoidCyanClient.guiType = 0;
         GuiParts.resetAll();
         GuiParts.editorMode = 1;
         gui[0] = new ClickGuiScreen(null);
         mc.setScreen(gui[0]);
      });
      altScene("cust02_panel_brand", () -> gui[0].openCustomizer(GuiParts.BRAND));
      altScene("cust03_brand_styled", () -> {
         GuiParts.material[GuiParts.BRAND] = 5;
         GuiParts.font[GuiParts.BRAND] = com.voidcyan.client.util.ClientFonts.indexOf("Black Ops One");
         GuiParts.textColor[GuiParts.BRAND] = 0xFF66CC;
         GuiParts.textSize[GuiParts.BRAND] = 120;
      });
      altScene("cust04_fonts_tab", () -> custPanelOf(gui[0], "custPanel").tab = 1);
      altScene("cust05_presets_glass", () -> {
         GuiParts.applyLook(1);
         custPanelOf(gui[0], "custPanel").tab = 2;
      });
      altScene("cust06_editor_tab", () -> custPanelOf(gui[0], "custPanel").tab = 3);
      altScene("cust07_wireframe_categories", () -> {
         GuiParts.applyLook(4);
         gui[0].openCustomizer(GuiParts.CATEGORIES);
         custPanelOf(gui[0], "custPanel").tab = 0;
      });
      altScene("cust08_side_preview", () -> {
         GuiParts.applyLook(3);
         GuiParts.editorMode = 0;
         gui[0] = new ClickGuiScreen(null);
         mc.setScreen(new GuiCustomizerScreen(gui[0], GuiParts.TITLE));
      });
      altScene("cust09_side_title_font", () -> {
         GuiParts.font[GuiParts.TITLE] = com.voidcyan.client.util.ClientFonts.indexOf("Monoton");
         GuiParts.textSize[GuiParts.TITLE] = 140;
         GuiParts.textColor[GuiParts.TITLE] = 0x7DD3FC;
         custPanelOf(mc.currentScreen, "panel").tab = 1;
      });
      altScene("cust10_side_cards", () -> {
         GuiParts.material[GuiParts.CARDS] = 3;
         custPanelOf(mc.currentScreen, "panel").select(GuiParts.CARDS);
         custPanelOf(mc.currentScreen, "panel").tab = 0;
      });
      altScene("cust11_side_window_shape", () -> custPanelOf(mc.currentScreen, "panel").select(GuiParts.WINDOW));
      altScene("cust12_sidebar_shape", () -> {
         GuiParts.resetAll();
         GuiParts.editorMode = 1;
         gui[0] = new ClickGuiScreen(null);
         mc.setScreen(gui[0]);
         gui[0].openCustomizer(GuiParts.SIDEBAR);
      });
      altScene("cust13_sidebar_shape_scrolled", () -> {
         try {
            java.lang.reflect.Field f = GuiCustomizerPanel.class.getDeclaredField("targetScroll");
            f.setAccessible(true);
            f.setFloat(custPanelOf(gui[0], "custPanel"), 230.0F);
         } catch (ReflectiveOperationException ignored) {
         }
      });
      altScene("cust14_fonts_scrolled", () -> {
         GuiCustomizerPanel pn = custPanelOf(gui[0], "custPanel");
         pn.tab = 1;
         try {
            java.lang.reflect.Field f = GuiCustomizerPanel.class.getDeclaredField("targetScroll");
            f.setAccessible(true);
            f.setFloat(pn, 400.0F);
         } catch (ReflectiveOperationException ignored) {
         }
      });
      add("cust_done", () -> {
         mc.setScreen(null);
         GuiParts.resetAll();
         GuiParts.load(saved);
         VoidCyanClient.guiType = type[0];
         VoidCyanClient.saveConfig();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   /** Sets the drag-to-turn view of the effect previews as if the mouse had dragged it (NaN = back to its own sway). */
   private static void previewTilt(float pitch, float yaw) {
      try {
         Class<?> ep = EffectPreview.class;
         java.lang.reflect.Field man = ep.getDeclaredField("manual"), pt = ep.getDeclaredField("pitch");
         java.lang.reflect.Field gy = ep.getDeclaredField("grabYaw"), dy = ep.getDeclaredField("dragYaw");
         for (java.lang.reflect.Field f : new java.lang.reflect.Field[]{man, pt, gy, dy}) f.setAccessible(true);
         boolean on = !Float.isNaN(pitch);
         man.setBoolean(null, on);
         pt.setFloat(null, on ? pitch : -5.0F);
         gy.setFloat(null, on ? yaw : 0.0F);
         dy.setFloat(null, 0.0F);
      } catch (ReflectiveOperationException e) {
         System.out.println("[uitest] tilt failed: " + e);
      }
   }

   /** Holds the kill effect preview at `seconds` into the given effect. */
   private static void holdKillPreview(int kind, float seconds) {
      try {
         java.lang.reflect.Field k = KillFxPreview.class.getDeclaredField("shownKind"), at = KillFxPreview.class.getDeclaredField("startedAt");
         k.setAccessible(true);
         at.setAccessible(true);
         k.setInt(null, kind);
         at.setLong(null, System.currentTimeMillis() - (long)(seconds * 1000.0F));
      } catch (ReflectiveOperationException e) {
         System.out.println("[uitest] hold failed: " + e);
      }
   }

   /** Dev test: dragged previews, the ground circle with the module off, the portal, the light beam, HUD and brand box corners. */
   private static void buildPreviewTest(MinecraftClient mc) {
      final Properties saved = new Properties();
      final int[] keep = new int[4];
      final boolean[] flags = new boolean[4];
      final float[] scale = new float[1];
      final com.voidcyan.client.module.HudBox.Style ps = com.voidcyan.client.module.HudBox.style("Potion Status");
      altScene("pv01_ground_module_off", () -> {
         GuiParts.save(saved);
         keep[0] = VoidCyanClient.guiType;
         keep[1] = GuiLook.brandRadius;
         keep[2] = ps.roundness;
         keep[3] = com.voidcyan.client.module.KillEffects.effect;
         flags[0] = VoidCyanClient.playerEffectGround;
         flags[1] = com.voidcyan.client.module.KillEffects.enabled;
         flags[2] = VoidCyanClient.isPotionStatusEnabled;
         flags[3] = ps.transparent;
         scale[0] = VoidCyanClient.clickGuiScale;
         VoidCyanClient.playerEffectGround = false;
         mc.setScreen(new GroundCircleSettingsScreen(null));
      });
      altScene("pv02_ground_tilted", () -> previewTilt(-40.0F, 60.0F));
      altScene("pv03_aura_tilted", () -> mc.setScreen(new TargetIndicatorSettingsScreen(null)));
      altScene("pv04_aura_from_below", () -> previewTilt(35.0F, 200.0F));
      add("pv05_portal", () -> {
         previewTilt(Float.NaN, 0.0F);
         com.voidcyan.client.module.KillEffects.effect = 0;
         VoidCyanClient.clickGuiScale = 1.0F;
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(8);
         waitTicks = 0;
      }, () -> {
         holdKillPreview(0, 1.5F);
         return ++waitTicks > 20;
      });
      add("pv06_beam_landing", () -> {
         mc.setScreen(null);
         VoidCyanClient.clickGuiScale = scale[0];
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-8.0F);
         com.voidcyan.client.module.KillEffects.enabled = true;
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 11;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 2.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 6);
      final float[] gone = {-1.0F};
      add("pv07_beam_rising", () -> {
         try {
            java.lang.reflect.Field af = com.voidcyan.client.module.KillEffects.class.getDeclaredField("ACTIVE");
            af.setAccessible(true);
            for (Object o : (java.util.List<?>)af.get(null)) {
               java.lang.reflect.Field g = o.getClass().getDeclaredField("gone");
               g.setAccessible(true);
               gone[0] = g.getFloat(o);
            }
         } catch (ReflectiveOperationException e) {
            System.out.println("[uitest] gone failed: " + e);
         }
         System.out.println("[uitest] beam gone=" + gone[0] + "s view=" + mc.options.getClampedViewDistance() + " chunks");
         mc.player.setPitch(-75.0F);
         com.voidcyan.client.module.KillEffects.testTime = Math.max(2.5F, gone[0] * 0.6F);
         waitTicks = 0;
      }, () -> ++waitTicks > 4);
      add("pv08_beam_gone", () -> {
         com.voidcyan.client.module.KillEffects.testTime = gone[0] + 0.3F;
         waitTicks = 0;
      }, () -> ++waitTicks > 4);
      add("pv09_potion_square", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         mc.options.hudHidden = false;
         mc.player.setPitch(10.0F);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 2400, 1));
         VoidCyanClient.isPotionStatusEnabled = true;
         ps.transparent = false;
         ps.roundness = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("pv10_potion_round12", () -> {
         ps.roundness = 12;
         waitTicks = 0;
      }, () -> ++waitTicks > 6);
      altScene("pv11_brand_square", () -> {
         VoidCyanClient.guiType = 0;
         GuiParts.material[GuiParts.BRAND] = 5;
         GuiLook.brandRadius = 0;
         mc.setScreen(new ClickGuiScreen(null));
      });
      altScene("pv12_brand_round16", () -> GuiLook.brandRadius = 16);
      add("pv_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         GuiParts.resetAll();
         GuiParts.load(saved);
         VoidCyanClient.guiType = keep[0];
         GuiLook.brandRadius = keep[1];
         ps.roundness = keep[2];
         com.voidcyan.client.module.KillEffects.effect = keep[3];
         VoidCyanClient.playerEffectGround = flags[0];
         com.voidcyan.client.module.KillEffects.enabled = flags[1];
         VoidCyanClient.isPotionStatusEnabled = flags[2];
         ps.transparent = flags[3];
         VoidCyanClient.clickGuiScale = scale[0];
         VoidCyanClient.saveConfig();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   /** Dev test: the ground circle and jump pickers with every style, the preview, and new circles under the player. */
   private static void buildCircleTest(MinecraftClient mc) {
      final int[] keep = new int[2];
      final boolean[] flags = new boolean[3];
      final ImagePickerScreen[] picker = new ImagePickerScreen[1];
      altScene("ci01_ground_picker", () -> {
         keep[0] = VoidCyanClient.playerEffectStyle;
         keep[1] = VoidCyanClient.jumpEffectStyle;
         flags[0] = VoidCyanClient.isPlayerEffectEnabled;
         flags[1] = VoidCyanClient.playerEffectGround;
         flags[2] = VoidCyanClient.jumpEffectEnabled;
         VoidCyanClient.playerEffectStyle = 6;
         picker[0] = new ImagePickerScreen(null, "Ground Circle Style", com.voidcyan.client.module.EffectStyles.CIRCLES,
            () -> VoidCyanClient.playerEffectStyle, v -> VoidCyanClient.playerEffectStyle = v, () -> VoidCyanClient.getPrimaryColor());
         mc.setScreen(picker[0]);
      });
      altScene("ci02_ground_picker_scrolled", () -> picker[0].mouseScrolled(10.0, 100.0, 0.0, -20.0));
      altScene("ci03_jump_picker", () -> {
         VoidCyanClient.jumpEffectStyle = 20;
         com.voidcyan.client.module.JumpTextures.ensure();
         mc.setScreen(new ImagePickerScreen(null, "Jump Effect", com.voidcyan.client.module.EffectStyles.JUMPS,
            () -> VoidCyanClient.jumpEffectStyle, v -> VoidCyanClient.jumpEffectStyle = v, () -> VoidCyanClient.getPrimaryColor()));
      });
      altScene("ci04_ground_preview_frost", () -> {
         VoidCyanClient.playerEffectStyle = 9;
         VoidCyanClient.playerEffectGround = true;
         mc.setScreen(new GroundCircleSettingsScreen(null));
         previewTilt(-40.0F, 30.0F);
      });
      final String[] names = {"pentacle", "celestial", "compass", "frost", "clockwork", "lotus", "octagram", "vortex", "trinity", "eclipse"};
      for (int n = 0; n < names.length; n++) {
         final int style = 6 + n;
         add("ci_world_" + names[n], () -> {
            previewTilt(Float.NaN, 0.0F);
            mc.setScreen(null);
            mc.options.hudHidden = true;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            mc.player.setPitch(55.0F);
            VoidCyanClient.isPlayerEffectEnabled = true;
            VoidCyanClient.playerEffectGround = true;
            VoidCyanClient.jumpEffectEnabled = false;
            VoidCyanClient.playerEffectStyle = style;
            waitTicks = 0;
         }, () -> ++waitTicks > 6);
      }
      add("ci_done", () -> {
         mc.options.hudHidden = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         VoidCyanClient.playerEffectStyle = keep[0];
         VoidCyanClient.jumpEffectStyle = keep[1];
         VoidCyanClient.isPlayerEffectEnabled = flags[0];
         VoidCyanClient.playerEffectGround = flags[1];
         VoidCyanClient.jumpEffectEnabled = flags[2];
         VoidCyanClient.saveConfig();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   /** Dev test: the newer jump rings, trail styles (preview and world), Attack Aura styles (preview and world) and Force Auras. */
   private static void buildAuraTest(MinecraftClient mc) {
      final int[] keep = new int[3];
      final boolean[] flags = new boolean[3];
      final String[] style = new String[1];
      final ImagePickerScreen[] picker = new ImagePickerScreen[1];
      altScene("au01_jump_picker", () -> {
         keep[0] = VoidCyanClient.jumpEffectStyle;
         keep[1] = VoidCyanClient.playerTrailStyle;
         keep[2] = com.voidcyan.client.cosmetic.Cosmetics.forceStyle;
         flags[0] = VoidCyanClient.isPlayerTrailEnabled;
         flags[1] = VoidCyanClient.attackIndicatorEnabled;
         flags[2] = VoidCyanClient.attackIndicatorAlwaysActive;
         style[0] = VoidCyanClient.attackIndicatorStyle;
         VoidCyanClient.jumpEffectStyle = com.voidcyan.client.module.EffectStyles.JUMPS.length - 1;
         com.voidcyan.client.module.JumpTextures.ensure();
         picker[0] = new ImagePickerScreen(null, "Jump Effect", com.voidcyan.client.module.EffectStyles.JUMPS,
            () -> VoidCyanClient.jumpEffectStyle, v -> VoidCyanClient.jumpEffectStyle = v, () -> VoidCyanClient.getPrimaryColor());
         mc.setScreen(picker[0]);
      });
      altScene("au02_jump_picker_end", () -> picker[0].mouseScrolled(10.0, 100.0, 0.0, -40.0));
      final int[] trails = {1, 4, 6, 8, 11};
      for (int i : trails) {
         altScene("au_trail_preview_" + com.voidcyan.client.module.PlayerTrailManager.STYLES[i].toLowerCase(), () -> {
            VoidCyanClient.playerTrailStyle = i;
            mc.setScreen(new PlayerTrailSettingsScreen(null));
         });
      }
      final String[] attacks = {"SIGIL", "CROWN", "CAGE", "VORTEX", "PULSE", "SCOPE"};
      for (String a : attacks) {
         altScene("au_attack_preview_" + a.toLowerCase(), () -> {
            VoidCyanClient.attackIndicatorStyle = a;
            mc.setScreen(new TargetIndicatorSettingsScreen(null));
         });
      }
      add("aw0_setup", () -> {
         mc.setScreen(null);
         VoidCyanClient.freelookActive = false;
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         final java.util.UUID me = mc.player.getUuid();
         mc.getServer().execute(() -> {
            var w = mc.getServer().getOverworld();
            var sp = mc.getServer().getPlayerManager().getPlayer(me);
            if (sp != null) {
               sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
               sp.getAbilities().flying = true;
               sp.sendAbilitiesUpdate();
               sp.requestTeleport(0.5, 200, 0.5);
            }
            var z = new net.minecraft.entity.mob.HuskEntity(net.minecraft.entity.EntityType.HUSK, w);
            z.refreshPositionAndAngles(0.5, 200.0, 3.0, 180.0F, 0.0F);
            z.setAiDisabled(true);
            z.setNoGravity(true);
            z.setInvulnerable(true);
            z.addCommandTag("voidcyan_test");
            w.spawnEntity(z);
         });
         mc.player.setYaw(0.0F);
         mc.player.setPitch(8.0F);
         VoidCyanClient.attackIndicatorEnabled = true;
         VoidCyanClient.attackIndicatorAlwaysActive = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      for (String a : attacks) {
         add("aw_attack_" + a.toLowerCase(), () -> {
            VoidCyanClient.attackIndicatorStyle = a;
            mc.player.setYaw(0.0F);
            mc.player.setPitch(8.0F);
            waitTicks = 0;
         }, () -> ++waitTicks > 25);
      }
      add("fa0_setup", () -> {
         mc.getServer().execute(() -> mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "kill @e[tag=voidcyan_test]"));
         VoidCyanClient.attackIndicatorEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-12.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      for (int i = 23; i < com.voidcyan.client.cosmetic.ForceAura.STYLES.length; i++) {
         final int f = i;
         add("fa_" + com.voidcyan.client.cosmetic.ForceAura.STYLES[i].toLowerCase(), () -> {
            com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
            com.voidcyan.client.cosmetic.Cosmetics.forceStyle = f;
            mc.player.setPitch(-12.0F);
            waitTicks = 0;
         }, () -> ++waitTicks > 25);
      }
      for (int i : trails) {
         final double[] at = new double[2];
         add("tw_trail_" + com.voidcyan.client.module.PlayerTrailManager.STYLES[i].toLowerCase(), () -> {
            com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            VoidCyanClient.isPlayerTrailEnabled = true;
            VoidCyanClient.playerTrailShowSelf = true;
            VoidCyanClient.playerTrailStyle = i;
            at[0] = mc.player.getX();
            at[1] = mc.player.getZ();
            waitTicks = 0;
         }, () -> {
            // Fly a loop so the trail has somewhere to go
            float a = waitTicks * 0.16F;
            mc.player.setVelocity(0.0, 0.0, 0.0);
            mc.player.setPosition(at[0] + Math.sin(a) * 3.0, mc.player.getY(), at[1] + (Math.cos(a) - 1.0) * 3.0);
            mc.player.setYaw(0.0F);
            mc.player.setPitch(35.0F);
            return ++waitTicks > 45;
         });
      }
      add("au_done", () -> {
         mc.options.hudHidden = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         VoidCyanClient.jumpEffectStyle = keep[0];
         VoidCyanClient.playerTrailStyle = keep[1];
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = keep[2];
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         VoidCyanClient.isPlayerTrailEnabled = flags[0];
         VoidCyanClient.attackIndicatorEnabled = flags[1];
         VoidCyanClient.attackIndicatorAlwaysActive = flags[2];
         VoidCyanClient.attackIndicatorStyle = style[0];
         VoidCyanClient.saveConfig();
         System.out.println("[uitest] aura test finished");
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   /** Dev test: the fixed Vortex, the Crown and Sigil previews and the newer wardrobe auras on an Attack Aura target. */
   private static void buildAura2Test(MinecraftClient mc) {
      final String[] style = new String[1];
      final int[] keep = new int[2];
      final boolean[] flags = new boolean[3];
      final String[] previews = {"CROWN", "SIGIL", "VORTEX", "AURA"};
      for (String p : previews) {
         altScene("a2_preview_" + p.toLowerCase(), () -> {
            if (style[0] == null) {
               style[0] = VoidCyanClient.attackIndicatorStyle;
               keep[0] = VoidCyanClient.attackAuraForce;
               keep[1] = com.voidcyan.client.cosmetic.Cosmetics.forceStyle;
               flags[0] = VoidCyanClient.attackIndicatorEnabled;
               flags[1] = VoidCyanClient.attackIndicatorAlwaysActive;
               flags[2] = com.voidcyan.client.cosmetic.Cosmetics.forceEnabled;
            }
            VoidCyanClient.attackIndicatorStyle = p;
            VoidCyanClient.attackAuraForce = com.voidcyan.client.cosmetic.ForceAura.AURORA;
            mc.setScreen(new TargetIndicatorSettingsScreen(null));
         });
      }
      add("a2w0_setup", () -> {
         mc.setScreen(null);
         VoidCyanClient.freelookActive = false;
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         final java.util.UUID me = mc.player.getUuid();
         mc.getServer().execute(() -> {
            var w = mc.getServer().getOverworld();
            var sp = mc.getServer().getPlayerManager().getPlayer(me);
            if (sp != null) {
               sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
               sp.getAbilities().flying = true;
               sp.sendAbilitiesUpdate();
               sp.requestTeleport(0.5, 200, 0.5);
            }
            var z = new net.minecraft.entity.mob.HuskEntity(net.minecraft.entity.EntityType.HUSK, w);
            z.refreshPositionAndAngles(0.5, 200.0, 3.0, 180.0F, 0.0F);
            z.setAiDisabled(true);
            z.setNoGravity(true);
            z.setInvulnerable(true);
            z.addCommandTag("voidcyan_test");
            w.spawnEntity(z);
         });
         mc.player.setYaw(0.0F);
         mc.player.setPitch(20.0F);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         VoidCyanClient.attackIndicatorEnabled = true;
         VoidCyanClient.attackIndicatorAlwaysActive = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      final String[] attacks = {"SIGIL", "VORTEX", "PULSE"};
      for (String a : attacks) {
         add("a2w_attack_" + a.toLowerCase(), () -> {
            VoidCyanClient.attackIndicatorStyle = a;
            mc.player.setYaw(0.0F);
            mc.player.setPitch(20.0F);
            waitTicks = 0;
         }, () -> ++waitTicks > 25);
      }
      final int[] auras = {com.voidcyan.client.cosmetic.ForceAura.FIREFLIES, com.voidcyan.client.cosmetic.ForceAura.AURORA, com.voidcyan.client.cosmetic.ForceAura.PETALS};
      for (int f : auras) {
         add("a2w_aura_" + com.voidcyan.client.cosmetic.ForceAura.STYLES[f].toLowerCase(), () -> {
            VoidCyanClient.attackIndicatorStyle = "AURA";
            VoidCyanClient.attackAuraForce = f;
            mc.player.setYaw(0.0F);
            mc.player.setPitch(20.0F);
            waitTicks = 0;
         }, () -> ++waitTicks > 25);
      }
      add("a2_fa_vortex", () -> {
         mc.getServer().execute(() -> mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "kill @e[tag=voidcyan_test]"));
         VoidCyanClient.attackIndicatorEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = com.voidcyan.client.cosmetic.ForceAura.FIRST_ATTACK + 11;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-12.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("a2_done", () -> {
         mc.options.hudHidden = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         VoidCyanClient.attackIndicatorStyle = style[0];
         VoidCyanClient.attackAuraForce = keep[0];
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = keep[1];
         VoidCyanClient.attackIndicatorEnabled = flags[0];
         VoidCyanClient.attackIndicatorAlwaysActive = flags[1];
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = flags[2];
         VoidCyanClient.saveConfig();
         System.out.println("[uitest] aura2 test finished");
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void buildFartTest(MinecraftClient mc) {
      // {camera yaw, ticks to wait, seconds into the emote}: looking round, the cloud from the side, fanning it, whistling
      final float[][] shots = {{155, 40, 0.94F}, {100, 8, 1.9F}, {155, 8, 3.2F}, {200, 8, 3.2F}, {155, 8, 5.2F}};
      for (int i = 0; i < shots.length; i++) {
         final int yaw = (int)shots[i][0], wait = (int)shots[i][1];
         final float at = shots[i][2];
         final boolean first = i == 0;
         add("fart" + (i + 1) + "_" + yaw + "_" + (int)(at * 100), () -> {
            if (first) {
               net.minecraft.util.math.BlockPos f = mc.player.getBlockPos();
               for (String c : new String[]{"fill " + (f.getX() - 8) + " " + f.getY() + " " + (f.getZ() - 8) + " " + (f.getX() + 8) + " " + (f.getY() + 1) + " " + (f.getZ() + 8) + " grass_block replace water",
                  "tp @a " + (f.getX() + 0.5) + " " + (f.getY() + 2) + " " + (f.getZ() + 0.5), "weather clear 99999", "time set 6000"}) {
                  mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), c);
               }
               clearCosmetics();
               com.voidcyan.client.cosmetic.Emotes.stop();
               com.voidcyan.client.cosmetic.Emotes.play(com.voidcyan.client.cosmetic.Emotes.FART);
            }
            com.voidcyan.client.cosmetic.Emotes.testTime = at;
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            waitTicks = 0;
         }, () -> ++waitTicks > wait);
      }
      add("fart_done", () -> {
         com.voidcyan.client.cosmetic.Emotes.testTime = -1.0F;
         com.voidcyan.client.cosmetic.Emotes.stop();
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void buildHitMarker(MinecraftClient mc) {
      add("hm0_settings", () -> {
         com.voidcyan.client.VoidCyanClient.isDamageHeartsEnabled = true;
         com.voidcyan.client.module.damagehearts.DamageHeartsModule.isEnabled = true;
         com.voidcyan.client.module.damagehearts.DamageHeartsModule.showNumeric = true;
         mc.setScreen(new DamageHeartsSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      for (int i = 0; i <= com.voidcyan.client.module.damagehearts.HitNumberRenderer.STYLES.length; i++) {
         final int style = i % com.voidcyan.client.module.damagehearts.HitNumberRenderer.STYLES.length;
         final boolean both = i == com.voidcyan.client.module.damagehearts.HitNumberRenderer.STYLES.length;
         String name = both ? "hm9_with_hearts" : "hm" + (i + 1) + "_" + com.voidcyan.client.module.damagehearts.HitNumberRenderer.STYLES[i].toLowerCase();
         final boolean first = i == 0;
         add(name, () -> {
            mc.setScreen(null);
            mc.options.hudHidden = false;
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            mc.player.setPitch(4.0F);
            if (first) {
               com.voidcyan.client.module.FakePlayers.clear();
               com.voidcyan.client.module.FakePlayers.spawn("Rival");
            }
            com.voidcyan.client.module.damagehearts.DamageHeartsModule.getHeartManager().clear();
            com.voidcyan.client.module.damagehearts.DamageHeartsModule.showNumeric = true;
            com.voidcyan.client.module.damagehearts.DamageHeartsModule.showHearts = both;
            com.voidcyan.client.module.damagehearts.DamageHeartsModule.numberStyle = style;
            waitTicks = 0;
         }, () -> {
            net.minecraft.entity.LivingEntity d = hitDummy(mc);
            com.voidcyan.client.module.damagehearts.DamageHeartsModule.isEnabled = true;
            if (d != null && waitTicks == 12) com.voidcyan.client.module.damagehearts.DamageHeartsModule.onEntityDamaged(d, 1.0F, null);
            if (d != null && waitTicks == 24) com.voidcyan.client.module.damagehearts.DamageHeartsModule.onEntityDamaged(d, 7.0F, null);
            waitTicks++;
            return true;
         });
      }
      add("hm_done", () -> {
         com.voidcyan.client.module.damagehearts.DamageHeartsModule.getHeartManager().clear();
         com.voidcyan.client.module.damagehearts.DamageHeartsModule.numberStyle = 0;
         com.voidcyan.client.module.damagehearts.DamageHeartsModule.showHearts = true;
         com.voidcyan.client.VoidCyanClient.isDamageHeartsEnabled = false;
         com.voidcyan.client.module.FakePlayers.clear();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void buildFix(MinecraftClient mc) {
      final int[] p = new int[3];
      if (combatHud) {
         buildCombatHud(mc);
         return;
      }
      if (hitMarkerTest) {
         buildHitMarker(mc);
         return;
      }
      if (overlayFillTest) {
         buildOverlayFill(mc);
         return;
      }
      if (meteorOnly) {
         add("f_env_meteor_vanilla_night", () -> {
            mc.getServer().getOverworld().setTimeOfDay(18000L);
            com.voidcyan.client.module.CustomSky.enabled = false;
            com.voidcyan.client.module.CustomSky.meteors = true;
            com.voidcyan.client.module.CustomSky.meteorAmount = 20;
            com.voidcyan.client.module.CustomSky.meteorColor = 0;
            view(mc, 160.0F, -35.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
         add("f_env_meteor_vanilla_night2", () -> {
            view(mc, 160.0F, -35.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 12);
         add("f_env_meteor_gold_big", () -> {
            view(mc, 160.0F, -35.0F, 70);
            com.voidcyan.client.module.CustomSky.meteorColor = 2;
            com.voidcyan.client.module.CustomSky.meteorSize = 250;
            waitTicks = 0;
         }, () -> ++waitTicks > 15);
         add("f_env_meteor_vanilla_day", () -> {
            view(mc, 160.0F, -35.0F, 70);
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            waitTicks = 0;
         }, () -> ++waitTicks > 15);
         add("f_env_meteor_day_always", () -> {
            view(mc, 160.0F, -35.0F, 70);
            com.voidcyan.client.module.CustomSky.meteorNightOnly = false;
            com.voidcyan.client.module.CustomSky.meteorColor = 6;
            com.voidcyan.client.module.CustomSky.meteorSize = 150;
            waitTicks = 0;
         }, () -> ++waitTicks > 15);
         add("f_env_meteor_custom_galaxy", () -> {
            view(mc, 160.0F, -35.0F, 70);
            com.voidcyan.client.module.CustomSky.enabled = true;
            com.voidcyan.client.module.CustomSky.dayNight = false;
            com.voidcyan.client.module.CustomSky.sky = 1;
            com.voidcyan.client.module.CustomSky.meteorColor = 1;
            waitTicks = 0;
         }, () -> ++waitTicks > 40 && com.voidcyan.client.module.CustomSky.painted());
         add("f_env_meteor_settings", () -> {
            mc.setScreen(new MeteorShowerSettingsScreen(null));
            waitTicks = 0;
         }, () -> ++waitTicks > 20);
         add("f_env_meteor_done", () -> {
            mc.setScreen(null);
            com.voidcyan.client.module.CustomSky.enabled = false;
            com.voidcyan.client.module.CustomSky.meteors = false;
            com.voidcyan.client.module.CustomSky.meteorNightOnly = true;
            com.voidcyan.client.module.CustomSky.meteorColor = 0;
            com.voidcyan.client.module.CustomSky.meteorSize = 100;
            com.voidcyan.client.module.CustomSky.meteorAmount = 6;
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            view(mc, 160.0F, 6.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 5);
         return;
      }
      if (threeDOnly) {
         add("f_env_3dui_prep", () -> {
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            view(mc, 160.0F, 6.0F, 70);
            com.voidcyan.client.VoidCyanClient.is3dUiEnabled = true;
            com.voidcyan.client.VoidCyanClient.threeDUiFollowMouse = false;
            com.voidcyan.client.VoidCyanClient.threeDUiStyle = 0;
            // First person, so Beside You has to swing the camera out and back
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            waitTicks = 0;
         }, () -> ++waitTicks > 20);
         add("f_env_3dui_inv", () -> {
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
         add("f_env_3dui_chest", () -> {
            net.minecraft.entity.player.PlayerInventory inv = mc.player.getInventory();
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.GenericContainerScreen(
               net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(0, inv), inv, net.minecraft.text.Text.literal("Chest")));
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
         add("f_env_3dui_closed", () -> {
            mc.setScreen(null);
            waitTicks = 0;
         }, () -> ++waitTicks > 10);
         add("f_env_3dui_centered_chest", () -> {
            System.out.println("[3dui] view after close = " + mc.options.getPerspective());
            com.voidcyan.client.VoidCyanClient.threeDUiStyle = 1;
            net.minecraft.entity.player.PlayerInventory inv = mc.player.getInventory();
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.GenericContainerScreen(
               net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(0, inv), inv, net.minecraft.text.Text.literal("Chest")));
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
         add("f_env_3dui_shulker", () -> {
            com.voidcyan.client.VoidCyanClient.threeDUiStyle = 0;
            net.minecraft.entity.player.PlayerInventory inv = mc.player.getInventory();
            com.voidcyan.client.VoidCyanClient.threeDUiAngle = 25;
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen(
               new net.minecraft.screen.ShulkerBoxScreenHandler(0, inv), inv, net.minecraft.text.Text.literal("Shulker Box")));
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
         add("f_env_3dui_mid", () -> {
            // Swing-in animation part way
            com.voidcyan.client.VoidCyanClient.threeDUiAngle = -20;
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
            waitTicks = 0;
         }, () -> ++waitTicks > 2);
         add("f_env_3dui_done", () -> {
            mc.setScreen(null);
            com.voidcyan.client.VoidCyanClient.is3dUiEnabled = false;
            com.voidcyan.client.VoidCyanClient.threeDUiFollowMouse = true;
            com.voidcyan.client.VoidCyanClient.threeDUiStyle = 0;
            double fx = com.voidcyan.client.module.ThreeDUi.flatX(100.0), fy = com.voidcyan.client.module.ThreeDUi.flatY(100.0, 50.0);
            System.out.println("[3dui] inverse of (100,50) = " + fx + ", " + fy);
         });
         return;
      }
      if (envOnly) {
         add("f_env_prep", () -> {
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "weather clear");
            view(mc, 160.0F, 6.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 20);
         for (int env = 0; env < com.voidcyan.client.module.WorldEnvironment.TYPES.length; env++) {
            final int e = env;
            add("f_env_" + com.voidcyan.client.module.WorldEnvironment.TYPES[env], () -> {
               com.voidcyan.client.VoidCyanClient.isWorldEnvEnabled = true;
               com.voidcyan.client.VoidCyanClient.worldEnvType = e;
               com.voidcyan.client.VoidCyanClient.worldEnvRate = 60;
               com.voidcyan.client.VoidCyanClient.worldEnvRadius = 20;
               com.voidcyan.client.VoidCyanClient.worldEnvFogMode = 1;
               if (e == 2 || e == 6) com.voidcyan.client.module.EnvPuddles.soak();
               waitTicks = 0;
            }, () -> ++waitTicks > (e == 5 ? 30 : 100));
         }
         // 360 Sky Preview screen, two skies
         add("f_env_sky360", () -> {
            com.voidcyan.client.module.CustomSky.sky = 1;
            mc.setScreen(new SkyPreviewScreen(null));
            waitTicks = 0;
         }, () -> ++waitTicks > 140);
         add("f_env_sky360_b", () -> {
            if (mc.currentScreen instanceof SkyPreviewScreen sp) sp.keyPressed(new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0));
            waitTicks = 0;
         }, () -> ++waitTicks > 140);
         add("f_env_sky360_close", () -> {
            mc.setScreen(null);
            waitTicks = 0;
         }, () -> ++waitTicks > 5);
         // Puddles: rain on the beach and grass, looking down a bit more
         add("f_env_puddles", () -> {
            com.voidcyan.client.VoidCyanClient.worldEnvType = 2;
            com.voidcyan.client.module.EnvPuddles.soak();
            view(mc, 196.0F, 20.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 60);
         add("f_env_puddles_low", () -> {
            view(mc, 225.0F, 7.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
         add("f_env_puddles_back", () -> {
            view(mc, 160.0F, 6.0F, 70);
            waitTicks = 0;
         }, () -> ++waitTicks > 5);
         add("f_env_fog", () -> {
            com.voidcyan.client.VoidCyanClient.worldEnvType = 1;
            com.voidcyan.client.VoidCyanClient.worldEnvFogMode = 2;
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
         add("f_env_night", () -> {
            com.voidcyan.client.VoidCyanClient.worldEnvType = 8;
            com.voidcyan.client.VoidCyanClient.worldEnvFogMode = 1;
            mc.getServer().getOverworld().setTimeOfDay(18000L);
            waitTicks = 0;
         }, () -> ++waitTicks > 120);
         add("f_env_cards", () -> {
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            com.voidcyan.client.VoidCyanClient.isWorldEnvEnabled = false;
            ClickGuiScreen g = gui(mc);
            g.uiTestCosmetics(7);
            g.uiTestStage(155.0F, true);
            waitTicks = 0;
         }, () -> ++waitTicks > 60);
         add("f_env_done", () -> {
            mc.setScreen(null);
            com.voidcyan.client.VoidCyanClient.isWorldEnvEnabled = false;
            com.voidcyan.client.VoidCyanClient.worldEnvFogMode = 1;
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            mc.options.hudHidden = false;
         });
         return;
      }
      add("f_peer_chat", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = true;
         com.voidcyan.client.VoidCyanClient.peerNickMode = 0;
         com.voidcyan.client.VoidCyanClient.peerNicknames = "Aras533=Simon,mr_dogguy=Doggo";
         // A color per letter, like gradient names on servers
         net.minecraft.text.MutableText grad = net.minecraft.text.Text.empty();
         String n = "Aras533";
         for (int i = 0; i < n.length(); i++) grad.append(net.minecraft.text.Text.literal(String.valueOf(n.charAt(i))).withColor(0x8040FF + i * 0x100010));
         mc.inGameHud.getChatHud().addMessage(grad.append(net.minecraft.text.Text.literal(" » /p join lol").withColor(0xFFFFFF)));
         mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("§fmr§7_§fdogguy §9» §fu are not at that level bro"));
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_armor_v", () -> {
         mc.options.hudHidden = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         for (var es : new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET}) sp.equipStack(es, net.minecraft.item.ItemStack.EMPTY);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
         com.voidcyan.client.VoidCyanClient.isArmorStatusEnabled = true;
         com.voidcyan.client.VoidCyanClient.armorStatusShowEmptySlots = true;
         com.voidcyan.client.VoidCyanClient.armorStatusVanillaSlots = true;
         com.voidcyan.client.VoidCyanClient.armorStatusOrientation = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_armor_h", () -> {
         com.voidcyan.client.VoidCyanClient.armorStatusOrientation = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_armor_modern", () -> {
         com.voidcyan.client.VoidCyanClient.armorStatusVanillaSlots = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_armor_settings", () -> {
         com.voidcyan.client.VoidCyanClient.armorStatusVanillaSlots = true;
         mc.setScreen(new ArmorStatusSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_armor_done", () -> {
         mc.setScreen(null);
      });
      if (armorOnly) return;
      add("f_prep", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         com.voidcyan.client.VoidCyanClient.customFov = 70;
         p[0] = mc.player.getBlockX();
         p[1] = mc.player.getBlockY();
         p[2] = mc.player.getBlockZ();
         var wpm = com.voidcyan.client.util.WaypointManager.waypoints;
         wpm.clear();
         String dim = mc.world.getRegistryKey().getValue().getPath();
         wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Near", p[0], p[1] + 1, p[2] + 12, dim, 0x22D3EE, true, true, 15, 100, true, true, "minecraft:red_bed", 0));
         wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Far", p[0] + 40, p[1] + 1, p[2] + 300, dim, 0xFFAA33, true, true, 15, 100, true, true, "minecraft:emerald", 0));
         com.voidcyan.client.VoidCyanClient.isWaypointsEnabled = true;
         com.voidcyan.client.VoidCyanClient.waypointOnlyLook = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_wp_near_look", () -> {
         aimAt(mc, p[0] + 0.5, p[1] + 1.5, p[2] + 12.5);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_wp_near_off", () -> {
         mc.player.setYaw(mc.player.getYaw() + 12.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_wp_far_look", () -> {
         aimAt(mc, p[0] + 40.5, p[1] + 1.5, p[2] + 300.5);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_wp_all_markers", () -> {
         com.voidcyan.client.VoidCyanClient.waypointOnlyLook = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_chat_vanilla", () -> {
         com.voidcyan.client.VoidCyanClient.waypointOnlyLook = true;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         com.voidcyan.client.VoidCyanClient.isWaypointsEnabled = false;
         com.voidcyan.client.VoidCyanClient.isChatModuleEnabled = true;
         com.voidcyan.client.VoidCyanClient.chatEditHud = false;
         for (int i = 1; i <= 8; i++) mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("Test chat line number " + i + " with some longer words to wrap around"));
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_chat_edit_on", () -> {
         com.voidcyan.client.VoidCyanClient.chatEditHud = true;
         com.voidcyan.client.VoidCyanClient.chatHudX = 200;
         com.voidcyan.client.VoidCyanClient.chatHudY = 50;
         com.voidcyan.client.VoidCyanClient.chatHudScale = 1.0F;
         mc.options.getChatScale().setValue(0.6);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_chat_edit_screen", () -> {
         mc.setScreen(new EditHudScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_chat_open", () -> {
         mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen("", false));
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_potion_hud", () -> {
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.chatEditHud = false;
         com.voidcyan.client.VoidCyanClient.potionStatusStyle = 0;
         com.voidcyan.client.VoidCyanClient.potionStatusShowDuration = true;
         com.voidcyan.client.VoidCyanClient.potionStatusShowAmplifier = true;
         com.voidcyan.client.module.HudAlign.set("Potion Status", com.voidcyan.client.module.HudAlign.AUTO);
         com.voidcyan.client.module.HudBox.style("FPS Counter").transparent = true;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 2400, 1));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 900, 0));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.REGENERATION, 150, 2));
         com.voidcyan.client.VoidCyanClient.isPotionStatusEnabled = true;
         com.voidcyan.client.VoidCyanClient.potionStatusX = 470;
         com.voidcyan.client.VoidCyanClient.potionStatusY = 25;
         com.voidcyan.client.VoidCyanClient.potionStatusScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.potionStatusOrientation = 1;
         com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = true;
         // Reference width while only one effect shows, so the extra ones grow it leftwards
         com.voidcyan.client.module.HudAlign.mark("Potion Status");
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_potion_left", () -> {
         com.voidcyan.client.module.HudAlign.set("Potion Status", 0);
         com.voidcyan.client.module.HudBox.style("Potion Status").transparent = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_potion_tiles", () -> {
         com.voidcyan.client.module.HudBox.style("Potion Status").transparent = false;
         com.voidcyan.client.VoidCyanClient.potionStatusOrientation = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("f_potion_settings", () -> {
         mc.setScreen(new PotionStatusSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f_done", () -> {
         mc.setScreen(null);
         mc.options.getChatScale().setValue(1.0);
      });
   }

   private static void buildGallery(MinecraftClient mc) {
      final int[] all = {3, 0, -1, 3, 3, 3, 3, 11, 1, 5, 10, 0, 0, 0};
      add("g_prep", () -> {
         savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
         com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.45F;
         com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
         mc.getServer().getOverworld().setTimeOfDay(5000L);
         mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "weather clear");
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("g_modules", () -> {
         clearCosmetics();
         gui(mc);
         waitTicks = 0;
      }, () -> ++waitTicks > 50);
      add("g_wardrobe", () -> {
         for (int s = 0; s < all.length; s++) com.voidcyan.client.cosmetic.Outfit.set(s, all[s]);
         ClickGuiScreen g = gui(mc);
         g.uiTestCosmetics(26);
         g.uiTestStage(155.0F, false);
         waitTicks = 0;
      }, () -> ++waitTicks > 80);
      add("g_wings_front", () -> {
         view(mc, 155.0F, 8.0F, 40);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_wings_side", () -> {
         view(mc, 60.0F, 10.0F, 40);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_wings_back", () -> {
         view(mc, 25.0F, 15.0F, 40);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      for (int k = 1; k <= 3; k++) {
         final int cat = 21 + k;
         add("g_theme" + k, () -> {
            clearCosmetics();
            ClickGuiScreen g = gui(mc);
            g.uiTestCosmetics(cat);
            g.uiTestStage(25.0F, false);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      for (int s : new int[]{1, 2, 3, 10, 12, 13}) {
         add("g_set" + s, () -> {
            clearCosmetics();
            com.voidcyan.client.cosmetic.SetParts.toggle(com.voidcyan.client.cosmetic.SetParts.SETS[s]);
            view(mc, 155.0F, 6.0F, 34);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("g_transform", () -> {
         clearCosmetics();
         view(mc, 155.0F, 6.0F, 40);
         com.voidcyan.client.cosmetic.Transform.testFreeze = 0.62F;
         com.voidcyan.client.cosmetic.Transform.start(com.voidcyan.client.cosmetic.Transform.setTarget(10), false);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("x_transform_end", () -> {
         com.voidcyan.client.cosmetic.Transform.testFreeze = -1.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 90);
      add("x_transform_back", () -> {
         com.voidcyan.client.cosmetic.Transform.press(false);
         waitTicks = 0;
      }, () -> ++waitTicks > 100);
      add("g_pet", () -> {
         clearCosmetics();
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 1;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 4 + 14 + 7;
         view(mc, 150.0F, 15.0F, 40);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_world_outfit", () -> {
         clearCosmetics();
         for (int[] p : new int[][]{{0, 32}, {3, 29}, {4, 27}, {7, 61}}) com.voidcyan.client.cosmetic.Outfit.set(p[0], p[1]);
         view(mc, 155.0F, 6.0F, 34);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_cape", () -> {
         clearCosmetics();
         com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.CAPE, 41);
         view(mc, 15.0F, 6.0F, 34);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_world_tab", () -> {
         for (int[] p : new int[][]{{0, 32}, {3, 29}, {4, 27}, {7, 57}}) com.voidcyan.client.cosmetic.Outfit.set(p[0], p[1]);
         ClickGuiScreen g = gui(mc);
         g.uiTestCosmetics(26);
         g.uiTestStage(155.0F, false);
         waitTicks = 0;
      }, () -> ++waitTicks > 60);
      add("g_extras", () -> {
         clearCosmetics();
         gui(mc).uiTestExtras(0, null);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_player_effect", () -> {
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = true;
         view(mc, 155.0F, 35.0F, 50);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_hud_editor", () -> {
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.options.hudHidden = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
         com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = true;
         com.voidcyan.client.VoidCyanClient.isCoordinatesEnabled = true;
         com.voidcyan.client.VoidCyanClient.isKeystrokesEnabled = true;
         com.voidcyan.client.VoidCyanClient.isArmorStatusEnabled = true;
         mc.setScreen(new EditHudScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_crosshair", () -> {
         com.voidcyan.client.module.CrosshairTargets.PLAYERS.enabled = true;
         mc.setScreen(new CustomCrosshairSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("g_keystrokes", () -> {
         com.voidcyan.client.VoidCyanClient.pressedKeys.add(87);
         long t0 = System.currentTimeMillis();
         for (int c = 0; c < 4; c++) com.voidcyan.client.VoidCyanClient.leftClickTimestamps.add(t0 - c * 50L);
         mc.setScreen(new KeystrokesSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("g_target_hud", () -> {
         com.voidcyan.client.VoidCyanClient.pressedKeys.remove(87);
         com.voidcyan.client.VoidCyanClient.isTargetHudEnabled = true;
         com.voidcyan.client.VoidCyanClient.targetHudShowArmor = true;
         com.voidcyan.client.VoidCyanClient.targetHudAboveHead = true;
         com.voidcyan.client.VoidCyanClient.targetHudAboveHeadScale = 1.0F;
         mc.setScreen(new TargetHudSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("g_nametags", () -> {
         mc.setScreen(null);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(10.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.spawn("Rival");
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = true;
         com.voidcyan.client.VoidCyanClient.peerNickMode = 0;
         com.voidcyan.client.VoidCyanClient.peerNicknames = "Rival=Bestie";
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_lyrics", () -> {
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = false;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-12.0F);
         com.voidcyan.client.module.NowPlaying.enabled = true;
         com.voidcyan.client.module.NowPlaying.skyLyrics = true;
         com.voidcyan.client.module.NowPlaying.skySongIntro = false;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = true;
         com.voidcyan.client.module.NowPlaying.sky3D = true;
         com.voidcyan.client.module.NowPlaying.skyFloat = false;
         com.voidcyan.client.module.NowPlaying.skyScatter = true;
         com.voidcyan.client.module.NowPlaying.skyLines = 1;
         com.voidcyan.client.module.NowPlaying.skyAnim = 0;
         com.voidcyan.client.module.NowPlaying.skyPlace = 2;
         com.voidcyan.client.module.NowPlaying.skySize = 120;
         lyricsT0 = fakeLyrics();
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 40;
      });
      add("g_font", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         com.voidcyan.client.module.NowPlaying.skyPlace = 0;
         com.voidcyan.client.module.NowPlaying.skySize = 100;
         com.voidcyan.client.module.NowPlaying.sky3D = false;
         com.voidcyan.client.util.ClientFonts.font = 1;
         com.voidcyan.client.util.ClientFonts.everywhere = true;
         mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(null, mc.options));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("g_shulker", () -> {
         com.voidcyan.client.util.ClientFonts.font = 0;
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.isShulkerPreviewEnabled = true;
         com.voidcyan.client.VoidCyanClient.shulkerPreviewNeedKey = false;
         var src = mc.getServer().getCommandSource().withPosition(mc.player.getEntityPos());
         mc.getServer().getCommandManager().parseAndExecute(src, "item replace entity @p hotbar.0 with minecraft:purple_shulker_box[minecraft:container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},{slot:4,item:{id:\"minecraft:golden_apple\",count:12}},{slot:13,item:{id:\"minecraft:totem_of_undying\",count:1}},{slot:20,item:{id:\"minecraft:ender_pearl\",count:16}},{slot:8,item:{id:\"minecraft:netherite_ingot\",count:3}}]]");
         mc.getServer().getCommandManager().parseAndExecute(src, "gamemode survival @p");
         waitTicks = 0;
      }, () -> {
         if (waitTicks == 5 && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen)) mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
         if (mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen inv) {
            try {
               java.lang.reflect.Field fx = net.minecraft.client.gui.screen.ingame.HandledScreen.class.getDeclaredField("x");
               java.lang.reflect.Field fy = net.minecraft.client.gui.screen.ingame.HandledScreen.class.getDeclaredField("y");
               fx.setAccessible(true);
               fy.setAccessible(true);
               var slot = inv.getScreenHandler().slots.get(36);
               double scale = mc.getWindow().getScaleFactor();
               java.lang.reflect.Field mx = net.minecraft.client.Mouse.class.getDeclaredField("x");
               java.lang.reflect.Field my = net.minecraft.client.Mouse.class.getDeclaredField("y");
               mx.setAccessible(true);
               my.setAccessible(true);
               mx.setDouble(mc.mouse, (fx.getInt(inv) + slot.x + 8) * scale);
               my.setDouble(mc.mouse, (fy.getInt(inv) + slot.y + 8) * scale);
            } catch (Exception ignored) {
            }
         }
         return ++waitTicks > 30;
      });
      // Effects and world visuals most clients don't have
      add("x_fx_setup", () -> {
         mc.setScreen(null);
         mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "gamemode creative @a");
         clearCosmetics();
         mc.options.hudHidden = true;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-8.0F);
         com.voidcyan.client.module.KillEffects.enabled = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      final int[] kills = {0, 1, 2, 3, 4};
      final float[] at = {0.9F, 0.8F, 0.7F, 0.5F, 1.0F};
      for (int i = 0; i < kills.length; i++) {
         final int k = kills[i];
         final float t = at[i];
         add("g_kill_" + com.voidcyan.client.module.KillEffects.EFFECTS[k].replace(' ', '_'), () -> {
            com.voidcyan.client.module.KillEffects.testTime = -1.0F;
            com.voidcyan.client.module.KillEffects.effect = k;
            com.voidcyan.client.module.KillEffects.preview();
            com.voidcyan.client.module.KillEffects.testTime = t;
            waitTicks = 0;
         }, () -> ++waitTicks >= 4);
         add("x_kill_clear" + k, () -> {
            com.voidcyan.client.module.KillEffects.testTime = 99.0F;
            waitTicks = 0;
         }, () -> ++waitTicks >= 3);
      }
      for (int style : new int[]{4, 3, 5, 12}) {
         add("g_aura_" + com.voidcyan.client.cosmetic.ForceAura.STYLES[style].replace(' ', '_'), () -> {
            com.voidcyan.client.module.KillEffects.testTime = -1.0F;
            com.voidcyan.client.module.KillEffects.enabled = false;
            clearCosmetics();
            com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
            com.voidcyan.client.cosmetic.Cosmetics.forceStyle = style;
            view(mc, 150.0F, 10.0F, 50);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      for (int env : new int[]{1, 0, 3}) {
         add("g_env_" + com.voidcyan.client.module.WorldEnvironment.TYPES[env], () -> {
            clearCosmetics();
            com.voidcyan.client.VoidCyanClient.isWorldEnvEnabled = true;
            com.voidcyan.client.VoidCyanClient.worldEnvType = env;
            com.voidcyan.client.VoidCyanClient.worldEnvRate = 80;
            view(mc, 160.0F, 8.0F, 60);
            waitTicks = 0;
         }, () -> ++waitTicks > 80);
      }
      add("g_flower_field", () -> {
         com.voidcyan.client.VoidCyanClient.isWorldEnvEnabled = false;
         com.voidcyan.client.module.FlowerField.style = 2;
         com.voidcyan.client.module.FlowerField.setEnabled(true);
         view(mc, 160.0F, 18.0F, 60);
         waitTicks = 0;
      }, () -> ++waitTicks > 80);
      add("g_drugs", () -> {
         com.voidcyan.client.module.FlowerField.setEnabled(false);
         com.voidcyan.client.module.Drugs.theme = 1;
         com.voidcyan.client.module.Drugs.enabled = true;
         view(mc, 160.0F, 12.0F, 60);
         waitTicks = 0;
      }, () -> ++waitTicks > 80);
      add("g_item_physics", () -> {
         com.voidcyan.client.module.Drugs.enabled = false;
         com.voidcyan.client.VoidCyanClient.isItemPhysicsEnabled = true;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(45.0F);
         var src = mc.getServer().getCommandSource().withPosition(mc.player.getEntityPos());
         String[] items = {"diamond_sword", "golden_apple", "totem_of_undying", "ender_pearl", "netherite_chestplate", "diamond"};
         for (int i = 0; i < items.length; i++) {
            double x = (i % 3 - 1) * 0.9, z = 2.0 + i / 3 * 0.9;
            mc.getServer().getCommandManager().parseAndExecute(src, "summon item ~" + x + " ~0.3 ~" + z + " {PickupDelay:32767,Age:-32768,Item:{id:\"minecraft:" + items[i] + "\",count:1}}");
         }
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_damage_hearts", () -> {
         mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "kill @e[type=item]");
         com.voidcyan.client.VoidCyanClient.isItemPhysicsEnabled = false;
         com.voidcyan.client.VoidCyanClient.isDamageHeartsEnabled = true;
         mc.options.hudHidden = false;
         mc.player.setPitch(5.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.spawn("Rival");
         waitTicks = 0;
      }, () -> {
         if (waitTicks % 8 == 4 && waitTicks < 30 && mc.targetedEntity != null) {
            mc.interactionManager.attackEntity(mc.player, mc.targetedEntity);
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
         }
         return ++waitTicks > 32;
      });
      add("g_dynamic_island", () -> {
         com.voidcyan.client.VoidCyanClient.isDamageHeartsEnabled = false;
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.IslandHud.enabled = true;
         mc.player.setYaw(200.0F);
         mc.player.setPitch(4.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("x_island_off", () -> {
         com.voidcyan.client.module.IslandHud.enabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      // The menu's other tabs and the Extras sub tabs
      final String[] tabNames = {"modules", "screenshots", "backgrounds", "settings", "friends", "config", "statistics"};
      for (int t : new int[]{1, 2, 3, 5, 6}) {
         add("g_tab_" + tabNames[t], () -> {
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "gamemode creative @a");
            mc.setScreen(null);
            gui(mc).uiTestTab(t);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      final String[] subs = {"calculator", "farms", "model", "recipes", "notes", "chess", "arcade", "skins"};
      for (int i = 0; i < subs.length; i++) {
         final int sub = i;
         add("g_extras_" + subs[i], () -> {
            gui(mc).uiTestExtras(sub, null);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("g_friends", () -> {
         com.voidcyan.client.social.FriendManager.uiTestFill();
         mc.setScreen(null);
         ClickGuiScreen.startTab = 4;
         mc.setScreen(new ClickGuiScreen(null));
         ClickGuiScreen.startTab = -1;
         waitTicks = 0;
      }, () -> {
         if (waitTicks == 30 && mc.currentScreen instanceof ClickGuiScreen g) g.friendsPanel().uiTest(0, "SkyRunner");
         return ++waitTicks > 50;
      });
      add("g_friends_add", () -> {
         if (mc.currentScreen instanceof ClickGuiScreen g) g.friendsPanel().uiTest(2, null);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("g_chess_game", () -> {
         com.voidcyan.client.social.FriendManager.uiTestClear();
         com.voidcyan.client.chess.ChessNet.startLocal(0);
         com.voidcyan.client.chess.ChessNet.game.game = com.voidcyan.client.chess.ChessGame.fromFen("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R b KQkq - 0 5");
         mc.setScreen(new ChessScreen(null));
         ((ChessScreen)mc.currentScreen).uiTestSelect(45);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("g_world_map", () -> {
         com.voidcyan.client.chess.ChessNet.leave();
         mc.setScreen(null);
         openMap(mc, 1.0);
         waitTicks = 0;
      }, () -> ++waitTicks > 60);
      add("g_minimap", () -> {
         mc.setScreen(null);
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         com.voidcyan.client.module.Minimap.enabled = true;
         mc.player.setYaw(200.0F);
         mc.player.setPitch(8.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 60);
      add("g_hitbox", () -> {
         com.voidcyan.client.module.Minimap.enabled = false;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(10.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.spawn("Rival");
         com.voidcyan.client.VoidCyanClient.isCustomHitboxEnabled = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      for (int sky : new int[]{9, 8, 1}) {
         add("g_sky_" + com.voidcyan.client.module.CustomSky.SKIES[sky].replace(' ', '_'), () -> {
            com.voidcyan.client.module.FakePlayers.clear();
            com.voidcyan.client.VoidCyanClient.isCustomHitboxEnabled = false;
            mc.options.hudHidden = true;
            com.voidcyan.client.module.CustomSky.enabled = true;
            com.voidcyan.client.module.CustomSky.rotate = false;
            com.voidcyan.client.module.CustomSky.sky = sky;
            mc.player.setYaw(180.0F);
            mc.player.setPitch(-22.0F);
            waitTicks = 0;
         }, () -> ++waitTicks > 40 && com.voidcyan.client.module.CustomSky.painted());
      }
      add("g_done", () -> {
         com.voidcyan.client.module.CustomSky.enabled = false;
         mc.options.hudHidden = false;
         mc.setScreen(null);
         mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "gamemode creative @a");
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
   }

   private static void clearCosmetics() {
      com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = com.voidcyan.client.cosmetic.Cosmetics.backEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = com.voidcyan.client.cosmetic.Cosmetics.capeEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.hatEnabled = com.voidcyan.client.cosmetic.Cosmetics.haloEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.hornsEnabled = com.voidcyan.client.cosmetic.Cosmetics.tailEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.auraEnabled = com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.handsEnabled = com.voidcyan.client.cosmetic.Cosmetics.bootsEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.helmetEnabled = com.voidcyan.client.cosmetic.Cosmetics.chestEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.legsEnabled = false;
   }

   private static void buildScenes(MinecraftClient mc) {
      // Let the renderer settle after the window resize (VulkanMod rebuilds its swapchain) before loading a world
      add("00_title_after_resize", () -> {});
      if (onboard) {
         buildOnboard(mc);
         return;
      }
      if (menuTest) {
         buildMenuTest(mc);
         return;
      }
      if (guiStyleTest) {
         buildGuiStyleTest(mc);
         return;
      }
      add("01_world_loading", () -> {
         // The test window is often not focused; don't let that open the pause menu
         mc.options.pauseOnLostFocus = false;
         mc.createIntegratedServerLoader().start("New World", () -> {});
      }, () -> {
         if (mc.world != null && mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) mc.setScreen(null);
         // Saved while dead (an earlier test): respawn first
         if (mc.player != null && mc.currentScreen instanceof net.minecraft.client.gui.screen.DeathScreen) {
            mc.player.requestRespawn();
            mc.setScreen(null);
         }
         return mc.world != null && mc.player != null && mc.currentScreen == null && mc.player.age > 100;
      });
      add("sc0_setup", () -> {
         mc.options.hudHidden = true;
         // World changes on the server's own thread: from this one they can race its mob spawning and crash it
         final java.util.UUID me = mc.player.getUuid();
         mc.getServer().execute(() -> {
            mc.getServer().getOverworld().setTimeOfDay(6000L);
            var sp = mc.getServer().getPlayerManager().getPlayer(me);
            if (sp != null) {
               for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
            }
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "kill @e[type=!player]");
         });
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = true;
         com.voidcyan.client.VoidCyanClient.customFov = 52;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = true;
         com.voidcyan.client.VoidCyanClient.freelookToggleMode = true;
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = false;
         // Alt-tabbing away would press the freelook key (Left Alt) and drop back to first person
         com.voidcyan.client.VoidCyanClient.freelookKey = 313;
         com.voidcyan.client.VoidCyanClient.preFreelookPerspective = net.minecraft.client.option.Perspective.THIRD_PERSON_BACK;
         com.voidcyan.client.VoidCyanClient.freelookPitch = 8.0F;
         com.voidcyan.client.VoidCyanClient.freelookActive = true;
         clearCosmetics();
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      if (moreTest) {
         MoreShotTest.build(mc);
         return;
      }
      if (newGui) {
         buildNewGui(mc);
         return;
      }
      if (gallery) {
         buildGallery(mc);
         return;
      }
      if (wingTest) {
         buildWingTest(mc);
         return;
      }
      if (custTest) {
         buildCustomizerTest(mc);
         return;
      }
      if (wheelTest) {
         buildWheelTest(mc);
         return;
      }
      if (previewTest) {
         buildPreviewTest(mc);
         return;
      }
      if (circleTest) {
         buildCircleTest(mc);
         return;
      }
      if (aura2Test) {
         buildAura2Test(mc);
         return;
      }
      if (auraTest) {
         buildAuraTest(mc);
         return;
      }
      if (fartTest) {
         buildFartTest(mc);
         return;
      }
      if (emoteTest) {
         buildEmoteTest(mc);
         return;
      }
      if (fixMode) {
         buildFix(mc);
         return;
      }
      // FPS pass: everything worn, from all round and from above and below (in the world, faces turned away from the camera
      // and the armor's insides are skipped), then the same outfit in the wardrobe
      final int[] all = {3, 0, -1, 3, 3, 3, 3, 11, 1, 5, 10, 0, 0, 0};
      final float[][] views = {{155, 8}, {25, 8}, {90, 8}, {270, 8}, {155, 55}, {25, -40}, {200, -65}};
      for (int i = 0; i < views.length + 1; i++) {
         final boolean gui = i == views.length;
         final float[] vw = gui ? views[0] : views[i];
         add("fp" + i + (gui ? "_wardrobe" : "_yaw" + (int)vw[0] + "_pitch" + (int)vw[1]), () -> {
            mc.options.hudHidden = !gui;
            com.voidcyan.client.VoidCyanClient.customFov = 40;
            clearCosmetics();
            com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
            for (int s = 0; s < all.length; s++) com.voidcyan.client.cosmetic.Outfit.set(s, all[s]);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            com.voidcyan.client.VoidCyanClient.freelookYaw = vw[0];
            com.voidcyan.client.VoidCyanClient.freelookPitch = vw[1];
            com.voidcyan.client.VoidCyanClient.freelookActive = !gui;
            if (gui && !(mc.currentScreen instanceof ClickGuiScreen)) {
               savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
               com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
               mc.setScreen(new ClickGuiScreen(null));
               ((ClickGuiScreen)mc.currentScreen).uiTestCosmetics(26);
               ((ClickGuiScreen)mc.currentScreen).uiTestStage(155.0F, false);
            }
            waitTicks = 0;
         }, () -> ++waitTicks > (gui ? 80 : 25));
      }
      add("fpz_done", () -> {
         clearCosmetics();
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // World: outfits from the front and the back, more capes from the back, then the World tab (top, then scrolled down)
      final int[][][] looks = {{{0, 32}, {3, 29}, {4, 27}, {7, 61}}, {{0, 30}, {7, 57}}, {{0, 33}, {7, 47}}, {{0, 34}, {7, 60}},
         {{0, 18}, {3, 30}, {7, 42}}, {{0, 31}, {7, 58}}, {{0, 35}, {7, 56}}, {{0, 36}, {7, 63}}};
      for (int i = 0; i < looks.length * 2; i++) {
         final int[][] look = looks[i / 2];
         final float yaw = i % 2 == 0 ? 155.0F : 25.0F;
         add("wd" + i / 2 + "_" + com.voidcyan.client.cosmetic.Outfit.name(look[0][0], look[0][1]).replace(' ', '_') + (i % 2 == 0 ? "_front" : "_back"), () -> {
            mc.options.hudHidden = true;
            com.voidcyan.client.VoidCyanClient.customFov = 34;
            clearCosmetics();
            com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
            for (int[] p : look) com.voidcyan.client.cosmetic.Outfit.set(p[0], p[1]);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            com.voidcyan.client.VoidCyanClient.freelookActive = true;
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
      }
      final int[] capes = {41, 43, 44, 45, 48, 52, 54, 55, 59, 62, 64};
      for (int cape : capes) {
         add("wc" + cape + "_" + com.voidcyan.client.cosmetic.Cosmetics.CAPES[cape].replace(' ', '_').replace('&', 'n'), () -> {
            clearCosmetics();
            com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.CAPE, cape);
            com.voidcyan.client.VoidCyanClient.freelookYaw = 15.0F;
            waitTicks = 0;
         }, () -> ++waitTicks > 25);
      }
      for (int i = 0; i < 2; i++) {
         final boolean down = i == 1;
         add("wg" + i + "_world_tab", () -> {
            clearCosmetics();
            com.voidcyan.client.cosmetic.Outfit.set(0, 32);
            com.voidcyan.client.cosmetic.Outfit.set(3, 29);
            com.voidcyan.client.cosmetic.Outfit.set(4, 27);
            com.voidcyan.client.cosmetic.Outfit.set(7, 57);
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            mc.options.hudHidden = false;
            if (!(mc.currentScreen instanceof ClickGuiScreen)) {
               savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
               com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
               mc.setScreen(new ClickGuiScreen(null));
            }
            ((ClickGuiScreen)mc.currentScreen).uiTestCosmetics(26);
            ((ClickGuiScreen)mc.currentScreen).uiTestStage(155.0F, down);
            waitTicks = 0;
         }, () -> ++waitTicks > (down ? 30 : 80));
      }
      add("wz_done", () -> {
         clearCosmetics();
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // Live previews at the top of HUD modules' settings (modules switched off, no combo, no effects: samples show),
      // the crosshair preview with the players crosshair on, then the HUD editor
      final java.util.List<java.util.function.Supplier<net.minecraft.client.gui.screen.Screen>> pv = java.util.List.of(
         () -> new FpsCounterSettingsScreen(null), () -> new KeystrokesSettingsScreen(null), () -> new PotionStatusSettingsScreen(null),
         () -> new ComboCounterSettingsScreen(null), () -> new InvHudSettingsScreen(null), () -> new CompassSettingsScreen(null),
         () -> new ArmorStatusSettingsScreen(null), () -> new NowPlayingSettingsScreen(null), () -> new CustomCrosshairSettingsScreen(null));
      for (int i = 0; i < pv.size(); i++) {
         final int n = i;
         add("pv" + n + "_preview", () -> {
            mc.options.hudHidden = false;
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            if (n == 0) {
               var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
               sp.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
               sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_CHESTPLATE));
               sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
               com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = false;
               com.voidcyan.client.VoidCyanClient.isKeystrokesEnabled = false;
               com.voidcyan.client.VoidCyanClient.isComboCounterEnabled = false;
               com.voidcyan.client.module.NowPlaying.enabled = false;
               com.voidcyan.client.module.CrosshairTargets.PLAYERS.enabled = true;
               com.voidcyan.client.VoidCyanClient.crosshairStyle = 0;
            }
            if (n == 1) {
               // W held and a few recent left clicks, to show the pressed look and the CPS line
               com.voidcyan.client.VoidCyanClient.pressedKeys.add(87);
               long t0 = System.currentTimeMillis();
               for (int c = 0; c < 4; c++) com.voidcyan.client.VoidCyanClient.leftClickTimestamps.add(t0 - c * 50L);
            }
            mc.setScreen(pv.get(n).get());
            waitTicks = 0;
         }, () -> ++waitTicks > 15);
      }
      add("pv9_editor", () -> {
         com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = true;
         com.voidcyan.client.VoidCyanClient.isCoordinatesEnabled = true;
         com.voidcyan.client.VoidCyanClient.isKeystrokesEnabled = true;
         com.voidcyan.client.VoidCyanClient.isArmorStatusEnabled = true;
         mc.setScreen(new EditHudScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("pv10_done", () -> {
         mc.setScreen(null);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // HUD panels' outlines up close (solid and see-through backgrounds), then the Target HUD settings with its preview
      add("th0_hud", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = true;
         com.voidcyan.client.VoidCyanClient.isCoordinatesEnabled = true;
         com.voidcyan.client.VoidCyanClient.isCpsEnabled = true;
         com.voidcyan.client.module.HudBox.style("FPS Counter").bgTransparency = 0;
         com.voidcyan.client.module.HudBox.style("Coordinates").bgTransparency = 50;
         com.voidcyan.client.module.HudBox.style("CPS").bgTransparency = 100;
         com.voidcyan.client.module.HudBox.style("CPS").roundness = 7;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("th1_settings", () -> {
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
         com.voidcyan.client.VoidCyanClient.isTargetHudEnabled = true;
         com.voidcyan.client.VoidCyanClient.targetHudShowArmor = true;
         com.voidcyan.client.VoidCyanClient.targetHudAboveHead = true;
         com.voidcyan.client.VoidCyanClient.targetHudAboveHeadScale = 1.0F;
         mc.setScreen(new TargetHudSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("th2_compact", () -> {
         com.voidcyan.client.VoidCyanClient.targetHudShowArmor = false;
         com.voidcyan.client.VoidCyanClient.targetHudAboveHead = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("th3_done", () -> {
         com.voidcyan.client.VoidCyanClient.targetHudShowArmor = true;
         mc.setScreen(null);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // Font in VoidCyan menus only: the click GUI in Inter, then chat/HUD and Minecraft's options in Minecraft's font; then everywhere again
      add("fo0_menu", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         com.voidcyan.client.util.ClientFonts.font = 1;
         com.voidcyan.client.util.ClientFonts.everywhere = false;
         mc.setScreen(new ClickGuiScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fo1_chat", () -> {
         mc.setScreen(null);
         mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("Menus only: chat keeps Minecraft's font"));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fo2_options", () -> {
         mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(null, mc.options));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fo3_everywhere", () -> {
         com.voidcyan.client.util.ClientFonts.everywhere = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fo4_done", () -> {
         com.voidcyan.client.util.ClientFonts.font = 0;
         mc.setScreen(null);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // The new sets from the front (Pumpkin King from the back too, with the coffin), the Halloween pets, a White Sun
      // transformation half way, the Spooky and Anime tabs, then the Cape Maker at a big GUI scale in the wide font
      final int[][] shots = {{10, -1, 155}, {11, -1, 155}, {12, -1, 155}, {13, -1, 155}, {13, com.voidcyan.client.cosmetic.Cosmetics.BACK_COFFIN, 25}};
      for (int i = 0; i < shots.length; i++) {
         final int set = shots[i][0], back = shots[i][1];
         final float yaw = shots[i][2];
         add("hw0_set" + set + (yaw < 90 ? "_back" : "_front"), () -> {
            clearCosmetics();
            com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
            com.voidcyan.client.cosmetic.SetParts.toggle(com.voidcyan.client.cosmetic.SetParts.SETS[set]);
            if (back >= 0) com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.BACK, back);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            com.voidcyan.client.VoidCyanClient.freelookYaw = yaw;
            com.voidcyan.client.VoidCyanClient.freelookActive = true;
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      final int[][] pets = {{30, com.voidcyan.client.cosmetic.Cosmetics.HAT_SPIDER, com.voidcyan.client.cosmetic.Cosmetics.BACK_BROOM}, {31, -1, -1}, {32, -1, -1}};
      for (int i = 0; i < pets.length; i++) {
         final int pet = pets[i][0], hat = pets[i][1], back = pets[i][2];
         add("hw1_pet" + pet, () -> {
            clearCosmetics();
            com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.PET, pet);
            if (hat >= 0) com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.HAT, hat);
            if (back >= 0) com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.BACK, back);
            com.voidcyan.client.VoidCyanClient.freelookYaw = 60.0F;
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("hw2_transform_mid", () -> {
         clearCosmetics();
         com.voidcyan.client.cosmetic.Transform.testFreeze = 0.62F;
         com.voidcyan.client.cosmetic.Transform.start(com.voidcyan.client.cosmetic.Transform.setTarget(10), false);
         com.voidcyan.client.VoidCyanClient.freelookYaw = 155.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      final int[][] guis = {{23, 100, 0}, {25, 100, 0}, {1, 150, 1}};
      for (int i = 0; i < guis.length; i++) {
         final int cat = guis[i][0], scale = guis[i][1], font = guis[i][2];
         final boolean first = i == 0;
         add("hw3_gui_cat" + cat, () -> {
            com.voidcyan.client.cosmetic.Transform.testFreeze = -1.0F;
            com.voidcyan.client.VoidCyanClient.freelookActive = false;
            mc.options.hudHidden = false;
            if (first) savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
            com.voidcyan.client.VoidCyanClient.clickGuiScale = scale / 100.0F;
            com.voidcyan.client.util.ClientFonts.font = font;
            mc.setScreen(new ClickGuiScreen(null));
            ((ClickGuiScreen)mc.currentScreen).uiTestCosmetics(cat);
            ((ClickGuiScreen)mc.currentScreen).uiTestStage(25.0F, false);
            waitTicks = 0;
         }, () -> ++waitTicks > (first ? 90 : 30));
      }
      add("hw4_done", () -> {
         clearCosmetics();
         mc.setScreen(null);
         com.voidcyan.client.util.ClientFonts.font = 0;
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      // Transform into Warden over a cowboy hat and cape, then back: half way (wings, pet, head gone), then done (hat and cape back)
      add("tb0_into", () -> {
         clearCosmetics();
         com.voidcyan.client.cosmetic.SkinChanger.enabled = false;
         com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.HAT, 3);
         com.voidcyan.client.cosmetic.Outfit.set(com.voidcyan.client.cosmetic.Outfit.CAPE, 0);
         com.voidcyan.client.cosmetic.Transform.testFreeze = -1.0F;
         com.voidcyan.client.cosmetic.Transform.start(com.voidcyan.client.cosmetic.Transform.setTarget(0), false);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         com.voidcyan.client.VoidCyanClient.freelookYaw = 150.0F;
         com.voidcyan.client.VoidCyanClient.freelookActive = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 85);
      add("tb1_back_mid", () -> {
         com.voidcyan.client.cosmetic.Transform.press(false);
         com.voidcyan.client.cosmetic.Transform.testFreeze = 0.56F;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("tb2_back_done", () -> {
         com.voidcyan.client.cosmetic.Transform.testFreeze = -1.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 85);
      add("sc2_done", () -> {
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         com.voidcyan.client.VoidCyanClient.customFov = 110;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      // 0: My Sets (two saved, one being renamed), 1-3: the Space, Spooky and Fairy themes, 4: Themes with High School, 5: Extras tabs
      for (int i = 0; i < 6; i++) {
         final int k = i;
         add("tb3_gui" + i, () -> {
            mc.options.hudHidden = false;
            if (!(mc.currentScreen instanceof ClickGuiScreen)) {
               savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
               com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
               mc.setScreen(new ClickGuiScreen(null));
            }
            ClickGuiScreen gui = (ClickGuiScreen)mc.currentScreen;
            if (k == 0) {
               clearCosmetics();
               com.voidcyan.client.cosmetic.SavedSets.LIST.clear();
               int[][] a = {{2, 3}, {3, 3}, {4, 3}, {6, 3}, {8, 14}, {9, 5}};
               for (int[] p : a) com.voidcyan.client.cosmetic.Outfit.set(p[0], p[1]);
               com.voidcyan.client.cosmetic.SavedSets.saveCurrent().name = "Space Cadet";
               clearCosmetics();
               int[][] b = {{0, 10}, {8, 11}, {10, 15}, {11, 10}};
               for (int[] p : b) com.voidcyan.client.cosmetic.Outfit.set(p[0], p[1]);
               var fairy = com.voidcyan.client.cosmetic.SavedSets.saveCurrent();
               clearCosmetics();
               com.voidcyan.client.cosmetic.SavedSets.toggle(com.voidcyan.client.cosmetic.SavedSets.LIST.get(0));
               gui.uiTestCosmetics(21);
               gui.uiTestRename(fairy.id);
            } else if (k <= 3) {
               gui.uiTestRename(-1);
               gui.uiTestCosmetics(21 + k);
            } else if (k == 4) {
               gui.uiTestCosmetics(18);
            } else {
               gui.uiTestExtras(0, null);
            }
            gui.uiTestStage(25.0F, false);
            waitTicks = 0;
         }, () -> ++waitTicks > 30);
      }
      // The font everywhere: Minecraft's own options screen and chat in Inter
      add("tb4_font", () -> {
         com.voidcyan.client.util.ClientFonts.font = 1;
         mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(null, mc.options));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("tb5_chat", () -> {
         mc.setScreen(null);
         mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("The font is used in chat too: The quick brown fox jumps over the lazy dog"));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      // The tab list in the font, at full size then at 60%
      for (int i = 0; i < 2; i++) {
         final float ts = i == 0 ? 1.0F : 0.6F;
         add("tb6_tab" + i, () -> {
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "scoreboard objectives add tabtest dummy");
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "scoreboard objectives setdisplay list tabtest");
            com.voidcyan.client.VoidCyanClient.tabListScale = ts;
            mc.options.playerListKey.setPressed(true);
            waitTicks = 0;
         }, () -> {
            mc.options.playerListKey.setPressed(true);
            return ++waitTicks > 15;
         });
      }
      // World lyrics with 3D Text at 40% and 160%, then Sky at 40%
      final int[][] ly = {{2, 40}, {2, 160}, {1, 40}};
      for (int i = 0; i < ly.length; i++) {
         final int place = ly[i][0], size = ly[i][1];
         final boolean first = i == 0;
         add("tb7_lyrics_" + (place == 2 ? "world" : "sky") + size, () -> {
            mc.options.playerListKey.setPressed(false);
            com.voidcyan.client.VoidCyanClient.tabListScale = 1.0F;
            mc.options.hudHidden = true;
            mc.player.setYaw(0.0F);
            mc.player.setPitch(place == 2 ? -5.0F : -28.0F);
            com.voidcyan.client.module.NowPlaying.enabled = true;
            com.voidcyan.client.module.NowPlaying.skyLyrics = true;
            com.voidcyan.client.module.NowPlaying.skySongIntro = false;
            com.voidcyan.client.module.NowPlaying.skyThroughBlocks = true;
            com.voidcyan.client.module.NowPlaying.sky3D = true;
            com.voidcyan.client.module.NowPlaying.skyFloat = false;
            com.voidcyan.client.module.NowPlaying.skyScatter = true;
            com.voidcyan.client.module.NowPlaying.skyLines = 1;
            com.voidcyan.client.module.NowPlaying.skyAnim = 0;
            com.voidcyan.client.module.NowPlaying.skyPlace = place;
            com.voidcyan.client.module.NowPlaying.skySize = size;
            if (first) lyricsT0 = fakeLyrics();
            waitTicks = 0;
         }, () -> {
            fakeLyrics(false);
            return ++waitTicks > 30;
         });
      }
      add("sc4_done", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         com.voidcyan.client.module.NowPlaying.skySize = 100;
         com.voidcyan.client.module.NowPlaying.skyPlace = 0;
         com.voidcyan.client.module.NowPlaying.sky3D = false;
         mc.options.hudHidden = false;
         com.voidcyan.client.util.ClientFonts.font = 0;
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("sh0_shulker_hover", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.VoidCyanClient.isShulkerPreviewEnabled = true;
         com.voidcyan.client.VoidCyanClient.shulkerPreviewNeedKey = false;
         var src = mc.getServer().getCommandSource().withPosition(mc.player.getEntityPos());
         mc.getServer().getCommandManager().parseAndExecute(src, "item replace entity @p hotbar.0 with minecraft:purple_shulker_box[minecraft:container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},{slot:4,item:{id:\"minecraft:golden_apple\",count:12}},{slot:13,item:{id:\"minecraft:totem_of_undying\",count:1}}]]");
         mc.getServer().getCommandManager().parseAndExecute(src, "gamemode survival @p");
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         waitTicks = 0;
      }, () -> {
         if (waitTicks == 5 && mc.player.isInCreativeMode() == false && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen)) mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
         if (mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen inv) {
            try {
               java.lang.reflect.Field fx = net.minecraft.client.gui.screen.ingame.HandledScreen.class.getDeclaredField("x");
               java.lang.reflect.Field fy = net.minecraft.client.gui.screen.ingame.HandledScreen.class.getDeclaredField("y");
               fx.setAccessible(true);
               fy.setAccessible(true);
               var slot = inv.getScreenHandler().slots.get(36);
               double scale = mc.getWindow().getScaleFactor();
               java.lang.reflect.Field mx = net.minecraft.client.Mouse.class.getDeclaredField("x");
               java.lang.reflect.Field my = net.minecraft.client.Mouse.class.getDeclaredField("y");
               mx.setAccessible(true);
               my.setAccessible(true);
               mx.setDouble(mc.mouse, (fx.getInt(inv) + slot.x + 8) * scale);
               my.setDouble(mc.mouse, (fy.getInt(inv) + slot.y + 8) * scale);
               if (waitTicks % 10 == 0) System.out.println("[PSTEST] mouse " + mc.mouse.getScaledX(mc.getWindow()) + "," + mc.mouse.getScaledY(mc.getWindow()) + " want " + (fx.getInt(inv) + slot.x + 8) + "," + (fy.getInt(inv) + slot.y + 8) + " scale " + scale + " stack " + slot.getStack());
            } catch (Exception e) {
               System.out.println("[PSTEST] mouse failed: " + e);
            }
         }
         return ++waitTicks > 30;
      });
      add("sh1_done", () -> {
         mc.setScreen(null);
         mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), "gamemode creative @a");
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      add("fn0_hidden_nametag", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.isNickHiderEnabled = true;
         com.voidcyan.client.VoidCyanClient.nickHiderReplacementName = "Hidden";
         com.voidcyan.client.VoidCyanClient.nickHiderUseCustomColor = true;
         com.voidcyan.client.VoidCyanClient.nickHiderColor = 0xFF55FF;
         mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("<" + mc.getSession().getUsername() + "> hello from " + mc.getSession().getUsername()));
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = true;
         com.voidcyan.client.VoidCyanClient.freelookToggleMode = true;
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = true;
         com.voidcyan.client.VoidCyanClient.freelookYaw = 180.0F;
         com.voidcyan.client.VoidCyanClient.freelookPitch = 10.0F;
         com.voidcyan.client.VoidCyanClient.freelookActive = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fn1_done", () -> {
         com.voidcyan.client.VoidCyanClient.isNickHiderEnabled = false;
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      add("ls0_sky_user", () -> {
         mc.options.hudHidden = true;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-28.0F);
         com.voidcyan.client.module.NowPlaying.enabled = true;
         com.voidcyan.client.module.NowPlaying.skyLyrics = true;
         com.voidcyan.client.module.NowPlaying.skySongIntro = false;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = true;
         com.voidcyan.client.module.NowPlaying.sky3D = true;
         com.voidcyan.client.module.NowPlaying.skyFloat = false;
         com.voidcyan.client.module.NowPlaying.skyScatter = true;
         com.voidcyan.client.module.NowPlaying.skyHighlight = true;
         com.voidcyan.client.module.NowPlaying.skyThemeColor = true;
         com.voidcyan.client.module.NowPlaying.skyLines = 1;
         com.voidcyan.client.module.NowPlaying.skyAnim = 0;
         com.voidcyan.client.module.NowPlaying.skyPlace = 1;
         lyricsT0 = fakeLyrics();
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 40;
      });
      add("lw0_world", () -> {
         com.voidcyan.client.module.NowPlaying.skyPlace = 2;
         mc.player.setPitch(-5.0F);
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 30;
      });
      add("lw1_turned_early", () -> {
         mc.player.setYaw(70.0F);
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 2;
      });
      add("lw2_turned_later", () -> {
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 110;
      });
      add("lw3_done", () -> {
         com.voidcyan.client.module.NowPlaying.skyPlace = 0;
         com.voidcyan.client.module.NowPlaying.enabled = false;
         mc.player.setYaw(0.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("nt0_holograms", () -> {
         mc.options.hudHidden = false;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-10.0F);
         var src = mc.getServer().getCommandSource().withPosition(mc.player.getEntityPos());
         mc.getServer().getCommandManager().parseAndExecute(src, "summon text_display ~-1 ~2.2 ~4 {text:\"\u00a7bRival\",billboard:\"center\"}");
         mc.getServer().getCommandManager().parseAndExecute(src, "summon armor_stand ~1.5 ~ ~4 {CustomName:\"Rival\",CustomNameVisible:1b,NoGravity:1b}");
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("nt1_nicked", () -> {
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = true;
         com.voidcyan.client.VoidCyanClient.peerNickMode = 0;
         com.voidcyan.client.VoidCyanClient.peerNicknames = "Rival=Bestie";
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("nt2_done", () -> {
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("pd0_pet_dropdown", () -> {
         mc.options.hudHidden = false;
         PetSettingsScreen s = new PetSettingsScreen(null);
         mc.setScreen(s);
         waitTicks = 0;
      }, () -> {
         if (waitTicks == 5 && mc.currentScreen instanceof PetSettingsScreen s) s.uiTestScrollDropdown(true, 0);
         return ++waitTicks > 30;
      });
      add("pd1_done", () -> {
         mc.setScreen(null);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      if (false) {
      add("fl0_own_nametag", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         clearCosmetics();
         com.voidcyan.client.VoidCyanClient.isFreelookEnabled = true;
         com.voidcyan.client.VoidCyanClient.freelookToggleMode = true;
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = true;
         com.voidcyan.client.VoidCyanClient.freelookYaw = 180.0F;
         com.voidcyan.client.VoidCyanClient.freelookPitch = 10.0F;
         com.voidcyan.client.VoidCyanClient.freelookActive = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fl1_off", () -> {
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 6);
      add("fl2_done", () -> {
         com.voidcyan.client.VoidCyanClient.freelookActive = false;
         com.voidcyan.client.VoidCyanClient.freelookShowOwnNametag = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      }
      if (false) {
      add("nk0_everyone", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(10.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.spawn("Rival");
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = true;
         com.voidcyan.client.VoidCyanClient.peerNickMode = 1;
         com.voidcyan.client.VoidCyanClient.peerNickEveryone = "lol";
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("nk1_players", () -> {
         com.voidcyan.client.VoidCyanClient.peerNickMode = 0;
         com.voidcyan.client.VoidCyanClient.peerNicknames = "Rival=Bestie";
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("nk2_wings", () -> {
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.VoidCyanClient.isPeerNickEnabled = false;
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setPitch(0.0F);
         clearCosmetics();
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 9;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("nk3_wings_b", () -> waitTicks = 0, () -> ++waitTicks > 17);
      }
      if (true) {
      add("ly0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-28.0F);
         com.voidcyan.client.module.NowPlaying.enabled = true;
         com.voidcyan.client.module.NowPlaying.skyLyrics = true;
         com.voidcyan.client.module.NowPlaying.skySongIntro = false;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = false;
         com.voidcyan.client.module.NowPlaying.sky3D = true;
         com.voidcyan.client.module.NowPlaying.skyScatter = true;
         com.voidcyan.client.module.NowPlaying.skyLines = 1;
         lyricsT0 = fakeLyrics();
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 40;
      });
      final int[][] places = {{2, 0}, {2, 35}, {1, 0}, {1, 35}, {0, 35}};
      for (int[] pl : places) {
         add("lp_place" + pl[0] + "_yaw" + pl[1], () -> {
            com.voidcyan.client.module.NowPlaying.skyAnim = 0;
            com.voidcyan.client.module.NowPlaying.skyPlace = pl[0];
            mc.player.setYaw(pl[1]);
            mc.player.setPitch(pl[0] == 2 ? -5.0F : -28.0F);
            waitTicks = 0;
         }, () -> {
            fakeLyrics(false);
            return ++waitTicks > 30;
         });
      }
      add("lp_done", () -> {
         com.voidcyan.client.module.NowPlaying.skyPlace = 0;
         com.voidcyan.client.module.NowPlaying.enabled = false;
         mc.player.setYaw(0.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      for (int i : new int[]{0, 4}) {
         final int anim = i;
         for (int phase = 0; phase < 2; phase++) {
            final boolean mid = phase == 0;
            add("ly1_anim" + anim + (mid ? "_mid" : "_rest"), () -> {
               com.voidcyan.client.module.NowPlaying.skyAnim = anim;
               waitTicks = 0;
            }, () -> {
               fakeLyrics(false);
               if (mid) freezeLyricChange(130L);
               return ++waitTicks > 10;
            });
         }
      }
      add("ly2_flat", () -> {
         com.voidcyan.client.module.NowPlaying.sky3D = false;
         com.voidcyan.client.module.NowPlaying.skyAnim = 4;
         waitTicks = 0;
      }, () -> {
         fakeLyrics(false);
         return ++waitTicks > 10;
      });
      add("ly3_done", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         com.voidcyan.client.module.NowPlaying.sky3D = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      }
      add("st_icons", () -> {
         java.nio.file.Path dir = mc.runDirectory.toPath().resolve("screenshots");
         com.voidcyan.client.cosmetic.CosmeticTextures.iconDump = dir;
         for (int i = 0; i < 10; i++) com.voidcyan.client.cosmetic.CosmeticTextures.petIcon(4 + 14 + i);
         for (int i = 0; i < com.voidcyan.client.cosmetic.SetParts.SETS.length; i++) com.voidcyan.client.cosmetic.CosmeticTextures.setIcon(i);
         com.voidcyan.client.cosmetic.CosmeticTextures.nineTailsIcon();
         com.voidcyan.client.cosmetic.CosmeticTextures.iconDump = null;
      });
      add("st0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         clearCosmetics();
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      for (int i = 0; i < com.voidcyan.client.cosmetic.SetParts.SETS.length; i++) {
         final int s = i;
         add("st1_set" + s + "_front", () -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            clearCosmetics();
            com.voidcyan.client.cosmetic.SetParts.toggle(com.voidcyan.client.cosmetic.SetParts.SETS[s]);
            com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
            waitTicks = 0;
         }, () -> ++waitTicks > 10);
         add("st1_set" + s + "_back", () -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            waitTicks = 0;
         }, () -> ++waitTicks > 6);
      }
      if (true) return;
      for (int i = 0; i < 10; i++) {
         final int c = 4 + 14 + i;
         add("st2_pet" + i, () -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            mc.player.setPitch(20.0F);
            clearCosmetics();
            com.voidcyan.client.cosmetic.Cosmetics.petSpot = 1;
            com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = true;
            com.voidcyan.client.cosmetic.Cosmetics.companionStyle = c;
            waitTicks = 0;
         }, () -> ++waitTicks > 12);
      }
      final int[] cats = {17, 4, 11};
      for (int i = 0; i < cats.length; i++) {
         final int cat = cats[i];
         add("st3_wardrobe" + i, () -> {
            mc.options.hudHidden = false;
            mc.player.setPitch(0.0F);
            if (!(mc.currentScreen instanceof ClickGuiScreen)) {
               savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
               com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
               mc.setScreen(new ClickGuiScreen(null));
            }
            ((ClickGuiScreen)mc.currentScreen).uiTestCosmetics(cat);
            waitTicks = 0;
         }, () -> ++waitTicks > 40);
      }
      add("st4_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("cp0_export", () -> {
         // Writes each new cape's painted texture to run/screenshots/cape_N.png
         try {
            java.lang.reflect.Method m = com.voidcyan.client.cosmetic.CosmeticTextures.class.getDeclaredMethod("paintCape", int.class, int.class, int.class, int.class, boolean.class);
            m.setAccessible(true);
            for (int st = 16; st < com.voidcyan.client.cosmetic.Cosmetics.CAPES.length; st++) {
               net.minecraft.client.texture.NativeImage img = (net.minecraft.client.texture.NativeImage)m.invoke(null, st, 0, 0, 0, true);
               img.writeTo(new File(mc.runDirectory, "screenshots/cape_" + st + ".png").toPath());
               img.close();
            }
         } catch (Exception e) {
            System.out.println("[CAPETEST] " + e);
         }
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(10.0F);
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.backEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.capeEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.capeStyle = 24;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("cp1_starry", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.capeStyle = 18;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      if (true) return;
      add("kw0_wardrobe", () -> {
         com.voidcyan.client.module.KillEffects.enabled = true;
         com.voidcyan.client.module.KillEffects.effect = 12;
         savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
         com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(8);
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("kw1_fw_b", () -> waitTicks = 0, () -> ++waitTicks > 7);
      add("kw1_fw_c", () -> waitTicks = 0, () -> ++waitTicks > 9);
      add("kw1_fw_d", () -> waitTicks = 0, () -> ++waitTicks > 11);
      add("kw2_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("kx0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.requestTeleport(0.5, 200, -4.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-15.0F);
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
         com.voidcyan.client.module.KillEffects.enabled = true;
         waitTicks = 0;
      }, () -> ++waitTicks >= 30);
      add("kx12_firework_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 12;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.5F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx12_firework_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx12_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx13_lightning_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 13;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.25F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx13_lightning_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.2F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx13_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx14_matrix_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 14;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.5F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx14_matrix_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.2F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx14_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx15_tornado_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 15;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.9F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx15_tornado_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.6F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx15_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx16_melt_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 16;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.8F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx16_melt_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.8F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx16_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx17_confetti_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 17;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.5F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx17_confetti_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.4F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx17_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx18_explosion_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 18;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.45F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx18_explosion_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 0.8F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx18_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx19_glitch_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 19;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.4F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx19_glitch_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.3F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx19_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx20_inferno_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 20;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.9F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx20_inferno_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.6F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx20_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx21_bubbles_a", () -> {
         com.voidcyan.client.module.KillEffects.testTime = -1.0F;
         com.voidcyan.client.module.KillEffects.effect = 21;
         com.voidcyan.client.module.KillEffects.preview();
         com.voidcyan.client.module.KillEffects.testTime = 0.8F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx21_bubbles_b", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.6F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("kx21_clear", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 99.0F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 2);
      add("kx9_done", () -> com.voidcyan.client.module.KillEffects.testTime = -1.0F);
      if (true) return;
      add("b0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         for (int x = -3; x <= 3; x++) for (int y = 200; y <= 240; y++) for (int z = 4; z <= 15; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, y, z), net.minecraft.block.Blocks.AIR.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.requestTeleport(0.5, 200, -4.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-12.0F);
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
         com.voidcyan.client.module.KillEffects.enabled = true;
         com.voidcyan.client.module.KillEffects.effect = com.voidcyan.client.module.KillEffects.BEAM;
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 30) {
            // Preview 3 blocks ahead of a spot 4 blocks further back, so the whole column is in view
            com.voidcyan.client.module.KillEffects.preview();
         }
         return waitTicks >= 30;
      });
      add("b1_early", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 0.5F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b2_rising", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 1.6F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b3_burst", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 2.85F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b4_gone", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 3.08F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b5_light_left", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 3.3F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b6_fading", () -> {
         com.voidcyan.client.module.KillEffects.testTime = 3.65F;
         waitTicks = 0;
      }, () -> ++waitTicks >= 3);
      add("b7_end", () -> com.voidcyan.client.module.KillEffects.testTime = -1.0F);
      if (true) return;
      add("sp0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(20.0F);
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.handsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.bootsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("sp1_shoulder_steve", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("sp1_shoulder_pig", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("sp1_shoulder_angel", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 9;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("sp1_shoulder_shulker", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 8;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("sp2_shoulder_chestplate", () -> {
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("sp3_legs_bee", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 0;
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 12;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("sp4_wardrobe_shoulder", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 1;
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 5;
         savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
         com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(4);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("sp5_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         com.voidcyan.client.cosmetic.Cosmetics.petSpot = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("wd0_companions", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 5;
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 9;
         savedGuiScale = com.voidcyan.client.VoidCyanClient.clickGuiScale;
         com.voidcyan.client.VoidCyanClient.clickGuiScale = 1.0F;
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(4);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("wd1_wings", () -> {
         if (mc.currentScreen instanceof ClickGuiScreen gui) gui.uiTestCosmetics(3);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("wd2_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.VoidCyanClient.clickGuiScale = savedGuiScale;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("pw0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(15.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.cosmetic.Cosmetics.handsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.bootsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.capeEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.backEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.wingFlap = 0.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("pw_wing9", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 9;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing10", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 10;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing11", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 11;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing12", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 12;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing13", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 13;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing14", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 14;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing15", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 15;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing16", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 16;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing17", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 17;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pw_wing18", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingStyle = 18;
         waitTicks = 0;
      }, () -> ++waitTicks > 8);
      add("pp0_pets", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = true;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(22.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 5);
      add("pp_pet4", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet5", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet6", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 6;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet7", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 7;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet8", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 8;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet9", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 9;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet10", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 10;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet11", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 11;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet12", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 12;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet13", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 13;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet14", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 14;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet15", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 15;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet16", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 16;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp_pet17", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.companionStyle = 17;
         waitTicks = 0;
      }, () -> ++waitTicks > 14);
      add("pp9_wardrobe_companions", () -> {
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(4);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("pp9_wardrobe_wings", () -> {
         if (mc.currentScreen instanceof ClickGuiScreen gui) gui.uiTestCosmetics(3);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("pp9_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.cosmetic.Cosmetics.wingFlap = 1.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("ct0_setup", () -> {
         mc.options.hudHidden = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ENDER_PEARL, 16));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING));
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(14.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.copyCosmetics = false;
         com.voidcyan.client.VoidCyanClient.isTargetHudEnabled = true; com.voidcyan.client.VoidCyanClient.targetHudX = 250; com.voidcyan.client.VoidCyanClient.targetHudY = 160;
         com.voidcyan.client.VoidCyanClient.targetHudShowEnemyCrucials = true; com.voidcyan.client.VoidCyanClient.enemyCrucialsHudX = 116; com.voidcyan.client.VoidCyanClient.enemyCrucialsHudY = 150;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("ct1_counts", () -> {
         com.voidcyan.client.module.FakePlayers.spawn("Counter");
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 30 && mc.targetedEntity instanceof net.minecraft.entity.player.PlayerEntity p) {
            System.out.println("[COUNTTEST] pearls=" + com.voidcyan.client.module.TargetHudRenderer.getTrackedItemCount(p, net.minecraft.item.Items.ENDER_PEARL)
               + " totems=" + com.voidcyan.client.module.TargetHudRenderer.getTrackedItemCount(p, net.minecraft.item.Items.TOTEM_OF_UNDYING)
               + " countItemPearls=" + com.voidcyan.client.module.TargetHudRenderer.countItem(p, net.minecraft.item.Items.ENDER_PEARL));
         }
         return waitTicks > 30;
      });
      add("ct2_done", () -> {
         com.voidcyan.client.module.FakePlayers.clear();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("lb0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, 199, z), net.minecraft.block.Blocks.SMOOTH_STONE.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         sp.getAbilities().flying = false;
         sp.sendAbilitiesUpdate();
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         sp.clearStatusEffects();
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(28.0F);
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.capeEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.backEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.auraEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = false;
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = false;
         com.voidcyan.client.cosmetic.Cosmetics.handsEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.bootsEnabled = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("lb1_style0", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 0;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style1", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 1;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style2", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 2;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style3", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 3;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 3;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style4", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 4;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style5", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 5;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style6", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 6;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 6;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style7", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 7;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 7;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb1_style8", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 8;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 8;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("lb2_first_person_fire", () -> {
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         // F1 hides the first-person hand too
         mc.options.hudHidden = false;
         mc.player.setPitch(20.0F);
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("lb3_first_person_hook", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("lb4_with_armor", () -> {
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_LEGGINGS));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BOOTS));
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setPitch(28.0F);
         com.voidcyan.client.cosmetic.Cosmetics.handsStyle = 4;
         com.voidcyan.client.cosmetic.Cosmetics.bootsStyle = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("lb5_wardrobe_hands", () -> {
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(12);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("lb6_wardrobe_boots", () -> {
         if (mc.currentScreen instanceof ClickGuiScreen gui) gui.uiTestCosmetics(13);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("lb7_done", () -> {
         mc.setScreen(null);
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("hud0_setup", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, 199, z), net.minecraft.block.Blocks.SMOOTH_STONE.getDefaultState());
         for (int y = 200; y <= 236; y++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, y, 14), net.minecraft.block.Blocks.AIR.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         sp.getAbilities().flying = false;
         sp.sendAbilitiesUpdate();
         sp.setHealth(20.0F);
         net.minecraft.item.ItemStack helm = new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET);
         helm.setDamage(helm.getMaxDamage() * 7 / 10);
         net.minecraft.item.ItemStack legs = new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_LEGGINGS);
         legs.setDamage(legs.getMaxDamage() * 4 / 10);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, helm);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, legs);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BOOTS));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_SWORD));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING));
         sp.getInventory().setStack(8, new net.minecraft.item.ItemStack(net.minecraft.item.Items.GOLDEN_APPLE, 12));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 2400, 1));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 900, 0));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.REGENERATION, 160, 1));
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.FIRE_RESISTANCE, 6000, 0));
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(14.0F);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = false;
         com.voidcyan.client.VoidCyanClient.isDeathInfoEnabled = false;
         com.voidcyan.client.VoidCyanClient.attackIndicatorEnabled = false;
         com.voidcyan.client.module.FakePlayers.copyCosmetics = false;
         com.voidcyan.client.VoidCyanClient.isFpsCounterEnabled = true; com.voidcyan.client.VoidCyanClient.fpsCounterX = 8; com.voidcyan.client.VoidCyanClient.fpsCounterY = 8; com.voidcyan.client.VoidCyanClient.fpsCounterScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.isCoordinatesEnabled = true; com.voidcyan.client.VoidCyanClient.coordinatesX = 8; com.voidcyan.client.VoidCyanClient.coordinatesY = 32; com.voidcyan.client.VoidCyanClient.coordinatesScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.isCpsEnabled = true; com.voidcyan.client.VoidCyanClient.cpsX = 8; com.voidcyan.client.VoidCyanClient.cpsY = 56; com.voidcyan.client.VoidCyanClient.cpsScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.isPingDisplayEnabled = true; com.voidcyan.client.VoidCyanClient.pingDisplayX = 8; com.voidcyan.client.VoidCyanClient.pingDisplayY = 80;
         com.voidcyan.client.VoidCyanClient.isReachDisplayEnabled = true; com.voidcyan.client.VoidCyanClient.reachDisplayX = 8; com.voidcyan.client.VoidCyanClient.reachDisplayY = 104;
         com.voidcyan.client.VoidCyanClient.isSpeedDisplayEnabled = true; com.voidcyan.client.VoidCyanClient.speedDisplayX = 8; com.voidcyan.client.VoidCyanClient.speedDisplayY = 128;
         com.voidcyan.client.VoidCyanClient.isTotemCounterEnabled = true; com.voidcyan.client.VoidCyanClient.totemCounterX = 8; com.voidcyan.client.VoidCyanClient.totemCounterY = 152;
         com.voidcyan.client.VoidCyanClient.isTpsDisplayEnabled = true; com.voidcyan.client.VoidCyanClient.tpsDisplayX = 8; com.voidcyan.client.VoidCyanClient.tpsDisplayY = 176;
         com.voidcyan.client.VoidCyanClient.isPotionStatusEnabled = true; com.voidcyan.client.VoidCyanClient.potionStatusStyle = 0; com.voidcyan.client.VoidCyanClient.potionStatusOrientation = 1; com.voidcyan.client.VoidCyanClient.potionStatusX = 360; com.voidcyan.client.VoidCyanClient.potionStatusY = 8; com.voidcyan.client.VoidCyanClient.potionStatusScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.isTargetHudEnabled = true; com.voidcyan.client.VoidCyanClient.targetHudX = 250; com.voidcyan.client.VoidCyanClient.targetHudY = 160; com.voidcyan.client.VoidCyanClient.targetHudScale = 1.0F;
         com.voidcyan.client.VoidCyanClient.targetHudShowArmor = true; com.voidcyan.client.VoidCyanClient.targetHudShowArmorDurability = true; com.voidcyan.client.VoidCyanClient.targetHudAboveHead = true;
         com.voidcyan.client.VoidCyanClient.targetHudShowEnemyCrucials = true; com.voidcyan.client.VoidCyanClient.enemyCrucialsHudX = 116; com.voidcyan.client.VoidCyanClient.enemyCrucialsHudY = 150; com.voidcyan.client.VoidCyanClient.enemyCrucialsHudScale = 1.0F;
         for (String m : new String[]{"FPS Counter", "Coordinates", "CPS", "Ping Display", "ReachDisplay", "SpeedDisplay", "TotemCounter", "TPS Display"}) {
            com.voidcyan.client.module.HudBox.style(m).bgTransparency = 15;
            com.voidcyan.client.module.HudBox.style(m).border = true;
            com.voidcyan.client.module.HudBox.style(m).borderTheme = true;
         }
         com.voidcyan.client.module.FakePlayers.clear();
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("hud1_card", () -> {
         com.voidcyan.client.module.FakePlayers.spawn("Rival");
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("hud2_hit", () -> {
         if (mc.targetedEntity != null) {
            mc.interactionManager.attackEntity(mc.player, mc.targetedEntity);
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
         }
         waitTicks = 0;
      }, () -> {
         try {
            Class<?> c = com.voidcyan.client.module.TargetHudRenderer.class;
            // Hold the damage trail and the hit flash open so the screenshot catches them
            java.lang.reflect.Field hold = c.getDeclaredField("lagHoldUntil");
            hold.setAccessible(true);
            hold.setLong(null, System.currentTimeMillis() + 10_000L);
            if (mc.targetedEntity instanceof net.minecraft.entity.LivingEntity le) le.hurtTime = 7;
            java.lang.reflect.Field sh = c.getDeclaredField("shownHealth"), lg = c.getDeclaredField("lagHealth"), hf = c.getDeclaredField("healthFor");
            sh.setAccessible(true); lg.setAccessible(true); hf.setAccessible(true);
            var t = com.voidcyan.client.module.TargetHudRenderer.getCurrentTarget();
            System.out.println("[HUDTEST] tick " + waitTicks + " shown=" + sh.get(null) + " lag=" + lg.get(null) + " for=" + hf.get(null)
               + " target=" + (t == null ? "null" : t.getId() + " hp=" + t.getHealth() + " hurt=" + t.hurtTime) + " hudFps=" + com.voidcyan.client.OptimizeManager.hudFpsLimit);
         } catch (Exception e) {
            System.out.println("[HUDTEST] " + e);
         }
         return ++waitTicks > 3;
      });
      add("hud3_trail", () -> {
         waitTicks = 0;
      }, () -> ++waitTicks > 9);
      add("hud4_settled", () -> {
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("hud5_tiles", () -> {
         com.voidcyan.client.VoidCyanClient.potionStatusOrientation = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 5);
      add("hud6_no_background", () -> {
         for (String m : new String[]{"FPS Counter", "Coordinates", "CPS", "Ping Display", "ReachDisplay", "SpeedDisplay", "TotemCounter", "TPS Display"}) com.voidcyan.client.module.HudBox.style(m).bgTransparency = 100;
         com.voidcyan.client.VoidCyanClient.potionStatusOrientation = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 5);
      add("hud7_settings", () -> {
         mc.setScreen(new TargetHudSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("hud8_cleanup", () -> {
         mc.setScreen(null);
         com.voidcyan.client.module.FakePlayers.clear();
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("ly0_setup", () -> {
         mc.options.hudHidden = true;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.requestTeleport(0.5, 200, 0.9);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-28.0F);
         for (int y = 200; y <= 236; y++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, y, 14), net.minecraft.block.Blocks.STONE.getDefaultState());
         com.voidcyan.client.module.NowPlaying.skyLyrics = true;
         com.voidcyan.client.module.NowPlaying.skySongIntro = true;
         com.voidcyan.client.module.NowPlaying.skyShadow = true;
         com.voidcyan.client.module.NowPlaying.skySize = 300;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = false;
         com.voidcyan.client.module.NowPlaying.enabled = true;
         fakeTrack();
         waitTicks = 0;
      }, () -> {
         fakeTrack();
         return ++waitTicks > 40;
      });
      add("ly1_through", () -> {
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = true;
         fakeTrack();
         waitTicks = 0;
      }, () -> {
         fakeTrack();
         return ++waitTicks > 10;
      });
      add("ly2_cleanup", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         com.voidcyan.client.module.NowPlaying.skySize = 100;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("ps0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, 199, z), net.minecraft.block.Blocks.SMOOTH_STONE.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         sp.getAbilities().flying = false;
         sp.sendAbilitiesUpdate();
         for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(12.0F);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = false;
         com.voidcyan.client.module.FakePlayers.copyCosmetics = false;
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = true;
         com.voidcyan.client.VoidCyanClient.playerShaderRainbow = false;
         com.voidcyan.client.VoidCyanClient.playerShaderColor = 0x3CE6FF;
         com.voidcyan.client.module.PlayerShaderFill.style = 1;
         com.voidcyan.client.module.PlayerShaderFill.mode = 0;
         com.voidcyan.client.module.PlayerShaderFill.transparency = 10;
         com.voidcyan.client.module.PlayerShaderFill.patternSize = 100;
         com.voidcyan.client.module.PlayerShaderFill.fade = true;
         com.voidcyan.client.module.PlayerShaderFill.animated = true;
         com.voidcyan.client.module.PlayerShaderFill.outline = true;
         com.voidcyan.client.module.PlayerShaderFill.ownColor = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("ps0b_spawn", () -> {
         com.voidcyan.client.module.FakePlayers.clear();
         com.voidcyan.client.module.FakePlayers.spawn("Shader");
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).requestTeleport(0.5, 200, 0.9);
         mc.player.setPitch(10.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("ps1_3d_style1", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style2", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style3", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 3;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style4", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style5", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style6", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 6;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style7", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 7;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps1_3d_style8", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 8;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps2_2d_diamonds", () -> {
         com.voidcyan.client.module.PlayerShaderFill.mode = 1;
         com.voidcyan.client.module.PlayerShaderFill.style = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps2_2d_galaxy", () -> {
         com.voidcyan.client.module.PlayerShaderFill.style = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps3_own_color", () -> {
         com.voidcyan.client.module.PlayerShaderFill.mode = 0;
         com.voidcyan.client.module.PlayerShaderFill.style = 1;
         com.voidcyan.client.module.PlayerShaderFill.ownColor = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps4_glow", () -> {
         com.voidcyan.client.module.PlayerShaderFill.ownColor = false;
         com.voidcyan.client.module.PlayerShaderFill.style = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 12);
      add("ps5_font", () -> {
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = false;
         mc.options.hudHidden = false;
         mc.options.getGuiScale().setValue(3);
         mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("5 2 \u00dch 60 (feat. Yeat) \u00c4\u00d6\u00dc \u00e4\u00f6\u00fc \u00e9\u00e8 \u00f1 \u00e7"));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("ps6_lyrics_behind", () -> {
         mc.options.hudHidden = true;
         for (int y = 200; y <= 236; y++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, y, 14), net.minecraft.block.Blocks.STONE.getDefaultState());
         com.voidcyan.client.module.FakePlayers.clear();
         mc.player.setYaw(0.0F);
         mc.player.setPitch(-28.0F);
         com.voidcyan.client.module.NowPlaying.skyLyrics = true;
         com.voidcyan.client.module.NowPlaying.skySongIntro = true;
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = false;
         com.voidcyan.client.module.NowPlaying.enabled = true;
         fakeTrack();
         waitTicks = 0;
      }, () -> {
         fakeTrack();
         return ++waitTicks > 40;
      });
      add("ps7_lyrics_through", () -> {
         com.voidcyan.client.module.NowPlaying.skyThroughBlocks = true;
         fakeTrack();
         waitTicks = 0;
      }, () -> {
         fakeTrack();
         return ++waitTicks > 15;
      });
      add("ps8_cleanup", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 2);
      if (true) return;
      add("fp0_setup", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, 199, z), net.minecraft.block.Blocks.SMOOTH_STONE.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         sp.getAbilities().flying = false;
         sp.sendAbilitiesUpdate();
         sp.setHealth(20.0F);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_LEGGINGS));
         sp.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BOOTS));
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(12.0F);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 3;
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      add("fp1_spawned", () -> {
         mc.player.networkHandler.sendChatCommand("fakeplayer");
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 30) {
            int n = 0;
            for (var p : mc.world.getPlayers()) if (com.voidcyan.client.module.FakePlayers.isFake(p)) n++;
            System.out.println("[FPTEST] fakes in world=" + n + " targeted=" + (mc.targetedEntity == null ? "none" : mc.targetedEntity.getName().getString())
               + " fakeTarget=" + com.voidcyan.client.module.FakePlayers.isFake(mc.targetedEntity));
         }
         return waitTicks > 30;
      });
      add("fp2_hit", () -> {
         var t = mc.targetedEntity;
         if (t != null) {
            mc.interactionManager.attackEntity(mc.player, t);
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
         }
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 3 && mc.targetedEntity instanceof net.minecraft.entity.LivingEntity le)
            System.out.println("[FPTEST] after hit health=" + le.getHealth() + " hurtTime=" + le.hurtTime + " myHits=" + com.voidcyan.client.VoidCyanClient.sessionHits);
         return waitTicks > 3;
      });
      add("fp3_pop", () -> {
         waitTicks = 0;
      }, () -> {
         ++waitTicks;
         if (waitTicks == 25 && mc.targetedEntity instanceof net.minecraft.entity.LivingEntity le) {
            le.setHealth(1.0F);
            mc.interactionManager.attackEntity(mc.player, le);
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            System.out.println("[FPTEST] after lethal hit health=" + le.getHealth() + " pops=" + com.voidcyan.client.module.TargetHudRenderer.getTotemPops((net.minecraft.entity.player.PlayerEntity)le));
         }
         return waitTicks > 31;
      });
      add("fp4_third_person", () -> {
         mc.player.networkHandler.sendChatCommand("fakeplayer spawn Steve2");
         mc.player.networkHandler.sendChatCommand("fake player move");
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setPitch(25.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 50);
      add("fp5_sneak", () -> {
         mc.player.networkHandler.sendChatCommand("fakeplayer move");
         mc.player.networkHandler.sendChatCommand("fake player sneak");
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setPitch(20.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fp6_clear", () -> {
         mc.player.networkHandler.sendChatCommand("fakeplayer clear");
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 10) {
            int n = 0;
            for (var p : mc.world.getPlayers()) if (com.voidcyan.client.module.FakePlayers.isFake(p)) n++;
            System.out.println("[FPTEST] after clear fakes=" + n + " players=" + mc.world.getPlayers().size());
         }
         return waitTicks > 10;
      });
      if (true) return;
      add("fa0_setup", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(x, 199, z), net.minecraft.block.Blocks.SMOOTH_STONE.getDefaultState());
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.getAbilities().flying = false;
         sp.sendAbilitiesUpdate();
         sp.requestTeleport(0.5, 200, 0.5);
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(18.0F);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.forceSize = 1.0F;
         com.voidcyan.client.cosmetic.Cosmetics.forceTransparency = 15;
         com.voidcyan.client.cosmetic.Cosmetics.forceSpeed = 1.0F;
         com.voidcyan.client.cosmetic.Cosmetics.forceCosmeticColor = false;
         com.voidcyan.client.VoidCyanClient.isPlayerEffectEnabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fa01_style0", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa02_style1", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa03_style2", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 2;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa04_style3", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 3;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa05_style4", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 4;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa06_style5", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa07_style6", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 6;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa08_style7", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 7;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa09_style8", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 8;
         waitTicks = 0;
      }, () -> ++waitTicks > 45);
      add("fa10_style9", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 9;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa11_style10", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 10;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa12_style11", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 11;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa13_style12", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = 12;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("fa99_done", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("bo0_normal", () -> {
         mc.options.hudHidden = true;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(48.0F);
         for (var e : mc.getServer().getOverworld().getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, new net.minecraft.util.math.Box(-5, 190, -5, 5, 210, 10), x -> true)) e.discard();
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 199, 2), net.minecraft.block.Blocks.OAK_STAIRS.getDefaultState());
         com.voidcyan.client.FeatureModules.on[com.voidcyan.client.FeatureModules.OVERLAY] = true;
         com.voidcyan.client.FeatureModules.overlayMode = 2;
         com.voidcyan.client.FeatureModules.overlayFill = false;
         com.voidcyan.client.FeatureModules.overlayOutlineColor = 0xFF4060;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("bo1_all_edges", () -> {
         com.voidcyan.client.FeatureModules.overlayMode = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("bo2_done", () -> {
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 199, 2), net.minecraft.block.Blocks.AIR.getDefaultState());
         com.voidcyan.client.FeatureModules.overlayMode = 1;
         com.voidcyan.client.FeatureModules.overlayFill = true;
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("f3s0_settings", () -> {
         mc.options.hudHidden = false;
         mc.setScreen(new CustomF3SettingsScreen(null));
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 15 && mc.currentScreen instanceof BaseSettingsScreen bs) bs.scrollTo(150);
         return waitTicks > 30;
      });
      add("f3s1_f3_few_lines", () -> {
         mc.setScreen(null);
         VoidCyanClient.isCustomF3Enabled = true;
         for (var id : com.voidcyan.client.module.CustomF3Manager.entries()) com.voidcyan.client.module.CustomF3Manager.setEntryEnabled(id, false);
         for (var id : com.voidcyan.client.module.CustomF3Manager.entries()) { String p = id.getPath(); if (p.equals("fps") || p.contains("position") || p.equals("biome")) com.voidcyan.client.module.CustomF3Manager.setEntryEnabled(id, true); }
         System.out.println("[uitest] f3 entries: " + com.voidcyan.client.module.CustomF3Manager.entries());
         mc.debugHudEntryList.setF3Enabled(true);
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("f3s2_done", () -> {
         mc.debugHudEntryList.setF3Enabled(false);
         com.voidcyan.client.module.CustomF3Manager.resetToDefault();
      });
      if (true) return;
      final net.minecraft.entity.mob.HuskEntity[] aiT = new net.minecraft.entity.mob.HuskEntity[1];
      add("at0_setup", () -> {
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         sp.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(8.0F);
         var z = new net.minecraft.entity.mob.HuskEntity(net.minecraft.entity.EntityType.HUSK, mc.getServer().getOverworld());
         z.refreshPositionAndAngles(0.5, 199.4, 3.0, 180.0F, 0.0F);
         z.setAiDisabled(true);
         z.setNoGravity(true);
         mc.getServer().getOverworld().spawnEntity(z);
         aiT[0] = z;
         VoidCyanClient.attackIndicatorEnabled = true;
         VoidCyanClient.attackIndicatorAlwaysActive = true;
         VoidCyanClient.attackIndicatorLiveTime = 10.0F;
         VoidCyanClient.targetIndicatorColorMode = "2 COLORS";
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("at1x_CLASSIC", () -> {
         VoidCyanClient.attackIndicatorStyle = "CLASSIC";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at2_PLUS", () -> {
         VoidCyanClient.attackIndicatorStyle = "PLUS";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at3_ORBS_ORBS", () -> {
         VoidCyanClient.attackIndicatorStyle = "ORBS";
         VoidCyanClient.targetIndicatorOrbType = "ORBS";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at4_ORBS_AMETHYST", () -> {
         VoidCyanClient.attackIndicatorStyle = "ORBS";
         VoidCyanClient.targetIndicatorOrbType = "AMETHYST";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at5_ORBS_RINGS", () -> {
         VoidCyanClient.attackIndicatorStyle = "ORBS";
         VoidCyanClient.targetIndicatorOrbType = "RINGS";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at6_ORBS_RUNES", () -> {
         VoidCyanClient.attackIndicatorStyle = "ORBS";
         VoidCyanClient.targetIndicatorOrbType = "RUNES";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at7_SPIRAL", () -> {
         VoidCyanClient.attackIndicatorStyle = "SPIRAL";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at8_HOLOGRAM", () -> {
         VoidCyanClient.attackIndicatorStyle = "HOLOGRAM";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at10_LOCKON", () -> {
         VoidCyanClient.attackIndicatorStyle = "LOCKON";
         waitTicks = 0;
      }, () -> {
         aiT[0].setHealth(aiT[0].getMaxHealth());
         return ++waitTicks > 15;
      });
      add("at11_LOCKON_health_low", () -> {
         VoidCyanClient.targetIndicatorColorMode = "HEALTH";
         waitTicks = 0;
      }, () -> {
         if (mc.world.getEntityById(aiT[0].getId()) instanceof net.minecraft.entity.LivingEntity le) le.setHealth(5.0F);
         return ++waitTicks > 15;
      });
      add("at12_LOCKON_hit", () -> {
         VoidCyanClient.targetIndicatorColorMode = "2 COLORS";
         waitTicks = 0;
      }, () -> {
         if (mc.world.getEntityById(aiT[0].getId()) instanceof net.minecraft.entity.LivingEntity le) { le.setHealth(20.0F); le.hurtTime = waitTicks % 2 == 0 ? 10 : 0; }
         return ++waitTicks > 15;
      });
      add("at9_done", () -> {
         aiT[0].discard();
         VoidCyanClient.attackIndicatorEnabled = false;
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("old0_BigItemsSettingsScreen", () -> {
         mc.setScreen(new BigItemsSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old1_BlockIndicatorSettingsScreen", () -> {
         mc.setScreen(new BlockIndicatorSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old2_EffectsSettingsScreen", () -> {
         mc.setScreen(new EffectsSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old3_InvHighlightSettingsScreen", () -> {
         mc.setScreen(new InvHighlightSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old4_NickHiderSettingsScreen", () -> {
         mc.setScreen(new NickHiderSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old5_TextHudSettingsScreen", () -> {
         mc.setScreen(new TextHudSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("old9_done", () -> mc.setScreen(null));
      if (true) return;
      add("ai0_settings", () -> {
         VoidCyanClient.attackIndicatorStyle = "CLASSIC";
         mc.setScreen(new TargetIndicatorSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ai1_style_open", () -> {
         if (mc.currentScreen instanceof BaseSettingsScreen bs) bs.uiTestScrollDropdown(true, 0);
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("ai2_done", () -> mc.setScreen(null));
      if (true) return;
      add("ct0_crystal", () -> {
         mc.options.hudHidden = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         VoidCyanClient.isCustomCrosshairEnabled = true;
         VoidCyanClient.crosshairStyle = 0;
         var sp0 = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp0.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp0.getAbilities().flying = true;
         sp0.sendAbilitiesUpdate();
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         var cr = new net.minecraft.entity.decoration.EndCrystalEntity(mc.getServer().getOverworld(), 0.5, 200.6, 2.5);
         cr.setShowBottom(false);
         mc.getServer().getOverworld().spawnEntity(cr);
         waitTicks = 0;
      }, () -> {
         var spk = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         spk.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         return ++waitTicks > 25;
      });
      add("ct1_anchor_charged", () -> {
         for (var e : mc.getServer().getOverworld().getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(-4, 195, -1, 4, 206, 6), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 201, 2), net.minecraft.block.Blocks.AIR.getDefaultState());
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 201, 2), net.minecraft.block.Blocks.RESPAWN_ANCHOR.getDefaultState().with(net.minecraft.block.RespawnAnchorBlock.CHARGES, 2));
         waitTicks = 0;
      }, () -> {
         return ++waitTicks > 25;
      });
      add("ct2_anchor_empty", () -> {
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 201, 2), net.minecraft.block.Blocks.RESPAWN_ANCHOR.getDefaultState());
         waitTicks = 0;
      }, () -> {
         return ++waitTicks > 25;
      });
      add("ct3_zombie_mobs_off", () -> {
         for (var e : mc.getServer().getOverworld().getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(-4, 195, -1, 4, 206, 6), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 201, 2), net.minecraft.block.Blocks.AIR.getDefaultState());
         var z = new net.minecraft.entity.mob.ZombieEntity(mc.getServer().getOverworld());
         z.refreshPositionAndAngles(0.5, 200, 2.5, 180, 0);
         z.setAiDisabled(true);
         z.setNoGravity(true);
         z.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.LEATHER_HELMET));
         mc.getServer().getOverworld().spawnEntity(z);
         waitTicks = 0;
      }, () -> {
         return ++waitTicks > 25;
      });
      add("ct4_player", () -> {
         for (var e : mc.getServer().getOverworld().getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(-4, 195, -1, 4, 206, 6), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
         mc.getServer().getOverworld().setBlockState(new net.minecraft.util.math.BlockPos(0, 201, 2), net.minecraft.block.Blocks.AIR.getDefaultState());
         var p = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Target"));
         p.refreshPositionAndAngles(0.5, 200, 2.5, 180.0F, 0.0F);
         mc.world.addEntity(p);
         waitTicks = 0;
      }, () -> {
         mc.world.getPlayers().stream().filter(pl -> pl != mc.player).forEach(pl -> pl.refreshPositionAndAngles(0.5, 200, 2.5, 180.0F, 0.0F));
         return ++waitTicks > 25;
      });
      add("ct5_elytra", () -> {
         mc.world.getPlayers().stream().filter(pl -> pl != mc.player).toList().forEach(pl -> pl.discard());
         var spe = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         spe.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ELYTRA));
         spe.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).setDamage(380);
         spe.getAbilities().flying = false;
         spe.sendAbilitiesUpdate();
         spe.requestTeleport(0.5, 260, 0.5);
         waitTicks = 0;
      }, () -> {
         var spg = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         if (!spg.isOnGround()) spg.startGliding();
         return ++waitTicks > 25;
      });
      add("ct6_settings", () -> {
         mc.setScreen(new CustomCrosshairSettingsScreen(null));
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 15 && mc.currentScreen instanceof BaseSettingsScreen bs) bs.scrollTo(10000);
         return waitTicks > 30;
      });
      add("ct7_done", () -> {
         mc.setScreen(null);
         var spd = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         spd.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.item.ItemStack.EMPTY);
         spd.getAbilities().flying = true;
         spd.sendAbilitiesUpdate();
      });
      if (true) return;
      final net.minecraft.client.network.OtherClientPlayerEntity[] fake = new net.minecraft.client.network.OtherClientPlayerEntity[1];
      add("ps0_in_view", () -> {
         mc.options.hudHidden = true;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         sp.requestTeleport(0.5, 200, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         var p = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Target"));
         p.refreshPositionAndAngles(0.5, 199, 6.5, 180.0F, 0.0F);
         mc.world.addEntity(p);
         fake[0] = p;
         VoidCyanClient.isPlayerShaderEnabled = true;
         VoidCyanClient.playerShaderColor = 0xFF3030;
         waitTicks = 0;
      }, () -> {
         fake[0].refreshPositionAndAngles(0.5, 199, 6.5, 180.0F, 0.0F);
         return ++waitTicks > 30;
      });
      add("ps1_behind_wall", () -> {
         var w = mc.getServer().getOverworld();
         for (int x = -2; x <= 2; x++) for (int y = 197; y <= 203; y++) w.setBlockState(new net.minecraft.util.math.BlockPos(x, y, 3), net.minecraft.block.Blocks.STONE.getDefaultState());
         waitTicks = 0;
      }, () -> {
         fake[0].refreshPositionAndAngles(0.5, 199, 6.5, 180.0F, 0.0F);
         return ++waitTicks > 30;
      });
      add("ps2_invisible", () -> {
         var w = mc.getServer().getOverworld();
         for (int x = -2; x <= 2; x++) for (int y = 197; y <= 203; y++) w.setBlockState(new net.minecraft.util.math.BlockPos(x, y, 3), net.minecraft.block.Blocks.AIR.getDefaultState());
         fake[0].setInvisible(true);
         waitTicks = 0;
      }, () -> {
         fake[0].refreshPositionAndAngles(0.5, 199, 6.5, 180.0F, 0.0F);
         fake[0].setInvisible(true);
         return ++waitTicks > 30;
      });
      add("ps3_done", () -> {
         fake[0].discard();
         VoidCyanClient.isPlayerShaderEnabled = false;
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("ks0_keys", () -> {
         VoidCyanClient.isKeyboardSoundsEnabled = true;
         VoidCyanClient.keyboardSoundsEveryKey = true;
         try {
            var m = net.minecraft.client.Keyboard.class.getDeclaredMethod("onKey", long.class, int.class, net.minecraft.client.input.KeyInput.class);
            m.setAccessible(true);
            long win = mc.getWindow().getHandle();
            m.invoke(mc.keyboard, win, 1, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_A, 30, 0));
            m.invoke(mc.keyboard, win, 2, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_A, 30, 0));
            m.invoke(mc.keyboard, win, 0, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_A, 30, 0));
            m.invoke(mc.keyboard, win, 1, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_B, 48, 0));
         } catch (Exception e) {
            System.out.println("[keytest] reflection failed " + e);
         }
         VoidCyanClient.isKeyboardSoundsEnabled = false;
      });
      if (true) return;
      add("ar0_vertical", () -> {
         mc.options.hudHidden = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         for (var es : new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET}) sp.equipStack(es, net.minecraft.item.ItemStack.EMPTY);
         sp.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
         VoidCyanClient.isArmorStatusEnabled = true;
         VoidCyanClient.armorStatusShowEmptySlots = true;
         VoidCyanClient.armorStatusOrientation = 0;
         VoidCyanClient.armorStatusX = 20;
         VoidCyanClient.armorStatusY = 90;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("ar1_horizontal", () -> {
         VoidCyanClient.armorStatusOrientation = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 15);
      add("ar2_done", () -> VoidCyanClient.isArmorStatusEnabled = false);
      if (true) return;
      add("fg0_vanilla", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var spf = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         spf.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         spf.getAbilities().flying = true;
         spf.sendAbilitiesUpdate();
         spf.requestTeleport(0.5, 130, 0.5);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(5.0F);
         com.voidcyan.client.FeatureModules.on[com.voidcyan.client.FeatureModules.FOG] = true;
         com.voidcyan.client.FeatureModules.fogMode = 0;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg1_nofog", () -> {
         com.voidcyan.client.FeatureModules.fogMode = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg2_custom32", () -> {
         com.voidcyan.client.FeatureModules.fogMode = 2;
         com.voidcyan.client.FeatureModules.fogDistance = 32;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg4_mob_far_custom16", () -> {
         var w = mc.getServer().getOverworld();
         var z = new net.minecraft.entity.mob.HuskEntity(net.minecraft.entity.EntityType.HUSK, w);
         z.refreshPositionAndAngles(0.5, 128, 30.5, 180.0F, 0.0F);
         z.setAiDisabled(true);
         z.setNoGravity(true);
         w.spawnEntity(z);
         mc.player.setPitch(0.0F);
         com.voidcyan.client.FeatureModules.fogMode = 2;
         com.voidcyan.client.FeatureModules.fogDistance = 16;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg5_purple_48", () -> {
         mc.player.setPitch(10.0F);
         com.voidcyan.client.FeatureModules.fogMode = 2;
         com.voidcyan.client.FeatureModules.fogDistance = 48;
         com.voidcyan.client.FeatureModules.fogColorOn = true;
         com.voidcyan.client.FeatureModules.fogColor = 0x8A4FD8;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg6_color_off", () -> {
         com.voidcyan.client.FeatureModules.fogColorOn = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("fg3_done", () -> {
         com.voidcyan.client.FeatureModules.fogMode = 1;
         com.voidcyan.client.FeatureModules.on[com.voidcyan.client.FeatureModules.FOG] = false;
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("rb0_left", () -> {
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
      }, () -> ++waitTicks > 10);
      add("rb0b_left", () -> {
         mc.options.hudHidden = false;
         VoidCyanClient.inventoryRecipeRight = false;
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         mc.player.getRecipeBook().setGuiOpen(net.minecraft.recipe.book.RecipeBookType.CRAFTING, true);
         mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("rb1_right", () -> {
         VoidCyanClient.inventoryRecipeRight = true;
         mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("rb2_done", () -> mc.setScreen(null));
      if (true) return;
      add("hb0_hud", () -> {
         mc.options.hudHidden = false;
         VoidCyanClient.isFpsCounterEnabled = true;
         VoidCyanClient.isCpsEnabled = true;
         VoidCyanClient.isCoordinatesEnabled = true;
         var cps = com.voidcyan.client.module.HudBox.style("CPS");
         cps.roundness = 7; cps.bgTransparency = 75; cps.borderTheme = false; cps.borderColor = 0xFF4060; cps.borderWidth = 2;
         var co = com.voidcyan.client.module.HudBox.style("Coordinates");
         co.border = false; co.bgTransparency = 100;
         var fps = com.voidcyan.client.module.HudBox.style("FPS Counter");
         fps.bgColor = 0x203060; fps.bgTransparency = 20;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("hb1_settings", () -> {
         mc.setScreen(new FpsCounterSettingsScreen(null));
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 15 && mc.currentScreen instanceof BaseSettingsScreen bs) bs.scrollTo(10000);
         return waitTicks > 30;
      });
      add("hb2_done", () -> mc.setScreen(null));
      if (true) return;
      add("st0_stats", () -> {
         System.out.println("[uitest] allTimeKills=" + VoidCyanClient.allTimeKills + " deaths=" + VoidCyanClient.allTimeDeaths + " streaks=" + com.voidcyan.client.module.StreakManager.streaks.size());
         VoidCyanClient.saveConfig();
         com.voidcyan.client.module.StreakManager.saveStreaks();
      });
      if (true) return;
      add("wm0_record", () -> {
         com.voidcyan.client.module.WorldMap.record = true;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         waitTicks = 0;
      }, () -> {
         // Fly over new ground so several map regions change
         if (++waitTicks % 40 == 0) mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).requestTeleport(mc.player.getX() + 300, 140, mc.player.getZ() + 300);
         return waitTicks > 400;
      });
      add("wm1_timed_save", () -> {
         long t0 = System.nanoTime();
         com.voidcyan.client.module.WorldMap.saveAll();
         System.out.println("[uitest] world map saveAll blocked the game for " + (System.nanoTime() - t0) / 1_000_000.0 + " ms");
         var img = new net.minecraft.client.texture.NativeImage(512, 512, true);
         java.util.Random rnd = new java.util.Random(1);
         for (int py = 0; py < 512; py++) for (int px = 0; px < 512; px++) img.setColorArgb(px, py, 0xFF000000 | (0x40 + rnd.nextInt(40)) << 16 | (0x80 + rnd.nextInt(60)) << 8 | 0x30);
         try {
            long t1 = System.nanoTime();
            for (int i = 0; i < 6; i++) img.writeTo(new java.io.File(mc.runDirectory, "wmtest.png"));
            System.out.println("[uitest] old way, 6 regions on the game thread: " + (System.nanoTime() - t1) / 1_000_000.0 + " ms");
         } catch (Exception ignored) {
         }
      });
      if (true) return;
      add("fo0_all_players", () -> {
         com.voidcyan.client.cosmetic.CosmeticRelay.uiTestOnline("alex_pvp", "BlockMaster", "cyanfan", "duelking", "notch2", "Steve99");
         if (!com.voidcyan.client.social.FriendManager.friends.contains("cyanfan")) com.voidcyan.client.social.FriendManager.friends.add("cyanfan");
         if (!com.voidcyan.client.social.FriendManager.friends.contains("Steve99")) com.voidcyan.client.social.FriendManager.friends.add("Steve99");
         com.voidcyan.client.chess.ChessNet.friendsOnly = false;
         mc.setScreen(new ChessScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("fo1_friends_only", () -> {
         com.voidcyan.client.chess.ChessNet.friendsOnly = true;
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("fo2_done", () -> {
         com.voidcyan.client.chess.ChessNet.friendsOnly = false;
         com.voidcyan.client.social.FriendManager.friends.remove("cyanfan");
         com.voidcyan.client.social.FriendManager.friends.remove("Steve99");
         mc.setScreen(null);
      });
      if (true) return;
      add("cs0_king_selected", () -> {
         com.voidcyan.client.chess.ChessNet.startLocal(0);
         com.voidcyan.client.chess.ChessNet.game.game = com.voidcyan.client.chess.ChessGame.fromFen("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1");
         mc.setScreen(new ChessScreen(null));
         ((ChessScreen)mc.currentScreen).uiTestSelect(4);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("cs1_rook_selected", () -> {
         ((ChessScreen)mc.currentScreen).uiTestSelect(7);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("cs2_castled_by_rook_click", () -> {
         ((ChessScreen)mc.currentScreen).uiTestSelect(4);
         System.out.println("[uitest] castle click: " + ((ChessScreen)mc.currentScreen).uiTestClick(7));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("cs3_done", () -> {
         com.voidcyan.client.chess.ChessNet.leave();
         mc.setScreen(null);
      });
      if (true) return;
      add("dn0_day", () -> {
         mc.options.hudHidden = true;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.player.setPitch(-15.0F);
         com.voidcyan.client.module.CustomSky.enabled = true;
         com.voidcyan.client.module.CustomSky.rotate = false;
         com.voidcyan.client.module.CustomSky.dayNight = true;
         com.voidcyan.client.module.CustomSky.daySky = 5;
         com.voidcyan.client.module.CustomSky.nightSky = 6;
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         if (!com.voidcyan.client.module.CustomSky.painted()) return false;
         return ++waitTicks > 30;
      });
      add("dn1_sunset", () -> {
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(12900L);
         if (!com.voidcyan.client.module.CustomSky.painted()) return false;
         return ++waitTicks > 30;
      });
      add("dn2_night", () -> {
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         if (!com.voidcyan.client.module.CustomSky.painted()) return false;
         return ++waitTicks > 30;
      });
      add("dn3_done", () -> {
         com.voidcyan.client.module.CustomSky.enabled = false;
         com.voidcyan.client.module.CustomSky.dayNight = false;
         mc.options.hudHidden = false;
      });
      if (true) return;
      add("ch0_setup_gradient", () -> {
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setPitch(15.0F);
         VoidCyanClient.isChinaHatEnabled = true;
         VoidCyanClient.chinaHatStyle = 1;
         VoidCyanClient.chinaHatThemeColor = true;
         VoidCyanClient.chinaHatRim = true;
         VoidCyanClient.chinaHatSize = 1.0F;
         VoidCyanClient.chinaHatHeight = 1.0F;
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch1_rainbow_look_up", () -> {
         VoidCyanClient.chinaHatStyle = 2;
         mc.player.setPitch(-25.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch2_stripes_helmet", () -> {
         VoidCyanClient.chinaHatStyle = 3;
         VoidCyanClient.chinaHatThemeColor = false;
         VoidCyanClient.chinaHatRed = 220; VoidCyanClient.chinaHatGreen = 40; VoidCyanClient.chinaHatBlue = 40;
         VoidCyanClient.chinaHatColor2 = 0xFFE9A0;
         mc.player.setPitch(20.0F);
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch3_glass", () -> {
         VoidCyanClient.chinaHatStyle = 4;
         VoidCyanClient.chinaHatThemeColor = true;
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).equipStack(net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.item.ItemStack.EMPTY);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch4_wireframe", () -> {
         VoidCyanClient.chinaHatStyle = 5;
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch5_solid_back_view", () -> {
         VoidCyanClient.chinaHatStyle = 0;
         VoidCyanClient.chinaHatThemeColor = false;
         VoidCyanClient.chinaHatRim = false;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
         mc.player.setPitch(30.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 25);
      add("ch6_done", () -> {
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         mc.options.hudHidden = false;
         VoidCyanClient.isChinaHatEnabled = false;
      });
      if (true) return;
      add("tr0_hurt_time_settings", () -> {
         VoidCyanClient.hurtTimeAlpha = 200;
         mc.setScreen(new HurtTimeSettingsScreen(null));
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("tr1_done", () -> mc.setScreen(null));
      if (true) return;
      final net.minecraft.entity.mob.HuskEntity[] hz = new net.minecraft.entity.mob.HuskEntity[1];
      add("h0_hurt_setup", () -> {
         VoidCyanClient.isFullbrightEnabled = false;
         mc.options.hudHidden = true;
         var w = mc.getServer().getOverworld();
         w.setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         double px = sp.getX(), py = sp.getY() + 6, pz = sp.getZ();
         sp.requestTeleport(px, py, pz);
         mc.player.setYaw(0.0F);
         mc.player.setPitch(15.0F);
         var z = new net.minecraft.entity.mob.HuskEntity(net.minecraft.entity.EntityType.HUSK, w);
         z.refreshPositionAndAngles(px, py, pz + 3.0, 180.0F, 0.0F);
         z.setAiDisabled(true);
         z.setNoGravity(true);
         z.setPersistent();
         z.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
         w.spawnEntity(z);
         hz[0] = z;
         VoidCyanClient.isHurtTimeEnabled = true;
         VoidCyanClient.hurtTimeMobs = true;
         VoidCyanClient.hurtTimeColor = 0x8A2BE2;
         VoidCyanClient.hurtTimeAlpha = 200;
         VoidCyanClient.hurtTimeArmor = true;
         VoidCyanClient.isHitColorEnabled = false;
         waitTicks = 0;
      }, () -> {
         hz[0].setHealth(20.0F);
         return ++waitTicks > 40;
      });
      add("h1_hurt_time_over_armor", () -> {
         hz[0].damage(mc.getServer().getOverworld(), mc.getServer().getOverworld().getDamageSources().generic(), 1.0F);
         waitTicks = 0;
      }, () -> {
         var ce = mc.world.getEntityById(hz[0].getId());
         if (ce instanceof net.minecraft.entity.LivingEntity le) le.hurtTime = 10;
         return ++waitTicks > 2;
      });
      add("h2_hurt_time_body_only", () -> {
         VoidCyanClient.hurtTimeArmor = false;
         waitTicks = 0;
      }, () -> {
         if (mc.world.getEntityById(hz[0].getId()) instanceof net.minecraft.entity.LivingEntity le) le.hurtTime = 10;
         return ++waitTicks > 2;
      });
      add("h3_vanilla_red", () -> {
         VoidCyanClient.isHurtTimeEnabled = false;
         waitTicks = 0;
      }, () -> {
         if (mc.world.getEntityById(hz[0].getId()) instanceof net.minecraft.entity.LivingEntity le) le.hurtTime = 10;
         return ++waitTicks > 2;
      });
      add("h4_not_hurt", () -> waitTicks = 0, () -> {
         if (mc.world.getEntityById(hz[0].getId()) instanceof net.minecraft.entity.LivingEntity le) le.hurtTime = 0;
         return ++waitTicks > 2;
      });
      add("h5_done", () -> {
         hz[0].discard();
         mc.options.hudHidden = false;
         VoidCyanClient.isHurtTimeEnabled = false;
         VoidCyanClient.hurtTimeArmor = true;
      });
      if (true) return;
      add("f0_night_fullbright_off", () -> {
         VoidCyanClient.isFullbrightEnabled = false;
         com.voidcyan.client.module.CustomSky.enabled = false;
         mc.options.hudHidden = true;
         var sp0 = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         var ow = mc.getServer().getOverworld();
         int gx = 0, gz = 0;
         // First dry-land spot along a fixed line, so every run looks at the same place
         for (int i = 0; i < 64; i++) {
            gx = i * 16;
            int top = ow.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, gx, gz);
            if (ow.getFluidState(new net.minecraft.util.math.BlockPos(gx, top - 1, gz)).isEmpty()) break;
         }
         sp0.getAbilities().flying = false;
         sp0.sendAbilitiesUpdate();
         sp0.requestTeleport(gx + 0.5, mc.getServer().getOverworld().getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, gx, gz) + 0.1, gz + 0.5);
         mc.player.setPitch(20.0F);
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         return ++waitTicks > 60;
      });
      add("f1_night_fullbright_on", () -> {
         VoidCyanClient.isFullbrightEnabled = true;
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         return ++waitTicks > 30;
      });
      add("f2_night_fullbright_off_again", () -> {
         VoidCyanClient.isFullbrightEnabled = false;
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         return ++waitTicks > 30;
      });
      add("f3_night_vision_potion", () -> {
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION, 400));
         waitTicks = 0;
      }, () -> {
         mc.getServer().getOverworld().setTimeOfDay(13500L);
         return ++waitTicks > 30;
      });
      add("t0_shield_normal", () -> {
         mc.options.hudHidden = false;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD));
         VoidCyanClient.isTransparentShieldEnabled = false;
         mc.player.setPitch(10.0F);
         waitTicks = 0;
      }, () -> ++waitTicks > 30);
      add("t1_shield_transparent", () -> {
         VoidCyanClient.isTransparentShieldEnabled = true;
         VoidCyanClient.transparentShieldOpacity = 40;
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("t2_done", () -> {
         VoidCyanClient.isTransparentShieldEnabled = false;
         System.out.println("[uitest] shield status loaded: " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("shieldstatus")
            + ", badoptimizations loaded: " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("badoptimizations"));
      });
      if (true) return;
      add("x0_sky_dropdown_open", () -> {
         com.voidcyan.client.module.CustomSky.sky = 12;
         mc.setScreen(new CustomSkySettingsScreen(null));
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 35 && mc.currentScreen instanceof BaseSettingsScreen s) s.uiTestScrollDropdown(true, 0);
         return waitTicks > 45;
      });
      add("x1_sky_dropdown_scrolled", () -> {
         if (mc.currentScreen instanceof BaseSettingsScreen s) s.uiTestScrollDropdown(false, 20);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("x2_sky_dropdown_bottom", () -> {
         if (mc.currentScreen instanceof BaseSettingsScreen s) s.uiTestScrollDropdown(false, -2);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("x3_sky_dropdown_selected_late", () -> {
         com.voidcyan.client.module.CustomSky.sky = 12;
         mc.setScreen(new CustomSkySettingsScreen(null));
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 15 && mc.currentScreen instanceof BaseSettingsScreen s) s.uiTestScrollDropdown(true, 0);
         return waitTicks > 25;
      });
      add("x4_done", () -> {
         mc.setScreen(null);
         com.voidcyan.client.module.CustomSky.sky = 12;
      });
      if (true) return;
      add("w0_watermark_hud", () -> {
         VoidCyanClient.isWatermarkEnabled = true;
         VoidCyanClient.watermarkCorner = 1;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("w1_watermark_custom", () -> {
         VoidCyanClient.watermarkCorner = 0;
         VoidCyanClient.watermarkX = 40;
         VoidCyanClient.watermarkY = 60;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("w2_watermark_off", () -> {
         VoidCyanClient.isWatermarkEnabled = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("w3_watermark_off_menu", () -> {
         VoidCyanClient.watermarkCorner = 1;
         mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("w4_done", () -> {
         mc.setScreen(null);
         VoidCyanClient.isWatermarkEnabled = true;
      });
      if (true) return;
      add("p0_chat_faded", () -> {
         VoidCyanClient.isChatModuleEnabled = true;
         VoidCyanClient.chatEditHud = false;
         for (int i = 0; i < 25; i++) mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("<Player" + i + "> old message " + i));
         waitTicks = 0;
      }, () -> ++waitTicks > 20);
      add("p1_chat_peek_on", () -> {
         com.voidcyan.client.module.ChatPeek.uiTestPeek(true);
         waitTicks = 0;
      }, () -> ++waitTicks > 10);
      add("p2_done", () -> com.voidcyan.client.module.ChatPeek.uiTestPeek(false));
      if (true) return;
      add("s0_sky_setup", () -> {
         com.voidcyan.client.module.NowPlaying.enabled = false;
         mc.options.hudHidden = true;
         mc.getServer().getOverworld().setTimeOfDay(6000L);
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         sp.requestTeleport(sp.getX(), 140, sp.getZ());
         com.voidcyan.client.module.CustomSky.enabled = true;
         com.voidcyan.client.module.CustomSky.rotate = false;
         waitTicks = 0;
      }, () -> ++waitTicks > 40);
      for (int i = 1; i < com.voidcyan.client.module.CustomSky.SKIES.length; i++) {
         if (i > 1 && i < 8) continue;
         int sky = i;
         add("s" + sky + "_" + com.voidcyan.client.module.CustomSky.SKIES[sky].replace(' ', '_'), () -> {
            com.voidcyan.client.module.CustomSky.sky = sky;
            mc.player.setYaw(180.0F);
            mc.player.setPitch(-24.0F);
            waitTicks = 0;
            paintStart = System.currentTimeMillis();
         }, () -> {
            waitTicks++;
            if (!com.voidcyan.client.module.CustomSky.painted()) return false;
            if (paintStart > 0) {
               System.out.println("[uitest] painted " + com.voidcyan.client.module.CustomSky.SKIES[sky] + " in " + (System.currentTimeMillis() - paintStart) + " ms");
               paintStart = 0;
            }
            return waitTicks > 30;
         });
      }
      add("s99_done", () -> {
         mc.options.hudHidden = false;
         com.voidcyan.client.module.CustomSky.rotate = true;
      });
      if (true) return;
      add("d0_aura_hellfire_minimal", () -> {
         mc.options.getParticles().setValue(net.minecraft.particle.ParticlesMode.MINIMAL);
         VoidCyanClient.isParticlesEnabled = false;
         VoidCyanClient.isScoreboardEnabled = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         var sw = mc.getServer().getOverworld();
         int x = (int)Math.floor(sp.getX()), z = (int)Math.floor(sp.getZ());
         // Hover a little over the ground so the particles at the feet are out in the open
         sp.requestTeleport(x + 0.5, sw.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z) + 1.5, z + 0.5);
         com.voidcyan.client.cosmetic.Cosmetics.auraEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.auraStyle = 0;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
         mc.player.setPitch(15.0F);
      });
      add("d1_aura_holy_light", () -> com.voidcyan.client.cosmetic.Cosmetics.auraStyle = 4);
      add("d2_wardrobe_demon", () -> {
         com.voidcyan.client.cosmetic.Cosmetics.auraStyle = 0;
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         ClickGuiScreen gui = new ClickGuiScreen(null);
         mc.setScreen(gui);
         gui.uiTestCosmetics(9);
      });
      add("d3_done", () -> {
         mc.setScreen(null);
         mc.options.getParticles().setValue(net.minecraft.particle.ParticlesMode.ALL);
         VoidCyanClient.isParticlesEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.auraEnabled = false;
      });
      if (true) return;
      add("c0_trail_walk", () -> {
         VoidCyanClient.isPlayerTrailEnabled = true;
         VoidCyanClient.playerTrailShowSelf = true;
         VoidCyanClient.playerTrailDuration = 30.0F;
         VoidCyanClient.isScoreboardEnabled = false;
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         sp.requestTeleport(Math.floor(sp.getX()) + 0.5, sp.getY() + 3, Math.floor(sp.getZ()) + 0.5);
         aim(mc, 0.0F, 0.0F);
         mc.options.forwardKey.setPressed(true);
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 12) {
            mc.options.forwardKey.setPressed(false);
            // A short teleport sideways (3 blocks: under the distance check, so only the server's teleport packet can tell)
            var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
            sp.requestTeleport(sp.getX() + 3, sp.getY(), sp.getZ());
         }
         if (waitTicks == 22) mc.options.forwardKey.setPressed(true);
         if (waitTicks == 34) {
            mc.options.forwardKey.setPressed(false);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            mc.player.setPitch(90.0F);
            VoidCyanClient.isCustomFovEnabled = true;
            VoidCyanClient.customFov = 110;
         }
         return waitTicks > 90;
      });
      add("c1_done", () -> {
         try {
            var f = com.voidcyan.client.module.PlayerTrailManager.class.getDeclaredField("trails");
            f.setAccessible(true);
            var map = (java.util.Map<?, ?>)f.get(null);
            for (Object td : map.values()) {
               var pf = td.getClass().getDeclaredField("positions");
               pf.setAccessible(true);
               var pts = (java.util.List<?>)pf.get(td);
               int breaks = 0;
               double longest = 0;
               Object prev = null;
               for (Object pt : pts) {
                  var bf = pt.getClass().getDeclaredField("breakBefore");
                  bf.setAccessible(true);
                  boolean br = bf.getBoolean(pt);
                  if (br) breaks++;
                  if (prev != null && !br) {
                     var xf = pt.getClass().getDeclaredField("x"); var zf = pt.getClass().getDeclaredField("z");
                     xf.setAccessible(true); zf.setAccessible(true);
                     double d = Math.hypot(xf.getDouble(pt) - xf.getDouble(prev), zf.getDouble(pt) - zf.getDouble(prev));
                     longest = Math.max(longest, d);
                  }
                  prev = pt;
               }
               System.out.println("[uitest] trail points " + pts.size() + ", gaps " + breaks + ", longest drawn step " + String.format("%.2f", longest));
            }
         } catch (Exception ex) {
            System.out.println("[uitest] trail read failed " + ex);
         }
         mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
         VoidCyanClient.isCustomFovEnabled = false;
      });
      if (true) return;
      add("b0_scoreboard_1x", () -> {
         var sv = mc.getServer();
         for (String cmd : new String[]{"scoreboard objectives add vc dummy {\"text\":\"VoidCyan Test\"}", "scoreboard objectives setdisplay sidebar vc",
            "scoreboard players set Kills vc 12", "scoreboard players set Deaths vc 3", "scoreboard players set Coins vc 4500"}) {
            sv.getCommandManager().parseAndExecute(sv.getCommandSource(), cmd);
         }
         VoidCyanClient.isScoreboardEnabled = true;
         VoidCyanClient.scoreboardScale = 1.0F;
      });
      add("b1_scoreboard_0_6x", () -> VoidCyanClient.scoreboardScale = 0.6F);
      add("b2_done", () -> VoidCyanClient.scoreboardScale = 1.0F);
      if (true) return;
      add("a0_fps_setup", () -> {
         mc.options.getEnableVsync().setValue(false);
         mc.options.getMaxFps().setValue(260);
         // No AFK cap (30 FPS after a minute without input)
         mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
         VoidCyanClient.isCustomHotbarEnabled = false;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("warmup"));
      add("a0b_fps_off", () -> { fpsSamples = 0; fpsSum = 0; }, () -> sampleFps("off"));
      add("a1_fps_0", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 0;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Vanilla"));
      add("a1_fps_1", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 1;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Modern"));
      add("a1_fps_2", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 2;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Minimal"));
      add("a1_fps_3", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 3;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Boxed"));
      add("a1_fps_4", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 4;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Glow"));
      add("a1_fps_5", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 5;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Vanilla+"));
      add("a1_fps_6", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 6;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Floating"));
      add("a1_fps_7", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 7;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Neon"));
      add("a1_fps_8", () -> {
         VoidCyanClient.isCustomHotbarEnabled = true;
         VoidCyanClient.customHotbarStyle = 8;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("Circle"));
      add("a2_fps_off_again", () -> {
         VoidCyanClient.isCustomHotbarEnabled = false;
         fpsSamples = 0; fpsSum = 0;
      }, () -> sampleFps("off again"));
      add("a3_done", () -> {});
      if (true) return;
      add("95_square_buttons_24", () -> {
         VoidCyanClient.guiType = 0;
         GuiLook.pageButtonSize = 24;
         mc.setScreen(new ClickGuiScreen(null));
      });
      add("96_square_buttons_15", () -> {
         GuiLook.pageButtonSize = 15;
         mc.setScreen(new ClickGuiScreen(null));
      });
      add("97_share_code", () -> {
         mc.setScreen(null);
         VoidCyanClient.primaryColorR = 255; VoidCyanClient.primaryColorG = 64; VoidCyanClient.primaryColorB = 128;
         VoidCyanClient.guiType = 3;
         VoidCyanClient.clickGuiScale = 2.0F;
         VoidCyanClient.guiCardOpacity = 80;
         com.voidcyan.client.util.ClientFonts.font = 3;
         VoidCyanClient.colorTheme = "Custom";
         SettingsStyle.size = 120;
         GuiLook.pageButtonSize = 20;
         String code = GuiLook.exportCode();
         String before = snapshot();
         // Wipe everything back to defaults, then apply the code
         VoidCyanClient.primaryColorR = 0; VoidCyanClient.primaryColorG = 255; VoidCyanClient.primaryColorB = 255;
         VoidCyanClient.guiType = 0;
         VoidCyanClient.clickGuiScale = 1.7F;
         VoidCyanClient.guiCardOpacity = 58;
         com.voidcyan.client.util.ClientFonts.font = 0;
         VoidCyanClient.colorTheme = "Cyan";
         SettingsStyle.size = 100;
         GuiLook.pageButtonSize = 15;
         boolean ok = GuiLook.importCode(code);
         String after = snapshot();
         System.out.println("[uitest] code (" + code.length() + " chars) " + code);
         System.out.println("[uitest] import " + ok + ", same after import: " + before.equals(after) + " | " + after);
      });
      add("98_done", () -> {});
      if (true) return;
      if (phase2) {
         // Second launch: nothing explored this time, the map must come from disk
         add("90_map_after_restart", () -> openMap(mc, 0.35), () -> ++waitTicks > 40);
         add("91_done", () -> {
            printMapFiles(mc);
            mc.setScreen(null);
         });
         return;
      }
      add("80_explore_start", () -> {
         var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
         sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
         sp.getAbilities().flying = true;
         sp.sendAbilitiesUpdate();
         com.voidcyan.client.module.WorldMap.clearHere();
         startX = sp.getX();
         startZ = sp.getZ();
         sp.requestTeleport(startX, 150, startZ);
         waitTicks = 0;
      }, () -> ++waitTicks > 120);
      for (int[] at : new int[][]{{300, 0}, {300, 300}, {-200, 250}}) {
         add("81_explore_" + at[0] + "_" + at[1], () -> {
            mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).requestTeleport(startX + at[0], 150, startZ + at[1]);
            waitTicks = 0;
         }, () -> ++waitTicks > 140);
      }
      add("84_map_zoomed_out", () -> {
         mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()).requestTeleport(startX, 150, startZ);
         waitTicks = 0;
      }, () -> {
         if (++waitTicks == 60) openMap(mc, 0.35);
         return waitTicks > 90;
      });
      add("85_map_close_up", () -> openMap(mc, 4.0));
      add("86_done", () -> {
         mc.setScreen(null);
         printMapFiles(mc);
      });
   }

   private static String snapshot() {
      return String.format("color %d,%d,%d guiType %d scale %.2f card %d font %d theme %s ssize %d pageBtn %d", VoidCyanClient.primaryColorR,
         VoidCyanClient.primaryColorG, VoidCyanClient.primaryColorB, VoidCyanClient.guiType, VoidCyanClient.clickGuiScale, VoidCyanClient.guiCardOpacity,
         com.voidcyan.client.util.ClientFonts.font, VoidCyanClient.colorTheme, SettingsStyle.size, GuiLook.pageButtonSize);
   }

   private static int fpsSamples;
   private static long fpsSum;

   /** Averages the FPS counter over 8 s (after 2 s to settle), then prints it. */
   private static boolean sampleFps(String what) {
      fpsSamples++;
      if (fpsSamples > 40) fpsSum += MinecraftClient.getInstance().getCurrentFps();
      if (fpsSamples < 200) return false;
      if (fpsSamples == 200) System.out.println("[uitest] fps " + what + ": " + fpsSum / 160);
      return true;
   }

   private static boolean phase2;
   private static int waitTicks;
   private static long paintStart;
   private static double startX, startZ;

   private static void openMap(MinecraftClient mc, double zoom) {
      WorldMapScreen.uiTestZoom(zoom);
      mc.setScreen(new WorldMapScreen());
   }

   private static void printMapFiles(MinecraftClient mc) {
      com.voidcyan.client.module.WorldMap.saveAll();
      var root = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("voidcyan/worldmap").toFile();
      try (var walk = java.nio.file.Files.walk(root.toPath())) {
         walk.filter(java.nio.file.Files::isRegularFile).forEach(f -> System.out.println("[uitest] map file " + root.toPath().relativize(f)));
      } catch (Exception ex) {
         System.out.println("[uitest] no map files: " + ex);
      }
   }

   private static void aim(MinecraftClient mc, float yaw, float pitch) {
      mc.player.setYaw(yaw);
      mc.player.setPitch(pitch);
      mc.player.lastYaw = yaw;
      mc.player.lastPitch = pitch;
   }

   // ---- trajectory test: fire what's in the main hand and follow the real projectile ----
   private static int phase, phaseTicks;
   private static List<net.minecraft.util.math.Vec3d> predicted, oldPredicted;
   private static final List<net.minecraft.util.math.Vec3d> actual = new ArrayList<>();
   private static net.minecraft.entity.projectile.ProjectileEntity tracked;
   private static int stillReads;

   private static void resetFire() {
      stillReads = 0;
      phase = 0;
      phaseTicks = 0;
      tracked = null;
      actual.clear();
   }

   /**
    * The old prediction (before this change), for comparison: move, then drag and gravity; the pitch offset on every
    * axis; no player motion; water drag 0.8 for everything.
    */
   private static List<net.minecraft.util.math.Vec3d> oldPath(MinecraftClient mc, double gravity, float pitchOffset, double speed) {
      var p = mc.player;
      float pitch = p.getPitch() + pitchOffset, yaw = p.getYaw();
      var vel = new net.minecraft.util.math.Vec3d(-Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)), -Math.sin(Math.toRadians(pitch)),
         Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))).normalize().multiply(speed);
      var pos = p.getEyePos().add(0.0, -0.1, 0.0);
      List<net.minecraft.util.math.Vec3d> out = new ArrayList<>();
      out.add(pos);
      for (int i = 0; i < 400; i++) {
         var next = pos.add(vel);
         var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(pos, next, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
         if (hit.getType() != net.minecraft.util.hit.HitResult.Type.MISS) {
            out.add(hit.getPos());
            break;
         }
         out.add(next);
         pos = next;
         vel = vel.multiply(0.99).add(0.0, -gravity, 0.0);
      }
      return out;
   }

   /** Largest distance from the real path's points to a predicted polyline. */
   private static double deviation(List<net.minecraft.util.math.Vec3d> path, List<net.minecraft.util.math.Vec3d> real) {
      double worst = 0.0;
      for (var q : real) {
         double best = Double.MAX_VALUE;
         for (int i = 0; i + 1 < path.size(); i++) {
            var a = path.get(i);
            var ab = path.get(i + 1).subtract(a);
            double t = ab.lengthSquared() < 1.0e-12 ? 0.0 : Math.max(0.0, Math.min(1.0, q.subtract(a).dotProduct(ab) / ab.lengthSquared()));
            best = Math.min(best, a.add(ab.multiply(t)).distanceTo(q));
         }
         worst = Math.max(worst, best);
      }
      return worst;
   }

   /**
    * Fires the main hand (holding it drawTicks first for a bow), follows the server's projectile until it stops, and
    * prints how far its path strayed from the drawn line (and from the old prediction, when oldSpeed > 0).
    */
   private static boolean fire(MinecraftClient mc, String what, double gravity, double waterDrag, boolean gravityFirst, float roll, double oldSpeed, int drawTicks) {
      var sp = mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());
      switch (phase) {
         case 0 -> {
            if (++phaseTicks < 15) return false;
            if (drawTicks > 0) {
               // Hold right click: the game stops drawing a bow as soon as the use key is up
               mc.options.useKey.setPressed(true);
               phase = 1;
               phaseTicks = 0;
               return false;
            }
            predicted = new ArrayList<>(com.voidcyan.client.FeatureWorld.LAST_PATH);
            oldPredicted = oldSpeed > 0 ? oldPath(mc, gravity, roll, oldSpeed) : null;
            mc.interactionManager.interactItem(mc.player, net.minecraft.util.Hand.MAIN_HAND);
            phase = 2;
            phaseTicks = 0;
            return false;
         }
         case 1 -> {
            if (++phaseTicks < drawTicks) return false;
            // Let go; the game releases the bow on its next tick
            mc.options.useKey.setPressed(false);
            phase = 4;
            return false;
         }
         case 4 -> {
            if (mc.player.isUsingItem()) return false;
            // Released: the last line drawn while drawing is what you saw when you let go
            predicted = new ArrayList<>(com.voidcyan.client.FeatureWorld.LAST_PATH);
            oldPredicted = null;
            phase = 2;
            phaseTicks = 0;
            return false;
         }
         case 2 -> {
            phaseTicks++;
            if (tracked == null) {
               var box = sp.getBoundingBox().expand(8.0);
               for (var en : sp.getEntityWorld().getEntitiesByClass(net.minecraft.entity.projectile.ProjectileEntity.class, box, x -> x.getOwner() == sp && x.age < 4)) {
                  tracked = en;
               }
            }
            if (tracked != null) {
               var at = tracked.getEntityPos();
               // Client and server ticks aren't in step, so the same server position can be read twice: only a
               // projectile that stays put for several reads (an arrow in the ground) has stopped
               boolean same = !actual.isEmpty() && actual.get(actual.size() - 1).squaredDistanceTo(at) < 1.0e-6;
               stillReads = same ? stillReads + 1 : 0;
               boolean stopped = tracked.isRemoved() || stillReads >= 6;
               if (!tracked.isRemoved() && !same) actual.add(at);
               if (stopped || phaseTicks > 300) {
                  var landedAt = actual.isEmpty() ? null : actual.get(actual.size() - 1);
                  var end = predicted.isEmpty() ? null : predicted.get(predicted.size() - 1);
                  System.out.println(String.format("[uitest] %s: %d real points, path strays at most %.3f blocks from the line%s; predicted end %s, real last %s",
                     what, actual.size(), deviation(predicted, actual),
                     oldPredicted != null ? String.format(" (old prediction: %.3f)", deviation(oldPredicted, actual)) : "", end, landedAt));
                  phase = 3;
                  return true;
               }
            } else if (phaseTicks > 40) {
               System.out.println("[uitest] " + what + ": no projectile found");
               phase = 3;
               return true;
            }
            return false;
         }
         default -> {
            return true;
         }
      }
   }

   private static boolean movedAway;

   private static final List<net.minecraft.entity.player.PlayerEntity> FAKES = new ArrayList<>();

   /** Runs a chat click event through vanilla's handler (it is protected on Screen). */
   private static final class Clicker extends net.minecraft.client.gui.screen.Screen {
      private Clicker() {
         super(net.minecraft.text.Text.empty());
      }

      static void click(net.minecraft.text.ClickEvent e) {
         handleClickEvent(e, MinecraftClient.getInstance(), null);
      }
   }

   private static void guiScale(MinecraftClient mc, int s) {
      mc.options.getGuiScale().setValue(s);
      mc.onResolutionChanged();
   }

   private static void tick(MinecraftClient mc) {
      tick++;
      // Again once the game is up, in case the window wasn't ready at init
      if (tick == 1) placeWindow(mc);
      if (spin && mc.player != null) {
         mc.player.setYaw(mc.player.getYaw() + 24.0F);
         mc.player.setPitch(10.0F);
      }

      if (done) {
         if (++wait >= 40) mc.scheduleStop();
         return;
      }

      if (scene < 0) {
         if (!(mc.currentScreen instanceof TitleScreen) || tick < 60) return;
         savedR = VoidCyanClient.primaryColorR;
         savedG = VoidCyanClient.primaryColorG;
         savedB = VoidCyanClient.primaryColorB;
         SettingsStyle.save(savedStyle);
         VisualTweaks.save(savedStyle);
         savedFolded = BaseSettingsScreen.foldedString();
         savedHalo = com.voidcyan.client.cosmetic.Cosmetics.haloEnabled;
         savedFovOn = VoidCyanClient.isCustomFovEnabled;
         savedFov = VoidCyanClient.customFov;
         savedHaloStyle = com.voidcyan.client.cosmetic.Cosmetics.haloStyle;
         GuiLook.save(savedStyle);
         savedCardOpacity = VoidCyanClient.guiCardOpacity;
         savedFont = com.voidcyan.client.util.ClientFonts.font;
         long handle = mc.getWindow().getHandle();
         // On the Roblox window's spot when one was saved (out of the way), else a full HD window
         int[] size = placeWindow(mc);
         if (size == null) {
            size = new int[]{1920, 1080};
            GLFW.glfwSetWindowSize(handle, 1920, 1080);
         }
         mc.options.getGuiScale().setValue(size[1] < 900 ? 2 : 3);
         mc.onResolutionChanged();
         GLFW.glfwSetCursorPos(handle, size[0] - 1, size[1] - 1);
         buildScenes(mc);
         scene = 0;
         wait = 0;
         SCENES.get(0).setup().run();
         return;
      }

      Scene s = SCENES.get(scene);
      if (!s.ready().getAsBoolean()) {
         wait = 0;
         return;
      }

      if (++wait < 30) return;
      if (!shotTaken) {
         if (pendingShot == null) pendingShot = "uitest_" + s.name() + ".png";
         return;
      }

      shotTaken = false;
      scene++;
      wait = 0;
      if (scene >= SCENES.size()) {
         theme(savedR << 16 | savedG << 8 | savedB);
         SettingsStyle.load(savedStyle);
         VisualTweaks.load(savedStyle);
         BaseSettingsScreen.loadFolded(savedFolded);
         GuiLook.load(savedStyle);
         VoidCyanClient.guiCardOpacity = savedCardOpacity;
         com.voidcyan.client.util.ClientFonts.font = savedFont;
         FeatureModules.on[FeatureModules.MBLUR] = false;
         spin = false;
         done = true;
         wait = 0;
         return;
      }

      SCENES.get(scene).setup().run();
   }
}
