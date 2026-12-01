package com.voidcyan.client.screen;

import com.voidcyan.client.OptimizeManager;
import com.voidcyan.client.cosmetic.Outfit;
import com.voidcyan.client.module.FakePlayers;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.Perspective;

/**
 * Dev-only FPS benchmark. When the file "voidcyan-perftest" exists in the game folder, the client loads the test world
 * with an uncapped frame rate and measures a list of scenes (HUD off/on, cosmetics off/yours/all, fake players), each
 * after a short warm-up: average FPS, 1% lows and frame time go to perf/results.txt, and a Java Flight Recorder
 * profile of each scene to perf/<scene>.jfr. Then it quits. Does nothing in normal play.
 */
public final class PerfTest {
   private record Phase(String name, Runnable setup) {
   }

   private static final int WARMUP_TICKS = 60, MEASURE_TICKS = 200;
   private static final List<Phase> PHASES = new ArrayList<>();
   private static boolean active, measuring, worldStarted;
   private static int tick, phase = -1, phaseTick, settle;
   private static long lastFrame;
   private static float[] frameMs = new float[8192];
   private static int frames;
   private static long measureStart;
   private static jdk.jfr.Recording recording;
   private static int[] yourOutfit;
   private static final StringBuilder results = new StringBuilder();

   private PerfTest() {
   }

   public static void init() {
      if (!new File(MinecraftClient.getInstance().runDirectory, "voidcyan-perftest").exists()) return;
      active = true;
      try {
         String mode = Files.readString(new File(MinecraftClient.getInstance().runDirectory, "voidcyan-perftest").toPath());
         builtin = mode.contains("builtin");
         waypoints = mode.contains("waypoints");
         optimizeMode = mode.contains("optimize");
         compareMode = mode.contains("compare");
         auraMode = mode.contains("auras");
         emoteMode = mode.contains("emotes");
         setsMode = mode.contains("sets");
         setsWardrobe = mode.contains("wardrobe");
         if (setsMode) {
            // "sets" alone: every set; "sets 3 5 p2": only those sets ("pN" = High School pack N); "wardrobe": then the Sets tab
            for (String w : mode.trim().split("\\s+")) {
               try {
                  if (w.startsWith("p")) setsPick.add(100 + Integer.parseInt(w.substring(1)));
                  else setsPick.add(Integer.parseInt(w));
               } catch (NumberFormatException ignored) {
               }
            }
         }
      } catch (Exception ignored) {
      }
      ClientTickEvents.END_CLIENT_TICK.register(PerfTest::tick);
   }

   /** End of every frame: the frame's time, while a scene is being measured. */
   public static void frameEnd() {
      if (!active) return;
      long now = System.nanoTime();
      if (measuring && lastFrame != 0L) {
         if (frames == frameMs.length) frameMs = Arrays.copyOf(frameMs, frames * 2);
         frameMs[frames++] = (now - lastFrame) / 1.0E6F;
      }
      lastFrame = now;
   }

   /** "builtin" in the trigger file: runs the in-game benchmark (Benchmark) twice and screenshots its results instead. */
   private static boolean builtin;
   private static int bStep, bWait, bRuns, bLoadShot;

   private static void tick(MinecraftClient mc) {
      tick++;
      if (tick == 1) UiShotTest.placeWindowForTests(mc);
      if (phase < 0) {
         if (!worldStarted) {
            if (!(mc.currentScreen instanceof TitleScreen) || tick < 60) return;
            UiShotTest.placeWindowForTests(mc);
            mc.options.pauseOnLostFocus = false;
            mc.options.getMaxFps().setValue(260);
            mc.options.getEnableVsync().setValue(false);
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            OptimizeManager.afkFps = 0;
            mc.createIntegratedServerLoader().start("New World", () -> {});
            worldStarted = true;
            return;
         }
         if (mc.world != null && mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) mc.setScreen(null);
         if (mc.player != null && mc.currentScreen instanceof net.minecraft.client.gui.screen.DeathScreen) {
            mc.player.requestRespawn();
            mc.setScreen(null);
         }
         if (optimizeMode && settle >= 240) {
            optimizeTick(mc);
            return;
         }
         if (emoteMode && settle >= 240) {
            emoteTick(mc);
            return;
         }
         if (setsMode && settle >= 240) {
            setsTick(mc);
            return;
         }
         if (auraMode && settle >= 240) {
            auraTick(mc);
            return;
         }
         if (compareMode && settle >= 240) {
            compareTick(mc);
            return;
         }
         if (builtin && settle >= 240) {
            builtinTick(mc);
            return;
         }
         if (waypoints && settle >= 240) {
            waypointTick(mc);
            return;
         }
         if (mc.world == null || mc.player == null || mc.currentScreen != null || mc.player.age < 100) return;
         if (settle == 0) setupWorld(mc);
         // Let the chunks around the new spot build before measuring anything
         if (++settle < 240) return;
         if (builtin || waypoints || optimizeMode || compareMode || auraMode || emoteMode || setsMode) return;
         buildPhases(mc);
         startPhase(mc, 0);
         return;
      }
      phaseTick++;
      // Count which code adds the HUD's elements during the warm-up of the HUD-on scenes
      String pn = PHASES.get(phase).name();
      com.voidcyan.client.module.HudFrameCache.trace = phaseTick < WARMUP_TICKS && !mc.options.hudHidden && (pn.startsWith("b_") || pn.startsWith("f_") || pn.startsWith("h_"));
      if (phaseTick == WARMUP_TICKS) {
         dumpHudCallers(mc, PHASES.get(phase).name());
         startMeasuring();
      }
      if (phaseTick == WARMUP_TICKS + MEASURE_TICKS) {
         stopMeasuring(mc, PHASES.get(phase).name());
         if (phase + 1 < PHASES.size()) startPhase(mc, phase + 1);
         else finish(mc);
      }
   }

