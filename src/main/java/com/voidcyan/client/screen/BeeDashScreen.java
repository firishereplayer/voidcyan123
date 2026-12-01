package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * Bee Dash: a one-button flyer. Tap (space, W, up or click) to buzz upward and steer your bee through the gaps in block
 * columns across five zones that loop faster each time: Meadow, Whispering Forest (piston columns), Echo Caves (a
 * ceiling, stalactites and bats), Nether Rush (lava and fireballs) and The End (floaty gravity and columns that blink
 * to a new spot). Pollen trails between the columns build a chain multiplier, flowers are bonus points, and power-ups
 * wait in some gaps. Coins from a run buy bee skins in the Hive; three missions at a time pay out bonus coins.
 */
public class BeeDashScreen extends Screen {
   public static int best = 0;

   // ---- progress kept between games (config/voidcyan-beedash.properties) ----
   public static int coins, skinsOwned = 1, skin, games, totalCols, totalPollen, totalFlowers, totalNear, bestChain, furthest, totalPowers,
      missionLevel, missionsDone;
   public static long playMs;
   public static boolean mute;
   /** Three missions: {type, target, progress, armed}. A mission handed out mid-run waits for the next run (armed = 0). */
   private static final int[][] MISSIONS = new int[3][];
   private static boolean loaded, testMode;

   private static final float W = 360.0F, H = 240.0F, GROUND = 214.0F, BEE_X = 92.0F, CW = 30.0F;
   private static final int ZONE_LEN = 10;
   public static final String[] ZONE_NAMES = {"Meadow", "Whispering Forest", "Echo Caves", "Nether Rush", "The End"};
   public static final int[] ZONE_ACCENT = {0x7ED957, 0xFFB050, 0x9AA8C0, 0xFF5A2A, 0xC080FF};
   private static final int[] SKY_TOP = {0x4A9FE8, 0xE8945A, 0x0A0B12, 0x3A0A08, 0x0A0614};
   private static final int[] SKY_BOT = {0xBFE6FF, 0xFFD69A, 0x1E2230, 0xA8381A, 0x2A1840};
   private static final Block[][] ZONE_BLOCKS = {
      {Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.HAY_BLOCK, Blocks.HONEYCOMB_BLOCK},
      {Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK},
      {Blocks.STONE, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.ANDESITE},
      {Blocks.NETHERRACK, Blocks.NETHER_BRICKS, Blocks.BLACKSTONE, Blocks.BASALT},
      {Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.OBSIDIAN, Blocks.END_STONE}};
   private static final Block[][] ZONE_FLOWERS = {
      {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM},
      {Blocks.LILY_OF_THE_VALLEY, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET},
      {Blocks.AMETHYST_CLUSTER, Blocks.SPORE_BLOSSOM},
      {Blocks.CRIMSON_FUNGUS, Blocks.WARPED_FUNGUS},
      {Blocks.CHORUS_FLOWER}};
   private static final Block[] GROUND_BLOCKS = {Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.STONE, Blocks.LAVA, Blocks.END_STONE};
   private static final Block[] ORES = {Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.DIAMOND_ORE};

   // ---- bee skins ----
   public static final String[] SKIN_NAMES = {"Honey", "Bumble", "Mint", "Robo", "Ghost", "Ember", "Ender", "Royal", "Prism"};
   private static final String[] SKIN_TAGS = {"The classic", "Extra fuzzy", "Cool and fresh", "Beep boop", "Spooky", "Flame trail", "Void touched",
      "Wears a crown", "All colours"};
   public static final int[] SKIN_COST = {0, 120, 250, 450, 700, 1000, 1400, 2000, 3000};
   private static final int[] SKIN_BODY = {0xF4C430, 0xF0962A, 0x8FF0C8, 0x9AA4B0, 0xE8F0FF, 0xFF7A1A, 0x2A1A3A, 0xFFD84A, 0xFFFFFF};
   private static final int[] SKIN_STRIPE = {0x2A1A0A, 0x1A1008, 0x1F6E5A, 0x4A5260, 0xA8B8D8, 0x7A1A0A, 0x120818, 0x6A3A10, 0x262636};
   private static final int[] SKIN_EYE = {0x101010, 0x101010, 0x101010, 0x30E0FF, 0x303848, 0xFFE040, 0xE040FF, 0x101010, 0x101010};
   private static final int[] SKIN_WING = {0xE8F4FF, 0xF0F0E0, 0xD8FFF0, 0xA0E8FF, 0xF4F8FF, 0xFFD8A0, 0xD0B0FF, 0xFFF4C8, 0xF0F0FF};
   private static final int[] SKIN_TRAIL = {0xFFE070, 0xFFB050, 0xA0FFD8, 0x50E8FF, 0xE8F0FF, 0xFF7A1A, 0xB050FF, 0xFFE878, 0xFFFFFF};
   private static final String[] BEE = {
      "...ww.ww...",
      "...ww.ww...",
      "..yybbyyb..",
      ".yyybbyybke",
      "tyyybbyybyy",
      "..yybbyyb..",
      "...s...s..."};
   private static final String[] BAT_UP = {"w.......w", "ww.bbb.ww", ".wbebebw.", "...bbb..."};
   private static final String[] BAT_DOWN = {"...bbb...", ".wbebebw.", "ww.bbb.ww", "w.......w"};

   // ---- power-ups ----
   private static final int P_SHIELD = 0, P_MAGNET = 1, P_SLOW = 2, P_TINY = 3, P_RUSH = 4, P_DOUBLE = 5;
   private static final String[] POWER_NAMES = {"Honey Shield", "Magnet", "Slow-Mo", "Tiny Bee", "Rush", "Double Points"};
   private static final float[] POWER_TIME = {0.0F, 7.0F, 5.0F, 7.0F, 3.5F, 10.0F};
   private static final int[] POWER_RGB = {0xF0A020, 0xE85050, 0x60A8FF, 0xC080FF, 0xFF8A30, 0x7CFF6A};
   private static final int[] MULT_RGB = {0xFFFFFF, 0xFFFFFF, 0x7ED957, 0x60C8FF, 0xC080FF, 0xFFB050};
   private static final int[] PENTA = {0, 2, 4, 7, 9};

   // ---- missions ----
   private static final int M_COLS = 0, M_POLLEN = 1, M_NEAR = 2, M_ZONE = 3, M_POWER = 4, M_SCORE = 5, M_CHAIN = 6, M_RUNS = 7;
   private static final int[][] M_TARGETS = {{10, 20, 30, 45, 60, 80}, {20, 40, 70, 100, 150}, {2, 4, 6, 9, 12}, {1, 2, 3, 4, 5}, {1, 2, 3, 5, 7},
      {150, 300, 500, 800, 1200}, {10, 20, 30, 45, 60}, {3, 5, 8, 10}};

   private static final int MENU = 0, HIVE = 1, STATS = 2, READY = 3, PLAYING = 4, PAUSED = 5, OVER = 6;

   private static final class Column {
      float x, gapY, gap, amp, phase, blinkTo, minMargin = 999.0F;
      int idx, zone, block, flower = -1, power = -1;
      boolean scored, flowerTaken, powerTaken, smashed, blink, blinked;

      float finalGap() {
         return this.blink ? this.blinkTo : this.gapY;
      }
   }

   private static final class Pollen {
      float x, y;
      boolean taken, missed;
   }

   private static final class Hazard {
      int type;
      float x, y, baseY, vx, phase, trail, minD = 999.0F;
      boolean dead, passed;
   }

   private static final class Particle {
      float x, y, vx, vy, life, max, size, grav, phase;
      int rgb, kind;
      boolean glow;
      Sprite sprite;
   }

   private static final class Popup {
      String text;
      float x, y, life, scale;
      int rgb;
   }

   private static final class Toast {
      String title, sub;
      int reward;
      float life;
   }

   private final Screen parent;
   private final Random rng = new Random();
   private int state = MENU;
   private boolean attract = true, demo, silent;
   private long lastNanos = System.nanoTime();

   // world
   private float t, wt, beeY = H * 0.42F, vy, speed = 110.0F, scroll, flapT = 1.0F, flapCd, deathT, deathRot, slowmoT, shake, flash, trailT, ambT, grace;
   private float hazardCd = 2.5F, warnT = -1.0F, warnY;
   private int flashRgb = 0xFFFFFF;
   private int spawned, zoneOld, zoneNew, zoneLoopNew, zone, loopNow, skyFrom, skyTo;
   private float nextColumnX = W + 40.0F, zoneEdge = -9999.0F, skyB = 1.0F, lastGapY = H * 0.45F, bannerT = 99.0F;
   private boolean zoneEntered = true;
   private String bannerTitle = "", bannerSub = "";
   private int bannerRgb = 0xFFFFFF;
   private Column lastCol;

   // the current run
   private int score, chain, chainMax, runCols, runPollen, runFlowers, runNear, runCoins, runPowers, zonesEntered, runMissionCoins;
   private boolean shield, newBest, runRecorded, runStarted;
   private final float[] powerT = new float[6];
   private long runStartMs;
   private final List<String> runMissions = new ArrayList<>();

   private final List<Column> columns = new ArrayList<>();
   private final List<Pollen> pollen = new ArrayList<>();
   private final List<Hazard> hazards = new ArrayList<>();
   private final List<Particle> particles = new ArrayList<>();
   private final List<Particle> ambient = new ArrayList<>();
   private final List<Popup> popups = new ArrayList<>();
   private final List<Toast> toasts = new ArrayList<>();
   private final List<float[]> stars = new ArrayList<>();
   private final List<Object[]> hits = new ArrayList<>();
   private int[] muteBox = {0, 0, 0, 0};
   private int shakeCard = -1;
   private float cardShake, frameScale = 1.0F;
   private int frameX, frameY;
   private static ItemStack[] icons;

   public BeeDashScreen(Screen parent) {
      this(parent, MENU);
   }

   private BeeDashScreen(Screen parent, int start) {
      super(Text.literal("Bee Dash"));
      this.parent = parent;
      ensureLoaded();
      for (int i = 0; i < 70; i++) this.stars.add(new float[]{this.rng.nextFloat() * W, this.rng.nextFloat() * 190.0F, this.rng.nextFloat()});
      this.resetWorld(true);
      // A world that is already flying when the menu opens
      this.simulate(2.0F);
      if (start == READY) this.startRun();
      else if (start == HIVE) this.state = HIVE;
   }

   /** Opens straight into a run (the Arcade card's Play button). */
   public static BeeDashScreen play(Screen parent) {
      return new BeeDashScreen(parent, READY);
   }

   /** Opens straight into the Hive (bee skins). */
   public static BeeDashScreen hive(Screen parent) {
      return new BeeDashScreen(parent, HIVE);
   }

