package com.voidcyan.client;

import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.BlockView;
import net.minecraft.block.BlockState;

/**
 * Render culling backing the Optimize tab:
 * - Optimize Items: item entities hidden when solid blocks block the view ray.
 * - Optimize Chests: chest block entities hidden when occluded by solid blocks.
 * - Optimize Signs: sign text not rendered beyond a configurable distance (1-128 blocks).
 * Occlusion results are cached per block position (cleared every 200 ms, so a player
 * or item coming around a corner is never hidden for long) so raycasts run at most ~5 per block per second.
 */
public final class OptimizeManager {
   private OptimizeManager() {}

   public static boolean optimizeItems = true;
   public static boolean optimizeChests = true;
   public static boolean optimizeSigns = true;
   public static boolean optimizePlayers = false;
   /** Glass (blocks and panes) counts as a wall for the Optimize culling. Off = you can see things through glass. */
   public static boolean glassBlocksView = false;
   /** HUD FPS Limit: how often the HUD is really drawn (0 = every frame). In between, the last HUD frame is reused. */
   public static int hudFpsLimit = 0;
   public static int signTextDistance = 48;
   public static boolean optimizeSoundSpam = false;
   public static boolean optimizePistons = false;
   public static boolean optimizeChestLids = false;
   public static boolean optimizeTnt = false;
   public static boolean optimizeXpOrbs = false;
   public static boolean optimizeFallingBlocks = false;
   public static boolean optimizeFireworks = false;
   public static boolean optimizeItemFrames = false;
   public static boolean optimizeShadows = false;
   public static boolean optimizePersistentChunks = false;

   /** Sounds one source (same sound at the same spot) may play per 10 seconds before the rest are dropped. */
   private static final int SOUNDS_PER_SOURCE = 3;
   private static final long SOUND_WINDOW_MS = 10_000L;
   private static final java.util.Map<String, java.util.ArrayDeque<Long>> SOUND_SOURCES = new java.util.HashMap<>();

   /** Entities the Optimize toggles hide outright (item frames only past 16 blocks). */
   public static boolean hideEntity(net.minecraft.entity.Entity e, double camX, double camY, double camZ) {
      if (e instanceof net.minecraft.entity.TntEntity) return optimizeTnt;
      if (e instanceof net.minecraft.entity.ExperienceOrbEntity) return optimizeXpOrbs;
      if (e instanceof net.minecraft.entity.FallingBlockEntity) return optimizeFallingBlocks;
      if (e instanceof net.minecraft.entity.projectile.FireworkRocketEntity) return optimizeFireworks;
      if (e instanceof net.minecraft.entity.decoration.ItemFrameEntity && optimizeItemFrames && e.squaredDistanceTo(camX, camY, camZ) > 256.0) return true;
      // Players are never hidden by the distance / culling options below (you always want to see them in PvP)
      if (e instanceof net.minecraft.entity.player.PlayerEntity) return false;
      double distSq = e.squaredDistanceTo(camX, camY, camZ);
      int maxDist = effectiveEntityDistance();
      if (maxDist > 0 && distSq > (double)maxDist * maxDist) return true;
      boolean mob = e instanceof net.minecraft.entity.mob.MobEntity;
      if ((mob ? cullHiddenMobs || cullHiddenEntities : cullHiddenEntities && !(e instanceof net.minecraft.entity.ItemEntity))
         && distSq > 64.0 && !e.isGlowing()) {
         net.minecraft.util.math.Box b = e.getBoundingBox();
         return !anyVisible(key(b.minX, b.minY, b.minZ, 4), boxPoints(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ));
      }
      return false;
   }

   // ---- Optimize tab: culling & FPS ----
   /** Hide mobs/animals that are completely behind walls (like the EntityCulling mod). */
   public static boolean cullHiddenMobs = false;
   /** Don't draw non-player entities further than this many blocks (0 = off). */
   public static int entityDistance = 0;
   /** Don't draw block entities (chests, signs, banners, heads...) further than this (0 = vanilla, 64). */
   public static int blockEntityDistance = 0;
   public static boolean hideBlockParticles = false;
   public static boolean hideExplosionParticles = false;
   public static boolean hideWeather = false;
   /** FPS cap while the game window isn't focused (0 = off). */
   public static int unfocusedFps = 0;

