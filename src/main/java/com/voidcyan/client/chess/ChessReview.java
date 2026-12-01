package com.voidcyan.client.chess;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Game review, chess.com style. The engine looks at every position of the game; each move is judged by how much it
 * changed the mover's chance of winning (expected points, from the engine's evaluation), then labeled Brilliant,
 * Great, Best, Excellent, Good, Book, Inaccuracy, Mistake, Miss or Blunder (or Forced when it was the only move).
 * Accuracy per player comes from the same numbers (the formula Lichess publishes), plus a rough game rating.
 */
public final class ChessReview {
   public static final int BRILLIANT = 0, GREAT = 1, BEST = 2, EXCELLENT = 3, GOOD = 4, BOOK = 5, INACCURACY = 6, MISTAKE = 7, MISS = 8, BLUNDER = 9, FORCED = 10;
   public static final String[] NAMES = {"Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Miss", "Blunder", "Forced"};
   public static final String[] SYMBOLS = {"!!", "!", "★", "✓", "✓", "B", "?!", "?", "✗", "??", "→"};
   public static final int[] COLORS = {0x1BADA6, 0x5C8BB0, 0x98BC4B, 0x96BC4B, 0x96AF8B, 0xA88865, 0xF7C045, 0xE58F2A, 0xEE6B55, 0xCA3431, 0x8A8A92};
   public static final String[] PHRASES = {"is brilliant", "is a great move", "is the best move", "is excellent", "is good", "is a book move", "is an inaccuracy",
      "is a mistake", "is a miss", "is a blunder", "is forced"};

   /** Per move: label, eval after it (centipawns, white's view; mates as +-10000-ish), the engine's best move instead. */
   public final List<String> uci = new ArrayList<>();
   public final List<String> san = new ArrayList<>();
   public int[] label = new int[0];
   public int[] evalAfter = new int[0];
   public int[] bestMove = new int[0];
   public String[] bestSan = new String[0];
   public int startEval;
   public float accWhite, accBlack;
   public boolean done;

   /** Expected points (0..1) for a centipawn score. */
   public static double winChance(int cp) {
      return 1.0 / (1.0 + Math.exp(-0.00368208 * cp));
   }

   private static int toCp(int score) {
      if (ChessBot.isMate(score)) return score > 0 ? 10000 - ChessBot.mateIn(score) : -10000 - ChessBot.mateIn(score);
      return score;
   }

   // ---- opening book (UCI lines) ----

   private static final String[] BOOK_LINES = {
      "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3", "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7", "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3",
      "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4", "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6", "e2e4 e7e5 b1c3 g8f6", "e2e4 e7e5 f2f4 e5f4",
      "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6", "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4", "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4",
      "e2e4 c7c5 b1c3 b8c6 g2g3", "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6", "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5", "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5",
      "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5", "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5", "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6", "e2e4 g7g6 d2d4 f8g7",
      "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7", "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6", "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6", "d2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3",
      "d2d4 d7d5 g1f3 g8f6 c2c4", "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8", "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4", "d2d4 g8f6 c2c4 e7e6 g1f3 b7b6",
      "d2d4 f7f5 g2g3 g8f6 f1g2", "c2c4 e7e5 b1c3 g8f6 g2g3", "c2c4 g8f6 b1c3 e7e6", "g1f3 d7d5 g2g3 g8f6 f1g2", "g1f3 g8f6 c2c4"
   };

