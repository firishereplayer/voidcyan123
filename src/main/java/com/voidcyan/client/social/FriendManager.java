package com.voidcyan.client.social;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticRelay;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Friends: the list (kept in the main config as "friends", which name tags, chess and logout spots read), plus friend
 * requests and messages between VoidCyan players through the online relay's inboxes (see CosmeticRelay).
 *
 * A request is "fr1|req|from|to". The other player accepts ("acc"), declines ("dec"), or the sender cancels ("can").
 * Inbox messages aren't kept by the broker, so a request to someone who's offline waits here and is sent again
 * whenever they're online, until they answer. Messages ("msg") are only shown when they come from a friend.
 *
 * Extra details (since when, favorites, requests, blocked players, settings) live in config/voidcyan/friends.json.
 */
public final class FriendManager {
   private static final Logger LOGGER = LogManager.getLogger("VoidCyan-Social");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String TAG = "fr1";
   public static final int MAX_MESSAGE = 200;

   /** The friend list itself (the same list the config saves). */
   public static final List<String> friends = VoidCyanClient.friends;

   public enum Status {
      IN_SERVER, ONLINE, OFFLINE
   }

   public static final class Meta {
      public String name;
      public long since;
      public boolean fav;

      Meta(String name, long since) {
         this.name = name;
         this.since = since;
      }
   }

   public static final class Request {
      public String name;
      public long at;
      transient long lastSent;

      Request(String name, long at) {
         this.name = name;
         this.at = at;
      }
   }

   public record Message(boolean mine, String text, long at) {
   }

   private static final class Saved {
      List<Meta> meta = new ArrayList<>();
      List<Request> incoming = new ArrayList<>();
      List<Request> outgoing = new ArrayList<>();
      List<String> blocked = new ArrayList<>();
      boolean allowRequests = true;
      boolean onlineAlerts = true;
      boolean chatNotify = true;
      boolean joinAlerts = true;
   }

   private static final Map<String, Meta> META = new HashMap<>();
   public static final List<Request> incoming = new ArrayList<>();
   public static final List<Request> outgoing = new ArrayList<>();
   public static final List<String> blocked = new ArrayList<>();
   public static boolean allowRequests = true;
   /** Pop-up when a friend comes online with VoidCyan. */
   public static boolean onlineAlerts = true;
   /** Requests and messages also show in chat (with buttons). */
   public static boolean chatNotify = true;
   /** Pop-up when a friend joins the server you're on. */
   public static boolean joinAlerts = true;

   /** Conversations this session (lowercase name -> messages, oldest first). */
   private static final Map<String, List<Message>> CHATS = new HashMap<>();
   private static final Map<String, Integer> UNREAD = new HashMap<>();
   /** Players whose request you declined lately (lowercase -> when), so repeats are answered without asking you again. */
   private static final Map<String, Long> DECLINED = new HashMap<>();
   private static final Set<String> SEEN_MSG = new HashSet<>();

   // Who's around, refreshed twice a second
   private static Map<String, PlayerListEntry> serverPlayers = Map.of();
   private static Set<String> relayOnline = Set.of();
   private static Set<String> lastOnline = null, lastInServer = null;
   private static long relaySince = 0L, worldSince = 0L;
   private static int tickCount = 0;
   private static long lastBroadcast = 0L;
   private static boolean dirty = false;

   private FriendManager() {
   }

   public static void init() {
      load();
      importOldList();
      CosmeticRelay.listen(FriendManager::onMessage);
   }

   // ---------------- lookups ----------------

   public static String key(String name) {
      return name.toLowerCase(Locale.ROOT);
   }

   public static boolean validName(String n) {
      return n != null && n.matches("[A-Za-z0-9_.]{1,20}");
   }

   public static boolean isFriend(String name) {
      if (name == null) return false;
      for (String f : friends) if (f.equalsIgnoreCase(name)) return true;
      return false;
   }

