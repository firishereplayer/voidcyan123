package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.cosmetic.GlowShapes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Kill Effects: what happens to a player you kill (client only). The corpse is hidden and a copy of their model
 * (and their skin turned into little cubes) plays the effect: tentacles drag them into a void, they blow away like dust,
 * get impaled by swords, freeze and shatter, or get pulled into a black hole.
 */
public final class KillEffects {
   public static final String[] EFFECTS = {"Portal", "Disintegrate", "Swords", "Ice Shatter", "Black Hole", "Cyan Shatter", "Rift Tear", "Echo Ghost",
      "Shockwave Ring", "Chicken Swap", "Gravestone", "Light Beam", "Firework", "Lightning", "Matrix", "Tornado", "Lava Melt", "Confetti", "Explosion", "Glitch",
      "Inferno", "Bubbles"};
   /** Seconds each effect runs; from Firework on the effects are KillFxExtra's. */
   private static final float[] DURATION = {2.8F, 2.4F, 3.2F, 2.4F, 2.6F, 2.4F, 1.6F, 2.6F, 1.9F, 4.0F, 5.0F, 4.0F, 3.0F, 2.6F, 2.8F, 2.8F, 3.0F, 3.2F, 2.4F,
      2.2F, 2.8F, 3.0F};
   public static final int PORTAL = 0, DUST = 1, SWORDS = 2, ICE = 3, HOLE = 4, SHATTER = 5, RIFT = 6, GHOST = 7, WAVE = 8, CHICKEN = 9, GRAVE = 10, BEAM = 11;
   public static boolean enabled = false;
   public static int effect = 0;
   public static boolean anyDeath = false;
   public static boolean sounds = true;

   /** One cube of the victim's body: local position (blocks; +X their left, +Z forward), size and skin color. */
   private record Voxel(float x, float y, float z, float sx, float sy, float sz, int rgb, float seed) {
   }

   private static final class Fx {
      int kind;
      int entityId;
      long start;
      double x, y, z;
      float yaw;
      EntityRenderState state;
      Voxel[] voxels;
      float windX, windZ;
      long seed;
      boolean[] played = new boolean[8];
      String name = "";
      Identifier skin;
      /** Gravestone: which way its front faces (toward you); the chicken and the name tag holder. */
      float faceYaw;
      Entity chicken, tag;
      /** Light beam: when the body has risen out of render distance (seconds); worked out on the first frame. */
      float gone = -1.0F;
   }

   private static final List<Fx> ACTIVE = new ArrayList<>();
   private static final Map<Identifier, int[]> SKINS = new HashMap<>();
   private static final Quaternionf Q = new Quaternionf();
   /** Dev visual test: when 0 or more, every running effect is held at this many seconds in. */
   public static float testTime = -1.0F;
   private static Identifier white, portalTex, swordTex, riftTex, beamTex;

   private KillEffects() {
   }

   // ---- triggers ----

   /** A player died near you; `mine` when the kill was yours. */
   public static void onDeath(PlayerEntity victim, boolean mine) {
      MinecraftClient mc = MinecraftClient.getInstance();
      float td = mc.getRenderTickCounter().getTickProgress(false);
      onDeath(victim, mine, victim.getLerpedPos(td), MathHelper.lerpAngleDegrees(td, victim.lastBodyYaw, victim.bodyYaw));
   }

   /** Same, at a given spot: used when the server teleported or removed them instead of letting them die. */
   public static void onDeath(PlayerEntity victim, boolean mine, Vec3d p, float yaw) {
      if (!enabled || !mine && !anyDeath) return;
      for (Fx f : ACTIVE) if (f.entityId == victim.getId()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      Vec3d from = mc.player != null ? mc.player.getEntityPos() : p.add(0, 0, -1);
      start(effect, victim, victim.getId(), p, yaw, (float)(p.x - from.x), (float)(p.z - from.z));
   }

   /** Plays the selected effect on a copy of you, three blocks in front, facing you. */
   public static void preview() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return;
      Vec3d look = mc.player.getRotationVec(1.0F);
      double lx = look.x, lz = look.z, l = Math.max(1.0E-3, Math.sqrt(lx * lx + lz * lz));
      Vec3d p = mc.player.getEntityPos().add(lx / l * 3.0, 0, lz / l * 3.0);
      float yaw = MathHelper.wrapDegrees(mc.player.getYaw() + 180.0F);
      start(effect, mc.player, -1, p, yaw, (float)(lx / l), (float)(lz / l));
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void start(int kind, PlayerEntity victim, int entityId, Vec3d pos, float yaw, float windX, float windZ) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Fx f = new Fx();
      f.kind = MathHelper.clamp(kind, 0, EFFECTS.length - 1);
      f.entityId = entityId;
      f.start = System.currentTimeMillis();
      f.x = pos.x;
      f.y = pos.y;
      f.z = pos.z;
      f.yaw = yaw;
      f.seed = System.nanoTime();
      float wl = (float)Math.sqrt(windX * windX + windZ * windZ);
      // Dust drifts away from you, a little to the side
      f.windX = wl < 1.0E-3F ? 1.0F : (windX / wl) * 0.87F - (windZ / wl) * 0.5F;
      f.windZ = wl < 1.0E-3F ? 0.0F : (windZ / wl) * 0.87F + (windX / wl) * 0.5F;
      try {
         EntityRenderManager disp = mc.getEntityRenderDispatcher();
         EntityRenderer r = disp.getRenderer(victim);
         EntityRenderState st = r.createRenderState();
         r.updateRenderState(victim, st, mc.getRenderTickCounter().getTickProgress(false));
         st.displayName = null;
         st.outlineColor = 0;
         st.shadowPieces.clear();
         st.invisible = false;
         if (st instanceof LivingEntityRenderState ls) {
            ls.deathTime = 0.0F;
            ls.hurt = false;
            ls.bodyYaw = yaw;
            ls.relativeHeadYaw = 0.0F;
         }
         f.state = st;
         f.voxels = buildVoxels(st);
         if (st instanceof PlayerEntityRenderState ps && ps.skinTextures != null) f.skin = ps.skinTextures.body().texturePath();
      } catch (Throwable t) {
         f.state = null;
         f.voxels = new Voxel[0];
      }
      f.name = victim.getName().getString();
      // The gravestone's front turns toward you
      Vec3d me = mc.player != null ? mc.player.getEntityPos() : pos.add(0, 0, 1);
      f.faceYaw = (float)Math.toDegrees(Math.atan2(-(me.x - pos.x), me.z - pos.z));
      ACTIVE.add(f);
      if (ACTIVE.size() > 12) ACTIVE.remove(0);
   }

   /** True while an effect plays for this entity: its real (dying) body isn't drawn. */
   public static boolean hides(Entity e) {
      if (ACTIVE.isEmpty()) return false;
      // Only near the effect: on servers that respawn by teleporting, the same player is alive again elsewhere
      for (Fx f : ACTIVE) if (f.entityId == e.getId() && e.squaredDistanceTo(f.x, f.y, f.z) < 25.0) return true;
      return false;
   }

   // ---- skin → cubes ----

   private static int[] skin(Identifier id) {
      if (id == null) return null;
      int[] cached = SKINS.get(id);
      if (cached != null || SKINS.containsKey(id)) return cached;
      int[] px = null;
      MinecraftClient mc = MinecraftClient.getInstance();
      NativeImage img = null;
      boolean close = false;
      try {
         AbstractTexture t = mc.getTextureManager().getTexture(id);
         if (t instanceof NativeImageBackedTexture n) img = n.getImage();
         if (img == null) {
            var res = mc.getResourceManager().getResource(id);
            if (res.isPresent()) {
               try (var in = res.get().getInputStream()) {
                  img = NativeImage.read(in);
                  close = true;
               }
            }
         }
         if (img != null && img.getWidth() >= 64 && img.getHeight() >= 32) {
            px = new int[64 * 64];
            int sx = img.getWidth() / 64;
            for (int y = 0; y < Math.min(64, img.getHeight() / sx); y++) {
               for (int x = 0; x < 64; x++) px[y * 64 + x] = img.getColorArgb(x * sx, y * sx);
            }
         }
      } catch (Exception ignored) {
      } finally {
         if (close && img != null) img.close();
      }
      if (SKINS.size() > 32) SKINS.clear();
      SKINS.put(id, px);
      return px;
   }

   private static int skinAt(int[] px, int u, int v, int ou, int ov) {
      if (px == null || u < 0 || v < 0 || u >= 64 || v >= 64) return 0;
      int over = ou >= 0 && ov >= 0 && ou < 64 && ov < 64 ? px[ov * 64 + ou] : 0;
      if ((over >>> 24) > 128) return over;
      return px[v * 64 + u];
   }

   /** Cubes (2x2 skin pixels each, front and back half) that rebuild the player's body in their own colors. */
   private static Voxel[] buildVoxels(EntityRenderState st) {
      int[] px = null;
      boolean slim = false;
      if (st instanceof PlayerEntityRenderState ps && ps.skinTextures != null) {
         px = skin(ps.skinTextures.body().texturePath());
         slim = ps.skinTextures.model() == PlayerSkinType.SLIM;
      }
      int aw = slim ? 3 : 4;
      // x0, x1, y0, y1, z0, z1 (pixels) and the skin's front / back / overlay front / overlay back corners
      int[][] parts = {
         {-4, 4, 24, 32, -4, 4, 8, 8, 24, 8, 40, 8, 56, 8},
         {-4, 4, 12, 24, -2, 2, 20, 20, 32, 20, 20, 36, 32, 36},
         {-4 - aw, -4, 12, 24, -2, 2, 44, 20, 48 + aw, 20, 44, 36, 48 + aw, 36},
         {4, 4 + aw, 12, 24, -2, 2, 36, 52, 40 + aw, 52, 52, 52, 56 + aw, 52},
         {-4, 0, 0, 12, -2, 2, 4, 20, 12, 20, 4, 36, 12, 36},
         {0, 4, 0, 12, -2, 2, 20, 52, 28, 52, 4, 52, 12, 52}
      };
      List<Voxel> out = new ArrayList<>();
      Random rng = new Random(31L);
      for (int[] p : parts) {
         int w = p[1] - p[0], h = p[3] - p[2];
         for (int side = 0; side < 2; side++) {
            for (int cx = 0; cx < w; cx += 2) {
               for (int cy = 0; cy < h; cy += 2) {
                  int cw = Math.min(2, w - cx), ch = Math.min(2, h - cy);
                  int u, v, ou, ov;
                  float x0;
                  if (side == 0) {
                     u = p[6] + cx;
                     v = p[7] + cy;
                     ou = p[10] + cx;
                     ov = p[11] + cy;
                     x0 = p[0] + cx;
                  } else {
                     u = p[8] + cx;
                     v = p[9] + cy;
                     ou = p[12] + cx;
                     ov = p[13] + cy;
                     x0 = p[1] - cx - cw;
                  }
                  int c = skinAt(px, u, v, ou, ov);
                  if (px != null && (c >>> 24) < 100) continue;
                  int rgb = px == null ? 0x8C8C8C : c & 0xFFFFFF;
                  float yTop = p[3] - cy;
                  float zMid = side == 0 ? p[5] / 2.0F : p[4] / 2.0F;
                  float depth = (p[5] - p[4]) / 2.0F;
                  out.add(new Voxel((x0 + cw / 2.0F) / 16.0F, (yTop - ch / 2.0F) / 16.0F, zMid / 16.0F, cw / 16.0F, ch / 16.0F, depth / 16.0F, rgb, rng.nextFloat()));
               }
            }
         }
      }
      return out.toArray(new Voxel[0]);
   }

