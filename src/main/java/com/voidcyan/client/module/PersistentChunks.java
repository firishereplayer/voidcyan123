package com.voidcyan.client.module;

import com.voidcyan.client.OptimizeManager;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Don't Unload My Chunks: chunks the server unloads stay loaded (within your render distance), and every chunk the
 * client drops is saved per server and dimension. When you come back, chunks the server hasn't sent are loaded from
 * that cache. Chunks are stored as vanilla chunk packets, so loading one goes through the normal chunk-loading code
 * (blocks, light and block entities).
 */
public final class PersistentChunks {
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "voidcyan-chunk-cache");
      t.setDaemon(true);
      return t;
   });
   /** Saved chunk positions (ChunkPos.toLong) for the current server + dimension. */
   private static final Set<Long> saved = ConcurrentHashMap.newKeySet();
   /** Chunks being read from disk right now. */
   private static final Set<Long> loading = ConcurrentHashMap.newKeySet();
   private static File folder;
   private static ClientWorld indexedWorld;
   private static int lastServerDistance = -1;
   private static int lastClientDistance = -1;
   private static int tickCounter;

   private PersistentChunks() {
   }

   public static boolean on() {
      return OptimizeManager.optimizePersistentChunks;
   }

   public static void init() {
      ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
         if (on()) save(world, chunk);
      });
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
         if (on() && client.world != null) saveAllLoaded(client);
         indexedWorld = null;
         saved.clear();
         lastServerDistance = -1;
      });
      ClientTickEvents.END_CLIENT_TICK.register(PersistentChunks::tick);
   }

   /** Remembers the server's view distance so the chunk area can be rebuilt when the option or render distance changes. */
   public static int widenLoadDistance(int serverDistance) {
      MinecraftClient mc = MinecraftClient.getInstance();
      int client = mc.options.getViewDistance().getValue();
      if (serverDistance != client || lastServerDistance < 0) lastServerDistance = serverDistance;
      if (!on()) return serverDistance;
      return Math.max(serverDistance, client);
   }

   /** Called when the option is switched in the Optimize card. */
   public static void onToggle() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null && lastServerDistance > 0) mc.world.getChunkManager().updateLoadDistance(lastServerDistance);
   }

   private static String safe(String s) {
      return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
   }

   private static File folderFor(MinecraftClient mc, ClientWorld world) {
      String server;
      ServerInfo info = mc.getCurrentServerEntry();
      if (info != null && info.address != null) server = info.address;
      else if (mc.getServer() != null) server = "sp-" + mc.getServer().getSaveProperties().getLevelName();
      else server = "unknown";
      return new File(mc.runDirectory, "voidcyan/chunks/" + safe(server) + "/" + safe(world.getRegistryKey().getValue().toString()));
   }

   /** Points the cache at the current server + dimension and lists what is saved there. */
   private static void index(MinecraftClient mc, ClientWorld world) {
      if (world == indexedWorld) return;
      indexedWorld = world;
      folder = folderFor(mc, world);
      saved.clear();
      loading.clear();
      File dir = folder;
      IO.execute(() -> {
         File[] files = dir.listFiles((d, name) -> name.endsWith(".bin"));
         if (files == null) return;
         for (File f : files) {
            String[] p = f.getName().replace(".bin", "").split("\\.");
            try {
               saved.add(ChunkPos.toLong(Integer.parseInt(p[0]), Integer.parseInt(p[1])));
            } catch (Exception ignored) {
            }
         }
      });
   }

   /** Serializes a loaded chunk as a vanilla chunk packet and writes it in the background. */
   public static void save(ClientWorld world, WorldChunk chunk) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (world == null || chunk == null || chunk.isEmpty()) return;
      index(mc, world);
      byte[] raw;
      try {
         ChunkDataS2CPacket packet = new ChunkDataS2CPacket(chunk, world.getLightingProvider(), null, null);
         RegistryByteBuf buf = new RegistryByteBuf(Unpooled.buffer(), world.getRegistryManager());
         ChunkDataS2CPacket.CODEC.encode(buf, packet);
         raw = new byte[buf.readableBytes()];
         buf.readBytes(raw);
         buf.release();
      } catch (Throwable t) {
         return;
      }
      ChunkPos pos = chunk.getPos();
      File file = new File(folder, pos.x + "." + pos.z + ".bin");
      saved.add(pos.toLong());
      IO.execute(() -> {
         try {
            file.getParentFile().mkdirs();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(raw.length / 3 + 64);
            try (GZIPOutputStream gz = new GZIPOutputStream(bytes)) {
               gz.write(raw);
            }
            File tmp = new File(file.getPath() + ".tmp");
            Files.write(tmp.toPath(), bytes.toByteArray());
            Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception ignored) {
         }
      });
   }

   private static void saveAllLoaded(MinecraftClient mc) {
      ClientWorld world = mc.world;
      if (world == null || mc.player == null) return;
      ChunkPos center = mc.player.getChunkPos();
      int r = mc.options.getViewDistance().getValue() + 3;
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            WorldChunk chunk = world.getChunkManager().getWorldChunk(center.x + dx, center.z + dz);
            if (chunk != null) save(world, chunk);
         }
      }
   }

   /** Every few ticks: load saved chunks inside your render distance that the server hasn't sent (a few at a time). */
   private static void tick(MinecraftClient mc) {
      if (!on() || mc.world == null || mc.player == null || mc.getNetworkHandler() == null) return;
      int clientDistance = mc.options.getViewDistance().getValue();
      if (clientDistance != lastClientDistance) {
         // Render distance changed in game: resize the chunk area to match
         lastClientDistance = clientDistance;
         onToggle();
      }
      if (++tickCounter % 4 != 0) return;
      ClientWorld world = mc.world;
      index(mc, world);
      if (saved.isEmpty() || loading.size() >= 6) return;
      ChunkPos center = mc.player.getChunkPos();
      int r = mc.options.getViewDistance().getValue();
      int started = 0;
      // Closest rings first
      for (int ring = 0; ring <= r && started < 4; ring++) {
         for (int dx = -ring; dx <= ring && started < 4; dx++) {
            for (int dz = -ring; dz <= ring && started < 4; dz++) {
               if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
               int cx = center.x + dx, cz = center.z + dz;
               long key = ChunkPos.toLong(cx, cz);
               if (!saved.contains(key) || loading.contains(key) || world.getChunkManager().isChunkLoaded(cx, cz)) continue;
               loading.add(key);
               started++;
               load(mc, world, cx, cz, key);
            }
         }
      }
   }

   private static void load(MinecraftClient mc, ClientWorld world, int cx, int cz, long key) {
      File file = new File(folder, cx + "." + cz + ".bin");
      IO.execute(() -> {
         ChunkDataS2CPacket packet = null;
         try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(Files.readAllBytes(file.toPath())))) {
            ByteBuf data = Unpooled.wrappedBuffer(in.readAllBytes());
            packet = ChunkDataS2CPacket.CODEC.decode(new RegistryByteBuf(data, world.getRegistryManager()));
         } catch (Exception e) {
            saved.remove(key);
         }
         ChunkDataS2CPacket ready = packet;
         mc.execute(() -> {
            loading.remove(key);
            if (ready == null || mc.world != world || mc.getNetworkHandler() == null || world.getChunkManager().isChunkLoaded(cx, cz)) return;
            try {
               mc.getNetworkHandler().onChunkData(ready);
            } catch (Exception ignored) {
            }
         });
      });
   }
}
