package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;

/** Heal Counter: how many healing potions and soups are left in your inventory. */
public final class HealCounter {
   private static ItemStack potionIcon;
   private static final ItemStack SOUP_ICON = new ItemStack(Items.MUSHROOM_STEW);

   private HealCounter() {
   }

   private static boolean isHealingPotion(ItemStack s) {
      Item item = s.getItem();
      if (item != Items.POTION && item != Items.SPLASH_POTION && item != Items.LINGERING_POTION) return false;
      PotionContentsComponent contents = s.get(DataComponentTypes.POTION_CONTENTS);
      if (contents == null) return false;
      for (StatusEffectInstance effect : contents.getEffects()) {
         if (effect.getEffectType().equals(StatusEffects.INSTANT_HEALTH)) return true;
      }
      return false;
   }

   private static boolean isSoup(ItemStack s) {
      Item item = s.getItem();
      return item == Items.MUSHROOM_STEW || item == Items.RABBIT_STEW || item == Items.BEETROOT_SOUP || item == Items.SUSPICIOUS_STEW;
   }

   /** {potions, soups} counted over the whole inventory (hotbar, main, off hand). */
   public static int[] count(PlayerInventory inv) {
      int potions = 0, soups = 0;
      for (int i = 0; i < inv.size(); i++) {
         ItemStack s = inv.getStack(i);
         if (s.isEmpty()) continue;
         if (isHealingPotion(s)) potions += s.getCount();
         else if (isSoup(s)) soups += s.getCount();
      }
      return new int[]{potions, soups};
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      if (potionIcon == null) potionIcon = PotionContentsComponent.createStack(Items.SPLASH_POTION, Potions.HEALING);
      int[] n = count(mc.player.getInventory());
      boolean showPot = VoidCyanClient.healCounterPotions && (n[0] > 0 || preview || !VoidCyanClient.healCounterHideEmpty);
      boolean showSoup = VoidCyanClient.healCounterSoups && (n[1] > 0 || preview || !VoidCyanClient.healCounterHideEmpty);
      if (!showPot && !showSoup) return;

      String pot = String.valueOf(n[0]), soup = String.valueOf(n[1]);
      int w = 4 + (showPot ? 18 + mc.textRenderer.getWidth(pot) + 6 : 0) + (showSoup ? 18 + mc.textRenderer.getWidth(soup) + 6 : 0);
      HudCards.card(c, 0, 0, w, 20, VoidCyanClient.healCounterTheme, VoidCyanClient.healCounterOpacity, 1.0F);
      int x = 4;
      if (showPot) x = entry(c, mc, x, potionIcon, pot, n[0]);
      if (showSoup) entry(c, mc, x, SOUP_ICON, soup, n[1]);
   }

   /** Icon + count; the count turns red when you are out and yellow when you are low. */
   private static int entry(DrawContext c, MinecraftClient mc, int x, ItemStack icon, String text, int amount) {
      c.drawItem(icon, x, 2);
      int color = amount == 0 ? 0xFFFF5555 : amount <= 3 ? 0xFFFFFF55 : 0xFFFFFFFF;
      c.drawTextWithShadow(mc.textRenderer, text, x + 18, 6, color);
      return x + 18 + mc.textRenderer.getWidth(text) + 6;
   }
}
