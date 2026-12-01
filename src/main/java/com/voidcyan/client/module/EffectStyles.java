package com.voidcyan.client.module;

import net.minecraft.util.Identifier;

/** Image styles used by the Player Effect sub categories (ground circle, jump rings, hit particles). */
public final class EffectStyles {
   public record Style(String name, Identifier texture, int width, int height) {
   }

   private static Identifier id(String file) {
      return Identifier.of("voidcyan", "textures/misc/" + file + ".png");
   }

   /** Circle textures are white masks; they are tinted with the theme / chosen color. */
   public static final Style[] CIRCLES = {
      new Style("Arcane", id("magic_circle"), 256, 256),
      new Style("Hexagram", id("magic_circle_hex"), 256, 256),
      new Style("Ouroboros", id("magic_circle_ouro"), 256, 256),
      new Style("Leviathan", id("magic_circle_leviathan"), 256, 256),
      new Style("Dragon", id("magic_circle_dragon"), 256, 256),
      new Style("Alchemy", id("magic_circle_alchemy"), 256, 256),
      new Style("Pentacle", id("magic_circle_pentacle"), 512, 512),
      new Style("Celestial", id("magic_circle_celestial"), 512, 512),
      new Style("Compass", id("magic_circle_compass"), 512, 512),
      new Style("Frost", id("magic_circle_frost"), 512, 512),
      new Style("Clockwork", id("magic_circle_clockwork"), 512, 512),
      new Style("Lotus", id("magic_circle_lotus"), 512, 512),
      new Style("Octagram", id("magic_circle_octagram"), 512, 512),
      new Style("Vortex", id("magic_circle_vortex"), 512, 512),
      new Style("Trinity", id("magic_circle_trinity"), 512, 512),
      new Style("Eclipse", id("magic_circle_eclipse"), 512, 512)
   };

   /** How many circles came before the neon rings were added; jump picks keep their old numbers. */
   private static final int OLD_CIRCLES = 6;

   /** Hit particle images keep their own colors and have the glow baked in. */
   public static final Style[] HIT = {
      new Style("Money", id("hit_money"), 238, 125),
      new Style("Heart", id("hit_heart"), 162, 153),
      new Style("Lightning (Purple)", id("hit_bolt_purple"), 192, 152),
      new Style("Lightning (Cyan)", id("hit_bolt_cyan"), 152, 152),
      new Style("Skull", id("hit_skull"), 124, 124),
      new Style("Feather", id("hit_feather"), 158, 115),
      new Style("Shard", id("hit_shard"), 160, 256)
   };

   private EffectStyles() {
   }

   public static Style circle(int index) {
      return CIRCLES[Math.floorMod(index, CIRCLES.length)];
   }

   /**
    * Jump rings: the first circles, the first neon rings (drawn additive so they glow), the newer circles, then the newer
    * neon rings. Each batch goes on the end so saved picks keep pointing at the same ring.
    */
   public static final Style[] JUMPS = buildJumps();

   private static Style[] buildJumps() {
      int neon = JumpTextures.NAMES.length, first = JumpTextures.FIRST_BATCH, k = 0;
      Style[] out = new Style[CIRCLES.length + neon];
      for (int i = 0; i < OLD_CIRCLES; i++) out[k++] = CIRCLES[i];
      for (int i = 0; i < first; i++) out[k++] = neon(i);
      for (int i = OLD_CIRCLES; i < CIRCLES.length; i++) out[k++] = CIRCLES[i];
      for (int i = first; i < neon; i++) out[k++] = neon(i);
      return out;
   }

   private static Style neon(int i) {
      return new Style(JumpTextures.NAMES[i], JumpTextures.id(i), 256, 256);
   }

   public static int jumpCount() {
      return JUMPS.length;
   }

   public static Style jump(int index) {
      if (jumpGlows(index)) JumpTextures.ensure();
      return JUMPS[Math.floorMod(index, JUMPS.length)];
   }

   public static boolean jumpGlows(int index) {
      return JUMPS[Math.floorMod(index, JUMPS.length)].texture().getPath().startsWith("cosmetic/jump_");
   }

   public static Style hit(int index) {
      return HIT[Math.floorMod(index, HIT.length)];
   }
}
