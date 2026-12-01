package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Generated art for the environment effects (GUI and world): a $100-style bill, a coin,
 * a five-petal sakura blossom, a red-to-gold maple leaf, a snowflake glow and a rain streak.
 * Everything is drawn with 4x4 supersampling so edges stay smooth when scaled.
 */
public final class EnvTextures {
   public static Identifier BILL, COIN, SAKURA, MAPLE, FLAKE, DROP;
   /** Single sakura petal, oak and birch leaves, a six-armed ice crystal, a splash ring and a soft glow with a bright core. */
   public static Identifier PETAL, OAK, BIRCH, CRYSTAL, RING, GLOW;
   /** Four ragged puddle shapes in a 2x2 atlas, each with a faint bright rim. */
   public static Identifier PUDDLE;
   /** Bill texture aspect (height / width). */
   public static final float BILL_ASPECT = 56.0F / 128.0F;

   private EnvTextures() {
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_env", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static Identifier register(String name, NativeImage img) {
      Identifier id = Identifier.of("voidcyan", "env/" + name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Smooth(img));
      return id;
   }

   public static void ensure() {
      if (BILL != null) return;
      BILL = register("bill", bill());
      COIN = register("coin", coin());
      SAKURA = register("sakura", sakura());
      MAPLE = register("maple", maple());
      FLAKE = register("flake", flake());
      DROP = register("drop", drop());
      PETAL = register("petal", petal());
      OAK = register("oak", oak());
      BIRCH = register("birch", birch());
      CRYSTAL = register("crystal", crystal());
      RING = register("ring", ring());
      GLOW = register("glow", glow());
      PUDDLE = register("puddle", puddles());
      for (int i = 0; i < SMOKE.length; i++) SMOKE[i] = register("smoke" + i, smoke(101 + i * 977));
   }

   // ---- color helpers ----

   private static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   private static int scale(int rgb, float k) {
      return Math.min(255, (int)((rgb >> 16 & 255) * k)) << 16 | Math.min(255, (int)((rgb >> 8 & 255) * k)) << 8 | Math.min(255, (int)((rgb & 255) * k));
   }

   /** Per-sample color in local coords; alpha < 0 means "outside". */
   private interface Shader {
      long sample(float x, float y);
   }

   private static long px(int rgb, int a) {
      return (long)a << 32 | rgb & 0xFFFFFFL;
   }

   private static final long NONE = -1L;

