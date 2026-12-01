package com.voidcyan.client.cosmetic;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;

/** Wardrobe state: what you're wearing. Everything is client-side and only shown on your own player. */
public final class Cosmetics {
   public static final String[] CAPES = {"VoidCyan", "Galaxy", "Sunset", "Ocean", "Sakura", "Inferno", "Matrix", "Aurora", "Theme", "Cape Maker", "Hellfire", "Abyss", "Blood Moon", "Demon Eye", "Heaven", "Seraph",
      "Sunset Peaks", "Wave", "Starry Night", "Lava Lamp", "Ender Eye", "Creeper", "Racing Flag", "Rainbow", "Synthwave", "Camo", "Snowfall", "Thunderstorm", "Royal",
      "Toxic", "Hearts", "Honeycomb", "Coral Reef", "Autumn", "Dragon Scales", "Diamond Ore",
      "Sculk", "Kitsune", "Arcane", "Dragon", "Wendigo",
      // The World collection (see WorldCapes): flags, then faith and art
      "USA", "Mexico", "Canada", "United Kingdom", "Brazil", "Japan", "India", "Philippines", "Germany", "France", "Italy", "South Korea", "UAE", "Morocco",
      "Lebanon", "Egypt", "Star of David", "Menorah", "Cross", "Crescent & Star", "Arabesque", "Dharma Wheel", "Yin Yang", "Lotus"};
   public static final int CAPE_CUSTOM = 9, CAPE_THEME = 8;
   /** Wardrobe order: the demon capes sit before Theme and Cape Maker. */
   public static final int[] CAPE_ORDER = {0, 1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35,
      36, 37, 38, 39, 40, 57, 58, 59, 60, 61, 62, 63, 64, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 8, 9};
   public static final int[] ANGEL_CAPES = {14, 15};
   public static final int[] DEMON_CAPES = {5, 10, 11, 12, 13};
   public static final String[] CAPE_PATTERNS = {"Gradient", "Stripes", "Split", "Stars", "Checker", "Diamonds"};
   public static final String[] HALOS = {"Ring", "Double", "Thorns", "Stars", "Demon", "Golden Rays", "Crown of Light", "Holo Ring", "Pixel Holo"};
   public static final int[] ANGEL_HALOS = {0, 1, 3, 5, 6, 7, 8};
   public static final int HALO_DEMON = 4;
   /** The smooth glowing ring of the first halos, as a hologram; and the pixel ring as one. */
   public static final int HALO_HOLO = 7, HALO_PIXEL_HOLO = 8;
   public static final String[] WINGS = PetParts.concat(new String[]{"Angel", "Demon", "Butterfly", "Phoenix", "Energy", "Hellfire", "Shadow", "Seraph", "Holy Light", "Dragon", "Bat", "Fairy",
      "Frost", "Mechanical", "Galaxy", "Bee", "Leaf", "Rainbow", "Bone",
      "Sculk", "Foxfire", "Arcane", "Ender", "Cyber", "Wind"}, MoreWings.NAMES);
   /** The first wings painted by MoreWings. */
   static final int WING_MORE = 25;
   /** Wings drawn full bright (they give off their own light). */
   public static final int WING_GALAXY = 14, WING_ENDER = 22, WING_CYBER = 23, WING_WIND = 24;
   /** The big golden feathered wings, drawn as real geometry (see AngelWings). */
   public static final int WING_ANGEL_EXT = WING_MORE + 12;

