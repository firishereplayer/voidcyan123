package com.voidcyan.client.module;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/**
 * Custom Sky: replaces the sky with a painted skybox (sunset, galaxy, aurora, ...). The box is drawn past the
 * farthest terrain without writing depth, so the world draws in front of it, and the fog takes the sky's horizon
 * color so far terrain fades into it. The art is painted on a worker thread when a sky is picked.
 */
public final class CustomSky {
   // New skies go at the end: the saved choice is an index
   public static final String[] SKIES = {
      "Sunset", "Galaxy", "Aurora", "Cotton Candy", "Deep Space", "Clear Day", "Blood Moon", "Theme", "Gas Giant", "Black Hole", "Twin Suns",
      "Shattered Moon", "Alien Dawn", "Eclipse"
   };
   private static final int[] HORIZON = {
      0xF6A06A, 0x0C0E26, 0x08162A, 0xFFD3E6, 0x07070F, 0xCFE6FA, 0x4A0A0A, 0, 0xC4DCF4, 0x05040C, 0xF2A85A, 0x16203E, 0x9FE8C8, 0x3A2630
   };
   public static boolean enabled = false;
   public static int sky = 0;
   public static boolean rotate = true;
   public static boolean fogMatch = true;
   /** Different skies for day and night (daySky / nightSky), crossfading at sunset and sunrise. */
   public static boolean dayNight = false;
   public static int daySky = 5;
   public static int nightSky = 6;
   /** Shooting stars streaking across the sky. */
   public static boolean meteors = false;
   public static int meteorAmount = 6;
   /** Meteor Shower look: color (see METEOR_COLORS), size and speed in percent, and whether the plain sky only gets them at night. */
   public static final String[] METEOR_COLORS = {"White", "Ice Blue", "Gold", "Emerald", "Pink", "Violet", "Rainbow"};
   private static final int[][] METEOR_RAMP = {{0x8FB8FF, 0xFFFFFF}, {0x2F6BFF, 0xC4F6FF}, {0xFF5A14, 0xFFF0A8}, {0x0FD86A, 0xDBFFEA}, {0xFF2E9E, 0xFFE2F4}, {0x8A3DFF, 0xEBDDFF}};
   public static int meteorColor = 0;
   public static int meteorSize = 100;
   public static int meteorSpeed = 100;
   public static boolean meteorNightOnly = true;

   private static final int FACE = 512;

   /** One painted sky box: the texture showing, and the one being painted in the background. */
   private static final class Slot {
      Identifier texId;
      int texSky = -1, texTheme;
      CompletableFuture<NativeImage> pending;
      int pendingSky = -1, pendingTheme;
      RenderLayer layer, fadeLayer;

      void free() {
         if (this.texId != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(this.texId);
         this.texId = null;
         this.texSky = -1;
         this.layer = null;
         this.fadeLayer = null;
      }
   }

   /** The sky (or the day sky), and the night sky while Day And Night is on. */
   private static final Slot MAIN = new Slot(), NIGHT = new Slot();
   private static RenderPipeline pipeline, fadePipeline;
   private static boolean layerFailed;
   private static final Identifier[] PREVIEW = new Identifier[SKIES.length];

   private CustomSky() {
   }

   public static boolean active() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return enabled && MAIN.texId != null && mc.world != null && mc.world.getDimension().hasSkyLight();
   }

   /** The sky shown in the main slot (the day sky while Day And Night is on). */
   private static int mainSky() {
      return MathHelper.clamp(dayNight ? daySky : sky, 0, SKIES.length - 1);
   }

   /** The chosen sky (both of them with Day And Night) is painted and showing. */
   public static boolean painted() {
      return MAIN.texSky == mainSky() && MAIN.texId != null && (!dayNight || NIGHT.texSky == MathHelper.clamp(nightSky, 0, SKIES.length - 1) && NIGHT.texId != null);
   }