   /** Runs the in-game benchmark twice (so the second shows a comparison) and screenshots the results screen. */
   private static void builtinTick(MinecraftClient mc) {
      bWait++;
      switch (bStep) {
         case 0 -> {
            com.voidcyan.client.module.Benchmark.devShot = UiShotTest::shot;
            String err = com.voidcyan.client.module.Benchmark.start();
            System.out.println("[perf] builtin benchmark start: " + (err == null ? "ok" : err));
            bRuns++;
            bStep = 1;
            bWait = 0;
         }
         case 1 -> {
            if (bWait % 100 == 0) System.out.println("[perf] benchmark: " + com.voidcyan.client.module.Benchmark.loadingStatus());
            if (mc.currentScreen instanceof BenchmarkLoadingScreen && ++bLoadShot == 8) UiShotTest.shot("bench_loading.png");
            if (com.voidcyan.client.module.Benchmark.running() || !(mc.currentScreen instanceof BenchmarkScreen)) return;
            bStep = 2;
            bWait = 0;
         }
         case 2 -> {
            if (bWait == 20) UiShotTest.shot("bench" + bRuns + "_a_top.png");
            if (bWait == 30) mc.currentScreen.mouseScrolled(0, 0, 0, -6);
            if (bWait == 36) UiShotTest.shot("bench" + bRuns + "_b_middle.png");
            if (bWait == 46) mc.currentScreen.mouseScrolled(0, 0, 0, -30);
            if (bWait == 52) UiShotTest.shot("bench" + bRuns + "_c_bottom.png");
            if (bWait < 62) return;
            // "Back to New World"
            com.voidcyan.client.module.Benchmark.goBack(mc);
            bStep = 3;
            bWait = 0;
         }
         case 3 -> {
            if (mc.world == null || mc.player == null || mc.currentScreen != null) {
               if (bWait > 1200) bStep = 4;
               return;
            }
            if (bWait < 1000) bWait = 1000;
            if (bWait == 1080) {
               UiShotTest.shot("bench_back.png");
               bStep = 4;
               bWait = 0;
            }
         }
         default -> {
            if (bWait == 1) {
               ClickGuiScreen.startTab = 3;
               ClickGuiScreen.startSubTab = 3;
               mc.setScreen(new ClickGuiScreen(null));
            }
            if (bWait == 40) UiShotTest.shot("bench_gui.png");
            if (bWait == 50) mc.scheduleStop();
         }
      }
   }

   /**
    * "optimize" in the trigger file: footage for a "more FPS" video. A warm-up benchmark run (screenshots every 10
    * ticks), a run with every Optimize setting off, then the Performance tab section by section while a recommended
    * set is turned on, then a run with it on (its results screen compares with the run before). Puts the user's
    * settings back and quits.
    */
   private static boolean optimizeMode;
   private static int oStep, oWait, oShot, oSec;
   private static Object[] oSaved;
   private static ClickGuiScreen oGui;
   private static final String[] O_SECTIONS = {"Entities", "Blocks", "Particles & Sky", "Sound", "Memory"};

   private static Object[] optSnapshot() {
      return new Object[]{OptimizeManager.optimizeItems, OptimizeManager.optimizeChests, OptimizeManager.optimizeSigns, OptimizeManager.optimizePlayers,
         OptimizeManager.glassBlocksView, OptimizeManager.hudFpsLimit, OptimizeManager.signTextDistance, OptimizeManager.optimizeSoundSpam,
         OptimizeManager.optimizePistons, OptimizeManager.optimizeChestLids, OptimizeManager.optimizeTnt, OptimizeManager.optimizeXpOrbs,
         OptimizeManager.optimizeFallingBlocks, OptimizeManager.optimizeFireworks, OptimizeManager.optimizeItemFrames, OptimizeManager.optimizeShadows,
         OptimizeManager.optimizePersistentChunks, OptimizeManager.cullHiddenMobs, OptimizeManager.entityDistance, OptimizeManager.blockEntityDistance,
         OptimizeManager.hideBlockParticles, OptimizeManager.hideExplosionParticles, OptimizeManager.hideWeather, OptimizeManager.unfocusedFps,
         OptimizeManager.afkFps, OptimizeManager.particleCapPerTick, OptimizeManager.particleDistance, OptimizeManager.nameTagDistance,
         OptimizeManager.hideClouds, OptimizeManager.freezeTextureAnimations, OptimizeManager.cleanOnLeave};
   }

   private static void optRestore(Object[] v) {
      int i = 0;
      OptimizeManager.optimizeItems = (Boolean)v[i++];
      OptimizeManager.optimizeChests = (Boolean)v[i++];
      OptimizeManager.optimizeSigns = (Boolean)v[i++];
      OptimizeManager.optimizePlayers = (Boolean)v[i++];
      OptimizeManager.glassBlocksView = (Boolean)v[i++];
      OptimizeManager.hudFpsLimit = (Integer)v[i++];
      OptimizeManager.signTextDistance = (Integer)v[i++];
      OptimizeManager.optimizeSoundSpam = (Boolean)v[i++];
      OptimizeManager.optimizePistons = (Boolean)v[i++];
      OptimizeManager.optimizeChestLids = (Boolean)v[i++];
      OptimizeManager.optimizeTnt = (Boolean)v[i++];
      OptimizeManager.optimizeXpOrbs = (Boolean)v[i++];
      OptimizeManager.optimizeFallingBlocks = (Boolean)v[i++];
      OptimizeManager.optimizeFireworks = (Boolean)v[i++];
      OptimizeManager.optimizeItemFrames = (Boolean)v[i++];
      OptimizeManager.optimizeShadows = (Boolean)v[i++];
      OptimizeManager.optimizePersistentChunks = (Boolean)v[i++];
      OptimizeManager.cullHiddenMobs = (Boolean)v[i++];
      OptimizeManager.entityDistance = (Integer)v[i++];
      OptimizeManager.blockEntityDistance = (Integer)v[i++];
      OptimizeManager.hideBlockParticles = (Boolean)v[i++];
      OptimizeManager.hideExplosionParticles = (Boolean)v[i++];
      OptimizeManager.hideWeather = (Boolean)v[i++];
      OptimizeManager.unfocusedFps = (Integer)v[i++];
      OptimizeManager.afkFps = (Integer)v[i++];
      OptimizeManager.particleCapPerTick = (Integer)v[i++];
      OptimizeManager.particleDistance = (Integer)v[i++];
      OptimizeManager.nameTagDistance = (Integer)v[i++];
      OptimizeManager.hideClouds = (Boolean)v[i++];
      OptimizeManager.freezeTextureAnimations = (Boolean)v[i++];
      OptimizeManager.cleanOnLeave = (Boolean)v[i++];
   }

