package com.voidcyan.client.module;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

/**
 * HUD Animations: animates the vanilla HUD. Scoreboard numbers roll / count / pop when they change, chat lines slide /
 * fade / pop in, and the tab list, titles, action bar, boss bars and held item name animate in and out.
 */
public final class HudAnim {
   public static boolean enabled = false;

   public static final int SCORE = 0, CHAT = 1, TAB = 2, TITLE = 3, ACTION = 4, BOSS = 5, ITEM = 6;
   public static final String[] ELEMENTS = {"Scoreboard Numbers", "Chat Messages", "Tab List", "Title", "Action Bar", "Boss Bar", "Held Item Name"};
   public static final String[] SCORE_STYLES = {"None", "Count Up", "Odometer Roll", "Pop", "Slot Machine", "Flash Shake"};
   public static final String[] CHAT_STYLES = {"None", "Slide In", "Fade In", "Pop Out", "Rise Up", "Typewriter", "Bounce", "Swing", "Zoom"};
   public static final String[] PANEL_STYLES = {"None", "Slide", "Fade", "Pop Out", "Unfold", "Zoom", "Swing", "Bounce", "Flip", "Slide Side"};

   public static final int[] style = {1, 1, 3, 3, 1, 4, 2};
   public static final int[] speed = {100, 100, 100, 100, 100, 100, 100};
   /** Floating "+1.2m" next to a scoreboard number that changed. */
   public static boolean scoreDelta = true;

   public static String[] stylesFor(int element) {
      return element == SCORE ? SCORE_STYLES : element == CHAT ? CHAT_STYLES : PANEL_STYLES;
   }

   public static int style(int element) {
      return enabled ? MathHelper.clamp(style[element], 0, stylesFor(element).length - 1) : 0;
   }

   /** How long one animation of this element takes, in ms. */
   public static float duration(int element) {
      float base = element == SCORE ? 750.0F : element == CHAT ? 320.0F : 380.0F;
      return base * 100.0F / Math.max(10, speed[element]);
   }

   public static long now() {
      return System.nanoTime() / 1000000L;
   }

   // ---------------------------------------------------------------- easing

   public static float clamp01(float v) {
      return v < 0.0F ? 0.0F : v > 1.0F ? 1.0F : v;
   }

   public static float cubicOut(float t) {
      t = clamp01(t);
      float u = 1.0F - t;
      return 1.0F - u * u * u;
   }

   public static float backOut(float t) {
      t = clamp01(t);
      float c1 = 1.9F, c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   }

   public static float bounceOut(float t) {
      t = clamp01(t);
      float n1 = 7.5625F, d1 = 2.75F;
      if (t < 1.0F / d1) return n1 * t * t;
      if (t < 2.0F / d1) { t -= 1.5F / d1; return n1 * t * t + 0.75F; }
      if (t < 2.5F / d1) { t -= 2.25F / d1; return n1 * t * t + 0.9375F; }
      t -= 2.625F / d1;
      return n1 * t * t + 0.984375F;
   }

   // ---------------------------------------------------------------- transforms

   /** A 2D transform around a pivot plus an opacity. */
   public static final class Xf {
      public float tx, ty, sx = 1.0F, sy = 1.0F, rot, alpha = 1.0F, px, py;
      /** Typewriter: how much of the line shows (1 = all). */
      public float reveal = 1.0F;

      public boolean identity() {
         return tx == 0.0F && ty == 0.0F && sx == 1.0F && sy == 1.0F && rot == 0.0F;
      }

      public void apply(Matrix3x2f m) {
         if (identity()) return;
         m.translate(px + tx, py + ty);
         if (rot != 0.0F) m.rotate(rot);
         m.scale(sx == 0.0F ? 0.001F : sx, sy == 0.0F ? 0.001F : sy);
         m.translate(-px, -py);
      }
   }