   private static boolean inBook(List<String> moves, int upTo) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i <= upTo; i++) {
         if (i > 0) b.append(' ');
         b.append(moves.get(i));
      }
      String prefix = b.toString();
      for (String line : BOOK_LINES) if (line.equals(prefix) || line.startsWith(prefix + " ")) return true;
      return false;
   }

   // ---- analysis ----

   /** Analyzes a finished (or unfinished) game; progress(i) is called with each position done. Run it off the game thread. */
   public static ChessReview analyze(List<String> moves, long msPerPosition, IntConsumer progress) {
      ChessReview r = new ChessReview();
      r.uci.addAll(moves);
      // Replay to get every position and SAN
      List<ChessGame> positions = new ArrayList<>();
      ChessGame g = new ChessGame();
      positions.add(snapshot(g));
      for (String u : moves) {
         int m = g.parseUci(u);
         if (m < 0 || !g.play(m)) break;
         positions.add(snapshot(g));
      }
      r.san.addAll(g.san);
      int n = positions.size() - 1;
      while (r.uci.size() > n) r.uci.remove(r.uci.size() - 1);
      // Engine score of every position, from the side to move
      int[] best = new int[n + 1], score = new int[n + 1];
      for (int i = 0; i <= n; i++) {
         int[] a = ChessBot.of(positions.get(i)).analyze(msPerPosition, 14, 0);
         best[i] = a[0];
         score[i] = a[1];
         if (progress != null) progress.accept(i);
      }
      r.label = new int[n];
      r.evalAfter = new int[n];
      r.bestMove = new int[n];
      r.bestSan = new String[n];
      r.startEval = toCp(score[0]);
      double sumW = 0, sumB = 0;
      int cntW = 0, cntB = 0;
      for (int i = 0; i < n; i++) {
         ChessGame before = positions.get(i), after = positions.get(i + 1);
         int mover = before.side;
         int played = after.history.get(i);
         int cpBefore = toCp(score[i]), cpAfter = -toCp(score[i + 1]);
         double wBefore = winChance(cpBefore), wAfter = winChance(cpAfter);
         double loss = Math.max(0.0, wBefore - wAfter);
         r.evalAfter[i] = cpAfter * mover;
         r.bestMove[i] = best[i];
         r.bestSan[i] = best[i] != 0 ? sanOf(before, best[i]) : "";
         r.label[i] = classify(before, after, played, best[i], loss, wBefore, wAfter, r.uci, i, msPerPosition);
         double acc = Math.max(0.0, Math.min(100.0, 103.1668 * Math.exp(-0.04354 * loss * 100.0) - 3.1669));
         if (mover == ChessGame.WHITE) {
            sumW += acc;
            cntW++;
         } else {
            sumB += acc;
            cntB++;
         }
      }
      r.accWhite = cntW == 0 ? 0.0F : (float)(sumW / cntW);
      r.accBlack = cntB == 0 ? 0.0F : (float)(sumB / cntB);
      r.done = true;
      return r;
   }

   private static ChessGame snapshot(ChessGame g) {
      ChessGame c = new ChessGame();
      for (int m : g.history) c.play(m);
      return c;
   }

   private static String sanOf(ChessGame before, int m) {
      ChessGame c = snapshot(before);
      return c.play(m) ? c.san.get(c.san.size() - 1) : ChessGame.uci(m);
   }

   private static int classify(ChessGame before, ChessGame after, int played, int best, double loss, double wBefore, double wAfter, List<String> uci, int i,
                               long ms) {
      if (before.legal().size() == 1) return FORCED;
      if (i < 16 && loss <= 0.03 && inBook(uci, i)) return BOOK;
      boolean isBest = played == best || loss <= 0.0001;
      if (isBest || loss <= 0.02) {
         // Brilliant: a good move that gives up material the opponent can take, while still doing well
         if (wAfter >= 0.5 && wBefore < 0.97 && sacrifice(after, played)) return BRILLIANT;
         if (isBest && wBefore < 0.95 && wAfter > 0.35) {
            // Great: the only good move here (the next best is much worse)
            int[] second = ChessBot.of(before).analyze(ms / 2, 12, played);
            if (second[0] != 0 && wBefore - winChance(toCp(second[1])) >= 0.15) return GREAT;
         }
         return isBest ? BEST : EXCELLENT;
      }
      // Miss: you were winning and let the advantage slip, though you're not lost
      if (wBefore >= 0.75 && loss >= 0.1 && wAfter >= 0.45) return MISS;
      if (loss <= 0.05) return GOOD;
      if (loss <= 0.10) return INACCURACY;
      if (loss <= 0.20) return MISTAKE;
      return BLUNDER;
   }

   /** The moved piece (a knight or more) now stands where the opponent can take it for less, or it isn't defended. */
   private static boolean sacrifice(ChessGame after, int played) {
      int to = ChessGame.to(played);
      int piece = after.board[to], value = pieceValue(piece);
      if (value < 300) return false;
      int owner = Integer.signum(piece), opp = -owner;
      if (!after.attacked(to, opp)) return false;
      int cheapest = Integer.MAX_VALUE;
      for (int m : after.legal()) if (ChessGame.to(m) == to) cheapest = Math.min(cheapest, pieceValue(after.board[ChessGame.from(m)]));
      if (cheapest == Integer.MAX_VALUE) return false;
      return cheapest < value || !after.attacked(to, owner);
   }

   private static int pieceValue(int p) {
      return switch (Math.abs(p)) {
         case ChessGame.PAWN -> 100;
         case ChessGame.KNIGHT -> 320;
         case ChessGame.BISHOP -> 330;
         case ChessGame.ROOK -> 500;
         case ChessGame.QUEEN -> 900;
         default -> 0;
      };
   }

   /** A rough game rating from accuracy (about 400 at 50%, 1400 at 70%, 2400 at 90%). */
   public static int estimatedRating(float accuracy) {
      return Math.max(100, Math.min(3000, Math.round(400.0F + (accuracy - 50.0F) * 50.0F)));
   }

   public int count(int color, int kind) {
      int n = 0;
      for (int i = 0; i < this.label.length; i++) if (this.label[i] == kind && (i % 2 == 0) == (color == ChessGame.WHITE)) n++;
      return n;
   }

   // ---- saving ----

   public JsonObject toJson() {
      JsonObject o = new JsonObject();
      JsonArray l = new JsonArray(), e = new JsonArray(), b = new JsonArray(), bs = new JsonArray();
      for (int i = 0; i < this.label.length; i++) {
         l.add(this.label[i]);
         e.add(this.evalAfter[i]);
         b.add(this.bestMove[i]);
         bs.add(this.bestSan[i]);
      }
      o.add("label", l);
      o.add("eval", e);
      o.add("best", b);
      o.add("bestSan", bs);
      o.addProperty("start", this.startEval);
      o.addProperty("accW", this.accWhite);
      o.addProperty("accB", this.accBlack);
      return o;
   }

   public static ChessReview fromJson(JsonObject o, List<String> moves) {
      ChessReview r = new ChessReview();
      r.uci.addAll(moves);
      ChessGame g = new ChessGame();
      for (String u : moves) {
         int m = g.parseUci(u);
         if (m < 0 || !g.play(m)) break;
      }
      r.san.addAll(g.san);
      JsonArray l = o.getAsJsonArray("label"), e = o.getAsJsonArray("eval"), b = o.getAsJsonArray("best"), bs = o.getAsJsonArray("bestSan");
      int n = Math.min(l.size(), r.san.size());
      r.label = new int[n];
      r.evalAfter = new int[n];
      r.bestMove = new int[n];
      r.bestSan = new String[n];
      for (int i = 0; i < n; i++) {
         r.label[i] = l.get(i).getAsInt();
         r.evalAfter[i] = e.get(i).getAsInt();
         r.bestMove[i] = b.get(i).getAsInt();
         r.bestSan[i] = bs.get(i).getAsString();
      }
      r.startEval = o.get("start").getAsInt();
      r.accWhite = o.get("accW").getAsFloat();
      r.accBlack = o.get("accB").getAsFloat();
      r.done = true;
      return r;
   }
}
