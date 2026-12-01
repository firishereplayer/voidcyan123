package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * GUI type "Cards": the modules of a category as a row of cards you flick through, the one in the middle is the one
 * you act on. Its whole look lives in {@link CardsLook} and is edited from the Customize panel.
 */
public class CardsGuiScreen extends AltGuiScreen {
   static final int[] SCALES = {60, 70, 80, 90, 100, 110, 125, 150};
   static final String[] SCALE_NAMES = {"60", "70", "80", "90", "100", "110", "125", "150"};
   static final String[] TOGGLES = {"Switch", "Button", "Checkbox", "Radio", "Square switch"};
   /** Module in the middle, remembered so coming back from its settings lands on it again. */
   private static String savedLabel = null;

   int sel = 0;
   float pos = 0.0F;
   private boolean placed = false;
   private final List<Opt> opts = new ArrayList<>();
   /** Where the card being drawn sits on screen (its own drawing is in card coordinates). */
   private float cardX, cardY, cardS = 1.0F;
   private float gScroll, gScrollTarget;
   private int gMax, gStep = 1, gCols = 1;
   /** The arrow keys were used: show which card they are on. */
   private boolean kb = false;

   public CardsGuiScreen() {
      List<Opt> o = this.opts;
      o.add(new Head("Colors"));
      o.add(new Pick("Accent", new String[]{"Client theme", "Custom"}, () -> CardsLook.accentMode, v -> CardsLook.accentMode = v));
      o.add(new Col("Accent color", () -> CardsLook.accent, v -> {
         CardsLook.accent = v;
         CardsLook.accentMode = 1;
      }));
      o.add(new Col("Background", () -> CardsLook.background, v -> CardsLook.background = v));
      o.add(new Col("Background bottom", () -> CardsLook.background2, v -> CardsLook.background2 = v, () -> CardsLook.background));
      o.add(new Slide("Background dim", 0, 100, 1, "%", () -> CardsLook.backgroundOpacity, v -> CardsLook.backgroundOpacity = v));
      o.add(new Col("Card", () -> CardsLook.surface, v -> CardsLook.surface = v));
      o.add(new Slide("Card opacity", 30, 100, 1, "%", () -> CardsLook.surfaceOpacity, v -> CardsLook.surfaceOpacity = v));
      o.add(new Col("Text", () -> CardsLook.text, v -> CardsLook.text = v));

      o.add(new Head("Card colors"));
      o.add(new Col("Enabled card", () -> CardsLook.cardOnColor, v -> CardsLook.cardOnColor = v, () -> CardsLook.enabledStyle == 2 ? this.accent() : this.surface()));
      o.add(new Col("Border color", () -> CardsLook.borderColor, v -> CardsLook.borderColor = v, () -> mix(this.surface(), this.textRgb(), 0.08F)));
      o.add(new Col("Enabled border", () -> CardsLook.borderOnColor, v -> CardsLook.borderOnColor = v, this::accent));
      o.add(new Col("Name color", () -> CardsLook.titleColor, v -> CardsLook.titleColor = v, this::textRgb));
      o.add(new Col("Description color", () -> CardsLook.descColor, v -> CardsLook.descColor = v, this::softRgb));
      o.add(new Col("Category color", () -> CardsLook.categoryColor, v -> CardsLook.categoryColor = v, this::softRgb));
      o.add(new Col("Enabled text color", () -> CardsLook.statusOnColor, v -> CardsLook.statusOnColor = v, this::accent));
      o.add(new Col("Icon box", () -> CardsLook.iconBoxColor, v -> CardsLook.iconBoxColor = v, () -> mix(this.surface(), this.textRgb(), 0.07F)));
      o.add(new Col("Enabled icon box", () -> CardsLook.iconBoxOnColor, v -> CardsLook.iconBoxOnColor = v, () -> CardsLook.enabledStyle == 2 ? mix(this.accent(), contrast(this.accent()), 0.2F) : mix(this.surface(), this.textRgb(), 0.12F)));
      o.add(new Col("Icon color", () -> CardsLook.iconColor, v -> CardsLook.iconColor = v, () -> mix(this.surface(), this.textRgb(), 0.55F)));
      o.add(new Col("Enabled icon", () -> CardsLook.iconOnColor, v -> CardsLook.iconOnColor = v, () -> CardsLook.enabledStyle == 2 ? contrast(this.accent()) : this.textRgb()));
      o.add(new Col("Toggle on", () -> CardsLook.toggleOnColor, v -> CardsLook.toggleOnColor = v, () -> onTrack(this.accent())));
      o.add(new Col("Toggle off", () -> CardsLook.toggleOffColor, v -> CardsLook.toggleOffColor = v, () -> mix(this.surface(), this.textRgb(), 0.16F)));
      o.add(new Col("Toggle knob", () -> CardsLook.knobColor, v -> CardsLook.knobColor = v, () -> 0xFFFFFF));
      o.add(new Col("Settings button", () -> CardsLook.buttonColor, v -> CardsLook.buttonColor = v, () -> mix(this.surface(), this.textRgb(), 0.11F)));
      o.add(new Col("Settings button text", () -> CardsLook.buttonTextColor, v -> CardsLook.buttonTextColor = v, () -> mix(this.surface(), this.textRgb(), 0.88F)));
      o.add(new Col("Shadow color", () -> CardsLook.shadowColor, v -> CardsLook.shadowColor = v));
      o.add(new Col("Glow color", () -> CardsLook.glowColor, v -> CardsLook.glowColor = v, this::accent));

      o.add(new Head("Card"));
      o.add(new Slide("Width", 110, 240, 2, "", () -> CardsLook.cardWidth, v -> CardsLook.cardWidth = v));
      o.add(new Slide("Height", 90, 280, 2, "", () -> CardsLook.cardHeight, v -> CardsLook.cardHeight = v));
      o.add(new Slide("Corner radius", 0, 24, 1, "", () -> CardsLook.radius, v -> CardsLook.radius = v));
      o.add(new Slide("Padding", 6, 24, 1, "", () -> CardsLook.padding, v -> CardsLook.padding = v));
      o.add(new Pick("Enabled look", new String[]{"Outline", "Top bar", "Filled", "None"}, () -> CardsLook.enabledStyle, v -> CardsLook.enabledStyle = v));
      o.add(new Tog("Border", () -> CardsLook.border, () -> CardsLook.border = !CardsLook.border));
      o.add(new Tog("Shadow", () -> CardsLook.shadow, () -> CardsLook.shadow = !CardsLook.shadow));
      o.add(new Slide("Shadow size", 2, 30, 1, "", () -> CardsLook.shadowSize, v -> CardsLook.shadowSize = v));
      o.add(new Slide("Shadow strength", 0, 100, 1, "%", () -> CardsLook.shadowStrength, v -> CardsLook.shadowStrength = v));
      o.add(new Tog("Glow when enabled", () -> CardsLook.glow, () -> CardsLook.glow = !CardsLook.glow));
      o.add(new Slide("Glow size", 2, 30, 1, "", () -> CardsLook.glowSize, v -> CardsLook.glowSize = v));
      o.add(new Slide("Glow strength", 0, 100, 1, "%", () -> CardsLook.glowStrength, v -> CardsLook.glowStrength = v));
      o.add(new Slide("Hover lift", 0, 8, 1, "", () -> CardsLook.hoverLift, v -> CardsLook.hoverLift = v));

      o.add(new Head("Card content"));
      o.add(new Pick("Text align", new String[]{"Left", "Center"}, () -> CardsLook.textAlign, v -> CardsLook.textAlign = v));
      o.add(new Tog("Icons", () -> CardsLook.showIcons, () -> CardsLook.showIcons = !CardsLook.showIcons));
      o.add(new Slide("Icon box size", 16, 44, 1, "", () -> CardsLook.iconBox, v -> CardsLook.iconBox = v));
      o.add(new Slide("Icon box radius", 0, 22, 1, "", () -> CardsLook.iconBoxRadius, v -> CardsLook.iconBoxRadius = v));
      o.add(new Slide("Icon size", 6, 24, 1, "", () -> CardsLook.iconSize, v -> CardsLook.iconSize = v));
      o.add(new Tog("Category label", () -> CardsLook.showCategory, () -> CardsLook.showCategory = !CardsLook.showCategory));
      o.add(new Tog("Enabled / Disabled text", () -> CardsLook.showStatus, () -> CardsLook.showStatus = !CardsLook.showStatus));
      o.add(new Slide("Name size", 75, 200, 5, "%", () -> CardsLook.titleScale, v -> CardsLook.titleScale = v));
      o.add(new Tog("Descriptions", () -> CardsLook.showDescription, () -> CardsLook.showDescription = !CardsLook.showDescription));
      o.add(new Slide("Description lines (0 = fit)", 0, 8, 1, "", () -> CardsLook.descLines, v -> CardsLook.descLines = v));
      o.add(new Slide("Description size", 60, 125, 5, "%", () -> CardsLook.descScale, v -> CardsLook.descScale = v));
      o.add(new Pick("Toggle", TOGGLES, () -> CardsLook.toggleStyle, v -> CardsLook.toggleStyle = v));
      o.add(new Slide("Toggle size", 70, 160, 5, "%", () -> CardsLook.toggleScale, v -> CardsLook.toggleScale = v));
      o.add(new Pick("Toggle place", new String[]{"Bottom left", "Bottom right", "Top right"}, () -> CardsLook.togglePosition, v -> CardsLook.togglePosition = v));
      o.add(new Tog("Click card to toggle", () -> CardsLook.clickToggles, () -> CardsLook.clickToggles = !CardsLook.clickToggles));
      o.add(new Pick("Settings button look", new String[]{"Text", "Gear", "Wide", "Hidden"}, () -> CardsLook.buttonStyle, v -> CardsLook.buttonStyle = v));
      o.add(new Slide("Settings button radius", 0, 10, 1, "", () -> CardsLook.buttonRadius, v -> CardsLook.buttonRadius = v));

      o.add(new Head("Layout"));
      o.add(new Pick("Layout", new String[]{"Grid", "Carousel", "Deck"}, () -> CardsLook.layout, v -> CardsLook.layout = v));
      o.add(new Slide("Grid card width", 130, 280, 2, "", () -> CardsLook.gridMinWidth, v -> CardsLook.gridMinWidth = v));
      o.add(new Slide("Grid card height", 44, 120, 2, "", () -> CardsLook.gridCardHeight, v -> CardsLook.gridCardHeight = v));
      o.add(new Slide("Grid gap", 2, 24, 1, "", () -> CardsLook.gridGap, v -> CardsLook.gridGap = v));

      o.add(new Head("Carousel"));
      o.add(new Slide("Spacing", 40, 140, 1, "%", () -> CardsLook.spread, v -> CardsLook.spread = v));
      o.add(new Slide("Middle card size", 100, 125, 1, "%", () -> CardsLook.focusScale, v -> CardsLook.focusScale = v));
      o.add(new Slide("Side card size", 50, 100, 1, "%", () -> CardsLook.sideScale, v -> CardsLook.sideScale = v));
      o.add(new Slide("Side card dim", 0, 90, 1, "%", () -> CardsLook.sideFade, v -> CardsLook.sideFade = v));
      o.add(new Slide("Cards per side", 1, 5, 1, "", () -> CardsLook.sideCards, v -> CardsLook.sideCards = v));
      o.add(new Slide("Tilt", 0, 20, 1, " deg", () -> CardsLook.tilt, v -> CardsLook.tilt = v));
      o.add(new Slide("Curve", -40, 40, 1, "", () -> CardsLook.arc, v -> CardsLook.arc = v));
      o.add(new Slide("Move up / down", -60, 60, 1, "", () -> CardsLook.carouselOffset, v -> CardsLook.carouselOffset = v));
      o.add(new Tog("Loop around", () -> CardsLook.loop, () -> CardsLook.loop = !CardsLook.loop));

      o.add(new Head("Category dock"));
      o.add(new Pick("Dock place", new String[]{"Bottom", "Top"}, () -> CardsLook.dockPosition, v -> CardsLook.dockPosition = v));
      o.add(new Pick("Dock look", new String[]{"One pill", "Buttons", "Underline"}, () -> CardsLook.dockStyle, v -> CardsLook.dockStyle = v));
      o.add(new Slide("Dock height", 18, 36, 1, "", () -> CardsLook.dockHeight, v -> CardsLook.dockHeight = v));
      o.add(new Slide("Dock radius", 0, 18, 1, "", () -> CardsLook.dockRadius, v -> CardsLook.dockRadius = v));
      o.add(new Slide("Dock distance from edge", 0, 40, 1, "", () -> CardsLook.dockOffset, v -> CardsLook.dockOffset = v));
      o.add(new Tog("Dock labels", () -> CardsLook.dockLabels, () -> CardsLook.dockLabels = !CardsLook.dockLabels));
      o.add(new Tog("Dock icons", () -> CardsLook.dockIcons, () -> CardsLook.dockIcons = !CardsLook.dockIcons));
      o.add(new Tog("Dock module counts", () -> CardsLook.dockCounts, () -> CardsLook.dockCounts = !CardsLook.dockCounts));
      o.add(new Col("Dock color", () -> CardsLook.dockColor, v -> CardsLook.dockColor = v, this::surface));
      o.add(new Slide("Dock opacity", 0, 100, 1, "%", () -> CardsLook.dockOpacity, v -> CardsLook.dockOpacity = v));
      o.add(new Col("Dock open category", () -> CardsLook.dockActiveColor, v -> CardsLook.dockActiveColor = v, () -> CardsLook.dockStyle == 2 ? this.accent() : mix(this.surface(), this.textRgb(), 0.12F)));
      o.add(new Col("Dock text", () -> CardsLook.dockTextColor, v -> CardsLook.dockTextColor = v, () -> mix(this.surface(), this.textRgb(), 0.55F)));

      o.add(new Head("Top bar and labels"));
      o.add(new Tog("Name in the corner", () -> CardsLook.showBrand, () -> CardsLook.showBrand = !CardsLook.showBrand));
      o.add(new Txt("Name text", 24, () -> CardsLook.brandText, v -> CardsLook.brandText = v));
      o.add(new Tog("Search box", () -> CardsLook.showSearch, () -> CardsLook.showSearch = !CardsLook.showSearch));
      o.add(new Slide("Search width", 80, 320, 5, "", () -> CardsLook.searchWidth, v -> CardsLook.searchWidth = v));
      o.add(new Col("Search color", () -> CardsLook.searchColor, v -> CardsLook.searchColor = v, () -> mix(this.surface(), this.textRgb(), 0.07F)));
      o.add(new Slide("Bar height", 14, 26, 1, "", () -> CardsLook.barHeight, v -> CardsLook.barHeight = v));
      o.add(new Slide("Bar button radius", 0, 13, 1, "", () -> CardsLook.chipRadius, v -> CardsLook.chipRadius = v));
      o.add(new Tog("Bar buttons with text", () -> CardsLook.buttonLabels, () -> CardsLook.buttonLabels = !CardsLook.buttonLabels));
      o.add(new Col("Bar button color", () -> CardsLook.chipColor, v -> CardsLook.chipColor = v, () -> mix(this.surface(), this.textRgb(), 0.07F)));
      o.add(new Col("Bar button text", () -> CardsLook.chipTextColor, v -> CardsLook.chipTextColor = v, () -> mix(this.surface(), this.textRgb(), 0.72F)));
      o.add(new Tog("Category heading", () -> CardsLook.showTitle, () -> CardsLook.showTitle = !CardsLook.showTitle));
      o.add(new Slide("Heading size", 100, 250, 5, "%", () -> CardsLook.titleSize, v -> CardsLook.titleSize = v));
      o.add(new Col("Heading color", () -> CardsLook.headingColor, v -> CardsLook.headingColor = v, this::textRgb));
      o.add(new Tog("Module count line", () -> CardsLook.showSubtitle, () -> CardsLook.showSubtitle = !CardsLook.showSubtitle));
      o.add(new Col("Module count color", () -> CardsLook.subColor, v -> CardsLook.subColor = v, () -> mix(CardsLook.background & 0xFFFFFF, this.textRgb(), 0.5F)));
      o.add(new Tog("Arrows", () -> CardsLook.arrows, () -> CardsLook.arrows = !CardsLook.arrows));
      o.add(new Pick("Arrow look", new String[]{"Round", "Square", "Plain"}, () -> CardsLook.arrowStyle, v -> CardsLook.arrowStyle = v));
      o.add(new Slide("Arrow size", 12, 26, 1, "", () -> CardsLook.arrowSize, v -> CardsLook.arrowSize = v));
      o.add(new Pick("Arrow place", new String[]{"Next to counter", "Beside the card"}, () -> CardsLook.arrowPosition, v -> CardsLook.arrowPosition = v));
      o.add(new Tog("Counter", () -> CardsLook.counter, () -> CardsLook.counter = !CardsLook.counter));
      o.add(new Pick("Counter look", new String[]{"Number", "Dots", "Bar"}, () -> CardsLook.counterStyle, v -> CardsLook.counterStyle = v));

      o.add(new Head("Background effects"));
      o.add(new Pick("Particles", GuiParticles.KINDS, () -> CardsLook.particles, v -> CardsLook.particles = v));
      o.add(new Slide("Particle amount", 0, GuiParticles.MAX, 2, "", () -> CardsLook.particleCount, v -> CardsLook.particleCount = v));
      o.add(new Slide("Particle speed", 0, 300, 5, "%", () -> CardsLook.particleSpeed, v -> CardsLook.particleSpeed = v));
      o.add(new Slide("Particle size", 30, 300, 5, "%", () -> CardsLook.particleSize, v -> CardsLook.particleSize = v));
      o.add(new Col("Particle color", () -> CardsLook.particleColor, v -> CardsLook.particleColor = v, () -> GuiParticles.autoColor(CardsLook.particles, this.accent())));
      o.add(new Slide("Particle opacity", 0, 100, 1, "%", () -> CardsLook.particleOpacity, v -> CardsLook.particleOpacity = v));
      o.add(new Slide("Wind", -40, 40, 1, "", () -> CardsLook.particleWind, v -> CardsLook.particleWind = v));
      o.add(new Slide("Edge vignette", 0, 100, 1, "%", () -> CardsLook.vignette, v -> CardsLook.vignette = v));
      o.add(new Slide("Center glow", 0, 60, 1, "%", () -> CardsLook.backGlow, v -> CardsLook.backGlow = v));

      o.add(new Head("Motion and size"));
      o.add(new Pick("Open animation", new String[]{"Rise", "Fade", "Zoom", "Deal"}, () -> CardsLook.openAnimation, v -> CardsLook.openAnimation = v));
      o.add(new Slide("Animation speed", 25, 300, 5, "%", () -> CardsLook.animationSpeed, v -> CardsLook.animationSpeed = v));
      o.add(new Pick("UI scale %", SCALE_NAMES, () -> nearest(CardsLook.uiScale), v -> CardsLook.uiScale = SCALES[v]));
   }

