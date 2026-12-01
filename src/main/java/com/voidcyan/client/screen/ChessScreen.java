package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.chess.ChessArchive;
import com.voidcyan.client.chess.ChessBot;
import com.voidcyan.client.chess.ChessGame;
import com.voidcyan.client.chess.ChessNet;
import com.voidcyan.client.chess.ChessPieces;
import com.voidcyan.client.chess.ChessStyle;
import com.voidcyan.client.cosmetic.CosmeticRelay;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * Chess. Left: the board in a glowing frame (six themes, smooth or pixel pieces), with pieces that slide, lift when
 * dragged and cast shadows, pulsing move dots, a glowing king in check, a banner (and confetti when you win) at the end.
 * Right: a glass panel. In the lobby, tabs for Friends (challenge by name or from the VoidCyan players online, answer
 * challenges), Bots (five opponents, each with its own face) and Games (saved games to review). In a game, both
 * players' cards (avatar, captured pieces, clock), the move list and the actions.
 */
public class ChessScreen extends Screen {
   private final Screen parent;
   private TextFieldWidget nameField;
   private static int colorChoice = 0, timeIdx = 3;
   private static boolean flipped;
   private static int tab = 0, gamesPage;
   private static final String[] TIME_CHIPS = {"∞", "1m", "3m", "5m", "10m", "3|2"};
   private int sq, bx, by, px, pw;
   /** Draw scale (below 1 when the GUI scale leaves too little room) and the screen size in that scale. */
   private float k = 1.0F;
   private int vw, vh;
   /** Smallest room the board and panel need, in GUI pixels, before the screen drops to a smaller GUI scale. */
   private static final int MIN_W = 540, MIN_H = 290;
   private int selected = -1;
   private List<Integer> targets = new ArrayList<>();
   /** Castling by clicking the other piece: {square to click (the rook or the king), the king's castling move}. */
   private List<int[]> castleClicks = new ArrayList<>();
   private boolean dragging, dropped;
   private double mouseX, mouseY;
   private int promoFrom = -1, promoTo = -1;
   private final long openedAt = System.currentTimeMillis();
   private long lastFrame = System.nanoTime();
   private float tabPill = -1.0F;
   // Slide animation of the last move
   private ChessGame seenGame;
   private int seenLen, animFrom = -1, animTo = -1, animPiece;
   private long animStart;
   // Confetti when you win
   private ChessNet.Session celebrated;
   private final List<float[]> confetti = new ArrayList<>();
   private final Random rng = new Random();

   private record Btn(int x, int y, int w, int h, Runnable action) {
   }

   private final List<Btn> buttons = new ArrayList<>();

   public ChessScreen(Screen parent) {
      super(Text.literal("Chess"));
      this.parent = parent;
   }

   /** Opens on a lobby tab (0 Friends, 1 Bots, 2 Games). */
   public static ChessScreen onTab(Screen parent, int t) {
      tab = Math.max(0, Math.min(2, t));
      return new ChessScreen(parent);
   }

   @Override
   protected void init() {
      this.layout();
      String old = this.nameField != null ? this.nameField.getText() : "";
      this.nameField = new TextFieldWidget(this.textRenderer, this.px + 14, 0, this.pw - 28, 12, Text.literal("Friend's name"));
      this.nameField.setMaxLength(16);
      this.nameField.setDrawsBackground(false);
      this.nameField.setEditableColor(0xFFFFFFFF);
      this.nameField.setPlaceholder(Text.literal("Friend's Minecraft name").formatted(Formatting.DARK_GRAY));
      this.nameField.setText(old);
      this.addDrawableChild(this.nameField);
   }

   private void layout() {
      this.k = FitScale.of(MIN_W, MIN_H);
      this.vw = Math.round(this.width / this.k);
      this.vh = Math.round(this.height / this.k);
      int panel = 236;
      this.sq = Math.max(18, Math.min((this.vh - 56) / 8, (this.vw - panel - 70) / 8));
      int b = this.sq * 8;
      this.bx = Math.max(26, (this.vw - b - panel - 30) / 2 + 6);
      this.by = (this.vh - b) / 2;
      this.px = this.bx + b + 24;
      this.pw = Math.min(panel, this.vw - this.px - 10);
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }

