package com.voidcyan.client.cosmetic;

/**
 * Your outfit slot by slot: what you have on in each (-1 = nothing). Used by saved sets, the theme tabs and
 * transformations (to put back what you wore before).
 */
public final class Outfit {
   public static final int HAT = 0, HALO = 1, HELMET = 2, CHEST = 3, LEGS = 4, HANDS = 5, BOOTS = 6, CAPE = 7, WINGS = 8, BACK = 9, PET = 10, AURA = 11,
      HORNS = 12, TAIL = 13, COUNT = 14;
   /** Card labels per slot. */
   public static final String[] LABELS = {"Hat", "Halo", "Helmet", "Top", "Bottoms", "Hands", "Boots", "Cape", "Wings", "Back", "Pet", "Aura", "Horns", "Tail"};

   private Outfit() {
   }

   /** What you have on in a slot, or -1. */
   public static int get(int slot) {
      return switch (slot) {
         case HAT -> Cosmetics.hatEnabled ? Cosmetics.hatStyle : -1;
         case HALO -> Cosmetics.haloEnabled ? Cosmetics.haloStyle : -1;
         case HELMET -> Cosmetics.helmetEnabled ? Cosmetics.helmetStyle : -1;
         case CHEST -> Cosmetics.chestEnabled ? Cosmetics.chestStyle : -1;
         case LEGS -> Cosmetics.legsEnabled ? Cosmetics.legsStyle : -1;
         case HANDS -> Cosmetics.handsEnabled ? Cosmetics.handsStyle : -1;
         case BOOTS -> Cosmetics.bootsEnabled ? Cosmetics.bootsStyle : -1;
         case CAPE -> Cosmetics.capeEnabled ? Cosmetics.capeStyle : -1;
         case WINGS -> Cosmetics.wingsEnabled ? Cosmetics.wingStyle : -1;
         case BACK -> Cosmetics.backEnabled ? Cosmetics.backStyle : -1;
         case PET -> Cosmetics.companionEnabled ? Cosmetics.companionStyle : -1;
         case AURA -> Cosmetics.auraEnabled ? Cosmetics.auraStyle : -1;
         case HORNS -> Cosmetics.hornsEnabled ? Cosmetics.hornStyle : -1;
         case TAIL -> Cosmetics.tailEnabled ? Cosmetics.tailStyle : -1;
         default -> -1;
      };
   }

   /** Puts a style on in a slot (-1 takes the slot off and keeps the last style picked). */
   public static void set(int slot, int style) {
      boolean on = style >= 0;
      switch (slot) {
         case HAT -> {
            Cosmetics.hatEnabled = on;
            if (on) Cosmetics.hatStyle = style;
         }
         case HALO -> {
            Cosmetics.haloEnabled = on;
            if (on) Cosmetics.haloStyle = style;
         }
         case HELMET -> {
            Cosmetics.helmetEnabled = on;
            if (on) Cosmetics.helmetStyle = style;
         }
         case CHEST -> {
            Cosmetics.chestEnabled = on;
            if (on) Cosmetics.chestStyle = style;
         }
         case LEGS -> {
            Cosmetics.legsEnabled = on;
            if (on) Cosmetics.legsStyle = style;
         }
         case HANDS -> {
            Cosmetics.handsEnabled = on;
            if (on) Cosmetics.handsStyle = style;
         }
         case BOOTS -> {
            Cosmetics.bootsEnabled = on;
            if (on) Cosmetics.bootsStyle = style;
         }
         case CAPE -> {
            Cosmetics.capeEnabled = on;
            if (on) Cosmetics.capeStyle = style;
         }
         case WINGS -> {
            Cosmetics.wingsEnabled = on;
            if (on) Cosmetics.wingStyle = style;
         }
         case BACK -> {
            Cosmetics.backEnabled = on;
            if (on) Cosmetics.backStyle = style;
         }
         case PET -> {
            Cosmetics.companionEnabled = on;
            if (on) Cosmetics.companionStyle = style;
         }
         case AURA -> {
            Cosmetics.auraEnabled = on;
            if (on) Cosmetics.auraStyle = style;
         }
         case HORNS -> {
            Cosmetics.hornsEnabled = on;
            if (on) Cosmetics.hornStyle = style;
         }
         case TAIL -> {
            Cosmetics.tailEnabled = on;
            if (on) Cosmetics.tailStyle = style;
         }
         default -> {
         }
      }
   }

