package com.voidcyan.client.cosmetic;

import static com.voidcyan.client.cosmetic.ArmorParts.beat;
import static com.voidcyan.client.cosmetic.ArmorParts.glow;
import static com.voidcyan.client.cosmetic.ArmorParts.mid;
import static com.voidcyan.client.cosmetic.ArmorParts.shell;

/**
 * The cosmetic sets' own pieces (helmet, top, sleeves, hips, legs), one section per set. Built like the rest of
 * ArmorParts (same spaces, same skin-tight shells), but each surface is shaded on purpose instead of speckled: every
 * material is a short ramp of tones, lit from above (see torsoLight and friends), and the things that should stand
 * out (ribs, belts, lapels, plates, cuffs, knee caps) are real cells one step outside the shell, so the mesh's own
 * corner shading (Voxels.mesh) gives them depth.
 *
 * <p>Raised cells stay off the sides that touch another part: nothing on the torso's sides (the arms hang there),
 * nothing on an arm's inner side (x = 0) or a leg's inner side (x = 1).
 */
final class SetArmor {
   private SetArmor() {
   }

   // ---------------- dispatch (false = not a set piece, ArmorParts builds it) ----------------

   static boolean helmet(int style, Voxels v) {
      switch (style) {
         case ArmorParts.DRAGON -> dragonHead(v);
         case ArmorParts.WARDEN -> wardenHead(v);
         case ArmorParts.KITSUNE -> kitsuneMask(v);
         case ArmorParts.DEER_SKULL -> deerSkull(v);
         case ArmorParts.ENDER_HEAD -> enderHead(v);
         case ArmorParts.WIND_HOOD -> windHood(v);
         case ArmorParts.REAPER_HOOD -> reaperHood(v);
         default -> {
            return false;
         }
      }
      return true;
   }

   static boolean chestBody(int style, Voxels v) {
      switch (style) {
         case ArmorParts.DRAGON -> dragonChest(v);
         case ArmorParts.WARDEN -> wardenChest(v);
         case ArmorParts.KITSUNE -> kitsuneChest(v);
         case ArmorParts.MAGE -> mageChest(v);
         case ArmorParts.WENDIGO -> wendigoChest(v);
         case ArmorParts.ENDER -> enderChest(v);
         case ArmorParts.WIND -> windChest(v);
         case ArmorParts.GI -> giChest(v, false);
         case ArmorParts.TORN -> giChest(v, true);
         case ArmorParts.SHINOBI -> shinobiChest(v);
         case ArmorParts.CAPTAIN -> captainChest(v);
         case ArmorParts.SKELETON -> skeletonChest(v);
         case ArmorParts.CLOUD -> cloudChest(v);
         case ArmorParts.FLAME -> flameChest(v);
         case ArmorParts.REAPER -> reaperChest(v);
         case ArmorParts.MAID -> maidChest(v);
         default -> {
            return false;
         }
      }
      return true;
   }

   /** ax0: the arm's outer column (-3, or -2 on slim arms); the arm is x [ax0, 1). */
   static boolean chestArm(int style, int ax0, Voxels v) {
      switch (style) {
         case ArmorParts.DRAGON -> dragonArm(v, ax0);
         case ArmorParts.WARDEN -> wardenArm(v, ax0);
         case ArmorParts.KITSUNE -> kitsuneArm(v, ax0);
         case ArmorParts.MAGE -> mageArm(v, ax0);
         case ArmorParts.WENDIGO -> wendigoArm(v, ax0);
         case ArmorParts.ENDER -> enderArm(v, ax0);
         case ArmorParts.WIND -> windArm(v, ax0);
         case ArmorParts.GI -> giArm(v, ax0, false);
         case ArmorParts.TORN -> giArm(v, ax0, true);
         case ArmorParts.SHINOBI -> shinobiArm(v, ax0);
         case ArmorParts.CAPTAIN -> captainArm(v, ax0);
         case ArmorParts.SKELETON -> skeletonArm(v, ax0);
         case ArmorParts.CLOUD -> cloudArm(v, ax0);
         case ArmorParts.FLAME -> flameArm(v, ax0);
         case ArmorParts.REAPER -> reaperArm(v, ax0);
         case ArmorParts.MAID -> maidArm(v, ax0);
         default -> {
            return false;
         }
      }
      return true;
   }

   static boolean legsBody(int style, Voxels v) {
      switch (style) {
         case ArmorParts.DRAGON -> dragonHips(v);
         case ArmorParts.WARDEN -> wardenHips(v);
         case ArmorParts.KITSUNE -> kitsuneHips(v);
         case ArmorParts.MAGE -> mageHips(v);
         case ArmorParts.WENDIGO -> wendigoHips(v);
         case ArmorParts.ENDER -> enderHips(v);
         case ArmorParts.WIND -> windHips(v);
         case ArmorParts.GI -> giHips(v);
         case ArmorParts.SHINOBI -> shinobiHips(v);
         case ArmorParts.CAPTAIN -> captainHips(v);
         case ArmorParts.SKELETON -> skeletonHips(v);
         case ArmorParts.CLOUD -> cloudHips(v);
         case ArmorParts.REAPER_LOW -> reaperHips(v);
         case ArmorParts.MAID_LOW -> maidHips(v);
         default -> {
            return false;
         }
      }
      return true;
   }

   static boolean leg(int style, Voxels v) {
      switch (style) {
         case ArmorParts.DRAGON -> dragonLeg(v);
         case ArmorParts.WARDEN -> wardenLeg(v);
         case ArmorParts.KITSUNE -> kitsuneLeg(v);
         case ArmorParts.MAGE -> mageLeg(v);
         case ArmorParts.WENDIGO -> wendigoLeg(v);
         case ArmorParts.ENDER -> enderLeg(v);
         case ArmorParts.WIND -> windLeg(v);
         case ArmorParts.GI -> giLeg(v);
         case ArmorParts.SHINOBI -> shinobiLeg(v);
         case ArmorParts.CAPTAIN -> captainLeg(v);
         case ArmorParts.SKELETON -> skeletonLeg(v);
         case ArmorParts.CLOUD -> cloudLeg(v);
         case ArmorParts.REAPER_LOW -> reaperLeg(v);
         case ArmorParts.MAID_LOW -> maidLeg(v);
         default -> {
            return false;
         }
      }
      return true;
   }

   // ---------------- shading ----------------

   /** The ramp's tone for a light level: 0 = its darkest, 1 = its lightest. */
   static int ramp(int[] r, float t) {
      return r[Math.round(Math.max(0.0F, Math.min(1.0F, t)) * (r.length - 1))];
   }

   /** A little unevenness, so the edge between two tones wanders like a hand-drawn texture instead of running dead straight. */
   private static float grain(int x, int y, int z) {
      return (Voxels.hash(x * 3 + 1, y, z * 5 + 2) - 0.5F) * 0.07F;
   }

   /** How lit a torso cell is: brightest over the chest and shoulders, darker toward the hem and round the sides. */
   static float torsoLight(int x, int y, int z) {
      float t = 0.82F - 0.42F * y / 11.0F;
      if (x == -4 || x == 3) t -= 0.12F;
      else if (mid(x) == 3) t -= 0.05F;
      return t + grain(x, y, z);
   }

   /** An arm cell: lit at the shoulder, darker down the arm and on the side against the body. */
   static float armLight(int x, int y, int z) {
      float t = 0.84F - 0.4F * (y + 2) / 11.0F;
      if (x == 0) t -= 0.14F;
      return t + grain(x, y, z);
   }

   /** A leg cell: darker toward the foot and between the legs. */
   static float legLight(int x, int y, int z) {
      float t = 0.74F - 0.36F * y / 11.0F;
      if (x == 1) t -= 0.12F;
      return t + grain(x, y, z);
   }

   /** A head cell: lit on the crown, darker toward the chin and on the back. */
   static float headLight(int x, int y, int z) {
      float t = 0.88F - 0.4F * (y + 8) / 7.0F;
      if (z >= 3) t -= 0.08F;
      return t + grain(x, y, z);
   }

   /** Rows of a small picture, one character per cell: the character at (col, row), or '.' outside it. */
   private static char at(String[] rows, int col, int row) {
      return row >= 0 && row < rows.length && col >= 0 && col < rows[row].length() ? rows[row].charAt(col) : '.';
   }

   private static final int[] BONE = {0xFF857A64, 0xFFB0A48A, 0xFFD6CCB4, 0xFFEDE6D2, 0xFFFAF6EC};
   private static final int[] GOLD = {0xFF8E6410, 0xFFB88A1C, 0xFFE8B830, 0xFFFFD866};

   // =====================================================================================
   // Warden: deep sculk plates, a ribcage closed over a soul core beating in a dark hollow
   // =====================================================================================

   private static final int[] SCULK = {0xFF061318, 0xFF0A1E25, 0xFF0E2A33, 0xFF133A44, 0xFF1A4E59};
   private static final int W_VEIN = 0xFF1A5560, W_VEIN_HI = 0xFF2E8E98, W_RIB = 0xFFA8CFC6, W_RIB_D = 0xFF5E9A98, W_SOUL = 0x5AF8FF, W_SOUL_HOT = 0xC8FFFF,
      W_VOID = 0xFF030C10;

   /**
    * Sculk: deep teal lit from above, a vein winding down it every few columns with a soul speck on it now and then.
    * u runs around the part, face tells the faces apart so their veins don't line up.
    */
   private static int sculk(int u, int y, int face, float light) {
      int bend = Math.round(1.4F * (float)Math.sin(y * 0.6F + face * 1.3F));
      if (Math.floorMod(u + bend + face * 2, 5) == 0) {
         float h = Voxels.hash(u * 3, y, face * 7);
         if (h > 0.9F) return beat(W_SOUL);
         return h > 0.85F ? W_VEIN_HI : W_VEIN;
      }
      return ramp(SCULK, light);
   }