   /**
    * Tab, title, action bar, boss bar, item name. {@code p} runs 0 (hidden) to 1 (fully in); {@code dir} is 1 for things
    * at the top of the screen (they come from above) and -1 for things at the bottom.
    */
   public static Xf panelXf(int st, float p, float px, float py, int dir) {
      Xf x = new Xf();
      x.px = px;
      x.py = py;
      p = clamp01(p);
      float e = cubicOut(p);
      switch (st) {
         case 1: x.ty = -dir * (1.0F - e) * 40.0F; x.alpha = e; break;
         case 2: x.alpha = p * p * (3.0F - 2.0F * p); break;
         case 3: x.sx = x.sy = Math.max(0.0F, backOut(p)); x.alpha = clamp01(p * 3.0F); break;
         case 4: x.sy = e; x.alpha = clamp01(p * 2.0F); break;
         case 5: x.sx = x.sy = 1.0F + (1.0F - e) * 1.6F; x.alpha = e; break;
         case 6: x.rot = (1.0F - e) * -0.55F * dir; x.tx = (1.0F - e) * -30.0F; x.alpha = e; break;
         case 7: x.ty = -dir * (1.0F - bounceOut(p)) * 55.0F; x.alpha = clamp01(p * 4.0F); break;
         case 8: x.sx = (float)Math.sin(e * Math.PI / 2.0); x.alpha = clamp01(p * 2.0F); break;
         case 9: x.tx = (1.0F - e) * -140.0F; x.alpha = e; break;
         default: break;
      }
      return x;
   }

   /** One chat line. {@code age} is ms since it arrived; (px, py) is the left middle of the line. */
   public static Xf chatXf(int st, float age, float px, float py, int lineHeight, int chars) {
      Xf x = new Xf();
      x.px = px;
      x.py = py;
      float dur = duration(CHAT);
      float p = clamp01(age / dur);
      float e = cubicOut(p);
      switch (st) {
         case 1: x.tx = -(1.0F - e) * 150.0F; x.alpha = e; break;
         case 2: x.alpha = p; break;
         case 3: x.sx = x.sy = Math.max(0.0F, backOut(p)); x.alpha = clamp01(p * 3.0F); break;
         case 4: x.ty = (1.0F - e) * lineHeight; x.alpha = e; break;
         case 5: {
            float per = 14.0F * 100.0F / Math.max(10, speed[CHAT]);
            x.reveal = chars <= 0 ? 1.0F : clamp01(age / (per * chars));
            break;
         }
         case 6: x.ty = -(1.0F - bounceOut(p)) * 14.0F; x.alpha = clamp01(p * 4.0F); break;
         case 7: x.rot = (1.0F - e) * 0.6F; x.alpha = e; break;
         case 8: x.sx = x.sy = 1.0F + (1.0F - e) * 1.2F; x.alpha = e; break;
         default: break;
      }
      return x;
   }

   /** Whether a chat line of this age still needs animating. */
   public static boolean chatAnimating(int st, float age, int chars) {
      if (st == 0) return false;
      if (st == 5) return age < 14.0F * 100.0F / Math.max(10, speed[CHAT]) * chars;
      return age < duration(CHAT);
   }

   /** Typewriter: only the first {@code n} characters of a line. */
   public static OrderedText truncate(OrderedText text, int n) {
      return visitor -> {
         int[] c = {0};
         return text.accept((index, st, cp) -> c[0]++ >= n || visitor.accept(index, st, cp));
      };
   }

   public static int length(OrderedText text) {
      int[] c = {0};
      text.accept((index, st, cp) -> { c[0]++; return true; });
      return c[0];
   }

   // ---------------------------------------------------------------- whole-element opacity

   /** Multiplies the alpha of everything DrawContext draws while a panel animates (see MixinDrawContextAlpha). */
   public static float alpha = 1.0F;
   private static final float[] ALPHA_STACK = new float[16];
   private static int alphaDepth;

   public static int mulAlpha(int color) {
      if (alpha >= 1.0F) return color;
      int a = color >>> 24;
      return (int)(a * Math.max(0.0F, alpha)) << 24 | color & 0xFFFFFF;
   }

   /** Pushes a panel transform; always pair with {@link #pop}. */
   public static void push(DrawContext ctx, Xf x) {
      Matrix3x2fStack m = ctx.getMatrices();
      m.pushMatrix();
      x.apply(m);
      if (alphaDepth < ALPHA_STACK.length) ALPHA_STACK[alphaDepth] = alpha;
      alphaDepth++;
      alpha = alpha * clamp01(x.alpha);
   }

   public static void pop(DrawContext ctx) {
      ctx.getMatrices().popMatrix();
      alphaDepth--;
      alpha = alphaDepth < ALPHA_STACK.length && alphaDepth >= 0 ? ALPHA_STACK[Math.max(0, alphaDepth)] : 1.0F;
      if (alphaDepth <= 0) {
         alphaDepth = 0;
         alpha = 1.0F;
      }
   }

