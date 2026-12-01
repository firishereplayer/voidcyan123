package com.voidcyan.client.module;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import com.voidcyan.client.util.WaypointManager;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Matrix4f;

/**
 * Waypoints in the world and on the HUD:
 * - World: a block highlight (translucent box + pulsing outline, optionally through walls) and a beacon-style beam
 *   that fades towards the sky. Far beams are drawn scaled towards the camera so the far plane never cuts them.
 * - HUD: a pin marker (icon, name, distance, height difference; coordinates while you look at it) and a round
 *   badge with an arrow on the screen edge for waypoints that are off screen or behind you.
 * The HUD part is drawn every real frame (not through the HUD FPS cache), so markers never lag behind the camera.
 */
public class WaypointRenderer {
   /** Boxes are only drawn this close; beams and HUD markers work at any distance. */
   private static final double BOX_RANGE = 160.0;
   /** Beams further than this are drawn scaled towards the camera so the far plane doesn't cut them. */
   private static final double BEAM_CLAMP = 96.0;
   /**
    * HUD markers are projected from a point at most this far away in the same direction. The projection matrix
    * clips at the far plane (a few hundred blocks at low render distance), so far waypoints used to fall out as
    * "behind you" exactly when you looked at them.
    */
   private static final double PROJECT_CLAMP = 48.0;

   // ---- Render layers -------------------------------------------------------------

   private static boolean layersBuilt;
   private static RenderLayer linesXray;
   private static RenderLayer quadsXray;

