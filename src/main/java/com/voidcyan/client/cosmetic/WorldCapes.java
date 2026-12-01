package com.voidcyan.client.cosmetic;

/**
 * The World collection's capes, painted like CosmeticTextures' other capes: flags hung like banners (sixteen of them),
 * then faith and art designs on a gold-trimmed cloth. Everything is drawn in cape pixels: x across 0..10, y from the
 * shoulders 0..16, so circles stay round.
 */
final class WorldCapes {
   /** Style number of the first World cape (the USA flag) in Cosmetics.CAPES. */
   static final int FIRST = 41;
   static final int FLAGS = 16, COUNT = 24;

   private static final int GOLD = 0xE8C24A, GOLD_DARK = 0xB8901E;

   private WorldCapes() {
   }

   static boolean has(int style) {
      return style >= FIRST && style < FIRST + COUNT;
   }

   /** Front-face RGB at (u, v): u across 0..1, v from the shoulders (0) down (1). */
   static int color(int style, float u, float v) {
      float x = u * 10.0F, y = v * 16.0F;
      int k = style - FIRST;
      int c = k < FLAGS ? flag(k, x, y) : faith(k - FLAGS, x, y, v);
      if (k >= FLAGS && (x < 0.3F || x > 9.7F || y > 15.7F)) c = GOLD_DARK;
      // Soft folds in the cloth, a little darker toward the hem
      float fold = 0.97F + 0.04F * (float)Math.sin(u * 13.8F) - 0.07F * v;
      return CosmeticTextures.shade(c, fold);
   }

   // ---------------- flags ----------------