   // ---------------------------------------------------------------- panel state

   /** Tab list: eases toward shown / hidden. */
   public static float tabP;
   public static long tabLast;
   public static boolean tabDrawnThisFrame;

   public static float stepToward(float p, boolean show, int element) {
      long t = now();
      float dt = tabLast == 0L ? 0.0F : Math.min(100.0F, t - tabLast);
      tabLast = t;
      float d = dt / duration(element);
      return show ? Math.min(1.0F, p + d) : Math.max(0.0F, p - d);
   }

   public static long titleStart, actionStart, itemStart, bossStart;
   public static int lastOverlayRemaining, lastItemFade;
   public static boolean bossWasShown;

   public static float since(long start, int element) {
      return start == 0L ? 1.0F : clamp01((now() - start) / duration(element));
   }

   // ---------------------------------------------------------------- chat line arrival times

   public static final Map<Object, Long> CHAT_BIRTH = new IdentityHashMap<>();
   private static long lastPrune;

   public static void chatLineAdded(Object line) {
      long t = now();
      CHAT_BIRTH.put(line, t);
      if (t - lastPrune > 2000L || CHAT_BIRTH.size() > 400) {
         lastPrune = t;
         CHAT_BIRTH.values().removeIf(b -> t - b > 30000L);
      }
   }

   // ---------------------------------------------------------------- scoreboard numbers

   private static final Pattern NUM = Pattern.compile("(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.(\\d+))?([kKmMbBtT](?![A-Za-z]))?");

   private static final class Token {
      int start, end;
      double value;
      String text;
      int decimals;
      char suffix;
      boolean commas;
      int padTo;
   }

   private static final class NumState {
      double from, to;
      String fromText, toText;
      long start;
      long seen;
   }

   private static final Map<String, NumState> NUMS = new HashMap<>();
   private static final Map<String, Integer> OCCURRENCE = new HashMap<>();
   private static long lastNumPrune;

   /** Called at the top of each scoreboard draw so equal-looking lines get stable keys. */
   public static void scoreFrameStart() {
      OCCURRENCE.clear();
      long t = now();
      if (t - lastNumPrune > 3000L) {
         lastNumPrune = t;
         NUMS.values().removeIf(s -> t - s.seen > 5000L);
      }
   }

   private static double mult(char s) {
      switch (Character.toLowerCase(s)) {
         case 'k': return 1.0E3;
         case 'm': return 1.0E6;
         case 'b': return 1.0E9;
         case 't': return 1.0E12;
         default: return 1.0;
      }
   }

   private static List<Token> tokens(String s) {
      List<Token> out = new ArrayList<>();
      Matcher m = NUM.matcher(s);
      while (m.find()) {
         Token t = new Token();
         t.start = m.start();
         t.end = m.end();
         t.text = m.group();
         String ip = m.group(1);
         t.commas = ip.indexOf(',') >= 0;
         String digits = ip.replace(",", "");
         t.padTo = digits.length() > 1 && digits.charAt(0) == '0' ? digits.length() : 0;
         t.decimals = m.group(2) == null ? 0 : m.group(2).length();
         t.suffix = m.group(3) == null ? 0 : m.group(3).charAt(0);
         try {
            double v = Double.parseDouble(digits + (m.group(2) == null ? "" : "." + m.group(2)));
            t.value = v * mult(t.suffix);
         } catch (NumberFormatException ex) {
            continue;
         }
         out.add(t);
      }
      return out;
   }

   /** Writes v the way the target number is written (same suffix, decimals, commas and zero padding). */
   private static String format(double v, Token like) {
      double u = v / mult(like.suffix);
      String s;
      if (like.decimals > 0) {
         s = String.format(Locale.ROOT, "%." + like.decimals + "f", u);
      } else {
         s = Long.toString(Math.round(u));
      }
      boolean neg = s.startsWith("-");
      if (neg) s = s.substring(1);
      int dot = s.indexOf('.');
      String ip = dot < 0 ? s : s.substring(0, dot);
      String fp = dot < 0 ? "" : s.substring(dot);
      while (ip.length() < like.padTo) ip = "0" + ip;
      if (like.commas) {
         StringBuilder b = new StringBuilder();
         for (int i = 0; i < ip.length(); i++) {
            if (i > 0 && (ip.length() - i) % 3 == 0) b.append(',');
            b.append(ip.charAt(i));
         }
         ip = b.toString();
      }
      return (neg ? "-" : "") + ip + fp + (like.suffix == 0 ? "" : String.valueOf(like.suffix));
   }

