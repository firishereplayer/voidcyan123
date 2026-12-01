package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/**
 * Color picker modal shared by every settings screen:
 *  - saturation / brightness area with a round cursor
 *  - hue and opacity sliders with round knobs
 *  - before / after preview (click the old half to go back) and HEX / R / G / B / A fields
 *  - theme + preset swatches and the colors applied recently
 *  - Cancel / Apply; Enter applies, Esc closes, Tab moves between fields, Ctrl+C / Ctrl+V copy and paste the color
 * It follows the settings window style (background, text, accent, roundness). The host screen forwards mouse/key/char
 * events while the modal is open and drops it once {@link #isOpen()} returns false.
 */
public class ColorPickerModal {
   public static final int[] PRESETS = new int[]{
      0xFF6C5CE7, 0xFF00CEC9, 0xFFA29BFE, 0xFFFD79A8, 0xFFE17055, 0xFFFDCB6E, 0xFFE84393, 0xFF00B894, 0xFF2D3436, 0xFFFFFFFF
   };
   /** Colors applied this session, newest first. */
   private static final List<Integer> RECENT = new ArrayList<>();
   /** Swatches per row: the theme color plus the presets, and as many recent colors. */
   private static final int SWATCHES = PRESETS.length + 1;

   /** Callback receives the final ARGB color when Apply is pressed. */
   public interface ApplyCallback {
      void onApply(int argb);
   }

   private static final int W = 280;
   private static final int H = 330;
   private static final int P = 12;
   private static final int IW = W - P * 2;
   private final String title;
   private final String subtitle;
   private final int initialArgb;
   private final ApplyCallback onApply;
   private final long openedAt = System.currentTimeMillis();
   private boolean open = true;

   // HSV state (0-1 each) + alpha 0-255. Kept as HSV so hue survives grey / black colors.
   private float hue = 0.0F;
   private float sat = 1.0F;
   private float val = 1.0F;
   private int alpha = 255;

   private static final int F_NONE = -1;
   private static final int F_HEX = 0;
   private static final int F_R = 1;
   private static final int F_G = 2;
   private static final int F_B = 3;
   private static final int F_A = 4;
   private int focusedField = F_NONE;
   private String fieldText = "";
   /** The focused field still shows its old value: the first key typed replaces it. */
   private boolean fieldFresh = false;
   private boolean draggingSv = false;
   private boolean draggingHue = false;
   private boolean draggingAlpha = false;

   private int x;
   private int y;
   private float fit = 1.0F;

   public ColorPickerModal(int centerX, int centerY, int initialArgb, String title, String subtitle, ApplyCallback onApply) {
      this.x = centerX - W / 2;
      this.y = centerY - H / 2;
      this.initialArgb = initialArgb;
      this.title = title == null ? "Color" : title;
      this.subtitle = subtitle;
      this.onApply = onApply;
      this.setArgb(initialArgb, false);
   }

   // ================= Geometry =================

   private int svX() {
      return this.x + P;
   }

   private int svY() {
      return this.y + 38;
   }

   private static final int SV_H = 128;

   private int hueY() {
      return this.y + 176;
   }

   private int alphaY() {
      return this.y + 194;
   }

   private int fieldY() {
      return this.y + 212;
   }

   private int swatchY(int row) {
      return this.y + 250 + row * 22;
   }

   private int buttonY() {
      return this.y + H - P - 20;
   }

   private static final int PREVIEW_W = 36;
   private static final int HEX_W = 66;
   private static final int NUM_W = 32;

   /** Left edge of field i (0 = HEX, 1-4 = R G B A). */
   private int fieldX(int i) {
      int hexX = this.x + P + PREVIEW_W + 6;
      if (i == F_HEX) return hexX;
      int start = hexX + HEX_W + 6;
      int gap = (this.x + P + IW - start - 4 * NUM_W) / 3;
      return start + (i - 1) * (NUM_W + gap);
   }

   private int fieldW(int i) {
      return i == F_HEX ? HEX_W : NUM_W;
   }

   private int swatchX(int i) {
      int gap = (IW - SWATCHES * 16) / (SWATCHES - 1);
      return this.x + P + i * (16 + gap);
   }

