package com.voidcyan.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Block Overlay fill patterns: small tiling textures, painted once on first use. */
public final class OverlayFills {
   public static final String[] STYLES = {"Solid", "Cobweb", "Telescope", "Nebula", "Stars", "Plasma"};
   private static final int SIZE = 128;
   private static final Identifier[] IDS = new Identifier[STYLES.length];
   private static final Identifier[] DETAIL = new Identifier[STYLES.length];

   private OverlayFills() {
   }

   /** The pattern texture for a style, or null for Solid. */
   public static Identifier texture(int style) {
      if (style <= 0 || style >= STYLES.length) return null;
      if (IDS[style] == null) IDS[style] = register("overlay_fill_" + STYLES[style].toLowerCase(Locale.ROOT), paint(style, false));
      return IDS[style];
   }

   /** How many times the pattern repeats across one block. */
   public static float repeats(int style) {
      return switch (style) {
         case 3 -> 0.6F;
         case 5 -> 0.75F;
         default -> 1.0F;
      };
   }

   /** Slow drift of the pattern, in tiles per second {u, v}. */
   public static float[] drift(int style) {
      return switch (style) {
         case 1 -> new float[]{0.0F, 0.012F};
         case 2 -> new float[]{0.02F, 0.008F};
         case 3 -> new float[]{0.03F, -0.015F};
         case 4 -> new float[]{0.01F, 0.006F};
         case 5 -> new float[]{0.05F, 0.035F};
         default -> new float[]{0.0F, 0.0F};
      };
   }

   /**
    * Telescope and Stars get a second layer with only their lights (clear everywhere else), drawn larger and drifting
    * the other way for depth. Null for the other styles.
    */
   public static Identifier detail(int style) {
      if (style != 2 && style != 4) return null;
      if (DETAIL[style] == null) DETAIL[style] = register("overlay_fill_" + STYLES[style].toLowerCase(Locale.ROOT) + "_detail", paint(style, true));
      return DETAIL[style];
   }

   private static final class Repeating extends NativeImageBackedTexture {
      Repeating(NativeImage image) {
         super(() -> "voidcyan_overlay_fill", image);
         this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
      }
   }

