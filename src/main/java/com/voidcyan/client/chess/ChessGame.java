package com.voidcyan.client.chess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chess rules: legal moves (castling, en passant, promotion), check, checkmate, stalemate and the automatic draws
 * (insufficient material, fifty moves, threefold repetition), SAN for the move list and UCI ("e2e4", "e7e8q") on the wire.
 *
 * Squares are 0..63, a1 = 0, h1 = 7, a8 = 56. Pieces are signed: +1..+6 white pawn, knight, bishop, rook, queen, king,
 * negative for black, 0 empty. A move is from | to << 6 | promotion piece type << 12.
 */
public final class ChessGame {
   public static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
   public static final int WHITE = 1, BLACK = -1;
   private static final int WK = 1, WQ = 2, BK = 4, BQ = 8;
   private static final int[][] KNIGHT_FR = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
   private static final int[][] KING_FR = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
   private static final int[][] DIAG = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private static final int[][] ORTHO = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   public final int[] board = new int[64];
   public int side = WHITE;
   public int castling = WK | WQ | BK | BQ;
   public int ep = -1;
   public int halfmove;
   public int fullmove = 1;
   /** Moves played so far (for the move list and the wire). */
   public final List<Integer> history = new ArrayList<>();
   public final List<String> san = new ArrayList<>();
   private final Map<String, Integer> seen = new HashMap<>();

   public ChessGame() {
      int[] back = {ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK};
      for (int f = 0; f < 8; f++) {
         this.board[f] = back[f];
         this.board[8 + f] = PAWN;
         this.board[48 + f] = -PAWN;
         this.board[56 + f] = -back[f];
      }
      this.seen.put(this.key(), 1);
   }

   /** A position from FEN (pieces, side, castling, en passant, clocks). */
   public static ChessGame fromFen(String fen) {
      ChessGame g = new ChessGame();
      java.util.Arrays.fill(g.board, 0);
      String[] p = fen.trim().split(" +");
      int r = 7, f = 0;
      for (char c : p[0].toCharArray()) {
         if (c == '/') {
            r--;
            f = 0;
         } else if (Character.isDigit(c)) {
            f += c - '0';
         } else {
            int t = " pnbrqk".indexOf(Character.toLowerCase(c));
            g.board[r * 8 + f++] = Character.isUpperCase(c) ? t : -t;
         }
      }
      g.side = p.length > 1 && p[1].equals("b") ? BLACK : WHITE;
      g.castling = 0;
      if (p.length > 2) {
         if (p[2].contains("K")) g.castling |= WK;
         if (p[2].contains("Q")) g.castling |= WQ;
         if (p[2].contains("k")) g.castling |= BK;
         if (p[2].contains("q")) g.castling |= BQ;
      }
      g.ep = p.length > 3 && !p[3].equals("-") ? (p[3].charAt(0) - 'a') + (p[3].charAt(1) - '1') * 8 : -1;
      g.seen.clear();
      g.seen.put(g.key(), 1);
      return g;
   }

   /** Counts leaf positions to a depth (for checking the move generator). */
   public long perft(int depth) {
      List<Integer> ms = this.legal();
      if (depth == 1) return ms.size();
      long n = 0;
      for (int m : ms) {
         ChessGame g = new ChessGame(this);
         g.apply(m);
         n += g.perft(depth - 1);
      }
      return n;
   }

   private ChessGame(ChessGame o) {
      System.arraycopy(o.board, 0, this.board, 0, 64);
      this.side = o.side;
      this.castling = o.castling;
      this.ep = o.ep;
      this.halfmove = o.halfmove;
      this.fullmove = o.fullmove;
   }

   public static int from(int m) {
      return m & 63;
   }

   public static int to(int m) {
      return m >> 6 & 63;
   }

   public static int promo(int m) {
      return m >> 12 & 7;
   }

   private static int move(int from, int to, int promo) {
      return from | to << 6 | promo << 12;
   }

