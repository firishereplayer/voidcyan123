package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * GUI type "Standard Client": one window, categories as tabs (or a sidebar) and the modules as a grid of tiles.
 * Its whole look lives in {@link StandardLook} and is edited from the Customize panel.
 */
public class StandardGuiScreen extends AltGuiScreen {
   private static final String[] COLUMN_NAMES = {"Auto", "1", "2", "3", "4", "5", "6"};
   /** Toggle choices, and the shared toggle shape each one draws (-1 = no toggle on the tile). */
   private static final String[] TOGGLES = {"Switch", "Filled tile", "Checkbox", "Button", "Radio", "Square switch", "Hidden"};
   private static final int[] TOGGLE_SHAPE = {0, -1, 2, 1, 3, 4, -1};
   /** Remembered so coming back from a module's settings lands at the same spot. */
   private static float savedScroll = 0.0F;

   private float scroll = savedScroll, scrollTarget = savedScroll;
   private int scrollMax = 0;
   private int rowStep = 50;
   private List<Row> ordered = new ArrayList<>();
   private String orderKey = null;
   private final List<Opt> opts = new ArrayList<>();

   public StandardGuiScreen() {
      List<Opt> o = this.opts;
      o.add(new Head("Colors"));
      o.add(new Pick("Accent", new String[]{"Client theme", "Custom"}, () -> StandardLook.accentMode, v -> StandardLook.accentMode = v));
      o.add(new Col("Accent color", () -> StandardLook.accent, v -> {
         StandardLook.accent = v;
         StandardLook.accentMode = 1;
      }));
      o.add(new Col("Background", () -> StandardLook.background, v -> StandardLook.background = v));
      o.add(new Col("Background bottom", () -> StandardLook.background2, v -> StandardLook.background2 = v, () -> StandardLook.background));
      o.add(new Slide("Background dim", 0, 100, 1, "%", () -> StandardLook.backgroundOpacity, v -> StandardLook.backgroundOpacity = v));
      o.add(new Col("Window", () -> StandardLook.window, v -> StandardLook.window = v));
      o.add(new Slide("Window opacity", 30, 100, 1, "%", () -> StandardLook.windowOpacity, v -> StandardLook.windowOpacity = v));
      o.add(new Col("Tile", () -> StandardLook.tile, v -> StandardLook.tile = v));
      o.add(new Slide("Tile opacity", 0, 100, 1, "%", () -> StandardLook.tileOpacity, v -> StandardLook.tileOpacity = v));
      o.add(new Col("Text", () -> StandardLook.text, v -> StandardLook.text = v));

      o.add(new Head("Tile colors"));
      o.add(new Col("Enabled tile", () -> StandardLook.tileOnColor, v -> StandardLook.tileOnColor = v, this::autoTileOn));
      o.add(new Col("Hovered tile", () -> StandardLook.tileHoverColor, v -> StandardLook.tileHoverColor = v, () -> mix(this.tileRgb(), this.textRgb(), StandardLook.hoverBrighten / 100.0F)));
      o.add(new Col("Tile border", () -> StandardLook.tileBorderColor, v -> StandardLook.tileBorderColor = v, this::tileRgb));
      o.add(new Col("Enabled mark", () -> StandardLook.tileOnBorderColor, v -> StandardLook.tileOnBorderColor = v, this::accent));
      o.add(new Col("Name color", () -> StandardLook.nameColor, v -> StandardLook.nameColor = v, this::textRgb));
      o.add(new Col("Enabled name", () -> StandardLook.nameOnColor, v -> StandardLook.nameOnColor = v, this::textRgb));
      o.add(new Col("Description color", () -> StandardLook.descColor, v -> StandardLook.descColor = v, () -> mix(this.tileRgb(), this.textRgb(), 0.5F)));
      o.add(new Col("Icon box", () -> StandardLook.iconBoxColor, v -> StandardLook.iconBoxColor = v, () -> mix(this.tileRgb(), this.textRgb(), 0.06F)));
      o.add(new Col("Enabled icon box", () -> StandardLook.iconBoxOnColor, v -> StandardLook.iconBoxOnColor = v, () -> StandardLook.toggleStyle == 1 ? mix(this.autoTileOn(), contrast(this.autoTileOn()), 0.18F) : mix(this.tileRgb(), this.textRgb(), 0.11F)));
      o.add(new Col("Icon color", () -> StandardLook.iconColor, v -> StandardLook.iconColor = v, () -> mix(this.tileRgb(), this.textRgb(), 0.5F)));
      o.add(new Col("Enabled icon", () -> StandardLook.iconOnColor, v -> StandardLook.iconOnColor = v, () -> StandardLook.toggleStyle == 1 ? contrast(this.autoTileOn()) : this.textRgb()));
      o.add(new Col("Toggle on", () -> StandardLook.toggleOnColor, v -> StandardLook.toggleOnColor = v, () -> onTrack(this.accent())));
      o.add(new Col("Toggle off", () -> StandardLook.toggleOffColor, v -> StandardLook.toggleOffColor = v, () -> mix(this.surface(), this.textRgb(), 0.16F)));
      o.add(new Col("Toggle knob", () -> StandardLook.knobColor, v -> StandardLook.knobColor = v, () -> 0xFFFFFF));
      o.add(new Col("Gear color", () -> StandardLook.gearColor, v -> StandardLook.gearColor = v, () -> mix(this.tileRgb(), this.textRgb(), 0.4F)));

      o.add(new Head("Window"));
      o.add(new Slide("Width", 45, 98, 1, "%", () -> StandardLook.windowWidth, v -> StandardLook.windowWidth = v));
      o.add(new Slide("Height", 45, 98, 1, "%", () -> StandardLook.windowHeight, v -> StandardLook.windowHeight = v));
      o.add(new Slide("Move left / right", -100, 100, 5, "", () -> StandardLook.offsetX, v -> StandardLook.offsetX = v));
      o.add(new Slide("Move up / down", -100, 100, 5, "", () -> StandardLook.offsetY, v -> StandardLook.offsetY = v));
      o.add(new Slide("Corner radius", 0, 24, 1, "", () -> StandardLook.radius, v -> StandardLook.radius = v));
      o.add(new Slide("Padding", 4, 24, 1, "", () -> StandardLook.padding, v -> StandardLook.padding = v));
      o.add(new Tog("Border", () -> StandardLook.border, () -> StandardLook.border = !StandardLook.border));
      o.add(new Col("Border color", () -> StandardLook.borderColor, v -> StandardLook.borderColor = v, () -> mix(this.surface(), this.textRgb(), 0.08F)));
      o.add(new Tog("Shadow", () -> StandardLook.shadow, () -> StandardLook.shadow = !StandardLook.shadow));
      o.add(new Slide("Shadow size", 2, 40, 1, "", () -> StandardLook.shadowSize, v -> StandardLook.shadowSize = v));
      o.add(new Slide("Shadow strength", 0, 100, 1, "%", () -> StandardLook.shadowStrength, v -> StandardLook.shadowStrength = v));
      o.add(new Col("Shadow color", () -> StandardLook.shadowColor, v -> StandardLook.shadowColor = v));

      o.add(new Head("Header"));
      o.add(new Tog("Name in the corner", () -> StandardLook.showBrand, () -> StandardLook.showBrand = !StandardLook.showBrand));
      o.add(new Txt("Name text", 24, () -> StandardLook.brandText, v -> StandardLook.brandText = v));
      o.add(new Col("Name text color", () -> StandardLook.headerColor, v -> StandardLook.headerColor = v, this::textRgb));
      o.add(new Slide("Header height", 14, 26, 1, "", () -> StandardLook.headerHeight, v -> StandardLook.headerHeight = v));
      o.add(new Tog("Line under the header", () -> StandardLook.headerDivider, () -> StandardLook.headerDivider = !StandardLook.headerDivider));
      o.add(new Tog("Search box", () -> StandardLook.showSearch, () -> StandardLook.showSearch = !StandardLook.showSearch));
      o.add(new Slide("Search width", 80, 320, 5, "", () -> StandardLook.searchWidth, v -> StandardLook.searchWidth = v));
      o.add(new Col("Search color", () -> StandardLook.searchColor, v -> StandardLook.searchColor = v, () -> mix(this.surface(), this.textRgb(), 0.07F)));
      o.add(new Slide("Header button radius", 0, 13, 1, "", () -> StandardLook.chipRadius, v -> StandardLook.chipRadius = v));
      o.add(new Tog("Header buttons with text", () -> StandardLook.buttonLabels, () -> StandardLook.buttonLabels = !StandardLook.buttonLabels));
      o.add(new Col("Header button color", () -> StandardLook.chipColor, v -> StandardLook.chipColor = v, () -> mix(this.surface(), this.textRgb(), 0.07F)));
      o.add(new Col("Header button text", () -> StandardLook.chipTextColor, v -> StandardLook.chipTextColor = v, () -> mix(this.surface(), this.textRgb(), 0.72F)));
      o.add(new Tog("\"3 of 12 on\" line", () -> StandardLook.showStatus, () -> StandardLook.showStatus = !StandardLook.showStatus));
      o.add(new Col("\"3 of 12 on\" color", () -> StandardLook.statusColor, v -> StandardLook.statusColor = v, () -> mix(this.surface(), this.textRgb(), 0.45F)));

      o.add(new Head("Categories"));
      o.add(new Pick("Categories", new String[]{"Top tabs", "Sidebar"}, () -> StandardLook.tabsPosition, v -> StandardLook.tabsPosition = v));
      o.add(new Pick("Tab look", new String[]{"Pills", "Underline", "Boxed", "Text"}, () -> StandardLook.tabStyle, v -> StandardLook.tabStyle = v));
      o.add(new Pick("Tab align", new String[]{"Left", "Center", "Fill"}, () -> StandardLook.tabAlign, v -> StandardLook.tabAlign = v));
      o.add(new Slide("Tab height", 14, 28, 1, "", () -> StandardLook.tabHeight, v -> StandardLook.tabHeight = v));
      o.add(new Slide("Tab gap", 0, 14, 1, "", () -> StandardLook.tabGap, v -> StandardLook.tabGap = v));
      o.add(new Slide("Tab radius", 0, 14, 1, "", () -> StandardLook.tabRadius, v -> StandardLook.tabRadius = v));
      o.add(new Tog("Tab icons", () -> StandardLook.tabIcons, () -> StandardLook.tabIcons = !StandardLook.tabIcons));
      o.add(new Tog("Module counts", () -> StandardLook.tabCounts, () -> StandardLook.tabCounts = !StandardLook.tabCounts));
      o.add(new Col("Tab color", () -> StandardLook.tabColor, v -> StandardLook.tabColor = v, () -> mix(this.surface(), this.textRgb(), 0.04F)));
      o.add(new Col("Open tab color", () -> StandardLook.tabActiveColor, v -> StandardLook.tabActiveColor = v, () -> StandardLook.tabStyle == 0 ? mix(this.surface(), this.textRgb(), 0.1F) : this.accent()));
      o.add(new Col("Tab text", () -> StandardLook.tabTextColor, v -> StandardLook.tabTextColor = v, () -> mix(this.surface(), this.textRgb(), 0.6F)));
      o.add(new Col("Open tab text", () -> StandardLook.tabActiveTextColor, v -> StandardLook.tabActiveTextColor = v, () -> StandardLook.tabStyle == 0 ? this.textRgb() : contrast(this.accent())));
      o.add(new Pick("Sidebar side", new String[]{"Left", "Right"}, () -> StandardLook.sidebarSide, v -> StandardLook.sidebarSide = v));
      o.add(new Slide("Sidebar width", 70, 170, 2, "", () -> StandardLook.sidebarWidth, v -> StandardLook.sidebarWidth = v));
      o.add(new Slide("Sidebar row height", 16, 30, 1, "", () -> StandardLook.sidebarRow, v -> StandardLook.sidebarRow = v));
      o.add(new Col("Sidebar color", () -> StandardLook.sidebarColor, v -> StandardLook.sidebarColor = v, this::surface));

      o.add(new Head("Tiles"));
      o.add(new Pick("Columns", COLUMN_NAMES, () -> StandardLook.columns, v -> StandardLook.columns = v));
      o.add(new Slide("Tile width (auto columns)", 90, 260, 5, "", () -> StandardLook.minTileWidth, v -> StandardLook.minTileWidth = v));
      o.add(new Slide("Tile height", 24, 72, 1, "", () -> StandardLook.tileHeight, v -> StandardLook.tileHeight = v));
      o.add(new Slide("Gap", 0, 16, 1, "", () -> StandardLook.tileGap, v -> StandardLook.tileGap = v));
      o.add(new Slide("Tile radius", 0, 20, 1, "", () -> StandardLook.tileRadius, v -> StandardLook.tileRadius = v));
      o.add(new Slide("Tile padding", 3, 16, 1, "", () -> StandardLook.tilePadding, v -> StandardLook.tilePadding = v));
      o.add(new Pick("Enabled look", new String[]{"Outline", "Side bar", "Glow", "Underline", "Tint", "None"}, () -> StandardLook.enabledStyle, v -> StandardLook.enabledStyle = v));
      o.add(new Slide("Hover brighten", 0, 30, 1, "%", () -> StandardLook.hoverBrighten, v -> StandardLook.hoverBrighten = v));
      o.add(new Slide("Hover lift", 0, 4, 1, "", () -> StandardLook.hoverLift, v -> StandardLook.hoverLift = v));
      o.add(new Slide("Scrollbar width", 0, 8, 1, "", () -> StandardLook.scrollbarWidth, v -> StandardLook.scrollbarWidth = v));
      o.add(new Col("Scrollbar color", () -> StandardLook.scrollbarColor, v -> StandardLook.scrollbarColor = v, () -> mix(this.surface(), this.textRgb(), 0.3F)));
      o.add(new Tog("Enabled first", () -> StandardLook.enabledFirst, () -> StandardLook.enabledFirst = !StandardLook.enabledFirst));
      o.add(new Tog("A to Z", () -> StandardLook.alphabetical, () -> StandardLook.alphabetical = !StandardLook.alphabetical));

      o.add(new Head("Tile content"));
      o.add(new Slide("Name size", 75, 150, 5, "%", () -> StandardLook.nameScale, v -> StandardLook.nameScale = v));
      o.add(new Tog("Descriptions", () -> StandardLook.showDescription, () -> StandardLook.showDescription = !StandardLook.showDescription));
      o.add(new Slide("Description lines", 1, 3, 1, "", () -> StandardLook.descLines, v -> StandardLook.descLines = v));
      o.add(new Slide("Description size", 50, 100, 5, "%", () -> StandardLook.descScale, v -> StandardLook.descScale = v));
      o.add(new Tog("Icons", () -> StandardLook.showIcons, () -> StandardLook.showIcons = !StandardLook.showIcons));
      o.add(new Slide("Icon box size", 12, 40, 1, "", () -> StandardLook.iconBox, v -> StandardLook.iconBox = v));
      o.add(new Slide("Icon box radius", 0, 20, 1, "", () -> StandardLook.iconBoxRadius, v -> StandardLook.iconBoxRadius = v));
      o.add(new Slide("Icon size", 6, 24, 1, "", () -> StandardLook.iconSize, v -> StandardLook.iconSize = v));
      o.add(new Pick("Toggle", TOGGLES, () -> StandardLook.toggleStyle, v -> StandardLook.toggleStyle = v));
      o.add(new Slide("Toggle size", 70, 160, 5, "%", () -> StandardLook.toggleScale, v -> StandardLook.toggleScale = v));
      o.add(new Pick("Toggle side", new String[]{"Right", "Left"}, () -> StandardLook.togglePosition, v -> StandardLook.togglePosition = v));
      o.add(new Tog("Settings gear", () -> StandardLook.showGear, () -> StandardLook.showGear = !StandardLook.showGear));

      o.add(new Head("Background effects"));
      o.add(new Pick("Particles", GuiParticles.KINDS, () -> StandardLook.particles, v -> StandardLook.particles = v));
      o.add(new Slide("Particle amount", 0, GuiParticles.MAX, 2, "", () -> StandardLook.particleCount, v -> StandardLook.particleCount = v));
      o.add(new Slide("Particle speed", 0, 300, 5, "%", () -> StandardLook.particleSpeed, v -> StandardLook.particleSpeed = v));
      o.add(new Slide("Particle size", 30, 300, 5, "%", () -> StandardLook.particleSize, v -> StandardLook.particleSize = v));
      o.add(new Col("Particle color", () -> StandardLook.particleColor, v -> StandardLook.particleColor = v, () -> GuiParticles.autoColor(StandardLook.particles, this.accent())));
      o.add(new Slide("Particle opacity", 0, 100, 1, "%", () -> StandardLook.particleOpacity, v -> StandardLook.particleOpacity = v));
      o.add(new Slide("Wind", -40, 40, 1, "", () -> StandardLook.particleWind, v -> StandardLook.particleWind = v));
      o.add(new Slide("Edge vignette", 0, 100, 1, "%", () -> StandardLook.vignette, v -> StandardLook.vignette = v));
      o.add(new Slide("Center glow", 0, 60, 1, "%", () -> StandardLook.backGlow, v -> StandardLook.backGlow = v));

      o.add(new Head("Motion and size"));
      o.add(new Pick("Open animation", new String[]{"Rise", "Fade", "Zoom", "Slide down"}, () -> StandardLook.openAnimation, v -> StandardLook.openAnimation = v));
      o.add(new Slide("Animation speed", 25, 300, 5, "%", () -> StandardLook.animationSpeed, v -> StandardLook.animationSpeed = v));
      o.add(new Pick("UI scale %", CardsGuiScreen.SCALE_NAMES, () -> CardsGuiScreen.nearest(StandardLook.uiScale), v -> StandardLook.uiScale = CardsGuiScreen.SCALES[v]));
   }