   /** Wings drawn full bright: they're made of light. */
   public static boolean wingGlows(int style) {
      return style == WING_GALAXY || style == WING_ENDER || style == WING_CYBER || style >= WING_MORE && MoreWings.glows(style - WING_MORE);
   }
   public static final int[] ANGEL_WINGS = {0, 7, 8, WING_ANGEL_EXT};
   public static final int[] DEMON_WINGS = {1, 5, 6};
   public static final String[] HATS = {"Top Hat", "Crown", "Witch Hat", "Cowboy Hat", "Party Hat", "Beanie", "Cat Ears", "Headphones", "Propeller Cap",
      "Viking Helmet", "Flower Crown", "Clown Wig", "Clown Hat", "Jester Hat", "Santa Hat", "Chef Hat", "Pirate Hat", "Graduation Cap", "Sombrero",
      "Bunny Ears", "Mushroom Cap", "Baseball Cap", "Spiky Hair", "Wild Hair", "Straw Sun Hat", "Ninja Headband", "Spider Hat",
      "White Flame Hair", "Silver Hair", "Ember Hair",
      // The World collection (see WorldHats)
      "Kippah", "Kufi", "Keffiyeh", "Turban", "Hijab", "Fez", "Conical Hat", "Maid Headband"};
   public static final String[] BACKS = {"Katana", "Diamond Greatsword", "Twin Swords", "Scythe", "Backpack", "Jetpack", "Quiver", "Floating Rings",
      "Guitar", "Shield", "Turtle Shell", "Battle Axe", "Demon Blade", "Trident", "Diamond Pickaxe", "Holy Sword", "Harp", "Cloud Staff", "Giant Cleaver",
      "Three Swords", "Giant Shuriken", "Witch Broom", "Coffin", "Bunny Pack", "Teddy Pack", "Ice Cream Pack", "Gift Box", "Lantern", "Skateboard",
      "Kite Shield", "Round Shield", "Crystal Shield", "Lava Shield", "Glitch Screen", "Storm Staff", "Balloon", "Bow Tie", "Tie", "Pickaxe Necklace",
      "Heart Locket", "Moon Belt", "Karate Belt", "Gem Belt", "Swim Ring", "Fox Tail", "Dino Tail", "Galaxy Tail"};
   public static final int[] ANGEL_BACKS = {15, 16};
   public static final String[] HORNS = {"Demon", "Ram", "Imp", "Hellfire", "Reaper"};
   /** Long black horns swept back, tipped with soul light (the Reaper set). */
   public static final int HORN_REAPER = 4;
   public static final String[] TAILS = {"Spade", "Spiked", "Hellfire", "Nine Tails"};
   /** The kitsune's nine fox tails (see SetParts); the others are demon tails. */
   public static final int TAIL_NINE = 3;
   public static final String[] AURAS = {"Hellfire", "Soul Fire", "Blood", "Shadow", "Holy Light", "Feathers", "Wind", "Ender", "Stardust", "Haunted", "Fireflies", "Power Up",
      "Spirit Flame", "Cloud Swirl", "Silver Flow", "Ember Storm", "Witchfire"};
   public static final int AURA_WIND = 6, AURA_ENDER = 7, AURA_STARDUST = 8, AURA_HAUNTED = 9, AURA_FIREFLIES = 10, AURA_POWER = 11, AURA_SPIRIT = 12,
      AURA_CLOUD = 13, AURA_SILVER = 14, AURA_EMBER = 15, AURA_WITCHFIRE = 16;
   /** The Anime collection hats and back items. */
   public static final int HAT_SPIKY = 22, HAT_WILD = 23, HAT_STRAW = 24, HAT_HEADBAND = 25, BACK_STAFF = 17, BACK_CLEAVER = 18, BACK_SWORDS = 19, BACK_SHURIKEN = 20;
   /** Halloween and the transformation hair. */
   public static final int HAT_SPIDER = 26, HAT_WHITE = 27, HAT_SILVER = 28, HAT_EMBER = 29, BACK_BROOM = 21, BACK_COFFIN = 22;
   /** The World collection's headwear (see WorldHats). */
   public static final int HAT_KIPPAH = 30, HAT_KUFI = 31, HAT_KEFFIYEH = 32, HAT_TURBAN = 33, HAT_HIJAB = 34, HAT_FEZ = 35, HAT_CONICAL = 36;
   /** The Maid set's frilled headband. */
   public static final int HAT_MAID = 37;
   public static final int[] DEMON_AURAS = {0, 1, 2, 3};
   public static final int[] ANGEL_AURAS = {4, 5};
   /** The glowing shapes, then the pets (from PetParts.FIRST on, same order as PetParts.NAMES). */
   public static final String[] COMPANIONS = PetParts.concat(new String[]{"Wisp", "Cube", "Prism", "Orbit", "Mini Miner", "Pig King", "Turtle", "Sheep", "Shulker Box", "Lil Angel", "Lil Demon",
      "Mini Creeper", "Bee", "Axolotl", "Slime", "Fox", "Panda", "Frog", "Dog", "Cat", "Blub", "Will-o'-Wisp", "Owl", "Bat", "Space Bean",
      "Fat Worm", "Mini Warden", "Baby Dragon", "Lil Cloud", "Tanuki", "Spider", "Lil Ghost",
      "Lil Pumpkin"}, MorePets.NAMES);