   private static int flag(int k, float x, float y) {
      switch (k) {
         case 0 -> {
            // USA, hung like a banner: the stripes run down and the stars sit at the top left
            float uw = 10.0F * 7.0F / 13.0F, uh = 6.4F;
            if (x < uw && y < uh) {
               for (int r = 0; r < 5; r++) {
                  float cy = uh * (r + 0.5F) / 5.0F;
                  int n = (r & 1) == 0 ? 4 : 3;
                  for (int i = 0; i < n; i++) {
                     float cx = uw * (i + ((r & 1) == 0 ? 0.5F : 1.0F)) / 4.0F;
                     if (Math.abs(x - cx) + Math.abs(y - cy) < 0.42F) return 0xF4F4F4;
                  }
               }
               return 0x3C3B6E;
            }
            return ((int)(x / (10.0F / 13.0F)) & 1) == 0 ? 0xB22234 : 0xF4F4F4;
         }
         case 1 -> {
            // Mexico: green, white and red, the eagle on its cactus in the middle
            if (y < 16.0F / 3.0F) return 0x006847;
            if (y >= 32.0F / 3.0F) return 0xCE1126;
            if (inEllipse(x, y, 5.1F, 7.8F, 0.85F, 1.2F) || dist(x, y, 4.35F, 6.75F) < 0.45F
               || inPoly(x, y, new float[]{5.0F, 7.3F, 3.1F, 5.6F, 3.9F, 8.0F}) || inPoly(x, y, new float[]{5.3F, 7.3F, 7.1F, 5.5F, 6.3F, 8.0F})) {
               return dist(x, y, 4.1F, 6.8F) < 0.18F ? 0xE8B830 : 0x7A4A1E;
            }
            if (inEllipse(x, y, 5.0F, 9.25F, 1.1F, 0.45F)) return 0x3A8A3A;
            float d = dist(x, y, 5.0F, 8.0F);
            if (y > 8.4F && d > 1.95F && d < 2.45F) return Math.abs(x - 5.0F) < 0.45F ? 0xCE1126 : 0x2E7D32;
            return 0xF4F4F4;
         }
         case 2 -> {
            // Canada: red, white, red with the maple leaf
            if (y < 4.0F || y >= 12.0F) return 0xD52B1E;
            return inPoly((x - 5.0F) / 2.6F, (y - 8.0F) / 2.6F, MAPLE) ? 0xD52B1E : 0xF4F4F4;
         }
         case 3 -> {
            // United Kingdom: the Union Flag
            float d1 = Math.abs(16.0F * x - 10.0F * y) / 18.87F, d2 = Math.abs(16.0F * x + 10.0F * y - 160.0F) / 18.87F;
            float dc = Math.min(Math.abs(x - 5.0F), Math.abs(y - 8.0F));
            if (dc < 0.95F) return 0xC8102E;
            if (dc < 1.6F) return 0xF4F4F4;
            float dd = Math.min(d1, d2);
            if (dd < 0.42F) return 0xC8102E;
            if (dd < 1.1F) return 0xF4F4F4;
            return 0x012169;
         }
         case 4 -> {
            // Brazil: the yellow diamond and the blue globe with its white band and stars
            if (dist(x, y, 5.0F, 8.0F) < 2.7F) {
               if (Math.abs(dist(x, y, 6.5F, 14.0F) - 6.0F) < 0.32F) return 0xF4F4F4;
               float[][] stars = {{4.2F, 9.6F}, {5.4F, 9.9F}, {6.1F, 9.2F}, {4.8F, 10.4F}, {3.6F, 9.0F}, {5.9F, 10.4F}, {6.6F, 6.9F}};
               for (float[] s : stars) if (dist(x, y, s[0], s[1]) < 0.26F) return 0xF4F4F4;
               return 0x012169;
            }
            if (Math.abs(x - 5.0F) / 3.9F + Math.abs(y - 8.0F) / 6.6F < 1.0F) return 0xFEDD00;
            return 0x009739;
         }
         case 5 -> {
            // Japan
            return dist(x, y, 5.0F, 7.6F) < 3.0F ? 0xBC002D : 0xF4F4F4;
         }
         case 6 -> {
            // India: saffron, white and green, the navy wheel in the middle
            if (y < 16.0F / 3.0F) return 0xFF9933;
            if (y >= 32.0F / 3.0F) return 0x138808;
            float d = dist(x, y, 5.0F, 8.0F);
            // The wheel with 12 spokes (24 blur together at this size)
            if (d < 2.05F && d > 1.72F || d < 0.42F) return 0x000080;
            if (d < 1.72F) {
               double a = (Math.atan2(y - 8.0F, x - 5.0F) / (Math.PI * 2) + 1.0) * 12.0 % 1.0;
               if (a < 0.3) return 0x000080;
            }
            return 0xF4F4F4;
         }
         case 7 -> {
            // Philippines, hung like a banner: blue on the left, red on the right, the white triangle at the top
            if (inPoly(x, y, new float[]{0.0F, 0.0F, 10.0F, 0.0F, 5.0F, 7.0F})) {
               float d = dist(x, y, 5.0F, 2.4F);
               if (d < 0.85F) return 0xFCD116;
               if (d < 1.6F) {
                  double a = (Math.atan2(y - 2.4F, x - 5.0F) / (Math.PI * 2) + 1.0) * 8.0 % 1.0;
                  if (a < 0.14 || a > 0.86) return 0xFCD116;
               }
               if (star(x, y, 1.2F, 0.85F, 0.55F) || star(x, y, 8.8F, 0.85F, 0.55F) || star(x, y, 5.0F, 5.6F, 0.55F)) return 0xFCD116;
               return 0xF4F4F4;
            }
            return x < 5.0F ? 0x0038A8 : 0xCE1126;
         }
         case 8 -> {
            // Germany
            return y < 16.0F / 3.0F ? 0x141414 : y < 32.0F / 3.0F ? 0xDD0000 : 0xFFCE00;
         }
         case 9 -> {
            // France
            return x < 10.0F / 3.0F ? 0x0055A4 : x < 20.0F / 3.0F ? 0xF4F4F4 : 0xEF4135;
         }
         case 10 -> {
            // Italy
            return x < 10.0F / 3.0F ? 0x009246 : x < 20.0F / 3.0F ? 0xF4F4F4 : 0xCE2B37;
         }
         case 11 -> {
            // South Korea: the red and blue circle and the four black trigrams
            float dx = x - 5.0F, dy = y - 8.0F, r = 2.5F;
            if (dx * dx + dy * dy < r * r) {
               if (dist(dx, dy, -r / 2.0F, 0.0F) < r / 2.0F) return 0xCD2E3A;
               if (dist(dx, dy, r / 2.0F, 0.0F) < r / 2.0F) return 0x0047A0;
               return dy < 0.0F ? 0xCD2E3A : 0x0047A0;
            }
            // Which bars are broken: heaven (top left), water, fire, earth
            int[][] broken = {{0, 0, 0}, {1, 0, 1}, {0, 1, 0}, {1, 1, 1}};
            float[][] at = {{1.9F, 3.0F}, {8.1F, 3.0F}, {1.9F, 13.0F}, {8.1F, 13.0F}};
            for (int t = 0; t < 4; t++) {
               float lx = x - at[t][0], ly = y - at[t][1];
               if (Math.abs(lx) > 1.1F || ly < -1.15F || ly > 1.15F) continue;
               int bar = (int)Math.floor((ly + 1.15F) / 0.8F);
               if (bar < 0 || bar > 2 || (ly + 1.15F) - bar * 0.8F > 0.5F) continue;
               if (broken[t][bar] == 1 && Math.abs(lx) < 0.2F) continue;
               return 0x141414;
            }
            return 0xF4F4F4;
         }
         case 12 -> {
            // United Arab Emirates
            if (x < 2.6F) return 0xEF3340;
            return y < 16.0F / 3.0F ? 0x00732F : y < 32.0F / 3.0F ? 0xF4F4F4 : 0x141414;
         }
         case 13 -> {
            // Morocco: red with the green interlaced star
            float[] p = starPoints(5.0F, 7.8F, 2.7F);
            for (int i = 0; i < 5; i++) {
               int j = (i + 2) % 5;
               if (CosmeticTextures.segDistPx(x, y, p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1]) < 0.3F) return 0x006233;
            }
            return 0xC1272D;
         }
         case 14 -> {
            // Lebanon: red, white, red with the green cedar
            if (y < 4.0F || y >= 12.0F) return 0xEE161F;
            float[][] tiers = {{4.4F, 5.8F, 1.0F}, {5.4F, 7.0F, 1.7F}, {6.4F, 8.2F, 2.3F}, {7.4F, 9.4F, 2.9F}};
            for (float[] t : tiers) {
               if (y >= t[0] && y <= t[1] && Math.abs(x - 5.0F) < (y - t[0]) / (t[1] - t[0]) * t[2]) return 0x00A651;
            }
            if (Math.abs(x - 5.0F) < 0.3F && y > 9.0F && y < 10.8F) return 0x00A651;
            return 0xF4F4F4;
         }
         default -> {
            // Egypt: red, white and black, the golden eagle in the middle
            if (y < 16.0F / 3.0F) return 0xCE1126;
            if (y >= 32.0F / 3.0F) return 0x141414;
            if (inEllipse(x, y, 5.0F, 8.1F, 0.62F, 1.2F) || dist(x, y, 5.0F, 6.6F) < 0.42F
               || inPoly(x, y, new float[]{5.0F, 7.2F, 2.8F, 6.6F, 3.4F, 8.8F, 5.0F, 8.6F}) || inPoly(x, y, new float[]{5.0F, 7.2F, 7.2F, 6.6F, 6.6F, 8.8F, 5.0F, 8.6F})
               || inPoly(x, y, new float[]{4.4F, 9.2F, 5.6F, 9.2F, 5.0F, 10.2F})) {
               return 0xC09300;
            }
            return 0xF4F4F4;
         }
      }
   }

   /** The maple leaf's outline in leaf units (x right, y down, about -1..1). */
   private static final float[] MAPLE = maple();

   private static float[] maple() {
      float[][] right = {{0.0F, -1.0F}, {0.18F, -0.7F}, {0.38F, -0.8F}, {0.3F, -0.32F}, {0.58F, -0.58F}, {0.64F, -0.4F}, {0.92F, -0.46F}, {0.8F, -0.16F},
         {0.96F, -0.08F}, {0.52F, 0.3F}, {0.6F, 0.48F}, {0.08F, 0.4F}, {0.08F, 0.86F}};
      float[] p = new float[(right.length * 2 - 1) * 2];
      int n = 0;
      for (float[] q : right) {
         p[n++] = q[0];
         p[n++] = q[1];
      }
      for (int i = right.length - 1; i >= 1; i--) {
         p[n++] = -right[i][0];
         p[n++] = right[i][1];
      }
      return p;
   }

   // ---------------- faith and art ----------------

   private static int faith(int k, float x, float y, float v) {
      switch (k) {
         case 0 -> {
            // Star of David: a gold star of two triangles on deep blue
            int c = CosmeticTextures.mix(0x14408C, 0x081A40, v);
            float[] up = triangle(5.0F, 7.6F, 3.2F, false), down = triangle(5.0F, 7.6F, 3.2F, true);
            float d = Math.min(polyEdge(x, y, up), polyEdge(x, y, down));
            if (d < 0.32F) return GOLD;
            if (d < 0.7F) return CosmeticTextures.mix(c, GOLD, 0.22F);
            return c;
         }
         case 1 -> {
            // Menorah: seven lit branches on deep blue
            int c = CosmeticTextures.mix(0x1A2A6C, 0x0A1030, v);
            float top = 5.6F;
            for (int i = -3; i <= 3; i++) {
               float fx = 5.0F + i, fy = top - 1.25F;
               if (inEllipse(x, y, fx, fy, 0.3F, 0.55F)) return CosmeticTextures.mix(0xFFF2A0, 0xFF8A20, (y - fy + 0.55F) / 1.1F);
               if (dist(x, y, fx, fy) < 0.95F) c = CosmeticTextures.mix(c, 0xFFB040, 0.2F);
               if (Math.abs(x - fx) < 0.3F && y > top - 0.6F && y <= top) return GOLD;
            }
            for (int r = 1; r <= 3; r++) if (y >= top && Math.abs(dist(x, y, 5.0F, top) - r) < 0.28F) return GOLD;
            if (Math.abs(x - 5.0F) < 0.32F && y >= top - 0.6F && y < 11.4F) return GOLD;
            if (y >= 11.4F && y < 12.2F && Math.abs(x - 5.0F) < 0.6F + (y - 11.4F) * 1.4F) return GOLD_DARK;
            return c;
         }
         case 2 -> {
            // Cross: a gold cross on royal purple, soft light around it
            int c = CosmeticTextures.mix(0x4A1E7A, 0x1E0A3A, v);
            float dx = x - 5.0F, dy = y - 5.6F;
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            float ray = (float)Math.max(0.0, Math.cos(Math.atan2(dy, dx) * 8.0)) * (float)Math.exp(-d / 4.0F);
            c = CosmeticTextures.mix(c, 0xFFE8A0, 0.16F * ray);
            boolean vert = Math.abs(dx) < 0.7F && y > 2.2F && y < 13.2F, hori = Math.abs(dy) < 0.7F && Math.abs(dx) < 2.6F;
            if (vert || hori) {
               boolean edge = vert && Math.abs(dx) > 0.48F && !(Math.abs(dy) < 0.7F) || hori && Math.abs(dy) > 0.48F && !(Math.abs(dx) < 0.7F);
               return edge ? GOLD_DARK : 0xF0C850;
            }
            return c;
         }
         case 3 -> {
            // Crescent & Star on deep green, with a band of gold diamonds near the hem
            int c = CosmeticTextures.mix(0x0E6A3A, 0x063A20, v);
            if (dist(x, y, 4.6F, 7.6F) < 2.9F && dist(x, y, 5.6F, 7.1F) >= 2.45F) return 0xF4F0E0;
            if (star(x, y, 6.9F, 7.0F, 0.95F)) return 0xF4F0E0;
            if (y > 13.5F && y < 14.5F && Math.abs((x * 1.25F) % 1.0F - 0.5F) + Math.abs(y - 14.0F) / 0.8F < 0.45F) return GOLD;
            return c;
         }
         case 4 -> {
            // Arabesque: eight-pointed stars in a tiled geometric pattern
            float t = 2.5F, lx = ((x / t) % 1.0F) - 0.5F, ly = (((y + 0.6F) / t) % 1.0F) - 0.5F;
            float ax = Math.abs(lx), ay = Math.abs(ly);
            float s = Math.min(Math.max(ax, ay), (ax + ay) * 0.7071F);
            if (s < 0.08F) return GOLD;
            if (s < 0.3F) return CosmeticTextures.mix(0x14909A, 0x0A5A64, v);
            if (s < 0.36F) return GOLD;
            if (ax > 0.42F && ay < 0.04F || ay > 0.42F && ax < 0.04F) return GOLD_DARK;
            return CosmeticTextures.mix(0x0E2E50, 0x061A30, v);
         }
         case 5 -> {
            // Dharma Wheel: a gold eight-spoked wheel on deep red
            int c = CosmeticTextures.mix(0x8A1C1C, 0x4A0A10, v);
            float cx = 5.0F, cy = 7.6F, d = dist(x, y, cx, cy);
            if (Math.abs(d - 2.6F) < 0.32F || d < 0.55F || Math.abs(d - 1.15F) < 0.14F) return 0xF0C040;
            double a = Math.atan2(y - cy, x - cx);
            double near = Math.round(a / (Math.PI / 4)) * (Math.PI / 4);
            if (d > 0.55F && d < 2.6F && Math.abs(a - near) * d < 0.2) return 0xF0C040;
            for (int i = 0; i < 8; i++) {
               double b = i * Math.PI / 4;
               if (dist(x, y, cx + (float)Math.cos(b) * 3.2F, cy + (float)Math.sin(b) * 3.2F) < 0.34F) return 0xF0C040;
            }
            return c;
         }
         case 6 -> {
            // Yin Yang on misty slate
            int c = CosmeticTextures.mix(0x7C8CA0, 0x3A4658, v);
            float r = 3.0F, dx = x - 5.0F, dy = y - 7.6F, d = (float)Math.sqrt(dx * dx + dy * dy);
            if (d > r + 0.2F) return c;
            if (d > r) return 0x1A1A1A;
            if (dist(dx, dy, 0.0F, -r / 2.0F) < r / 6.0F) return 0x141414;
            if (dist(dx, dy, 0.0F, r / 2.0F) < r / 6.0F) return 0xF4F4F0;
            if (dist(dx, dy, 0.0F, -r / 2.0F) < r / 2.0F) return 0xF4F4F0;
            if (dist(dx, dy, 0.0F, r / 2.0F) < r / 2.0F) return 0x141414;
            return dx < 0.0F ? 0xF4F4F0 : 0x141414;
         }
         default -> {
            // Lotus: a pink lotus on saffron, two green leaves on the water
            int c = CosmeticTextures.mix(0xFFB347, 0xE0601A, v);
            if (inEllipse(x, y, 2.9F, 10.5F, 1.7F, 0.42F) || inEllipse(x, y, 7.1F, 10.5F, 1.7F, 0.42F)) return 0x2E8B57;
            float[] angles = {-64.0F, 64.0F, -32.0F, 32.0F, 0.0F};
            float[] lengths = {2.5F, 2.5F, 3.0F, 3.0F, 3.4F};
            int hit = -1;
            float hs = 0.0F, ht = 0.0F, hw = 1.0F;
            for (int i = 0; i < 5; i++) {
               double a = Math.toRadians(angles[i]);
               float dx = (float)Math.sin(a), dy = -(float)Math.cos(a);
               float px = x - 5.0F, py = y - 9.8F;
               float t = px * dx + py * dy, s = px * dy - py * dx, len = lengths[i];
               if (t < 0.0F || t > len) continue;
               float w = 0.9F * (float)Math.pow(Math.sin(Math.PI * t / len), 0.8);
               if (Math.abs(s) < w) {
                  hit = i;
                  hs = Math.abs(s);
                  ht = t / len;
                  hw = w;
               }
            }
            if (hit >= 0) return hs > hw - 0.2F ? 0xC2456E : CosmeticTextures.mix(0xFFD6E4, 0xF27BA0, 1.0F - ht);
            return c;
         }
      }
   }

   // ---------------- shapes ----------------

   private static float dist(float x, float y, float cx, float cy) {
      float dx = x - cx, dy = y - cy;
      return (float)Math.sqrt(dx * dx + dy * dy);
   }

   private static boolean inEllipse(float x, float y, float cx, float cy, float rx, float ry) {
      float dx = (x - cx) / rx, dy = (y - cy) / ry;
      return dx * dx + dy * dy < 1.0F;
   }

   /** Even-odd test against a polygon given as x0, y0, x1, y1, ... */
   private static boolean inPoly(float x, float y, float[] p) {
      boolean in = false;
      int n = p.length / 2;
      for (int i = 0, j = n - 1; i < n; j = i++) {
         float xi = p[i * 2], yi = p[i * 2 + 1], xj = p[j * 2], yj = p[j * 2 + 1];
         if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
      }
      return in;
   }

   /** Distance to the nearest edge of a closed polygon. */
   private static float polyEdge(float x, float y, float[] p) {
      int n = p.length / 2;
      float best = Float.MAX_VALUE;
      for (int i = 0, j = n - 1; i < n; j = i++) best = Math.min(best, CosmeticTextures.segDistPx(x, y, p[j * 2], p[j * 2 + 1], p[i * 2], p[i * 2 + 1]));
      return best;
   }

   /** An equilateral triangle around (cx, cy), point up (or down). */
   private static float[] triangle(float cx, float cy, float r, boolean down) {
      float[] p = new float[6];
      for (int i = 0; i < 3; i++) {
         double a = (down ? Math.PI / 2 : -Math.PI / 2) + i * Math.PI * 2 / 3;
         p[i * 2] = cx + (float)Math.cos(a) * r;
         p[i * 2 + 1] = cy + (float)Math.sin(a) * r;
      }
      return p;
   }

   /** The five points of a star, point up. */
   private static float[] starPoints(float cx, float cy, float r) {
      float[] p = new float[10];
      for (int i = 0; i < 5; i++) {
         double a = -Math.PI / 2 + i * Math.PI * 2 / 5;
         p[i * 2] = cx + (float)Math.cos(a) * r;
         p[i * 2 + 1] = cy + (float)Math.sin(a) * r;
      }
      return p;
   }

   /** A filled five-pointed star, point up. */
   private static boolean star(float x, float y, float cx, float cy, float r) {
      float[] p = new float[20];
      for (int i = 0; i < 10; i++) {
         double a = -Math.PI / 2 + i * Math.PI / 5;
         float rr = (i & 1) == 0 ? r : r * 0.4F;
         p[i * 2] = cx + (float)Math.cos(a) * rr;
         p[i * 2 + 1] = cy + (float)Math.sin(a) * rr;
      }
      return inPoly(x, y, p);
   }
}
