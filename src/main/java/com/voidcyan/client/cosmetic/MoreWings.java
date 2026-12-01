package com.voidcyan.client.cosmetic;

/**
 * The second batch of wings, painted like the first (see CosmeticTextures.wingShader): x runs from the spine (0) to the
 * tip (1), y from the top (0) down, the spine joint at (0, 0.3). ARGB, alpha 0 for empty. One of each design: colors
 * are changed with the color picker.
 */
final class MoreWings {
   static final String[] NAMES = {"Moth", "Parrot", "Neon", "Paw Bat", "Palm Leaf", "Nebula", "Mystic", "Plume", "Crystal", "Heart", "Marble",
      "Multiverse", "Angel Extended"};
   private static final int MOTH = 0, PARROT = 1, NEON = 2, PAW = 3, PALM = 4, NEBULA = 5, MYSTIC = 6, PLUME = 7, CRYSTAL = 8, HEART = 9, MARBLE = 10,
      MULTIVERSE = 11, ANGEL_EXT = 12;

   private MoreWings() {
   }

   /** Wings that give off their own light. */
   static boolean glows(int i) {
      return i == NEON || i == NEBULA || i == MYSTIC || i == CRYSTAL || i == MULTIVERSE || i == ANGEL_EXT;
   }

   private static int mix(int a, int b, float t) {
      return CosmeticTextures.mix(a, b, t);
   }

   private static float noise(float x, float y) {
      return CosmeticTextures.noise(x, y);
   }

   private static float hash(float x, float y) {
      return CosmeticTextures.hash(x, y);
   }

   static int sample(int i, float x, float y) {
      return switch (i) {
         case MOTH -> moth(x, y);
         case PARROT -> parrot(x, y);
         case NEON -> neon(x, y);
         case PAW -> paw(x, y);
         case PALM -> palm(x, y);
         case NEBULA -> nebula(x, y);
         case MYSTIC -> mystic(x, y);
         case PLUME -> plume(x, y);
         case CRYSTAL -> crystal(x, y);
         case HEART -> heart(x, y);
         case MARBLE -> marble(x, y);
         case ANGEL_EXT -> AngelWings.sample(x, y);
         default -> multiverse(x, y);
      };
   }

   /** A broad, soft moth wing: dusty brown with pale bands and a big eye spot on each half. */
   private static int moth(float x, float y) {
      float up = CosmeticTextures.ellipse(x, y, 0.46F, 0.30F, 0.46F, 0.25F, Math.toRadians(-10));
      float low = CosmeticTextures.ellipse(x, y, 0.30F, 0.64F, 0.30F, 0.24F, Math.toRadians(22));
      float e = Math.min(up, low);
      if (e > 1.0F) return 0;
      boolean upper = up <= low;
      float ex = upper ? 0.58F : 0.34F, ey = upper ? 0.30F : 0.66F, er = upper ? 0.09F : 0.07F;
      float d = (float)Math.sqrt((x - ex) * (x - ex) + (y - ey) * (y - ey));
      if (d < er * 0.4F) return 0xFF141010;
      if (d < er * 0.75F) return 0xFFE8C070;
      if (d < er) return 0xFF2A1E18;
      if (e > 0.82F) return 0xFF4A3A2C;
      float band = (float)Math.sin((x * 1.4F + y) * 18.0F);
      int c = mix(0x8A7458, 0xB49A78, noise(x * 10.0F, y * 10.0F));
      if (band > 0.8F) c = mix(c, 0xEADCC0, 0.55F);
      return 0xFF000000 | c;
   }

   /** Feathered wing in bright parrot colors: red coverts, then yellow, then blue and green flight feathers. */
   private static int parrot(float x, float y) {
      float[] f = CosmeticTextures.feather(x, y);
      if (f == null) return 0;
      if (f[0] < 0) return 0xFF000000 | mix(0xD82A1E, 0xF04A2A, f[2]);
      int k = (int)f[0];
      int base = k < 3 ? 0xF4C81E : k < 7 ? 0x2A6AE0 : 0x2AB04A;
      int c = mix(base, 0x000000, f[3] < 0.01F ? 0.35F : 0.0F);
      if (f[1] < 0.012F) c = mix(c, 0x101020, 0.5F);
      return 0xFF000000 | mix(c, 0xFFFFFF, f[2] > 0.9F ? 0.15F : 0.0F);
   }