   /** Everything off: the "before" run. FPS caps stay off in both runs so they can't touch the numbers. */
   private static void optAllOff() {
      OptimizeManager.optimizeItems = OptimizeManager.optimizeChests = OptimizeManager.optimizeSigns = OptimizeManager.optimizePlayers = false;
      OptimizeManager.glassBlocksView = OptimizeManager.optimizeSoundSpam = OptimizeManager.optimizePistons = OptimizeManager.optimizeChestLids = false;
      OptimizeManager.optimizeTnt = OptimizeManager.optimizeXpOrbs = OptimizeManager.optimizeFallingBlocks = OptimizeManager.optimizeFireworks = false;
      OptimizeManager.optimizeItemFrames = OptimizeManager.optimizeShadows = OptimizeManager.optimizePersistentChunks = OptimizeManager.cullHiddenMobs = false;
      OptimizeManager.hideBlockParticles = OptimizeManager.hideExplosionParticles = OptimizeManager.hideWeather = false;
      OptimizeManager.hideClouds = OptimizeManager.freezeTextureAnimations = OptimizeManager.cleanOnLeave = false;
      OptimizeManager.hudFpsLimit = OptimizeManager.unfocusedFps = OptimizeManager.afkFps = 0;
      OptimizeManager.entityDistance = OptimizeManager.blockEntityDistance = OptimizeManager.particleCapPerTick = 0;
      OptimizeManager.particleDistance = OptimizeManager.nameTagDistance = 0;
      OptimizeManager.signTextDistance = 48;
      com.voidcyan.client.module.HudFrameCache.invalidate();
   }

   /** The recommended set, one Performance section at a time. Nothing that hides players, TNT or fireworks. */
   private static void optSectionOn(String sec) {
      switch (sec) {
         case "Entities" -> {
            OptimizeManager.cullHiddenMobs = OptimizeManager.optimizeItems = true;
            OptimizeManager.entityDistance = 64;
            OptimizeManager.nameTagDistance = 32;
            OptimizeManager.optimizeShadows = OptimizeManager.optimizeItemFrames = OptimizeManager.optimizeXpOrbs = true;
         }
         case "Blocks" -> {
            OptimizeManager.optimizeChests = OptimizeManager.optimizeChestLids = OptimizeManager.optimizePistons = OptimizeManager.optimizeSigns = true;
            OptimizeManager.signTextDistance = 16;
            OptimizeManager.blockEntityDistance = 32;
         }
         case "Particles & Sky" -> {
            OptimizeManager.particleCapPerTick = 200;
            OptimizeManager.particleDistance = 32;
            OptimizeManager.hideBlockParticles = OptimizeManager.hideExplosionParticles = OptimizeManager.hideWeather = OptimizeManager.hideClouds = true;
         }
         case "Sound" -> OptimizeManager.optimizeSoundSpam = true;
         case "Memory" -> OptimizeManager.cleanOnLeave = true;
         default -> {
         }
      }
   }

   private static void optimizeTick(MinecraftClient mc) {
      oWait++;
      switch (oStep) {
         // 0 / 3 / 9: start a run (warm-up with screenshots, before, after)
         case 0, 3, 9 -> {
            if (oStep == 0 && oSaved == null) {
               oSaved = optSnapshot();
               optAllOff();
            }
            if (mc.world == null || mc.player == null || mc.currentScreen != null) return;
            com.voidcyan.client.module.Benchmark.devShot = null;
            profileBenchmark(mc, oStep == 0 ? "bench_warm" : oStep == 3 ? "bench_before" : "bench_after");
            String err = com.voidcyan.client.module.Benchmark.start();
            System.out.println("[opt] benchmark run " + oStep + " start: " + (err == null ? "ok" : err));
            oStep++;
            oWait = 0;
         }
         case 1, 4, 10 -> {
            if (oStep == 1 && com.voidcyan.client.module.Benchmark.running() && oWait % 10 == 0)
               UiShotTest.shot(String.format(java.util.Locale.ROOT, "opt_w_%04d.png", oShot++));
            if (com.voidcyan.client.module.Benchmark.running() || !(mc.currentScreen instanceof BenchmarkScreen)) return;
            oStep++;
            oWait = 0;
         }
         case 2, 5, 11 -> {
            String tag = oStep == 2 ? "warm" : oStep == 5 ? "before" : "after";
            if (oWait == 20) UiShotTest.shot("opt_" + tag + "_a_top.png");
            if (oWait == 30) mc.currentScreen.mouseScrolled(0, 0, 0, -6);
            if (oWait == 36) UiShotTest.shot("opt_" + tag + "_b_middle.png");
            if (oWait < 46) return;
            com.voidcyan.client.module.Benchmark.goBack(mc);
            oStep = oStep == 2 ? 3 : oStep == 5 ? 6 : 12;
            oWait = 0;
         }
         // back in the world: give the chunks a moment, then the next step
         case 6, 12 -> {
            if (mc.world == null || mc.player == null || mc.currentScreen != null) return;
            if (oWait < 1000) oWait = 1000;
            if (oWait < 1100) return;
            if (oStep == 12) {
               optRestore(oSaved);
               com.voidcyan.client.VoidCyanClient.saveConfig();
               System.out.println("[opt] done, settings restored");
               mc.scheduleStop();
               oStep = 99;
               return;
            }
            ClickGuiScreen.startTab = 3;
            ClickGuiScreen.startSubTab = 3;
            oGui = new ClickGuiScreen(null);
            mc.setScreen(oGui);
            oStep = 7;
            oWait = 0;
            oSec = -1;
         }
         // the Performance tab: overview, then each section off -> on
         case 7 -> {
            if (oWait == 40) {
               oGui.uiTestPerformance(null);
            }
            if (oWait == 70) UiShotTest.shot("opt_gui_00_overview.png");
            if (oWait < 80) return;
            int t = oWait - 80, sec = t / 90, k = t % 90;
            if (sec >= O_SECTIONS.length) {
               oGui.uiTestPerformance("Frame Rate");
               if (k == 30) UiShotTest.shot("opt_gui_90_framerate.png");
               if (k == 45) {
                  mc.setScreen(null);
                  oStep = 8;
                  oWait = 0;
               }
               return;
            }
            String name = O_SECTIONS[sec];
            if (k == 0) oGui.uiTestPerformance(name);
            if (k == 35) UiShotTest.shot(String.format(java.util.Locale.ROOT, "opt_gui_%02d_%s_off.png", sec + 1, slug(name)));
            if (k == 45) optSectionOn(name);
            if (k == 80) UiShotTest.shot(String.format(java.util.Locale.ROOT, "opt_gui_%02d_%s_on.png", sec + 1, slug(name)));
         }
         case 8 -> {
            if (mc.currentScreen != null) mc.setScreen(null);
            if (oWait < 100) return;
            oStep = 9;
            oWait = 0;
         }
         default -> {
         }
      }
   }