   private static void wardenChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (front) {
            // The soul core, deep in the hollow behind the ribs
            if (ax == 0 && y >= 3 && y <= 6) return beat(y == 4 || y == 5 ? W_SOUL_HOT : W_SOUL);
            if (ax == 1 && (y == 4 || y == 5)) return beat(W_SOUL);
            if (ax <= 2 && y >= 2 && y <= 8) return W_VOID;
         }
         // Soul light between the vertebrae
         if (back && ax == 0 && y >= 1 && y <= 10) return (y & 1) == 0 ? beat(0x30E8F0) : SCULK[0];
         if (y == 11) return SCULK[0];
         return sculk(side ? z : x, y, front ? 0 : back ? 1 : 2, torsoLight(x, y, z));
      });
      // The ribcage: pale ribs closing over the hollow, open down the middle where the core shows
      for (int y = 2; y <= 8; y += 2) {
         for (int x = -4; x < 4; x++) {
            int ax = mid(x);
            if (ax == 0 || y == 4 && ax == 1 || y == 8 && ax == 3) continue;
            v.set(x, y, -3, ax == 3 || y == 8 ? W_RIB_D : W_RIB);
         }
      }
      // A plate over the collarbones
      v.box(-3, 0, -3, 3, 1, -2, (x, y, z, t) -> mid(x) == 0 ? W_RIB_D : SCULK[4]);
      // Vertebrae down the back, shoulder blades, and bony spikes out of them tipped with soul light
      for (int y = 1; y <= 9; y += 2) {
         v.set(-1, y, 2, W_RIB_D);
         v.set(0, y, 2, W_RIB_D);
      }
      for (int s = 0; s < 2; s++) {
         int x0 = s == 0 ? -4 : 2;
         v.box(x0, 1, 2, x0 + 2, 5, 3, (x, y, z, t) -> y == 4 ? W_VEIN : SCULK[y == 1 ? 4 : 3]);
         int sx = s == 0 ? -3 : 2;
         v.set(sx, 1, 3, W_RIB_D);
         v.set(sx, 0, 3, W_RIB);
         v.set(sx, -1, 4, W_RIB);
         v.set(sx, -2, 4, beat(W_SOUL));
         v.set(s == 0 ? -2 : 1, 6, 2, W_RIB_D);
         v.set(s == 0 ? -2 : 1, 5, 3, beat(W_SOUL));
      }
   }

   private static void wardenArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         if (y >= 8) return 0;
         boolean side = x == ax0 || x == 0;
         return sculk(side ? z : x, y, side ? 3 : 4, armLight(x, y, z));
      });
      // A heavy pauldron: a cap over the shoulder, a flap down the outside edged with a vein
      v.box(ax0 - 1, -3, -3, 1, -1, 3, (x, y, z, t) -> SCULK[y == -3 ? 4 : 3]);
      v.box(ax0 - 1, -4, -2, 0, -3, 2, (x, y, z, t) -> SCULK[4]);
      v.box(ax0 - 1, -1, -3, 0, 1, 3, (x, y, z, t) -> x != ax0 - 1 && z != -3 && z != 2 ? 0 : y == 0 ? W_VEIN : SCULK[3]);
      v.box(ax0 - 1, 1, -2, ax0, 2, 2, (x, y, z, t) -> W_VEIN_HI);
      // Bone spikes up out of it
      v.set(ax0 - 1, -5, 0, W_RIB_D);
      v.set(ax0 - 1, -6, 0, W_RIB);
      v.set(ax0 - 1, -7, 0, beat(W_SOUL));
      v.set(ax0, -5, -1, W_RIB);
      v.set(ax0, -6, -1, beat(W_SOUL));
      v.set(ax0, -5, 1, W_RIB_D);
      // A bracer round the forearm with a soul spot on the outside
      v.box(ax0 - 1, 5, -3, 1, 8, 3, (x, y, z, t) -> {
         if (x != ax0 - 1 && z != -3 && z != 2) return 0;
         if (x == ax0 - 1 && y == 6 && (z == -1 || z == 0)) return beat(W_SOUL);
         return y == 6 ? W_VEIN : SCULK[y == 5 ? 4 : 2];
      });
   }

   private static void wardenHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> {
         boolean side = x == -4 || x == 3;
         if (y == 8) return Math.floorMod(side ? z : x, 3) == 0 ? W_VEIN : SCULK[0];
         return sculk(side ? z : x, y, z == -2 ? 5 : 6, 0.45F + grain(x, y, z));
      });
   }

   private static void wardenLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         boolean side = x == -2 || x == 1;
         if (y == 11) return SCULK[0];
         return sculk(side ? z : x, y, side ? 7 : 8, legLight(x, y, z));
      });
      // A knee cap with a soul spot, a fin on the outside, a plate down the shin
      v.box(-2, 4, -3, 2, 7, -2, (x, y, z, t) -> y == 5 && mid(x) == 0 ? beat(W_SOUL) : y == 6 ? W_VEIN : SCULK[y == 4 ? 4 : 3]);
      v.set(-3, 5, 0, W_RIB_D);
      v.set(-3, 4, 0, W_RIB);
      v.set(-4, 3, 0, beat(W_SOUL));
      v.box(-1, 8, -3, 1, 11, -2, (x, y, z, t) -> y == 8 ? SCULK[4] : y == 10 ? W_VEIN : SCULK[2]);
   }

   private static void wardenHead(Voxels v) {
      shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         int ax = mid(x);
         boolean fb = z == -4 || z == 3;
         if (z == -4) {
            // A wide gaping mouth with a lit throat, soul spots on the cheeks: no eyes, it hunts by sound
            if (y == -2 && ax <= 2 || y == -1 && ax <= 1) return ax == 0 && y == -2 ? beat(0x1A8A94) : W_VOID;
            if (y == -3 && ax <= 2) return W_VEIN;
            if (y == -4 && ax == 3 || y == -5 && ax == 2) return beat(W_SOUL);
         }
         return sculk(fb ? x : z, y, z == -4 ? 9 : z == 3 ? 10 : 11, headLight(x, y, z));
      });
      // A heavy brow over the face, and the jaw framing the mouth
      v.box(-4, -7, -5, 4, -5, -4, (x, y, z, t) -> y == -7 && mid(x) <= 1 ? 0 : SCULK[y == -7 ? 4 : 3]);
      v.set(-4, -1, -5, SCULK[2]);
      v.set(3, -1, -5, SCULK[2]);
      v.set(-4, -2, -5, SCULK[3]);
      v.set(3, -2, -5, SCULK[3]);
      v.set(-3, -1, -5, SCULK[2]);
      v.set(2, -1, -5, SCULK[2]);
      // Sculk growths on the jaw below the tendrils, tipped with soul light
      for (int side = 0; side < 2; side++) {
         int s = side == 0 ? -5 : 4;
         v.box(s, -7, -1, s + 1, -4, 1, (x, y, z, t) -> y == -7 ? W_VEIN : SCULK[3]);
         v.set(s, -3, -2, W_VEIN);
         v.set(s, -2, -2, SCULK[2]);
         v.set(s, -2, -1, SCULK[3]);
         v.set(s, -4, -2, beat(W_SOUL));
      }
      // A ridge of sculk over the crown
      for (int z = -3; z <= 3; z += 2) {
         v.set(-1, -9, z, z == -3 ? beat(0x30E8F0) : W_VEIN);
         v.set(0, -9, z, z == -3 ? beat(0x30E8F0) : W_VEIN);
      }
   }

   // =====================================================================================
   // Kitsune: a white kimono with drifting petals, a raised red collar and obi, pleated hakama
   // =====================================================================================

   private static final int[] K_WHITE = {0xFFCFC8C0, 0xFFE2DDD6, 0xFFF1EEE8, 0xFFFBFAF7};
   private static final int K_RED = 0xFFC81C2A, K_RED_D = 0xFF941420, K_RED_L = 0xFFE23A44, K_PINK = 0xFFF2B6C8, K_PINK_D = 0xFFE0869F, K_BRANCH = 0xFF6A4A3A,
      K_INK = 0xFF1A1014;

   /** Kimono silk: white, softly shaded, a petal drifting across it here and there. */
   private static int silk(int u, int y, float light) {
      if (Math.floorMod(u * 3 + y * 5, 17) == 0) return (u + y & 1) == 0 ? K_PINK : K_PINK_D;
      return ramp(K_WHITE, light);
   }

   /** Hakama pleats: a lit edge, the pleat, then the fold's shadow. */
   private static int pleat(int u, int y) {
      int m = Math.floorMod(u, 3);
      return m == 0 ? K_RED_L : m == 1 ? K_RED : K_RED_D;
   }

   /** A branch of cherry blossom across the back (rows y 1 to 6, columns x -4 to 3). */
   private static final String[] K_BRANCH_ART = {".....p..", "....pPp.", ".p..bp..", "pPpb....", ".pb.....", ".b......"};

   private static void kitsuneChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         // The obi's sides (its front and back are raised, below)
         if (y >= 7 && y <= 9) return y == 8 ? GOLD[1] : K_RED_D;
         if (front && y <= 5) {
            // The collar's V: the white under-robe inside it, in the shadow of the collar (raised, below)
            int open = Math.max(0, 2 - y / 2);
            if (ax < open) return K_WHITE[y == 0 ? 0 : 1];
            if (ax == open) return K_RED_D;
         }
         if (y == 0 && !front) return K_RED;
         if (back && y >= 1 && y <= 6) {
            char c = at(K_BRANCH_ART, x + 4, y - 1);
            if (c == 'p') return K_PINK;
            if (c == 'P') return GOLD[3];
            if (c == 'b') return K_BRANCH;
            return ramp(K_WHITE, torsoLight(x, y, z));
         }
         return silk(side ? z + 9 : x, y, torsoLight(x, y, z));
      });
      // The collar: a red band standing out along the V, crossing at the chest
      for (int y = 0; y <= 6; y++) {
         int band = y == 6 ? 0 : Math.max(0, 2 - y / 2) + 1;
         for (int x = -4; x < 4; x++) if (mid(x) == band) v.set(x, y, -3, y <= 1 ? K_RED_L : K_RED);
      }
      // The obi, front and back, with a gold cord round its middle knotted in front
      for (int z : new int[]{-3, 2}) {
         v.box(-4, 7, z, 4, 10, z + 1, (x, y, zz, t) -> y == 8 ? mid(x) == 0 && zz == -3 ? GOLD[3] : GOLD[2] : y == 7 ? K_RED_L : K_RED);
      }
      v.set(-1, 8, -4, GOLD[3]);
      v.set(0, 8, -4, GOLD[2]);
      // A big bow on the back: two loops, a gold knot, tails hanging
      for (int s = 0; s < 2; s++) {
         int x0 = s == 0 ? -5 : 1;
         boolean left = s == 0;
         v.box(x0, 5, 3, x0 + 4, 10, 4, (x, y, z, t) -> {
            int d = left ? x - x0 : x0 + 3 - x;
            if (d == 0 && (y == 5 || y == 9)) return 0;
            return d == 0 || y == 5 || y == 9 ? K_RED_D : d == 3 ? K_RED_D : K_RED_L;
         });
      }
      v.box(-1, 6, 3, 1, 9, 5, (x, y, z, t) -> y == 7 ? GOLD[3] : GOLD[2]);
      for (int y = 10; y <= 14; y++) {
         v.set(-2, y, 3, y == 14 ? GOLD[2] : (y & 1) == 0 ? K_RED : K_RED_L);
         if (y <= 13) v.set(1, y, 3, y == 13 ? GOLD[2] : (y & 1) == 0 ? K_RED_L : K_RED);
      }
   }

   private static void kitsuneArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         if (y >= 8) return 0;
         if (y == 7) return K_RED;
         return ramp(K_WHITE, armLight(x, y, z));
      });
      // Wide hanging sleeves: the outside and the front and back, open below the wrist, fading to pink, gold, then a red hem
      Voxels.Color sleeve = (x, y, z, t) -> {
         if (y == 11) return K_RED;
         if (y == 10) return GOLD[2];
         if (y == 9) return K_PINK;
         if (y == 8) return 0xFFF8DCE4;
         // One blossom on the outside
         if (x == ax0 - 1) {
            int dz = z < 0 ? -1 - z : z, dy = Math.abs(y - 4);
            if (dz == 0 && dy == 0) return GOLD[3];
            if (dz == 0 && dy == 1 || dz == 1 && dy == 0) return K_PINK;
         }
         return ramp(K_WHITE, armLight(x, y, z) + 0.12F);
      };
      v.box(ax0 - 1, -1, -3, ax0, 12, 3, sleeve);
      v.box(ax0, 5, -3, 1, 12, -2, sleeve);
      v.box(ax0, 5, 2, 1, 12, 3, sleeve);
      // A fold of the shoulder over the top
      v.box(ax0 - 1, -3, -2, 0, -2, 2, (x, y, z, t) -> K_WHITE[3]);
   }

   private static void kitsuneHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? K_WHITE[2] : pleat(x == -4 || x == 3 ? z : x, y));
   }

   private static void kitsuneLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> y <= 9 ? pleat(x == -2 || x == 1 ? z + 1 : x, y) : 0);
      // The hakama is wide: it flares out from the thigh down in pleats, a dark hem at the bottom
      v.box(-3, 2, -3, 2, 11, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         int u = x == -3 ? z + 1 : x;
         return y == 10 ? K_RED_D : pleat(u, y);
      });
   }

   private static void kitsuneMask(Voxels v) {
      shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         int ax = mid(x);
         // Only the face: a red cord holds it round the head
         if (z != -4) return y == -6 ? K_RED_D : 0;
         if (y == -4 && (ax == 1 || ax == 2)) return K_INK;
         if (y == -5 && ax >= 2 || y == -2 && ax == 3) return K_RED;
         if (y == -7 && ax == 0) return beat(0x60C8FF);
         if (y == -6 && ax == 0) return K_RED;
         return ramp(K_WHITE, headLight(x, y, z));
      });
      // The muzzle, a black nose, a thin red mouth
      v.box(-2, -3, -5, 2, 0, -4, (x, y, z, t) -> y == -1 && mid(x) == 0 ? K_RED_D : K_WHITE[y == -3 ? 3 : 2]);
      v.box(-1, -3, -6, 1, -1, -5, (x, y, z, t) -> y == -3 ? K_INK : K_WHITE[3]);
      // Tall pointed ears, red inside
      for (int side = 0; side < 2; side++) {
         for (int y = -12; y <= -8; y++) {
            int w = y >= -9 ? 3 : y >= -11 ? 2 : 1;
            for (int i = 0; i < w; i++) {
               int x = side == 0 ? -4 + i : 3 - i;
               boolean inner = i == 1 && y >= -10;
               v.set(x, y, -1, y == -12 ? K_RED : inner ? K_RED : K_WHITE[3]);
               v.set(x, y, 0, y == -12 ? K_RED_D : K_WHITE[1]);
            }
         }
         // A tassel hanging from the cord, with a little gold bell
         int tx = side == 0 ? -5 : 4;
         v.set(tx, -6, 1, GOLD[2]);
         v.set(tx, -5, 1, GOLD[3]);
         v.set(tx, -4, 1, K_RED);
         v.set(tx, -3, 1, K_RED_L);
         v.set(tx, -2, 1, K_RED);
      }
   }

   // =====================================================================================
   // Mage: a starry robe over a lighter under-robe, gold trim, a wide collar, bell sleeves
   // =====================================================================================

   private static final int[] M_ROBE = {0xFF1C0D36, 0xFF27134A, 0xFF331A5E, 0xFF402270, 0xFF512E88};
   private static final int[] M_INNER = {0xFF4A2C8C, 0xFF5C3AA6, 0xFF7048BE};
   private static final int M_STAR = 0xFFD8C8F8, M_LEATHER = 0xFF4A2E1E, M_LEATHER_L = 0xFF6A4228;

   /** Robe cloth: deep purple shaded from above, a small star here and there, the brightest twinkling. */
   private static int starCloth(int x, int y, int z, float light) {
      float h = Voxels.hash(x * 11 + 5, y * 7, z * 13 - 3);
      if (h > 0.985F) return beat(0xF0E4FF);
      if (h > 0.955F) return M_STAR;
      return ramp(M_ROBE, light);
   }

   /** A crescent moon and a star on the back (rows y 2 to 7, columns x -3 to 2). */
   private static final String[] M_MOON_ART = {".##...", "##....", "#...*.", "##.***", ".##.*.", "..##.."};

   private static void mageChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1;
         if (y == 0) return GOLD[1];
         if (y == 8) return M_LEATHER;
         if (front) {
            // The robe hangs open over a lighter under-robe; its gold trim is raised, below
            int open = y <= 2 ? 2 : 1;
            if (ax < open) return ramp(M_INNER, 0.9F - y / 14.0F);
            if (ax == open) return GOLD[0];
         }
         if (back && y >= 2 && y <= 7) {
            char c = at(M_MOON_ART, x + 3, y - 2);
            if (c == '#') return GOLD[2];
            if (c == '*') return beat(0xF0E4FF);
         }
         return starCloth(x, y, z, torsoLight(x, y, z));
      });
      // Gold trim down the robe's opening, and round the neck
      for (int y = 1; y <= 11; y++) {
         if (y == 8) continue;
         int open = y <= 2 ? 2 : 1;
         for (int x = -4; x < 4; x++) if (mid(x) == open) v.set(x, y, -3, y % 3 == 0 ? GOLD[3] : GOLD[2]);
      }
      // The belt, front and back, with a gold buckle
      for (int z : new int[]{-3, 2}) v.box(-4, 8, z, 4, 9, z + 1, (x, y, zz, t) -> mid(x) == 0 && zz == -3 ? GOLD[3] : mid(x) == 3 ? M_LEATHER : M_LEATHER_L);
      v.set(-1, 8, -4, GOLD[2]);
      v.set(0, 8, -4, GOLD[3]);
      // An amulet on a gold chain: a crystal that pulses
      v.set(-1, 3, -3, GOLD[2]);
      v.set(0, 3, -3, GOLD[2]);
      v.set(-1, 4, -3, beat(0xD0A0FF));
      v.set(0, 4, -3, beat(0xD0A0FF));
      v.set(-1, 5, -3, GOLD[1]);
      v.set(0, 5, -3, GOLD[1]);
      // A pouch and a potion on the belt
      v.box(2, 9, -3, 4, 12, -2, (x, y, z, t) -> y == 9 ? M_LEATHER : y == 10 && x == 2 ? GOLD[2] : M_LEATHER_L);
      v.set(-4, 9, -3, 0xFFB08A58);
      v.set(-4, 10, -3, glow(0x60F0C0));
      v.set(-4, 11, -3, glow(0x30C8A0));
      v.set(-3, 10, -3, glow(0x60F0C0));
      v.set(-3, 11, -3, glow(0x30C8A0));
      // A tall collar standing up behind the head, gold edged
      for (int x = -5; x <= 4; x++) {
         int ax = mid(x);
         int top = ax >= 4 ? -2 : ax == 3 ? -3 : -4;
         for (int y = top; y <= -1; y++) v.set(x, y, 4, y == top || ax == 4 ? GOLD[2] : ramp(M_ROBE, 0.75F + y * 0.07F));
      }
      for (int z = 2; z <= 3; z++) {
         v.set(-5, -1, z, M_ROBE[3]);
         v.set(4, -1, z, M_ROBE[3]);
         v.set(-5, -2, z, GOLD[2]);
         v.set(4, -2, z, GOLD[2]);
      }
   }

   private static void mageArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> y <= 6 ? starCloth(x, y + 20, z, armLight(x, y, z)) : y == 7 ? M_INNER[0] : 0);
      // A mantle over the shoulder, edged in gold, a gem on top
      v.box(ax0 - 1, -3, -3, 1, -2, 3, (x, y, z, t) -> x == ax0 - 1 || z == -3 || z == 2 ? GOLD[2] : M_ROBE[4]);
      v.box(ax0 - 1, -2, -3, ax0, 2, 3, (x, y, z, t) -> y == 1 ? GOLD[2] : z == -3 || z == 2 ? GOLD[1] : starCloth(x, y, z, 0.8F));
      v.box(ax0, -2, -3, 0, 0, -2, (x, y, z, t) -> y == -1 ? GOLD[2] : M_ROBE[3]);
      v.box(ax0, -2, 2, 0, 0, 3, (x, y, z, t) -> y == -1 ? GOLD[2] : M_ROBE[3]);
      v.set(ax0, -4, 0, beat(0xD0A0FF));
      v.set(ax0, -4, -1, GOLD[2]);
      // Bell sleeves: flaring out to a gold hem at the wrist
      Voxels.Color bell = (x, y, z, t) -> y == 8 ? GOLD[2] : y == 7 ? GOLD[0] : starCloth(x, y + 9, z, armLight(x, y, z) + 0.1F);
      v.box(ax0 - 1, 4, -3, ax0, 9, 3, bell);
      v.box(ax0, 5, -3, 1, 9, -2, bell);
      v.box(ax0, 5, 2, 1, 9, 3, bell);
   }

   private static void mageHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? M_LEATHER : starCloth(x, y + 30, z, 0.45F + grain(x, y, z)));
   }

   private static void mageLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> y <= 10 ? starCloth(x, y + 40, z, legLight(x, y, z)) : 0);
      // The robe hangs to the ankle, flaring out to a gold hem
      v.box(-3, 3, -3, 2, 12, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         return y == 11 ? GOLD[2] : y == 10 ? GOLD[0] : starCloth(x, y + 50, z, legLight(x, y, z) + 0.08F);
      });
   }

   // =====================================================================================
   // Dragon: overlapping green scales, a plated gold belly, bone spines, horned pauldrons, a skull helm
   // =====================================================================================

   private static final int[] D_SCALE = {0xFF0E2E1A, 0xFF174A2A, 0xFF22693A, 0xFF30884A, 0xFF4CAE66};
   private static final int[] D_BELLY = {0xFF7A5C28, 0xFFA8823E, 0xFFD2AE5E, 0xFFF0D488};

   /**
    * Scales as a lattice of diamonds: a dark line where two scales meet, each scale lit at its top and shaded at its
    * lower point. light dims the whole part toward its lower end.
    */
   private static int scale(int u, int y, float light) {
      int a = Math.floorMod(u + y, 4), b = Math.floorMod(u - y, 4);
      int tone = a == 0 || b == 0 ? 1 : a < b ? 4 : a == b ? 3 : 2;
      if (light < 0.45F) tone = Math.max(0, tone - 1);
      return D_SCALE[tone];
   }

   private static void dragonChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, side = x == -4 || x == 3;
         if (y == 0) return (x + z & 1) == 0 ? D_SCALE[2] : D_SCALE[0];
         // Under the belly plates (raised, below) and round them
         if (front && ax <= 1) return D_BELLY[0];
         if (front && ax == 2) return D_SCALE[0];
         return scale(side ? z : x, y, torsoLight(x, y, z));
      });
      // The belly: plates of pale armor, each lit along its top, a gap between them
      for (int y = 1; y <= 11; y++) {
         if (y % 3 == 0) continue;
         for (int x = -2; x < 2; x++) v.set(x, y, -3, y % 3 == 1 ? mid(x) == 0 ? D_BELLY[3] : D_BELLY[2] : D_BELLY[1]);
      }
      // Bone spines down the back, the biggest between the shoulders
      for (int y = 1; y <= 10; y += 2) {
         int tone = y < 5 ? 3 : 2;
         v.set(-1, y, 2, BONE[tone]);
         v.set(0, y, 2, BONE[tone]);
         if (y <= 7) {
            v.set(-1, y - 1, 3, BONE[tone - 1]);
            v.set(0, y - 1, 3, BONE[tone - 1]);
         }
         if (y <= 3) {
            v.set(-1, y - 2, 4, BONE[4]);
            v.set(0, y - 2, 4, BONE[3]);
         }
      }
   }

   private static void dragonArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         boolean side = x == ax0 || x == 0;
         return y <= 6 ? scale(side ? z : x, y, armLight(x, y, z)) : y == 7 ? D_BELLY[1] : 0;
      });
      // A pauldron of big scales rimmed in gold, two curved horns up off it
      v.box(ax0 - 1, -3, -3, 1, -2, 3, (x, y, z, t) -> z == -3 || z == 2 || x == ax0 - 1 ? D_BELLY[2] : scale(x + z, y, 1.0F));
      v.box(ax0 - 2, -2, -3, ax0, 1, 3, (x, y, z, t) -> y == 0 ? D_BELLY[1] : x == ax0 - 2 && (z == -3 || z == 2) ? 0 : scale(z, y, 1.0F));
      int[][] horn = {{-1, -4, -1}, {-2, -5, -1}, {-2, -6, -1}, {-3, -7, -1}, {0, -4, 1}, {-1, -5, 1}, {-1, -6, 1}};
      for (int i = 0; i < horn.length; i++) v.set(ax0 + horn[i][0], horn[i][1], horn[i][2], BONE[i == 3 || i == 6 ? 1 : i == 2 || i == 5 ? 2 : 3]);
      // A plated bracer with claws on the wrist
      v.box(ax0 - 1, 5, -3, 1, 8, 3, (x, y, z, t) -> x != ax0 - 1 && z != -3 && z != 2 ? 0 : y == 6 ? scale(x + z, y, 1.0F) : D_BELLY[y == 5 ? 2 : 1]);
      v.set(ax0 - 2, 6, -1, BONE[3]);
      v.set(ax0 - 2, 6, 1, BONE[3]);
      v.set(ax0 - 2, 5, 0, BONE[2]);
   }

   private static void dragonHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? D_BELLY[1] : scale(x == -4 || x == 3 ? z : x, y, 0.4F));
   }

   private static void dragonLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         boolean side = x == -2 || x == 1;
         return y == 11 ? D_SCALE[0] : scale(side ? z : x, y, legLight(x, y, z));
      });
      // A knee spike, a fin on the outside of the thigh, pale plates down the shin
      v.box(-1, 5, -3, 1, 7, -2, (x, y, z, t) -> BONE[y == 5 ? 3 : 2]);
      v.set(-1, 4, -4, BONE[4]);
      v.set(0, 4, -4, BONE[3]);
      v.set(-3, 2, 0, BONE[3]);
      v.set(-4, 1, 0, BONE[2]);
      v.set(-3, 3, 0, BONE[2]);
      for (int y = 8; y <= 10; y++) for (int x = -1; x < 1; x++) v.set(x, y, -3, y == 9 ? D_BELLY[1] : D_BELLY[2]);
   }

   private static void dragonHead(Voxels v) {
      // A bone skull worn over the head: the crown and the back, its upper jaw out over the brow
      shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         if (z == -4 && y > -6 || y > -4 && z < 1) return 0;
         // Deep eye sockets either side of the snout, a red light in them
         if (z == -4 && (x == -4 || x == 3) && y >= -7) return y == -7 ? glow(0xFF4A20) : 0xFF160C08;
         // A crack over the crown, the seam down the back
         if (y == -8 && x == 1 && z >= -2 && z <= 1 || z == 3 && mid(x) == 0 && y >= -5) return BONE[1];
         return ramp(BONE, headLight(x, y, z) + 0.1F);
      });
      v.box(-3, -9, -8, 3, -6, -4, (x, y, z, t) -> {
         int ax = mid(x);
         if (z == -8 && ax == 2) return 0;
         if (y == -9 && z == -8 && ax == 0) return 0;
         if (y == -9 && z == -7 && ax == 1) return 0xFF2A2018;
         return ramp(BONE, 0.95F - (y + 9) * 0.12F);
      });
      // Brow ridges over the sockets
      for (int s = 0; s < 2; s++) {
         int x = s == 0 ? -4 : 3;
         v.set(x, -9, -5, BONE[3]);
         v.set(x, -9, -6, BONE[2]);
         v.set(x, -10, -4, BONE[4]);
      }
      // Fangs along the jaw: long ones at the corners
      for (int x = -2; x <= 1; x++) {
         v.set(x, -6, -8, BONE[4]);
         if (mid(x) == 1) v.set(x, -5, -8, BONE[3]);
      }
      for (int s = 0; s < 2; s++) {
         int x = s == 0 ? -3 : 2;
         v.set(x, -6, -7, BONE[3]);
         v.set(x, -6, -5, BONE[3]);
      }
      // Thick horns sweeping up and back, ridged, darker toward the tips; the jaw's hinge below them
      int[][] horn = {{-4, -9, 1}, {-3, -9, 1}, {-4, -9, 2}, {-3, -9, 2}, {-4, -10, 2}, {-4, -10, 3}, {-4, -11, 3}, {-4, -11, 4}, {-5, -12, 4}, {-5, -12, 5}, {-5, -13, 6}};
      for (int i = 0; i < horn.length; i++) {
         int col = BONE[i >= 9 ? 0 : i >= 7 ? 1 : (i & 1) == 0 ? 3 : 2];
         v.set(horn[i][0], horn[i][1], horn[i][2], col);
         v.set(-1 - horn[i][0], horn[i][1], horn[i][2], col);
      }
      for (int s = 0; s < 2; s++) {
         int x = s == 0 ? -5 : 4;
         v.box(x, -3, 0, x + 1, -1, 3, (xx, y, z, t) -> BONE[y == -3 ? 3 : 2]);
      }
      // Bumps of the spine down the back of the skull
      for (int y = -7; y <= -3; y += 2) {
         v.set(-1, y, 4, BONE[3]);
         v.set(0, y, 4, BONE[2]);
      }
   }

   // =====================================================================================
   // Scary Deer: shaggy fur hanging in strands, a bare ribcage, bone pauldrons, a deer skull with antlers
   // =====================================================================================

   private static final int[] FUR = {0xFF1A120C, 0xFF2A1E16, 0xFF3A2A1E, 0xFF4E3826, 0xFF664A32};
   private static final int HOLLOW = 0xFF120A0A;

   /** Shaggy fur: strands a few cells long hanging down each column, dark at the root, lighter at the tip. w tells the faces apart. */
   private static int fur(int u, int y, int w, float light) {
      int phase = (int)(Voxels.hash(u * 7 + 3, w * 5, 11) * 4.0F);
      int s = Math.floorMod(y + phase, 4);
      int tone = s == 3 ? 3 : s == 0 ? 1 : 2;
      if (light < 0.45F) tone--;
      if (Voxels.hash(u, w, 5) < 0.3F) tone--;
      return FUR[Math.max(0, tone)];
   }

   private static void wendigoChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         // The cloak hangs open over a bare ribcage: the breastbone, and the dark hollow behind the ribs (raised, below)
         if (front && ax <= 2 && y >= 2 && y <= 8) return ax == 0 ? BONE[(y & 1) == 1 ? 2 : 1] : HOLLOW;
         if (back && ax == 0 && y >= 1) return (y & 1) == 0 ? BONE[1] : HOLLOW;
         return fur(side ? z + 20 : x, y, front ? 0 : back ? 1 : 2, torsoLight(x, y, z));
      });
      for (int y = 3; y <= 7; y += 2) {
         for (int x = -4; x < 4; x++) {
            int ax = mid(x);
            if (ax == 0 || y == 7 && ax == 3) continue;
            v.set(x, y, -3, BONE[ax == 3 ? 1 : y == 3 ? 3 : 2]);
         }
      }
      // A ruff of fur round the neck, ragged at its lower edge, with a string of teeth under it
      for (int z : new int[]{-3, 2}) {
         v.box(-4, 0, z, 4, 2, z + 1, (x, y, zz, t) -> y == 1 && Voxels.hash(x, zz, 3) > 0.6F ? 0 : fur(x, y + 2, zz + 9, 0.95F));
      }
      for (int x : new int[]{-3, -1, 0, 2}) v.set(x, 2, -3, BONE[mid(x) == 0 ? 4 : 3]);
      // Vertebrae standing out of the back
      for (int y = 1; y <= 10; y += 3) {
         v.set(-1, y, 2, BONE[3]);
         v.set(0, y, 2, BONE[2]);
         v.set(-1, y + 1, 2, BONE[1]);
         v.set(0, y + 1, 2, BONE[1]);
      }
      // Strands hanging past the hem, front and back
      for (int x = -4; x < 4; x++) {
         for (int z : new int[]{-2, 1}) {
            int len = (int)(Voxels.hash(x, z, 47) * 3.0F);
            for (int y = 12; y < 12 + len; y++) v.set(x, y, z, fur(x, y, z + 7, 0.3F));
         }
      }
   }

   private static void wendigoArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         boolean side = x == ax0 || x == 0;
         return y <= 8 ? fur(side ? z + 30 : x + 40, y, 3, armLight(x, y, z)) : y == 9 ? BONE[2] : 0;
      });
      // Ragged fur over the shoulder, a pauldron of rib bones on top with a spike
      v.box(ax0 - 1, -3, -3, 1, -1, 3, (x, y, z, t) -> y == -3 ? BONE[(z & 1) == 0 ? 3 : 1] : fur(x + z, y + 4, 9, 0.9F));
      v.box(ax0 - 1, -1, -3, ax0, 2, 3, (x, y, z, t) -> Voxels.hash(x * 5, y, z * 3) > 0.7F ? 0 : fur(z, y + 3, 10, 0.8F));
      v.set(ax0 - 1, -4, 0, BONE[3]);
      v.set(ax0 - 1, -5, 0, BONE[4]);
      v.set(ax0 - 1, -4, -2, BONE[2]);
      // Claws past the fingers
      for (int x = ax0; x <= 0; x += 2) {
         v.set(x, 10, -2, BONE[3]);
         v.set(x, 11, -2, BONE[1]);
      }
   }

   private static void wendigoHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> fur(x == -4 || x == 3 ? z + 20 : x, y, z == -2 ? 0 : 1, 0.4F));
   }

   private static void wendigoLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         boolean side = x == -2 || x == 1;
         return y <= 9 ? fur(side ? z + 50 : x + 60, y, 4, legLight(x, y, z)) : 0;
      });
      // Tufts down the outside, and a bone tied to the thigh
      for (int y = 0; y <= 9; y++) {
         for (int z = -2; z <= 1; z++) if (Voxels.hash(y, z, 53) > 0.62F) v.set(-3, y, z, fur(z, y, 12, 0.7F));
      }
      for (int y = 1; y <= 5; y++) v.set(-3, y, -1, y == 1 || y == 5 ? BONE[4] : BONE[2]);
      v.set(-3, 1, 0, BONE[3]);
      v.set(-3, 5, 0, BONE[3]);
      v.set(-3, 3, 0, 0xFF2A1A10);
   }

   private static void deerSkull(Voxels v) {
      shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         int ax = mid(x);
         if (z == -4) {
            // Deep sockets with red eyes that flicker, under a shadowed brow
            if ((y == -5 || y == -4) && ax >= 2) return y == -5 && ax == 2 ? beat(0xFF2A10) : HOLLOW;
            if (y == -6 && ax >= 2) return BONE[1];
            return ramp(BONE, headLight(x, y, z) + 0.08F);
         }
         return fur(z == 3 ? x : z + 70, y + 8, 5, headLight(x, y, z));
      });
      // The long snout: a nose cavity at its tip, teeth along the jaw
      v.box(-2, -6, -9, 2, -2, -4, (x, y, z, t) -> {
         if (z == -9 && y <= -5 && mid(x) == 0) return HOLLOW;
         if (y == -3 && z <= -6 && (x + z & 1) == 0) return BONE[0];
         return ramp(BONE, 0.95F - (y + 6) * 0.13F);
      });
      // A ragged fur hood over the back of the skull
      for (int x = -5; x <= 4; x++) {
         for (int y = -9; y <= -1; y++) {
            for (int z = -3; z <= 4; z++) {
               boolean outside = x == -5 || x == 4 || y == -9 || z == 4;
               if (outside && Voxels.hash(x * 7, y * 3, z * 5) > 0.42F) v.set(x, y, z, fur(x + z, y + 9, 6, y <= -8 ? 0.9F : 0.6F));
            }
         }
      }
      // Huge antlers: thick at the root, paler toward the tines
      int[][] antler = {{-4, -9}, {-5, -10}, {-6, -11}, {-7, -12}, {-8, -13}, {-9, -14}, {-10, -15}, {-11, -16}, {-12, -17}, {-13, -18},
         {-5, -11}, {-5, -12}, {-4, -13}, {-4, -14}, {-7, -13}, {-7, -14}, {-7, -15}, {-6, -16}, {-9, -15}, {-9, -16}, {-9, -17}, {-8, -18},
         {-11, -15}, {-12, -15}, {-13, -14}, {-12, -18}, {-13, -19}};
      for (int[] a : antler) {
         float d = (float)Math.sqrt((a[0] + 4) * (a[0] + 4) + (a[1] + 9) * (a[1] + 9));
         int col = BONE[d < 3.0F ? 0 : d < 6.0F ? 1 : d < 10.0F ? 2 : 3];
         v.set(a[0], a[1], 1, col);
         v.set(-1 - a[0], a[1], 1, col);
         if (d < 4.0F) {
            v.set(a[0], a[1], 0, col);
            v.set(-1 - a[0], a[1], 0, col);
         }
      }
   }

   // =====================================================================================
   // Ender Dragon: black plates in bands, chest plates open over a core of ender light, lit seams, horns
   // =====================================================================================

   private static final int[] OBS = {0xFF07040C, 0xFF0E0818, 0xFF160D24, 0xFF201434, 0xFF2E1E4A};
   private static final int E_EDGE = 0xFF3C2A5E, E_MAG = 0xC838E8, E_PINK = 0xFF70F0, E_WHITE = 0xFFE0FF;

   /** Ender armor: bands of dark plates three cells tall, each lit along its top, black seams between and across them. */
   private static int plate(int u, int y, float light) {
      int m = Math.floorMod(y, 3);
      if (m == 2) return OBS[0];
      if (Math.floorMod(u + Math.floorDiv(y, 3) * 2, 4) == 0) return OBS[1];
      return ramp(OBS, m == 0 ? light + 0.2F : light - 0.05F);
   }

   private static void enderChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (front) {
            // A heart of ender light in the hollow between the chest plates (raised, below), lit seams across the stomach
            if (ax == 0 && y >= 3 && y <= 5 || ax == 1 && y == 4) return y == 4 && ax == 0 ? beat(0xFFF0FF) : beat(E_PINK);
            if (ax <= 1 && y >= 2 && y <= 6) return OBS[0];
            if (ax <= 2 && (y == 8 || y == 10)) return glow(E_MAG);
         }
         if (y == 0) return E_EDGE;
         if (back && ax == 0 && y >= 1 && y <= 10) return y % 2 == 0 ? glow(E_MAG) : OBS[0];
         return plate(side ? z : x, y, torsoLight(x, y, z));
      });
      // The chest plates, their inner edges lit: a V of light down to the core
      for (int y = 1; y <= 6; y++) {
         int in = y <= 1 ? 1 : y <= 5 ? 2 : 3;
         for (int x = -4; x < 4; x++) {
            int ax = mid(x);
            if (ax < in) continue;
            v.set(x, y, -3, ax == in ? glow(E_MAG) : y == 1 ? E_EDGE : OBS[ax == 3 ? 2 : 3]);
         }
      }
      // Spines of ender light down the back
      for (int y = 1; y <= 9; y += 2) {
         v.set(-1, y, 2, OBS[1]);
         v.set(0, y, 2, OBS[1]);
         v.set(-1, y - 1, 3, glow(y < 5 ? 0xFFD0FF : E_PINK));
         v.set(0, y - 1, 3, glow(y < 5 ? 0xFFD0FF : E_PINK));
      }
   }

   private static void enderArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         boolean side = x == ax0 || x == 0;
         return y <= 7 ? plate(side ? z : x, y, armLight(x, y, z)) : y == 8 ? glow(E_MAG) : OBS[0];
      });
      // A layered pauldron: a cap, a flap down the outside edged with light, a second plate over it, spikes lit at the tips
      v.box(ax0 - 1, -3, -3, 1, -2, 3, (x, y, z, t) -> x == ax0 - 1 || z == -3 || z == 2 ? E_EDGE : OBS[3]);
      v.box(ax0 - 1, -2, -3, ax0, 1, 3, (x, y, z, t) -> y == 0 ? glow(E_MAG) : OBS[y == -2 ? 3 : 2]);
      v.box(ax0 - 2, -3, -2, ax0 - 1, -1, 2, (x, y, z, t) -> y == -3 ? E_EDGE : OBS[3]);
      int[][] spikes = {{0, -1}, {1, 1}, {-1, 0}};
      for (int i = 0; i < spikes.length; i++) {
         int sx = ax0 + spikes[i][0], sz = spikes[i][1];
         if (sx > -1) sx = -1;
         v.set(sx, -4, sz, OBS[3]);
         if (i == 0) v.set(sx, -5, sz, OBS[4]);
         v.set(sx, i == 0 ? -6 : -5, sz, glow(i == 0 ? 0xFFD0FF : E_PINK));
      }
      // A plate on the forearm
      v.box(ax0 - 1, 4, -2, ax0, 8, 2, (x, y, z, t) -> y == 4 ? E_EDGE : y == 7 ? OBS[1] : OBS[3]);
   }

   private static void enderHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> {
         if (y == 8) return z == -2 && mid(x) == 0 ? glow(E_PINK) : OBS[0];
         return plate(x == -4 || x == 3 ? z : x, y, 0.4F);
      });
   }

   private static void enderLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         boolean side = x == -2 || x == 1;
         if (y == 11) return OBS[0];
         // A line of light down the outside
         if (x == -2 && z == 0 && y >= 1 && y <= 9) return glow(E_MAG);
         return plate(side ? z : x, y, legLight(x, y, z));
      });
      // A knee plate with a spike, a plate down the shin
      v.box(-2, 4, -3, 2, 7, -2, (x, y, z, t) -> y == 5 && mid(x) == 0 ? glow(E_PINK) : y == 4 ? E_EDGE : OBS[y == 6 ? 1 : 3]);
      v.set(-1, 5, -4, OBS[3]);
      v.set(-1, 4, -5, glow(0xFFD0FF));
      v.box(-1, 8, -3, 1, 11, -2, (x, y, z, t) -> y == 8 ? E_EDGE : OBS[y == 10 ? 1 : 3]);
   }

   private static void enderHead(Voxels v) {
      shell(v, -4, -8, -4, 4, 0, 4, (x, y, z, t) -> {
         int ax = mid(x);
         if (z == -4) {
            // Big glowing eyes under a heavy brow, a gem on the forehead
            if (y == -5 && (ax == 1 || ax == 2)) return ax == 1 ? glow(0xFFF0FF) : glow(E_PINK);
            if (y == -4 && (ax == 1 || ax == 2)) return glow(E_MAG);
            if (y == -7 && ax == 0) return beat(0xFF80FF);
         }
         boolean fb = z == -4 || z == 3;
         return plate(fb ? x : z, y + 8, headLight(x, y, z));
      });
      v.box(-4, -7, -5, 4, -5, -4, (x, y, z, t) -> y == -7 && mid(x) <= 1 ? 0 : y == -6 ? OBS[2] : E_EDGE);
      // The snout, glowing teeth and nostrils
      v.box(-3, -3, -6, 3, 0, -4, (x, y, z, t) -> {
         if ((x == -3 || x == 2) && z == -6 && y == -3) return 0;
         if (z == -6 && y == -3 && (x == -2 || x == 1)) return glow(E_PINK);
         if (y == -1 && z == -6 && x > -3 && x < 2) return (x & 1) == 0 ? glow(E_WHITE) : OBS[0];
         return OBS[y == -3 ? 4 : z == -6 ? 3 : 2];
      });
      // Fins on the cheeks
      for (int s = 0; s < 2; s++) {
         int fx = s == 0 ? -5 : 4;
         v.box(fx, -5, 0, fx + 1, -1, 3, (x, y, z, t) -> z == 2 || y == -5 ? glow(E_MAG) : OBS[3]);
      }
      // Horns: thick at the base, swept up and back, lit at the tips
      int[][] horn = {{-4, -9, 0}, {-3, -9, 0}, {-4, -9, 1}, {-3, -9, 1}, {-4, -10, 1}, {-4, -10, 2}, {-4, -11, 2}, {-4, -11, 3}, {-4, -12, 4}, {-4, -12, 5}};
      for (int i = 0; i < horn.length; i++) {
         int col = i == 9 ? glow(E_WHITE) : i == 8 ? glow(E_PINK) : OBS[i >= 6 ? 4 : i >= 4 ? 3 : 2];
         v.set(horn[i][0], horn[i][1], horn[i][2], col);
         v.set(-1 - horn[i][0], horn[i][1], horn[i][2], col);
      }
   }

   // =====================================================================================
   // Wind: airy white robes trimmed in teal, a wrapped collar, a sash with ribbons, wide sleeves, a hood
   // =====================================================================================

   private static final int[] AIR = {0xFFC4DADA, 0xFFDCEBEB, 0xFFEEF7F7, 0xFFFFFFFF};
   private static final int[] TEAL = {0xFF2A7E76, 0xFF3A9A90, 0xFF4AB0A4, 0xFF86DCD0};
   private static final int GUST = 0xFFB4E6E0;

   /** Wind cloth: soft white, a long shallow gust line blowing across it now and then. */
   private static int breeze(int u, int y, int w, float light) {
      if (Math.floorMod(Math.round(u * 0.5F + y + 2.0F * (float)Math.sin(u * 0.8F + w)), 9) == 0) return GUST;
      return ramp(AIR, light);
   }

   /** Two gusts on the back (rows y 2 to 6, columns x -3 to 2). */
   private static final String[] GUST_ART = {"##..##", "..##..", "......", "##..##", "..##.."};

   private static void windChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (y == 0 || y == 11) return TEAL[y == 0 ? 1 : 2];
         if (y == 8 || y == 9) return TEAL[1];
         // The wrapped collar's V: a pale under-layer inside it
         if (front && y <= 5 && ax < Math.max(0, 2 - y / 2) + 1) return ax < Math.max(0, 2 - y / 2) ? GUST : TEAL[0];
         if (back && at(GUST_ART, x + 3, y - 2) == '#') return TEAL[2];
         return breeze(side ? z : x, y, front ? 0 : back ? 1 : 2, torsoLight(x, y, z));
      });
      // The collar's teal band standing out along the V
      for (int y = 0; y <= 6; y++) {
         int band = y == 6 ? 0 : Math.max(0, 2 - y / 2) + 1;
         for (int x = -4; x < 4; x++) if (mid(x) == band) v.set(x, y, -3, TEAL[y <= 1 ? 3 : 2]);
      }
      // A sash round the waist, front and back, knotted at one side with ribbons hanging
      for (int z : new int[]{-3, 2}) v.box(-4, 8, z, 4, 10, z + 1, (x, y, zz, t) -> TEAL[y == 8 ? 3 : 2]);
      v.box(-4, 8, -4, -2, 10, -3, (x, y, z, t) -> TEAL[y == 8 ? 3 : 1]);
      for (int y = 10; y <= 13; y++) {
         v.set(-4, y, -3, TEAL[(y & 1) == 0 ? 2 : 1]);
         if (y <= 12) v.set(-3, y, -3, TEAL[(y & 1) == 0 ? 3 : 2]);
      }
   }

   private static void windArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         boolean side = x == ax0 || x == 0;
         return y <= 7 ? breeze(side ? z : x, y, 3, armLight(x, y, z)) : y == 8 ? TEAL[2] : 0;
      });
      // Wide airy sleeves with a teal hem, hanging open at the wrist; a short cape over the shoulder
      Voxels.Color cloth = (x, y, z, t) -> y == 9 ? TEAL[2] : y == 8 ? GUST : breeze(z, y, 4, armLight(x, y, z) + 0.12F);
      v.box(ax0 - 1, -1, -3, ax0, 10, 3, cloth);
      v.box(ax0, 6, -3, 1, 10, -2, cloth);
      v.box(ax0, 6, 2, 1, 10, 3, cloth);
      v.box(ax0 - 1, -3, -3, 1, -2, 3, (x, y, z, t) -> z == -3 || z == 2 ? TEAL[2] : AIR[3]);
      v.box(ax0 - 2, -3, -3, ax0 - 1, 1, 3, (x, y, z, t) -> y == 0 ? TEAL[2] : AIR[y == -3 ? 3 : 2]);
   }

   private static void windHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? TEAL[1] : breeze(x == -4 || x == 3 ? z : x, y, 5, 0.5F));
   }

   private static void windLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         boolean side = x == -2 || x == 1;
         int u = side ? z : x;
         // Below the knee the leg is wrapped: pale cloth bound with teal
         if (y >= 6) return Math.floorMod(y + u, 3) == 0 ? TEAL[2] : AIR[y >= 10 ? 0 : 1];
         return breeze(u, y, 6, legLight(x, y, z));
      });
      // Loose trousers gathered under the knee with a teal band
      v.box(-3, 1, -3, 2, 7, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         return y == 6 ? TEAL[2] : breeze(x == -3 ? z : x, y, 7, legLight(x, y, z) + 0.1F);
      });
      // Ribbon ends fluttering off the ankle
      v.set(-3, 9, 1, TEAL[2]);
      v.set(-3, 10, 2, TEAL[2]);
      v.set(-4, 11, 2, TEAL[1]);
      v.set(-4, 11, 3, GUST);
   }

   private static void windHood(Voxels v) {
      shell(v, -5, -9, -5, 5, 0, 5, (x, y, z, t) -> {
         if (x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8) return 0;
         if (z == -5 && x >= -3 && x <= 2 && y >= -6) return 0;
         if (y == -9 && (x <= -4 || x >= 3 || z <= -4 || z >= 3)) return 0;
         // A teal trim round the face, a glowing swirl on the brow
         if (z == -5 && (x == -4 || x == 3 || y == -7)) return TEAL[2];
         if (z == -5 && y == -8 && (x == -1 || x == 0)) return glow(0xA8F8F0);
         if (y == -1) return TEAL[1];
         boolean fb = z == -5 || z == 4;
         return breeze(fb ? x : z, y + 9, 8, headLight(x, y, z) + 0.05F);
      });
      // A flap hanging at the back
      v.box(-2, -8, 5, 2, -3, 6, (x, y, z, t) -> y == -4 ? TEAL[2] : AIR[y <= -7 ? 3 : 2]);
   }

   // =====================================================================================
   // The training gi (and the torn one): creased red cloth wrapped in a V over black, a knotted belt, a crest
   // =====================================================================================

   private static final int[] GI = {0xFF8A1A0E, 0xFFAE2414, 0xFFD2301C, 0xFFE84A30, 0xFFF46E50};
   private static final int[] INK = {0xFF0C0C10, 0xFF16161C, 0xFF22222A, 0xFF30303A};

   /** Gi cloth: lit from above, a fold's shadow down every fourth column. */
   private static int giCloth(int u, int y, float light) {
      return ramp(GI, Math.floorMod(u, 4) == 0 ? light - 0.14F : light);
   }

   /** Where the gi's lapel runs on each row: column 3 at the shoulders down to the middle at the belt. */
   private static int lapel(int y) {
      return Math.max(0, Math.min(3, (7 - y) / 2));
   }

   /** The school's crest on the back (rows y 2 to 7, columns x -3 to 2). */
   private static final String[] CREST_ART = {".####.", "######", "##rr##", "##rr##", "######", ".####."};

   private static void giChest(Voxels v, boolean torn) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         // After a long fight it is ripped through to the skin
         if (torn && y >= 2 && y <= 8 && Voxels.hash(x * 3, y + 11, z * 5) > 0.78F) return 0;
         if (y == 9 || y == 10) return INK[1];
         if (front && y <= 6 && ax < lapel(y)) return INK[y == 0 ? 2 : 1];
         if (back && y >= 2 && y <= 7) {
            char c = at(CREST_ART, x + 3, y - 2);
            if (c == '#') return 0xFFF4F0E8;
            if (c == 'r') return GI[1];
         }
         return giCloth(side ? z + 9 : x, y, torsoLight(x, y, z));
      });
      // The lapels, crossing at the belt
      for (int y = 0; y <= 6; y++) {
         for (int x = -4; x < 4; x++) {
            if (mid(x) != lapel(y)) continue;
            if (torn && Voxels.hash(x * 3, y + 11, -10) > 0.78F) continue;
            v.set(x, y, -3, GI[y <= 1 ? 2 : 1]);
         }
      }
      // The belt, front and back, its knot in front with the ends hanging
      for (int z : new int[]{-3, 2}) v.box(-4, 9, z, 4, 11, z + 1, (x, y, zz, t) -> INK[y == 9 ? 3 : 1]);
      v.box(-1, 9, -4, 1, 11, -3, (x, y, z, t) -> INK[y == 9 ? 3 : 2]);
      for (int y = 11; y <= 13; y++) {
         v.set(-1, y, -3, INK[2]);
         if (y <= 12) v.set(0, y, -3, INK[1]);
      }
   }

   private static void giArm(Voxels v, int ax0, boolean torn) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         if (y == 7 || y == 8) return INK[1];
         // The torn gi's sleeves are ripped off at the shoulder
         if (torn) return y <= 0 && Voxels.hash(x, y + 5, z) > 0.4F ? giCloth(x, y, 0.7F) : 0;
         return y <= 2 ? giCloth(x == ax0 || x == 0 ? z : x, y, armLight(x, y, z)) : 0;
      });
      if (!torn) {
         // Short loose sleeves with a darker hem
         v.box(ax0 - 1, -2, -3, 1, 4, 3, (x, y, z, t) -> {
            if (x != ax0 - 1 && z != -3 && z != 2) return 0;
            if (y < 0 && x != ax0 - 1) return 0;
            return y == 3 ? GI[1] : giCloth(z, y, armLight(x, y, z) + 0.12F);
         });
      }
      // Wristbands
      v.box(ax0 - 1, 7, -3, 1, 9, 3, (x, y, z, t) -> x != ax0 - 1 && z != -3 && z != 2 ? 0 : INK[y == 7 ? 3 : 1]);
   }

   private static void giHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? INK[1] : giCloth(x == -4 || x == 3 ? z + 9 : x, y, 0.5F));
   }

   private static void giLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> y >= 10 ? INK[1] : giCloth(x == -2 || x == 1 ? z + 5 : x, y, legLight(x, y, z)));
      // Baggy pants ballooning out over the ankle wrap
      v.box(-3, 2, -3, 2, 10, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         return y == 9 ? GI[0] : giCloth(x == -3 ? z + 5 : x, y, legLight(x, y, z) + 0.1F);
      });
   }

   // =====================================================================================
   // Shinobi: dark cloth wrapped across the chest over mesh, a red sash, steel guards, taped limbs
   // =====================================================================================

   private static final int[] NINJA = {0xFF121318, 0xFF1A1C24, 0xFF242732, 0xFF303442, 0xFF404658};
   private static final int[] SASH = {0xFF6E0C16, 0xFF9A1420, 0xFFC02430, 0xFFE04450};
   private static final int[] TAPE = {0xFFB4AE9E, 0xFFD2CCBC, 0xFFEAE6DA};
   private static final int[] STEEL = {0xFF4E545E, 0xFF767C88, 0xFFA4AAB6, 0xFFD0D6E0};

   private static void shinobiChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1;
         // Mesh armor showing at the neck
         if (front && ax <= 1 && y <= 1 || y == 0) return (x + y + z & 1) == 0 ? 0xFF4A4C56 : INK[1];
         if (y == 8 || y == 9) return SASH[1];
         if (back && ax == 0 && y >= 2) return NINJA[0];
         return ramp(NINJA, torsoLight(x, y, z));
      });
      // The wrap's edge, running from one shoulder across to the other hip
      for (int y = 1; y <= 7; y++) {
         int x = 4 - y;
         v.set(x, y, -3, NINJA[4]);
         if (x + 1 < 4) v.set(x + 1, y, -3, NINJA[3]);
      }
      // The sash, front and back, knotted at the side with its ends hanging
      for (int z : new int[]{-3, 2}) v.box(-4, 8, z, 4, 10, z + 1, (x, y, zz, t) -> SASH[y == 8 ? 2 : 1]);
      v.box(2, 8, -4, 4, 10, -3, (x, y, z, t) -> SASH[y == 8 ? 3 : 2]);
      for (int y = 10; y <= 13; y++) {
         v.set(3, y, -3, SASH[(y & 1) == 0 ? 2 : 1]);
         if (y <= 12) v.set(2, y, -3, SASH[(y & 1) == 0 ? 1 : 2]);
      }
      // A rolled scroll tied across the small of the back
      v.box(-3, 10, 2, 3, 12, 3, (x, y, z, t) -> x == -3 || x == 2 ? SASH[1] : y == 10 ? 0xFFF0E6CC : 0xFFDCCFAE);
      v.set(-4, 10, 2, 0xFF6A4A2A);
      v.set(3, 11, 2, 0xFF6A4A2A);
   }

   private static void shinobiArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> y <= 4 ? ramp(NINJA, armLight(x, y, z)) : y == 5 ? NINJA[0] : TAPE[(y & 1) == 0 ? 2 : 1]);
      // A steel guard on the shoulder and one on the forearm, each with a lit top edge
      v.box(ax0 - 1, -2, -2, ax0, 2, 2, (x, y, z, t) -> y == -2 ? STEEL[3] : y == 1 ? STEEL[0] : STEEL[2]);
      v.box(ax0 - 1, -3, -1, 0, -2, 1, (x, y, z, t) -> STEEL[3]);
      v.box(ax0 - 1, 6, -2, ax0, 9, 2, (x, y, z, t) -> y == 6 ? STEEL[3] : (z == -1 || z == 0) && y == 7 ? STEEL[0] : STEEL[1]);
   }

   private static void shinobiHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? NINJA[0] : ramp(NINJA, 0.5F + grain(x, y, z)));
   }

   private static void shinobiLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         if (y >= 8) return TAPE[(y & 1) == 0 ? 2 : 1];
         if (x == -2 && y >= 2 && y <= 3) return 0xFF3A2A1E;
         return ramp(NINJA, legLight(x, y, z) + 0.1F);
      });
      // A pouch on the outside of the thigh, a steel guard over the shin
      v.box(-3, 3, -1, -2, 6, 1, (x, y, z, t) -> y == 3 ? 0xFF4A3626 : 0xFF2A2C36);
      v.box(-1, 7, -3, 1, 11, -2, (x, y, z, t) -> y == 7 ? STEEL[3] : y == 10 ? STEEL[0] : STEEL[2]);
   }

   // =====================================================================================
   // Straw Captain: a red coat with gold-edged fronts open over a shirt, a yellow sash, big cuffs, epaulettes
   // =====================================================================================

   private static final int[] COAT = {0xFF4E0C14, 0xFF6C121A, 0xFF8C1C24, 0xFFA82832, 0xFFC43C46};
   private static final int[] LINEN = {0xFFCFCAC0, 0xFFE6E2DA, 0xFFF6F4EE};
   private static final int[] DENIM = {0xFF183C80, 0xFF2250A8, 0xFF2E64C8, 0xFF4880DC};

   /** An anchor on the back (rows y 2 to 7, columns x -3 to 2). */
   private static final String[] ANCHOR_ART = {"..##..", ".####.", "..##..", "..##..", "#.##.#", ".####."};

   private static void captainChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2, back = z == 1;
         // The shirt between the coat's fronts (raised, below)
         if (front && ax <= 1) return y == 0 ? LINEN[0] : x == 0 && (y == 2 || y == 4 || y == 6) ? LINEN[0] : ramp(LINEN, 0.95F - y / 16.0F);
         if (y == 0) return COAT[0];
         if (back && at(ANCHOR_ART, x + 3, y - 2) == '#') return GOLD[2];
         if (back && ax == 0 && y >= 9) return COAT[0];
         return ramp(COAT, torsoLight(x, y, z));
      });
      // The coat's fronts: gold along the edge, three gold buttons each
      for (int y = 0; y <= 11; y++) {
         for (int x = -4; x < 4; x++) {
            int ax = mid(x);
            if (ax < 2) continue;
            v.set(x, y, -3, ax == 2 ? GOLD[y % 3 == 0 ? 3 : 2] : y % 3 == 0 && y > 0 ? GOLD[3] : ramp(COAT, torsoLight(x, y, -2) + 0.15F));
         }
      }
      // A yellow sash over the shirt, knotted, the end hanging
      v.box(-2, 9, -3, 2, 11, -2, (x, y, z, t) -> GOLD[y == 9 ? 3 : 2]);
      v.box(0, 9, -4, 2, 11, -3, (x, y, z, t) -> GOLD[y == 9 ? 3 : 1]);
      for (int y = 11; y <= 13; y++) v.set(1, y, -3, GOLD[(y & 1) == 0 ? 1 : 2]);
      // Coattails to the knee, split up the back, a gold hem
      v.box(-4, 11, 2, 4, 19, 3, (x, y, z, t) -> {
         if ((x == -1 || x == 0) && y >= 15) return 0;
         return y == 18 ? GOLD[2] : y == 11 ? COAT[0] : ramp(COAT, 0.6F - (y - 11) * 0.03F + grain(x, y, z));
      });
   }

   private static void captainArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> y <= 7 ? ramp(COAT, armLight(x, y, z)) : y == 8 ? GOLD[1] : LINEN[2]);
      // Gold epaulettes with a fringe down the outside of the arm
      v.box(ax0 - 1, -3, -2, 1, -2, 2, (x, y, z, t) -> GOLD[x == ax0 - 1 ? 3 : 2]);
      v.box(ax0 - 1, -2, -2, ax0, 0, 2, (x, y, z, t) -> (z & 1) == 0 ? GOLD[y == -2 ? 2 : 1] : y == -2 ? GOLD[1] : 0);
      // Big turned-back cuffs with a gold edge and a button
      v.box(ax0 - 1, 5, -3, 1, 9, 3, (x, y, z, t) -> {
         if (x != ax0 - 1 && z != -3 && z != 2) return 0;
         if (x == ax0 - 1 && y == 7 && z == 0) return GOLD[3];
         return y == 5 ? GOLD[2] : COAT[y == 8 ? 2 : 4];
      });
   }

   private static void captainHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? GOLD[z == -2 && mid(x) == 0 ? 3 : 1] : ramp(DENIM, 0.55F + grain(x, y, z)));
   }

   private static void captainLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> y <= 5 ? ramp(DENIM, legLight(x, y, z) + 0.15F) : 0);
      // The shorts' rolled cuff
      v.box(-3, 5, -3, 2, 7, 3, (x, y, z, t) -> x != -3 && z != -3 && z != 2 ? 0 : y == 5 ? 0xFFB8C8E0 : 0xFFD8E0EC);
   }

   // =====================================================================================
   // Pumpkin King's skeleton: a black suit with every bone standing out of it
   // =====================================================================================

   private static final int[] SUIT = {0xFF0A0A0E, 0xFF121216, 0xFF1A1A20, 0xFF24242C};

   private static void skeletonChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> ramp(SUIT, torsoLight(x, y, z)));
      // Collarbones, the breastbone, three pairs of ribs
      for (int x = -4; x < 4; x++) {
         int ax = mid(x);
         if (ax >= 1) v.set(x, 1, -3, BONE[ax == 3 ? 2 : 3]);
         for (int y = 3; y <= 7; y += 2) if (ax >= 1 && ax <= (y == 7 ? 2 : 3)) v.set(x, y, -3, BONE[ax == 3 ? 2 : 3]);
      }
      for (int y = 1; y <= 8; y++) {
         v.set(-1, y, -3, BONE[(y & 1) == 1 ? 4 : 3]);
         v.set(0, y, -3, BONE[(y & 1) == 1 ? 3 : 2]);
      }
      // The hip bones below them
      for (int x = -3; x < 3; x++) v.set(x, 10, -3, BONE[mid(x) == 2 ? 3 : 2]);
      v.set(-3, 11, -3, BONE[2]);
      v.set(2, 11, -3, BONE[2]);
      // The spine down the back, and the shoulder blades
      for (int y = 0; y <= 11; y++) {
         if ((y & 1) == 1) continue;
         v.set(-1, y, 2, BONE[3]);
         v.set(0, y, 2, BONE[2]);
      }
      int[][] blade = {{-3, 2}, {-2, 2}, {-3, 3}, {-2, 3}, {-3, 4}};
      for (int[] b : blade) {
         v.set(b[0], b[1], 2, BONE[b[1] == 2 ? 3 : 2]);
         v.set(-1 - b[0], b[1], 2, BONE[b[1] == 2 ? 3 : 2]);
      }
   }

   private static void skeletonArm(Voxels v, int ax0) {
      int mid0 = ax0 + 1, mid1 = ax0 == -3 ? ax0 + 2 : ax0 + 1;
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         // The hand's bones
         if (y >= 8) return (z == -2 || z == 1) && (x - ax0 + y & 1) == 0 ? BONE[3] : SUIT[1];
         // The arm's bones drawn on the outside and the back (the front ones are raised, below), a gap at the elbow
         boolean bone = y >= -1 && y <= 7 && y != 4 && (x == ax0 && (z == -1 || z == 0) || z == 1 && x >= mid0 && x <= mid1);
         return bone ? BONE[y == -1 || y == 3 || y == 5 ? 3 : 2] : ramp(SUIT, armLight(x, y, z));
      });
      for (int y = -1; y <= 7; y++) {
         if (y == 4) continue;
         for (int x = mid0; x <= mid1; x++) v.set(x, y, -3, BONE[y == -1 || y == 3 || y == 5 ? 4 : 3]);
      }
   }

   private static void skeletonHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         if (z == -2 && (y == 9 && ax <= 2 || y == 10 && ax == 2)) return BONE[3];
         if (z == -2 && y == 11 && ax == 0) return BONE[1];
         return ramp(SUIT, 0.5F + grain(x, y, z));
      });
   }

   private static void skeletonLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         // Thigh bone, knee cap and shin bone drawn on the outside and the back (the front ones are raised, below)
         boolean bone = y != 4 && y != 6 && (x == -2 && (z == -1 || z == 0) || z == 1 && (x == -1 || x == 0));
         return bone ? BONE[y == 0 || y == 3 || y == 5 || y == 7 ? 3 : 2] : ramp(SUIT, legLight(x, y, z) + 0.1F);
      });
      for (int y = 0; y <= 11; y++) {
         if (y == 4 || y == 6) continue;
         boolean knee = y == 5;
         for (int x = knee ? -2 : -1; x <= (knee ? 1 : 0); x++) v.set(x, y, -3, BONE[knee || y == 0 || y == 3 || y == 7 ? 4 : 3]);
      }
   }

   // =====================================================================================
   // White Sun: an open white vest over the bare chest, a scarf of cloud, a lilac sash, rolled shorts
   // =====================================================================================

   private static final int[] CLOUD = {0xFFCBC6DC, 0xFFE2DFEE, 0xFFF2F1F8, 0xFFFFFFFF};
   private static final int LILAC = 0xFFB8A6E0, LILAC_D = 0xFF8E7AC0, LILAC_L = 0xFFD6CAF2;

   private static void cloudChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         int ax = mid(x);
         boolean front = z == -2;
         if (y == 9 || y == 10) return LILAC_D;
         // Open down the front: the skin shows
         if (front && ax <= 1) return 0;
         return ramp(CLOUD, torsoLight(x, y, z));
      });
      // The vest's edges standing out, trimmed in lilac
      for (int y = 0; y <= 8; y++) {
         v.set(-3, y, -3, y == 8 ? LILAC_D : LILAC);
         v.set(2, y, -3, y == 8 ? LILAC_D : LILAC);
         v.set(-4, y, -3, CLOUD[y <= 2 ? 3 : 2]);
         v.set(3, y, -3, CLOUD[y <= 2 ? 3 : 2]);
      }
      // A lilac sash, front and back, knotted in front with the ends hanging
      for (int z : new int[]{-3, 2}) v.box(-4, 9, z, 4, 11, z + 1, (x, y, zz, t) -> y == 9 ? LILAC_L : LILAC);
      v.box(-1, 9, -4, 1, 11, -3, (x, y, z, t) -> y == 9 ? LILAC_L : LILAC_D);
      for (int y = 11; y <= 13; y++) {
         v.set(-1, y, -3, LILAC);
         if (y <= 12) v.set(0, y, -3, LILAC_D);
      }
      // A scarf of cloud round the neck and over the shoulders, trailing down the back
      Voxels.Color puff = (x, y, z, t) -> y <= -1 ? 0xFFFFFFFF : CLOUD[Voxels.hash(x, y, z) < 0.35F ? 1 : 2];
      float[][] puffs = {{-5.0F, 0.0F, 0.0F, 1.8F}, {5.0F, 0.0F, 0.0F, 1.8F}, {-3.4F, -0.2F, 2.8F, 1.7F}, {3.4F, -0.2F, 2.8F, 1.7F}, {0.0F, 0.0F, 3.4F, 1.9F},
         {-3.6F, 0.2F, -2.8F, 1.5F}, {3.6F, 0.2F, -2.8F, 1.5F}, {-1.2F, 3.0F, 3.6F, 1.5F}, {1.0F, 5.6F, 3.4F, 1.3F}};
      for (float[] p : puffs) v.ellipsoid(p[0], p[1], p[2], p[3], p[3] * 0.85F, p[3], puff);
   }

   private static void cloudArm(Voxels v, int ax0) {
      // Bare arms, a lilac wrap round each wrist
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> y == 7 ? LILAC_L : y == 8 ? LILAC : 0);
   }

   private static void cloudHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? LILAC_D : ramp(CLOUD, 0.6F + grain(x, y, z)));
   }

   private static void cloudLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> y <= 5 ? ramp(CLOUD, legLight(x, y, z) + 0.2F) : 0);
      v.box(-3, 5, -3, 2, 7, 3, (x, y, z, t) -> x != -3 && z != -3 && z != 2 ? 0 : y == 5 ? LILAC_L : 0xFFFFFFFF);
   }

   // =====================================================================================
   // Final Flame: a charred cloak burning from its hems up, white-hot at the very edge
   // =====================================================================================

   private static final int[] ASH = {0xFF141012, 0xFF1E1818, 0xFF2A2020, 0xFF3A2A26};
   /** Flame from its tip down to the hem: dark red, red-orange, orange, gold, pale gold. */
   private static final int[] FIRE = {0xB02A10, 0xE8501A, 0xFF8A1A, 0xFFB838, 0xFFE070};

   /**
    * A cell of the burning cloak, d cells above the hem: flame as high as this column burns (2 to max cells), hottest
    * at the hem, then charred cloth with an ember glowing in it here and there.
    */
   private static int burning(int u, int d, int w, int max, float light) {
      int top = 2 + (int)(Voxels.hash(u * 5 + 1, w, 3) * (max - 1));
      if (d > top) return Voxels.hash(u * 3, d, w * 7) > 0.93F ? glow(FIRE[1]) : ramp(ASH, light);
      return glow(FIRE[4 - Math.min(4, Math.round(d / (float)top * 4.0F))]);
   }

   private static void flameChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         boolean front = z == -2, back = z == 1, side = x == -4 || x == 3;
         if (y == 0) return ASH[0];
         if (front && mid(x) == 0) return ASH[0];
         // The back runs on down into the tails (below): the fire is at their hem
         if (back) return burning(x, 19 - y, 1, 8, torsoLight(x, y, z));
         return burning(side ? z + 10 : x, 11 - y, front ? 0 : 2, 7, torsoLight(x, y, z));
      });
      // A high collar with an ember clasp at the throat
      for (int z : new int[]{-3, 2}) v.box(-4, 0, z, 4, 2, z + 1, (x, y, zz, t) -> zz == -3 && mid(x) == 0 ? y == 1 ? glow(FIRE[3]) : 0 : y == 1 ? ASH[1] : ASH[3]);
      // The cloak's tails, burning at the hem
      v.box(-4, 11, 2, 4, 20, 3, (x, y, z, t) -> {
         if ((x == -1 || x == 0) && y >= 16) return 0;
         return burning(x, 19 - y, 1, 8, 0.4F);
      });
   }

   private static void flameArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         boolean side = x == ax0 || x == 0;
         return y <= 8 ? burning(side ? z + 20 : x + 30, 8 - y, 4, 5, armLight(x, y, z)) : 0;
      });
      // A charred mantle over the shoulder, and wide cuffs alight
      v.box(ax0 - 1, -3, -3, 1, -2, 3, (x, y, z, t) -> x == ax0 - 1 || z == -3 || z == 2 ? ASH[1] : ASH[3]);
      v.box(ax0 - 1, -2, -3, ax0, 1, 3, (x, y, z, t) -> y == 0 ? glow(FIRE[1]) : ASH[2]);
      v.box(ax0 - 1, 5, -3, 1, 10, 3, (x, y, z, t) -> x != ax0 - 1 && z != -3 && z != 2 ? 0 : burning(x == ax0 - 1 ? z + 40 : x + 50, 9 - y, 5, 4, 0.5F));
   }

   // =====================================================================================
   // Reaper: a black shroud hanging in folds, a rope belt, a string of bones, a lantern, a hood over a skull
   // =====================================================================================

   private static final int[] SHROUD = {0xFF08080A, 0xFF0E0E12, 0xFF15151B, 0xFF1D1D26, 0xFF282834};
   private static final int ROPE_D = 0xFF3A2E22, ROPE_L = 0xFF5A4630, SOUL_LIGHT = 0x5AE8FF;

   /** Worn black cloth hanging in folds: every third column a fold's shadow, the one beside it catching a little light. */
   private static int shroud(int u, int y, float light) {
      int m = Math.floorMod(u, 3);
      return ramp(SHROUD, light + (m == 0 ? -0.22F : m == 1 ? 0.12F : 0.0F));
   }

   /** How far a ragged hem hangs at this column (1 to 3 cells). */
   private static int rag(int a, int b) {
      return 1 + (int)(Voxels.hash(a * 5 + 1, 9, b * 3 + 7) * 3.0F);
   }

   private static void reaperChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         boolean side = x == -4 || x == 3;
         if (y == 8) return ROPE_D;
         if (z == -2 && mid(x) == 0) return SHROUD[0];
         return shroud(side ? z + 7 : x, y, torsoLight(x, y, z));
      });
      // The hood's cape over the shoulders, ragged at its edge
      for (int z : new int[]{-3, 2}) {
         v.box(-4, 0, z, 4, 3, z + 1, (x, y, zz, t) -> y == 2 && Voxels.hash(x, zz, 21) > 0.5F ? 0 : zz == -3 && mid(x) == 0 ? 0 : SHROUD[y == 0 ? 4 : 3]);
      }
      // A rope belt, front and back, knotted in front with the end hanging
      for (int z : new int[]{-3, 2}) v.box(-4, 8, z, 4, 9, z + 1, (x, y, zz, t) -> (x & 1) == 0 ? ROPE_L : ROPE_D);
      v.set(-1, 8, -4, ROPE_L);
      v.set(0, 8, -4, ROPE_D);
      for (int y = 9; y <= 12; y++) v.set(0, y, -3, (y & 1) == 0 ? ROPE_L : ROPE_D);
      // A string of little bones across the chest, a soul lantern on the belt
      for (int i = 0; i < 5; i++) v.set(-3 + i, 3 + i, -3, BONE[(i & 1) == 0 ? 3 : 1]);
      v.set(2, 9, -3, 0xFF2A2A30);
      v.box(1, 10, -4, 3, 13, -3, (x, y, z, t) -> y == 10 || y == 12 ? 0xFF2A2A30 : glow(SOUL_LIGHT));
      // The robe's long ragged back
      v.box(-4, 11, 2, 4, 22, 3, (x, y, z, t) -> y > 17 + rag(x, 4) ? 0 : shroud(x, y, 0.5F - (y - 11) * 0.02F));
   }

   private static void reaperArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> shroud(x == ax0 || x == 0 ? z + 4 : x, y, armLight(x, y, z)));
      // A fold over the shoulder, and wide sleeves hanging open round the wrist, ragged at the end
      v.box(ax0 - 1, -3, -2, 0, -2, 2, (x, y, z, t) -> SHROUD[4]);
      v.box(ax0 - 1, -2, -2, ax0, 0, 2, (x, y, z, t) -> SHROUD[3]);
      v.box(ax0 - 1, 3, -3, 1, 13, 3, (x, y, z, t) -> {
         if (x != ax0 - 1 && z != -3 && z != 2) return 0;
         if (y > 8 + rag(x, z)) return 0;
         return shroud(x == ax0 - 1 ? z + 4 : x, y, armLight(x, y, z) + 0.12F);
      });
   }

   private static void reaperHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> y == 8 ? z == -2 && mid(x) == 0 ? ROPE_L : ROPE_D : shroud(x == -4 || x == 3 ? z + 7 : x, y, 0.5F));
   }

   private static void reaperLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> shroud(x == -2 || x == 1 ? z + 5 : x, y, legLight(x, y, z)));
      // The robe flares out below the thigh, ragged at the hem
      v.box(-3, 3, -3, 2, 14, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         if (y > 10 + rag(x, z)) return 0;
         return shroud(x == -3 ? z + 5 : x, y, legLight(x, y, z) + 0.1F);
      });
   }

   /** The bone mask's face (x [-3, 3), y [-6, 0)): dark sockets with soul light in them, a nose hole, teeth. */
   private static int reaperSkull(int x, int y) {
      int ax = mid(x);
      if (y == -5 && ax == 1) return beat(SOUL_LIGHT);
      if ((y == -5 || y == -4) && ax >= 1) return 0xFF0A0606;
      if (y == -3 && ax == 0) return 0xFF1A1412;
      if (y == -1) return (x & 1) == 0 ? BONE[4] : 0xFF2A2420;
      return BONE[y == -6 ? 4 : y >= -2 ? 2 : 3];
   }

   private static void reaperHood(Voxels v) {
      shell(v, -5, -9, -5, 5, 0, 5, (x, y, z, t) -> {
         if (x >= -4 && x < 4 && z >= -4 && z < 4 && y >= -8) return 0;
         if (z == -5 && x >= -3 && x <= 2 && y >= -6) return 0;
         if (z == -5 && (x == -4 || x == 3 || y == -7)) return SHROUD[4];
         boolean fb = z == -5 || z == 4;
         return shroud(fb ? x : z + 4, y, headLight(x, y, z) + 0.05F);
      });
      // In the hood's shadow, the mask
      for (int x = -4; x < 4; x++) {
         for (int y = -8; y < 0; y++) v.set(x, y, -4, x >= -3 && x <= 2 && y >= -6 ? reaperSkull(x, y) : 0xFF060608);
      }
      // The peak of the hood, and the ragged drape down the back of the neck
      v.box(-2, -10, -1, 2, -9, 3, (x, y, z, t) -> SHROUD[3]);
      v.box(-1, -11, 1, 1, -10, 3, (x, y, z, t) -> SHROUD[4]);
      v.box(-4, -6, 5, 4, 1, 6, (x, y, z, t) -> y > -2 + rag(x, 6) ? 0 : shroud(x, y, 0.5F));
   }

   // =====================================================================================
   // Maid: a black dress with puffed sleeves, a white collar and a red ribbon, a frilled apron tied in a big bow at
   // the back, lace cuffs, a bell skirt with a petticoat peeking under the hem, white stockings
   // =====================================================================================

   private static final int[] MAID_BLACK = {0xFF0B0B10, 0xFF121219, 0xFF1A1A23, 0xFF24242F, 0xFF30303D};
   private static final int[] LACE = {0xFFB8BCC8, 0xFFCFD2DC, 0xFFE2E4EC, 0xFFF1F2F7, 0xFFFFFFFF};
   private static final int RIBBON = 0xFFC8203A, RIBBON_D = 0xFF8A1426;

   /** Gathered lace: every other cell tucked back a little darker, so an edge reads as a ruffle. */
   private static int frill(int u, float light) {
      return ramp(LACE, light + ((u & 1) == 0 ? 0.12F : -0.16F));
   }

   private static void maidChest(Voxels v) {
      shell(v, -4, 0, -2, 4, 12, 2, (x, y, z, t) -> {
         boolean front = z == -2, back = z == 1;
         int ax = mid(x);
         float l = torsoLight(x, y, z);
         if (y == 8) return ramp(LACE, l + 0.12F);
         // The apron: a bib on the chest, straps over the shoulders and down the back, the skirt of it below the waist
         if (front && y >= 3 && y <= 7 && ax <= 1) return ramp(LACE, l + 0.16F);
         if (front && y >= 9 && ax <= 2) return ramp(LACE, l + 0.1F - (ax == 2 ? 0.12F : 0.0F));
         if (ax == 2 && (y == 0 || back && y <= 7 || front && y >= 1 && y <= 7)) return ramp(LACE, l + 0.06F);
         return ramp(MAID_BLACK, l + (front && ax == 0 ? -0.08F : 0.0F));
      });
      // A white collar with rounded points
      v.box(-3, 0, -3, 3, 1, -2, (x, y, z, t) -> frill(x, 0.8F));
      for (int x : new int[]{-3, -2, 1, 2}) v.set(x, 1, -3, ramp(LACE, 0.78F));
      v.set(-2, 2, -3, ramp(LACE, 0.62F));
      v.set(1, 2, -3, ramp(LACE, 0.62F));
      // A red ribbon bow under the collar
      v.set(-1, 1, -3, RIBBON_D);
      v.set(0, 1, -3, RIBBON_D);
      v.set(-1, 1, -4, RIBBON_D);
      v.set(0, 1, -4, RIBBON_D);
      v.set(-2, 1, -4, RIBBON);
      v.set(1, 1, -4, RIBBON);
      v.set(-1, 2, -3, RIBBON);
      v.set(0, 2, -3, RIBBON);
      v.set(-1, 3, -3, RIBBON_D);
      v.set(0, 3, -3, RIBBON_D);
      // Ruffles down both edges of the bib, and a raised waistband in front
      for (int y = 3; y <= 7; y++) {
         v.set(-3, y, -3, frill(y, 0.74F));
         v.set(2, y, -3, frill(y, 0.74F));
      }
      v.box(-4, 8, -3, 4, 9, -2, (x, y, z, t) -> ramp(LACE, mid(x) == 3 ? 0.62F : 0.8F));
      // The apron strings tied in a big bow at the back, the ends hanging down
      for (int x = -4; x < 4; x++) {
         int ax = mid(x);
         v.set(x, 8, 2, ax == 0 ? ramp(LACE, 0.95F) : frill(x, 0.78F));
         if (ax >= 1 && ax <= 2) {
            v.set(x, 7, 2, ramp(LACE, ax == 2 ? 0.72F : 0.86F));
            v.set(x, 9, 2, ramp(LACE, ax == 2 ? 0.6F : 0.7F));
         }
      }
      for (int y = 9; y <= 12; y++) {
         if (y <= 11) v.set(-1, y, 2, ramp(LACE, 0.78F - (y - 9) * 0.06F));
         v.set(0, y, 2, ramp(LACE, 0.7F - (y - 9) * 0.06F));
      }
   }

   private static void maidArm(Voxels v, int ax0) {
      shell(v, ax0, -2, -2, 1, 10, 2, (x, y, z, t) -> {
         float l = armLight(x, y, z);
         if (y <= 2) return ramp(MAID_BLACK, l + 0.06F);
         if (y == 3) return frill(x + z, l + 0.14F);
         if (y == 7 || y == 8) return ramp(LACE, l + 0.14F);
         return 0;
      });
      // A puffed shoulder, one cell out with its edges taken off so it looks round, a lace edge along the bottom
      v.box(ax0 - 1, -3, -3, 1, 4, 3, (x, y, z, t) -> {
         boolean side = x == ax0 - 1, fb = z == -3 || z == 2, top = y == -3;
         if ((side ? 1 : 0) + (fb ? 1 : 0) + (top ? 1 : 0) != 1 || top && x == 0) return 0;
         if (y == 3) return frill(side ? z : x, 0.74F);
         return ramp(MAID_BLACK, armLight(x, y, z) + 0.2F - (y == -2 || y == 2 ? 0.1F : 0.0F));
      });
      // A frilled lace cuff round the wrist
      v.box(ax0 - 1, 8, -3, 1, 9, 3, (x, y, z, t) -> x != ax0 - 1 && z != -3 && z != 2 ? 0 : frill(x == ax0 - 1 ? z : x, 0.78F));
   }

   private static void maidHips(Voxels v) {
      shell(v, -4, 8, -2, 4, 12, 2, (x, y, z, t) -> {
         if (y == 8) return ramp(LACE, 0.76F);
         if (z == -2 && mid(x) <= 2) return ramp(LACE, mid(x) == 2 ? 0.5F : 0.66F);
         return ramp(MAID_BLACK, 0.46F);
      });
   }

   private static void maidLeg(Voxels v) {
      shell(v, -2, 0, -2, 2, 12, 2, (x, y, z, t) -> {
         float l = legLight(x, y, z);
         if (y <= 6) return z == -2 && x >= 0 ? ramp(LACE, l + 0.14F) : ramp(MAID_BLACK, l);
         if (y == 7) return 0;
         if (y == 8) return frill(x + z, l + 0.2F);
         return ramp(LACE, l + 0.2F);
      });
      // The skirt bells out from the hip in two steps, the apron over its front
      v.box(-3, 0, -3, 2, 3, 3, (x, y, z, t) -> {
         if (x != -3 && z != -3 && z != 2) return 0;
         if (z == -3 && x >= -1) return ramp(LACE, legLight(x, y, z) + 0.2F);
         return ramp(MAID_BLACK, legLight(x, y, z) + 0.08F);
      });
      v.box(-4, 3, -4, 2, 7, 4, (x, y, z, t) -> {
         boolean outer = x == -4 || z == -4 || z == 3, ledge = y == 3 && (x == -3 || z == -3 || z == 2);
         if (!outer && !ledge) return 0;
         int u = x == -4 ? z : x;
         // A frilled petticoat peeking out under the hem
         if (y == 6) return outer ? frill(u, 0.7F) : 0;
         if (z <= -3 && x >= -2) return y == 5 && outer ? frill(u + 1, 0.86F) : ramp(LACE, 0.74F - (y - 3) * 0.05F - (x == -2 ? 0.12F : 0.0F));
         // Soft pleats round the rest of the skirt
         return ramp(MAID_BLACK, 0.52F - (y - 3) * 0.06F + (Math.floorMod(u, 2) == 0 ? 0.08F : -0.06F));
      });
   }
}
