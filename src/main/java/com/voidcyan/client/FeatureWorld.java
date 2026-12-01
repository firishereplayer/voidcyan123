package com.voidcyan.client;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** World-space drawing for Chunk Borders, Block Overlay and Trajectories (camera-facing ribbons through the debug quad layer). */
public final class FeatureWorld {
   private FeatureWorld() {
   }

   private static MatrixStack.Entry entry;
   private static VertexConsumer buf;
   private static VertexConsumer see;
   private static VertexConsumer cur;
   private static Vec3d cam;
   /** Edges to redraw through blocks: {ax, ay, az, bx, by, bz, thickness, argb}. */
   private static final java.util.List<double[]> seeEdges = new java.util.ArrayList<>();

   /** Set when a frame threw, so a bug can never crash the client every frame. */
   private static boolean broken = false;

   public static void render(WorldRenderContext context) {
      if (broken) return;
      boolean any = FeatureModules.on[FeatureModules.CHUNK] || FeatureModules.on[FeatureModules.OVERLAY] || FeatureModules.on[FeatureModules.TRAJ] || FeatureModules.on[FeatureModules.PIXEL];
      if (!any) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return;
      MatrixStack matrices = context.matrices();
      if (matrices == null || context.consumers() == null) return;
      try {
         entry = matrices.peek();
         cam = mc.gameRenderer.getCamera().getCameraPos();
         // Block Overlay's patterned fill goes in first, under the outline (fetching the debug layer below flushes it)
         if (FeatureModules.on[FeatureModules.OVERLAY] && FeatureModules.overlayFill && FeatureModules.overlayFillStyle > 0) patternFill(mc, context.consumers());
         buf = context.consumers().getBuffer(RenderLayers.debugQuads());
         see = null;
         seeEdges.clear();
         cur = buf;
         if (FeatureModules.on[FeatureModules.CHUNK]) chunkBorders(mc);
         if (FeatureModules.on[FeatureModules.OVERLAY]) blockOverlay(mc);
         if (FeatureModules.on[FeatureModules.TRAJ]) trajectory(mc);
         if (FeatureModules.on[FeatureModules.PIXEL] && FeatureModules.pixelHighlight) pixelHighlight(mc);
         if (!seeEdges.isEmpty()) {
            // Second layer, fetched only after every normal quad is written (fetching a new layer flushes the previous buffer).
            see = context.consumers().getBuffer(RenderLayers.textBackgroundSeeThrough());
            cur = see;
            for (double[] e : seeEdges) {
               edge(new Vec3d(e[0], e[1], e[2]), new Vec3d(e[3], e[4], e[5]), e[6], (int) e[7]);
            }

            cur = buf;
         }
      } catch (Throwable t) {
         broken = true;
         System.err.println("[VoidCyan] Feature world render disabled after error: " + t);
      }
   }

   // ---------------- primitives ----------------

