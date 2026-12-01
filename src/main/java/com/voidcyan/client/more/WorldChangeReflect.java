package com.voidcyan.client.more;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.LanternBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

/**
 * Rainstorm: the soaked ground mirrors what stands on it. Players, flowers and lights get a dark, slightly rippling
 * reflection drawn onto the open floor in front of them.
 *
 * <p>A mirror in the floor shows each point at its mirror image below the floor. Seen from the camera, that image lands
 * on the floor where the line from the camera to it crosses the floor, so every reflection is drawn flat on the ground,
 * where it is depth tested against the real world and needs no second render of the scene.
 */
final class WorldChangeReflect {
   private WorldChangeReflect() {
   }

   private static final float PX = 0.9375F / 16.0F;
   private static final float LIFT = 0.016F;
   private static RenderPipeline pipeline;
   private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();
   private static Identifier glowId;
   private static boolean failed;

   private record Thing(BlockState state, int x, int y, int z, int floor, int kind) {
   }

   private static final List<Thing> THINGS = new ArrayList<>();
   private static long scanAt, scanKey = Long.MIN_VALUE;
   private static final BlockPos.Mutable A = new BlockPos.Mutable(), B = new BlockPos.Mutable();

   private static final class Soft extends NativeImageBackedTexture {
      Soft(NativeImage image) {
         super(() -> "voidcyan_world_change_reflect_glow", image);
         this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
      }
   }

   static void clear() {
      if (glowId != null) {
         MinecraftClient.getInstance().getTextureManager().destroyTexture(glowId);
         glowId = null;
      }
      LAYERS.clear();
      THINGS.clear();
      scanKey = Long.MIN_VALUE;
   }

   private static RenderLayer layer(Identifier tex) {
      if (pipeline == null) {
         pipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
            .withLocation(Identifier.of("voidcyan", "pipeline/world_change_reflect"))
            .withCull(false)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build();
      }
      return LAYERS.computeIfAbsent(tex, t -> RenderLayerInvoker.voidcyan$of("voidcyan_world_change_reflect", RenderSetup.builder(pipeline).texture("Sampler0", t).build()));
   }

   /** A soft round spot of light, for the long glowing smears lamps leave on wet ground. */
   private static RenderLayer glow() {
      if (glowId == null) {
         NativeImage img = new NativeImage(32, 32, true);
         for (int j = 0; j < 32; j++) {
            for (int i = 0; i < 32; i++) {
               float dx = (i + 0.5F) / 16.0F - 1.0F, dy = (j + 0.5F) / 16.0F - 1.0F, d = dx * dx + dy * dy;
               float a = (float)Math.exp(-d * 3.5F) * clamp01(1.0F - d);
               img.setColorArgb(i, j, Math.round(a * 255.0F) << 24 | 0xFFFFFF);
            }
         }
         glowId = Identifier.of("voidcyan", "world_change/reflect_glow");
         MinecraftClient.getInstance().getTextureManager().registerTexture(glowId, new Soft(img));
      }
      return layer(glowId);
   }

   static void render(WorldRenderContext ctx, MinecraftClient mc, Vec3d cam, float dim, float t) {
      if (failed || ctx.consumers() == null || ctx.matrices() == null) return;
      try {
         ClientWorld w = mc.world;
         MatrixStack.Entry e = ctx.matrices().peek();
         VertexConsumerProvider vcp = ctx.consumers();
         float td = mc.getRenderTickCounter().getTickProgress(false);
         BlockPos at = mc.player.getBlockPos();
         long now = MoreModules.now();
         if (at.asLong() != scanKey || now - scanAt > 500L) {
            scan(w, at);
            scanKey = at.asLong();
            scanAt = now;
         }
         for (Thing k : THINGS) thing(e, vcp, w, k, cam, dim, t);
         for (AbstractClientPlayerEntity p : w.getPlayers()) {
            if (p.isInvisible() || p.isSpectator() || p.isSleeping() || p.isSwimming() || p.isGliding() || p.hasVehicle()) continue;
            if (p == mc.player && mc.options.getPerspective().isFirstPerson()) continue;
            if (p.squaredDistanceTo(cam) > 24.0 * 24.0) continue;
            player(e, vcp, w, p, cam, td, dim, t);
         }
      } catch (Throwable ex) {
         failed = true;
         System.err.println("[voidcyan] World Change reflections stopped: " + ex);
      }
   }

