package com.voidcyan.client.module.damagehearts;

import com.voidcyan.client.VoidCyanClient;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.TextRenderer.TextLayerType;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** Hit Marker damage numbers: one number per hit, in one of eight styles. */
public final class HitNumberRenderer {
   public static final String[] STYLES = {"Classic", "Outline", "Pop", "Neon", "Comic", "Hearts", "Tag", "Glitch"};
   private static final int LIGHT = 0xF000F0;
   /** Each layer sits this far in front of the one under it, so stacked copies never flicker. */
   private static final float LAYER = 0.03F;
   private static final float TAU = (float)(Math.PI * 2.0);

   private HitNumberRenderer() {
   }

   static String amount(float v) {
      String s = String.format(Locale.ROOT, "%.1f", v);
      return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
   }

   /** m: a camera-facing matrix at the number's spot, scaled to text pixels (y down). */
   static void draw(Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, int style) {
      float a = n.alpha;
      if (a < 0.04F) return;
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      long age = System.currentTimeMillis() - n.spawnTime;
      String s = amount(n.damage);
      switch (style) {
         case 1 -> outline(tr, m, vcp, n, s, age, a);
         case 2 -> pop(tr, m, vcp, n, s, age, a);
         case 3 -> neon(tr, m, vcp, s, age, a);
         case 4 -> comic(tr, m, vcp, n, s, age, a);
         case 5 -> hearts(tr, m, vcp, n, age, a);
         case 6 -> tag(tr, m, vcp, n, s, age, a);
         case 7 -> glitch(tr, m, vcp, n, s, age, a);
         default -> classic(tr, m, vcp, n, s, age, a);
      }
   }

   // ---- styles ----

   /** Big bold white number with a dark drop shadow; it greys out as it floats up, so older hits read as faded echoes. */
   private static void classic(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      OrderedText t = bold(s);
      float w = tr.getWidth(t);
      float k = popIn(age, 140.0F, 0.4F) * (n.isCrit ? 1.15F : 1.0F);
      Matrix4f b = new Matrix4f(m).scale(k, k, k);
      float old = smooth(0.12F, 0.55F, age / Math.max(1.0F, n.lifetime));
      text(tr, t, -w / 2.0F + 1.0F, -3.0F, 0x0C0C12, a * 0.75F, at(b, 0.0F), vcp);
      text(tr, t, -w / 2.0F, -4.0F, mix(0xFFFFFF, 0x8E8E9A, old), a * (1.0F - old * 0.35F), at(b, LAYER), vcp);
   }

   /** The hit colour (red, gold for absorption, rainbow...) inside a crisp black outline. */
   private static void outline(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      if (a < 0.1F) return;
      OrderedText t = plain(s);
      float w = tr.getWidth(t);
      float k = popIn(age, 130.0F, 0.3F);
      Matrix4f b = new Matrix4f(m).scale(k, k, k);
      int fill = mix(n.color & 0xFFFFFF, 0xFFFFFF, 0.15F);
      tr.drawWithOutline(t, -w / 2.0F, -4.0F, argb(fill, a), argb(0x000000, a), b, vcp, LIGHT);
   }

   /** Springs in with a bounce and drifts to one side; yellow for small hits, orange, then red for big ones. */
   private static void pop(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      OrderedText t = bold(n.isCrit ? s + "!" : s);
      float w = tr.getWidth(t);
      float e = Math.min(1.0F, age / 420.0F);
      float k = Math.max(0.05F, 1.0F - (float)Math.exp(-6.0F * e) * MathHelper.cos(13.0F * e)) * (n.isCrit ? 1.2F : 1.0F);
      float side = n.seed < 0.5F ? -1.0F : 1.0F;
      float dx = side * (1.0F - (float)Math.exp(-age / 350.0F)) * 10.0F;
      int col = n.damage < 2.0F ? 0xFFE14D : n.damage < 5.0F ? 0xFF9A2E : 0xFF3B30;
      Matrix4f b = new Matrix4f(m).translate(dx, 0.0F, 0.0F).scale(k, k, k);
      text(tr, t, -w / 2.0F + 1.0F, -3.0F, mix(col, 0x000000, 0.75F), a * 0.85F, at(b, 0.0F), vcp);
      text(tr, t, -w / 2.0F, -4.0F, col, a, at(b, LAYER), vcp);
   }

