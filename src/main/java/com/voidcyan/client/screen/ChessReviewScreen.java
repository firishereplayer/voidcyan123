package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.chess.ChessArchive;
import com.voidcyan.client.chess.ChessGame;
import com.voidcyan.client.chess.ChessPieces;
import com.voidcyan.client.chess.ChessReview;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Game Review: the engine goes over the game (a progress bar while it thinks), then each move gets its chess.com-style
 * badge on the board, with the evaluation bar and graph, both players' accuracy and estimated rating, how many moves
 * of each kind they made, and the best move drawn as an arrow wherever a better one existed. Arrow keys step through.
 */
public class ChessReviewScreen extends Screen {
   private static final ExecutorService ANALYST = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "VoidCyan-ChessReview");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });
   private final Screen parent;
   private final ChessArchive.Saved saved;
   private final List<ChessGame> positions = new ArrayList<>();
   private volatile int progress;
   private CompletableFuture<ChessReview> task;
   private int ply;
   private boolean showBest = true, flipped;
   private int sq, bx, by, px, pw;
   /** Draw scale (below 1 when the GUI scale leaves too little room), as on the chess screen. */
   private float k = 1.0F;
   private double mouseX, mouseY;

   private record Btn(int x, int y, int w, int h, Runnable action) {
   }

   private final List<Btn> buttons = new ArrayList<>();
   private int graphX, graphY, graphW, graphH;

   public ChessReviewScreen(Screen parent, ChessArchive.Saved saved) {
      super(Text.literal("Game Review"));
      this.parent = parent;
      this.saved = saved;
      ChessGame g = new ChessGame();
      this.positions.add(copy(g));
      for (String u : saved.moves) {
         int m = g.parseUci(u);
         if (m < 0 || !g.play(m)) break;
         this.positions.add(copy(g));
      }
      this.ply = this.positions.size() - 1;
      if (saved.review == null || !saved.review.done) {
         List<String> moves = new ArrayList<>(saved.moves);
         this.task = CompletableFuture.supplyAsync(() -> ChessReview.analyze(moves, 250L, i -> this.progress = i + 1), ANALYST);
      }
   }

   private static ChessGame copy(ChessGame g) {
      ChessGame c = new ChessGame();
      for (int m : g.history) c.play(m);
      return c;
   }

   private ChessReview review() {
      if (this.saved.review == null && this.task != null && this.task.isDone()) {
         ChessReview r = this.task.getNow(null);
         if (r != null) {
            this.saved.review = r;
            if (ChessArchive.contains(this.saved.id)) ChessArchive.save();
         }
      }
      return this.saved.review != null && this.saved.review.done ? this.saved.review : null;
   }

   @Override
   protected void init() {
      this.k = FitScale.of(530, 290);
      int vw = Math.round(this.width / this.k), vh = Math.round(this.height / this.k);
      int panel = 230;
      this.sq = Math.max(18, Math.min((vh - 40) / 8, (vw - panel - 70) / 8));
      int b = this.sq * 8;
      this.bx = Math.max(30, (vw - b - panel - 18 + 20) / 2);
      this.by = (vh - b) / 2;
      this.px = this.bx + b + 18;
      this.pw = Math.min(panel, vw - this.px - 10);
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
      c.fill(0, 0, this.width, this.height, 0xD80B0A10);
   }

   // ---- geometry ----

   private boolean whiteBottom() {
      return !this.flipped;
   }

   private int sqX(int s) {
      int f = s & 7;
      return this.bx + (this.whiteBottom() ? f : 7 - f) * this.sq;
   }

   private int sqY(int s) {
      int r = s >> 3;
      return this.by + (this.whiteBottom() ? 7 - r : r) * this.sq;
   }

   /** Evaluation (white's view, centipawns) after `p` plies. */
   private int evalAt(ChessReview r, int p) {
      return p == 0 ? r.startEval : r.evalAfter[p - 1];
   }

   // ---- render ----

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      c.getMatrices().pushMatrix();
      c.getMatrices().scale(this.k, this.k);
      this.renderFitted(c, (int)Math.floor(mouseX / this.k), (int)Math.floor(mouseY / this.k), delta);
      c.getMatrices().popMatrix();
   }

   private void renderFitted(DrawContext c, int mouseX, int mouseY, float delta) {
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.buttons.clear();
      super.render(c, mouseX, mouseY, delta);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      ChessReview r = this.review();
      this.drawEvalBar(c, r);
      this.drawBoard(c, r);
      this.drawPanel(c, r, primary);
   }

   private void drawEvalBar(DrawContext c, ChessReview r) {
      int b = this.sq * 8, x = this.bx - 18, w = 10;
      GuiStyle.roundedRect(c, x - 1, this.by - 1, w + 2, b + 2, 3, 0xFF000000);
      double white = r == null ? 0.5 : ChessReview.winChance(this.evalAt(r, this.ply));
      int split = (int)Math.round(b * (1.0 - white));
      if (!this.whiteBottom()) split = b - split;
      int top = this.whiteBottom() ? 0xFF3A3A40 : 0xFFF4F4F0, bottom = this.whiteBottom() ? 0xFFF4F4F0 : 0xFF3A3A40;
      c.fill(x, this.by, x + w, this.by + split, top);
      c.fill(x, this.by + split, x + w, this.by + b, bottom);
      if (r != null) {
         int e = this.evalAt(r, this.ply);
         int mate = 10000 - Math.abs(e);
         String t = Math.abs(e) >= 9000 ? (mate <= 0 ? "#" : "M" + mate) : String.format("%.1f", Math.abs(e) / 100.0);
         boolean whiteAhead = e >= 0;
         int ty = whiteAhead == this.whiteBottom() ? this.by + b - 8 : this.by + 2;
         this.small(c, t, x + 1, ty, whiteAhead ? 0x202024 : 0xF4F4F0);
      }
   }

   private void drawBoard(DrawContext c, ChessReview r) {
      ChessGame g = this.positions.get(this.ply);
      int b = this.sq * 8;
      GuiStyle.roundedRect(c, this.bx - 4, this.by - 4, b + 8, b + 8, 6, 0xFF1A1A22);
      int label = r != null && this.ply > 0 ? r.label[this.ply - 1] : -1;
      int last = this.ply > 0 ? g.history.get(this.ply - 1) : -1;
      for (int i = 0; i < 64; i++) {
         int x = this.sqX(i), y = this.sqY(i);
         boolean light = ((i & 7) + (i >> 3)) % 2 == 1;
         com.voidcyan.client.chess.ChessStyle.square(c, light, x, y, this.sq);
         if (last >= 0 && (ChessGame.from(last) == i || ChessGame.to(last) == i)) {
            c.fill(x, y, x + this.sq, y + this.sq, label >= 0 ? 0x80000000 | ChessReview.COLORS[label] : 0x88F6F669);
         }
      }
      if (g.inCheck()) {
         int k = g.king(g.side);
         if (k >= 0) GuiStyle.roundedOutline(c, this.sqX(k) + 1, this.sqY(k) + 1, this.sq - 2, this.sq - 2, 4, 0xFFFF3030);
      }
      for (int i = 0; i < 64; i++) {
         int p = g.board[i];
         int ts = ChessPieces.size();
         if (p != 0) c.drawTexture(RenderPipelines.GUI_TEXTURED, ChessPieces.of(p), this.sqX(i), this.sqY(i), 0, 0, this.sq, this.sq, ts, ts, ts, ts);
      }
      // The better move, as an arrow
      if (r != null && this.showBest && this.ply > 0) {
         int best = r.bestMove[this.ply - 1];
         if (best != 0 && best != last && label != ChessReview.BOOK && label != ChessReview.FORCED && label != ChessReview.BEST && label != ChessReview.GREAT
            && label != ChessReview.BRILLIANT) {
            this.arrow(c, ChessGame.from(best), ChessGame.to(best), 0xC898BC4B);
         }
      }
      // Badge on the moved piece
      if (label >= 0) {
         int to = ChessGame.to(last), d = Math.max(10, this.sq * 4 / 9);
         int x = this.sqX(to) + this.sq - d * 3 / 4, y = this.sqY(to) - d / 4;
         this.badge(c, label, x, y, d);
      }
   }

   private void badge(DrawContext c, int label, int x, int y, int d) {
      GuiStyle.roundedRect(c, x - 1, y - 1, d + 2, d + 2, (d + 2) / 2, 0xFF101014);
      GuiStyle.roundedRect(c, x, y, d, d, d / 2, 0xFF000000 | ChessReview.COLORS[label]);
      String s = ChessReview.SYMBOLS[label];
      float k = d / 14.0F;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + d / 2.0F, y + d / 2.0F);
      c.getMatrices().scale(k, k);
      c.drawText(this.textRenderer, s, -this.textRenderer.getWidth(s) / 2, -4, 0xFFFFFFFF, true);
      c.getMatrices().popMatrix();
   }

   private void arrow(DrawContext c, int from, int to, int argb) {
      float x1 = this.sqX(from) + this.sq / 2.0F, y1 = this.sqY(from) + this.sq / 2.0F, x2 = this.sqX(to) + this.sq / 2.0F, y2 = this.sqY(to) + this.sq / 2.0F;
      float dx = x2 - x1, dy = y2 - y1, len = (float)Math.sqrt(dx * dx + dy * dy);
      int w = Math.max(3, this.sq / 6), head = Math.max(6, this.sq / 3);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x1, y1);
      c.getMatrices().rotate((float)Math.atan2(dy, dx));
      c.fill(0, -w / 2, (int)(len - head), w - w / 2, argb);
      for (int k = 0; k < head; k++) {
         int hw = Math.round((head - k) * 0.7F);
         c.fill((int)(len - head) + k, -hw, (int)(len - head) + k + 1, hw, argb);
      }
      c.getMatrices().popMatrix();
   }

   private void small(DrawContext c, String s, float x, float y, int rgb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.7F, 0.7F);
      c.drawText(this.textRenderer, s, 0, 0, 0xFF000000 | rgb, false);
      c.getMatrices().popMatrix();
   }

   private int button(DrawContext c, int x, int y, int w, String label, boolean enabled, int primary, Runnable action) {
      int h = 18;
      boolean hov = enabled && GuiStyle.inRect(this.mouseX, this.mouseY, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 6, enabled ? (hov ? 0xFF000000 | primary : 0xC8000000 | GuiStyle.blend(0x24242E, primary, 0.35F)) : 0x80303038);
      GuiStyle.textCentered(c, this.textRenderer, label, x + w / 2, y + 5, enabled ? 0xFFFFFFFF : 0xFF8A8A92);
      if (enabled) this.buttons.add(new Btn(x, y, w, h, action));
      return x + w + 4;
   }

   private void drawPanel(DrawContext c, ChessReview r, int primary) {
      int x = this.px + 8, w = this.pw - 16, top = this.by - 4, h = this.sq * 8 + 8;
      GuiStyle.roundedRect(c, this.px, top, this.pw, h, 8, 0xE0121218);
      GuiStyle.roundedOutline(c, this.px, top, this.pw, h, 8, 0x60000000 | primary);
      int y = top + 8;
      GuiStyle.text(c, this.textRenderer, "♞ Game Review", x, y, 0xFF000000 | primary);
      this.small(c, this.saved.result + "  " + this.saved.reason, x, y + 11, 0xB8B8C8);
      y += 24;
      if (r == null) {
         int n = Math.max(1, this.positions.size());
         GuiStyle.text(c, this.textRenderer, "Analyzing the game...", x, y, 0xFFFFFFFF);
         y += 14;
         GuiStyle.roundedRect(c, x, y, w, 8, 4, 0xFF24242C);
         GuiStyle.roundedRect(c, x, y, Math.max(8, w * Math.min(this.progress, n) / n), 8, 4, 0xFF000000 | primary);
         y += 12;
         this.small(c, "Position " + Math.min(this.progress, n) + " of " + n + "  (about " + Math.max(1, (n - this.progress) / 4) + " s left)", x, y, 0xA8A8B4);
      } else {
         // Accuracy and estimated rating
         this.playerLine(c, x, y, w, this.saved.white, ChessGame.WHITE, r.accWhite);
         this.playerLine(c, x, y + 13, w, this.saved.black, ChessGame.BLACK, r.accBlack);
         y += 30;
         // How many of each kind
         int[] kinds = {ChessReview.BRILLIANT, ChessReview.GREAT, ChessReview.BEST, ChessReview.EXCELLENT, ChessReview.GOOD, ChessReview.BOOK, ChessReview.INACCURACY,
            ChessReview.MISTAKE, ChessReview.MISS, ChessReview.BLUNDER};
         int rowH = 9;
         this.small(c, "White", x + w - 58, y - 1, 0xA8A8B4);
         this.small(c, "Black", x + w - 24, y - 1, 0xA8A8B4);
         y += 8;
         for (int k : kinds) {
            this.badge(c, k, x, y, 8);
            this.small(c, ChessReview.NAMES[k], x + 11, y + 1, ChessReview.COLORS[k]);
            this.small(c, String.valueOf(r.count(ChessGame.WHITE, k)), x + w - 52, y + 1, 0xFFFFFF);
            this.small(c, String.valueOf(r.count(ChessGame.BLACK, k)), x + w - 18, y + 1, 0xFFFFFF);
            y += rowH;
         }
         y += 4;
         // Evaluation graph (click to jump there)
         this.graphX = x;
         this.graphY = y;
         this.graphW = w;
         this.graphH = 34;
         this.drawGraph(c, r, primary);
         y += this.graphH + 6;
         // This move
         if (this.ply > 0) {
            int i = this.ply - 1, label = r.label[i];
            String num = (i / 2 + 1) + (i % 2 == 0 ? ". " : "... ");
            this.badge(c, label, x, y, 10);
            GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(num + r.san.get(i) + " " + ChessReview.PHRASES[label], w - 14), x + 14, y + 1,
               0xFF000000 | ChessReview.COLORS[label]);
            y += 12;
            if (!r.bestSan[i].isEmpty() && !r.bestSan[i].equals(r.san.get(i)) && label != ChessReview.BOOK && label != ChessReview.FORCED) {
               this.small(c, "Best was " + r.bestSan[i], x + 14, y, 0x98BC4B);
            }
            y += 9;
         } else {
            this.small(c, "Starting position", x, y + 1, 0xA8A8B4);
            y += 21;
         }
      }
      // Navigation and actions at the bottom
      int by2 = top + h - 26, q = (w - 12) / 4;
      int n = this.positions.size() - 1;
      this.button(c, x, by2 - 22, q, "|<", this.ply > 0, primary, () -> this.ply = 0);
      this.button(c, x + (q + 4), by2 - 22, q, "<", this.ply > 0, primary, () -> this.ply--);
      this.button(c, x + 2 * (q + 4), by2 - 22, q, ">", this.ply < n, primary, () -> this.ply++);
      this.button(c, x + 3 * (q + 4), by2 - 22, q, ">|", this.ply < n, primary, () -> this.ply = n);
      int third = (w - 8) / 3;
      boolean isSaved = ChessArchive.contains(this.saved.id);
      int bx2 = this.button(c, x, by2, third, this.showBest ? "Best: on" : "Best: off", r != null, primary, () -> this.showBest = !this.showBest);
      bx2 = this.button(c, bx2, by2, third, isSaved ? "Saved" : "Save", !isSaved, primary, () -> ChessArchive.add(this.saved));
      this.button(c, bx2, by2, third, "Back", true, primary, this::close);
   }

   private void playerLine(DrawContext c, int x, int y, int w, String name, int color, float acc) {
      GuiStyle.roundedRect(c, x, y, 9, 9, 3, color == ChessGame.WHITE ? 0xFFF4F0E8 : 0xFF2A2A30);
      GuiStyle.roundedOutline(c, x, y, 9, 9, 3, 0xFF8A8A92);
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(name, w - 96), x + 13, y + 1, 0xFFFFFFFF);
      String a = String.format("%.1f", acc);
      GuiStyle.text(c, this.textRenderer, a, x + w - 60 - this.textRenderer.getWidth(a) / 2, y + 1, 0xFF000000 | (acc >= 80 ? 0x98BC4B : acc >= 60 ? 0xF7C045 : 0xE58F2A));
      this.small(c, "~" + ChessReview.estimatedRating(acc), x + w - 30, y + 2, 0xB8B8C8);
   }

   private void drawGraph(DrawContext c, ChessReview r, int primary) {
      int x = this.graphX, y = this.graphY, w = this.graphW, h = this.graphH, n = r.label.length;
      c.fill(x, y, x + w, y + h, 0xFF2A2A30);
      if (n == 0) return;
      for (int i = 0; i < w; i++) {
         float t = i / (float)Math.max(1, w - 1) * n;
         int p = Math.min(n, Math.round(t));
         double white = ChessReview.winChance(this.evalAt(r, p));
         int hh = (int)Math.round(h * white);
         c.fill(x + i, y + h - hh, x + i + 1, y + h, 0xFFE8E8E4);
      }
      c.fill(x, y + h / 2, x + w, y + h / 2 + 1, 0x60808088);
      // Bad moves as dots on the graph
      for (int i = 0; i < n; i++) {
         int lb = r.label[i];
         if (lb == ChessReview.MISTAKE || lb == ChessReview.BLUNDER || lb == ChessReview.BRILLIANT || lb == ChessReview.MISS) {
            int gx = x + Math.round((i + 1) / (float)n * (w - 1));
            int gy = y + h - (int)Math.round(h * ChessReview.winChance(r.evalAfter[i]));
            c.fill(gx - 1, gy - 1, gx + 2, gy + 2, 0xFF000000 | ChessReview.COLORS[lb]);
         }
      }
      int mx = x + Math.round(this.ply / (float)n * (w - 1));
      c.fill(mx, y, mx + 1, y + h, 0xFF000000 | primary);
   }

   // ---- input ----

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      click = FitScale.click(click, this.k);
      double mx = click.x(), my = click.y();
      for (Btn b : new ArrayList<>(this.buttons)) {
         if (GuiStyle.inRect(mx, my, b.x(), b.y(), b.w(), b.h())) {
            b.action().run();
            return true;
         }
      }
      ChessReview r = this.review();
      if (r != null && GuiStyle.inRect(mx, my, this.graphX, this.graphY, this.graphW, this.graphH)) {
         this.ply = Math.max(0, Math.min(this.positions.size() - 1, (int)Math.round((mx - this.graphX) / Math.max(1, this.graphW - 1) * r.label.length)));
         return true;
      }
      if (GuiStyle.inRect(mx, my, this.bx, this.by, this.sq * 8, this.sq * 8) && click.button() == 1) {
         this.flipped = !this.flipped;
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      int n = this.positions.size() - 1;
      this.ply = Math.max(0, Math.min(n, this.ply + (v < 0 ? 1 : -1)));
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int n = this.positions.size() - 1;
      switch (input.key()) {
         case GLFW.GLFW_KEY_LEFT -> this.ply = Math.max(0, this.ply - 1);
         case GLFW.GLFW_KEY_RIGHT -> this.ply = Math.min(n, this.ply + 1);
         case GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_UP -> this.ply = 0;
         case GLFW.GLFW_KEY_END, GLFW.GLFW_KEY_DOWN -> this.ply = n;
         default -> {
            return super.keyPressed(input);
         }
      }
      return true;
   }
}
