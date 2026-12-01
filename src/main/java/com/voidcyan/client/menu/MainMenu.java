package com.voidcyan.client.menu;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.screen.VcIcons;
import com.voidcyan.client.util.ClientFonts;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.SkinOptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Util;

/**
 * The custom title screen. Everything is laid out on a 1280x720 design grid and drawn in real screen pixels
 * (the caller sets a matrix where one unit is one pixel), so it stays sharp at any GUI scale. The same code draws the
 * live title screen and the small previews in the settings.
 */
public final class MainMenu {
   public enum Action {
      SINGLE("Singleplayer", "Singleplayer", "Jump back into your worlds", VcIcons.PERSON),
      MULTI("Multiplayer", "Multiplayer", "Servers and LAN", VcIcons.PEOPLE),
      REALMS("Realms", "Realms", "Your own worlds online", VcIcons.CLOUDS),
      MODS("Mods", "Mods", "Every installed mod", VcIcons.CUBES),
      OPTIONS("Options", "Options", "Video, controls and more", VcIcons.GEAR),
      QUIT("Quit Game", "Quit", "See you soon", VcIcons.POWER),
      LANG("Language", "Language", "", VcIcons.GLOBE),
      ACCESS("Accessibility", "Accessibility", "", VcIcons.ACCESS),
      MENU("Main Menu Style", "Menu Style", "", VcIcons.IMAGE),
      CLIENT("VoidCyan", "VoidCyan", "", VcIcons.VMARK),
      PROFILE("Skin", "Skin", "", VcIcons.SHIRT),
      NEWS("What's new", "News", "", VcIcons.NOTES),
      TOUR("Main Menu Tour", "Tour", "A quick look at every option", VcIcons.SPARKLE),
      TOUR_HIDE("Hide", "Hide", "", -1),
      COPYRIGHT("Credits", "Credits", "", -1);

      public final String label, shortLabel, sub;
      public final int icon;

      Action(String label, String shortLabel, String sub, int icon) {
         this.label = label;
         this.shortLabel = shortLabel;
         this.sub = sub;
         this.icon = icon;
      }
   }

   record Hit(int x0, int y0, int x1, int y1, Action a) {
      boolean in(float x, float y) {
         return x >= this.x0 && x < this.x1 && y >= this.y0 && y < this.y1;
      }
   }

   /** Hover animations, hit boxes and the intro clock of one place the menu is drawn (title screen or a preview). */
   public static final class State {
      final HashMap<Object, float[]> anim = new HashMap<>();
      final ArrayList<Hit> hits = new ArrayList<>();
      final MenuBackgrounds.View view = new MenuBackgrounds.View();
      long introStart = -1L;
      long lastFrame;
      float dt = 0.016F;
      Object hovered;
      Object owner;
      boolean newsOpen;
      /** Draw the real panorama even though this isn't the title screen (the full screen preview). */
      public boolean realBackground;
      /** Each part's box last frame on the design grid (x0, y0, x1, y1), before its move and resize. */
      public final float[][] partBox = new float[MenuEdits.PARTS][4];
      public final boolean[] partSeen = new boolean[MenuEdits.PARTS];
      /** Pixels per design unit, and the design grid's size, last frame. */
      public float K = 1.0F, MW = 1280.0F, MH = 720.0F;
      int boxLayout = -1;

      /** Plays the intro animation again from the start. */
      public void replay() {
         this.introStart = -1L;
      }

      /** Skips the intro (previews show the finished menu). */
      public void settle() {
         this.introStart = Long.MIN_VALUE;
      }
   }

   public static final State TITLE = new State();
   /** The splash line Minecraft picked this time (set while the title screen draws). */
   public static volatile String vanillaSplash = "";
   private static final String COPYRIGHT_TEXT = "Copyright Mojang AB. Do not distribute!";
   private static Supplier<SkinTextures> skin;
   private static String meta;
   private static int modCount = -1;

   private MainMenu() {
   }

   /** Whether the custom menu replaces the vanilla title screen. */
   public static boolean active() {
      MainMenuConfig.ensureLoaded();
      return MainMenuConfig.enabled;
   }

   // ---------------------------------------------------------------- title screen hooks

   /** Called when a title screen is set up: a new title screen replays the intro and rerolls Random Scene. */
   public static void onInit(Screen screen) {
      if (TITLE.owner != screen) {
         TITLE.owner = screen;
         TITLE.replay();
         TITLE.newsOpen = false;
         pickSplash();
         MenuBackgrounds.onTitleOpened();
      }
   }

