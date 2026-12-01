package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.Random;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * Rain puddles, shader-pack style. While it rains they slowly fill up on open, flat ground and darken the wet ground
 * around them. They mirror the sky (dim straight down, bright at a low angle, like real water), shimmer, and ripple
 * with the rain. Lightning flashes in them. When the rain stops they shrink and dry up.
 *
 * Where puddles go is decided by the world position alone, so they stay put as you walk around, and they gather in
 * patches instead of being sprinkled evenly.
 */
public final class EnvPuddles {
   private EnvPuddles() {
   }

   private static final int MAXP = 600;
   private static final int RANGE = 32;
   private static final double[] PX = new double[MAXP], PY = new double[MAXP], PZ = new double[MAXP];
   private static final float[] PR = new float[MAXP], PCOS = new float[MAXP], PSIN = new float[MAXP];
   private static final int[] PV = new int[MAXP];
   private static int count;

   private static final int MAXR = 1400;
   private static final double[] RX = new double[MAXR], RY = new double[MAXR], RZ = new double[MAXR];
   private static final float[] RAGE = new float[MAXR], RLIFE = new float[MAXR], RSIZE = new float[MAXR];
   private static final int[] RLIGHT = new int[MAXR];
   private static final boolean[] RALIVE = new boolean[MAXR];
   private static int rCursor;
   private static float rippleAcc;

   /** 0 dry, 1 fully soaked. */
   private static float wet;
   private static float flash;
   private static float rebuildTimer;
   private static int builtX = Integer.MIN_VALUE, builtY, builtZ;
   private static float skyR = 0.6F, skyG = 0.65F, skyB = 0.72F;
   private static final Random RNG = new Random();
   private static final BlockPos.Mutable POS = new BlockPos.Mutable();

   /** The fog / horizon color of this frame: what the puddles reflect. */
   public static void setSky(float r, float g, float b) {
      skyR = r;
      skyG = g;
      skyB = b;
   }

   /** A lightning strike lights up every puddle for a moment. */
   public static void flash() {
      flash = 1.0F;
   }

   /** Dry at once (module off). */
   public static void reset() {
      wet = 0.0F;
      count = 0;
      builtX = Integer.MIN_VALUE;
      java.util.Arrays.fill(RALIVE, false);
   }

   /** Fully soaked at once (screenshot tests). */
   public static void soak() {
      wet = 1.0F;
   }

