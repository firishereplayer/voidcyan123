package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import com.voidcyan.client.util.ClientFonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Editor for {@link GuiLook}: a live preview of the ClickGUI, then one tab per part (window, glow, sidebar, top bar,
 * module buttons, toggles, extras) where every size, roundness, transparency and color can be set.
 */
public class GuiLookScreen extends BaseSettingsScreen {
   private static final String[] PAGES = {"Themes", "Window", "Glow", "Sidebar", "Top Bar", "Modules", "Toggles", "Square", "Fonts", "Extras", "Effects"};
   private static final int TAB_COLS = 5;
   private static int page = 0;
   private String flash;
   private long flashAt;
   /** The real GUI, live, beside the window (or at the top of the list on a narrow screen). */
   private CustomRow pvRow;
   private final SidePreview side = new SidePreview(this, GuiLookScreen::previewKind, () -> !classicType(VoidCyanClient.guiType), this::useIt,
      () -> "Theme: " + (GuiLook.preset >= 0 ? GuiLook.PRESETS[GuiLook.preset] : "Custom") + " - click it for full screen");

   public GuiLookScreen(Screen parent) {
      super(parent, "Main GUI Style");
   }

   private static boolean classicType(int t) {
      return t == 0 || t == 1 || t == 3;
   }

   /** The classic GUI in use (Square, Cool or 3D), or Cool when another GUI is in use. */
   private static int previewKind() {
      return classicType(VoidCyanClient.guiType) ? VoidCyanClient.guiType : 1;
   }

   private void useIt() {
      VoidCyanClient.guiType = 1;
      VoidCyanClient.saveConfig();
      VoidCyanClient.openMainGui(this.client, null);
   }

   /** Where the tab row starts: right at the top when the preview is docked beside the window. */
   private int tabsY() {
      return this.side.on() || this.pvRow == null ? 0 : 26 + this.pvRow.height() - 2;
   }

   @Override
   protected int besideWidth(int sw, int sh) {
      return this.side.besideWidth(sw, sh);
   }

   @Override
   protected void renderBeside(DrawContext ctx, int x, int mx, int my, int accent) {
      this.side.render(ctx, x, mx, my, accent);
   }

