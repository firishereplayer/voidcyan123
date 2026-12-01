package com.voidcyan.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/**
 * The real GUI, live, docked beside a settings window, with Full Screen, Replay and Use This GUI under it. On a screen
 * too narrow for that it sits at the top of the settings list instead ({@link #row()}).
 */
final class SidePreview {
   private static final String[] PILLS = {"Full Screen", "Replay", "Use This GUI"};
   private static final String[] PILLS_SHORT = {"Full", "Replay", "Use"};
   private static final int PAD = 10, HEAD = 16;
   /** Smallest preview worth docking. */
   private static final int MIN_W = 132;
   private final Screen owner;
   private final IntSupplier kind;
   private final BooleanSupplier canUse;
   private final Runnable use;
   private final Supplier<String> caption;

   SidePreview(Screen owner, IntSupplier kind, BooleanSupplier canUse, Runnable use, Supplier<String> caption) {
      this.owner = owner;
      this.kind = kind;
      this.canUse = canUse;
      this.use = use;
      this.caption = caption;
   }

   static int chipH() {
      return Math.max(10, GuiLook.chipHeight);
   }

   private static TextRenderer tr() {
      return MinecraftClient.getInstance().textRenderer;
   }

   private int rowWidth(int last) {
      if (last > 0) return last;
      float k = BaseSettingsScreen.sizeK();
      return Math.max(200, BaseSettingsScreen.panelWidth(Math.round(Math.max(1, this.owner.width) / k)) - 36);
   }

   /** Width of the preview beside the window, or 0 when the screen is too narrow for it. */
   private int previewW(int sw, int sh) {
      int free = sw - BaseSettingsScreen.dockedPanelWidth(sw, MIN_W + PAD * 2) - BaseSettingsScreen.BESIDE_GAP - 20 - PAD * 2;
      int byHeight = (sh - 20 - this.extraH()) * 16 / 9;
      int w = Math.min(Math.min(free, 640), byHeight);
      return w >= MIN_W ? w : 0;
   }

   /** Height of the side panel apart from the preview: title, buttons and caption. */
   private int extraH() {
      return PAD + HEAD + 8 + chipH() + 6 + 9 + PAD;
   }

   /** True when the preview sits beside the window. */
   boolean on() {
      float k = BaseSettingsScreen.sizeK();
      return this.previewW(Math.round(Math.max(1, this.owner.width) / k), Math.round(Math.max(1, this.owner.height) / k)) > 0;
   }

   /** For BaseSettingsScreen.besideWidth. */
   int besideWidth(int sw, int sh) {
      int w = this.previewW(sw, sh);
      return w > 0 ? w + PAD * 2 : 0;
   }

   /** x, y, w, h of the side panel and the preview inside it (x, y, w, h), in the window's scaled space. */
   private int[] side(int x) {
      float k = BaseSettingsScreen.sizeK();
      int sh = Math.round(Math.max(1, this.owner.height) / k);
      int pvw = this.previewW(Math.round(Math.max(1, this.owner.width) / k), sh), pvh = pvw * 9 / 16;
      int w = pvw + PAD * 2, h = pvh + this.extraH(), y = (sh - h) / 2;
      return new int[]{x, y, w, h, x + PAD, y + PAD + HEAD, pvw, pvh};
   }

   private void drawPreview(DrawContext ctx, int x, int y, int w, int h) {
      GuiStyle.roundedRect(ctx, x - 3, y - 3, w + 6, h + 6, 6, 0x66000000);
      GuiPreview.draw(ctx, this.kind.getAsInt(), x, y, w, h, true, 0.0F);
      GuiStyle.roundedOutline(ctx, x - 1, y - 1, w + 2, h + 2, 3, 0x55FFFFFF);
   }

