package com.voidcyan.client.cosmetic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;

/**
 * Cosmetic sets: whole outfits put on in one click (always chestplate, leggings, boots, cape and wings; some add a
 * helmet or hat, a pet or a tail). Also the animated set extras: the kitsune's nine tails and the mage's orbiting runes.
 */
public final class SetParts {
   /** One outfit; -1 = the set has nothing in that slot (it's left as it is). */
   public record Set(String name, String sub, int helmet, int hat, int chest, int legs, int boots, int cape, int wings, int companion, int tail, int hands,
                     int aura, int horns, int back) {
      Set(String name, String sub, int helmet, int hat, int chest, int legs, int boots, int cape, int wings, int companion, int tail, int hands, int aura) {
         this(name, sub, helmet, hat, chest, legs, boots, cape, wings, companion, tail, hands, aura, -1, -1);
      }
   }

   private static final int PET = PetParts.FIRST;
   public static final Set[] SETS = {
      new Set("Warden", "Heartbeat, tendrils", ArmorParts.WARDEN, -1, ArmorParts.WARDEN, ArmorParts.WARDEN, LimbParts.WARDEN_FEET,
         36, 19, PET + 22, -1, -1, -1),
      new Set("Kitsune", "Nine fox tails", ArmorParts.KITSUNE, -1, ArmorParts.KITSUNE, ArmorParts.KITSUNE,
         LimbParts.KITSUNE_SANDALS, 37, 20, PET + 11, Cosmetics.TAIL_NINE, -1, -1),
      new Set("Mage", "Orbiting runes", -1, 2, ArmorParts.MAGE, ArmorParts.MAGE, LimbParts.MAGE_SLIPPERS, 38, 21, PET + 18, -1, -1, -1),
      new Set("Dragon", "Baby dragon pet", ArmorParts.DRAGON, -1, ArmorParts.DRAGON, ArmorParts.DRAGON, LimbParts.DRAGON_CLAWS,
         39, 9, PET + 23, -1, -1, -1),
      new Set("Scary Deer", "Antlers, red eyes", ArmorParts.DEER_SKULL, -1, ArmorParts.WENDIGO, ArmorParts.WENDIGO, LimbParts.HOOVES,
         40, 18, -1, -1, -1, -1),
      new Set("Ender Dragon", "Glowing wings, ender tail", ArmorParts.ENDER_HEAD, -1, ArmorParts.ENDER, ArmorParts.ENDER, LimbParts.ENDER_CLAWS, -1,
         Cosmetics.WING_ENDER, -1, -1, LimbParts.ENDER_HANDS, Cosmetics.AURA_ENDER),
      new Set("Wind", "Wind aura, swirling gusts", ArmorParts.WIND_HOOD, -1, ArmorParts.WIND, ArmorParts.WIND, LimbParts.WIND_SANDALS, -1,
         Cosmetics.WING_WIND, -1, -1, -1, Cosmetics.AURA_WIND),
      new Set("Power Fighter", "Spiky hair, power-up aura", -1, Cosmetics.HAT_SPIKY, ArmorParts.GI, ArmorParts.GI, LimbParts.KUNG_FU, -1, -1, PET + 24, -1, -1,
         Cosmetics.AURA_POWER),
      new Set("Shinobi", "Headband, scroll, smoke", -1, Cosmetics.HAT_HEADBAND, ArmorParts.SHINOBI, ArmorParts.SHINOBI, LimbParts.TABI, -1, -1, PET + 25, -1, -1,
         Cosmetics.AURA_SPIRIT),
      new Set("Straw Captain", "Straw hat, captain's coat", -1, Cosmetics.HAT_STRAW, ArmorParts.CAPTAIN, ArmorParts.CAPTAIN, LimbParts.STRAW_SANDALS, -1, -1, -1, -1,
         -1, -1),
      new Set("White Sun", "Cloud scarf, drumbeat", -1, Cosmetics.HAT_WHITE, ArmorParts.CLOUD, ArmorParts.CLOUD, LimbParts.STRAW_SANDALS, -1, -1, -1, -1, -1,
         Cosmetics.AURA_CLOUD),
      new Set("Silver Calm", "Silver hair, torn gi", -1, Cosmetics.HAT_SILVER, ArmorParts.TORN, ArmorParts.GI, LimbParts.KUNG_FU, -1, -1, -1, -1, -1,
         Cosmetics.AURA_SILVER),
      new Set("Final Flame", "Burning cloak, ember storm", -1, Cosmetics.HAT_EMBER, ArmorParts.FLAME, ArmorParts.SHINOBI, LimbParts.TABI, -1, -1, -1, -1, -1,
         Cosmetics.AURA_EMBER),
      new Set("Pumpkin King", "Skeleton, spider, witchfire", 5, -1, ArmorParts.SKELETON, ArmorParts.SKELETON, LimbParts.WITCH_BOOTS, 12, -1, PET + 26, -1, -1,
         Cosmetics.AURA_WITCHFIRE),
      new Set("Reaper", "Skull mask, horns, scythe", ArmorParts.REAPER_HOOD, -1, ArmorParts.REAPER, ArmorParts.REAPER_LOW, LimbParts.REAPER_WRAPS, -1, -1,
         PET + 27, -1, LimbParts.BONE_HANDS, Cosmetics.AURA_HAUNTED, Cosmetics.HORN_REAPER, 3),
      new Set("Maid", "Frilled dress, apron, headband", -1, Cosmetics.HAT_MAID, ArmorParts.MAID, ArmorParts.MAID_LOW, LimbParts.KUNG_FU, -1, -1, -1, -1, -1, -1)
   };
   /** The Anime collection sets, then the Halloween ones (SETS indexes). */
   public static final int[] ANIME_SETS = {7, 8, 9, 10, 11, 12}, SPOOKY_SETS = {13, 14};

