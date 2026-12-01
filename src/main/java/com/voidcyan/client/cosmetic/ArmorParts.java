package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Helmets, chestplates and leggings as pixel-cube models (see Voxels), built skin-tight on the head, body, right arm and
 * right leg (the left side is drawn mirrored) and drawn grown a little past the skin's outer layer, like real armor.
 * Head space: x and z in [-4, 4), y from the crown (-8) to the neck (0), face at z = -4. Body: x [-4, 4), y [0, 12),
 * z [-2, 2). Arm: x [-3, 1) ([-2, 1) slim; the outer side is the low x), y [-2, 10). Leg: x and z [-2, 2), y [0, 12),
 * outer side x = -2. The cosmetic sets' pieces (the Warden, Kitsune, Mage, Dragon and the rest) are built in
 * SetArmor.
 */
public final class ArmorParts {
   public static final String[] HELMETS = {"Knight Helm", "Viking Helm", "Samurai Kabuto", "Astronaut", "Spartan Helm", "Jack-o'-Lantern", "Diving Helmet",
      "Cyber Helmet", "Pharaoh", "Dragon Skull", "Warden Head", "Kitsune Mask", "Deer Skull", "Ender Dragon Head", "Wind Hood", "Reaper Hood"};
   public static final String[] CHESTS = {"Knight Armor", "Viking Mail", "Samurai Armor", "Space Suit", "Spartan Cuirass", "Tuxedo", "Hoodie", "Cyber Armor",
      "Pharaoh Collar", "Dragon Scale", "Warden Chest", "Kitsune Robe", "Mage Robe", "Wendigo Cloak", "Varsity Jacket", "Graphic Tee", "Flannel", "Sweater Vest",
      "School Blazer", "Basketball Jersey", "Ender Dragon Armor", "Wind Robe", "Training Gi", "Shinobi Garb", "Captain's Coat", "Skeleton Suit",
      "Cloud Vest", "Torn Gi", "Flame Cloak", "Thobe", "Sarape", "Reaper Cloak", "Maid Dress"};
   public static final String[] LEGGINGS = {"Knight Greaves", "Viking Trousers", "Samurai Hakama", "Space Pants", "Spartan Greaves", "Ripped Jeans", "Track Pants",
      "Cyber Legs", "Pharaoh Kilt", "Dragon Scale", "Warden Legs", "Kitsune Hakama", "Mage Skirt", "Wendigo Fur", "Joggers", "Baggy Jeans", "Black Skinny Jeans",
      "Khakis", "Plaid Skirt", "Basketball Shorts", "Ender Dragon Legs", "Wind Wraps", "Training Pants", "Shinobi Pants", "Rolled Shorts",
      "Skeleton Pants", "Cloud Shorts", "Thobe", "Reaper Robe", "Maid Skirt"};
   /** The set pieces: Dragon Skull and Dragon Scale, then the Warden, Kitsune, Mage and Scary Deer pieces (same numbers for chest and legs). */
   public static final int DRAGON = 9, WARDEN = 10, KITSUNE = 11, MAGE = 12, WENDIGO = 13, DEER_SKULL = 12;
   /** The High School pack tops and bottoms (from 14 on, same numbers for chest and legs). */
   public static final int VARSITY = 14, TEE = 15, FLANNEL = 16, VEST = 17, BLAZER = 18, JERSEY = 19;
   public static final int JOGGERS = 14, BAGGY = 15, SKINNY = 16, KHAKIS = 17, SKIRT = 18, SHORTS = 19;
   /** The Ender Dragon and Wind set pieces (helmets, then chest and legs with the same numbers). */
   public static final int ENDER_HEAD = 13, WIND_HOOD = 14, ENDER = 20, WIND = 21;
   /** The Anime collection (same numbers for chest and legs): a training gi, shinobi clothes, a captain's coat over rolled shorts. */
   public static final int GI = 22, SHINOBI = 23, CAPTAIN = 24;
   /** Halloween's skeleton (chest and legs), the cloud vest and shorts, then two tops only: a torn gi and a glowing flame cloak. */
   public static final int SKELETON = 25, CLOUD = 26, TORN = 27, FLAME = 28;
   /** The World collection: a thobe (top and bottoms) and a sarape top. */
   public static final int THOBE = 29, SARAPE = 30, THOBE_LOW = 27;
   /** Halloween's Reaper: the hood (helmet), the cloak (top) and the robe (bottoms). */
   public static final int REAPER_HOOD = 15, REAPER = 31, REAPER_LOW = 28;
   /** The Maid set: the dress (top) and its skirt (bottoms). */
   public static final int MAID = 32, MAID_LOW = 29;
   /** Cells with this alpha fade in and out (a heartbeat, runes, eyes): they're kept apart and drawn glowing at the current pulse. */
   private static final int PULSE = 0xFD000000;

   private static final int STEEL = 0xFFB8BEC8, STEEL_DARK = 0xFF8C939E, GOLD = 0xFFE8B830, GOLD_DARK = 0xFFC8961E, BRONZE = 0xFFC88A3A,
      BRONZE_DARK = 0xFF9A6424, LACQUER = 0xFFA82028, NAVY_CLOTH = 0xFF2A2440, CYAN = 0x30E0FF, WHITE = 0xFFF2F4F8;

   /** A model: the steady quads, and the pulsing ones. */
   record Part(List<float[]> base, List<float[]> pulse) {
   }

   private static final Map<Integer, Part> CACHE = new HashMap<>();

   private ArmorParts() {
   }

   // ---------------- models ----------------

   private static Part cached(int key, java.util.function.Consumer<Voxels> build) {
      return CACHE.computeIfAbsent(key, k -> {
         Voxels v = new Voxels();
         build.accept(v);
         List<float[]> all = new ArrayList<>(), base = new ArrayList<>(), pulse = new ArrayList<>();
         v.mesh(all, null);
         for (float[] q : all) {
            int col = Float.floatToRawIntBits(q[12]);
            if (col >>> 24 == PULSE >>> 24) {
               q[12] = Float.intBitsToFloat(col | 0xFF000000);
               pulse.add(q);
            } else {
               base.add(q);
            }
         }
         return new Part(base, pulse);
      });
   }

   // Every model comes in your colors when you picked some (see Tints)

   static Part helmet(int style) {
      return Tints.part(Tints.HELMET, style, cached(style, v -> buildHelmet(style, v.core(-3, -7, -3, 3, -1, 3))));
   }

   static Part chestBody(int style) {
      return Tints.part(Tints.CHEST, style, cached(100 + style, v -> buildChestBody(style, v.core(-3, 1, -1, 3, 11, 1))));
   }

   static Part chestArm(int style, boolean slim) {
      return Tints.part(Tints.CHEST, style, cached(200 + style * 2 + (slim ? 1 : 0), v -> buildChestArm(style, slim ? -2 : -3, v.core(slim ? -1 : -2, -1, -1, 0, 9, 1))));
   }

   static Part legsBody(int style) {
      return Tints.part(Tints.LEGS, style, cached(300 + style, v -> buildLegsBody(style, v.core(-3, 1, -1, 3, 11, 1))));
   }

   static Part leg(int style) {
      return Tints.part(Tints.LEGS, style, cached(400 + style, v -> buildLeg(style, v.core(-1, 1, -1, 1, 11, 1))));
   }

   /** The Warden Head's right tendril, in head space; it wiggles around (-4, -6, 0). */
   static Part tendril() {
      return Tints.part(Tints.HELMET, WARDEN, rawTendril());
   }

   private static Part rawTendril() {
      return cached(500, v -> {
         int[][] cells = {{-5, -6}, {-6, -7}, {-6, -8}, {-7, -9}, {-7, -10}, {-8, -11}, {-8, -12}};
         for (int i = 0; i < cells.length; i++) {
            int col = i >= 5 ? beat(0x30E8F0) : i % 2 == 0 ? 0xFF1E5A64 : 0xFF16464E;
            v.set(cells[i][0], cells[i][1], 0, col);
            if (i < 4) v.set(cells[i][0], cells[i][1], -1, col);
         }
      });
   }

   /** A pulsing cell (see PULSE). */
   static int beat(int rgb) {
      return PULSE | rgb & 0xFFFFFF;
   }

