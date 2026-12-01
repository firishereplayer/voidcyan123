package com.voidcyan.client.chess;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The chess computer: its own fast board (make / unmake on one array, Zobrist hashing) and a search that thinks in
 * the background: iterative deepening alpha-beta (principal variation search) with a transposition table, null-move
 * pruning, check extensions, killer and history move ordering, and a quiescence search over captures so it doesn't
 * stop thinking in the middle of a trade. Positions are judged by material and piece-square tables (king safety in
 * the middlegame, an active king in the endgame) plus the bishop pair.
 *
 * The weaker bots look less far ahead, add noise to their judgement, and now and then just play a random move.
 * Moves use ChessGame's encoding (from | to << 6 | promotion << 12).
 */
public final class ChessBot {
   public record Level(String name, int elo, String about, int maxDepth, long timeMs, int noise, float randomChance) {
   }

   public static final Level[] LEVELS = {
      new Level("Pebble", 400, "Barely knows how the pieces move", 1, 250, 220, 0.3F),
      new Level("Creeper", 800, "Likes to blow up its own pieces", 2, 400, 90, 0.07F),
      new Level("Villager", 1200, "Knows a few tricks, misses others", 3, 700, 30, 0.0F),
      new Level("Enderman", 1600, "Sneaky; punishes your mistakes", 6, 1200, 0, 0.0F),
      new Level("Wither", 2000, "Thinks hard. Good luck.", 64, 2600, 0, 0.0F)
   };

   private static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
   private static final int WK = 1, WQ = 2, BK = 4, BQ = 8;
   private static final int INF = 1_000_000, MATE = 100_000, MAXPLY = 96;
   private static final int[] VALUE = {0, 100, 320, 330, 500, 900, 20000};
   private static final int[][] KNIGHT_FR = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
   private static final int[][] KING_FR = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
   private static final int[][] DIAG = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private static final int[][] ORTHO = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   // Piece-square tables, rank 8 first (white's view): the simplified evaluation tables
   private static final int[][] PST = {
      {},
      {0, 0, 0, 0, 0, 0, 0, 0, 50, 50, 50, 50, 50, 50, 50, 50, 10, 10, 20, 30, 30, 20, 10, 10, 5, 5, 10, 25, 25, 10, 5, 5, 0, 0, 0, 20, 20, 0, 0, 0,
         5, -5, -10, 0, 0, -10, -5, 5, 5, 10, 10, -20, -20, 10, 10, 5, 0, 0, 0, 0, 0, 0, 0, 0},
      {-50, -40, -30, -30, -30, -30, -40, -50, -40, -20, 0, 0, 0, 0, -20, -40, -30, 0, 10, 15, 15, 10, 0, -30, -30, 5, 15, 20, 20, 15, 5, -30,
         -30, 0, 15, 20, 20, 15, 0, -30, -30, 5, 10, 15, 15, 10, 5, -30, -40, -20, 0, 5, 5, 0, -20, -40, -50, -40, -30, -30, -30, -30, -40, -50},
      {-20, -10, -10, -10, -10, -10, -10, -20, -10, 0, 0, 0, 0, 0, 0, -10, -10, 0, 5, 10, 10, 5, 0, -10, -10, 5, 5, 10, 10, 5, 5, -10,
         -10, 0, 10, 10, 10, 10, 0, -10, -10, 10, 10, 10, 10, 10, 10, -10, -10, 5, 0, 0, 0, 0, 5, -10, -20, -10, -10, -10, -10, -10, -10, -20},
      {0, 0, 0, 0, 0, 0, 0, 0, 5, 10, 10, 10, 10, 10, 10, 5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5,
         -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, 0, 0, 0, 5, 5, 0, 0, 0},
      {-20, -10, -10, -5, -5, -10, -10, -20, -10, 0, 0, 0, 0, 0, 0, -10, -10, 0, 5, 5, 5, 5, 0, -10, -5, 0, 5, 5, 5, 5, 0, -5, 0, 0, 5, 5, 5, 5, 0, -5,
         -10, 5, 5, 5, 5, 5, 0, -10, -10, 0, 5, 0, 0, 0, 0, -10, -20, -10, -10, -5, -5, -10, -10, -20},
      {-30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30,
         -20, -30, -30, -40, -40, -30, -30, -20, -10, -20, -20, -20, -20, -20, -20, -10, 20, 20, 0, 0, 0, 0, 20, 20, 20, 30, 10, 0, 0, 10, 30, 20}
   };
   private static final int[] KING_END = {-50, -40, -30, -20, -20, -30, -40, -50, -30, -20, -10, 0, 0, -10, -20, -30, -30, -10, 20, 30, 30, 20, -10, -30,
      -30, -10, 30, 40, 40, 30, -10, -30, -30, -10, 30, 40, 40, 30, -10, -30, -30, -10, 20, 30, 30, 20, -10, -30, -30, -30, 0, 0, 0, 0, -30, -30,
      -50, -30, -30, -30, -30, -30, -30, -50};

