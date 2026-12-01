package com.voidcyan.client.chess;

import com.voidcyan.client.cosmetic.CosmeticRelay;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Chess against another VoidCyan player, through the relay's inboxes (see CosmeticRelay), so it works whatever servers
 * you're both on. Messages are "v1|type|from|game|..." strings:
 * inv (invite: inviter's color w/b, clock ms, increment ms), acc / dec (answer), mv (ply, move in UCI, mover's clock),
 * ack (got that ply), res (resign), dro / dra / drd (draw offer / accept / decline), tmo (ran out of time), abt (left).
 * Moves are sent again every 3 s until the other side acks them; both brokers deliver everything, so duplicates are ignored.
 * Nothing is signed, so it's for friendly games: someone who knows your name could send you a fake invite.
 *
 * Bot games (ChessBot) and local games never touch the network; the bot thinks on a background thread.
 */
public final class ChessNet {
   public static boolean acceptInvites = true;
   /** The lobby's Online list only shows your friends. */
   public static boolean friendsOnly = false;
   public static final String[] TIMES = {"No clock", "1 min", "3 min", "5 min", "10 min", "3 | 2"};
   private static final long[][] TIME_MS = {{0, 0}, {60_000, 0}, {180_000, 0}, {300_000, 0}, {600_000, 0}, {180_000, 2_000}};

   public record Invite(String from, String gid, int theirColor, long timeMs, long incMs, long at) {
   }

   public static final class Session {
      public String opponent = "";
      public boolean local;
      public String gid = "";
      public int myColor = ChessGame.WHITE;
      public ChessGame game = new ChessGame();
      /** Time left at the start of the current turn: [0] white, [1] black. */
      public final long[] clock = new long[2];
      public long inc, startMs;
      public boolean timed;
      public long turnStart = System.currentTimeMillis();
      public boolean over;
      public String endText = "";
      /** +1 white won, -1 black won, 0 draw. */
      public int winner;
      public boolean theyOfferDraw, iOfferDraw;
      /** Last move we sent and are waiting for an ack on. */
      int unackedPly = -1;
      String unackedMsg;
      long lastSend;
      /** The computer we're playing (null against a person). */
      public ChessBot.Level bot;
      public int botLevel;
      java.util.concurrent.CompletableFuture<Integer> botTask;
      long botStarted, botDelay;
      /** Its record in the saved games, once saved. */
      public String savedId;
      /** A suggested move for us (0 = none) and the search looking for one. */
      public int hint;
      java.util.concurrent.CompletableFuture<Integer> hintTask;

      /** Played against a person over the relay. */
      public boolean online() {
         return !this.local && this.bot == null;
      }

      public boolean botThinking() {
         return this.botTask != null;
      }

      public boolean hintTask() {
         return this.hintTask != null;
      }

      public long timeLeft(int color) {
         int i = color == ChessGame.WHITE ? 0 : 1;
         if (!this.timed) return 0L;
         long t = this.clock[i];
         if (!this.over && this.game.side == color && this.game.history.size() >= 2) t -= System.currentTimeMillis() - this.turnStart;
         return Math.max(0L, t);
      }

      public boolean myTurn() {
         return !this.over && (this.local || this.game.side == this.myColor);
      }
   }

   /** The game on the board (null in the lobby). */
   public static Session game;
   public static final List<Invite> INVITES = new ArrayList<>();
   /** Our outgoing invite while we wait for an answer. */
   public static String pendingTo, pendingGid, status = "";
   private static int pendingColor, pendingTime;
   private static long pendingAt, pendingResend;
   private static final Set<String> SEEN = new HashSet<>();
   private static final List<Object[]> OUTBOX = new ArrayList<>();

