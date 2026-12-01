package com.voidcyan.client.screen;

import com.voidcyan.client.util.ClientFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * GUI Customizer: each part of the main GUI (brand header, sidebar, search bar, module cards...) can get its own material,
 * colors, font and text size. A part that was never touched draws exactly as before; only edited parts go through here.
 */
public final class GuiParts {
   public static final int BRAND = 0, SIDEBAR = 1, CATEGORIES = 2, PROFILE = 3, TITLE = 4, SEARCH = 5, SORT = 6, CARDS = 7, CONTENT = 8, WINDOW = 9;
   public static final String[] NAMES = {"Brand Header", "Sidebar", "Categories", "Profile Card", "Page Title", "Search Bar", "Sort Buttons", "Module Cards", "Content Panel", "Window"};
   public static final String[] DESCS = {"Client title, logo & subtitle", "The panel on the left", "Category buttons & labels", "Your head, name & page buttons",
      "The big title over the list", "The search box", "A-Z and Enabled buttons", "Every module button", "The area behind the list", "The whole window body"};
   /** -1 (no material) keeps the part's own look. */
   public static final String[] MATERIALS = {"Solid", "Glass", "Frosted", "Gradient", "Outline", "Neon"};
   public static final String[] MODES = {"Side Preview", "Right-Click Panel"};
   public static final int COUNT = NAMES.length;

   /** 0: the customizer is its own screen with the GUI shown beside it. 1: right-click a part of the GUI and a panel slides in on the right. */
   public static int editorMode = 1;

   public static final int[] material = new int[COUNT];
   public static final int[] fill = new int[COUNT];
   public static final int[] border = new int[COUNT];
   public static final int[] fillOpacity = new int[COUNT];
   public static final int[] font = new int[COUNT];
   public static final int[] textColor = new int[COUNT];
   public static final int[] textOpacity = new int[COUNT];
   public static final int[] textSize = new int[COUNT];

   /** The part being drawn right now (its text and backgrounds use its settings), or -1. */
   public static int cur = -1;

   static {
      resetAll();
   }

   private GuiParts() {
   }

   public static void reset(int p) {
      material[p] = -1;
      fill[p] = -1;
      border[p] = -1;
      fillOpacity[p] = 100;
      resetText(p);
   }

   public static void resetText(int p) {
      font[p] = -1;
      textColor[p] = -1;
      textOpacity[p] = 100;
      textSize[p] = 100;
   }

   public static void resetAll() {
      for (int i = 0; i < COUNT; i++) reset(i);
   }

   /** The part's background was changed. */
   public static boolean bgCustom(int p) {
      return p >= 0 && p < COUNT && (material[p] >= 0 || fill[p] >= 0 || border[p] >= 0 || fillOpacity[p] != 100);
   }

   /** The part's text was changed. */
   public static boolean textCustom(int p) {
      return p >= 0 && p < COUNT && (font[p] >= 0 || textColor[p] >= 0 || textOpacity[p] != 100 || textSize[p] != 100);
   }

   public static boolean custom(int p) {
      return bgCustom(p) || textCustom(p);
   }

   /** The part this one sits in (its text settings fall back to that part's), or -1. */
   public static int parent(int p) {
      return switch (p) {
         case BRAND, CATEGORIES, PROFILE -> SIDEBAR;
         case TITLE, SEARCH, SORT, CARDS -> CONTENT;
         case SIDEBAR, CONTENT -> WINDOW;
         default -> -1;
      };
   }

   /** Font for text in part p: its own, else the nearest part around it that has one, else -1. */
   public static int fontOf(int p) {
      for (int q = p; q >= 0 && q < COUNT; q = parent(q)) if (font[q] >= 0) return font[q];
      return -1;
   }

   private static int colorOf(int p) {
      for (int q = p; q >= 0 && q < COUNT; q = parent(q)) if (textColor[q] >= 0) return textColor[q];
      return -1;
   }

   private static int opacityOf(int p) {
      for (int q = p; q >= 0 && q < COUNT; q = parent(q)) if (textOpacity[q] != 100) return textOpacity[q];
      return 100;
   }

   private static int sizeOf(int p) {
      for (int q = p; q >= 0 && q < COUNT; q = parent(q)) if (textSize[q] != 100) return textSize[q];
      return 100;
   }

   /** Text in part p looks different, set on the part itself or on a part around it. */
   public static boolean textStyled(int p) {
      for (int q = p; q >= 0 && q < COUNT; q = parent(q)) if (textCustom(q)) return true;
      return false;
   }

   public static int edited() {
      int n = 0;
      for (int i = 0; i < COUNT; i++) if (custom(i)) n++;
      return n;
   }

