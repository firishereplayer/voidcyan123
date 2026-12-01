package com.voidcyan.client.module;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Custom Crosshair on targets: a crosshair of its own (drawn like the Custom one, in its own color) while you aim at a
 * player, at an end crystal / minecart / charged respawn anchor, or at one of the mobs you picked. Only what your
 * crosshair is really on (vanilla's target, within reach), so it shows nothing you couldn't see.
 */
public final class CrosshairTargets {
   public static final class Group {
      public final String name;
      public final String key;
      public boolean enabled;
      public int color;
      public String pixels;
      final boolean defEnabled;
      final int defColor;
      final String defPixels;

      Group(String name, String key, boolean enabled, int color, String pixels) {
         this.name = name;
         this.key = key;
         this.enabled = this.defEnabled = enabled;
         this.color = this.defColor = color;
         this.pixels = this.defPixels = pixels;
      }

      public String defaultPixels() {
         return this.defPixels;
      }
   }

   public static final Group PLAYERS = new Group("Players", "players", true, 0xFF4A4A, brackets());
   public static final Group OBJECTS = new Group("Crystals, Carts & Anchors", "objects", true, 0xFFB020, diamond());
   public static final Group MOBS = new Group("Mobs", "mobs", false, 0x6CFF6C, cross());
   public static final Group[] GROUPS = {PLAYERS, OBJECTS, MOBS};

   /** Picked mob types (entity ids, e.g. "minecraft:zombie"); empty until loaded = every hostile mob. */
   public static final Set<String> mobTypes = new LinkedHashSet<>();
   private static List<EntityType<?>> mobList;

   private CrosshairTargets() {
   }

   /** The group of what the crosshair is on right now, or null (nothing, or that group is off). */
   public static Group current(MinecraftClient mc) {
      HitResult hit = mc.crosshairTarget;
      if (hit == null || mc.world == null) return null;
      Group g = null;
      if (hit instanceof EntityHitResult eh) {
         Entity e = eh.getEntity();
         if (e instanceof PlayerEntity) g = PLAYERS;
         else if (e instanceof EndCrystalEntity || e instanceof AbstractMinecartEntity) g = OBJECTS;
         else if (mobTypes.contains(Registries.ENTITY_TYPE.getId(e.getType()).toString())) g = MOBS;
         // Invisible players and mobs don't get a marker
         if (g != OBJECTS && mc.player != null && e.isInvisibleTo(mc.player)) g = null;
      } else if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK) {
         BlockState st = mc.world.getBlockState(bh.getBlockPos());
         if (st.isOf(Blocks.RESPAWN_ANCHOR) && st.get(RespawnAnchorBlock.CHARGES) >= 1) g = OBJECTS;
      }
      return g != null && g.enabled ? g : null;
   }

   /** Every mob type you can pick (living things that spawn, not items, boats or other objects), by name. */
   public static List<EntityType<?>> mobList() {
      if (mobList == null) {
         List<EntityType<?>> l = new ArrayList<>();
         for (EntityType<?> t : Registries.ENTITY_TYPE) {
            if (t.getSpawnGroup() != SpawnGroup.MISC && t != EntityType.PLAYER) l.add(t);
         }
         l.sort((a, b) -> a.getName().getString().compareToIgnoreCase(b.getName().getString()));
         mobList = l;
      }
      return mobList;
   }

   public static String[] mobNames() {
      return mobList().stream().map(t -> t.getName().getString()).toArray(String[]::new);
   }

   public static boolean[] mobPicks() {
      List<EntityType<?>> l = mobList();
      boolean[] b = new boolean[l.size()];
      for (int i = 0; i < b.length; i++) b[i] = mobTypes.contains(Registries.ENTITY_TYPE.getId(l.get(i)).toString());
      return b;
   }

   public static void setMobPicks(boolean[] picks) {
      List<EntityType<?>> l = mobList();
      mobTypes.clear();
      for (int i = 0; i < picks.length && i < l.size(); i++) if (picks[i]) mobTypes.add(Registries.ENTITY_TYPE.getId(l.get(i)).toString());
   }

   // ---- default drawings (15x15, see CrosshairPixels) ----

   private static char[] blank() {
      char[] c = new char[CrosshairPixels.SIZE * CrosshairPixels.SIZE];
      java.util.Arrays.fill(c, '0');
      return c;
   }

   private static void dot(char[] c, int x, int y) {
      int n = CrosshairPixels.SIZE;
      if (x >= 0 && y >= 0 && x < n && y < n) c[y * n + x] = '1';
   }

   /** Four corner brackets around the middle, and a centre dot. */
   private static String brackets() {
      char[] c = blank();
      int lo = 3, hi = 11;
      for (int i = 0; i < 3; i++) {
         dot(c, lo + i, lo); dot(c, lo, lo + i);
         dot(c, hi - i, lo); dot(c, hi, lo + i);
         dot(c, lo + i, hi); dot(c, lo, hi - i);
         dot(c, hi - i, hi); dot(c, hi, hi - i);
      }
      dot(c, 7, 7);
      return new String(c);
   }

   /** A diamond outline with a centre dot. */
   private static String diamond() {
      char[] c = blank();
      for (int i = 0; i <= 5; i++) {
         dot(c, 7 + i, 2 + i); dot(c, 7 - i, 2 + i);
         dot(c, 7 + i, 12 - i); dot(c, 7 - i, 12 - i);
      }
      dot(c, 7, 7);
      return new String(c);
   }

   /** A small X. */
   private static String cross() {
      char[] c = blank();
      for (int i = 3; i <= 11; i++) {
         if (Math.abs(i - 7) < 2) continue;
         dot(c, i, i);
         dot(c, 14 - i, i);
      }
      dot(c, 7, 7);
      return new String(c);
   }

   // ---- config ----

   public static void load(Properties p) {
      for (Group g : GROUPS) {
         String k = "crosshairTarget." + g.key + ".";
         g.enabled = Boolean.parseBoolean(p.getProperty(k + "on", String.valueOf(g.defEnabled)));
         try {
            g.color = Integer.parseInt(p.getProperty(k + "color", String.valueOf(g.defColor)).trim()) & 0xFFFFFF;
         } catch (NumberFormatException e) {
            g.color = g.defColor;
         }
         String px = p.getProperty(k + "pixels", "");
         g.pixels = px.length() == CrosshairPixels.SIZE * CrosshairPixels.SIZE ? px : g.defPixels;
      }
      mobTypes.clear();
      String mobs = p.getProperty("crosshairTarget.mobTypes");
      if (mobs == null) {
         // First time: every hostile mob
         for (EntityType<?> t : Registries.ENTITY_TYPE) if (t.getSpawnGroup() == SpawnGroup.MONSTER) mobTypes.add(Registries.ENTITY_TYPE.getId(t).toString());
      } else {
         for (String s : mobs.split(",")) if (!s.isBlank() && Identifier.tryParse(s.trim()) != null) mobTypes.add(s.trim());
      }
   }

   public static void save(Properties p) {
      for (Group g : GROUPS) {
         String k = "crosshairTarget." + g.key + ".";
         p.setProperty(k + "on", String.valueOf(g.enabled));
         p.setProperty(k + "color", String.valueOf(g.color));
         p.setProperty(k + "pixels", g.pixels);
      }
      p.setProperty("crosshairTarget.mobTypes", String.join(",", mobTypes));
   }
}