   // ================================================================ what gets reflected

   /** Flowers and lamps around the player that stand on (or above) open floor. */
   private static void scan(ClientWorld w, BlockPos at) {
      THINGS.clear();
      for (int dy = -4; dy <= 4; dy++) {
         for (int dz = -12; dz <= 12; dz++) {
            for (int dx = -12; dx <= 12; dx++) {
               A.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
               BlockState s = w.getBlockState(A);
               if (s.isAir()) continue;
               int kind;
               if (s.isIn(BlockTags.SMALL_FLOWERS)) kind = 0;
               else if (s.getLuminance() >= 10 && s.getFluidState().isEmpty() && !(s.getBlock() instanceof LanternBlock && s.get(LanternBlock.HANGING))) kind = cool(s) ? 2 : 1;
               else continue;
               int floor = Integer.MIN_VALUE;
               for (int y = A.getY(); y >= A.getY() - 4; y--) {
                  B.set(A.getX(), y - 1, A.getZ());
                  BlockState below = w.getBlockState(B);
                  if (below.isSideSolidFullSquare(w, B, Direction.UP)) {
                     floor = y;
                     break;
                  }
               }
               if (floor == Integer.MIN_VALUE) continue;
               THINGS.add(new Thing(s, A.getX(), A.getY(), A.getZ(), floor, kind));
               if (THINGS.size() >= 80) return;
            }
         }
      }
   }

   private static boolean cool(BlockState s) {
      String id = Registries.BLOCK.getId(s.getBlock()).getPath();
      return id.contains("soul") || id.contains("sea_lantern") || id.contains("end_rod") || id.contains("beacon");
   }

   private static void thing(MatrixStack.Entry e, VertexConsumerProvider vcp, ClientWorld w, Thing k, Vec3d cam, float dim, float t) {
      int F = k.floor;
      double H = cam.y - F;
      if (H < 0.3) return;
      B.set(k.x, F, k.z);
      if (!w.isSkyVisible(B)) return;
      double bx = k.x + 0.5, bz = k.z + 0.5;
      float fx = (float)(bx - cam.x), fz = (float)(bz - cam.z), fl = (float)Math.sqrt(fx * fx + fz * fz);
      if (fl < 0.3F) return;
      float fade = 1.0F - smooth(14.0F, 20.0F, fl);
      if (fade <= 0.0F) return;
      float rx = -fz / fl, rz = fx / fl;
      float base = k.y - F;
      if (k.kind == 0) {
         Sprite sp = MinecraftClient.getInstance().getBakedModelManager().getBlockModels().getModelParticleSprite(k.state);
         float light = lit(w, k.x, F, k.z) * dim;
         VertexConsumer vc = vcp.getBuffer(layer(sp.getAtlasId()));
         card(vc, e, w, cam, F, H, bx, bz, rx, rz, -0.42F, 0.42F, base, base + 1.0F,
            sp.getMinU(), sp.getMinV(), sp.getMaxU(), sp.getMaxV(), 0.9F * light, 0.9F * light, 1.0F * light, 0.78F * fade, 0.38F * fade, t, 4);
      } else {
         int c = k.kind == 2 ? 0x7FE8FF : 0xFFB458;
         float r = (c >> 16 & 255) / 255.0F, g = (c >> 8 & 255) / 255.0F, b = (c & 255) / 255.0F;
         VertexConsumer vc = vcp.getBuffer(glow());
         float mid = base + 0.4F;
         // A wide faint halo and a narrow bright streak, both stretched toward the viewer by the mirror
         card(vc, e, w, cam, F, H, bx, bz, rx, rz, -0.9F, 0.9F, Math.max(0.0F, mid - 0.7F), mid + 0.9F, 0, 0, 1, 1, r, g, b, 0.3F * fade, 0.26F * fade, t, 4);
         card(vc, e, w, cam, F, H, bx, bz, rx, rz, -0.32F, 0.32F, Math.max(0.0F, mid - 0.45F), mid + 0.7F, 0, 0, 1, 1, r, g, b, 0.7F * fade, 0.6F * fade, t, 4);
      }
   }