   public static void applyAll(int from) {
      for (int i = 0; i < COUNT; i++) {
         if (i == from) continue;
         material[i] = material[from];
         fill[i] = fill[from];
         border[i] = border[from];
         fillOpacity[i] = fillOpacity[from];
      }
   }

   // ---- Ready-made looks: a material per part ------------------------------------------------------

   public static final String[] LOOKS = {"Untouched", "Glass", "Frosted", "Neon Edge", "Wireframe", "Soft Gradient", "Solid Dark"};
   public static final String[] LOOK_DESCS = {"Every part back to normal", "See-through panels with a light edge", "Milky panels", "Glowing outlines",
      "Outlines only", "Fades on every panel", "Flat and opaque"};

   public static void applyLook(int look) {
      resetAll();
      switch (look) {
         case 1 -> {
            set(1, WINDOW, SIDEBAR, CONTENT, CARDS, SEARCH, PROFILE, SORT);
            fillOpacity[WINDOW] = 70;
         }
         case 2 -> set(2, WINDOW, SIDEBAR, CONTENT, CARDS, SEARCH, PROFILE, SORT);
         case 3 -> {
            set(5, CARDS, SEARCH, PROFILE, SORT);
            set(0, SIDEBAR, CONTENT);
            fill[SIDEBAR] = 0x07070C;
            fill[CONTENT] = 0x0A0A12;
         }
         case 4 -> set(4, SIDEBAR, CONTENT, CARDS, SEARCH, PROFILE, SORT, CATEGORIES);
         case 5 -> set(3, SIDEBAR, CARDS, SEARCH, PROFILE);
         case 6 -> {
            set(0, WINDOW, SIDEBAR, CONTENT, CARDS, SEARCH, PROFILE, SORT);
            fill[WINDOW] = 0x0B0C10;
            fill[SIDEBAR] = 0x08090C;
            fill[CONTENT] = 0x101218;
            fill[CARDS] = 0x171A22;
         }
         default -> {
         }
      }
   }

   private static void set(int mat, int... parts) {
      for (int p : parts) material[p] = mat;
   }

   // ---- Where each part is on screen (filled in while the GUI draws) --------------------------------

   private static final List<int[]> MARKS = new ArrayList<>();

   public static void beginFrame() {
      MARKS.clear();
      cur = -1;
   }

   public static void mark(int part, int x, int y, int w, int h) {
      if (w > 0 && h > 0) MARKS.add(new int[]{part, x, y, w, h});
   }

   /** The smallest part under the point (the brand header wins over the sidebar it sits in), or -1. */
   public static int at(double mx, double my) {
      int best = -1;
      long area = Long.MAX_VALUE;
      for (int[] m : MARKS) {
         if (mx >= m[1] && mx < m[1] + m[3] && my >= m[2] && my < m[2] + m[4] && (long)m[3] * m[4] < area) {
            area = (long)m[3] * m[4];
            best = m[0];
         }
      }
      return best;
   }

   /** {x, y, w, h} of a part (the first drawn rect for it), or null. */
   public static int[] rect(int part) {
      for (int[] m : MARKS) if (m[0] == part) return new int[]{m[1], m[2], m[3], m[4]};
      return null;
   }

   /** Outline round a part with its name on a tag (hover / selection highlight in the editor). */
   public static void highlight(DrawContext c, TextRenderer tr, int part, int argb, boolean label) {
      int[] r = rect(part);
      if (r == null) return;
      Round.outline(c, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 4, argb);
      Round.outline(c, r[0], r[1], r[2], r[3], 3, (argb >>> 24) / 3 << 24 | argb & 0xFFFFFF);
      if (!label) return;
      String s = NAMES[part];
      int w = tr.getWidth(s) + 8;
      int ty = r[1] - 12 >= 0 ? r[1] - 12 : r[1] + 1;
      Round.rect(c, r[0], ty, w, 11, 3, 0xF0000000 | argb & 0xFFFFFF);
      c.drawText(tr, Text.literal(s), r[0] + 4, ty + 2, bright(argb) ? 0xFF101218 : 0xFFFFFFFF, false);
   }

   static boolean bright(int rgb) {
      return ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10 > 160;
   }

   // ---- Drawing -------------------------------------------------------------------------------------

