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
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Grid of image tiles so a style can be picked by how it actually looks. */
public class ImagePickerScreen extends Screen {
   private static final int COLS = 3;
   private static final int CELL = 112;
   private static final int GAP = 10;

   private final Screen parent;
   private final String heading;
   private final EffectStyles.Style[] styles;
   private final Supplier<Integer> current;
   private final Consumer<Integer> onPick;
   /** ARGB tint for white-mask styles (circles); null keeps the image's own colors. */
   private final Supplier<Integer> tint;

   public ImagePickerScreen(Screen parent, String heading, EffectStyles.Style[] styles, Supplier<Integer> current, Consumer<Integer> onPick, Supplier<Integer> tint) {
      super(Text.literal(heading));
      this.parent = parent;
      this.heading = heading;
      this.styles = styles;
      this.current = current;
      this.onPick = onPick;
      this.tint = tint;
   }

   private int gridX() {
      return (this.width - (COLS * CELL + (COLS - 1) * GAP)) / 2;
   }

   private int gridY() {
      return Math.max(40, (this.height - rows() * (CELL + GAP)) / 2 + 6);
   }

   private int rows() {
      return (this.styles.length + COLS - 1) / COLS;
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      context.fill(0, 0, this.width, this.height, 0xC0080A10);
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      int accent = VoidCyanClient.getPrimaryColor();
      GuiStyle.textCentered(context, tr, this.heading, this.width / 2, 18, accent | 0xFF000000);
      GuiStyle.textCentered(context, tr, "Click a style to select it  -  Esc to go back", this.width / 2, 30, 0xFF8A93A6);
      int gx = this.gridX();
      int gy = this.gridY();
      int selected = this.current.get();
      for (int i = 0; i < this.styles.length; i++) {
         int cx = gx + (i % COLS) * (CELL + GAP);
         int cy = gy + (i / COLS) * (CELL + GAP);
         boolean hover = GuiStyle.inRect(mouseX, mouseY, cx, cy, CELL, CELL);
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
         int color = this.tint != null ? (this.tint.get() | 0xFF000000) : 0xFFFFFFFF;
         context.drawTexture(RenderPipelines.GUI_TEXTURED, s.texture(), dx, dy, 0.0F, 0.0F, dw, dh, s.width(), s.height(), s.width(), s.height(), color);
         GuiStyle.textCentered(context, tr, s.name(), cx + CELL / 2, cy + CELL - 16, sel ? (accent | 0xFF000000) : 0xFFC8CEDA);
      }
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0) {
         int gx = this.gridX();
         int gy = this.gridY();
         for (int i = 0; i < this.styles.length; i++) {
            int cx = gx + (i % COLS) * (CELL + GAP);
            int cy = gy + (i / COLS) * (CELL + GAP);
            if (GuiStyle.inRect(click.x(), click.y(), cx, cy, CELL, CELL)) {
               this.onPick.accept(i);
               VoidCyanClient.saveConfig();
               return true;
            }
         }
      }

      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
         this.client.setScreen(this.parent);
         return true;
      }

      return super.keyPressed(input);
   }

   @Override
   public boolean shouldPause() {
      return false;
   }
}