   static int nearest(int scale) {
      int best = 0;
      for (int i = 1; i < SCALES.length; i++) {
         if (Math.abs(SCALES[i] - scale) < Math.abs(SCALES[best] - scale)) best = i;
      }
      return best;
   }

   // ---- Look ----
   @Override
   protected String guiName() {
      return "Cards";
   }

   @Override
   protected int uiScale() {
      return CardsLook.uiScale;
   }

   @Override
   protected int animSpeed() {
      return CardsLook.animationSpeed;
   }

   @Override
   protected int accent() {
      return (CardsLook.accentMode == 0 ? VoidCyanClient.getPrimaryColor() : CardsLook.accent) & 0xFFFFFF;
   }

   @Override
   protected int surface() {
      return CardsLook.surface & 0xFFFFFF;
   }

   @Override
   protected int textRgb() {
      return CardsLook.text & 0xFFFFFF;
   }

   private int softRgb() {
      return mix(this.surface(), this.textRgb(), 0.5F);
   }

   @Override
   protected int backdrop() {
      return a(CardsLook.background, CardsLook.backgroundOpacity / 100.0F);
   }

   @Override
   protected int backdropBottom() {
      return CardsLook.background2 < 0 ? this.backdrop() : a(CardsLook.background2, CardsLook.backgroundOpacity / 100.0F);
   }