   /** "auras" in the trigger file: screenshots of the Attack Aura styles, the new Player / Hand Shader fills and the new player auras. */
   private static boolean auraMode;
   private static int aWait;
   private static Object[] aSaved;

   private static void auraTick(MinecraftClient mc) {
      int step = aWait / 30, k = aWait % 30;
      aWait++;
      String[] attack = {"HELIX", "ATOM", "AURA", "AURA"};
      int[] fills = {com.voidcyan.client.module.PlayerShaderFill.LIQUID, com.voidcyan.client.module.PlayerShaderFill.GLASS, com.voidcyan.client.module.PlayerShaderFill.FROST,
         com.voidcyan.client.module.PlayerShaderFill.PLASMA, com.voidcyan.client.module.PlayerShaderFill.CIRCUIT, com.voidcyan.client.module.PlayerShaderFill.AURORA};
      int[] force = {com.voidcyan.client.cosmetic.ForceAura.HOLOGRAM, com.voidcyan.client.cosmetic.ForceAura.LIQUID_GLASS, 15, 16, 17, 19, 21};
      if (aWait == 1) {
         aSaved = new Object[]{com.voidcyan.client.VoidCyanClient.attackIndicatorEnabled, com.voidcyan.client.VoidCyanClient.attackIndicatorStyle,
            com.voidcyan.client.VoidCyanClient.attackAuraForce, com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled, com.voidcyan.client.module.PlayerShaderFill.style,
            com.voidcyan.client.VoidCyanClient.isHandShaderEnabled, com.voidcyan.client.VoidCyanClient.handShaderStyle, com.voidcyan.client.cosmetic.Cosmetics.forceEnabled,
            com.voidcyan.client.cosmetic.Cosmetics.forceStyle};
         spawnFakes(mc, 1);
         for (var e : mc.world.getEntities()) {
            if (FakePlayers.isFake(e)) e.refreshPositionAndAngles(mc.player.getX(), mc.player.getY(), mc.player.getZ() + 3.0, 180.0F, 0.0F);
         }
         mc.options.hudHidden = false;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(12.0F);
      }
      if (k != 0 && k != 24) return;
      boolean shoot = k == 24;
      if (step < attack.length) {
         if (shoot) {
            UiShotTest.shot("aura_attack_" + step + "_" + attack[step].toLowerCase() + ".png");
            return;
         }
         com.voidcyan.client.VoidCyanClient.attackIndicatorEnabled = true;
         com.voidcyan.client.VoidCyanClient.attackIndicatorStyle = attack[step];
         com.voidcyan.client.VoidCyanClient.attackAuraForce = step == 2 ? 0 : 4;
      } else if (step < attack.length + fills.length) {
         int i = step - attack.length;
         if (shoot) {
            UiShotTest.shot("aura_shader_" + i + ".png");
            return;
         }
         com.voidcyan.client.VoidCyanClient.attackIndicatorEnabled = false;
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = true;
         com.voidcyan.client.module.PlayerShaderFill.style = fills[i];
         com.voidcyan.client.VoidCyanClient.isHandShaderEnabled = true;
         com.voidcyan.client.VoidCyanClient.handShaderStyle = fills[i];
      } else if (step < attack.length + fills.length + force.length) {
         int i = step - attack.length - fills.length;
         if (shoot) {
            UiShotTest.shot("aura_player_" + i + ".png");
            return;
         }
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = false;
         com.voidcyan.client.VoidCyanClient.isHandShaderEnabled = false;
         FakePlayers.clear();
         mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = true;
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = force[i];
      } else if (!shoot) {
         int i = 0;
         com.voidcyan.client.VoidCyanClient.attackIndicatorEnabled = (Boolean)aSaved[i++];
         com.voidcyan.client.VoidCyanClient.attackIndicatorStyle = (String)aSaved[i++];
         com.voidcyan.client.VoidCyanClient.attackAuraForce = (Integer)aSaved[i++];
         com.voidcyan.client.VoidCyanClient.isPlayerShaderEnabled = (Boolean)aSaved[i++];
         com.voidcyan.client.module.PlayerShaderFill.style = (Integer)aSaved[i++];
         com.voidcyan.client.VoidCyanClient.isHandShaderEnabled = (Boolean)aSaved[i++];
         com.voidcyan.client.VoidCyanClient.handShaderStyle = (Integer)aSaved[i++];
         com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = (Boolean)aSaved[i++];
         com.voidcyan.client.cosmetic.Cosmetics.forceStyle = (Integer)aSaved[i++];
         mc.options.hudHidden = false;
         mc.options.setPerspective(Perspective.FIRST_PERSON);
         mc.scheduleStop();
      }
   }

