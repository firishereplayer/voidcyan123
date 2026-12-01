package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.EffectStyles;
import java.util.function.Consumer;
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
import org.lwjgl.glfw.GLFW;

/** Grid of image tiles so a style can be picked by how it actually looks; scrolls when there are too many to fit. */
public class ImagePickerScreen extends Screen {
   private static final int COLS = 3;
   private static final int CELL = 112;
   private static final int MIN_CELL = 80;
   private static final int GAP = 10;
   private static final int TOP = 42;

   private int cols = COLS;
   private int cell = CELL;
   private double scroll;

   private final Screen parent;
   private final String heading;
   private final EffectStyles.Style[] styles;
   private final Supplier<Integer> current;
   private final Consumer<Integer> onPick;
   /** ARGB tint for white-mask styles (circles); null keeps the image's own colors. */
   private final Supplier<Integer> tint;
   /** Style index whose tint is user-chosen via right click (-1 = none). */
   private int colorStyle = -1;
   private Supplier<Integer> colorGet;
   private Consumer<Integer> colorSet;
   private ColorPickerModal picker;

   public ImagePickerScreen(Screen parent, String heading, EffectStyles.Style[] styles, Supplier<Integer> current, Consumer<Integer> onPick, Supplier<Integer> tint) {
      super(Text.literal(heading));
      this.parent = parent;
      this.heading = heading;
      this.styles = styles;
      this.current = current;
      this.onPick = onPick;
      this.tint = tint;
   }

   /** Lets the given style be recoloured by right-clicking its tile. */
   public ImagePickerScreen withCustomColor(int styleIndex, Supplier<Integer> get, Consumer<Integer> set) {
      this.colorStyle = styleIndex;
      this.colorGet = get;
      this.colorSet = set;
      return this;
   }

