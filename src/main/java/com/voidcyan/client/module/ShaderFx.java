package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Hand Shader: first-person arm and items drawn as a see-through gradient with glowing edge lines.
 * Player Shader: glow outline on players in a custom color (halo comes from the entity_outline post effect).
 */
public final class ShaderFx {
   /** True while HeldItemRenderer submits the first-person hand. */
   public static boolean inHand;

   private static final RenderLayer FILL = RenderLayers.entityTranslucent(Identifier.of("voidcyan", "textures/misc/white.png"));
   private static final Vector3f A = new Vector3f();
   private static final Vector3f B = new Vector3f();

   private ShaderFx() {
   }

   private static int rainbow(long shift) {
      float hue = (System.currentTimeMillis() + shift) % 4000L / 4000.0F;
      return java.awt.Color.HSBtoRGB(hue, 0.75F, 1.0F) & 0xFFFFFF;
   }

   public static boolean handActive() {
      return inHand && VoidCyanClient.isHandShaderEnabled;
   }

   private static boolean applies(boolean arm) {
      return handActive() && (arm ? VoidCyanClient.handShaderArm : VoidCyanClient.handShaderItems);
   }

   /** Bottom of the gradient (main color). */
   private static int baseRgb() {
      return VoidCyanClient.handShaderRainbow ? rainbow(0) : VoidCyanClient.handShaderColor & 0xFFFFFF;
   }

   /** Top of the gradient. */
   private static int topRgb() {
      if (!VoidCyanClient.handShaderGradient) return baseRgb();
      return VoidCyanClient.handShaderRainbow ? rainbow(900) : VoidCyanClient.handShaderColor2 & 0xFFFFFF;
   }

   /** The pattern style picked for the hand (a Player Shader fill), or 0 for the plain gradient. */
   private static int pattern() {
      int s = VoidCyanClient.handShaderStyle;
      return s > 0 && s < PlayerShaderFill.STYLES.length && !VoidCyanClient.handShaderTextured ? s : 0;
   }

   private static RenderLayer fillLayer() {
      int s = pattern();
      return s == 0 ? FILL : RenderLayers.entityTranslucent(PlayerShaderFill.texture(s, false));
   }

   private static float time() {
      return (float)(System.currentTimeMillis() % 3_600_000L / 1000.0);
   }

   /** Pattern coordinates from a point on the arm or item, so the pattern runs over it without seams. */
   private static float pu(float x, float y, float z) {
      int s = pattern();
      return s == 0 ? 0.5F : (x + z * 0.7F) * 2.2F + time() * PlayerShaderFill.scrollU(s);
   }

   private static float pv(float x, float y, float z) {
      int s = pattern();
      return s == 0 ? 0.5F : (y + z * 0.45F) * 2.2F + time() * PlayerShaderFill.scrollV(s);
   }

   private static int fill(int rgb) {
      return (VoidCyanClient.handShaderAlpha & 255) << 24 | rgb;
   }

   /** Edge color: top color lifted toward white so the line reads brighter than the fill. */
   private static int lineRgb() {
      int c = topRgb();
      return (c >> 16 & 255) + 255 >> 1 << 16 | (c >> 8 & 255) + 255 >> 1 << 8 | (c & 255) + 255 >> 1;
   }

   /** Opaque outline color for players. */
   public static int playerOutline() {
      return 0xFF000000 | (VoidCyanClient.playerShaderRainbow ? rainbow(0) : VoidCyanClient.playerShaderColor & 0xFFFFFF);
   }

   private static int mul(int a, int b) {
      int r = (a >> 16 & 255) * (b >> 16 & 255) / 255;
      int g = (a >> 8 & 255) * (b >> 8 & 255) / 255;
      int bl = (a & 255) * (b & 255) / 255;
      int al = (a >>> 24) * (b >>> 24) / 255;
      return al << 24 | r << 16 | g << 8 | bl;
   }

