package com.voidcyan.client.cosmetic;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Generated white-on-alpha art for the Force Auras (tinted by vertex color): flame, sparkle, hex panel tile, bubble. */
public final class AuraTextures {
   private static Identifier flame, sparkle, hex, bubble;

   private AuraTextures() {
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_aura", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static Identifier register(String name, NativeImage img) {
      Identifier id = Identifier.of("voidcyan", "aura/" + name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Smooth(img));
      return id;
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static int white(float alpha) {
      return (int)(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F) << 24 | 0xFFFFFF;
   }

   /** A flame tongue: pointed tip at the top (v = 0), round bottom, densest along its middle. */
   public static Identifier flame() {
      if (flame == null) {
         int w = 32, h = 64;
         NativeImage img = new NativeImage(w, h, true);
         for (int y = 0; y < h; y++) {
            float v = (y + 0.5F) / h;
            float width = v < 0.72F ? (float)Math.pow(v / 0.72F, 0.85) : (float)Math.sqrt(Math.max(0.0F, 1.0F - (float)Math.pow((v - 0.72F) / 0.28F, 2.0)));
            width *= 0.92F;
            for (int x = 0; x < w; x++) {
               float u = Math.abs((x + 0.5F) / w * 2.0F - 1.0F);
               float a = width <= 0.01F ? 0.0F : 1.0F - smooth(width * 0.35F, width, u);
               // Softer toward the tip so it flickers out instead of ending in a hard point
               a *= smooth(0.0F, 0.35F, v);
               img.setColorArgb(x, y, white(a));
            }
         }
         flame = register("flame", img);
      }
      return flame;
   }

   /** A four-point star with a bright centre. */
   public static Identifier sparkle() {
      if (sparkle == null) {
         int n = 32;
         NativeImage img = new NativeImage(n, n, true);
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float dx = Math.abs((x + 0.5F) / n * 2.0F - 1.0F), dy = Math.abs((y + 0.5F) / n * 2.0F - 1.0F);
               float r = (float)Math.sqrt(dx * dx + dy * dy);
               float core = (float)Math.exp(-r * r * 18.0F);
               float rays = (float)(Math.exp(-dx * 22.0F) * Math.exp(-dy * 3.2F) + Math.exp(-dy * 22.0F) * Math.exp(-dx * 3.2F)) * 0.85F;
               img.setColorArgb(x, y, white((core + rays) * (1.0F - smooth(0.8F, 1.0F, r))));
            }
         }
         sparkle = register("sparkle", img);
      }
      return sparkle;
   }

   /**
    * One period of a flat-top hexagon grid (64x37 px). Each quad of the shield gets this whole image, so the panels
    * continue seamlessly from quad to quad without the texture needing to repeat.
    */
   public static Identifier hex() {
      if (hex == null) {
         int w = 64, h = 37;
         float colW = w / 2.0F, rowH = h;
         float inr = rowH / 2.0F;
         float c30 = (float)Math.cos(Math.PI / 6), s30 = 0.5F;
         NativeImage img = new NativeImage(w, h, true);
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               float px = x + 0.5F, py = y + 0.5F;
               float best = 9.0F;
               for (int i = -1; i <= 3; i++) {
                  for (int j = -1; j <= 2; j++) {
                     float cx = i * colW, cy = j * rowH + ((i & 1) != 0 ? rowH / 2.0F : 0.0F);
                     float dx = Math.abs(px - cx), dy = Math.abs(py - cy);
                     float n = Math.max(dy, dx * c30 + dy * s30) / inr;
                     best = Math.min(best, n);
                  }
               }
               // Bright panel edges, a faint panel fill
               float edge = smooth(0.78F, 0.97F, best);
               img.setColorArgb(x, y, white(0.12F + 0.88F * edge));
            }
         }
         hex = register("hex", img);
      }
      return hex;
   }

   /** A soap bubble: thin bright ring with a small highlight. */
   public static Identifier bubble() {
      if (bubble == null) {
         int n = 32;
         NativeImage img = new NativeImage(n, n, true);
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float dx = (x + 0.5F) / n * 2.0F - 1.0F, dy = (y + 0.5F) / n * 2.0F - 1.0F;
               float r = (float)Math.sqrt(dx * dx + dy * dy);
               float ring = (float)Math.exp(-Math.pow((r - 0.82F) / 0.08F, 2.0));
               float fill = r < 0.82F ? 0.12F * r : 0.0F;
               float hx = dx + 0.35F, hy = dy + 0.35F;
               float hl = (float)Math.exp(-(hx * hx + hy * hy) * 40.0F);
               img.setColorArgb(x, y, white(ring + fill + hl));
            }
         }
         bubble = register("bubble", img);
      }
      return bubble;
   }
}
