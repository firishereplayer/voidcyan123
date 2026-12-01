package com.voidcyan.client.cosmetic;

/** What one player wears; -1 = nothing in that slot. Yours comes from Cosmetics, other VoidCyan players' from CosmeticSync. */
public final class Loadout implements Cloneable {
   public int cape = -1, hat = -1, halo = -1, wings = -1, horns = -1, tail = -1, aura = -1, companion = -1, back = -1;
   /** Force Aura style (see ForceAura); only the relay carries it (an extras field), older VoidCyan ignores it. */
   public int force = -1;
   /** Hands and boots (see LimbParts); relay extras too. */
   public int hands = -1, boots = -1;
   /** Helmet, chestplate and leggings (see ArmorParts); relay extras too. */
   public int helmet = -1, chest = -1, legs = -1;
   /** Where the pet sits: 0 = by the legs, 1 = on the shoulder (see Cosmetics.PET_SPOTS); relay only, others default to the legs. */
   public int petSpot = 0;
   /** Flag on color: an animated rainbow theme (each viewer animates it). */
   public static final int RAINBOW = 0x1000000;
   /**
    * The player's cosmetic color (halo, energy wings, companion, Theme cape) as 0xRRGGBB, with RAINBOW for a rainbow
    * theme; and their Cape Maker design. -1 = not sent (only the relay carries them, and older VoidCyan doesn't).
    */
   public int color = -1, capeA = -1, capeB = -1, capePattern = -1;
   public boolean capeLogo = true;
   private boolean self;

   private static Loadout mine;
   private static long mineAt;

   /** Your current loadout (rebuilt at most every 100 ms; it's read many times a frame). */
   /** A copy to change without touching the cached one. */
   public Loadout copy() {
      try {
         return (Loadout)super.clone();
      } catch (CloneNotSupportedException e) {
         throw new AssertionError(e);
      }
   }

   public static Loadout mine() {
      long now = System.currentTimeMillis();
      if (mine == null || now - mineAt > 100L) {
         Loadout l = new Loadout();
         l.cape = Cosmetics.capeEnabled ? Cosmetics.capeStyle : -1;
         l.hat = Cosmetics.hatEnabled ? Cosmetics.hatStyle : -1;
         l.halo = Cosmetics.haloEnabled ? Cosmetics.haloStyle : -1;
         l.wings = Cosmetics.wingsEnabled ? Cosmetics.wingStyle : -1;
         l.horns = Cosmetics.hornsEnabled ? Cosmetics.hornStyle : -1;
         l.tail = Cosmetics.tailEnabled ? Cosmetics.tailStyle : -1;
         l.aura = Cosmetics.auraEnabled ? Cosmetics.auraStyle : -1;
         l.companion = Cosmetics.companionEnabled ? Cosmetics.companionStyle : -1;
         l.back = Cosmetics.backEnabled ? Cosmetics.backStyle : -1;
         l.force = Cosmetics.forceEnabled ? Cosmetics.forceStyle : -1;
         l.hands = Cosmetics.handsEnabled ? Cosmetics.handsStyle : -1;
         l.boots = Cosmetics.bootsEnabled ? Cosmetics.bootsStyle : -1;
         l.helmet = Cosmetics.helmetEnabled ? Cosmetics.helmetStyle : -1;
         l.chest = Cosmetics.chestEnabled ? Cosmetics.chestStyle : -1;
         l.legs = Cosmetics.legsEnabled ? Cosmetics.legsStyle : -1;
         l.petSpot = Cosmetics.petSpot;
         l.color = Cosmetics.syncColor();
         l.capeA = Cosmetics.capeColorA;
         l.capeB = Cosmetics.capeColorB;
         l.capePattern = Cosmetics.capePattern;
         l.capeLogo = Cosmetics.capeLogo;
         l.self = true;
         mine = l;
         mineAt = now;
      }
      return mine;
   }

   /** Color to draw this player's tinted cosmetics in: their own choice, or yours when they didn't send one. */
   public int tint() {
      if (this.self || this.color < 0) return Cosmetics.accent();
      return (this.color & RAINBOW) != 0 ? Cosmetics.rainbow() : this.color & 0xFFFFFF;
   }

   /**
    * The relay fields after the outfit: color;capeA;capeB;pattern (L after it = logo);halo. The halo is repeated
    * because the outfit's 3-bit halo slot can't hold the newer halos (Holo Ring, Pixel Holo).
    */
   public String extras() {
      return Integer.toHexString(this.color) + ";" + Integer.toHexString(this.capeA & 0xFFFFFF) + ";" + Integer.toHexString(this.capeB & 0xFFFFFF) + ";"
         + this.capePattern + (this.capeLogo ? "L" : "") + ";" + this.halo + ";" + this.force + ";" + this.hands + ";" + this.boots + ";" + this.wings + ";" + this.companion + ";" + this.petSpot + ";" + this.cape
         + ";" + this.helmet + ";" + this.chest + ";" + this.legs + ";" + this.tail + ";" + this.aura + ";" + this.hat + ";" + this.back;
   }