   // Zobrist keys
   private static final long[][] Z_PIECE = new long[12][64];
   private static final long[] Z_CASTLE = new long[16], Z_EP = new long[8];
   private static final long Z_SIDE;

   static {
      Random r = new Random(0x5EEDC0DEL);
      for (long[] row : Z_PIECE) for (int i = 0; i < 64; i++) row[i] = r.nextLong();
      for (int i = 0; i < 16; i++) Z_CASTLE[i] = r.nextLong();
      for (int i = 0; i < 8; i++) Z_EP[i] = r.nextLong();
      Z_SIDE = r.nextLong();
   }

   private final int[] b = new int[64];
   private int side, castling, ep, half, kingW, kingB;
   private long hash;
   // Undo stack and position history (for repetitions)
   private final int[] uMove = new int[1024], uCap = new int[1024], uCastle = new int[1024], uEp = new int[1024], uHalf = new int[1024], uEpSq = new int[1024];
   private final long[] uHash = new long[1024];
   private final long[] hist = new long[2048];
   private int sp, histLen;
   // Search state
   private static final int TT_BITS = 20, TT_MASK = (1 << TT_BITS) - 1;
   private final long[] ttKey = new long[1 << TT_BITS];
   private final int[] ttMove = new int[1 << TT_BITS];
   private final int[] ttScore = new int[1 << TT_BITS];
   private final byte[] ttDepth = new byte[1 << TT_BITS], ttFlag = new byte[1 << TT_BITS];
   private final int[][] moveBuf = new int[MAXPLY][256], scoreBuf = new int[MAXPLY][256];
   private final int[][] killers = new int[MAXPLY][2];
   private final int[][] history = new int[2][64 * 64];
   private long deadline, nodes;
   private volatile boolean stop;
   private int rootBest, excludeRoot;
   private final Random rng = new Random();

   /** The position of a game (and its history, so the bot sees repetitions). */
   public static ChessBot of(ChessGame g) {
      ChessBot bot = new ChessBot();
      bot.load(g);
      if (!g.history.isEmpty()) {
         // Replay the game from the start to learn the earlier positions (when it really started there)
         ChessBot replay = new ChessBot();
         replay.load(new ChessGame());
         for (int m : g.history) replay.make(m);
         if (replay.hash == bot.hash) {
            System.arraycopy(replay.hist, 0, bot.hist, 0, replay.histLen);
            bot.histLen = replay.histLen;
         }
      }
      return bot;
   }

   /** Copies a position (without its history). */
   public static ChessBot at(ChessGame g) {
      ChessBot bot = new ChessBot();
      bot.load(g);
      return bot;
   }

   private void load(ChessGame g) {
      this.load(g, true);
   }

