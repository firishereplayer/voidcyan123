package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Flower Field: covers the ground around you in a meadow of swaying grass and flowers (client only, nothing is placed).
 * Toggling it makes the meadow pop up out of the ground in a wave from you; new ground pops in as you walk,
 * and the grass bends away from players walking through it.
 */
public final class FlowerField {
   public static final String[] STYLES = {"Meadow", "Sunflowers", "Mixed"};
   public static boolean enabled = false;
   public static int radius = 18;
   public static int density = 2;
   public static int flowerChance = 40;
   public static int style = 0;
   public static boolean everywhere = true;

   private static final int ATLAS_W = 512, ATLAS_H = 256;
   private static Identifier atlas;
   /** Fade for the whole field: 1 while on; on turn-off it runs a shrink wave and then stops drawing. */
   private static long turnedOffAt = -1L;
   private static boolean drawing;

   // Column cache around the player
   private static int cacheX = Integer.MIN_VALUE, cacheY, cacheZ, cacheR;
   private static long cacheAt;
   private static int[] colX = new int[0], colY = new int[0], colZ = new int[0], colTint = new int[0], colLight = new int[0];
   private static int colCount;
   private static final Map<Long, Long> BORN = new HashMap<>();
   private static long enabledAt = 0L;
   /** The meadow grows / clears as a ring spreading out from where you toggled it, at this many blocks per second. */
   private static final float RING_SPEED = 11.0F;
   private static double ringX, ringY, ringZ;

   private FlowerField() {
   }

   public static void toggle() {
      setEnabled(!enabled);
   }