   /** How bright the pulsing cells are now: a double heartbeat (Warden), a flicker (Deer Skull's eyes) or slow breathing. */
   private static float level(int kind, float time) {
      if (kind == WARDEN) {
         float ph = time % 1.4F;
         double beat = Math.exp(-Math.pow((ph - 0.05F) / 0.07F, 2)) + 0.6 * Math.exp(-Math.pow((ph - 0.32F) / 0.07F, 2));
         return 0.75F + 0.25F * (float)Math.min(1.0, beat);
      }
      if (kind == -DEER_SKULL) return Voxels.hash((int)(time * 8.0F), 3, 7) > 0.9F ? 0.25F : 0.85F + 0.15F * (float)Math.sin(time * 7.0F);
      return 0.55F + 0.45F * (float)Math.sin(time * 2.2F);
   }

   private static Voxels.Color c(int argb) {
      return (x, y, z, t) -> argb;
   }

   private static int pick(int x, int y, int z, int a, int b, float chance) {
      return Voxels.hash(x + 17, y * 3, z - 9) < chance ? b : a;
   }

   private static int pick3(int x, int y, int z, int a, int b, int d) {
      float h = Voxels.hash(x * 5 + 3, y, z + 2);
      return h < 0.33F ? a : h < 0.66F ? b : d;
   }

   static int glow(int rgb) {
      return 0xFE000000 | rgb & 0xFFFFFF;
   }

   /** Distance in cells from the middle of an even, centered row (0 for the two middle cells). */
   static int mid(int x) {
      return x < 0 ? -1 - x : x;
   }

   /** Only the outer layer of the box: an empty cell (color 0) opens a hole down to the skin instead of to more cells. */
   static void shell(Voxels v, int x0, int y0, int z0, int x1, int y1, int z1, Voxels.Color col) {
      for (int x = x0; x < x1; x++) {
         for (int y = y0; y < y1; y++) {
            for (int z = z0; z < z1; z++) {
               if (x == x0 || x == x1 - 1 || y == y0 || y == y1 - 1 || z == z0 || z == z1 - 1) v.set(x, y, z, col.at(x, y, z, 0.0F));
            }
         }
      }
   }

   /** Lamellar armor: lacquered plates with a row of lacing every third row. */
   private static int lamellar(int x, int y, int z) {
      if (Math.floorMod(y, 3) == 2) return Math.floorMod(x + z, 2) == 0 ? 0xFFD8A030 : 0xFF1A1418;
      return pick(x, y, z, LACQUER, 0xFF901A22, 0.35F);
   }

   private static int chain(int x, int y, int z) {
      return (x + y + z & 1) == 0 ? 0xFF7A808A : 0xFF5E646E;
   }

   /** Rounded big helmets: the box's vertical and top edges are left out. */
   private static boolean edge(int x, int y, int z, int lo, int hi, int top) {
      boolean ex = x == lo || x == hi, ez = z == lo || z == hi;
      return ex && ez || y == top && (ex || ez);
   }