   /** Your theme colour, glowing, with a quick flicker as it lights up. */
   private static void neon(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, String s, long age, float a) {
      OrderedText t = plain(s);
      float w = tr.getWidth(t);
      if (age < 240L && (age / 45L) % 2L == 1L) a *= 0.45F;
      int glow = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      float x = -w / 2.0F, y = -4.0F;
      for (int i = 0; i < 8; i++) {
         float ang = i * TAU / 8.0F;
         text(tr, t, x + MathHelper.cos(ang) * 1.6F, y + MathHelper.sin(ang) * 1.6F, glow, a * 0.2F, at(m, 0.0F), vcp);
      }
      for (int i = 0; i < 4; i++) {
         float ang = i * TAU / 4.0F + TAU / 8.0F;
         text(tr, t, x + MathHelper.cos(ang) * 0.7F, y + MathHelper.sin(ang) * 0.7F, glow, a * 0.45F, at(m, LAYER * 0.5F), vcp);
      }
      text(tr, t, x, y, mix(glow, 0xFFFFFF, 0.6F), a, at(m, LAYER), vcp);
   }

   /** Black number on a yellow comic-book burst, tilted a little. */
   private static void comic(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      OrderedText t = bold(s);
      float w = tr.getWidth(t);
      float k = popIn(age, 160.0F, 0.6F) * (n.isCrit ? 1.15F : 1.0F);
      Matrix4f b = new Matrix4f(m).rotateZ((n.seed - 0.5F) * 0.5F).scale(k, k, k);
      float r = Math.max(w, 6.0F) / 2.0F + 3.2F;
      burst(vcp, at(b, 0.0F), r + 1.2F, argb(0x111111, a), n.seed);
      burst(vcp, at(b, LAYER), r, argb(n.isCrit ? 0xFF7A1A : 0xFFD93B, a), n.seed);
      text(tr, t, -w / 2.0F, -4.0F, 0x111111, a, at(b, LAYER * 2.0F), vcp);
   }

   /** The hit counted in hearts: "-1.5 ❤", with a short heartbeat. */
   private static void hearts(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, long age, float a) {
      String num = "-" + amount(n.damage / 2.0F);
      Text t = Text.literal(num).append(Text.literal("❤").withColor(0xFF3355));
      float w = tr.getWidth(t);
      float beat = age < 600L ? 1.0F + 0.14F * Math.abs(MathHelper.sin(age / 600.0F * TAU)) : 1.0F;
      float k = 0.8F * beat;
      Matrix4f b = new Matrix4f(m).scale(k, k, k);
      if (a < 0.1F) return;
      Text shadow = Text.literal(num + "❤");
      tr.draw(shadow, -w / 2.0F + 1.0F, -3.0F, argb(0x3A0610, a * 0.8F), false, at(b, 0.0F), vcp, TextLayerType.NORMAL, 0, LIGHT);
      tr.draw(t, -w / 2.0F, -4.0F, argb(0xFFE4E8, a), false, at(b, LAYER), vcp, TextLayerType.NORMAL, 0, LIGHT);
   }

   /** A small dark tag with a coloured edge that slides in from the side. */
   private static void tag(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      OrderedText t = plain(s);
      float w = tr.getWidth(t);
      float in = Math.min(1.0F, age / 180.0F);
      float dx = -(1.0F - in) * (1.0F - in) * 10.0F;
      Matrix4f b = new Matrix4f(m).translate(dx, 0.0F, 0.0F);
      float x0 = -w / 2.0F - 5.0F, x1 = w / 2.0F + 3.0F, y0 = -6.0F, y1 = 5.0F;
      VertexConsumer vc = vcp.getBuffer(RenderLayers.textBackground());
      Matrix4f bg = at(b, 0.0F);
      int dark = argb(0x0E0F14, a * 0.72F);
      rect(vc, bg, x0 + 1.0F, y0, x1 - 1.0F, y1, dark);
      rect(vc, bg, x0, y0 + 1.0F, x0 + 1.0F, y1 - 1.0F, dark);
      rect(vc, bg, x1 - 1.0F, y0 + 1.0F, x1, y1 - 1.0F, dark);
      rect(vc, at(b, LAYER * 0.5F), x0, y0 + 1.0F, x0 + 2.0F, y1 - 1.0F, argb(n.color & 0xFFFFFF, a));
      text(tr, t, -w / 2.0F, -4.0F, 0xFFFFFF, a, at(b, LAYER), vcp);
   }

