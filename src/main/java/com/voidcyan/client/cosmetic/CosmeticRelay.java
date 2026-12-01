package com.voidcyan.client.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import net.minecraft.client.MinecraftClient;

/**
 * Online relay for cosmetics, so VoidCyan players see each other on any server (even ones that mangle the skin-layer
 * bit CosmeticSync uses). A tiny MQTT 3.1.1 client talks to two free public brokers at once over TLS: each player keeps
 * one retained message, topic voidcyan/v1/n/(lowercase name), payload "1;(outfit in hex)" ("1;" alone when not
 * sharing the outfit). The broker clears it by itself when the game closes or drops (the "last will"), and everyone
 * subscribed to voidcyan/v1/n/+ learns who uses VoidCyan and what they wear.
 *
 * Only your Minecraft name and outfit are sent; never the server you're on. Names are used rather than UUIDs because
 * offline-mode servers give players different UUIDs than their accounts.
 *
 * Each player also has an inbox, voidcyan/v1/c/(lowercase name), for direct messages between VoidCyan players (chess
 * invites and moves, friend requests and friend messages). Messages there aren't kept: if you're offline they're gone.
 */
public final class CosmeticRelay {
   public static boolean enabled = true;

   private static final String[] BROKERS = {"broker.emqx.io", "broker.hivemq.com"};
   private static final String PREFIX = "voidcyan/v1/n/";
   private static final String INBOX = "voidcyan/v1/c/";
   /** Called on the game thread with every direct message sent to us (both brokers deliver it, so expect duplicates). */
   private static final java.util.List<java.util.function.Consumer<String>> LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();

   /** Adds a handler for direct messages (chess, friend requests); each one ignores what isn't for it. */
   public static void listen(java.util.function.Consumer<String> handler) {
      LISTENERS.add(handler);
   }
   private static final int KEEPALIVE = 60;

   /** One known VoidCyan player: outfit (null when not shared) and when we heard from them. */
   public record Entry(Loadout loadout, long seenAt) {
   }

   /** Per broker: lowercase name -> entry. Merged on lookup so either broker is enough. */
   private static final Map<String, Entry>[] TABLES;
   private static final Conn[] CONNS = new Conn[BROKERS.length];
   private static volatile String published = null;
   private static String myName = "";

   static {
      @SuppressWarnings("unchecked")
      Map<String, Entry>[] t = new Map[BROKERS.length];
      for (int i = 0; i < t.length; i++) t[i] = new ConcurrentHashMap<>();
      TABLES = t;
   }

   private CosmeticRelay() {
   }

   public static Entry lookup(String name) {
      if (!enabled || name == null) return null;
      String key = name.toLowerCase(Locale.ROOT);
      if (key.equals(myName)) return null;
      Entry best = null;
      for (Map<String, Entry> t : TABLES) {
         Entry e = t.get(key);
         if (e != null && (best == null || e.seenAt() > best.seenAt())) best = e;
      }
      return best;
   }

   /** Sends a direct message to another VoidCyan player's inbox (through every connected broker). */
   public static boolean send(String toName, String payload) {
      boolean any = false;
      for (Conn c : CONNS) {
         if (c != null && c.up) {
            c.publish(INBOX + toName.toLowerCase(Locale.ROOT), payload, false);
            any = true;
         }
      }
      return any;
   }

   /** Dev visual test: pretend these players are online. */
   public static void uiTestOnline(String... names) {
      for (String n : names) TABLES[0].put(n.toLowerCase(Locale.ROOT), new Entry(new Loadout(), System.currentTimeMillis()));
   }

   /** Names of everyone online with VoidCyan right now (lowercase, without you). */
   public static java.util.Set<String> onlineNames() {
      java.util.Set<String> out = new java.util.TreeSet<>();
      if (!enabled) return out;
      for (Map<String, Entry> t : TABLES) out.addAll(t.keySet());
      out.remove(myName);
      return out;
   }

   public static String myName() {
      return myName;
   }

   public static boolean connected() {
      for (Conn c : CONNS) if (c != null && c.up) return true;
      return false;
   }