   private static void buildHelmet(int style, Voxels v) {
      if (SetArmor.helmet(style, v)) return;
      switch (style) {
         case 0 -> {
            // Knight Helm: a steel great helm with an eye slit, breathing holes, a center ridge and a red plume
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               int ax = mid(x);
               if (z == -4 && y == -4 && ax >= 1 && ax <= 2) return 0;
               if (z == -4 && y == -2 && ax % 2 == 1) return 0xFF1A1C20;
               if (z == -4 && ax == 0 && y >= -3) return 0xFFD8DDE4;
               if (y == -6 || y == -1) return STEEL_DARK;
               return pick(x, y, z, STEEL, 0xFFA4ABB6, 0.35F);
            });
            for (int z = -3; z <= 4; z++) {
               for (int y = -11; y <= -9; y++) {
                  if (y == -10 && (z < -2 || z > 3) || y == -11 && (z < 0 || z > 2)) continue;
                  for (int x = -1; x < 1; x++) v.set(x, y, z, pick(x, y, z, 0xFFD02030, 0xFFA81828, 0.4F));
               }
            }
            for (int y = -8; y <= -6; y++) for (int x = -1; x < 1; x++) v.set(x, y, 4, 0xFFB81C2A);
         }
         case 1 -> {
            // Viking Helm: an iron cap with a brass rim and ridge, a nose guard and two curved horns
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               if (y > -5) return 0;
               if (y == -5 || y == -8 && mid(x) == 0) return pick(x, y, z, 0xFFC8A040, 0xFFB08A3A, 0.3F);
               return pick(x, y, z, 0xFF8A9098, 0xFF767C86, 0.35F);
            });
            for (int y = -4; y <= -3; y++) for (int x = -1; x < 1; x++) v.set(x, y, -4, 0xFF8A9098);
            int[][] horn = {{-5, -6, 0}, {-6, -6, 0}, {-6, -7, 0}, {-7, -7, 0}, {-7, -8, -1}, {-7, -9, -1}, {-7, -10, -2}};
            for (int i = 0; i < horn.length; i++) {
               int[] h = horn[i];
               int col = i >= 5 ? 0xFFC8B48E : 0xFFEDE3C8;
               for (int dz = 0; dz < (i < 4 ? 2 : 1); dz++) {
                  v.set(h[0], h[1], h[2] + dz, col);
                  v.set(-1 - h[0], h[1], h[2] + dz, col);
               }
            }
         }
         case 2 -> {
            // Samurai Kabuto: a black bowl, a brim, a flared neck guard of laced red plates and a golden crest
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               if (z == -4 && y > -6) return 0;
               if (y <= -6) return pick(x, y, z, 0xFF2A2228, 0xFF342A30, 0.35F);
               if (y == -5) return 0xFF8A1A20;
               return Math.floorMod(y, 2) == 0 ? pick(x, y, z, LACQUER, 0xFF901A22, 0.35F) : Math.floorMod(x + z, 2) == 0 ? 0xFFD8A030 : 0xFF1A1418;
            });
            for (int y = -2; y <= -1; y++) {
               int col = y == -2 ? LACQUER : 0xFF1A1418;
               for (int z = -3; z <= 4; z++) {
                  v.set(-5, y, z, col);
                  v.set(4, y, z, col);
               }
               for (int x = -5; x <= 4; x++) v.set(x, y, 4, col);
            }
            for (int x = -4; x < 4; x++) v.set(x, -6, -5, 0xFF8A1A20);
            for (int x = -1; x < 1; x++) v.set(x, -7, -5, 0xFFFFD24A);
            int[][] crest = {{-2, -8}, {-3, -9}, {-3, -10}, {-4, -11}};
            for (int[] h : crest) {
               v.set(h[0], h[1], -5, GOLD);
               v.set(-1 - h[0], h[1], -5, GOLD);
            }
         }
         case 3 -> {
            // Astronaut: a big white bubble helmet with a gold visor, a neck ring and ear lights
            v.box(-5, -9, -5, 5, 0, 5, (x, y, z, t) -> {
               if (edge(x, y, z, -5, 4, -9)) return 0;
               if (z == -5 && x >= -4 && x < 4 && y >= -7 && y <= -3) {
                  if ((x == -4 || x == 3) && (y == -7 || y == -3)) return 0xFFD8DCE2;
                  if (y == -6 && (x == -3 || x == -2) || y == -5 && x == -3) return 0xFFFFF4C8;
                  return y <= -5 ? 0xFFE8B84A : 0xFFC8962E;
               }
               if (y == -1) return 0xFF9CA4B0;
               return pick(x, y, z, WHITE, 0xFFE2E6EC, 0.3F);
            });
            for (int y = -5; y <= -4; y++) {
               for (int z = -1; z <= 0; z++) {
                  v.set(-6, y, z, 0xFF9CA4B0);
                  v.set(5, y, z, 0xFF9CA4B0);
               }
            }
            v.set(-6, -6, -1, glow(0xFF3030));
            v.set(5, -6, -1, glow(0x30FF60));
         }
         case 4 -> {
            // Spartan Helm: bronze with a T-shaped face opening and a tall red crest from front to back
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               int ax = mid(x);
               if (z == -4 && (y == -4 && ax <= 2 || y > -4 && ax == 0)) return 0;
               if (y == -1) return BRONZE_DARK;
               if (z == -4 && y == -5) return 0xFFE0A858;
               return pick(x, y, z, BRONZE, 0xFFB47A30, 0.35F);
            });
            for (int z = -4; z <= 4; z++) {
               int top = z >= -2 && z <= 2 ? -12 : z >= -3 && z <= 3 ? -11 : -10;
               for (int y = top; y <= -9; y++) {
                  for (int x = -1; x < 1; x++) v.set(x, y, z, y == top ? 0xFF8A1218 : pick(x, y, z, 0xFFD02030, 0xFFB01828, 0.4F));
               }
            }
            for (int y = -8; y <= -6; y++) for (int x = -1; x < 1; x++) v.set(x, y, 4, 0xFFB01828);
         }
         case 5 -> {
            // Jack-o'-Lantern: a ribbed pumpkin with a carved face glowing from inside, a stem and a leaf
            v.box(-5, -9, -5, 5, 0, 5, (x, y, z, t) -> {
               if (edge(x, y, z, -5, 4, -9) || edge(x, y, z, -5, 4, -1)) return 0;
               if (z == -5 && carved(x, y)) return glow(pick(x, y, z, 0xFFE040, 0xFFB020, 0.4F));
               int rib = Math.floorMod(z == -5 || z == 4 || y == -9 ? x : z, 3);
               return rib == 0 ? 0xFFC8640E : pick(x, y, z, 0xFFF08A1A, 0xFFE07A14, 0.3F);
            });
            v.box(-1, -11, -1, 1, -9, 1, (x, y, z, t) -> pick(x, y, z, 0xFF5A6A2A, 0xFF4A5A22, 0.4F));
            v.set(1, -10, 0, 0xFF3A8A2A);
            v.set(2, -10, 0, 0xFF4AA034);
            v.set(2, -10, -1, 0xFF3A8A2A);
         }
         case 6 -> {
            // Diving Helmet: a brass dome with a round front window (the face shows behind it), a bolted collar and side portholes
            v.box(-5, -9, -5, 5, 0, 5, (x, y, z, t) -> {
               if (edge(x, y, z, -5, 4, -9)) return 0;
               if (z <= -4 && port(x, y)) return 0;
               if (y == -1) return Math.floorMod(x + z, 2) == 0 ? 0xFFC8CCD4 : 0xFF8A5A1E;
               return pick(x, y, z, 0xFFC8902E, 0xFFB07A22, 0.35F);
            });
            for (int x = -4; x < 4; x++) {
               for (int y = -8; y <= -2; y++) {
                  if (port(x, y)) continue;
                  boolean near = false;
                  for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) near |= port(x + dx, y + dy);
                  if (near) v.set(x, y, -6, 0xFFE0B048);
               }
            }
            for (int side = 0; side < 2; side++) {
               int sx = side == 0 ? -5 : 4, rx = side == 0 ? -6 : 5;
               for (int y = -7; y <= -4; y++) {
                  for (int z = -2; z <= 1; z++) {
                     boolean glass = (y == -6 || y == -5) && (z == -1 || z == 0);
                     boolean corner = (y == -7 || y == -4) && (z == -2 || z == 1);
                     if (glass) v.set(sx, y, z, y == -6 && z == -1 ? 0xFF6A9ACA : 0xFF2A4A6A);
                     else if (!corner) v.set(rx, y, z, 0xFFE0B048);
                  }
               }
            }
            v.box(-1, -10, -1, 1, -9, 1, c(0xFFE0B048));
            v.set(0, -11, 0, 0xFFC8CCD4);
         }
         case 7 -> {
            // Cyber Helmet: dark plates, a glowing visor wrapping around the eyes, a light strip over the top and an antenna
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               int ax = mid(x);
               if ((y == -5 || y == -4) && (z == -4 || (x == -4 || x == 3) && z <= -1)) return glow(y == -4 ? CYAN : 0x80F4FF);
               if (z == -4 && y == -2 && ax >= 1 && ax <= 2) return 0xFF15181E;
               if (ax == 0 && (y == -8 || z == 3 && y <= -5)) return glow(CYAN);
               if (y == -1 || z == -4 && y == -6) return 0xFF4A505C;
               return pick(x, y, z, 0xFF2A2E36, 0xFF353A44, 0.35F);
            });
            v.box(-5, -6, -1, -4, -3, 1, c(0xFF4A505C));
            v.box(4, -6, -1, 5, -3, 1, c(0xFF4A505C));
            for (int y = -10; y <= -7; y++) v.set(-5, y, 0, 0xFF8C939E);
            v.set(-5, -11, 0, glow(0xFF3040));
         }
         case 8 -> {
            // Pharaoh: a striped gold and blue headcloth with flaps down the sides, a braid at the back and a cobra on the brow
            shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
               if (z == -4 && y > -6) return 0;
               if (z == -4 && y == -6) return GOLD;
               return nemes(x, y, z);
            });
            for (int side = 0; side < 2; side++) {
               int sx = side == 0 ? -5 : 4;
               for (int y = -6; y <= 2; y++) {
                  for (int z = -3; z <= 3; z++) {
                     if (y >= 0 && z > -2 || y == -6 && z > -2) continue;
                     v.set(sx, y, z, nemes(sx, y, z));
                  }
               }
            }
            for (int y = -4; y <= 1; y++) for (int x = -1; x < 1; x++) v.set(x, y, 4, Math.floorMod(y, 2) == 0 ? GOLD : 0xFF2A4AB0);
            v.box(-1, -9, -5, 1, -6, -4, (x, y, z, t) -> y == -7 ? glow(0xFF2A3A) : GOLD);
         }
         default -> {
         }
      }
   }

   /** The pumpkin's carved face on its front (x [-5, 5), y down from the top). */
   private static boolean carved(int x, int y) {
      if (y == -6) return x == -3 || x == 2;
      if (y == -5) return x >= -4 && x <= -2 || x >= 1 && x <= 3;
      if (y == -4) return x == -1 || x == 0;
      if (y == -3) return x >= -3 && x <= 2 && x != -1;
      if (y == -2) return x >= -2 && x <= 1 && x != 0;
      return false;
   }

   /** The diving helmet's round front window. */
   private static boolean port(int x, int y) {
      return x >= -3 && x < 3 && y >= -7 && y <= -3 && !((x == -3 || x == 2) && (y == -7 || y == -3));
   }

   private static int nemes(int x, int y, int z) {
      return Math.floorMod(y, 2) == 0 ? pick(x, y, z, GOLD, 0xFFD8A82A, 0.3F) : pick(x, y, z, 0xFF2A4AB0, 0xFF22409C, 0.3F);
   }

   private static void buildChestBody(int style, Voxels v) {
      if (SetArmor.chestBody(style, v)) return;
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (style >= THOBE) return worldTop(style, x, y, z, ax, front);
         if (style >= VARSITY && style <= JERSEY) return schoolTop(style, x, y, z, ax, front, back, side);
         return switch (style) {
            case 0 -> {
               // Knight Armor: a steel breastplate under a blue tabard with a gold cross, a leather belt
               if (y == 9) yield front && ax == 0 ? GOLD : 0xFF4A2E16;
               if ((front || back) && ax <= 1 && y >= 1) {
                  if (front && (ax == 0 && y >= 3 && y <= 6 || y == 4)) yield GOLD;
                  yield pick(x, y, z, 0xFF2448A0, 0xFF1E3C8A, 0.3F);
               }
               yield y == 0 ? STEEL_DARK : pick(x, y, z, STEEL, 0xFFA4ABB6, 0.35F);
            }
            case 1 -> {
               // Viking Mail: a fur collar, a leather vest laced over chainmail, a belt with an iron buckle
               if (y <= 1) yield pick3(x, y, z, 0xFF8A6A48, 0xFF6E5236, 0xFFA08060);
               if (y == 9) yield front && ax == 0 ? 0xFF9CA4B0 : 0xFF3A2414;
               if (front && ax <= 1) yield chain(x, y, z);
               if (front && ax == 2 && y % 2 == 0) yield 0xFFC8A070;
               yield pick(x, y, z, 0xFF7A5232, 0xFF6A4628, 0.35F);
            }
            case 2 -> {
               // Samurai Armor: rows of laced lacquer plates with a golden crest, a dark sash at the waist
               if (y >= 10) yield NAVY_CLOTH;
               if (front && ax == 0 && (y == 3 || y == 4)) yield GOLD;
               yield lamellar(x, y, z);
            }
            case 3 -> {
               // Space Suit: white with a control panel of lit buttons, a blue stripe, a utility belt and a life-support pack
               if (front && y >= 3 && y <= 5 && ax <= 1) {
                  if (y == 4) yield glow(x == -2 ? 0xFF3030 : x == -1 ? 0x30FF60 : x == 0 ? 0x3080FF : 0xFFD030);
                  yield 0xFF6E7580;
               }
               if (y == 8) yield 0xFF2A6AE0;
               if (y == 10) yield front && ax == 0 ? 0xFFE8B84A : 0xFF9CA4B0;
               if (back && ax <= 2 && y >= 1 && y <= 7) yield y % 2 == 0 && ax <= 1 ? 0xFF6E7580 : 0xFFC8CCD4;
               yield pick(x, y, z, WHITE, 0xFFE2E6EC, 0.3F);
            }
            case 4 -> {
               // Spartan Cuirass: a bronze muscle cuirass over leather strips
               if (y >= 10) yield (x + (front ? 0 : 1) & 1) == 0 ? 0xFF6A4424 : 0xFF8A5A30;
               if (front && (y == 4 && ax >= 1 || (y == 6 || y == 8) && ax <= 1)) yield BRONZE_DARK;
               if (front && y <= 3 && ax >= 1 && ax <= 2) yield 0xFFE0A858;
               if (y == 0 || y == 9) yield BRONZE_DARK;
               yield pick(x, y, z, BRONZE, 0xFFB47A30, 0.35F);
            }
            case 5 -> {
               // Tuxedo: a black jacket with satin lapels, a white shirt, a bow tie and a pocket square
               if (front) {
                  // The shirt narrows to a V between the lapels
                  int w = y <= 1 ? 2 : y <= 3 ? 1 : y <= 7 ? 0 : -1;
                  if (y == 1 && ax <= 1) yield ax == 0 ? 0xFF0C0C0E : 0xFF1A1A1E;
                  if (ax <= w) yield 0xFFF4F4F4;
                  if (ax == w + 1 && y <= 8) yield 0xFF2A2A32;
                  if (x == 2 && y == 4) yield 0xFFC81C2A;
               }
               yield pick(x, y, z, 0xFF18181C, 0xFF1E1E24, 0.35F);
            }
            case 6 -> {
               // Hoodie: soft gray with drawstrings, a front pocket, a ribbed hem, the hood folded on the back and a glowing V
               if (y == 11) yield 0xFF6A6E76;
               if (front) {
                  if ((x == -2 || x == 1) && y >= 1 && y <= 3) yield 0xFFF0F0F0;
                  if (y == 4 && ax == 1 || y == 5 && ax == 0) yield glow(CYAN);
                  if (y >= 7 && y <= 9 && ax <= 2) yield y == 7 ? 0xFF60646C : 0xFF7A7E86;
               }
               if (back && y <= 2 && ax <= 2) yield y == 0 ? 0xFF60646C : 0xFF6E727A;
               yield pick(x, y, z, 0xFF8A8E96, 0xFF7E828A, 0.35F);
            }
            case 7 -> {
               // Cyber Armor: dark plates, a glowing core in the chest, glowing circuit lines and a lit spine
               if (front) {
                  if (ax == 0 && (y == 3 || y == 4)) yield glow(0xFFFFFF);
                  if (ax <= 1 && y >= 2 && y <= 5) yield glow(CYAN);
                  if (y == 7 || ax == 2 && y >= 7 && y <= 10) yield glow(CYAN);
               }
               if (back && ax == 0 && y >= 1 && y <= 10) yield glow(CYAN);
               if (y == 0 || y == 11) yield 0xFF4A505C;
               yield pick(x, y, z, 0xFF2A2E36, 0xFF353A44, 0.35F);
            }
            case 8 -> {
               // Pharaoh Collar: a broad beaded collar of gold, lapis and turquoise, a checkered belt and a sash
               if (y <= 3) {
                  int[] width = {4, 4, 3, 2};
                  int[] row = {GOLD, 0xFF2A4AB0, GOLD, 0xFF2AB0A0};
                  if (front && ax < width[y] || y <= 1 && (back || side)) yield row[y];
                  yield 0;
               }
               if (y == 9) yield (x + z & 1) == 0 ? GOLD : 0xFF2A4AB0;
               if (y >= 10) yield front && ax <= 1 ? y % 2 == 0 ? GOLD : 0xFF2A4AB0 : 0xFFF2EEDC;
               yield 0;
            }
            default -> 0;
         };
      });
   }

   private static void buildChestArm(int style, int ax0, Voxels v) {
      if (SetArmor.chestArm(style, ax0, v)) return;
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         int ox = x - ax0;
         boolean side = x == ax0 || x == 0;
         if (style >= THOBE) return worldSleeve(style, x, y, z);
         if (style >= VARSITY && style <= JERSEY) return schoolSleeve(style, x, y, z, ax0, side);
         return switch (style) {
            case 0 -> y <= 0 ? pick(x, y, z, STEEL, 0xFFA4ABB6, 0.35F) : y == 1 ? GOLD_DARK : y <= 5 ? chain(x, y, z) : 0;
            case 1 -> y <= -1 ? pick3(x, y, z, 0xFF8A6A48, 0xFF6E5236, 0xFFA08060) : y <= 3 ? chain(x, y, z)
               : y >= 5 && y <= 8 ? y == 6 && ox % 2 == 0 ? 0xFF9CA4B0 : 0xFF6A4628 : 0;
            case 2 -> y <= 3 ? NAVY_CLOTH : y <= 7 ? (y + ox & 1) == 0 ? 0xFF3A3A44 : 0xFF2A2A32 : 0;
            case 3 -> y == 1 ? 0xFF2A6AE0 : y <= 6 ? pick(x, y, z, WHITE, 0xFFE2E6EC, 0.3F) : y == 7 ? 0xFF9CA4B0 : 0;
            case 4 -> y <= -1 ? pick(x, y, z, BRONZE, 0xFFB47A30, 0.35F) : y == 1 ? 0xFF6A4424
               : y >= 5 && y <= 8 ? y == 5 || y == 8 ? BRONZE_DARK : BRONZE : 0;
            case 5 -> y <= 6 ? pick(x, y, z, 0xFF18181C, 0xFF1E1E24, 0.35F) : y == 7 ? 0xFFF4F4F4 : 0;
            case 6 -> y <= 6 ? pick(x, y, z, 0xFF8A8E96, 0xFF7E828A, 0.35F) : y == 7 ? 0xFF6A6E76 : 0;
            case 7 -> y == 1 || y == 5 ? glow(CYAN) : y <= 5 ? pick(x, y, z, 0xFF2A2E36, 0xFF353A44, 0.35F) : 0;
            case 8 -> y == -2 ? GOLD : y == 0 ? GOLD : y == 1 ? 0xFF2A4AB0 : y == 5 ? GOLD : y == 6 ? 0xFF2A4AB0 : 0;
            default -> 0;
         };
      });
      // Shoulder pieces past the arm's outer side
      switch (style) {
         case 0 -> {
            v.box(ax0 - 1, -2, -2, ax0, 1, 2, (x, y, z, t) -> pick(x, y, z, 0xFFD8DDE4, STEEL, 0.3F));
            v.box(ax0, -3, -2, 1, -2, 2, (x, y, z, t) -> pick(x, y, z, 0xFFD8DDE4, STEEL, 0.3F));
         }
         case 1 -> v.box(ax0 - 1, -3, -2, 1, -1, 2, (x, y, z, t) -> pick3(x, y, z, 0xFF8A6A48, 0xFF6E5236, 0xFFA08060));
         case 2 -> v.box(ax0 - 1, -2, -2, ax0, 5, 2, (x, y, z, t) -> lamellar(x, y, z));
         case 4 -> v.box(ax0 - 1, -2, -2, ax0, 0, 2, c(BRONZE));
         case 7 -> v.box(ax0 - 1, -2, -2, ax0, 1, 2, (x, y, z, t) -> y == -1 ? glow(CYAN) : 0xFF2A2E36);
         default -> {
         }
      }
   }

   private static void buildLegsBody(int style, Voxels v) {
      if (SetArmor.legsBody(style, v)) return;
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (style >= THOBE_LOW) return thobe(x, y, z);
         if (style >= JOGGERS && style <= SHORTS) return schoolHips(style, x, y, z, ax, front, back, side);
         return switch (style) {
            case 0 -> front && ax <= 1 ? y == 11 ? GOLD : 0xFF2448A0 : y % 2 == 0 ? STEEL : STEEL_DARK;
            case 1 -> y == 9 ? front && ax == 0 ? 0xFF9CA4B0 : 0xFF3A2414 : pick(x, y, z, 0xFF6A4A2E, 0xFF5E4228, 0.35F);
            case 2 -> y == 8 ? NAVY_CLOTH : lamellar(x, y, z);
            case 3 -> y == 9 ? front && ax == 0 ? 0xFFE8B84A : 0xFF9CA4B0 : pick(x, y, z, WHITE, 0xFFE2E6EC, 0.3F);
            case 4 -> y == 8 ? 0xFF4A2E16 : (x + z & 1) == 0 ? 0xFF6A4424 : 0xFFA01820;
            case 5 -> {
               // Jeans: a belt with a gold buckle and loops, a button, back pockets
               if (y == 8) yield front && ax == 0 ? 0xFFC8A040 : (x & 1) == 0 && (front || back) ? 0xFF3A5A8A : 0xFF5A3A1E;
               if (front && ax == 0 && y == 9) yield 0xFFD8B050;
               if (back && ax >= 1 && ax <= 2 && y >= 10) yield y == 10 ? 0xFFC88A3A : 0xFF2E4A72;
               yield pick(x, y, z, 0xFF3A5A8A, 0xFF34527E, 0.35F);
            }
            case 6 -> y == 8 ? (x + z & 1) == 0 ? 0xFF141A30 : 0xFF1A2440 : front && (x == -2 || x == 1) && y <= 10 ? 0xFFF0F0F0 : 0xFF1A2440;
            case 7 -> y == 8 ? front && ax == 0 ? glow(CYAN) : 0xFF4A505C : side && y >= 9 ? glow(CYAN) : pick(x, y, z, 0xFF2A2E36, 0xFF353A44, 0.35F);
            case 8 -> y == 8 ? (x + z & 1) == 0 ? GOLD : 0xFF2A4AB0 : front && ax <= 1 ? y % 2 == 0 ? GOLD : 0xFF2A4AB0 : (x + z & 1) == 0 ? 0xFFF4F0E0 : 0xFFE0D8C4;
            default -> 0;
         };
      });
      if (style == SKINNY) skinnyChain(v);
   }

   private static void buildLeg(int style, Voxels v) {
      if (SetArmor.leg(style, v)) return;
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         int ox = x + 2;
         boolean front = z == -2, outer = x == -2;
         int around = x + z;
         if (style >= THOBE_LOW) return y == 11 ? THOBE_TRIM : thobe(x, y, z);
         if (style >= JOGGERS && style <= SHORTS) return schoolLeg(style, x, y, z, front, outer);
         return switch (style) {
            case 0 -> y == 4 || y == 7 ? STEEL_DARK : pick(x, y, z, STEEL, 0xFFA4ABB6, 0.35F);
            case 1 -> y <= 5 ? pick(x, y, z, 0xFF6A4A2E, 0xFF5E4228, 0.35F)
               : Math.floorMod(y + around, 3) == 0 || Math.floorMod(y - around, 3) == 0 ? 0xFFB08858 : 0xFF5A3E26;
            case 2 -> {
               if (y <= 5 && (front || outer)) yield lamellar(x, y, z);
               if (y >= 7 && (front || outer)) yield front && ox % 2 == 0 ? 0xFFD8A030 : 0xFF3A3A44;
               yield pick(x, y, z, 0xFF2A2A5A, 0xFF24244E, 0.35F);
            }
            case 3 -> outer && (z == -1 || z == 0) ? 0xFF2A6AE0 : y == 11 ? 0xFF9CA4B0 : pick(x, y, z, WHITE, 0xFFE2E6EC, 0.3F);
            case 4 -> y <= 1 ? pick(x, y, z, 0xFFA01820, 0xFF8A1820, 0.35F) : y >= 6 ? y == 6 ? 0xFFE0A858 : pick(x, y, z, BRONZE, 0xFFB47A30, 0.35F) : 0;
            case 5 -> {
               // Ripped Jeans: faded thighs, orange seam stitches, a torn knee with white threads, rolled cuffs
               if (front && y == 5 && ox >= 1 && ox <= 2) yield 0;
               if (front && y == 4 && ox >= 1 && ox <= 2) yield 0xFFE8EEF4;
               if (y == 11) yield 0xFF6A8ABA;
               if (outer && z == 0 && y % 2 == 0) yield 0xFFC88A3A;
               if (front && y >= 1 && y <= 3 && ox >= 1 && ox <= 2) yield 0xFF5A7AAA;
               yield pick(x, y, z, 0xFF3A5A8A, 0xFF34527E, 0.35F);
            }
            case 6 -> outer && (z == -1 || z == 0) ? 0xFFF0F0F0 : y == 11 ? (around & 1) == 0 ? 0xFF141A30 : 0xFF101626 : pick(x, y, z, 0xFF1A2440, 0xFF20294A, 0.35F);
            case 7 -> {
               if (front && (y == 5 || y == 6) && ox >= 1 && ox <= 2) yield glow(CYAN);
               if (outer && z == 0) yield glow(CYAN);
               if (y == 3 || y == 11) yield 0xFF4A505C;
               yield pick(x, y, z, 0xFF2A2E36, 0xFF353A44, 0.35F);
            }
            case 8 -> {
               if (y <= 3) yield front && x >= 0 ? y % 2 == 0 ? GOLD : 0xFF2A4AB0 : (around & 1) == 0 ? 0xFFF4F0E0 : 0xFFE0D8C4;
               yield y == 8 ? GOLD : 0;
            }
            default -> 0;
         };
      });
      // Knee pieces and spikes
      switch (style) {
         case 0 -> v.box(-1, 5, -3, 1, 7, -2, c(0xFFD8DDE4));
         case 3 -> {
            v.box(-2, 5, -3, 2, 7, -2, c(0xFF9CA4B0));
            v.box(-3, 2, -1, -2, 4, 1, c(0xFFC8CCD4));
         }
         case 4 -> v.box(-2, 5, -3, 2, 7, -2, (x, y, z, t) -> y == 5 ? 0xFFE0A858 : BRONZE);
         default -> {
         }
      }
      if (style >= JOGGERS && style <= SHORTS) schoolLegExtras(style, v);
   }

   // ---------------- World collection ----------------

   private static final int THOBE_WHITE = 0xFFF4F4F0, THOBE_SHADE = 0xFFE6E6E0, THOBE_TRIM = 0xFFD8D8D0;
   /** The sarape's woven stripes, top to bottom (cream, red, orange, yellow, green, blue, purple). */
   private static final int[] SARAPE_COLORS = {0xFFF4ECDC, 0xFFD8323A, 0xFFF2A33A, 0xFFF7D44A, 0xFF2E9A5A, 0xFF2A6AD0, 0xFF8A3AB8};
   private static final int[] SARAPE_ROWS = {1, 1, 0, 3, 2, 1, 5, 4, 1, 6, 2, 1, 0, 3};

   private static int thobe(int x, int y, int z) {
      return pick(x, y, z, THOBE_WHITE, THOBE_SHADE, 0.3F);
   }

   /** A long white thobe with a round collar and a buttoned placket; a striped woven sarape with a fringed hem. */
   private static int worldTop(int style, int x, int y, int z, int ax, boolean front) {
      if (style == THOBE) {
         if (y == 0) return THOBE_TRIM;
         if (front && ax == 0 && y >= 1 && y <= 5) return (y & 1) == 1 ? 0xFFB8B8B0 : THOBE_TRIM;
         return thobe(x, y, z);
      }
      if (y == 0 && front && ax <= 1) return 0;
      if (y == 11) return (x & 1) == 0 ? SARAPE_COLORS[0] : 0;
      if (y == 5 || y == 6) return ((x + y + z) & 1) == 0 ? SARAPE_COLORS[3] : SARAPE_COLORS[1];
      return SARAPE_COLORS[SARAPE_ROWS[y]];
   }

   /** Thobe sleeves to the wrist with a plain cuff; the sarape drapes over the shoulders only. */
   private static int worldSleeve(int style, int x, int y, int z) {
      if (style == THOBE) return y == 9 ? THOBE_TRIM : thobe(x, y, z);
      return y <= 2 ? SARAPE_COLORS[SARAPE_ROWS[y + 2]] : 0;
   }

   // ---------------- High School clothes ----------------

   private static final int CREAM = 0xFFF2E8D0, SHIRT = 0xFFF2F2F4, SHIRT_DARK = 0xFFE4E4E8;

   /** The color darkened (folds and pleats). */
   private static int shade(int argb, float k) {
      int r = (int)((argb >> 16 & 0xFF) * k), g = (int)((argb >> 8 & 0xFF) * k), b = (int)((argb & 0xFF) * k);
      return argb & 0xFF000000 | r << 16 | g << 8 | b;
   }

   /** Flannel buffalo check: red and black blocks, dark red where they cross. */
   private static int buffalo(int u, int y) {
      boolean a = Math.floorMod(u, 4) < 2, b = Math.floorMod(y, 4) < 2;
      return a && b ? 0xFF1C1418 : a || b ? 0xFF7A1620 : 0xFFC0242E;
   }

   /** School tartan: navy with green bands crossed by thin red lines. */
   private static int tartan(int u, int y) {
      int a = Math.floorMod(u, 5), b = Math.floorMod(y, 5);
      boolean ga = a <= 1, gb = b <= 1;
      if (a == 3 && b == 3) return 0xFFF0E8D8;
      if (a == 3 || b == 3) return ga || gb ? 0xFF8A1A24 : 0xFFC0242E;
      if (ga && gb) return 0xFF142A20;
      if (ga || gb) return 0xFF1E4A34;
      return 0xFF1E2A50;
   }

   /** Argyle knit: navy diamonds checkered with burgundy and gray ones. */
   private static int argyle(int u, int y) {
      int p = Math.floorDiv(u + y, 4), q = Math.floorDiv(u - y, 4);
      if ((p + q & 1) == 0) return 0xFF1E2A4A;
      return (p & 1) == 0 ? 0xFF7A2236 : 0xFF8A8E9A;
   }

   /** Big 4x5 glyphs, rows top to bottom: the jersey's 7 and the varsity V. */
   private static final String SEVEN = "11110001001001000100", BIG_V = "10011001100101100110";

   private static boolean glyph(String g, int col, int row) {
      return col >= 0 && col < 4 && row >= 0 && row < 5 && g.charAt(row * 4 + col) == '1';
   }

   /** The High School tops on the body (see buildChestBody); u runs around the body. */
   private static int schoolTop(int style, int x, int y, int z, int ax, boolean front, boolean back, boolean side) {
      int u = side ? z : x;
      switch (style) {
         case VARSITY -> {
            // Varsity Jacket: red wool, a ribbed collar, a striped knit hem, snaps down the front and a chenille letter
            if (y == 0) return (u & 1) == 0 ? 0xFF8A1018 : 0xFF7A0E16;
            if (y == 10) return CREAM;
            if (y == 11) return (u & 1) == 0 ? 0xFF8A1018 : 0xFF9A1820;
            if (front && x == -1) return y % 3 == 2 ? 0xFF3A3A40 : 0xFF8A1018;
            if (front && x >= 0 && x <= 2 && y >= 2 && y <= 5 && (y <= 4 ? x != 1 : x == 1)) return CREAM;
            if (back && glyph(BIG_V, x + 2, y - 2)) return CREAM;
            return pick(x, y, z, 0xFFB01C28, 0xFFA41824, 0.35F);
         }
         case TEE -> {
            // Graphic Tee: black cotton with a retro sunset over the sea printed on the chest
            if (front && y == 0 && ax <= 1) return 0xFF34343C;
            if (front && y >= 3 && y <= 8) {
               int r = y - 3;
               int[] w = {1, 2, -1, 2, 1, 2};
               int[] col = {0xFFFFD24A, 0xFFFFA030, 0, 0xFFFF4A80, 0xFFC03AB0, 0xFF30C8E0};
               if (ax <= w[r]) return r == 5 && (x & 1) == 0 ? 0xFF1E8AB0 : col[r];
            }
            return pick(x, y, z, 0xFF1C1C22, 0xFF24242C, 0.35F);
         }
         case FLANNEL -> {
            // Flannel: red and black buffalo check worn open over a white tee, buttons down one edge
            if (front && ax == 0) return pick(x, y, z, SHIRT, SHIRT_DARK, 0.3F);
            if (front && x == 1 && y >= 2 && y % 3 == 2) return 0xFFE8E0D0;
            if (y == 0) return shade(buffalo(u, y), 0.8F);
            return buffalo(u, y);
         }
         case VEST -> {
            // Sweater Vest: an argyle knit over a white collared shirt, a V neck and a ribbed hem
            if (front && y <= 3) {
               int[] vw = {2, 1, 0, -1};
               if (ax <= vw[y]) return y == 0 && ax == 2 ? 0xFFFFFFFF : SHIRT;
               if (ax == vw[y] + 1) return 0xFF141C34;
            }
            if (y == 11) return (u & 1) == 0 ? 0xFF141C34 : 0xFF1A2440;
            if (y == 0) return 0xFF141C34;
            return argyle(u, y);
         }
         case BLAZER -> {
            // School Blazer: navy with a crest over the pocket, gold buttons, a white shirt and a striped tie
            if (front) {
               int w = y <= 1 ? 1 : y <= 6 ? 0 : -1;
               if (ax == 0 && y <= 6) return y == 0 ? 0xFF8A1018 : (y & 1) == 0 ? 0xFFB01C28 : 0xFFE8B830;
               if (x >= 2 && y >= 3 && y <= 5) return y == 3 ? GOLD : y == 5 ? 0xFF141830 : x == 2 ? 0xFFB01C28 : 0xFF2A4AB0;
               if (ax <= w) return SHIRT;
               if (ax == w + 1 && y <= 8) return 0xFF141830;
               if (x == -1 && (y == 9 || y == 11)) return GOLD;
            }
            if (back && ax == 0 && y >= 9) return 0xFF141830;
            return pick(x, y, z, 0xFF1E2440, 0xFF232A4A, 0.35F);
         }
         default -> {
            // Basketball Jersey: a blue tank with white trim, white side stripes and a big 7 front and back
            if (ax == 3 && y <= 1) return 0;
            if (ax == 3 && y == 2 || ax == 2 && y <= 1) return WHITE;
            if (front && y <= 1 && ax <= 1 - y) return 0;
            if (front && y <= 2 && ax == 2 - y) return WHITE;
            if (y == 11 || side && z == -1) return WHITE;
            if (front && glyph(SEVEN, x + 2, y - 3) || back && glyph(SEVEN, 1 - x, y - 2)) return WHITE;
            return pick(x, y, z, 0xFF1E4AB8, 0xFF2252C4, 0.35F);
         }
      }
   }

   /** The High School tops on the arm (see buildChestArm). */
   private static int schoolSleeve(int style, int x, int y, int z, int ax0, boolean side) {
      int u = side ? z : x;
      return switch (style) {
         case VARSITY -> y <= 7 ? pick(x, y, z, CREAM, 0xFFE6DCC4, 0.35F) : y == 8 ? 0xFFB01C28 : (u & 1) == 0 ? 0xFF8A1018 : 0xFF9A1820;
         case TEE -> y <= 2 ? pick(x, y, z, 0xFF1C1C22, 0xFF24242C, 0.35F) : y == 3 ? 0xFF16161A : 0;
         case FLANNEL -> y <= 4 ? buffalo(u, y) : y == 5 ? (u & 1) == 0 ? 0xFFD8484E : 0xFF3A2228 : 0;
         case VEST -> y <= 8 ? pick(x, y, z, SHIRT, SHIRT_DARK, 0.3F) : x == ax0 && z == 1 ? 0xFFC8C8CC : 0xFFFFFFFF;
         case BLAZER -> y <= 8 ? y == 8 && x == ax0 && z == 1 ? GOLD : pick(x, y, z, 0xFF1E2440, 0xFF232A4A, 0.35F) : SHIRT;
         default -> 0;
      };
   }

   /** The High School bottoms on the hips (see buildLegsBody). */
   private static int schoolHips(int style, int x, int y, int z, int ax, boolean front, boolean back, boolean side) {
      int u = side ? z : x;
      return switch (style) {
         case JOGGERS -> {
            if (y == 8) yield (u & 1) == 0 ? 0xFF6A6E76 : 0xFF62666E;
            if (front && (x == -2 || x == 1) && y <= 10) yield 0xFFF0F0F0;
            yield pick(x, y, z, 0xFF8A8E96, 0xFF7E828A, 0.35F);
         }
         case BAGGY -> {
            if (y == 8) yield front && ax == 0 ? 0xFFC8CCD4 : 0xFF2A1C14;
            if (back && ax >= 1 && ax <= 2 && y >= 10) yield y == 10 ? 0xFFC88A3A : 0xFF5A7EB0;
            if (front && x == -1) yield 0xFF5A7EB0;
            yield pick(x, y, z, 0xFF6E92C4, 0xFF769ACC, 0.35F);
         }
         case SKINNY -> {
            if (y == 8) yield (u & 1) == 0 ? 0xFFC8CCD4 : 0xFF141418;
            if (back && ax >= 1 && ax <= 2 && y == 10) yield 0xFF3A3A44;
            yield pick(x, y, z, 0xFF1E1E24, 0xFF26262E, 0.35F);
         }
         case KHAKIS -> {
            if (y == 8) yield front && ax == 0 ? GOLD : 0xFF4A2C16;
            if (front && ax == 3 && y == 9) yield 0xFFA89068;
            yield pick(x, y, z, 0xFFC8B088, 0xFFBCA47C, 0.35F);
         }
         case SKIRT -> {
            if (y == 8) yield 0xFF1E2A50;
            int col = tartan(u, y);
            yield (u & 1) == 1 ? shade(col, 0.82F) : col;
         }
         default -> {
            if (y == 8) yield front && (x == -1 || x == 0) ? 0xFF1E4AB8 : WHITE;
            if (side && z == -1) yield WHITE;
            yield pick(x, y, z, 0xFF1E4AB8, 0xFF2252C4, 0.35F);
         }
      };
   }

   /** The High School bottoms on the leg (see buildLeg); outer side x = -2, front z = -2. */
   private static int schoolLeg(int style, int x, int y, int z, boolean front, boolean outer) {
      int ox = x + 2, u = outer || x == 1 ? z : x;
      return switch (style) {
         case JOGGERS -> {
            if (y >= 10) yield (u & 1) == 0 ? 0xFF6A6E76 : 0xFF62666E;
            if (front && y == 5 && ox >= 1 && ox <= 2) yield 0xFF767A82;
            yield pick(x, y, z, 0xFF8A8E96, 0xFF7E828A, 0.35F);
         }
         case BAGGY -> {
            if (outer && z == 0 && y % 2 == 0) yield 0xFFC88A3A;
            if (front && (y <= 1 || y == 6) && ox >= 1 && ox <= 2) yield 0xFF8AAAD4;
            yield pick(x, y, z, 0xFF6E92C4, 0xFF769ACC, 0.35F);
         }
         case SKINNY -> {
            // A torn knee above the boots: a hole with white threads over it
            if (front && y == 3 && ox >= 1 && ox <= 2) yield 0;
            if (front && y == 2 && ox >= 1 && ox <= 2) yield 0xFFE0E0E4;
            yield pick(x, y, z, 0xFF1E1E24, 0xFF26262E, 0.35F);
         }
         case KHAKIS -> {
            if (y == 11) yield 0xFFD8C49C;
            if (front && ox == 2) yield 0xFFB49C72;
            yield pick(x, y, z, 0xFFC8B088, 0xFFBCA47C, 0.35F);
         }
         case SKIRT -> {
            if (y <= 4) {
               int col = tartan(u, y + 12);
               yield (u & 1) == 1 ? shade(col, 0.82F) : col;
            }
            if (y == 5) yield 0;
            yield y == 6 ? 0xFF1E2A50 : pick(x, y, z, 0xFFF4F4F6, 0xFFE8E8EC, 0.3F);
         }
         default -> {
            if (y >= 7) yield 0;
            if (y == 6 || outer && z == -1) yield WHITE;
            yield pick(x, y, z, 0xFF1E4AB8, 0xFF2252C4, 0.35F);
         }
      };
   }

   /** Wide legs: Baggy Jeans stacking over the shoes, the skirt's pleats and the baggy shorts flare out (outer side, front and back). */
   private static void schoolLegExtras(int style, Voxels v) {
      switch (style) {
         case BAGGY -> v.box(-3, 7, -3, 2, 12, 3, (x, y, z, t) -> {
            if (x != -3 && z != -3 && z != 2) return 0;
            int col = pick(x, y, z, 0xFF6E92C4, 0xFF769ACC, 0.35F);
            return y == 9 ? shade(col, 0.85F) : col;
         });
         case SKIRT -> v.box(-3, 0, -3, 2, 5, 3, (x, y, z, t) -> {
            if (x != -3 && z != -3 && z != 2) return 0;
            int u = x == -3 ? z : x, col = tartan(u, y + 12);
            return (u & 1) == 1 ? shade(col, 0.82F) : col;
         });
         case SHORTS -> v.box(-3, 2, -3, 2, 7, 3, (x, y, z, t) -> {
            if (x != -3 && z != -3 && z != 2) return 0;
            if (y == 6 || x == -3 && z == -1) return WHITE;
            return pick(x, y, z, 0xFF1E4AB8, 0xFF2252C4, 0.35F);
         });
         default -> {
         }
      }
   }

   /** A wallet chain hanging in a loop off the Black Skinny Jeans' belt. */
   private static void skinnyChain(Voxels v) {
      int[][] links = {{-1, 9}, {-1, 10}, {-1, 11}, {-2, 12}, {-3, 12}, {-4, 11}, {-4, 10}};
      for (int i = 0; i < links.length; i++) v.set(links[i][0], links[i][1], -3, (i & 1) == 0 ? 0xFFC8CCD4 : 0xFF9CA4B0);
   }

   // ---------------- drawing ----------------

   /**
    * Maps the box (pixels) onto itself grown by out: the -x, -y, -z sides then the +x, +y, +z sides. Growing the sides
    * apart keeps the legs' inner sides from overlapping each other.
    */
   private static void fit(MatrixStack m, float x0, float y0, float z0, float x1, float y1, float z1, float... out) {
      float sx = (x1 - x0 + out[0] + out[3]) / (x1 - x0), sy = (y1 - y0 + out[1] + out[4]) / (y1 - y0), sz = (z1 - z0 + out[2] + out[5]) / (z1 - z0);
      m.translate((x0 - out[0] - x0 * sx) / 16.0F, (y0 - out[1] - y0 * sy) / 16.0F, (z0 - out[2] - z0 * sz) / 16.0F);
      m.scale(sx, sy, sz);
   }

   private static void fitHead(MatrixStack m, boolean armor) {
      float o = armor ? 1.35F : 0.75F;
      fit(m, -4, -8, -4, 4, 0, 4, o, o, o, o, o, o);
   }

   private static void fitBody(MatrixStack m, boolean armor) {
      float o = armor ? 1.2F : 0.55F;
      fit(m, -4, 0, -2, 4, 12, 2, o, o, o, o, o, o);
   }

   /** The arm grows a bit more than the body in front and behind, so it wins where the two overlap at the shoulder. */
   private static void fitArm(MatrixStack m, boolean slim, boolean armor) {
      float o = armor ? 1.3F : 0.65F;
      fit(m, slim ? -2 : -3, -2, -2, 1, 10, 2, o, o, o, armor ? 1.1F : 0.3F, o, o);
   }

   private static void fitLegsBody(MatrixStack m, boolean armor) {
      float o = armor ? 0.95F : 0.45F;
      fit(m, -4, 8, -2, 4, 12, 2, o, 0.0F, o, o, o, o);
   }

   /** The left leg sits a hair further out in front and behind, so the two legs never draw on the same plane. */
   private static void fitLeg(MatrixStack m, boolean left, boolean armor) {
      float o = armor ? 0.95F : 0.45F, f = o + (left ? 0.05F : 0.0F);
      fit(m, -2, 0, -2, 2, 12, 2, o, 0.0F, f, armor ? 0.8F : 0.35F, o, f);
   }

   /** The steady quads, then the pulsing ones full bright at the current level. */
   private static void submit(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, Part p, float level) {
      queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(p.base(), vc, e, light, false));
      if (!p.pulse().isEmpty()) {
         int g = Math.max(0, Math.min(255, (int)(level * 255.0F)));
         int tint = g << 16 | g << 8 | g;
         queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(p.pulse(), vc, e, light, tint, true));
      }
   }

   /** armor: the real helmet still shows (Cosmetics Over Armor off), so this goes on top of it. */
   static void drawHelmet(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean armor, ModelPart head, float time) {
      if (!head.visible) return;
      float level = level(style == DEER_SKULL ? -DEER_SKULL : style, time);
      m.push();
      head.applyTransform(m);
      fitHead(m, armor);
      submit(m, queue, layer, light, helmet(style), level);
      if (style == WARDEN) {
         // The tendrils twitch, each on its own beat
         for (int side = 0; side < 2; side++) {
            float wiggle = (float)Math.sin(time * 9.0F + side * 1.7F) * 0.2F + (float)Math.sin(time * 23.0F + side) * 0.05F;
            m.push();
            if (side == 1) m.scale(-1.0F, 1.0F, 1.0F);
            m.translate(-4.0F / 16.0F, -6.0F / 16.0F, 0.0F);
            m.multiply(new org.joml.Quaternionf().rotationZ(wiggle));
            m.translate(4.0F / 16.0F, 6.0F / 16.0F, 0.0F);
            submit(m, queue, layer, light, tendril(), level);
            m.pop();
         }
      }
      m.pop();
   }

   static void drawChest(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean armor, boolean slim, ModelPart body,
                         ModelPart rightArm, ModelPart leftArm, float time) {
      float level = level(style, time);
      if (body.visible) {
         m.push();
         body.applyTransform(m);
         fitBody(m, armor);
         submit(m, queue, layer, light, chestBody(style), level);
         m.pop();
      }
      Part q = chestArm(style, slim);
      for (int side = 0; side < 2; side++) {
         ModelPart arm = side == 0 ? rightArm : leftArm;
         if (!arm.visible) continue;
         m.push();
         arm.applyTransform(m);
         if (side == 1) m.scale(-1.0F, 1.0F, 1.0F);
         fitArm(m, slim, armor);
         submit(m, queue, layer, light, q, level);
         m.pop();
      }
   }

   static void drawLegs(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, int style, boolean armor, ModelPart body,
                        ModelPart rightLeg, ModelPart leftLeg, float time) {
      float level = level(style, time);
      if (body.visible) {
         m.push();
         body.applyTransform(m);
         fitLegsBody(m, armor);
         submit(m, queue, layer, light, legsBody(style), level);
         m.pop();
      }
      Part q = leg(style);
      for (int side = 0; side < 2; side++) {
         ModelPart part = side == 0 ? rightLeg : leftLeg;
         if (!part.visible) continue;
         m.push();
         part.applyTransform(m);
         if (side == 1) m.scale(-1.0F, 1.0F, 1.0F);
         fitLeg(m, side == 1, armor);
         submit(m, queue, layer, light, q, level);
         m.pop();
      }
   }

   // ---------------- wardrobe icons ----------------

   private static List<float[]> mesh(java.util.function.Consumer<Voxels> build) {
      Voxels v = new Voxels();
      build.accept(v);
      List<float[]> q = new ArrayList<>();
      v.mesh(q, null);
      return q;
   }

   /** Quads moved by the stack's transform (normals flipped on x when it mirrors). */
   static void emit(List<float[]> quads, MatrixStack m, boolean mirror, HatParts.Sink s) {
      Matrix4f mat = m.peek().getPositionMatrix();
      for (float[] q : quads) {
         float[] r = q.clone();
         for (int i = 0; i < 4; i++) {
            Vector3f p = mat.transformPosition(q[i * 3], q[i * 3 + 1], q[i * 3 + 2], new Vector3f());
            r[i * 3] = p.x;
            r[i * 3 + 1] = p.y;
            r[i * 3 + 2] = p.z;
         }
         if (mirror) r[13] = -r[13];
         HatParts.emit(r, s);
      }
   }

   private static void emit(Part p, MatrixStack m, boolean mirror, HatParts.Sink s) {
      emit(p.base(), m, mirror, s);
      emit(p.pulse(), m, mirror, s);
   }

   private static List<float[]> faceHead() {
      return mesh(v -> v.box(-4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         if (y <= -7 || z == 3 || y <= -5 && (x == -4 || x == 3)) return 0xFF4A3020;
         if (z == -4 && y == -4 && (x == -3 || x == 2)) return 0xFFF4F4F4;
         if (z == -4 && y == -4 && (x == -2 || x == 1)) return 0xFF3A3A8A;
         if (z == -4 && y == -2 && (x == -1 || x == 0)) return 0xFF9A6A50;
         return 0xFFE0B48C;
      }));
   }

   /** A head with a face, wearing the helmet. */
   static void emitHelmet(int style, HatParts.Sink s) {
      emit(faceHead(), new MatrixStack(), false, s);
      emitHelmetOn(style, s);
   }

   /** The helmet (with the Warden Head's tendrils) in head space. */
   private static void emitHelmetOn(int style, HatParts.Sink s) {
      MatrixStack m = new MatrixStack();
      fitHead(m, false);
      emit(helmet(style), m, false, s);
      if (style == WARDEN) {
         emit(tendril(), m, false, s);
         m.scale(-1.0F, 1.0F, 1.0F);
         emit(tendril(), m, true, s);
      }
   }

   private static void emitTorso(HatParts.Sink s) {
      emit(mesh(v -> v.box(-4, 0, -2, 4, 12, 2, (x, y, z, t) -> 0xFF5A7AA0)), new MatrixStack(), false, s);
      List<float[]> arm = mesh(v -> v.box(-3, -2, -2, 1, 10, 2, (x, y, z, t) -> y >= 6 ? 0xFFE0B48C : 0xFF5A7AA0));
      for (int side = 0; side < 2; side++) emit(arm, armAt(side), side == 1, s);
   }

   private static MatrixStack armAt(int side) {
      MatrixStack a = new MatrixStack();
      a.translate((side == 0 ? -5.0F : 5.0F) / 16.0F, 2.0F / 16.0F, 0.0F);
      if (side == 1) a.scale(-1.0F, 1.0F, 1.0F);
      return a;
   }

   private static MatrixStack legAt(int side) {
      MatrixStack a = new MatrixStack();
      a.translate((side == 0 ? -1.9F : 1.9F) / 16.0F, 12.0F / 16.0F, 0.0F);
      if (side == 1) a.scale(-1.0F, 1.0F, 1.0F);
      return a;
   }

   /** A body with both arms (in a shirt), wearing the chestplate. */
   static void emitChest(int style, HatParts.Sink s) {
      emitTorso(s);
      emitChestOn(style, s);
   }

   private static void emitChestOn(int style, HatParts.Sink s) {
      MatrixStack m = new MatrixStack();
      fitBody(m, false);
      emit(chestBody(style), m, false, s);
      for (int side = 0; side < 2; side++) {
         MatrixStack a = armAt(side);
         fitArm(a, false, false);
         emit(chestArm(style, false), a, side == 1, s);
      }
   }

   /** Hips and legs (in plain pants), wearing the leggings. */
   static void emitLegs(int style, HatParts.Sink s) {
      emit(mesh(v -> v.box(-4, 6, -2, 4, 12, 2, (x, y, z, t) -> 0xFF5A7AA0)), new MatrixStack(), false, s);
      emitLegStubs(s);
      emitLegsOn(style, s);
   }

   private static void emitLegStubs(HatParts.Sink s) {
      List<float[]> legStub = mesh(v -> v.box(-2, 0, -2, 2, 12, 2, (x, y, z, t) -> 0xFF3A4A6A));
      for (int side = 0; side < 2; side++) emit(legStub, legAt(side), side == 1, s);
   }

   private static void emitLegsOn(int style, HatParts.Sink s) {
      MatrixStack m = new MatrixStack();
      fitLegsBody(m, false);
      emit(legsBody(style), m, false, s);
      for (int side = 0; side < 2; side++) {
         MatrixStack a = legAt(side);
         fitLeg(a, side == 1, false);
         emit(leg(style), a, side == 1, s);
      }
   }

   /** A whole outfit on a player: helmet or hat, chestplate, leggings and boots (-1 = none). */
   static void emitOutfit(int helmet, int hat, int chest, int legs, int boots, HatParts.Sink s) {
      emit(faceHead(), new MatrixStack(), false, s);
      emitTorso(s);
      emitLegStubs(s);
      if (helmet >= 0) emitHelmetOn(helmet, s);
      if (hat >= 0) HatParts.emit(hat, s);
      if (chest >= 0) emitChestOn(chest, s);
      if (legs >= 0) emitLegsOn(legs, s);
      if (boots >= 0) {
         for (int side = 0; side < 2; side++) {
            MatrixStack a = legAt(side);
            // Like LimbParts.drawBoots over leggings
            a.scale(1.3F, 1.05F, 1.3F);
            emit(LimbParts.boot(boots), a, side == 1, s);
         }
      }
   }
}
