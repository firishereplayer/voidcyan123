package com.voidcyan.client.more;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import com.voidcyan.client.module.WaypointRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;

/**
 * The moving parts of the newer World Change themes: a swirling cloud dome over the fire and storm skies, lightning,
 * rain with ripples where it lands, falling embers, and floating wireframe cubes for Cyber.
 */
final class WorldChangeFx {
   private WorldChangeFx() {
   }

   private static final float PI = (float)Math.PI;

   // ================================================================ sky dome

   private static final int DOME = 256;
   private static RenderPipeline domePipeline;
   private static boolean domeFailed;
   private static Identifier domeId;
   private static RenderLayer domeLayer;
   private static int domeTheme = -1, domeJobTheme = -1;
   private static CompletableFuture<NativeImage> domeJob;

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static RenderLayer domeLayer(Identifier tex) {
      if (domePipeline == null) {
         domePipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
            .withLocation(Identifier.of("voidcyan", "pipeline/world_change_dome"))
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build();
      }
      return RenderLayerInvoker.voidcyan$of("voidcyan_world_change_dome", RenderSetup.builder(domePipeline).texture("Sampler0", tex).build());
   }

   private static void updateDome(int th) {
      if (domeTheme != th && (domeJob == null || domeJobTheme != th)) {
         if (domeJob != null) domeJob.thenAccept(NativeImage::close);
         domeJobTheme = th;
         domeJob = CompletableFuture.supplyAsync(() -> paintDome(th));
      }
      if (domeJob != null && domeJob.isDone()) {
         CompletableFuture<NativeImage> j = domeJob;
         domeJob = null;
         NativeImage img = j.join();
         var tm = MinecraftClient.getInstance().getTextureManager();
         Identifier id = Identifier.of("voidcyan", "world_change/dome_" + domeJobTheme + "_" + (System.nanoTime() & 0xFFFF));
         tm.registerTexture(id, new Smooth("voidcyan_world_change_dome", img));
         if (domeId != null) tm.destroyTexture(domeId);
         domeId = id;
         domeTheme = domeJobTheme;
         domeLayer = domeLayer(id);
      }
   }

   private static void freeDome() {
      if (domeId != null) {
         MinecraftClient.getInstance().getTextureManager().destroyTexture(domeId);
         domeId = null;
         domeLayer = null;
         domeTheme = -1;
      }
   }

   /** A spiral of cloud arms around the centre, seen from below: white shapes on clear, tinted per layer when drawn. */
   private static NativeImage paintDome(int th) {
      NativeImage img = new NativeImage(DOME, DOME, true);
      float twist = th == WorldChange.FIRESTORM ? 4.0F : 2.5F;
      for (int j = 0; j < DOME; j++) {
         for (int i = 0; i < DOME; i++) {
            float dx = (i + 0.5F) / DOME * 2.0F - 1.0F, dy = (j + 0.5F) / DOME * 2.0F - 1.0F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            float a = (float)Math.atan2(dy, dx) + r * twist;
            float n = fbm((float)Math.cos(a) * 1.6F + 3.0F, (float)Math.sin(a) * 1.6F + 3.0F, r * 6.0F, th * 17);
            float alpha = smooth(0.38F, 0.72F, n) * (1.0F - smooth(0.9F, 1.0F, r)) * smooth(0.0F, 0.12F, r);
            int g = c255((0.55F + 0.45F * n) * 255.0F);
            img.setColorArgb(i, j, c255(alpha * 255.0F) << 24 | g << 16 | g << 8 | g);
         }
      }
      return img;
   }