   /** What we want the brokers to hold for us right now ("" = nothing). */
   private static String wanted() {
      if (!enabled || !CosmeticSync.announce) return "";
      // The outfit, then your colors and Cape Maker design (older VoidCyan only reads the outfit)
      Loadout mine = Loadout.mine();
      return "1;" + (CosmeticSync.shareCosmetics ? Long.toHexString(mine.encode()) + ";" + mine.extras() : "");
   }

   /** Every client tick: start the connections once we're in game, and publish when the outfit changes. */
   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.getSession() == null) return;
      myName = mc.getSession().getUsername().toLowerCase(Locale.ROOT);
      if (!enabled) {
         if (published != null && !published.isEmpty()) publishAll("");
         return;
      }
      if (mc.player == null) return;
      for (int i = 0; i < CONNS.length; i++) {
         if (CONNS[i] == null) {
            CONNS[i] = new Conn(i, BROKERS[i]);
            Thread t = new Thread(CONNS[i]::run, "VoidCyan-Relay-" + i);
            t.setDaemon(true);
            t.start();
         }
      }
      String w = wanted();
      if (!w.equals(published)) publishAll(w);
   }

   private static void publishAll(String payload) {
      published = payload;
      for (Conn c : CONNS) if (c != null) c.publishSelf(payload);
   }

   /** Game closing: clear our message right away (the last will would do it too, a bit later). */
   public static void shutdown() {
      for (Conn c : CONNS) {
         if (c == null) continue;
         c.publishSelf("");
         c.close();
      }
   }

   // ---- one broker connection ----

   private static final class Conn {
      final int index;
      final String host;
      volatile boolean up;
      private Socket socket;
      private OutputStream out;
      private final Object lock = new Object();
      private String topic;

      Conn(int index, String host) {
         this.index = index;
         this.host = host;
      }

      void run() {
         long backoff = 5_000L;
         while (true) {
            try {
               this.connect();
               backoff = 5_000L;
               this.readLoop();
            } catch (Exception ignored) {
            } finally {
               this.up = false;
               this.close();
               TABLES[this.index].clear();
            }
            try {
               Thread.sleep(backoff);
            } catch (InterruptedException e) {
               return;
            }
            backoff = Math.min(120_000L, backoff * 2L);
         }
      }

      private void connect() throws IOException {
         Socket raw = new Socket();
         raw.connect(new InetSocketAddress(this.host, 8883), 10_000);
         SSLSocket tls = (SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(raw, this.host, 8883, true);
         tls.startHandshake();
         tls.setSoTimeout((KEEPALIVE + 30) * 1000);
         this.socket = tls;
         this.out = tls.getOutputStream();
         this.topic = PREFIX + myName;
         String clientId = String.format("vc%012x", (System.nanoTime() ^ Double.doubleToLongBits(Math.random())) & 0xFFFFFFFFFFFFL);

         // CONNECT: clean session, retained empty last will on our topic (clears our message when we drop)
         ByteArrayOutputStream b = new ByteArrayOutputStream();
         str(b, "MQTT");
         b.write(4);
         b.write(0x02 | 0x04 | 0x20);
         b.write(KEEPALIVE >> 8);
         b.write(KEEPALIVE & 255);
         str(b, clientId);
         str(b, this.topic);
         bytes(b, new byte[0]);
         this.send(0x10, b.toByteArray());
         DataInputStream in = new DataInputStream(this.socket.getInputStream());
         int type = in.readUnsignedByte();
         byte[] ack = new byte[remaining(in)];
         in.readFully(ack);
         if (type >> 4 != 2 || ack.length < 2 || ack[1] != 0) throw new IOException("refused");

         // SUBSCRIBE to everyone's outfits and to our own inbox (QoS 0)
         ByteArrayOutputStream s = new ByteArrayOutputStream();
         s.write(0);
         s.write(1);
         str(s, PREFIX + "+");
         s.write(0);
         str(s, INBOX + myName);
         s.write(0);
         this.send(0x82, s.toByteArray());
         this.up = true;
         String p = published;
         if (p != null) this.publishSelf(p);
         // Keepalive pings
         Thread ping = new Thread(() -> {
            while (this.up) {
               try {
                  Thread.sleep(KEEPALIVE * 500L);
                  this.send(0xC0, new byte[0]);
               } catch (Exception e) {
                  return;
               }
            }
         }, "VoidCyan-RelayPing-" + this.index);
         ping.setDaemon(true);
         ping.start();
      }

      private void readLoop() throws IOException {
         DataInputStream in = new DataInputStream(this.socket.getInputStream());
         while (true) {
            int head = in.readUnsignedByte();
            byte[] body = new byte[remaining(in)];
            in.readFully(body);
            if (head >> 4 != 3) continue;
            // PUBLISH: topic, (packet id if QoS > 0), payload
            int tl = (body[0] & 255) << 8 | body[1] & 255;
            String t = new String(body, 2, tl, StandardCharsets.UTF_8);
            int off = 2 + tl + (((head >> 1) & 3) > 0 ? 2 : 0);
            String payload = new String(body, off, body.length - off, StandardCharsets.UTF_8);
            if (t.startsWith(INBOX)) {
               if (!LISTENERS.isEmpty() && !payload.isEmpty() && payload.length() < 768) {
                  Runnable deliver = () -> {
                     for (var handler : LISTENERS) {
                        try {
                           handler.accept(payload);
                        } catch (RuntimeException ignored) {
                        }
                     }
                  };
                  MinecraftClient mc = MinecraftClient.getInstance();
                  if (mc != null) mc.execute(deliver);
                  else deliver.run();
               }
               continue;
            }
            if (!t.startsWith(PREFIX)) continue;
            String name = t.substring(PREFIX.length()).toLowerCase(Locale.ROOT);
            if (name.isEmpty() || name.length() > 16) continue;
            if (payload.isEmpty()) {
               TABLES[this.index].remove(name);
               continue;
            }
            String[] parts = payload.split(";", -1);
            if (parts.length < 2 || !parts[0].equals("1")) continue;
            Loadout l = null;
            if (!parts[1].isEmpty()) {
               try {
                  l = Loadout.decode(Long.parseLong(parts[1], 16));
                  if (l != null) l.readExtras(parts, 2);
               } catch (NumberFormatException ignored) {
               }
            }
            TABLES[this.index].put(name, new Entry(l, System.currentTimeMillis()));
            if (TABLES[this.index].size() > 5000) TABLES[this.index].clear();
         }
      }

      void publishSelf(String payload) {
         if (this.topic != null) this.publish(this.topic, payload, true);
      }

      void publish(String topic, String payload, boolean retain) {
         if (!this.up) return;
         try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            str(b, topic);
            b.write(payload.getBytes(StandardCharsets.UTF_8));
            this.send(retain ? 0x31 : 0x30, b.toByteArray());
         } catch (IOException e) {
            this.close();
         }
      }

      private void send(int head, byte[] body) throws IOException {
         synchronized (this.lock) {
            if (this.out == null) throw new IOException("closed");
            ByteArrayOutputStream p = new ByteArrayOutputStream();
            p.write(head);
            int len = body.length;
            do {
               int d = len & 127;
               len >>>= 7;
               p.write(len > 0 ? d | 128 : d);
            } while (len > 0);
            p.write(body);
            this.out.write(p.toByteArray());
            this.out.flush();
         }
      }

      void close() {
         this.up = false;
         try {
            if (this.socket != null) this.socket.close();
         } catch (IOException ignored) {
         }
         this.out = null;
      }
   }

   private static int remaining(DataInputStream in) throws IOException {
      int value = 0, mul = 1;
      for (int i = 0; i < 4; i++) {
         int d = in.readUnsignedByte();
         value += (d & 127) * mul;
         if ((d & 128) == 0) return value;
         mul *= 128;
      }
      throw new IOException("bad length");
   }

   private static void str(ByteArrayOutputStream b, String s) {
      bytes(b, s.getBytes(StandardCharsets.UTF_8));
   }

   private static void bytes(ByteArrayOutputStream b, byte[] d) {
      b.write(d.length >> 8);
      b.write(d.length & 255);
      b.write(d, 0, d.length);
   }
}
