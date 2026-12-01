package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/**
 * Hands and boots as pixel-cube models (see Voxels). Built for the right arm / right leg and drawn mirrored on the left.
 * Arm space: pixels, y down from the shoulder (-2) to the fist (10), x [-3, 1) ([-2, 1) for slim arms), -z forward.
 * Leg space: y down from the hip (0) to the sole (12), x and z in [-2, 2); the right leg's outer side is -x.
 * The models hug the limb and are drawn scaled out a little, so they sit just over the skin's outer layer.
 */
public final class LimbParts {
   /** The first hands and boots built by MoreLimbs. */
   static final int HAND_MORE = 11, BOOT_MORE = 23;
   public static final String[] HANDS = PetParts.concat(new String[]{"Fire Hands", "Soul Fire Hands", "Pirate Hook", "Wooden Hand", "Boxing Gloves",
      "Robot Hands", "Ice Hands", "Golden Gauntlets", "Claws", "Ender Gauntlets", "Bone Hands"}, MoreLimbs.HANDS);
   public static final String[] BOOTS = PetParts.concat(new String[]{"Sneakers", "High Tops", "Cowboy Boots", "Rocket Boots", "Fire Boots", "Ice Skates", "Combat Boots", "Clown Shoes",
      "Winged Boots", "Warden Feet", "Kitsune Sandals", "Mage Slippers", "Dragon Claws", "Hooves", "Loafers", "Checker Slip-Ons", "Ender Claws", "Wind Sandals",
      "Kung Fu Shoes", "Ninja Tabi", "Straw Sandals", "Witch Boots", "Reaper Wraps"}, MoreLimbs.BOOTS);
   /** The set boots. */
   public static final int WARDEN_FEET = 9, KITSUNE_SANDALS = 10, MAGE_SLIPPERS = 11, DRAGON_CLAWS = 12, HOOVES = 13;
   /** High School pack shoes. */
   public static final int LOAFERS = 14, SLIP_ONS = 15;
   /** Ender Dragon and Wind set pieces. */
   public static final int ENDER_CLAWS = 16, WIND_SANDALS = 17, ENDER_HANDS = 9;
   /** The Anime collection. */
   public static final int KUNG_FU = 18, TABI = 19, STRAW_SANDALS = 20, WITCH_BOOTS = 21;
   /** The Reaper set. */
   public static final int BONE_HANDS = 10, REAPER_WRAPS = 22;
   private static final int FIRE = 0, SOUL = 1, ICE = 6;
   private static final int ROCKET = 3, FIRE_BOOTS = 4;
   private static final int[] FIRE_COLORS = {0xFFFFF2A0, 0xFFFFC23A, 0xFFFF7A10, 0xFFD83A08};
   private static final int[] SOUL_COLORS = {0xFFE8FCFF, 0xFF7FEAFF, 0xFF20B8F0, 0xFF1460C0};
   private static final int[] STORM_COLORS = {0xFFFFFFFF, 0xFFC8F4FF, 0xFF6AD0FF, 0xFF3A5AE0};
   private static final int STORM = HAND_MORE + MoreLimbs.STORM;

   private static final Map<Integer, List<float[]>> CACHE = new HashMap<>();

   private LimbParts() {
   }

   // ---------------- models ----------------

   static List<float[]> hand(int style, boolean slim, boolean left) {
      return Tints.quads(Tints.HANDS, style, rawHand(style, slim, left));
   }

   private static List<float[]> rawHand(int style, boolean slim, boolean left) {
      return CACHE.computeIfAbsent(style * 4 + (slim ? 2 : 0) + (left ? 1 : 0), k -> {
         Voxels v = new Voxels();
         buildHand(style, slim ? -2 : -3, left, v.core(slim ? -1 : -2, -1, -1, 0, 9, 1));
         List<float[]> q = new ArrayList<>();
         v.mesh(q, null);
         return q;
      });
   }

   static List<float[]> boot(int style) {
      return Tints.quads(Tints.BOOTS, style, rawBoot(style));
   }