   private SetParts() {
   }

   public static boolean worn(Set s) {
      return (s.helmet() < 0 || Cosmetics.helmetEnabled && Cosmetics.helmetStyle == s.helmet())
         && (s.hat() < 0 || Cosmetics.hatEnabled && Cosmetics.hatStyle == s.hat())
         && Cosmetics.chestEnabled && Cosmetics.chestStyle == s.chest() && Cosmetics.legsEnabled && Cosmetics.legsStyle == s.legs()
         && Cosmetics.bootsEnabled && Cosmetics.bootsStyle == s.boots() && (s.cape() < 0 || Cosmetics.capeEnabled && Cosmetics.capeStyle == s.cape())
         && (s.wings() < 0 || Cosmetics.wingsEnabled && Cosmetics.wingStyle == s.wings())
         && (s.hands() < 0 || Cosmetics.handsEnabled && Cosmetics.handsStyle == s.hands())
         && (s.aura() < 0 || Cosmetics.auraEnabled && Cosmetics.auraStyle == s.aura())
         && (s.companion() < 0 || Cosmetics.companionEnabled && Cosmetics.companionStyle == s.companion())
         && (s.tail() < 0 || Cosmetics.tailEnabled && Cosmetics.tailStyle == s.tail())
         && (s.horns() < 0 || Cosmetics.hornsEnabled && Cosmetics.hornStyle == s.horns())
         && (s.back() < 0 || Cosmetics.backEnabled && Cosmetics.backStyle == s.back());
   }

   /** Puts the whole set on, or takes it off when it's already on. */
   public static void toggle(Set s) {
      if (worn(s)) {
         if (s.helmet() >= 0) Cosmetics.helmetEnabled = false;
         if (s.hat() >= 0) Cosmetics.hatEnabled = false;
         Cosmetics.chestEnabled = Cosmetics.legsEnabled = Cosmetics.bootsEnabled = false;
         if (s.cape() >= 0) Cosmetics.capeEnabled = false;
         if (s.wings() >= 0) Cosmetics.wingsEnabled = false;
         if (s.hands() >= 0) Cosmetics.handsEnabled = false;
         if (s.aura() >= 0) Cosmetics.auraEnabled = false;
         if (s.companion() >= 0) Cosmetics.companionEnabled = false;
         if (s.tail() >= 0) Cosmetics.tailEnabled = false;
         if (s.horns() >= 0) Cosmetics.hornsEnabled = false;
         if (s.back() >= 0) Cosmetics.backEnabled = false;
         return;
      }
      // A helmet and a hat would sit inside each other: the set's head piece replaces both
      Cosmetics.helmetEnabled = s.helmet() >= 0;
      if (s.helmet() >= 0) Cosmetics.helmetStyle = s.helmet();
      Cosmetics.hatEnabled = s.hat() >= 0;
      if (s.hat() >= 0) Cosmetics.hatStyle = s.hat();
      Cosmetics.chestEnabled = Cosmetics.legsEnabled = Cosmetics.bootsEnabled = true;
      Cosmetics.chestStyle = s.chest();
      Cosmetics.legsStyle = s.legs();
      Cosmetics.bootsStyle = s.boots();
      // A set without a cape or wings takes off the ones you had on (they'd belong to another outfit)
      Cosmetics.capeEnabled = s.cape() >= 0;
      if (s.cape() >= 0) Cosmetics.capeStyle = s.cape();
      Cosmetics.wingsEnabled = s.wings() >= 0;
      if (s.wings() >= 0) Cosmetics.wingStyle = s.wings();
      if (s.hands() >= 0) {
         Cosmetics.handsEnabled = true;
         Cosmetics.handsStyle = s.hands();
      }
      if (s.aura() >= 0) {
         Cosmetics.auraEnabled = true;
         Cosmetics.auraStyle = s.aura();
      } else {
         for (Set o : SETS) if (o.aura() >= 0 && Cosmetics.auraEnabled && Cosmetics.auraStyle == o.aura()) Cosmetics.auraEnabled = false;
      }
      for (Set o : SETS) if (o.hands() >= 0 && s.hands() != o.hands() && Cosmetics.handsEnabled && Cosmetics.handsStyle == o.hands()) Cosmetics.handsEnabled = false;
      if (s.companion() >= 0) {
         Cosmetics.companionEnabled = true;
         Cosmetics.companionStyle = s.companion();
      }
      if (s.tail() >= 0) {
         Cosmetics.tailEnabled = true;
         Cosmetics.tailStyle = s.tail();
      } else if (Cosmetics.tailEnabled && Cosmetics.tailStyle == Cosmetics.TAIL_NINE) {
         Cosmetics.tailEnabled = false;
      }
      if (s.horns() >= 0) {
         Cosmetics.hornsEnabled = true;
         Cosmetics.hornStyle = s.horns();
      } else if (Cosmetics.hornsEnabled && Cosmetics.hornStyle == Cosmetics.HORN_REAPER) {
         Cosmetics.hornsEnabled = false;
      }
      if (s.back() >= 0) {
         Cosmetics.backEnabled = true;
         Cosmetics.backStyle = s.back();
      }
   }

