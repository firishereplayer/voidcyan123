package com.voidcyan.client.more;

import com.voidcyan.client.util.HudScale;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * Where a module's HUD panel sits, in the GUI-scale-independent HUD space (see HudScale). A negative default x or y
 * counts from the right or bottom edge, so a panel can start in a corner on any window size; once you move it in the
 * HUD editor it keeps the spot you gave it.
 */
public final class Pos {
   static final List<Pos> ALL = new ArrayList<>();
   /** A default x or y that keeps the panel centred on that axis until it is moved. */
   public static final int CENTER = -100000;

   public final String name;
   public final int module;
   private final String key;
   private final int defX, defY;
   private final Supplier<Integer> w, h;
   int x, y;
   float scale = 1.0F;
   /** The widest this panel usually gets (its text changes length), so a free spot is picked with room to grow. */
   private Supplier<Integer> room;
   /** Only shows now and then (an alert or a popup), so covering its spot is the lesser evil on a full screen. */
   private boolean popup;

   Pos(String name, int module, int defX, int defY, Supplier<Integer> w, Supplier<Integer> h) {
      this.name = name;
      this.module = module;
      this.key = name.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
      this.defX = defX;
      this.defY = defY;
      this.w = w;
      this.h = h;
      this.x = defX;
      this.y = defY;
      ALL.add(this);
   }

   Pos room(Supplier<Integer> widest) {
      this.room = widest;
      return this;
   }

   Pos popup() {
      this.popup = true;
      return this;
   }

   public int width() {
      try {
         return Math.max(8, this.w.get());
      } catch (Throwable t) {
         return 60;
      }
   }

   public int height() {
      try {
         return Math.max(8, this.h.get());
      } catch (Throwable t) {
         return 18;
      }
   }

   /** The left edge, with a right-anchored default worked out for the current window. */
   public int x() {
      return this.spot()[0];
   }

   public int y() {
      return this.spot()[1];
   }

   private int baseX() {
      if (this.x == CENTER) return Math.max(0, Math.round((HudScale.logicalWidth() - this.width() * this.scale) / 2.0F));
      if (this.x >= 0) return this.x;
      return Math.max(0, HudScale.logicalWidth() + this.x - Math.round(this.width() * this.scale));
   }

   private int baseY() {
      if (this.y == CENTER) return Math.max(0, Math.round((HudScale.logicalHeight() - this.height() * this.scale) / 2.0F));
      if (this.y >= 0) return this.y;
      return Math.max(0, HudScale.logicalHeight() + this.y - Math.round(this.height() * this.scale));
   }

   /**
    * Where it draws: a panel still on its default spot on the right side moves just below (or above, or to the left of)
    * the scoreboard when the two would cover each other. A spot you picked yourself is kept as it is.
    */
   private int[] spot() {
      int bx = this.baseX(), by = this.baseY();
      if (this.x >= 0 || this.x == CENTER || this.x != this.defX || this.y != this.defY) return new int[]{bx, by};
      int[] sb = scoreboard();
      if (sb == null) return new int[]{bx, by};
      int w = Math.round(this.width() * this.scale), h = Math.round(this.height() * this.scale), sh = HudScale.logicalHeight();
      if (bx >= sb[0] + sb[2] || bx + w <= sb[0] || by >= sb[1] + sb[3] || by + h <= sb[1]) return new int[]{bx, by};
      int below = sb[1] + sb[3] + 4, above = sb[1] - 4 - h;
      boolean fitsBelow = below + h <= sh - 4, fitsAbove = above >= 4;
      if (fitsBelow && (!fitsAbove || below - by <= by - above)) return new int[]{bx, below};
      if (fitsAbove) return new int[]{bx, above};
      return new int[]{Math.max(0, sb[0] - w - 4), by};
   }

   private static long sbAt;
   private static int[] sbRect;

