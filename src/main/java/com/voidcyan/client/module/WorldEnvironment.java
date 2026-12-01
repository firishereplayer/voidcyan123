package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/**
 * World Environment: weather around the player. Money, sakura petals, rain, autumn leaves, snow, lightning, storms,
 * blizzards, fireflies and embers. Pieces ride a slowly turning, gusty wind, flutter like real leaves, are lit by the
 * world, land on blocks and fade out. Each type can also set the fog and sky mood (Auto fog).
 */
public final class WorldEnvironment {
   public static final String[] TYPES = {"Money", "Sakura", "Rain", "Autumn", "Snow", "Lightning", "Storm", "Blizzard", "Fireflies", "Embers"};
   public static final String[] FOG_MODES = {"Off", "Auto", "Custom"};
   private static final int MONEY = 0, SAKURA = 1, RAIN = 2, AUTUMN = 3, SNOW = 4, LIGHTNING = 5, STORM = 6, BLIZZARD = 7, FIREFLIES = 8, EMBERS = 9;
   private static final int MAX = 6000;
   private static final int FULL_BRIGHT = 0xF000F0;

   private static final double[] X = new double[MAX], Y = new double[MAX], Z = new double[MAX], HOME = new double[MAX];
   private static final float[] VX = new float[MAX], VY = new float[MAX], VZ = new float[MAX];
   private static final float[] RX = new float[MAX], RY = new float[MAX], RZ = new float[MAX];
   private static final float[] WX = new float[MAX], WY = new float[MAX], WZ = new float[MAX];
   private static final float[] SIZE = new float[MAX], LANDED = new float[MAX], PHASE = new float[MAX];
   /** Age and life in seconds (life 0 = lives until it lands), fall speed (negative rises), swing width and speed, swing direction. */
   private static final float[] AGE = new float[MAX], LIFE = new float[MAX], FALL = new float[MAX], SWING = new float[MAX], FREQ = new float[MAX], HEAD = new float[MAX];
   private static final int[] COLOR = new int[MAX], KIND = new int[MAX];
   private static final boolean[] ALIVE = new boolean[MAX];
   private static int liveType = -1;
   private static int cursor;
   private static float spawnAcc;
   private static long lastNanos;
   private static final Random RNG = new Random();
   private static final BlockPos.Mutable POS = new BlockPos.Mutable();
   private static final Quaternionf Q = new Quaternionf();

   // Texture codes; pieces are drawn one texture at a time so the batches do not flush on every piece
   private static final int T_BILL = 0, T_COIN = 1, T_PETAL = 2, T_BLOSSOM = 3, T_MAPLE = 4, T_OAK = 5, T_BIRCH = 6, T_FLAKE = 7, T_CRYSTAL = 8, T_DROP = 9, T_RING = 10, T_GLOW = 11;
   private static final int[][] PASSES = {
      {T_BILL, T_COIN}, {T_PETAL, T_BLOSSOM}, {T_DROP, T_RING}, {T_MAPLE, T_OAK, T_BIRCH}, {T_FLAKE, T_CRYSTAL},
      {}, {T_DROP, T_RING}, {T_FLAKE, T_CRYSTAL}, {T_GLOW}, {T_FLAKE, T_GLOW}
   };
   private static final Identifier[] TEX = new Identifier[12];

   /** Tints multiplied over the textures so not every leaf/blossom is identical. */
   private static final int[] MAPLE_COLORS = {0xFFFFFF, 0xFFD2C4, 0xFFF0C8, 0xF0D8C0, 0xFFE4D0};
   private static final int[] OAK_COLORS = {0xFFFFFF, 0xFFE2C8, 0xF2D8B8, 0xFFD0B0};
   private static final int[] BIRCH_COLORS = {0xFFFFFF, 0xFFF6D8, 0xFFE8B0};
   private static final int[] SAKURA_COLORS = {0xFFFFFF, 0xFFF0F4, 0xFFE6EE, 0xFFFAFC};
   private static final int[] FIREFLY_COLORS = {0xC6FF5A, 0xE2FF7A, 0xFFE46A, 0xB8FF8A};
   private static final int[] EMBER_COLORS = {0xFFC24A, 0xFF9A2E, 0xFF7A1E, 0xFFD87A};
   private static final int[] ASH_COLORS = {0x6A6560, 0x8A8580, 0x55504C};

   // Per frame
   private static double camX, camY, camZ, aroundX, aroundY, aroundZ;
   private static float radiusNow, nightNow;

   private WorldEnvironment() {
   }

   // ---- textures ----

   private static void ensureTextures() {
      EnvTextures.ensure();
      TEX[T_BILL] = EnvTextures.BILL;
      TEX[T_COIN] = EnvTextures.COIN;
      TEX[T_PETAL] = EnvTextures.PETAL;
      TEX[T_BLOSSOM] = EnvTextures.SAKURA;
      TEX[T_MAPLE] = EnvTextures.MAPLE;
      TEX[T_OAK] = EnvTextures.OAK;
      TEX[T_BIRCH] = EnvTextures.BIRCH;
      TEX[T_FLAKE] = EnvTextures.FLAKE;
      TEX[T_CRYSTAL] = EnvTextures.CRYSTAL;
      TEX[T_DROP] = EnvTextures.DROP;
      TEX[T_RING] = EnvTextures.RING;
      TEX[T_GLOW] = EnvTextures.GLOW;
   }

   private static boolean isRain(int type) {
      return type == RAIN || type == STORM;
   }

   private static boolean isSnow(int type) {
      return type == SNOW || type == BLIZZARD;
   }

   /** Lightning and Storm draw their bolts with the hit-effect renderer. */
   public static boolean drawsBolts() {
      return VoidCyanClient.isWorldEnvEnabled && (VoidCyanClient.worldEnvType == LIGHTNING || VoidCyanClient.worldEnvType == STORM);
   }

   // ---- wind ----

   private static float windAngle = (float)(Math.random() * Math.PI * 2), windX, windZ, shiftX, shiftZ;

