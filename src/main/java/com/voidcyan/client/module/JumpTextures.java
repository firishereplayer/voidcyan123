package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Neon jump ring art: white glow masks (tinted by the renderer), painted once on first use. */
public final class JumpTextures {
   public static final String[] NAMES = {"Neon Halo", "Double Halo", "Ripple", "Shockwave", "Star Ring", "Hex Pulse", "Spiral", "Sunburst",
      "Broken Arcs", "Petal Bloom", "Dot Ring", "Wave Ring", "Diamond Pulse", "Cog Ring", "Tri Orbit", "Orbit Rings"};
   /** How many rings there were before the second batch; the circles added in between keep their picks. */
   public static final int FIRST_BATCH = 8;
   private static boolean ready;

   private JumpTextures() {
   }

   public static Identifier id(int i) {
      return Identifier.of("voidcyan", "cosmetic/jump_" + i);
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_jump", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   public static void ensure() {
      if (ready) return;
      ready = true;
      for (int i = 0; i < NAMES.length; i++) {
         MinecraftClient.getInstance().getTextureManager().registerTexture(id(i), new Smooth(paint(i)));
      }
   }

   private static float segDist(float px, float py, float ax, float ay, float bx, float by) {
      float dx = bx - ax, dy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
      float ex = ax + dx * t - px, ey = ay + dy * t - py;
      return (float)Math.sqrt(ex * ex + ey * ey);
   }

   /** Distance to n arcs on a circle of radius rr, starting at off, each leaving a gap (radians) before the next; round ends. */
   private static float arcs(float x, float y, float r, double ang, float rr, double off, int n, double gap) {
      double step = Math.PI * 2 / n, rel = ang - off, k = Math.floor(rel / step), a = rel - k * step;
      if (a <= step - gap) return Math.abs(r - rr);
      double e1 = off + k * step + step - gap, e2 = off + (k + 1) * step;
      float d1 = (float)Math.hypot(x - Math.cos(e1) * rr, y - Math.sin(e1) * rr);
      float d2 = (float)Math.hypot(x - Math.cos(e2) * rr, y - Math.sin(e2) * rr);
      return Math.min(d1, d2);
   }

   /** Rough distance to the outline of an ellipse centered at (cx, cy), turned rot, with half axes a and b. */
   private static float ellipse(float x, float y, float cx, float cy, float rot, float a, float b) {
      float dx = x - cx, dy = y - cy, c = (float)Math.cos(rot), s = (float)Math.sin(rot);
      float u = dx * c + dy * s, v = -dx * s + dy * c;
      float f = u * u / (a * a) + v * v / (b * b) - 1.0F;
      float gx = 2.0F * u / (a * a), gy = 2.0F * v / (b * b), g = (float)Math.sqrt(gx * gx + gy * gy);
      return g < 1.0E-4F ? 1.0F : Math.abs(f) / g;
   }