   private void load(ChessGame g, boolean resetHistory) {
      System.arraycopy(g.board, 0, this.b, 0, 64);
      this.side = g.side;
      this.castling = g.castling;
      this.ep = g.ep;
      this.half = g.halfmove;
      this.sp = 0;
      for (int i = 0; i < 64; i++) {
         if (this.b[i] == KING) this.kingW = i;
         if (this.b[i] == -KING) this.kingB = i;
      }
      this.hash = this.computeHash();
      if (resetHistory) this.histLen = 0;
      this.hist[this.histLen++] = this.hash;
   }

   private long computeHash() {
      long h = 0L;
      for (int i = 0; i < 64; i++) if (this.b[i] != 0) h ^= key(this.b[i], i);
      h ^= Z_CASTLE[this.castling];
      if (this.ep >= 0) h ^= Z_EP[this.ep & 7];
      if (this.side == -1) h ^= Z_SIDE;
      return h;
   }

   private static long key(int p, int sq) {
      return Z_PIECE[p > 0 ? p - 1 : 5 - p][sq];
   }

   private static boolean on(int f, int r) {
      return f >= 0 && f < 8 && r >= 0 && r < 8;
   }

   // ---- attacks ----

   private boolean attacked(int sq, int by) {
      int f = sq & 7, r = sq >> 3;
      int pr = r - by;
      if (pr >= 0 && pr < 8) {
         if (f > 0 && this.b[pr * 8 + f - 1] == PAWN * by) return true;
         if (f < 7 && this.b[pr * 8 + f + 1] == PAWN * by) return true;
      }
      for (int[] d : KNIGHT_FR) {
         int x = f + d[0], y = r + d[1];
         if (on(x, y) && this.b[y * 8 + x] == KNIGHT * by) return true;
      }
      for (int[] d : KING_FR) {
         int x = f + d[0], y = r + d[1];
         if (on(x, y) && this.b[y * 8 + x] == KING * by) return true;
      }
      for (int[] d : DIAG) {
         int x = f + d[0], y = r + d[1];
         while (on(x, y)) {
            int p = this.b[y * 8 + x];
            if (p != 0) {
               if (p == BISHOP * by || p == QUEEN * by) return true;
               break;
            }
            x += d[0];
            y += d[1];
         }
      }
      for (int[] d : ORTHO) {
         int x = f + d[0], y = r + d[1];
         while (on(x, y)) {
            int p = this.b[y * 8 + x];
            if (p != 0) {
               if (p == ROOK * by || p == QUEEN * by) return true;
               break;
            }
            x += d[0];
            y += d[1];
         }
      }
      return false;
   }

   private boolean inCheck() {
      return this.attacked(this.side == 1 ? this.kingW : this.kingB, -this.side);
   }

   // ---- moves ----