   // ---- textures ----

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_killfx", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static Identifier white() {
      if (white == null) white = Identifier.of("voidcyan", "textures/misc/white.png");
      return white;
   }

   /** A black void with a glowing purple rim. */
   private static Identifier portalTex() {
      if (portalTex == null) {
         int n = 128;
         NativeImage img = new NativeImage(n, n, true);
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float dx = (x + 0.5F) / n * 2 - 1, dy = (y + 0.5F) / n * 2 - 1;
               float r = (float)Math.sqrt(dx * dx + dy * dy);
               double a = Math.atan2(dy, dx);
               float edge = 0.8F + 0.03F * (float)Math.sin(a * 5 + 1) + 0.02F * (float)Math.sin(a * 11 + 3);
               int argb = 0;
               if (r < edge) {
                  // Pitch black in the middle, a faint purple swirl toward the edge, then the bright rim
                  float swirl = 0.5F + 0.5F * (float)Math.sin(r * 14.0 - a * 3.0);
                  float outer = MathHelper.clamp((r / edge - 0.55F) / 0.33F, 0.0F, 1.0F);
                  int c = CosmeticTextures.mixRgb(0x030106, 0x2C0E52, outer * (0.6F + 0.4F * swirl));
                  float rim = MathHelper.clamp((r - (edge - 0.11F)) / 0.11F, 0.0F, 1.0F);
                  c = CosmeticTextures.mixRgb(c, CosmeticTextures.mixRgb(0x8A3CFF, 0xE8C8FF, rim), rim);
                  argb = 0xFF000000 | c;
               } else if (r < edge + 0.18F) {
                  float g = 1.0F - (r - edge) / 0.18F;
                  argb = (int)(g * g * 220) << 24 | 0xA65CFF;
               }
               img.setColorArgb(x, y, argb);
            }
         }
         portalTex = Identifier.of("voidcyan", "killfx/portal");
         MinecraftClient.getInstance().getTextureManager().registerTexture(portalTex, new Smooth(img));
      }
      return portalTex;
   }

   /** Pixel-art spectral sword: tip at the top. 16 x 64. */
   private static Identifier swordTex() {
      if (swordTex == null) {
         NativeImage img = new NativeImage(16, 64, true);
         for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 16; x++) {
               int c = 0;
               float cx = Math.abs(x - 7.5F);
               if (y < 48) {
                  float half = Math.min(2.6F, 0.5F + y * 0.18F);
                  if (cx <= half) {
                     c = cx < 0.6F ? 0xFFF4FBFF : cx > half - 1.0F ? 0xFF6FE8FF : 0xFFB8D4EC;
                  }
               } else if (y < 51) {
                  if (x >= 1 && x <= 14) c = x == 1 || x == 14 || y == 50 ? 0xFF8A6A1E : 0xFFE6B84A;
               } else if (y < 61) {
                  if (cx <= 1.0F) c = (y % 2 == 0) ? 0xFF4A2A18 : 0xFF6A4026;
               } else {
                  if (cx <= 1.6F) c = 0xFFE6B84A;
               }
               img.setColorArgb(x, y, c);
            }
         }
         swordTex = Identifier.of("voidcyan", "killfx/sword");
         MinecraftClient.getInstance().getTextureManager().registerTexture(swordTex, new NativeImageBackedTexture(() -> "voidcyan_killfx_sword", img));
      }
      return swordTex;
   }

   // ---- frame ----

   private static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private static float easeOutBack(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      float u = t - 1.0F;
      return 1.0F + 2.7F * u * u * u + 1.7F * u * u;
   }

   private static void sound(ClientWorld world, Fx f, int slot, SoundEvent s, float vol, float pitch) {
      if (!sounds || f.played[slot]) return;
      f.played[slot] = true;
      world.playSoundClient(f.x, f.y + 1.0, f.z, s, SoundCategory.PLAYERS, vol, pitch, false);
   }

   /** World offset for a point in the victim's local frame (+X their left, +Z forward). */
   private static double wx(Fx f, float lx, float lz) {
      double yr = Math.toRadians(f.yaw);
      return Math.cos(yr) * lx - Math.sin(yr) * lz;
   }

   private static double wz(Fx f, float lx, float lz) {
      double yr = Math.toRadians(f.yaw);
      return Math.sin(yr) * lx + Math.cos(yr) * lz;
   }

   public static void render(WorldRenderContext ctx) {
      if (ACTIVE.isEmpty()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientWorld world = mc.world;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (world == null || matrices == null || consumers == null) {
         ACTIVE.clear();
         return;
      }
      long now = System.currentTimeMillis();
      if (testTime >= 0.0F) for (Fx f : ACTIVE) f.start = now - (long)(testTime * 1000.0F);
      for (Fx f : ACTIVE) if (f.kind == BEAM && f.gone < 0.0F) f.gone = beamGone(mc, f);
      // The light beam lasts until its body is out of sight, then a second more while the light fades
      ACTIVE.removeIf(f -> (now - f.start) / 1000.0F > (f.kind == BEAM ? f.gone + 1.0F : DURATION[f.kind]));
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      float time = (now % 3_600_000L) / 1000.0F;

      // 1. Bodies (copy of the player model) while they're still whole; the chicken and the gravestone's name tag
      for (Fx f : ACTIVE) {
         float t = (now - f.start) / 1000.0F;
         if (f.state != null) renderBody(ctx, mc, world, matrices, cam, f, t);
         if (f.kind == CHICKEN) renderChicken(ctx, mc, world, matrices, cam, f, t);
         if (f.kind == GRAVE) renderGraveTag(ctx, mc, world, matrices, cam, f, t);
         sounds(world, f, t);
      }
      // 2. Skin cubes (dust, shards of the body, pulled into the hole, the ghost) and dust kicked up
      VertexConsumer cubes = consumers.getBuffer(RenderLayers.entityTranslucent(white()));
      for (Fx f : ACTIVE) renderVoxels(cubes, matrices, world, cam, f, (now - f.start) / 1000.0F);
      for (Fx f : ACTIVE) if (f.kind == PORTAL) renderTentacles(cubes, matrices, world, cam, f, (now - f.start) / 1000.0F, time);
      for (Fx f : ACTIVE) if (f.kind == WAVE || f.kind == CHICKEN || f.kind == GRAVE) renderDebris(cubes, matrices, world, cam, f, (now - f.start) / 1000.0F);
      for (Fx f : ACTIVE) if (f.kind >= KillFxExtra.FIRST) renderSmoke(cubes, matrices, world, cam, f, (now - f.start) / 1000.0F);
      // Rift crack
      VertexConsumer rift = consumers.getBuffer(RenderLayers.entityTranslucent(riftTex()));
      for (Fx f : ACTIVE) if (f.kind == RIFT) renderRift(rift, matrices, mc, cam, f, (now - f.start) / 1000.0F);
      // 3. Portal surface
      VertexConsumer portal = consumers.getBuffer(RenderLayers.entityTranslucent(portalTex()));
      for (Fx f : ACTIVE) if (f.kind == PORTAL) renderPortal(portal, matrices, cam, f, (now - f.start) / 1000.0F, time);
      // 4. Swords
      VertexConsumer swords = consumers.getBuffer(RenderLayers.entityCutoutNoCull(swordTex()));
      for (Fx f : ACTIVE) if (f.kind == SWORDS) renderSwords(swords, matrices, world, cam, f, (now - f.start) / 1000.0F);
      // 5. Block textures (one atlas): ice, cyan glass shards, the gravestone's stone
      var models = mc.getBakedModelManager().getBlockModels();
      net.minecraft.client.texture.Sprite ice = models.getModelParticleSprite(net.minecraft.block.Blocks.ICE.getDefaultState());
      net.minecraft.client.texture.Sprite glass = models.getModelParticleSprite(net.minecraft.block.Blocks.CYAN_STAINED_GLASS.getDefaultState());
      net.minecraft.client.texture.Sprite stone = models.getModelParticleSprite(net.minecraft.block.Blocks.POLISHED_ANDESITE.getDefaultState());
      VertexConsumer iceVc = consumers.getBuffer(RenderLayers.entityTranslucent(ice.getAtlasId()));
      for (Fx f : ACTIVE) {
         float t = (now - f.start) / 1000.0F;
         if (f.kind == ICE) renderIce(iceVc, ice, matrices, world, cam, f, t);
         else if (f.kind == SHATTER) renderGlassShards(iceVc, glass, matrices, world, cam, f, t);
         else if (f.kind == GRAVE) renderGrave(iceVc, stone, matrices, world, cam, f, t);
      }
      // Gravestone portrait: their face from their own skin
      for (Fx f : ACTIVE) {
         if (f.kind != GRAVE || f.skin == null) continue;
         renderGraveFace(consumers.getBuffer(RenderLayers.entityCutout(f.skin)), matrices, world, cam, f, (now - f.start) / 1000.0F);
      }
      // 6. Glow: sparkles, flashes, rings, the black hole's disk
      VertexConsumer glow = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.glow()));
      for (Fx f : ACTIVE) renderGlow(glow, matrices, mc, cam, f, (now - f.start) / 1000.0F, time);
      VertexConsumer ring = consumers.getBuffer(RenderLayers.eyes(CosmeticTextures.halo(0)));
      for (Fx f : ACTIVE) renderRings(ring, matrices, mc, cam, f, (now - f.start) / 1000.0F, time);
      VertexConsumer beam = consumers.getBuffer(RenderLayers.eyes(beamTex()));
      for (Fx f : ACTIVE) if (f.kind == BEAM) renderBeam(beam, matrices, cam, f, (now - f.start) / 1000.0F, time);
      VertexConsumer dark = consumers.getBuffer(RenderLayers.entityTranslucent(CosmeticTextures.glow()));
      for (Fx f : ACTIVE) if (f.kind == HOLE) renderHoleCore(dark, matrices, mc, cam, f, (now - f.start) / 1000.0F);
   }

   private static void sounds(ClientWorld world, Fx f, float t) {
      if (f.kind >= KillFxExtra.FIRST) {
         soundsExtra(world, f, t);
         return;
      }
      switch (f.kind) {
         case PORTAL -> {
            sound(world, f, 0, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.8F, 0.5F);
            if (t > 0.3F) sound(world, f, 1, SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 0.8F, 0.7F);
            if (t > 0.92F) sound(world, f, 2, SoundEvents.ENTITY_PHANTOM_BITE, 0.9F, 0.6F);
            if (t > 1.05F) sound(world, f, 3, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.9F, 0.4F);
            if (t > 2.2F) sound(world, f, 4, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.7F, 1.4F);
         }
         case DUST -> sound(world, f, 0, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.7F, 0.6F);
         case SWORDS -> {
            for (int i = 0; i < 5; i++) if (t > 0.24F + i * 0.16F) sound(world, f, i, SoundEvents.ITEM_TRIDENT_HIT, 0.8F, 1.0F + i * 0.08F);
            if (t > 2.5F) sound(world, f, 5, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.6F, 1.2F);
         }
         case ICE -> {
            sound(world, f, 0, SoundEvents.BLOCK_POWDER_SNOW_PLACE, 1.0F, 0.8F);
            if (t > 0.62F) sound(world, f, 1, SoundEvents.BLOCK_GLASS_BREAK, 1.0F, 0.9F);
            if (t > 0.66F) sound(world, f, 2, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.0F, 1.2F);
         }
         case HOLE -> {
            sound(world, f, 0, SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 0.5F, 1.4F);
            if (t > 1.95F) sound(world, f, 1, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.35F, 1.6F);
         }
         case SHATTER -> {
            if (t > 0.15F) sound(world, f, 0, SoundEvents.BLOCK_GLASS_BREAK, 1.0F, 1.25F);
            if (t > 0.18F) sound(world, f, 1, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 0.9F, 1.5F);
         }
         case RIFT -> {
            sound(world, f, 0, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.8F, 1.6F);
            if (t > 0.85F) sound(world, f, 1, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.7F, 1.9F);
         }
         case GHOST -> {
            if (t > 0.15F) sound(world, f, 0, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.6F, 2.0F);
            if (t > 1.0F) sound(world, f, 1, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 0.5F, 1.8F);
         }
         case WAVE -> {
            if (t > 0.5F) sound(world, f, 0, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.25F, 2.0F);
         }
         case BEAM -> {
            sound(world, f, 0, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.2F);
            if (t > 0.5F) sound(world, f, 1, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 0.6F, 2.0F);
            if (t > f.gone - 0.03F) sound(world, f, 2, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.8F, 1.6F);
         }
         case CHICKEN -> {
            if (t > 0.15F) sound(world, f, 0, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.6F, 1.6F);
            if (t > 0.3F) sound(world, f, 1, SoundEvents.ENTITY_CHICKEN_HURT, 1.0F, 1.0F);
            if (t > 1.6F) sound(world, f, 2, SoundEvents.ENTITY_CHICKEN_AMBIENT, 1.0F, 1.2F);
         }
         default -> {
            if (t > 0.45F) sound(world, f, 0, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.4F, 1.4F);
            if (t > 0.5F) sound(world, f, 1, SoundEvents.BLOCK_STONE_PLACE, 1.0F, 0.7F);
            if (t > 4.4F) sound(world, f, 2, SoundEvents.BLOCK_STONE_PLACE, 0.8F, 0.6F);
         }
      }
   }

   /** How long this effect's real model shows (the light beam's lasts until it's out of render distance). */
   private static float bodyUntil(Fx f) {
      return f.kind == BEAM ? f.gone : bodyUntil(f.kind);
   }

   /** How long the real model shows before the effect takes it over (seconds); 0 = never. */
   private static float bodyUntil(int kind) {
      return switch (kind) {
         case PORTAL -> 2.1F;
         case DUST -> 0.12F;
         case SWORDS -> 2.5F;
         case ICE -> 0.62F;
         case SHATTER -> 0.15F;
         case RIFT -> 0.8F;
         case GHOST -> 1.0F;
         case WAVE -> 1.35F;
         case CHICKEN -> 0.18F;
         case GRAVE -> 0.48F;
         case BEAM -> BEAM_GONE;
         default -> kind >= KillFxExtra.FIRST ? KillFxExtra.bodyUntil(kind) : 0.25F;
      };
   }

   // ---- light beam ----

   /** When the lifted body vanishes up the beam in the GUI preview; the light fades only after that. */
   private static final float BEAM_GONE = 3.0F;

   /** Steady climb that keeps gathering speed, so it can carry them all the way out of render distance. */
   private static float beamRise(float t) {
      if (t < 0.45F) return 0.0F;
      float u = t - 0.45F, v = Math.max(0.0F, u - 1.2F);
      return 1.9F * u + 0.9F * u * u + 1.2F * v * v * v;
   }

   /**
    * When the body has risen out of render distance, seen from where the camera is when the beam lands: the light
    * beam ends then.
    */
   private static float beamGone(MinecraftClient mc, Fx f) {
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      double r = MathHelper.clamp(mc.options.getClampedViewDistance() * 16.0, 32.0, 1024.0);
      double dx = f.x - cam.x, dz = f.z - cam.z, flat = dx * dx + dz * dz;
      double up = flat < r * r ? Math.sqrt(r * r - flat) : 0.0;
      float need = (float)Math.max(12.0, cam.y - (f.y + 1.0) + up);
      float t = 1.0F;
      while (t < 30.0F && beamRise(t) < need) t += 0.02F;
      return t;
   }

   /** How high the beam has lifted them (GUI preview timing). */
   public static float beamLift(float t) {
      return beamLift(t, BEAM_GONE);
   }

   /**
    * How high the beam has lifted them: rising the whole way (no stopping halfway), gathering speed, with a last quick
    * burst just before they vanish at {@code gone}.
    */
   public static float beamLift(float t, float gone) {
      if (t < 0.45F) return 0.0F;
      float u = t - 0.45F;
      float burst = t > gone - 0.35F ? t - (gone - 0.35F) : 0.0F;
      return beamRise(t) + 9.0F * burst * burst + 0.08F * (float)Math.sin(t * 5.0F) * Math.min(1.0F, u * 3.0F);
   }

   /** Beam strength (GUI preview timing). */
   public static float beamPower(float t) {
      return beamPower(t, BEAM_GONE);
   }

   /** Beam strength (0..1): slams down from the sky, holds, then fades after they're gone. */
   public static float beamPower(float t, float gone) {
      if (t < 0.3F) return ease(t / 0.3F);
      // Holds a moment after they vanish, then fades
      if (t > gone + 0.2F) return 1.0F - ease(Math.min(1.0F, (t - gone - 0.2F) / 0.7F));
      return 1.0F;
   }

   /** Soft vertical light column: bright core, warm edges, fading toward the top. 32 x 128, white so it can be tinted. */
   public static Identifier beamTex() {
      if (beamTex == null) {
         NativeImage img = new NativeImage(32, 128, true);
         for (int y = 0; y < 128; y++) {
            float v = (y + 0.5F) / 128.0F;
            // Even all the way up: the column reaches the sky instead of fading out halfway
            float top = 1.0F;
            for (int x = 0; x < 32; x++) {
               float u = (x + 0.5F) / 32.0F - 0.5F;
               float a = (float)Math.exp(-u * u / 0.035F) * 0.75F + (float)Math.exp(-u * u / 0.004F) * 0.6F;
               img.setColorArgb(x, y, (int)(Math.min(1.0F, a * top) * 255) << 24 | 0xFFFFFF);
            }
         }
         beamTex = Identifier.of("voidcyan", "killfx/beam");
         MinecraftClient.getInstance().getTextureManager().registerTexture(beamTex, new Smooth(img));
      }
      return beamTex;
   }

   private static void renderBeam(VertexConsumer vc, MatrixStack matrices, Vec3d cam, Fx f, float t, float time) {
      float p = beamPower(t, f.gone);
      if (p <= 0.01F) return;
      double ox = f.x - cam.x, oz = f.z - cam.z;
      // The bottom slams down from high up when it appears
      float bottom = (1.0F - ease(Math.min(1.0F, t / 0.3F))) * 50.0F;
      float shimmer = 0.9F + 0.1F * (float)Math.sin(time * 9.0F);
      // Reaches well past where they vanish, however high that is
      float top = Math.max(320.0F, beamLift(f.gone, f.gone) + 64.0F);
      matrices.push();
      matrices.translate(ox, f.y - cam.y, oz);
      matrices.multiply(Q.rotationY((float)Math.atan2(ox, oz) + (float)Math.PI));
      MatrixStack.Entry e = matrices.peek();
      // Wide warm glow, then the white-hot core
      beamQuad(vc, e, 1.4F * p, bottom, top, 0xFF000000 | CosmeticTextures.shadeRgb(0xFFD878, 0.55F * p * shimmer));
      beamQuad(vc, e, 0.45F * p, bottom, top, 0xFF000000 | CosmeticTextures.shadeRgb(0xFFFFFF, 0.9F * p * shimmer));
      matrices.pop();
   }

   private static void beamQuad(VertexConsumer vc, MatrixStack.Entry e, float hw, float y0, float y1, int col) {
      vc.vertex(e, -hw, y0, 0).color(col).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, hw, y0, 0).color(col).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, hw, y1, 0).color(col).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, -hw, y1, 0).color(col).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
   }

   // ---- for the GUI preview ----

   public static float duration(int kind) {
      return DURATION[Math.max(0, Math.min(DURATION.length - 1, kind))];
   }

   public static float portalSinkAt(float t) {
      return portalSink(t);
   }

   public static float portalSizeAt(float t) {
      return portalSize(t);
   }

   public static float holeSizeAt(float t) {
      return holeSize(t);
   }

   public static float riftOpenAt(float t) {
      return riftOpen(t);
   }

   public static float graveRiseAt(float t) {
      return graveRise(t);
   }

   public static Identifier riftTexture() {
      return riftTex();
   }

   /** Body cubes for a player (x, y, z, sx, sy, sz, rgb, seed per cube) and their skin, for the GUI preview. */
   @SuppressWarnings({"unchecked", "rawtypes"})
   public static float[][] previewVoxels(PlayerEntity p) {
      try {
         EntityRenderer r = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(p);
         EntityRenderState st = r.createRenderState();
         r.updateRenderState(p, st, 1.0F);
         Voxel[] vs = buildVoxels(st);
         float[][] out = new float[vs.length][];
         for (int i = 0; i < vs.length; i++) {
            Voxel v = vs[i];
            out[i] = new float[]{v.x(), v.y(), v.z(), v.sx(), v.sy(), v.sz(), Float.intBitsToFloat(v.rgb()), v.seed()};
         }
         return out;
      } catch (Throwable t) {
         return new float[0][];
      }
   }

   private static void renderBody(WorldRenderContext ctx, MinecraftClient mc, ClientWorld world, MatrixStack matrices, Vec3d cam, Fx f, float t) {
      if (t >= bodyUntil(f)) return;
      f.state.light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      matrices.push();
      double ox = f.x - cam.x, oy = f.y - cam.y, oz = f.z - cam.z;
      float spin = 0.0F;
      if (f.kind == PORTAL) {
         float sink = portalSink(t);
         oy -= sink;
         spin = Math.max(0.0F, sink) * 25.0F;
      } else if (f.kind == ICE && t > 0.5F) {
         // Cracking: a short shiver before it bursts
         ox += Math.sin(t * 90.0) * 0.02;
         oz += Math.cos(t * 77.0) * 0.02;
      }
      matrices.translate(ox, oy, oz);
      if (f.kind == SWORDS) {
         // Leans forward as the blades go in
         float lean = ease(MathHelper.clamp((t - 0.3F) / 0.8F, 0.0F, 1.0F)) * 14.0F;
         double yr = Math.toRadians(f.yaw);
         matrices.multiply(new Quaternionf().rotationAxis((float)Math.toRadians(lean), (float)Math.cos(yr), 0.0F, (float)Math.sin(yr)));
      }
      if (spin != 0.0F) matrices.multiply(Q.rotationY((float)Math.toRadians(-spin)));
      if (f.kind >= KillFxExtra.FIRST) {
         // Firework launch, TNT swell
         float[] b = KillFxExtra.body(f.kind, t);
         matrices.translate(0.0, b[0], 0.0);
         if (b[1] != 0.0F) matrices.multiply(Q.rotationY((float)Math.toRadians(-b[1])));
         if (b[2] != 1.0F) matrices.scale(b[2], b[2], b[2]);
      }
      if (f.kind == BEAM) {
         // Lifted up the beam, slowly turning
         matrices.translate(0.0, beamLift(t, f.gone), 0.0);
         matrices.multiply(Q.rotationY((float)Math.toRadians(-Math.max(0.0F, t - 0.45F) * 110.0F)));
      }
      if (f.kind == RIFT) {
         // Squeezed into the crack: thin and stretched toward the rift line through their middle
         float k = ease(MathHelper.clamp((t - 0.2F) / 0.55F, 0.0F, 1.0F));
         matrices.scale(1.0F - 0.96F * k, 1.0F + 0.25F * k, 1.0F - 0.96F * k);
      }
      if (f.state instanceof LivingEntityRenderState ls) {
         // Echo Ghost, Shockwave and Gravestone: the body falls over like a normal death first
         ls.deathTime = f.kind == GHOST || f.kind == WAVE || f.kind == GRAVE ? Math.min(19.9F, t * 22.0F) : 0.0F;
      }
      try {
         mc.getEntityRenderDispatcher().render(f.state, ctx.worldState().cameraRenderState, 0.0, 0.0, 0.0, matrices, ctx.commandQueue());
      } catch (Throwable ignored) {
         f.state = null;
      }
      matrices.pop();
   }

   // ---- skin cubes ----

   private static void renderVoxels(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      // The ghost leaves the body while it's still falling over
      float t0 = f.kind == GHOST ? 0.1F : bodyUntil(f);
      if (f.voxels == null || f.voxels.length == 0 || t < t0) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      for (Voxel v : f.voxels) {
         float px = v.x(), py = v.y(), pz = v.z();
         float scale = 1.0F, alpha = 1.0F, rot = 0.0F;
         int rgb = v.rgb();
         int cubeLight = light;
         double dx = 0, dy = 0, dz = 0;
         switch (f.kind) {
            case DUST -> {
               // Head first: the top lets go, then the rest follows, carried off by the wind
               float release = t0 + (1.0F - py / 2.0F) * 0.8F + v.seed() * 0.18F;
               float d = t - release;
               if (d > 0.0F) {
                  float drift = d * 1.3F + d * d * 1.6F;
                  float turb = (float)Math.sin(d * 6.0F + v.seed() * 20.0F) * 0.15F * d;
                  dx = f.windX * drift + turb;
                  dz = f.windZ * drift - turb;
                  dy = d * 0.45F + (float)Math.sin(d * 4.0F + v.seed() * 9.0F) * 0.08F;
                  scale = Math.max(0.0F, 1.0F - d / 1.3F);
                  alpha = scale;
                  rot = d * (2.0F + v.seed() * 5.0F);
                  rgb = CosmeticTextures.mixRgb(rgb, 0x3A3028, Math.min(1.0F, d * 1.2F));
               }
            }
            case ICE, SWORDS -> {
               // Burst outward, fall and bounce
               float start = f.kind == ICE ? t0 : 2.5F;
               float d = t - start;
               if (d < 0.0F) continue;
               float ang = v.seed() * 6.2832F;
               float out = f.kind == ICE ? 2.2F : 1.6F;
               double hx = wx(f, px, pz), hz = wz(f, px, pz);
               double hl = Math.max(0.05, Math.sqrt(hx * hx + hz * hz));
               dx = (hx / hl * 0.7 + Math.cos(ang) * 0.3) * out * d;
               dz = (hz / hl * 0.7 + Math.sin(ang) * 0.3) * out * d;
               float vy = 2.0F + v.seed() * 2.0F;
               float yy = py + vy * d - 9.0F * d * d;
               if (yy < 0.03F) yy = 0.03F + Math.abs((float)Math.sin(d * 9.0F)) * 0.05F * Math.max(0.0F, 1.0F - d);
               dy = yy - py;
               rot = d * (4.0F + v.seed() * 6.0F);
               alpha = MathHelper.clamp(1.0F - (d - 0.9F) / 0.8F, 0.0F, 1.0F);
               if (f.kind == ICE) rgb = CosmeticTextures.mixRgb(rgb, 0xBFE6FF, 0.55F);
               else rgb = CosmeticTextures.mixRgb(rgb, 0x8A1010, 0.35F);
            }
            case HOLE -> {
               // Spiral into the hole, faster and smaller as they get close
               float d = MathHelper.clamp((t - t0 - v.seed() * 0.35F) / 1.4F, 0.0F, 1.0F);
               if (d <= 0.0F) break;
               float cy = 1.1F;
               float lx = px, ly = py - cy, lz = pz;
               float r = (float)Math.sqrt(lx * lx + lz * lz);
               float a0 = (float)Math.atan2(lz, lx);
               float k = 1.0F - (float)Math.pow(d, 1.6);
               float a = a0 + d * d * 12.0F;
               float nlx = (float)Math.cos(a) * r * k, nlz = (float)Math.sin(a) * r * k;
               dx = wx(f, nlx, nlz) - wx(f, px, pz);
               dz = wz(f, nlx, nlz) - wz(f, px, pz);
               dy = ly * k + cy - py;
               scale = k;
               alpha = Math.min(1.0F, k * 1.5F);
               rot = d * 8.0F;
               rgb = CosmeticTextures.mixRgb(rgb, 0x6A2CC8, d * 0.8F);
            }
            case GHOST -> {
               // A see-through cyan copy rises out of the body, swaying, and dissolves from the top down
               float d = t - t0;
               float rise = ease(MathHelper.clamp(d / 2.2F, 0.0F, 1.0F)) * 2.3F;
               float sway = (float)Math.sin(t * 2.2F + py * 3.0F) * 0.06F;
               float gone = t - (0.95F + (1.0F - py / 2.0F) * 0.8F + v.seed() * 0.25F);
               dx = wx(f, sway, 0);
               dz = wz(f, sway, 0);
               dy = rise + Math.max(0.0F, gone) * 0.6F;
               alpha = 0.5F * Math.min(1.0F, d / 0.3F) * MathHelper.clamp(1.0F - gone / 0.45F, 0.0F, 1.0F);
               scale = gone > 0.0F ? Math.max(0.0F, 1.0F - gone / 0.5F) : 1.0F;
               rgb = CosmeticTextures.mixRgb(rgb, 0x5FF0FF, 0.75F);
            }
            default -> {
               if (f.kind < KillFxExtra.FIRST) continue;
               float[] m = KillFxExtra.cube(f.kind, px, py, pz, v.seed(), t);
               if (m == null) continue;
               dx = wx(f, m[0], m[2]) - wx(f, px, pz);
               dz = wz(f, m[0], m[2]) - wz(f, px, pz);
               dy = m[1] - py;
               scale = m[3];
               alpha = m[4];
               rot = m[5];
               if (m[7] > 0.0F) rgb = CosmeticTextures.mixRgb(rgb, Float.floatToRawIntBits(m[6]), m[7]);
               cubeLight = m[8] > 0.0F ? GlowShapes.FULL_BRIGHT : light;
            }
         }
         if (scale <= 0.02F || alpha <= 0.02F) continue;
         double bx = f.x + wx(f, px, pz) + dx - cam.x, by = f.y + py + dy - cam.y, bz = f.z + wz(f, px, pz) + dz - cam.z;
         matrices.push();
         matrices.translate(bx, by, bz);
         matrices.multiply(Q.rotationY((float)Math.toRadians(-f.yaw)));
         if (rot != 0.0F) matrices.multiply(Q.rotationXYZ(rot, rot * 0.7F, rot * 0.4F));
         cube(vc, matrices.peek(), v.sx() * scale / 2, v.sy() * scale / 2, v.sz() * scale / 2, (int)(alpha * 255) << 24 | rgb, cubeLight);
         matrices.pop();
      }
   }

   /** Solid colored box centered on the origin. */
   private static void cube(VertexConsumer vc, MatrixStack.Entry e, float hx, float hy, float hz, int argb, int light) {
      float[][] f = {
         {hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, hx, -hy, hz, 1, 0, 0}, {-hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -hx, -hy, -hz, -1, 0, 0},
         {-hx, hy, -hz, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, 0, 1, 0}, {-hx, -hy, hz, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, 0, -1, 0},
         {-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0, 0, 1}, {hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0, 0, -1}
      };
      for (float[] q : f) {
         for (int k = 0; k < 4; k++) {
            vc.vertex(e, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).color(argb).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, q[12], q[13], q[14]);
         }
      }
   }

   // ---- portal ----

   private static float portalSize(float t) {
      if (t < 0.35F) return easeOutBack(t / 0.35F);
      if (t > 2.2F) return 1.0F - ease((t - 2.2F) / 0.45F);
      return 1.0F + 0.03F * (float)Math.sin(t * 6.0F);
   }

   /** How far the tentacles have pulled the victim under (negative: jerked up when grabbed). */
   private static float portalSink(float t) {
      if (t < 0.88F) return 0.0F;
      if (t < 1.02F) return -0.12F * (float)Math.sin((t - 0.88F) / 0.14F * Math.PI);
      float s = MathHelper.clamp((t - 1.02F) / 0.95F, 0.0F, 1.0F);
      return 2.7F * s * s;
   }

   private static float[] bez(float[] a, float[] b, float[] c, float[] d, float u) {
      float v = 1.0F - u;
      float k0 = v * v * v, k1 = 3 * v * v * u, k2 = 3 * v * u * u, k3 = u * u * u;
      return new float[]{a[0] * k0 + b[0] * k1 + c[0] * k2 + d[0] * k3, a[1] * k0 + b[1] * k1 + c[1] * k2 + d[1] * k3, a[2] * k0 + b[2] * k1 + c[2] * k2 + d[2] * k3};
   }

   private static float[] lerp3(float[] a, float[] b, float k) {
      return new float[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
   }

   /**
    * Tentacle k's centre line (victim-relative, world axes): rises out of the void's rim reaching up, then curls in
    * to grip the body at its own height, and follows the body down as it's pulled under. Null while not out.
    */
   private static float[][] tentacle(Fx f, int k, float t, float time) {
      float out = ease(MathHelper.clamp((t - 0.2F) / 0.6F, 0.0F, 1.0F)) * (1.0F - ease(MathHelper.clamp((t - 2.05F) / 0.35F, 0.0F, 1.0F)));
      if (out <= 0.02F) return null;
      double th = Math.toRadians(-f.yaw) + Math.PI / 4 + k * Math.PI / 2;
      float ox = (float)Math.cos(th), oz = (float)Math.sin(th);
      float sway = (float)Math.sin(time * 3.0F + k * 1.7F) * 0.12F;
      float grab = ease(MathHelper.clamp((t - 0.62F) / 0.3F, 0.0F, 1.0F));
      float sink = portalSink(t);
      float gy = 0.72F + 0.2F * k - sink;
      float[] base = {ox * 0.92F, 0.02F, oz * 0.92F};
      float[] p1 = {ox * 1.35F - oz * sway, 1.1F, oz * 1.35F + ox * sway};
      // Reaching: tip high above the rim; gripping: tip wraps the body sideways at chest height
      float[] reachTip = {ox * 0.9F + oz * sway * 2, 2.1F + sway, oz * 0.9F - ox * sway * 2};
      float[] grabTip = {ox * 0.18F - oz * 0.3F, gy, oz * 0.18F + ox * 0.3F};
      float[] reachP2 = {ox * 1.15F, 1.9F, oz * 1.15F};
      float[] grabP2 = {ox * 0.75F, gy + 0.45F, oz * 0.75F};
      float[] p2 = lerp3(reachP2, grabP2, grab), tip = lerp3(reachTip, grabTip, grab);
      int n = 18;
      int shown = Math.max(2, Math.round(n * out));
      float[][] pts = new float[shown + 1][];
      for (int i = 0; i <= shown; i++) pts[i] = bez(base, p1, p2, tip, i / (float)n);
      return pts;
   }

   private static void renderTentacles(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t, float time) {
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 1.0, f.z));
      for (int k = 0; k < 4; k++) {
         float[][] pts = tentacle(f, k, t, time);
         if (pts == null) continue;
         for (int i = 0; i + 1 < pts.length; i++) {
            float[] a = pts[i], b = pts[i + 1];
            float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
            float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1.0E-4F) continue;
            float u = i / 18.0F;
            float w = 0.17F - 0.09F * u;
            // Purple segments with orange bands, like ringed tentacles
            int rgb = i % 4 == 3 ? 0xE0883A : (i % 2 == 0 ? 0x4A2C82 : 0x5E38A0);
            matrices.push();
            matrices.translate(f.x + (a[0] + b[0]) / 2 - cam.x, f.y + (a[1] + b[1]) / 2 - cam.y, f.z + (a[2] + b[2]) / 2 - cam.z);
            matrices.multiply(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, dx / len, dy / len, dz / len));
            cube(vc, matrices.peek(), w / 2, len / 2 + 0.012F, w / 2, 0xFF000000 | rgb, light);
            matrices.pop();
         }
         // Pink crystal claw at the tip: three shards fanning out along the tentacle
         float[] tip = pts[pts.length - 1], prev = pts[pts.length - 2];
         float dx = tip[0] - prev[0], dy = tip[1] - prev[1], dz = tip[2] - prev[2];
         float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (len < 1.0E-4F) continue;
         for (int c = -1; c <= 1; c++) {
            matrices.push();
            matrices.translate(f.x + tip[0] - cam.x, f.y + tip[1] - cam.y, f.z + tip[2] - cam.z);
            matrices.multiply(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, dx / len, dy / len, dz / len));
            matrices.multiply(Q.rotationZ(c * 0.45F));
            matrices.translate(0.0F, 0.11F, 0.0F);
            matrices.multiply(Q.rotationY(0.785F));
            cube(vc, matrices.peek(), 0.035F, 0.12F, 0.035F, 0xE6000000 | 0xF07AE6, GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      }
   }

   private static void renderPortal(VertexConsumer vc, MatrixStack matrices, Vec3d cam, Fx f, float t, float time) {
      float s = portalSize(t) * 1.15F;
      if (s <= 0.01F) return;
      matrices.push();
      matrices.translate(f.x - cam.x, f.y - cam.y + 0.03, f.z - cam.z);
      matrices.multiply(Q.rotationY(time * 0.8F));
      flat(vc, matrices.peek(), s, 0xFFFFFFFF, GlowShapes.FULL_BRIGHT);
      matrices.pop();
   }

   private static void flat(VertexConsumer vc, MatrixStack.Entry e, float h, int argb, int light) {
      float[][] c = {{-h, -h, 0, 0}, {-h, h, 0, 1}, {h, h, 1, 1}, {h, -h, 1, 0}};
      for (int pass = 0; pass < 2; pass++) {
         for (int k = 0; k < 4; k++) {
            float[] v = c[pass == 0 ? k : 3 - k];
            vc.vertex(e, v[0], 0.0F, v[1]).color(argb).texture(v[2], v[3]).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0.0F, 1.0F, 0.0F);
         }
      }
   }

   // ---- swords ----

   /** Sword i: where it enters the back (local frame) and the direction it was driven in. */
   private static float[] swordPose(Fx f, int i) {
      Random r = new Random(f.seed + i * 7919L);
      float ex = (r.nextFloat() - 0.5F) * 0.36F, ey = 0.85F + r.nextFloat() * 0.6F, ez = -0.13F;
      float dx = (r.nextFloat() - 0.5F) * 0.5F, dy = -0.25F + r.nextFloat() * 0.45F, dz = 1.0F;
      float l = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      return new float[]{ex, ey, ez, dx / l, dy / l, dz / l};
   }

   private static void renderSwords(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      if (t > 2.55F) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 1.0, f.z));
      float lean = (float)Math.toRadians(ease(MathHelper.clamp((t - 0.3F) / 0.8F, 0.0F, 1.0F)) * 14.0F);
      for (int i = 0; i < 5; i++) {
         float hit = 0.1F + i * 0.16F;
         if (t < hit) continue;
         float[] p = swordPose(f, i);
         float fly = 1.0F - ease((t - hit) / 0.14F);
         float wobble = (float)Math.sin((t - hit) * 30.0F) * 0.04F * Math.max(0.0F, 1.0F - (t - hit) * 2.5F);
         float len = 1.15F;
         // Blade tip goes 0.35 into the body; the hilt sticks out of the back
         float back = 0.8F + fly * 1.3F;
         float tipX = p[0] + p[3] * (0.35F - fly * 1.3F), tipY = p[1] + p[4] * (0.35F - fly * 1.3F), tipZ = p[2] + p[5] * (0.35F - fly * 1.3F);
         float endX = p[0] - p[3] * back + wobble, endY = p[1] - p[4] * back, endZ = p[2] - p[5] * back;
         float[] a = leanPoint(tipX, tipY, tipZ, lean), b = leanPoint(endX, endY, endZ, lean);
         double ax = f.x + wx(f, a[0], a[2]) - cam.x, ay = f.y + a[1] - cam.y, az = f.z + wz(f, a[0], a[2]) - cam.z;
         double bx = f.x + wx(f, b[0], b[2]) - cam.x, by = f.y + b[1] - cam.y, bz = f.z + wz(f, b[0], b[2]) - cam.z;
         // Two crossed strips along the blade so it reads from any side
         float dx = (float)(bx - ax), dy = (float)(by - ay), dz = (float)(bz - az);
         float dl = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (dl < 1.0E-3F) continue;
         dx /= dl;
         dy /= dl;
         dz /= dl;
         float sx = -dz, sz = dx, sl = (float)Math.sqrt(sx * sx + sz * sz);
         if (sl < 1.0E-3F) {
            sx = 1;
            sz = 0;
            sl = 1;
         }
         sx /= sl;
         sz /= sl;
         float ux = dy * sz, uy = dz * sx - dx * sz, uz = -dy * sx;
         float w = 0.11F;
         MatrixStack.Entry e = matrices.peek();
         strip(vc, e, ax, ay, az, bx, by, bz, sx * w, 0, sz * w, light);
         strip(vc, e, ax, ay, az, bx, by, bz, ux * w, uy * w, uz * w, light);
      }
   }

   private static float[] leanPoint(float x, float y, float z, float lean) {
      float c = (float)Math.cos(lean), s = (float)Math.sin(lean);
      return new float[]{x, y * c - z * s, y * s + z * c};
   }

   private static void strip(VertexConsumer vc, MatrixStack.Entry e, double ax, double ay, double az, double bx, double by, double bz, float px, float py, float pz, int light) {
      vc.vertex(e, (float)(ax - px), (float)(ay - py), (float)(az - pz)).color(0xFFFFFFFF).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, (float)(ax + px), (float)(ay + py), (float)(az + pz)).color(0xFFFFFFFF).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, (float)(bx + px), (float)(by + py), (float)(bz + pz)).color(0xFFFFFFFF).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
      vc.vertex(e, (float)(bx - px), (float)(by - py), (float)(bz - pz)).color(0xFFFFFFFF).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 1, 0);
   }

   // ---- ice ----

   private static void renderIce(VertexConsumer vc, net.minecraft.client.texture.Sprite ice, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 1.0, f.z));
      float u0 = ice.getMinU(), u1 = ice.getMaxU(), v0 = ice.getMinV(), v1 = ice.getMaxV();
      if (t < 0.62F) {
         // The block of ice grows up around them
         float h = 2.05F * ease(t / 0.4F);
         if (h < 0.02F) return;
         matrices.push();
         matrices.translate(f.x - cam.x + (t > 0.5F ? Math.sin(t * 90.0) * 0.02 : 0), f.y - cam.y, f.z - cam.z);
         matrices.multiply(Q.rotationY((float)Math.toRadians(-f.yaw)));
         iceBox(vc, matrices.peek(), -0.45F, 0.0F, -0.45F, 0.45F, h, 0.45F, u0, u1, v0, v1, 0xDDFFFFFF, light);
         matrices.pop();
         return;
      }
      // Shards of the block flying apart
      float d = t - 0.62F;
      Random r = new Random(f.seed);
      for (int i = 0; i < 36; i++) {
         float lx = (r.nextFloat() - 0.5F) * 0.9F, ly = r.nextFloat() * 2.0F, lz = (r.nextFloat() - 0.5F) * 0.9F;
         float sz = 0.06F + r.nextFloat() * 0.12F;
         float ang = r.nextFloat() * 6.2832F, vy = 1.5F + r.nextFloat() * 2.5F, out = 1.5F + r.nextFloat() * 2.0F;
         float yy = ly + vy * d - 9.0F * d * d;
         if (yy < 0.03F) yy = 0.03F;
         float alpha = MathHelper.clamp(1.0F - (d - 0.8F) / 0.9F, 0.0F, 1.0F);
         if (alpha <= 0.02F) continue;
         double px = f.x + wx(f, lx, lz) + Math.cos(ang) * out * d - cam.x, pz = f.z + wz(f, lx, lz) + Math.sin(ang) * out * d - cam.z;
         matrices.push();
         matrices.translate(px, f.y + yy - cam.y, pz);
         float rot = d * (5.0F + i % 5);
         matrices.multiply(Q.rotationXYZ(rot, rot * 0.6F, rot * 0.3F));
         iceBox(vc, matrices.peek(), -sz, -sz * 0.6F, -sz * 0.4F, sz, sz * 0.6F, sz * 0.4F, u0, u0 + (u1 - u0) * 0.3F, v0, v0 + (v1 - v0) * 0.3F,
            (int)(alpha * 230) << 24 | 0xFFFFFF, light);
         matrices.pop();
      }
   }

   private static void iceBox(VertexConsumer vc, MatrixStack.Entry e, float x0, float y0, float z0, float x1, float y1, float z1,
                              float u0, float u1, float v0, float v1, int argb, int light) {
      float[][] q = {
         {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0}, {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0},
         {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0}, {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0},
         {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1}, {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1}
      };
      float[][] uv = {{u0, v1}, {u0, v0}, {u1, v0}, {u1, v1}};
      for (float[] f : q) {
         for (int k = 0; k < 4; k++) {
            vc.vertex(e, f[k * 3], f[k * 3 + 1], f[k * 3 + 2]).color(argb).texture(uv[k][0], uv[k][1]).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, f[12], f[13], f[14]);
         }
      }
   }

   // ---- cyan shatter ----

   /** Body pieces turn into thin cyan glass panes that drop, tumble, skid and fade. */
   private static void renderGlassShards(VertexConsumer vc, net.minecraft.client.texture.Sprite glass, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      float t0 = bodyUntil(SHATTER);
      if (t < t0 || f.voxels == null) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      float u0 = glass.getMinU(), u1 = glass.getMaxU(), v0 = glass.getMinV(), v1 = glass.getMaxV();
      float d = t - t0;
      for (Voxel v : f.voxels) {
         float s = v.seed();
         // Pieces near the top fall a touch later, so it caves in rather than dropping as one
         float dd = Math.max(0.0F, d - (v.y() / 2.0F) * 0.12F);
         double hx = wx(f, v.x(), v.z()), hz = wz(f, v.x(), v.z());
         double hl = Math.max(0.05, Math.sqrt(hx * hx + hz * hz));
         float push = 0.6F + s * 0.9F;
         float yy = v.y() + (0.5F + s) * dd - 9.8F * dd * dd;
         boolean landed = yy < 0.02F;
         if (landed) yy = 0.02F + s * 0.01F;
         float slide = landed ? Math.min(dd, 0.45F) : dd;
         double px = f.x + hx + hx / hl * push * slide - cam.x, pz = f.z + hz + hz / hl * push * slide - cam.z;
         float alpha = MathHelper.clamp(1.0F - (d - 1.2F) / 0.9F, 0.0F, 1.0F);
         if (alpha <= 0.02F) continue;
         matrices.push();
         matrices.translate(px, f.y + yy - cam.y, pz);
         matrices.multiply(Q.rotationY((float)Math.toRadians(-f.yaw)));
         // Tumble while falling, lie flat once down
         float rot = landed ? 1.5708F : dd * (5.0F + s * 7.0F);
         matrices.multiply(Q.rotationXYZ(rot, rot * 0.4F * (s - 0.5F), 0.0F));
         int col = (int)(alpha * 215) << 24 | CosmeticTextures.mixRgb(v.rgb(), 0x6FF4FF, 0.55F);
         float hw = v.sx() * 0.6F, hh = v.sy() * 0.6F;
         float cu = u0 + (u1 - u0) * s * 0.6F, cv = v0 + (v1 - v0) * ((s * 7.0F) % 1.0F) * 0.6F;
         iceBox(vc, matrices.peek(), -hw, -hh, -0.008F, hw, hh, 0.008F, cu, cu + (u1 - u0) * 0.4F, cv, cv + (v1 - v0) * 0.4F, col, light);
         matrices.pop();
      }
   }

   // ---- rift tear ----

   /** A jagged vertical crack: black inside, cyan glowing edges. 64 x 256, drawn facing the camera. */
   private static Identifier riftTex() {
      if (riftTex == null) {
         int w = 64, h = 256;
         NativeImage img = new NativeImage(w, h, true);
         for (int y = 0; y < h; y++) {
            float v = (y + 0.5F) / h;
            // Jagged centre line, widest in the middle
            float cx = 0.5F + 0.08F * (float)Math.sin(v * 23.0F) + 0.05F * (float)Math.sin(v * 57.0F + 1.3F) + ((y / 9) % 2 == 0 ? 0.03F : -0.03F);
            float half = 0.2F * (float)Math.pow(Math.sin(Math.PI * v), 0.7) + 0.01F;
            for (int x = 0; x < w; x++) {
               float u = (x + 0.5F) / w;
               float dd = Math.abs(u - cx);
               int argb = 0;
               if (dd < half * 0.65F) {
                  argb = 0xFF020407;
               } else if (dd < half) {
                  float k = (dd - half * 0.65F) / (half * 0.35F);
                  argb = 0xFF000000 | CosmeticTextures.mixRgb(0xE8FFFF, 0x2CE0FF, k);
               } else if (dd < half + 0.18F) {
                  float g = 1.0F - (dd - half) / 0.18F;
                  argb = (int)(g * g * 200) << 24 | 0x3CE8FF;
               }
               img.setColorArgb(x, y, argb);
            }
         }
         riftTex = Identifier.of("voidcyan", "killfx/rift");
         MinecraftClient.getInstance().getTextureManager().registerTexture(riftTex, new Smooth(img));
      }
      return riftTex;
   }

   /** How wide the rift is open (0..1): tears open, holds while it swallows them, then seals. */
   private static float riftOpen(float t) {
      if (t < 0.2F) return easeOutBack(t / 0.2F);
      if (t > 0.85F) return 1.0F - ease((t - 0.85F) / 0.25F);
      return 1.0F + 0.04F * (float)Math.sin(t * 40.0F);
   }

   private static void renderRift(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, Vec3d cam, Fx f, float t) {
      float open = riftOpen(t);
      if (open <= 0.01F) return;
      double ox = f.x - cam.x, oz = f.z - cam.z;
      matrices.push();
      matrices.translate(ox, f.y + 1.15 - cam.y, oz);
      // Turns around the vertical axis to face you, so it always reads as a slit in the air
      matrices.multiply(Q.rotationY((float)Math.atan2(ox, oz) + (float)Math.PI));
      float hw = 0.55F * open, hh = 1.35F;
      int c = 0xFFFFFFFF;
      MatrixStack.Entry e = matrices.peek();
      vc.vertex(e, -hw, -hh, 0).color(c).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, hw, -hh, 0).color(c).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, hw, hh, 0).color(c).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      vc.vertex(e, -hw, hh, 0).color(c).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(GlowShapes.FULL_BRIGHT).normal(e, 0, 0, 1);
      matrices.pop();
   }

   // ---- chicken swap ----

   /** Where the chicken is at time t (victim-relative) and which way it runs: off, away from you, zig-zagging. */
   private static float[] chickenPath(Fx f, float t) {
      float run = Math.max(0.0F, t - 0.3F);
      float fx = -f.windZ * 0.5F + f.windX * 0.87F, fz = f.windX * 0.5F + f.windZ * 0.87F;
      float px = -fz, pz = fx;
      float dist = 3.6F * run;
      float zig = (float)Math.sin(run * 6.0F) * 0.45F * Math.min(1.0F, run * 2.0F);
      float x = fx * dist + px * zig, z = fz * dist + pz * zig;
      float vx = fx * 3.6F + px * (float)Math.cos(run * 6.0F) * 2.7F, vz = fz * 3.6F + pz * (float)Math.cos(run * 6.0F) * 2.7F;
      float yaw = (float)Math.toDegrees(Math.atan2(-vx, vz));
      return new float[]{x, z, yaw};
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void renderChicken(WorldRenderContext ctx, MinecraftClient mc, ClientWorld world, MatrixStack matrices, Vec3d cam, Fx f, float t) {
      if (t < 0.15F) return;
      try {
         if (f.chicken == null) f.chicken = new net.minecraft.entity.passive.ChickenEntity(net.minecraft.entity.EntityType.CHICKEN, world);
         float[] p = chickenPath(f, t);
         double wxp = f.x + p[0], wzp = f.z + p[1];
         // Follow the ground (small steps only; a wall just gets run into)
         int top = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(wxp), MathHelper.floor(wzp));
         double gy = Math.abs(top - f.y) <= 2.0 ? top : f.y;
         double hop = Math.abs(Math.sin(t * 14.0)) * 0.08;
         f.chicken.setPosition(wxp, gy, wzp);
         EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(f.chicken);
         EntityRenderState st = r.createRenderState();
         r.updateRenderState(f.chicken, st, 1.0F);
         st.light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(wxp, gy + 0.5, wzp));
         st.displayName = null;
         st.shadowPieces.clear();
         if (st instanceof LivingEntityRenderState ls) {
            ls.bodyYaw = p[2];
            ls.relativeHeadYaw = 0.0F;
            ls.limbSwingAnimationProgress = t * 16.0F;
            ls.limbSwingAmplitude = t > 0.3F ? 1.0F : 0.0F;
            ls.deathTime = 0.0F;
         }
         float pop = easeOutBack((t - 0.15F) / 0.25F) * Math.min(1.0F, (DURATION[CHICKEN] - t) / 0.35F);
         if (pop <= 0.01F) return;
         matrices.push();
         matrices.translate(wxp - cam.x, gy + hop - cam.y, wzp - cam.z);
         matrices.scale(pop, pop, pop);
         mc.getEntityRenderDispatcher().render(st, ctx.worldState().cameraRenderState, 0.0, 0.0, 0.0, matrices, ctx.commandQueue());
         matrices.pop();
      } catch (Throwable ignored) {
         f.kind = DUST;
      }
   }

   // ---- gravestone ----

   /** Rises out of the ground, stays, then sinks back. */
   private static float graveRise(float t) {
      if (t < 0.45F) return -1.0F;
      if (t < 0.95F) return -1.0F + ease((t - 0.45F) / 0.5F);
      if (t > 4.4F) return -ease((t - 4.4F) / 0.6F);
      return 0.0F;
   }

   private static void renderGrave(VertexConsumer vc, net.minecraft.client.texture.Sprite stone, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      float rise = graveRise(t);
      if (rise <= -0.99F) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      float u0 = stone.getMinU(), u1 = stone.getMaxU(), v0 = stone.getMinV(), v1 = stone.getMaxV();
      matrices.push();
      matrices.translate(f.x - cam.x, f.y + rise - cam.y, f.z - cam.z);
      matrices.multiply(Q.rotationY((float)Math.toRadians(-f.faceYaw)));
      MatrixStack.Entry e = matrices.peek();
      int c = 0xFFFFFFFF, dark = 0xFFB8B8B8;
      iceBox(vc, e, -0.34F, 0.0F, -0.24F, 0.34F, 0.12F, 0.24F, u0, u1, v0, v1, dark, light);
      iceBox(vc, e, -0.25F, 0.12F, -0.08F, 0.25F, 0.8F, 0.08F, u0, u1, v0, v1, c, light);
      iceBox(vc, e, -0.19F, 0.8F, -0.08F, 0.19F, 0.88F, 0.08F, u0, u1, v0, v0 + (v1 - v0) * 0.2F, c, light);
      iceBox(vc, e, -0.11F, 0.88F, -0.08F, 0.11F, 0.93F, 0.08F, u0, u1, v0, v0 + (v1 - v0) * 0.1F, c, light);
      // A cross carved into the front
      iceBox(vc, e, -0.025F, 0.62F, 0.08F, 0.025F, 0.78F, 0.095F, u0, u0 + (u1 - u0) * 0.2F, v0, v1, dark, light);
      iceBox(vc, e, -0.07F, 0.7F, 0.08F, 0.07F, 0.735F, 0.095F, u0, u1, v0, v0 + (v1 - v0) * 0.2F, dark, light);
      matrices.pop();
   }

   /** Their face (from their skin, hat layer on top) on the front of the stone. */
   private static void renderGraveFace(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      float rise = graveRise(t);
      if (rise <= -0.99F) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      matrices.push();
      matrices.translate(f.x - cam.x, f.y + rise - cam.y, f.z - cam.z);
      matrices.multiply(Q.rotationY((float)Math.toRadians(-f.faceYaw)));
      MatrixStack.Entry e = matrices.peek();
      float[][] layers = {{8, 8, 0.0815F}, {40, 8, 0.083F}};
      for (float[] l : layers) {
         float uu0 = l[0] / 64.0F, uu1 = (l[0] + 8) / 64.0F, vv0 = l[1] / 64.0F, vv1 = (l[1] + 8) / 64.0F;
         float z = l[2];
         vc.vertex(e, -0.13F, 0.32F, z).color(0xFFFFFFFF).texture(uu0, vv1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
         vc.vertex(e, 0.13F, 0.32F, z).color(0xFFFFFFFF).texture(uu1, vv1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
         vc.vertex(e, 0.13F, 0.58F, z).color(0xFFFFFFFF).texture(uu1, vv0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
         vc.vertex(e, -0.13F, 0.58F, z).color(0xFFFFFFFF).texture(uu0, vv0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
      }
      matrices.pop();
   }

   /** Their name floating over the stone: an invisible armor stand's name tag, so it looks like any name tag. */
   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void renderGraveTag(WorldRenderContext ctx, MinecraftClient mc, ClientWorld world, MatrixStack matrices, Vec3d cam, Fx f, float t) {
      if (t < 0.9F || t > 4.45F) return;
      try {
         if (f.tag == null) {
            var stand = new net.minecraft.entity.decoration.ArmorStandEntity(world, f.x, f.y, f.z);
            stand.setInvisible(true);
            stand.setCustomName(net.minecraft.text.Text.literal("☠ ").formatted(net.minecraft.util.Formatting.GRAY)
               .append(net.minecraft.text.Text.literal(f.name).formatted(net.minecraft.util.Formatting.WHITE)));
            stand.setCustomNameVisible(true);
            f.tag = stand;
         }
         f.tag.setPosition(f.x, f.y - 0.85, f.z);
         EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(f.tag);
         EntityRenderState st = r.createRenderState();
         r.updateRenderState(f.tag, st, 1.0F);
         st.light = GlowShapes.FULL_BRIGHT;
         st.shadowPieces.clear();
         mc.getEntityRenderDispatcher().render(st, ctx.worldState().cameraRenderState, f.x - cam.x, f.y - 0.85 - cam.y, f.z - cam.z, matrices, ctx.commandQueue());
      } catch (Throwable ignored) {
      }
   }

   // ---- dust kicked up (shockwave), smoke puff (chicken, gravestone) ----

   private static void renderDebris(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      Random r = new Random(f.seed ^ 0x2545F491L);
      float start = f.kind == WAVE ? 0.5F : f.kind == CHICKEN ? 0.15F : 0.45F;
      float d = t - start;
      if (d < 0.0F || d > 1.2F) return;
      int n = f.kind == WAVE ? 40 : 18;
      for (int i = 0; i < n; i++) {
         float a = r.nextFloat() * 6.2832F, sp = 1.5F + r.nextFloat() * 2.5F, up = 1.0F + r.nextFloat() * 2.0F, size = 0.04F + r.nextFloat() * 0.06F;
         float rad, yy;
         int rgb;
         if (f.kind == WAVE) {
            // Dirt flicked up along the ring
            rad = 0.4F + sp * d * 1.4F;
            yy = Math.max(0.02F, up * d - 7.0F * d * d);
            rgb = r.nextBoolean() ? 0x6A5A48 : 0x8A7A68;
         } else {
            // A puff of smoke where they stood
            rad = 0.2F + r.nextFloat() * 0.3F + d * 0.6F;
            yy = 0.2F + r.nextFloat() * 1.4F + d * 0.5F;
            rgb = 0xE8E8E8;
            size *= 2.2F * (1.0F - d * 0.5F);
         }
         float alpha = MathHelper.clamp(1.0F - d / (f.kind == WAVE ? 1.1F : 0.7F), 0.0F, 1.0F);
         if (alpha <= 0.02F) continue;
         matrices.push();
         matrices.translate(f.x + Math.cos(a) * rad - cam.x, f.y + yy - cam.y, f.z + Math.sin(a) * rad - cam.z);
         matrices.multiply(Q.rotationXYZ(d * 4.0F + i, d * 3.0F, 0.0F));
         cube(vc, matrices.peek(), size, size, size, (int)(alpha * 220) << 24 | rgb, light);
         matrices.pop();
      }
   }

   // ---- newer effects (KillFxExtra) ----

   private static void soundsExtra(ClientWorld world, Fx f, float t) {
      switch (f.kind) {
         case KillFxExtra.FIREWORK -> {
            sound(world, f, 0, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0F, 1.0F);
            if (t > 0.75F) sound(world, f, 1, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 1.0F);
            if (t > 1.15F) sound(world, f, 2, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.9F, 1.0F);
         }
         case KillFxExtra.LIGHTNING -> {
            if (t > 0.1F) sound(world, f, 0, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7F, 1.1F);
            if (t > 0.15F) sound(world, f, 1, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35F, 1.3F);
            if (t > 0.95F) sound(world, f, 2, SoundEvents.BLOCK_SAND_BREAK, 1.0F, 0.7F);
         }
         case KillFxExtra.MATRIX -> {
            if (t > 0.3F) sound(world, f, 0, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.7F, 2.0F);
            if (t > 0.6F) sound(world, f, 1, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0F, 0.6F);
         }
         case KillFxExtra.TORNADO -> {
            if (t > 0.3F) sound(world, f, 0, SoundEvents.ITEM_ELYTRA_FLYING, 0.5F, 1.4F);
         }
         case KillFxExtra.MELT -> {
            if (t > 0.2F) sound(world, f, 0, SoundEvents.BLOCK_LAVA_EXTINGUISH, 0.7F, 0.8F);
            if (t > 0.8F) sound(world, f, 1, SoundEvents.BLOCK_LAVA_POP, 1.0F, 1.0F);
            if (t > 1.5F) sound(world, f, 2, SoundEvents.BLOCK_LAVA_POP, 1.0F, 0.8F);
         }
         case KillFxExtra.CONFETTI -> {
            if (t > 0.15F) sound(world, f, 0, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.9F, 1.5F);
            if (t > 0.4F) sound(world, f, 1, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.8F, 1.4F);
         }
         case KillFxExtra.EXPLOSION -> {
            sound(world, f, 0, SoundEvents.ENTITY_TNT_PRIMED, 1.0F, 1.6F);
            if (t > 0.4F) sound(world, f, 1, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.8F, 1.1F);
         }
         case KillFxExtra.GLITCH -> {
            if (t > 0.1F) sound(world, f, 0, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.7F, 2.0F);
            if (t > 0.9F) sound(world, f, 1, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 0.8F, 2.0F);
         }
         case KillFxExtra.INFERNO -> {
            sound(world, f, 0, SoundEvents.ITEM_FIRECHARGE_USE, 0.9F, 0.9F);
            if (t > 0.5F) sound(world, f, 1, SoundEvents.BLOCK_FIRE_AMBIENT, 1.0F, 1.0F);
            if (t > 2.2F) sound(world, f, 2, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.6F, 1.0F);
         }
         default -> {
            if (t > 0.25F) sound(world, f, 0, SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE, 0.8F, 1.2F);
            for (int i = 0; i < 4; i++) if (t > 0.9F + i * 0.45F) sound(world, f, 1 + i, SoundEvents.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 0.9F, 1.0F + i * 0.15F);
         }
      }
   }

   /** Smoke, dust and ash: see-through gray cubes (they can't be drawn in the additive glow). */
   private static void renderSmoke(VertexConsumer vc, MatrixStack matrices, ClientWorld world, Vec3d cam, Fx f, float t) {
      float start, end;
      int n, rgb;
      switch (f.kind) {
         case KillFxExtra.EXPLOSION -> {
            start = 0.4F;
            end = 2.2F;
            n = 26;
            rgb = 0x4A4A4E;
         }
         case KillFxExtra.TORNADO -> {
            start = 0.2F;
            end = 2.7F;
            n = 30;
            rgb = 0xA89C88;
         }
         case KillFxExtra.LIGHTNING -> {
            start = 0.4F;
            end = 1.6F;
            n = 14;
            rgb = 0x3A3A3A;
         }
         case KillFxExtra.INFERNO -> {
            start = 0.5F;
            end = 2.7F;
            n = 18;
            rgb = 0x2A2622;
         }
         default -> {
            return;
         }
      }
      if (t < start || t > end) return;
      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(f.x, f.y + 0.5, f.z));
      Random r = new Random(f.seed ^ 0x6C8E9CF5L);
      for (int i = 0; i < n; i++) {
         float born = start + r.nextFloat() * (end - start) * 0.5F, life = 0.8F + r.nextFloat() * 0.8F;
         float d = t - born;
         float a = r.nextFloat() * MathHelper.TAU, sp = r.nextFloat(), size = 0.12F + r.nextFloat() * 0.12F;
         if (d < 0.0F || d > life) continue;
         double x, y, z;
         if (f.kind == KillFxExtra.TORNADO) {
            // Dust swirling up the funnel
            float ang = a + d * 7.0F, rad = 0.3F + d * 0.9F;
            x = Math.cos(ang) * rad;
            z = Math.sin(ang) * rad;
            y = d * 2.0F;
         } else if (f.kind == KillFxExtra.EXPLOSION) {
            // Billowing out from the blast
            float rad = (1.0F - (float)Math.exp(-2.5F * d)) * (1.2F + sp * 1.6F);
            x = Math.cos(a) * rad;
            z = Math.sin(a) * rad;
            y = 0.6F + sp * 1.2F + d * 0.6F;
            size *= 1.6F + d;
         } else {
            // Rising straight up
            x = Math.cos(a) * sp * 0.4F;
            z = Math.sin(a) * sp * 0.4F;
            y = 0.4F + sp * 1.4F + d * 1.1F;
            size *= 1.0F + d;
         }
         float alpha = 0.55F * MathHelper.clamp(Math.min(d / 0.15F, 1.0F - d / life), 0.0F, 1.0F);
         if (alpha <= 0.02F) continue;
         matrices.push();
         matrices.translate(f.x + x - cam.x, f.y + y - cam.y, f.z + z - cam.z);
         matrices.multiply(Q.rotationXYZ(d * 1.5F + i, d, 0.0F));
         cube(vc, matrices.peek(), size, size, size, (int)(alpha * 255) << 24 | rgb, light);
         matrices.pop();
      }
   }

   private static void renderGlowExtra(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, Vec3d cam, Fx f, float t, float time) {
      double ox = f.x - cam.x, oy = f.y - cam.y, oz = f.z - cam.z;
      Random r = new Random(f.seed ^ 0x5DEECE66DL);
      switch (f.kind) {
         case KillFxExtra.FIREWORK -> {
            float lift = KillFxExtra.body(f.kind, Math.min(t, 0.75F))[0];
            // Sparks streaming off the rocket on the way up
            if (t < 0.78F) {
               for (int i = 0; i < 10; i++) {
                  float k = i / 10.0F;
                  billboard(vc, matrices, mc, ox + (r.nextFloat() - 0.5F) * 0.2F, oy + lift - k * 0.9F * Math.min(1.0F, t * 3.0F), oz + (r.nextFloat() - 0.5F) * 0.2F,
                     0.12F * (1.0F - k), 0xFFC860, 1.0F - k);
               }
            }
            double by = oy + 1.0 + KillFxExtra.FIREWORK_LIFT;
            if (t > 0.75F && t < 1.1F) billboard(vc, matrices, mc, ox, by, oz, 3.2F * (1.0F - (t - 0.75F) / 0.35F) + 0.6F, 0xFFFFFF, 1.0F - (t - 0.75F) / 0.35F);
            // Twinkles where the sparks spread
            for (int i = 0; i < 26; i++) {
               float when = 1.1F + r.nextFloat() * 1.3F, a = r.nextFloat() * MathHelper.TAU, e = r.nextFloat() * 2.0F - 1.0F, rad = 1.5F + r.nextFloat() * 1.8F;
               float d = t - when;
               if (d < 0 || d > 0.25F) continue;
               float cr = (float)Math.sqrt(1.0F - e * e);
               billboard(vc, matrices, mc, ox + Math.cos(a) * cr * rad, by + e * rad - (when - 0.75F) * 0.8F, oz + Math.sin(a) * cr * rad, 0.14F,
                  java.awt.Color.HSBtoRGB(r.nextFloat(), 0.5F, 1.0F) & 0xFFFFFF, 1.0F - d / 0.25F);
            }
         }
         case KillFxExtra.LIGHTNING -> {
            // The bolt: a jagged chain of glow from the sky, flickering
            if (t > 0.1F && t < 0.5F && (int)(t * 30.0F) % 3 != 0) {
               double px = ox, py = oy + 40.0, pz = oz;
               for (int seg = 0; seg < 26; seg++) {
                  double nx = ox + (seg == 25 ? 0.0 : (r.nextFloat() - 0.5F) * 1.6F), ny = oy + 40.0 - (seg + 1) * (38.2 / 26.0), nz = oz + (seg == 25 ? 0.0 : (r.nextFloat() - 0.5F) * 1.6F);
                  for (int k = 0; k < 6; k++) {
                     float u = k / 6.0F;
                     double x = px + (nx - px) * u, y = py + (ny - py) * u, z = pz + (nz - pz) * u;
                     billboard(vc, matrices, mc, x, y, z, 0.45F, 0x9FC0FF, 0.8F);
                     billboard(vc, matrices, mc, x, y, z, 0.14F, 0xFFFFFF, 1.0F);
                  }
                  px = nx;
                  py = ny;
                  pz = nz;
               }
            }
            if (t > 0.1F && t < 0.4F) billboard(vc, matrices, mc, ox, oy + 1.0, oz, 2.6F, 0xD8E8FF, 1.0F - (t - 0.1F) / 0.3F);
            // Embers glowing in the scorch mark
            if (t > 0.45F && t < 1.6F) billboard(vc, matrices, mc, ox, oy + 0.08, oz, 0.9F, 0xFF6A10, 0.4F * (1.0F - (t - 0.45F) / 1.15F));
         }
         case KillFxExtra.MATRIX -> {
            // Green code raining down around them, a green glow on the ground
            for (int i = 0; i < 48; i++) {
               float a = r.nextFloat() * MathHelper.TAU, rad = 0.4F + r.nextFloat() * 0.6F, phase = r.nextFloat(), speed = 2.0F + r.nextFloat() * 1.5F;
               float y = 3.2F - ((t * speed + phase * 3.2F) % 3.2F);
               float on = MathHelper.clamp((t - 0.2F) / 0.3F, 0.0F, 1.0F) * MathHelper.clamp((2.7F - t) / 0.4F, 0.0F, 1.0F);
               billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + y, oz + Math.sin(a) * rad, 0.05F, (i % 5 == 0) ? 0xC8FFD8 : 0x2AFF6A, on);
            }
            float g = MathHelper.clamp((t - 0.3F) / 0.4F, 0.0F, 1.0F) * MathHelper.clamp((2.8F - t) / 0.5F, 0.0F, 1.0F);
            billboard(vc, matrices, mc, ox, oy + 0.05, oz, 1.1F, 0x2AFF6A, 0.4F * g);
         }
         case KillFxExtra.TORNADO -> {
            // A faint pale swirl of wind
            for (int i = 0; i < 18; i++) {
               float a = r.nextFloat() * MathHelper.TAU + t * 8.0F, h = r.nextFloat() * 2.6F;
               float rad = 0.35F + h * 0.35F;
               float on = MathHelper.clamp((t - 0.3F) / 0.3F, 0.0F, 1.0F) * MathHelper.clamp((2.7F - t) / 0.4F, 0.0F, 1.0F);
               billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + h, oz + Math.sin(a) * rad, 0.1F, 0xE8E4D8, 0.25F * on);
            }
         }
         case KillFxExtra.MELT -> {
            // The lava pool glows under them, cooling at the end; heat sparks rise from it
            float pool = MathHelper.clamp((t - 0.3F) / 0.8F, 0.0F, 1.0F) * MathHelper.clamp((2.8F - t) / 0.8F, 0.0F, 1.0F);
            billboard(vc, matrices, mc, ox, oy + 0.1, oz, 1.5F * pool + 0.2F, 0xFF6A10, 0.55F * pool);
            for (int i = 0; i < 16; i++) {
               float born = 0.5F + r.nextFloat() * 1.8F, life = 0.6F + r.nextFloat() * 0.5F, a = r.nextFloat() * MathHelper.TAU, rad = r.nextFloat() * 0.9F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + 0.1 + d * 1.2F, oz + Math.sin(a) * rad, 0.05F, 0xFFB040, 1.0F - d / life);
            }
         }
         case KillFxExtra.CONFETTI -> {
            if (t > 0.15F && t < 0.4F) billboard(vc, matrices, mc, ox, oy + 1.0, oz, 1.8F, 0xFFFFFF, 1.0F - (t - 0.15F) / 0.25F);
            for (int i = 0; i < 20; i++) {
               float when = 0.3F + r.nextFloat() * 2.2F, a = r.nextFloat() * MathHelper.TAU, rad = r.nextFloat() * 1.6F, h = 0.5F + r.nextFloat() * 2.5F;
               float d = t - when;
               if (d < 0 || d > 0.2F) continue;
               billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + h, oz + Math.sin(a) * rad, 0.1F, 0xFFFFFF, 1.0F - d / 0.2F);
            }
         }
         case KillFxExtra.EXPLOSION -> {
            // Fuse sparks while it swells, then the fireball
            if (t < 0.4F) billboard(vc, matrices, mc, ox, oy + 2.1, oz, 0.18F + 0.06F * MathHelper.sin(t * 50.0F), 0xFFD060, 1.0F);
            if (t > 0.4F && t < 0.9F) {
               float d = (t - 0.4F) / 0.5F;
               billboard(vc, matrices, mc, ox, oy + 1.0, oz, 1.0F + d * 2.6F, 0xFF8A20, 1.0F - d);
               billboard(vc, matrices, mc, ox, oy + 1.0, oz, 0.6F + d * 1.4F, 0xFFF0C0, 1.0F - d);
            }
         }
         case KillFxExtra.GLITCH -> {
            // Red and cyan flashes snapping on and off around them
            for (int i = 0; i < 14; i++) {
               float when = 0.1F + r.nextFloat() * 1.6F, h = r.nextFloat() * 2.0F, side = (r.nextFloat() - 0.5F) * 1.4F;
               float d = t - when;
               if (d < 0 || d > 0.08F) continue;
               billboard(vc, matrices, mc, ox + wx(f, side, 0.0F), oy + h, oz + wz(f, side, 0.0F), 0.25F, i % 2 == 0 ? 0xFF2A5A : 0x2AF4FF, 1.0F);
            }
         }
         case KillFxExtra.INFERNO -> {
            // Flames licking up their body from the feet, then embers drifting off
            for (int i = 0; i < 34; i++) {
               float born = r.nextFloat() * 2.3F, life = 0.5F + r.nextFloat() * 0.4F, a = r.nextFloat() * MathHelper.TAU, rad = 0.1F + r.nextFloat() * 0.35F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float k = d / life;
               billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + 0.1 + r.nextFloat() * 0.6F + k * 1.4F, oz + Math.sin(a) * rad, 0.32F * (1.0F - k * 0.7F),
                  k < 0.4F ? 0xFFC040 : 0xFF5A10, 1.0F - k);
            }
         }
         default -> {
            // Bubbles: a sparkle where each one pops
            if (f.voxels == null) return;
            for (int i = 0; i < f.voxels.length; i += 2) {
               Voxel v = f.voxels[i];
               float pop = KillFxExtra.popTime(v.seed());
               float d = t - pop;
               if (d < 0 || d > 0.15F) continue;
               float[] m = KillFxExtra.cube(f.kind, v.x(), v.y(), v.z(), v.seed(), pop - 0.001F);
               if (m == null) continue;
               billboard(vc, matrices, mc, f.x + wx(f, m[0], m[2]) - cam.x, f.y + m[1] - cam.y, f.z + wz(f, m[0], m[2]) - cam.z, 0.18F, 0xE8FAFF, 1.0F - d / 0.15F);
            }
         }
      }
   }

   // ---- glow passes ----

   private static void billboard(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, double x, double y, double z, float size, int rgb, float k) {
      if (k <= 0.01F) return;
      matrices.push();
      matrices.translate(x, y, z);
      matrices.multiply(mc.gameRenderer.getCamera().getRotation());
      GlowShapes.quad(vc, matrices.peek(), size, size, 0xFF000000 | CosmeticTextures.shadeRgb(rgb, Math.min(1.0F, k)), GlowShapes.FULL_BRIGHT);
      matrices.pop();
   }

   private static void renderGlow(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, Vec3d cam, Fx f, float t, float time) {
      if (f.kind >= KillFxExtra.FIRST) {
         renderGlowExtra(vc, matrices, mc, cam, f, t, time);
         return;
      }
      double ox = f.x - cam.x, oy = f.y - cam.y, oz = f.z - cam.z;
      Random r = new Random(f.seed ^ 0x5DEECE66DL);
      switch (f.kind) {
         case PORTAL -> {
            float s = portalSize(t);
            // Purple sparks drifting up out of the void
            for (int i = 0; i < 40; i++) {
               float born = r.nextFloat() * 2.4F, life = 0.8F + r.nextFloat() * 0.6F;
               float a = r.nextFloat() * 6.2832F, rr = (float)Math.sqrt(r.nextFloat()) * 1.0F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float k = (1.0F - d / life) * s;
               billboard(vc, matrices, mc, ox + Math.cos(a) * rr, oy + 0.05 + d * 0.9, oz + Math.sin(a) * rr, 0.06F, 0xC08AFF, k);
            }
            billboard(vc, matrices, mc, ox, oy + 0.1, oz, 1.8F * s, 0x7A2CFF, 0.4F * s);
            for (int k = 0; k < 4; k++) {
               float[][] pts = tentacle(f, k, t, time);
               if (pts == null) continue;
               float[] tip = pts[pts.length - 1];
               billboard(vc, matrices, mc, ox + tip[0], oy + tip[1], oz + tip[2], 0.22F, 0xF07AE6, 0.7F);
            }
         }
         case SWORDS -> {
            for (int i = 0; i < 5; i++) {
               float hit = 0.1F + i * 0.16F + 0.14F;
               float d = t - hit;
               if (d < 0 || d > 0.35F) continue;
               float[] p = swordPose(f, i);
               billboard(vc, matrices, mc, ox + wx(f, p[0], p[2]), oy + p[1], oz + wz(f, p[0], p[2]), 0.35F, 0x9AF0FF, 1.0F - d / 0.35F);
            }
            if (t > 2.45F) billboard(vc, matrices, mc, ox, oy + 1.0, oz, 1.4F, 0x9AF0FF, 1.0F - (t - 2.45F) / 0.4F);
         }
         case ICE -> {
            if (t > 0.6F) billboard(vc, matrices, mc, ox, oy + 1.0, oz, 2.0F, 0xBFE6FF, 1.0F - (t - 0.6F) / 0.35F);
            for (int i = 0; i < 12; i++) {
               float d = t - 0.62F - r.nextFloat() * 0.6F;
               float a = r.nextFloat() * 6.2832F, h = r.nextFloat() * 2.0F;
               if (d < 0 || d > 0.4F) continue;
               billboard(vc, matrices, mc, ox + Math.cos(a) * 0.5, oy + h, oz + Math.sin(a) * 0.5, 0.08F, 0xFFFFFF, 1.0F - d / 0.4F);
            }
         }
         case HOLE -> {
            float s = holeSize(t);
            billboard(vc, matrices, mc, ox, oy + 1.1, oz, 1.3F * s, 0x8A3CFF, 0.6F * s);
            if (t > 1.95F) billboard(vc, matrices, mc, ox, oy + 1.1, oz, 2.6F, 0xE6D0FF, 1.0F - (t - 1.95F) / 0.45F);
         }
         case DUST -> {
            // Disintegrate: embers among the dust
            for (int i = 0; i < 24; i++) {
               float born = 0.15F + r.nextFloat() * 1.0F, life = 0.6F + r.nextFloat() * 0.5F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float lx = (r.nextFloat() - 0.5F) * 0.5F, ly = 1.9F - (born - 0.15F) * 1.6F;
               double px = ox + wx(f, lx, 0) + f.windX * (d * 1.6F), pz = oz + wz(f, lx, 0) + f.windZ * (d * 1.6F);
               billboard(vc, matrices, mc, px, oy + ly + d * 0.4, pz, 0.05F, 0xFFA040, 1.0F - d / life);
            }
         }
         case SHATTER -> {
            if (t > 0.12F) billboard(vc, matrices, mc, ox, oy + 1.0, oz, 1.8F, 0x6FF4FF, 1.0F - (t - 0.12F) / 0.35F);
            for (int i = 0; i < 16; i++) {
               float d = t - 0.15F - r.nextFloat() * 0.9F;
               float a = r.nextFloat() * 6.2832F, h = r.nextFloat() * 1.8F;
               if (d < 0 || d > 0.35F) continue;
               billboard(vc, matrices, mc, ox + Math.cos(a) * 0.4, oy + h, oz + Math.sin(a) * 0.4, 0.06F, 0xFFFFFF, 1.0F - d / 0.35F);
            }
         }
         case RIFT -> {
            float open = riftOpen(t);
            billboard(vc, matrices, mc, ox, oy + 1.15, oz, 1.2F * open, 0x2CE0FF, 0.5F * open);
            if (t > 1.05F) billboard(vc, matrices, mc, ox, oy + 1.15, oz, 2.2F, 0xC8FFFF, 1.0F - (t - 1.05F) / 0.4F);
            // Bits of them sucked into the slit
            for (int i = 0; i < 20; i++) {
               float d = (t - 0.2F - r.nextFloat() * 0.6F) / 0.35F;
               if (d < 0 || d > 1) continue;
               float a = r.nextFloat() * 6.2832F, h = 0.2F + r.nextFloat() * 1.8F, rr = 0.6F * (1.0F - d);
               billboard(vc, matrices, mc, ox + Math.cos(a) * rr, oy + h, oz + Math.sin(a) * rr, 0.05F, 0x9AF8FF, 1.0F - d);
            }
         }
         case GHOST -> {
            float rise = ease(MathHelper.clamp((t - 0.1F) / 2.2F, 0.0F, 1.0F)) * 2.3F;
            float fade = MathHelper.clamp(1.0F - (t - 1.6F) / 0.8F, 0.0F, 1.0F) * Math.min(1.0F, t / 0.4F);
            billboard(vc, matrices, mc, ox, oy + 1.0 + rise, oz, 1.4F, 0x3CD8FF, 0.45F * fade);
            for (int i = 0; i < 14; i++) {
               float born = 0.9F + r.nextFloat() * 1.3F, life = 0.5F + r.nextFloat() * 0.4F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float a = r.nextFloat() * 6.2832F;
               billboard(vc, matrices, mc, ox + Math.cos(a) * 0.3, oy + 1.9 + rise + d * 0.6, oz + Math.sin(a) * 0.3, 0.05F, 0xBFFAFF, 1.0F - d / life);
            }
         }
         case WAVE -> {
            // Two rings of light racing outward along the ground
            for (int ring = 0; ring < 2; ring++) {
               float d = (t - 0.5F - ring * 0.18F) / 1.0F;
               if (d < 0 || d > 1) continue;
               float rad = 0.3F + ease(d) * (ring == 0 ? 5.5F : 4.2F);
               int n = ring == 0 ? 56 : 44;
               for (int i = 0; i < n; i++) {
                  double a = i * Math.PI * 2 / n + ring * 0.07;
                  float hop = (float)Math.abs(Math.sin(a * 3 + d * 9)) * 0.08F;
                  billboard(vc, matrices, mc, ox + Math.cos(a) * rad, oy + 0.1 + hop, oz + Math.sin(a) * rad, ring == 0 ? 0.13F : 0.09F, ring == 0 ? 0x5FF0FF : 0xFFFFFF, 1.0F - d);
               }
            }
            if (t > 0.48F) billboard(vc, matrices, mc, ox, oy + 0.4, oz, 1.6F, 0x5FF0FF, 1.0F - (t - 0.48F) / 0.3F);
         }
         case CHICKEN -> {
            if (t > 0.12F) billboard(vc, matrices, mc, ox, oy + 0.8, oz, 1.4F, 0xFFFFFF, 0.7F * (1.0F - (t - 0.12F) / 0.35F));
         }
         case BEAM -> {
            float gone = f.gone, p = beamPower(t, gone), lift = beamLift(t, gone);
            // Pool of light on the ground, a golden aura around them as they rise, sparkles drifting up the beam
            billboard(vc, matrices, mc, ox, oy + 0.15, oz, 1.8F * p, 0xFFD878, 0.5F * p);
            if (t < gone) billboard(vc, matrices, mc, ox, oy + 1.0 + lift, oz, 1.3F, 0xFFE9A8, 0.55F * Math.min(1.0F, t / 0.5F));
            int sparks = Math.min(160, Math.round(12.0F * (gone + 0.1F)));
            for (int i = 0; i < sparks; i++) {
               float born = r.nextFloat() * (gone + 0.1F), life = 0.9F + r.nextFloat() * 0.8F;
               float d = t - born;
               if (d < 0 || d > life) continue;
               float a = r.nextFloat() * 6.2832F, rr = r.nextFloat() * 0.55F;
               billboard(vc, matrices, mc, ox + Math.cos(a) * rr, oy + d * (3.0F + r.nextFloat() * 4.0F), oz + Math.sin(a) * rr, 0.06F, 0xFFF4C8,
                  (1.0F - d / life) * p);
            }
            // Flash when they vanish up above, big enough to see from far below
            if (t > gone - 0.05F) {
               double fy = oy + 1.0 + beamLift(gone, gone);
               float size = Math.max(3.0F, (float)Math.sqrt(ox * ox + fy * fy + oz * oz) * 0.03F);
               billboard(vc, matrices, mc, ox, fy, oz, size, 0xFFFFFF, 1.0F - (t - gone + 0.05F) / 0.4F);
            }
         }
         default -> {
            // Gravestone: a little warm candle glow at its foot, and a puff when it appears
            float rise = graveRise(t);
            if (t > 0.42F) billboard(vc, matrices, mc, ox, oy + 0.8, oz, 1.2F, 0xFFFFFF, 0.6F * (1.0F - (t - 0.42F) / 0.35F));
            if (rise > -0.5F) {
               double yr = Math.toRadians(f.faceYaw);
               double cx = ox - Math.sin(yr) * 0.32 + Math.cos(yr) * 0.24, cz = oz + Math.cos(yr) * 0.32 + Math.sin(yr) * 0.24;
               float flick = 0.85F + 0.15F * (float)Math.sin(t * 23.0) * (float)Math.sin(t * 7.0);
               billboard(vc, matrices, mc, cx, oy + rise + 0.2, cz, 0.12F * flick, 0xFFB050, Math.min(1.0F, (rise + 0.5F) * 2.0F));
            }
         }
      }
   }

   private static float holeSize(float t) {
      if (t < 0.3F) return easeOutBack(t / 0.3F);
      if (t > 1.8F) return 1.0F - ease((t - 1.8F) / 0.2F);
      return 1.0F;
   }

   private static void renderRings(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, Vec3d cam, Fx f, float t, float time) {
      if (f.kind == KillFxExtra.BUBBLES && f.voxels != null) {
         // A see-through bubble around every other piece, wobbling until it pops
         for (int i = 0; i < f.voxels.length; i += 2) {
            Voxel v = f.voxels[i];
            float[] m = KillFxExtra.cube(f.kind, v.x(), v.y(), v.z(), v.seed(), t);
            if (m == null) continue;
            float left = KillFxExtra.popTime(v.seed()) - t;
            float wob = 1.0F + 0.08F * MathHelper.sin(t * 9.0F + v.seed() * 30.0F);
            billboard(vc, matrices, mc, f.x + wx(f, m[0], m[2]) - cam.x, f.y + m[1] - cam.y, f.z + wz(f, m[0], m[2]) - cam.z, 0.11F * wob, 0xBFF0FF,
               0.55F * Math.min(1.0F, (t - KillFxExtra.bodyUntil(f.kind)) / 0.3F) * Math.min(1.0F, left / 0.15F + 0.3F));
         }
         return;
      }
      double ox = f.x - cam.x, oy = f.y - cam.y, oz = f.z - cam.z;
      if (f.kind == HOLE) {
         float s = holeSize(t);
         if (s > 0.01F) {
            // Accretion disk, tilted and turning
            matrices.push();
            matrices.translate(ox, oy + 1.1, oz);
            matrices.multiply(Q.rotationX(0.35F));
            matrices.multiply(Q.rotationY(time * 3.0F));
            flat(vc, matrices.peek(), 0.95F * s, 0xFF000000 | CosmeticTextures.shadeRgb(0xB46CFF, 0.9F), GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
         if (t > 1.95F) {
            float d = (t - 1.95F) / 0.6F;
            matrices.push();
            matrices.translate(ox, oy + 1.1, oz);
            flat(vc, matrices.peek(), 0.3F + d * 4.0F, 0xFF000000 | CosmeticTextures.shadeRgb(0xE6D0FF, Math.max(0.0F, 1.0F - d)), GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      } else if (f.kind == PORTAL && t > 2.2F) {
         float d = (t - 2.2F) / 0.6F;
         matrices.push();
         matrices.translate(ox, oy + 0.06, oz);
         flat(vc, matrices.peek(), 0.5F + d * 2.5F, 0xFF000000 | CosmeticTextures.shadeRgb(0xB46CFF, Math.max(0.0F, 1.0F - d)), GlowShapes.FULL_BRIGHT);
         matrices.pop();
      } else if (f.kind == ICE && t > 0.62F) {
         float d = (t - 0.62F) / 0.5F;
         if (d < 1.0F) {
            matrices.push();
            matrices.translate(ox, oy + 0.05, oz);
            flat(vc, matrices.peek(), 0.4F + d * 2.5F, 0xFF000000 | CosmeticTextures.shadeRgb(0xD6F0FF, 1.0F - d), GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      } else if (f.kind == BEAM) {
         // Glowing ring on the ground where the beam lands
         float p = beamPower(t, f.gone);
         if (p > 0.01F) {
            matrices.push();
            matrices.translate(ox, oy + 0.05, oz);
            matrices.multiply(Q.rotationY(time * 1.5F));
            flat(vc, matrices.peek(), 1.6F * p * (0.95F + 0.05F * (float)Math.sin(time * 6.0F)), 0xFF000000 | CosmeticTextures.shadeRgb(0xFFD878, 0.8F * p), GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      } else if (f.kind == WAVE && t > 0.5F) {
         // A faint flat ring under the particles
         float d = (t - 0.5F) / 1.0F;
         if (d < 1.0F) {
            matrices.push();
            matrices.translate(ox, oy + 0.04, oz);
            flat(vc, matrices.peek(), (0.3F + ease(d) * 5.5F) / 0.38F * 0.5F, 0xFF000000 | CosmeticTextures.shadeRgb(0x5FF0FF, 0.6F * (1.0F - d)), GlowShapes.FULL_BRIGHT);
            matrices.pop();
         }
      }
   }

   /** The black hole itself: a dark sphere that swallows light. */
   private static void renderHoleCore(VertexConsumer vc, MatrixStack matrices, MinecraftClient mc, Vec3d cam, Fx f, float t) {
      float s = holeSize(t);
      if (s <= 0.01F) return;
      matrices.push();
      matrices.translate(f.x - cam.x, f.y - cam.y + 1.1, f.z - cam.z);
      matrices.multiply(mc.gameRenderer.getCamera().getRotation());
      GlowShapes.quad(vc, matrices.peek(), 0.55F * s, 0.55F * s, 0xFF050208, GlowShapes.FULL_BRIGHT);
      GlowShapes.quad(vc, matrices.peek(), 0.4F * s, 0.4F * s, 0xFF000000, GlowShapes.FULL_BRIGHT);
      matrices.pop();
   }

   // ---- config ----

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("killFx", "false"));
      anyDeath = Boolean.parseBoolean(p.getProperty("killFxAny", "false"));
      sounds = Boolean.parseBoolean(p.getProperty("killFxSounds", "true"));
      try {
         effect = MathHelper.clamp(Integer.parseInt(p.getProperty("killFxType", "0")), 0, EFFECTS.length - 1);
      } catch (Exception ignored) {
      }
   }

   public static void save(Properties p) {
      p.setProperty("killFx", String.valueOf(enabled));
      p.setProperty("killFxAny", String.valueOf(anyDeath));
      p.setProperty("killFxSounds", String.valueOf(sounds));
      p.setProperty("killFxType", String.valueOf(effect));
   }
}