   // ---- Look ----
   @Override
   protected String guiName() {
      return "Standard Client";
   }

   @Override
   protected int uiScale() {
      return StandardLook.uiScale;
   }

   @Override
   protected int animSpeed() {
      return StandardLook.animationSpeed;
   }

   @Override
   protected int accent() {
      return (StandardLook.accentMode == 0 ? VoidCyanClient.getPrimaryColor() : StandardLook.accent) & 0xFFFFFF;
   }

   @Override
   protected int surface() {
      return StandardLook.window & 0xFFFFFF;
   }

   @Override
   protected int textRgb() {
      return StandardLook.text & 0xFFFFFF;
   }

   private int tileRgb() {
      return StandardLook.tile & 0xFFFFFF;
   }

   /** What an enabled tile turns into when no color is picked for it. */
   private int autoTileOn() {
      int tile = this.tileRgb();
      return StandardLook.toggleStyle == 1 ? mix(tile, this.accent(), 0.9F) : StandardLook.enabledStyle == 4 ? mix(tile, this.accent(), 0.22F) : tile;
   }

   @Override
   protected int backdrop() {
      return a(StandardLook.background, StandardLook.backgroundOpacity / 100.0F);
   }

   @Override
   protected int backdropBottom() {
      return StandardLook.background2 < 0 ? this.backdrop() : a(StandardLook.background2, StandardLook.backgroundOpacity / 100.0F);
   }