   private static void player(MatrixStack.Entry e, VertexConsumerProvider vcp, ClientWorld w, AbstractClientPlayerEntity p, Vec3d cam, float td, float dim, float t) {
      Vec3d pos = p.getLerpedPos(td);
      int F = floorBelow(w, pos);
      if (F == Integer.MIN_VALUE) return;
      double H = cam.y - F;
      if (H < 0.3) return;
      B.set(MathHelper.floor(pos.x), F, MathHelper.floor(pos.z));
      if (!w.isSkyVisible(B)) return;
      float lift = (float)(pos.y - F);
      if (lift > 3.0F) return;
      float fx = (float)(pos.x - cam.x), fz = (float)(pos.z - cam.z), fl = (float)Math.sqrt(fx * fx + fz * fz);
      if (fl < 0.3F) return;
      float fade = 1.0F - smooth(16.0F, 24.0F, fl);
      if (fade <= 0.0F) return;
      fx /= fl;
      fz /= fl;
      float rx = -fz, rz = fx;
      float yaw = MathHelper.lerpAngleDegrees(td, p.lastBodyYaw, p.bodyYaw) * MathHelper.RADIANS_PER_DEGREE;
      float hx = -MathHelper.sin(yaw), hz = MathHelper.cos(yaw);
      float toCam = -(hx * fx + hz * fz), side = hx * rx + hz * rz;
      SkinTextures skin = p.getSkin();
      boolean slim = skin.model() == PlayerSkinType.SLIM;
      int aw = slim ? 3 : 4;
      VertexConsumer vc = vcp.getBuffer(layer(skin.body().texturePath()));
      float light = lit(w, B.getX(), F, B.getZ()) * dim;
      float r = 0.68F * light, g = 0.7F * light, b = 0.98F * light;
      float a0 = 0.74F * fade, a1 = 0.34F * fade;
      double bx = pos.x, bz = pos.z;
      // Parts as {left, right, bottom, top} in skin pixels from the feet, then the skin rectangle {u, v, w, h}
      if (toCam > 0.7F) {
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 0, 0, 12, 4, 20, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, 0, 4, 0, 12, 20, 52, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 12, 24, 20, 20, 8, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4 - aw, -4, 12, 24, 44, 20, aw, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, 4, 4 + aw, 12, 24, 36, 52, aw, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 24, 32, 8, 8, 8, 8, r, g, b, a0, a1, t);
      } else if (toCam < -0.7F) {
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 0, 0, 12, 28, 52, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, 0, 4, 0, 12, 12, 20, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 12, 24, 32, 20, 8, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4 - aw, -4, 12, 24, slim ? 43 : 44, 52, aw, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, 4, 4 + aw, 12, 24, slim ? 51 : 52, 20, aw, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 24, 32, 24, 8, 8, 8, r, g, b, a0, a1, t);
      } else if (side > 0.0F) {
         // Seen from their right: the right leg, the right arm in front of the body, the right of the head
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -2, 2, 0, 12, 0, 20, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -2, 2, 12, 24, 40, 20, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 24, 32, 0, 8, 8, 8, r, g, b, a0, a1, t);
      } else {
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -2, 2, 0, 12, 24, 52, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -2, 2, 12, 24, slim ? 39 : 40, 52, 4, 12, r, g, b, a0, a1, t);
         part(vc, e, w, cam, F, H, bx, bz, rx, rz, lift, -4, 4, 24, 32, 16, 8, 8, 8, r, g, b, a0, a1, t);
      }
   }

   private static void part(VertexConsumer vc, MatrixStack.Entry e, ClientWorld w, Vec3d cam, int F, double H, double bx, double bz, float rx, float rz,
                            float lift, int left, int right, int bottom, int top, int u, int v, int uw, int vh, float r, float g, float b, float a0, float a1, float t) {
      float yb = lift + bottom * PX, yt = lift + top * PX;
      // Fade from the feet (strong) to the head (faint)
      float ab = a0 + (a1 - a0) * clamp01(bottom / 32.0F), at = a0 + (a1 - a0) * clamp01(top / 32.0F);
      card(vc, e, w, cam, F, H, bx, bz, rx, rz, left * PX, right * PX, yb, yt, u / 64.0F, v / 64.0F, (u + uw) / 64.0F, (v + vh) / 64.0F, r, g, b, ab, at, t, 3);
   }

   /**
    * Draws the mirror image of an upright picture standing at (bx, bz) on the floor at height F: the picture spans s0..s1
    * sideways (screen right is +) and y0..y1 above the floor. u0, v0 is the picture's top left. Each of the n slices is
    * only drawn where open floor lies under it.
    */
   private static void card(VertexConsumer vc, MatrixStack.Entry e, ClientWorld w, Vec3d cam, int F, double H, double bx, double bz, float rx, float rz,
                            float s0, float s1, float y0, float y1, float u0, float v0, float u1, float v1, float r, float g, float b, float a0, float a1, float t, int n) {
      float ry = (float)(F - cam.y) + LIFT;
      float ox = (float)(bx - cam.x), oz = (float)(bz - cam.z);
      float sm = (s0 + s1) * 0.5F;
      for (int i = 0; i < n; i++) {
         float ya = y0 + (y1 - y0) * i / n, yb = y0 + (y1 - y0) * (i + 1) / n;
         // Skip the slice unless its middle lands on open floor
         float ym = (ya + yb) * 0.5F, km = (float)(H / (H + ym));
         float cx = (ox + rx * sm) * km, cz = (oz + rz * sm) * km;
         if (!floorOk(w, MathHelper.floor(cam.x + cx), F, MathHelper.floor(cam.z + cz))) continue;
         float va = v1 + (v0 - v1) * i / n, vb = v1 + (v0 - v1) * (i + 1) / n;
         int ca = color(r, g, b, a0 + (a1 - a0) * i / n), cb = color(r, g, b, a0 + (a1 - a0) * (i + 1) / n);
         vertex(vc, e, ox, oz, rx, rz, s0, ya, H, ry, t).texture(u0, va).color(ca);
         vertex(vc, e, ox, oz, rx, rz, s0, yb, H, ry, t).texture(u0, vb).color(cb);
         vertex(vc, e, ox, oz, rx, rz, s1, yb, H, ry, t).texture(u1, vb).color(cb);
         vertex(vc, e, ox, oz, rx, rz, s1, ya, H, ry, t).texture(u1, va).color(ca);
      }
   }

   /** Where the mirror image of the point s sideways and y up lands on the floor, with a gentle ripple. */
   private static VertexConsumer vertex(VertexConsumer vc, MatrixStack.Entry e, float ox, float oz, float rx, float rz, float s, float y, double H, float ry, float t) {
      float k = (float)(H / (H + y));
      float sw = s + (float)Math.sin(t * 2.3F + y * 6.5F + ox * 0.7F) * 0.022F * (0.3F + y);
      return vc.vertex(e, (ox + rx * sw) * k, ry, (oz + rz * sw) * k);
   }

   // ================================================================ helpers

   /** The floor under a point: the top of the first full block at or below it, within three blocks. */
   private static int floorBelow(ClientWorld w, Vec3d pos) {
      int y = MathHelper.floor(pos.y + 0.01);
      int x = MathHelper.floor(pos.x), z = MathHelper.floor(pos.z);
      for (int i = 0; i <= 3; i++) {
         A.set(x, y - i - 1, z);
         if (w.getBlockState(A).isSideSolidFullSquare(w, A, Direction.UP)) return y - i;
      }
      return Integer.MIN_VALUE;
   }

   /** A full block whose top is at F with nothing solid standing on it (grass and flowers are fine, they just cover it). */
   private static boolean floorOk(ClientWorld w, int x, int F, int z) {
      A.set(x, F - 1, z);
      if (!w.getBlockState(A).isSideSolidFullSquare(w, A, Direction.UP)) return false;
      A.set(x, F, z);
      BlockState s = w.getBlockState(A);
      return s.isAir() || s.getFluidState().isEmpty() && s.getCollisionShape(w, A).isEmpty();
   }

   private static float lit(ClientWorld w, int x, int y, int z) {
      A.set(x, y, z);
      float sky = w.getLightLevel(LightType.SKY, A) / 15.0F, block = w.getLightLevel(LightType.BLOCK, A) / 15.0F;
      return 0.3F + 0.7F * Math.max(sky, block * 0.9F);
   }

   private static int color(float r, float g, float b, float a) {
      return c255(a * 255.0F) << 24 | c255(r * 255.0F) << 16 | c255(g * 255.0F) << 8 | c255(b * 255.0F);
   }

   private static int c255(float v) {
      return Math.max(0, Math.min(255, Math.round(v)));
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }

   private static float smooth(float a, float b, float v) {
      float t = clamp01((v - a) / (b - a));
      return t * t * (3.0F - 2.0F * t);
   }
}