   /** Pseudo-legal moves into out; capturesOnly keeps captures and queen promotions. Returns the count. */
   private int gen(int[] out, boolean capturesOnly) {
      int n = 0, s = this.side;
      for (int sq = 0; sq < 64; sq++) {
         int p = this.b[sq];
         if (p == 0 || (p > 0 ? 1 : -1) != s) continue;
         int t = p > 0 ? p : -p, f = sq & 7, r = sq >> 3;
         switch (t) {
            case PAWN -> {
               int r1 = r + s, last = s == 1 ? 7 : 0, start = s == 1 ? 1 : 6;
               if (r1 >= 0 && r1 < 8 && this.b[r1 * 8 + f] == 0) {
                  int to = r1 * 8 + f;
                  if (r1 == last) {
                     out[n++] = sq | to << 6 | QUEEN << 12;
                     if (!capturesOnly) {
                        out[n++] = sq | to << 6 | KNIGHT << 12;
                        out[n++] = sq | to << 6 | ROOK << 12;
                        out[n++] = sq | to << 6 | BISHOP << 12;
                     }
                  } else if (!capturesOnly) {
                     out[n++] = sq | to << 6;
                     int r2 = r + 2 * s;
                     if (r == start && this.b[r2 * 8 + f] == 0) out[n++] = sq | (r2 * 8 + f) << 6;
                  }
               }
               for (int df = -1; df <= 1; df += 2) {
                  int x = f + df;
                  if (x < 0 || x > 7 || r1 < 0 || r1 > 7) continue;
                  int to = r1 * 8 + x, q = this.b[to];
                  if (q != 0 && (q > 0 ? 1 : -1) == -s || to == this.ep) {
                     if (r1 == last) {
                        out[n++] = sq | to << 6 | QUEEN << 12;
                        if (!capturesOnly) {
                           out[n++] = sq | to << 6 | KNIGHT << 12;
                           out[n++] = sq | to << 6 | ROOK << 12;
                           out[n++] = sq | to << 6 | BISHOP << 12;
                        }
                     } else {
                        out[n++] = sq | to << 6;
                     }
                  }
               }
            }
            case KNIGHT -> n = this.steps(out, n, sq, f, r, KNIGHT_FR, capturesOnly);
            case BISHOP -> n = this.rays(out, n, sq, f, r, DIAG, capturesOnly);
            case ROOK -> n = this.rays(out, n, sq, f, r, ORTHO, capturesOnly);
            case QUEEN -> {
               n = this.rays(out, n, sq, f, r, DIAG, capturesOnly);
               n = this.rays(out, n, sq, f, r, ORTHO, capturesOnly);
            }
            default -> {
               n = this.steps(out, n, sq, f, r, KING_FR, capturesOnly);
               if (!capturesOnly) n = this.castles(out, n, sq);
            }
         }
      }
      return n;
   }

   private int steps(int[] out, int n, int sq, int f, int r, int[][] ds, boolean capturesOnly) {
      for (int[] d : ds) {
         int x = f + d[0], y = r + d[1];
         if (!on(x, y)) continue;
         int q = this.b[y * 8 + x];
         if (q == 0 ? !capturesOnly : (q > 0 ? 1 : -1) != this.side) out[n++] = sq | (y * 8 + x) << 6;
      }
      return n;
   }

   private int rays(int[] out, int n, int sq, int f, int r, int[][] ds, boolean capturesOnly) {
      for (int[] d : ds) {
         int x = f + d[0], y = r + d[1];
         while (on(x, y)) {
            int q = this.b[y * 8 + x];
            if (q == 0) {
               if (!capturesOnly) out[n++] = sq | (y * 8 + x) << 6;
            } else {
               if ((q > 0 ? 1 : -1) != this.side) out[n++] = sq | (y * 8 + x) << 6;
               break;
            }
            x += d[0];
            y += d[1];
         }
      }
      return n;
   }

   private int castles(int[] out, int n, int sq) {
      int s = this.side, home = s == 1 ? 4 : 60;
      if (sq != home || this.attacked(home, -s)) return n;
      int kf = s == 1 ? WK : BK, qf = s == 1 ? WQ : BQ;
      if ((this.castling & kf) != 0 && this.b[home + 1] == 0 && this.b[home + 2] == 0 && this.b[home + 3] == ROOK * s && !this.attacked(home + 1, -s)
         && !this.attacked(home + 2, -s)) {
         out[n++] = home | (home + 2) << 6;
      }
      if ((this.castling & qf) != 0 && this.b[home - 1] == 0 && this.b[home - 2] == 0 && this.b[home - 3] == 0 && this.b[home - 4] == ROOK * s
         && !this.attacked(home - 1, -s) && !this.attacked(home - 2, -s)) {
         out[n++] = home | (home - 2) << 6;
      }
      return n;
   }

