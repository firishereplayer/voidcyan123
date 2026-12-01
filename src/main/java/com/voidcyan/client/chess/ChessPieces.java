package com.voidcyan.client.chess;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Chess pieces in two styles. Smooth (default): classic Staunton-like silhouettes built from shapes at 96 px, with a
 * bevel lit from the top left, a gradient body and a dark outline (black pieces get a lighter rim so they read on dark
 * squares). Pixel: 16 px pixel art.
 */
public final class ChessPieces {
   public static final String[] STYLES = {"Smooth", "Pixel"};
   public static int style = 0;
   private static final int S = 96;

   private static final String[][] MASKS = {
      {"................", "................", "................", "......####......", ".....######.....", ".....######.....", "......####......",
         ".....######.....", "......####......", "......####......", ".....######.....", "....########....", "...##########...", "...##########...",
         "................", "................"},
      {"................", "................", "......##........", ".....####.......", "....#######.....", "...#########....", "..####.#####....",
         "..##########....", "...###..####....", ".......#####....", "......######....", ".....#######....", "....#########...", "...##########...",
         "...##########...", "................"},
      {"................", ".......##.......", "......####......", ".....###.##.....", ".....##.###.....", ".....######.....", "......####......",
         "......####......", ".....######.....", "......####......", "......####......", ".....######.....", "...##########...", "...##########...",
         "................", "................"},
      {"................", "................", "...##..##..##...", "...##########...", "....########....", ".....######.....", ".....######.....",
         ".....######.....", ".....######.....", ".....######.....", "....########....", "...##########...", "...##########...", "..############..",
         "................", "................"},
      {"................", "..#....##....#..", "..##..####..##..", "...##.####.##...", "...##########...", "....########....", "....########....",
         ".....######.....", ".....######.....", ".....######.....", "....########....", "...##########...", "...##########...", "..############..",
         "................", "................"},
      {".......##.......", "......####......", ".......##.......", "....##.##.##....", "...##########...", "...##########...", "....########....",
         ".....######.....", ".....######.....", ".....######.....", "....########....", "...##########...", "...##########...", "..############..",
         "................", "................"}
   };
   private static final Identifier[][] IDS = new Identifier[2][12];

