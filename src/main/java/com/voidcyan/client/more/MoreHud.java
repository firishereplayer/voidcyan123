package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

/** HUD readouts: Cooldown Ring, Item Cooldowns, Combat Timer, Lag Spike Meter, Nether Coords, Weather HUD, Hunger Timer. */
public final class MoreHud {
   private MoreHud() {
   }

   private static final String[] COLOR_MODES = {"Theme", "Custom", "Charge (red to green)"};

   // ---- Cooldown Ring
   static final Opt RING_STYLE = Opt.pick(COOLDOWN_RING, "ring.style", "Style", new String[]{"Ring", "Split", "Dots", "Bar"}, 0)
      .desc("Ring fills clockwise, Split fills both sides from the bottom, Dots light up one by one, Bar sits under the crosshair.");
   static final Opt RING_RADIUS = Opt.num(COOLDOWN_RING, "ring.radius", "Size", 5, 24, 10);
   static final Opt RING_THICK = Opt.dec(COOLDOWN_RING, "ring.thick", "Thickness", 0.5F, 5.0F, 1.5F);
   static final Opt RING_HIDE = Opt.bool(COOLDOWN_RING, "ring.hide", "Hide when charged", true);
   static final Opt RING_TRACK = Opt.bool(COOLDOWN_RING, "ring.track", "Show empty track", true);
   static final Opt RING_FLASH = Opt.bool(COOLDOWN_RING, "ring.flash", "Flash when full", true);
   static final Opt RING_MODE = Opt.pick(COOLDOWN_RING, "ring.mode", "Color", COLOR_MODES, 0);
   static final Opt RING_COLOR = Opt.color(COOLDOWN_RING, "ring.color", "Custom color", 0x55FFFF).when(() -> RING_MODE.i() == 1);
   static final Opt RING_ALPHA = Opt.num(COOLDOWN_RING, "ring.alpha", "Opacity", 20, 100, 90).fmt(v -> v + "%");

   // ---- Item Cooldowns
   static final Opt IC_LAYOUT = Opt.pick(ITEM_COOLDOWNS, "ic.layout", "Layout", new String[]{"List", "Row"}, 0);
   static final Opt IC_BAR = Opt.bool(ITEM_COOLDOWNS, "ic.bar", "Show bars", true);
   static final Opt IC_TEXT = Opt.bool(ITEM_COOLDOWNS, "ic.text", "Show seconds left", true);
   static final Opt IC_ANY = Opt.bool(ITEM_COOLDOWNS, "ic.any", "Any item in your hotbar", true)
      .desc("Besides pearls, chorus fruit, wind charges, shields and goat horns, show anything in your hotbar that is cooling down.");
   static final Opt IC_SOUND = Opt.bool(ITEM_COOLDOWNS, "ic.sound", "Ping when ready", false);
   static final Opt IC_BG = Opt.bool(ITEM_COOLDOWNS, "ic.bg", "Background", true);

   // ---- Combat Timer
   static final Opt CT_TIMEOUT = Opt.num(COMBAT_TIMER, "ct.timeout", "Combat lasts", 5, 60, 15).fmt(v -> v + "s")
      .desc("How long after the last hit you still count as in combat.");
   static final Opt CT_SHOW = Opt.pick(COMBAT_TIMER, "ct.show", "Show", new String[]{"Time since last hit", "Time until safe"}, 0);
   static final Opt CT_HIDE = Opt.bool(COMBAT_TIMER, "ct.hide", "Hide out of combat", true);
   static final Opt CT_BAR = Opt.bool(COMBAT_TIMER, "ct.bar", "Show bar", true);
   static final Opt CT_TAKEN = Opt.bool(COMBAT_TIMER, "ct.taken", "Count hits you take", true);

   // ---- Lag Spike Meter
   static final Opt LAG_LIMIT = Opt.num(LAG_METER, "lag.limit", "Freeze after", 500, 5000, 1500).fmt(v -> v + " ms")
      .desc("How long without any packet from the server counts as a freeze.");
   static final Opt LAG_GRAPH = Opt.bool(LAG_METER, "lag.graph", "Show graph", true);
   static final Opt LAG_PING = Opt.bool(LAG_METER, "lag.ping", "Show ping", true);
   static final Opt LAG_ONLY = Opt.bool(LAG_METER, "lag.only", "Only show while lagging", false);
   static final Opt LAG_SOUND = Opt.bool(LAG_METER, "lag.sound", "Sound on freeze", false);

   // ---- Nether Coords
   static final Opt NC_Y = Opt.bool(NETHER_COORDS, "nc.y", "Show Y", false);
   static final Opt NC_OWN = Opt.bool(NETHER_COORDS, "nc.own", "Show your coords too", false);
   static final Opt NC_DEC = Opt.bool(NETHER_COORDS, "nc.dec", "Decimals", false);
   static final Opt NC_END = Opt.bool(NETHER_COORDS, "nc.end", "Hide in the End", true);