   /** Plays a pseudo-legal move; returns false (and takes it back) if it leaves the mover's king in check. */
   private boolean make(int m) {
      int from = m & 63, to = m >> 6 & 63, pr = m >> 12 & 7;
      int p = this.b[from], t = p > 0 ? p : -p, s = p > 0 ? 1 : -1;
      int cap = this.b[to], epSq = -1;
      int i = this.sp++;
      this.uMove[i] = m;
      this.uCastle[i] = this.castling;
      this.uEp[i] = this.ep;
      this.uHalf[i] = this.half;
      this.uHash[i] = this.hash;
      long h = this.hash ^ Z_CASTLE[this.castling];
      if (this.ep >= 0) h ^= Z_EP[this.ep & 7];
      h ^= key(p, from);
      this.b[from] = 0;
      if (cap != 0) h ^= key(cap, to);
      if (t == PAWN && to == this.ep && cap == 0) {
         epSq = to - 8 * s;
         cap = this.b[epSq];
         h ^= key(cap, epSq);
         this.b[epSq] = 0;
      }
      this.uCap[i] = cap;
      this.uEpSq[i] = epSq;
      int placed = pr != 0 ? pr * s : p;
      this.b[to] = placed;
      h ^= key(placed, to);
      if (t == KING) {
         if (s == 1) this.kingW = to;
         else this.kingB = to;
         if (to - from == 2 || from - to == 2) {
            int rf = to > from ? from + 3 : from - 4, rt = to > from ? from + 1 : from - 1;
            int rook = this.b[rf];
            h ^= key(rook, rf) ^ key(rook, rt);
            this.b[rt] = rook;
            this.b[rf] = 0;
         }
         this.castling &= s == 1 ? ~(WK | WQ) : ~(BK | BQ);
      }
      if (from == 0 || to == 0) this.castling &= ~WQ;
      if (from == 7 || to == 7) this.castling &= ~WK;
      if (from == 56 || to == 56) this.castling &= ~BQ;
      if (from == 63 || to == 63) this.castling &= ~BK;
      this.ep = t == PAWN && (to - from == 16 || from - to == 16) ? (from + to) / 2 : -1;
      this.half = t == PAWN || cap != 0 ? 0 : this.half + 1;
      h ^= Z_CASTLE[this.castling];
      if (this.ep >= 0) h ^= Z_EP[this.ep & 7];
      h ^= Z_SIDE;
      this.hash = h;
      this.side = -this.side;
      this.hist[this.histLen++] = h;
      if (this.attacked(s == 1 ? this.kingW : this.kingB, -s)) {
         this.unmake();
         return false;
      }
      return true;
   }

   private void unmake() {
      int i = --this.sp;
      this.histLen--;
      int m = this.uMove[i], from = m & 63, to = m >> 6 & 63, pr = m >> 12 & 7;
      this.side = -this.side;
      int s = this.side;
      int moved = pr != 0 ? PAWN * s : this.b[to];
      this.b[from] = moved;
      if (this.uEpSq[i] >= 0) {
         this.b[to] = 0;
         this.b[this.uEpSq[i]] = this.uCap[i];
      } else {
         this.b[to] = this.uCap[i];
      }
      if (moved == KING * s) {
         if (s == 1) this.kingW = from;
         else this.kingB = from;
         if (to - from == 2 || from - to == 2) {
            int rf = to > from ? from + 3 : from - 4, rt = to > from ? from + 1 : from - 1;
            this.b[rf] = this.b[rt];
            this.b[rt] = 0;
         }
      }
      this.castling = this.uCastle[i];
      this.ep = this.uEp[i];
      this.half = this.uHalf[i];
      this.hash = this.uHash[i];
   }

   private void makeNull() {
      int i = this.sp++;
      this.uMove[i] = 0;
      this.uEp[i] = this.ep;
      this.uHash[i] = this.hash;
      this.uHalf[i] = this.half;
      if (this.ep >= 0) this.hash ^= Z_EP[this.ep & 7];
      this.ep = -1;
      this.hash ^= Z_SIDE;
      this.side = -this.side;
      this.hist[this.histLen++] = this.hash;
   }

   private void unmakeNull() {
      int i = --this.sp;
      this.histLen--;
      this.side = -this.side;
      this.ep = this.uEp[i];
      this.hash = this.uHash[i];
      this.half = this.uHalf[i];
   }

