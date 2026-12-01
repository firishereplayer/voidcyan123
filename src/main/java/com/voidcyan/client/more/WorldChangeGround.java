package com.voidcyan.client.more;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.DirtPathBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;

/**
 * The ground of the newer World Change themes near the player, drawn over the top faces of the blocks in a smooth high
 * resolution picture that is not tied to the block grid: flowing lava for Firestorm, a fine glowing circuit board for
 * Cyber and puddles catching the storm light for Rainstorm. It fades out with distance into the repainted blocks.
 */
final class WorldChangeGround {
   private WorldChangeGround() {
   }

   private static final int RADIUS = 40, FADE = 14, SPAN = 24;
   private static RenderPipeline pipeline;
   private static boolean failed;
   private static Identifier texId;
   private static RenderLayer layer;
   private static int texTheme = -1, jobTheme = -1;
   private static CompletableFuture<NativeImage> job;

   // The top faces around the player: x, z, height in sixteenths, light 0..255
   private static int[] surf = new int[0];
   private static int surfN, surfTheme = -1;
   private static long surfAt, surfKey = Long.MIN_VALUE;

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
      }
   }

   private static boolean mine(int th) {
      return th == WorldChange.CYBER || th == WorldChange.FIRESTORM || th == WorldChange.RAINSTORM;
   }

   /** Blocks the picture repeats over. */
   private static int tile(int th) {
      return th == WorldChange.FIRESTORM ? 16 : 8;
   }

   static void clear() {
      if (texId != null) {
         MinecraftClient.getInstance().getTextureManager().destroyTexture(texId);
         texId = null;
         layer = null;
         texTheme = -1;
      }
      surfN = 0;
      surfTheme = -1;
      surfKey = Long.MIN_VALUE;
      WorldChangeReflect.clear();
   }

   private static RenderLayer layer(Identifier tex) {
      if (pipeline == null) {
         pipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
            .withLocation(Identifier.of("voidcyan", "pipeline/world_change_ground"))
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build();
      }
      return RenderLayerInvoker.voidcyan$of("voidcyan_world_change_ground", RenderSetup.builder(pipeline).texture("Sampler0", tex).build());
   }

   private static void update(int th) {
      if (texTheme != th && (job == null || jobTheme != th)) {
         if (job != null) job.thenAccept(NativeImage::close);
         jobTheme = th;
         job = CompletableFuture.supplyAsync(() -> paint(th));
      }
      if (job != null && job.isDone()) {
         CompletableFuture<NativeImage> j = job;
         job = null;
         NativeImage img = j.join();
         var tm = MinecraftClient.getInstance().getTextureManager();
         Identifier id = Identifier.of("voidcyan", "world_change/ground_" + jobTheme + "_" + (System.nanoTime() & 0xFFFF));
         tm.registerTexture(id, new Smooth("voidcyan_world_change_ground", img));
         if (texId != null) tm.destroyTexture(texId);
         texId = id;
         texTheme = jobTheme;
         layer = layer(id);
      }
   }

   static void render(WorldRenderContext ctx, MinecraftClient mc, int th, float dim) {
      if (failed) return;
      if (!mine(th) || mc.world == null || mc.player == null) {
         if (texId != null || surfN > 0) clear();
         return;
      }
      try {
         update(th);
         if (layer == null || texTheme != th || ctx.consumers() == null || ctx.matrices() == null) return;
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         BlockPos at = mc.player.getBlockPos();
         long key = at.asLong(), now = MoreModules.now();
         if (key != surfKey || th != surfTheme || now - surfAt > 600L) {
            scan(mc.world, at, th);
            surfKey = key;
            surfTheme = th;
            surfAt = now;
         }
         draw(ctx, cam, th, dim, (now % 3_600_000L) / 1000.0F);
         if (th == WorldChange.RAINSTORM) WorldChangeReflect.render(ctx, mc, cam, dim, (now % 3_600_000L) / 1000.0F);
      } catch (Throwable t) {
         failed = true;
         System.err.println("[voidcyan] World Change ground stopped: " + t);
      }
   }

   /** Finds the open top faces around the player: the highest solid block of each column, near the player's height. */
   private static void scan(ClientWorld w, BlockPos at, int th) {
      int need = (2 * RADIUS + 1) * (2 * RADIUS + 1) * 4;
      if (surf.length < need) surf = new int[need];
      int n = 0;
      BlockPos.Mutable p = new BlockPos.Mutable(), up = new BlockPos.Mutable();
      int cx = at.getX(), cy = at.getY(), cz = at.getZ();
      float ambient = 1.0F - w.getAmbientDarkness() / 11.0F;
      for (int dz = -RADIUS; dz <= RADIUS; dz++) {
         for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            if (dx * dx + dz * dz > RADIUS * RADIUS) continue;
            int x = cx + dx, z = cz + dz;
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (top > cy + 3) {
               // Something overhead (a roof, a cave ceiling): rain can't reach, lava and circuits still cover the floor
               if (th == WorldChange.RAINSTORM) continue;
               top = floorUnder(w, p, up, x, z, cy + 3, cy - 12);
               if (top == Integer.MIN_VALUE) continue;
            }
            if (top < cy - SPAN) continue;
            p.set(x, top, z);
            BlockState s = w.getBlockState(p);
            if (!s.getFluidState().isEmpty()) continue;
            int h16;
            if (s.getBlock() instanceof DirtPathBlock || s.getBlock() instanceof FarmlandBlock) h16 = 15;
            else if (s.isSideSolidFullSquare(w, p, Direction.UP)) h16 = 16;
            else continue;
            up.set(x, top + 1, z);
            float sky = w.getLightLevel(LightType.SKY, up) / 15.0F * ambient, block = w.getLightLevel(LightType.BLOCK, up) / 15.0F;
            float lit = Math.max(sky, block * 0.9F);
            surf[n++] = x;
            surf[n++] = z;
            surf[n++] = top * 16 + h16;
            surf[n++] = Math.round(Math.max(0.0F, Math.min(1.0F, lit)) * 255.0F);
         }
      }
      surfN = n;
   }

   /** The highest floor in the column between hi and lo whose top face is open to the air, or MIN_VALUE. */
   private static int floorUnder(ClientWorld w, BlockPos.Mutable p, BlockPos.Mutable up, int x, int z, int hi, int lo) {
      for (int y = hi; y >= lo; y--) {
         p.set(x, y, z);
         BlockState s = w.getBlockState(p);
         if (s.isAir() || !s.getFluidState().isEmpty() || !s.isSideSolidFullSquare(w, p, Direction.UP)) continue;
         up.set(x, y + 1, z);
         BlockState a = w.getBlockState(up);
         if (a.isAir() || !a.isSideSolidFullSquare(w, up, Direction.DOWN)) return y;
      }
      return Integer.MIN_VALUE;
   }

   private static void draw(WorldRenderContext ctx, Vec3d cam, int th, float dim, float t) {
      MatrixStack.Entry e = ctx.matrices().peek();
      VertexConsumer vc = ctx.consumers().getBuffer(layer);
      int T = tile(th), wrap = T * 64;
      // Lava drifts slowly; the others stay put
      float du = 0.0F, dv = 0.0F;
      if (th == WorldChange.FIRESTORM) {
         du = t * 0.035F / T;
         dv = t * 0.022F / T;
      }
      float px = (float)cam.x, pz = (float)cam.z;
      double ox = Math.floor(cam.x), oz = Math.floor(cam.z);
      for (int k = 0; k < surfN; k += 4) {
         int x = surf[k], z = surf[k + 1];
         float y = surf[k + 2] / 16.0F + 0.012F;
         float lit = surf[k + 3] / 255.0F;
         float bright;
         switch (th) {
            case WorldChange.RAINSTORM -> bright = (0.25F + 0.75F * lit) * dim;
            default -> bright = 1.0F;
         }
         float rx0 = (float)(x - cam.x), rx1 = rx0 + 1.0F, rz0 = (float)(z - cam.z), rz1 = rz0 + 1.0F, ry = (float)(y - cam.y);
         float u0 = Math.floorMod(x, wrap) / (float)T + du, u1 = u0 + 1.0F / T;
         float v0 = Math.floorMod(z, wrap) / (float)T + dv, v1 = v0 + 1.0F / T;
         vc.vertex(e, rx0, ry, rz0).texture(u0, v0).color(col(th, x, z, rx0, rz0, bright, t));
         vc.vertex(e, rx0, ry, rz1).texture(u0, v1).color(col(th, x, z + 1, rx0, rz1, bright, t));
         vc.vertex(e, rx1, ry, rz1).texture(u1, v1).color(col(th, x + 1, z + 1, rx1, rz1, bright, t));
         vc.vertex(e, rx1, ry, rz0).texture(u1, v0).color(col(th, x + 1, z, rx1, rz0, bright, t));
      }
   }

   /** Vertex colour: fades out toward the edge of the area, lava breathes in slow waves. */
   private static int col(int th, int wx, int wz, float rx, float rz, float bright, float t) {
      float d = (float)Math.sqrt(rx * rx + rz * rz);
      float a = 1.0F - smooth(RADIUS - FADE, RADIUS - 1.5F, d);
      float g = bright;
      if (th == WorldChange.FIRESTORM) g *= 0.88F + 0.12F * (float)Math.sin(t * 0.9F + wx * 0.37F + wz * 0.23F);
      int c = c255(g * 255.0F);
      return c255(a * 255.0F) << 24 | c << 16 | c << 8 | c;
   }

   // ================================================================ pictures

   private static NativeImage paint(int th) {
      return switch (th) {
         case WorldChange.FIRESTORM -> lava();
         case WorldChange.CYBER -> circuit();
         default -> puddles();
      };
   }

   /**
    * Lava: rounded plates of dark cooled crust floating on bright molten rock. The crust is see-through, so the
    * darkened ground shows inside it; the lava is hottest where the channels between plates are widest. Tileable and
    * domain warped so nothing lines up with the blocks.
    */
   private static NativeImage lava() {
      int S = 1024, P = 20;
      NativeImage img = new NativeImage(S, S, true);
      for (int j = 0; j < S; j++) {
         for (int i = 0; i < S; i++) {
            float u = (i + 0.5F) / S, v = (j + 0.5F) / S;
            float qx = tf(u, v, 8, 11, 3) - 0.5F, qy = tf(u, v, 8, 12, 3) - 0.5F;
            float fine = tf(u, v, 64, 31, 3) - 0.5F;
            float d = plates(u + qx * 0.125F, v + qy * 0.125F, P, 0.44F) + fine * 0.08F;
            float edge = smooth(-0.03F, 0.05F, d);
            float rim = (float)Math.exp(Math.min(0.0F, d) / 0.06F);
            int crust = lerp(0x140504, 0x5A1206, rim * 0.8F);
            float heat = clamp01(Math.max(0.0F, d) / 0.5F);
            heat = clamp01((float)Math.pow(heat, 0.8) + fine * 0.35F);
            int hot = ramp(heat, 0xB8300A, 0xE84E10, 0xFF7A1A, 0xFFA030, 0xFFC848, 0xFFE68A);
            float a = 0.34F + 0.36F * rim * (1.0F - edge) + 0.66F * edge;
            img.setColorArgb(i, j, argb(a, lerp(crust, hot, edge)));
         }
      }
      return img;
   }

   /** How far outside the nearest crust plate a point is, in cells (negative inside). P cells across the tile. */
   private static float plates(float u, float v, int P, float size) {
      float x = u * P, y = v * P;
      int xi = (int)Math.floor(x), yi = (int)Math.floor(y);
      float best = 9.0F;
      for (int dy = -2; dy <= 2; dy++) {
         for (int dx = -2; dx <= 2; dx++) {
            int cx = xi + dx, cy = yi + dy, wx = Math.floorMod(cx, P), wy = Math.floorMod(cy, P);
            float fx = cx + 0.1F + 0.8F * hash01(wx, wy, 7), fy = cy + 0.1F + 0.8F * hash01(wx, wy, 8);
            float r = size * (0.6F + 0.8F * hash01(wx, wy, 9));
            // Each plate is stretched a little along its own direction
            float ang = hash01(wx, wy, 10) * 6.2832F, ca = (float)Math.cos(ang), sa = (float)Math.sin(ang);
            float ex = fx - x, ey = fy - y, ax = ex * ca + ey * sa, ay = -ex * sa + ey * ca;
            float st = 1.0F + 0.6F * hash01(wx, wy, 11);
            best = Math.min(best, (float)Math.sqrt(ax / st * (ax / st) + ay * st * (ay * st)) - r);
         }
      }
      return best;
   }

   /** Cyber: black with a thin glowing line on every block edge and circuit traces running across them. */
   private static NativeImage circuit() {
      int S = 512, B = 64, T = S / B;
      float[] grid = new float[S * S], trace = new float[S * S];
      for (int j = 0; j < S; j++) {
         for (int i = 0; i < S; i++) {
            int mx = Math.floorMod(i, B), my = Math.floorMod(j, B);
            float dx = Math.min(mx + 0.5F, B - mx - 0.5F), dy = Math.min(my + 0.5F, B - my - 0.5F), d = Math.min(dx, dy);
            float core = clamp01(1.15F - d);
            float glow = (float)Math.exp(-d / 3.2F) * 0.5F + (float)Math.exp(-d / 12.0F) * 0.12F;
            // Brighter where lines cross
            float cross = (float)Math.exp(-Math.max(dx, dy) / 5.0F) * 0.6F;
            grid[j * S + i] = core + glow + cross * core;
         }
      }
      // Traces on an 8 px lattice (8 cells a block), never along the block lines
      Random r = new Random(0x5EEDC1L);
      int C = 8, cells = S / C;
      int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
      int count = T * T * 3;
      for (int q = 0; q < count; q++) {
         int x = r.nextInt(cells), y = r.nextInt(cells);
         if (x % 8 == 0 || y % 8 == 0) continue;
         int dir = r.nextInt(10) < 7 ? r.nextInt(4) : 4 + r.nextInt(4);
         ring(trace, S, x * C, y * C, 3.2F, 0.9F);
         int turns = 1 + r.nextInt(2);
         for (int s = 0; s < turns; s++) {
            int len = 2 + r.nextInt(6);
            int nx = x + dirs[dir][0] * len, ny = y + dirs[dir][1] * len;
            line(trace, S, x * C, y * C, nx * C, ny * C, 0.75F);
            x = nx;
            y = ny;
            dir = r.nextBoolean() ? turn(dir, 1) : turn(dir, -1);
         }
         ring(trace, S, x * C, y * C, 3.2F, 0.9F);
         if (r.nextInt(4) == 0) dot(trace, S, x * C, y * C, 1.3F, 1.0F);
      }
      NativeImage img = new NativeImage(S, S, true);
      for (int j = 0; j < S; j++) {
         for (int i = 0; i < S; i++) {
            float g = grid[j * S + i], tr = Math.min(1.4F, trace[j * S + i]);
            float rr = 0.008F + g * 0.28F + tr * 0.08F, gg = 0.026F + g * 0.95F + tr * 0.62F, bb = 0.045F + g * 1.0F + tr * 0.72F;
            // Hot cores bleach toward white
            float w = clamp01(g - 1.0F) * 0.3F;
            rr += w;
            gg += w * 0.4F;
            bb += w * 0.3F;
            img.setColorArgb(i, j, 0xFF000000 | c255(rr * 255.0F) << 16 | c255(gg * 255.0F) << 8 | c255(bb * 255.0F));
         }
      }
      return img;
   }

   private static int turn(int dir, int by) {
      // 0..3 straight (E,S,W,N), 4..7 diagonal (SE,SW,NW,NE): a 45 degree bend each way
      int[] order = {0, 4, 1, 5, 2, 6, 3, 7};
      int at = 0;
      for (int k = 0; k < 8; k++) if (order[k] == dir) at = k;
      return order[Math.floorMod(at + by, 8)];
   }

   /** Adds a soft anti-aliased line, wrapping across the edges so the picture tiles. */
   private static void line(float[] buf, int S, float x0, float y0, float x1, float y1, float k) {
      int minX = (int)Math.floor(Math.min(x0, x1)) - 8, maxX = (int)Math.ceil(Math.max(x0, x1)) + 8;
      int minY = (int)Math.floor(Math.min(y0, y1)) - 8, maxY = (int)Math.ceil(Math.max(y0, y1)) + 8;
      float vx = x1 - x0, vy = y1 - y0, len2 = Math.max(1e-4F, vx * vx + vy * vy);
      for (int y = minY; y <= maxY; y++) {
         for (int x = minX; x <= maxX; x++) {
            float px = x + 0.5F - x0, py = y + 0.5F - y0;
            float h = clamp01((px * vx + py * vy) / len2);
            float ex = px - vx * h, ey = py - vy * h, d = (float)Math.sqrt(ex * ex + ey * ey);
            float v = clamp01(1.1F - d) + (float)Math.exp(-d / 2.2F) * 0.35F;
            add(buf, S, x, y, v * k);
         }
      }
   }

   private static void ring(float[] buf, int S, float cx, float cy, float rad, float k) {
      int R = (int)Math.ceil(rad) + 8;
      for (int y = -R; y <= R; y++) {
         for (int x = -R; x <= R; x++) {
            float d = Math.abs((float)Math.sqrt((x + 0.5F) * (x + 0.5F) + (y + 0.5F) * (y + 0.5F)) - rad);
            float v = clamp01(1.2F - d) + (float)Math.exp(-d / 2.2F) * 0.3F;
            add(buf, S, (int)cx + x, (int)cy + y, v * k);
         }
      }
   }

   private static void dot(float[] buf, int S, float cx, float cy, float rad, float k) {
      int R = (int)Math.ceil(rad) + 6;
      for (int y = -R; y <= R; y++) {
         for (int x = -R; x <= R; x++) {
            float d = (float)Math.sqrt((x + 0.5F) * (x + 0.5F) + (y + 0.5F) * (y + 0.5F));
            add(buf, S, (int)cx + x, (int)cy + y, (clamp01(rad + 0.5F - d) + (float)Math.exp(-d / 2.5F) * 0.4F) * k);
         }
      }
   }

   private static void add(float[] buf, int S, int x, int y, float v) {
      int i = Math.floorMod(y, S) * S + Math.floorMod(x, S);
      buf[i] = Math.max(buf[i], v);
   }

   /** Rain: soft puddles holding the storm light, a faint wet gloss everywhere else and a few bright glints. */
   private static NativeImage puddles() {
      int S = 512;
      NativeImage img = new NativeImage(S, S, true);
      for (int j = 0; j < S; j++) {
         for (int i = 0; i < S; i++) {
            float u = (i + 0.5F) / S, v = (j + 0.5F) / S;
            float qx = tf(u, v, 4, 41, 2), qy = tf(u + 0.5F, v + 0.25F, 4, 42, 2);
            float n = tf(u + (qx - 0.5F) * 0.12F, v + (qy - 0.5F) * 0.12F, 6, 43, 4);
            float p = smooth(0.54F, 0.6F, n);
            float sheen = tf(u, v, 24, 44, 2);
            // Puddles are dark mirrors of the teal sky with a thin bright rim; the rest is damp and a little darker
            int c = lerp(0x061218, 0x163C48, smooth(0.6F, 0.78F, n) * 0.7F + sheen * 0.3F);
            float a = 0.14F + 0.08F * sheen + p * 0.5F;
            float edge = (float)Math.exp(-Math.abs(n - 0.57F) * 90.0F) * 0.35F;
            c = lerp(c, 0x8CC4D2, edge);
            a += edge * 0.4F;
            if (hash01(i, j, 45) > 0.9985F) {
               c = 0xD8F0F6;
               a = 0.7F;
            }
            img.setColorArgb(i, j, argb(Math.min(0.75F, a), c));
         }
      }
      return img;
   }

   // ================================================================ helpers

   private static float hash01(int x, int y, int s) {
      int h = x * 374761393 + y * 668265263 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / 16777215.0F;
   }

   /** Value noise repeating every p lattice cells. */
   private static float tn(float x, float y, int p, int s) {
      int xi = (int)Math.floor(x), yi = (int)Math.floor(y);
      float xf = x - xi, yf = y - yi;
      float u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
      int x0 = Math.floorMod(xi, p), x1 = Math.floorMod(xi + 1, p), y0 = Math.floorMod(yi, p), y1 = Math.floorMod(yi + 1, p);
      float a = hash01(x0, y0, s), b = hash01(x1, y0, s), c = hash01(x0, y1, s), d = hash01(x1, y1, s);
      return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
   }

   /** Fractal noise over the unit tile (repeats every 1 in u and v), p cells across at the base octave. */
   private static float tf(float u, float v, int p, int s, int oct) {
      float sum = 0.0F, amp = 0.5F, norm = 0.0F;
      int pp = p;
      for (int o = 0; o < oct; o++) {
         sum += amp * tn(u * pp, v * pp, pp, s + o * 31);
         norm += amp;
         amp *= 0.5F;
         pp *= 2;
      }
      return sum / norm;
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }

   private static float smooth(float a, float b, float v) {
      float t = clamp01((v - a) / (b - a));
      return t * t * (3.0F - 2.0F * t);
   }

   private static int c255(float v) {
      return Math.max(0, Math.min(255, Math.round(v)));
   }

   private static int argb(float a, int rgb) {
      return c255(clamp01(a) * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   private static int lerp(int a, int b, float t) {
      t = clamp01(t);
      int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   private static int ramp(float t, int... c) {
      t = clamp01(t) * (c.length - 1);
      int i = Math.min(c.length - 2, (int)t);
      return lerp(c[i], c[i + 1], t - i);
   }
}