   // ---- Weather HUD
   static final Opt WX_MOON = Opt.bool(WEATHER, "wx.moon", "Show moon phase", true);
   static final Opt WX_ICON = Opt.bool(WEATHER, "wx.icon", "Icons", true);
   static final Opt WX_STRENGTH = Opt.bool(WEATHER, "wx.strength", "Rain strength", false);
   static final Opt WX_NIGHT = Opt.bool(WEATHER, "wx.night", "Moon only at night", false);

   // ---- Hunger Timer
   static final Opt HG_MODE = Opt.pick(HUNGER, "hg.mode", "Count down to", new String[]{"Next food point", "Next drop (saturation first)"}, 0);
   static final Opt HG_SAT = Opt.bool(HUNGER, "hg.sat", "Show saturation", true);
   static final Opt HG_BAR = Opt.bool(HUNGER, "hg.bar", "Show exhaustion bar", true);

   static final Pos P_ITEMS = pos("Item Cooldowns", ITEM_COOLDOWNS, -6, 116, MoreHud::itemsW, MoreHud::itemsH).popup();
   static final Pos P_COMBAT = pos("Combat Timer", COMBAT_TIMER, -6, 92, MoreHud::combatW, () -> 18).popup();
   static final Pos P_LAG = pos("Lag Spike Meter", LAG_METER, -6, 40, () -> 112, MoreHud::lagH);
   static final Pos P_NETHER = pos("Nether Coords", NETHER_COORDS, 10, 156, MoreHud::netherW, MoreHud::netherH);
   static final Pos P_WEATHER = pos("Weather HUD", WEATHER, 10, 178, MoreHud::weatherW, () -> 18)
      .room(() -> MinecraftClient.getInstance().textRenderer.getWidth("Thunder  ·  Waxing Crescent") + 24);
   static final Pos P_HUNGER = pos("Hunger Timer", HUNGER, -6, 200, MoreHud::hungerW, () -> 18);