   // ---- saving ----

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan-beedash.properties");
   }

   private static int num(Properties p, String key, int def) {
      try {
         return Integer.parseInt(p.getProperty(key, String.valueOf(def)).trim());
      } catch (Exception e) {
         return def;
      }
   }

   public static void ensureLoaded() {
      if (loaded) return;
      loaded = true;
      try {
         Path f = file();
         if (Files.exists(f)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(f)) {
               p.load(in);
            }
            coins = num(p, "coins", 0);
            skinsOwned = num(p, "skins", 1) | 1;
            skin = num(p, "skin", 0);
            games = num(p, "games", 0);
            totalCols = num(p, "columns", 0);
            totalPollen = num(p, "pollen", 0);
            totalFlowers = num(p, "flowers", 0);
            totalNear = num(p, "closeCalls", 0);
            bestChain = num(p, "bestChain", 0);
            furthest = num(p, "furthest", 0);
            totalPowers = num(p, "powerUps", 0);
            missionLevel = num(p, "missionLevel", 0);
            missionsDone = num(p, "missionsDone", 0);
            mute = "true".equals(p.getProperty("mute"));
            best = Math.max(best, num(p, "best", 0));
            try {
               playMs = Long.parseLong(p.getProperty("playMs", "0").trim());
            } catch (Exception ignored) {
            }
            for (int i = 0; i < 3; i++) {
               String s = p.getProperty("m" + i);
               if (s == null) continue;
               String[] parts = s.split(",");
               if (parts.length < 4) continue;
               int[] m = new int[4];
               for (int k = 0; k < 4; k++) m[k] = Integer.parseInt(parts[k].trim());
               if (m[0] >= 0 && m[0] < M_TARGETS.length && m[1] > 0) MISSIONS[i] = m;
            }
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not read Bee Dash progress: " + e);
      }
      if (skin < 0 || skin >= SKIN_NAMES.length || (skinsOwned >> skin & 1) == 0) skin = 0;
      Random r = new Random();
      for (int i = 0; i < 3; i++) if (MISSIONS[i] == null) newMission(i, r);
   }

   static void save() {
      if (!loaded || testMode) return;
      try {
         Properties p = new Properties();
         p.setProperty("coins", String.valueOf(coins));
         p.setProperty("skins", String.valueOf(skinsOwned));
         p.setProperty("skin", String.valueOf(skin));
         p.setProperty("games", String.valueOf(games));
         p.setProperty("columns", String.valueOf(totalCols));
         p.setProperty("pollen", String.valueOf(totalPollen));
         p.setProperty("flowers", String.valueOf(totalFlowers));
         p.setProperty("closeCalls", String.valueOf(totalNear));
         p.setProperty("bestChain", String.valueOf(bestChain));
         p.setProperty("furthest", String.valueOf(furthest));
         p.setProperty("powerUps", String.valueOf(totalPowers));
         p.setProperty("missionLevel", String.valueOf(missionLevel));
         p.setProperty("missionsDone", String.valueOf(missionsDone));
         p.setProperty("mute", String.valueOf(mute));
         p.setProperty("best", String.valueOf(best));
         p.setProperty("playMs", String.valueOf(playMs));
         for (int i = 0; i < 3; i++) {
            int[] m = MISSIONS[i];
            p.setProperty("m" + i, m[0] + "," + m[1] + "," + m[2] + "," + m[3]);
         }
         try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "VoidCyan Bee Dash");
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not save Bee Dash progress: " + e);
      }
   }

   // ---- missions ----

   private static void newMission(int slot, Random r) {
      int type;
      do {
         type = r.nextInt(M_TARGETS.length);
      } while (typeUsed(type, slot));
      int[] row = M_TARGETS[type];
      int tier = Math.min(row.length - 1, missionLevel / 3 + r.nextInt(2));
      MISSIONS[slot] = new int[]{type, row[tier], 0, 0};
   }

   private static boolean typeUsed(int type, int slot) {
      for (int i = 0; i < 3; i++) if (i != slot && MISSIONS[i] != null && MISSIONS[i][0] == type) return true;
      return false;
   }

   public static String missionText(int i) {
      ensureLoaded();
      int[] m = MISSIONS[i];
      int n = m[1];
      return switch (m[0]) {
         case M_COLS -> "Pass " + n + " columns in one run";
         case M_POLLEN -> "Collect " + n + " pollen in one run";
         case M_NEAR -> "Make " + n + " close calls in one run";
         case M_ZONE -> n >= 5 ? "Fly a full loop of all five zones" : "Reach " + ZONE_NAMES[n];
         case M_POWER -> "Use " + n + " power-up" + (n == 1 ? "" : "s") + " in one run";
         case M_SCORE -> "Score " + n + " in one run";
         case M_CHAIN -> "Reach a pollen chain of " + n;
         default -> "Play " + n + " runs";
      };
   }

   public static int missionProgress(int i) {
      ensureLoaded();
      return Math.min(MISSIONS[i][2], MISSIONS[i][1]);
   }

   public static int missionTarget(int i) {
      ensureLoaded();
      return MISSIONS[i][1];
   }

   public static int missionReward(int i) {
      ensureLoaded();
      int[] m = MISSIONS[i];
      int[] row = M_TARGETS[m[0]];
      int tier = 0;
      for (int k = 0; k < row.length; k++) if (row[k] == m[1]) tier = k;
      return 40 + tier * 30;
   }

   public static String zoneLabel(int abs) {
      return ZONE_NAMES[Math.max(0, abs) % 5] + (abs >= 5 ? " (loop " + (abs / 5 + 1) + ")" : "");
   }

   public static int skinCount() {
      return Integer.bitCount(skinsOwned & 0x1FF);
   }

   private void checkMissions() {
      if (this.attract || this.demo) return;
      for (int i = 0; i < 3; i++) {
         int[] m = MISSIONS[i];
         if (m[3] == 0) continue;
         int v = switch (m[0]) {
            case M_COLS -> this.runCols;
            case M_POLLEN -> this.runPollen;
            case M_NEAR -> this.runNear;
            case M_ZONE -> this.zonesEntered;
            case M_POWER -> this.runPowers;
            case M_SCORE -> this.score;
            case M_CHAIN -> this.chainMax;
            default -> m[2];
         };
         if (m[0] != M_RUNS) m[2] = Math.max(m[2], v);
         if (m[2] >= m[1]) this.completeMission(i);
      }
   }

   private void completeMission(int i) {
      int reward = missionReward(i);
      Toast q = new Toast();
      q.title = "Mission complete!";
      q.sub = missionText(i);
      q.reward = reward;
      this.toasts.add(q);
      this.runMissions.add(q.sub);
      coins += reward;
      this.runMissionCoins += reward;
      missionsDone++;
      missionLevel++;
      this.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.2F, 0.35F);
      newMission(i, this.rng);
      save();
   }

   // ---- runs ----

   private void resetWorld(boolean att) {
      this.attract = att;
      this.demo = false;
      this.columns.clear();
      this.pollen.clear();
      this.hazards.clear();
      this.particles.clear();
      this.popups.clear();
      this.spawned = 0;
      this.nextColumnX = att ? 170.0F : W + 40.0F;
      this.zoneOld = this.zoneNew = this.zone = 0;
      this.zoneLoopNew = this.loopNow = 0;
      this.zoneEdge = -9999.0F;
      this.zoneEntered = true;
      this.skyFrom = this.skyTo;
      this.skyTo = 0;
      this.skyB = this.skyFrom == 0 ? 1.0F : 0.0F;
      this.lastGapY = H * 0.45F;
      this.lastCol = null;
      this.beeY = H * 0.42F;
      this.vy = 0.0F;
      this.speed = 110.0F;
      this.score = this.chain = this.chainMax = this.runCols = this.runPollen = this.runFlowers = this.runNear = 0;
      this.runCoins = this.runPowers = this.zonesEntered = this.runMissionCoins = 0;
      this.shield = false;
      Arrays.fill(this.powerT, 0.0F);
      this.grace = 0.0F;
      this.newBest = false;
      this.runMissions.clear();
      this.warnT = -1.0F;
      this.hazardCd = 2.5F;
      this.deathT = this.deathRot = this.slowmoT = 0.0F;
      this.bannerT = 99.0F;
   }

   private void startRun() {
      this.resetWorld(false);
      this.state = READY;
      this.runStarted = false;
      this.runRecorded = false;
      for (int[] m : MISSIONS) {
         if (m[0] != M_RUNS) m[2] = 0;
         m[3] = 1;
      }
   }

   private void toMenu() {
      this.finishRunIfLive();
      this.resetWorld(true);
      this.state = MENU;
   }

   private void pause() {
      if (this.state == PLAYING && !this.demo) this.state = PAUSED;
   }

   private void resume() {
      if (this.state == PAUSED) {
         this.state = PLAYING;
         this.lastNanos = System.nanoTime();
      }
   }

   private void restart() {
      this.finishRunIfLive();
      this.startRun();
   }

   private void finishRunIfLive() {
      if ((this.state == PLAYING || this.state == PAUSED) && this.runStarted) this.finishRun();
   }

   /** Books the run: totals, coins, the best score and the "play N runs" mission. Only once per run. */
   private void finishRun() {
      if (this.runRecorded || this.demo || this.attract || !this.runStarted) return;
      this.runRecorded = true;
      games++;
      totalCols += this.runCols;
      totalPollen += this.runPollen;
      totalFlowers += this.runFlowers;
      totalNear += this.runNear;
      totalPowers += this.runPowers;
      bestChain = Math.max(bestChain, this.chainMax);
      furthest = Math.max(furthest, this.loopNow * 5 + this.zone);
      playMs += System.currentTimeMillis() - this.runStartMs;
      coins += this.runCoins;
      if (this.score > best) {
         best = this.score;
         this.newBest = true;
         VoidCyanClient.markConfigDirty();
         this.confetti();
         this.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.5F);
      }
      for (int[] m : MISSIONS) if (m[3] == 1 && m[0] == M_RUNS) m[2]++;
      this.checkMissions();
      save();
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      this.finishRunIfLive();
      save();
      MinecraftClient.getInstance().setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.finishRunIfLive();
      save();
      super.removed();
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fillGradient(0, 0, this.width, this.height, 0xE8070812, 0xF00B0D18);
   }

   private void sound(SoundEvent e, float pitch, float vol) {
      if (mute || this.silent) return;
      MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, vol));
   }

   private static Sprite sprite(Block b) {
      return MinecraftClient.getInstance().getBakedModelManager().getBlockModels().getModelParticleSprite(b.getDefaultState());
   }

   private static ItemStack icon(int i) {
      if (icons == null) {
         icons = new ItemStack[]{new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.LODESTONE), new ItemStack(Items.CLOCK),
            new ItemStack(Items.SMALL_AMETHYST_BUD), new ItemStack(Items.FIREWORK_ROCKET), new ItemStack(Items.EXPERIENCE_BOTTLE),
            new ItemStack(Items.HONEYCOMB)};
      }
      return icons[i];
   }

   private static int argb(int rgb, float a) {
      return MathHelper.clamp((int)(a * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
   }

   private static float hash(int i) {
      int h = i * 0x27D4EB2D;
      h ^= h >>> 15;
      h *= 0x85EBCA6B;
      h ^= h >>> 13;
      return (h & 0xFFFF) / 65535.0F;
   }

   private static float diff(float p) {
      return 1.0F - (float)Math.exp(-p / 45.0F);
   }

   private static boolean in(float mx, float my, float x, float y, float w, float h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int mult() {
      return 1 + Math.min(4, this.chain / 12);
   }

   private float flapVelocity() {
      return this.zone == 4 ? -235.0F : -265.0F;
   }

   private int zoneAt(float x) {
      return x < this.zoneEdge ? this.zoneOld : this.zoneNew;
   }

   private float gapY(Column col) {
      if (col.blink) return col.blinked ? col.blinkTo : col.gapY;
      return col.gapY + (col.amp > 0.0F ? MathHelper.sin(this.wt * 1.8F + col.phase) * col.amp : 0.0F);
   }

   private int addScore(int base) {
      int pts = base * this.mult() * (this.powerT[P_DOUBLE] > 0.0F ? 2 : 1);
      this.score += pts;
      return pts;
   }

   private void popup(String s, float x, float y, int rgb, float scale) {
      Popup p = new Popup();
      p.text = s;
      p.x = x;
      p.y = y;
      p.rgb = rgb;
      p.scale = scale;
      p.life = 0.9F;
      this.popups.add(p);
   }

   // ---- simulation ----

   private void simulate(float seconds) {
      this.silent = true;
      for (float s = 0.0F; s < seconds; s += 1.0F / 60.0F) this.update(1.0F / 60.0F);
      this.silent = false;
   }

   private void update(float rdt) {
      this.t += rdt;
      if (this.bannerT < 99.0F) this.bannerT += rdt;
      this.shake = Math.max(0.0F, this.shake - rdt * 20.0F);
      this.flash = Math.max(0.0F, this.flash - rdt * 2.5F);
      this.cardShake = Math.max(0.0F, this.cardShake - rdt);
      if (!this.toasts.isEmpty()) {
         Toast q = this.toasts.get(0);
         q.life += rdt;
         if (q.life > 2.8F) this.toasts.remove(0);
      }
      if (this.state == PAUSED) return;
      float k = 1.0F;
      if (this.slowmoT > 0.0F) {
         this.slowmoT -= rdt;
         k = 0.2F;
      }
      boolean live = this.state == PLAYING;
      if (live && this.powerT[P_SLOW] > 0.0F) k *= 0.6F;
      float dt = rdt * k;
      this.wt += dt;
      if (live) {
         for (int i = 1; i < 6; i++) {
            if (this.powerT[i] > 0.0F) {
               this.powerT[i] -= rdt;
               if (this.powerT[i] <= 0.0F) {
                  this.powerT[i] = 0.0F;
                  this.powerEnded(i);
               }
            }
         }
      }
      this.grace = Math.max(0.0F, this.grace - rdt);
      if (this.skyB < 1.0F) this.skyB = Math.min(1.0F, this.skyB + rdt / 1.5F);
      this.flapT += dt;
      this.flapCd -= dt;
      this.updateParticles(dt);
      this.updateAmbient(dt);
      for (int i = this.popups.size() - 1; i >= 0; i--) {
         Popup p = this.popups.get(i);
         p.life -= rdt;
         p.y -= 22.0F * rdt;
         if (p.life <= 0.0F) this.popups.remove(i);
      }

      if (this.state == READY) {
         this.beeY = H * 0.42F + MathHelper.sin(this.t * 3.0F) * 6.0F;
         this.vy = 0.0F;
         this.scroll += dt * this.speed;
         this.spawnTrail(dt);
         return;
      }
      if (this.state == OVER) {
         this.deathT += rdt;
         this.speed *= (float)Math.exp(-dt * 3.0F);
         if (this.beeY < GROUND - 6.0F) {
            this.vy = Math.min(this.vy + 900.0F * dt, 500.0F);
            this.beeY = Math.min(GROUND - 6.0F, this.beeY + this.vy * dt);
            this.deathRot += dt * 9.0F;
         }
         this.scrollWorld(dt);
         return;
      }
      // Playing, or the menus' attract flight: small steps so nothing tunnels through a pickup at high speed
      int n = Math.max(1, (int)Math.ceil(dt * 120.0F));
      for (int i = 0; i < n && this.state != OVER; i++) this.step(dt / n);
   }

   private void step(float dt) {
      boolean auto = this.attract || this.demo;
      boolean end = this.zone == 4;
      float g = end ? 675.0F : 900.0F, maxFall = end ? 330.0F : 420.0F;
      float f = diff(this.attract ? this.runCols % 50 : this.runCols);
      float target = 110.0F + 70.0F * f + (this.attract ? 0.0F : this.loopNow * 15.0F);
      if (this.powerT[P_RUSH] > 0.0F) target *= 1.8F;
      this.speed += (target - this.speed) * Math.min(1.0F, dt * 3.0F);
      if (auto) this.autopilot();
      this.vy = Math.min(this.vy + g * dt, maxFall);
      this.beeY += this.vy * dt;
      this.scrollWorld(dt);
      while (this.nextColumnX <= W + 40.0F) this.spawnColumn();
      this.spawnTrail(dt);
      this.fireballs(dt);
      this.collide(dt);
      if (this.state == PLAYING) this.checkMissions();
   }

   private void autopilot() {
      Column next = null;
      for (Column col : this.columns) {
         if (!col.smashed && col.x + CW > BEE_X - 10.0F && (next == null || col.x < next.x)) next = col;
      }
      float target = next == null ? H * 0.45F : next.blink && !next.blinked ? next.blinkTo : this.gapY(next);
      if (this.flapCd <= 0.0F && this.beeY + this.vy * 0.12F > target + 8.0F) {
         this.flap();
         this.flapCd = 0.16F;
      }
   }

   private void flap() {
      this.vy = this.flapVelocity();
      this.flapT = 0.0F;
      if (!this.attract) this.sound(SoundEvents.ENTITY_BEE_POLLINATE, 1.4F + this.rng.nextFloat() * 0.3F, 0.25F);
      float k = this.powerT[P_TINY] > 0.0F ? 0.6F : 1.0F;
      for (int i = 0; i < 3; i++) {
         Particle p = new Particle();
         p.x = BEE_X - 6.0F * k;
         p.y = this.beeY + 4.0F * k;
         p.vx = -60.0F - this.speed * 0.2F - this.rng.nextFloat() * 30.0F;
         p.vy = 20.0F + this.rng.nextFloat() * 30.0F;
         p.size = 1.5F;
         p.life = p.max = 0.35F;
         p.rgb = 0xF0F4FF;
         this.particles.add(p);
      }
   }

   private void userFlap() {
      if (this.state == READY) {
         this.state = PLAYING;
         this.runStarted = true;
         this.runStartMs = System.currentTimeMillis();
         this.bannerT = 0.0F;
         this.bannerTitle = "ZONE 1";
         this.bannerSub = ZONE_NAMES[0];
         this.bannerRgb = ZONE_ACCENT[0];
         this.flap();
      } else if (this.state == PLAYING && !this.demo) {
         this.flap();
      }
   }

   private void scrollWorld(float dt) {
      float dx = this.speed * dt;
      this.scroll += dx;
      this.nextColumnX -= dx;
      if (this.zoneEdge > -9000.0F) this.zoneEdge -= dx;
      if (!this.zoneEntered && this.zoneEdge <= BEE_X) this.enterZone();
      for (int i = this.columns.size() - 1; i >= 0; i--) {
         Column col = this.columns.get(i);
         col.x -= dx;
         if (col.blink && !col.blinked && col.x < 215.0F) this.blink(col);
         if (col.x < -60.0F) this.columns.remove(i);
      }
      for (int i = this.pollen.size() - 1; i >= 0; i--) {
         Pollen pl = this.pollen.get(i);
         pl.x -= dx;
         if (pl.x < -20.0F) this.pollen.remove(i);
      }
      for (int i = this.hazards.size() - 1; i >= 0; i--) {
         Hazard h = this.hazards.get(i);
         h.x += h.vx * dt - dx;
         if (h.type == 0) {
            h.y = h.baseY + MathHelper.sin(this.wt * 4.0F + h.phase) * 8.0F;
         } else {
            h.trail -= dt;
            if (h.trail <= 0.0F) {
               h.trail = 0.03F;
               Particle p = new Particle();
               p.x = h.x + 4.0F;
               p.y = h.y + (this.rng.nextFloat() - 0.5F) * 5.0F;
               p.vx = -this.speed * 0.2F;
               p.vy = -10.0F - this.rng.nextFloat() * 15.0F;
               p.size = 2.0F;
               p.life = p.max = 0.4F;
               p.rgb = this.rng.nextBoolean() ? 0xFF8A30 : 0xFFD050;
               p.glow = true;
               this.particles.add(p);
            }
         }
         if (h.x < -30.0F || h.dead) this.hazards.remove(i);
      }
   }

   private void enterZone() {
      this.zoneEntered = true;
      this.zone = this.zoneNew;
      this.loopNow = this.zoneLoopNew;
      this.skyFrom = this.skyTo;
      this.skyTo = this.zone;
      this.skyB = 0.0F;
      if (this.attract || this.state != PLAYING) return;
      this.zonesEntered++;
      this.bannerT = 0.0F;
      this.bannerRgb = ZONE_ACCENT[this.zone];
      if (this.zone == 0) {
         this.bannerTitle = "LOOP " + (this.loopNow + 1);
         this.bannerSub = "Faster!";
      } else {
         this.bannerTitle = "ZONE " + (this.zone + 1);
         this.bannerSub = ZONE_NAMES[this.zone];
      }
      this.sound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.8F, 0.45F);
      this.sound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.2F, 0.35F);
   }

   private void blink(Column col) {
      col.blinked = true;
      float cx = col.x + CW / 2.0F;
      this.burst(cx, col.gapY, 0xC080FF, 10, 60.0F);
      this.burst(cx, col.blinkTo, 0xE0B0FF, 12, 60.0F);
      if (!this.attract) this.sound(SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.3F, 0.25F);
   }

   private boolean powerOnField() {
      if (this.shield) return true;
      for (int i = 1; i < 6; i++) if (this.powerT[i] > 0.0F) return true;
      for (Column col : this.columns) if (col.power >= 0 && !col.powerTaken) return true;
      return false;
   }

   private void spawnColumn() {
      int idx = this.spawned++;
      int z = idx / ZONE_LEN % 5;
      int lp = this.attract ? 0 : idx / (ZONE_LEN * 5);
      float f = diff(this.attract ? idx % 50 : idx);
      Column col = new Column();
      col.idx = idx;
      col.zone = z;
      col.x = this.nextColumnX;
      col.gap = Math.max(66.0F, 96.0F - 24.0F * f - lp * 4.0F);
      float lo = 36.0F + col.gap / 2.0F, hi = GROUND - 24.0F - col.gap / 2.0F;
      float range = 70.0F + 40.0F * f;
      col.gapY = MathHelper.clamp(this.lastGapY + (this.rng.nextFloat() * 2.0F - 1.0F) * range, lo, hi);
      col.block = this.rng.nextInt(ZONE_BLOCKS[z].length);
      boolean first = idx % ZONE_LEN == 0;
      if (first && idx > 0) {
         // A new zone starts just before this column
         this.zoneOld = this.zoneNew;
         this.zoneNew = z;
         this.zoneLoopNew = lp;
         this.zoneEdge = col.x - 50.0F;
         this.zoneEntered = false;
      }
      if (!first && idx >= 2) {
         float pistons = z == 1 ? 0.4F : lp >= 1 ? 0.15F : 0.0F;
         if (z == 4 && this.rng.nextFloat() < 0.35F) {
            col.blink = true;
            float to;
            int tries = 0;
            do {
               to = lo + this.rng.nextFloat() * (hi - lo);
            } while (Math.abs(to - col.gapY) < 40.0F && ++tries < 12);
            col.blinkTo = to;
         } else if (this.rng.nextFloat() < pistons) {
            col.amp = 14.0F + 10.0F * f;
            col.gapY = MathHelper.clamp(col.gapY, lo + col.amp, Math.max(lo + col.amp, hi - col.amp));
            col.phase = this.rng.nextFloat() * 6.28F;
         }
      }
      if (!this.attract && idx >= 3 && !this.powerOnField() && this.rng.nextFloat() < 0.16F) {
         col.power = this.rng.nextInt(6);
      } else if (this.rng.nextFloat() < 0.45F) {
         col.flower = this.rng.nextInt(ZONE_FLOWERS[z].length);
      }
      Column prev = this.lastCol;
      if (prev != null && prev.idx == idx - 1) {
         // A pollen trail from the last gap to this one
         float y0 = prev.finalGap(), y1 = col.finalGap();
         float x0 = prev.x + CW / 2.0F, x1 = col.x + CW / 2.0F;
         for (int i = 1; i <= 4; i++) {
            float fr = i * 0.2F, s = fr * fr * (3.0F - 2.0F * fr);
            Pollen pl = new Pollen();
            pl.x = x0 + (x1 - x0) * fr;
            pl.y = y0 + (y1 - y0) * s;
            this.pollen.add(pl);
         }
         // Bats hang about between cave columns, off to one side of the trail
         if (z == 2 && prev.zone == 2 && this.rng.nextFloat() < 0.55F) {
            float py = (y0 + y1) / 2.0F;
            float off = 34.0F + this.rng.nextFloat() * 10.0F;
            float y = py + (this.rng.nextBoolean() ? off : -off);
            if (y < 26.0F || y > GROUND - 14.0F) y = py - (y - py);
            Hazard h = new Hazard();
            h.type = 0;
            h.x = (x0 + x1) / 2.0F;
            h.baseY = h.y = MathHelper.clamp(y, 26.0F, GROUND - 14.0F);
            h.vx = -15.0F;
            h.phase = this.rng.nextFloat() * 6.28F;
            this.hazards.add(h);
         }
      }
      this.lastCol = col;
      this.lastGapY = col.finalGap();
      this.columns.add(col);
      this.nextColumnX += 160.0F - 30.0F * f;
   }

   private void fireballs(float dt) {
      if (this.zone != 3) {
         this.warnT = -1.0F;
         return;
      }
      if (this.warnT >= 0.0F) {
         this.warnT -= dt;
         if (this.warnT < 0.0F) {
            Hazard h = new Hazard();
            h.type = 1;
            h.x = W + 10.0F;
            h.y = h.baseY = this.warnY;
            h.vx = -150.0F - this.loopNow * 20.0F;
            this.hazards.add(h);
            this.hazardCd = Math.max(0.8F, 2.6F - this.loopNow * 0.3F + this.rng.nextFloat() * 1.2F);
            if (!this.attract) this.sound(SoundEvents.ENTITY_GHAST_SHOOT, 1.2F, 0.25F);
         }
      } else {
         this.hazardCd -= dt;
         if (this.hazardCd <= 0.0F) {
            this.warnT = 0.9F;
            this.warnY = MathHelper.clamp(this.beeY, 34.0F, GROUND - 20.0F);
            if (!this.attract) this.sound(SoundEvents.ENTITY_GHAST_WARN, 1.5F, 0.12F);
         }
      }
   }

   private void collide(float dt) {
      boolean auto = this.attract || this.demo;
      boolean tiny = this.powerT[P_TINY] > 0.0F, rush = this.powerT[P_RUSH] > 0.0F, safe = auto || this.grace > 0.0F;
      float r = tiny ? 3.5F : 6.0F, hw = tiny ? 4.0F : 7.0F;
      for (Column col : this.columns) {
         float gy = this.gapY(col), top = gy - col.gap / 2.0F, bot = gy + col.gap / 2.0F;
         if (!col.smashed && BEE_X + hw > col.x + 2.0F && BEE_X - hw < col.x + CW - 2.0F) {
            float margin = Math.min(this.beeY - r - top, bot - (this.beeY + r));
            if (margin < 0.0F) {
               if (rush && !this.attract) {
                  this.smash(col);
               } else if (!safe) {
                  if (!this.shield) {
                     this.die();
                     return;
                  }
                  this.shield = false;
                  this.grace = 0.8F;
                  this.smash(col);
                  this.sound(SoundEvents.ITEM_SHIELD_BLOCK.value(), 1.2F, 0.5F);
               }
            } else {
               col.minMargin = Math.min(col.minMargin, margin);
            }
         }
         // The flower or power-up waiting in the gap
         float cx = col.x + CW / 2.0F;
         if (col.flower >= 0 && !col.flowerTaken && Math.abs(cx - BEE_X) < 12.0F && Math.abs(gy - this.beeY) < 12.0F) this.takeFlower(col, cx, gy);
         if (col.power >= 0 && !col.powerTaken && Math.abs(cx - BEE_X) < 13.0F && Math.abs(gy - this.beeY) < 13.0F) {
            col.powerTaken = true;
            this.activate(col.power, cx, gy);
         }
         if (!col.scored && col.x + CW < BEE_X - hw) {
            col.scored = true;
            this.runCols++;
            if (!this.attract) {
               this.addScore(10);
               this.sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.9F + Math.min(0.9F, this.runCols * 0.012F), 0.2F);
               if (!col.smashed && col.minMargin < 5.0F) this.nearMiss();
            }
         }
      }
      // Ground and ceiling (the caves have a real one)
      if (this.beeY + r > GROUND) {
         if (!safe && !rush) {
            if (!this.shield) {
               this.die();
               return;
            }
            this.shield = false;
            this.grace = 0.8F;
            this.beeY = GROUND - r - 1.0F;
            this.vy = -300.0F;
            this.sound(SoundEvents.ITEM_SHIELD_BLOCK.value(), 1.2F, 0.5F);
            this.burst(BEE_X, GROUND, 0xF0A020, 10, 80.0F);
         } else {
            this.beeY = GROUND - r;
            this.vy = Math.min(this.vy, this.flapVelocity());
         }
      }
      boolean cave = this.zoneAt(BEE_X) == 2;
      float ceil = cave ? 16.0F : 4.0F;
      if (this.beeY - r < ceil) {
         if (cave && !safe && !rush) {
            if (!this.shield) {
               this.die();
               return;
            }
            this.shield = false;
            this.grace = 0.8F;
            this.beeY = ceil + r + 1.0F;
            this.vy = 120.0F;
            this.sound(SoundEvents.ITEM_SHIELD_BLOCK.value(), 1.2F, 0.5F);
         } else {
            this.beeY = ceil + r;
            this.vy = Math.max(this.vy, 0.0F);
         }
      }
      // Pollen
      boolean magnet = this.powerT[P_MAGNET] > 0.0F && !this.attract;
      for (Pollen pl : this.pollen) {
         if (pl.taken || pl.missed) continue;
         float dx = BEE_X - pl.x, dy = this.beeY - pl.y;
         if (magnet) {
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            if (d < 70.0F && d > 0.5F) {
               float sp = Math.min(d, (120.0F + 260.0F * (1.0F - d / 70.0F)) * dt);
               pl.x += dx / d * sp;
               pl.y += dy / d * sp;
               dx = BEE_X - pl.x;
               dy = this.beeY - pl.y;
            }
         }
         if (Math.abs(dx) < 9.0F && Math.abs(dy) < 9.0F) {
            this.takePollen(pl);
         } else if (pl.x < BEE_X - 14.0F) {
            pl.missed = true;
            if (!this.attract) {
               if (this.chain >= 6) this.popup("chain broken", BEE_X, this.beeY - 14.0F, 0xFF7070, 0.7F);
               this.chain = 0;
            }
         }
      }
      // Bats and fireballs
      for (Hazard h : this.hazards) {
         if (h.dead) continue;
         float dx = h.x - BEE_X, dy = h.y - this.beeY;
         float d = (float)Math.sqrt(dx * dx + dy * dy) - (h.type == 0 ? 6.0F : 5.0F) - r;
         if (d < 0.0F) {
            if (rush && !this.attract) {
               h.dead = true;
               this.burst(h.x, h.y, h.type == 0 ? 0x3A3048 : 0xFF8A30, 10, 90.0F);
               this.popup("POW! +" + this.addScore(15), h.x, h.y - 12.0F, 0xFFB050, 0.8F);
               this.sound(h.type == 0 ? SoundEvents.ENTITY_BAT_DEATH : SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.2F, 0.35F);
            } else if (!safe) {
               if (!this.shield) {
                  this.die();
                  return;
               }
               this.shield = false;
               this.grace = 0.8F;
               h.dead = true;
               this.burst(h.x, h.y, 0xF0A020, 10, 80.0F);
               this.sound(SoundEvents.ITEM_SHIELD_BLOCK.value(), 1.2F, 0.5F);
            }
         } else {
            h.minD = Math.min(h.minD, d);
         }
         if (!h.passed && h.x < BEE_X - 16.0F) {
            h.passed = true;
            if (!this.attract && !h.dead && h.minD < 10.0F) this.nearMiss();
         }
      }
   }

   private void takePollen(Pollen pl) {
      pl.taken = true;
      for (int i = 0; i < 4; i++) {
         Particle p = new Particle();
         p.x = pl.x;
         p.y = pl.y;
         p.vx = (this.rng.nextFloat() - 0.5F) * 80.0F - this.speed * 0.3F;
         p.vy = (this.rng.nextFloat() - 0.5F) * 80.0F;
         p.size = 1.5F;
         p.life = p.max = 0.35F;
         p.rgb = 0xFFE070;
         p.glow = true;
         this.particles.add(p);
      }
      if (this.attract) return;
      this.chain++;
      this.chainMax = Math.max(this.chainMax, this.chain);
      this.runPollen++;
      this.runCoins++;
      this.addScore(1);
      int s = (this.chain - 1) % 10;
      float pitch = 0.6F * (float)Math.pow(2.0, (PENTA[s % 5] + 12 * (s / 5)) / 12.0);
      this.sound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), pitch, 0.22F);
      if (this.chain % 12 == 0 && this.chain <= 48) {
         int m = this.mult();
         this.popup("x" + m + "!", BEE_X + 8.0F, this.beeY - 18.0F, MULT_RGB[m], 1.2F);
         this.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6F, 0.25F);
         this.flash = 0.25F;
         this.flashRgb = MULT_RGB[m];
      }
   }

   private void takeFlower(Column col, float cx, float gy) {
      col.flowerTaken = true;
      this.burst(cx, gy, ZONE_ACCENT[col.zone], 10, 70.0F);
      this.burst(cx, gy, 0xFF9AB0, 6, 50.0F);
      if (this.attract) return;
      this.runFlowers++;
      this.runCoins += 5;
      this.popup("+" + this.addScore(25), cx, gy - 12.0F, 0xFF9AB0, 0.9F);
      this.sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.3F, 0.4F);
   }

   private void activate(int p, float cx, float cy) {
      this.burst(cx, cy, POWER_RGB[p], 14, 90.0F);
      if (this.attract) return;
      this.runPowers++;
      if (p == P_SHIELD) this.shield = true;
      else this.powerT[p] = POWER_TIME[p];
      this.popup(POWER_NAMES[p].toUpperCase(Locale.ROOT) + "!", BEE_X + 6.0F, this.beeY - 18.0F, POWER_RGB[p], 0.9F);
      this.flash = 0.35F;
      this.flashRgb = POWER_RGB[p];
      switch (p) {
         case P_SHIELD -> this.sound(SoundEvents.ITEM_HONEY_BOTTLE_DRINK.value(), 1.2F, 0.5F);
         case P_MAGNET -> this.sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.8F, 0.7F);
         case P_SLOW -> this.sound(SoundEvents.BLOCK_BEACON_ACTIVATE, 1.6F, 0.4F);
         case P_TINY -> this.sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.8F, 0.7F);
         case P_RUSH -> this.sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0F, 0.6F);
         default -> this.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4F, 0.3F);
      }
   }

   private void powerEnded(int p) {
      // A moment to find your feet when Rush ends or you grow back to full size
      if (p == P_RUSH) this.grace = Math.max(this.grace, 1.0F);
      if (p == P_TINY) this.grace = Math.max(this.grace, 0.5F);
   }

   private void nearMiss() {
      this.runNear++;
      this.popup("CLOSE! +" + this.addScore(5), BEE_X + 4.0F, this.beeY - 16.0F, 0xFFE070, 0.8F);
      this.shake = Math.max(this.shake, 2.0F);
      this.sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6F, 0.3F);
   }

   private void smash(Column col) {
      col.smashed = true;
      Block b = ZONE_BLOCKS[col.zone][col.block];
      Sprite s = sprite(b);
      for (int i = 0; i < 16; i++) {
         Particle p = new Particle();
         p.x = col.x + this.rng.nextFloat() * CW;
         p.y = this.beeY + (this.rng.nextFloat() - 0.5F) * 70.0F;
         p.vx = 40.0F + this.rng.nextFloat() * 140.0F - this.speed * 0.4F;
         p.vy = -50.0F - this.rng.nextFloat() * 150.0F;
         p.grav = 520.0F;
         p.size = 4.0F + this.rng.nextFloat() * 4.0F;
         p.life = p.max = 0.7F + this.rng.nextFloat() * 0.5F;
         p.sprite = s;
         this.particles.add(p);
      }
      this.shake = Math.max(this.shake, 4.0F);
      if (!this.attract) {
         this.sound(b.getDefaultState().getSoundGroup().getBreakSound(), 0.9F, 0.7F);
         this.popup("SMASH! +" + this.addScore(5), col.x + CW / 2.0F, this.beeY - 22.0F, 0xFFB050, 0.8F);
      }
   }

   private void die() {
      if (this.state != PLAYING) return;
      this.state = OVER;
      this.deathT = 0.0F;
      this.vy = -140.0F;
      this.deathRot = 0.0F;
      this.slowmoT = 0.4F;
      this.shake = 8.0F;
      this.flash = 0.7F;
      this.flashRgb = 0xFF4040;
      this.sound(SoundEvents.ENTITY_BEE_HURT, 1.0F, 0.6F);
      this.sound(SoundEvents.ENTITY_BEE_DEATH, 1.3F, 0.3F);
      this.burst(BEE_X, this.beeY, SKIN_BODY[skin], 18, 120.0F);
      this.burst(BEE_X, this.beeY, SKIN_STRIPE[skin], 8, 100.0F);
      this.finishRun();
   }

   private void burst(float x, float y, int rgb, int n, float sp) {
      for (int i = 0; i < n; i++) {
         double a = this.rng.nextDouble() * Math.PI * 2.0;
         float v = sp * (0.4F + this.rng.nextFloat() * 0.8F);
         Particle p = new Particle();
         p.x = x;
         p.y = y;
         p.vx = (float)Math.cos(a) * v - this.speed * 0.3F;
         p.vy = (float)Math.sin(a) * v - 30.0F;
         p.grav = 160.0F;
         p.size = 2.0F;
         p.life = p.max = 0.5F + this.rng.nextFloat() * 0.5F;
         p.rgb = rgb;
         this.particles.add(p);
      }
   }

   private void confetti() {
      int[] cols = {0xF4C430, 0xFF6A8A, 0x7ED957, 0x60C8FF, 0xC080FF, 0xFFFFFF};
      for (int i = 0; i < 80; i++) {
         Particle p = new Particle();
         p.x = this.rng.nextFloat() * W;
         p.y = -10.0F - this.rng.nextFloat() * 60.0F;
         p.vx = (this.rng.nextFloat() - 0.5F) * 60.0F;
         p.vy = 40.0F + this.rng.nextFloat() * 60.0F;
         p.grav = 40.0F;
         p.size = 2.0F + this.rng.nextFloat();
         p.life = p.max = 2.5F + this.rng.nextFloat();
         p.rgb = cols[this.rng.nextInt(cols.length)];
         p.kind = 3;
         p.phase = this.rng.nextFloat() * 6.28F;
         this.particles.add(p);
      }
   }

   private void spawnTrail(float dt) {
      this.trailT -= dt;
      if (this.trailT > 0.0F) return;
      this.trailT = 0.025F;
      float k = this.powerT[P_TINY] > 0.0F ? 0.6F : 1.0F;
      Particle p = new Particle();
      p.x = BEE_X - 9.0F * k;
      p.y = this.beeY + (this.rng.nextFloat() - 0.5F) * 4.0F * k;
      p.vx = -this.speed * 0.6F - 10.0F;
      p.vy = (this.rng.nextFloat() - 0.5F) * 10.0F;
      p.size = 1.5F * k;
      p.life = p.max = 0.35F;
      switch (skin) {
         case 5 -> {
            p.vy = -25.0F - this.rng.nextFloat() * 25.0F;
            p.rgb = GuiStyle.blend(0xFF5A10, 0xFFE040, this.rng.nextFloat());
            p.size = 2.0F * k;
            p.life = p.max = 0.45F;
            p.glow = true;
         }
         case 6 -> {
            p.vy = (this.rng.nextFloat() - 0.5F) * 40.0F;
            p.rgb = this.rng.nextBoolean() ? 0xB050FF : 0xE080FF;
            p.glow = true;
         }
         case 8 -> p.rgb = MathHelper.hsvToRgb(this.t * 0.8F % 1.0F, 0.6F, 1.0F);
         default -> p.rgb = SKIN_TRAIL[Math.max(0, Math.min(SKIN_TRAIL.length - 1, skin))];
      }
      this.particles.add(p);
   }

   private void updateParticles(float dt) {
      for (int i = this.particles.size() - 1; i >= 0; i--) {
         Particle p = this.particles.get(i);
         p.x += p.vx * dt;
         p.y += p.vy * dt;
         p.vy += p.grav * dt;
         if (p.kind == 3) p.x += MathHelper.sin(this.t * 6.0F + p.phase) * 25.0F * dt;
         p.life -= dt;
         if (p.life <= 0.0F) this.particles.remove(i);
      }
      while (this.particles.size() > 700) this.particles.remove(0);
   }

   private void updateAmbient(float dt) {
      this.ambT -= dt;
      if (this.ambT <= 0.0F && this.ambient.size() < 140) {
         Particle p = new Particle();
         p.phase = this.rng.nextFloat() * 6.28F;
         switch (this.skyTo) {
            case 0 -> {
               this.ambT = 0.22F;
               p.x = this.rng.nextFloat() * (W + 60.0F);
               p.y = -4.0F;
               p.vx = -25.0F - this.rng.nextFloat() * 25.0F;
               p.vy = 14.0F + this.rng.nextFloat() * 10.0F;
               p.kind = 2;
               p.size = 2.0F;
               p.life = p.max = 12.0F;
               int pick = this.rng.nextInt(3);
               p.rgb = pick == 0 ? 0xFFF4F8 : pick == 1 ? 0xFFB0C8 : 0xFFD8E4;
            }
            case 1 -> {
               this.ambT = 0.28F;
               p.x = this.rng.nextFloat() * W;
               p.y = 60.0F + this.rng.nextFloat() * 140.0F;
               p.vx = -10.0F - this.rng.nextFloat() * 10.0F;
               p.vy = (this.rng.nextFloat() - 0.5F) * 6.0F;
               p.kind = 1;
               p.size = 1.5F;
               p.life = p.max = 5.0F;
               p.rgb = 0xD8FF60;
            }
            case 2 -> {
               this.ambT = 0.18F;
               p.x = this.rng.nextFloat() * W;
               p.y = 20.0F + this.rng.nextFloat() * (GROUND - 30.0F);
               p.vx = -8.0F - this.rng.nextFloat() * 8.0F;
               p.vy = -2.0F - this.rng.nextFloat() * 4.0F;
               p.size = 1.0F;
               p.life = p.max = 4.0F;
               p.rgb = 0xA8B0C0;
            }
            case 3 -> {
               this.ambT = 0.07F;
               p.x = this.rng.nextFloat() * W;
               p.y = GROUND;
               p.vx = (this.rng.nextFloat() - 0.5F) * 20.0F - 15.0F;
               p.vy = -25.0F - this.rng.nextFloat() * 45.0F;
               p.kind = 4;
               p.size = 1.5F;
               p.life = p.max = 2.2F + this.rng.nextFloat();
               p.rgb = this.rng.nextBoolean() ? 0xFF8A30 : 0xFFD050;
            }
            default -> {
               this.ambT = 0.2F;
               p.x = this.rng.nextFloat() * W;
               p.y = 20.0F + this.rng.nextFloat() * (GROUND - 20.0F);
               p.vx = -6.0F - this.rng.nextFloat() * 6.0F;
               p.vy = -6.0F - this.rng.nextFloat() * 6.0F;
               p.kind = 4;
               p.size = 1.5F;
               p.life = p.max = 3.0F;
               p.rgb = this.rng.nextBoolean() ? 0xC080FF : 0xE8B8FF;
            }
         }
         this.ambient.add(p);
      }
      for (int i = this.ambient.size() - 1; i >= 0; i--) {
         Particle p = this.ambient.get(i);
         p.x += p.vx * dt;
         p.y += p.vy * dt;
         if (p.kind == 1) p.y += MathHelper.sin(this.t * 2.0F + p.phase) * 10.0F * dt;
         if (p.kind == 2) p.x += MathHelper.sin(this.t * 3.0F + p.phase) * 15.0F * dt;
         p.life -= dt;
         if (p.life <= 0.0F || p.y > GROUND || p.x < -10.0F) this.ambient.remove(i);
      }
   }

   // ---- drawing ----

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = Math.min(0.05F, (now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      if (this.state == PLAYING && !this.demo && this.client != null && !this.client.isWindowFocused()) this.pause();
      this.update(dt);
      super.render(c, mouseX, mouseY, delta);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      float scale = Math.min((this.width - 30) / W, (this.height - 50) / H);
      int gw = Math.round(W * scale), gh = Math.round(H * scale);
      int gx = (this.width - gw) / 2, gy = (this.height - gh) / 2 + 8;
      this.frameScale = scale;
      this.frameX = gx;
      this.frameY = gy;
      int tint = GuiStyle.blend(primary, ZONE_ACCENT[this.zone], 0.5F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), gx - 40, gy - 40, 0, 0, gw + 80, gh + 80, 64, 64, 64, 64, 0x50000000 | tint);
      GuiStyle.roundedRect(c, gx - 8, gy - 8, gw + 16, gh + 16, 12, 0xFF101420);
      GuiStyle.roundedOutline(c, gx - 8, gy - 8, gw + 16, gh + 16, 12, 0xA0000000 | tint);
      float mx = (mouseX - gx) / scale, my = (mouseY - gy) / scale;
      this.hits.clear();
      c.enableScissor(gx, gy, gx + gw, gy + gh);
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(gx, gy);
      m.scale(scale, scale);
      m.pushMatrix();
      if (this.shake > 0.0F) m.translate((this.rng.nextFloat() - 0.5F) * this.shake, (this.rng.nextFloat() - 0.5F) * this.shake);
      this.drawWorld(c);
      m.popMatrix();
      this.drawOverlay(c, mx, my);
      m.popMatrix();
      c.disableScissor();
      this.drawHeader(c, gx, gy, gw, mouseX, mouseY);
   }

   private void drawHeader(DrawContext c, int gx, int gy, int gw, int mouseX, int mouseY) {
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(gx, gy - 26);
      m.scale(1.4F, 1.4F);
      c.drawText(this.textRenderer, Text.literal("BEE DASH").formatted(Formatting.BOLD), 0, 0, 0xFFF4C430, true);
      m.popMatrix();
      int rx = gx + gw;
      // Sound on/off
      int sx = rx - 14, sy = gy - 24;
      this.muteBox = new int[]{sx - 3, sy - 3, 20, 18};
      boolean hov = GuiStyle.inRect(mouseX, mouseY, sx - 3, sy - 3, 20, 18);
      int sc = hov ? 0xFFFFFFFF : 0xFFB8C0D0;
      c.fill(sx, sy + 4, sx + 3, sy + 8, sc);
      c.fill(sx + 3, sy + 2, sx + 5, sy + 10, sc);
      c.fill(sx + 5, sy, sx + 6, sy + 12, sc);
      if (mute) {
         for (int i = 0; i < 5; i++) {
            c.fill(sx + 8 + i, sy + 4 + i, sx + 9 + i, sy + 5 + i, 0xFFFF5A5A);
            c.fill(sx + 12 - i, sy + 4 + i, sx + 13 - i, sy + 5 + i, 0xFFFF5A5A);
         }
      } else {
         c.fill(sx + 8, sy + 4, sx + 9, sy + 8, sc);
         c.fill(sx + 10, sy + 2, sx + 11, sy + 10, sc);
      }
      String bs = "Best " + best;
      int bx = sx - 12 - this.textRenderer.getWidth(bs);
      c.drawTextWithShadow(this.textRenderer, bs, bx, gy - 21, 0xFFB8C0D0);
      String cs = String.valueOf(coins);
      int cx = bx - 12 - this.textRenderer.getWidth(cs);
      c.drawTextWithShadow(this.textRenderer, cs, cx, gy - 21, 0xFFF4C430);
      m.pushMatrix();
      m.translate(cx - 14, gy - 24);
      m.scale(0.75F, 0.75F);
      c.drawItem(icon(6), 0, 0);
      m.popMatrix();
   }

   private void drawWorld(DrawContext c) {
      int top = GuiStyle.blend(SKY_TOP[this.skyFrom], SKY_TOP[this.skyTo], this.skyB);
      int bot = GuiStyle.blend(SKY_BOT[this.skyFrom], SKY_BOT[this.skyTo], this.skyB);
      c.fillGradient(0, 0, (int)W, (int)H, 0xFF000000 | top, 0xFF000000 | bot);
      boolean fading = this.skyB < 1.0F && this.skyFrom != this.skyTo;
      if (fading) this.drawScenery(c, this.skyFrom, 1.0F - this.skyB);
      this.drawScenery(c, this.skyTo, fading ? this.skyB : 1.0F);
      for (Particle p : this.ambient) this.drawParticle(c, p);
      for (Column col : this.columns) this.drawColumn(c, col);
      this.drawPollen(c);
      for (Hazard h : this.hazards) this.drawHazard(c, h);
      this.drawGround(c);
      for (Particle p : this.particles) this.drawParticle(c, p);
      this.drawBee(c);
      // The caves are dark: a vignette, and a little light around the bee
      float cave = (this.skyTo == 2 ? (fading ? this.skyB : 1.0F) : 0.0F) + (fading && this.skyFrom == 2 ? 1.0F - this.skyB : 0.0F);
      if (cave > 0.01F) {
         this.glow(c, BEE_X, this.beeY, 44.0F, argb(0xFFE8A0, 0.14F * cave));
         c.fillGradient(0, 0, (int)W, 40, argb(0x000000, 0.55F * cave), 0);
         c.fillGradient(0, (int)GROUND - 40, (int)W, (int)GROUND, 0, argb(0x000000, 0.35F * cave));
         for (int i = 0; i < 8; i++) {
            int a = argb(0x000000, (8 - i) * 0.05F * cave);
            c.fill(i * 4, 0, i * 4 + 4, (int)H, a);
            c.fill((int)W - i * 4 - 4, 0, (int)W - i * 4, (int)H, a);
         }
      }
      // Fireball warning on the right edge
      if (this.warnT >= 0.0F) {
         boolean on = (int)(this.t * 10.0F) % 2 == 0;
         int wy = Math.round(this.warnY);
         GuiStyle.roundedRect(c, (int)W - 22, wy - 9, 14, 18, 4, on ? 0xE0FF4020 : 0xA0802010);
         this.text(c, "!", W - 16.5F, wy - 4.0F, 0xFFFFFF, 1.0F, 1.0F, false);
      }
      for (Popup p : this.popups) this.textC(c, p.text, p.x, p.y, p.rgb, p.scale, Math.min(1.0F, p.life / 0.3F));
      if (this.powerT[P_RUSH] > 0.0F) {
         for (int i = 0; i < 10; i++) {
            float x = W - (this.t * 900.0F + i * 97.0F) % (W + 80.0F);
            int y = (int)(hash(i * 37 + (int)(this.t * 3.0F)) * H);
            c.fill((int)x, y, (int)x + 30, y + 1, 0x60FFFFFF);
         }
      }
      if (this.powerT[P_SLOW] > 0.0F) c.fill(0, 0, (int)W, (int)H, 0x2A3060FF);
      if (this.flash > 0.0F) c.fill(0, 0, (int)W, (int)H, argb(this.flashRgb, this.flash * 0.45F));
   }

   private void drawScenery(DrawContext c, int z, float a) {
      if (a <= 0.01F) return;
      switch (z) {
         case 0 -> this.meadow(c, a);
         case 1 -> this.forest(c, a);
         case 2 -> this.caves(c, a);
         case 3 -> this.nether(c, a);
         default -> this.end(c, a);
      }
   }

   private void meadow(DrawContext c, float a) {
      this.glow(c, 296.0F, 46.0F, 46.0F, argb(0xFFE890, 0.6F * a));
      c.fill(286, 36, 306, 56, argb(0xFFF4B0, a));
      c.fill(288, 38, 304, 54, argb(0xFFE070, a));
      // Far stepped mountains
      float off = this.scroll * 0.06F;
      int i0 = (int)Math.floor(off / 80.0F) - 1;
      for (int i = i0; i < i0 + 7; i++) {
         float cx = i * 80.0F - off + 40.0F;
         float h = 34.0F + hash(i * 7 + 1) * 46.0F;
         int rgb = GuiStyle.blend(0x7FA8D8, 0x5E86B8, hash(i * 3 + 5));
         for (int s = 0; s < 5; s++) {
            float hw = (5 - s) * 10.0F, y0 = 186.0F - h * (s + 1) / 5.0F, y1 = 186.0F - h * s / 5.0F;
            c.fill((int)(cx - hw), (int)y0, (int)(cx + hw), (int)y1, argb(s == 4 && h > 62.0F ? 0xF0F4FF : rgb, a));
         }
      }
      // Clouds
      off = this.scroll * 0.18F + this.t * 6.0F;
      i0 = (int)Math.floor(off / 110.0F) - 1;
      for (int i = i0; i < i0 + 6; i++) {
         float x = i * 110.0F - off + hash(i * 13) * 50.0F;
         float y = 18.0F + hash(i * 17 + 3) * 70.0F, w = 30.0F + hash(i * 5 + 9) * 34.0F;
         c.fill((int)x, (int)y, (int)(x + w), (int)y + 8, argb(0xFFFFFF, a));
         c.fill((int)(x + w * 0.2F), (int)y - 5, (int)(x + w * 0.7F), (int)y, argb(0xFFFFFF, a));
         c.fill((int)x + 2, (int)y + 8, (int)(x + w) - 2, (int)y + 10, argb(0xD8E8F8, a));
      }
      // Hills, some with a tree
      off = this.scroll * 0.4F;
      i0 = (int)Math.floor(off / 64.0F) - 1;
      for (int i = i0; i < i0 + 8; i++) {
         float x = i * 64.0F - off;
         float h = 18.0F + hash(i * 11 + 2) * 22.0F;
         int g = argb(GuiStyle.blend(0x5DAE3A, 0x4A9A30, hash(i * 19)), a);
         c.fill((int)x, (int)(GROUND - h), (int)x + 64, (int)GROUND, g);
         c.fill((int)x + 10, (int)(GROUND - h - 8.0F), (int)x + 54, (int)(GROUND - h), g);
         if (hash(i * 23 + 7) > 0.55F) {
            int tx = (int)x + 20 + (int)(hash(i * 29) * 20.0F);
            int ty = (int)(GROUND - h - 8.0F);
            c.fill(tx, ty - 10, tx + 3, ty, argb(0x6A4A2A, a));
            c.fill(tx - 6, ty - 22, tx + 9, ty - 10, argb(0x3E8A2A, a));
            c.fill(tx - 3, ty - 26, tx + 6, ty - 22, argb(0x3E8A2A, a));
         }
      }
   }

   private void forest(DrawContext c, float a) {
      // A big low sun through the trees
      this.glow(c, 250.0F, 150.0F, 110.0F, argb(0xFFA040, 0.45F * a));
      c.fill(238, 134, 262, 166, argb(0xFFD070, a));
      c.fill(234, 138, 266, 162, argb(0xFFD070, a));
      this.pines(c, 0.16F, 22.0F, 50.0F, 40.0F, 0xA85A40, a, 3);
      this.pines(c, 0.38F, 30.0F, 80.0F, 50.0F, 0x4A2A24, a, 7);
   }

   private void pines(DrawContext c, float par, float sp, float hMin, float hVar, int rgb, float a, int seed) {
      float off = this.scroll * par;
      int i0 = (int)Math.floor(off / sp) - 2;
      int n = (int)(W / sp) + 4;
      int col = argb(rgb, a);
      for (int i = i0; i < i0 + n; i++) {
         float cx = i * sp - off + hash(i * 31 + seed) * sp * 0.6F;
         float h = hMin + hash(i * 17 + seed * 3) * hVar;
         float w = h * 0.42F;
         c.fill((int)cx - 1, (int)GROUND - 8, (int)cx + 2, (int)GROUND, col);
         for (int k = 0; k < 5; k++) {
            float tw = w * (1.0F - k / 5.0F) * 0.5F + 1.5F;
            float y0 = GROUND - 6.0F - h * (k + 1) / 5.0F, y1 = y0 + h / 5.0F + 3.0F;
            c.fill((int)(cx - tw), (int)y0, (int)(cx + tw) + 1, (int)y1, col);
         }
      }
   }

   private void caves(DrawContext c, float a) {
      // Rock pillars far back
      float off = this.scroll * 0.15F;
      int i0 = (int)Math.floor(off / 70.0F) - 1;
      for (int i = i0; i < i0 + 7; i++) {
         float x = i * 70.0F - off + hash(i * 3 + 11) * 30.0F;
         float w = 14.0F + hash(i * 7 + 13) * 22.0F;
         c.fill((int)x, 0, (int)(x + w), (int)GROUND, argb(0x161922, a));
         c.fill((int)x + 2, 0, (int)x + 4, (int)GROUND, argb(0x1E2230, a));
      }
      // Ores glinting in the back wall
      off = this.scroll * 0.32F;
      int cell = 16;
      i0 = (int)Math.floor(off / cell);
      for (int i = i0; i < i0 + (int)(W / cell) + 2; i++) {
         float x = i * cell - off;
         for (int r = 1; r < 13; r++) {
            if (hash(i * 131 + r * 7919) > 0.07F) continue;
            float o = hash(i * 37 + r * 101);
            int type = o < 0.45F ? 0 : o < 0.7F ? 1 : o < 0.85F ? 2 : o < 0.97F ? 3 : 4;
            c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, sprite(ORES[type]), Math.round(x), r * cell, cell, cell, argb(0x707070, a));
         }
      }
      // Torches on the wall
      i0 = (int)Math.floor(off / 120.0F) - 1;
      for (int i = i0; i < i0 + 5; i++) {
         float x = i * 120.0F - off + hash(i * 41 + 3) * 60.0F;
         float y = 110.0F + hash(i * 43 + 5) * 60.0F;
         float fl = 0.85F + 0.15F * MathHelper.sin(this.t * 9.0F + i * 2.1F);
         this.glow(c, x + 8.0F, y + 6.0F, 46.0F, argb(0xFF9A40, 0.38F * fl * a));
         c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, sprite(Blocks.TORCH), Math.round(x), Math.round(y), 16, 16, argb(0xFFFFFF, a));
      }
   }

   private void nether(DrawContext c, float a) {
      // Distant basalt spires from the roof and floor
      float off = this.scroll * 0.12F;
      int i0 = (int)Math.floor(off / 54.0F) - 1;
      for (int i = i0; i < i0 + 9; i++) {
         float x = i * 54.0F - off;
         float h1 = 30.0F + hash(i * 5 + 1) * 70.0F, h2 = 40.0F + hash(i * 9 + 4) * 80.0F;
         float w = 16.0F + hash(i * 13 + 2) * 18.0F;
         c.fill((int)x, 0, (int)(x + w), (int)h1, argb(0x2A0C0A, a));
         c.fill((int)(x + w * 0.25F), (int)h1, (int)(x + w * 0.75F), (int)h1 + 10, argb(0x2A0C0A, a));
         c.fill((int)x + 8, (int)(GROUND - h2), (int)(x + 8.0F + w), (int)GROUND, argb(0x3A1210, a));
      }
      // Lava falls
      off = this.scroll * 0.28F;
      i0 = (int)Math.floor(off / 150.0F) - 1;
      for (int i = i0; i < i0 + 4; i++) {
         float x = i * 150.0F - off + hash(i * 59 + 1) * 80.0F;
         int w = 8 + (int)(hash(i * 61) * 8.0F);
         this.glow(c, x + w / 2.0F, GROUND - 10.0F, 40.0F, argb(0xFF6020, 0.4F * a));
         c.fill((int)x, 0, (int)x + w, (int)GROUND, argb(0xE85A18, a));
         c.fill((int)x + 1, 0, (int)x + w - 1, (int)GROUND, argb(0xFF8A2A, a));
         for (int k = 0; k < 8; k++) {
            float yy = (this.t * 70.0F + k * 31.0F + i * 17) % (GROUND + 20.0F) - 20.0F;
            c.fill((int)x + 2, (int)yy, (int)x + w - 2, (int)yy + 6, argb(0xFFD060, 0.8F * a));
         }
      }
   }

   private void end(DrawContext c, float a) {
      for (float[] st : this.stars) {
         float x = ((st[0] - this.scroll * 0.02F) % W + W) % W;
         float tw = 0.5F + 0.5F * MathHelper.sin(this.t * 2.0F + st[2] * 10.0F);
         c.fill((int)x, (int)st[1], (int)x + 1, (int)st[1] + 1, argb(0xFFFFFF, tw * a));
      }
      // Floating islands
      float off = this.scroll * 0.14F;
      int i0 = (int)Math.floor(off / 140.0F) - 1;
      for (int i = i0; i < i0 + 5; i++) {
         float x = i * 140.0F - off + hash(i * 71 + 2) * 50.0F;
         float y = 50.0F + hash(i * 73 + 9) * 90.0F + MathHelper.sin(this.t * 0.8F + i) * 3.0F;
         float w = 34.0F + hash(i * 79 + 4) * 40.0F;
         c.fill((int)x, (int)y, (int)(x + w), (int)y + 4, argb(0xE8E8B0, a));
         c.fill((int)x + 2, (int)y + 4, (int)(x + w) - 2, (int)y + 9, argb(0xC8C890, a));
         c.fill((int)(x + w * 0.2F), (int)y + 9, (int)(x + w * 0.8F), (int)y + 14, argb(0x9A90A8, a));
         c.fill((int)(x + w * 0.38F), (int)y + 14, (int)(x + w * 0.62F), (int)y + 19, argb(0x6A5A88, a));
         if (hash(i * 83) > 0.4F) {
            int px = (int)(x + w * 0.6F);
            c.fill(px, (int)y - 10, px + 2, (int)y, argb(0x8A5A8A, a));
            c.fill(px - 3, (int)y - 7, px + 5, (int)y - 5, argb(0x8A5A8A, a));
            c.fill(px - 1, (int)y - 13, px + 3, (int)y - 10, argb(0xD8B8E0, a));
         }
      }
      // Chorus plants growing from the ground
      off = this.scroll * 0.42F;
      i0 = (int)Math.floor(off / 90.0F) - 1;
      for (int i = i0; i < i0 + 6; i++) {
         float x = i * 90.0F - off + hash(i * 89 + 1) * 40.0F;
         float h = 30.0F + hash(i * 97 + 3) * 40.0F;
         int col = argb(0x6A3A6A, a), fl = argb(0xC8A0D8, a);
         int b1 = (int)(GROUND - h * 0.6F), b2 = (int)(GROUND - h * 0.4F), tp = (int)(GROUND - h);
         c.fill((int)x, tp, (int)x + 4, (int)GROUND, col);
         c.fill((int)x - 8, b1, (int)x, b1 + 4, col);
         c.fill((int)x - 8, b1 - 10, (int)x - 4, b1, col);
         c.fill((int)x + 4, b2, (int)x + 12, b2 + 4, col);
         c.fill((int)x + 8, b2 - 8, (int)x + 12, b2, col);
         c.fill((int)x - 1, tp - 5, (int)x + 5, tp, fl);
         c.fill((int)x - 9, b1 - 15, (int)x - 3, b1 - 10, fl);
         c.fill((int)x + 7, b2 - 13, (int)x + 13, b2 - 8, fl);
      }
   }

   private void drawColumn(DrawContext c, Column col) {
      if (col.x > W + 4.0F || col.x < -CW - 4.0F) return;
      float gy = this.gapY(col);
      int top = Math.round(gy - col.gap / 2.0F), bot = Math.round(gy + col.gap / 2.0F);
      int x = Math.round(col.x), bs = (int)CW;
      if (!col.smashed) {
         Sprite s = sprite(ZONE_BLOCKS[col.zone][col.block]);
         for (int y = top - bs; y > -bs; y -= bs) c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, y, bs, bs);
         for (int y = bot; y < GROUND; y += bs) c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, y, bs, bs);
         // A lit left edge and a shaded right edge give the columns some depth
         c.fill(x, 0, x + 3, top, 0x30FFFFFF);
         c.fill(x + bs - 4, 0, x + bs, top, 0x50000000);
         c.fill(x, bot, x + 3, (int)GROUND, 0x30FFFFFF);
         c.fill(x + bs - 4, bot, x + bs, (int)GROUND, 0x50000000);
         c.fill(x - 2, top - 4, x + bs + 2, top, 0x90000000);
         c.fill(x - 2, top - 4, x + bs + 2, top - 3, 0x40FFFFFF);
         c.fill(x - 2, bot, x + bs + 2, bot + 4, 0x90000000);
         c.fill(x - 2, bot, x + bs + 2, bot + 1, 0x40FFFFFF);
         if (col.amp > 0.0F) {
            Sprite piston = sprite(Blocks.PISTON);
            c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, piston, x, top - bs, bs, bs);
            c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, piston, x, bot, bs, bs);
         }
         if (col.blink && !col.blinked) {
            // Where it is about to blink to: a pulsing dashed outline
            float pulse = 0.5F + 0.5F * MathHelper.sin(this.t * 10.0F);
            int pc = argb(0xD070FF, 0.5F + 0.4F * pulse);
            int nt = Math.round(col.blinkTo - col.gap / 2.0F), nb = Math.round(col.blinkTo + col.gap / 2.0F);
            for (int dx = 0; dx < bs; dx += 6) {
               c.fill(x + dx, nt - 2, x + dx + 3, nt, pc);
               c.fill(x + dx, nb, x + dx + 3, nb + 2, pc);
            }
            for (int dy = 0; dy < 14; dy += 5) {
               c.fill(x, nt - 4 - dy - 3, x + 2, nt - 4 - dy, pc);
               c.fill(x + bs - 2, nt - 4 - dy - 3, x + bs, nt - 4 - dy, pc);
               c.fill(x, nb + 4 + dy, x + 2, nb + 7 + dy, pc);
               c.fill(x + bs - 2, nb + 4 + dy, x + bs, nb + 7 + dy, pc);
            }
            c.fill(x, 0, x + bs, (int)GROUND, argb(0xA040FF, 0.12F * pulse));
         }
      }
      float cx = col.x + CW / 2.0F;
      float bob = MathHelper.sin(this.t * 4.0F + col.idx) * 2.0F;
      if (col.flower >= 0 && !col.flowerTaken) {
         this.glow(c, cx, gy + bob, 13.0F, argb(ZONE_ACCENT[col.zone], 0.35F));
         c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, sprite(ZONE_FLOWERS[col.zone][col.flower]), Math.round(cx - 8.0F), Math.round(gy - 8.0F + bob), 16, 16);
      }
      if (col.power >= 0 && !col.powerTaken) {
         float pulse = 0.75F + 0.25F * MathHelper.sin(this.t * 6.0F);
         this.glow(c, cx, gy + bob, 18.0F, argb(POWER_RGB[col.power], 0.6F * pulse));
         GuiStyle.roundedOutline(c, Math.round(cx - 11.0F), Math.round(gy - 11.0F + bob), 22, 22, 6, argb(POWER_RGB[col.power], 0.9F));
         c.drawItem(icon(col.power), Math.round(cx - 8.0F), Math.round(gy - 8.0F + bob));
      }
   }

   private void drawPollen(DrawContext c) {
      for (Pollen pl : this.pollen) {
         if (pl.taken) continue;
         float a = pl.missed ? 0.35F : 1.0F;
         int x = Math.round(pl.x), y = Math.round(pl.y + MathHelper.sin(this.t * 5.0F + pl.x * 0.05F) * 1.5F);
         this.glow(c, x, y, 7.0F, argb(0xFFD040, 0.45F * a));
         c.fill(x - 2, y - 1, x + 2, y + 2, argb(0xFFC820, a));
         c.fill(x - 1, y - 2, x + 1, y + 3, argb(0xFFC820, a));
         c.fill(x - 1, y - 1, x, y, argb(0xFFF8C0, a));
      }
   }

   private void drawHazard(DrawContext c, Hazard h) {
      if (h.dead) return;
      if (h.type == 0) {
         String[] g = (int)(this.t * 10.0F + h.phase) % 2 == 0 ? BAT_UP : BAT_DOWN;
         var m = c.getMatrices();
         m.pushMatrix();
         m.translate(h.x, h.y);
         m.scale(1.8F, 1.8F);
         for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
               char ch = g[r].charAt(k);
               if (ch == '.') continue;
               int rgb = ch == 'e' ? 0xFF3030 : ch == 'w' ? 0x3A3048 : 0x2A2234;
               c.fill(k - 4, r - 2, k - 3, r - 1, 0xFF000000 | rgb);
            }
         }
         m.popMatrix();
      } else {
         float fl = 0.8F + 0.2F * MathHelper.sin(this.t * 20.0F);
         this.glow(c, h.x, h.y, 16.0F, argb(0xFF7020, 0.65F * fl));
         int x = Math.round(h.x), y = Math.round(h.y);
         c.fill(x - 4, y - 4, x + 4, y + 4, 0xFFE0501A);
         c.fill(x - 3, y - 3, x + 3, y + 3, 0xFFFF9A30);
         c.fill(x - 2, y - 2, x + 1, y + 1, 0xFFFFE8A0);
      }
   }

   private void drawGround(DrawContext c) {
      int gs = 26, g = (int)GROUND;
      float off = this.scroll % gs;
      int base = (int)Math.floor(this.scroll / gs);
      for (int i = 0; i * gs - off < W; i++) {
         int x = Math.round(i * gs - off);
         int z = this.zoneAt(x + gs / 2.0F);
         int tile = base + i;
         Sprite s = sprite(GROUND_BLOCKS[z]);
         switch (z) {
            case 0 -> {
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, g, gs, gs);
               c.fill(x, g, x + gs, g + 6, 0xFF5DAE3A);
               c.fill(x, g, x + gs, g + 2, 0xFF7CCB4E);
               for (int k = 0; k < 4; k++) {
                  int bx = x + (int)(hash(tile * 7 + k) * (gs - 2));
                  c.fill(bx, g + 6, bx + 2, g + 8 + (int)(hash(tile * 5 + k) * 3.0F), 0xFF5DAE3A);
                  if (hash(tile * 3 + k) > 0.5F) c.fill(bx, g - 2, bx + 1, g, 0xFF7CCB4E);
               }
            }
            case 1 -> {
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, g, gs, gs);
               c.fill(x, g, x + gs, g + 5, 0xFF4E7A2E);
               c.fill(x, g, x + gs, g + 1, 0xFF6A9A3A);
            }
            case 2 -> {
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, g, gs, gs, 0xFFB8B8B8);
               // The cave roof, with stalactites
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, -10, gs, gs, 0xFF909090);
               c.fill(x, 14, x + gs, 16, 0x60000000);
               float hs = hash(tile * 13 + 5);
               if (hs > 0.35F) {
                  int sx = x + 4 + (int)(hash(tile * 17) * (gs - 10));
                  int len = 5 + (int)(hs * 14.0F);
                  for (int k = 0; k < len; k++) {
                     int hw = Math.round(3.0F * (1.0F - k / (float)len));
                     c.fill(sx - hw, 16 + k, sx + hw + 1, 17 + k, k > len - 3 ? 0xFF6A5448 : 0xFF8A7262);
                  }
               }
            }
            case 3 -> {
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, g, gs, gs);
               c.fillGradient(x, g - 12, x + gs, g, 0x00FF6020, 0x70FF6020);
            }
            default -> {
               c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, g, gs, gs);
               c.fill(x, g, x + gs, g + 1, 0x60FFFFFF);
            }
         }
      }
      c.fill(0, g - 1, (int)W, g, 0x30000000);
   }

   private void drawBee(DrawContext c) {
      float k = this.powerT[P_TINY] > 0.0F ? 0.6F : 1.0F;
      float rot = this.state == OVER ? this.deathRot : this.state == READY ? 0.0F : MathHelper.clamp(this.vy / 400.0F, -0.5F, 1.1F);
      float a = this.grace > 0.0F && (int)(this.t * 16.0F) % 2 == 0 ? 0.35F : 1.0F;
      int bx = (int)BEE_X, by = Math.round(this.beeY);
      if (this.powerT[P_RUSH] > 0.0F) {
         this.glow(c, BEE_X - 8.0F, this.beeY, 28.0F, argb(0xFF8A30, 0.55F));
         for (int i = 0; i < 6; i++) {
            int fx = bx - 12 - i * 7;
            c.fill(fx, by - 3 + i / 2, fx + 7, by + 3 - i / 2, argb(GuiStyle.blend(0xFFE060, 0xFF4010, i / 6.0F), 0.8F - i * 0.12F));
         }
      }
      if (this.shield) {
         float pulse = 0.8F + 0.2F * MathHelper.sin(this.t * 6.0F);
         this.glow(c, BEE_X, this.beeY, 20.0F * k + 4.0F, argb(0xF0A020, 0.7F * pulse));
         for (int i = 0; i < 12; i++) {
            double ang = i * Math.PI / 6.0 + this.t;
            int dx = (int)(Math.cos(ang) * 14.0 * k), dy = (int)(Math.sin(ang) * 14.0 * k);
            c.fill(bx + dx - 1, by + dy - 1, bx + dx + 1, by + dy + 1, argb(0xFFD060, 0.85F));
         }
      }
      if (this.powerT[P_MAGNET] > 0.0F) {
         float rr = 70.0F * (0.92F + 0.08F * MathHelper.sin(this.t * 5.0F));
         for (int i = 0; i < 28; i++) {
            double ang = i * Math.PI * 2.0 / 28.0 + this.t * 0.6;
            int dx = (int)(Math.cos(ang) * rr), dy = (int)(Math.sin(ang) * rr);
            c.fill(bx + dx, by + dy, bx + dx + 2, by + dy + 2, argb(i % 2 == 0 ? 0xE85050 : 0x5080E8, 0.45F));
         }
      }
      boolean wingUp = this.flapT < 0.1F || (int)(this.t * 20.0F) % 2 == 0;
      drawBeeSprite(c, BEE_X, this.beeY, 2.0F * k, skin, this.t, wingUp, a, rot);
   }

   /** Draws a bee in one of the skins, centred on x, y, each pixel px across. Used by the game, the Hive and the Arcade card. */
   public static void drawBeeSprite(DrawContext c, float x, float y, float px, int skinId, float t, boolean wingUp, float alpha, float rot) {
      int s = skinId < 0 || skinId >= SKIN_NAMES.length ? 0 : skinId;
      if (s == 4) alpha *= 0.68F;
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      if (rot != 0.0F) m.rotate(rot);
      m.scale(px, px);
      int body = SKIN_BODY[s], stripe = SKIN_STRIPE[s], eye = SKIN_EYE[s];
      for (int r = 0; r < BEE.length; r++) {
         String row = BEE[r];
         for (int k = 0; k < row.length(); k++) {
            char ch = row.charAt(k);
            if (ch == '.' || ch == 'w' && (r == 0) != wingUp || ch == 's' && s == 4) continue;
            float a = alpha;
            int rgb;
            switch (ch) {
               case 'y' -> rgb = s == 8 ? MathHelper.hsvToRgb(((k / 11.0F + t * 0.35F) % 1.0F + 1.0F) % 1.0F, 0.5F, 1.0F) : body;
               case 'b', 's', 't' -> rgb = stripe;
               case 'k' -> rgb = eye;
               case 'e' -> rgb = GuiStyle.blend(body, 0x000000, 0.45F);
               default -> {
                  rgb = SKIN_WING[s];
                  a *= 0.8F;
               }
            }
            int x0 = k - 5, y0 = r - 4;
            c.fill(x0, y0, x0 + 1, y0 + 1, argb(rgb, a));
         }
      }
      switch (s) {
         case 1 -> {
            int fz = argb(0xFFD890, alpha);
            c.fill(-3, -3, -2, -2, fz);
            c.fill(0, -3, 1, -2, fz);
            c.fill(3, -3, 4, -2, fz);
            c.fill(-4, 2, -3, 3, fz);
            c.fill(0, 2, 1, 3, fz);
         }
         case 3 -> {
            c.fill(4, -4, 5, -1, argb(0x707880, alpha));
            c.fill(4, -5, 5, -4, argb((int)(t * 2.0F) % 2 == 0 ? 0xFF3030 : 0x601010, alpha));
         }
         case 4 -> {
            for (int k = -4; k <= 3; k++) if (((k + (int)(t * 8.0F)) & 1) == 0) c.fill(k, 2, k + 1, 3, argb(body, alpha * 0.8F));
         }
         case 6 -> {
            for (int i = 0; i < 2; i++) {
               double ang = t * 4.0 + i * Math.PI;
               int dx = (int)Math.round(Math.cos(ang) * 7.0), dy = (int)Math.round(Math.sin(ang) * 5.0);
               c.fill(dx, dy, dx + 1, dy + 1, argb(0xE080FF, alpha * 0.7F));
            }
         }
         case 7 -> {
            int gold = argb(0xFFE878, alpha);
            c.fill(3, -2, 6, -1, gold);
            c.fill(3, -3, 4, -2, gold);
            c.fill(5, -3, 6, -2, gold);
            c.fill(4, -2, 5, -1, argb(0xE03030, alpha));
         }
         default -> {
         }
      }
      m.popMatrix();
   }

   /** A small live scene for the Arcade card: the zones you have reached take turns, and your bee threads the gaps. */
   public static void drawPreview(DrawContext c, int x, int y, int w, int h, float time, float alpha) {
      ensureLoaded();
      int reached = Math.min(4, furthest);
      int z = (int)(time / 4.0F) % (reached + 1);
      int a8 = MathHelper.clamp((int)(alpha * 255.0F), 0, 255) << 24;
      c.enableScissor(x, y, x + w, y + h);
      c.fillGradient(x, y, x + w, y + h, a8 | SKY_TOP[z], a8 | SKY_BOT[z]);
      int bs = 22, gap = 56, spacing = 110, gy = y + h - 18;
      float scroll = time * 45.0F;
      Sprite gnd = sprite(GROUND_BLOCKS[z]), blk = sprite(ZONE_BLOCKS[z][0]);
      for (int gx = x - (int)(scroll % bs); gx < x + w; gx += bs) c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, gnd, gx, gy, bs, bs, a8 | 0xFFFFFF);
      if (z == 0) c.fill(x, gy, x + w, gy + 4, a8 | 0x5DAE3A);
      // Columns: number n sits at x + w + 20 - (scroll - n * spacing)
      int range = Math.max(10, h - gap - 50);
      int first = (int)Math.floor((scroll - w - 40) / spacing), last = (int)Math.floor(scroll / spacing) + 1;
      for (int n = first; n <= last; n++) {
         int cx = Math.round(x + w + 20 - (scroll - n * spacing));
         int top = y + 20 + (int)(hash(n * 7 + 3) * range);
         for (int yy = top - bs; yy > y - bs; yy -= bs) c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, blk, cx, yy, bs, bs, a8 | 0xFFFFFF);
         for (int yy = top + gap; yy < gy; yy += bs) c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, blk, cx, yy, bs, bs, a8 | 0xFFFFFF);
      }
      // The bee eases from one gap to the next
      float bx = x + w * 0.32F;
      float u = (scroll - (x + w + 20 + bs / 2.0F - bx)) / spacing;
      int n0 = (int)Math.floor(u);
      float fr = u - n0, sm = fr * fr * (3.0F - 2.0F * fr);
      float g0 = y + 20 + hash(n0 * 7 + 3) * range + gap / 2.0F, g1 = y + 20 + hash((n0 + 1) * 7 + 3) * range + gap / 2.0F;
      float by = g0 + (g1 - g0) * sm + MathHelper.sin(time * 6.0F) * 2.0F;
      drawBeeSprite(c, bx, by, 3.0F, skin, time, (int)(time * 14.0F) % 2 == 0, alpha, MathHelper.clamp((g1 - g0) * 0.006F, -0.4F, 0.4F) * MathHelper.sin(fr * MathHelper.PI));
      c.drawText(MinecraftClient.getInstance().textRenderer, ZONE_NAMES[z], x + 5, gy + 6, a8 | 0xFFFFFF, true);
      c.disableScissor();
   }

   private void drawParticle(DrawContext c, Particle p) {
      float a = Math.min(1.0F, p.life / Math.max(0.01F, p.max) * 2.0F);
      if (p.max > 1.5F) a *= Math.min(1.0F, (p.max - p.life) * 2.0F);
      if (p.kind == 1) a *= 0.5F + 0.5F * MathHelper.sin(this.t * 3.0F + p.phase);
      if (p.sprite != null) {
         int sz = Math.max(1, Math.round(p.size));
         c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, p.sprite, Math.round(p.x - sz / 2.0F), Math.round(p.y - sz / 2.0F), sz, sz, argb(0xFFFFFF, a));
         return;
      }
      if (p.glow || p.kind == 1 || p.kind == 4) this.glow(c, p.x, p.y, p.size * 3.0F + 2.0F, argb(p.rgb, 0.45F * a));
      int s = Math.max(1, Math.round(p.size));
      int x = Math.round(p.x - s / 2.0F), y = Math.round(p.y - s / 2.0F);
      c.fill(x, y, x + s, y + s, argb(p.rgb, a));
   }

   private void glow(DrawContext c, float cx, float cy, float r, int argb) {
      int ir = Math.max(1, Math.round(r));
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), Math.round(cx) - ir, Math.round(cy) - ir, 0, 0, ir * 2, ir * 2, 64, 64, 64, 64, argb);
   }

   // ---- overlays (world units) ----

   private void drawOverlay(DrawContext c, float mx, float my) {
      switch (this.state) {
         case MENU -> this.drawMenu(c, mx, my);
         case HIVE -> this.drawHive(c, mx, my);
         case STATS -> this.drawStats(c, mx, my);
         case READY -> {
            this.drawHud(c, mx, my);
            this.drawReady(c);
         }
         case PLAYING -> {
            this.drawHud(c, mx, my);
            this.drawBanner(c);
            this.drawToast(c);
         }
         case PAUSED -> {
            this.drawHud(c, mx, my);
            this.drawPaused(c, mx, my);
         }
         default -> {
            this.drawHud(c, mx, my);
            if (this.deathT > 0.8F) this.drawOver(c, mx, my);
         }
      }
   }

   private void text(DrawContext c, String s, float x, float y, int rgb, float k, float a, boolean shadow) {
      if (a <= 0.02F) return;
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      m.scale(k, k);
      c.drawText(this.textRenderer, s, 0, 0, argb(rgb, a), shadow);
      m.popMatrix();
   }

   private void textC(DrawContext c, String s, float cx, float y, int rgb, float k, float a) {
      this.text(c, s, cx - this.textRenderer.getWidth(s) * k / 2.0F, y, rgb, k, a, true);
   }

   private void textR(DrawContext c, String s, float rx, float y, int rgb, float k, float a) {
      this.text(c, s, rx - this.textRenderer.getWidth(s) * k, y, rgb, k, a, true);
   }

   private void bigText(DrawContext c, String s, float cx, float y, float k, int rgb, float a) {
      if (a <= 0.02F) return;
      Text tx = Text.literal(s).formatted(Formatting.BOLD);
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(cx, y);
      m.scale(k, k);
      c.drawText(this.textRenderer, tx, -this.textRenderer.getWidth(tx) / 2, 0, argb(rgb, a), true);
      m.popMatrix();
   }

   private void coinsAt(DrawContext c, float x, float y, int n, int rgb) {
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      m.scale(0.75F, 0.75F);
      c.drawItem(icon(6), 0, 0);
      m.popMatrix();
      this.text(c, String.valueOf(n), x + 14.0F, y + 3.0F, rgb, 1.0F, 1.0F, true);
   }

   private void panel(DrawContext c, int x, int y, int w, int h) {
      GuiStyle.roundedRect(c, x, y, w, h, 10, 0xE8101420);
      GuiStyle.roundedOutline(c, x, y, w, h, 10, 0xC0F4C430);
   }

   private void button(DrawContext c, float mx, float my, int x, int y, int w, int h, String label, boolean main, Runnable action) {
      boolean hov = in(mx, my, x, y, w, h);
      if (main) {
         GuiStyle.roundedRect(c, x, y, w, h, 6, 0xFF000000 | (hov ? GuiStyle.blend(0xF4C430, 0xFFFFFF, 0.2F) : 0xF4C430));
         this.text(c, label, x + w / 2.0F - this.textRenderer.getWidth(label) / 2.0F, y + (h - 8) / 2.0F, 0x1A1206, 1.0F, 1.0F, false);
      } else {
         GuiStyle.roundedRect(c, x, y, w, h, 6, hov ? 0xF02A3348 : 0xE01A2030);
         GuiStyle.roundedOutline(c, x, y, w, h, 6, hov ? 0xFFF4C430 : 0x40FFFFFF);
         this.text(c, label, x + w / 2.0F - this.textRenderer.getWidth(label) / 2.0F, y + (h - 8) / 2.0F, 0xFFFFFF, 1.0F, 1.0F, true);
      }
      this.hits.add(new Object[]{x, y, w, h, action});
   }

   private void drawHud(DrawContext c, float mx, float my) {
      if (this.state != READY) {
         String s = String.valueOf(this.score);
         this.bigText(c, s, W / 2.0F, 8.0F, 2.2F, 0xFFFFFF, 1.0F);
         int m = this.mult();
         boolean dbl = this.powerT[P_DOUBLE] > 0.0F;
         if (m > 1 || dbl) {
            float sw = this.textRenderer.getWidth(Text.literal(s).formatted(Formatting.BOLD)) * 2.2F;
            String b = "x" + m * (dbl ? 2 : 1);
            int bx = Math.round(W / 2.0F + sw / 2.0F + 6.0F), bw = this.textRenderer.getWidth(b) + 8;
            GuiStyle.roundedRect(c, bx, 11, bw, 12, 4, 0xFF000000 | (dbl ? 0x7CFF6A : MULT_RGB[m]));
            this.text(c, b, bx + 4.0F, 13.0F, 0x101420, 1.0F, 1.0F, false);
         }
         if (this.chain > 0) {
            float fr = m >= 5 ? 1.0F : this.chain % 12 / 12.0F;
            int bx = (int)(W / 2.0F) - 35;
            c.fill(bx, 30, bx + 70, 33, 0x60000000);
            c.fill(bx, 30, bx + Math.round(70.0F * fr), 33, 0xFF000000 | MULT_RGB[Math.min(5, m + (m >= 5 ? 0 : 1))]);
            this.textC(c, "chain " + this.chain, W / 2.0F, 35.0F, 0xD0D8E8, 0.6F, 1.0F);
         }
      }
      this.coinsAt(c, 6.0F, 6.0F, this.runCoins, 0xF4C430);
      // Power-ups in use
      int px = (int)W - 24;
      if (this.shield) {
         this.powerIcon(c, P_SHIELD, px, 6, 1.0F);
         px -= 22;
      }
      for (int p = 1; p < 6; p++) {
         if (this.powerT[p] > 0.0F) {
            this.powerIcon(c, p, px, 6, this.powerT[p] / POWER_TIME[p]);
            px -= 22;
         }
      }
      // Zone strip on the ground
      String zn = ZONE_NAMES[this.zone] + (this.loopNow > 0 ? "  L" + (this.loopNow + 1) : "");
      int stripW = 56 + Math.round(this.textRenderer.getWidth(zn) * 0.75F) + 6;
      GuiStyle.roundedRect(c, 4, (int)GROUND + 5, stripW, 16, 5, 0xA0000000);
      for (int i = 0; i < 5; i++) {
         int zx = 9 + i * 9, zy = (int)GROUND + 10;
         boolean cur = i == this.zone, past = i < this.zone;
         if (cur) c.fill(zx - 1, zy - 1, zx + 7, zy + 7, 0xFFFFFFFF);
         c.fill(zx, zy, zx + 6, zy + 6, cur ? 0xFF000000 | ZONE_ACCENT[i] : past ? argb(ZONE_ACCENT[i], 0.6F) : 0x40FFFFFF);
      }
      this.text(c, zn, 56.0F, GROUND + 10.0F, 0xFFFFFF, 0.75F, 1.0F, true);
      if (this.state == PLAYING && !this.demo) {
         int bx = (int)W - 20, by = (int)GROUND + 5;
         boolean hov = in(mx, my, bx, by, 15, 15);
         GuiStyle.roundedRect(c, bx, by, 15, 15, 4, hov ? 0xE0303A50 : 0xA0000000);
         c.fill(bx + 4, by + 4, bx + 6, by + 11, 0xFFFFFFFF);
         c.fill(bx + 9, by + 4, bx + 11, by + 11, 0xFFFFFFFF);
         this.hits.add(new Object[]{bx, by, 15, 15, (Runnable)this::pause});
      }
   }

   private void powerIcon(DrawContext c, int p, int x, int y, float frac) {
      boolean blink = frac < 0.25F && (int)(this.t * 8.0F) % 2 == 0;
      GuiStyle.roundedRect(c, x, y, 18, 18, 5, 0xB0000000);
      GuiStyle.roundedOutline(c, x, y, 18, 18, 5, argb(POWER_RGB[p], blink ? 0.4F : 1.0F));
      c.drawItem(icon(p), x + 1, y + 1);
      c.fill(x, y + 20, x + 18, y + 22, 0x80000000);
      c.fill(x, y + 20, x + Math.round(18.0F * MathHelper.clamp(frac, 0.0F, 1.0F)), y + 22, 0xFF000000 | POWER_RGB[p]);
   }

   private void drawBanner(DrawContext c) {
      if (this.bannerT > 2.4F) return;
      float a = Math.min(1.0F, this.bannerT / 0.25F) * Math.min(1.0F, (2.4F - this.bannerT) / 0.5F);
      float slide = (1.0F - Math.min(1.0F, this.bannerT / 0.25F)) * 8.0F;
      this.textC(c, this.bannerTitle, W / 2.0F, 64.0F + slide, this.bannerRgb, 0.9F, a);
      this.bigText(c, this.bannerSub, W / 2.0F, 76.0F + slide, 1.8F, 0xFFFFFF, a);
      int lw = Math.round(this.textRenderer.getWidth(this.bannerSub) * 0.9F) + 10;
      c.fill((int)(W / 2.0F) - lw, Math.round(96.0F + slide), (int)(W / 2.0F) + lw, Math.round(97.0F + slide), argb(this.bannerRgb, 0.8F * a));
   }

   private void drawToast(DrawContext c) {
      if (this.toasts.isEmpty()) return;
      Toast q = this.toasts.get(0);
      float in = Math.min(1.0F, q.life / 0.25F);
      float a = in * Math.min(1.0F, (2.8F - q.life) / 0.4F);
      if (a <= 0.02F) return;
      int w = 200, x = (int)(W / 2.0F) - w / 2, y = Math.round(42.0F - (1.0F - in) * 14.0F);
      GuiStyle.roundedRect(c, x, y, w, 26, 7, argb(0x101420, 0.92F * a));
      GuiStyle.roundedOutline(c, x, y, w, 26, 7, argb(0xF4C430, a));
      this.text(c, q.title, x + 8.0F, y + 4.0F, 0xF4C430, 0.8F, a, true);
      this.text(c, q.sub, x + 8.0F, y + 15.0F, 0xFFFFFF, 0.65F, a, true);
      this.textR(c, "+" + q.reward, x + w - 8.0F, y + 9.0F, 0xF4C430, 1.0F, a);
   }

   private void drawMenu(DrawContext c, float mx, float my) {
      c.fill(0, 0, (int)W, (int)H, 0x70000000);
      float bob = MathHelper.sin(this.t * 2.2F) * 3.0F;
      this.bigText(c, "BEE DASH", 92.0F, 18.0F, 2.8F, 0xF4C430, 1.0F);
      this.textC(c, "A one-button flyer through five zones", 92.0F, 46.0F, 0xC8D0E0, 0.7F, 1.0F);
      drawBeeSprite(c, 186.0F, 30.0F + bob, 3.2F, skin, this.t, (int)(this.t * 14.0F) % 2 == 0, 1.0F, -0.12F);
      this.button(c, mx, my, 32, 62, 120, 20, "Play", true, this::startRun);
      this.button(c, mx, my, 32, 88, 120, 20, "Hive", false, () -> this.state = HIVE);
      this.button(c, mx, my, 32, 114, 120, 20, "Stats", false, () -> this.state = STATS);
      this.button(c, mx, my, 32, 140, 120, 20, "Back", false, this::close);
      // Missions
      this.panel(c, 176, 58, 170, 130);
      this.text(c, "MISSIONS", 186.0F, 66.0F, 0xF4C430, 0.9F, 1.0F, true);
      for (int i = 0; i < 3; i++) {
         int[] m = MISSIONS[i];
         float y = 82.0F + i * 34.0F;
         this.text(c, missionText(i), 186.0F, y, 0xFFFFFF, 0.72F, 1.0F, true);
         float fr = Math.min(1.0F, m[2] / (float)m[1]);
         c.fill(186, (int)y + 11, 290, (int)y + 15, 0x50000000);
         c.fill(186, (int)y + 11, 186 + Math.round(104.0F * fr), (int)y + 15, 0xFF7ED957);
         this.text(c, Math.min(m[2], m[1]) + "/" + m[1], 295.0F, y + 10.0F, 0xB8C0D0, 0.65F, 1.0F, true);
         this.textR(c, "+" + missionReward(i), 338.0F, y + 20.0F, 0xF4C430, 0.7F, 1.0F);
      }
      this.coinsAt(c, 32.0F, GROUND + 7.0F, coins, 0xF4C430);
      this.text(c, "Best " + best, 92.0F, GROUND + 10.0F, 0xFFFFFF, 1.0F, 1.0F, true);
      this.textR(c, "Space play  -  H hive  -  M mute", W - 12.0F, GROUND + 11.0F, 0xA0A8B8, 0.7F, 1.0F);
   }

   private void drawHive(DrawContext c, float mx, float my) {
      c.fill(0, 0, (int)W, (int)H, 0xA0000000);
      this.bigText(c, "THE HIVE", W / 2.0F, 12.0F, 1.8F, 0xF4C430, 1.0F);
      this.button(c, mx, my, 10, 10, 46, 18, "Back", false, this::toMenu);
      float cw = 14.0F + this.textRenderer.getWidth(String.valueOf(coins));
      this.coinsAt(c, W - 12.0F - cw, 12.0F, coins, 0xF4C430);
      for (int i = 0; i < 9; i++) {
         int cx = 20 + i % 3 * 110, cy = 40 + i / 3 * 58, w = 100, h = 52;
         if (this.shakeCard == i && this.cardShake > 0.0F) cx += Math.round(MathHelper.sin(this.cardShake * 60.0F) * 3.0F);
         boolean owned = (skinsOwned >> i & 1) != 0, worn = skin == i, hov = in(mx, my, cx, cy, w, h);
         GuiStyle.roundedRect(c, cx, cy, w, h, 7, worn ? 0xF01C2436 : hov ? 0xF0182030 : 0xE0101420);
         GuiStyle.roundedOutline(c, cx, cy, w, h, 7, worn ? 0xFFF4C430 : hov ? 0xC0F4C430 : 0x30FFFFFF);
         this.glow(c, cx + 18.0F, cy + 27.0F, 18.0F, argb(SKIN_BODY[i], 0.25F));
         drawBeeSprite(c, cx + 18.0F, cy + 27.0F + MathHelper.sin(this.t * 3.0F + i) * 2.0F, 2.0F, i, this.t + i * 0.7F,
            (int)((this.t + i * 0.13F) * 14.0F) % 2 == 0, owned ? 1.0F : 0.5F, 0.0F);
         this.text(c, SKIN_NAMES[i], cx + 36.0F, cy + 9.0F, 0xFFFFFF, 1.0F, 1.0F, true);
         this.text(c, SKIN_TAGS[i], cx + 36.0F, cy + 21.0F, 0x98A0B0, 0.6F, 1.0F, true);
         if (owned) {
            this.text(c, worn ? "Wearing" : "Click to wear", cx + 36.0F, cy + 36.0F, worn ? 0x7ED957 : 0xB8C0D0, 0.65F, 1.0F, true);
         } else {
            this.coinsAt(c, cx + 36.0F, cy + 33.0F, SKIN_COST[i], coins >= SKIN_COST[i] ? 0xF4C430 : 0xFF7A6A);
         }
         final int fi = i;
         this.hits.add(new Object[]{cx, cy, w, h, (Runnable)() -> this.clickSkin(fi)});
      }
      this.textC(c, "Pollen, flowers and missions earn coins", W / 2.0F, GROUND + 10.0F, 0xA0A8B8, 0.7F, 1.0F);
   }

   private void clickSkin(int i) {
      boolean owned = (skinsOwned >> i & 1) != 0;
      if (owned) {
         skin = i;
         save();
      } else if (coins >= SKIN_COST[i]) {
         coins -= SKIN_COST[i];
         skinsOwned |= 1 << i;
         skin = i;
         this.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2F, 0.5F);
         this.confetti();
         save();
      } else {
         this.shakeCard = i;
         this.cardShake = 0.4F;
         this.sound(SoundEvents.ENTITY_VILLAGER_NO, 1.0F, 0.4F);
      }
   }

   private void drawStats(DrawContext c, float mx, float my) {
      c.fill(0, 0, (int)W, (int)H, 0xA0000000);
      this.bigText(c, "STATS", W / 2.0F, 12.0F, 1.8F, 0xF4C430, 1.0F);
      this.button(c, mx, my, 10, 10, 46, 18, "Back", false, this::toMenu);
      this.panel(c, 50, 36, 260, 174);
      long secs = playMs / 1000L;
      String time = secs >= 3600L ? secs / 3600L + "h " + String.format(Locale.ROOT, "%02d", secs / 60L % 60L) + "m" : secs / 60L + "m " + secs % 60L + "s";
      String[][] rows = {
         {"Runs played", String.valueOf(games)},
         {"Best score", String.valueOf(best)},
         {"Columns passed", String.valueOf(totalCols)},
         {"Pollen collected", String.valueOf(totalPollen)},
         {"Flowers picked", String.valueOf(totalFlowers)},
         {"Close calls", String.valueOf(totalNear)},
         {"Best pollen chain", String.valueOf(bestChain)},
         {"Furthest zone", zoneLabel(furthest)},
         {"Power-ups used", String.valueOf(totalPowers)},
         {"Time in the air", time},
         {"Coins", String.valueOf(coins)},
         {"Bees unlocked", skinCount() + " / " + SKIN_NAMES.length},
         {"Missions done", String.valueOf(missionsDone)}};
      for (int i = 0; i < rows.length; i++) {
         float y = 44.0F + i * 12.5F;
         if (i % 2 == 0) c.fill(56, (int)y - 2, 304, (int)y + 10, 0x12FFFFFF);
         this.text(c, rows[i][0], 62.0F, y, 0xA8B0C0, 0.85F, 1.0F, true);
         this.textR(c, rows[i][1], 298.0F, y, 0xFFFFFF, 0.85F, 1.0F);
      }
   }

   private void drawReady(DrawContext c) {
      this.panel(c, (int)(W / 2.0F) - 125, 48, 250, 100);
      this.bigText(c, "Tap to fly!", W / 2.0F, 58.0F, 1.8F, 0xF4C430, 1.0F);
      this.textC(c, "Space, W, Up or click to buzz upward", W / 2.0F, 82.0F, 0xE8ECF4, 0.85F, 1.0F);
      this.textC(c, "Chain pollen without a miss for up to x5 points", W / 2.0F, 96.0F, 0xB8C0D0, 0.75F, 1.0F);
      this.textC(c, "Grab power-ups in the gaps. Five zones await!", W / 2.0F, 107.0F, 0xB8C0D0, 0.75F, 1.0F);
      this.textC(c, "P pause  -  Esc menu", W / 2.0F, 128.0F, 0x8890A0, 0.75F, 1.0F);
   }

   private void drawPaused(DrawContext c, float mx, float my) {
      c.fill(0, 0, (int)W, (int)H, 0x88000000);
      this.panel(c, (int)(W / 2.0F) - 110, 30, 220, 178);
      this.bigText(c, "PAUSED", W / 2.0F, 40.0F, 1.8F, 0xF4C430, 1.0F);
      int bx = (int)(W / 2.0F) - 60;
      this.button(c, mx, my, bx, 64, 120, 20, "Resume", true, this::resume);
      this.button(c, mx, my, bx, 88, 120, 20, "Restart", false, this::restart);
      this.button(c, mx, my, bx, 112, 120, 20, "Menu", false, this::toMenu);
      this.text(c, "Missions", W / 2.0F - 100.0F, 142.0F, 0xF4C430, 0.8F, 1.0F, true);
      for (int i = 0; i < 3; i++) {
         int[] m = MISSIONS[i];
         float y = 154.0F + i * 16.0F;
         boolean armed = m[3] == 1;
         this.text(c, missionText(i), W / 2.0F - 100.0F, y, armed ? 0xFFFFFF : 0x808898, 0.65F, 1.0F, true);
         this.textR(c, armed ? Math.min(m[2], m[1]) + "/" + m[1] : "next run", W / 2.0F + 100.0F, y, armed ? 0x7ED957 : 0x808898, 0.65F, 1.0F);
      }
   }

   private void drawOver(DrawContext c, float mx, float my) {
      float k = Math.min(1.0F, (this.deathT - 0.8F) / 0.25F);
      c.fill(0, 0, (int)W, (int)H, argb(0x000000, 0.45F * k));
      var mat = c.getMatrices();
      mat.pushMatrix();
      mat.translate(0.0F, (1.0F - k) * 16.0F);
      this.panel(c, (int)(W / 2.0F) - 125, 20, 250, 192);
      if (this.newBest) {
         this.bigText(c, "NEW BEST!", W / 2.0F, 28.0F, 2.0F, GuiStyle.blend(0xF4C430, 0xFFFFFF, 0.5F + 0.5F * MathHelper.sin(this.t * 8.0F)), 1.0F);
      } else {
         this.bigText(c, "SPLAT!", W / 2.0F, 28.0F, 2.0F, 0xFF6A5A, 1.0F);
      }
      this.bigText(c, String.valueOf(this.score), W / 2.0F, 50.0F, 1.6F, 0xFFFFFF, 1.0F);
      this.textC(c, "Best " + best, W / 2.0F, 66.0F, 0x98A0B0, 0.75F, 1.0F);
      String[][] rows = {
         {"Columns", String.valueOf(this.runCols)},
         {"Pollen", this.runPollen + "  (best chain " + this.chainMax + ")"},
         {"Flowers", String.valueOf(this.runFlowers)},
         {"Close calls", String.valueOf(this.runNear)},
         {"Power-ups", String.valueOf(this.runPowers)},
         {"Reached", zoneLabel(this.loopNow * 5 + this.zone)}};
      float lx = W / 2.0F - 105.0F, rx = W / 2.0F + 105.0F;
      for (int i = 0; i < rows.length; i++) {
         float y = 80.0F + i * 11.0F;
         this.text(c, rows[i][0], lx, y, 0xA8B0C0, 0.8F, 1.0F, true);
         this.textR(c, rows[i][1], rx, y, 0xFFFFFF, 0.8F, 1.0F);
      }
      this.coinsAt(c, lx, 146.0F, this.runCoins, 0xF4C430);
      if (this.runMissionCoins > 0) this.textR(c, "+" + this.runMissionCoins + " from missions", rx, 149.0F, 0xF4C430, 0.75F, 1.0F);
      if (!this.runMissions.isEmpty()) {
         String done = "Done: " + this.runMissions.get(0) + (this.runMissions.size() > 1 ? "  +" + (this.runMissions.size() - 1) + " more" : "");
         this.text(c, done, lx, 163.0F, 0x7ED957, 0.65F, 1.0F, true);
      }
      this.button(c, mx, my, (int)lx, 180, 100, 20, "Retry", true, this::startRun);
      this.button(c, mx, my, (int)rx - 100, 180, 100, 20, "Menu", false, this::toMenu);
      mat.popMatrix();
   }

   // ---- input ----

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() != 0) return super.mouseClicked(click, doubled);
      double cx = click.x(), cy = click.y();
      if (GuiStyle.inRect(cx, cy, this.muteBox[0], this.muteBox[1], this.muteBox[2], this.muteBox[3])) {
         this.toggleMute();
         return true;
      }
      float wx = (float)((cx - this.frameX) / this.frameScale), wy = (float)((cy - this.frameY) / this.frameScale);
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Object[] h = this.hits.get(i);
         if (in(wx, wy, (int)h[0], (int)h[1], (int)h[2], (int)h[3])) {
            this.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.25F);
            ((Runnable)h[4]).run();
            return true;
         }
      }
      if (this.state == READY || this.state == PLAYING) this.userFlap();
      return true;
   }

   private void toggleMute() {
      mute = !mute;
      save();
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int k = input.key();
      boolean flapKey = k == GLFW.GLFW_KEY_SPACE || k == GLFW.GLFW_KEY_W || k == GLFW.GLFW_KEY_UP;
      boolean esc = k == GLFW.GLFW_KEY_ESCAPE;
      if (k == GLFW.GLFW_KEY_M) {
         this.toggleMute();
         return true;
      }
      switch (this.state) {
         case MENU -> {
            if (flapKey || k == GLFW.GLFW_KEY_ENTER) this.startRun();
            else if (k == GLFW.GLFW_KEY_H) this.state = HIVE;
            else if (k == GLFW.GLFW_KEY_S) this.state = STATS;
            else if (esc) this.close();
            else return super.keyPressed(input);
         }
         case HIVE, STATS -> {
            if (esc || k == GLFW.GLFW_KEY_BACKSPACE) this.toMenu();
            else return super.keyPressed(input);
         }
         case READY -> {
            if (flapKey) this.userFlap();
            else if (esc) this.toMenu();
            else return super.keyPressed(input);
         }
         case PLAYING -> {
            if (flapKey) this.userFlap();
            else if (esc || k == GLFW.GLFW_KEY_P) this.pause();
            else if (k == GLFW.GLFW_KEY_R) this.restart();
            else return super.keyPressed(input);
         }
         case PAUSED -> {
            if (esc || k == GLFW.GLFW_KEY_P || k == GLFW.GLFW_KEY_SPACE) this.resume();
            else if (k == GLFW.GLFW_KEY_R) this.restart();
            else return super.keyPressed(input);
         }
         default -> {
            if (this.deathT > 0.8F && (k == GLFW.GLFW_KEY_SPACE || k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_R)) this.startRun();
            else if (esc) this.toMenu();
            else if (!flapKey) return super.keyPressed(input);
         }
      }
      return true;
   }

   // ---- dev screenshots ----

   /** A ready-made scene for the dev screenshot test: menu, hive, stats, ready, pause, over or zone0..zone4. Nothing is saved. */
   public static BeeDashScreen testScene(Screen parent, String scene) {
      testMode = true;
      ensureLoaded();
      BeeDashScreen s = new BeeDashScreen(parent, MENU);
      switch (scene) {
         case "hive" -> {
            coins = 1650;
            skinsOwned = 0b100101011;
            skin = 3;
            s.state = HIVE;
         }
         case "stats" -> {
            games = 57;
            best = Math.max(best, 1480);
            totalCols = 1904;
            totalPollen = 5210;
            totalFlowers = 318;
            totalNear = 244;
            bestChain = 61;
            furthest = 6;
            totalPowers = 139;
            playMs = 4380000L;
            missionsDone = 23;
            s.state = STATS;
         }
         case "ready" -> s.startRun();
         case "pause" -> {
            s.demoZone(1);
            s.state = PAUSED;
         }
         case "over" -> {
            s.demoZone(2);
            s.demo = false;
            s.state = OVER;
            s.deathT = 1.5F;
            s.runRecorded = true;
            s.runMissionCoins = 70;
            s.runMissions.add(missionText(0));
         }
         default -> {
            if (scene.startsWith("zone") && scene.length() > 4) {
               int z = MathHelper.clamp(scene.charAt(4) - '0', 0, 4);
               s.demoZone(z);
               switch (z) {
                  case 0 -> {
                     s.chain = 30;
                     s.chainMax = 30;
                  }
                  case 1 -> {
                     s.powerT[P_MAGNET] = 6.0F;
                     s.powerT[P_DOUBLE] = 9.0F;
                  }
                  case 2 -> {
                     s.powerT[P_TINY] = 6.0F;
                     s.shield = true;
                  }
                  case 3 -> s.powerT[P_RUSH] = 3.2F;
                  default -> s.powerT[P_SLOW] = 4.5F;
               }
            }
         }
      }
      return s;
   }

   private void demoZone(int z) {
      this.resetWorld(false);
      this.demo = true;
      this.state = PLAYING;
      this.runStarted = true;
      this.spawned = z * ZONE_LEN + 1;
      this.zone = this.zoneOld = this.zoneNew = z;
      this.skyFrom = this.skyTo = z;
      this.skyB = 1.0F;
      this.runCols = z * ZONE_LEN;
      this.nextColumnX = 170.0F;
      this.simulate(4.0F);
   }
}
