package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.ClientFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * The GUI Customizer panel: pick a part of the main GUI and change its material, shape and size (the same options as Settings),
 * colors, font and text. Drawn by the
 * customizer screen (beside a live copy of the GUI) and by the GUI itself (slides in on the right after a right-click).
 * Coordinates are the host's; the host passes clicks, drags and scrolls on.
 */
public final class GuiCustomizerPanel {
   public interface Host {
      void openPicker(ColorPickerModal picker);

      /** Save & Close and the X. */
      void closeCustomizer();

      void openFullEditor();
   }

   public static final int W = 214;
   private static final String[] TABS = {"Parts", "Fonts", "Presets", "Editor"};
   private static final int BG = 0xF60D0E14, CARD = 0xFF15161E, EDGE = 0x1CFFFFFF, FG = 0xFFF1F2F6, MUTED = 0xFF8B90A0;

   private final Host host;
   public int part;
   public int tab;
   private float scroll;
   private float targetScroll;
   private int contentH;
   private int x, y, w, h, bodyTop, bodyBottom;
   private final List<Zone> zones = new ArrayList<>();
   private Zone dragging;
   /** Zones made now are in the scrolling body and only count where it shows them. */
   private boolean clip;

   private record Zone(int x, int y, int w, int h, Runnable left, Runnable right, DoubleConsumer drag) {
      boolean in(double mx, double my) {
         return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
      }
   }

   public GuiCustomizerPanel(Host host, int part) {
      this.host = host;
      this.part = Math.max(0, Math.min(GuiParts.COUNT - 1, part));
   }

   public void select(int p) {
      if (p >= 0 && p < GuiParts.COUNT) {
         this.part = p;
         this.tab = 0;
         this.targetScroll = 0.0F;
      }
   }

   public boolean contains(double mx, double my) {
      return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
   }

   // ================= Drawing =================

   public void render(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int h) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.zones.clear();
      int acc = GuiLook.accent() & 0xFFFFFF;
      Round.shadow(c, x, y, w, h, 10, 14, 0x90000000);
      Round.rect(c, x, y, w, h, 10, BG);
      Round.outline(c, x, y, w, h, 10, 0x26FFFFFF);
      c.fillGradient(x + 10, y + 1, x + w - 10, y + 40, 0x22000000 | acc, 0);

      // Header: title, edited count, close
      Round.rect(c, x + 10, y + 9, 14, 14, 4, 0xFF000000 | acc);
      GuiStyle.glyph(c, x + 13, y + 12, 1, GLYPH_BRUSH, GuiParts.bright(acc) ? 0xFF101218 : 0xFFFFFFFF);
      c.drawText(tr, Text.literal("GUI Customizer"), x + 30, y + 12, FG, false);
      int n = GuiParts.edited();
      String badge = n + " edited";
      int bx = x + 34 + tr.getWidth("GUI Customizer");
      int bw = tr.getWidth(badge) + 8;
      if (bx + bw < x + w - 24) {
         Round.rect(c, bx, y + 10, bw, 12, 6, (n > 0 ? 0x40000000 : 0x18000000) | acc);
         c.drawText(tr, Text.literal(badge), bx + 4, y + 12, n > 0 ? 0xFF000000 | GuiStyle.blend(acc, 0xFFFFFF, 0.45F) & 0xFFFFFF : MUTED, false);
      }
      int cx = x + w - 20;
      boolean cHov = in(mx, my, cx - 2, y + 8, 16, 16);
      if (cHov) Round.rect(c, cx - 2, y + 8, 16, 16, 4, 0x22FFFFFF);
      drawX(c, cx + 2, y + 12, 8, cHov ? FG : MUTED);
      this.zone(cx - 2, y + 8, 16, 16, this.host::closeCustomizer, null);

      // Tabs
      int ty = y + 30, tx = x + 10, tw = w - 20;
      Round.rect(c, tx, ty, tw, 16, 5, 0xFF08090D);
      int segW = tw / TABS.length;
      for (int i = 0; i < TABS.length; i++) {
         int sx = tx + i * segW, sw = i == TABS.length - 1 ? tw - i * segW : segW;
         boolean on = this.tab == i, hov = in(mx, my, sx, ty, sw, 16);
         if (on) Round.rect(c, sx + 1, ty + 1, sw - 2, 14, 4, 0xFF000000 | acc);
         else if (hov) Round.rect(c, sx + 1, ty + 1, sw - 2, 14, 4, 0x14FFFFFF);
         int col = on ? (GuiParts.bright(acc) ? 0xFF101218 : 0xFFFFFFFF) : hov ? FG : MUTED;
         c.drawText(tr, Text.literal(TABS[i]), sx + (sw - tr.getWidth(TABS[i])) / 2, ty + 4, col, false);
         final int t = i;
         this.zone(sx, ty, sw, 16, () -> {
            this.tab = t;
            this.targetScroll = 0.0F;
            this.scroll = 0.0F;
         }, null);
      }

      // Body (scrolls)
      this.bodyTop = y + 52;
      this.bodyBottom = y + h - 34;
      this.scroll += (this.targetScroll - this.scroll) * 0.35F;
      if (Math.abs(this.targetScroll - this.scroll) < 0.5F) this.scroll = this.targetScroll;
      c.enableScissor(x + 1, this.bodyTop, x + w - 1, this.bodyBottom);
      this.clip = true;
      int top = this.bodyTop + 2 - Math.round(this.scroll);
      int end = switch (this.tab) {
         case 1 -> this.fontsTab(c, tr, mx, my, x + 8, top, w - 16, acc);
         case 2 -> this.presetsTab(c, tr, mx, my, x + 8, top, w - 16, acc);
         case 3 -> this.editorTab(c, tr, mx, my, x + 8, top, w - 16, acc);
         default -> this.partsTab(c, tr, mx, my, x + 8, top, w - 16, acc);
      };
      this.clip = false;
      c.disableScissor();
      this.contentH = end - top + 4;
      int maxScroll = Math.max(0, this.contentH - (this.bodyBottom - this.bodyTop));
      this.targetScroll = Math.max(0, Math.min(maxScroll, this.targetScroll));
      if (maxScroll > 0) {
         int trackH = this.bodyBottom - this.bodyTop - 4;
         int thumb = Math.max(16, trackH * (this.bodyBottom - this.bodyTop) / this.contentH);
         int thY = this.bodyTop + 2 + Math.round((trackH - thumb) * (this.scroll / maxScroll));
         Round.rect(c, x + w - 5, thY, 3, thumb, 1, 0x50FFFFFF);
      }
      if (this.scroll > 1.0F) c.fillGradient(x + 1, this.bodyTop, x + w - 1, this.bodyTop + 8, 0xC0000000 | BG & 0xFFFFFF, 0);
      if (this.scroll < maxScroll - 1) c.fillGradient(x + 1, this.bodyBottom - 8, x + w - 1, this.bodyBottom, 0, 0xC0000000 | BG & 0xFFFFFF);