   private static String shortNum(double v) {
      double a = Math.abs(v);
      String s;
      if (a >= 1.0E12) s = trim(a / 1.0E12) + "t";
      else if (a >= 1.0E9) s = trim(a / 1.0E9) + "b";
      else if (a >= 1.0E6) s = trim(a / 1.0E6) + "m";
      else if (a >= 1.0E4) s = trim(a / 1.0E3) + "k";
      else s = trim(a);
      return (v < 0 ? "-" : "+") + s;
   }

   private static String trim(double v) {
      String s = String.format(Locale.ROOT, "%.1f", v);
      return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
   }

   /**
    * Draws one scoreboard line, animating any number in it that just changed. Returns false when nothing is animating
    * so the caller draws it the vanilla way.
    */
   public static boolean scoreText(DrawContext ctx, TextRenderer tr, Text text, int x, int y, int color, boolean shadow) {
      int st = style(SCORE);
      if (st == 0 || text == null) return false;
      List<int[]> cps = new ArrayList<>();
      List<Style> styles = new ArrayList<>();
      text.asOrderedText().accept((index, s, cp) -> {
         cps.add(new int[]{cp});
         styles.add(s);
         return true;
      });
      StringBuilder sb = new StringBuilder();
      for (int[] c : cps) sb.appendCodePoint(c[0]);
      String plain = sb.toString();
      List<Token> toks = tokens(plain);
      if (toks.isEmpty() || plain.length() != cps.size()) return false;
      String template = plain.replaceAll("\\d", "#");
      int occ = OCCURRENCE.merge(template, 1, Integer::sum);
      return drawNumbers(ctx, tr, template + "|" + occ, plain, cps, styles, toks, x, y, color, shadow, st, true);
   }

   /** The settings preview uses the same drawing with its own key. */
   public static void previewNumber(DrawContext ctx, TextRenderer tr, String key, Text text, int x, int y, int color, int st) {
      List<int[]> cps = new ArrayList<>();
      List<Style> styles = new ArrayList<>();
      text.asOrderedText().accept((index, s, cp) -> {
         cps.add(new int[]{cp});
         styles.add(s);
         return true;
      });
      StringBuilder sb = new StringBuilder();
      for (int[] c : cps) sb.appendCodePoint(c[0]);
      String plain = sb.toString();
      List<Token> toks = tokens(plain);
      if (st == 0 || toks.isEmpty() || plain.length() != cps.size() || !drawNumbers(ctx, tr, key, plain, cps, styles, toks, x, y, color, true, st, false)) {
         ctx.drawText(tr, text, x, y, color, true);
      }
   }

