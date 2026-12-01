package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.cosmetic.GlowShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Quaternionf;

/**
 * World Environment extras: floating glow orbs, and world themes that recolor grass and leaves
 * (Sunflower Field also swaps every flower for a sunflower, Rainy Day forces rain and lays puddles).
 * Colors and models are applied by the WorldTheme mixins while chunks build; changing theme rebuilds chunks once.
 */
public final class WorldThemes {
   public static final int ORBS = 6, SUNFLOWER = 7, RAINY = 8, AUTUMN_WOODS = 9, WINTER = 10, CHERRY = 11, FIREFLIES = 12;
   /** Theme whose colors / models are applied right now, or -1. Read from chunk builder threads. */
   public static volatile int active = -1;

   private static final Random RNG = new Random();
   private static final Quaternionf Q = new Quaternionf();
   private static final BlockPos.Mutable POS = new BlockPos.Mutable();

   private WorldThemes() {
   }

   public static boolean isTheme(int type) {
      return type >= SUNFLOWER;
   }

   /** Called every frame with the selected type (-1 when the module is off); rebuilds chunks when the look changes. */
   public static void update(int type) {
      int want = isTheme(type) ? type : -1;
      if (want == active) return;
      active = want;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null) client.execute(() -> {
         if (client.worldRenderer != null) client.worldRenderer.reload();
      });
   }

   public static boolean forceRain() {
      return active == RAINY;
   }

   public static boolean sunflowers() {
      return active == SUNFLOWER;
   }

   // ---- colors ----

   private static int hash(int x, int z) {
      int h = x * 0x45D9F3B ^ z * 0x119DE1F3;
      h = (h ^ h >>> 16) * 0x45D9F3B;
      return h ^ h >>> 16;
   }

   private static int vary(int rgb, int x, int z, float amount) {
      float k = 1.0F + ((hash(x >> 1, z >> 1) & 0xFF) / 255.0F - 0.5F) * amount;
      return CosmeticTextures.shadeRgb(rgb, k);
   }

   /** Grass tint for the active theme, or -1 to keep the biome color. */
   public static int grass(BlockPos pos) {
      return switch (active) {
         case SUNFLOWER -> vary(0x79C93A, pos.getX(), pos.getZ(), 0.16F);
         case RAINY -> vary(0x4D8A3C, pos.getX(), pos.getZ(), 0.12F);
         case AUTUMN_WOODS -> vary(((hash(pos.getX() >> 3, pos.getZ() >> 3) & 3) == 0) ? 0xC8962E : ((hash(pos.getX() >> 3, pos.getZ() >> 3) & 3) == 1) ? 0x9EAE3A : 0xB6A23A, pos.getX(), pos.getZ(), 0.14F);
         case WINTER -> vary(0xCADAE2, pos.getX(), pos.getZ(), 0.08F);
         case CHERRY -> vary(0x93CF62, pos.getX(), pos.getZ(), 0.14F);
         case FIREFLIES -> vary(0x3C6E3E, pos.getX(), pos.getZ(), 0.14F);
         default -> -1;
      };
   }

   /** Water tint: dark stormy gray-blue in the rain, cold and pale in winter; -1 keeps the biome color. */
   public static int water(BlockPos pos) {
      return switch (active) {
         case RAINY -> vary(0x34424F, pos.getX(), pos.getZ(), 0.06F);
         case WINTER -> 0x7F9DB6;
         default -> -1;
      };
   }

   private static final int[] AUTUMN_LEAVES = {0xD9622B, 0xB8321E, 0xE0A82E, 0xC9471F, 0xE58A2C};

   public static int foliage(BlockPos pos) {
      return switch (active) {
         case SUNFLOWER -> vary(0x5CB82E, pos.getX(), pos.getZ(), 0.14F);
         case RAINY -> vary(0x3C7A32, pos.getX(), pos.getZ(), 0.12F);
         case AUTUMN_WOODS -> AUTUMN_LEAVES[Math.floorMod(hash(pos.getX() >> 2, pos.getZ() >> 2), AUTUMN_LEAVES.length)];
         case WINTER -> vary(0xA9C3CB, pos.getX(), pos.getZ(), 0.08F);
         case CHERRY -> vary(0xF2A3C6, pos.getX(), pos.getZ(), 0.1F);
         case FIREFLIES -> vary(0x2E5C32, pos.getX(), pos.getZ(), 0.14F);
         default -> -1;
      };
   }

   // ---- frame ----

   /** Drops orbs, motes, puddles and ground cover (Drugs turned off). */
   public static void reset() {
      ORB_ALIVE_COUNT = 0;
      java.util.Arrays.fill(ORB_ALIVE, false);
      java.util.Arrays.fill(M_ALIVE, false);
      PUDDLES.clear();
      WATER.clear();
      gType = -1;
   }

   public static void render(int type, boolean orbs, MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Camera camera, float dt, float time,
                             float radius, int rate) {
      Vec3d cam = camera.getCameraPos();
      if (orbs) {
         renderOrbs(matrices, consumers, world, around, camera, cam, dt, time, radius, rate);
      } else {
         ORB_ALIVE_COUNT = 0;
         java.util.Arrays.fill(ORB_ALIVE, false);
      }
      if (type == FIREFLIES || type == SUNFLOWER) renderMotes(type == FIREFLIES, matrices, consumers, world, around, camera, cam, dt, time, radius, rate);
      else java.util.Arrays.fill(M_ALIVE, false);
      if (type == RAINY) renderPuddles(matrices, consumers, world, around, cam, dt, time, radius);
      else PUDDLES.clear();
      if (type == WINTER) renderSnowCover(matrices, consumers, world, around, camera, cam, radius, time);
      else if (type == AUTUMN_WOODS) renderFallenLeaves(matrices, consumers, world, around, camera, cam, radius);
      else gType = -1;
   }

   // ---- orbs: floating glowing cubes, crystals, gyroscopes and atoms ----
   // Built from textured quads (a glowing frame, a ring, a core and a soft glow in one atlas) in one additive pass,
   // so they look the same on every renderer; plain lines come out 1px thin on some (VulkanMod).

   private static final int ORB_MAX = 128;
   private static final double[] OX = new double[ORB_MAX], OY = new double[ORB_MAX], OZ = new double[ORB_MAX];
   private static final float[] OVX = new float[ORB_MAX], OVY = new float[ORB_MAX], OVZ = new float[ORB_MAX];
   private static final float[] OSIZE = new float[ORB_MAX], OPHASE = new float[ORB_MAX], OAGE = new float[ORB_MAX], OSPIN = new float[ORB_MAX];
   private static final int[] OSHAPE = new int[ORB_MAX], OCOLOR = new int[ORB_MAX];
   private static final boolean[] ORB_ALIVE = new boolean[ORB_MAX];
   private static int ORB_ALIVE_COUNT;
   private static final int[] ORB_COLORS = {0xFF8A2A, 0x5CFF7A, 0x3CD8FF, 0xB46CFF, 0xFF5C9A, 0xFFE15C};
   private static Identifier orbAtlas;
   /** Atlas cells (64px each): 0 frame, 1 ring, 2 soft glow, 3 bright core. */
   private static final int CELL_FRAME = 0, CELL_RING = 1, CELL_GLOW = 2, CELL_CORE = 3;

   private static Identifier orbAtlas() {
      if (orbAtlas == null) {
         NativeImage img = new NativeImage(256, 64, true);
         for (int cell = 0; cell < 4; cell++) {
            for (int y = 0; y < 64; y++) {
               for (int x = 0; x < 64; x++) {
                  float u = (x + 0.5F) / 64.0F, v = (y + 0.5F) / 64.0F;
                  float dx = u - 0.5F, dy = v - 0.5F;
                  float r = (float)Math.sqrt(dx * dx + dy * dy);
                  float a;
                  switch (cell) {
                     case CELL_FRAME -> {
                        float d = Math.min(Math.min(u, 1.0F - u), Math.min(v, 1.0F - v));
                        float inner = Math.abs(d - 0.24F);
                        a = (float)Math.exp(-(d * d) / 0.0016F) + 0.45F * (float)Math.exp(-(inner * inner) / 0.0006F) + 0.07F;
                     }
                     case CELL_RING -> {
                        float d = Math.abs(r - 0.42F);
                        a = (float)Math.exp(-(d * d) / 0.0012F) + 0.25F * (float)Math.exp(-(d * d) / 0.006F);
                     }
                     case CELL_GLOW -> a = r >= 0.5F ? 0.0F : (float)Math.pow(1.0F - r / 0.5F, 2.2F);
                     default -> a = (float)Math.exp(-(r * r) / 0.006F) + 0.3F * (float)Math.exp(-(r * r) / 0.03F);
                  }
                  img.setColorArgb(cell * 64 + x, y, (int)(MathHelper.clamp(a, 0.0F, 1.0F) * 255) << 24 | 0xFFFFFF);
               }
            }
         }
         orbAtlas = Identifier.of("voidcyan", "env/orbs");
         MinecraftClient.getInstance().getTextureManager().registerTexture(orbAtlas, new Smooth(img));
      }
      return orbAtlas;
   }

   private static boolean blocked(ClientWorld world, double x, double y, double z) {
      POS.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
      return !world.getBlockState(POS).getCollisionShape(world, POS).isEmpty();
   }

   private static boolean spawnOrb(int i, ClientWorld world, Vec3d around, float radius, boolean anywhere) {
      double ang = RNG.nextDouble() * Math.PI * 2;
      float reach = radius * 1.4F;
      // New orbs appear out at the edge while you move; when the effect starts they fill the whole area.
      double dist = anywhere ? 2.5 + Math.sqrt(RNG.nextDouble()) * (reach - 2.5) : reach * (0.65 + RNG.nextDouble() * 0.35);
      OX[i] = around.x + Math.cos(ang) * dist;
      OZ[i] = around.z + Math.sin(ang) * dist;
      OY[i] = around.y + 0.6 + RNG.nextDouble() * 8.0;
      for (int k = 0; k < 6 && blocked(world, OX[i], OY[i], OZ[i]); k++) OY[i] += 1.0;
      if (blocked(world, OX[i], OY[i], OZ[i])) return false;
      OVX[i] = (RNG.nextFloat() - 0.5F) * 0.7F;
      OVY[i] = (RNG.nextFloat() - 0.5F) * 0.2F;
      OVZ[i] = (RNG.nextFloat() - 0.5F) * 0.7F;
      OSIZE[i] = 0.22F + RNG.nextFloat() * 0.38F;
      OPHASE[i] = RNG.nextFloat() * 100.0F;
      OSPIN[i] = (0.4F + RNG.nextFloat() * 0.9F) * (RNG.nextBoolean() ? 1 : -1);
      OAGE[i] = 0.0F;
      float s = RNG.nextFloat();
      OSHAPE[i] = s < 0.5F ? 0 : s < 0.7F ? 1 : s < 0.85F ? 2 : 3;
      OCOLOR[i] = ORB_COLORS[RNG.nextInt(ORB_COLORS.length)];
      return true;
   }

   private static void renderOrbs(MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Camera camera, Vec3d cam,
                                  float dt, float time, float radius, int rate) {
      // Particles / s sets how many: ~42 at the default 30, up to 112 at 100
      int want = Math.min(ORB_MAX, 12 + rate);
      float reach = radius * 1.4F;
      int alive = 0;
      for (int i = 0; i < ORB_MAX; i++) {
         if (!ORB_ALIVE[i]) continue;
         double dx = OX[i] - around.x, dz = OZ[i] - around.z;
         if (dx * dx + dz * dz > reach * reach * 1.3 || Math.abs(OY[i] - around.y) > 18 || alive >= want) {
            ORB_ALIVE[i] = false;
            continue;
         }
         alive++;
      }
      boolean fill = ORB_ALIVE_COUNT == 0;
      // A few spawn attempts per frame so they fill in smoothly instead of all at once
      for (int i = 0, tries = 0; i < ORB_MAX && alive < want && tries < (fill ? ORB_MAX : 6); i++) {
         if (ORB_ALIVE[i]) continue;
         tries++;
         if (spawnOrb(i, world, around, radius, fill || alive < want / 2)) {
            ORB_ALIVE[i] = true;
            alive++;
         }
      }
      ORB_ALIVE_COUNT = alive;

      // Move
      for (int i = 0; i < ORB_MAX; i++) {
         if (!ORB_ALIVE[i]) continue;
         OAGE[i] += dt;
         float ph = OPHASE[i] + time * 0.3F;
         double nx = OX[i] + (OVX[i] + (float)Math.sin(ph) * 0.18F) * dt;
         double ny = OY[i] + (OVY[i] + (float)Math.cos(ph * 1.3F) * 0.12F) * dt;
         double nz = OZ[i] + (OVZ[i] + (float)Math.cos(ph * 0.7F) * 0.18F) * dt;
         if (blocked(world, nx, ny, nz)) {
            OVX[i] = -OVX[i];
            OVY[i] = -OVY[i];
            OVZ[i] = -OVZ[i];
         } else {
            OX[i] = nx;
            OY[i] = ny;
            OZ[i] = nz;
         }
      }

      VertexConsumer vc = consumers.getBuffer(RenderLayers.eyes(orbAtlas()));
      for (int i = 0; i < ORB_MAX; i++) {
         if (!ORB_ALIVE[i]) continue;
         float a = orbAlpha(i, cam);
         if (a <= 0.02F) continue;
         // Pops in with a little overshoot
         float t = Math.min(1.0F, OAGE[i] / 0.5F), u = t - 1.0F;
         float pop = 1.0F + 2.7F * u * u * u + 1.7F * u * u;
         float s = OSIZE[i] * pop;
         int col = 0xFF000000 | CosmeticTextures.shadeRgb(OCOLOR[i], a);
         int dim = 0xFF000000 | CosmeticTextures.shadeRgb(OCOLOR[i], a * 0.45F);
         double bob = Math.sin(time * 1.4 + OPHASE[i]) * 0.14;
         matrices.push();
         matrices.translate(OX[i] - cam.x, OY[i] - cam.y + bob, OZ[i] - cam.z);
         // Soft glow and core facing the camera
         matrices.push();
         matrices.multiply(camera.getRotation());
         cell(vc, matrices.peek(), s * 2.4F, s * 2.4F, CELL_GLOW, dim);
         cell(vc, matrices.peek(), s * 0.55F, s * 0.55F, CELL_CORE, col);
         matrices.pop();
         float spin = time * OSPIN[i] + OPHASE[i];
         matrices.multiply(Q.rotationYXZ(spin, spin * 0.6F, spin * 0.3F));
         switch (OSHAPE[i]) {
            case 1 -> box(vc, matrices, s * 0.42F, s * 0.85F, s * 0.42F, col); // crystal
            case 2 -> {
               // gyroscope: two crossed rings
               cell(vc, matrices.peek(), s, s, CELL_RING, col);
               matrices.multiply(Q.rotationY((float)Math.PI / 2));
               cell(vc, matrices.peek(), s, s, CELL_RING, col);
            }
            case 3 -> {
               // atom: three rings in different planes
               for (int k = 0; k < 3; k++) {
                  matrices.multiply(Q.rotationXYZ(1.05F, 0.6F, 0.0F));
                  cell(vc, matrices.peek(), s, s, CELL_RING, col);
               }
            }
            default -> box(vc, matrices, s * 0.6F, s * 0.6F, s * 0.6F, col);
         }
         matrices.pop();
      }
   }

   /** Glowing frame cube / prism: six frame faces (both windings so the far edges show through). */
   private static void box(VertexConsumer vc, MatrixStack matrices, float hx, float hy, float hz, int col) {
      float[][] faces = {
         {hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, hx, -hy, hz}, {-hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -hx, -hy, -hz},
         {-hx, hy, -hz, -hx, hy, hz, hx, hy, hz, hx, hy, -hz}, {-hx, -hy, hz, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz},
         {-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz}, {hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz}
      };
      MatrixStack.Entry e = matrices.peek();
      float u0 = CELL_FRAME * 0.25F, u1 = u0 + 0.25F;
      for (float[] f : faces) {
         float[][] uv = {{u0, 1}, {u0, 0}, {u1, 0}, {u1, 1}};
         for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < 4; k++) {
               int j = pass == 0 ? k : 3 - k;
               vc.vertex(e, f[j * 3], f[j * 3 + 1], f[j * 3 + 2]).color(col).texture(uv[j][0], uv[j][1])
                  .overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0.0F, 1.0F, 0.0F);
            }
         }
      }
   }

   /** One atlas cell as a double-sided square in the local XY plane. */
   private static void cell(VertexConsumer vc, MatrixStack.Entry e, float hw, float hh, int cell, int col) {
      float u0 = cell * 0.25F, u1 = u0 + 0.25F;
      float[][] c = {{-hw, -hh, u0, 1}, {hw, -hh, u1, 1}, {hw, hh, u1, 0}, {-hw, hh, u0, 0}};
      for (int pass = 0; pass < 2; pass++) {
         for (int k = 0; k < 4; k++) {
            float[] v = c[pass == 0 ? k : 3 - k];
            vc.vertex(e, v[0], v[1], 0.0F).color(col).texture(v[2], v[3])
               .overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0.0F, 0.0F, 1.0F);
         }
      }
   }

   private static float orbAlpha(int i, Vec3d cam) {
      double cx = OX[i] - cam.x, cy = OY[i] - cam.y, cz = OZ[i] - cam.z;
      float near = (float)MathHelper.clamp((Math.sqrt(cx * cx + cy * cy + cz * cz) - 1.0) / 1.5, 0.0, 1.0);
      return Math.min(1.0F, OAGE[i] * 2.0F) * near;
   }

   // ---- ground cover: a snow blanket (Winter) and fallen leaves (Autumn Woods) around the player ----

   private static int gR, gCX = Integer.MIN_VALUE, gCY, gCZ, gCount, gWaterCount;
   private static long gBuiltAt;
   private static int gType = -1;
   private static int[] gTop = new int[0], gLight = new int[0];
   private static int[] gX = new int[0], gZ = new int[0];
   private static int[] gwX = new int[0], gwY = new int[0], gwZ = new int[0], gwLight = new int[0];
   /** Per column: drift factor (fixed) and this frame's snow depth. */
   private static float[] gDrift = new float[0], gDepth = new float[0];

   private static int gIndex(int x, int z) {
      int ix = x - gCX + gR, iz = z - gCZ + gR, w = gR * 2 + 1;
      return ix < 0 || iz < 0 || ix >= w || iz >= w ? -1 : iz * w + ix;
   }

   /** Ground height per column around (cx, cz) (MIN_VALUE where nothing goes), plus still water surfaces. */
   private static void buildGround(ClientWorld world, int cx, int cy, int cz, int r) {
      gR = r;
      gCX = cx;
      gCY = cy;
      gCZ = cz;
      int w = r * 2 + 1;
      if (gTop.length < w * w) {
         gTop = new int[w * w];
         gLight = new int[w * w];
         gX = new int[w * w];
         gZ = new int[w * w];
         gwX = new int[w * w];
         gwY = new int[w * w];
         gwZ = new int[w * w];
         gwLight = new int[w * w];
         gDrift = new float[w * w];
         gDepth = new float[w * w];
      }
      java.util.Arrays.fill(gTop, 0, w * w, Integer.MIN_VALUE);
      gCount = 0;
      gWaterCount = 0;
      BlockPos.Mutable p = new BlockPos.Mutable();
      for (int x = cx - r; x <= cx + r; x++) {
         for (int z = cz - r; z <= cz + r; z++) {
            int dx = x - cx, dz = z - cz;
            if (dx * dx + dz * dz > r * r) continue;
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - cy) > 16) continue;
            p.set(x, top - 1, z);
            if (world.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
               p.set(x, top, z);
               if (world.getBlockState(p).isAir()) {
                  gwX[gWaterCount] = x;
                  gwY[gWaterCount] = top - 1;
                  gwZ[gWaterCount] = z;
                  gwLight[gWaterCount] = WorldRenderer.getLightmapCoordinates(world, p);
                  gWaterCount++;
               }
               continue;
            }
            if (!world.getBlockState(p).isSideSolidFullSquare(world, p, Direction.UP)) continue;
            p.set(x, top, z);
            net.minecraft.block.BlockState at = world.getBlockState(p);
            if (!at.isAir() && !at.isReplaceable() || !world.getFluidState(p).isEmpty()) continue;
            int i = gIndex(x, z);
            gTop[i] = top;
            gDrift[i] = 0.65F + 0.7F * pnoise(x * 0.17F, z * 0.17F, 1 << 20);
            gLight[i] = WorldRenderer.getLightmapCoordinates(world, p);
            gX[gCount] = x;
            gZ[gCount] = z;
            gCount++;
         }
      }
   }

   private static void ensureGround(ClientWorld world, Vec3d around, int type, int r) {
      int bx = MathHelper.floor(around.x), by = MathHelper.floor(around.y), bz = MathHelper.floor(around.z);
      long now = System.currentTimeMillis();
      if (type != gType || r != gR || bx != gCX || bz != gCZ || Math.abs(by - gCY) > 1 || now - gBuiltAt > 2000L) {
         gType = type;
         gBuiltAt = now;
         buildGround(world, bx, by, bz, r);
      }
   }

   // ---- snow ----

   private static Identifier snowTex;

   /** Value noise that repeats every `period` cells, so the texture tiles without seams. */
   private static float pnoise(float x, float y, int period) {
      int ix = (int)Math.floor(x), iy = (int)Math.floor(y);
      float fx = x - ix, fy = y - iy;
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      int x0 = Math.floorMod(ix, period), x1 = Math.floorMod(ix + 1, period), y0 = Math.floorMod(iy, period), y1 = Math.floorMod(iy + 1, period);
      float a = (hash(x0, y0) & 0xFFFF) / 65535.0F, b = (hash(x1, y0) & 0xFFFF) / 65535.0F;
      float c = (hash(x0, y1) & 0xFFFF) / 65535.0F, d = (hash(x1, y1) & 0xFFFF) / 65535.0F;
      return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
   }

   /** Fine-grained snow: soft blue-gray shading, a little grain and a few bright crystals. One tile spans 2x2 blocks. */
   private static Identifier snowTexture() {
      if (snowTex == null) {
         int n = 128;
         NativeImage img = new NativeImage(n, n, true);
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float soft = pnoise(x / 16.0F, y / 16.0F, 8) * 0.6F + pnoise(x / 8.0F, y / 8.0F, 16) * 0.4F;
               float grain = pnoise(x / 2.0F, y / 2.0F, 64);
               float k = 0.9F + 0.1F * soft - (grain > 0.78F ? (grain - 0.78F) * 0.35F : 0.0F);
               int col = CosmeticTextures.mixRgb(0xD3DDEA, 0xFBFCFE, k * 1.0F - 0.0F);
               if ((hash(x * 7 + 1, y * 13 + 5) & 0x3FF) < 3) col = 0xFFFFFF;
               img.setColorArgb(x, y, 0xFF000000 | col);
            }
         }
         snowTex = Identifier.of("voidcyan", "env/snow");
         MinecraftClient.getInstance().getTextureManager().registerTexture(snowTex, new Smooth(img));
      }
      return snowTex;
   }

   private static final float SNOW_DEPTH = 0.3F;

   /** Snow depth for every column this frame: ~0.2-0.4 in soft drifts, thinning out toward the edge of the area. */
   private static void updateDepths(Vec3d around, int r) {
      for (int k = 0; k < gCount; k++) {
         int x = gX[k], z = gZ[k], i = gIndex(x, z);
         double dx = x + 0.5 - around.x, dz = z + 0.5 - around.z;
         double d = Math.sqrt(dx * dx + dz * dz);
         gDepth[i] = SNOW_DEPTH * gDrift[i] * (float)MathHelper.clamp((r - d) / (r * 0.3), 0.0, 1.0);
      }
   }

   /** Snow surface height at a block corner: averaged over the columns at the same ground level, so drifts flow smoothly. */
   private static float cornerHeight(int cx, int cz, int top, Vec3d around, int r) {
      float sum = 0;
      int n = 0;
      for (int ox = -1; ox <= 0; ox++) {
         for (int oz = -1; oz <= 0; oz++) {
            int i = gIndex(cx + ox, cz + oz);
            if (i >= 0 && gTop[i] == top) {
               sum += gDepth[i];
               n++;
            }
         }
      }
      return top + (n == 0 ? 0.0F : sum / n);
   }

   private static void snowVertex(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz) {
      vc.vertex(e, x, y, z).color(0xFFFFFFFF).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
   }

   private static void renderSnowCover(MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Camera camera, Vec3d cam, float radius, float time) {
      int r = (int)MathHelper.clamp(radius * 2.0F, 16.0F, 40.0F);
      ensureGround(world, around, WINTER, r);
      updateDepths(around, r);
      float yaw = (float)Math.toRadians(camera.getYaw());
      float fx = -(float)Math.sin(yaw), fz = (float)Math.cos(yaw);
      if (gCount > 0) {
         VertexConsumer vc = consumers.getBuffer(RenderLayers.entityCutout(snowTexture()));
         MatrixStack.Entry e = matrices.peek();
         int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
         BlockPos.Mutable p = new BlockPos.Mutable();
         float px = 0.5F / 128.0F;
         for (int k = 0; k < gCount; k++) {
            int x = gX[k], z = gZ[k];
            double ox = x + 0.5 - cam.x, oz = z + 0.5 - cam.z;
            if (ox * ox + oz * oz > 6.0 && ox * fx + oz * fz < -2.0) continue;
            int i = gIndex(x, z);
            int top = gTop[i];
            if (gDepth[i] < 0.01F) continue;
            int light = gLight[i];
            float h00 = cornerHeight(x, z, top, around, r), h10 = cornerHeight(x + 1, z, top, around, r);
            float h01 = cornerHeight(x, z + 1, top, around, r), h11 = cornerHeight(x + 1, z + 1, top, around, r);
            float x0 = (float)(x - cam.x), x1 = x0 + 1.0F, z0 = (float)(z - cam.z), z1 = z0 + 1.0F;
            // This column's half of the 2x2 texture tile
            float u0 = (x & 1) * 0.5F + px, u1 = (x & 1) * 0.5F + 0.5F - px, v0 = (z & 1) * 0.5F + px, v1 = (z & 1) * 0.5F + 0.5F - px;
            float nx = (h00 + h01 - h10 - h11) * 0.5F, nz = (h00 + h10 - h01 - h11) * 0.5F;
            float nl = (float)Math.sqrt(nx * nx + 1.0F + nz * nz);
            nx /= nl;
            nz /= nl;
            float ny = 1.0F / nl;
            float cy = (float)cam.y;
            snowVertex(vc, e, x0, h00 - cy, z0, u0, v0, light, nx, ny, nz);
            snowVertex(vc, e, x0, h01 - cy, z1, u0, v1, light, nx, ny, nz);
            snowVertex(vc, e, x1, h11 - cy, z1, u1, v1, light, nx, ny, nz);
            snowVertex(vc, e, x1, h10 - cy, z0, u1, v0, light, nx, ny, nz);
            // Edges where the ground drops away (or water starts): the snow shows its thickness there
            for (int[] d : dirs) {
               int ni = gIndex(x + d[0], z + d[1]);
               if (ni >= 0 && gTop[ni] != Integer.MIN_VALUE) {
                  if (gTop[ni] >= top) continue;
               } else {
                  p.set(x + d[0], top, z + d[1]);
                  if (!world.getBlockState(p).getCollisionShape(world, p).isEmpty()) continue;
               }
               float ha, hb, ax, az, bx, bz;
               if (d[0] > 0) {
                  ax = x1; az = z0; bx = x1; bz = z1; ha = h10; hb = h11;
               } else if (d[0] < 0) {
                  ax = x0; az = z1; bx = x0; bz = z0; ha = h01; hb = h00;
               } else if (d[1] > 0) {
                  ax = x1; az = z1; bx = x0; bz = z1; ha = h11; hb = h01;
               } else {
                  ax = x0; az = z0; bx = x1; bz = z0; ha = h00; hb = h10;
               }
               float yb = top - cy;
               if (ha - top < 0.01F && hb - top < 0.01F) continue;
               snowVertex(vc, e, ax, ha - cy, az, u0, v0, light, d[0], 0, d[1]);
               snowVertex(vc, e, bx, hb - cy, bz, u1, v0, light, d[0], 0, d[1]);
               snowVertex(vc, e, bx, yb, bz, u1, v0 + 0.15F, light, d[0], 0, d[1]);
               snowVertex(vc, e, ax, yb, az, u0, v0 + 0.15F, light, d[0], 0, d[1]);
            }
         }
      }
      renderIce(matrices, consumers, cam, fx, fz);
      renderGlints(matrices, consumers, camera, cam, around, r, time);
   }

   /** Still water near you freezes over (a sheet of ice just under the surface). */
   private static void renderIce(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d cam, float fx, float fz) {
      if (gWaterCount == 0) return;
      net.minecraft.client.texture.Sprite ice = MinecraftClient.getInstance().getBakedModelManager().getBlockModels()
         .getModelParticleSprite(net.minecraft.block.Blocks.ICE.getDefaultState());
      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(ice.getAtlasId()));
      MatrixStack.Entry e = matrices.peek();
      float u0 = ice.getMinU(), u1 = ice.getMaxU(), v0 = ice.getMinV(), v1 = ice.getMaxV();
      for (int k = 0; k < gWaterCount; k++) {
         double ox = gwX[k] + 0.5 - cam.x, oz = gwZ[k] + 0.5 - cam.z;
         if (ox * ox + oz * oz > 6.0 && ox * fx + oz * fz < -2.0) continue;
         float x0 = (float)(gwX[k] - cam.x), x1 = x0 + 1.0F, z0 = (float)(gwZ[k] - cam.z), z1 = z0 + 1.0F;
         float y = (float)(gwY[k] + 0.9 - cam.y);
         int light = gwLight[k];
         int c = 0xF0F4FAFF;
         vc.vertex(e, x0, y, z0).color(c).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
         vc.vertex(e, x0, y, z1).color(c).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
         vc.vertex(e, x1, y, z1).color(c).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
         vc.vertex(e, x1, y, z0).color(c).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      }
   }

   /** Tiny ice crystals that catch the light: each twinkles briefly as you move or turn. */
   private static void renderGlints(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, Vec3d cam, Vec3d around, int r, float time) {
      if (gCount == 0) return;
      VertexConsumer vc = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.glow()));
      float look = (float)Math.toRadians(camera.getYaw()) * 3.0F + (float)Math.toRadians(camera.getPitch()) * 2.0F;
      for (int k = 0; k < gCount; k++) {
         int x = gX[k], z = gZ[k];
         double ox = x + 0.5 - cam.x, oz = z + 0.5 - cam.z;
         double d2 = ox * ox + oz * oz;
         if (d2 > 144.0) continue;
         int top = gTop[gIndex(x, z)];
         for (int n = 0; n < 2; n++) {
            int h = hash(x * 31 + n * 7, z * 17 - n * 3);
            float phase = (h & 0xFFFF) / 65535.0F * 40.0F;
            float b = (float)Math.pow(Math.max(0.0, Math.sin(time * 1.7F + phase + look + (float)(cam.x + cam.z) * 0.9F)), 30.0);
            if (b < 0.05F) continue;
            float gx = (float)(x + ((h >>> 16) & 0xFF) / 255.0F - cam.x), gz = (float)(z + ((h >>> 24) & 0xFF) / 255.0F - cam.z);
            float gy = (float)(top + gDepth[gIndex(x, z)] + 0.01 - cam.y);
            matrices.push();
            matrices.translate(gx, gy, gz);
            matrices.multiply(camera.getRotation());
            int v = (int)(b * 255);
            GlowShapes.quad(vc, matrices.peek(), 0.045F, 0.045F, 0xFF000000 | v << 16 | v << 8 | v, GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      }
   }

   private static final int[] LEAF_TINTS = {0xFFFFFF, 0xFFE0B0, 0xF0B890, 0xD8A878, 0xFFC8A0, 0xC89070};

   private static long leafHash(int x, int z, int k) {
      long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ k * 0x165667B19E3779F9L;
      h ^= h >>> 29;
      h *= 0xBF58476D1CE4E5B9L;
      return h ^ h >>> 32;
   }

   private static float leafF(long h, int shift) {
      return (h >>> shift & 0xFFFF) / 65535.0F;
   }

   /** Fallen leaves scattered over the ground around you (on top of the leaf-litter blocks further out). */
   private static void renderFallenLeaves(MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Camera camera, Vec3d cam, float radius) {
      int r = (int)MathHelper.clamp(radius * 1.6F, 12.0F, 32.0F);
      ensureGround(world, around, AUTUMN_WOODS, r);
      if (gCount == 0) return;
      EnvTextures.ensure();
      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityCutoutNoCull(EnvTextures.MAPLE));
      MatrixStack.Entry e = matrices.peek();
      float yaw = (float)Math.toRadians(camera.getYaw());
      float fx = -(float)Math.sin(yaw), fz = (float)Math.cos(yaw);
      float rr = r * r;
      for (int k = 0; k < gCount; k++) {
         int x = gX[k], z = gZ[k];
         double ox = x + 0.5 - cam.x, oz = z + 0.5 - cam.z;
         if (ox * ox + oz * oz > 6.0 && ox * fx + oz * fz < -2.0) continue;
         double ax = x + 0.5 - around.x, az = z + 0.5 - around.z;
         float edge = (float)MathHelper.clamp((rr - (ax * ax + az * az)) / (rr * 0.25), 0.0, 1.0);
         int i = gIndex(x, z);
         int light = gLight[i];
         float base = (float)(gTop[i] - cam.y);
         long h0 = leafHash(x, z, 0);
         int count = 2 + (int)(leafF(h0, 0) * 3.0F);
         for (int n = 0; n < count; n++) {
            long h = leafHash(x, z, n + 1);
            if (leafF(h, 48) > edge) continue;
            float cx = (float)(x + 0.1 + leafF(h, 0) * 0.8 - cam.x), cz = (float)(z + 0.1 + leafF(h, 16) * 0.8 - cam.z);
            float s = 0.14F + leafF(h, 32) * 0.12F;
            float rot = leafF(h, 40) * 6.2832F;
            float cs = (float)Math.cos(rot) * s, sn = (float)Math.sin(rot) * s;
            float y = base + 0.012F + n * 0.003F;
            int col = 0xFF000000 | LEAF_TINTS[(int)(leafF(h, 24) * LEAF_TINTS.length) % LEAF_TINTS.length];
            vc.vertex(e, cx - cs + sn, y, cz - sn - cs).color(col).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
            vc.vertex(e, cx - cs - sn, y, cz - sn + cs).color(col).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
            vc.vertex(e, cx + cs - sn, y, cz + sn + cs).color(col).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
            vc.vertex(e, cx + cs + sn, y, cz + sn - cs).color(col).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
         }
      }
   }

   /** Rainy Day: a low gray-blue fog, like a storm rolling in. Null to keep vanilla's color. */
   public static org.joml.Vector4f fogColor(Camera camera, org.joml.Vector4f vanilla) {
      if (active != RAINY || camera.getSubmersionType() != net.minecraft.block.enums.CameraSubmersionType.NONE) return null;
      return new org.joml.Vector4f(0.22F, 0.25F, 0.30F, vanilla.w);
   }

   // ---- motes: fireflies at night, golden pollen over the sunflower field ----

   private static final int M_MAX = 90;
   private static final double[] MX = new double[M_MAX], MY = new double[M_MAX], MZ = new double[M_MAX];
   private static final float[] MPH = new float[M_MAX], MAGE = new float[M_MAX];
   private static final boolean[] M_ALIVE = new boolean[M_MAX];

   private static void renderMotes(boolean fireflies, MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Camera camera, Vec3d cam,
                                   float dt, float time, float radius, int rate) {
      int want = fireflies ? Math.min(M_MAX, 25 + rate * 65 / 100) : Math.min(M_MAX, 12 + rate * 30 / 100);
      int alive = 0;
      for (int i = 0; i < M_MAX; i++) {
         if (!M_ALIVE[i]) continue;
         double dx = MX[i] - around.x, dz = MZ[i] - around.z;
         if (dx * dx + dz * dz > radius * radius * 1.6 || Math.abs(MY[i] - around.y) > 10 || alive >= want) M_ALIVE[i] = false;
         else alive++;
      }
      for (int i = 0; i < M_MAX && alive < want; i++) {
         if (M_ALIVE[i]) continue;
         double ang = RNG.nextDouble() * Math.PI * 2, dist = Math.sqrt(RNG.nextDouble()) * radius;
         MX[i] = around.x + Math.cos(ang) * dist;
         MZ[i] = around.z + Math.sin(ang) * dist;
         MY[i] = around.y + 0.2 + RNG.nextDouble() * 2.4;
         for (int k = 0; k < 4 && blocked(world, MX[i], MY[i], MZ[i]); k++) MY[i] += 1.0;
         if (blocked(world, MX[i], MY[i], MZ[i])) continue;
         MPH[i] = RNG.nextFloat() * 100.0F;
         MAGE[i] = 0.0F;
         M_ALIVE[i] = true;
         alive++;
      }
      VertexConsumer glow = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.glow()));
      int rgb = fireflies ? 0xD6FF5A : 0xFFD866;
      for (int i = 0; i < M_MAX; i++) {
         if (!M_ALIVE[i]) continue;
         MAGE[i] += dt;
         float ph = MPH[i] + time * (fireflies ? 0.6F : 0.35F);
         double nx = MX[i] + Math.sin(ph * 1.7) * 0.35 * dt, ny = MY[i] + Math.cos(ph * 1.1) * 0.18 * dt, nz = MZ[i] + Math.cos(ph * 1.3) * 0.35 * dt;
         if (!blocked(world, nx, ny, nz)) {
            MX[i] = nx;
            MY[i] = ny;
            MZ[i] = nz;
         }
         float blink = fireflies ? (float)Math.pow(Math.max(0.0, Math.sin(time * 1.3 + MPH[i])), 2.0) : 0.65F;
         float a = blink * Math.min(1.0F, MAGE[i]);
         if (a < 0.02F) continue;
         matrices.push();
         matrices.translate(MX[i] - cam.x, MY[i] - cam.y, MZ[i] - cam.z);
         matrices.multiply(camera.getRotation());
         float s = fireflies ? 0.16F : 0.08F;
         GlowShapes.quad(glow, matrices.peek(), s, s, 0xFF000000 | CosmeticTextures.shadeRgb(rgb, a), GlowShapes.FULL_BRIGHT);
         GlowShapes.quad(glow, matrices.peek(), s * 0.3F, s * 0.3F, 0xFF000000 | CosmeticTextures.shadeRgb(0xFFFFFF, a), GlowShapes.FULL_BRIGHT);
         matrices.pop();
      }
   }

   // ---- puddles + ripples (Rainy Day) ----

   private record Puddle(double x, double y, double z, float size, float rot) {
   }

   private static final List<Puddle> PUDDLES = new ArrayList<>();
   private static int puddleCenterX = Integer.MIN_VALUE, puddleCenterY, puddleCenterZ;
   private static long puddleBuiltAt;
   private static final int RIP_MAX = 192;
   /** Still water surfaces near you (x, surface y, z): raindrops ripple them too. */
   private static final List<double[]> WATER = new ArrayList<>();
   private static final double[] RX = new double[RIP_MAX], RY = new double[RIP_MAX], RZ = new double[RIP_MAX];
   private static final float[] RAGE = new float[RIP_MAX];
   private static final boolean[] R_ALIVE = new boolean[RIP_MAX];
   /** Ripple is on open water (drawn additive: it must not write depth over the water surface). */
   private static final boolean[] R_WATER = new boolean[RIP_MAX];
   private static float ripAcc;
   private static Identifier puddleTex;

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_puddle", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static Identifier puddleTexture() {
      if (puddleTex == null) {
         // Wet patch: dark, see-through water with a soft edge and a pale sky reflection, 3x3 supersampled.
         NativeImage img = new NativeImage(128, 128, true);
         for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
               float ar = 0, rr = 0, gg = 0, bb = 0;
               for (int sy = 0; sy < 3; sy++) {
                  for (int sx = 0; sx < 3; sx++) {
                     float dx = (x + (sx + 0.5F) / 3.0F) / 64.0F - 1.0F, dy = (y + (sy + 0.5F) / 3.0F) / 64.0F - 1.0F;
                     float r = (float)Math.sqrt(dx * dx + dy * dy);
                     double ang = Math.atan2(dy, dx);
                     float edge = 0.84F + 0.07F * (float)Math.sin(ang * 3.0 + 1.3) + 0.04F * (float)Math.sin(ang * 5.0 + 0.4);
                     if (r >= edge) continue;
                     float t = r / edge;
                     // Fades in over the outer quarter, with a slightly darker wet ring near the edge
                     float a = 0.5F * Math.min(1.0F, (1.0F - t) / 0.2F) + (t > 0.82F && t < 0.95F ? 0.15F : 0.0F);
                     // Sky reflection: a wide pale band plus a brighter glint, like a wet road at night
                     float streak = (float)Math.exp(-Math.pow((dx * 0.55F + dy + 0.15F) * 1.8F, 2.0));
                     float glint = (float)Math.exp(-Math.pow((dx * 0.55F + dy + 0.2F) * 6.0F, 2.0));
                     int col = CosmeticTextures.mixRgb(0x323B46, 0xD2DEEA, Math.min(1.0F, streak * 0.75F + glint * 0.5F));
                     float al = Math.min(1.0F, a + streak * 0.3F + glint * 0.2F);
                     ar += al;
                     rr += (col >> 16 & 255) * al;
                     gg += (col >> 8 & 255) * al;
                     bb += (col & 255) * al;
                  }
               }
               img.setColorArgb(x, y, ar <= 0.0F ? 0 : (int)(ar / 9.0F * 255) << 24 | (int)(rr / ar) << 16 | (int)(gg / ar) << 8 | (int)(bb / ar));
            }
         }
         puddleTex = Identifier.of("voidcyan", "env/puddle");
         MinecraftClient.getInstance().getTextureManager().registerTexture(puddleTex, new Smooth(img));
      }
      return puddleTex;
   }

   /** Flat square on the ground, both windings, both lit as facing up (so it is not shaded like an underside). */
   private static void flat(VertexConsumer vc, MatrixStack.Entry e, float h, int argb, int light) {
      float[][] c = {{-h, -h, 0, 0}, {-h, h, 0, 1}, {h, h, 1, 1}, {h, -h, 1, 0}};
      for (int pass = 0; pass < 2; pass++) {
         for (int k = 0; k < 4; k++) {
            float[] v = c[pass == 0 ? k : 3 - k];
            vc.vertex(e, v[0], 0.0F, v[1]).color(argb).texture(v[2], v[3]).overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV).light(light).normal(e, 0.0F, 1.0F, 0.0F);
         }
      }
   }

   private static void buildPuddles(ClientWorld world, Vec3d around, float radius) {
      PUDDLES.clear();
      WATER.clear();
      int cx = MathHelper.floor(around.x), cz = MathHelper.floor(around.z);
      int r = (int)Math.max(8, Math.min(24, radius + 2));
      BlockPos.Mutable p = new BlockPos.Mutable();
      for (int x = cx - r; x <= cx + r; x++) {
         for (int z = cz - r; z <= cz + r; z++) {
            int h = hash(x * 3 + 7, z * 5 - 11);
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - around.y) > 10) continue;
            p.set(x, top - 1, z);
            if (world.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
               float level = world.getFluidState(p).getHeight(world, p);
               WATER.add(new double[]{x, top - 1 + Math.max(0.1F, level) + 0.01, z});
               continue;
            }
            if ((h & 0xFF) > 44) continue;
            p.set(x, top - 1, z);
            if (!world.getBlockState(p).isSideSolidFullSquare(world, p, Direction.UP) || !world.getFluidState(p.up()).isEmpty()) continue;
            float size = 0.45F + ((h >>> 8) & 0xFF) / 255.0F * 0.7F;
            float ox = (((h >>> 16) & 0xF) / 15.0F - 0.5F) * 0.5F, oz = (((h >>> 20) & 0xF) / 15.0F - 0.5F) * 0.5F;
            PUDDLES.add(new Puddle(x + 0.5 + ox, top + 0.012, z + 0.5 + oz, size, ((h >>> 24) & 0xFF) / 255.0F * 6.28F));
         }
      }
   }

   private static void renderPuddles(MatrixStack matrices, VertexConsumerProvider consumers, ClientWorld world, Vec3d around, Vec3d cam, float dt, float time, float radius) {
      int bx = MathHelper.floor(around.x), by = MathHelper.floor(around.y), bz = MathHelper.floor(around.z);
      long now = System.currentTimeMillis();
      if (Math.abs(bx - puddleCenterX) > 1 || Math.abs(bz - puddleCenterZ) > 1 || by != puddleCenterY || now - puddleBuiltAt > 3000L) {
         puddleCenterX = bx;
         puddleCenterY = by;
         puddleCenterZ = bz;
         puddleBuiltAt = now;
         buildPuddles(world, around, radius);
      }
      if (PUDDLES.isEmpty() && WATER.isEmpty()) return;
      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(puddleTexture()));
      for (Puddle pd : PUDDLES) {
         POS.set(MathHelper.floor(pd.x()), MathHelper.floor(pd.y()), MathHelper.floor(pd.z()));
         int light = WorldRenderer.getLightmapCoordinates(world, POS);
         matrices.push();
         matrices.translate(pd.x() - cam.x, pd.y() - cam.y, pd.z() - cam.z);
         matrices.multiply(Q.rotationY(pd.rot()));
         flat(vc, matrices.peek(), pd.size(), 0xFFFFFFFF, light);
         matrices.pop();
      }
      // Raindrops hitting the puddles and every bit of water nearby.
      ripAcc += dt * Math.min(140.0F, PUDDLES.size() * 0.9F + WATER.size() * 0.45F);
      while (ripAcc >= 1.0F) {
         ripAcc -= 1.0F;
         for (int i = 0; i < RIP_MAX; i++) {
            if (R_ALIVE[i]) continue;
            int pick = RNG.nextInt(PUDDLES.size() + WATER.size());
            if (pick < PUDDLES.size()) {
               Puddle pd = PUDDLES.get(pick);
               double ang = RNG.nextDouble() * Math.PI * 2, d = RNG.nextDouble() * pd.size() * 0.6;
               RX[i] = pd.x() + Math.cos(ang) * d;
               RY[i] = pd.y() + 0.004;
               RZ[i] = pd.z() + Math.sin(ang) * d;
               R_WATER[i] = false;
            } else {
               double[] w = WATER.get(pick - PUDDLES.size());
               RX[i] = w[0] + 0.1 + RNG.nextDouble() * 0.8;
               RY[i] = w[1];
               RZ[i] = w[2] + 0.1 + RNG.nextDouble() * 0.8;
               R_WATER[i] = true;
            }
            RAGE[i] = 0.0F;
            R_ALIVE[i] = true;
            break;
         }
      }
      for (int i = 0; i < RIP_MAX; i++) {
         if (!R_ALIVE[i]) continue;
         RAGE[i] += dt;
         if (RAGE[i] > 0.7F) R_ALIVE[i] = false;
      }
      // Puddle ripples (translucent), then water ripples (additive): one pass each, since switching layers ends a buffer.
      for (int pass = 0; pass < 2; pass++) {
         boolean water = pass == 1;
         VertexConsumer rip = consumers.getBuffer(water ? RenderLayers.eyes(CosmeticTextures.halo(0)) : RenderLayers.entityTranslucent(CosmeticTextures.halo(0)));
         for (int i = 0; i < RIP_MAX; i++) {
            if (!R_ALIVE[i] || R_WATER[i] != water) continue;
            float t = RAGE[i] / 0.7F;
            float s = 0.05F + t * 0.3F;
            POS.set(MathHelper.floor(RX[i]), MathHelper.floor(RY[i]), MathHelper.floor(RZ[i]));
            int light = WorldRenderer.getLightmapCoordinates(world, POS);
            int col;
            if (water) {
               int v = (int)((1.0F - t) * 70);
               col = 0xFF000000 | v << 16 | (v + 6) << 8 | (v + 12);
            } else {
               col = (int)((1.0F - t) * 150) << 24 | 0xDDE8F4;
            }
            matrices.push();
            matrices.translate(RX[i] - cam.x, RY[i] - cam.y, RZ[i] - cam.z);
            flat(rip, matrices.peek(), s, col, water ? GlowShapes.FULL_BRIGHT : light);
            matrices.pop();
         }
      }
   }
}
