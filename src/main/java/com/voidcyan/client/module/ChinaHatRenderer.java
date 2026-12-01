package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.cosmetic.GlowShapes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;

/**
 * China Hat: a conical hat on the player model's head, so it turns, nods, sneaks, swims and flies with it and sits on
 * top of a helmet. A smooth shaded cone (slightly concave, brim drooping like a real one) with a darker underside and a
 * rim band, in several styles; hidden on invisible players.
 */
public class ChinaHatRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   public static final String[] STYLES = {"Solid", "Gradient", "Rainbow", "Stripes", "Glass", "Wireframe"};
   public static final int SOLID = 0, GRADIENT = 1, RAINBOW = 2, STRIPES = 3, GLASS = 4, WIREFRAME = 5;
   public static final String[] SHOW_ON = {"Everyone", "Only Me", "Only Others"};

   private static final int SEGMENTS = 48;
   private static final int RINGS = 6;
   private static final int STRIPE_COUNT = 16;

   public ChinaHatRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   @Override
   public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      if (!VoidCyanClient.isChinaHatEnabled || state.invisible) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean self = mc.player != null && state.id == mc.player.getId();
      int showOn = VoidCyanClient.chinaHatShowOn;
      if (showOn == 1 && !self || showOn == 2 && self) return;

      boolean helmet = state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty();
      float time = (float)((System.currentTimeMillis() % 3_600_000L) / 1000.0);
      Hat hat = new Hat(helmet, time, VoidCyanClient.chinaHatFullBright ? GlowShapes.FULL_BRIGHT : light);

      matrices.push();
      this.getContextModel().head.applyTransform(matrices);
      if (VoidCyanClient.chinaHatSpin > 0) matrices.multiply(new Quaternionf().rotationY(time * VoidCyanClient.chinaHatSpin / 25.0F));
      int style = VoidCyanClient.chinaHatStyle;
      if (style == WIREFRAME) {
         queue.submitCustom(matrices, RenderLayers.linesTranslucent(), (e, vc) -> hat.wireframe(vc, e));
      } else {
         RenderLayer white = hat.alpha < 0.999F ? RenderLayers.entityTranslucent(CosmeticTextures.white()) : RenderLayers.entityCutoutNoCull(CosmeticTextures.white());
         queue.submitCustom(matrices, white, (e, vc) -> hat.surface(vc, e));
      }

      if (VoidCyanClient.chinaHatRim || style == GLASS) {
         queue.submitCustom(matrices, RenderLayers.entityTranslucent(CosmeticTextures.white()), (e, vc) -> hat.rim(vc, e));
      }
      matrices.pop();
   }

   /** One hat's shape and colors for this frame (model units: 1 = 16 pixels, y points down, head top at y = -0.5). */
   private static final class Hat {
      final float radius;
      final float apexY;
      final float brimY;
      final float time;
      final int light;
      final float alpha;
      final int color1;
      final int color2;
      final int style;

      Hat(boolean helmet, float time, int light) {
         float size = MathHelper.clamp(VoidCyanClient.chinaHatSize, 0.3F, 3.0F);
         float height = MathHelper.clamp(VoidCyanClient.chinaHatHeight, 0.3F, 3.0F);
         this.radius = 0.62F * size;
         // Rests on the head (or a helmet); the brim droops below the crown like a real conical hat
         float rest = helmet ? -0.58F : -0.51F;
         this.brimY = rest + 0.07F * size;
         this.apexY = rest - 0.3F * size * height;
         this.time = time;
         this.light = light;
         this.style = VoidCyanClient.chinaHatStyle;
         float a = 1.0F - MathHelper.clamp(VoidCyanClient.chinaHatTransparency, 0, 95) / 100.0F;
         this.alpha = this.style == GLASS ? a * 0.4F : a;
         if (VoidCyanClient.chinaHatThemeColor) {
            int p = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
            this.color1 = p;
            this.color2 = mix(p, 0xFFFFFF, 0.55F);
         } else {
            this.color1 = (VoidCyanClient.chinaHatRed & 255) << 16 | (VoidCyanClient.chinaHatGreen & 255) << 8 | VoidCyanClient.chinaHatBlue & 255;
            this.color2 = VoidCyanClient.chinaHatColor2 & 0xFFFFFF;
         }
      }

      /** Height of the top surface at radius fraction t (0 = tip, 1 = brim): a gentle concave curve. */
      float y(float t) {
         return this.apexY + (this.brimY - this.apexY) * (float)Math.pow(t, 1.25);
      }

      /** Slope dy/dr of the top surface, for its normal. */
      float slope(float t) {
         float dt = Math.max(t, 0.02F);
         return (this.brimY - this.apexY) * 1.25F * (float)Math.pow(dt, 0.25) / this.radius;
      }

      /** RGB of the top surface at an angle (radians) and radius fraction t. */
      int color(float angle, float t) {
         switch (this.style) {
            case GRADIENT:
               return mix(this.color2, this.color1, t);
            case RAINBOW:
               return java.awt.Color.HSBtoRGB(angle / (float)(Math.PI * 2) + this.time * 0.08F, 0.7F, 1.0F) & 0xFFFFFF;
            case STRIPES:
               int stripe = (int)Math.floor(angle / (Math.PI * 2) * STRIPE_COUNT);
               return (stripe & 1) == 0 ? this.color1 : this.color2;
            default:
               return this.color1;
         }
      }

      void surface(VertexConsumer vc, MatrixStack.Entry e) {
         int a = (int)(this.alpha * 255.0F) << 24;
         float thick = 0.022F;
         for (int k = 0; k < RINGS; k++) {
            float t0 = k / (float)RINGS, t1 = (k + 1) / (float)RINGS;
            float r0 = t0 * this.radius, r1 = t1 * this.radius;
            float y0 = this.y(t0), y1 = this.y(t1);
            float s0 = this.slope(t0), s1 = this.slope(t1);
            for (int i = 0; i < SEGMENTS; i++) {
               float a0 = (float)(Math.PI * 2 * i / SEGMENTS), a1 = (float)(Math.PI * 2 * (i + 1) / SEGMENTS);
               // Stripes are flat per segment; the others blend smoothly
               float mid = (a0 + a1) * 0.5F;
               float ca0 = this.style == STRIPES ? mid : a0, ca1 = this.style == STRIPES ? mid : a1;
               float c0 = MathHelper.cos(a0), n0 = MathHelper.sin(a0), c1 = MathHelper.cos(a1), n1 = MathHelper.sin(a1);
               // Top, facing up and out
               top(vc, e, r0 * c0, y0, r0 * n0, a | this.color(ca0, t0), c0, n0, s0);
               top(vc, e, r0 * c1, y0, r0 * n1, a | this.color(ca1, t0), c1, n1, s0);
               top(vc, e, r1 * c1, y1, r1 * n1, a | this.color(ca1, t1), c1, n1, s1);
               top(vc, e, r1 * c0, y1, r1 * n0, a | this.color(ca0, t1), c0, n0, s1);
               // Underside, a little lower and darker, facing down
               int u0 = a | mix(this.color(ca0, t0), 0x000000, 0.45F), u1 = a | mix(this.color(ca1, t1), 0x000000, 0.45F);
               this.vertex(vc, e, r1 * c0, y1 + thick, r1 * n0, u1, 0.0F, 1.0F, 0.0F);
               this.vertex(vc, e, r1 * c1, y1 + thick, r1 * n1, u1, 0.0F, 1.0F, 0.0F);
               this.vertex(vc, e, r0 * c1, y0 + thick, r0 * n1, u0, 0.0F, 1.0F, 0.0F);
               this.vertex(vc, e, r0 * c0, y0 + thick, r0 * n0, u0, 0.0F, 1.0F, 0.0F);
            }
         }

         // The brim's edge, so the hat has some thickness from the side
         float r = this.radius, y = this.brimY;
         for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float)(Math.PI * 2 * i / SEGMENTS), a1 = (float)(Math.PI * 2 * (i + 1) / SEGMENTS);
            float c0 = MathHelper.cos(a0), n0 = MathHelper.sin(a0), c1 = MathHelper.cos(a1), n1 = MathHelper.sin(a1);
            int col = a | mix(this.color((a0 + a1) * 0.5F, 1.0F), 0x000000, 0.2F);
            this.vertex(vc, e, r * c0, y, r * n0, col, c0, 0.0F, n0);
            this.vertex(vc, e, r * c1, y, r * n1, col, c1, 0.0F, n1);
            this.vertex(vc, e, r * c1, y + thick, r * n1, col, c1, 0.0F, n1);
            this.vertex(vc, e, r * c0, y + thick, r * n0, col, c0, 0.0F, n0);
         }
      }

      private void top(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, int argb, float cos, float sin, float slope) {
         float len = (float)Math.sqrt(slope * slope + 1.0F);
         this.vertex(vc, e, x, y, z, argb, cos * slope / len, -1.0F / len, sin * slope / len);
      }

      private void vertex(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, int argb, float nx, float ny, float nz) {
         vc.vertex(e, x, y, z).color(argb).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(this.light).normal(e, nx, ny, nz);
      }

      /** A glowing band around the brim, gently pulsing. */
      void rim(VertexConsumer vc, MatrixStack.Entry e) {
         float pulse = 0.75F + 0.25F * MathHelper.sin(this.time * 2.4F);
         int a = (int)(MathHelper.clamp(this.alpha * 1.6F, 0.35F, 1.0F) * pulse * 255.0F) << 24;
         float r = this.radius + 0.004F, y = this.brimY, h = 0.03F;
         for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float)(Math.PI * 2 * i / SEGMENTS), a1 = (float)(Math.PI * 2 * (i + 1) / SEGMENTS);
            float c0 = MathHelper.cos(a0), n0 = MathHelper.sin(a0), c1 = MathHelper.cos(a1), n1 = MathHelper.sin(a1);
            int col = a | mix(this.color((a0 + a1) * 0.5F, 1.0F), 0xFFFFFF, 0.35F);
            vc.vertex(e, r * c0, y - h * 0.4F, r * n0).color(col).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, c0, 0, n0);
            vc.vertex(e, r * c1, y - h * 0.4F, r * n1).color(col).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, c1, 0, n1);
            vc.vertex(e, r * c1, y + h, r * n1).color(col).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, c1, 0, n1);
            vc.vertex(e, r * c0, y + h, r * n0).color(col).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, c0, 0, n0);
         }
      }

      /** Wireframe style: spokes from the tip and three rings. */
      void wireframe(VertexConsumer vc, MatrixStack.Entry e) {
         int a = (int)(Math.max(0.35F, this.alpha) * 255.0F) << 24;
         float width = 2.5F;
         int spokes = 24;
         for (int i = 0; i < spokes; i++) {
            float ang = (float)(Math.PI * 2 * i / spokes);
            float c = MathHelper.cos(ang), s = MathHelper.sin(ang);
            float px = 0, py = this.apexY, pz = 0;
            for (int k = 1; k <= RINGS; k++) {
               float t = k / (float)RINGS, rr = t * this.radius;
               float x = rr * c, y = this.y(t), z = rr * s;
               GlowShapes.line(vc, e, px, py, pz, x, y, z, a | this.color(ang, t), width);
               px = x;
               py = y;
               pz = z;
            }
         }
         for (float t : new float[]{0.4F, 0.7F, 1.0F}) {
            float rr = t * this.radius, y = this.y(t);
            for (int i = 0; i < SEGMENTS; i++) {
               float a0 = (float)(Math.PI * 2 * i / SEGMENTS), a1 = (float)(Math.PI * 2 * (i + 1) / SEGMENTS);
               GlowShapes.line(vc, e, rr * MathHelper.cos(a0), y, rr * MathHelper.sin(a0), rr * MathHelper.cos(a1), y, rr * MathHelper.sin(a1), a | this.color(a0, t), width);
            }
         }
      }
   }

   private static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }
}