      // Footer
      int fy = y + h - 28, fw = (w - 26) / 2;
      boolean sHov = in(mx, my, x + 10, fy, fw, 18), rHov = in(mx, my, x + 16 + fw, fy, fw, 18);
      Round.rect(c, x + 10, fy, fw, 18, 6, (sHov ? 0xFF000000 : 0xE6000000) | (sHov ? GuiStyle.blend(acc, 0xFFFFFF, 0.12F) & 0xFFFFFF : acc));
      String save = "Save & Close";
      c.drawText(tr, Text.literal(save), x + 10 + (fw - tr.getWidth(save)) / 2, fy + 5, GuiParts.bright(acc) ? 0xFF101218 : 0xFFFFFFFF, false);
      Round.rect(c, x + 16 + fw, fy, fw, 18, 6, rHov ? 0xFF2A1A20 : 0xFF181920);
      Round.outline(c, x + 16 + fw, fy, fw, 18, 6, rHov ? 0x90FF6B7A : EDGE);
      String reset = "Reset All";
      c.drawText(tr, Text.literal(reset), x + 16 + fw + (fw - tr.getWidth(reset)) / 2, fy + 5, rHov ? 0xFFFF8A96 : FG, false);
      this.zone(x + 10, fy, fw, 18, () -> {
         VoidCyanClient.saveConfig();
         this.host.closeCustomizer();
      }, null);
      this.zone(x + 16 + fw, fy, fw, 18, GuiParts::resetAll, null);
   }

   // ---- Parts tab ----

   private int partsTab(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int acc) {
      int p = this.part;
      // Part selector
      Round.rect(c, x, y, w, 34, 8, CARD);
      Round.outline(c, x, y, w, 34, 8, GuiParts.custom(p) ? 0x60000000 | acc : EDGE);
      for (int side = 0; side < 2; side++) {
         int ax = side == 0 ? x + 4 : x + w - 20;
         boolean hov = in(mx, my, ax, y + 5, 16, 24);
         if (hov) Round.rect(c, ax, y + 5, 16, 24, 5, 0x18FFFFFF);
         String arrow = side == 0 ? "‹" : "›";
         c.drawText(tr, Text.literal(arrow), ax + (16 - tr.getWidth(arrow)) / 2, y + 13, hov ? FG : MUTED, false);
         final int dir = side == 0 ? -1 : 1;
         this.zone(ax, y + 5, 16, 24, () -> this.part = (this.part + dir + GuiParts.COUNT) % GuiParts.COUNT, null);
      }
      String name = GuiParts.NAMES[p];
      c.drawText(tr, Text.literal(name), x + (w - tr.getWidth(name)) / 2, y + 7, FG, false);
      String desc = fit(tr, GuiParts.DESCS[p], w - 44);
      c.drawText(tr, Text.literal(desc), x + (w - tr.getWidth(desc)) / 2, y + 19, MUTED, false);
      String count = (p + 1) + "/" + GuiParts.COUNT;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + w - 22 - tr.getWidth(count) * 0.7F, y + 3);
      c.getMatrices().scale(0.7F, 0.7F);
      c.drawText(tr, Text.literal(count), 0, 0, 0x90FFFFFF & MUTED, false);
      c.getMatrices().popMatrix();
      y += 40;

      // Material
      int matH = 22 + 2 * 24 + 4;
      this.card(c, x, y, w, matH);
      c.drawText(tr, Text.literal("Material"), x + 8, y + 7, FG, false);
      this.link(c, tr, mx, my, "Apply All", x + w - 8, y + 7, acc, () -> GuiParts.applyAll(this.part));
      int cw = (w - 16 - 8) / 3;
      for (int i = 0; i < GuiParts.MATERIALS.length; i++) {
         int bx = x + 8 + i % 3 * (cw + 4), by = y + 22 + i / 3 * 24;
         boolean on = GuiParts.material[p] == i, hov = in(mx, my, bx, by, cw, 20);
         Round.rect(c, bx, by, cw, 20, 6, on ? 0x30000000 | acc : hov ? 0xFF1E2029 : 0xFF111218);
         Round.outline(c, bx, by, cw, 20, 6, on ? 0xFF000000 | acc : hov ? 0x40FFFFFF : EDGE);
         materialSwatch(c, i, bx + 5, by + 5, 10, 10, acc);
         String label = fit(tr, GuiParts.MATERIALS[i], cw - 22);
         c.drawText(tr, Text.literal(label), bx + 19, by + 6, on || hov ? FG : 0xFFC4C7D2, false);
         final int m = i;
         this.zone(bx, by, cw, 20, () -> GuiParts.material[this.part] = GuiParts.material[this.part] == m ? -1 : m, null);
      }
      y += matH + 6;

      // Shape & size: this part's rows from Settings (the same settings, changed in either place)
      List<Row> rows = shapeRows(p);
      if (!rows.isEmpty()) {
         int sh = 22 + 2;
         for (Row r : rows) sh += r.height();
         this.card(c, x, y, w, sh);
         c.drawText(tr, Text.literal("Shape & Size"), x + 8, y + 7, FG, false);
         this.link(c, tr, mx, my, "All Options", x + w - 8, y + 7, acc, this.host::openFullEditor);
         int sy = y + 22;
         for (Row r : rows) {
            this.shapeRow(c, tr, mx, my, x + 8, sy, w - 16, r, acc);
            sy += r.height();
         }
         y += sh + 6;
      }

      // Colors
      int colH = 22 + 18 + 18 + 24;
      this.card(c, x, y, w, colH);
      c.drawText(tr, Text.literal("Colors"), x + 8, y + 7, FG, false);
      String only = "This part only";
      c.drawText(tr, Text.literal(only), x + w - 8 - tr.getWidth(only), y + 7, MUTED, false);
      int ry = y + 22;
      this.colorRow(c, tr, mx, my, x + 8, ry, w - 16, "Fill", GuiParts.fill[p], v -> GuiParts.fill[this.part] = v, acc);
      this.colorRow(c, tr, mx, my, x + 8, ry + 18, w - 16, "Border", GuiParts.border[p], v -> GuiParts.border[this.part] = v, acc);
      this.slider(c, tr, mx, my, x + 8, ry + 36, w - 16, "Fill opacity", GuiParts.fillOpacity[p] + "%", GuiParts.fillOpacity[p] / 100.0F, acc,
         f -> GuiParts.fillOpacity[this.part] = (int)Math.round(f * 100.0));
      y += colH + 6;

      // Font & text
      int chipsH = this.fontChips(c, tr, mx, my, x + 8, y + 22, w - 16, acc, true, false);
      int fontH = 22 + chipsH + 6 + 18 + 24 + 24;
      this.card(c, x, y, w, fontH);
      c.drawText(tr, Text.literal("Font & Text"), x + 8, y + 7, FG, false);
      this.link(c, tr, mx, my, "Reset", x + w - 8, y + 7, acc, () -> GuiParts.resetText(this.part));
      this.fontChips(c, tr, mx, my, x + 8, y + 22, w - 16, acc, true, true);
      ry = y + 22 + chipsH + 6;
      this.colorRow(c, tr, mx, my, x + 8, ry, w - 16, "Text color", GuiParts.textColor[p], v -> GuiParts.textColor[this.part] = v, acc);
      this.slider(c, tr, mx, my, x + 8, ry + 18, w - 16, "Text opacity", GuiParts.textOpacity[p] + "%", GuiParts.textOpacity[p] / 100.0F, acc,
         f -> GuiParts.textOpacity[this.part] = (int)Math.round(f * 100.0));
      this.slider(c, tr, mx, my, x + 8, ry + 42, w - 16, "Font size", GuiParts.textSize[p] + "%", (GuiParts.textSize[p] - 50) / 150.0F, acc,
         f -> GuiParts.textSize[this.part] = 50 + (int)Math.round(f * 30.0) * 5);
      return y + fontH;
   }

   // ---- Shape & Size rows ----

   private static final int SLIDER = 0, AUTO = 1, ZERO_AUTO = 2, SWITCH = 3, CHOICE = 4, HEADING = 5, COLOR = 6;

   /** One row of the Shape & Size card, the same setting as a row in Settings: a slider, a slider whose far left (or 0) is Auto, a switch, a choice or a heading. */
   private record Row(int kind, String label, IntSupplier get, IntConsumer set, int min, int max, String unit, String[] opts) {
      int height() {
         return switch (this.kind) {
            case SLIDER, AUTO, ZERO_AUTO -> 24;
            case HEADING -> 16;
            default -> 21;
         };
      }
   }

   private static Row num(String label, int min, int max, String unit, IntSupplier get, IntConsumer set) {
      return new Row(SLIDER, label, get, set, min, max, unit, null);
   }

   private static Row auto(String label, int min, int max, IntSupplier get, IntConsumer set) {
      return new Row(AUTO, label, get, set, min, max, "", null);
   }

   private static Row zeroAuto(String label, int lo, int max, IntSupplier get, IntConsumer set) {
      return new Row(ZERO_AUTO, label, get, set, lo, max, "", null);
   }

   private static Row toggle(String label, BooleanSupplier get, Runnable flip) {
      return new Row(SWITCH, label, () -> get.getAsBoolean() ? 1 : 0, v -> flip.run(), 0, 1, "", null);
   }

   private static Row choice(String label, String[] opts, IntSupplier get, IntConsumer set) {
      return new Row(CHOICE, label, get, set, 0, opts.length - 1, "", opts);
   }

   /** A color swatch: click picks a color, right-click goes back to Auto (-1). */
   private static Row color(String label, IntSupplier get, IntConsumer set) {
      return new Row(COLOR, label, get, set, 0, 0, "", null);
   }

   private static Row heading(String label) {
      return new Row(HEADING, label, () -> 0, v -> {
      }, 0, 0, "", null);
   }

   /** The rows Settings has for part `p` (transparency rows show the inverse of the stored opacity, like Settings does). */
   private static List<Row> shapeRows(int p) {
      List<Row> r = new ArrayList<>();
      switch (p) {
         case GuiParts.BRAND -> {
            r.add(toggle("Logo And Name", () -> GuiLook.showBrand, () -> GuiLook.showBrand = !GuiLook.showBrand));
            r.add(num("Logo Size", 8, 48, "", () -> GuiLook.logoSize, v -> GuiLook.logoSize = v));
            r.add(auto("Logo Roundness", 0, 24, () -> GuiLook.logoRadius, v -> GuiLook.logoRadius = v));
            r.add(num("Box Roundness", 0, 20, "", () -> GuiLook.brandRadius, v -> GuiLook.brandRadius = v));
         }
         case GuiParts.SIDEBAR -> {
            r.add(num("Sidebar Width", 100, 280, "", () -> GuiLook.sidebarWidth, v -> GuiLook.sidebarWidth = v));
            r.add(auto("Roundness", 0, 40, () -> GuiLook.sidebarRadius, v -> GuiLook.sidebarRadius = v));
            r.add(num("Transparency", 0, 100, "%", () -> 100 - GuiLook.sidebarOpacity, v -> GuiLook.sidebarOpacity = 100 - v));
            r.add(auto("Divider Line", 0, 100, () -> GuiLook.sidebarDivider, v -> GuiLook.sidebarDivider = v));
            r.add(heading("Categories"));
            addCategoryRows(r);
            r.add(heading("Logo"));
            r.add(toggle("Logo And Name", () -> GuiLook.showBrand, () -> GuiLook.showBrand = !GuiLook.showBrand));
            r.add(num("Logo Size", 8, 48, "", () -> GuiLook.logoSize, v -> GuiLook.logoSize = v));
         }
         case GuiParts.CATEGORIES -> addCategoryRows(r);
         case GuiParts.PROFILE -> {
            r.add(num("Card Height", 30, 140, "", () -> GuiLook.profileHeight, v -> GuiLook.profileHeight = v));
            r.add(num("Roundness", 0, 38, "", () -> GuiLook.profileRadius, v -> GuiLook.profileRadius = v));
            r.add(num("Transparency", 0, 170, "%", () -> 170 - GuiLook.profileOpacity, v -> GuiLook.profileOpacity = 170 - v));
            r.add(num("Border", 0, 300, "%", () -> GuiLook.profileBorder, v -> GuiLook.profileBorder = v));
            r.add(toggle("Player Head", () -> GuiLook.playerHead, () -> GuiLook.playerHead = !GuiLook.playerHead));
            r.add(toggle("Player Name", () -> GuiLook.playerName, () -> GuiLook.playerName = !GuiLook.playerName));
            r.add(num("Page Button Size", 8, 24, "", () -> GuiLook.pageButtonSize, v -> GuiLook.pageButtonSize = v));
            r.add(num("Page Button Roundness", 0, 12, "", () -> GuiLook.pageButtonRadius, v -> GuiLook.pageButtonRadius = v));
         }
         case GuiParts.TITLE -> {
            r.add(num("Title Size", 60, 400, "%", () -> GuiLook.titleScale, v -> GuiLook.titleScale = v));
            r.add(toggle("Text Shadow", () -> GuiLook.textShadow, () -> GuiLook.textShadow = !GuiLook.textShadow));
         }
         case GuiParts.SEARCH -> {
            r.add(toggle("Search Bar", () -> GuiLook.showSearch, () -> GuiLook.showSearch = !GuiLook.showSearch));
            r.add(zeroAuto("Width", 60, 400, () -> GuiLook.searchWidth, v -> GuiLook.searchWidth = v));
            r.add(num("Height", 10, 40, "", () -> GuiLook.searchHeight, v -> GuiLook.searchHeight = v));
            r.add(num("Roundness", 0, 20, "", () -> GuiLook.searchRadius, v -> GuiLook.searchRadius = v));
            r.add(num("Transparency", 0, 150, "%", () -> 150 - GuiLook.searchOpacity, v -> GuiLook.searchOpacity = 150 - v));
            r.add(num("Border", 0, 280, "%", () -> GuiLook.searchBorder, v -> GuiLook.searchBorder = v));
         }
         case GuiParts.SORT -> {
            r.add(toggle("A-Z And Enabled Buttons", () -> GuiLook.showSortButtons, () -> GuiLook.showSortButtons = !GuiLook.showSortButtons));
            r.add(num("Height", 10, 40, "", () -> GuiLook.chipHeight, v -> GuiLook.chipHeight = v));
            r.add(num("Width", 4, 30, "", () -> GuiLook.buttonPadding, v -> GuiLook.buttonPadding = v));
            r.add(num("Roundness", 0, 20, "", () -> GuiLook.buttonRadius, v -> GuiLook.buttonRadius = v));
            r.add(num("Transparency", 0, 100, "%", () -> 100 - GuiLook.buttonOpacity, v -> GuiLook.buttonOpacity = 100 - v));
         }
         case GuiParts.CARDS -> {
            r.add(zeroAuto("Height", 18, 120, () -> GuiLook.cardHeight, v -> GuiLook.cardHeight = v));
            r.add(num("Spacing", 0, 40, "", () -> GuiLook.cardGap, v -> GuiLook.cardGap = v));
            r.add(choice("Columns", new String[]{"Auto", "1", "2", "3", "4"}, () -> GuiLook.columns, v -> GuiLook.columns = v));
            r.add(auto("Roundness", 0, 60, () -> GuiLook.cardRadius, v -> GuiLook.cardRadius = v));
            r.add(num("Border Thickness", 0, 6, "", () -> GuiLook.cardBorder, v -> GuiLook.cardBorder = v));
            r.add(num("Transparency", 0, 100, "%", () -> 100 - VoidCyanClient.guiCardOpacity, v -> VoidCyanClient.guiCardOpacity = 100 - v));
            r.add(choice("Enabled Look", GuiLook.ENABLED_STYLES, () -> GuiLook.enabledStyle, v -> GuiLook.enabledStyle = v));
            r.add(num("Hover Lift", 0, 12, "", () -> GuiLook.hoverLift, v -> GuiLook.hoverLift = v));
            r.add(toggle("Hover Glow", () -> GuiLook.hoverGlow, () -> GuiLook.hoverGlow = !GuiLook.hoverGlow));
            r.add(choice("Hover Style", GuiLook.HOVER_STYLES, () -> GuiLook.hoverStyle, v -> GuiLook.hoverStyle = v));
            r.add(color("Hover Color", () -> GuiLook.hoverColor, v -> GuiLook.hoverColor = v));
            r.add(toggle("Descriptions", () -> GuiLook.cardDescriptions, () -> GuiLook.cardDescriptions = !GuiLook.cardDescriptions));
            r.add(toggle("Colored Names When On", () -> GuiLook.accentNames, () -> GuiLook.accentNames = !GuiLook.accentNames));
            r.add(choice("Name Color When On", GuiLook.NAME_ON_MODES, () -> GuiLook.nameOnMode, v -> {
               GuiLook.nameOnMode = v;
               GuiLook.accentNames = true;
            }));
            r.add(color("Name On Color", () -> GuiLook.nameOnColor, v -> {
               GuiLook.nameOnColor = v < 0 ? 0xFFD35A : v & 0xFFFFFF;
               if (GuiLook.nameOnMode == 0) GuiLook.nameOnMode = 1;
            }));
            r.add(color("Name On Color 2", () -> GuiLook.nameOnColor2, v -> GuiLook.nameOnColor2 = v < 0 ? 0xFF5AD7 : v & 0xFFFFFF));
            r.add(toggle("Settings Arrow", () -> GuiLook.showChevron, () -> GuiLook.showChevron = !GuiLook.showChevron));
            r.add(num("Text Indent", 4, 40, "", () -> GuiLook.namePadding, v -> GuiLook.namePadding = v));
            r.add(num("Description Strength", 0, 100, "%", () -> GuiLook.descOpacity, v -> GuiLook.descOpacity = v));
         }
         case GuiParts.CONTENT -> {
            r.add(num("Panel Roundness", 0, 40, "", () -> GuiLook.contentRadius, v -> GuiLook.contentRadius = v));
            r.add(num("Panel Transparency", 0, 180, "%", () -> 180 - GuiLook.contentOpacity, v -> GuiLook.contentOpacity = 180 - v));
         }
         case GuiParts.WINDOW -> {
            r.add(num("Width", 30, 100, "%", () -> GuiLook.windowWidth, v -> GuiLook.windowWidth = v));
            r.add(num("Height", 30, 100, "%", () -> GuiLook.windowHeight, v -> GuiLook.windowHeight = v));
            r.add(num("Corner Roundness", 0, 40, "", () -> GuiLook.windowRadius, v -> GuiLook.windowRadius = v));
            r.add(num("Transparency", 0, 100, "%", () -> 100 - GuiLook.windowOpacity, v -> GuiLook.windowOpacity = 100 - v));
            r.add(num("Outline Strength", 0, 100, "%", () -> GuiLook.outlineOpacity, v -> GuiLook.outlineOpacity = v));
            r.add(num("Darken Behind GUI", 0, 100, "%", () -> GuiLook.backdropDim, v -> GuiLook.backdropDim = v));
            r.add(toggle("Blur Behind GUI", () -> GuiLook.squareBlur, () -> GuiLook.squareBlur = !GuiLook.squareBlur));
            r.add(num("Top Shine", 0, 300, "%", () -> GuiLook.topSheen, v -> GuiLook.topSheen = v));
            r.add(heading("Glow"));
            r.add(choice("Glow Color", GuiLook.GLOW_MODES, () -> GuiLook.glowMode, v -> GuiLook.glowMode = v));
            r.add(num("Glow Strength", 0, 400, "%", () -> GuiLook.glowStrength, v -> GuiLook.glowStrength = v));
            r.add(num("Glow Size", 0, 80, "", () -> GuiLook.glowSize, v -> GuiLook.glowSize = v));
            r.add(toggle("Pulse", () -> GuiLook.glowPulse, () -> GuiLook.glowPulse = !GuiLook.glowPulse));
         }
         default -> {
         }
      }
      return r;
   }

   private static void addCategoryRows(List<Row> r) {
      r.add(num("Height", 10, 48, "", () -> GuiLook.catButtonHeight, v -> GuiLook.catButtonHeight = v));
      r.add(num("Spacing", 0, 24, "", () -> GuiLook.catButtonSpacing, v -> GuiLook.catButtonSpacing = v));
      r.add(num("Roundness", 0, 24, "", () -> GuiLook.catButtonRadius, v -> GuiLook.catButtonRadius = v));
      r.add(num("Highlight", 0, 300, "%", () -> GuiLook.catButtonOpacity, v -> GuiLook.catButtonOpacity = v));
      r.add(choice("Selected Look", GuiLook.CAT_STYLES, () -> GuiLook.catSelectStyle, v -> GuiLook.catSelectStyle = v));
      r.add(num("Hover", 0, 300, "%", () -> GuiLook.catHover, v -> GuiLook.catHover = v));
      r.add(toggle("Icons", () -> GuiLook.catIcons, () -> GuiLook.catIcons = !GuiLook.catIcons));
      r.add(num("Icon Size", 6, 32, "", () -> GuiLook.catIconSize, v -> GuiLook.catIconSize = v));
      r.add(toggle("CATEGORIES Label", () -> GuiLook.catLabel, () -> GuiLook.catLabel = !GuiLook.catLabel));
      r.add(num("Start At", 20, 200, "", () -> GuiLook.catTop, v -> GuiLook.catTop = v));
   }

   private void shapeRow(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, Row r, int acc) {
      int v = r.get().getAsInt();
      // Same as editing it in Settings: the GUI theme now counts as custom
      IntConsumer set = nv -> {
         r.set().accept(nv);
         GuiLook.preset = -1;
      };
      int min = r.min(), max = r.max();
      switch (r.kind()) {
         case HEADING -> {
            String hd = r.label().toUpperCase(java.util.Locale.ROOT);
            int hw = tr.getWidth(hd);
            c.drawText(tr, Text.literal(hd), x, y + 4, 0xFF000000 | GuiStyle.blend(acc, 0xFFFFFF, 0.25F) & 0xFFFFFF, false);
            c.fill(x + hw + 6, y + 8, x + w, y + 9, EDGE);
         }
         case SLIDER -> this.slider(c, tr, mx, my, x, y, w, r.label(), v + r.unit(), (v - min) / (float)Math.max(1, max - min), acc,
            f -> set.accept(min + (int)Math.round(f * (max - min))));
         case AUTO -> {
            int n = max - min + 1;
            this.slider(c, tr, mx, my, x, y, w, r.label(), v < 0 ? "Auto" : String.valueOf(v), v < 0 ? 0.0F : (v - min + 1) / (float)n, acc, f -> {
               int i = (int)Math.round(f * n);
               set.accept(i <= 0 ? -1 : min + i - 1);
            });
         }
         case ZERO_AUTO -> this.slider(c, tr, mx, my, x, y, w, r.label(), v <= 0 ? "Auto" : String.valueOf(v), v / (float)max, acc, f -> {
            int nv = (int)Math.round(f * max);
            set.accept(nv < min ? 0 : nv);
         });
         case SWITCH -> this.toggleRow(c, tr, mx, my, x, y, w, r.label(), v != 0, () -> set.accept(0), acc);
         case COLOR -> this.colorRow(c, tr, mx, my, x, y, w, r.label(), v, set, acc);
         default -> {
            // Choice: ‹ value ›, click the left arrow (or right-click) for the previous one, anywhere else for the next
            String[] o = r.opts();
            int n = o.length, cur = Math.max(0, Math.min(n - 1, v));
            c.drawText(tr, Text.literal(r.label()), x, y + 4, 0xFFC4C7D2, false);
            int cw = Math.min(w / 2 + 20, tr.getWidth(o[cur]) + 24), cx = x + w - cw;
            String val = fit(tr, o[cur], cw - 22);
            boolean hov = in(mx, my, cx, y + 1, cw, 14);
            Round.rect(c, cx, y + 1, cw, 14, 5, hov ? 0xFF22242E : 0xFF111218);
            Round.outline(c, cx, y + 1, cw, 14, 5, hov ? 0x60000000 | acc : EDGE);
            c.drawText(tr, Text.literal("‹"), cx + 4, y + 4, hov ? FG : MUTED, false);
            c.drawText(tr, Text.literal("›"), cx + cw - 4 - tr.getWidth("›"), y + 4, hov ? FG : MUTED, false);
            c.drawText(tr, Text.literal(val), cx + (cw - tr.getWidth(val)) / 2, y + 4, FG, false);
            Runnable prev = () -> set.accept((cur + n - 1) % n), next = () -> set.accept((cur + 1) % n);
            this.zone(cx, y + 1, 12, 14, prev, prev);
            this.zone(cx + 12, y + 1, cw - 12, 14, next, prev);
         }
      }
   }

   /** Font chips in their own fonts: the part's font (with Inherit) or the client font. Returns the height used. */
   private int fontChips(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int acc, boolean forPart, boolean draw) {
      int cx = x, cy = y, rowH = 15;
      int start = forPart ? -1 : 0;
      for (int i = start; i < ClientFonts.NAMES.length; i++) {
         Text label = i < 0 ? Text.literal("Inherit") : ClientFonts.sampleFit(tr, i, ClientFonts.NAMES[i], w - 10);
         int cw = Math.min(w, tr.getWidth(label) + 10);
         if (cx + cw > x + w) {
            cx = x;
            cy += rowH + 3;
         }
         if (draw) {
            boolean on = forPart ? GuiParts.font[this.part] == i : ClientFonts.font == i;
            boolean hov = in(mx, my, cx, cy, cw, rowH);
            Round.rect(c, cx, cy, cw, rowH, 5, on ? 0xFF000000 | acc : hov ? 0xFF22242E : 0xFF111218);
            if (!on) Round.outline(c, cx, cy, cw, rowH, 5, hov ? 0x40FFFFFF : EDGE);
            c.drawText(tr, label, cx + 5, cy + 4, on ? (GuiParts.bright(acc) ? 0xFF101218 : 0xFFFFFFFF) : hov ? FG : 0xFFC4C7D2, false);
            final int f = i;
            this.zone(cx, cy, cw, rowH, () -> {
               if (forPart) GuiParts.font[this.part] = f;
               else ClientFonts.font = f;
            }, null);
         }
         cx += cw + 3;
      }
      return cy + rowH - y;
   }

   // ---- Fonts tab ----

   private int fontsTab(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int acc) {
      int chipsH = this.fontChips(c, tr, mx, my, x + 8, y + 34, w - 16, acc, false, false);
      int h = 34 + chipsH + 8;
      this.card(c, x, y, w, h);
      c.drawText(tr, Text.literal("Client font"), x + 8, y + 7, FG, false);
      c.drawText(tr, Text.literal(fit(tr, ClientFonts.NAMES.length + " fonts. Parts on Inherit use this", w - 16)), x + 8, y + 19, MUTED, false);
      this.fontChips(c, tr, mx, my, x + 8, y + 34, w - 16, acc, false, true);
      y += h + 6;
      this.card(c, x, y, w, 50);
      this.toggleRow(c, tr, mx, my, x + 8, y + 6, w - 16, "Font outside VoidCyan", ClientFonts.everywhere, () -> ClientFonts.everywhere = !ClientFonts.everywhere, acc);
      this.toggleRow(c, tr, mx, my, x + 8, y + 26, w - 16, "Text shadow", GuiLook.textShadow, () -> GuiLook.textShadow = !GuiLook.textShadow, acc);
      return y + 50;
   }

   // ---- Presets tab ----

   private int presetsTab(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int acc) {
      int h = 22 + GuiParts.LOOKS.length * 26 + 2;
      this.card(c, x, y, w, h);
      c.drawText(tr, Text.literal("Part looks"), x + 8, y + 7, FG, false);
      for (int i = 0; i < GuiParts.LOOKS.length; i++) {
         int ry = y + 22 + i * 26;
         boolean hov = in(mx, my, x + 6, ry, w - 12, 24);
         Round.rect(c, x + 6, ry, w - 12, 24, 6, hov ? 0xFF1F212A : 0xFF111218);
         if (i > 0) materialSwatch(c, lookSwatch(i), x + 11, ry + 7, 10, 10, acc);
         c.drawText(tr, Text.literal(GuiParts.LOOKS[i]), x + 26, ry + 3, FG, false);
         c.drawText(tr, Text.literal(fit(tr, GuiParts.LOOK_DESCS[i], w - 40)), x + 26, ry + 13, MUTED, false);
         final int look = i;
         this.zone(x + 6, ry, w - 12, 24, () -> GuiParts.applyLook(look), null);
      }
      y += h + 6;

      // The main GUI's own themes
      int cx = x + 8, cy = y + 34, rowH = 15;
      List<int[]> spots = new ArrayList<>();
      for (int i = 0; i < GuiLook.PRESETS.length; i++) {
         int cw = tr.getWidth(GuiLook.PRESETS[i]) + 10;
         if (cx + cw > x + w - 8) {
            cx = x + 8;
            cy += rowH + 3;
         }
         spots.add(new int[]{cx, cy, cw});
         cx += cw + 3;
      }
      int th = cy + rowH + 8 - y;
      this.card(c, x, y, w, th);
      c.drawText(tr, Text.literal("Themes"), x + 8, y + 7, FG, false);
      c.drawText(tr, Text.literal(fit(tr, "Colors, glow and spacing of the whole GUI", w - 16)), x + 8, y + 19, MUTED, false);
      for (int i = 0; i < spots.size(); i++) {
         int[] s = spots.get(i);
         boolean on = GuiLook.preset == i, hov = in(mx, my, s[0], s[1], s[2], rowH);
         Round.rect(c, s[0], s[1], s[2], rowH, 5, on ? 0xFF000000 | acc : hov ? 0xFF22242E : 0xFF111218);
         if (!on) Round.outline(c, s[0], s[1], s[2], rowH, 5, hov ? 0x40FFFFFF : EDGE);
         c.drawText(tr, Text.literal(GuiLook.PRESETS[i]), s[0] + 5, s[1] + 4, on ? (GuiParts.bright(acc) ? 0xFF101218 : 0xFFFFFFFF) : FG, false);
         final int t = i;
         this.zone(s[0], s[1], s[2], rowH, () -> GuiLook.applyPreset(t), null);
      }
      return y + th;
   }

   private static int lookSwatch(int look) {
      return switch (look) {
         case 1 -> 1;
         case 2 -> 2;
         case 3 -> 5;
         case 4 -> 4;
         case 5 -> 3;
         default -> 0;
      };
   }

   // ---- Editor tab ----

   private int editorTab(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, int acc) {
      String[] descs = {"Right-click a part: its own screen, GUI beside it", "Right-click a part of the GUI: this panel slides in"};
      int h = 22 + GuiParts.MODES.length * 30 + 2;
      this.card(c, x, y, w, h);
      c.drawText(tr, Text.literal("Editor mode"), x + 8, y + 7, FG, false);
      for (int i = 0; i < GuiParts.MODES.length; i++) {
         int ry = y + 22 + i * 30;
         boolean on = GuiParts.editorMode == i, hov = in(mx, my, x + 6, ry, w - 12, 28);
         Round.rect(c, x + 6, ry, w - 12, 28, 6, on ? 0x26000000 | acc : hov ? 0xFF1F212A : 0xFF111218);
         Round.outline(c, x + 6, ry, w - 12, 28, 6, on ? 0xC0000000 | acc : EDGE);
         Round.circle(c, x + 12, ry + 9, 10, on ? 0xFF000000 | acc : 0x50FFFFFF);
         if (!on) Round.circle(c, x + 13, ry + 10, 8, 0xFF111218);
         else Round.circle(c, x + 15, ry + 12, 4, 0xFFFFFFFF);
         c.drawText(tr, Text.literal(GuiParts.MODES[i]), x + 28, ry + 5, FG, false);
         c.drawText(tr, Text.literal(fit(tr, descs[i], w - 40)), x + 28, ry + 16, MUTED, false);
         final int m = i;
         this.zone(x + 6, ry, w - 12, 28, () -> GuiParts.editorMode = m, null);
      }
      y += h + 6;
      this.card(c, x, y, w, 62);
      c.drawText(tr, Text.literal("Everything else"), x + 8, y + 7, FG, false);
      c.drawText(tr, Text.literal(fit(tr, "Window size, glow, toggles, spacing...", w - 16)), x + 8, y + 19, MUTED, false);
      boolean hov = in(mx, my, x + 8, y + 36, w - 16, 18);
      Round.rect(c, x + 8, y + 36, w - 16, 18, 6, hov ? 0xFF262833 : 0xFF1A1B23);
      Round.outline(c, x + 8, y + 36, w - 16, 18, 6, hov ? 0x60000000 | acc : EDGE);
      String b = "Open the full style editor";
      c.drawText(tr, Text.literal(b), x + (w - tr.getWidth(b)) / 2, y + 41, FG, false);
      this.zone(x + 8, y + 36, w - 16, 18, this.host::openFullEditor, null);
      y += 68;
      String tip = "Tip: right-click the client name, the sidebar, the search bar or any other part of the GUI to edit it. Shape & Size has the same options as Settings.";
      List<String> lines = wrap(tr, tip, w - 8);
      for (int i = 0; i < lines.size(); i++) c.drawText(tr, Text.literal(lines.get(i)), x + 4, y + i * 10, MUTED, false);
      return y + lines.size() * 10;
   }

   // ---- Pieces ----

   private void card(DrawContext c, int x, int y, int w, int h) {
      Round.rect(c, x, y, w, h, 8, CARD);
      Round.outline(c, x, y, w, h, 8, EDGE);
   }

   private void link(DrawContext c, TextRenderer tr, int mx, int my, String s, int right, int y, int acc, Runnable action) {
      int lw = tr.getWidth(s);
      boolean hov = in(mx, my, right - lw - 2, y - 2, lw + 4, 12);
      int col = 0xFF000000 | (hov ? GuiStyle.blend(acc, 0xFFFFFF, 0.35F) & 0xFFFFFF : acc);
      c.drawText(tr, Text.literal(s), right - lw, y, col, false);
      if (hov) c.fill(right - lw, y + 9, right, y + 10, col);
      this.zone(right - lw - 2, y - 2, lw + 4, 12, action, null);
   }

   /** Label, then a swatch on the right: click picks a color, right-click goes back to Auto. */
   private void colorRow(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, String label, int rgb, java.util.function.IntConsumer set, int acc) {
      c.drawText(tr, Text.literal(label), x, y + 3, 0xFFC4C7D2, false);
      int sw = 34, sx = x + w - sw;
      boolean hov = in(mx, my, sx, y, sw, 13);
      if (rgb >= 0) {
         Round.rect(c, sx, y, sw, 13, 4, 0xFF000000 | rgb);
      } else {
         Round.rect(c, sx, y, sw, 13, 4, 0xFF0F1015);
         c.drawText(tr, Text.literal("Auto"), sx + (sw - tr.getWidth("Auto")) / 2, y + 3, MUTED, false);
      }
      Round.outline(c, sx, y, sw, 13, 4, hov ? 0xA0FFFFFF : 0x30FFFFFF);
      if (rgb >= 0) {
         String hex = String.format("#%06X", rgb);
         c.drawText(tr, Text.literal(hex), sx - 4 - tr.getWidth(hex), y + 3, MUTED, false);
      }
      this.zone(sx, y, sw, 13, () -> this.host.openPicker(new ColorPickerModal(this.x - 150, this.y + this.h / 2, 0xFF000000 | (rgb >= 0 ? rgb : acc), label,
         GuiParts.NAMES[this.part] + " (right-click the swatch for Auto)", argb -> set.accept(argb & 0xFFFFFF))), () -> set.accept(-1));
   }

   private void slider(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, String label, String value, float f, int acc, DoubleConsumer set) {
      f = Math.max(0.0F, Math.min(1.0F, f));
      c.drawText(tr, Text.literal(label), x, y, 0xFFC4C7D2, false);
      c.drawText(tr, Text.literal(value), x + w - tr.getWidth(value), y, FG, false);
      int ty = y + 13;
      Round.rect(c, x, ty, w, 4, 2, 0xFF262833);
      int fw = Math.round((w - 8) * f) + 4;
      Round.rect(c, x, ty, fw, 4, 2, 0xFF000000 | acc);
      boolean hov = in(mx, my, x - 2, ty - 5, w + 4, 14) || this.dragging != null && this.dragging.y == ty - 5 && this.dragging.x == x - 2;
      Round.circle(c, x + fw - 5, ty - 3, 10, hov ? 0xFFFFFFFF : 0xFFE4E6EE);
      Round.outline(c, x + fw - 5, ty - 3, 10, 10, 5, 0x60000000 | acc);
      final int sx = x + 4, sw = w - 8;
      this.zone(x - 2, ty - 5, w + 4, 14, null, null, mx2 -> set.accept(Math.max(0.0, Math.min(1.0, (mx2 - sx) / sw))));
   }

   private void toggleRow(DrawContext c, TextRenderer tr, int mx, int my, int x, int y, int w, String label, boolean on, Runnable flip, int acc) {
      c.drawText(tr, Text.literal(label), x, y + 4, 0xFFC4C7D2, false);
      int tw = 24, tx = x + w - tw;
      Round.rect(c, tx, y + 2, tw, 12, 6, on ? 0xFF000000 | acc : 0xFF2A2C36);
      Round.circle(c, on ? tx + tw - 11 : tx + 1, y + 3, 10, 0xFFFFFFFF);
      this.zone(x, y, w, 16, flip, null);
   }

   /** A tiny sample of a material (for its button). */
   static void materialSwatch(DrawContext c, int mat, int x, int y, int w, int h, int acc) {
      switch (mat) {
         case 1 -> {
            Round.rect(c, x, y, w, h, 3, 0x50000000 | acc);
            c.fill(x + 2, y + 1, x + w - 2, y + 3, 0x50FFFFFF);
            Round.outline(c, x, y, w, h, 3, 0x70FFFFFF);
         }
         case 2 -> {
            Round.rect(c, x, y, w, h, 3, 0xFFB9BECB);
            Round.outline(c, x, y, w, h, 3, 0xA0FFFFFF);
         }
         case 3 -> GuiParts.gradientRect(c, x, y, w, h, 3, 0xFF2A2D3A, 0xFF000000 | acc);
         case 4 -> Round.outline(c, x, y, w, h, 3, 0xFF000000 | acc);
         case 5 -> {
            Round.shadow(c, x, y, w, h, 3, 3, 0x90000000 | acc);
            Round.rect(c, x, y, w, h, 3, 0xFF0C0D12);
            Round.outline(c, x, y, w, h, 3, 0xFF000000 | acc);
         }
         default -> Round.rect(c, x, y, w, h, 3, 0xFF3A3D4A);
      }
   }

   private static void drawX(DrawContext c, int x, int y, int s, int argb) {
      for (int i = 0; i < s; i++) {
         c.fill(x + i, y + i, x + i + 1, y + i + 1, argb);
         c.fill(x + s - 1 - i, y + i, x + s - i, y + i + 1, argb);
      }
   }

   private static final char[][] GLYPH_BRUSH = {
      "......##".toCharArray(),
      ".....###".toCharArray(),
      "....###.".toCharArray(),
      "...###..".toCharArray(),
      "..###...".toCharArray(),
      ".##.....".toCharArray(),
      "###.....".toCharArray(),
      "##......".toCharArray()
   };

   private static boolean in(double mx, double my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private static String fit(TextRenderer tr, String s, int maxW) {
      if (tr.getWidth(s) <= maxW) return s;
      while (s.length() > 1 && tr.getWidth(s + "..") > maxW) s = s.substring(0, s.length() - 1);
      return s.stripTrailing() + "..";
   }

   private static List<String> wrap(TextRenderer tr, String s, int maxW) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();
      for (String word : s.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (tr.getWidth(next) > maxW && !line.isEmpty()) {
            out.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }
      if (!line.isEmpty()) out.add(line.toString());
      return out;
   }

   private void zone(int x, int y, int w, int h, Runnable left, Runnable right) {
      this.zone(x, y, w, h, left, right, null);
   }

   /** A clickable spot; ones in the scrolling body only count where the body shows them. */
   private void zone(int x, int y, int w, int h, Runnable left, Runnable right, DoubleConsumer drag) {
      if (this.clip) {
         int y0 = Math.max(y, this.bodyTop), y1 = Math.min(y + h, this.bodyBottom);
         if (y1 <= y0) return;
         this.zones.add(new Zone(x, y0, w, y1 - y0, left, right, drag));
         return;
      }
      this.zones.add(new Zone(x, y, w, h, left, right, drag));
   }

   // ================= Input =================

   /** Returns true when the click landed on the panel. */
   public boolean mouseClicked(double mx, double my, int button) {
      if (!this.contains(mx, my)) return false;
      for (int i = this.zones.size() - 1; i >= 0; i--) {
         Zone z = this.zones.get(i);
         if (!z.in(mx, my)) continue;
         if (z.drag != null && button == 0) {
            this.dragging = z;
            z.drag.accept(mx);
            return true;
         }
         Runnable r = button == 1 ? z.right : button == 0 ? z.left : null;
         if (r != null) {
            r.run();
            return true;
         }
      }
      return true;
   }

   public boolean mouseDragged(double mx, double my) {
      if (this.dragging == null) return false;
      this.dragging.drag.accept(mx);
      return true;
   }

   public void mouseReleased() {
      this.dragging = null;
   }

   public boolean mouseScrolled(double mx, double my, double amount) {
      if (!this.contains(mx, my)) return false;
      this.targetScroll -= (float)(amount * 26.0);
      return true;
   }
}
