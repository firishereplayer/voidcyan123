package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;

/**
 * The second batch of pets (see PetParts, which hands styles from PetParts.BASE on to here). One of each creature:
 * their colors are changed with the color picker (see Tints), so there are no copies in other colors.
 * Pet space as in PetParts: pixels, y down with the feet at 0, facing -z.
 */
final class MorePets {
   static final String[] NAMES = {"Mini Me", "Mech Mini Me", "Slender Me", "Triceratops", "Unicorn", "T-Rex", "Raptor", "Big Dragon", "Bunny", "Flamingo",
      "Shark", "Zombie Hand", "Skeleton Hand", "Skull Demon", "Slasher Dog", "Watcher Box", "Hooded Ghost", "Ghost Dog", "Three-Headed Dog", "Star Hopper",
      "Scout Bot", "Lava Tiger", "Neon Snake", "Shepherd", "Shiba", "Shih Tzu", "Golden Retriever", "Husky", "Doberman", "Bulldog", "Tarantula", "Kiln", "Horsefly", "Cat Owl"};
   private static final int MINI = 0, MECH = 1, SLENDER = 2, TRICERA = 3, UNICORN = 4, TREX = 5, RAPTOR = 6, BIG_DRAGON = 7, BUNNY = 8, FLAMINGO = 9,
      SHARK = 10, ZOMBIE_HAND = 11, SKELETON_HAND = 12, SKULL_DEMON = 13, SLASHER = 14, WATCHER = 15, HOODED = 16, GHOST_DOG = 17, THREE_DOG = 18,
      HOPPER = 19, SCOUT = 20, TIGER = 21, SNAKE = 22, SHEPHERD = 23, SHIBA = 24, SHIH_TZU = 25, RETRIEVER = 26, HUSKY = 27, DOBERMAN = 28, BULLDOG = 29,
      TARANTULA = 30, KILN = 31, HORSEFLY = 32, CAT_OWL = 33;

   private MorePets() {
   }