   @Override
   protected BackFx backFx() {
      return new BackFx(StandardLook.particles, StandardLook.particleCount, StandardLook.particleSpeed, StandardLook.particleSize, StandardLook.particleColor, StandardLook.particleOpacity,
         StandardLook.particleWind, StandardLook.vignette, StandardLook.backGlow);
   }

   @Override
   protected int guiKind() {
      return 5;
   }

   @Override
   protected int chipRadius() {
      return StandardLook.chipRadius;
   }

   @Override
   protected int chipColor() {
      return StandardLook.chipColor;
   }

   @Override
   protected int chipTextColor() {
      return StandardLook.chipTextColor;
   }

   @Override
   protected int searchColor() {
      return StandardLook.searchColor;
   }

   @Override
   protected boolean buttonLabels() {
      return StandardLook.buttonLabels;
   }

   @Override
   protected List<Opt> options() {
      return this.opts;
   }

   @Override
   protected String[] presets() {
      return StandardLook.PRESETS;
   }

   @Override
   protected void applyPreset(int i) {
      StandardLook.applyPreset(i);
   }

   @Override
   protected void resetLook() {
      StandardLook.reset();
   }

   @Override
   protected void restoreScale(int scale) {
      StandardLook.uiScale = scale;
   }

   @Override
   protected String lookCode() {
      return StandardLook.exportCode();
   }