   /** Rasterizes with 4x4 supersampling; coverage becomes alpha, colors are averaged. */
   private static NativeImage raster(int w, int h, Shader s) {
      NativeImage img = new NativeImage(w, h, true);
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int r = 0, g = 0, b = 0, a = 0, hits = 0;
            for (int sy = 0; sy < 4; sy++) {
               for (int sx = 0; sx < 4; sx++) {
                  long v = s.sample(x + (sx + 0.5F) / 4.0F, y + (sy + 0.5F) / 4.0F);
                  if (v == NONE) continue;
                  int c = (int)(v & 0xFFFFFF);
                  int al = (int)(v >>> 32);
                  r += (c >> 16 & 255) * al;
                  g += (c >> 8 & 255) * al;
                  b += (c & 255) * al;
                  a += al;
                  hits++;
               }
            }
            if (a == 0) {
               img.setColorArgb(x, y, 0);
            } else {
               img.setColorArgb(x, y, (a / 16) << 24 | (r / a) << 16 | (g / a) << 8 | (b / a));
            }
         }
      }
      return img;
   }

   private static float segDist(float px, float py, float ax, float ay, float bx, float by) {
      float dx = bx - ax, dy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
      float ex = ax + dx * t - px, ey = ay + dy * t - py;
      return (float)Math.sqrt(ex * ex + ey * ey);
   }

   private static boolean inPolygon(float[] poly, float x, float y) {
      boolean in = false;
      for (int i = 0, j = poly.length - 2; i < poly.length; j = i, i += 2) {
         float xi = poly[i], yi = poly[i + 1], xj = poly[j], yj = poly[j + 1];
         if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
      }
      return in;
   }

   // ---- tiny 3x5 digit font for the bill ----

   private static final String[] DIGITS = {"111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001", "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111"};

   private static boolean digitAt(String text, float x, float y, float ox, float oy, float cell) {
      float lx = (x - ox) / cell, ly = (y - oy) / cell;
      if (ly < 0 || ly >= 5 || lx < 0) return false;
      int ch = (int)(lx / 4);
      if (ch >= text.length()) return false;
      int col = (int)lx % 4;
      if (col == 3) return false;
      String g = DIGITS[text.charAt(ch) - '0'];
      return g.charAt((int)ly * 3 + col) == '1';
   }

   // ---- $100 bill ----

   private static NativeImage bill() {
      final int ink = 0x3B5440, green = 0x4C9A6A, paper = 0xE6EBDD;
      return raster(128, 56, (x, y) -> {
         // Paper with fine guilloche lines.
         float wave = (float)Math.sin(x * 0.55F + Math.sin(y * 0.4F) * 2.0F) * 0.5F + 0.5F;
         int c = mix(paper, 0xCDD7C4, wave * 0.35F);
         // Outer border and inner frame line.
         if (x < 2.5F || y < 2.5F || x > 125.5F || y > 53.5F) c = ink;
         else if (x < 5 || y < 5 || x > 123 || y > 51) c = mix(0x8FA391, paper, (float)Math.sin(x * 1.3F + y * 1.3F) * 0.5F + 0.5F);
         else if ((x > 5.5F && x < 6.5F) || (y > 5.5F && y < 6.5F) || (x > 121.5F && x < 122.5F) || (y > 49.5F && y < 50.5F)) c = 0x6E8571;
         // Portrait oval with a stylized bust.
         float ox = (x - 64) / 17.0F, oy = (y - 28) / 21.0F;
         float od = ox * ox + oy * oy;
         if (od <= 1.0F) {
            c = od > 0.82F ? ink : mix(0xDDE4D3, 0xB9C5B2, oy * 0.5F + 0.5F);
            float hx = (x - 64) / 7.5F, hy = (y - 23) / 9.0F;
            boolean head = hx * hx + hy * hy <= 1.0F;
            float sx = (x - 64) / 15.0F, sy = (y - 47) / 13.0F;
            boolean shoulders = sx * sx + sy * sy <= 1.0F && y > 34;
            boolean hair = head && (hy < -0.45F || Math.abs(hx) > 0.72F && hy < 0.4F);
            if (shoulders) c = mix(0x4E6352, 0x3A4D3E, (y - 34) / 14.0F);
            if (head) c = mix(0x8C9C8A, 0x6D806E, hy * 0.5F + 0.5F);
            if (hair) c = 0x5D6F5F;
         }
         // Left dark seal, right green seal.
         float l = (float)Math.hypot(x - 24, y - 30);
         if (l < 8.5F) c = l > 7.0F ? ink : (int)(Math.atan2(y - 30, x - 24) * 6) % 2 == 0 ? 0x55705A : 0x405845;
         float r = (float)Math.hypot(x - 98, y - 26);
         if (r < 7.5F) c = r > 6.0F || r < 2.5F ? green : 0x9CCBA8;
         // "100" in the corners, a big green one bottom right.
         if (digitAt("100", x, y, 8, 8, 1.6F) || digitAt("100", x, y, 100, 8, 1.6F) || digitAt("100", x, y, 8, 40, 1.6F)) c = ink;
         if (digitAt("100", x, y, 92, 38, 2.4F)) c = green;
         // Text lines (FEDERAL RESERVE NOTE, serials, signatures).
         if (y > 9 && y < 10.6F && x > 30 && x < 52) c = ink;
         if (y > 16 && y < 17.4F && x > 10 && x < 26 && (int)x % 3 != 0) c = green;
         if (y > 36 && y < 37.4F && x > 84 && x < 110 && (int)x % 3 != 0) c = green;
         if (y > 46 && y < 47.2F && x > 30 && x < 44) c = 0x6E8571;
         return px(c, 255);
      });
   }

   private static NativeImage coin() {
      return raster(32, 32, (x, y) -> {
         float d = (float)Math.hypot(x - 16, y - 16);
         if (d > 15.0F) return NONE;
         int c = d > 13.0F ? 0xB8861F : d > 11.0F ? 0xE8B931 : 0xF2C94C;
         float hl = (float)Math.hypot(x - 11, y - 11);
         if (hl < 4.5F && d < 11.0F) c = mix(0xFFF2B8, c, hl / 4.5F);
         if (d < 7.5F && d > 6.0F) c = 0xC99A2A;
         return px(c, 255);
      });
   }

   // ---- sakura: five notched petals, magenta center with stamens ----

   private static NativeImage sakura() {
      final float cx = 32, cy = 32, R = 30;
      return raster(64, 64, (x, y) -> {
         float dx = x - cx, dy = y - cy;
         float r = (float)Math.sqrt(dx * dx + dy * dy) / R;
         double th = Math.atan2(dy, dx) + Math.PI / 2;
         double sector = Math.PI * 2 / 5;
         double phi = ((th % sector) + sector) % sector - sector / 2;
         float p = (float)(Math.abs(phi) / (sector / 2));
         // Rounded petal widening toward the tip, with a V notch at the tip.
         float edge = (float)Math.pow(Math.max(0.0, Math.cos(phi * 1.55)), 0.55) * 0.98F;
         if (p < 0.16F) edge -= 0.16F * (1.0F - p / 0.16F);
         if (r > edge) return NONE;
         int c = mix(0xF9CCD8, 0xEFA6BC, r * 0.9F + p * 0.25F);
         // Faint crease down each petal and a thin darker rim.
         if (p < 0.05F && r > 0.3F && r < edge - 0.12F) c = scale(c, 0.93F);
         if (edge - r < 0.035F) c = scale(c, 0.9F);
         // Center and stamens.
         if (r < 0.15F) c = mix(0x8E1F4E, 0xB33468, r / 0.15F);
         for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5 + Math.PI / 10 - Math.PI / 2;
            float ex = cx + (float)Math.cos(a) * R * 0.42F, ey = cy + (float)Math.sin(a) * R * 0.42F;
            if (segDist(x, y, cx, cy, ex, ey) < 0.75F) c = 0xA3275A;
            if (Math.hypot(x - ex, y - ey) < 1.9F) c = 0x9B2254;
         }
         return px(c, 255);
      });
   }

   // ---- maple leaf: red at the base fading to gold, darker veins and a stem ----

   private static final float[] MAPLE_RIGHT = {
      0.00F, -1.00F, 0.13F, -0.74F, 0.28F, -0.82F, 0.22F, -0.40F, 0.44F, -0.62F, 0.52F, -0.47F,
      0.82F, -0.56F, 0.70F, -0.33F, 0.88F, -0.23F, 0.50F, 0.05F, 0.58F, 0.22F, 0.20F, 0.15F, 0.05F, 0.22F
   };

   private static float[] maplePolygon() {
      int n = MAPLE_RIGHT.length / 2;
      float[] poly = new float[(n * 2 - 1) * 2];
      int k = 0;
      for (int i = 0; i < n; i++) {
         poly[k++] = MAPLE_RIGHT[i * 2];
         poly[k++] = MAPLE_RIGHT[i * 2 + 1];
      }
      for (int i = n - 1; i >= 1; i--) {
         poly[k++] = -MAPLE_RIGHT[i * 2];
         poly[k++] = MAPLE_RIGHT[i * 2 + 1];
      }
      return poly;
   }

   private static NativeImage maple() {
      final float[] poly = maplePolygon();
      final float[][] veins = {{0, -0.9F}, {0.74F, -0.5F}, {-0.74F, -0.5F}, {0.5F, 0.12F}, {-0.5F, 0.12F}};
      return raster(64, 64, (x, y) -> {
         float u = (x - 32) / 30.0F, v = (y - 30) / 30.0F;
         boolean stem = Math.abs(u) < 0.035F && v > 0.15F && v < 0.62F;
         if (!inPolygon(poly, u, v) && !stem) return NONE;
         if (stem) return px(0x8A3A1A, 255);
         // Red at the lower left, orange through the middle, gold at the upper right.
         float t = (u - v) * 0.45F + 0.5F;
         int c = t < 0.5F ? mix(0xC2301C, 0xE8741E, t * 2) : mix(0xE8741E, 0xF3B63A, (t - 0.5F) * 2);
         float base = 0.15F;
         for (float[] tip : veins) {
            float d = segDist(u, v, 0, base, tip[0], tip[1]);
            if (d < 0.022F) c = scale(c, 0.78F);
         }
         // Slight darkening toward the edge gives the leaf some depth.
         return px(c, 255);
      });
   }

   // ---- smoke: wispy, billowing puffs (domain-warped noise inside a ragged round mask) ----

   public static final Identifier[] SMOKE = new Identifier[3];

   private static float hash(int x, int y, int seed) {
      int h = x * 374761393 + y * 668265263 + seed * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 0xFFFFFF) / 16777215.0F;
   }

   private static float noise(float x, float y, int seed) {
      int x0 = (int)Math.floor(x), y0 = (int)Math.floor(y);
      float fx = x - x0, fy = y - y0;
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      float a = hash(x0, y0, seed), b = hash(x0 + 1, y0, seed), c = hash(x0, y0 + 1, seed), d = hash(x0 + 1, y0 + 1, seed);
      return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
   }

   private static float fbm(float x, float y, int seed) {
      float sum = 0.0F, amp = 0.5F, norm = 0.0F;
      for (int o = 0; o < 5; o++) {
         sum += noise(x, y, seed + o * 31) * amp;
         norm += amp;
         amp *= 0.5F;
         x *= 2.03F;
         y *= 2.03F;
      }
      return sum / norm;
   }

   private static NativeImage smoke(int seed) {
      return raster(128, 128, (x, y) -> {
         float u = x / 128.0F * 4.0F, v = y / 128.0F * 4.0F;
         // Domain warp twice for curling, smoky structure.
         float wx = fbm(u + 1.7F, v + 9.2F, seed), wy = fbm(u + 8.3F, v + 2.8F, seed + 5);
         float n = fbm(u + wx * 2.2F, v + wy * 2.2F, seed + 11);
         // Billows: bright folds where the warped field ridges.
         float ridge = 1.0F - Math.abs(n * 2.0F - 1.0F);
         float dens = Math.max(0.0F, Math.min(1.0F, (n - 0.32F) * 2.1F)) * 0.7F + ridge * ridge * 0.45F;
         // Ragged round mask so each puff blends into the others.
         float dx = (x - 64) / 64.0F, dy = (y - 64) / 64.0F;
         float r = (float)Math.sqrt(dx * dx + dy * dy) + (fbm(u * 0.7F, v * 0.7F, seed + 23) - 0.5F) * 0.45F;
         float mask = Math.max(0.0F, 1.0F - r);
         mask = mask * mask * (3 - 2 * mask);
         float alpha = Math.max(0.0F, Math.min(1.0F, dens * mask * 2.1F));
         if (alpha <= 0.004F) return NONE;
         // Lighter on the folds, darker in the thin parts.
         int c = mix(0x5C6370, 0xE8ECF2, Math.min(1.0F, dens * 0.9F + ridge * 0.25F));
         return px(c, (int)(alpha * 255));
      });
   }

   // ---- single sakura petal: narrow at the base, wide and notched at the tip ----

   private static NativeImage petal() {
      return raster(32, 40, (x, y) -> {
         float u = (x - 16) / 15.0F, v = 1.0F - y / 39.0F;
         if (v < 0.0F || v > 1.0F) return NONE;
         // Half width: grows from the base, widest past the middle, rounds off at the tip
         float hw = (float)Math.sin(Math.min(1.0F, v * 1.12F) * Math.PI * 0.86F) * 0.92F;
         if (v > 0.85F) hw *= (float)Math.sqrt(Math.max(0.0F, 1.0F - (v - 0.85F) / 0.15F * 0.55F));
         if (Math.abs(u) > hw) return NONE;
         // The little V notch at the tip
         if (Math.abs(u) < 0.2F && v > 0.86F + Math.abs(u) * 0.55F) return NONE;
         int c = mix(0xF4A6C0, 0xFFEAF1, v * 0.9F + Math.abs(u) * 0.2F);
         if (Math.abs(u) < 0.035F && v > 0.12F && v < 0.75F) c = scale(c, 0.94F);
         if (hw - Math.abs(u) < 0.06F) c = scale(c, 0.95F);
         return px(c, 255);
      });
   }

   // ---- oak leaf: wavy lobes along a midrib, brown-orange ----

   private static NativeImage oak() {
      return raster(48, 64, (x, y) -> {
         float u = (x - 24) / 22.0F, v = 1.0F - y / 60.0F;
         boolean stem = Math.abs(u) < 0.04F && v < 0.12F && v > -0.05F;
         if (stem) return px(0x6B3A1A, 255);
         if (v < 0.08F || v > 1.0F) return NONE;
         float t = (v - 0.08F) / 0.92F;
         float hw = (float)Math.sin(t * Math.PI) * 0.62F * (1.0F + 0.28F * (float)Math.sin(t * Math.PI * 7.0F));
         if (Math.abs(u) > hw) return NONE;
         int c = mix(0xB8561E, 0xD98B2B, t * 0.7F + u * 0.2F + 0.15F);
         if (Math.abs(u) < 0.03F) c = scale(c, 0.78F);
         for (int k = 1; k < 6; k++) {
            float vy = 0.12F + k * 0.15F;
            if (segDist(Math.abs(u), v, 0.0F, vy, 0.45F, vy + 0.12F) < 0.02F) c = scale(c, 0.84F);
         }
         return px(c, 255);
      });
   }

   // ---- birch leaf: small toothed oval, golden yellow ----

   private static NativeImage birch() {
      return raster(40, 48, (x, y) -> {
         float u = (x - 20) / 18.0F, v = 1.0F - y / 46.0F;
         boolean stem = Math.abs(u) < 0.04F && v < 0.1F && v > -0.04F;
         if (stem) return px(0x7A5222, 255);
         if (v < 0.08F || v > 1.0F) return NONE;
         float t = (v - 0.08F) / 0.92F;
         float hw = (float)Math.pow(Math.sin(t * Math.PI), 0.75) * 0.8F * (1.0F - t * 0.25F);
         // Tiny teeth along the edge
         hw *= 1.0F + 0.06F * (float)Math.sin(t * 60.0F);
         if (Math.abs(u) > hw) return NONE;
         int c = mix(0xE8B52A, 0xF7DA5A, t * 0.6F + 0.2F - Math.abs(u) * 0.2F);
         if (Math.abs(u) < 0.03F) c = scale(c, 0.85F);
         return px(c, 255);
      });
   }

   // ---- ice crystal: six arms with side branches, a soft glow behind ----

   private static NativeImage crystal() {
      return raster(64, 64, (x, y) -> {
         float u = (x - 32) / 30.0F, v = (y - 32) / 30.0F;
         float r = (float)Math.sqrt(u * u + v * v);
         float best = 9.0F;
         for (int k = 0; k < 6; k++) {
            float a = (float)(k * Math.PI / 3.0);
            float ax = (float)Math.cos(a), ay = (float)Math.sin(a);
            best = Math.min(best, segDist(u, v, 0.0F, 0.0F, ax * 0.92F, ay * 0.92F));
            for (float at : new float[]{0.42F, 0.66F}) {
               float len = at < 0.5F ? 0.26F : 0.17F;
               for (int side = -1; side <= 1; side += 2) {
                  float b = a + side * (float)Math.PI / 4.0F;
                  best = Math.min(best, segDist(u, v, ax * at, ay * at, ax * at + (float)Math.cos(b) * len, ay * at + (float)Math.sin(b) * len));
               }
            }
         }
         float line = Math.max(0.0F, 1.0F - best / 0.05F);
         float glow = Math.max(0.0F, 1.0F - r) * 0.35F;
         float a = Math.min(1.0F, line + glow * glow);
         if (a <= 0.01F) return NONE;
         return px(mix(0xD6E8FF, 0xFFFFFF, line), (int)(a * 255));
      });
   }

   // ---- splash ring ----

   private static NativeImage ring() {
      return raster(64, 64, (x, y) -> {
         float r = (float)Math.hypot(x - 32, y - 32) / 30.0F;
         float a = Math.max(0.0F, 1.0F - Math.abs(r - 0.82F) / 0.12F);
         a += Math.max(0.0F, 1.0F - r / 0.82F) * 0.12F;
         if (a <= 0.01F) return NONE;
         return px(0xFFFFFF, (int)(Math.min(1.0F, a) * 255));
      });
   }

   // ---- glow: bright core with a long soft falloff (fireflies, embers) ----

   private static NativeImage glow() {
      return raster(64, 64, (x, y) -> {
         float d = (float)Math.hypot(x - 31.5, y - 31.5) / 31.5F;
         if (d >= 1.0F) return NONE;
         float core = Math.max(0.0F, 1.0F - d / 0.2F);
         float halo = (float)Math.pow(1.0F - d, 2.4);
         float a = Math.min(1.0F, core + halo * 0.85F);
         return px(0xFFFFFF, (int)(a * 255));
      });
   }

   // ---- puddles: four irregular blobs (noise-bent circles) with a slightly brighter edge ----

   private static NativeImage puddles() {
      return raster(256, 256, (x, y) -> {
         int cell = (x >= 128 ? 1 : 0) + (y >= 128 ? 2 : 0);
         float cx = x % 128.0F - 64.0F, cy = y % 128.0F - 64.0F;
         float r = (float)Math.hypot(cx, cy) / 58.0F;
         if (r >= 1.0F) return NONE;
         int seed = 4021 + cell * 977;
         // A circle pushed in and out by noise: bays, lobes and the odd narrow neck
         float f = 1.0F - (float)Math.pow(r, 1.4) + (fbm(x / 38.0F, y / 38.0F, seed) - 0.5F) * 1.0F;
         if (f <= 0.44F) return NONE;
         float a = Math.min(1.0F, (f - 0.44F) / 0.05F);
         float rim = 1.0F - Math.min(1.0F, (f - 0.44F) / 0.14F);
         int c = (int)(222 + 33 * rim);
         return px(c << 16 | c << 8 | c, (int)(a * 255));
      });
   }

   private static NativeImage flake() {
      return raster(32, 32, (x, y) -> {
         float d = (float)Math.hypot(x - 16, y - 16) / 15.0F;
         if (d >= 1.0F) return NONE;
         float a = (1.0F - d) * (1.0F - d);
         return px(0xFFFFFF, (int)(a * 255));
      });
   }

   private static NativeImage drop() {
      NativeImage r = new NativeImage(4, 32, true);
      for (int y = 0; y < 32; y++) {
         for (int x = 0; x < 4; x++) {
            int a = x == 0 || x == 3 ? 40 : (int)(60 + y / 31.0F * 195);
            r.setColorArgb(x, y, a << 24 | 0xC8DCFF);
         }
      }
      return r;
   }
}
