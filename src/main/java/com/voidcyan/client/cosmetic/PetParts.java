package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Pet companions: little pixel-cube animals and figures (see Voxels) that follow their player. Pet space: pixels,
 * y down with the feet at 0, -z where the pet faces. Walkers trot beside you on the ground and hop when moving;
 * flyers float by your shoulder. Wings flap, the Shulker Box lid lifts now and then to show who's inside.
 */
final class PetParts {
   /** Companion styles from here on are pets (the ones before are the glowing shapes). */
   static final int FIRST = 4;
   /** Pets from here on are built by MorePets. */
   static final int BASE = 29;
   static final String[] NAMES = concat(new String[]{"Mini Miner", "Pig King", "Turtle", "Sheep", "Shulker Box", "Lil Angel", "Lil Demon", "Mini Creeper", "Bee", "Axolotl",
      "Slime", "Fox", "Panda", "Frog", "Dog", "Cat", "Blub", "Will-o'-Wisp", "Owl", "Bat", "Space Bean", "Fat Worm", "Mini Warden", "Baby Dragon", "Lil Cloud",
      "Tanuki", "Spider", "Lil Ghost", "Lil Pumpkin"}, MorePets.NAMES);

   static String[] concat(String[] a, String[] b) {
      String[] r = java.util.Arrays.copyOf(a, a.length + b.length);
      System.arraycopy(b, 0, r, a.length, b.length);
      return r;
   }
   private static final int STEVE = 0, PIG = 1, TURTLE = 2, SHEEP = 3, SHULKER = 4, ANGEL = 5, DEMON = 6, CREEPER = 7, BEE = 8, AXOLOTL = 9, SLIME = 10,
      FOX = 11, PANDA = 12, FROG = 13, DOG = 14, CAT = 15, BLUB = 16, WISP = 17, OWL = 18, BAT = 19, BEAN = 20, WORM = 21, WARDEN = 22, DRAGON = 23,
      CLOUD = 24, TANUKI = 25, SPIDER = 26, GHOST = 27, PUMPKIN = 28;

   /** Body, optional wing pair flapping around their pivots (flapSpeed 0 = the bee's buzz), optional lid that lifts. */
   record Model(List<float[]> body, List<float[]> wingL, List<float[]> wingR, float[] pivotL, float[] pivotR, boolean wingsFlapUp, float flapSpeed,
                List<float[]> lid, float scale, boolean flies) {
   }

   private static final Model[] MODELS = new Model[NAMES.length];

   private PetParts() {
   }

