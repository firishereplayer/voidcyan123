package com.voidcyan.client.module;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Elytra HUD: speed, height, elytra durability and rockets left while you fly. */
public final class ElytraHud {
   public static final String[] UNITS = {"Blocks/s", "km/h"};
   public static boolean enabled = false;
   public static int x = 10;
   public static int y = 300;
   public static float scale = 1.0F;
   public static boolean onlyFlying = true;
   public static boolean speed = true;
   public static boolean height = true;
   public static boolean durability = true;
   public static boolean rockets = true;
   public static int speedUnit = 0;
   public static int theme = 0;
   public static int opacity = 60;
   public static int lastW = 90;
   public static int lastH = 40;

   private static double smoothSpeed;
   private static long lastFrame;

   private ElytraHud() {
   }

   private record Row(String label, String value, int color) {
   }

   private static int rockets(PlayerInventory inv) {
      int n = 0;
      for (int i = 0; i < inv.size(); i++) {
         ItemStack s = inv.getStack(i);
         if (s.isOf(Items.FIREWORK_ROCKET)) n += s.getCount();
      }
      return n;
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      boolean flying = mc.player.isGliding();
      if (!preview && onlyFlying && !flying) {
         smoothSpeed = 0.0;
         return;
      }

      long now = System.nanoTime();
      double dt = lastFrame == 0L ? 0.05 : Math.min(0.25, (now - lastFrame) / 1.0E9);
      lastFrame = now;
      double raw = mc.player.getVelocity().length() * 20.0;
      smoothSpeed += (raw - smoothSpeed) * Math.min(1.0, dt * 8.0);

      List<Row> rows = new ArrayList<>();
      if (speed) {
         double v = speedUnit == 1 ? smoothSpeed * 3.6 : smoothSpeed;
         rows.add(new Row("Speed", String.format(java.util.Locale.ROOT, "%.1f %s", v, speedUnit == 1 ? "km/h" : "b/s"), 0xFFFFFFFF));
      }
      if (height) rows.add(new Row("Height", String.valueOf((int)Math.floor(mc.player.getY())), 0xFFFFFFFF));
      if (durability) {
         ItemStack chest = mc.player.getEquippedStack(EquipmentSlot.CHEST);
         boolean wings = chest.isOf(Items.ELYTRA) || chest.contains(DataComponentTypes.GLIDER);
         if (!wings) {
            rows.add(new Row("Elytra", "None", 0xFF8A8F98));
         } else if (chest.getMaxDamage() <= 0) {
            rows.add(new Row("Elytra", "100%", 0xFF55FF55));
         } else {
            int max = chest.getMaxDamage();
            int left = max - chest.getDamage();
            int pct = Math.round(left * 100.0F / max);
            int col = left <= 1 ? 0xFFFF5555 : pct <= 15 ? 0xFFFF5555 : pct <= 40 ? 0xFFFFFF55 : 0xFF55FF55;
            rows.add(new Row("Elytra", pct + "%", col));
         }
      }
      if (rockets) {
         int r = rockets(mc.player.getInventory());
         rows.add(new Row("Rockets", String.valueOf(r), r == 0 ? 0xFFFF5555 : r <= 8 ? 0xFFFFFF55 : 0xFFFFFFFF));
      }
      if (rows.isEmpty()) return;

      var tr = mc.textRenderer;
      int labelW = 0, valueW = 0;
      for (Row r : rows) {
         labelW = Math.max(labelW, tr.getWidth(r.label));
         valueW = Math.max(valueW, tr.getWidth(r.value));
      }
      int pad = 5, lh = 11;
      int w = pad + labelW + 12 + valueW + pad;
      int h = pad - 1 + rows.size() * lh + pad - 2;
      lastW = w;
      lastH = h;
      HudCards.card(c, 0, 0, w, h, theme, opacity, 1.0F);
      int ry = pad;
      for (Row r : rows) {
         c.drawTextWithShadow(tr, r.label, pad, ry, 0xFF9AA0A8);
         c.drawTextWithShadow(tr, r.value, w - pad - tr.getWidth(r.value), ry, r.color);
         ry += lh;
      }
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "elytraHudEnabled", false);
      x = SuppliesHud.i(p, "elytraHudX", 10);
      y = SuppliesHud.i(p, "elytraHudY", 300);
      try {
         scale = Float.parseFloat(p.getProperty("elytraHudScale", "1.0"));
      } catch (Exception ignored) {
         scale = 1.0F;
      }
      onlyFlying = SuppliesHud.b(p, "elytraHudOnlyFlying", true);
      speed = SuppliesHud.b(p, "elytraHudSpeed", true);
      height = SuppliesHud.b(p, "elytraHudHeight", true);
      durability = SuppliesHud.b(p, "elytraHudDurability", true);
      rockets = SuppliesHud.b(p, "elytraHudRockets", true);
      speedUnit = Math.max(0, Math.min(UNITS.length - 1, SuppliesHud.i(p, "elytraHudSpeedUnit", 0)));
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, SuppliesHud.i(p, "elytraHudTheme", 0)));
      opacity = Math.max(0, Math.min(100, SuppliesHud.i(p, "elytraHudOpacity", 60)));
   }

   public static void save(Properties p) {
      p.setProperty("elytraHudEnabled", String.valueOf(enabled));
      p.setProperty("elytraHudX", String.valueOf(x));
      p.setProperty("elytraHudY", String.valueOf(y));
      p.setProperty("elytraHudScale", String.valueOf(scale));
      p.setProperty("elytraHudOnlyFlying", String.valueOf(onlyFlying));
      p.setProperty("elytraHudSpeed", String.valueOf(speed));
      p.setProperty("elytraHudHeight", String.valueOf(height));
      p.setProperty("elytraHudDurability", String.valueOf(durability));
      p.setProperty("elytraHudRockets", String.valueOf(rockets));
      p.setProperty("elytraHudSpeedUnit", String.valueOf(speedUnit));
      p.setProperty("elytraHudTheme", String.valueOf(theme));
      p.setProperty("elytraHudOpacity", String.valueOf(opacity));
   }
}