   private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int argb) {
      v(a, argb);
      v(b, argb);
      v(c, argb);
      v(d, argb);
      if (cur == see) {
         // The see-through layer culls back faces, so emit the reverse winding as well.
         v(d, argb);
         v(c, argb);
         v(b, argb);
         v(a, argb);
      }
   }

   private static void v(Vec3d p, int argb) {
      cur.vertex(entry, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
      cur.color(argb);
      if (cur == see) cur.light(15728880);
   }

   /** A camera-facing ribbon between two world points. */
   private static void edge(Vec3d a, Vec3d b, double thickness, int argb) {
      Vec3d dir = b.subtract(a);
      if (dir.lengthSquared() < 1.0e-9) return;
      Vec3d mid = a.add(b).multiply(0.5).subtract(cam);
      Vec3d side = dir.crossProduct(mid);
      if (side.lengthSquared() < 1.0e-12) return;
      side = side.normalize().multiply(thickness * 0.5);
      quad(a.add(side), b.add(side), b.subtract(side), a.subtract(side), argb);
   }

   private static int argb(int rgb, int alpha) {
      return Math.max(0, Math.min(255, alpha)) << 24 | rgb & 0xFFFFFF;
   }

   // ---------------- chunk borders ----------------

   private static void chunkBorders(MinecraftClient mc) {
      int r = Math.max(0, Math.min(4, FeatureModules.chunkRadius));
      int pcx = Math.floorDiv((int) Math.floor(mc.player.getX()), 16);
      int pcz = Math.floorDiv((int) Math.floor(mc.player.getZ()), 16);
      int py = (int) Math.floor(mc.player.getY());
      double y0 = Math.max(mc.world.getBottomY(), py - 40);
      double y1 = Math.min(mc.world.getTopYInclusive() + 1, py + 40);
      int col = FeatureModules.chunkColor;
      double t = 0.03;
      for (int cx = pcx - r; cx <= pcx + r + 1; cx++) {
         for (int cz = pcz - r; cz <= pcz + r + 1; cz++) {
            boolean own = cx >= pcx && cx <= pcx + 1 && cz >= pcz && cz <= pcz + 1;
            edge(new Vec3d(cx * 16.0, y0, cz * 16.0), new Vec3d(cx * 16.0, y1, cz * 16.0), own ? t * 1.6 : t, argb(col, own ? 230 : 120));
         }
      }

      double x0 = pcx * 16.0;
      double z0 = pcz * 16.0;
      int step = FeatureModules.chunkSubchunks ? 16 : 0;
      int from = (int) Math.ceil(y0 / 16.0) * 16;
      if (step > 0) {
         for (int y = from; y <= y1; y += 16) {
            int c = argb(0xFFDD55, 170);
            edge(new Vec3d(x0, y, z0), new Vec3d(x0 + 16, y, z0), t, c);
            edge(new Vec3d(x0 + 16, y, z0), new Vec3d(x0 + 16, y, z0 + 16), t, c);
            edge(new Vec3d(x0 + 16, y, z0 + 16), new Vec3d(x0, y, z0 + 16), t, c);
            edge(new Vec3d(x0, y, z0 + 16), new Vec3d(x0, y, z0), t, c);
         }
      }

      // Own chunk boundary loop at the player's feet level.
      double fy = Math.floor(mc.player.getY());
      int c = argb(col, 220);
      edge(new Vec3d(x0, fy, z0), new Vec3d(x0 + 16, fy, z0), t, c);
      edge(new Vec3d(x0 + 16, fy, z0), new Vec3d(x0 + 16, fy, z0 + 16), t, c);
      edge(new Vec3d(x0 + 16, fy, z0 + 16), new Vec3d(x0, fy, z0 + 16), t, c);
      edge(new Vec3d(x0, fy, z0 + 16), new Vec3d(x0, fy, z0), t, c);
   }

   // ---------------- block overlay ----------------

   /** True when Block Overlay replaces the vanilla outline. */
   public static boolean overlayActive() {
      return FeatureModules.on[FeatureModules.OVERLAY] && !broken;
   }

   private static void blockOverlay(MinecraftClient mc) {
      if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
      World world = mc.world;
      BlockPos pos = hit.getBlockPos();
      BlockState state = world.getBlockState(pos);
      if (state.isAir()) return;
      var shape = state.getOutlineShape(world, pos, ShapeContext.of(mc.player));
      if (shape.isEmpty()) return;
      Box bb = shape.getBoundingBox().offset(pos).expand(0.002);
      boolean[][] exp = overlayFaces(world, pos, state);

      double[][] c = {{bb.minX, bb.maxX}, {bb.minY, bb.maxY}, {bb.minZ, bb.maxZ}};

      if (FeatureModules.overlayFill && FeatureModules.overlayFillStyle == 0) {
         int fa = FeatureModules.overlayFillAlpha;
         int fc = argb(FeatureModules.overlayFillColor, fa);
         for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3;
            int w = (axis + 2) % 3;
            for (int side = 0; side < 2; side++) {
               if (!exp[axis][side]) continue;
               double[] p = new double[3];
               Vec3d[] q = new Vec3d[4];
               int[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
               for (int k = 0; k < 4; k++) {
                  p[axis] = c[axis][side];
                  p[u] = c[u][uv[k][0]];
                  p[w] = c[w][uv[k][1]];
                  q[k] = new Vec3d(p[0], p[1], p[2]);
               }

               quad(q[0], q[1], q[2], q[3], fc);
               quad(q[3], q[2], q[1], q[0], fc);
            }
         }
      }

      if (FeatureModules.overlayOutline && FeatureModules.overlayMode == 2) {
         // Normal: the block's own outline lines (stairs, slabs, fences keep their shape), not drawn through the block
         double th = FeatureModules.overlayThickness * 0.004;
         int oc = FeatureModules.overlayOutlineColor;
         shape.offset(pos.getX(), pos.getY(), pos.getZ()).forEachEdge((x1, y1, z1, x2, y2, z2) -> {
            Vec3d pa = new Vec3d(x1, y1, z1), pb = new Vec3d(x2, y2, z2);
            if (FeatureModules.overlayGlow) {
               edge(pa, pb, th * 7.0, argb(oc, 26));
               edge(pa, pb, th * 3.5, argb(oc, 55));
            }
            edge(pa, pb, th, argb(oc, 255));
         });
      } else if (FeatureModules.overlayOutline) {
         double th = FeatureModules.overlayThickness * 0.004;
         int oc = FeatureModules.overlayOutlineColor;
         for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3;
            int w = (axis + 2) % 3;
            for (int su = 0; su < 2; su++) {
               for (int sw = 0; sw < 2; sw++) {
                  if (!(exp[u][su] || exp[w][sw])) continue;
                  double[] a = new double[3];
                  double[] b = new double[3];
                  a[axis] = c[axis][0];
                  b[axis] = c[axis][1];
                  a[u] = b[u] = c[u][su];
                  a[w] = b[w] = c[w][sw];
                  Vec3d pa = new Vec3d(a[0], a[1], a[2]);
                  Vec3d pb = new Vec3d(b[0], b[1], b[2]);
                  if (FeatureModules.overlayGlow) {
                     edge(pa, pb, th * 7.0, argb(oc, 26));
                     edge(pa, pb, th * 3.5, argb(oc, 55));
                  }

                  edge(pa, pb, th, argb(oc, 255));
                  // Same edge again through the block (no depth test) so the 3D box shows, including the far edges.
                  seeEdges.add(new double[]{pa.x, pa.y, pa.z, pb.x, pb.y, pb.z, th, argb(oc, 90)});
               }
            }
         }
      }
   }

   /** exp[axis][side] (side 0 = min face, 1 = max face): the faces Block Overlay draws on. */
   private static boolean[][] overlayFaces(World world, BlockPos pos, BlockState state) {
      boolean fullCube = state.isOpaqueFullCube();
      boolean exposedMode = FeatureModules.overlayMode == 1;
      boolean[][] exp = new boolean[3][2];
      for (Direction dir : Direction.values()) {
         int axis = dir.getAxis().ordinal();
         int side = dir.getDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
         exp[axis][side] = !exposedMode || !fullCube || !world.getBlockState(pos.offset(dir)).isOpaqueFullCube();
      }
      return exp;
   }

   /** Block Overlay's patterned fill (Cobweb, Telescope, Nebula, Stars, Plasma): textured faces through their own layer. */
   private static void patternFill(MinecraftClient mc, net.minecraft.client.render.VertexConsumerProvider consumers) {
      if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
      int fa = FeatureModules.overlayFillAlpha;
      if (fa <= 0) return;
      World world = mc.world;
      BlockPos pos = hit.getBlockPos();
      BlockState state = world.getBlockState(pos);
      if (state.isAir()) return;
      var shape = state.getOutlineShape(world, pos, ShapeContext.of(mc.player));
      if (shape.isEmpty()) return;
      int style = FeatureModules.overlayFillStyle;
      net.minecraft.util.Identifier tex = OverlayFills.texture(style);
      if (tex == null) return;
      // The patterns carry their own see-through look, so the slider scales them more gently than the solid fill
      float strength = Math.min(1.0F, fa / 255.0F * 2.5F + 0.25F);
      Box bb = shape.getBoundingBox().offset(pos).expand(0.002);
      boolean[][] exp = overlayFaces(world, pos, state);
      double[][] c = {{bb.minX, bb.maxX}, {bb.minY, bb.maxY}, {bb.minZ, bb.maxZ}};
      int[] origin = {pos.getX(), pos.getY(), pos.getZ()};
      double time = System.currentTimeMillis() % 3_600_000L / 1000.0;
      float rep = OverlayFills.repeats(style);
      float[] drift = OverlayFills.drift(style);
      patternFaces(consumers.getBuffer(RenderLayers.text(tex)), c, exp, origin, rep,
         (float)(time * drift[0] % 1.0), (float)(time * drift[1] % 1.0), (int)(255.0F * strength));
      net.minecraft.util.Identifier detail = OverlayFills.detail(style);
      if (detail != null) {
         // The lights again, bigger and drifting the other way, for depth
         patternFaces(consumers.getBuffer(RenderLayers.text(detail)), c, exp, origin, rep * 0.6F,
            (float)(0.37 - time * drift[0] * 0.7 % 1.0), (float)(0.61 - time * drift[1] * 0.7 % 1.0), (int)(255.0F * strength * 0.8F));
      }
   }

   private static void patternFaces(VertexConsumer vc, double[][] c, boolean[][] exp, int[] origin, float rep, float du, float dv, int alpha) {
      int color = alpha << 24 | 0xFFFFFF;
      int[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
      double[][] q = new double[4][3];
      float[][] t = new float[4][2];
      for (int axis = 0; axis < 3; axis++) {
         int u = (axis + 1) % 3;
         int w = (axis + 2) % 3;
         for (int side = 0; side < 2; side++) {
            if (!exp[axis][side]) continue;
            for (int k = 0; k < 4; k++) {
               q[k][axis] = c[axis][side];
               q[k][u] = c[u][uv[k][0]];
               q[k][w] = c[w][uv[k][1]];
               // Block-local coordinates, so the pattern lines up across faces and does not shimmer far from spawn
               t[k][0] = (float)(q[k][u] - origin[u]) * rep + du;
               t[k][1] = (float)(q[k][w] - origin[w]) * rep + dv;
            }
            // Only the winding that faces the camera, so each face is drawn once whatever the layer's culling
            double ax = q[1][0] - q[0][0], ay = q[1][1] - q[0][1], az = q[1][2] - q[0][2];
            double bx = q[2][0] - q[0][0], by = q[2][1] - q[0][1], bz = q[2][2] - q[0][2];
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            boolean front = nx * (cam.x - q[0][0]) + ny * (cam.y - q[0][1]) + nz * (cam.z - q[0][2]) >= 0.0;
            for (int k = 0; k < 4; k++) {
               int i = front ? k : 3 - k;
               vc.vertex(entry, (float)(q[i][0] - cam.x), (float)(q[i][1] - cam.y), (float)(q[i][2] - cam.z))
                  .color(color)
                  .texture(t[i][0], t[i][1])
                  .light(0xF000F0);
            }
         }
      }
   }

   // ---------------- pixel look ----------------

   /** Outlines the single texture pixel under the crosshair on the block face. */
   private static void pixelHighlight(MinecraftClient mc) {
      int[] t = FeatureModules.pixelTarget();
      if (t == null || !(mc.crosshairTarget instanceof BlockHitResult hit)) return;
      Direction d = Direction.values()[t[2]];
      BlockPos bp = hit.getBlockPos();
      double u0 = t[0] / 16.0;
      double u1 = (t[0] + 1) / 16.0;
      double v0 = t[1] / 16.0;
      double v1 = (t[1] + 1) / 16.0;
      double off = 0.004;
      // Sit on the surface that was actually hit, not the full-cube face: slabs, fences, end rods, hoppers,
      // carpets and other partial blocks have their faces inside the block space.
      Vec3d local = hit.getPos().subtract(bp.getX(), bp.getY(), bp.getZ());
      Vec3d[] c = new Vec3d[4];
      double[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
      for (int k = 0; k < 4; k++) {
         double u = uv[k][0];
         double v = uv[k][1];
         double x;
         double y;
         double z;
         switch (d) {
            case UP -> {
               x = u;
               y = local.y + off;
               z = v;
            }
            case DOWN -> {
               x = u;
               y = local.y - off;
               z = v;
            }
            case NORTH -> {
               x = u;
               y = 1 - v;
               z = local.z - off;
            }
            case SOUTH -> {
               x = u;
               y = 1 - v;
               z = local.z + off;
            }
            case WEST -> {
               x = local.x - off;
               y = 1 - v;
               z = u;
            }
            default -> {
               x = local.x + off;
               y = 1 - v;
               z = u;
            }
         }

         c[k] = new Vec3d(bp.getX() + x, bp.getY() + y, bp.getZ() + z);
      }

      int col = argb(0xFFFF55, 255);
      for (int k = 0; k < 4; k++) edge(c[k], c[(k + 1) % 4], 0.012, col);
      quad(c[0], c[1], c[2], c[3], argb(0xFFFF55, 70));
      quad(c[3], c[2], c[1], c[0], argb(0xFFFF55, 70));
   }

   // ---------------- trajectories ----------------

   /**
    * One projectile type with vanilla's numbers: launch speed, gravity, drag in water (0.99 in air for all), whether
    * gravity and drag come before the move (thrown items) or after it (arrows, tridents), the extra launch pitch
    * (potions and bottles go 20 degrees higher), and whether your own motion is added to the launch (not for crossbows).
    */
   private record Shot(double speed, double gravity, double waterDrag, boolean gravityFirst, float roll, boolean inheritsMotion) {
   }

   private static Shot shotFor(net.minecraft.client.network.ClientPlayerEntity p, ItemStack s) {
      boolean using = p.isUsingItem() && p.getActiveItem() == s;
      if (FeatureModules.trajBow && s.isOf(Items.BOW) && using) {
         float pull = net.minecraft.item.BowItem.getPullProgress(p.getItemUseTime());
         return pull < 0.1F ? null : new Shot(pull * 3.0F, 0.05, 0.6, false, 0.0F, true);
      }
      if (FeatureModules.trajBow && s.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(s)) {
         var loaded = s.get(net.minecraft.component.DataComponentTypes.CHARGED_PROJECTILES);
         // Rockets fly their own way (no gravity, they speed up)
         return loaded != null && loaded.contains(Items.FIREWORK_ROCKET) ? null : new Shot(3.15, 0.05, 0.6, false, 0.0F, false);
      }
      if (FeatureModules.trajTrident && s.isOf(Items.TRIDENT) && using && p.getItemUseTime() >= 10
         && net.minecraft.enchantment.EnchantmentHelper.getTridentSpinAttackStrength(s, p) <= 0.0F) {
         return new Shot(2.5, 0.05, 0.99, false, 0.0F, true);
      }
      if (FeatureModules.trajPearl && s.getItem() instanceof net.minecraft.item.EnderPearlItem) return new Shot(1.5, 0.03, 0.8, true, 0.0F, true);
      if (!FeatureModules.trajThrowables) return null;
      if (s.getItem() instanceof net.minecraft.item.SnowballItem || s.getItem() instanceof net.minecraft.item.EggItem) return new Shot(1.5, 0.03, 0.8, true, 0.0F, true);
      if (s.getItem() instanceof net.minecraft.item.ThrowablePotionItem) return new Shot(0.5, 0.05, 0.8, true, -20.0F, true);
      if (s.getItem() instanceof net.minecraft.item.ExperienceBottleItem) return new Shot(0.7, 0.07, 0.8, true, -20.0F, true);
      return null;
   }

   /**
    * Draws where what you're holding will land, simulated tick by tick the way the game moves it: launched from 0.1
    * below your eyes, with your own motion added, stopped by blocks and by the first entity it would hit (that one gets
    * a box). Crossbows with Multishot show all three arrows.
    */
   private static void trajectory(MinecraftClient mc) {
      var p = mc.player;
      ItemStack held = null;
      Shot shot = null;
      for (ItemStack s : new ItemStack[]{p.getMainHandStack(), p.getOffHandStack()}) {
         if (s.isEmpty()) continue;
         shot = shotFor(p, s);
         if (shot != null) {
            held = s;
            break;
         }
      }

      if (shot == null) return;
      // Where the server will launch it from: your current position and rotation (not the smoothed ones the frame is drawn with)
      Vec3d start = new Vec3d(p.getX(), p.getEyeY() - 0.1, p.getZ());
      float pitch = p.getPitch(), yaw = p.getYaw();
      // What the server adds to the launch: your movement last tick (up and down only while in the air)
      Vec3d motion = new Vec3d(p.getX() - p.lastX, p.isOnGround() ? 0.0 : p.getY() - p.lastY, p.getZ() - p.lastZ);
      if (!shot.inheritsMotion()) {
         // Crossbow: straight along your view, Multishot's side arrows 10 degrees to each side
         var loaded = held.get(net.minecraft.component.DataComponentTypes.CHARGED_PROJECTILES);
         int count = loaded == null ? 1 : Math.max(1, loaded.getProjectiles().size());
         Vec3d look = rotation(pitch, yaw), up = rotation(pitch - 90.0F, yaw);
         for (int k = 0; k < count; k++) {
            float off = k == 0 ? 0.0F : (k % 2 == 1 ? -10.0F : 10.0F) * ((k + 1) / 2);
            simulate(mc, start, rotateAround(look, up, off).normalize().multiply(shot.speed()), shot, k == 0);
         }
         return;
      }

      double f = -net.minecraft.util.math.MathHelper.sin(yaw * 0.017453292F) * net.minecraft.util.math.MathHelper.cos(pitch * 0.017453292F);
      double g = -net.minecraft.util.math.MathHelper.sin((pitch + shot.roll()) * 0.017453292F);
      double h = net.minecraft.util.math.MathHelper.cos(yaw * 0.017453292F) * net.minecraft.util.math.MathHelper.cos(pitch * 0.017453292F);
      simulate(mc, start, new Vec3d(f, g, h).normalize().multiply(shot.speed()).add(motion), shot, true);
   }

   /** Entity.getRotationVector: the direction for a pitch and yaw. */
   private static Vec3d rotation(float pitch, float yaw) {
      double pr = Math.toRadians(pitch), yr = Math.toRadians(-yaw);
      double cp = Math.cos(pr);
      return new Vec3d(Math.sin(yr) * cp, -Math.sin(pr), Math.cos(yr) * cp);
   }

   /** v turned by deg degrees around axis. */
   private static Vec3d rotateAround(Vec3d v, Vec3d axis, double deg) {
      if (deg == 0.0) return v;
      Vec3d k = axis.normalize();
      double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
      return v.multiply(c).add(k.crossProduct(v).multiply(s)).add(k.multiply(k.dotProduct(v) * (1.0 - c)));
   }

   /** The last predicted path of the main projectile (the dev test compares it with the real one). */
   public static final java.util.List<Vec3d> LAST_PATH = new java.util.ArrayList<>();

   private static void simulate(MinecraftClient mc, Vec3d pos, Vec3d vel, Shot shot, boolean main) {
      if (main) {
         LAST_PATH.clear();
         LAST_PATH.add(pos);
      }
      int col = FeatureModules.trajColor;
      int line = argb(col, main ? 215 : 130);
      Vec3d prev = pos;
      for (int i = 0; i < 400; i++) {
         // Water as of the start of the tick, like the game's touching-water flag
         boolean water = mc.world.getFluidState(BlockPos.ofFloored(pos)).isIn(net.minecraft.registry.tag.FluidTags.WATER);
         double drag = water ? shot.waterDrag() : 0.99;
         if (shot.gravityFirst()) vel = vel.add(0.0, -shot.gravity(), 0.0).multiply(drag);
         Vec3d next = pos.add(vel);
         BlockHitResult block = mc.world.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
         boolean hitBlock = block.getType() != HitResult.Type.MISS;
         if (hitBlock) next = block.getPos();
         net.minecraft.entity.Entity target = null;
         // Entity boxes grow by the game's margin (0 for the first ticks, up to 0.3); never you or what you ride
         double margin = Math.max(0.0, Math.min(0.3, (i - 2) / 20.0));
         double best = Double.MAX_VALUE;
         Box sweep = new Box(pos, next).expand(1.0);
         for (net.minecraft.entity.Entity e : mc.world.getOtherEntities(mc.player, sweep, en -> en.canBeHitByProjectile() && !en.isSpectator())) {
            if (mc.player.isConnectedThroughVehicle(e)) continue;
            var at = e.getBoundingBox().expand(margin).raycast(pos, next);
            if (at.isPresent() && at.get().squaredDistanceTo(pos) < best) {
               best = at.get().squaredDistanceTo(pos);
               target = e;
               next = at.get();
            }
         }

         if (main) LAST_PATH.add(next);
         // The first stretch starts at your eyes: leave it out so the line doesn't cover the screen
         if (i > 0) edge(prev, next, 0.03, line);
         prev = next;
         if (target != null) {
            boxOutline(target.getBoundingBox(), argb(col, 255));
            ring(next, next.subtract(pos).normalize().multiply(-1.0), 0.22, argb(col, 255));
            return;
         }

         if (hitBlock) {
            ring(next, Vec3d.of(block.getSide().getVector()), 0.25, argb(col, 255));
            return;
         }

         pos = next;
         if (!shot.gravityFirst()) vel = vel.multiply(drag).add(0.0, -shot.gravity(), 0.0);
         if (pos.y < mc.world.getBottomY() - 8) return;
      }
   }

   /** A circle of radius r around c, facing n (just off the surface so it doesn't flicker). */
   private static void ring(Vec3d c, Vec3d n, double r, int argb) {
      if (n.lengthSquared() < 1.0e-9) return;
      n = n.normalize();
      Vec3d u = (Math.abs(n.y) > 0.9 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0)).crossProduct(n).normalize();
      Vec3d w = n.crossProduct(u);
      Vec3d center = c.add(n.multiply(0.02));
      Vec3d last = null;
      for (int i = 0; i <= 24; i++) {
         double a = i * Math.PI * 2.0 / 24.0;
         Vec3d pt = center.add(u.multiply(Math.cos(a) * r)).add(w.multiply(Math.sin(a) * r));
         if (last != null) edge(last, pt, 0.04, argb);
         last = pt;
      }

      double d = r * 0.3;
      edge(center.add(u.multiply(-d)), center.add(u.multiply(d)), 0.04, argb);
      edge(center.add(w.multiply(-d)), center.add(w.multiply(d)), 0.04, argb);
   }

   /** The twelve edges of a box. */
   private static void boxOutline(Box b, int argb) {
      double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
      for (double y : ys) {
         for (double z : zs) edge(new Vec3d(b.minX, y, z), new Vec3d(b.maxX, y, z), 0.03, argb);
         for (double x : xs) edge(new Vec3d(x, y, b.minZ), new Vec3d(x, y, b.maxZ), 0.03, argb);
      }
      for (double x : xs) {
         for (double z : zs) edge(new Vec3d(x, b.minY, z), new Vec3d(x, b.maxY, z), 0.03, argb);
      }
   }
}