   public static void render(ClientWorld world, MatrixStack matrices, VertexConsumerProvider consumers, int type, boolean raining, boolean storm, float amount,
      double camX, double camY, double camZ, double ax, double ay, double az, float dt, float time) {
      if (!VoidCyanClient.worldEnvPuddles) {
         reset();
         return;
      }
      // Fill up while it rains (faster in a storm), dry up slowly after
      if (raining) wet = Math.min(1.0F, wet + dt / (storm ? 9.0F : 16.0F));
      else wet = Math.max(0.0F, wet - dt / 30.0F);
      flash = Math.max(0.0F, flash - dt * 2.2F);
      if (wet <= 0.0F) {
         count = 0;
         builtX = Integer.MIN_VALUE;
         return;
      }

      int bx = MathHelper.floor(ax), by = MathHelper.floor(ay), bz = MathHelper.floor(az);
      rebuildTimer -= dt;
      if (builtX == Integer.MIN_VALUE || rebuildTimer <= 0.0F || Math.abs(bx - builtX) + Math.abs(bz - builtZ) >= 3 || Math.abs(by - builtY) >= 2) {
         rebuild(world, bx, by, bz);
         rebuildTimer = 1.5F;
      }
      if (count == 0) return;

      float grow = 0.35F + 0.65F * smooth(wet);
      float vis = Math.min(1.0F, wet * 3.0F);
      // What the water mirrors: the horizon color, lit up by lightning
      float sr = skyR + (0.86F - skyR) * flash * 0.75F, sg = skyG + (0.9F - skyG) * flash * 0.75F, sb = skyB + (1.0F - skyB) * flash * 0.75F;
      MatrixStack.Entry e = matrices.peek();
      // The shimmer moves with the world, not the camera
      camShiftX = (float)(camX % 4096.0);
      camShiftZ = (float)(camZ % 4096.0);

      // Puddles: the wet, darker ground first, then the water on top
      VertexConsumer vc = consumers.getBuffer(RenderLayers.text(EnvTextures.PUDDLE));
      for (int p = 0; p < count; p++) {
         double hx = PX[p] - ax, hz = PZ[p] - az;
         float edge = (float)MathHelper.clamp((RANGE - Math.sqrt(hx * hx + hz * hz)) / 6.0, 0.0, 1.0);
         if (edge <= 0.0F || camY < PY[p]) continue;
         POS.set(MathHelper.floor(PX[p]), MathHelper.floor(PY[p]), MathHelper.floor(PZ[p]));
         int light = WorldRenderer.getLightmapCoordinates(world, POS);
         float rad = PR[p] * grow;
         float u0 = (PV[p] & 1) * 0.5F, v0 = (PV[p] >> 1) * 0.5F;
         float dx = (float)(PX[p] - camX), dy = (float)(PY[p] - camY), dz = (float)(PZ[p] - camZ);
         // Wet ground: same shape, bigger and black, so the ground around the water looks soaked
         flat(vc, e, dx, dy - 0.003F, dz, rad * 1.3F, PCOS[p], PSIN[p], u0, v0, 0x000000, 0.36F * vis * edge, light);
         cornerLight = light;
         water(vc, e, dx, dy, dz, rad, PCOS[p], PSIN[p], u0, v0, sr, sg, sb, vis * edge, light, time);
      }

      // Raindrop rings in the puddles
      if (raining && dt > 0.0F) {
         // As many drops per square block in every puddle, so big puddles ripple as much as small ones
         rippleAcc = Math.min(rippleAcc + areaSum * wet * (storm ? 6.0F : 4.0F) * (0.5F + amount) * dt, 200.0F);
         while (rippleAcc >= 1.0F) {
            rippleAcc -= 1.0F;
            spawnRipple(world, grow);
         }
      }
      int ringRgb = mixRgb(sr, sg, sb, 0.55F);
      VertexConsumer rc = consumers.getBuffer(RenderLayers.text(EnvTextures.RING));
      for (int i = 0; i < MAXR; i++) {
         if (!RALIVE[i]) continue;
         RAGE[i] += dt;
         float t = RAGE[i] / RLIFE[i];
         if (t >= 1.0F) {
            RALIVE[i] = false;
            continue;
         }
         double hx = RX[i] - ax, hz = RZ[i] - az;
         float edge = (float)MathHelper.clamp((RANGE - Math.sqrt(hx * hx + hz * hz)) / 6.0, 0.0, 1.0);
         if (edge <= 0.0F || camY < RY[i]) continue;
         float dx = (float)(RX[i] - camX), dy = (float)(RY[i] - camY), dz = (float)(RZ[i] - camZ);
         float a = (float)Math.pow(1.0F - t, 1.6) * 0.75F * vis * edge;
         // A wide ring with a smaller one following it out
         flat(rc, e, dx, dy, dz, 0.02F + t * RSIZE[i], 1.0F, 0.0F, 0.0F, 0.0F, ringRgb, a, RLIGHT[i], 1.0F);
         if (t > 0.22F) {
            float t2 = (t - 0.22F) / 0.78F;
            flat(rc, e, dx, dy + 0.001F, dz, 0.02F + t2 * RSIZE[i] * 0.6F, 1.0F, 0.0F, 0.0F, 0.0F, ringRgb, a * 0.7F, RLIGHT[i], 1.0F);
         }
      }
   }

   // ---- placement ----

   private static long mix(int x, int z) {
      long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
      h ^= h >>> 31;
      h *= 0xBF58476D1CE4E5B9L;
      h ^= h >>> 29;
      h *= 0x94D049BB133111EBL;
      return h ^ h >>> 32;
   }

   private static float cellNoise(int x, int z) {
      return (mix(x * 7 + 101, z * 13 - 57) & 0xFFFF) / 65535.0F;
   }

   /** Smooth, blocky-free noise over about nine blocks: the wetter and drier patches of ground. */
   private static float patchNoise(int x, int z) {
      float fx = x / 9.0F, fz = z / 9.0F;
      int x0 = MathHelper.floor(fx), z0 = MathHelper.floor(fz);
      float tx = fx - x0, tz = fz - z0;
      tx = tx * tx * (3.0F - 2.0F * tx);
      tz = tz * tz * (3.0F - 2.0F * tz);
      float a = cellNoise(x0, z0), b = cellNoise(x0 + 1, z0), c = cellNoise(x0, z0 + 1), d = cellNoise(x0 + 1, z0 + 1);
      return MathHelper.lerp(tz, MathHelper.lerp(tx, a, b), MathHelper.lerp(tx, c, d));
   }

