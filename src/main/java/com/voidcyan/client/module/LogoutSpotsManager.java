package com.voidcyan.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.social.FriendManager;
import com.voidcyan.client.util.WaypointManager;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Matrix4f;

/**
 * Logout Spots: where players were standing when they left.
 *
 * Detection, most to least reliable:
 * 1. The server removes the player from the player list (that only happens on a real disconnect). Their position
 *    comes from the loaded entity, or from the last time we saw them (a few seconds of history is kept).
 * 2. A "<name> left the game" style chat message, using the last position we saw them at.
 * 3. "Detect Disappears": a player vanished close to you without leaving the list. Only used on servers that
 *    hide players from the list, after a short wait so walking out of range / teleporting / dying don't count.
 *
 * Spots are kept per server and dimension, removed when the player logs back in (optional) and expire after a while.
 */
public class LogoutSpotsManager {
   public static final List<LogoutSpotsManager.LogoutSpot> spots = new CopyOnWriteArrayList<>();
   private static final int MAX_SPOTS = 150;
   private static final long HISTORY_MS = 6000L;
   private static final Pattern LEAVE_MSG = Pattern.compile("^\\W*([A-Za-z0-9_]{2,16})\\W* (?:left the game|has left|left the server|disconnected|logged out|quit)", Pattern.CASE_INSENSITIVE);
   private static File saveFile;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   /** Last seen state of every loaded player, a few seconds back. */
   private static final Map<UUID, Seen> seen = new HashMap<>();
   /** Skins for the HUD label (memory only). */
   private static final Map<UUID, SkinTextures> skins = new HashMap<>();
   /** Players that unloaded near us; checked again a moment later. */
   private static final Map<UUID, Long> vanished = new HashMap<>();
   private static int tickCounter = 0;
   private static net.minecraft.client.world.ClientWorld lastWorld;

   private record Seen(String name, Vec3d pos, float yaw, float health, int armor, String held, String dim, long time) {}