   /** For BaseSettingsScreen.renderBeside. */
   void render(DrawContext ctx, int x, int mx, int my, int accent) {
      int[] s = this.side(x);
      var tr = tr();
      BaseSettingsScreen.besideBox(ctx, s[0], s[1], s[2], s[3]);
      int px = s[4], py = s[5], pw = s[6], ph = s[7];
      GuiStyle.text(ctx, tr, "Live Preview", px, s[1] + PAD + 1, BaseSettingsScreen.fg());
      // A softly pulsing dot: it is the real GUI, updating as you change things
      float pulse = 0.55F + 0.45F * (float)Math.sin(Util.getMeasuringTimeMs() / 260.0);
      String live = GuiPreview.name(this.kind.getAsInt());
      int lw = tr.getWidth(live), lx = px + pw - lw;
      GuiStyle.text(ctx, tr, live, lx, s[1] + PAD + 1, BaseSettingsScreen.muted());
      GuiStyle.roundedRect(ctx, lx - 8, s[1] + PAD + 3, 4, 4, 2, (int)(255 * pulse) << 24 | accent & 0xFFFFFF);

      this.drawPreview(ctx, px, py, pw, ph);

      int cy = py + ph + 8;
      this.pills(ctx, px, cy, pw, mx, my, accent);
      String cap = this.caption.get();
      if (tr.getWidth(cap) > pw) cap = tr.trimToWidth(cap, pw - tr.getWidth("..")).stripTrailing() + "..";
      GuiStyle.text(ctx, tr, cap, px, cy + chipH() + 6, BaseSettingsScreen.muted());
   }

   /** For BaseSettingsScreen.clickBeside. */
   boolean click(double mx, double my, int x) {
      int[] s = this.side(x);
      if (!GuiStyle.inRect(mx, my, s[0], s[1], s[2], s[3])) return false;
      if (GuiStyle.inRect(mx, my, s[4], s[5], s[6], s[7])) {
         GuiPreview.openFull(this.owner, this.kind.getAsInt());
         return true;
      }
      int hit = this.pills(null, s[4], s[5] + s[7] + 8, s[6], mx, my, 0);
      if (hit >= 0) this.pill(hit);
      return true;
   }

   /** The buttons under a preview: draws them (when ctx is set) and returns the one under the mouse, or -1. */
   private int pills(DrawContext ctx, int x, int y, int w, double mx, double my, int accent) {
      var tr = tr();
      int n = this.canUse.getAsBoolean() ? 3 : 2;
      String[] names = PILLS;
      int total = -4;
      for (int i = 0; i < n; i++) total += GuiStyle.chipWidth(tr, names[i]) + 4;
      if (total > w) names = PILLS_SHORT;
      int cx = x, hit = -1;
      for (int i = 0; i < n; i++) {
         int cw = GuiStyle.chipWidth(tr, names[i]);
         boolean hov = GuiStyle.inRect(mx, my, cx, y, cw, chipH());
         if (hov) hit = i;
         if (ctx != null) GuiStyle.chip(ctx, tr, names[i], cx, y, false, hov ? 1.0F : 0.0F, accent, 1.0F);
         cx += cw + 4;
      }
      return hit;
   }

   private int pillsWidth() {
      int n = this.canUse.getAsBoolean() ? 3 : 2, total = 0;
      for (int i = 0; i < n; i++) total += GuiStyle.chipWidth(tr(), PILLS[i]) + 4;
      return total;
   }

   private void pill(int i) {
      switch (i) {
         case 0 -> GuiPreview.openFull(this.owner, this.kind.getAsInt());
         case 1 -> GuiPreview.replay(this.kind.getAsInt());
         default -> this.use.run();
      }
   }

   /** The preview as the first row of the list, for screens too narrow to dock it beside the window. */
   BaseSettingsScreen.CustomRow row() {
      return new BaseSettingsScreen.CustomRow() {
         int lastW;

         @Override
         public int height() {
            int w = SidePreview.this.rowWidth(this.lastW);
            return 6 + w * 9 / 16 + 8 + chipH() + 8;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            this.lastW = w;
            SidePreview p = SidePreview.this;
            int ph = w * 9 / 16, py = y + 6;
            p.drawPreview(ctx, x, py, w, ph);
            int cy = py + ph + 8, cx = x + p.pillsWidth();
            p.pills(ctx, x, cy, w, mx, my, accent);
            String hint = "Live preview - click it for full screen";
            int hw = tr().getWidth(hint);
            if (cx + hw + 6 < x + w) GuiStyle.text(ctx, tr(), hint, x + w - hw, cy + (chipH() - 8) / 2, BaseSettingsScreen.muted());
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            SidePreview p = SidePreview.this;
            int ph = w * 9 / 16;
            if (GuiStyle.inRect(mx, my, x, y + 6, w, ph)) {
               GuiPreview.openFull(p.owner, p.kind.getAsInt());
               return true;
            }
            int hit = p.pills(null, x, y + 6 + ph + 8, w, mx, my, 0);
            if (hit < 0) return false;
            p.pill(hit);
            return true;
         }
      };
   }
}