   /** Picks the biggest tiles (and as many columns as fit) that show every style; if none do, the grid scrolls. */
   private void layout() {
      int availW = this.width - 32;
      int availH = this.height - TOP - 8;
      for (int c = CELL; c >= MIN_CELL; c -= 8) {
         this.cell = c;
         this.cols = Math.max(COLS, Math.min(this.styles.length, (availW + GAP) / (c + GAP)));
         if (this.contentHeight() <= availH) break;
      }
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll()));
   }

   private int rows() {
      return (this.styles.length + this.cols - 1) / this.cols;
   }

   private int contentHeight() {
      return this.rows() * (this.cell + GAP) - GAP;
   }

   private double maxScroll() {
      return Math.max(0, this.contentHeight() - (this.height - TOP - 8));
   }

   private int gridX() {
      return (this.width - (this.cols * this.cell + (this.cols - 1) * GAP)) / 2;
   }

   private int gridY() {
      if (this.maxScroll() > 0.0) return TOP - (int)this.scroll;
      return Math.max(TOP, (this.height - this.contentHeight()) / 2 + 6);
   }

   private int tileX(int i) {
      return this.gridX() + (i % this.cols) * (this.cell + GAP);
   }

   private int tileY(int i) {
      return this.gridY() + (i / this.cols) * (this.cell + GAP);
   }

   /** Tile under the mouse, or -1 (tiles scrolled up under the heading don't count). */
   private int tileAt(double mx, double my) {
      if (my < TOP - 2) return -1;
      for (int i = 0; i < this.styles.length; i++) {
         if (GuiStyle.inRect(mx, my, this.tileX(i), this.tileY(i), this.cell, this.cell)) return i;
      }
      return -1;
   }

   @Override
   protected void init() {
      this.layout();
      int sel = this.current.get();
      if (sel >= 0 && sel < this.styles.length && this.maxScroll() > 0.0) {
         this.scroll = 0.0;
         this.scroll = Math.max(0.0, Math.min(this.maxScroll(), this.tileY(sel) - TOP - (this.height - TOP - this.cell) / 2.0));
      }
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      context.fill(0, 0, this.width, this.height, 0xC0080A10);
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      int accent = VoidCyanClient.getPrimaryColor();
      GuiStyle.textCentered(context, tr, this.heading, this.width / 2, 18, accent | 0xFF000000);
      GuiStyle.textCentered(context, tr, this.colorStyle >= 0 ? "Click a style to select it  -  Right click the shard for a custom color  -  Esc to go back" : "Click a style to select it  -  Esc to go back", this.width / 2, 30, 0xFF8A93A6);
      int selected = this.current.get();
      int hovered = this.tileAt(mouseX, mouseY);
      final int CELL = this.cell;
      context.enableScissor(0, TOP - 2, this.width, this.height);
      for (int i = 0; i < this.styles.length; i++) {
         int cx = this.tileX(i);
         int cy = this.tileY(i);
         if (cy + CELL < TOP - 2 || cy > this.height) continue;
         boolean hover = i == hovered;
         boolean sel = i == selected;
         context.fill(cx, cy, cx + CELL, cy + CELL, hover ? 0xFF1B2230 : 0xFF11151E);
         int border = sel ? (accent | 0xFF000000) : hover ? 0xFF3A4458 : 0xFF222A38;
         context.fill(cx, cy, cx + CELL, cy + 1, border);
         context.fill(cx, cy + CELL - 1, cx + CELL, cy + CELL, border);
         context.fill(cx, cy, cx + 1, cy + CELL, border);
         context.fill(cx + CELL - 1, cy, cx + CELL, cy + CELL, border);
         if (sel) {
            context.fill(cx + 1, cy + 1, cx + CELL - 1, cy + 3, accent | 0xFF000000);
         }

         EffectStyles.Style s = this.styles[i];
         int box = CELL - 30;
         float scale = Math.min((float)box / s.width(), (float)box / s.height());
         int dw = Math.max(1, (int)(s.width() * scale));
         int dh = Math.max(1, (int)(s.height() * scale));
         int dx = cx + (CELL - dw) / 2;
         int dy = cy + 8 + (box - dh) / 2;
         int color = i == this.colorStyle ? (this.colorGet.get() | 0xFF000000) : this.tint != null ? (this.tint.get() | 0xFF000000) : 0xFFFFFFFF;
         context.drawTexture(RenderPipelines.GUI_TEXTURED, s.texture(), dx, dy, 0.0F, 0.0F, dw, dh, s.width(), s.height(), s.width(), s.height(), color);
         GuiStyle.textCentered(context, tr, s.name(), cx + CELL / 2, cy + CELL - 16, sel ? (accent | 0xFF000000) : 0xFFC8CEDA);
      }
      context.disableScissor();
      double max = this.maxScroll();
      if (max > 0.0) {
         int trackTop = TOP;
         int trackH = this.height - TOP - 8;
         int barH = Math.max(20, (int)(trackH * (double)trackH / (trackH + max)));
         int barY = trackTop + (int)((trackH - barH) * (this.scroll / max));
         int bx = this.gridX() + this.cols * (CELL + GAP) - GAP + 8;
         context.fill(bx, trackTop, bx + 3, trackTop + trackH, 0x40FFFFFF);
         context.fill(bx, barY, bx + 3, barY + barH, accent | 0xFF000000);
      }
      if (this.picker != null) {
         if (!this.picker.isOpen()) this.picker = null;
         else this.picker.render(context, mouseX, mouseY, this.width, this.height);
      }
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.picker != null) {
         boolean c = this.picker.mouseClicked(click);
         if (!this.picker.isOpen()) {
            this.picker = null;
            VoidCyanClient.saveConfig();
         }
         if (c) return true;
      }

      if (click.button() == 1 && this.colorStyle >= 0) {
         if (this.tileAt(click.x(), click.y()) == this.colorStyle) {
            this.picker = new ColorPickerModal(this.width / 2, this.height / 2, this.colorGet.get() | 0xFF000000, "Shard color", "", argb -> this.colorSet.accept(argb & 0xFFFFFF));
            return true;
         }
      }

      if (click.button() == 0) {
         int i = this.tileAt(click.x(), click.y());
         if (i >= 0) {
            this.onPick.accept(i);
            VoidCyanClient.saveConfig();
            return true;
         }
      }

      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (this.picker != null && this.picker.keyPressed(input)) {
         if (!this.picker.isOpen()) this.picker = null;
         return true;
      }

      if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
         this.client.setScreen(this.parent);
         return true;
      }

      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(CharInput input) {
      return this.picker != null && this.picker.charTyped(input) || super.charTyped(input);
   }

   @Override
   public boolean mouseDragged(Click click, double dx, double dy) {
      return this.picker != null && this.picker.mouseDragged(click) || super.mouseDragged(click, dx, dy);
   }

   @Override
   public boolean mouseReleased(Click click) {
      if (this.picker != null) this.picker.mouseReleased();
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.picker != null) return true;
      double max = this.maxScroll();
      if (max <= 0.0) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      this.scroll = Math.max(0.0, Math.min(max, this.scroll - verticalAmount * (this.cell + GAP) * 0.5));
      return true;
   }

   @Override
   public boolean shouldPause() {
      return false;
   }
}