   private static Identifier register(String name, int[] px) {
      NativeImage img = new NativeImage(SIZE, SIZE, true);
      for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) img.setColorArgb(x, y, px[y * SIZE + x]);
      Identifier id = Identifier.of("voidcyan", name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Repeating(img));
      return id;
   }

   private static int[] paint(int style, boolean detail) {
      int[] px = new int[SIZE * SIZE];
      for (int y = 0; y < SIZE; y++) {
         for (int x = 0; x < SIZE; x++) {
            px[y * SIZE + x] = switch (style) {
               case 1 -> cobweb(x, y);
               case 2 -> telescope(x, y, detail);
               case 3 -> nebula(x, y);
               case 4 -> stars(x, y, detail);
               default -> plasma(x, y);
            };
         }
      }
      return px;
   }

   private static int argb(int rgb, float alpha) {
      return MathHelper.clamp((int)alpha, 0, 255) << 24 | rgb & 0xFFFFFF;
   }

   // ---- patterns ----

   /** Dark green cells with bright green veins between them, and finer veins inside. */
   private static int cobweb(int x, int y) {
      Cell big = voronoi(x, y, 6, 11);
      Cell fine = voronoi(x, y, 13, 17);
      float vein = 1.0F - smooth(0.35F, 1.7F, big.edge);
      float thin = (1.0F - smooth(0.25F, 1.1F, fine.edge)) * 0.45F;
      float glow = 1.0F - smooth(0.0F, 7.0F, big.edge);
      float n = fbm(x, y, 19);
      int col = mix(0x07200D, 0x174A26, glow * 0.7F + n * 0.35F);
      col = mix(col, 0x4FD06C, Math.max(vein, thin));
      col = mix(col, 0xD2FFD8, vein * 0.55F);
      return argb(col, 105.0F + glow * 45.0F + Math.max(vein, thin) * 140.0F);
   }

   /** A dark, grainy view with a few soft glowing round lights. */
   private static int telescope(int x, int y, boolean detail) {
      if (detail) {
         // Just a few smaller lights, everything else clear
         float light = 0.0F;
         for (int i = 0; i < 4; i++) {
            float cx = hash(i, 1, 33) * SIZE, cy = hash(i, 2, 33) * SIZE;
            float r = 3.0F + hash(i, 3, 33) * 5.0F;
            float dx = wrap(x + 0.5F - cx), dy = wrap(y + 0.5F - cy);
            float d = (float)Math.sqrt(dx * dx + dy * dy) / r;
            light = Math.max(light, Math.max(1.0F - smooth(0.15F, 0.9F, d), (float)Math.exp(-d * d * 0.9F) * 0.5F));
         }
         return argb(0xF5F8EC, light * 235.0F);
      }
      float grain = hash(x, y, 21);
      float n = fbm(x, y, 23);
      int col = mix(0x030805, 0x15241A, n * 0.6F + grain * 0.4F);
      float light = 0.0F;
      for (int i = 0; i < 6; i++) {
         float cx = hash(i, 1, 31) * SIZE, cy = hash(i, 2, 31) * SIZE;
         float r = 4.0F + hash(i, 3, 31) * 8.0F;
         float dx = wrap(x + 0.5F - cx), dy = wrap(y + 0.5F - cy);
         float d = (float)Math.sqrt(dx * dx + dy * dy) / r;
         // A bright core fading out softly into a wide glow
         float b = Math.max(1.0F - smooth(0.15F, 0.9F, d), (float)Math.exp(-d * d * 0.9F) * 0.55F);
         light = Math.max(light, b);
      }
      col = mix(col, 0xF2F6E8, light);
      return argb(col, 185.0F + grain * 25.0F + light * 60.0F);
   }

   /** Teal and blue clouds, folded into each other. */
   private static int nebula(int x, int y) {
      int wx = (int)((fbm(x, y, 41) - 0.5F) * 28.0F), wy = (int)((fbm(x + 37, y + 71, 43) - 0.5F) * 28.0F);
      float n = fbm(x + wx, y + wy, 45);
      float m = fbm(x - wy, y + wx, 47);
      int col = mix(0x14506A, 0x2C8C98, smooth(0.2F, 0.6F, n));
      col = mix(col, 0x9AE8D6, smooth(0.6F, 0.85F, n) * 0.85F);
      col = mix(col, 0x3462B4, smooth(0.45F, 0.75F, m) * 0.45F);
      return argb(col, 205.0F + n * 45.0F);
   }

   /** A dark sky dotted with small white and yellow stars, with a faint warm glow in places. */
   private static int stars(int x, int y, boolean detail) {
      if (detail) {
         // Only the stars (a different scatter), clear in between
         float s = hash(x, y, 57) < 0.996F ? 0.0F : 0.5F + 0.5F * hash(x, y, 58);
         return argb(hash(x, y, 59) > 0.6F ? 0xFFE7A0 : 0xFFFFFF, s * 255.0F);
      }
      float n = fbm(x, y, 51);
      float warm = smooth(0.5F, 0.8F, n);
      int col = mix(0x05060A, 0x4A3E16, warm * 0.75F);
      float alpha = 175.0F + warm * 40.0F;
      float s = star(x, y);
      if (s > 0.0F) {
         int tint = hash(x, y, 55) > 0.62F ? 0xFFE7A0 : 0xFFFFFF;
         return argb(mix(col, tint, s), alpha + s * 150.0F);
      }
      // A soft one-pixel halo around the brightest stars
      float halo = 0.0F;
      for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         int gx = Math.floorMod(x + o[0], SIZE), gy = Math.floorMod(y + o[1], SIZE);
         float t = star(gx, gy);
         if (t > 0.6F) halo = Math.max(halo, (t - 0.6F) * 1.3F);
      }
      return argb(mix(col, 0xFFF1C8, halo), alpha + halo * 90.0F);
   }

   private static float star(int x, int y) {
      if (hash(x, y, 53) < 0.992F) return 0.0F;
      return 0.6F + 0.4F * hash(x, y, 54);
   }

   /** Swirling bands of purple, magenta and grey. */
   private static int plasma(int x, int y) {
      float tau = (float)(Math.PI * 2.0);
      float w = (fbm(x, y, 61) - 0.5F) * tau * 1.4F;
      float fx = x / (float)SIZE, fy = y / (float)SIZE;
      float v = MathHelper.sin(tau * 2.0F * fx + w)
         + MathHelper.sin(tau * 2.0F * fy + w * 0.8F)
         + MathHelper.sin(tau * (fx + fy) + w * 1.3F)
         + MathHelper.sin(tau * (fx - 2.0F * fy) - w);
      float band = mod((v / 4.0F + 1.0F) * 0.5F * 2.5F, 1.0F);
      int col;
      if (band < 0.3F) col = mix(0x24103A, 0x7A28C8, band / 0.3F);
      else if (band < 0.52F) col = mix(0x7A28C8, 0xE24AD6, (band - 0.3F) / 0.22F);
      else if (band < 0.74F) col = mix(0xE24AD6, 0xA8A4B8, (band - 0.52F) / 0.22F);
      else col = mix(0xA8A4B8, 0x24103A, (band - 0.74F) / 0.26F);
      return argb(col, 215.0F);
   }

   // ---- helpers (everything wraps at SIZE, so the textures tile) ----

   private static float wrap(float d) {
      if (d > SIZE / 2.0F) d -= SIZE;
      if (d < -SIZE / 2.0F) d += SIZE;
      return d;
   }

   private static final class Cell {
      /** Distance to the nearest border with another cell, in pixels. */
      float edge;
   }

   private static Cell voronoi(int x, int y, int grid, int seed) {
      float cs = (float)SIZE / grid;
      float px = x + 0.5F, py = y + 0.5F;
      int gx = (int)(px / cs), gy = (int)(py / cs);
      float d1 = Float.MAX_VALUE, d2 = Float.MAX_VALUE;
      for (int oy = -1; oy <= 1; oy++) {
         for (int ox = -1; ox <= 1; ox++) {
            int cx = gx + ox, cy = gy + oy;
            int id = Math.floorMod(cx, grid) + Math.floorMod(cy, grid) * grid;
            float sx = (cx + 0.15F + 0.7F * hash(id, 1, seed)) * cs, sy = (cy + 0.15F + 0.7F * hash(id, 2, seed)) * cs;
            float dx = px - sx, dy = py - sy;
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            if (d < d1) {
               d2 = d1;
               d1 = d;
            } else if (d < d2) {
               d2 = d;
            }
         }
      }
      Cell c = new Cell();
      c.edge = (d2 - d1) * 0.5F;
      return c;
   }

   private static float hash(int a, int b, int seed) {
      int h = a * 374761393 + b * 668265263 + seed * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / (float)0x1000000;
   }

   private static float valueNoise(int x, int y, int cells, int seed) {
      float cs = (float)SIZE / cells;
      float fx = x / cs, fy = y / cs;
      int x0 = (int)Math.floor(fx), y0 = (int)Math.floor(fy);
      float tx = fx - x0, ty = fy - y0;
      tx = tx * tx * (3.0F - 2.0F * tx);
      ty = ty * ty * (3.0F - 2.0F * ty);
      float a = hash(Math.floorMod(x0, cells), Math.floorMod(y0, cells), seed), b = hash(Math.floorMod(x0 + 1, cells), Math.floorMod(y0, cells), seed);
      float c = hash(Math.floorMod(x0, cells), Math.floorMod(y0 + 1, cells), seed), d = hash(Math.floorMod(x0 + 1, cells), Math.floorMod(y0 + 1, cells), seed);
      return MathHelper.lerp(ty, MathHelper.lerp(tx, a, b), MathHelper.lerp(tx, c, d));
   }

   private static float fbm(int x, int y, int seed) {
      int wx = Math.floorMod(x, SIZE), wy = Math.floorMod(y, SIZE);
      return valueNoise(wx, wy, 4, seed) * 0.5F + valueNoise(wx, wy, 8, seed + 1) * 0.3F + valueNoise(wx, wy, 16, seed + 2) * 0.2F;
   }

   private static float mod(float a, float b) {
      return a - b * (float)Math.floor(a / b);
   }

   private static float smooth(float a, float b, float x) {
      float t = MathHelper.clamp((x - a) / (b - a), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }
}
