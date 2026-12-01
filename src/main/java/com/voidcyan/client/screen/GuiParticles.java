package com.voidcyan.client.screen;

import com.voidcyan.client.module.EnvTextures;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * A field of small drifting particles behind a GUI (petals, snow, stars, embers, bubbles or fireflies), plus a soft
 * vignette and a center glow. Every GUI type keeps one instance; the soft dot and ring masks are painted once and tinted.
 */
public final class GuiParticles {
   public static final String[] KINDS = {"Off", "Petals", "Snow", "Stars", "Embers", "Bubbles", "Fireflies"};
   public static final int MAX = 160;
   static final Identifier GLOW = Identifier.of("voidcyan", "gui_particle_glow");
   static final Identifier RING = Identifier.of("voidcyan", "gui_particle_ring");
   static final Identifier DOT = Identifier.of("voidcyan", "gui_particle_dot");
   private static boolean built;

   private final float[] x = new float[MAX], y = new float[MAX], vx = new float[MAX], vy = new float[MAX];
   private final float[] size = new float[MAX], phase = new float[MAX], rot = new float[MAX], spin = new float[MAX], shade = new float[MAX];
   private final Random rng = new Random();
   private int kind = -1, w, h, seeded;

   /** Texture with smooth (linear) filtering, so scaled masks stay soft. */
   static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.LINEAR);
      }
   }

   /** Uploads an image as a smooth texture under id, replacing an older one. */
   static void register(Identifier id, String name, NativeImage img) {
      var tm = MinecraftClient.getInstance().getTextureManager();
      tm.destroyTexture(id);
      Smooth tex = new Smooth(name, img);
      tex.upload();
      tm.registerTexture(id, tex);
   }

   static void ensureTextures() {
      if (built) return;
      built = true;
      NativeImage glow = new NativeImage(64, 64, true), ring = new NativeImage(64, 64, true), dot = new NativeImage(64, 64, true);
      for (int py = 0; py < 64; py++) {
         for (int px = 0; px < 64; px++) {
            double d = Math.sqrt((px - 31.5) * (px - 31.5) + (py - 31.5) * (py - 31.5));
            double g = Math.min(1.0, d / 31.5);
            glow.setColorArgb(px, py, (int)((1.0 - g) * (1.0 - g) * 255.0) << 24 | 0xFFFFFF);
            // Bubble: a crisp rim, a faint inside and a small highlight up and to the left
            double rim = MathHelper.clamp(2.6 - Math.abs(d - 28.5), 0.0, 1.0);
            double inside = d < 28.5 ? 0.10 + 0.10 * (d / 28.5) : 0.0;
            double hx = px - 21.0, hy = py - 21.0;
            double hl = MathHelper.clamp(1.0 - Math.sqrt(hx * hx + hy * hy) / 6.0, 0.0, 1.0) * 0.8;
            ring.setColorArgb(px, py, (int)(Math.min(1.0, Math.max(rim, inside) + hl) * 255.0) << 24 | 0xFFFFFF);
            double dc = MathHelper.clamp(30.5 - d, 0.0, 1.0);
            dot.setColorArgb(px, py, (int)(dc * 255.0) << 24 | 0xFFFFFF);
         }
      }
      register(GLOW, "voidcyan_gui_particle_glow", glow);
      register(RING, "voidcyan_gui_particle_ring", ring);
      register(DOT, "voidcyan_gui_particle_dot", dot);
   }

   /** A tinted soft glow centered on (cx, cy). */
   public static void glow(DrawContext c, float cx, float cy, float r, int argb) {
      if ((argb >>> 24) < 2 || r < 1.0F) return;
      ensureTextures();
      int d = Math.max(2, Math.round(r * 2.0F));
      c.drawTexture(RenderPipelines.GUI_TEXTURED, GLOW, Math.round(cx - r), Math.round(cy - r), 0.0F, 0.0F, d, d, 64, 64, 64, 64, argb);
   }

   private static void mask(DrawContext c, Identifier tex, float cx, float cy, float r, int argb) {
      if ((argb >>> 24) < 2) return;
      int d = Math.max(1, Math.round(r * 2.0F));
      c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, Math.round(cx - d / 2.0F), Math.round(cy - d / 2.0F), 0.0F, 0.0F, d, d, 64, 64, 64, 64, argb);
   }

   /** Darkens the edges of a w x h area; pct 0..100. */
   public static void vignette(DrawContext c, int w, int h, int pct, float alpha) {
      float k = MathHelper.clamp(pct / 100.0F, 0.0F, 1.0F) * alpha;
      if (k <= 0.01F) return;
      int a = (int)(200 * k);
      c.fillGradient(0, 0, w, h / 3, a << 24, 0);
      c.fillGradient(0, h - h / 3, w, h, 0, a << 24);
      // Sides: thin strips that fade toward the middle (fillGradient only runs top to bottom)
      int side = Math.max(8, w / 5), steps = 24;
      for (int i = 0; i < steps; i++) {
         float t = 1.0F - i / (float)steps;
         int sa = (int)(a * t * t * 0.9F);
         if (sa < 2) continue;
         int x0 = side * i / steps, x1 = side * (i + 1) / steps;
         c.fill(x0, 0, x1, h, sa << 24);
         c.fill(w - x1, 0, w - x0, h, sa << 24);
      }
   }

   /** Default color of a kind when the color is left on automatic. */
   static int autoColor(int kind, int accent) {
      return switch (kind) {
         case 2 -> 0xF2F7FF;
         case 3 -> GuiStyle.blend(0xFFFFFF, accent, 0.25F);
         case 4 -> GuiStyle.blend(0xFF8A30, accent, 0.18F);
         case 5 -> GuiStyle.blend(0xFFFFFF, accent, 0.45F);
         case 6 -> GuiStyle.blend(0xFFE070, accent, 0.25F);
         default -> 0xFFFFFF;
      };
   }

   private void seed(int i, boolean anywhere, float sz) {
      Random r = this.rng;
      this.phase[i] = r.nextFloat() * 6.283F;
      this.rot[i] = r.nextFloat() * 6.283F;
      this.spin[i] = (r.nextFloat() - 0.5F) * 2.4F;
      this.shade[i] = r.nextFloat();
      this.x[i] = r.nextFloat() * (this.w + 60) - 30;
      switch (this.kind) {
         case 1 -> {
            this.y[i] = anywhere ? r.nextFloat() * this.h : -12 - r.nextFloat() * 40;
            this.vy[i] = 14 + r.nextFloat() * 20;
            this.size[i] = 5 + r.nextFloat() * 6;
         }
         case 2 -> {
            this.y[i] = anywhere ? r.nextFloat() * this.h : -6 - r.nextFloat() * 30;
            this.size[i] = 0.8F + r.nextFloat() * 2.2F;
            this.vy[i] = 9 + this.size[i] * 6 + r.nextFloat() * 6;
         }
         case 3 -> {
            this.y[i] = r.nextFloat() * this.h;
            this.size[i] = 0.6F + r.nextFloat() * r.nextFloat() * 2.4F;
            this.vy[i] = 0.6F + r.nextFloat() * 2.2F;
         }
         case 4 -> {
            this.y[i] = anywhere ? r.nextFloat() * this.h : this.h + 4 + r.nextFloat() * 30;
            this.size[i] = 0.8F + r.nextFloat() * 1.8F;
            this.vy[i] = -(16 + r.nextFloat() * 26);
         }
         case 5 -> {
            this.y[i] = anywhere ? r.nextFloat() * this.h : this.h + 10 + r.nextFloat() * 30;
            this.size[i] = 3 + r.nextFloat() * 7;
            this.vy[i] = -(10 + r.nextFloat() * 16);
         }
         default -> {
            this.y[i] = r.nextFloat() * this.h;
            this.size[i] = 1.0F + r.nextFloat() * 1.6F;
            this.vy[i] = 0.0F;
            this.vx[i] = r.nextFloat() * 6.283F;
         }
      }
   }

   /** Drops every particle so the next frame seeds a fresh field (after a big change). */
   public void reset() {
      this.kind = -1;
   }

   /**
    * Moves and draws the field over a w x h area. kind indexes KINDS; count 0..MAX; speed and size are percentages; color
    * is RGB or -1 for the kind's own color; wind pushes sideways (px per second, negative is left).
    */
   public void draw(DrawContext c, int w, int h, float dt, int kind, int count, int speedPct, int sizePct, int color, int opacityPct, int wind, int accent, float alpha) {
      if (kind <= 0 || kind >= KINDS.length || count <= 0 || alpha <= 0.01F || opacityPct <= 0 || w <= 0 || h <= 0) return;
      count = Math.min(MAX, count);
      float sz = MathHelper.clamp(sizePct / 100.0F, 0.2F, 4.0F);
      float sp = MathHelper.clamp(speedPct / 100.0F, 0.0F, 5.0F);
      if (kind != this.kind || Math.abs(w - this.w) > 40 || Math.abs(h - this.h) > 40) {
         this.kind = kind;
         this.w = w;
         this.h = h;
         this.seeded = 0;
      }
      this.w = w;
      this.h = h;
      while (this.seeded < count) this.seed(this.seeded++, true, sz);
      if (kind == 1) EnvTextures.ensure();
      ensureTextures();
      int rgb = (color < 0 ? autoColor(kind, accent) : color) & 0xFFFFFF;
      float base = MathHelper.clamp(opacityPct / 100.0F, 0.0F, 1.0F) * alpha;
      float t = dt * sp;
      for (int i = 0; i < count; i++) {
         this.phase[i] += dt * Math.max(0.25F, sp);
         float s = this.size[i] * sz;
         switch (kind) {
            case 1 -> {
               this.y[i] += this.vy[i] * t;
               this.x[i] += ((float)Math.sin(this.phase[i] * 1.3F) * 18.0F + wind) * t;
               this.rot[i] += this.spin[i] * t;
               if (this.y[i] > h + 12 || this.x[i] > w + 40 || this.x[i] < -40) this.seed(i, false, sz);
               float flip = 0.45F + 0.55F * Math.abs((float)Math.cos(this.phase[i] * 1.7F));
               int ia = MathHelper.clamp((int)(150 + 80 * Math.sin(i)), 60, 230);
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(this.x[i], this.y[i]);
               c.getMatrices().rotate(this.rot[i]);
               c.getMatrices().scale(flip, 1.0F);
               c.drawTexture(RenderPipelines.GUI_TEXTURED, EnvTextures.SAKURA, Math.round(-s / 2), Math.round(-s / 2), 0.0F, 0.0F, Math.max(1, Math.round(s)), Math.max(1, Math.round(s)),
                  64, 64, 64, 64, (int)(ia * base) << 24 | rgb);
               c.getMatrices().popMatrix();
            }
            case 2 -> {
               this.y[i] += this.vy[i] * t;
               this.x[i] += ((float)Math.sin(this.phase[i] * 0.9F) * 9.0F + wind) * t;
               if (this.y[i] > h + 6 || this.x[i] > w + 30 || this.x[i] < -30) this.seed(i, false, sz);
               float a = base * (0.45F + 0.55F * this.shade[i]);
               mask(c, DOT, this.x[i], this.y[i], s, (int)(235 * a) << 24 | rgb);
            }
            case 3 -> {
               this.x[i] += (wind * 0.15F + this.vy[i] * 0.3F) * t;
               if (this.x[i] > w + 10) this.x[i] = -8;
               if (this.x[i] < -10) this.x[i] = w + 8;
               float tw = 0.5F + 0.5F * (float)Math.sin(this.phase[i] * (0.8F + this.shade[i] * 1.6F));
               float a = base * (0.25F + 0.75F * tw * tw);
               glow(c, this.x[i], this.y[i], s * 3.2F, (int)(120 * a) << 24 | rgb);
               mask(c, DOT, this.x[i], this.y[i], s * 0.8F, (int)(255 * a) << 24 | rgb);
            }
            case 4 -> {
               this.y[i] += this.vy[i] * t;
               this.x[i] += ((float)Math.sin(this.phase[i] * 2.1F) * 8.0F + wind) * t;
               if (this.y[i] < -10 || this.x[i] > w + 30 || this.x[i] < -30) this.seed(i, false, sz);
               float flick = 0.6F + 0.4F * (float)Math.sin(this.phase[i] * 9.0F + i);
               float rise = MathHelper.clamp(this.y[i] / (h * 0.9F), 0.0F, 1.0F);
               float a = base * flick * (0.25F + 0.75F * rise);
               int hot = GuiStyle.blend(rgb, 0xFFF2C0, 0.35F * this.shade[i]);
               glow(c, this.x[i], this.y[i], s * 3.6F, (int)(110 * a) << 24 | rgb);
               mask(c, DOT, this.x[i], this.y[i], s * (0.6F + 0.4F * rise), (int)(255 * a) << 24 | hot);
            }
            case 5 -> {
               this.y[i] += this.vy[i] * t;
               this.x[i] += ((float)Math.sin(this.phase[i] * 1.6F) * 12.0F + wind) * t;
               if (this.y[i] < -s - 4 || this.x[i] > w + 30 || this.x[i] < -30) this.seed(i, false, sz);
               float wob = 1.0F + 0.06F * (float)Math.sin(this.phase[i] * 3.0F);
               mask(c, RING, this.x[i], this.y[i], s * wob, (int)(200 * base) << 24 | rgb);
            }
            default -> {
               // Fireflies wander: the heading turns slowly, they wrap around the edges and pulse
               this.vx[i] += (float)Math.sin(this.phase[i] * 0.7F + i * 1.3F) * 1.4F * t;
               float speed = (8.0F + this.shade[i] * 12.0F);
               this.x[i] += ((float)Math.cos(this.vx[i]) * speed + wind) * t;
               this.y[i] += (float)Math.sin(this.vx[i]) * speed * t;
               if (this.x[i] < -12) this.x[i] = w + 10;
               if (this.x[i] > w + 12) this.x[i] = -10;
               if (this.y[i] < -12) this.y[i] = h + 10;
               if (this.y[i] > h + 12) this.y[i] = -10;
               float pulse = 0.5F + 0.5F * (float)Math.sin(this.phase[i] * 2.2F + i * 0.7F);
               float a = base * (0.2F + 0.8F * pulse);
               glow(c, this.x[i], this.y[i], s * 6.0F, (int)(140 * a) << 24 | rgb);
               mask(c, DOT, this.x[i], this.y[i], s, (int)(255 * a) << 24 | GuiStyle.blend(rgb, 0xFFFFFF, 0.4F));
            }
         }
      }
   }
}