   /** The moving cloud layers over the Firestorm and Rainstorm skies; called right after the sky itself is drawn. */
   static void dome(WorldRenderContext ctx, MinecraftClient mc, int th, float h, float dim) {
      if (domeFailed) return;
      if (th != WorldChange.FIRESTORM && th != WorldChange.RAINSTORM) {
         freeDome();
         return;
      }
      try {
         updateDome(th);
         if (domeLayer == null || domeTheme != th) return;
         MatrixStack.Entry e = ctx.matrices().peek();
         VertexConsumer vc = ctx.consumers().getBuffer(domeLayer);
         float t = (MoreModules.now() % 3_600_000L) / 1000.0F, r = h * 0.97F;
         if (th == WorldChange.FIRESTORM) {
            layer(vc, e, r, 0xFFB040, 0.3F, t * 0.03F, false, 1.0F, dim);
            layer(vc, e, r * 0.985F, 0x2A0804, 0.3F, -t * 0.05F, true, 1.0F, dim);
            layer(vc, e, r * 0.97F, 0xFF5A10, 0.25F, t * 0.07F, false, 0.8F, dim);
         } else {
            layer(vc, e, r, 0x3A8A98, 0.2F, t * 0.015F, false, 1.0F, dim);
            layer(vc, e, r * 0.985F, 0x02080C, 0.3F, -t * 0.025F, true, 1.0F, dim);
            float f = flash();
            if (f > 0.01F) layer(vc, e, r * 0.98F, 0xDDF4FF, 0.6F * f, -t * 0.025F, true, 1.0F, 1.0F);
         }
      } catch (Throwable ex) {
         domeFailed = true;
         System.err.println("[voidcyan] World Change sky clouds stopped: " + ex);
      }
   }

   private static final float DOME_LOW = (float)Math.toRadians(-5.0), DOME_FADE = (float)Math.toRadians(20.0);

   private static void layer(VertexConsumer vc, MatrixStack.Entry e, float r, int rgb, float alpha, float rot, boolean mirror, float scale, float dim) {
      int rings = 14, segs = 40;
      int col = c255(cr(rgb) * dim) << 16 | c255(cg(rgb) * dim) << 8 | c255(cb(rgb) * dim);
      float top = PI / 2.0F, span = top - DOME_LOW;
      for (int k = 0; k < rings; k++) {
         float el0 = top - span * k / rings, el1 = top - span * (k + 1) / rings;
         for (int s = 0; s < segs; s++) {
            float az0 = 2.0F * PI * s / segs, az1 = 2.0F * PI * (s + 1) / segs;
            vert(vc, e, r, el0, az0, col, alpha, rot, mirror, scale, span);
            vert(vc, e, r, el0, az1, col, alpha, rot, mirror, scale, span);
            vert(vc, e, r, el1, az1, col, alpha, rot, mirror, scale, span);
            vert(vc, e, r, el1, az0, col, alpha, rot, mirror, scale, span);
         }
      }
   }

   private static void vert(VertexConsumer vc, MatrixStack.Entry e, float r, float el, float az, int rgb, float alpha, float rot, boolean mirror,
      float scale, float span) {
      float ce = (float)Math.cos(el);
      float x = r * ce * (float)Math.cos(az), y = r * (float)Math.sin(el), z = r * ce * (float)Math.sin(az);
      float pr = (PI / 2.0F - el) / span * 0.5F * scale;
      float ang = (mirror ? -az : az) + rot;
      float u = 0.5F + pr * (float)Math.cos(ang), v = 0.5F + pr * (float)Math.sin(ang);
      float a = alpha * clamp01((el - DOME_LOW) / DOME_FADE);
      vc.vertex(e, x, y, z).texture(u, v).color(c255(a * 255.0F) << 24 | rgb);
   }

   // ================================================================ lightning

   private static int flashSlot;

   /** 0..1 brightness of the current lightning flash (a double flicker, then a fade); about one every 13 seconds. */
   static float flash() {
      long now = MoreModules.now();
      long slot = now / 2000L;
      float best = 0.0F;
      for (long s = slot - 1L; s <= slot; s++) {
         int si = (int)s;
         if (rnd(si, 1, 404) >= 0.15F) continue;
         long at = s * 2000L + (long)(rnd(si, 2, 404) * 1400.0F);
         float dt = (now - at) / 1000.0F;
         if (dt < 0.0F) continue;
         float f = dt < 0.06F ? 1.0F : dt < 0.12F ? 0.2F : dt < 0.2F ? 0.85F : (float)Math.exp(-(dt - 0.2F) * 8.0F);
         if (f > best) {
            best = f;
            flashSlot = si;
         }
      }
      return best;
   }

   // ================================================================ decor