   private static boolean on(int f, int r) {
      return f >= 0 && f < 8 && r >= 0 && r < 8;
   }

   // ---- attacks ----

   /** Is square sq attacked by the side `by`? */
   public boolean attacked(int sq, int by) {
      int f = sq & 7, r = sq >> 3;
      // Pawns attack diagonally forward (from their point of view)
      int pr = r - by;
      for (int df = -1; df <= 1; df += 2) {
         if (on(f + df, pr) && this.board[pr * 8 + f + df] == PAWN * by) return true;
      }
      for (int[] d : KNIGHT_FR) {
         if (on(f + d[0], r + d[1]) && this.board[(r + d[1]) * 8 + f + d[0]] == KNIGHT * by) return true;
      }
      for (int[] d : KING_FR) {
         if (on(f + d[0], r + d[1]) && this.board[(r + d[1]) * 8 + f + d[0]] == KING * by) return true;
      }
      if (this.slides(f, r, DIAG, by, BISHOP)) return true;
      return this.slides(f, r, ORTHO, by, ROOK);
   }

   private boolean slides(int f, int r, int[][] dirs, int by, int piece) {
      for (int[] d : dirs) {
         int x = f + d[0], y = r + d[1];
         while (on(x, y)) {
            int p = this.board[y * 8 + x];
            if (p != 0) {
               if (p == piece * by || p == QUEEN * by) return true;
               break;
            }
            x += d[0];
            y += d[1];
         }
      }
      return false;
   }

   public int king(int s) {
      for (int i = 0; i < 64; i++) if (this.board[i] == KING * s) return i;
      return -1;
   }

   public boolean inCheck() {
      int k = this.king(this.side);
      return k >= 0 && this.attacked(k, -this.side);
   }

   // ---- moves ----

   private void pseudo(List<Integer> out) {
      int s = this.side;
      for (int sq = 0; sq < 64; sq++) {
         int p = this.board[sq];
         if (p == 0 || Integer.signum(p) != s) continue;
         int t = Math.abs(p), f = sq & 7, r = sq >> 3;
         switch (t) {
            case PAWN -> {
               int r1 = r + s, last = s == WHITE ? 7 : 0, start = s == WHITE ? 1 : 6;
               if (on(f, r1) && this.board[r1 * 8 + f] == 0) {
                  this.pawnMove(out, sq, r1 * 8 + f, r1 == last);
                  int r2 = r + 2 * s;
                  if (r == start && this.board[r2 * 8 + f] == 0) out.add(move(sq, r2 * 8 + f, 0));
               }
               for (int df = -1; df <= 1; df += 2) {
                  if (!on(f + df, r1)) continue;
                  int to = r1 * 8 + f + df, q = this.board[to];
                  if (q != 0 && Integer.signum(q) == -s) this.pawnMove(out, sq, to, r1 == last);
                  else if (to == this.ep) out.add(move(sq, to, 0));
               }
            }
            case KNIGHT -> this.steps(out, sq, f, r, KNIGHT_FR);
            case BISHOP -> this.rays(out, sq, f, r, DIAG);
            case ROOK -> this.rays(out, sq, f, r, ORTHO);
            case QUEEN -> {
               this.rays(out, sq, f, r, DIAG);
               this.rays(out, sq, f, r, ORTHO);
            }
            case KING -> {
               this.steps(out, sq, f, r, KING_FR);
               this.castles(out, sq);
            }
            default -> {
            }
         }
      }
   }

   private void pawnMove(List<Integer> out, int from, int to, boolean promote) {
      if (promote) {
         for (int p : new int[]{QUEEN, ROOK, BISHOP, KNIGHT}) out.add(move(from, to, p));
      } else {
         out.add(move(from, to, 0));
      }
   }

