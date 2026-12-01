package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class PlayerTrailManager {
   /** Trail looks, in the order the settings list them. Saved by number, so new ones go on the end. */
   public static final String[] STYLES = {"Line", "Ribbon", "Glow", "Rainbow", "Comet", "Orbs", "Helix", "Sparkle", "Lightning", "Dashed", "Twin", "Wave"};
   public static final int LINE = 0, RIBBON = 1, GLOW = 2, RAINBOW = 3, COMET = 4, ORBS = 5, HELIX = 6, SPARKLE = 7, LIGHTNING = 8, DASHED = 9,
      TWIN = 10, WAVE = 11;
   private static final int LIGHT = 15728880;
   private static final Map<UUID, PlayerTrailManager.TrailData> trails = new HashMap<>();
   /** Players the server just teleported (your ender pearls, /tp): their next point starts a new piece of trail. */
   private static final java.util.Set<UUID> teleported = new java.util.HashSet<>();
   private static net.minecraft.client.world.ClientWorld lastWorld;
   private static MatrixStack.Entry E;
   private static float RX, RY, RZ, UX, UY, UZ;

   /** The server moved this player (position packet): don't draw a line across the jump. */
   public static void onTeleport(UUID player) {
      teleported.add(player);
   }

   private PlayerTrailManager() {
   }

   public static String styleName(int style) {
      return STYLES[Math.floorMod(style, STYLES.length)];
   }

   public static void updateTrails() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null && client.player != null) {
         // Another world or dimension: the old trail belongs there
         if (client.world != lastWorld) {
            lastWorld = client.world;
            trails.clear();
            teleported.clear();
         }
         long now = System.currentTimeMillis();
         float trailDuration = VoidCyanClient.playerTrailDuration * 1000.0F;
         if (VoidCyanClient.playerTrailShowSelf) {
            if (!trails.containsKey(client.player.getUuid())) {
               trails.put(client.player.getUuid(), new PlayerTrailManager.TrailData(client.player.getUuid()));
            }
         } else {
            trails.remove(client.player.getUuid());
         }

         if (VoidCyanClient.playerTrailShowOthers) {
            client.world.getPlayers().forEach(player -> {
               if (player != client.player && !trails.containsKey(player.getUuid())) {
                  trails.put(player.getUuid(), new PlayerTrailManager.TrailData(player.getUuid()));
               }
            });
         }

         trails.values()
            .forEach(
               trail -> {
                  PlayerEntity player = client.world.getPlayerByUuid(trail.playerUUID);
                  if (player != null) {
                     boolean shouldAddPoint = false;
                     if (trail.positions.isEmpty()) {
                        shouldAddPoint = true;
                     } else {
                        PlayerTrailManager.TrailPoint lastPoint = trail.positions.get(trail.positions.size() - 1);
                        long timeSinceLast = now - lastPoint.timestamp;
                        shouldAddPoint = timeSinceLast >= 100L;
                        double distFromLast = Math.sqrt(
                           Math.pow(player.getX() - lastPoint.x, 2.0) + Math.pow(player.getY() - lastPoint.y, 2.0) + Math.pow(player.getZ() - lastPoint.z, 2.0)
                        );
                        if (distFromLast > 0.1) {
                           shouldAddPoint = true;
                        }
                     }

                     if (shouldAddPoint) {
                        // A teleport (told by the server, or a jump too far to walk in one step) breaks the line
                        boolean jump = teleported.remove(trail.playerUUID);
                        if (!trail.positions.isEmpty()) {
                           PlayerTrailManager.TrailPoint last = trail.positions.get(trail.positions.size() - 1);
                           double d = VoidCyanClient.playerTrailTeleportDistance;
                           if (player.squaredDistanceTo(last.x, last.y - getTrailAnchorHeight(player), last.z) >= d * d) jump = true;
                        }
                        boolean gap = jump && VoidCyanClient.playerTrailHideTeleports && !trail.positions.isEmpty();
                        if (gap && VoidCyanClient.playerTrailClearOnTeleport) {
                           trail.positions.clear();
                           gap = false;
                        }
                        double nx = player.getX(), ny = player.getY() + getTrailAnchorHeight(player), nz = player.getZ();
                        double travel = 0.0;
                        if (!trail.positions.isEmpty()) {
                           PlayerTrailManager.TrailPoint last = trail.positions.get(trail.positions.size() - 1);
                           travel = last.travel + (gap ? 0.0 : Math.sqrt((nx - last.x) * (nx - last.x) + (ny - last.y) * (ny - last.y) + (nz - last.z) * (nz - last.z)));
                        }
                        trail.positions.add(new PlayerTrailManager.TrailPoint(nx, ny, nz, now, gap, travel));
                     }
                  }

                  trail.positions.removeIf(p -> (float)(now - p.timestamp) > trailDuration);
               }
            );
         trails.entrySet().removeIf(entry -> entry.getValue().positions.isEmpty());
      }
   }

   public static void renderTrails(WorldRenderContext context) {
      if (!trails.isEmpty()) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.world != null) {
            MatrixStack matrices = context.matrices();
            VertexConsumerProvider consumers = context.consumers();
            if (consumers != null) {
               int style = Math.floorMod(VoidCyanClient.playerTrailStyle, STYLES.length);
               if (style != LINE) {
                  renderStyled(client, consumers, style);
                  return;
               }
               Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
               long now = System.currentTimeMillis();
               float trailDuration = VoidCyanClient.playerTrailDuration * 1000.0F;
               VertexConsumer lineConsumer = consumers.getBuffer(RenderLayers.lines());

               for (PlayerTrailManager.TrailData trail : trails.values()) {
                  trail.positions.removeIf(p -> (float)(now - p.timestamp) > trailDuration);
                  if (trail.positions.size() >= 2) {
                     int color = VoidCyanClient.playerTrailColor;
                     int r = color >> 16 & 0xFF;
                     int g = color >> 8 & 0xFF;
                     int b = color & 0xFF;

                     for (int i = 1; i < trail.positions.size(); i++) {
                        PlayerTrailManager.TrailPoint previous = trail.positions.get(i - 1);
                        PlayerTrailManager.TrailPoint point = trail.positions.get(i);
                        if (point.breakBefore) continue;
                        float age = (float)(now - point.timestamp) / 1000.0F;
                        float alpha = Math.max(0.0F, 1.0F - age / VoidCyanClient.playerTrailDuration);
                        int alphaInt = Math.round(alpha * 255.0F);
                        float x1 = (float)(previous.x - cameraPos.x);
                        float y1 = (float)(previous.y - cameraPos.y);
                        float z1 = (float)(previous.z - cameraPos.z);
                        float x2 = (float)(point.x - cameraPos.x);
                        float y2 = (float)(point.y - cameraPos.y);
                        float z2 = (float)(point.z - cameraPos.z);
                        float normalX = x2 - x1;
                        float normalY = y2 - y1;
                        float normalZ = z2 - z1;
                        float length = (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
                        if (!(length < 1.0E-4F)) {
                           normalX /= length;
                           normalY /= length;
                           normalZ /= length;
                           Matrix4f matrix = matrices.peek().getPositionMatrix();
                           addLineVertex(lineConsumer, matrix, x1, y1, z1, r, g, b, alphaInt, normalX, normalY, normalZ);
                           addLineVertex(lineConsumer, matrix, x2, y2, z2, r, g, b, alphaInt, normalX, normalY, normalZ);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static double getTrailAnchorHeight(PlayerEntity player) {
      return switch (VoidCyanClient.playerTrailAnchor) {
         case 0 -> player.getHeight() * 0.88;
         case 2 -> 0.12;
         default -> player.getHeight() * 0.5;
      };
   }

   private static void addLineVertex(
      VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, int r, int g, int b, int alpha, float normalX, float normalY, float normalZ
   ) {
      consumer.vertex(matrix, x, y, z).color(r, g, b, alpha).normal(normalX, normalY, normalZ).lineWidth(6.0F);
   }

   // ---- Styled trails --------------------------------------------------------------------------------------------

   /** One trail ready to draw: camera-relative points (oldest first, the player last), how bright each is, and how far walked. */
   private static final class Path {
      final int n;
      final float[] x, y, z, a, travel, fromHead;
      final boolean[] brk;
      final long[] seed;
      /** Directions across the trail at each point: n1 level with the ground, n2 square to it and the trail. */
      final float[] n1x, n1y, n1z, n2x, n2y, n2z;

      Path(int n) {
         this.n = n;
         this.x = new float[n];
         this.y = new float[n];
         this.z = new float[n];
         this.a = new float[n];
         this.travel = new float[n];
         this.fromHead = new float[n];
         this.brk = new boolean[n];
         this.seed = new long[n];
         this.n1x = new float[n];
         this.n1y = new float[n];
         this.n1z = new float[n];
         this.n2x = new float[n];
         this.n2y = new float[n];
         this.n2z = new float[n];
      }
   }

   private static void renderStyled(MinecraftClient client, VertexConsumerProvider consumers, int style) {
      Camera cam = client.gameRenderer.getCamera();
      Vec3d camPos = cam.getCameraPos();
      basis(cam);
      long now = System.currentTimeMillis();
      float duration = Math.max(0.1F, VoidCyanClient.playerTrailDuration);
      float td = client.getRenderTickCounter().getTickProgress(false);
      boolean firstPerson = client.options.getPerspective().isFirstPerson();
      List<Path> paths = new ArrayList<>();
      for (PlayerTrailManager.TrailData trail : trails.values()) {
         trail.positions.removeIf(p -> (float)(now - p.timestamp) > duration * 1000.0F);
         List<PlayerTrailManager.TrailPoint> pts = trail.positions;
         if (pts.isEmpty()) continue;
         // The player's own spot right now, so the trail reaches them instead of stopping a step behind
         PlayerEntity player = client.world.getPlayerByUuid(trail.playerUUID);
         Vec3d head = null;
         PlayerTrailManager.TrailPoint last = pts.get(pts.size() - 1);
         if (player != null && !(player == client.player && firstPerson)) {
            Vec3d lp = player.getLerpedPos(td);
            Vec3d h = new Vec3d(lp.x, lp.y + getTrailAnchorHeight(player), lp.z);
            if (h.squaredDistanceTo(last.x, last.y, last.z) < 4.0) head = h;
         }
         int n = pts.size() + (head != null ? 1 : 0);
         if (n < 2) continue;
         Path p = new Path(n);
         for (int i = 0; i < pts.size(); i++) {
            PlayerTrailManager.TrailPoint q = pts.get(i);
            p.x[i] = (float)(q.x - camPos.x);
            p.y[i] = (float)(q.y - camPos.y);
            p.z[i] = (float)(q.z - camPos.z);
            p.a[i] = Math.max(0.0F, 1.0F - (now - q.timestamp) / 1000.0F / duration);
            p.travel[i] = (float)q.travel;
            p.brk[i] = i == 0 || q.breakBefore;
            p.seed[i] = q.timestamp * 31L + i;
         }
         if (head != null) {
            int i = n - 1;
            p.x[i] = (float)(head.x - camPos.x);
            p.y[i] = (float)(head.y - camPos.y);
            p.z[i] = (float)(head.z - camPos.z);
            p.a[i] = 1.0F;
            p.travel[i] = (float)(last.travel + head.distanceTo(new Vec3d(last.x, last.y, last.z)));
            p.seed[i] = now;
         }
         for (int i = 0; i < n; i++) {
            // Fade out what passes right by the camera (your own trail in first person)
            float d = MathHelper.sqrt(p.x[i] * p.x[i] + p.y[i] * p.y[i] + p.z[i] * p.z[i]);
            p.a[i] *= MathHelper.clamp((d - 0.5F) / 1.2F, 0.0F, 1.0F);
            p.fromHead[i] = p.travel[n - 1] - p.travel[i];
         }
         frames(p);
         paths.add(p);
      }
      if (paths.isEmpty()) return;
      int col = VoidCyanClient.playerTrailColor & 0xFFFFFF;
      float t = (float)(now % 3_600_000L) / 1000.0F;
      // Switching layers ends the last buffer, so all the solid parts first, then all the glows
      VertexConsumer vc = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.white()));
      for (Path p : paths) bands(vc, p, style, col, t, now);
      VertexConsumer gc = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.glow()));
      for (Path p : paths) glows(gc, p, style, col, t);
   }

   /** Camera right / up vectors for the sparkles and orbs. */
   private static void basis(Camera cam) {
      Vector3f right = cam.getRotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
      Vector3f up = cam.getRotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
      RX = right.x;
      RY = right.y;
      RZ = right.z;
      UX = up.x;
      UY = up.y;
      UZ = up.z;
      E = new MatrixStack().peek();
   }

   /** The two directions across the trail at every point (from the points around it in the same piece). */
   private static void frames(Path p) {
      for (int i = 0; i < p.n; i++) {
         int a = i > 0 && !p.brk[i] ? i - 1 : i, b = i + 1 < p.n && !p.brk[i + 1] ? i + 1 : i;
         float tx = p.x[b] - p.x[a], ty = p.y[b] - p.y[a], tz = p.z[b] - p.z[a];
         float tl = MathHelper.sqrt(tx * tx + ty * ty + tz * tz);
         if (tl < 1.0E-5F) {
            tx = 1.0F;
            ty = 0.0F;
            tz = 0.0F;
         } else {
            tx /= tl;
            ty /= tl;
            tz /= tl;
         }
         // n1 = t x up (level), or t x east when the trail goes straight up or down
         float ax = -tz, ay = 0.0F, az = tx;
         float al = MathHelper.sqrt(ax * ax + az * az);
         if (al < 0.2F) {
            ax = 0.0F;
            ay = tz;
            az = -ty;
            al = MathHelper.sqrt(ay * ay + az * az);
         }
         ax /= al;
         ay /= al;
         az /= al;
         p.n1x[i] = ax;
         p.n1y[i] = ay;
         p.n1z[i] = az;
         p.n2x[i] = ay * tz - az * ty;
         p.n2y[i] = az * tx - ax * tz;
         p.n2z[i] = ax * ty - ay * tx;
      }
   }

   private static float rnd(long seed, int k) {
      float v = MathHelper.sin((seed % 100000L) * 12.9898F + k * 78.233F) * 43758.547F;
      return v - (float)Math.floor(v);
   }

   private static int argb(int rgb, float a) {
      return (int)(MathHelper.clamp(a, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   private static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   private static void v(VertexConsumer vc, float x, float y, float z, int argb, float u, float w) {
      vc.vertex(E, x, y, z).color(argb).texture(u, w).overlay(OverlayTexture.DEFAULT_UV).light(LIGHT).normal(E, 0.0F, 1.0F, 0.0F);
   }

   /** A quad seen from both sides. */
   private static void quad(VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
      float dx, float dy, float dz, int ca, int cb, int cc, int cd) {
      v(vc, ax, ay, az, ca, 0.0F, 1.0F);
      v(vc, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, ax, ay, az, ca, 0.0F, 1.0F);
   }

   /** A camera-facing square of the glow image. */
   private static void sprite(VertexConsumer vc, float x, float y, float z, float s, int argb) {
      if ((argb >>> 24) < 2) return;
      quad(vc, x - RX * s - UX * s, y - RY * s - UY * s, z - RZ * s - UZ * s, x + RX * s - UX * s, y + RY * s - UY * s, z + RZ * s - UZ * s,
         x + RX * s + UX * s, y + RY * s + UY * s, z + RZ * s + UZ * s, x - RX * s + UX * s, y - RY * s + UY * s, z - RZ * s + UZ * s, argb, argb, argb, argb);
   }

   /** A four point twinkle facing the camera. */
   private static void star(VertexConsumer vc, float x, float y, float z, float s, int argb) {
      if ((argb >>> 24) < 2) return;
      float th = s * 0.14F;
      quad(vc, x - RX * s - UX * th, y - RY * s - UY * th, z - RZ * s - UZ * th, x + RX * s - UX * th, y + RY * s - UY * th, z + RZ * s - UZ * th,
         x + RX * s + UX * th, y + RY * s + UY * th, z + RZ * s + UZ * th, x - RX * s + UX * th, y - RY * s + UY * th, z - RZ * s + UZ * th, argb, argb, argb, argb);
      quad(vc, x - RX * th - UX * s, y - RY * th - UY * s, z - RZ * th - UZ * s, x + RX * th - UX * s, y + RY * th - UY * s, z + RZ * th - UZ * s,
         x + RX * th + UX * s, y + RY * th + UY * s, z + RZ * th + UZ * s, x - RX * th + UX * s, y - RY * th + UY * s, z - RZ * th + UZ * s, argb, argb, argb, argb);
   }

   /**
    * A camera-facing band through the points (x, y, z), w = half width and c = argb at each. A segment is drawn into
    * point i unless skip[i]. soft: the edges fade out (a glow); otherwise solid.
    */
   private static void band(VertexConsumer vc, int n, float[] x, float[] y, float[] z, float[] w, int[] c, boolean[] skip, boolean soft) {
      float[] sx = new float[n], sy = new float[n], sz = new float[n];
      for (int i = 0; i < n; i++) {
         int a = i > 0 && !skip[i] ? i - 1 : i, b = i + 1 < n && !skip[i + 1] ? i + 1 : i;
         float tx = x[b] - x[a], ty = y[b] - y[a], tz = z[b] - z[a];
         // side = trail direction x (from the camera to the point)
         float ox = ty * z[i] - tz * y[i], oy = tz * x[i] - tx * z[i], oz = tx * y[i] - ty * x[i];
         float l = MathHelper.sqrt(ox * ox + oy * oy + oz * oz);
         if (l < 1.0E-6F) {
            if (i > 0) {
               sx[i] = sx[i - 1];
               sy[i] = sy[i - 1];
               sz[i] = sz[i - 1];
            }
            continue;
         }
         sx[i] = ox / l;
         sy[i] = oy / l;
         sz[i] = oz / l;
      }
      for (int i = 1; i < n; i++) {
         if (skip[i]) continue;
         int ca = c[i - 1], cb = c[i];
         if ((ca >>> 24) < 2 && (cb >>> 24) < 2) continue;
         float wa = w[i - 1], wb = w[i];
         float ax = x[i - 1], ay = y[i - 1], az = z[i - 1], bx = x[i], by = y[i], bz = z[i];
         float pax = sx[i - 1] * wa, pay = sy[i - 1] * wa, paz = sz[i - 1] * wa, pbx = sx[i] * wb, pby = sy[i] * wb, pbz = sz[i] * wb;
         if (!soft) {
            quad(vc, ax - pax, ay - pay, az - paz, bx - pbx, by - pby, bz - pbz, bx + pbx, by + pby, bz + pbz, ax + pax, ay + pay, az + paz, ca, cb, cb, ca);
         } else {
            int ea = ca & 0xFFFFFF, eb = cb & 0xFFFFFF;
            quad(vc, ax - pax, ay - pay, az - paz, bx - pbx, by - pby, bz - pbz, bx, by, bz, ax, ay, az, ea, eb, cb, ca);
            quad(vc, ax, ay, az, bx, by, bz, bx + pbx, by + pby, bz + pbz, ax + pax, ay + pay, az + paz, ca, cb, eb, ea);
         }
      }
   }

   /** The path itself as a band with half width w (scaled by fn per point) and color from fc. */
   private static void pathBand(VertexConsumer vc, Path p, float w, int rgb, float alpha, boolean soft, boolean[] skip) {
      float[] ws = new float[p.n];
      int[] cs = new int[p.n];
      for (int i = 0; i < p.n; i++) {
         ws[i] = w;
         cs[i] = argb(rgb, p.a[i] * alpha);
      }
      band(vc, p.n, p.x, p.y, p.z, ws, cs, skip == null ? p.brk : skip, soft);
   }

   /** How far from the player a point is, eased in so shapes that circle the trail start small at the player. */
   private static float pinch(Path p, int i) {
      return MathHelper.clamp(p.fromHead[i] * 2.5F, 0.0F, 1.0F);
   }

   private static void bands(VertexConsumer vc, Path p, int style, int col, float t, long now) {
      int n = p.n;
      int bright = mix(col, 0xFFFFFF, 0.5F);
      switch (style) {
         case RIBBON -> {
            pathBand(vc, p, 0.1F, col, 0.85F, true, null);
            pathBand(vc, p, 0.035F, bright, 0.9F, false, null);
         }
         case GLOW -> {
            pathBand(vc, p, 0.34F, col, 0.32F, true, null);
            pathBand(vc, p, 0.07F, bright, 0.9F, true, null);
         }
         case RAINBOW -> {
            float[] ws = new float[n];
            int[] cs = new int[n], core = new int[n];
            for (int i = 0; i < n; i++) {
               int hue = MathHelper.hsvToRgb(((p.travel[i] * 0.12F - t * 0.35F) % 1.0F + 1.0F) % 1.0F, 0.78F, 1.0F) & 0xFFFFFF;
               ws[i] = 0.13F;
               cs[i] = argb(hue, p.a[i] * 0.9F);
               core[i] = argb(mix(hue, 0xFFFFFF, 0.6F), p.a[i] * 0.8F);
            }
            band(vc, n, p.x, p.y, p.z, ws, cs, p.brk, true);
            float[] thin = new float[n];
            java.util.Arrays.fill(thin, 0.03F);
            band(vc, n, p.x, p.y, p.z, thin, core, p.brk, false);
         }
         case COMET -> {
            float[] ws = new float[n], wc = new float[n];
            int[] cs = new int[n], core = new int[n];
            for (int i = 0; i < n; i++) {
               float k = p.a[i] * p.a[i];
               ws[i] = 0.04F + 0.26F * k;
               wc[i] = 0.01F + 0.06F * k;
               cs[i] = argb(mix(col, 0xFFFFFF, k * 0.35F), p.a[i]);
               core[i] = argb(0xFFFFFF, p.a[i] * k);
            }
            band(vc, n, p.x, p.y, p.z, ws, cs, p.brk, true);
            band(vc, n, p.x, p.y, p.z, wc, core, p.brk, true);
         }
         case ORBS -> pathBand(vc, p, 0.014F, col, 0.35F, false, null);
         case HELIX -> {
            for (int s = 0; s < 2; s++) {
               float[] hx = new float[n], hy = new float[n], hz = new float[n], ws = new float[n];
               int[] cs = new int[n];
               for (int i = 0; i < n; i++) {
                  float ang = p.travel[i] * 4.2F - t * 4.0F + s * MathHelper.PI;
                  float r = 0.22F * pinch(p, i), cos = MathHelper.cos(ang) * r, sin = MathHelper.sin(ang) * r;
                  hx[i] = p.x[i] + p.n1x[i] * cos + p.n2x[i] * sin;
                  hy[i] = p.y[i] + p.n1y[i] * cos + p.n2y[i] * sin;
                  hz[i] = p.z[i] + p.n1z[i] * cos + p.n2z[i] * sin;
                  ws[i] = 0.045F;
                  cs[i] = argb(s == 0 ? col : bright, p.a[i]);
               }
               band(vc, n, hx, hy, hz, ws, cs, p.brk, true);
            }
            pathBand(vc, p, 0.012F, col, 0.3F, false, null);
         }
         case SPARKLE -> {
            pathBand(vc, p, 0.05F, col, 0.45F, true, null);
            for (int i = 0; i < n; i++) {
               float[] o = sparkle(p, i, t);
               if (o != null) star(vc, o[0], o[1], o[2], 0.11F * o[4], argb(bright, o[3]));
            }
         }
         case LIGHTNING -> {
            // Corners every 0.45 blocks walked, thrown sideways at random and redrawn a few times a second
            int[] keys = new int[n];
            int k = 0;
            for (int i = 0; i < n; i++) {
               if (i == 0 || i == n - 1 || p.brk[i] || (int)(p.travel[i] / 0.45F) != (int)(p.travel[keys[k - 1]] / 0.45F)) keys[k++] = i;
            }
            long bucket = now / 70L;
            float[] lx = new float[k], ly = new float[k], lz = new float[k], ws = new float[k], wg = new float[k];
            int[] cs = new int[k], gs = new int[k];
            boolean[] skip = new boolean[k];
            for (int j = 0; j < k; j++) {
               int i = keys[j];
               float amp = j == k - 1 ? 0.0F : 0.32F * pinch(p, i);
               float u = (rnd(bucket * 7919L + (long)(p.travel[i] / 0.45F), 1) - 0.5F) * amp, w = (rnd(bucket * 7919L + (long)(p.travel[i] / 0.45F), 2) - 0.5F) * amp;
               lx[j] = p.x[i] + p.n1x[i] * u + p.n2x[i] * w;
               ly[j] = p.y[i] + p.n1y[i] * u + p.n2y[i] * w;
               lz[j] = p.z[i] + p.n1z[i] * u + p.n2z[i] * w;
               skip[j] = p.brk[i];
               ws[j] = 0.03F;
               wg[j] = 0.16F;
               cs[j] = argb(mix(col, 0xFFFFFF, 0.65F), p.a[i]);
               gs[j] = argb(col, p.a[i] * 0.45F);
            }
            band(vc, k, lx, ly, lz, wg, gs, skip, true);
            band(vc, k, lx, ly, lz, ws, cs, skip, false);
         }
         case DASHED -> {
            boolean[] skip = p.brk.clone();
            for (int i = 1; i < n; i++) {
               float mid = (p.travel[i] + p.travel[i - 1]) * 0.5F;
               if (((mid * 1.6F - t * 1.2F) % 1.0F + 1.0F) % 1.0F > 0.55F) skip[i] = true;
            }
            pathBand(vc, p, 0.09F, col, 0.9F, true, skip);
            pathBand(vc, p, 0.03F, bright, 0.95F, false, skip);
         }
         case TWIN -> {
            for (int s = -1; s <= 1; s += 2) {
               float[] hx = new float[n], hy = new float[n], hz = new float[n], ws = new float[n];
               int[] cs = new int[n];
               for (int i = 0; i < n; i++) {
                  float off = 0.16F * s * (0.25F + 0.75F * pinch(p, i));
                  hx[i] = p.x[i] + p.n1x[i] * off;
                  hy[i] = p.y[i] + p.n1y[i] * off;
                  hz[i] = p.z[i] + p.n1z[i] * off;
                  ws[i] = 0.04F;
                  cs[i] = argb(bright, p.a[i]);
               }
               band(vc, n, hx, hy, hz, ws, cs, p.brk, true);
            }
            pathBand(vc, p, 0.2F, col, 0.16F, true, null);
         }
         case WAVE -> {
            float[] hx = new float[n], hy = new float[n], hz = new float[n], ws = new float[n], wc = new float[n];
            int[] cs = new int[n], core = new int[n];
            for (int i = 0; i < n; i++) {
               float off = MathHelper.sin(p.travel[i] * 4.5F - t * 5.0F) * 0.18F * pinch(p, i);
               hx[i] = p.x[i] + p.n2x[i] * off;
               hy[i] = p.y[i] + p.n2y[i] * off;
               hz[i] = p.z[i] + p.n2z[i] * off;
               ws[i] = 0.09F;
               wc[i] = 0.025F;
               cs[i] = argb(col, p.a[i] * 0.9F);
               core[i] = argb(bright, p.a[i]);
            }
            band(vc, n, hx, hy, hz, ws, cs, p.brk, true);
            band(vc, n, hx, hy, hz, wc, core, p.brk, false);
         }
         default -> pathBand(vc, p, 0.05F, col, 1.0F, false, null);
      }
   }

   /** Where a point's sparkle sits right now {x, y, z, alpha, size}, or null when that point has none. */
   private static float[] sparkle(Path p, int i, float t) {
      long seed = p.seed[i];
      if (i == p.n - 1 || rnd(seed, 0) > 0.3F) return null;
      float rise = (1.0F - p.a[i]) * 0.45F;
      float ox = (rnd(seed, 1) - 0.5F) * 0.55F, oy = (rnd(seed, 2) - 0.5F) * 0.55F + rise, oz = (rnd(seed, 3) - 0.5F) * 0.55F;
      float tw = 0.3F + 0.7F * Math.abs(MathHelper.sin(t * 5.0F + rnd(seed, 4) * 20.0F));
      return new float[]{p.x[i] + ox, p.y[i] + oy, p.z[i] + oz, p.a[i] * tw, 0.6F + 0.8F * rnd(seed, 5)};
   }

   private static void glows(VertexConsumer gc, Path p, int style, int col, float t) {
      int n = p.n;
      int bright = mix(col, 0xFFFFFF, 0.55F);
      switch (style) {
         case COMET -> {
            int i = n - 1;
            sprite(gc, p.x[i], p.y[i], p.z[i], 0.5F, argb(col, 0.55F * p.a[i]));
            sprite(gc, p.x[i], p.y[i], p.z[i], 0.18F, argb(bright, 0.9F * p.a[i]));
         }
         case ORBS -> {
            // An orb every half block walked, so they stay put where you were
            for (int i = 1; i < n; i++) {
               if (p.brk[i]) continue;
               float t0 = p.travel[i - 1], t1 = p.travel[i];
               for (float m = (float)Math.ceil(t0 / 0.5F) * 0.5F; m <= t1 && t1 > t0; m += 0.5F) {
                  float f = (m - t0) / (t1 - t0);
                  float x = p.x[i - 1] + (p.x[i] - p.x[i - 1]) * f, y = p.y[i - 1] + (p.y[i] - p.y[i - 1]) * f, z = p.z[i - 1] + (p.z[i] - p.z[i - 1]) * f;
                  float a = p.a[i - 1] + (p.a[i] - p.a[i - 1]) * f;
                  float bob = MathHelper.sin(t * 3.0F + m * 2.0F) * 0.05F;
                  sprite(gc, x, y + bob, z, 0.14F + 0.14F * a, argb(col, a * 0.75F));
                  sprite(gc, x, y + bob, z, 0.06F + 0.03F * a, argb(bright, a));
               }
            }
         }
         case HELIX -> {
            for (int i = 1; i < n; i++) {
               if (p.brk[i] || (int)(p.travel[i] / 0.6F) == (int)(p.travel[i - 1] / 0.6F)) continue;
               sprite(gc, p.x[i], p.y[i], p.z[i], 0.12F, argb(col, p.a[i] * 0.5F));
            }
         }
         case SPARKLE -> {
            for (int i = 0; i < n; i++) {
               float[] o = sparkle(p, i, t);
               if (o != null) sprite(gc, o[0], o[1], o[2], 0.1F * o[4], argb(col, o[3] * 0.8F));
            }
         }
         case GLOW -> {
            int i = n - 1;
            sprite(gc, p.x[i], p.y[i], p.z[i], 0.4F, argb(col, 0.4F * p.a[i]));
         }
         default -> {
         }
      }
   }

   private static class TrailData {
      final UUID playerUUID;
      final List<PlayerTrailManager.TrailPoint> positions;

      TrailData(UUID playerUUID) {
         this.playerUUID = playerUUID;
         this.positions = new ArrayList<>();
      }
   }

   private static class TrailPoint {
      final double x;
      final double y;
      final double z;
      final long timestamp;
      /** No line from the point before (a teleport happened in between). */
      final boolean breakBefore;
      /** How far the player had walked along this trail when they were here (patterns stay put on the ground). */
      final double travel;

      TrailPoint(double x, double y, double z, long timestamp, boolean breakBefore, double travel) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.timestamp = timestamp;
         this.breakBefore = breakBefore;
         this.travel = travel;
      }
   }
}