   /** A wind that turns slowly and comes in gusts; Storm and Blizzard blow much harder. */
   private static void updateWind(int type, float dt, float time) {
      float base = MathHelper.clamp(VoidCyanClient.worldEnvWind, 0, 100) / 100.0F;
      float mul = switch (type) {
         case STORM -> 2.2F;
         case BLIZZARD -> 3.0F;
         case FIREFLIES -> 0.15F;
         case EMBERS -> 0.5F;
         default -> 1.0F;
      };
      windAngle += ((float)Math.sin(time * 0.05F) * 0.08F + (float)Math.sin(time * 0.013F + 2.0F) * 0.05F) * dt;
      float gust = 0.65F + 0.35F * (float)Math.sin(time * 0.31F) * (float)Math.sin(time * 0.097F + 1.3F) + 0.3F * Math.max(0.0F, (float)Math.sin(time * 0.71F + 0.4F));
      float speed = base * 5.0F * mul * gust;
      windX = (float)Math.cos(windAngle) * speed;
      windZ = (float)Math.sin(windAngle) * speed;
      // Falling pieces start upwind by about half their fall, so the wind carries them over the player
      float fallTime = switch (type) {
         case RAIN, STORM -> 0.7F;
         case SNOW -> 9.0F;
         case BLIZZARD -> 4.0F;
         case EMBERS -> 3.0F;
         case FIREFLIES -> 0.0F;
         default -> 6.0F;
      };
      shiftX = windX * fallTime * 0.5F;
      shiftZ = windZ * fallTime * 0.5F;
      float len = (float)Math.sqrt(shiftX * shiftX + shiftZ * shiftZ), cap = envRadius() * 0.85F;
      if (len > cap) {
         shiftX *= cap / len;
         shiftZ *= cap / len;
      }
   }

   // ---- simulation ----

   /** Spawns per second at the Amount setting; fast falling rain needs many more drops to look like rain. */
   private static float rate(int type) {
      float r = MathHelper.clamp(envRate(), 1, 100);
      return switch (type) {
         case SAKURA -> r * 1.2F;
         case RAIN -> r * 24.0F;
         case SNOW -> r * 3.0F;
         case STORM -> r * 32.0F;
         case BLIZZARD -> r * 8.0F;
         case FIREFLIES -> r * (0.25F + 0.35F * nightNow);
         case EMBERS -> r * 2.5F;
         default -> r;
      };
   }

   /** Rough life of a piece (fall + rest on the ground), used to pre-fill the air when the effect starts. */
   private static float lifetime(int type) {
      return switch (type) {
         case RAIN -> 0.9F;
         case STORM -> 0.7F;
         case SNOW -> 12.0F;
         case BLIZZARD -> 7.0F;
         case FIREFLIES -> 12.0F;
         case EMBERS -> 4.0F;
         default -> 9.0F;
      };
   }

   /** Seconds a piece rests on the ground before it is gone (the last part fades). */
   private static float rest(int type) {
      return switch (type) {
         case RAIN, STORM -> 0.3F;
         case SNOW, BLIZZARD -> 6.0F;
         case EMBERS -> 2.0F;
         case MONEY -> 3.0F;
         default -> 4.0F;
      };
   }

   /** Claims a free slot, or -1 when the pool is full. */
   private static int freeSlot() {
      for (int k = 0; k < MAX; k++) {
         int i = (cursor + k) % MAX;
         if (!ALIVE[i]) {
            cursor = (i + 1) % MAX;
            return i;
         }
      }
      return -1;
   }

   private static int pick(int[] colors) {
      return colors[RNG.nextInt(colors.length)];
   }