   private void steps(List<Integer> out, int sq, int f, int r, int[][] ds) {
      for (int[] d : ds) {
         int x = f + d[0], y = r + d[1];
         if (!on(x, y)) continue;
         int q = this.board[y * 8 + x];
         if (q == 0 || Integer.signum(q) != this.side) out.add(move(sq, y * 8 + x, 0));
      }
   }

   private void rays(List<Integer> out, int sq, int f, int r, int[][] ds) {
      for (int[] d : ds) {
         int x = f + d[0], y = r + d[1];
         while (on(x, y)) {
            int q = this.board[y * 8 + x];
            if (q == 0) {
               out.add(move(sq, y * 8 + x, 0));
            } else {
               if (Integer.signum(q) != this.side) out.add(move(sq, y * 8 + x, 0));
               break;
            }
            x += d[0];
            y += d[1];
         }
      }
   }

   private void castles(List<Integer> out, int sq) {
      int s = this.side, home = s == WHITE ? 4 : 60;
      if (sq != home || this.attacked(home, -s)) return;
      int kFlag = s == WHITE ? WK : BK, qFlag = s == WHITE ? WQ : BQ;
      if ((this.castling & kFlag) != 0 && this.board[home + 1] == 0 && this.board[home + 2] == 0 && this.board[home + 3] == ROOK * s
         && !this.attacked(home + 1, -s) && !this.attacked(home + 2, -s)) {
         out.add(move(home, home + 2, 0));
      }
      if ((this.castling & qFlag) != 0 && this.board[home - 1] == 0 && this.board[home - 2] == 0 && this.board[home - 3] == 0 && this.board[home - 4] == ROOK * s
         && !this.attacked(home - 1, -s) && !this.attacked(home - 2, -s)) {
         out.add(move(home, home - 2, 0));
      }
   }

   /** Every legal move for the side to move. */
   public List<Integer> legal() {
      List<Integer> ps = new ArrayList<>(), out = new ArrayList<>();
      this.pseudo(ps);
      for (int m : ps) {
         ChessGame g = new ChessGame(this);
         g.apply(m);
         int k = g.king(this.side);
         if (k >= 0 && !g.attacked(k, -this.side)) out.add(m);
      }
      return out;
   }

   /** Moves the pieces (no legality check, no history). */
   private void apply(int m) {
      int from = from(m), to = to(m), pr = promo(m);
      int p = this.board[from], t = Math.abs(p), s = Integer.signum(p);
      boolean capture = this.board[to] != 0;
      if (t == PAWN && to == this.ep) {
         this.board[to - 8 * s] = 0;
         capture = true;
      }
      if (t == KING && Math.abs(to - from) == 2) {
         int rookFrom = to > from ? from + 3 : from - 4, rookTo = to > from ? from + 1 : from - 1;
         this.board[rookTo] = this.board[rookFrom];
         this.board[rookFrom] = 0;
      }
      this.board[to] = pr != 0 ? pr * s : p;
      this.board[from] = 0;
      this.ep = t == PAWN && Math.abs(to - from) == 16 ? (from + to) / 2 : -1;
      if (t == KING) this.castling &= s == WHITE ? ~(WK | WQ) : ~(BK | BQ);
      for (int sq : new int[]{from, to}) {
         if (sq == 0) this.castling &= ~WQ;
         if (sq == 7) this.castling &= ~WK;
         if (sq == 56) this.castling &= ~BQ;
         if (sq == 63) this.castling &= ~BK;
      }
      this.halfmove = t == PAWN || capture ? 0 : this.halfmove + 1;
      if (s == BLACK) this.fullmove++;
      this.side = -this.side;
   }

   /** Plays a legal move: records its SAN and the position (for repetition). Returns false if illegal. */
   public boolean play(int m) {
      if (!this.legal().contains(m)) return false;
      String n = this.sanOf(m);
      this.apply(m);
      this.history.add(m);
      if (this.inCheck()) n += this.legal().isEmpty() ? "#" : "+";
      this.san.add(n);
      this.seen.merge(this.key(), 1, Integer::sum);
      return true;
   }