   /** Just a glowing outline of a feathered wing and its feathers, hollow in between. */
   private static int neon(float x, float y) {
      float[] f = CosmeticTextures.feather(x, y);
      if (f == null) return 0;
      if (f[1] < 0.016F) return 0xFF000000 | (f[0] < 0 ? 0x40F0FF : 0xFF4AE0);
      return 0;
   }

   /** A bat wing in soft pink with paw prints on the membrane. */
   private static int paw(float x, float y) {
      int b = CosmeticTextures.batWing(x, y, 10);
      if (b == 0) return 0;
      if (b >>> 24 == 0xFF) return 0xFFC86A8A;
      // Paw prints on a grid
      float gx = x * 5.0F, gy = y * 5.0F;
      float cx = (float)Math.floor(gx) + 0.5F, cy = (float)Math.floor(gy) + 0.5F;
      float px = gx - cx, py = gy - cy;
      boolean pad = px * px + (py - 0.08F) * (py - 0.08F) < 0.03F;
      for (int t = -1; t <= 1; t++) {
         float tx = px - t * 0.18F, ty = py + 0.2F + (t == 0 ? 0.04F : 0.0F);
         if (tx * tx + ty * ty < 0.006F) pad = true;
      }
      return pad ? 0xFFFFF0F4 : 0xFF000000 | mix(0xF08AB0, 0xE070A0, noise(x * 9.0F, y * 9.0F));
   }

   /** Palm fronds: long green leaflets fanning out from the shoulder. */
   private static int palm(float x, float y) {
      float best = 1.0F;
      int hit = -1;
      for (int k = 0; k < 5; k++) {
         double ang = Math.toRadians(-30 + k * 26);
         float len = 0.92F - Math.abs(k - 1.5F) * 0.08F;
         float ex = 0.02F + (float)Math.cos(ang) * len, ey = 0.30F + (float)Math.sin(ang) * len * 0.75F;
         float d = CosmeticTextures.segDist(x, y, 0.02F, 0.30F, ex, ey);
         float along = (float)Math.sqrt((x - 0.02F) * (x - 0.02F) + (y - 0.3F) * (y - 0.3F)) / len;
         float w = 0.09F * (float)Math.sin(Math.PI * Math.min(1.0F, along)) + 0.006F;
         // Serrated leaflets
         w *= 0.75F + 0.25F * (float)Math.abs(Math.sin(along * 40.0F));
         if (d < w && d / w < best) {
            best = d / w;
            hit = k;
         }
      }
      if (hit < 0) return 0;
      if (best < 0.12F) return 0xFF6A8A2A;
      return 0xFF000000 | mix(hit % 2 == 0 ? 0x2E9A3A : 0x3AAA44, 0x1E6A26, best);
   }

   /** Feathered wing of deep space: purple and blue clouds, bright stars. */
   private static int nebula(float x, float y) {
      float[] f = CosmeticTextures.feather(x, y);
      if (f == null) return 0;
      float n = noise(x * 6.0F, y * 6.0F), m = noise(x * 13.0F + 4.0F, y * 13.0F);
      int c = mix(mix(0x140A30, 0x6A2AB0, n), 0x2A6AE0, m * 0.7F);
      if (hash(Math.round(x * 90.0F), Math.round(y * 90.0F)) > 0.96F) c = 0xFFFFFF;
      if (f[1] < 0.01F) c = mix(c, 0x0A0418, 0.5F);
      return 0xFF000000 | c;
   }

   /** Mystic: curling glowing tendrils of violet light. */
   private static int mystic(float x, float y) {
      for (int k = 0; k < 5; k++) {
         float px = 0.02F, py = 0.30F;
         double a = Math.toRadians(-35 + k * 22);
         for (int s = 0; s < 14; s++) {
            float len = 0.06F;
            a += 0.12 + k * 0.01;
            float nx = px + (float)Math.cos(a) * len, ny = py + (float)Math.sin(a) * len * 0.8F;
            float w = 0.035F * (1.0F - s / 14.0F) + 0.006F;
            float d = CosmeticTextures.segDist(x, y, px, py, nx, ny);
            if (d < w) return 0xFF000000 | mix(0xE8B8FF, 0x7A2AD0, d / w + s / 20.0F);
            px = nx;
            py = ny;
         }
      }
      return 0;
   }