   /** The sidebar scoreboard in HUD units {x, y, w, h}, or null when none is shown; worked out a few times a second. */
   static int[] scoreboard() {
      long t = System.currentTimeMillis();
      if (t >= sbAt && t - sbAt < 250L) return sbRect;
      sbAt = t;
      sbRect = null;
      try {
         net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
         if (mc.world == null) return null;
         net.minecraft.scoreboard.Scoreboard sb = mc.world.getScoreboard();
         net.minecraft.scoreboard.ScoreboardObjective obj = sb.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
         if (obj == null) return null;
         net.minecraft.client.font.TextRenderer tr = mc.textRenderer;
         int n = 0, wide = tr.getWidth(obj.getDisplayName());
         for (net.minecraft.scoreboard.ScoreboardEntry e : sb.getScoreboardEntries(obj)) {
            if (e.hidden()) continue;
            if (++n > 15) break;
            wide = Math.max(wide, tr.getWidth(e.name()) + tr.getWidth(": " + e.value()));
         }
         n = Math.min(n, 15);
         float k = HudScale.k();
         int vw = mc.getWindow().getScaledWidth(), vh = mc.getWindow().getScaledHeight();
         int bottom = vh / 2 + n * 9 / 3, top = bottom - n * 9 - 10, left = vw - wide - 5;
         sbRect = new int[]{Math.round(left / k), Math.round(top / k), Math.round((vw - left) / k) + 1, Math.round((bottom - top) / k) + 1};
      } catch (Throwable t2) {
         sbRect = null;
      }
      return sbRect;
   }

   public float scale() {
      return this.scale;
   }

   public void setX(int v) {
      this.x = Math.max(0, v);
   }

   public void setY(int v) {
      this.y = Math.max(0, v);
   }

   public void setScale(float s) {
      this.scale = Math.max(0.3F, Math.min(4.0F, s));
   }

   /**
    * While the panel is still on its default spot and that spot is covered by another HUD panel that is on (or by the
    * hotbar or crosshair), moves it to the nearest free spot along the screen edges. A spot you picked yourself is
    * never touched.
    */
   void autoPlace() {
      if (this.x != this.defX || this.y != this.defY) return;
      int sw = HudScale.logicalWidth(), sh = HudScale.logicalHeight();
      int rw = this.width();
      if (this.room != null) {
         try {
            rw = Math.max(rw, this.room.get());
         } catch (Throwable t) {
            // keep the current width
         }
      }
      int w = Math.round(rw * this.scale), h = Math.round(this.height() * this.scale);
      if (w + 8 > sw || h + 8 > sh) return;
      List<int[]> taken = new ArrayList<>();
      for (com.voidcyan.client.screen.ClickGuiScreen.HudElement e : com.voidcyan.client.screen.EditHudScreen.elements()) {
         if (e.name.equals(this.name)) continue;
         try {
            if (!Boolean.TRUE.equals(e.isEnabled.get())) continue;
            float s = e.getScale.get();
            int ex = e.getX.get(), ew = Math.round(e.getWidth.get() * s);
            Pos other = byName(e.name);
            if (other != null && other.room != null) {
               // that panel's text can get longer: keep its widest size free, on the side it grows towards
               int grow = Math.max(ew, Math.round(other.room.get() * s));
               if (other.x == CENTER) ex -= (grow - ew) / 2;
               else if (other.x < 0) ex -= grow - ew;
               ew = grow;
            }
            // a panel that is always there weighs 4, one that only pops up now and then weighs 1
            taken.add(new int[]{Math.max(0, ex), e.getY.get(), ew, Math.round(e.getHeight.get() * s), other != null && other.popup ? 1 : 4});
         } catch (Throwable t) {
            // an element that can't say where it is right now
         }
      }
      // vanilla hotbar with hearts and armor above it, and the crosshair (both are in vanilla scaled units)
      float k = HudScale.k();
      int hw = Math.round(196.0F / k), hh = Math.round(56.0F / k);
      taken.add(new int[]{(sw - hw) / 2, sh - hh, hw, hh});
      taken.add(new int[]{sw / 2 - 24, sh / 2 - 24, 48, 48});
      // the newest chat lines (bottom left, 40 above the bottom of the screen)
      try {
         net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
         double cs = mc.options.getChatScale().getValue();
         int cw = Math.round((float)((net.minecraft.client.gui.hud.ChatHud.getWidth(mc.options.getChatWidth().getValue()) + 12) * cs) / k);
         int ch = Math.round((float)(4 * 9 * cs) / k);
         taken.add(new int[]{0, sh - Math.round(40.0F / k) - ch, cw, ch});
      } catch (Throwable t) {
         // no chat to keep clear of
      }
      // the scoreboard on the right side
      sbAt = 0L;
      int[] sbr = scoreboard();
      if (sbr != null) taken.add(sbr);
      // the default spot, worked out for the widest size
      int dx = Math.max(0, this.x == CENTER ? (sw - w) / 2 : this.x >= 0 ? this.x : sw + this.x - w);
      int dy = Math.max(0, this.y == CENTER ? (sh - h) / 2 : this.y >= 0 ? this.y : sh + this.y - h);
      if (free(taken, dx, dy, w, h)) return;
      // the middle of the screen is where you look, so a moved panel never goes there
      int mx0 = Math.round(sw * 0.25F), mx1 = Math.round(sw * 0.75F), my0 = Math.round(sh * 0.2F), my1 = Math.round(sh * 0.8F);
      int bx = -1, by = -1;
      long bestCover = Long.MAX_VALUE;
      double best = Double.MAX_VALUE;
      for (int cy = 4; cy + h <= sh - 4; cy += 2) {
         for (int cx = 4; cx + w <= sw - 4; cx += 2) {
            if (cx < mx1 && cx + w > mx0 && cy < my1 && cy + h > my0) continue;
            int edge = Math.min(Math.min(cx, sw - cx - w), Math.min(cy, sh - cy - h));
            double score = Math.hypot(cx - dx, cy - dy) + edge * 8.0;
            // a free spot first; with none left, the one that covers the least of the other panels
            long cover = cover(taken, cx, cy, w, h);
            if (cover < bestCover || cover == bestCover && score < best) {
               bestCover = cover;
               best = score;
               bx = cx;
               by = cy;
            }
         }
      }
      if (bx < 0 || bestCover >= cover(taken, dx, dy, w, h)) return;
      // keep the side it ended up on, so it stays in that corner when the window changes size
      this.x = bx + w / 2 > sw / 2 ? Math.min(-1, -(sw - bx - w)) : bx;
      this.y = by + h / 2 > sh / 2 ? Math.min(-1, -(sh - by - h)) : by;
   }