   private static final int[] NX = {-1, 0, 1, -1, 1, -1, 0, 1}, NZ = {-1, -1, -1, 0, 0, 1, 1, 1};

   private static final int SPAN = RANGE * 2 + 1;
   /** Columns already covered by a puddle, so puddles never overlap (that would double their color). */
   private static final boolean[] TAKEN = new boolean[SPAN * SPAN];
   /** Every column in range, nearest first, so when there are too many puddles the far ones go. */
   private static final int[] ORDER = buildOrder();

   private static int[] buildOrder() {
      java.util.List<int[]> list = new java.util.ArrayList<>();
      for (int dz = -RANGE; dz <= RANGE; dz++) {
         for (int dx = -RANGE; dx <= RANGE; dx++) {
            if (dx * dx + dz * dz <= RANGE * RANGE) list.add(new int[]{dx, dz, dx * dx + dz * dz});
         }
      }
      list.sort((a, b) -> Integer.compare(a[2], b[2]));
      int[] out = new int[list.size()];
      for (int i = 0; i < out.length; i++) out[i] = (list.get(i)[0] + RANGE) | (list.get(i)[1] + RANGE) << 8;
      return out;
   }

   /** True when no puddle covers any column within reach of (dx, dz). */
   private static boolean free(int dx, int dz, int reach) {
      for (int z = dz - reach; z <= dz + reach; z++) {
         for (int x = dx - reach; x <= dx + reach; x++) {
            if (x < 0 || z < 0 || x >= SPAN || z >= SPAN) continue;
            if (TAKEN[z * SPAN + x]) return false;
         }
      }
      return true;
   }

   private static void take(int dx, int dz, int reach) {
      for (int z = dz - reach; z <= dz + reach; z++) {
         for (int x = dx - reach; x <= dx + reach; x++) {
            if (x >= 0 && z >= 0 && x < SPAN && z < SPAN) TAKEN[z * SPAN + x] = true;
         }
      }
   }

   private static void rebuild(ClientWorld world, int bx, int by, int bz) {
      builtX = bx;
      builtY = by;
      builtZ = bz;
      count = 0;
      areaSum = 0.0F;
      java.util.Arrays.fill(TAKEN, false);
      for (int o = 0; o < ORDER.length && count < MAXP; o++) {
         int gx = ORDER[o] & 0xFF, gz = ORDER[o] >> 8;
         if (TAKEN[gz * SPAN + gx]) continue;
         int x = bx + gx - RANGE, z = bz + gz - RANGE;
         long h = mix(x, z);
         float roll = (h & 0xFFFF) / 65535.0F;
         float n = patchNoise(x, z);
         float chance = 0.3F * MathHelper.clamp((n - 0.22F) / 0.38F, 0.0F, 1.0F);
         if (roll >= chance) continue;
         int y = ground(world, x, z, by);
         if (y == Integer.MIN_VALUE) continue;
         double top = topHeight(world, x, y, z);
         boolean flatAround = true;
         for (int k = 0; k < 8 && flatAround; k++) flatAround = sameGround(world, x + NX[k], y, z + NZ[k], top);
         float size = (h >>> 16 & 0xFFFF) / 65535.0F;
         float rad;
         int reach;
         double ox = ((h >>> 32 & 0xFF) / 255.0 - 0.5) * 0.4, oz = ((h >>> 40 & 0xFF) / 255.0 - 0.5) * 0.4;
         if (flatAround && size > 0.45F && free(gx, gz, 2) && flatRing(world, x, y, z, top)) {
            // Wide open flat ground: a big puddle over several blocks
            rad = 1.2F + (size - 0.45F) * 1.4F;
            reach = 2;
         } else if (flatAround && free(gx, gz, 1)) {
            rad = 0.6F + size * 0.65F;
            reach = 1;
         } else {
            // A small one that stays on its own block (next to an edge, or squeezed between puddles)
            rad = 0.32F + size * 0.12F;
            ox = oz = 0.0;
            reach = 0;
         }
         take(gx, gz, reach);
         float ang = (h >>> 48 & 0xFF) / 255.0F * (float)Math.PI * 2.0F;
         PX[count] = x + 0.5 + ox;
         PZ[count] = z + 0.5 + oz;
         PY[count] = y + top + 0.012;
         PR[count] = rad;
         PCOS[count] = MathHelper.cos(ang);
         PSIN[count] = MathHelper.sin(ang);
         PV[count] = (int)(h >>> 56 & 3);
         areaSum += rad * rad;
         count++;
      }
   }

