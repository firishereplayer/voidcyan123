package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CrosshairPixels;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Draw your own crosshair: left click/drag paints, right click/drag erases, Mirror paints all four quadrants at once. */
public class CrosshairEditorScreen extends Screen {
   private static final int N = CrosshairPixels.SIZE;
   private static boolean mirror = true;
   private final Screen parent;
   private int cell = 12;
   private int gridX;
   private int gridY;
   private int paintMode = -1;
   private final String title;
   private final java.util.function.Supplier<String> get;
   private final java.util.function.Consumer<String> set;
   private final java.util.function.IntSupplier rgb;
   private final String defaultPixels;

   /** The main crosshair (used by the Custom style). */
   public CrosshairEditorScreen(Screen parent) {
      this(parent, "Draw Crosshair", () -> VoidCyanClient.crosshairPixels, v -> VoidCyanClient.crosshairPixels = v,
         () -> VoidCyanClient.crosshairRed << 16 | VoidCyanClient.crosshairGreen << 8 | VoidCyanClient.crosshairBlue, CrosshairPixels.defaultPattern());
   }

   /** Any crosshair drawing (the target ones keep their own): title, the drawing, its color, and what Reset goes back to. */
   public CrosshairEditorScreen(Screen parent, String title, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set,
      java.util.function.IntSupplier rgb, String defaultPixels) {
      super(Text.literal(title));
      this.parent = parent;
      this.title = title;
      this.get = get;
      this.set = set;
      this.rgb = rgb;
      this.defaultPixels = defaultPixels;
   }

   private int color() {
      return 0xFF000000 | this.rgb.getAsInt() & 0xFFFFFF;
   }

   private void layout() {
      this.cell = Math.max(6, Math.min(16, (this.height - 90) / N));
      int gridSize = this.cell * N;
      this.gridX = this.width / 2 - gridSize / 2 - 70;
      this.gridY = (this.height - gridSize) / 2 + 6;
   }

   /** Button rects: {x, y, w, h} for Mirror, Clear, Reset, Done. */
   private int[] button(int i) {
      int bx = this.gridX + this.cell * N + 24;
      return new int[]{bx, this.gridY + 70 + i * 26, 120, 20};
   }

   private static final String[] BUTTONS = {"Mirror", "Clear", "Reset", "Done"};

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      // No renderBackground(): vanilla blurs once per frame on 1.21.11 and a second call throws.
      c.fillGradient(0, 0, this.width, this.height, 0xE0100A18, 0xC0150F20);
      this.layout();
      int accent = VoidCyanClient.getPrimaryColor() | 0xFF000000;
      c.drawTextWithShadow(this.textRenderer, Text.literal(this.title), 16, 14, accent);
      c.drawTextWithShadow(this.textRenderer, Text.literal("Left click: paint · Right click: erase"), 16, 28, 0xFF8A93A6);

      boolean[] px = CrosshairPixels.parse(this.get.get());
      int col = this.color();
      int gs = this.cell * N;
      c.fill(this.gridX - 2, this.gridY - 2, this.gridX + gs + 2, this.gridY + gs + 2, 0xFF2A2F3A);
      for (int r = 0; r < N; r++) {
         for (int k = 0; k < N; k++) {
            int x = this.gridX + k * this.cell, y = this.gridY + r * this.cell;
            boolean centre = r == N / 2 && k == N / 2;
            c.fill(x, y, x + this.cell - 1, y + this.cell - 1, centre ? 0xFF3A4152 : (r + k) % 2 == 0 ? 0xFF1A1E27 : 0xFF20242E);
            if (px[r * N + k]) c.fill(x, y, x + this.cell - 1, y + this.cell - 1, col);
         }
      }
      int hc = (mouseX - this.gridX) / this.cell, hr = (mouseY - this.gridY) / this.cell;
      if (mouseX >= this.gridX && mouseY >= this.gridY && hc < N && hr < N) {
         int x = this.gridX + hc * this.cell, y = this.gridY + hr * this.cell;
         GuiStyle.roundedOutline(c, x - 1, y - 1, this.cell + 1, this.cell + 1, 0, accent);
      }

