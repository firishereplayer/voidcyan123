package com.voidcyan.client.module;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Supplies HUD: pearls, golden apples, XP bottles, crystals, totems (and optionally arrows) in one compact row. */
public final class SuppliesHud {
   public static boolean enabled = false;
   public static int x = 10;
   public static int y = 260;
   public static float scale = 1.0F;
   public static boolean pearls = true;
   public static boolean gapples = true;
   public static boolean xp = true;
   public static boolean crystals = true;
   public static boolean totems = true;
   public static boolean arrows = false;
   public static boolean hideEmpty = false;
   public static boolean vertical = false;
   public static boolean lowWarn = true;
   public static int theme = 0;
   public static int opacity = 60;
   public static int lastW = 120;
   public static int lastH = 20;

   private static final ItemStack PEARL = new ItemStack(Items.ENDER_PEARL);
   private static final ItemStack GAPPLE = new ItemStack(Items.GOLDEN_APPLE);
   private static final ItemStack XP = new ItemStack(Items.EXPERIENCE_BOTTLE);
   private static final ItemStack CRYSTAL = new ItemStack(Items.END_CRYSTAL);
   private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);
   private static final ItemStack ARROW = new ItemStack(Items.ARROW);

   private SuppliesHud() {
   }

   /** {pearls, gapples, xp, crystals, totems, arrows} over the whole inventory (hotbar, main, armor, off hand). */
   public static int[] count(PlayerInventory inv) {
      int[] n = new int[6];
      for (int i = 0; i < inv.size(); i++) {
         ItemStack s = inv.getStack(i);
         if (s.isEmpty()) continue;
         Item it = s.getItem();
         int c = s.getCount();
         if (it == Items.ENDER_PEARL) n[0] += c;
         else if (it == Items.GOLDEN_APPLE || it == Items.ENCHANTED_GOLDEN_APPLE) n[1] += c;
         else if (it == Items.EXPERIENCE_BOTTLE) n[2] += c;
         else if (it == Items.END_CRYSTAL) n[3] += c;
         else if (it == Items.TOTEM_OF_UNDYING) n[4] += c;
         else if (it == Items.ARROW || it == Items.SPECTRAL_ARROW || it == Items.TIPPED_ARROW) n[5] += c;
      }
      return n;
   }

   private record Entry(ItemStack icon, int amount, int low) {
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      int[] n = count(mc.player.getInventory());
      boolean[] on = {pearls, gapples, xp, crystals, totems, arrows};
      ItemStack[] icons = {PEARL, GAPPLE, XP, CRYSTAL, TOTEM, ARROW};
      int[] lows = {4, 4, 16, 16, 1, 16};
      List<Entry> list = new ArrayList<>();
      for (int i = 0; i < 6; i++) {
         if (!on[i]) continue;
         if (hideEmpty && n[i] == 0 && !preview) continue;
         list.add(new Entry(icons[i], n[i], lows[i]));
      }
      if (list.isEmpty()) {
         if (preview) {
            lastW = 60;
            lastH = 20;
            HudCards.card(c, 0, 0, lastW, lastH, theme, opacity, 1.0F);
            c.drawTextWithShadow(mc.textRenderer, "Supplies", 6, 6, 0xFF8A8F98);
         }
         return;
      }

      var tr = mc.textRenderer;
      int w, h;
      if (vertical) {
         int maxText = 0;
         for (Entry e : list) maxText = Math.max(maxText, tr.getWidth(String.valueOf(e.amount)));
         w = 4 + 18 + maxText + 5;
         h = 2 + list.size() * 18;
      } else {
         w = 4;
         for (Entry e : list) w += 18 + tr.getWidth(String.valueOf(e.amount)) + 6;
         w -= 2;
         h = 20;
      }
      lastW = w;
      lastH = h;
      HudCards.card(c, 0, 0, w, h, theme, opacity, 1.0F);
      int cx = 4, cy = 2;
      for (Entry e : list) {
         String text = String.valueOf(e.amount);
         c.drawItem(e.icon, cx, cy);
         int color = e.amount == 0 ? 0xFFFF5555 : lowWarn && e.amount <= e.low ? 0xFFFFFF55 : 0xFFFFFFFF;
         c.drawTextWithShadow(tr, text, cx + 18, cy + 4, color);
         if (vertical) cy += 18;
         else cx += 18 + tr.getWidth(text) + 6;
      }
   }

   public static void load(Properties p) {
      enabled = b(p, "suppliesHudEnabled", false);
      x = i(p, "suppliesHudX", 10);
      y = i(p, "suppliesHudY", 260);
      try {
         scale = Float.parseFloat(p.getProperty("suppliesHudScale", "1.0"));
      } catch (Exception ignored) {
         scale = 1.0F;
      }
      pearls = b(p, "suppliesHudPearls", true);
      gapples = b(p, "suppliesHudGapples", true);
      xp = b(p, "suppliesHudXp", true);
      crystals = b(p, "suppliesHudCrystals", true);
      totems = b(p, "suppliesHudTotems", true);
      arrows = b(p, "suppliesHudArrows", false);
      hideEmpty = b(p, "suppliesHudHideEmpty", false);
      vertical = b(p, "suppliesHudVertical", false);
      lowWarn = b(p, "suppliesHudLowWarn", true);
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, i(p, "suppliesHudTheme", 0)));
      opacity = Math.max(0, Math.min(100, i(p, "suppliesHudOpacity", 60)));
   }

   public static void save(Properties p) {
      p.setProperty("suppliesHudEnabled", String.valueOf(enabled));
      p.setProperty("suppliesHudX", String.valueOf(x));
      p.setProperty("suppliesHudY", String.valueOf(y));
      p.setProperty("suppliesHudScale", String.valueOf(scale));
      p.setProperty("suppliesHudPearls", String.valueOf(pearls));
      p.setProperty("suppliesHudGapples", String.valueOf(gapples));
      p.setProperty("suppliesHudXp", String.valueOf(xp));
      p.setProperty("suppliesHudCrystals", String.valueOf(crystals));
      p.setProperty("suppliesHudTotems", String.valueOf(totems));
      p.setProperty("suppliesHudArrows", String.valueOf(arrows));
      p.setProperty("suppliesHudHideEmpty", String.valueOf(hideEmpty));
      p.setProperty("suppliesHudVertical", String.valueOf(vertical));
      p.setProperty("suppliesHudLowWarn", String.valueOf(lowWarn));
      p.setProperty("suppliesHudTheme", String.valueOf(theme));
      p.setProperty("suppliesHudOpacity", String.valueOf(opacity));
   }

   static boolean b(Properties p, String k, boolean d) {
      return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)));
   }

   static int i(Properties p, String k, int d) {
      try {
         return (int)Long.parseLong(p.getProperty(k, String.valueOf(d)).trim());
      } catch (Exception e) {
         return d;
      }
   }
}