   private static final class Pt {
      double x, y, z, ground;
      float vx, vy, vz, size, phase, spin, age;
      int color;
      boolean dead;
   }

   private static final List<Pt> parts = new ArrayList<>();
   private static final List<Pt> ripples = new ArrayList<>();
   private static final Random RNG = new Random();
   private static int partsTheme = -1;
   private static long last;
   private static boolean decorFailed;

   static void clear() {
      parts.clear();
      ripples.clear();
      partsTheme = -1;
      last = 0L;
   }

   /**
    * Draws the theme's own decor. True when it replaces the simple floating bits (Firestorm, Rainstorm); Cyber adds
    * its wire cubes on top of the rising sparks.
    */
   static boolean decor(WorldRenderContext ctx, MinecraftClient mc, int th, float amount) {
      boolean mine = th == WorldChange.CYBER || th == WorldChange.FIRESTORM || th == WorldChange.RAINSTORM;
      if (!mine) {
         if (partsTheme != -1) clear();
         return false;
      }
      boolean replaces = true;
      if (decorFailed || mc.world == null) return replaces;
      try {
         if (th != partsTheme) {
            parts.clear();
            ripples.clear();
            partsTheme = th;
         }
         Camera camera = mc.gameRenderer.getCamera();
         Vec3d cam = camera.getCameraPos();
         long now = MoreModules.now();
         float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1000.0F);
         last = now;
         float t = (now % 3_600_000L) / 1000.0F;
         Matrix4f m = ctx.matrices().peek().getPositionMatrix();
         VertexConsumer vc = ctx.consumers().getBuffer(WaypointRenderer.quadLayer(false));
         switch (th) {
            case WorldChange.CYBER -> {
               cubes(vc, m, cam, dt, t, amount);
               motes(vc, m, cam, dt, t, amount);
            }
            case WorldChange.FIRESTORM -> embers(vc, m, cam, dt, t, amount);
            default -> rain(mc, vc, m, cam, dt, amount);
         }
      } catch (Throwable ex) {
         decorFailed = true;
         System.err.println("[voidcyan] World Change effects stopped: " + ex);
      }
      return replaces;
   }

   private static boolean away(Pt p, Vec3d cam, float range) {
      return Math.abs(p.x - cam.x) > range || Math.abs(p.z - cam.z) > range;
   }

   private static void fit(List<Pt> list, int want, java.util.function.Supplier<Pt> make) {
      while (list.size() < want) list.add(make.get());
      while (list.size() > want) list.remove(list.size() - 1);
   }

   // ---------------------------------------------------------------- Cyber: floating wireframe cubes

   private static final float CUBE_RANGE = 18.0F;

   private static Pt cube(Vec3d cam, boolean anywhere) {
      Random r = RNG;
      Pt p = new Pt();
      p.x = cam.x + (r.nextFloat() * 2.0F - 1.0F) * CUBE_RANGE;
      p.z = cam.z + (r.nextFloat() * 2.0F - 1.0F) * CUBE_RANGE;
      p.y = anywhere ? cam.y - 4.0 + r.nextFloat() * 14.0F : cam.y - 6.0;
      p.vy = 0.1F + r.nextFloat() * 0.2F;
      p.size = 0.15F + r.nextFloat() * 0.25F;
      p.phase = r.nextFloat() * 6.2832F;
      p.spin = (r.nextFloat() * 2.0F - 1.0F) * 0.9F;
      p.color = r.nextInt(5) == 0 ? 0x34FFD2 : 0x2EF2FF;
      return p;
   }

   private static void cubes(VertexConsumer vc, Matrix4f m, Vec3d cam, float dt, float t, float amount) {
      fit(parts, Math.round(16 * amount), () -> cube(cam, true));
      float[] cx = new float[8], cy = new float[8], cz = new float[8];
      for (int i = 0; i < parts.size(); i++) {
         Pt p = parts.get(i);
         p.y += p.vy * dt;
         boolean far = away(p, cam, CUBE_RANGE + 2.0F);
         if (far || p.y > cam.y + 12.0 || p.y < cam.y - 12.0) {
            parts.set(i, cube(cam, far));
            continue;
         }
         float ox = (float)(p.x - cam.x), oy = (float)(p.y - cam.y) + (float)Math.sin(t * 0.8F + p.phase) * 0.25F, oz = (float)(p.z - cam.z);
         float ya = t * p.spin + p.phase, tilt = 0.4F + p.phase * 0.1F;
         float cyA = (float)Math.cos(ya), syA = (float)Math.sin(ya), ct = (float)Math.cos(tilt), st = (float)Math.sin(tilt);
         for (int k = 0; k < 8; k++) {
            float x = (k & 1) == 0 ? -p.size : p.size, y = (k & 2) == 0 ? -p.size : p.size, z = (k & 4) == 0 ? -p.size : p.size;
            float x1 = x * cyA - z * syA, z1 = x * syA + z * cyA;
            float y2 = y * ct - z1 * st, z2 = y * st + z1 * ct;
            cx[k] = ox + x1;
            cy[k] = oy + y2;
            cz[k] = oz + z2;
         }
         float pulse = 0.75F + 0.25F * (float)Math.sin(t * 2.0F + p.phase);
         int glow = argb(0.18F * pulse, p.color), core = argb(0.9F * pulse, p.color);
         for (int k = 0; k < 8; k++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
               if ((k & bit) != 0) continue;
               int o = k | bit;
               seg(vc, m, cx[k], cy[k], cz[k], cx[o], cy[o], cz[o], 0.09F, glow, glow);
               seg(vc, m, cx[k], cy[k], cz[k], cx[o], cy[o], cz[o], 0.03F, core, core);
            }
         }
      }
   }

   /** Tiny points of light drifting up through the dark, like dust in a data stream. */
   private static Pt mote(Vec3d cam, boolean anywhere) {
      Random r = RNG;
      Pt p = new Pt();
      p.x = cam.x + (r.nextFloat() * 2.0F - 1.0F) * CUBE_RANGE;
      p.z = cam.z + (r.nextFloat() * 2.0F - 1.0F) * CUBE_RANGE;
      p.y = anywhere ? cam.y - 4.0 + r.nextFloat() * 16.0F : cam.y - 6.0;
      p.vy = 0.25F + r.nextFloat() * 0.5F;
      p.size = 0.035F + r.nextFloat() * 0.035F;
      p.phase = r.nextFloat() * 6.2832F;
      p.color = r.nextInt(4) == 0 ? 0xE8FFFF : r.nextInt(5) == 0 ? 0x34FFD2 : 0x5FFAFF;
      return p;
   }

   private static void motes(VertexConsumer vc, Matrix4f m, Vec3d cam, float dt, float t, float amount) {
      fit(ripples, Math.round(40 * amount), () -> mote(cam, true));
      for (int i = 0; i < ripples.size(); i++) {
         Pt p = ripples.get(i);
         p.y += p.vy * dt;
         boolean far = away(p, cam, CUBE_RANGE + 2.0F);
         if (far || p.y > cam.y + 12.0 || p.y < cam.y - 12.0) {
            ripples.set(i, mote(cam, far));
            continue;
         }
         float ox = (float)(p.x - cam.x) + (float)Math.sin(t * 0.7F + p.phase) * 0.2F, oy = (float)(p.y - cam.y), oz = (float)(p.z - cam.z);
         float tw = 0.55F + 0.45F * (float)Math.sin(t * 3.0F + p.phase * 5.0F);
         float h = p.size;
         seg(vc, m, ox, oy - h * 2.5F, oz, ox, oy + h * 2.5F, oz, h * 5.0F, argb(0.13F * tw, p.color), argb(0.13F * tw, p.color));
         seg(vc, m, ox, oy - h, oz, ox, oy + h, oz, h * 1.6F, argb(tw, p.color), argb(tw, p.color));
      }
   }

   // ---------------------------------------------------------------- Firestorm: embers

   private static final float EMBER_RANGE = 16.0F;

   private static Pt ember(Vec3d cam, boolean anywhere) {
      Random r = RNG;
      Pt p = new Pt();
      p.x = cam.x + (r.nextFloat() * 2.0F - 1.0F) * EMBER_RANGE;
      p.z = cam.z + (r.nextFloat() * 2.0F - 1.0F) * EMBER_RANGE;
      boolean rise = r.nextFloat() < 0.3F;
      if (anywhere) p.y = cam.y - 6.0 + r.nextFloat() * 22.0F;
      else p.y = rise ? cam.y - 8.0 : cam.y + 10.0 + r.nextFloat() * 6.0F;
      p.phase = r.nextFloat() * 6.2832F;
      if (rise) {
         p.vx = 0.3F;
         p.vy = 1.5F + r.nextFloat() * 1.5F;
         p.size = 0.08F + r.nextFloat() * 0.06F;
         p.spin = 1.0F;
      } else {
         p.vx = 1.4F + r.nextFloat() * 0.8F;
         p.vz = (r.nextFloat() - 0.5F) * 0.4F;
         p.vy = -(5.0F + r.nextFloat() * 3.0F);
         p.size = 1.6F + r.nextFloat() * 2.0F;
      }
      p.color = r.nextInt(3) == 0 ? 0xFFB040 : 0xFFD878;
      return p;
   }

   private static void embers(VertexConsumer vc, Matrix4f m, Vec3d cam, float dt, float t, float amount) {
      fit(parts, Math.round(700 * amount), () -> ember(cam, true));
      for (int i = 0; i < parts.size(); i++) {
         Pt p = parts.get(i);
         float sway = (float)Math.sin(t * 2.0F + p.phase) * 0.3F;
         p.x += (p.vx + sway) * dt;
         p.y += p.vy * dt;
         p.z += (p.vz + sway * 0.5F) * dt;
         boolean far = away(p, cam, EMBER_RANGE + 2.0F);
         if (far || p.y < cam.y - 10.0 || p.y > cam.y + 18.0) {
            parts.set(i, ember(cam, far));
            continue;
         }
         float hx = (float)(p.x - cam.x), hy = (float)(p.y - cam.y), hz = (float)(p.z - cam.z);
         float sp = (float)Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
         float k = p.size / Math.max(0.01F, sp);
         float tx = hx - p.vx * k, ty = hy - p.vy * k, tz = hz - p.vz * k;
         // Fade out the ones that pass right by the camera, or they turn into huge blurry beams
         float near = clamp01(((float)Math.sqrt(hx * hx + hy * hy + hz * hz) - 2.5F) / 4.0F);
         if (near <= 0.0F) continue;
         float flick = (0.6F + 0.4F * (float)Math.sin(t * 9.0F + p.phase * 3.0F)) * near;
         seg(vc, m, tx, ty, tz, hx, hy, hz, 0.2F, argb(0.0F, 0xFF4A08), argb(0.34F * flick, 0xFF7A18));
         seg(vc, m, tx, ty, tz, hx, hy, hz, 0.045F, argb(0.0F, 0xFF5A10), argb(flick, p.color));
      }
   }

   // ---------------------------------------------------------------- Rainstorm: rain, ripples, lightning bolts

   private static final float RAIN_RANGE = 14.0F, WIND = 1.0F;

   private static double ground(MinecraftClient mc, double x, double z) {
      int bx = (int)Math.floor(x), bz = (int)Math.floor(z);
      int top = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
      boolean fluid = !mc.world.getFluidState(new BlockPos(bx, top - 1, bz)).isEmpty();
      return fluid ? top - 0.12 : top;
   }

   private static Pt drop(MinecraftClient mc, Vec3d cam, boolean anywhere) {
      Random r = RNG;
      Pt p = new Pt();
      p.x = cam.x + (r.nextFloat() * 2.0F - 1.0F) * RAIN_RANGE;
      p.z = cam.z + (r.nextFloat() * 2.0F - 1.0F) * RAIN_RANGE;
      p.ground = ground(mc, p.x, p.z);
      double topY = cam.y + 12.0 + r.nextFloat() * 4.0F;
      p.y = anywhere ? Math.max(p.ground, cam.y - 8.0) + r.nextFloat() * (topY - Math.max(p.ground, cam.y - 8.0)) : topY;
      // Under a roof that's higher than the rain: nothing falls here
      p.dead = p.ground >= p.y;
      p.vy = -(18.0F + r.nextFloat() * 4.0F);
      return p;
   }

   private static void rain(MinecraftClient mc, VertexConsumer vc, Matrix4f m, Vec3d cam, float dt, float amount) {
      fit(parts, Math.round(520 * amount), () -> drop(mc, cam, true));
      int dropCol = argb(0.62F, 0xCDE2EC), dropTop = argb(0.06F, 0xCDE2EC);
      for (int i = 0; i < parts.size(); i++) {
         Pt p = parts.get(i);
         boolean far = away(p, cam, RAIN_RANGE + 2.0F);
         if (p.dead || far) {
            parts.set(i, drop(mc, cam, far));
            continue;
         }
         p.y += p.vy * dt;
         p.x += WIND * dt;
         if (p.y <= p.ground || p.y < cam.y - 24.0) {
            if (p.y > cam.y - 24.0 && ripples.size() < 120 && Math.abs(p.x - cam.x) < 12.0 && Math.abs(p.z - cam.z) < 12.0) {
               Pt rp = new Pt();
               rp.x = p.x;
               rp.y = p.ground + 0.02;
               rp.z = p.z;
               ripples.add(rp);
            }
            parts.set(i, drop(mc, cam, false));
            continue;
         }
         float bx = (float)(p.x - cam.x), by = (float)(p.y - cam.y), bz = (float)(p.z - cam.z);
         float len = 0.9F;
         seg(vc, m, bx - WIND / -p.vy * len, by + len, bz, bx, by, bz, 0.018F, dropTop, dropCol);
      }
      for (int i = ripples.size() - 1; i >= 0; i--) {
         Pt rp = ripples.get(i);
         rp.age += dt;
         float k = rp.age / 0.7F;
         if (k >= 1.0F) {
            ripples.remove(i);
            continue;
         }
         float e = 1.0F - (1.0F - k) * (1.0F - k);
         ring(vc, m, (float)(rp.x - cam.x), (float)(rp.y - cam.y), (float)(rp.z - cam.z), 0.03F + 0.4F * e, 0.018F, argb(0.8F * (1.0F - k), 0xD8F2F8));
      }
      float f = flash();
      if (f > 0.05F) bolt(mc, vc, m, cam, f);
   }

   /** A flat ring lying on the ground. */
   private static void ring(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float w, int col) {
      int n = 16;
      for (int s = 0; s < n; s++) {
         float a0 = 2.0F * PI * s / n, a1 = 2.0F * PI * (s + 1) / n;
         float c0 = (float)Math.cos(a0), s0 = (float)Math.sin(a0), c1 = (float)Math.cos(a1), s1 = (float)Math.sin(a1);
         float ri = r - w, ro = r + w;
         quad(vc, m, x + c0 * ri, y, z + s0 * ri, x + c0 * ro, y, z + s0 * ro, x + c1 * ro, y, z + s1 * ro, x + c1 * ri, y, z + s1 * ri, col, col);
      }
   }

   /** A jagged bolt far off in a random direction while a flash lasts. */
   private static void bolt(MinecraftClient mc, VertexConsumer vc, Matrix4f m, Vec3d cam, float f) {
      int s = flashSlot;
      float ang = rnd(s, 3, 405) * 2.0F * PI, dist = 60.0F + rnd(s, 4, 405) * 30.0F;
      double wx = cam.x + Math.cos(ang) * dist, wz = cam.z + Math.sin(ang) * dist;
      double low = Math.max(mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int)Math.floor(wx), (int)Math.floor(wz)), cam.y - 20.0);
      double high = cam.y + 80.0;
      int steps = 10;
      float px = (float)(wx - cam.x), py = (float)(high - cam.y), pz = (float)(wz - cam.z);
      int core = argb(Math.min(1.0F, f * 1.2F), 0xF4FBFF), glow = argb(0.25F * f, 0xBFE8FF);
      for (int k = 1; k <= steps; k++) {
         float jx = k == steps ? 0.0F : (rnd(s, 10 + k, 405) - 0.5F) * 8.0F, jz = k == steps ? 0.0F : (rnd(s, 30 + k, 405) - 0.5F) * 8.0F;
         float nx = (float)(wx - cam.x) + jx, ny = (float)(high + (low - high) * k / steps - cam.y), nz = (float)(wz - cam.z) + jz;
         seg(vc, m, px, py, pz, nx, ny, nz, 2.5F, glow, glow);
         seg(vc, m, px, py, pz, nx, ny, nz, 0.6F, core, core);
         px = nx;
         py = ny;
         pz = nz;
      }
   }

   // ---------------------------------------------------------------- drawing

   /** A line from a to b as a flat strip turned toward the camera (positions are camera relative). */
   private static void seg(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float width, int ca, int cb) {
      float dx = bx - ax, dy = by - ay, dz = bz - az;
      float mx = (ax + bx) * 0.5F, my = (ay + by) * 0.5F, mz = (az + bz) * 0.5F;
      float sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
      float l = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (l < 1.0E-6F) return;
      float k = width * 0.5F / l;
      sx *= k;
      sy *= k;
      sz *= k;
      quad(vc, m, ax + sx, ay + sy, az + sz, ax - sx, ay - sy, az - sz, bx - sx, by - sy, bz - sz, bx + sx, by + sy, bz + sz, ca, cb);
   }

   /** Corners 0 and 1 get color ca, corners 2 and 3 get cb; both sides are emitted. */
   private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
      float x3, float y3, float z3, int ca, int cb) {
      vc.vertex(m, x0, y0, z0).color(ca);
      vc.vertex(m, x1, y1, z1).color(ca);
      vc.vertex(m, x2, y2, z2).color(cb);
      vc.vertex(m, x3, y3, z3).color(cb);
      vc.vertex(m, x3, y3, z3).color(cb);
      vc.vertex(m, x2, y2, z2).color(cb);
      vc.vertex(m, x1, y1, z1).color(ca);
      vc.vertex(m, x0, y0, z0).color(ca);
   }

   // ---------------------------------------------------------------- math

   private static int argb(float a, int rgb) {
      return c255(a * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   private static int c255(float v) {
      return v <= 0.0F ? 0 : v >= 255.0F ? 255 : (int)v;
   }

   private static int cr(int c) {
      return c >> 16 & 0xFF;
   }

   private static int cg(int c) {
      return c >> 8 & 0xFF;
   }

   private static int cb(int c) {
      return c & 0xFF;
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : v > 1.0F ? 1.0F : v;
   }

   private static float smooth(float a, float b, float v) {
      float t = clamp01((v - a) / (b - a));
      return t * t * (3.0F - 2.0F * t);
   }

   private static int hash(int x, int y, int s) {
      int h = x * 374761393 + y * 668265263 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      return h ^ h >>> 16;
   }

   private static float rnd(int x, int y, int s) {
      return (hash(x, y, s) & 0xFFFF) / 65535.0F;
   }

   private static float h3(int x, int y, int z, int s) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / 16777215.0F;
   }

   private static float vnoise(float x, float y, float z, int s) {
      int xi = (int)Math.floor(x), yi = (int)Math.floor(y), zi = (int)Math.floor(z);
      float xf = x - xi, yf = y - yi, zf = z - zi;
      float u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf), w = zf * zf * (3 - 2 * zf);
      float a = h3(xi, yi, zi, s) + (h3(xi + 1, yi, zi, s) - h3(xi, yi, zi, s)) * u;
      float b = h3(xi, yi + 1, zi, s) + (h3(xi + 1, yi + 1, zi, s) - h3(xi, yi + 1, zi, s)) * u;
      float c = h3(xi, yi, zi + 1, s) + (h3(xi + 1, yi, zi + 1, s) - h3(xi, yi, zi + 1, s)) * u;
      float d = h3(xi, yi + 1, zi + 1, s) + (h3(xi + 1, yi + 1, zi + 1, s) - h3(xi, yi + 1, zi + 1, s)) * u;
      float ab = a + (b - a) * v, cd = c + (d - c) * v;
      return ab + (cd - ab) * w;
   }

   private static float fbm(float x, float y, float z, int s) {
      return vnoise(x, y, z, s) * 0.5F + vnoise(x * 2, y * 2, z * 2, s + 1) * 0.3F + vnoise(x * 4, y * 4, z * 4, s + 2) * 0.2F;
   }
}