   /** The 16 columns two blocks out are the same flat ground too (room for a big puddle). */
   private static boolean flatRing(ClientWorld world, int x, int y, int z, double top) {
      for (int d = -2; d <= 2; d++) {
         if (!sameGround(world, x + d, y, z - 2, top) || !sameGround(world, x + d, y, z + 2, top)) return false;
         if (d > -2 && d < 2 && (!sameGround(world, x - 2, y, z + d, top) || !sameGround(world, x + 2, y, z + d, top))) return false;
      }
      return true;
   }

   private static float areaSum;

   /**
    * The block rain meets first in this column (near the player's height), or MIN_VALUE when that is not open,
    * flat, solid ground: leaves, water, snow layers, fences, slabs and so on get no puddle.
    */
   private static int ground(ClientWorld world, int x, int z, int by) {
      int top = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z) - 1;
      int start = Math.min(top, by + 12);
      for (int y = start; y >= by - 14; y--) {
         POS.set(x, y, z);
         net.minecraft.block.BlockState state = world.getBlockState(POS);
         if (state.isAir()) continue;
         if (!world.getFluidState(POS).isEmpty()) return Integer.MIN_VALUE;
         // Barriers and light blocks: rain falls through them here too
         if (state.getRenderType() == net.minecraft.block.BlockRenderType.INVISIBLE) continue;
         if (state.getBlock() instanceof net.minecraft.block.LeavesBlock) return Integer.MIN_VALUE;
         if (!fullTop(world, state)) return Integer.MIN_VALUE;
         return open(world, x, y + 1, z) ? y : Integer.MIN_VALUE;
      }
      return Integer.MIN_VALUE;
   }

   /** POS's block has a whole, flat top (full blocks, paths and farmland). */
   private static boolean fullTop(ClientWorld world, net.minecraft.block.BlockState state) {
      net.minecraft.util.shape.VoxelShape shape = state.getCollisionShape(world, POS);
      if (shape.isEmpty()) return false;
      return shape.getMax(net.minecraft.util.math.Direction.Axis.Y) >= 0.85 && shape.getMax(net.minecraft.util.math.Direction.Axis.Y) <= 1.0
         && shape.getMin(net.minecraft.util.math.Direction.Axis.X) <= 0.01 && shape.getMax(net.minecraft.util.math.Direction.Axis.X) >= 0.99
         && shape.getMin(net.minecraft.util.math.Direction.Axis.Z) <= 0.01 && shape.getMax(net.minecraft.util.math.Direction.Axis.Z) >= 0.99;
   }

   private static double topHeight(ClientWorld world, int x, int y, int z) {
      POS.set(x, y, z);
      net.minecraft.block.BlockState state = world.getBlockState(POS);
      return state.getCollisionShape(world, POS).getMax(net.minecraft.util.math.Direction.Axis.Y);
   }

   /** Nothing solid or wet sits on top. */
   private static boolean open(ClientWorld world, int x, int y, int z) {
      POS.set(x, y, z);
      net.minecraft.block.BlockState state = world.getBlockState(POS);
      return world.getFluidState(POS).isEmpty() && state.getCollisionShape(world, POS).isEmpty();
   }

   /** The neighbour is open ground at the same height, so a big puddle can spread over it. */
   private static boolean sameGround(ClientWorld world, int x, int y, int z, double top) {
      POS.set(x, y, z);
      net.minecraft.block.BlockState state = world.getBlockState(POS);
      if (!world.getFluidState(POS).isEmpty() || state.getBlock() instanceof net.minecraft.block.LeavesBlock || !fullTop(world, state)) return false;
      if (Math.abs(state.getCollisionShape(world, POS).getMax(net.minecraft.util.math.Direction.Axis.Y) - top) > 0.01) return false;
      if (open(world, x, y + 1, z)) return true;
      // A tree trunk or wall standing there: the puddle just runs up to it (its edge hides under the block)
      POS.set(x, y + 1, z);
      net.minecraft.block.BlockState above = world.getBlockState(POS);
      if (above.getBlock() instanceof net.minecraft.block.LeavesBlock || !world.getFluidState(POS).isEmpty()) return false;
      net.minecraft.util.shape.VoxelShape shape = above.getCollisionShape(world, POS);
      return !shape.isEmpty() && shape.getMin(net.minecraft.util.math.Direction.Axis.Y) <= 0.01
         && shape.getMin(net.minecraft.util.math.Direction.Axis.X) <= 0.01 && shape.getMax(net.minecraft.util.math.Direction.Axis.X) >= 0.99
         && shape.getMin(net.minecraft.util.math.Direction.Axis.Z) <= 0.01 && shape.getMax(net.minecraft.util.math.Direction.Axis.Z) >= 0.99;
   }

   private static void spawnRipple(ClientWorld world, float grow) {
      if (count == 0) return;
      // Pick a puddle, the bigger ones more often
      int p = RNG.nextInt(count);
      for (int tries = 0; tries < 6 && RNG.nextFloat() * 3.7F > PR[p] * PR[p]; tries++) p = RNG.nextInt(count);
      int i = -1;
      for (int k = 0; k < MAXR; k++) {
         int j = (rCursor + k) % MAXR;
         if (!RALIVE[j]) {
            i = j;
            rCursor = (j + 1) % MAXR;
            break;
         }
      }
      if (i < 0) return;
      // Somewhere inside the puddle (the inner part, so rings stay on the water)
      double ang = RNG.nextDouble() * Math.PI * 2.0, r = Math.sqrt(RNG.nextDouble()) * PR[p] * grow * 0.42;
      RX[i] = PX[p] + Math.cos(ang) * r;
      RZ[i] = PZ[p] + Math.sin(ang) * r;
      RY[i] = PY[p] + 0.004;
      RAGE[i] = 0.0F;
      RLIFE[i] = 0.45F + RNG.nextFloat() * 0.35F;
      RSIZE[i] = (0.1F + RNG.nextFloat() * 0.14F) * Math.min(1.0F, 0.55F + PR[p] * 0.45F);
      POS.set(MathHelper.floor(RX[i]), MathHelper.floor(RY[i]), MathHelper.floor(RZ[i]));
      RLIGHT[i] = WorldRenderer.getLightmapCoordinates(world, POS);
      RALIVE[i] = true;
   }

   // ---- drawing ----

   private static float smooth(float t) {
      return t * t * (3.0F - 2.0F * t);
   }

   private static int mixRgb(float r, float g, float b, float toWhite) {
      int ri = (int)(MathHelper.clamp(r + (1.0F - r) * toWhite, 0.0F, 1.0F) * 255.0F);
      int gi = (int)(MathHelper.clamp(g + (1.0F - g) * toWhite, 0.0F, 1.0F) * 255.0F);
      int bi = (int)(MathHelper.clamp(b + (1.0F - b) * toWhite, 0.0F, 1.0F) * 255.0F);
      return ri << 16 | gi << 8 | bi;
   }

   /** One flat quad lying on the ground, facing up, turned by (cos, sin), showing one atlas cell. */
   private static void flat(VertexConsumer vc, MatrixStack.Entry e, float cx, float cy, float cz, float h, float cos, float sin, float u0, float v0, int rgb, float alpha, int light) {
      flat(vc, e, cx, cy, cz, h, cos, sin, u0, v0, rgb, alpha, light, 0.5F);
   }

   private static void flat(VertexConsumer vc, MatrixStack.Entry e, float cx, float cy, float cz, float h, float cos, float sin, float u0, float v0, int rgb, float alpha, int light, float cell) {
      if (alpha <= 0.01F) return;
      int color = (int)(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 0xFFFFFF;
      float ax = cos * h, az = sin * h, bx = -sin * h, bz = cos * h;
      // Counter-clockwise seen from above
      vc.vertex(e, cx - ax + bx, cy, cz - az + bz).color(color).texture(u0, v0 + cell).light(light);
      vc.vertex(e, cx + ax + bx, cy, cz + az + bz).color(color).texture(u0 + cell, v0 + cell).light(light);
      vc.vertex(e, cx + ax - bx, cy, cz + az - bz).color(color).texture(u0 + cell, v0).light(light);
      vc.vertex(e, cx - ax - bx, cy, cz - az - bz).color(color).texture(u0, v0).light(light);
   }

   private static final int GRID = 4;
   private static final float[] GX = new float[(GRID + 1) * (GRID + 1)], GZ = new float[(GRID + 1) * (GRID + 1)], GU = new float[(GRID + 1) * (GRID + 1)], GV = new float[(GRID + 1) * (GRID + 1)];
   private static final int[] GC = new int[(GRID + 1) * (GRID + 1)];

   /**
    * The water itself on a small grid, shaded per corner: it mirrors the sky faintly when looked at from above
    * and strongly at a low angle (Fresnel), with a slow shimmer as if the surface were moving.
    */
   private static void water(VertexConsumer vc, MatrixStack.Entry e, float cx, float cy, float cz, float h, float cos, float sin, float u0, float v0,
      float sr, float sg, float sb, float vis, int light, float time) {
      if (vis <= 0.01F) return;
      for (int j = 0; j <= GRID; j++) {
         for (int i = 0; i <= GRID; i++) {
            float a = -1.0F + 2.0F * i / GRID, b = -1.0F + 2.0F * j / GRID;
            float x = cx + (a * cos - b * sin) * h, z = cz + (a * sin + b * cos) * h;
            int k = j * (GRID + 1) + i;
            GX[k] = x;
            GZ[k] = z;
            GU[k] = u0 + (a + 1.0F) * 0.25F;
            GV[k] = v0 + (b + 1.0F) * 0.25F;
            float dist = (float)Math.sqrt(x * x + cy * cy + z * z);
            float steep = dist < 1.0E-4F ? 1.0F : MathHelper.clamp(-cy / dist, 0.0F, 1.0F);
            float graze = 1.0F - steep;
            // Fresnel (a bit stronger than real water, like shader packs): from above you mostly see the soaked
            // ground through the water, at a low angle it turns into a mirror of the sky
            float fres = 0.1F + 0.9F * graze * graze * (float)Math.sqrt(graze);
            // Looking down mirrors the darker, bluer sky overhead, a low angle the bright horizon
            float sky = (0.74F + 0.34F * graze) * (1.0F + 0.1F * MathHelper.sin(time * 2.1F + (x + camShiftX) * 2.3F + (z + camShiftZ) * 1.7F)
               * MathHelper.sin(time * 1.6F - (z + camShiftZ) * 2.9F + (x + camShiftX) * 0.7F));
            // Blended over the ground: the ground stays visible but darker (wet), the reflection adds on top
            float alpha = 1.0F - (1.0F - fres) * 0.62F;
            float m = sky * fres / alpha;
            int r = (int)(MathHelper.clamp(sr * m * 0.97F, 0.0F, 1.0F) * 255.0F);
            int g = (int)(MathHelper.clamp(sg * m, 0.0F, 1.0F) * 255.0F);
            int bl = (int)(MathHelper.clamp(sb * m * (1.1F - 0.06F * graze), 0.0F, 1.0F) * 255.0F);
            GC[k] = (int)(MathHelper.clamp(alpha * vis, 0.0F, 1.0F) * 255.0F) << 24 | r << 16 | g << 8 | bl;
         }
      }
      float y = cy;
      for (int j = 0; j < GRID; j++) {
         for (int i = 0; i < GRID; i++) {
            int k00 = j * (GRID + 1) + i, k10 = k00 + 1, k01 = k00 + GRID + 1, k11 = k01 + 1;
            corner(vc, e, k01, y);
            corner(vc, e, k11, y);
            corner(vc, e, k10, y);
            corner(vc, e, k00, y);
         }
      }
   }

   private static void corner(VertexConsumer vc, MatrixStack.Entry e, int k, float y) {
      int color = GC[k];
      int light = cornerLight;
      vc.vertex(e, GX[k], y, GZ[k]).color(color).texture(GU[k], GV[k]).light(light);
   }

   private static int cornerLight;
   private static float camShiftX, camShiftZ;
}
