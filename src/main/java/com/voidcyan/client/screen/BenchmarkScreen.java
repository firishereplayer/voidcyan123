package com.voidcyan.client.screen;

import com.voidcyan.client.OptimizeManager;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.module.Benchmark;
import com.voidcyan.client.module.Benchmark.Run;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/**
 * Results of the built-in benchmark: your average FPS and lows, a graph of the whole flythrough, every scene with the
 * slowest one marked, tips for what to change (tied to the scenes that were slow), warnings when other programs or a
 * lost focus pulled the numbers down, and past runs to compare. After a run, one click takes you back where you were.
 */
public class BenchmarkScreen extends Screen {
   private record Btn(int x, int y, int w, int h, boolean clipped, Runnable action) {
   }

   private static final int WHITE = 0xFFFFFFFF, TEXT = 0xFFE6E6EE, GRAY = 0xFF9AA0AE, DIM = 0xFF6E7380;
   private static final int GREEN = 0x5CD67A, AMBER = 0xF0B840, RED = 0xF06464;
   private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());
   private final Screen parent;
   private final List<Btn> buttons = new ArrayList<>();
   private int left, top, w, h, viewTop, viewBottom;
   private int scroll, maxScroll;
   /** Which saved run is shown (index in the history); -1 = the newest. */
   private int shown = -1;
   private boolean confirmClear;
   private long confirmRunAt;
   /** Why the run stopped, or a hint after a click; shown on top. */
   private String status;

   public BenchmarkScreen(Screen parent) {
      this(parent, null);
   }

   public BenchmarkScreen(Screen parent, String status) {
      super(Text.literal("Benchmark"));
      this.parent = parent;
      this.status = status;
   }

   @Override
   protected void init() {
      this.w = Math.min(this.width - 16, 480);
      this.h = Math.min(this.height - 16, 420);
      this.left = (this.width - this.w) / 2;
      this.top = (this.height - this.h) / 2;
      this.viewTop = this.top + 42;
      this.viewBottom = this.top + this.h - 6;
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fill(0, 0, this.width, this.height, this.client.world == null ? 0xF00A0A10 : 0xC00A0A10);
   }

   private Run run() {
      List<Run> h = Benchmark.history();
      if (h.isEmpty()) return null;
      if (this.shown < 0 || this.shown >= h.size()) this.shown = h.size() - 1;
      return h.get(this.shown);
   }

   private Run previous() {
      List<Run> h = Benchmark.history();
      return this.shown > 0 && this.shown - 1 < h.size() ? h.get(this.shown - 1) : null;
   }

   /** "Back to <world>" right after a run that you started from a world or server. */
   private String backLabel() {
      String origin = Benchmark.originLabel();
      return origin == null || this.client.world != null ? null : "Back to " + this.textRenderer.trimToWidth(origin, 110);
   }

   // ---- drawing ----

   @Override
   public void render(DrawContext c, int mx, int my, float delta) {
      super.render(c, mx, my, delta);
      this.buttons.clear();
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      int accent = GuiLook.accent() & 0xFFFFFF;
      GuiStyle.drawWindow(c, this.left, this.top, this.w, this.h, primary, 1.0F);
      Run r = this.run();
      GuiStyle.text(c, this.textRenderer, "FPS Benchmark", this.left + 14, this.top + 11, 0xFF000000 | accent);
      String sub = r == null ? Benchmark.SCENES.length + " scenes in a test world, like the benchmarks in games"
         : WHEN.format(Instant.ofEpochMilli(r.time)) + (this.shown == Benchmark.history().size() - 1 ? " (latest)" : "") + "  ·  " + r.width + "x" + r.height
            + "  ·  " + r.renderDistance + " chunks" + (r.gpu == null || r.gpu.isEmpty() ? "" : "  ·  " + r.gpu);
      // Buttons right to left: close, run again, back to where you were
      int bx = this.left + this.w - 12 - 20;
      this.button(c, "x", bx, this.top + 9, 20, 20, mx, my, false, false, this::close);
      String back = this.backLabel();
      String runLabel = r == null ? "Run Benchmark" : "Run Again";
      int runW = this.textRenderer.getWidth(runLabel) + 18;
      bx -= 6 + runW;
      this.button(c, runLabel, bx, this.top + 9, runW, 20, mx, my, false, false, () -> this.runAgain(false));
      int cmpW = this.textRenderer.getWidth("Compare") + 18;
      bx -= 6 + cmpW;
      this.button(c, "Compare", bx, this.top + 9, cmpW, 20, mx, my, back == null, false, () -> this.runAgain(true));
      if (back != null) {
         int backW = this.textRenderer.getWidth(back) + 18;
         bx -= 6 + backW;
         this.button(c, back, bx, this.top + 9, backW, 20, mx, my, true, false, () -> Benchmark.goBack(this.client));
      }
      this.small(c, this.trimSmall(sub, bx - 8 - (this.left + 14)), this.left + 14, this.top + 24, GRAY);
      c.fill(this.left + 12, this.top + 37, this.left + this.w - 12, this.top + 38, 0x24FFFFFF);

      c.enableScissor(this.left + 2, this.viewTop, this.left + this.w - 2, this.viewBottom);
      int y0 = this.viewTop + 4 - this.scroll, x = this.left + 14, cw = this.w - 30;
      int y = y0;
      if (this.status != null && !this.status.isEmpty()) y = this.banner(c, this.status, AMBER, x, y, cw) + 8;
      int end = r == null ? this.empty(c, x, y, cw, mx, my) : this.content(c, r, x, y, cw, mx, my);
      c.disableScissor();
      this.maxScroll = Math.max(0, end - y0 + 8 - (this.viewBottom - this.viewTop));
      this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
      if (this.maxScroll > 0) GuiStyle.scrollbar(c, this.left + this.w - 9, this.viewTop + 2, this.viewBottom - this.viewTop - 4, this.scroll, this.maxScroll, primary, 1.0F);
   }

   /** Before the first run: what it does and how to get clean numbers. */
   private int empty(DrawContext c, int x, int y, int w, int mx, int my) {
      y = this.para(c, "Leaves your world for about a minute and a half: it builds its own test world (the same one every run) and flies the camera through "
         + Benchmark.SCENES.length + " scenes with the frame rate uncapped. Then you see your FPS, your lows, which scene was the slowest and what to change. "
         + "One click brings you back to your world or server.", x, y, w, TEXT) + 8;
      y = this.sceneList(c, x, y, GuiLook.accent() & 0xFFFFFF) + 8;
      GuiStyle.text(c, this.textRenderer, "For numbers you can trust", x, y, WHITE);
      y += 13;
      for (String s : new String[]{
         "Close games (Roblox and others) and videos first: they share your PC and pull the result down. The benchmark tells you if something was busy.",
         "Keep the game window in front, and don't touch the mouse or keyboard while it runs. Esc stops it."
      }) {
         this.dot(c, x + 2, y + 3, GRAY);
         y = this.para(c, s, x + 10, y, w - 10, GRAY) + 4;
      }
      y += 10;
      int bw = this.textRenderer.getWidth("Run Benchmark") + 30, bw2 = this.textRenderer.getWidth("Unoptimized vs Optimized") + 30;
      int bx0 = x + (w - bw - bw2 - 8) / 2;
      this.button(c, "Run Benchmark", bx0, y, bw, 22, mx, my, false, true, () -> this.runAgain(false));
      this.button(c, "Unoptimized vs Optimized", bx0 + bw + 8, y, bw2, 22, mx, my, true, true, () -> this.runAgain(true));
      y += 28;
      String note = "Compare runs it twice (about 4 minutes): every Optimize setting off, then the Optimized preset. Your settings are put back.";
      return this.para(c, note, x, y, w, GRAY);
   }

   private int sceneList(DrawContext c, int x, int y, int accent) {
      for (int i = 0; i < Benchmark.SCENES.length; i++) {
         String num = (i + 1) + ".";
         GuiStyle.text(c, this.textRenderer, num, x + 12 - this.textRenderer.getWidth(num), y, 0xFF000000 | accent);
         GuiStyle.text(c, this.textRenderer, Benchmark.SCENES[i], x + 16, y, WHITE);
         this.small(c, Benchmark.SCENE_INFO[i], x + 112, y + 2, GRAY);
         y += 12;
      }
      return y;
   }

   private int content(DrawContext c, Run r, int x, int y, int w, int mx, int my) {
      int accent = GuiLook.accent() & 0xFFFFFF;
      Run prev = this.previous();
      int slow = r.slowest();
      // ---- warnings first: they say whether to trust the rest ----
      if (r.busyPc()) {
         StringBuilder s = new StringBuilder("Your PC was busy with other programs");
         if (!r.busy.isEmpty()) s.append(": ").append(String.join(", ", r.busy));
         if (r.otherCpu >= 0.0F) s.append(" (").append(Math.round(r.otherCpu)).append("% of the CPU in total)");
         s.append('.');
         List<String> idle = new ArrayList<>();
         for (String o : r.open) {
            if (r.busy.stream().noneMatch(b -> b.startsWith(o + " "))) idle.add(o);
         }
         if (!idle.isEmpty()) s.append(' ').append(String.join(", ", idle)).append(idle.size() == 1 ? " was" : " were").append(" open too: games use the graphics card even in the background.");
         s.append(" Your real FPS is higher than this. Close games and videos and run it again.");
         y = this.banner(c, s.toString(), AMBER, x, y, w) + 5;
      }
      if (r.focusLost) {
         y = this.banner(c, "The game window lost focus during the run. Windows slows down games that aren't in front; keep it in front while it runs.", AMBER, x, y, w) + 5;
      }
      if (!r.noisy()) {
         String extra = r.busy.isEmpty() ? "" : " (" + String.join(", ", r.busy) + ")";
         y = this.banner(c, "Clean run: other programs used only " + Math.max(0, Math.round(r.otherCpu)) + "% of the CPU" + extra + ".", GREEN, x, y, w) + 5;
      }
      y += 3;
      y = this.compareCard(c, r, x, y, w, accent);

      // ---- your FPS ----
      int cardH = 62;
      GuiStyle.roundedRect(c, x, y, w, cardH, 8, 0x40000000);
      GuiStyle.roundedOutline(c, x, y, w, cardH, 8, 0x40000000 | accent);
      String big = String.valueOf(Math.round(r.avg));
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 14, y + 10);
      c.getMatrices().scale(3.0F, 3.0F);
      GuiStyle.text(c, this.textRenderer, big, 0, 0, 0xFF000000 | accent);
      c.getMatrices().popMatrix();
      GuiStyle.text(c, this.textRenderer, "FPS", x + 18 + this.textRenderer.getWidth(big) * 3, y + 27, WHITE);
      this.small(c, "Average over all " + Benchmark.SCENES.length + " scenes", x + 14, y + 41, GRAY);
      this.small(c, "Slowest: " + Benchmark.SCENES[slow] + " (" + Math.round(r.fps[slow]) + ")", x + 14, y + 50, 0xFF000000 | AMBER);
      int cx = x + Math.max(w / 2 + 20, 14 + this.textRenderer.getWidth(big) * 3 + 40), cr = x + w - 12, ly = y + 6;
      ly = this.stat(c, "1% low", Math.round(r.low1) + " FPS", WHITE, cx, cr, ly);
      ly = this.stat(c, "0.1% low", Math.round(r.low01) + " FPS", WHITE, cx, cr, ly);
      ly = this.stat(c, "Frame time", String.format(Locale.ROOT, "%.2f ms", r.avg <= 0.0F ? 0.0F : 1000.0F / r.avg), WHITE, cx, cr, ly);
      if (prev != null) {
         float d = (r.avg - prev.avg) / Math.max(1.0F, prev.avg) * 100.0F;
         this.stat(c, "Vs run before", Math.abs(d) < 3.0F ? "same (" + signed(d) + "%)" : signed(d) + "%", 0xFF000000 | (Math.abs(d) < 3.0F ? 0xC8CCD6 : d > 0 ? GREEN : RED), cx, cr, ly);
      } else {
         this.stat(c, "Vs run before", "first run", GRAY, cx, cr, ly);
      }
      y += cardH + 4;
      if (prev != null) {
         List<String> changed = new ArrayList<>();
         if (prev.renderDistance != r.renderDistance) changed.add("render distance " + prev.renderDistance + " -> " + r.renderDistance);
         if (prev.width != r.width || prev.height != r.height) changed.add("window " + prev.width + "x" + prev.height + " -> " + r.width + "x" + r.height);
         if (prev.hudFpsLimit != r.hudFpsLimit) changed.add("HUD FPS Limit " + offOr(prev.hudFpsLimit) + " -> " + offOr(r.hudFpsLimit));
         if (!changed.isEmpty()) {
            this.small(c, this.trimSmall("Changed since the run before: " + String.join(", ", changed), w), x + 2, y + 1, GRAY);
            y += 10;
         }
         if (prev.noisy() != r.noisy()) {
            this.small(c, this.trimSmall(prev.noisy() ? "The run before had other programs busy, so it isn't a fair comparison." : "This run had other programs busy, so it isn't a fair comparison.", w), x + 2, y + 1, 0xFF000000 | AMBER);
            y += 10;
         }
      }
      y += 8;

      // ---- the whole run ----
      y = this.graph(c, r, x, y, w, mx, my, accent, slow) + 8;

      // ---- every scene ----
      y = this.heading(c, "Scenes", "average FPS  ·  darker part = 1% low", x, y, w);
      float max = 1.0F;
      for (float f : r.fps) max = Math.max(max, f);
      int barL = x + Math.max(150, (int)(w * 0.46F)), barR = x + w - 92;
      for (int i = 0; i < Benchmark.SCENES.length; i++) {
         boolean hover = mx >= x && mx < x + w && my >= y - 1 && my < y + 21 && my >= this.viewTop && my < this.viewBottom;
         if (hover) GuiStyle.roundedRect(c, x - 4, y - 2, w + 8, 23, 5, 0x14FFFFFF);
         int col = i == slow ? AMBER : accent;
         String num = (i + 1) + ".";
         GuiStyle.text(c, this.textRenderer, num, x + 12 - this.textRenderer.getWidth(num), y + 1, i == slow ? 0xFF000000 | AMBER : DIM);
         GuiStyle.text(c, this.textRenderer, Benchmark.SCENES[i], x + 16, y + 1, i == slow ? 0xFF000000 | AMBER : WHITE);
         this.small(c, this.trimSmall(Benchmark.SCENE_INFO[i], barL - x - 22), x + 16, y + 11, GRAY);
         if (barR - barL > 20) {
            int bw = barR - barL;
            GuiStyle.roundedRect(c, barL, y + 6, bw, 7, 3, 0x1CFFFFFF);
            int fw = Math.max(4, (int)(bw * r.fps[i] / max)), lw = Math.max(3, Math.min(fw, (int)(bw * r.low[i] / max)));
            GuiStyle.roundedRect(c, barL, y + 6, fw, 7, 3, 0xFF000000 | col);
            GuiStyle.roundedRect(c, barL, y + 6, lw, 7, 3, 0xFF000000 | GuiStyle.blend(col, 0x000000, 0.45F));
         }
         String v = String.valueOf(Math.round(r.fps[i]));
         GuiStyle.text(c, this.textRenderer, v, x + w - 36 - this.textRenderer.getWidth(v), y + 1, WHITE);
         this.small(c, "low " + Math.round(r.low[i]), x + w - 36 - this.smallW("low " + Math.round(r.low[i])), y + 11, GRAY);
         if (prev != null) {
            float d = (r.fps[i] - prev.fps[i]) / Math.max(1.0F, prev.fps[i]) * 100.0F;
            String ds = Math.abs(d) < 5.0F ? "=" : signed(d) + "%";
            this.small(c, ds, x + w - this.smallW(ds), y + 3, 0xFF000000 | (Math.abs(d) < 5.0F ? 0x8A90A0 : d > 0 ? GREEN : RED));
         }
         y += 24;
      }
      y += 6;

      // ---- tips ----
      y = this.heading(c, "What to change", "from the scenes that were slow, and your settings now", x, y, w);
      for (String tip : tips(r)) {
         this.dot(c, x + 2, y + 3, accent);
         y = this.para(c, tip, x + 10, y, w - 10, TEXT) + 5;
      }
      y += 8;

      // ---- past runs ----
      return this.history(c, x, y, w, mx, my, accent);
   }

   /** The other run of the same Compare, or null. */
   private static Run partner(Run r) {
      if (r.pair == 0L) return null;
      for (Run o : Benchmark.history()) if (o != r && o.pair == r.pair) return o;
      return null;
   }

   /** Unoptimized vs Optimized: both averages and the gain, big. Only for the runs of a Compare. */
   private int compareCard(DrawContext c, Run r, int x, int y, int w, int accent) {
      Run p = partner(r);
      if (p == null) return y;
      Run off = "off".equals(r.mode) ? r : p, on = off == r ? p : r;
      if (off.avg <= 0.0F) return y;
      float gain = (on.avg - off.avg) / off.avg * 100.0F;
      int h = 66, col = gain >= 0.0F ? GREEN : RED;
      GuiStyle.roundedRect(c, x, y, w, h, 8, 0x40000000);
      GuiStyle.roundedOutline(c, x, y, w, h, 8, 0x60000000 | col);
      int c1 = x + 14, c2 = x + w / 3 + 6;
      this.small(c, "UNOPTIMIZED", c1, y + 9, GRAY);
      this.bigText(c, String.valueOf(Math.round(off.avg)), c1, y + 19, 2.0F, WHITE);
      this.small(c, "FPS  ·  low " + Math.round(off.low1), c1, y + 39, GRAY);
      this.small(c, "OPTIMIZED", c2, y + 9, 0xFF000000 | accent);
      this.bigText(c, String.valueOf(Math.round(on.avg)), c2, y + 19, 2.0F, 0xFF000000 | accent);
      this.small(c, "FPS  ·  low " + Math.round(on.low1), c2, y + 39, GRAY);
      String g = signed(gain) + "%";
      int gw = this.textRenderer.getWidth(g) * 3;
      this.bigText(c, g, x + w - 14 - gw, y + 12, 3.0F, 0xFF000000 | col);
      this.small(c, "average FPS", x + w - 14 - this.smallW("average FPS"), y + 39, GRAY);
      this.small(c, this.trimSmall("Same flythrough twice: every Optimize setting off, then the Optimized preset. Showing the " + ("off".equals(r.mode) ? "unoptimized" : "optimized") + " run below.", w - 28), c1, y + 53, DIM);
      return y + h + 6;
   }

   private void bigText(DrawContext c, String s, int x, int y, float scale, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(scale, scale);
      GuiStyle.text(c, this.textRenderer, s, 0, 0, argb);
      c.getMatrices().popMatrix();
   }

   /** FPS every half second over the whole run, with the scenes marked underneath. */
   private int graph(DrawContext c, Run r, int x, int y, int w, int mx, int my, int accent, int slow) {
      y = this.heading(c, "The whole run", "FPS every half second  ·  hover for the scene", x, y, w);
      float[] t = r.timeline;
      int n = t.length, scenes = Benchmark.SCENES.length, gh = 76, labelW = 20;
      int gx = x + labelW, gw = w - labelW, top = y + 4, base = top + gh;
      if (n < 2 || gw < 40) return y;
      float max = 1.0F;
      for (float v : t) max = Math.max(max, v);
      float step = niceStep(max / 3.0F), axisMax = (float)Math.ceil(max / step) * step;
      // Scene bands and numbers
      for (int s = 0; s < scenes; s++) {
         int sx0 = gx + gw * s / scenes, sx1 = gx + gw * (s + 1) / scenes;
         if (s == slow) c.fill(sx0, top, sx1, base, 0x14000000 | AMBER);
         else if ((s & 1) == 1) c.fill(sx0, top, sx1, base, 0x0AFFFFFF);
         String num = String.valueOf(s + 1);
         this.small(c, num, (sx0 + sx1) / 2 - this.smallW(num) / 2, base + 3, s == slow ? 0xFF000000 | AMBER : DIM);
      }
      for (float v = 0.0F; v <= axisMax + 0.01F; v += step) {
         int gy = base - Math.round(gh * v / axisMax);
         c.fill(gx, gy, gx + gw, gy + 1, 0x16FFFFFF);
         String lab = String.valueOf(Math.round(v));
         this.small(c, lab, gx - 3 - this.smallW(lab), gy - 3, DIM);
      }
      // The area, and a line on top
      int prevTop = -1;
      for (int px = 0; px < gw; px++) {
         float f = px * (n - 1) / (float)Math.max(1, gw - 1);
         int i = Math.min(n - 1, (int)f);
         float v = i + 1 < n ? t[i] + (t[i + 1] - t[i]) * (f - i) : t[n - 1];
         int topY = base - Math.round(gh * Math.min(1.0F, v / axisMax));
         c.fill(gx + px, topY, gx + px + 1, base, 0x30000000 | accent);
         int a = prevTop < 0 ? topY : prevTop;
         c.fill(gx + px, Math.min(a, topY), gx + px + 1, Math.max(a, topY) + 1, 0xFF000000 | accent);
         prevTop = topY;
      }
      // The average, dashed
      int ay = base - Math.round(gh * Math.min(1.0F, r.avg / axisMax));
      for (int px = 0; px < gw; px += 6) c.fill(gx + px, ay, gx + Math.min(gw, px + 3), ay + 1, 0xA0FFFFFF);
      // Hover: which scene, how fast
      if (mx >= gx && mx < gx + gw && my >= top && my < base + 12 && my >= this.viewTop && my < this.viewBottom) {
         int i = Math.min(n - 1, (mx - gx) * n / gw), s = Math.min(scenes - 1, i * scenes / n);
         c.fill(mx, top, mx + 1, base, 0x90FFFFFF);
         String tip = (s + 1) + ". " + Benchmark.SCENES[s] + "  ·  " + Math.round(t[i]) + " FPS";
         int tw = this.textRenderer.getWidth(tip) + 10, tx = Math.min(gx + gw - tw, Math.max(gx, mx + 6));
         GuiStyle.roundedRect(c, tx, top + 2, tw, 14, 4, 0xE0101018);
         GuiStyle.text(c, this.textRenderer, tip, tx + 5, top + 5, WHITE);
      }
      return base + 14;
   }

   private static float niceStep(float raw) {
      float[] steps = {10, 20, 25, 50, 100, 200, 250, 500, 1000};
      for (float s : steps) if (s >= raw) return s;
      return 1000.0F;
   }

   private int history(DrawContext c, int x, int y, int w, int mx, int my, int accent) {
      List<Run> h = Benchmark.history();
      String clear = this.confirmClear ? "Click again to delete all" : "Clear";
      int cw = this.textRenderer.getWidth(clear) + 12;
      this.button(c, clear, x + w - cw, y - 2, cw, 14, mx, my, false, true, () -> {
         if (this.confirmClear) {
            Benchmark.clearHistory();
            this.shown = -1;
            this.scroll = 0;
         }
         this.confirmClear = !this.confirmClear;
      });
      y = this.heading(c, "Your runs", h.size() + (h.size() == 1 ? " run, click one to see it" : " runs, click one to see it"), x, y, w - cw - 6);
      // Bars: one per run (oldest left), amber when other programs were busy
      int n = Math.min(h.size(), 24), first = h.size() - n, chartH = 44;
      float max = 1.0F;
      for (int i = first; i < h.size(); i++) max = Math.max(max, h.get(i).avg);
      int slot = Math.max(6, Math.min(18, w / Math.max(1, n)));
      for (int i = first; i < h.size(); i++) {
         Run r = h.get(i);
         int bx = x + (i - first) * slot, bh = Math.max(2, (int)(chartH * r.avg / max));
         int col = r.noisy() ? AMBER : accent;
         boolean sel = i == this.shown;
         boolean hover = mx >= bx && mx < bx + slot && my >= y && my < y + chartH && my >= this.viewTop && my < this.viewBottom;
         int a = sel ? 0xFF : hover ? 0xD0 : 0x80;
         GuiStyle.roundedRect(c, bx + 1, y + chartH - bh, slot - 3, bh, 2, a << 24 | col);
         int idx = i;
         this.buttons.add(new Btn(bx, y, slot, chartH, true, () -> this.shown = idx));
      }
      y += chartH + 6;
      // The newest runs as a list
      for (int i = h.size() - 1; i >= 0 && i >= h.size() - 8; i--) {
         Run r = h.get(i);
         boolean sel = i == this.shown;
         boolean hover = mx >= x && mx < x + w && my >= y - 2 && my < y + 11 && my >= this.viewTop && my < this.viewBottom;
         if (sel || hover) GuiStyle.roundedRect(c, x - 4, y - 2, w + 8, 13, 4, sel ? 0x20000000 | accent : 0x12FFFFFF);
         GuiStyle.text(c, this.textRenderer, WHEN.format(Instant.ofEpochMilli(r.time)), x, y, sel ? WHITE : TEXT);
         GuiStyle.text(c, this.textRenderer, Math.round(r.avg) + " FPS", x + 96, y, WHITE);
         this.small(c, "low " + Math.round(r.low1), x + 150, y + 2, GRAY);
         String note = r.busyPc() ? "busy: " + (r.busy.isEmpty() ? String.join(", ", r.open) : r.busy.get(0)) : r.focusLost ? "lost focus" : "clean";
         int nc = r.noisy() ? AMBER : GREEN;
         this.small(c, this.trimSmall(note, w - 196), x + 196, y + 2, 0xFF000000 | nc);
         int idx = i;
         this.buttons.add(new Btn(x, y - 2, w, 13, true, () -> this.shown = idx));
         y += 13;
      }
      return y;
   }

   /** What to change: first for the scenes that were clearly slower than the rest, then from your settings. */
   private static List<String> tips(Run r) {
      List<String> t = new ArrayList<>();
      float[] sorted = r.fps.clone();
      Arrays.sort(sorted);
      float median = sorted[sorted.length / 2];
      Integer[] order = new Integer[r.fps.length];
      for (int i = 0; i < order.length; i++) order[i] = i;
      Arrays.sort(order, (a, b) -> Float.compare(r.fps[a], r.fps[b]));
      int shownTips = 0;
      for (int s : order) {
         if (shownTips >= 3 || r.fps[s] >= median * 0.8F) break;
         String tip = sceneTip(r, s);
         if (tip == null) continue;
         t.add(Benchmark.SCENES[s] + " ran at " + Math.round(r.fps[s]) + " FPS (" + Math.round((1.0F - r.fps[s] / Math.max(1.0F, median)) * 100.0F) + "% below your usual). " + tip);
         shownTips++;
      }
      if (r.low1 > 0.0F && r.low1 < r.avg * 0.4F) {
         long gb = Runtime.getRuntime().maxMemory() >> 30;
         t.add("Your 1% lows (" + Math.round(r.low1) + " FPS) are far below your average: those are the stutters you feel."
            + (gb < 3 ? " Minecraft only has " + gb + " GB of memory: give it 4 GB in your launcher." : " Lower Render Distance and Entity Distance help most against them."));
      }
      if (OptimizeManager.hudFpsLimit <= 0) {
         t.add("Set Optimize > Frame Rate > HUD FPS Limit to 60: your HUD looks the same and is redrawn far less often, in every scene.");
      }
      String gpu = r.gpu == null ? "" : r.gpu.toLowerCase(Locale.ROOT);
      if (!gpu.contains("nvidia") && !gpu.contains("geforce") && (gpu.contains("intel") || gpu.contains("radeon(tm) graphics") || gpu.contains("vega"))) {
         t.add("Minecraft runs on " + r.gpu + ". If your PC also has an NVIDIA or AMD graphics card, pick it for Java in Windows Settings > Display > Graphics.");
      }
      if (r.vsync) {
         t.add("VSync is on, so in normal play your FPS stops at your monitor's refresh rate (the benchmark turns it off).");
      } else if (r.fpsCap < 260 && r.fpsCap < r.avg) {
         t.add("Your Max Framerate is " + r.fpsCap + ", so in normal play you won't see more than " + r.fpsCap + " FPS (the benchmark lifts it).");
      }
      if (r.busyPc()) t.add("Close other games and videos, then run it again: background programs make every number here lower.");
      if (t.isEmpty()) t.add("Nothing stands out: every scene runs about as fast as the others, and your settings are already light.");
      return t;
   }

   /** The setting that helps most when this scene is slow (only ones you haven't turned on yet), or null. */
   private static String sceneTip(Run r, int s) {
      List<String> fixes = new ArrayList<>();
      switch (s) {
         case Benchmark.LANDSCAPE -> {
            fixes.add("lower Render Distance (now " + r.renderDistance + " chunks)");
            if (!OptimizeManager.hideClouds) fixes.add("turn on Optimize > Particles & Sky > Hide Clouds");
            return "Far terrain is the cost: " + String.join(", or ", fixes) + ".";
         }
         case Benchmark.FOREST -> {
            return "Leaves and grass are the cost: set Graphics to Fast in Video Settings (leaves become solid), or lower Render Distance.";
         }
         case Benchmark.TOWN -> {
            return "Lots of blocks and light: lower Render Distance, or turn off Smooth Lighting in Video Settings.";
         }
         case Benchmark.MOBS -> {
            if (!OptimizeManager.cullHiddenMobs) fixes.add("turn on Cull Hidden Mobs");
            if (OptimizeManager.entityDistance <= 0) fixes.add("set Entity Distance to about 48 blocks");
            if (!OptimizeManager.optimizeShadows) fixes.add("turn on Entity Shadows (hides them)");
            return fixes.isEmpty() ? "Mobs are the cost; your entity settings are already on. Lower Entity Distance further on mob farms."
               : "Mobs are the cost. In Optimize > Entities: " + String.join(", ", fixes) + ".";
         }
         case Benchmark.STORAGE -> {
            if (!OptimizeManager.optimizeChests) fixes.add("turn on Optimize Chests");
            if (OptimizeManager.blockEntityDistance <= 0) fixes.add("set Block Entity Distance to 32 blocks");
            if (OptimizeManager.signTextDistance > 32 || OptimizeManager.signTextDistance <= 0) fixes.add("set Sign Text Distance to 16-32 blocks");
            return fixes.isEmpty() ? "Chests, banners and signs are the cost; your block settings are already on."
               : "Chests, banners and signs are the cost. In Optimize > Blocks: " + String.join(", ", fixes) + ".";
         }
         case Benchmark.WATER -> {
            return "See-through blocks are the cost. If Graphics is on Fabulous, set it to Fancy: Fabulous draws glass and water twice.";
         }
         case Benchmark.PARTICLES -> {
            return OptimizeManager.particleCapPerTick <= 0
               ? "Particles are the cost: set Optimize > Particles & Sky > Particle Limit to about 200, or Particles to Decreased in Video Settings."
               : "Particles are the cost: lower Particle Limit, or set Particles to Decreased in Video Settings.";
         }
         case Benchmark.ARENA -> {
            if (!OptimizeManager.optimizePlayers) fixes.add("turn on Optimize > Entities > Optimize Players");
            if (CosmeticSync.showOthers) fixes.add("turn off Show Others' Cosmetics in the Cosmetics tab for big fights");
            return fixes.isEmpty() ? "Players in armor and cosmetics are the cost; big cosmetics (wings, pets, auras) cost the most."
               : "Players in armor and cosmetics are the cost: " + String.join(", or ", fixes) + ".";
         }
         case Benchmark.BOOM -> {
            return OptimizeManager.hideExplosionParticles ? "Explosions are the cost; Hide Explosion Particles is already on."
               : "Explosions are the cost: turn on Optimize > Particles & Sky > Hide Explosion Particles.";
         }
         case Benchmark.STORM -> {
            return OptimizeManager.hideWeather ? "Night and lightning are the cost; Hide Weather is already on."
               : "Rain and lightning are the cost: turn on Optimize > Particles & Sky > Hide Weather.";
         }
         default -> {
            return null;
         }
      }
   }

   private static String signed(float d) {
      return (d >= 0.0F ? "+" : "-") + Math.round(Math.abs(d));
   }

   private static String offOr(int v) {
      return v <= 0 ? "off" : String.valueOf(v);
   }

   // ---- pieces ----

   private int heading(DrawContext c, String title, String note, int x, int y, int w) {
      GuiStyle.text(c, this.textRenderer, title, x, y, WHITE);
      if (note != null) this.small(c, this.trimSmall(note, w - this.textRenderer.getWidth(title) - 10), x + this.textRenderer.getWidth(title) + 8, y + 2, DIM);
      c.fill(x, y + 11, x + w, y + 12, 0x18FFFFFF);
      return y + 17;
   }

   private int stat(DrawContext c, String label, String value, int color, int x, int right, int y) {
      this.small(c, label, x, y + 1, GRAY);
      GuiStyle.text(c, this.textRenderer, value, right - this.textRenderer.getWidth(value), y, color);
      return y + 12;
   }

   private int banner(DrawContext c, String text, int rgb, int x, int y, int w) {
      List<OrderedText> lines = this.textRenderer.wrapLines(Text.literal(text), w - 24);
      int bh = 9 + lines.size() * 10;
      GuiStyle.roundedRect(c, x, y, w, bh, 6, 0x26000000 | rgb);
      GuiStyle.roundedRect(c, x + 2, y + 3, 3, bh - 6, 1, 0xFF000000 | rgb);
      for (int i = 0; i < lines.size(); i++) c.drawText(this.textRenderer, lines.get(i), x + 13, y + 5 + i * 10, TEXT, false);
      return y + bh;
   }

   private int para(DrawContext c, String text, int x, int y, int w, int color) {
      List<OrderedText> lines = this.textRenderer.wrapLines(Text.literal(text), Math.max(40, w));
      for (OrderedText line : lines) {
         c.drawText(this.textRenderer, line, x, y, color, false);
         y += 10;
      }
      return y;
   }

   private void dot(DrawContext c, int x, int y, int rgb) {
      GuiStyle.roundedRect(c, x, y, 3, 3, 1, 0xFF000000 | rgb);
   }

   private void small(DrawContext c, String s, int x, int y, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(c, this.textRenderer, s, 0, 0, argb);
      c.getMatrices().popMatrix();
   }

   private int smallW(String s) {
      return (int)Math.ceil(this.textRenderer.getWidth(s) * 0.75F);
   }

   private String trimSmall(String s, int w) {
      int px = (int)(w / 0.75F);
      if (this.textRenderer.getWidth(s) <= px) return s;
      return this.textRenderer.trimToWidth(s, Math.max(0, px - this.textRenderer.getWidth("..."))) + "...";
   }

   private void button(DrawContext c, String label, int x, int y, int w, int h, int mx, int my, boolean primary, boolean clipped, Runnable action) {
      boolean hover = GuiStyle.inRect(mx, my, x, y, w, h) && (!clipped || my >= this.viewTop && my < this.viewBottom);
      int acc = GuiLook.accent() & 0xFFFFFF;
      int fill = primary ? (hover ? 0xF0 : 0xC0) << 24 | acc : hover ? 0x40FFFFFF : 0x22FFFFFF;
      GuiStyle.roundedRect(c, x, y, w, h, Math.min(6, h / 2), fill);
      int lum = ((acc >> 16 & 255) * 299 + (acc >> 8 & 255) * 587 + (acc & 255) * 114) / 1000;
      boolean dark = primary && lum > 160;
      // Dark text on a bright button: no shadow, it would smudge it
      if (dark) c.drawText(this.textRenderer, Text.literal(label), x + w / 2 - this.textRenderer.getWidth(label) / 2, y + (h - 8) / 2, 0xFF101018, false);
      else GuiStyle.textCentered(c, this.textRenderer, label, x + w / 2, y + (h - 8) / 2, WHITE);
      this.buttons.add(new Btn(x, y, w, h, clipped, action));
   }

   // ---- input ----

   private void runAgain(boolean compare) {
      long now = System.currentTimeMillis();
      if (this.client.world != null && now - this.confirmRunAt > 5000L) {
         // Leaving a server is a big step: one more click to be sure
         this.confirmRunAt = now;
         this.status = "Click Run again to start: it leaves this world for about " + (compare ? "four minutes" : "a minute and a half") + ", then one click brings you back.";
         return;
      }
      this.confirmRunAt = 0L;
      String err = compare ? Benchmark.startCompare() : Benchmark.start();
      if (err != null) this.status = err;
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double mx = click.x(), my = click.y();
      if (click.button() == 0) {
         for (Btn b : new ArrayList<>(this.buttons)) {
            if (GuiStyle.inRect(mx, my, b.x(), b.y(), b.w(), b.h()) && (!b.clipped() || my >= this.viewTop && my < this.viewBottom)) {
               b.action().run();
               return true;
            }
         }
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int)(v * 24.0)));
      return true;
   }
}
