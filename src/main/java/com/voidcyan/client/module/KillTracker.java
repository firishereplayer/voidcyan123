package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Kill detection that doesn't need the server to print a death message.
 *
 * Deaths are seen two ways (whichever comes first): the death entity status the server sends to everyone
 * nearby, and a player's synced health reaching 0. A death counts as your kill when, just before it:
 * - you blew up an End Crystal close to them (crystal kill),
 * - you detonated a Respawn Anchor close to them (anchor kill),
 * - or you hit them in the last few seconds (melee kill; covers knocking them into the void / off a ledge).
 * Chat death messages that name you are still used too, for kills outside render distance.
 */
public final class KillTracker {
   private static final long MELEE_WINDOW_MS = 8000L;
   private static final long EXPLOSION_WINDOW_MS = 1500L;
   private static final double CRYSTAL_RANGE_SQ = 12.0 * 12.0;
   private static final double ANCHOR_RANGE_SQ = 10.0 * 10.0;

   /** Last time you hit each player (by entity id). */
   private static final Map<Integer, Long> HITS = new HashMap<>();
   /** Recently counted victims, so one death isn't counted twice by the different signals. */
   private static final Map<UUID, Long> COUNTED = new HashMap<>();
   /** Players currently seen dead (so the health check fires once per death). */
   private static final Set<Integer> DEAD = new HashSet<>();
   /**
    * Players you hit recently and where they last stood. Many PvP servers never let a player die: they cancel the
    * death and teleport them to spawn, so only the chat message is left. The spot is kept from before any teleport.
    */
   private static final Map<Integer, Spot> TARGETS = new HashMap<>();
   private static long crystalAt = 0L;

   private static final class Spot {
      PlayerEntity player;
      Vec3d pos;
      float yaw;
      long hitAt;
      long frozenUntil;
   }
   private static Vec3d crystalPos = Vec3d.ZERO;
   private static long anchorAt = 0L;
   private static Vec3d anchorPos = Vec3d.ZERO;

   private KillTracker() {
   }

   /** You attacked an entity (melee hit or popping a crystal). */
   public static void onAttack(Entity target) {
      long now = System.currentTimeMillis();
      if (target instanceof EndCrystalEntity) {
         crystalAt = now;
         crystalPos = target.getEntityPos();
      } else if (target instanceof PlayerEntity p) {
         HITS.put(target.getId(), now);
         Spot s = TARGETS.computeIfAbsent(p.getId(), id -> new Spot());
         if (s.player != p || now >= s.frozenUntil) {
            s.pos = p.getEntityPos();
            s.yaw = p.bodyYaw;
            s.frozenUntil = 0L;
         }
         s.player = p;
         s.hitAt = now;
      }
   }

   /** You right-clicked a charged anchor outside the Nether (it explodes). */
   public static void onAnchorBlown(BlockPos pos) {
      anchorAt = System.currentTimeMillis();
      anchorPos = Vec3d.ofCenter(pos);
   }

   /** The server told everyone nearby this entity died (entity status 3). */
   public static void onDeathStatus(Entity entity) {
      if (entity instanceof PlayerEntity p) onDeath(p);
   }

