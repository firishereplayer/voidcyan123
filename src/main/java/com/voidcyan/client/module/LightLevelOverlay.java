package com.voidcyan.client.module;

import java.util.Properties;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;
import net.minecraft.world.dimension.DimensionType;

/** Light Level Overlay: marks the blocks around you where hostile mobs can spawn (red = any time, yellow = only at night). */
public final class LightLevelOverlay {
   public static final String[] STYLES = {"Cross", "Square", "Outline"};
   public static boolean enabled = false;
   public static int radius = 16;
   public static int style = 0;
   public static boolean showNight = true;
   public static int dangerColor = 0xFF4040;
   public static int nightColor = 0xFFC83C;
   public static int opacity = 70;

   private static final int VERTICAL = 8;
   private static float[] xs = new float[1024], ys = new float[1024], zs = new float[1024];
   private static boolean[] night = new boolean[1024];
   private static int count;
   private static long lastScan;
   private static boolean broken;

   private LightLevelOverlay() {
   }

   private static void add(float x, float y, float z, boolean isNight) {
      if (count == xs.length) {
         int n = xs.length * 2;
         xs = java.util.Arrays.copyOf(xs, n);
         ys = java.util.Arrays.copyOf(ys, n);
         zs = java.util.Arrays.copyOf(zs, n);
         night = java.util.Arrays.copyOf(night, n);
      }
      xs[count] = x;
      ys[count] = y;
      zs[count] = z;
      night[count] = isNight;
      count++;
   }

