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
      new Style("Alchemy", id("magic_circle_alchemy"), 256, 256)
   };

   /** Hit particle images keep their own colors and have the glow baked in. */
   public static final Style[] HIT = {
      new Style("Money", id("hit_money"), 238, 125),
      new Style("Heart", id("hit_heart"), 162, 153),
      new Style("Lightning (Purple)", id("hit_bolt_purple"), 192, 152),
      new Style("Lightning (Cyan)", id("hit_bolt_cyan"), 152, 152),
      new Style("Skull", id("hit_skull"), 124, 124),
      new Style("Feather", id("hit_feather"), 158, 115)
   };

   private EffectStyles() {
   }

   public static Style circle(int index) {
      return CIRCLES[Math.floorMod(index, CIRCLES.length)];
   }

   public static Style hit(int index) {
      return HIT[Math.floorMod(index, HIT.length)];
   }
}