   /** Places piece i; returns false when no open-air spot was found (inside blocks or fully enclosed, e.g. caves). */
   private static boolean spawn(int i, int type, Vec3d around, ClientWorld world, boolean warm) {
      float r = RNG.nextFloat();
      // What it is first: embers are rising sparks (from the ground) or falling ash (from above)
      KIND[i] = switch (type) {
         case MONEY -> r < 0.25F ? 1 : 0;
         case SAKURA -> r < 0.72F ? 0 : 1;
         case AUTUMN -> r < 0.45F ? 0 : r < 0.8F ? 1 : 2;
         case SNOW, BLIZZARD -> r < 0.22F ? 1 : 0;
         case EMBERS -> r < 0.75F ? 0 : 1;
         default -> 0;
      };
      boolean fromGround = type == FIREFLIES || type == EMBERS && KIND[i] == 0;

      float radius = envRadius();
      double ang = RNG.nextDouble() * Math.PI * 2;
      double dist = Math.sqrt(RNG.nextDouble()) * radius;
      X[i] = around.x - (warm ? 0.0F : shiftX) + Math.cos(ang) * dist;
      Z[i] = around.z - (warm ? 0.0F : shiftZ) + Math.sin(ang) * dist;
      if (fromGround) {
         double y = around.y + 3.0;
         for (int k = 0; k < 8 && solid(world, X[i], y, Z[i]); k++) y += 1.0;
         for (int k = 0; k < 10 && !solid(world, X[i], y - 1.0, Z[i]); k++) y -= 1.0;
         double top = solid(world, X[i], y - 1.0, Z[i]) ? surfaceTop(world) : y;
         Y[i] = top + (type == FIREFLIES ? 0.4 + RNG.nextDouble() * 3.0 : 0.1 + RNG.nextDouble() * 1.2);
      } else {
         // Relative to the player, not the heightmap: servers often have barrier ceilings or roofs far above
         double lo = isRain(type) ? 7.0 : type == BLIZZARD ? 0.0 : 4.0, span = isRain(type) ? 9.0 : type == BLIZZARD ? 10.0 : 7.0;
         Y[i] = warm ? around.y - 2.0 + RNG.nextDouble() * (lo + span + 2.0) : around.y + lo + RNG.nextDouble() * span;
      }
      // Step up out of any visible block the point lands in
      for (int k = 0; k < 6 && solid(world, X[i], Y[i], Z[i]); k++) Y[i] += 1.0;
      if (solid(world, X[i], Y[i], Z[i]) || world.getLightLevel(net.minecraft.world.LightType.SKY, POS) == 0) return false;
      HOME[i] = Y[i];

      float sz = MathHelper.clamp(VoidCyanClient.worldEnvSize, 25, 300) / 100.0F;
      LANDED[i] = 0.0F;
      AGE[i] = 0.0F;
      LIFE[i] = 0.0F;
      PHASE[i] = RNG.nextFloat() * 100.0F;
      HEAD[i] = RNG.nextFloat() * 6.2832F;
      RX[i] = RNG.nextFloat() * 6.28F;
      RY[i] = RNG.nextFloat() * 6.28F;
      RZ[i] = RNG.nextFloat() * 6.28F;
      WX[i] = (RNG.nextFloat() - 0.5F) * 4.0F;
      WY[i] = (RNG.nextFloat() - 0.5F) * 3.0F;
      WZ[i] = (RNG.nextFloat() - 0.5F) * 4.0F;
      VX[i] = windX;
      VY[i] = 0.0F;
      VZ[i] = windZ;
      SWING[i] = 0.0F;
      FREQ[i] = 1.0F;
      COLOR[i] = 0xFFFFFF;
      float q = RNG.nextFloat();
      switch (type) {
         case MONEY -> {
            if (KIND[i] == 1) {
               // Coins drop faster and spin
               FALL[i] = 2.4F + q * 1.0F;
               SIZE[i] = 0.15F * sz;
               WY[i] = (RNG.nextFloat() - 0.5F) * 14.0F;
               SWING[i] = 0.15F;
               FREQ[i] = 3.0F;
            } else {
               FALL[i] = 0.9F + q * 0.6F;
               SIZE[i] = (0.34F + q * 0.08F) * sz;
               SWING[i] = 0.9F;
               FREQ[i] = 1.7F + RNG.nextFloat() * 0.6F;
            }
         }
         case SAKURA -> {
            COLOR[i] = pick(SAKURA_COLORS);
            if (KIND[i] == 0) {
               FALL[i] = 0.55F + q * 0.45F;
               SIZE[i] = (0.11F + q * 0.06F) * sz;
               SWING[i] = 1.0F;
               FREQ[i] = 2.0F + RNG.nextFloat() * 0.8F;
            } else {
               FALL[i] = 0.8F + q * 0.4F;
               SIZE[i] = (0.22F + q * 0.08F) * sz;
               SWING[i] = 0.55F;
               FREQ[i] = 1.5F + RNG.nextFloat() * 0.4F;
            }
         }
         case AUTUMN -> {
            FALL[i] = 0.9F + q * 0.7F;
            switch (KIND[i]) {
               case 0 -> {
                  COLOR[i] = pick(MAPLE_COLORS);
                  SIZE[i] = (0.26F + RNG.nextFloat() * 0.1F) * sz;
                  SWING[i] = 1.1F;
                  FREQ[i] = 1.4F + RNG.nextFloat() * 0.5F;
               }
               case 1 -> {
                  COLOR[i] = pick(OAK_COLORS);
                  SIZE[i] = (0.22F + RNG.nextFloat() * 0.08F) * sz;
                  SWING[i] = 0.9F;
                  FREQ[i] = 1.8F + RNG.nextFloat() * 0.5F;
               }
               default -> {
                  COLOR[i] = pick(BIRCH_COLORS);
                  SIZE[i] = (0.15F + RNG.nextFloat() * 0.06F) * sz;
                  SWING[i] = 0.8F;
                  FREQ[i] = 2.4F + RNG.nextFloat() * 0.5F;
               }
            }
         }
         case SNOW, BLIZZARD -> {
            float speed = type == BLIZZARD ? 1.7F : 1.0F;
            if (KIND[i] == 1) {
               FALL[i] = (0.45F + q * 0.3F) * speed;
               SIZE[i] = (0.11F + RNG.nextFloat() * 0.06F) * sz;
               WZ[i] = (RNG.nextFloat() - 0.5F) * 1.6F;
            } else {
               FALL[i] = (0.55F + q * 0.45F) * speed;
               SIZE[i] = (0.06F + RNG.nextFloat() * 0.06F) * sz;
            }
            SWING[i] = 0.3F;
            FREQ[i] = 0.8F + RNG.nextFloat() * 0.6F;
         }
         case RAIN, STORM -> {
            FALL[i] = type == STORM ? 18.0F + q * 5.0F : 14.0F + q * 5.0F;
            SIZE[i] = (0.45F + RNG.nextFloat() * 0.35F) * (0.6F + sz * 0.4F);
            VX[i] = windX * 1.1F + (RNG.nextFloat() - 0.5F) * 0.3F;
            VZ[i] = windZ * 1.1F + (RNG.nextFloat() - 0.5F) * 0.3F;
         }
         case FIREFLIES -> {
            LIFE[i] = 8.0F + q * 8.0F;
            SIZE[i] = (0.05F + RNG.nextFloat() * 0.02F) * sz;
            FREQ[i] = 1.4F + RNG.nextFloat() * 1.6F;
            COLOR[i] = pick(FIREFLY_COLORS);
            VX[i] = 0.0F;
            VZ[i] = 0.0F;
            if (warm) AGE[i] = RNG.nextFloat() * LIFE[i] * 0.7F;
         }
         case EMBERS -> {
            if (KIND[i] == 0) {
               LIFE[i] = 2.5F + q * 3.0F;
               FALL[i] = -(0.8F + RNG.nextFloat() * 1.1F);
               SIZE[i] = (0.045F + RNG.nextFloat() * 0.045F) * sz;
               COLOR[i] = pick(EMBER_COLORS);
               if (warm) {
                  AGE[i] = RNG.nextFloat() * LIFE[i] * 0.6F;
                  Y[i] -= FALL[i] * AGE[i];
               }
            } else {
               FALL[i] = 0.35F + q * 0.4F;
               SIZE[i] = (0.04F + RNG.nextFloat() * 0.04F) * sz;
               COLOR[i] = pick(ASH_COLORS);
               SWING[i] = 0.4F;
               FREQ[i] = 1.2F + RNG.nextFloat() * 0.4F;
            }
         }
         default -> {
         }
      }
      return true;
   }

   private static boolean solid(ClientWorld world, double x, double y, double z) {
      POS.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
      net.minecraft.block.BlockState state = world.getBlockState(POS);
      // Invisible blocks (barriers, light) do not count, or pieces would hang in mid-air.
      if (state.getRenderType() == net.minecraft.block.BlockRenderType.INVISIBLE && world.getFluidState(POS).isEmpty()) return false;
      net.minecraft.util.shape.VoxelShape shape = state.getCollisionShape(world, POS);
      if (!shape.isEmpty()) {
         // Use the real height of the shape so slabs, carpets and snow layers are not treated as full blocks
         double fy = y - POS.getY();
         return fy >= shape.getMin(net.minecraft.util.math.Direction.Axis.Y) && fy < shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
      }
      return world.getFluidState(POS).isStill();
   }