   private int closeX() {
      return this.x + W - P - 16;
   }

   private double ux(double mx) {
      double cx = this.x + W / 2.0;
      return cx + (mx - cx) / this.fit;
   }

   private double uy(double my) {
      double cy = this.y + H / 2.0;
      return cy + (my - cy) / this.fit;
   }

   // ================= Colors =================

   private static int hsvToRgb(float h, float s, float v) {
      return java.awt.Color.HSBtoRGB(h, s, v) & 0x00FFFFFF;
   }

   private static float[] rgbToHsv(int rgb) {
      return java.awt.Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
   }

   private int rgb() {
      return hsvToRgb(this.hue, this.sat, this.val);
   }

   public int currentArgb() {
      return (this.alpha & 0xFF) << 24 | this.rgb();
   }

   private void setArgb(int argb, boolean keepAlpha) {
      this.setRgb(argb & 0xFFFFFF);
      if (!keepAlpha) {
         this.alpha = argb >>> 24 & 0xFF;
         if (this.alpha == 0) this.alpha = 255;
      }
   }

   private void setRgb(int rgb) {
      float[] hsv = rgbToHsv(rgb);
      // Grey has no hue and black no saturation: keep what the user had so the sliders don't jump
      if (hsv[1] > 0.0F && hsv[2] > 0.0F) this.hue = hsv[0];
      if (hsv[2] > 0.0F) this.sat = hsv[1];
      this.val = hsv[2];
   }

   private static TextRenderer tr() {
      return MinecraftClient.getInstance().textRenderer;
   }

   private static int panel() {
      return 0xFF000000 | SettingsStyle.bgColor & 0xFFFFFF;
   }

   private static int fg() {
      return 0xFF000000 | SettingsStyle.textColor & 0xFFFFFF;
   }

   private static int muted() {
      return 0xFF000000 | SettingsStyle.mutedColor & 0xFFFFFF;
   }

   private static int accent() {
      return SettingsStyle.accent(VoidCyanClient.getPrimaryColor()) & 0xFFFFFF;
   }

   private static int onAccent(int rgb) {
      return SettingsStyle.luma(rgb) > 170 ? 0xFF14161D : 0xFFFFFFFF;
   }

   private static int cr() {
      return Math.max(0, Math.min(6, SettingsStyle.controlRadius));
   }

   private static int checkerA() {
      return SettingsStyle.lightBg() ? 0xFFE4E4EA : 0xFF44444E;
   }

   private static int checkerB() {
      return SettingsStyle.lightBg() ? 0xFFC6C6CE : 0xFF2C2C34;
   }

   // ================= Rendering =================

