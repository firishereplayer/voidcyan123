package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.network.ServerInfo;

/** Session Recap: when you leave a server or world, a card sums up the session (time, kills, deaths, pops, damage). */
public final class SessionRecap {
   public static final String[] CORNERS = {"Top Right", "Top Left", "Bottom Right", "Bottom Left"};
   public static boolean enabled = false;
   public static int showSeconds = 15;
   public static int corner = 0;
   public static boolean skipShort = true;
   public static int theme = 0;
   public static int opacity = 85;

   public static final int W = 196;
   public static final int H = 96;
   private static final long SLIDE_MS = 260L;

   public record Recap(String server, long ticks, int kills, int deaths, int pops, double damage) {
   }

   private static String server = "Singleplayer";
   private static Recap pending;
   private static long shownAt;
   private static long closingAt;

   private SessionRecap() {
   }

   public static void init() {
      ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
         server = serverName(client);
         pending = null;
      });
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
         if (!enabled) return;
         long ticks = VoidCyanClient.sessionPlayTimeTicks;
         if (skipShort && ticks < 1200L) return;
         pending = new Recap(server, ticks, VoidCyanClient.sessionKills, VoidCyanClient.sessionDeaths, VoidCyanClient.sessionPops, VoidCyanClient.sessionDamage);
         shownAt = 0L;
         closingAt = 0L;
      });
      ScreenEvents.AFTER_INIT.register((client, screen, sw, sh) -> {
         ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> draw(s, ctx));
         ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !click(s, click.x(), click.y()));
      });
   }

   private static String serverName(MinecraftClient client) {
      ServerInfo info = client.getCurrentServerEntry();
      if (info == null) return client.isInSingleplayer() ? "Singleplayer" : "Server";
      if (info.name != null && !info.name.isBlank() && !"Minecraft Server".equals(info.name)) return info.name;
      return info.address;
   }

   private static boolean visibleOn(Screen s) {
      MinecraftClient mc = MinecraftClient.getInstance();
      return pending != null && mc.world == null
         && !(s instanceof MessageScreen) && !(s instanceof ProgressScreen) && !(s instanceof ConnectScreen) && !(s instanceof LevelLoadingScreen);
   }

   /** {x, y} of the card on screen, including the slide offset; null when it is not showing. */
   private static int[] place(Screen s) {
      if (!visibleOn(s)) return null;
      long now = System.currentTimeMillis();
      if (shownAt == 0L) shownAt = now;
      long total = Math.max(5, showSeconds) * 1000L;
      if (closingAt == 0L && now - shownAt >= total) closingAt = now;
      float in = Math.min(1.0F, (now - shownAt) / (float)SLIDE_MS);
      float out = closingAt == 0L ? 1.0F : 1.0F - Math.min(1.0F, (now - closingAt) / (float)SLIDE_MS);
      if (closingAt != 0L && out <= 0.0F) {
         pending = null;
         return null;
      }
      float e = ease(Math.min(in, out));
      boolean right = corner == 0 || corner == 2;
      boolean bottom = corner == 2 || corner == 3;
      int m = 8;
      int x = right ? s.width - W - m : m;
      int y = bottom ? s.height - H - m : m;
      int slide = Math.round((1.0F - e) * (W + m + 4));
      x += right ? slide : -slide;
      return new int[]{x, y};
   }

   private static float ease(float t) {
      float u = 1.0F - t;
      return 1.0F - u * u * u;
   }

   private static void draw(Screen s, DrawContext ctx) {
      if (pending == null) return;
      int[] p = place(s);
      if (p == null) return;
      long total = Math.max(5, showSeconds) * 1000L;
      long now = System.currentTimeMillis();
      float left = closingAt != 0L ? 0.0F : 1.0F - Math.min(1.0F, (now - shownAt) / (float)total);
      renderCard(ctx, p[0], p[1], pending, left);
   }

   private static boolean click(Screen s, double mx, double my) {
      if (pending == null || closingAt != 0L) return false;
      int[] p = place(s);
      if (p == null) return false;
      if (mx < p[0] || mx >= p[0] + W || my < p[1] || my >= p[1] + H) return false;
      closingAt = System.currentTimeMillis();
      return true;
   }

   public static String time(long ticks) {
      long sec = ticks / 20L;
      long h = sec / 3600L, m = sec % 3600L / 60L, s = sec % 60L;
      return h > 0L ? h + "h " + m + "m" : m > 0L ? m + "m " + s + "s" : s + "s";
   }

   /** The card itself; timeLeft 0..1 is the accent bar along the bottom. */
   public static void renderCard(DrawContext c, int x, int y, Recap r, float timeLeft) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var tr = mc.textRenderer;
      int accent = 0xFF000000 | VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      HudCards.card(c, x, y, W, H, theme, opacity, 1.0F);
      int pad = 9;
      c.drawTextWithShadow(tr, "Session Recap", x + pad, y + pad, 0xFFFFFFFF);
      c.drawTextWithShadow(tr, "×", x + W - pad - tr.getWidth("×"), y + pad, 0xFF8A8F98);
      String sub = r.server();
      int maxSub = W - pad * 2;
      if (tr.getWidth(sub) > maxSub) sub = tr.trimToWidth(sub, maxSub - tr.getWidth("...")) + "...";
      c.drawTextWithShadow(tr, sub, x + pad, y + pad + 12, 0xFF8A8F98);

      String kd = r.deaths() == 0 ? String.valueOf(r.kills()) : String.format(Locale.ROOT, "%.2f", r.kills() / (double)r.deaths());
      String[] values = {
         String.valueOf(r.kills()), String.valueOf(r.deaths()), kd,
         String.valueOf(r.pops()), String.format(Locale.ROOT, "%.0f", r.damage()), time(r.ticks())
      };
      String[] labels = {"Kills", "Deaths", "K/D", "Pops", "Damage", "Time"};
      int gx = x + pad, gy = y + pad + 28;
      int cw = (W - pad * 2) / 3;
      c.fill(x + pad, gy - 5, x + W - pad, gy - 4, 0x30FFFFFF);
      for (int i = 0; i < 6; i++) {
         int cx = gx + i % 3 * cw;
         int cy = gy + i / 3 * 24;
         c.drawTextWithShadow(tr, values[i], cx, cy, 0xFFFFFFFF);
         c.drawTextWithShadow(tr, labels[i], cx, cy + 10, 0xFF8A8F98);
      }
      int barW = Math.round((W - 2) * Math.max(0.0F, Math.min(1.0F, timeLeft)));
      if (barW > 0) c.fill(x + 1, y + H - 3, x + 1 + barW, y + H - 1, accent);
   }

   /** Numbers for the settings preview: the session so far. */
   public static Recap current() {
      MinecraftClient mc = MinecraftClient.getInstance();
      String name = mc.world == null ? "Example Server" : serverName(mc);
      return new Recap(name, VoidCyanClient.sessionPlayTimeTicks, VoidCyanClient.sessionKills, VoidCyanClient.sessionDeaths,
         VoidCyanClient.sessionPops, VoidCyanClient.sessionDamage);
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "sessionRecapEnabled", false);
      showSeconds = Math.max(5, Math.min(60, SuppliesHud.i(p, "sessionRecapSeconds", 15)));
      corner = Math.max(0, Math.min(CORNERS.length - 1, SuppliesHud.i(p, "sessionRecapCorner", 0)));
      skipShort = SuppliesHud.b(p, "sessionRecapSkipShort", true);
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, SuppliesHud.i(p, "sessionRecapTheme", 0)));
      opacity = Math.max(0, Math.min(100, SuppliesHud.i(p, "sessionRecapOpacity", 85)));
   }

   public static void save(Properties p) {
      p.setProperty("sessionRecapEnabled", String.valueOf(enabled));
      p.setProperty("sessionRecapSeconds", String.valueOf(showSeconds));
      p.setProperty("sessionRecapCorner", String.valueOf(corner));
      p.setProperty("sessionRecapSkipShort", String.valueOf(skipShort));
      p.setProperty("sessionRecapTheme", String.valueOf(theme));
      p.setProperty("sessionRecapOpacity", String.valueOf(opacity));
   }
}
