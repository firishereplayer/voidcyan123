package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.GuiScaleManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * GUI Customizer, "Side Preview" mode: a live copy of the main GUI on the left (click a part to edit it) and the customizer
 * panel on the right. Draws in the main GUI's logical space so the panel is the same size as in the right-click mode.
 */
public class GuiCustomizerScreen extends Screen implements GuiCustomizerPanel.Host {
   private static final int MARGIN = 12;
   private final Screen parent;
   private final ClickGuiScreen preview;
   private final GuiCustomizerPanel panel;
   private ColorPickerModal picker;
   /** Preview area (logical) and the transform that puts the preview's window in it. */
   private int ax, ay, aw, ah;
   private float zoom = -1.0F, tx, ty;
   private int hovered = -1;

   public GuiCustomizerScreen(Screen parent, int part) {
      super(Text.literal("GUI Customizer"));
      this.parent = parent;
      this.preview = new ClickGuiScreen(this);
      this.panel = new GuiCustomizerPanel(this, Math.max(0, part));
   }

   @Override
   protected void init() {
      super.init();
      this.preview.init(this.width, this.height);
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      com.voidcyan.client.menu.MainMenu.drawBehindGui(context, () -> this.renderPanoramaBackground(context, deltaTicks));
      this.applyBlur(context);
      context.fill(0, 0, this.width, this.height, 0xB0050609);
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      GuiScaleManager.update(this.client);
      int lw = GuiScaleManager.logicalWidth(this.client), lh = GuiScaleManager.logicalHeight(this.client);
      float rs = GuiScaleManager.renderScale();
      int mx = (int)GuiScaleManager.toLogical(mouseX), my = (int)GuiScaleManager.toLogical(mouseY);
      context.getMatrices().pushMatrix();
      context.getMatrices().scale(rs, rs);
      int acc = GuiLook.accent() & 0xFFFFFF;

      int pw = GuiCustomizerPanel.W;
      int px = lw - pw - MARGIN;
      this.ax = MARGIN;
      this.ay = MARGIN;
      this.aw = px - MARGIN - this.ax;
      this.ah = lh - this.ay - MARGIN - 26;

      // Frame
      Round.shadow(context, this.ax, this.ay, this.aw, this.ah, 10, 10, 0x70000000);
      Round.rect(context, this.ax, this.ay, this.aw, this.ah, 10, 0xFF0A0B0F);
      // Zoom so the preview's window (plus a little room) fills the frame; eases when the window changes size
      int[] win = GuiParts.rect(GuiParts.WINDOW);
      float wx = win != null ? win[0] : 0, wy = win != null ? win[1] : 0, ww = win != null ? win[2] : lw, wh = win != null ? win[3] : lh;
      float want = Math.min(1.0F, Math.min((this.aw - 28) / Math.max(1.0F, ww), (this.ah - 28) / Math.max(1.0F, wh)));
      float wantX = this.ax + this.aw / 2.0F - (wx + ww / 2.0F) * want, wantY = this.ay + this.ah / 2.0F - (wy + wh / 2.0F) * want;
      if (this.zoom < 0.0F || win == null) {
         this.zoom = want;
         this.tx = wantX;
         this.ty = wantY;
      } else {
         this.zoom += (want - this.zoom) * 0.3F;
         this.tx += (wantX - this.tx) * 0.3F;
         this.ty += (wantY - this.ty) * 0.3F;
      }

      // The real GUI, drawn small: preview logical point P lands at (tx, ty) + zoom * P
      float k = this.zoom;
      boolean overPreview = GuiStyle.inRect(mx, my, this.ax, this.ay, this.aw, this.ah) && (this.picker == null || !this.picker.isOpen());
      double pmx = (mx - this.tx) / k, pmy = (my - this.ty) / k;
      context.enableScissor(this.ax + 1, this.ay + 1, this.ax + this.aw - 1, this.ay + this.ah - 1);
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(this.tx, this.ty);
      context.getMatrices().scale(k / rs, k / rs);
      GuiParts.beginFrame();
      ClickGuiScreen.previewing = true;
      try {
         int fake = overPreview ? 1 : -100000;
         this.preview.render(context, overPreview ? (int)Math.round(pmx * rs) : fake, overPreview ? (int)Math.round(pmy * rs) : fake, deltaTicks);
      } finally {
         ClickGuiScreen.previewing = false;
      }
      // Hover and selection outlines, in the preview's space
      context.getMatrices().scale(rs, rs);
      this.hovered = overPreview ? GuiParts.at(pmx, pmy) : -1;
      if (this.hovered >= 0 && this.hovered != this.panel.part) GuiParts.highlight(context, this.textRenderer, this.hovered, 0xA0FFFFFF, true);
      GuiParts.highlight(context, this.textRenderer, this.panel.part, 0xFF000000 | acc, true);
      context.getMatrices().popMatrix();
      context.disableScissor();
      Round.outline(context, this.ax, this.ay, this.aw, this.ah, 10, 0x26FFFFFF);

      // Under the preview (the top left belongs to the HUD's client name): what it is, and the editor mode
      int fy = this.ay + this.ah + 5;
      context.drawText(this.textRenderer, Text.literal("Live Preview"), this.ax + 2, fy, 0xFF000000 | acc, false);
      int lx = this.ax + 2 + this.textRenderer.getWidth("Live Preview") + 8;
      context.drawText(this.textRenderer, Text.literal("Click any part to edit it. Scroll to move the module list."), lx, fy, 0xFFB4B8C4, false);
      String mode = "Mode: Side Preview  (switch to Right-Click Panel in the Editor tab)";
      context.drawText(this.textRenderer, Text.literal(mode), this.ax + 2, fy + 11, 0xFF6B7080, false);

      this.panel.render(context, this.textRenderer, this.picker != null ? -1000 : mx, this.picker != null ? -1000 : my, px, MARGIN, pw, lh - MARGIN * 2);

      if (this.picker != null) {
         if (!this.picker.isOpen()) this.picker = null;
         else this.picker.render(context, mx, my, lw, lh);
      }
      context.getMatrices().popMatrix();
   }