   public static boolean capeEnabled = false;
   public static int capeStyle = 0;
   public static int capePattern = 0;
   public static int capeColorA = 0x00E5FF;
   public static int capeColorB = 0x6A2CFF;
   public static boolean capeLogo = true;

   public static boolean haloEnabled = false;
   public static int haloStyle = 0;
   public static int haloColor = 0xFFD66B;

   public static boolean wingsEnabled = false;
   public static int wingStyle = 0;
   public static float wingScale = 1.0F;
   public static float wingFlap = 1.0F;

   public static boolean hatEnabled = false;
   public static int hatStyle = 0;

   public static boolean backEnabled = false;
   public static int backStyle = 0;

   public static boolean hornsEnabled = false;
   public static int hornStyle = 0;

   public static boolean tailEnabled = false;
   public static int tailStyle = 0;

   public static boolean auraEnabled = false;
   public static int auraStyle = 0;

   /** Force Aura (see ForceAura): style, and how you see everyone's: size, transparency %, speed, cosmetic color instead of the style's own. */
   public static boolean forceEnabled = false;
   public static int forceStyle = 0;
   public static float forceSize = 1.0F;
   public static int forceTransparency = 15;
   public static float forceSpeed = 1.0F;
   public static boolean forceCosmeticColor = false;

   public static boolean companionEnabled = false;
   public static int companionStyle = 0;
   /** Where your pet goes: 0 = beside your legs, 1 = on your shoulder. */
   public static final String[] PET_SPOTS = {"Near Your Legs", "On Your Shoulder"};
   public static int petSpot = 0;

   /** Hands and boots (see LimbParts). */
   public static boolean handsEnabled = false;
   public static int handsStyle = 0;
   public static boolean bootsEnabled = false;
   public static int bootsStyle = 0;
   /** Your hand cosmetic on your first-person arm too. */
   public static boolean handsFirstPerson = true;
   /** Helmet, chestplate and leggings cosmetics (see ArmorParts). */
   public static boolean helmetEnabled = false, chestEnabled = false, legsEnabled = false;
   public static int helmetStyle = 0, chestStyle = 0, legsStyle = 0;
   /** Helmet, chestplate, leggings and boot cosmetics show instead of real armor (on everyone wearing them, as you see them). */
   public static boolean overArmor = true;

   /** Halo, energy wings and companions use the client theme color instead of their own. */
   public static boolean useTheme = true;
   public static boolean showInFirstPerson = false;

   private Cosmetics() {
   }

   public static int accent() {
      return useTheme ? VoidCyanClient.getPrimaryColor() & 0xFFFFFF : haloColor;
   }

   /** Ring, Double, Thorns, Stars and the holo rings take the cosmetic color; Demon, Golden Rays and Crown of Light keep their own. */
   public static int haloTint() {
      return haloTintFor(haloStyle);
   }