   static void init() {
      try {
         net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> {
            if (player == MinecraftClient.getInstance().player) exhaust(0.005F);
         });
      } catch (Throwable ignored) {
      }
   }

   private static int ticks;

   static void tick(MinecraftClient mc) {
      ticks++;
      if (mc.player == null || mc.world == null) {
         resetWorld();
         return;
      }
      tickHurt(mc);
      if (on[ITEM_COOLDOWNS]) tickCooldowns(mc);
      tickLag(mc);
      if (on[HUNGER]) tickHunger(mc);
   }

   private static void resetWorld() {
      cooldowns.clear();
      lastHit = 0L;
      hungerFood = -1;
   }

   static void onAttack(Entity target) {
      lastHit = now();
      exhaust(0.1F);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
      float delta = mc.getRenderTickCounter().getTickProgress(true);
      if (on[COOLDOWN_RING] && !editor && mc.options.getPerspective().isFirstPerson())
         drawRing(ctx, mc, delta, ctx.getScaledWindowWidth() / 2.0F, ctx.getScaledWindowHeight() / 2.0F, -1.0F);
      if (on[ITEM_COOLDOWNS]) drawCooldowns(ctx, mc, delta, editor);
      if (on[COMBAT_TIMER]) drawCombat(ctx, mc, editor);
      if (on[LAG_METER]) drawLag(ctx, mc, editor);
      if (on[NETHER_COORDS]) drawNether(ctx, mc, editor);
      if (on[WEATHER]) drawWeather(ctx, mc, delta);
      if (on[HUNGER]) drawHunger(ctx, mc, editor);
   }

   /** Height of the settings-page preview row; 0 when the module has none here. */
   static int previewHeight(int module) {
      return switch (module) {
         case COOLDOWN_RING -> 64;
         case ITEM_COOLDOWNS, COMBAT_TIMER, LAG_METER, NETHER_COORDS, WEATHER, HUNGER -> {
            Pos p = posOf(module);
            yield p == null ? 0 : Math.max(36, p.height() + 18);
         }
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      float delta = mc.getRenderTickCounter().getTickProgress(true);
      if (module == COOLDOWN_RING) {
         // A slow repeating swing so every style shows filling up
         float p = Math.min(1.0F, (now() % 1700L) / 1300.0F);
         ctx.fill(x + w / 2, y + h / 2 - 3, x + w / 2 + 1, y + h / 2 + 4, 0xC0FFFFFF);
         ctx.fill(x + w / 2 - 3, y + h / 2, x + w / 2 + 4, y + h / 2 + 1, 0xC0FFFFFF);
         drawRing(ctx, mc, delta, x + w / 2.0F, y + h / 2.0F, p);
         return;
      }
      Pos p = posOf(module);
      if (p == null) return;
      previewScale = 1.0F;
      previewX = x + (w - p.width()) / 2.0F;
      previewY = y + (h - p.height()) / 2.0F;
      switch (module) {
         case ITEM_COOLDOWNS -> drawCooldowns(ctx, mc, delta, true);
         case COMBAT_TIMER -> drawCombat(ctx, mc, true);
         case LAG_METER -> drawLag(ctx, mc, true);
         case NETHER_COORDS -> drawNether(ctx, mc, true);
         case WEATHER -> drawWeather(ctx, mc, delta);
         case HUNGER -> drawHunger(ctx, mc, true);
         default -> {
         }
      }
   }

   // ================================================================ Cooldown Ring

   private static boolean ringWasFull = true;
   private static long ringFullAt;

   /** forced in 0..1 draws that charge instead of the real one (the settings preview). */
   private static void drawRing(DrawContext ctx, MinecraftClient mc, float delta, float cx, float cy, float forced) {
      float p = forced >= 0.0F ? forced : Math.max(0.0F, Math.min(1.0F, mc.player.getAttackCooldownProgress(delta)));
      boolean full = p >= 1.0F;
      if (full && !ringWasFull) ringFullAt = now();
      ringWasFull = full;
      float flash = RING_FLASH.b() ? Math.max(0.0F, 1.0F - (now() - ringFullAt) / 300.0F) : 0.0F;
      if (full && RING_HIDE.b() && flash <= 0.0F) return;
      float a = RING_ALPHA.i() / 100.0F;
      int col = switch (RING_MODE.i()) {
         case 1 -> RING_COLOR.argb();
         case 2 -> mix(0xFFFF4040, 0xFF40FF70, p);
         default -> theme();
      };
      if (flash > 0.0F) col = mix(col, 0xFFFFFFFF, flash);
      col = alpha(col, a);
      int track = alpha(0xFF000000, a * 0.45F);
      float r = RING_RADIUS.i() + (flash > 0.0F ? flash * 2.0F : 0.0F), t = RING_THICK.f();
      switch (RING_STYLE.i()) {
         case 1 -> {
            if (RING_TRACK.b()) ring(ctx, cx, cy, r, t, 0.0F, 1.0F, track);
            ring(ctx, cx, cy, r, t, 0.5F - p * 0.5F, 0.5F, col);
            ring(ctx, cx, cy, r, t, 0.5F, 0.5F + p * 0.5F, col);
         }
         case 2 -> {
            int n = 12;
            for (int k = 0; k < n; k++) {
               double ang = k / (double)n * Math.PI * 2.0;
               float px = cx + (float)Math.sin(ang) * r, py = cy - (float)Math.cos(ang) * r;
               boolean lit = (k + 1) / (float)n <= p + 0.001F;
               if (lit || RING_TRACK.b()) disc(ctx, px, py, Math.max(0.6F, t * 0.75F), lit ? col : track);
            }
         }
         case 3 -> {
            int w = Math.round(r * 2.0F), h = Math.max(1, Math.round(t));
            int x0 = Math.round(cx - r), y0 = Math.round(cy + r * 0.6F + 4.0F);
            if (RING_TRACK.b()) ctx.fill(x0, y0, x0 + w, y0 + h, track);
            ctx.fill(x0, y0, x0 + Math.round(w * p), y0 + h, col);
         }
         default -> {
            if (RING_TRACK.b()) ring(ctx, cx, cy, r, t, 0.0F, 1.0F, track);
            ring(ctx, cx, cy, r, t, 0.0F, p, col);
         }
      }
   }

   // ================================================================ Item Cooldowns

   private static final class Cd {
      final ItemStack icon;
      final int t0;
      final float p0;
      float p;
      int total;

      Cd(ItemStack icon, int t0, float p0, int total) {
         this.icon = icon;
         this.t0 = t0;
         this.p0 = p0;
         this.p = p0;
         this.total = total;
      }

      double secondsLeft() {
         return this.p * this.total / 20.0;
      }
   }

   private static final Map<Identifier, Cd> cooldowns = new LinkedHashMap<>();
   private static ItemStack[] fixed;

   private static ItemStack[] fixed() {
      if (fixed == null) {
         fixed = new ItemStack[]{Items.ENDER_PEARL.getDefaultStack(), Items.CHORUS_FRUIT.getDefaultStack(), Items.WIND_CHARGE.getDefaultStack(),
            Items.SHIELD.getDefaultStack(), Items.GOAT_HORN.getDefaultStack()};
      }
      return fixed;
   }

   /** A guess before two readings give the real length. */
   private static int defaultTicks(ItemStack s) {
      if (s.isOf(Items.ENDER_PEARL) || s.isOf(Items.CHORUS_FRUIT)) return 20;
      if (s.isOf(Items.WIND_CHARGE)) return 10;
      if (s.isOf(Items.SHIELD)) return 100;
      if (s.isOf(Items.GOAT_HORN)) return 140;
      return 20;
   }

   private static void tickCooldowns(MinecraftClient mc) {
      ItemCooldownManager m = mc.player.getItemCooldownManager();
      List<ItemStack> look = new ArrayList<>(List.of(fixed()));
      if (IC_ANY.b()) {
         for (int k = 0; k < 9; k++) look.add(mc.player.getInventory().getStack(k));
         look.add(mc.player.getOffHandStack());
      }
      java.util.Set<Identifier> seen = new java.util.HashSet<>();
      for (ItemStack s : look) {
         if (s == null || s.isEmpty() || !m.isCoolingDown(s)) continue;
         Identifier g = m.getGroup(s);
         if (g == null || !seen.add(g)) continue;
         float p = m.getCooldownProgress(s, 0.0F);
         Cd c = cooldowns.get(g);
         if (c == null || p > c.p + 0.05F) {
            c = new Cd(s.copyWithCount(1), ticks, p, defaultTicks(s));
            cooldowns.put(g, c);
         }
         c.p = p;
         int el = ticks - c.t0;
         if (el >= 2 && c.p0 - p > 0.02F) c.total = Math.max(1, Math.round(el / (c.p0 - p)));
      }
      boolean ended = cooldowns.keySet().removeIf(g -> !seen.contains(g));
      if (ended && IC_SOUND.b()) sound("block.note_block.pling", 1.6F, 0.6F);
   }

   private static List<Cd> shownCooldowns(boolean editor) {
      List<Cd> l = new ArrayList<>(cooldowns.values());
      if (l.isEmpty() && editor) {
         Cd a = new Cd(Items.ENDER_PEARL.getDefaultStack(), 0, 0.6F, 20);
         Cd b = new Cd(Items.WIND_CHARGE.getDefaultStack(), 0, 0.3F, 10);
         l.add(a);
         l.add(b);
      }
      return l;
   }

   private static int itemsW() {
      int n = Math.max(1, shownCooldowns(true).size());
      return IC_LAYOUT.i() == 1 ? n * 24 + 4 : (IC_TEXT.b() || IC_BAR.b() ? 62 : 22);
   }

   private static int itemsH() {
      int n = Math.max(1, shownCooldowns(true).size());
      return IC_LAYOUT.i() == 1 ? (IC_TEXT.b() ? 34 : 26) : n * 18 + 4;
   }

   private static void drawCooldowns(DrawContext ctx, MinecraftClient mc, float delta, boolean editor) {
      List<Cd> l = shownCooldowns(editor);
      if (l.isEmpty()) return;
      ItemCooldownManager m = mc.player.getItemCooldownManager();
      at(ctx, P_ITEMS);
      int w = itemsW(), h = itemsH();
      if (IC_BG.b()) panel(ctx, w, h);
      int col = theme();
      for (int k = 0; k < l.size(); k++) {
         Cd c = l.get(k);
         float p = cooldowns.containsValue(c) ? Math.max(0.0F, m.getCooldownProgress(c.icon, delta)) : c.p;
         String t = secs(p * c.total / 20.0);
         if (IC_LAYOUT.i() == 1) {
            int x = 2 + k * 24;
            ctx.drawItem(c.icon, x + 4, 3);
            if (IC_BAR.b()) {
               ctx.fill(x + 2, 21, x + 22, 23, 0x80000000);
               ctx.fill(x + 2, 21, x + 2 + Math.round(20 * p), 23, col);
            }
            if (IC_TEXT.b()) {
               ctx.getMatrices().pushMatrix();
               ctx.getMatrices().translate(x + 12, 25);
               ctx.getMatrices().scale(0.75F, 0.75F);
               ctx.drawCenteredTextWithShadow(mc.textRenderer, t, 0, 0, -1);
               ctx.getMatrices().popMatrix();
            }
         } else {
            int y = 2 + k * 18;
            ctx.drawItem(c.icon, 3, y + 1);
            if (IC_TEXT.b()) ctx.drawTextWithShadow(mc.textRenderer, t, 22, y + 3, -1);
            if (IC_BAR.b()) {
               ctx.fill(22, y + 13, w - 4, y + 15, 0x80000000);
               ctx.fill(22, y + 13, 22 + Math.round((w - 26) * p), y + 15, col);
            }
         }
      }
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Combat Timer

   static long lastHit, lastHurt;
   private static int prevHurtTime;

   private static void tickHurt(MinecraftClient mc) {
      int ht = mc.player.hurtTime;
      if (ht > prevHurtTime && ht > 0) {
         lastHurt = now();
         exhaust(0.1F);
      }
      prevHurtTime = ht;
   }

   private static long lastCombat() {
      return CT_TAKEN.b() ? Math.max(lastHit, lastHurt) : lastHit;
   }

   private static String combatText(boolean editor) {
      long last = lastCombat();
      double since = last == 0L ? 1.0E9 : (now() - last) / 1000.0;
      double limit = CT_TIMEOUT.i();
      if (since >= limit) return editor || !CT_HIDE.b() ? "Out of combat" : null;
      return CT_SHOW.i() == 1 ? "Safe in " + secs(limit - since) : "Combat " + secs(since);
   }

   private static int combatW() {
      String t = combatText(true);
      return boxWidth(t == null ? "Combat 00.0s" : t.length() < 12 ? "Combat 00.0s" : t);
   }

   private static void drawCombat(DrawContext ctx, MinecraftClient mc, boolean editor) {
      String t = combatText(editor);
      if (t == null) return;
      long last = lastCombat();
      double since = last == 0L ? 1.0E9 : (now() - last) / 1000.0;
      float left = (float)Math.max(0.0, 1.0 - since / CT_TIMEOUT.i());
      at(ctx, P_COMBAT);
      int w = combatW();
      panel(ctx, w, 18);
      int col = left <= 0.0F ? 0xFF80FF90 : mix(0xFFFFE060, 0xFFFF5050, left);
      ctx.drawTextWithShadow(mc.textRenderer, t, 5, 5, col);
      if (CT_BAR.b() && left > 0.0F) ctx.fill(1, 15, 1 + Math.round((w - 2) * left), 17, alpha(col, 0.8F));
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Lag Spike Meter

   private static final int SAMPLES = 56;
   private static final int[] gaps = new int[SAMPLES];
   private static final int[] pings = new int[SAMPLES];
   private static int sampleAt, windowGap, freezes;
   private static boolean frozen;
   private static long freezeStart;

   private static int gapMs() {
      long t = PacketClock.lastNanos;
      return t == 0L ? 0 : (int)Math.min(60000L, (System.nanoTime() - t) / 1000000L);
   }

   private static int ping(MinecraftClient mc) {
      if (mc.getNetworkHandler() == null || mc.player == null) return 0;
      PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
      return e == null ? 0 : e.getLatency();
   }

   private static void tickLag(MinecraftClient mc) {
      if (!on[LAG_METER]) return;
      if (mc.isPaused()) {
         // A paused single-player world sends nothing: not a freeze
         PacketClock.lastNanos = System.nanoTime();
         frozen = false;
         return;
      }
      int gap = gapMs();
      windowGap = Math.max(windowGap, gap);
      boolean nowFrozen = gap >= LAG_LIMIT.i();
      if (nowFrozen && !frozen) {
         freezes++;
         freezeStart = now() - gap;
         if (LAG_SOUND.b()) sound("block.note_block.bass", 0.6F, 0.8F);
      }
      frozen = nowFrozen;
      if (ticks % 10 == 0) {
         gaps[sampleAt] = windowGap;
         pings[sampleAt] = ping(mc);
         sampleAt = (sampleAt + 1) % SAMPLES;
         windowGap = 0;
      }
   }

   private static int avgPing() {
      int s = 0, n = 0;
      for (int p : pings) {
         if (p > 0) {
            s += p;
            n++;
         }
      }
      return n == 0 ? 0 : s / n;
   }

   private static int lagH() {
      return LAG_GRAPH.b() ? 40 : 18;
   }

   private static void drawLag(DrawContext ctx, MinecraftClient mc, boolean editor) {
      int ping = ping(mc), avg = avgPing();
      boolean spike = avg > 0 && ping > avg * 1.8F && ping > avg + 60;
      if (LAG_ONLY.b() && !frozen && !spike && !editor) return;
      at(ctx, P_LAG);
      int w = 112, h = lagH();
      panel(ctx, w, h);
      String t;
      int col;
      if (frozen) {
         t = "Freeze " + secs((now() - freezeStart) / 1000.0);
         col = 0xFFFF5050;
      } else if (spike) {
         t = "Ping spike " + ping + "ms";
         col = 0xFFFFB040;
      } else {
         t = LAG_PING.b() ? "Ping " + ping + "ms" : "Connection OK";
         col = 0xFF90FFA0;
      }
      ctx.drawTextWithShadow(mc.textRenderer, t, 5, 5, col);
      if (freezes > 0) {
         String f = freezes + (freezes == 1 ? " freeze" : " freezes");
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(w - 5 - mc.textRenderer.getWidth(f) * 0.75F, 6.5F);
         ctx.getMatrices().scale(0.75F, 0.75F);
         ctx.drawTextWithShadow(mc.textRenderer, f, 0, 0, 0xFFAAAAAA);
         ctx.getMatrices().popMatrix();
      }
      if (LAG_GRAPH.b()) {
         int gx = 5, gy = 18, gw = w - 10, gh = 18;
         ctx.fill(gx, gy, gx + gw, gy + gh, 0x40000000);
         int limit = LAG_LIMIT.i();
         int bw = Math.max(1, gw / SAMPLES);
         for (int k = 0; k < SAMPLES; k++) {
            int idx = (sampleAt + k) % SAMPLES;
            int g = gaps[idx];
            float f = Math.min(1.0F, g / (float)(limit * 1.5F));
            int bh = Math.max(1, Math.round(gh * f));
            int c = g >= limit ? 0xFFFF5050 : g >= limit / 2 ? 0xFFFFB040 : alpha(theme(), 0.85F);
            int x = gx + k * bw;
            ctx.fill(x, gy + gh - bh, x + bw, gy + gh, c);
         }
         int ly = gy + gh - Math.round(gh / 1.5F);
         ctx.fill(gx, ly, gx + gw, ly + 1, 0x60FF5050);
      }
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Nether Coords

   private static String[] netherLines(MinecraftClient mc, boolean editor) {
      if (mc.player == null) return null;
      var dim = mc.world.getRegistryKey();
      boolean nether = dim == World.NETHER;
      boolean over = dim == World.OVERWORLD;
      if (!nether && !over) {
         if (NC_END.b() && !editor) return null;
         return new String[]{"No matching spot here"};
      }
      double f = nether ? 8.0 : 0.125;
      double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
      String other = (nether ? "Overworld " : "Nether ") + fmt(x * f) + (NC_Y.b() ? ", " + fmt(y) : "") + ", " + fmt(z * f);
      if (!NC_OWN.b()) return new String[]{other};
      String own = (nether ? "Nether " : "Overworld ") + fmt(x) + (NC_Y.b() ? ", " + fmt(y) : "") + ", " + fmt(z);
      return new String[]{other, own};
   }

   private static String fmt(double v) {
      return NC_DEC.b() ? String.format(java.util.Locale.ROOT, "%.1f", v) : String.valueOf((int)Math.floor(v));
   }

   private static int netherW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null) return 110;
      String[] l = netherLines(mc, true);
      int w = 60;
      if (l != null) for (String s : l) w = Math.max(w, mc.textRenderer.getWidth(s) + 10);
      return w;
   }

   private static int netherH() {
      return NC_OWN.b() ? 28 : 18;
   }

   private static void drawNether(DrawContext ctx, MinecraftClient mc, boolean editor) {
      String[] l = netherLines(mc, editor);
      if (l == null) return;
      boolean nether = mc.world.getRegistryKey() == World.NETHER;
      at(ctx, P_NETHER);
      int w = netherW();
      panel(ctx, w, l.length == 1 ? 18 : 28);
      ctx.drawTextWithShadow(mc.textRenderer, l[0], 5, 5, nether ? 0xFF90FFA0 : 0xFFFF7A5A);
      if (l.length > 1) ctx.drawTextWithShadow(mc.textRenderer, l[1], 5, 16, 0xFFBBBBBB);
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Weather HUD

   private static final String[] MOON = {"Full Moon", "Waning Gibbous", "Last Quarter", "Waning Crescent", "New Moon", "Waxing Crescent",
      "First Quarter", "Waxing Gibbous"};

   private static int moonPhase(World w) {
      return (int)Math.floorMod(w.getTimeOfDay() / 24000L, 8L);
   }

   private static boolean night(World w) {
      long t = Math.floorMod(w.getTimeOfDay(), 24000L);
      return t >= 12542L && t <= 23459L;
   }

   private static String weatherText(MinecraftClient mc, float delta) {
      World w = mc.world;
      if (w == null) return "Clear";
      String s;
      if (!w.getDimension().hasSkyLight() || w.getRegistryKey() == World.END) s = "No weather here";
      else if (w.isThundering()) s = "Thunder";
      else if (w.isRaining()) s = mc.player != null && w.getBiome(mc.player.getBlockPos()).value().getPrecipitation(mc.player.getBlockPos(), w.getSeaLevel())
            == net.minecraft.world.biome.Biome.Precipitation.SNOW ? "Snow" : "Rain";
      else s = "Clear";
      if (WX_STRENGTH.b() && w.isRaining()) s += " " + Math.round(w.getRainGradient(delta) * 100.0F) + "%";
      if (WX_MOON.b() && w.getRegistryKey() == World.OVERWORLD && (!WX_NIGHT.b() || night(w))) s += "  ·  " + MOON[moonPhase(w)];
      return s;
   }

   private static int weatherW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      String t = mc.world == null ? "Clear  ·  Waxing Gibbous" : weatherText(mc, 0.0F);
      return mc.textRenderer.getWidth(t) + 10 + (WX_ICON.b() ? 14 : 0);
   }

   private static void drawWeather(DrawContext ctx, MinecraftClient mc, float delta) {
      String t = weatherText(mc, delta);
      at(ctx, P_WEATHER);
      int w = weatherW();
      panel(ctx, w, 18);
      int tx = 5;
      if (WX_ICON.b()) {
         drawWeatherIcon(ctx, 4, 3, mc.world);
         tx += 14;
      }
      ctx.drawTextWithShadow(mc.textRenderer, t, tx, 5, -1);
      VoidCyanClient.resetScale(ctx);
   }

   /** A 12x12 icon: sun, cloud with rain, a bolt, or the moon as it looks tonight. */
   private static void drawWeatherIcon(DrawContext ctx, int x, int y, World w) {
      long ms = now();
      if (w.isThundering()) {
         cloud(ctx, x, y, 0xFF8890A0);
         boolean lit = ms / 120 % 9 == 0;
         int c = lit ? 0xFFFFFFFF : 0xFFFFE040;
         ctx.fill(x + 6, y + 6, x + 8, y + 8, c);
         ctx.fill(x + 5, y + 8, x + 7, y + 10, c);
         ctx.fill(x + 4, y + 10, x + 6, y + 12, c);
      } else if (w.isRaining()) {
         cloud(ctx, x, y, 0xFFB8C0CC);
         int off = (int)(ms / 90 % 4);
         for (int k = 0; k < 3; k++) {
            int dx = x + 2 + k * 4, dy = y + 7 + (off + k) % 4;
            ctx.fill(dx, dy, dx + 1, dy + 2, 0xFF60A8FF);
         }
      } else if (w.getRegistryKey() == World.OVERWORLD && night(w)) {
         int ph = moonPhase(w);
         moon(ctx, x + 6.0F, y + 6.0F, ph);
      } else {
         float pulse = (float)(Math.sin(ms / 400.0) * 0.5 + 0.5);
         disc(ctx, x + 6.0F, y + 6.0F, 3.2F + pulse * 0.4F, 0xFFFFD040);
         for (int k = 0; k < 8; k++) {
            double a = k / 8.0 * Math.PI * 2.0 + ms / 3000.0;
            disc(ctx, x + 6.0F + (float)Math.sin(a) * 5.3F, y + 6.0F - (float)Math.cos(a) * 5.3F, 0.7F, 0xFFFFC030);
         }
      }
   }

   private static void cloud(DrawContext ctx, int x, int y, int c) {
      disc(ctx, x + 4.0F, y + 5.0F, 2.6F, c);
      disc(ctx, x + 7.0F, y + 3.8F, 3.2F, c);
      disc(ctx, x + 9.5F, y + 5.4F, 2.3F, c);
      ctx.fill(x + 2, y + 5, x + 11, y + 7, c);
   }

   /** The moon with the lit part for phase 0 (full) to 7. */
   private static void moon(DrawContext ctx, float cx, float cy, int phase) {
      disc(ctx, cx, cy, 4.6F, 0xFF303848);
      // Lit fraction: full at 0, new at 4; waning loses the right side first
      float lit = 1.0F - Math.abs(4 - phase) / 4.0F;
      lit = 1.0F - lit;
      if (lit <= 0.02F) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      float sf = (float)mc.getWindow().getScaleFactor();
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().scale(1.0F / sf, 1.0F / sf);
      float r = 4.6F * sf, x0 = cx * sf, y0 = cy * sf;
      boolean waxing = phase > 4;
      for (int dy = (int)-r; dy <= (int)r; dy++) {
         float half = (float)Math.sqrt(Math.max(0.0F, r * r - dy * dy));
         float edge = half * (1.0F - 2.0F * lit);
         int a, b;
         if (waxing || phase == 0) {
            a = Math.round(x0 + edge);
            b = Math.round(x0 + half);
         } else {
            a = Math.round(x0 - half);
            b = Math.round(x0 - edge);
         }
         if (b > a) ctx.fill(a, Math.round(y0) + dy, b, Math.round(y0) + dy + 1, 0xFFEFF2FF);
      }
      ctx.getMatrices().popMatrix();
   }

   // ================================================================ Hunger Timer

   private static float exhaustion;
   private static int hungerFood = -1;
   private static float hungerSat, hungerHealth;
   private static boolean wasOnGround;
   private static net.minecraft.util.math.Vec3d lastPos;
   /** Exhaustion added in each of the last 30 seconds. */
   private static final float[] perSecond = new float[30];
   private static int secondAt, secondsSeen;
   private static float thisSecond;

   static void exhaust(float e) {
      exhaustion += e;
      thisSecond += e;
   }

   private static void tickHunger(MinecraftClient mc) {
      var p = mc.player;
      var hm = p.getHungerManager();
      int food = hm.getFoodLevel();
      float sat = hm.getSaturationLevel();
      if (hungerFood < 0) {
         hungerFood = food;
         hungerSat = sat;
         hungerHealth = p.getHealth();
         lastPos = p.getEntityPos();
         wasOnGround = p.isOnGround();
      }
      // A drop from exhaustion: start counting again from zero
      if (food < hungerFood || sat < hungerSat - 0.01F) exhaustion = 0.0F;
      float hp = p.getHealth();
      if (hp > hungerHealth && food >= 18) exhaust((hp - hungerHealth) * 6.0F);
      hungerFood = food;
      hungerSat = sat;
      hungerHealth = hp;

      net.minecraft.util.math.Vec3d pos = p.getEntityPos();
      double dx = pos.x - lastPos.x, dy = pos.y - lastPos.y, dz = pos.z - lastPos.z;
      lastPos = pos;
      double horiz = Math.sqrt(dx * dx + dz * dz);
      if (horiz < 5.0 && !p.hasVehicle() && !p.getAbilities().flying) {
         if (p.isSwimming() || p.isSubmergedInWater()) exhaust((float)(Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.01));
         else if (p.isTouchingWater()) exhaust((float)(horiz * 0.01));
         else if (p.isSprinting() && p.isOnGround()) exhaust((float)(horiz * 0.1));
      }
      boolean ground = p.isOnGround();
      if (wasOnGround && !ground && p.getVelocity().y > 0.2 && !p.isTouchingWater() && !p.isClimbing()) exhaust(p.isSprinting() ? 0.2F : 0.05F);
      wasOnGround = ground;
      StatusEffectInstance hunger = p.getStatusEffect(StatusEffects.HUNGER);
      if (hunger != null) exhaust(0.005F * (hunger.getAmplifier() + 1));

      if (ticks % 20 == 0) {
         perSecond[secondAt] = thisSecond;
         secondAt = (secondAt + 1) % perSecond.length;
         secondsSeen = Math.min(perSecond.length, secondsSeen + 1);
         thisSecond = 0.0F;
      }
   }

   /** Exhaustion per second over the last half minute. */
   private static float rate() {
      if (secondsSeen == 0) return 0.0F;
      float s = 0.0F;
      for (float v : perSecond) s += v;
      return s / secondsSeen;
   }

   private static String hungerText(MinecraftClient mc, boolean editor) {
      if (mc.player == null || mc.world == null) return "Hunger ~1m 20s";
      if (mc.world.getDifficulty() == Difficulty.PEACEFUL) return "Hunger: none (peaceful)";
      if (mc.player.getAbilities().creativeMode) return "Hunger: none (creative)";
      var hm = mc.player.getHungerManager();
      float sat = hm.getSaturationLevel();
      String tail = HG_SAT.b() ? "  ·  Sat " + String.format(java.util.Locale.ROOT, "%.1f", sat) : "";
      if (hm.getFoodLevel() <= 0) return "Starving" + tail;
      float r = rate();
      if (r < 0.0008F) return (editor ? "Hunger ~1m 20s" : "Hunger: idle") + tail;
      float need = Math.max(0.0F, 4.0F - exhaustion);
      if (HG_MODE.i() == 0 && sat > 0.0F) need += 4.0F * (float)Math.ceil(sat - 0.0001F);
      return "Hunger ~" + secs(need / r) + tail;
   }

   private static int hungerW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.textRenderer.getWidth(hungerText(mc, true)) + 10;
   }

   private static void drawHunger(DrawContext ctx, MinecraftClient mc, boolean editor) {
      String t = hungerText(mc, editor);
      at(ctx, P_HUNGER);
      int w = hungerW();
      panel(ctx, w, 18);
      ctx.drawTextWithShadow(mc.textRenderer, t, 5, 5, 0xFFFFD58A);
      if (HG_BAR.b()) {
         float f = Math.max(0.0F, Math.min(1.0F, exhaustion / 4.0F));
         ctx.fill(1, 15, 1 + Math.round((w - 2) * f), 17, 0xC0D08A3A);
      }
      VoidCyanClient.resetScale(ctx);
   }
}