   /** Counts leaf positions (checks make / unmake against ChessGame). */
   public long perft(int depth) {
      int[] moves = new int[256];
      int n = this.gen(moves, false);
      long total = 0;
      for (int k = 0; k < n; k++) {
         if (!this.make(moves[k])) continue;
         total += depth <= 1 ? 1 : this.perft(depth - 1);
         this.unmake();
      }
      return total;
   }

   // ---- evaluation (positive = good for the side to move) ----

   private int eval() {
      int mg = 0, eg = 0, phase = 0, bishopsW = 0, bishopsB = 0;
      for (int sq = 0; sq < 64; sq++) {
         int p = this.b[sq];
         if (p == 0) continue;
         int t = p > 0 ? p : -p, f = sq & 7, r = sq >> 3;
         int idx = p > 0 ? (7 - r) * 8 + f : r * 8 + f;
         int sign = p > 0 ? 1 : -1;
         if (t == KING) {
            mg += sign * PST[KING][idx];
            eg += sign * KING_END[idx];
         } else {
            int v = VALUE[t] + PST[t][idx];
            mg += sign * v;
            eg += sign * v;
            phase += t == KNIGHT || t == BISHOP ? 1 : t == ROOK ? 2 : t == QUEEN ? 4 : 0;
            if (t == BISHOP) {
               if (p > 0) bishopsW++;
               else bishopsB++;
            }
         }
      }
      phase = Math.min(24, phase);
      int score = (mg * phase + eg * (24 - phase)) / 24;
      if (bishopsW >= 2) score += 30;
      if (bishopsB >= 2) score -= 30;
      return score * this.side;
   }

   private boolean hasPieces(int s) {
      for (int p : this.b) {
         int t = p * s;
         if (t >= KNIGHT && t <= QUEEN) return true;
      }
      return false;
   }

   private boolean repeated() {
      for (int i = this.histLen - 3; i >= 0 && i >= this.histLen - 1 - this.half; i -= 2) if (this.hist[i] == this.hash) return true;
      return false;
   }

   // ---- search ----

   private void order(int[] moves, int[] scores, int n, int tt, int ply) {
      for (int k = 0; k < n; k++) {
         int m = moves[k], to = m >> 6 & 63, from = m & 63;
         int victim = this.b[to], attacker = this.b[from];
         int sc;
         if (m == tt) sc = 2_000_000;
         else if (victim != 0) sc = 1_000_000 + 10 * VALUE[victim > 0 ? victim : -victim] - VALUE[attacker > 0 ? attacker : -attacker];
         else if ((m >> 12 & 7) == QUEEN) sc = 900_000;
         else if (m == this.killers[ply][0]) sc = 800_000;
         else if (m == this.killers[ply][1]) sc = 700_000;
         else sc = this.history[this.side == 1 ? 0 : 1][from * 64 + to];
         scores[k] = sc;
      }
   }

   /** Swaps the best remaining move to position k. */
   private static void pick(int[] moves, int[] scores, int n, int k) {
      int best = k;
      for (int j = k + 1; j < n; j++) if (scores[j] > scores[best]) best = j;
      if (best != k) {
         int t = moves[k];
         moves[k] = moves[best];
         moves[best] = t;
         t = scores[k];
         scores[k] = scores[best];
         scores[best] = t;
      }
   }

   private int quiesce(int alpha, int beta, int ply) {
      if ((++this.nodes & 2047) == 0 && System.nanoTime() > this.deadline) this.stop = true;
      if (this.stop) return 0;
      int stand = this.eval();
      if (stand >= beta) return stand;
      if (stand > alpha) alpha = stand;
      if (ply >= MAXPLY - 1) return stand;
      int[] moves = this.moveBuf[ply], scores = this.scoreBuf[ply];
      int n = this.gen(moves, true);
      this.order(moves, scores, n, 0, ply);
      for (int k = 0; k < n; k++) {
         pick(moves, scores, n, k);
         int m = moves[k], victim = this.b[m >> 6 & 63];
         // Delta pruning: even winning this piece can't bring us up to alpha
         if ((m >> 12 & 7) == 0 && stand + VALUE[victim > 0 ? victim : -victim] + 200 < alpha) continue;
         if (!this.make(m)) continue;
         int sc = -this.quiesce(-beta, -alpha, ply + 1);
         this.unmake();
         if (this.stop) return 0;
         if (sc >= beta) return sc;
         if (sc > alpha) alpha = sc;
      }
      return alpha;
   }