   private static boolean drawNumbers(DrawContext ctx, TextRenderer tr, String key, String plain, List<int[]> cps, List<Style> styles,
         List<Token> toks, int x, int y, int color, boolean shadow, int st, boolean rightAlignAware) {
      long t = now();
      float dur = duration(SCORE);
      boolean any = false;
      NumState[] states = new NumState[toks.size()];
      for (int i = 0; i < toks.size(); i++) {
         Token tk = toks.get(i);
         String k = key + "#" + i;
         NumState s = NUMS.get(k);
         if (s == null) {
            s = new NumState();
            s.from = s.to = tk.value;
            s.fromText = s.toText = tk.text;
            s.start = 0L;
            NUMS.put(k, s);
         } else if (s.to != tk.value || !s.toText.equals(tk.text)) {
            // Carry on from wherever the number currently shows
            float pp = s.start == 0L ? 1.0F : clamp01((t - s.start) / dur);
            s.from = s.from + (s.to - s.from) * cubicOut(pp);
            s.fromText = pp >= 1.0F ? s.toText : format(s.from, tk);
            s.to = tk.value;
            s.toText = tk.text;
            s.start = t;
         }
         s.seen = t;
         states[i] = s;
         if (s.start != 0L && t - s.start < dur + (scoreDelta ? 500L : 0L)) any = true;
      }
      if (!any) return false;

      // Build what each token shows right now
      String[] shown = new String[toks.size()];
      float[] prog = new float[toks.size()];
      for (int i = 0; i < toks.size(); i++) {
         NumState s = states[i];
         Token tk = toks.get(i);
         float p = s.start == 0L ? 1.0F : clamp01((t - s.start) / dur);
         prog[i] = p;
         if (p >= 1.0F) {
            shown[i] = tk.text;
         } else if (st == 1) {
            shown[i] = format(s.from + (s.to - s.from) * cubicOut(p), tk);
         } else if (st == 4) {
            // Slot machine: digits spin then lock in from the left
            StringBuilder b = new StringBuilder();
            int digits = 0;
            for (int c = 0; c < tk.text.length(); c++) if (Character.isDigit(tk.text.charAt(c))) digits++;
            int seen = 0;
            long frame = t / 45L;
            for (int c = 0; c < tk.text.length(); c++) {
               char ch = tk.text.charAt(c);
               if (Character.isDigit(ch)) {
                  float lockAt = (seen + 1.0F) / (digits + 1.0F);
                  if (p < lockAt) ch = (char)('0' + (int)((frame * 7L + seen * 13L + (key.hashCode() & 0xFF)) % 10L));
                  seen++;
               }
               b.append(ch);
            }
            shown[i] = b.toString();
         } else {
            shown[i] = tk.text;
         }
      }

      // Total width now vs what vanilla laid out, so right-aligned numbers stay right-aligned
      int origW = 0;
      int newW = 0;
      for (int c = 0; c < cps.size(); c++) origW += tr.getWidth(Text.literal(new String(Character.toChars(cps.get(c)[0]))).setStyle(styles.get(c)));
      int[] tokW = new int[toks.size()];
      for (int i = 0; i < toks.size(); i++) {
         Style ts = styles.get(Math.min(styles.size() - 1, toks.get(i).start));
         tokW[i] = tr.getWidth(Text.literal(shown[i]).setStyle(ts));
         int ow = 0;
         for (int c = toks.get(i).start; c < toks.get(i).end && c < cps.size(); c++) ow += tr.getWidth(Text.literal(new String(Character.toChars(cps.get(c)[0]))).setStyle(styles.get(c)));
         newW += tokW[i] - ow;
      }
      // A line that is only a number is the right-hand score column
      boolean endsWithNumber = toks.size() == 1 && toks.get(0).start == 0 && toks.get(0).end >= plain.length();
      int cx = x + (rightAlignAware && endsWithNumber ? -newW : 0);

      int ti = 0;
      int c = 0;
      // plain indexes are code points here (one per entry in cps)
      while (c < cps.size()) {
         Token tk = ti < toks.size() ? toks.get(ti) : null;
         if (tk != null && c == tk.start) {
            Style ts = styles.get(c);
            cx += drawToken(ctx, tr, key + "#" + ti, states[ti], tk, shown[ti], prog[ti], ts, cx, y, color, shadow, st, t);
            c = tk.end;
            ti++;
            continue;
         }
         Text ch = Text.literal(new String(Character.toChars(cps.get(c)[0]))).setStyle(styles.get(c));
         ctx.drawText(tr, ch, cx, y, color, shadow);
         cx += tr.getWidth(ch);
         c++;
      }
      return true;
   }

