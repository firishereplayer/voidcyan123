package com.voidcyan.client.module;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

/**
 * Container Search: a search bar above opened containers. Items that don't match are darkened;
 * matching looks at the full advanced tooltip (name, lore, enchants, durability, potion effects...) and the item id.
 */
public final class ContainerSearch {
   public static String query = "";
   public static boolean focused = false;
   /** Tooltip text per stack (stacks are compared by identity); cleared when a container opens and every second. */
   private static final Map<ItemStack, String> CACHE = new WeakHashMap<>();
   private static long cacheTime = 0L;

   private ContainerSearch() {
   }

   public static void onOpen() {
      query = "";
      focused = false;
      CACHE.clear();
   }

   public static boolean active() {
      return !query.isBlank();
   }

   public static boolean matches(ItemStack stack) {
      String q = query.trim().toLowerCase(Locale.ROOT);
      if (q.isEmpty()) return true;
      long now = System.currentTimeMillis();
      if (now - cacheTime > 1000L) {
         CACHE.clear();
         cacheTime = now;
      }
      return CACHE.computeIfAbsent(stack, ContainerSearch::searchText).contains(q);
   }

   private static String searchText(ItemStack stack) {
      MinecraftClient mc = MinecraftClient.getInstance();
      StringBuilder sb = new StringBuilder(Registries.ITEM.getId(stack.getItem()).toString());
      try {
         Item.TooltipContext ctx = mc.world != null ? Item.TooltipContext.create(mc.world) : Item.TooltipContext.DEFAULT;
         List<Text> lines = stack.getTooltip(ctx, mc.player, TooltipType.ADVANCED);
         for (Text line : lines) sb.append('\n').append(line.getString());
      } catch (Exception e) {
         sb.append('\n').append(stack.getName().getString());
      }
      return sb.toString().toLowerCase(Locale.ROOT);
   }
}
