package com.voidcyan.client.screen;

import static com.voidcyan.client.screen.SettingsStyle.*;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Editor for {@link SettingsStyle}: a grid of themes, then every color, shape, control, text, header/footer and
 * motion option. It is itself a settings window, so every change previews live.
 */
public class SettingsStyleScreen extends BaseSettingsScreen {
   private static int[][] swatches;
   private String flash;
   private long flashAt;

   public SettingsStyleScreen(Screen parent) {
      super(parent, "Settings Style");
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   @Override
   protected String subtitleOverride() {
      if (this.flash != null && System.currentTimeMillis() - this.flashAt < 2500L) return this.flash;
      return "Theme: " + (preset >= 0 ? PRESETS[preset] : "Custom") + "  -  changes apply to every settings window";
   }

   private void flash(String message) {
      this.flash = message;
      this.flashAt = System.currentTimeMillis();
   }

   /** Any hand edit turns the theme into "Custom". */
   private static <T> Consumer<T> mark(Consumer<T> c) {
      return v -> {
         c.accept(v);
         preset = -1;
      };
   }

   /** bg, text, accent (-1 = theme color) of every theme, read by applying each one and restoring the current style. */
   private static int[][] swatches() {
      if (swatches == null) {
         Properties keep = new Properties();
         save(keep);
         swatches = new int[PRESETS.length][];
         for (int i = 0; i < PRESETS.length; i++) {
            applyPreset(i);
            swatches[i] = new int[]{bgColor, textColor, accentMode == 1 ? accentColor : -1, trackColor, windowRadius};
         }

         load(keep);
      }

      return swatches;
   }

   private static final int COLS = 4, CELL_H = 44, GAP = 6;

   private void addThemeGrid() {
      int rows = (PRESETS.length + COLS - 1) / COLS;
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return rows * (CELL_H + GAP) + 8;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int[][] sw = swatches();
            int cw = (w - GAP * (COLS - 1)) / COLS;
            for (int i = 0; i < PRESETS.length; i++) {
               int cx = x + i % COLS * (cw + GAP), cy = y + 6 + i / COLS * (CELL_H + GAP);
               boolean hov = GuiStyle.inRect(mx, my, cx, cy, cw, CELL_H);
               boolean sel = i == preset;
               // Themes without their own accent use the client theme color
               int a = sw[i][2] >= 0 ? sw[i][2] : VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
               int r = Math.min(8, Math.max(0, sw[i][4] / 2));
               // Mini window in the theme's own colors: "Aa", a switch and a slider
               Round.rect(ctx, cx, cy, cw, 28, r, 0xFF000000 | sw[i][0]);
               Round.outline(ctx, cx, cy, cw, 28, r, sel ? alpha(255, accent & 0xFFFFFF) : hov ? overlay(0x60) : overlay(0x22));
               if (sel) Round.outline(ctx, cx + 1, cy + 1, cw - 2, 26, Math.max(0, r - 1), alpha(0x80, accent & 0xFFFFFF));
               ctx.drawText(tr(), "Aa", cx + 6, cy + 10, 0xFF000000 | sw[i][1], false);
               int tx = cx + cw - 22;
               Round.rect(ctx, tx, cy + 8, 16, 9, 4, 0xFF000000 | a);
               Round.circle(ctx, tx + 8, cy + 9, 6, 0xFFFFFFFF);
               Round.rect(ctx, cx + 24, cy + 20, cw - 30, 2, 1, 0xFF000000 | sw[i][3]);
               Round.rect(ctx, cx + 24, cy + 20, (cw - 30) / 2, 2, 1, 0xFF000000 | a);
               String n = ellipsis(PRESETS[i], cw);
               ctx.drawText(tr(), n, cx + (cw - tr().getWidth(n)) / 2, cy + 32, sel ? fg() : hov ? soft() : muted(), false);
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            int cw = (w - GAP * (COLS - 1)) / COLS;
            for (int i = 0; i < PRESETS.length; i++) {
               int cx = x + i % COLS * (cw + GAP), cy = y + 6 + i / COLS * (CELL_H + GAP);
               if (GuiStyle.inRect(mx, my, cx, cy, cw, CELL_H)) {
                  applyPreset(i);
                  SettingsStyleScreen.this.flash(PRESETS[i] + " theme applied");
                  return true;
               }
            }

            return false;
         }
      });
   }

   @Override
   protected void buildSettings() {
      this.addSection("Themes");
      this.addThemeGrid();
      this.addButton("Surprise Me", "Randomize", () -> {
         randomize();
         this.flash("Random style rolled - click again for another");
      });
      this.desc("A random readable theme with random shapes and controls");
      this.addButton("Share Style", "Copy Code", () -> {
         MinecraftClient.getInstance().keyboard.setClipboard(exportCode());
         this.flash("Style code copied to the clipboard");
      });
      this.desc("Copies a code a friend can paste to get your exact look");
      this.addButton("Use a Style Code", "Paste", () -> {
         boolean ok = importCode(MinecraftClient.getInstance().keyboard.getClipboard());
         this.flash(ok ? "Style applied from the clipboard" : "No style code in the clipboard");
      });
      this.addButton("Reset", "Reset Theme", () -> {
         applyPreset(Math.max(0, preset));
         this.flash((preset >= 0 ? PRESETS[preset] : "VoidCyan") + " reset to its defaults");
      });

      this.addSection("Colors");
      this.addEnum("Accent", ACCENT_MODES, () -> accentMode, mark(v -> accentMode = v));
      this.desc("Your client theme color, a color of your own, or a cycling rainbow");
      this.addColorPicker("Accent Color", () -> accentColor, mark(v -> accentColor = v));
      this.addIntSlider("Rainbow Speed", 1, 20, () -> rainbowSpeed, mark(v -> rainbowSpeed = v), () -> accentMode == 2);
      this.addColorPicker("Background", () -> bgColor, mark(v -> bgColor = v));
      this.addTransparency("Background Transparency", 20, 100, () -> bgOpacity, mark(v -> bgOpacity = v));
      this.addColorPicker("Text", () -> textColor, mark(v -> textColor = v));
      this.addColorPicker("Secondary Text", () -> mutedColor, mark(v -> mutedColor = v));
      this.addColorPicker("Switch & Slider Track", () -> trackColor, mark(v -> trackColor = v));
      this.addColorPicker("Knobs", () -> knobColor, mark(v -> knobColor = v));
      this.addColorPicker("Outline", () -> outlineColor, mark(v -> outlineColor = v));
      this.addTransparency("Outline Transparency", 0, 100, () -> outlineOpacity, mark(v -> outlineOpacity = v));
      this.addIntSlider("Divider Strength", 0, 30, () -> dividerOpacity, mark(v -> dividerOpacity = v));
      this.addIntSlider("Hover Strength", 0, 30, () -> hoverStrength, mark(v -> hoverStrength = v));
      this.addColorPicker("Backdrop", () -> backdropColor, mark(v -> backdropColor = v));
      this.addIntSlider("Backdrop Dim", 0, 95, () -> backdropDim, mark(v -> backdropDim = v));

      this.addSection("Window");
      this.addIntSlider("Size (%)", 40, 150, () -> SettingsStyle.pendingSize >= 0 ? SettingsStyle.pendingSize : size, mark(v -> SettingsStyle.pendingSize = v));
      this.desc("Shrinks or grows everything; snaps to sizes that keep text sharp");
      this.addIntSlider("Width", 260, 560, () -> windowWidth, mark(v -> windowWidth = v));
      this.addIntSlider("Max Height (% of screen)", 40, 100, () -> maxHeight, mark(v -> maxHeight = v));
      this.addEnum("Position", POSITIONS, () -> position, mark(v -> position = v));
      this.addIntSlider("Window Corners", 0, 24, () -> windowRadius, mark(v -> windowRadius = v));
      this.addIntSlider("Control Corners", 0, 9, () -> controlRadius, mark(v -> controlRadius = v));
      this.desc("0 gives square buttons, boxes and keycaps");
      this.addIntSlider("Shadow", 0, 100, () -> shadow, mark(v -> shadow = v));
      this.addBoolean("Outline", () -> outline, mark(v -> outline = v));
      this.addBoolean("Accent Line", () -> accentLine, mark(v -> accentLine = v));
      this.desc("A strip of accent color along the top edge");
      this.addBoolean("Accent Glow", () -> accentGlow, mark(v -> accentGlow = v));
      this.desc("A soft halo of accent color around the window");

      this.addSection("Rows");
      this.addEnum("Density", DENSITIES, () -> density, mark(v -> density = v));
      this.addEnum("Row Style", ROW_STYLES, () -> rowStyle, mark(v -> rowStyle = v));
      this.desc("Lines, cards, nothing, alternating stripes or outlined boxes");
      this.addBoolean("Descriptions", () -> rowDescriptions, mark(v -> rowDescriptions = v));
      this.desc("The small grey help text under some settings, like this one");
      this.addBoolean("Click Anywhere To Toggle", () -> rowClickToggles, mark(v -> rowClickToggles = v));
      this.desc("Off: only the switch itself flips a setting");

      this.addSection("Controls");
      this.addEnum("Toggle Style", TOGGLE_STYLES, () -> toggleStyle, mark(v -> toggleStyle = v));
      this.addEnum("Slider Style", SLIDER_STYLES, () -> sliderStyle, mark(v -> sliderStyle = v));
      this.addEnum("Slider Knob", KNOB_STYLES, () -> knobStyle, mark(v -> knobStyle = v));
      this.addEnum("Slider Value", VALUE_STYLES, () -> valueStyle, mark(v -> valueStyle = v));
      this.addIntSlider("Segmented Choices Up To", 0, 6, () -> segmentMax, mark(v -> segmentMax = v));
      this.desc("Lists this short show as a row of pills instead of a dropdown; 0 = always dropdowns");
      this.addIntSlider("Dropdown Width", 100, 240, () -> dropdownWidth, mark(v -> dropdownWidth = v));
      this.addBoolean("Show Hex Codes", () -> showHex, mark(v -> showHex = v));
      this.desc("The #RRGGBB text next to color settings");

      this.addSection("Text");
      this.addEnum("Label Case", LABEL_CASES, () -> labelCase, mark(v -> labelCase = v));
      this.addBoolean("Bold Labels", () -> boldLabels, mark(v -> boldLabels = v));
      this.addBoolean("Text Shadow", () -> textShadow, mark(v -> textShadow = v));

      this.addSection("Header & Footer");
      this.addEnum("Title", ALIGNS, () -> titleAlign, mark(v -> titleAlign = v));
      this.addBoolean("Large Title", () -> largeTitle, mark(v -> largeTitle = v));
      this.addBoolean("Title Icon", () -> titleIcon, mark(v -> titleIcon = v));
      this.addBoolean("Module Description", () -> moduleDescription, mark(v -> moduleDescription = v));
      this.desc("The one-line summary under the title");
      this.addBoolean("Header Line", () -> headerLine, mark(v -> headerLine = v));
      this.addBoolean("Close Button", () -> closeButton, mark(v -> closeButton = v));
      this.addBoolean("Style Button", () -> styleButton, mark(v -> styleButton = v));
      this.desc("The brush in every settings window that opens this page");
      this.addBoolean("Footer", () -> footer, mark(v -> footer = v));

      this.addSection("Motion");
      this.addEnum("Open Animation", OPEN_ANIMS, () -> openAnim, mark(v -> openAnim = v));
      this.addIntSlider("Animation Speed (%)", 25, 300, () -> animSpeed, mark(v -> animSpeed = v));
      this.addBoolean("Rows Slide In", () -> stagger, mark(v -> stagger = v));
      this.addBoolean("Hover Effects", () -> hoverEffects, mark(v -> hoverEffects = v));
      this.addIntSlider("Scroll Smoothness", 5, 100, () -> scrollSmooth, mark(v -> scrollSmooth = v));
      this.desc("Low = gliding, 100 = instant");
      this.addBoolean("Fade At Edges", () -> edgeFade, mark(v -> edgeFade = v));
      this.addEnum("Scrollbar", SCROLLBARS, () -> scrollbar, mark(v -> scrollbar = v));
   }
}
