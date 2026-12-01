package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.WaypointRenderer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

/** Survival: Beacon Range, Sleep Reminder. */
public final class MoreWorld {
   private MoreWorld() {
   }

   static void init() {
   }

   static void tick(MinecraftClient mc) {
      tickBeacons(mc);
      tickSleep(mc);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
      if (on[BEACON_RANGE] && BE_HUD.b()) drawBeaconHud(ctx, mc, editor);
      if (on[SLEEP_REMINDER]) drawSleep(ctx, mc, editor);
   }

   static int previewHeight(int module) {
      return switch (module) {
         case BEACON_RANGE -> 96;
         case SLEEP_REMINDER -> 40;
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      switch (module) {
         case BEACON_RANGE -> previewBeacon(ctx, mc, x, y, w, h);
         case SLEEP_REMINDER -> {
            previewScale = 1.0F;
            previewX = x + (w - sleepW()) / 2.0F;
            previewY = y + (h - 18) / 2.0F;
            drawSleep(ctx, mc, true);
         }
         default -> {
         }
      }
   }

   // ================================================================ Beacon Range

   static final Opt BE_SHOW = Opt.pick(BEACON_RANGE, "be.show", "Draw", new String[]{"Ring at your height", "Full box", "Both"}, 0);
   static final Opt BE_FILL = Opt.bool(BEACON_RANGE, "be.fill", "Fill the walls", false);
   static final Opt BE_XRAY = Opt.bool(BEACON_RANGE, "be.xray", "See through blocks", true);
   static final Opt BE_MODE = Opt.pick(BEACON_RANGE, "be.mode", "Color", new String[]{"By level", "Theme", "Custom"}, 0);
   static final Opt BE_COLOR = Opt.color(BEACON_RANGE, "be.color", "Custom color", 0xFFD54A).when(() -> BE_MODE.i() == 2);
   static final Opt BE_PULSE = Opt.bool(BEACON_RANGE, "be.pulse", "Gentle pulse", true);
   static final Opt BE_DIST = Opt.num(BEACON_RANGE, "be.dist", "Look for beacons within", 2, 16, 8).fmt(v -> v + " chunks");
   static final Opt BE_HUD = Opt.bool(BEACON_RANGE, "be.hud", "In-range readout", true);

   static final Pos P_BEACON = pos("Beacon Range", BEACON_RANGE, Pos.CENTER, 30, MoreWorld::beaconW, () -> 18)
      .room(() -> MinecraftClient.getInstance().textRenderer.getWidth("In beacon range  ·  Level 4  ·  31m to the edge") + 22);

   private static final int[] LEVEL_COLORS = {0xFF9AD0FF, 0xFF6BE38A, 0xFFFFD54A, 0xFFFF7AD9};

   private record Beacon(BlockPos pos, int level, Box box) {
   }

   private static final List<Beacon> beacons = new ArrayList<>();
   private static int beTick;
   private static Object beWorld;

   private static void tickBeacons(MinecraftClient mc) {
      if (!on[BEACON_RANGE] || mc.world == null || mc.player == null) {
         beacons.clear();
         beWorld = null;
         return;
      }
      if (mc.world != beWorld) {
         beWorld = mc.world;
         beTick = 0;
      }
      if (beTick++ % 40 != 0) return;
      beacons.clear();
      ClientWorld w = mc.world;
      int r = BE_DIST.i();
      ChunkPos cp = mc.player.getChunkPos();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            WorldChunk wc = w.getChunkManager().getChunk(cp.x + dx, cp.z + dz, ChunkStatus.FULL, false);
            if (wc == null) continue;
            for (BlockEntity be : wc.getBlockEntities().values()) {
               if (!(be instanceof BeaconBlockEntity)) continue;
               BlockPos p = be.getPos();
               int lv = level(w, p);
               if (lv <= 0) continue;
               // The game's own reach: level * 10 + 10 blocks out, from that far below up to the top of the world
               double d = lv * 10 + 10;
               Box box = new Box(p).expand(d).stretch(0.0, w.getHeight(), 0.0);
               box = new Box(box.minX, Math.max(w.getBottomY(), box.minY), box.minZ, box.maxX, Math.min(w.getTopYInclusive() + 1, box.maxY), box.maxZ);
               beacons.add(new Beacon(p.toImmutable(), lv, box));
            }
         }
      }
   }

   /** How many full pyramid layers sit under the beacon (0-4). */
   private static int level(World w, BlockPos pos) {
      int level = 0;
      for (int i = 1; i <= 4; i++) {
         int y = pos.getY() - i;
         if (y < w.getBottomY()) break;
         boolean ok = true;
         for (int x = pos.getX() - i; x <= pos.getX() + i && ok; x++) {
            for (int z = pos.getZ() - i; z <= pos.getZ() + i; z++) {
               if (!w.getBlockState(new BlockPos(x, y, z)).isIn(BlockTags.BEACON_BASE_BLOCKS)) {
                  ok = false;
                  break;
               }
            }
         }
         if (!ok) break;
         level = i;
      }
      return level;
   }

   private static int beaconColor(int level) {
      return switch (BE_MODE.i()) {
         case 1 -> 0xFF000000 | theme() & 0xFFFFFF;
         case 2 -> BE_COLOR.argb();
         default -> LEVEL_COLORS[Math.max(0, Math.min(3, level - 1))];
      };
   }

   static void renderWorld(WorldRenderContext ctx, MinecraftClient mc) {
      if (!on[BEACON_RANGE] || beacons.isEmpty() || mc.player == null) return;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (matrices == null || consumers == null) return;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      Matrix4f m = matrices.peek().getPositionMatrix();
      boolean xray = BE_XRAY.b();
      float pulse = BE_PULSE.b() ? 0.75F + 0.25F * (float)Math.sin(now() / 500.0) : 1.0F;
      double py = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickProgress(true)).y + 0.05;
      VertexConsumer lines = consumers.getBuffer(WaypointRenderer.lineLayer(xray));
      for (Beacon b : beacons) {
         int c = beaconColor(b.level);
         int lc = alpha(c, pulse);
         Box box = b.box.offset(-cam.x, -cam.y, -cam.z);
         float x0 = (float)box.minX, z0 = (float)box.minZ, x1 = (float)box.maxX, z1 = (float)box.maxZ;
         boolean ring = BE_SHOW.i() != 1, full = BE_SHOW.i() != 0;
         if (ring && py >= b.box.minY && py <= b.box.maxY) {
            float y = (float)(py - cam.y);
            rect(lines, m, x0, z0, x1, z1, y, lc);
         }
         if (full) {
            float y0 = (float)box.minY, y1 = (float)box.maxY;
            rect(lines, m, x0, z0, x1, z1, y0, lc);
            rect(lines, m, x0, z0, x1, z1, y1, lc);
            line(lines, m, x0, y0, z0, x0, y1, z0, lc);
            line(lines, m, x1, y0, z0, x1, y1, z0, lc);
            line(lines, m, x1, y0, z1, x1, y1, z1, lc);
            line(lines, m, x0, y0, z1, x0, y1, z1, lc);
         }
      }
      if (!BE_FILL.b()) return;
      VertexConsumer quads = consumers.getBuffer(WaypointRenderer.quadLayer(xray));
      for (Beacon b : beacons) {
         int fc = alpha(beaconColor(b.level), 0.12F * pulse);
         Box box = b.box.offset(-cam.x, -cam.y, -cam.z);
         float x0 = (float)box.minX, z0 = (float)box.minZ, x1 = (float)box.maxX, z1 = (float)box.maxZ;
         float y0, y1;
         if (BE_SHOW.i() == 0) {
            // A band of wall around your height
            float y = (float)(py - cam.y);
            y0 = Math.max((float)box.minY, y - 1.0F);
            y1 = Math.min((float)box.maxY, y + 2.0F);
            if (y1 <= y0) continue;
         } else {
            y0 = (float)box.minY;
            y1 = (float)box.maxY;
         }
         wall(quads, m, x0, z0, x1, z0, y0, y1, fc);
         wall(quads, m, x1, z0, x1, z1, y0, y1, fc);
         wall(quads, m, x1, z1, x0, z1, y0, y1, fc);
         wall(quads, m, x0, z1, x0, z0, y0, y1, fc);
      }
   }

   private static void line(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, int c) {
      float dx = bx - ax, dy = by - ay, dz = bz - az;
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 1.0E-4F) return;
      dx /= len;
      dy /= len;
      dz /= len;
      vc.vertex(m, ax, ay, az).color(c).normal(dx, dy, dz).lineWidth(2.0F);
      vc.vertex(m, bx, by, bz).color(c).normal(dx, dy, dz).lineWidth(2.0F);
   }

   private static void rect(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, float y, int c) {
      line(vc, m, x0, y, z0, x1, y, z0, c);
      line(vc, m, x1, y, z0, x1, y, z1, c);
      line(vc, m, x1, y, z1, x0, y, z1, c);
      line(vc, m, x0, y, z1, x0, y, z0, c);
   }

   /** A vertical wall from (ax, az) to (bx, bz), drawn from both sides. */
   private static void wall(VertexConsumer vc, Matrix4f m, float ax, float az, float bx, float bz, float y0, float y1, int c) {
      vc.vertex(m, ax, y0, az).color(c);
      vc.vertex(m, bx, y0, bz).color(c);
      vc.vertex(m, bx, y1, bz).color(c);
      vc.vertex(m, ax, y1, az).color(c);
      vc.vertex(m, ax, y1, az).color(c);
      vc.vertex(m, bx, y1, bz).color(c);
      vc.vertex(m, bx, y0, bz).color(c);
      vc.vertex(m, ax, y0, az).color(c);
   }

   /** The text for the readout, or null when there's nothing to say. */
   private static String beaconText(MinecraftClient mc, boolean editor) {
      if (mc.player == null) return null;
      Box pb = mc.player.getBoundingBox();
      Beacon in = null, near = null;
      double inEdge = 0.0, nearDist = Double.MAX_VALUE;
      for (Beacon b : beacons) {
         if (b.box.intersects(pb)) {
            double edge = Math.min(Math.min(mc.player.getX() - b.box.minX, b.box.maxX - mc.player.getX()),
               Math.min(mc.player.getZ() - b.box.minZ, b.box.maxZ - mc.player.getZ()));
            if (in == null || b.level > in.level || b.level == in.level && edge > inEdge) {
               in = b;
               inEdge = edge;
            }
         } else {
            double dx = Math.max(0.0, Math.max(b.box.minX - mc.player.getX(), mc.player.getX() - b.box.maxX));
            double dz = Math.max(0.0, Math.max(b.box.minZ - mc.player.getZ(), mc.player.getZ() - b.box.maxZ));
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < nearDist) {
               nearDist = d;
               near = b;
            }
         }
      }
      if (in != null) return "In beacon range  ·  Level " + in.level + "  ·  " + Math.max(0, (int)Math.floor(inEdge)) + "m to the edge";
      if (near != null) return "Beacon range " + (int)Math.ceil(nearDist) + "m away";
      return editor ? "In beacon range  ·  Level 4  ·  31m to the edge" : null;
   }

   private static int beaconW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      String t = beaconText(mc, true);
      return (t == null ? 60 : mc.textRenderer.getWidth(t)) + 22;
   }

   private static void drawBeaconHud(DrawContext ctx, MinecraftClient mc, boolean editor) {
      String t = beaconText(mc, editor || previewing);
      if (t == null) return;
      boolean inside = t.startsWith("In");
      at(ctx, P_BEACON);
      int w = mc.textRenderer.getWidth(t) + 22;
      panel(ctx, w, 18);
      // A small beacon: a glass box with a beam
      int c = inside ? 0xFF7FE8FF : 0xFF6A7380;
      ctx.fill(5, 9, 12, 14, 0xFF2E3640);
      ctx.fill(6, 10, 11, 13, c);
      ctx.fill(8, 3, 9, 9, alpha(c, 0.8F));
      ctx.drawTextWithShadow(mc.textRenderer, t, 17, 5, inside ? 0xFFFFFFFF : 0xFF9AA4B0);
      VoidCyanClient.resetScale(ctx);
   }

   private static void previewBeacon(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      // Seen from above: the beacon, its range square and you walking in and out
      int size = h - 30, sx = x + (w - size) / 2, sy = y + 4;
      int c = beaconColor(BE_MODE.i() == 0 ? 1 + (int)(now() / 1500L % 4L) : 4);
      float pulse = BE_PULSE.b() ? 0.75F + 0.25F * (float)Math.sin(now() / 500.0) : 1.0F;
      if (BE_FILL.b()) ctx.fill(sx, sy, sx + size, sy + size, alpha(c, 0.15F));
      int lc = alpha(c, pulse);
      ctx.fill(sx, sy, sx + size, sy + 1, lc);
      ctx.fill(sx, sy + size - 1, sx + size, sy + size, lc);
      ctx.fill(sx, sy, sx + 1, sy + size, lc);
      ctx.fill(sx + size - 1, sy, sx + size, sy + size, lc);
      int cx = sx + size / 2, cy = sy + size / 2;
      ctx.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF7FE8FF);
      double a = now() / 1400.0;
      float px = cx + (float)Math.cos(a) * size * 0.62F, pz = cy + (float)Math.sin(a * 0.7) * size * 0.3F;
      boolean inside = Math.abs(px - cx) < size / 2.0F && Math.abs(pz - cy) < size / 2.0F;
      disc(ctx, px, pz, 2.5F, inside ? 0xFFFFFFFF : 0xFFFF6A6A);
      String t = inside ? "In beacon range" : "Out of range";
      ctx.drawCenteredTextWithShadow(mc.textRenderer, t, x + w / 2, y + h - 20, inside ? 0xFFFFFFFF : 0xFF9AA4B0);
      ctx.drawCenteredTextWithShadow(mc.textRenderer, beacons.isEmpty() ? "No beacons nearby right now" : beacons.size() + " beacon(s) nearby",
         x + w / 2, y + h - 10, 0xFF6A7380);
   }

   // ================================================================ Sleep Reminder

   static final Opt SR_SOUND = Opt.bool(SLEEP_REMINDER, "sr.sound", "Sound when you can sleep", true);
   static final Opt SR_BED = Opt.bool(SLEEP_REMINDER, "sr.bed", "Only while carrying a bed", false);
   static final Opt SR_COUNT = Opt.bool(SLEEP_REMINDER, "sr.count", "Countdown before night", true);
   static final Opt SR_LEAD = Opt.num(SLEEP_REMINDER, "sr.lead", "Start the countdown", 1, 10, 3).fmt(v -> v + " min before").when(SR_COUNT::b);
   static final Opt SR_MORNING = Opt.bool(SLEEP_REMINDER, "sr.morning", "Time until morning", true);
   static final Opt SR_PULSE = Opt.bool(SLEEP_REMINDER, "sr.pulse", "Pulse when you can sleep", true);

   static final Pos P_SLEEP = pos("Sleep Reminder", SLEEP_REMINDER, Pos.CENTER, -88, MoreWorld::sleepW, () -> 18);

   private static boolean couldSleep;
   private static long sleepSince;

   private static long timeOfDay(World w) {
      return Math.floorMod(w.getTimeOfDay(), 24000L);
   }

   /** The game's rule: night (a little longer in rain) or any time during thunder. */
   private static boolean canSleep(World w) {
      if (w.isThundering()) return true;
      long t = timeOfDay(w);
      return w.isRaining() ? t >= 12010L && t <= 23991L : t >= 12542L && t <= 23459L;
   }

   private static boolean carryingBed(MinecraftClient mc) {
      for (int i = 0; i < mc.player.getInventory().size(); i++) if (mc.player.getInventory().getStack(i).isIn(ItemTags.BEDS)) return true;
      return false;
   }

   private static boolean active(MinecraftClient mc) {
      return mc.world != null && mc.player != null && mc.world.getRegistryKey() == World.OVERWORLD && (!SR_BED.b() || carryingBed(mc));
   }

   private static void tickSleep(MinecraftClient mc) {
      if (!on[SLEEP_REMINDER] || !active(mc)) {
         couldSleep = false;
         return;
      }
      boolean can = canSleep(mc.world);
      if (can && !couldSleep) {
         sleepSince = now();
         if (SR_SOUND.b()) sound("minecraft:block.note_block.chime", 0.8F, 0.7F);
      }
      couldSleep = can;
   }

   private static String clock(long ticks) {
      long s = Math.max(0L, ticks / 20L);
      return s / 60L + ":" + String.format(java.util.Locale.ROOT, "%02d", s % 60L);
   }

   private static String sleepText(MinecraftClient mc, boolean editor) {
      if (mc.world == null || !active(mc)) return editor ? "You can sleep now  ·  Morning in 6:40" : null;
      World w = mc.world;
      long t = timeOfDay(w);
      if (canSleep(w)) {
         String s = "You can sleep now";
         if (SR_MORNING.b() && !w.isThundering()) s += "  ·  Morning in " + clock(24000L - t);
         return s;
      }
      long start = w.isRaining() ? 12010L : 12542L;
      long until = Math.floorMod(start - t, 24000L);
      if (SR_COUNT.b() && until <= SR_LEAD.i() * 1200L) return "Sleep in " + clock(until);
      return editor ? "Sleep in " + clock(Math.min(until, SR_LEAD.i() * 1200L)) : null;
   }

   private static int sleepW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      String t = sleepText(mc, true);
      return (t == null ? 60 : mc.textRenderer.getWidth(t)) + 22;
   }

   private static void drawSleep(DrawContext ctx, MinecraftClient mc, boolean editor) {
      String t = sleepText(mc, editor || previewing);
      if (t == null) return;
      boolean can = t.startsWith("You");
      at(ctx, P_SLEEP);
      int w = mc.textRenderer.getWidth(t) + 22;
      float glow = can && SR_PULSE.b() ? 0.5F + 0.5F * (float)Math.sin((now() - sleepSince) / 300.0) : 0.0F;
      panel(ctx, w, 18);
      if (glow > 0.0F) ctx.fill(1, 1, w - 1, 17, alpha(theme(), 0.18F * glow));
      // A crescent moon
      ring(ctx, 9.5F, 9.0F, 3.0F, 2.2F, 0.38F, 1.08F, can ? 0xFFFFE9A8 : 0xFF9AA4B0);
      ctx.drawTextWithShadow(mc.textRenderer, t, 17, 5, can ? 0xFFFFFFFF : 0xFFBBC3CC);
      VoidCyanClient.resetScale(ctx);
   }
}