   /** Top surface height of the block solid() last checked (POS). */
   private static double surfaceTop(ClientWorld world) {
      net.minecraft.util.shape.VoxelShape shape = world.getBlockState(POS).getCollisionShape(world, POS);
      if (shape.isEmpty()) {
         // Water and lava: the visible surface sits a bit below the top of the block
         return POS.getY() + (world.getFluidState(POS).isEmpty() ? 1.0 : world.getFluidState(POS).getHeight(world, POS));
      }
      return POS.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
   }

   /** Moves piece i one step; false when it is gone. */
   private static boolean step(int i, int type, ClientWorld world, float dt) {
      if (LANDED[i] > 0.0F) {
         LANDED[i] += dt;
         return LANDED[i] <= rest(type);
      }
      PHASE[i] += dt;
      if (LIFE[i] > 0.0F) {
         AGE[i] += dt;
         if (AGE[i] >= LIFE[i]) return false;
      }
      double px = X[i], py = Y[i], pz = Z[i];
      if (type == FIREFLIES) {
         // Wander in slow curves around the height they were born at, turning back at walls
         HEAD[i] += (float)Math.sin(PHASE[i] * 0.6F + i) * 1.4F * dt;
         float sp = 0.3F + 0.2F * (float)Math.sin(PHASE[i] * 0.37F + i);
         float tx = (float)Math.cos(HEAD[i]) * sp + windX, tz = (float)Math.sin(HEAD[i]) * sp + windZ;
         float ty = (float)Math.sin(PHASE[i] * 0.8F + i * 1.7F) * 0.25F + (float)(HOME[i] - Y[i]) * 0.4F;
         float k = Math.min(1.0F, dt * 1.5F);
         VX[i] += (tx - VX[i]) * k;
         VY[i] += (ty - VY[i]) * k;
         VZ[i] += (tz - VZ[i]) * k;
         double nx = px + VX[i] * dt, ny = py + VY[i] * dt, nz = pz + VZ[i] * dt;
         if (solid(world, nx, ny, nz)) {
            HEAD[i] += (float)Math.PI;
            VX[i] = -VX[i];
            VZ[i] = -VZ[i];
            VY[i] = Math.abs(VY[i]);
         } else {
            X[i] = nx;
            Y[i] = ny;
            Z[i] = nz;
         }
         return true;
      }
      if (type == EMBERS && KIND[i] == 0) {
         // Sparks rise and swirl, slowing as they cool
         float tx = windX + (float)Math.sin(PHASE[i] * 2.1F + i) * 0.6F, tz = windZ + (float)Math.cos(PHASE[i] * 1.7F + i * 0.7F) * 0.6F;
         float k = Math.min(1.0F, dt * 2.0F);
         VX[i] += (tx - VX[i]) * k;
         VZ[i] += (tz - VZ[i]) * k;
         X[i] += VX[i] * dt;
         Y[i] += -FALL[i] * (1.0F - AGE[i] / LIFE[i] * 0.5F) * dt;
         Z[i] += VZ[i] * dt;
         return !solid(world, X[i], Y[i], Z[i]);
      }
      if (isRain(type)) {
         VX[i] += (windX * 1.1F - VX[i]) * Math.min(1.0F, dt * 4.0F);
         VZ[i] += (windZ * 1.1F - VZ[i]) * Math.min(1.0F, dt * 4.0F);
         VY[i] = -FALL[i];
         X[i] += VX[i] * dt;
         Y[i] += VY[i] * dt;
         Z[i] += VZ[i] * dt;
      } else {
         // Fluttering: swing side to side along the piece's own direction, and fall slower at the ends of each swing
         float c = (float)Math.cos(PHASE[i] * FREQ[i]);
         float tx = windX + (float)Math.cos(HEAD[i]) * c * SWING[i], tz = windZ + (float)Math.sin(HEAD[i]) * c * SWING[i];
         if (isSnow(type)) {
            // Snow swirls in small loops instead
            tx = windX + (float)Math.cos(PHASE[i] * FREQ[i]) * SWING[i];
            tz = windZ + (float)Math.sin(PHASE[i] * FREQ[i] * 0.8F) * SWING[i];
         }
         float k = Math.min(1.0F, dt * (type == MONEY && KIND[i] == 1 ? 3.0F : 1.5F));
         VX[i] += (tx - VX[i]) * k;
         VZ[i] += (tz - VZ[i]) * k;
         VY[i] = -FALL[i] * (SWING[i] >= 0.5F ? 0.45F + 0.55F * c * c : 1.0F);
         X[i] += VX[i] * dt;
         Y[i] += VY[i] * dt;
         Z[i] += VZ[i] * dt;
         RX[i] += WX[i] * dt;
         RY[i] += WY[i] * dt;
         RZ[i] += WZ[i] * dt;
      }
      if (solid(world, X[i], Y[i], Z[i]) && solid(world, X[i], py, Z[i])) {
         // Blown sideways into a wall: slide down along it instead of entering it
         X[i] = px;
         Z[i] = pz;
         if (solid(world, px, Y[i], pz)) return false;
      }
      if (solid(world, X[i], Y[i], Z[i])) {
         // Landed from above: rest on the real top surface of the block
         int by = POS.getY();
         boolean fluid = world.getBlockState(POS).getCollisionShape(world, POS).isEmpty();
         Y[i] = surfaceTop(world) + (isRain(type) ? 0.02 : 0.03 + i % 7 * 0.002);
         if (Y[i] >= by + 1.0 && solid(world, X[i], Y[i], Z[i])) return false;
         LANDED[i] = 0.001F;
         // Snow melts as soon as it touches water
         if (fluid && isSnow(type)) LANDED[i] = rest(type) - Math.min(1.5F, rest(type) * 0.4F);
      }
      return true;
   }

   // ---- settings through Drugs ----

   /** Particle amount: a Drugs theme that drops pieces (leaves, snow, petals, rain) uses the Drugs settings. */
   private static int envRate() {
      return Drugs.pieceType() >= 0 ? Drugs.rate : VoidCyanClient.worldEnvRate;
   }

   private static float envRadius() {
      return Drugs.pieceType() >= 0 ? Drugs.radius : VoidCyanClient.worldEnvRadius;
   }

   // ---- frame ----