   public static int haloTintFor(int style) {
      return haloTintFor(style, accent());
   }

   /** Same, for a player whose cosmetic color is `color`. */
   public static int haloTintFor(int style, int color) {
      return style >= HALO_DEMON && style < HALO_HOLO ? 0xFFFFFF : color;
   }

   /** The cosmetic color as others should see it: fixed, or a rainbow flag when the theme cycles (see Loadout). */
   public static int syncColor() {
      if (!useTheme) return haloColor & 0xFFFFFF;
      int base = VoidCyanClient.primaryColorR << 16 | VoidCyanClient.primaryColorG << 8 | VoidCyanClient.primaryColorB;
      boolean cycling = VoidCyanClient.rgbChromaEnabled || "Rainbow".equalsIgnoreCase(VoidCyanClient.colorTheme);
      return cycling ? Loadout.RAINBOW | base : base;
   }

   /** Rainbow color for other players with a cycling theme (one shared speed, so it reads the same for everyone near). */
   public static int rainbow() {
      return java.awt.Color.HSBtoRGB(rainbowHue(), 0.85F, 1.0F) & 0xFFFFFF;
   }

   public static float rainbowHue() {
      return (float)((System.currentTimeMillis() * 0.75) % 3600.0) / 3600.0F;
   }

   /** Name on the wardrobe card: "Ring Halo", but "Crown of Light" and "Holo Ring" as they are. */
   public static String haloName(int style) {
      return style == 6 || style >= HALO_HOLO ? HALOS[style] : HALOS[style] + " Halo";
   }

   public static int equippedCount() {
      return (capeEnabled ? 1 : 0) + (haloEnabled ? 1 : 0) + (wingsEnabled ? 1 : 0) + (companionEnabled ? 1 : 0) + (hatEnabled ? 1 : 0) + (backEnabled ? 1 : 0) + (hornsEnabled ? 1 : 0)
         + (tailEnabled ? 1 : 0) + (auraEnabled ? 1 : 0) + (forceEnabled ? 1 : 0) + (handsEnabled ? 1 : 0) + (bootsEnabled ? 1 : 0)
         + (helmetEnabled ? 1 : 0) + (chestEnabled ? 1 : 0) + (legsEnabled ? 1 : 0);
   }

   private static int clamp(int v, int max) {
      return Math.max(0, Math.min(max - 1, v));
   }

   private static int pInt(Properties p, String key, int def) {
      try {
         return Integer.parseInt(p.getProperty(key, String.valueOf(def)).trim());
      } catch (Exception e) {
         return def;
      }
   }

   private static float pFloat(Properties p, String key, float def) {
      try {
         return Float.parseFloat(p.getProperty(key, String.valueOf(def)).trim());
      } catch (Exception e) {
         return def;
      }
   }

   public static void load(Properties p) {
      Transform.load(p);
      SkinChanger.load(p);
      SavedSets.load(p);
      Animations.load(p);
      Emotes.load(p);
      loadLook(p);
   }