   /** "sets" in the trigger file: every cosmetic set (and High School pack) on you, shot from the front and the back, zoomed in. */
   private static boolean setsMode, setsWardrobe;
   private static final java.util.List<Integer> setsPick = new java.util.ArrayList<>();
   private static int sWait;

   private static void setsOff() {
      com.voidcyan.client.cosmetic.Cosmetics.wingsEnabled = com.voidcyan.client.cosmetic.Cosmetics.backEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = com.voidcyan.client.cosmetic.Cosmetics.capeEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.hatEnabled = com.voidcyan.client.cosmetic.Cosmetics.haloEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.hornsEnabled = com.voidcyan.client.cosmetic.Cosmetics.tailEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.auraEnabled = com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.handsEnabled = com.voidcyan.client.cosmetic.Cosmetics.bootsEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.helmetEnabled = com.voidcyan.client.cosmetic.Cosmetics.chestEnabled = false;
      com.voidcyan.client.cosmetic.Cosmetics.legsEnabled = false;
   }

   /** The camera on a circle round you: angle 0 = straight in front of you, 180 = behind. */
   private static void setsCamera(MinecraftClient mc, double angle) {
      double a = Math.toRadians(angle), d = 3.9;
      double ox = Math.sin(a) * d, oz = Math.cos(a) * d;
      double yaw = -Math.toDegrees(Math.atan2(-ox, -oz));
      com.voidcyan.client.module.Benchmark.devCamera = new double[]{mc.player.getX() + ox, mc.player.getY() + 1.45, mc.player.getZ() + oz, yaw, 5.0};
   }