   /** The set on a player, for its wardrobe card. */
   static void emit(Set s, HatParts.Sink sink) {
      ArmorParts.emitOutfit(s.helmet(), s.hat(), s.chest(), s.legs(), s.boots(), sink);
      if (s.hands() >= 0) LimbParts.emitHandsOnOutfit(s.hands(), sink);
      if (s.tail() == Cosmetics.TAIL_NINE) emitNineTails(sink);
      if (s.horns() >= 0) ArmorParts.emit(DemonParts.hornModel(s.horns()), new MatrixStack(), false, sink);
   }

   // ---------------- nine tails ----------------

   private static List<float[]> tailMesh;

   /** One fluffy fox tail from its base (origin) up (-y) and back (+z): orange, thickest in the middle, a white tip. */
   private static List<float[]> tail() {
      if (tailMesh == null) {
         Voxels v = new Voxels();
         int n = 14;
         float[][] pts = new float[n + 1][];
         for (int k = 0; k <= n; k++) {
            float t = k / (float)n;
            pts[k] = new float[]{0.0F, -16.0F * t, 6.0F * t - 4.0F * t * t, 0.9F + 1.9F * (float)Math.sin(Math.PI * Math.min(1.0F, t * 1.1F))};
         }
         // Russet at the root to golden orange, tufts of darker fur in it, then a cream tip with a ragged edge
         v.tube(pts, (x, y, z, t) -> {
            if (t > 0.8F + (Voxels.hash(x, y, z) - 0.5F) * 0.1F) return t > 0.93F ? 0xFFFFFFFF : 0xFFFFF2E0;
            int base = CosmeticTextures.mix(0xB4421A, 0xF59A3A, t / 0.8F);
            return 0xFF000000 | (Voxels.hash(x * 3, y, z * 5) < 0.22F ? CosmeticTextures.shade(base, 0.86F) : base);
         });
         tailMesh = new ArrayList<>();
         v.mesh(tailMesh, null);
      }
      return tailMesh;
   }

   /** Where tail i sits: fanned out from the lower back, every other one tilted further back, swaying on its own. */
   private static void tailPose(MatrixStack m, int i, float time, float swing, boolean capeOn) {
      m.translate(0.0F, 11.0F / 16.0F, (3.0F + (capeOn ? 1.5F : 0.0F)) / 16.0F);
      float sway = (float)Math.sin(time * 1.7F + i * 0.9F) * 0.1F + swing * 0.5F;
      m.multiply(new Quaternionf().rotationZ((i - 4) * 0.33F + sway));
      m.multiply(new Quaternionf().rotationX(-0.05F - 0.3F * (i % 2) + (float)Math.sin(time * 1.3F + i) * 0.05F));
   }

