package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;

/** DonutSMP region map: a 9x9 grid over -250k..250k showing which region the player is standing in. */
public final class DonutRegionsHud {
   private static final String[] NAMES = {"Oceania", "NA West", "NA East", "Asia", "EU Central", "EU West"};
   private static final int[] COLORS = {0xFFE8821E, 0xFF2F63B8, 0xFF3FA0DC, 0xFFD9B345, 0xFF8DBB4A, 0xFF14A06A};
   private static final int O = 0, W = 1, E = 2, A = 3, C = 4, V = 5;
   private static final int N = 9;
   private static final double WORLD = 250000.0;

   /** Region id per cell, row-major (rows 1-9 north to south, columns A-I west to east). */
   private static final int[] ID = {
      82, 100, 101, 102, 103, 104, 105, 106, 91,
      83, 44, 75, 42, 41, 40, 39, 38, 92,
      84, 45, 14, 13, 12, 11, 10, 37, 93,
      85, 46, 74, 3, 2, 1, 25, 36, 94,
      86, 47, 72, 71, 5, 4, 24, 35, 95,
      87, 51, 17, 9, 8, 7, 23, 34, 96,
      88, 54, 18, 61, 62, 21, 22, 33, 97,
      89, 26, 27, 28, 29, 30, 59, 32, 98,
      90, 107, 108, 109, 110, 111, 112, 113, 99
   };
   private static final int[] REGION = {
      O, W, W, W, E, E, E, E, E,
      O, W, W, W, E, E, E, E, E,
      O, W, W, W, E, E, E, E, E,
      O, O, O, W, E, E, E, E, E,
      A, A, A, A, E, E, E, E, E,
      A, V, V, C, C, C, C, C, E,
      A, V, V, C, C, C, C, C, C,
      C, V, C, C, C, C, C, C, C,
      C, V, V, V, V, V, V, V, C
   };

   private static final int PAD = 8;
   private static final int LABEL = 10;
   private static final int CELL = 13;
   private static final int PITCH = 15;
   private static final int GRID = PITCH * N - 2;
   private static final int WIDTH = PAD + LABEL + GRID + PAD;
   private static final int HEADER = 20;

   private DonutRegionsHud() {
   }

   public static int getWidth() {
      return WIDTH;
   }

   public static int getHeight() {
      int h = HEADER + GRID + 14 + PAD;
      if (VoidCyanClient.donutRegionsShowLegend) h += 3 * 12 + 8;
      if (VoidCyanClient.donutRegionsShowCoords) h += 26;
      return h;
   }

   private static int cellOf(double v) {
      return Math.max(0, Math.min(N - 1, (int)Math.floor((v + WORLD) / (2 * WORLD / N))));
   }

   // ---- drawing ----
   // Drawn in real screen pixels (whole-pixel sizes, so it stays sharp). The 9x9 grid with its numbers and
   // labels is baked into a small texture with a 3x5 pixel font and only rebuilt when the player's cell or the
   // size changes; each frame is then one textured quad plus a few lines of text (was 81 text draws + ~1000 fills).

   private static final net.minecraft.util.Identifier GRID_ID = net.minecraft.util.Identifier.of("voidcyan", "donut_regions_grid");
   /** 3x5 glyphs for 0-9 then A-I, one row per 3 bits (top to bottom). */
   private static final int[][] GLYPHS = {
      {7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1},
      {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7}, {7, 1, 1, 2, 2}, {7, 5, 7, 5, 7}, {7, 5, 7, 1, 7},
      {2, 5, 7, 5, 5}, {6, 5, 6, 5, 6}, {3, 4, 4, 4, 3}, {6, 5, 5, 5, 6}, {7, 4, 6, 4, 7},
      {7, 4, 6, 4, 4}, {3, 4, 5, 5, 3}, {5, 5, 7, 5, 5}, {7, 2, 2, 2, 7}
   };

   private static net.minecraft.client.texture.NativeImageBackedTexture gridTexture;
   private static int bakedCur = -1;
   private static int bakedPitch = -1;
   private static int texW;
   private static int texH;

   /** Real screen pixels per HUD unit for the current frame. */
   private static float u;

   private static int px(float units) {
      return Math.round(units * u);
   }