   public static void render(WorldRenderContext ctx) {
      int drug = Drugs.pieceType();
      MinecraftClient client = MinecraftClient.getInstance();
      int type = drug >= 0 ? drug : MathHelper.clamp(VoidCyanClient.worldEnvType, 0, TYPES.length - 1);
      updateFog(VoidCyanClient.isWorldEnvEnabled && client.world != null ? type : -1);
      if (!VoidCyanClient.isWorldEnvEnabled && drug < 0) {
         liveType = -1;
         EnvPuddles.reset();
         return;
      }

      ClientWorld world = client.world;
      PlayerEntity player = client.player;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (world == null || player == null || matrices == null || consumers == null) return;
      ensureTextures();
      Vec3d around = player.getEntityPos();
      long tod = Math.floorMod(world.getTimeOfDay(), 24000L);
      // 0 at day, 1 at night, eased over dusk and dawn
      nightNow = MathHelper.clamp(Math.min((tod - 12000L) / 1500.0F, (24000L - tod) / 1500.0F), 0.0F, 1.0F);
      float time = (float)(System.currentTimeMillis() % 3_600_000L) / 1000.0F;

      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      if (client.isPaused()) dt = 0.0F;
      updateWind(type, dt, time);

      if (liveType != type) {
         liveType = type;
         java.util.Arrays.fill(ALIVE, false);
         spawnAcc = 0.0F;
         nextStrike = type == STORM ? 2.0F : 1.0F;
         // Pre-fill the air so the effect does not start from an empty sky.
         int warm = type == LIGHTNING ? 0 : Math.min(MAX * 4 / 5, (int)(rate(type) * lifetime(type) * 0.7F));
         for (int k = 0; k < warm; k++) {
            int i = freeSlot();
            if (i >= 0) ALIVE[i] = spawn(i, type, around, world, true);
         }
      }

      sounds(type, world, player, around, dt);
      if (type == LIGHTNING || type == STORM) {
         float rate = MathHelper.clamp(VoidCyanClient.worldEnvRate, 1, 100);
         strikes(world, around, dt, type == LIGHTNING ? 0.12F + rate * 0.04F : 0.1F + rate * 0.003F);
      }

      Camera camera = client.gameRenderer.getCamera();
      Vec3d cam = camera.getCameraPos();
      camX = cam.x;
      camY = cam.y;
      camZ = cam.z;
      aroundX = around.x;
      aroundY = around.y;
      aroundZ = around.z;
      float radius = envRadius();
      radiusNow = radius;

      // Puddles fill up under the rain (and dry up after it), drawn before anything that falls
      EnvPuddles.render(world, matrices, consumers, type, isRain(type), type == STORM, MathHelper.clamp(envRate(), 1, 100) / 100.0F,
         camX, camY, camZ, around.x, around.y, around.z, dt, time);
      if (type == LIGHTNING) return;

      spawnAcc += rate(type) * dt;
      while (spawnAcc >= 1.0F) {
         spawnAcc -= 1.0F;
         int slot = freeSlot();
         if (slot < 0) {
            spawnAcc = 0.0F;
            break;
         }
         ALIVE[slot] = spawn(slot, type, around, world, false);
      }

      // Simulate
      float shift = (float)Math.sqrt(shiftX * shiftX + shiftZ * shiftZ);
      float keep = radius * 1.3F;
      for (int i = 0; i < MAX; i++) {
         if (!ALIVE[i]) continue;
         if (!step(i, type, world, dt)) {
            ALIVE[i] = false;
            continue;
         }
         double dx = X[i] - around.x, dz = Z[i] - around.z;
         double d2 = dx * dx + dz * dz;
         // Past the edge: gone once it drifts away, or once it is far even upwind
         if (d2 > keep * keep && (dx * VX[i] + dz * VZ[i] > 0.0 || d2 > (keep + shift + 3.0F) * (keep + shift + 3.0F)) || Y[i] < around.y - 24 || Y[i] > around.y + 40) {
            ALIVE[i] = false;
         }
      }

      // Draw, one texture at a time
      Quaternionf camRot = camera.getRotation();
      for (int tex : PASSES[type]) {
         for (int i = 0; i < MAX; i++) {
            if (ALIVE[i] && texOf(type, i) == tex) draw(i, type, tex, world, matrices, consumers, camRot);
         }
      }
   }

   private static int texOf(int type, int i) {
      return switch (type) {
         case MONEY -> KIND[i] == 1 ? T_COIN : T_BILL;
         case SAKURA -> KIND[i] == 0 ? T_PETAL : T_BLOSSOM;
         case AUTUMN -> KIND[i] == 0 ? T_MAPLE : KIND[i] == 1 ? T_OAK : T_BIRCH;
         case SNOW, BLIZZARD -> KIND[i] == 1 ? T_CRYSTAL : T_FLAKE;
         case RAIN, STORM -> LANDED[i] > 0.0F ? T_RING : T_DROP;
         case EMBERS -> KIND[i] == 0 ? T_GLOW : T_FLAKE;
         default -> T_GLOW;
      };
   }

