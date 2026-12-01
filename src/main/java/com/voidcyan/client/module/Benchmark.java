package com.voidcyan.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.voidcyan.client.OptimizeManager;
import com.voidcyan.client.VoidCyanClient;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BannerBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.SkullBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.InactivityFpsLimit;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.rule.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Built-in FPS benchmark (Optimize tab, or /benchmark), made like the ones in games: it leaves your world or server,
 * builds its own test world (always the same one), and flies the camera through 10 scenes, each made to load the game
 * in a different way: far terrain, a forest, a town, a crowd of mobs, a room of chests and banners, water and glass,
 * a particle storm, a PvP fight in your cosmetics, TNT and a night thunderstorm. Every frame is measured, so the results
 * show your average FPS, your 1% lows, a graph of the whole run and which scene was the slowest, with the setting that
 * helps most for it. Afterwards the test world is deleted and one click takes you back to where you were.
 * <p>
 * Other programs change the result a lot (a game or a video in the background can take a third of your FPS), so while
 * it runs it also watches how busy the rest of the PC is and which programs were using it, and whether the window lost
 * focus. Every run is saved, so you can compare before and after changing a setting.
 * <p>
 * Nothing it changes is kept: FPS limit, VSync, AFK / unfocused limits and the camera go back to how they were, and
 * the fighters in the PvP scene only exist on your screen.
 */
public final class Benchmark {
   private static final Logger LOG = LoggerFactory.getLogger("VoidCyan Benchmark");
   public static final String[] SCENES = {
      "Landscape", "Forest Road", "Town", "Mob Crowd", "Storage Room", "Water & Glass", "Particle Storm", "PvP Arena", "Explosions", "Night Storm"
   };
   public static final String[] SCENE_INFO = {
      "High over the whole map, far terrain", "Low along a road through trees and grass", "Houses, windows, lanterns and villagers",
      "50 animals and monsters in a pen", "Chests, banners, signs, heads and shulkers", "See-through glass, a pool and a waterfall",
      "Campfires, fire and thousands of particles", "8 armored players fighting in your cosmetics", "TNT blowing up a row of houses",
      "Rain, thunder and lightning at night"
   };
   public static final int LANDSCAPE = 0, FOREST = 1, TOWN = 2, MOBS = 3, STORAGE = 4, WATER = 5, PARTICLES = 6, ARENA = 7, BOOM = 8, STORM = 9;
   private static final long SCENE_NS = 6_000_000_000L, SETTLE_NS = 800_000_000L;
   /** The FPS graph has one point per half second. */
   public static final long BIN_NS = 500_000_000L;
   public static final float SCENE_SECONDS = SCENE_NS / 1.0E9F;
   public static final int BINS = (int)(SCENES.length * SCENE_NS / BIN_NS);
   /** The flythrough itself; building the test world takes another 15-30 seconds. */
   public static final int SECONDS = (int)(SCENES.length * SCENE_NS / 1_000_000_000L);
   private static final int KEEP = 30;
   // The test world: always the same seed and the same scenes, so runs can be compared
   private static final long SEED = 3_141_592_653L;
   private static final String FOLDER = "voidcyan-benchmark", LEVEL_NAME = "VoidCyan Benchmark", MARKER = "voidcyan-benchmark.marker";
   private static final long DAY_TIME = 3500L, NIGHT_TIME = 18000L;

   /** One finished run, as saved in config/voidcyan/benchmarks.json. */
   public static final class Run {
      public int version = 2;
      public long time;
      /** Over all 10 scenes: average FPS, and the average FPS of the slowest 1% / 0.1% of frames. */
      public float avg, low1, low01;
      public float[] fps = new float[SCENES.length], low = new float[SCENES.length];
      /** FPS every half second over the whole run (BINS points). */
      public float[] timeline = new float[0];
      /** Share of the whole CPU other programs used during the run, 0..100 (-1 = unknown). */
      public float otherCpu = -1.0F;
      /** The busiest other programs, "Roblox 23%". */
      public List<String> busy = new ArrayList<>();
      /** Games and recorders that were open (they use the GPU even when their CPU use is low). */
      public List<String> open = new ArrayList<>();
      public boolean focusLost;
      public int renderDistance, width, height, hudFpsLimit, fpsCap;
      public boolean vsync;
      public String gpu = "";
      /** A Compare run: "off" = every Optimize setting off, "on" = the Optimized preset. "" = a normal run with your settings. */
      public String mode = "";
      /** Both runs of one Compare have the same id here (0 = not part of one). */
      public long pair;

      public float ms(int scene) {
         return this.fps[scene] <= 0.0F ? 0.0F : 1000.0F / this.fps[scene];
      }

      /** Other programs were busy enough to pull the numbers down. */
      public boolean busyPc() {
         return this.otherCpu >= 15.0F || !this.open.isEmpty();
      }

      /** Something made this run unreliable. */
      public boolean noisy() {
         return this.busyPc() || this.focusLost;
      }

      /** The scene with the lowest FPS. */
      public int slowest() {
         int s = 0;
         for (int i = 1; i < this.fps.length; i++) if (this.fps[i] < this.fps[s]) s = i;
         return s;
      }
   }

   private enum Phase {
      IDLE, LEAVING, JOINING, BUILDING, PRELOAD, RUNNING
   }

   /** One scene's spot: the middle of its pad and the height of its floor (the grass layer). */
   private static final class Site {
      final int x, z, half;
      int y;

      Site(int x, int z, int half) {
         this.x = x;
         this.z = z;
         this.half = half;
      }
   }

   /** Where everything was built. Written once by the server thread, read by the camera. */
   private static final class Layout {
      int cx, cz, cy, sea;
      final Site[] sites = new Site[SITES];
      /** Height of the forest road all the way around (ROAD_STEPS points, smoothed). */
      final float[] road = new float[ROAD_STEPS];
      /** How far each orbit shot is lifted so it never goes through a hill or a tree. */
      final float[] lift = new float[SCENES.length];
      /** Where each orbit shot starts (degrees): the side of its scene with the clearest view. */
      final double[] start = new double[SCENES.length];
   }

   // The pads, on a ring around the middle (the forest and its road are inside the ring)
   private static final int S_TOWN = 0, S_MOBS = 1, S_STORAGE = 2, S_WATER = 3, S_FIRE = 4, S_ARENA = 5, S_BOOM = 6, SITES = 7;
   private static final int[] HALF = {13, 10, 10, 10, 10, 10, 12};
   private static final int RING = 44, ROAD_R = 16, ROAD_STEPS = 72, CHUNK_R = 5;
   private static final double FOREST_START = 200.0, FOREST_SWEEP = 140.0;
   /**
    * Orbit shots: {pad (-1 = the middle), radius, height, look-at height, start angle (relative to the pad's own
    * direction), sweep}. Close enough to fill the screen at a wide FOV.
    */
   private static final float[][] ORBITS = {
      {-1, 80, 42, 0, 30, 70},
      {},
      {S_TOWN, 22, 12, 4, -50, 90},
      {S_MOBS, 13, 6, 1, -50, 90},
      {S_STORAGE, 12, 6, 0, -40, 80},
      {S_WATER, 14, 11, 1, -50, 100},
      {S_FIRE, 12, 5, 3, -45, 90},
      {S_ARENA, 8, 3, 1.5F, -60, 120},
      {S_BOOM, 16, 9, 1, -30, 60},
      {-1, 36, 16, 6, 150, 70}
   };
   /** Pads get this much flat grass around them, so they never end in a cliff or a river right at the edge. */
   private static final int MARGIN = 3;

   private static volatile Phase phase = Phase.IDLE;
   private static long phaseStart, runStart, lastFrame;
   private static volatile Layout layout;
   private static volatile Build build;
   private static String status = "";
   private static int scene = -1, sceneTicks, ticks, terrainOk, cleanupTries = 1, cleanupTick;
   private static FloatArrayList[] frames;
   private static int[] bins;
   private static Run run;
   private static Load load;
   private static final List<Entity> ARENA_FAKES = new ArrayList<>();
   private static int bolts;
   /** Dev test: a screenshot of each scene (set by PerfTest). */
   public static Consumer<String> devShot;
   /** Dev test: called when the measured flythrough starts / ends (PerfTest profiles it). */
   public static Runnable devRunStart, devRunEnd;
   // Where you were before, to go back afterwards
   private static String originFolder, originName;
   private static ServerInfo originServer;
   // What the run changes, put back afterwards
   private static boolean saved;
   private static int sMaxFps, sAfk, sUnfocused;
   private static boolean sVsync, sPauseLost, sCopyCos;
   private static InactivityFpsLimit sInactive;
   private static Perspective sPersp;
   private static List<Run> history;
   /** Compare: 0 = a normal run, 1 = the unoptimized pass, 2 = the optimized pass. */
   private static int compare;
   private static long compareId;
   /** Your Optimize settings, put back after a Compare. */
   private static Object[] compareSaved;