   private int search(int depth, int alpha, int beta, int ply, boolean nullOk) {
      if ((++this.nodes & 2047) == 0 && System.nanoTime() > this.deadline) this.stop = true;
      if (this.stop) return 0;
      if (ply > 0 && (this.half >= 100 || this.repeated())) return 0;
      boolean check = this.inCheck();
      if (check) depth++;
      if (depth <= 0) return this.quiesce(alpha, beta, ply);
      if (ply >= MAXPLY - 2) return this.eval();
      int idx = (int)(this.hash & TT_MASK);
      int tt = 0;
      if (this.ttKey[idx] == this.hash) {
         tt = this.ttMove[idx];
         if (ply > 0 && this.ttDepth[idx] >= depth) {
            int sc = fromTT(this.ttScore[idx], ply);
            byte flag = this.ttFlag[idx];
            if (flag == 0) return sc;
            if (flag == 1 && sc >= beta) return sc;
            if (flag == 2 && sc <= alpha) return sc;
         }
      }
      // Null move: if passing still beats beta, this line is too good for the opponent to allow
      if (nullOk && !check && depth >= 3 && ply > 0 && this.hasPieces(this.side) && this.eval() >= beta) {
         this.makeNull();
         int sc = -this.search(depth - 3, -beta, -beta + 1, ply + 1, false);
         this.unmakeNull();
         if (this.stop) return 0;
         if (sc >= beta) return beta;
      }
      int[] moves = this.moveBuf[ply], scores = this.scoreBuf[ply];
      int n = this.gen(moves, false);
      this.order(moves, scores, n, tt, ply);
      int legal = 0, best = -INF, bestMove = 0, start = alpha;
      for (int k = 0; k < n; k++) {
         pick(moves, scores, n, k);
         int m = moves[k];
         if (ply == 0 && m == this.excludeRoot) continue;
         boolean quiet = this.b[m >> 6 & 63] == 0 && (m >> 12 & 7) == 0;
         if (!this.make(m)) continue;
         legal++;
         int sc;
         if (legal == 1) {
            sc = -this.search(depth - 1, -beta, -alpha, ply + 1, true);
         } else {
            sc = -this.search(depth - 1, -alpha - 1, -alpha, ply + 1, true);
            if (sc > alpha && sc < beta) sc = -this.search(depth - 1, -beta, -alpha, ply + 1, true);
         }
         this.unmake();
         if (this.stop) return 0;
         if (sc > best) {
            best = sc;
            bestMove = m;
            if (ply == 0) this.rootBest = m;
         }
         if (sc > alpha) alpha = sc;
         if (alpha >= beta) {
            if (quiet) {
               if (this.killers[ply][0] != m) {
                  this.killers[ply][1] = this.killers[ply][0];
                  this.killers[ply][0] = m;
               }
               int[] hs = this.history[this.side == 1 ? 0 : 1];
               hs[(m & 63) * 64 + (m >> 6 & 63)] += depth * depth;
            }
            break;
         }
      }
      if (legal == 0) return check ? -MATE + ply : 0;
      this.ttKey[idx] = this.hash;
      this.ttMove[idx] = bestMove;
      this.ttScore[idx] = toTT(best, ply);
      this.ttDepth[idx] = (byte)Math.min(127, depth);
      this.ttFlag[idx] = (byte)(best <= start ? 2 : best >= beta ? 1 : 0);
      return best;
   }

   private static int toTT(int sc, int ply) {
      return sc > MATE - 1000 ? sc + ply : sc < -MATE + 1000 ? sc - ply : sc;
   }