   @Override
   protected BackFx backFx() {
      return new BackFx(CardsLook.particles, CardsLook.particleCount, CardsLook.particleSpeed, CardsLook.particleSize,
         CardsLook.particleColor < 0 && CardsLook.layout == 2 ? this.accent() : CardsLook.particleColor, CardsLook.particleOpacity,
         CardsLook.particleWind, CardsLook.vignette, CardsLook.backGlow);
   }

   @Override
   protected int guiKind() {
      return 4;
   }

   @Override
   protected int chipRadius() {
      return CardsLook.chipRadius;
   }

   @Override
   protected int chipColor() {
      return CardsLook.chipColor;
   }

   @Override
   protected int chipTextColor() {
      return CardsLook.chipTextColor;
   }

   @Override
   protected int searchColor() {
      return CardsLook.searchColor;
   }

   @Override
   protected boolean buttonLabels() {
      return CardsLook.buttonLabels;
   }

   @Override
   protected List<Opt> options() {
      return this.opts;
   }

   @Override
   protected String[] presets() {
      return CardsLook.PRESETS;
   }

   @Override
   protected void applyPreset(int i) {
      CardsLook.applyPreset(i);
   }

   @Override
   protected void resetLook() {
      CardsLook.reset();
   }

   @Override
   protected void restoreScale(int scale) {
      CardsLook.uiScale = scale;
   }

   @Override
   protected String lookCode() {
      return CardsLook.exportCode();
   }

   @Override
   protected boolean applyLookCode(String code) {
      return CardsLook.importCode(code);
   }

   @Override
   protected Set<String> randomSkip() {
      return Set.of("Layout", "Accent", "Animation speed", "UI scale %", "Click card to toggle", "Loop around", "Search box", "Background dim",
         "Card opacity", "Move up / down", "Cards per side", "Dock opacity", "Category heading");
   }

   @Override
   protected void randomPalette(Random r) {
      float h = r.nextFloat();
      boolean light = r.nextInt(5) == 0;
      CardsLook.background = hsb(h, 0.15F + r.nextFloat() * 0.3F, light ? 0.84F : 0.04F + r.nextFloat() * 0.06F);
      CardsLook.background2 = r.nextInt(3) == 0 ? hsb(h + 0.08F, 0.45F, light ? 0.72F : 0.16F) : -1;
      CardsLook.backgroundOpacity = 72 + r.nextInt(20);
      CardsLook.surface = hsb(h + (r.nextFloat() - 0.5F) * 0.06F, 0.1F + r.nextFloat() * 0.25F, light ? 0.97F : 0.1F + r.nextFloat() * 0.09F);
      CardsLook.surfaceOpacity = 100;
      CardsLook.text = light ? 0x16181D : 0xF2F4F8;
      CardsLook.accent = hsb(h + 0.3F + r.nextFloat() * 0.4F, 0.55F + r.nextFloat() * 0.3F, light ? 0.72F : 0.95F);
      CardsLook.accentMode = 1;
   }