   private static int lerp(int a, int b, float t) {
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   /** Vertical (screen-space) gradient between the bottom and top colors. */
   private static final class Gradient {
      final int bottom = baseRgb();
      final int top = topRgb();
      float minY = Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;

      void include(Matrix4f m, float x, float y, float z) {
         float vy = m.transformPosition(x, y, z, A).y;
         minY = Math.min(minY, vy);
         maxY = Math.max(maxY, vy);
      }

      int at(Matrix4f m, float x, float y, float z) {
         float vy = m.transformPosition(x, y, z, A).y;
         if (pattern() != 0) return fill(0xFFFFFF);
         float t = maxY - minY < 1.0E-5F ? 1.0F : (vy - minY) / (maxY - minY);
         return fill(lerp(bottom, top, t));
      }
   }

   // ---- textured mode (old behaviour: tint the real texture) ----

   public static int tint(int original, boolean arm) {
      if (!applies(arm)) return original;
      int c = fill(pattern() != 0 ? 0xFFFFFF : baseRgb());
      return VoidCyanClient.handShaderTextured ? mul(original, c) : c;
   }

   public static RenderLayer layer(RenderLayer original, boolean arm) {
      return applies(arm) && !VoidCyanClient.handShaderTextured ? fillLayer() : original;
   }

   // ---- items ----

   /** Re-submits item quads as a gradient fill (or tinted texture), plus their edge lines. */
   public static void submitItem(
      RenderCommandQueue queue, MatrixStack matrices, int light, int overlay, int[] tints, List<BakedQuad> quads, RenderLayer layer
   ) {
      if (VoidCyanClient.handShaderTextured) {
         RenderLayer target = layer == TexturedRenderLayers.getEntityCutout() ? TexturedRenderLayers.getBlockTranslucentCull() : layer;
         int shade = fill(baseRgb());
         queue.submitCustom(matrices, target, (entry, vc) -> {
            for (BakedQuad q : quads) {
               int t = q.tintIndex();
               int c = t >= 0 && t < tints.length ? mul(tints[t] | 0xFF000000, shade) : shade;
               vc.quad(entry, q, (c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, (c >>> 24) / 255.0F, light, overlay);
            }
         });
      } else {
         queue.submitCustom(matrices, fillLayer(), (entry, vc) -> {
            Matrix4f m = entry.getPositionMatrix();
            Gradient g = new Gradient();
            for (BakedQuad q : quads) {
               for (Vector3fc p : corners(q)) g.include(m, p.x(), p.y(), p.z());
            }

            boolean flatItem = quads.size() > 6;
            for (BakedQuad q : quads) {
               Direction d = q.face();
               if (flatItem && big(q)) {
                  pixelFill(vc, entry, m, g, q, light);
                  continue;
               }

               for (Vector3fc p : corners(q)) {
                  vertex(vc, entry, g.at(m, p.x(), p.y(), p.z()), p.x(), p.y(), p.z(), light, d);
               }
            }
         });
      }

      if (!VoidCyanClient.handShaderOutline) return;
      // Flat items are a front face, a back face and thin side strips along the silhouette.
      // The strips' edges trace the outline on both faces; the two big faces would only add a square.
      boolean flat = quads.size() > 6;
      lines(queue, matrices, (vc, m, color, width) -> {
         for (BakedQuad q : quads) {
            if (flat && big(q)) continue;
            Vector3fc[] p = corners(q);
            for (int i = 0; i < 4; i++) {
               Vector3fc a = p[i], b = p[(i + 1) % 4];
               line(vc, m, a.x(), a.y(), a.z(), b.x(), b.y(), b.z(), color, width);
            }
         }
      });
   }

   private static void vertex(VertexConsumer vc, MatrixStack.Entry entry, int color, float x, float y, float z, int light, Direction d) {
      vc.vertex(entry, x, y, z).color(color).texture(pu(x, y, z), pv(x, y, z)).overlay(OverlayTexture.DEFAULT_UV).light(light)
         .normal(entry, d.getOffsetX(), d.getOffsetY(), d.getOffsetZ());
   }

   /**
    * The front/back face of a flat item is one square; its texture alpha is what cuts out the shape.
    * With a plain fill there is no texture, so emit one small quad per opaque texel instead.
    */
   private static void pixelFill(VertexConsumer vc, MatrixStack.Entry entry, Matrix4f m, Gradient g, BakedQuad q, int light) {
      net.minecraft.client.texture.Sprite sprite = q.sprite();
      net.minecraft.client.texture.SpriteContents tex = sprite.getContents();
      int w = tex.getWidth(), h = tex.getHeight();
      float du = sprite.getMaxU() - sprite.getMinU(), dv = sprite.getMaxV() - sprite.getMinV();
      if (du <= 0.0F || dv <= 0.0F) return;
      Vector3fc p0 = q.position0(), p1 = q.position1(), p3 = q.position3();
      float u0 = u(q.packedUV0()), v0 = v(q.packedUV0());
      float uA = u(q.packedUV1()) - u0, vA = v(q.packedUV1()) - v0;
      float uB = u(q.packedUV3()) - u0, vB = v(q.packedUV3()) - v0;
      int na = Math.max(1, Math.round(Math.abs(uA) / du * w + Math.abs(vA) / dv * h));
      int nb = Math.max(1, Math.round(Math.abs(uB) / du * w + Math.abs(vB) / dv * h));
      float ax = p1.x() - p0.x(), ay = p1.y() - p0.y(), az = p1.z() - p0.z();
      float bx = p3.x() - p0.x(), by = p3.y() - p0.y(), bz = p3.z() - p0.z();
      Direction d = q.face();
      for (int i = 0; i < na; i++) {
         for (int j = 0; j < nb; j++) {
            float ca = (i + 0.5F) / na, cb = (j + 0.5F) / nb;
            int tx = (int)((u0 + ca * uA + cb * uB - sprite.getMinU()) / du * w);
            int ty = (int)((v0 + ca * vA + cb * vB - sprite.getMinV()) / dv * h);
            if (tex.isPixelTransparent(0, Math.max(0, Math.min(w - 1, tx)), Math.max(0, Math.min(h - 1, ty)))) continue;
            float a0 = (float)i / na, a1 = (float)(i + 1) / na, b0 = (float)j / nb, b1 = (float)(j + 1) / nb;
            float[][] cell = {{a0, b0}, {a1, b0}, {a1, b1}, {a0, b1}};
            for (float[] c : cell) {
               float x = p0.x() + ax * c[0] + bx * c[1], y = p0.y() + ay * c[0] + by * c[1], z = p0.z() + az * c[0] + bz * c[1];
               vertex(vc, entry, g.at(m, x, y, z), x, y, z, light, d);
            }
         }
      }
   }

   private static float u(long packed) {
      return net.minecraft.client.util.math.Vector2f.getX(packed);
   }

   private static float v(long packed) {
      return net.minecraft.client.util.math.Vector2f.getY(packed);
   }

   private static Vector3fc[] corners(BakedQuad q) {
      return new Vector3fc[]{q.position0(), q.position1(), q.position2(), q.position3()};
   }

   private static boolean big(BakedQuad q) {
      Vector3fc a = q.position0(), c = q.position2();
      int wide = 0;
      if (Math.abs(a.x() - c.x()) > 0.5F) wide++;
      if (Math.abs(a.y() - c.y()) > 0.5F) wide++;
      if (Math.abs(a.z() - c.z()) > 0.5F) wide++;
      return wide >= 2;
   }

   // ---- arm ----

   private static MatrixStack stackOf(MatrixStack.Entry entry) {
      MatrixStack ms = new MatrixStack();
      ms.peek().getPositionMatrix().set(entry.getPositionMatrix());
      ms.peek().getNormalMatrix().set(entry.getNormalMatrix());
      return ms;
   }

   /** Draws the arm (and its sleeve layer) as a gradient fill. Returns false when the vanilla draw should run instead. */
   public static boolean submitArm(RenderCommandQueue queue, MatrixStack matrices, ModelPart part, int light) {
      if (!applies(true)) return false;
      if (!VoidCyanClient.handShaderTextured) {
         queue.submitCustom(matrices, fillLayer(), (entry, vc) -> {
            Gradient g = new Gradient();
            part.forEachCuboid(stackOf(entry), (e, path, index, cuboid) -> {
               for (ModelPart.Quad side : cuboid.sides) {
                  for (ModelPart.Vertex v : side.vertices()) g.include(e.getPositionMatrix(), v.worldX(), v.worldY(), v.worldZ());
               }
            });
            part.forEachCuboid(stackOf(entry), (e, path, index, cuboid) -> {
               Matrix4f m = e.getPositionMatrix();
               for (ModelPart.Quad side : cuboid.sides) {
                  Vector3fc n = side.direction();
                  for (ModelPart.Vertex v : side.vertices()) {
                     vc.vertex(e, v.worldX(), v.worldY(), v.worldZ()).color(g.at(m, v.worldX(), v.worldY(), v.worldZ())).texture(pu(v.worldX(), v.worldY(), v.worldZ()), pv(v.worldX(), v.worldY(), v.worldZ()))
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, n.x(), n.y(), n.z());
                  }
               }
            });
         });
      }

      outlinePart(queue, matrices, part, true);
      return !VoidCyanClient.handShaderTextured;
   }

   /** Edge lines for every box of a model part; the sleeve layer sits just outside the arm, giving a double outline. */
   public static void outlinePart(RenderCommandQueue queue, MatrixStack matrices, ModelPart part, boolean arm) {
      if (!applies(arm) || !VoidCyanClient.handShaderOutline) return;
      lines(queue, matrices, (vc, m0, color, width) -> {
         MatrixStack ms = new MatrixStack();
         ms.peek().getPositionMatrix().set(m0);
         part.forEachCuboid(ms, (e, path, index, cuboid) -> {
            Matrix4f m = e.getPositionMatrix();
            for (ModelPart.Quad side : cuboid.sides) {
               ModelPart.Vertex[] v = side.vertices();
               for (int i = 0; i < 4; i++) {
                  ModelPart.Vertex a = v[i], b = v[(i + 1) % 4];
                  line(vc, m, a.worldX(), a.worldY(), a.worldZ(), b.worldX(), b.worldY(), b.worldZ(), color, width);
               }
            }
         });
      });
   }

   // ---- edge lines ----

   private interface LineSet {
      void draw(VertexConsumer vc, Matrix4f m, int color, float width);
   }

   /** Two passes: a wide faint line for the glow, then a thin bright line on top. */
   private static void lines(RenderCommandQueue queue, MatrixStack matrices, LineSet set) {
      int rgb = lineRgb();
      float width = VoidCyanClient.handShaderLineWidth;
      queue.submitCustom(matrices, RenderLayers.linesTranslucent(), (entry, vc) -> {
         Matrix4f m = entry.getPositionMatrix();
         set.draw(vc, m, 0x38000000 | rgb, width * 3.5F);
         set.draw(vc, m, 0xFF000000 | rgb, width);
      });
   }

   private static void line(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int color, float width) {
      m.transformPosition(x1, y1, z1, A);
      m.transformPosition(x2, y2, z2, B);
      float dx = B.x - A.x, dy = B.y - A.y, dz = B.z - A.z;
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 1.0E-6F) return;
      dx /= len;
      dy /= len;
      dz /= len;
      vc.vertex(A.x, A.y, A.z).color(color).normal(dx, dy, dz).lineWidth(width);
      vc.vertex(B.x, B.y, B.z).color(color).normal(dx, dy, dz).lineWidth(width);
   }
}
