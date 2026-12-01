package com.voidcyan.client.cosmetic;

import com.voidcyan.client.mixin.accessor.PlayerLikeEntityAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * VoidCyan players finding each other on any server, with no backend.
 *
 * The skin-layer byte every client sends (cape, jacket, sleeves, pants, hat) has one bit no layer uses (0x80). The
 * server stores the byte as-is and passes it on to everyone who can see you, and vanilla rendering ignores that bit.
 * VoidCyan keeps it set. Some other clients send every bit set, though, so the bit alone only makes someone a
 * candidate: they count as VoidCyan (badge, outfit) once a whole frame from them passes its CRC, or the relay knows them.
 *
 * Your cosmetics ride on the same bit: a frame is a 1.2 s low "preamble", then 21 flips whose spacing (4, 10, 16 or
 * 22 ticks) carries 2 bits each: a 34-bit loadout and an 8-bit CRC, about 15 s and 23 tiny settings packets.
 * It's sent when a VoidCyan player comes into range, when your outfit changes, and every 90 s while one is near.
 *
 * Some servers (old versions behind ViaVersion, some proxies) don't pass that byte through cleanly: one that reads
 * it as a variable-length number swallows the next field, your main hand, and the server flips it to Left. So after
 * every settings packet the server's copy of your own player is checked; if the hand or the byte came back wrong, the
 * bit is switched off for that server (badges and outfits can't work there) and your settings are sent again.
 */
public final class CosmeticSync {
   public static boolean announce = true;
   public static boolean shareCosmetics = true;
   public static boolean showBadges = true;
   public static boolean showOthers = true;

   private static final int BIT = 0x80;
   private static final int PREAMBLE_TICKS = 24, BASE = 4, STEP = 6, SYMBOLS = 21;

   // ---- sending ----
   private static boolean bit = true;
   private static int[][] queue;
   private static int queueIdx, queueWait;
   private static long lastCode = -1L;
   private static int sendAtTick = -1, tick, lastFrameTick = -100000, secondSendTick = -1;
   private static boolean announcedBit = true;
   /** Servers (address) that mangle the bit, for this session. */
   private static final java.util.Set<String> UNSAFE = new java.util.HashSet<>();
   private static String server = "";
   private static boolean unsafe;
   private static int checkAtTick = -1;

   // ---- receiving ----
   private static final class Peer {
      UUID uuid;
      boolean value;
      long changedAt;
      boolean inFrame;
      int count;
      long code;
   }

   private static final Map<Integer, Peer> PEERS = new HashMap<>();
   /** Players with the bit set right now (maybe VoidCyan, maybe a client that sets every bit). */
   private static final Map<UUID, Long> CANDIDATES = new HashMap<>();
   /** Players that sent us a frame with a good CRC: certainly VoidCyan. */
   private static final Map<UUID, Long> USERS = new HashMap<>();
   private static final Map<UUID, Loadout> LOADOUTS = new HashMap<>();
   /** VoidCyan players we've already sent our outfit to (last time they were near). */
   private static final Map<UUID, Long> GREETED = new HashMap<>();
   /** VoidCyan players near us that the relay told us about (for the island hello). */
   private static final Map<UUID, Long> RELAY_SEEN = new HashMap<>();

   private CosmeticSync() {
   }

   /** The bit we report in our skin-layer byte right now. */
   public static boolean bit() {
      return announce && !unsafe && bit;
   }

   /** True when this server breaks the bit (so VoidCyan players can't see each other here). */
   public static boolean blockedHere() {
      return unsafe;
   }

   private static void sendSettings(MinecraftClient mc) {
      mc.options.sendClientSettings();
      checkAtTick = tick + 40;
   }

   /** Compares the server's copy of our own player with what we sent (see the class comment). */
   private static void checkEcho(MinecraftClient mc) {
      if (unsafe || !announce || queue != null || checkAtTick < 0 || tick < checkAtTick) return;
      checkAtTick = -1;
      var sent = mc.options.getSyncedOptions();
      Byte echoed = mc.player.getDataTracker().get(PlayerLikeEntityAccessor.voidcyan$partsId());
      boolean handOk = mc.player.getMainArm() == mc.options.getMainArm().getValue();
      boolean partsOk = echoed != null && (echoed & 0xFF) == (sent.playerModelParts() & 0xFF);
      if (handOk && partsOk) return;
      unsafe = true;
      UNSAFE.add(server);
      queue = null;
      bit = true;
      // Send again without the bit so the server puts your hand and skin layers back
      mc.options.sendClientSettings();
      com.voidcyan.client.module.IslandHud.activity("Cosmetic sync off", "this server can't carry it", com.voidcyan.client.screen.VcIcons.SHIELD);
   }

   public static boolean sending() {
      return queue != null;
   }

   /** Sent us a valid frame lately and still has the bit set, or online on the relay under this name. */
   public static boolean isVoidCyan(UUID id, String name) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && mc.player.getUuid().equals(id)) return announce;
      long now = System.currentTimeMillis();
      if (!unsafe) {
         Long ok = USERS.get(id), on = CANDIDATES.get(id);
         if (ok != null && now - ok < 300_000L && on != null && now - on < 30_000L) return true;
      }
      return CosmeticRelay.lookup(name) != null;
   }

   public static boolean isVoidCyan(PlayerEntity p) {
      return isVoidCyan(p.getUuid(), p.getName().getString());
   }

   /** Dev visual test: pretend this player sent an outfit. */
   public static void uiTestPut(UUID id, Loadout l) {
      LOADOUTS.put(id, l);
   }

   /** What this player wears: yours, or what another VoidCyan player sent; null for nothing / unknown. */
   public static Loadout loadoutFor(PlayerEntity p) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (p == mc.player) return Loadout.mine();
      // /fakeplayer dummies wear your loadout so you can see it from the outside
      if (com.voidcyan.client.module.FakePlayers.isFake(p)) return com.voidcyan.client.module.FakePlayers.copyCosmetics ? Loadout.mine() : null;
      if (!showOthers) return null;
      // The relay is the freshest; the skin-layer bit fills in when it isn't reachable
      CosmeticRelay.Entry r = CosmeticRelay.lookup(p.getName().getString());
      if (r != null && r.loadout() != null) return r.loadout();
      return LOADOUTS.get(p.getUuid());
   }

   public static Loadout loadoutForId(int entityId) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && entityId == mc.player.getId()) return Loadout.mine();
      if (mc.world == null) return null;
      Entity e = mc.world.getEntityById(entityId);
      return e instanceof PlayerEntity p ? loadoutFor(p) : null;
   }

   private static final net.minecraft.text.StyleSpriteSource.Font BADGE_FONT =
      new net.minecraft.text.StyleSpriteSource.Font(net.minecraft.util.Identifier.of("voidcyan", "badge"));

   /** "[V] name": the badge glyph (its own font, so it keeps its colors) in front of a name. */
   public static net.minecraft.text.Text withBadge(net.minecraft.text.Text name) {
      return net.minecraft.text.Text.empty()
         .append(net.minecraft.text.Text.literal("").styled(s -> s.withFont(BADGE_FONT).withColor(0xFFFFFF).withBold(false).withItalic(false)))
         .append(net.minecraft.text.Text.literal(" "))
         .append(name);
   }

   public static int nearbyUsers() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null) return 0;
      int n = 0;
      for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && isVoidCyan(p)) n++;
      return n;
   }

   // ---- receiving ----

   /** A player's skin-layer byte arrived (spawn data or a change). */
   public static void onParts(PlayerEntity p, byte value) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (p == mc.player || com.voidcyan.client.module.FakePlayers.isFake(p)) return;
      boolean b = (value & BIT) != 0;
      long now = System.currentTimeMillis();
      Peer peer = PEERS.get(p.getId());
      if (peer == null || !peer.uuid.equals(p.getUuid())) {
         peer = new Peer();
         peer.uuid = p.getUuid();
         peer.value = b;
         peer.changedAt = now;
         PEERS.put(p.getId(), peer);
         if (b) CANDIDATES.put(p.getUuid(), now);
         return;
      }
      if (b == peer.value) return;
      long gap = now - peer.changedAt;
      peer.value = b;
      peer.changedAt = now;
      if (b) CANDIDATES.put(p.getUuid(), now);
      if (!peer.inFrame) {
         // Low long enough, then high: a frame starts
         if (b && gap >= (PREAMBLE_TICKS - 5) * 50L) {
            peer.inFrame = true;
            peer.count = 0;
            peer.code = 0L;
         }
         return;
      }
      float ticks = gap / 50.0F;
      int sym = Math.round((ticks - BASE) / STEP);
      if (sym < 0 || sym > 3 || Math.abs(ticks - (BASE + STEP * sym)) > 2.8F) {
         peer.inFrame = false;
         return;
      }
      peer.code = peer.code << 2 | sym;
      if (++peer.count == SYMBOLS) {
         peer.inFrame = false;
         long payload = peer.code >>> 8;
         if (checksum(payload) == (int)(peer.code & 0xFFL)) {
            Loadout l = Loadout.decode(payload);
            if (l != null) {
               LOADOUTS.put(peer.uuid, l);
               confirmed(p);
            }
         }
      }
   }

   /** A good frame arrived from this player: they really run VoidCyan. */
   private static void confirmed(PlayerEntity p) {
      Long before = USERS.put(p.getUuid(), System.currentTimeMillis());
      if ((before == null || System.currentTimeMillis() - before > 120_000L) && showBadges) {
         com.voidcyan.client.module.IslandHud.activity(p.getName().getString(), "uses VoidCyan", com.voidcyan.client.screen.VcIcons.PEOPLE);
      }
   }

   /** CRC-8 (polynomial 0x07) over the payload's 5 bytes. */
   private static int checksum(long payload) {
      int crc = 0x5A;
      for (int i = 4; i >= 0; i--) {
         crc ^= (int)(payload >>> (i * 8) & 0xFFL);
         for (int b = 0; b < 8; b++) crc = (crc & 0x80) != 0 ? (crc << 1 ^ 0x07) & 0xFF : crc << 1 & 0xFF;
      }
      return crc;
   }

   // ---- sending ----

   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) {
         PEERS.clear();
         GREETED.clear();
         queue = null;
         bit = true;
         server = "";
         return;
      }
      tick++;
      var entry = mc.getCurrentServerEntry();
      String here = mc.isInSingleplayer() ? "singleplayer" : entry != null ? entry.address : "?";
      if (!here.equals(server)) {
         // New server: the join settings already carried the bit, check what came back
         server = here;
         unsafe = UNSAFE.contains(here);
         checkAtTick = tick + 60;
         if (unsafe) mc.options.sendClientSettings();
      }
      checkEcho(mc);
      long now = System.currentTimeMillis();
      // Turned the badge off / on: tell the server once
      if (announce != announcedBit) {
         announcedBit = announce;
         queue = null;
         bit = true;
         sendSettings(mc);
      }
      // A frame that stopped halfway (lag, they walked away) is dropped
      for (Peer pe : PEERS.values()) if (pe.inFrame && now - pe.changedAt > 1500L) pe.inFrame = false;
      boolean anyNear = false;
      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p == mc.player || com.voidcyan.client.module.FakePlayers.isFake(p)) continue;
         Peer pe = PEERS.get(p.getId());
         if (pe == null) {
            // Spawned before we were listening: read the byte directly
            Byte v = p.getDataTracker().get(PlayerLikeEntityAccessor.voidcyan$partsId());
            if (v != null) onParts(p, v);
            pe = PEERS.get(p.getId());
         }
         if (pe != null && pe.value) CANDIDATES.put(p.getUuid(), now);
         // Send our frame to anyone who might be VoidCyan (that's how they get confirmed, and how they confirm us)
         boolean candidate = !unsafe && pe != null && pe.value;
         if (!candidate && !isVoidCyan(p)) continue;
         // Found through the relay: say hi on the island once in a while too
         if (CosmeticRelay.lookup(p.getName().getString()) != null) {
            Long said = RELAY_SEEN.put(p.getUuid(), now);
            if ((said == null || now - said > 120_000L) && showBadges) {
               com.voidcyan.client.module.IslandHud.activity(p.getName().getString(), "uses VoidCyan", com.voidcyan.client.screen.VcIcons.PEOPLE);
            }
         }
         anyNear = true;
         Long g = GREETED.get(p.getUuid());
         if (g == null) {
            // Send now, and once more a little later in case the first frame got garbled on the way
            scheduleSend(20 + (int)(Math.random() * 40));
            secondSendTick = tick + 500;
         }
         GREETED.put(p.getUuid(), now);
      }
      GREETED.values().removeIf(t -> now - t > 60_000L);
      if (PEERS.size() > 256) PEERS.clear();
      if (!announce || unsafe) {
         queue = null;
         return;
      }
      // Not sharing the outfit still sends an empty one, so others can confirm we're VoidCyan
      long code = shareCosmetics ? Loadout.mine().encode() : new Loadout().encode();
      if (code != lastCode) {
         if (lastCode != -1L && anyNear) scheduleSend(40);
         lastCode = code;
      }
      if (anyNear && tick - lastFrameTick > 1800) scheduleSend(0);
      if (secondSendTick >= 0 && tick >= secondSendTick) {
         secondSendTick = -1;
         if (anyNear) scheduleSend(0);
      }
      if (queue == null && sendAtTick >= 0 && tick >= sendAtTick) {
         sendAtTick = -1;
         startFrame(code);
      }
      if (queue != null && --queueWait <= 0) {
         int[] step = queue[queueIdx++];
         bit = step[1] != 0;
         sendSettings(mc);
         if (queueIdx >= queue.length) {
            queue = null;
            bit = true;
         } else {
            queueWait = queue[queueIdx][0];
         }
      }
   }

   private static void scheduleSend(int delayTicks) {
      int at = tick + delayTicks;
      if (sendAtTick < 0 || at < sendAtTick) sendAtTick = at;
   }

   private static void startFrame(long payload) {
      long code = payload << 8 | checksum(payload);
      int[][] q = new int[2 + SYMBOLS][];
      q[0] = new int[]{1, 0};
      q[1] = new int[]{PREAMBLE_TICKS, 1};
      boolean v = true;
      for (int i = 0; i < SYMBOLS; i++) {
         int sym = (int)(code >>> (2 * (SYMBOLS - 1 - i)) & 3L);
         v = !v;
         q[2 + i] = new int[]{BASE + STEP * sym, v ? 1 : 0};
      }
      queue = q;
      queueIdx = 0;
      queueWait = 1;
      lastFrameTick = tick;
   }

   // ---- config ----

   public static void load(Properties p) {
      announce = Boolean.parseBoolean(p.getProperty("syncAnnounce", "true"));
      shareCosmetics = Boolean.parseBoolean(p.getProperty("syncShare", "true"));
      showBadges = Boolean.parseBoolean(p.getProperty("syncBadges", "true"));
      showOthers = Boolean.parseBoolean(p.getProperty("syncShowOthers", "true"));
      announcedBit = announce;
      CosmeticRelay.enabled = Boolean.parseBoolean(p.getProperty("syncRelay", "true"));
   }

   public static void save(Properties p) {
      p.setProperty("syncAnnounce", String.valueOf(announce));
      p.setProperty("syncShare", String.valueOf(shareCosmetics));
      p.setProperty("syncBadges", String.valueOf(showBadges));
      p.setProperty("syncShowOthers", String.valueOf(showOthers));
      p.setProperty("syncRelay", String.valueOf(CosmeticRelay.enabled));
   }

}