   private String key() {
      StringBuilder b = new StringBuilder(80);
      for (int p : this.board) b.append((char)('g' + p));
      return b.append(this.side).append(this.castling).append(this.ep).toString();
   }

   // ---- game end ----

   public static final int ONGOING = 0, CHECKMATE = 1, STALEMATE = 2, MATERIAL = 3, FIFTY = 4, REPETITION = 5;

   public int result() {
      if (this.legal().isEmpty()) return this.inCheck() ? CHECKMATE : STALEMATE;
      if (this.insufficient()) return MATERIAL;
      if (this.halfmove >= 100) return FIFTY;
      if (this.seen.getOrDefault(this.key(), 0) >= 3) return REPETITION;
      return ONGOING;
   }

   private boolean insufficient() {
      int minors = 0;
      int bishopColor = -1;
      for (int sq = 0; sq < 64; sq++) {
         int t = Math.abs(this.board[sq]);
         if (t == PAWN || t == ROOK || t == QUEEN) return false;
         if (t == KNIGHT || t == BISHOP) {
            minors++;
            if (t == BISHOP) {
               int c = ((sq & 7) + (sq >> 3)) & 1;
               if (bishopColor >= 0 && bishopColor != c) return false;
               bishopColor = c;
            }
         }
      }
      // King vs king, king + one minor, or bishops all on one color
      return minors <= 1 || bishopColor >= 0 && minors == countBishops(this.board);
   }

   private static int countBishops(int[] b) {
      int n = 0;
      for (int p : b) if (Math.abs(p) == BISHOP) n++;
      return n;
   }

   // ---- notation ----

   public static String square(int sq) {
      return "" + (char)('a' + (sq & 7)) + (char)('1' + (sq >> 3));
   }

   public static String uci(int m) {
      String s = square(from(m)) + square(to(m));
      return promo(m) == 0 ? s : s + " nbrq".charAt(promo(m) - 1);
   }

   /** The legal move matching a UCI string, or -1. */
   public int parseUci(String u) {
      if (u == null || u.length() < 4) return -1;
      int from = (u.charAt(0) - 'a') + (u.charAt(1) - '1') * 8, to = (u.charAt(2) - 'a') + (u.charAt(3) - '1') * 8;
      int pr = u.length() > 4 ? " nbrq".indexOf(u.charAt(4)) + 1 : 0;
      if (pr < 0) pr = 0;
      int m = move(from, to, pr);
      return this.legal().contains(m) ? m : -1;
   }

   private String sanOf(int m) {
      int from = from(m), to = to(m), p = this.board[from], t = Math.abs(p);
      if (t == KING && Math.abs(to - from) == 2) return to > from ? "O-O" : "O-O-O";
      boolean capture = this.board[to] != 0 || t == PAWN && to == this.ep;
      StringBuilder b = new StringBuilder();
      if (t == PAWN) {
         if (capture) b.append((char)('a' + (from & 7)));
      } else {
         b.append(" PNBRQK".charAt(t));
         // Disambiguate when another piece of the same kind can reach the same square
         boolean sameFile = false, sameRank = false, other = false;
         for (int o : this.legal()) {
            if (o == m || to(o) != to || from(o) == from || this.board[from(o)] != p) continue;
            other = true;
            if ((from(o) & 7) == (from & 7)) sameFile = true;
            if ((from(o) >> 3) == (from >> 3)) sameRank = true;
         }
         if (other) {
            if (!sameFile) b.append((char)('a' + (from & 7)));
            else if (!sameRank) b.append((char)('1' + (from >> 3)));
            else b.append(square(from));
         }
      }
      if (capture) b.append('x');
      b.append(square(to));
      if (promo(m) != 0) b.append('=').append(" PNBRQK".charAt(promo(m)));
      return b.toString();
   }
}
