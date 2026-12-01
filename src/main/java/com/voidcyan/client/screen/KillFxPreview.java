package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.module.KillEffects;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A small looping preview of a kill effect, played on your own character: the model for the parts where the body
 * stays whole, and cubes cut from your skin for shattering, dust, the ghost and the spiral. Used in the wardrobe
 * stage and beside the Kill Effects settings.
 */
public final class KillFxPreview {
   private static int shownKind = -1;
   private static long startedAt;
   private static float[][] voxels;
   private static Identifier skin;
   private static long voxelsAt;

   private KillFxPreview() {
   }

   private static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private static int rgbOf(float[] v) {
      return Float.floatToRawIntBits(v[6]);
   }

   /**
    * Draws the preview in (x, y, w, h). `entityScale` converts GUI coordinates to the ones player models are drawn in
    * (the click GUI scales itself; plain screens pass 1).
    */
   public static void draw(DrawContext c, int kind, int x, int y, int w, int h, float alpha, float entityScale) {
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayerEntity p = mc.player;
      int a = (int)(alpha * 255);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      long now = System.currentTimeMillis();
      if (kind != shownKind) {
         shownKind = kind;
         startedAt = now;
      }
      float dur = KillEffects.duration(kind);
      float t = ((now - startedAt) % (long)((dur + 0.9F) * 1000)) / 1000.0F;
      float time = (now % 3_600_000L) / 1000.0F;

      // Little stage: dark backdrop, floor line with a soft glow
      GuiStyle.roundedRect(c, x, y, w, h, 8, (int)(a * 0.85F) << 24 | 0x0B0912);
      c.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0x00000000, (int)(a * 0.25F) << 24 | primary);
      GuiStyle.roundedOutline(c, x, y, w, h, 8, (int)(a * 0.35F) << 24 | primary);
      // The floor sits high enough that what lies on it (the portal) stays above the name strip
      int floorY = y + Math.round((h - 17) / 1.123F);
      int cx = x + w / 2;
      c.fill(x + 8, floorY, x + w - 8, floorY + 1, (int)(a * 0.25F) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(c, mc.textRenderer, KillEffects.EFFECTS[kind], cx, y + h - 14, a << 24 | 0xFFFFFF);
      if (p == null) {
         GuiStyle.textCentered(c, mc.textRenderer, "Join a world to preview", cx, y + h / 2 - 4, (int)(a * 0.6F) << 24 | 0xFFFFFF);
         return;
      }
      if (voxels == null || now - voxelsAt > 5000L) {
         voxels = KillEffects.previewVoxels(p);
         voxelsAt = now;
         try {
            skin = p.getSkin().body().texturePath();
         } catch (Throwable ignored) {
            skin = null;
         }
      }
      // Pixels per block, so a player (about 1.9 tall) fits with room above
      float s = Math.max(14.0F, (floorY - y - 16) / 2.6F);
      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 18);
      yShift = 0.0F;
      switch (kind) {
         case KillEffects.PORTAL -> portal(c, p, cx, floorY, s, t, time, a, x, y, w, entityScale);
         case KillEffects.DUST -> {
            if (t < 0.12F) model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
            else cubes(c, kind, cx, floorY, s, t, time, a);
         }
         case KillEffects.SWORDS -> swords(c, p, cx, floorY, s, t, a, entityScale);
         case KillEffects.ICE -> {
            if (t < 0.62F) {
               model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
               int ih = Math.round(2.05F * s * ease(t / 0.4F));
               GuiStyle.roundedRect(c, cx - Math.round(0.5F * s), floorY - ih, Math.round(s), ih, 2, (int)(a * 0.45F) << 24 | 0xBFE6FF);
               GuiStyle.roundedOutline(c, cx - Math.round(0.5F * s), floorY - ih, Math.round(s), ih, 2, (int)(a * 0.8F) << 24 | 0xFFFFFF);
            } else {
               cubes(c, kind, cx, floorY, s, t, time, a);
            }
         }
         case KillEffects.HOLE -> {
            float hs = KillEffects.holeSizeAt(t);
            int hy = floorY - Math.round(1.1F * s);
            ellipseRing(c, cx, hy, Math.round(0.95F * s * hs), 0.35F, a, 0xB46CFF);
            GuiStyle.roundedRect(c, cx - Math.round(0.4F * s * hs), hy - Math.round(0.4F * s * hs), Math.round(0.8F * s * hs), Math.round(0.8F * s * hs),
               Math.max(1, Math.round(0.4F * s * hs)), a << 24 | 0x050208);
            if (t < 0.25F) model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
            else cubes(c, kind, cx, floorY, s, t, time, a);
         }
         case KillEffects.SHATTER -> {
            if (t < 0.15F) model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
            else cubes(c, kind, cx, floorY, s, t, time, a);
         }
         case KillEffects.RIFT -> {
            float open = KillEffects.riftOpenAt(t);
            int rw = Math.max(1, Math.round(1.1F * s * open)), rh = Math.round(2.7F * s);
            if (open > 0.01F) c.drawTexture(RenderPipelines.GUI_TEXTURED, KillEffects.riftTexture(), cx - rw / 2, floorY - Math.round(1.15F * s) - rh / 2, 0, 0, rw, rh, 64, 256, 64, 256, a << 24 | 0xFFFFFF);
            if (t < 0.2F) model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
            else cubes(c, kind, cx, floorY, s, t, time, a);
         }
         case KillEffects.GHOST -> {
            if (t < 1.0F) model(c, p, cx, floorY, s, 15.0F, 0.0F, Math.min(19.9F, t * 22.0F), entityScale);
            if (t > 0.1F) cubes(c, kind, cx, floorY, s, t, time, a);
         }
         case KillEffects.WAVE -> {
            if (t < 1.35F) model(c, p, cx, floorY, s, 15.0F, 0.0F, Math.min(19.9F, t * 22.0F), entityScale);
            for (int ring = 0; ring < 2; ring++) {
               float d = (t - 0.5F - ring * 0.18F) / 1.0F;
               if (d < 0 || d > 1) continue;
               ellipseRing(c, cx, floorY, Math.round((0.3F + ease(d) * (ring == 0 ? 3.0F : 2.3F)) * s), 0.3F, (int)(a * (1.0F - d)), ring == 0 ? 0x5FF0FF : 0xFFFFFF);
            }
         }
         case KillEffects.CHICKEN -> chicken(c, p, cx, floorY, s, t, time, a, dur, entityScale);
         case KillEffects.GRAVE -> grave(c, p, cx, floorY, s, t, time, a, mc, entityScale);
         case KillEffects.BEAM -> beam(c, p, cx, floorY, s, t, time, a, y, entityScale);
         default -> {
            if (kind >= com.voidcyan.client.module.KillFxExtra.FIRST) extra(c, p, kind, cx, floorY, s, t, time, a, y, entityScale);
            else model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, entityScale);
         }
      }
      c.disableScissor();
   }

   // ---- pieces ----

   /** Your model standing on the floor (dy moves it up / down in pixels; deathTime tips it over like a death). */
   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void model(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float yawDeg, float dy, float deathTime, float ek) {
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(p);
         EntityRenderState st = r.createRenderState();
         r.updateRenderState(p, st, 1.0F);
         st.light = 15728880;
         st.shadowPieces.clear();
         st.outlineColor = 0;
         st.displayName = null;
         if (st instanceof LivingEntityRenderState l) {
            l.bodyYaw = 180.0F + yawDeg;
            l.relativeHeadYaw = 0.0F;
            l.pitch = 0.0F;
            l.deathTime = deathTime;
            l.hurt = false;
            l.width /= l.baseScale;
            l.height /= l.baseScale;
            l.baseScale = 1.0F;
         }
         int size = Math.round(s);
         int y1 = Math.round(floorY - 2.0F * s + dy), y2 = Math.round(floorY + 0.2F * s + dy);
         Vector3f tr = new Vector3f(0.0F, st.height / 2.0F + 0.0625F, 0.0F);
         c.addEntity(st, Math.max(1, Math.round(size * ek)), tr, new Quaternionf().rotateZ((float)Math.PI), new Quaternionf(),
            Math.round((cx - 2.0F * s) * ek), Math.round(y1 * ek), Math.round((cx + 2.0F * s) * ek), Math.round(y2 * ek));
      } catch (Throwable ignored) {
      }
   }

   private static void ellipseRing(DrawContext c, int cx, int cy, int r, float squash, int a, int rgb) {
      if (r < 1 || a <= 2) return;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().scale(1.0F, squash);
      GuiStyle.roundedOutline(c, -r, -r, r * 2, r * 2, r, a << 24 | rgb);
      GuiStyle.roundedOutline(c, -r + 1, -r + 1, r * 2 - 2, r * 2 - 2, Math.max(1, r - 1), (a / 2) << 24 | rgb);
      c.getMatrices().popMatrix();
   }

   private static void glow(DrawContext c, int cx, int cy, int r, int a, int rgb) {
      if (r < 1 || a <= 2) return;
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), cx - r, cy - r, 0, 0, r * 2, r * 2, 64, 64, 64, 64, a << 24 | rgb);
   }

   /** Your skin cubes, moving the way the effect moves them (seen from the front). */
   private static void cubes(DrawContext c, int kind, int cx, int floorY, float s, float t, float time, int a) {
      if (voxels == null) return;
      // Back half first so the front colors win where they overlap
      for (int pass = 0; pass < 2; pass++) {
         for (float[] v : voxels) {
            if ((v[2] < 0) != (pass == 0)) continue;
            float vx = v[0], vy = v[1], seed = v[7];
            int rgb = rgbOf(v);
            float px = vx, py = vy, scale = 1.0F, al = 1.0F;
            switch (kind) {
               case KillEffects.DUST -> {
                  float d = t - (0.12F + (1.0F - vy / 2.0F) * 0.8F + seed * 0.18F);
                  if (d > 0) {
                     float drift = d * 1.3F + d * d * 1.6F;
                     px += drift;
                     py += d * 0.45F + (float)Math.sin(d * 4.0F + seed * 9.0F) * 0.08F;
                     scale = Math.max(0.0F, 1.0F - d / 1.3F);
                     al = scale;
                     rgb = CosmeticTextures.mixRgb(rgb, 0x3A3028, Math.min(1.0F, d * 1.2F));
                  }
               }
               case KillEffects.ICE, KillEffects.SWORDS -> {
                  float d = t - (kind == KillEffects.ICE ? 0.62F : 2.5F);
                  if (d < 0) continue;
                  float dir = vx >= 0 ? 1 : -1;
                  px += dir * (0.6F + seed) * 1.4F * d;
                  float yy = vy + (2.0F + seed * 2.0F) * d - 9.0F * d * d;
                  py = Math.max(0.03F, yy);
                  al = MathHelper.clamp(1.0F - (d - 0.9F) / 0.8F, 0.0F, 1.0F);
                  rgb = CosmeticTextures.mixRgb(rgb, kind == KillEffects.ICE ? 0xBFE6FF : 0x8A1010, kind == KillEffects.ICE ? 0.55F : 0.35F);
               }
               case KillEffects.HOLE -> {
                  float d = MathHelper.clamp((t - 0.25F - seed * 0.35F) / 1.4F, 0.0F, 1.0F);
                  float k = 1.0F - (float)Math.pow(d, 1.6);
                  float ang = d * d * 12.0F;
                  float lx = vx, ly = vy - 1.1F;
                  px = (lx * (float)Math.cos(ang) - ly * 0.3F * (float)Math.sin(ang)) * k;
                  py = 1.1F + ly * k + lx * (float)Math.sin(ang) * 0.3F * k;
                  scale = k;
                  al = Math.min(1.0F, k * 1.5F);
                  rgb = CosmeticTextures.mixRgb(rgb, 0x6A2CC8, d * 0.8F);
               }
               case KillEffects.SHATTER -> {
                  float d = Math.max(0.0F, t - 0.15F - vy / 2.0F * 0.12F);
                  float dir = vx >= 0 ? 1 : -1;
                  float yy = vy + (0.5F + seed) * d - 9.8F * d * d;
                  boolean landed = yy < 0.02F;
                  py = landed ? 0.02F : yy;
                  px += dir * (0.6F + seed * 0.9F) * (landed ? Math.min(d, 0.45F) : d);
                  al = 0.85F * MathHelper.clamp(1.0F - (t - 0.15F - 1.2F) / 0.9F, 0.0F, 1.0F);
                  rgb = CosmeticTextures.mixRgb(rgb, 0x6FF4FF, 0.55F);
               }
               case KillEffects.RIFT -> {
                  float k = ease(MathHelper.clamp((t - 0.2F) / 0.55F, 0.0F, 1.0F));
                  px = vx * (1.0F - 0.96F * k);
                  py = vy * (1.0F + 0.25F * k);
                  al = MathHelper.clamp(1.0F - (t - 0.7F) / 0.15F, 0.0F, 1.0F);
               }
               case KillEffects.GHOST -> {
                  float d = t - 0.1F;
                  float rise = ease(MathHelper.clamp(d / 2.2F, 0.0F, 1.0F)) * 2.3F;
                  float gone = t - (0.95F + (1.0F - vy / 2.0F) * 0.8F + seed * 0.25F);
                  px += (float)Math.sin(t * 2.2F + vy * 3.0F) * 0.06F;
                  py += rise + Math.max(0.0F, gone) * 0.6F;
                  al = 0.5F * Math.min(1.0F, d / 0.3F) * MathHelper.clamp(1.0F - gone / 0.45F, 0.0F, 1.0F);
                  scale = gone > 0.0F ? Math.max(0.0F, 1.0F - gone / 0.5F) : 1.0F;
                  rgb = CosmeticTextures.mixRgb(rgb, 0x5FF0FF, 0.75F);
               }
               default -> {
                  float[] m = com.voidcyan.client.module.KillFxExtra.cube(kind, vx, vy, v[2], seed, t);
                  if (m == null) continue;
                  px = m[0];
                  py = m[1] - yShift;
                  if (kind == com.voidcyan.client.module.KillFxExtra.FIREWORK) {
                     // A smaller burst so it fits the box: half the spread around where it bursts
                     float by = 1.0F + com.voidcyan.client.module.KillFxExtra.FIREWORK_LIFT - yShift;
                     px *= 0.5F;
                     py = by + (py - by) * 0.5F;
                  }
                  if (kind == com.voidcyan.client.module.KillFxExtra.FIREWORK) {
                     // A smaller burst so it fits the box: half the spread around where it bursts
                     float by = 1.0F + com.voidcyan.client.module.KillFxExtra.FIREWORK_LIFT - yShift;
                     px *= 0.5F;
                     py = by + (py - by) * 0.5F;
                  }
                  scale = m[3];
                  al = m[4];
                  if (m[7] > 0.0F) rgb = CosmeticTextures.mixRgb(rgb, Float.floatToRawIntBits(m[6]), m[7]);
               }
            }
            if (scale <= 0.02F || al <= 0.02F) continue;
            float hw = v[3] * s * scale / 2.0F, hh = v[4] * s * scale / 2.0F;
            int sx = Math.round(cx + px * s), sy = Math.round(floorY - py * s);
            c.fill(Math.round(sx - hw), Math.round(sy - hh), Math.max(Math.round(sx - hw) + 1, Math.round(sx + hw)), Math.max(Math.round(sy - hh) + 1, Math.round(sy + hh)),
               (int)(a * al) << 24 | rgb);
         }
      }
   }

   private static void portal(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float t, float time, int a, int x, int y, int w, float ek) {
      float size = KillEffects.portalSizeAt(t);
      int r = Math.round(0.95F * s * size);
      glow(c, cx, floorY, Math.round(r * 1.4F), (int)(a * 0.5F), 0x7A2CFF);
      if (r > 0) {
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx, floorY);
         c.getMatrices().scale(1.0F, 0.3F);
         GuiStyle.roundedRect(c, -r, -r, r * 2, r * 2, r, a << 24 | 0xB46CFF);
         GuiStyle.roundedRect(c, -r + 3, -r + 3, r * 2 - 6, r * 2 - 6, Math.max(1, r - 3), a << 24 | 0x050208);
         c.getMatrices().popMatrix();
      }
      float sink = KillEffects.portalSinkAt(t);
      // The body goes down into the void: everything below the floor is cut off
      if (t < 2.1F) {
         c.enableScissor(x + 1, y + 1, x + w - 1, floorY);
         model(c, p, cx, floorY, s, 15.0F, sink * s, 0, ek);
         c.disableScissor();
      }
      // Two ringed tentacles out of the rim, curling in to grab and pulling down
      float out = ease(MathHelper.clamp((t - 0.2F) / 0.6F, 0.0F, 1.0F)) * (1.0F - ease(MathHelper.clamp((t - 2.05F) / 0.35F, 0.0F, 1.0F)));
      if (out <= 0.02F) return;
      float grab = ease(MathHelper.clamp((t - 0.62F) / 0.3F, 0.0F, 1.0F));
      for (int side = -1; side <= 1; side += 2) {
         float gy = (0.85F + (side > 0 ? 0.25F : 0.0F)) - sink;
         float bx = side * 0.92F, by = 0.0F;
         float tipX = side * (0.9F + (1.0F - grab) * 0.1F) + (side * -0.6F) * grab, tipY = 2.1F + (gy - 2.1F) * grab;
         float c1x = side * 1.35F, c1y = 1.1F, c2x = side * (1.15F - 0.4F * grab), c2y = 1.9F + (gy + 0.45F - 1.9F) * grab;
         int n = Math.round(16 * out);
         for (int i = 0; i <= n; i++) {
            float u = i / 16.0F, v = 1.0F - u;
            float qx = v * v * v * bx + 3 * v * v * u * c1x + 3 * v * u * u * c2x + u * u * u * tipX;
            float qy = v * v * v * by + 3 * v * v * u * c1y + 3 * v * u * u * c2y + u * u * u * tipY;
            int half = Math.max(1, Math.round((0.09F - 0.045F * u) * s));
            int col = i % 4 == 3 ? 0xE0883A : (i % 2 == 0 ? 0x4A2C82 : 0x5E38A0);
            int sx = Math.round(cx + qx * s), sy = Math.round(floorY - qy * s);
            if (sy > floorY) continue;
            c.fill(sx - half, sy - half, sx + half, sy + half, a << 24 | col);
            if (i == n) glow(c, sx, sy, Math.max(3, half * 3), (int)(a * 0.7F), 0xF07AE6);
         }
      }
   }

   private static void swords(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float t, int a, float ek) {
      // Seen from the side so the blades in the back show
      if (t < 2.5F) model(c, p, cx, floorY, s, 75.0F, 0.0F, 0, ek);
      if (t >= 2.5F) cubes(c, KillEffects.SWORDS, cx, floorY, s, t, 0, a);
      Random r = new Random(7L);
      for (int i = 0; i < 5; i++) {
         float hit = 0.1F + i * 0.16F;
         float ey = 0.85F + r.nextFloat() * 0.6F, tilt = (r.nextFloat() - 0.5F) * 0.6F;
         if (t < hit || t > 2.55F) continue;
         float fly = 1.0F - ease((t - hit) / 0.14F);
         // The back faces right here: blades come in from the right, hilts stay sticking out
         float entryX = 0.16F, len = 1.15F;
         float tipX = entryX - 0.35F + fly * 1.3F, endX = tipX + len;
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx + entryX * s, floorY - ey * s);
         c.getMatrices().rotate(tilt);
         c.getMatrices().translate(-entryX * s, 0);
         int x0 = Math.round(tipX * s), x1 = Math.round(endX * s);
         int bh = Math.max(1, Math.round(0.035F * s));
         c.fill(x0, -bh, x1 - Math.round(0.35F * s), bh, a << 24 | 0xC8DCEE);
         c.fill(x0, -bh, x1 - Math.round(0.35F * s), -bh + 1, a << 24 | 0x6FE8FF);
         int gx = x1 - Math.round(0.35F * s);
         c.fill(gx, -bh * 3, gx + Math.max(1, Math.round(0.05F * s)), bh * 3, a << 24 | 0xE6B84A);
         c.fill(gx, -bh, x1, bh, a << 24 | 0x6A4026);
         c.getMatrices().popMatrix();
      }
   }

   private static void chicken(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float t, float time, int a, float dur, float ek) {
      if (t < 0.18F) model(c, p, cx, floorY, s, 15.0F, 0.0F, 0, ek);
      if (t > 0.12F && t < 0.5F) glow(c, cx, floorY - Math.round(0.8F * s), Math.round(0.9F * s), (int)(a * (1.0F - (t - 0.12F) / 0.38F)), 0xFFFFFF);
      if (t < 0.15F) return;
      float pop = Math.min(1.0F, (t - 0.15F) / 0.25F) * Math.min(1.0F, (dur - t) / 0.35F);
      float run = Math.max(0.0F, t - 0.3F) * 1.4F;
      int k = Math.max(1, Math.round(s / 9.0F * pop));
      int bx = Math.round(cx + run * s - 3 * k), by = floorY - Math.round(Math.abs((float)Math.sin(t * 14.0F)) * 2) - 8 * k;
      c.fill(bx, by, bx + 8 * k, by + 6 * k, a << 24 | 0xF4F4F4);
      c.fill(bx + 5 * k, by - 5 * k, bx + 9 * k, by + k, a << 24 | 0xF4F4F4);
      c.fill(bx + 6 * k, by - 7 * k, bx + 8 * k, by - 5 * k, a << 24 | 0xD8202A);
      c.fill(bx + 9 * k, by - 3 * k, bx + 11 * k, by - 2 * k, a << 24 | 0xF2A030);
      int step = (int)(t * 12) % 2;
      c.fill(bx + 2 * k + step * k, by + 6 * k, bx + 3 * k + step * k, by + 8 * k, a << 24 | 0xF2A030);
      c.fill(bx + 5 * k - step * k, by + 6 * k, bx + 6 * k - step * k, by + 8 * k, a << 24 | 0xF2A030);
   }

   private static void grave(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float t, float time, int a, MinecraftClient mc, float ek) {
      if (t < 0.48F) model(c, p, cx, floorY, s, 15.0F, 0.0F, Math.min(19.9F, t * 22.0F), ek);
      if (t > 0.42F && t < 0.8F) glow(c, cx, floorY - Math.round(0.6F * s), Math.round(0.8F * s), (int)(a * (1.0F - (t - 0.42F) / 0.38F)), 0xFFFFFF);
      float rise = KillEffects.graveRiseAt(t);
      if (rise <= -0.99F) return;
      int gw = Math.round(0.5F * s), gh = Math.round(0.93F * s);
      int gy = floorY - gh + Math.round(-rise * gh);
      // Stone cut off at the floor while it rises / sinks
      c.enableScissor(cx - gw, 0, cx + gw + 1, floorY);
      GuiStyle.roundedRect(c, cx - gw / 2 - 1, gy, gw + 2, gh, Math.max(1, gw / 3), a << 24 | 0x8C8C90);
      int fs = Math.round(0.26F * s);
      if (skin != null) {
         c.drawTexture(RenderPipelines.GUI_TEXTURED, skin, cx - fs / 2, gy + Math.round(0.35F * s), 8, 8, fs, fs, 8, 8, 64, 64, a << 24 | 0xFFFFFF);
         c.drawTexture(RenderPipelines.GUI_TEXTURED, skin, cx - fs / 2, gy + Math.round(0.35F * s), 40, 8, fs, fs, 8, 8, 64, 64, a << 24 | 0xFFFFFF);
      }
      c.fill(cx - 1, gy + Math.round(0.08F * s), cx + 1, gy + Math.round(0.26F * s), a << 24 | 0x5A5A60);
      c.fill(cx - 3, gy + Math.round(0.13F * s), cx + 3, gy + Math.round(0.17F * s), a << 24 | 0x5A5A60);
      c.disableScissor();
      if (rise > -0.2F) {
         String name = "☠ " + p.getName().getString();
         int tw = mc.textRenderer.getWidth(name);
         c.fill(cx - tw / 2 - 2, gy - 13, cx + tw / 2 + 2, gy - 3, (int)(a * 0.45F) << 24);
         GuiStyle.textCentered(c, mc.textRenderer, name, cx, gy - 12, a << 24 | 0xFFFFFF);
         float flick = 0.85F + 0.15F * (float)Math.sin(time * 23.0F);
         glow(c, cx + gw / 2 + 4, floorY - 3, Math.round(4 * flick) + 2, a, 0xFFB050);
      }
   }

   /** The preview box is short: the firework only launches this far in it, and its sparks are shifted down to match. */
   private static float yShift;

   /** The newer effects (KillFxExtra): the body until it breaks up, then the cubes, with a few glows of their own. */
   private static void extra(DrawContext c, ClientPlayerEntity p, int kind, int cx, int floorY, float s, float t, float time, int a, int top, float ek) {
      float until = com.voidcyan.client.module.KillFxExtra.bodyUntil(kind);
      float launch = 0.6F;
      yShift = kind == com.voidcyan.client.module.KillFxExtra.FIREWORK ? com.voidcyan.client.module.KillFxExtra.FIREWORK_LIFT - launch : 0.0F;
      Random r = new Random(kind * 977L);
      switch (kind) {
         case com.voidcyan.client.module.KillFxExtra.LIGHTNING -> {
            if (t > 0.1F && t < 0.5F && (int)(t * 30.0F) % 3 != 0) {
               // The bolt: a jagged line from the top down to their head
               int px = cx, py = top;
               int head = Math.round(floorY - 2.0F * s);
               while (py < head) {
                  int nx = cx + Math.round((r.nextFloat() - 0.5F) * 0.8F * s), ny = Math.min(head, py + Math.round(0.35F * s));
                  for (int k = 0; k <= 4; k++) {
                     int x = px + (nx - px) * k / 4, yy = py + (ny - py) * k / 4;
                     c.fill(x - 1, yy, x + 2, yy + 3, a << 24 | 0xE8F0FF);
                  }
                  px = nx;
                  py = ny;
               }
               glow(c, cx, Math.round(floorY - 1.0F * s), Math.round(1.4F * s), (int)(a * 0.8F), 0xC8DCFF);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.MATRIX -> {
            for (int i = 0; i < 14; i++) {
               int colX = Math.round(cx + (r.nextFloat() - 0.5F) * 1.6F * s);
               float sp = 2.0F + r.nextFloat() * 1.5F, ph = r.nextFloat();
               float yy = 3.2F - ((t * sp + ph * 3.2F) % 3.2F);
               int py = Math.round(floorY - yy * s);
               c.fill(colX, py, colX + 2, py + 3, (int)(a * 0.8F) << 24 | (i % 4 == 0 ? 0xC8FFD8 : 0x2AFF6A));
            }
            if (t > 0.3F) glow(c, cx, floorY, Math.round(0.9F * s), (int)(a * 0.4F), 0x2AFF6A);
         }
         case com.voidcyan.client.module.KillFxExtra.MELT -> {
            float pool = Math.min(1.0F, Math.max(0.0F, (t - 0.3F) / 0.8F)) * Math.min(1.0F, Math.max(0.0F, (2.8F - t) / 0.8F));
            ellipseRing(c, cx, floorY, Math.round(1.3F * s * pool) + 1, 0.25F, (int)(a * pool), 0xFF6A10);
            glow(c, cx, floorY, Math.round(1.2F * s * pool) + 1, (int)(a * 0.6F * pool), 0xFF6A10);
         }
         case com.voidcyan.client.module.KillFxExtra.TORNADO -> {
            for (int i = 0; i < 4; i++) {
               float h = 0.4F + i * 0.6F;
               int rr = Math.round((0.4F + h * 0.35F) * s);
               ellipseRing(c, cx + Math.round(MathHelper.sin(time * 6.0F + i) * 0.1F * s), Math.round(floorY - h * s), rr, 0.3F,
                  (int)(a * 0.35F * Math.min(1.0F, t * 3.0F) * Math.max(0.0F, Math.min(1.0F, (2.7F - t) / 0.4F))), 0xE8E4D8);
            }
         }
         default -> {
         }
      }
      if (t < until) {
         float[] b = com.voidcyan.client.module.KillFxExtra.body(kind, t);
         float lift = kind == com.voidcyan.client.module.KillFxExtra.FIREWORK ? b[0] / com.voidcyan.client.module.KillFxExtra.FIREWORK_LIFT * launch : b[0];
         if (kind == com.voidcyan.client.module.KillFxExtra.FIREWORK) glow(c, cx, Math.round(floorY - lift * s), Math.round(0.5F * s), a, 0xFFC860);
         model(c, p, cx, floorY, s, 15.0F + b[1], -lift * s, 0, ek);
      } else {
         cubes(c, kind, cx, floorY, s, t, time, a);
      }
      switch (kind) {
         case com.voidcyan.client.module.KillFxExtra.FIREWORK -> {
            if (t > 0.75F && t < 1.1F) glow(c, cx, Math.round(floorY - (1.0F + launch) * s), Math.round(2.0F * s), (int)(a * (1.0F - (t - 0.75F) / 0.35F)), 0xFFFFFF);
         }
         case com.voidcyan.client.module.KillFxExtra.CONFETTI -> {
            if (t > 0.15F && t < 0.4F) glow(c, cx, Math.round(floorY - s), Math.round(1.3F * s), (int)(a * (1.0F - (t - 0.15F) / 0.25F)), 0xFFFFFF);
         }
         case com.voidcyan.client.module.KillFxExtra.EXPLOSION -> {
            if (t > 0.4F && t < 0.9F) {
               float d = (t - 0.4F) / 0.5F;
               glow(c, cx, Math.round(floorY - s), Math.round((0.8F + d * 2.0F) * s), (int)(a * (1.0F - d)), 0xFF8A20);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.INFERNO -> {
            for (int i = 0; i < 12; i++) {
               float born = r.nextFloat() * 2.3F, life = 0.5F + r.nextFloat() * 0.4F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float k = d / life;
               glow(c, Math.round(cx + (r.nextFloat() - 0.5F) * 0.7F * s), Math.round(floorY - (0.3F + k * 1.6F) * s), Math.round(0.3F * s * (1.0F - k * 0.6F)) + 1,
                  (int)(a * (1.0F - k)), k < 0.4F ? 0xFFC040 : 0xFF5A10);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.BUBBLES -> {
            if (voxels == null || t < until) break;
            for (int i = 0; i < voxels.length; i += 2) {
               float[] v = voxels[i];
               float[] m = com.voidcyan.client.module.KillFxExtra.cube(kind, v[0], v[1], v[2], v[7], t);
               if (m == null) continue;
               int bx = Math.round(cx + m[0] * s), by = Math.round(floorY - m[1] * s), br = Math.max(2, Math.round(0.11F * s));
               GuiStyle.roundedOutline(c, bx - br, by - br, br * 2, br * 2, br, (int)(a * 0.6F) << 24 | 0xBFF0FF);
            }
         }
         default -> {
         }
      }
   }

   private static void beam(DrawContext c, ClientPlayerEntity p, int cx, int floorY, float s, float t, float time, int a, int top, float ek) {
      float pw = KillEffects.beamPower(t);
      int bottom = Math.round(floorY - (1.0F - ease(Math.min(1.0F, t / 0.3F))) * (floorY - top));
      if (pw > 0.01F) {
         int hw = Math.round(0.7F * s * pw), core = Math.max(1, Math.round(0.22F * s * pw));
         c.fillGradient(cx - hw, top, cx + hw, bottom, 0x00FFD878, (int)(a * 0.45F * pw) << 24 | 0xFFD878);
         c.fillGradient(cx - core, top, cx + core, bottom, (int)(a * 0.2F * pw) << 24 | 0xFFFFFF, (int)(a * 0.95F * pw) << 24 | 0xFFFFFF);
         glow(c, cx, floorY, Math.round(1.1F * s * pw), (int)(a * 0.6F * pw), 0xFFD878);
      }
      float lift = KillEffects.beamLift(t);
      if (t < 3.0F) {
         glow(c, cx, Math.round(floorY - (1.0F + lift) * s), Math.round(0.9F * s), (int)(a * 0.45F), 0xFFE9A8);
         model(c, p, cx, floorY, s, 15.0F + Math.max(0.0F, t - 0.45F) * 110.0F, -lift * s, 0, ek);
      } else if (t < 3.35F) {
         glow(c, cx, Math.round(floorY - (1.0F + KillEffects.beamLift(3.0F)) * s), Math.round(1.6F * s), (int)(a * (1.0F - (t - 3.0F) / 0.35F)), 0xFFFFFF);
      }
      Random r = new Random(11L);
      for (int i = 0; i < 18; i++) {
         float born = r.nextFloat() * 2.8F, life = 0.9F + r.nextFloat() * 0.8F;
         float d = t - born;
         if (d < 0 || d > life) continue;
         int px = Math.round(cx + (r.nextFloat() - 0.5F) * 0.9F * s), py = Math.round(floorY - d * (3.0F + r.nextFloat() * 4.0F) * s * 0.35F);
         c.fill(px, py, px + 2, py + 2, (int)(a * (1.0F - d / life) * pw) << 24 | 0xFFF4C8);
      }
   }
}