   private static float ease(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private int primary() {
      return VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fillGradient(0, 0, this.width, this.height, 0xE8070812, 0xF00B0D18);
      int p = this.primary(), b = this.sq * 8;
      c.getMatrices().pushMatrix();
      c.getMatrices().scale(this.k, this.k);
      // Soft colored light behind the board and the panel
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), this.bx - b / 2, this.by - b / 2, 0, 0, b * 2, b * 2, 64, 64, 64, 64, 0x30000000 | p);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), this.px - 60, this.by - 40, 0, 0, this.pw + 120, b + 80, 64, 64, 64, 64,
         0x18000000 | GuiStyle.blend(p, 0xA060FF, 0.5F));
      c.getMatrices().popMatrix();
   }

   // ---- board geometry ----

   private boolean whiteBottom() {
      ChessNet.Session s = ChessNet.game;
      boolean black = s != null && !s.local && s.myColor == ChessGame.BLACK;
      return black == flipped;
   }

   private int sqX(int square) {
      int f = square & 7;
      return this.bx + (this.whiteBottom() ? f : 7 - f) * this.sq;
   }

   private int sqY(int square) {
      int r = square >> 3;
      return this.by + (this.whiteBottom() ? 7 - r : r) * this.sq;
   }

   private int squareAt(double mx, double my) {
      int col = (int)Math.floor((mx - this.bx) / this.sq), row = (int)Math.floor((my - this.by) / this.sq);
      if (col < 0 || row < 0 || col > 7 || row > 7) return -1;
      return this.whiteBottom() ? (7 - row) * 8 + col : row * 8 + 7 - col;
   }

   // ---- render ----

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      // Everything below is laid out in the (possibly smaller) fitted GUI scale
      c.getMatrices().pushMatrix();
      c.getMatrices().scale(this.k, this.k);
      this.renderFitted(c, (int)Math.floor(mouseX / this.k), (int)Math.floor(mouseY / this.k), delta);
      c.getMatrices().popMatrix();
   }

   private void renderFitted(DrawContext c, int mouseX, int mouseY, float delta) {
      long nowN = System.nanoTime();
      float dt = Math.min(0.1F, (nowN - this.lastFrame) / 1.0E9F);
      this.lastFrame = nowN;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.buttons.clear();
      ChessNet.Session s = ChessNet.game;
      this.nameField.visible = s == null && tab == 0;
      super.render(c, mouseX, mouseY, delta);
      int primary = this.primary();
      this.trackMoves(s);
      // Board grows in when the screen opens
      float intro = ease((System.currentTimeMillis() - this.openedAt) / 320.0F);
      int b = this.sq * 8;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(this.bx + b / 2.0F, this.by + b / 2.0F);
      c.getMatrices().scale(0.94F + 0.06F * intro, 0.94F + 0.06F * intro);
      c.getMatrices().translate(-(this.bx + b / 2.0F), -(this.by + b / 2.0F));
      this.drawBoard(c, s, primary);
      c.getMatrices().popMatrix();
      if (s == null) this.drawLobby(c, primary, dt);
      else this.drawGame(c, s, primary);
      if (s == null && tab == 0) this.nameField.render(c, mouseX, mouseY, delta);
      this.tickConfetti(c, s, dt);
   }

   /** Notices new moves to slide them in (except the one you just dropped by hand). */
   private void trackMoves(ChessNet.Session s) {
      ChessGame g = s != null ? s.game : null;
      if (g != this.seenGame) {
         this.seenGame = g;
         this.seenLen = g != null ? g.history.size() : 0;
         this.animFrom = -1;
         return;
      }
      if (g == null || g.history.size() == this.seenLen) return;
      if (g.history.size() == this.seenLen + 1 && !this.dropped) {
         int m = g.history.get(g.history.size() - 1);
         this.animFrom = ChessGame.from(m);
         this.animTo = ChessGame.to(m);
         this.animPiece = g.board[this.animTo];
         this.animStart = System.currentTimeMillis();
      }
      this.dropped = false;
      this.seenLen = g.history.size();
   }

   private static final ChessGame LOBBY_BOARD = new ChessGame();

   private void drawBoard(DrawContext c, ChessNet.Session s, int primary) {
      ChessGame g = s != null ? s.game : LOBBY_BOARD;
      int b = this.sq * 8;
      long now = System.currentTimeMillis();
      // Frame: shadow, body, glowing rim
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), this.bx - 30, this.by - 20, 0, 0, b + 60, b + 60, 64, 64, 64, 64, 0xB0000000);
      GuiStyle.roundedRect(c, this.bx - 14, this.by - 14, b + 28, b + 28, 12, 0xFF000000 | ChessStyle.frame());
      c.fillGradient(this.bx - 12, this.by - 12, this.bx + b + 12, this.by + 2, 0x28FFFFFF, 0x00FFFFFF);
      GuiStyle.roundedOutline(c, this.bx - 14, this.by - 14, b + 28, b + 28, 12, 0xA0000000 | primary);
      GuiStyle.roundedOutline(c, this.bx - 2, this.by - 2, b + 4, b + 4, 3, 0x70000000);
      // Squares
      int last = g.history.isEmpty() ? -1 : g.history.get(g.history.size() - 1);
      int hover = s != null && s.myTurn() ? this.squareAt(this.mouseX, this.mouseY) : -1;
      for (int i = 0; i < 64; i++) {
         int x = this.sqX(i), y = this.sqY(i);
         boolean light = ((i & 7) + (i >> 3)) % 2 == 1;
         ChessStyle.square(c, light, x, y, this.sq);
         if (last >= 0 && (ChessGame.from(last) == i || ChessGame.to(last) == i)) c.fill(x, y, x + this.sq, y + this.sq, 0x60000000 | GuiStyle.blend(primary, 0xFFE070, 0.35F));
         if (i == this.selected) c.fill(x, y, x + this.sq, y + this.sq, 0x80000000 | primary);
         if (s != null && s.hint != 0 && (ChessGame.from(s.hint) == i || ChessGame.to(s.hint) == i)) c.fill(x, y, x + this.sq, y + this.sq, 0x9050A0FF);
         if (i == hover && i != this.selected && g.board[i] != 0 && Integer.signum(g.board[i]) == g.side) c.fill(x, y, x + this.sq, y + this.sq, 0x22FFFFFF);
      }
      // Coordinates around the board
      for (int k = 0; k < 8; k++) {
         int file = this.whiteBottom() ? k : 7 - k, rank = this.whiteBottom() ? 7 - k : k;
         this.small(c, String.valueOf((char)('a' + file)), this.bx + k * this.sq + this.sq / 2.0F - 2.0F, this.by + b + 4.0F, 0x9AA4B8);
         this.small(c, String.valueOf((char)('1' + rank)), this.bx - 10.0F, this.by + k * this.sq + this.sq / 2.0F - 3.0F, 0x9AA4B8);
      }
      // King in check glows red
      if (s != null && g.inCheck()) {
         int k = g.king(g.side);
         if (k >= 0) {
            float pulse = 0.75F + 0.25F * (float)Math.sin(now / 160.0);
            int x = this.sqX(k), y = this.sqY(k), r = this.sq;
            c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), x - r / 3, y - r / 3, 0, 0, r + r * 2 / 3, r + r * 2 / 3, 64, 64, 64, 64,
               (int)(255 * pulse) << 24 | 0xFF2020);
         }
      }
      // Pieces (sliding, dragged, with shadows)
      float anim = this.animFrom >= 0 ? ease((now - this.animStart) / 170.0F) : 1.0F;
      if (anim >= 1.0F) this.animFrom = -1;
      int dragFrom = this.dragging ? this.selected : -1;
      int ps = ChessPieces.size();
      for (int i = 0; i < 64; i++) {
         int p = g.board[i];
         if (p == 0 || i == dragFrom || i == this.animTo && this.animFrom >= 0) continue;
         this.piece(c, p, this.sqX(i), this.sqY(i), this.sq, ps, 1.0F);
      }
      if (this.animFrom >= 0 && g.board[this.animTo] == this.animPiece) {
         float x = this.sqX(this.animFrom) + (this.sqX(this.animTo) - this.sqX(this.animFrom)) * anim;
         float y = this.sqY(this.animFrom) + (this.sqY(this.animTo) - this.sqY(this.animFrom)) * anim;
         this.pieceAt(c, this.animPiece, x, y, this.sq, ps, 1.0F + 0.08F * (float)Math.sin(anim * Math.PI));
      }
      // Legal moves: pulsing dots, rings on captures
      float pulse = 0.85F + 0.15F * (float)Math.sin(now / 220.0);
      for (int m : this.targets) {
         int t = ChessGame.to(m), x = this.sqX(t), y = this.sqY(t);
         if (g.board[t] != 0) {
            int w = Math.max(2, this.sq / 12);
            for (int k2 = 0; k2 < w; k2++) GuiStyle.roundedOutline(c, x + k2, y + k2, this.sq - 2 * k2, this.sq - 2 * k2, this.sq / 2 - k2, 0x80000000 | primary);
         } else {
            int d = Math.max(5, (int)(this.sq / 3.6F * pulse));
            GuiStyle.roundedRect(c, x + (this.sq - d) / 2, y + (this.sq - d) / 2, d, d, d / 2, 0x70000000 | GuiStyle.blend(primary, 0x000000, 0.35F));
         }
      }
      // Castling: a ring on the rook (king picked) or the king (rook picked)
      for (int[] cc : this.castleClicks) {
         int x = this.sqX(cc[0]), y = this.sqY(cc[0]), w = Math.max(2, this.sq / 12);
         for (int k2 = 0; k2 < w; k2++) GuiStyle.roundedOutline(c, x + k2, y + k2, this.sq - 2 * k2, this.sq - 2 * k2, this.sq / 2 - k2, (int)(0x90 * pulse) << 24 | primary);
      }
      if (dragFrom >= 0 && g.board[dragFrom] != 0) {
         this.pieceAt(c, g.board[dragFrom], (float)this.mouseX - this.sq * 0.55F, (float)this.mouseY - this.sq * 0.6F, this.sq, ps, 1.12F);
      }
      // Promotion picker over the target file
      if (this.promoTo >= 0) {
         int color = Integer.signum(g.board[this.promoFrom]);
         c.fill(this.bx, this.by, this.bx + b, this.by + b, 0xA0000000);
         int[] order = {ChessGame.QUEEN, ChessGame.KNIGHT, ChessGame.ROOK, ChessGame.BISHOP};
         boolean top = this.sqY(this.promoTo) == this.by;
         int x = this.sqX(this.promoTo);
         GuiStyle.roundedRect(c, x - 3, top ? this.by - 3 : this.by + 4 * this.sq - 3, this.sq + 6, 4 * this.sq + 6, 8, 0xF0F4F6FA);
         for (int k = 0; k < 4; k++) {
            int y = top ? this.by + k * this.sq : this.by + (7 - k) * this.sq;
            boolean hov = GuiStyle.inRect(this.mouseX, this.mouseY, x, y, this.sq, this.sq);
            if (hov) GuiStyle.roundedRect(c, x + 1, y + 1, this.sq - 2, this.sq - 2, 6, 0x40000000 | primary);
            this.piece(c, order[k] * color, x, y, this.sq, ps, hov ? 1.08F : 1.0F);
            final int pt = order[k];
            this.buttons.add(new Btn(x, y, this.sq, this.sq, () -> this.finishPromotion(pt)));
         }
      }
      // End of game banner
      if (s != null && s.over) this.drawBanner(c, s, primary);
   }

   private void piece(DrawContext c, int p, int x, int y, int size, int ts, float scale) {
      this.pieceAt(c, p, x, y, size, ts, scale);
   }

   /** A piece with a soft drop shadow; scale > 1 lifts it (bigger, farther shadow). */
   private void pieceAt(DrawContext c, int p, float x, float y, int size, int ts, float scale) {
      float lift = (scale - 1.0F) * size;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + size / 2.0F, y + size / 2.0F);
      c.getMatrices().scale(scale, scale);
      int sh = Math.max(1, size / 22) + Math.round(lift * 0.6F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, ChessPieces.of(p), -size / 2 + sh, -size / 2 + sh, 0, 0, size, size, ts, ts, ts, ts, 0x55000000);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, ChessPieces.of(p), -size / 2, -size / 2 - Math.round(lift * 0.5F), 0, 0, size, size, ts, ts, ts, ts);
      c.getMatrices().popMatrix();
   }

   private void drawBanner(DrawContext c, ChessNet.Session s, int primary) {
      int b = this.sq * 8, w = Math.min(b - 20, 220), h = 58;
      int x = this.bx + (b - w) / 2, y = this.by + (b - h) / 2;
      boolean win = s.local ? s.winner != 0 : s.winner == s.myColor;
      boolean draw = s.winner == 0;
      int col = draw ? 0xF0C040 : win ? 0x5BE37D : 0xFF5A5A;
      String title = s.endText.startsWith("Checkmate") ? "CHECKMATE" : draw ? "DRAW" : win ? "YOU WIN" : "YOU LOST";
      if (s.local && !draw) title = s.winner == ChessGame.WHITE ? "WHITE WINS" : "BLACK WINS";
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), x - 30, y - 30, 0, 0, w + 60, h + 60, 64, 64, 64, 64, 0x70000000 | col);
      GuiStyle.roundedRect(c, x, y, w, h, 12, 0xF0101420);
      GuiStyle.roundedOutline(c, x, y, w, h, 12, 0xFF000000 | col);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + w / 2.0F, y + 12.0F);
      c.getMatrices().scale(1.8F, 1.8F);
      Text t = Text.literal(title).formatted(Formatting.BOLD);
      c.drawTextWithShadow(this.textRenderer, t, -this.textRenderer.getWidth(t) / 2, 0, 0xFF000000 | col);
      c.getMatrices().popMatrix();
      String sub = this.textRenderer.trimToWidth(s.endText, w - 16);
      GuiStyle.textCentered(c, this.textRenderer, sub, x + w / 2, y + h - 16, 0xFFD8DCE6);
   }

   private void tickConfetti(DrawContext c, ChessNet.Session s, float dt) {
      if (s != null && s.over && s != this.celebrated && (s.local ? s.winner != 0 : s.winner == s.myColor)) {
         this.celebrated = s;
         int b = this.sq * 8;
         for (int i = 0; i < 110; i++) {
            this.confetti.add(new float[]{this.bx + this.rng.nextFloat() * b, this.by - 10 - this.rng.nextFloat() * 60, (this.rng.nextFloat() - 0.5F) * 80,
               40 + this.rng.nextFloat() * 90, this.rng.nextFloat() * 6.28F, Float.intBitsToFloat(java.awt.Color.HSBtoRGB(this.rng.nextFloat(), 0.7F, 1.0F)), 0});
         }
      }
      if (s != this.celebrated && s == null) this.celebrated = null;
      for (int i = this.confetti.size() - 1; i >= 0; i--) {
         float[] p = this.confetti.get(i);
         p[0] += p[2] * dt;
         p[1] += p[3] * dt;
         p[3] += 60 * dt;
         p[4] += dt * 6;
         p[6] += dt;
         if (p[1] > this.vh + 10 || p[6] > 4.0F) {
            this.confetti.remove(i);
            continue;
         }
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(p[0], p[1]);
         c.getMatrices().rotate(p[4]);
         c.fill(-2, -1, 2, 1, 0xFF000000 | Float.floatToRawIntBits(p[5]) & 0xFFFFFF);
         c.getMatrices().popMatrix();
      }
   }

   // ---- small drawing helpers ----

   private void small(DrawContext c, String s, float x, float y, int rgb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.7F, 0.7F);
      c.drawText(this.textRenderer, s, 0, 0, 0xFF000000 | rgb, false);
      c.getMatrices().popMatrix();
   }

   private int button(DrawContext c, int x, int y, int w, int h, String label, boolean enabled, boolean accent, int primary, Runnable action) {
      boolean hov = enabled && GuiStyle.inRect(this.mouseX, this.mouseY, x, y, w, h);
      int lift = hov ? 1 : 0;
      if (accent && enabled) {
         if (hov) c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), x - 10, y - 8, 0, 0, w + 20, h + 16, 64, 64, 64, 64, 0x60000000 | primary);
         GuiStyle.roundedRect(c, x, y - lift, w, h, 7, 0xFF000000 | (hov ? GuiStyle.blend(primary, 0xFFFFFF, 0.15F) : primary));
         c.fillGradient(x + 3, y - lift + 1, x + w - 3, y - lift + h / 2, 0x30FFFFFF, 0x00FFFFFF);
      } else {
         GuiStyle.roundedRect(c, x, y - lift, w, h, 7, enabled ? (hov ? 0xFF2A3040 : 0xFF1C2130) : 0xFF161922);
         GuiStyle.roundedOutline(c, x, y - lift, w, h, 7, enabled ? (hov ? 0xC0000000 | primary : 0x40FFFFFF) : 0x18FFFFFF);
      }
      int tc = enabled ? (accent ? 0xFF0B0E16 : 0xFFFFFFFF) : 0xFF5A6070;
      GuiStyle.textCentered(c, this.textRenderer, label, x + w / 2, y - lift + (h - 8) / 2, accent && enabled ? 0xFF000000 | GuiStyle.blend(0x000000, primary, 0.08F) : tc);
      if (enabled) this.buttons.add(new Btn(x, y, w, h, action));
      return x + w + 5;
   }

   private void chip(DrawContext c, int x, int y, int w, int h, boolean on, int primary, Runnable action) {
      boolean hov = GuiStyle.inRect(this.mouseX, this.mouseY, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 6, on ? 0xFF000000 | GuiStyle.blend(primary, 0x0B0E16, 0.55F) : hov ? 0xFF232838 : 0xFF181C28);
      GuiStyle.roundedOutline(c, x, y, w, h, 6, on ? 0xFF000000 | primary : hov ? 0x50FFFFFF : 0x22FFFFFF);
      this.buttons.add(new Btn(x, y, w, h, action));
   }

   private void card(DrawContext c, int x, int y, int w, int h, int primary, boolean glow) {
      GuiStyle.roundedRect(c, x, y, w, h, 8, 0xD0151926);
      c.fillGradient(x + 2, y + 1, x + w - 2, y + Math.min(h, 14), 0x14FFFFFF, 0x00FFFFFF);
      GuiStyle.roundedOutline(c, x, y, w, h, 8, glow ? 0xC0000000 | primary : 0x26FFFFFF);
   }

   private void sectionTitle(DrawContext c, String s, int x, int y) {
      c.drawText(this.textRenderer, Text.literal(s.toUpperCase()).formatted(Formatting.BOLD), x, y, 0xFF8C96AA, false);
   }

   /** The panel's glass body and header with the board / piece style chips. */
   private int panel(DrawContext c, int primary) {
      int top = this.by - 14, h = this.sq * 8 + 28;
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), this.px - 24, top - 16, 0, 0, this.pw + 48, h + 32, 64, 64, 64, 64, 0x90000000);
      GuiStyle.roundedRect(c, this.px, top, this.pw, h, 14, 0xEE0E111B);
      c.fillGradient(this.px + 2, top + 2, this.px + this.pw - 2, top + 70, 0x26000000 | primary, 0x00000000 | primary);
      GuiStyle.roundedOutline(c, this.px, top, this.pw, h, 14, 0x70000000 | primary);
      int x = this.px + 12;
      // Logo knight + title
      this.piece(c, ChessGame.KNIGHT, x - 2, top + 6, 22, ChessPieces.size(), 1.0F);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 24, top + 10);
      c.getMatrices().scale(1.45F, 1.45F);
      c.drawText(this.textRenderer, Text.literal("CHESS").formatted(Formatting.BOLD), 0, 0, 0xFFFFFFFF, true);
      c.getMatrices().popMatrix();
      this.small(c, "VoidCyan", x + 25, top + 24, primary);
      // Style chips: board theme, pieces
      int cw = 56, cy = top + 9, cx = this.px + this.pw - 12 - cw * 2 - 4;
      this.chip(c, cx, cy, cw, 16, false, primary, () -> ChessStyle.theme = (ChessStyle.theme + 1) % ChessStyle.THEMES.length);
      GuiStyle.roundedRect(c, cx + 4, cy + 4, 8, 8, 2, 0xFF000000 | ChessStyle.squareColor(true));
      c.fill(cx + 8, cy + 4, cx + 12, cy + 8, 0xFF000000 | ChessStyle.squareColor(false));
      c.fill(cx + 4, cy + 8, cx + 8, cy + 12, 0xFF000000 | ChessStyle.squareColor(false));
      this.small(c, ChessStyle.THEMES[ChessStyle.theme], cx + 15, cy + 5, 0xD8DCE6);
      int cx2 = cx + cw + 4;
      this.chip(c, cx2, cy, cw, 16, false, primary, () -> ChessPieces.style = (ChessPieces.style + 1) % ChessPieces.STYLES.length);
      this.piece(c, ChessGame.QUEEN, cx2 + 2, cy + 1, 14, ChessPieces.size(), 1.0F);
      this.small(c, ChessPieces.STYLES[ChessPieces.style], cx2 + 17, cy + 5, 0xD8DCE6);
      return top + 40;
   }

   private void avatarLetter(DrawContext c, String name, int x, int y, int size) {
      int col = ChessStyle.avatarColor(name);
      GuiStyle.roundedRect(c, x, y, size, size, size / 3, 0xFF000000 | col);
      String l = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
      GuiStyle.textCentered(c, this.textRenderer, l, x + size / 2, y + (size - 8) / 2, 0xFFFFFFFF);
   }

   /** A player's head if we can see their skin (same server), else a letter avatar. */
   private void avatarPlayer(DrawContext c, String name, int x, int y, int size) {
      if (this.client.player != null && name.equalsIgnoreCase(this.client.player.getName().getString())) {
         PlayerSkinDrawer.draw(c, this.client.player.getSkin(), x, y, size);
         return;
      }
      PlayerListEntry e = this.client.getNetworkHandler() != null ? this.client.getNetworkHandler().getPlayerListEntry(name) : null;
      if (e != null) PlayerSkinDrawer.draw(c, e.getSkinTextures(), x, y, size);
      else this.avatarLetter(c, name, x, y, size);
   }

   // ---- lobby ----

   private void drawLobby(DrawContext c, int primary, float dt) {
      int y = this.panel(c, primary);
      int x = this.px + 12, w = this.pw - 24;
      // Sliding segmented tabs
      String[] tabs = {"Friends", "Bots", "Games"};
      int tw = w / 3;
      GuiStyle.roundedRect(c, x, y, w, 22, 9, 0xFF131724);
      float target = x + tab * tw;
      if (this.tabPill < 0) this.tabPill = target;
      this.tabPill += (target - this.tabPill) * (1.0F - (float)Math.exp(-dt * 16.0F));
      GuiStyle.roundedRect(c, Math.round(this.tabPill) + 2, y + 2, tw - 4, 18, 7, 0xFF000000 | primary);
      for (int i = 0; i < 3; i++) {
         final int t = i;
         boolean on = tab == i;
         GuiStyle.textCentered(c, this.textRenderer, tabs[i], x + i * tw + tw / 2, y + 7, on ? 0xFF0B0E16 : 0xFFB0B8C8);
         this.buttons.add(new Btn(x + i * tw, y, tw, 22, () -> tab = t));
      }
      y += 30;
      switch (tab) {
         case 1 -> this.drawBots(c, x, y, w, primary);
         case 2 -> this.drawGames(c, x, y, w, primary);
         default -> this.drawFriends(c, x, y, w, primary);
      }
   }

   private int colorAndTime(DrawContext c, int x, int y, int w, int primary) {
      // Play as: white king / random / black king
      int cw = (w - 10) / 3;
      for (int i = 0; i < 3; i++) {
         final int k = i == 0 ? 1 : i == 1 ? 0 : 2;
         int cx = x + i * (cw + 5);
         this.chip(c, cx, y, cw, 22, colorChoice == k, primary, () -> colorChoice = k);
         if (k == 1) this.piece(c, ChessGame.KING, cx + 4, y + 2, 18, ChessPieces.size(), 1.0F);
         else if (k == 2) this.piece(c, -ChessGame.KING, cx + 4, y + 2, 18, ChessPieces.size(), 1.0F);
         else {
            this.piece(c, ChessGame.KING, cx + 2, y + 2, 18, ChessPieces.size(), 1.0F);
            this.piece(c, -ChessGame.KING, cx + 9, y + 2, 18, ChessPieces.size(), 1.0F);
         }
         this.small(c, k == 1 ? "White" : k == 2 ? "Black" : "Random", cx + (k == 0 ? 29 : 24), y + 8, 0xD8DCE6);
      }
      y += 27;
      int tw = (w - 25) / 6;
      for (int i = 0; i < TIME_CHIPS.length; i++) {
         final int k = i;
         int cx = x + i * (tw + 5);
         this.chip(c, cx, y, tw, 18, timeIdx == k, primary, () -> timeIdx = k);
         GuiStyle.textCentered(c, this.textRenderer, TIME_CHIPS[i], cx + tw / 2, y + 5, timeIdx == k ? 0xFFFFFFFF : 0xFFB0B8C8);
      }
      return y + 24;
   }

   private void drawFriends(DrawContext c, int x, int y, int w, int primary) {
      boolean on = CosmeticRelay.connected();
      GuiStyle.roundedRect(c, x, y + 1, 6, 6, 3, 0xFF000000 | (!CosmeticRelay.enabled ? 0xFF6060 : on ? 0x5BE37D : 0xF0C040));
      this.small(c, !CosmeticRelay.enabled ? "Online Relay is off (Wardrobe > Settings)" : on ? "Connected" : "Connecting...", x + 10, y + 1, 0xA8B0C0);
      y += 12;
      this.sectionTitle(c, "Challenge a friend", x, y);
      y += 12;
      // Name box (the text field draws inside it)
      boolean focus = this.nameField.isFocused();
      GuiStyle.roundedRect(c, x, y, w, 22, 7, 0xFF0A0D16);
      GuiStyle.roundedOutline(c, x, y, w, 22, 7, focus ? 0xFF000000 | primary : 0x30FFFFFF);
      this.nameField.setX(x + 8);
      this.nameField.setY(y + 7);
      this.nameField.setWidth(w - 16);
      y += 28;
      y = this.colorAndTime(c, x, y, w, primary);
      if (ChessNet.pendingGid != null) {
         this.button(c, x, y, w, 22, "Waiting for " + ChessNet.pendingTo + "...  (cancel)", true, false, primary, ChessNet::cancelInvite);
      } else {
         this.button(c, x, y, w, 22, "Send Challenge", ChessNet.online() && !this.nameField.getText().isBlank(), true, primary,
            () -> ChessNet.invite(this.nameField.getText(), colorChoice, timeIdx));
      }
      y += 26;
      if (!ChessNet.status.isEmpty()) {
         this.small(c, ChessNet.status, x, y, 0xF0C040);
         y += 10;
      }
      int bottom = this.by + this.sq * 8 - 4;
      // Challenges for you
      for (ChessNet.Invite inv : new ArrayList<>(ChessNet.INVITES)) {
         if (y > bottom - 60) break;
         this.card(c, x, y, w, 30, primary, true);
         this.avatarPlayer(c, inv.from(), x + 6, y + 6, 18);
         GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(inv.from(), w - 130), x + 30, y + 6, 0xFFFFFFFF);
         this.small(c, "challenges you", x + 30, y + 17, 0xA8B0C0);
         this.button(c, x + w - 98, y + 6, 46, 18, "Accept", true, true, primary, () -> ChessNet.accept(inv));
         this.button(c, x + w - 48, y + 6, 42, 18, "No", true, false, primary, () -> ChessNet.decline(inv));
         y += 34;
      }
      var online = new ArrayList<>(CosmeticRelay.onlineNames());
      // Friends Only: just your friends (handy when hundreds of VoidCyan players are on)
      if (ChessNet.friendsOnly) online.removeIf(n -> com.voidcyan.client.social.FriendManager.friends.stream().noneMatch(f -> f.equalsIgnoreCase(n)));
      y += 2;
      this.sectionTitle(c, (ChessNet.friendsOnly ? "Friends online  " : "Online now  ") + online.size(), x, y);
      this.button(c, x + w - 92, y - 4, 92, 15, "Friends only: " + (ChessNet.friendsOnly ? "on" : "off"), true, ChessNet.friendsOnly, primary, () -> {
         ChessNet.friendsOnly = !ChessNet.friendsOnly;
         VoidCyanClient.markConfigDirty();
      });
      y += 15;
      if (online.isEmpty()) {
         this.small(c, ChessNet.friendsOnly ? "None of your friends are online right now." : "No other VoidCyan players online right now.", x, y, 0x6A7284);
         y += 10;
      }
      for (String name : online) {
         if (y > bottom - 44) break;
         boolean hov = GuiStyle.inRect(this.mouseX, this.mouseY, x, y, w, 22);
         GuiStyle.roundedRect(c, x, y, w, 22, 7, hov ? 0xFF1C2130 : 0xFF141824);
         this.avatarPlayer(c, name, x + 4, y + 3, 16);
         GuiStyle.roundedRect(c, x + 16, y + 15, 6, 6, 3, 0xFF5BE37D);
         GuiStyle.text(c, this.textRenderer, name, x + 26, y + 7, 0xFFFFFFFF);
         this.button(c, x + w - 52, y + 2, 48, 18, "Invite", ChessNet.online() && ChessNet.pendingGid == null, false, primary,
            () -> ChessNet.invite(name, colorChoice, timeIdx));
         y += 25;
      }
      this.button(c, x, bottom - 18, w, 18, "Allow challenges: " + (ChessNet.acceptInvites ? "on" : "off"), true, false, primary, () -> {
         ChessNet.acceptInvites = !ChessNet.acceptInvites;
         VoidCyanClient.markConfigDirty();
      });
   }

   private void drawBots(DrawContext c, int x, int y, int w, int primary) {
      y = this.colorAndTime(c, x, y, w, primary);
      int bottom = this.by + this.sq * 8 - 4;
      int[] tints = {0x9A9A9A, 0x5BE37D, 0xC8A060, 0xB070FF, 0x8A8AA0};
      int cardH = Math.max(30, Math.min(38, (bottom - 26 - y) / ChessBot.LEVELS.length - 4));
      for (int i = 0; i < ChessBot.LEVELS.length; i++) {
         ChessBot.Level lv = ChessBot.LEVELS[i];
         boolean hov = GuiStyle.inRect(this.mouseX, this.mouseY, x, y, w, cardH);
         this.card(c, x, y, w, cardH, primary, hov);
         int fs = cardH - 10;
         GuiStyle.roundedRect(c, x + 4, y + 4, fs + 2, fs + 2, 4, 0xFF000000 | tints[i]);
         ChessStyle.face(c, i, x + 5, y + 5, fs);
         int tx = x + fs + 12;
         GuiStyle.text(c, this.textRenderer, lv.name(), tx, y + 5, 0xFFFFFFFF);
         String elo = String.valueOf(lv.elo());
         int ew = this.textRenderer.getWidth(elo) + 8, ex = tx + this.textRenderer.getWidth(lv.name()) + 5;
         GuiStyle.roundedRect(c, ex, y + 3, ew, 12, 5, 0xFF000000 | GuiStyle.blend(tints[i], 0x101420, 0.5F));
         GuiStyle.textCentered(c, this.textRenderer, elo, ex + ew / 2, y + 5, 0xFFFFFFFF);
         this.small(c, this.textRenderer.trimToWidth(lv.about(), (int)((w - fs - 20) / 0.7F)), tx, y + cardH - 11, 0xA0A8B8);
         // Difficulty pips
         for (int k = 0; k < 5; k++) {
            GuiStyle.roundedRect(c, x + w - 38 + k * 7, y + 6, 5, 5, 2, k <= i ? 0xFF000000 | tints[i] : 0xFF2A3040);
         }
         final int level = i;
         this.buttons.add(new Btn(x, y, w, cardH, () -> {
            ChessNet.startBot(level, colorChoice, timeIdx);
            this.clearSelection();
         }));
         y += cardH + 4;
      }
      this.button(c, x, bottom - 18, w, 18, "Two players, one screen", true, false, primary, () -> ChessNet.startLocal(timeIdx));
   }

   private void drawGames(DrawContext c, int x, int y, int w, int primary) {
      this.button(c, x, y, w, 18, "Auto-save games: " + (ChessArchive.autoSave ? "on" : "off"), true, false, primary, () -> {
         ChessArchive.autoSave = !ChessArchive.autoSave;
         VoidCyanClient.markConfigDirty();
      });
      y += 24;
      var games = ChessArchive.games();
      if (games.isEmpty()) {
         this.card(c, x, y, w, 44, primary, false);
         this.piece(c, -ChessGame.ROOK, x + 6, y + 8, 28, ChessPieces.size(), 1.0F);
         GuiStyle.text(c, this.textRenderer, "No saved games yet", x + 40, y + 10, 0xFFFFFFFF);
         this.small(c, "Finish a game, then review every move.", x + 40, y + 23, 0xA0A8B8);
         return;
      }
      int rowH = 36, bottom = this.by + this.sq * 8 - 26;
      int perPage = Math.max(1, (bottom - y) / rowH);
      int pages = (games.size() + perPage - 1) / perPage;
      gamesPage = Math.max(0, Math.min(gamesPage, pages - 1));
      java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MMM d, HH:mm");
      String me = this.client.getSession() != null ? this.client.getSession().getUsername() : "";
      for (int i = gamesPage * perPage; i < Math.min(games.size(), (gamesPage + 1) * perPage); i++) {
         var g = games.get(i);
         boolean meWhite = g.white.equalsIgnoreCase(me) || g.white.equals("Player 1");
         String res = g.result.equals("1/2-1/2") ? "D" : g.result.equals("*") ? "-" : (g.result.equals("1-0") == meWhite) ? "W" : "L";
         int rc = res.equals("D") ? 0xF0C040 : res.equals("W") ? 0x5BE37D : res.equals("L") ? 0xFF5A5A : 0x8A8A92;
         this.card(c, x, y, w, rowH - 4, primary, false);
         GuiStyle.roundedRect(c, x + 5, y + 6, 20, 20, 6, 0xFF000000 | GuiStyle.blend(rc, 0x101420, 0.35F));
         GuiStyle.textCentered(c, this.textRenderer, res, x + 15, y + 12, 0xFFFFFFFF);
         String vs = this.textRenderer.trimToWidth(g.white + " vs " + g.black, w - 100);
         GuiStyle.text(c, this.textRenderer, vs, x + 31, y + 6, 0xFFFFFFFF);
         String info = (g.moves.size() + 1) / 2 + " moves  " + fmt.format(new java.util.Date(g.date));
         if (g.review != null) info += String.format("  %.0f%% / %.0f%%", g.review.accWhite, g.review.accBlack);
         this.small(c, info, x + 31, y + 18, 0xA0A8B8);
         this.button(c, x + w - 70, y + 7, 46, 18, "Review", true, true, primary, () -> this.client.setScreen(new ChessReviewScreen(this, g)));
         this.button(c, x + w - 21, y + 7, 16, 18, "x", true, false, primary, () -> ChessArchive.remove(g));
         y += rowH;
      }
      if (pages > 1) {
         int half = (w - 5) / 2;
         this.button(c, x, bottom + 6, half, 18, "< Newer", gamesPage > 0, false, primary, () -> gamesPage--);
         this.button(c, x + half + 5, bottom + 6, half, 18, "Older >", gamesPage < pages - 1, false, primary, () -> gamesPage++);
      }
   }

   // ---- in game ----

   private void drawGame(DrawContext c, ChessNet.Session s, int primary) {
      int top = this.panel(c, primary) - 4;
      int x = this.px + 12, w = this.pw - 24, bottomEdge = this.by + this.sq * 8 + 10;
      boolean bottomWhite = this.whiteBottom();
      int topColor = bottomWhite ? ChessGame.BLACK : ChessGame.WHITE, botColor = -topColor;
      this.playerCard(c, s, x, top, w, topColor, primary);
      int cardH = 40;
      int actionsY = bottomEdge - cardH - 6;
      this.playerCard(c, s, x, actionsY + 2, w, botColor, primary);
      int y = top + cardH + 6;
      // Status
      String status;
      int col = 0xFFFFFF;
      if (s.over) {
         status = s.endText;
         col = s.winner == 0 ? 0xF0C040 : s.local || s.winner == s.myColor ? 0x5BE37D : 0xFF6060;
      } else if (s.local) {
         status = (s.game.side == ChessGame.WHITE ? "White" : "Black") + " to move" + (s.game.inCheck() ? " - check!" : "");
      } else if (s.myTurn()) {
         status = "Your move" + (s.game.inCheck() ? " - you're in check!" : "");
         col = 0x5BE37D;
      } else {
         status = s.opponent + " is thinking..." + (s.game.inCheck() ? " (check)" : "");
         col = 0xB0B8C8;
      }
      GuiStyle.roundedRect(c, x, y, w, 18, 7, 0xFF000000 | GuiStyle.blend(col, 0x101420, 0.82F));
      GuiStyle.roundedOutline(c, x, y, w, 18, 7, 0x60000000 | col);
      GuiStyle.textCentered(c, this.textRenderer, this.textRenderer.trimToWidth(status, w - 10), x + w / 2, y + 5, 0xFF000000 | col);
      y += 22;
      if (!s.online() && !ChessNet.status.isEmpty()) {
         this.small(c, ChessNet.status, x + 2, y, 0xF0C040);
         y += 9;
      }
      // Actions (bottom up)
      int by2 = actionsY - 24;
      int third = (w - 10) / 3;
      int bx2;
      if (s.over) {
         bx2 = this.button(c, x, by2, third, 20, "Review", !s.game.history.isEmpty(), true, primary,
            () -> this.client.setScreen(new ChessReviewScreen(this, ChessNet.forReview(s))));
         bx2 = this.button(c, bx2, by2, third, 20, s.savedId != null ? "Saved" : "Save", s.savedId == null && !s.game.history.isEmpty(), false, primary,
            () -> ChessNet.save(s));
         this.button(c, bx2, by2, third, 20, "Rematch", s.local || s.bot != null || ChessNet.online(), false, primary, ChessNet::rematch);
         by2 -= 24;
         this.button(c, x, by2, w, 20, "Back to lobby", true, false, primary, () -> {
            ChessNet.leave();
            this.clearSelection();
         });
      } else {
         bx2 = this.button(c, x, by2, third, 20, s.iOfferDraw ? "Offered" : "½ Draw", !s.local && !s.iOfferDraw, false, primary, ChessNet::offerDraw);
         bx2 = this.button(c, bx2, by2, third, 20, "⚑ Resign", true, false, primary, ChessNet::resign);
         this.button(c, bx2, by2, third, 20, "⇅ Flip", true, false, primary, () -> flipped = !flipped);
         if (!s.online()) {
            by2 -= 24;
            int half = (w - 5) / 2;
            this.button(c, x, by2, half, 20, "↶ Undo", !s.game.history.isEmpty(), false, primary, () -> {
               ChessNet.undo();
               this.clearSelection();
            });
            this.button(c, x + half + 5, by2, half, 20, s.hintTask() ? "Thinking..." : "✦ Hint", s.myTurn() && !s.hintTask(), false, primary, ChessNet::hint);
         }
      }
      if (s.theyOfferDraw && !s.over) {
         by2 -= 26;
         this.card(c, x, by2, w, 22, primary, true);
         this.small(c, s.opponent + " offers a draw", x + 6, by2 + 8, 0xF0C040);
         this.button(c, x + w - 92, by2 + 2, 44, 18, "Accept", true, true, primary, ChessNet::offerDraw);
         this.button(c, x + w - 46, by2 + 2, 42, 18, "No", true, false, primary, ChessNet::declineDraw);
      }
      // Move list fills the space in between
      int listTop = y, listBottom = by2 - 6;
      if (listBottom - listTop > 20) this.moveList(c, s, x, listTop, w, listBottom - listTop, primary);
   }

   private void moveList(DrawContext c, ChessNet.Session s, int x, int y, int w, int h, int primary) {
      this.card(c, x, y, w, h, primary, false);
      List<String> sans = s.game.san;
      int pairs = (sans.size() + 1) / 2, rowH = 11;
      int rows = Math.max(1, (h - 6) / rowH);
      int first = Math.max(0, pairs - rows);
      if (sans.isEmpty()) this.small(c, "Moves will show up here", x + 8, y + 7, 0x6A7284);
      int ry = y + 3;
      for (int i = first; i < pairs; i++) {
         if (i % 2 == 0) c.fill(x + 3, ry, x + w - 3, ry + rowH, 0x10FFFFFF);
         this.small(c, (i + 1) + ".", x + 7, ry + 2, 0x6A7284);
         for (int k = 0; k < 2; k++) {
            int idx = i * 2 + k;
            if (idx >= sans.size()) break;
            boolean last = idx == sans.size() - 1;
            int mx = x + 30 + k * (w - 34) / 2;
            if (last) GuiStyle.roundedRect(c, mx - 3, ry, (w - 40) / 2, rowH, 3, 0x60000000 | primary);
            this.small(c, sans.get(idx), mx, ry + 2, last ? 0xFFFFFF : 0xC8CED8);
         }
         ry += rowH;
      }
   }

   /** Avatar, name, rating or status, captured pieces with the material lead, and the clock. */
   private void playerCard(DrawContext c, ChessNet.Session s, int x, int y, int w, int color, int primary) {
      boolean toMove = !s.over && s.game.side == color;
      boolean opponent = !s.local && s.myColor != color;
      int h = 38;
      this.card(c, x, y, w, h, primary, toMove);
      // Avatar
      int av = 28;
      if (s.local) {
         GuiStyle.roundedRect(c, x + 5, y + 5, av, av, 8, color == ChessGame.WHITE ? 0xFFE8E2D6 : 0xFF2A2A32);
         this.piece(c, ChessGame.KING * color, x + 5, y + 5, av, ChessPieces.size(), 1.0F);
      } else if (opponent && s.bot != null) {
         ChessStyle.face(c, s.botLevel, x + 5, y + 5, av);
      } else {
         String n = opponent ? s.opponent : this.client.getSession() != null ? this.client.getSession().getUsername() : "You";
         this.avatarPlayer(c, n, x + 5, y + 5, av);
      }
      if (toMove) GuiStyle.roundedOutline(c, x + 4, y + 4, av + 2, av + 2, 4, 0xFF000000 | primary);
      // Name and subtitle
      String name = s.local ? (color == ChessGame.WHITE ? "White" : "Black") : opponent ? (s.bot != null ? s.bot.name() : s.opponent) : "You";
      int tx = x + av + 11;
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(name, w - av - 80), tx, y + 6, 0xFFFFFFFF);
      String sub;
      int subCol = 0xA0A8B8;
      if (opponent && s.bot != null) {
         sub = s.botThinking() ? "thinking" + ".".repeat((int)(System.currentTimeMillis() / 300L % 4L)) : "Bot  " + s.bot.elo();
         if (s.botThinking()) subCol = 0xF0C040;
      } else if (opponent) {
         boolean on = CosmeticRelay.lookup(s.opponent) != null;
         sub = on ? "online" : "offline";
         subCol = on ? 0x5BE37D : 0x8A8A92;
      } else {
         sub = color == ChessGame.WHITE ? "White" : "Black";
      }
      // Captured pieces (what this color has taken) and the lead
      int[] taken = captured(s.game, color);
      int cx = tx;
      int iconS = 11;
      for (int t = ChessGame.QUEEN; t >= ChessGame.PAWN; t--) {
         for (int k = 0; k < taken[t]; k++) {
            this.piece(c, -color * t, cx, y + h - iconS - 4, iconS, ChessPieces.size(), 1.0F);
            cx += 6;
         }
         if (taken[t] > 0) cx += 3;
      }
      int lead = material(s.game, color) - material(s.game, -color);
      if (lead > 0) this.small(c, "+" + lead, cx + 2, y + h - 11, 0xC8CED8);
      if (cx == tx) this.small(c, sub, tx, y + 19, subCol);
      else this.small(c, sub, tx + this.textRenderer.getWidth(this.textRenderer.trimToWidth(name, w - av - 80)) + 5, y + 8, subCol);
      // Clock
      int cw = 58, ch = 22, kx = x + w - cw - 5, ky = y + (h - ch) / 2;
      if (s.timed) {
         long t = s.timeLeft(color);
         boolean low = t < 10_000L;
         String clock = t >= 10_000L ? String.format("%d:%02d", t / 60_000L, t / 1000L % 60L) : String.format("0:%02d.%d", t / 1000L, t / 100L % 10L);
         int bg = toMove ? (low ? 0xFFC03030 : 0xFF000000 | primary) : 0xFF0A0D16;
         if (toMove && low && System.currentTimeMillis() / 400L % 2L == 0L) bg = 0xFFE04848;
         GuiStyle.roundedRect(c, kx, ky, cw, ch, 7, bg);
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(kx + cw / 2.0F, ky + 5.0F);
         c.getMatrices().scale(1.3F, 1.3F);
         Text tt = Text.literal(clock).formatted(Formatting.BOLD);
         c.drawText(this.textRenderer, tt, -this.textRenderer.getWidth(tt) / 2, 0, toMove ? 0xFF0B0E16 : 0xFFE8ECF4, false);
         c.getMatrices().popMatrix();
      } else if (toMove) {
         float pulse = 0.6F + 0.4F * (float)Math.sin(System.currentTimeMillis() / 250.0);
         GuiStyle.roundedRect(c, x + w - 14, y + h / 2 - 4, 8, 8, 4, (int)(255 * pulse) << 24 | primary);
      }
   }

   private static final int[] START = {0, 8, 2, 2, 2, 1, 1};
   private static final int[] VAL = {0, 1, 3, 3, 5, 9, 0};

   /** How many of each piece type `color` has captured from the other side. */
   private static int[] captured(ChessGame g, int color) {
      int[] left = new int[7];
      for (int p : g.board) if (p != 0 && Integer.signum(p) == -color) left[Math.abs(p)]++;
      int[] out = new int[7];
      for (int t = 1; t <= 5; t++) out[t] = Math.max(0, START[t] - left[t]);
      return out;
   }

   private static int material(ChessGame g, int color) {
      int m = 0;
      for (int p : g.board) if (p != 0 && Integer.signum(p) == color) m += VAL[Math.abs(p)];
      return m;
   }

   // ---- input ----

   private void clearSelection() {
      this.selected = -1;
      this.targets = new ArrayList<>();
      this.castleClicks = new ArrayList<>();
      this.dragging = false;
   }

   /** Dev visual test: pick a square / click a square as the player would. */
   void uiTestSelect(int square) {
      this.select(ChessNet.game, square);
   }

   boolean uiTestClick(int square) {
      return this.tryMove(ChessNet.game, square, false);
   }

   private void select(ChessNet.Session s, int square) {
      this.selected = square;
      this.targets = new ArrayList<>();
      this.castleClicks = new ArrayList<>();
      for (int m : s.game.legal()) {
         if (ChessGame.from(m) == square) this.targets.add(m);
         // Castling (the king moving two squares): with the king picked, its rook can be clicked; with the rook, the king
         int from = ChessGame.from(m), to = ChessGame.to(m);
         if (Math.abs(s.game.board[from]) != ChessGame.KING || Math.abs(to - from) != 2) continue;
         int rook = to > from ? from + 3 : from - 4;
         if (square == from) this.castleClicks.add(new int[]{rook, m});
         else if (square == rook) this.castleClicks.add(new int[]{from, m});
      }
   }

   private boolean canMove(ChessNet.Session s, int square) {
      int p = s.game.board[square];
      return s.myTurn() && p != 0 && Integer.signum(p) == s.game.side;
   }

   /** Tries to move the selected piece to `to` (opens the promotion picker when needed). */
   private boolean tryMove(ChessNet.Session s, int to, boolean byDrag) {
      for (int[] cc : this.castleClicks) {
         if (cc[0] != to) continue;
         // The king slides over even when the rook was dragged
         this.dropped = false;
         ChessNet.play(cc[1]);
         this.clearSelection();
         return true;
      }
      for (int m : this.targets) {
         if (ChessGame.to(m) != to) continue;
         if (ChessGame.promo(m) != 0) {
            this.promoFrom = ChessGame.from(m);
            this.promoTo = to;
            this.dragging = false;
            return true;
         }
         this.dropped = byDrag;
         ChessNet.play(m);
         this.clearSelection();
         return true;
      }
      return false;
   }

   private void finishPromotion(int type) {
      ChessNet.Session s = ChessNet.game;
      if (s != null) {
         for (int m : this.targets) {
            if (ChessGame.from(m) == this.promoFrom && ChessGame.to(m) == this.promoTo && ChessGame.promo(m) == type) {
               ChessNet.play(m);
               break;
            }
         }
      }
      this.promoFrom = -1;
      this.promoTo = -1;
      this.clearSelection();
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      click = FitScale.click(click, this.k);
      double mx = click.x(), my = click.y();
      if (click.button() == 0) {
         for (Btn b : new ArrayList<>(this.buttons)) {
            if (GuiStyle.inRect(mx, my, b.x(), b.y(), b.w(), b.h())) {
               b.action().run();
               return true;
            }
         }
      }
      if (this.promoTo >= 0) {
         this.promoFrom = -1;
         this.promoTo = -1;
         this.clearSelection();
         return true;
      }
      ChessNet.Session s = ChessNet.game;
      int square = this.squareAt(mx, my);
      if (s != null && square >= 0 && click.button() == 0) {
         if (this.selected >= 0 && this.tryMove(s, square, false)) return true;
         if (this.canMove(s, square)) {
            this.select(s, square);
            this.dragging = true;
         } else {
            this.clearSelection();
         }
         return true;
      }
      if (s != null && click.button() == 1) {
         this.clearSelection();
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseReleased(Click click) {
      click = FitScale.click(click, this.k);
      ChessNet.Session s = ChessNet.game;
      if (this.dragging && s != null) {
         this.dragging = false;
         int square = this.squareAt(click.x(), click.y());
         // Dropped on a legal square: move; otherwise keep it selected for a click-click move
         if (square >= 0 && square != this.selected) this.tryMove(s, square, true);
         return true;
      }
      return super.mouseReleased(click);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (ChessNet.game == null && this.nameField.isFocused() && (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER)) {
         ChessNet.invite(this.nameField.getText(), colorChoice, timeIdx);
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      return super.mouseDragged(FitScale.click(click, this.k), offsetX / this.k, offsetY / this.k);
   }

   @Override
   public void resize(int width, int height) {
      super.resize(width, height);
      this.layout();
   }
}