   /** Vanilla's line/quad pipelines with depth testing off, for "Render Through Walls". Null if they can't be built. */
   private static void buildLayers() {
      if (layersBuilt) return;
      layersBuilt = true;
      try {
         RenderPipeline lines = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$linesSnippet())
            .withLocation(Identifier.of("voidcyan", "pipeline/waypoint_lines_xray"))
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();
         RenderPipeline quads = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionColorSnippet())
            .withLocation(Identifier.of("voidcyan", "pipeline/waypoint_quads_xray"))
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();
         linesXray = RenderLayerInvoker.voidcyan$of(
            "voidcyan_waypoint_lines_xray", RenderSetup.builder(lines).layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).translucent().build()
         );
         quadsXray = RenderLayerInvoker.voidcyan$of("voidcyan_waypoint_quads_xray", RenderSetup.builder(quads).translucent().build());
      } catch (Throwable t) {
         linesXray = null;
         quadsXray = null;
      }
   }

   public static RenderLayer lineLayer(boolean xray) {
      buildLayers();
      return xray && linesXray != null ? linesXray : RenderLayers.linesTranslucent();
   }

   public static RenderLayer quadLayer(boolean xray) {
      buildLayers();
      return xray && quadsXray != null ? quadsXray : RenderLayers.debugQuads();
   }

   private static String currentDim(MinecraftClient client) {
      return client.world.getRegistryKey().getValue().getPath();
   }

   /** 0..1, slow breathing used by the beam and the outline. Constant when animations are off. */
   private static float pulse() {
      if (!VoidCyanClient.waypointAnimate) return 0.5F;
      return 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 420.0);
   }

   // ---- World ---------------------------------------------------------------------

   public static void renderAll3D(WorldRenderContext context) {
      if (!VoidCyanClient.isWaypointsEnabled) return;
      if (!VoidCyanClient.waypointBeams && !VoidCyanClient.waypointHighlight) return;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world == null || client.player == null) return;
      MatrixStack matrices = context.matrices();
      VertexConsumerProvider consumers = context.consumers();
      if (matrices == null || consumers == null) return;
      buildLayers();
      String dim = currentDim(client);
      Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
      int worldTop = client.world.getTopYInclusive() + 1;
      float pulse = pulse();

      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (!wp.enabled || !dim.equals(wp.dimension)) continue;
         int rgb = wp.color & 0xFFFFFF;
         double cx = wp.x + 0.5 - cam.x;
         double cz = wp.z + 0.5 - cam.z;
         double horiz = Math.sqrt(cx * cx + cz * cz);
         boolean highlight = VoidCyanClient.waypointHighlight && wp.showBlockDisplay;

         if (highlight && horiz < BOX_RANGE + wp.radius) {
            Box box = new Box(wp.x - wp.radius, wp.y - wp.radius, wp.z - wp.radius, wp.x + wp.radius + 1, wp.y + wp.radius + 1, wp.z + wp.radius + 1)
               .offset(-cam.x, -cam.y, -cam.z);
            if (wp.fillOpacity > 0) {
               int a = (int)(alpha(wp.fillOpacity) * (0.75F + 0.25F * pulse));
               fillBox(consumers.getBuffer(quadLayer(wp.renderThroughWalls)), matrices.peek().getPositionMatrix(), box, a << 24 | rgb);
            }
            if (wp.outlineOpacity > 0) {
               int a = (int)(alpha(wp.outlineOpacity) * (0.6F + 0.4F * pulse));
               // Slightly brighter than the fill so the edges read on any background
               int edge = GuiBlend.mix(rgb, 0xFFFFFF, 0.2F * pulse);
               VertexRendering.drawOutline(
                  matrices, consumers.getBuffer(lineLayer(wp.renderThroughWalls)), VoxelShapes.cuboid(0, 0, 0, box.getLengthX(), box.getLengthY(), box.getLengthZ()),
                  box.minX, box.minY, box.minZ, a << 24 | edge, 2.5F
               );
            }
         }

         if (VoidCyanClient.waypointBeams && wp.showBeam) {
            renderBeam(consumers.getBuffer(quadLayer(wp.renderThroughWalls)), matrices.peek().getPositionMatrix(), wp, cam, horiz, worldTop, rgb, highlight, pulse);
         }
      }
   }

   private static int alpha(int percent) {
      return MathHelper.clamp(percent, 0, 100) * 255 / 100;
   }

   /**
    * Light column from the waypoint up to the build limit: a soft outer glow, the colored beam and a bright core,
    * strongest at the bottom and fading out towards the sky.
    */
   private static void renderBeam(
      VertexConsumer vc, Matrix4f m, WaypointManager.Waypoint wp, Vec3d cam, double horiz, int worldTop, int rgb, boolean aboveBox, float pulse
   ) {
      double bottom = aboveBox ? wp.y + wp.radius + 1.0 : wp.y;
      // Far beams reach higher than the build limit so they still stand out above the horizon
      double top = Math.max(Math.max(bottom + 48.0, worldTop), bottom + horiz * 0.35);
      // Everything is relative to the camera; far beams are scaled towards it (same on-screen size, never clipped)
      double s = horiz > BEAM_CLAMP ? BEAM_CLAMP / horiz : 1.0;
      double bx = (wp.x + 0.5 - cam.x) * s;
      double bz = (wp.z + 0.5 - cam.z) * s;
      double y0 = (bottom - cam.y) * s;
      double y1 = (top - cam.y) * s;
      // Bright part near the ground, then a long fade towards the sky
      double ym = y0 + Math.min(y1 - y0, 28.0 * s);
      double width = VoidCyanClient.waypointBeamWidth / 100.0;
      // Gets wider with distance so it stays easy to spot
      double core = Math.max(0.08, horiz * 0.003) * s * width;
      // Fades out when you're standing right at it, so it doesn't fill the screen
      float near = (float)MathHelper.clamp((horiz - 1.5) / 6.0, 0.12, 1.0);
      float glow = near * (0.82F + 0.18F * pulse);
      int white = GuiBlend.mix(rgb, 0xFFFFFF, 0.55F);

      // Outer glow
      gradColumn(vc, m, bx, bz, y0, ym, core * 3.2, a(60 * glow) | rgb, a(40 * glow) | rgb);
      gradColumn(vc, m, bx, bz, ym, y1, core * 3.2, a(40 * glow) | rgb, rgb);
      // Beam
      gradColumn(vc, m, bx, bz, y0, ym, core, a(185 * glow) | rgb, a(130 * glow) | rgb);
      gradColumn(vc, m, bx, bz, ym, y1, core, a(130 * glow) | rgb, rgb);
      // Hot core
      gradColumn(vc, m, bx, bz, y0, ym, core * 0.4, a(200 * glow) | white, a(90 * glow) | white);
      gradColumn(vc, m, bx, bz, ym, y1, core * 0.4, a(90 * glow) | white, white);
   }

   private static int a(float alpha) {
      return MathHelper.clamp((int)alpha, 0, 255) << 24;
   }

   /** Four sides of a square column; the bottom and top edges get their own colors (a vertical gradient). */
   private static void gradColumn(VertexConsumer vc, Matrix4f m, double x, double z, double y0, double y1, double half, int bottomArgb, int topArgb) {
      float x0 = (float)(x - half), x1 = (float)(x + half), z0 = (float)(z - half), z1 = (float)(z + half);
      float b = (float)y0, t = (float)y1;
      side(vc, m, x0, z0, x1, z0, b, t, bottomArgb, topArgb);
      side(vc, m, x1, z0, x1, z1, b, t, bottomArgb, topArgb);
      side(vc, m, x1, z1, x0, z1, b, t, bottomArgb, topArgb);
      side(vc, m, x0, z1, x0, z0, b, t, bottomArgb, topArgb);
   }

   private static void side(VertexConsumer vc, Matrix4f m, float ax, float az, float bx, float bz, float b, float t, int bottomArgb, int topArgb) {
      vc.vertex(m, ax, b, az).color(bottomArgb);
      vc.vertex(m, bx, b, bz).color(bottomArgb);
      vc.vertex(m, bx, t, bz).color(topArgb);
      vc.vertex(m, ax, t, az).color(topArgb);
   }

   public static void fillBox(VertexConsumer vc, Matrix4f m, Box b, int argb) {
      float x0 = (float)b.minX, y0 = (float)b.minY, z0 = (float)b.minZ, x1 = (float)b.maxX, y1 = (float)b.maxY, z1 = (float)b.maxZ;
      quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, argb);
      quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, argb);
      quad(vc, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, argb);
      quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, argb);
      quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, argb);
      quad(vc, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, argb);
   }

   private static void quad(
      VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int argb
   ) {
      vc.vertex(m, ax, ay, az).color(argb);
      vc.vertex(m, bx, by, bz).color(argb);
      vc.vertex(m, cx, cy, cz).color(argb);
      vc.vertex(m, dx, dy, dz).color(argb);
   }

   // ---- HUD -----------------------------------------------------------------------

   public static String formatDistance(double d) {
      return d < 1000.0 ? String.format("%.0fm", d) : String.format("%.1fkm", d / 1000.0);
   }

   /** One waypoint on the HUD this frame: where it projects to, plus where the layout pass moved its marker or arrow. */
   private static final class Shown {
      final WaypointManager.Waypoint wp;
      final double dist;
      final int dy;
      final boolean onScreen;
      final float sx, sy;
      final double ang;
      /** Marker pushed up this far (GUI px) so it doesn't cover a nearer one. */
      float lift;
      /** Fade in "Only when looking" mode (1 otherwise). */
      float alpha = 1.0F;
      /** Edge arrow: badge center and which edge (0 top, 1 bottom, 2 left, 3 right). */
      float ex, ey;
      int side;

      Shown(WaypointManager.Waypoint wp, double dist, int dy, boolean onScreen, float sx, float sy, double ang) {
         this.wp = wp;
         this.dist = dist;
         this.dy = dy;
         this.onScreen = onScreen;
         this.sx = sx;
         this.sy = sy;
         this.ang = ang;
      }
   }

   /** Fade (0..1) of each marker in "Only when looking" mode. */
   private static final java.util.Map<WaypointManager.Waypoint, Float> LOOK = new java.util.IdentityHashMap<>();
   private static long lastFrame;

   public static void renderHud(DrawContext ctx) {
      if (!VoidCyanClient.waypointMarkers && !VoidCyanClient.waypointArrows) return;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null || client.options.hudHidden) return;
      // Markers stay while the chat is open (handy for reading coordinates), not over other screens
      if (client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;
      if (WaypointManager.waypoints.isEmpty()) return;
      String dim = currentDim(client);
      TextRenderer tr = client.textRenderer;
      int sw = ctx.getScaledWindowWidth();
      int sh = ctx.getScaledWindowHeight();
      Camera camera = client.gameRenderer.getCamera();
      Vec3d cam = camera.getCameraPos();
      double yaw = Math.toRadians(camera.getYaw());
      double pitch = Math.toRadians(camera.getPitch());
      Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
      float scale = VoidCyanClient.waypointMarkerScale / 100.0F;
      int maxDist = VoidCyanClient.waypointMaxDistance;
      int playerY = client.player.getBlockPos().getY();

      List<Shown> shown = new ArrayList<>();
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (!wp.enabled || !wp.showLabel || !dim.equals(wp.dimension)) continue;
         Vec3d target = new Vec3d(wp.x + 0.5, wp.y + 0.5, wp.z + 0.5);
         Vec3d rel = target.subtract(cam);
         double dist = rel.length();
         if (maxDist > 0 && dist > maxDist) continue;
         boolean inFront = dist < 1.0E-3 || rel.dotProduct(forward) > dist * 0.02;
         float sx = 0, sy = 0;
         boolean onScreen = false;
         double ang;
         if (inFront) {
            // Same direction, but close enough that the far plane never clips it
            Vec3d probe = dist > PROJECT_CLAMP ? cam.add(rel.multiply(PROJECT_CLAMP / dist)) : target;
            Vec3d p = client.gameRenderer.project(probe);
            sx = (float)((p.x * 0.5 + 0.5) * sw);
            sy = (float)((1.0 - (p.y * 0.5 + 0.5)) * sh);
            boolean finite = Double.isFinite(p.x) && Double.isFinite(p.y);
            onScreen = finite && sx >= 0 && sx <= sw && sy >= 0 && sy <= sh;
            ang = finite ? Math.atan2(sy - sh / 2.0, sx - sw / 2.0) : -Math.PI / 2.0;
         } else {
            // Behind you: point the way you'd turn
            float yawTo = (float)(Math.toDegrees(Math.atan2(rel.z, rel.x)) - 90.0);
            float relYaw = MathHelper.wrapDegrees(yawTo - camera.getYaw());
            ang = Math.toRadians(relYaw) - Math.PI / 2.0;
         }
         shown.add(new Shown(wp, dist, wp.y - playerY, onScreen, sx, sy, ang));
      }
      if (shown.isEmpty()) return;

      // The on-screen marker nearest the crosshair (within reach) is the one you're looking at
      boolean onlyLook = VoidCyanClient.waypointOnlyLook;
      Shown looked = null;
      // "Only when looking" is forgiving: anywhere near the crosshair counts
      double best = onlyLook ? Math.max(16.0 * Math.max(1.0F, scale), Math.min(sw, sh) * 0.08) : 16.0 * Math.max(1.0F, scale);
      if (VoidCyanClient.waypointMarkers) {
         for (Shown s : shown) {
            if (!s.onScreen) continue;
            double d = Math.hypot(s.sx - sw / 2.0, s.sy - sh / 2.0);
            if (d < best) {
               best = d;
               looked = s;
            }
         }
      }

      // Only when looking: each marker fades in while you aim at it and out when you look away
      long now = System.nanoTime();
      float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
      lastFrame = now;
      if (onlyLook) {
         java.util.Map<WaypointManager.Waypoint, Float> next = new java.util.IdentityHashMap<>();
         for (Shown s : shown) {
            float cur = LOOK.getOrDefault(s.wp, 0.0F);
            float target = s == looked ? 1.0F : 0.0F;
            cur = target > cur ? Math.min(target, cur + dt * 7.0F) : Math.max(target, cur - dt * 5.0F);
            s.alpha = cur;
            if (cur > 0.0F) next.put(s.wp, cur);
         }
         LOOK.clear();
         LOOK.putAll(next);
         // Hidden markers neither draw nor push the others around
         shown.removeIf(s -> s.onScreen && s.alpha <= 0.01F);
         if (shown.isEmpty()) return;
      } else {
         LOOK.clear();
      }

      // Layout, most important first: the looked-at marker, then nearest first. Later ones move out of the way.
      List<Shown> order = new ArrayList<>(shown);
      order.sort((x, y) -> Double.compare(x.dist, y.dist));
      if (looked != null) {
         order.remove(looked);
         order.add(0, looked);
      }
      List<float[]> taken = new ArrayList<>();
      for (Shown s : order) {
         if (s.onScreen) {
            if (VoidCyanClient.waypointMarkers) placeMarker(tr, s, s == looked, scale, taken);
         } else if (VoidCyanClient.waypointArrows) {
            placeArrow(tr, s, sw, sh, scale, taken);
         }
      }

      // Draw far to near so nearer ones end up on top; the looked-at one last of all
      shown.sort((x, y) -> Double.compare(y.dist, x.dist));
      for (Shown s : shown) {
         if (s != looked) draw(ctx, tr, s, false, sw, sh, scale);
      }
      if (looked != null) draw(ctx, tr, looked, true, sw, sh, scale);
   }

   private static boolean overlaps(float[] a, float[] b) {
      return a[0] < b[2] + 1 && a[2] > b[0] - 1 && a[1] < b[3] + 1 && a[3] > b[1] - 1;
   }

   /** The pill's size in its own units: {width, height}. */
   private static int[] markerSize(TextRenderer tr, Shown s, boolean lookedAt) {
      WaypointManager.Waypoint wp = s.wp;
      boolean names = VoidCyanClient.waypointNames || lookedAt;
      int content = 14;
      if (names) content += 3 + tr.getWidth(name(wp));
      if (wp.showDistance) content += 5 + tr.getWidth(formatDistance(s.dist));
      String h = height(s.dy);
      if (!h.isEmpty()) content += 5 + tr.getWidth(h);
      int w = content + 8;
      boolean coords = lookedAt && VoidCyanClient.waypointCoordsOnLook;
      if (coords) w = Math.max(w, tr.getWidth(coordText(wp)) + 10);
      return new int[]{w, coords ? 27 : 16};
   }

   private static String coordText(WaypointManager.Waypoint wp) {
      return "X " + wp.x + "  Y " + wp.y + "  Z " + wp.z;
   }

   /** Pushes the marker's pill up until it's clear of the ones already placed (the dot stays on the spot). */
   private static void placeMarker(TextRenderer tr, Shown s, boolean lookedAt, float scale, List<float[]> taken) {
      float k = scale * (lookedAt ? 1.08F : 1.0F);
      int[] size = markerSize(tr, s, lookedAt);
      float hw = (size[0] / 2.0F + 1) * k;
      float bottom = s.sy - 5 * k;
      float top = bottom - (size[1] + 2) * k;
      float lift = 0;
      for (int tries = 0; tries < 12; tries++) {
         float[] r = {s.sx - hw, top - lift, s.sx + hw, bottom - lift};
         float[] hit = null;
         for (float[] t : taken) {
            if (overlaps(r, t)) {
               hit = t;
               break;
            }
         }
         if (hit == null) break;
         lift += r[3] - hit[1] + 2;
         if (lift > 140) break;
      }
      s.lift = Math.min(lift, 140);
      taken.add(new float[]{s.sx - hw, top - s.lift, s.sx + hw, bottom - s.lift});
   }

   /** Puts the arrow badge on the screen edge (clear of the hotbar) and slides it along the edge if it would overlap. */
   private static void placeArrow(TextRenderer tr, Shown s, int sw, int sh, float scale, List<float[]> taken) {
      double ux = Math.cos(s.ang), uy = Math.sin(s.ang);
      float m = 20.0F * scale;
      // Keep clear of the hotbar, hearts and hunger at the bottom
      float minX = m, maxX = sw - m, minY = m, maxY = sh - Math.max(m, 48.0F);
      double cx = sw / 2.0, cy = sh / 2.0;
      double tx = ux > 1e-4 ? (maxX - cx) / ux : ux < -1e-4 ? (minX - cx) / ux : Double.MAX_VALUE;
      double ty = uy > 1e-4 ? (maxY - cy) / uy : uy < -1e-4 ? (minY - cy) / uy : Double.MAX_VALUE;
      double t = Math.min(tx, ty);
      s.ex = (float)(cx + ux * t);
      s.ey = (float)(cy + uy * t);
      s.side = ty <= tx ? (uy < 0 ? 0 : 1) : (ux < 0 ? 2 : 3);
      boolean horizontal = s.side <= 1;
      float baseX = s.ex, baseY = s.ey;
      for (int j = 0; j <= 40; j++) {
         // 0, +6, -6, +12, -12 ... along the edge
         float off = (j + 1) / 2 * 6.0F * (j % 2 == 1 ? 1 : -1);
         if (horizontal) s.ex = MathHelper.clamp(baseX + off, minX, maxX);
         else s.ey = MathHelper.clamp(baseY + off, minY, maxY);
         float[] r = arrowRect(tr, s, scale);
         boolean clear = true;
         for (float[] o : taken) {
            if (overlaps(r, o)) {
               clear = false;
               break;
            }
         }
         if (clear) break;
      }
      taken.add(arrowRect(tr, s, scale));
   }

   private static String arrowLabel(Shown s) {
      boolean names = VoidCyanClient.waypointNames;
      return (names ? name(s.wp) : "") + (s.wp.showDistance ? (names ? " " : "") + formatDistance(s.dist) : "");
   }

   /** Label position next to the badge, in the badge's own units: {x, y}. */
   private static int[] labelPos(int side, int lw) {
      return switch (side) {
         case 0 -> new int[]{-lw / 2, 13};
         case 1 -> new int[]{-lw / 2, -21};
         case 2 -> new int[]{13, -4};
         default -> new int[]{-13 - lw, -4};
      };
   }

   private static float[] arrowRect(TextRenderer tr, Shown s, float k) {
      float x0 = -12, y0 = -12, x1 = 12, y1 = 12;
      String label = arrowLabel(s);
      if (!label.isEmpty()) {
         int lw = tr.getWidth(label);
         int[] p = labelPos(s.side, lw);
         x0 = Math.min(x0, p[0] - 3);
         x1 = Math.max(x1, p[0] + lw + 3);
         y0 = Math.min(y0, p[1] - 2);
         y1 = Math.max(y1, p[1] + 10);
      }
      return new float[]{s.ex + x0 * k, s.ey + y0 * k, s.ex + x1 * k, s.ey + y1 * k};
   }

   /** Draws one marker at a screen spot with the current settings (settings preview in the waypoint screen). */
   public static void drawPreview(DrawContext ctx, WaypointManager.Waypoint wp, int x, int y, double dist, int dy, boolean lookedAt) {
      float scale = Math.min(VoidCyanClient.waypointMarkerScale / 100.0F, 1.25F);
      drawMarker(ctx, MinecraftClient.getInstance().textRenderer, new Shown(wp, dist, dy, true, x, y, 0.0), wp.color & 0xFFFFFF, lookedAt, scale);
   }

   private static void draw(DrawContext ctx, TextRenderer tr, Shown s, boolean lookedAt, int sw, int sh, float scale) {
      int rgb = s.wp.color & 0xFFFFFF;
      if (s.onScreen) {
         if (VoidCyanClient.waypointMarkers) drawMarker(ctx, tr, s, rgb, lookedAt, scale);
      } else if (VoidCyanClient.waypointArrows) {
         drawEdgeArrow(ctx, tr, s, rgb, sw, scale);
      }
   }

   private static String name(WaypointManager.Waypoint wp) {
      return wp.name == null || wp.name.isBlank() ? "Waypoint" : wp.name;
   }

   /** "▲12" / "▼40" when the waypoint is noticeably above or below you, else "". */
   private static String height(int dy) {
      if (Math.abs(dy) < 4) return "";
      return (dy > 0 ? "▲" : "▼") + Math.abs(dy);
   }

   /** A pin: the pill with icon, name, distance and height floats above a dot on the exact spot. */
   private static void drawMarker(DrawContext ctx, TextRenderer tr, Shown s, int rgb, boolean lookedAt, float scale) {
      WaypointManager.Waypoint wp = s.wp;
      // Fades when you're standing on it
      float fade = (float)MathHelper.clamp((s.dist - 1.5) / 4.0, 0.22, 1.0) * s.alpha;
      if (fade <= 0.025F) return;
      // Pops in slightly as it fades in
      scale *= 0.88F + 0.12F * s.alpha;
      int a = (int)(fade * 255);
      boolean names = VoidCyanClient.waypointNames || lookedAt;
      String name = names ? name(wp) : "";
      String distText = wp.showDistance ? formatDistance(s.dist) : "";
      String heightText = height(s.dy);
      boolean coords = lookedAt && VoidCyanClient.waypointCoordsOnLook;
      int[] size = markerSize(tr, s, lookedAt);
      int w = size[0], h = size[1];
      if (lookedAt) scale *= 1.08F;
      // Lifted markers keep a thin line down to their spot
      int lift = Math.round(s.lift / scale);
      int x0 = -w / 2;
      int y0 = -6 - h - lift;

      var m = ctx.getMatrices();
      m.pushMatrix();
      m.translate(s.sx, s.sy);
      m.scale(scale, scale);

      int bg = (int)(a * (lookedAt ? 0.82F : 0.66F)) << 24 | 0x0C0D12;
      int border = (int)(a * (lookedAt ? 0.95F : 0.55F)) << 24 | rgb;
      if (lift > 0) ctx.fill(0, y0 + h + 1, 1, -2, (int)(a * 0.5F) << 24 | rgb);
      pill(ctx, x0 - 1, y0 - 1, w + 2, h + 2, 5, border);
      pill(ctx, x0, y0, w, h, 4, bg);
      // Pointer down to the spot
      for (int i = 0; i < 3; i++) ctx.fill(-3 + i, y0 + h + 1 + i, 3 - i, y0 + h + 2 + i, border);
      // The spot itself
      ctx.fill(-2, -2, 2, 2, a << 24 | 0x0C0D12);
      ctx.fill(-1, -1, 1, 1, a << 24 | rgb);

      // Icon (12px) on the left
      ItemStack icon = WaypointManager.getIconStack(wp.iconItem);
      if (s.alpha > 0.5F) {
      m.pushMatrix();
      m.translate(x0 + 4, y0 + 2);
      m.scale(0.75F, 0.75F);
      ctx.drawItemWithoutEntity(icon, 0, 0);
      m.popMatrix();
      }

      int tx = x0 + 4 + 14;
      int ty = y0 + 4;
      if (!name.isEmpty()) {
         ctx.drawTextWithShadow(tr, name, tx + 3, ty, a << 24 | 0xFFFFFF);
         tx += 3 + tr.getWidth(name);
      }
      if (!distText.isEmpty()) {
         ctx.drawTextWithShadow(tr, distText, tx + 5, ty, a << 24 | GuiBlend.mix(rgb, 0xFFFFFF, 0.25F));
         tx += 5 + tr.getWidth(distText);
      }
      if (!heightText.isEmpty()) {
         ctx.drawTextWithShadow(tr, heightText, tx + 5, ty, a << 24 | 0x9AA3B5);
      }
      if (coords) {
         String ct = coordText(wp);
         ctx.fill(x0 + 4, y0 + 14, x0 + w - 4, y0 + 15, (int)(a * 0.25F) << 24 | rgb);
         ctx.drawTextWithShadow(tr, ct, x0 + (w - tr.getWidth(ct)) / 2, y0 + 17, a << 24 | 0xB4BAC6);
      }
      m.popMatrix();
   }

   /** Round badge with the icon on the screen edge, an arrow pointing the way and the name/distance next to it. */
   private static void drawEdgeArrow(DrawContext ctx, TextRenderer tr, Shown s, int rgb, int sw, float scale) {
      double ux = Math.cos(s.ang), uy = Math.sin(s.ang);
      int argb = 0xFF000000 | rgb;

      var m = ctx.getMatrices();
      m.pushMatrix();
      m.translate(s.ex, s.ey);
      m.scale(scale, scale);

      // Arrow just outside the badge, pointing the way
      m.pushMatrix();
      m.translate((float)(ux * 13.0), (float)(uy * 13.0));
      m.rotate((float)(s.ang + Math.PI / 2.0));
      ctx.drawTextWithShadow(tr, "▲", -tr.getWidth("▲") / 2, -4, argb);
      m.popMatrix();

      // Badge with the icon
      pill(ctx, -9, -9, 18, 18, 9, 0xE0000000 | rgb);
      pill(ctx, -8, -8, 16, 16, 8, 0xD80C0D12);
      m.pushMatrix();
      m.translate(-6, -6);
      m.scale(0.75F, 0.75F);
      ctx.drawItemWithoutEntity(WaypointManager.getIconStack(s.wp.iconItem), 0, 0);
      m.popMatrix();

      String label = arrowLabel(s);
      if (!label.isEmpty()) {
         int lw = tr.getWidth(label);
         int[] p = labelPos(s.side, lw);
         // Keep it on screen
         float minX = (2 - s.ex) / scale, maxX = (sw - 2 - s.ex) / scale - lw;
         int lx = (int)MathHelper.clamp(p[0], minX, Math.max(minX, maxX));
         pill(ctx, lx - 3, p[1] - 2, lw + 6, 12, 3, 0xA00C0D12);
         ctx.drawTextWithShadow(tr, label, lx, p[1], argb);
      }
      m.popMatrix();
   }

   /** Rounded rectangle that's always rounded (the GUI style only rounds in the Cool profile). */
   private static void pill(DrawContext ctx, int x, int y, int w, int h, int r, int argb) {
      if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
      r = Math.min(r, Math.min(w, h) / 2);
      for (int i = 0; i < r; i++) {
         double d = r - i - 0.5;
         int in = (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - d * d)));
         ctx.fill(x + in, y + i, x + w - in, y + i + 1, argb);
         ctx.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, argb);
      }
      ctx.fill(x, y + r, x + w, y + h - r, argb);
   }

   /** Small color helper (kept here so the world renderer doesn't depend on the GUI classes). */
   private static final class GuiBlend {
      static int mix(int a, int b, float t) {
         t = MathHelper.clamp(t, 0.0F, 1.0F);
         int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
         int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
         int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
         return r << 16 | g << 8 | bl;
      }
   }
}