   static boolean flies(int i) {
      return i == SHARK || i == BIG_DRAGON || i == SKULL_DEMON || i == HOODED || i == GHOST_DOG || i == CAT_OWL;
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 5, y * 3, z + 9) < chance ? b : a;
   }

   private static List<float[]> mesh(Voxels v) {
      List<float[]> q = new ArrayList<>();
      v.mesh(q, null);
      return q;
   }

   static PetParts.Model build(int i) {
      Voxels b = new Voxels();
      Voxels wl = null, wr = null;
      float[] pl = null, pr = null;
      boolean flapUp = false;
      float flapSpeed = 0.0F;
      float scale = 0.7F;
      switch (i) {
         case MINI -> chibi(b, 0xFF6A3AB8, 0xFF5A2EA8, 0xFF2A2A3A, 0xFFE8B898, 0xFF3A2414, false);
         case MECH -> {
            // A little robot of you: steel plates, a glowing visor and a chest light
            chibi(b, 0xFF8A929E, 0xFF7A828E, 0xFF4A505A, 0xFF9AA2AE, 0xFF5A606A, true);
         }
         case SLENDER -> {
            // A tall, thin, faceless figure in a black suit with a red tie
            scale = 0.55F;
            for (int x : new int[]{-2, 0}) b.box(x, -9, -1, x + 1, 0, 0, c(0xFF141418));
            b.box(-2, -17, -1, 2, -9, 1, (x, y, z, t) -> z == -1 && x >= -1 && x <= 0 && y >= -16 ? (y <= -15 ? 0xFFF0F0F0 : 0xFFB01A1A) : 0xFF1A1A20);
            for (int x : new int[]{-3, 2}) b.box(x, -17, -1, x + 1, -7, 0, (xx, y, z, t) -> y >= -8 ? 0xFFE8E8EC : 0xFF1A1A20);
            b.box(-2, -22, -2, 2, -17, 2, (x, y, z, t) -> pick(x, y, z, 0xFFEEEEF2, 0xFFE2E2E8, 0.3F));
         }
         case TRICERA -> {
            // Triceratops: a stout green body, a big frill and three horns
            scale = 0.6F;
            for (int[] p : new int[][]{{-3, -4}, {1, -4}, {-3, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 2, 0, p[1] + 2, c(0xFF4A7A3A));
            b.box(-3, -8, -5, 3, -3, 6, (x, y, z, t) -> y == -3 ? 0xFFB8B070 : pick(x, y, z, 0xFF5A9A4A, 0xFF4E8A40, 0.35F));
            b.box(-2, -9, -10, 2, -4, -5, (x, y, z, t) -> z == -10 && y == -8 && (x == -2 || x == 1) ? 0xFF141414 : pick(x, y, z, 0xFF5A9A4A, 0xFF4E8A40, 0.35F));
            b.box(-1, -6, -12, 1, -4, -10, c(0xFF4E8A40));
            b.box(-4, -13, -6, 4, -6, -5, (x, y, z, t) -> y == -13 || x == -4 || x == 3 ? 0xFFE89A3A : pick(x, y, z, 0xFFD86A2A, 0xFFC85A24, 0.3F));
            for (int s : new int[]{-1, 1}) b.tube(new float[][]{{s * 1.5F, -9.0F, -8.5F, 0.6F}, {s * 1.5F, -11.0F, -11.0F, 0.5F}, {s * 1.5F, -11.5F, -13.0F, 0.35F}}, c(0xFFF0E6CC));
            b.set(0, -7, -12, 0xFFF0E6CC);
            b.set(0, -8, -12, 0xFFF0E6CC);
            b.box(-1, -7, 6, 1, -5, 9, c(0xFF4E8A40));
            b.box(0, -6, 9, 1, -5, 11, c(0xFF4E8A40));
         }
         case UNICORN -> {
            // Unicorn: a white pony with a pastel mane and tail and a gold spiral horn
            scale = 0.6F;
            for (int[] p : new int[][]{{-2, -3}, {1, -3}, {-2, 3}, {1, 3}}) b.box(p[0], -5, p[1], p[0] + 1, 0, p[1] + 1, (x, y, z, t) -> y == -1 ? 0xFFD8B0E0 : 0xFFF4F2F8);
            b.box(-2, -9, -4, 2, -5, 5, (x, y, z, t) -> pick(x, y, z, 0xFFF8F6FC, 0xFFECEAF4, 0.3F));
            b.box(-1, -13, -6, 1, -8, -3, c(0xFFF8F6FC));
            b.box(-2, -15, -9, 2, -11, -5, (x, y, z, t) -> z == -9 && y == -13 && (x == -2 || x == 1) ? 0xFF5A3A8A : pick(x, y, z, 0xFFF8F6FC, 0xFFECEAF4, 0.3F));
            b.box(-1, -12, -11, 1, -11, -9, c(0xFFF0D8E8));
            int[] pastel = {0xFFFF9AC8, 0xFFC89AFF, 0xFF9AD8FF, 0xFFFFE89A};
            for (int y = -15; y <= -8; y++) b.box(-1, y, -4 + (y + 15) / 3, 1, y + 1, -3 + (y + 15) / 3, c(pastel[Math.floorMod(y, 4)]));
            b.box(-1, -9, 5, 1, -3, 7, (x, y, z, t) -> pastel[Math.floorMod(y + z, 4)]);
            b.tube(new float[][]{{0.0F, -14.5F, -7.5F, 0.6F}, {0.0F, -17.0F, -8.5F, 0.45F}, {0.0F, -19.0F, -9.5F, 0.3F}}, (x, y, z, t) -> Math.floorMod(y, 2) == 0 ? 0xFEFFE070 : 0xFFE8B83A);
            for (int x : new int[]{-2, 1}) b.set(x, -16, -6, 0xFFF4F2F8);
         }
         case TREX -> {
            scale = 0.6F;
            dino(b, 0xFF4A8A3A, 0xFF3E7A30, 0xFFC8C080, false);
         }
         case RAPTOR -> {
            scale = 0.6F;
            dino(b, 0xFFD8782A, 0xFF5A2A14, 0xFFF0D8A8, true);
         }
         case BIG_DRAGON -> {
            // Big Dragon: a dark scaled dragon with a purple belly, glowing eyes, horns and wide wings
            scale = 0.75F;
            for (int[] p : new int[][]{{-3, -3}, {1, -3}, {-3, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 2, 0, p[1] + 2, c(0xFF1E1A26));
            b.box(-3, -8, -5, 3, -3, 5, (x, y, z, t) -> y == -3 ? 0xFF6A3A9A : pick(x, y, z, 0xFF2A2434, 0xFF221E2C, 0.35F));
            b.box(-1, -10, -7, 1, -7, -4, c(0xFF2A2434));
            b.box(-2, -12, -11, 2, -8, -7, (x, y, z, t) -> z == -11 && y == -11 && (x == -2 || x == 1) ? 0xFEB04AFF : pick(x, y, z, 0xFF2A2434, 0xFF221E2C, 0.35F));
            b.box(-1, -10, -13, 1, -8, -11, (x, y, z, t) -> y == -10 && z == -13 ? 0xFF0E0C12 : 0xFF322A3E);
            for (int x : new int[]{-2, 1}) b.tube(new float[][]{{x + 0.5F, -12.0F, -8.0F, 0.5F}, {x + 0.5F, -14.0F, -6.5F, 0.4F}, {x + 0.5F, -14.5F, -4.5F, 0.3F}}, c(0xFFD8CCE0));
            b.tube(new float[][]{{0.0F, -6.0F, 5.0F, 1.6F}, {0.0F, -5.0F, 9.0F, 1.1F}, {0.0F, -4.0F, 13.0F, 0.6F}}, c(0xFF221E2C));
            for (int z = -4; z <= 11; z += 2) b.set(0, z < 5 ? -9 : -7, z, 0xFF8A4ACA);
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-13, -16, 0, -3, -7, 1, (x, y, z, t) -> y == -16 || x == -3 || Math.floorMod(x, 3) == 0 ? 0xFF1A1622 : y >= -9 + (x + 13) / 3 && x <= -7 ? 0 : pick(x, y, z, 0xFF4A2A6A, 0xFF3E2460, 0.3F));
            wr.box(3, -16, 0, 13, -7, 1, (x, y, z, t) -> y == -16 || x == 3 || Math.floorMod(x, 3) == 0 ? 0xFF1A1622 : y >= -9 + (13 - x) / 3 && x >= 7 ? 0 : pick(x, y, z, 0xFF4A2A6A, 0xFF3E2460, 0.3F));
            pl = new float[]{-3.0F, -8.0F, 0.5F};
            pr = new float[]{3.0F, -8.0F, 0.5F};
            flapUp = true;
            flapSpeed = 8.0F;
         }
         case BUNNY -> {
            // Bunny: a round white rabbit with tall pink-lined ears and a puff tail
            b.ellipsoid(0.0F, -3.5F, 1.0F, 2.6F, 3.0F, 3.2F, (x, y, z, t) -> pick(x, y, z, 0xFFF8F8F8, 0xFFEDEDED, 0.3F));
            b.box(-2, -8, -4, 2, -4, 0, (x, y, z, t) -> {
               if (z == -4 && y == -6 && (x == -2 || x == 1)) return 0xFF1A1A2A;
               if (z == -4 && y == -5 && (x == -1 || x == 0)) return 0xFFF0A0B4;
               return pick(x, y, z, 0xFFF8F8F8, 0xFFEDEDED, 0.3F);
            });
            for (int x : new int[]{-2, 1}) b.box(x, -13, -2, x + 1, -8, -1, (xx, y, z, t) -> y > -12 && y < -8 ? 0xFFF4A8C0 : 0xFFF8F8F8);
            for (int x : new int[]{-2, 1}) b.box(x, -13, -1, x + 1, -8, 0, c(0xFFF2F2F2));
            b.box(-1, -4, 4, 1, -2, 5, c(0xFFFFFFFF));
            for (int x : new int[]{-2, 1}) b.box(x, -1, -3, x + 1, 0, -1, c(0xFFEDEDED));
         }
         case FLAMINGO -> {
            // Flamingo: pink on thin legs, an S-shaped neck and a black-tipped beak
            scale = 0.6F;
            for (int x : new int[]{-1, 0}) b.box(x, -7, 0, x + 1, 0, 1, c(0xFFE07A90));
            b.ellipsoid(0.0F, -10.0F, 1.5F, 2.6F, 2.3F, 3.6F, (x, y, z, t) -> z >= 3 && y <= -10 ? 0xFFE0607A : pick(x, y, z, 0xFFFF9AB0, 0xFFF48AA2, 0.3F));
            b.tube(new float[][]{{0.0F, -11.0F, -1.5F, 0.7F}, {0.0F, -14.0F, -3.0F, 0.6F}, {0.0F, -16.5F, -2.0F, 0.6F}, {0.0F, -18.0F, -3.0F, 0.7F}}, c(0xFFFF9AB0));
            b.box(-1, -20, -5, 1, -17, -2, (x, y, z, t) -> y == -19 && z == -4 ? 0xFF141414 : 0xFFFF9AB0);
            b.box(-1, -18, -7, 1, -17, -5, (x, y, z, t) -> z == -7 ? 0xFF1A1A1A : 0xFFF0F0E8);
         }
         case SHARK -> {
            // Shark: a gray swimmer with a white belly, a big fin and a toothy grin
            b.ellipsoid(0.0F, -5.0F, 0.0F, 2.6F, 2.4F, 6.2F, (x, y, z, t) -> {
               if (y >= -4) return z <= -4 && y == -4 && Math.floorMod(x, 2) == 0 ? 0xFFFFFFFF : 0xFFF0F0F0;
               if (z <= -4 && y == -6 && (x == -2 || x == 1)) return 0xFF101014;
               return pick(x, y, z, 0xFF7A8A9A, 0xFF6E7E8E, 0.3F);
            });
            for (int k = 0; k < 4; k++) b.box(0, -8 - k, -1 + k, 1, -7 - k, 2 + k / 2, c(0xFF6E7E8E));
            b.box(0, -10, 6, 1, -1, 7, (x, y, z, t) -> y > -7 && y < -4 ? 0 : 0xFF6E7E8E);
            b.box(0, -7, 5, 1, -3, 6, c(0xFF6E7E8E));
            b.box(-5, -4, -2, -2, -3, 0, c(0xFF6E7E8E));
            b.box(2, -4, -2, 5, -3, 0, c(0xFF6E7E8E));
         }
         case ZOMBIE_HAND -> hand(b, 0xFF6AA05A, 0xFF5A904C, 0xFF3A5AA8, false);
         case SKELETON_HAND -> hand(b, 0xFFE8E4D8, 0xFFD8D4C8, 0, true);
         case SKULL_DEMON -> {
            // Skull Demon: a floating horned skull with glowing eyes, a ragged cloak and bat wings
            scale = 0.6F;
            b.frustum(0.0F, 0.0F, -1.0F, -5.0F, 2.6F, 1.6F, (x, y, z, t) -> y == -1 && Voxels.hash(x, y, z) < 0.4F ? 0 : pick(x, y, z, 0xFF2A1418, 0xFF3A1A20, 0.3F));
            b.box(-3, -11, -3, 3, -5, 3, (x, y, z, t) -> {
               if (z == -3 && y == -9 && (x == -2 || x == 1)) return 0xFEFF3A2A;
               if (z == -3 && y == -8 && (x == -2 || x == 1)) return 0xFF140A0A;
               if (z == -3 && y == -6 && x >= -2 && x <= 1) return Math.floorMod(x, 2) == 0 ? 0xFFF4F0E4 : 0xFF140A0A;
               return pick(x, y, z, 0xFFF0EADC, 0xFFE0D8C8, 0.3F);
            });
            for (int s : new int[]{-1, 1}) b.tube(new float[][]{{s * 2.5F, -10.5F, 0.0F, 0.7F}, {s * 4.0F, -12.5F, 0.5F, 0.55F}, {s * 4.5F, -15.0F, 1.5F, 0.35F}}, c(0xFF2A1A14));
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-9, -11, 1, -3, -5, 2, (x, y, z, t) -> y == -11 || x == -3 ? 0xFF1A0A0E : y >= -7 && Math.floorMod(x, 2) == 0 ? 0 : pick(x, y, z, 0xFF7A1A22, 0xFF6A141C, 0.3F));
            wr.box(3, -11, 1, 9, -5, 2, (x, y, z, t) -> y == -11 || x == 3 ? 0xFF1A0A0E : y >= -7 && Math.floorMod(x, 2) == 1 ? 0 : pick(x, y, z, 0xFF7A1A22, 0xFF6A141C, 0.3F));
            pl = new float[]{-3.0F, -8.0F, 1.5F};
            pr = new float[]{3.0F, -8.0F, 1.5F};
            flapUp = true;
            flapSpeed = 9.0F;
         }
         case SLASHER -> dog(b, new Dog(0xFF1A1A1E, 0xFF242428, 0xFF1A1A1E, 0xFFF0F0F0, 0, true, 2, 3, 0xFF8A1A1A, false, false, 0xFEFF2A2A, 0));
         case WATCHER -> {
            // Watcher Box: a red cube covered in eyes, walking on dark tentacles
            b.box(-4, -12, -4, 4, -4, 4, (x, y, z, t) -> {
               boolean face = x == -4 || x == 3 || y == -12 || z == -4 || z == 3;
               if (face && Math.floorMod(x * 3 + y * 5 + z * 7, 6) == 0) return 0xFFFFFFFF;
               if (face && Math.floorMod(x * 3 + y * 5 + z * 7, 6) == 1) return 0xFF101010;
               return pick(x, y, z, 0xFFB0202A, 0xFF9A1A24, 0.3F);
            });
            b.box(-1, -9, -5, 1, -7, -4, (x, y, z, t) -> 0xFEFFE04A);
            for (int k = 0; k < 6; k++) {
               double a = k * Math.PI / 3.0;
               float cx = (float)Math.cos(a), cz = (float)Math.sin(a);
               b.tube(new float[][]{{cx * 2.5F, -4.0F, cz * 2.5F, 0.8F}, {cx * 4.5F, -2.0F, cz * 4.5F, 0.6F}, {cx * 5.5F, -0.5F, cz * 5.0F, 0.45F}, {cx * 6.5F, -1.0F, cz * 6.0F, 0.35F}},
                  (x, y, z, t) -> t > 0.7F ? 0xFF6A1A22 : 0xFF3A0E14);
            }
         }
         case HOODED -> {
            // Hooded Ghost: a floating cloak with a hood and two glowing eyes inside
            scale = 0.6F;
            b.frustum(0.0F, 0.0F, -1.0F, -10.0F, 3.6F, 2.4F, (x, y, z, t) -> y == -1 && Voxels.hash(x, 7, z) < 0.45F ? 0 : pick(x, y, z, 0xFF1E1E26, 0xFF26262E, 0.3F));
            b.ellipsoid(0.0F, -12.0F, 0.0F, 3.0F, 3.0F, 3.0F, (x, y, z, t) -> pick(x, y, z, 0xFF1E1E26, 0xFF26262E, 0.3F));
            for (int y = -13; y <= -10; y++) for (int x = -2; x <= 1; x++) for (int z = -4; z <= -2; z++) b.remove(x, y, z);
            for (int y = -13; y <= -10; y++) for (int x = -2; x <= 1; x++) b.set(x, y, -1, (y == -12) && (x == -2 || x == 1) ? 0xFEE8F4FF : 0xFF08080C);
            b.tube(new float[][]{{-3.0F, -8.0F, -1.0F, 0.8F}, {-4.0F, -6.0F, -2.0F, 0.6F}}, c(0xFF26262E));
            b.tube(new float[][]{{3.0F, -8.0F, -1.0F, 0.8F}, {4.0F, -6.0F, -2.0F, 0.6F}}, c(0xFF26262E));
         }
         case GHOST_DOG -> {
            scale = 0.6F;
            dog(b, new Dog(0xFEC8E4F4, 0xFEB8D8EC, 0xFEE8F4FF, 0xFEC8E4F4, 1, false, 2, 3, 0, false, false, 0xFF2A4A6A, 1));
         }
         case THREE_DOG -> {
            // Three-Headed Dog: a black guard dog with three heads, glowing eyes and a spiked collar
            scale = 0.6F;
            for (int[] p : new int[][]{{-3, -3}, {2, -3}, {-3, 3}, {2, 3}}) b.box(p[0], -4, p[1], p[0] + 1, 0, p[1] + 1, c(0xFF1A1618));
            b.box(-3, -9, -4, 3, -4, 5, (x, y, z, t) -> pick(x, y, z, 0xFF221E20, 0xFF2A2428, 0.3F));
            for (int k = -1; k <= 1; k++) {
               int hx = k * 4, hy = k == 0 ? -14 : -12;
               b.box(hx - 2, hy, -8, hx + 2, hy + 4, -4, (x, y, z, t) -> z == -8 && y == hy + 1 && (x == hx - 2 || x == hx + 1) ? 0xFEFF5A1A : pick(x, y, z, 0xFF221E20, 0xFF2A2428, 0.3F));
               b.box(hx - 1, hy + 2, -10, hx + 1, hy + 4, -8, (x, y, z, t) -> y == hy + 2 && z == -10 ? 0xFF0A0A0A : 0xFF2A2428);
               for (int s : new int[]{-2, 1}) b.set(hx + s, hy - 1, -6, 0xFF1A1618);
               b.box(hx - 2, hy + 4, -6, hx + 2, hy + 5, -5, (x, y, z, t) -> Math.floorMod(x, 2) == 0 ? 0xFFC8C8D0 : 0xFF8A1A1A);
            }
            for (int[] p : new int[][]{{0, -8, 5}, {0, -9, 6}, {0, -10, 7}}) b.set(p[0], p[1], p[2], 0xFF221E20);
         }
         case HOPPER -> {
            // Star Hopper: a white robot spider with a blue visor and jointed legs
            b.ellipsoid(0.0F, -5.0F, 1.5F, 3.0F, 2.4F, 3.4F, (x, y, z, t) -> Math.floorMod(z, 3) == 0 ? 0xFF3A7ACA : pick(x, y, z, 0xFFF0F2F6, 0xFFE2E6EE, 0.3F));
            b.box(-2, -6, -3, 2, -3, 0, (x, y, z, t) -> z == -3 && y == -5 ? 0xFE4AC8FF : 0xFFF0F2F6);
            for (int s : new int[]{-1, 1}) {
               for (int k = 0; k < 3; k++) {
                  float z = -1.5F + k * 2.0F, dz = (k - 1) * 1.6F;
                  b.tube(new float[][]{{s * 2.2F, -4.5F, z, 0.5F}, {s * 5.0F, -7.0F, z + dz, 0.5F}, {s * 7.0F, 0.0F, z + dz * 1.5F, 0.45F}}, (x, y, zz, t) -> t > 0.45F && t < 0.55F ? 0xFE4AC8FF : 0xFFE2E6EE);
               }
            }
         }
         case SCOUT -> {
            // Scout Bot: a little rover on treads with two big blue eyes on a neck
            for (int x : new int[]{-4, 2}) b.box(x, -3, -4, x + 2, 0, 4, (xx, y, z, t) -> y == -3 || y == -1 ? (Math.floorMod(z, 2) == 0 ? 0xFF3A3A40 : 0xFF2A2A30) : 0xFF5A5A62);
            b.box(-2, -6, -3, 2, -3, 3, (x, y, z, t) -> pick(x, y, z, 0xFFC8A040, 0xFFB8903A, 0.3F));
            b.box(-0.5F, -9, -0.5F, 0.5F, -6, 0.5F, c(0xFF5A5A62));
            b.box(-3, -12, -2, 3, -9, 1, (x, y, z, t) -> z == -2 && y >= -11 && y <= -10 && x != -1 && x != 0 ? 0xFE4AB0FF : 0xFF7A7A82);
            for (int s : new int[]{-1, 1}) b.tube(new float[][]{{s * 2.0F, -5.0F, -2.0F, 0.45F}, {s * 3.5F, -5.0F, -4.0F, 0.45F}, {s * 3.0F, -4.0F, -5.5F, 0.45F}}, c(0xFF5A5A62));
         }
         case TIGER -> {
            // Lava Tiger: a dark tiger with glowing molten stripes, eyes and tail tip
            scale = 0.65F;
            int dark = 0xFF2A2226, dark2 = 0xFF221C1E, lava = 0xFEFF7A1A;
            for (int[] p : new int[][]{{-3, -4}, {1, -4}, {-3, 3}, {1, 3}}) b.box(p[0], -3, p[1], p[0] + 2, 0, p[1] + 2, (x, y, z, t) -> y == -2 && Math.floorMod(z, 2) == 0 ? lava : dark);
            b.box(-3, -8, -5, 3, -3, 6, (x, y, z, t) -> Math.floorMod(z, 3) == 0 && y < -4 ? lava : pick(x, y, z, dark, dark2, 0.3F));
            b.box(-3, -11, -10, 3, -5, -5, (x, y, z, t) -> {
               if (z == -10 && y == -8 && (x == -2 || x == 1)) return 0xFEFFD04A;
               if (z == -10 && y == -6 && (x == -1 || x == 0)) return 0xFF100C0E;
               if (y == -11 && (x == -1 || x == 0) || (x == -3 || x == 2) && y == -9) return lava;
               return pick(x, y, z, dark, dark2, 0.3F);
            });
            for (int x : new int[]{-3, 2}) b.box(x, -12, -8, x + 1, -11, -6, c(dark));
            b.tube(new float[][]{{0.0F, -7.0F, 6.0F, 0.7F}, {0.0F, -9.0F, 9.0F, 0.6F}, {0.0F, -12.0F, 10.0F, 0.6F}}, (x, y, z, t) -> t > 0.8F || Math.floorMod(Math.round(t * 8), 2) == 0 ? lava : dark);
         }
         case SNAKE -> {
            // Neon Snake: a glowing banded snake, its head raised
            float[][] pts = new float[10][];
            for (int k = 0; k < 10; k++) {
               float y = k < 7 ? -1.3F : -1.3F - (k - 6) * 1.6F;
               pts[k] = new float[]{(float)Math.sin(k * 0.9F) * 2.6F * (k < 7 ? 1 : 0.3F), y, 7.0F - k * 1.4F, k == 0 ? 0.6F : 1.3F};
            }
            b.tube(pts, (x, y, z, t) -> Math.floorMod(Math.round(t * 14), 2) == 0 ? 0xFE39FF88 : 0xFE1AC8FF);
            b.box(-2, -9, -9, 2, -6, -5, (x, y, z, t) -> z == -9 && y == -8 && (x == -2 || x == 1) ? 0xFF101010 : 0xFE39FF88);
            b.set(0, -6, -10, 0xFEFF3A6A);
            b.set(0, -6, -11, 0xFEFF3A6A);
         }
         case SHEPHERD -> dog(b, new Dog(0xFFB8803E, 0xFFA8722E, 0xFFE0B878, 0xFFB8803E, 0xFF2A2420, true, 3, 3, 0xFF2A6AC8, false, false, 0xFF141414, 0));
         case SHIBA -> dog(b, new Dog(0xFFD8843A, 0xFFC8762E, 0xFFF4E8D8, 0xFFD8843A, 0, true, 2, 3, 0xFFD02030, false, false, 0xFF141414, 2));
         case SHIH_TZU -> dog(b, new Dog(0xFFF4EEE4, 0xFFB8885A, 0xFFF4EEE4, 0xFFB8885A, 0, false, 1, 2, 0xFFFF80B0, false, true, 0xFF141414, 1));
         case RETRIEVER -> dog(b, new Dog(0xFFD8A048, 0xFFC89040, 0xFFE8C078, 0xFFD8A048, 0, false, 2, 3, 0xFF2A9A4A, false, true, 0xFF141414, 1));
         case HUSKY -> dog(b, new Dog(0xFF7A808A, 0xFF6A707A, 0xFFF4F4F4, 0xFF7A808A, 0, true, 2, 3, 0xFFD02030, false, true, 0xFF5AB0FF, 2));
         case DOBERMAN -> dog(b, new Dog(0xFF1E1A1A, 0xFF262020, 0xFFB0602A, 0xFF1E1A1A, 0, true, 3, 4, 0xFFC8C8D0, false, false, 0xFF6A3A1A, 0));
         case BULLDOG -> dog(b, new Dog(0xFFD8B088, 0xFFC8A078, 0xFFF4EAE0, 0xFFD8B088, 0, false, 0, 2, 0xFF2A2A2A, true, false, 0xFF141414, 0));
         case TARANTULA -> {
            // Tarantula: a fuzzy cobalt-blue spider with banded legs
            b.ellipsoid(0.0F, -4.5F, 3.2F, 3.2F, 2.8F, 3.6F, (x, y, z, t) -> pick(x, y, z, 0xFF1E3A8A, 0xFF2A4AA8, 0.4F));
            b.box(-2, -5, -3, 2, -2, 1, (x, y, z, t) -> z == -3 && y == -4 && x >= -1 && x <= 0 ? 0xFE8AB0FF : pick(x, y, z, 0xFF1A2A5A, 0xFF22346A, 0.35F));
            for (int s : new int[]{-1, 1}) {
               for (int k = 0; k < 4; k++) {
                  float z = -2.2F + k * 1.1F, dz = (k - 1.5F) * 1.3F;
                  b.tube(new float[][]{{s * 1.8F, -3.6F, z, 0.6F}, {s * 4.6F, -6.4F, z + dz, 0.6F}, {s * 7.0F, 0.0F, z + dz * 1.6F, 0.5F}},
                     (x, y, zz, t) -> Math.floorMod(Math.round(t * 6), 2) == 0 ? 0xFF2A4AA8 : 0xFF141A30);
               }
            }
         }
         case HORSEFLY -> {
            // Horsefly: a fly's fuzzy body, six legs and buzzing wings, with a little horse's head and mane on the front
            scale = 0.6F;
            for (int sx : new int[]{-1, 1}) {
               int k = 0;
               for (float z0 : new float[]{-1.0F, 1.5F, 4.0F}) {
                  float dz = (k++ - 1) * 2.0F;
                  b.tube(new float[][]{{sx * 2.5F, -7.0F, z0, 0.55F}, {sx * 5.5F, -9.0F, z0 + dz, 0.5F}, {sx * 6.5F, 0.2F, z0 + dz * 1.5F, 0.4F}},
                     (x, y, z, t) -> t < 0.5F ? 0xFF2A2420 : 0xFF141010);
               }
            }
            b.ellipsoid(0.0F, -8.0F, 1.0F, 3.0F, 2.6F, 3.2F, (x, y, z, t) -> pick(x, y, z, 0xFF3A322A, 0xFF2A2420, 0.45F));
            b.ellipsoid(0.0F, -7.5F, 6.5F, 2.6F, 2.2F, 3.6F, (x, y, z, t) -> Math.floorMod(z, 2) == 0 ? 0xFF2A2018 : pick(x, y, z, 0xFFC8A060, 0xFFB89050, 0.3F));
            int coat = 0xFFC8955A, coat2 = 0xFFB8854C, mane = 0xFF1A1410;
            b.tube(new float[][]{{0.0F, -9.0F, -1.5F, 1.6F}, {0.0F, -12.5F, -4.5F, 1.4F}, {0.0F, -14.0F, -6.0F, 1.3F}}, (x, y, z, t) -> pick(x, y, z, coat, coat2, 0.3F));
            // Mane down the back of the neck
            for (int[] p : new int[][]{{-11, -3}, {-12, -4}, {-13, -4}, {-14, -5}, {-10, -2}, {-15, -5}}) {
               b.set(-1, p[0], p[1], mane);
               b.set(0, p[0], p[1], mane);
            }
            b.box(-2, -18, -8, 2, -14, -4, (x, y, z, t) -> {
               if (y == -18 && z >= -6 && (x == -1 || x == 0)) return mane;
               if (z == -8 && y <= -16 && (x == -1 || x == 0)) return 0xFFF4F0E8;
               if (y == -17 && z == -7 && (x == -2 || x == 1)) return 0xFF141414;
               if (y == -16 && z == -7 && (x == -2 || x == 1)) return 0xFF3A2A20;
               return pick(x, y, z, coat, coat2, 0.3F);
            });
            b.box(-2, -16, -12, 2, -13, -8, (x, y, z, t) -> {
               if (z == -12 && y == -15 && (x == -2 || x == 1)) return 0xFF3A2A20;
               if (z == -12 && y == -15 && (x == -1 || x == 0)) return 0xFFF4F0E8;
               return y == -16 && z >= -10 ? 0xFFF4F0E8 : 0xFFE8D8B8;
            });
            for (int x : new int[]{-2, 1}) {
               b.set(x, -19, -5, coat);
               b.set(x, -20, -5, coat2);
            }
            b.set(-1, -19, -6, mane);
            b.set(0, -19, -7, mane);
            // Wings: see-through-looking veined membranes swept back over the body
            wl = new Voxels();
            wr = new Voxels();
            Voxels.Color veins = (x, y, z, t) -> Math.floorMod(x + z, 3) == 0 ? 0xFF8A949E : 0xFFDDE6EE;
            wl.box(-12, -11, -1, -2, -10, 9, (x, y, z, t) -> {
               float ex = (x + 0.5F + 7.0F) / 4.8F, ez = (z + 0.5F - 4.0F) / 4.2F;
               return ex * ex + ez * ez <= 1.0F ? veins.at(x, y, z, t) : 0;
            });
            wr.box(2, -11, -1, 12, -10, 9, (x, y, z, t) -> {
               float ex = (x + 0.5F - 7.0F) / 4.8F, ez = (z + 0.5F - 4.0F) / 4.2F;
               return ex * ex + ez * ez <= 1.0F ? veins.at(x, y, z, t) : 0;
            });
            pl = new float[]{-2.5F, -10.5F, 1.0F};
            pr = new float[]{2.5F, -10.5F, 1.0F};
            flapUp = true;
         }
         case CAT_OWL -> {
            // Cat Owl: an owl's body and barred wings with a tabby cat's face, pointy ears and pink nose
            scale = 0.6F;
            int tabby = 0xFFA88A6A, tabby2 = 0xFF9A7C5E, stripe = 0xFF5A4636, white = 0xFFF4F0EA;
            Voxels.Color fur = (x, y, z, t) -> Math.floorMod(y, 3) == 0 ? stripe : pick(x, y, z, tabby, tabby2, 0.35F);
            b.box(-3, -8, -3, 3, 0, 3, (x, y, z, t) -> z == -3 && x >= -2 && x <= 1 ? (Math.floorMod(x + y, 3) == 0 && y < -1 ? 0xFFD8CCB8 : white) : fur.at(x, y, z, t));
            b.box(-2, -3, 3, 2, -1, 5, (x, y, z, t) -> Math.floorMod(z, 2) == 0 ? stripe : tabby);
            b.box(-4, -14, -4, 4, -8, 3, (x, y, z, t) -> {
               if (z == -4) {
                  boolean eye = (x == -3 || x == -2 || x == 1 || x == 2) && (y == -12 || y == -11);
                  if (eye) return (x == -3 || x == 1) && y == -12 ? 0xFFFFFFFF : 0xFF141418;
                  if (y == -10 && (x == -1 || x == 0)) return 0xFFF08AA0;
                  if (y >= -10) return white;
                  if (y <= -13 && Math.floorMod(x, 2) == 1) return stripe;
                  return tabby;
               }
               return y == -14 && Math.floorMod(x, 2) == 0 ? stripe : fur.at(x, y, z, t);
            });
            for (int[] p : new int[][]{{-4, -15}, {-3, -15}, {-4, -16}, {2, -15}, {3, -15}, {3, -16}}) {
               boolean inner = p[1] == -15 && (p[0] == -3 || p[0] == 2);
               b.set(p[0], p[1], -3, inner ? 0xFFF0A0B0 : tabby);
               b.set(p[0], p[1], -2, stripe);
            }
            for (int x : new int[]{-5, 4}) b.set(x, -10, -4, 0xFFE0E0E0);
            for (int x : new int[]{-2, -1, 0, 1}) b.set(x, 0, -2, 0xFFE0B060);
            wl = new Voxels();
            wr = new Voxels();
            wl.box(-9, -8, -1, -3, -3, 2, (x, y, z, t) -> x <= -7 && y >= -4 ? 0 : Math.floorMod(x, 2) == 0 ? stripe : pick(x, y, z, tabby, tabby2, 0.3F));
            wr.box(3, -8, -1, 9, -3, 2, (x, y, z, t) -> x >= 6 && y >= -4 ? 0 : Math.floorMod(x, 2) == 1 ? stripe : pick(x, y, z, tabby, tabby2, 0.3F));
            pl = new float[]{-3.0F, -7.5F, 0.5F};
            pr = new float[]{3.0F, -7.5F, 0.5F};
            flapUp = true;
            flapSpeed = 9.0F;
         }
         default -> {
            // Kiln: a walking brick kiln with fire in its mouth, ember eyes and a smoking chimney
            for (int x : new int[]{-3, 1}) b.box(x, -2, -1, x + 2, 0, 2, c(0xFF5A3A2A));
            b.box(-4, -10, -3, 4, -2, 3, (x, y, z, t) -> {
               if (z == -3 && y >= -5 && y <= -3 && x >= -2 && x <= 1) return y == -3 ? 0xFEFFD04A : 0xFEFF7A1A;
               if (z == -3 && y == -8 && (x == -2 || x == 1)) return 0xFEFFB03A;
               boolean mortar = Math.floorMod(y, 2) == 0 || Math.floorMod(x + (Math.floorMod(y, 4) == 1 ? 2 : 0), 4) == 0;
               return mortar ? 0xFF6A4A3A : pick(x, y, z, 0xFFC86A3A, 0xFFA8542E, 0.4F);
            });
            b.frustum(0.0F, 0.0F, -10.0F, -12.0F, 3.5F, 2.5F, (x, y, z, t) -> pick(x, y, z, 0xFFB0603A, 0xFF8A4A2E, 0.4F));
            b.box(1, -15, 0, 3, -12, 2, c(0xFF7A4A34));
            b.set(2, -16, 1, 0xFF8A8A8A);
            b.set(1, -17, 1, 0xFF6A6A6A);
         }
      }
      return new PetParts.Model(mesh(b), wl == null ? null : mesh(wl), wr == null ? null : mesh(wr), pl, pr, flapUp, flapSpeed, null, scale, flies(i));
   }

   /** A big-headed little person: shirt, pants, skin and hair (or a robot's plates, visor and chest light). */
   private static void chibi(Voxels b, int shirt, int shirt2, int pants, int skin, int hair, boolean robot) {
      for (int x : new int[]{-2, 0}) b.box(x, -4, -1, x + 2, 0, 1, (xx, y, z, t) -> y == -1 ? 0xFF2A2A30 : pants);
      b.box(-2, -9, -1, 2, -4, 1, (x, y, z, t) -> robot && z == -1 && y == -7 && (x == -1 || x == 0) ? 0xFE4AD8FF : pick(x, y, z, shirt, shirt2, 0.3F));
      for (int x : new int[]{-3, 2}) b.box(x, -9, -1, x + 1, -4, 1, (xx, y, z, t) -> y <= -7 ? shirt : skin);
      b.box(-3, -15, -3, 3, -9, 3, (x, y, z, t) -> {
         if (robot) {
            if (z == -3 && y >= -13 && y <= -12) return 0xFE4AD8FF;
            return y == -15 || Math.floorMod(x + z, 5) == 0 ? hair : skin;
         }
         if (y == -15 || z == 2 || y == -14 && (x == -3 || x == 2 || z >= 0)) return hair;
         if (z == -3 && y == -12) return x == -2 || x == 1 ? 0xFF1A1A2A : skin;
         if (z == -3 && y == -10 && x >= -1 && x <= 0) return 0xFFC87A6A;
         return skin;
      });
      if (robot) b.box(-0.5F, -18, -0.5F, 0.5F, -15, 0.5F, (x, y, z, t) -> y == -18 ? 0xFEFF4A4A : 0xFF5A606A);
   }

   /** A two-legged dinosaur: big head with teeth and tiny arms; the raptor is slimmer with stripes and claws. */
   private static void dino(Voxels b, int main, int alt, int belly, boolean raptor) {
      Voxels.Color skin = raptor ? (x, y, z, t) -> Math.floorMod(z, 3) == 0 && y < -8 ? alt : main : (x, y, z, t) -> pick(x, y, z, main, alt, 0.35F);
      for (int x : new int[]{-3, 1}) {
         b.box(x, -6, -1, x + 2, 0, 2, skin);
         b.box(x, -1, -3, x + 2, 0, -1, c(raptor ? 0xFF2A2A2A : alt));
      }
      b.ellipsoid(0.0F, -9.0F, 1.0F, raptor ? 2.4F : 3.2F, raptor ? 2.6F : 3.2F, 4.5F, (x, y, z, t) -> y >= -7 && z < 2 ? belly : skin.at(x, y, z, t));
      b.tube(new float[][]{{0.0F, -9.0F, 4.0F, raptor ? 1.8F : 2.4F}, {0.0F, -9.0F, 8.0F, 1.4F}, {0.0F, -9.5F, 12.0F, 0.7F}}, skin);
      int top = raptor ? -14 : -15;
      b.box(-2, top, -8, 2, top + 4, -2, (x, y, z, t) -> z == -8 && y == top + 1 && (x == -2 || x == 1) ? (raptor ? 0xFFFFD03A : 0xFF141414) : skin.at(x, y, z, t));
      b.box(-2, top + 4, -8, 2, top + 6, -3, (x, y, z, t) -> y == top + 4 && z == -8 ? (Math.floorMod(x, 2) == 0 ? 0xFFF4F0E4 : 0xFF6A1A1A) : y == top + 4 ? 0xFF6A1A1A : belly);
      for (int x : new int[]{-3, 2}) b.box(x, -9, -4, x + 1, -7, -3, skin);
      if (raptor) for (int x : new int[]{-3, 2}) b.set(x, -2, -3, 0xFFF0EADC);
   }

   /** A hand reaching out of a dirt mound: rotten skin and a torn sleeve, or bare bones. */
   private static void hand(Voxels b, int skin, int skin2, int sleeve, boolean bones) {
      b.ellipsoid(0.0F, 0.0F, 0.0F, 4.5F, 1.6F, 4.5F, (x, y, z, t) -> pick(x, y, z, 0xFF6A4A2A, 0xFF5A3E22, 0.4F));
      if (bones) {
         for (int x : new int[]{-1, 0}) b.box(x, -8, 0, x + 1, -1, 1, c(skin));
         b.box(-2, -10, -1, 2, -8, 1, (x, y, z, t) -> pick(x, y, z, skin, skin2, 0.3F));
         for (int f = 0; f < 4; f++) {
            int fx = -2 + f;
            b.box(fx, -14 + (f == 0 || f == 3 ? 1 : 0), 0, fx + 1, -10, 1, (x, y, z, t) -> Math.floorMod(y, 2) == 0 ? skin2 : skin);
         }
         b.box(2, -10, 0, 3, -9, 1, c(skin));
         b.set(3, -11, 0, skin);
      } else {
         b.box(-1.5F, -8, -1.5F, 1.5F, -1, 1.5F, (x, y, z, t) -> y >= -3 ? (Voxels.hash(x, y, z) < 0.3F ? 0 : sleeve) : pick(x, y, z, skin, skin2, 0.35F));
         b.box(-2, -11, -1, 2, -8, 1, (x, y, z, t) -> pick(x, y, z, skin, skin2, 0.35F));
         for (int f = 0; f < 4; f++) b.box(-2 + f, -14 + (f == 0 || f == 3 ? 1 : 0), -1, -1 + f, -11, 0, (x, y, z, t) -> y == -13 || y == -12 && Voxels.hash(x, 1, z) < 0.5F ? 0xFF3A2A1A : skin);
         b.box(2, -10, -1, 3, -9, 0, c(skin));
      }
   }

   /** A dog's look: fur colors, belly, head, saddle (0 none), ears (pointy or floppy), snout length, leg height, collar (0 none), stocky, fluffy, eyes, tail (0 straight, 1 wavy, 2 curled). */
   private record Dog(int fur, int fur2, int belly, int head, int saddle, boolean pointy, int snout, int legH, int collar, boolean stocky, boolean fluffy, int eye, int tail) {
   }

   private static void dog(Voxels b, Dog d) {
      int lh = d.legH(), bw = d.stocky() ? 3 : 2, hy = -lh - 7;
      Voxels.Color fur = (x, y, z, t) -> pick(x, y, z, d.fur(), d.fur2(), d.fluffy() ? 0.45F : 0.3F);
      for (int[] p : new int[][]{{-bw, -3}, {bw - 1, -3}, {-bw, 3}, {bw - 1, 3}}) b.box(p[0], -lh, p[1], p[0] + 1, 0, p[1] + 1, (x, y, z, t) -> y == -1 ? d.belly() : d.fur());
      b.box(-bw, -lh - 4, -4, bw, -lh, 5, (x, y, z, t) -> {
         if (y == -lh - 1 && z < 2) return d.belly();
         if (d.saddle() != 0 && y <= -lh - 3 && z > -3) return d.saddle();
         return fur.at(x, y, z, t);
      });
      int hw = d.stocky() ? 4 : 3;
      b.box(-hw, hy, -8, hw, hy + 5, -4, (x, y, z, t) -> {
         if (z == -8 && y == hy + 2 && (x == -2 || x == 1)) return d.eye();
         if (d.head() != d.fur() && z == -8) return d.head();
         return d.head() == d.fur() ? fur.at(x, y, z, t) : (z <= -6 ? d.head() : fur.at(x, y, z, t));
      });
      if (d.snout() > 0) b.box(-1, hy + 3, -8 - d.snout(), 1, hy + 5, -8, (x, y, z, t) -> y == hy + 3 && z == -8 - d.snout() ? 0xFF141414 : d.belly());
      else b.set(0, hy + 3, -9, 0xFF141414);
      if (d.pointy()) {
         for (int x : new int[]{-3, 2}) {
            b.box(x, hy - 2, -6, x + 1, hy, -5, c(d.saddle() != 0 ? d.saddle() : d.fur2()));
            if (lh >= 4) b.set(x, hy - 3, -6, d.fur2());
         }
      } else {
         for (int x : new int[]{-hw - 1, hw}) b.box(x, hy, -7, x + 1, hy + (d.fluffy() ? 5 : 4), -5, c(d.fur2()));
      }
      if (d.fluffy()) b.box(-3, hy + 4, -5, 3, hy + 7, -3, fur);
      if (d.collar() != 0) {
         b.box(-hw, hy + 5, -5, hw, hy + 6, -4, c(d.collar()));
         b.set(-1, hy + 6, -5, 0xFFFFD24A);
      }
      int ty = -lh - 3;
      int[][] tail = switch (d.tail()) {
         case 1 -> new int[][]{{0, ty, 5}, {0, ty, 6}, {0, ty + 1, 7}, {0, ty + 1, 8}};
         case 2 -> new int[][]{{0, ty - 1, 5}, {0, ty - 2, 5}, {0, ty - 3, 4}, {0, ty - 3, 3}};
         default -> new int[][]{{0, ty, 5}, {0, ty - 1, 6}, {0, ty - 2, 6}, {0, ty - 3, 5}};
      };
      for (int[] p : tail) b.set(p[0], p[1], p[2], d.fluffy() ? d.belly() : d.fur());
   }
}
