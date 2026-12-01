package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

/** Item Notifications: a card for every item you pick up (icon, name, amount, enchants, durability). */
public final class ItemNotifications {
   private static final class Entry {
      final ItemStack stack;
      int count;
      final long born;
      long refreshed;
      /** 0 = picked up, 1 = missing from a container (Did I Get Robbed), 2 = added to a container. */
      final int kind;

      Entry(ItemStack stack, int count, long now, int kind) {
         this.stack = stack;
         this.count = count;
         this.born = now;
         this.refreshed = now;
         this.kind = kind;
      }
   }

   private static final List<Entry> ENTRIES = new ArrayList<>();
   private static final int MAX_ENCHANT_LINES = 4;

   private ItemNotifications() {
   }

   private static long durationMs() {
      return Math.max(1, VoidCyanClient.itemNotifDuration) * 1000L;
   }

   /** Called on the main thread from the item pickup packet, before the item entity is removed. */
   public static void onPickup(int itemEntityId, int collectorId, int amount) {
      if (!VoidCyanClient.isItemNotifEnabled) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null || collectorId != mc.player.getId()) return;
      Entity e = mc.world.getEntityById(itemEntityId);
      if (!(e instanceof ItemEntity item) || item.getStack().isEmpty()) return;
      int n = amount > 0 ? amount : item.getStack().getCount();
      add(item.getStack().copyWithCount(1), n);
   }

   private static void add(ItemStack stack, int n) {
      long now = System.currentTimeMillis();
      if (VoidCyanClient.itemNotifMerge) {
         for (Entry en : ENTRIES) {
            if (now - en.refreshed < durationMs() && ItemStack.areItemsAndComponentsEqual(en.stack, stack)) {
               en.count += n;
               en.refreshed = now;
               return;
            }
         }
      }
      ENTRIES.add(new Entry(stack, n, now, 0));
      int pickups = 0;
      for (Entry en : ENTRIES) if (en.kind == 0) pickups++;
      for (int i = 0; i < ENTRIES.size() && pickups > Math.max(1, VoidCyanClient.itemNotifMax); i++) {
         if (ENTRIES.get(i).kind == 0) {
            ENTRIES.remove(i--);
            pickups--;
         }
      }
   }

   /** Did I Get Robbed: a card for items missing from (or added to) a container since you last closed it. */
   public static void addAlert(ItemStack stack, int n, boolean missing) {
      ENTRIES.add(new Entry(stack.copyWithCount(1), n, System.currentTimeMillis(), missing ? 1 : 2));
      int alerts = 0;
      for (Entry en : ENTRIES) if (en.kind != 0) alerts++;
      for (int i = 0; i < ENTRIES.size() && alerts > 12; i++) {
         if (ENTRIES.get(i).kind != 0) {
            ENTRIES.remove(i--);
            alerts--;
         }
      }
   }

   /** Removes the container (robbed) cards, keeping pickup notifications. */
   public static void clearAlerts() {
      ENTRIES.removeIf(en -> en.kind != 0);
   }

   public static boolean hasAlerts() {
      for (Entry en : ENTRIES) if (en.kind != 0) return true;
      return false;
   }

   /** Container alerts stay longer than pickups so there is time to read them. */
   private static long life(Entry en) {
      return en.kind == 0 ? durationMs() : Math.max(durationMs(), 8000L);
   }

   private static List<Text> enchantLines(ItemStack stack) {
      List<Text> out = new ArrayList<>();
      ItemEnchantmentsComponent ench = stack.getEnchantments();
      ItemEnchantmentsComponent stored = stack.get(DataComponentTypes.STORED_ENCHANTMENTS);
      for (ItemEnchantmentsComponent comp : new ItemEnchantmentsComponent[]{ench, stored}) {
         if (comp == null || comp.isEmpty()) continue;
         for (Object2IntMap.Entry<RegistryEntry<Enchantment>> en : comp.getEnchantmentEntries()) {
            out.add(Enchantment.getName(en.getKey(), en.getIntValue()));
         }
      }
      return out;
   }

   public static void render(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      long now = System.currentTimeMillis();
      ENTRIES.removeIf(en -> now - en.refreshed > life(en));
      if (ENTRIES.isEmpty()) return;
      TextRenderer tr = mc.textRenderer;
      int theme = VoidCyanClient.itemNotifTheme;
      int y = 0;

      for (int idx = ENTRIES.size() - 1; idx >= 0; idx--) {
         Entry en = ENTRIES.get(idx);
         ItemStack s = en.stack;
         long dur = life(en);
         float[] an = HudCards.anim(VoidCyanClient.itemNotifAnimation, now - en.born, dur - (now - en.refreshed));
         float fade = an[2];
         if (fade <= 0.01F) continue;

         // Build the lines first so the card can be sized
         List<Text> lines = new ArrayList<>();
         List<Integer> colors = new ArrayList<>();
         if (en.kind != 0) {
            boolean missing = en.kind == 1;
            lines.add(Text.literal((missing ? "-" : "+") + en.count + " ").withColor(missing ? 0xFF5555 : 0x55FF55).append(s.getName().copy().withColor(0xFFFFFF)));
            colors.add(0xFFFFFF);
            lines.add(Text.literal(missing ? "Missing since you last closed it" : "Added since you last closed it"));
            colors.add(missing ? 0xFF9A9A : 0x9AFFA8);
         } else if (VoidCyanClient.itemNotifName || VoidCyanClient.itemNotifAmount) {
            Text title = VoidCyanClient.itemNotifName ? s.getName().copy().styled(st -> st.withColor(st.getColor() != null ? st.getColor() : net.minecraft.text.TextColor.fromFormatting(s.getRarity().getFormatting()))) : Text.empty();
            if (VoidCyanClient.itemNotifAmount) {
               title = title.copy().append(Text.literal((VoidCyanClient.itemNotifName ? " " : "") + "x" + en.count).withColor(0xAAAAAA));
            }
            lines.add(title);
            colors.add(0xFFFFFF);
         }
         if (en.kind == 0 && VoidCyanClient.itemNotifEnchants) {
            List<Text> ench = enchantLines(s);
            for (int i = 0; i < ench.size() && i < MAX_ENCHANT_LINES; i++) {
               lines.add(ench.get(i));
               colors.add(0xB98CFF);
            }
            if (ench.size() > MAX_ENCHANT_LINES) {
               lines.add(Text.literal("+" + (ench.size() - MAX_ENCHANT_LINES) + " more"));
               colors.add(0x8A8A8A);
            }
         }
         boolean dura = en.kind == 0 && VoidCyanClient.itemNotifDurability && s.isDamageable();
         if (dura) {
            lines.add(Text.literal("Durability " + (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage()));
            colors.add(0xCFCFCF);
         }

         boolean icon = VoidCyanClient.itemNotifIcon || en.kind != 0;
         int textX = icon ? 24 : 6;
         int tw = 0;
         for (Text t : lines) tw = Math.max(tw, tr.getWidth(t));
         int w = Math.max(icon && lines.isEmpty() ? 24 : 60, textX + tw + 6);
         int h = Math.max(icon ? 22 : 12, lines.size() * 10 + 6 + (dura ? 3 : 0));

         var m = c.getMatrices();
         m.pushMatrix();
         m.translate(an[0], y);
         if (an[1] != 1.0F) {
            m.translate(w / 2.0F, h / 2.0F);
            m.scale(an[1], an[1]);
            m.translate(-w / 2.0F, -h / 2.0F);
         }
         HudCards.card(c, 0, 0, w, h, theme, VoidCyanClient.itemNotifOpacity, fade);
         if (icon) {
            c.drawItem(s, 4, (h - 16) / 2);
         }
         int ty = 4;
         for (int i = 0; i < lines.size(); i++) {
            c.drawTextWithShadow(tr, lines.get(i), textX, ty, HudCards.text(colors.get(i), fade));
            ty += 10;
         }
         if (dura) {
            int barW = tw;
            float pct = 1.0F - s.getDamage() / (float)Math.max(1, s.getMaxDamage());
            c.fill(textX, ty, textX + barW, ty + 2, HudCards.text(0x202020, fade * 0.8F));
            c.fill(textX, ty, textX + Math.round(barW * pct), ty + 2, HudCards.text(s.getItemBarColor(), fade));
         }
         m.popMatrix();
         y += (int)((h + 3) * Math.max(0.35F, fade));
      }
   }

   public static void clear() {
      ENTRIES.clear();
   }
}