   /** Every tick: catches deaths through health reaching 0 (some servers skip the death status). */
   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) {
         DEAD.clear();
         return;
      }
      Set<Integer> seen = new HashSet<>();
      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p == mc.player) continue;
         seen.add(p.getId());
         if (p.isDead() || p.getHealth() <= 0.0F) {
            if (DEAD.add(p.getId())) onDeath(p);
         } else {
            DEAD.remove(p.getId());
         }
      }
      DEAD.retainAll(seen);
      long now = System.currentTimeMillis();
      HITS.values().removeIf(t -> now - t > MELEE_WINDOW_MS);
      TARGETS.values().removeIf(s -> now - s.hitAt > MELEE_WINDOW_MS);
      for (Spot s : TARGETS.values()) {
         // Removed from the world, or not updated while a teleport's "before" spot is held
         if (s.player.isRemoved() || now < s.frozenUntil) continue;
         Vec3d at = s.player.getEntityPos();
         if (at.squaredDistanceTo(s.pos) > 8.0 * 8.0) {
            // A jump this big in one tick is a teleport (respawn, /spawn, pearl): keep where they were for a moment
            s.frozenUntil = now + 2000L;
         } else {
            s.pos = at;
            s.yaw = s.player.bodyYaw;
         }
      }
      for (Iterator<Map.Entry<UUID, Long>> it = COUNTED.entrySet().iterator(); it.hasNext(); ) {
         if (now - it.next().getValue() > 5000L) it.remove();
      }
   }

   private static void onDeath(PlayerEntity victim) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || victim == mc.player) return;
      long now = System.currentTimeMillis();
      Long last = COUNTED.get(victim.getUuid());
      if (last != null && now - last < 5000L) return;
      String type = attribute(victim, now);
      if (type == null) {
         KillEffects.onDeath(victim, false);
         return;
      }
      COUNTED.put(victim.getUuid(), now);
      count(type);
      IslandHud.activity("+1 Kill", victim.getName().getString(), com.voidcyan.client.screen.VcIcons.BOLT);
      KillFeed.onOwnKill(victim.getName().getString(), type);
      KillEffects.onDeath(victim, true);
      com.voidcyan.client.more.MoreModules.onKill(victim);
   }

   /** "crystal", "anchor", "melee", or null when it wasn't you. */
   private static String attribute(PlayerEntity victim, long now) {
      Vec3d pos = victim.getEntityPos();
      if (now - crystalAt < EXPLOSION_WINDOW_MS && pos.squaredDistanceTo(crystalPos) < CRYSTAL_RANGE_SQ) return "crystal";
      if (now - anchorAt < EXPLOSION_WINDOW_MS && pos.squaredDistanceTo(anchorPos) < ANCHOR_RANGE_SQ) return "anchor";
      Long hit = HITS.get(victim.getId());
      if (hit != null && now - hit < MELEE_WINDOW_MS) return "melee";
      if (victim == VoidCyanClient.lastAttackedEntity && now - VoidCyanClient.lastAttackTime < MELEE_WINDOW_MS) return "melee";
      return null;
   }

   public static void init() {
      // Action bar too: some servers only say "You killed X" there
      net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> onChatMessage(message.getString()));
   }

   /**
    * Chat fallback for kills you can't see happen (out of range, or servers that hide the death). Only two strict
    * shapes count, so your own deaths ("X killed you") never do:
    * "Victim ... by You" / "Victim ... fighting You", and "You killed Victim".
    */
   public static void onChatMessage(String plain) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.getNetworkHandler() == null || plain == null) return;
      String me = java.util.regex.Pattern.quote(mc.player.getName().getString());
      String msg = plain.trim().replaceAll("§.", "");
      String meName = mc.player.getName().getString();
      String victim = null;
      // "[Rank] Victim was slain by You": the victim is the first real player named before "by" / "fighting"
      java.util.regex.Matcher a = java.util.regex.Pattern.compile("^(.*?)\\b(?:by|fighting)\\W+(?:\\S+\\W+)?" + me + "\\b", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(msg);
      // "You killed [Rank] Victim" (your name or a plain "You", e.g. on the action bar)
      java.util.regex.Matcher b = java.util.regex.Pattern.compile("^\\W*(?:\\[[^\\]]*\\]\\s*)*(?:" + me + "|you)\\W* (?:have |has )?(?:killed|eliminated|slew|slayed|destroyed)\\W+(.*)$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(msg);
      if (a.find()) victim = firstPlayer(a.group(1), meName);
      else if (b.find()) victim = firstPlayer(b.group(1), meName);
      // Must be a real player on the server (not "Zombie was slain by ...")
      if (victim == null) return;
      var entry = mc.getNetworkHandler().getPlayerListEntry(victim);
      if (entry == null) return;
      UUID id = entry.getProfile().id();
      long now = System.currentTimeMillis();
      Long last = COUNTED.get(id);
      if (last != null && now - last < 5000L) return;
      COUNTED.put(id, now);
      String lower = msg.toLowerCase();
      String type = lower.contains("respawn anchor") || lower.contains("intentional game design") || now - anchorAt < 3000L ? "anchor"
         : lower.contains("crystal") || lower.contains("blown up") || now - crystalAt < 3000L ? "crystal" : "melee";
      count(type);
      IslandHud.activity("+1 Kill", entry.getProfile().name(), com.voidcyan.client.screen.VcIcons.BOLT);
      KillFeed.onOwnKill(entry.getProfile().name(), type);
      playEffect(entry.getProfile().name());
   }

   /** The first word in `text` that is a player on the tab list (skips ranks, "was slain", and you). */
   private static String firstPlayer(String text, String me) {
      var nh = MinecraftClient.getInstance().getNetworkHandler();
      if (nh == null) return null;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("[A-Za-z0-9_]{3,16}").matcher(text);
      while (m.find()) {
         String n = m.group();
         if (!n.equalsIgnoreCase(me) && nh.getPlayerListEntry(n) != null) return n;
      }
      return null;
   }

   /** Chat-confirmed kill: play the kill effect where the victim was (before any respawn teleport). */
   private static void playEffect(String name) {
      MinecraftClient mc = MinecraftClient.getInstance();
      for (Spot s : TARGETS.values()) {
         if (s.player.getName().getString().equalsIgnoreCase(name)) {
            KillEffects.onDeath(s.player, true, s.pos, s.yaw);
            return;
         }
      }
      // Not hit by you recently (bow, crystal, chat-only kill): use them where they are, if they're still around
      if (mc.world == null) return;
      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p != mc.player && p.getName().getString().equalsIgnoreCase(name)) {
            if (p.squaredDistanceTo(mc.player) < 64.0 * 64.0) KillEffects.onDeath(p, true);
            return;
         }
      }
   }

   private static void count(String type) {
      VoidCyanClient.sessionKills++;
      VoidCyanClient.allTimeKills++;
      if (type.equals("crystal")) {
         VoidCyanClient.sessionCrystalKills++;
         VoidCyanClient.allTimeCrystalKills++;
      } else if (type.equals("anchor")) {
         VoidCyanClient.sessionAnchorKills++;
         VoidCyanClient.allTimeAnchorKills++;
      }
      com.voidcyan.client.CritEffectsManager.onKill(MinecraftClient.getInstance());
      KillStreak.onKill();
      VoidCyanClient.saveConfig();
   }
}