   /** Everything you look like: the pieces, their styles, colors, sizes and options (what a saved outfit keeps). */
   public static void loadLook(Properties p) {
      Tints.load(p);
      capeEnabled = Boolean.parseBoolean(p.getProperty("cosCape", "false"));
      capeStyle = clamp(pInt(p, "cosCapeStyle", 0), CAPES.length);
      capePattern = clamp(pInt(p, "cosCapePattern", 0), CAPE_PATTERNS.length);
      capeColorA = pInt(p, "cosCapeColorA", 0x00E5FF) & 0xFFFFFF;
      capeColorB = pInt(p, "cosCapeColorB", 0x6A2CFF) & 0xFFFFFF;
      capeLogo = Boolean.parseBoolean(p.getProperty("cosCapeLogo", "true"));
      haloEnabled = Boolean.parseBoolean(p.getProperty("cosHalo", "false"));
      haloStyle = clamp(pInt(p, "cosHaloStyle", 0), HALOS.length);
      haloColor = pInt(p, "cosHaloColor", 0xFFD66B) & 0xFFFFFF;
      wingsEnabled = Boolean.parseBoolean(p.getProperty("cosWings", "false"));
      wingStyle = clamp(pInt(p, "cosWingStyle", 0), WINGS.length);
      wingScale = Math.max(0.5F, Math.min(1.6F, pFloat(p, "cosWingScale", 1.0F)));
      wingFlap = Math.max(0.0F, Math.min(3.0F, pFloat(p, "cosWingFlap", 1.0F)));
      companionEnabled = Boolean.parseBoolean(p.getProperty("cosCompanion", "false"));
      companionStyle = clamp(pInt(p, "cosCompanionStyle", 0), COMPANIONS.length);
      hatEnabled = Boolean.parseBoolean(p.getProperty("cosHat", "false"));
      hatStyle = clamp(pInt(p, "cosHatStyle", 0), HATS.length);
      backEnabled = Boolean.parseBoolean(p.getProperty("cosBack", "false"));
      backStyle = clamp(pInt(p, "cosBackStyle", 0), BACKS.length);
      hornsEnabled = Boolean.parseBoolean(p.getProperty("cosHorns", "false"));
      hornStyle = clamp(pInt(p, "cosHornStyle", 0), HORNS.length);
      tailEnabled = Boolean.parseBoolean(p.getProperty("cosTail", "false"));
      tailStyle = clamp(pInt(p, "cosTailStyle", 0), TAILS.length);
      auraEnabled = Boolean.parseBoolean(p.getProperty("cosAura", "false"));
      auraStyle = clamp(pInt(p, "cosAuraStyle", 0), AURAS.length);
      forceEnabled = Boolean.parseBoolean(p.getProperty("cosForce", "false"));
      forceStyle = ForceAura.own(clamp(pInt(p, "cosForceStyle", 0), ForceAura.STYLES.length));
      forceSize = Math.max(0.5F, Math.min(2.0F, pFloat(p, "cosForceSize", 1.0F)));
      forceTransparency = Math.max(0, Math.min(95, pInt(p, "cosForceTransparency", 15)));
      forceSpeed = Math.max(0.2F, Math.min(3.0F, pFloat(p, "cosForceSpeed", 1.0F)));
      forceCosmeticColor = Boolean.parseBoolean(p.getProperty("cosForceColor", "false"));
      petSpot = clamp(pInt(p, "cosPetSpot", 0), PET_SPOTS.length);
      handsEnabled = Boolean.parseBoolean(p.getProperty("cosHands", "false"));
      handsStyle = clamp(pInt(p, "cosHandsStyle", 0), LimbParts.HANDS.length);
      bootsEnabled = Boolean.parseBoolean(p.getProperty("cosBoots", "false"));
      bootsStyle = clamp(pInt(p, "cosBootsStyle", 0), LimbParts.BOOTS.length);
      handsFirstPerson = Boolean.parseBoolean(p.getProperty("cosHandsFirstPerson", "true"));
      overArmor = Boolean.parseBoolean(p.getProperty("cosBootsOverArmor", "true"));
      helmetEnabled = Boolean.parseBoolean(p.getProperty("cosHelmet", "false"));
      helmetStyle = clamp(pInt(p, "cosHelmetStyle", 0), ArmorParts.HELMETS.length);
      chestEnabled = Boolean.parseBoolean(p.getProperty("cosChest", "false"));
      chestStyle = clamp(pInt(p, "cosChestStyle", 0), ArmorParts.CHESTS.length);
      legsEnabled = Boolean.parseBoolean(p.getProperty("cosLegs", "false"));
      legsStyle = clamp(pInt(p, "cosLegsStyle", 0), ArmorParts.LEGGINGS.length);
      useTheme = Boolean.parseBoolean(p.getProperty("cosUseTheme", "true"));
      showInFirstPerson = Boolean.parseBoolean(p.getProperty("cosFirstPerson", "false"));
   }