   /** Reads extras() from relay fields starting at parts[from]; bad or missing fields stay -1. */
   public void readExtras(String[] parts, int from) {
      try {
         if (parts.length > from) this.color = Integer.parseInt(parts[from], 16) & (RAINBOW | 0xFFFFFF);
         if (parts.length > from + 3) {
            this.capeA = Integer.parseInt(parts[from + 1], 16) & 0xFFFFFF;
            this.capeB = Integer.parseInt(parts[from + 2], 16) & 0xFFFFFF;
            String p = parts[from + 3];
            this.capeLogo = p.endsWith("L");
            int pattern = Integer.parseInt(this.capeLogo ? p.substring(0, p.length() - 1) : p);
            this.capePattern = pattern >= 0 && pattern < Cosmetics.CAPE_PATTERNS.length ? pattern : -1;
         }
         if (parts.length > from + 4) {
            int h = Integer.parseInt(parts[from + 4]);
            if (h >= -1 && h < Cosmetics.HALOS.length) this.halo = h;
         }
         if (parts.length > from + 5) {
            int f = Integer.parseInt(parts[from + 5]);
            if (f >= -1 && f < ForceAura.STYLES.length) this.force = f;
         }
         if (parts.length > from + 7) {
            int h = Integer.parseInt(parts[from + 6]), b = Integer.parseInt(parts[from + 7]);
            if (h >= -1 && h < LimbParts.HANDS.length) this.hands = h;
            if (b >= -1 && b < LimbParts.BOOTS.length) this.boots = b;
         }
         if (parts.length > from + 9) {
            int w = Integer.parseInt(parts[from + 8]), c = Integer.parseInt(parts[from + 9]);
            if (w >= -1 && w < Cosmetics.WINGS.length) this.wings = w;
            if (c >= -1 && c < Cosmetics.COMPANIONS.length) this.companion = c;
         }
         if (parts.length > from + 10) {
            int spot = Integer.parseInt(parts[from + 10]);
            if (spot >= 0 && spot < Cosmetics.PET_SPOTS.length) this.petSpot = spot;
         }
         if (parts.length > from + 11) {
            int cp = Integer.parseInt(parts[from + 11]);
            if (cp >= -1 && cp < Cosmetics.CAPES.length) this.cape = cp;
         }
         if (parts.length > from + 14) {
            int h = Integer.parseInt(parts[from + 12]), c = Integer.parseInt(parts[from + 13]), g = Integer.parseInt(parts[from + 14]);
            if (h >= -1 && h < ArmorParts.HELMETS.length) this.helmet = h;
            if (c >= -1 && c < ArmorParts.CHESTS.length) this.chest = c;
            if (g >= -1 && g < ArmorParts.LEGGINGS.length) this.legs = g;
         }
         if (parts.length > from + 15) {
            int t = Integer.parseInt(parts[from + 15]);
            if (t >= -1 && t < Cosmetics.TAILS.length) this.tail = t;
         }
         // The aura's exact style (the outfit's 3 bits only hold the first seven)
         if (parts.length > from + 16) {
            int au = Integer.parseInt(parts[from + 16]);
            if (au >= -1 && au < Cosmetics.AURAS.length) this.aura = au;
         }
         // The exact hat and back item (the outfit's 5 bits hold the first thirty)
         if (parts.length > from + 18) {
            int h = Integer.parseInt(parts[from + 17]), b = Integer.parseInt(parts[from + 18]);
            if (h >= -1 && h < Cosmetics.HATS.length) this.hat = h;
            if (b >= -1 && b < Cosmetics.BACKS.length) this.back = b;
         }
      } catch (NumberFormatException ignored) {
      }
   }

   public boolean any() {
      return cape >= 0 || hat >= 0 || halo >= 0 || wings >= 0 || horns >= 0 || tail >= 0 || aura >= 0 || companion >= 0 || back >= 0 || force >= 0 || hands >= 0
         || boots >= 0 || helmet >= 0 || chest >= 0 || legs >= 0;
   }

   // ---- 34-bit wire format (see CosmeticSync) ----

   private static final int[] BITS = {5, 5, 3, 4, 3, 2, 3, 3, 5};
   private static final int[] LIMITS = {Cosmetics.CAPES.length, Cosmetics.HATS.length, Cosmetics.HALOS.length, Cosmetics.WINGS.length, Cosmetics.HORNS.length,
      Cosmetics.TAILS.length, Cosmetics.AURAS.length, Cosmetics.COMPANIONS.length, Cosmetics.BACKS.length};

   private int[] slots() {
      return new int[]{cape, hat, halo, wings, horns, tail, aura, companion, back};
   }

   /** Each slot as value + 1 (0 = nothing), packed after a leading 1 bit (33 bits of slots: 34 in all). */
   public long encode() {
      long v = 1L;
      int[] s = this.slots();
      for (int i = 0; i < s.length; i++) {
         // A style newer than this format can hold goes out as that slot's first style (the relay sends the exact one)
         long val = s[i] + 1L;
         if (val > (1L << BITS[i]) - 1) val = 1L;
         v = v << BITS[i] | val;
      }
      return v;
   }

   public static Loadout decode(long v) {
      int[] s = new int[BITS.length];
      for (int i = BITS.length - 1; i >= 0; i--) {
         s[i] = (int)(v & ((1L << BITS[i]) - 1)) - 1;
         v >>>= BITS[i];
         if (s[i] >= LIMITS[i]) s[i] = -1;
      }
      if (v != 1L) return null;
      Loadout l = new Loadout();
      l.cape = s[0];
      l.hat = s[1];
      l.halo = s[2];
      l.wings = s[3];
      l.horns = s[4];
      l.tail = s[5];
      l.aura = s[6];
      l.companion = s[7];
      l.back = s[8];
      return l;
   }

   public static final int PAYLOAD_BITS = 1 + 5 + 5 + 3 + 4 + 3 + 2 + 3 + 3 + 5;
}
