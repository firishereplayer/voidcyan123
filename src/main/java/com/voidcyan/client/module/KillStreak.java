package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Kill Streak: kills since your last death, with a pop on each new kill. Clears when you die or change servers. */
public final class KillStreak {
   public static boolean enabled = false;
   public static int x = 10;
   public static int y = 170;
   public static float scale = 1.0F;
   public static boolean hideWhenZero = true;
   public static boolean showBest = true;
   public static boolean milestones = true;
   public static int theme = 0;
   public static int opacity = 60;
   public static int lastW = 80;
   public static int lastH = 28;

   private static final long POP_MS = 450L;
   private static final long LOST_MS = 1800L;

   private static int streak;
   private static int best;
   private static int lost;
   private static long lastKill;
   private static long lostAt;
   private static Object connection;

   private KillStreak() {
   }

   private static void checkServer() {
      Object nh = MinecraftClient.getInstance().getNetworkHandler();
      if (nh != connection) {
         connection = nh;
         streak = best = lost = 0;
         lastKill = lostAt = 0L;
      }
   }

   public static void onKill() {
      checkServer();
      streak++;
      best = Math.max(best, streak);
      lastKill = System.currentTimeMillis();
   }

   public static void onDeath() {
      checkServer();
      if (streak > 0) {
         lost = streak;
         lostAt = System.currentTimeMillis();
      }
      streak = 0;
   }

   public static String milestone(int n) {
      if (n >= 20) return "Legendary";
      if (n >= 10) return "Unstoppable";
      if (n >= 5) return "On Fire";
      if (n == 4) return "On a Roll";
      if (n == 3) return "Triple";
      if (n == 2) return "Double";
      return null;
   }

   private static int lerp(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      checkServer();
      long now = System.currentTimeMillis();
      int n = streak;
      int shownBest = best;
      boolean losing = false;
      long sinceKill = now - lastKill;
      if (n == 0) {
         if (lost > 0 && now - lostAt < LOST_MS) {
            n = lost;
            losing = true;
         } else if (preview) {
            n = 3;
            shownBest = Math.max(best, 5);
            sinceKill = now % 2400L; // the preview replays the pop
         } else if (hideWhenZero) {
            return;
         }
      }

      var tr = mc.textRenderer;
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      String num = String.valueOf(n);
      String top = losing ? "Streak lost" : milestones && milestone(n) != null ? milestone(n) : "Kill Streak";
      String bottom = showBest ? "Best " + Math.max(shownBest, n) : null;
      int pad = 5;
      int numW = tr.getWidth(num) * 2;
      int colW = Math.max(tr.getWidth(top), bottom == null ? 0 : tr.getWidth(bottom));
      int w = pad + Math.max(numW, 12) + 7 + colW + pad;
      int h = 28;
      lastW = w;
      lastH = h;
      float fade = losing ? 1.0F - Math.max(0.0F, (now - lostAt - (LOST_MS - 500L)) / 500.0F) : 1.0F;
      HudCards.card(c, 0, 0, w, h, theme, opacity, fade);

      // The number: grows and flashes the theme colour on a new kill, settles back
      float t = Math.min(1.0F, sinceKill / (float)POP_MS);
      float pop = losing ? 1.0F : 1.0F + 0.55F * (1.0F - t) * (1.0F - t);
      int numCol = losing ? 0xFF6060 : lerp(primary, 0xFFFFFF, t);
      float cx = pad + Math.max(numW, 12) / 2.0F, cy = h / 2.0F;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().scale(2.0F * pop, 2.0F * pop);
      c.drawTextWithShadow(tr, num, -tr.getWidth(num) / 2, -4, HudCards.text(numCol, fade));
      c.getMatrices().popMatrix();
      if (losing) {
         // Struck through
         c.fill(pad - 1, (int)cy, pad + Math.max(numW, 12) + 1, (int)cy + 1, HudCards.text(0xFF6060, fade));
      }

      int tx = pad + Math.max(numW, 12) + 7;
      boolean isMilestone = !losing && milestones && milestone(n) != null;
      int topCol = losing ? 0xFF6060 : isMilestone ? primary : 0x9AA0A8;
      if (bottom == null) {
         c.drawTextWithShadow(tr, top, tx, (h - 8) / 2, HudCards.text(topCol, fade));
      } else {
         c.drawTextWithShadow(tr, top, tx, 5, HudCards.text(topCol, fade));
         c.drawTextWithShadow(tr, bottom, tx, 15, HudCards.text(0xC8CCD2, fade));
      }

      // "+1" drifting up off the number
      if (!losing && sinceKill < POP_MS * 2) {
         float k = sinceKill / (float)(POP_MS * 2);
         int a = (int)(255 * (1.0F - k));
         if (a > 8) c.drawTextWithShadow(tr, "+1", (int)(cx + numW / 2.0F + 1), (int)(2 - k * 8), a << 24 | primary);
      }
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "killStreakEnabled", false);
      x = SuppliesHud.i(p, "killStreakX", 10);
      y = SuppliesHud.i(p, "killStreakY", 170);
      try {
         scale = Float.parseFloat(p.getProperty("killStreakScale", "1.0"));
      } catch (Exception ignored) {
         scale = 1.0F;
      }
      hideWhenZero = SuppliesHud.b(p, "killStreakHideZero", true);
      showBest = SuppliesHud.b(p, "killStreakShowBest", true);
      milestones = SuppliesHud.b(p, "killStreakMilestones", true);
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, SuppliesHud.i(p, "killStreakTheme", 0)));
      opacity = Math.max(0, Math.min(100, SuppliesHud.i(p, "killStreakOpacity", 60)));
   }

   public static void save(Properties p) {
      p.setProperty("killStreakEnabled", String.valueOf(enabled));
      p.setProperty("killStreakX", String.valueOf(x));
      p.setProperty("killStreakY", String.valueOf(y));
      p.setProperty("killStreakScale", String.valueOf(scale));
      p.setProperty("killStreakHideZero", String.valueOf(hideWhenZero));
      p.setProperty("killStreakShowBest", String.valueOf(showBest));
      p.setProperty("killStreakMilestones", String.valueOf(milestones));
      p.setProperty("killStreakTheme", String.valueOf(theme));
      p.setProperty("killStreakOpacity", String.valueOf(opacity));
   }
}