   static boolean flies(int pet) {
      if (pet >= BASE) return MorePets.flies(pet - BASE);
      return pet == SHULKER || pet == ANGEL || pet == DEMON || pet == BEE || pet == BLUB || pet == WISP || pet == OWL || pet == BAT || pet == DRAGON || pet == CLOUD || pet == GHOST;
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 5, y * 3, z + 9) < chance ? b : a;
   }

   private static int pick3(int x, int y, int z, int a, int b, int d) {
      float h = Voxels.hash(x * 7 + 1, y + 2, z * 3);
      return h < 0.4F ? a : h < 0.75F ? b : d;
   }

   private static List<float[]> mesh(Voxels v) {
      List<float[]> q = new ArrayList<>();
      v.mesh(q, null);
      return q;
   }

   static Model model(int pet) {
      if (MODELS[pet] == null) MODELS[pet] = build(pet);
      Model m = MODELS[pet];
      int style = FIRST + pet;
      if (!Tints.on || !Tints.has(Tints.PET, style)) return m;
      return new Model(Tints.quads(Tints.PET, style, m.body()), tint(style, m.wingL()), tint(style, m.wingR()), m.pivotL(), m.pivotR(), m.wingsFlapUp(),
         m.flapSpeed(), tint(style, m.lid()), m.scale(), m.flies());
   }

   private static List<float[]> tint(int style, List<float[]> raw) {
      return raw == null ? null : Tints.quads(Tints.PET, style, raw);
   }

   private static Model build(int pet) {
      if (pet >= BASE) return MorePets.build(pet - BASE);
      Voxels b = new Voxels();
      Voxels wl = null, wr = null, lid = null;
      float[] pl = null, pr = null;
      boolean flapUp = false;
      float flapSpeed = 0.0F;
      float scale = 0.7F;
      switch (pet) {
         case STEVE -> {
            // Big-headed miner: teal shirt, blue jeans, brown hair and beard
            for (int x : new int[]{-2, 0}) b.box(x, -4, -1, x + 2, 0, 1, (xx, y, z, t) -> y == -1 ? 0xFF4A4A54 : pick(xx, y, z, 0xFF3A3AA8, 0xFF3232A0, 0.3F));
            b.box(-2, -9, -1, 2, -4, 1, (x, y, z, t) -> pick(x, y, z, 0xFF00AFAF, 0xFF009C9C, 0.3F));
            for (int x : new int[]{-3, 2}) b.box(x, -9, -1, x + 1, -4, 1, (xx, y, z, t) -> y <= -8 ? 0xFF00AFAF : 0xFFB8875F);
            b.box(-3, -15, -3, 3, -9, 3, (x, y, z, t) -> {
               if (y == -15 || z == 2 || y == -14 && (x == -3 || x == 2 || z >= 0)) return 0xFF3A2814;
               if (z == -3) {
                  if (y == -12) return x == -2 || x == 1 ? 0xFFFFFFFF : x == -1 || x == 0 ? 0xFF4A3A9A : 0xFFB8875F;
                  if (y == -11 && (x == -1 || x == 0)) return 0xFF8A5A3A;
                  if (y == -10 && x >= -2 && x <= 1) return 0xFF5A3A24;
               }
               return pick(x, y, z, 0xFFB8875F, 0xFFAA7A54, 0.25F);
            });
         }
         case PIG -> {
            // Pig King: a pig in a jeweled gold crown
            for (int x : new int[]{-3, 1}) for (int z : new int[]{-4, 2}) b.box(x, -3, z, x + 2, 0, z + 2, c(0xFFE8949C));
            b.box(-4, -9, -5, 4, -3, 5, (x, y, z, t) -> pick(x, y, z, 0xFFF4A8B0, 0xFFEC9CA6, 0.3F));
            b.box(-3, -12, -10, 3, -5, -5, (x, y, z, t) -> {
               if (z == -10 && y == -10) return x == -3 || x == 2 ? 0xFFFFFFFF : x == -2 || x == 1 ? 0xFF141414 : 0xFFF4A8B0;
               return pick(x, y, z, 0xFFF4A8B0, 0xFFEC9CA6, 0.3F);
            });
            b.box(-2, -8, -11, 2, -6, -10, (x, y, z, t) -> y == -7 && (x == -2 || x == 1) ? 0xFF8A4A52 : 0xFFF8C0C8);
            b.box(-3, -13, -10, 3, -12, -5, (x, y, z, t) -> x == -3 || x == 2 || z == -10 || z == -6 ? 0xFFFFC830 : 0);
            for (int[] p : new int[][]{{-3, -10}, {2, -10}, {-3, -6}, {2, -6}, {0, -10}, {-3, -8}, {2, -8}, {0, -6}}) b.set(p[0], -14, p[1], 0xFFFFD866);
            b.set(-1, -13, -10, 0xFFE0182A);
            b.set(-3, -13, -8, 0xFF2A6AE0);
            b.set(2, -13, -8, 0xFF2A6AE0);
         }
         case TURTLE -> {
            // Turtle: patterned green shell, light green head, flippers and tail
            scale = 0.65F;
            b.box(-5, -6, -5, 5, -2, 5, (x, y, z, t) -> y == -2 ? 0xFF3A6A2A : pick3(x, y, z, 0xFF4A8A3A, 0xFF5A9A42, 0xFF3E7A30));
            b.box(-4, -7, -4, 4, -6, 4, (x, y, z, t) -> (Math.floorMod(x, 3) == 0) ^ (Math.floorMod(z, 3) == 0) ? 0xFF6AAA4A : 0xFF4A8A3A);
            b.box(-2, -5, -8, 2, -2, -5, (x, y, z, t) -> z == -8 && y == -4 && (x == -2 || x == 1) ? 0xFF141414 : pick(x, y, z, 0xFF8AC86A, 0xFF7AB85A, 0.3F));
            for (int[] f : new int[][]{{-7, -4}, {5, -4}, {-7, 2}, {5, 2}}) b.box(f[0], -3, f[1], f[0] + 2, -1, f[1] + 3, c(0xFF7AB85A));
            b.box(-1, -3, 5, 1, -2, 7, c(0xFF7AB85A));
         }
         case SHEEP -> {
            // Sheep: fluffy wool, pale face and legs, pink nose
            scale = 0.65F;
            for (int x : new int[]{-3, 1}) for (int z : new int[]{-4, 2}) b.box(x, -4, z, x + 2, 0, z + 2, c(0xFFE0C0A0));
            b.box(-4, -11, -6, 4, -4, 6, (x, y, z, t) -> pick3(x, y, z, 0xFFF0F0F0, 0xFFE2E2E2, 0xFFFAFAFA));
            b.box(-3, -13, -10, 3, -7, -5, (x, y, z, t) -> {
               if (y <= -12) return pick3(x, y, z, 0xFFF0F0F0, 0xFFE2E2E2, 0xFFFAFAFA);
               if (z == -10 && y == -10) return x == -3 || x == 2 ? 0xFFFFFFFF : x == -2 || x == 1 ? 0xFF141414 : 0xFFE8CCB0;
               if (z == -10 && y == -8 && (x == -1 || x == 0)) return 0xFFE8A0A8;
               return 0xFFE8CCB0;
            });
         }
         case SHULKER -> {
            // Shulker Box: the base, a lid that lifts, and a yellow shulker peeking out
            scale = 0.6F;
            b.box(-4, -4, -4, 4, 0, 4, (x, y, z, t) -> y == -1 || (x == -4 || x == 3) && (z == -4 || z == 3) ? 0xFF6E3E80 : pick(x, y, z, 0xFF8E5A9E, 0xFF845294, 0.3F));
            b.box(-2, -7, -2, 2, -3, 2, (x, y, z, t) -> z == -2 && y == -5 && (x == -2 || x == 1) ? 0xFF141414 : pick(x, y, z, 0xFFE8D060, 0xFFD8C050, 0.3F));
            lid = new Voxels();
            lid.box(-4, -8, -4, 4, -4, 4, (x, y, z, t) -> y == -5 || (x == -4 || x == 3) && (z == -4 || z == 3) ? 0xFF7A4A8C : pick(x, y, z, 0xFF9E6AAE, 0xFF9460A4, 0.3F));
         }
         case ANGEL, DEMON -> {
            boolean angel = pet == ANGEL;
            scale = 0.6F;
            int skin = angel ? 0xFFF0C8A0 : 0xFFC83A3A, robe = angel ? 0xFFF6F6FA : 0xFF2A1A20, trim = angel ? 0xFFE8C040 : 0xFF6A1020;
            b.box(-2, -7, -1, 2, 0, 1, (x, y, z, t) -> y == -1 ? trim : pick(x, y, z, robe, robe - 0x0A0A0A, 0.3F));
            for (int x : new int[]{-3, 2}) b.box(x, -7, -1, x + 1, -3, 1, (xx, y, z, t) -> y >= -4 ? skin : robe);
            b.box(-3, -13, -3, 3, -7, 3, (x, y, z, t) -> {
               if (angel && (y == -13 || z == 2 || y == -12 && (x == -3 || x == 2))) return 0xFFF8D860;
               if (!angel && (y == -13 || z == 2)) return 0xFF1A0A0A;
               if (z == -3 && y == -10 && (x == -2 || x == 1)) return angel ? 0xFF3A6AE0 : 0xFEFFD24A;
               if (z == -3 && y == -9 && (x == -3 || x == 2)) return angel ? 0xFFF4A0A8 : 0xFFE05050;
               return skin;
            });
            if (angel) {
               // Halo
               b.box(-3, -15, -3, 3, -14, 3, (x, y, z, t) -> x == -3 || x == 2 || z == -3 || z == 2 ? 0xFEFFE070 : 0);
            } else {
               // Horns, a spaded tail and a little pitchfork
               b.set(-3, -14, -1, 0xFF1A1A1A);
               b.set(-3, -15, 0, 0xFF2A2A2A);
               b.set(2, -14, -1, 0xFF1A1A1A);
               b.set(2, -15, 0, 0xFF2A2A2A);
               int[][] tail = {{0, -2, 1}, {0, -1, 2}, {0, -1, 3}, {0, -2, 4}, {0, -3, 4}};
               for (int[] p : tail) b.set(p[0], p[1], p[2], 0xFF8A1020);
               b.box(-1, -5, 4, 2, -3, 5, c(0xFFB01828));
               b.box(3, -11, -1, 4, -2, 0, c(0xFF5A5A62));
               for (int x : new int[]{2, 3, 4}) b.set(x, -12, -1, 0xFF8A8A92);
            }
            wl = new Voxels();
            wr = new Voxels();
            int wingA = angel ? 0xFFF8F8FF : 0xFF6A1020, wingB = angel ? 0xFFE2E8F2 : 0xFF4A0A16;
            wl.box(-7, -10, 1, -2, -5, 2, (x, y, z, t) -> (x == -7 && (y == -10 || y == -6)) || x <= -6 && y == -5 ? 0 : pick(x, y, z, wingA, wingB, x < -4 ? 0.5F : 0.2F));
            wr.box(2, -10, 1, 7, -5, 2, (x, y, z, t) -> (x == 6 && (y == -10 || y == -6)) || x >= 5 && y == -5 ? 0 : pick(x, y, z, wingA, wingB, x > 3 ? 0.5F : 0.2F));
            pl = new float[]{-2.0F, -8.0F, 1.5F};
            pr = new float[]{2.0F, -8.0F, 1.5F};
         }
         case CREEPER -> {
            // Mini Creeper: mottled green, the face
            int[] g = {0xFF4AB84A, 0xFF3A9A3A, 0xFF6AD06A};
            for (int x : new int[]{-2, 0}) for (int z : new int[]{-3, 1}) b.box(x, -2, z, x + 2, 0, z + 2, (xx, y, zz, t) -> pick3(xx, y, zz, g[0], g[1], g[2]));
            b.box(-2, -9, -1, 2, -2, 1, (x, y, z, t) -> pick3(x, y, z, g[0], g[1], g[2]));
            b.box(-3, -15, -3, 3, -9, 3, (x, y, z, t) -> {
               if (z == -3) {
                  if (y == -13 && (x == -2 || x == 1)) return 0xFF101010;
                  if ((y == -12 || y == -11 || y == -10) && (x == -1 || x == 0)) return 0xFF101010;
                  if ((y == -11 || y == -10) && (x == -2 || x == 1)) return 0xFF101010;
               }
               return pick3(x, y, z, g[0], g[1], g[2]);
            });
         }
         case BEE -> {
            // Bee: striped fuzzy body, antennae, stinger, see-through wings buzzing
            scale = 0.55F;
            b.box(-3, -8, -4, 3, -2, 5, (x, y, z, t) -> {
               if (z == -4) return y == -6 && (x == -3 || x == 2) ? 0xFF141414 : 0xFF3A2A18;
               return z == 0 || z == 1 || z == 3 ? 0xFF2A2018 : pick(x, y, z, 0xFFF2C028, 0xFFE8B420, 0.3F);
            });
            for (int x : new int[]{-2, 1}) {
               b.set(x, -9, -4, 0xFF141414);
               b.set(x, -10, -5, 0xFF141414);
            }
            b.set(-1, -5, 5, 0xFF8A8A92);
            for (int[] p : new int[][]{{-2, -1, -2}, {1, -1, -2}, {-2, -1, 1}, {1, -1, 1}}) b.set(p[0], p[1], p[2], 0xFF141414);
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-7, -9, -1, -3, -8, 3, (x, y, z, t) -> x == -7 && (z == -1 || z == 2) ? 0 : 0xFFE8F4FF);
            wr.box(3, -9, -1, 7, -8, 3, (x, y, z, t) -> x == 6 && (z == -1 || z == 2) ? 0 : 0xFFE8F4FF);
            pl = new float[]{-3.0F, -8.5F, 1.0F};
            pr = new float[]{3.0F, -8.5F, 1.0F};
            flapUp = true;
         }
         case AXOLOTL -> {
            // Axolotl: pink, a fin along the tail, frilly gills
            scale = 0.75F;
            b.box(-2, -4, -4, 2, -1, 5, (x, y, z, t) -> pick(x, y, z, 0xFFF4A0C0, 0xFFEC94B6, 0.3F));
            b.box(-1, -5, 5, 0, -1, 10, c(0xFFF8B8D0));
            b.box(-3, -5, -8, 3, -1, -4, (x, y, z, t) -> z == -8 && y == -3 && (x == -3 || x == 2) ? 0xFF141414 : pick(x, y, z, 0xFFF4A0C0, 0xFFEC94B6, 0.3F));
            for (int s : new int[]{-1, 1}) {
               int gx = s < 0 ? -4 : 3, gx2 = s < 0 ? -5 : 4;
               b.set(gx, -5, -6, 0xFFC84A80);
               b.set(gx2, -6, -6, 0xFFC84A80);
               b.set(gx, -3, -6, 0xFFC84A80);
               b.set(gx2, -3, -7, 0xFFC84A80);
               b.set(gx, -4, -5, 0xFFC84A80);
            }
            b.set(-1, -6, -6, 0xFFC84A80);
            b.set(0, -6, -6, 0xFFC84A80);
            for (int[] p : new int[][]{{-3, -3}, {2, -3}, {-3, 3}, {2, 3}}) b.set(p[0], -1, p[1], 0xFFE08AAA);
         }
         case SLIME -> {
            // Slime: a bouncy green cube with a little face
            scale = 0.6F;
            b.box(-4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               if (z == -4 && y == -6 && (x == -3 || x == 2)) return 0xFF1E3A1E;
               if (z == -4 && y == -3 && (x == -1 || x == 0)) return 0xFF2A5A2A;
               return pick3(x, y, z, 0xFF7AD06A, 0xFF6AC05A, 0xFF8ADC7A);
            });
         }
         case FOX -> {
            // Fox: orange with a white chest, snout and tail tip, black socks and ear tips
            for (int[] p : new int[][]{{-2, -3}, {1, -3}, {-2, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 1, 0, p[1] + 1, c(0xFF2A1A14));
            b.box(-2, -7, -4, 2, -3, 5, (x, y, z, t) -> y == -4 && x >= -1 && x <= 0 ? 0xFFF4EAE0 : pick(x, y, z, 0xFFE07A2A, 0xFFD06C22, 0.3F));
            b.box(-3, -9, -8, 3, -4, -4, (x, y, z, t) -> z == -8 && y == -7 && (x == -2 || x == 1) ? 0xFF141414 : pick(x, y, z, 0xFFE07A2A, 0xFFD06C22, 0.3F));
            b.box(-1, -6, -10, 1, -4, -8, (x, y, z, t) -> y == -6 && z == -10 ? 0xFF141414 : 0xFFF4EAE0);
            for (int x : new int[]{-3, 2}) {
               b.set(x, -10, -6, 0xFFE07A2A);
               b.set(x, -11, -6, 0xFF2A1A14);
            }
            b.box(-1, -7, 5, 1, -4, 10, (x, y, z, t) -> z >= 9 ? 0xFFF4EAE0 : pick(x, y, z, 0xFFE07A2A, 0xFFD06C22, 0.3F));
         }
         case PANDA -> {
            // Panda: white with black legs, shoulders, ears and eye patches
            scale = 0.6F;
            for (int x : new int[]{-4, 2}) for (int z : new int[]{-5, 3}) b.box(x, -3, z, x + 2, 0, z + 2, c(0xFF1E1E22));
            b.box(-4, -9, -6, 4, -3, 6, (x, y, z, t) -> z < -2 ? 0xFF1E1E22 : pick(x, y, z, 0xFFF2F2F2, 0xFFE6E6E6, 0.3F));
            b.box(-4, -11, -11, 4, -4, -6, (x, y, z, t) -> {
               if (z == -11 && (y == -8 || y == -7) && (x == -3 || x == -2 || x == 1 || x == 2)) return x == -2 && y == -8 || x == 1 && y == -8 ? 0xFFF2F2F2 : 0xFF1E1E22;
               return pick(x, y, z, 0xFFF2F2F2, 0xFFE6E6E6, 0.3F);
            });
            b.box(-1, -7, -12, 1, -5, -11, (x, y, z, t) -> y == -7 ? 0xFF1E1E22 : 0xFFF2F2F2);
            for (int x : new int[]{-4, -3, 2, 3}) b.set(x, -12, -8, 0xFF1E1E22);
         }
         case DOG -> {
            // Dog: a tan pup with a white chest and snout, floppy ears, a curled tail and a red collar with a gold tag
            for (int[] p : new int[][]{{-2, -3}, {1, -3}, {-2, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 1, 0, p[1] + 1, (x, y, z, t) -> y == -1 ? 0xFFF4EAE0 : 0xFFC8904A);
            b.box(-2, -7, -4, 2, -3, 5, (x, y, z, t) -> y == -3 && z < 2 ? 0xFFF4EAE0 : pick(x, y, z, 0xFFC8904A, 0xFFB88040, 0.3F));
            b.box(-3, -10, -8, 3, -5, -4, (x, y, z, t) -> z == -8 && y == -8 && (x == -2 || x == 1) ? 0xFF141414 : pick(x, y, z, 0xFFC8904A, 0xFFB88040, 0.3F));
            b.box(-1, -7, -10, 1, -5, -8, (x, y, z, t) -> y == -7 && z == -10 ? 0xFF141414 : 0xFFF4EAE0);
            for (int x : new int[]{-4, 3}) b.box(x, -10, -7, x + 1, -6, -5, c(0xFF8A5A2A));
            b.box(-3, -5, -5, 3, -4, -4, c(0xFFD02030));
            b.set(-1, -4, -5, 0xFFFFD24A);
            for (int[] p : new int[][]{{0, -7, 5}, {0, -8, 6}, {0, -9, 6}, {0, -10, 5}}) b.set(p[0], p[1], p[2], p[1] == -10 ? 0xFFF4EAE0 : 0xFFC8904A);
         }
         case CAT -> {
            // Cat: a gray tabby with green eyes, a pink nose, pointy ears and its tail up
            for (int[] p : new int[][]{{-2, -3}, {1, -3}, {-2, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 1, 0, p[1] + 1, c(0xFF8A8A92));
            b.box(-2, -6, -4, 2, -3, 5, (x, y, z, t) -> Math.floorMod(z, 3) == 0 ? 0xFF5A5A64 : pick(x, y, z, 0xFF9A9AA4, 0xFF8A8A94, 0.3F));
            b.box(-3, -9, -8, 3, -4, -4, (x, y, z, t) -> {
               if (z == -8 && y == -7 && (x == -2 || x == 1)) return 0xFF4AD04A;
               if (z == -8 && y == -6 && (x == -1 || x == 0)) return 0xFFF0A0B0;
               if (y == -9 && (x == -1 || x == 0)) return 0xFF5A5A64;
               return pick(x, y, z, 0xFF9A9AA4, 0xFF8A8A94, 0.3F);
            });
            for (int x : new int[]{-3, 2}) b.set(x, -10, -6, 0xFF7A7A84);
            for (int[] p : new int[][]{{0, -6, 5}, {0, -7, 6}, {0, -8, 6}, {0, -9, 6}, {0, -10, 6}, {0, -11, 5}}) b.set(p[0], p[1], p[2], p[1] <= -10 ? 0xFF5A5A64 : 0xFF9A9AA4);
         }
         case BLUB -> {
            // Blub: a round blue floating blob with big eyes, little fins and a tail fin
            scale = 0.6F;
            b.box(-4, -9, -4, 4, -1, 4, (x, y, z, t) -> {
               boolean ex = x == -4 || x == 3, ey = y == -9 || y == -2, ez = z == -4 || z == 3;
               if (ex && ey || ex && ez || ey && ez) return 0;
               if (z == -4 && y == -6 && (x == -3 || x == -2 || x == 1 || x == 2)) return x == -2 || x == 1 ? 0xFF141A2A : 0xFFFFFFFF;
               if (z == -4 && y == -4 && (x == -1 || x == 0)) return 0xFF1A3A6A;
               if (y >= -4) return 0xFF9AD8FF;
               return Voxels.hash(x, y, z) > 0.85F ? 0xFF7AC8FF : pick(x, y, z, 0xFF4AA0E8, 0xFF3A90D8, 0.35F);
            });
            for (int x : new int[]{-5, 4}) b.box(x, -6, -1, x + 1, -4, 2, c(0xFF2A78C8));
            b.box(-1, -7, 4, 1, -3, 6, (x, y, z, t) -> z == 5 && (y == -5) ? 0 : 0xFF2A78C8);
            b.box(-1, -10, -1, 1, -9, 1, c(0xFF2A78C8));
         }
         case WISP -> {
            // Will-o'-Wisp: a flickering spirit flame with a little face, glowing in the dark
            scale = 0.6F;
            b.box(-3, -6, -3, 3, 0, 3, (x, y, z, t) -> {
               if ((x == -3 || x == 2) && (z == -3 || z == 2) || y == -1 && (x == -3 || x == 2 || z == -3 || z == 2)) return 0;
               if (z == -3 && y == -4 && (x == -2 || x == 1)) return 0xFF143A5A;
               if (z == -3 && y == -2 && (x == -1 || x == 0)) return 0xFF143A5A;
               return 0xFE000000 | pick(x, y, z, 0xA0F0FF, 0x70DCFF, 0.4F);
            });
            b.box(-2, -9, -2, 2, -6, 2, (x, y, z, t) -> (x == -2 || x == 1) && (z == -2 || z == 1) ? 0 : 0xFE000000 | pick(x, y, z, 0x70DCFF, 0x40C0FF, 0.4F));
            b.box(-1, -11, -1, 1, -9, 1, (x, y, z, t) -> 0xFE000000 | (y == -11 ? 0xE0FFFF : 0x40C0FF));
            b.set(-1, -12, 0, 0xFEE0FFFF);
         }
         case OWL -> {
            // Owl: brown feathers, a cream belly, big yellow eyes, an orange beak, ear tufts and flapping wings
            scale = 0.6F;
            b.box(-3, -8, -3, 3, 0, 3, (x, y, z, t) -> z == -3 && y >= -6 && x >= -2 && x <= 1 ? (y % 2 == 0 ? 0xFFE8D8B8 : 0xFFD8C4A0)
               : pick(x, y, z, 0xFF8A5A30, 0xFF7A4E28, 0.35F));
            b.box(-3, -13, -3, 3, -8, 3, (x, y, z, t) -> {
               if (z == -3 && (y == -11 || y == -10) && (x == -3 || x == -2 || x == 1 || x == 2)) return (x == -2 || x == 1) && y == -10 ? 0xFF141414 : 0xFFFFD030;
               if (z == -3 && y == -9 && (x == -1 || x == 0)) return 0xFFE08A2A;
               return pick(x, y, z, 0xFF9A6A3A, 0xFF8A5A30, 0.35F);
            });
            b.set(-1, -9, -4, 0xFFE08A2A);
            b.set(0, -9, -4, 0xFFE08A2A);
            b.set(-3, -14, -2, 0xFF6A4220);
            b.set(2, -14, -2, 0xFF6A4220);
            for (int x : new int[]{-2, 1}) b.box(x, -1, -3, x + 1, 0, -2, c(0xFFE0A030));
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-5, -8, -2, -3, -1, 2, (x, y, z, t) -> y == -1 && x == -5 ? 0 : pick(x, y, z, 0xFF7A4E28, 0xFF6A4220, 0.4F));
            wr.box(3, -8, -2, 5, -1, 2, (x, y, z, t) -> y == -1 && x == 4 ? 0 : pick(x, y, z, 0xFF7A4E28, 0xFF6A4220, 0.4F));
            pl = new float[]{-3.0F, -8.0F, 0.0F};
            pr = new float[]{3.0F, -8.0F, 0.0F};
            flapUp = true;
            flapSpeed = 9.0F;
         }
         case BAT -> {
            // Bat: a small dark body with big ears and leathery wings beating fast
            scale = 0.6F;
            b.box(-2, -6, -2, 2, -1, 2, (x, y, z, t) -> pick(x, y, z, 0xFF4A3A30, 0xFF3A2C24, 0.35F));
            b.box(-2, -9, -2, 2, -6, 2, (x, y, z, t) -> z == -2 && y == -8 && (x == -2 || x == 1) ? 0xFFE03030 : pick(x, y, z, 0xFF5A4636, 0xFF4A3A30, 0.35F));
            for (int x : new int[]{-2, 1}) {
               b.set(x, -10, -1, 0xFF3A2C24);
               b.set(x, -11, -1, 0xFF3A2C24);
            }
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-8, -8, 0, -2, -3, 1, (x, y, z, t) -> y == -8 ? 0xFF2A1E18 : y >= -4 && Math.floorMod(x, 2) == 0 ? 0 : pick(x, y, z, 0xFF5A4030, 0xFF4A3426, 0.3F));
            wr.box(2, -8, 0, 8, -3, 1, (x, y, z, t) -> y == -8 ? 0xFF2A1E18 : y >= -4 && Math.floorMod(x, 2) == 1 ? 0 : pick(x, y, z, 0xFF5A4030, 0xFF4A3426, 0.3F));
            pl = new float[]{-2.0F, -7.0F, 0.5F};
            pr = new float[]{2.0F, -7.0F, 0.5F};
            flapUp = true;
            flapSpeed = 16.0F;
         }
         case BEAN -> {
            // Space Bean: a red bean-shaped spacesuit with a blue visor and a backpack
            b.box(-3, -10, -3, 3, -2, 3, (x, y, z, t) -> {
               if (y == -10 && (x == -3 || x == 2 || z == -3 || z == 2)) return 0;
               return pick(x, y, z, 0xFFC81C1C, 0xFFB01818, 0.3F);
            });
            for (int x : new int[]{-3, 1}) b.box(x, -2, -2, x + 2, 0, 2, c(0xFFA01414));
            b.box(-2, -9, -4, 3, -6, -3, (x, y, z, t) -> {
               if ((x == -2 || x == 2) && (y == -9 || y == -7)) return 0;
               return x == 1 && y == -8 ? 0xFFF4FCFF : y == -7 ? 0xFF6AA8C8 : 0xFF9AD8F0;
            });
            b.box(-2, -8, 3, 2, -3, 5, c(0xFF9A1414));
         }
         case WORM -> {
            // Fat Worm: a chubby lilac grub in banded segments with pastel patches, a white face and glowing pink whiskers
            scale = 0.55F;
            b.box(-4, -7, -5, 4, 0, 8, (x, y, z, t) -> {
               if ((x == -4 || x == 3) && y == -7) return 0;
               if (z == -1 || z == 3) return 0xFF7A5AC8;
               if (y == -7) return pick3(x, y, z, 0xFFA8F0F0, 0xFFF0B8E8, 0xFFC8B8F4);
               return pick(x, y, z, 0xFFB8A8E8, 0xFFA898DC, 0.3F);
            });
            b.box(-3, -6, -8, 3, -1, -5, (x, y, z, t) -> z == -8 && y == -2 && x >= -2 && x <= 1 ? 0xFF2A3040 : pick(x, y, z, 0xFFF2F2F2, 0xFFE4E4E8, 0.25F));
            int[][] hairs = {{-5, -6, -3}, {-6, -7, -3}, {4, -6, 0}, {5, -7, 0}, {-5, -5, 5}, {-6, -6, 6}, {4, -5, 6}, {5, -6, 7}, {-2, -8, 1}, {-2, -9, 2},
               {2, -8, 5}, {3, -9, 5}, {-4, -1, -6}, {-5, 0, -6}, {3, -1, 4}, {4, 0, 4}};
            for (int[] h : hairs) b.set(h[0], h[1], h[2], 0xFEFFB0F0);
         }
         case WARDEN -> {
            // Mini Warden: a dark teal brute with long arms, a glowing soul heart and tendrils that glow
            scale = 0.6F;
            for (int x : new int[]{-3, 1}) b.box(x, -4, -1, x + 2, 0, 1, (xx, y, z, t) -> pick(xx, y, z, 0xFF0E2A33, 0xFF12343E, 0.35F));
            b.box(-3, -10, -2, 3, -4, 2, (x, y, z, t) -> {
               if (z == -2 && (x == -1 || x == 0) && y >= -9 && y <= -7) return 0xFE30E8F0;
               if (z == -2 && (y == -8) && (x == -3 || x == 2)) return 0xFF2A6A74;
               return pick(x, y, z, 0xFF0E2A33, 0xFF1E4A54, 0.25F);
            });
            for (int x : new int[]{-5, 3}) b.box(x, -10, -1, x + 2, -3, 1, (xx, y, z, t) -> pick(xx, y, z, 0xFF12343E, 0xFF0E2A33, 0.35F));
            b.box(-3, -15, -3, 3, -10, 3, (x, y, z, t) -> z == -3 && y == -11 && x >= -2 && x <= 1 ? 0xFF061418 : pick(x, y, z, 0xFF0E2A33, 0xFF1E4A54, 0.25F));
            for (int s : new int[]{-1, 1}) {
               int x0 = s < 0 ? -4 : 3, x1 = s < 0 ? -5 : 4;
               b.set(x0, -14, 0, 0xFF1E5A64);
               b.set(x1, -15, 0, 0xFF1E5A64);
               b.set(x1, -16, 0, 0xFE30E8F0);
            }
         }
         case DRAGON -> {
            // Baby Dragon: green scales, a tan belly, yellow eyes, little horns, a spiked tail and flapping wings
            scale = 0.6F;
            for (int[] p : new int[][]{{-2, -2}, {1, -2}, {-2, 2}, {1, 2}}) b.box(p[0], -3, p[1], p[0] + 1, 0, p[1] + 1, c(0xFF2A6A3A));
            b.box(-2, -7, -4, 2, -3, 4, (x, y, z, t) -> y == -3 ? 0xFFD8C080 : pick(x, y, z, 0xFF3A8A4A, 0xFF2E7A40, 0.35F));
            b.box(-2, -10, -8, 2, -6, -4, (x, y, z, t) -> z == -8 && y == -9 && (x == -2 || x == 1) ? 0xFFFFD030 : pick(x, y, z, 0xFF3A8A4A, 0xFF2E7A40, 0.35F));
            b.box(-1, -8, -10, 1, -6, -8, (x, y, z, t) -> y == -8 && z == -10 ? 0xFF1A3A20 : 0xFF4A9A5A);
            for (int x : new int[]{-2, 1}) {
               b.set(x, -11, -5, 0xFFE8DCC0);
               b.set(x, -12, -4, 0xFFE8DCC0);
            }
            b.box(-1, -6, 4, 1, -4, 8, c(0xFF2E7A40));
            b.box(0, -5, 8, 1, -4, 11, c(0xFF2E7A40));
            for (int z = -3; z <= 7; z += 2) b.set(z < 4 ? -1 : 0, z < 4 ? -8 : -7, z, 0xFFE8DCC0);
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-8, -11, 0, -2, -6, 1, (x, y, z, t) -> y == -11 || x == -2 ? 0xFF1E5A2A : y >= -7 && x <= -6 ? 0 : pick(x, y, z, 0xFF6AB85A, 0xFF5AA84A, 0.3F));
            wr.box(2, -11, 0, 8, -6, 1, (x, y, z, t) -> y == -11 || x == 2 ? 0xFF1E5A2A : y >= -7 && x >= 6 ? 0 : pick(x, y, z, 0xFF6AB85A, 0xFF5AA84A, 0.3F));
            pl = new float[]{-2.0F, -7.0F, 0.5F};
            pr = new float[]{2.0F, -7.0F, 0.5F};
            flapUp = true;
            flapSpeed = 11.0F;
         }
         case CLOUD -> {
            // Lil Cloud: a puffy golden cloud you could ride, with a sleepy little face
            scale = 0.6F;
            Voxels.Color puff = (x, y, z, t) -> y >= -3 ? 0xFFF0C850 : y <= -7 ? 0xFFFFF4C0 : pick(x, y, z, 0xFFFFE47A, 0xFFFFEC9A, 0.35F);
            b.ellipsoid(0.0F, -4.0F, 0.0F, 4.5F, 2.4F, 3.2F, puff);
            b.ellipsoid(-3.6F, -4.4F, 0.5F, 2.6F, 2.4F, 2.6F, puff);
            b.ellipsoid(3.6F, -4.4F, 0.5F, 2.6F, 2.4F, 2.6F, puff);
            b.ellipsoid(-1.0F, -6.2F, 0.5F, 2.6F, 2.2F, 2.4F, puff);
            b.ellipsoid(1.8F, -6.0F, 0.0F, 2.2F, 2.0F, 2.2F, puff);
            b.set(-2, -4, -4, 0xFF3A2A10);
            b.set(1, -4, -4, 0xFF3A2A10);
            b.set(-3, -3, -3, 0xFFFFA8A0);
            b.set(2, -3, -3, 0xFFFFA8A0);
         }
         case TANUKI -> {
            // Tanuki: a round brown raccoon dog with a dark eye mask, a cream muzzle, a ringed tail and a leaf on its head
            for (int[] p : new int[][]{{-3, -3}, {2, -3}, {-3, 3}, {2, 3}}) b.box(p[0], -3, p[1], p[0] + 1, 0, p[1] + 1, c(0xFF2A1E16));
            b.box(-3, -7, -4, 3, -3, 5, (x, y, z, t) -> y == -3 && z < 3 ? 0xFFE8DCC4 : pick(x, y, z, 0xFF8A6A48, 0xFF7A5C3E, 0.3F));
            b.box(-3, -10, -8, 3, -5, -4, (x, y, z, t) -> {
               if (z == -8 && y == -8) return x == -2 || x == 1 ? 0xFFE8E0D0 : 0xFF2A1E16;
               if (z == -8 && y >= -7) return 0xFFE8DCC4;
               return pick(x, y, z, 0xFF8A6A48, 0xFF7A5C3E, 0.3F);
            });
            b.box(-1, -7, -10, 1, -5, -8, (x, y, z, t) -> y == -7 && z == -10 ? 0xFF141414 : 0xFFE8DCC4);
            for (int x : new int[]{-3, 2}) b.set(x, -11, -6, 0xFF2A1E16);
            for (int[] p : new int[][]{{-1, -11, -6}, {0, -11, -6}, {0, -12, -6}, {1, -12, -6}, {0, -12, -5}}) b.set(p[0], p[1], p[2], p[0] == 1 ? 0xFF3A8A30 : 0xFF5AB04A);
            b.box(-1, -7, 5, 1, -4, 10, (x, y, z, t) -> z >= 9 || (z & 1) == 0 ? 0xFF2A1E16 : 0xFF8A6A48);
         }
         case SPIDER -> {
            // Spider: a fat black abdomen with a red mark, glowing red eyes, little fangs and eight bent legs
            Voxels.Color black = (x, y, z, t) -> Voxels.hash(x + 1, y * 3, z) < 0.3F ? 0xFF2A2228 : 0xFF18141A;
            b.ellipsoid(0.0F, -4.5F, 3.2F, 3.2F, 2.8F, 3.6F, (x, y, z, t) -> y <= -7 && (x == -1 || x == 0) && (z == 3 || z == 2 && x == 0) ? 0xFFC81818
               : black.at(x, y, z, t));
            b.box(-2, -5, -3, 2, -2, 1, (x, y, z, t) -> {
               if (z == -3 && y == -4 && (x == -2 || x == 1)) return 0xFEFF2A2A;
               if (z == -3 && y == -3 && (x == -1 || x == 0)) return 0xFEC81818;
               return black.at(x, y, z, t);
            });
            b.set(-1, -1, -3, 0xFFE8E0D0);
            b.set(0, -1, -3, 0xFFE8E0D0);
            for (int side = -1; side <= 1; side += 2) {
               for (int k = 0; k < 4; k++) {
                  float z = -2.2F + k * 1.1F, dz = (k - 1.5F) * 1.3F;
                  b.tube(new float[][]{{side * 1.8F, -3.6F, z, 0.5F}, {side * 4.6F, -6.4F, z + dz, 0.5F}, {side * 7.0F, 0.0F, z + dz * 1.6F, 0.45F}}, black);
               }
            }
         }
         case GHOST -> {
            // Lil Ghost: a floating white sheet with a wavy hem, hollow black eyes and a little "o" mouth
            scale = 0.6F;
            b.box(-3, -10, -3, 3, -1, 3, (x, y, z, t) -> {
               boolean ex = x == -3 || x == 2, ez = z == -3 || z == 2;
               if (y == -10 && (ex || ez)) return 0;
               if (y == -9 && ex && ez) return 0;
               if (y == -2 && (x + z & 1) == 1) return 0;
               if (z == -3 && (y == -7 || y == -6) && (x == -2 || x == 1)) return 0xFF1A1A22;
               if (z == -3 && y == -4 && (x == -1 || x == 0)) return 0xFF2A2A34;
               return y >= -3 ? 0xFFE6E6EE : pick(x, y, z, 0xFFFAFAFF, 0xFFEEEEF6, 0.3F);
            });
            b.set(-4, -5, 0, 0xFFF0F0F8);
            b.set(3, -5, 0, 0xFFF0F0F8);
            b.set(-4, -4, 0, 0xFFE6E6EE);
            b.set(3, -4, 0, 0xFFE6E6EE);
         }
         case PUMPKIN -> {
            // Lil Pumpkin: a jack-o'-lantern on two stubby vine feet, its carved face glowing
            scale = 0.6F;
            b.box(-4, -9, -4, 4, -1, 4, (x, y, z, t) -> {
               boolean ex = x == -4 || x == 3, ez = z == -4 || z == 3;
               if ((y == -9 || y == -2) && ex && ez) return 0;
               if (z == -4) {
                  if (y == -6 && (x == -3 || x == -2 || x == 1 || x == 2) || y == -5 && (x == -2 || x == 1)) return 0xFEFFC83A;
                  if (y == -3 && x >= -3 && x <= 2 && x != -1 || y == -4 && (x == -3 || x == 0 || x == 2)) return 0xFEFFB02A;
               }
               int u = ex ? z : x;
               return (u & 1) == 0 ? 0xFFE8862A : 0xFFD0761E;
            });
            b.box(-1, -11, -1, 1, -9, 1, c(0xFF5A7A2A));
            b.set(1, -11, 0, 0xFF4A6A22);
            b.box(-3, -1, -1, -1, 0, 1, c(0xFF2E4A1A));
            b.box(1, -1, -1, 3, 0, 1, c(0xFF2E4A1A));
         }
         default -> {
            // Frog: olive with big eyes on top, a pale belly and long back legs
            b.box(-3, -4, -3, 3, -1, 4, (x, y, z, t) -> y == -1 ? 0xFFD8D8A0 : z == -3 && y == -2 ? 0xFF4A6A2A : pick(x, y, z, 0xFF6A9A3A, 0xFF5E8E34, 0.3F));
            for (int x : new int[]{-3, 1}) {
               b.box(x, -6, -3, x + 2, -4, -1, (xx, y, z, t) -> z == -3 && y == -5 ? 0xFF141414 : 0xFFE8E8C8);
            }
            b.box(-4, -2, 1, -3, 0, 5, c(0xFF5E8E34));
            b.box(3, -2, 1, 4, 0, 5, c(0xFF5E8E34));
            b.set(-3, -1, -3, 0xFF5E8E34);
            b.set(2, -1, -3, 0xFF5E8E34);
         }
      }
      return new Model(mesh(b), wl == null ? null : mesh(wl), wr == null ? null : mesh(wr), pl, pr, flapUp, flapSpeed, lid == null ? null : mesh(lid), scale,
         flies(pet));
   }

   // ---------------- following and drawing ----------------

   private static final class State {
      Vec3d pos;
      float yaw;
      float speed;
      float hop;
   }

   private static final Map<Integer, State> STATES = new HashMap<>();
   private static final Quaternionf Q = new Quaternionf();

   static void forget(java.util.Set<Integer> keep) {
      STATES.keySet().retainAll(keep);
   }

   /** One player's pet: trots (or flies) after them, faces where it goes, hops while moving. */
   static void render(MatrixStack m, VertexConsumerProvider consumers, ClientWorld world, int id, int pet, Vec3d playerPos, float bodyYaw, Vec3d cam,
                      float time, float dt) {
      Model model = model(pet);
      double yaw = Math.toRadians(-bodyYaw);
      // To your right and a little behind, by your legs; flyers hover there at knee height
      double ox = -1.0, oz = -0.7;
      Vec3d target = new Vec3d(playerPos.x + ox * Math.cos(yaw) + oz * Math.sin(yaw), playerPos.y + (model.flies() ? 0.5 : 0.0),
         playerPos.z - ox * Math.sin(yaw) + oz * Math.cos(yaw));
      State st = STATES.computeIfAbsent(id, k -> new State());
      if (st.pos == null || st.pos.squaredDistanceTo(target) > 64.0) {
         st.pos = target;
         st.yaw = bodyYaw;
      }
      Vec3d before = st.pos;
      st.pos = st.pos.add(target.subtract(st.pos).multiply(1.0F - (float)Math.exp(-3.2F * dt)));
      Vec3d moved = st.pos.subtract(before);
      float speed = dt > 0.0F ? (float)Math.sqrt(moved.x * moved.x + moved.z * moved.z) / dt : 0.0F;
      st.speed += (speed - st.speed) * Math.min(1.0F, dt * 8.0F);
      float wantYaw = st.speed > 0.6F ? (float)Math.toDegrees(Math.atan2(-moved.x, moved.z)) : bodyYaw;
      st.yaw += MathHelper.wrapDegrees(wantYaw - st.yaw) * Math.min(1.0F, dt * 6.0F);

      float lift;
      float squash = 1.0F;
      if (model.flies()) {
         lift = (float)Math.sin(time * 2.0 + id) * 0.08F;
      } else {
         boolean bouncy = pet == SLIME || pet == FROG;
         if (st.speed > 0.4F || bouncy) st.hop += dt * (bouncy ? 6.0F : 11.0F) * (st.speed > 0.4F ? 1.0F : 0.35F);
         float h = Math.abs(MathHelper.sin(st.hop));
         lift = st.speed > 0.4F ? h * (bouncy ? 0.28F : 0.1F) : bouncy ? h * 0.05F : 0.0F;
         // A slime squishes when it lands
         if (pet == SLIME) squash = 1.0F - (1.0F - h) * 0.18F;
      }

      int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(st.pos.x, st.pos.y + 0.3, st.pos.z));
      m.push();
      m.translate(st.pos.x - cam.x, st.pos.y - cam.y + lift, st.pos.z - cam.z);
      m.multiply(Q.rotationY((float)Math.toRadians(180.0F - st.yaw)));
      float s = model.scale();
      // Model space has y down like entity models: flip it the way entity renderers do
      m.scale(-s * (2.0F - squash), -s * squash, s * (2.0F - squash));
      VertexConsumer vc = consumers.getBuffer(RenderLayers.entityCutoutNoCull(CosmeticTextures.white()));
      draw(m, vc, model, light, time, id);
      m.pop();
   }

   /** The pet at the current matrix: body, flapping wings, the lid. */
   static void draw(MatrixStack m, VertexConsumer vc, Model model, int light, float time, int seed) {
      Voxels.draw(model.body(), vc, m.peek(), light, false);
      if (model.wingL() != null) {
         float speed = model.flapSpeed() > 0.0F ? model.flapSpeed() : 38.0F;
         float flap = model.wingsFlapUp() ? MathHelper.sin(time * speed + seed) * 0.6F : 0.35F + MathHelper.sin(time * 7.0F + seed) * 0.35F;
         for (int side = 0; side < 2; side++) {
            float[] p = side == 0 ? model.pivotL() : model.pivotR();
            float dir = side == 0 ? 1.0F : -1.0F;
            m.push();
            m.translate(p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F);
            // Bee wings beat up and down; feathered and bat wings swing back and forth behind the back
            if (model.wingsFlapUp()) m.multiply(new Quaternionf().rotationZ(-dir * flap));
            else m.multiply(new Quaternionf().rotationY(dir * flap));
            m.translate(-p[0] / 16.0F, -p[1] / 16.0F, -p[2] / 16.0F);
            Voxels.draw(side == 0 ? model.wingL() : model.wingR(), vc, m.peek(), light, false);
            m.pop();
         }
      }
      if (model.lid() != null) {
         // Opens for a moment every few seconds
         float cyc = (time + seed * 0.37F) % 5.0F;
         float open = cyc < 3.2F ? 0.0F : cyc < 3.6F ? (cyc - 3.2F) / 0.4F : cyc < 4.6F ? 1.0F : 1.0F - (cyc - 4.6F) / 0.4F;
         m.push();
         m.translate(0.0F, -open * 4.0F / 16.0F, 0.0F);
         m.multiply(new Quaternionf().rotationY(open * 0.6F));
         Voxels.draw(model.lid(), vc, m.peek(), light, false);
         m.pop();
      }
   }

   /**
    * On the shoulder: called with the body part's transform applied (model space, y down like the pet). Sits on top of
    * the right shoulder, smaller, bobbing a little; flyers hover just above it.
    */
   static void drawOnShoulder(net.minecraft.client.util.math.MatrixStack.Entry entry, VertexConsumer vc, int pet, int light, float time, int seed, boolean chestArmor) {
      Model model = model(pet);
      MatrixStack m = new MatrixStack();
      m.peek().getPositionMatrix().set(entry.getPositionMatrix());
      m.peek().getNormalMatrix().set(entry.getNormalMatrix());
      float bob = model.flies() ? MathHelper.sin(time * 2.0F + seed) * 0.6F - 1.5F : 0.0F;
      // Right shoulder: over the arm (x -8..-4 in body space), on top of a chestplate's shoulder when one is worn
      m.translate(-6.0F / 16.0F, (bob - (chestArmor ? 1.0F : 0.0F)) / 16.0F, 0.0F);
      float s = model.scale() * 0.55F;
      m.scale(s, s, s);
      draw(m, vc, model, light, time, seed);
   }

   /** All parts at rest, for the wardrobe card. */
   static void emit(int pet, HatParts.Sink s) {
      Model model = model(pet);
      for (float[] q : model.body()) HatParts.emit(q, s);
      if (model.wingL() != null) {
         for (float[] q : model.wingL()) HatParts.emit(q, s);
         for (float[] q : model.wingR()) HatParts.emit(q, s);
      }
      if (model.lid() != null) for (float[] q : model.lid()) HatParts.emit(q, s);
   }
}