   private static List<float[]> rawBoot(int style) {
      return CACHE.computeIfAbsent(1000 + style, k -> {
         Voxels v = new Voxels();
         buildBoot(style, v.core(-1, 1, -1, 1, 11, 1));
         List<float[]> q = new ArrayList<>();
         v.mesh(q, null);
         return q;
      });
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 11, y * 5, z - 3) < chance ? b : a;
   }

   private static int pick3(int x, int y, int z, int a, int b, int d) {
      float h = Voxels.hash(x * 3 + 7, y, z + 1);
      return h < 0.33F ? a : h < 0.66F ? b : d;
   }

   /** Glowing (0xFE alpha: drawn full bright) version of a color. */
   private static int glow(int rgb) {
      return 0xFE000000 | rgb & 0xFFFFFF;
   }

   private static void buildHand(int style, int ax0, boolean left, Voxels v) {
      int ax1 = 1;
      int hx = (int)Math.floor((ax0 + ax1) / 2.0F);
      if (style >= HAND_MORE) {
         MoreLimbs.buildHand(style - HAND_MORE, ax0, left, v);
         return;
      }
      switch (style) {
         case FIRE, SOUL -> {
            // Hands made of fire: glowing, hottest at the fingers, darker embers toward the wrist
            int[] p = style == FIRE ? FIRE_COLORS : SOUL_COLORS;
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> y <= 6 ? glow(p[3]) : y == 9 ? glow(pick(x, y, z, p[0], p[1], 0.5F)) : glow(pick3(x, y, z, p[1], p[2], p[2])));
         }
         case ENDER_HANDS -> {
            // Ender Gauntlets: big fists of ender light, a glowing band and a dark cuff, knuckles standing out in front
            v.box(ax0, 5, -2, ax1, 10, 2, (x, y, z, t) -> y == 5 ? 0xFF1A1026 : y == 6 ? glow(0xC838E8)
               : glow(pick(x, y, z, 0xFFE0FF, 0xFFB8F8, 0.4F)));
            for (int x = ax0; x < ax1; x++) v.set(x, 8, -3, glow(0xFF70F0));
         }
         case BONE_HANDS -> {
            // Bone Hands: skeleton hands, finger bones over black, knuckles standing out, bony fingertips past the hand
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> {
               if (y == 6) return 0xFFB8AE98;
               if ((z == -2 || z == 1) && Math.floorMod(x - ax0, 2) == 0) return y == 8 ? 0xFFF2EEE2 : 0xFFE0D8C4;
               return 0xFF101014;
            });
            for (int x = ax0; x < ax1; x += 2) {
               v.set(x, 10, -1, 0xFFE8E0CC);
               v.set(x, 11, -1, 0xFFD6CEBA);
            }
         }
         case 2 -> {
            // Pirate Hook on the right hand: leather cuff with a brass band, a steel hook curling forward
            if (left) return;
            v.box(ax0, 5, -2, ax1, 10, 2, (x, y, z, t) -> y == 5 ? 0xFFD9A030 : pick(x, y, z, 0xFF5A3A1E, 0xFF4A2E16, 0.35F));
            v.box(hx - 1, 10, -2, hx + 2, 11, 1, c(0xFF8A909A));
            int[][] hook = {{10, -1}, {11, -1}, {12, -1}, {13, -1}, {14, -2}, {14, -3}, {13, -4}, {12, -4}};
            for (int[] h : hook) v.set(hx, h[0], h[1], h[0] >= 14 ? 0xFFE4E8EE : 0xFFC0C6D0);
         }
         case 3 -> {
            // Wooden Hand on the right: carved planks, a dark leather strap with iron rivets, finger grooves
            if (left) return;
            v.box(ax0, 5, -2, ax1, 10, 2, (x, y, z, t) -> {
               if (y == 5) return (x + z) % 3 == 0 ? 0xFF9A9EA6 : 0xFF3A2414;
               if (y == 9 && z == -2 && Math.floorMod(x, 2) == 0) return 0xFF6E4E28;
               return y % 2 == 0 ? pick(x, y, z, 0xFFB48A50, 0xFFA07840, 0.3F) : pick(x, y, z, 0xFF9C7440, 0xFF8A6432, 0.3F);
            });
         }
         case 4 -> {
            // Boxing Gloves: puffy red with a white cuff and a thumb on the inside
            v.box(ax0 - 1, 5, -3, ax1 + 1, 11, 3, (x, y, z, t) -> {
               boolean corner = (x == ax0 - 1 || x == ax1) && (z == -3 || z == 2) || y == 10 && (x == ax0 - 1 || x == ax1 || z == -3 || z == 2);
               if (corner) return 0;
               return y <= 6 ? pick(x, y, z, 0xFFF2F2F2, 0xFFE0E0E0, 0.3F) : pick(x, y, z, 0xFFD8202A, 0xFFB81822, 0.3F);
            });
            v.box(ax1 + 1, 7, -2, ax1 + 2, 9, 0, c(0xFFC81C26));
         }
         case 5 -> {
            // Robot Hands: steel plates, glowing seams at the wrist and knuckles, split fingers
            v.box(ax0, 4, -2, ax1, 10, 2, (x, y, z, t) -> {
               if (y == 4 || y == 8) return glow(0x30E0FF);
               if (y == 9 && Math.floorMod(x, 2) == 0) return 0xFF4A5058;
               return pick(x, y, z, 0xFF8C939E, 0xFF6E7580, 0.4F);
            });
         }
         case ICE -> {
            // Ice Hands: frosted glowing ice with crystal spikes on the outside and the knuckles
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> glow(pick3(x, y, z, 0xBDEFFF, 0x7FD4F8, 0xE8FAFF)));
            v.set(ax0 - 1, 7, 0, glow(0xD8F6FF));
            v.set(ax0 - 1, 8, 0, glow(0xD8F6FF));
            v.set(ax0 - 2, 7, 0, glow(0xFFFFFF));
            v.set(ax0 - 1, 7, -1, glow(0xA8E8FF));
            for (int x = ax0; x < ax1; x += 2) v.set(x, 9, -3, glow(0xFFFFFF));
         }
         case 7 -> {
            // Golden Gauntlets: gold plates with dark trims, knuckle guards and a ruby
            v.box(ax0, 3, -2, ax1, 10, 2, (x, y, z, t) -> y == 3 || y == 7 ? 0xFFA07010 : pick(x, y, z, 0xFFE8B830, 0xFFC8961E, 0.35F));
            for (int x = ax0; x < ax1; x++) v.set(x, 8, -3, x % 2 == 0 ? 0xFFFFD866 : 0xFFE8B830);
            v.set(ax0 - 1, 5, 0, glow(0xFF2A3A));
            v.set(ax0 - 1, 5, -1, 0xFFA07010);
            v.set(ax0 - 1, 5, 1, 0xFFA07010);
         }
         default -> {
            // Claws: a dark hand with three bone claws curving out past the fingers
            v.box(ax0, 6, -2, ax1, 10, 2, (x, y, z, t) -> pick(x, y, z, 0xFF2A1A30, 0xFF3A2440, 0.4F));
            for (int x = ax0; x < ax1; x += 2) {
               v.set(x, 10, -2, 0xFFE8E0C8);
               v.set(x, 11, -2, 0xFFF0EAD8);
               v.set(x, 12, -3, 0xFFFAF6EC);
            }
         }
      }
   }

   private static void buildBoot(int style, Voxels v) {
      if (style >= BOOT_MORE) {
         MoreLimbs.buildBoot(style - BOOT_MORE, v);
         return;
      }
      switch (style) {
         case 0 -> {
            // Sneakers: white leather, a two-step side stripe, laces, red heel tab, chunky sole
            v.box(-2, 9, -2, 2, 12, 2, (x, y, z, t) -> {
               boolean side = x == -2 || x == 1;
               if (side && (y == 10 && z >= -1 || y == 11 && z <= 0)) return 0xFF2A6AE0;
               if (y == 9 && z == -2 && x >= -1 && x < 1) return 0xFFB0B0B8;
               if (y == 9 && z == 1) return 0xFFE0302A;
               return pick(x, y, z, 0xFFF4F4F4, 0xFFE8E8EC, 0.3F);
            });
            v.box(-2, 10, -3, 2, 12, -2, c(0xFFF0F0F0));
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z == -3 || z == 1 ? 0xFFD8D8DC : 0xFFE8E8EC);
         }
         case 1 -> {
            // High Tops: red and black panels up the ankle, white laces, a white star patch, white sole
            v.box(-2, 6, -2, 2, 12, 2, (x, y, z, t) -> {
               if (z == -2 && x >= -1 && x < 1 && y >= 7 && y <= 10) return y % 2 == 0 ? 0xFFF4F4F4 : 0xFF1A1A1E;
               if (x == -2 && y == 7 && z == 0) return 0xFFF4F4F4;
               return z >= 0 && y >= 8 ? 0xFF1A1A1E : pick(x, y, z, 0xFFD02030, 0xFFB81828, 0.3F);
            });
            v.box(-2, 10, -3, 2, 12, -2, c(0xFFD02030));
            v.box(-2, 12, -3, 2, 13, 2, c(0xFFF2F2F2));
         }
         case 2 -> {
            // Cowboy Boots: stitched brown leather, a pointed toe, a heel and a silver spur
            v.box(-2, 5, -2, 2, 12, 2, (x, y, z, t) -> y == 7 ? 0xFFA06A34 : pick(x, y, z, 0xFF7A4A22, 0xFF6A3E1C, 0.3F));
            v.box(-1, 10, -4, 1, 12, -2, c(0xFF7A4A22));
            v.box(-2, 12, 0, 2, 13, 2, c(0xFF3A2210));
            v.box(-1, 12, -4, 1, 13, 0, c(0xFF4A2C14));
            v.set(-1, 11, 2, 0xFFC0C4CC);
            v.set(-1, 11, 3, glow(0xFFE070));
         }
         case ROCKET -> {
            // Rocket Boots: steel with a red band, a thruster on the heel glowing at the nozzle
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> y == 8 ? 0xFFD03030 : pick(x, y, z, 0xFFB8BEC8, 0xFF9CA4B0, 0.35F));
            v.box(-1, 9, 2, 1, 12, 3, (x, y, z, t) -> y == 11 ? glow(0x40E0FF) : 0xFF505660);
            v.box(-2, 12, -2, 2, 13, 2, c(0xFF3A3E46));
         }
         case FIRE_BOOTS -> {
            // Fire Boots: charred leather split by glowing ember cracks
            v.box(-2, 8, -2, 2, 12, 2, (x, y, z, t) -> Voxels.hash(x, y + 3, z) < 0.3F ? glow(pick(x, y, z, 0xFF7A10, 0xFFC23A, 0.4F)) : 0xFF2A1A16);
            v.box(-2, 12, -2, 2, 13, 2, c(0xFF1A100C));
         }
         case 5 -> {
            // Ice Skates: white boot, gray laces, a steel blade curling up at the front
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> z == -2 && x >= -1 && x < 1 && y >= 8 && y <= 10 && y % 2 == 0 ? 0xFF9CA4B0 : pick(x, y, z, 0xFFF2F4F8, 0xFFE4E8EE, 0.3F));
            v.set(-1, 12, -2, 0xFF8A909A);
            v.set(-1, 12, 1, 0xFF8A909A);
            for (int z = -3; z <= 2; z++) v.set(-1, 13, z, 0xFFD0D8E4);
            v.set(-1, 12, -3, 0xFFE4ECF4);
         }
         case 6 -> {
            // Combat Boots: black leather, laces up the front, a toe cap, a thick treaded sole
            v.box(-2, 5, -2, 2, 12, 2, (x, y, z, t) -> z == -2 && x >= -1 && x < 1 && y >= 6 && y <= 10 && y % 2 == 0 ? 0xFF8A8A92 : pick(x, y, z, 0xFF1E1E22, 0xFF26262C, 0.4F));
            v.box(-2, 10, -3, 2, 12, -2, c(0xFF222226));
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> Math.floorMod(z, 2) == 0 ? 0xFF101012 : 0xFF18181C);
         }
         case 7 -> {
            // Clown Shoes: huge round red toes, a yellow bow, white soles
            v.box(-2, 9, -2, 2, 12, 2, c(0xFFD8202A));
            v.box(-3, 10, -7, 3, 12, -2, (x, y, z, t) -> (x == -3 || x == 2) && (z == -7 || y == 10) ? 0 : pick(x, y, z, 0xFFD8202A, 0xFFC01822, 0.3F));
            v.box(-3, 12, -7, 3, 13, 2, (x, y, z, t) -> (x == -3 || x == 2) && z <= -6 ? 0 : 0xFFF4F4F4);
            v.box(-2, 8, -3, 2, 9, -2, c(0xFFFFD24A));
         }
         case WARDEN_FEET -> {
            // Warden Feet: dark sculk feet with wide toes and soul spots glowing at the ankles
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> y == 8 && x == -2 && z == 0 ? glow(0x30E8F0) : Voxels.hash(x, y, z) > 0.8F ? 0xFF1E5A64 : 0xFF0E2A33);
            v.box(-2, 10, -4, 2, 13, -2, (x, y, z, t) -> y == 10 && Math.floorMod(x, 2) == 1 ? 0 : pick(x, y, z, 0xFF12343E, 0xFF0E2A33, 0.4F));
            v.box(-2, 12, -2, 2, 13, 2, c(0xFF061418));
         }
         case KITSUNE_SANDALS -> {
            // Kitsune Sandals: white split-toe socks, a red thong strap and tall wooden geta
            v.box(-2, 8, -2, 2, 12, 2, (x, y, z, t) -> z == -2 && x == -1 && y >= 10 ? 0xFFC8C8CC : pick(x, y, z, 0xFFF6F4F0, 0xFFEAE6E0, 0.3F));
            v.box(-2, 11, -3, 2, 12, -2, (x, y, z, t) -> x == -1 ? 0xFFC81C2A : 0xFFF6F4F0);
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> pick(x, y, z, 0xFF9A6A3A, 0xFF8A5C30, 0.3F));
         }
         case MAGE_SLIPPERS -> {
            // Mage Slippers: purple with a gold cuff and a curled toe ending in a gold bobble
            v.box(-2, 9, -2, 2, 12, 2, (x, y, z, t) -> y == 9 ? 0xFFE8B830 : pick(x, y, z, 0xFF3A1E6A, 0xFF4A2680, 0.35F));
            v.box(-2, 11, -4, 2, 12, -2, (x, y, z, t) -> (x == -2 || x == 1) && z == -4 ? 0 : 0xFF4A2680);
            v.set(-1, 10, -5, 0xFF4A2680);
            v.set(0, 10, -5, 0xFF4A2680);
            v.set(-1, 9, -5, 0xFFE8B830);
            v.set(0, 9, -5, 0xFFE8B830);
            v.box(-2, 12, -4, 2, 13, 2, c(0xFF24123A));
         }
         case DRAGON_CLAWS -> {
            // Dragon Claws: green scaly feet with a tan sole and bone claws
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> Math.floorMod(x + (Math.floorMod(y, 4) >= 2 ? 1 : 0), 2) == 0 && y % 2 == 0 ? 0xFF4AA060
               : pick(x, y, z, 0xFF1E5A3A, 0xFF2A7A4A, 0.4F));
            v.box(-2, 10, -3, 2, 12, -2, c(0xFF2A7A4A));
            v.box(-2, 12, -3, 2, 13, 2, c(0xFFC8A860));
            for (int x : new int[]{-2, 1}) {
               v.set(x, 11, -4, 0xFFE8E0C8);
               v.set(x, 12, -4, 0xFFF4EEDC);
               v.set(x, 12, -5, 0xFFD0C6B0);
            }
            v.set(-1, 7, 2, 0xFFE8E0C8);
         }
         case HOOVES -> {
            // Hooves: shaggy dark fur down the shin into split black hooves
            v.box(-2, 5, -2, 2, 10, 2, (x, y, z, t) -> pick(x, y, z, 0xFF3A2A1E, 0xFF2A1E16, 0.45F));
            for (int y = 5; y <= 9; y++) if (Voxels.hash(y, 3, 61) > 0.5F) v.set(-3, y, Math.floorMod(y, 3) - 1, 0xFF4A3424);
            v.box(-2, 10, -2, 2, 13, 2, (x, y, z, t) -> z == -2 && (x == -1 || x == 0) && y >= 11 ? 0 : y == 10 ? 0xFF2A2420 : 0xFF141210);
         }
         case ENDER_CLAWS -> {
            // Ender Claws: dark scaled feet with a band of ender light and glowing claws
            v.box(-2, 7, -2, 2, 12, 2, (x, y, z, t) -> y == 8 ? glow(0xC838E8) : pick(x, y, z, 0xFF140C1E, 0xFF1C1228, 0.4F));
            v.box(-2, 10, -3, 2, 12, -2, c(0xFF1C1228));
            v.box(-2, 12, -3, 2, 13, 2, c(0xFF0A0610));
            for (int x : new int[]{-2, 0, 1}) {
               v.set(x, 11, -4, glow(0xFF70F0));
               v.set(x, 12, -4, glow(0xFFE0FF));
               v.set(x, 12, -5, glow(0xFF70F0));
            }
         }
         case WIND_SANDALS -> {
            // Wind Sandals: white sandals tied with teal, little glowing wings at the ankles
            v.box(-2, 10, -2, 2, 12, 2, (x, y, z, t) -> y == 10 ? 0xFF4AB0A4 : pick(x, y, z, 0xFFF4FAFA, 0xFFE6F2F2, 0.35F));
            v.box(-2, 11, -3, 2, 12, -2, c(0xFFF4FAFA));
            v.box(-2, 12, -3, 2, 13, 2, c(0xFFB8C8CC));
            int[][] wing = {{-3, 9, 0}, {-3, 9, 1}, {-4, 8, 1}, {-4, 8, 2}, {-5, 7, 2}, {-5, 7, 3}};
            for (int[] w : wing) v.set(w[0], w[1], w[2], w[0] <= -4 ? glow(0xC8FFFF) : 0xFFF8FFFF);
         }
         case LOAFERS -> {
            // Loafers: polished brown leather, a strap across the top with a gold coin, navy socks, a dark heel
            v.box(-2, 8, -2, 2, 10, 2, (x, y, z, t) -> pick(x, y, z, 0xFF1E2A50, 0xFF243058, 0.3F));
            v.box(-2, 10, -2, 2, 12, 2, (x, y, z, t) -> y == 10 && z == -2 ? 0xFF3A1E0E : pick(x, y, z, 0xFF6A3A1C, 0xFF5A3016, 0.3F));
            v.box(-2, 11, -3, 2, 12, -2, (x, y, z, t) -> pick(x, y, z, 0xFF6A3A1C, 0xFF5A3016, 0.3F));
            v.set(-1, 10, -3, 0xFF3A1E0E);
            v.set(0, 10, -3, 0xFFE8B830);
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z == 1 ? 0xFF1A0E06 : 0xFF2A1A10);
         }
         case SLIP_ONS -> {
            // Checker Slip-Ons: black and white checkerboard canvas, a black collar, a white sole with a gray stripe
            v.box(-2, 9, -2, 2, 12, 2, (x, y, z, t) -> y == 9 ? 0xFF1A1A1E : (x + y + z & 1) == 0 ? 0xFFF4F4F4 : 0xFF1A1A1E);
            v.box(-2, 10, -3, 2, 12, -2, (x, y, z, t) -> (x + y & 1) == 0 ? 0xFFF4F4F4 : 0xFF1A1A1E);
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z == -3 || z == 1 ? 0xFFF4F4F4 : 0xFFE8E8EC);
         }
         case KUNG_FU -> {
            // Kung Fu Shoes: black cloth slip-ons with a strap over the top, white socks, a thick white sole
            v.box(-2, 8, -2, 2, 10, 2, (x, y, z, t) -> pick(x, y, z, 0xFFF4F4F2, 0xFFE6E6E2, 0.3F));
            v.box(-2, 10, -2, 2, 12, 2, (x, y, z, t) -> y == 10 && z == -2 ? 0xFF34343C : pick(x, y, z, 0xFF18181C, 0xFF202026, 0.35F));
            v.box(-2, 11, -3, 2, 12, -2, c(0xFF1C1C22));
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z == 1 ? 0xFFD8D8DC : 0xFFF2F2F2);
         }
         case TABI -> {
            // Ninja Tabi: dark split-toe boots, white tape wound round the ankle, a thin black sole
            v.box(-2, 6, -2, 2, 12, 2, (x, y, z, t) -> y <= 8 ? (y & 1) == 0 ? 0xFFE8E4DA : 0xFFC8C2B4 : pick(x, y, z, 0xFF1E2230, 0xFF262A3A, 0.35F));
            v.box(-2, 11, -3, 2, 12, -2, (x, y, z, t) -> x == -1 ? 0 : 0xFF1E2230);
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> z == -3 && x == -1 ? 0 : 0xFF0E0E12);
         }
         case STRAW_SANDALS -> {
            // Straw Sandals: a woven straw sole with red straps over bare feet
            v.box(-2, 12, -3, 2, 13, 2, (x, y, z, t) -> (x + z & 1) == 0 ? 0xFFDCBC6A : 0xFFC8A458);
            v.box(-2, 10, -3, 2, 12, 2, (x, y, z, t) -> {
               boolean side = x == -2 || x == 1;
               if (y == 11 && z == -3 && x == -1) return 0xFFB02020;
               if (y == 11 && z == -2) return 0xFFB02020;
               if (side && z == 0) return 0xFF8A1818;
               return 0;
            });
         }
         case REAPER_WRAPS -> {
            // Reaper Wraps: feet bound in black rags, loose strips hanging off the ankle
            v.box(-2, 6, -2, 2, 12, 2, (x, y, z, t) -> Math.floorMod(y + (x + z) / 2, 2) == 0 ? 0xFF1A1A20 : 0xFF26262E);
            v.box(-2, 12, -3, 2, 13, 2, c(0xFF0A0A0E));
            v.set(-3, 8, 0, 0xFF1A1A20);
            v.set(-3, 9, 0, 0xFF1A1A20);
            v.set(-3, 10, 1, 0xFF26262E);
            v.set(1, 9, 2, 0xFF1A1A20);
            v.set(1, 10, 2, 0xFF26262E);
         }
         case WITCH_BOOTS -> {
            // Witch Boots: purple and black striped stockings into pointed black boots with a curled toe and a silver buckle
            v.box(-2, 4, -2, 2, 8, 2, (x, y, z, t) -> (y & 1) == 0 ? 0xFF6A2A9A : 0xFF16121C);
            v.box(-2, 8, -2, 2, 12, 2, (x, y, z, t) -> y == 8 ? 0xFF2A2230 : z == -2 && y == 10 && (x == -1 || x == 0) ? 0xFFC8CCD4 : pick(x, y, z, 0xFF16121C, 0xFF1E1826, 0.35F));
            v.box(-2, 11, -4, 2, 12, -2, (x, y, z, t) -> (x == -2 || x == 1) && z == -4 ? 0 : 0xFF1E1826);
            v.set(-1, 10, -5, 0xFF1E1826);
            v.set(0, 10, -5, 0xFF1E1826);
            v.set(-1, 9, -5, 0xFF2A2230);
            v.box(-2, 12, -4, 2, 13, 2, (x, y, z, t) -> z == 1 ? 0xFF0A080C : 0xFF100C14);
         }
         default -> {
            // Winged Boots: gold with dark straps, little white wings at the ankles sweeping back
            v.box(-2, 6, -2, 2, 12, 2, (x, y, z, t) -> y == 8 || y == 11 ? 0xFFA07010 : pick(x, y, z, 0xFFE8B830, 0xFFC8961E, 0.35F));
            v.box(-2, 12, -2, 2, 13, 2, c(0xFF8A600E));
            int[][] wing = {{-3, 7, 0}, {-3, 8, 0}, {-3, 7, 1}, {-4, 6, 1}, {-4, 7, 1}, {-4, 7, 2}, {-5, 5, 2}, {-5, 6, 2}, {-5, 6, 3}, {-6, 5, 3}};
            for (int[] w : wing) v.set(w[0], w[1], w[2], w[0] <= -5 ? 0xFFE0E6F0 : 0xFFF8F8FF);
         }
      }
   }

   // ---------------- drawing ----------------

   /** Drawn a little larger than the limb around its axis, so it clears the skin's outer layer (and leggings when worn). */
   private static void scaleOut(MatrixStack m, float cx, float topY, float width, float out) {
      float s = 1.0F + 2.0F * out / width;
      m.translate(cx / 16.0F, topY / 16.0F, 0.0F);
      m.scale(s, 1.0F + out / 12.0F, s);
      m.translate(-cx / 16.0F, -topY / 16.0F, 0.0F);
   }

   /** Both hands on a posed player model (third person and the wardrobe stage). */
   static void drawHands(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean slim,
                         ModelPart rightArm, ModelPart leftArm, float time, int seed) {
      for (int side = 0; side < 2; side++) {
         ModelPart arm = side == 0 ? rightArm : leftArm;
         if (!arm.visible) continue;
         m.push();
         arm.applyTransform(m);
         drawHand(m, queue, layer, light, style, slim, side == 1, time, seed + side * 17);
         m.pop();
      }
   }

   /** One hand in arm space (the arm's transform already applied). */
   static void drawHand(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean slim, boolean left, float time, int seed) {
      List<float[]> q = hand(style, slim, left);
      boolean flames = style == FIRE || style == SOUL || style == STORM;
      if (q.isEmpty() && !flames) return;
      int ax0 = slim ? -2 : -3;
      m.push();
      if (left) m.scale(-1.0F, 1.0F, 1.0F);
      scaleOut(m, (ax0 + 1) / 2.0F, -2.0F, 1 - ax0, 0.33F);
      if (!q.isEmpty()) queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, false));
      if (flames) {
         int[] p = style == FIRE ? FIRE_COLORS : style == STORM ? STORM_COLORS : SOUL_COLORS;
         queue.submitCustom(m, layer, (e, vc) -> flames(vc, e, time, seed, ax0 - 0.4F, 1.4F, -2.4F, 2.4F, 9.5F, 3.0F, p, 11, 1.25F));
      }
      m.pop();
   }

   /** Both boots on a posed player model. */
   static void drawBoots(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean leggings,
                         ModelPart rightLeg, ModelPart leftLeg, float time, int seed) {
      List<float[]> q = boot(style);
      for (int side = 0; side < 2; side++) {
         ModelPart leg = side == 0 ? rightLeg : leftLeg;
         if (!leg.visible) continue;
         int s = seed + side * 23;
         m.push();
         leg.applyTransform(m);
         if (side == 1) m.scale(-1.0F, 1.0F, 1.0F);
         // Leggings reach down over the ankle: sit outside them too
         scaleOut(m, 0.0F, 0.0F, 4.0F, leggings ? 0.6F : 0.33F);
         queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, false));
         if (style == FIRE_BOOTS) {
            queue.submitCustom(m, layer, (e, vc) -> flames(vc, e, time, s, -2.4F, 2.4F, -2.4F, 2.4F, 12.5F, 6.0F, FIRE_COLORS, 12, 1.2F));
         } else if (style == ROCKET) {
            queue.submitCustom(m, layer, (e, vc) -> exhaust(vc, e, time, s));
         }
         m.pop();
      }
   }

   /**
    * Flickering flame bits rising from the box [x0, x1] x [z0, z1] at height yStart up to yEnd (pixels, y down), shrinking
    * and cooling (colors[0] hottest) as they go. Full bright.
    */
   private static void flames(VertexConsumer vc, MatrixStack.Entry e, float time, int seed, float x0, float x1, float z0, float z1, float yStart, float yEnd,
                              int[] colors, int count, float size) {
      for (int i = 0; i < count; i++) {
         float speed = 1.1F + Voxels.hash(i, seed, 3) * 0.9F;
         float ph = (time * speed + Voxels.hash(i, seed, 7)) % 1.0F;
         // Each flame bit starts at a fresh spot every cycle
         int cycle = (int)(time * speed + Voxels.hash(i, seed, 7));
         float fx = x0 + (x1 - x0) * Voxels.hash(i, cycle, seed);
         float fz = z0 + (z1 - z0) * Voxels.hash(cycle, i, seed + 1);
         float fy = yStart + (yEnd - yStart) * ph;
         float sway = MathHelper.sin(time * 6.0F + i) * 0.35F;
         float s = size * (1.0F - ph * 0.85F);
         int col = colors[Math.min(colors.length - 1, (int)(ph * colors.length))];
         cube(vc, e, fx + sway - s / 2.0F, fy - s / 2.0F, fz - s / 2.0F, s, col);
      }
   }

   /** Rocket Boots: a blue-white jet from the heel thruster, fading to orange. */
   private static void exhaust(VertexConsumer vc, MatrixStack.Entry e, float time, int seed) {
      int[] cols = {0xFFE8FCFF, 0xFF7FEAFF, 0xFFFFB04A, 0xFFFF6A10};
      for (int i = 0; i < 8; i++) {
         float ph = (time * 2.6F + i / 8.0F + Voxels.hash(i, seed, 2) * 0.1F) % 1.0F;
         float s = 1.4F * (1.0F - ph * 0.7F);
         float jx = (Voxels.hash(i, (int)(time * 10.0F), seed) - 0.5F) * 0.8F;
         cube(vc, e, jx - s / 2.0F, 12.0F + ph * 4.5F - s / 2.0F, 2.5F - s / 2.0F, s, cols[Math.min(3, (int)(ph * 4))]);
      }
   }

   private static final FastXf XF = new FastXf();

   /** A full-bright cube, corner (x, y, z) and edge size in pixels; faces turned away from the camera are skipped. */
   private static void cube(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, float size, int argb) {
      float k = 1.0F / 16.0F;
      float a = x * k, b = y * k, c = z * k, d = (x + size) * k, f = (y + size) * k, g = (z + size) * k;
      FastXf t = XF.set(e, com.voidcyan.client.module.PlayerShaderFill.inWorld());
      boolean all = !t.cull;
      int lit = GlowShapes.FULL_BRIGHT;
      if (all || t.cz < c) face(vc, t, a, b, c, a, f, c, d, f, c, d, b, c, argb, lit, 15);
      if (all || t.cz > g) face(vc, t, a, b, g, d, b, g, d, f, g, a, f, g, argb, lit, 12);
      if (all || t.cx < a) face(vc, t, a, b, c, a, b, g, a, f, g, a, f, c, argb, lit, 3);
      if (all || t.cx > d) face(vc, t, d, b, c, d, f, c, d, f, g, d, b, g, argb, lit, 0);
      if (all || t.cy < b) face(vc, t, a, b, c, d, b, c, d, b, g, a, b, g, argb, lit, 9);
      if (all || t.cy > f) face(vc, t, a, f, c, a, f, g, d, f, g, d, f, c, argb, lit, 6);
   }

   private static void face(VertexConsumer vc, FastXf t, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3,
                            float y3, float z3, int argb, int light, int ax) {
      t.vertex(vc, x0, y0, z0, argb, 0.5F, 0.5F, light, ax);
      t.vertex(vc, x1, y1, z1, argb, 0.5F, 0.5F, light, ax);
      t.vertex(vc, x2, y2, z2, argb, 0.5F, 0.5F, light, ax);
      t.vertex(vc, x3, y3, z3, argb, 0.5F, 0.5F, light, ax);
   }

   /** First person: your hand cosmetic on the vanilla arm (its parent transform is on the stack). */
   public static void firstPerson(MatrixStack m, OrderedRenderCommandQueue queue, int light, ModelPart arm, boolean left) {
      if (!Cosmetics.handsEnabled || !Cosmetics.handsFirstPerson) return;
      net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
      boolean slim = mc.player != null && mc.player.getSkin().model() == net.minecraft.entity.player.PlayerSkinType.SLIM;
      float time = (float)(System.currentTimeMillis() % 3_600_000L / 1000.0);
      m.push();
      arm.applyTransform(m);
      drawHand(m, queue, net.minecraft.client.render.RenderLayers.entityCutoutNoCull(CosmeticTextures.white()), light, Cosmetics.handsStyle, slim, left, time,
         left ? 17 : 0);
      m.pop();
   }

   // ---------------- wardrobe icons ----------------

   /** The right hand on a forearm stub, for the wardrobe card. */
   static void emitHand(int style, HatParts.Sink s) {
      Voxels arm = new Voxels();
      arm.box(-3, 3, -2, 1, 10, 2, (x, y, z, t) -> y < 5 ? 0xFF5A7AA0 : 0xFFE0B48C);
      List<float[]> base = new ArrayList<>();
      arm.mesh(base, null);
      for (float[] q : base) HatParts.emit(q, s);
      List<float[]> q = hand(style, false, false);
      for (float[] f : q) HatParts.emit(outward(f, -1.0F, 0.33F), s);
   }

   /** Both hands on an outfit's arms (ArmorParts.emitOutfit), for a set's wardrobe card. */
   static void emitHandsOnOutfit(int style, HatParts.Sink s) {
      List<float[]> q = new ArrayList<>();
      for (float[] f : hand(style, false, false)) q.add(outward(f, -1.0F, 0.5F));
      for (int side = 0; side < 2; side++) {
         net.minecraft.client.util.math.MatrixStack a = new net.minecraft.client.util.math.MatrixStack();
         a.translate((side == 0 ? -5.0F : 5.0F) / 16.0F, 2.0F / 16.0F, 0.0F);
         if (side == 1) a.scale(-1.0F, 1.0F, 1.0F);
         ArmorParts.emit(q, a, side == 1, s);
      }
   }

   /** A boot on a shin stub, for the wardrobe card. */
   static void emitBoot(int style, HatParts.Sink s) {
      Voxels leg = new Voxels();
      leg.box(-2, 5, -2, 2, 12, 2, (x, y, z, t) -> 0xFF3A4A6A);
      List<float[]> base = new ArrayList<>();
      leg.mesh(base, null);
      for (float[] q : base) HatParts.emit(q, s);
      for (float[] f : boot(style)) HatParts.emit(outward(f, 0.0F, 0.33F), s);
   }

   /** A quad pushed out from the limb axis like scaleOut, so icons don't z-fight with the stub. */
   private static float[] outward(float[] q, float cxPx, float out) {
      float[] r = q.clone();
      float s = 1.0F + 2.0F * out / 4.0F, cx = cxPx / 16.0F;
      for (int i = 0; i < 4; i++) {
         r[i * 3] = cx + (q[i * 3] - cx) * s;
         r[i * 3 + 2] = q[i * 3 + 2] * s;
      }
      return r;
   }
}