   // ---- More: CPU (FPS caps, particles, name tags), GPU (clouds, texture animations), RAM ----
   /** FPS cap after 30 seconds without any input (like the Dynamic FPS / FPS Reducer mods). 0 = off. */
   public static int afkFps = 0;
   public static final long AFK_AFTER_MS = 30_000L;
   public static long lastInputAt = System.currentTimeMillis();
   /** Max new particles per tick (like LiteCPU); extra ones are dropped. 0 = no limit. */
   public static int particleCapPerTick = 0;
   private static int particlesThisTick = 0;
   /** Particles further than this many blocks aren't spawned at all. 0 = off. */
   public static int particleDistance = 0;
   /** Name tags further than this aren't drawn (text is costly in crowded places). 0 = vanilla. */
   public static int nameTagDistance = 0;
   public static boolean hideClouds = false;
   /** Water, lava, fire, portals etc. stop animating: no texture uploads every tick. */
   public static boolean freezeTextureAnimations = false;
   /** Free memory (garbage collect) when you leave a server or world. */
   public static boolean cleanOnLeave = false;

   // ---- Extra boosts: view distance, culling for everything, adaptive quality ----
   /** Chunks further than this are not drawn, whatever the video setting says (0 = off). The biggest single FPS lever. */
   public static int renderDistanceCap = 0;
   /** Hide every non-player entity (armor stands, boats, minecarts, item frames, projectiles...) that is fully behind walls. */
   public static boolean cullHiddenEntities = false;
   /** Hide block entities (signs, heads, shulkers, beds...) whose block is fully behind walls. */
   public static boolean cullHiddenBlockEntities = false;
   /** Adaptive Quality: FPS to hold. Under it, entity / block entity / particle distances shrink step by step (0 = off). */
   public static int adaptiveTargetFps = 0;
   /** 1 = full quality, down to {@link #ADAPTIVE_MIN} while the FPS is under the target. Not saved. */
   public static float adaptiveScale = 1.0F;
   private static final float ADAPTIVE_MIN = 0.3F;
   private static int adaptiveTicks = 0;

   private static boolean adapting() {
      return adaptiveTargetFps > 0 && adaptiveScale < 0.999F;
   }

   /** Entity distance in blocks after Adaptive Quality (0 = no limit). */
   public static int effectiveEntityDistance() {
      if (!adapting()) return entityDistance;
      return Math.max(16, Math.round((entityDistance > 0 ? entityDistance : 128) * adaptiveScale));
   }

   private static int effectiveBlockEntityDistance() {
      if (!adapting()) return blockEntityDistance;
      return Math.max(12, Math.round((blockEntityDistance > 0 ? blockEntityDistance : 64) * adaptiveScale));
   }

   private static int effectiveParticleDistance() {
      if (!adapting()) return particleDistance;
      return Math.max(8, Math.round((particleDistance > 0 ? particleDistance : 48) * adaptiveScale));
   }

   private static int effectiveParticleCap() {
      if (!adapting()) return particleCapPerTick;
      return Math.max(30, Math.round((particleCapPerTick > 0 ? particleCapPerTick : 400) * adaptiveScale));
   }

