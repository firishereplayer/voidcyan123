package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudAnim;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.joml.Matrix3x2fStack;

/** HUD Animations settings: a style and speed for each HUD element, with every animation looping in a preview beside it. */
public class HudAnimSettingsScreen extends BaseSettingsScreen {
   private static final String[] CHAT_LINES = {
      "<Alex> gg everyone!", "[Server] An event has started", "<Sam> nice shot", "You found a rare drop!", "<Riley> anyone want to trade?",
      "[Server] Welcome back", "<Kai> lol", "+50 coins"
   };
   private static final String[] COINS = {"1m", "250m", "999m", "1.5b", "12,450", "75k"};
   /** The element you last changed: drawn bigger when there's only room for one preview. */
   private int focus = 0;

   public HudAnimSettingsScreen(Screen parent) {
      super(parent, "HUD Animations Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> HudAnim.enabled, val -> HudAnim.enabled = val);
      for (int i = 0; i < HudAnim.ELEMENTS.length; i++) {
         final int el = i;
         this.addSection(HudAnim.ELEMENTS[i]);
         this.addEnum("Animation", HudAnim.stylesFor(i), () -> HudAnim.style[el], v -> {
            HudAnim.style[el] = v;
            this.focus = el;
         });
         this.addIntSliderFormatted("Speed", 25, 300, () -> HudAnim.speed[el], v -> {
            HudAnim.speed[el] = v;
            this.focus = el;
         }, v -> v + "%");
         if (i == HudAnim.SCORE) {
            this.addBoolean("Show Change (+1.2m)", () -> HudAnim.scoreDelta, val -> HudAnim.scoreDelta = val);
            this.desc("When a number on the scoreboard changes (1m to 999m, a kill count, a timer) it animates to the new value");
         }
      }
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      super.render(context, mouseX, mouseY, deltaTicks);
      int pw = BaseSettingsScreen.panelScreenWidth(this.width);
      int right = (this.width + pw) / 2 + 10;
      int w = Math.min(190, this.width - right - 8);
      int n = HudAnim.ELEMENTS.length;
      int gap = 4;
      int top = 12;
      int h = (this.height - top * 2 - gap * (n - 1)) / n;
      if (w >= 110 && h >= 30) {
         for (int i = 0; i < n; i++) preview(context, i, right, top + i * (h + gap), w, h);
      } else if (w >= 110) {
         int bh = Math.min(120, this.height - 40);
         preview(context, this.focus, right, (this.height - bh) / 2, w, bh);
      } else if (this.height > 420) {
         int bw = Math.min(220, this.width - 20);
         preview(context, this.focus, (this.width - bw) / 2, this.height - 130, bw, 120);
      }
   }

   private void preview(DrawContext ctx, int el, int x, int y, int w, int h) {
      TextRenderer tr = this.textRenderer;
      boolean focused = el == this.focus;
      ctx.fill(x, y, x + w, y + h, 0xB0101418);
      int border = focused ? 0xFF55FFFF : 0x60FFFFFF;
      ctx.fill(x, y, x + w, y + 1, border);
      ctx.fill(x, y + h - 1, x + w, y + h, border);
      ctx.fill(x, y, x + 1, y + h, border);
      ctx.fill(x + w - 1, y, x + w, y + h, border);
      int st = Math.max(0, Math.min(HudAnim.stylesFor(el).length - 1, HudAnim.style[el]));
      Matrix3x2fStack m = ctx.getMatrices();
      m.pushMatrix();
      m.translate(x + 3, y + 3);
      m.scale(0.7F, 0.7F);
      ctx.drawText(tr, HudAnim.ELEMENTS[el] + "  §7" + HudAnim.stylesFor(el)[st], 0, 0, 0xFFFFFFFF, true);
      m.popMatrix();

      int cx = x + 2, cy = y + 10, cw = w - 4, ch = h - 12;
      ctx.enableScissor(cx, cy, cx + cw, cy + ch);
      long t = HudAnim.now();
      float dur = HudAnim.duration(el);
      try {
         if (el == HudAnim.SCORE) {
            long period = (long)(dur + 1100.0F);
            int k = (int)(t / period);
            String coins = COINS[k % COINS.length];
            int lineY = cy + Math.max(2, (ch - 20) / 2);
            Text label = Text.literal("Coins: ").append(Text.literal(coins).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFD040))));
            HudAnim.previewNumber(ctx, tr, "__preview_coins", label, cx + 6, lineY, 0xFFFFFFFF, st);
            Text kills = Text.literal("Kills: ").append(Text.literal(String.valueOf(3 + k)).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x55FF55))));
            HudAnim.previewNumber(ctx, tr, "__preview_kills", kills, cx + 6, lineY + 11, 0xFFFFFFFF, st);
         } else if (el == HudAnim.CHAT) {
            float period = Math.max(dur, 400.0F) + 700.0F;
            if (st == 5) period += 600.0F;
            int k = (int)(t / (long)period);
            float age = t % (long)period;
            int lines = Math.max(1, Math.min(4, ch / 10));
            int bottom = cy + ch - 2;
            for (int j = 0; j < lines; j++) {
               String s = CHAT_LINES[Math.floorMod(k - j, CHAT_LINES.length)];
               int ly = bottom - (j + 1) * 9;
               if (j == 0 && st != 0) {
                  Text txt = Text.literal(s);
                  HudAnim.Xf xf = HudAnim.chatXf(st, age, cx + 4, ly + 4.5F, 9, s.length());
                  String shown = xf.reveal < 1.0F ? s.substring(0, (int)(xf.reveal * s.length())) : s;
                  m.pushMatrix();
                  xf.apply(m);
                  int a = (int)(255 * HudAnim.clamp01(xf.alpha));
                  if (a > 4) {
                     ctx.fill(cx + 2, ly, cx + cw - 2, ly + 9, (int)(0x60 * HudAnim.clamp01(xf.alpha)) << 24);
                     ctx.drawText(tr, shown, cx + 4, ly + 1, a << 24 | 0xFFFFFF, true);
                  }
                  m.popMatrix();
               } else {
                  ctx.fill(cx + 2, ly, cx + cw - 2, ly + 9, 0x60000000);
                  ctx.drawText(tr, s, cx + 4, ly + 1, 0xFFFFFFFF, true);
               }
            }
         } else {
            float p = loop(t, dur);
            if (st == 0) p = loopNone(t, dur);
            if (p <= 0.0F) return;
            float pcx = cx + cw / 2.0F;
            if (el == HudAnim.TAB) {
               int tw = Math.min(cw - 20, 110), th = Math.min(ch - 4, 40);
               float py = cy + 2;
               HudAnim.push(ctx, HudAnim.panelXf(st, p, pcx, py, 1));
               int tx = (int)(pcx - tw / 2.0F);
               ctx.fill(tx, (int)py, tx + tw, (int)py + th, 0x80000000);
               String[] names = {"Alex", "Sam", "Riley", "Kai"};
               for (int r = 0; r < 4 && 2 + r * 9 + 8 <= th; r++) {
                  int ry = (int)py + 2 + r * 9;
                  ctx.fill(tx + 2, ry, tx + tw - 2, ry + 8, 0x20FFFFFF);
                  ctx.drawText(tr, names[r], tx + 4, ry, 0xFFFFFFFF, true);
                  ctx.fill(tx + tw - 12, ry + 2, tx + tw - 4, ry + 6, 0xFF55FF55);
               }
               HudAnim.pop(ctx);
            } else if (el == HudAnim.TITLE) {
               float py = cy + ch / 2.0F;
               HudAnim.push(ctx, HudAnim.panelXf(st, p, pcx, py, 1));
               m.pushMatrix();
               m.translate(pcx, py - 4);
               m.scale(1.6F, 1.6F);
               String ti = "VICTORY!";
               ctx.drawText(tr, ti, -tr.getWidth(ti) / 2, -6, 0xFFFFC040, true);
               m.popMatrix();
               String sub = "You won the round";
               ctx.drawText(tr, sub, (int)(pcx - tr.getWidth(sub) / 2.0F), (int)py + 7, 0xFFDDDDDD, true);
               HudAnim.pop(ctx);
            } else if (el == HudAnim.ACTION) {
               float py = cy + ch - 9;
               HudAnim.push(ctx, HudAnim.panelXf(st, p, pcx, py, -1));
               String s = "+25 Mining XP (1,250/2,000)";
               ctx.drawText(tr, s, (int)(pcx - tr.getWidth(s) / 2.0F), (int)py - 4, 0xFF55FFFF, true);
               HudAnim.pop(ctx);
            } else if (el == HudAnim.BOSS) {
               float py = cy + 4;
               HudAnim.push(ctx, HudAnim.panelXf(st, p, pcx, py, 1));
               String s = "The Ancient Guardian";
               ctx.drawText(tr, s, (int)(pcx - tr.getWidth(s) / 2.0F), (int)py, 0xFFFFFFFF, true);
               int bw = Math.min(cw - 16, 120);
               int bx = (int)(pcx - bw / 2.0F);
               int by = (int)py + 11;
               ctx.fill(bx, by, bx + bw, by + 5, 0xFF3A0A30);
               ctx.fill(bx, by, bx + (int)(bw * 0.68F), by + 5, 0xFFE040C0);
               HudAnim.pop(ctx);
            } else {
               float py = cy + ch - 9;
               HudAnim.push(ctx, HudAnim.panelXf(st, p, pcx, py, -1));
               String s = "Diamond Sword";
               ctx.drawText(tr, s, (int)(pcx - tr.getWidth(s) / 2.0F), (int)py - 4, 0xFF55FFFF, true);
               HudAnim.pop(ctx);
            }
         }
      } finally {
         ctx.disableScissor();
      }
   }

   /** In, hold, back out, pause. Returns the 0..1 progress for that moment. */
   private static float loop(long t, float dur) {
      float hold = 900.0F, pause = 350.0F;
      float total = dur * 2.0F + hold + pause;
      float u = t % (long)total;
      if (u < dur) return u / dur;
      if (u < dur + hold) return 1.0F;
      if (u < dur * 2.0F + hold) return 1.0F - (u - dur - hold) / dur;
      return 0.0F;
   }

   /** With no animation the element just blinks on and off. */
   private static float loopNone(long t, float dur) {
      return loop(t, dur) > 0.5F ? 1.0F : 0.0F;
   }
}