   /** Red and cyan copies split apart and jitter for a moment, white on top. */
   private static void glitch(TextRenderer tr, Matrix4f m, VertexConsumerProvider vcp, FloatingHeart n, String s, long age, float a) {
      OrderedText t = bold(s);
      float w = tr.getWidth(t);
      float jx = 0.8F, jy = 0.0F, dx = 0.0F;
      if (age < 480L) {
         int phase = (int)(age / 45L);
         jx = 1.0F + hash(phase, n.seed) * 1.8F;
         jy = (hash(phase + 101, n.seed) - 0.5F) * 1.4F;
         if (phase % 3 == 0) dx = (hash(phase + 202, n.seed) - 0.5F) * 4.0F;
      }
      float x = -w / 2.0F + dx, y = -4.0F;
      text(tr, t, x - jx, y + jy, 0xFF2A4A, a * 0.8F, at(m, 0.0F), vcp);
      text(tr, t, x + jx, y - jy, 0x2AF0FF, a * 0.8F, at(m, LAYER * 0.5F), vcp);
      text(tr, t, x, y, 0xFFFFFF, a, at(m, LAYER), vcp);
   }

   // ---- helpers ----

   private static OrderedText bold(String s) {
      return Text.literal(s).formatted(Formatting.BOLD).asOrderedText();
   }

   private static OrderedText plain(String s) {
      return Text.literal(s).asOrderedText();
   }

   private static void text(TextRenderer tr, OrderedText t, float x, float y, int rgb, float a, Matrix4f m, VertexConsumerProvider vcp) {
      // Below this the text pass drops the pixels anyway (and alpha under 4 would draw fully opaque)
      if (a < 0.1F) return;
      tr.draw(t, x, y, argb(rgb, a), false, m, vcp, TextLayerType.NORMAL, 0, LIGHT);
   }

   private static Matrix4f at(Matrix4f m, float z) {
      return new Matrix4f(m).translate(0.0F, 0.0F, z);
   }

   /** A spiky starburst, drawn as triangles. */
   private static void burst(VertexConsumerProvider vcp, Matrix4f m, float r, int argb, float seed) {
      VertexConsumer vc = vcp.getBuffer(RenderLayers.textBackground());
      int pts = 14;
      for (int i = 0; i < pts; i++) {
         float a0 = i * TAU / pts + seed, a1 = (i + 1) * TAU / pts + seed;
         float r0 = i % 2 == 0 ? r : r * 0.68F, r1 = (i + 1) % 2 == 0 ? r : r * 0.68F;
         tri(vc, m, 0.0F, 0.0F, MathHelper.cos(a0) * r0 * 1.3F, MathHelper.sin(a0) * r0, MathHelper.cos(a1) * r1 * 1.3F, MathHelper.sin(a1) * r1, argb);
      }
   }

   /** A triangle as a quad with its last corner repeated, in both windings so it shows from either side. */
   private static void tri(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, int argb) {
      v(vc, m, x0, y0, argb);
      v(vc, m, x1, y1, argb);
      v(vc, m, x2, y2, argb);
      v(vc, m, x2, y2, argb);
      v(vc, m, x2, y2, argb);
      v(vc, m, x1, y1, argb);
      v(vc, m, x0, y0, argb);
      v(vc, m, x0, y0, argb);
   }

   private static void rect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
      v(vc, m, x0, y0, argb);
      v(vc, m, x0, y1, argb);
      v(vc, m, x1, y1, argb);
      v(vc, m, x1, y0, argb);
      v(vc, m, x1, y0, argb);
      v(vc, m, x1, y1, argb);
      v(vc, m, x0, y1, argb);
      v(vc, m, x0, y0, argb);
   }

   private static void v(VertexConsumer vc, Matrix4f m, float x, float y, int argb) {
      vc.vertex(m, x, y, 0.0F).color(argb).light(LIGHT);
   }

   private static float popIn(long age, float ms, float amount) {
      float t = 1.0F - Math.min(1.0F, age / ms);
      return 1.0F + amount * t * t;
   }

   private static float smooth(float a, float b, float x) {
      float t = MathHelper.clamp((x - a) / (b - a), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float hash(int i, float seed) {
      int h = i * 374761393 + (int)(seed * 1.0E6F) * 668265263;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFF) / 65535.0F;
   }

   private static int argb(int rgb, float a) {
      return (int)(MathHelper.clamp(a, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   private static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }
}