      // Preview at real size (1x and the Thickness scale) over a world-like backdrop
      int[] b0 = this.button(0);
      int pvX = b0[0], pvY = this.gridY;
      c.fill(pvX, pvY, pvX + 120, pvY + 60, 0xFF5C7A3A);
      c.fill(pvX, pvY, pvX + 120, pvY + 24, 0xFF7FA6D9);
      int scale = Math.max(1, VoidCyanClient.crosshairThickness);
      drawPixels(c, pvX + 30 - N / 2, pvY + 30 - N / 2, 1, px, (VoidCyanClient.crosshairAlpha & 255) << 24 | col & 0xFFFFFF);
      drawPixels(c, pvX + 85 - N * scale / 2, pvY + 30 - N * scale / 2, scale, px, (VoidCyanClient.crosshairAlpha & 255) << 24 | col & 0xFFFFFF);

      for (int i = 0; i < BUTTONS.length; i++) {
         int[] bt = this.button(i);
         boolean hov = mouseX >= bt[0] && mouseX <= bt[0] + bt[2] && mouseY >= bt[1] && mouseY <= bt[1] + bt[3];
         boolean on = i == 0 && mirror;
         GuiStyle.roundedRect(c, bt[0], bt[1], bt[2], bt[3], 5, on ? 0x66000000 | accent & 0xFFFFFF : (hov ? 0x60 : 0x38) << 24 | 0xFFFFFF);
         String label = i == 0 ? "Mirror: " + (mirror ? "On" : "Off") : BUTTONS[i];
         GuiStyle.textCentered(c, this.textRenderer, label, bt[0] + bt[2] / 2, bt[1] + 6, 0xFFF0F3F8);
      }
   }

   /** Same drawing the in-game crosshair uses. */
   public static void drawPixels(DrawContext c, int x, int y, int scale, boolean[] px, int argb) {
      for (int r = 0; r < N; r++) {
         for (int k = 0; k < N; k++) {
            if (px[r * N + k]) c.fill(x + k * scale, y + r * scale, x + (k + 1) * scale, y + (r + 1) * scale, argb);
         }
      }
   }

   private void paint(double mx, double my) {
      if (this.paintMode < 0) return;
      int k = (int)Math.floor((mx - this.gridX) / this.cell), r = (int)Math.floor((my - this.gridY) / this.cell);
      if (k < 0 || r < 0 || k >= N || r >= N) return;
      boolean on = this.paintMode == 1;
      String p = CrosshairPixels.with(this.get.get(), k, r, on);
      if (mirror) {
         p = CrosshairPixels.with(p, N - 1 - k, r, on);
         p = CrosshairPixels.with(p, k, N - 1 - r, on);
         p = CrosshairPixels.with(p, N - 1 - k, N - 1 - r, on);
      }
      this.set.accept(p);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double mx = click.x(), my = click.y();
      for (int i = 0; i < BUTTONS.length; i++) {
         int[] bt = this.button(i);
         if (click.button() == 0 && mx >= bt[0] && mx <= bt[0] + bt[2] && my >= bt[1] && my <= bt[1] + bt[3]) {
            switch (i) {
               case 0 -> mirror = !mirror;
               case 1 -> this.set.accept("0".repeat(N * N));
               case 2 -> this.set.accept(this.defaultPixels);
               default -> this.close();
            }
            return true;
         }
      }
      if (click.button() == 0 || click.button() == 1) {
         this.paintMode = click.button() == 0 ? 1 : 0;
         this.paint(mx, my);
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseDragged(Click click, double dx, double dy) {
      this.paint(click.x(), click.y());
      return true;
   }

   @Override
   public boolean mouseReleased(Click click) {
      this.paintMode = -1;
      return super.mouseReleased(click);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
         this.close();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public void close() {
      VoidCyanClient.saveConfig();
      if (this.client != null) this.client.setScreen(this.parent);
   }
}