   /** The friend's name as saved (with its capitals), or null. */
   public static String friendName(String name) {
      for (String f : friends) if (f.equalsIgnoreCase(name)) return f;
      return null;
   }

   public static boolean isBlocked(String name) {
      for (String b : blocked) if (b.equalsIgnoreCase(name)) return true;
      return false;
   }

   public static Request incomingFrom(String name) {
      for (Request r : incoming) if (r.name.equalsIgnoreCase(name)) return r;
      return null;
   }

   public static Request outgoingTo(String name) {
      for (Request r : outgoing) if (r.name.equalsIgnoreCase(name)) return r;
      return null;
   }

   public static Meta meta(String name) {
      return META.computeIfAbsent(key(name), k -> new Meta(name, 0L));
   }

   public static boolean isFriendOnline(String username) {
      return status(username) != Status.OFFLINE;
   }

   public static Status status(String name) {
      String k = key(name);
      if (serverPlayers.containsKey(k)) return Status.IN_SERVER;
      if (relayOnline.contains(k)) return Status.ONLINE;
      return Status.OFFLINE;
   }

   /** True if they run VoidCyan with the relay on right now (so requests and messages reach them). */
   public static boolean onVoidCyan(String name) {
      return relayOnline.contains(key(name));
   }

   public static PlayerListEntry serverEntry(String name) {
      return serverPlayers.get(key(name));
   }

   /** Players on your server right now (without you), as the server spells them. */
   public static List<String> serverPlayerNames() {
      List<String> out = new ArrayList<>();
      for (PlayerListEntry e : serverPlayers.values()) out.add(e.getProfile().name());
      out.sort(String.CASE_INSENSITIVE_ORDER);
      return out;
   }

   public static int onlineCount() {
      int n = 0;
      for (String f : friends) if (status(f) != Status.OFFLINE) n++;
      return n;
   }

   public static boolean relayUp() {
      return CosmeticRelay.enabled && CosmeticRelay.connected();
   }

   public static List<Message> chat(String name) {
      return CHATS.getOrDefault(key(name), List.of());
   }

   public static int unread(String name) {
      return UNREAD.getOrDefault(key(name), 0);
   }

   public static int unreadTotal() {
      int n = 0;
      for (int u : UNREAD.values()) n += u;
      return n;
   }

   public static void markRead(String name) {
      UNREAD.remove(key(name));
   }

