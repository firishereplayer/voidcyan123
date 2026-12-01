package com.voidcyan.client.module;

import com.voidcyan.client.screen.StyleFields;
import com.voidcyan.client.util.WaypointManager;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * World map: every chunk you load is drawn into the map (one pixel per block, colored like the minimap) and saved
 * under config/voidcyan/worldmap/(server address)/(dimension)/ as 512x512 PNG regions of 32x32 chunks, so it's still
 * there after you leave or restart. Open it with the World Map key (M by default).
 */
public final class WorldMap {
   private WorldMap() {
   }

   // ---- options (saved with the config, prefix "wm.") ----
   public static boolean record = true;
   public static int key = GLFW.GLFW_KEY_M;

   /** Blocks per region side (32 chunks). */
   public static final int RS = 512;
   /**
    * Saving a region encodes a PNG, too slow for the game thread (leaving a server saved them all at once and could
    * freeze the game for seconds): the game thread only copies the image, this thread encodes and writes it.
    */
   private static final java.util.concurrent.ExecutorService IO = java.util.concurrent.Executors.newSingleThreadExecutor(t -> {
      Thread th = new Thread(t, "voidcyan-worldmap-io");
      th.setDaemon(true);
      th.setPriority(Thread.MIN_PRIORITY);
      return th;
   });
   /** Region files still being written, so reading one waits for its newest version. */
   private static final Map<File, java.util.concurrent.Future<?>> WRITING = new java.util.concurrent.ConcurrentHashMap<>();
   /** Regions kept in memory at once (1 MB each); the least recently used are saved and dropped past this. */
   private static final int MAX_LOADED = 64;

   /** One region: its image, and the GPU texture made from it once it's drawn. */
   public static final class Region {
      final int rx, rz;
      NativeImage img;
      NativeImageBackedTexture tex;
      Identifier id;
      boolean dirty, stale;

      Region(int rx, int rz, NativeImage img) {
         this.rx = rx;
         this.rz = rz;
         this.img = img;
      }
   }

   private static final LinkedHashMap<Long, Region> REGIONS = new LinkedHashMap<>(16, 0.75F, true);
   /** Regions with no file yet (checked once). */
   private static final Set<Long> MISSING = new HashSet<>();
   private static final ArrayDeque<Long> QUEUE = new ArrayDeque<>();
   private static final Set<Long> QUEUED = new HashSet<>();
   private static String current = "";
   private static String label = "";
   private static File dir;
   private static long lastSave, lastNear;
   private static boolean keyWasDown;
   private static int texSeq;

