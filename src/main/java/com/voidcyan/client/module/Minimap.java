package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.GuiStyle;
import com.voidcyan.client.util.HudScale;
import com.voidcyan.client.util.WaypointManager;
import java.util.Properties;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

/**
 * Minimap: a live top-down map of the 128x128 blocks around you, built from the world itself (block colors, biome
 * tints for grass, leaves and water, shading where the ground rises or drops, darker deep water). Underground it
 * switches to a cave view of the floor around your height. A few rows are redrawn every frame and the picture
 * scrolls with you, so it costs little. On top: other players' heads, mobs, waypoints, N/E/S/W and your coordinates.
 */
public final class Minimap {
   public static boolean enabled = false;
   /** HUD position (-1 = top right) and scale, the map's size in HUD pixels, zoom (1 = 128 blocks across .. 4 = 32). */
   public static int x = -1, y = 6;
   public static float scale = 1.0F;
   public static int size = 110, zoom = 2;
   public static boolean round = true, rotate = true, caves = true, players = true, mobs = true, waypoints = true, coords = true, names = false;

   private static final int N = 128;
   private static final int[] BUF = new int[N * N];
   private static int originX = Integer.MIN_VALUE, originZ, row;
   private static String dimKey = "";
   private static boolean caveView, dirty;
   private static NativeImageBackedTexture tex;
   private static Identifier texId;

   private Minimap() {
   }

   // ---- size for the HUD editor ----

   public static int width() {
      return size + 8;
   }

   public static int height() {
      return size + 8 + (coords ? 12 : 0);
   }

   /** Resolves "top right" (-1) to a real position. */
   public static int resolvedX() {
      return x >= 0 ? x : Math.max(0, HudScale.logicalWidth() - width() - 6);
   }

   // ---- terrain ----

   private static void ensureTexture(MinecraftClient mc) {
      if (tex != null) return;
      tex = new NativeImageBackedTexture(() -> "voidcyan_minimap", new NativeImage(N, N, true));
      texId = Identifier.of("voidcyan", "minimap");
      mc.getTextureManager().registerTexture(texId, tex);
   }

