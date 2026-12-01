package com.voidcyan.client.screen;

import static com.voidcyan.client.screen.SettingsStyle.*;

import com.voidcyan.client.ModuleDescriptions;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * Settings window shared by every module. How it looks comes from {@link SettingsStyle} (themes, colors, shapes,
 * controls, text and motion), which the player edits in {@link SettingsStyleScreen}.
 */
public abstract class BaseSettingsScreen extends Screen {
   protected final Screen parent;
   /** If set, the next settings screen created returns here instead of to the parent it was given. */
   public static Screen nextParent;
   private final String titleStr;
   private long openTime;
   private final List<BaseSettingsScreen.SettingEntry<?>> entries = new ArrayList<>();
   private int draggingIndex = -1;
   private BaseSettingsScreen.SettingEntry<?> listeningKeybind = null;
   private ColorPickerModal colorModal = null;
   private float scrollOffset = 0.0F;
   private float scrollTarget = 0.0F;

   private static final int PAD = 4;
   // Row content sits inside the row background: background inset from the window edge, content inset further
   private static final int CARD_IN = 8, CONTENT_IN = 18;
   private static final int INLINE_CARD_IN = 6, INLINE_CONTENT_IN = 14;

   protected BaseSettingsScreen(Screen parent, String title) {
      super(Text.literal(title));
      // A caller can route "back" somewhere else (the HUD editor opens settings through the module list).
      this.parent = nextParent != null ? nextParent : parent;
      nextParent = null;
      this.titleStr = title;
   }

   protected abstract void buildSettings();

   protected boolean includeAutoToggleKeybind() {
      return true;
   }

   protected void addBoolean(String label, Supplier<Boolean> get, Consumer<Boolean> set) {
      // No "Enabled" row in any module's settings: modules are switched from their card or keybind
      if (label.equals("Enabled")) return;
      this.entries.add(new BaseSettingsScreen.BoolEntry(label, get, set));
   }

   protected void addSlider(String label, float min, float max, Supplier<Float> get, Consumer<Float> set) {
      this.entries.add(new BaseSettingsScreen.FloatEntry(label, min, max, get, set));
   }

   protected void addIntSlider(String label, int min, int max, Supplier<Integer> get, Consumer<Integer> set) {
      this.entries.add(new BaseSettingsScreen.IntEntry(label, min, max, get, set));
   }

   /**
    * A Transparency slider for a setting stored as opacity: it shows the reverse (higher = more see-through), so saved
    * configs keep their meaning.
    */
   protected void addTransparency(String label, int min, int max, Supplier<Integer> opacity, Consumer<Integer> setOpacity) {
      this.addIntSlider(label, min, max, () -> min + max - opacity.get(), v -> setOpacity.accept(min + max - v));
   }

   protected void addTransparency(String label, float min, float max, Supplier<Float> opacity, Consumer<Float> setOpacity) {
      this.addSlider(label, min, max, () -> min + max - opacity.get(), v -> setOpacity.accept(min + max - v));
   }

   protected void addIntSlider(String label, int min, int max, Supplier<Integer> get, Consumer<Integer> set, Supplier<Boolean> enabledCondition) {
      this.entries.add(new BaseSettingsScreen.IntEntry(label, min, max, get, set, enabledCondition));
   }

   /** Int slider whose value is shown through format (like "∞" for the last step). */
   protected void addIntSliderFormatted(String label, int min, int max, Supplier<Integer> get, Consumer<Integer> set, java.util.function.IntFunction<String> format) {
      BaseSettingsScreen.IntEntry e = new BaseSettingsScreen.IntEntry(label, min, max, get, set);
      e.format = format;
      this.entries.add(e);
   }

   protected void addEnum(String label, String[] opts, Supplier<Integer> get, Consumer<Integer> set) {
      this.entries.add(new BaseSettingsScreen.EnumEntry(label, opts, get, set));
   }

   protected void addDropdown(String label, Supplier<String[]> optsSupplier, Supplier<String> get, Consumer<String> set) {
      this.entries.add(new BaseSettingsScreen.StringDropdownEntry(label, optsSupplier, get, set));
   }

   protected void addKeybind(String label, Supplier<Integer> get, Consumer<Integer> set) {
      this.entries.add(new BaseSettingsScreen.KeybindEntry(label, get, set));
   }

   protected void addButton(String label, String btnText, Runnable action) {
      this.entries.add(new BaseSettingsScreen.ActionEntry(label, btnText, action));
   }

   protected void addInputField(String label, Supplier<String> get, Consumer<String> set) {
      this.entries.add(new BaseSettingsScreen.InputEntry(label, get, set));
   }

   protected void addMultiSelect(String label, String[] opts, Supplier<boolean[]> get, Consumer<boolean[]> set) {
      this.entries.add(new BaseSettingsScreen.MultiSelectEntry(label, opts, get, set));
   }

   protected void addColorPicker(String label, Supplier<Integer> get, Consumer<Integer> set) {
      this.entries.add(new BaseSettingsScreen.ColorEntry(label, get, set));
   }

   /** A heading that groups the rows after it. Clicking it folds those rows away (remembered per screen). */
   protected void addSection(String title) {
      this.entries.add(new BaseSettingsScreen.SectionEntry(title, this.titleStr + "/" + title));
   }

   /** Sections folded shut, as "screen title/section title" (saved with the config). */
   public static final java.util.Set<String> FOLDED = new java.util.HashSet<>();

   public static String foldedString() {
      return String.join("|", FOLDED);
   }

   public static void loadFolded(String s) {
      FOLDED.clear();
      if (s == null || s.isEmpty()) return;
      FOLDED.addAll(java.util.Arrays.asList(s.split("\\|")));
   }

   /** Shows the row added last only while cond is true (a search filter). */
   protected void shownIf(Supplier<Boolean> cond) {
      if (!this.entries.isEmpty()) this.entries.get(this.entries.size() - 1).shown = cond;
   }

   /** Points every row at the section heading above it, so folding that heading hides it. */
   private void linkSections() {
      BaseSettingsScreen.SectionEntry current = null;
      for (BaseSettingsScreen.SettingEntry<?> e : this.entries) {
         if (e instanceof BaseSettingsScreen.SectionEntry s) current = s;
         else e.section = current;
      }
   }

   /** A free-form row that a screen draws and handles itself (the theme grid of the style editor). */
   protected interface CustomRow {
      int height();

      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent);