   @Override
   protected boolean applyLookCode(String code) {
      return StandardLook.importCode(code);
   }

   @Override
   protected Set<String> randomSkip() {
      return Set.of("Accent", "Animation speed", "UI scale %", "Search box", "Background dim", "Window opacity", "Tile opacity",
         "Move left / right", "Move up / down", "Enabled first", "A to Z", "Settings gear", "Columns");
   }

   @Override
   protected void randomPalette(Random r) {
      float h = r.nextFloat();
      boolean light = r.nextInt(5) == 0;
      StandardLook.background = hsb(h, 0.3F, light ? 0.3F : 0.03F);
      StandardLook.background2 = r.nextInt(3) == 0 ? hsb(h + 0.1F, 0.5F, light ? 0.4F : 0.14F) : -1;
      StandardLook.backgroundOpacity = 45 + r.nextInt(30);
      float sat = 0.08F + r.nextFloat() * 0.25F;
      StandardLook.window = hsb(h, sat, light ? 0.95F : 0.08F + r.nextFloat() * 0.07F);
      StandardLook.windowOpacity = 100;
      StandardLook.tile = hsb(h, sat, light ? 1.0F : 0.15F + r.nextFloat() * 0.06F);
      StandardLook.tileOpacity = 100;
      StandardLook.text = light ? 0x15171C : 0xF2F4F8;
      StandardLook.accent = hsb(h + 0.3F + r.nextFloat() * 0.4F, 0.55F + r.nextFloat() * 0.3F, light ? 0.75F : 0.95F);
      StandardLook.accentMode = 1;
   }

   // ---- State ----
   @Override
   protected void onListChanged() {
      this.scrollTarget = 0.0F;
   }

   @Override
   protected void onScroll(double amount) {
      this.scrollTarget -= (float)amount * this.rowStep;
   }

   @Override
   protected boolean onKey(int key) {
      switch (key) {
         case GLFW.GLFW_KEY_TAB -> this.setCategory((this.category + 1) % CATS.length);
         case GLFW.GLFW_KEY_PAGE_UP -> this.scrollTarget -= this.rowStep * 3;
         case GLFW.GLFW_KEY_PAGE_DOWN -> this.scrollTarget += this.rowStep * 3;
         case GLFW.GLFW_KEY_HOME -> this.scrollTarget = 0.0F;
         case GLFW.GLFW_KEY_END -> this.scrollTarget = this.scrollMax;
         default -> {
            return false;
         }
      }
      return true;
   }