   private static String me() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.getSession() != null ? mc.getSession().getUsername() : "";
   }

   // ---------------- actions (game thread) ----------------

   /**
    * Sends a friend request (or accepts theirs if they already asked you). Returns a line for the GUI.
    */
   public static String request(String raw) {
      String name = raw == null ? "" : raw.trim();
      if (name.isEmpty()) return "Type a player name first";
      if (!validName(name)) return "That isn't a Minecraft name";
      if (name.equalsIgnoreCase(me())) return "That's you!";
      if (isFriend(name)) return name + " is already your friend";
      Request theirs = incomingFrom(name);
      if (theirs != null) {
         accept(theirs.name);
         return "You and " + theirs.name + " are now friends";
      }
      blocked.removeIf(b -> b.equalsIgnoreCase(name));
      if (outgoingTo(name) != null) {
         Request r = outgoingTo(name);
         r.lastSent = 0L;
         return "Already waiting for " + r.name + " (sent again)";
      }
      Request r = new Request(name, System.currentTimeMillis());
      outgoing.add(r);
      save();
      if (!CosmeticRelay.enabled) return "Request saved. Turn the Online Relay on so it can be sent";
      trySend(r, true);
      return onVoidCyan(name) ? "Friend request sent to " + name
         : "Request saved: " + name + " gets it when they're online with VoidCyan";
   }

   /** Adds a friend straight away, without asking them (for players who don't use VoidCyan). */
   public static String addDirect(String raw) {
      String name = raw == null ? "" : raw.trim();
      if (name.isEmpty()) return "Type a player name first";
      if (!validName(name)) return "That isn't a Minecraft name";
      if (name.equalsIgnoreCase(me())) return "That's you!";
      if (isFriend(name)) return name + " is already your friend";
      addFriend(name);
      Request r = outgoingTo(name);
      if (r != null) outgoing.remove(r);
      save();
      return "Added " + name + " to your friends";
   }

   public static void accept(String name) {
      Request r = incomingFrom(name);
      String real = r != null ? r.name : name;
      if (r != null) incoming.remove(r);
      DECLINED.remove(key(real));
      addFriend(real);
      sendRepeated(real, "acc");
      save();
      notifyLine(Text.literal("You and ").formatted(Formatting.GRAY).append(Text.literal(real).formatted(Formatting.WHITE)).append(Text.literal(" are now friends").formatted(Formatting.GRAY)));
      popOnly(real, "is now your friend");
   }

   public static void decline(String name) {
      Request r = incomingFrom(name);
      if (r == null) return;
      incoming.remove(r);
      DECLINED.put(key(r.name), System.currentTimeMillis());
      send(r.name, "dec");
      save();
   }

   public static void block(String name) {
      Request r = incomingFrom(name);
      String real = r != null ? r.name : name;
      if (r != null) {
         incoming.remove(r);
         send(real, "dec");
      }
      if (!isBlocked(real)) blocked.add(real);
      save();
   }

   public static void unblock(String name) {
      blocked.removeIf(b -> b.equalsIgnoreCase(name));
      save();
   }

   public static void cancel(String name) {
      Request r = outgoingTo(name);
      if (r == null) return;
      outgoing.remove(r);
      send(r.name, "can");
      save();
   }

   public static void remove(String name) {
      friends.removeIf(f -> f.equalsIgnoreCase(name));
      META.remove(key(name));
      CHATS.remove(key(name));
      UNREAD.remove(key(name));
      save();
   }

   public static void toggleFavorite(String name) {
      Meta m = meta(name);
      m.fav = !m.fav;
      save();
   }

   /** Sends a message to a friend; returns an error line, or null when it went out. */
   public static String message(String name, String text) {
      String t = text == null ? "" : text.replace('\n', ' ').replace("§", "").trim();
      if (t.isEmpty()) return "Type a message first";
      if (t.length() > MAX_MESSAGE) t = t.substring(0, MAX_MESSAGE);
      if (!isFriend(name)) return name + " isn't your friend";
      if (!relayUp()) return CosmeticRelay.enabled ? "Online Relay is still connecting..." : "Turn the Online Relay on to send messages";
      if (!onVoidCyan(name)) return name + " isn't online with VoidCyan right now";
      String id = Long.toHexString(System.nanoTime() & 0xFFFFFFFFFFL);
      send(name, "msg", id, t);
      addChat(name, new Message(true, t, System.currentTimeMillis()));
      return null;
   }

   private static void addFriend(String name) {
      if (!isFriend(name)) friends.add(name);
      Meta m = meta(name);
      m.name = name;
      if (m.since <= 0L) m.since = System.currentTimeMillis();
      dirty = true;
   }

   private static final String[] UI_TEST_FRIENDS = {"BlockBuilder", "SkyRunner", "PixelWitch", "Notch_Fan"};
   private static final String[] UI_TEST_OTHERS = {"CreeperKing", "LavaSurfer", "EndWalker"};

   /** Dev visual test only: a few friends, requests and a conversation, in memory. uiTestClear() takes them out again. */
   public static void uiTestFill() {
      long now = System.currentTimeMillis();
      for (String n : UI_TEST_FRIENDS) addFriend(n);
      meta("SkyRunner").fav = true;
      meta("BlockBuilder").since = now - 86_400_000L * 40;
      incoming.add(new Request("CreeperKing", now - 90_000L));
      incoming.add(new Request("LavaSurfer", now - 3_600_000L));
      outgoing.add(new Request("EndWalker", now - 300_000L));
      addChat("SkyRunner", new Message(false, "yo you on?", now - 120_000L));
      addChat("SkyRunner", new Message(true, "yeah, joining the server now", now - 100_000L));
      addChat("SkyRunner", new Message(false, "meet at the base waypoint, bring rockets and some food", now - 60_000L));
      addChat("SkyRunner", new Message(true, "omw", now - 20_000L));
      UNREAD.put(key("PixelWitch"), 2);
      CosmeticRelay.uiTestOnline("SkyRunner", "PixelWitch");
      dirty = false;
   }

   public static void uiTestClear() {
      for (String n : UI_TEST_FRIENDS) {
         friends.removeIf(f -> f.equalsIgnoreCase(n));
         META.remove(key(n));
         CHATS.remove(key(n));
         UNREAD.remove(key(n));
      }
      for (String n : UI_TEST_OTHERS) {
         incoming.removeIf(r -> r.name.equalsIgnoreCase(n));
         outgoing.removeIf(r -> r.name.equalsIgnoreCase(n));
      }
      dirty = false;
   }

   private static void addChat(String name, Message m) {
      List<Message> list = CHATS.computeIfAbsent(key(name), k -> new ArrayList<>());
      list.add(m);
      while (list.size() > 100) list.remove(0);
   }

   // ---------------- relay ----------------

   private static void send(String to, String type, String... extra) {
      StringBuilder b = new StringBuilder(TAG).append('|').append(type).append('|').append(me()).append('|').append(to);
      for (String e : extra) b.append('|').append(e);
      CosmeticRelay.send(to, b.toString());
   }

   /** One-shot answers go out a few times, since the broker drops what it can't deliver right away. */
   private static final List<Object[]> RESEND = new ArrayList<>();

   private static void sendRepeated(String to, String type) {
      send(to, type);
      long now = System.currentTimeMillis();
      RESEND.add(new Object[]{now + 2000L, to, type});
      RESEND.add(new Object[]{now + 6000L, to, type});
   }

   private static void trySend(Request r, boolean force) {
      if (!relayUp()) return;
      long now = System.currentTimeMillis();
      // Online players get it at once and again every 30 s until they answer; others every 3 minutes, in case
      // they're on VoidCyan but hidden (not announcing themselves)
      long every = onVoidCyan(r.name) ? 30_000L : 180_000L;
      if (force || now - r.lastSent >= every) {
         r.lastSent = now;
         send(r.name, "req");
      }
   }

   private static void onMessage(String payload) {
      if (!payload.startsWith(TAG + "|")) return;
      String[] p = payload.split("\\|", 6);
      if (p.length < 4) return;
      String type = p[1], from = p[2], to = p[3];
      String self = me();
      if (!validName(from) || from.equalsIgnoreCase(self) || !to.equalsIgnoreCase(self)) return;
      if (isBlocked(from)) return;
      switch (type) {
         case "req" -> onRequest(from);
         case "acc" -> {
            Request r = outgoingTo(from);
            if (r == null) return;
            outgoing.remove(r);
            addFriend(r.name);
            save();
            sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6F);
            notifyLine(Text.literal(r.name).formatted(Formatting.WHITE).append(Text.literal(" accepted your friend request").formatted(Formatting.GRAY)));
            popOnly(r.name, "accepted your friend request");
         }
         case "dec" -> {
            Request r = outgoingTo(from);
            if (r == null) return;
            outgoing.remove(r);
            save();
            notifyLine(Text.literal(r.name).formatted(Formatting.WHITE).append(Text.literal(" declined your friend request").formatted(Formatting.GRAY)));
         }
         case "can" -> {
            Request r = incomingFrom(from);
            if (r != null) {
               incoming.remove(r);
               save();
            }
         }
         case "msg" -> {
            if (p.length < 6) return;
            String real = friendName(from);
            if (real == null) return;
            if (!SEEN_MSG.add(key(from) + p[4])) return;
            if (SEEN_MSG.size() > 2000) SEEN_MSG.clear();
            String text = p[5].replace("§", "");
            if (text.length() > MAX_MESSAGE) text = text.substring(0, MAX_MESSAGE);
            if (text.isBlank()) return;
            addChat(real, new Message(false, text, System.currentTimeMillis()));
            if (!viewing(real)) UNREAD.merge(key(real), 1, Integer::sum);
            sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.8F);
            popOnly(real, text);
            if (chatNotify && MinecraftClient.getInstance().player != null) {
               Text line = Text.literal("✉ ").formatted(Formatting.AQUA)
                  .append(Text.literal(real).formatted(Formatting.WHITE))
                  .append(Text.literal(": ").formatted(Formatting.DARK_GRAY))
                  .append(Text.literal(text).formatted(Formatting.GRAY))
                  .append(Text.literal(" [Reply]").styled(st -> st.withColor(Formatting.AQUA)
                     .withClickEvent(new ClickEvent.SuggestCommand("/vcfriend msg " + real + " "))
                     .withHoverEvent(new HoverEvent.ShowText(Text.literal("Reply to " + real)))));
               MinecraftClient.getInstance().player.sendMessage(line, false);
            }
         }
         default -> {
         }
      }
   }

   private static void onRequest(String from) {
      // Already friends: they probably missed our answer
      if (isFriend(from)) {
         send(from, "acc");
         return;
      }
      // We asked them too: that's a yes from both sides
      Request mine = outgoingTo(from);
      if (mine != null) {
         outgoing.remove(mine);
         addFriend(mine.name);
         send(from, "acc");
         save();
         notifyLine(Text.literal("You and ").formatted(Formatting.GRAY).append(Text.literal(mine.name).formatted(Formatting.WHITE)).append(Text.literal(" are now friends").formatted(Formatting.GRAY)));
         return;
      }
      Long declined = DECLINED.get(key(from));
      if (declined != null && System.currentTimeMillis() - declined < 3_600_000L) {
         send(from, "dec");
         return;
      }
      if (!allowRequests) return;
      Request had = incomingFrom(from);
      if (had != null) {
         had.at = System.currentTimeMillis();
         return;
      }
      if (incoming.size() >= 40) return;
      incoming.add(new Request(from, System.currentTimeMillis()));
      save();
      sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F);
      popOnly(from, "sent you a friend request");
      MinecraftClient mc = MinecraftClient.getInstance();
      if (chatNotify && mc.player != null) {
         Text accept = Text.literal("[Accept]").styled(st -> st.withColor(Formatting.GREEN).withBold(true)
            .withClickEvent(new ClickEvent.RunCommand("/vcfriend accept " + from)).withHoverEvent(new HoverEvent.ShowText(Text.literal("Become friends with " + from))));
         Text decline = Text.literal("[Decline]").styled(st -> st.withColor(Formatting.RED)
            .withClickEvent(new ClickEvent.RunCommand("/vcfriend decline " + from)));
         mc.player.sendMessage(Text.literal("☺ ").formatted(Formatting.AQUA).append(Text.literal(from).formatted(Formatting.WHITE))
            .append(Text.literal(" sent you a friend request ").formatted(Formatting.GRAY)).append(accept).append(Text.literal(" ")).append(decline), false);
      }
   }

   private static String openChat = null;
   private static long openChatAt = 0L;

   /** The Friends tab calls this every frame for the chat it shows, so those messages don't count as unread. */
   public static void viewingChat(String name) {
      openChat = name;
      openChatAt = System.currentTimeMillis();
      UNREAD.remove(key(name));
   }

   private static boolean viewing(String name) {
      return openChat != null && openChat.equalsIgnoreCase(name) && System.currentTimeMillis() - openChatAt < 1000L;
   }

   /** A short pop-up: the island when it's on, else a toast (Notifications module), else a chat line. */
   private static void pop(String who, String what, int icon) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (com.voidcyan.client.module.IslandHud.enabled && com.voidcyan.client.module.IslandHud.popups) {
         com.voidcyan.client.module.IslandHud.activity(who, what, icon);
      } else if (VoidCyanClient.isNotificationsEnabled && mc.player != null) {
         VoidCyanClient.activeNotifications.add(new com.voidcyan.client.module.Notification(who + " " + what, 4000L));
      } else if (icon != com.voidcyan.client.screen.VcIcons.NOTES) {
         notifyLine(Text.literal(who).formatted(Formatting.WHITE).append(Text.literal(" " + what).formatted(Formatting.GRAY)));
      }
   }

   /** Pop-up only where the island or toasts are on (the chat line is shown anyway). */
   private static void popOnly(String who, String what) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (com.voidcyan.client.module.IslandHud.enabled && com.voidcyan.client.module.IslandHud.popups) {
         com.voidcyan.client.module.IslandHud.activity(who, what, com.voidcyan.client.screen.VcIcons.PEOPLE);
      } else if (VoidCyanClient.isNotificationsEnabled && mc.player != null) {
         VoidCyanClient.activeNotifications.add(new com.voidcyan.client.module.Notification(who + ": " + what, 4000L));
      }
   }

   private static void notifyLine(Text t) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (chatNotify && mc.player != null) mc.player.sendMessage(Text.literal("☺ ").formatted(Formatting.AQUA).append(t), false);
   }

   private static void sound(SoundEvent e, float pitch) {
      MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, 0.6F));
   }

   // ---------------- every tick ----------------

   public static void tick(MinecraftClient mc) {
      long now = System.currentTimeMillis();
      if (!RESEND.isEmpty()) {
         for (int i = RESEND.size() - 1; i >= 0; i--) {
            Object[] o = RESEND.get(i);
            if (now >= (long)o[0]) {
               RESEND.remove(i);
               send((String)o[1], (String)o[2]);
            }
         }
      }
      if (++tickCount % 10 != 0) return;

      // Who's on the server and on the relay
      Map<String, PlayerListEntry> sp = new HashMap<>();
      if (mc.getNetworkHandler() != null) {
         String self = me();
         for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
            String n = e.getProfile().name();
            if (n != null && !n.isEmpty() && !n.equalsIgnoreCase(self)) sp.put(key(n), e);
         }
      }
      serverPlayers = sp;
      boolean up = relayUp();
      relayOnline = up ? CosmeticRelay.onlineNames() : Set.of();
      if (!up) relaySince = 0L;
      else if (relaySince == 0L) relaySince = now;
      if (mc.player == null) {
         worldSince = 0L;
         lastInServer = null;
      } else if (worldSince == 0L) {
         worldSince = now;
      }

      // Pending requests go out while the other player is online
      if (up) for (Request r : outgoing) trySend(r, false);

      alerts(now, up);
      if (dirty) {
         dirty = false;
         save();
      }
   }

   private static void alerts(long now, boolean up) {
      // Friends that came online with VoidCyan (after the relay has settled, so connecting doesn't pop everyone)
      Set<String> online = new HashSet<>();
      Set<String> inServer = new HashSet<>();
      for (String f : friends) {
         String k = key(f);
         if (relayOnline.contains(k)) online.add(k);
         if (serverPlayers.containsKey(k)) inServer.add(k);
      }
      if (up && now - relaySince > 12_000L) {
         if (lastOnline != null && onlineAlerts) {
            for (String k : online) {
               if (!lastOnline.contains(k) && !inServer.contains(k)) {
                  String n = friendName(k);
                  if (n != null) pop(n, "is online", com.voidcyan.client.screen.VcIcons.PEOPLE);
               }
            }
         }
         lastOnline = online;
      } else if (!up) {
         lastOnline = null;
      }
      if (worldSince != 0L && now - worldSince > 8_000L) {
         if (lastInServer != null && joinAlerts) {
            for (String k : inServer) {
               if (!lastInServer.contains(k)) {
                  String n = friendName(k);
                  if (n != null) pop(n, "joined your server", com.voidcyan.client.screen.VcIcons.PEOPLE);
               }
            }
         }
         lastInServer = inServer;
      }
   }

   // ---------------- saving ----------------

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan").resolve("friends.json");
   }

   public static void load() {
      META.clear();
      incoming.clear();
      outgoing.clear();
      blocked.clear();
      Path f = file();
      if (!Files.exists(f)) return;
      try {
         Saved s = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Saved.class);
         if (s == null) return;
         if (s.meta != null) for (Meta m : s.meta) if (m != null && m.name != null) META.put(key(m.name), m);
         if (s.incoming != null) for (Request r : s.incoming) if (r != null && validName(r.name)) incoming.add(r);
         if (s.outgoing != null) for (Request r : s.outgoing) if (r != null && validName(r.name)) outgoing.add(r);
         if (s.blocked != null) for (String b : s.blocked) if (validName(b)) blocked.add(b);
         allowRequests = s.allowRequests;
         onlineAlerts = s.onlineAlerts;
         chatNotify = s.chatNotify;
         joinAlerts = s.joinAlerts;
      } catch (Exception e) {
         LOGGER.error("Failed to load friends.json", e);
      }
   }

   public static void save() {
      dirty = false;
      Saved s = new Saved();
      Map<String, Meta> keep = new LinkedHashMap<>();
      for (String f : friends) {
         Meta m = META.get(key(f));
         if (m != null) keep.put(key(f), m);
      }
      s.meta = new ArrayList<>(keep.values());
      s.incoming = new ArrayList<>(incoming);
      s.outgoing = new ArrayList<>(outgoing);
      s.blocked = new ArrayList<>(blocked);
      s.allowRequests = allowRequests;
      s.onlineAlerts = onlineAlerts;
      s.chatNotify = chatNotify;
      s.joinAlerts = joinAlerts;
      try {
         Path f = file();
         Files.createDirectories(f.getParent());
         Files.writeString(f, GSON.toJson(s), StandardCharsets.UTF_8);
      } catch (Exception e) {
         LOGGER.error("Failed to save friends.json", e);
      }
      VoidCyanClient.saveConfig();
   }

   /** Friends from the old voidcyan_friends.txt join the list once; the file is then renamed so removals stick. */
   private static void importOldList() {
      try {
         File old = new File(MinecraftClient.getInstance().runDirectory, "voidcyan_friends.txt");
         if (!old.exists()) return;
         for (String line : Files.readAllLines(old.toPath(), StandardCharsets.UTF_8)) {
            String n = line.trim();
            if (validName(n) && !isFriend(n)) addFriend(n);
         }
         old.renameTo(new File(old.getParentFile(), "voidcyan_friends.txt.imported"));
      } catch (Exception e) {
         LOGGER.error("Failed to import old friends", e);
      }
   }

   // ---------------- text helpers ----------------

   public static String ago(long at) {
      long s = Math.max(0L, (System.currentTimeMillis() - at) / 1000L);
      if (s < 45L) return "just now";
      if (s < 3600L) return Math.max(1L, s / 60L) + "m ago";
      if (s < 86400L) return s / 3600L + "h ago";
      return s / 86400L + "d ago";
   }

   public static String since(long at) {
      if (at <= 0L) return "";
      LocalDate d = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate();
      String fmt = d.getYear() == LocalDate.now().getYear() ? "MMM d" : "MMM d, yyyy";
      return d.format(DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH));
   }
}
