package com.voidcyan.client.cosmetic;

/**
 * The second batch of hands and shoes (LimbParts hands styles from LimbParts.HAND_MORE and boots from
 * LimbParts.BOOT_MORE on to here). One of each design: colors are changed with the color picker.
 * Hands in arm space: y down from the shoulder (-2) to the fist (10), x in [ax0, 1), -z forward.
 * Boots in leg space: y 0 to 12 with the sole at 12, x and z in [-2, 2), -z forward.
 */
final class MoreLimbs {
   static final String[] HANDS = {"Mittens", "Storm Hands", "Paws", "Crystal Fists"};
   static final String[] BOOTS = {"Penguin Shoes", "Orca Shoes", "Octopus Shoes", "Bunny Slippers", "Noble Boots", "Party Shoes", "Flippers", "Clogs"};
   static final int STORM = 1;

   private MoreLimbs() {
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 5, y * 3, z + 9) < chance ? b : a;
   }

   private static int glow(int rgb) {
      return 0xFE000000 | rgb & 0xFFFFFF;
   }

   static void buildHand(int i, int ax0, boolean left, Voxels v) {
      int ax1 = 1;
      switch (i) {
         case 0 -> {
            // Knitted mittens: a ribbed cuff, a striped knit and a thumb poking forward
            v.box(ax0, 5, -2, ax1, 7, 2, (x, y, z, t) -> Math.floorMod(x + z, 2) == 0 ? 0xFFF4F4F4 : 0xFFE0E0E4);
            v.box(ax0, 7, -2, ax1, 11, 2, (x, y, z, t) -> y == 8 ? 0xFFF4F4F4 : pick(x, y, z, 0xFFD02A3A, 0xFFC02434, 0.35F));
            v.box(ax0, 8, -3, ax0 + 1, 10, -2, (x, y, z, t) -> pick(x, y, z, 0xFFD02A3A, 0xFFC02434, 0.35F));
         }
         case STORM -> {
            // Hands of storm cloud: dark gray, crackling with glowing blue lightning (sparks fly off them)
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> Voxels.hash(x, y * 2, z) < 0.28F ? glow(0x8AE0FF) : pick(x, y, z, 0xFF3A3E4A, 0xFF4A4E5A, 0.4F));
         }
         case 2 -> {
            // Fluffy animal paws: soft fur, pink pads on the palm and three toe beans
            v.box(ax0 - 1, 6, -3, ax1 + 1, 11, 3, (x, y, z, t) -> {
               if ((x == ax0 - 1 || x == ax1) && (z == -3 || z == 2) || (x == ax0 - 1 || x == ax1) && y == 10) return 0;
               if (y == 10 && z >= -2 && z <= 1 && x > ax0 - 1 && x < ax1) return Math.floorMod(z, 2) == 0 ? 0xFFF4A0B8 : 0xFFE8D8C8;
               return pick(x, y, z, 0xFFE8D8C8, 0xFFDCCAB8, 0.4F);
            });
         }
         default -> {
            // Crystal Fists: hands of clear blue crystal with brighter shards jutting from the knuckles
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> pick(x, y, z, 0xFF6AC8F0, 0xFF8ADCFF, 0.4F));
            for (int x = ax0; x < ax1; x += 2) {
               v.set(x, 8, -3, glow(0xC8F4FF));
               v.set(x, 7, -4, glow(0xE8FCFF));
            }
         }
      }
   }

   static void buildBoot(int i, Voxels v) {
      switch (i) {
         case 0 -> {
            // Penguin shoes: a black body, a white belly on the front, little eyes, an orange beak and feet
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> z == -2 && x >= -1 && x < 1 && y >= 9 ? 0xFFF4F4F4 : pick(x, y, z, 0xFF16161C, 0xFF1E1E26, 0.3F));
            v.set(-2, 8, -3, 0xFFF4F4F4);
            v.set(1, 8, -3, 0xFFF4F4F4);
            v.box(-1, 9, -3, 1, 10, -2, c(0xFFF0A020));
            v.box(-2, 12, -4, 2, 13, 1, (x, y, z, t) -> z <= -3 && Math.floorMod(x, 2) == 1 ? 0 : 0xFFF08A1A);
         }
         case 1 -> {
            // Orca shoes: black with a white chin, white eye patches and a fin on top
            v.box(-2, 8, -3, 2, 12, 2, (x, y, z, t) -> {
               if (y >= 11 && z <= -1) return 0xFFF4F4F4;
               if (y == 9 && z == -2 && (x == -2 || x == 1)) return 0xFFF4F4F4;
               return pick(x, y, z, 0xFF14141A, 0xFF1C1C24, 0.3F);
            });
            v.box(-1, 6, 0, 1, 8, 1, c(0xFF14141A));
            v.set(-1, 5, 1, 0xFF14141A);
            v.box(-2, 12, -3, 2, 13, 2, c(0xFFF4F4F4));
         }
         case 2 -> {
            // Octopus shoes: a round purple head with spots, curling tentacles round the sole
            v.ellipsoid(0.0F, 9.5F, 0.0F, 2.6F, 2.6F, 2.6F, (x, y, z, t) -> {
               if (z <= -2 && y == 9 && (x == -2 || x == 1)) return 0xFF141414;
               return Voxels.hash(x, y, z) < 0.2F ? 0xFFC88AE0 : 0xFF9A4AC0;
            });
            int[][] tips = {{-3, -3}, {2, -3}, {-3, 2}, {2, 2}, {-1, -4}, {0, 3}};
            for (int[] p : tips) {
               v.set(p[0], 12, p[1], 0xFF8A3AB0);
               v.set(p[0] + Integer.signum(p[0] * 2 + 1), 11, p[1] + Integer.signum(p[1] * 2 + 1), 0xFFB070D8);
            }
         }
         case 3 -> {
            // Bunny slippers: fluffy white with floppy ears and a pink nose on the toe
            v.box(-2, 9, -4, 2, 13, 2, (x, y, z, t) -> pick(x, y, z, 0xFFF8F6F4, 0xFFEAE6E2, 0.35F));
            v.set(-1, 10, -5, 0xFFF08AB0);
            v.set(0, 10, -5, 0xFFF08AB0);
            for (int x : new int[]{-2, 1}) {
               v.box(x, 6, -3, x + 1, 9, -2, (xx, y, z, t) -> y < 8 ? 0xFFF4C0D0 : 0xFFF8F6F4);
               v.set(x, 6, -2, 0xFFF8F6F4);
            }
         }
         case 4 -> {
            // Noble boots: tall polished leather with a turned-down cuff, gold buckles and a heel
            v.box(-2, 2, -2, 2, 12, 2, (x, y, z, t) -> y == 7 ? 0xFF2A1A12 : pick(x, y, z, 0xFF3A2216, 0xFF46281A, 0.3F));
            v.box(-3, 1, -3, 3, 3, 3, (x, y, z, t) -> (x == -3 || x == 2) && (z == -3 || z == 2) ? 0 : 0xFF5A3420);
            v.set(-1, 7, -3, 0xFFE8C04A);
            v.set(0, 7, -3, 0xFFE8C04A);
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z >= 1 ? 0xFF1A100A : 0xFF2A1A12);
         }
         case 5 -> {
            // Party shoes: shiny gold with sparkle, a star on the toe
            v.box(-2, 9, -3, 2, 12, 2, (x, y, z, t) -> Voxels.hash(x, y, z) < 0.15F ? glow(0xFFF4B0) : pick(x, y, z, 0xFFE8B830, 0xFFF4CC4A, 0.4F));
            v.set(-1, 10, -4, glow(0xFFFFFF));
            v.box(-2, 12, -3, 2, 13, 2, c(0xFF1A1A1E));
         }
         case 6 -> {
            // Flippers: long webbed fins reaching forward
            v.box(-2, 9, -2, 2, 12, 2, (x, y, z, t) -> pick(x, y, z, 0xFF2A8AE0, 0xFF247AD0, 0.3F));
            v.box(-3, 12, -8, 3, 13, 2, (x, y, z, t) -> {
               if (z < -6 && (x == -3 || x == 2)) return 0;
               return Math.floorMod(x, 2) == 0 && z < -2 ? 0xFF1A6AC0 : 0xFF2A8AE0;
            });
         }
         default -> {
            // Wooden clogs: a chunky carved wooden shoe with a painted band
            v.box(-2, 9, -4, 2, 13, 2, (x, y, z, t) -> y == 10 && z <= -2 ? 0xFFD03A3A : Math.floorMod(y + z, 3) == 0 ? 0xFFD8AA6A : 0xFFE8BC7A);
            v.box(-1, 8, -2, 1, 9, 2, c(0xFFD8AA6A));
         }
      }
   }
}