   @Override
   protected boolean clickBeside(double mx, double my, int x) {
      return this.side.click(mx, my, x);
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   @Override
   protected String subtitleOverride() {
      if (this.flash != null && System.currentTimeMillis() - this.flashAt < 2500L) return this.flash;
      return "Theme: " + (GuiLook.preset >= 0 ? GuiLook.PRESETS[GuiLook.preset] : "Custom") + "  -  Esc shows it on the real GUI";
   }

   /** The editor opened on one of its tabs. */
   static GuiLookScreen onPage(Screen parent, int tab) {
      page = Math.max(0, Math.min(PAGES.length - 1, tab));
      return new GuiLookScreen(parent);
   }

   /** Dev visual test: scroll the tabs to the top like a tab click does. */
   void uiTestScrollToTabs() {
      this.scrollTo(this.tabsY());
   }

   /** Dev visual test: open the editor on a given tab. */
   static void uiTestPage(int p) {
      page = p;
   }

   private void flash(String message) {
      this.flash = message;
      this.flashAt = System.currentTimeMillis();
   }

   /** Any hand edit turns the theme into "Custom". */
   private static <T> Consumer<T> mark(Consumer<T> c) {
      return v -> {
         c.accept(v);
         GuiLook.preset = -1;
      };
   }

   /** A color that can be left on automatic: a switch for "custom", then the picker (picking also turns it on). */
   private void autoColor(String label, IntSupplier get, IntConsumer set, int fallback) {
      this.addBoolean("Custom " + label, () -> get.getAsInt() >= 0, mark(v -> set.accept(v ? fallback : -1)));
      this.addColorPicker(label, () -> get.getAsInt() >= 0 ? get.getAsInt() : fallback, mark(v -> set.accept(v & 0xFFFFFF)));
   }

   /** A number that can be left on automatic (-1): an "Auto" switch, then the slider. */
   private void autoInt(String label, int min, int max, int manual, IntSupplier get, IntConsumer set) {
      this.addBoolean("Auto " + label, () -> get.getAsInt() < 0, mark(v -> set.accept(v ? -1 : manual)));
      this.addIntSlider(label, min, max, () -> Math.max(min, get.getAsInt()), mark(v -> set.accept(v)), () -> get.getAsInt() >= 0);
   }

   private void slider(String label, int min, int max, IntSupplier get, IntConsumer set) {
      this.addIntSlider(label, min, max, get::getAsInt, mark(v -> set.accept(v)));
   }

   // ---- custom rows ----

   /** Tabs that pick which part's options are listed below. */
   private void addPageTabs() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return (PAGES.length + TAB_COLS - 1) / TAB_COLS * 24 + 8;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int cw = (w - 6 * (TAB_COLS - 1)) / TAB_COLS, a = accent & 0xFFFFFF;
            for (int i = 0; i < PAGES.length; i++) {
               int bx = x + i % TAB_COLS * (cw + 6), by = y + 4 + i / TAB_COLS * 24;
               boolean sel = i == page, hov = GuiStyle.inRect(mx, my, bx, by, cw, 18);
               Round.rect(ctx, bx, by, cw, 18, pr(18), sel ? alpha(255, a) : SettingsStyle.overlay(hov ? 0x1C : 0x0C));
               if (!sel) Round.outline(ctx, bx, by, cw, 18, pr(18), hov ? alpha(0xA0, a) : SettingsStyle.overlay(0x18));
               String n = ellipsis(PAGES[i], cw - 6);
               text(ctx, n, bx + (cw - tr().getWidth(n)) / 2, by + 5, sel ? onAccent(a) : hov ? fg() : soft());
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            int cw = (w - 6 * (TAB_COLS - 1)) / TAB_COLS;
            for (int i = 0; i < PAGES.length; i++) {
               int bx = x + i % TAB_COLS * (cw + 6), by = y + 4 + i / TAB_COLS * 24;
               if (GuiStyle.inRect(mx, my, bx, by, cw, 18)) {
                  page = i;
                  // Rebuild after this click finishes, not while the rows are being walked
                  MinecraftClient.getInstance().send(() -> {
                     GuiLookScreen.this.rebuild();
                     GuiLookScreen.this.scrollTo(GuiLookScreen.this.tabsY());
                  });
                  return true;
               }
            }

            return false;
         }
      });
   }

   private static final int COLS = 5;

   private void addThemeButtons() {
      int rows = (GuiLook.PRESETS.length + COLS - 1) / COLS;
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return rows * 24 + 6;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int cw = (w - 6 * (COLS - 1)) / COLS;
            for (int i = 0; i < GuiLook.PRESETS.length; i++) {
               int bx = x + i % COLS * (cw + 6), by = y + 4 + i / COLS * 24;
               boolean sel = i == GuiLook.preset, hov = GuiStyle.inRect(mx, my, bx, by, cw, 18);
               int a = accent & 0xFFFFFF;
               Round.rect(ctx, bx, by, cw, 18, pr(18), sel ? alpha(255, a) : SettingsStyle.overlay(hov ? 0x1C : 0x0C));
               if (!sel) Round.outline(ctx, bx, by, cw, 18, pr(18), hov ? alpha(0xA0, a) : SettingsStyle.overlay(0x18));
               String n = ellipsis(GuiLook.PRESETS[i], cw - 6);
               text(ctx, n, bx + (cw - tr().getWidth(n)) / 2, by + 5, sel ? onAccent(a) : hov ? fg() : soft());
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            int cw = (w - 6 * (COLS - 1)) / COLS;
            for (int i = 0; i < GuiLook.PRESETS.length; i++) {
               int bx = x + i % COLS * (cw + 6), by = y + 4 + i / COLS * 24;
               if (GuiStyle.inRect(mx, my, bx, by, cw, 18)) {
                  GuiLook.applyPreset(i);
                  GuiLookScreen.this.flash(GuiLook.PRESETS[i] + " applied");
                  return true;
               }
            }

            return false;
         }
      });
   }

   // ---- pages ----

   @Override
   protected void buildSettings() {
      if (this.side.on()) {
         // The real GUI is already beside the window
      } else {
         this.addSection("Preview");
         this.pvRow = this.side.row();
         this.addCustom(this.pvRow);
      }
      this.addPageTabs();
      this.addSection(PAGES[page]);
      switch (page) {
         case 1 -> this.windowPage();
         case 2 -> this.glowPage();
         case 3 -> this.sidebarPage();
         case 4 -> this.topBarPage();
         case 5 -> this.modulesPage();
         case 6 -> this.togglesPage();
         case 7 -> this.squarePage();
         case 8 -> this.fontsPage();
         case 9 -> this.extrasPage();
         case 10 -> this.effectsPage();
         default -> this.themesPage();
      }
   }

   private void themesPage() {
      this.addThemeButtons();
      this.addButton("Surprise Me", "Randomize", () -> {
         GuiLook.randomize();
         this.flash("Random look rolled - click again for another");
      });
      this.addButton("Share Look", "Copy Code", () -> {
         MinecraftClient.getInstance().keyboard.setClipboard(GuiLook.exportCode());
         this.flash("GUI style code copied to the clipboard");
      });
      this.addButton("Use a Look Code", "Paste", () -> {
         boolean ok = GuiLook.importCode(MinecraftClient.getInstance().keyboard.getClipboard());
         this.flash(ok ? "GUI style applied from the clipboard" : "No GUI style code in the clipboard");
      });
      this.addButton("Reset", "Reset Theme", () -> {
         GuiLook.applyPreset(Math.max(0, GuiLook.preset));
         this.flash("Theme reset to its defaults");
      });
      this.addButton("First-Launch Tour", "Replay", () -> com.voidcyan.client.module.Onboarding.replay(this));
   }

   private void windowPage() {
      this.slider("Width (% of screen)", 30, 100, () -> GuiLook.windowWidth, v -> GuiLook.windowWidth = v);
      this.slider("Height (% of screen)", 30, 100, () -> GuiLook.windowHeight, v -> GuiLook.windowHeight = v);
      this.slider("Corner Roundness", 0, 40, () -> GuiLook.windowRadius, v -> GuiLook.windowRadius = v);
      this.slider("Transparency", 0, 100, () -> 0 + 100 - GuiLook.windowOpacity, v -> GuiLook.windowOpacity = 0 + 100 - v);
      this.autoColor("Window Color", () -> GuiLook.windowColor, v -> GuiLook.windowColor = v, 0x0C0A12);
      this.slider("Outline Strength", 0, 100, () -> GuiLook.outlineOpacity, v -> GuiLook.outlineOpacity = v);
      this.slider("Darken Behind GUI", 0, 100, () -> GuiLook.backdropDim, v -> GuiLook.backdropDim = v);
   }

   private void glowPage() {
      this.addEnum("Glow Color", GuiLook.GLOW_MODES, () -> GuiLook.glowMode, mark(v -> GuiLook.glowMode = v));
      this.addColorPicker("Custom Glow Color", () -> GuiLook.glowColor, mark(v -> GuiLook.glowColor = v));
      this.slider("Strength (%)", 0, 400, () -> GuiLook.glowStrength, v -> GuiLook.glowStrength = v);
      this.slider("Size", 0, 80, () -> GuiLook.glowSize, v -> GuiLook.glowSize = v);
      this.addBoolean("Pulse", () -> GuiLook.glowPulse, mark(v -> GuiLook.glowPulse = v));
      this.desc("The glow slowly breathes in and out");
   }

   private void sidebarPage() {
      this.slider("Sidebar Width", 100, 280, () -> GuiLook.sidebarWidth, v -> GuiLook.sidebarWidth = v);
      this.autoInt("Sidebar Roundness", 0, 40, 12, () -> GuiLook.sidebarRadius, v -> GuiLook.sidebarRadius = v);
      this.slider("Sidebar Transparency", 0, 100, () -> 0 + 100 - GuiLook.sidebarOpacity, v -> GuiLook.sidebarOpacity = 0 + 100 - v);
      this.autoColor("Sidebar Color", () -> GuiLook.sidebarColor, v -> GuiLook.sidebarColor = v, 0x07090D);
      this.autoInt("Divider Line", 0, 100, 16, () -> GuiLook.sidebarDivider, v -> GuiLook.sidebarDivider = v);
      this.addSection("Category Buttons");
      this.slider("Height", 10, 48, () -> GuiLook.catButtonHeight, v -> GuiLook.catButtonHeight = v);
      this.slider("Spacing", 0, 24, () -> GuiLook.catButtonSpacing, v -> GuiLook.catButtonSpacing = v);
      this.slider("Roundness", 0, 24, () -> GuiLook.catButtonRadius, v -> GuiLook.catButtonRadius = v);
      this.slider("Highlight Strength (%)", 0, 300, () -> GuiLook.catButtonOpacity, v -> GuiLook.catButtonOpacity = v);
      this.slider("Icon Size", 6, 32, () -> GuiLook.catIconSize, v -> GuiLook.catIconSize = v);
      this.addSection("Logo");
      this.slider("Logo Size", 8, 48, () -> GuiLook.logoSize, v -> GuiLook.logoSize = v);
      this.autoInt("Logo Roundness", 0, 24, 6, () -> GuiLook.logoRadius, v -> GuiLook.logoRadius = v);
      this.slider("Brand Box Roundness", 0, 20, () -> GuiLook.brandRadius, v -> GuiLook.brandRadius = v);
      this.addSection("Profile Card");
      this.slider("Card Roundness", 0, 38, () -> GuiLook.profileRadius, v -> GuiLook.profileRadius = v);
      this.slider("Card Transparency (%)", 0, 170, () -> 0 + 170 - GuiLook.profileOpacity, v -> GuiLook.profileOpacity = 0 + 170 - v);
      this.slider("Card Border (%)", 0, 300, () -> GuiLook.profileBorder, v -> GuiLook.profileBorder = v);
      this.autoColor("Card Color", () -> GuiLook.profileColor, v -> GuiLook.profileColor = v, 0x10131A);
      this.slider("Page Button Size", 8, 24, () -> GuiLook.pageButtonSize, v -> GuiLook.pageButtonSize = v);
      this.slider("Page Button Roundness", 0, 12, () -> GuiLook.pageButtonRadius, v -> GuiLook.pageButtonRadius = v);
   }

   private void topBarPage() {
      this.slider("Title Size (%)", 60, 400, () -> GuiLook.titleScale, v -> GuiLook.titleScale = v);
      this.addSection("Search Bar");
      this.addIntSlider("Width (0 = auto)", 0, 400, () -> GuiLook.searchWidth, mark(v -> GuiLook.searchWidth = v == 0 ? 0 : Math.max(60, v)));
      this.slider("Height", 10, 40, () -> GuiLook.searchHeight, v -> GuiLook.searchHeight = v);
      this.slider("Roundness", 0, 20, () -> GuiLook.searchRadius, v -> GuiLook.searchRadius = v);
      this.slider("Transparency (%)", 0, 150, () -> 0 + 150 - GuiLook.searchOpacity, v -> GuiLook.searchOpacity = 0 + 150 - v);
      this.slider("Border (%)", 0, 280, () -> GuiLook.searchBorder, v -> GuiLook.searchBorder = v);
      this.autoColor("Search Color", () -> GuiLook.searchColor, v -> GuiLook.searchColor = v, 0x14101C);
      this.addSection("Buttons (A-Z, Enabled, Categories)");
      this.slider("Height", 10, 40, () -> GuiLook.chipHeight, v -> GuiLook.chipHeight = v);
      this.slider("Width", 4, 30, () -> GuiLook.buttonPadding, v -> GuiLook.buttonPadding = v);
      this.slider("Roundness", 0, 20, () -> GuiLook.buttonRadius, v -> GuiLook.buttonRadius = v);
      this.slider("Transparency (%)", 0, 100, () -> 0 + 100 - GuiLook.buttonOpacity, v -> GuiLook.buttonOpacity = 0 + 100 - v);
      this.autoColor("Button Color", () -> GuiLook.chipColor, v -> GuiLook.chipColor = v, 0x1C1724);
   }

   private void modulesPage() {
      this.addIntSlider("Button Height (0 = auto)", 0, 120, () -> GuiLook.cardHeight, mark(v -> GuiLook.cardHeight = v == 0 ? 0 : Math.max(18, v)));
      this.slider("Spacing", 0, 40, () -> GuiLook.cardGap, v -> GuiLook.cardGap = v);
      this.addIntSlider("Columns (0 = auto)", 0, 4, () -> GuiLook.columns, mark(v -> GuiLook.columns = v));
      this.autoInt("Roundness", 0, 60, 12, () -> GuiLook.cardRadius, v -> GuiLook.cardRadius = v);
      this.slider("Border Thickness", 0, 6, () -> GuiLook.cardBorder, v -> GuiLook.cardBorder = v);
      this.addTransparency("Transparency", 0, 100, () -> VoidCyanClient.guiCardOpacity, mark(v -> VoidCyanClient.guiCardOpacity = v));
      this.autoColor("Button Color", () -> GuiLook.cardColor, v -> GuiLook.cardColor = v, 0x161220);
      this.autoColor("Enabled Button Color", () -> GuiLook.cardOnColor, v -> GuiLook.cardOnColor = v, 0x1E2A40);
      this.addEnum("Enabled Look", GuiLook.ENABLED_STYLES, () -> GuiLook.enabledStyle, mark(v -> GuiLook.enabledStyle = v));
      this.desc("How a turned-on module stands out");
      this.slider("Hover Lift", 0, 12, () -> GuiLook.hoverLift, v -> GuiLook.hoverLift = v);
      this.addBoolean("Hover Glow", () -> GuiLook.hoverGlow, mark(v -> GuiLook.hoverGlow = v));
      this.addEnum("Hover Style", GuiLook.HOVER_STYLES, () -> GuiLook.hoverStyle, mark(v -> GuiLook.hoverStyle = v));
      this.desc("The effect on the module under the mouse");
      this.autoColor("Hover Color", () -> GuiLook.hoverColor, v -> GuiLook.hoverColor = v, 0x5AD7FF);
      this.addBoolean("Tilted 3D GUIs", () -> VoidCyanClient.tiltedGuis, v -> VoidCyanClient.tiltedGuis = v);
      this.desc("The 3D UI panel turned at an angle, emote and cosmetic previews seen from above");
      this.addBoolean("Descriptions", () -> GuiLook.cardDescriptions, mark(v -> GuiLook.cardDescriptions = v));
      this.addBoolean("Colored Names When On", () -> GuiLook.accentNames, mark(v -> GuiLook.accentNames = v));
      this.addEnum("Name Color When On", GuiLook.NAME_ON_MODES, () -> GuiLook.nameOnMode, mark(v -> {
         GuiLook.nameOnMode = v;
         GuiLook.accentNames = true;
      }));
      this.addColorPicker("Name On Color", () -> GuiLook.nameOnColor, mark(v -> {
         GuiLook.nameOnColor = v & 0xFFFFFF;
         if (GuiLook.nameOnMode == 0) GuiLook.nameOnMode = 1;
      }));
      this.addColorPicker("Name On Color 2", () -> GuiLook.nameOnColor2, mark(v -> GuiLook.nameOnColor2 = v & 0xFFFFFF));
      this.desc("The second color is for Gradient and Flow");
      this.addSection("Panel Behind The List");
      this.slider("Panel Roundness", 0, 40, () -> GuiLook.contentRadius, v -> GuiLook.contentRadius = v);
      this.slider("Panel Transparency (%)", 0, 180, () -> 0 + 180 - GuiLook.contentOpacity, v -> GuiLook.contentOpacity = 0 + 180 - v);
      this.autoColor("Panel Color", () -> GuiLook.contentColor, v -> GuiLook.contentColor = v, 0x100C18);
   }

   private void togglesPage() {
      this.addEnum("Style", GuiLook.TOGGLE_STYLES, () -> GuiLook.toggleStyle, mark(v -> GuiLook.toggleStyle = v));
      this.slider("Overall Size (%)", 40, 250, () -> GuiLook.toggleScale, v -> GuiLook.toggleScale = v);
      this.slider("Width", 12, 100, () -> GuiLook.toggleWidth, v -> GuiLook.toggleWidth = v);
      this.slider("Height", 6, 40, () -> GuiLook.toggleHeight, v -> GuiLook.toggleHeight = v);
      this.autoInt("Roundness", 0, 20, 4, () -> GuiLook.toggleRadius, v -> GuiLook.toggleRadius = v);
      this.slider("Knob Size (%)", 20, 100, () -> GuiLook.knobSize, v -> GuiLook.knobSize = v);
      this.autoColor("On Color", () -> GuiLook.toggleOnColor, v -> GuiLook.toggleOnColor = v, 0x3FD7E6);
      this.autoColor("Off Color", () -> GuiLook.toggleOffColor, v -> GuiLook.toggleOffColor = v, 0x232630);
      this.autoColor("Knob Color", () -> GuiLook.knobColor, v -> GuiLook.knobColor = v, 0xF5F2F8);
   }

   private void squarePage() {
      this.addEnum("GUI Accent", GuiLook.ACCENT_MODES, () -> GuiLook.accentMode, mark(v -> GuiLook.accentMode = v));
      this.desc("Your client theme color, a color just for this GUI, or a cycling rainbow");
      this.addColorPicker("Custom Accent", () -> GuiLook.accentColor, mark(v -> {
         GuiLook.accentColor = v & 0xFFFFFF;
         GuiLook.accentMode = 1;
      }));
      this.addBoolean("Blur Behind GUI", () -> GuiLook.squareBlur, mark(v -> GuiLook.squareBlur = v));
      this.slider("Dim Behind GUI", 0, 100, () -> GuiLook.squareDim, v -> GuiLook.squareDim = v);
      this.slider("Top Shine (%)", 0, 300, () -> GuiLook.topSheen, v -> GuiLook.topSheen = v);
      this.addSection("Categories");
      this.addEnum("Selected Look", GuiLook.CAT_STYLES, () -> GuiLook.catSelectStyle, mark(v -> GuiLook.catSelectStyle = v));
      this.slider("Hover Strength (%)", 0, 300, () -> GuiLook.catHover, v -> GuiLook.catHover = v);
      this.addBoolean("Icons", () -> GuiLook.catIcons, mark(v -> GuiLook.catIcons = v));
      this.addBoolean("\"CATEGORIES\" Label", () -> GuiLook.catLabel, mark(v -> GuiLook.catLabel = v));
      this.slider("List Starts At", 20, 200, () -> GuiLook.catTop, v -> GuiLook.catTop = v);
      this.addSection("Brand");
      this.addBoolean("Show Logo And Name", () -> GuiLook.showBrand, mark(v -> GuiLook.showBrand = v));
      this.addInputField("Name", () -> GuiLook.brandName, mark(v -> GuiLook.brandName = v));
      this.addInputField("Subtitle", () -> GuiLook.brandSub, mark(v -> GuiLook.brandSub = v));
      this.addSection("Profile Card");
      this.slider("Card Height", 30, 140, () -> GuiLook.profileHeight, v -> GuiLook.profileHeight = v);
      this.addBoolean("Player Head", () -> GuiLook.playerHead, mark(v -> GuiLook.playerHead = v));
      this.addBoolean("Player Name", () -> GuiLook.playerName, mark(v -> GuiLook.playerName = v));
      this.addSection("Top Bar");
      this.addBoolean("Search Bar", () -> GuiLook.showSearch, mark(v -> GuiLook.showSearch = v));
      this.addBoolean("A-Z And Enabled Buttons", () -> GuiLook.showSortButtons, mark(v -> GuiLook.showSortButtons = v));
      this.addInputField("Page Title", () -> GuiLook.pageTitle, mark(v -> GuiLook.pageTitle = v));
      this.desc("Empty shows \"Modules\"");
      this.addSection("Module Text");
      this.slider("Text Indent", 4, 40, () -> GuiLook.namePadding, v -> GuiLook.namePadding = v);
      this.autoColor("Name Color", () -> GuiLook.nameColor, v -> GuiLook.nameColor = v, 0xFFFFFF);
      this.slider("Description Strength", 0, 100, () -> GuiLook.descOpacity, v -> GuiLook.descOpacity = v);
      this.autoColor("Description Color", () -> GuiLook.descColor, v -> GuiLook.descColor = v, 0xFFFFFF);
      this.addBoolean("Settings Arrow", () -> GuiLook.showChevron, mark(v -> GuiLook.showChevron = v));
   }

   private static final int FONT_COLS = 4;

   /** Every font as a button written in that font. */
   private void fontsPage() {
      this.addBoolean("Font Outside VoidCyan", () -> ClientFonts.everywhere, v -> ClientFonts.everywhere = v);
      int rows = (ClientFonts.NAMES.length + FONT_COLS - 1) / FONT_COLS;
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return rows * 26 + 6;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int cw = (w - 6 * (FONT_COLS - 1)) / FONT_COLS, a = accent & 0xFFFFFF;
            for (int i = 0; i < ClientFonts.NAMES.length; i++) {
               int bx = x + i % FONT_COLS * (cw + 6), by = y + 4 + i / FONT_COLS * 26;
               boolean sel = i == ClientFonts.font, hov = GuiStyle.inRect(mx, my, bx, by, cw, 20);
               Round.rect(ctx, bx, by, cw, 20, pr(20), sel ? alpha(255, a) : SettingsStyle.overlay(hov ? 0x1C : 0x0C));
               if (!sel) Round.outline(ctx, bx, by, cw, 20, pr(20), hov ? alpha(0xA0, a) : SettingsStyle.overlay(0x18));
               var label = ClientFonts.sampleFit(tr(), i, ClientFonts.NAMES[i], cw - 10);
               ctx.drawText(tr(), label, bx + (cw - tr().getWidth(label)) / 2, by + 6, sel ? onAccent(a) : hov ? fg() : soft(), false);
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            int cw = (w - 6 * (FONT_COLS - 1)) / FONT_COLS;
            for (int i = 0; i < ClientFonts.NAMES.length; i++) {
               int bx = x + i % FONT_COLS * (cw + 6), by = y + 4 + i / FONT_COLS * 26;
               if (GuiStyle.inRect(mx, my, bx, by, cw, 20)) {
                  ClientFonts.font = i;
                  GuiLookScreen.this.flash(ClientFonts.NAMES[i] + " font selected");
                  return true;
               }
            }

            return false;
         }
      });
   }

   private void extrasPage() {
      this.addSection("Scrollbar");
      this.slider("Scrollbar Width", 1, 14, () -> GuiLook.scrollbarWidth, v -> GuiLook.scrollbarWidth = v);
      this.autoInt("Scrollbar Roundness", 0, 7, 2, () -> GuiLook.scrollbarRadius, v -> GuiLook.scrollbarRadius = v);
      this.slider("Scrollbar Transparency (%)", 0, 130, () -> 0 + 130 - GuiLook.scrollbarOpacity, v -> GuiLook.scrollbarOpacity = 0 + 130 - v);
      this.autoColor("Scrollbar Color", () -> GuiLook.scrollbarColor, v -> GuiLook.scrollbarColor = v, 0xFFFFFF);
      this.addSection("Text & Motion");
      this.addBoolean("Text Shadow", () -> GuiLook.textShadow, mark(v -> GuiLook.textShadow = v));
      this.addIntSlider("Open Animation (ms)", 0, 1000, () -> VoidCyanClient.guiAnimationDurationMs, v -> VoidCyanClient.guiAnimationDurationMs = v / 10 * 10);
   }

   private void effectsPage() {
      this.addEnum("Window Line", GuiLook.EDGE_STYLES, () -> GuiLook.edgeLine, mark(v -> GuiLook.edgeLine = v));
      this.desc("A line around the window: solid, pulsing, rainbow, a running light, or corners");
      this.addIntSlider("Line Thickness", 1, 6, () -> GuiLook.edgeThickness, mark(v -> GuiLook.edgeThickness = v), () -> GuiLook.edgeLine > 0);
      this.addIntSlider("Line Strength (%)", 0, 100, () -> GuiLook.edgeOpacity, mark(v -> GuiLook.edgeOpacity = v), () -> GuiLook.edgeLine > 0);
      this.autoColor("Line Color", () -> GuiLook.edgeColor, v -> GuiLook.edgeColor = v, GuiLook.accent() & 0xFFFFFF);
      this.addSection("Behind The GUI");
      this.addEnum("Particles", GuiParticles.KINDS, () -> GuiLook.bgParticles, mark(v -> GuiLook.bgParticles = v));
      this.desc("Petals, snow, stars, embers, bubbles or fireflies drifting behind the window");
      IntSupplier on = () -> GuiLook.bgParticles;
      this.addIntSlider("Particle Amount", 0, GuiParticles.MAX, () -> GuiLook.bgParticleCount, mark(v -> GuiLook.bgParticleCount = v), () -> on.getAsInt() > 0);
      this.addIntSlider("Particle Speed (%)", 0, 300, () -> GuiLook.bgParticleSpeed, mark(v -> GuiLook.bgParticleSpeed = v), () -> on.getAsInt() > 0);
      this.addIntSlider("Particle Size (%)", 30, 300, () -> GuiLook.bgParticleSize, mark(v -> GuiLook.bgParticleSize = v), () -> on.getAsInt() > 0);
      this.addIntSlider("Particle Opacity (%)", 0, 100, () -> GuiLook.bgParticleOpacity, mark(v -> GuiLook.bgParticleOpacity = v), () -> on.getAsInt() > 0);
      this.addIntSlider("Wind", -40, 40, () -> GuiLook.bgParticleWind, mark(v -> GuiLook.bgParticleWind = v), () -> on.getAsInt() > 0);
      this.autoColor("Particle Color", () -> GuiLook.bgParticleColor, v -> GuiLook.bgParticleColor = v,
         GuiParticles.autoColor(Math.max(1, GuiLook.bgParticles), GuiLook.accent() & 0xFFFFFF) & 0xFFFFFF);
      this.slider("Edge Vignette (%)", 0, 100, () -> GuiLook.bgVignette, v -> GuiLook.bgVignette = v);
      this.desc("Darkens the edges of the screen around the GUI");
      this.slider("Center Glow (%)", 0, 60, () -> GuiLook.bgGlow, v -> GuiLook.bgGlow = v);
      this.desc("A soft light in the theme color behind the window");
   }
}