   private static int lerpColor(int a, int b, float t) {
      t = clamp01(t);
      int r = (int)(((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * t));
      int g = (int)(((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * t));
      int bl = (int)((a & 255) + (((b & 255) - (a & 255)) * t));
      return r << 16 | g << 8 | bl;
   }

   private static int drawToken(DrawContext ctx, TextRenderer tr, String key, NumState s, Token tk, String shown, float p, Style ts,
         int x, int y, int color, boolean shadow, int st, long t) {
      boolean up = s.to >= s.from;
      int flashRgb = up ? 0x55FF55 : 0xFF5555;
      TextColor base = ts.getColor();
      int baseRgb = base != null ? base.getRgb() : color & 0xFFFFFF;
      Style live = p < 1.0F ? ts.withColor(TextColor.fromRgb(lerpColor(flashRgb, baseRgb, cubicOut(p)))) : ts;
      Text txt = Text.literal(shown).setStyle(live);
      int w = tr.getWidth(txt);
      if (p >= 1.0F) {
         ctx.drawText(tr, txt, x, y, color, shadow);
      } else if (st == 2) {
         // Odometer: each digit that changed rolls up into place, right digits first
         String from = s.fromText == null ? shown : s.fromText;
         int n = Math.max(from.length(), shown.length());
         String a = pad(from, n);
         String b = pad(shown, n);
         ctx.enableScissor(x - 1, y - 1, x + w + 40, y + 9);
         int cx = x;
         for (int i = n - shown.length(); i < n; i++) {
            char nc = b.charAt(i);
            char oc = a.charAt(i);
            Text ct = Text.literal(String.valueOf(nc)).setStyle(live);
            int cw = tr.getWidth(ct);
            if (nc == oc) {
               ctx.drawText(tr, ct, cx, y, color, shadow);
            } else {
               float delay = (float)(n - 1 - i) / Math.max(1, n) * 0.45F;
               float lp = cubicOut((p - delay) / (1.0F - delay));
               int off = Math.round((1.0F - lp) * 10.0F * (up ? 1 : -1));
               ctx.drawText(tr, ct, cx, y + off, color, shadow);
               if (oc != ' ') ctx.drawText(tr, Text.literal(String.valueOf(oc)).setStyle(live), cx, y + off - 10 * (up ? 1 : -1), color, shadow);
            }
            cx += cw;
         }
         ctx.disableScissor();
      } else if (st == 3) {
         float sc = 1.0F + 0.6F * (1.0F - backOut(p));
         Matrix3x2fStack m = ctx.getMatrices();
         m.pushMatrix();
         m.translate(x + w / 2.0F, y + 4.0F);
         m.scale(sc, sc);
         m.translate(-(x + w / 2.0F), -(y + 4.0F));
         ctx.drawText(tr, txt, x, y, color, shadow);
         m.popMatrix();
      } else if (st == 5) {
         float k = 1.0F - cubicOut(p);
         int dx = (int)Math.round(Math.sin(t * 0.09) * 2.5 * k);
         int dy = (int)Math.round(Math.cos(t * 0.13) * 1.5 * k);
         Style fl = ts.withColor(TextColor.fromRgb(lerpColor(0xFFFFFF, lerpColor(flashRgb, baseRgb, p), p)));
         ctx.drawText(tr, Text.literal(shown).setStyle(fl), x + dx, y + dy, color, shadow);
      } else {
         ctx.drawText(tr, txt, x, y, color, shadow);
      }
      // "+1.2m" floating up and away
      if (scoreDelta && s.start != 0L) {
         float dp = clamp01((t - s.start) / (duration(SCORE) + 500.0F));
         if (dp < 1.0F && s.to != s.from) {
            String d = shortNum(s.to - s.from);
            int a = (int)(255 * (1.0F - dp * dp));
            if (a > 8) {
               Matrix3x2fStack m = ctx.getMatrices();
               m.pushMatrix();
               float fx = x + w / 2.0F;
               float fy = y - 2.0F - cubicOut(dp) * 9.0F;
               m.translate(fx, fy);
               m.scale(0.6F, 0.6F);
               int col = a << 24 | flashRgb;
               ctx.drawText(tr, d, -tr.getWidth(d) / 2, -9, col, true);
               m.popMatrix();
            }
         }
      }
      return w;
   }

   private static String pad(String s, int n) {
      StringBuilder b = new StringBuilder();
      for (int i = s.length(); i < n; i++) b.append(' ');
      return b.append(s).toString();
   }

   // ---------------------------------------------------------------- settings

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("hudAnim", "false"));
      scoreDelta = Boolean.parseBoolean(p.getProperty("hudAnimScoreDelta", "true"));
      for (int i = 0; i < ELEMENTS.length; i++) {
         try {
            style[i] = MathHelper.clamp(Integer.parseInt(p.getProperty("hudAnimStyle" + i, String.valueOf(style[i]))), 0, stylesFor(i).length - 1);
            speed[i] = MathHelper.clamp(Integer.parseInt(p.getProperty("hudAnimSpeed" + i, String.valueOf(speed[i]))), 25, 300);
         } catch (NumberFormatException ignored) {
         }
      }
   }

   public static void save(Properties p) {
      p.setProperty("hudAnim", String.valueOf(enabled));
      p.setProperty("hudAnimScoreDelta", String.valueOf(scoreDelta));
      for (int i = 0; i < ELEMENTS.length; i++) {
         p.setProperty("hudAnimStyle" + i, String.valueOf(style[i]));
         p.setProperty("hudAnimSpeed" + i, String.valueOf(speed[i]));
      }
   }

   private HudAnim() {
   }
}