   // ---- State ----
   @Override
   protected void init() {
      super.init();
      if (!this.placed && savedLabel != null) {
         int at = this.indexOf(savedLabel);
         if (at < 0) {
            // It was found through search in another category: open that category
            for (Row r : this.all) {
               if (r.label().equals(savedLabel)) {
                  this.setCategory(r.cat());
                  at = this.indexOf(savedLabel);
                  break;
               }
            }
         }
         this.sel = Math.max(0, at);
         this.pos = this.sel;
      }
      this.placed = true;
   }

   private int indexOf(String label) {
      List<Row> list = this.visible();
      for (int i = 0; i < list.size(); i++) {
         if (list.get(i).label().equals(label)) return i;
      }
      return -1;
   }

   @Override
   protected void onListChanged() {
      this.sel = 0;
      this.gScrollTarget = 0.0F;
   }

   void move(int by) {
      int n = this.visible().size();
      if (n == 0) return;
      int to = this.sel + by;
      if (CardsLook.loop && n > 1 && (to < 0 || to >= n)) {
         // Wrap around without spinning through every card
         this.sel = to < 0 ? n - 1 : 0;
         this.pos = this.sel + (to < 0 ? 1.0F : -1.0F);
      } else {
         this.sel = MathHelper.clamp(to, 0, n - 1);
      }
   }

   @Override
   protected void onScroll(double amount) {
      if (CardsLook.layout == 0) {
         this.kb = false;
         this.gScrollTarget -= (float)amount * this.gStep;
         return;
      }
      if (amount != 0.0) this.move(amount > 0.0 ? -1 : 1);
   }