   /** Once a second: lower the quality scale while the FPS is under the target, raise it again when there is headroom. */
   private static void tickAdaptive() {
      if (adaptiveTargetFps <= 0) {
         adaptiveScale = 1.0F;
         return;
      }
      if (++adaptiveTicks < 20) return;
      adaptiveTicks = 0;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client == null || client.world == null || !client.isWindowFocused() || isAfk()) return;
      int target = adaptiveTargetFps;
      int cap = client.options.getMaxFps().getValue();
      if (cap < 260) target = Math.min(target, Math.max(20, cap - 5));
      int fps = client.getCurrentFps();
      if (fps < target * 0.92F) adaptiveScale = Math.max(ADAPTIVE_MIN, adaptiveScale - 0.1F);
      else if (fps > target * 1.12F) adaptiveScale = Math.min(1.0F, adaptiveScale + 0.05F);
   }

   /** View distance after the cap. */
   public static int capViewDistance(int chunks) {
      return renderDistanceCap > 0 && chunks > renderDistanceCap ? renderDistanceCap : chunks;
   }

   /** Block entity fully behind walls? Only for renderers that stay inside their own block. */
   public static boolean blockEntityHidden(net.minecraft.block.entity.BlockEntity be, Vec3d cam) {
      if (!cullHiddenBlockEntities || be == null || cam == null) return false;
      if (be instanceof net.minecraft.block.entity.BannerBlockEntity || be instanceof net.minecraft.block.entity.BeaconBlockEntity
         || be instanceof net.minecraft.block.entity.EndGatewayBlockEntity || be instanceof net.minecraft.block.entity.ConduitBlockEntity
         || be instanceof net.minecraft.block.entity.PistonBlockEntity || be instanceof net.minecraft.block.entity.BellBlockEntity) return false;
      BlockPos pos = be.getPos();
      if (Vec3d.ofCenter(pos).squaredDistanceTo(cam) < 64.0) return false;
      return !isBlockVisible(pos);
   }

   // ---- presets: everything off ("unoptimized"), the recommended set ("optimized"), and putting yours back ----

   /** Every Optimize setting as it is now, for {@link #restore}. */
   public static Object[] snapshot() {
      return new Object[]{optimizeItems, optimizeChests, optimizeSigns, optimizePlayers, glassBlocksView, hudFpsLimit, signTextDistance, optimizeSoundSpam,
         optimizePistons, optimizeChestLids, optimizeTnt, optimizeXpOrbs, optimizeFallingBlocks, optimizeFireworks, optimizeItemFrames, optimizeShadows,
         optimizePersistentChunks, cullHiddenMobs, entityDistance, blockEntityDistance, hideBlockParticles, hideExplosionParticles, hideWeather, unfocusedFps,
         afkFps, particleCapPerTick, particleDistance, nameTagDistance, hideClouds, freezeTextureAnimations, cleanOnLeave,
         renderDistanceCap, cullHiddenEntities, cullHiddenBlockEntities, adaptiveTargetFps};
   }

   public static void restore(Object[] v) {
      int i = 0;
      optimizeItems = (Boolean)v[i++];
      optimizeChests = (Boolean)v[i++];
      optimizeSigns = (Boolean)v[i++];
      optimizePlayers = (Boolean)v[i++];
      glassBlocksView = (Boolean)v[i++];
      hudFpsLimit = (Integer)v[i++];
      signTextDistance = (Integer)v[i++];
      optimizeSoundSpam = (Boolean)v[i++];
      optimizePistons = (Boolean)v[i++];
      optimizeChestLids = (Boolean)v[i++];
      optimizeTnt = (Boolean)v[i++];
      optimizeXpOrbs = (Boolean)v[i++];
      optimizeFallingBlocks = (Boolean)v[i++];
      optimizeFireworks = (Boolean)v[i++];
      optimizeItemFrames = (Boolean)v[i++];
      optimizeShadows = (Boolean)v[i++];
      optimizePersistentChunks = (Boolean)v[i++];
      cullHiddenMobs = (Boolean)v[i++];
      entityDistance = (Integer)v[i++];
      blockEntityDistance = (Integer)v[i++];
      hideBlockParticles = (Boolean)v[i++];
      hideExplosionParticles = (Boolean)v[i++];
      hideWeather = (Boolean)v[i++];
      unfocusedFps = (Integer)v[i++];
      afkFps = (Integer)v[i++];
      particleCapPerTick = (Integer)v[i++];
      particleDistance = (Integer)v[i++];
      nameTagDistance = (Integer)v[i++];
      hideClouds = (Boolean)v[i++];
      freezeTextureAnimations = (Boolean)v[i++];
      cleanOnLeave = (Boolean)v[i++];
      renderDistanceCap = (Integer)v[i++];
      cullHiddenEntities = (Boolean)v[i++];
      cullHiddenBlockEntities = (Boolean)v[i++];
      adaptiveTargetFps = (Integer)v[i++];
      adaptiveScale = 1.0F;
      com.voidcyan.client.module.HudFrameCache.invalidate();
      clearCache();
   }

   /** Unoptimized: every Optimize setting off, so the game draws everything the plain way. */
   public static void allOff() {
      optimizeItems = optimizeChests = optimizeSigns = optimizePlayers = false;
      glassBlocksView = optimizeSoundSpam = optimizePistons = optimizeChestLids = false;
      optimizeTnt = optimizeXpOrbs = optimizeFallingBlocks = optimizeFireworks = false;
      optimizeItemFrames = optimizeShadows = optimizePersistentChunks = cullHiddenMobs = false;
      hideBlockParticles = hideExplosionParticles = hideWeather = false;
      hideClouds = freezeTextureAnimations = cleanOnLeave = false;
      hudFpsLimit = unfocusedFps = afkFps = 0;
      entityDistance = blockEntityDistance = particleCapPerTick = 0;
      particleDistance = nameTagDistance = 0;
      renderDistanceCap = adaptiveTargetFps = 0;
      cullHiddenEntities = cullHiddenBlockEntities = false;
      adaptiveScale = 1.0F;
      signTextDistance = 48;
      com.voidcyan.client.module.HudFrameCache.invalidate();
      clearCache();
   }

   /**
    * Optimized: the recommended set, on top of whatever is already on. Nothing that hides players, TNT, fireworks or
    * falling blocks, and your FPS caps, Glass Blocks View and kept chunks stay as they are.
    */
   public static void applyOptimized() {
      // Entities
      cullHiddenMobs = cullHiddenEntities = optimizeItems = optimizeShadows = optimizeItemFrames = optimizeXpOrbs = true;
      entityDistance = 64;
      nameTagDistance = 32;
      // Blocks
      optimizeChests = optimizeChestLids = optimizePistons = optimizeSigns = cullHiddenBlockEntities = true;
      signTextDistance = 16;
      blockEntityDistance = 32;
      // Particles & sky
      particleCapPerTick = 200;
      particleDistance = 32;
      hideBlockParticles = hideExplosionParticles = hideWeather = hideClouds = true;
      // The rest
      hudFpsLimit = 60;
      optimizeSoundSpam = cleanOnLeave = true;
      com.voidcyan.client.module.HudFrameCache.invalidate();
      clearCache();
   }

   /**
    * Max FPS: the Optimized set with tighter distances, plus a view distance cap and frozen texture animations.
    * Trades how far you can see for frame rate; players, TNT, fireworks and falling blocks still always draw.
    */
   public static void applyMaxFps() {
      applyOptimized();
      renderDistanceCap = renderDistanceCap > 0 ? Math.min(renderDistanceCap, 8) : 8;
      entityDistance = 48;
      blockEntityDistance = 24;
      nameTagDistance = 24;
      particleCapPerTick = 80;
      particleDistance = 16;
      freezeTextureAnimations = true;
      if (adaptiveTargetFps <= 0) adaptiveTargetFps = 120;
   }

   /** Every client tick. */
   public static void tick() {
      particlesThisTick = 0;
      tickAdaptive();
   }

   /** True when another particle may spawn this tick (counts it). */
   public static boolean allowParticle() {
      int cap = effectiveParticleCap();
      if (cap <= 0) return true;
      return particlesThisTick++ < cap;
   }

   /** Particle spawn position within the particle distance? */
   public static boolean particleInRange(double x, double y, double z) {
      int dist = effectiveParticleDistance();
      if (dist <= 0) return true;
      Vec3d cam = cameraPos();
      return cam == null || cam.squaredDistanceTo(x, y, z) <= (double)dist * dist;
   }

   public static boolean isAfk() {
      return System.currentTimeMillis() - lastInputAt > AFK_AFTER_MS;
   }

   /** Used / max heap in MB. */
   public static long[] memory() {
      Runtime rt = Runtime.getRuntime();
      long used = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
      return new long[]{used, rt.maxMemory() / (1024L * 1024L)};
   }

   /** Runs the garbage collector; returns how many MB were freed. */
   public static long freeMemory() {
      long before = memory()[0];
      clearCache();
      System.gc();
      return Math.max(0L, before - memory()[0]);
   }

   /** Leaving a world: drop caches and free memory in the background. */
   public static void onLeaveWorld() {
      clearCache();
      if (!cleanOnLeave) return;
      Thread t = new Thread(System::gc, "voidcyan-clean");
      t.setDaemon(true);
      t.start();
   }

   /** Block entity render distance check (vanilla says yes/no; this can only shorten it). */
   public static boolean blockEntityInRange(net.minecraft.block.entity.BlockEntity be, Vec3d cam) {
      int dist = effectiveBlockEntityDistance();
      if (dist <= 0 || be == null || cam == null) return true;
      return Vec3d.ofCenter(be.getPos()).squaredDistanceTo(cam) <= (double)dist * dist;
   }

   /**
    * Sound Spam: a source (the same sound from roughly the same spot, e.g. one mob in a farm) may play
    * {@link #SOUNDS_PER_SOURCE} times per 10 seconds; anything beyond that is dropped until the window frees up.
    */
   public static boolean muteSound(net.minecraft.client.sound.SoundInstance s) {
      if (!optimizeSoundSpam || s == null) return false;
      net.minecraft.sound.SoundCategory cat = s.getCategory();
      if (cat == net.minecraft.sound.SoundCategory.MUSIC || cat == net.minecraft.sound.SoundCategory.RECORDS
         || cat == net.minecraft.sound.SoundCategory.MASTER || cat == net.minecraft.sound.SoundCategory.VOICE || s.isRelative()) return false;
      String key = s.getId() + "@" + (int)Math.floor(s.getX() / 2.0) + "," + (int)Math.floor(s.getY() / 2.0) + "," + (int)Math.floor(s.getZ() / 2.0);
      long now = System.currentTimeMillis();
      java.util.ArrayDeque<Long> times = SOUND_SOURCES.computeIfAbsent(key, k -> new java.util.ArrayDeque<>());
      while (!times.isEmpty() && now - times.peekFirst() > SOUND_WINDOW_MS) times.pollFirst();
      if (SOUND_SOURCES.size() > 1024) SOUND_SOURCES.values().removeIf(q -> q.isEmpty() || now - q.peekLast() > SOUND_WINDOW_MS);
      if (times.size() >= SOUNDS_PER_SOURCE) return true;
      times.addLast(now);
      return false;
   }

   private static final java.util.Map<Long, Boolean> OCCLUSION_CACHE = new java.util.HashMap<>();
   private static long lastCacheClear = 0L;

   public static void clearCache() {
      OCCLUSION_CACHE.clear();
   }

   private static void tickCache() {
      long now = System.currentTimeMillis();
      if (now - lastCacheClear > 100L) {
         lastCacheClear = now;
         OCCLUSION_CACHE.clear();
      }
   }

   /** Where the view actually is (third person / freelook move it away from the player's eyes). */
   private static Vec3d cameraPos() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client == null || client.gameRenderer == null || client.gameRenderer.getCamera() == null) return null;
      return client.gameRenderer.getCamera().getCameraPos();
   }

   /** Blocks that hide things: full opaque cubes, plus glass when "Glass Blocks View" is on. */
   private static boolean occludes(BlockState state) {
      if (state.isOpaqueFullCube()) return true;
      if (!glassBlocksView || state.isAir()) return false;
      return net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).getPath().contains("glass");
   }

   /** Exact voxel walk from the camera to the point; true when no occluding block is in the way. */
   private static boolean clearLine(ClientWorld world, Vec3d from, Vec3d to) {
      Boolean blocked = BlockView.raycast(from, to, world, (w, pos) -> occludes(w.getBlockState(pos)) ? Boolean.TRUE : null, w -> Boolean.FALSE);
      return !blocked;
   }

   /**
    * Visible if ANY of the sample points can be seen. Being generous here is the point: hiding something
    * you can actually see is far worse than drawing something you can't.
    */
   private static boolean anyVisible(long cacheKey, Vec3d... points) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client == null ? null : client.world;
      Vec3d cam = cameraPos();
      if (world == null || cam == null) return true;
      tickCache();
      Boolean cached = OCCLUSION_CACHE.get(cacheKey);
      if (cached != null) return cached;
      boolean visible = false;
      for (Vec3d p : points) {
         // Very close things are always drawn
         if (p.squaredDistanceTo(cam) < 9.0 || clearLine(world, cam, p)) {
            visible = true;
            break;
         }
      }
      OCCLUSION_CACHE.put(cacheKey, visible);
      return visible;
   }

   /** Center plus the corners of a box shrunk a little (so corner points aren't inside neighbouring blocks). */
   private static Vec3d[] boxPoints(double x0, double y0, double z0, double x1, double y1, double z1) {
      double i = 0.06;
      x0 += i; y0 += i; z0 += i; x1 -= i; y1 -= i; z1 -= i;
      return new Vec3d[]{
         new Vec3d((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), new Vec3d((x0 + x1) / 2, y1, (z0 + z1) / 2),
         new Vec3d(x0, y0, z0), new Vec3d(x1, y0, z0), new Vec3d(x0, y0, z1), new Vec3d(x1, y0, z1),
         new Vec3d(x0, y1, z0), new Vec3d(x1, y1, z0), new Vec3d(x0, y1, z1), new Vec3d(x1, y1, z1)
      };
   }

   private static long key(double x, double y, double z, int type) {
      return BlockPos.asLong((int)Math.floor(x * 2), (int)Math.floor(y * 2), (int)Math.floor(z * 2)) * 31L + type;
   }

   /** True when the given block position can be seen from the camera. */
   public static boolean isBlockVisible(BlockPos pos) {
      return anyVisible(key(pos.getX(), pos.getY(), pos.getZ(), 1), boxPoints(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1));
   }

   /** Items: visible unless occluded. */
   public static boolean shouldRenderItem(double x, double y, double z) {
      if (!optimizeItems) return true;
      return anyVisible(key(x, y, z, 2), boxPoints(x - 0.25, y, z - 0.25, x + 0.25, y + 0.5, z + 0.25));
   }

   /** Chest-type check usable from a render state (no block entity needed). */
   public static boolean shouldRenderChestAt(BlockPos pos) {
      if (!optimizeChests) return true;
      return isBlockVisible(pos);
   }

   /** Players: hidden only when every corner of their body is behind blocks. */
   public static boolean shouldRenderPlayer(double x, double y, double z) {
      if (!optimizePlayers) return true;
      return anyVisible(key(x, y, z, 3), boxPoints(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3));
   }

   /** Sign text: only rendered within the configured distance (1-128 blocks). */
   public static boolean shouldRenderSignText(BlockPos pos) {
      if (!optimizeSigns || pos == null) return true;
      if (signTextDistance >= 128) return true;
      Vec3d camPos = cameraPos();
      if (camPos == null) return true;
      double dx = pos.getX() + 0.5 - camPos.x;
      double dy = pos.getY() + 0.5 - camPos.y;
      double dz = pos.getZ() + 0.5 - camPos.z;
      if (dx * dx + dy * dy + dz * dz > (double)signTextDistance * (double)signTextDistance) return false;
      return isBlockVisible(pos);
   }
}
