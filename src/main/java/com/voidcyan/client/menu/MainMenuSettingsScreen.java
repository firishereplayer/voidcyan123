package com.voidcyan.client.menu;

import com.voidcyan.client.screen.BaseSettingsScreen;
import com.voidcyan.client.screen.GuiLook;
import com.voidcyan.client.screen.GuiStyle;
import com.voidcyan.client.screen.SettingsStyle;
import com.voidcyan.client.util.ClientFonts;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/**
 * Everything about the custom main menu, with a live copy of it beside the window (at the top of the list when the
 * screen is too narrow) that changes as you edit. Layouts and
 * backgrounds are picked from cards that show the real thing; your own images are uploaded, picked and removed here.
 */
public class MainMenuSettingsScreen extends BaseSettingsScreen {
   private final MenuPreview preview = new MenuPreview();
   private final MenuPreview[] layoutCards = new MenuPreview[MainMenuConfig.LAYOUTS.length];
   private boolean dirty;
   private long dirtyAt;
   /** The image whose remove button was clicked once (a second click removes it). */
   private Path removeArmed;
   private long removeArmedAt;

   public MainMenuSettingsScreen(Screen parent) {
      super(parent, "Main Menu Style");
      MainMenuConfig.ensureLoaded();
      for (int i = 0; i < this.layoutCards.length; i++) {
         this.layoutCards[i] = new MenuPreview();
         this.layoutCards[i].layout = i;
      }
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   @Override
   protected String subtitleOverride() {
      return "Your own title screen: layout, background, buttons and text";
   }

   // ---------------------------------------------------------------- saving

   private void changed() {
      this.dirty = true;
      this.dirtyAt = Util.getMeasuringTimeMs();
   }

   private <T> Consumer<T> on(Consumer<T> set) {
      return v -> {
         set.accept(v);
         this.changed();
      };
   }

   private void saveNow() {
      if (this.dirty) {
         this.dirty = false;
         MainMenuConfig.save();
      }
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      super.render(ctx, mouseX, mouseY, delta);
      if (this.dirty && Util.getMeasuringTimeMs() - this.dirtyAt > 400L) this.saveNow();
   }

   @Override
   public void removed() {
      this.saveNow();
      super.removed();
   }

   @Override
   public void close() {
      this.saveNow();
      super.close();
   }

   // ---------------------------------------------------------------- rows

   private static String pct(int v) {
      return v + "%";
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new PreviewRow());
      this.shownIf(() -> !this.sideOn());

      this.addSection("General");
      this.addBoolean("Custom Main Menu", () -> MainMenuConfig.enabled, this.on(v -> MainMenuConfig.enabled = v));
      this.desc("Replaces Minecraft's title screen with this one.");
      this.addBoolean("Background On Other Menus", () -> MainMenuConfig.bgOnMenus, this.on(v -> MainMenuConfig.bgOnMenus = v));
      this.desc("Singleplayer, Multiplayer and Options use the same background.");
      this.addIntSliderFormatted("Menu Size", 50, 150, () -> MainMenuConfig.scale, this.on(v -> MainMenuConfig.scale = v), MainMenuSettingsScreen::pct);
      this.addEnum("Intro Animation", MainMenuConfig.INTROS, () -> MainMenuConfig.intro, this.on(v -> {
         MainMenuConfig.intro = v;
         this.preview.replay();
      }));
      this.desc("Plays when the title screen opens.");
      this.addIntSliderFormatted("Animation Speed", 0, 300, () -> MainMenuConfig.animSpeed, this.on(v -> MainMenuConfig.animSpeed = v), MainMenuSettingsScreen::pct);
      this.addBoolean("Sounds", () -> MainMenuConfig.sounds, this.on(v -> MainMenuConfig.sounds = v));
      this.desc("A soft tick on hover and a click on press.");

      this.addSection("Layout");
      this.addCustom(new LayoutRow());

      this.addSection("Background");
      this.addCustom(new BackgroundRow());
      this.addEnum("Motion", MainMenuConfig.MOTIONS, () -> MainMenuConfig.motion, this.on(v -> MainMenuConfig.motion = v));
      this.desc("How the picture slowly moves.");
      this.addIntSliderFormatted("Motion Speed", 0, 300, () -> MainMenuConfig.motionSpeed, this.on(v -> MainMenuConfig.motionSpeed = v), MainMenuSettingsScreen::pct);
      this.shownIf(() -> MainMenuConfig.motion != 0);
      this.addIntSliderFormatted("Mouse Parallax", 0, 100, () -> MainMenuConfig.parallax, this.on(v -> MainMenuConfig.parallax = v), MainMenuSettingsScreen::pct);
      this.desc("The background follows your mouse a little.");
      this.addIntSliderFormatted("Brightness", 0, 150, () -> MainMenuConfig.brightness, this.on(v -> MainMenuConfig.brightness = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Vignette", 0, 100, () -> MainMenuConfig.vignette, this.on(v -> MainMenuConfig.vignette = v), MainMenuSettingsScreen::pct);
      this.desc("Darker edges.");
      this.addIntSliderFormatted("Blur", 0, 100, () -> MainMenuConfig.blur, this.on(v -> MainMenuConfig.blur = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Tint Strength", 0, 100, () -> MainMenuConfig.tintStrength, this.on(v -> MainMenuConfig.tintStrength = v), MainMenuSettingsScreen::pct);
      this.desc("Washes the background in one color.");
      this.addColorPicker("Tint Color", () -> MainMenuConfig.tintColor, this.on(v -> MainMenuConfig.tintColor = v & 0xFFFFFF));
      this.shownIf(() -> MainMenuConfig.tintStrength > 0);
      this.addColorPicker("Gradient Top", () -> MainMenuConfig.gradTop, this.on(v -> MainMenuConfig.gradTop = v & 0xFFFFFF));
      this.shownIf(MainMenuSettingsScreen::gradientShown);
      this.addColorPicker("Gradient Bottom", () -> MainMenuConfig.gradBottom, this.on(v -> MainMenuConfig.gradBottom = v & 0xFFFFFF));
      this.shownIf(MainMenuSettingsScreen::gradientShown);
      this.addBoolean("Animate Gradient", () -> MainMenuConfig.gradAnimate, this.on(v -> MainMenuConfig.gradAnimate = v));
      this.shownIf(MainMenuSettingsScreen::gradientShown);

      this.addSection("Your Images");
      this.addCustom(new ImagesRow());
      this.addButton("Upload", "Choose Files", MenuBackgrounds::upload);
      this.desc("PNG, JPG, GIF or MP4. Pick several to make a slideshow.");
      this.addButton("Backgrounds Folder", "Open", MenuBackgrounds::openFolder);
      this.desc("You can also drop files straight into this folder.");
      this.addIntSliderFormatted("Slideshow", 0, 120, () -> MainMenuConfig.slideshow, this.on(v -> MainMenuConfig.slideshow = v), v -> v == 0 ? "Off" : v + "s");
      this.desc("Switches to your next image every few seconds.");
      this.addBoolean("Shuffle", () -> MainMenuConfig.shuffle, this.on(v -> MainMenuConfig.shuffle = v));
      this.shownIf(() -> MainMenuConfig.slideshow > 0);
      this.addEnum("Transition", MainMenuConfig.TRANSITIONS, () -> MainMenuConfig.transition, this.on(v -> MainMenuConfig.transition = v));
      this.shownIf(() -> MainMenuConfig.slideshow > 0);

      this.addSection("Particles");
      this.addEnum("Style", MainMenuConfig.PARTICLES, () -> MainMenuConfig.particles, this.on(v -> MainMenuConfig.particles = v));
      this.desc("Auto picks what suits the background.");
      this.addIntSliderFormatted("Amount", 0, 300, () -> MainMenuConfig.particleAmount, this.on(v -> MainMenuConfig.particleAmount = v), MainMenuSettingsScreen::pct);
      this.shownIf(MainMenuSettingsScreen::particlesShown);
      this.addIntSliderFormatted("Speed", 0, 300, () -> MainMenuConfig.particleSpeed, this.on(v -> MainMenuConfig.particleSpeed = v), MainMenuSettingsScreen::pct);
      this.shownIf(MainMenuSettingsScreen::particlesShown);
      this.addIntSliderFormatted("Size", 25, 300, () -> MainMenuConfig.particleSize, this.on(v -> MainMenuConfig.particleSize = v), MainMenuSettingsScreen::pct);
      this.shownIf(MainMenuSettingsScreen::particlesShown);
      this.addEnum("Color", MainMenuConfig.COLOR_MODES, () -> MainMenuConfig.particleColorMode, this.on(v -> MainMenuConfig.particleColorMode = v));
      this.shownIf(MainMenuSettingsScreen::particlesShown);
      this.addColorPicker("Particle Color", () -> MainMenuConfig.particleColor, this.on(v -> MainMenuConfig.particleColor = v & 0xFFFFFF));
      this.shownIf(() -> particlesShown() && MainMenuConfig.particleColorMode == 2);
      this.addBoolean("React To Mouse", () -> MainMenuConfig.particleMouse, this.on(v -> MainMenuConfig.particleMouse = v));
      this.shownIf(MainMenuSettingsScreen::particlesShown);
      this.desc("Particles move out of the way of your mouse.");

      this.addSection("Buttons & Panels");
      this.addEnum("Accent", MainMenuConfig.ACCENT_MODES, () -> MainMenuConfig.accentMode, this.on(v -> MainMenuConfig.accentMode = v));
      this.desc("The color of highlights, icons and glows.");
      this.addColorPicker("Accent Color", () -> MainMenuConfig.accentColor, this.on(v -> MainMenuConfig.accentColor = v & 0xFFFFFF));
      this.shownIf(() -> MainMenuConfig.accentMode == 1);
      this.addEnum("Hover Style", MainMenuConfig.HOVERS, () -> MainMenuConfig.hoverStyle, this.on(v -> MainMenuConfig.hoverStyle = v));
      this.desc("What a button does under your mouse. Try it on the preview.");
      this.addEnum("Labels", MainMenuConfig.LABELS, () -> MainMenuConfig.labels, this.on(v -> MainMenuConfig.labels = v));
      this.addIntSliderFormatted("Panel Opacity", 0, 100, () -> MainMenuConfig.panelOpacity, this.on(v -> MainMenuConfig.panelOpacity = v), MainMenuSettingsScreen::pct);
      this.addBoolean("Frosted Glass", () -> MainMenuConfig.glassBlur, this.on(v -> MainMenuConfig.glassBlur = v));
      this.desc("Panels blur the background behind them.");
      this.addIntSliderFormatted("Roundness", 0, 200, () -> MainMenuConfig.roundness, this.on(v -> MainMenuConfig.roundness = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Glow", 0, 100, () -> MainMenuConfig.glow, this.on(v -> MainMenuConfig.glow = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Border", 0, 100, () -> MainMenuConfig.border, this.on(v -> MainMenuConfig.border = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Icon Size", 50, 200, () -> MainMenuConfig.iconSize, this.on(v -> MainMenuConfig.iconSize = v), MainMenuSettingsScreen::pct);
      this.addIntSliderFormatted("Text Size", 50, 200, () -> MainMenuConfig.textSize, this.on(v -> MainMenuConfig.textSize = v), MainMenuSettingsScreen::pct);
      this.addBoolean("Use Client Font", () -> MainMenuConfig.fontFollow, this.on(v -> MainMenuConfig.fontFollow = v));
      this.desc("Off: pick a font just for the main menu.");
      this.addDropdown("Font", () -> ClientFonts.NAMES, () -> ClientFonts.NAMES[ClientFonts.fromCode(MainMenuConfig.fontCode, 0)], this.on(name -> {
         int i = ClientFonts.indexOf(name);
         MainMenuConfig.fontCode = ClientFonts.code(Math.max(0, i));
      }));
      this.shownIf(() -> !MainMenuConfig.fontFollow);
      this.addBoolean("Red Quit Button", () -> MainMenuConfig.quitRed, this.on(v -> MainMenuConfig.quitRed = v));

      this.addSection("Title");
      this.addBoolean("Show Title", () -> MainMenuConfig.showTitle, this.on(v -> MainMenuConfig.showTitle = v));
      this.addInputField("Title Text", () -> MainMenuConfig.titleText, this.on(v -> MainMenuConfig.titleText = v));
      this.shownIf(() -> MainMenuConfig.showTitle);
      this.addEnum("Title Style", MainMenuConfig.TITLE_STYLES, () -> MainMenuConfig.titleStyle, this.on(v -> MainMenuConfig.titleStyle = v));
      this.shownIf(() -> MainMenuConfig.showTitle);
      this.addColorPicker("Title Color", () -> MainMenuConfig.titleColor, this.on(v -> MainMenuConfig.titleColor = v & 0xFFFFFF));
      this.shownIf(() -> MainMenuConfig.showTitle && MainMenuConfig.titleStyle != 2);
      this.addIntSliderFormatted("Title Size", 50, 200, () -> MainMenuConfig.titleSize, this.on(v -> MainMenuConfig.titleSize = v), MainMenuSettingsScreen::pct);
      this.shownIf(() -> MainMenuConfig.showTitle);
      this.addIntSliderFormatted("Title Glow", 0, 100, () -> MainMenuConfig.titleGlow, this.on(v -> MainMenuConfig.titleGlow = v), MainMenuSettingsScreen::pct);
      this.shownIf(() -> MainMenuConfig.showTitle);
      this.addBoolean("Title Shadow", () -> MainMenuConfig.titleShadow, this.on(v -> MainMenuConfig.titleShadow = v));
      this.shownIf(() -> MainMenuConfig.showTitle);
      this.addBoolean("Logo", () -> MainMenuConfig.showLogo, this.on(v -> MainMenuConfig.showLogo = v));
      this.desc("The VoidCyan mark next to the title.");
      this.addEnum("Splash Text", MainMenuConfig.SPLASH_MODES, () -> MainMenuConfig.splashMode, this.on(v -> MainMenuConfig.splashMode = v));
      this.desc("The little tilted line by the title.");
      this.addInputField("Your Splash", () -> MainMenuConfig.splashText, this.on(v -> MainMenuConfig.splashText = v));
      this.shownIf(() -> MainMenuConfig.splashMode == 1);
      this.addColorPicker("Splash Color", () -> MainMenuConfig.splashColor, this.on(v -> MainMenuConfig.splashColor = v & 0xFFFFFF));
      this.shownIf(() -> MainMenuConfig.splashMode != 2);
      this.addBoolean("Splash Bounce", () -> MainMenuConfig.splashBounce, this.on(v -> MainMenuConfig.splashBounce = v));
      this.shownIf(() -> MainMenuConfig.splashMode != 2);
      this.addBoolean("Version Line", () -> MainMenuConfig.showVersion, this.on(v -> MainMenuConfig.showVersion = v));
      this.desc("Minecraft version and how many mods.");

      this.addSection("Extras");
      this.addBoolean("News Card", () -> MainMenuConfig.showNews, this.on(v -> MainMenuConfig.showNews = v));
      this.addInputField("News Title", () -> MainMenuConfig.newsTitle, this.on(v -> MainMenuConfig.newsTitle = v));
      this.shownIf(() -> MainMenuConfig.showNews);
      this.addInputField("News Lines", () -> MainMenuConfig.newsText, this.on(v -> MainMenuConfig.newsText = v));
      this.shownIf(() -> MainMenuConfig.showNews);
      this.desc("Put a | between lines. Write your own notes or reminders.");
      this.addBoolean("Profile", () -> MainMenuConfig.showProfile, this.on(v -> MainMenuConfig.showProfile = v));
      this.desc("Your skin and name.");
      this.addBoolean("Corner Buttons", () -> MainMenuConfig.showCorner, this.on(v -> MainMenuConfig.showCorner = v));
      this.desc("Language, accessibility, VoidCyan and this editor.");
      this.addBoolean("Realms Button", () -> MainMenuConfig.showRealms, this.on(v -> MainMenuConfig.showRealms = v));
      this.addBoolean("Mods Button", () -> MainMenuConfig.showMods, this.on(v -> MainMenuConfig.showMods = v));
      this.desc("Shows when Mod Menu is installed.");
      this.addBoolean("Copyright Line", () -> MainMenuConfig.showCopyright, this.on(v -> MainMenuConfig.showCopyright = v));
      this.addEnum("Clock", MainMenuConfig.CLOCKS, () -> MainMenuConfig.clock, this.on(v -> MainMenuConfig.clock = v));

      this.addSection("More");
      this.addButton("Edit Layout", "Edit", () -> this.client.setScreen(new MenuEditScreen(this)));
      this.desc("Move and resize every part of the menu. Clicking the preview opens it too.");
      this.addButton("Full Screen Preview", "Open", () -> MenuPreview.openFull(this));
      this.addButton("Replay Intro", "Replay", this.preview::replay);
      this.addButton("Main Menu Tour", "Start", () -> this.client.setScreen(new MainMenuTutorialScreen(this)));
      this.desc("A quick walk through layouts, backgrounds and your own images.");
      this.addButton("Reset Everything", "Reset", () -> {
         MainMenuConfig.reset();
         this.dirty = false;
         this.preview.replay();
         this.rebuild();
      });
      this.desc("Every main menu option back to how it started.");
   }

   private static boolean gradientShown() {
      int b = MainMenuConfig.background;
      return b == MenuBackgrounds.GRADIENT || b == MenuBackgrounds.YOUR_IMAGES && MenuBackgrounds.userImages().isEmpty();
   }

   private static boolean particlesShown() {
      return MainMenuConfig.particles != 1;
   }

   // ---------------------------------------------------------------- helpers for the custom rows

   /** Width the rows get, before the first frame tells us. */
   private int rowWidth(int last) {
      if (last > 0) return last;
      float k = sizeK();
      return Math.max(200, panelWidth(Math.round(Math.max(1, this.width) / k)) - 36);
   }

   private static int fg() {
      return 0xFF000000 | SettingsStyle.textColor;
   }

   private static int muted() {
      return 0xFF000000 | SettingsStyle.mutedColor;
   }

   private static int chipH() {
      return Math.max(10, GuiLook.chipHeight);
   }

   /** A card frame: accent ring when picked, a soft white ring on hover. */
   private static void frame(DrawContext ctx, int x, int y, int w, int h, boolean picked, boolean hover, int accent) {
      if (picked) {
         GuiStyle.roundedOutline(ctx, x - 2, y - 2, w + 4, h + 4, 5, 0xFF000000 | accent);
         GuiStyle.roundedOutline(ctx, x - 1, y - 1, w + 2, h + 2, 4, 0xFF000000 | accent);
      } else if (hover) {
         GuiStyle.roundedOutline(ctx, x - 1, y - 1, w + 2, h + 2, 4, 0x99FFFFFF);
      } else {
         GuiStyle.roundedOutline(ctx, x - 1, y - 1, w + 2, h + 2, 4, 0x33FFFFFF);
      }
   }

   private int columns(int w) {
      return w >= 420 ? 5 : w >= 250 ? 4 : 3;
   }

   // ---------------------------------------------------------------- live preview beside the window

   private static final String[] PILLS = {"Edit Layout", "Full Screen", "Replay Intro", "Take the Tour"};
   private static final String[] PILLS_SHORT = {"Edit", "Full", "Replay", "Tour"};
   private static final int SIDE_PAD = 10, SIDE_HEAD = 16;
   /** Smallest live preview worth docking beside the window. */
   private static final int SIDE_MIN = 132;

   /** Width of the preview beside the window, or 0 when the screen is too narrow (it then sits at the top of the list). */
   private int sidePreviewW(int sw, int sh) {
      int free = sw - dockedPanelWidth(sw, SIDE_MIN + SIDE_PAD * 2) - BESIDE_GAP - 20 - SIDE_PAD * 2;
      int byHeight = (sh - 20 - this.sideExtraH()) * 16 / 9;
      int w = Math.min(Math.min(free, 640), byHeight);
      return w >= SIDE_MIN ? w : 0;
   }

   /** Height of the side panel apart from the preview: title, buttons and caption. */
   private int sideExtraH() {
      return SIDE_PAD + SIDE_HEAD + 8 + chipH() + 6 + 9 + SIDE_PAD;
   }

   private boolean sideOn() {
      float k = sizeK();
      return this.sidePreviewW(Math.round(Math.max(1, this.width) / k), Math.round(Math.max(1, this.height) / k)) > 0;
   }

   @Override
   protected int besideWidth(int sw, int sh) {
      int w = this.sidePreviewW(sw, sh);
      return w > 0 ? w + SIDE_PAD * 2 : 0;
   }

   /** x, y, w, h of the side panel and the preview inside it (x, y, w, h), in the window's scaled space. */
   private int[] side(int x) {
      float k = sizeK();
      int sh = Math.round(Math.max(1, this.height) / k);
      int pvw = this.sidePreviewW(Math.round(Math.max(1, this.width) / k), sh), pvh = pvw * 9 / 16;
      int w = pvw + SIDE_PAD * 2, h = pvh + this.sideExtraH(), y = (sh - h) / 2;
      return new int[]{x, y, w, h, x + SIDE_PAD, y + SIDE_PAD + SIDE_HEAD, pvw, pvh};
   }

   @Override
   protected void renderBeside(DrawContext ctx, int x, int mx, int my, int accent) {
      int[] s = this.side(x);
      var tr = this.textRenderer;
      besideBox(ctx, s[0], s[1], s[2], s[3]);
      int px = s[4], py = s[5], pw = s[6], ph = s[7];
      GuiStyle.text(ctx, tr, "Live Preview", px, s[1] + SIDE_PAD + 1, fg());
      // A softly pulsing dot: it is the real menu, updating as you change things
      float pulse = 0.55F + 0.45F * (float)Math.sin(Util.getMeasuringTimeMs() / 260.0);
      String live = "Live";
      int lw = tr.getWidth(live), lx = px + pw - lw;
      GuiStyle.text(ctx, tr, live, lx, s[1] + SIDE_PAD + 1, muted());
      GuiStyle.roundedRect(ctx, lx - 8, s[1] + SIDE_PAD + 3, 4, 4, 2, (int)(255 * pulse) << 24 | accent & 0xFFFFFF);

      GuiStyle.roundedRect(ctx, px - 3, py - 3, pw + 6, ph + 6, 6, 0x66000000);
      this.preview.draw(ctx, px, py, pw, ph, true);
      GuiStyle.roundedOutline(ctx, px - 1, py - 1, pw + 2, ph + 2, 3, 0x55FFFFFF);

      int cy = py + ph + 8;
      this.pills(ctx, px, cy, pw, mx, my, accent);
      MainMenu.Action hov = this.preview.hovered();
      String cap;
      if (hov != null) {
         cap = hov.label;
      } else {
         int lay = Math.max(0, Math.min(MainMenuConfig.LAYOUTS.length - 1, MainMenuConfig.layout));
         int bg = Math.max(0, Math.min(MenuBackgrounds.CHOICE_NAMES.length - 1, MainMenuConfig.background));
         cap = MainMenuConfig.LAYOUTS[lay] + " layout - " + MenuBackgrounds.CHOICE_NAMES[bg] + " - click it to edit";
      }
      if (tr.getWidth(cap) > pw) cap = tr.trimToWidth(cap, pw - tr.getWidth("..")).stripTrailing() + "..";
      GuiStyle.text(ctx, tr, cap, px, cy + chipH() + 6, hov != null ? 0xFF000000 | accent : muted());
   }

   @Override
   protected boolean clickBeside(double mx, double my, int x) {
      int[] s = this.side(x);
      if (!GuiStyle.inRect(mx, my, s[0], s[1], s[2], s[3])) return false;
      int r = this.preview.click();
      if (r == 2) this.client.setScreen(new MenuEditScreen(this));
      if (r != 0) return true;
      int hit = this.pills(null, s[4], s[5] + s[7] + 8, s[6], mx, my, 0);
      if (hit >= 0) this.pill(hit);
      return true;
   }

   /** The buttons under a preview: draws them (when ctx is set) and returns the one under the mouse, or -1. */
   private int pills(DrawContext ctx, int x, int y, int w, double mx, double my, int accent) {
      var tr = this.textRenderer;
      String[] names = PILLS;
      int total = -4;
      for (String n : names) total += GuiStyle.chipWidth(tr, n) + 4;
      if (total > w) names = PILLS_SHORT;
      int cx = x, hit = -1;
      for (int i = 0; i < names.length; i++) {
         int cw = GuiStyle.chipWidth(tr, names[i]);
         boolean hov = GuiStyle.inRect(mx, my, cx, y, cw, chipH());
         if (hov) hit = i;
         if (ctx != null) GuiStyle.chip(ctx, tr, names[i], cx, y, false, hov ? 1.0F : 0.0F, accent, 1.0F);
         cx += cw + 4;
      }
      return hit;
   }

   private void pill(int i) {
      switch (i) {
         case 0 -> this.client.setScreen(new MenuEditScreen(this));
         case 1 -> MenuPreview.openFull(this);
         case 2 -> this.preview.replay();
         default -> this.client.setScreen(new MainMenuTutorialScreen(this));
      }
   }

   // ---------------------------------------------------------------- live preview at the top (narrow screens)

   private final class PreviewRow implements CustomRow {
      int lastW;

      @Override
      public int height() {
         int w = MainMenuSettingsScreen.this.rowWidth(this.lastW);
         return 6 + w * 9 / 16 + 8 + chipH() + 8;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         this.lastW = w;
         int ph = w * 9 / 16, py = y + 6;
         GuiStyle.roundedRect(ctx, x - 3, py - 3, w + 6, ph + 6, 6, 0x66000000);
         MainMenuSettingsScreen.this.preview.draw(ctx, x, py, w, ph, true);
         GuiStyle.roundedOutline(ctx, x - 1, py - 1, w + 2, ph + 2, 3, 0x55FFFFFF);

         var tr = MainMenuSettingsScreen.this.textRenderer;
         int cy = py + ph + 8, cx = x;
         for (String s : PILLS) cx += GuiStyle.chipWidth(tr, s) + 4;
         MainMenuSettingsScreen.this.pills(ctx, x, cy, w, mx, my, accent);
         MainMenu.Action hov = MainMenuSettingsScreen.this.preview.hovered();
         String hint = hov != null ? hov.label : "Live preview - click it to edit";
         int hw = tr.getWidth(hint);
         if (cx + hw + 6 < x + w) GuiStyle.text(ctx, tr, hint, x + w - hw, cy + (chipH() - 8) / 2, hov != null ? 0xFF000000 | accent : muted());
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         MainMenuSettingsScreen s = MainMenuSettingsScreen.this;
         int r = s.preview.click();
         if (r == 1) return true;
         if (r == 2) {
            s.client.setScreen(new MenuEditScreen(s));
            return true;
         }
         int ph = w * 9 / 16, hit = s.pills(null, x, y + 6 + ph + 8, w, mx, my, 0);
         if (hit < 0) return false;
         s.pill(hit);
         return true;
      }
   }

   // ---------------------------------------------------------------- layout cards

   private final class LayoutRow implements CustomRow {
      int lastW;

      private int cols() {
         return MainMenuSettingsScreen.this.rowWidth(this.lastW) >= 420 ? 4 : 2;
      }

      private int cardW(int w) {
         int c = this.cols();
         return (w - 8 * (c - 1)) / c;
      }

      @Override
      public int height() {
         int w = MainMenuSettingsScreen.this.rowWidth(this.lastW);
         int cw = this.cardW(w), ch = cw * 9 / 16;
         int rows = (MainMenuConfig.LAYOUTS.length + this.cols() - 1) / this.cols();
         return 6 + rows * (ch + 16) + (rows - 1) * 6 + 14;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         this.lastW = w;
         var tr = MainMenuSettingsScreen.this.textRenderer;
         int c = this.cols(), cw = this.cardW(w), ch = cw * 9 / 16;
         int hovered = -1;
         for (int i = 0; i < MainMenuConfig.LAYOUTS.length; i++) {
            int cx = x + i % c * (cw + 8), cy = y + 6 + i / c * (ch + 22);
            boolean picked = MainMenuConfig.layout == i, hov = GuiStyle.inRect(mx, my, cx, cy, cw, ch + 14);
            if (hov) hovered = i;
            MainMenuSettingsScreen.this.layoutCards[i].draw(ctx, cx, cy, cw, ch, false);
            frame(ctx, cx, cy, cw, ch, picked, hov, accent);
            String name = MainMenuConfig.LAYOUTS[i];
            GuiStyle.textCentered(ctx, tr, name, cx + cw / 2, cy + ch + 4, picked ? 0xFF000000 | accent : hov ? fg() : muted());
         }
         int rows = (MainMenuConfig.LAYOUTS.length + c - 1) / c;
         int dy = y + 6 + rows * (ch + 16) + (rows - 1) * 6 + 2;
         String d = MainMenuConfig.LAYOUT_DESCS[hovered >= 0 ? hovered : MainMenuConfig.layout];
         GuiStyle.text(ctx, tr, tr.trimToWidth(d, w), x, dy, muted());
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         int c = this.cols(), cw = this.cardW(w), ch = cw * 9 / 16;
         for (int i = 0; i < MainMenuConfig.LAYOUTS.length; i++) {
            int cx = x + i % c * (cw + 8), cy = y + 6 + i / c * (ch + 22);
            if (GuiStyle.inRect(mx, my, cx, cy, cw, ch + 14)) {
               if (MainMenuConfig.layout != i) {
                  MainMenuConfig.layout = i;
                  MainMenuSettingsScreen.this.preview.replay();
                  MainMenuSettingsScreen.this.changed();
               }
               return true;
            }
         }
         return false;
      }
   }

   // ---------------------------------------------------------------- background cards

   private final class BackgroundRow implements CustomRow {
      int lastW;

      @Override
      public int height() {
         int w = MainMenuSettingsScreen.this.rowWidth(this.lastW);
         int c = MainMenuSettingsScreen.this.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         int rows = (MenuBackgrounds.CHOICES + c - 1) / c;
         return 6 + rows * (ch + 14) + (rows - 1) * 6 + 4;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         this.lastW = w;
         var tr = MainMenuSettingsScreen.this.textRenderer;
         int c = MainMenuSettingsScreen.this.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         for (int i = 0; i < MenuBackgrounds.CHOICES; i++) {
            int cx = x + i % c * (cw + 6), cy = y + 6 + i / c * (ch + 20);
            boolean picked = MainMenuConfig.background == i, hov = GuiStyle.inRect(mx, my, cx, cy, cw, ch + 12);
            ctx.enableScissor(cx, cy, cx + cw, cy + ch);
            MenuBackgrounds.drawChoiceThumb(ctx, i, cx, cy, cw, ch);
            ctx.disableScissor();
            if (i == MenuBackgrounds.YOUR_IMAGES && MenuBackgrounds.userImages().isEmpty()) {
               GuiStyle.textCentered(ctx, tr, "+ Upload", cx + cw / 2, cy + ch / 2 - 4, hov ? 0xFF000000 | accent : fg());
            } else if (i == MenuBackgrounds.RANDOM) {
               GuiStyle.textCentered(ctx, tr, "?", cx + cw / 2, cy + ch / 2 - 4, 0xFFFFFFFF);
            }
            frame(ctx, cx, cy, cw, ch, picked, hov, accent);
            String name = tr.trimToWidth(MenuBackgrounds.CHOICE_NAMES[i], cw);
            GuiStyle.textCentered(ctx, tr, name, cx + cw / 2, cy + ch + 3, picked ? 0xFF000000 | accent : hov ? fg() : muted());
         }
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         int c = MainMenuSettingsScreen.this.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         for (int i = 0; i < MenuBackgrounds.CHOICES; i++) {
            int cx = x + i % c * (cw + 6), cy = y + 6 + i / c * (ch + 20);
            if (GuiStyle.inRect(mx, my, cx, cy, cw, ch + 12)) {
               MainMenuConfig.background = i;
               if (i == MenuBackgrounds.RANDOM) MenuBackgrounds.onTitleOpened();
               if (i == MenuBackgrounds.YOUR_IMAGES && MenuBackgrounds.userImages().isEmpty()) MenuBackgrounds.upload();
               MainMenuSettingsScreen.this.changed();
               return true;
            }
         }
         return false;
      }
   }

   // ---------------------------------------------------------------- your images

   private final class ImagesRow implements CustomRow {
      int lastW;

      private int tiles() {
         return MenuBackgrounds.userImages().size() + 1;
      }

      @Override
      public int height() {
         int w = MainMenuSettingsScreen.this.rowWidth(this.lastW);
         int c = MainMenuSettingsScreen.this.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         int rows = (this.tiles() + c - 1) / c;
         return 6 + rows * (ch + 14) + (rows - 1) * 6 + 16;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         this.lastW = w;
         MainMenuSettingsScreen s = MainMenuSettingsScreen.this;
         var tr = s.textRenderer;
         List<Path> imgs = MenuBackgrounds.userImages();
         int c = s.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         if (s.removeArmed != null && Util.getMeasuringTimeMs() - s.removeArmedAt > 3000L) s.removeArmed = null;
         for (int t = 0; t < imgs.size() + 1; t++) {
            int cx = x + t % c * (cw + 6), cy = y + 6 + t / c * (ch + 20);
            boolean hov = GuiStyle.inRect(mx, my, cx, cy, cw, ch + 12);
            if (t == 0) {
               // The upload tile
               GuiStyle.roundedRect(ctx, cx, cy, cw, ch, 4, hov ? 0x33FFFFFF : 0x1AFFFFFF);
               GuiStyle.roundedOutline(ctx, cx, cy, cw, ch, 4, hov ? 0xFF000000 | accent : 0x55FFFFFF);
               GuiStyle.textCentered(ctx, tr, "+", cx + cw / 2, cy + ch / 2 - 9, hov ? 0xFF000000 | accent : fg());
               GuiStyle.textCentered(ctx, tr, "Upload", cx + cw / 2, cy + ch / 2 + 1, hov ? 0xFF000000 | accent : fg());
               GuiStyle.textCentered(ctx, tr, "Add your own", cx + cw / 2, cy + ch + 3, muted());
               continue;
            }
            Path p = imgs.get(t - 1);
            String file = p.getFileName().toString();
            boolean picked = MainMenuConfig.background == MenuBackgrounds.YOUR_IMAGES && file.equals(MainMenuConfig.imageName);
            ctx.enableScissor(cx, cy, cx + cw, cy + ch);
            if (!MenuBackgrounds.drawUserThumb(ctx, p, cx, cy, cw, ch)) {
               ctx.fillGradient(cx, cy, cx + cw, cy + ch, 0xFF1C1A2A, 0xFF0E1018);
               boolean video = MenuBackgrounds.isVideo(p);
               GuiStyle.textCentered(ctx, tr, video ? "VIDEO" : "Loading", cx + cw / 2, cy + ch / 2 - 4, video ? 0xFF000000 | accent : muted());
            }
            ctx.disableScissor();
            frame(ctx, cx, cy, cw, ch, picked, hov, accent);
            if (hov) {
               boolean armed = p.equals(s.removeArmed);
               int bx = cx + cw - 13, by = cy + 2;
               boolean overX = GuiStyle.inRect(mx, my, bx, by, 11, 11);
               GuiStyle.roundedRect(ctx, bx, by, 11, 11, 3, armed ? 0xFFE0405A : overX ? 0xDD3A1820 : 0xAA000000);
               GuiStyle.textCentered(ctx, tr, "x", bx + 6, by + 1, 0xFFFFFFFF);
            }
            String label = p.equals(s.removeArmed) ? "Click x again" : tr.trimToWidth(file, cw);
            GuiStyle.textCentered(ctx, tr, label, cx + cw / 2, cy + ch + 3, p.equals(s.removeArmed) ? 0xFFE0405A : picked ? 0xFF000000 | accent : hov ? fg() : muted());
         }
         int rows = (imgs.size() + 1 + c - 1) / c;
         int sy = y + 6 + rows * (ch + 14) + (rows - 1) * 6 + 4;
         String st = MenuBackgrounds.status;
         if (st == null || st.isEmpty()) st = imgs.isEmpty() ? "No images yet - upload one or use the folder." : imgs.size() + (imgs.size() == 1 ? " image" : " images") + " - click one to use it";
         if (tr.getWidth(st) > w) st = tr.trimToWidth(st, w - tr.getWidth("..")).stripTrailing() + "..";
         GuiStyle.text(ctx, tr, st, x, sy, muted());
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         MainMenuSettingsScreen s = MainMenuSettingsScreen.this;
         List<Path> imgs = MenuBackgrounds.userImages();
         int c = s.columns(w), cw = (w - 6 * (c - 1)) / c, ch = cw * 9 / 16;
         for (int t = 0; t < imgs.size() + 1; t++) {
            int cx = x + t % c * (cw + 6), cy = y + 6 + t / c * (ch + 20);
            if (!GuiStyle.inRect(mx, my, cx, cy, cw, ch + 12)) continue;
            if (t == 0) {
               MenuBackgrounds.upload();
               return true;
            }
            Path p = imgs.get(t - 1);
            if (GuiStyle.inRect(mx, my, cx + cw - 13, cy + 2, 11, 11)) {
               if (p.equals(s.removeArmed)) {
                  s.removeArmed = null;
                  MenuBackgrounds.remove(p);
                  s.changed();
               } else {
                  s.removeArmed = p;
                  s.removeArmedAt = Util.getMeasuringTimeMs();
               }
               return true;
            }
            MenuBackgrounds.selectImage(p.getFileName().toString());
            s.changed();
            return true;
         }
         return false;
      }
   }
}