   private static void scan(MinecraftClient mc) {
      count = 0;
      ClientWorld w = mc.world;
      DimensionType dim = w.getDimension();
      int limit = dim.monsterSpawnBlockLightLimit();
      int maxLight = Math.max(0, dim.monsterSpawnLightTest().getMax());
      boolean sky = dim.hasSkyLight();
      BlockPos center = mc.player.getBlockPos();
      int r = Math.max(4, Math.min(32, radius));
      int minY = Math.max(w.getBottomY() + 1, center.getY() - VERTICAL);
      int maxY = Math.min(w.getTopYInclusive(), center.getY() + VERTICAL);
      BlockPos.Mutable pos = new BlockPos.Mutable();
      BlockPos.Mutable head = new BlockPos.Mutable();
      BlockPos.Mutable below = new BlockPos.Mutable();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz > r * r) continue;
            int x = center.getX() + dx, z = center.getZ() + dz;
            pos.set(x, center.getY(), z);
            if (!w.isPosLoaded(pos)) continue;
            for (int y = minY; y <= maxY; y++) {
               pos.set(x, y, z);
               BlockState at = w.getBlockState(pos);
               if (!at.getCollisionShape(w, pos).isEmpty()) continue;
               head.set(x, y + 1, z);
               if (!w.getBlockState(head).getCollisionShape(w, head).isEmpty()) continue;
               if (!SpawnLocationTypes.ON_GROUND.isSpawnPositionOk(w, pos, EntityType.ZOMBIE)) continue;
               int block = w.getLightLevel(LightType.BLOCK, pos);
               if (block > limit || block > maxLight) continue;
               boolean isNight;
               if (sky) {
                  isNight = w.getLightLevel(LightType.SKY, pos) > maxLight;
                  if (isNight && !showNight) continue;
               } else {
                  isNight = false;
               }
               // Sit the mark on the real top of the ground (farmland, paths) or on a thin snow layer
               below.set(x, y - 1, z);
               VoxelShape ground = w.getBlockState(below).getOutlineShape(w, below);
               double top = ground.isEmpty() ? y : Math.min(y + 0.5, y - 1 + ground.getMax(Direction.Axis.Y));
               VoxelShape inside = at.getOutlineShape(w, pos);
               if (!inside.isEmpty()) top = Math.max(top, y + inside.getMax(Direction.Axis.Y));
               add(x, (float)(top + 0.015), z, isNight);
            }
         }
      }
   }

   public static void render(WorldRenderContext context) {
      if (!enabled || broken) {
         count = 0;
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return;
      MatrixStack matrices = context.matrices();
      if (matrices == null || context.consumers() == null) return;
      try {
         long now = System.currentTimeMillis();
         if (now - lastScan > 500L) {
            lastScan = now;
            scan(mc);
         }
         if (count == 0) return;
         MatrixStack.Entry entry = matrices.peek();
         VertexConsumer buf = context.consumers().getBuffer(RenderLayers.debugQuads());
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         int a = Math.max(0, Math.min(255, opacity * 255 / 100)) << 24;
         int red = a | dangerColor & 0xFFFFFF;
         int yellow = a | nightColor & 0xFFFFFF;
         for (int i = 0; i < count; i++) {
            float bx = (float)(xs[i] - cam.x), by = (float)(ys[i] - cam.y), bz = (float)(zs[i] - cam.z);
            int col = night[i] ? yellow : red;
            switch (style) {
               case 1 -> flat(buf, entry, by, bx + 0.12F, bz + 0.12F, bx + 0.88F, bz + 0.88F, col);
               case 2 -> {
                  float t = 0.07F, i0 = 0.06F, i1 = 0.94F;
                  flat(buf, entry, by, bx + i0, bz + i0, bx + i1, bz + i0 + t, col);
                  flat(buf, entry, by, bx + i0, bz + i1 - t, bx + i1, bz + i1, col);
                  flat(buf, entry, by, bx + i0, bz + i0 + t, bx + i0 + t, bz + i1 - t, col);
                  flat(buf, entry, by, bx + i1 - t, bz + i0 + t, bx + i1, bz + i1 - t, col);
               }
               default -> {
                  float d = 0.055F;
                  diag(buf, entry, by, bx + 0.18F, bz + 0.18F, bx + 0.82F, bz + 0.82F, d, col);
                  diag(buf, entry, by, bx + 0.82F, bz + 0.18F, bx + 0.18F, bz + 0.82F, d, col);
               }
            }
         }
      } catch (Throwable t) {
         broken = true;
         count = 0;
         System.err.println("[VoidCyan] Light Level Overlay disabled after error: " + t);
      }
   }

   /** Axis-aligned flat rectangle facing up. */
   private static void flat(VertexConsumer b, MatrixStack.Entry e, float y, float x0, float z0, float x1, float z1, int argb) {
      quad(b, e, y, x0, z0, x0, z1, x1, z1, x1, z0, argb);
   }

   /** A thin bar from (ax,az) to (bx,bz) with half width d. */
   private static void diag(VertexConsumer b, MatrixStack.Entry e, float y, float ax, float az, float bx, float bz, float d, int argb) {
      float dx = bx - ax, dz = bz - az;
      float len = (float)Math.sqrt(dx * dx + dz * dz);
      float nx = -dz / len * d, nz = dx / len * d;
      quad(b, e, y, ax + nx, az + nz, bx + nx, bz + nz, bx - nx, bz - nz, ax - nx, az - nz, argb);
   }

   /** Emits the quad wound so it faces up (like the top face of a block). */
   private static void quad(VertexConsumer b, MatrixStack.Entry e, float y, float x0, float z0, float x1, float z1, float x2, float z2, float x3, float z3, int argb) {
      float ax = x1 - x0, az = z1 - z0, cx = x2 - x1, cz = z2 - z1;
      if (az * cx - ax * cz >= 0.0F) {
         b.vertex(e, x0, y, z0).color(argb);
         b.vertex(e, x1, y, z1).color(argb);
         b.vertex(e, x2, y, z2).color(argb);
         b.vertex(e, x3, y, z3).color(argb);
      } else {
         b.vertex(e, x3, y, z3).color(argb);
         b.vertex(e, x2, y, z2).color(argb);
         b.vertex(e, x1, y, z1).color(argb);
         b.vertex(e, x0, y, z0).color(argb);
      }
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "lightOverlayEnabled", false);
      radius = Math.max(4, Math.min(32, SuppliesHud.i(p, "lightOverlayRadius", 16)));
      style = Math.max(0, Math.min(STYLES.length - 1, SuppliesHud.i(p, "lightOverlayStyle", 0)));
      showNight = SuppliesHud.b(p, "lightOverlayNight", true);
      dangerColor = SuppliesHud.i(p, "lightOverlayDangerColor", 0xFF4040);
      nightColor = SuppliesHud.i(p, "lightOverlayNightColor", 0xFFC83C);
      opacity = Math.max(10, Math.min(100, SuppliesHud.i(p, "lightOverlayOpacity", 70)));
   }

   public static void save(Properties p) {
      p.setProperty("lightOverlayEnabled", String.valueOf(enabled));
      p.setProperty("lightOverlayRadius", String.valueOf(radius));
      p.setProperty("lightOverlayStyle", String.valueOf(style));
      p.setProperty("lightOverlayNight", String.valueOf(showNight));
      p.setProperty("lightOverlayDangerColor", String.valueOf(dangerColor));
      p.setProperty("lightOverlayNightColor", String.valueOf(nightColor));
      p.setProperty("lightOverlayOpacity", String.valueOf(opacity));
   }
}