   /** Every frame while shown: scroll with the player, then redraw the next few rows. */
   private static void update(MinecraftClient mc, ClientWorld w, ClientPlayerEntity p) {
      ensureTexture(mc);
      String dim = w.getRegistryKey().getValue().toString();
      boolean cave = caves && underground(w, p);
      int ox = MathHelper.floor(p.getX()) - N / 2, oz = MathHelper.floor(p.getZ()) - N / 2;
      if (!dim.equals(dimKey) || cave != caveView || originX == Integer.MIN_VALUE || Math.abs(ox - originX) >= N || Math.abs(oz - originZ) >= N) {
         // New world, cave view on/off, or a teleport: start over
         dimKey = dim;
         caveView = cave;
         originX = ox;
         originZ = oz;
         java.util.Arrays.fill(BUF, 0);
         row = 0;
         dirty = true;
      } else if (ox != originX || oz != originZ) {
         shift(originX - ox, originZ - oz);
         int dx = ox - originX, dz = oz - originZ;
         originX = ox;
         originZ = oz;
         // Fill in the strips that just came into view
         int py = MathHelper.floor(p.getY());
         if (dx > 0) for (int i = N - dx; i < N; i++) column(w, i, py);
         if (dx < 0) for (int i = 0; i < -dx; i++) column(w, i, py);
         if (dz > 0) for (int j = N - dz; j < N; j++) rowAt(w, j, py);
         if (dz < 0) for (int j = 0; j < -dz; j++) rowAt(w, j, py);
         dirty = true;
      }
      // Keep refreshing: blocks change, chunks load
      int py = MathHelper.floor(p.getY());
      for (int k = 0; k < 6; k++) {
         rowAt(w, row, py);
         row = (row + 1) % N;
      }
      dirty = true;
      if (dirty) {
         NativeImage img = tex.getImage();
         if (img != null) {
            for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) img.setColorArgb(i, j, BUF[j * N + i]);
            tex.upload();
         }
         dirty = false;
      }
   }

   private static void shift(int dx, int dz) {
      int[] copy = BUF.clone();
      java.util.Arrays.fill(BUF, 0);
      for (int j = 0; j < N; j++) {
         int sj = j - dz;
         if (sj < 0 || sj >= N) continue;
         for (int i = 0; i < N; i++) {
            int si = i - dx;
            if (si >= 0 && si < N) BUF[j * N + i] = copy[sj * N + si];
         }
      }
   }

   private static void rowAt(ClientWorld w, int j, int py) {
      for (int i = 0; i < N; i++) BUF[j * N + i] = colorAt(w, originX + i, originZ + j, py);
   }

   private static void column(ClientWorld w, int i, int py) {
      for (int j = 0; j < N; j++) BUF[j * N + i] = colorAt(w, originX + i, originZ + j, py);
   }

   /** No sky above and a roof over your head: show caves instead of the surface. */
   private static boolean underground(ClientWorld w, ClientPlayerEntity p) {
      if (w.getDimension().hasCeiling()) return true;
      BlockPos head = BlockPos.ofFloored(p.getEyePos());
      return !w.isSkyVisible(head) && w.getTopY(Heightmap.Type.WORLD_SURFACE, head.getX(), head.getZ()) > head.getY() + 3;
   }

   private static final BlockPos.Mutable POS = new BlockPos.Mutable();

   private static int surfaceY(ClientWorld w, int bx, int bz, int py, boolean cave, int depth) {
      if (!cave) return w.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
      // Cave view: the first floor at or below py (air above it), looking down at most depth blocks
      for (int yy = py + 1; yy >= py - depth; yy--) {
         if (!w.getBlockState(POS.set(bx, yy, bz)).isAir() && w.getBlockState(POS.set(bx, yy + 1, bz)).isAir()) return yy;
      }
      return Integer.MIN_VALUE;
   }

   private static int colorAt(ClientWorld w, int bx, int bz, int py) {
      return color(w, bx, bz, py, caveView, 24, caveView);
   }

   /**
    * Map color of one block column (0 for a chunk that isn't loaded). Surface view, or with cave the first floor at or
    * below py within scanDepth blocks (the world map uses that under the Nether's roof); depthShade darkens floors far below py.
    */
   public static int color(ClientWorld w, int bx, int bz, int py, boolean cave, int scanDepth, boolean depthShade) {
      if (!w.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) return 0;
      int y = surfaceY(w, bx, bz, py, cave, scanDepth);
      if (y == Integer.MIN_VALUE) return 0xFF0C0C10;
      int rgb = -1;
      // See-through blocks (glass, barriers...) show what's under them, even over a drop
      for (int tries = 0; tries < 64 && rgb < 0; tries++, y--) rgb = blockRgb(w, bx, y, bz);
      y++;
      if (rgb < 0) return 0xFF0C0C10;
      FluidState fluid = w.getBlockState(POS.set(bx, y, bz)).getFluidState();
      if (fluid.isIn(FluidTags.WATER)) {
         // Deeper water is darker
         int depth = 0;
         while (depth < 12 && w.getBlockState(POS.set(bx, y - depth - 1, bz)).getFluidState().isIn(FluidTags.WATER)) depth++;
         rgb = shade(rgb, 1.05F - depth * 0.045F);
      } else {
         // Like a vanilla map: lighter where the ground rises toward the north, darker where it drops
         int north = surfaceY(w, bx, bz - 1, py, cave, scanDepth);
         if (north != Integer.MIN_VALUE) {
            if (y > north) rgb = shade(rgb, 1.12F);
            else if (y < north) rgb = shade(rgb, 0.8F);
         }
      }
      if (cave && depthShade) rgb = shade(rgb, MathHelper.clamp(1.0F - (py - y) * 0.03F, 0.45F, 1.0F));
      return 0xFF000000 | rgb;
   }

   /** The block's map color, or its biome tint (grass, leaves, water, vines); -1 for see-through blocks. */
   private static int blockRgb(ClientWorld w, int bx, int y, int bz) {
      POS.set(bx, y, bz);
      BlockState s = w.getBlockState(POS);
      if (s.isAir()) return -1;
      int tint = MinecraftClient.getInstance().getBlockColors().getColor(s, w, POS, 0);
      if (tint != -1 && (tint & 0xFFFFFF) != 0xFFFFFF) return shade(tint & 0xFFFFFF, s.getFluidState().isIn(FluidTags.WATER) ? 0.9F : 0.85F);
      int c = s.getMapColor(w, POS).color;
      return c == 0 ? -1 : c;
   }

   private static int shade(int rgb, float k) {
      int r = MathHelper.clamp((int)((rgb >> 16 & 255) * k), 0, 255), g = MathHelper.clamp((int)((rgb >> 8 & 255) * k), 0, 255), b = MathHelper.clamp((int)((rgb & 255) * k), 0, 255);
      return r << 16 | g << 8 | b;
   }

   // ---- drawing (at 0, 0 in the HUD element's space) ----

   public static void render(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientWorld w = mc.world;
      ClientPlayerEntity p = mc.player;
      if (w == null || p == null) return;
      update(mc, w, p);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      float td = mc.getRenderTickCounter().getTickProgress(false);
      net.minecraft.util.math.Vec3d pp = p.getLerpedPos(td);
      double px = pp.x, pz = pp.z;
      float yaw = p.getYaw(td);
      int s = size, pad = 4, cx = pad + s / 2, cy = pad + s / 2;
      float ppb = s / (float)(N / zoom);
      float rot = rotate ? (float)Math.toRadians(180.0F - yaw) : 0.0F;

      // Frame and background
      int r = round ? (s + 8) / 2 : 8;
      GuiStyle.roundedRect(c, 0, 0, s + 8, s + 8, r, 0xE00C0B12);
      // The map itself, clipped to the circle (thin horizontal slices) or the square
      int slices = round ? s / 2 : 1;
      for (int k = 0; k < slices; k++) {
         int y0 = round ? pad + k * s / slices : pad, y1 = round ? pad + (k + 1) * s / slices : pad + s;
         int x0 = pad, x1 = pad + s;
         if (round) {
            float mid = (y0 + y1) / 2.0F - cy, half = s / 2.0F;
            float chord = (float)Math.sqrt(Math.max(0.0F, half * half - mid * mid));
            x0 = Math.round(cx - chord);
            x1 = Math.round(cx + chord);
            if (x1 <= x0) continue;
         }
         // Slices overlap a pixel so rounding at odd HUD scales never leaves a gap
         c.enableScissor(x0, y0, x1, round ? y1 + 1 : y1);
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx, cy);
         c.getMatrices().rotate(rot);
         c.getMatrices().scale(ppb, ppb);
         c.getMatrices().translate((float)(originX - px), (float)(originZ - pz));
         c.drawTexture(RenderPipelines.GUI_TEXTURED, texId, 0, 0, 0, 0, N, N, N, N, N, N);
         c.getMatrices().popMatrix();
         c.disableScissor();
      }
      GuiStyle.roundedOutline(c, pad - 1, pad - 1, s + 2, s + 2, round ? (s + 2) / 2 : 6, 0xC0000000 | primary);
      if (caveView) small(c, mc, "Caves", cx - 11, pad + s - 12, 0xB8B8C8);

      float limit = s / 2.0F - 3.0F;
      // Mobs and players
      for (Entity e : w.getEntities()) {
         if (e == p || e.isInvisible()) continue;
         boolean isPlayer = e instanceof AbstractClientPlayerEntity;
         if (isPlayer ? !players : !mobs || !(e instanceof Monster || e instanceof PassiveEntity)) continue;
         net.minecraft.util.math.Vec3d ep = e.getLerpedPos(td);
         double ex = ep.x - px, ez = ep.z - pz;
         float[] sp = toScreen(ex, ez, ppb, rot);
         if (round ? sp[0] * sp[0] + sp[1] * sp[1] > limit * limit : Math.abs(sp[0]) > limit || Math.abs(sp[1]) > limit) continue;
         int ix = Math.round(cx + sp[0]), iy = Math.round(cy + sp[1]);
         if (isPlayer) {
            AbstractClientPlayerEntity op = (AbstractClientPlayerEntity)e;
            c.fill(ix - 4, iy - 4, ix + 4, iy + 4, 0xFFFFFFFF);
            PlayerSkinDrawer.draw(c, op.getSkin(), ix - 3, iy - 3, 6);
            if (names) {
               String n = op.getName().getString();
               small(c, mc, n, ix - mc.textRenderer.getWidth(n) * 0.65F / 2.0F, iy + 5, 0xFFFFFF);
            }
         } else {
            int col = e instanceof Monster ? 0xFFFF4A4A : 0xFFE8E8E8;
            c.fill(ix - 1, iy - 1, ix + 2, iy + 2, 0xFF000000);
            c.fill(ix - 1, iy - 1, ix + 1, iy + 1, col);
         }
      }
      // Waypoints (pinned to the edge when they're farther away)
      if (waypoints) {
         String dim = w.getRegistryKey().getValue().getPath();
         for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
            if (!wp.enabled || !dim.equals(wp.dimension)) continue;
            float[] sp = toScreen(wp.x + 0.5 - px, wp.z + 0.5 - pz, ppb, rot);
            float d = (float)Math.sqrt(sp[0] * sp[0] + sp[1] * sp[1]);
            boolean edge = round ? d > limit : Math.abs(sp[0]) > limit || Math.abs(sp[1]) > limit;
            if (edge) {
               float k = round ? limit / d : limit / Math.max(Math.abs(sp[0]), Math.abs(sp[1]));
               sp[0] *= k;
               sp[1] *= k;
            }
            int ix = Math.round(cx + sp[0]), iy = Math.round(cy + sp[1]), col = 0xFF000000 | wp.color & 0xFFFFFF;
            int h = edge ? 2 : 3;
            c.fill(ix - h - 1, iy - h - 1, ix + h + 1, iy + h + 1, 0xFF000000);
            c.fill(ix - h, iy - h, ix + h, iy + h, col);
         }
      }
      // North, east, south, west around the edge
      String[] dirs = {"N", "E", "S", "W"};
      for (int k = 0; k < 4; k++) {
         double a = Math.toRadians(k * 90.0);
         float[] sp = toScreen(Math.sin(a) * 1000.0, -Math.cos(a) * 1000.0, 1.0F, rot);
         float d = (float)Math.sqrt(sp[0] * sp[0] + sp[1] * sp[1]), rr = s / 2.0F - 1.0F;
         int lx = Math.round(cx + sp[0] / d * rr), ly = Math.round(cy + sp[1] / d * rr);
         GuiStyle.roundedRect(c, lx - 4, ly - 4, 9, 9, 4, 0xE0101016);
         small(c, mc, dirs[k], lx - (k == 3 ? 2.3F : 1.8F), ly - 2.5F, k == 0 ? 0xFF5050 : 0xFFFFFF);
      }
      // You: an arrow pointing where you look
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().rotate(rotate ? 0.0F : (float)Math.toRadians(yaw + 180.0F));
      arrow(c, primary);
      c.getMatrices().popMatrix();
      // Coordinates
      if (coords) {
         String t = MathHelper.floor(p.getX()) + ", " + MathHelper.floor(p.getY()) + ", " + MathHelper.floor(p.getZ()) + "  " + facing(yaw);
         int tw = mc.textRenderer.getWidth(t);
         c.drawTextWithShadow(mc.textRenderer, t, (s + 8 - tw) / 2, s + 10, 0xFFFFFFFF);
      }
   }

   private static float[] toScreen(double dx, double dz, float ppb, float rot) {
      float sx = (float)dx * ppb, sy = (float)dz * ppb;
      float co = MathHelper.cos(rot), si = MathHelper.sin(rot);
      return new float[]{sx * co - sy * si, sx * si + sy * co};
   }

   /** A small pixel arrow pointing up, white with a dark rim. */
   private static void arrow(DrawContext c, int primary) {
      int[][] rows = {{0, 0}, {-1, 1}, {-1, 1}, {-2, 2}, {-2, 2}, {-3, 3}, {-3, -1}, {1, 3}};
      for (int i = 0; i < rows.length; i++) {
         int y = i - 4, a = rows[i][0], b = rows[i][1];
         if (i == 6) {
            c.fill(-4, y, 0, y + 1, 0xFF000000);
            c.fill(1, y, 5, y + 1, 0xFF000000);
            c.fill(-3, y, -1, y + 1, 0xFFFFFFFF);
            c.fill(2, y, 4, y + 1, 0xFFFFFFFF);
            continue;
         }
         if (i == 7) continue;
         c.fill(a - 1, y, b + 2, y + 1, 0xFF000000);
         c.fill(a, y, b + 1, y + 1, i < 3 ? 0xFF000000 | primary : 0xFFFFFFFF);
      }
   }

   private static String facing(float yaw) {
      String[] d = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
      return d[Math.floorMod(Math.round(yaw / 45.0F), 8)];
   }

   private static void small(DrawContext c, MinecraftClient mc, String s, float x, float y, int rgb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.65F, 0.65F);
      c.drawTextWithShadow(mc.textRenderer, s, 0, 0, 0xFF000000 | rgb);
      c.getMatrices().popMatrix();
   }

   // ---- config ----

   private static boolean b(Properties p, String k, boolean d) {
      return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)));
   }

   public static void load(Properties p) {
      enabled = b(p, "minimap", false);
      round = b(p, "minimapRound", true);
      rotate = b(p, "minimapRotate", true);
      caves = b(p, "minimapCaves", true);
      players = b(p, "minimapPlayers", true);
      mobs = b(p, "minimapMobs", true);
      waypoints = b(p, "minimapWaypoints", true);
      coords = b(p, "minimapCoords", true);
      names = b(p, "minimapNames", false);
      try {
         x = Integer.parseInt(p.getProperty("minimapX", "-1").trim());
         y = Integer.parseInt(p.getProperty("minimapY", "6").trim());
         scale = MathHelper.clamp(Float.parseFloat(p.getProperty("minimapScale", "1.0").trim()), 0.4F, 3.0F);
         size = MathHelper.clamp(Integer.parseInt(p.getProperty("minimapSize", "110").trim()), 60, 220);
         zoom = MathHelper.clamp(Integer.parseInt(p.getProperty("minimapZoom", "2").trim()), 1, 4);
      } catch (Exception ignored) {
      }
   }

   public static void save(Properties p) {
      p.setProperty("minimap", String.valueOf(enabled));
      p.setProperty("minimapRound", String.valueOf(round));
      p.setProperty("minimapRotate", String.valueOf(rotate));
      p.setProperty("minimapCaves", String.valueOf(caves));
      p.setProperty("minimapPlayers", String.valueOf(players));
      p.setProperty("minimapMobs", String.valueOf(mobs));
      p.setProperty("minimapWaypoints", String.valueOf(waypoints));
      p.setProperty("minimapCoords", String.valueOf(coords));
      p.setProperty("minimapNames", String.valueOf(names));
      p.setProperty("minimapX", String.valueOf(x));
      p.setProperty("minimapY", String.valueOf(y));
      p.setProperty("minimapScale", String.valueOf(scale));
      p.setProperty("minimapSize", String.valueOf(size));
      p.setProperty("minimapZoom", String.valueOf(zoom));
   }
}
