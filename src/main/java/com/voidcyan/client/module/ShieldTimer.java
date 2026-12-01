package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Shield Timer: after a shield gets disabled (an axe hit), how long it stays down. Other players' shields are read
 * from the shield break sound the server plays at them (the time comes from your axe when it was your hit, else the
 * usual 5 seconds); your own from the cooldown the server sends you.
 */
public final class ShieldTimer {
   public static boolean enabled = false;
   public static int x = 10;
   public static int y = 220;
   public static float scale = 1.0F;
   public static boolean aboveHeads = true;
   public static boolean hudCard = true;
   public static boolean showOwn = true;
   public static boolean readyPing = false;
   public static int theme = 0;
   public static int opacity = 60;
   public static int lastW = 96;
   public static int lastH = 30;

   private static final float DEFAULT_SECONDS = 5.0F;
   private static final int MAX_ROWS = 4;

   private record Timer(String name, long start, long end) {
      float left(long now) {
         return Math.max(0.0F, (this.end - now) / 1000.0F);
      }

      float frac(long now) {
         return this.end <= this.start ? 0.0F : Math.max(0.0F, Math.min(1.0F, (this.end - now) / (float)(this.end - this.start)));
      }
   }

   private static final Map<UUID, Timer> OTHERS = new HashMap<>();
   private static Timer own;
   private static World world;
   private static int lastHitId = -1;
   private static long lastHitAt;
   private static float lastHitSeconds;

   private ShieldTimer() {
   }

   private static void checkWorld() {
      World w = MinecraftClient.getInstance().world;
      if (w != world) {
         world = w;
         OTHERS.clear();
         own = null;
      }
   }

   private static BlocksAttacksComponent shieldOf(PlayerEntity p) {
      BlocksAttacksComponent c = p.getOffHandStack().get(DataComponentTypes.BLOCKS_ATTACKS);
      return c != null ? c : p.getMainHandStack().get(DataComponentTypes.BLOCKS_ATTACKS);
   }