   public static void setEnabled(boolean on) {
      if (on == enabled) return;
      enabled = on;
      if (on) Drugs.enabled = true;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) {
         ringX = mc.player.getX();
         ringY = mc.player.getY();
         ringZ = mc.player.getZ();
      }
      if (on) {
         enabledAt = System.currentTimeMillis();
         turnedOffAt = -1L;
         BORN.clear();
         cacheX = Integer.MIN_VALUE;
      } else {
         turnedOffAt = System.currentTimeMillis();
      }
   }

   // ---- texture atlas: 4 grass tufts (128px, colored, lightly tinted by the biome), 8 flower heads (64px), a stem ----

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_flower_field", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static final int[] COSMOS = {0xFFFFFF, 0xF9B8D0, 0xF27BAE, 0xD9327E, 0xE8442E, 0xF5D33C, 0x000000, 0xB98AF0};
   private static final int SUNFLOWER = 6;

   private static Identifier atlas() {
      if (atlas == null) {
         NativeImage img = new NativeImage(ATLAS_W, ATLAS_H, true);
         for (int y = 0; y < ATLAS_H; y++) for (int x = 0; x < ATLAS_W; x++) img.setColorArgb(x, y, 0);
         for (int t = 0; t < 4; t++) paintTuft(img, t * 128, 0, 128, t);
         for (int f = 0; f < 8; f++) paintFlower(img, f * 64, 128, 64, f);
         paintStem(img, 0, 192, 64);
         atlas = Identifier.of("voidcyan", "env/flower_field");
         MinecraftClient.getInstance().getTextureManager().registerTexture(atlas, new Smooth(img));
      }
      return atlas;
   }

   private static float hashF(long seed) {
      seed = (seed ^ (seed >>> 33)) * 0xff51afd7ed558ccdL;
      seed = (seed ^ (seed >>> 33)) * 0xc4ceb9fe1a85ec53L;
      seed ^= seed >>> 33;
      return (seed & 0xFFFFFF) / (float)0x1000000;
   }

   private static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t) << 16
         | (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t) << 8
         | (int)((a & 255) + ((b & 255) - (a & 255)) * t);
   }

   private interface Shader {
      int sample(float x, float y);
   }

   /** 3x3 supersampled paint into a cell; x, y in 0..1 with y = 0 at the top. */
   private static void paint(NativeImage img, int ox, int oy, int size, Shader s) {
      for (int py = 0; py < size; py++) {
         for (int px = 0; px < size; px++) {
            long r = 0, g = 0, b = 0, a = 0;
            for (int sy = 0; sy < 3; sy++) {
               for (int sx = 0; sx < 3; sx++) {
                  int c = s.sample((px + (sx + 0.5F) / 3.0F) / size, (py + (sy + 0.5F) / 3.0F) / size);
                  int al = c >>> 24;
                  if (al == 0) continue;
                  r += (long)(c >> 16 & 255) * al;
                  g += (long)(c >> 8 & 255) * al;
                  b += (long)(c & 255) * al;
                  a += al;
               }
            }
            img.setColorArgb(ox + px, oy + py, a == 0 ? 0 : (int)(a / 9) << 24 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a));
         }
      }
   }

   private static void paintTuft(NativeImage img, int ox, int oy, int size, int variant) {
      int blades = 15 + variant * 2;
      float[] bx = new float[blades], tx = new float[blades], th = new float[blades], bend = new float[blades], wid = new float[blades], tone = new float[blades];
      for (int i = 0; i < blades; i++) {
         long seed = variant * 131L + i * 7919L;
         bx[i] = 0.3F + hashF(seed) * 0.4F;
         tx[i] = 0.04F + hashF(seed + 1) * 0.92F;
         th[i] = 0.4F + hashF(seed + 2) * 0.58F;
         bend[i] = (hashF(seed + 3) - 0.5F) * 0.3F;
         wid[i] = 0.014F + hashF(seed + 4) * 0.014F;
         tone[i] = hashF(seed + 5);
      }
      paint(img, ox, oy, size, (x, y) -> {
         for (int i = blades - 1; i >= 0; i--) {
            float top = 1.0F - th[i];
            if (y < top) continue;
            float t = (1.0F - y) / (1.0F - top);
            // Curved blade from the base to a fine tip
            float cx = bx[i] + (tx[i] - bx[i]) * t + bend[i] * t * t;
            float w = wid[i] * (1.0F - t * 0.85F);
            float d = Math.abs(x - cx);
            if (d < w) {
               int base = mix(0x2C6A1C, 0x3C7E24, tone[i]);
               int mid = mix(0x5DB23A, 0x74C243, tone[i]);
               int tip = mix(0xB4EA6A, 0xD2F08A, tone[i]);
               int col = t < 0.5F ? mix(base, mid, t * 2.0F) : mix(mid, tip, (t - 0.5F) * 2.0F);
               // Light midrib down the blade
               if (d < w * 0.3F) col = mix(col, 0xFFFFFF, 0.12F);
               return 0xFF000000 | col;
            }
         }
         return 0;
      });
   }

   private static void paintFlower(NativeImage img, int ox, int oy, int size, int kind) {
      boolean sun = kind == SUNFLOWER;
      int petal = COSMOS[kind];
      paint(img, ox, oy, size, (x, y) -> {
         float dx = x - 0.5F, dy = y - 0.5F;
         float r = (float)Math.sqrt(dx * dx + dy * dy);
         double ang = Math.atan2(dy, dx);
         if (sun) {
            if (r < 0.2F) {
               float dots = (float)Math.abs(Math.sin(dx * 90.0) * Math.sin(dy * 90.0));
               return 0xFF000000 | mix(0x6B3A16, 0x3A1E0A, dots * 0.8F + r * 1.5F);
            }
            if (r < 0.23F) return 0xFF000000 | 0x8A5A1E;
            float edge = 0.48F * (0.62F + 0.38F * (float)Math.pow(Math.abs(Math.cos(ang * 8.0)), 0.7));
            if (r < edge) return 0xFF000000 | mix(0xFFB21E, 0xFFD84A, (r - 0.2F) / 0.28F);
            return 0;
         }
         if (r < 0.1F) return 0xFF000000 | mix(0xFFE45A, 0xE8A21A, r / 0.1F);
         if (r < 0.125F) return 0xFF000000 | 0xC98A1A;
         float lobe = (float)Math.pow(Math.abs(Math.cos(ang * 4.0)), 0.55);
         float edge = 0.47F * (0.5F + 0.5F * lobe) - 0.025F * (float)Math.abs(Math.sin(ang * 12.0)) * lobe;
         if (r >= edge) return 0;
         int deep = mix(petal, 0x000000, 0.18F);
         int col = mix(deep, mix(petal, 0xFFFFFF, 0.18F), (r - 0.12F) / Math.max(0.01F, edge - 0.12F));
         // Faint vein down the middle of each petal
         if (Math.abs(Math.sin(ang * 4.0)) < 0.05 && r > 0.15F) col = mix(col, 0x000000, 0.12F);
         return 0xFF000000 | col;
      });
   }

   private static void paintStem(NativeImage img, int ox, int oy, int size) {
      paint(img, ox, oy, size, (x, y) -> {
         float cx = 0.5F + (float)Math.sin(y * 3.0F) * 0.03F;
         if (Math.abs(x - cx) < 0.035F) return 0xFF000000 | mix(0x5E9E36, 0x3E7A24, y);
         // A small leaf halfway up
         float lx = x - 0.62F, ly = y - 0.55F;
         if (lx * lx / 0.018F + ly * ly / 0.004F < 1.0F && x > 0.5F) return 0xFF000000 | 0x4F8E2E;
         return 0;
      });
   }

   // ---- columns ----

   private static boolean groundOk(BlockState below, BlockState at) {
      if (!at.isAir() && !at.isReplaceable()) return false;
      if (everywhere) return true;
      return below.isOf(net.minecraft.block.Blocks.GRASS_BLOCK) || below.isOf(net.minecraft.block.Blocks.DIRT) || below.isOf(net.minecraft.block.Blocks.PODZOL)
         || below.isOf(net.minecraft.block.Blocks.MOSS_BLOCK) || below.isOf(net.minecraft.block.Blocks.COARSE_DIRT) || below.isOf(net.minecraft.block.Blocks.ROOTED_DIRT);
   }

   private static void rebuild(ClientWorld world, int px, int py, int pz) {
      int r = radius;
      int n = (2 * r + 1) * (2 * r + 1);
      if (colX.length < n) {
         colX = new int[n];
         colY = new int[n];
         colZ = new int[n];
         colTint = new int[n];
         colLight = new int[n];
      }
      colCount = 0;
      BlockPos.Mutable p = new BlockPos.Mutable();
      long now = System.currentTimeMillis();
      java.util.Set<Long> keep = new java.util.HashSet<>();
      for (int x = px - r; x <= px + r; x++) {
         for (int z = pz - r; z <= pz + r; z++) {
            int dx = x - px, dz = z - pz;
            if (dx * dx + dz * dz > r * r) continue;
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - py) > 14) continue;
            p.set(x, top - 1, z);
            BlockState below = world.getBlockState(p);
            if (!below.isSideSolidFullSquare(world, p, Direction.UP) || !world.getFluidState(p).isEmpty()) continue;
            p.set(x, top, z);
            if (!groundOk(below, world.getBlockState(p)) || !world.getFluidState(p).isEmpty()) continue;
            int i = colCount++;
            colX[i] = x;
            colY[i] = top;
            colZ[i] = z;
            colTint[i] = BiomeColors.getGrassColor(world, p) & 0xFFFFFF;
            colLight[i] = WorldRenderer.getLightmapCoordinates(world, p);
            long key = BlockPos.asLong(x, 0, z);
            keep.add(key);
            if (!BORN.containsKey(key)) {
               // Turning on: grows where the ring passes. Walking later: new ground just pops in.
               double rx = x + 0.5 - ringX, rz = z + 0.5 - ringZ;
               long ringAt = enabledAt + (long)(Math.sqrt(rx * rx + rz * rz) / RING_SPEED * 1000.0);
               BORN.put(key, ringAt > now - 200L ? ringAt : now + (long)(hashF(key) * 120));
            }
         }
      }
      BORN.keySet().retainAll(keep);
   }

   // ---- render ----

   private static float easeOutBack(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      float c1 = 1.9F, c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   }

   public static void render(WorldRenderContext ctx) {
      if (!Drugs.enabled || !enabled && turnedOffAt < 0L) {
         if (drawing) {
            drawing = false;
            BORN.clear();
         }
         return;
      }
      // Winter buries the ground in snow and Autumn covers it in leaves: no meadow on top of those.
      if (WorldThemes.active == WorldThemes.WINTER || WorldThemes.active == WorldThemes.AUTUMN_WOODS) return;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (world == null || client.player == null || matrices == null || consumers == null) return;
      drawing = true;
      long now = System.currentTimeMillis();

      // Turned off: a ring spreads out and the meadow folds away behind it, then drawing stops.
      float offRing = -1.0F;
      if (!enabled) {
         offRing = (now - turnedOffAt) / 1000.0F * RING_SPEED;
         if (offRing > radius * 1.5F + 4.0F) {
            turnedOffAt = -1L;
            BORN.clear();
            cacheX = Integer.MIN_VALUE;
            return;
         }
      }

      BlockPos pp = client.player.getBlockPos();
      if (pp.getX() != cacheX || pp.getZ() != cacheZ || Math.abs(pp.getY() - cacheY) > 1 || radius != cacheR || now - cacheAt > 1500L) {
         cacheX = pp.getX();
         cacheY = pp.getY();
         cacheZ = pp.getZ();
         cacheR = radius;
         cacheAt = now;
         rebuild(world, cacheX, cacheY, cacheZ);
      }

      Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
      float yaw = (float)Math.toRadians(client.gameRenderer.getCamera().getYaw());
      float fx = -(float)Math.sin(yaw), fz = (float)Math.cos(yaw);
      float time = (now % 3_600_000L) / 1000.0F;

      // Players the grass should bend away from
      int pc = 0;
      double[] plX = new double[16], plZ = new double[16], plY = new double[16];
      float td = client.getRenderTickCounter().getTickProgress(false);
      for (PlayerEntity pl : world.getPlayers()) {
         if (pc >= 16 || pl.isSpectator()) continue;
         Vec3d lp = pl.getLerpedPos(td);
         if (lp.squaredDistanceTo(cam) > (radius + 4) * (radius + 4)) continue;
         plX[pc] = lp.x;
         plY[pc] = lp.y;
         plZ[pc] = lp.z;
         pc++;
      }

      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityCutoutNoCull(atlas()));
      MatrixStack.Entry e = matrices.peek();
      float rr = radius * radius;
      for (int i = 0; i < colCount; i++) {
         int cx = colX[i], cz = colZ[i];
         double ox = cx + 0.5 - cam.x, oz = cz + 0.5 - cam.z;
         double dist2 = ox * ox + oz * oz;
         // Skip ground behind the camera (keep a little behind for wide FOV)
         if (dist2 > 4.0 && (ox * fx + oz * fz) < -1.5) continue;
         long key = BlockPos.asLong(cx, 0, cz);
         Long born = BORN.get(key);
         if (born == null) continue;
         float grow = easeOutBack((now - born) / 420.0F);
         if (offRing >= 0.0F) {
            double rx = cx + 0.5 - ringX, rz = cz + 0.5 - ringZ;
            grow *= MathHelper.clamp(1.0F - (offRing - (float)Math.sqrt(rx * rx + rz * rz)) / 1.2F, 0.0F, 1.0F);
         }
         // Thin out softly at the edge of the radius
         float edge = MathHelper.clamp((rr - (float)dist2) / (rr * 0.18F), 0.0F, 1.0F);
         float s = grow * (0.35F + 0.65F * edge);
         if (s <= 0.02F) continue;
         float baseY = (float)(colY[i] - cam.y);
         int light = colLight[i];
         int tint = brightTint(colTint[i]);
         long seed = key * 31L;
         for (int k = 0; k < density; k++) {
            long sk = seed + k * 977L;
            float bx = (float)(cx + 0.15 + hashF(sk) * 0.7 - cam.x), bz = (float)(cz + 0.15 + hashF(sk + 1) * 0.7 - cam.z);
            float h = (0.45F + hashF(sk + 2) * 0.45F) * s;
            float rot = hashF(sk + 3) * 3.1416F;
            sway(bx + cam.x, bz + cam.z, colY[i], time, pc, plX, plY, plZ);
            int variant = (int)(hashF(sk + 4) * 4) & 3;
            float shade = 0.88F + hashF(sk + 5) * 0.17F;
            int col = 0xFF000000 | mix(0, mix(0xFFFFFF, tint, 0.25F), shade);
            float w = 0.42F * Math.max(0.4F, s);
            for (int q = 0; q < 2; q++) {
               float a = rot + q * 1.5708F;
               float ux = (float)Math.cos(a) * w, uz = (float)Math.sin(a) * w;
               quad(vc, e, bx - ux, baseY, bz - uz, bx + ux, bz + uz, h, variant * 128, 0, 128, 128, col, light);
            }
         }
         if (hashF(seed + 99) * 100.0F < flowerChance) {
            int kind = pickFlower(seed);
            boolean sun = kind == SUNFLOWER;
            float bx = (float)(cx + 0.25 + hashF(seed + 7) * 0.5 - cam.x), bz = (float)(cz + 0.25 + hashF(seed + 8) * 0.5 - cam.z);
            float h = (sun ? 0.95F + hashF(seed + 9) * 0.35F : 0.42F + hashF(seed + 9) * 0.38F) * s;
            sway(bx + cam.x, bz + cam.z, colY[i], time, pc, plX, plY, plZ);
            // Stem faces the camera
            float sx = (float)-oz, sz = (float)ox;
            float sl = (float)Math.sqrt(sx * sx + sz * sz);
            float sw = (sun ? 0.09F : 0.06F) * s;
            if (sl > 1.0E-4F) {
               sx = sx / sl * sw;
               sz = sz / sl * sw;
               quad(vc, e, bx - sx, baseY, bz - sz, bx + sx, bz + sz, h, 0, 192, 64, 64, 0xFFFFFFFF, light);
            }
            // Head: tilted disc at the top of the stem
            float hx = bx + swX, hy = baseY + h, hz = bz + swZ;
            float size = (sun ? 0.3F : 0.17F + hashF(seed + 11) * 0.06F) * s;
            float hyaw = sun ? 1.5708F + (hashF(seed + 12) - 0.5F) * 0.8F : hashF(seed + 12) * 6.2832F;
            float tilt = (float)Math.toRadians(sun ? 70.0 : 25.0 + hashF(seed + 13) * 40.0);
            head(vc, e, hx, hy, hz, size, hyaw, tilt, kind * 64, 128, light);
         }
      }
      // After the meadow pass: taking another layer's buffer ends the previous one.
      renderRing(consumers, e, cam, now);
   }

   /** Biome grass color scaled up so its brightest channel is full: only its hue tints the meadow. */
   private static int brightTint(int rgb) {
      int m = Math.max(1, Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255)));
      return (rgb >> 16 & 255) * 255 / m << 16 | (rgb >> 8 & 255) * 255 / m << 8 | (rgb & 255) * 255 / m;
   }

   /** The glowing ring that spreads out when the meadow is turned on or off. */
   private static void renderRing(VertexConsumerProvider consumers, MatrixStack.Entry e, Vec3d cam, long now) {
      long start = enabled ? enabledAt : turnedOffAt;
      float r = (now - start) / 1000.0F * RING_SPEED;
      float max = radius * 1.5F + 2.0F;
      if (start <= 0L || r <= 0.0F || r > max) return;
      JumpTextures.ensure();
      float fade = (1.0F - r / max) * Math.min(1.0F, r / 1.5F);
      int rgb = com.voidcyan.client.VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      int col = 0xFF000000 | (int)((rgb >> 16 & 255) * fade) << 16 | (int)((rgb >> 8 & 255) * fade) << 8 | (int)((rgb & 255) * fade);
      VertexConsumer vc = consumers.getBuffer(RenderLayers.eyes(JumpTextures.id(0)));
      float x = (float)(ringX - cam.x), y = (float)(ringY - cam.y) + 0.12F, z = (float)(ringZ - cam.z);
      // The texture's ring sits at 0.84 of its half size
      float h = r / 0.84F;
      float[][] c = {{-h, -h, 0, 0}, {-h, h, 0, 1}, {h, h, 1, 1}, {h, -h, 1, 0}};
      for (int pass = 0; pass < 2; pass++) {
         for (int k = 0; k < 4; k++) {
            float[] v = c[pass == 0 ? k : 3 - k];
            vc.vertex(e, x + v[0], y, z + v[1]).color(col).texture(v[2], v[3]).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(e, 0, 1, 0);
         }
      }
   }

   private static int pickFlower(long seed) {
      float f = hashF(seed + 5);
      return switch (style) {
         case 1 -> SUNFLOWER;
         case 2 -> f < 0.3F ? SUNFLOWER : new int[]{0, 1, 2, 3, 4, 5, 7}[(int)(hashF(seed + 6) * 7) % 7];
         default -> new int[]{0, 0, 1, 1, 2, 3, 4, 5, 7}[(int)(f * 9) % 9];
      };
   }

   private static float swX, swZ;

   /** Top offset for a blade at (x, z) into swX / swZ: wind plus being pushed away by players nearby. */
   private static void sway(double x, double z, int groundY, float time, int pc, double[] plX, double[] plY, double[] plZ) {
      float wx = (float)Math.sin(time * 1.7F + x * 0.37F + z * 0.21F) * 0.09F + (float)Math.sin(time * 0.6F + x * 0.05F) * 0.05F;
      float wz = (float)Math.cos(time * 1.3F + x * 0.17F + z * 0.33F) * 0.07F;
      for (int i = 0; i < pc; i++) {
         if (Math.abs(plY[i] - groundY) > 2.0) continue;
         double dx = x - plX[i], dz = z - plZ[i];
         double d = Math.sqrt(dx * dx + dz * dz);
         if (d < 1.4 && d > 1.0E-3) {
            float push = (float)((1.4 - d) / 1.4) * 0.55F;
            wx += (float)(dx / d) * push;
            wz += (float)(dz / d) * push;
         }
      }
      swX = wx;
      swZ = wz;
   }

   /** Upright quad from (x0, z0) to (x1, z1), height h; the top edge is shifted by the sway. */
   private static void quad(VertexConsumer vc, MatrixStack.Entry e, float x0, float y, float z0, float x1, float z1, float h,
                            int u, int v, int uw, int vh, int argb, int light) {
      float u0 = u / (float)ATLAS_W, u1 = (u + uw) / (float)ATLAS_W, v0 = v / (float)ATLAS_H, v1 = (v + vh) / (float)ATLAS_H;
      float tx = swX, tz = swZ;
      vc.vertex(e, x0, y, z0).color(argb).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, x1, y, z1).color(argb).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, x1 + tx, y + h, z1 + tz).color(argb).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, x0 + tx, y + h, z0 + tz).color(argb).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
   }

   /** Flower head: a square in a plane tilted up from horizontal by `tilt`, facing `yaw`. */
   private static void head(VertexConsumer vc, MatrixStack.Entry e, float cx, float cy, float cz, float s, float yaw, float tilt, int u, int v, int light) {
      float ux = (float)Math.cos(yaw) * s, uz = (float)Math.sin(yaw) * s;
      // Second axis: horizontal, perpendicular to u, then tilted up
      float px = -(float)Math.sin(yaw), pz = (float)Math.cos(yaw);
      float vx = px * (float)Math.cos(tilt) * s, vy = (float)Math.sin(tilt) * s, vz = pz * (float)Math.cos(tilt) * s;
      float u0 = u / (float)ATLAS_W, u1 = (u + 64) / (float)ATLAS_W, v0 = v / (float)ATLAS_H, v1 = (v + 64) / (float)ATLAS_H;
      int c = 0xFFFFFFFF;
      vc.vertex(e, cx - ux - vx, cy - vy, cz - uz - vz).color(c).texture(u0, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, cx + ux - vx, cy - vy, cz + uz - vz).color(c).texture(u1, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, cx + ux + vx, cy + vy, cz + uz + vz).color(c).texture(u1, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, cx - ux + vx, cy + vy, cz - uz + vz).color(c).texture(u0, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
   }

   // ---- config ----

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("flowerField", "false"));
      everywhere = Boolean.parseBoolean(p.getProperty("flowerFieldEverywhere", "true"));
      try {
         radius = MathHelper.clamp(Integer.parseInt(p.getProperty("flowerFieldRadius", "18")), 6, 40);
         density = MathHelper.clamp(Integer.parseInt(p.getProperty("flowerFieldDensity", "2")), 1, 4);
         flowerChance = MathHelper.clamp(Integer.parseInt(p.getProperty("flowerFieldFlowers", "40")), 0, 100);
         style = MathHelper.clamp(Integer.parseInt(p.getProperty("flowerFieldStyle", "0")), 0, STYLES.length - 1);
      } catch (Exception ignored) {
      }
      enabledAt = System.currentTimeMillis();
   }

   public static void save(Properties p) {
      p.setProperty("flowerField", String.valueOf(enabled));
      p.setProperty("flowerFieldEverywhere", String.valueOf(everywhere));
      p.setProperty("flowerFieldRadius", String.valueOf(radius));
      p.setProperty("flowerFieldDensity", String.valueOf(density));
      p.setProperty("flowerFieldFlowers", String.valueOf(flowerChance));
      p.setProperty("flowerFieldStyle", String.valueOf(style));
   }
}