   private static void setsTick(MinecraftClient mc) {
      sWait++;
      if (sWait == 1) {
         int x = mc.player.getBlockX(), y = mc.player.getBlockY() + 12, z = mc.player.getBlockZ();
         java.util.UUID id = mc.player.getUuid();
         var server = mc.getServer();
         server.execute(() -> {
            server.getCommandManager().parseAndExecute(server.getCommandSource(), "fill " + (x - 4) + " " + y + " " + (z - 4) + " " + (x + 4) + " " + y + " " + (z + 4) + " smooth_stone");
            server.getOverworld().setTimeOfDay(6000L);
            var sp = server.getPlayerManager().getPlayer(id);
            for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) sp.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
            sp.requestTeleport(x + 0.5, y + 1.0, z + 0.5);
         });
         mc.options.hudHidden = true;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = true;
         com.voidcyan.client.VoidCyanClient.customFov = 42;
         com.voidcyan.client.cosmetic.Emotes.enabled = false;
         setsOff();
         return;
      }
      mc.player.setYaw(0.0F);
      mc.player.setPitch(0.0F);
      mc.player.setBodyYaw(0.0F);
      mc.player.lastBodyYaw = 0.0F;
      mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
      if (sWait < 80) return;
      int nSets = com.voidcyan.client.cosmetic.SetParts.SETS.length, nPacks = com.voidcyan.client.cosmetic.SchoolPacks.PACKS.length;
      java.util.List<Integer> list = new java.util.ArrayList<>(setsPick);
      if (list.isEmpty()) {
         for (int i = 0; i < nSets; i++) list.add(i);
         for (int i = 0; i < nPacks; i++) list.add(100 + i);
      }
      int step = (sWait - 80) / 36, k = (sWait - 80) % 36;
      if (step < list.size()) {
         int id = list.get(step);
         String name = id >= 100 ? "pack" + (id - 100) : String.format("set%02d", id);
         if (k == 0) {
            setsOff();
            if (id >= 100) com.voidcyan.client.cosmetic.SchoolPacks.toggle(com.voidcyan.client.cosmetic.SchoolPacks.PACKS[id - 100]);
            else com.voidcyan.client.cosmetic.SetParts.toggle(com.voidcyan.client.cosmetic.SetParts.SETS[id]);
            com.voidcyan.client.cosmetic.Cosmetics.companionEnabled = false;
            // The last set's particles would still be drifting about
            mc.particleManager.clearParticles();
         }
         // A camera of our own, close in: from the front a little to one side, then from behind
         setsCamera(mc, k < 16 ? 28.0 : 152.0);
         if (k == 14) UiShotTest.shot("sets_" + name + "_a.png");
         if (k == 30) UiShotTest.shot("sets_" + name + "_b.png");
      } else if (setsWardrobe && sWait - 80 - list.size() * 36 <= 60) {
         // The wardrobe's Sets tab: the cards are drawn from the same models
         int w = sWait - 80 - list.size() * 36;
         if (w == 0) {
            setsOff();
            com.voidcyan.client.module.Benchmark.devCamera = null;
            com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
            mc.options.hudHidden = false;
            ClickGuiScreen g = new ClickGuiScreen(null);
            mc.setScreen(g);
            g.uiTestCosmetics(17);
         }
         if (w == 50) UiShotTest.shot("sets_wardrobe.png");
      } else {
         setsOff();
         com.voidcyan.client.module.Benchmark.devCamera = null;
         com.voidcyan.client.VoidCyanClient.isCustomFovEnabled = false;
         mc.setScreen(null);
         mc.scheduleStop();
      }
   }

   /** "emotes" in the trigger file: stands you on a stone platform and screenshots every emote mid-move, then the emote menu. */
   private static boolean emoteMode;
   private static int eWait;

   private static void emoteTick(MinecraftClient mc) {
      eWait++;
      if (eWait == 1) {
         int x = mc.player.getBlockX(), y = mc.player.getBlockY() + 6, z = mc.player.getBlockZ();
         java.util.UUID id = mc.player.getUuid();
         var server = mc.getServer();
         server.execute(() -> {
            server.getCommandManager().parseAndExecute(server.getCommandSource(), "fill " + (x - 5) + " " + y + " " + (z - 5) + " " + (x + 5) + " " + y + " " + (z + 5) + " smooth_stone");
            server.getPlayerManager().getPlayer(id).requestTeleport(x + 0.5, y + 1.0, z + 0.5);
         });
         mc.options.hudHidden = true;
         mc.player.setYaw(0.0F);
         mc.player.setPitch(5.0F);
         return;
      }
      if (eWait < 60) return;
      int n = com.voidcyan.client.cosmetic.Emotes.NAMES.length, step = (eWait - 60) / 40, k = (eWait - 60) % 40;
      if (step < n) {
         if (k == 0) System.out.println("[emote] " + com.voidcyan.client.cosmetic.Emotes.NAMES[step] + ": " + com.voidcyan.client.cosmetic.Emotes.play(step));
         if (k == 24) UiShotTest.shot("emote_" + step + "_" + slug(com.voidcyan.client.cosmetic.Emotes.NAMES[step]) + ".png");
         if (k == 36) com.voidcyan.client.cosmetic.Emotes.stop();
      } else if (step == n) {
         if (k == 0) {
            mc.options.hudHidden = false;
            mc.setScreen(new EmoteScreen());
         }
         if (k == 24) UiShotTest.shot("emote_menu.png");
      } else if (step == n + 1) {
         if (k == 0) {
            ClickGuiScreen g = new ClickGuiScreen(null);
            mc.setScreen(g);
            g.uiTestCosmetics(27);
         }
         if (k == 30) UiShotTest.shot("emote_wardrobe.png");
      } else {
         mc.setScreen(null);
         mc.scheduleStop();
      }
   }

   /** "compare" in the trigger file: Unoptimized vs Optimized through the real start path, screenshots of the result. */
   private static boolean compareMode;
   private static int cStep, cWait;

   private static void compareTick(MinecraftClient mc) {
      cWait++;
      switch (cStep) {
         case 0 -> {
            if (mc.world == null || mc.player == null || mc.currentScreen != null) return;
            System.out.println("[cmp] start: " + com.voidcyan.client.module.Benchmark.startCompare());
            cStep = 1;
            cWait = 0;
         }
         case 1 -> {
            int pass = com.voidcyan.client.module.Benchmark.comparePass();
            if (pass > 0) profileBenchmark(mc, pass == 1 ? "cmp_off" : "cmp_on");
            if (com.voidcyan.client.module.Benchmark.running() || !(mc.currentScreen instanceof BenchmarkScreen)) return;
            cStep = 2;
            cWait = 0;
         }
         default -> {
            if (cWait == 20) UiShotTest.shot("cmp_a_top.png");
            if (cWait == 30) mc.currentScreen.mouseScrolled(0, 0, 0, -8);
            if (cWait == 36) UiShotTest.shot("cmp_b_middle.png");
            if (cWait == 50) {
               System.out.println("[cmp] after: hudFpsLimit=" + OptimizeManager.hudFpsLimit + " hideClouds=" + OptimizeManager.hideClouds);
               mc.scheduleStop();
            }
         }
      }
   }

   /** A Flight Recorder profile of the next benchmark flythrough (only the measured part), to perf/<name>.jfr. */
   private static void profileBenchmark(MinecraftClient mc, String name) {
      com.voidcyan.client.module.Benchmark.devRunStart = () -> {
         try {
            recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
            recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1));
            recording.start();
         } catch (Exception e) {
            System.out.println("[perf] no flight recorder: " + e);
            recording = null;
         }
      };
      com.voidcyan.client.module.Benchmark.devRunEnd = () -> {
         if (recording == null) return;
         File dir = new File(mc.runDirectory, "perf");
         dir.mkdirs();
         try {
            recording.stop();
            recording.dump(new File(dir, name + ".jfr").toPath());
            recording.close();
         } catch (Exception e) {
            System.out.println("[perf] recording failed: " + e);
         }
         recording = null;
      };
   }

   private static String slug(String s) {
      return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "");
   }

   /** "waypoints" in the trigger file: places test waypoints, screenshots them from a few angles, then the friends tab. */
   private static boolean waypoints;
   private static int wWait;
   private static List<com.voidcyan.client.util.WaypointManager.Waypoint> savedWaypoints;
   private static int savedHudFps;
   private static ClickGuiScreen friendsGui;

   private static void look(MinecraftClient mc, double x, double z) {
      double dx = x + 0.5 - mc.player.getX(), dz = z + 0.5 - mc.player.getZ();
      mc.player.setYaw((float)(-Math.toDegrees(Math.atan2(dx, dz))));
      mc.player.setPitch(4.0F);
   }

   private static void waypointTick(MinecraftClient mc) {
      wWait++;
      var wpm = com.voidcyan.client.util.WaypointManager.waypoints;
      int px = mc.player == null ? 0 : mc.player.getBlockX(), py = mc.player == null ? 64 : mc.player.getBlockY(), pz = mc.player == null ? 0 : mc.player.getBlockZ();
      switch (wWait) {
         case 1 -> {
            savedWaypoints = new ArrayList<>(wpm);
            wpm.clear();
            String dim = mc.world.getRegistryKey().getValue().getPath();
            wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Base", px + 4, py, pz + 12, dim, 0x22D3EE, true, true, 15, 100, true, true, "minecraft:red_bed", 0));
            wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Farm", px - 30, py + 15, pz + 70, dim, 0x7CFF4D, true, true, 15, 100, true, true, "minecraft:wheat", 1));
            wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Far Village", px + 400, py, pz + 2400, dim, 0xFFAA33, true, true, 15, 100, true, true, "minecraft:emerald", 0));
            wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Behind", px, py, pz - 60, dim, 0xF472B6, true, true, 15, 100, true, true, "minecraft:compass", 0));
            wpm.add(new com.voidcyan.client.util.WaypointManager.Waypoint("Mine", px - 150, py - 30, pz + 20, dim, 0xA855F7, true, true, 15, 100, true, true, "minecraft:diamond_pickaxe", 0));
            com.voidcyan.client.VoidCyanClient.isWaypointsEnabled = true;
            savedHudFps = OptimizeManager.hudFpsLimit;
            OptimizeManager.hudFpsLimit = 9;
            mc.options.hudHidden = false;
            mc.player.setYaw(0.0F);
            mc.player.setPitch(4.0F);
         }
         case 40 -> UiShotTest.shot("wp_a_front.png");
         case 45 -> look(mc, px + 400, pz + 2400);
         case 75 -> UiShotTest.shot("wp_b_far_looking.png");
         case 80 -> mc.player.setYaw(180.0F);
         case 110 -> UiShotTest.shot("wp_c_turned_around.png");
         case 115 -> {
            mc.player.setYaw(0.0F);
            com.voidcyan.client.VoidCyanClient.waypointBeams = false;
            com.voidcyan.client.VoidCyanClient.waypointHighlight = false;
         }
         case 145 -> UiShotTest.shot("wp_d_no_beam_no_highlight.png");
         case 150 -> {
            com.voidcyan.client.VoidCyanClient.waypointBeams = true;
            com.voidcyan.client.VoidCyanClient.waypointHighlight = true;
            com.voidcyan.client.VoidCyanClient.waypointMarkerScale = 150;
            look(mc, px + 4, pz + 12);
            mc.player.setPitch(20.0F);
         }
         case 175 -> UiShotTest.shot("wp_e_close_scaled.png");
         case 180 -> {
            com.voidcyan.client.VoidCyanClient.waypointMarkerScale = 100;
            WaypointsScreen s = new WaypointsScreen(null);
            mc.setScreen(s);
            s.uiTestSettings(true);
         }
         case 210 -> UiShotTest.shot("wp_f_settings.png");
         case 211 -> {
            if (mc.currentScreen instanceof WaypointsScreen s) s.uiTestScrollSettings();
         }
         case 213 -> UiShotTest.shot("wp_f2_settings_bottom.png");
         case 215 -> {
            if (mc.currentScreen instanceof WaypointsScreen s) s.uiTestSettings(false);
         }
         case 240 -> UiShotTest.shot("wp_g_editor.png");
         case 245 -> {
            com.voidcyan.client.social.FriendManager.uiTestFill();
            ClickGuiScreen.startTab = 4;
            friendsGui = new ClickGuiScreen(null);
            mc.setScreen(friendsGui);
         }
         case 275 -> friendsGui.friendsPanel().uiTest(0, "SkyRunner");
         case 290 -> UiShotTest.shot("fr_a_friends.png");
         case 295 -> {
            long t = System.currentTimeMillis();
            com.voidcyan.client.chess.ChessNet.INVITES.add(new com.voidcyan.client.chess.ChessNet.Invite("SkyRunner", "test1", com.voidcyan.client.chess.ChessGame.BLACK, 300_000L, 0L, t - 20_000L));
            com.voidcyan.client.chess.ChessNet.INVITES.add(new com.voidcyan.client.chess.ChessNet.Invite("PixelWitch", "test2", com.voidcyan.client.chess.ChessGame.WHITE, 180_000L, 2_000L, t));
            com.voidcyan.client.chess.ChessNet.pendingTo = "BlockBuilder";
            friendsGui.friendsPanel().uiTest(1, null);
         }
         case 310 -> UiShotTest.shot("fr_b_requests.png");
         case 315 -> friendsGui.friendsPanel().uiTest(2, null);
         case 330 -> UiShotTest.shot("fr_c_add.png");
         case 335 -> friendsGui.friendsPanel().uiTest(3, null);
         case 350 -> UiShotTest.shot("fr_d_settings.png");
         case 355 -> {
            com.voidcyan.client.social.FriendManager.uiTestClear();
            com.voidcyan.client.chess.ChessNet.INVITES.clear();
            com.voidcyan.client.chess.ChessNet.pendingTo = null;
            mc.setScreen(null);
            wpm.clear();
            wpm.addAll(savedWaypoints);
            OptimizeManager.hudFpsLimit = savedHudFps;
         }
         case 370 -> mc.scheduleStop();
         default -> {
         }
      }
   }

   private static void setupWorld(MinecraftClient mc) {
      var server = mc.getServer();
      java.util.UUID id = mc.player.getUuid();
      // On the server thread: touching the world from the client thread crashes it now and then
      server.execute(() -> {
      var sp = server.getPlayerManager().getPlayer(id);
      for (String cmd : new String[]{"weather clear", "time set 6000", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "kill @e[type=!player]"}) {
         server.getCommandManager().parseAndExecute(server.getCommandSource(), cmd);
      }
      sp.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
      var sw = server.getOverworld();
      // A spot on the ground away from the test platforms, so there is real terrain in view
      int x = 400, z = 400;
      sw.getChunk(x >> 4, z >> 4);
      int y = sw.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z);
      sp.requestTeleport(x + 0.5, y + 0.1, z + 0.5);
      });
      mc.player.setYaw(0.0F);
      mc.player.setPitch(10.0F);
      com.voidcyan.client.VoidCyanClient.freelookActive = false;
      mc.options.setPerspective(Perspective.FIRST_PERSON);
      yourOutfit = new int[Outfit.COUNT];
      for (int i = 0; i < Outfit.COUNT; i++) yourOutfit[i] = Outfit.get(i);
   }

   private static void wear(int[] o) {
      for (int i = 0; i < Outfit.COUNT; i++) Outfit.set(i, o[i]);
   }

   private static int[] none() {
      int[] o = new int[Outfit.COUNT];
      Arrays.fill(o, -1);
      return o;
   }

   /** Something in every slot (the heavier styles: big wings, an aura, a pet). */
   private static int[] everything() {
      return new int[]{3, 0, -1, 3, 3, 3, 3, 11, 1, 5, 10, 0, 0, 0};
   }

   private static void spawnFakes(MinecraftClient mc, int n) {
      FakePlayers.clear();
      for (int i = 0; i < n; i++) {
         FakePlayers.spawn("Bench" + i);
      }
      // In two rows in front of the camera
      int i = 0;
      for (var e : mc.world.getEntities()) {
         if (!FakePlayers.isFake(e)) continue;
         double fx = mc.player.getX() + (i % 4 - 1.5) * 1.6, fz = mc.player.getZ() + 3.5 + (i / 4) * 2.0;
         e.refreshPositionAndAngles(fx, mc.player.getY(), fz, 180.0F, 0.0F);
         i++;
      }
   }

   private static void buildPhases(MinecraftClient mc) {
      // Not a real result: the first scene's numbers come out low while things settle in
      PHASES.add(new Phase("0_warmup_ignore", () -> {
         mc.options.hudHidden = true;
         mc.options.setPerspective(Perspective.FIRST_PERSON);
      }));
      PHASES.add(new Phase("a_first_person_hud_off", () -> {
         mc.options.hudHidden = true;
         mc.options.setPerspective(Perspective.FIRST_PERSON);
      }));
      PHASES.add(new Phase("b_first_person_hud_on", () -> mc.options.hudHidden = false));
      PHASES.add(new Phase("c_third_person_no_cosmetics", () -> {
         wear(none());
         mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
      }));
      PHASES.add(new Phase("d_third_person_your_cosmetics", () -> wear(yourOutfit)));
      PHASES.add(new Phase("e_third_person_all_cosmetics", () -> wear(everything())));
      PHASES.add(new Phase("f_8_fakes_no_cosmetics", () -> {
         wear(none());
         spawnFakes(mc, 8);
      }));
      PHASES.add(new Phase("g_8_fakes_your_cosmetics", () -> wear(yourOutfit)));
      PHASES.add(new Phase("h_8_fakes_all_cosmetics", () -> wear(everything())));
   }

   private static void startPhase(MinecraftClient mc, int i) {
      phase = i;
      phaseTick = 0;
      PHASES.get(i).setup().run();
   }

   private static void dumpHudCallers(MinecraftClient mc, String name) {
      var callers = com.voidcyan.client.module.HudFrameCache.CALLERS;
      int traced = com.voidcyan.client.module.HudFrameCache.tracedFrames;
      if (callers.isEmpty() || traced == 0) return;
      StringBuilder sb = new StringBuilder("HUD elements per real HUD draw (" + traced + " draws)%n".formatted());
      int total = 0;
      for (int[] c : callers.values()) total += c[0];
      sb.append(String.format(java.util.Locale.ROOT, "%8.1f  TOTAL%n", total / (double)traced));
      callers.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(40)
         .forEach(en -> sb.append(String.format(java.util.Locale.ROOT, "%8.1f  %s%n", en.getValue()[0] / (double)traced, en.getKey())));
      callers.clear();
      com.voidcyan.client.module.HudFrameCache.tracedFrames = 0;
      File dir = new File(mc.runDirectory, "perf");
      dir.mkdirs();
      try {
         Files.writeString(new File(dir, "hud_" + name + ".txt").toPath(), sb.toString());
      } catch (Exception ignored) {
      }
   }

   private static void startMeasuring() {
      com.voidcyan.client.cosmetic.FastXf.culled = 0L;
      com.voidcyan.client.cosmetic.FastXf.drawn = 0L;
      frames = 0;
      lastFrame = 0L;
      measureStart = System.nanoTime();
      measuring = true;
      try {
         recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
         recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(2));
         recording.start();
      } catch (Exception e) {
         System.out.println("[perf] no flight recorder: " + e);
         recording = null;
      }
   }

   private static void stopMeasuring(MinecraftClient mc, String name) {
      measuring = false;
      double secs = (System.nanoTime() - measureStart) / 1.0E9;
      File dir = new File(mc.runDirectory, "perf");
      dir.mkdirs();
      if (recording != null) {
         try {
            recording.stop();
            recording.dump(new File(dir, name + ".jfr").toPath());
            recording.close();
         } catch (Exception e) {
            System.out.println("[perf] recording failed: " + e);
         }
         recording = null;
      }
      float[] sorted = Arrays.copyOf(frameMs, frames);
      Arrays.sort(sorted);
      double sum = 0.0;
      for (float f : sorted) sum += f;
      double avgMs = frames == 0 ? 0.0 : sum / frames;
      // 1% low: the average FPS over the slowest 1% of frames
      int worst = Math.max(1, frames / 100);
      double worstSum = 0.0;
      for (int k = 0; k < worst && k < frames; k++) worstSum += sorted[frames - 1 - k];
      double low1 = worstSum <= 0.0 ? 0.0 : 1000.0 / (worstSum / worst);
      String line = String.format(java.util.Locale.ROOT, "%-34s fps %7.1f   1%%low %7.1f   avg %6.3f ms   p50 %6.3f ms   frames %d   cosm faces/frame %d drawn %d culled",
         name, frames / secs, low1, avgMs, frames == 0 ? 0.0 : sorted[frames / 2], frames,
         frames == 0 ? 0 : com.voidcyan.client.cosmetic.FastXf.drawn / frames, frames == 0 ? 0 : com.voidcyan.client.cosmetic.FastXf.culled / frames);
      System.out.println("[perf] " + line);
      results.append(line).append('\n');
      try {
         Files.writeString(new File(dir, "results.txt").toPath(), results.toString());
      } catch (Exception ignored) {
      }
   }

   private static void finish(MinecraftClient mc) {
      FakePlayers.clear();
      wear(yourOutfit);
      mc.options.hudHidden = false;
      mc.options.setPerspective(Perspective.FIRST_PERSON);
      mc.scheduleStop();
   }
}