   public void render(DrawContext context, int mouseX, int mouseY, int screenW, int screenH) {
      if (!this.open) return;
      float t = Math.min(1.0F, (System.currentTimeMillis() - this.openedAt) / 160.0F);
      float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
      float room = Math.min(1.0F, Math.min((screenH - 8.0F) / H, (screenW - 8.0F) / W));
      this.fit = room * (0.94F + 0.06F * ease);
      if (room < 1.0F) {
         this.x = (screenW - W) / 2;
         this.y = (screenH - H) / 2;
      } else {
         this.x = Math.max(4, Math.min(this.x, screenW - W - 4));
         this.y = Math.max(4, Math.min(this.y, screenH - H - 4));
      }

      context.fill(0, 0, screenW, screenH, (int)(130 * ease) << 24);
      int mx = (int)Math.floor(this.ux(mouseX));
      int my = (int)Math.floor(this.uy(mouseY));
      double cxm = this.x + W / 2.0;
      double cym = this.y + H / 2.0;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate((float)cxm, (float)cym);
      context.getMatrices().scale(this.fit, this.fit);
      context.getMatrices().translate((float)-cxm, (float)-cym);
      TextRenderer tr = tr();
      int rgb = this.rgb();
      int acc = accent();
      int OPA = 0xFF000000;

      // ---- Panel
      int radius = Math.max(0, Math.min(12, SettingsStyle.windowRadius));
      Round.shadow(context, this.x, this.y, W, H, radius, 14, 0x70000000);
      Round.rect(context, this.x, this.y, W, H, radius, panel());
      Round.outline(context, this.x, this.y, W, H, radius, SettingsStyle.overlay(0x24));

      // ---- Header: live color dot, title, subtitle, close
      Round.circle(context, this.x + P, this.y + 13, 12, OPA | rgb);
      Round.outline(context, this.x + P, this.y + 13, 12, 12, 6, SettingsStyle.overlay(0x50));
      int textX = this.x + P + 19;
      int textW = this.closeX() - 6 - textX;
      boolean hasSub = this.subtitle != null && !this.subtitle.isEmpty();
      GuiStyle.text(context, tr, tr.trimToWidth(this.title, textW), textX, hasSub ? this.y + 10 : this.y + 15, fg());
      if (hasSub) GuiStyle.text(context, tr, tr.trimToWidth(this.subtitle, textW), textX, this.y + 21, muted());
      int clx = this.closeX(), cly = this.y + 10;
      boolean xHov = GuiStyle.inRect(mx, my, clx, cly, 16, 16);
      Round.circle(context, clx, cly, 16, SettingsStyle.overlay(xHov ? 0x34 : 0x14));
      drawX(context, clx + 5, cly + 5, 6, xHov ? fg() : muted());

      // ---- Saturation / brightness area
      int svX = this.svX(), svY = this.svY();
      for (int i = 0; i < IW; i++) {
         context.fillGradient(svX + i, svY, svX + i + 1, svY + SV_H, OPA | hsvToRgb(this.hue, (float)i / (IW - 1), 1.0F), OPA);
      }

      // Round the corners: cover each with the panel and redraw a quarter disc in that corner's (near flat) color
      int sr = Math.min(5, cr() + 1);
      if (sr > 0) {
         int[] cc = {OPA | 0xFFFFFF, OPA | hsvToRgb(this.hue, 1.0F, 1.0F), OPA, OPA};
         int[][] at = {{svX, svY}, {svX + IW - sr, svY}, {svX, svY + SV_H - sr}, {svX + IW - sr, svY + SV_H - sr}};
         for (int k = 0; k < 4; k++) {
            context.fill(at[k][0], at[k][1], at[k][0] + sr, at[k][1] + sr, panel());
            int ox = k % 2 == 0 ? at[k][0] : at[k][0] - sr, oy = k < 2 ? at[k][1] : at[k][1] - sr;
            context.enableScissor(at[k][0], at[k][1], at[k][0] + sr, at[k][1] + sr);
            Round.circle(context, ox, oy, sr * 2, cc[k]);
            context.disableScissor();
         }
      }

      Round.outline(context, svX, svY, IW, SV_H, sr, SettingsStyle.overlay(0x1C));
      int cx = svX + Math.round(this.sat * (IW - 1));
      int cy = svY + Math.round((1.0F - this.val) * (SV_H - 1));
      int cd = this.draggingSv ? 14 : 12;
      Round.shadow(context, cx - cd / 2, cy - cd / 2, cd, cd, cd / 2, 3, 0x60000000);
      Round.circle(context, cx - cd / 2, cy - cd / 2, cd, 0xFFFFFFFF);
      Round.circle(context, cx - cd / 2 + 2, cy - cd / 2 + 2, cd - 4, OPA | rgb);

      // ---- Hue slider
      int hy = this.hueY();
      Round.circle(context, svX, hy, 8, OPA | 0xFF0000);
      Round.circle(context, svX + IW - 8, hy, 8, OPA | 0xFF0000);
      for (int i = 4; i < IW - 4; i++) {
         context.fill(svX + i, hy, svX + i + 1, hy + 8, OPA | hsvToRgb((i - 4.0F) / (IW - 8), 1.0F, 1.0F));
      }

      boolean hueHov = this.draggingHue || GuiStyle.inRect(mx, my, svX, hy - 4, IW, 16);
      this.knob(context, svX + 4 + Math.round(this.hue * (IW - 8)), hy + 4, hueHov, OPA | hsvToRgb(this.hue, 1.0F, 1.0F), false);

      // ---- Opacity slider over a checkerboard
      int ay = this.alphaY();
      Round.circle(context, svX, ay, 8, checkerA());
      Round.circle(context, svX + IW - 8, ay, 8, OPA | rgb);
      for (int i = 4; i < IW - 4; i += 4) {
         int e = Math.min(svX + i + 4, svX + IW - 4);
         context.fill(svX + i, ay, e, ay + 4, (i / 4) % 2 == 0 ? checkerA() : checkerB());
         context.fill(svX + i, ay + 4, e, ay + 8, (i / 4) % 2 == 0 ? checkerB() : checkerA());
      }

      for (int i = 4; i < IW - 4; i++) {
         int a = Math.round((i - 4.0F) / (IW - 9) * 255.0F);
         context.fill(svX + i, ay, svX + i + 1, ay + 8, a << 24 | rgb);
      }

      boolean alphaHov = this.draggingAlpha || GuiStyle.inRect(mx, my, svX, ay - 4, IW, 16);
      this.knob(context, svX + 4 + Math.round(this.alpha / 255.0F * (IW - 8)), ay + 4, alphaHov, this.alpha << 24 | rgb, true);

      // ---- Before / after preview + fields
      int fy = this.fieldY();
      int r = cr();
      int px = this.x + P;
      Round.rect(context, px, fy, PREVIEW_W, 18, r, OPA | rgb);
      int half = PREVIEW_W / 2;
      Round.rect(context, px, fy, half, 18, r, OPA | this.initialArgb);
      context.fill(px + half - r, fy, px + half, fy + 18, OPA | this.initialArgb);
      Round.outline(context, px, fy, PREVIEW_W, 18, r, SettingsStyle.overlay(GuiStyle.inRect(mx, my, px, fy, half, 18) ? 0x80 : 0x30));
      String hex = String.format("%02X%02X%02X", rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
      this.field(context, F_HEX, "#", hex, mx, my);
      this.field(context, F_R, "R", String.valueOf(rgb >> 16 & 0xFF), mx, my);
      this.field(context, F_G, "G", String.valueOf(rgb >> 8 & 0xFF), mx, my);
      this.field(context, F_B, "B", String.valueOf(rgb & 0xFF), mx, my);
      this.field(context, F_A, "A", String.valueOf(this.alpha), mx, my);

      // ---- Swatches: theme + presets, then recent colors
      for (int row = 0; row < 2; row++) {
         int sy = this.swatchY(row);
         for (int i = 0; i < SWATCHES; i++) {
            int sx = this.swatchX(i);
            Integer c = this.swatch(row, i);
            if (c == null) {
               Round.outline(context, sx + 1, sy + 1, 14, 14, 7, SettingsStyle.overlay(0x22));
               continue;
            }

            boolean hov = GuiStyle.inRect(mx, my, sx, sy, 16, 16);
            boolean sel = (c & 0xFFFFFF) == rgb;
            if (sel || hov) Round.outline(context, sx - 2, sy - 2, 20, 20, 10, sel ? fg() : SettingsStyle.overlay(0x70));
            Round.circle(context, sx, sy, 16, OPA | c);
            if ((SettingsStyle.luma(c & 0xFFFFFF) > 200) != SettingsStyle.lightBg()) continue;
            // Swatches the same tone as the window get a thin edge so they don't vanish
            Round.outline(context, sx, sy, 16, 16, 8, SettingsStyle.overlay(0x30));
         }
      }

      // ---- Cancel / Apply
      int by = this.buttonY();
      int br = SettingsStyle.controlRadius <= 0 ? 0 : Math.min(10, cr() + 3);
      boolean cHov = GuiStyle.inRect(mx, my, px, by, 80, 20);
      Round.rect(context, px, by, 80, 20, br, SettingsStyle.overlay(cHov ? 0x2E : 0x16));
      GuiStyle.textCentered(context, tr, "Cancel", px + 40, by + 6, fg());
      int ax = px + 88, aw = IW - 88;
      boolean aHov = GuiStyle.inRect(mx, my, ax, by, aw, 20);
      int accFill = aHov ? GuiStyle.blend(acc, 0xFFFFFF, 0.14F) : acc;
      if (aHov) Round.shadow(context, ax, by, aw, 20, br, 6, 0x50000000 | acc);
      Round.rect(context, ax, by, aw, 20, br, OPA | accFill);
      // No shadow on the accent fill: a shadow under dark text there looks smeared
      context.drawText(tr, "Apply", ax + (aw - tr.getWidth("Apply")) / 2, by + 6, onAccent(accFill), false);
      context.getMatrices().popMatrix();
   }

   /** Theme color then presets on row 0, recent colors on row 1; null for an empty recent slot. */
   private Integer swatch(int row, int i) {
      if (row == 0) return i == 0 ? 0xFF000000 | accent() : PRESETS[i - 1];
      return i < RECENT.size() ? RECENT.get(i) : null;
   }

   private void knob(DrawContext c, int cx, int cy, boolean big, int inner, boolean checker) {
      int d = big ? 16 : 14;
      int x0 = cx - d / 2, y0 = cy - d / 2;
      Round.shadow(c, x0, y0, d, d, d / 2, 3, 0x60000000);
      Round.circle(c, x0, y0, d, 0xFFFFFFFF);
      if (checker) Round.circle(c, x0 + 3, y0 + 3, d - 6, checkerB());
      Round.circle(c, x0 + 3, y0 + 3, d - 6, inner);
   }

   private void field(DrawContext context, int id, String label, String value, int mx, int my) {
      TextRenderer tr = tr();
      int fx = this.fieldX(id), fy = this.fieldY(), fw = this.fieldW(id), r = cr();
      boolean focused = this.focusedField == id;
      boolean hov = GuiStyle.inRect(mx, my, fx, fy, fw, 18);
      Round.rect(context, fx, fy, fw, 18, r, SettingsStyle.overlay(focused ? 0x1A : 0x10));
      Round.outline(context, fx, fy, fw, 18, r, focused ? 0xFF000000 | accent() : SettingsStyle.overlay(hov ? 0x48 : 0x1E));
      // Caption under the field; HEX also keeps its # inside
      String cap = id == F_HEX ? "HEX" : label;
      GuiStyle.textCentered(context, tr, cap, fx + fw / 2, fy + 22, muted());
      if (id == F_HEX) GuiStyle.text(context, tr, "#", fx + 5, fy + 5, muted());
      String shown = focused ? this.fieldText : value;
      int tw = tr.getWidth(shown);
      int tx = id == F_HEX ? fx + 5 + tr.getWidth("#") + 2 : fx + (fw - tw) / 2;
      if (focused && this.fieldFresh && !shown.isEmpty()) context.fill(tx - 1, fy + 3, tx + tw + 1, fy + 15, 0x60000000 | accent());
      GuiStyle.text(context, tr, shown, tx, fy + 5, fg());
      if (focused && !this.fieldFresh && System.currentTimeMillis() / 500L % 2L == 0L) context.fill(tx + tw + 1, fy + 4, tx + tw + 2, fy + 14, fg());
   }

   /** Small diagonal cross, s GUI pixels wide. */
   private static void drawX(DrawContext c, int x, int y, int s, int argb) {
      for (int i = 0; i < s; i++) {
         c.fill(x + i, y + i, x + i + 1, y + i + 1, argb);
         c.fill(x + s - 1 - i, y + i, x + s - i, y + i + 1, argb);
      }
   }

   // ================= Input =================

   /** Returns true when the click was consumed by the modal (it always is while the modal is open). */
   public boolean mouseClicked(Click click) {
      if (!this.open) return false;
      double mx = this.ux(click.x());
      double my = this.uy(click.y());
      boolean inside = mx >= this.x && mx <= this.x + W && my >= this.y && my <= this.y + H;
      if (!inside) {
         // Clicking the dimmed backdrop closes the picker without applying
         if (click.button() == 0) this.open = false;
         return true;
      }

      if (click.button() != 0) return true;
      if (GuiStyle.inRect(mx, my, this.closeX(), this.y + 10, 16, 16)) {
         this.open = false;
         return true;
      }

      int svX = this.svX();
      this.focus(F_NONE);
      if (GuiStyle.inRect(mx, my, svX - 2, this.svY() - 2, IW + 4, SV_H + 4)) {
         this.draggingSv = true;
         this.applySv(mx, my);
         return true;
      }

      if (GuiStyle.inRect(mx, my, svX - 4, this.hueY() - 5, IW + 8, 18)) {
         this.draggingHue = true;
         this.applyHue(mx);
         return true;
      }

      if (GuiStyle.inRect(mx, my, svX - 4, this.alphaY() - 5, IW + 8, 18)) {
         this.draggingAlpha = true;
         this.applyAlpha(mx);
         return true;
      }

      int fy = this.fieldY();
      if (GuiStyle.inRect(mx, my, svX, fy, PREVIEW_W / 2, 18)) {
         this.setArgb(this.initialArgb, false);
         return true;
      }

      for (int i = F_HEX; i <= F_A; i++) {
         if (GuiStyle.inRect(mx, my, this.fieldX(i), fy, this.fieldW(i), 18)) {
            this.focus(i);
            return true;
         }
      }

      for (int row = 0; row < 2; row++) {
         for (int i = 0; i < SWATCHES; i++) {
            Integer c = this.swatch(row, i);
            if (c != null && GuiStyle.inRect(mx, my, this.swatchX(i) - 2, this.swatchY(row) - 2, 20, 20)) {
               this.setArgb(c, row == 0);
               return true;
            }
         }
      }

      int by = this.buttonY();
      if (GuiStyle.inRect(mx, my, svX, by, 80, 20)) {
         this.open = false;
         return true;
      }

      if (GuiStyle.inRect(mx, my, svX + 88, by, IW - 88, 20)) this.apply();
      return true;
   }

   private void apply() {
      int argb = this.currentArgb();
      RECENT.removeIf(c -> (c & 0xFFFFFF) == (argb & 0xFFFFFF));
      RECENT.add(0, argb);
      while (RECENT.size() > SWATCHES) RECENT.remove(RECENT.size() - 1);
      this.open = false;
      if (this.onApply != null) this.onApply.onApply(argb);
   }

   public boolean mouseDragged(Click click) {
      if (!this.open) return false;
      double mx = this.ux(click.x());
      double my = this.uy(click.y());
      if (this.draggingSv) this.applySv(mx, my);
      if (this.draggingHue) this.applyHue(mx);
      if (this.draggingAlpha) this.applyAlpha(mx);
      return this.draggingSv || this.draggingHue || this.draggingAlpha;
   }

   public void mouseReleased() {
      this.draggingSv = false;
      this.draggingHue = false;
      this.draggingAlpha = false;
   }

   private void focus(int id) {
      if (this.focusedField != F_NONE && id != this.focusedField) this.commitField();
      this.focusedField = id;
      this.fieldFresh = true;
      int rgb = this.rgb();
      this.fieldText = switch (id) {
         case F_HEX -> String.format("%02X%02X%02X", rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF);
         case F_R -> String.valueOf(rgb >> 16 & 0xFF);
         case F_G -> String.valueOf(rgb >> 8 & 0xFF);
         case F_B -> String.valueOf(rgb & 0xFF);
         case F_A -> String.valueOf(this.alpha);
         default -> "";
      };
   }

   public boolean charTyped(CharInput input) {
      if (!this.open) return false;
      if (this.focusedField == F_NONE) return true;
      int cp = input.codepoint();
      if (Character.isISOControl(cp) || cp == '#') return true;
      char ch = Character.toChars(cp)[0];
      boolean hex = this.focusedField == F_HEX;
      if (hex ? Character.digit(ch, 16) < 0 : !Character.isDigit(ch)) return true;
      if (this.fieldFresh) this.fieldText = "";
      this.fieldFresh = false;
      if (this.fieldText.length() < (hex ? 8 : 3)) {
         this.fieldText += Character.toUpperCase(ch);
         this.commitField();
      }

      return true;
   }

   public boolean keyPressed(KeyInput input) {
      if (!this.open) return false;
      int k = input.key();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (input.hasCtrlOrCmd() && k == 67) {
         int rgb = this.rgb();
         mc.keyboard.setClipboard(this.alpha < 255 ? String.format("#%08X", this.currentArgb()) : String.format("#%06X", rgb));
         return true;
      }

      if (input.hasCtrlOrCmd() && k == 86) {
         Integer c = parse(mc.keyboard.getClipboard());
         if (c != null) {
            this.setArgb(c, (c >>> 24) == 0);
            this.focus(F_NONE);
         }

         return true;
      }

      if (this.focusedField == F_NONE) {
         if (k == 256) this.open = false;
         if (k == 257 || k == 335) this.apply();
         return true;
      }

      if (k == 256) {
         this.focusedField = F_NONE;
      } else if (k == 259) {
         if (this.fieldFresh) this.fieldText = "";
         else if (!this.fieldText.isEmpty()) this.fieldText = this.fieldText.substring(0, this.fieldText.length() - 1);
         this.fieldFresh = false;
         this.commitField();
      } else if (k == 257 || k == 335) {
         this.commitField();
         this.focusedField = F_NONE;
      } else if (k == 258) {
         this.focus((this.focusedField + (input.hasShift() ? 4 : 1)) % 5);
      }

      return true;
   }

   /** "#RRGGBB", "#AARRGGBB", "0x..", or "r, g, b" — null when it isn't a color. */
   static Integer parse(String s) {
      if (s == null) return null;
      s = s.trim();
      try {
         if (s.contains(",")) {
            String[] p = s.replaceAll("[^0-9,]", "").split(",");
            if (p.length < 3) return null;
            int argb = Integer.parseInt(p[0]) << 16 | Integer.parseInt(p[1]) << 8 | Integer.parseInt(p[2]);
            int a = p.length > 3 ? Integer.parseInt(p[3]) : 0;
            return Math.max(0, Math.min(255, a)) << 24 | argb & 0xFFFFFF;
         }

         s = s.replace("#", "");
         if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
         if (s.length() == 6) return (int)Long.parseLong(s, 16) & 0xFFFFFF;
         if (s.length() == 8) return (int)Long.parseLong(s, 16);
      } catch (NumberFormatException ignored) {
      }

      return null;
   }

   private void commitField() {
      try {
         if (this.focusedField == F_HEX) {
            if (this.fieldText.length() == 6) this.setArgb((int)Long.parseLong(this.fieldText, 16), true);
            if (this.fieldText.length() == 8) this.setArgb((int)Long.parseLong(this.fieldText, 16), false);
         } else if (this.focusedField != F_NONE && !this.fieldText.isEmpty()) {
            int v = Math.max(0, Math.min(255, Integer.parseInt(this.fieldText)));
            int rgb = this.rgb();
            switch (this.focusedField) {
               case F_R -> this.setRgb(v << 16 | rgb & 0x00FFFF);
               case F_G -> this.setRgb(rgb & 0xFF00FF | v << 8);
               case F_B -> this.setRgb(rgb & 0xFFFF00 | v);
               case F_A -> this.alpha = v;
               default -> {
               }
            }
         }
      } catch (NumberFormatException ignored) {
      }
   }

   private void applySv(double mx, double my) {
      this.sat = (float)Math.max(0.0, Math.min(1.0, (mx - this.svX()) / (IW - 1)));
      this.val = 1.0F - (float)Math.max(0.0, Math.min(1.0, (my - this.svY()) / (SV_H - 1)));
   }

   private void applyHue(double mx) {
      // Stop just short of 1 so the far right stays red-magenta instead of wrapping to the left end
      this.hue = (float)Math.max(0.0, Math.min(0.9999, (mx - this.svX() - 4) / (IW - 8)));
   }

   private void applyAlpha(double mx) {
      this.alpha = (int)Math.round(Math.max(0.0, Math.min(1.0, (mx - this.svX() - 4) / (IW - 8))) * 255.0);
   }

   public boolean isOpen() {
      return this.open;
   }
}