      boolean click(double mx, double my, int x, int y, int w);
   }

   protected void addCustom(BaseSettingsScreen.CustomRow row) {
      this.entries.add(new BaseSettingsScreen.CustomEntry(row));
   }

   /** Replaces the line under the title; null keeps the module description. */
   protected String subtitleOverride() {
      return null;
   }

   /** Adds a short grey description under the label of the setting added last. */
   protected void desc(String text) {
      if (!this.entries.isEmpty()) this.entries.get(this.entries.size() - 1).desc = text;
   }

   /** Width of the settings window in its own (scaled) space. */
   public static int panelWidth(int screenWidth) {
      return Math.min(Math.max(260, windowWidth), screenWidth - 20);
   }

   /**
    * How much the whole window is scaled. The chosen size is snapped so each font pixel covers whole screen pixels
    * (at GUI scale 3: 67%, 100%, 133%), which keeps the text sharp.
    */
   public static float sizeK() {
      float k = Math.max(40, Math.min(150, size)) / 100.0F;
      int gs = guiScale();
      return gs >= 2 ? Math.max(1, Math.round(gs * k)) / (float)gs : k;
   }

   /** Narrowest the window gets when it makes room for a panel docked beside it. */
   public static final int DOCKED_MIN = 236;

   /**
    * Width of the window when a panel of at least minSide (padding included) is docked beside it: the window gives up
    * room, down to DOCKED_MIN, so the panel fits. When even that is too wide it keeps its normal width.
    */
   public static int dockedPanelWidth(int sw, int minSide) {
      int pw = panelWidth(sw);
      int room = sw - BESIDE_GAP - 20 - minSide;
      if (pw <= room) return pw;
      return room >= DOCKED_MIN ? room : pw;
   }

   /** On-screen width of the window, for screens that draw next to it (Kill Effects preview). */
   public static int panelScreenWidth(int screenWidth) {
      float k = sizeK();
      return Math.round(panelWidth(Math.round(screenWidth / k)) * k);
   }

   /** Screen size in the window's scaled space. */
   private int lw() {
      return Math.round(this.width / sizeK());
   }

   private int lh() {
      return Math.round(this.height / sizeK());
   }

   private static Click scaled(Click c) {
      float k = sizeK();
      return k == 1.0F ? c : new Click(c.x() / k, c.y() / k, c.buttonInfo());
   }

   // ---- shared drawing helpers ----

   static int alpha(int a, int rgb) {
      return Math.max(0, Math.min(255, a)) << 24 | rgb & 0xFFFFFF;
   }

   static boolean bright(int rgb) {
      return luma(rgb) > 170;
   }

   static int fg() {
      return 0xFF000000 | textColor;
   }

   static int muted() {
      return 0xFF000000 | mutedColor;
   }

   /** Secondary text: values, unselected options. */
   static int soft() {
      return 0xFF000000 | GuiStyle.blend(textColor, mutedColor, 0.45F);
   }

   /** The accent pushed toward readable against the window background. */
   static int readable(int rgb) {
      int l = luma(rgb);
      if (!lightBg() && l < 110) return GuiStyle.blend(rgb, 0xFFFFFF, 0.45F);
      if (lightBg() && l > 170) return GuiStyle.blend(rgb, 0x000000, 0.45F);
      return rgb;
   }

   /** Text or marks drawn on a solid accent fill. */
   static int onAccent(int accent) {
      return bright(accent) ? 0xFF14161D : 0xFFFFFFFF;
   }

   /** Corner radius of fields, boxes and keycaps. */
   static int cr() {
      return Math.max(0, Math.min(9, controlRadius));
   }

   /** Corner radius of buttons and pills of height h: round unless controls are square. */
   static int pr(int h) {
      return controlRadius <= 0 ? 0 : Math.min(h / 2, cr() + 3);
   }

   private static float ease(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - (float)Math.pow(1.0F - t, 3.0);
   }

   private static float easeBack(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t)) - 1.0F;
      return 1.0F + t * t * (2.7F * t + 1.7F);
   }

   static TextRenderer tr() {
      return MinecraftClient.getInstance().textRenderer;
   }

   static int guiScale() {
      return Math.max(1, (int)Math.round(MinecraftClient.getInstance().getWindow().getScaleFactor()));
   }

   static void text(DrawContext ctx, String s, int x, int y, int argb) {
      ctx.drawText(tr(), s, x, y, argb, textShadow);
   }

   static boolean hasDesc(BaseSettingsScreen.SettingEntry<?> e) {
      return e.desc != null && rowDescriptions;
   }

   /** Row label, cut to the room left of the row's control; lifted when a description sits under it. */
   static void label(DrawContext ctx, BaseSettingsScreen.SettingEntry<?> e, int x, int y, int w, int argb) {
      labelAt(ctx, e, x, hasDesc(e) ? y + 8 : y + 14, w - e.controlWidth(w) - 12, argb);
   }

   static void labelAt(DrawContext ctx, BaseSettingsScreen.SettingEntry<?> e, int x, int y, int maxW, int argb) {
      String s = ellipsis(cased(e.label), maxW);
      Text t = boldLabels ? Text.literal(s).formatted(Formatting.BOLD) : Text.literal(s);
      ctx.drawText(tr(), t, x, y, argb, textShadow);
   }

   static void chevron(DrawContext ctx, int cx, int cy, boolean up, int argb) {
      for (int i = 0; i < 4; i++) {
         int yy = up ? cy + 1 - i : cy - 2 + i;
         ctx.fill(cx - 3 + i, yy, cx + 4 - i, yy + 1, argb);
      }
   }

   /** Text cut to width with an ellipsis. */
   static String ellipsis(String s, int width) {
      if (tr().getWidth(s) <= width) return s;
      return tr().trimToWidth(s, Math.max(0, width - tr().getWidth("..."))).stripTrailing() + "...";
   }

   static void checkMark(DrawContext ctx, int bx, int by, boolean big, int argb) {
      int[][] pts = big ? new int[][]{{4, 7}, {5, 8}, {6, 9}, {7, 8}, {8, 7}, {9, 6}, {10, 5}, {11, 4}} : new int[][]{{2, 4}, {3, 5}, {4, 6}, {5, 5}, {6, 4}, {7, 3}};
      for (int[] p : pts) ctx.fill(bx + p[0], by + p[1], bx + p[0] + 1, by + p[1] + 2, argb);
   }

   /** Rounded select box with the current value and a chevron. */
   static void selectBox(DrawContext ctx, int bx, int by, int bw, String text, boolean open, boolean hov, int accent) {
      Round.rect(ctx, bx, by, bw, 18, cr(), overlay(open || hov ? 0x16 : 0x0C));
      Round.outline(ctx, bx, by, bw, 18, cr(), open ? alpha(0x90, accent) : overlay(hov ? 0x26 : 0x14));
      text(ctx, ellipsis(text, bw - 26), bx + 8, by + 5, fg());
      chevron(ctx, bx + bw - 11, by + 9, open, open ? alpha(255, readable(accent)) : muted());
   }

   /** Width of a dropdown popup: at least as wide as its box, right-aligned with it. */
   static int listWidth(int bw, int w) {
      return Math.min(w, Math.max(bw, dropdownWidth));
   }

   /** Floating option list of an open dropdown in r = {x, y, w, h}; rows of 20 from r.y + 3, scrolled up by {@code scroll}. */
   static void popupList(DrawContext ctx, int[] r, String[] opts, IntPredicate selected, boolean multi, int mx, int my, int accent, int scroll) {
      int x = r[0], w = r[2], rad = Math.min(8, cr() + 2);
      int pbg = lightBg() ? GuiStyle.blend(bgColor, 0xFFFFFF, 0.7F) : GuiStyle.blend(bgColor, textColor, 0.05F);
      ctx.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), x - 20, r[1] - 12, 0, 0, w + 40, r[3] + 32, 64, 64, 64, 64, lightBg() ? 0x60000000 : 0xC0000000);
      Round.rect(ctx, x, r[1], w, r[3], rad, 0xFF000000 | pbg);
      Round.outline(ctx, x, r[1], w, r[3], rad, overlay(0x1C));
      // Longer than the space it has: the rows scroll inside the list, with a thin bar on the right
      int full = opts.length * 20 + 6;
      boolean scrolls = full > r[3];
      boolean inList = GuiStyle.inRect(mx, my, x, r[1], w, r[3]);
      if (scrolls) {
         int trackH = r[3] - 8, thumbH = Math.max(12, trackH * r[3] / full);
         int thumbY = r[1] + 4 + (trackH - thumbH) * scroll / Math.max(1, full - r[3]);
         Round.rect(ctx, x + w - 5, thumbY, 2, thumbH, 1, overlay(0x40));
         ctx.enableScissor(x, r[1] + 2, x + w, r[1] + r[3] - 2);
      }

      for (int i = 0; i < opts.length; i++) {
         int oy = r[1] + 3 + i * 20 - scroll;
         if (oy + 20 < r[1] || oy > r[1] + r[3]) continue;
         boolean hov = inList && mx >= x && mx <= x + w && my >= oy && my < oy + 20;
         boolean sel = selected.test(i);
         if (hov) Round.rect(ctx, x + 3, oy + 1, w - 6, 18, Math.max(0, rad - 3), overlay(0x12));
         if (multi) {
            int bx = x + 8, by = oy + 5;
            if (sel) {
               Round.rect(ctx, bx, by, 10, 10, Math.min(3, cr()), alpha(255, accent));
               checkMark(ctx, bx, by, false, onAccent(accent));
            } else {
               Round.outline(ctx, bx, by, 10, 10, Math.min(3, cr()), overlay(hov ? 0x80 : 0x48));
            }
         } else if (sel) {
            Round.circle(ctx, x + 9, oy + 7, 6, alpha(255, accent));
         }
         text(ctx, ellipsis(opts[i], w - 30), x + 24, oy + 6, sel || hov ? fg() : soft());
      }

      if (scrolls) ctx.disableScissor();
   }

   /** Option index under the mouse in a popup rect (scrolled up by {@code scroll}), or -1. */
   static int popupIndex(double mx, double my, int[] r, int count, int scroll) {
      if (!GuiStyle.inRect(mx, my, r[0], r[1] + 3, r[2], Math.min(count * 20, r[3] - 6))) return -1;
      int i = (int)((my - (r[1] + 3) + scroll) / 20);
      return i >= 0 && i < count ? i : -1;
   }

   static void button(DrawContext ctx, int bx, int by, int bw, String text, boolean hov, int accent) {
      Round.rect(ctx, bx, by, bw, 18, pr(18), overlay(hov ? 0x1C : 0x0F));
      Round.outline(ctx, bx, by, bw, 18, pr(18), hov ? alpha(0xA0, accent) : overlay(0x1A));
      text(ctx, text, bx + (bw - tr().getWidth(text)) / 2, by + 5, fg());
   }

   /** Switch with a sliding knob; square corners when asked. */
   static void switchToggle(DrawContext ctx, int bx, int by, int sw, int sh, float t, int accent, boolean hovered, boolean square) {
      int r = square ? Math.min(3, cr()) : sh / 2;
      Round.rect(ctx, bx, by, sw, sh, r, 0xFF000000 | GuiStyle.blend(trackColor, accent, t));
      if (hovered && hoverEffects && t < 0.95F) Round.outline(ctx, bx, by, sw, sh, r, overlay((int)(0x30 * (1.0F - t))));
      int kd = sh - 4, kx = bx + 2 + Math.round(t * (sw - 4 - kd));
      int off = lightBg() ? knobColor : GuiStyle.blend(knobColor, mutedColor, 0.3F);
      int on = luma(accent) > 205 ? GuiStyle.blend(bgColor, 0x000000, 0.2F) : knobColor;
      int knob = 0xFF000000 | GuiStyle.blend(off, on, t);
      int kr = square ? Math.max(0, r - 1) : kd / 2;
      Round.rect(ctx, kx, by + 3, kd, kd, kr, 0x40000000);
      Round.rect(ctx, kx, by + 2, kd, kd, kr, knob);
   }

   /** Toggle control in the chosen style, its right edge at x + w. */
   static void toggle(DrawContext ctx, int x, int y, int w, boolean val, float t, int accent, boolean hovered) {
      int cw = toggleWidth(), bx = x + w - cw;
      switch (toggleStyle) {
         case 1 -> switchToggle(ctx, bx, y + 8, 36, 20, t, accent, hovered, false);
         case 2 -> switchToggle(ctx, bx, y + 10, 30, 16, t, accent, hovered, true);
         case 3 -> {
            int r = Math.min(4, cr());
            if (val) {
               Round.rect(ctx, bx, y + 10, 16, 16, r, alpha(255, accent));
               checkMark(ctx, bx, y + 10, true, onAccent(accent));
            } else {
               Round.rect(ctx, bx, y + 10, 16, 16, r, overlay(0x0C));
               Round.outline(ctx, bx, y + 10, 16, 16, r, overlay(hovered ? 0x60 : 0x40));
            }
         }
         case 4 -> {
            Round.outline(ctx, bx, y + 10, 16, 16, 8, val ? alpha(255, accent) : overlay(hovered ? 0x60 : 0x40));
            int dd = Math.round(8 * t) & ~1;
            if (dd > 0) Round.circle(ctx, bx + (16 - dd) / 2, y + 10 + (16 - dd) / 2, dd, alpha(255, accent));
         }
         case 5 -> {
            String s = val ? "ON" : "OFF";
            if (val) {
               Round.rect(ctx, bx, y + 10, 34, 16, pr(16), alpha(255, accent));
            } else {
               Round.rect(ctx, bx, y + 10, 34, 16, pr(16), overlay(0x10));
               Round.outline(ctx, bx, y + 10, 34, 16, pr(16), overlay(hovered ? 0x40 : 0x24));
            }
            text(ctx, s, bx + (34 - tr().getWidth(s)) / 2, y + 14, val ? onAccent(accent) : muted());
         }
         default -> switchToggle(ctx, bx, y + 10, 30, 16, t, accent, hovered, false);
      }
   }

   static int toggleWidth() {
      return switch (toggleStyle) {
         case 1 -> 36;
         case 3, 4 -> 16;
         case 5 -> 34;
         default -> 30;
      };
   }

   /** Row background in the chosen row style; sections draw nothing. */
   private static void drawRowBg(DrawContext ctx, BaseSettingsScreen.SettingEntry<?> e, int x, int y, int w, int h, int index, boolean last) {
      if (e.isSection()) return;
      int hv = hoverEffects ? (int)(e.hover * hoverStrength * 2.55F) : 0;
      int r = Math.min(10, cr() + 4);
      switch (rowStyle) {
         case 1 -> Round.rect(ctx, x, y + 2, w, h - 4, r, overlay(0x08 + hv));
         case 3 -> {
            if (index % 2 == 1) Round.rect(ctx, x, y + 1, w, h - 2, r, overlay(0x07));
            if (hv > 0) Round.rect(ctx, x, y + 1, w, h - 2, r, overlay(hv));
         }
         case 4 -> {
            if (hv > 0) Round.rect(ctx, x, y + 2, w, h - 4, r, overlay(hv));
            Round.outline(ctx, x, y + 2, w, h - 4, r, overlay(0x16 + hv));
         }
         default -> {
            if (hv > 0) Round.rect(ctx, x, y + 1, w, h - 2, r, overlay(hv));
         }
      }

      if (rowStyle == 0 && !last) ctx.fill(x + 10, y + h - 1, x + w - 10, y + h, overlay(pct(dividerOpacity)));
   }

   private static void drawDesc(DrawContext ctx, BaseSettingsScreen.SettingEntry<?> entry, int x, int y, int w) {
      if (!hasDesc(entry) || entry.isSlider() || entry.isSection()) return;
      // About 3/4 size, snapped so each font pixel covers whole screen pixels (2/3 at GUI scale 3)
      int gs = guiScale();
      float k = gs >= 3 ? (float)Math.floor(gs * 0.75F) / gs : 1.0F;
      String s = ellipsis(entry.desc, (int)(Math.min(w * 0.66F, w - entry.controlWidth(w) - 12) / k));
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x, y + 20);
      ctx.getMatrices().scale(k, k);
      ctx.drawText(tr(), s, 0, 0, muted(), textShadow);
      ctx.getMatrices().popMatrix();
   }

   /** Where a row's content starts: rows are padded to stay centered at any density, section headings are not. */
   private static int contentY(BaseSettingsScreen.SettingEntry<?> e, int rowTop) {
      return e.isSection() ? rowTop : rowTop + rowPad();
   }

   /** While true, MinecraftClient.setScreen hands a BaseSettingsScreen to {@link #captured} instead of opening it (used by the inline dropdown). */
   public static boolean captureActive = false;
   public static BaseSettingsScreen captured = null;

   public int inlineHeight() {
      return this.entries.stream().mapToInt(e -> e.h()).sum();
   }

   public void renderInline(DrawContext ctx, int x, int y, int w, int mx, int my) {
      int accentArgb = 0xFF000000 | accent(VoidCyanClient.getPrimaryColor());
      int ry = y;
      for (int i = 0; i < this.entries.size(); i++) {
         BaseSettingsScreen.SettingEntry<?> entry = this.entries.get(i);
         int h = entry.h();
         if (h == 0) continue;
         boolean hovered = mx >= x && mx <= x + w && my >= ry && my <= ry + h;
         entry.hover += ((hovered ? 1.0F : 0.0F) - entry.hover) * 0.3F;
         drawRowBg(ctx, entry, x + INLINE_CARD_IN, ry, w - INLINE_CARD_IN * 2, h, i, this.isLastInGroup(i));
         int cy = contentY(entry, ry);
         entry.render(ctx, x + INLINE_CONTENT_IN, cy, w - INLINE_CONTENT_IN * 2, mx, my, accentArgb, hovered);
         drawDesc(ctx, entry, x + INLINE_CONTENT_IN, cy, w - INLINE_CONTENT_IN * 2);
         ry += h;
      }

      int[] pop = this.inlinePopup(x, y, w);
      if (pop != null) this.openEntry().renderPopup(ctx, pop, mx, my, accentArgb);
   }

   public boolean clickInline(double mx, double my, int x, int y, int w) {
      BaseSettingsScreen.SettingEntry<?> open = this.openEntry();
      if (open != null) {
         int[] r = this.inlinePopup(x, y, w);
         if (GuiStyle.inRect(mx, my, r[0], r[1], r[2], r[3])) {
            open.clickPopup(mx, my, r);
            VoidCyanClient.saveConfig();
            return true;
         }

         open.close();
         int oy = contentY(open, this.rowY(open, y));
         if (my >= oy + 2 && my < oy + 34) return true;
      }

      int ry = y;
      for (int i = 0; i < this.entries.size(); i++) {
         BaseSettingsScreen.SettingEntry<?> entry = this.entries.get(i);
         if (entry.h() == 0) continue;
         if (entry.click(mx, my, x + INLINE_CONTENT_IN, contentY(entry, ry), w - INLINE_CONTENT_IN * 2)) {
            if (entry.isSlider()) this.draggingIndex = i;
            VoidCyanClient.saveConfig();
            return true;
         }

         ry += entry.h();
      }

      return false;
   }

   public boolean isDraggingInline() {
      return this.draggingIndex >= 0;
   }

   public void dragInline(double mx, int x, int w) {
      if (this.draggingIndex >= 0) this.entries.get(this.draggingIndex).drag(mx, x + INLINE_CONTENT_IN, w - INLINE_CONTENT_IN * 2);
   }

   public void releaseInline() {
      if (this.draggingIndex >= 0) {
         this.draggingIndex = -1;
         VoidCyanClient.saveConfig();
      }
   }

   public ColorPickerModal takeColorModal() {
      ColorPickerModal m = this.colorModal;
      this.colorModal = null;
      return m;
   }

   public boolean wantsKeys() {
      return this.listeningKeybind != null || this.entries.stream().anyMatch(e -> e instanceof BaseSettingsScreen.InputEntry ie && ie.hasFocus);
   }

   protected void init() {
      this.openTime = System.currentTimeMillis();
      this.scrollOffset = 0.0F;
      this.scrollTarget = 0.0F;
      this.entries.clear();
      this.buildSettings();
      this.addHudPreview();
      this.addHudAlignSetting();
      this.addHudBoxSettings();
      if (this.includeAutoToggleKeybind() && this.titleStr != null && this.titleStr.endsWith(" Settings")) {
         String moduleName = this.titleStr.substring(0, this.titleStr.length() - 9);
         this.addKeybind("Toggle Keybind", () -> VoidCyanClient.getModuleKey(moduleName), val -> VoidCyanClient.setModuleKey(moduleName, val));
      }

      this.linkSections();
   }

   /** HUD modules: a live preview of the module at the top (see HudPreview). */
   private void addHudPreview() {
      String module = this.moduleName();
      if (!HudPreview.has(module)) return;
      this.entries.add(0, new BaseSettingsScreen.CustomEntry(new BaseSettingsScreen.CustomRow() {
         @Override
         public int height() {
            return HudPreview.height(module);
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            HudPreview.render(ctx, module, x, y, w);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      }));
   }

   /** HUD modules in Edit HUD: which side stays put when the content gets wider or narrower. */
   private void addHudAlignSetting() {
      String module = this.moduleName();
      if (module == null || !com.voidcyan.client.module.HudAlign.supported(module)) return;
      this.addEnum("Alignment", com.voidcyan.client.module.HudAlign.NAMES, () -> com.voidcyan.client.module.HudAlign.get(module), v -> com.voidcyan.client.module.HudAlign.set(module, v));
      this.desc("Which side the text and icons start from. Right: it grows to the left. Auto: picks the side of the screen it is closest to.");
   }

   /** HUD modules with a background box (see HudBox): its background and border settings, at the end. */
   private void addHudBoxSettings() {
      String module = this.moduleName();
      if (module == null || !com.voidcyan.client.module.HudBox.has(module)) return;
      com.voidcyan.client.module.HudBox.Style s = com.voidcyan.client.module.HudBox.style(module);
      this.addSection("Background & Border");
      this.addBoolean("Transparent Background", () -> s.transparent, v -> s.transparent = v);
      this.desc("No panel behind it: just the text and icons, with a shadow so they stay readable.");
      this.addIntSliderFormatted("Background Transparency", 0, 100, () -> s.bgTransparency, v -> s.bgTransparency = v, v -> v + "%");
      this.shownIf(() -> !s.transparent);
      this.addColorPicker("Background Color", () -> s.bgColor, v -> s.bgColor = v & 0xFFFFFF);
      this.shownIf(() -> !s.transparent && s.bgTransparency < 100);
      this.addBoolean("Border", () -> s.border, v -> s.border = v);
      this.shownIf(() -> !s.transparent);
      this.addBoolean("Menu Style Border", () -> s.borderTheme, v -> s.borderTheme = v);
      this.shownIf(() -> !s.transparent && s.border);
      this.desc("On: the thin outline the menus use. Off: a color of your choice.");
      this.addColorPicker("Border Color", () -> s.borderColor, v -> s.borderColor = v & 0xFFFFFF);
      this.shownIf(() -> !s.transparent && s.border && !s.borderTheme);
      this.addIntSliderFormatted("Roundness", 0, com.voidcyan.client.module.HudBox.MAX_ROUNDNESS, () -> s.roundness, v -> s.roundness = v, v -> v == 0 ? "Square" : v + "px");
      this.shownIf(() -> !s.transparent);
   }

   /** Glides the list so that y (measured from the first row) ends up at the top, as far as it can scroll. */
   protected void scrollTo(float y) {
      this.scrollTarget = Math.clamp(y, 0.0F, this.maxScroll(this.frame()[3]));
   }

   /** Jumps back to the first row. */
   protected void scrollToTop() {
      this.scrollTarget = this.scrollOffset = 0.0F;
   }

   /** Rebuilds the rows in place, keeping the scroll position (the style editor uses this after a theme change). */
   protected void rebuild() {
      float keep = this.scrollTarget;
      this.entries.clear();
      this.buildSettings();
      this.addHudPreview();
      this.linkSections();
      this.scrollTarget = this.scrollOffset = Math.min(keep, this.maxScroll(this.frame()[3]));
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      int a = pct(backdropDim);
      context.fillGradient(0, 0, this.width, this.height, alpha(a * 4 / 5, backdropColor), alpha(a, backdropColor));
   }

   private String moduleName() {
      return this.titleStr != null && this.titleStr.endsWith(" Settings") ? this.titleStr.substring(0, this.titleStr.length() - 9) : null;
   }

   private BaseSettingsScreen.SettingEntry<?> openEntry() {
      for (BaseSettingsScreen.SettingEntry<?> e : this.entries) {
         if (e.open()) return e;
      }

      return null;
   }

   /** Top of a row, given where the first row starts. */
   private int rowY(BaseSettingsScreen.SettingEntry<?> target, int firstY) {
      int ry = firstY;
      for (BaseSettingsScreen.SettingEntry<?> e : this.entries) {
         if (e == target) return ry;
         ry += e.h();
      }

      return ry;
   }

   /** No divider under the last row and under the row right before a section heading. */
   private boolean isLastInGroup(int i) {
      for (int j = i + 1; j < this.entries.size(); j++) {
         if (this.entries.get(j).h() > 0) return this.entries.get(j).isSection();
      }

      return true;
   }

   private int[] inlinePopup(int x, int y, int w) {
      BaseSettingsScreen.SettingEntry<?> open = this.openEntry();
      if (open == null) return null;
      return open.popupRect(x + INLINE_CONTENT_IN, contentY(open, this.rowY(open, y)), w - INLINE_CONTENT_IN * 2, this.inlineClipTop, this.inlineClipBottom);
   }

   private int inlineClipTop = 0, inlineClipBottom = Integer.MAX_VALUE / 2;

   /** Visible area of the inline panel, so a long option list stays inside it (and scrolls) instead of being cut off. */
   public void inlineClip(int top, int bottom) {
      this.inlineClipTop = top;
      this.inlineClipBottom = bottom;
   }

   /** Mouse wheel over an open option list of the inline panel: scrolls the list. */
   public boolean scrollInlinePopup(double mx, double my, int x, int y, int w, double amount) {
      int[] r = this.inlinePopup(x, y, w);
      return r != null && GuiStyle.inRect(mx, my, r[0], r[1], r[2], r[3]) && this.openEntry().scrollPopup(amount);
   }

   /** True when the mouse is over an open option list of the inline panel (it can hang below the panel). */
   public boolean inlinePopupContains(double mx, double my, int x, int y, int w) {
      int[] r = this.inlinePopup(x, y, w);
      return r != null && GuiStyle.inRect(mx, my, r[0], r[1], r[2], r[3]);
   }

   private int totalHeight() {
      return this.entries.isEmpty() ? 40 : this.entries.stream().mapToInt(e -> e.h()).sum();
   }

   private static int headH() {
      return largeTitle ? 54 : 46;
   }

   private static int footH() {
      return footer ? 26 : 8;
   }

   /** x, y, width, height of the window (without the open animation). */
   /** An open option list may run past the window, down to the bottom of the screen. */
   private int popLimitBottom() {
      return this.lh() - 4;
   }

   private int[] frame() {
      int sw = this.lw(), sh = this.lh();
      int side = this.besideWidth(sw, sh);
      // A panel beside the window takes what it needs; the window gets the rest
      int pw = side > 0 ? Math.min(panelWidth(sw), Math.max(DOCKED_MIN, sw - BESIDE_GAP - 20 - side)) : panelWidth(sw);
      int maxH = Math.max(120, sh * Math.max(30, Math.min(100, maxHeight)) / 100);
      int ph = Math.min(Math.min(maxH, sh - 16), headH() + PAD * 2 + this.totalHeight() + footH());
      // With a panel beside it, the window and the panel sit side by side in the middle
      int px = side > 0 ? Math.max(10, (sw - pw - BESIDE_GAP - side) / 2) : position == 1 ? 20 : position == 2 ? sw - pw - 20 : (sw - pw) / 2;
      return new int[]{px, (sh - ph) / 2, pw, ph};
   }

   protected static final int BESIDE_GAP = 10;

   /** Width kept free right of the window (in its scaled space) for a panel beside it, 0 for none (the Main Menu live preview). */
   protected int besideWidth(int sw, int sh) {
      return 0;
   }

   /** Draws the panel beside the window, in the window's scaled space and under the window and its pop-ups. x is its left edge. */
   protected void renderBeside(DrawContext ctx, int x, int mx, int my, int accent) {
   }

   /** A left click in the window's scaled space; true when the panel beside the window used it. */
   protected boolean clickBeside(double mx, double my, int x) {
      return false;
   }

   /** A box drawn like the settings window itself, for panels beside it. */
   protected static void besideBox(DrawContext ctx, int x, int y, int w, int h) {
      if (shadow > 0) Round.shadow(ctx, x, y, w, h, windowRadius, 26, pct(shadow) << 24);
      Round.rect(ctx, x, y, w, h, windowRadius, bg());
      if (outline && outlineOpacity > 0) Round.outline(ctx, x, y, w, h, windowRadius, alpha(pct(outlineOpacity), outlineColor));
   }

   private float maxScroll(int ph) {
      return Math.max(0, this.totalHeight() - (ph - headH() - footH() - PAD * 2));
   }

   /** Top-left of the close button, or null when hidden. */
   private int[] closeBtn(int x, int y, int pw) {
      return closeButton ? new int[]{x + pw - 34, y + (headH() - 20) / 2} : null;
   }

   /** Top-left of the style button (opens the style editor), or null when hidden. */
   private int[] styleBtn(int x, int y, int pw) {
      if (!styleButton || this instanceof SettingsStyleScreen) return null;
      return new int[]{x + pw - (closeButton ? 58 : 34), y + (headH() - 20) / 2};
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      this.renderBackground(context, mouseX, mouseY, deltaTicks);
      int rawX = mouseX, rawY = mouseY;
      float sk = sizeK();
      context.getMatrices().pushMatrix();
      context.getMatrices().scale(sk, sk);
      mouseX = (int)Math.floor(mouseX / sk);
      mouseY = (int)Math.floor(mouseY / sk);
      this.scrollOffset = this.scrollOffset + (this.scrollTarget - this.scrollOffset) * Math.max(0.05F, Math.min(1.0F, scrollSmooth / 100.0F));
      long elapsed = (long)((System.currentTimeMillis() - this.openTime) * speed());
      float t = Math.min(1.0F, elapsed / 280.0F);
      float anim = openAnim == 5 ? 1.0F : openAnim == 4 ? easeBack(t) : ease(t);
      int[] f = this.frame();
      int x = f[0], y = f[1], pw = f[2], ph = f[3];
      float maxNow = this.maxScroll(ph);
      if (this.scrollTarget > maxNow) this.scrollTarget = maxNow;
      switch (openAnim) {
         case 0 -> y += (int)((1.0F - anim) * 18.0F);
         case 3 -> x -= (int)((1.0F - anim) * 30.0F);
         case 4 -> y -= (int)((1.0F - anim) * 30.0F);
         default -> {
         }
      }

      boolean zoom = openAnim == 2 && anim < 1.0F;
      if (zoom) {
         float k = 0.9F + 0.1F * anim;
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x + pw / 2.0F, y + ph / 2.0F);
         context.getMatrices().scale(k, k);
         context.getMatrices().translate(-(x + pw / 2.0F), -(y + ph / 2.0F));
      }

      int accent = accent(VoidCyanClient.getPrimaryColor()), accentArgb = 0xFF000000 | accent;
      TextRenderer tr = this.textRenderer;
      int hh = headH(), fh = footH();

      // Window: shadow, optional accent glow, body, outline, optional accent line
      float fadeIn = openAnim == 1 ? anim : 1.0F;
      if (this.besideWidth(this.lw(), this.lh()) > 0) this.renderBeside(context, f[0] + f[2] + BESIDE_GAP, mouseX, mouseY, accent);
      // Both only spread outward, so nothing shows through a see-through window
      if (shadow > 0) Round.shadow(context, x, y, pw, ph, windowRadius, 26, (int)(pct(shadow) * Math.min(anim, fadeIn)) << 24);
      if (accentGlow) Round.shadow(context, x, y, pw, ph, windowRadius, 34, alpha((int)(0x70 * fadeIn), accent));

      Round.rect(context, x, y, pw, ph, windowRadius, bg());
      if (outline && outlineOpacity > 0) Round.outline(context, x, y, pw, ph, windowRadius, alpha(pct(outlineOpacity), outlineColor));
      if (accentLine) {
         int in = Math.max(windowRadius, 12);
         context.fill(x + in, y, x + pw - in, y + 2, accentArgb);
      }

      // Header: optional icon, title (left or centered, normal or large), description, style and close buttons
      String name = this.moduleName() != null ? this.moduleName() : this.titleStr;
      String sub = moduleDescription ? ModuleDescriptions.of(name) : "";
      String over = this.subtitleOverride();
      if (over != null) sub = over;
      int gs = guiScale();
      float ts = largeTitle ? (gs + 1.0F) / gs : 1.0F;
      int leftX = x + 18;
      if (titleIcon) {
         int iy = y + (hh - 24) / 2, ir = Math.min(7, cr() + 2);
         Round.rect(context, x + 16, iy, 24, 24, ir, alpha(0x2A, accent));
         Round.outline(context, x + 16, iy, 24, 24, ir, alpha(0x80, accent));
         VcIcons.draw(context, VcIcons.GEAR, x + 20, iy + 4, 16, alpha(255, readable(accent)));
         leftX = x + 48;
      }

      int[] cb = this.closeBtn(x, y, pw), sb = this.styleBtn(x, y, pw);
      int rightRoom = cb == null ? 18 : sb == null ? 44 : 68;
      Text title = Text.literal(cased(name)).formatted(Formatting.BOLD);
      int titleW = (int)(tr.getWidth(title) * ts), titleH = Math.round(9 * ts);
      int blockH = sub.isEmpty() ? titleH : titleH + 4 + 9;
      int ty = y + (hh - blockH) / 2 + 1;
      int tx = titleAlign == 1 ? x + (pw - titleW) / 2 : leftX;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(tx, ty);
      context.getMatrices().scale(ts, ts);
      context.drawText(tr, title, 0, 0, fg(), textShadow);
      context.getMatrices().popMatrix();
      if (!sub.isEmpty()) {
         String s = ellipsis(sub, pw - (leftX - x) - rightRoom - 6);
         text(context, s, titleAlign == 1 ? x + (pw - tr.getWidth(s)) / 2 : leftX, ty + titleH + 4, muted());
      }

      if (sb != null) {
         boolean hov = GuiStyle.inRect(mouseX, mouseY, sb[0], sb[1], 20, 20);
         if (hov) Round.rect(context, sb[0], sb[1], 20, 20, pr(20), overlay(0x14));
         VcIcons.draw(context, VcIcons.BRUSH, sb[0] + 4, sb[1] + 4, 12, hov ? fg() : muted());
      }

      if (cb != null) {
         boolean hov = GuiStyle.inRect(mouseX, mouseY, cb[0], cb[1], 20, 20);
         if (hov) Round.rect(context, cb[0], cb[1], 20, 20, pr(20), overlay(0x14));
         context.drawText(tr, "✕", cb[0] + 10 - tr.getWidth("✕") / 2, cb[1] + 6, hov ? fg() : muted(), false);
      }

      if (headerLine) context.fill(x + 18, y + hh - 1, x + pw - 18, y + hh, overlay(pct(dividerOpacity) + 3));

      // Body: rows (with section headings) sliding in one after another
      int bodyTop = y + hh, bodyBottom = y + ph - fh;
      context.enableScissor(x + 1, bodyTop, x + pw - 1, bodyBottom);
      if (this.entries.isEmpty()) {
         String none = "No settings here.";
         text(context, none, x + (pw - tr.getWidth(none)) / 2, bodyTop + 16, muted());
      }

      BaseSettingsScreen.SettingEntry<?> open = this.openEntry();
      int firstY = bodyTop + PAD - (int)this.scrollOffset;
      int[] pop = open == null ? null : open.popupRect(x + CONTENT_IN, contentY(open, this.rowY(open, firstY)), pw - CONTENT_IN * 2, 4, this.popLimitBottom());
      int ry = firstY;
      // Slide-in order counts only the rows that are shown, and stops growing after a dozen (long lists)
      int shownIndex = -1;
      for (int i = 0; i < this.entries.size(); i++) {
         BaseSettingsScreen.SettingEntry<?> entry = this.entries.get(i);
         int h = entry.h();
         if (h > 0) shownIndex++;
         if (h > 0 && ry + h >= bodyTop && ry <= bodyBottom) {
            boolean hovered = mouseX >= x + CARD_IN && mouseX <= x + pw - CARD_IN && mouseY >= ry + 2 && mouseY < ry + h - 2
               && mouseY >= bodyTop && mouseY <= bodyBottom && (pop == null || !GuiStyle.inRect(mouseX, mouseY, pop[0], pop[1], pop[2], pop[3]));
            entry.hover += ((hovered ? 1.0F : 0.0F) - entry.hover) * Math.min(1.0F, 0.3F * speed());
            int dx = stagger ? (int)((1.0F - ease((elapsed - 40 - Math.min(shownIndex, 12) * 28) / 240.0F)) * 18.0F) : 0;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(dx, 0);
            drawRowBg(context, entry, x + CARD_IN, ry, pw - CARD_IN * 2, h, i, this.isLastInGroup(i));
            int cy = contentY(entry, ry);
            entry.render(context, x + CONTENT_IN, cy, pw - CONTENT_IN * 2, mouseX - dx, mouseY, accentArgb, hovered);
            drawDesc(context, entry, x + CONTENT_IN, cy, pw - CONTENT_IN * 2);
            context.getMatrices().popMatrix();
         }

         ry += h;
      }

      // Rows fade out at the edges of the scroll area instead of being cut off
      float max = this.maxScroll(ph);
      if (max > 0 && edgeFade) {
         int bgc = bg();
         if (this.scrollOffset > 1.0F) context.fillGradient(x + 1, bodyTop, x + pw - 1, bodyTop + 16, bgc, bgc & 0xFFFFFF);
         if (this.scrollOffset < max - 1.0F) context.fillGradient(x + 1, bodyBottom - 24, x + pw - 1, bodyBottom, bgc & 0xFFFFFF, bgc);
      }

      context.disableScissor();
      // Drawn past the window edges when it needs the room (a short window with one dropdown)
      if (pop != null) open.renderPopup(context, pop, mouseX, mouseY, accentArgb);
      if (max > 0 && scrollbar > 0) {
         int trackH = bodyBottom - bodyTop - 8;
         int visible = ph - hh - fh - PAD * 2;
         int thumbH = Math.max(16, trackH * visible / this.totalHeight());
         int thumbY = bodyTop + 4 + (int)((trackH - thumbH) * Math.min(1.0F, this.scrollOffset / max));
         if (scrollbar == 2) {
            Round.pill(context, x + pw - 8, bodyTop + 4, 4, trackH, overlay(0x10));
            Round.pill(context, x + pw - 8, thumbY, 4, thumbH, alpha(0xC0, accent));
         } else {
            Round.pill(context, x + pw - 6, thumbY, 2, thumbH, overlay(0x38));
         }
      }

      // Footer: the Esc hint
      if (footer) {
         int ky = y + ph - fh + 7;
         Round.rect(context, x + 18, ky, 24, 12, Math.min(4, cr()), overlay(0x12));
         text(context, "Esc", x + 18 + (24 - tr.getWidth("Esc")) / 2, ky + 2, soft());
         text(context, "to go back", x + 48, ky + 2, muted());
      }

      // Fade-in: the window rises out of the backdrop
      if (openAnim == 1 && anim < 1.0F) {
         Round.rect(context, x - 1, y - 1, pw + 2, ph + 2, windowRadius + 1, alpha((int)((1.0F - anim) * 255.0F), backdropColor));
      }

      if (zoom) context.getMatrices().popMatrix();
      context.getMatrices().popMatrix();
      super.render(context, rawX, rawY, deltaTicks);
      if (this.colorModal != null) {
         this.colorModal.render(context, rawX, rawY, this.width, this.height);
         if (!this.colorModal.isOpen()) this.colorModal = null;
      }
   }

   /** Dev visual test: opens the color picker as a color row would. */
   void uiTestOpenColor(String label, int rgb) {
      this.colorModal = new ColorPickerModal(this.width / 2, this.height / 2, 0xFF000000 | rgb, label, this.titleStr, argb -> {});
   }

   /** Dev visual test: jumps the list to a scroll position (clamped to the end). */
   public void uiTestScroll(float y) {
      this.scrollTarget = this.scrollOffset = Math.max(0.0F, Math.min(y, this.maxScroll(this.frame()[3])));
   }

   /** Dev visual test: opens the first option list and wheels it by {@code notches} with the mouse over it. */
   public void uiTestScrollDropdown(boolean open, double notches) {
      if (open) {
         for (BaseSettingsScreen.SettingEntry<?> e : this.entries) {
            if (e instanceof BaseSettingsScreen.DropEntry<?> d && !(e instanceof BaseSettingsScreen.EnumEntry)) {
               d.expanded = true;
               d.listScroll = -1;
               break;
            }
         }
      }

      BaseSettingsScreen.SettingEntry<?> o = this.openEntry();
      if (o == null || notches == 0) return;
      int[] f = this.frame();
      int bodyTop = f[1] + headH();
      int[] r = o.popupRect(f[0] + CONTENT_IN, contentY(o, this.rowY(o, bodyTop + PAD - (int)this.scrollOffset)), f[2] - CONTENT_IN * 2, 4, this.popLimitBottom());
      float k = sizeK();
      this.mouseScrolled((r[0] + r[2] / 2) * k, (r[1] + r[3] / 2) * k, 0, notches);
   }

   /** Dev visual test: opens the first dropdown and scrolls it to the top of the view. */
   void uiTestExpandDropdown() {
      int off = 0;
      for (BaseSettingsScreen.SettingEntry<?> e : this.entries) {
         if (e instanceof BaseSettingsScreen.EnumEntry en) {
            if (en.segments(this.frame()[2] - CONTENT_IN * 2) == null) en.expanded = true;
            break;
         }

         off += e.h();
      }

      this.scrollTarget = this.scrollOffset = Math.min(Math.max(0, off - 8), this.maxScroll(this.frame()[3]));
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.colorModal != null) return true;
      BaseSettingsScreen.SettingEntry<?> open = this.openEntry();
      if (open != null) {
         // Over a long option list: scroll the list; anywhere else closes it and scrolls the page
         float k = sizeK();
         double mx = mouseX / k, my = mouseY / k;
         int[] f = this.frame();
         int bodyTop = f[1] + headH();
         int oy = contentY(open, this.rowY(open, bodyTop + PAD - (int)this.scrollOffset));
         int[] r = open.popupRect(f[0] + CONTENT_IN, oy, f[2] - CONTENT_IN * 2, 4, this.popLimitBottom());
         if (r != null && GuiStyle.inRect(mx, my, r[0], r[1], r[2], r[3])) {
            open.scrollPopup(verticalAmount);
            return true;
         }

         open.close();
      }
      float max = this.maxScroll(this.frame()[3]);
      this.scrollTarget = Math.clamp(this.scrollTarget - (float)(verticalAmount * 22.0), 0.0F, max);
      return true;
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.colorModal != null) {
         boolean consumed = this.colorModal.mouseClicked(click);
         if (!this.colorModal.isOpen()) {
            this.colorModal = null;
            VoidCyanClient.saveConfig();
         }

         return consumed;
      }

      if (click.button() != 0) {
         return super.mouseClicked(click, doubled);
      } else {
         click = scaled(click);
         int[] f = this.frame();
         int x = f[0], y = f[1], pw = f[2], ph = f[3];
         int[] cb = this.closeBtn(x, y, pw), sb = this.styleBtn(x, y, pw);
         if (cb != null && GuiStyle.inRect(click.x(), click.y(), cb[0], cb[1], 20, 20)) {
            this.close();
            return true;
         }

         if (sb != null && GuiStyle.inRect(click.x(), click.y(), sb[0], sb[1], 20, 20)) {
            VoidCyanClient.saveConfig();
            this.client.setScreen(new SettingsStyleScreen(this));
            return true;
         }

         int bodyTop = y + headH();
         // An open option list takes the click first; any other click closes it
         BaseSettingsScreen.SettingEntry<?> open = this.openEntry();
         if (open != null) {
            int oy = contentY(open, this.rowY(open, bodyTop + PAD - (int)this.scrollOffset));
            int[] r = open.popupRect(x + CONTENT_IN, oy, pw - CONTENT_IN * 2, 4, this.popLimitBottom());
            if (GuiStyle.inRect(click.x(), click.y(), r[0], r[1], r[2], r[3])) {
               open.clickPopup(click.x(), click.y(), r);
               VoidCyanClient.saveConfig();
               return true;
            }

            open.close();
            if (click.y() >= oy + 2 && click.y() < oy + 34) return true;
         }

         if (this.besideWidth(this.lw(), this.lh()) > 0 && this.clickBeside(click.x(), click.y(), x + pw + BESIDE_GAP)) return true;

         // Safe Mode guard: settings screens of locked modules embed their own
         // enable toggle (e.g. "Indicators Enabled"). Snap it back off if a click
         // just enabled it while Safe Mode is active.
         String moduleName = this.moduleName();
         boolean safeModeGuardActive = moduleName != null && VoidCyanClient.isSafeModeBlocked(moduleName);
         boolean wasEnabled = safeModeGuardActive ? this.getModuleEnabledFlag(moduleName) : false;

         if (click.y() >= bodyTop && click.y() <= y + ph - footH()) {
            int ry = bodyTop + PAD - (int)this.scrollOffset;

            for (int i = 0; i < this.entries.size(); i++) {
               BaseSettingsScreen.SettingEntry<?> entry = this.entries.get(i);
               int h = entry.h();
               if (h > 0 && entry.click(click.x(), click.y(), x + CONTENT_IN, contentY(entry, ry), pw - CONTENT_IN * 2)) {
                  if (entry.isSlider()) {
                     this.draggingIndex = i;
                  }

                  if (safeModeGuardActive && !wasEnabled && this.getModuleEnabledFlag(moduleName)) {
                     this.setModuleEnabledFlag(moduleName, false);
                     VoidCyanClient.showSafeModeBlockedNotification(moduleName);
                     return true;
                  }

                  VoidCyanClient.saveConfig();
                  return true;
               }

               ry += h;
            }
         }

         return super.mouseClicked(click, doubled);
      }
   }

   private boolean getModuleEnabledFlag(String moduleName) {
      return switch (moduleName) {
         case "Health Indicators" -> VoidCyanClient.isHealthIndicatorsEnabled;
         case "Name Tag Items" -> VoidCyanClient.isNameTagItemsEnabled;
         case "Target HUD" -> VoidCyanClient.isTargetHudEnabled;
         default -> false;
      };
   }

   private void setModuleEnabledFlag(String moduleName, boolean value) {
      switch (moduleName) {
         case "Health Indicators" -> VoidCyanClient.isHealthIndicatorsEnabled = value;
         case "Name Tag Items" -> VoidCyanClient.isNameTagItemsEnabled = value;
         case "Target HUD" -> VoidCyanClient.isTargetHudEnabled = value;
         default -> {
         }
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.colorModal != null) {
         return this.colorModal.mouseDragged(click);
      }

      if (this.draggingIndex < 0) {
         return super.mouseDragged(click, offsetX, offsetY);
      } else {
         int[] f = this.frame();
         this.entries.get(this.draggingIndex).drag(click.x() / sizeK(), f[0] + CONTENT_IN, f[2] - CONTENT_IN * 2);
         return true;
      }
   }

   public boolean mouseReleased(Click click) {
      if (this.colorModal != null) {
         this.colorModal.mouseReleased();
         if (!this.colorModal.isOpen()) {
            this.colorModal = null;
            VoidCyanClient.saveConfig();
         }

         return true;
      }

      if (SettingsStyle.pendingSize >= 0) {
         size = SettingsStyle.pendingSize;
         SettingsStyle.pendingSize = -1;
      }

      if (this.draggingIndex >= 0) {
         this.draggingIndex = -1;
         VoidCyanClient.saveConfig();
         return true;
      } else {
         return super.mouseReleased(click);
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (this.colorModal != null) {
         boolean consumed = this.colorModal.keyPressed(input);
         if (!consumed && input.key() == 256) {
            this.colorModal = null;
            return true;
         }

         if (!this.colorModal.isOpen()) {
            this.colorModal = null;
            VoidCyanClient.saveConfig();
         }

         return consumed;
      }

      for (int i = 0; i < this.entries.size(); i++) {
         if (this.entries.get(i) instanceof BaseSettingsScreen.InputEntry) {
            BaseSettingsScreen.InputEntry entry = (BaseSettingsScreen.InputEntry)this.entries.get(i);
            if (entry.hasFocus) {
               int key = input.key();
               if (key == 259) {
                  String val = entry.get.get();
                  if (!val.isEmpty()) {
                     entry.set.accept(val.substring(0, val.length() - 1));
                     VoidCyanClient.saveConfig();
                  }

                  return true;
               }

               if (key == 256) {
                  entry.hasFocus = false;
                  return true;
               }

               if (key == 32) {
                  String val = entry.get.get();
                  entry.set.accept(val + " ");
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key >= 65 && key <= 90) {
                  char chr = (char)(97 + (key - 65));
                  long window = this.client.getWindow().getHandle();
                  boolean shift = GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
                  if (shift) {
                     chr = Character.toUpperCase(chr);
                  }

                  String val = entry.get.get();
                  entry.set.accept(val + chr);
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key >= 48 && key <= 57) {
                  long window = this.client.getWindow().getHandle();
                  boolean shift = GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
                  char chr;
                  if (shift) {
                     char[] symbols = new char[]{')', '!', '@', '#', '$', '%', '^', '&', '*', '('};
                     chr = symbols[key - 48];
                  } else {
                     chr = (char)(48 + (key - 48));
                  }

                  String val = entry.get.get();
                  entry.set.accept(val + chr);
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 61) {
                  String val = entry.get.get();
                  entry.set.accept(val + "=");
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 46) {
                  String val = entry.get.get();
                  entry.set.accept(val + ".");
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 44) {
                  String val = entry.get.get();
                  entry.set.accept(val + ",");
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 45) {
                  long window = this.client.getWindow().getHandle();
                  boolean shift = GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
                  String val = entry.get.get();
                  entry.set.accept(val + (shift ? "_" : "-"));
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 59) {
                  long window = this.client.getWindow().getHandle();
                  boolean shift = GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
                  String val = entry.get.get();
                  entry.set.accept(val + (shift ? ":" : ";"));
                  VoidCyanClient.saveConfig();
                  return true;
               }

               if (key == 47) {
                  long window = this.client.getWindow().getHandle();
                  boolean shift = GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
                  String val = entry.get.get();
                  entry.set.accept(val + (shift ? "?" : "/"));
                  VoidCyanClient.saveConfig();
                  return true;
               }
            }
         }
      }

      if (this.listeningKeybind != null && this.listeningKeybind instanceof BaseSettingsScreen.KeybindEntry) {
         int keyx = input.key();
         if (keyx == 256) {
            ((BaseSettingsScreen.KeybindEntry)this.listeningKeybind).set.accept(-1);
         } else {
            ((BaseSettingsScreen.KeybindEntry)this.listeningKeybind).set.accept(keyx);
         }

         this.listeningKeybind = null;
         VoidCyanClient.saveConfig();
         return true;
      } else if (input.key() == 256) {
         this.close();
         return true;
      } else {
         return super.keyPressed(input);
      }
   }



   public boolean charTyped(CharInput input) {
      return this.colorModal != null && this.colorModal.charTyped(input);
   }

   public void close() {
      VoidCyanClient.saveConfig();
      if (this.client != null) {
         this.client.setScreen(this.parent);
      }
   }

   private class ColorEntry extends BaseSettingsScreen.SettingEntry<Integer> {
      ColorEntry(String l, Supplier<Integer> g, Consumer<Integer> s) {
         super(l, g, s);
      }

      @Override
      int controlWidth(int w) {
         return showHex ? 86 : 34;
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         label(ctx, this, x, y, w, fg());
         int rgb = this.get.get() & 0xFFFFFF;
         int bx = x + w - 34, by = y + 10;
         boolean hov = GuiStyle.inRect(mx, my, x + w - this.controlWidth(w), by, this.controlWidth(w), 16);
         if (showHex) {
            String hex = String.format("#%06X", rgb);
            text(ctx, hex, bx - 6 - tr().getWidth(hex), y + 14, hov ? soft() : muted());
         }

         int r = Math.min(8, cr() + 2);
         Round.rect(ctx, bx, by, 34, 16, r, 0xFF000000 | rgb);
         Round.outline(ctx, bx, by, 34, 16, r, hov ? overlay(0x90) : overlay(0x26));
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         if (GuiStyle.inRect(mx, my, x + w - this.controlWidth(w), y + 10, this.controlWidth(w), 16)) {
            BaseSettingsScreen.this.colorModal = new ColorPickerModal(
               BaseSettingsScreen.this.width / 2, BaseSettingsScreen.this.height / 2,
               0xFF000000 | this.get.get() & 16777215, this.label, BaseSettingsScreen.this.titleStr,
               argb -> this.set.accept(argb & 16777215)
            );
            return true;
         }

         return false;
      }
   }

   private static class ActionEntry extends BaseSettingsScreen.SettingEntry<Void> {
      private final String btnText;
      private final Runnable action;

      ActionEntry(String label, String btnText, Runnable action) {
         super(label, null, null);
         this.btnText = btnText;
         this.action = action;
      }

      private int bw() {
         return Math.min(120, tr().getWidth(this.btnText) + 24);
      }

      @Override
      int controlWidth(int w) {
         return this.bw();
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         label(ctx, this, x, y, w, fg());
         int bw = this.bw(), bx = x + w - bw, by = y + 9;
         button(ctx, bx, by, bw, this.btnText, GuiStyle.inRect(mx, my, bx, by, bw, 18), cy & 0xFFFFFF);
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         int bw = this.bw(), bx = x + w - bw, by = y + 9;
         if (GuiStyle.inRect(mx, my, bx, by, bw, 18)) {
            if (this.action != null) {
               this.action.run();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private static class BoolEntry extends BaseSettingsScreen.SettingEntry<Boolean> {
      private float t = -1.0F;

      BoolEntry(String l, Supplier<Boolean> g, Consumer<Boolean> s) {
         super(l, g, s);
      }

      @Override
      int controlWidth(int w) {
         return toggleWidth();
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         boolean val = this.get.get();
         if (this.t < 0.0F) this.t = val ? 1.0F : 0.0F;
         this.t += ((val ? 1.0F : 0.0F) - this.t) * Math.min(1.0F, 0.28F * speed());
         label(ctx, this, x, y, w, fg());
         toggle(ctx, x, y, w, val, this.t, cy & 0xFFFFFF, hovered);
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         boolean hit = rowClickToggles
            ? mx >= x - 10 && mx <= x + w + 10 && my >= y + 2 && my < y + 34
            : GuiStyle.inRect(mx, my, x + w - toggleWidth() - 2, y + 6, toggleWidth() + 4, 24);
         if (hit) {
            this.set.accept(!this.get.get());
            return true;
         } else {
            return false;
         }
      }
   }

   /** Row with a select box that opens a floating option list over the rows below. */
   private abstract static class DropEntry<T> extends BaseSettingsScreen.SettingEntry<T> {
      boolean expanded = false;
      /** How far the option list is scrolled (px); -1 = not set yet, start with the chosen option in view. */
      int listScroll = -1;
      int maxListScroll = 0;

      DropEntry(String l, Supplier<T> g, Consumer<T> s) {
         super(l, g, s);
      }

      abstract String[] options();

      abstract String current();

      abstract boolean isSelected(String[] opts, int i);

      abstract void choose(String[] opts, int i);

      boolean multi() {
         return false;
      }

      int boxWidth() {
         return Math.max(80, Math.min(150, tr().getWidth(this.current()) + 30));
      }

      @Override
      int controlWidth(int w) {
         return this.boxWidth();
      }

      @Override
      boolean open() {
         return this.expanded;
      }

      @Override
      void close() {
         this.expanded = false;
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         label(ctx, this, x, y, w, fg());
         int bw = this.boxWidth();
         selectBox(ctx, x + w - bw, y + 9, bw, this.current(), this.expanded, hovered, cy & 0xFFFFFF);
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         if (my >= y + 2 && my < y + 34 && mx >= x - 10 && mx <= x + w + 10) {
            this.expanded = !this.expanded;
            this.listScroll = -1;
            return true;
         }

         return false;
      }

      @Override
      int[] popupRect(int x, int y, int w, int limitTop, int limitBottom) {
         String[] opts = this.options();
         int lw = listWidth(this.boxWidth(), w), full = opts.length * 20 + 6, lh = full;
         int top = y + 30, below = limitBottom - top, above = y + 7 - limitTop;
         if (full > below) {
            if (full <= above) {
               // Open upward when the list would run past the bottom and fits above
               top = y + 7 - full;
            } else if (above > below + 40) {
               // Fits neither way: use the bigger side and scroll the list
               lh = Math.max(66, above);
               top = y + 7 - lh;
            } else {
               lh = Math.max(66, below);
            }
         }

         lh = Math.min(lh, full);
         this.maxListScroll = full - lh;
         if (this.listScroll < 0) {
            int sel = 0;
            for (int i = 0; i < opts.length; i++) {
               if (this.isSelected(opts, i)) {
                  sel = i;
                  break;
               }
            }

            this.listScroll = sel * 20 + 10 - lh / 2;
         }

         this.listScroll = Math.clamp(this.listScroll, 0, this.maxListScroll);
         return new int[]{x + w - lw, top, lw, lh};
      }

      @Override
      boolean scrollPopup(double amount) {
         this.listScroll = Math.clamp(this.listScroll - (int)Math.round(amount * 20.0), 0, Math.max(0, this.maxListScroll));
         return true;
      }

      @Override
      void renderPopup(DrawContext ctx, int[] r, int mx, int my, int cy) {
         String[] opts = this.options();
         popupList(ctx, r, opts, i -> this.isSelected(opts, i), this.multi(), mx, my, cy & 0xFFFFFF, this.listScroll);
      }

      @Override
      boolean clickPopup(double mx, double my, int[] r) {
         String[] opts = this.options();
         int i = popupIndex(mx, my, r, opts.length, this.listScroll);
         if (i < 0) return false;
         this.choose(opts, i);
         if (!this.multi()) this.expanded = false;
         return true;
      }
   }

   private static class EnumEntry extends BaseSettingsScreen.DropEntry<Integer> {
      final String[] opts;
      /** Animated position of the segment highlight, in option indices. */
      private float sel = -1.0F;

      EnumEntry(String l, String[] opts, Supplier<Integer> g, Consumer<Integer> s) {
         super(l, g, s);
         this.opts = opts;
      }

      @Override
      String[] options() {
         return this.opts;
      }

      @Override
      String current() {
         int val = this.get.get();
         return val >= 0 && val < this.opts.length ? this.opts[val] : "?";
      }

      @Override
      boolean isSelected(String[] opts, int i) {
         return i == this.get.get();
      }

      @Override
      void choose(String[] opts, int i) {
         this.set.accept(i);
      }

      @Override
      int boxWidth() {
         return Math.max(80, Math.min(130, tr().getWidth(this.current()) + 30));
      }

      /** Segment widths when the options fit beside the label as a segmented pill, else null. */
      int[] segments(int w) {
         if (this.opts.length < 2 || this.opts.length > segmentMax) return null;
         int[] sw = new int[this.opts.length];
         int total = 4;
         for (int i = 0; i < sw.length; i++) {
            sw[i] = tr().getWidth(this.opts[i]) + 18;
            total += sw[i];
         }

         return total <= Math.min(w - tr().getWidth(cased(this.label)) - 24, (int)(w * 0.62F)) ? sw : null;
      }

      private static int sum(int[] a, int n) {
         int t = 0;
         for (int i = 0; i < n; i++) t += a[i];
         return t;
      }

      @Override
      int controlWidth(int w) {
         int[] sw = this.segments(w);
         return sw != null ? sum(sw, sw.length) + 4 : super.controlWidth(w);
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         int[] sw = this.segments(w);
         if (sw == null) {
            super.render(ctx, x, y, w, mx, my, cy, hovered);
            return;
         }

         label(ctx, this, x, y, w, fg());
         int accent = cy & 0xFFFFFF;
         int total = sum(sw, sw.length) + 4, bx = x + w - total, by = y + 9;
         Round.rect(ctx, bx, by, total, 18, pr(18), overlay(0x0C));
         Round.outline(ctx, bx, by, total, 18, pr(18), overlay(0x14));
         int target = Math.max(0, Math.min(this.opts.length - 1, this.get.get()));
         if (this.sel < 0.0F) this.sel = target;
         this.sel += (target - this.sel) * Math.min(1.0F, 0.3F * speed());
         int i0 = (int)Math.floor(this.sel), i1 = Math.min(this.opts.length - 1, i0 + 1);
         float f = this.sel - i0;
         float hx = bx + 2 + sum(sw, i0) + (sum(sw, i1) - sum(sw, i0)) * f;
         float hw = sw[i0] + (sw[i1] - sw[i0]) * f;
         Round.rect(ctx, Math.round(hx), by + 2, Math.round(hw), 14, pr(14), alpha(255, accent));
         for (int i = 0; i < this.opts.length; i++) {
            int sx = bx + 2 + sum(sw, i);
            boolean hov = GuiStyle.inRect(mx, my, sx, by, sw[i], 18);
            int col = i == target ? onAccent(accent) : hov ? fg() : soft();
            text(ctx, this.opts[i], sx + (sw[i] - tr().getWidth(this.opts[i])) / 2, by + 5, col);
         }
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         int[] sw = this.segments(w);
         if (sw == null) return super.click(mx, my, x, y, w);
         int bx = x + w - sum(sw, sw.length) - 4, by = y + 9;
         for (int i = 0; i < sw.length; i++) {
            if (GuiStyle.inRect(mx, my, bx + 2 + sum(sw, i), by, sw[i], 18)) {
               this.set.accept(i);
               return true;
            }
         }

         return false;
      }
   }

   private static class StringDropdownEntry extends BaseSettingsScreen.DropEntry<String> {
      final Supplier<String[]> optsSupplier;

      StringDropdownEntry(String l, Supplier<String[]> optsSupplier, Supplier<String> g, Consumer<String> s) {
         super(l, g, s);
         this.optsSupplier = optsSupplier;
      }

      @Override
      String[] options() {
         String[] opts = this.optsSupplier.get();
         return opts != null ? opts : new String[0];
      }

      @Override
      String current() {
         String cur = this.get.get();
         return cur == null || cur.isEmpty() ? "Default Beep" : cur;
      }

      @Override
      boolean isSelected(String[] opts, int i) {
         return opts[i].equals(this.current());
      }

      @Override
      void choose(String[] opts, int i) {
         this.set.accept(opts[i]);
      }

      @Override
      int boxWidth() {
         return Math.max(90, Math.min(180, tr().getWidth(this.current()) + 30));
      }
   }

   /** Full-width slider under the label, value on the right. */
   private abstract static class SliderEntry<T> extends BaseSettingsScreen.SettingEntry<T> {
      SliderEntry(String l, Supplier<T> g, Consumer<T> s) {
         super(l, g, s);
      }

      abstract float ratio();

      abstract String value();

      abstract void setRatio(float p);

      boolean active() {
         return true;
      }

      @Override
      int controlWidth(int w) {
         return valueStyle == 3 ? 0 : tr().getWidth(this.value()) + (valueStyle == 1 ? 12 : 0);
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         int accent = cy & 0xFFFFFF;
         int a = this.active() ? 255 : 90;
         float p = Math.max(0.0F, Math.min(1.0F, this.ratio()));
         labelAt(ctx, this, x, y + 7, w - this.controlWidth(w) - 10, alpha(a, textColor));
         String v = this.value();
         int vw = tr().getWidth(v);
         switch (valueStyle) {
            case 1 -> {
               Round.rect(ctx, x + w - vw - 12, y + 4, vw + 12, 14, pr(14), overlay(a * 0x16 / 255));
               text(ctx, v, x + w - vw - 6, y + 7, alpha(a, textColor));
            }
            case 2 -> text(ctx, v, x + w - vw, y + 7, alpha(a, readable(accent)));
            case 3 -> {
            }
            default -> text(ctx, v, x + w - vw, y + 7, alpha(a, soft()));
         }

         int ty = y + 25;
         int th = switch (sliderStyle) {
            case 1 -> 8;
            case 2 -> 12;
            case 3 -> 2;
            default -> 4;
         };
         int top = ty + 2 - th / 2;
         int rad = sliderStyle == 2 ? Math.min(th / 2, cr()) : th / 2;
         int fw = Math.round(p * w);
         Round.rect(ctx, x, top, w, th, rad, alpha(a, trackColor));
         if (sliderStyle == 4) {
            for (int k = 1; k < 10; k++) {
               int sx = x + w * k / 10;
               ctx.fill(sx, top - 2, sx + 1, top + th + 2, overlay(a * 0x30 / 255));
            }
         }

         if (fw > 0) Round.rect(ctx, x, top, Math.max(fw, Math.min(th, w)), th, rad, alpha(a, accent));
         if (sliderStyle == 2) return;
         int kd = sliderStyle == 1 ? 14 : sliderStyle == 3 ? 8 : 10;
         int hx = x + fw, mid = top + th / 2;
         boolean hot = hovered && hoverEffects && this.active() && my >= ty - 8 && my <= ty + 10;
         if (hot) Round.circle(ctx, hx - (kd + 6) / 2, mid - (kd + 6) / 2, kd + 6, alpha(0x30, accent));
         int knob = alpha(a, knobColor), sh = alpha(a * 0x50 / 255, 0x000000);
         switch (knobStyle) {
            case 1 -> {
               int r = Math.min(3, cr());
               Round.rect(ctx, hx - kd / 2, mid - kd / 2 + 1, kd, kd, r, sh);
               Round.rect(ctx, hx - kd / 2, mid - kd / 2, kd, kd, r, knob);
            }
            case 2 -> {
               Round.circle(ctx, hx - kd / 2, mid - kd / 2 + 1, kd, sh);
               Round.circle(ctx, hx - kd / 2, mid - kd / 2, kd, alpha(a, accent));
               Round.circle(ctx, hx - kd / 2 + 2, mid - kd / 2 + 2, kd - 4, knob);
            }
            case 3 -> {
               Round.rect(ctx, hx - 3, mid - kd / 2 - 1, 6, kd + 4, 3, sh);
               Round.rect(ctx, hx - 3, mid - kd / 2 - 2, 6, kd + 4, 3, knob);
            }
            default -> {
               Round.circle(ctx, hx - kd / 2, mid - kd / 2 + 1, kd, sh);
               Round.circle(ctx, hx - kd / 2, mid - kd / 2, kd, knob);
            }
         }
      }

      @Override
      boolean isSlider() {
         return true;
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         if (!this.active()) return false;
         int ty = y + 25;
         if (my >= ty - 8 && my <= ty + 10 && mx >= x - 6 && mx <= x + w + 6) {
            this.drag(mx, x, w);
            return true;
         } else {
            return false;
         }
      }

      @Override
      void drag(double mx, int x, int w) {
         this.setRatio((float)Math.clamp((mx - x) / w, 0.0, 1.0));
      }
   }

   private static class FloatEntry extends BaseSettingsScreen.SliderEntry<Float> {
      final float min;
      final float max;

      FloatEntry(String l, float min, float max, Supplier<Float> g, Consumer<Float> s) {
         super(l, g, s);
         this.min = min;
         this.max = max;
      }

      @Override
      float ratio() {
         return (this.get.get() - this.min) / (this.max - this.min);
      }

      @Override
      String value() {
         return String.format("%.2f", this.get.get());
      }

      @Override
      void setRatio(float p) {
         this.set.accept(this.min + p * (this.max - this.min));
      }
   }

   private static class IntEntry extends BaseSettingsScreen.SliderEntry<Integer> {
      final int min;
      final int max;
      final Supplier<Boolean> enabledCondition;
      java.util.function.IntFunction<String> format;

      IntEntry(String l, int min, int max, Supplier<Integer> g, Consumer<Integer> s) {
         this(l, min, max, g, s, null);
      }

      IntEntry(String l, int min, int max, Supplier<Integer> g, Consumer<Integer> s, Supplier<Boolean> enabledCondition) {
         super(l, g, s);
         this.min = min;
         this.max = max;
         this.enabledCondition = enabledCondition;
      }

      @Override
      boolean active() {
         return this.enabledCondition == null || this.enabledCondition.get();
      }

      @Override
      float ratio() {
         return (float)(this.get.get() - this.min) / (this.max - this.min);
      }

      @Override
      String value() {
         return this.format != null ? this.format.apply(this.get.get()) : String.valueOf(this.get.get());
      }

      @Override
      void setRatio(float p) {
         this.set.accept(this.min + Math.round(p * (this.max - this.min)));
      }
   }

   private static class InputEntry extends BaseSettingsScreen.SettingEntry<String> {
      private boolean hasFocus = false;
      private long lastCursorBlink = 0L;
      private boolean cursorVisible = true;

      InputEntry(String l, Supplier<String> g, Consumer<String> s) {
         super(l, g, s);
      }

      /** Field x: right of the label, between a third and half of the row. */
      private int fieldX(int x, int w) {
         return x + Math.max(w / 3, Math.min(w / 2, tr().getWidth(cased(this.label)) + 14));
      }

      @Override
      int controlWidth(int w) {
         return w - (this.fieldX(0, w));
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         String val = this.get.get();
         int accent = cy & 0xFFFFFF;
         int fx = this.fieldX(x, w), fw = x + w - fx, by = y + 9;
         label(ctx, this, x, y, w, fg());
         boolean hov = GuiStyle.inRect(mx, my, fx, by, fw, 18);
         Round.rect(ctx, fx, by, fw, 18, cr(), overlay(this.hasFocus ? 0x08 : hov ? 0x16 : 0x0C));
         Round.outline(ctx, fx, by, fw, 18, cr(), this.hasFocus ? alpha(0xC0, accent) : overlay(hov ? 0x26 : 0x14));
         int textX = fx + 7, textY = by + 5, maxWidth = fw - 14;
         if (val.isEmpty() && !this.hasFocus) {
            text(ctx, "Click to type", textX, textY, muted());
            return;
         }

         String visibleText = val;
         if (tr().getWidth(val) > maxWidth) {
            while (tr().getWidth(visibleText) > maxWidth - 14 && visibleText.length() > 0) {
               visibleText = visibleText.substring(1);
            }

            visibleText = "..." + visibleText;
         }

         text(ctx, visibleText, textX, textY, fg());
         if (this.hasFocus) {
            long now = System.currentTimeMillis();
            if (now - this.lastCursorBlink > 500L) {
               this.cursorVisible = !this.cursorVisible;
               this.lastCursorBlink = now;
            }

            if (this.cursorVisible) {
               int cursorX = textX + tr().getWidth(visibleText) + 1;
               ctx.fill(cursorX, textY - 1, cursorX + 1, textY + 9, alpha(255, readable(accent)));
            }
         }
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         int fx = this.fieldX(x, w), by = y + 9;
         if (GuiStyle.inRect(mx, my, fx, by, x + w - fx, 18)) {
            this.hasFocus = true;
            return true;
         } else {
            this.hasFocus = false;
            return false;
         }
      }

      @Override
      boolean isSlider() {
         return false;
      }
   }

   private class KeybindEntry extends BaseSettingsScreen.SettingEntry<Integer> {
      KeybindEntry(String l, Supplier<Integer> g, Consumer<Integer> s) {
         super(l, g, s);
      }

      private boolean listening() {
         return BaseSettingsScreen.this.listeningKeybind == this;
      }

      private String shown() {
         return this.listening() ? "Press a key..." : com.voidcyan.client.module.KeyNames.name(this.get.get(), "None");
      }

      private int bw() {
         return Math.max(44, Math.min(110, tr().getWidth(this.shown()) + 20));
      }

      @Override
      int controlWidth(int w) {
         return this.bw();
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         int accent = cy & 0xFFFFFF;
         label(ctx, this, x, y, w, fg());
         String keyName = this.shown();
         int bw = this.bw(), bx = x + w - bw, by = y + 9;
         boolean hov = GuiStyle.inRect(mx, my, bx, by, bw, 18);
         if (this.listening()) {
            float pulse = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 160.0);
            Round.rect(ctx, bx, by, bw, 18, cr(), alpha(0x30 + (int)(0x20 * pulse), accent));
            Round.outline(ctx, bx, by, bw, 18, cr(), alpha(0x80 + (int)(0x7F * pulse), accent));
         } else {
            Round.rect(ctx, bx, by, bw, 18, cr(), overlay(hov ? 0x16 : 0x0C));
            Round.outline(ctx, bx, by, bw, 18, cr(), overlay(hov ? 0x26 : 0x14));
         }

         int col = this.listening() ? alpha(255, readable(accent)) : com.voidcyan.client.module.KeyNames.unbound(this.get.get()) ? muted() : fg();
         text(ctx, keyName, bx + (bw - tr().getWidth(keyName)) / 2, by + 5, col);
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         int bw = this.bw(), bx = x + w - bw, by = y + 9;
         if (GuiStyle.inRect(mx, my, bx, by, bw, 18)) {
            if (this.listening()) {
               BaseSettingsScreen.this.listeningKeybind = null;
            } else {
               BaseSettingsScreen.this.listeningKeybind = this;
            }

            return true;
         } else {
            return false;
         }
      }

   }

   private static class MultiSelectEntry extends BaseSettingsScreen.DropEntry<boolean[]> {
      final String[] opts;

      MultiSelectEntry(String l, String[] opts, Supplier<boolean[]> g, Consumer<boolean[]> s) {
         super(l, g, s);
         this.opts = opts;
      }

      @Override
      String[] options() {
         return this.opts;
      }

      @Override
      String current() {
         int count = 0;
         for (boolean b : this.get.get()) {
            if (b) count++;
         }

         return count + " selected";
      }

      @Override
      boolean isSelected(String[] opts, int i) {
         boolean[] val = this.get.get();
         return i < val.length && val[i];
      }

      @Override
      void choose(String[] opts, int i) {
         boolean[] val = (boolean[])this.get.get().clone();
         if (i < val.length) {
            val[i] = !val[i];
            this.set.accept(val);
         }
      }

      @Override
      boolean multi() {
         return true;
      }

      @Override
      int boxWidth() {
         return Math.max(80, Math.min(130, tr().getWidth(this.current()) + 30));
      }
   }

   /** Small heading over a group of rows, with a hairline running to the right edge. */
   private static class SectionEntry extends BaseSettingsScreen.SettingEntry<Void> {
      private final String key;
      /** Chevron turn: 0 folded, 1 open (eases toward the state). */
      private float turn = -1.0F;

      SectionEntry(String title, String key) {
         super(title, null, null);
         this.key = key;
      }

      boolean folded() {
         return FOLDED.contains(this.key);
      }

      @Override
      int entryHeight() {
         return 26;
      }

      @Override
      boolean isSection() {
         return true;
      }

      @Override
      int controlWidth(int w) {
         return 0;
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         String t = this.label.toUpperCase();
         int ty = y + 12;
         boolean hov = GuiStyle.inRect(mx, my, x - 4, y + 4, w + 8, 20);
         float goal = this.folded() ? 0.0F : 1.0F;
         this.turn = this.turn < 0.0F ? goal : this.turn + (goal - this.turn) * Math.min(1.0F, 0.35F * speed());
         Round.circle(ctx, x, ty + 2, 4, alpha(255, cy & 0xFFFFFF));
         text(ctx, t, x + 8, ty, hov ? fg() : muted());
         int lx = x + 8 + tr().getWidth(t) + 8;
         if (lx < x + w - 16) ctx.fill(lx, ty + 4, x + w - 16, ty + 5, overlay(pct(dividerOpacity) + 3));
         chevron(ctx, x + w - 6, ty + 4, this.turn, hov ? fg() : muted());
      }

      /** Small chevron centered at cx, cy: pointing right when folded (k = 0), down when open (k = 1). */
      private static void chevron(DrawContext ctx, int cx, int cy, float k, int argb) {
         double a = Math.toRadians(90.0 * k);
         double cos = Math.cos(a), sin = Math.sin(a);
         for (int i = -3; i <= 3; i++) {
            // A ">" shape: points (|i| - 1.5, i) rotated by a
            double px = (1.5 - Math.abs(i)) * 0.9, py = i;
            int rx = (int)Math.round(cx + px * cos - py * sin), ry = (int)Math.round(cy + px * sin + py * cos);
            ctx.fill(rx, ry, rx + 1, ry + 1, argb);
         }
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         if (!GuiStyle.inRect(mx, my, x - 4, y + 4, w + 8, 20)) return false;
         if (!FOLDED.remove(this.key)) FOLDED.add(this.key);
         return true;
      }
   }

   /** Row drawn by the screen itself: no background, divider or padding. */
   private static class CustomEntry extends BaseSettingsScreen.SettingEntry<Void> {
      private final BaseSettingsScreen.CustomRow row;

      CustomEntry(BaseSettingsScreen.CustomRow row) {
         super("", null, null);
         this.row = row;
      }

      @Override
      int entryHeight() {
         return this.row.height();
      }

      @Override
      boolean isSection() {
         return true;
      }

      @Override
      int controlWidth(int w) {
         return 0;
      }

      @Override
      void render(DrawContext ctx, int x, int y, int w, int mx, int my, int cy, boolean hovered) {
         this.row.render(ctx, x, y, w, mx, my, cy);
      }

      @Override
      boolean click(double mx, double my, int x, int y, int w) {
         return this.row.click(mx, my, x, y, w);
      }
   }

   private abstract static class SettingEntry<T> {
      final String label;
      String desc;
      Supplier<T> get;
      Consumer<T> set;
      /** Smoothed 0..1 hover amount for the row background. */
      float hover;
      /** The heading this row sits under (folding it hides the row), and an optional filter. */
      BaseSettingsScreen.SectionEntry section;
      Supplier<Boolean> shown;

      /** Height in the list: 0 while folded away under a closed heading or filtered out. */
      int h() {
         if (this.shown != null && !this.shown.get()) return 0;
         if (this.section != null && this.section.folded()) return 0;
         return this.entryHeight();
      }

      SettingEntry(String label, Supplier<T> get, Consumer<T> set) {
         this.label = label;
         this.get = get;
         this.set = set;
      }

      abstract void render(DrawContext var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8);

      abstract boolean click(double var1, double var3, int var5, int var6, int var7);

      int entryHeight() {
         return rowHeight();
      }

      boolean isSection() {
         return false;
      }

      /** True while this row's option list is open. */
      boolean open() {
         return false;
      }

      void close() {
      }

      /** Popup rect {x, y, w, h} of an open option list for a row drawn at x, y, w; null when the row has none. */
      int[] popupRect(int x, int y, int w, int limitTop, int limitBottom) {
         return null;
      }

      void renderPopup(DrawContext ctx, int[] r, int mx, int my, int cy) {
      }

      boolean clickPopup(double mx, double my, int[] r) {
         return false;
      }

      /** Mouse wheel over the open option list; true when it was used. */
      boolean scrollPopup(double amount) {
         return false;
      }

      /** Width taken by the control on the right, so the label and description never run under it. */
      int controlWidth(int w) {
         return (int)(w * 0.3F);
      }

      void drag(double mx, int x, int w) {
      }

      boolean isSlider() {
         return false;
      }
   }
}
