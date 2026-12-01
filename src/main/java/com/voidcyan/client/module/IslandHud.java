package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.GuiStyle;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;

/**
 * Dynamic Island: a black pill at the top of the screen with the logo, clock, ping, FPS, modules on, CPS, RAM and
 * server. When a module is turned on or off it grows into a card showing which one, then shrinks back.
 * Live activities take over the pill while they last: zooming (with the zoom level), freelook (where you're looking),
 * sharing your outfit, and short cards for kills, your totem pops and VoidCyan players showing up.
 */
public final class IslandHud {
   public static boolean enabled = false;
   public static boolean showTime = true, showPing = true, showFps = true, showModules = true, showCps = true, showMemory = true, showServer = true;
   public static boolean showCoords = false;
   public static boolean popups = true;
   public static boolean clock24 = true;
   public static float scale = 1.0F;
   public static int offsetY = 4;

   private static final long POP_MS = 1900L;
   private static boolean[] lastStates;
   private static long armedAt;
   private static String popName = "";
   private static boolean popOn;
   private static long popAt = -POP_MS;
   private static float curW = -1.0F, curH = 20.0F, popK;
   private static long lastNanos;
   private static int onCount, totalCount;

   /** An activity card: icon, two lines, and a level bar when progress >= 0. */
   private record Act(String title, String sub, int icon, float progress) {
   }

   private static final long ACT_MS = 2600L;
   private static Act timed, lastAct;
   private static long actAt = -ACT_MS;
   private static float actK;

   private IslandHud() {
   }

   /** Called by the GUIs right after they toggle a module, so the island reacts even before the next poll. */
   public static void moduleToggled(String name, boolean on) {
      if (!enabled || !popups) return;
      popName = name;
      popOn = on;
      popAt = System.currentTimeMillis();
   }

   /** A short card (kill, totem pop, a VoidCyan player nearby...). */
   public static void activity(String title, String sub, int icon) {
      if (!enabled || !popups) return;
      timed = new Act(title, sub, icon, -1.0F);
      actAt = System.currentTimeMillis();
   }

   /** What's going on right now that the island should show, or null. */
   private static Act live(MinecraftClient client) {
      if (VoidCyanClient.isZoomEnabled && VoidCyanClient.currentZoomMultiplier > 1.01) {
         double m = VoidCyanClient.currentZoomMultiplier;
         float p = (float)(Math.log(m) / Math.log(Math.max(2.0, VoidCyanClient.zoomLevel)));
         return new Act("Zoom", String.format(java.util.Locale.ROOT, "%.1fx", m), com.voidcyan.client.screen.VcIcons.SEARCH, Math.min(1.0F, p));
      }
      if (VoidCyanClient.isFreelookEnabled && VoidCyanClient.freelookActive && client.player != null) {
         float off = net.minecraft.util.math.MathHelper.wrapDegrees(VoidCyanClient.freelookYaw - client.player.getYaw());
         int deg = Math.round(Math.abs(off));
         return new Act("Freelook", deg < 3 ? "Looking ahead" : deg + "° " + (off < 0 ? "left" : "right") + (deg > 135 ? " (behind)" : ""),
            com.voidcyan.client.screen.VcIcons.CAMERA, -1.0F);
      }
      if (com.voidcyan.client.cosmetic.CosmeticSync.sending()) {
         int n = com.voidcyan.client.cosmetic.CosmeticSync.nearbyUsers();
         return new Act("Sharing your outfit", "with " + n + " VoidCyan player" + (n == 1 ? "" : "s"), com.voidcyan.client.screen.VcIcons.SHIRT, -1.0F);
      }
      return null;
   }

   /** Watches every module the ArrayList knows about, so keybind toggles show up too. */
   private static void poll() {
      List<ArrayListManager.ModuleEntry> mods = ArrayListManager.entries();
      long now = System.currentTimeMillis();
      if (lastStates == null || lastStates.length != mods.size()) {
         lastStates = new boolean[mods.size()];
         for (int i = 0; i < mods.size(); i++) lastStates[i] = mods.get(i).isEnabled.get();
         armedAt = now;
      }
      int on = 0;
      for (int i = 0; i < mods.size(); i++) {
         boolean cur = mods.get(i).isEnabled.get();
         if (cur) on++;
         if (cur != lastStates[i]) {
            lastStates[i] = cur;
            // Ignore the burst of changes while the config loads / a world opens
            boolean same = mods.get(i).name.equals(popName) && cur == popOn && now - popAt < 300L;
            if (now - armedAt > 1500L && popups && !same) {
               popName = mods.get(i).name;
               popOn = cur;
               popAt = now;
            }
         }
      }
      onCount = on;
      totalCount = mods.size();
   }