   /** With the body part's transform applied. */
   static void drawNineTails(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, float swing, boolean capeOn) {
      List<float[]> q = tail();
      for (int i = 0; i < 9; i++) {
         m.push();
         tailPose(m, i, time, swing, capeOn);
         queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, false));
         m.pop();
      }
   }

   static void emitNineTails(HatParts.Sink s) {
      for (int i = 0; i < 9; i++) {
         MatrixStack m = new MatrixStack();
         tailPose(m, i, 0.0F, 0.0F, false);
         ArmorParts.emit(tail(), m, false, s);
      }
   }

   // ---------------- mage runes ----------------

   private static final String[][] RUNES = {
      {"..#..", ".###.", "#.#.#", "..#..", ".#.#."},
      {".###.", "#...#", "#.#.#", "#...#", ".###."},
      {"#.#.#", ".###.", "..#..", "..#..", ".###."}
   };
   @SuppressWarnings("unchecked")
   private static final List<float[]>[] RUNE_MESH = new List[RUNES.length];

   private static List<float[]> rune(int k) {
      if (RUNE_MESH[k] == null) {
         Voxels v = new Voxels();
         for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 5; x++) if (RUNES[k][y].charAt(x) == '#') v.set(x - 2, y - 2, 0, y == 2 && x == 2 ? 0xFEF4E8FF : 0xFEB070FF);
         }
         RUNE_MESH[k] = new ArrayList<>();
         v.mesh(RUNE_MESH[k], null);
      }
      return RUNE_MESH[k];
   }

   /** Three glowing runes circling the waist, bobbing, facing out (model space: no part transform). */
   static void drawRunes(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, int seed) {
      for (int k = 0; k < RUNES.length; k++) {
         double a = time * 1.2 + k * Math.PI * 2.0 / RUNES.length + seed;
         List<float[]> q = rune(k);
         m.push();
         m.translate((float)Math.cos(a) * 13.0F / 16.0F, (10.0F + (float)Math.sin(time * 2.0F + k * 2.1F) * 1.5F) / 16.0F, (float)Math.sin(a) * 13.0F / 16.0F);
         m.multiply(new Quaternionf().rotationY((float)(-a - Math.PI / 2.0)));
         m.scale(0.7F, 0.7F, 0.7F);
         queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, false));
         m.pop();
      }
   }

   // ---------------- set effects ----------------

   private static List<float[]> cubeMesh;

   /** One pixel cube (white: tinted when drawn). */
   private static List<float[]> cube() {
      if (cubeMesh == null) {
         Voxels v = new Voxels();
         v.set(0, 0, 0, 0xFFFFFFFF);
         cubeMesh = new ArrayList<>();
         v.mesh(cubeMesh, null);
      }
      return cubeMesh;
   }

   private static float h(int k, int salt) {
      return Voxels.hash(k * 7 + salt, salt * 3 + 1, k - salt * 5);
   }

   private static float frac(float v) {
      return v - (float)Math.floor(v);
   }

   /** A cube centered on (x, y, z) px, size px across and sy px tall, turned by spin, tinted; glow = lit up in the dark. */
   private static void cube(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float x, float y, float z, float size, float sy,
                            float spin, int rgb, boolean glow) {
      if (size < 0.05F) return;
      m.push();
      m.translate(x / 16.0F, y / 16.0F, z / 16.0F);
      if (spin != 0.0F) m.multiply(new Quaternionf().rotationYXZ(spin, spin * 0.7F, 0.0F));
      m.scale(size, sy, size);
      m.translate(-0.5F / 16.0F, -0.5F / 16.0F, -0.5F / 16.0F);
      List<float[]> q = cube();
      queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, rgb, glow));
      m.pop();
   }

   private static void cube(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float x, float y, float z, float size, int rgb, boolean glow) {
      cube(m, queue, layer, light, x, y, z, size, size, 0.0F, rgb, glow);
   }

   /**
    * The animated extras of a set, keyed on its chestplate (model space: y 0 at the neck, feet at 24, -z in front). body is
    * for the dragon tail, which follows the body like the other tails.
    */
   static void drawSetFx(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, int chest, int seed,
                         net.minecraft.client.model.ModelPart body, boolean upright, float swing) {
      switch (chest) {
         case ArmorParts.WARDEN -> warden(m, queue, layer, light, time);
         case ArmorParts.KITSUNE -> foxfire(m, queue, layer, light, time + Math.floorMod(seed, 7));
         case ArmorParts.MAGE -> magicCircle(m, queue, layer, light, time, upright);
         case ArmorParts.DRAGON -> {
            embers(m, queue, layer, light, time);
            if (upright) {
               m.push();
               body.applyTransform(m);
               dragonTail(m, queue, layer, light, time, swing);
               m.pop();
            }
         }
         case ArmorParts.WENDIGO -> deerMist(m, queue, layer, light, time, upright);
         case ArmorParts.ENDER -> {
            if (upright) {
               m.push();
               body.applyTransform(m);
               enderTail(m, queue, layer, light, time, swing);
               m.pop();
            }
         }
         default -> {
         }
      }
   }

   /** Souls drifting up off the back, and every few seconds a sonic ring bursting out of the chest. */
   private static void warden(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time) {
      for (int k = 0; k < 10; k++) {
         float ph = frac(time * 0.35F + h(k, 1));
         float x = (h(k, 2) - 0.5F) * 14.0F + MathHelper.sin(time * 2.0F + k) * 1.5F;
         float s = 2.3F * (1.0F - ph) + 0.4F;
         cube(m, queue, layer, light, x, 8.0F - ph * 24.0F, 2.0F + h(k, 3) * 4.0F, s, s, 0.0F, ph < 0.5F ? 0x50F4FF : 0x2AA8C0, true);
      }
      float p = frac(time / 3.5F);
      if (p < 0.45F) {
         float q = p / 0.45F;
         float r = 2.0F + q * 15.0F;
         for (int k = 0; k < 20; k++) {
            double a = k * Math.PI * 2.0 / 20.0;
            cube(m, queue, layer, light, (float)Math.cos(a) * r, 5.0F + (float)Math.sin(a) * r, -3.0F - q * 12.0F, 1.6F * (1.0F - q) + 0.1F,
               q < 0.5F ? 0x9AFAFF : 0x30C8E0, true);
         }
      }
   }

   /** Three blue kitsune-bi flames circling the head, flickering, with sparks trailing behind. */
   private static void foxfire(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time) {
      for (int k = 0; k < 3; k++) {
         float a = time * 1.5F + k * (float)Math.PI * 2.0F / 3.0F;
         float bob = MathHelper.sin(time * 2.3F + k * 1.7F) * 1.5F;
         float x = MathHelper.cos(a) * 12.0F, z = MathHelper.sin(a) * 12.0F, y = -3.0F + bob;
         float flick = 0.85F + 0.15F * MathHelper.sin(time * 17.0F + k * 3.0F);
         cube(m, queue, layer, light, x, y, z, 3.0F * flick, 0xE8F6FF, true);
         cube(m, queue, layer, light, x + MathHelper.sin(time * 9.0F + k) * 0.4F, y - 1.8F, z, 2.4F * flick, 0x60B0FF, true);
         cube(m, queue, layer, light, x + MathHelper.sin(time * 11.0F + k) * 0.7F, y - 3.4F, z, 1.5F * flick, 0x3070FF, true);
         for (int s = 1; s <= 3; s++) {
            float b = a - s * 0.22F;
            cube(m, queue, layer, light, MathHelper.cos(b) * 12.0F, y + s * 0.4F, MathHelper.sin(b) * 12.0F, 1.0F - s * 0.25F, 0x80C8FF, true);
         }
      }
   }

   /** A glowing circle turning under the feet, with sparkles winking on and off around the body. */
   private static void magicCircle(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, boolean upright) {
      float pulse = 0.75F + 0.25F * MathHelper.sin(time * 2.5F);
      int outer = (int)(0xB0 * pulse) << 16 | (int)(0x70 * pulse) << 8 | (int)(0xFF * pulse), inner = 0xE8D0FF;
      if (upright) {
         for (int k = 0; k < 28; k++) {
            double a = k * Math.PI * 2.0 / 28.0 + time * 0.6;
            cube(m, queue, layer, light, (float)Math.cos(a) * 11.0F, 23.7F, (float)Math.sin(a) * 11.0F, 1.2F, 0.25F, 0.0F, outer, true);
         }
         for (int k = 0; k < 14; k++) {
            double a = k * Math.PI * 2.0 / 14.0 - time * 0.9;
            cube(m, queue, layer, light, (float)Math.cos(a) * 7.0F, 23.7F, (float)Math.sin(a) * 7.0F, 1.0F, 0.25F, 0.0F, inner, true);
         }
         // Six spokes between the rings
         for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3.0 + time * 0.6;
            for (int s = 0; s < 4; s++) {
               float r = 3.0F + s * 2.0F;
               cube(m, queue, layer, light, (float)Math.cos(a) * r, 23.7F, (float)Math.sin(a) * r, 0.8F, 0.25F, 0.0F, outer, true);
            }
         }
      }
      for (int k = 0; k < 7; k++) {
         float t = time * 0.7F + h(k, 4);
         float ph = frac(t);
         int c = k + (int)Math.floor(t) * 13;
         float x = (h(c, 5) - 0.5F) * 20.0F, y = h(c, 6) * 22.0F - 4.0F, z = (h(c, 7) - 0.5F) * 14.0F;
         float s = 1.3F * MathHelper.sin(ph * (float)Math.PI);
         cube(m, queue, layer, light, x, y, z, s, s, time * 3.0F, 0xF0E0FF, true);
      }
   }

   /** Sparks and embers rising off the shoulders. */
   private static void embers(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time) {
      for (int k = 0; k < 10; k++) {
         float ph = frac(time * 0.55F + h(k, 8));
         float x = (h(k, 9) - 0.5F) * 12.0F + MathHelper.sin(time * 3.0F + k * 2.0F) * 1.2F;
         int col = ph < 0.3F ? 0xFFE070 : ph < 0.65F ? 0xFF8A20 : 0xC03010;
         float s = 1.8F * (1.0F - ph) + 0.3F;
         cube(m, queue, layer, light, x, 1.0F - ph * 16.0F, (h(k, 10) - 0.3F) * 6.0F, s, s, time * 4.0F + k, col, true);
      }
   }

   /** A chunky scaled tail from the lower back, swaying, with bone spikes along the top (body part space). */
   private static void dragonTail(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, float swing) {
      int n = 11;
      for (int k = 0; k < n; k++) {
         float t = k / (float)(n - 1);
         float x = (MathHelper.sin(time * 1.8F - t * 3.0F) * 6.0F + swing * 20.0F) * t;
         float y = 11.0F + t * 12.0F - t * t * 1.5F, z = 2.5F + t * 9.0F;
         float size = 3.4F * (1.0F - t) + 1.0F;
         cube(m, queue, layer, light, x, y, z, size, k % 2 == 0 ? 0x2E8B3A : 0x3A9E46, false);
         if (k % 2 == 1 && k < n - 1) cube(m, queue, layer, light, x, y - size * 0.6F, z, size * 0.45F, 0xE8E0C8, false);
      }
      // The spade at the tip
      float x = MathHelper.sin(time * 1.8F - 3.0F) * 6.0F + swing * 20.0F;
      cube(m, queue, layer, light, x, 21.5F, 12.0F, 2.4F, 1.0F, 0.0F, 0xD8D0B8, false);
   }

   /** A long tail of dark ender plates curling up at the end, spikes of ender light along it (body part space). */
   private static void enderTail(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, float swing) {
      int n = 14;
      for (int k = 0; k < n; k++) {
         float t = k / (float)(n - 1);
         float x = (MathHelper.sin(time * 1.6F - t * 3.5F) * 5.0F + swing * 18.0F) * t;
         float y = 11.0F + t * 13.0F - t * t * 7.0F, z = 2.5F + t * 10.0F;
         float size = 2.8F * (1.0F - t) + 0.8F;
         cube(m, queue, layer, light, x, y, z, size, k % 2 == 0 ? 0x1A1026 : 0x24163A, false);
         if (k % 2 == 1) cube(m, queue, layer, light, x, y - size * 0.6F, z, size * 0.4F, 0xFF60E8, true);
      }
      float x = MathHelper.sin(time * 1.6F - 3.5F) * 5.0F + swing * 18.0F;
      cube(m, queue, layer, light, x, 17.0F, 12.8F, 1.6F, 1.6F, time * 2.0F, 0xFFC8FF, true);
   }

   /**
    * A transformation's lights (model space, feet at 24, turning with you): motes spiralling in and up, a ring of light
    * sweeping up the body as the set builds, then a shockwave along the ground and sparks flying out of the chest.
    */
   static void drawTransformFx(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, float time, Transform.Theme t, float p) {
      int lit = GlowShapes.FULL_BRIGHT;
      float in = MathHelper.clamp(p / 0.1F, 0.0F, 1.0F), out = MathHelper.clamp((p - Transform.FINAL) / 0.05F, 0.0F, 1.0F);
      float env = in * (1.0F - out);
      // Transforming back the motes spiral out and the ring of light runs down from the head
      boolean back = Transform.reversing();
      if (env > 0.01F) {
         for (int k = 0; k < 18; k++) {
            float f = frac(time * 0.7F + h(k, 31));
            float r = 20.0F * (back ? f : 1.0F - f) + 3.0F;
            float a = h(k, 32) * MathHelper.TAU + time * 3.0F + f * 4.0F;
            float y = 24.0F - f * 18.0F - h(k, 33) * 8.0F;
            float s = (0.9F * (1.0F - f) + 0.3F) * env;
            cube(m, queue, layer, lit, MathHelper.cos(a) * r, y, MathHelper.sin(a) * r, s, s, time * 2.0F + k, k % 2 == 0 ? t.c1() : t.c2(), true);
         }
      }
      float level = back ? 1.0F - (p - 0.34F) / 0.5F : (p - 0.26F) / (Transform.HEAD + 0.04F - 0.26F);
      if (level > 0.0F && level < 1.0F) {
         float y = 25.0F - level * 34.0F, fade = MathHelper.sin(level * MathHelper.PI);
         for (int k = 0; k < 20; k++) {
            float a = k / 20.0F * MathHelper.TAU + time * 5.0F;
            cube(m, queue, layer, lit, MathHelper.cos(a) * 8.5F, y, MathHelper.sin(a) * 8.5F, 0.8F * fade + 0.2F, t.c1(), true);
            if (k % 2 == 0) cube(m, queue, layer, lit, MathHelper.cos(a + 0.15F) * 8.5F, y + 1.5F, MathHelper.sin(a + 0.15F) * 8.5F, 0.45F * fade, t.c3(), true);
         }
      }
      float k0 = (p - Transform.FINAL) / (1.0F - Transform.FINAL);
      if (k0 > 0.0F) {
         float ground = 24.0F + Transform.lift(p) * 16.0F;
         float r = 4.0F + k0 * 42.0F, s = 1.5F * (1.0F - k0) + 0.15F;
         for (int k = 0; k < 36; k++) {
            float a = k / 36.0F * MathHelper.TAU;
            cube(m, queue, layer, lit, MathHelper.cos(a) * r, ground - 0.5F, MathHelper.sin(a) * r, s, s * 0.6F, 0.0F, k % 2 == 0 ? t.c1() : t.c3(), true);
         }
         for (int k = 0; k < 26; k++) {
            float a = h(k, 41) * MathHelper.TAU, el = (h(k, 42) - 0.4F) * 1.6F, d = k0 * (18.0F + h(k, 43) * 16.0F);
            float sz = 1.6F * (1.0F - k0);
            cube(m, queue, layer, lit, MathHelper.cos(a) * MathHelper.cos(el) * d, 6.0F - MathHelper.sin(el) * d, MathHelper.sin(a) * MathHelper.cos(el) * d, sz, sz,
               time * 4.0F + k, k % 3 == 0 ? t.c3() : t.c2(), true);
         }
      }
   }

   /** A streak of light px long, th thick, turned yaw around y. */
   private static void streak(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float x, float y, float z, float len, float th,
                              float yaw, int rgb) {
      if (len < 0.05F) return;
      m.push();
      m.translate(x / 16.0F, y / 16.0F, z / 16.0F);
      m.multiply(new Quaternionf().rotationY(yaw));
      m.scale(len, th, th);
      m.translate(-0.5F / 16.0F, -0.5F / 16.0F, -0.5F / 16.0F);
      List<float[]> q = cube();
      queue.submitCustom(m, layer, (e, vc) -> Voxels.draw(q, vc, e, light, rgb, true));
      m.pop();
   }

   /**
    * The Wind and Ender auras around the player (model space, feet at 24): gusts spiralling up round you, or motes of
    * ender light drifting up and turning.
    */
   static void drawAuraFx(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, int aura, boolean upright) {
      if (aura == Cosmetics.AURA_CLOUD) {
         // Cloud Swirl: puffy clouds circling you, bobbing up and down
         for (int k = 0; k < 9; k++) {
            float a = k * MathHelper.TAU / 9.0F + time * 0.7F;
            float r = 10.5F + 1.5F * MathHelper.sin(time * 0.9F + k);
            float y = upright ? 14.0F + 7.0F * MathHelper.sin(time * 0.8F + k * 1.7F) : 12.0F;
            float size = 2.4F + 0.8F * MathHelper.sin(time * 1.3F + k * 2.1F);
            int col = k % 3 == 0 ? 0xE8E0FF : 0xFFFFFF;
            cube(m, queue, layer, light, MathHelper.cos(a) * r, y, MathHelper.sin(a) * r, size, size * 0.7F, 0.0F, col, true);
            cube(m, queue, layer, light, MathHelper.cos(a) * r + 1.2F, y - 0.6F, MathHelper.sin(a) * r + 0.8F, size * 0.7F, size * 0.6F, 0.0F, 0xFFFFFF, true);
         }
         return;
      }
      int[] cols = switch (aura) {
         case Cosmetics.AURA_POWER -> new int[]{0xFFD028, 0xFFF0A0, 0xFFFFFF};
         case Cosmetics.AURA_SPIRIT -> new int[]{0x3A9AFF, 0xA8D8FF, 0xFFFFFF};
         case Cosmetics.AURA_SILVER -> new int[]{0xC8D8FF, 0x8AA0FF, 0xFFFFFF};
         case Cosmetics.AURA_EMBER -> new int[]{0xFF6A1A, 0xFFB43A, 0xFF3A20};
         case Cosmetics.AURA_WITCHFIRE -> new int[]{0x4AD83A, 0xB8FF8A, 0x2A9A2A};
         default -> null;
      };
      if (cols != null) {
         // Wisps of energy licking up round you, drawn in toward a point over your head (Silver Flow slow and thin): each
         // one a short chain of cubes that narrows to its tip and sways, swelling as it rises and thinning out at the top
         boolean calm = aura == Cosmetics.AURA_SILVER;
         for (int k = 0; k < 16; k++) {
            float ph = frac(time * (calm ? 0.45F : 1.0F) + h(k, 31));
            float a = h(k, 32) * MathHelper.TAU + time * 0.4F;
            float r = (8.5F + h(k, 33) * 2.5F) * (1.0F - 0.45F * ph * ph);
            float y = upright ? 25.0F - ph * 36.0F : 12.0F - (ph - 0.5F) * 22.0F;
            float swell = MathHelper.sin(ph * MathHelper.PI);
            float w = (calm ? 0.8F : 1.6F) * swell + 0.25F, step = 1.4F * swell + 0.5F;
            float cx = MathHelper.cos(a), cz = MathHelper.sin(a);
            for (int j = 0; j < 3; j++) {
               float sway = MathHelper.sin(time * 7.0F + k * 1.7F + j * 1.1F) * 0.45F * j;
               float size = w * (1.0F - 0.3F * j);
               int col = j == 2 ? cols[1] : k % 3 == 0 ? cols[2] : cols[0];
               cube(m, queue, layer, light, cx * r - cz * sway, y - j * step, cz * r + cx * sway, size, size * 1.6F, 0.0F, col, true);
            }
         }
         return;
      }
      if (aura == Cosmetics.AURA_WIND) {
         // Curved gusts spiralling up round you: each one a short arc that grows and fades as it rises
         for (int arm = 0; arm < 3; arm++) {
            for (int k = 0; k < 4; k++) {
               float ph = frac(time * 0.32F + k / 4.0F + arm * 0.11F);
               float a0 = time * 2.4F + arm * MathHelper.TAU / 3.0F + ph * 5.0F;
               float r = 9.0F + 2.5F * MathHelper.sin(ph * 6.0F + arm);
               float y = upright ? 25.0F - ph * 36.0F : 12.0F - (ph - 0.5F) * 20.0F;
               float fade = MathHelper.sin(ph * MathHelper.PI);
               int col = (k + arm) % 3 == 0 ? 0xA8F0F0 : 0xF4FFFF;
               for (int j = 0; j < 5; j++) {
                  float a = a0 + j * 0.16F;
                  float th = 0.5F * fade * MathHelper.sin((j + 0.5F) / 5.0F * MathHelper.PI);
                  streak(m, queue, layer, light, MathHelper.cos(a) * r, y - j * 0.35F, MathHelper.sin(a) * r, r * 0.17F, th, -a + MathHelper.PI / 2.0F, col);
               }
            }
         }
         // A ring of air at the feet
         for (int k = 0; k < 10; k++) {
            float a = -time * 3.0F + k * MathHelper.TAU / 10.0F;
            streak(m, queue, layer, light, MathHelper.cos(a) * 7.0F, 23.6F, MathHelper.sin(a) * 7.0F, 3.0F, 0.3F, -a + MathHelper.PI / 2.0F, 0xDCF8F8);
         }
      } else {
         for (int k = 0; k < 8; k++) {
            float ph = frac(time * 0.2F + h(k, 21));
            double a = h(k, 22) * Math.PI * 2.0 + time * 0.4;
            float r = 10.0F + h(k, 23) * 6.0F;
            float s = 0.7F * MathHelper.sin(ph * MathHelper.PI) + 0.1F;
            int col = k % 3 == 0 ? 0xFFC8FF : k % 3 == 1 ? 0xFF60E8 : 0xB040E0;
            cube(m, queue, layer, light, (float)Math.cos(a) * r, 22.0F - ph * 34.0F, (float)Math.sin(a) * r, s, s, time * 1.5F + k, col, true);
         }
      }
   }

   /** Dark mist creeping out around the hooves, dead leaves spiralling down, and red eyes now and then in the dark behind. */
   private static void deerMist(MatrixStack m, OrderedRenderCommandQueue queue, RenderLayer layer, int light, float time, boolean upright) {
      if (upright) {
         for (int k = 0; k < 14; k++) {
            float ph = frac(time * 0.22F + h(k, 11));
            double a = h(k, 12) * Math.PI * 2.0 + time * 0.15;
            float r = 3.0F + ph * 11.0F, size = 3.2F * MathHelper.sin(ph * (float)Math.PI);
            cube(m, queue, layer, light, (float)Math.cos(a) * r, 23.5F - ph * 3.0F, (float)Math.sin(a) * r, size, size * 0.6F, 0.0F,
               k % 3 == 0 ? 0x1A1614 : 0x2E2824, false);
         }
      }
      for (int k = 0; k < 6; k++) {
         float ph = frac(time * 0.18F + h(k, 13));
         double a = h(k, 14) * Math.PI * 2.0 + time * 1.2;
         float r = 8.0F + h(k, 15) * 4.0F;
         cube(m, queue, layer, light, (float)Math.cos(a) * r, -14.0F + ph * 38.0F, (float)Math.sin(a) * r, 1.3F, 0.35F, time * 2.0F + k,
            k % 2 == 0 ? 0x7A3A18 : 0x9A6A28, false);
      }
      float p = frac(time / 6.0F);
      if (p > 0.7F && p < 0.92F) {
         float x = MathHelper.sin(time * 0.3F) * 8.0F;
         cube(m, queue, layer, light, x - 1.5F, 8.0F, 10.0F, 0.9F, 0xFF2010, true);
         cube(m, queue, layer, light, x + 1.5F, 8.0F, 10.0F, 0.9F, 0xFF2010, true);
      }
   }
}
