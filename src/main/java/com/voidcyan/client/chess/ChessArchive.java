package com.voidcyan.client.chess;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.MinecraftClient;

/** Saved chess games (newest first, up to 100) in .minecraft/voidcyan/chess/games.json, with their reviews once made. */
public final class ChessArchive {
   public static boolean autoSave = true;
   private static final int MAX = 100;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   public static final class Saved {
      public String id;
      public String white, black;
      /** "1-0", "0-1" or "1/2-1/2" ("*" unfinished). */
      public String result;
      public String reason;
      public long date;
      public List<String> moves = new ArrayList<>();
      public ChessReview review;
   }

   private static List<Saved> games;

   private ChessArchive() {
   }

   private static File file() {
      File dir = new File(MinecraftClient.getInstance().runDirectory, "voidcyan/chess");
      dir.mkdirs();
      return new File(dir, "games.json");
   }

   public static List<Saved> games() {
      if (games == null) load();
      return games;
   }

   /** A record of a session (you vs them, or the bot, or both sides here). */
   public static Saved record(ChessNet.Session s, String me) {
      Saved g = new Saved();
      g.id = Long.toHexString(System.currentTimeMillis()) + Integer.toHexString((int)(Math.random() * 0xFFFF));
      String them = s.local ? "Player 2" : s.bot != null ? s.bot.name() + " (" + s.bot.elo() + ")" : s.opponent;
      String you = s.local ? "Player 1" : me;
      boolean meWhite = s.local || s.myColor == ChessGame.WHITE;
      g.white = meWhite ? you : them;
      g.black = meWhite ? them : you;
      g.result = !s.over ? "*" : s.winner > 0 ? "1-0" : s.winner < 0 ? "0-1" : "1/2-1/2";
      g.reason = s.endText;
      g.date = System.currentTimeMillis();
      for (int m : s.game.history) g.moves.add(ChessGame.uci(m));
      return g;
   }

   public static void add(Saved g) {
      games().removeIf(x -> x.id.equals(g.id));
      games().add(0, g);
      while (games().size() > MAX) games().remove(games().size() - 1);
      save();
   }

   public static void remove(Saved g) {
      games().remove(g);
      save();
   }

   public static boolean contains(String id) {
      for (Saved g : games()) if (g.id.equals(id)) return true;
      return false;
   }

   public static void load() {
      games = new ArrayList<>();
      File f = file();
      if (!f.isFile()) return;
      try {
         JsonArray arr = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonArray();
         for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            Saved g = new Saved();
            g.id = o.get("id").getAsString();
            g.white = o.get("white").getAsString();
            g.black = o.get("black").getAsString();
            g.result = o.get("result").getAsString();
            g.reason = o.has("reason") ? o.get("reason").getAsString() : "";
            g.date = o.get("date").getAsLong();
            String mv = o.get("moves").getAsString();
            if (!mv.isBlank()) g.moves.addAll(Arrays.asList(mv.trim().split(" ")));
            if (o.has("review")) {
               try {
                  g.review = ChessReview.fromJson(o.getAsJsonObject("review"), g.moves);
               } catch (Exception ignored) {
               }
            }
            games.add(g);
         }
      } catch (Exception ignored) {
      }
   }

   public static void save() {
      JsonArray arr = new JsonArray();
      for (Saved g : games()) {
         JsonObject o = new JsonObject();
         o.addProperty("id", g.id);
         o.addProperty("white", g.white);
         o.addProperty("black", g.black);
         o.addProperty("result", g.result);
         o.addProperty("reason", g.reason);
         o.addProperty("date", g.date);
         o.addProperty("moves", String.join(" ", g.moves));
         if (g.review != null && g.review.done) o.add("review", g.review.toJson());
         arr.add(o);
      }
      try {
         Files.writeString(file().toPath(), GSON.toJson(arr), StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }
}