   // ================= Host =================

   @Override
   public void openPicker(ColorPickerModal picker) {
      this.picker = picker;
   }

   @Override
   public void closeCustomizer() {
      this.close();
   }

   @Override
   public void openFullEditor() {
      VoidCyanClient.saveConfig();
      this.client.setScreen(new GuiLookScreen(this));
   }

   @Override
   public void close() {
      VoidCyanClient.saveConfig();
      this.client.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.preview.removed();
      super.removed();
   }

   // ================= Input =================

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      GuiScaleManager.update(this.client);
      if (this.picker != null) {
         boolean used = this.picker.mouseClicked(GuiScaleManager.toLogical(click));
         if (!this.picker.isOpen()) this.picker = null;
         if (used) return true;
      }
      double mx = GuiScaleManager.toLogical(click.x()), my = GuiScaleManager.toLogical(click.y());
      if (this.panel.mouseClicked(mx, my, click.button())) return true;
      if (GuiStyle.inRect(mx, my, this.ax, this.ay, this.aw, this.ah) && this.zoom > 0.0F) {
         int p = GuiParts.at((mx - this.tx) / this.zoom, (my - this.ty) / this.zoom);
         if (p >= 0) this.panel.select(p);
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      GuiScaleManager.update(this.client);
      if (this.picker != null && this.picker.mouseDragged(GuiScaleManager.toLogical(click))) return true;
      if (this.panel.mouseDragged(GuiScaleManager.toLogical(click.x()), GuiScaleManager.toLogical(click.y()))) return true;
      return super.mouseDragged(click, offsetX, offsetY);
   }

   @Override
   public boolean mouseReleased(Click click) {
      if (this.picker != null) {
         this.picker.mouseReleased();
         if (!this.picker.isOpen()) this.picker = null;
      }
      this.panel.mouseReleased();
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.picker != null) return true;
      GuiScaleManager.update(this.client);
      double mx = GuiScaleManager.toLogical(mouseX), my = GuiScaleManager.toLogical(mouseY);
      if (this.panel.mouseScrolled(mx, my, verticalAmount)) return true;
      if (GuiStyle.inRect(mx, my, this.ax, this.ay, this.aw, this.ah) && this.zoom > 0.0F) {
         // The preview takes vanilla-space coordinates (it converts them itself)
         float rs = GuiScaleManager.renderScale();
         this.preview.mouseScrolled((mx - this.tx) / this.zoom * rs, (my - this.ty) / this.zoom * rs, horizontalAmount, verticalAmount);
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (this.picker != null && this.picker.keyPressed(input)) {
         if (!this.picker.isOpen()) this.picker = null;
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(CharInput input) {
      if (this.picker != null && this.picker.charTyped(input)) {
         if (!this.picker.isOpen()) this.picker = null;
         return true;
      }
      return super.charTyped(input);
   }
}