   /** One huge sweeping feather. */
   private static int plume(float x, float y) {
      // A curved shaft from the shoulder up and out
      float sx = x, sy = 0.30F - 0.28F * (float)Math.sin(Math.PI * 0.5 * x) + 0.12F * x * x;
      float d = y - sy;
      float w = 0.22F * (float)Math.sin(Math.PI * Math.min(1.0F, sx * 1.05F)) + 0.01F;
      if (Math.abs(d) > w || x > 0.97F) return 0;
      if (Math.abs(d) < 0.012F) return 0xFFF0E8D8;
      // Barbs, with a few gaps
      float barb = (float)Math.sin((x * 60.0F + Math.abs(d) * 50.0F));
      if (Math.abs(d) > w * 0.6F && noise(x * 20.0F, d * 20.0F) > 0.8F) return 0;
      int c = mix(0xF8F4EE, 0xC8C0D8, Math.abs(d) / w);
      return 0xFF000000 | (barb > 0.7F ? mix(c, 0xFFFFFF, 0.4F) : c);
   }

   /** Shards of glowing crystal, cyan to violet. */
   private static int crystal(float x, float y) {
      for (int k = 0; k < 7; k++) {
         double ang = Math.toRadians(-40 + k * 17);
         float len = 0.95F - Math.abs(k - 2.5F) * 0.1F;
         float ex = 0.02F + (float)Math.cos(ang) * len, ey = 0.30F + (float)Math.sin(ang) * len * 0.8F;
         float dx = ex - 0.02F, dy = ey - 0.30F;
         float s = ((x - 0.02F) * dx + (y - 0.30F) * dy) / (dx * dx + dy * dy);
         if (s < 0.0F || s > 1.0F) continue;
         float d = CosmeticTextures.segDist(x, y, 0.02F, 0.30F, ex, ey);
         float w = 0.07F * Math.min(s * 3.0F, 1.0F - s) + 0.004F;
         if (d < w) {
            int c = mix(0x5AF0FF, 0xA06AFF, s);
            return 0xFF000000 | (d < w * 0.3F ? mix(c, 0xFFFFFF, 0.6F) : c);
         }
      }
      return 0;
   }

   /** A big heart shape. */
   private static int heart(float x, float y) {
      float hx = (x - 0.48F) / 0.42F, hy = -(y - 0.42F) / 0.40F;
      float q = hx * hx + hy * hy - 1.0F;
      float v = q * q * q - hx * hx * hy * hy * hy;
      if (v > 0.0F) return 0;
      if (v > -0.03F) return 0xFFB01A3A;
      if (hx < -0.3F && hy > 0.3F && hx > -0.6F) return 0xFFFFC8D4;
      return 0xFF000000 | mix(0xF0304A, 0xD02040, noise(x * 8.0F, y * 8.0F));
   }

   /** Feathered wing in white marble with gold veins. */
   private static int marble(float x, float y) {
      float[] f = CosmeticTextures.feather(x, y);
      if (f == null) return 0;
      float vein = Math.abs(noise(x * 7.0F + y * 3.0F, y * 7.0F) - 0.5F);
      if (vein < 0.025F) return 0xFFE8C04A;
      int c = mix(0xF4F2EE, 0xD8D6D0, noise(x * 16.0F, y * 16.0F));
      if (f[1] < 0.01F) c = mix(c, 0x9A9890, 0.5F);
      return 0xFF000000 | c;
   }

   /** Bat wing swirling with every color over the night sky. */
   private static int multiverse(float x, float y) {
      int b = CosmeticTextures.batWing(x, y, 10);
      if (b == 0) return 0;
      if (b >>> 24 == 0xFF) return 0xFFF4F0FF;
      float a = (float)Math.atan2(y - 0.45F, x - 0.5F) + noise(x * 5.0F, y * 5.0F) * 3.0F;
      float h = (a / (float)(Math.PI * 2) + 1.0F) % 1.0F;
      int rgb = 0;
      for (int ch = 0; ch < 3; ch++) {
         float t = Math.abs((h * 6.0F + 4 - ch * 2 + 6) % 6.0F - 3.0F) - 1.0F;
         rgb |= Math.round(255.0F * (0.3F + 0.65F * Math.max(0.0F, Math.min(1.0F, t)))) << (16 - ch * 8);
      }
      int c = mix(0x0A0A24, rgb, 0.35F + 0.5F * noise(x * 9.0F, y * 9.0F));
      if (hash(Math.round(x * 80.0F), Math.round(y * 80.0F)) > 0.97F) c = 0xFFFFFF;
      return 0xFF000000 | c;
   }
}
