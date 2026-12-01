package com.voidcyan.client.module;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.voidcyan.client.VoidCyanClient;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Did I Get Robbed: remembers what was in a container (chest, barrel, shulker box, ender chest, dispenser/dropper)
 * when you close it. The next time you open it, anything missing (or added) shows as an item notification card.
 * Saved per server, so it works across sessions.
 */
public final class RobbedCheck {
   private static final Gson GSON = new Gson();
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "voidcyan-robbed-save");
      t.setDaemon(true);
      return t;
   });
   /** container key -> (item key -> count). */
   private static Map<String, Map<String, Integer>> data = new HashMap<>();
   private static File file;
   private static String pendingKey;
   private static long interactTime;
   private static int openSyncId = -1;
   private static String openKey;

   private RobbedCheck() {
   }

   public static void init() {
      UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
         if (world.isClient() && VoidCyanClient.isRobbedCheckEnabled) {
            String key = containerKey(world, hit.getBlockPos());
            if (key != null) {
               pendingKey = key;
               interactTime = System.currentTimeMillis();
            }
         }
         return ActionResult.PASS;
      });
   }

   /** Key for the container at pos (double chests use their lower corner, ender chests are one shared key), or null. */
   private static String containerKey(World world, BlockPos pos) {
      BlockEntity be = world.getBlockEntity(pos);
      if (be instanceof EnderChestBlockEntity) return "enderchest";
      if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity || be instanceof DispenserBlockEntity)) return null;
      BlockPos key = pos;
      BlockState state = world.getBlockState(pos);
      if (state.getBlock() instanceof ChestBlock && state.contains(ChestBlock.CHEST_TYPE) && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
         BlockPos other = pos.offset(ChestBlock.getFacing(state));
         if (other.getX() < key.getX() || other.getZ() < key.getZ()) key = other;
      }
      return world.getRegistryKey().getValue() + "|" + key.getX() + "," + key.getY() + "," + key.getZ();
   }

   private static void ensureLoaded(MinecraftClient mc) {
      String server;
      ServerInfo info = mc.getCurrentServerEntry();
      if (info != null && info.address != null) server = info.address;
      else if (mc.getServer() != null) server = "sp-" + mc.getServer().getSaveProperties().getLevelName();
      else server = "unknown";
      File f = new File(mc.runDirectory, "voidcyan/robbed/" + server.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_") + ".json");
      if (f.equals(file)) return;
      file = f;
      data = new HashMap<>();
      try {
         if (f.exists()) {
            Map<String, Map<String, Integer>> read = GSON.fromJson(Files.readString(f.toPath(), StandardCharsets.UTF_8),
               new TypeToken<Map<String, Map<String, Integer>>>() {}.getType());
            if (read != null) data = new HashMap<>(read);
         }
      } catch (Exception ignored) {
      }
   }

   private static void saveAsync() {
      File f = file;
      String json = GSON.toJson(data);
      IO.execute(() -> {
         try {
            f.getParentFile().mkdirs();
            Files.writeString(f.toPath(), json, StandardCharsets.UTF_8);
         } catch (Exception ignored) {
         }
      });
   }

   /**
    * Item identity: item id, plus the custom name if it has one ("minecraft:shulker_box|Ores").
    * Full component data isn't used: servers can resend the same item with slightly different data,
    * which made every remaining item look "missing".
    */
   private static String itemKey(MinecraftClient mc, ItemStack stack) {
      String id = Registries.ITEM.getId(stack.getItem()).toString();
      Text name = stack.get(DataComponentTypes.CUSTOM_NAME);
      return name == null ? id : id + "|" + name.getString();
   }

   private static ItemStack fromKey(MinecraftClient mc, String key) {
      int bar = key.indexOf('|');
      Identifier id = Identifier.tryParse(bar < 0 ? key : key.substring(0, bar));
      if (id == null || !Registries.ITEM.containsId(id)) return ItemStack.EMPTY;
      ItemStack stack = new ItemStack(Registries.ITEM.get(id));
      if (bar >= 0) stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(key.substring(bar + 1)));
      return stack;
   }

   /** Snapshots saved by older versions used full item data as keys; those can't be compared any more. */
   private static boolean isOldFormat(Map<String, Integer> snap) {
      for (String k : snap.keySet()) if (k.startsWith("{")) return true;
      return false;
   }

   private static Map<String, Integer> snapshot(MinecraftClient mc, ScreenHandler handler) {
      Map<String, Integer> counts = new LinkedHashMap<>();
      for (Slot slot : handler.slots) {
         if (slot.inventory instanceof PlayerInventory) continue;
         ItemStack s = slot.getStack();
         if (s.isEmpty()) continue;
         String k = itemKey(mc, s);
         if (k != null) counts.merge(k, s.getCount(), Integer::sum);
      }
      return counts;
   }

   /** Container contents arrived (main thread): if this is the container we just clicked, compare with last time. */
   public static void onContents(int syncId) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!VoidCyanClient.isRobbedCheckEnabled || mc.player == null || mc.world == null || syncId == 0) return;
      ScreenHandler handler = mc.player.currentScreenHandler;
      if (handler == null || handler.syncId != syncId || openSyncId == syncId) return;
      if (pendingKey == null || System.currentTimeMillis() - interactTime > 3000L) return;
      openSyncId = syncId;
      openKey = pendingKey;
      pendingKey = null;
      ensureLoaded(mc);
      Map<String, Integer> before = data.get(openKey);
      if (before == null || isOldFormat(before)) return;
      Map<String, Integer> now = snapshot(mc, handler);
      for (Map.Entry<String, Integer> e : before.entrySet()) {
         int diff = e.getValue() - now.getOrDefault(e.getKey(), 0);
         if (diff > 0) {
            ItemStack s = fromKey(mc, e.getKey());
            if (!s.isEmpty()) ItemNotifications.addAlert(s, diff, true);
         }
      }
      if (VoidCyanClient.robbedShowAdded) {
         for (Map.Entry<String, Integer> e : now.entrySet()) {
            int diff = e.getValue() - before.getOrDefault(e.getKey(), 0);
            if (diff > 0) {
               ItemStack s = fromKey(mc, e.getKey());
               if (!s.isEmpty()) ItemNotifications.addAlert(s, diff, false);
            }
         }
      }
   }

   /** Container closed: remember its contents for next time. */
   public static void onClose(ScreenHandler handler) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (openKey == null || handler == null || handler.syncId != openSyncId || mc.world == null) return;
      ensureLoaded(mc);
      data.put(openKey, snapshot(mc, handler));
      saveAsync();
      openKey = null;
      openSyncId = -1;
      // The cards belong to this container; don't leave them hanging on the HUD after it closes.
      ItemNotifications.clearAlerts();
   }

   public static void clearAll() {
      MinecraftClient mc = MinecraftClient.getInstance();
      ensureLoaded(mc);
      data.clear();
      saveAsync();
   }
}