   public static void init() {
      ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> enqueue(chunk.getPos().x, chunk.getPos().z));
      ClientTickEvents.END_CLIENT_TICK.register(WorldMap::tick);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(WorldMap::unloadAll));
      ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
         saveAll();
         // Let the last saves finish before the game closes
         IO.shutdown();
         try {
            IO.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
         } catch (InterruptedException ignored) {
         }
      });
   }

   private static long pack(int a, int b) {
      return (long)a << 32 | b & 0xFFFFFFFFL;
   }

   private static void enqueue(int cx, int cz) {
      long k = pack(cx, cz);
      if (QUEUED.add(k)) QUEUE.add(k);
   }

   /** "Server · Dimension" of the map being recorded. */
   public static String label() {
      return label;
   }

   private static String dimFolder(ClientWorld w) {
      return w.getRegistryKey().getValue().toString().replace(':', '_').replaceAll("[^a-z0-9_.-]", "_");
   }

   private static void tick(MinecraftClient mc) {
      if (mc.world == null || mc.player == null) return;
      // The World Map key opens the map
      boolean down = key > 0 && GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
      if (down && !keyWasDown && mc.currentScreen == null) mc.setScreen(new com.voidcyan.client.screen.WorldMapScreen());
      keyWasDown = down;

      String here = WaypointManager.resolveServerId(mc) + "|" + mc.world.getRegistryKey().getValue();
      if (!here.equals(current)) {
         // Another server or dimension: put the old map away and start on this one with what's loaded already
         unloadAll();
         current = here;
         label = WaypointManager.getCurrentServerLabel(mc) + " · " + WaypointManager.dimensionLabel(mc.world.getRegistryKey().getValue().getPath());
         dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("voidcyan/worldmap")
            .resolve(WaypointManager.resolveServerId(mc).replace('/', '_')).resolve(dimFolder(mc.world)).toFile();
         int pcx = mc.player.getChunkPos().x, pcz = mc.player.getChunkPos().z, vd = mc.options.getClampedViewDistance() + 1;
         for (int dz = -vd; dz <= vd; dz++) {
            for (int dx = -vd; dx <= vd; dx++) enqueue(pcx + dx, pcz + dz);
         }
      }

      if (!record) return;
      long now = System.currentTimeMillis();
      // Blocks change: redraw the chunks right around you every couple of seconds
      if (now - lastNear > 2000L) {
         lastNear = now;
         int pcx = mc.player.getChunkPos().x, pcz = mc.player.getChunkPos().z;
         for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) enqueue(pcx + dx, pcz + dz);
         }
      }

      // At most about a millisecond of scanning a tick, so a burst of new chunks never makes a stutter
      long budgetEnd = System.nanoTime() + 1_000_000L;
      for (int n = 0; n < 8 && !QUEUE.isEmpty(); n++) {
         long k = QUEUE.poll();
         QUEUED.remove(k);
         scan(mc.world, (int)(k >> 32), (int)k, mc);
         if (System.nanoTime() > budgetEnd) break;
      }

      if (now - lastSave > 30_000L) {
         lastSave = now;
         saveAll();
      }
   }

   /** Draws one loaded chunk into its region. */
   private static void scan(ClientWorld w, int cx, int cz, MinecraftClient mc) {
      if (!w.getChunkManager().isChunkLoaded(cx, cz)) return;
      Region r = region(cx >> 5, cz >> 5, true);
      if (r == null) return;
      // Under a ceiling (the Nether) the map shows the first floor below the bedrock roof
      boolean ceiling = w.getDimension().hasCeiling();
      int from = ceiling ? Math.min(w.getTopYInclusive() - 8, 118) : 0;
      int ox = (cx & 31) * 16, oz = (cz & 31) * 16;
      boolean changed = false;
      for (int z = 0; z < 16; z++) {
         for (int x = 0; x < 16; x++) {
            int c = Minimap.color(w, cx * 16 + x, cz * 16 + z, from, ceiling, 110, false);
            if (c == 0) continue;
            if (r.img.getColorArgb(ox + x, oz + z) != c) {
               r.img.setColorArgb(ox + x, oz + z, c);
               changed = true;
            }
         }
      }

      if (changed) {
         r.dirty = true;
         r.stale = true;
      }
   }

   // ---------------- regions ----------------

   private static File file(int rx, int rz) {
      return new File(dir, "r." + rx + "." + rz + ".png");
   }

   /** The region (loaded from its file the first time); with create, an empty one when it has no file yet. */
   public static Region region(int rx, int rz, boolean create) {
      if (dir == null) return null;
      long k = pack(rx, rz);
      Region r = REGIONS.get(k);
      if (r != null) return r;
      if (!create && MISSING.contains(k)) return null;
      NativeImage img = null;
      File f = file(rx, rz);
      var writing = WRITING.get(f);
      if (writing != null) {
         try {
            writing.get();
         } catch (Exception ignored) {
         }
      }
      if (f.exists()) {
         try (FileInputStream in = new FileInputStream(f)) {
            img = NativeImage.read(in);
            if (img.getWidth() != RS || img.getHeight() != RS) {
               img.close();
               img = null;
            }
         } catch (Exception e) {
            System.err.println("[VoidCyan] Couldn't read world map region " + f + ": " + e);
         }
      }

      if (img == null) {
         if (!create) {
            MISSING.add(k);
            return null;
         }
         img = new NativeImage(RS, RS, true);
         img.fillRect(0, 0, RS, RS, 0);
      }

      MISSING.remove(k);
      r = new Region(rx, rz, img);
      REGIONS.put(k, r);
      evict();
      return r;
   }

   /** Texture of a region for drawing (made the first time, refreshed when the region changed). */
   public static Identifier texture(Region r) {
      if (r.tex == null) {
         r.tex = new NativeImageBackedTexture(() -> "voidcyan_worldmap", r.img);
         r.id = Identifier.of("voidcyan", "worldmap/" + texSeq++);
         MinecraftClient.getInstance().getTextureManager().registerTexture(r.id, r.tex);
         r.stale = false;
      } else if (r.stale) {
         r.tex.upload();
         r.stale = false;
      }
      return r.id;
   }

   /** True when a region's file exists or it's in memory (so the screen knows what's worth loading). */
   public static boolean known(int rx, int rz) {
      long k = pack(rx, rz);
      if (REGIONS.containsKey(k)) return true;
      if (MISSING.contains(k) || dir == null) return false;
      if (file(rx, rz).exists()) return true;
      MISSING.add(k);
      return false;
   }

   public static boolean loaded(int rx, int rz) {
      return REGIONS.containsKey(pack(rx, rz));
   }

   private static void evict() {
      while (REGIONS.size() > MAX_LOADED) {
         Iterator<Map.Entry<Long, Region>> it = REGIONS.entrySet().iterator();
         Region r = it.next().getValue();
         it.remove();
         save(r);
         free(r);
      }
   }

   private static void save(Region r) {
      if (!r.dirty || dir == null) return;
      NativeImage copy = new NativeImage(RS, RS, true);
      copy.copyFrom(r.img);
      r.dirty = false;
      File folder = dir, f = file(r.rx, r.rz);
      Runnable write = () -> {
         try {
            folder.mkdirs();
            // Written next to it, then swapped in, so a file is never half-written
            File tmp = new File(f.getPath() + ".tmp");
            copy.writeTo(tmp);
            java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception e) {
            System.err.println("[VoidCyan] Couldn't save world map region: " + e);
         } finally {
            copy.close();
         }
      };
      if (IO.isShutdown()) {
         write.run();
         return;
      }
      WRITING.put(f, IO.submit(() -> {
         write.run();
         WRITING.remove(f);
      }));
   }

   private static void free(Region r) {
      // The texture owns the image once it exists
      if (r.tex != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(r.id);
      else r.img.close();
   }

   public static void saveAll() {
      for (Region r : REGIONS.values()) save(r);
   }

   private static void unloadAll() {
      saveAll();
      for (Region r : REGIONS.values()) free(r);
      REGIONS.clear();
      MISSING.clear();
      QUEUE.clear();
      QUEUED.clear();
      current = "";
   }

   /** Forgets the map of this server and dimension (files too). */
   public static void clearHere() {
      File d = dir;
      unloadAll();
      if (d != null) {
         File[] files = d.listFiles((f, n) -> n.startsWith("r.") && n.endsWith(".png"));
         if (files != null) for (File f : files) f.delete();
      }
      // The next tick starts this map over from the chunks loaded right now
   }

   // ---------------- config ----------------

   public static void load(Properties p) {
      StyleFields.load(WorldMap.class, "wm.", p);
      key = MathHelper.clamp(key, -1, GLFW.GLFW_KEY_LAST);
   }

   public static void save(Properties p) {
      StyleFields.save(WorldMap.class, "wm.", p);
   }
}