   /**
    * Draws an edited part's background with its material and returns true; returns false (draw nothing) when the part was
    * never changed, so the caller draws its normal look. defFill / defBorder are what the part would have used (ARGB);
    * anim is how far the GUI has faded in (0-1).
    */
   public static boolean bg(DrawContext c, int part, int x, int y, int w, int h, int r, int defFill, int defBorder, float anim) {
      if (!bgCustom(part) || w <= 0 || h <= 0) return false;
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      int baseA = defFill >>> 24;
      float k = Math.max(0, Math.min(100, fillOpacity[part])) / 100.0F;
      int acc = GuiLook.accent() & 0xFFFFFF;
      int fRgb = fill[part] >= 0 ? fill[part] & 0xFFFFFF : defFill & 0xFFFFFF;
      int bRgb = border[part] >= 0 ? border[part] & 0xFFFFFF : material[part] >= 3 ? acc : defBorder & 0xFFFFFF;
      int fa = (int)(255 * k * Math.max(0.0F, Math.min(1.0F, anim)));
      if (fa <= 2 && baseA <= 2) return true;
      switch (material[part]) {
         case 1 -> {
            // Glass: see-through tint, bright top edge, thin light outline
            Round.rect(c, x, y, w, h, r, a(fa * 0.32F) | fRgb);
            c.fillGradient(x + r, y + 1, x + w - r, y + Math.min(h, 14), a(fa * 0.14F) | 0xFFFFFF, 0);
            Round.outline(c, x, y, w, h, r, a(fa * 0.30F) | (border[part] >= 0 ? bRgb : 0xFFFFFF));
         }
         case 2 -> {
            // Frosted: milky, mostly opaque, soft white edge
            Round.rect(c, x, y, w, h, r, a(fa * 0.78F) | GuiStyle.blend(fRgb, 0xFFFFFF, 0.14F) & 0xFFFFFF);
            Round.rect(c, x, y, w, h, r, a(fa * 0.10F) | 0xFFFFFF);
            Round.outline(c, x, y, w, h, r, a(fa * 0.38F) | (border[part] >= 0 ? bRgb : 0xFFFFFF));
         }
         case 3 -> {
            // Gradient: fill color at the top fading to the border / theme color at the bottom
            gradientRect(c, x, y, w, h, r, a(fa * 0.92F) | fRgb, a(fa * 0.92F) | GuiStyle.blend(fRgb, bRgb, 0.55F) & 0xFFFFFF);
            Round.outline(c, x, y, w, h, r, a(fa * 0.35F) | bRgb);
         }
         case 4 -> {
            // Outline: just an edge (a whisper of fill so text stays readable)
            Round.rect(c, x, y, w, h, r, a(fa * 0.08F) | fRgb);
            Round.outline(c, x, y, w, h, r, a(fa * 0.9F) | bRgb);
         }
         case 5 -> {
            // Neon: glow round a dark body with a bright edge
            Round.shadow(c, x, y, w, h, r, 7, a(fa * 0.55F) | bRgb);
            Round.rect(c, x, y, w, h, r, a(fa * 0.9F) | fRgb);
            Round.outline(c, x, y, w, h, r, a(fa) | bRgb);
            Round.outline(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), a(fa * 0.35F) | bRgb);
         }
         default -> {
            // Solid (also a part that only had its colors changed): opaque fill and a 1px edge
            int alpha = material[part] == 0 ? fa : (int)(baseA * k);
            Round.rect(c, x, y, w, h, r, a(alpha) | fRgb);
            if (border[part] >= 0 || (defBorder >>> 24) > 0) Round.outline(c, x, y, w, h, r, a((border[part] >= 0 ? 200.0F * anim : defBorder >>> 24) * Math.max(k, 0.4F)) | bRgb);
         }
      }
      return true;
   }

   /** A plate behind a part that normally has none (brand header, page title) once its background is edited. */
   public static void plate(DrawContext c, int part, int x, int y, int w, int h, int r, float anim) {
      if (!bgCustom(part)) return;
      int al = (int)(anim * 255.0F);
      bg(c, part, x, y, w, h, r, (int)(al * 0.6F) << 24 | 0x12151C, (int)(al * 0.25F) << 24 | 0xFFFFFF, anim);
   }

   private static int a(float alpha) {
      return Math.max(0, Math.min(255, (int)alpha)) << 24;
   }

   /** Rounded rect with a vertical gradient: the shape is drawn in bands, each clipped to its slice. */
   static void gradientRect(DrawContext c, int x, int y, int w, int h, int r, int top, int bottom) {
      if (w <= 0 || h <= 0) return;
      r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
      // Smooth vertical fade: the middle column full height, then the side strips between the corners
      c.fillGradient(x + r, y, x + w - r, y + h, top, bottom);
      if (r <= 0) return;
      int midTop = lerpArgb(top, bottom, r / (float)h), midBottom = lerpArgb(top, bottom, (h - r) / (float)h);
      c.fillGradient(x, y + r, x + r, y + h - r, midTop, midBottom);
      c.fillGradient(x + w - r, y + r, x + w, y + h - r, midTop, midBottom);
      // The rounded corners, each in the color at its height
      int ct = lerpArgb(top, bottom, r * 0.5F / h), cb = lerpArgb(top, bottom, 1.0F - r * 0.5F / h);
      corner(c, x, y, w, h, r, x, y, ct);
      corner(c, x, y, w, h, r, x + w - r, y, ct);
      corner(c, x, y, w, h, r, x, y + h - r, cb);
      corner(c, x, y, w, h, r, x + w - r, y + h - r, cb);
   }

   private static void corner(DrawContext c, int x, int y, int w, int h, int r, int cx, int cy, int argb) {
      c.enableScissor(cx, cy, cx + r, cy + r);
      Round.rect(c, x, y, w, h, r, argb);
      c.disableScissor();
   }

   static int lerpArgb(int a, int b, float t) {
      int aa = a >>> 24, ba = b >>> 24;
      int al = (int)(aa + (ba - aa) * t);
      return al << 24 | GuiStyle.blend(a & 0xFFFFFF, b & 0xFFFFFF, t) & 0xFFFFFF;
   }

   /**
    * Text of the part being drawn, with its font, color, opacity and size. Returns false when the part's text is untouched
    * (the caller draws it normally).
    */
   public static boolean text(DrawContext c, TextRenderer tr, String s, int x, int y, int argb, boolean shadow, boolean centered) {
      int p = cur;
      if (!textStyled(p)) return false;
      int f = fontOf(p);
      return draw(c, tr, f >= 0 ? ClientFonts.sample(f, s) : Text.literal(s), p, x, y, argb, shadow, centered, true);
   }

   /** Styled text (letters with their own colors) in the part being drawn; a part text color makes it one color again. */
   public static boolean text(DrawContext c, TextRenderer tr, Text t, int x, int y, int argb, boolean shadow, boolean centered) {
      int p = cur;
      if (!textStyled(p)) return false;
      if (colorOf(p) >= 0) return text(c, tr, t.getString(), x, y, argb, shadow, centered);
      int f = fontOf(p);
      Text styled = f >= 0 ? Text.empty().setStyle(ClientFonts.sample(f, "").getStyle()).append(t) : t;
      return draw(c, tr, styled, p, x, y, argb, shadow, centered, false);
   }

   private static boolean draw(DrawContext c, TextRenderer tr, Text t, int p, int x, int y, int argb, boolean shadow, boolean centered, boolean recolor) {
      int col = colorOf(p);
      int rgb = recolor && col >= 0 ? col : argb & 0xFFFFFF;
      int al = (int)((argb >>> 24) * Math.max(0, Math.min(100, opacityOf(p))) / 100.0F);
      if (al <= 3) return true;
      float k = Math.max(50, Math.min(250, sizeOf(p))) / 100.0F;
      int tw = tr.getWidth(t);
      c.getMatrices().pushMatrix();
      // Grows from the middle of the line (and from the center for centered text) so it stays where it was
      c.getMatrices().translate(x, y + 4.0F);
      c.getMatrices().scale(k, k);
      c.drawText(tr, t, centered ? -tw / 2 : 0, -4, al << 24 | rgb, shadow);
      c.getMatrices().popMatrix();
      return true;
   }

   // ---- Saving ----------------------------------------------------------------------------------------

   public static void save(Properties p) {
      p.setProperty("guiParts.mode", String.valueOf(editorMode));
      for (int i = 0; i < COUNT; i++) {
         String key = "guiParts." + i;
         if (!custom(i)) {
            p.remove(key);
            continue;
         }
         p.setProperty(key, material[i] + "," + fill[i] + "," + border[i] + "," + fillOpacity[i] + "," + ClientFonts.code(font[i]) + "," + textColor[i] + "," + textOpacity[i] + "," + textSize[i]);
      }
   }

   public static void load(Properties p) {
      try {
         editorMode = Math.max(0, Math.min(MODES.length - 1, Integer.parseInt(p.getProperty("guiParts.mode", "1").trim())));
      } catch (Exception ignored) {
      }
      for (int i = 0; i < COUNT; i++) {
         reset(i);
         String v = p.getProperty("guiParts." + i);
         if (v == null) continue;
         try {
            String[] f = v.split(",");
            material[i] = Math.max(-1, Math.min(MATERIALS.length - 1, Integer.parseInt(f[0].trim())));
            fill[i] = Integer.parseInt(f[1].trim());
            border[i] = Integer.parseInt(f[2].trim());
            fillOpacity[i] = Math.max(0, Math.min(100, Integer.parseInt(f[3].trim())));
            font[i] = ClientFonts.fromCode(Integer.parseInt(f[4].trim()), -1);
            textColor[i] = Integer.parseInt(f[5].trim());
            textOpacity[i] = Math.max(0, Math.min(100, Integer.parseInt(f[6].trim())));
            textSize[i] = Math.max(50, Math.min(250, Integer.parseInt(f[7].trim())));
         } catch (Exception e) {
            reset(i);
         }
      }
   }
}