   private static void draw(int i, int type, int tex, ClientWorld world, MatrixStack matrices, VertexConsumerProvider consumers, Quaternionf camRot) {
      float radius = radiusNow;
      double dx = X[i] - aroundX, dz = Z[i] - aroundZ;
      float r2 = radius * radius;
      float edge = (float)MathHelper.clamp((r2 * 1.3F - (dx * dx + dz * dz)) / (r2 * 0.4F), 0.0, 1.0);
      float fade = 1.0F;
      if (LANDED[i] > 0.0F) {
         float rest = rest(type), out = isRain(type) ? rest : Math.min(1.5F, rest * 0.4F);
         fade = MathHelper.clamp((rest - LANDED[i]) / out, 0.0F, 1.0F);
      }
      // Fade out pieces that drift right past the camera so they never fill the screen.
      double cx = X[i] - camX, cy = Y[i] - camY, cz = Z[i] - camZ;
      // Rain streaks are long, so they fade out further away (a streak right at the lens looks like a thick bar).
      double dist = Math.sqrt(cx * cx + cy * cy + cz * cz);
      float near = tex == T_DROP ? (float)MathHelper.clamp((dist - 1.5) / 2.0, 0.0, 1.0) : (float)MathHelper.clamp((dist - 0.6) / 0.9, 0.0, 1.0);
      float alpha = fade * edge * near;
      if (alpha <= 0.02F) return;
      boolean glow = tex == T_GLOW;
      int light;
      if (glow) {
         light = FULL_BRIGHT;
      } else {
         POS.set(MathHelper.floor(X[i]), MathHelper.floor(Y[i]), MathHelper.floor(Z[i]));
         light = WorldRenderer.getLightmapCoordinates(world, POS);
      }

      if (tex == T_DROP) {
         streak(consumers, matrices, cx, cy, cz, VX[i], VY[i], VZ[i], SIZE[i], 0.028F, 0xD0E0FF, alpha * (type == STORM ? 0.75F : 0.65F), light);
         return;
      }

      matrices.push();
      matrices.translate(cx, cy, cz);
      switch (tex) {
         case T_RING -> {
            // Splash: a flat ring spreading out
            float t = LANDED[i] / rest(type);
            float s = 0.04F + t * 0.22F;
            matrices.multiply(Q.rotationX((float)Math.PI / 2));
            quad(consumers, TEX[T_RING], matrices, s, s, 0xDCE8FF, alpha * 0.85F, light);
         }
         case T_GLOW -> {
            matrices.multiply(camRot);
            float a, s = SIZE[i];
            int rgb = COLOR[i];
            if (type == FIREFLIES) {
               // Slow blinks: mostly dark, then a soft pulse
               float b = (float)Math.sin(PHASE[i] * FREQ[i] + i * 1.3F);
               float pulse = (float)Math.pow(MathHelper.clamp((b - 0.15F) / 0.85F, 0.0F, 1.0F), 1.5);
               float life = Math.min(1.0F, AGE[i]) * MathHelper.clamp((LIFE[i] - AGE[i]) / 1.5F, 0.0F, 1.0F);
               a = (0.07F + 0.93F * pulse) * life * (0.55F + 0.45F * nightNow);
               s *= 0.8F + 0.4F * pulse;
            } else {
               // Ember: flickers and cools from yellow to deep red
               float cool = AGE[i] / LIFE[i];
               float flicker = 0.7F + 0.3F * (float)Math.sin(PHASE[i] * 23.0F + i * 3.0F);
               a = flicker * (1.0F - cool * cool) * Math.min(1.0F, AGE[i] * 4.0F + 0.2F);
               rgb = mixRgb(rgb, 0xB02008, cool * 0.8F);
            }
            a *= alpha;
            if (a > 0.01F) {
               glowQuad(consumers, matrices, s * 5.0F, rgb, a * 0.45F);
               glowQuad(consumers, matrices, s * 1.6F, mixRgb(rgb, 0xFFFFFF, 0.6F), a);
            }
         }
         case T_FLAKE, T_CRYSTAL -> {
            if (LANDED[i] > 0.0F) {
               matrices.multiply(Q.rotationY(RY[i]).rotateX((float)Math.PI / 2));
            } else {
               matrices.multiply(camRot);
               if (tex == T_CRYSTAL) matrices.multiply(Q.rotationZ(RZ[i]));
            }
            float a = alpha * (type == EMBERS ? 0.85F : 1.0F);
            quad(consumers, TEX[tex], matrices, SIZE[i], SIZE[i], COLOR[i], a, light);
         }
         default -> {
            if (LANDED[i] > 0.0F) {
               // Lie flat once on the ground
               matrices.multiply(Q.rotationY(RY[i]).rotateX((float)Math.PI / 2));
            } else {
               matrices.multiply(Q.rotationXYZ(RX[i], RY[i], RZ[i]));
            }
            float hw = SIZE[i], hh = SIZE[i];
            switch (tex) {
               case T_BILL -> hh = hw * EnvTextures.BILL_ASPECT;
               case T_PETAL -> hh = hw * 1.25F;
               case T_OAK -> hh = hw * 1.33F;
               case T_BIRCH -> hh = hw * 1.2F;
               default -> {
               }
            }
            quad(consumers, TEX[tex], matrices, hw, hh, COLOR[i], alpha, light);
         }
      }
      matrices.pop();
   }