   /**
    * How much of the night sky shows: 0 by day, 1 at night, fading in over sunset (time 12000-13800) and out over
    * sunrise (22200-24000).
    */
   public static float nightAmount() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!dayNight || mc.world == null) return 0.0F;
      return nightCurve(mc);
   }

   /** 0 by day, 1 at night, eased over sunset and sunrise. */
   private static float nightCurve(MinecraftClient mc) {
      float t = (float)(mc.world.getTimeOfDay() % 24000L) + mc.getRenderTickCounter().getTickProgress(false);
      float n;
      if (t < 12000.0F) n = 0.0F;
      else if (t < 13800.0F) n = (t - 12000.0F) / 1800.0F;
      else if (t < 22200.0F) n = 1.0F;
      else n = 1.0F - (t - 22200.0F) / 1800.0F;
      n = MathHelper.clamp(n, 0.0F, 1.0F);
      return n * n * (3.0F - 2.0F * n);
   }

   /** Fog / clear color while the custom sky shows, or null to keep vanilla's. */
   public static Vector4f fogColor(Camera camera, Vector4f vanilla) {
      if (!active() || !fogMatch || camera.getSubmersionType() != CameraSubmersionType.NONE) return null;
      int c = horizon(mainSky());
      float n = NIGHT.texId != null ? nightAmount() : 0.0F;
      if (n > 0.0F) c = mix(c, horizon(MathHelper.clamp(nightSky, 0, SKIES.length - 1)), n);
      return new Vector4f((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, vanilla.w);
   }

   private static int theme() {
      return VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
   }

   private static int horizon(int s) {
      return s == 7 ? mix(theme(), 0x000000, 0.45F) : HORIZON[s];
   }

   // ---- layer: position + texture + color, no fog, no depth write, no culling ----

   /** fade: the see-through version, drawn over the other sky while they crossfade. */
   private static RenderLayer layer(Identifier tex, boolean fade) {
      if (layerFailed) return null;
      try {
         if (pipeline == null) {
            pipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
               .withLocation(Identifier.of("voidcyan", "pipeline/custom_sky"))
               .withCull(false)
               .withDepthWrite(false)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .build();
            fadePipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
               .withLocation(Identifier.of("voidcyan", "pipeline/custom_sky_fade"))
               .withCull(false)
               .withDepthWrite(false)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT)
               .build();
         }
         return RenderLayerInvoker.voidcyan$of(fade ? "voidcyan_custom_sky_fade" : "voidcyan_custom_sky",
            RenderSetup.builder(fade ? fadePipeline : pipeline).texture("Sampler0", tex).build());
      } catch (Throwable t) {
         layerFailed = true;
         System.err.println("[VoidCyan] Custom sky layer unavailable: " + t);
         return null;
      }
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   /** Starts painting a slot's sky in the background, and swaps it in once it's ready. */
   private static void updateTexture(Slot slot, int want) {
      int th = theme();
      boolean current = slot.texSky == want && (want != 7 || slot.texTheme == th);
      if (!current && (slot.pending == null || slot.pendingSky != want || want == 7 && slot.pendingTheme != th)) {
         slot.pendingSky = want;
         slot.pendingTheme = th;
         slot.pending = CompletableFuture.supplyAsync(() -> paint(want, th));
      }
      if (slot.pending != null && slot.pending.isDone()) {
         NativeImage img = slot.pending.getNow(null);
         int painted = slot.pendingSky;
         slot.pending = null;
         if (img != null) {
            var tm = MinecraftClient.getInstance().getTextureManager();
            Identifier id = Identifier.of("voidcyan", "sky/" + painted + "_" + (System.nanoTime() & 0xFFFF));
            tm.registerTexture(id, new Smooth("voidcyan_sky", img));
            if (slot.texId != null) tm.destroyTexture(slot.texId);
            slot.texId = id;
            slot.texSky = painted;
            slot.texTheme = slot.pendingTheme;
            slot.layer = layer(id, false);
            slot.fadeLayer = layer(id, true);
         }
      }
   }

   // ---- render ----

   public static void render(WorldRenderContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled) {
         MAIN.free();
         NIGHT.free();
         meteorsAlone(ctx);
         return;
      }
      updateTexture(MAIN, mainSky());
      if (dayNight) updateTexture(NIGHT, MathHelper.clamp(nightSky, 0, SKIES.length - 1));
      else NIGHT.free();
      if (!active() || MAIN.layer == null) {
         // The custom sky isn't showing here (still painting, or a world with no sky): meteors still fly
         meteorsAlone(ctx);
         return;
      }
      if (ctx.consumers() == null || ctx.matrices() == null) return;
      Camera camera = mc.gameRenderer.getCamera();
      if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;

      // Past the farthest terrain (view distance reaches ~1.42x at the corners), inside the far plane.
      float h = Math.min(mc.gameRenderer.getViewDistanceBlocks() * 2.0F, mc.gameRenderer.getFarPlaneDistance() * 0.55F);
      MatrixStack matrices = ctx.matrices();
      matrices.push();
      if (rotate) {
         float t = (float)((System.currentTimeMillis() % 3_600_000L) / 1000.0);
         matrices.multiply(new Quaternionf().rotationY(t * 0.004F));
      }
      MatrixStack.Entry e = matrices.peek();
      // Day And Night: the day sky, the night sky faded in over it (only the night sky once it's fully night)
      float n = NIGHT.layer != null ? nightAmount() : 0.0F;
      if (n < 0.999F) drawBox(ctx.consumers().getBuffer(MAIN.layer), e, h, 0xFFFFFFFF);
      if (n >= 0.999F) drawBox(ctx.consumers().getBuffer(NIGHT.layer), e, h, 0xFFFFFFFF);
      else if (n > 0.001F && NIGHT.fadeLayer != null) drawBox(ctx.consumers().getBuffer(NIGHT.fadeLayer), e, h, (int)(n * 255.0F) << 24 | 0xFFFFFF);
      // Meteors only streak across the night sky when the sky changes between day and night
      if (meteors) drawMeteors(ctx, e, h * 0.97F, dayNight ? n : 1.0F);
      matrices.pop();
   }

   /** Meteor Shower over whatever sky is showing: vanilla, a resource pack's, the End or the Nether. */
   private static void meteorsAlone(WorldRenderContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!meteors || mc.world == null || ctx.consumers() == null || ctx.matrices() == null) return;
      Camera camera = mc.gameRenderer.getCamera();
      if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
      float alpha = 1.0F;
      if (mc.world.getDimension().hasSkyLight()) {
         float pt = mc.getRenderTickCounter().getTickProgress(false);
         if (meteorNightOnly) alpha = nightCurve(mc);
         // Clouds of rain hide them
         alpha *= 1.0F - mc.world.getRainGradient(pt);
      }
      if (alpha < 0.01F) return;
      float h = Math.min(mc.gameRenderer.getViewDistanceBlocks() * 2.0F, mc.gameRenderer.getFarPlaneDistance() * 0.55F) * 0.97F;
      MatrixStack matrices = ctx.matrices();
      matrices.push();
      drawMeteors(ctx, matrices.peek(), h, alpha);
      matrices.pop();
   }

   private static Identifier meteorTex;
   private static RenderLayer meteorLayer;

   /**
    * Shooting stars: each slot launches a meteor every few seconds from a random spot in the upper sky, streaking along
    * a great circle with a fading tail. Everything is worked out from the clock, so nothing is stored per meteor.
    */
   private static void drawMeteors(WorldRenderContext ctx, MatrixStack.Entry e, float h, float alpha) {
      if (alpha < 0.01F) return;
      if (meteorLayer == null) {
         NativeImage img = new NativeImage(2, 2, true);
         for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) img.setColorArgb(x, y, 0xFFFFFFFF);
         meteorTex = Identifier.of("voidcyan", "sky/meteor_white");
         MinecraftClient.getInstance().getTextureManager().registerTexture(meteorTex, new Smooth("voidcyan_meteor", img));
         meteorLayer = layer(meteorTex, true);
         if (meteorLayer == null) return;
      }
      VertexConsumer vc = ctx.consumers().getBuffer(meteorLayer);
      double t = (System.currentTimeMillis() % 100_000_000L) / 1000.0 * MathHelper.clamp(meteorSpeed, 25, 300) / 100.0;
      float size = MathHelper.clamp(meteorSize, 25, 300) / 100.0F;
      int col = MathHelper.clamp(meteorColor, 0, METEOR_COLORS.length - 1);
      int slots = MathHelper.clamp(meteorAmount, 1, 20) * 2;
      final int segs = 10;
      for (int k = 0; k < slots; k++) {
         float period = 3.0F + 4.0F * hash(k, 1, 101);
         double local = t + hash(k, 2, 101) * period;
         long cycle = (long)Math.floor(local / period);
         float u = (float)(local - cycle * period);
         int c = (int)(cycle & 0xFFFFF);
         float life = 0.7F + 0.8F * hash(k, c, 3);
         float age = u - (period - life) * hash(k, c, 4);
         if (age < 0.0F || age > life) continue;
         float prog = age / life;
         float env = alpha * Math.min(1.0F, prog * 6.0F) * Math.min(1.0F, (1.0F - prog) * 4.0F);
         // Start point in the upper sky and a direction along the sky, mostly downward
         double az = hash(k, c, 5) * Math.PI * 2.0, el = Math.toRadians(20.0 + 65.0 * hash(k, c, 6));
         float ax = (float)(Math.cos(el) * Math.sin(az)), ay = (float)Math.sin(el), az2 = (float)(-Math.cos(el) * Math.cos(az));
         float tx = ay * ax, ty = ay * ay - 1.0F, tz = ay * az2;
         float tl = (float)Math.sqrt(tx * tx + ty * ty + tz * tz);
         tx /= tl;
         ty /= tl;
         tz /= tl;
         float sx = ay * tz - az2 * ty, sy = az2 * tx - ax * tz, sz = ax * ty - ay * tx;
         float phi = (hash(k, c, 8) - 0.5F) * 1.4F, cp = (float)Math.cos(phi), sp = (float)Math.sin(phi);
         float bx = tx * cp + sx * sp, by = ty * cp + sy * sp, bz = tz * cp + sz * sp;
         // Normal of the great circle: the ribbon's width runs along it
         float nx = ay * bz - az2 * by, ny = az2 * bx - ax * bz, nz = ax * by - ay * bx;
         float arc = 0.5F + 0.5F * hash(k, c, 9);
         int tailCol, headCol;
         if (col < METEOR_RAMP.length) {
            tailCol = METEOR_RAMP[col][0];
            headCol = METEOR_RAMP[col][1];
         } else {
            // Rainbow: every meteor its own color
            tailCol = java.awt.Color.HSBtoRGB(hash(k, c, 11), 0.85F, 1.0F) & 0xFFFFFF;
            headCol = mix(tailCol, 0xFFFFFF, 0.7F);
         }
         float head = prog * arc, tail = Math.max(0.0F, head - (0.14F + 0.1F * hash(k, c, 10)) * size);
         float px0 = 0, py0 = 0, pz0 = 0, qx0 = 0, qy0 = 0, qz0 = 0;
         for (int j = 0; j <= segs; j++) {
            float f = j / (float)segs, th = tail + (head - tail) * f;
            float cs = (float)Math.cos(th), sn = (float)Math.sin(th);
            float w = 0.0055F * f * size;
            float x = ax * cs + bx * sn, y = ay * cs + by * sn, z = az2 * cs + bz * sn;
            float lx = (x - nx * w) * h, ly = (y - ny * w) * h, lz = (z - nz * w) * h;
            float rx = (x + nx * w) * h, ry = (y + ny * w) * h, rz = (z + nz * w) * h;
            int argb = (int)(env * (float)Math.pow(f, 1.6) * 255.0F) << 24 | mix(tailCol, headCol, f);
            if (j > 0) {
               vc.vertex(e, px0, py0, pz0).texture(0.5F, 0.5F).color(argb);
               vc.vertex(e, qx0, qy0, qz0).texture(0.5F, 0.5F).color(argb);
               vc.vertex(e, rx, ry, rz).texture(0.5F, 0.5F).color(argb);
               vc.vertex(e, lx, ly, lz).texture(0.5F, 0.5F).color(argb);
            }
            px0 = lx;
            py0 = ly;
            pz0 = lz;
            qx0 = rx;
            qy0 = ry;
            qz0 = rz;
         }
      }
   }

   private static void drawBox(VertexConsumer vc, MatrixStack.Entry e, float h, int argb) {
      // Half a texel in from each face edge so linear filtering doesn't bleed the neighbouring face in
      for (int f = 0; f < 6; f++) {
         float u0 = (f * FACE + 0.5F) / (FACE * 6.0F), u1 = ((f + 1) * FACE - 0.5F) / (FACE * 6.0F);
         float v0 = 0.5F / FACE, v1 = 1.0F - 0.5F / FACE;
         float[] a = dir(f, -1, -1), b = dir(f, 1, -1), c = dir(f, 1, 1), d = dir(f, -1, 1);
         vc.vertex(e, a[0] * h, a[1] * h, a[2] * h).texture(u0, v0).color(argb);
         vc.vertex(e, b[0] * h, b[1] * h, b[2] * h).texture(u1, v0).color(argb);
         vc.vertex(e, c[0] * h, c[1] * h, c[2] * h).texture(u1, v1).color(argb);
         vc.vertex(e, d[0] * h, d[1] * h, d[2] * h).texture(u0, v1).color(argb);
      }
   }

   /** Cube face direction for face f at (a, b) in -1..1 (a across, b down). Painting and drawing both use it. */
   private static float[] dir(int f, float a, float b) {
      return switch (f) {
         case 0 -> new float[]{1, -b, -a};
         case 1 -> new float[]{-1, -b, a};
         case 2 -> new float[]{a, 1, b};
         case 3 -> new float[]{a, -1, -b};
         case 4 -> new float[]{a, -b, 1};
         default -> new float[]{-a, -b, -1};
      };
   }

   // ---- painting ----

   private static NativeImage paint(int s, int th) {
      NativeImage img = new NativeImage(FACE * 6, FACE, true);
      for (int f = 0; f < 6; f++) {
         for (int j = 0; j < FACE; j++) {
            for (int i = 0; i < FACE; i++) {
               float[] d = dir(f, (i + 0.5F) / FACE * 2.0F - 1.0F, (j + 0.5F) / FACE * 2.0F - 1.0F);
               float len = (float)Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
               img.setColorArgb(f * FACE + i, j, 0xFF000000 | color(s, d[0] / len, d[1] / len, d[2] / len, th));
            }
         }
      }
      return img;
   }

   /** Width and height of one sky box face, in pixels. */
   public static int faceSize() {
      return FACE;
   }

   /** The theme color the Theme sky is painted with right now (read it on the render thread). */
   public static int themeColor() {
      return theme();
   }

   /**
    * The whole sky box as ARGB pixels: six faceSize() square faces side by side, the same as the real sky. Slow, so
    * the 360 preview calls it off the render thread.
    */
   public static int[] cubePixels(int s, int th) {
      int w = FACE * 6;
      int[] out = new int[w * FACE];
      for (int f = 0; f < 6; f++) {
         for (int j = 0; j < FACE; j++) {
            for (int i = 0; i < FACE; i++) {
               float[] d = dir(f, (i + 0.5F) / FACE * 2.0F - 1.0F, (j + 0.5F) / FACE * 2.0F - 1.0F);
               float len = (float)Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
               out[j * w + f * FACE + i] = 0xFF000000 | color(s, d[0] / len, d[1] / len, d[2] / len, th);
            }
         }
      }
      return out;
   }

   /** Small equirectangular preview for the wardrobe cards. */
   public static Identifier preview(int s) {
      if (PREVIEW[s] == null) {
         int w = 96, hgt = 48;
         NativeImage img = new NativeImage(w, hgt, true);
         int th = theme();
         for (int y = 0; y < hgt; y++) {
            for (int x = 0; x < w; x++) {
               double az = (x + 0.5) / w * Math.PI * 2 - Math.PI;
               double el = Math.toRadians(70.0 - (y + 0.5) / hgt * 80.0);
               float dx = (float)(Math.cos(el) * Math.sin(az)), dy = (float)Math.sin(el), dz = (float)(-Math.cos(el) * Math.cos(az));
               img.setColorArgb(x, y, 0xFF000000 | color(s, dx, dy, dz, th));
            }
         }
         PREVIEW[s] = Identifier.of("voidcyan", "sky/preview_" + s);
         MinecraftClient.getInstance().getTextureManager().registerTexture(PREVIEW[s], new Smooth("voidcyan_sky_preview", img));
      }
      return PREVIEW[s];
   }

   static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t) << 16
         | (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t) << 8
         | (int)((a & 255) + ((b & 255) - (a & 255)) * t);
   }

   private static int add(int a, int b, float k) {
      k = Math.max(0.0F, k);
      return Math.min(255, (a >> 16 & 255) + (int)((b >> 16 & 255) * k)) << 16 | Math.min(255, (a >> 8 & 255) + (int)((b >> 8 & 255) * k)) << 8
         | Math.min(255, (a & 255) + (int)((b & 255) * k));
   }

   private static float hash(int x, int y, int z) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 0xFFFFFF) / (float)0x1000000;
   }

   private static float noise(float x, float y, float z) {
      int ix = (int)Math.floor(x), iy = (int)Math.floor(y), iz = (int)Math.floor(z);
      float fx = x - ix, fy = y - iy, fz = z - iz;
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      fz = fz * fz * (3 - 2 * fz);
      float a = lerp(lerp(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx), lerp(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx), fy);
      float b = lerp(lerp(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx), lerp(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx), fy);
      return lerp(a, b, fz);
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private static float fbm(float x, float y, float z) {
      return noise(x, y, z) * 0.5F + noise(x * 2.03F, y * 2.03F, z * 2.03F) * 0.28F + noise(x * 4.1F, y * 4.1F, z * 4.1F) * 0.15F + noise(x * 8.2F, y * 8.2F, z * 8.2F) * 0.07F;
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3 - 2 * t);
   }

   /** Point stars; `density` is the chance per cell, brighter ones get a small glow. */
   private static float stars(float x, float y, float z, float density) {
      float k = 220.0F, s = 0.0F;
      // Each cell's star is a round dot on the sky; the 8 nearest cells are checked so dots near a cell edge aren't cut
      int bx = (int)Math.floor(x * k - 0.5F), by = (int)Math.floor(y * k - 0.5F), bz = (int)Math.floor(z * k - 0.5F);
      for (int i = 0; i < 8; i++) {
         int cx = bx + (i & 1), cy = by + (i >> 1 & 1), cz = bz + (i >> 2 & 1);
         if (hash(cx, cy, cz) >= density) continue;
         s = Math.max(s, (0.4F + 0.6F * hash(cz, cx, cy)) * dot(x, y, z, cx, cy, cz, k, 3.2F));
      }
      int gx = (int)Math.floor(x * 40), gy = (int)Math.floor(y * 40), gz = (int)Math.floor(z * 40);
      if (hash(gx, gy, gz) < density * 0.6F) s = Math.max(s, dot(x, y, z, gx, gy, gz, 40.0F, 100.0F) * 1.2F);
      return s;
   }

   /** Brightness of the star of cell (cx, cy, cz) (cells 1/k wide) seen in direction (x, y, z); sharp = how small it is. */
   private static float dot(float x, float y, float z, int cx, int cy, int cz, float k, float sharp) {
      float px = cx + 0.3F + 0.4F * hash(cx, cz, cy + 7), py = cy + 0.3F + 0.4F * hash(cy, cx + 3, cz), pz = cz + 0.3F + 0.4F * hash(cz + 5, cy, cx);
      float l = (float)Math.sqrt(px * px + py * py + pz * pz);
      if (l < 1.0E-3F) return 0.0F;
      float dx = x - px / l, dy = y - py / l, dz = z - pz / l;
      return (float)Math.exp(-(dx * dx + dy * dy + dz * dz) * k * k * sharp);
   }

   private static float sunGlow(float x, float y, float z, float sx, float sy, float sz, float disk, float tight, float wide) {
      float l = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      float d = (x * sx + y * sy + z * sz) / l;
      return (d > disk ? 1.0F : 0.0F) + (float)Math.exp((d - 1.0F) * tight) * 0.7F + (float)Math.exp((d - 1.0F) * wide) * 0.35F;
   }

   // ---- round bodies (planets, moons) ----

   /**
    * Where direction (x, y, z) lands around a body centered on direction c: {right, down, facing}. right and down are
    * measured across the sky from the body's center; facing is above 0 on the side of the sky the body is on.
    */
   private static float[] around(float x, float y, float z, float cx, float cy, float cz) {
      float l = (float)Math.sqrt(cx * cx + cy * cy + cz * cz);
      cx /= l;
      cy /= l;
      cz /= l;
      float ux = -cz, uz = cx, ul = (float)Math.sqrt(ux * ux + uz * uz);
      ux /= ul;
      uz /= ul;
      float vx = cy * uz, vy = cz * ux - cx * uz, vz = -cy * ux;
      return new float[]{x * ux + z * uz, x * vx + y * vy + z * vz, x * cx + y * cy + z * cz};
   }

   /** Sunlight on a sphere at (u, v) across its disk (v down), the light coming from (lx, ly, lz), lz toward you. */
   private static float lambert(float u, float v, float lx, float ly, float lz) {
      float n = (float)Math.sqrt(Math.max(0.0F, 1.0F - u * u - v * v));
      float l = (float)Math.sqrt(lx * lx + ly * ly + lz * lz);
      return Math.max(0.0F, (u * lx + v * ly + n * lz) / l);
   }

   /** A cratered moon at (u, v) across its disk, or -1 off it. */
   private static int moon(float u, float v, int light, int dark, float lx, float ly, float lz, int seed) {
      float rr = u * u + v * v;
      if (rr >= 1.0F) return -1;
      float n = (float)Math.sqrt(1.0F - rr);
      float s = fbm(u * 2.5F + seed, v * 2.5F, n * 2.5F + seed * 0.7F);
      float crater = smooth(0.6F, 0.68F, fbm(u * 6.0F + seed * 3, v * 6.0F, n * 6.0F));
      int base = mix(mix(dark, light, 0.35F + 0.65F * s), dark, crater * 0.45F);
      float lit = lambert(u, v, lx, ly, lz);
      return mix(mix(base, 0x080A12, 0.82F), base, smooth(0.0F, 0.45F, lit));
   }

   private static int color(int s, float x, float y, float z, int th) {
      float up = Math.max(0.0F, y);
      switch (s) {
         case 0 -> { // Sunset
            int c = up < 0.12F ? mix(0xFFB65A, 0xF26A7E, up / 0.12F) : up < 0.45F ? mix(0xF26A7E, 0x6E3C8E, (up - 0.12F) / 0.33F) : mix(0x6E3C8E, 0x1C1238, (up - 0.45F) / 0.55F);
            if (y < 0) c = mix(0xF6A06A, 0x3A1C30, Math.min(1.0F, -y * 4));
            float g = sunGlow(x, y, z, -1.0F, 0.06F, 0.15F, 0.9988F, 70.0F, 7.0F);
            c = add(c, 0xFFD08A, g);
            if (g >= 1.0F) c = 0xFFF4D6;
            if (y > 0.02F && y < 0.5F) {
               float n = fbm(x * 2.5F + 3, y * 9.0F, z * 2.5F);
               float cloud = smooth(0.52F, 0.72F, n) * smooth(0.02F, 0.08F, y) * (1.0F - smooth(0.3F, 0.5F, y));
               float lit = Math.max(0.0F, -x) * 0.7F + 0.3F;
               c = mix(c, mix(0x4A2448, 0xFFB088, lit), cloud * 0.85F);
            }
            return c;
         }
         case 1 -> { // Galaxy
            int c = mix(0x0C0E26, 0x03040F, up);
            float nx = 0.32F, ny = 0.55F, nz = 0.77F;
            float band = Math.abs(x * nx + y * ny + z * nz);
            float milky = (float)Math.exp(-(band * band) / 0.04F) * (0.4F + 0.8F * fbm(x * 5, y * 5, z * 5));
            int neb = mix(mix(0x5A3CB0, 0x2E62D0, fbm(x * 3 + 9, y * 3, z * 3)), 0xC0508A, smooth(0.55F, 0.8F, fbm(x * 4, y * 4 + 5, z * 4)));
            c = add(c, neb, milky * 0.9F);
            float dust = smooth(0.55F, 0.7F, fbm(x * 9 + 2, y * 9, z * 9)) * (float)Math.exp(-(band * band) / 0.01F);
            c = mix(c, 0x05040C, dust * 0.7F);
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.012F + milky * 0.03F));
            return c;
         }
         case 2 -> { // Aurora
            int c = mix(0x08162A, 0x02060F, up);
            c = add(c, 0xDDE8FF, stars(x, y, z, 0.01F));
            if (y > 0.05F) {
               double az = Math.atan2(x, -z);
               float center = 0.35F + 0.1F * (float)Math.sin(az * 3.0) + 0.05F * (float)Math.sin(az * 7.0 + 1.0);
               float curtain = smooth(-0.05F, 0.0F, y - center + 0.12F) * (float)Math.exp(-Math.max(0.0F, y - center) / 0.22F);
               float rays = 0.45F + 0.55F * (float)Math.pow(Math.abs(Math.sin(az * 38.0 + fbm(x * 3, 0, z * 3) * 9.0)), 2.0);
               float facing = smooth(-0.6F, 0.4F, -z);
               float k = curtain * rays * facing;
               int col = mix(0x3CFFB0, 0x9A5CFF, smooth(0.0F, 0.35F, y - center + 0.1F));
               c = add(c, col, k * 0.9F);
            }
            return c;
         }
         case 3 -> { // Cotton Candy
            int c = up < 0.3F ? mix(0xFFD3E6, 0xD4BCF4, up / 0.3F) : mix(0xD4BCF4, 0x9ED2FF, (up - 0.3F) / 0.7F);
            if (y > 0.01F) {
               float px = x / (y + 0.15F), pz = z / (y + 0.15F);
               float n = fbm(px * 0.8F, 1.7F, pz * 0.8F);
               float cloud = smooth(0.5F, 0.66F, n) * smooth(0.01F, 0.1F, y);
               c = mix(c, mix(0xF6C6DE, 0xFFF6FB, smooth(0.5F, 0.8F, n)), cloud);
            }
            return c;
         }
         case 4 -> { // Deep Space
            int c = 0x020208;
            float n1 = fbm(x * 2.2F, y * 2.2F, z * 2.2F), n2 = fbm(x * 3 + 7, y * 3, z * 3 + 2);
            c = add(c, 0x2A4AC0, smooth(0.5F, 0.85F, n1) * 0.7F);
            c = add(c, 0xB0304A, smooth(0.55F, 0.9F, n2) * 0.6F);
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.016F));
            // Ringed planet
            float px = 0.55F, py = 0.38F, pz = -0.74F;
            float pl = (float)Math.sqrt(px * px + py * py + pz * pz);
            px /= pl;
            py /= pl;
            pz /= pl;
            float dot = x * px + y * py + z * pz;
            // Tangent basis around the planet direction
            float ux = -pz, uz = px, ul = (float)Math.sqrt(ux * ux + uz * uz);
            ux /= ul;
            uz /= ul;
            float vx = py * uz, vy = pz * ux - px * uz, vz = -py * ux;
            float tu = x * ux + z * uz, tv = x * vx + y * vy + z * vz;
            float rp = 0.2F;
            float rr = (float)Math.sqrt(tu * tu + (tv / 0.32F + tu * 0.25F) * (tv / 0.32F + tu * 0.25F));
            boolean inPlanet = dot > 0 && tu * tu + tv * tv < rp * rp;
            boolean ring = dot > 0 && rr > 0.27F && rr < 0.42F && Math.abs((rr * 40) % 3 - 1.5F) > 0.3F;
            if (inPlanet && !(ring && tv > 0)) {
               float lat = tv / rp;
               int band = mix(0xD9A066, 0x8A5A3A, 0.5F + 0.5F * (float)Math.sin(lat * 9.0 + noise(tu * 20, 0, tv * 6) * 2.0));
               float shade = 0.35F + 0.65F * smooth(-0.15F, 0.2F, tu + 0.05F);
               c = mix(0x000000, band, shade);
            } else if (ring) {
               c = mix(c, 0xD8C8A8, 0.8F);
            }
            return c;
         }
         case 5 -> { // Clear Day
            int c = up < 0.25F ? mix(0xCFE6FA, 0x7FB8F2, up / 0.25F) : mix(0x7FB8F2, 0x2F78DA, (up - 0.25F) / 0.75F);
            if (y < 0) c = mix(0xCFE6FA, 0x8AA6C0, Math.min(1.0F, -y * 4));
            float g = sunGlow(x, y, z, 0.35F, 0.75F, -0.45F, 0.9992F, 120.0F, 10.0F);
            c = add(c, 0xFFF6DA, g * 0.8F);
            if (y > 0.02F) {
               float px = x / (y + 0.12F), pz = z / (y + 0.12F);
               float n = fbm(px * 0.7F, 3.1F, pz * 0.7F);
               float cloud = smooth(0.52F, 0.7F, n) * smooth(0.02F, 0.12F, y);
               c = mix(c, mix(0xB8C6D6, 0xFFFFFF, smooth(0.52F, 0.82F, n)), cloud);
            }
            return c;
         }
         case 6 -> { // Blood Moon
            int c = mix(0x4A0A0A, 0x100204, Math.min(1.0F, up * 1.4F));
            if (y > 0.0F) c = mix(c, 0x220406, smooth(0.5F, 0.75F, fbm(x / (y + 0.2F), 4.2F, z / (y + 0.2F))) * 0.7F);
            c = add(c, 0xFF8080, stars(x, y, z, 0.004F) * 0.5F);
            float g = sunGlow(x, y, z, -0.4F, 0.45F, -0.8F, 0.993F, 40.0F, 5.0F);
            c = add(c, 0xC02018, Math.min(1.0F, g) * 0.8F);
            if (g >= 1.0F) c = mix(0xD8402A, 0x6A1008, smooth(0.45F, 0.75F, fbm(x * 30, y * 30, z * 30)));
            return c;
         }
         case 8 -> { // Gas Giant: a banded giant planet hiding the sun, its storm clouds swirling around it, moons
            int c = up < 0.3F ? mix(0xC4DCF4, 0x6FA6E8, up / 0.3F) : mix(0x6FA6E8, 0x2F6CCC, (up - 0.3F) / 0.7F);
            if (y < 0) c = mix(0xC4DCF4, 0x9DB4CC, Math.min(1.0F, -y * 4));
            float lx = -0.62F, ly = -0.55F, lz = -0.5F;
            float[] p = around(x, y, z, 0.05F, 0.55F, -0.83F);
            float pr = 0.56F, u = p[0] / pr, v = p[1] / pr, rr = (float)Math.sqrt(u * u + v * v);
            if (p[2] > 0.0F) {
               // The sun is just behind the planet's upper left edge
               float toward = Math.max(0.0F, (u * -0.75F + v * -0.66F) / Math.max(rr, 1.0E-4F));
               float ex = u * 0.97F + v * 0.24F, ey = (v * 0.97F - u * 0.24F) / 0.42F;
               float re = (float)Math.sqrt(ex * ex + ey * ey), arms = 0.0F, swirl = 0.0F;
               if (re > 1.0F) {
                  float sa = (float)Math.atan2(ey, ex);
                  arms = 0.5F + 0.5F * (float)Math.sin(2.0F * sa - 3.6F * (float)Math.log(re) + 2.0F * fbm(u * 1.3F, v * 1.3F, 3.0F));
                  swirl = (float)Math.pow(arms, 1.6) * smooth(1.0F, 1.25F, re) * (1.0F - smooth(2.4F, 4.2F, re))
                     * (0.6F + 0.7F * fbm(ex * 2.5F + re * 2.0F, ey * 0.8F, 1.3F));
               }
               if (rr >= 1.0F) {
                  c = mix(c, mix(0xE2B4C8, 0xFFFFFF, arms * arms), Math.min(0.85F, swirl));
                  float halo = (float)Math.exp(-(rr - 1.0F) * 7.0F) * (0.25F + 0.75F * toward) + (float)Math.exp(-(rr - 1.0F) * 45.0F) * toward;
                  c = add(c, 0xFFFFFF, halo * 0.85F);
               } else {
                  float n = (float)Math.sqrt(1.0F - rr * rr);
                  // Bands at a slight tilt, twisted by storms
                  float lat = v * 0.96F + u * 0.28F;
                  float turb = fbm(u * 3.0F + n, lat * 7.0F, n * 2.0F);
                  float bands = 0.5F + 0.5F * (float)Math.sin(lat * 10.0F + turb * 4.0F);
                  int surf = mix(mix(0x8A6A8E, 0xE8A0A0, bands), 0xF4DCD8, smooth(0.6F, 0.8F, fbm(u * 5.0F, lat * 14.0F, 2.0F)));
                  float lit = lambert(u, v, lx, ly, lz);
                  // The night side looks blue-grey through the daytime air
                  int pc = mix(mix(0x485A7A, surf, 0.32F), surf, Math.min(1.0F, lit * 1.6F + 0.08F));
                  pc = mix(pc, c, 0.15F + 0.3F * (1.0F - n) * (1.0F - n));
                  pc = add(pc, 0xFFFFFF, smooth(0.88F, 1.0F, rr) * toward * 1.6F);
                  // Clouds drift across its face
                  float cl = smooth(0.58F, 0.78F, fbm(u * 2.2F + 4.0F, v * 3.5F, 6.0F));
                  pc = mix(pc, 0xF2F2F6, cl * 0.55F * (0.4F + 0.6F * Math.min(1.0F, lit * 2.0F + 0.3F)));
                  c = pc;
                  // The near half of the swirl passes in front of it
                  if (ey > 0.0F) c = mix(c, 0xF2E2EA, Math.min(0.6F, swirl));
               }
               // A small molten moon on its sunlit edge
               float cu = (u + 0.62F) / 0.06F, cv = (v + 0.79F) / 0.06F;
               int lava = moon(cu, cv, 0x5A2A20, 0x1A0A08, lx, ly, 0.6F, 7);
               if (lava >= 0) {
                  float crack = Math.abs(fbm(cu * 2.0F + 9.0F, cv * 2.0F, 1.0F) - 0.5F);
                  c = mix(lava, 0xFF8A2A, smooth(0.06F, 0.0F, crack));
               }
            }
            // Two moons near the horizon
            float[] m1 = around(x, y, z, 0.44F, 0.07F, -0.9F), m2 = around(x, y, z, -0.42F, 0.08F, -0.9F);
            int mc = m1[2] > 0 ? moon(m1[0] / 0.042F, m1[1] / 0.042F, 0xE2E6EE, 0x7A8090, lx, ly, 0.7F, 3) : -1;
            if (mc >= 0) c = mix(mc, c, 0.15F);
            mc = m2[2] > 0 ? moon(m2[0] / 0.036F, m2[1] / 0.036F, 0x9CC0E6, 0x3A5A82, 0.8F, ly, 0.6F, 5) : -1;
            if (mc >= 0) c = mix(mc, c, 0.2F);
            // Long thin clouds
            if (y > 0.01F) {
               float px = x / (y + 0.1F), pz = z / (y + 0.1F);
               float n = fbm(px * 0.3F, 5.3F, pz * 1.1F);
               float cloud = smooth(0.55F, 0.76F, n) * smooth(0.01F, 0.1F, y) * (1.0F - smooth(0.45F, 0.85F, y));
               c = mix(c, 0xFFFFFF, cloud * 0.8F);
            }
            return c;
         }
         case 9 -> { // Black Hole: a glowing disk bent around a black hole, the far side lensed over the top
            int c = 0x03030A;
            c = add(c, 0x3A2A80, smooth(0.5F, 0.85F, fbm(x * 2, y * 2, z * 2)) * 0.5F);
            c = add(c, 0x80306A, smooth(0.6F, 0.9F, fbm(x * 3 + 5, y * 3, z * 3)) * 0.35F);
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.014F));
            float[] p = around(x, y, z, -0.35F, 0.32F, -0.88F);
            if (p[2] > 0.0F) {
               float hr = 0.12F, u = p[0] / hr, v = p[1] / hr, rr = (float)Math.sqrt(u * u + v * v);
               float ex = u * 0.98F + v * 0.2F, ey = (v * 0.98F - u * 0.2F) / 0.16F;
               float re = (float)Math.sqrt(ex * ex + ey * ey);
               float disk = smooth(1.5F, 1.9F, re) * (1.0F - smooth(4.0F, 7.5F, re)) * (0.55F + 0.7F * fbm(re * 4.0F, (float)Math.atan2(ey, ex) * 0.6F, 0.5F));
               // Spinning: the side coming toward you is brighter
               float doppler = MathHelper.clamp(1.0F - 0.65F * ex / Math.max(re, 1.0E-4F), 0.3F, 1.7F);
               int hot = mix(0xFFF4DE, 0xFF7A28, smooth(1.8F, 6.0F, re));
               // The far side of the disk, bent up over and under the hole, and the thin photon ring
               float lensed = (float)Math.exp(-Math.pow((rr - 1.38F) / 0.2F, 2.0)) * (0.6F + 0.5F * fbm(rr * 6.0F, (float)Math.atan2(v, u), 2.0F));
               float ring = (float)Math.exp(-Math.pow((rr - 1.03F) / 0.035F, 2.0));
               c = add(c, 0xFFB060, lensed * 0.9F * MathHelper.clamp(1.0F - 0.4F * u / Math.max(rr, 1.0E-4F), 0.4F, 1.5F));
               c = add(c, 0xFFF0D8, ring * 1.3F);
               if (rr < 1.0F) c = 0x000000;
               // Near half crosses in front of the hole, far half only beside it
               if (ey > 0.0F || rr >= 1.0F) c = add(c, hot, disk * doppler);
               c = add(c, 0xFF9A50, (float)Math.exp(-(rr - 1.0F) * 1.2F) * 0.12F * smooth(1.0F, 1.2F, rr));
            }
            return c;
         }
         case 10 -> { // Twin Suns: dusk on a ringed planet, two suns setting, the rings arching across the sky
            int c = up < 0.15F ? mix(0xF2A85A, 0xD98A6A, up / 0.15F) : up < 0.5F ? mix(0xD98A6A, 0x5A6FA0, (up - 0.15F) / 0.35F)
               : mix(0x5A6FA0, 0x1E2A5A, (up - 0.5F) / 0.5F);
            if (y < 0) c = mix(0xF2A85A, 0x5A3A2A, Math.min(1.0F, -y * 4));
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.01F) * smooth(0.45F, 0.85F, up) * 0.7F);
            float g1 = sunGlow(x, y, z, -0.85F, 0.1F, -0.5F, 0.9993F, 90.0F, 6.0F);
            c = add(c, 0xFFC070, g1 * 0.9F);
            if (g1 >= 1.0F) c = 0xFFF0C8;
            float g2 = sunGlow(x, y, z, -0.68F, 0.22F, -0.7F, 0.99978F, 220.0F, 14.0F);
            c = add(c, 0xCFE0FF, g2 * 0.8F);
            if (g2 >= 1.0F) c = 0xF4F8FF;
            // The rings: a wide band across the sky, striped along its length with a dark gap
            float d = x * 0.25F + y * 0.42F + z * 0.87F - 0.12F, w = 0.1F;
            if (Math.abs(d) < w && y > -0.05F) {
               float t = (d + w) / (2.0F * w);
               float stripes = 0.6F + 0.4F * (float)Math.sin(t * 30.0F + noise(t * 12.0F, 0.0F, 0.0F) * 4.0F);
               float gap = 1.0F - 0.9F * (float)Math.exp(-Math.pow((t - 0.63F) / 0.025F, 2.0));
               float edge = smooth(0.0F, 0.08F, t) * smooth(1.0F, 0.9F, t);
               // The planet's shadow falls across part of them
               double az = Math.atan2(x, -z);
               float shade = 1.0F - 0.75F * smooth(0.5F, 0.7F, (float)Math.cos(az - 1.9));
               float k = stripes * gap * edge * smooth(-0.05F, 0.1F, y) * 0.8F;
               c = mix(c, mix(mix(0xE8D2B0, 0xA88A68, 1.0F - stripes), 0x2A2030, 1.0F - shade), k);
            }
            if (y > 0.01F) {
               float px = x / (y + 0.1F), pz = z / (y + 0.1F);
               float cloud = smooth(0.58F, 0.78F, fbm(px * 0.5F, 2.2F, pz * 1.4F)) * smooth(0.01F, 0.08F, y) * (1.0F - smooth(0.25F, 0.5F, y));
               float lit = Math.max(0.0F, -x) * 0.7F + 0.3F;
               c = mix(c, mix(0x6A4050, 0xFFC090, lit), cloud * 0.7F);
            }
            return c;
         }
         case 11 -> { // Shattered Moon: a broken moon trailing a belt of glittering debris
            int c = mix(0x16203E, 0x05070F, Math.min(1.0F, up * 1.3F));
            if (y < 0) c = mix(0x16203E, 0x0A0E18, Math.min(1.0F, -y * 4));
            c = add(c, 0xDDE6FF, stars(x, y, z, 0.012F));
            float[] p = around(x, y, z, 0.3F, 0.55F, -0.78F);
            if (p[2] > 0.0F) {
               float mr = 0.17F, u = p[0] / mr, v = p[1] / mr;
               // The debris belt, along a tilted line through the moon
               float off = v - u * 0.35F;
               float belt = (float)Math.exp(-off * off / 0.05F) * (1.0F - smooth(3.0F, 8.0F, Math.abs(u)));
               c = add(c, 0x8A98C8, belt * 0.25F * (0.5F + fbm(u * 2.0F, off * 4.0F, 1.0F)));
               int bx = (int)Math.floor(u * 22.0F), by = (int)Math.floor(off * 22.0F);
               if (hash(bx, by, 11) < belt * 0.18F) c = add(c, 0xE8ECFF, 0.4F + 0.6F * hash(by, bx, 3));
               // The moon, split in two with a glowing crack
               float split = u + v * 0.35F - 0.3F;
               float su = split > 0.0F ? u - 0.16F : u, sv = split > 0.0F ? v + 0.07F : v;
               int body = Math.abs(split) < 0.07F ? -1 : moon(su, sv, 0xD6D2CC, 0x6A6660, -0.7F, -0.4F, 0.6F, 2);
               if (body >= 0) {
                  float crack = Math.abs(fbm(su * 2.5F + 4.0F, sv * 2.5F, 2.0F) - 0.5F);
                  c = mix(body, 0xFF7A30, smooth(0.035F, 0.0F, crack) * 0.9F);
                  if (Math.abs(split) < 0.13F) c = add(c, 0xFF6020, smooth(0.13F, 0.07F, Math.abs(split)) * 0.6F);
               }
               // Chunks drifting away along the belt
               for (int i = 0; i < 9; i++) {
                  float fu = (i < 4 ? -1.6F - i * 0.85F : 1.6F + (i - 4) * 0.75F) + (hash(i, 1, 9) - 0.5F) * 0.4F;
                  float fv = fu * 0.35F + (hash(i, 2, 9) - 0.5F) * 0.5F;
                  float fr = 0.06F + 0.16F * hash(i, 3, 9);
                  float du = (u - fu) / fr, dv = (v - fv) / fr;
                  float wob = 0.8F + 0.35F * noise(du * 1.5F + i * 7, dv * 1.5F, 1.0F);
                  int ch = moon(du / wob, dv / wob, 0xC8C4BE, 0x5A5650, -0.7F, -0.4F, 0.6F, 20 + i);
                  if (ch >= 0) c = ch;
               }
            }
            return c;
         }
         case 12 -> { // Alien Dawn: a green sky with a giant cratered moon rising and two small ones
            int c = up < 0.2F ? mix(0x9FE8C8, 0x4FB8B0, up / 0.2F) : mix(0x4FB8B0, 0x1E4A70, (up - 0.2F) / 0.8F);
            if (y < 0) c = mix(0x9FE8C8, 0x3A6A5A, Math.min(1.0F, -y * 4));
            float g = sunGlow(x, y, z, 0.72F, 0.32F, -0.6F, 0.9994F, 110.0F, 8.0F);
            c = add(c, 0xF0FFE0, g * 0.7F);
            if (g >= 1.0F) c = 0xFAFFF0;
            float[] p = around(x, y, z, 0.0F, -0.08F, -1.0F);
            int big = p[2] > 0 ? moon(p[0] / 0.5F, p[1] / 0.5F, 0xD8C8E8, 0x6A5A80, 0.75F, -0.45F, 0.5F, 4) : -1;
            // Seen through the thick air near the horizon
            if (big >= 0) c = mix(big, c, 0.15F + 0.85F * smooth(0.25F, -0.03F, y));
            float[] m1 = around(x, y, z, -0.52F, 0.45F, -0.72F), m2 = around(x, y, z, 0.55F, 0.62F, -0.55F);
            int mc = m1[2] > 0 ? moon(m1[0] / 0.032F, m1[1] / 0.032F, 0xF0E0C0, 0x806848, 0.8F, -0.3F, 0.5F, 8) : -1;
            if (mc >= 0) c = mix(mc, c, 0.2F);
            mc = m2[2] > 0 ? moon(m2[0] / 0.022F, m2[1] / 0.022F, 0xC8F0FF, 0x507080, 0.8F, -0.3F, 0.5F, 9) : -1;
            if (mc >= 0) c = mix(mc, c, 0.2F);
            if (y > 0.01F) {
               float px = x / (y + 0.1F), pz = z / (y + 0.1F);
               float cloud = smooth(0.56F, 0.76F, fbm(px * 0.35F, 7.7F, pz * 1.2F)) * smooth(0.01F, 0.1F, y) * (1.0F - smooth(0.4F, 0.8F, y));
               c = mix(c, 0xFFD6E8, cloud * 0.7F);
            }
            return c;
         }
         case 13 -> { // Eclipse: the moon right over the sun, its corona around it, sunset all around the horizon
            int c = mix(0x1A2240, 0x05060E, smooth(0.0F, 0.6F, up));
            c = add(c, 0xF08048, (float)Math.exp(-Math.max(0.0F, y) * 7.0F) * 0.9F);
            if (y < 0) c = mix(c, 0x140C10, Math.min(1.0F, -y * 3));
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.007F) * smooth(0.15F, 0.5F, up));
            float[] p = around(x, y, z, 0.2F, 0.62F, -0.76F);
            if (p[2] > 0.0F) {
               float er = 0.1F, u = p[0] / er, v = p[1] / er, rr = (float)Math.sqrt(u * u + v * v);
               float a = (float)Math.atan2(v, u);
               if (rr >= 1.0F) {
                  float streamers = 0.45F + 0.9F * (float)Math.pow(fbm((float)Math.cos(a) * 3.0F + 1.0F, (float)Math.sin(a) * 3.0F, rr * 0.4F), 2.0);
                  c = add(c, 0xEEF0FF, (float)Math.exp(-(rr - 1.0F) * 2.6F) * streamers * 0.8F + (float)Math.exp(-(rr - 1.0F) * 22.0F) * 0.9F);
                  // Little red flames at the edge
                  float prom = smooth(0.62F, 0.75F, fbm((float)Math.cos(a) * 9.0F, (float)Math.sin(a) * 9.0F, 4.0F)) * (1.0F - smooth(1.0F, 1.09F, rr));
                  c = add(c, 0xFF4060, prom);
               } else {
                  c = mix(0x020203, 0x10141E, (1.0F - rr) * 0.4F);
               }
               // The last bead of sunlight: the diamond ring
               float bu = u - 0.66F, bv = v + 0.76F;
               float bead = (float)Math.exp(-(bu * bu + bv * bv) * 18.0F);
               float spikes = (float)Math.exp(-Math.abs(bu) * 30.0F) * (float)Math.exp(-Math.abs(bv) * 2.0F)
                  + (float)Math.exp(-Math.abs(bv) * 30.0F) * (float)Math.exp(-Math.abs(bu) * 2.0F);
               c = add(c, 0xFFFFFF, bead * 2.0F + spikes * 0.35F);
            }
            return c;
         }
         default -> { // Theme
            int c = up < 0.4F ? mix(mix(th, 0x000000, 0.35F), mix(th, 0x000000, 0.75F), up / 0.4F) : mix(mix(th, 0x000000, 0.75F), 0x04040A, (up - 0.4F) / 0.6F);
            c = add(c, 0xFFFFFF, stars(x, y, z, 0.008F) * smooth(0.1F, 0.4F, up));
            float band = Math.abs(y - 0.25F - 0.08F * (float)Math.sin(Math.atan2(x, z) * 2.0));
            c = add(c, th, (float)Math.exp(-(band * band) / 0.004F) * 0.35F * fbm(x * 4, y * 4, z * 4));
            return c;
         }
      }
   }

   // ---- config ----

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("customSky", "false"));
      rotate = Boolean.parseBoolean(p.getProperty("customSkyRotate", "true"));
      fogMatch = Boolean.parseBoolean(p.getProperty("customSkyFog", "true"));
      dayNight = Boolean.parseBoolean(p.getProperty("customSkyDayNight", "false"));
      meteors = Boolean.parseBoolean(p.getProperty("customSkyMeteors", "false"));
      meteorNightOnly = Boolean.parseBoolean(p.getProperty("meteorNightOnly", "true"));
      try {
         meteorAmount = MathHelper.clamp(Integer.parseInt(p.getProperty("customSkyMeteorAmount", "6")), 1, 20);
         meteorColor = MathHelper.clamp(Integer.parseInt(p.getProperty("meteorColor", "0")), 0, METEOR_COLORS.length - 1);
         meteorSize = MathHelper.clamp(Integer.parseInt(p.getProperty("meteorSize", "100")), 25, 300);
         meteorSpeed = MathHelper.clamp(Integer.parseInt(p.getProperty("meteorSpeed", "100")), 25, 300);
         sky = MathHelper.clamp(Integer.parseInt(p.getProperty("customSkyType", "0")), 0, SKIES.length - 1);
         daySky = MathHelper.clamp(Integer.parseInt(p.getProperty("customSkyDay", "5")), 0, SKIES.length - 1);
         nightSky = MathHelper.clamp(Integer.parseInt(p.getProperty("customSkyNight", "6")), 0, SKIES.length - 1);
      } catch (Exception ignored) {
      }
   }

   public static void save(Properties p) {
      p.setProperty("customSky", String.valueOf(enabled));
      p.setProperty("customSkyRotate", String.valueOf(rotate));
      p.setProperty("customSkyFog", String.valueOf(fogMatch));
      p.setProperty("customSkyType", String.valueOf(sky));
      p.setProperty("customSkyDayNight", String.valueOf(dayNight));
      p.setProperty("customSkyDay", String.valueOf(daySky));
      p.setProperty("customSkyNight", String.valueOf(nightSky));
      p.setProperty("customSkyMeteors", String.valueOf(meteors));
      p.setProperty("customSkyMeteorAmount", String.valueOf(meteorAmount));
      p.setProperty("meteorColor", String.valueOf(meteorColor));
      p.setProperty("meteorSize", String.valueOf(meteorSize));
      p.setProperty("meteorSpeed", String.valueOf(meteorSpeed));
      p.setProperty("meteorNightOnly", String.valueOf(meteorNightOnly));
   }
}