   @Override
   protected boolean onKey(int key) {
      List<Row> list = this.visible();
      boolean grid = CardsLook.layout == 0;
      if (CardsLook.layout == 2) {
         // Deck: Enter opens the front card, Space switches it, up / down change the category
         Row front = this.sel < list.size() ? list.get(this.sel) : null;
         if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && front != null) {
            if (front.settings() != null) this.settings(front);
            else this.toggle(front);
            return true;
         }
         if (key == GLFW.GLFW_KEY_SPACE && this.search.isEmpty()) {
            if (front != null) this.toggle(front);
            return true;
         }
         if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            this.setCategory((this.category + (key == GLFW.GLFW_KEY_UP ? CATS.length - 1 : 1)) % CATS.length);
            return true;
         }
      }
      if (grid && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
         this.kb = true;
         this.sel = MathHelper.clamp(this.sel + (key == GLFW.GLFW_KEY_UP ? -this.gCols : this.gCols), 0, Math.max(0, list.size() - 1));
         return true;
      }
      if (grid && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END)) this.kb = true;
      switch (key) {
         case GLFW.GLFW_KEY_LEFT -> this.move(-1);
         case GLFW.GLFW_KEY_RIGHT -> this.move(1);
         case GLFW.GLFW_KEY_HOME -> this.sel = 0;
         case GLFW.GLFW_KEY_END -> this.sel = Math.max(0, list.size() - 1);
         case GLFW.GLFW_KEY_TAB -> this.setCategory((this.category + 1) % CATS.length);
         case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
            if (this.sel < list.size()) this.toggle(list.get(this.sel));
         }
         default -> {
            return false;
         }
      }
      return true;
   }

   // ---- Drawing ----
   /** Size of the card d places from the middle. */
   private float slotScale(float d, float fit) {
      float ad = Math.abs(d), near = Math.min(1.0F, ad);
      float focus = CardsLook.focusScale / 100.0F, side = CardsLook.sideScale / 100.0F;
      float zoom = CardsLook.openAnimation == 2 ? 0.8F + 0.2F * this.open : 1.0F;
      return fit * zoom * Math.max(0.3F, focus + (side - focus) * near - 0.04F * Math.max(0.0F, ad - 1.0F));
   }

   /** Center x of the card d places from the middle. */
   private float slotX(float d, float fit) {
      float dealt = CardsLook.openAnimation == 3 ? this.open : 1.0F;
      return this.viewW() / 2.0F + d * CardsLook.cardWidth * fit * CardsLook.spread / 100.0F * dealt;
   }

   @Override
   protected void drawGui(DrawContext c) {
      int txt = this.textRgb(), bg = CardsLook.background & 0xFFFFFF;
      int soft = or(CardsLook.subColor, mix(bg, txt, 0.5F));
      // Everything centers in the part of the screen the Customize panel leaves free
      int vwide = this.viewW(), mid = vwide / 2;
      List<Row> list = this.visible();
      int n = list.size();
      this.sel = n == 0 ? 0 : MathHelper.clamp(this.sel, 0, n - 1);
      this.pos = this.approach(this.pos, this.sel, 14.0F);
      if (n > 0) savedLabel = list.get(this.sel).label();
      if (CardsLook.layout == 2) {
         CardsDeck.draw(this, c, list);
         return;
      }

      // Top bar: name, search, buttons
      int barY = 10, barH = CardsLook.barHeight;
      int left = 14;
      String brand = CardsLook.showBrand ? CardsLook.brandText : "";
      if (!brand.isEmpty()) {
         this.text(c, brand, 14, barY + (barH - 8) / 2, a(txt, this.open));
         left += this.tw(brand) + 12;
      }
      int buttons = this.barButtons(c, vwide - 12, barY, barH);
      if (CardsLook.showSearch) {
         int sw = Math.min(CardsLook.searchWidth, buttons - left - 10);
         if (sw >= 60) {
            this.searchField(c, MathHelper.clamp(mid - sw / 2, left, buttons - 10 - sw), barY, sw, barH);
         } else {
            // No room next to the buttons: the search box gets its own row
            sw = Math.min(CardsLook.searchWidth, vwide - 24);
            barY += barH + 6;
            this.searchField(c, mid - sw / 2, barY, sw, barH);
         }
      }

      boolean top = CardsLook.dockPosition == 1;
      int dockH = CardsLook.dockHeight;
      int dockY = top ? barY + barH + Math.max(4, CardsLook.dockOffset - 2) : this.vh - dockH - CardsLook.dockOffset;
      int hy = top ? dockY + dockH + 10 : barY + barH + 12;
      this.drawDock(c, mid, dockY, dockH);

      // Category name and how many modules it has
      String query = "Search: " + this.fit(this.search.trim(), 120);
      if (CardsLook.showTitle) {
         float ts = CardsLook.titleSize / 100.0F;
         String title = !this.searching() ? CATS[this.category] : CardsLook.showSearch ? "Search" : query;
         this.textS(c, title, mid - this.tw(title) * ts / 2.0F, hy, ts, a(or(CardsLook.headingColor, txt), this.open));
         hy += Math.round(9.0F * ts) + 3;
      } else if (this.searching() && !CardsLook.showSearch) {
         // The search box is hidden: still show what is being typed
         this.textC(c, query, mid, hy, a(or(CardsLook.headingColor, txt), this.open));
         hy += 12;
      }
      if (CardsLook.showSubtitle) {
         String sub = this.searching() ? n + (n == 1 ? " result" : " results")
            : n + " modules  \u00B7  " + this.countIn(this.category, true) + " on";
         this.textC(c, sub, mid, hy, a(soft, this.open));
         hy += 12;
      }

      boolean sideArrows = CardsLook.arrows && CardsLook.arrowPosition == 1;
      boolean footArrows = CardsLook.arrows && !sideArrows;
      int as = CardsLook.arrowSize;
      int footH = CardsLook.counter || footArrows ? Math.max(footArrows ? as : 0, 12) + 8 : 0;
      int areaTop = hy + 4;
      int areaBot = (top ? this.vh - 10 : dockY - 8) - footH;
      int availH = Math.max(40, areaBot - areaTop);
      float fit = MathHelper.clamp(availH / (CardsLook.cardHeight * CardsLook.focusScale / 100.0F), 0.4F, 1.0F);
      float cy = areaTop + availH / 2.0F + CardsLook.carouselOffset + (CardsLook.openAnimation == 0 ? (1.0F - this.open) * 14.0F : 0.0F);

      if (n == 0) {
         this.textC(c, "No modules match \"" + this.fit(this.search.trim(), 120) + "\"", mid, (int)cy - 10, a(txt, this.open));
         this.textC(c, "Press Esc to clear the search", mid, (int)cy + 4, a(soft, this.open));
         return;
      }

      if (CardsLook.layout == 0) {
         this.drawCardGrid(c, list, hy + 2, top ? this.vh - 10 : dockY - 8);
         return;
      }

      // Cards, far ones first so the middle one ends up on top
      int side = CardsLook.sideCards;
      List<Integer> order = new ArrayList<>();
      for (int i = Math.max(0, (int)Math.floor(this.pos) - side - 1); i <= Math.min(n - 1, (int)Math.ceil(this.pos) + side + 1); i++) order.add(i);
      order.sort((p, q) -> Float.compare(Math.abs(q - this.pos), Math.abs(p - this.pos)));
      for (int i : order) this.drawCard(c, list.get(i), i, i - this.pos, cy, fit);

      boolean back = CardsLook.loop && n > 1 || this.sel > 0, forward = CardsLook.loop && n > 1 || this.sel < n - 1;
      if (footH > 0) {
         int fy = areaBot + 4, fh = footH - 8;
         int half = CardsLook.counter ? this.drawCounter(c, mid, fy + fh / 2, n, soft) / 2 : 0;
         if (footArrows) {
            this.arrow(c, mid - half - 12 - as, fy + (fh - as) / 2, "<", -1, back);
            this.arrow(c, mid + half + 12, fy + (fh - as) / 2, ">", 1, forward);
         }
      }
      if (sideArrows) {
         int off = Math.round(CardsLook.cardWidth * this.slotScale(0.0F, fit) / 2.0F) + 8;
         this.arrow(c, mid - off - as, Math.round(cy) - as / 2, "<", -1, back);
         this.arrow(c, mid + off, Math.round(cy) - as / 2, ">", 1, forward);
      }
   }

   /** Grid layout: every module at once as small cards, scrolling when they do not fit. */
   private void drawCardGrid(DrawContext c, List<Row> list, int top, int bot) {
      int vwide = this.viewW();
      int gap = CardsLook.gridGap, ch = CardsLook.showDescription ? CardsLook.gridCardHeight : Math.min(CardsLook.gridCardHeight, 46);
      int maxW = Math.max(120, Math.min(vwide - 40, 1000));
      int cols = MathHelper.clamp((maxW + gap) / (CardsLook.gridMinWidth + gap), 1, 8);
      int cw = (maxW - gap * (cols - 1)) / cols;
      int gw = cols * cw + gap * (cols - 1), gx = (vwide - gw) / 2;
      int gh = Math.max(20, bot - top), inset = 4;
      this.gCols = cols;
      this.gStep = ch + gap;
      int rows = (list.size() + cols - 1) / cols;
      this.gMax = Math.max(0, rows * (ch + gap) - gap - gh + inset * 2);
      if (this.kb) {
         int sy = this.sel / cols * (ch + gap);
         if (sy < this.gScrollTarget) this.gScrollTarget = sy;
         else if (sy + ch + inset * 2 > this.gScrollTarget + gh) this.gScrollTarget = sy + ch + inset * 2 - gh;
      }
      this.gScrollTarget = MathHelper.clamp(this.gScrollTarget, 0.0F, (float)this.gMax);
      this.gScroll = MathHelper.clamp(this.approach(this.gScroll, this.gScrollTarget, 18.0F), 0.0F, (float)this.gMax);
      int off = Math.round(this.gScroll);
      float rise = CardsLook.openAnimation == 0 ? (1.0F - this.open) * 14.0F : 0.0F;
      c.enableScissor(gx - 14, top, gx + gw + 14, top + gh);
      this.clip(gx - 14, top, gw + 28, gh);
      for (int i = 0; i < list.size(); i++) {
         int row = i / cols, col = i % cols;
         float deal = CardsLook.openAnimation == 3 ? MathHelper.clamp(this.open * 1.6F - row * 0.08F, 0.0F, 1.0F) : 1.0F;
         int x = gx + col * (cw + gap);
         int y = Math.round(top + inset + row * (ch + gap) - off + rise + (1.0F - deal) * 24.0F);
         if (y + ch < top - 4 || y > top + gh + 4) continue;
         this.drawGridCard(c, list.get(i), i, x, y, cw, ch, deal);
      }
      this.unclip();
      c.disableScissor();
      if (this.gMax > 0) {
         int soft = mix(CardsLook.background & 0xFFFFFF, this.textRgb(), 0.45F);
         int barH = Math.max(16, Math.round((float)gh * gh / (gh + this.gMax)));
         int barY = top + Math.round((float)(gh - barH) * this.gScroll / this.gMax);
         Round.pill(c, gx + gw + 8, barY, 3, barH, a(soft, 0.4F * this.open));
      }
   }

   /** One small card: icon, name, state and category, a line or two of description, the switch and a gear. */
   private void drawGridCard(DrawContext c, Row r, int index, int x, int y0, int w, int h, float deal) {
      float al = this.open * deal;
      if (al <= 0.02F) return;
      boolean on = r.on().getAsBoolean();
      float onT = this.anim("on:" + r.label(), on ? 1.0F : 0.0F, 14.0F);
      float hv = this.anim("gcard:" + r.label(), this.hover(x, y0, w, h) ? 1.0F : 0.0F, 16.0F);
      int y = y0 - Math.round(CardsLook.hoverLift * hv);
      int acc = this.accent(), surf = this.surface(), txt = this.textRgb();
      int cardOn = or(CardsLook.cardOnColor, CardsLook.enabledStyle == 2 ? acc : surf);
      boolean recolored = cardOn != surf;
      int fill = mix(mix(surf, txt, 0.04F * hv), cardOn, onT);
      int ink = recolored ? mix(txt, contrast(cardOn), onT) : txt;
      int soft = mix(fill, ink, 0.5F);
      int hot = recolored ? ink : acc;
      int edge = or(CardsLook.borderColor, mix(fill, ink, 0.07F + 0.06F * hv + 0.03F * onT));
      if (CardsLook.enabledStyle == 0 || CardsLook.borderOnColor >= 0) edge = mix(edge, or(CardsLook.borderOnColor, acc), onT * 0.55F);
      int rad = Math.min(CardsLook.radius, h / 2);

      if (CardsLook.shadow) Round.shadow(c, x, y, w, h, rad, Math.max(4, CardsLook.shadowSize * 2 / 3), a(CardsLook.shadowColor, CardsLook.shadowStrength / 100.0F * 0.7F * al));
      if (CardsLook.glow && onT > 0.01F) Round.shadow(c, x, y, w, h, rad, Math.max(4, CardsLook.glowSize * 2 / 3), a(or(CardsLook.glowColor, acc), CardsLook.glowStrength / 100.0F * 0.38F * onT * al));
      Round.rect(c, x, y, w, h, rad, a(fill, CardsLook.surfaceOpacity / 100.0F * al));
      if (CardsLook.border) Round.outline(c, x, y, w, h, rad, a(edge, al));
      if (CardsLook.enabledStyle == 1 && onT > 0.01F) Round.rect(c, x + rad + 2, y, w - rad * 2 - 4, 2, 1, a(or(CardsLook.borderOnColor, acc), onT * al));
      if (this.kb && index == this.sel) Round.outline(c, x - 2, y - 2, w + 4, h + 4, rad + 2, a(acc, 0.9F * al));
      this.zone(x, y0, w, h, CardsLook.clickToggles ? () -> this.toggle(r) : () -> this.sel = index, () -> this.settings(r));

      int pad = Math.min(CardsLook.padding, 10);
      int ib = Math.max(12, Math.min(CardsLook.iconBox, Math.min(24, h - pad * 2)));
      int cl = x + pad, cr = x + w - pad, ry = y + pad;
      // Switch, top right, in line with the icon
      int style = CardsLook.toggleStyle, tsc = Math.min(CardsLook.toggleScale, 100);
      int tgw = toggleW(style, tsc), th = Math.round(14 * tsc / 100.0F);
      int tOn = CardsLook.toggleOnColor >= 0 || !recolored ? CardsLook.toggleOnColor : mix(cardOn, contrast(cardOn), 0.85F);
      int ty = ry + (ib - th) / 2;
      this.drawToggle(c, style, cr - tgw, ty, onT, al, tsc, tOn, CardsLook.toggleOffColor, CardsLook.knobColor);
      this.zone(cr - tgw - 3, ty - 3, tgw + 6, th + 6, () -> this.toggle(r));
      int headR = cr - tgw - 6;
      boolean gear = r.settings() != null && CardsLook.buttonStyle != 3;
      // Short card with no text below: the gear sits next to the switch instead of in the bottom corner
      boolean gearBeside = gear && h < 56;
      if (gearBeside) headR -= 16;

      if (CardsLook.showIcons) {
         int boxOn = or(CardsLook.iconBoxOnColor, recolored ? mix(cardOn, contrast(cardOn), 0.2F) : mix(fill, ink, 0.12F));
         int box = mix(or(CardsLook.iconBoxColor, mix(fill, ink, 0.07F)), boxOn, onT);
         Round.rect(c, cl, ry, ib, ib, Math.min(CardsLook.iconBoxRadius, ib / 2), a(box, al));
         int isz = Math.max(6, Math.min(CardsLook.iconSize, ib - 8));
         int glyphOn = or(CardsLook.iconOnColor, recolored || CardsLook.iconBoxOnColor >= 0 ? contrast(boxOn) : ink);
         int glyph = mix(or(CardsLook.iconColor, mix(fill, ink, 0.55F)), glyphOn, onT);
         this.moduleIcon(c, r, cl + (ib - isz) / 2, ry + (ib - isz) / 2, isz, a(glyph, al));
         cl += ib + 7;
      }
      String status = CardsLook.showStatus ? (on ? "ON" : "OFF") : "";
      String cat = CardsLook.showCategory ? r.category().toUpperCase(Locale.ROOT) : "";
      boolean sub = !status.isEmpty() || !cat.isEmpty();
      float ts = Math.min(1.1F, CardsLook.titleScale / 100.0F);
      int room = Math.max(10, headR - cl);
      int nameY = ry + (CardsLook.showIcons ? ib / 2 : 5) - (sub ? Math.round(9.0F * ts) : 4);
      this.textS(c, this.fit(r.label(), (int)(room / ts)), cl, nameY, ts, a(or(CardsLook.titleColor, ink), al));
      if (sub) {
         int sy = nameY + Math.round(9.0F * ts) + 2;
         float sx = cl;
         if (!status.isEmpty()) {
            this.textS(c, status, sx, sy, 0.75F, a(mix(soft, or(CardsLook.statusOnColor, hot), onT), al));
            sx += this.tw(status) * 0.75F + 6.0F;
         }
         if (!cat.isEmpty()) this.textS(c, this.fit(cat, (int)((cl + room - sx) / 0.75F)), sx, sy, 0.75F, a(or(CardsLook.categoryColor, soft), al * 0.85F));
      }

      int dy =ry + Math.max(CardsLook.showIcons ? ib : 0, 18) + 6;
      if (CardsLook.showDescription && !r.desc().isEmpty()) {
         // Full size text stays sharp at every GUI scale
         float ds = Math.min(1.0F, CardsLook.descScale / 100.0F);
         int lh = Math.max(6, Math.round(10.0F * ds));
         int max = (y + h - pad + 2 - dy) / lh;
         if (CardsLook.descLines > 0) max = Math.min(max, CardsLook.descLines);
         max = Math.min(max, 3);
         if (max > 0) {
            int dw = w - pad * 2 - (gear ? 16 : 0);
            List<String> lines = this.wrapText(r.desc(), (int)(dw / ds), max);
            int dcol = a(or(CardsLook.descColor, soft), al);
            for (int i = 0; i < lines.size(); i++) this.textS(c, lines.get(i), x + pad, dy + i * lh, ds, dcol);
         }
      }
      if (gear) {
         int gs = 10;
         int gxp = gearBeside ? cr - tgw - 6 - gs : x + w - pad - gs + 2;
         int gyp = gearBeside ? ry + (ib - gs) / 2 : y + h - pad - gs + 2;
         float gv = this.anim("ggear:" + r.label(), this.hover(gxp - 3, gyp - 3, gs + 6, gs + 6) ? 1.0F : 0.0F, 18.0F);
         if (gv > 0.01F) Round.rect(c, gxp - 3, gyp - 3, gs + 6, gs + 6, 4, a(mix(fill, ink, 0.1F), al * gv));
         this.icon(c, VcIcons.GEAR, gxp, gyp, gs, a(mix(fill, ink, 0.28F + 0.22F * hv + 0.5F * gv), al));
         this.zone(gxp - 3, gyp - 3, gs + 6, gs + 6, () -> this.settings(r), () -> this.settings(r));
      }
   }

   /** Where you are in the list: number, dots or a bar. Returns its width. */
   private int drawCounter(DrawContext c, int mid, int cy, int n, int soft) {
      int acc = this.accent();
      if (CardsLook.counterStyle == 1) {
         int show = Math.min(n, 9), first = MathHelper.clamp(this.sel - show / 2, 0, n - show);
         int w = show * 8 - 4, x = mid - w / 2;
         for (int i = 0; i < show; i++) {
            int idx = first + i;
            Round.circle(c, x + i * 8, cy - 2, 4, a(idx == this.sel ? acc : soft, this.open * (idx == this.sel ? 1.0F : 0.55F)));
            this.zone(x + i * 8 - 2, cy - 5, 8, 10, () -> this.sel = idx);
         }
         return w;
      }
      if (CardsLook.counterStyle == 2) {
         int w = 70, x = mid - w / 2, thumb = Math.max(8, w / Math.max(1, n));
         Round.pill(c, x, cy - 1, w, 3, a(soft, 0.4F * this.open));
         float t = n <= 1 ? 0.0F : MathHelper.clamp(this.pos / (n - 1), 0.0F, 1.0F);
         Round.pill(c, x + Math.round((w - thumb) * t), cy - 1, thumb, 3, a(acc, this.open));
         return w;
      }
      String count = this.sel + 1 + " / " + n;
      this.textC(c, count, mid, cy - 4, a(soft, this.open));
      return this.tw(count);
   }

   /** Previous / next button. */
   private void arrow(DrawContext c, int x, int y, String glyph, int by, boolean usable) {
      int bg = CardsLook.background & 0xFFFFFF, surf = this.surface(), txt = this.textRgb();
      int size = CardsLook.arrowSize;
      float hv = this.anim("arrow" + by, usable && this.hover(x, y, size, size) ? 1.0F : 0.0F, 18.0F);
      int fill = a(mix(surf, txt, 0.08F + 0.14F * hv), this.open * (usable ? 1.0F : 0.45F));
      if (CardsLook.arrowStyle == 0) Round.circle(c, x, y, size, fill);
      else if (CardsLook.arrowStyle == 1) Round.rect(c, x, y, size, size, 3, fill);
      int ink = CardsLook.arrowStyle == 2 ? mix(bg, txt, 0.6F + 0.4F * hv) : mix(surf, txt, 0.8F + 0.2F * hv);
      this.textC(c, glyph, x + size / 2, y + (size - 8) / 2, a(usable ? ink : mix(bg, txt, 0.35F), this.open));
      if (usable) this.zone(x, y, size, size, () -> this.move(by));
   }

   /** Category dock: one pill, separate buttons or underlined text. */
   private void drawDock(DrawContext c, int mid, int y, int h) {
      int surf = this.surface(), txt = this.textRgb();
      boolean icons = CardsLook.dockIcons, labels = CardsLook.dockLabels || !icons;
      int style = CardsLook.dockStyle;
      int gap = style == 0 ? 0 : 4, inset = style == 0 ? 3 : 0;
      int rad = Math.min(h / 2, CardsLook.dockRadius);
      boolean own = CardsLook.dockActiveColor >= 0;
      int base = or(CardsLook.dockColor, surf);
      int active = own ? CardsLook.dockActiveColor & 0xFFFFFF : style == 2 ? this.accent() : mix(base, txt, 0.12F);
      int activeInk = own ? contrast(active) : txt;
      float op = CardsLook.dockOpacity / 100.0F * this.open;
      String[] label = new String[CATS.length];
      int[] w = new int[CATS.length];
      int total = inset * 2 + gap * (CATS.length - 1);
      for (int i = 0; i < CATS.length; i++) {
         String count = CardsLook.dockCounts ? String.valueOf(this.countIn(i, false)) : "";
         label[i] = labels ? CATS[i] + (count.isEmpty() ? "" : " " + count) : count;
         w[i] = 16 + (icons ? 10 : 0) + (label[i].isEmpty() ? 0 : this.tw(label[i]) + (icons ? 4 : 0));
         total += w[i];
      }
      int x = mid - total / 2;
      if (style == 0) {
         Round.rect(c, x, y, total, h, rad, a(base, op));
         if (CardsLook.border) Round.outline(c, x, y, total, h, rad, a(mix(surf, txt, 0.09F), this.open));
      }
      int ix = x + inset, iy = y + inset, ih = h - inset * 2, ir = Math.max(0, Math.min(ih / 2, rad - inset));
      for (int i = 0; i < CATS.length; i++) {
         int idx = i;
         float on = this.anim("dock" + i, !this.searching() && this.category == i ? 1.0F : 0.0F, 16.0F);
         float hv = this.anim("dockHover" + i, this.hover(ix, iy, w[i], ih) ? 1.0F : 0.0F, 18.0F);
         int idle = or(CardsLook.dockTextColor, mix(surf, txt, 0.55F + 0.35F * hv));
         int col;
         if (style == 2) {
            Round.rect(c, ix, iy, w[i], ih, ir, a(txt, 0.07F * hv * this.open));
            Round.rect(c, ix + 6, y + h - 3, w[i] - 12, 2, 1, a(active, on * this.open));
            col = a(mix(idle, active, on), this.open);
         } else {
            if (style == 1) {
               Round.rect(c, ix, iy, w[i], ih, ir, a(base, op));
               if (CardsLook.border) Round.outline(c, ix, iy, w[i], ih, ir, a(mix(surf, txt, 0.09F), this.open * (1.0F - on)));
            }
            Round.rect(c, ix, iy, w[i], ih, ir, a(txt, 0.05F * hv * (1.0F - on) * this.open));
            Round.rect(c, ix, iy, w[i], ih, ir, a(active, on * this.open));
            col = a(mix(idle, activeInk, on), this.open);
         }
         int cx = ix + 8;
         if (icons) {
            this.catIcon(c, i, cx, y + (h - 10) / 2, 10, col);
            cx += 14;
         }
         this.text(c, label[i], cx, y + (h - 8) / 2, col);
         this.zone(ix, iy, w[i], ih, () -> this.setCategory(idx));
         ix += w[i] + gap;
      }
   }

   /** Click zone given in the coordinates of the card being drawn. */
   private void cardZone(int x, int y, int w, int h, Runnable left) {
      this.zone(Math.round(this.cardX + x * this.cardS), Math.round(this.cardY + y * this.cardS), Math.round(w * this.cardS), Math.round(h * this.cardS), left);
   }

   private int dimBg;
   private float dimAmt;

   /** A color on the card being drawn: side cards dim towards the background instead of turning see-through. */
   private int dm(int rgb) {
      return mix(rgb, this.dimBg, this.dimAmt);
   }

   /** One card. d is how many cards it is away from the middle (negative = left). */
   private void drawCard(DrawContext c, Row r, int index, float d, float cy, float fit) {
      int cw = CardsLook.cardWidth, ch = CardsLook.cardHeight;
      float ad = Math.abs(d), near = Math.min(1.0F, ad);
      float al = this.open * MathHelper.clamp(CardsLook.sideCards + 1 - ad, 0.0F, 1.0F);
      if (al <= 0.03F) return;
      float s = this.slotScale(d, fit);
      float cx = this.slotX(d, fit);
      cy += CardsLook.arc * ad * ad * 0.6F * fit;
      boolean on = r.on().getAsBoolean();
      float onT = this.anim("on:" + r.label(), on ? 1.0F : 0.0F, 14.0F);
      boolean focused = index == this.sel && ad < 0.35F;

      float ox = cx - cw * s / 2.0F, oy = cy - ch * s / 2.0F;
      int zx = Math.round(ox), zy = Math.round(oy), zw = Math.round(cw * s), zh = Math.round(ch * s);
      if (CardsLook.hoverLift > 0) {
         float lift = this.anim("lift:" + r.label(), focused && this.hover(zx, zy, zw, zh) ? 1.0F : 0.0F, 16.0F) * CardsLook.hoverLift;
         cy -= lift;
         oy -= lift;
      }
      if (focused) {
         Runnable left = CardsLook.clickToggles ? () -> this.toggle(r) : null;
         this.zone(zx, zy, zw, zh, left, () -> this.settings(r));
      } else {
         this.zone(zx, zy, zw, zh, () -> this.sel = index, () -> this.sel = index);
      }

      // Colors
      this.dimBg = CardsLook.background & 0xFFFFFF;
      this.dimAmt = CardsLook.sideFade / 100.0F * near;
      int acc = this.accent(), surf = this.surface(), txt = this.textRgb();
      int cardOn = or(CardsLook.cardOnColor, CardsLook.enabledStyle == 2 ? acc : surf);
      boolean recolored = cardOn != surf;
      int fill = mix(surf, cardOn, onT);
      int ink = recolored ? mix(txt, contrast(cardOn), onT) : txt;
      int soft = mix(fill, ink, 0.5F);
      // What says "enabled" on top of the card: the accent, unless the card itself already has a color of its own
      int hot = recolored ? ink : acc;
      int edge = or(CardsLook.borderColor, mix(fill, ink, 0.09F));
      if (CardsLook.enabledStyle == 0 || CardsLook.borderOnColor >= 0) edge = mix(edge, or(CardsLook.borderOnColor, acc), onT);

      // A see-through card would show the cards behind it: those stop at its edge
      boolean cut = CardsLook.surfaceOpacity < 100 && CardsLook.tilt == 0 && CardsLook.arc == 0 && ad > 0.5F;
      if (cut) {
         float nd = d - Math.signum(d), half = cw * this.slotScale(nd, fit) / 2.0F, nx = this.slotX(nd, fit);
         int trim = Math.min(4, CardsLook.radius / 3);
         if (d < 0.0F) c.enableScissor(-this.vw, -this.vh, Math.round(nx - half) + trim, this.vh * 2);
         else c.enableScissor(Math.round(nx + half) - trim, -this.vh, this.vw * 2, this.vh * 2);
      }

      int gmx = this.mx, gmy = this.my;
      this.cardX = ox;
      this.cardY = oy;
      this.cardS = s;
      this.mx = Math.round((gmx - ox) / s);
      this.my = Math.round((gmy - oy) / s);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      if (CardsLook.tilt != 0) c.getMatrices().rotate((float)Math.toRadians(CardsLook.tilt * MathHelper.clamp(d, -1.0F, 1.0F)));
      c.getMatrices().scale(s, s);
      c.getMatrices().translate(-cw / 2.0F, -ch / 2.0F);

      int rad = Math.min(CardsLook.radius, Math.min(cw, ch) / 2);
      if (CardsLook.shadow) Round.shadow(c, 0, 0, cw, ch, rad, CardsLook.shadowSize, a(CardsLook.shadowColor, CardsLook.shadowStrength / 100.0F * al));
      if (CardsLook.glow) Round.shadow(c, 0, 0, cw, ch, rad, CardsLook.glowSize, a(this.dm(or(CardsLook.glowColor, acc)), CardsLook.glowStrength / 100.0F * onT * al));
      Round.rect(c, 0, 0, cw, ch, rad, a(this.dm(fill), CardsLook.surfaceOpacity / 100.0F * al));
      if (CardsLook.border) Round.outline(c, 0, 0, cw, ch, rad, a(this.dm(edge), al));
      if (CardsLook.enabledStyle == 1) Round.rect(c, rad + 2, 0, cw - rad * 2 - 4, 3, 1, a(this.dm(or(CardsLook.borderOnColor, acc)), onT * al));

      int style = CardsLook.toggleStyle, tsc = CardsLook.toggleScale, tpos = CardsLook.togglePosition;
      int tgw = toggleW(style, tsc), th = Math.round(14 * tsc / 100.0F);
      int pad = CardsLook.padding, iw = cw - pad * 2, y = pad;
      boolean center = CardsLook.textAlign == 1;
      int headRight = cw - pad - (tpos == 2 ? tgw + 6 : 0);

      // Top: icon, category, enabled or not
      String cat = CardsLook.showCategory ? r.category().toUpperCase(Locale.ROOT) : "";
      String status = !CardsLook.showStatus ? "" : on ? "Enabled" : "Disabled";
      int catCol = a(this.dm(or(CardsLook.categoryColor, soft)), al);
      int statusCol = a(this.dm(mix(soft, or(CardsLook.statusOnColor, hot), onT)), al);
      if (CardsLook.showIcons) {
         int ib = CardsLook.iconBox, isz = Math.min(CardsLook.iconSize, ib);
         int bx = center ? (cw - ib) / 2 : pad;
         int boxOn = or(CardsLook.iconBoxOnColor, recolored ? mix(cardOn, contrast(cardOn), 0.2F) : mix(fill, ink, 0.12F));
         int box = mix(or(CardsLook.iconBoxColor, mix(fill, ink, 0.07F)), boxOn, onT);
         Round.rect(c, bx, y, ib, ib, Math.min(CardsLook.iconBoxRadius, ib / 2), a(this.dm(box), al));
         int glyphOn = or(CardsLook.iconOnColor, recolored || CardsLook.iconBoxOnColor >= 0 ? contrast(boxOn) : ink);
         int glyph = mix(or(CardsLook.iconColor, mix(fill, ink, 0.55F)), glyphOn, onT);
         this.moduleIcon(c, r, bx + (ib - isz) / 2, y + (ib - isz) / 2, isz, a(this.dm(glyph), al));
         if (center) {
            y += ib + 6;
            if (!cat.isEmpty()) {
               this.textS(c, cat, (cw - this.tw(cat) * 0.75F) / 2.0F, y, 0.75F, catCol);
               y += 9;
            }
            if (!status.isEmpty()) {
               this.textC(c, status, cw / 2, y, statusCol);
               y += 12;
            }
         } else {
            int tx = pad + ib + 8, room = headRight - tx;
            boolean both = !cat.isEmpty() && !status.isEmpty();
            this.textS(c, this.fit(cat, (int)(room / 0.75F)), tx, y + ib / 2 - (both ? 10 : 3), 0.75F, catCol);
            this.text(c, this.fit(status, room), tx, y + ib / 2 - (both ? 0 : 4), statusCol);
            y += ib + 10;
         }
      } else if (!cat.isEmpty() || !status.isEmpty()) {
         float cwid = this.tw(cat) * 0.75F, swid = this.tw(status) * 0.75F, gap = cat.isEmpty() || status.isEmpty() ? 0.0F : 6.0F;
         float x0 = center ? (cw - cwid - gap - swid) / 2.0F : pad;
         this.textS(c, cat, x0, y, 0.75F, catCol);
         this.textS(c, status, x0 + cwid + gap, y, 0.75F, statusCol);
         y += 12;
      }

      // Name
      float ts = CardsLook.titleScale / 100.0F;
      String name = this.fit(r.label(), (int)((y == pad && tpos == 2 ? headRight - pad : iw) / ts));
      this.textS(c, name, center ? (cw - this.tw(name) * ts) / 2.0F : pad, y, ts, a(this.dm(or(CardsLook.titleColor, ink)), al));
      y += Math.round(9.0F * ts) + 5;

      // Bottom row: toggle and settings button
      boolean hasButton = r.settings() != null && CardsLook.buttonStyle != 3;
      boolean rowToggle = tpos != 2;
      int rowH = Math.max(hasButton ? 16 : 0, rowToggle ? th : 0);
      int rowY = ch - pad - rowH;

      if (CardsLook.showDescription && !r.desc().isEmpty()) {
         float ds = CardsLook.descScale / 100.0F;
         int lh = Math.max(6, Math.round(10.0F * ds));
         int max = ((rowH > 0 ? rowY - 6 : ch - pad) - y) / lh;
         if (CardsLook.descLines > 0) max = Math.min(max, CardsLook.descLines);
         if (max > 0) {
            List<String> lines = this.wrapText(r.desc(), (int)(iw / ds), max);
            int dcol = a(this.dm(or(CardsLook.descColor, soft)), al);
            for (int i = 0; i < lines.size(); i++) {
               String ln = lines.get(i);
               this.textS(c, ln, center ? (cw - this.tw(ln) * ds) / 2.0F : pad, y + i * lh, ds, dcol);
            }
         }
      }

      // On a card that is filled with the accent, an accent colored switch would vanish
      int tOn = CardsLook.toggleOnColor >= 0 || !recolored ? CardsLook.toggleOnColor : mix(cardOn, contrast(cardOn), 0.85F);
      int tx = tpos == 0 ? pad : cw - pad - tgw;
      int ty = tpos != 2 ? rowY + (rowH - th) / 2 : pad + (CardsLook.showIcons && !center ? Math.max(0, (CardsLook.iconBox - th) / 2) : 0);
      this.drawToggle(c, style, tx, ty, onT, al * (1.0F - this.dimAmt * 0.6F), tsc, tOn, CardsLook.toggleOffColor, CardsLook.knobColor);
      if (focused) this.cardZone(tx - 3, ty - 3, tgw + 6, th + 6, () -> this.toggle(r));

      if (hasButton) {
         String label = "Settings";
         int lw = this.tw(label), free = iw - (rowToggle ? tgw + 8 : 0);
         int bw = CardsLook.buttonStyle == 2 ? free : CardsLook.buttonStyle == 0 && free >= lw + 14 ? lw + 14 : 16;
         bw = Math.max(16, Math.min(bw, free));
         int bx = tpos == 1 ? pad : tpos == 2 && center ? (cw - bw) / 2 : cw - pad - bw;
         int by = rowY + (rowH - 16) / 2;
         boolean hv = focused && this.hover(bx, by, bw, 16);
         boolean own = CardsLook.buttonColor >= 0;
         int bcol = own ? mix(CardsLook.buttonColor, contrast(CardsLook.buttonColor), hv ? 0.14F : 0.0F) : mix(fill, ink, hv ? 0.24F : 0.11F);
         int btxt = or(CardsLook.buttonTextColor, own ? contrast(CardsLook.buttonColor) : mix(fill, ink, 0.88F));
         Round.rect(c, bx, by, bw, 16, Math.min(8, CardsLook.buttonRadius), a(this.dm(bcol), al));
         if (bw >= lw + 10) this.text(c, label, bx + (bw - lw) / 2, by + 4, a(this.dm(btxt), al));
         else this.icon(c, VcIcons.GEAR, bx + (bw - 8) / 2, by + 4, 8, a(this.dm(btxt), al));
         if (focused) this.cardZone(bx, by, bw, 16, () -> this.settings(r));
      }

      c.getMatrices().popMatrix();
      this.mx = gmx;
      this.my = gmy;
      if (cut) c.disableScissor();
   }
}