   /** You hit a player: remember how long your weapon disables a shield for. */
   public static void onAttack(Entity target) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || mc.player == null || !(target instanceof PlayerEntity)) return;
      WeaponComponent w = mc.player.getMainHandStack().get(DataComponentTypes.WEAPON);
      lastHitId = target.getId();
      lastHitAt = System.currentTimeMillis();
      lastHitSeconds = w == null ? 0.0F : w.disableBlockingForSeconds();
   }

   private static boolean isDisableSound(RegistryEntry<SoundEvent> sound, PlayerEntity p) {
      if (sound.matchesKey(SoundEvents.ITEM_SHIELD_BREAK.registryKey())) return true;
      BlocksAttacksComponent c = shieldOf(p);
      return c != null && c.disableSound().isPresent() && c.disableSound().get().equals(sound);
   }

   /** A sound the server played at a spot: a shield break next to another player is their shield going down. */
   public static void onSound(RegistryEntry<SoundEvent> sound, double sx, double sy, double sz) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || mc.world == null || mc.player == null) return;
      PlayerEntity best = null;
      double bestD = 2.25;
      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p == mc.player) continue;
         double d = p.squaredDistanceTo(sx, sy, sz);
         if (d < bestD) {
            bestD = d;
            best = p;
         }
      }
      if (best != null) disabled(best, sound);
   }

   public static void onSound(RegistryEntry<SoundEvent> sound, int entityId) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || mc.world == null || mc.player == null) return;
      if (mc.world.getEntityById(entityId) instanceof PlayerEntity p && p != mc.player) disabled(p, sound);
   }

   private static void disabled(PlayerEntity p, RegistryEntry<SoundEvent> sound) {
      if (!isDisableSound(sound, p)) return;
      checkWorld();
      long now = System.currentTimeMillis();
      float secs = lastHitId == p.getId() && now - lastHitAt < 1000L && lastHitSeconds > 0.0F ? lastHitSeconds : DEFAULT_SECONDS;
      BlocksAttacksComponent c = shieldOf(p);
      if (c != null) secs *= c.disableCooldownScale();
      if (secs <= 0.0F) return;
      OTHERS.put(p.getUuid(), new Timer(p.getName().getString(), now, now + (long)(secs * 1000.0F)));
   }

   /** The server set one of your item cooldowns: if it's your shield's, that's your shield disabled. */
   public static void onCooldown(Identifier group, int ticks) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || mc.player == null || group == null) return;
      boolean shield = false;
      for (ItemStack s : new ItemStack[]{mc.player.getOffHandStack(), mc.player.getMainHandStack()}) {
         if (s.contains(DataComponentTypes.BLOCKS_ATTACKS) && group.equals(mc.player.getItemCooldownManager().getGroup(s))) shield = true;
      }
      if (!shield) {
         var inv = mc.player.getInventory();
         for (int i = 0; i < 9 && !shield; i++) {
            ItemStack s = inv.getStack(i);
            if (s.contains(DataComponentTypes.BLOCKS_ATTACKS) && group.equals(mc.player.getItemCooldownManager().getGroup(s))) shield = true;
         }
      }
      if (!shield) return;
      checkWorld();
      long now = System.currentTimeMillis();
      own = ticks <= 0 ? null : new Timer("Your shield", now, now + ticks * 50L);
   }

   /** Live timers, the expired ones dropped (with the ready ping if it's on). */
   private static void prune(long now) {
      checkWorld();
      Iterator<Map.Entry<UUID, Timer>> it = OTHERS.entrySet().iterator();
      boolean ping = false;
      while (it.hasNext()) {
         if (it.next().getValue().end <= now) {
            it.remove();
            ping = true;
         }
      }
      if (own != null && own.end <= now) own = null;
      if (ping && readyPing) {
         MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 1.4F));
      }
   }

   private static int barColor(float frac) {
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      return frac < 0.25F ? 0xFFFF5555 : 0xFF000000 | primary;
   }

   private static String secs(float s) {
      return String.format(java.util.Locale.ROOT, "%.1fs", s);
   }

   /** HUD card: one row per disabled shield. */
   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      long now = System.currentTimeMillis();
      prune(now);
      if (!hudCard && !preview) return;
      record Row(String name, float left, float frac) {
      }
      List<Row> rows = new ArrayList<>();
      if (showOwn && own != null) rows.add(new Row(own.name, own.left(now), own.frac(now)));
      List<Timer> list = new ArrayList<>(OTHERS.values());
      list.sort((a, b) -> Long.compare(a.end, b.end));
      for (Timer t : list) {
         if (rows.size() >= MAX_ROWS) break;
         rows.add(new Row(t.name, t.left(now), t.frac(now)));
      }
      if (rows.isEmpty()) {
         if (!preview) return;
         rows.add(new Row("Rival", 3.4F, 0.68F));
         if (showOwn) rows.add(new Row("Your shield", 1.2F, 0.24F));
      }

      var tr = mc.textRenderer;
      int pad = 5, icon = 12, rowH = 15;
      int nameW = 0, valW = tr.getWidth("0.0s");
      for (Row r : rows) {
         nameW = Math.max(nameW, tr.getWidth(r.name));
         valW = Math.max(valW, tr.getWidth(secs(r.left)));
      }
      int w = Math.max(90, pad + icon + 4 + nameW + 10 + valW + pad);
      int h = pad + rows.size() * rowH + pad - 3;
      lastW = w;
      lastH = h;
      HudCards.card(c, 0, 0, w, h, theme, opacity, 1.0F);
      int ry = pad;
      ItemStack shield = new ItemStack(Items.SHIELD);
      for (Row r : rows) {
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(pad, ry - 1);
         c.getMatrices().scale(icon / 16.0F, icon / 16.0F);
         c.drawItem(shield, 0, 0);
         c.getMatrices().popMatrix();
         int tx = pad + icon + 4;
         c.drawTextWithShadow(tr, r.name, tx, ry + 1, 0xFFFFFFFF);
         String v = secs(r.left);
         c.drawTextWithShadow(tr, v, w - pad - tr.getWidth(v), ry + 1, r.frac < 0.25F ? 0xFFFF7777 : 0xFFE0E4EA);
         int bx = tx, bw = w - pad - tx, by = ry + 10;
         c.fill(bx, by, bx + bw, by + 2, 0x40FFFFFF);
         c.fill(bx, by, bx + Math.round(bw * r.frac), by + 2, barColor(r.frac));
         ry += rowH;
      }
   }

   /** Above heads: a small pill with the time left over each player whose shield is down. */
   public static void renderWorld(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || !aboveHeads || mc.world == null || mc.player == null || mc.gameRenderer == null) return;
      long now = System.currentTimeMillis();
      prune(now);
      if (OTHERS.isEmpty()) return;
      int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      var tr = mc.textRenderer;
      ItemStack shield = new ItemStack(Items.SHIELD);
      for (PlayerEntity p : mc.world.getPlayers()) {
         Timer t = OTHERS.get(p.getUuid());
         if (t == null || p == mc.player || p.isInvisible()) continue;
         double top = p.getY() + p.getHeight() + (p.isInSneakingPose() ? 0.75 : 0.95);
         Vec3d at = new Vec3d(p.getX(), top, p.getZ());
         double dist = at.distanceTo(cam);
         if (dist > 64.0) continue;
         Vec3d pr = mc.gameRenderer.project(at);
         if (pr == null || pr.z <= 0.0 || pr.z > 1.0) continue;
         float px = (float)((pr.x * 0.5 + 0.5) * sw);
         float py = (float)((1.0 - (pr.y * 0.5 + 0.5)) * sh);
         if (px < -60 || px > sw + 60 || py < -40 || py > sh + 40) continue;
         float k = (float)Math.clamp(1.0 - (dist - 4.0) * 0.02, 0.45, 1.0);
         String v = secs(t.left(now));
         float frac = t.frac(now);
         int pw = 2 + 10 + 3 + tr.getWidth(v) + 4, ph = 13;
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(px, py);
         c.getMatrices().scale(k, k);
         c.getMatrices().translate(-pw / 2.0F, -ph);
         com.voidcyan.client.screen.GuiStyle.roundedRect(c, 0, 0, pw, ph, 3, 0xA0000000);
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(2, 1.5F);
         c.getMatrices().scale(10 / 16.0F, 10 / 16.0F);
         c.drawItem(shield, 0, 0);
         c.getMatrices().popMatrix();
         c.drawTextWithShadow(tr, v, 2 + 10 + 3, 2, frac < 0.25F ? 0xFFFF7777 : 0xFFFFFFFF);
         c.fill(2, ph - 2, 2 + Math.round((pw - 4) * frac), ph - 1, barColor(frac));
         c.getMatrices().popMatrix();
      }
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "shieldTimerEnabled", false);
      x = SuppliesHud.i(p, "shieldTimerX", 10);
      y = SuppliesHud.i(p, "shieldTimerY", 220);
      try {
         scale = Float.parseFloat(p.getProperty("shieldTimerScale", "1.0"));
      } catch (Exception ignored) {
         scale = 1.0F;
      }
      aboveHeads = SuppliesHud.b(p, "shieldTimerAboveHeads", true);
      hudCard = SuppliesHud.b(p, "shieldTimerHudCard", true);
      showOwn = SuppliesHud.b(p, "shieldTimerShowOwn", true);
      readyPing = SuppliesHud.b(p, "shieldTimerReadyPing", false);
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, SuppliesHud.i(p, "shieldTimerTheme", 0)));
      opacity = Math.max(0, Math.min(100, SuppliesHud.i(p, "shieldTimerOpacity", 60)));
   }

   public static void save(Properties p) {
      p.setProperty("shieldTimerEnabled", String.valueOf(enabled));
      p.setProperty("shieldTimerX", String.valueOf(x));
      p.setProperty("shieldTimerY", String.valueOf(y));
      p.setProperty("shieldTimerScale", String.valueOf(scale));
      p.setProperty("shieldTimerAboveHeads", String.valueOf(aboveHeads));
      p.setProperty("shieldTimerHudCard", String.valueOf(hudCard));
      p.setProperty("shieldTimerShowOwn", String.valueOf(showOwn));
      p.setProperty("shieldTimerReadyPing", String.valueOf(readyPing));
      p.setProperty("shieldTimerTheme", String.valueOf(theme));
      p.setProperty("shieldTimerOpacity", String.valueOf(opacity));
   }
}