   private static int mixRgb(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   // ---- sounds ----

   private static float soundTimer;

   /** Soft rain on the ground (muffled under a roof), fire crackle for Embers and firefly chirps at night. */
   private static void sounds(int type, ClientWorld world, PlayerEntity player, Vec3d around, float dt) {
      if (!VoidCyanClient.worldEnvSounds || dt <= 0.0F) return;
      soundTimer -= dt;
      if (soundTimer > 0.0F) return;
      float amount = 0.6F + MathHelper.clamp(envRate(), 1, 100) / 100.0F * 0.6F;
      switch (type) {
         case RAIN, STORM -> {
            soundTimer = 0.25F + RNG.nextFloat() * 0.2F;
            double x = around.x + (RNG.nextDouble() - 0.5) * 10.0, z = around.z + (RNG.nextDouble() - 0.5) * 10.0;
            float vol = (type == STORM ? 0.3F : 0.2F) * amount;
            if (!world.isSkyVisible(BlockPos.ofFloored(player.getEyePos()))) {
               world.playSoundClient(x, around.y + 3.0, z, SoundEvents.WEATHER_RAIN_ABOVE, SoundCategory.WEATHER, vol * 0.5F, 0.5F, false);
            } else {
               world.playSoundClient(x, around.y, z, SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER, vol, 1.0F, false);
            }
         }
         case FIREFLIES -> {
            soundTimer = 3.0F + RNG.nextFloat() * 6.0F;
            if (nightNow < 0.5F) return;
            int start = RNG.nextInt(MAX);
            for (int k = 0; k < MAX; k++) {
               int i = (start + k) % MAX;
               if (ALIVE[i]) {
                  world.playSoundClient(X[i], Y[i], Z[i], SoundEvents.BLOCK_FIREFLY_BUSH_IDLE, SoundCategory.AMBIENT, 0.5F, 0.9F + RNG.nextFloat() * 0.3F, false);
                  break;
               }
            }
         }
         case EMBERS -> {
            soundTimer = 2.5F + RNG.nextFloat() * 4.0F;
            double x = around.x + (RNG.nextDouble() - 0.5) * 8.0, z = around.z + (RNG.nextDouble() - 0.5) * 8.0;
            world.playSoundClient(x, around.y, z, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.AMBIENT, 0.5F * amount, 0.8F + RNG.nextFloat() * 0.4F, false);
            if (RNG.nextFloat() < 0.35F) world.playSoundClient(x, around.y, z, SoundEvents.BLOCK_LAVA_POP, SoundCategory.AMBIENT, 0.15F, 0.9F + RNG.nextFloat() * 0.3F, false);
         }
         default -> soundTimer = 1.0F;
      }
   }

   // ---- lightning ----

   private static float nextStrike = 1.0F;

   /**
    * Client-only lightning drawn with the hit-effect bolt at sky scale: the server never hears about it,
    * so nothing burns or takes damage.
    */
   private static void strikes(ClientWorld world, Vec3d around, float dt, float perSecond) {
      nextStrike -= dt;
      if (nextStrike > 0.0F) return;
      nextStrike = (0.4F + RNG.nextFloat() * 1.2F) / perSecond;
      float radius = Math.max(8.0F, VoidCyanClient.worldEnvRadius * 2.5F);
      double ang = RNG.nextDouble() * Math.PI * 2;
      double dist = 6.0 + RNG.nextDouble() * (radius - 6.0);
      double x = around.x + Math.cos(ang) * dist, z = around.z + Math.sin(ang) * dist;
      double y = around.y + 12;
      // Climb out of terrain first (hills, mountains), then drop to the ground
      for (int k = 0; k < 48 && solid(world, x, y, z); k++) y += 1.0;
      for (int k = 0; k < 40 && !solid(world, x, y - 1, z); k++) y -= 1.0;
      double ground = Math.floor(y);
      // The hit-effect bolt at real scale: 60-90 blocks tall, plus vanilla thunder and the sky flash.
      com.voidcyan.client.CritBillboardFX.skyLightning(x, ground, z, 0xFF9CC8FF, 60.0 + RNG.nextDouble() * 30.0);
      world.setLightningTicksLeft(2);
      EnvPuddles.flash();
      if (VoidCyanClient.worldEnvSounds) {
         world.playSoundClient(x, ground, z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 10000.0F, 0.8F + RNG.nextFloat() * 0.2F, false);
         world.playSoundClient(x, ground, z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.WEATHER, 2.0F, 0.5F + RNG.nextFloat() * 0.2F, false);
      }
   }

   // ---- fog and sky mood ----

   /** Auto fog per type: distance (0 = keep the normal distance and only tint), color, and how strongly it tints. */
   private static final float[] FOG_DIST = {0, 0, 72, 0, 110, 90, 44, 22, 0, 70};
   private static final int[] FOG_COLOR = {0xF3E3A0, 0xF6C9DA, 0x8E99A6, 0xE5B27A, 0xDCE6EF, 0x5A6372, 0x4B5563, 0xE4ECF3, 0x2A3A55, 0x6B3B26};
   private static final float[] FOG_TINT = {0.25F, 0.35F, 0.85F, 0.3F, 0.7F, 0.7F, 0.9F, 0.95F, 0.2F, 0.6F};
   private static final float NO_FOG = (float)Math.log(4096.0);
   private static float fogAmt, fogLogDist = NO_FOG, fogR = 1.0F, fogG = 1.0F, fogB = 1.0F, fogTint, fogStart = 0.2F, fogSky = 2.0F;
   private static boolean fogCustom;
   private static long fogNanos;

   /** Eases the fog toward the selected type's look (about two seconds), or away when off (type -1). */
   private static void updateFog(int type) {
      long now = System.nanoTime();
      float dt = fogNanos == 0L ? 0.0F : Math.min(0.1F, (now - fogNanos) / 1.0E9F);
      fogNanos = now;
      int mode = MathHelper.clamp(VoidCyanClient.worldEnvFogMode, 0, 2);
      boolean on = type >= 0 && mode != 0;
      float k = Math.min(1.0F, dt * 1.6F);
      fogAmt += ((on ? 1.0F : 0.0F) - fogAmt) * k;
      if (!on) return;
      boolean custom = mode == 2;
      float dist, tint, start, sky;
      int col;
      if (custom) {
         dist = VoidCyanClient.worldEnvFogRadius;
         col = VoidCyanClient.worldEnvFogColor;
         tint = 1.0F;
         start = 0.2F;
         sky = 2.0F;
      } else {
         dist = FOG_DIST[type];
         col = FOG_COLOR[type];
         tint = FOG_TINT[type];
         start = type == BLIZZARD || type == STORM ? 0.02F : 0.08F;
         // Rain, storms and lightning: an overcast sky
         sky = isRain(type) || type == LIGHTNING ? 0.6F : isSnow(type) ? 1.0F : 1.5F;
      }
      float logD = (float)Math.log(dist > 0.0F ? dist : 4096.0F);
      // Starting from no fog: take the new look at once, the amount fades it in
      if (fogAmt < 0.05F || custom != fogCustom) k = 1.0F;
      fogCustom = custom;
      fogLogDist += (logD - fogLogDist) * k;
      fogR += ((col >> 16 & 255) / 255.0F - fogR) * k;
      fogG += ((col >> 8 & 255) / 255.0F - fogG) * k;
      fogB += ((col & 255) / 255.0F - fogB) * k;
      fogTint += (tint - fogTint) * k;
      fogStart += (start - fogStart) * k;
      fogSky += (sky - fogSky) * k;
   }

   public static boolean fogActive() {
      return fogAmt > 0.002F;
   }

   /** Fog distances (idx: 0/2 start, 1/3/5 end, 4 sky end) with the environment's fog blended in. */
   public static float fogDistance(int idx, float value) {
      if (fogAmt <= 0.002F) return value;
      float d = (float)Math.exp(fogLogDist);
      float target = switch (idx) {
         case 0, 2 -> d * fogStart;
         case 1, 3, 5 -> d;
         case 4 -> d * fogSky;
         default -> value;
      };
      // Auto only ever brings the fog closer; Custom sets it outright
      if (!fogCustom) target = Math.min(value, target);
      return value + (target - value) * fogAmt;
   }

   /** The fog (and sky clear) color with the environment's color blended in. */
   public static Vector4f fogColor(Vector4f vanilla) {
      Vector4f out = blendFog(vanilla);
      // Puddles mirror the horizon color
      EnvPuddles.setSky(out.x, out.y, out.z);
      return out;
   }

   private static Vector4f blendFog(Vector4f vanilla) {
      if (fogAmt <= 0.002F) return vanilla;
      float r = fogR, g = fogG, b = fogB;
      if (!fogCustom) {
         // Follow the normal fog's day/night and cave darkness so a white blizzard does not glow at night
         float lum = vanilla.x * 0.3F + vanilla.y * 0.59F + vanilla.z * 0.11F;
         float f = MathHelper.clamp(lum / 0.72F, 0.12F, 1.0F);
         r *= f;
         g *= f;
         b *= f;
      }
      float t = fogAmt * fogTint;
      return new Vector4f(vanilla.x + (r - vanilla.x) * t, vanilla.y + (g - vanilla.y) * t, vanilla.z + (b - vanilla.z) * t, vanilla.w);
   }

   // ---- drawing ----

   /**
    * Double-sided quad centered on the origin, on the text layer: lit by the world's light like everything else,
    * but without the side shading entity layers add (which made pieces seen from below look dark).
    */
   private static void quad(VertexConsumerProvider consumers, Identifier tex, MatrixStack matrices, float hw, float hh, int rgb, float alpha, int light) {
      VertexConsumer vc = consumers.getBuffer(RenderLayers.text(tex));
      MatrixStack.Entry e = matrices.peek();
      int color = (int)(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | rgb & 0xFFFFFF;
      vc.vertex(e, -hw, -hh, 0.0F).color(color).texture(0.0F, 1.0F).light(light);
      vc.vertex(e, hw, -hh, 0.0F).color(color).texture(1.0F, 1.0F).light(light);
      vc.vertex(e, hw, hh, 0.0F).color(color).texture(1.0F, 0.0F).light(light);
      vc.vertex(e, -hw, hh, 0.0F).color(color).texture(0.0F, 0.0F).light(light);
      // Back face (reverse winding) so it shows from both sides with culling.
      vc.vertex(e, -hw, hh, 0.0F).color(color).texture(0.0F, 0.0F).light(light);
      vc.vertex(e, hw, hh, 0.0F).color(color).texture(1.0F, 0.0F).light(light);
      vc.vertex(e, hw, -hh, 0.0F).color(color).texture(1.0F, 1.0F).light(light);
      vc.vertex(e, -hw, -hh, 0.0F).color(color).texture(0.0F, 1.0F).light(light);
   }

   /**
    * Glow sprite (fireflies, embers) on the eyes layer: always full bright, no depth write and no alpha cut-off,
    * so the halo fades all the way out instead of ending in a hard ring.
    */
   private static void glowQuad(VertexConsumerProvider consumers, MatrixStack matrices, float h, int rgb, float alpha) {
      VertexConsumer vc = consumers.getBuffer(RenderLayers.eyes(TEX[T_GLOW]));
      MatrixStack.Entry e = matrices.peek();
      int color = (int)(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | rgb & 0xFFFFFF;
      glowVertex(vc, e, -h, -h, color, 0.0F, 1.0F);
      glowVertex(vc, e, h, -h, color, 1.0F, 1.0F);
      glowVertex(vc, e, h, h, color, 1.0F, 0.0F);
      glowVertex(vc, e, -h, h, color, 0.0F, 0.0F);
      glowVertex(vc, e, -h, h, color, 0.0F, 0.0F);
      glowVertex(vc, e, h, h, color, 1.0F, 0.0F);
      glowVertex(vc, e, h, -h, color, 1.0F, 1.0F);
      glowVertex(vc, e, -h, -h, color, 0.0F, 1.0F);
   }

   private static void glowVertex(VertexConsumer vc, MatrixStack.Entry e, float x, float y, int color, float u, float v) {
      vc.vertex(e, x, y, 0.0F).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(FULL_BRIGHT).normal(e, 0.0F, 0.0F, 1.0F);
   }

   /** A rain streak along its velocity, turned to face the camera (so slanted rain looks slanted from every side). */
   private static void streak(VertexConsumerProvider consumers, MatrixStack matrices, double cx, double cy, double cz, float vx, float vy, float vz, float halfLen, float halfW, int rgb, float alpha, int light) {
      float len = (float)Math.sqrt(vx * vx + vy * vy + vz * vz);
      if (len < 1.0E-4F) return;
      float ax = vx / len, ay = vy / len, az = vz / len;
      // Side vector: across the streak and across the view
      float tx = (float)-cx, ty = (float)-cy, tz = (float)-cz;
      float sx = ay * tz - az * ty, sy = az * tx - ax * tz, sz = ax * ty - ay * tx;
      float sl = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (sl < 1.0E-4F) return;
      sx = sx / sl * halfW;
      sy = sy / sl * halfW;
      sz = sz / sl * halfW;
      ax *= halfLen;
      ay *= halfLen;
      az *= halfLen;
      // The head sits on the drop and the tail trails behind it, so a streak never pokes through the ground or water.
      float px = (float)cx - ax, py = (float)cy - ay, pz = (float)cz - az;
      VertexConsumer vc = consumers.getBuffer(RenderLayers.text(TEX[T_DROP]));
      MatrixStack.Entry e = matrices.peek();
      int color = (int)(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | rgb & 0xFFFFFF;
      // Head (bright end of the texture) leads, tail trails
      vc.vertex(e, px + ax - sx, py + ay - sy, pz + az - sz).color(color).texture(0.0F, 1.0F).light(light);
      vc.vertex(e, px + ax + sx, py + ay + sy, pz + az + sz).color(color).texture(1.0F, 1.0F).light(light);
      vc.vertex(e, px - ax + sx, py - ay + sy, pz - az + sz).color(color).texture(1.0F, 0.0F).light(light);
      vc.vertex(e, px - ax - sx, py - ay - sy, pz - az - sz).color(color).texture(0.0F, 0.0F).light(light);
      vc.vertex(e, px - ax - sx, py - ay - sy, pz - az - sz).color(color).texture(0.0F, 0.0F).light(light);
      vc.vertex(e, px - ax + sx, py - ay + sy, pz - az + sz).color(color).texture(1.0F, 0.0F).light(light);
      vc.vertex(e, px + ax + sx, py + ay + sy, pz + az + sz).color(color).texture(1.0F, 1.0F).light(light);
      vc.vertex(e, px + ax - sx, py + ay - sy, pz + az - sz).color(color).texture(0.0F, 1.0F).light(light);
   }
}