   private ChessPieces() {
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_chess", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   /** Texture for a signed piece (+ white, - black) in the chosen style. Smooth ones are 96 px, pixel ones 16 px. */
   public static Identifier of(int piece) {
      return of(piece, style);
   }

   public static Identifier of(int piece, int st) {
      int t = Math.abs(piece) - 1, i = t + (piece < 0 ? 6 : 0);
      if (IDS[st][i] == null) {
         NativeImage img = st == 1 ? pixel(MASKS[t], piece > 0) : smooth(t + 1, piece > 0);
         Identifier id = Identifier.of("voidcyan", "chess/" + STYLES[st].toLowerCase() + i);
         MinecraftClient.getInstance().getTextureManager().registerTexture(id, st == 1 ? new NativeImageBackedTexture(() -> "voidcyan_chess", img) : new Smooth(img));
         IDS[st][i] = id;
      }
      return IDS[st][i];
   }

   /** Texture size of the style (for drawTexture). */
   public static int size(int st) {
      return st == 1 ? 16 : S;
   }

   public static int size() {
      return size(style);
   }

   // ---- smooth pieces ----

   /** Is (x, y) (0..1, y down) inside piece type t? */
   static boolean inside(int t, float x, float y) {
      boolean base = rbox(x, y, 0.17F, 0.855F, 0.83F, 0.935F, 0.03F) || rbox(x, y, 0.23F, 0.80F, 0.77F, 0.875F, 0.025F);
      switch (t) {
         case ChessGame.PAWN -> {
            return base || body(x, y, 0.50F, 0.82F, 0.10F, 0.22F, 0.03F) || ellipse(x, y, 0.5F, 0.505F, 0.155F, 0.036F) || circle(x, y, 0.5F, 0.335F, 0.135F);
         }
         case ChessGame.ROOK -> {
            if (y < 0.235F && y > 0.15F && (Math.abs(x - 0.395F) < 0.035F || Math.abs(x - 0.605F) < 0.035F)) return base;
            return base || body(x, y, 0.36F, 0.82F, 0.165F, 0.21F, 0.02F) || rbox(x, y, 0.26F, 0.15F, 0.74F, 0.345F, 0.02F)
               || rbox(x, y, 0.235F, 0.32F, 0.765F, 0.38F, 0.015F);
         }
         case ChessGame.BISHOP -> {
            boolean slit = seg(x, y, 0.47F, 0.41F, 0.585F, 0.285F) < 0.017F && y > 0.25F;
            boolean mitre = ellipse(x, y, 0.5F, 0.385F, 0.135F, 0.185F) || triangle(x, y, 0.5F, 0.17F, 0.4F, 0.3F, 0.6F, 0.3F);
            return base || body(x, y, 0.56F, 0.82F, 0.08F, 0.20F, 0.04F) || ellipse(x, y, 0.5F, 0.56F, 0.155F, 0.035F) || (mitre && !slit)
               || circle(x, y, 0.5F, 0.14F, 0.05F);
         }
         case ChessGame.QUEEN -> {
            boolean crown = rbox(x, y, 0.31F, 0.30F, 0.69F, 0.41F, 0.02F);
            float[] px = {0.27F, 0.385F, 0.5F, 0.615F, 0.73F}, py = {0.19F, 0.155F, 0.13F, 0.155F, 0.19F};
            for (int k = 0; k < 5; k++) {
               crown |= triangle(x, y, px[k], py[k] + 0.02F, px[k] - 0.07F, 0.36F, px[k] + 0.07F, 0.36F) && y > 0.17F;
               crown |= circle(x, y, px[k], py[k], 0.042F);
            }
            return base || body(x, y, 0.40F, 0.82F, 0.095F, 0.215F, 0.05F) || ellipse(x, y, 0.5F, 0.42F, 0.17F, 0.035F) || crown;
         }
         case ChessGame.KING -> {
            boolean cross = rbox(x, y, 0.468F, 0.04F, 0.532F, 0.235F, 0.01F) || rbox(x, y, 0.405F, 0.09F, 0.595F, 0.15F, 0.01F);
            boolean crown = ellipse(x, y, 0.5F, 0.33F, 0.17F, 0.105F) && y > 0.22F || rbox(x, y, 0.31F, 0.32F, 0.69F, 0.41F, 0.02F);
            return base || body(x, y, 0.40F, 0.82F, 0.10F, 0.215F, 0.05F) || ellipse(x, y, 0.5F, 0.42F, 0.17F, 0.035F) || crown || cross;
         }
         case ChessGame.KNIGHT -> {
            if (circle(x, y, 0.385F, 0.295F, 0.024F)) return base;
            return base || polygon(x, y, KNIGHT);
         }
         default -> {
            return base;
         }
      }
   }

   private static final float[] KNIGHT = {0.71F, 0.82F, 0.73F, 0.62F, 0.71F, 0.46F, 0.67F, 0.32F, 0.61F, 0.22F, 0.535F, 0.155F, 0.51F, 0.075F, 0.455F, 0.155F,
      0.385F, 0.185F, 0.30F, 0.265F, 0.22F, 0.365F, 0.165F, 0.44F, 0.175F, 0.505F, 0.245F, 0.535F, 0.335F, 0.505F, 0.43F, 0.47F, 0.36F, 0.60F, 0.30F, 0.72F,
      0.29F, 0.82F};

   private static boolean circle(float x, float y, float cx, float cy, float r) {
      float dx = x - cx, dy = y - cy;
      return dx * dx + dy * dy <= r * r;
   }

   private static boolean ellipse(float x, float y, float cx, float cy, float rx, float ry) {
      float dx = (x - cx) / rx, dy = (y - cy) / ry;
      return dx * dx + dy * dy <= 1.0F;
   }

   private static boolean rbox(float x, float y, float x0, float y0, float x1, float y1, float r) {
      float cx = Math.max(x0 + r, Math.min(x1 - r, x)), cy = Math.max(y0 + r, Math.min(y1 - r, y));
      float dx = x - cx, dy = y - cy;
      return x >= x0 && x <= x1 && y >= y0 && y <= y1 && dx * dx + dy * dy <= r * r;
   }

   /** A waisted column centered at x = 0.5, half width w0 at the top to w1 at the bottom, pinched by `pinch`. */
   private static boolean body(float x, float y, float y0, float y1, float w0, float w1, float pinch) {
      if (y < y0 || y > y1) return false;
      float t = (y - y0) / (y1 - y0);
      float w = w0 + (w1 - w0) * t * t - pinch * (float)Math.sin(Math.PI * t) * 0.5F;
      return Math.abs(x - 0.5F) <= w;
   }

   private static float seg(float px, float py, float ax, float ay, float bx, float by) {
      float dx = bx - ax, dy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
      float ex = ax + dx * t - px, ey = ay + dy * t - py;
      return (float)Math.sqrt(ex * ex + ey * ey);
   }

   private static boolean triangle(float x, float y, float ax, float ay, float bx, float by, float cx, float cy) {
      float d1 = (x - bx) * (ay - by) - (ax - bx) * (y - by);
      float d2 = (x - cx) * (by - cy) - (bx - cx) * (y - cy);
      float d3 = (x - ax) * (cy - ay) - (cx - ax) * (y - ay);
      boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
      return !(neg && pos);
   }

   private static boolean polygon(float x, float y, float[] p) {
      boolean in = false;
      int n = p.length / 2;
      for (int i = 0, j = n - 1; i < n; j = i++) {
         float xi = p[i * 2], yi = p[i * 2 + 1], xj = p[j * 2], yj = p[j * 2 + 1];
         if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
      }
      return in;
   }

   /** Supersampled coverage, then a bevel from the distance to the edge, lit from the top left. */
   static NativeImage smooth(int t, boolean white) {
      int ss = 3;
      float[] cov = new float[S * S];
      boolean[] in = new boolean[S * S];
      for (int y = 0; y < S; y++) {
         for (int x = 0; x < S; x++) {
            int hit = 0;
            for (int sy = 0; sy < ss; sy++) for (int sx = 0; sx < ss; sx++) if (inside(t, (x + (sx + 0.5F) / ss) / S, (y + (sy + 0.5F) / ss) / S)) hit++;
            cov[y * S + x] = hit / (float)(ss * ss);
            in[y * S + x] = cov[y * S + x] >= 0.5F;
         }
      }
      // Distance (px) from each inside pixel to the nearest outside one (two-pass chamfer)
      float[] d = new float[S * S];
      float big = 1.0E4F;
      for (int i = 0; i < d.length; i++) d[i] = in[i] ? big : 0.0F;
      for (int y = 0; y < S; y++) {
         for (int x = 0; x < S; x++) {
            int i = y * S + x;
            if (d[i] == 0.0F) continue;
            float v = d[i];
            if (x > 0) v = Math.min(v, d[i - 1] + 1.0F);
            if (y > 0) v = Math.min(v, d[i - S] + 1.0F);
            if (x > 0 && y > 0) v = Math.min(v, d[i - S - 1] + 1.414F);
            if (x < S - 1 && y > 0) v = Math.min(v, d[i - S + 1] + 1.414F);
            if (x == 0 || y == 0 || x == S - 1 || y == S - 1) v = Math.min(v, 1.0F);
            d[i] = v;
         }
      }
      for (int y = S - 1; y >= 0; y--) {
         for (int x = S - 1; x >= 0; x--) {
            int i = y * S + x;
            if (d[i] == 0.0F) continue;
            float v = d[i];
            if (x < S - 1) v = Math.min(v, d[i + 1] + 1.0F);
            if (y < S - 1) v = Math.min(v, d[i + S] + 1.0F);
            if (x < S - 1 && y < S - 1) v = Math.min(v, d[i + S + 1] + 1.414F);
            if (x > 0 && y < S - 1) v = Math.min(v, d[i + S - 1] + 1.414F);
            d[i] = v;
         }
      }
      int top = white ? 0xFFFFFF : 0x60606C, bottom = white ? 0xD6CCBA : 0x1C1C22, line = white ? 0x3A3226 : 0x050507, rim = white ? 0xFFFFFF : 0xA8A8BC;
      NativeImage img = new NativeImage(S, S, true);
      float lx = -0.6F, ly = -0.8F, bevel = 6.0F;
      for (int y = 0; y < S; y++) {
         for (int x = 0; x < S; x++) {
            int i = y * S + x;
            float c = cov[i];
            if (c <= 0.0F) {
               img.setColorArgb(x, y, 0);
               continue;
            }
            float dist = d[i];
            int rgb = mix(top, bottom, y / (float)S);
            if (dist > 0.0F && dist < bevel) {
               // Surface normal from the distance field: brighter where the edge faces the light
               float gx = sample(d, x + 1, y) - sample(d, x - 1, y), gy = sample(d, x, y + 1) - sample(d, x, y - 1);
               float gl = (float)Math.sqrt(gx * gx + gy * gy);
               if (gl > 0.0F) {
                  float lit = -(gx * lx + gy * ly) / gl;
                  float k = (1.0F - dist / bevel);
                  rgb = lit > 0.0F ? mix(rgb, rim, lit * k * (white ? 0.55F : 0.65F)) : mix(rgb, line, -lit * k * 0.45F);
               }
            }
            if (dist <= 1.6F) rgb = line;
            int a = (int)(Math.min(1.0F, c) * 255.0F);
            img.setColorArgb(x, y, a << 24 | rgb);
         }
      }
      return img;
   }

   private static float sample(float[] d, int x, int y) {
      if (x < 0 || y < 0 || x >= S || y >= S) return 0.0F;
      return d[y * S + x];
   }

   private static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   // ---- pixel pieces ----

   private static NativeImage pixel(String[] mask, boolean white) {
      NativeImage img = new NativeImage(16, 16, true);
      int top = white ? 0xFFFFFF : 0x5A5A66, body = white ? 0xEDE6D8 : 0x34343C, bottom = white ? 0xC8C0B0 : 0x22222A, line = white ? 0x2A2620 : 0x0A0A0E;
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            boolean in = mask[y].charAt(x) == '#';
            int c = 0;
            if (in) {
               boolean litEdge = y == 0 || mask[y - 1].charAt(x) != '#' || x == 0 || mask[y].charAt(x - 1) != '#';
               c = 0xFF000000 | (litEdge ? top : y >= 11 ? bottom : body);
            } else if (near(mask, x, y)) {
               c = 0xFF000000 | line;
            }
            img.setColorArgb(x, y, c);
         }
      }
      return img;
   }

   private static boolean near(String[] mask, int x, int y) {
      for (int[] dd : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         int nx = x + dd[0], ny = y + dd[1];
         if (nx >= 0 && ny >= 0 && nx < 16 && ny < 16 && mask[ny].charAt(nx) == '#') return true;
      }
      return false;
   }
}