   public static void init() {
      MinecraftClient client = MinecraftClient.getInstance();
      saveFile = new File(client.runDirectory, "voidcyan_logout_spots.json");
      loadSpots();
      ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
         if (!VoidCyanClient.isLogoutSpotsEnabled || !VoidCyanClient.logoutSpotsDetectDisappears) return;
         if (entity instanceof PlayerEntity p && client.player != null && p != client.player && p.getHealth() > 0.0F) {
            // Only count it if they were well inside our view distance (not just walking out of range)
            double range = client.options.getClampedViewDistance() * 16.0 - 24.0;
            if (p.distanceTo(client.player) < Math.min(range, 96.0)) vanished.put(p.getUuid(), System.currentTimeMillis());
         }
      });
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (overlay || !VoidCyanClient.isLogoutSpotsEnabled || !VoidCyanClient.logoutSpotsLeaveMessages) return;
         Matcher m = LEAVE_MSG.matcher(message.getString().trim());
         if (!m.find()) return;
         String name = m.group(1);
         long now = System.currentTimeMillis();
         for (Map.Entry<UUID, Seen> e : seen.entrySet()) {
            if (e.getValue().name.equalsIgnoreCase(name) && now - e.getValue().time < 10000L) {
               record(e.getKey(), e.getValue(), "Leave message");
               return;
            }
         }
      });
   }

   // ---- Detection ------------------------------------------------------------------

   public static void tick() {
      if (!VoidCyanClient.isLogoutSpotsEnabled) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return;
      // New world (dimension change / other server): everyone unloaded at once, none of that is a logout
      if (mc.world != lastWorld) {
         lastWorld = mc.world;
         vanished.clear();
         seen.clear();
      }
      long now = System.currentTimeMillis();
      String dim = dim(mc);
      ClientPlayNetworkHandler net = mc.getNetworkHandler();

      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p == mc.player) continue;
         String held = p.getMainHandStack().isEmpty() ? "" : Registries.ITEM.getId(p.getMainHandStack().getItem()).toString();
         seen.put(p.getUuid(), new Seen(p.getName().getString(), p.getEntityPos(), p.getYaw(), p.getHealth() + p.getAbsorptionAmount(), p.getArmor(), held, dim, now));
         if (net != null && !skins.containsKey(p.getUuid())) {
            PlayerListEntry entry = net.getPlayerListEntry(p.getUuid());
            if (entry != null) skins.put(p.getUuid(), entry.getSkinTextures());
         }
      }
      seen.values().removeIf(s -> now - s.time > HISTORY_MS);
      // Skins are only needed for players that have a spot; keep the cache small
      if (skins.size() > 300) {
         java.util.Set<String> keepIds = new java.util.HashSet<>();
         for (LogoutSpot sp : spots) if (sp.uuid != null) keepIds.add(sp.uuid);
         skins.keySet().removeIf(id -> !keepIds.contains(id.toString()));
      }

      // Disappeared near us: if they're still not loaded after 1.5s and the server doesn't list them, call it a logout
      for (Iterator<Map.Entry<UUID, Long>> it = vanished.entrySet().iterator(); it.hasNext(); ) {
         Map.Entry<UUID, Long> e = it.next();
         if (now - e.getValue() < 1500L) continue;
         it.remove();
         UUID id = e.getKey();
         boolean back = mc.world.getPlayerByUuid(id) != null;
         boolean listed = net != null && net.getPlayerListEntry(id) != null;
         Seen s = seen.get(id);
         // Listed players that vanished teleported / went vanish; real logouts are caught by the list removal
         if (!back && !listed && s != null && dim.equals(s.dim)) record(id, s, "Disappeared");
      }

      if (++tickCounter % 20 == 0) {
         // Rejoins and expiry
         String server = server(mc);
         long expire = VoidCyanClient.logoutSpotsExpireMinutes * 60_000L;
         boolean changed = false;
         for (LogoutSpot spot : spots) {
            if (expire > 0 && now - spot.timestamp > expire) {
               spots.remove(spot);
               changed = true;
               continue;
            }
            if (spot.uuid == null || !server.equals(spot.server) || now - spot.timestamp < 3000L || net == null) continue;
            if (net.getPlayerListEntry(UUID.fromString(spot.uuid)) != null || mc.world.getPlayerByUuid(UUID.fromString(spot.uuid)) != null) {
               if (VoidCyanClient.logoutSpotsRemoveOnRejoin) {
                  spots.remove(spot);
                  changed = true;
               }
               if (!spot.rejoined) {
                  spot.rejoined = true;
                  changed = true;
                  chat(Text.literal("[Logout] ").formatted(Formatting.GREEN)
                     .append(Text.literal(spot.playerName).formatted(Formatting.WHITE))
                     .append(Text.literal(" logged back in after " + ago(now - spot.timestamp)).formatted(Formatting.GRAY)));
               }
            }
         }
         if (changed) saveSpots();
      }
   }

   /** Called when the server removes players from the player list (a real disconnect). */
   public static void onPlayersRemoved(List<UUID> ids) {
      if (!VoidCyanClient.isLogoutSpotsEnabled) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return;
      long now = System.currentTimeMillis();
      for (UUID id : ids) {
         if (id.equals(mc.player.getUuid())) continue;
         PlayerEntity p = mc.world.getPlayerByUuid(id);
         Seen s;
         if (p != null) {
            String held = p.getMainHandStack().isEmpty() ? "" : Registries.ITEM.getId(p.getMainHandStack().getItem()).toString();
            s = new Seen(p.getName().getString(), p.getEntityPos(), p.getYaw(), p.getHealth() + p.getAbsorptionAmount(), p.getArmor(), held, dim(mc), now);
         } else {
            // Not loaded right now, but we saw them a moment ago (e.g. they unloaded just before the list update)
            s = seen.get(id);
            if (s == null || now - s.time > 3000L) continue;
         }
         vanished.remove(id);
         record(id, s, "Logout");
      }
   }

   /** Old hook kept for compatibility. */
   public static void recordLogout(PlayerEntity player) {
      onPlayersRemoved(List.of(player.getUuid()));
   }

   private static void record(UUID id, Seen s, String type) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (VoidCyanClient.logoutSpotsIgnoreFriends && isFriend(s.name)) return;
      long now = System.currentTimeMillis();
      String server = server(mc);
      // One spot per player per server: a newer logout replaces the old one
      for (LogoutSpot old : spots) {
         if (id.toString().equals(old.uuid) && server.equals(old.server)) {
            if (now - old.timestamp < 3000L) return;
            spots.remove(old);
         } else if (old.uuid == null && old.playerName.equalsIgnoreCase(s.name)) {
            spots.remove(old);
         }
      }

      LogoutSpot spot = new LogoutSpot(s.name, s.pos.x, s.pos.y, s.pos.z, now, type);
      spot.uuid = id.toString();
      spot.server = server;
      spot.dimension = s.dim;
      spot.health = s.health;
      spot.armor = s.armor;
      if (VoidCyanClient.logoutSpotsSaveRotation) spot.yaw = s.yaw;
      spot.hasYaw = VoidCyanClient.logoutSpotsSaveRotation;
      if (VoidCyanClient.logoutSpotsSaveHeldItem) spot.heldItem = s.held;
      spots.add(0, spot);
      while (spots.size() > MAX_SPOTS) spots.remove(spots.size() - 1);
      saveSpots();

      if (mc.player != null) {
         double dist = mc.player.getEntityPos().distanceTo(s.pos);
         Text msg = Text.literal("[Logout] ").formatted(Formatting.RED)
            .append(Text.literal(s.name).formatted(Formatting.WHITE))
            .append(Text.literal(type.equals("Logout") ? " logged out " : " " + type.toLowerCase() + " ").formatted(Formatting.GRAY))
            .append(Text.literal(WaypointRenderer.formatDistance(dist) + " away").formatted(Formatting.YELLOW))
            .append(Text.literal(String.format(" at %d %d %d", (int)Math.floor(s.pos.x), (int)Math.floor(s.pos.y), (int)Math.floor(s.pos.z))).formatted(Formatting.GRAY))
            .append(Text.literal(String.format("  ❤ %.0f", s.health)).formatted(Formatting.RED));
         if (!spot.heldItem.isEmpty()) {
            ItemStack held = WaypointManager.getIconStack(spot.heldItem);
            msg = msg.copy().append(Text.literal("  holding ").formatted(Formatting.GRAY)).append(held.getName().copy().formatted(Formatting.AQUA));
         }
         chat(msg);
         if (VoidCyanClient.logoutSpotsSound) {
            SoundEvent se = Registries.SOUND_EVENT.get(Identifier.of("minecraft", "block.note_block.pling"));
            if (se != null) mc.getSoundManager().play(PositionedSoundInstance.ui(se, 0.7F, 0.8F));
         }
      }

      if (VoidCyanClient.logoutSpotsCreateWaypoints) {
         WaypointManager.addWaypoint("Logout: " + s.name, (int)Math.floor(s.pos.x), (int)Math.floor(s.pos.y), (int)Math.floor(s.pos.z), s.dim, 0xFF5555);
      }
   }

   /** On the friends list (the old check asked "is this player online", which skipped nearly everyone). */
   private static boolean isFriend(String name) {
      for (String f : VoidCyanClient.friends) if (f.equalsIgnoreCase(name)) return true;
      for (String f : FriendManager.friends) if (f.equalsIgnoreCase(name)) return true;
      return false;
   }

   private static void chat(Text t) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) mc.player.sendMessage(t, false);
   }

   private static String dim(MinecraftClient mc) {
      return mc.world.getRegistryKey().getValue().getPath();
   }

   private static String server(MinecraftClient mc) {
      return WaypointManager.resolveServerId(mc);
   }

   public static String ago(long ms) {
      long s = ms / 1000L;
      if (s < 60) return s + "s";
      if (s < 3600) return s / 60 + "m";
      if (s < 86400) return s / 3600 + "h " + s % 3600 / 60 + "m";
      return s / 86400 + "d";
   }

   /** Spots for the current server and dimension (old spots without that info show everywhere). */
   private static boolean visible(LogoutSpot spot, String server, String dim) {
      return (spot.server == null || spot.server.equals(server)) && (spot.dimension == null || spot.dimension.equals(dim));
   }

   // ---- World rendering ------------------------------------------------------------

   public static void renderAll(WorldRenderContext ctx) {
      if (!VoidCyanClient.isLogoutSpotsEnabled || spots.isEmpty()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null) return;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (matrices == null || consumers == null) return;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      String server = server(mc), dim = dim(mc);
      long now = System.currentTimeMillis();
      boolean xray = VoidCyanClient.logoutSpotsThroughWalls;
      Matrix4f m = matrices.peek().getPositionMatrix();

      for (LogoutSpot spot : spots) {
         if (!visible(spot, server, dim)) continue;
         int rgb = color(spot);
         // Older spots fade a little
         float age = MathHelper.clamp((now - spot.timestamp) / 600_000.0F, 0.0F, 1.0F);
         float a = 1.0F - age * 0.5F;
         Box box = new Box(spot.x - 0.3, spot.y, spot.z - 0.3, spot.x + 0.3, spot.y + 1.8, spot.z + 0.3).offset(-cam.x, -cam.y, -cam.z);
         WaypointRenderer.fillBox(consumers.getBuffer(WaypointRenderer.quadLayer(xray)), m, box, (int)(48 * a) << 24 | rgb);
         VertexRendering.drawOutline(
            matrices, consumers.getBuffer(WaypointRenderer.lineLayer(xray)), VoxelShapes.cuboid(0, 0, 0, 0.6, 1.8, 0.6),
            box.minX, box.minY, box.minZ, (int)(255 * a) << 24 | rgb, 2.0F
         );
         // Head cube
         Box head = new Box(spot.x - 0.25, spot.y + 1.3, spot.z - 0.25, spot.x + 0.25, spot.y + 1.8, spot.z + 0.25).offset(-cam.x, -cam.y, -cam.z);
         WaypointRenderer.fillBox(consumers.getBuffer(WaypointRenderer.quadLayer(xray)), m, head, (int)(70 * a) << 24 | rgb);
         // Which way they were looking
         if (spot.hasYaw) {
            VertexConsumer lines = consumers.getBuffer(WaypointRenderer.lineLayer(xray));
            float yawRad = (float)Math.toRadians(spot.yaw);
            float ex = (float)(-Math.sin(yawRad) * 0.9), ez = (float)(Math.cos(yawRad) * 0.9);
            float hx = (float)(spot.x - cam.x), hy = (float)(spot.y + 1.55 - cam.y), hz = (float)(spot.z - cam.z);
            float nx = ex / 0.9F, nz = ez / 0.9F;
            lines.vertex(m, hx, hy, hz).color((int)(255 * a) << 24 | rgb).normal(nx, 0.0F, nz).lineWidth(2.0F);
            lines.vertex(m, hx + ex, hy, hz + ez).color((int)(255 * a) << 24 | rgb).normal(nx, 0.0F, nz).lineWidth(2.0F);
         }
      }
   }

   private static int color(LogoutSpot spot) {
      return spot.type != null && spot.type.equals("Disappeared") ? 0xFFAA33 : 0xFF4D4D;
   }

   // ---- HUD label ------------------------------------------------------------------

   public static void renderHud(DrawContext ctx) {
      if (!VoidCyanClient.isLogoutSpotsEnabled || spots.isEmpty()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null || mc.currentScreen != null || mc.options.hudHidden) return;
      TextRenderer tr = mc.textRenderer;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      String server = server(mc), dim = dim(mc);
      long now = System.currentTimeMillis();
      int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();

      for (LogoutSpot spot : spots) {
         if (!visible(spot, server, dim)) continue;
         Vec3d top = new Vec3d(spot.x, spot.y + 2.15, spot.z);
         double dist = cam.distanceTo(top);
         if (dist > 256.0) continue;
         Vec3d p = mc.gameRenderer.project(top);
         if (p.z <= 0.0 || p.z >= 1.0) continue;
         int sx = (int)((p.x * 0.5 + 0.5) * sw);
         int sy = (int)((1.0 - (p.y * 0.5 + 0.5)) * sh);
         if (sx < -60 || sx > sw + 60 || sy < -30 || sy > sh + 30) continue;
         int rgb = color(spot);

         String line1 = spot.playerName;
         String line2 = ago(now - spot.timestamp) + " ago  •  " + WaypointRenderer.formatDistance(dist);
         String line3 = spot.health > 0 ? String.format("❤ %.0f", spot.health) + (spot.armor > 0 ? "  ⛨ " + spot.armor : "") : "";
         ItemStack held = spot.heldItem == null || spot.heldItem.isEmpty() ? ItemStack.EMPTY : WaypointManager.getIconStack(spot.heldItem);
         int face = 18;
         int textW = Math.max(tr.getWidth(line1), Math.max(tr.getWidth(line2), tr.getWidth(line3) + (held.isEmpty() ? 0 : 18)));
         int w = face + 10 + textW + 6;
         int h = line3.isEmpty() && held.isEmpty() ? 26 : 36;
         int x = sx - w / 2, y = sy - h;
         ctx.fill(x, y, x + w, y + h, 0xA00B0B10);
         ctx.fill(x, y, x + 2, y + h, 0xFF000000 | rgb);
         SkinTextures skin = spot.uuid != null ? skins.get(UUID.fromString(spot.uuid)) : null;
         if (skin != null) {
            PlayerSkinDrawer.draw(ctx, skin, x + 5, y + 4, face);
         } else {
            ctx.fill(x + 5, y + 4, x + 5 + face, y + 4 + face, 0xFF000000 | rgb);
            ctx.drawCenteredTextWithShadow(tr, spot.playerName.isEmpty() ? "?" : spot.playerName.substring(0, 1).toUpperCase(), x + 5 + face / 2, y + 9, 0xFFFFFFFF);
         }
         int tx = x + face + 10;
         ctx.drawTextWithShadow(tr, Text.literal(line1), tx, y + 4, 0xFFFFFFFF);
         ctx.drawTextWithShadow(tr, Text.literal(line2), tx, y + 14, 0xFF000000 | rgb);
         if (!line3.isEmpty() || !held.isEmpty()) {
            if (!held.isEmpty()) {
               var mtx = ctx.getMatrices();
               mtx.pushMatrix();
               mtx.translate(tx, y + 23);
               mtx.scale(0.6F, 0.6F);
               ctx.drawItemWithoutEntity(held, 0, 0);
               mtx.popMatrix();
            }
            ctx.drawTextWithShadow(tr, Text.literal(line3), tx + (held.isEmpty() ? 0 : 13), y + 25, 0xFFC8CDD8);
         }
      }
   }

   // ---- Storage --------------------------------------------------------------------

   public static void clearAll() {
      spots.clear();
      saveSpots();
   }

   public static void deleteSpot(LogoutSpotsManager.LogoutSpot spot) {
      spots.remove(spot);
      saveSpots();
   }

   public static void loadSpots() {
      if (saveFile.exists()) {
         try (FileReader reader = new FileReader(saveFile)) {
            Type listType = (new TypeToken<ArrayList<LogoutSpotsManager.LogoutSpot>>() {}).getType();
            List<LogoutSpotsManager.LogoutSpot> loaded = GSON.fromJson(reader, listType);
            if (loaded != null) {
               spots.clear();
               for (LogoutSpot s : loaded) {
                  if (s != null && s.playerName != null) {
                     if (s.heldItem == null) s.heldItem = "";
                     spots.add(s);
                  }
               }
            }
         } catch (Exception e) {
            e.printStackTrace();
         }
      }
   }

   public static void saveSpots() {
      if (saveFile == null) return;
      try (FileWriter writer = new FileWriter(saveFile)) {
         GSON.toJson(new ArrayList<>(spots), writer);
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   public static class LogoutSpot {
      public String playerName;
      public double x;
      public double y;
      public double z;
      public long timestamp;
      public String type;
      // Added later; older saves leave these empty
      public String uuid;
      public String server;
      public String dimension;
      public float health;
      public int armor;
      public float yaw;
      public boolean hasYaw;
      public String heldItem = "";
      public boolean rejoined;

      public LogoutSpot(String name, double x, double y, double z, long ts, String type) {
         this.playerName = name;
         this.x = x;
         this.y = y;
         this.z = z;
         this.timestamp = ts;
         this.type = type;
      }
   }
}