   private static Pos byName(String name) {
      for (Pos p : ALL) {
         if (p.name.equals(name)) return p;
      }
      return null;
   }

   /** How much of the other panels a spot covers (with the same small gap that free() keeps), always-there panels counting most. */
   private static long cover(List<int[]> taken, int x, int y, int w, int h) {
      long sum = 0L;
      for (int[] r : taken) {
         int ox = Math.min(x + w + 3, r[0] + r[2] + 3) - Math.max(x, r[0]);
         int oy = Math.min(y + h + 3, r[1] + r[3] + 3) - Math.max(y, r[1]);
         if (ox > 0 && oy > 0) sum += (long)ox * oy * (r.length > 4 ? r[4] : 4);
      }
      return sum;
   }

   private static boolean free(List<int[]> taken, int x, int y, int w, int h) {
      for (int[] r : taken) {
         if (x < r[0] + r[2] + 3 && x + w + 3 > r[0] && y < r[1] + r[3] + 3 && y + h + 3 > r[1]) return false;
      }
      return true;
   }

   public void reset() {
      this.x = this.defX;
      this.y = this.defY;
      this.scale = 1.0F;
   }

   void load(Properties p) {
      try {
         this.x = Integer.parseInt(p.getProperty("mm.pos." + this.key + ".x", String.valueOf(this.defX)));
         this.y = Integer.parseInt(p.getProperty("mm.pos." + this.key + ".y", String.valueOf(this.defY)));
         this.setScale(Float.parseFloat(p.getProperty("mm.pos." + this.key + ".s", "1.0")));
      } catch (NumberFormatException e) {
         this.reset();
      }
   }

   void save(Properties p) {
      p.setProperty("mm.pos." + this.key + ".x", String.valueOf(this.x));
      p.setProperty("mm.pos." + this.key + ".y", String.valueOf(this.y));
      p.setProperty("mm.pos." + this.key + ".s", String.valueOf(this.scale));
   }
}