   private Benchmark() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(Benchmark::tick);
      // Closing the game mid-run: put your FPS limit, VSync and AFK limits back before they get saved
      net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(Benchmark::restoreSettings);
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         Build b = build;
         if (b != null && b.server == server && !b.done && !b.failed) b.tick();
      });
   }

   /** From pressing Run until the results show. */
   public static boolean running() {
      return phase != Phase.IDLE;
   }

   /** Leaves the world or server you're in (after the current frame), builds the test world and runs. Returns why it can't, or null. */
   public static String start() {
      if (phase != Phase.IDLE) return "A benchmark is already running.";
      phase = Phase.LEAVING;
      phaseStart = System.nanoTime();
      MinecraftClient mc = MinecraftClient.getInstance();
      mc.send(Benchmark::leaveAndCreate);
      return null;
   }

   /**
    * Unoptimized vs Optimized: the same flythrough twice in a row, first with every Optimize setting off, then with
    * the Optimized preset on. Your own settings are put back afterwards. Returns why it can't, or null.
    */
   public static String startCompare() {
      if (phase != Phase.IDLE) return "A benchmark is already running.";
      compareSaved = OptimizeManager.snapshot();
      compareId = System.currentTimeMillis();
      compare = 1;
      OptimizeManager.allOff();
      return start();
   }

   /** 0 = a normal run, 1 = the unoptimized pass of a Compare, 2 = its optimized pass. */
   public static int comparePass() {
      return compare;
   }

   /** After the unoptimized pass: a fresh copy of the test world (the first one has been blown up), preset on. */
   private static void nextPass() {
      MinecraftClient mc = MinecraftClient.getInstance();
      for (Entity e : ARENA_FAKES) FakePlayers.removeFake(e);
      ARENA_FAKES.clear();
      layout = null;
      build = null;
      OptimizeManager.applyOptimized();
      leaveAndCreate();
   }

   // ---- going to the test world and back ----

   private static void leaveAndCreate() {
      MinecraftClient mc = MinecraftClient.getInstance();
      try {
         if (mc.world != null) {
            rememberOrigin(mc);
            mc.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
         }
         cleanup(mc);
         saveSettings(mc);
         String folder = FOLDER;
         for (int i = 2; mc.getLevelStorage().levelExists(folder) && i < 50; i++) folder = FOLDER + "-" + i;
         GameRules rules = new GameRules(DataConfiguration.SAFE_MODE.enabledFeatures());
         LevelInfo info = new LevelInfo(LEVEL_NAME, GameMode.SPECTATOR, false, Difficulty.NORMAL, true, rules, DataConfiguration.SAFE_MODE);
         phase = Phase.JOINING;
         phaseStart = System.nanoTime();
         mc.createIntegratedServerLoader().createAndStart(folder, info, new GeneratorOptions(SEED, false, false), WorldPresets::createDemoOptions, new TitleScreen());
      } catch (Throwable t) {
         LOG.error("Couldn't start the benchmark world", t);
         cancel(mc, "the test world couldn't be created");
      }
   }

   private static void rememberOrigin(MinecraftClient mc) {
      MinecraftServer srv = mc.getServer();
      if (srv != null) {
         if (isOurs(srv)) return;
         originFolder = folderOf(srv);
         originName = srv.getSaveProperties().getLevelName();
         originServer = null;
         return;
      }
      ServerInfo info = mc.getCurrentServerEntry();
      originFolder = null;
      originServer = info != null && !info.isRealm() ? info : null;
      originName = originServer == null ? null : originServer.name;
   }

   /** "Back to <world>" after a run, or null when you started it from the menu. */
   public static String originLabel() {
      return originFolder != null || originServer != null ? originName : null;
   }

   /** Rejoins the world or server you were in before the run. */
   public static void goBack(MinecraftClient mc) {
      if (originFolder != null && mc.getLevelStorage().levelExists(originFolder)) {
         mc.createIntegratedServerLoader().start(originFolder, () -> mc.setScreen(new TitleScreen()));
      } else if (originServer != null) {
         ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), mc, ServerAddress.parse(originServer.address), originServer, false, null);
      } else {
         mc.setScreen(new TitleScreen());
      }
   }

   private static String folderOf(MinecraftServer srv) {
      try {
         Path f = srv.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize().getFileName();
         return f == null ? null : f.toString();
      } catch (Exception e) {
         return null;
      }
   }

   private static boolean isOurs(MinecraftServer srv) {
      String f = folderOf(srv);
      return f != null && f.startsWith(FOLDER) && LEVEL_NAME.equals(srv.getSaveProperties().getLevelName());
   }

   /**
    * Deletes leftover test worlds: only folders named voidcyan-benchmark* that have the marker file the benchmark
    * writes into its own world, so nothing of yours can be touched. True when none are left.
    */
   private static boolean cleanup(MinecraftClient mc) {
      boolean clean = true;
      String inUse = mc.getServer() == null ? null : folderOf(mc.getServer());
      try (var dirs = Files.list(mc.getLevelStorage().getSavesDirectory())) {
         for (Path d : dirs.toList()) {
            String name = d.getFileName().toString();
            if (!name.startsWith(FOLDER) || !Files.isDirectory(d) || !Files.exists(d.resolve(MARKER))) continue;
            if (name.equals(inUse)) {
               clean = false;
               continue;
            }
            try (LevelStorage.Session s = mc.getLevelStorage().createSession(name)) {
               s.deleteSessionLock();
            } catch (Exception e) {
               // Still saving after you left it: tried again in a moment
               clean = false;
            }
         }
      } catch (Exception ignored) {
      }
      return clean;
   }

   private static void saveSettings(MinecraftClient mc) {
      if (saved) return;
      saved = true;
      sMaxFps = mc.options.getMaxFps().getValue();
      sVsync = mc.options.getEnableVsync().getValue();
      sInactive = mc.options.getInactivityFpsLimit().getValue();
      sAfk = OptimizeManager.afkFps;
      sUnfocused = OptimizeManager.unfocusedFps;
      sPauseLost = mc.options.pauseOnLostFocus;
      sPersp = mc.options.getPerspective();
      sCopyCos = FakePlayers.copyCosmetics;
      // Uncapped, and nothing that slows the game down on purpose (AFK / unfocused caps, the pause menu)
      mc.options.getMaxFps().setValue(260);
      mc.options.getEnableVsync().setValue(false);
      mc.options.getInactivityFpsLimit().setValue(InactivityFpsLimit.MINIMIZED);
      OptimizeManager.afkFps = 0;
      OptimizeManager.unfocusedFps = 0;
      mc.options.pauseOnLostFocus = false;
      FakePlayers.copyCosmetics = true;
      VoidCyanClient.freelookActive = false;
   }

   private static void restoreSettings(MinecraftClient mc) {
      if (compareSaved != null) {
         OptimizeManager.restore(compareSaved);
         compareSaved = null;
      }
      compare = 0;
      if (!saved) return;
      saved = false;
      mc.options.getMaxFps().setValue(sMaxFps);
      mc.options.getEnableVsync().setValue(sVsync);
      mc.options.getInactivityFpsLimit().setValue(sInactive);
      OptimizeManager.afkFps = sAfk;
      OptimizeManager.unfocusedFps = sUnfocused;
      mc.options.pauseOnLostFocus = sPauseLost;
      mc.options.setPerspective(sPersp);
      FakePlayers.copyCosmetics = sCopyCos;
   }

   /** Leaves the test world, puts your settings back and shows the results (or why it stopped). */
   private static void leave(MinecraftClient mc, String message) {
      for (Entity e : ARENA_FAKES) FakePlayers.removeFake(e);
      ARENA_FAKES.clear();
      if (mc.world != null && mc.getServer() != null && isOurs(mc.getServer())) mc.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
      restoreSettings(mc);
      layout = null;
      build = null;
      cleanupTries = 40;
      mc.setScreen(new com.voidcyan.client.screen.BenchmarkScreen(new TitleScreen(), message));
   }

   /** Stops the run: nothing is saved. */
   public static void cancel(MinecraftClient mc, String why) {
      if (phase == Phase.IDLE) return;
      phase = Phase.IDLE;
      if (load != null) load.stop();
      load = null;
      build = null;
      String msg = "Benchmark stopped: " + why + ". Nothing was saved.";
      mc.send(() -> leave(mc, msg));
   }

   /** Esc on the loading screen. */
   public static void cancelByUser() {
      cancel(MinecraftClient.getInstance(), "you pressed Esc");
   }

   // ---- every client tick ----

   private static void tick(MinecraftClient mc) {
      if (phase == Phase.IDLE) {
         if (cleanupTries > 0 && ++cleanupTick % 20 == 0 && (cleanup(mc) || --cleanupTries <= 0)) cleanupTries = 0;
         return;
      }
      long now = System.nanoTime();
      switch (phase) {
         case JOINING -> {
            MinecraftServer srv = mc.getServer();
            if (mc.world != null && mc.player != null && srv != null && isOurs(srv)) {
               if (mc.currentScreen instanceof GameMenuScreen) mc.setScreen(null);
               // Minecraft's own loading screens first
               if (mc.currentScreen != null) return;
               try {
                  Files.writeString(srv.getSavePath(WorldSavePath.ROOT).resolve(MARKER), "Test world of the VoidCyan benchmark, deleted after each run.");
               } catch (Exception ignored) {
               }
               build = new Build(srv);
               phase = Phase.BUILDING;
               phaseStart = now;
               mc.setScreen(new com.voidcyan.client.screen.BenchmarkLoadingScreen());
            } else if (now - phaseStart > 3_000_000_000L && mc.currentScreen instanceof TitleScreen && mc.getServer() == null) {
               cancel(mc, "the test world couldn't be created");
            } else if (now - phaseStart > 180_000_000_000L) {
               cancel(mc, "the test world took too long to start");
            }
         }
         case BUILDING -> {
            if (!inOurWorld(mc)) return;
            lock(mc);
            Build b = build;
            if (b == null || b.failed) {
               cancel(mc, b == null ? "it was stopped" : b.status);
            } else if (b.done) {
               phase = Phase.PRELOAD;
               phaseStart = now;
               terrainOk = 0;
            }
         }
         case PRELOAD -> {
            if (!inOurWorld(mc)) return;
            lock(mc);
            terrainOk = mc.worldRenderer.isTerrainRenderComplete() ? terrainOk + 1 : 0;
            long el = now - phaseStart;
            // The first pass of a Compare waits longer on the first shot, so warming up does not count against "unoptimized"
            long min = compare == 1 ? 12_000_000_000L : 4_000_000_000L;
            if (el > min && (terrainOk >= 20 || el > min + 11_000_000_000L)) startRun(mc);
         }
         case RUNNING -> running(mc, now);
         default -> {
         }
      }
   }

   private static boolean inOurWorld(MinecraftClient mc) {
      if (mc.world != null && mc.player != null && mc.getServer() != null) return true;
      cancel(mc, "the test world closed");
      return false;
   }

   /** No walking, flying or turning: the camera follows its path, and the player stays in the middle so the same chunks stay loaded. */
   private static void lock(MinecraftClient mc) {
      KeyBinding.unpressAll();
      if (mc.player != null) {
         mc.player.getAbilities().setFlySpeed(0.0F);
         mc.player.setVelocity(0.0, 0.0, 0.0);
      }
      if (mc.options.getPerspective() != Perspective.FIRST_PERSON) mc.options.setPerspective(Perspective.FIRST_PERSON);
      VoidCyanClient.freelookActive = false;
   }

   private static void startRun(MinecraftClient mc) {
      run = new Run();
      run.time = System.currentTimeMillis();
      run.renderDistance = mc.options.getClampedViewDistance();
      run.width = mc.getWindow().getFramebufferWidth();
      run.height = mc.getWindow().getFramebufferHeight();
      run.hudFpsLimit = OptimizeManager.hudFpsLimit;
      run.fpsCap = sMaxFps;
      run.vsync = sVsync;
      try {
         run.gpu = com.mojang.blaze3d.systems.RenderSystem.getDevice().getRenderer();
      } catch (Throwable ignored) {
      }
      frames = new FloatArrayList[SCENES.length];
      for (int i = 0; i < frames.length; i++) frames[i] = new FloatArrayList(4096);
      bins = new int[BINS];
      scene = -1;
      ticks = 0;
      bolts = 0;
      lastFrame = 0L;
      load = new Load();
      load.thread.start();
      build = null;
      if (devRunStart != null) devRunStart.run();
      runStart = System.nanoTime();
      phase = Phase.RUNNING;
      mc.setScreen(null);
   }

   private static void running(MinecraftClient mc, long now) {
      if (!inOurWorld(mc)) return;
      if (mc.currentScreen != null) {
         cancel(mc, mc.currentScreen instanceof GameMenuScreen ? "you pressed Esc" : "a menu was opened");
         return;
      }
      lock(mc);
      if (!mc.isWindowFocused()) run.focusLost = true;
      int s = (int)((now - runStart) / SCENE_NS);
      if (s >= SCENES.length) {
         finish(mc);
         return;
      }
      if (s != scene) {
         if (scene >= 0) endScene(scene);
         scene = s;
         sceneTicks = 0;
         startScene(mc, s);
      }
      sceneTick(mc, s, sceneTicks++);
      if (devShot != null && sceneTicks == 70) devShot.accept(String.format(Locale.ROOT, "bench_scene%02d.png", s + 1));
      if (ticks++ % 10 == 0 && mc.inGameHud != null) {
         long left = Math.max(0L, (runStart + SCENES.length * SCENE_NS - now) / 1_000_000_000L);
         mc.inGameHud.setOverlayMessage(Text.literal(compare == 1 ? "Unoptimized " : compare == 2 ? "Optimized " : "Benchmark ").formatted(Formatting.AQUA)
            .append(Text.literal((compare == 0 ? "" : "(run " + compare + " of 2)  ·  ") + (s + 1) + "/" + SCENES.length + "  ·  " + left + "s left  ·  Esc to stop").formatted(Formatting.GRAY)), false);
      }
   }

   /** End of every frame: the frame's time, for its scene (after the cut has settled) and the graph. */
   public static void frameEnd() {
      if (phase != Phase.RUNNING) return;
      long now = System.nanoTime(), el = now - runStart;
      if (lastFrame != 0L && el >= 0L) {
         int s = (int)(el / SCENE_NS);
         if (s < SCENES.length) {
            int bin = (int)(el / BIN_NS);
            if (bin < bins.length) bins[bin]++;
            if (el - s * SCENE_NS >= SETTLE_NS) frames[s].add((now - lastFrame) / 1.0E6F);
         }
      }
      lastFrame = now;
   }

   private static void finish(MinecraftClient mc) {
      endScene(scene);
      phase = Phase.IDLE;
      if (devRunEnd != null) devRunEnd.run();
      Run r = run;
      FloatArrayList all = new FloatArrayList();
      for (int i = 0; i < SCENES.length; i++) {
         float[] st = stats(frames[i].toFloatArray());
         r.fps[i] = st[0];
         r.low[i] = st[1];
         all.addAll(frames[i]);
      }
      float[] st = stats(all.toFloatArray());
      r.avg = st[0];
      r.low1 = st[1];
      r.low01 = st[2];
      r.timeline = new float[bins.length];
      for (int i = 0; i < bins.length; i++) r.timeline[i] = bins[i] * (1.0E9F / BIN_NS);
      if (load != null) load.finish(r);
      load = null;
      r.mode = compare == 1 ? "off" : compare == 2 ? "on" : "";
      r.pair = compare == 0 ? 0L : compareId;
      List<Run> h = history();
      h.add(r);
      while (h.size() > KEEP) h.remove(0);
      save();
      if (compare == 1) {
         compare = 2;
         phase = Phase.LEAVING;
         phaseStart = System.nanoTime();
         mc.send(Benchmark::nextPass);
         return;
      }
      mc.send(() -> leave(mc, null));
   }

   /** {average FPS, 1% low, 0.1% low} of these frame times (ms). */
   private static float[] stats(float[] ms) {
      int n = ms.length;
      if (n == 0) return new float[3];
      double sum = 0.0;
      for (float v : ms) sum += v;
      Arrays.sort(ms);
      return new float[]{(float)(n / (sum / 1000.0)), worst(ms, 0.01), worst(ms, 0.001)};
   }

   /** The average FPS over the slowest share of these (sorted) frames. */
   private static float worst(float[] sorted, double share) {
      int n = sorted.length, k = Math.max(1, (int)(n * share));
      double sum = 0.0;
      for (int i = 0; i < k; i++) sum += sorted[n - 1 - i];
      return sum <= 0.0 ? 0.0F : (float)(1000.0 / (sum / k));
   }

   // ---- the scenes ----

   private static void startScene(MinecraftClient mc, int s) {
      if (mc.inGameHud != null) {
         mc.inGameHud.setTitleTicks(4, 26, 8);
         mc.inGameHud.setSubtitle(Text.literal(SCENE_INFO[s]).formatted(Formatting.GRAY));
         mc.inGameHud.setTitle(Text.literal(SCENES[s]).formatted(Formatting.AQUA));
      }
      switch (s) {
         case ARENA -> spawnArena(mc);
         case BOOM -> onServer(mc, Benchmark::lightFuses);
         case STORM -> {
            onServer(mc, (w, l) -> w.setTimeOfDay(NIGHT_TIME));
            mc.world.setTime(mc.world.getTime(), NIGHT_TIME, false);
            // Only on your screen: the test world's own weather stays clear
            mc.world.getLevelProperties().setRaining(true);
            mc.world.setRainGradient(1.0F);
            mc.world.setThunderGradient(1.0F);
         }
         default -> {
         }
      }
   }

   private static void endScene(int s) {
      if (s == ARENA) {
         for (Entity e : ARENA_FAKES) FakePlayers.removeFake(e);
         ARENA_FAKES.clear();
      }
   }

   private static final ParticleEffect[] STORM_PARTICLES = {
      ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.END_ROD, ParticleTypes.PORTAL, ParticleTypes.TOTEM_OF_UNDYING,
      ParticleTypes.ENCHANT, ParticleTypes.HAPPY_VILLAGER, ParticleTypes.CHERRY_LEAVES, ParticleTypes.GLOW, ParticleTypes.ELECTRIC_SPARK,
      ParticleTypes.WAX_ON, ParticleTypes.CRIT, ParticleTypes.WITCH, ParticleTypes.FIREWORK, ParticleTypes.SMALL_FLAME, ParticleTypes.REVERSE_PORTAL
   };

   private static void sceneTick(MinecraftClient mc, int s, int t) {
      Layout l = layout;
      if (l == null || mc.world == null) return;
      switch (s) {
         case PARTICLES -> {
            // The same 150 particles a tick every run (through your particle settings, like any other particle)
            Site site = l.sites[S_FIRE];
            Random r = new Random(SEED + t);
            for (int i = 0; i < 150; i++) {
               double x = site.x + 0.5 + (r.nextDouble() - 0.5) * 16.0, y = site.y + 1.0 + r.nextDouble() * 7.0, z = site.z + 0.5 + (r.nextDouble() - 0.5) * 16.0;
               mc.world.addParticleClient(STORM_PARTICLES[i % STORM_PARTICLES.length], x, y, z,
                  (r.nextDouble() - 0.5) * 0.15, r.nextDouble() * 0.12, (r.nextDouble() - 0.5) * 0.15);
            }
         }
         case ARENA -> {
            for (int i = 0; i < ARENA_FAKES.size(); i++) {
               if ((t + i * 3) % 12 == 0 && ARENA_FAKES.get(i) instanceof PlayerEntity p) p.swingHand(Hand.MAIN_HAND);
            }
            if (t % 5 == 0 && !ARENA_FAKES.isEmpty()) FakePlayers.hurt(ARENA_FAKES.get(t / 5 % ARENA_FAKES.size()));
         }
         case STORM -> {
            if (t % 18 == 4) {
               // Only on your screen, and harmless: no fire, nothing hurt
               Random r = new Random(SEED * 31 + t);
               double a = r.nextDouble() * Math.PI * 2.0, d = 8.0 + r.nextDouble() * 40.0;
               int x = (int)Math.floor(l.cx + Math.cos(a) * d), z = (int)Math.floor(l.cz + Math.sin(a) * d);
               LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
               bolt.setCosmetic(true);
               bolt.setId(-2_000_000 - bolts++);
               bolt.refreshPositionAfterTeleport(x + 0.5, mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), z + 0.5);
               mc.world.addEntity(bolt);
            }
         }
         default -> {
         }
      }
   }

   private static final String[] FIGHTERS = {"Voidwalker", "CyanBlade", "NetherKnight", "PotPvPer", "CritMaster", "TotemPopper", "ShieldBash", "Speedrunner"};

   /** 8 fighters in netherite and diamond, running in a circle and swinging (only on your screen). */
   private static void spawnArena(MinecraftClient mc) {
      Site s = layout.sites[S_ARENA];
      for (int i = 0; i < 8; i++) {
         double a = i * Math.PI / 4.0;
         double x = s.x + 0.5 + Math.cos(a) * 4.5, z = s.z + 0.5 + Math.sin(a) * 4.5;
         Entity e = FakePlayers.spawnAt(FIGHTERS[i], x, s.y + 1, z, (float)Math.toDegrees(a));
         if (!(e instanceof PlayerEntity p)) continue;
         Item[] armor = i % 2 == 0 ? new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}
            : new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
         p.equipStack(EquipmentSlot.HEAD, glint(armor[0]));
         p.equipStack(EquipmentSlot.CHEST, glint(armor[1]));
         p.equipStack(EquipmentSlot.LEGS, glint(armor[2]));
         p.equipStack(EquipmentSlot.FEET, glint(armor[3]));
         p.equipStack(EquipmentSlot.MAINHAND, glint(i % 3 == 0 ? Items.NETHERITE_SWORD : Items.DIAMOND_SWORD));
         p.equipStack(EquipmentSlot.OFFHAND, new ItemStack(i % 2 == 0 ? Items.TOTEM_OF_UNDYING : Items.SHIELD));
         FakePlayers.orbit(e, s.x + 0.5, s.z + 0.5, 4.5F, (float)a, 0.22F);
         ARENA_FAKES.add(e);
      }
   }

   private static ItemStack glint(Item item) {
      ItemStack st = new ItemStack(item);
      st.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
      return st;
   }

   private static void onServer(MinecraftClient mc, BiConsumer<ServerWorld, Layout> job) {
      MinecraftServer srv = mc.getServer();
      Layout l = layout;
      if (srv != null && l != null) srv.execute(() -> job.accept(srv.getOverworld(), l));
   }

   /** Primed TNT in and around the houses, going off one after another through the scene. */
   private static void lightFuses(ServerWorld w, Layout l) {
      Site s = l.sites[S_BOOM];
      int[][] spots = {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}, {0, 0}, {-5, -5}, {5, 5}, {0, -6}, {0, 6}, {-6, 0}, {6, 0}};
      for (int i = 0; i < spots.length; i++) {
         TntEntity t = new TntEntity(w, s.x + 0.5 + spots[i][0], s.y + 1, s.z + 0.5 + spots[i][1], null);
         t.setFuse(18 + i * 9);
         w.spawnEntity(t);
      }
   }

   // ---- the camera ----

   /** Dev tests: a fixed camera (x, y, z, yaw, pitch) for close-up screenshots, or null. */
   public static double[] devCamera;

   /** Where the camera is right now (x, y, z, yaw, pitch), or null to leave it alone. Called every frame. */
   public static double[] camera() {
      if (devCamera != null) return devCamera;
      Phase p = phase;
      Layout l = layout;
      if (l == null || p == Phase.IDLE || p == Phase.LEAVING || p == Phase.JOINING) return null;
      long now = System.nanoTime();
      if (p == Phase.BUILDING || p == Phase.PRELOAD && now - phaseStart < 3_500_000_000L) {
         // Turns around high over the middle while it loads, so every direction gets built before the run
         double sec = (now - phaseStart) / 1.0E9;
         return new double[]{l.cx + 0.5, l.cy + 30.0, l.cz + 0.5, sec * 110.0 % 360.0, 28.0};
      }
      if (p == Phase.PRELOAD) return shot(l, 0, 0.0);
      long el = now - runStart;
      int s = (int)Math.max(0L, Math.min(SCENES.length - 1, el / SCENE_NS));
      return shot(l, s, Math.max(0.0, Math.min(1.0, (el - s * SCENE_NS) / (double)SCENE_NS)));
   }

   private static double[] shot(Layout l, int s, double t) {
      if (s == FOREST) {
         // Along the road at head height, looking a few blocks ahead around the bend
         double th = Math.toRadians(FOREST_START + FOREST_SWEEP * t), ahead = th + 7.0 / ROAD_R;
         double cx = l.cx + 0.5, cz = l.cz + 0.5;
         return look(cx + Math.cos(th) * ROAD_R, roadAt(l, th) + 2.65, cz + Math.sin(th) * ROAD_R,
            cx + Math.cos(ahead) * ROAD_R, roadAt(l, ahead) + 2.1, cz + Math.sin(ahead) * ROAD_R);
      }
      return orbit(l, s, t);
   }

   private static double[] orbit(Layout l, int s, double t) {
      return orbitPose(l, s, t, l.start[s], l.lift[s]);
   }

   /** The point an orbit shot looks at: the middle of its pad (or of the map), a little above the floor. */
   private static double[] orbitTarget(Layout l, int s) {
      float[] o = ORBITS[s];
      int site = (int)o[0];
      if (site < 0) return new double[]{l.cx + 0.5, l.cy + 1 + o[3], l.cz + 0.5};
      Site st = l.sites[site];
      return new double[]{st.x + 0.5, st.y + 1 + o[3], st.z + 0.5};
   }

   private static double[] orbitPose(Layout l, int s, double t, double startDeg, double lift) {
      float[] o = ORBITS[s];
      double[] c = orbitTarget(l, s);
      double a = Math.toRadians(startDeg + o[5] * t);
      return look(c[0] + Math.cos(a) * o[1], c[1] - o[3] + o[2] + lift, c[2] + Math.sin(a) * o[1], c[0], c[1], c[2]);
   }

   /** Where an orbit shot starts by default (degrees). */
   private static double defaultStart(int s) {
      float[] o = ORBITS[s];
      return o[0] < 0 ? o[4] : siteAngle((int)o[0]) + o[4];
   }

   private static double[] look(double px, double py, double pz, double tx, double ty, double tz) {
      double dx = tx - px, dy = ty - py, dz = tz - pz;
      return new double[]{px, py, pz, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))};
   }

   private static double siteAngle(int i) {
      return 20.0 + i * 360.0 / SITES;
   }

   /** The road's (smoothed) height at this angle around the middle. */
   private static double roadAt(Layout l, double th) {
      double f = th / (Math.PI * 2.0) * ROAD_STEPS;
      f = (f % ROAD_STEPS + ROAD_STEPS) % ROAD_STEPS;
      int k = (int)f;
      double frac = f - k;
      return l.road[k] + (l.road[(k + 1) % ROAD_STEPS] - l.road[k]) * frac;
   }

   // ---- the loading screen ----

   public static String loadingStatus() {
      Phase p = phase;
      if (p == Phase.PRELOAD) return "Loading chunks around the scenes";
      if (p == Phase.LEAVING || p == Phase.JOINING) return "Starting the test world";
      Build b = build;
      return b == null ? "" : b.status;
   }

   public static float loadingProgress() {
      Phase p = phase;
      if (p == Phase.PRELOAD) return 0.95F + Math.min(0.05F, (System.nanoTime() - phaseStart) / 1.0E9F * 0.01F);
      Build b = build;
      return b == null ? 0.0F : b.progress * 0.95F;
   }

   // ---- building the test world (server thread) ----

   private static final class Build {
      final MinecraftServer server;
      volatile String status = "Starting the test world";
      volatile float progress;
      volatile boolean done, failed;
      private int step, ticks, next, settle;
      private ServerWorld w;
      private Layout lay;
      private final List<String> jobNames = new ArrayList<>();
      private final List<Runnable> jobs = new ArrayList<>();

      Build(MinecraftServer server) {
         this.server = server;
      }

      void tick() {
         this.ticks++;
         try {
            switch (this.step) {
               case 0 -> this.begin();
               case 1 -> this.waitForChunks();
               case 2 -> this.runJobs();
               default -> {
                  // Lets the waterfall run down and the light settle
                  this.status = "Finishing up";
                  if (++this.settle >= 60) this.done = true;
               }
            }
         } catch (Throwable t) {
            LOG.error("Couldn't build the benchmark scenes", t);
            this.status = "the scenes couldn't be built (" + t.getClass().getSimpleName() + ")";
            this.failed = true;
         }
      }

      private void begin() {
         this.w = this.server.getOverworld();
         GameRules g = this.w.getGameRules();
         // A still world: no day/night, weather, mob spawning, crop growth, fire spread or drops
         g.setValue(GameRules.ADVANCE_TIME, false, this.server);
         g.setValue(GameRules.ADVANCE_WEATHER, false, this.server);
         g.setValue(GameRules.DO_MOB_SPAWNING, false, this.server);
         g.setValue(GameRules.SPAWN_PATROLS, false, this.server);
         g.setValue(GameRules.SPAWN_PHANTOMS, false, this.server);
         g.setValue(GameRules.SPAWN_WANDERING_TRADERS, false, this.server);
         g.setValue(GameRules.SPAWN_WARDENS, false, this.server);
         g.setValue(GameRules.RANDOM_TICK_SPEED, 0, this.server);
         g.setValue(GameRules.DO_MOB_GRIEFING, false, this.server);
         g.setValue(GameRules.DO_TILE_DROPS, false, this.server);
         g.setValue(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0, this.server);
         g.setValue(GameRules.ANNOUNCE_ADVANCEMENTS, false, this.server);
         this.w.setTimeOfDay(DAY_TIME);
         this.w.setWeather(1_000_000, 0, false, false);
         this.lay = new Layout();
         BlockPos spawn = this.w.getSpawnPoint().getPos();
         this.lay.cx = spawn.getX();
         this.lay.cz = spawn.getZ();
         this.lay.sea = this.w.getSeaLevel();
         int ccx = this.lay.cx >> 4, ccz = this.lay.cz >> 4;
         for (int dx = -CHUNK_R; dx <= CHUNK_R; dx++) {
            for (int dz = -CHUNK_R; dz <= CHUNK_R; dz++) this.w.setChunkForced(ccx + dx, ccz + dz, true);
         }
         int y = this.w.getTopY(Heightmap.Type.MOTION_BLOCKING, this.lay.cx, this.lay.cz) + 4;
         for (ServerPlayerEntity p : this.server.getPlayerManager().getPlayerList()) p.requestTeleport(this.lay.cx + 0.5, y, this.lay.cz + 0.5);
         this.step = 1;
      }

      private void waitForChunks() {
         int ccx = this.lay.cx >> 4, ccz = this.lay.cz >> 4, loaded = 0, total = (CHUNK_R * 2 + 1) * (CHUNK_R * 2 + 1);
         for (int dx = -CHUNK_R; dx <= CHUNK_R; dx++) {
            for (int dz = -CHUNK_R; dz <= CHUNK_R; dz++) {
               if (this.w.getChunkManager().getWorldChunk(ccx + dx, ccz + dz) != null) loaded++;
            }
         }
         this.status = "Generating terrain (" + loaded + "/" + total + " chunks)";
         this.progress = 0.35F * loaded / total;
         if (loaded >= total || this.ticks > 2400) this.plan();
      }

      private int top(int x, int z) {
         return this.w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
      }

      private int topWithLeaves(int x, int z) {
         return this.w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) - 1;
      }

      private int median(List<Integer> hs) {
         hs.sort(null);
         return hs.isEmpty() ? this.lay.sea : hs.get(hs.size() / 2);
      }

      /** Works out where everything goes, publishes it for the camera, and lists the building jobs. */
      private void plan() {
         Layout l = this.lay;
         List<Integer> hs = new ArrayList<>();
         for (int dx = -6; dx <= 6; dx += 2) for (int dz = -6; dz <= 6; dz += 2) hs.add(this.top(l.cx + dx, l.cz + dz));
         l.cy = Math.max(l.sea, this.median(hs));
         for (int i = 0; i < SITES; i++) {
            double a = Math.toRadians(siteAngle(i));
            Site s = new Site(l.cx + (int)Math.round(Math.cos(a) * RING), l.cz + (int)Math.round(Math.sin(a) * RING), HALF[i]);
            hs.clear();
            for (int dx = -s.half; dx <= s.half; dx += 2) for (int dz = -s.half; dz <= s.half; dz += 2) hs.add(this.top(s.x + dx, s.z + dz));
            s.y = Math.max(l.sea, Math.min(l.sea + 48, this.median(hs)));
            l.sites[i] = s;
         }
         // The road: the ground's height around the circle, smoothed so it rises and falls gently
         float[] raw = new float[ROAD_STEPS];
         for (int k = 0; k < ROAD_STEPS; k++) {
            double a = k * Math.PI * 2.0 / ROAD_STEPS;
            hs.clear();
            for (int r = ROAD_R - 2; r <= ROAD_R + 2; r += 2) hs.add(this.top(l.cx + (int)Math.round(Math.cos(a) * r), l.cz + (int)Math.round(Math.sin(a) * r)));
            raw[k] = Math.max(l.sea, this.median(hs));
         }
         for (int k = 0; k < ROAD_STEPS; k++) {
            float sum = 0.0F;
            for (int j = -4; j <= 4; j++) sum += raw[(k + j + ROAD_STEPS) % ROAD_STEPS];
            l.road[k] = sum / 9.0F;
         }
         for (int s = 0; s < SCENES.length; s++) if (s != FOREST) l.start[s] = defaultStart(s);
         layout = l;
         String[] padNames = {"town", "mob pen", "storage room", "pool", "fire pit", "arena", "houses"};
         for (int i = 0; i < SITES; i++) {
            Site s = l.sites[i];
            BlockState floor = i == S_TOWN ? Blocks.DIRT_PATH.getDefaultState() : i == S_STORAGE ? Blocks.SPRUCE_PLANKS.getDefaultState()
               : i == S_FIRE ? Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState();
            this.job("Clearing ground for the " + padNames[i], () -> this.pad(s, floor));
         }
         for (int i = 0; i < SITES; i++) {
            Site s = l.sites[i];
            // Out to where its camera flies, so trees around it don't block the shot
            int r = 16;
            for (float[] o : ORBITS) if (o.length > 0 && (int)o[0] == i) r = Math.max(r, (int)o[1] + 5);
            int radius = r;
            this.job("Clearing trees around the " + padNames[i], () -> this.clearTrees(s, radius));
         }
         this.job("Planting the forest", this::trees);
         this.job("Building the forest road", this::road);
         this.job("Growing grass and flowers", this::grass);
         this.job("Building the town", this::town);
         this.job("Filling the mob pen", this::mobs);
         this.job("Filling the storage room", this::storage);
         this.job("Building the pool and the waterfall", this::water);
         this.job("Lighting the fire pit", this::fire);
         this.job("Building the arena", this::arena);
         this.job("Building houses to blow up", this::boomHouses);
         this.job("Planning the camera path", this::cameraPath);
         this.step = 2;
      }

      /**
       * For each orbit shot: the side of its scene with the clearest view (the default side unless another is clearly
       * better), and how far up the camera has to go so nothing stands between it and the scene.
       */
      private void cameraPath() {
         Layout l = this.lay;
         int[] tries = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
         for (int s = 0; s < SCENES.length; s++) {
            if (s == FOREST) continue;
            double base = defaultStart(s), best = base;
            float bestLift = Float.MAX_VALUE;
            for (int d : ORBITS[s][0] < 0 ? new int[]{0} : tries) {
               float lift = this.liftFor(l, s, base + d);
               if (lift < bestLift - 1.5F) {
                  bestLift = lift;
                  best = base + d;
               }
            }
            l.start[s] = best;
            l.lift[s] = Math.min(bestLift, 30.0F);
            LOG.debug("Camera for {}: starts at {} degrees ({} off), {} blocks up", SCENES[s], Math.round(best), Math.round(best - base), l.lift[s]);
         }
      }

      /** How far up an orbit shot starting at this angle must go to see its scene over every hill and tree on the way. */
      private float liftFor(Layout l, int s, double start) {
         int site = (int)ORBITS[s][0];
         Site st = site < 0 ? null : l.sites[site];
         double[] t = orbitTarget(l, s);
         float need = 0.0F;
         for (int k = 0; k <= 16; k++) {
            double[] p = orbitPose(l, s, k / 16.0, start, 0.0);
            int steps = Math.max(1, (int)Math.hypot(t[0] - p[0], t[2] - p[2]));
            for (int i = 0; i <= steps; i++) {
               double f = i / (double)steps;
               if (f > 0.9) break;
               double x = p[0] + (t[0] - p[0]) * f, z = p[2] + (t[2] - p[2]) * f;
               // The scene's own pad (houses, walls), or the forest in the middle, is what we look at, not something in the way
               if (st != null && Math.abs(x - st.x - 0.5) <= st.half + MARGIN && Math.abs(z - st.z - 0.5) <= st.half + MARGIN) break;
               if (st == null && Math.hypot(x - t[0], z - t[2]) < 30.0) break;
               double lineY = p[1] + (t[1] - p[1]) * f;
               int ground = this.topWithLeaves((int)Math.floor(x), (int)Math.floor(z)) + 1;
               need = (float)Math.max(need, (ground + (i == 0 ? 2.0 : 0.8) - lineY) / (1.0 - f));
            }
         }
         return need;
      }

      /** Takes down trees around a pad (not the forest in the middle): logs and leaves, down to the ground. */
      private void clearTrees(Site s, int r) {
         Layout l = this.lay;
         for (int x = s.x - r; x <= s.x + r; x++) {
            for (int z = s.z - r; z <= s.z + r; z++) {
               int dx = x - s.x, dz = z - s.z, cx = x - l.cx, cz = z - l.cz;
               if (dx * dx + dz * dz > r * r || cx * cx + cz * cz < 32 * 32) continue;
               for (int y = this.topWithLeaves(x, z); y > s.y - 24; y--) {
                  BlockPos p = new BlockPos(x, y, z);
                  BlockState b = this.w.getBlockState(p);
                  if (b.isIn(BlockTags.LOGS) || b.isIn(BlockTags.LEAVES) || b.isOf(Blocks.VINE) || b.isOf(Blocks.SNOW) || b.isOf(Blocks.BEE_NEST)) {
                     this.w.setBlockState(p, Blocks.AIR.getDefaultState(), QUIET);
                  } else if (!b.isAir() && !b.isReplaceable()) {
                     break;
                  }
               }
            }
         }
      }

      private void job(String name, Runnable r) {
         this.jobNames.add(name);
         this.jobs.add(r);
      }

      private void runJobs() {
         long until = System.nanoTime() + 40_000_000L;
         do {
            if (this.next >= this.jobs.size()) {
               this.step = 3;
               return;
            }
            this.status = this.jobNames.get(this.next);
            this.jobs.get(this.next++).run();
            this.progress = 0.35F + 0.65F * this.next / this.jobs.size();
         } while (System.nanoTime() < until);
      }

      // -- blocks --

      private static final int QUIET = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

      /** Sets a block without waking its neighbors (water next to a cut stays put, like in world generation). */
      private void set(int x, int y, int z, BlockState s) {
         this.w.setBlockState(new BlockPos(x, y, z), s, QUIET);
      }

      private void set(int x, int y, int z, Block b) {
         this.set(x, y, z, b.getDefaultState());
      }

      private void clear(int x, int y, int z) {
         BlockPos p = new BlockPos(x, y, z);
         if (!this.w.getBlockState(p).isAir()) this.w.setBlockState(p, Blocks.AIR.getDefaultState(), QUIET);
      }

      /**
       * A flat pad with a strip of grass around it: filled up from the ground (through water too, so it never floats),
       * the floor block, and everything above it cleared.
       */
      private void pad(Site s, BlockState floor) {
         int r = s.half + MARGIN;
         for (int x = s.x - r; x <= s.x + r; x++) {
            for (int z = s.z - r; z <= s.z + r; z++) {
               boolean inner = Math.abs(x - s.x) <= s.half && Math.abs(z - s.z) <= s.half;
               int t = this.top(x, z), tl = Math.max(t, this.topWithLeaves(x, z));
               int ground = Math.min(t, this.w.getTopY(Heightmap.Type.OCEAN_FLOOR, x, z) - 1);
               for (int y = Math.max(Math.min(ground + 1, s.y - 3), s.y - 24); y < s.y; y++) this.set(x, y, z, Blocks.DIRT);
               this.set(x, s.y, z, inner ? floor : Blocks.GRASS_BLOCK.getDefaultState());
               for (int y = s.y + 1; y <= tl; y++) this.clear(x, y, z);
            }
         }
      }

      private boolean nearPad(int x, int z, int margin) {
         for (Site s : this.lay.sites) {
            if (Math.abs(x - s.x) <= s.half + margin && Math.abs(z - s.z) <= s.half + margin) return true;
         }
         return false;
      }

      @SuppressWarnings("unchecked")
      private static final RegistryKey<ConfiguredFeature<?, ?>>[] TREES = new RegistryKey[]{
         TreeConfiguredFeatures.OAK, TreeConfiguredFeatures.BIRCH, TreeConfiguredFeatures.FANCY_OAK, TreeConfiguredFeatures.SPRUCE,
         TreeConfiguredFeatures.OAK, TreeConfiguredFeatures.BIRCH, TreeConfiguredFeatures.CHERRY
      };

      /** About 70 trees on both sides of the road, always in the same places. */
      private void trees() {
         Layout l = this.lay;
         Random r = new Random(SEED ^ 0x7EE5L);
         var reg = this.w.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE);
         var gen = this.w.getChunkManager().getChunkGenerator();
         List<int[]> planted = new ArrayList<>();
         for (int n = 0; n < 220 && planted.size() < 72; n++) {
            double d = r.nextInt(3) == 0 ? 5.0 + r.nextDouble() * 6.0 : 21.0 + r.nextDouble() * 7.0, a = r.nextDouble() * Math.PI * 2.0;
            int x = l.cx + (int)Math.round(Math.cos(a) * d), z = l.cz + (int)Math.round(Math.sin(a) * d);
            int kind = r.nextInt(TREES.length);
            if (this.nearPad(x, z, MARGIN + 3)) continue;
            boolean crowded = false;
            for (int[] p : planted) crowded |= (p[0] - x) * (p[0] - x) + (p[1] - z) * (p[1] - z) < 10;
            if (crowded) continue;
            int t = this.top(x, z);
            BlockState ground = this.w.getBlockState(new BlockPos(x, t, z));
            if (!ground.getFluidState().isEmpty() || t < l.sea - 1) continue;
            if (!ground.isIn(BlockTags.DIRT)) this.set(x, t, z, Blocks.GRASS_BLOCK);
            ConfiguredFeature<?, ?> f = reg.getOptionalValue(TREES[kind]).orElse(null);
            if (f != null && f.generate(this.w, gen, net.minecraft.util.math.random.Random.create(SEED + n), new BlockPos(x, t + 1, z))) planted.add(new int[]{x, z});
         }
      }

      /** A dirt path in a circle around the middle, with the sky above it cleared so the camera has room. */
      private void road() {
         Layout l = this.lay;
         for (int x = l.cx - ROAD_R - 3; x <= l.cx + ROAD_R + 3; x++) {
            for (int z = l.cz - ROAD_R - 3; z <= l.cz + ROAD_R + 3; z++) {
               double dx = x - l.cx, dz = z - l.cz, d = Math.sqrt(dx * dx + dz * dz);
               if (d < ROAD_R - 2.5 || d > ROAD_R + 2.5) continue;
               int ry = (int)Math.round(roadAt(l, Math.atan2(dz, dx)));
               int t = this.top(x, z), tl = Math.max(t, this.topWithLeaves(x, z));
               for (int y = Math.max(Math.min(t + 1, ry - 3), ry - 16); y < ry; y++) this.set(x, y, z, Blocks.DIRT);
               this.set(x, ry, z, Math.abs(d - ROAD_R) <= 1.6 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK);
               for (int y = ry + 1; y <= Math.max(tl, ry + 6); y++) this.clear(x, y, z);
            }
         }
      }

      /** Grass and flowers on open ground around the forest. */
      private void grass() {
         Layout l = this.lay;
         Random r = new Random(SEED ^ 0x6A55L);
         Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.ALLIUM};
         for (int x = l.cx - 30; x <= l.cx + 30; x++) {
            for (int z = l.cz - 30; z <= l.cz + 30; z++) {
               double dx = x - l.cx, dz = z - l.cz, d = Math.sqrt(dx * dx + dz * dz);
               boolean place = r.nextFloat() < 0.32F;
               boolean flower = r.nextFloat() < 0.22F;
               int fi = r.nextInt(flowers.length);
               if (!place || d > 30.0 || Math.abs(d - ROAD_R) < 3.0 || this.nearPad(x, z, 0)) continue;
               int t = this.top(x, z);
               if (!this.w.getBlockState(new BlockPos(x, t, z)).isOf(Blocks.GRASS_BLOCK) || !this.w.getBlockState(new BlockPos(x, t + 1, z)).isAir()) continue;
               this.set(x, t + 1, z, flower ? flowers[fi] : Blocks.SHORT_GRASS);
            }
         }
      }

      /** A house: walls with corner posts, glass windows, a door gap, a stepped roof; a lantern and shelves inside. */
      private void house(int x0, int y0, int z0, int h, BlockState wall, BlockState post, BlockState roof, BlockState glass, int roofLayers, boolean furnish) {
         for (int u = 0; u <= 6; u++) {
            for (int v = 0; v <= 6; v++) {
               int x = x0 + u, z = z0 + v;
               boolean edgeU = u == 0 || u == 6, edgeV = v == 0 || v == 6, edge = edgeU || edgeV, corner = edgeU && edgeV;
               this.set(x, y0, z, edge ? wall : Blocks.OAK_PLANKS.getDefaultState());
               if (!edge) continue;
               for (int y = 1; y <= h; y++) {
                  if (v == 0 && u == 3 && y <= 2) continue;
                  boolean window = !corner && y >= 2 && y < h && (y - 2) % 3 != 2 && (edgeV ? u == 2 || u == 4 : v == 2 || v == 4);
                  this.set(x, y0 + y, z, corner ? post : window ? glass : wall);
               }
            }
         }
         for (int layer = 0; layer < roofLayers; layer++) {
            for (int u = layer; u <= 6 - layer; u++) {
               for (int v = layer; v <= 6 - layer; v++) this.set(x0 + u, y0 + h + 1 + layer, z0 + v, roof);
            }
         }
         if (furnish) {
            this.set(x0 + 3, y0 + 1, z0 + 3, Blocks.LANTERN);
            this.set(x0 + 1, y0 + 1, z0 + 1, Blocks.CRAFTING_TABLE);
            for (int u = 1; u <= 5; u++) {
               this.set(x0 + u, y0 + 1, z0 + 5, Blocks.BOOKSHELF);
               this.set(x0 + u, y0 + 2, z0 + 5, Blocks.BOOKSHELF);
            }
         }
      }

      private void lamp(int x, int y, int z) {
         this.set(x, y, z, Blocks.OAK_FENCE);
         this.set(x, y + 1, z, Blocks.LANTERN);
      }

      private void town() {
         Site s = this.lay.sites[S_TOWN];
         Random r = new Random(SEED ^ 0x7041L);
         BlockState[] walls = {
            Blocks.OAK_PLANKS.getDefaultState(), Blocks.SPRUCE_PLANKS.getDefaultState(), Blocks.BIRCH_PLANKS.getDefaultState(), Blocks.BRICKS.getDefaultState(),
            Blocks.STONE_BRICKS.getDefaultState(), Blocks.COBBLESTONE.getDefaultState(), Blocks.WHITE_TERRACOTTA.getDefaultState(), Blocks.MUD_BRICKS.getDefaultState(),
            Blocks.CHERRY_PLANKS.getDefaultState()
         };
         BlockState[] posts = {Blocks.OAK_LOG.getDefaultState(), Blocks.SPRUCE_LOG.getDefaultState(), Blocks.DARK_OAK_LOG.getDefaultState(), Blocks.POLISHED_ANDESITE.getDefaultState()};
         BlockState[] roofs = {
            Blocks.DARK_OAK_PLANKS.getDefaultState(), Blocks.SPRUCE_PLANKS.getDefaultState(), Blocks.DEEPSLATE_TILES.getDefaultState(),
            Blocks.RED_NETHER_BRICKS.getDefaultState(), Blocks.MANGROVE_PLANKS.getDefaultState(), Blocks.ACACIA_PLANKS.getDefaultState()
         };
         BlockState[] glass = {Blocks.GLASS.getDefaultState(), Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState(), Blocks.YELLOW_STAINED_GLASS.getDefaultState()};
         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               boolean tower = i == 1 && j == 1;
               this.house(s.x - 12 + i * 9, s.y, s.z - 12 + j * 9, tower ? 13 : 4 + r.nextInt(4), walls[r.nextInt(walls.length)], posts[r.nextInt(posts.length)],
                  roofs[r.nextInt(roofs.length)], glass[r.nextInt(glass.length)], 4, true);
            }
         }
         int[][] lamps = {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}, {0, -13}, {0, 13}, {-13, 0}, {13, 0}};
         for (int[] p : lamps) this.lamp(s.x + p[0], s.y + 1, s.z + p[1]);
         int[][] people = {{-5, -10}, {4, -8}, {-4, 0}, {5, 2}, {-5, 9}, {4, 11}, {0, -5}, {0, 4}};
         for (int[] p : people) this.spawn(EntityType.VILLAGER, s.x + p[0] + 0.5, s.y + 1, s.z + p[1] + 0.5, r.nextFloat() * 360.0F, false);
         this.spawn(EntityType.IRON_GOLEM, s.x - 12.5, s.y + 1, s.z - 12.5, 45.0F, true);
      }

      /** Spawns a mob that never despawns; noAi keeps monsters (and the golem) standing still. */
      private Entity spawn(EntityType<?> type, double x, double y, double z, float yaw, boolean noAi) {
         Entity e = type.create(this.w, SpawnReason.COMMAND);
         if (e == null) return null;
         e.refreshPositionAndAngles(x, y, z, yaw, 0.0F);
         if (e instanceof MobEntity m) {
            m.initialize(this.w, this.w.getLocalDifficulty(e.getBlockPos()), SpawnReason.COMMAND, null);
            m.setPersistent();
            if (noAi) m.setAiDisabled(true);
            m.setHeadYaw(yaw);
            m.setBodyYaw(yaw);
         }
         this.w.spawnNewEntityAndPassengers(e);
         return e;
      }

      private void mobs() {
         Site s = this.lay.sites[S_MOBS];
         int edge = s.half - 1;
         List<BlockPos> fence = new ArrayList<>();
         for (int dx = -edge; dx <= edge; dx++) {
            for (int dz = -edge; dz <= edge; dz++) {
               if (Math.abs(dx) != edge && Math.abs(dz) != edge) continue;
               BlockPos p = new BlockPos(s.x + dx, s.y + 1, s.z + dz);
               this.w.setBlockState(p, Blocks.OAK_FENCE.getDefaultState(), QUIET);
               fence.add(p);
            }
         }
         // Joins the fence posts up now that all of them are there
         for (BlockPos p : fence) this.w.setBlockState(p, Block.postProcessState(Blocks.OAK_FENCE.getDefaultState(), this.w, p), QUIET);
         this.set(s.x - 4, s.y + 1, s.z + 3, Blocks.HAY_BLOCK);
         this.set(s.x + 5, s.y + 1, s.z - 2, Blocks.HAY_BLOCK);
         this.set(s.x + 5, s.y + 2, s.z - 2, Blocks.HAY_BLOCK);
         Random r = new Random(SEED ^ 0x30B5L);
         Object[][] crowd = {
            {EntityType.COW, 5, false}, {EntityType.SHEEP, 6, false}, {EntityType.PIG, 5, false}, {EntityType.CHICKEN, 6, false},
            {EntityType.HORSE, 2, false}, {EntityType.DONKEY, 2, false}, {EntityType.LLAMA, 2, false}, {EntityType.MOOSHROOM, 2, false},
            {EntityType.PANDA, 2, false}, {EntityType.CAMEL, 1, false}, {EntityType.ARMADILLO, 2, false}, {EntityType.SNIFFER, 1, false},
            {EntityType.CREEPER, 3, true}, {EntityType.SPIDER, 2, true}, {EntityType.WITCH, 2, true}, {EntityType.PILLAGER, 2, true},
            {EntityType.VINDICATOR, 2, true}, {EntityType.ENDERMAN, 2, true}, {EntityType.SLIME, 2, true}, {EntityType.IRON_GOLEM, 1, true}
         };
         int inner = edge - 2, color = 0;
         for (Object[] c : crowd) {
            for (int i = 0; i < (Integer)c[1]; i++) {
               double x = s.x + 0.5 + r.nextInt(inner * 2 + 1) - inner, z = s.z + 0.5 + r.nextInt(inner * 2 + 1) - inner;
               Entity e = this.spawn((EntityType<?>)c[0], x, s.y + 1, z, r.nextFloat() * 360.0F, (Boolean)c[2]);
               if (e instanceof SheepEntity sheep) sheep.setColor(DyeColor.byIndex(color++ * 5 % 16));
            }
         }
      }

      private void storage() {
         Site s = this.lay.sites[S_STORAGE];
         int y = s.y + 1;
         DyeColor[] colors = DyeColor.values();
         Block[] skulls = {Blocks.SKELETON_SKULL, Blocks.WITHER_SKELETON_SKULL, Blocks.ZOMBIE_HEAD, Blocks.CREEPER_HEAD, Blocks.PIGLIN_HEAD, Blocks.DRAGON_HEAD, Blocks.PLAYER_HEAD};
         Block[] signs = {Blocks.OAK_SIGN, Blocks.SPRUCE_SIGN, Blocks.BIRCH_SIGN, Blocks.CHERRY_SIGN, Blocks.DARK_OAK_SIGN, Blocks.MANGROVE_SIGN};
         Block[] misc = {Blocks.ENCHANTING_TABLE, Blocks.BELL, Blocks.LECTERN, Blocks.BREWING_STAND};
         for (int row = 0; row < 9; row++) {
            int z = s.z - 8 + row * 2;
            for (int dx = -8; dx <= 8; dx++) {
               int x = s.x + dx, i = dx + 8;
               switch (row) {
                  case 0, 2, 6 -> {
                     Block b = row == 0 ? Blocks.CHEST : row == 2 ? Blocks.ENDER_CHEST : Blocks.TRAPPED_CHEST;
                     this.set(x, y, z, b);
                     this.set(x, y + 1, z, b);
                  }
                  case 1 -> this.set(x, y, z, BannerBlock.getForColor(colors[i % 16]).getDefaultState().with(BannerBlock.ROTATION, i * 5 & 15));
                  case 3 -> this.set(x, y, z, skulls[i % skulls.length].getDefaultState().with(SkullBlock.ROTATION, i * 3 & 15));
                  case 4 -> this.set(x, y, z, ShulkerBoxBlock.get(colors[i % 16]));
                  case 5 -> {
                     this.set(x, y, z, signs[i % signs.length].getDefaultState().with(SignBlock.ROTATION, (i * 7 + 8) & 15));
                     if (this.w.getBlockEntity(new BlockPos(x, y, z)) instanceof SignBlockEntity sign) {
                        sign.setText(new SignText().withMessage(0, Text.literal("VoidCyan")).withMessage(1, Text.literal("Benchmark"))
                           .withMessage(2, Text.literal("Sign #" + (i + 1))).withMessage(3, Text.literal("<3")).withColor(colors[i * 3 % 16]).withGlowing(i % 3 == 0), true);
                     }
                  }
                  case 7 -> this.set(x, y, z, Blocks.DECORATED_POT);
                  default -> this.set(x, y, z, misc[i % misc.length]);
               }
            }
         }
      }

      private static final Block[] STAINED = {
         Blocks.WHITE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS,
         Blocks.YELLOW_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.PINK_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS,
         Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS,
         Blocks.BROWN_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS
      };

      private void water() {
         Site s = this.lay.sites[S_WATER];
         for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
               int x = s.x + dx, z = s.z + dz;
               if (Math.abs(dx) == 7 || Math.abs(dz) == 7) {
                  this.set(x, s.y, z, Blocks.SMOOTH_STONE);
               } else {
                  this.set(x, s.y - 2, z, Blocks.SAND);
                  this.set(x, s.y - 1, z, Blocks.WATER);
                  this.set(x, s.y, z, Blocks.WATER);
               }
            }
         }
         // A tower of colored glass in the middle, with a spring on top that runs down all four sides
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int y = s.y - 1; y <= s.y + 12; y++) this.set(s.x + dx, y, s.z + dz, STAINED[(y - s.y + 16) % 16]);
            }
         }
         this.w.setBlockState(new BlockPos(s.x, s.y + 13, s.z), Blocks.WATER.getDefaultState(), Block.NOTIFY_ALL);
         // Glass walls around the pool, a different color every column
         for (int k = -6; k <= 6; k++) {
            for (int y = s.y + 1; y <= s.y + 6; y++) {
               Block b = STAINED[(k + 16 + y) % 16];
               this.set(s.x + k, y, s.z - 9, b);
               this.set(s.x + k, y, s.z + 9, b);
               this.set(s.x - 9, y, s.z + k, b);
               this.set(s.x + 9, y, s.z + k, b);
            }
         }
         for (int[] c : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) this.lamp(s.x + c[0], s.y + 1, s.z + c[1]);
         Random r = new Random(SEED ^ 0xF15L);
         for (int i = 0; i < 12; i++) {
            EntityType<?> type = i < 8 ? EntityType.TROPICAL_FISH : i < 10 ? EntityType.GLOW_SQUID : EntityType.AXOLOTL;
            this.spawn(type, s.x + 0.5 + r.nextInt(11) - 5, s.y - 0.6, s.z + 0.5 + r.nextInt(11) - 5, r.nextFloat() * 360.0F, false);
         }
      }

      private void fire() {
         Site s = this.lay.sites[S_FIRE];
         for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
               int x = s.x + dx, z = s.z + dz;
               if (dx % 2 == 0 && dz % 2 == 0 && Math.abs(dx) <= 6 && Math.abs(dz) <= 6) {
                  boolean soul = (Math.abs(dx + dz) / 2) % 2 == 1, signal = ((dx * 3 + dz * 7) & 3) == 0;
                  this.set(x, s.y + 1, z, (soul ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).getDefaultState().with(CampfireBlock.SIGNAL_FIRE, signal));
               } else if ((dx & 1) != 0 && (dz & 1) != 0) {
                  // Fire that never goes out: on netherrack, soul fire on soul sand
                  boolean soul = ((dx + dz) & 3) == 0;
                  this.set(x, s.y, z, soul ? Blocks.SOUL_SAND : Blocks.NETHERRACK);
                  this.set(x, s.y + 1, z, soul ? Blocks.SOUL_FIRE : Blocks.FIRE);
               }
            }
         }
      }

      private void arena() {
         Site s = this.lay.sites[S_ARENA];
         for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
               double d = Math.sqrt(dx * dx + dz * dz);
               if (d <= 6.5) this.set(s.x + dx, s.y, s.z + dz, Blocks.SMOOTH_SANDSTONE);
               else if (d <= 7.6) this.set(s.x + dx, s.y, s.z + dz, Blocks.CHISELED_STONE_BRICKS);
            }
         }
         for (int[] c : new int[][]{{-8, -8}, {8, -8}, {-8, 8}, {8, 8}}) this.lamp(s.x + c[0], s.y + 1, s.z + c[1]);
      }

      private void boomHouses() {
         Site s = this.lay.sites[S_BOOM];
         BlockState[] walls = {Blocks.OAK_PLANKS.getDefaultState(), Blocks.BRICKS.getDefaultState(), Blocks.STONE_BRICKS.getDefaultState(), Blocks.SPRUCE_PLANKS.getDefaultState()};
         int[][] at = {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}};
         for (int i = 0; i < at.length; i++) {
            this.house(s.x + at[i][0] - 3, s.y, s.z + at[i][1] - 3, 4, walls[i], Blocks.OAK_LOG.getDefaultState(), walls[i], Blocks.GLASS.getDefaultState(), 1, false);
         }
      }
   }

   // ---- history ----

   public static List<Run> history() {
      if (history == null) {
         history = new ArrayList<>();
         try {
            if (Files.exists(file())) {
               Run[] runs = new Gson().fromJson(Files.readString(file()), Run[].class);
               if (runs != null) {
                  for (Run r : runs) {
                     if (r != null && r.version == 2 && r.fps != null && r.fps.length == SCENES.length && r.low != null && r.low.length == SCENES.length
                        && r.timeline != null) history.add(r);
                  }
               }
            }
         } catch (Exception ignored) {
         }
      }
      return history;
   }

   public static Run latest() {
      List<Run> h = history();
      return h.isEmpty() ? null : h.get(h.size() - 1);
   }

   public static void clearHistory() {
      history().clear();
      save();
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan").resolve("benchmarks.json");
   }

   private static void save() {
      try {
         Files.createDirectories(file().getParent());
         Gson gson = new GsonBuilder().create();
         Files.writeString(file(), gson.toJson(history().toArray(new Run[0])));
      } catch (Exception ignored) {
      }
   }

   // ---- how busy the rest of the PC is ----

   /**
    * Watches the whole CPU next to the game's own use twice a second, and compares every program's CPU time from the
    * start to the end of the run, to name what else was busy. Runs on its own thread, so the game isn't slowed down.
    */
   private static final class Load implements Runnable {
      /** Exe names (no ".exe", lower case) of games and recorders, shown when they're open even if they look idle. */
      private static final Map<String, String> HEAVY = Map.ofEntries(
         Map.entry("robloxplayerbeta", "Roblox"), Map.entry("obs64", "OBS"), Map.entry("medal", "Medal"),
         Map.entry("fortniteclient-win64-shipping", "Fortnite"), Map.entry("valorant-win64-shipping", "Valorant"),
         Map.entry("cs2", "Counter-Strike 2"), Map.entry("gta5", "GTA V"), Map.entry("r5apex", "Apex Legends"),
         Map.entry("overwatch", "Overwatch"), Map.entry("leagueclient", "League of Legends"), Map.entry("rocketleague", "Rocket League")
      );
      /** Friendlier names for common programs. */
      private static final Map<String, String> NAMES = Map.ofEntries(
         Map.entry("chrome", "Chrome"), Map.entry("msedge", "Edge"), Map.entry("firefox", "Firefox"), Map.entry("opera", "Opera"),
         Map.entry("brave", "Brave"), Map.entry("discord", "Discord"), Map.entry("spotify", "Spotify"), Map.entry("steam", "Steam"),
         Map.entry("steamwebhelper", "Steam"), Map.entry("javaw", "Java (another game?)"), Map.entry("java", "Java (another game?)"),
         Map.entry("msmpeng", "Windows Defender"), Map.entry("searchindexer", "Windows Search"), Map.entry("explorer", "Windows Explorer"),
         Map.entry("modrinth app", "Modrinth App"), Map.entry("vlc", "VLC")
      );
      /** Driven by the game's own window or always running: not "other programs". */
      private static final List<String> SKIP = List.of("dwm", "csrss", "system", "idle", "registry", "memcompression", "audiodg");

      final Thread thread = new Thread(this, "VoidCyan Benchmark load");
      private volatile boolean stop;
      private double sysSum, procSum;
      private int samples;
      private Map<String, Long> cpuStart;
      private long wallStart;

      Load() {
         this.thread.setDaemon(true);
         this.thread.setPriority(Thread.MIN_PRIORITY);
      }

      @Override
      public void run() {
         this.wallStart = System.nanoTime();
         this.cpuStart = cpuByProgram();
         com.sun.management.OperatingSystemMXBean os;
         try {
            os = (com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean();
            os.getCpuLoad();
            os.getProcessCpuLoad();
         } catch (Throwable t) {
            os = null;
         }
         while (!this.stop) {
            try {
               Thread.sleep(500L);
            } catch (InterruptedException e) {
               break;
            }
            if (os == null) continue;
            double sys = os.getCpuLoad(), proc = os.getProcessCpuLoad();
            if (sys >= 0.0 && proc >= 0.0) {
               synchronized (this) {
                  this.sysSum += sys;
                  this.procSum += proc;
                  this.samples++;
               }
            }
         }
      }

      void stop() {
         this.stop = true;
         this.thread.interrupt();
      }

      /** Stops watching and writes what it saw into the run (blocks briefly to compare the programs' CPU time). */
      void finish(Run r) {
         this.stop();
         try {
            this.thread.join(1500L);
         } catch (InterruptedException ignored) {
         }
         synchronized (this) {
            // The integrated server is part of this process, so the test world's own work counts as the game's
            if (this.samples > 0) r.otherCpu = (float)Math.max(0.0, (this.sysSum - this.procSum) / this.samples * 100.0);
         }
         Map<String, Long> start = this.cpuStart;
         if (start == null) return;
         Map<String, Long> end = cpuByProgram();
         double wall = (System.nanoTime() - this.wallStart) * (double)Runtime.getRuntime().availableProcessors();
         List<Map.Entry<String, Double>> busy = new ArrayList<>();
         for (var en : end.entrySet()) {
            Long before = start.get(en.getKey());
            if (before == null || wall <= 0.0) continue;
            double share = (en.getValue() - before) / wall * 100.0;
            if (share >= 2.0) busy.add(Map.entry(en.getKey(), share));
         }
         busy.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
         for (int i = 0; i < busy.size() && i < 4; i++) {
            r.busy.add(friendly(busy.get(i).getKey()) + " " + Math.round(busy.get(i).getValue()) + "%");
         }
         for (String exe : end.keySet()) {
            String heavy = HEAVY.get(exe);
            if (heavy != null && !r.open.contains(heavy)) r.open.add(heavy);
         }
      }

      private static String friendly(String exe) {
         String n = HEAVY.get(exe);
         if (n == null) n = NAMES.get(exe);
         if (n != null) return n;
         return exe.isEmpty() ? "?" : Character.toUpperCase(exe.charAt(0)) + exe.substring(1);
      }

      /** CPU time so far of every other program you run, added up per exe (Chrome is dozens of processes). */
      private static Map<String, Long> cpuByProgram() {
         Map<String, Long> out = new HashMap<>();
         long self = ProcessHandle.current().pid();
         try {
            ProcessHandle.allProcesses().forEach(p -> {
               if (p.pid() == self) return;
               ProcessHandle.Info info = p.info();
               String cmd = info.command().orElse(null);
               if (cmd == null) return;
               String exe = cmd.substring(Math.max(cmd.lastIndexOf('\\'), cmd.lastIndexOf('/')) + 1).toLowerCase(Locale.ROOT);
               if (exe.endsWith(".exe")) exe = exe.substring(0, exe.length() - 4);
               if (SKIP.contains(exe)) return;
               long cpu = info.totalCpuDuration().map(java.time.Duration::toNanos).orElse(0L);
               out.merge(exe, cpu, Long::sum);
            });
         } catch (Exception ignored) {
         }
         return out;
      }
   }
}