   private static final java.util.concurrent.ExecutorService BRAIN = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "VoidCyan-ChessBot");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   private ChessNet() {
   }

   public static void init() {
      CosmeticRelay.listen(ChessNet::onMessage);
   }

   private static String me() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.getSession() != null ? mc.getSession().getUsername() : "?";
   }

   private static void send(String to, String type, String gid, Object... extra) {
      StringBuilder b = new StringBuilder("v1|").append(type).append('|').append(me()).append('|').append(gid);
      for (Object o : extra) b.append('|').append(o);
      CosmeticRelay.send(to, b.toString());
   }

   /** Sends now and again a couple of times (for one-shot messages like resign or accept). */
   private static void sendRepeated(String to, String type, String gid, Object... extra) {
      send(to, type, gid, extra);
      long now = System.currentTimeMillis();
      OUTBOX.add(new Object[]{now + 1500L, to, type, gid, extra});
      OUTBOX.add(new Object[]{now + 4000L, to, type, gid, extra});
   }

   public static boolean online() {
      return CosmeticRelay.enabled && CosmeticRelay.connected();
   }

   // ---- starting games ----

   /** colorChoice: 0 random, 1 white, 2 black. */
   public static void invite(String name, int colorChoice, int timeIdx) {
      name = name.trim();
      if (name.isEmpty()) return;
      if (!online()) {
         status = "Online Relay isn't connected (Wardrobe > Settings)";
         return;
      }
      if (name.equalsIgnoreCase(me())) {
         status = "That's you!";
         return;
      }
      pendingTo = name;
      pendingGid = Long.toHexString(System.nanoTime() & 0xFFFFFFFFFFL);
      pendingColor = colorChoice == 0 ? (Math.random() < 0.5 ? ChessGame.WHITE : ChessGame.BLACK) : colorChoice == 1 ? ChessGame.WHITE : ChessGame.BLACK;
      pendingTime = Math.max(0, Math.min(TIMES.length - 1, timeIdx));
      pendingAt = System.currentTimeMillis();
      pendingResend = pendingAt;
      status = "Invited " + name + ", waiting...";
      sendInvite();
   }

   private static void sendInvite() {
      send(pendingTo, "inv", pendingGid, pendingColor == ChessGame.WHITE ? "w" : "b", TIME_MS[pendingTime][0], TIME_MS[pendingTime][1]);
   }

   public static void cancelInvite() {
      pendingTo = null;
      pendingGid = null;
      status = "";
   }

   public static void accept(Invite inv) {
      INVITES.remove(inv);
      Session s = new Session();
      s.opponent = inv.from();
      s.gid = inv.gid();
      s.myColor = -inv.theirColor();
      setClock(s, inv.timeMs(), inv.incMs());
      game = s;
      sendRepeated(inv.from(), "acc", inv.gid());
      sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2F);
   }

   public static void decline(Invite inv) {
      INVITES.remove(inv);
      send(inv.from(), "dec", inv.gid());
   }

   public static Invite findInvite(String from) {
      for (int i = INVITES.size() - 1; i >= 0; i--) if (INVITES.get(i).from().equalsIgnoreCase(from)) return INVITES.get(i);
      return null;
   }

   public static void startLocal(int timeIdx) {
      Session s = new Session();
      s.local = true;
      s.opponent = "Local";
      setClock(s, TIME_MS[timeIdx][0], TIME_MS[timeIdx][1]);
      game = s;
   }

   /** A game against the computer. colorChoice: 0 random, 1 white, 2 black. */
   public static void startBot(int level, int colorChoice, int timeIdx) {
      Session s = new Session();
      s.botLevel = Math.max(0, Math.min(ChessBot.LEVELS.length - 1, level));
      s.bot = ChessBot.LEVELS[s.botLevel];
      s.opponent = s.bot.name();
      s.myColor = colorChoice == 0 ? (Math.random() < 0.5 ? ChessGame.WHITE : ChessGame.BLACK) : colorChoice == 1 ? ChessGame.WHITE : ChessGame.BLACK;
      setClock(s, TIME_MS[timeIdx][0], TIME_MS[timeIdx][1]);
      game = s;
   }

   /** Takes back your last move (and the bot's reply); in a local game, the last move. */
   public static void undo() {
      Session s = game;
      if (s == null || s.online() || s.game.history.isEmpty()) return;
      cancelThinking(s);
      int drop = 1;
      if (s.bot != null && s.game.side == s.myColor) drop = 2;
      List<Integer> keep = new ArrayList<>(s.game.history.subList(0, Math.max(0, s.game.history.size() - drop)));
      ChessGame g = new ChessGame();
      for (int m : keep) g.play(m);
      s.game = g;
      s.over = false;
      s.endText = "";
      s.turnStart = System.currentTimeMillis();
      s.hint = 0;
   }

   /** Asks the computer which move it would play for you (shown on the board). */
   public static void hint() {
      Session s = game;
      if (s == null || s.over || !s.myTurn() || s.hintTask != null) return;
      ChessBot brain = ChessBot.of(s.game);
      ChessGame at = s.game;
      s.hintTask = java.util.concurrent.CompletableFuture.supplyAsync(() -> brain.bestMove(ChessBot.LEVELS[3]), BRAIN).whenComplete((m, e) -> {
         MinecraftClient.getInstance().execute(() -> {
            if (game == s && s.game == at && m != null) s.hint = m;
            s.hintTask = null;
         });
      });
   }

   private static void cancelThinking(Session s) {
      if (s.botTask != null) s.botTask.cancel(true);
      s.botTask = null;
   }

   private static void setClock(Session s, long ms, long inc) {
      s.timed = ms > 0;
      s.startMs = ms;
      s.clock[0] = ms;
      s.clock[1] = ms;
      s.inc = inc;
      s.turnStart = System.currentTimeMillis();
   }

   // ---- playing ----

   /** Plays our move (or either side's in a local game). */
   public static boolean play(int move) {
      Session s = game;
      if (s == null || !s.myTurn()) return false;
      int mover = s.game.side;
      boolean capture = s.game.board[ChessGame.to(move)] != 0;
      long now = System.currentTimeMillis();
      long left = s.timeLeft(mover);
      if (!s.game.play(move)) return false;
      int i = mover == ChessGame.WHITE ? 0 : 1;
      if (s.timed && s.game.history.size() > 2) s.clock[i] = left + s.inc;
      s.turnStart = now;
      s.iOfferDraw = false;
      s.theyOfferDraw = false;
      s.hint = 0;
      status = "";
      moveSound(s, capture);
      if (s.online()) {
         int ply = s.game.history.size();
         StringBuilder b = new StringBuilder("v1|mv|").append(me()).append('|').append(s.gid).append('|').append(ply).append('|').append(ChessGame.uci(move))
            .append('|').append(s.clock[i]);
         s.unackedPly = ply;
         s.unackedMsg = b.toString();
         s.lastSend = now;
         CosmeticRelay.send(s.opponent, s.unackedMsg);
      }
      checkEnd(s);
      return true;
   }

   private static void moveSound(Session s, boolean capture) {
      if (s.game.inCheck()) sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6F);
      else sound(capture ? SoundEvents.BLOCK_WOOD_HIT : SoundEvents.BLOCK_WOOD_PLACE, capture ? 0.8F : 1.4F);
   }

   private static void checkEnd(Session s) {
      int r = s.game.result();
      if (r == ChessGame.ONGOING) return;
      switch (r) {
         case ChessGame.CHECKMATE -> end(s, -s.game.side, "Checkmate");
         case ChessGame.STALEMATE -> end(s, 0, "Stalemate");
         case ChessGame.MATERIAL -> end(s, 0, "Draw: not enough pieces to mate");
         case ChessGame.FIFTY -> end(s, 0, "Draw: fifty moves without a capture");
         default -> end(s, 0, "Draw: same position three times");
      }
   }

   private static void end(Session s, int winner, String why) {
      if (s.over) return;
      s.over = true;
      s.winner = winner;
      String who = winner == 0 ? "" : s.local ? (winner == ChessGame.WHITE ? " - White wins" : " - Black wins")
         : winner == s.myColor ? " - You win!" : " - " + s.opponent + " wins";
      s.endText = why + who;
      if (ChessArchive.autoSave && !s.game.history.isEmpty()) save(s);
      sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, winner == 0 || winner == s.myColor || s.local ? 1.0F : 0.7F);
   }

   /** Saves the game to the archive (once); returns its record. */
   public static ChessArchive.Saved save(Session s) {
      if (s.savedId != null) {
         for (ChessArchive.Saved g : ChessArchive.games()) if (g.id.equals(s.savedId)) return g;
      }
      ChessArchive.Saved g = ChessArchive.record(s, me());
      s.savedId = g.id;
      ChessArchive.add(g);
      return g;
   }

   /** The game as a record for the review screen (the saved one if it's saved, so the review gets stored with it). */
   public static ChessArchive.Saved forReview(Session s) {
      if (s.savedId != null) {
         for (ChessArchive.Saved g : ChessArchive.games()) if (g.id.equals(s.savedId)) return g;
      }
      return ChessArchive.record(s, me());
   }

   public static void resign() {
      Session s = game;
      if (s == null || s.over) return;
      cancelThinking(s);
      if (s.bot != null) {
         end(s, -s.myColor, "You resigned");
         return;
      }
      if (s.local) {
         end(s, -s.game.side, (s.game.side == ChessGame.WHITE ? "White" : "Black") + " resigned");
         return;
      }
      sendRepeated(s.opponent, "res", s.gid);
      end(s, -s.myColor, "You resigned");
   }

   public static void offerDraw() {
      Session s = game;
      if (s == null || s.over || s.local) return;
      if (s.bot != null) {
         // The bot takes a draw only when it thinks it's losing
         int v = ChessBot.of(s.game).judge();
         int forBot = s.game.side == s.myColor ? -v : v;
         if (forBot < -150) {
            cancelThinking(s);
            end(s, 0, "Draw agreed with " + s.bot.name());
         } else {
            status = s.bot.name() + " declines the draw";
            s.iOfferDraw = false;
         }
         return;
      }
      if (s.theyOfferDraw) {
         sendRepeated(s.opponent, "dra", s.gid);
         end(s, 0, "Draw agreed");
         return;
      }
      s.iOfferDraw = true;
      send(s.opponent, "dro", s.gid);
   }

   public static void declineDraw() {
      Session s = game;
      if (s == null || !s.theyOfferDraw) return;
      s.theyOfferDraw = false;
      send(s.opponent, "drd", s.gid);
   }

   /** Back to the lobby; tells the opponent if the game was still going. */
   public static void leave() {
      Session s = game;
      if (s != null) cancelThinking(s);
      if (s != null && !s.over && s.online()) sendRepeated(s.opponent, "abt", s.gid);
      game = null;
   }

   public static void rematch() {
      Session s = game;
      if (s == null) return;
      int t = timeIndex(s.startMs, s.inc);
      if (s.local) {
         startLocal(t);
         return;
      }
      if (s.bot != null) {
         // Swap colors
         startBot(s.botLevel, s.myColor == ChessGame.WHITE ? 2 : 1, t);
         return;
      }
      String opp = s.opponent;
      game = null;
      invite(opp, s.myColor == ChessGame.WHITE ? 2 : 1, t);
   }

   private static int timeIndex(long ms, long inc) {
      for (int i = 0; i < TIME_MS.length; i++) if (TIME_MS[i][0] == ms && TIME_MS[i][1] == inc) return i;
      return 0;
   }

   // ---- every tick ----

   public static void tick() {
      long now = System.currentTimeMillis();
      for (Iterator<Object[]> it = OUTBOX.iterator(); it.hasNext(); ) {
         Object[] o = it.next();
         if (now >= (long)o[0]) {
            send((String)o[1], (String)o[2], (String)o[3], (Object[])o[4]);
            it.remove();
         }
      }
      INVITES.removeIf(i -> now - i.at() > 90_000L);
      if (pendingGid != null) {
         if (now - pendingAt > 60_000L) {
            status = pendingTo + " didn't answer";
            pendingGid = null;
            pendingTo = null;
         } else if (now - pendingResend > 5_000L) {
            pendingResend = now;
            sendInvite();
         }
      }
      Session s = game;
      if (s == null || s.over) return;
      if (s.bot != null) tickBot(s, now);
      if (s.online() && s.unackedPly > 0 && now - s.lastSend > 3_000L) {
         s.lastSend = now;
         CosmeticRelay.send(s.opponent, s.unackedMsg);
      }
      if (s.timed && s.game.history.size() >= 2) {
         int side = s.game.side;
         if (s.timeLeft(side) <= 0L && (s.local || s.bot != null || side == s.myColor)) {
            if (s.online()) sendRepeated(s.opponent, "tmo", s.gid);
            cancelThinking(s);
            String who = s.local ? (side == ChessGame.WHITE ? "White" : "Black") : side == s.myColor ? "You" : s.opponent;
            end(s, -side, who + " ran out of time");
         }
      }
   }

   /** The bot's turn: think in the background, then move (after a short, human-looking pause). */
   private static void tickBot(Session s, long now) {
      if (s.game.side == s.myColor) return;
      if (s.botTask == null) {
         ChessBot brain = ChessBot.of(s.game);
         ChessBot.Level level = s.bot;
         s.botStarted = now;
         s.botDelay = 350L + (long)(Math.random() * 600.0);
         s.botTask = java.util.concurrent.CompletableFuture.supplyAsync(() -> brain.bestMove(level), BRAIN);
         return;
      }
      if (!s.botTask.isDone() || now - s.botStarted < s.botDelay) return;
      Integer m = s.botTask.getNow(0);
      s.botTask = null;
      if (m == null || m == 0) return;
      int mover = s.game.side;
      boolean capture = s.game.board[ChessGame.to(m)] != 0;
      long left = s.timeLeft(mover);
      if (!s.game.play(m)) return;
      if (s.timed && s.game.history.size() > 2) s.clock[mover == ChessGame.WHITE ? 0 : 1] = left + s.inc;
      s.turnStart = System.currentTimeMillis();
      moveSound(s, capture);
      checkEnd(s);
   }

   // ---- incoming ----

   private static void onMessage(String payload) {
      String[] p = payload.split("\\|", -1);
      if (p.length < 4 || !p[0].equals("v1")) return;
      String type = p[1], from = p[2], gid = p[3];
      if (from.equalsIgnoreCase(me())) return;
      Session s = game;
      boolean ours = s != null && !s.local && s.gid.equals(gid) && s.opponent.equalsIgnoreCase(from);
      switch (type) {
         case "inv" -> {
            if (p.length < 7 || !acceptInvites) return;
            // Already playing this game (our accept got lost): accept again
            if (ours) {
               send(from, "acc", gid);
               return;
            }
            for (Invite i : INVITES) if (i.gid().equals(gid)) return;
            if (!SEEN.add("inv" + gid)) return;
            long ms = parse(p[5]), inc = parse(p[6]);
            Invite inv = new Invite(from, gid, p[4].equals("w") ? ChessGame.WHITE : ChessGame.BLACK, ms, inc, System.currentTimeMillis());
            INVITES.removeIf(i -> i.from().equalsIgnoreCase(from));
            INVITES.add(inv);
            announceInvite(inv);
         }
         case "acc" -> {
            if (pendingGid == null || !pendingGid.equals(gid) || !from.equalsIgnoreCase(pendingTo)) return;
            Session n = new Session();
            n.opponent = from;
            n.gid = gid;
            n.myColor = pendingColor;
            setClock(n, TIME_MS[pendingTime][0], TIME_MS[pendingTime][1]);
            game = n;
            pendingGid = null;
            pendingTo = null;
            status = "";
            sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2F);
            com.voidcyan.client.module.IslandHud.activity("Chess", from + " accepted", com.voidcyan.client.screen.VcIcons.PEOPLE);
         }
         case "dec" -> {
            if (pendingGid != null && pendingGid.equals(gid)) {
               status = from + " declined";
               pendingGid = null;
               pendingTo = null;
            }
         }
         case "mv" -> {
            if (!ours || p.length < 7 || s.over) return;
            int ply = (int)parse(p[4]);
            int have = s.game.history.size();
            if (ply <= have) {
               send(from, "ack", gid, ply);
               return;
            }
            if (ply != have + 1 || s.game.side == s.myColor) return;
            int m = s.game.parseUci(p[5]);
            if (m < 0) return;
            boolean capture = s.game.board[ChessGame.to(m)] != 0;
            int mover = s.game.side;
            s.game.play(m);
            if (s.timed && s.game.history.size() > 2) s.clock[mover == ChessGame.WHITE ? 0 : 1] = parse(p[6]);
            s.turnStart = System.currentTimeMillis();
            s.theyOfferDraw = false;
            s.iOfferDraw = false;
            send(from, "ack", gid, ply);
            moveSound(s, capture);
            checkEnd(s);
            if (!(MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.ChessScreen)) {
               com.voidcyan.client.module.IslandHud.activity("Chess: " + s.game.san.get(s.game.san.size() - 1), s.over ? s.endText : "your move (/chess)",
                  com.voidcyan.client.screen.VcIcons.PEOPLE);
            }
         }
         case "ack" -> {
            if (ours && p.length >= 5 && parse(p[4]) == s.unackedPly) s.unackedPly = -1;
         }
         case "res" -> {
            if (ours) end(s, s.myColor, s.opponent + " resigned");
         }
         case "tmo" -> {
            if (ours) end(s, s.myColor, s.opponent + " ran out of time");
         }
         case "abt" -> {
            if (ours) end(s, s.myColor, s.opponent + " left the game");
         }
         case "dro" -> {
            if (ours && !s.over) {
               s.theyOfferDraw = true;
               sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9F);
            }
         }
         case "dra" -> {
            if (ours && s.iOfferDraw) end(s, 0, "Draw agreed");
         }
         case "drd" -> {
            if (ours) s.iOfferDraw = false;
         }
         default -> {
         }
      }
      if (SEEN.size() > 500) SEEN.clear();
   }

   private static void announceInvite(Invite inv) {
      MinecraftClient mc = MinecraftClient.getInstance();
      sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F);
      String time = TIMES[timeIndex(inv.timeMs(), inv.incMs())];
      com.voidcyan.client.module.IslandHud.activity(inv.from(), "challenges you to chess", com.voidcyan.client.screen.VcIcons.PEOPLE);
      if (mc.player == null) return;
      Text accept = Text.literal("[Accept]").styled(st -> st.withColor(Formatting.GREEN).withBold(true)
         .withClickEvent(new ClickEvent.RunCommand("/chess accept " + inv.from())).withHoverEvent(new HoverEvent.ShowText(Text.literal("Play chess with " + inv.from()))));
      Text decline = Text.literal("[Decline]").styled(st -> st.withColor(Formatting.RED).withClickEvent(new ClickEvent.RunCommand("/chess decline " + inv.from())));
      mc.player.sendMessage(Text.literal("♞ ").formatted(Formatting.AQUA).append(Text.literal(inv.from()).formatted(Formatting.WHITE))
         .append(Text.literal(" challenges you to chess (" + time + ", you play " + (inv.theirColor() == ChessGame.WHITE ? "black" : "white") + ") ").formatted(Formatting.GRAY))
         .append(accept).append(Text.literal(" ")).append(decline), false);
   }

   private static long parse(String s) {
      try {
         return Long.parseLong(s.trim());
      } catch (Exception e) {
         return 0L;
      }
   }

   private static void sound(SoundEvent e, float pitch) {
      MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, 0.7F));
   }

   public static String lower(String s) {
      return s.toLowerCase(Locale.ROOT);
   }
}