   public static void save(Properties p) {
      saveLook(p);
      Transform.save(p);
      SkinChanger.save(p);
      SavedSets.save(p);
      Animations.save(p);
      Emotes.save(p);
   }

   public static void saveLook(Properties p) {
      p.setProperty("cosCape", String.valueOf(capeEnabled));
      p.setProperty("cosCapeStyle", String.valueOf(capeStyle));
      p.setProperty("cosCapePattern", String.valueOf(capePattern));
      p.setProperty("cosCapeColorA", String.valueOf(capeColorA));
      p.setProperty("cosCapeColorB", String.valueOf(capeColorB));
      p.setProperty("cosCapeLogo", String.valueOf(capeLogo));
      p.setProperty("cosHalo", String.valueOf(haloEnabled));
      p.setProperty("cosHaloStyle", String.valueOf(haloStyle));
      p.setProperty("cosHaloColor", String.valueOf(haloColor));
      p.setProperty("cosWings", String.valueOf(wingsEnabled));
      p.setProperty("cosWingStyle", String.valueOf(wingStyle));
      p.setProperty("cosWingScale", String.valueOf(wingScale));
      p.setProperty("cosWingFlap", String.valueOf(wingFlap));
      p.setProperty("cosCompanion", String.valueOf(companionEnabled));
      p.setProperty("cosCompanionStyle", String.valueOf(companionStyle));
      p.setProperty("cosHat", String.valueOf(hatEnabled));
      p.setProperty("cosHatStyle", String.valueOf(hatStyle));
      p.setProperty("cosBack", String.valueOf(backEnabled));
      p.setProperty("cosBackStyle", String.valueOf(backStyle));
      p.setProperty("cosHorns", String.valueOf(hornsEnabled));
      p.setProperty("cosHornStyle", String.valueOf(hornStyle));
      p.setProperty("cosTail", String.valueOf(tailEnabled));
      p.setProperty("cosTailStyle", String.valueOf(tailStyle));
      p.setProperty("cosAura", String.valueOf(auraEnabled));
      p.setProperty("cosAuraStyle", String.valueOf(auraStyle));
      p.setProperty("cosForce", String.valueOf(forceEnabled));
      p.setProperty("cosForceStyle", String.valueOf(forceStyle));
      p.setProperty("cosForceSize", String.valueOf(forceSize));
      p.setProperty("cosForceTransparency", String.valueOf(forceTransparency));
      p.setProperty("cosForceSpeed", String.valueOf(forceSpeed));
      p.setProperty("cosForceColor", String.valueOf(forceCosmeticColor));
      p.setProperty("cosPetSpot", String.valueOf(petSpot));
      p.setProperty("cosHands", String.valueOf(handsEnabled));
      p.setProperty("cosHandsStyle", String.valueOf(handsStyle));
      p.setProperty("cosBoots", String.valueOf(bootsEnabled));
      p.setProperty("cosBootsStyle", String.valueOf(bootsStyle));
      p.setProperty("cosHandsFirstPerson", String.valueOf(handsFirstPerson));
      p.setProperty("cosBootsOverArmor", String.valueOf(overArmor));
      p.setProperty("cosHelmet", String.valueOf(helmetEnabled));
      p.setProperty("cosHelmetStyle", String.valueOf(helmetStyle));
      p.setProperty("cosChest", String.valueOf(chestEnabled));
      p.setProperty("cosChestStyle", String.valueOf(chestStyle));
      p.setProperty("cosLegs", String.valueOf(legsEnabled));
      p.setProperty("cosLegsStyle", String.valueOf(legsStyle));
      p.setProperty("cosUseTheme", String.valueOf(useTheme));
      p.setProperty("cosFirstPerson", String.valueOf(showInFirstPerson));
      Tints.save(p);
   }
}