   private record Part(String text, int color, int kind) {
   }

   private static final int TEXT = 0, BARS = 1, DOT = 2;

   public static void render(DrawContext c) {
      if (!enabled) {
         lastStates = null;
         return;
      }
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.getDebugHud().shouldShowDebugHud()) return;
      poll();
      TextRenderer tr = client.textRenderer;
      long nowN = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (nowN - lastNanos) / 1.0E9F);
      lastNanos = nowN;
      long now = System.currentTimeMillis();
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;

      // Compact contents
      List<Part> parts = new ArrayList<>();
      if (showTime) {
         LocalTime t = LocalTime.now();
         int h = clock24 ? t.getHour() : (t.getHour() + 11) % 12 + 1;
         parts.add(new Part(String.format("%d:%02d", h, t.getMinute()), 0xFFFFFF, TEXT));
      }
      if (showPing) {
         int ping = ping(client);
         int col = ping < 0 ? 0x9A9A9A : ping < 80 ? 0x5BE37D : ping < 160 ? 0xF0C040 : 0xFF5050;
         parts.add(new Part(String.valueOf(ping), col, BARS));
         parts.add(new Part(ping < 0 ? "--" : ping + "ms", col, TEXT));
      }
      if (showFps) parts.add(new Part(client.getCurrentFps() + " fps", 0xFFFFFF, TEXT));
      if (showModules) {
         parts.add(new Part("", primary, DOT));
         parts.add(new Part(onCount + " on", 0xFFFFFF, TEXT));
      }
      if (showCps) parts.add(new Part(cps() + " cps", 0xFFFFFF, TEXT));
      if (showMemory) {
         Runtime rt = Runtime.getRuntime();
         long used = rt.totalMemory() - rt.freeMemory();
         int pct = (int)(used * 100L / Math.max(1L, rt.maxMemory()));
         parts.add(new Part(pct + "% ram", pct < 70 ? 0xFFFFFF : pct < 88 ? 0xF0C040 : 0xFF5050, TEXT));
      }
      if (showCoords) {
         parts.add(new Part(client.player.getBlockX() + " " + client.player.getBlockY() + " " + client.player.getBlockZ(), 0xFFFFFF, TEXT));
      }
      if (showServer) parts.add(new Part(server(client), 0xB8B8C8, TEXT));

      int gap = 7;
      int contentW = 0;
      for (int i = 0; i < parts.size(); i++) {
         Part p = parts.get(i);
         contentW += p.kind() == BARS ? 9 : p.kind() == DOT ? 5 : tr.getWidth(p.text());
         if (i + 1 < parts.size()) contentW += p.kind() == TEXT ? gap : 3;
      }
      int logo = 14;
      int compactW = 6 + logo + (parts.isEmpty() ? 6 : 7 + contentW + 9);
      int compactH = 20;

      // Pop-up card while a module was just toggled
      boolean popping = popups && now - popAt < POP_MS;
      // Just the module name and a switch that flips (no "Enabled" / "Disabled" text)
      int popW = Math.max(compactW, 34 + tr.getWidth(popName) + 56);
      int popH = 34;
      Act act = now - actAt < ACT_MS ? timed : live(client);
      boolean acting = !popping && act != null;
      if (act != null) lastAct = act;
      int actW = act == null ? compactW
         : Math.max(compactW, 6 + 20 + 8 + Math.max(tr.getWidth(act.title()), tr.getWidth(act.sub())) + (act.progress() >= 0.0F ? 54 : 14));
      int actH = 30;
      int targetW = popping ? popW : acting ? actW : compactW;
      int targetH = popping ? popH : acting ? actH : compactH;
      float k = 1.0F - (float)Math.exp(-dt * 13.0F);
      if (curW < 0) curW = targetW;
      curW += (targetW - curW) * k;
      curH += (targetH - curH) * k;
      popK += ((popping ? 1.0F : 0.0F) - popK) * (1.0F - (float)Math.exp(-dt * (popping ? 10.0F : 16.0F)));
      actK += ((acting ? 1.0F : 0.0F) - actK) * (1.0F - (float)Math.exp(-dt * (acting ? 10.0F : 16.0F)));

      int sw = c.getScaledWindowWidth();
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(sw / 2.0F, offsetY);
      c.getMatrices().scale(scale, scale);
      int w = Math.round(curW), h = Math.round(curH);
      int x = -w / 2, y = 0;
      // Soft accent glow under the pill, stronger while popping
      float glowK = Math.max(popK, actK);
      GuiStyle.roundedRect(c, x - 2, y - 1, w + 4, h + 3, (h + 3) / 2, (int)(40 + 50 * glowK) << 24 | primary);
      GuiStyle.roundedRect(c, x, y, w, h, h / 2, 0xF2050507);
      GuiStyle.roundedOutline(c, x, y, w, h, h / 2, (int)(60 + 120 * glowK) << 24 | primary);

      float compactA = Math.max(0.0F, 1.0F - glowK * 2.2F);
      float actA = Math.max(0.0F, actK * 1.6F - 0.6F) * (1.0F - popK);
      if (actA > 0.02F && lastAct != null) {
         int a = (int)(actA * 255);
         int is = 20, ix = x + 5, iy = y + (h - is) / 2;
         GuiStyle.roundedRect(c, ix, iy, is, is, is / 2, a << 24 | GuiStyle.blend(0x14101C, primary, 0.45F));
         GuiStyle.roundedOutline(c, ix, iy, is, is, is / 2, (int)(a * 0.8F) << 24 | primary);
         GuiStyle.sidebarIcon(c, lastAct.icon(), ix + 5, iy + 5, 10, a << 24 | 0xFFFFFF);
         int tx = ix + is + 8;
         c.drawTextWithShadow(tr, lastAct.title(), tx, y + h / 2 - 9, a << 24 | 0xFFFFFF);
         c.drawTextWithShadow(tr, lastAct.sub(), tx, y + h / 2 + 1, a << 24 | 0xB8B8C8);
         if (lastAct.progress() >= 0.0F) {
            int bw = 40, bx = x + w - bw - 10, by = y + h / 2 - 2;
            GuiStyle.roundedRect(c, bx, by, bw, 4, 2, (a / 3) << 24 | 0xFFFFFF);
            GuiStyle.roundedRect(c, bx, by, Math.max(4, Math.round(bw * lastAct.progress())), 4, 2, a << 24 | primary);
         }
      }
      float popA = Math.max(0.0F, popK * 1.6F - 0.6F);
      if (compactA > 0.02F) {
         int a = (int)(compactA * 255);
         int lx = x + 4, ly = y + (h - logo) / 2;
         logoBadge(c, lx, ly, logo, primary, compactA);
         int cx = lx + logo + 7;
         int ty = y + (h - 8) / 2;
         for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            switch (p.kind()) {
               case BARS -> {
                  int ping = Integer.parseInt(p.text());
                  int lit = ping < 0 ? 0 : ping < 80 ? 4 : ping < 160 ? 3 : ping < 300 ? 2 : 1;
                  for (int b = 0; b < 4; b++) {
                     int bh = 2 + b * 2;
                     c.fill(cx + b * 2, ty + 8 - bh, cx + b * 2 + 1, ty + 8, (b < lit ? a : a / 4) << 24 | p.color());
                  }
                  cx += 9 + 3;
               }
               case DOT -> {
                  float pulse = 0.6F + 0.4F * (float)Math.sin(now / 300.0);
                  GuiStyle.roundedRect(c, cx, ty + 2, 5, 5, 2, (int)(a * pulse) << 24 | p.color());
                  cx += 5 + 3;
               }
               default -> {
                  c.drawTextWithShadow(tr, p.text(), cx, ty, a << 24 | p.color());
                  cx += tr.getWidth(p.text());
                  if (i + 1 < parts.size()) {
                     cx += gap;
                     c.fill(cx - gap / 2 - 1, ty + 3, cx - gap / 2, ty + 5, (a / 3) << 24 | 0xFFFFFF);
                  }
               }
            }
         }
      }
      if (popA > 0.02F) {
         int a = (int)(popA * 255);
         int ls = 24;
         logoBadge(c, x + 5, y + (h - ls) / 2, ls, primary, popA);
         int tx = x + 5 + ls + 8;
         c.drawTextWithShadow(tr, popName, tx, y + h / 2 - 4, a << 24 | 0xFFFFFF);
         // Switch that flips as the card opens
         float flip = Math.min(1.0F, (now - popAt) / 260.0F);
         float knob = popOn ? flip : 1.0F - flip;
         int swX = x + w - 38, swY = y + h / 2 - 7;
         GuiStyle.roundedRect(c, swX, swY, 28, 14, 7, a << 24 | GuiStyle.blend(0x3A3A44, popOn ? primary : 0x3A3A44, knob));
         GuiStyle.roundedRect(c, swX + 2 + Math.round(14 * knob), swY + 2, 10, 10, 5, a << 24 | 0xFFFFFF);
      }
      c.getMatrices().popMatrix();
   }

   private static void logoBadge(DrawContext c, int x, int y, int size, int primary, float alpha) {
      int a = (int)(alpha * 255);
      GuiStyle.roundedRect(c, x, y, size, size, size / 2, a << 24 | GuiStyle.blend(0x14101C, primary, 0.35F));
      GuiStyle.roundedOutline(c, x, y, size, size, size / 2, (int)(a * 0.8F) << 24 | primary);
      int inner = Math.max(6, size - 6);
      GuiStyle.drawLogo(c, x + (size - inner) / 2, y + (size - inner) / 2, inner, primary, alpha);
   }

   private static int ping(MinecraftClient client) {
      if (client.getNetworkHandler() == null || client.player == null) return -1;
      PlayerListEntry e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
      return e == null ? -1 : e.getLatency();
   }

   private static int cps() {
      long now = System.currentTimeMillis();
      int n = 0;
      List<Long> clicks = VoidCyanClient.leftClickTimestamps;
      for (int i = clicks.size() - 1; i >= 0; i--) {
         Long t = clicks.get(i);
         if (t != null && now - t <= 1000L) n++;
      }
      return n;
   }

   private static String server(MinecraftClient client) {
      if (client.isInSingleplayer()) return "Singleplayer";
      ServerInfo info = client.getCurrentServerEntry();
      if (info == null) return "Online";
      String addr = info.address.toLowerCase(java.util.Locale.ROOT);
      int colon = addr.indexOf(':');
      if (colon > 0) addr = addr.substring(0, colon);
      return addr.length() > 22 ? addr.substring(0, 21) + "…" : addr;
   }

   // ---- config ----

   private static boolean b(Properties p, String key, boolean def) {
      return Boolean.parseBoolean(p.getProperty(key, String.valueOf(def)));
   }

   public static void load(Properties p) {
      enabled = b(p, "islandEnabled", false);
      showTime = b(p, "islandTime", true);
      showPing = b(p, "islandPing", true);
      showFps = b(p, "islandFps", true);
      showModules = b(p, "islandModules", true);
      showCps = b(p, "islandCps", true);
      showMemory = b(p, "islandMemory", true);
      showServer = b(p, "islandServer", true);
      showCoords = b(p, "islandCoords", false);
      popups = b(p, "islandPopups", true);
      clock24 = b(p, "islandClock24", true);
      try {
         scale = Math.max(0.5F, Math.min(1.6F, Float.parseFloat(p.getProperty("islandScale", "1.0"))));
         offsetY = Math.max(0, Math.min(200, Integer.parseInt(p.getProperty("islandY", "4"))));
      } catch (Exception ignored) {
      }
   }

   public static void save(Properties p) {
      p.setProperty("islandEnabled", String.valueOf(enabled));
      p.setProperty("islandTime", String.valueOf(showTime));
      p.setProperty("islandPing", String.valueOf(showPing));
      p.setProperty("islandFps", String.valueOf(showFps));
      p.setProperty("islandModules", String.valueOf(showModules));
      p.setProperty("islandCps", String.valueOf(showCps));
      p.setProperty("islandMemory", String.valueOf(showMemory));
      p.setProperty("islandServer", String.valueOf(showServer));
      p.setProperty("islandCoords", String.valueOf(showCoords));
      p.setProperty("islandPopups", String.valueOf(popups));
      p.setProperty("islandClock24", String.valueOf(clock24));
      p.setProperty("islandScale", String.valueOf(scale));
      p.setProperty("islandY", String.valueOf(offsetY));
   }
}
