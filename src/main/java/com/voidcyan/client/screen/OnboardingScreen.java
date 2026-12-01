package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CrosshairStyle;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.Minimap;
import com.voidcyan.client.module.Onboarding;
import com.voidcyan.client.util.ClientFonts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * The first-launch tour: three questions (what kind of player, what you care about, which modules you want for that kind
 * of player), one font for everything, then a short tour of the parts you picked, each with a live preview you can change.
 */
public class OnboardingScreen extends Screen {
   private static final int WELCOME = 0, TYPE = 1, INTEREST = 2, PICKS = 3, MENUS = 4, PLAYER_FX = 5, AURA = 6, CROSSHAIR = 7, HUD = 8, DONE = 9, FONT = 10;
   private static final String[][] TYPES = {
      {"Crystal PvP", "Totems, anchors, fast fights"},
      {"Sword & Mace PvP", "Duels, combos, reach"},
      {"Survival & Building", "Exploring, farming, building"},
      {"Just Chilling", "A bit of everything"}
   };
   private static final Item[] TYPE_ICONS = {Items.END_CRYSTAL, Items.MACE, Items.GRASS_BLOCK, Items.CAKE};
   private static final String[][] INTERESTS = {
      {"The Menus", "How the client looks and feels"},
      {"Effects On Players", "Auras, circles and hit effects"},
      {"Your Own Screen", "Crosshair and HUD info"},
      {"All Of It", "Show me everything"}
   };
   private static final Item[] INTEREST_ICONS = {Items.PAINTING, Items.AMETHYST_SHARD, Items.SPYGLASS, Items.NETHER_STAR};
   /** Question 3, per kind of player: module name, then a few words on what it shows. */
   private static final String[][][] PICKS_BY_TYPE = {
      {
         {"Totem Counter", "Totems left, in view"},
         {"Supplies HUD", "Pearls, gaps, crystals"},
         {"Totem Pop Notifier", "Pop-up when one pops"},
         {"Target HUD", "Their health and pops"},
         {"Armor Status", "Armor durability"},
         {"Name Tag Items", "Their gear over their name"}
      },
      {
         {"CPS Counter", "Clicks per second"},
         {"Keystrokes", "The keys you press"},
         {"Combo Counter", "Hits in a row"},
         {"Reach Display", "How far you hit"},
         {"Target HUD", "Their health and armor"},
         {"Hit Color", "Clearer hit flashes"}
      },
      {
         {"Coordinates", "Where you are"},
         {"Minimap", "A map in the corner"},
         {"Waypoints", "Save places, find them"},
         {"Fullbright", "See in dark caves"},
         {"Block Indicator", "Outlines your block"},
         {"Zoom", "Zoom in with a key"}
      },
      {
         {"FPS Counter", "How smooth it runs"},
         {"Coordinates", "Where you are"},
         {"Zoom", "Zoom in with a key"},
         {"Potion Status", "Effects and timers"},
         {"Armor Status", "Armor durability"},
         {"IRL Clock", "The real time"}
      }
   };
   private static final String[] THEMES = {"Cyan", "Ice Blue", "Blue", "Purple", "Lavender", "Magenta", "Pink", "Rose", "Red", "Orange", "Gold", "Lime", "Mint", "White", "Rainbow"};
   private static final int[] THEME_RGB = {0x00FFFF, 0x87CEFA, 0x1E90FF, 0x9333EA, 0xB482F0, 0xFF00FF, 0xFF69B4, 0xFF3366, 0xFF1E1E, 0xFF8C00, 0xFFD700, 0x32CD32, 0x40E0D0, 0xFFFFFF, -1};
   private static final String[] COLOR_MODES = {"1 COLOR", "2 COLORS", "RAINBOW", "HEALTH"};
   private static final String[] COLOR_MODE_LABELS = {"1 Color", "2 Colors", "Rainbow", "Health"};
   private static final String[] CROSSHAIRS = {"Cross", "Dot", "Circle"};
   private static final String[] CROSSHAIR_COLORS = {"White", "Cyan", "Lime", "Red", "Pink", "Yellow"};
   private static final int[] CROSSHAIR_RGB = {0xFFFFFF, 0x00FFFF, 0x32CD32, 0xFF3B3B, 0xFF69B4, 0xFFE14D};
   private static final String[] HUD_MODULES = {"FPS Counter", "CPS Counter", "Keystrokes", "Armor Status", "Potion Status", "Coordinates"};
   private static final String[] MOCK_MODULES = {"Keystrokes", "Zoom", "Fullbright", "Hit Color", "Armor Status", "Coordinates"};
   private static final Item[] MOCK_ICONS = {Items.FEATHER, Items.SPYGLASS, Items.TORCH, Items.REDSTONE, Items.IRON_CHESTPLATE, Items.COMPASS};
   private static final boolean[] MOCK_ON = {true, false, true, true, false, true};
   private static final int PAD = 18;
   /** Smallest card the pages are laid out for; on a smaller window the whole tour is scaled down to fit instead of squeezed. */
   private static final int MIN_W = 500, MIN_H = 280;
   private static final java.time.format.DateTimeFormatter CLOCK = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH);

   private record Hit(int x, int y, int w, int h, Runnable run) {
   }

   private final Screen parent;
   private final List<Integer> pages = new ArrayList<>();
   private final List<Hit> hits = new ArrayList<>();
   private final Map<String, Float> anims = new HashMap<>();
   private final List<String> turnedOn = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private boolean[] picked = new boolean[0];
   private int index, type = -1, interest = -1, slide = 1;
   private long pageStart = System.currentTimeMillis(), lastFrame = System.currentTimeMillis();
   private float dt;
   private boolean finished;
   private int mx, my;
   /** Scale the tour is drawn at (1 unless the window is too small for it); mouse positions are divided by it. */
   private float fit = 1.0F;

   public OnboardingScreen(Screen parent) {
      super(Text.literal("Welcome to VoidCyan"));
      this.parent = parent;
      if (Onboarding.playerType >= 0 && Onboarding.playerType < TYPES.length) this.setType(Onboarding.playerType);
      if (Onboarding.interest >= 0 && Onboarding.interest < INTERESTS.length) this.interest = Onboarding.interest;
      this.rebuildPages();
   }

   // ---- Flow ----------------------------------------------------------------------------------------------------

   private void setType(int t) {
      this.type = t;
      this.picked = new boolean[PICKS_BY_TYPE[t].length];
      java.util.Arrays.fill(this.picked, true);
   }

   private void rebuildPages() {
      this.pages.clear();
      this.pages.add(WELCOME);
      this.pages.add(TYPE);
      this.pages.add(INTEREST);
      this.pages.add(PICKS);
      this.pages.add(FONT);
      switch (this.interest) {
         case 0 -> this.pages.add(MENUS);
         case 1 -> {
            this.pages.add(PLAYER_FX);
            this.pages.add(AURA);
         }
         case 2 -> {
            this.pages.add(CROSSHAIR);
            this.pages.add(HUD);
         }
         case 3 -> this.pages.addAll(List.of(MENUS, PLAYER_FX, AURA, CROSSHAIR, HUD));
         default -> {
         }
      }
      this.pages.add(DONE);
      this.index = MathHelper.clamp(this.index, 0, this.pages.size() - 1);
   }

   private int page() {
      return this.pages.get(this.index);
   }

   private boolean canNext() {
      int p = this.page();
      return p == TYPE ? this.type >= 0 : p != INTEREST || this.interest >= 0;
   }

   private void next() {
      if (!this.canNext()) return;
      if (this.page() == PICKS) this.applyPicks();
      if (this.index >= this.pages.size() - 1) this.finish();
      else this.go(this.index + 1, 1);
   }

   private void back() {
      if (this.index > 0) this.go(this.index - 1, -1);
   }

   private void go(int i, int dir) {
      this.index = i;
      this.slide = dir;
      this.pageStart = System.currentTimeMillis();
   }

   private int pendingPicks() {
      if (this.type < 0) return 0;
      int n = 0;
      String[][] list = PICKS_BY_TYPE[this.type];
      for (int i = 0; i < list.length; i++) if (this.picked[i] && !isOn(list[i][0])) n++;
      return n;
   }

   /** Turns on the checked starter modules that are still off. */
   private void applyPicks() {
      if (this.type < 0) return;
      String[][] list = PICKS_BY_TYPE[this.type];
      boolean popToasts = false;
      for (int i = 0; i < list.length; i++) {
         String name = list[i][0];
         if (this.picked[i] && name.equals("Totem Pop Notifier")) popToasts = true;
         if (this.picked[i] && !isOn(name)) {
            VoidCyanClient.toggleModule(name);
            if (isOn(name) && !this.turnedOn.contains(name)) this.turnedOn.add(name);
         }
      }
      // The pop notifier shows up as a notification, so those have to be on for it to show anything
      if (popToasts && VoidCyanClient.isTotemPopNotifierEnabled && !VoidCyanClient.isNotificationsEnabled) {
         VoidCyanClient.isNotificationsEnabled = true;
         if (!this.turnedOn.contains("Notifications")) this.turnedOn.add("Notifications");
      }
      VoidCyanClient.markConfigDirty();
   }

   /** A module switch from the tour pages. */
   private void toggle(String name) {
      VoidCyanClient.toggleModule(name);
      if (isOn(name)) {
         if (!this.turnedOn.contains(name)) this.turnedOn.add(name);
      } else {
         this.turnedOn.remove(name);
      }
      VoidCyanClient.markConfigDirty();
   }

   private void finish() {
      if (this.finished) return;
      this.finished = true;
      Onboarding.finish(this.type, this.interest);
      VoidCyanClient.markConfigDirty();
      VoidCyanClient.saveConfig();
      if (this.client != null) this.client.setScreen(this.parent);
   }

   @Override
   public void close() {
      this.finish();
   }

   static boolean isOn(String name) {
      return switch (name) {
         case "Totem Counter" -> VoidCyanClient.isTotemCounterEnabled;
         case "Totem Pop Notifier" -> VoidCyanClient.isTotemPopNotifierEnabled;
         case "Hit Color" -> VoidCyanClient.isHitColorEnabled;
         case "Target HUD" -> VoidCyanClient.isTargetHudEnabled;
         case "Armor Status" -> VoidCyanClient.isArmorStatusEnabled;
         case "CPS Counter" -> VoidCyanClient.isCpsEnabled;
         case "Keystrokes" -> VoidCyanClient.isKeystrokesEnabled;
         case "Combo Counter" -> VoidCyanClient.isComboCounterEnabled;
         case "Reach Display" -> VoidCyanClient.isReachDisplayEnabled;
         case "Coordinates" -> VoidCyanClient.isCoordinatesEnabled;
         case "Minimap" -> Minimap.enabled;
         case "Waypoints" -> VoidCyanClient.isWaypointsEnabled;
         case "Fullbright" -> VoidCyanClient.isFullbrightEnabled;
         case "Block Indicator" -> VoidCyanClient.isBlockIndicatorEnabled;
         case "Zoom" -> VoidCyanClient.isZoomEnabled;
         case "FPS Counter" -> VoidCyanClient.isFpsCounterEnabled;
         case "Potion Status" -> VoidCyanClient.isPotionStatusEnabled;
         case "Supplies HUD" -> com.voidcyan.client.module.SuppliesHud.enabled;
         case "Name Tag Items" -> VoidCyanClient.isNameTagItemsEnabled;
         case "IRL Clock" -> VoidCyanClient.isIrlClockEnabled;
         case "Notifications" -> VoidCyanClient.isNotificationsEnabled;
         case "Player Effect" -> VoidCyanClient.isPlayerEffectEnabled;
         case "Attack Aura" -> VoidCyanClient.attackIndicatorEnabled;
         case "Custom Crosshair" -> VoidCyanClient.isCustomCrosshairEnabled;
         default -> false;
      };
   }

   /** Dev test (UiShotTest): answers the questions and jumps to a page, with the slide-in already done. */
   void uiTestGo(int type, int interest, int pageIndex) {
      if (type >= 0 && type != this.type) this.setType(type);
      this.interest = interest;
      this.rebuildPages();
      this.index = Math.min(pageIndex, this.pages.size() - 1);
      this.slide = 1;
      this.pageStart = 0L;
   }

   // ---- Input ---------------------------------------------------------------------------------------------------

   private void clickSound() {
      if (this.client != null) this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
   }

   private void hit(int x, int y, int w, int h, Runnable run) {
      this.hits.add(new Hit(x, y, w, h, run));
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0) {
         double cx = click.x() / this.fit, cy = click.y() / this.fit;
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (GuiStyle.inRect(cx, cy, h.x(), h.y(), h.w(), h.h())) {
               this.clickSound();
               h.run().run();
               return true;
            }
         }
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (key == 257 || key == 335 || key == 262) {
         this.next();
         return true;
      }
      if (key == 263) {
         this.back();
         return true;
      }
      return super.keyPressed(input);
   }

   // ---- Frame ---------------------------------------------------------------------------------------------------

   private float anim(String key, boolean on) {
      float target = on ? 1.0F : 0.0F;
      float v = this.anims.getOrDefault(key, target);
      v += (target - v) * Math.min(1.0F, this.dt * 14.0F);
      if (Math.abs(target - v) < 0.01F) v = target;
      this.anims.put(key, v);
      return v;
   }

   private static int fade(int argb, float a) {
      int al = Math.max(5, Math.round((argb >>> 24) * MathHelper.clamp(a, 0.0F, 1.0F)));
      return al << 24 | argb & 0xFFFFFF;
   }

   /** Centered text without a shadow (a shadow doubles dark text on the bright buttons and chips). */
   private static void center(DrawContext c, TextRenderer tr, String s, int cx, int y, int argb) {
      c.drawText(tr, s, cx - tr.getWidth(s) / 2, y, argb, false);
   }

   private static boolean bright(int rgb) {
      return ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10 > 170;
   }

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      super.render(c, mouseX, mouseY, delta);
      long now = System.currentTimeMillis();
      this.dt = Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
      this.lastFrame = now;
      // A small window: draw the whole tour smaller, so every page keeps the layout it was made for
      this.fit = Math.min(1.0F, Math.min(this.width / (float)(MIN_W + 24), this.height / (float)(MIN_H + 24)));
      int sw = (int)(this.width / this.fit), sh = (int)(this.height / this.fit);
      this.mx = (int)Math.floor(mouseX / this.fit);
      this.my = (int)Math.floor(mouseY / this.fit);
      this.hits.clear();
      TextRenderer tr = this.textRenderer;
      int prgb = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      c.getMatrices().pushMatrix();
      c.getMatrices().scale(this.fit, this.fit);

      float open = MathHelper.clamp((now - this.opened) / 260.0F, 0.0F, 1.0F);
      float openE = 1.0F - (1.0F - open) * (1.0F - open) * (1.0F - open);
      int cw = Math.min(520, sw - 24), ch = Math.min(318, sh - 24);
      int x = (sw - cw) / 2, y = (sh - ch) / 2 + Math.round((1.0F - openE) * 10.0F);
      GuiStyle.roundedRect(c, x + 2, y + 5, cw, ch, 12, fade(0x55000000, openE));
      GuiStyle.roundedRect(c, x, y, cw, ch, 12, fade(0xF40D0F15, openE));
      GuiStyle.roundedOutline(c, x, y, cw, ch, 12, fade(0x22FFFFFF, openE));
      c.fill(x + 12, y, x + cw - 12, y + 1, fade(0x50000000 | prgb, openE));

      int page = this.page();
      float k = MathHelper.clamp((now - this.pageStart) / 240.0F, 0.0F, 1.0F);
      float e = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
      float a = Math.min(openE, 0.25F + 0.75F * e);
      int off = Math.round((1.0F - e) * 16.0F * this.slide);
      int left = x + PAD + off, top = y + PAD, inner = cw - PAD * 2;

      // Header: kicker, title, subtitle
      c.drawText(tr, this.kicker(page), left, top, fade(0xFF000000 | GuiStyle.blend(prgb, 0xFFFFFF, 0.2F), a), false);
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(left, top + 13);
      m.scale(1.5F, 1.5F);
      c.drawText(tr, this.title(page), 0, 0, fade(0xFFF3F5F9, a), false);
      m.popMatrix();
      List<OrderedText> sub = tr.wrapLines(StringVisitable.plain(this.subtitle(page)), inner);
      for (int i = 0; i < Math.min(2, sub.size()); i++) c.drawText(tr, sub.get(i), left, top + 32 + i * 10, fade(0xFF9AA0AC, a), false);

      int cy = top + 58, contentH = y + ch - PAD - 20 - 10 - cy;
      switch (page) {
         case WELCOME -> this.welcome(c, tr, left, cy, inner, contentH, prgb, a);
         case TYPE -> this.tiles(c, tr, left, cy, inner, contentH, TYPES, TYPE_ICONS, this.type, i -> {
            if (i != this.type) this.setType(i);
         }, prgb, a);
         case INTEREST -> this.tiles(c, tr, left, cy, inner, contentH, INTERESTS, INTEREST_ICONS, this.interest, i -> {
            this.interest = i;
            this.rebuildPages();
         }, prgb, a);
         case PICKS -> this.picks(c, tr, left, cy, inner, contentH, prgb, a);
         case FONT -> this.fontPage(c, tr, left, cy, inner, contentH, prgb, a);
         case MENUS -> this.menus(c, tr, left, cy, inner, contentH, prgb, a);
         case PLAYER_FX -> this.playerFx(c, tr, left, cy, inner, contentH, prgb, a);
         case AURA -> this.aura(c, tr, left, cy, inner, contentH, prgb, a);
         case CROSSHAIR -> this.crosshair(c, tr, left, cy, inner, contentH, prgb, a);
         case HUD -> this.hud(c, tr, left, cy, inner, contentH, prgb, a);
         default -> this.done(c, tr, left, cy, inner, contentH, prgb, a);
      }

      this.footer(c, tr, x, y + ch - PAD - 20, cw, prgb, openE);
      c.getMatrices().popMatrix();
   }

   private String kicker(int page) {
      return switch (page) {
         case WELCOME -> "FIRST LAUNCH";
         case TYPE -> "QUESTION 1 OF 3";
         case INTEREST -> "QUESTION 2 OF 3";
         case PICKS -> "QUESTION 3 OF 3";
         case DONE -> "ALL DONE";
         default -> "TOUR  " + (this.index - 3) + " OF " + (this.pages.size() - 5);
      };
   }

   private String title(int page) {
      return switch (page) {
         case WELCOME -> "Welcome to VoidCyan";
         case TYPE -> "What kind of player are you?";
         case INTEREST -> "What do you care about most?";
         case PICKS -> this.type >= 0 ? "Want these for " + TYPES[this.type][0] + "?" : "Want these?";
         case FONT -> "Pick a font";
         case MENUS -> "Make the menus yours";
         case PLAYER_FX -> "Player Effect";
         case AURA -> "Attack Aura";
         case CROSSHAIR -> "Crosshair";
         case HUD -> "Your HUD";
         default -> "You're all set";
      };
   }

   private String subtitle(int page) {
      return switch (page) {
         case WELCOME -> "A few quick questions, then a short tour with live previews. It takes about a minute, and you can skip at any time.";
         case TYPE -> "Next you'll see modules made for it, and pick the ones you want.";
         case INTEREST -> "The tour will show you that part first. Everything else is in the menu.";
         case PICKS -> "Click a card to turn it on or off. You can change this later.";
         case FONT -> "One font for menus, chat and the HUD. The tour switches as you click.";
         case MENUS -> "Pick a menu style and a theme color. The preview updates as you click.";
         case PLAYER_FX -> "A circle under your feet, rings when you jump, and particles when you hit. Everyone sees it on you in your game.";
         case AURA -> "Marks whoever you're fighting. Try a few styles: the preview shows it on your own skin.";
         case CROSSHAIR -> "A cleaner crosshair in the style and color you like.";
         case HUD -> "Small info on your screen. Turn on what you want to see, then move it in the HUD editor.";
         default -> "Everything here can be changed later in the menu.";
      };
   }

   // ---- Footer --------------------------------------------------------------------------------------------------

   private void footer(DrawContext c, TextRenderer tr, int x, int fy, int cw, int prgb, float a) {
      int page = this.page();
      if (page != DONE) {
         String skip = "Skip tour";
         int sw = tr.getWidth(skip);
         boolean hov = GuiStyle.inRect(this.mx, this.my, x + PAD - 2, fy + 2, sw + 4, 16);
         c.drawText(tr, skip, x + PAD, fy + 6, fade(hov ? 0xFFE6E8EE : 0xFF7D838F, a), false);
         this.hit(x + PAD - 2, fy + 2, sw + 4, 16, this::finish);
      }

      // Step dots
      int n = this.pages.size(), gap = 4, cur = 14, dot = 5;
      int total = (n - 1) * (dot + gap) + cur;
      int dx = x + cw / 2 - total / 2, dy = fy + 8;
      for (int i = 0; i < n; i++) {
         if (i == this.index) {
            GuiStyle.roundedRect(c, dx, dy, cur, dot, 2, fade(0xFF000000 | prgb, a));
            dx += cur + gap;
         } else {
            GuiStyle.roundedRect(c, dx, dy, dot, dot, 2, fade(i < this.index ? 0x70FFFFFF : 0x26FFFFFF, a));
            dx += dot + gap;
         }
      }

      String label = switch (page) {
         case WELCOME -> "Let's go";
         case PICKS -> this.pendingPicks() > 0 ? "Turn on " + this.pendingPicks() : "Next";
         case DONE -> this.parent instanceof TitleScreen ? "Start playing" : "Done";
         default -> "Next";
      };
      boolean enabled = this.canNext();
      int bw = tr.getWidth(label) + 26, bx = x + cw - PAD - bw;
      boolean hov = enabled && GuiStyle.inRect(this.mx, this.my, bx, fy, bw, 20);
      int fill = enabled ? GuiStyle.blend(prgb, 0xFFFFFF, hov ? 0.18F : 0.0F) : 0x2A2D35;
      GuiStyle.roundedRect(c, bx, fy, bw, 20, 6, fade(0xFF000000 | fill, a));
      int fg = !enabled ? 0xFF6E747F : bright(prgb) ? 0xFF14161D : 0xFFFFFFFF;
      c.drawText(tr, label, bx + 13, fy + 6, fade(fg, a), false);
      if (enabled) this.hit(bx, fy, bw, 20, this::next);

      if (this.index > 0) {
         String back = "Back";
         int kw = tr.getWidth(back) + 22, kx = bx - kw - 6;
         boolean khov = GuiStyle.inRect(this.mx, this.my, kx, fy, kw, 20);
         GuiStyle.roundedRect(c, kx, fy, kw, 20, 6, fade(khov ? 0x1CFFFFFF : 0x0CFFFFFF, a));
         GuiStyle.roundedOutline(c, kx, fy, kw, 20, 6, fade(0x26FFFFFF, a));
         c.drawText(tr, back, kx + 11, fy + 6, fade(0xFFC8CCD4, a), false);
         this.hit(kx, fy, kw, 20, this::back);
      }
   }

   // ---- Pages ---------------------------------------------------------------------------------------------------

   private void welcome(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int logo = 40;
      float t = (System.currentTimeMillis() - this.opened) / 1000.0F;
      EffectPreview.sprite(c, com.voidcyan.client.cosmetic.CosmeticTextures.glow(), x + w / 2.0F, y + 4 + logo / 2.0F, logo * 1.3F, logo * 1.3F, 0.0F,
         EffectPreview.argb(prgb, (0.16F + 0.05F * MathHelper.sin(t * 2.0F)) * a));
      GuiStyle.drawLogo(c, x + w / 2 - logo / 2, y + 4, logo, prgb, a);
      String[][] steps = {
         {"1", "What kind of player you are", "Then pick the modules you want for it"},
         {"2", "What you care about most", "The menus, effects on players, or your own screen"},
         {"3", "A font and a quick tour", "Live previews you can change right there"}
      };
      int rw = Math.min(310, w), rx = x + (w - rw) / 2, ry = y + logo + 18;
      for (int i = 0; i < steps.length; i++) {
         int yy = ry + i * 32;
         GuiStyle.roundedRect(c, rx, yy, 20, 20, 10, fade(0x26000000 | prgb, a));
         center(c, tr, steps[i][0], rx + 10, yy + 6, fade(0xFF000000 | GuiStyle.blend(prgb, 0xFFFFFF, 0.3F), a));
         c.drawText(tr, steps[i][1], rx + 30, yy + 1, fade(0xFFEDEFF4, a), false);
         c.drawText(tr, tr.trimToWidth(steps[i][2], rw - 30), rx + 30, yy + 12, fade(0xFF8B919C, a), false);
      }
   }

   private void tiles(DrawContext c, TextRenderer tr, int x, int y, int w, int h, String[][] items, Item[] icons, int selected,
         java.util.function.IntConsumer pick, int prgb, float a) {
      int gap = 8, tw = (w - gap) / 2, th = Math.min(64, (h - gap - 8) / 2);
      for (int i = 0; i < items.length; i++) {
         int tx = x + i % 2 * (tw + gap), ty = y + 4 + i / 2 * (th + gap);
         boolean sel = i == selected, hov = GuiStyle.inRect(this.mx, this.my, tx, ty, tw, th);
         float s = this.anim("tile" + this.page() + ":" + i, sel);
         int bg = sel ? 0x1F000000 | prgb : hov ? 0x14FFFFFF : 0x0AFFFFFF;
         GuiStyle.roundedRect(c, tx, ty, tw, th, 8, fade(bg, a));
         GuiStyle.roundedOutline(c, tx, ty, tw, th, 8, fade(sel ? 0xB0000000 | prgb : hov ? 0x30FFFFFF : 0x16FFFFFF, a));
         int well = 30, wx = tx + 12, wy = ty + (th - well) / 2;
         GuiStyle.roundedRect(c, wx, wy, well, well, 7, fade(0x45000000, a));
         var m = c.getMatrices();
         m.pushMatrix();
         m.translate(wx + 5, wy + 5 - s * 1.5F);
         m.scale(1.25F, 1.25F);
         c.drawItem(new ItemStack(icons[i]), 0, 0);
         m.popMatrix();
         int textW = tw - 52 - 26;
         c.drawText(tr, tr.trimToWidth(items[i][0], textW), tx + 52, ty + th / 2 - 10, fade(0xFFF1F3F7, a), false);
         c.drawText(tr, tr.trimToWidth(items[i][1], textW), tx + 52, ty + th / 2 + 2, fade(0xFF8E94A0, a), false);
         int rx = tx + tw - 22, ry = ty + th / 2 - 6;
         GuiStyle.roundedOutline(c, rx, ry, 12, 12, 6, fade(sel ? 0xFF000000 | prgb : 0x45FFFFFF, a));
         if (s > 0.05F) {
            int d = Math.max(2, Math.round(6 * s)) & ~1;
            GuiStyle.roundedRect(c, rx + 6 - d / 2, ry + 6 - d / 2, d, d, d / 2, fade(0xFF000000 | prgb, a * s));
         }
         final int idx = i;
         this.hit(tx, ty, tw, th, () -> pick.accept(idx));
      }
   }

   /** Question 3: a card per module for this kind of player, each with a small moving preview of what it shows. */
   private void picks(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      if (this.type < 0) return;
      String[][] list = PICKS_BY_TYPE[this.type];
      int cols = 3, gap = 8, rows = (list.length + cols - 1) / cols;
      int cw = (w - gap * (cols - 1)) / cols, chh = Math.min(96, (h - gap * (rows - 1)) / rows);
      float t = (System.currentTimeMillis() - this.opened) / 1000.0F;
      for (int i = 0; i < list.length; i++) {
         String name = list[i][0];
         int cx = x + i % cols * (cw + gap), cy = y + i / cols * (chh + gap);
         boolean already = isOn(name), on = already || this.picked[i];
         boolean hov = !already && GuiStyle.inRect(this.mx, this.my, cx, cy, cw, chh);
         float s = this.anim("pick" + this.type + ":" + i, on);
         GuiStyle.roundedRect(c, cx, cy, cw, chh, 8, fade(hov ? 0x16FFFFFF : 0x0AFFFFFF, a));
         GuiStyle.roundedOutline(c, cx, cy, cw, chh, 8, fade(on && !already ? 0x80000000 | prgb : hov ? 0x30FFFFFF : 0x16FFFFFF, a));
         int sx = cx + 5, sy = cy + 5, sw = cw - 10, sh = chh - 36;
         GuiStyle.roundedRect(c, sx, sy, sw, sh, 5, fade(0x66000000, a));
         c.enableScissor(sx, sy, sx + sw, sy + sh);
         this.mini(c, tr, name, sx, sy, sw, sh, prgb, t);
         c.disableScissor();
         if (s < 0.99F) GuiStyle.roundedRect(c, sx, sy, sw, sh, 5, fade(0xA00B0D12, a * (1.0F - s)));
         int ny = cy + chh - 27;
         c.drawText(tr, tr.trimToWidth(name, cw - 46), cx + 8, ny, fade(on ? 0xFFF1F3F7 : 0xFF9AA0AC, a), false);
         c.drawText(tr, tr.trimToWidth(already ? "Already on" : list[i][1], cw - 16), cx + 8, ny + 12, fade(0xFF7F8590, a), false);
         GuiStyle.toggleSwitch(c, cx + cw - 32, ny - 2, 24, 12, on, s, already ? 0x5A606C : prgb, a);
         if (!already) {
            final int idx = i;
            this.hit(cx, cy, cw, chh, () -> this.picked[idx] = !this.picked[idx]);
         }
      }
   }

   /** A tiny moving mock of what a module shows, for the question 3 cards. */
   private void mini(DrawContext c, TextRenderer tr, String name, int x, int y, int w, int h, int prgb, float t) {
      int midX = x + w / 2, midY = y + h / 2;
      int white = 0xFFF3F5F9;
      switch (name) {
         case "Totem Counter" -> this.pillC(c, tr, midX, midY, Items.TOTEM_OF_UNDYING, String.valueOf(7 - (int)(t / 1.8F) % 3), white);
         case "Supplies HUD" -> {
            Item[] it = {Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.EXPERIENCE_BOTTLE, Items.END_CRYSTAL, Items.TOTEM_OF_UNDYING};
            int[] n = {16 - (int)(t / 1.2F) % 6, 24, 64, 64, 6};
            int bw = it.length * 22 + 2, bx = midX - bw / 2, by = midY - 11;
            GuiStyle.roundedRect(c, bx, by, bw, 22, 5, 0xA0000000);
            for (int i = 0; i < it.length; i++) {
               ItemStack st = new ItemStack(it[i], n[i]);
               c.drawItem(st, bx + 3 + i * 22, by + 3);
               c.drawStackOverlay(tr, st, bx + 3 + i * 22, by + 3);
            }
         }
         case "Totem Pop Notifier" -> {
            float p = t % 3.2F;
            float in = p < 0.35F ? p / 0.35F : p < 2.4F ? 1.0F : p < 2.75F ? 1.0F - (p - 2.4F) / 0.35F : 0.0F;
            float e = 1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in);
            int tw = 116, th = 28, tx = x + w - tw - 6 + Math.round((1.0F - e) * (tw + 10)), ty = midY - th / 2;
            GuiStyle.roundedRect(c, tx, ty, tw, th, 6, 0xF0161922);
            GuiStyle.roundedOutline(c, tx, ty, tw, th, 6, 0x22FFFFFF);
            c.fill(tx + 1, ty + 7, tx + 3, ty + th - 7, 0xFF000000 | prgb);
            c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), tx + 7, ty + 6);
            c.drawText(tr, "Rival", tx + 28, ty + 5, white, false);
            c.drawText(tr, "popped 2 totems", tx + 28, ty + 16, 0xFF9AA0AC, false);
         }
         case "Target HUD" -> {
            int bw = Math.min(w - 12, 124), bh = 32, bx = midX - bw / 2, by = midY - bh / 2;
            GuiStyle.roundedRect(c, bx, by, bw, bh, 6, 0xF0161922);
            GuiStyle.roundedOutline(c, bx, by, bw, bh, 6, 0x22FFFFFF);
            float hp = 0.62F + 0.3F * MathHelper.sin(t * 1.3F);
            dummyFace(c, bx + 8, by + 8, 16, 0);
            c.drawText(tr, "Rival", bx + 32, by + 6, white, false);
            String right = this.type == 0 ? "2 pops" : String.format(java.util.Locale.ROOT, "%.1f", hp * 20.0F);
            c.drawText(tr, right, bx + bw - 7 - tr.getWidth(right), by + 6, 0xFF9AA0AC, false);
            int hx = bx + 32, hw = bw - 39, hy = by + 19;
            GuiStyle.roundedRect(c, hx, hy, hw, 5, 2, 0x30FFFFFF);
            GuiStyle.roundedRect(c, hx, hy, Math.max(4, Math.round(hw * hp)), 5, 2, 0xFF000000 | prgb);
         }
         case "Armor Status" -> {
            Item[] it = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
            float[] wear = {0.18F, 0.46F, 0.1F, 0.72F};
            int bw = it.length * 20 + 4, bx = midX - bw / 2, by = midY - 11;
            GuiStyle.roundedRect(c, bx, by, bw, 22, 5, 0xA0000000);
            for (int i = 0; i < it.length; i++) {
               ItemStack st = new ItemStack(it[i]);
               st.setDamage(Math.round(st.getMaxDamage() * wear[i]));
               c.drawItem(st, bx + 4 + i * 20, by + 3);
               c.drawStackOverlay(tr, st, bx + 4 + i * 20, by + 3);
            }
         }
         case "Name Tag Items" -> {
            Item[] it = {Items.NETHERITE_SWORD, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.TOTEM_OF_UNDYING};
            int iw = it.length * 18 - 2, ix = midX - iw / 2, iy = midY - 18;
            for (int i = 0; i < it.length; i++) c.drawItem(new ItemStack(it[i]), ix + i * 18, iy);
            String tag = "Rival";
            int tw = tr.getWidth(tag) + 8, ty = iy + 20;
            c.fill(midX - tw / 2, ty, midX + tw / 2, ty + 11, 0x60000000);
            c.drawText(tr, tag, midX - tr.getWidth(tag) / 2, ty + 2, 0xFFFFFFFF, false);
         }
         case "CPS Counter" -> {
            int cps = 9 + (int)(3.0F * (0.5F + 0.5F * MathHelper.sin(t * 1.7F)));
            boolean down = t * cps % 1.0F < 0.4F;
            int px = midX - 36;
            GuiStyle.roundedRect(c, px, midY - 11, 16, 22, 7, 0xFF2A2E38);
            GuiStyle.roundedRect(c, px + 1, midY - 10, 7, 9, 3, down ? 0xFF000000 | prgb : 0xFF3A3F4B);
            c.fill(px + 8, midY - 10, px + 9, midY - 1, 0xFF1A1D24);
            this.pill(c, tr, midX - 12, midY - 9, null, cps + " CPS", white);
         }
         case "Keystrokes" -> {
            int k = 12, g = 2, kx = midX - (3 * k + 2 * g) / 2, ky = midY - (2 * k + 2 * g + 6) / 2;
            int phase = (int)(t * 2.5F) % 6;
            this.key(c, tr, kx + k + g, ky, k, "W", phase <= 1);
            this.key(c, tr, kx, ky + k + g, k, "A", phase == 3);
            this.key(c, tr, kx + k + g, ky + k + g, k, "S", false);
            this.key(c, tr, kx + 2 * (k + g), ky + k + g, k, "D", phase == 4);
            GuiStyle.roundedRect(c, kx, ky + 2 * (k + g), 3 * k + 2 * g, 6, 2, phase == 2 ? 0xD0FFFFFF : 0x90000000);
         }
         case "Combo Counter" -> {
            int n = (int)(t * 2.2F) % 8;
            this.pillC(c, tr, midX, midY, null, n + " Combo", n >= 5 ? 0xFF000000 | GuiStyle.blend(prgb, 0xFFFFFF, 0.3F) : white);
         }
         case "Reach Display" -> {
            int hitN = (int)(t / 0.9F);
            float r = 2.55F + 0.45F * (MathHelper.sin(hitN * 12.9898F) * 0.5F + 0.5F);
            int len = Math.round(r * 26.0F), lx = midX - 40;
            for (int d = 0; d < len; d += 4) c.fill(lx + d, midY + 11, lx + d + 2, midY + 12, 0x80FFFFFF);
            GuiStyle.roundedRect(c, lx - 3, midY + 8, 6, 6, 3, 0xFFEDEFF4);
            GuiStyle.roundedRect(c, lx + len - 3, midY + 8, 6, 6, 3, 0xFF000000 | prgb);
            this.pillC(c, tr, midX, midY - 8, null, String.format(java.util.Locale.ROOT, "%.2f blocks", r), white);
         }
         case "Hit Color" -> {
            float p = t % 1.3F, hitA = p < 0.3F ? 1.0F - p / 0.3F : 0.0F;
            int shake = hitA > 0.0F ? Math.round(MathHelper.sin(t * 70.0F) * 2.0F * hitA) : 0;
            int rgb = VoidCyanClient.hitColorRed << 16 | VoidCyanClient.hitColorGreen << 8 | VoidCyanClient.hitColorBlue;
            c.drawItem(new ItemStack(Items.IRON_SWORD), midX - 40 + Math.round(hitA * 8.0F), midY - 8);
            dummyFace(c, midX - 12 + shake, midY - 12, 24, hitA > 0.0F ? EffectPreview.argb(rgb, 0.65F * hitA) : 0);
         }
         case "Coordinates" -> this.pillC(c, tr, midX, midY, Items.COMPASS, "128  64  " + (-302 - (int)(t * 2.0F) % 40), white);
         case "Minimap" -> {
            int ms = Math.min(h - 8, 38), x0 = midX - ms / 2, y0 = midY - ms / 2, cell = 3;
            c.enableScissor(x0, y0, x0 + ms, y0 + ms);
            float ox = t * 4.0F, oy = t * 1.5F;
            int gx0 = (int)Math.floor(ox / cell), gy0 = (int)Math.floor(oy / cell);
            int fx = Math.round(ox - gx0 * cell), fy = Math.round(oy - gy0 * cell);
            for (int gy = 0; gy <= ms / cell + 1; gy++) {
               for (int gx = 0; gx <= ms / cell + 1; gx++) {
                  int ax = gx + gx0, ay = gy + gy0;
                  float v = MathHelper.sin(ax * 0.45F) + MathHelper.sin(ay * 0.38F + ax * 0.17F) + 0.6F * MathHelper.sin((ax + ay) * 0.9F);
                  int col = v < -0.9F ? 0xFF2E5C9A : v < -0.6F ? 0xFFC9B77A : v < 0.8F ? 0xFF4C8A3C : 0xFF2F5E2A;
                  int px = x0 + gx * cell - fx, py = y0 + gy * cell - fy;
                  c.fill(px, py, px + cell, py + cell, col);
               }
            }
            c.disableScissor();
            frame(c, x0 - 1, y0 - 1, ms + 2, ms + 2, 0x70FFFFFF);
            int ax = x0 + ms / 2, ay = y0 + ms / 2 - 2;
            for (int r = 0; r < 4; r++) c.fill(ax - r, ay + r, ax + r + 1, ay + r + 1, 0xFF000000 | prgb);
         }
         case "Waypoints" -> {
            c.fillGradient(x, y + h - 10, x + w, y + h, 0xFF2C4A26, 0xFF182A16);
            int bx = midX - 34;
            float pulse = 0.5F + 0.5F * MathHelper.sin(t * 3.0F);
            c.fillGradient(bx - 3, y, bx + 5, y + h - 10, EffectPreview.argb(prgb, 0.0F), EffectPreview.argb(prgb, 0.3F + 0.2F * pulse));
            c.fill(bx, y, bx + 2, y + h - 10, EffectPreview.argb(prgb, 0.9F));
            this.pill(c, tr, bx + 10, midY - 13, null, "Home  " + (64 - (int)(t * 6.0F) % 60) + "m", white);
         }
         case "Fullbright" -> {
            int cell = 6;
            for (int gy = 0; gy * cell < h; gy++) {
               for (int gx = 0; gx * cell < w; gx++) {
                  int hs = (gx * 73 + gy * 151) % 11;
                  int col = hs == 0 ? 0xFF5C8FA0 : hs < 4 ? 0xFF6A6A6A : hs < 8 ? 0xFF7B7B7B : 0xFF606060;
                  c.fill(x + gx * cell, y + gy * cell, x + gx * cell + cell, y + gy * cell + cell, col);
               }
            }
            int edge = x + Math.round(w * (0.5F + 0.42F * MathHelper.sin(t * 1.1F)));
            c.fill(edge, y, x + w, y + h, 0xE0050608);
            c.fill(edge - 1, y, edge + 1, y + h, 0xFF000000 | prgb);
         }
         case "Block Indicator" -> {
            int b = 13, gx0 = midX - 3 * b / 2, gy0 = midY - 3 * b / 2;
            for (int i = 0; i < 9; i++) {
               int bx = gx0 + i % 3 * b, by = gy0 + i / 3 * b, shade = i * 37 % 3;
               c.fill(bx, by, bx + b, by + b, shade == 0 ? 0xFF5E9B3E : shade == 1 ? 0xFF578F39 : 0xFF66A444);
               c.fill(bx, by + b - 1, bx + b, by + b, 0x30000000);
               c.fill(bx + b - 1, by, bx + b, by + b - 1, 0x30000000);
            }
            int sel = (int)(t * 1.4F) % 9, bx = gx0 + sel % 3 * b, by = gy0 + sel / 3 * b;
            c.fill(bx, by, bx + b, by + b, EffectPreview.argb(prgb, 0.25F));
            frame(c, bx - 1, by - 1, b + 2, b + 2, 0xFF000000 | prgb);
         }
         case "Zoom" -> {
            float z = 1.0F + 1.5F * (0.5F - 0.5F * MathHelper.cos(t * 1.3F));
            int base = y + h - 8, zy = base - 10;
            var m = c.getMatrices();
            m.pushMatrix();
            m.translate(midX, zy);
            m.scale(z, z);
            m.translate(-midX, -zy);
            c.fillGradient(x, y, x + w, base, 0xFF1C2742, 0xFF4E6390);
            int[] hills = {10, 6, 14, 8, 5, 12, 7, 11};
            int hb = w / hills.length + 1;
            for (int i = 0; i < hills.length; i++) c.fill(x + i * hb, base - hills[i], x + i * hb + hb, base, 0xFF2C4232);
            c.fill(x, base, x + w, y + h, 0xFF2C4A26);
            c.fill(midX - 1, base - 9, midX + 1, base, 0xFF5A3D24);
            c.fill(midX - 4, base - 16, midX + 4, base - 8, 0xFF3F7A35);
            m.popMatrix();
            String zs = String.format(java.util.Locale.ROOT, "%.1fx", z);
            this.pill(c, tr, x + w - pillW(tr, null, zs) - 4, y + 4, null, zs, white);
         }
         case "FPS Counter" -> {
            this.pillC(c, tr, midX, midY - 7, null, (this.client != null ? this.client.getCurrentFps() : 144) + " FPS", white);
            for (int i = 0; i < 24; i++) {
               float v = 0.5F + 0.5F * MathHelper.sin((i + t * 8.0F) * 0.7F) * MathHelper.cos((i + t * 5.0F) * 0.31F);
               int bh = 2 + Math.round(v * 7.0F), bx = midX - 48 + i * 4;
               c.fill(bx, y + h - 4 - bh, bx + 3, y + h - 4, EffectPreview.argb(prgb, 0.55F));
            }
         }
         case "Potion Status" -> {
            int l1 = 84 - (int)(t % 84.0F), l2 = 47 - (int)(t % 47.0F);
            String[] ss = {"Speed II  " + l1 / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", l1 % 60),
               "Strength  " + l2 / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", l2 % 60)};
            int[] dots = {0xFF7CAFE6, 0xFFE0524F};
            int pw = Math.max(tr.getWidth(ss[0]), tr.getWidth(ss[1])) + 20, px = midX - pw / 2;
            for (int i = 0; i < 2; i++) {
               int py = midY - 16 + i * 18;
               GuiStyle.roundedRect(c, px, py, pw, 15, 4, 0xA0000000);
               GuiStyle.roundedRect(c, px + 5, py + 5, 5, 5, 2, dots[i]);
               c.drawText(tr, ss[i], px + 14, py + 4, 0xFFEDEFF4, false);
            }
         }
         case "IRL Clock" -> this.pillC(c, tr, midX, midY, Items.CLOCK, java.time.LocalTime.now().format(CLOCK), white);
         default -> {
         }
      }
   }

   private static int pillW(TextRenderer tr, Item icon, String s) {
      return (icon != null ? 20 : 6) + tr.getWidth(s) + 6;
   }

   /** A small HUD-style box: an optional item icon, then text. */
   private int pill(DrawContext c, TextRenderer tr, int x, int y, Item icon, String s, int fg) {
      int w = pillW(tr, icon, s);
      GuiStyle.roundedRect(c, x, y, w, 18, 5, 0xA0000000);
      if (icon != null) c.drawItem(new ItemStack(icon), x + 2, y + 1);
      c.drawText(tr, s, x + (icon != null ? 20 : 6), y + 5, fg, false);
      return w;
   }

   private void pillC(DrawContext c, TextRenderer tr, int cx, int cy, Item icon, String s, int fg) {
      this.pill(c, tr, cx - pillW(tr, icon, s) / 2, cy - 9, icon, s, fg);
   }

   private static void frame(DrawContext c, int x, int y, int w, int h, int argb) {
      c.fill(x, y, x + w, y + 1, argb);
      c.fill(x, y + h - 1, x + w, y + h, argb);
      c.fill(x, y + 1, x + 1, y + h - 1, argb);
      c.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
   }

   /** A plain blocky face (no real skin) for the target and hit previews, with an optional color laid over it. */
   private static void dummyFace(DrawContext c, int x, int y, int s, int overlay) {
      int p = Math.max(1, s / 8);
      String[] rows = {"HHHHHHHH", "HHHHHHHH", "HSSSSSSH", "SSSSSSSS", "SWESSEWS", "SSSSSSSS", "SSSMMSSS", "SSSSSSSS"};
      for (int r = 0; r < 8; r++) {
         for (int col = 0; col < 8; col++) {
            int argb = switch (rows[r].charAt(col)) {
               case 'H' -> 0xFF3B3F4A;
               case 'W' -> 0xFFE8EAEE;
               case 'E' -> 0xFF2A2D35;
               case 'M' -> 0xFF5A6070;
               default -> 0xFF8A92A3;
            };
            c.fill(x + col * p, y + r * p, x + col * p + p, y + r * p + p, argb);
         }
      }
      if (overlay >>> 24 > 0) c.fill(x, y, x + 8 * p, y + 8 * p, overlay);
   }

   /** One font for everything: the whole tour switches as you pick, with a peek at the menus, chat and HUD. */
   private void fontPage(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      String[] names = ClientFonts.NAMES;
      int pw = Math.min(176, Math.round(w * 0.37F)), lw = w - pw - 12;
      int cols = 4, gap = 3, rows = (names.length + cols - 1) / cols;
      int chipW = (lw - gap * (cols - 1)) / cols, chipH = Math.min(18, (h - gap * (rows - 1)) / rows);
      for (int i = 0; i < names.length; i++) {
         int bx = x + i % cols * (chipW + gap), by = y + i / cols * (chipH + gap);
         boolean sel = ClientFonts.font == i, hov = GuiStyle.inRect(this.mx, this.my, bx, by, chipW, chipH);
         GuiStyle.roundedRect(c, bx, by, chipW, chipH, 5, fade(sel ? 0xE6000000 | prgb : hov ? 0x1EFFFFFF : 0x10FFFFFF, a));
         Text label = ClientFonts.sampleFit(tr, i, names[i], chipW - 8);
         int fg = sel ? (bright(prgb) ? 0xFF14161D : 0xFFFFFFFF) : 0xFFC3C7CF;
         c.drawText(tr, label, bx + (chipW - tr.getWidth(label)) / 2, by + (chipH - 8) / 2, fade(fg, a), false);
         final int idx = i;
         this.hit(bx, by, chipW, chipH, () -> {
            ClientFonts.font = idx;
            VoidCyanClient.markConfigDirty();
         });
      }
      int px = x + lw + 12;
      int ry = this.rowToggle(c, tr, px, y, pw, "Use it everywhere", ClientFonts.everywhere, () -> ClientFonts.everywhere = !ClientFonts.everywhere, prgb, a);
      this.fontPreview(c, tr, px, ry, pw, y + h - ry, prgb);
   }

   /** The menus always take the font; chat and the HUD only when it is used everywhere. */
   private void fontPreview(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb) {
      EffectPreview.stage(c, x, y, w, h);
      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      boolean all = ClientFonts.everywhere || ClientFonts.font == 0;
      int f = all ? ClientFonts.font : 0, ix = x + 9, iy = y + 7, iw = w - 18;
      c.drawText(tr, "Menus", ix, iy, 0xFF6F7580, false);
      iy += 11;
      GuiStyle.roundedRect(c, ix, iy, iw, 31, 6, 0xF5121419);
      GuiStyle.roundedOutline(c, ix, iy, iw, 31, 6, 0x22FFFFFF);
      GuiStyle.drawLogo(c, ix + 6, iy + 4, 10, prgb, 1.0F);
      c.drawText(tr, "VoidCyan", ix + 20, iy + 5, 0xFF000000 | prgb, false);
      c.fill(ix + 1, iy + 16, ix + iw - 1, iy + 17, 0x18FFFFFF);
      c.drawText(tr, "Keystrokes", ix + 7, iy + 20, 0xFFF1F3F7, false);
      GuiStyle.toggleSwitch(c, ix + iw - 24, iy + 20, 16, 8, true, 1.0F, prgb, 1.0F);
      iy += 37;
      c.drawText(tr, all ? "Chat" : "Chat  (Minecraft font)", ix, iy, 0xFF6F7580, false);
      iy += 11;
      c.fill(ix, iy, ix + iw, iy + 22, 0x80000000);
      c.drawText(tr, ClientFonts.sample(f, "<Rival> gg, close fight"), ix + 3, iy + 2, 0xFFFFFFFF, true);
      c.drawText(tr, ClientFonts.sample(f, "<You> rematch?"), ix + 3, iy + 12, 0xFFFFFFFF, true);
      iy = Math.max(iy + 28, y + h - 31);
      c.drawText(tr, all ? "HUD" : "HUD  (Minecraft font)", ix, iy, 0xFF6F7580, false);
      iy += 11;
      int hx = ix;
      for (String s : new String[] {"144 FPS", "XYZ  128  64  -302"}) {
         Text tt = ClientFonts.sample(f, s);
         int tw = tr.getWidth(tt) + 10;
         GuiStyle.roundedRect(c, hx, iy, tw, 14, 4, 0x90000000);
         c.drawText(tr, tt, hx + 5, iy + 3, 0xFFEDEFF4, false);
         hx += tw + 4;
      }
      c.disableScissor();
   }

   private void menus(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int lw = Math.min(214, Math.round(w * 0.45F));
      c.drawText(tr, "Menu style", x, y, fade(0xFF9AA0AC, a), false);
      int cols = 3, gap = 4, chipW = (lw - gap * (cols - 1)) / cols, chipH = 18;
      String[] types = GuiTypeDropdown.TYPES;
      for (int i = 0; i < types.length; i++) {
         int bx = x + i % cols * (chipW + gap), by = y + 12 + i / cols * (chipH + gap);
         boolean sel = VoidCyanClient.guiType == i, hov = GuiStyle.inRect(this.mx, this.my, bx, by, chipW, chipH);
         GuiStyle.roundedRect(c, bx, by, chipW, chipH, 5, fade(sel ? 0xE6000000 | prgb : hov ? 0x1EFFFFFF : 0x10FFFFFF, a));
         String label = tr.trimToWidth(types[i].equals("Standard Client") ? "Standard" : types[i], chipW - 6);
         int fg = sel ? (bright(prgb) ? 0xFF14161D : 0xFFFFFFFF) : 0xFFC3C7CF;
         center(c, tr, label, bx + chipW / 2, by + 5, fade(fg, a));
         final int idx = i;
         this.hit(bx, by, chipW, chipH, () -> {
            VoidCyanClient.guiType = idx;
            VoidCyanClient.markConfigDirty();
         });
      }

      int ty = y + 12 + 2 * (chipH + gap) + 10;
      c.drawText(tr, "Theme color", x, ty, fade(0xFF9AA0AC, a), false);
      int per = 8, sg = 5, s = Math.min(18, (lw - sg * (per - 1)) / per);
      float t = (System.currentTimeMillis() - this.opened) / 1000.0F;
      for (int i = 0; i < THEMES.length; i++) {
         int sx = x + i % per * (s + sg), sy = ty + 12 + i / per * (s + sg);
         int rgb = THEME_RGB[i] < 0 ? MathHelper.hsvToRgb((t * 0.25F) % 1.0F, 0.7F, 1.0F) & 0xFFFFFF : THEME_RGB[i];
         boolean sel = THEMES[i].equalsIgnoreCase(VoidCyanClient.colorTheme), hov = GuiStyle.inRect(this.mx, this.my, sx, sy, s, s);
         if (sel || hov) GuiStyle.roundedOutline(c, sx - 2, sy - 2, s + 4, s + 4, s / 2 + 2, fade(sel ? 0xFFFFFFFF : 0x60FFFFFF, a));
         GuiStyle.roundedRect(c, sx, sy, s, s, s / 2, fade(0xFF000000 | rgb, a));
         final String name = THEMES[i];
         this.hit(sx - 1, sy - 1, s + 2, s + 2, () -> {
            VoidCyanClient.applyTheme(name);
            VoidCyanClient.markConfigDirty();
         });
      }
      int ny = ty + 12 + 2 * (s + sg) + 8;
      List<OrderedText> note = tr.wrapLines(StringVisitable.plain("Corners, blur and more are in GUI Look, inside the menu."), lw);
      for (int i = 0; i < Math.min(3, note.size()); i++) c.drawText(tr, note.get(i), x, ny + i * 10, fade(0xFF6F7580, a), false);

      int px = x + lw + 14, pw = w - lw - 14;
      this.mockMenu(c, tr, px, y, pw, h, prgb, a);
   }

   private void playerFx(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int lw = Math.min(204, Math.round(w * 0.43F)), ry = y;
      ry = this.rowToggle(c, tr, x, ry, lw, "Player Effect", VoidCyanClient.isPlayerEffectEnabled, () -> this.toggle("Player Effect"), prgb, a);
      ry = this.rowCycle(c, tr, x, ry, lw, "Circle", EffectStyles.circle(VoidCyanClient.playerEffectStyle).name(),
         d -> VoidCyanClient.playerEffectStyle = Math.floorMod(VoidCyanClient.playerEffectStyle + d, EffectStyles.CIRCLES.length), a);
      ry = this.rowToggle(c, tr, x, ry, lw, "Jump rings", VoidCyanClient.jumpEffectEnabled, () -> VoidCyanClient.jumpEffectEnabled = !VoidCyanClient.jumpEffectEnabled, prgb, a);
      ry = this.rowToggle(c, tr, x, ry, lw, "Hit particles", VoidCyanClient.hitParticlesEnabled, () -> VoidCyanClient.hitParticlesEnabled = !VoidCyanClient.hitParticlesEnabled, prgb, a);
      ry = this.rowCycle(c, tr, x, ry, lw, "Particle", EffectStyles.hit(VoidCyanClient.hitParticleStyle).name(),
         d -> VoidCyanClient.hitParticleStyle = Math.floorMod(VoidCyanClient.hitParticleStyle + d, EffectStyles.HIT.length), a);
      this.tip(c, tr, x, ry + 4, lw, "Size, colors, spin and the jump ring styles are in Player Effect settings.", a);
      EffectPreview.playerEffect(c, x + lw + 14, y, w - lw - 14, h);
   }

   private void aura(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int lw = Math.min(204, Math.round(w * 0.43F)), ry = y;
      ry = this.rowToggle(c, tr, x, ry, lw, "Attack Aura", VoidCyanClient.attackIndicatorEnabled, () -> this.toggle("Attack Aura"), prgb, a);
      String key = EffectPreview.styleKey(VoidCyanClient.attackIndicatorStyle);
      ry = this.rowCycle(c, tr, x, ry, lw, "Style", EffectPreview.styleLabel(key), d -> {
         int i = 0;
         for (int j = 0; j < EffectPreview.AURA_STYLES.length; j++) if (EffectPreview.AURA_STYLES[j].equals(key)) i = j;
         VoidCyanClient.attackIndicatorStyle = EffectPreview.AURA_STYLES[Math.floorMod(i + d, EffectPreview.AURA_STYLES.length)];
      }, a);
      int mode = 2;
      String cur = VoidCyanClient.targetIndicatorColorMode == null ? "RAINBOW" : VoidCyanClient.targetIndicatorColorMode.toUpperCase();
      for (int i = 0; i < COLOR_MODES.length; i++) if (COLOR_MODES[i].equals(cur)) mode = i;
      final int fm = mode;
      ry = this.rowCycle(c, tr, x, ry, lw, "Colors", COLOR_MODE_LABELS[mode],
         d -> VoidCyanClient.targetIndicatorColorMode = COLOR_MODES[Math.floorMod(fm + d, COLOR_MODES.length)], a);
      ry = this.rowToggle(c, tr, x, ry, lw, "Glow", VoidCyanClient.attackIndicatorGlow, () -> VoidCyanClient.attackIndicatorGlow = !VoidCyanClient.attackIndicatorGlow, prgb, a);
      this.tip(c, tr, x, ry + 4, lw, "Position, size, opacity and the two colors are in Attack Aura settings.", a);
      EffectPreview.attackAura(c, x + lw + 14, y, w - lw - 14, h);
   }

   private void crosshair(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int lw = Math.min(204, Math.round(w * 0.43F)), ry = y;
      ry = this.rowToggle(c, tr, x, ry, lw, "Custom Crosshair", VoidCyanClient.isCustomCrosshairEnabled, () -> this.toggle("Custom Crosshair"), prgb, a);
      int style = VoidCyanClient.crosshairStyle;
      ry = this.rowCycle(c, tr, x, ry, lw, "Style", style >= 0 && style < CROSSHAIRS.length ? CROSSHAIRS[style] : "Custom",
         d -> VoidCyanClient.crosshairStyle = Math.floorMod((style >= 0 && style < CROSSHAIRS.length ? style : 0) + d, CROSSHAIRS.length), a);
      int rgb = VoidCyanClient.crosshairRed << 16 | VoidCyanClient.crosshairGreen << 8 | VoidCyanClient.crosshairBlue, ci = -1;
      for (int i = 0; i < CROSSHAIR_RGB.length; i++) if (CROSSHAIR_RGB[i] == rgb) ci = i;
      final int fci = ci;
      ry = this.rowCycle(c, tr, x, ry, lw, "Color", ci >= 0 ? CROSSHAIR_COLORS[ci] : "Custom", d -> {
         int n = CROSSHAIR_RGB[Math.floorMod((fci < 0 ? -1 : fci) + d, CROSSHAIR_RGB.length)];
         VoidCyanClient.crosshairRed = n >> 16 & 255;
         VoidCyanClient.crosshairGreen = n >> 8 & 255;
         VoidCyanClient.crosshairBlue = n & 255;
      }, a);
      ry = this.rowToggle(c, tr, x, ry, lw, "Center dot", VoidCyanClient.crosshairDot, () -> VoidCyanClient.crosshairDot = !VoidCyanClient.crosshairDot, prgb, a);
      this.tip(c, tr, x, ry + 4, lw, "Size, thickness and your own pixel crosshair are in Custom Crosshair settings.", a);

      int px = x + lw + 14, pw = w - lw - 14;
      this.scene(c, px, y, pw, h);
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(px + pw / 2.0F, y + h / 2.0F + 6);
      m.scale(3.0F, 3.0F);
      if (VoidCyanClient.isCustomCrosshairEnabled) {
         CrosshairStyle.draw(c, 0, 0);
      } else {
         c.fill(-4, 0, 5, 1, 0xC0FFFFFF);
         c.fill(0, -4, 1, 5, 0xC0FFFFFF);
      }
      m.popMatrix();
      if (!VoidCyanClient.isCustomCrosshairEnabled) center(c, tr, "Vanilla crosshair", px + pw / 2, y + h - 16, 0xFF9AA0AC);
      EffectPreview.header(c, tr, px, y, pw, "Crosshair", VoidCyanClient.isCustomCrosshairEnabled, prgb);
   }

   private void hud(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      int lw = Math.min(190, Math.round(w * 0.4F)), ry = y;
      for (String name : HUD_MODULES) ry = this.rowToggle(c, tr, x, ry, lw, name, isOn(name), () -> this.toggle(name), prgb, a);

      int px = x + lw + 14, pw = w - lw - 14;
      this.scene(c, px, y, pw, h);
      float t = (System.currentTimeMillis() - this.opened) / 1000.0F;
      int any = 0, wy = y + 26;
      if (VoidCyanClient.isFpsCounterEnabled) {
         wy = this.widget(c, tr, px + 8, wy, (this.client != null ? this.client.getCurrentFps() : 120) + " FPS");
         any++;
      }
      if (VoidCyanClient.isCpsEnabled) {
         wy = this.widget(c, tr, px + 8, wy, (8 + (int)(3.0F * (0.5F + 0.5F * MathHelper.sin(t * 1.7F)))) + " CPS");
         any++;
      }
      if (VoidCyanClient.isCoordinatesEnabled) {
         this.widget(c, tr, px + 8, wy, "XYZ  128  64  -302");
         any++;
      }
      if (VoidCyanClient.isPotionStatusEnabled) {
         int left = 84 - (int)(t % 84.0F);
         String s = "Speed II  " + left / 60 + ":" + String.format("%02d", left % 60);
         int sw = tr.getWidth(s) + 16, sx = px + pw - sw - 8;
         GuiStyle.roundedRect(c, sx, y + 26, sw, 14, 4, 0x90000000);
         GuiStyle.roundedRect(c, sx + 4, y + 30, 6, 6, 3, 0xFF7CAFE6);
         c.drawText(tr, s, sx + 13, y + 29, 0xFFEDEFF4, false);
         any++;
      }
      if (VoidCyanClient.isArmorStatusEnabled) {
         Item[] armor = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
         int ax = px + pw - 26, ay = y + 46;
         GuiStyle.roundedRect(c, ax - 3, ay - 3, 22, armor.length * 18 + 4, 5, 0x70000000);
         for (int i = 0; i < armor.length; i++) c.drawItem(new ItemStack(armor[i]), ax, ay + i * 18);
         any++;
      }
      if (VoidCyanClient.isKeystrokesEnabled) {
         int k = 14, g = 2, kx = px + 8, ky = y + h - 8 - (k * 2 + g);
         int phase = (int)(t * 2.5F) % 6;
         this.key(c, tr, kx + k + g, ky, k, "W", phase == 0 || phase == 1);
         this.key(c, tr, kx, ky + k + g, k, "A", phase == 3);
         this.key(c, tr, kx + k + g, ky + k + g, k, "S", false);
         this.key(c, tr, kx + 2 * (k + g), ky + k + g, k, "D", phase == 4);
         any++;
      }
      var m = c.getMatrices();
      m.pushMatrix();
      m.translate(px + pw / 2.0F, y + h / 2.0F + 6);
      if (VoidCyanClient.isCustomCrosshairEnabled) {
         CrosshairStyle.draw(c, 0, 0);
      } else {
         c.fill(-4, 0, 5, 1, 0xC0FFFFFF);
         c.fill(0, -4, 1, 5, 0xC0FFFFFF);
      }
      m.popMatrix();
      if (any == 0) center(c, tr, "Turn something on to see it here", px + pw / 2, y + h - 18, 0xFF8B919C);
      EffectPreview.header(c, tr, px, y, pw, "Your HUD", any > 0, prgb);
   }

   private void done(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      c.drawText(tr, "Turned on", x, y, fade(0xFF9AA0AC, a), false);
      int cx = x, cy = y + 13;
      if (this.turnedOn.isEmpty()) {
         c.drawText(tr, "Nothing new. Your modules are as they were.", x, cy + 3, fade(0xFF6F7580, a), false);
         cy += 18;
      } else {
         for (String name : this.turnedOn) {
            int cw = tr.getWidth(name) + 20;
            if (cx + cw > x + w) {
               cx = x;
               cy += 20;
            }
            GuiStyle.roundedRect(c, cx, cy, cw, 16, 8, fade(0x22000000 | prgb, a));
            GuiStyle.roundedRect(c, cx + 6, cy + 6, 4, 4, 2, fade(0xFF000000 | prgb, a));
            c.drawText(tr, name, cx + 14, cy + 4, fade(0xFFEDEFF4, a), false);
            cx += cw + 5;
         }
         cy += 22;
      }

      int by = cy + 10, bh = 58;
      GuiStyle.roundedRect(c, x, by, w, bh, 8, fade(0x0AFFFFFF, a));
      GuiStyle.roundedOutline(c, x, by, w, bh, 8, fade(0x14FFFFFF, a));
      int kx = x + 12, ky = by + 10;
      kx = this.keycap(c, tr, kx, ky, "[", a);
      if (VoidCyanClient.editGuiKey != 91) {
         c.drawText(tr, "or", kx + 2, ky + 4, fade(0xFF6F7580, a), false);
         kx = this.keycap(c, tr, kx + tr.getWidth("or") + 6, ky, keyName(VoidCyanClient.editGuiKey), a);
      }
      c.drawText(tr, tr.trimToWidth("In game: opens the HUD editor. Press again for the full menu.", x + w - kx - 16), kx + 6, ky + 4, fade(0xFFDDE0E6, a), false);
      int ky2 = ky + 22;
      GuiStyle.roundedRect(c, x + 12, ky2, 16, 16, 4, fade(0x1AFFFFFF, a));
      GuiStyle.drawLogo(c, x + 14, ky2 + 2, 12, prgb, a);
      c.drawText(tr, tr.trimToWidth("Replay this tour any time: GUI Look, then Themes.", w - 50), x + 34, ky2 + 4, fade(0xFFDDE0E6, a), false);
   }

   // ---- Pieces --------------------------------------------------------------------------------------------------

   private static String keyName(int code) {
      try {
         return InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
      } catch (Throwable e) {
         return "]";
      }
   }

   private int keycap(DrawContext c, TextRenderer tr, int x, int y, String label, float a) {
      int w = Math.max(16, tr.getWidth(label) + 10);
      GuiStyle.roundedRect(c, x, y + 1, w, 16, 4, fade(0x40000000, a));
      GuiStyle.roundedRect(c, x, y, w, 15, 4, fade(0x22FFFFFF, a));
      center(c, tr, label, x + w / 2, y + 4, fade(0xFFF3F5F9, a));
      return x + w + 4;
   }

   private int rowToggle(DrawContext c, TextRenderer tr, int x, int y, int w, String label, boolean on, Runnable flip, int prgb, float a) {
      int h = 24;
      boolean hov = GuiStyle.inRect(this.mx, this.my, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 6, fade(hov ? 0x14FFFFFF : 0x09FFFFFF, a));
      c.drawText(tr, tr.trimToWidth(label, w - 44), x + 9, y + 8, fade(0xFFE6E8EE, a), false);
      GuiStyle.toggleSwitch(c, x + w - 32, y + 6, 24, 12, on, this.anim("row:" + label, on), prgb, a);
      this.hit(x, y, w, h, () -> {
         flip.run();
         VoidCyanClient.markConfigDirty();
      });
      return y + h + 4;
   }

   private int rowCycle(DrawContext c, TextRenderer tr, int x, int y, int w, String label, String value, java.util.function.IntConsumer step, float a) {
      int h = 24, pw = Math.min(112, Math.round(w * 0.56F)), px = x + w - pw - 6, py = y + 4;
      boolean hov = GuiStyle.inRect(this.mx, this.my, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 6, fade(hov ? 0x14FFFFFF : 0x09FFFFFF, a));
      c.drawText(tr, tr.trimToWidth(label, w - pw - 20), x + 9, y + 8, fade(0xFFE6E8EE, a), false);
      GuiStyle.roundedRect(c, px, py, pw, 16, 5, fade(0x1AFFFFFF, a));
      boolean hl = GuiStyle.inRect(this.mx, this.my, px, py, pw / 2, 16), hr = GuiStyle.inRect(this.mx, this.my, px + pw / 2, py, pw - pw / 2, 16);
      c.drawText(tr, "<", px + 5, py + 4, fade(hl ? 0xFFFFFFFF : 0xFF7F8590, a), false);
      c.drawText(tr, ">", px + pw - 10, py + 4, fade(hr ? 0xFFFFFFFF : 0xFF7F8590, a), false);
      center(c, tr, tr.trimToWidth(value, pw - 26), px + pw / 2, py + 4, fade(0xFFF3F5F9, a));
      this.hit(x, y, px + pw / 2 - x, h, () -> {
         step.accept(-1);
         VoidCyanClient.markConfigDirty();
      });
      this.hit(px + pw / 2, y, x + w - (px + pw / 2), h, () -> {
         step.accept(1);
         VoidCyanClient.markConfigDirty();
      });
      return y + h + 4;
   }

   private void tip(DrawContext c, TextRenderer tr, int x, int y, int w, String s, float a) {
      List<OrderedText> lines = tr.wrapLines(StringVisitable.plain(s), w);
      for (int i = 0; i < Math.min(3, lines.size()); i++) c.drawText(tr, lines.get(i), x, y + i * 10, fade(0xFF6F7580, a), false);
   }

   /** A dusk sky and grass, for the crosshair and HUD previews. */
   private void scene(DrawContext c, int x, int y, int w, int h) {
      EffectPreview.stage(c, x, y, w, h);
      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      int horizon = y + Math.round(h * 0.64F);
      c.fillGradient(x + 1, y + 1, x + w - 1, horizon, 0xFF161D33, 0xFF46597F);
      c.fill(x + 1, horizon, x + w - 1, horizon + 3, 0xFF3F6B34);
      c.fillGradient(x + 1, horizon + 3, x + w - 1, y + h - 1, 0xFF2C4A26, 0xFF182A16);
      int[] hills = {18, 10, 26, 14, 8, 20, 12};
      int bw = Math.max(10, w / hills.length);
      for (int i = 0; i < hills.length; i++) c.fill(x + i * bw, horizon - hills[i], x + i * bw + bw, horizon, 0xFF233A2A);
      c.disableScissor();
   }

   private int widget(DrawContext c, TextRenderer tr, int x, int y, String s) {
      int w = tr.getWidth(s) + 10;
      GuiStyle.roundedRect(c, x, y, w, 14, 4, 0x90000000);
      c.drawText(tr, s, x + 5, y + 3, 0xFFEDEFF4, false);
      return y + 17;
   }

   private void key(DrawContext c, TextRenderer tr, int x, int y, int s, String label, boolean down) {
      GuiStyle.roundedRect(c, x, y, s, s, 3, down ? 0xD0FFFFFF : 0x90000000);
      center(c, tr, label, x + s / 2, y + (s - 8) / 2 + 1, down ? 0xFF14161D : 0xFFEDEFF4);
   }

   /** A small fake menu in the chosen GUI type, so the style and theme can be seen before opening the real one. */
   private void mockMenu(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb, float a) {
      EffectPreview.stage(c, x, y, w, h);
      int type = MathHelper.clamp(VoidCyanClient.guiType, 0, GuiTypeDropdown.TYPES.length - 1);
      int ix = x + 12, iy = y + 12, iw = w - 24, ih = h - 24;
      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      switch (type) {
         case 2 -> this.mockOrbit(c, tr, x, y, w, h, prgb);
         case 4 -> this.mockCards(c, tr, ix, iy, iw, ih, prgb);
         default -> this.mockWindow(c, tr, ix, iy, iw, ih, type, prgb);
      }
      c.disableScissor();
   }

   private void mockWindow(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int type, int prgb) {
      int r = switch (type) {
         case 0 -> 0;
         case 3 -> 3;
         default -> 8;
      };
      if (type == 3) {
         GuiStyle.roundedRect(c, x + 6, y + 6, w, h, r, 0x70000000);
         GuiStyle.roundedRect(c, x + 3, y + 3, w, h, r, 0x40000000 | GuiStyle.blend(prgb, 0x000000, 0.6F));
      }
      if (type == 1) GuiStyle.roundedOutline(c, x - 2, y - 2, w + 4, h + 4, r + 2, 0x30000000 | prgb);
      GuiStyle.roundedRect(c, x, y, w, h, r, 0xF5121419);
      GuiStyle.roundedOutline(c, x, y, w, h, r, type == 1 ? 0x90000000 | prgb : 0x22FFFFFF);
      int head = 20;
      GuiStyle.drawLogo(c, x + 6, y + 5, 10, prgb, 1.0F);
      c.drawText(tr, "VoidCyan", x + 20, y + 6, 0xFF000000 | prgb, false);
      c.fill(x + 1, y + head, x + w - 1, y + head + 1, 0x18FFFFFF);
      int listX, listY = y + head + 6, listW;
      if (type == 5) {
         String[] tabs = {"Combat", "Visual", "HUD", "Misc"};
         int tx = x + 8;
         for (int i = 0; i < tabs.length; i++) {
            int tw = tr.getWidth(tabs[i]);
            if (tx + tw > x + w - 8) break;
            c.drawText(tr, tabs[i], tx, listY, i == 1 ? 0xFFFFFFFF : 0xFF8B919C, false);
            if (i == 1) c.fill(tx, listY + 11, tx + tw, listY + 13, 0xFF000000 | prgb);
            tx += tw + 12;
         }
         listX = x + 8;
         listW = w - 16;
         listY += 20;
      } else {
         int side = 26;
         c.fill(x + side, y + head + 1, x + side + 1, y + h - 1, 0x18FFFFFF);
         for (int i = 0; i < 4; i++) {
            int sx = x + 7, sy = listY + i * 18;
            GuiStyle.roundedRect(c, sx, sy, 12, 12, type == 0 ? 0 : 3, i == 1 ? 0xFF000000 | prgb : 0x22FFFFFF);
         }
         listX = x + side + 7;
         listW = w - side - 14;
      }
      for (int i = 0; i < MOCK_MODULES.length; i++) {
         int ry = listY + i * 18;
         if (ry + 16 > y + h - 4) break;
         GuiStyle.roundedRect(c, listX, ry, listW, 16, type == 0 ? 0 : 4, MOCK_ON[i] ? 0x14FFFFFF : 0x08FFFFFF);
         c.drawText(tr, tr.trimToWidth(MOCK_MODULES[i], listW - 30), listX + 5, ry + 4, MOCK_ON[i] ? 0xFFF1F3F7 : 0xFF8B919C, false);
         GuiStyle.toggleSwitch(c, listX + listW - 22, ry + 4, 18, 8, MOCK_ON[i], MOCK_ON[i] ? 1.0F : 0.0F, prgb, 1.0F);
      }
   }

   private void mockCards(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb) {
      c.drawText(tr, "Modules", x, y + 2, 0xFFF1F3F7, false);
      int sw = Math.min(70, w / 3);
      GuiStyle.roundedRect(c, x + w - sw, y, sw, 12, 6, 0x16FFFFFF);
      c.drawText(tr, "Search", x + w - sw + 6, y + 2, 0xFF6F7580, false);
      int cols = 3, gap = 6, cw = (w - gap * (cols - 1)) / cols, top = y + 18, chh = Math.min(48, (h - 18 - gap) / 2);
      for (int i = 0; i < MOCK_MODULES.length; i++) {
         int cx = x + i % cols * (cw + gap), cy = top + i / cols * (chh + gap);
         GuiStyle.roundedRect(c, cx, cy, cw, chh, 6, 0xF0161922);
         GuiStyle.roundedOutline(c, cx, cy, cw, chh, 6, MOCK_ON[i] ? 0x90000000 | prgb : 0x18FFFFFF);
         c.drawItem(new ItemStack(MOCK_ICONS[i]), cx + 6, cy + 5);
         GuiStyle.toggleSwitch(c, cx + cw - 22, cy + 8, 16, 8, MOCK_ON[i], MOCK_ON[i] ? 1.0F : 0.0F, prgb, 1.0F);
         c.drawText(tr, tr.trimToWidth(MOCK_MODULES[i], cw - 10), cx + 5, cy + chh - 13, MOCK_ON[i] ? 0xFFF1F3F7 : 0xFF8B919C, false);
      }
   }

   private void mockOrbit(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int prgb) {
      float cx = x + w / 2.0F, cy = y + h / 2.0F + 4, r = Math.min(w, h) * 0.34F;
      float t = (System.currentTimeMillis() - this.opened) / 1000.0F;
      for (int i = 0; i < 48; i++) {
         float ang = i / 48.0F * MathHelper.TAU;
         EffectPreview.dot(c, cx + MathHelper.cos(ang) * r, cy + MathHelper.sin(ang) * r, 1.2F, prgb, 0.35F);
      }
      for (int i = 0; i < MOCK_ICONS.length; i++) {
         float ang = i / (float)MOCK_ICONS.length * MathHelper.TAU + t * 0.25F - MathHelper.HALF_PI;
         int nx = Math.round(cx + MathHelper.cos(ang) * r), ny = Math.round(cy + MathHelper.sin(ang) * r);
         GuiStyle.roundedRect(c, nx - 12, ny - 12, 24, 24, 12, 0xF0161922);
         GuiStyle.roundedOutline(c, nx - 12, ny - 12, 24, 24, 12, MOCK_ON[i] ? 0xB0000000 | prgb : 0x22FFFFFF);
         c.drawItem(new ItemStack(MOCK_ICONS[i]), nx - 8, ny - 8);
      }
      GuiStyle.drawLogo(c, Math.round(cx) - 13, Math.round(cy) - 13, 26, prgb, 1.0F);
   }
}
