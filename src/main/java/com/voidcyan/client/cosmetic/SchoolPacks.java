package com.voidcyan.client.cosmetic;

/**
 * High School packs: everyday outfits (a top, pants and shoes, some with a hat or a backpack) put on in one click.
 * Unlike the sets they leave capes, wings and pets alone, except the ones that came with a set.
 */
public final class SchoolPacks {
   /** One outfit; -1 = the pack has nothing there. */
   public record Pack(String name, String sub, int hat, int chest, int legs, int boots, int back) {
   }

   private static final int BEANIE = 5, HEADPHONES = 7, GRAD_CAP = 17, BASEBALL_CAP = 21, HIGH_TOPS = 1, COMBAT_BOOTS = 6, BACKPACK = 4;
   public static final Pack[] PACKS = {
      new Pack("Jock", "Varsity jacket, joggers, cap", BASEBALL_CAP, ArmorParts.VARSITY, ArmorParts.JOGGERS, HIGH_TOPS, BACKPACK),
      new Pack("Skater", "Graphic tee, baggy jeans", BEANIE, ArmorParts.TEE, ArmorParts.BAGGY, LimbParts.SLIP_ONS, -1),
      new Pack("Grunge", "Flannel, black skinny jeans", HEADPHONES, ArmorParts.FLANNEL, ArmorParts.SKINNY, COMBAT_BOOTS, -1),
      new Pack("Prep", "Sweater vest, khakis, loafers", -1, ArmorParts.VEST, ArmorParts.KHAKIS, LimbParts.LOAFERS, BACKPACK),
      new Pack("Uniform", "Blazer, tie, plaid skirt", -1, ArmorParts.BLAZER, ArmorParts.SKIRT, LimbParts.LOAFERS, BACKPACK),
      new Pack("Baller", "Jersey, shorts, high tops", -1, ArmorParts.JERSEY, ArmorParts.SHORTS, HIGH_TOPS, -1),
      new Pack("Graduate", "Blazer, khakis, grad cap", GRAD_CAP, ArmorParts.BLAZER, ArmorParts.KHAKIS, LimbParts.LOAFERS, -1)
   };

   private SchoolPacks() {
   }

   public static boolean worn(Pack p) {
      return Cosmetics.chestEnabled && Cosmetics.chestStyle == p.chest() && Cosmetics.legsEnabled && Cosmetics.legsStyle == p.legs()
         && Cosmetics.bootsEnabled && Cosmetics.bootsStyle == p.boots()
         && (p.hat() < 0 || Cosmetics.hatEnabled && Cosmetics.hatStyle == p.hat())
         && (p.back() < 0 || Cosmetics.backEnabled && Cosmetics.backStyle == p.back());
   }

   /** Puts the whole pack on, or takes it off when it's already on. */
   public static void toggle(Pack p) {
      if (worn(p)) {
         Cosmetics.chestEnabled = Cosmetics.legsEnabled = Cosmetics.bootsEnabled = false;
         if (p.hat() >= 0) Cosmetics.hatEnabled = false;
         if (p.back() >= 0) Cosmetics.backEnabled = false;
         return;
      }
      // Everyday clothes: armor helmets come off, and so do a set's cape, wings, hat and nine tails
      Cosmetics.helmetEnabled = false;
      for (SetParts.Set s : SetParts.SETS) {
         if (Cosmetics.capeEnabled && Cosmetics.capeStyle == s.cape()) Cosmetics.capeEnabled = false;
         if (Cosmetics.wingsEnabled && Cosmetics.wingStyle == s.wings()) Cosmetics.wingsEnabled = false;
         if (s.hat() >= 0 && Cosmetics.hatEnabled && Cosmetics.hatStyle == s.hat()) Cosmetics.hatEnabled = false;
      }
      if (Cosmetics.tailEnabled && Cosmetics.tailStyle == Cosmetics.TAIL_NINE) Cosmetics.tailEnabled = false;
      // Another pack's hat or backpack goes too
      for (Pack o : PACKS) {
         if (o.hat() >= 0 && Cosmetics.hatEnabled && Cosmetics.hatStyle == o.hat()) Cosmetics.hatEnabled = false;
         if (o.back() >= 0 && Cosmetics.backEnabled && Cosmetics.backStyle == o.back()) Cosmetics.backEnabled = false;
      }
      Cosmetics.chestEnabled = Cosmetics.legsEnabled = Cosmetics.bootsEnabled = true;
      Cosmetics.chestStyle = p.chest();
      Cosmetics.legsStyle = p.legs();
      Cosmetics.bootsStyle = p.boots();
      if (p.hat() >= 0) {
         Cosmetics.hatEnabled = true;
         Cosmetics.hatStyle = p.hat();
      }
      if (p.back() >= 0) {
         Cosmetics.backEnabled = true;
         Cosmetics.backStyle = p.back();
      }
   }

   /** The pack on a player, for its wardrobe card. */
   static void emit(Pack p, HatParts.Sink sink) {
      ArmorParts.emitOutfit(-1, p.hat(), p.chest(), p.legs(), p.boots(), sink);
   }
}