   /** How many styles a slot has. */
   public static int limit(int slot) {
      return switch (slot) {
         case HAT -> Cosmetics.HATS.length;
         case HALO -> Cosmetics.HALOS.length;
         case HELMET -> ArmorParts.HELMETS.length;
         case CHEST -> ArmorParts.CHESTS.length;
         case LEGS -> ArmorParts.LEGGINGS.length;
         case HANDS -> LimbParts.HANDS.length;
         case BOOTS -> LimbParts.BOOTS.length;
         case CAPE -> Cosmetics.CAPES.length;
         case WINGS -> Cosmetics.WINGS.length;
         case BACK -> Cosmetics.BACKS.length;
         case PET -> Cosmetics.COMPANIONS.length;
         case AURA -> Cosmetics.AURAS.length;
         case HORNS -> Cosmetics.HORNS.length;
         case TAIL -> Cosmetics.TAILS.length;
         default -> 0;
      };
   }

   /** The name of a style, as on its wardrobe card. */
   public static String name(int slot, int style) {
      if (style < 0 || style >= limit(slot)) return "";
      return switch (slot) {
         case HAT -> Cosmetics.HATS[style];
         case HALO -> Cosmetics.haloName(style);
         case HELMET -> ArmorParts.HELMETS[style];
         case CHEST -> ArmorParts.CHESTS[style];
         case LEGS -> ArmorParts.LEGGINGS[style];
         case HANDS -> LimbParts.HANDS[style];
         case BOOTS -> LimbParts.BOOTS[style];
         case CAPE -> Cosmetics.CAPES[style] + " Cape";
         case WINGS -> Cosmetics.WINGS[style] + " Wings";
         case BACK -> Cosmetics.BACKS[style];
         case PET -> Cosmetics.COMPANIONS[style];
         case AURA -> Cosmetics.AURAS[style] + " Aura";
         case HORNS -> Cosmetics.HORNS[style] + " Horns";
         case TAIL -> Cosmetics.TAILS[style] + " Tail";
         default -> "";
      };
   }

   /** Everything you have on now. */
   public static int[] current() {
      int[] o = new int[COUNT];
      for (int i = 0; i < COUNT; i++) o[i] = get(i);
      return o;
   }

   /** Wears exactly this outfit: every slot, the empty ones too. */
   public static void wear(int[] o) {
      for (int i = 0; i < COUNT; i++) set(i, o[i]);
   }

   /** You have exactly this outfit on. */
   public static boolean worn(int[] o) {
      for (int i = 0; i < COUNT; i++) if (get(i) != o[i]) return false;
      return true;
   }

   /** Takes off the pieces of this outfit (the slots it leaves empty stay as they are). */
   public static void takeOff(int[] o) {
      for (int i = 0; i < COUNT; i++) if (o[i] >= 0 && get(i) == o[i]) set(i, -1);
   }

   public static int pieces(int[] o) {
      int n = 0;
      for (int v : o) if (v >= 0) n++;
      return n;
   }

   /** The slot taken off in a loadout (for drawing an outfit piece by piece). */
   static void clear(Loadout l, int slot) {
      switch (slot) {
         case HAT -> l.hat = -1;
         case HALO -> l.halo = -1;
         case HELMET -> l.helmet = -1;
         case CHEST -> l.chest = -1;
         case LEGS -> l.legs = -1;
         case HANDS -> l.hands = -1;
         case BOOTS -> l.boots = -1;
         case CAPE -> l.cape = -1;
         case WINGS -> l.wings = -1;
         case BACK -> l.back = -1;
         case PET -> l.companion = -1;
         case AURA -> l.aura = -1;
         case HORNS -> l.horns = -1;
         case TAIL -> l.tail = -1;
         default -> {
         }
      }
   }

   /** A built-in set's pieces (its empty slots stay -1). */
   public static int[] of(SetParts.Set s) {
      int[] o = new int[COUNT];
      java.util.Arrays.fill(o, -1);
      o[HELMET] = s.helmet();
      o[HAT] = s.hat();
      o[CHEST] = s.chest();
      o[LEGS] = s.legs();
      o[BOOTS] = s.boots();
      o[CAPE] = s.cape();
      o[WINGS] = s.wings();
      o[PET] = s.companion();
      o[TAIL] = s.tail();
      o[HANDS] = s.hands();
      o[AURA] = s.aura();
      return o;
   }

   public static String encode(int[] o) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < COUNT; i++) {
         if (i > 0) b.append(',');
         b.append(o[i]);
      }
      return b.toString();
   }

   /** Reads encode(); bad or unknown styles become empty slots. Null when there's nothing to read. */
   public static int[] decode(String s) {
      if (s == null || s.isBlank()) return null;
      String[] parts = s.trim().split(",");
      int[] o = new int[COUNT];
      java.util.Arrays.fill(o, -1);
      for (int i = 0; i < COUNT && i < parts.length; i++) {
         try {
            int v = Integer.parseInt(parts[i].trim());
            if (v >= 0 && v < limit(i)) o[i] = v;
         } catch (NumberFormatException ignored) {
         }
      }
      return o;
   }
}