   /** Whole-pixel font scale closest to the wanted size (in HUD units), never below 1. */
   private static int fontScale(float wanted) {
      return Math.max(1, Math.round(wanted * u));
   }

   private static void text(DrawContext c, TextRenderer tr, String s, int x, int y, int scale, int color) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(scale, scale);
      c.drawText(tr, s, 0, 0, color, false);
      c.getMatrices().popMatrix();
   }

   private static void box(DrawContext c, int x, int y, int w, int h, int color) {
      com.voidcyan.client.screen.GuiStyle.roundedRect(c, x, y, w, h, Math.max(1, px(1.5F)), color);
   }

   private static int glyphIndex(char ch) {
      return ch >= '0' && ch <= '9' ? ch - '0' : ch >= 'A' && ch <= 'I' ? 10 + ch - 'A' : -1;
   }

   private static int pixelTextWidth(String s, int scale) {
      return (s.length() * 4 - 1) * scale;
   }

   private static void pixelText(net.minecraft.client.texture.NativeImage img, String s, int x, int y, int scale, int argb) {
      for (int k = 0; k < s.length(); k++) {
         int g = glyphIndex(s.charAt(k));
         if (g < 0) continue;
         for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 3; col++) {
               if ((GLYPHS[g][row] >> (2 - col) & 1) == 0) continue;
               fillImg(img, x + (k * 4 + col) * scale, y + row * scale, scale, scale, argb);
            }
         }
      }
   }

   private static void fillImg(net.minecraft.client.texture.NativeImage img, int x, int y, int w, int h, int argb) {
      int x1 = Math.max(0, x), y1 = Math.max(0, y), x2 = Math.min(img.getWidth(), x + w), y2 = Math.min(img.getHeight(), y + h);
      for (int yy = y1; yy < y2; yy++) {
         for (int xx = x1; xx < x2; xx++) img.setColorArgb(xx, yy, argb);
      }
   }

   /** Rectangle with rounded corners of radius r. */
   private static void roundImg(net.minecraft.client.texture.NativeImage img, int x, int y, int w, int h, int r, int argb) {
      for (int yy = 0; yy < h; yy++) {
         int dy = yy < r ? r - yy : yy >= h - r ? yy - (h - r - 1) : 0;
         int in = dy == 0 ? 0 : r - (int)Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)) + 0.5);
         fillImg(img, x + in, y + yy, w - 2 * in, 1, argb);
      }
   }

   /** Rebuilds the grid texture (cells, ids, highlight, row/column labels) for the current size and cell. */
   private static void bakeGrid(int cur, int pitch, int cell, int labelW, int labelS, int cellS, int b) {
      int grid = pitch * N - (pitch - cell);
      int w = labelW + grid;
      int h = grid + Math.max(1, pitch / 4) + 5 * labelS + 1;
      var img = new net.minecraft.client.texture.NativeImage(w, h, false);
      fillImg(img, 0, 0, w, h, 0);
      int r = Math.max(1, Math.round(1.5F * u));
      for (int row = 0; row < N; row++) {
         String rl = String.valueOf(row + 1);
         pixelText(img, rl, (labelW - pixelTextWidth(rl, labelS)) / 2, row * pitch + (cell - 5 * labelS) / 2, labelS, 0xFF8A93A6);
         for (int col = 0; col < N; col++) {
            int i = row * N + col;
            int x = labelW + col * pitch, y = row * pitch;
            if (i == cur) {
               roundImg(img, x - b, y - b, cell + 2 * b, cell + 2 * b, r + b, 0xFFFFFFFF);
               roundImg(img, x, y, cell, cell, r, COLORS[REGION[i]]);
               continue;
            }
            roundImg(img, x, y, cell, cell, r, COLORS[REGION[i]]);
            String s = String.valueOf(ID[i]);
            pixelText(img, s, x + (cell - pixelTextWidth(s, cellS)) / 2, y + (cell - 5 * cellS) / 2, cellS, 0xFFFFFFFF);
         }
      }
      for (int col = 0; col < N; col++) {
         String s = String.valueOf((char)('A' + col));
         pixelText(img, s, labelW + col * pitch + (cell - pixelTextWidth(s, labelS)) / 2, grid + Math.max(1, pitch / 4), labelS, 0xFF8A93A6);
      }

      var tm = MinecraftClient.getInstance().getTextureManager();
      if (gridTexture != null) tm.destroyTexture(GRID_ID);
      gridTexture = new net.minecraft.client.texture.NativeImageBackedTexture(() -> "voidcyan donut regions", img);
      tm.registerTexture(GRID_ID, gridTexture);
      texW = w;
      texH = h;
   }

   public static void render(DrawContext context) {
      if (!VoidCyanClient.isDonutRegionsEnabled) return;
      MinecraftClient client = MinecraftClient.getInstance();
      boolean inEditor = client.currentScreen instanceof com.voidcyan.client.screen.EditHudScreen;
      if (client.player == null || (client.currentScreen != null && !inEditor)) return;
      TextRenderer tr = client.textRenderer;
      double wx = client.player.getX();
      double wz = client.player.getZ();
      int cur = cellOf(wz) * N + cellOf(wx);

      // Switch to real-pixel space at a whole-pixel origin.
      var m = context.getMatrices();
      float sf = (float)client.getWindow().getScaleFactor();
      u = m.m00() * sf;
      int ox = Math.round(m.m20() * sf);
      int oy = Math.round(m.m21() * sf);
      m.pushMatrix();
      m.identity();
      m.scale(1.0F / sf, 1.0F / sf);
      m.translate(ox, oy);

      int pad = px(PAD);
      int pitch = Math.max(3, px(PITCH));
      int gap = Math.max(1, px(2));
      int cell = pitch - gap;
      int labelW = px(LABEL);
      int gx = pad + labelW;
      int gy = px(HEADER);
      int grid = pitch * N - gap;
      int width = gx + grid + pad;
      int height = px(getHeight());
      int b = Math.max(1, px(1));

      if (gridTexture == null || cur != bakedCur || pitch != bakedPitch) {
         int labelS = Math.max(1, Math.round(5.6F * u / 5.0F));
         int cellS = Math.max(1, Math.round(4.3F * u / 5.0F));
         while (cellS > 1 && pixelTextWidth("113", cellS) > cell - 2) cellS--;
         bakeGrid(cur, pitch, cell, labelW, labelS, cellS, b);
         bakedCur = cur;
         bakedPitch = pitch;
      }

      box(context, 0, 0, width, height, 0x60FFFFFF & (VoidCyanClient.getPrimaryColor() | 0xFF000000));
      box(context, b, b, width - 2 * b, height - 2 * b, 0xF0141824);
      context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, GRID_ID, pad, gy, 0.0F, 0.0F, texW, texH, texW, texH);

      int big = fontScale(1.0F);
      text(context, tr, "DONUT REGIONS", pad, px(8), fontScale(0.75F), 0xFF8A93A6);
      String name = NAMES[REGION[cur]];
      int nameW = tr.getWidth(name) * big;
      int headerY = px(7);
      text(context, tr, name, width - pad - nameW, headerY, big, COLORS[REGION[cur]]);
      String id = String.valueOf(ID[cur]);
      text(context, tr, id, width - pad - nameW - px(4) - tr.getWidth(id) * big, headerY, big, 0xFFFFFFFF);

      int y = gy + grid + px(18);
      if (VoidCyanClient.donutRegionsShowLegend) {
         int[] order = {C, W, V, A, E, O};
         String[] names = {"EU Central", "NA West", "EU West", "Asia", "NA East", "Oceania"};
         int legend = fontScale(0.85F);
         int dot = Math.max(3, px(7));
         for (int k = 0; k < 6; k++) {
            int lx = pad + (k % 2) * px(76);
            int ly = y + (k / 2) * px(12);
            context.fill(lx, ly + px(1.5F), lx + dot, ly + px(1.5F) + dot, COLORS[order[k]]);
            text(context, tr, names[k], lx + px(11), ly + px(1.5F), legend, 0xFFD8DEEB);
         }
         y += px(3 * 12 + 8);
      }

      if (VoidCyanClient.donutRegionsShowCoords) {
         context.fill(pad, y - px(4), width - pad, y - px(4) + b, 0x20FFFFFF);
         text(context, tr, "X: " + (int)Math.floor(wx) + "  Z: " + (int)Math.floor(wz), pad, y + px(1), big, 0xFFE6EAF2);
         text(context, tr, "-250k..250k  -250k..250k", pad, y + px(13), fontScale(0.7F), 0xFF6B7488);
      }

      m.popMatrix();
   }
}
