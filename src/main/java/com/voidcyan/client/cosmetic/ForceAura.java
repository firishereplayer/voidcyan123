package com.voidcyan.client.cosmetic;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Force Auras: a 3D effect around the player (yours and other VoidCyan players'): bubble, energy shields, a rising flame
 * aura, a galaxy, spirit orbs (shards, swords, trails) and the elements (fire circle, ice spikes, void, storm). Drawn
 * emissive and see-through; Size, Transparency, Speed and color come from the Force Aura settings.
 */
public final class ForceAura {
   public static final String[] STYLES = {
      "Bubble", "Energy Shield", "Bubble Shield", "Flame Aura", "Galaxy", "Spirit Shards", "Spirit Swords", "Spirit Blades", "Spirit Trails",
      "Fire Circle", "Ice Spikes", "Void", "Storm",
      "Hologram", "Liquid Glass", "Helix", "Atom", "Orbs", "Rings", "Runes", "Crystals", "Spiral", "Scanner",
      "Sigil", "Crown", "Cage", "Vortex", "Pulse", "Fireflies", "Aurora", "Petals"
   };
   /**
    * The styles drawn here, then the body shells, then FIRST_ATTACK up to FIREFLIES: retired (they belong to the Attack
    * Aura module, which is separate), kept only so the indexes after them stay put. New styles go on the end.
    */
   public static final int BASE = 13, HOLOGRAM = 13, LIQUID_GLASS = 14, FIRST_ATTACK = 15, FIREFLIES = 28, AURORA = 29, PETALS = 30;
   /** What each style is, for the wardrobe cards. */
   public static final String[] KINDS = {
      "Soap bubble", "Energy shield", "Energy shield", "Flames", "Stars", "Spirit orbs", "Spirit orbs", "Spirit orbs", "Spirit orbs",
      "Element", "Element", "Element", "Element",
      "Body shell", "Body shell", "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Attack aura",
      "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Attack aura", "Lights", "Light curtain", "Petals"
   };
   /** Each style's own color (Use Cosmetic Color swaps in the player's cosmetic color). */
   public static final int[] NATURAL = {
      0x9AE6FF, 0x3AD8FF, 0x6ADFFF, 0xFF6A14, 0x8A5CFF, 0xB070FF, 0xCFEFFF, 0xCFEFFF, 0x4AF0FF, 0xFF5A14, 0x9AE8FF, 0x8A2CFF, 0x9AA8C0,
      0x4AE0FF, 0xCFEFFF, 0xF2FAFF, 0xF2FAFF, 0x6AE8FF, 0x7CC8FF, 0xC89CFF, 0xC070FF, 0x6AF0D0, 0x4AE0FF,
      0xB48CFF, 0xFFD45A, 0x5AE8FF, 0x7AF0C0, 0xFF5A8A, 0xD8FF6A, 0x5AFFB0, 0xFFA8D0
   };
   private static final int LIGHT = 15728880;
   private static final int TRAIL_ORBS = 5;
   private static final long TRAIL_MS = 2000L;

   /** Spirit Trails: where each player's orbs were (world x, y, z, time ms), so trails stay where the orbs went. */
   private static final Map<Integer, Trails> TRAILS = new HashMap<>();

   private static final class Trails {
      @SuppressWarnings("unchecked")
      final ArrayDeque<double[]>[] pts = new ArrayDeque[TRAIL_ORBS];
      long last;

      Trails() {
         for (int i = 0; i < TRAIL_ORBS; i++) this.pts[i] = new ArrayDeque<>();
      }
   }

   /** One player's aura this frame (camera-relative feet position, size, timing, colors). */
   private record Ctx(VertexConsumerProvider vcp, net.minecraft.entity.Entity p, float fx, float fy, float fz, double wx, double wy, double wz, float h, float w, float t,
                      float s, float a, int color, boolean natural, long nowMs, Vec3d camPos) {
   }

   // Camera right / up vectors for billboards, and an identity matrix entry (positions are already camera-relative)
   private static float RX, RY, RZ, UX, UY, UZ;
   private static Entry E;

   private ForceAura() {
   }

   public static void render(WorldRenderContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      VertexConsumerProvider vcp = ctx.consumers();
      if (mc.player == null || mc.world == null || vcp == null) {
         TRAILS.clear();
         return;
      }
      Camera cam = mc.gameRenderer.getCamera();
      Vec3d camPos = cam.getCameraPos();
      basis(cam);
      float td = mc.getRenderTickCounter().getTickProgress(false);
      boolean firstPerson = mc.options.getPerspective().isFirstPerson() && !Cosmetics.showInFirstPerson;
      long nowMs = System.currentTimeMillis();
      float seconds = (float)(nowMs % 3_600_000L) / 1000.0F;
      float alpha = 1.0F - MathHelper.clamp(Cosmetics.forceTransparency, 0, 95) / 100.0F;
      Set<Integer> seen = new HashSet<>();
      for (PlayerEntity p : mc.world.getPlayers()) {
         Loadout l = CosmeticSync.loadoutFor(p);
         if (l == null || !listed(l.force) || p.isInvisible() || p.isSpectator()) continue;
         if (p == mc.player && firstPerson) continue;
         if (p.squaredDistanceTo(mc.player) > 64.0 * 64.0) continue;
         seen.add(p.getId());
         Vec3d pos = p.getLerpedPos(td);
         boolean natural = !Cosmetics.forceCosmeticColor;
         int color = natural ? NATURAL[l.force] : l.tint();
         Ctx c = new Ctx(vcp, p, (float)(pos.x - camPos.x), (float)(pos.y - camPos.y), (float)(pos.z - camPos.z), pos.x, pos.y, pos.z, p.getHeight(), p.getWidth(),
            seconds * Cosmetics.forceSpeed + p.getId() * 1.37F, Cosmetics.forceSize, alpha, color, natural, nowMs, camPos);
         if (l.force == HOLOGRAM || l.force == LIQUID_GLASS) continue;
         draw(c, l.force);
      }
      TRAILS.keySet().retainAll(seen);
   }

   /** Camera right / up vectors for the billboards. */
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

   /** Whether a style is a Force Aura style (not one of the retired Attack Aura slots). */
   public static boolean listed(int style) {
      return style >= 0 && style < STYLES.length && (style < FIRST_ATTACK || style >= FIREFLIES);
   }

   /** The saved pick if it is still a Force Aura style, otherwise the first one. */
   public static int own(int style) {
      return listed(style) ? style : 0;
   }

   /** The Force Aura styles' names, in wardrobe order, for the Style picker. */
   public static String[] names() {
      return java.util.stream.IntStream.range(0, STYLES.length).filter(ForceAura::listed).mapToObj(i -> STYLES[i]).toArray(String[]::new);
   }

   private static void draw(Ctx c, int style) {
      {
         switch (style) {
            case 0 -> bubble(c);
            case 1 -> shield(c, false);
            case 2 -> shield(c, true);
            case 3 -> flameAura(c);
            case 4 -> galaxy(c);
            case 5 -> shards(c);
            case 6 -> swords(c, false);
            case 7 -> swords(c, true);
            case 8 -> trails(c);
            case 9 -> fireCircle(c);
            case 10 -> ice(c);
            case 11 -> voidAura(c);
            case FIREFLIES -> fireflies(c);
            case AURORA -> aurora(c);
            case PETALS -> petals(c);
            default -> storm(c);
         }
      }
   }

   // =====================================================================================
   // Helpers
   // =====================================================================================

   private static RenderLayer white() {
      return RenderLayers.eyes(CosmeticTextures.white());
   }

   private static RenderLayer glow() {
      return RenderLayers.eyes(CosmeticTextures.glow());
   }

   private static float rnd(int i, int k) {
      float v = MathHelper.sin(i * 12.9898F + k * 78.233F) * 43758.547F;
      return v - (float)Math.floor(v);
   }

   private static float frac(float v) {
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

   private static int hsv(float h, float s, float v) {
      return java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF;
   }

   private static void v(VertexConsumer vc, Entry e, float x, float y, float z, int argb, float u, float w) {
      vc.vertex(e, x, y, z).color(argb).texture(u, w).overlay(OverlayTexture.DEFAULT_UV).light(LIGHT).normal(e, 0.0F, 1.0F, 0.0F);
   }

   /** A quad seen from both sides, uv 0..1 over it. */
   private static void quad(VertexConsumer vc, Entry e, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
      float dx, float dy, float dz, int ca, int cb, int cc, int cd) {
      v(vc, e, ax, ay, az, ca, 0.0F, 1.0F);
      v(vc, e, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, e, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, e, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, e, dx, dy, dz, cd, 0.0F, 0.0F);
      v(vc, e, cx, cy, cz, cc, 1.0F, 0.0F);
      v(vc, e, bx, by, bz, cb, 1.0F, 1.0F);
      v(vc, e, ax, ay, az, ca, 0.0F, 1.0F);
   }

   private static void tri(VertexConsumer vc, Entry e, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, int ca, int cb, int cc) {
      quad(vc, e, ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz, ca, cb, cc, cc);
   }

   /** A camera-facing square (camera-relative position). */
   private static void sprite(VertexConsumer vc, float x, float y, float z, float s, int argb) {
      quad(vc, E, x - RX * s - UX * s, y - RY * s - UY * s, z - RZ * s - UZ * s, x + RX * s - UX * s, y + RY * s - UY * s, z + RZ * s - UZ * s,
         x + RX * s + UX * s, y + RY * s + UY * s, z + RZ * s + UZ * s, x - RX * s + UX * s, y - RY * s + UY * s, z - RZ * s + UZ * s, argb, argb, argb, argb);
   }

   /** A flat square lying on the ground plane. */
   private static void flat(VertexConsumer vc, float x, float y, float z, float s, int argb) {
      quad(vc, E, x - s, y, z - s, x + s, y, z - s, x + s, y, z + s, x - s, y, z + s, argb, argb, argb, argb);
   }

   /** A flame tongue standing on (x, y, z), turned to face the camera around its vertical axis. */
   private static void flame(VertexConsumer vc, float x, float y, float z, float width, float height, int argb) {
      float tx = -x, tz = -z, len = MathHelper.sqrt(tx * tx + tz * tz);
      if (len < 1.0E-4F) return;
      float hx = tz / len * width / 2.0F, hz = -tx / len * width / 2.0F;
      quad(vc, E, x - hx, y, z - hz, x + hx, y, z + hz, x + hx, y + height, z + hz, x - hx, y + height, z - hz, argb, argb, argb, argb);
   }

   /** A line from a to b as a camera-facing ribbon (widths and colors at each end). */
   private static void segment(VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float wa, float wb, int ca, int cb) {
      float dx = bx - ax, dy = by - ay, dz = bz - az;
      float mx = (ax + bx) / 2.0F, my = (ay + by) / 2.0F, mz = (az + bz) / 2.0F;
      // side = d x (point toward camera)
      float sx = dy * -mz - dz * -my, sy = dz * -mx - dx * -mz, sz = dx * -my - dy * -mx;
      float sl = MathHelper.sqrt(sx * sx + sy * sy + sz * sz);
      if (sl < 1.0E-6F) return;
      sx /= sl;
      sy /= sl;
      sz /= sl;
      quad(vc, E, ax - sx * wa, ay - sy * wa, az - sz * wa, bx - sx * wb, by - sy * wb, bz - sz * wb, bx + sx * wb, by + sy * wb, bz + sz * wb,
         ax + sx * wa, ay + sy * wa, az + sz * wa, ca, cb, cb, ca);
   }

   /** A ring lying flat around (cx, cy, cz). */
   private static void ringFlat(VertexConsumer vc, float cx, float cy, float cz, float r, float band, int segs, int argbIn, int argbOut) {
      for (int s = 0; s < segs; s++) {
         float a1 = (float)(s * Math.PI * 2.0 / segs), a2 = (float)((s + 1) * Math.PI * 2.0 / segs);
         float c1 = MathHelper.cos(a1), s1 = MathHelper.sin(a1), c2 = MathHelper.cos(a2), s2 = MathHelper.sin(a2);
         float in = r - band / 2.0F, out = r + band / 2.0F;
         quad(vc, E, cx + c1 * in, cy, cz + s1 * in, cx + c2 * in, cy, cz + s2 * in, cx + c2 * out, cy, cz + s2 * out, cx + c1 * out, cy, cz + s1 * out,
            argbIn, argbIn, argbOut, argbOut);
      }
   }

   /** Box from (x0, y0, z0) to (x1, y1, z1) in the given matrix entry, top faces lighter than the sides. */
   private static void box(VertexConsumer vc, Entry e, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, float a) {
      int top = argb(mix(rgb, 0xFFFFFF, 0.25F), a), side = argb(rgb, a), dark = argb(mix(rgb, 0x000000, 0.3F), a);
      quad(vc, e, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, top, top, top, top);
      quad(vc, e, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, dark, dark, dark, dark);
      quad(vc, e, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, side, side, side, side);
      quad(vc, e, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, side, side, side, side);
      quad(vc, e, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, dark, dark, dark, dark);
      quad(vc, e, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, dark, dark, dark, dark);
   }

   // =====================================================================================
   // Bubble & shields
   // =====================================================================================

   /** A soap bubble: wobbling, clear in the middle, rainbow sheen at its edge, two shine spots. */
   private static void bubble(Ctx c) {
      float r0 = c.h * 0.62F * c.s;
      float cx = c.fx, cy = c.fy + c.h * 0.5F, cz = c.fz;
      int U = 32, V = 20;
      float[] px = new float[(U + 1) * (V + 1)], py = new float[px.length], pz = new float[px.length];
      int[] col = new int[px.length];
      for (int j = 0; j <= V; j++) {
         float th = (float)(j * Math.PI / V);
         for (int i = 0; i <= U; i++) {
            float ph = (float)(i * Math.PI * 2.0 / U);
            float nx = MathHelper.sin(th) * MathHelper.cos(ph), ny = MathHelper.cos(th), nz = MathHelper.sin(th) * MathHelper.sin(ph);
            float rr = r0 * (1.0F + 0.022F * MathHelper.sin(3.0F * ph + c.t * 2.1F) * MathHelper.sin(2.0F * th + c.t * 1.4F) + 0.012F * MathHelper.sin(5.0F * ph - c.t * 1.7F));
            int k = j * (U + 1) + i;
            px[k] = cx + nx * rr;
            py[k] = cy + ny * rr;
            pz[k] = cz + nz * rr;
            float vl = MathHelper.sqrt(px[k] * px[k] + py[k] * py[k] + pz[k] * pz[k]);
            float fres = 1.0F - Math.abs((nx * -px[k] + ny * -py[k] + nz * -pz[k]) / Math.max(vl, 1.0E-4F));
            int sheen = hsv(fres * 0.8F + ny * 0.25F + c.t * 0.04F, 0.5F, 1.0F);
            int rgb = c.natural ? sheen : mix(c.color, sheen, 0.35F);
            col[k] = argb(rgb, c.a * (0.03F + 0.6F * (float)Math.pow(fres, 2.4)));
         }
      }
      VertexConsumer vc = c.vcp.getBuffer(white());
      for (int j = 0; j < V; j++) {
         for (int i = 0; i < U; i++) {
            int a = j * (U + 1) + i, b = a + 1, d = a + U + 1, e = d + 1;
            quad(vc, E, px[a], py[a], pz[a], px[b], py[b], pz[b], px[e], py[e], pz[e], px[d], py[d], pz[d], col[a], col[b], col[e], col[d]);
         }
      }
      // Shine: two highlights on the side facing the camera
      float vl = MathHelper.sqrt(cx * cx + cy * cy + cz * cz);
      float vx = -cx / vl, vy = -cy / vl, vz = -cz / vl;
      VertexConsumer g = c.vcp.getBuffer(glow());
      sprite(g, cx + (vx * 0.7F + UX * 0.45F - RX * 0.35F) * r0, cy + (vy * 0.7F + UY * 0.45F - RY * 0.35F) * r0, cz + (vz * 0.7F + UZ * 0.45F - RZ * 0.35F) * r0,
         r0 * 0.16F, argb(0xFFFFFF, c.a * 0.85F));
      sprite(g, cx + (vx * 0.8F - UX * 0.35F + RX * 0.4F) * r0, cy + (vy * 0.8F - UY * 0.35F + RY * 0.4F) * r0, cz + (vz * 0.8F - UZ * 0.35F + RZ * 0.4F) * r0,
         r0 * 0.07F, argb(0xFFFFFF, c.a * 0.6F));
   }

   /** Energy shield: hex panels (or a smooth surface with bubbles), bright rim, a scan band, a flash when hit. */
   private static void shield(Ctx c, boolean bubbles) {
      float r0 = c.h * 0.6F * c.s;
      float cx = c.fx, cy = c.fy + c.h * 0.5F, cz = c.fz;
      int col = c.color;
      float hit = MathHelper.clamp((c.p instanceof net.minecraft.entity.LivingEntity le ? le.hurtTime : 0) / 10.0F, 0.0F, 1.0F);
      int rgb = mix(col, 0xFFFFFF, hit * 0.6F);
      float band = frac(c.t * 0.3F) * 1.4F - 0.2F;
      int U = 24, V = 14;
      float spin = c.t * 0.15F;
      float[] px = new float[(U + 1) * (V + 1)], py = new float[px.length], pz = new float[px.length];
      int[] cl = new int[px.length];
      for (int j = 0; j <= V; j++) {
         float th = (float)(j * Math.PI / V);
         for (int i = 0; i <= U; i++) {
            float ph = (float)(i * Math.PI * 2.0 / U) + spin;
            float nx = MathHelper.sin(th) * MathHelper.cos(ph), ny = MathHelper.cos(th), nz = MathHelper.sin(th) * MathHelper.sin(ph);
            int k = j * (U + 1) + i;
            px[k] = cx + nx * r0;
            py[k] = cy + ny * r0;
            pz[k] = cz + nz * r0;
            float vl = MathHelper.sqrt(px[k] * px[k] + py[k] * py[k] + pz[k] * pz[k]);
            float fres = 1.0F - Math.abs((nx * -px[k] + ny * -py[k] + nz * -pz[k]) / Math.max(vl, 1.0E-4F));
            float yn = (ny + 1.0F) / 2.0F;
            float scan = (float)Math.exp(-Math.pow((yn - band) / 0.06F, 2.0));
            float base = bubbles ? 0.05F + 0.5F * (float)Math.pow(fres, 2.2) : 0.12F + 0.75F * (float)Math.pow(fres, 2.2);
            cl[k] = argb(mix(rgb, 0xFFFFFF, scan * 0.5F), c.a * (base + 0.45F * scan + hit * 0.45F));
         }
      }
      VertexConsumer vc = c.vcp.getBuffer(bubbles ? white() : RenderLayers.eyes(AuraTextures.hex()));
      for (int j = 0; j < V; j++) {
         for (int i = 0; i < U; i++) {
            int a = j * (U + 1) + i, b = a + 1, d = a + U + 1, e = d + 1;
            quad(vc, E, px[d], py[d], pz[d], px[e], py[e], pz[e], px[b], py[b], pz[b], px[a], py[a], pz[a], cl[d], cl[e], cl[b], cl[a]);
         }
      }
      // Where the shield meets the ground
      float hh = c.h * 0.5F;
      float gr = r0 * r0 > hh * hh ? MathHelper.sqrt(r0 * r0 - hh * hh) : r0 * 0.5F;
      VertexConsumer w = c.vcp.getBuffer(white());
      ringFlat(w, cx, c.fy + 0.02F, cz, gr, 0.05F * c.s, 40, argb(rgb, c.a * 0.8F), argb(rgb, c.a * 0.8F));
      if (bubbles) {
         VertexConsumer b = c.vcp.getBuffer(RenderLayers.eyes(AuraTextures.bubble()));
         int bc = mix(col, 0xFFFFFF, 0.5F);
         for (int k = 0; k < 46; k++) {
            float prog = frac(c.t * 0.12F * (0.6F + rnd(k, 2)) + rnd(k, 3));
            float th = (float)(Math.PI * (1.0F - prog));
            float ph = rnd(k, 1) * (float)Math.PI * 2.0F + c.t * 0.1F;
            float size = r0 * (0.035F + 0.05F * rnd(k, 4)) * (prog > 0.9F ? (1.0F - prog) / 0.1F : 1.0F);
            float nx = MathHelper.sin(th) * MathHelper.cos(ph), ny = MathHelper.cos(th), nz = MathHelper.sin(th) * MathHelper.sin(ph);
            sprite(b, cx + nx * r0 * 1.01F, cy + ny * r0 * 1.01F, cz + nz * r0 * 1.01F, size, argb(bc, c.a * 0.95F * Math.min(1.0F, prog * 5.0F)));
         }
      }
   }

   // =====================================================================================
   // Flames & galaxy
   // =====================================================================================

   private static int fireOuter(Ctx c) {
      return c.natural ? 0xFF5A14 : c.color;
   }

   private static int fireInner(Ctx c) {
      return c.natural ? 0xFFD24A : mix(c.color, 0xFFFFFF, 0.6F);
   }

   /** Flame Aura: flames spiraling up around the body, a flickering ring at the feet, embers rising. */
   private static void flameAura(Ctx c) {
      VertexConsumer f = c.vcp.getBuffer(RenderLayers.eyes(AuraTextures.flame()));
      int outer = fireOuter(c), inner = fireInner(c);
      for (int i = 0; i < 26; i++) {
         float ph = frac(c.t * 0.55F + rnd(i, 1));
         float y = ph * c.h * 1.15F;
         float ang = rnd(i, 2) * (float)Math.PI * 2.0F + ph * 2.2F + c.t * 0.6F;
         float r = (c.w * 0.5F + 0.18F + 0.15F * rnd(i, 3)) * c.s * (1.0F - 0.35F * ph);
         float hgt = (0.35F + 0.25F * rnd(i, 4)) * c.s * (1.0F - ph * 0.6F);
         float a = c.a * MathHelper.sin((float)Math.PI * ph);
         float x = c.fx + MathHelper.cos(ang) * r, z = c.fz + MathHelper.sin(ang) * r;
         flame(f, x, c.fy + y, z, hgt * 0.55F, hgt, argb(outer, a * 0.85F));
         flame(f, x, c.fy + y, z, hgt * 0.3F, hgt * 0.6F, argb(inner, a));
      }
      for (int i = 0; i < 12; i++) {
         float ang = (float)(i * Math.PI * 2.0 / 12) + c.t * 0.3F;
         float hgt = (0.5F + 0.3F * rnd(i, 7)) * c.s * (0.8F + 0.2F * MathHelper.sin(c.t * 9.0F + i * 1.3F));
         float r = (c.w * 0.5F + 0.25F) * c.s;
         float x = c.fx + MathHelper.cos(ang) * r, z = c.fz + MathHelper.sin(ang) * r;
         flame(f, x, c.fy, z, hgt * 0.5F, hgt, argb(outer, c.a * 0.9F));
         flame(f, x, c.fy, z, hgt * 0.28F, hgt * 0.6F, argb(inner, c.a));
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      flat(g, c.fx, c.fy + 0.03F, c.fz, 1.0F * c.s, argb(outer, c.a * 0.35F));
      for (int k = 0; k < 24; k++) {
         float prog = frac(c.t * 0.4F + rnd(k, 5));
         float ang = rnd(k, 6) * (float)Math.PI * 2.0F + c.t;
         float r = (0.3F + 0.5F * rnd(k, 8)) * c.s;
         sprite(g, c.fx + MathHelper.cos(ang) * r, c.fy + prog * c.h * 1.4F, c.fz + MathHelper.sin(ang) * r, 0.035F * c.s, argb(inner, c.a * (1.0F - prog)));
      }
   }

   /**
    * Galaxy: a spiral galaxy of twinkling stars around the waist (1.4 blocks out at Size 1), tilted a little so it
    * reads from the side, with nebula glow along its arms and a few stars drifting above.
    */
   private static void galaxy(Ctx c) {
      float rg = 1.4F * c.s;
      float cy = c.fy + c.h * 0.48F;
      int blue = c.natural ? 0x6FA8FF : c.color, pink = c.natural ? 0xFF6AD5 : mix(c.color, 0xFFFFFF, 0.4F);
      // Tilt: the disk leans 22 degrees around its own slowly turning axis
      float tilt = 0.38F, axis = c.t * 0.07F;
      float ca = MathHelper.cos(axis), sa = MathHelper.sin(axis), ct = MathHelper.cos(tilt), st0 = MathHelper.sin(tilt);
      float[] p = new float[3];
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (int k = 0; k < 18; k++) {
         float d = (k + 0.5F) / 18.0F;
         for (int arm = 0; arm < 2; arm++) {
            float ang = arm * (float)Math.PI + d * 3.2F + c.t * 0.22F * (1.3F - d);
            disk(MathHelper.cos(ang) * d * rg, 0.0F, MathHelper.sin(ang) * d * rg, ca, sa, ct, st0, p);
            sprite(g, c.fx + p[0], cy + p[1], c.fz + p[2], 0.3F * rg * (1.0F - 0.4F * d), argb(mix(pink, blue, d), c.a * 0.45F));
         }
      }
      sprite(g, c.fx, cy, c.fz, 0.55F * c.s, argb(mix(pink, 0xFFFFFF, 0.5F), c.a * 0.35F));
      VertexConsumer st = c.vcp.getBuffer(RenderLayers.eyes(AuraTextures.sparkle()));
      for (int i = 0; i < 300; i++) {
         int arm = i % 2;
         float d = 0.16F + (float)Math.pow(rnd(i, 1), 0.75) * 0.84F;
         float spread = (rnd(i, 2) - 0.5F) * 0.6F * (1.0F - d * 0.5F);
         float ang = arm * (float)Math.PI + d * 3.2F + spread + c.t * 0.22F * (1.3F - d);
         float y = (rnd(i, 3) - 0.5F) * 0.22F * (1.0F - d * 0.7F);
         float size = (0.04F + 0.07F * (float)Math.pow(rnd(i, 4), 2.5)) * c.s;
         float tw = 0.6F + 0.4F * MathHelper.sin(c.t * 3.0F + i * 1.7F);
         int rgb = rnd(i, 5) < 0.25F ? 0xFFFFFF : mix(blue, pink, d);
         disk(MathHelper.cos(ang) * d * rg, y, MathHelper.sin(ang) * d * rg, ca, sa, ct, st0, p);
         sprite(st, c.fx + p[0], cy + p[1], c.fz + p[2], size, argb(rgb, c.a * tw));
      }
      for (int i = 0; i < 40; i++) {
         float th = rnd(i, 11) * 1.3F, ph = rnd(i, 12) * (float)Math.PI * 2.0F + c.t * 0.05F;
         float r = rg * (0.7F + 0.3F * rnd(i, 13));
         float tw = 0.5F + 0.5F * MathHelper.sin(c.t * 2.2F + i * 2.3F);
         sprite(st, c.fx + MathHelper.sin(th) * MathHelper.cos(ph) * r, cy + MathHelper.cos(th) * r * 0.8F, c.fz + MathHelper.sin(th) * MathHelper.sin(ph) * r,
            0.04F * c.s, argb(0xFFFFFF, c.a * tw * 0.85F));
      }
   }

   /** A point (x, y, z) of the galaxy disk, tilted by st/ct around the horizontal axis at angle (ca, sa). */
   private static void disk(float x, float y, float z, float ca, float sa, float ct, float st, float[] out) {
      // Rotate into the axis frame, tilt around it, rotate back
      float u = x * ca + z * sa, w = -x * sa + z * ca;
      float y2 = y * ct - w * st, w2 = y * st + w * ct;
      out[0] = u * ca - w2 * sa;
      out[1] = y2;
      out[2] = u * sa + w2 * ca;
   }

   // =====================================================================================
   // Spirit orbs
   // =====================================================================================

   /** Spirit Shards: faceted crystals circling the chest, bobbing and turning, glowing. */
   private static void shards(Ctx c) {
      int n = 6;
      float r = (c.w * 0.5F + 0.55F) * c.s;
      float[][] pos = new float[n][];
      VertexConsumer vc = c.vcp.getBuffer(white());
      for (int i = 0; i < n; i++) {
         float ang = (float)(i * Math.PI * 2.0 / n) + c.t * 0.9F;
         float x = c.fx + MathHelper.cos(ang) * r, y = c.fy + c.h * 0.55F + MathHelper.sin(c.t * 1.8F + i) * 0.12F, z = c.fz + MathHelper.sin(ang) * r;
         pos[i] = new float[]{x, y, z};
         MatrixStack m = new MatrixStack();
         m.translate(x, y, z);
         m.multiply(RotationAxis.POSITIVE_Y.rotation(c.t * 1.5F + i));
         m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(12.0F));
         m.scale(c.s * 1.3F, c.s * 1.3F, c.s * 1.3F);
         Entry e = m.peek();
         float w = 0.07F, top = 0.22F, bot = 0.12F;
         for (int s = 0; s < 6; s++) {
            float a1 = (float)(s * Math.PI / 3.0), a2 = (float)((s + 1) * Math.PI / 3.0);
            float x1 = MathHelper.cos(a1) * w, z1 = MathHelper.sin(a1) * w, x2 = MathHelper.cos(a2) * w, z2 = MathHelper.sin(a2) * w;
            int light = argb(mix(c.color, 0xFFFFFF, s % 2 == 0 ? 0.45F : 0.2F), c.a), dark = argb(mix(c.color, 0x000000, s % 2 == 0 ? 0.15F : 0.35F), c.a);
            tri(vc, e, 0.0F, top, 0.0F, x1, 0.0F, z1, x2, 0.0F, z2, argb(mix(c.color, 0xFFFFFF, 0.75F), c.a), light, light);
            tri(vc, e, 0.0F, -bot, 0.0F, x2, 0.0F, z2, x1, 0.0F, z1, dark, dark, dark);
         }
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (float[] p : pos) sprite(g, p[0], p[1], p[2], 0.22F * c.s, argb(c.color, c.a * 0.4F));
   }

   /** Spirit Swords (upright) / Spirit Blades (lying down, pointing the way they fly) circling you. */
   private static void swords(Ctx c, boolean flat) {
      int n = 5;
      float r = (c.w * 0.5F + (flat ? 0.75F : 0.6F)) * c.s;
      int blade = mix(c.color, 0xFFFFFF, 0.65F), guard = c.natural ? 0xE8C25A : c.color, grip = mix(c.color, 0x101018, 0.75F);
      float[][] tips = new float[n][];
      VertexConsumer vc = c.vcp.getBuffer(white());
      for (int i = 0; i < n; i++) {
         float ang = (float)(i * Math.PI * 2.0 / n) + c.t * (flat ? 1.3F : 0.7F);
         float x = c.fx + MathHelper.cos(ang) * r, z = c.fz + MathHelper.sin(ang) * r;
         float y = c.fy + (flat ? c.h * 0.5F : c.h * 0.32F) + MathHelper.sin(c.t * 1.6F + i * 1.3F) * 0.08F;
         MatrixStack m = new MatrixStack();
         m.translate(x, y, z);
         if (flat) {
            // Blade along the direction it's moving around you (the circle's tangent)
            m.multiply(RotationAxis.POSITIVE_Y.rotation(-ang));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
         } else {
            m.multiply(RotationAxis.POSITIVE_Y.rotation(-ang + (float)Math.PI / 2.0F));
         }
         m.scale(c.s, c.s, c.s);
         Entry e = m.peek();
         float bw = 0.045F, bt = 0.012F, len = 0.62F, tip = 0.74F;
         int edge = argb(mix(blade, 0xFFFFFF, 0.5F), c.a), face = argb(blade, c.a), back = argb(mix(blade, 0x000000, 0.2F), c.a);
         // Blade: diamond cross-section, then a point
         quad(vc, e, bw, 0.0F, 0.0F, 0.0F, 0.0F, bt, 0.0F, len, bt, bw, len, 0.0F, edge, face, face, edge);
         quad(vc, e, 0.0F, 0.0F, bt, -bw, 0.0F, 0.0F, -bw, len, 0.0F, 0.0F, len, bt, face, edge, edge, face);
         quad(vc, e, -bw, 0.0F, 0.0F, 0.0F, 0.0F, -bt, 0.0F, len, -bt, -bw, len, 0.0F, edge, back, back, edge);
         quad(vc, e, 0.0F, 0.0F, -bt, bw, 0.0F, 0.0F, bw, len, 0.0F, 0.0F, len, -bt, back, edge, edge, back);
         tri(vc, e, bw, len, 0.0F, 0.0F, len, bt, 0.0F, tip, 0.0F, edge, face, edge);
         tri(vc, e, 0.0F, len, bt, -bw, len, 0.0F, 0.0F, tip, 0.0F, face, edge, edge);
         tri(vc, e, -bw, len, 0.0F, 0.0F, len, -bt, 0.0F, tip, 0.0F, edge, back, edge);
         tri(vc, e, 0.0F, len, -bt, bw, len, 0.0F, 0.0F, tip, 0.0F, back, edge, edge);
         box(vc, e, -0.13F, -0.035F, -0.03F, 0.13F, 0.005F, 0.03F, guard, c.a);
         box(vc, e, -0.022F, -0.2F, -0.022F, 0.022F, -0.035F, 0.022F, grip, c.a);
         box(vc, e, -0.035F, -0.25F, -0.035F, 0.035F, -0.2F, 0.035F, guard, c.a);
         Vector3f tp = e.getPositionMatrix().transformPosition(0.0F, len * 0.55F, 0.0F, new Vector3f());
         tips[i] = new float[]{tp.x, tp.y, tp.z};
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (float[] p : tips) sprite(g, p[0], p[1], p[2], 0.32F * c.s, argb(c.color, c.a * 0.3F));
   }

   /** Spirit Trails: orbs looping all around you and over your head, leaving 2-second trails where they went. */
   private static void trails(Ctx c) {
      Trails tr = TRAILS.computeIfAbsent(c.p.getId(), k -> new Trails());
      float rr = (c.w * 0.5F + 0.55F) * c.s;
      double cyw = c.wy + c.h * 0.6F;
      boolean record = c.nowMs - tr.last >= 15L;
      if (record) tr.last = c.nowMs;
      float[][] heads = new float[TRAIL_ORBS][];
      int[] colors = new int[TRAIL_ORBS];
      for (int i = 0; i < TRAIL_ORBS; i++) {
         float el = MathHelper.sin(c.t * 0.8F * (1.0F + 0.15F * i) + i * 1.7F) * 1.15F;
         float az = c.t * (1.25F + 0.2F * i) + i * 2.4F;
         double wx = c.wx + MathHelper.cos(el) * MathHelper.cos(az) * rr, wy = cyw + MathHelper.sin(el) * rr, wz = c.wz + MathHelper.cos(el) * MathHelper.sin(az) * rr;
         ArrayDeque<double[]> q = tr.pts[i];
         if (record) q.addLast(new double[]{wx, wy, wz, c.nowMs});
         while (!q.isEmpty() && c.nowMs - (long)q.peekFirst()[3] > TRAIL_MS) q.removeFirst();
         heads[i] = new float[]{(float)(wx - c.camPos.x), (float)(wy - c.camPos.y), (float)(wz - c.camPos.z)};
         colors[i] = c.natural ? hsv(0.5F + i * 0.09F, 0.65F, 1.0F) : mix(c.color, 0xFFFFFF, i * 0.08F);
      }
      VertexConsumer vc = c.vcp.getBuffer(white());
      for (int i = 0; i < TRAIL_ORBS; i++) {
         double[] prev = null;
         for (double[] pt : tr.pts[i]) {
            if (prev != null) {
               float age0 = (c.nowMs - (long)prev[3]) / (float)TRAIL_MS, age1 = (c.nowMs - (long)pt[3]) / (float)TRAIL_MS;
               float w0 = 0.06F * c.s * (1.0F - age0), w1 = 0.06F * c.s * (1.0F - age1);
               segment(vc, (float)(prev[0] - c.camPos.x), (float)(prev[1] - c.camPos.y), (float)(prev[2] - c.camPos.z), (float)(pt[0] - c.camPos.x),
                  (float)(pt[1] - c.camPos.y), (float)(pt[2] - c.camPos.z), w0, w1, argb(colors[i], c.a * 0.8F * (float)Math.pow(1.0F - age0, 1.5)),
                  argb(colors[i], c.a * 0.8F * (float)Math.pow(1.0F - age1, 1.5)));
            }
            prev = pt;
         }
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (int i = 0; i < TRAIL_ORBS; i++) {
         sprite(g, heads[i][0], heads[i][1], heads[i][2], 0.2F * c.s, argb(colors[i], c.a * 0.6F));
         sprite(g, heads[i][0], heads[i][1], heads[i][2], 0.08F * c.s, argb(mix(colors[i], 0xFFFFFF, 0.7F), c.a));
      }
   }

   // =====================================================================================
   // Elements
   // =====================================================================================

   /** Fire Circle: a burning ring on the ground with flames standing on it up to your upper arms. */
   private static void fireCircle(Ctx c) {
      float r = (c.w * 0.5F + 0.55F) * c.s;
      int outer = fireOuter(c), inner = fireInner(c);
      VertexConsumer w = c.vcp.getBuffer(white());
      ringFlat(w, c.fx, c.fy + 0.02F, c.fz, r, 0.07F * c.s, 48, argb(inner, c.a), argb(outer, c.a));
      ringFlat(w, c.fx, c.fy + 0.02F, c.fz, r * 0.82F, 0.03F * c.s, 48, argb(outer, c.a * 0.6F), argb(outer, c.a * 0.6F));
      VertexConsumer f = c.vcp.getBuffer(RenderLayers.eyes(AuraTextures.flame()));
      int n = 28;
      for (int i = 0; i < n; i++) {
         float ang = (float)(i * Math.PI * 2.0 / n) + c.t * 0.15F;
         float hgt = (0.95F + 0.5F * rnd(i, 1)) * c.s * (0.75F + 0.25F * MathHelper.sin(c.t * 7.0F + i * 1.3F));
         float x = c.fx + MathHelper.cos(ang) * r, z = c.fz + MathHelper.sin(ang) * r;
         flame(f, x, c.fy, z, 0.3F * c.s, hgt, argb(outer, c.a * 0.85F));
         flame(f, x, c.fy, z, 0.16F * c.s, hgt * 0.6F, argb(inner, c.a));
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      flat(g, c.fx, c.fy + 0.03F, c.fz, r * 1.3F, argb(outer, c.a * 0.3F));
      for (int k = 0; k < 22; k++) {
         float prog = frac(c.t * 0.45F + rnd(k, 5));
         float ang = rnd(k, 6) * (float)Math.PI * 2.0F;
         sprite(g, c.fx + MathHelper.cos(ang) * r, c.fy + prog * c.h * 1.1F, c.fz + MathHelper.sin(ang) * r, 0.035F * c.s, argb(inner, c.a * (1.0F - prog)));
      }
   }

   /** Ice Spikes: ice crystals breaking out of the ground around you and sinking back, a frost circle, snow glitter. */
   private static void ice(Ctx c) {
      int icy = c.natural ? 0x9AE8FF : c.color, light = mix(icy, 0xFFFFFF, 0.6F);
      float r = (c.w * 0.5F + 0.6F) * c.s;
      VertexConsumer w = c.vcp.getBuffer(white());
      ringFlat(w, c.fx, c.fy + 0.02F, c.fz, r * 1.1F, 0.035F * c.s, 48, argb(light, c.a * 0.75F), argb(icy, c.a * 0.75F));
      for (int k = 0; k < 6; k++) {
         float ang = (float)(k * Math.PI / 3.0) + c.t * 0.05F;
         float x0 = c.fx + MathHelper.cos(ang) * r * 0.3F, z0 = c.fz + MathHelper.sin(ang) * r * 0.3F;
         float x1 = c.fx + MathHelper.cos(ang) * r * 1.1F, z1 = c.fz + MathHelper.sin(ang) * r * 1.1F;
         float nx = -MathHelper.sin(ang) * 0.012F, nz = MathHelper.cos(ang) * 0.012F;
         int lc = argb(light, c.a * 0.45F);
         quad(w, E, x0 - nx, c.fy + 0.02F, z0 - nz, x1 - nx, c.fy + 0.02F, z1 - nz, x1 + nx, c.fy + 0.02F, z1 + nz, x0 + nx, c.fy + 0.02F, z0 + nz, lc, lc, lc, lc);
      }
      for (int k = 0; k < 11; k++) {
         float period = 4.5F;
         float phase = frac(c.t / period + rnd(k, 1));
         float grow = phase < 0.12F ? 1.0F - (float)Math.pow(1.0F - phase / 0.12F, 3.0) : phase > 0.85F ? 1.0F - (phase - 0.85F) / 0.15F : 1.0F;
         // A spike comes back up at a slightly different spot each time
         int cycle = (int)Math.floor(c.t / period + rnd(k, 1));
         float ang = (float)(k * Math.PI * 2.0 / 11) + (rnd(k, cycle + 7) - 0.5F) * 0.4F;
         float hgt = (0.45F + 0.8F * rnd(k, cycle + 3)) * c.s * grow;
         float rb = (0.07F + 0.06F * rnd(k, 4)) * c.s;
         float dist = r * (0.85F + 0.3F * rnd(k, 5));
         if (hgt < 0.01F) continue;
         MatrixStack m = new MatrixStack();
         m.translate(c.fx + MathHelper.cos(ang) * dist, c.fy, c.fz + MathHelper.sin(ang) * dist);
         m.multiply(RotationAxis.POSITIVE_Y.rotation(-ang));
         m.multiply(RotationAxis.POSITIVE_Z.rotation(-0.26F));
         Entry e = m.peek();
         int tip = argb(0xFFFFFF, c.a * 0.95F);
         for (int s = 0; s < 6; s++) {
            float a1 = (float)(s * Math.PI / 3.0), a2 = (float)((s + 1) * Math.PI / 3.0);
            int fc = argb(s % 2 == 0 ? light : icy, c.a * 0.8F);
            tri(w, e, MathHelper.cos(a1) * rb, 0.0F, MathHelper.sin(a1) * rb, MathHelper.cos(a2) * rb, 0.0F, MathHelper.sin(a2) * rb, 0.0F, hgt, 0.0F, fc, fc, tip);
         }
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      flat(g, c.fx, c.fy + 0.03F, c.fz, r * 1.4F, argb(icy, c.a * 0.25F));
      VertexConsumer st = c.vcp.getBuffer(RenderLayers.eyes(AuraTextures.sparkle()));
      for (int k = 0; k < 28; k++) {
         float prog = frac(c.t * 0.15F + rnd(k, 9));
         float ang = rnd(k, 10) * (float)Math.PI * 2.0F, rr = r * 1.2F * MathHelper.sqrt(rnd(k, 11));
         float tw = 0.5F + 0.5F * MathHelper.sin(c.t * 4.0F + k * 2.1F);
         sprite(st, c.fx + MathHelper.cos(ang) * rr, c.fy + c.h * 1.3F * (1.0F - prog), c.fz + MathHelper.sin(ang) * rr, 0.03F * c.s, argb(0xFFFFFF, c.a * tw * 0.9F));
      }
   }

   /** Void: a dark swirling vortex under you with a black core and glowing rim, dark tendrils and motes spiraling up around you. */
   private static void voidAura(Ctx c) {
      float rv = 1.25F * c.s;
      int purple = c.natural ? 0x8A2CFF : c.color, deep = 0x08000E, rim = mix(purple, 0xFF66FF, c.natural ? 0.4F : 0.2F);
      float y = c.fy + 0.025F;
      VertexConsumer w = c.vcp.getBuffer(white());
      int segs = 40;
      for (int s = 0; s < segs; s++) {
         float a1 = (float)(s * Math.PI * 2.0 / segs), a2 = (float)((s + 1) * Math.PI * 2.0 / segs);
         int in = argb(deep, c.a * 0.8F), out = argb(deep, 0.0F);
         quad(w, E, c.fx, y, c.fz, c.fx, y, c.fz, c.fx + MathHelper.cos(a2) * rv, y, c.fz + MathHelper.sin(a2) * rv, c.fx + MathHelper.cos(a1) * rv, y,
            c.fz + MathHelper.sin(a1) * rv, in, in, out, out);
      }
      for (int arm = 0; arm < 3; arm++) {
         for (int s = 0; s < 40; s++) {
            float d0 = s / 40.0F, d1 = (s + 1) / 40.0F;
            float a0 = (float)(arm * Math.PI * 2.0 / 3.0) + d0 * 4.0F - c.t * 1.2F, a1 = (float)(arm * Math.PI * 2.0 / 3.0) + d1 * 4.0F - c.t * 1.2F;
            float r0 = rv * (0.12F + 0.88F * d0), r1 = rv * (0.12F + 0.88F * d1);
            float w0 = 0.18F * (1.0F - d0 * 0.6F) * c.s, w1 = 0.18F * (1.0F - d1 * 0.6F) * c.s;
            int k0 = argb(mix(purple, deep, d0 * 0.5F), c.a * 0.85F * (1.0F - d0)), k1 = argb(mix(purple, deep, d1 * 0.5F), c.a * 0.85F * (1.0F - d1));
            float x0 = MathHelper.cos(a0), z0 = MathHelper.sin(a0), x1 = MathHelper.cos(a1), z1 = MathHelper.sin(a1);
            quad(w, E, c.fx + x0 * (r0 - w0), y + 0.002F, c.fz + z0 * (r0 - w0), c.fx + x1 * (r1 - w1), y + 0.002F, c.fz + z1 * (r1 - w1),
               c.fx + x1 * (r1 + w1), y + 0.002F, c.fz + z1 * (r1 + w1), c.fx + x0 * (r0 + w0), y + 0.002F, c.fz + z0 * (r0 + w0), k0, k1, k1, k0);
         }
      }
      float core = 0.36F * c.s;
      for (int s = 0; s < 32; s++) {
         float a1 = (float)(s * Math.PI * 2.0 / 32), a2 = (float)((s + 1) * Math.PI * 2.0 / 32);
         int k = argb(0x000000, c.a * 0.92F);
         quad(w, E, c.fx, y + 0.004F, c.fz, c.fx, y + 0.004F, c.fz, c.fx + MathHelper.cos(a2) * core, y + 0.004F, c.fz + MathHelper.sin(a2) * core,
            c.fx + MathHelper.cos(a1) * core, y + 0.004F, c.fz + MathHelper.sin(a1) * core, k, k, k, k);
      }
      ringFlat(w, c.fx, y + 0.005F, c.fz, core, 0.04F * c.s, 32, argb(rim, c.a), argb(rim, c.a * 0.5F));
      ringFlat(w, c.fx, y + 0.005F, c.fz, rv * 0.98F, 0.03F * c.s, 48, argb(purple, c.a * 0.7F), argb(purple, 0.0F));
      // Tendrils: dark ribbons twisting up around you, fading out at the top
      for (int k = 0; k < 4; k++) {
         int steps = 30;
         for (int j = 0; j < steps; j++) {
            float t0 = j / (float)steps, t1 = (j + 1) / (float)steps;
            float a0 = (float)(k * Math.PI / 2.0) + t0 * 3.4F + c.t * 1.1F, a1 = (float)(k * Math.PI / 2.0) + t1 * 3.4F + c.t * 1.1F;
            float r0 = (c.w * 0.5F + 0.32F) * c.s * (1.0F - t0 * 0.35F), r1 = (c.w * 0.5F + 0.32F) * c.s * (1.0F - t1 * 0.35F);
            float y0 = c.fy + t0 * c.h * 1.05F, y1 = c.fy + t1 * c.h * 1.05F;
            float w0 = 0.09F * c.s * (1.0F - t0 * 0.7F), w1 = 0.09F * c.s * (1.0F - t1 * 0.7F);
            int k0 = argb(mix(purple, deep, 0.35F + t0 * 0.4F), c.a * 0.75F * (1.0F - t0)), k1 = argb(mix(purple, deep, 0.35F + t1 * 0.4F), c.a * 0.75F * (1.0F - t1));
            segment(w, c.fx + MathHelper.cos(a0) * r0, y0, c.fz + MathHelper.sin(a0) * r0, c.fx + MathHelper.cos(a1) * r1, y1, c.fz + MathHelper.sin(a1) * r1, w0, w1, k0, k1);
         }
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      flat(g, c.fx, y + 0.006F, c.fz, rv * 1.1F, argb(purple, c.a * 0.3F));
      flat(g, c.fx, y + 0.007F, c.fz, core * 1.7F, argb(rim, c.a * 0.35F));
      for (int k = 0; k < 44; k++) {
         float prog = frac(c.t * 0.25F + rnd(k, 1));
         float rr = rv * 0.9F * (1.0F - prog) + 0.25F * c.s;
         float ang = rnd(k, 2) * (float)Math.PI * 2.0F + prog * 6.0F + c.t * 0.5F;
         int rgb = k % 3 == 0 ? purple : deep;
         sprite(g, c.fx + MathHelper.cos(ang) * rr, c.fy + prog * c.h * 1.1F, c.fz + MathHelper.sin(ang) * rr, 0.09F * c.s * (1.0F - prog * 0.5F),
            argb(rgb, c.a * MathHelper.sin((float)Math.PI * prog) * (k % 3 == 0 ? 0.8F : 0.95F)));
      }
   }

   /** Storm: a dark cloud over your head, rain falling from it with splashes, and a lightning strike now and then. */
   private static void storm(Ctx c) {
      float rc = 0.8F * c.s;
      float cy = c.fy + c.h + 0.55F * c.s;
      int dark = c.natural ? 0x3E4452 : mix(c.color, 0x202028, 0.6F), mid = c.natural ? 0x6C7484 : mix(c.color, 0x707684, 0.5F),
         lightC = c.natural ? 0xC2C8D4 : mix(c.color, 0xD0D4DE, 0.5F);
      float period = 3.7F;
      float phase = frac(c.t / period + c.p.getId() * 0.13F);
      int strike = (int)Math.floor(c.t / period + c.p.getId() * 0.13F);
      float flash = phase < 0.07F ? 1.0F - phase / 0.07F : 0.0F;
      VertexConsumer w = c.vcp.getBuffer(white());
      float top = cy - 0.15F * c.s;
      int rain = c.natural ? 0xB8D4FF : mix(c.color, 0xFFFFFF, 0.5F);
      for (int k = 0; k < 70; k++) {
         float ang = rnd(k, 1) * (float)Math.PI * 2.0F, rr = rc * 0.85F * MathHelper.sqrt(rnd(k, 2));
         float x = c.fx + MathHelper.cos(ang) * rr, z = c.fz + MathHelper.sin(ang) * rr;
         float prog = frac(c.t * 1.9F + rnd(k, 3));
         float yy = top - prog * (top - c.fy);
         segment(w, x, yy, z, x, Math.max(c.fy, yy - 0.28F), z, 0.011F, 0.009F, argb(rain, c.a * 0.85F), argb(rain, c.a * 0.25F));
         if (prog > 0.9F) {
            float sp = (prog - 0.9F) / 0.1F;
            ringFlat(w, x, c.fy + 0.02F, z, 0.05F + sp * 0.09F, 0.014F, 12, argb(rain, c.a * 0.6F * (1.0F - sp)), argb(rain, c.a * 0.6F * (1.0F - sp)));
         }
      }
      float[] bolt = null;
      if (flash > 0.0F) {
         float ang = rnd(strike, 21) * (float)Math.PI * 2.0F;
         float gx = c.fx + MathHelper.cos(ang) * 0.8F * c.s, gz = c.fz + MathHelper.sin(ang) * 0.8F * c.s;
         float sx = c.fx + (rnd(strike, 22) - 0.5F) * rc, sz = c.fz + (rnd(strike, 23) - 0.5F) * rc;
         int steps = 7;
         bolt = new float[(steps + 1) * 3];
         for (int i = 0; i <= steps; i++) {
            float f = i / (float)steps;
            float jit = i == 0 || i == steps ? 0.0F : (rnd(strike * 31 + i, 24) - 0.5F) * 0.35F * c.s;
            bolt[i * 3] = sx + (gx - sx) * f + jit;
            bolt[i * 3 + 1] = top + (c.fy - top) * f;
            bolt[i * 3 + 2] = sz + (gz - sz) * f + (rnd(strike * 31 + i, 25) - 0.5F) * 0.35F * c.s;
         }
         int bc = argb(0xF0F6FF, flash), bg = argb(rain, flash * 0.5F);
         for (int i = 0; i < steps; i++) {
            segment(w, bolt[i * 3], bolt[i * 3 + 1], bolt[i * 3 + 2], bolt[i * 3 + 3], bolt[i * 3 + 4], bolt[i * 3 + 5], 0.06F, 0.06F, bg, bg);
            segment(w, bolt[i * 3], bolt[i * 3 + 1], bolt[i * 3 + 2], bolt[i * 3 + 3], bolt[i * 3 + 4], bolt[i * 3 + 5], 0.018F, 0.018F, bc, bc);
         }
      }
      // Cloud: three layers of overlapping puffs, dark underneath and light on top, lit by the lightning
      VertexConsumer g = c.vcp.getBuffer(glow());
      int[] layers = {dark, mid, lightC};
      for (int layer = 0; layer < 3; layer++) {
         int rgb = mix(layers[layer], 0xE6EEFF, flash * 0.6F);
         int count = layer == 2 ? 9 : 12;
         for (int k = 0; k < count; k++) {
            int id = k + layer * 12;
            float spread = layer == 2 ? 0.6F : 0.85F;
            float x = c.fx + (rnd(id, 31) - 0.5F) * 2.0F * rc * spread + MathHelper.sin(c.t * 0.3F + id) * 0.04F;
            float z = c.fz + (rnd(id, 32) - 0.5F) * 2.0F * rc * spread + MathHelper.cos(c.t * 0.27F + id) * 0.04F;
            float yy = cy + (layer - 1) * 0.1F * c.s + (rnd(id, 33) - 0.5F) * 0.08F;
            sprite(g, x, yy, z, (0.36F + 0.18F * rnd(id, 34)) * c.s, argb(rgb, c.a * 0.95F));
            sprite(g, x, yy, z, (0.2F + 0.1F * rnd(id, 35)) * c.s, argb(rgb, c.a));
         }
      }
      if (bolt != null) sprite(g, bolt[bolt.length - 3], bolt[bolt.length - 2] + 0.05F, bolt[bolt.length - 1], 0.35F * c.s, argb(0xE8F0FF, flash * 0.7F));
   }


   // =====================================================================================
   // Fireflies, Aurora, Petals
   // =====================================================================================

   /** Fireflies: little lights drifting slowly around you, each glowing up and fading out on its own beat. */
   private static void fireflies(Ctx c) {
      int n = 22;
      float r = (c.w * 0.5F + 0.7F) * c.s;
      float[][] pts = new float[n][];
      float[] lit = new float[n];
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (int i = 0; i < n; i++) {
         float sp = 0.25F + 0.2F * rnd(i, 1);
         float ang = rnd(i, 2) * MathHelper.TAU + c.t * sp * (rnd(i, 3) < 0.5F ? 1.0F : -1.0F);
         float rr = r * (0.55F + 0.45F * rnd(i, 4)) + MathHelper.sin(c.t * 0.7F + i * 1.9F) * 0.15F * c.s;
         float y = c.fy + 0.15F + (c.h + 0.35F) * (0.5F + 0.5F * MathHelper.sin(c.t * (0.3F + 0.25F * rnd(i, 5)) + i * 2.7F));
         float x = c.fx + MathHelper.cos(ang) * rr, z = c.fz + MathHelper.sin(ang) * rr;
         float b = MathHelper.sin(c.t * (1.1F + 0.9F * rnd(i, 6)) + i * 4.1F);
         float l = b > 0.0F ? b * b : 0.0F;
         pts[i] = new float[]{x, y, z};
         lit[i] = 0.3F + 0.7F * l;
         sprite(g, x, y, z, (0.13F + 0.13F * l) * c.s, argb(c.color, c.a * 0.85F * lit[i]));
      }
      VertexConsumer w = c.vcp.getBuffer(white());
      for (int i = 0; i < n; i++) sprite(w, pts[i][0], pts[i][1], pts[i][2], 0.03F * c.s, argb(mix(c.color, 0xFFFFFF, 0.6F), c.a * lit[i]));
   }

   /** Aurora: a waving curtain of light circling you, bright along its lower hem and fading upward, shimmering as it ripples. */
   private static void aurora(Ctx c) {
      int segs = 64;
      float r = (c.w * 0.5F + 0.6F) * c.s;
      int low = c.natural ? 0x5AFFB0 : c.color, high = c.natural ? 0xB070FF : mix(c.color, 0xFFFFFF, 0.5F);
      float[] xs = new float[segs + 1], zs = new float[segs + 1], ys = new float[segs + 1], hs = new float[segs + 1], bs = new float[segs + 1];
      for (int s = 0; s <= segs; s++) {
         float ang = s * MathHelper.TAU / segs;
         float rr = r * (1.0F + 0.14F * MathHelper.sin(ang * 3.0F + c.t * 0.8F));
         xs[s] = c.fx + MathHelper.cos(ang + c.t * 0.12F) * rr;
         zs[s] = c.fz + MathHelper.sin(ang + c.t * 0.12F) * rr;
         ys[s] = c.fy + c.h * 0.3F + 0.18F * c.s * MathHelper.sin(ang * 2.0F - c.t * 1.1F);
         hs[s] = (0.75F + 0.35F * MathHelper.sin(ang * 5.0F + c.t * 1.3F)) * c.s;
         bs[s] = 0.55F + 0.45F * MathHelper.sin(ang * 7.0F - c.t * 2.2F);
      }
      VertexConsumer w = c.vcp.getBuffer(white());
      int midRgb = mix(low, high, 0.5F), hem = mix(low, 0xFFFFFF, 0.5F);
      float lip = 0.012F * c.s;
      for (int s = 0; s < segs; s++) {
         int l1 = argb(low, c.a * 0.55F * bs[s]), l2 = argb(low, c.a * 0.55F * bs[s + 1]);
         int m1 = argb(midRgb, c.a * 0.3F * bs[s]), m2 = argb(midRgb, c.a * 0.3F * bs[s + 1]);
         int t1 = argb(high, 0.0F);
         float mid1 = ys[s] + hs[s] * 0.45F, mid2 = ys[s + 1] + hs[s + 1] * 0.45F;
         quad(w, E, xs[s], ys[s], zs[s], xs[s + 1], ys[s + 1], zs[s + 1], xs[s + 1], mid2, zs[s + 1], xs[s], mid1, zs[s], l1, l2, m2, m1);
         quad(w, E, xs[s], mid1, zs[s], xs[s + 1], mid2, zs[s + 1], xs[s + 1], ys[s + 1] + hs[s + 1], zs[s + 1], xs[s], ys[s] + hs[s], zs[s], m1, m2, t1, t1);
         // A faint skirt under the hem, and the bright hem itself
         float d1 = 0.16F * c.s;
         quad(w, E, xs[s], ys[s] - d1, zs[s], xs[s + 1], ys[s + 1] - d1, zs[s + 1], xs[s + 1], ys[s + 1], zs[s + 1], xs[s], ys[s], zs[s], l1 & 0xFFFFFF, l2 & 0xFFFFFF, l2, l1);
         int e1 = argb(hem, c.a * 0.8F * bs[s]), e2 = argb(hem, c.a * 0.8F * bs[s + 1]);
         quad(w, E, xs[s], ys[s] - lip, zs[s], xs[s + 1], ys[s + 1] - lip, zs[s + 1], xs[s + 1], ys[s + 1] + lip, zs[s + 1], xs[s], ys[s] + lip, zs[s], e1, e2, e2, e1);
      }
      // A few motes drifting up through it
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (int k = 0; k < 14; k++) {
         float prog = frac(c.t * 0.25F + rnd(k, 7));
         float ang = rnd(k, 8) * MathHelper.TAU + c.t * 0.12F;
         sprite(g, c.fx + MathHelper.cos(ang) * r, c.fy + c.h * 0.3F + prog * 1.1F * c.s, c.fz + MathHelper.sin(ang) * r, 0.05F * c.s,
            argb(mix(low, 0xFFFFFF, 0.4F), c.a * 0.8F * MathHelper.sin(prog * MathHelper.PI)));
      }
   }

   /** Petals: soft petals swirling up around you, tumbling as they go, and fading out above your head. */
   private static void petals(Ctx c) {
      int n = 26;
      float r = (c.w * 0.5F + 0.5F) * c.s;
      int col = c.color, tip = c.natural ? 0xFFF0F6 : mix(c.color, 0xFFFFFF, 0.6F);
      float[][] pts = new float[n][];
      VertexConsumer w = c.vcp.getBuffer(white());
      for (int i = 0; i < n; i++) {
         float prog = frac(c.t * 0.16F + rnd(i, 1));
         float ang = rnd(i, 2) * MathHelper.TAU + c.t * 0.9F + prog * 2.5F;
         float rr = r * (0.75F + 0.35F * MathHelper.sin(prog * MathHelper.PI) + 0.15F * rnd(i, 3));
         float x = c.fx + MathHelper.cos(ang) * rr, y = c.fy + prog * (c.h + 0.7F) * (0.85F + 0.3F * rnd(i, 4)), z = c.fz + MathHelper.sin(ang) * rr;
         float fade = MathHelper.sin(prog * MathHelper.PI);
         pts[i] = new float[]{x, y, z, fade};
         MatrixStack m = new MatrixStack();
         m.translate(x, y, z);
         m.multiply(RotationAxis.POSITIVE_Y.rotation(ang + c.t * 1.2F + i));
         m.multiply(RotationAxis.POSITIVE_X.rotation(c.t * (1.5F + rnd(i, 5)) + i * 0.7F));
         float sz = (0.6F + 0.4F * rnd(i, 6)) * c.s;
         m.scale(sz, sz, sz);
         Entry e = m.peek();
         float l = 0.075F, wd = 0.04F;
         int foot = argb(col, c.a * 0.9F * fade), end = argb(tip, c.a * fade);
         quad(w, e, 0.0F, 0.0F, -l, wd, 0.0F, 0.0F, 0.0F, 0.0F, l * 0.8F, -wd, 0.0F, 0.0F, foot, foot, end, foot);
      }
      VertexConsumer g = c.vcp.getBuffer(glow());
      for (float[] p : pts) sprite(g, p[0], p[1], p[2], 0.09F * c.s, argb(col, c.a * 0.3F * p[3]));
   }
}