   /** The modules to show. The order is fixed when the list opens, so tiles do not jump on a toggle. */
   private List<Row> rows() {
      String key = this.category + "|" + this.search + "|" + StandardLook.enabledFirst + StandardLook.alphabetical + "|" + this.all.size();
      if (!key.equals(this.orderKey)) {
         this.orderKey = key;
         this.ordered = new ArrayList<>(this.visible());
         if (StandardLook.alphabetical) this.ordered.sort((p, q) -> p.label().compareToIgnoreCase(q.label()));
         if (StandardLook.enabledFirst) {
            this.ordered.sort((p, q) -> Boolean.compare(q.on().getAsBoolean(), p.on().getAsBoolean()));
         }
      }
      return this.ordered;
   }

   // ---- Drawing ----
   @Override
   protected void drawGui(DrawContext c) {
      int view = this.viewW();
      int maxW = Math.max(120, view - 8), maxH = Math.max(100, this.vh - 8);
      int ww = MathHelper.clamp(this.vw * StandardLook.windowWidth / 100, Math.min(320, maxW), maxW);
      int wh = MathHelper.clamp(this.vh * StandardLook.windowHeight / 100, Math.min(180, maxH), maxH);
      int freeX = view - ww, freeY = this.vh - wh;
      int x0 = freeX / 2 + Math.round(freeX / 2.0F * StandardLook.offsetX / 100.0F);
      int y0 = freeY / 2 + Math.round(freeY / 2.0F * StandardLook.offsetY / 100.0F);
      if (StandardLook.openAnimation == 0) y0 += Math.round((1.0F - this.open) * 10.0F);
      else if (StandardLook.openAnimation == 3) y0 -= Math.round((1.0F - this.open) * 16.0F);
      boolean zoom = StandardLook.openAnimation == 2 && this.open < 1.0F;
      if (zoom) {
         float s = 0.92F + 0.08F * this.open, cx = x0 + ww / 2.0F, cy = y0 + wh / 2.0F;
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx, cy);
         c.getMatrices().scale(s, s);
         c.getMatrices().translate(-cx, -cy);
      }
      this.drawWindow(c, x0, y0, ww, wh);
      if (zoom) c.getMatrices().popMatrix();
   }

   private void drawWindow(DrawContext c, int x0, int y0, int ww, int wh) {
      int win = this.surface(), txt = this.textRgb();
      float al = this.open;
      int rad = Math.max(0, Math.min(StandardLook.radius, Math.min(ww, wh) / 2));
      if (StandardLook.shadow && StandardLook.shadowStrength > 0) {
         Round.shadow(c, x0, y0, ww, wh, rad, StandardLook.shadowSize, a(StandardLook.shadowColor, StandardLook.shadowStrength / 100.0F * al));
      }
      Round.rect(c, x0, y0, ww, wh, rad, a(win, StandardLook.windowOpacity / 100.0F * al));
      if (StandardLook.border) Round.outline(c, x0, y0, ww, wh, rad, a(or(StandardLook.borderColor, mix(win, txt, 0.08F)), al));
      this.zone(x0, y0, ww, wh, null, null);

      // Header: name, search, buttons.
      int pad = StandardLook.padding, hh = StandardLook.headerHeight;
      int top = y0 + pad - 2, left = x0 + pad, right = x0 + ww - pad;
      int textY = top + (hh - 8) / 2;
      int bx = this.barButtons(c, right, top, hh);
      int cursor = left + 2;
      String brand = StandardLook.brandText == null ? "" : StandardLook.brandText;
      if (StandardLook.showBrand && !brand.isEmpty()) {
         String shown = this.fit(brand, Math.max(20, bx - cursor - 8));
         this.text(c, shown, cursor, textY, a(or(StandardLook.headerColor, txt), al));
         cursor += this.tw(shown) + 10;
      }
      int bodyY = top + hh + 8;
      if (StandardLook.showSearch) {
         int room = bx - 8 - cursor;
         if (room >= 60) {
            int sw = Math.min(StandardLook.searchWidth, room);
            this.searchField(c, bx - 8 - sw, top, sw, hh);
         } else {
            this.searchField(c, left, bodyY - 2, ww - pad * 2, hh);
            bodyY += hh + 6;
         }
      } else if (this.searching()) {
         this.text(c, this.fit("Search: " + this.search, Math.max(20, bx - 8 - cursor)), cursor, textY, a(mix(win, txt, 0.7F), al));
      }
      if (StandardLook.headerDivider) c.fill(left, bodyY - 4, right, bodyY - 3, a(mix(win, txt, 0.07F), al));

      List<Row> list = this.rows();
      String status = "";
      if (StandardLook.showStatus) {
         status = this.searching() ? list.size() + (list.size() == 1 ? " result" : " results")
            : this.countIn(this.category, true) + " of " + this.countIn(this.category, false) + " on";
      }
      int statusCol = a(or(StandardLook.statusColor, mix(win, txt, 0.45F)), al);
      int bottom = y0 + wh - pad;
      int gx = left, gy = bodyY, gw = ww - pad * 2;
      if (StandardLook.tabsPosition == 1) {
         int sw = Math.min(StandardLook.sidebarWidth, gw / 2);
         this.drawSidebar(c, StandardLook.sidebarSide == 1 ? right - sw : left, bodyY, sw, bottom - bodyY, status, statusCol);
         gw -= sw + 8;
         if (StandardLook.sidebarSide == 0) gx += sw + 8;
      } else {
         this.drawTabs(c, left, bodyY, gw, status, statusCol);
         gy = bodyY + StandardLook.tabHeight + 8;
      }
      this.drawGrid(c, list, gx, gy, gw, bottom - gy);
   }

   /** Categories as a row of tabs: pills, underline, boxed or plain text. */
   private void drawTabs(DrawContext c, int x, int y, int w, String status, int statusCol) {
      int win = this.surface(), txt = this.textRgb();
      float al = this.open;
      int h = StandardLook.tabHeight, gap = StandardLook.tabGap, n = CATS.length;
      boolean icons = StandardLook.tabIcons;
      String[] labels = new String[n];
      int[] widths = new int[n];
      int total = gap * (n - 1);
      for (int i = 0; i < n; i++) {
         labels[i] = CATS[i] + (StandardLook.tabCounts ? "  " + this.countIn(i, false) : "");
         widths[i] = this.tw(labels[i]) + 16 + (icons ? 13 : 0);
         total += widths[i];
      }
      int align = StandardLook.tabAlign;
      if (align == 2 || total > w) {
         int each = Math.max(10, (w - gap * (n - 1)) / n);
         for (int i = 0; i < n; i++) widths[i] = each;
         total = each * n + gap * (n - 1);
         if (align != 2) align = 0;
      }
      int tx = align == 1 ? x + (w - total) / 2 : x;
      boolean neutral = StandardLook.tabStyle == 0 && StandardLook.tabActiveColor < 0;
      int active = neutral ? mix(win, txt, 0.1F) : or(StandardLook.tabActiveColor, this.accent());
      int activeInk = or(StandardLook.tabActiveTextColor, neutral ? txt : contrast(active));
      int idleBg = or(StandardLook.tabColor, mix(win, txt, 0.04F));
      int idleText = or(StandardLook.tabTextColor, mix(win, txt, 0.6F));
      int r = Math.max(0, Math.min(h / 2, StandardLook.tabRadius));
      for (int i = 0; i < n; i++) {
         int tabW = widths[i], idx = i;
         float hv = this.anim("tab:" + i, this.hover(tx, y, tabW, h) ? 1.0F : 0.0F, 18.0F);
         float sel = this.anim("tabsel:" + i, i == this.category ? 1.0F : 0.0F, 16.0F);
         int ink;
         switch (StandardLook.tabStyle) {
            case 1 -> {
               if (hv > 0.01F) Round.rect(c, tx, y, tabW, h, r, a(idleBg, al * hv * (1.0F - sel)));
               c.fill(tx + 4, y + h - 2, tx + tabW - 4, y + h, a(active, al * sel));
               ink = mix(mix(idleText, txt, hv * 0.5F), or(StandardLook.tabActiveTextColor, txt), sel);
            }
            case 2 -> {
               Round.rect(c, tx, y, tabW, h, r, a(active, al * sel));
               Round.outline(c, tx, y, tabW, h, r, a(mix(idleBg, txt, 0.2F + 0.25F * hv), al * (1.0F - sel)));
               ink = mix(mix(idleText, txt, hv * 0.5F), or(StandardLook.tabActiveTextColor, contrast(active)), sel);
            }
            case 3 -> ink = mix(mix(idleText, txt, hv * 0.6F), or(StandardLook.tabActiveTextColor, active), sel);
            default -> {
               Round.rect(c, tx, y, tabW, h, r, a(mix(mix(idleBg, txt, 0.06F * hv), active, sel), al));
               ink = mix(mix(idleText, txt, hv * 0.6F), activeInk, sel);
            }
         }
         String label = this.fit(labels[i], Math.max(6, tabW - 8 - (icons ? 13 : 0)));
         int cx = tx + (tabW - this.tw(label) - (icons ? 13 : 0)) / 2;
         if (icons) {
            this.catIcon(c, i, cx, y + (h - 9) / 2, 9, a(ink, al));
            cx += 13;
         }
         this.text(c, label, cx, y + (h - 8) / 2, a(ink, al));
         this.zone(tx, y, tabW, h, () -> this.setCategory(idx));
         tx += tabW + gap;
      }
      if (!status.isEmpty() && align != 2 && tx + 4 + this.tw(status) <= x + w) {
         this.text(c, status, x + w - this.tw(status), y + (h - 8) / 2, statusCol);
      }
   }

   /** Categories as a list on the side. */
   private void drawSidebar(DrawContext c, int x, int y, int w, int h, String status, int statusCol) {
      int win = this.surface(), txt = this.textRgb();
      float al = this.open;
      // No panel of its own unless a color is picked for it: a hairline splits it from the modules
      boolean panel = StandardLook.sidebarColor >= 0;
      if (panel) {
         Round.rect(c, x, y, w, h, Math.max(0, Math.min(8, StandardLook.tileRadius)), a(StandardLook.sidebarColor, al));
      } else if (StandardLook.headerDivider) {
         int lx = StandardLook.sidebarSide == 1 ? x - 5 : x + w + 4;
         c.fill(lx, y - 4, lx + 1, y + h, a(mix(win, txt, 0.07F), al));
      }
      // The open category: pills = a lighter row in the text color, boxed = filled with the accent, underline / text = accent text
      int style = StandardLook.tabStyle;
      boolean custom = StandardLook.tabActiveColor >= 0, filled = custom || style == 0 || style == 2;
      int active = custom ? StandardLook.tabActiveColor & 0xFFFFFF : style == 0 ? mix(win, txt, 0.08F) : this.accent();
      int activeInk = or(StandardLook.tabActiveTextColor, !filled ? active : style == 0 && !custom ? txt : contrast(active));
      int idleText = or(StandardLook.tabTextColor, mix(win, txt, 0.6F));
      int countCol = mix(win, txt, 0.4F);
      int row = StandardLook.sidebarRow, inset = panel ? 4 : 0, ry = y + inset;
      int r = Math.max(0, Math.min(row / 2, StandardLook.tabRadius));
      boolean icons = StandardLook.tabIcons;
      for (int i = 0; i < CATS.length; i++) {
         if (ry + row > y + h - 2) break;
         int idx = i, rx = x + inset, rw = w - inset * 2;
         float hv = this.anim("side:" + i, this.hover(rx, ry, rw, row) ? 1.0F : 0.0F, 18.0F);
         float sel = this.anim("sidesel:" + i, i == this.category ? 1.0F : 0.0F, 16.0F);
         if (hv > 0.01F) Round.rect(c, rx, ry, rw, row, r, a(txt, al * 0.05F * hv * (1.0F - sel)));
         if (filled) Round.rect(c, rx, ry, rw, row, r, a(active, al * sel));
         int ink = mix(mix(idleText, txt, hv * 0.6F), activeInk, sel);
         int cx = rx + 7, ty = ry + (row - 8) / 2;
         if (icons) {
            this.catIcon(c, i, cx, ry + (row - 9) / 2, 9, a(ink, al));
            cx += 13;
         }
         String count = StandardLook.tabCounts ? String.valueOf(this.countIn(i, false)) : "";
         int end = rx + rw - 7 - (count.isEmpty() ? 0 : this.tw(count) + 6);
         this.text(c, this.fit(CATS[i], Math.max(6, end - cx)), cx, ty, a(ink, al));
         if (!count.isEmpty()) this.text(c, count, rx + rw - 7 - this.tw(count), ty, a(filled && !custom && style == 0 ? mix(countCol, txt, sel * 0.3F) : mix(countCol, ink, sel), al));
         this.zone(rx, ry, rw, row, () -> this.setCategory(idx));
         ry += row + 2;
      }
      if (!status.isEmpty() && ry + 14 <= y + h) this.text(c, this.fit(status, w - 16), x + inset + 7, y + h - 13, statusCol);
   }

   private void drawGrid(DrawContext c, List<Row> list, int gx, int gy, int gw, int gh) {
      int win = this.surface(), txt = this.textRgb();
      float al = this.open;
      if (gw < 40 || gh < 16) return;
      int sb = StandardLook.scrollbarWidth, gap = StandardLook.tileGap, th = StandardLook.tileHeight;
      int inner = gw - (sb > 0 ? sb + 4 : 0);
      int cols = StandardLook.columns > 0 ? StandardLook.columns : MathHelper.clamp((inner + gap) / (StandardLook.minTileWidth + gap), 1, 6);
      // Forced columns never squeeze a tile below what a name needs.
      while (cols > 1 && (inner - gap * (cols - 1)) / cols < 90) cols--;
      int tileW = (inner - gap * (cols - 1)) / cols;
      this.rowStep = th + gap;
      int rowCount = (list.size() + cols - 1) / cols;
      this.scrollMax = Math.max(0, rowCount * (th + gap) - gap - gh);
      this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, (float)this.scrollMax);
      this.scroll = MathHelper.clamp(this.approach(this.scroll, this.scrollTarget, 18.0F), 0.0F, (float)this.scrollMax);
      savedScroll = this.scrollTarget;
      if (list.isEmpty()) {
         String none = this.searching() ? "Nothing matches \"" + this.search + "\"" : "No modules here";
         this.textC(c, this.fit(none, gw - 8), gx + gw / 2, gy + gh / 2 - 4, a(mix(win, txt, 0.5F), al));
         return;
      }
      int off = Math.round(this.scroll);
      c.enableScissor(gx - 4, gy - StandardLook.hoverLift, gx + gw, gy + gh);
      this.clip(gx, gy, gw, gh);
      for (int i = 0; i < list.size(); i++) {
         int tx = gx + i % cols * (tileW + gap);
         int ty = gy + i / cols * (th + gap) - off;
         if (ty + th < gy - 8 || ty > gy + gh + 8) continue;
         this.drawTile(c, list.get(i), tx, ty, tileW, th);
      }
      this.unclip();
      c.disableScissor();
      if (sb > 0 && this.scrollMax > 0) {
         int barH = Math.max(14, Math.round((float)gh * gh / (gh + this.scrollMax)));
         int barY = gy + Math.round((float)(gh - barH) * this.scroll / this.scrollMax);
         int col = a(or(StandardLook.scrollbarColor, mix(win, txt, 0.3F)), al);
         if (sb >= 3) Round.pill(c, gx + gw - sb, barY, sb, barH, col);
         else c.fill(gx + gw - sb, barY, gx + gw, barY + barH, col);
      }
   }

   /**
    * One module. Click = toggle, right click or the gear = settings. When the tile is narrow, the gear and then the
    * icon step aside so the name always has room.
    */
   private void drawTile(DrawContext c, Row r, int x, int y0, int w, int h) {
      int txt = this.textRgb(), acc = this.accent(), tile = this.tileRgb();
      float al = this.open;
      float onT = this.anim("on:" + r.label(), r.on().getAsBoolean() ? 1.0F : 0.0F, 14.0F);
      float hv = this.anim("tile:" + r.label(), this.hover(x, y0, w, h) ? 1.0F : 0.0F, 16.0F);
      int y = y0 - Math.round(StandardLook.hoverLift * hv);
      boolean filled = StandardLook.toggleStyle == 1;
      int tileOn = or(StandardLook.tileOnColor, this.autoTileOn());
      int base = mix(tile, tileOn, onT);
      int hot = StandardLook.tileHoverColor >= 0 ? mix(base, StandardLook.tileHoverColor & 0xFFFFFF, hv * (1.0F - 0.6F * onT))
         : mix(base, txt, StandardLook.hoverBrighten / 100.0F * hv);
      int ink = filled || StandardLook.tileOnColor >= 0 ? mix(txt, contrast(tileOn), onT) : txt;
      int rad = Math.max(0, Math.min(StandardLook.tileRadius, Math.min(w, h) / 2));
      float fillA = StandardLook.tileOpacity / 100.0F;
      if (filled) fillA += (1.0F - fillA) * onT;
      int mark = or(StandardLook.tileOnBorderColor, acc);
      int es = filled ? 5 : StandardLook.enabledStyle;

      if (es == 2 && onT > 0.01F) Round.shadow(c, x, y, w, h, rad, 8, a(mark, 0.45F * onT * al));
      Round.rect(c, x, y, w, h, rad, a(hot, fillA * al));
      if (StandardLook.tileBorderColor >= 0) Round.outline(c, x, y, w, h, rad, a(StandardLook.tileBorderColor, al));
      if (onT > 0.01F) {
         int inset = Math.max(4, rad);
         switch (es) {
            case 0 -> Round.outline(c, x, y, w, h, rad, a(mark, 0.7F * onT * al));
            case 1 -> {
               int barH = Math.round((h - inset * 2) * onT);
               if (barH >= 2) c.fill(x, y + (h - barH) / 2, x + 2, y + (h + barH) / 2, a(mark, al));
            }
            case 2 -> Round.outline(c, x, y, w, h, rad, a(mark, 0.45F * onT * al));
            case 3 -> {
               int lineW = Math.round((w - inset * 2) * onT);
               if (lineW >= 2) c.fill(x + (w - lineW) / 2, y + h - 2, x + (w + lineW) / 2, y + h, a(mark, al));
            }
            default -> {}
         }
      }
      this.zone(x, y0, w, h, () -> this.toggle(r), () -> this.settings(r));

      int p = StandardLook.tilePadding;
      int cl = x + p, cr = x + w - p, mid = y + h / 2;
      int shape = TOGGLE_SHAPE[MathHelper.clamp(StandardLook.toggleStyle, 0, TOGGLE_SHAPE.length - 1)];
      int togW = shape < 0 ? 0 : toggleW(shape, StandardLook.toggleScale);
      float togH = 14.0F * StandardLook.toggleScale / 100.0F;
      boolean gear = StandardLook.showGear && r.settings() != null;
      boolean icons = StandardLook.showIcons;
      int box = Math.max(8, Math.min(StandardLook.iconBox, h - 6));
      int room = w - p * 2 - (togW > 0 ? togW + 6 : 0) - (gear ? 18 : 0) - (icons ? box + 7 : 0);
      if (room < 50 && gear) {
         gear = false;
         room += 18;
      }
      if (room < 40 && icons) icons = false;

      if (togW > 0) {
         boolean leftSide = StandardLook.togglePosition == 1;
         this.drawToggle(c, shape, leftSide ? cl : cr - togW, mid - togH / 2.0F, onT, al, StandardLook.toggleScale,
            StandardLook.toggleOnColor, StandardLook.toggleOffColor, StandardLook.knobColor);
         if (leftSide) cl += togW + 6;
         else cr -= togW + 6;
      }
      if (gear) {
         int gs = 14, gxp = cr - gs, gyp = mid - gs / 2;
         float gv = this.anim("gear:" + r.label(), this.hover(gxp - 2, gyp - 2, gs + 4, gs + 4) ? 1.0F : 0.0F, 18.0F);
         if (gv > 0.01F) Round.rect(c, gxp - 2, gyp - 2, gs + 4, gs + 4, 4, a(mix(hot, ink, 0.1F), al * gv));
         this.icon(c, VcIcons.GEAR, gxp + 2, gyp + 2, 10, a(or(StandardLook.gearColor, mix(hot, ink, 0.4F + 0.6F * gv)), al));
         this.zone(gxp - 2, gyp - 2, gs + 4, gs + 4, () -> this.settings(r), () -> this.settings(r));
         cr -= gs + 4;
      }
      if (icons) {
         int by = mid - box / 2;
         int boxOn = or(StandardLook.iconBoxOnColor, filled ? mix(tileOn, contrast(tileOn), 0.18F) : mix(hot, ink, 0.11F));
         int boxCol = mix(or(StandardLook.iconBoxColor, mix(hot, ink, 0.06F)), boxOn, onT);
         Round.rect(c, cl, by, box, box, Math.max(0, Math.min(StandardLook.iconBoxRadius, box / 2)), a(boxCol, al));
         int g = Math.max(4, Math.min(StandardLook.iconSize, box - 4));
         int glyphOn = or(StandardLook.iconOnColor, filled || StandardLook.iconBoxOnColor >= 0 ? contrast(boxOn) : ink);
         int glyph = mix(or(StandardLook.iconColor, mix(hot, ink, 0.5F)), glyphOn, onT);
         this.moduleIcon(c, r, cl + (box - g) / 2, by + (box - g) / 2, g, a(glyph, al));
         cl += box + 7;
      }

      int roomW = cr - cl - 2;
      if (roomW < 8) return;
      float ns = StandardLook.nameScale / 100.0F, ds = StandardLook.descScale / 100.0F;
      int nameH = Math.round(8.0F * ns), lineH = Math.max(1, Math.round(9.0F * ds));
      List<String> lines = List.of();
      if (StandardLook.showDescription && r.desc() != null && !r.desc().isEmpty()) {
         int max = Math.min(StandardLook.descLines, (h - 6 - nameH - 3) / lineH);
         if (max > 0) lines = this.wrapText(r.desc(), Math.max(10, (int)(roomW / ds)), max);
      }
      int blockH = nameH + (lines.isEmpty() ? 0 : 3 + lines.size() * lineH - 1);
      float ty = y + (h - blockH) / 2.0F;
      int nameCol = or(StandardLook.nameColor, ink);
      if (StandardLook.nameOnColor >= 0) nameCol = mix(nameCol, StandardLook.nameOnColor & 0xFFFFFF, onT);
      this.textS(c, this.fit(r.label(), (int)(roomW / ns)), cl, ty, ns, a(nameCol, al));
      ty += nameH + 3;
      int descCol = a(or(StandardLook.descColor, mix(hot, ink, 0.5F)), al);
      for (String s : lines) {
         this.textS(c, s, cl, ty, ds, descCol);
         ty += lineH;
      }
   }
}
