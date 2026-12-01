package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.Benchmark;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Shown while the benchmark builds its test world: what it's doing, how far along, and the scenes to come. Esc cancels. */
public class BenchmarkLoadingScreen extends Screen {
   private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFF9AA0AE, DIM = 0xFF6E7380;
   private float shown;

   public BenchmarkLoadingScreen() {
      super(Text.literal("Benchmark"));
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      Benchmark.cancelByUser();
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      // The world turns behind this while it loads, just dimmed
      c.fillGradient(0, 0, this.width, this.height, 0xE8080810, 0xF0040408);
   }

   @Override
   public void render(DrawContext c, int mx, int my, float delta) {
      super.render(c, mx, my, delta);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      int accent = GuiLook.accent() & 0xFFFFFF;
      int n = Benchmark.SCENES.length;
      int w = Math.min(this.width - 16, 300), h = 92 + n * 11;
      int x = (this.width - w) / 2, y = (this.height - h) / 2;
      GuiStyle.drawWindow(c, x, y, w, h, primary, 1.0F);
      GuiStyle.text(c, this.textRenderer, "FPS Benchmark", x + 14, y + 11, 0xFF000000 | accent);
      this.small(c, "Building the test world: the same one every run", x + 14, y + 24, GRAY);
      // Progress, eased so it doesn't jump
      float target = Math.max(0.0F, Math.min(1.0F, Benchmark.loadingProgress()));
      this.shown += (target - this.shown) * Math.min(1.0F, delta * 0.25F);
      int bx = x + 14, by = y + 42, bw = w - 28;
      GuiStyle.roundedRect(c, bx, by, bw, 6, 3, 0x22FFFFFF);
      GuiStyle.roundedRect(c, bx, by, Math.max(6, (int)(bw * this.shown)), 6, 3, 0xFF000000 | accent);
      String status = Benchmark.loadingStatus();
      String pct = Math.round(this.shown * 100.0F) + "%";
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(status, bw - this.textRenderer.getWidth(pct) - 8), bx, by + 11, WHITE);
      GuiStyle.text(c, this.textRenderer, pct, bx + bw - this.textRenderer.getWidth(pct), by + 11, GRAY);
      int ly = by + 30;
      for (int i = 0; i < n; i++) {
         String num = (i + 1) + ".";
         this.small(c, num, bx + 10 - (int)(this.textRenderer.getWidth(num) * 0.75F), ly, DIM);
         this.small(c, Benchmark.SCENES[i], bx + 14, ly, WHITE);
         this.small(c, this.trimSmall(Benchmark.SCENE_INFO[i], bw - 100), bx + 96, ly, GRAY);
         ly += 11;
      }
      String esc = "Esc to cancel  ·  don't touch the mouse or keyboard while it runs";
      this.small(c, esc, x + (w - (int)(this.textRenderer.getWidth(esc) * 0.75F)) / 2, y + h - 13, DIM);
   }

   private void small(DrawContext c, String s, int x, int y, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(c, this.textRenderer, s, 0, 0, argb);
      c.getMatrices().popMatrix();
   }

   private String trimSmall(String s, int w) {
      int px = (int)(w / 0.75F);
      if (this.textRenderer.getWidth(s) <= px) return s;
      return this.textRenderer.trimToWidth(s, Math.max(0, px - this.textRenderer.getWidth("..."))) + "...";
   }
}