   private static int fromTT(int sc, int ply) {
      return sc > MATE - 1000 ? sc - ply : sc < -MATE + 1000 ? sc + ply : sc;
   }

   /** Every legal move here. */
   private List<Integer> legalMoves() {
      int[] moves = new int[256];
      int n = this.gen(moves, false);
      List<Integer> out = new ArrayList<>();
      for (int k = 0; k < n; k++) {
         if (this.make(moves[k])) {
            this.unmake();
            out.add(moves[k]);
         }
      }
      return out;
   }

   /** The move this level plays (0 if there are no legal moves). Blocks while thinking: call it off the game thread. */
   public int bestMove(Level level) {
      List<Integer> legal = this.legalMoves();
      if (legal.isEmpty()) return 0;
      if (legal.size() == 1) return legal.get(0);
      if (level.randomChance() > 0.0F && this.rng.nextFloat() < level.randomChance()) return legal.get(this.rng.nextInt(legal.size()));
      this.deadline = System.nanoTime() + level.timeMs() * 1_000_000L;
      this.stop = false;
      if (level.noise() > 0) {
         // Weak bots: judge every move a few moves deep, then misjudge them a little
         int best = legal.get(0), bestSc = -INF;
         for (int m : legal) {
            this.make(m);
            int sc = -this.search(level.maxDepth() - 1, -INF, INF, 1, true);
            this.unmake();
            if (this.stop) break;
            sc += this.rng.nextInt(level.noise() * 2 + 1) - level.noise();
            if (sc > bestSc) {
               bestSc = sc;
               best = m;
            }
         }
         return best;
      }
      // Strong bots: iterative deepening until the time runs out
      int best = legal.get(0);
      long start = System.nanoTime(), budget = level.timeMs() * 1_000_000L;
      for (int d = 1; d <= level.maxDepth(); d++) {
         this.rootBest = 0;
         int sc = this.search(d, -INF, INF, 0, false);
         if (this.stop) break;
         if (this.rootBest != 0) best = this.rootBest;
         // Found a mate, or the next depth wouldn't finish in time
         if (Math.abs(sc) > MATE - 1000 || System.nanoTime() - start > budget / 2) break;
      }
      return best;
   }

   /**
    * For game reviews: {best move, score for the side to move} after thinking for timeMs (up to maxDepth), leaving out
    * one root move when `exclude` isn't 0 (to see how good the second-best move is). No legal moves: {0, -MATE} when
    * checkmated, {0, 0} when stalemated.
    */
   public int[] analyze(long timeMs, int maxDepth, int exclude) {
      List<Integer> legal = this.legalMoves();
      if (exclude != 0) legal.remove(Integer.valueOf(exclude));
      if (legal.isEmpty()) return new int[]{0, exclude != 0 ? -INF : this.inCheck() ? -MATE : 0};
      this.deadline = System.nanoTime() + timeMs * 1_000_000L;
      this.stop = false;
      this.excludeRoot = exclude;
      int best = legal.get(0), score = 0;
      for (int d = 1; d <= maxDepth; d++) {
         this.rootBest = 0;
         int sc = this.search(d, -INF, INF, 0, false);
         if (this.stop) break;
         if (this.rootBest != 0) best = this.rootBest;
         score = sc;
         if (Math.abs(sc) > MATE - 1000) break;
      }
      this.excludeRoot = 0;
      return new int[]{best, score};
   }

   /** True when a score means a forced mate. */
   public static boolean isMate(int score) {
      return Math.abs(score) > MATE - 1000;
   }

   /** Moves to mate for a mate score (positive: the side to move mates). */
   public static int mateIn(int score) {
      return score > 0 ? (MATE - score + 1) / 2 : -(MATE + score + 1) / 2;
   }

   /** Static judgement of the position for the side to move (centipawns), for draw offers. */
   public int judge() {
      this.deadline = System.nanoTime() + 300_000_000L;
      this.stop = false;
      return this.quiesce(-INF, INF, 0);
   }
}