   /** Distance from (x, y) (centered, -1..1) to the style's lines; extra[0] gets a fill amount for solid parts. */
   private static float dist(int style, float x, float y, float[] extra) {
      float r = (float)Math.sqrt(x * x + y * y);
      double ang = Math.atan2(y, x);
      extra[0] = 0.0F;
      switch (style) {
         case 1:
            return Math.min(Math.abs(r - 0.84F), Math.abs(r - 0.62F));
         case 2: {
            float d = 1.0F;
            for (int k = 0; k < 4; k++) d = Math.min(d, Math.abs(r - (0.86F - k * 0.18F)) + k * 0.006F);
            return d;
         }
         case 3:
            // Bright outer edge that fades into the disc.
            extra[0] = r < 0.86F ? (float)Math.pow(Math.max(0.0F, r / 0.86F), 4.0) * 0.55F : 0.0F;
            return Math.abs(r - 0.86F);
         case 4: {
            float d = Math.abs(r - 0.84F);
            for (int k = 0; k < 5; k++) {
               double a1 = -Math.PI / 2 + k * Math.PI * 2 / 5, a2 = -Math.PI / 2 + (k + 2) * Math.PI * 2 / 5;
               d = Math.min(d, segDist(x, y, (float)Math.cos(a1) * 0.84F, (float)Math.sin(a1) * 0.84F, (float)Math.cos(a2) * 0.84F, (float)Math.sin(a2) * 0.84F));
            }
            return d;
         }
         case 5: {
            float d = Math.abs(r - 0.86F);
            if (r < 0.8F) {
               // Hexagon outlines in a honeycomb.
               float s = 0.18F;
               float qx = x / (s * 1.5F), qy = (y - (Math.floorMod((int)Math.floor(qx), 2) == 0 ? 0 : s * 0.866F)) / (s * 1.732F);
               float cx = (float)Math.floor(qx) * s * 1.5F + s * 0.75F;
               float cy = (float)Math.floor(qy) * s * 1.732F + s * 0.866F + (Math.floorMod((int)Math.floor(qx), 2) == 0 ? 0 : s * 0.866F);
               float hx = Math.abs(x - cx), hy = Math.abs(y - cy);
               float hexEdge = Math.abs(Math.max(hx * 0.866F + hy * 0.5F, hy) - s * 0.8F);
               d = Math.min(d, hexEdge + 0.012F + (1.0F - r) * 0.01F);
            }
            return d;
         }
         case 6: {
            float d = Math.abs(r - 0.88F);
            for (int arm = 0; arm < 3; arm++) {
               double a = ang + arm * Math.PI * 2 / 3;
               double target = (a / (Math.PI * 2) % 1.0 + 1.0) % 1.0;
               // Archimedean spiral r = 0.88 * t over one turn
               for (int turn = 0; turn < 2; turn++) {
                  float sr = (float)((target + turn) * 0.44);
                  if (sr <= 0.9F) d = Math.min(d, Math.abs(r - sr));
               }
            }
            return d;
         }
         case 7: {
            float d = Math.abs(r - 0.7F);
            float ray = (float)Math.abs(((ang / (Math.PI * 2) * 16.0) % 1.0 + 1.0) % 1.0 - 0.5);
            if (r > 0.74F && r < 0.96F) d = Math.min(d, ray * r * 0.4F);
            return d;
         }
         case 8:
            // Three arcs with gaps, and three more inside turned half a step
            return Math.min(arcs(x, y, r, ang, 0.84F, -Math.PI / 2, 3, 0.55), Math.min(arcs(x, y, r, ang, 0.66F, Math.PI / 6, 3, 0.8),
               arcs(x, y, r, ang, 0.5F, -Math.PI / 2, 6, 0.5)));
         case 9: {
            // Six petals around the middle inside a thin ring
            float d = Math.abs(r - 0.92F);
            for (int k = 0; k < 6; k++) {
               float a = (float)(k * Math.PI / 3 - Math.PI / 2);
               d = Math.min(d, ellipse(x, y, (float)Math.cos(a) * 0.47F, (float)Math.sin(a) * 0.47F, a, 0.38F, 0.14F));
            }
            return Math.min(d, Math.abs(r - 0.08F));
         }
         case 10: {
            // A row of round dots, a ring inside, and smaller dots between
            double step = Math.PI * 2 / 20;
            double k = Math.rint(ang / step);
            float d = Math.max(0.0F, (float)Math.hypot(x - Math.cos(k * step) * 0.84F, y - Math.sin(k * step) * 0.84F) - 0.032F);
            double k2 = Math.rint((ang - step / 2) / step) * step + step / 2;
            d = Math.min(d, Math.max(0.0F, (float)Math.hypot(x - Math.cos(k2) * 0.58F, y - Math.sin(k2) * 0.58F) - 0.012F));
            return Math.min(d, Math.abs(r - 0.7F) + 0.004F);
         }
         case 11: {
            // Two waves braided around the ring
            float d = Math.abs(r - 0.6F) + 0.006F;
            for (int i = 0; i < 2; i++) {
               float target = 0.8F + 0.065F * (float)Math.sin(9.0 * ang + i * Math.PI);
               float slope = 0.585F * (float)Math.cos(9.0 * ang + i * Math.PI) / Math.max(0.2F, r);
               d = Math.min(d, Math.abs(r - target) / (float)Math.sqrt(1.0F + slope * slope));
            }
            return d;
         }
         case 12: {
            // A diamond crossing a square, a thin ring around and a small ring in the middle
            float ax = Math.abs(x), ay = Math.abs(y);
            float d = Math.abs(ax + ay - 0.86F) * 0.7071F;
            d = Math.min(d, Math.abs(Math.max(ax, ay) - 0.6F));
            d = Math.min(d, Math.abs(r - 0.94F) + 0.004F);
            return Math.min(d, Math.abs(r - 0.22F));
         }
         case 13: {
            // A cog: teeth around the rim, a hub and six spokes
            double step = Math.PI * 2 / 18, rel = ((ang % step) + step) % step;
            boolean tooth = rel < step / 2;
            float d = Math.abs(r - (tooth ? 0.9F : 0.78F));
            double edge = Math.min(rel, Math.min(Math.abs(rel - step / 2), step - rel));
            if (r >= 0.78F && r <= 0.9F) d = Math.min(d, r * (float)Math.sin(edge));
            d = Math.min(d, Math.abs(r - 0.56F));
            d = Math.min(d, Math.abs(r - 0.2F));
            for (int k = 0; k < 6; k++) {
               double a = k * Math.PI / 3;
               d = Math.min(d, segDist(x, y, (float)Math.cos(a) * 0.2F, (float)Math.sin(a) * 0.2F, (float)Math.cos(a) * 0.56F, (float)Math.sin(a) * 0.56F) + 0.004F);
            }
            return d;
         }
         case 14: {
            // A triangle with a small circle on each corner, a turned one inside and a ring around
            float d = Math.abs(r - 0.93F);
            for (int k = 0; k < 3; k++) {
               double a1 = -Math.PI / 2 + k * Math.PI * 2 / 3, a2 = a1 + Math.PI * 2 / 3;
               float x1 = (float)Math.cos(a1) * 0.78F, y1 = (float)Math.sin(a1) * 0.78F;
               d = Math.min(d, segDist(x, y, x1, y1, (float)Math.cos(a2) * 0.78F, (float)Math.sin(a2) * 0.78F));
               d = Math.min(d, Math.abs((float)Math.hypot(x - x1, y - y1) - 0.1F));
               double b1 = Math.PI / 2 + k * Math.PI * 2 / 3, b2 = b1 + Math.PI * 2 / 3;
               d = Math.min(d, segDist(x, y, (float)Math.cos(b1) * 0.36F, (float)Math.sin(b1) * 0.36F, (float)Math.cos(b2) * 0.36F, (float)Math.sin(b2) * 0.36F) + 0.004F);
            }
            return d;
         }
         case 15: {
            // Three crossing orbits and a bright core
            float d = 1.0F;
            for (int k = 0; k < 3; k++) d = Math.min(d, ellipse(x, y, 0.0F, 0.0F, (float)(k * Math.PI / 3), 0.86F, 0.3F));
            extra[0] = r < 0.1F ? 1.0F : 0.0F;
            return Math.min(d, Math.abs(r - 0.1F));
         }
         default:
            return Math.abs(r - 0.84F);
      }
   }

   private static NativeImage paint(int style) {
      int size = 256;
      NativeImage img = new NativeImage(size, size, true);
      float[] extra = new float[1];
      for (int py = 0; py < size; py++) {
         for (int px = 0; px < size; px++) {
            float acc = 0.0F;
            for (int s = 0; s < 4; s++) {
               float x = (px + (s % 2 + 0.5F) / 2.0F) / size * 2.0F - 1.0F;
               float y = (py + (s / 2 + 0.5F) / 2.0F) / size * 2.0F - 1.0F;
               if (x * x + y * y > 1.0F) continue;
               float d = dist(style, x, y, extra);
               float core = d < 0.018F ? 1.0F : 0.0F;
               float glow = (float)Math.exp(-(d * d) / 0.0035F) * 0.75F + (float)Math.exp(-(d * d) / 0.02F) * 0.25F;
               acc += Math.min(1.0F, core + glow + extra[0]);
            }
            img.setColorArgb(px, py, (int)(acc / 4.0F * 255.0F) << 24 | 0xFFFFFF);
         }
      }
      return img;
   }
}