   /** Draws the menu over the whole window; the matrix stack is in GUI units when this is called. */
   public static void renderScreen(DrawContext ctx, Screen screen) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      int W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
      float ppu = (float)win.getScaleFactor();
      float mx = (float)(mc.mouse.getX() * W / Math.max(1, win.getWidth()));
      float my = (float)(mc.mouse.getY() * H / Math.max(1, win.getHeight()));
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.scale(1.0F / ppu, 1.0F / ppu);
      render(ctx, TITLE, W, H, mx, my, true);
      m.popMatrix();
   }

   /**
    * Draws the menu background behind another out-of-world menu (in place of the panorama). False when it should be
    * the normal panorama: the custom menu is off, Background On Other Menus is off, a world is loaded, or the chosen
    * background is the panorama itself.
    */
   public static boolean drawMenuBackground(DrawContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null || !active() || !MainMenuConfig.bgOnMenus || MainMenuConfig.background == MenuBackgrounds.PANORAMA) return false;
      return drawScene(ctx);
   }

   private static DrawContext behindCtx;

   /**
    * Behind a VoidCyan GUI opened outside a world (from the title screen): the main menu's own scene, so the GUI sits
    * over the menu the way it sits over the world in game; panorama draws Minecraft's panorama when the custom menu is
    * off or its background is the panorama. Nothing in a world, and at most once per frame.
    */
   public static void drawBehindGui(DrawContext ctx, Runnable panorama) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null || ctx == behindCtx) return;
      behindCtx = ctx;
      if (!active() || MainMenuConfig.background == MenuBackgrounds.PANORAMA) panorama.run();
      else drawScene(ctx);
   }

   private static boolean drawScene(DrawContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      int W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
      float ppu = (float)win.getScaleFactor();
      float mx = (float)(mc.mouse.getX() * W / Math.max(1, win.getWidth()));
      float my = (float)(mc.mouse.getY() * H / Math.max(1, win.getHeight()));
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.scale(1.0F / ppu, 1.0F / ppu);
      try {
         MenuBackgrounds.render(ctx, W, H, mx, my, true);
      } finally {
         m.popMatrix();
      }
      return true;
   }

   /** A click on the title screen at GUI coordinates; true when the menu used it. */
   public static boolean clickScreen(Screen screen, double guiX, double guiY) {
      float ppu = (float)MinecraftClient.getInstance().getWindow().getScaleFactor();
      return click(TITLE, screen, (float)(guiX * ppu), (float)(guiY * ppu), true);
   }

   /** A click at pixel coordinates inside a drawn menu. Previews (live false) only open and close the news list. */
   public static boolean click(State st, Screen screen, float mx, float my, boolean live) {
      for (int i = st.hits.size() - 1; i >= 0; i--) {
         Hit h = st.hits.get(i);
         if (!h.in(mx, my)) continue;
         if (h.a == Action.NEWS) {
            st.newsOpen = !st.newsOpen;
            if (live) clickSound();
            return true;
         }
         if (!live) return true;
         st.newsOpen = false;
         clickSound();
         perform(screen, h.a);
         return true;
      }
      if (st.newsOpen) {
         st.newsOpen = false;
         return true;
      }
      return false;
   }

   /** The button under a pixel position in a drawn menu, or null. */
   public static Action hitAt(State st, float mx, float my) {
      for (int i = st.hits.size() - 1; i >= 0; i--) {
         if (st.hits.get(i).in(mx, my)) return st.hits.get(i).a;
      }
      return null;
   }

   // ---------------------------------------------------------------- actions

   private static void clickSound() {
      if (MainMenuConfig.sounds) MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.0F));
   }

   public static void perform(Screen screen, Action a) {
      MinecraftClient mc = MinecraftClient.getInstance();
      switch (a) {
         case SINGLE -> {
            if (!press(screen, k -> k.equals("menu.singleplayer"))) mc.setScreen(new SelectWorldScreen(screen));
         }
         case MULTI -> {
            if (!press(screen, k -> k.equals("menu.multiplayer"))) mc.setScreen(new MultiplayerScreen(screen));
         }
         case REALMS -> {
            if (!press(screen, k -> k.equals("menu.online"))) mc.setScreen(new RealmsMainScreen(screen));
         }
         case MODS -> {
            if (!press(screen, k -> k.startsWith("modmenu"))) openModsScreen(screen);
         }
         case OPTIONS -> {
            if (!press(screen, k -> k.equals("menu.options"))) mc.setScreen(new OptionsScreen(screen, mc.options));
         }
         case QUIT -> {
            if (!press(screen, k -> k.equals("menu.quit"))) mc.scheduleStop();
         }
         case LANG -> {
            if (!press(screen, k -> k.equals("options.language"))) mc.setScreen(new LanguageOptionsScreen(screen, mc.options, mc.getLanguageManager()));
         }
         case ACCESS -> {
            if (!press(screen, k -> k.equals("options.accessibility"))) mc.setScreen(new AccessibilityOptionsScreen(screen, mc.options));
         }
         case MENU -> mc.setScreen(new MainMenuSettingsScreen(screen));
         case TOUR -> mc.setScreen(new MainMenuTutorialScreen(screen));
         case TOUR_HIDE -> {
            MainMenuConfig.tutorialSeen = true;
            MainMenuConfig.save();
         }
         case CLIENT -> VoidCyanClient.openMainGui(mc, screen);
         case PROFILE -> mc.setScreen(new SkinOptionsScreen(screen, mc.options));
         case COPYRIGHT -> {
            for (Element e : screen.children()) {
               if (e instanceof PressableWidget w && w.getMessage().getString().contains("Mojang")) {
                  w.onPress(new Click(w.getX() + 1, w.getY() + 1, new MouseInput(0, 0)));
                  break;
               }
            }
         }
         default -> {
         }
      }
   }

   /** Presses the title screen's own (hidden) button whose text key matches, so other mods' hooks still run. */
   private static boolean press(Screen screen, Predicate<String> key) {
      for (Element e : screen.children()) {
         if (e instanceof PressableWidget w && w.active && matches(w.getMessage(), key)) {
            w.onPress(new Click(w.getX() + 1, w.getY() + 1, new MouseInput(0, 0)));
            return true;
         }
      }
      return false;
   }

   private static boolean matches(Text t, Predicate<String> key) {
      if (t.getContent() instanceof TranslatableTextContent tc && key.test(tc.getKey())) return true;
      for (Text sib : t.getSiblings()) if (matches(sib, key)) return true;
      return false;
   }

   private static void openModsScreen(Screen parent) {
      try {
         Object s = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen").getConstructor(Screen.class).newInstance(parent);
         MinecraftClient.getInstance().setScreen((Screen)s);
      } catch (Throwable ignored) {
      }
   }

   static boolean modsAvailable() {
      return FabricLoader.getInstance().isModLoaded("modmenu");
   }

   static int modCount() {
      if (modCount < 0) {
         int n = 0;
         for (ModContainer c : FabricLoader.getInstance().getAllMods()) {
            if (c.getContainingMod().isPresent()) continue;
            if ("builtin".equals(c.getMetadata().getType())) continue;
            n++;
         }
         modCount = n;
      }
      return modCount;
   }

   static String meta() {
      if (meta == null) meta = "Minecraft " + SharedConstants.getGameVersion().name() + "  -  " + modCount() + " mods";
      return meta;
   }

   static SkinTextures skin() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (skin == null) skin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
      return skin.get();
   }

   static List<Action> mainActions() {
      List<Action> out = new ArrayList<>();
      out.add(Action.SINGLE);
      out.add(Action.MULTI);
      if (MainMenuConfig.showRealms) out.add(Action.REALMS);
      if (MainMenuConfig.showMods && modsAvailable()) out.add(Action.MODS);
      out.add(Action.OPTIONS);
      out.add(Action.QUIT);
      return out;
   }

   static String splash() {
      return switch (MainMenuConfig.splashMode) {
         case 1 -> MainMenuConfig.splashText;
         case 2 -> "";
         case 3 -> vanillaSplash == null || vanillaSplash.isEmpty() || namesSomeone(vanillaSplash) ? ownSplash() : vanillaSplash;
         default -> ownSplash();
      };
   }

   /** VoidCyan's own splash lines. */
   private static final String[] OWN_SPLASHES = {"Tuned for the void!", "Now in extra cyan!", "Glows in the dark!", "Freshly rendered!",
      "Smooth as glass!", "Frames for days!", "Pick a layout, any layout!", "Your menu, your rules!", "Also comes in purple!",
      "Hand-picked pixels!", "Zero lag, all vibes!", "Brought to you by the void!", "Shiny new buttons!", "Built block by block!",
      "Mind the creepers!", "Polished to a shine!", "Light beams included!", "Now with more sparkle!", "Ready when you are!",
      "Press play!", "Upload your own sky!", "100% cyan certified!", "Feels faster already!", "Particles everywhere!",
      "Customize everything!", "The void says hi!", "Welcome back!", "Go build something!", "Stay hydrated!",
      "Take a break sometimes!", "Just one more block!", "Mine responsibly!", "Fresh out of the oven!", "Aurora approved!",
      "Neon certified!", "Dive deeper!", "Tilted for style!", "Stars included!", "Made for the night shift!", "Crafted with care!"};
   private static String ownSplash;

   static String ownSplash() {
      if (ownSplash == null) pickSplash();
      return ownSplash;
   }

   /** A new line of VoidCyan's own each time the title screen opens. */
   static void pickSplash() {
      String last = ownSplash;
      do {
         ownSplash = OWN_SPLASHES[(int)(Math.random() * OWN_SPLASHES.length)];
      } while (ownSplash.equals(last));
   }

   /** Minecraft's lines that name real people, other games, films or sites are swapped for one of ours. */
   private static final String[] NAMED = {"also try", "music by", "jeb", "joel", "joule", "ryan", "notch", "griffin", "damon", "ph1lza",
      "technoblade", "tyrion", "spock", "han shot", "gordon", "ray cokes", "rita is", "gargamel", "haley", "lennart", "max & 99", "leif",
      "edit is a name", "pratchett", "c418", "lemmings", "age of wonders", "dungeonquest", "adom", "btaf", "map11", "aiur", "khaa",
      "kaanee", "teetsuu", "cj!", "topgear", "dungeons", "doom", "idspispopd", "numberwang", "trollmaso", "eple", "bekarton", "jason",
      "doc?", "keyboard cat", "covfefe", "tweet", "twitter", "pineapple", "facepunch", "somethingawful", "tigsource", "worldofminecraft",
      "reddit", "2pp", "tv tropes", "stay a while", "thinking with", "coppah", "that's no moon", "parrot is no more", "pointy teeth",
      "hammertime", "swm", "pumpakungen", "flaxkikare", "edsbyn", "south park", "lena", "aaron", "kumi", "amos", "hyper potions"};

   static boolean namesSomeone(String s) {
      String l = s.toLowerCase(java.util.Locale.ROOT);
      for (String n : NAMED) if (l.contains(n)) return true;
      return false;
   }

   // ---------------------------------------------------------------- drawing

   /**
    * Draws the whole menu over 0..W x 0..H (the matrix is in screen pixels). mx/my are the mouse in the same space,
    * negative when it is somewhere else. live is false for previews: no sounds, and the panorama gets a stand-in.
    */
   public static void render(DrawContext ctx, State st, int W, int H, float mx, float my, boolean live) {
      MainMenuConfig.ensureLoaded();
      if (W <= 0 || H <= 0) return;
      long now = Util.getMeasuringTimeMs();
      st.dt = st.lastFrame == 0L ? 0.016F : Math.min(0.1F, (now - st.lastFrame) / 1000.0F);
      st.lastFrame = now;
      if (st.introStart == -1L) st.introStart = now;
      R r = new R();
      r.ctx = ctx;
      r.st = st;
      r.tr = MinecraftClient.getInstance().textRenderer;
      r.live = live;
      r.v = MenuBackgrounds.render(ctx, st.view, W, H, mx, my, live || st.realBackground);
      r.W = W;
      r.H = H;
      r.K = Math.min(W / 1280.0F, H / 720.0F) * MainMenuConfig.scale / 100.0F;
      r.MW = W / r.K;
      r.MH = H / r.K;
      r.mx = mx;
      r.my = my;
      r.accent = MainMenuConfig.accent() & 0xFFFFFF;
      r.font = MainMenuConfig.fontIndex();
      r.t = MenuBackgrounds.time();
      r.ts = MainMenuConfig.textSize / 100.0F;
      r.tsz = MainMenuConfig.titleSize / 100.0F;
      r.is = MainMenuConfig.iconSize / 100.0F;
      r.panel = MainMenuConfig.panelOpacity / 100.0F;
      r.introT = MainMenuConfig.intro == 0 || st.introStart == Long.MIN_VALUE ? 99.0F
         : (now - st.introStart) / 1000.0F * Math.max(0.25F, MainMenuConfig.animSpeed / 100.0F);
      st.hits.clear();
      MenuEdits.sync();
      if (st.boxLayout != MainMenuConfig.layout) {
         st.boxLayout = MainMenuConfig.layout;
         java.util.Arrays.fill(st.partSeen, false);
      }

      var m = ctx.getMatrices();
      m.pushMatrix();
      if (MainMenuConfig.intro == 3 && r.introT < 1.0F) {
         float p = ease(MenuDraw.clamp01(r.introT / 0.8F));
         float s = 0.9F + 0.1F * p;
         m.translate(W / 2.0F, H / 2.0F);
         m.scale(s, s);
         m.translate(-W / 2.0F, -H / 2.0F);
      }
      switch (MainMenuConfig.layout) {
         case 1 -> r.layoutCenter();
         case 2 -> r.layoutSpotlight();
         case 3 -> r.layoutGrid();
         case 4 -> r.layoutTaskbar();
         case 5 -> r.layoutBigPlay();
         case 6 -> r.layoutIconDock();
         case 7 -> r.layoutSidebar();
         default -> r.layoutDock();
      }
      r.ia = 1.0F;
      r.idy = 0.0F;
      r.tourHint();
      r.idy = 0.0F;
      // Tooltips and the news list go on a layer of their own so button text never shows through them
      if (!r.deferred.isEmpty()) ctx.createNewRootLayer();
      for (Runnable d : r.deferred) d.run();
      m.popMatrix();
      for (int i = 0; i < MenuEdits.PARTS; i++) {
         st.partSeen[i] = r.seen[i];
         if (r.seen[i]) System.arraycopy(r.box[i], 0, st.partBox[i], 0, 4);
      }
      st.K = r.K;
      st.MW = r.MW;
      st.MH = r.MH;

      if (live && MainMenuConfig.sounds && r.hoverKey != null && r.hoverKey != st.hovered) {
         MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.9F, 0.08F));
      }
      st.hovered = r.hoverKey;
   }

   static float ease(float p) {
      float q = 1.0F - p;
      return 1.0F - q * q * q;
   }

   static final int VERT = 0, ROW = 1, PILL = 2;
   static final int QUIT_RED = 0xFF5A6E;

   /** One frame's drawing state. Every coordinate the layouts pass in is on the 1280x720 design grid. */
   private static final class R {
      DrawContext ctx;
      State st;
      TextRenderer tr;
      MenuBackgrounds.View v;
      boolean live;
      int W, H, accent, font;
      float K, MW, MH, mx, my, t, ts, tsz, is, panel, introT;
      float ia = 1.0F, idy;
      Object hoverKey;
      final List<Runnable> deferred = new ArrayList<>();
      /** The part being drawn (MenuEdits), its move and resize in pixels, and whether a matrix was pushed for it. */
      int part = -1, partDepth;
      boolean partXf, track = true;
      float pS = 1.0F, pPx, pPy, pDx, pDy;
      final float[][] box = new float[MenuEdits.PARTS][4];
      final boolean[] seen = new boolean[MenuEdits.PARTS];

      /** Starts drawing a part: moves and resizes it around the middle of where it was last frame. */
      void begin(int p) {
         if (this.part >= 0) {
            this.partDepth++;
            return;
         }
         this.part = p;
         this.partDepth = 0;
         int[] e = MenuEdits.get(MainMenuConfig.layout, p);
         float s = e[2] / 100.0F, cx = 0.0F, cy = 0.0F;
         if (this.st.partSeen[p]) {
            float[] b = this.st.partBox[p];
            cx = (b[0] + b[2]) / 2.0F;
            cy = (b[1] + b[3]) / 2.0F;
         } else {
            s = 1.0F;
         }
         this.pS = s;
         this.pPx = cx * this.K;
         this.pPy = cy * this.K;
         this.pDx = e[0] * this.K;
         this.pDy = e[1] * this.K;
         this.partXf = s != 1.0F || e[0] != 0 || e[1] != 0;
         if (this.partXf) {
            var m = this.ctx.getMatrices();
            m.pushMatrix();
            m.translate(this.pPx + this.pDx, this.pPy + this.pDy);
            m.scale(s, s);
            m.translate(-this.pPx, -this.pPy);
         }
      }

      void end() {
         if (this.part < 0) return;
         if (this.partDepth > 0) {
            this.partDepth--;
            return;
         }
         if (this.partXf) this.ctx.getMatrices().popMatrix();
         this.part = -1;
         this.partXf = false;
         this.pS = 1.0F;
      }

      /** Adds an area (design grid, before the intro slide) to the box of the part being drawn. */
      void grow(float x0, float y0, float x1, float y1) {
         if (this.part < 0 || !this.track) return;
         float[] b = this.box[this.part];
         if (!this.seen[this.part]) {
            b[0] = Math.min(x0, x1);
            b[1] = Math.min(y0, y1);
            b[2] = Math.max(x0, x1);
            b[3] = Math.max(y0, y1);
            this.seen[this.part] = true;
            return;
         }
         b[0] = Math.min(b[0], Math.min(x0, x1));
         b[1] = Math.min(b[1], Math.min(y0, y1));
         b[2] = Math.max(b[2], Math.max(x0, x1));
         b[3] = Math.max(b[3], Math.max(y0, y1));
      }

      /** Drawing that goes on the top layer (tooltips, the news list), moved with the part it belongs to. */
      void defer(Runnable r) {
         int p = this.part;
         this.deferred.add(p < 0 ? r : () -> {
            boolean tk = this.track;
            this.track = false;
            begin(p);
            r.run();
            end();
            this.track = tk;
         });
      }

      /** A corner icon: k 0 and 1 are the left group, 2 and 3 the right one. */
      void cornerBtn(Action a, int k, float x, float y) {
         int p = k < 2 ? MenuEdits.ICONS_L : MenuEdits.ICONS_R;
         if (MenuEdits.hidden(MainMenuConfig.layout, p)) return;
         begin(p);
         iconBtn(a, x, y, 40.0F);
         end();
      }

      int X(float v) {
         return Math.round(v * this.K);
      }

      float round() {
         return MainMenuConfig.roundness / 100.0F;
      }

      /** Starts element number seq of the intro: sets its fade and slide. */
      void enter(int seq) {
         int mode = MainMenuConfig.intro;
         if (mode == 0 || this.introT > 30.0F) {
            this.ia = 1.0F;
            this.idy = 0.0F;
            return;
         }
         float delay = mode == 4 ? seq * 0.07F : 0.0F;
         float dur = mode == 4 ? 0.55F : 0.7F;
         float p = ease(MenuDraw.clamp01((this.introT - delay) / dur));
         this.ia = p;
         this.idy = (mode == 2 ? 34.0F : mode == 4 ? 26.0F : 0.0F) * (1.0F - p);
      }

      // ---- primitives

      void rr(float x, float y, float w, float h, float r, int argb) {
         grow(x, y, x + w, y + h);
         y += this.idy;
         MenuDraw.rrect(this.ctx, X(x), X(y), X(x + w), X(y + h), r * this.K * round(), MenuDraw.alpha(argb, this.ia));
      }

      void outline(float x, float y, float w, float h, float r, float t, int argb) {
         grow(x, y, x + w, y + h);
         y += this.idy;
         MenuDraw.outline(this.ctx, X(x), X(y), X(x + w), X(y + h), r * this.K * round(), Math.max(1, Math.round(t * this.K)), MenuDraw.alpha(argb, this.ia));
      }

      void glowR(float x, float y, float w, float h, float g, int argb) {
         y += this.idy;
         MenuDraw.glow(this.ctx, X(x), X(y), X(x + w), X(y + h), Math.max(1, Math.round(g * this.K)), MenuDraw.alpha(argb, this.ia));
      }

      /** A soft round glow centered on (cx, cy). */
      void bloom(float cx, float cy, float rw, float rh, int argb) {
         cy += this.idy;
         MenuDraw.quad(this.ctx, CosmeticTextures.glow(), X(cx - rw), X(cy - rh), X(rw * 2.0F), X(rh * 2.0F), 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(argb, this.ia));
      }

      void dot(float cx, float cy, float r, int argb) {
         grow(cx - r, cy - r, cx + r, cy + r);
         MenuDraw.circle(this.ctx, cx * this.K, (cy + this.idy) * this.K, r * this.K, MenuDraw.alpha(argb, this.ia));
      }

      /** A frosted glass panel: blurred backdrop, dark fill, accent sheen, accent edge and outer glow. */
      void glass(float x, float y, float w, float h, float r, float fillA) {
         grow(x, y, x + w, y + h);
         int x0 = X(x), y0 = X(y + this.idy), x1 = X(x + w), y1 = X(y + this.idy + h);
         if (x1 <= x0 || y1 <= y0) return;
         float rad = Math.min(r * this.K * round(), Math.min(x1 - x0, y1 - y0) / 2.0F);
         int g = MainMenuConfig.glow;
         if (g > 0) {
            int in = Math.round(rad * 0.3F);
            MenuDraw.glow(this.ctx, x0 + in, y0 + in, x1 - in, y1 - in, Math.max(2, Math.round(16.0F * this.K)), MenuDraw.rgba(this.accent, 0.2F * g / 100.0F * this.ia));
         }
         MenuBackgrounds.glass(this.ctx, this.v, x0, y0, x1, y1, rad, MenuDraw.rgba(0x0C0A14, fillA * this.ia), this.ia);
         int sh = Math.max(1, Math.round((y1 - y0) * 0.45F));
         int cr = (int)Math.ceil(rad);
         float sheen = 0.07F * this.ia;
         for (int i = 0; i < Math.min(cr, sh); i++) {
            float in = MenuDraw.inset(rad, i);
            MenuDraw.span(this.ctx, x0 + in, x1 - in, y0 + i, MenuDraw.rgba(this.accent, sheen * (1.0F - i / (float)sh)));
         }
         if (sh > cr) this.ctx.fillGradient(x0, y0 + cr, x1, y0 + sh, MenuDraw.rgba(this.accent, sheen * (1.0F - cr / (float)sh)), 0);
         if (MainMenuConfig.border > 0) {
            MenuDraw.outline(this.ctx, x0, y0, x1, y1, rad, Math.max(1, Math.round(this.K)), MenuDraw.rgba(this.accent, 0.6F * MainMenuConfig.border / 100.0F * this.ia));
         }
      }

      Text txt(String s) {
         return ClientFonts.sample(this.font, s);
      }

      float tw(String s, float size) {
         return this.tr.getWidth(txt(s)) * size / 10.0F;
      }

      String fit(String s, float size, float maxW) {
         if (tw(s, size) <= maxW) return s;
         String cut = s;
         while (cut.length() > 1 && tw(cut.stripTrailing() + "..", size) > maxW) cut = cut.substring(0, cut.length() - 1);
         return cut.stripTrailing() + "..";
      }

      /** Text with its middle at cy. align 0 left, 1 center, 2 right. Returns the width. */
      float text(String s, float x, float cy, float size, int argb, int align) {
         if (s == null || s.isEmpty()) return 0.0F;
         Text t = txt(s);
         float w = this.tr.getWidth(t) * size / 10.0F;
         float x0 = align == 1 ? x - w / 2.0F : align == 2 ? x - w : x;
         grow(x0, cy - size * 0.5F, x0 + w, cy + size * 0.5F);
         float sc = size / 10.0F * this.K;
         var m = this.ctx.getMatrices();
         m.pushMatrix();
         m.translate(x0 * this.K, (cy + this.idy - size * 0.4F) * this.K);
         m.scale(sc, sc);
         this.ctx.drawText(this.tr, t, 0, 0, MenuDraw.alpha(argb, this.ia), false);
         m.popMatrix();
         return w;
      }

      void icon(int id, float cx, float cy, float size, int argb) {
         if (id < 0) return;
         grow(cx - size / 2.0F, cy - size / 2.0F, cx + size / 2.0F, cy + size / 2.0F);
         int s = Math.max(1, X(size));
         VcIcons.drawPx(this.ctx, id, Math.round(cx * this.K - s / 2.0F), Math.round((cy + this.idy) * this.K - s / 2.0F), s, MenuDraw.alpha(argb, this.ia));
      }

      // ---- hover

      /** Records a click box and returns whether the mouse is over it. */
      boolean hot(Action a, float x, float y, float w, float h) {
         int x0 = X(x), y0 = X(y + this.idy), x1 = X(x + w), y1 = X(y + this.idy + h);
         if (this.partXf) {
            x0 = Math.round((x0 - this.pPx) * this.pS + this.pPx + this.pDx);
            x1 = Math.round((x1 - this.pPx) * this.pS + this.pPx + this.pDx);
            y0 = Math.round((y0 - this.pPy) * this.pS + this.pPy + this.pDy);
            y1 = Math.round((y1 - this.pPy) * this.pS + this.pPy + this.pDy);
         }
         Hit hit = new Hit(x0, y0, x1, y1, a);
         this.st.hits.add(hit);
         boolean on = hit.in(this.mx, this.my);
         if (on) this.hoverKey = a;
         return on;
      }

      float anim(Object key, boolean on) {
         float[] f = this.st.anim.computeIfAbsent(key, k -> new float[1]);
         if (MainMenuConfig.animSpeed <= 0) {
            f[0] = on ? 1.0F : 0.0F;
         } else {
            float rate = 14.0F * MainMenuConfig.animSpeed / 100.0F;
            f[0] += ((on ? 1.0F : 0.0F) - f[0]) * (1.0F - (float)Math.exp(-this.st.dt * rate));
         }
         return f[0];
      }

      /** First visit only: a pill at the top that opens the main menu tour, with an x that hides it for good. */
      void tourHint() {
         if (!this.live || MainMenuConfig.tutorialSeen) return;
         float a = MenuDraw.clamp01((this.introT - 0.5F) / 0.5F);
         if (a <= 0.01F) return;
         this.deferred.add(() -> {
            this.ia = a;
            this.idy = 0.0F;
            float size = 12.5F * this.ts;
            String s = "New look! Take the main menu tour";
            float h = 32.0F, xw = 30.0F;
            float w = 40.0F + tw(s, size) + 14.0F + xw;
            float x = (this.MW - w) / 2.0F, y = 16.0F + 10.0F * (1.0F - a);
            boolean on = hot(Action.TOUR, x, y, w - xw, h);
            boolean onX = hot(Action.TOUR_HIDE, x + w - xw, y, xw, h);
            float hv = anim(Action.TOUR, on), hx = anim(Action.TOUR_HIDE, onX);
            float pulse = 0.5F + 0.5F * (float)Math.sin(this.t * 3.0F);
            glowR(x, y, w, h, 12.0F, MenuDraw.rgba(this.accent, 0.16F + 0.12F * pulse + 0.25F * hv));
            rr(x, y, w, h, h / 2.0F, MenuDraw.rgba(0x0C0A14, 0.86F));
            if (hv > 0.01F) rr(x, y, w - xw, h, h / 2.0F, MenuDraw.rgba(this.accent, 0.14F * hv));
            outline(x, y, w, h, h / 2.0F, 1.0F, MenuDraw.rgba(this.accent, 0.5F + 0.5F * hv));
            icon(VcIcons.SPARKLE, x + 22.0F, y + h / 2.0F, 15.0F, 0xFF000000 | this.accent);
            text(s, x + 38.0F, y + h / 2.0F, size, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.85F), 0xFFFFFFFF, hv), 0);
            rr(x + w - xw, y + 8.0F, 1.0F, h - 16.0F, 0.0F, MenuDraw.rgba(0xFFFFFF, 0.16F));
            float cx = x + w - xw / 2.0F - 1.0F, cy = y + h / 2.0F;
            if (hx > 0.01F) dot(cx, cy, 10.0F, MenuDraw.rgba(0xFFFFFF, 0.12F * hx));
            text("x", cx, cy, 13.0F, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.5F), 0xFFFFFFFF, hx), 1);
            this.ia = 1.0F;
         });
      }

      void tooltip(String s, float cx, float bottom, float a) {
         if (a < 0.03F) return;
         defer(() -> {
            float size = 12.0F * this.ts;
            float w = tw(s, size) + 20.0F, h = 24.0F;
            float x = Math.max(8.0F, Math.min(this.MW - w - 8.0F, cx - w / 2.0F));
            float y = bottom - h - 4.0F * a;
            this.ia = a;
            rr(x, y, w, h, 8.0F, MenuDraw.rgba(0x0C0A14, 0.88F));
            outline(x, y, w, h, 8.0F, 1.0F, MenuDraw.rgba(this.accent, 0.5F));
            text(s, x + w / 2.0F, y + h / 2.0F, size, 0xFFFFFFFF, 1);
            this.ia = 1.0F;
         });
      }

      /**
       * A menu button. mode VERT puts the icon over the label, ROW puts them on one line from the left, PILL centers
       * them on one line. Applies the chosen hover style.
       */
      void button(Action a, float x, float y, float w, float h, float r, int mode, float iconPx, float labelPx, boolean longLabel) {
         boolean on = hot(a, x, y, w, h);
         float hv = anim(a, on);
         grow(x, y, x + w, y + h);
         boolean tk = this.track;
         this.track = false;
         int style = MainMenuConfig.hoverStyle;
         if (mode == ROW && style == 0) style = 3;
         boolean quit = a == Action.QUIT && MainMenuConfig.quitRed;
         int hue = quit ? QUIT_RED : this.accent;
         float dx = 0.0F, dy = 0.0F, grow = 0.0F;
         switch (style) {
            case 0 -> dy = -6.0F * hv;
            case 2 -> grow = hv;
            case 3 -> dx = 6.0F * hv;
            default -> {
            }
         }
         float gx = w * 0.05F * grow, gy = h * 0.05F * grow;
         float bx = x + dx - gx, by = y + dy - gy, bw = w + gx * 2.0F, bh = h + gy * 2.0F;
         float glowAmt = MainMenuConfig.glow / 100.0F;
         if (hv > 0.01F && glowAmt > 0.0F) {
            float in = r * 0.3F;
            glowR(bx + in, by + in, bw - in * 2.0F, bh - in * 2.0F, style == 1 ? 24.0F : 12.0F, MenuDraw.rgba(hue, (style == 1 ? 0.6F : 0.25F) * hv * glowAmt));
         }
         int base = quit ? MenuDraw.rgba(QUIT_RED, 0.08F) : MenuDraw.rgba(0xFFFFFF, 0.05F);
         int hoverFill = MenuDraw.rgba(hue, style == 4 ? 0.55F : 0.18F);
         rr(bx, by, bw, bh, r, MenuDraw.lerp(base, hoverFill, hv));
         int ol = MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.07F), MenuDraw.rgba(hue, 0.25F + 0.75F * MainMenuConfig.border / 100.0F), hv);
         outline(bx, by, bw, bh, r, 1.0F, ol);
         if (mode == ROW && hv > 0.01F) rr(bx, by + bh * 0.25F, 3.0F, bh * 0.5F, 1.5F, MenuDraw.rgba(hue, hv));

         int lab = MainMenuConfig.labels;
         boolean showIcon = lab != 2 && a.icon >= 0, showLabel = lab != 1;
         if (mode == VERT && !showLabel) showIcon = a.icon >= 0;
         String label = longLabel ? a.label : a.shortLabel;
         float isz = iconPx * this.is * (1.0F + 0.08F * grow);
         float lsz = labelPx * this.ts * (1.0F + 0.05F * grow);
         int iconCol = style == 4 ? 0xFFFFFFFF : MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, quit ? 0.8F : 0.92F), 0xFF000000 | hue, hv);
         if (quit && hv < 0.01F) iconCol = MenuDraw.rgba(QUIT_RED, 0.9F);
         int textCol = MenuDraw.lerp(0xEEFFFFFF, 0xFFFFFFFF, hv);
         float lw = showLabel ? tw(label, lsz) : 0.0F;
         float underlineX, underlineY, underlineW;
         switch (mode) {
            case VERT -> {
               float cx = bx + bw / 2.0F;
               if (showIcon && showLabel) {
                  icon(a.icon, cx, by + bh * 0.4F, isz, iconCol);
                  label = fit(label, lsz, bw - 10.0F);
                  lw = tw(label, lsz);
                  text(label, cx, by + bh * 0.79F, lsz, textCol, 1);
                  underlineY = by + bh * 0.79F + lsz * 0.7F;
               } else if (showIcon) {
                  icon(a.icon, cx, by + bh / 2.0F, isz * 1.3F, iconCol);
                  underlineY = by + bh / 2.0F + isz * 0.8F;
               } else {
                  label = fit(label, lsz * 1.15F, bw - 10.0F);
                  lw = tw(label, lsz * 1.15F);
                  text(label, cx, by + bh / 2.0F, lsz * 1.15F, textCol, 1);
                  underlineY = by + bh / 2.0F + lsz * 0.8F;
               }
               underlineW = showLabel ? lw : isz;
               underlineX = cx - underlineW / 2.0F;
            }
            case ROW -> {
               float cx = bx + 16.0F;
               if (showIcon) {
                  icon(a.icon, cx + isz / 2.0F, by + bh / 2.0F, isz, iconCol);
                  cx += isz + 12.0F;
               }
               if (showLabel) text(label, cx, by + bh / 2.0F, lsz, textCol, 0);
               chevronRight(bx + bw - 18.0F + 3.0F * hv, by + bh / 2.0F, 10.0F, MenuDraw.rgba(0xFFFFFF, 0.3F + 0.5F * hv));
               underlineX = cx;
               underlineY = by + bh / 2.0F + lsz * 0.7F;
               underlineW = showLabel ? lw : isz;
            }
            default -> {
               float total = (showIcon ? isz : 0.0F) + (showIcon && showLabel ? 8.0F : 0.0F) + lw;
               float cx = bx + bw / 2.0F - total / 2.0F;
               if (showIcon) {
                  icon(a.icon, cx + isz / 2.0F, by + bh / 2.0F, isz, iconCol);
                  cx += isz + 8.0F;
               }
               if (showLabel) text(label, cx, by + bh / 2.0F, lsz, textCol, 0);
               underlineX = cx;
               underlineY = by + bh / 2.0F + lsz * 0.7F;
               underlineW = showLabel ? lw : isz;
            }
         }
         if (style == 5 && hv > 0.01F) {
            float uw = underlineW * hv;
            rr(underlineX + (underlineW - uw) / 2.0F, underlineY, uw, 2.0F, 1.0F, 0xFF000000 | hue);
         } else if (style == 0 && mode == VERT && hv > 0.01F) {
            rr(bx + bw / 2.0F - 14.0F * hv, by + bh + 6.0F, 28.0F * hv, 3.0F, 1.5F, 0xFF000000 | hue);
         }
         this.track = tk;
         if (lab == 1) tooltip(a.label, x + w / 2.0F, y - 6.0F, hv);
      }

      /** A small right-pointing arrow made of two strokes. */
      void chevronRight(float cx, float cy, float size, int argb) {
         float s = size / 2.0F;
         float th = Math.max(1.2F, size * 0.16F) * this.K;
         int c = MenuDraw.alpha(argb, this.ia);
         cy += this.idy;
         MenuDraw.line(this.ctx, (cx - s * 0.4F) * this.K, (cy - s) * this.K, (cx + s * 0.45F) * this.K, cy * this.K, th, c);
         MenuDraw.line(this.ctx, (cx + s * 0.45F) * this.K, cy * this.K, (cx - s * 0.4F) * this.K, (cy + s) * this.K, th, c);
      }

      /** A square icon button (language, accessibility, menu style, client). */
      void iconBtn(Action a, float x, float y, float s) {
         boolean on = hot(a, x, y, s, s);
         float hv = anim(a, on);
         glass(x, y, s, s, 9.0F, this.panel * 0.7F);
         rr(x, y, s, s, 9.0F, MenuDraw.rgba(this.accent, 0.22F * hv));
         outline(x, y, s, s, 9.0F, 1.0F, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.08F), MenuDraw.rgba(this.accent, 0.4F + 0.6F * MainMenuConfig.border / 100.0F), hv));
         icon(a.icon, x + s / 2.0F, y + s / 2.0F, s * 0.48F * this.is, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.85F), 0xFF000000 | this.accent, hv));
         tooltip(a.label, x + s / 2.0F, y - 6.0F, hv);
      }

      void cornerIcons(float y) {
         enter(9);
         cornerBtn(Action.LANG, 0, 22.0F, y);
         cornerBtn(Action.ACCESS, 1, 72.0F, y);
         cornerBtn(Action.MENU, 2, this.MW - 112.0F, y);
         cornerBtn(Action.CLIENT, 3, this.MW - 62.0F, y);
      }

      void iconRow(float cx, float y) {
         enter(9);
         Action[] row = {Action.LANG, Action.ACCESS, Action.MENU, Action.CLIENT};
         for (int i = 0; i < row.length; i++) cornerBtn(row[i], i, cx - 95.0F + i * 50.0F, y);
      }

      // ---- title pieces

      void logo(float x, float y, float s) {
         int g = MainMenuConfig.titleGlow;
         if (g > 0) bloom(x + s / 2.0F, y + s / 2.0F, s * 1.1F, s * 1.1F, MenuDraw.rgba(this.accent, 0.4F * g / 100.0F));
         rr(x, y, s, s, s * 0.26F, MenuDraw.rgba(0x0C0A14, 0.62F));
         outline(x, y, s, s, s * 0.26F, Math.max(1.5F, s / 28.0F), MenuDraw.rgba(this.accent, 0.8F));
         icon(VcIcons.VMARK, x + s / 2.0F, y + s / 2.0F + s * 0.03F, s * 0.6F, 0xFF000000 | this.accent);
      }

      /** Title letters starting at x with their middle at cy, in the chosen title style. Returns the width. */
      float titleText(String s, float x, float cy, float size) {
         if (s == null || s.isEmpty()) return 0.0F;
         float total = tw(s, size);
         int g = MainMenuConfig.titleGlow;
         if (g > 0) bloom(x + total / 2.0F, cy, total * 0.62F + size * 0.6F, size * 1.15F, MenuDraw.rgba(this.accent, 0.3F * g / 100.0F));
         grow(x, cy - size * 0.5F, x + total, cy + size * 0.5F);
         boolean tk = this.track;
         this.track = false;
         int style = MainMenuConfig.titleStyle;
         int white = 0xFF000000 | MainMenuConfig.titleColor;
         int acc = 0xFF000000 | this.accent;
         int n = s.length();
         float cx = x;
         for (int i = 0; i < n; i++) {
            String ch = s.substring(i, i + 1);
            float f = n <= 1 ? 0.0F : i / (n - 1.0F);
            int col;
            float wy = 0.0F;
            switch (style) {
               case 1 -> col = white;
               case 2 -> col = 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(((this.t * 0.12F + f * 0.7F) % 1.0F + 1.0F) % 1.0F, 0.6F, 1.0F);
               case 3 -> {
                  col = MenuDraw.lerp(acc, white, f);
                  wy = (float)Math.sin(this.t * 3.2F - i * 0.55F) * size * 0.08F;
               }
               case 4 -> col = MenuDraw.lerp(white, acc, 0.5F + 0.5F * (float)Math.sin(this.t * 2.4F));
               default -> col = MenuDraw.lerp(acc, white, f);
            }
            if (MainMenuConfig.titleShadow) text(ch, cx + size * 0.05F, cy + wy + size * 0.06F, size, MenuDraw.rgba(0, 0.4F), 0);
            text(ch, cx, cy + wy, size, col, 0);
            cx += tw(ch, size);
         }
         this.track = tk;
         return total;
      }

      /** Logo plus title. align 0 starts at x, 1 centers on x. Returns {text start, text end, block start}. */
      float[] title(float x, float cy, float size, int align) {
         String s = MainMenuConfig.titleText;
         float logoS = MainMenuConfig.showLogo ? Math.round(size * 1.05F) : 0.0F;
         float gap = logoS > 0.0F && !s.isEmpty() ? size * 0.25F : 0.0F;
         float w = tw(s, size);
         float x0 = align == 1 ? x - (logoS + gap + w) / 2.0F : x;
         begin(MenuEdits.TITLE);
         if (logoS > 0.0F) logo(x0, cy - logoS / 2.0F, logoS);
         float tx = x0 + logoS + gap;
         titleText(s, tx, cy, size);
         end();
         return new float[]{tx, tx + w, x0};
      }

      /** The splash line, tilted by rot radians around its middle (x is its left edge for align 0). */
      void splash(float x, float cy, float size, int align, float rot) {
         String s = MainMenu.splash();
         if (s == null || s.isEmpty()) return;
         Text t = txt(s);
         float w = this.tr.getWidth(t) * size / 10.0F;
         float px = align == 0 ? x + w / 2.0F : x, py = cy;
         if (align == 1 && rot < -0.2F) {
            // Tilted on the title's end: long ones shrink, and grow up and right from where a short one starts so they
            // never drop into the lines under the title
            if (w > 170.0F) {
               size *= 170.0F / w;
               w = 170.0F;
            }
            float over = Math.max(0.0F, w / 2.0F - 45.0F);
            px += over * (float)Math.cos(rot);
            py += over * (float)Math.sin(rot);
         }
         float bounce = MainMenuConfig.splashBounce ? 1.0F + 0.06F * Math.abs((float)Math.sin(this.t * Math.PI * 2.0)) : 1.0F;
         begin(MenuEdits.SPLASH);
         float hw = w / 2.0F, hh = size * 0.5F, cs = Math.abs((float)Math.cos(rot)), sn = Math.abs((float)Math.sin(rot));
         float ex = hw * cs + hh * sn, ey = hw * sn + hh * cs;
         grow(px - ex, py - ey, px + ex, py + ey);
         var m = this.ctx.getMatrices();
         m.pushMatrix();
         m.translate(px * this.K, (py + this.idy) * this.K);
         m.rotate(rot);
         float sc = size / 10.0F * this.K * bounce;
         m.scale(sc, sc);
         int tw = this.tr.getWidth(t);
         this.ctx.drawText(this.tr, t, -tw / 2 + 1, -3, MenuDraw.rgba(0, 0.45F * this.ia), false);
         this.ctx.drawText(this.tr, t, -tw / 2, -4, MenuDraw.rgba(MainMenuConfig.splashColor, 0.95F * this.ia), false);
         m.popMatrix();
         end();
      }

      void metaText(float x, float cy, int align) {
         if (!MainMenuConfig.showVersion) return;
         begin(MenuEdits.VERSION);
         text(meta(), x, cy, 13.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.55F), align);
         end();
      }

      void copyright(float x, float cy, int align) {
         if (!MainMenuConfig.showCopyright) return;
         enter(10);
         begin(MenuEdits.COPYRIGHT);
         float size = 11.0F * this.ts;
         float w = tw(COPYRIGHT_TEXT, size);
         float x0 = align == 1 ? x - w / 2.0F : align == 2 ? x - w : x;
         boolean on = hot(Action.COPYRIGHT, x0 - 2.0F, cy - 8.0F, w + 4.0F, 16.0F);
         float hv = anim(Action.COPYRIGHT, on);
         text(COPYRIGHT_TEXT, x0, cy, size, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.45F), MenuDraw.rgba(0xFFFFFF, 0.95F), hv), 0);
         if (hv > 0.01F) rr(x0, cy + size * 0.55F, w * hv, 1.0F, 0.0F, MenuDraw.rgba(0xFFFFFF, 0.6F));
         end();
      }

      void profile() {
         if (!MainMenuConfig.showProfile) return;
         enter(1);
         begin(MenuEdits.PROFILE);
         float w = 196.0F, h = 44.0F, x = this.MW - 218.0F, y = 20.0F;
         boolean on = hot(Action.PROFILE, x, y, w, h);
         float hv = anim(Action.PROFILE, on);
         glass(x, y, w, h, 12.0F, this.panel);
         if (hv > 0.01F) outline(x, y, w, h, 12.0F, 1.0F, MenuDraw.rgba(this.accent, hv));
         MinecraftClient mc = MinecraftClient.getInstance();
         int hs = X(28.0F);
         try {
            PlayerSkinDrawer.draw(this.ctx, skin(), X(x + 10.0F), X(y + 8.0F + this.idy), hs, MenuDraw.rgba(0xFFFFFF, this.ia));
         } catch (Throwable ignored) {
         }
         String name = mc.getSession().getUsername();
         text(fit(name, 15.0F * this.ts, w - 80.0F), x + 48.0F, y + 16.0F, 15.0F * this.ts, 0xFFFFFFFF, 0);
         boolean signed = mc.getSession().getAccessToken() != null && mc.getSession().getAccessToken().length() > 20;
         dot(x + 52.0F, y + 31.0F, 3.0F, 0xFF000000 | (signed ? 0x3CFF9A : 0x9AA0AA));
         text(signed ? "Signed in" : "Offline", x + 60.0F, y + 31.0F, 11.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.55F), 0);
         icon(VcIcons.SHIRT, x + w - 22.0F, y + h / 2.0F, 14.0F, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.45F), 0xFF000000 | this.accent, hv));
         end();
      }

      void clock() {
         if (MainMenuConfig.clock == 0) return;
         enter(1);
         begin(MenuEdits.CLOCK);
         LocalDateTime now = LocalDateTime.now();
         String s = now.format(DateTimeFormatter.ofPattern(MainMenuConfig.clock == 2 ? "h:mm a" : "HH:mm"));
         String d = now.format(DateTimeFormatter.ofPattern("EEE d MMM"));
         float right = MainMenuConfig.showProfile ? this.MW - 236.0F : this.MW - 24.0F;
         text(s, right, 36.0F, 20.0F * this.ts, 0xFFFFFFFF, 2);
         text(d, right, 56.0F, 11.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.55F), 2);
         end();
      }

      // ---- news

      void newsCard(float x, float y, float w) {
         if (!MainMenuConfig.showNews) return;
         enter(2);
         begin(MenuEdits.NEWS);
         String[] items = MainMenuConfig.news();
         int n = Math.min(items.length, 6);
         float h = n == 0 ? 48.0F : 64.0F + n * 28.0F;
         glass(x, y, w, h, 14.0F, this.panel);
         icon(VcIcons.NOTES, x + 26.0F, y + 24.0F, 16.0F, 0xFF000000 | this.accent);
         text(fit(MainMenuConfig.newsTitle, 16.0F * this.ts, w - 60.0F), x + 42.0F, y + 24.0F, 16.0F * this.ts, 0xFF000000 | this.accent, 0);
         rr(x + 18.0F, y + 42.0F, w - 36.0F, 1.0F, 0.0F, MenuDraw.rgba(0xFFFFFF, 0.08F));
         for (int i = 0; i < n; i++) {
            float iy = y + 62.0F + i * 28.0F;
            rr(x + 20.0F, iy - 2.0F, 4.0F, 4.0F, 2.0F, 0xFF000000 | this.accent);
            text(fit(items[i], 13.0F * this.ts, w - 52.0F), x + 34.0F, iy, 13.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.85F), 0);
         }
         end();
      }

      void newsStrip(float cx, float y) {
         if (!MainMenuConfig.showNews) return;
         String[] items = MainMenuConfig.news();
         if (items.length == 0) return;
         enter(2);
         begin(MenuEdits.NEWS);
         float size = 13.0F * this.ts;
         String head = MainMenuConfig.newsTitle;
         String first = fit(items[0], size, 340.0F);
         String more = items.length > 1 ? "+" + (items.length - 1) + " more" : "";
         float hw = tw(head, size), fw = tw(first, size), mw = more.isEmpty() ? 0.0F : tw(more, size * 0.92F) + 10.0F;
         float w = 16.0F + 8.0F + 8.0F + hw + 12.0F + fw + 10.0F + mw + 26.0F;
         float h = 32.0F, x = cx - w / 2.0F;
         boolean on = hot(Action.NEWS, x, y, w, h);
         float hv = anim(Action.NEWS, on || this.st.newsOpen);
         glass(x, y, w, h, 16.0F, this.panel);
         if (hv > 0.01F) outline(x, y, w, h, 16.0F, 1.0F, MenuDraw.rgba(this.accent, hv * 0.9F));
         float px = x + 16.0F;
         float pulse = 0.6F + 0.4F * (float)Math.sin(this.t * 3.0F);
         dot(px + 4.0F, y + h / 2.0F, 4.0F, 0xFF000000 | this.accent);
         dot(px + 4.0F, y + h / 2.0F, 7.0F, MenuDraw.rgba(this.accent, 0.25F * pulse));
         px += 16.0F;
         text(head, px, y + h / 2.0F, size, 0xFF000000 | this.accent, 0);
         px += hw + 12.0F;
         text(first, px, y + h / 2.0F, size, MenuDraw.rgba(0xFFFFFF, 0.88F), 0);
         px += fw + 10.0F;
         if (!more.isEmpty()) text(more, px, y + h / 2.0F, size * 0.92F, MenuDraw.rgba(0xFFFFFF, 0.5F), 0);
         icon(VcIcons.CHEVRON, x + w - 18.0F, y + h / 2.0F + 1.0F, 11.0F, MenuDraw.rgba(0xFFFFFF, 0.45F + 0.4F * hv));
         if (this.st.newsOpen) {
            float dw = Math.max(w, 340.0F);
            float dx = cx - dw / 2.0F, dy = y + h + 8.0F;
            float ia0 = this.ia, idy0 = this.idy;
            defer(() -> {
               this.ia = ia0;
               this.idy = idy0;
               int n = Math.min(items.length, 8);
               float dh = 20.0F + n * 26.0F;
               hot(Action.NEWS, dx, dy, dw, dh);
               glass(dx, dy, dw, dh, 14.0F, Math.min(0.95F, this.panel + 0.2F));
               for (int i = 0; i < n; i++) {
                  float iy = dy + 23.0F + i * 26.0F;
                  rr(dx + 18.0F, iy - 2.0F, 4.0F, 4.0F, 2.0F, 0xFF000000 | this.accent);
                  text(fit(items[i], size, dw - 48.0F), dx + 32.0F, iy, size, MenuDraw.rgba(0xFFFFFF, 0.88F), 0);
               }
               this.ia = 1.0F;
               this.idy = 0.0F;
            });
         }
         end();
      }

      boolean roomForNews(float leftUsed) {
         return MainMenuConfig.showNews && this.MW - 330.0F > leftUsed;
      }

      // ---- docks and bars

      void dock(List<Action> items, float bottomGap) {
         int n = items.size();
         float gap = 10.0F, th = 84.0F;
         float tw = Math.min(104.0F, (this.MW - 280.0F - 28.0F - (n - 1) * gap) / n);
         tw = Math.max(64.0F, tw);
         float w = n * tw + (n - 1) * gap + 28.0F, h = th + 24.0F;
         float x = this.MW / 2.0F - w / 2.0F, y = this.MH - h - bottomGap;
         begin(MenuEdits.BUTTONS);
         enter(3);
         glass(x, y, w, h, 18.0F, this.panel);
         for (int i = 0; i < n; i++) {
            enter(4 + i);
            button(items.get(i), x + 14.0F + i * (tw + gap), y + 12.0F, tw, th, 12.0F, VERT, 30.0F, 13.0F, false);
         }
         end();
      }

      // ---- the eight layouts

      /** Title top left with the version and splash under it. Returns the text's left edge. */
      float titleLeft(float x, float cy, float size) {
         enter(0);
         float tx = x, bottom = cy;
         if (MainMenuConfig.showTitle) {
            float[] tb = title(x, cy, size, 0);
            tx = tb[0] + 2.0F;
            bottom = cy + size * 0.62F;
         } else {
            bottom = cy - 30.0F;
         }
         enter(1);
         metaText(tx, bottom + 8.0F, 0);
         splash(tx, bottom + 34.0F, 14.0F * this.ts, 0, -0.045F);
         return tx;
      }

      /** Centered title with the splash tilted on its right end. Returns the bottom of the title block. */
      float titleCenter(float cy, float size) {
         enter(0);
         if (!MainMenuConfig.showTitle) {
            enter(1);
            splash(this.MW / 2.0F, cy, 15.0F * this.ts, 1, -0.05F);
            return cy + 10.0F;
         }
         float[] tb = title(this.MW / 2.0F, cy, size, 1);
         enter(1);
         splash(tb[1] - 6.0F, cy + size * 0.5F, 14.0F * this.ts, 1, -0.32F);
         return cy + size * 0.62F;
      }

      void layoutDock() {
         float tsize = 60.0F * this.tsz;
         float tx = titleLeft(52.0F, 88.0F, tsize);
         if (roomForNews(tx + 420.0F)) newsCard(this.MW - 322.0F, 84.0F, 300.0F);
         dock(mainActions(), 36.0F);
         if (MainMenuConfig.showCorner) cornerIcons(this.MH - 62.0F);
         copyright(this.MW / 2.0F, this.MH - 14.0F, 1);
         profile();
         clock();
      }

      void layoutCenter() {
         float bottom = titleCenter(100.0F, 52.0F * this.tsz);
         List<Action> all = mainActions();
         List<Action> top = new ArrayList<>(), low = new ArrayList<>();
         for (Action a : all) (a == Action.SINGLE || a == Action.MULTI || a == Action.REALMS ? top : low).add(a);
         float cw = 560.0F, ch = 230.0F;
         float cx = this.MW / 2.0F - cw / 2.0F, cy = Math.max(176.0F, bottom + 50.0F);
         begin(MenuEdits.BUTTONS);
         enter(2);
         glass(cx, cy, cw, ch, 18.0F, this.panel);
         float tw = (520.0F - (top.size() - 1) * 20.0F) / top.size();
         for (int i = 0; i < top.size(); i++) {
            enter(3 + i);
            button(top.get(i), cx + 20.0F + i * (tw + 20.0F), cy + 20.0F, tw, 130.0F, 14.0F, VERT, 36.0F, 15.0F, true);
         }
         float pw = (520.0F - (low.size() - 1) * 20.0F) / low.size();
         for (int i = 0; i < low.size(); i++) {
            enter(6 + i);
            button(low.get(i), cx + 20.0F + i * (pw + 20.0F), cy + 166.0F, pw, 44.0F, 10.0F, PILL, 18.0F, 14.0F, true);
         }
         end();
         if (MainMenuConfig.showCorner) iconRow(this.MW / 2.0F, cy + ch + 22.0F);
         enter(10);
         metaText(22.0F, this.MH - 16.0F, 0);
         copyright(this.MW - 22.0F, this.MH - 16.0F, 2);
         profile();
         clock();
      }

      void layoutSpotlight() {
         float bottom = titleCenter(92.0F, 58.0F * this.tsz);
         enter(1);
         metaText(this.MW / 2.0F, bottom + 22.0F, 1);
         newsStrip(this.MW / 2.0F, bottom + 42.0F);
         dock(mainActions(), 36.0F);
         if (MainMenuConfig.showCorner) cornerIcons(this.MH - 62.0F);
         copyright(this.MW / 2.0F, this.MH - 14.0F, 1);
         profile();
         clock();
      }

      void layoutGrid() {
         float bottom = titleCenter(96.0F, 54.0F * this.tsz);
         List<Action> items = mainActions();
         int n = items.size();
         int cols = n <= 4 ? 2 : 3, rows = (n + cols - 1) / cols;
         float tw = 172.0F, th = 112.0F, gap = 16.0F;
         float cw = cols * tw + (cols - 1) * gap + 48.0F, ch = rows * th + (rows - 1) * gap + 48.0F;
         float x = this.MW / 2.0F - cw / 2.0F, y = Math.max(164.0F, bottom + 46.0F);
         begin(MenuEdits.BUTTONS);
         enter(2);
         glass(x, y, cw, ch, 20.0F, this.panel);
         for (int i = 0; i < n; i++) {
            int row = i / cols, col = i % cols;
            int inRow = Math.min(cols, n - row * cols);
            float rowW = inRow * tw + (inRow - 1) * gap;
            float rx = this.MW / 2.0F - rowW / 2.0F;
            enter(3 + i);
            button(items.get(i), rx + col * (tw + gap), y + 24.0F + row * (th + gap), tw, th, 14.0F, VERT, 36.0F, 16.0F, true);
         }
         end();
         if (MainMenuConfig.showCorner) iconRow(this.MW / 2.0F, y + ch + 22.0F);
         enter(10);
         metaText(22.0F, this.MH - 16.0F, 0);
         copyright(this.MW - 22.0F, this.MH - 16.0F, 2);
         profile();
         clock();
      }

      void layoutTaskbar() {
         float tx = titleLeft(52.0F, 92.0F, 60.0F * this.tsz);
         if (roomForNews(tx + 420.0F)) newsCard(this.MW - 322.0F, 84.0F, 300.0F);
         float bh = 104.0F, by = this.MH - bh;
         enter(3);
         float ia0 = this.ia;
         MenuBackgrounds.glass(this.ctx, this.v, 0, X(by + this.idy), this.W, this.H, 0.0F, MenuDraw.rgba(0x0C0A14, Math.min(0.95F, this.panel + 0.1F) * this.ia), this.ia);
         float half = this.MW / 2.0F;
         int lineY = X(by + this.idy);
         MenuDraw.hgradient(this.ctx, 0, lineY, X(half), lineY + Math.max(1, X(2.0F)), MenuDraw.rgba(this.accent, 0.0F), MenuDraw.rgba(this.accent, 0.85F * ia0));
         MenuDraw.hgradient(this.ctx, X(half), lineY, this.W, lineY + Math.max(1, X(2.0F)), MenuDraw.rgba(this.accent, 0.85F * ia0), MenuDraw.rgba(this.accent, 0.0F));
         this.ctx.fillGradient(0, lineY - X(26.0F), this.W, lineY, 0, MenuDraw.rgba(this.accent, 0.1F * MainMenuConfig.glow / 100.0F * ia0));
         begin(MenuEdits.BUTTONS);
         List<Action> items = mainActions();
         int n = items.size();
         float gap = 8.0F, th = 84.0F;
         float tw = Math.max(64.0F, Math.min(104.0F, (this.MW - 280.0F - (n - 1) * gap) / n));
         float w = n * tw + (n - 1) * gap;
         for (int i = 0; i < n; i++) {
            enter(4 + i);
            button(items.get(i), this.MW / 2.0F - w / 2.0F + i * (tw + gap), by + 10.0F, tw, th, 12.0F, VERT, 30.0F, 13.0F, false);
         }
         end();
         if (MainMenuConfig.showCorner) cornerIcons(by + 32.0F);
         copyright(this.MW / 2.0F, by - 14.0F, 1);
         profile();
         clock();
      }

      void layoutBigPlay() {
         float bottom = titleCenter(96.0F, 54.0F * this.tsz);
         float cw = 640.0F, ch = 294.0F;
         float x = this.MW / 2.0F - cw / 2.0F, y = Math.max(160.0F, bottom + 40.0F);
         begin(MenuEdits.BUTTONS);
         enter(2);
         glass(x, y, cw, ch, 20.0F, this.panel);
         enter(3);
         hero(Action.SINGLE, x + 24.0F, y + 24.0F, 300.0F, 182.0F);
         float sx = x + 24.0F + 300.0F + 16.0F, sw = cw - 24.0F - 300.0F - 16.0F - 24.0F;
         if (MainMenuConfig.showRealms) {
            enter(4);
            sideTile(Action.MULTI, sx, y + 24.0F, sw, 83.0F);
            enter(5);
            sideTile(Action.REALMS, sx, y + 24.0F + 99.0F, sw, 83.0F);
         } else {
            enter(4);
            sideTile(Action.MULTI, sx, y + 24.0F, sw, 182.0F);
         }
         List<Action> low = new ArrayList<>();
         if (MainMenuConfig.showMods && modsAvailable()) low.add(Action.MODS);
         low.add(Action.OPTIONS);
         low.add(Action.QUIT);
         float pw = (592.0F - (low.size() - 1) * 12.0F) / low.size();
         for (int i = 0; i < low.size(); i++) {
            enter(6 + i);
            button(low.get(i), x + 24.0F + i * (pw + 12.0F), y + 224.0F, pw, 46.0F, 12.0F, PILL, 18.0F, 14.0F, true);
         }
         end();
         if (MainMenuConfig.showCorner) iconRow(this.MW / 2.0F, y + ch + 22.0F);
         enter(10);
         metaText(22.0F, this.MH - 16.0F, 0);
         copyright(this.MW - 22.0F, this.MH - 16.0F, 2);
         profile();
         clock();
      }

      /** Where a hovered box moves to: {x, y, w, h}. */
      float[] hoverBox(float x, float y, float w, float h, float hv) {
         switch (MainMenuConfig.hoverStyle) {
            case 0:
               return new float[]{x, y - 5.0F * hv, w, h};
            case 2: {
               float gx = w * 0.03F * hv, gy = h * 0.03F * hv;
               return new float[]{x - gx, y - gy, w + gx * 2.0F, h + gy * 2.0F};
            }
            case 3:
               return new float[]{x + 6.0F * hv, y, w, h};
            default:
               return new float[]{x, y, w, h};
         }
      }

      void hoverFrame(float[] b, float r, float hv, int hue, float baseFill) {
         int style = MainMenuConfig.hoverStyle;
         float glowAmt = MainMenuConfig.glow / 100.0F;
         if (hv > 0.01F && glowAmt > 0.0F) {
            float in = r * 0.3F;
            glowR(b[0] + in, b[1] + in, b[2] - in * 2.0F, b[3] - in * 2.0F, style == 1 ? 26.0F : 14.0F, MenuDraw.rgba(hue, (style == 1 ? 0.6F : 0.28F) * hv * glowAmt));
         }
         rr(b[0], b[1], b[2], b[3], r, MenuDraw.lerp(MenuDraw.rgba(hue, baseFill), MenuDraw.rgba(hue, style == 4 ? 0.5F : baseFill + 0.12F), hv));
         outline(b[0], b[1], b[2], b[3], r, 1.0F, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.08F), MenuDraw.rgba(hue, 0.25F + 0.75F * MainMenuConfig.border / 100.0F), hv));
      }

      void hero(Action a, float x, float y, float w, float h) {
         boolean on = hot(a, x, y, w, h);
         float hv = anim(a, on);
         float[] b = hoverBox(x, y, w, h, hv);
         hoverFrame(b, 16.0F, hv, this.accent, 0.12F);
         bloom(b[0] + b[2] * 0.25F, b[1] + b[3] * 0.3F, b[2] * 0.5F, b[3] * 0.5F, MenuDraw.rgba(this.accent, 0.12F + 0.12F * hv));
         boolean showIcon = MainMenuConfig.labels != 2;
         if (showIcon) icon(a.icon, b[0] + 48.0F, b[1] + 50.0F, 48.0F * this.is, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.95F), 0xFF000000 | this.accent, hv));
         float lsz = 24.0F * this.ts;
         text(fit(a.label, lsz, b[2] - 90.0F), b[0] + 24.0F, b[1] + b[3] - 62.0F, lsz, 0xFFFFFFFF, 0);
         text(fit(a.sub, 13.0F * this.ts, b[2] - 90.0F), b[0] + 24.0F, b[1] + b[3] - 36.0F, 13.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.6F), 0);
         float pcx = b[0] + b[2] - 42.0F, pcy = b[1] + b[3] - 42.0F;
         float pr = 18.0F * (1.0F + 0.12F * hv);
         if (hv > 0.01F) dot(pcx, pcy, pr + 6.0F * hv, MenuDraw.rgba(this.accent, 0.25F * hv));
         dot(pcx, pcy, pr, 0xFF000000 | this.accent);
         icon(VcIcons.PLAY, pcx + 1.5F, pcy, pr * 0.9F, 0xFF0C0A14);
      }

      void sideTile(Action a, float x, float y, float w, float h) {
         boolean on = hot(a, x, y, w, h);
         float hv = anim(a, on);
         float[] b = hoverBox(x, y, w, h, hv);
         hoverFrame(b, 14.0F, hv, 0xFFFFFF, 0.05F);
         if (hv > 0.01F) outline(b[0], b[1], b[2], b[3], 14.0F, 1.0F, MenuDraw.rgba(this.accent, hv));
         float cy = b[1] + b[3] / 2.0F;
         float tx = b[0] + 20.0F;
         if (MainMenuConfig.labels != 2) {
            icon(a.icon, b[0] + 34.0F, cy, 28.0F * this.is, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.92F), 0xFF000000 | this.accent, hv));
            tx = b[0] + 62.0F;
         }
         text(fit(a.label, 17.0F * this.ts, b[2] - (tx - b[0]) - 34.0F), tx, cy - 9.0F, 17.0F * this.ts, 0xFFFFFFFF, 0);
         text(fit(a.sub, 12.0F * this.ts, b[2] - (tx - b[0]) - 34.0F), tx, cy + 11.0F, 12.0F * this.ts, MenuDraw.rgba(0xFFFFFF, 0.55F), 0);
         chevronRight(b[0] + b[2] - 20.0F + 3.0F * hv, cy, 10.0F, MenuDraw.rgba(0xFFFFFF, 0.3F + 0.5F * hv));
      }

      void layoutIconDock() {
         float size = 80.0F * this.tsz;
         float bottom = titleCenter(196.0F, size);
         enter(1);
         metaText(this.MW / 2.0F, bottom + 26.0F, 1);
         newsStrip(this.MW / 2.0F, bottom + 46.0F);
         List<Action> items = mainActions();
         int n = items.size();
         float s = 64.0F, gap = 14.0F;
         float w = n * s + (n - 1) * gap + 28.0F, h = 92.0F;
         float x = this.MW / 2.0F - w / 2.0F, y = this.MH - h - 52.0F;
         begin(MenuEdits.BUTTONS);
         enter(3);
         glass(x, y, w, h, 22.0F, this.panel);
         for (int i = 0; i < n; i++) {
            enter(4 + i);
            Action a = items.get(i);
            float bx = x + 14.0F + i * (s + gap), by = y + 14.0F;
            boolean on = hot(a, bx, by, s, s);
            float hv = anim(a, on);
            grow(bx, by, bx + s, by + s + 9.0F);
            boolean tk = this.track;
            this.track = false;
            float sz = s + 12.0F * hv;
            float lift = 14.0F * hv;
            float cx = bx + s / 2.0F;
            float top = by + s - sz - lift;
            boolean quit = a == Action.QUIT && MainMenuConfig.quitRed;
            int hue = quit ? QUIT_RED : this.accent;
            float glowAmt = MainMenuConfig.glow / 100.0F;
            if (hv > 0.01F && glowAmt > 0.0F) glowR(cx - sz / 2.0F + 4.0F, top + 4.0F, sz - 8.0F, sz - 8.0F, 18.0F, MenuDraw.rgba(hue, 0.45F * hv * glowAmt));
            rr(cx - sz / 2.0F, top, sz, sz, 16.0F, MenuDraw.lerp(quit ? MenuDraw.rgba(QUIT_RED, 0.1F) : MenuDraw.rgba(0xFFFFFF, 0.07F), MenuDraw.rgba(hue, 0.24F), hv));
            outline(cx - sz / 2.0F, top, sz, sz, 16.0F, 1.0F, MenuDraw.lerp(MenuDraw.rgba(0xFFFFFF, 0.09F), MenuDraw.rgba(hue, 0.4F + 0.6F * MainMenuConfig.border / 100.0F), hv));
            int col = MenuDraw.lerp(quit ? MenuDraw.rgba(QUIT_RED, 0.9F) : MenuDraw.rgba(0xFFFFFF, 0.92F), 0xFF000000 | hue, hv);
            if (MainMenuConfig.labels == 2) {
               text(fit(a.shortLabel, 12.0F * this.ts, sz - 8.0F), cx, top + sz / 2.0F, 12.0F * this.ts, col, 1);
            } else {
               icon(a.icon, cx, top + sz / 2.0F, sz * 0.48F * this.is, col);
            }
            if (MainMenuConfig.labels != 2) tooltip(a.label, cx, top - 6.0F, hv);
            dot(cx, by + s + 7.0F, 2.0F, MenuDraw.rgba(hue, 0.25F + 0.75F * hv));
            this.track = tk;
         }
         end();
         if (MainMenuConfig.showCorner) cornerIcons(this.MH - 62.0F);
         copyright(this.MW / 2.0F, this.MH - 14.0F, 1);
         profile();
         clock();
      }

      void layoutSidebar() {
         float sw = 300.0F;
         enter(0);
         float ia0 = this.ia;
         float ox = -40.0F * (1.0F - ia0);
         MenuBackgrounds.glass(this.ctx, this.v, X(ox), 0, X(ox + sw), this.H, 0.0F, MenuDraw.rgba(0x0C0A14, Math.min(0.95F, this.panel + 0.14F) * ia0), ia0);
         int ex = X(ox + sw);
         this.ctx.fill(ex - Math.max(1, X(1.0F)), 0, ex, this.H, MenuDraw.rgba(this.accent, 0.5F * ia0));
         MenuDraw.hgradient(this.ctx, ex, 0, ex + X(22.0F), this.H, MenuDraw.rgba(this.accent, 0.12F * MainMenuConfig.glow / 100.0F * ia0), MenuDraw.rgba(this.accent, 0.0F));
         this.ctx.fillGradient(X(ox), 0, ex, X(130.0F), MenuDraw.rgba(this.accent, 0.08F * ia0), 0);

         float tsize = 30.0F * this.tsz;
         float tx = 26.0F + ox;
         if (MainMenuConfig.showTitle) {
            begin(MenuEdits.TITLE);
            if (MainMenuConfig.showLogo) {
               logo(26.0F + ox, 34.0F, 46.0F);
               tx = 86.0F + ox;
            }
            titleText(fit(MainMenuConfig.titleText, tsize, sw - (tx - ox) - 16.0F), tx, 52.0F, tsize);
            end();
         }
         metaText(tx + 1.0F, 75.0F, 0);
         splash(28.0F + ox, 112.0F, 13.0F * this.ts, 0, -0.04F);

         begin(MenuEdits.BUTTONS);
         float y = 150.0F;
         int i = 0;
         for (Action a : mainActions()) {
            if (a == Action.QUIT) {
               enter(3 + i);
               rr(20.0F + ox, y + 4.0F, 260.0F, 1.0F, 0.0F, MenuDraw.rgba(0xFFFFFF, 0.08F));
               y += 13.0F;
            }
            enter(3 + i++);
            button(a, 20.0F + ox, y, 260.0F, 46.0F, 10.0F, ROW, 20.0F, 15.0F, true);
            if (a == Action.MODS) {
               String c = String.valueOf(modCount());
               float bw = Math.max(38.0F, tw(c, 11.0F) + 16.0F);
               float bx = 20.0F + ox + 260.0F - 36.0F - bw;
               rr(bx, y + 13.0F, bw, 20.0F, 10.0F, MenuDraw.rgba(this.accent, 0.22F));
               text(c, bx + bw / 2.0F, y + 23.0F, 11.0F, 0xFF000000 | this.accent, 1);
            }
            y += 54.0F;
         }
         end();
         if (MainMenuConfig.showCorner) {
            enter(9);
            Action[] row = {Action.LANG, Action.ACCESS, Action.MENU, Action.CLIENT};
            float iy = Math.max(y + 10.0F, this.MH - 76.0F);
            for (int k = 0; k < row.length; k++) cornerBtn(row[k], k, 20.0F + ox + k * 50.0F, iy);
         }
         if (roomForNews(sw + 360.0F)) newsCard(this.MW - 322.0F, 84.0F, 300.0F);
         copyright(this.MW - 22.0F, this.MH - 16.0F, 2);
         profile();
         clock();
      }
   }
}
