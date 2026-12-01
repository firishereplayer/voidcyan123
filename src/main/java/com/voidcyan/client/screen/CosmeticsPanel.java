package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.cosmetic.Cosmetics;
import com.voidcyan.client.module.CustomSky;
import com.voidcyan.client.module.Drugs;
import com.voidcyan.client.module.FlowerField;
import com.voidcyan.client.module.KillEffects;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.EnvTextures;
import com.voidcyan.client.util.GuiScaleManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Cosmetics tab: a wardrobe with categories on the left, the items in the middle, a rotating 3D stage on the right
 * and a bar of everything you're wearing at the bottom. Click areas are recorded while drawing.
 */
public final class CosmeticsPanel {
   /** What the panel needs from the screen that hosts it. */
   public interface Host {
      void openColor(String title, int rgb, IntConsumer apply);

      /** Turns a module on/off through its card (keeps the Modules tab in sync); false if there is no such card. */
      boolean setModuleEnabled(String module, boolean on, boolean current);

      Screen screen();
   }

   @FunctionalInterface
   private interface Art {
      void draw(DrawContext c, int x, int y, int w, int h, int a, float time);
   }

   private record Item(String name, String sub, Art art, BooleanSupplier worn, Runnable click, Runnable settings) {
   }

   private record Hit(int x, int y, int w, int h, Runnable action) {
   }

   private record SliderHit(int x, int y, int w, DoubleConsumer set) {
   }

   private static final String[] CATS = {"Capes", "Cape Maker", "Hats", "Wings", "Companions", "Auras & Trails", "Body", "Sky & World", "Kill Effects", "Demon", "Angel", "Back",
      "Helmets", "Tops", "Bottoms", "Hands", "Boots", "Sets", "High School", "Settings", "Animations", "My Sets", "Space", "Spooky", "Fairy", "Anime", "World", "Emotes"};
   private static final int CAT_KILL = 8, CAT_DEMON = 9, CAT_ANGEL = 10, CAT_BACK = 11, CAT_HELMETS = 12, CAT_CHESTS = 13, CAT_LEGS = 14, CAT_HANDS = 15,
      CAT_BOOTS = 16, CAT_SETS = 17, CAT_SCHOOL = 18, CAT_SETTINGS = 19, CAT_ANIM = 20, CAT_MYSETS = 21, CAT_SPACE = 22, CAT_SPOOKY = 23, CAT_FAIRY = 24,
      CAT_ANIME = 25, CAT_WORLD = 26, CAT_EMOTES = 27;
   private static final int[] CAT_ICONS = {VcIcons.SHIRT, VcIcons.BRUSH, VcIcons.SPARKLE, VcIcons.BOUNCE, VcIcons.PEOPLE, VcIcons.BOLT, VcIcons.PERSON, VcIcons.CLOUDS, VcIcons.SHIELD, VcIcons.BOLT, VcIcons.SPARKLE, VcIcons.BOXES,
      VcIcons.SHIELD, VcIcons.SHIRT, VcIcons.PERSON, VcIcons.PERSON, VcIcons.BOUNCE, VcIcons.SPARKLE, VcIcons.NOTES, VcIcons.GEAR, VcIcons.PERSON, VcIcons.BOXES, VcIcons.CHIP, VcIcons.CLOUDS, VcIcons.SPARKLE, VcIcons.BOLT, VcIcons.PEOPLE, VcIcons.BOUNCE};
   private static final String[] CAT_DESC = {
      "Capes show on your back and on your elytra", "Design your own cape", "Top hats, crowns, beanies, halos and more", "Wings that flap when you jump",
      "Glowing friends and pets: Mini Miner, dinos, dogs, Pig King, a turtle, a sheep, a shulker box and more", "Circles under you, jump rings and trails", "Your model and how you look when hit", "Sunflower fields, trippy screen, custom skies and weather",
      "What happens to players you kill (right-click: settings and preview)",
      "Horns, a tail, hellfire auras and everything else demonic", "Halos, white and golden wings, heavenly capes and holy light",
      "Swords, a scythe, backpacks, floating rings and more on your back",
      "Knight, viking, samurai and astronaut helmets, a jack-o'-lantern and more", "Knight armor, a space suit, a hoodie, a varsity jacket, a flannel and more",
      "Knight greaves, jeans, joggers, khakis, a plaid skirt and more", "Fire hands, a pirate hook, gloves and gauntlets (in first person too)",
      "Sneakers, cowboy boots, rocket boots, loafers and more",
      "One-click outfits. Right-click one or press the key to Transform, again to change back",
      "Everyday outfits in one click: Jock, Skater, Grunge, Prep, Uniform, Baller and Graduate", "Colors and sizes for your cosmetics",
      "Your own idle, walk, run and swim moves: hover a pack to watch it on the stage",
      "Save what you have on as your own set. Click one to wear it, right-click it to Transform",
      "Astronauts, cyborgs, galaxy wings, jetpacks and a new Stardust aura",
      "Pumpkin King set, a spider, a ghost, a skeleton suit, a coffin, a witch broom and Witchfire. Right-click a set to Transform",
      "Fairy wings, flower crowns, forest friends and a new Fireflies aura",
      "Six transformations: Power Fighter, Shinobi, Straw Captain, White Sun, Silver Calm, Final Flame. Right-click a set to Transform",
      "Faith capes, world flags and traditional headwear",
      "Click a slot on the wheel, then pick its emote"
   };
   /** The short list on the left: each group holds one or more categories, shown as tabs over the grid. */
   private static final String[] GROUPS = {"Outfits", "Clothes", "Head", "Back", "Pets", "Effects", "Themes", "Animations", "Settings"};
   private static final int[][] GROUP_CATS = {{CAT_SETS, CAT_MYSETS}, {CAT_HELMETS, CAT_CHESTS, CAT_LEGS, CAT_HANDS, CAT_BOOTS}, {2}, {3, 0, 1, CAT_BACK}, {4},
      {5, 6, 7, CAT_KILL}, {CAT_DEMON, CAT_ANGEL, CAT_SCHOOL, CAT_SPACE, CAT_SPOOKY, CAT_FAIRY, CAT_ANIME, CAT_WORLD}, {CAT_ANIM, CAT_EMOTES}, {CAT_SETTINGS}};
   /** The theme tabs: {slot, style} of each piece, from the same wardrobe (Outfit slots). */
   private static final int[][] THEME_SPACE = {{11, 8}, {2, 3}, {2, 7}, {3, 3}, {3, 7}, {4, 3}, {4, 7}, {5, 5}, {6, 3}, {9, 5}, {9, 7}, {8, 14}, {8, 23}, {8, 13},
      {8, 4}, {7, 1}, {7, 18}, {7, 24}, {1, 7}, {1, 8}, {10, 24}, {10, 3}, {10, 2}};
   private static final int[][] THEME_SPOOKY = {{11, 9}, {11, 16}, {10, 30}, {10, 31}, {10, 32}, {0, 26}, {3, 25}, {4, 25}, {6, 21}, {9, 21}, {9, 22}, {2, 5}, {2, 12}, {0, 2}, {3, 13}, {4, 13}, {6, 13}, {5, 8}, {9, 3}, {8, 10}, {8, 18}, {8, 6}, {7, 12},
      {7, 11}, {7, 40}, {10, 21}, {10, 23}, {10, 22}, {10, 10}, {2, 15}, {12, 4}, {3, 31}, {4, 28}, {5, 10}, {6, 22}};
   private static final int[][] THEME_FAIRY = {{11, 10}, {0, 10}, {0, 20}, {0, 19}, {0, 6}, {1, 3}, {8, 11}, {8, 2}, {8, 16}, {8, 15}, {7, 4}, {7, 33}, {7, 31},
      {7, 7}, {9, 6}, {9, 16}, {6, 8}, {10, 12}, {10, 15}, {10, 17}, {10, 13}, {10, 16}, {10, 6}, {10, 19}};
   /** Anime: auras, hair and hats, tops, bottoms, boots, back items, pets (the sets go first, see CAT_ANIME). */
   private static final int[][] THEME_ANIME = {{11, 11}, {11, 12}, {11, 13}, {11, 14}, {11, 15}, {0, 22}, {0, 23}, {0, 24}, {0, 25}, {0, 27}, {0, 28}, {0, 29},
      {2, 11}, {2, 2}, {3, 22}, {3, 23}, {3, 24}, {3, 26}, {3, 27}, {3, 28}, {4, 22}, {4, 23}, {4, 24}, {4, 26}, {6, 18}, {6, 19}, {6, 20}, {6, 10}, {9, 17}, {9, 18}, {9, 19}, {9, 20}, {9, 0}, {9, 2}, {10, 28}, {10, 29}, {10, 15}};
   /** World: faith capes, headwear, clothes, then the flags (cape styles from WorldCapes). */
   private static final int[][] THEME_WORLD = {{7, 57}, {7, 58}, {7, 59}, {7, 60}, {7, 61}, {7, 62}, {7, 63}, {7, 64}, {0, 30}, {0, 31}, {0, 32}, {0, 33},
      {0, 34}, {0, 35}, {0, 36}, {0, 18}, {0, 3}, {3, 29}, {4, 27}, {3, 30}, {7, 41}, {7, 42}, {7, 43}, {7, 44}, {7, 45}, {7, 46}, {7, 47}, {7, 48}, {7, 49},
      {7, 50}, {7, 51}, {7, 52}, {7, 53}, {7, 54}, {7, 55}, {7, 56}};
   private static final int[] GROUP_ICONS = {VcIcons.SHIRT, VcIcons.SHIELD, VcIcons.SPARKLE, VcIcons.BOUNCE, VcIcons.PEOPLE, VcIcons.BOLT, VcIcons.CLOUDS,
      VcIcons.PERSON, VcIcons.GEAR};
   /** Right-click a card in these categories to pick its colors. */
   private static final String[] RECOLOR_KINDS = new String[CATS.length];

   static {
      RECOLOR_KINDS[2] = com.voidcyan.client.cosmetic.Tints.HAT;
      RECOLOR_KINDS[3] = com.voidcyan.client.cosmetic.Tints.WINGS;
      RECOLOR_KINDS[4] = com.voidcyan.client.cosmetic.Tints.PET;
      RECOLOR_KINDS[CAT_BACK] = com.voidcyan.client.cosmetic.Tints.BACK;
      RECOLOR_KINDS[CAT_HELMETS] = com.voidcyan.client.cosmetic.Tints.HELMET;
      RECOLOR_KINDS[CAT_CHESTS] = com.voidcyan.client.cosmetic.Tints.CHEST;
      RECOLOR_KINDS[CAT_LEGS] = com.voidcyan.client.cosmetic.Tints.LEGS;
      RECOLOR_KINDS[CAT_HANDS] = com.voidcyan.client.cosmetic.Tints.HANDS;
      RECOLOR_KINDS[CAT_BOOTS] = com.voidcyan.client.cosmetic.Tints.BOOTS;
   }

   /** The item whose colors are being picked, or null. */
   private record Recolor(String kind, int style, String name, Art art) {
   }

   private Recolor recolor;
   /** The category each group opens on (the last one picked in it). */
   private final int[] groupSub = {CAT_SETS, CAT_HELMETS, 2, 3, 4, 5, CAT_DEMON, CAT_ANIM, CAT_SETTINGS};

   private static int groupOf(int cat) {
      for (int g = 0; g < GROUP_CATS.length; g++) for (int k : GROUP_CATS[g]) if (k == cat) return g;
      return 0;
   }

   private final Host host;
   private final MinecraftClient client = MinecraftClient.getInstance();
   private int cat = CAT_SETS;
   private float catAnimY = -1.0F;
   private final List<Hit> hits = new ArrayList<>();
   /** Right-click areas: cards that have a settings page. */
   private final List<Hit> rightHits = new ArrayList<>();
   private final List<SliderHit> sliderHits = new ArrayList<>();
   private DoubleConsumer dragSlider;
   private int dragSliderX, dragSliderW;
   private float gridScroll, gridScrollTarget;
   private int gridMax;
   private int gridX, gridY, gridW, gridH;
   // Stage
   private float yaw = 25.0F, yawTarget = 25.0F;
   private boolean spin = false;
   private boolean dragStage = false;
   private double dragLastX;
   private int stageX, stageY, stageW, stageH;
   private long lastNanos;
   private final float[] cardHover = new float[64];
   private List<Item> items;
   private int itemsCat = -1;
   private int hoverPreview = -1;
   /** Waiting for a key to bind to Transform. */
   private boolean listenTransformKey;
   /** My Sets: the saved set being renamed (-1 = none), whether the next key replaces its whole name, and the one whose x was clicked once. */
   private int renamingId = -1;
   private boolean renameFresh;
   private int deleteArm = -1, prevArm = -1, overArm = -1, prevOverArm = -1;
   /** A short message in place of the category line (for a few seconds). */
   private String notice;
   private long noticeAt;

   /** Dev visual test: a saved set's name being typed (-1 = none). */
   void uiTestRename(int id) {
      this.renamingId = id;
      this.renameFresh = false;
   }

   /** Dev visual test: the test window's cursor doesn't hover anything. */
   private boolean uiTestNoMouse;

   /** Dev visual test: opens a category. */
   void uiTestCategory(int c) {
      this.cat = c;
      this.items = null;
      this.emotePicker = false;
      this.listenEmoteKey = false;
      this.listenTransformKey = false;
      this.recolor = null;
   }

   /** Dev visual test: the Emotes tab's picker open for a slot. */
   void uiTestEmotePicker(int slot) {
      this.emoteSlot = slot;
      this.emotePicker = true;
      this.emotePickAnim = 1.0F;
      this.uiTestNoMouse = true;
   }

   /** Dev visual test: the stage turned to a yaw, the grid scrolled to the bottom. */
   void uiTestStage(float yaw, boolean scrollDown) {
      this.yaw = this.yawTarget = yaw;
      if (scrollDown) this.gridScrollTarget = 10000.0F;
      this.uiTestNoMouse = true;
   }

   /** Dev visual test: the recolor page of item i in category c. */
   void uiTestRecolor(int c, int i) {
      this.cat = c;
      this.recolor = null;
      Item it = this.items().get(i);
      if (it.settings() != null) it.settings().run();
   }

   public CosmeticsPanel(Host host) {
      this.host = host;
   }

   private TextRenderer tr() {
      return this.client.textRenderer;
   }

   private static boolean moduleFlag(String name) {
      return switch (name) {
         case "China Hat" -> VoidCyanClient.isChinaHatEnabled;
         case "Big Head" -> VoidCyanClient.isBigHeadEnabled;
         case "Player Effect" -> VoidCyanClient.isPlayerEffectEnabled;
         case "Player Trail" -> VoidCyanClient.isPlayerTrailEnabled;
         case "Totem Trace" -> VoidCyanClient.isTotemTraceEnabled;
         case "Player Model" -> VoidCyanClient.isPlayerModelEnabled;
         case "Player Shader" -> VoidCyanClient.isPlayerShaderEnabled;
         case "Hit Color" -> VoidCyanClient.isHitColorEnabled;
         case "Hit Marker" -> VoidCyanClient.isDamageHeartsEnabled;
         case "World Environment" -> VoidCyanClient.isWorldEnvEnabled;
         case "Flower Field" -> com.voidcyan.client.module.FlowerField.enabled;
         case "Custom Sky" -> com.voidcyan.client.module.CustomSky.enabled;
         case "Kill Effects" -> KillEffects.enabled;
         case "Emotes" -> com.voidcyan.client.cosmetic.Emotes.enabled;
         default -> false;
      };
   }

   private void setModule(String name, boolean on) {
      if (!this.host.setModuleEnabled(name, on, moduleFlag(name))) {
         switch (name) {
            case "Player Model" -> VoidCyanClient.isPlayerModelEnabled = on;
            case "World Environment" -> VoidCyanClient.isWorldEnvEnabled = on;
            case "Player Effect" -> VoidCyanClient.isPlayerEffectEnabled = on;
            case "Flower Field" -> com.voidcyan.client.module.FlowerField.setEnabled(on);
            case "Custom Sky" -> com.voidcyan.client.module.CustomSky.enabled = on;
            case "Kill Effects" -> KillEffects.enabled = on;
            case "Emotes" -> com.voidcyan.client.cosmetic.Emotes.enabled = on;
            default -> {
            }
         }
      }
      VoidCyanClient.saveConfig();
   }

   // ---- items per category ----

   private List<Item> items() {
      if (this.items != null && this.itemsCat == this.cat) return this.items;
      List<Item> l = new ArrayList<>();
      switch (this.cat) {
         case 0 -> {
            l.add(new Item("None", "No cape", (c, x, y, w, h, a, t) -> GuiStyle.textCentered(c, tr(), "—", x + w / 2, y + h / 2 - 4, a << 24 | 0x888888),
               () -> !Cosmetics.capeEnabled, () -> Cosmetics.capeEnabled = false, null));
            for (int i : Cosmetics.CAPE_ORDER) {
               final int s = i;
               l.add(new Item(Cosmetics.CAPES[i], i == Cosmetics.CAPE_CUSTOM ? "Your design" : i == Cosmetics.CAPE_THEME ? "Client color" : "Cape", (c, x, y, w, h, a, t) -> drawCape(c, s, x, y, w, h, a),
                  () -> Cosmetics.capeEnabled && Cosmetics.capeStyle == s, () -> {
                     boolean on = Cosmetics.capeEnabled && Cosmetics.capeStyle == s;
                     Cosmetics.capeEnabled = !on;
                     Cosmetics.capeStyle = s;
                  }, s == Cosmetics.CAPE_CUSTOM ? () -> this.selectCat(1) : null));
            }
         }
         case 2 -> {
            for (int i = 0; i < Cosmetics.HATS.length; i++) {
               final int s = i;
               l.add(new Item(Cosmetics.HATS[i], "Hat", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.hatIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.hatEnabled && Cosmetics.hatStyle == s, () -> {
                  boolean on = Cosmetics.hatEnabled && Cosmetics.hatStyle == s;
                  Cosmetics.hatEnabled = !on;
                  Cosmetics.hatStyle = s;
               }, null));
            }
            for (int i = 0; i < Cosmetics.HALOS.length; i++) {
               final int s = i;
               l.add(new Item(Cosmetics.haloName(i), "Halo", (c, x, y, w, h, a, t) -> drawHalo(c, s, x + w / 2, y + h / 2, Math.min(w, h) - 10, a, t),
                  () -> Cosmetics.haloEnabled && Cosmetics.haloStyle == s, () -> {
                     boolean on = Cosmetics.haloEnabled && Cosmetics.haloStyle == s;
                     Cosmetics.haloEnabled = !on;
                     Cosmetics.haloStyle = s;
                  }, null));
            }
            for (int i = 0; i < Cosmetics.HORNS.length; i++) l.add(this.hornItem(i));
            l.add(new Item("China Hat", "Module", (c, x, y, w, h, a, t) -> drawChinaHat(c, x + w / 2, y + h / 2, a),
               () -> VoidCyanClient.isChinaHatEnabled, () -> this.setModule("China Hat", !VoidCyanClient.isChinaHatEnabled),
               () -> this.client.setScreen(new ChinaHatSettingsScreen(this.host.screen()))));
            l.add(new Item("Big Head", "Module", (c, x, y, w, h, a, t) -> GuiStyle.sidebarIcon(c, 10, x + w / 2 - 14, y + h / 2 - 14, 28, a << 24 | accent()),
               () -> VoidCyanClient.isBigHeadEnabled, () -> this.setModule("Big Head", !VoidCyanClient.isBigHeadEnabled),
               () -> this.client.setScreen(new BigHeadSettingsScreen(this.host.screen()))));
         }
         case 3 -> {
            for (int i = 0; i < Cosmetics.WINGS.length; i++) {
               final int s = i;
               l.add(new Item(Cosmetics.WINGS[i], "Wings", (c, x, y, w, h, a, t) -> drawWings(c, s, x + w / 2, y + h / 2 - (int)(h * 0.12F), Math.min(w / 2 - 2, h - 8), 1.0F, a, t),
                  () -> Cosmetics.wingsEnabled && Cosmetics.wingStyle == s, () -> {
                     boolean on = Cosmetics.wingsEnabled && Cosmetics.wingStyle == s;
                     Cosmetics.wingsEnabled = !on;
                     Cosmetics.wingStyle = s;
                  }, null));
            }
         }
         case 4 -> {
            for (int i = 0; i < Cosmetics.COMPANIONS.length; i++) {
               final int s = i;
               boolean pet = CosmeticTextures.isPet(i);
               l.add(new Item(Cosmetics.COMPANIONS[i], pet ? "Pet" : "Companion", (c, x, y, w, h, a, t) -> {
                  if (pet) {
                     int sz = Math.min(w, h) - 2;
                     c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.petIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
                  } else {
                     drawCompanion(c, s, x + w / 2, y + h / 2, a, t);
                  }
               },
                  () -> Cosmetics.companionEnabled && Cosmetics.companionStyle == s, () -> {
                     boolean on = Cosmetics.companionEnabled && Cosmetics.companionStyle == s;
                     Cosmetics.companionEnabled = !on;
                     Cosmetics.companionStyle = s;
                  }, pet ? () -> this.client.setScreen(new PetSettingsScreen(this.host.screen())) : null));
            }
         }
         case 5 -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.ForceAura.STYLES.length; i++) {
               if (!com.voidcyan.client.cosmetic.ForceAura.listed(i)) continue;
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.ForceAura.STYLES[i], com.voidcyan.client.cosmetic.ForceAura.KINDS[i],
                  (c, x, y, w, h, a, t) -> drawForce(c, s, x, y, w, h, a, t), () -> Cosmetics.forceEnabled && Cosmetics.forceStyle == s, () -> {
                     boolean on = Cosmetics.forceEnabled && Cosmetics.forceStyle == s;
                     Cosmetics.forceEnabled = !on;
                     Cosmetics.forceStyle = s;
                  }, () -> this.client.setScreen(new ForceAuraSettingsScreen(this.host.screen()))));
            }
            for (int i : new int[]{Cosmetics.AURA_WIND, Cosmetics.AURA_ENDER}) {
               final int s = i;
               l.add(new Item(Cosmetics.AURAS[i] + " Aura", i == Cosmetics.AURA_WIND ? "Swirling gusts" : "Ender motes", (c, x, y, w, h, a, t) -> drawAura(c, s, x, y, w, h, a, t),
                  () -> Cosmetics.auraEnabled && Cosmetics.auraStyle == s, () -> {
                     boolean on = Cosmetics.auraEnabled && Cosmetics.auraStyle == s;
                     Cosmetics.auraEnabled = !on;
                     Cosmetics.auraStyle = s;
                  }, null));
            }
            for (int i = 0; i < EffectStyles.CIRCLES.length; i++) {
               final int s = i;
               l.add(new Item(EffectStyles.CIRCLES[i].name(), "Ground circle", (c, x, y, w, h, a, t) -> drawSpin(c, EffectStyles.circle(s).texture(), x + w / 2, y + h / 2, Math.min(w, h) - 8, a, t, 1.0F),
                  () -> VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.playerEffectGround && VoidCyanClient.playerEffectStyle == s, () -> {
                     boolean on = VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.playerEffectGround && VoidCyanClient.playerEffectStyle == s;
                     VoidCyanClient.playerEffectStyle = s;
                     VoidCyanClient.playerEffectGround = !on;
                     if (!on) this.setModule("Player Effect", true);
                  }, () -> this.client.setScreen(new GroundCircleSettingsScreen(this.host.screen()))));
            }
            for (int i = 0; i < EffectStyles.jumpCount(); i++) {
               final int s = i;
               l.add(new Item(EffectStyles.jump(s).name(), "Jump rings", (c, x, y, w, h, a, t) -> drawJump(c, s, x + w / 2, y + h / 2, Math.min(w, h) - 8, a, t),
                  () -> VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.jumpEffectEnabled && VoidCyanClient.jumpEffectStyle == s, () -> {
                     boolean on = VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.jumpEffectEnabled && VoidCyanClient.jumpEffectStyle == s;
                     VoidCyanClient.jumpEffectStyle = s;
                     VoidCyanClient.jumpEffectEnabled = !on;
                     if (!on) this.setModule("Player Effect", true);
                  }, () -> this.client.setScreen(new JumpEffectSettingsScreen(this.host.screen()))));
            }
            l.add(new Item("Player Trail", "Module", (c, x, y, w, h, a, t) -> drawTrail(c, x, y, w, h, a, t),
               () -> VoidCyanClient.isPlayerTrailEnabled, () -> this.setModule("Player Trail", !VoidCyanClient.isPlayerTrailEnabled),
               () -> this.client.setScreen(new PlayerTrailSettingsScreen(this.host.screen()))));
            l.add(new Item("Totem Trace", "Module", (c, x, y, w, h, a, t) -> drawGlow(c, x + w / 2, y + h / 2, 30, a, 0xFFD24A),
               () -> VoidCyanClient.isTotemTraceEnabled, () -> this.setModule("Totem Trace", !VoidCyanClient.isTotemTraceEnabled),
               () -> this.client.setScreen(new TotemTraceSettingsScreen(this.host.screen()))));
         }
         case 6 -> {
            l.add(new Item("Player Model", "Custom .obj", (c, x, y, w, h, a, t) -> GuiStyle.sidebarIcon(c, 10, x + w / 2 - 14, y + h / 2 - 14, 28, a << 24 | accent()),
               () -> VoidCyanClient.isPlayerModelEnabled, () -> this.setModule("Player Model", !VoidCyanClient.isPlayerModelEnabled), null));
            l.add(new Item("Player Shader", "Module", (c, x, y, w, h, a, t) -> drawGlow(c, x + w / 2, y + h / 2, 34, a, accent()),
               () -> VoidCyanClient.isPlayerShaderEnabled, () -> this.setModule("Player Shader", !VoidCyanClient.isPlayerShaderEnabled),
               () -> this.client.setScreen(new PlayerShaderSettingsScreen(this.host.screen()))));
            l.add(new Item("Hit Color", "Module", (c, x, y, w, h, a, t) -> drawGlow(c, x + w / 2, y + h / 2, 34, a, 0xFF3040),
               () -> VoidCyanClient.isHitColorEnabled, () -> this.setModule("Hit Color", !VoidCyanClient.isHitColorEnabled),
               () -> this.client.setScreen(new HitColorSettingsScreen(this.host.screen()))));
            l.add(new Item("Hit Marker", "Module", (c, x, y, w, h, a, t) -> GuiStyle.textCentered(c, tr(), "❤", x + w / 2, y + h / 2 - 4, a << 24 | 0xFF4060),
               () -> VoidCyanClient.isDamageHeartsEnabled, () -> this.setModule("Hit Marker", !VoidCyanClient.isDamageHeartsEnabled),
               () -> this.client.setScreen(new DamageHeartsSettingsScreen(this.host.screen()))));
         }
         case 7 -> {
            // Drugs: sunflower theme, meadow and the trippy screen stack; picking any of them turns Drugs on. Skies are their own module.
            Runnable drugsSettings = () -> this.client.setScreen(new DrugsSettingsScreen(this.host.screen()));
            Runnable skySettings = () -> this.client.setScreen(new CustomSkySettingsScreen(this.host.screen()));
            for (int i = 1; i < Drugs.THEMES.length; i++) {
               final int t = i;
               l.add(new Item(Drugs.THEMES[i], "Drugs theme", (c, x, y, w, h, a, tm) -> drawThemeIcon(c, 6 + t, x, y, w, h, a, tm),
                  () -> Drugs.enabled && Drugs.theme == t, () -> {
                     boolean on = Drugs.enabled && Drugs.theme == t;
                     Drugs.theme = on ? 0 : t;
                     if (!on) Drugs.enabled = true;
                  }, drugsSettings));
            }
            l.add(new Item("Trippy Screen", "Drugs", (c, x, y, w, h, a, tm) -> {
               // Rainbow strips sliding sideways
               int n = 12;
               for (int k = 0; k < n; k++) {
                  int x0 = x + k * w / n, x1 = x + (k + 1) * w / n;
                  float hue = k / (float)n + tm * 0.25F;
                  c.fillGradient(x0, y, x1, y + h, (int)(a * 0.85F) << 24 | Drugs.hue(hue), (int)(a * 0.85F) << 24 | Drugs.hue(hue + 0.35F));
               }
            }, () -> Drugs.enabled && Drugs.trippy(), () -> {
               boolean on = Drugs.enabled && Drugs.trippy();
               Drugs.setTrippy(!on);
               if (!on) Drugs.enabled = true;
            }, drugsSettings));
            l.add(new Item("Flower Field", "Drugs meadow", (c, x, y, w, h, a, tm) -> drawMeadow(c, x, y, w, h, a, tm),
               () -> Drugs.enabled && FlowerField.enabled, () -> {
                  boolean on = Drugs.enabled && FlowerField.enabled;
                  if (on) FlowerField.setEnabled(false);
                  else {
                     Drugs.enabled = true;
                     FlowerField.setEnabled(true);
                  }
               }, drugsSettings));
            for (int i = 0; i < CustomSky.SKIES.length; i++) {
               final int sk = i;
               l.add(new Item(CustomSky.SKIES[i] + " Sky", "Custom Sky", (c, x, y, w, h, a, tm) -> {
                  // Slowly sweeps back and forth across the sky's panorama (keeping the card's aspect)
                  int rw = Math.min(96, Math.max(8, 48 * w / Math.max(1, h)));
                  int pan = Math.round(((float)Math.sin(tm * 0.25F) * 0.5F + 0.5F) * (96 - rw));
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CustomSky.preview(sk), x, y, pan, 0, w, h, rw, 48, 96, 48, a << 24 | 0xFFFFFF);
               }, () -> CustomSky.enabled && CustomSky.sky == sk, () -> {
                  boolean on = CustomSky.enabled && CustomSky.sky == sk;
                  CustomSky.sky = sk;
                  CustomSky.enabled = !on;
               }, skySettings));
            }
            String[] types = com.voidcyan.client.module.WorldEnvironment.TYPES;
            for (int i = 0; i < types.length; i++) {
               final int s = i;
               l.add(new Item(types[i], "Weather", (c, x, y, w, h, a, t) -> drawEnv(c, s, x, y, w, h, a, t),
                  () -> VoidCyanClient.isWorldEnvEnabled && VoidCyanClient.worldEnvType == s, () -> {
                     boolean on = VoidCyanClient.isWorldEnvEnabled && VoidCyanClient.worldEnvType == s;
                     VoidCyanClient.worldEnvType = s;
                     this.setModule("World Environment", !on);
                  }, () -> this.client.setScreen(new WorldEnvironmentSettingsScreen(this.host.screen()))));
            }
         }
         case CAT_ANGEL -> {
            for (int i : Cosmetics.ANGEL_HALOS) {
               final int s = i;
               l.add(new Item(Cosmetics.haloName(i), "Halo", (c, x, y, w, h, a, t) -> drawHalo(c, s, x + w / 2, y + h / 2, Math.min(w, h) - 8, a, t),
                  () -> Cosmetics.haloEnabled && Cosmetics.haloStyle == s, () -> {
                     boolean on = Cosmetics.haloEnabled && Cosmetics.haloStyle == s;
                     Cosmetics.haloEnabled = !on;
                     Cosmetics.haloStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.ANGEL_WINGS) {
               final int s = i;
               l.add(new Item(Cosmetics.WINGS[i] + " Wings", "Angel wings", (c, x, y, w, h, a, t) -> drawWings(c, s, x + w / 2, y + h / 2 - (int)(h * 0.12F), Math.min(w / 2 - 2, h - 8), 1.0F, a, t),
                  () -> Cosmetics.wingsEnabled && Cosmetics.wingStyle == s, () -> {
                     boolean on = Cosmetics.wingsEnabled && Cosmetics.wingStyle == s;
                     Cosmetics.wingsEnabled = !on;
                     Cosmetics.wingStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.ANGEL_CAPES) {
               final int s = i;
               l.add(new Item(Cosmetics.CAPES[i] + " Cape", "Angel cape", (c, x, y, w, h, a, t) -> drawCape(c, s, x, y, w, h, a),
                  () -> Cosmetics.capeEnabled && Cosmetics.capeStyle == s, () -> {
                     boolean on = Cosmetics.capeEnabled && Cosmetics.capeStyle == s;
                     Cosmetics.capeEnabled = !on;
                     Cosmetics.capeStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.ANGEL_AURAS) {
               final int s = i;
               l.add(new Item(Cosmetics.AURAS[i] + " Aura", "Angel aura", (c, x, y, w, h, a, t) -> drawAura(c, s, x, y, w, h, a, t),
                  () -> Cosmetics.auraEnabled && Cosmetics.auraStyle == s, () -> {
                     boolean on = Cosmetics.auraEnabled && Cosmetics.auraStyle == s;
                     Cosmetics.auraEnabled = !on;
                     Cosmetics.auraStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.ANGEL_BACKS) {
               final int s = i;
               l.add(new Item(Cosmetics.BACKS[i], "Back", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.backIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.backEnabled && Cosmetics.backStyle == s, () -> {
                  boolean on = Cosmetics.backEnabled && Cosmetics.backStyle == s;
                  Cosmetics.backEnabled = !on;
                  Cosmetics.backStyle = s;
               }, null));
            }
         }
         case CAT_HELMETS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.ArmorParts.HELMETS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.ArmorParts.HELMETS[i], "Helmet", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.helmetIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.helmetEnabled && Cosmetics.helmetStyle == s, () -> {
                  boolean on = Cosmetics.helmetEnabled && Cosmetics.helmetStyle == s;
                  Cosmetics.helmetEnabled = !on;
                  Cosmetics.helmetStyle = s;
               }, null));
            }
         }
         case CAT_CHESTS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.ArmorParts.CHESTS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.ArmorParts.CHESTS[i], "Chestplate", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.chestIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.chestEnabled && Cosmetics.chestStyle == s, () -> {
                  boolean on = Cosmetics.chestEnabled && Cosmetics.chestStyle == s;
                  Cosmetics.chestEnabled = !on;
                  Cosmetics.chestStyle = s;
               }, null));
            }
         }
         case CAT_LEGS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.ArmorParts.LEGGINGS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.ArmorParts.LEGGINGS[i], "Leggings", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.legsIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.legsEnabled && Cosmetics.legsStyle == s, () -> {
                  boolean on = Cosmetics.legsEnabled && Cosmetics.legsStyle == s;
                  Cosmetics.legsEnabled = !on;
                  Cosmetics.legsStyle = s;
               }, null));
            }
         }
         case CAT_SETS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.SetParts.SETS.length; i++) l.add(setItem(i));
         }
         case CAT_ANIME -> {
            for (int i : com.voidcyan.client.cosmetic.SetParts.ANIME_SETS) l.add(setItem(i));
            for (int[] p : THEME_ANIME) l.add(this.pieceItem(p[0], p[1]));
         }
         case CAT_MYSETS -> {
            l.add(new Item("Save Outfit", "Pieces, colors & settings", (c, x, y, w, h, a, t) -> drawPlus(c, x, y, w, h, a), () -> false, this::saveOutfit, null));
            for (com.voidcyan.client.cosmetic.SavedSets.Saved sv : com.voidcyan.client.cosmetic.SavedSets.LIST) {
               int n = com.voidcyan.client.cosmetic.Outfit.pieces(sv.outfit);
               l.add(new Item(sv.name, n + (n == 1 ? " piece" : " pieces") + (sv.hasLook() ? " + settings" : ""), (c, x, y, w, h, a, t) -> drawOutfit(c, sv.outfit, x, y, w, h, a, t),
                  () -> com.voidcyan.client.cosmetic.SavedSets.worn(sv), () -> com.voidcyan.client.cosmetic.SavedSets.toggle(sv), () -> com.voidcyan.client.cosmetic.Transform.toggle(com.voidcyan.client.cosmetic.Transform.savedTarget(sv), false)));
            }
         }
         case CAT_WORLD -> {
            for (int[] p : THEME_WORLD) {
               String sub = p[0] != com.voidcyan.client.cosmetic.Outfit.CAPE ? null : p[1] < 57 ? "Flag cape" : p[1] == 61 ? "Pattern cape" : "Faith cape";
               l.add(this.pieceItem(p[0], p[1], sub));
            }
         }
         case CAT_SPACE, CAT_SPOOKY, CAT_FAIRY -> {
            if (this.cat == CAT_SPOOKY) for (int i : com.voidcyan.client.cosmetic.SetParts.SPOOKY_SETS) l.add(setItem(i));
            for (int[] p : this.cat == CAT_SPACE ? THEME_SPACE : this.cat == CAT_SPOOKY ? THEME_SPOOKY : THEME_FAIRY) l.add(this.pieceItem(p[0], p[1]));
         }
         case CAT_SCHOOL -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.SchoolPacks.PACKS.length; i++) {
               final int s = i;
               com.voidcyan.client.cosmetic.SchoolPacks.Pack pack = com.voidcyan.client.cosmetic.SchoolPacks.PACKS[i];
               l.add(new Item(pack.name(), pack.sub(), (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.packIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> com.voidcyan.client.cosmetic.SchoolPacks.worn(pack), () -> com.voidcyan.client.cosmetic.SchoolPacks.toggle(pack), null));
            }
         }
         case CAT_HANDS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.LimbParts.HANDS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.LimbParts.HANDS[i], i == 2 || i == 3 ? "Right hand" : "Both hands", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.handIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.handsEnabled && Cosmetics.handsStyle == s, () -> {
                  boolean on = Cosmetics.handsEnabled && Cosmetics.handsStyle == s;
                  Cosmetics.handsEnabled = !on;
                  Cosmetics.handsStyle = s;
               }, null));
            }
         }
         case CAT_BOOTS -> {
            for (int i = 0; i < com.voidcyan.client.cosmetic.LimbParts.BOOTS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.LimbParts.BOOTS[i], "Boots", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.bootIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.bootsEnabled && Cosmetics.bootsStyle == s, () -> {
                  boolean on = Cosmetics.bootsEnabled && Cosmetics.bootsStyle == s;
                  Cosmetics.bootsEnabled = !on;
                  Cosmetics.bootsStyle = s;
               }, null));
            }
         }
         case CAT_BACK -> {
            for (int i = 0; i < Cosmetics.BACKS.length; i++) {
               final int s = i;
               l.add(new Item(Cosmetics.BACKS[i], "Back", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 2;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.backIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.backEnabled && Cosmetics.backStyle == s, () -> {
                  boolean on = Cosmetics.backEnabled && Cosmetics.backStyle == s;
                  Cosmetics.backEnabled = !on;
                  Cosmetics.backStyle = s;
               }, null));
            }
            l.add(new Item("Nine Tails", "Kitsune tails", (c, x, y, w, h, a, t) -> {
               int sz = Math.min(w, h) - 2;
               c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.nineTailsIcon(), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
            }, () -> Cosmetics.tailEnabled && Cosmetics.tailStyle == Cosmetics.TAIL_NINE, () -> {
               boolean on = Cosmetics.tailEnabled && Cosmetics.tailStyle == Cosmetics.TAIL_NINE;
               Cosmetics.tailEnabled = !on;
               Cosmetics.tailStyle = Cosmetics.TAIL_NINE;
            }, null));
         }
         case CAT_DEMON -> {
            for (int i = 0; i < Cosmetics.HORNS.length; i++) l.add(this.hornItem(i));
            for (int i = 0; i < Cosmetics.TAIL_NINE; i++) {
               final int s = i;
               l.add(new Item(Cosmetics.TAILS[i] + " Tail", "Demon tail", (c, x, y, w, h, a, t) -> {
                  int sz = Math.min(w, h) - 6;
                  c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.tailIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
               }, () -> Cosmetics.tailEnabled && Cosmetics.tailStyle == s, () -> {
                  boolean on = Cosmetics.tailEnabled && Cosmetics.tailStyle == s;
                  Cosmetics.tailEnabled = !on;
                  Cosmetics.tailStyle = s;
               }, null));
            }
            for (int i : Cosmetics.DEMON_AURAS) {
               final int s = i;
               l.add(new Item(Cosmetics.AURAS[i] + " Aura", "Demon aura", (c, x, y, w, h, a, t) -> drawAura(c, s, x, y, w, h, a, t),
                  () -> Cosmetics.auraEnabled && Cosmetics.auraStyle == s, () -> {
                     boolean on = Cosmetics.auraEnabled && Cosmetics.auraStyle == s;
                     Cosmetics.auraEnabled = !on;
                     Cosmetics.auraStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.DEMON_CAPES) {
               final int s = i;
               l.add(new Item(Cosmetics.CAPES[i], "Demon cape", (c, x, y, w, h, a, t) -> drawCape(c, s, x, y, w, h, a),
                  () -> Cosmetics.capeEnabled && Cosmetics.capeStyle == s, () -> {
                     boolean on = Cosmetics.capeEnabled && Cosmetics.capeStyle == s;
                     Cosmetics.capeEnabled = !on;
                     Cosmetics.capeStyle = s;
                  }, null));
            }
            for (int i : Cosmetics.DEMON_WINGS) {
               final int s = i;
               l.add(new Item(Cosmetics.WINGS[i] + " Wings", "Demon wings", (c, x, y, w, h, a, t) -> drawWings(c, s, x + w / 2, y + h / 2 - (int)(h * 0.12F), Math.min(w / 2 - 2, h - 8), 1.0F, a, t),
                  () -> Cosmetics.wingsEnabled && Cosmetics.wingStyle == s, () -> {
                     boolean on = Cosmetics.wingsEnabled && Cosmetics.wingStyle == s;
                     Cosmetics.wingsEnabled = !on;
                     Cosmetics.wingStyle = s;
                  }, null));
            }
            final int dh = Cosmetics.HALO_DEMON;
            l.add(new Item("Demon Halo", "Halo", (c, x, y, w, h, a, t) -> drawHalo(c, dh, x + w / 2, y + h / 2, Math.min(w, h) - 10, a, t),
               () -> Cosmetics.haloEnabled && Cosmetics.haloStyle == dh, () -> {
                  boolean on = Cosmetics.haloEnabled && Cosmetics.haloStyle == dh;
                  Cosmetics.haloEnabled = !on;
                  Cosmetics.haloStyle = dh;
               }, null));
         }
         case CAT_KILL -> {
            Runnable killSettings = () -> this.client.setScreen(new KillEffectsSettingsScreen(this.host.screen()));
            for (int i = 0; i < KillEffects.EFFECTS.length; i++) {
               final int k = i;
               l.add(new Item(KillEffects.EFFECTS[i], "Kill effect", (c, x, y, w, h, a, t) -> drawKillIcon(c, k, x, y, w, h, a, t),
                  () -> KillEffects.enabled && KillEffects.effect == k, () -> {
                     boolean on = KillEffects.enabled && KillEffects.effect == k;
                     KillEffects.effect = k;
                     this.setModule("Kill Effects", !on);
                  }, killSettings));
            }
         }
         case CAT_ANIM -> {
            l.add(new Item("None", "Vanilla moves", (c, x, y, w, h, a, t) -> GuiStyle.textCentered(c, tr(), "—", x + w / 2, y + h / 2 - 4, a << 24 | 0x888888),
               () -> !com.voidcyan.client.cosmetic.Animations.enabled, () -> com.voidcyan.client.cosmetic.Animations.enabled = false, null));
            for (int i = 0; i < com.voidcyan.client.cosmetic.Animations.PACKS.length; i++) {
               final int s = i;
               l.add(new Item(com.voidcyan.client.cosmetic.Animations.PACKS[i], com.voidcyan.client.cosmetic.Animations.SUBS[i], (c, x, y, w, h, a, t) -> drawAnimIcon(c, s, x, y, w, h, a, t),
                  () -> com.voidcyan.client.cosmetic.Animations.enabled && com.voidcyan.client.cosmetic.Animations.pack == s, () -> {
                     boolean on = com.voidcyan.client.cosmetic.Animations.enabled && com.voidcyan.client.cosmetic.Animations.pack == s;
                     com.voidcyan.client.cosmetic.Animations.enabled = !on;
                     com.voidcyan.client.cosmetic.Animations.pack = s;
                  }, null));
            }
         }
         default -> {
         }
      }
      // Right-click (or the gear) on a card: pick its colors
      String kind = this.cat < RECOLOR_KINDS.length ? RECOLOR_KINDS[this.cat] : null;
      if (kind != null) {
         int n = Math.min(l.size(), switch (kind) {
            case com.voidcyan.client.cosmetic.Tints.HAT -> Cosmetics.HATS.length;
            case com.voidcyan.client.cosmetic.Tints.WINGS -> Cosmetics.WINGS.length;
            case com.voidcyan.client.cosmetic.Tints.PET -> Cosmetics.COMPANIONS.length;
            case com.voidcyan.client.cosmetic.Tints.BACK -> Cosmetics.BACKS.length;
            case com.voidcyan.client.cosmetic.Tints.HELMET -> com.voidcyan.client.cosmetic.ArmorParts.HELMETS.length;
            case com.voidcyan.client.cosmetic.Tints.CHEST -> com.voidcyan.client.cosmetic.ArmorParts.CHESTS.length;
            case com.voidcyan.client.cosmetic.Tints.LEGS -> com.voidcyan.client.cosmetic.ArmorParts.LEGGINGS.length;
            case com.voidcyan.client.cosmetic.Tints.HANDS -> com.voidcyan.client.cosmetic.LimbParts.HANDS.length;
            default -> com.voidcyan.client.cosmetic.LimbParts.BOOTS.length;
         });
         for (int i = 0; i < n; i++) {
            if (kind.equals(com.voidcyan.client.cosmetic.Tints.PET) && !CosmeticTextures.isPet(i)) continue;
            Item it = l.get(i);
            final int s = i;
            l.set(i, new Item(it.name(), it.sub(), it.art(), it.worn(), it.click(), () -> {
               // Put it on too, so the stage shows the new colors
               if (!it.worn().getAsBoolean()) it.click().run();
               this.recolor = new Recolor(kind, s, it.name(), it.art());
            }));
         }
      }
      this.items = l;
      this.itemsCat = this.cat;
      return l;
   }

   private void selectCat(int c) {
      this.recolor = null;
      this.emotePicker = false;
      if (this.cat == c) return;
      this.cat = c;
      this.groupSub[groupOf(c)] = c;
      this.gridScroll = 0.0F;
      this.gridScrollTarget = 0.0F;
      this.items = null;
   }

   private static int accent() {
      return Cosmetics.accent();
   }

   // ---- rendering ----

   public void render(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, float alpha) {
      if (this.uiTestNoMouse) {
         mouseX = -10000;
         mouseY = -10000;
      }
      this.hits.clear();
      this.rightHits.clear();
      this.sliderHits.clear();
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      float time = (float)((now / 1.0E9) % 3600.0);
      int a = (int)(alpha * 255.0F);
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;

      // Counter next to the title.
      String count = Cosmetics.equippedCount() + " equipped";
      int cw = tr().getWidth(count) + 14;
      GuiStyle.roundedRect(c, x + w - cw, y - 22, cw, 16, 8, (int)(a * 0.25F) << 24 | primary);
      GuiStyle.textCentered(c, tr(), count, x + w - cw / 2, y - 18, a << 24 | 0xFFFFFF);

      int barH = 30;
      int bodyBottom = bottom - barH - 8;
      int catW = 88;
      this.stageW = Math.max(140, Math.min(220, (int)(w * 0.3F)));
      this.stageX = x + w - this.stageW;
      this.stageY = y;
      this.stageH = bodyBottom - y;

      // Groups on the left; a group with several categories shows them as tabs over the grid
      GuiStyle.roundedRect(c, x, y, catW, bodyBottom - y, 8, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x110D18));
      GuiStyle.roundedOutline(c, x, y, catW, bodyBottom - y, 8, (int)(a * 0.18F) << 24 | primary);
      int group = groupOf(this.cat);
      int rowH = Math.max(15, Math.min(24, (bodyBottom - y - 12) / GROUPS.length));
      int cy0 = y + 6;
      float target = cy0 + group * rowH;
      if (this.catAnimY < 0.0F) this.catAnimY = target;
      this.catAnimY += (target - this.catAnimY) * (1.0F - (float)Math.exp(-dt * 16.0F));
      GuiStyle.roundedRect(c, x + 4, Math.round(this.catAnimY), catW - 8, rowH - 2, 6, (int)(a * 0.85F) << 24 | primary);
      for (int i = 0; i < GROUPS.length; i++) {
         int ry = cy0 + i * rowH;
         boolean sel = i == group;
         boolean hov = !sel && GuiStyle.inRect(mouseX, mouseY, x + 4, ry, catW - 8, rowH - 2);
         if (hov) GuiStyle.roundedRect(c, x + 4, ry, catW - 8, rowH - 2, 6, (int)(a * 0.08F) << 24 | 0xFFFFFF);
         int col = sel ? a << 24 | 0xFFFFFF : (int)(a * (hov ? 0.95F : 0.65F)) << 24 | 0xFFFFFF;
         GuiStyle.sidebarIcon(c, GROUP_ICONS[i], x + 10, ry + (rowH - 12) / 2, 10, col);
         GuiStyle.text(c, tr(), GROUPS[i], x + 25, ry + (rowH - 10) / 2, col);
         final int g = i;
         this.hits.add(new Hit(x + 4, ry, catW - 8, rowH - 2, () -> this.selectCat(this.groupSub[g])));
      }

      // Middle: the group's tabs (or its title), a line about the category, then the content
      this.gridX = x + catW + 10;
      // The Emotes tab has its own preview beside the wheel, so it gets the stage's width too
      boolean ownStage = this.cat == CAT_EMOTES && this.recolor == null;
      this.gridW = (ownStage ? x + w : this.stageX - 10) - this.gridX;
      int[] tabs = GROUP_CATS[group];
      int ty = y;
      if (tabs.length > 1) {
         int tx = this.gridX;
         for (int k : tabs) {
            int tw = Math.round(tr().getWidth(CATS[k]) * 0.85F) + 12;
            if (tx > this.gridX && tx + tw > this.gridX + this.gridW) {
               tx = this.gridX;
               ty += 16;
            }
            boolean sel = k == this.cat;
            boolean hov = !sel && GuiStyle.inRect(mouseX, mouseY, tx, ty, tw, 14);
            GuiStyle.roundedRect(c, tx, ty, tw, 14, 7, sel ? (int)(a * 0.9F) << 24 | primary : (int)(a * (hov ? 0.3F : 0.12F)) << 24 | 0xFFFFFF);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(tx + tw / 2.0F, ty + 3.5F);
            c.getMatrices().scale(0.85F, 0.85F);
            GuiStyle.textCentered(c, tr(), CATS[k], 0, 0, sel || hov ? a << 24 | 0xFFFFFF : (int)(a * 0.7F) << 24 | 0xFFFFFF);
            c.getMatrices().popMatrix();
            final int kc = k;
            this.hits.add(new Hit(tx, ty, tw, 14, () -> this.selectCat(kc)));
            tx += tw + 4;
         }
         ty += 17;
      } else {
         GuiStyle.text(c, tr(), CATS[this.cat], this.gridX, y + 2, a << 24 | 0xFFFFFF);
         ty += 13;
      }
      boolean noticing = this.notice != null && System.currentTimeMillis() - this.noticeAt < 3500L;
      String desc = noticing ? this.notice : this.recolor != null ? "Click a color to change it, right-click it to put the original back" : CAT_DESC[this.cat];
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(this.gridX, ty);
      c.getMatrices().scale(0.75F, 0.75F);
      int dw = (int)((this.gridW - 6) / 0.75F);
      if (tr().getWidth(desc) > dw) desc = tr().trimToWidth(desc, dw - tr().getWidth("...")).stripTrailing() + "...";
      GuiStyle.text(c, tr(), desc, 0, 0, noticing ? a << 24 | primary : (int)(a * 0.5F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
      this.gridY = ty + 11;
      this.gridH = bodyBottom - this.gridY;
      c.enableScissor(this.gridX - 2, this.gridY, this.gridX + this.gridW + 2, bodyBottom);
      if (this.recolor != null) this.renderRecolor(c, mouseX, mouseY, a, primary, time);
      else if (this.cat == 1) this.renderCapeMaker(c, mouseX, mouseY, a, primary);
      else if (this.cat == CAT_SETTINGS) this.renderSettings(c, mouseX, mouseY, a, primary);
      else if (this.cat == CAT_EMOTES) this.renderEmotes(c, mouseX, mouseY, a, primary, dt);
      else this.renderGrid(c, mouseX, mouseY, a, primary, time, dt);
      c.disableScissor();

      if (!ownStage) this.renderStage(c, mouseX, mouseY, a, primary, time, dt);
      this.renderWearing(c, x, bottom - barH, w, barH, mouseX, mouseY, a, primary);
   }

   private void renderGrid(DrawContext c, int mouseX, int mouseY, int a, int primary, float time, float dt) {
      List<Item> list = this.items();
      int cols = Math.max(2, (this.gridW + 6) / 92);
      int cardW = (this.gridW - (cols - 1) * 6) / cols;
      int cardH = 96;
      int rows = (list.size() + cols - 1) / cols;
      this.gridMax = Math.max(0, rows * (cardH + 6) - 6 - this.gridH + 4);
      this.gridScrollTarget = Math.max(0, Math.min(this.gridMax, this.gridScrollTarget));
      this.gridScroll += (this.gridScrollTarget - this.gridScroll) * (1.0F - (float)Math.exp(-dt * 14.0F));
      boolean inGrid = GuiStyle.inRect(mouseX, mouseY, this.gridX, this.gridY, this.gridW, this.gridH);
      this.hoverPreview = -1;
      for (int i = 0; i < list.size(); i++) {
         Item it = list.get(i);
         int cx = this.gridX + i % cols * (cardW + 6);
         int cy = this.gridY + 2 + i / cols * (cardH + 6) - Math.round(this.gridScroll);
         if (cy + cardH < this.gridY || cy > this.gridY + this.gridH) continue;
         boolean hov = inGrid && GuiStyle.inRect(mouseX, mouseY, cx, cy, cardW, cardH);
         // Kill Effects cards are listed in effect order: hovering one previews it on the stage
         if (hov && (this.cat == CAT_KILL || this.cat == CAT_ANIM)) this.hoverPreview = i;
         int hi = Math.min(i, this.cardHover.length - 1);
         this.cardHover[hi] += ((hov ? 1.0F : 0.0F) - this.cardHover[hi]) * (1.0F - (float)Math.exp(-dt * 18.0F));
         float hv = this.cardHover[hi];
         boolean worn = it.worn().getAsBoolean();
         int lift = Math.round(hv * 2.0F);
         int top = cy - lift;
         GuiStyle.roundedRect(c, cx, top, cardW, cardH, 8, (int)(a * (0.55F + hv * 0.1F)) << 24 | GuiStyle.pal(0x16111F));
         GuiStyle.roundedOutline(c, cx, top, cardW, cardH, 8, worn ? a << 24 | primary : (int)(a * (0.14F + hv * 0.3F)) << 24 | (hov ? primary : 0xFFFFFF));
         if (worn) GuiStyle.roundedOutline(c, cx - 1, top - 1, cardW + 2, cardH + 2, 9, (int)(a * 0.35F) << 24 | primary);
         // Preview area
         int px = cx + 5, py = top + 5, pw = cardW - 10, ph = 58;
         GuiStyle.roundedRect(c, px, py, pw, ph, 6, (int)(a * 0.6F) << 24 | GuiStyle.pal(0x0B0810));
         c.enableScissor(Math.max(px, this.gridX), Math.max(py, this.gridY), px + pw, Math.min(py + ph, this.gridY + this.gridH));
         it.art().draw(c, px, py, pw, ph, a, time);
         c.disableScissor();
         // Name + state
         com.voidcyan.client.cosmetic.SavedSets.Saved sv = this.cat == CAT_MYSETS && i >= 1 && i - 1 < com.voidcyan.client.cosmetic.SavedSets.LIST.size() ? com.voidcyan.client.cosmetic.SavedSets.LIST.get(i - 1) : null;
         boolean renaming = sv != null && sv.id == this.renamingId;
         if (renaming) {
            // Typing its name: the field, a blinking cursor (the whole name is picked until you type)
            String nm = sv.name;
            int nw = Math.min(cardW - 12, tr().getWidth(nm) + 2);
            GuiStyle.roundedRect(c, cx + 4, top + 66, cardW - 8, 12, 3, (int)(a * 0.5F) << 24 | 0x000000);
            if (this.renameFresh && !nm.isEmpty()) c.fill(cx + 5, top + 67, cx + 6 + nw, top + 77, (int)(a * 0.6F) << 24 | primary);
            String shown = tr().trimToWidth(nm, cardW - 14) + ((System.currentTimeMillis() / 500L) % 2L == 0L && !this.renameFresh ? "_" : "");
            GuiStyle.text(c, tr(), shown, cx + 6, top + 68, a << 24 | 0xFFFFFF);
         } else {
            GuiStyle.text(c, tr(), tr().trimToWidth(sv != null ? sv.name : it.name(), cardW - 12), cx + 6, top + 68, a << 24 | 0xFFFFFF);
         }
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx + 6, top + 80);
         c.getMatrices().scale(0.75F, 0.75F);
         String state = renaming ? "Type a name, Enter to save" : worn ? "Equipped" : hov ? sv != null ? "Click to load" : "Click to equip" : it.sub();
         GuiStyle.text(c, tr(), state, 0, 0, worn || renaming ? a << 24 | primary : (int)(a * 0.5F) << 24 | 0xFFFFFF);
         c.getMatrices().popMatrix();
         if (sv != null) {
            int bx = cx + 6, by = top + 8;
            boolean hr = inGrid && GuiStyle.inRect(mouseX, mouseY, bx - 2, by - 2, 14, 14);
            boolean hd = inGrid && GuiStyle.inRect(mouseX, mouseY, bx + 14, by - 2, 14, 14);
            boolean armed = this.deleteArm == sv.id;
            boolean ho = inGrid && GuiStyle.inRect(mouseX, mouseY, bx + 26, by - 2, 14, 14);
            boolean oArmed = this.overArm == sv.id;
            if (hov || armed || oArmed) {
               // Save over: what you have on now replaces this outfit
               GuiStyle.roundedRect(c, bx + 26, by - 2, 14, 14, 4, (int)(a * (oArmed || ho ? 0.9F : 0.55F)) << 24 | (oArmed ? 0xE0A030 : ho ? primary : 0x000000));
               GuiStyle.textCentered(c, tr(), "↻", bx + 33, by + 1, a << 24 | 0xFFFFFF);
               GuiStyle.roundedRect(c, bx - 2, by - 2, 14, 14, 4, (int)(a * (hr ? 0.9F : 0.55F)) << 24 | (hr ? primary : 0x000000));
               GuiStyle.sidebarIcon(c, VcIcons.NOTES, bx, by, 10, a << 24 | 0xFFFFFF);
               GuiStyle.roundedRect(c, bx + 12, by - 2, 14, 14, 4, (int)(a * (armed || hd ? 0.9F : 0.55F)) << 24 | (armed ? 0xE04848 : hd ? primary : 0x000000));
               GuiStyle.textCentered(c, tr(), "x", bx + 19, by + 1, a << 24 | 0xFFFFFF);
            }
            if (cy >= this.gridY - cardH && cy <= this.gridY + this.gridH && by - 2 >= this.gridY) {
               this.hits.add(new Hit(bx - 2, by - 2, 14, 14, () -> this.startRename(sv)));
               this.hits.add(new Hit(bx + 12, by - 2, 14, 14, () -> this.deleteClick(sv)));
               this.hits.add(new Hit(bx + 26, by - 2, 14, 14, () -> this.overwriteClick(sv)));
            }
         }
         if (worn) {
            GuiStyle.roundedRect(c, cx + cardW - 16, top + 70, 10, 10, 5, a << 24 | primary);
            GuiStyle.textCentered(c, tr(), "✔", cx + cardW - 11, top + 71, a << 24 | 0xFFFFFF);
         }
         boolean visible = cy >= this.gridY - cardH && cy <= this.gridY + this.gridH;
         if (it.settings() != null) {
            int gx = cx + cardW - 18, gy = top + 8;
            boolean gh = inGrid && GuiStyle.inRect(mouseX, mouseY, gx - 2, gy - 2, 14, 14);
            if (hov || gh) {
               GuiStyle.roundedRect(c, gx - 2, gy - 2, 14, 14, 4, (int)(a * (gh ? 0.9F : 0.55F)) << 24 | (gh ? primary : 0x000000));
               GuiStyle.sidebarIcon(c, 3, gx, gy, 10, a << 24 | 0xFFFFFF);
            }
            if (visible) this.hits.add(new Hit(gx - 2, Math.max(gy - 2, this.gridY), 14, 14, it.settings()));
         }
         if (visible) {
            int hy = Math.max(top, this.gridY), hb = Math.min(top + cardH, this.gridY + this.gridH);
            if (hb > hy) {
               this.hits.add(new Hit(cx, hy, cardW, hb - hy, it.click()));
               if (it.settings() != null) this.rightHits.add(new Hit(cx, hy, cardW, hb - hy, it.settings()));
            }
         }
      }
      if (this.gridMax > 0) {
         int th = Math.max(20, this.gridH * this.gridH / (this.gridH + this.gridMax));
         int ty = this.gridY + Math.round((this.gridH - th) * (this.gridScroll / this.gridMax));
         GuiStyle.roundedRect(c, this.gridX + this.gridW - 2, ty, 3, th, 1, (int)(a * 0.5F) << 24 | primary);
      }
   }

   /** The colors page: every color group of the item, what it was and what it is now. */
   private void renderRecolor(DrawContext c, int mouseX, int mouseY, int a, int primary, float time) {
      Recolor r = this.recolor;
      int x = this.gridX, y = this.gridY + 2, w = this.gridW;
      int bw = tr().getWidth("‹ Back") + 12;
      boolean bh = GuiStyle.inRect(mouseX, mouseY, x, y, bw, 14);
      GuiStyle.roundedRect(c, x, y, bw, 14, 7, (int)(a * (bh ? 0.35F : 0.18F)) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(c, tr(), "‹ Back", x + bw / 2, y + 3, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(x, y, bw, 14, () -> this.recolor = null));
      String rs = "Reset all";
      int rw = tr().getWidth(rs) + 12;
      boolean rh = GuiStyle.inRect(mouseX, mouseY, x + w - rw, y, rw, 14);
      GuiStyle.roundedRect(c, x + w - rw, y, rw, 14, 7, (int)(a * (rh ? 0.35F : 0.18F)) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(c, tr(), rs, x + w - rw / 2, y + 3, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(x + w - rw, y, rw, 14, () -> com.voidcyan.client.cosmetic.Tints.reset(r.kind(), r.style())));
      GuiStyle.text(c, tr(), tr().trimToWidth(r.name(), w - bw - rw - 12), x + bw + 6, y + 3, a << 24 | 0xFFFFFF);

      int top = y + 20;
      int ps = Math.max(48, Math.min(84, w / 3));
      GuiStyle.roundedRect(c, x, top, ps, ps, 6, (int)(a * 0.6F) << 24 | GuiStyle.pal(0x0B0810));
      r.art().draw(c, x, top, ps, ps, a, time);

      com.voidcyan.client.cosmetic.Tints.Palette p = com.voidcyan.client.cosmetic.Tints.palette(r.kind(), r.style());
      int n = Math.min(com.voidcyan.client.cosmetic.Tints.MAX, p.main().length);
      int lx = x + ps + 8, lw = w - ps - 8;
      if (n == 0) {
         GuiStyle.text(c, tr(), "No colors to change", lx, top + 4, (int)(a * 0.6F) << 24 | 0xFFFFFF);
         return;
      }
      int rowH = Math.max(14, Math.min(20, (this.gridH - 26) / n));
      for (int g = 0; g < n; g++) {
         int ry = top + g * rowH;
         int orig = p.main()[g], cur = com.voidcyan.client.cosmetic.Tints.picked(r.kind(), r.style(), g);
         boolean hov = GuiStyle.inRect(mouseX, mouseY, lx, ry, lw, rowH - 2);
         GuiStyle.roundedRect(c, lx, ry, lw, rowH - 2, 5, (int)(a * (hov ? 0.3F : 0.12F)) << 24 | (hov ? primary : 0xFFFFFF));
         int ty = ry + (rowH - 2 - 8) / 2;
         GuiStyle.text(c, tr(), "Color " + (g + 1), lx + 6, ty, (int)(a * (cur >= 0 ? 1.0F : 0.75F)) << 24 | 0xFFFFFF);
         int sw = Math.min(16, rowH - 6), sy = ry + (rowH - 2 - sw) / 2;
         int nx = lx + lw - sw - 5, ox = nx - sw - 14;
         GuiStyle.roundedRect(c, ox, sy, sw, sw, 3, a << 24 | orig);
         GuiStyle.textCentered(c, tr(), "→", ox + sw + 7, ty, (int)(a * 0.6F) << 24 | 0xFFFFFF);
         GuiStyle.roundedRect(c, nx, sy, sw, sw, 3, a << 24 | (cur >= 0 ? cur : orig));
         if (cur >= 0) GuiStyle.roundedOutline(c, nx - 1, sy - 1, sw + 2, sw + 2, 4, a << 24 | primary);
         final int group = g;
         this.hits.add(new Hit(lx, ry, lw, rowH - 2, () -> this.host.openColor(r.name() + " · Color " + (group + 1), cur >= 0 ? cur : orig, rgb -> {
            com.voidcyan.client.cosmetic.Tints.set(r.kind(), r.style(), group, rgb & 0xFFFFFF);
            VoidCyanClient.saveConfig();
         })));
         this.rightHits.add(new Hit(lx, ry, lw, rowH - 2, () -> {
            com.voidcyan.client.cosmetic.Tints.set(r.kind(), r.style(), group, -1);
            VoidCyanClient.saveConfig();
         }));
      }
   }

   /** Animation pack cards: a little figure doing the pack's walk (side view). */
   private static final float[][] ANIM_ICON = {
      // lean, front arm, back arm, arm swing, leg swing, hop, speed
      {0.45F, -1.3F, -1.3F, 0.1F, 0.9F, 0.0F, 9.0F}, {0.1F, 1.5F, 1.5F, 0.15F, 0.4F, 0.0F, 4.0F}, {0.0F, 0.0F, 0.0F, 0.6F, 0.5F, 0.6F, 5.0F},
      {-0.08F, 0.0F, 0.0F, 0.6F, 0.7F, 1.5F, 6.0F}, {0.3F, 2.9F, -0.7F, 0.0F, 0.9F, 0.0F, 9.0F}, {0.0F, 0.0F, 0.0F, 1.3F, 0.8F, 4.0F, 7.0F},
      {0.0F, 0.25F, 0.25F, 0.3F, 0.6F, 0.5F, 5.0F}, {0.45F, 0.3F, 0.3F, 0.15F, 0.3F, 0.0F, 3.0F}, {1.15F, 1.95F, -1.1F, 0.05F, 0.06F, 0.0F, 3.0F}};

   private static void drawAnimIcon(DrawContext c, int pack, int x, int y, int w, int h, int a, float t) {
      float[] p = ANIM_ICON[Math.max(0, Math.min(ANIM_ICON.length - 1, pack))];
      float ph = t * p[6];
      float sw = (float)Math.sin(ph);
      if (pack == 2) sw = Math.round(sw * 2.0F) / 2.0F;
      float s = h / 30.0F;
      // Fly: floats above the ground, bobbing, legs trailing out behind
      boolean fly = pack == com.voidcyan.client.cosmetic.Animations.FLY;
      float legBase = fly ? 0.15F - p[0] : 0.0F;
      float hipX = x + w / 2.0F - (fly ? 5.0F * s : 0.0F), hipY = y + h * 0.6F - Math.abs((float)Math.sin(ph)) * p[5] * s - (fly ? (5.0F + (float)Math.sin(ph) * 1.2F) * s : 0.0F);
      float shX = hipX + (float)Math.sin(p[0]) * 10.0F * s, shY = hipY - (float)Math.cos(p[0]) * 10.0F * s;
      int col = a << 24 | 0xFFFFFF, dim = (int)(a * 0.6F) << 24 | accent();
      int th = Math.max(2, Math.round(s * 1.6F));
      // Ground
      c.fill(x + 8, Math.round(y + h * 0.6F + 10.0F * s) + th, x + w - 8, Math.round(y + h * 0.6F + 10.0F * s) + th + 1, (int)(a * 0.25F) << 24 | 0xFFFFFF);
      limb(c, hipX, hipY, legBase - sw * p[4], 10.0F * s, th, dim);
      limb(c, shX, shY, p[2] - sw * p[3], 8.5F * s, th, dim);
      line(c, hipX, hipY, shX, shY, th + 1, col);
      limb(c, hipX, hipY, legBase + sw * p[4], 10.0F * s, th, col);
      limb(c, shX, shY, p[1] + sw * p[3], 8.5F * s, th, col);
      float hx = shX + (float)Math.sin(p[0]) * 4.5F * s, hy = shY - (float)Math.cos(p[0]) * 4.5F * s;
      int hs = Math.round(3.5F * s);
      c.fill(Math.round(hx) - hs, Math.round(hy) - hs, Math.round(hx) + hs, Math.round(hy) + hs, col);
   }

   /** A limb from (x, y): ang from straight down, positive swings it forward (right). */
   private static void limb(DrawContext c, float x, float y, float ang, float len, int th, int col) {
      line(c, x, y, x + (float)Math.sin(ang) * len, y + (float)Math.cos(ang) * len, th, col);
   }

   private static void line(DrawContext c, float x0, float y0, float x1, float y1, int th, int col) {
      int n = (int)Math.max(1, Math.hypot(x1 - x0, y1 - y0));
      int h0 = th / 2;
      for (int i = 0; i <= n; i++) {
         float f = i / (float)n;
         int px = Math.round(x0 + (x1 - x0) * f), py = Math.round(y0 + (y1 - y0) * f);
         c.fill(px - h0, py - h0, px - h0 + th, py - h0 + th, col);
      }
   }

   private void renderCapeMaker(DrawContext c, int mouseX, int mouseY, int a, int primary) {
      // It scrolls when it doesn't fit (a big GUI scale)
      this.gridScrollTarget = Math.max(0, Math.min(this.gridMax, this.gridScrollTarget));
      this.gridScroll = this.gridScrollTarget;
      int x = this.gridX, y = this.gridY + 4 - Math.round(this.gridScroll);
      int pw = Math.min(96, this.gridW / 3), ph = (int)(pw * 1.6F);
      int rx = x + pw + 24, rw = this.gridX + this.gridW - rx;
      // Too narrow beside the preview (a big GUI scale or a wide font): the controls go under it, across the whole width
      boolean stacked = rw < 150;
      if (stacked) {
         pw = Math.min(56, this.gridW / 3);
         ph = (int)(pw * 1.6F);
      }
      GuiStyle.roundedRect(c, x, y, pw + 12, ph + 12, 8, (int)(a * 0.6F) << 24 | GuiStyle.pal(0x0B0810));
      drawCape(c, Cosmetics.CAPE_CUSTOM, x + 6, y + 6, pw, ph, a);
      int ry = y;
      if (stacked) {
         rx = x;
         rw = this.gridW;
         ry = y + ph + 22;
      }
      GuiStyle.text(c, tr(), "Pattern", rx, ry, (int)(a * 0.7F) << 24 | 0xFFFFFF);
      ry += 12;
      int chipX = rx;
      for (int i = 0; i < Cosmetics.CAPE_PATTERNS.length; i++) {
         String n = Cosmetics.CAPE_PATTERNS[i];
         int chw = GuiStyle.chipWidth(tr(), n);
         if (chipX + chw > rx + rw && chipX > rx) {
            chipX = rx;
            ry += 22;
         }
         GuiStyle.chip(c, tr(), n, chipX, ry, Cosmetics.capePattern == i, GuiStyle.inRect(mouseX, mouseY, chipX, ry, chw, 18) ? 1 : 0, primary, a / 255.0F);
         final int idx = i;
         this.capeHit(new Hit(chipX, ry, chw, 18, () -> Cosmetics.capePattern = idx));
         chipX += chw + 5;
      }
      ry += 30;
      GuiStyle.text(c, tr(), "Colors", rx, ry, (int)(a * 0.7F) << 24 | 0xFFFFFF);
      ry += 12;
      // The two swatches flow like the chips (sized to the font), so a narrow panel or a wide font puts the second one under the first
      int swX = rx;
      for (int k = 0; k < 2; k++) {
         String name = k == 0 ? "Main" : "Second";
         int sw = 22 + 5 + tr().getWidth(name) + 4;
         if (swX + sw > rx + rw && swX > rx) {
            swX = rx;
            ry += 26;
         }
         int sx = swX;
         int col = k == 0 ? Cosmetics.capeColorA : Cosmetics.capeColorB;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, sx, ry, sw, 22);
         GuiStyle.roundedRect(c, sx, ry, 22, 22, 6, a << 24 | col);
         GuiStyle.roundedOutline(c, sx, ry, 22, 22, 6, (int)(a * (hov ? 0.9F : 0.35F)) << 24 | 0xFFFFFF);
         GuiStyle.text(c, tr(), name, sx + 27, ry + 7, (int)(a * (hov ? 1.0F : 0.75F)) << 24 | 0xFFFFFF);
         final boolean first = k == 0;
         this.capeHit(new Hit(sx, ry, sw, 22, () -> this.host.openColor(first ? "Cape Main Color" : "Cape Second Color", first ? Cosmetics.capeColorA : Cosmetics.capeColorB, rgb -> {
            if (first) Cosmetics.capeColorA = rgb & 0xFFFFFF;
            else Cosmetics.capeColorB = rgb & 0xFFFFFF;
            VoidCyanClient.saveConfig();
         })));
         swX += sw + 10;
      }
      ry += 34;
      // The switch sits right after its label (or under it when there's no room)
      String logo = "VoidCyan Logo";
      int lw = tr().getWidth(logo);
      int tx = rx + lw + 10, ty = ry;
      if (tx + 36 > rx + rw) {
         tx = rx;
         ty = ry + 14;
      }
      GuiStyle.text(c, tr(), logo, rx, ry + 4, a << 24 | 0xFFFFFF);
      GuiStyle.toggleSwitch(c, tx, ty, 36, 16, Cosmetics.capeLogo, Cosmetics.capeLogo ? 1.0F : 0.0F, primary, a / 255.0F);
      this.capeHit(new Hit(rx, ry, Math.max(lw, tx + 36 - rx), ty + 16 - ry, () -> Cosmetics.capeLogo = !Cosmetics.capeLogo));
      ry = ty + 28;
      boolean worn = Cosmetics.capeEnabled && Cosmetics.capeStyle == Cosmetics.CAPE_CUSTOM;
      String label = worn ? "Wearing this cape" : "Wear this cape";
      int bw = Math.min(rw, tr().getWidth(label) + 24);
      boolean bh = GuiStyle.inRect(mouseX, mouseY, rx, ry, bw, 20);
      GuiStyle.roundedRect(c, rx, ry, bw, 20, 7, (int)(a * (worn ? 0.35F : bh ? 1.0F : 0.8F)) << 24 | primary);
      GuiStyle.textCentered(c, tr(), label, rx + bw / 2, ry + 6, a << 24 | 0xFFFFFF);
      this.capeHit(new Hit(rx, ry, bw, 20, () -> {
         Cosmetics.capeEnabled = true;
         Cosmetics.capeStyle = Cosmetics.CAPE_CUSTOM;
      }));
      this.gridMax = Math.max(0, ry + 20 - y - this.gridH + 10);
      if (this.gridMax > 0) {
         int th = Math.max(20, this.gridH * this.gridH / (this.gridH + this.gridMax));
         int sy = this.gridY + Math.round((this.gridH - th) * (Math.min(this.gridScroll, this.gridMax) / this.gridMax));
         GuiStyle.roundedRect(c, this.gridX + this.gridW - 2, sy, 3, th, 1, (int)(a * 0.5F) << 24 | primary);
      }
   }

   /** A Cape Maker hit, only where it shows (scrolled out of the panel, it would catch clicks meant for what's above or below). */
   private void capeHit(Hit h) {
      if (h.y() + h.h() > this.gridY && h.y() < this.gridY + this.gridH) this.hits.add(h);
   }

   private void renderSettings(DrawContext c, int mouseX, int mouseY, int a, int primary) {
      int x = this.gridX, w = this.gridW, y = this.gridY + 4;
      y = this.transformKeyRow(c, x, y, w, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Use Theme Color", "Halo, energy wings and companion follow the client color", Cosmetics.useTheme, () -> Cosmetics.useTheme = !Cosmetics.useTheme, mouseX, mouseY, a, primary);
      if (!Cosmetics.useTheme) {
         boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, 24);
         if (hov) GuiStyle.roundedRect(c, x, y, w, 24, 5, (int)(a * 0.06F) << 24 | 0xFFFFFF);
         GuiStyle.text(c, tr(), "Cosmetic Color", x + 8, y + 8, a << 24 | 0xFFFFFF);
         GuiStyle.roundedRect(c, x + w - 34, y + 4, 26, 16, 5, a << 24 | Cosmetics.haloColor);
         GuiStyle.roundedOutline(c, x + w - 34, y + 4, 26, 16, 5, (int)(a * 0.5F) << 24 | 0xFFFFFF);
         this.hits.add(new Hit(x, y, w, 24, () -> this.host.openColor("Cosmetic Color", Cosmetics.haloColor, rgb -> {
            Cosmetics.haloColor = rgb & 0xFFFFFF;
            VoidCyanClient.saveConfig();
         })));
         y += 26;
      }
      y = this.sliderRow(c, x, y, w, "Wing Size", String.format("%.1fx", Cosmetics.wingScale), (Cosmetics.wingScale - 0.5F) / 1.1F,
         v -> Cosmetics.wingScale = Math.round((0.5F + (float)v * 1.1F) * 10.0F) / 10.0F, mouseX, mouseY, a, primary);
      y = this.sliderRow(c, x, y, w, "Wing Flap", Cosmetics.wingFlap <= 0.0F ? "Still" : String.format("%.1fx", Cosmetics.wingFlap), Cosmetics.wingFlap / 3.0F,
         v -> Cosmetics.wingFlap = Math.round((float)v * 30.0F) / 10.0F, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Show In First Person", "Draw your companion in first person too", Cosmetics.showInFirstPerson,
         () -> Cosmetics.showInFirstPerson = !Cosmetics.showInFirstPerson, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Pet On Your Shoulder", "Off: your pet walks beside your legs", Cosmetics.petSpot == 1,
         () -> Cosmetics.petSpot = Cosmetics.petSpot == 1 ? 0 : 1, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Hands In First Person", "Your hand cosmetic on your own arm when your hand is empty", Cosmetics.handsFirstPerson,
         () -> Cosmetics.handsFirstPerson = !Cosmetics.handsFirstPerson, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Cosmetics Over Armor", "Helmet, chestplate, leggings and boot cosmetics show instead of real armor", Cosmetics.overArmor,
         () -> Cosmetics.overArmor = !Cosmetics.overArmor, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Show I Use VoidCyan", "Other VoidCyan players see the V badge by your name", CosmeticSync.announce,
         () -> CosmeticSync.announce = !CosmeticSync.announce, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Share My Cosmetics", "VoidCyan players near you see your outfit", CosmeticSync.shareCosmetics,
         () -> CosmeticSync.shareCosmetics = !CosmeticSync.shareCosmetics, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Show Others' Cosmetics", "See what other VoidCyan players wear", CosmeticSync.showOthers,
         () -> CosmeticSync.showOthers = !CosmeticSync.showOthers, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "V Badges", "Badge on VoidCyan players' name tags and in tab", CosmeticSync.showBadges,
         () -> CosmeticSync.showBadges = !CosmeticSync.showBadges, mouseX, mouseY, a, primary);
      y = this.toggleRow(c, x, y, w, "Online Relay", "Works on every server; shares only your name and outfit", com.voidcyan.client.cosmetic.CosmeticRelay.enabled,
         () -> com.voidcyan.client.cosmetic.CosmeticRelay.enabled = !com.voidcyan.client.cosmetic.CosmeticRelay.enabled, mouseX, mouseY, a, primary);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 8, y + 8);
      c.getMatrices().scale(0.75F, 0.75F);
      int n = CosmeticSync.nearbyUsers();
      String relay = !com.voidcyan.client.cosmetic.CosmeticRelay.enabled ? "relay off" : com.voidcyan.client.cosmetic.CosmeticRelay.connected() ? "relay online" : "relay connecting";
      GuiStyle.text(c, tr(), "Only VoidCyan players see your cosmetics. Near you now: " + n + " (" + relay + ").", 0, 0,
         (int)(a * 0.45F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
   }

/** The Transform keybind: click the key, then press the one you want (Esc cancels, Backspace unbinds). */
   private int transformKeyRow(DrawContext c, int x, int y, int w, int mouseX, int mouseY, int a, int primary) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, 24);
      if (hov) GuiStyle.roundedRect(c, x, y, w, 24, 5, (int)(a * 0.06F) << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr(), "Transform Key", x + 8, y + 8, a << 24 | 0xFFFFFF);
      String kn = this.listenTransformKey ? "Press a key..." : com.voidcyan.client.cosmetic.Transform.keyName();
      int kw = Math.max(44, tr().getWidth(kn) + 16);
      GuiStyle.roundedRect(c, x + w - kw - 8, y + 4, kw, 16, 5, (int)(a * (this.listenTransformKey ? 0.9F : 0.25F)) << 24 | (this.listenTransformKey ? primary : 0xFFFFFF));
      GuiStyle.textCentered(c, tr(), kn, x + w - 8 - kw / 2, y + 8, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(x, y, w, 24, () -> this.listenTransformKey = !this.listenTransformKey));
      return y + 26;
   }

   /** A key press while the Transform key is being picked. */
   public boolean keyPressed(int key) {
      if (this.renamingId >= 0) {
         com.voidcyan.client.cosmetic.SavedSets.Saved sv = com.voidcyan.client.cosmetic.SavedSets.byId(this.renamingId);
         if (sv == null) {
            this.renamingId = -1;
            return false;
         }
         if (key == 257 || key == 335 || key == GLFW_ESCAPE) {
            this.finishRename();
         } else if (key == GLFW_BACKSPACE) {
            if (this.renameFresh) sv.name = "";
            else if (!sv.name.isEmpty()) sv.name = sv.name.substring(0, sv.name.length() - 1);
            this.renameFresh = false;
         }
         // Every other key is for typing (charTyped), not for the GUI's shortcuts
         return true;
      }
      if (this.emotePicker && this.cat == CAT_EMOTES && key == GLFW_ESCAPE) {
         this.emotePicker = false;
         return true;
      }
      if (this.listenEmoteKey) {
         this.listenEmoteKey = false;
         if (key == GLFW_ESCAPE) return true;
         com.voidcyan.client.cosmetic.Emotes.key = key == GLFW_BACKSPACE || key == GLFW_DELETE ? 0 : key;
         VoidCyanClient.saveConfig();
         return true;
      }
      if (!this.listenTransformKey) return false;
      this.listenTransformKey = false;
      if (key == GLFW_ESCAPE) return true;
      com.voidcyan.client.cosmetic.Transform.key = key == GLFW_BACKSPACE || key == GLFW_DELETE ? -1 : key;
      VoidCyanClient.saveConfig();
      return true;
   }

   private static final int GLFW_ESCAPE = 256, GLFW_BACKSPACE = 259, GLFW_DELETE = 261;

   // ---- Emotes tab: the module switch, the wheel key, the wheel as it will look, and the emote for each slot ----
   private final EmoteWheel emoteWheel = new EmoteWheel();
   private int emoteSlot = 0, stageEmote = -1;
   private boolean listenEmoteKey;
   /** The Emotes tab's emote list, open over the wheel for the picked slot. */
   private boolean emotePicker;
   private float emotePickAnim;
   private EntityRenderState emoteStage;

   private void renderEmotes(DrawContext c, int mouseX, int mouseY, int a, int primary, float dt) {
      final int[] wheel = com.voidcyan.client.cosmetic.Emotes.wheel;
      final String[] names = com.voidcyan.client.cosmetic.Emotes.NAMES;
      boolean picking = this.emotePicker;
      // Under the open picker nothing answers the mouse
      int mx = picking ? -9999 : mouseX, my = picking ? -9999 : mouseY;
      int x = this.gridX, w = this.gridW, y0 = this.gridY + 4;
      int bottom = this.gridY + this.gridH - 4;
      // The switch and key rows go over the wheel, or in a column beside it when that leaves the wheel bigger
      int fullH = bottom - y0 - 12;
      int sideW = Math.max(130, Math.min(240, w - Math.min(w, fullH) - 10));
      boolean side = Math.min(w - sideW - 10, fullH) > Math.min(w, fullH - 54);
      int rx = side ? x + w - sideW : x, rw = side ? sideW : w;
      // In the narrow side column the switch's line wouldn't fit, so it goes
      int y = this.toggleRow(c, rx, y0, rw, "Emotes", tr().getWidth("The wheel key and /emote") * 0.75F <= rw - 64 - tr().getWidth("Emotes") ? "The wheel key and /emote" : "", com.voidcyan.client.cosmetic.Emotes.enabled,
         () -> this.setModule("Emotes", !com.voidcyan.client.cosmetic.Emotes.enabled), mx, my, a, primary);
      // The wheel key: click it, then press the one you want (Esc cancels, Backspace unbinds)
      boolean hovKey = GuiStyle.inRect(mx, my, rx, y, rw, 24);
      if (hovKey) GuiStyle.roundedRect(c, rx, y, rw, 24, 5, (int)(a * 0.06F) << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr(), "Wheel Key", rx + 8, y + 8, a << 24 | 0xFFFFFF);
      String kn = this.listenEmoteKey ? "Press a key..." : com.voidcyan.client.cosmetic.Emotes.keyName();
      int kw = Math.max(44, tr().getWidth(kn) + 16);
      // The hint stops short of the key button
      int hintX = rx + 14 + tr().getWidth("Wheel Key"), hintW = (int)((rx + rw - kw - 14 - hintX) / 0.75F);
      if (hintW > 20) {
         String hint = "Hold it, point at an emote, let go";
         if (tr().getWidth(hint) > hintW) hint = tr().trimToWidth(hint, hintW - tr().getWidth("..")).stripTrailing() + "..";
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(hintX, y + 9);
         c.getMatrices().scale(0.75F, 0.75F);
         GuiStyle.text(c, tr(), hint, 0, 0, (int)(a * 0.45F) << 24 | 0xFFFFFF);
         c.getMatrices().popMatrix();
      }
      GuiStyle.roundedRect(c, rx + rw - kw - 8, y + 4, kw, 16, 5, (int)(a * (this.listenEmoteKey ? 0.9F : 0.25F)) << 24 | (this.listenEmoteKey ? primary : 0xFFFFFF));
      GuiStyle.textCentered(c, tr(), kn, rx + rw - 8 - kw / 2, y + 8, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(rx, y, rw, 24, () -> this.listenEmoteKey = !this.listenEmoteKey));
      y += 28;

      // The wheel exactly as the key opens it, as big as the space allows, with a line under it; what is left
      // (if enough) shows the emote playing on you
      int wheelTop = side ? y0 : y;
      int avail = bottom - wheelTop - 12;
      int wheelW, prevW, prevX, prevY = y, prevH = bottom - y;
      if (side) {
         wheelW = w - sideW - 10;
         prevX = rx;
         prevW = prevH >= 110 ? sideW : 0;
      } else {
         prevW = Math.min(240, w - Math.min(w, avail) - 10);
         if (prevW < 110) prevW = w - 120 >= Math.min(avail, 170) ? 110 : 0;
         wheelW = prevW > 0 ? w - prevW - 10 : w;
         prevX = x + wheelW + 10;
      }
      int r = Math.max(36, Math.min(wheelW - 4, avail) / 2 - 7);
      int wcx = x + wheelW / 2, wcy = wheelTop + avail / 2;
      int hovSlot = this.emoteWheel.draw(c, tr(), wcx, wcy, r, mx, my, a, primary, this.emoteSlot, GuiScaleManager.renderScale(), dt);
      if (hovSlot >= 0) {
         final int hs = hovSlot;
         this.hits.add(new Hit(wcx - r - 16, wcy - r - 16, r * 2 + 32, r * 2 + 32, () -> {
            this.emoteSlot = hs;
            this.emotePicker = true;
         }));
         this.rightHits.add(new Hit(wcx - r - 16, wcy - r - 16, r * 2 + 32, r * 2 + 32, () -> {
            wheel[hs] = -1;
            VoidCyanClient.saveConfig();
         }));
      }
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(wcx, Math.min(bottom - 7, wcy + r + 10));
      c.getMatrices().scale(0.75F, 0.75F);
      String under = "Click a slot to pick its emote, right-click to empty it";
      int uw = (int)((wheelW - 8) / 0.75F);
      if (tr().getWidth(under) > uw) under = "Click a slot to pick its emote";
      GuiStyle.textCentered(c, tr(), under, 0, 0, (int)(a * 0.45F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();

      // The picker: slides up over the wheel once a slot is clicked
      this.emotePickAnim += ((picking ? 1.0F : 0.0F) - this.emotePickAnim) * (1.0F - (float)Math.exp(-dt * 16.0F));
      int hovEmote = -2;
      float pa = this.emotePickAnim;
      if (pa > 0.01F) {
         int pal = Math.round(a * pa);
         int gTop = this.gridY, gBottom = this.gridY + this.gridH;
         c.fill(x - 2, gTop, x + wheelW + 2, gBottom, (int)(pal * 0.6F) << 24 | GuiStyle.pal(0x07050C));
         int cols = 2, rows = (names.length + 1 + cols - 1) / cols;
         int rowH = Math.max(13, Math.min(19, (this.gridH - 42) / rows));
         int ph = 30 + rows * rowH + 6;
         int px = x + 2, pw = wheelW - 4;
         int py = Math.max(gTop + 2, gBottom - ph - 2) + Math.round((1.0F - pa) * 18.0F);
         GuiStyle.roundedRect(c, px, py, pw, ph, 10, (int)(pal * 0.97F) << 24 | GuiStyle.pal(0x130F1B));
         GuiStyle.roundedOutline(c, px, py, pw, ph, 10, (int)(pal * 0.65F) << 24 | primary);
         java.util.List<Hit> top = new java.util.ArrayList<>();
         // Header: which slot, and a close button
         GuiStyle.text(c, tr(), "Slot " + (this.emoteSlot + 1) + " plays", px + 10, py + 10, pal << 24 | 0xFFFFFF);
         int bx = px + pw - 22, by = py + 6;
         boolean hovX = picking && GuiStyle.inRect(mouseX, mouseY, bx, by, 16, 16);
         GuiStyle.roundedRect(c, bx, by, 16, 16, 5, (int)(pal * (hovX ? 0.35F : 0.14F)) << 24 | 0xFFFFFF);
         GuiStyle.textCentered(c, tr(), "x", bx + 8, by + 4, (int)(pal * (hovX ? 1.0F : 0.7F)) << 24 | 0xFFFFFF);
         top.add(new Hit(bx, by, 16, 16, () -> this.emotePicker = false));
         // The emotes: click one to put it in the slot (one already on the wheel swaps places)
         int ly = py + 28, listW = (pw - 16 - (cols - 1) * 4) / cols;
         float ts = rowH >= 16 ? 1.0F : 0.85F;
         for (int i = -1; i < names.length; i++) {
            int lx = px + 8 + (i + 1) % cols * (listW + 4), ry = ly + (i + 1) / cols * rowH;
            boolean on = wheel[this.emoteSlot] == i;
            boolean hov = picking && GuiStyle.inRect(mouseX, mouseY, lx, ry, listW, rowH - 2);
            if (hov) hovEmote = i;
            GuiStyle.roundedRect(c, lx, ry, listW, rowH - 2, 5, on ? (int)(pal * 0.85F) << 24 | primary : (int)(pal * (hov ? 0.24F : 0.08F)) << 24 | 0xFFFFFF);
            if (hov && !on) GuiStyle.roundedOutline(c, lx, ry, listW, rowH - 2, 5, (int)(pal * 0.7F) << 24 | primary);
            String label = i < 0 ? "Empty" : names[i];
            int used = -1;
            for (int s2 = 0; s2 < wheel.length; s2++) if (i >= 0 && wheel[s2] == i) used = s2;
            // The name shrinks to fit (down to 0.7) before it is cut
            int room = listW - 12 - (used >= 0 ? 14 : 0);
            float fs = Math.max(0.7F, Math.min(ts, room / (float)Math.max(1, tr().getWidth(label))));
            if (tr().getWidth(label) * fs > room) label = tr().trimToWidth(label, (int)(room / fs) - tr().getWidth("..")).stripTrailing() + "..";
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(lx + 7, ry + (rowH - 2 - 8 * fs) / 2.0F + 0.5F);
            c.getMatrices().scale(fs, fs);
            GuiStyle.text(c, tr(), label, 0, 0,
               on || hov ? pal << 24 | 0xFFFFFF : (int)(pal * (i < 0 ? 0.55F : 0.82F)) << 24 | 0xFFFFFF);
            c.getMatrices().popMatrix();
            if (used >= 0) GuiStyle.textCentered(c, tr(), String.valueOf(used + 1), lx + listW - 9, ry + (rowH - 2 - 8) / 2, (int)(pal * (on ? 1.0F : 0.45F)) << 24 | 0xFFFFFF);
            final int emote = i;
            top.add(new Hit(lx, ry, listW, rowH - 2, () -> {
               int slot = this.emoteSlot, was = wheel[slot];
               if (emote >= 0) for (int s2 = 0; s2 < wheel.length; s2++) if (s2 != slot && wheel[s2] == emote) wheel[s2] = was;
               wheel[slot] = emote;
               this.emotePicker = false;
               VoidCyanClient.saveConfig();
            }));
         }
         // A click anywhere else on the page closes it
         top.add(new Hit(x - 2, gTop, w + 4, this.gridH, () -> this.emotePicker = false));
         if (picking) this.hits.addAll(0, top);
      }
      // The stage: the emote you point at in the picker or on the wheel, else the picked slot's
      this.stageEmote = hovEmote >= 0 ? hovEmote : hovSlot >= 0 && wheel[hovSlot] >= 0 ? wheel[hovSlot] : wheel[this.emoteSlot];
      if (prevW > 0) this.emotePreview(c, prevX, prevY, prevW, prevH, mx, my, a, primary, dt);
   }

   /** The Emotes tab's preview: you, playing the emote you point at (or the picked slot's). Drag to turn. */
   private void emotePreview(DrawContext c, int x, int y, int w, int h, int mouseX, int mouseY, int a, int primary, float dt) {
      GuiStyle.roundedRect(c, x, y, w, h, 10, (int)(a * 0.55F) << 24 | GuiStyle.pal(0x0D0A14));
      c.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, 0, (int)(a * 0.22F) << 24 | primary);
      GuiStyle.roundedOutline(c, x, y, w, h, 10, (int)(a * 0.3F) << 24 | primary);
      final String[] names = com.voidcyan.client.cosmetic.Emotes.NAMES;
      int e = this.stageEmote;
      boolean has = e >= 0 && e < names.length;
      // Which emote, and where it sits on the wheel
      String name = has ? names[e] : "Empty slot";
      if (tr().getWidth(name) > w - 16) name = tr().trimToWidth(name, w - 16 - tr().getWidth("..")).stripTrailing() + "..";
      GuiStyle.textCentered(c, tr(), name, x + w / 2, y + 9, (int)(a * (has ? 1.0F : 0.55F)) << 24 | 0xFFFFFF);
      int slot = -1;
      for (int i = 0; i < com.voidcyan.client.cosmetic.Emotes.wheel.length; i++) if (has && com.voidcyan.client.cosmetic.Emotes.wheel[i] == e) slot = i;
      String sub = slot >= 0 ? "Slot " + (slot + 1) : has ? "Not on the wheel" : "Slot " + (this.emoteSlot + 1);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + w / 2.0F, y + 21);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.textCentered(c, tr(), sub, 0, 0, (int)(a * 0.85F) << 24 | primary);
      c.getMatrices().popMatrix();

      if (this.spin) this.yawTarget += dt * 60.0F;
      this.yaw += (this.yawTarget - this.yaw) * (this.spin ? 1.0F : 1.0F - (float)Math.exp(-dt * 9.0F));
      int floorY = y + h - 20, modelTop = y + 32;
      int s = Math.max(16, Math.min((floorY - modelTop) * 20 / 49, w / 2 - 4));
      int cx = x + w / 2;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, floorY);
      c.getMatrices().scale(1.0F, 0.28F);
      int fr = Math.min(w / 2 - 8, 70);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), -fr, -fr, 0, 0, fr * 2, fr * 2, 64, 64, 64, 64, (int)(a * 0.75F) << 24 | primary);
      c.getMatrices().popMatrix();
      if (this.client.player == null) {
         GuiStyle.textCentered(c, tr(), "Join a world to preview", cx, (modelTop + floorY) / 2, (int)(a * 0.6F) << 24 | 0xFFFFFF);
      } else if (has) {
         this.emoteStage = EmoteWheel.model(c, this.emoteStage, e, x + 4, floorY - Math.round(2.4F * s), x + w - 4, floorY + Math.round(0.6F * s), s, this.yaw,
            VoidCyanClient.tiltedGuis ? -0.28F : 0.0F, GuiScaleManager.renderScale());
      } else {
         GuiStyle.textCentered(c, tr(), "+", cx, (modelTop + floorY) / 2 - 4, (int)(a * 0.3F) << 24 | 0xFFFFFF);
      }
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, y + h - 11);
      c.getMatrices().scale(0.7F, 0.7F);
      GuiStyle.textCentered(c, tr(), "Drag to turn", 0, 0, (int)(a * 0.35F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
      this.hits.add(new Hit(x, y, w, h, () -> {
         this.dragStage = true;
         this.spin = false;
      }));
   }

   private int toggleRow(DrawContext c, int x, int y, int w, String name, String desc, boolean on, Runnable flip, int mouseX, int mouseY, int a, int primary) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, 24);
      if (hov) GuiStyle.roundedRect(c, x, y, w, 24, 5, (int)(a * 0.06F) << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr(), name, x + 8, y + 8, a << 24 | 0xFFFFFF);
      int nw = tr().getWidth(name);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 14 + nw, y + 9);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(c, tr(), tr().trimToWidth(desc, (int)Math.max(0, (w - 64 - nw) / 0.75F)), 0, 0, (int)(a * 0.45F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
      GuiStyle.toggleSwitch(c, x + w - 44, y + 5, 36, 14, on, on ? 1.0F : 0.0F, primary, a / 255.0F);
      this.hits.add(new Hit(x, y, w, 24, flip));
      return y + 26;
   }

   private int sliderRow(DrawContext c, int x, int y, int w, String name, String value, float ratio, DoubleConsumer set, int mouseX, int mouseY, int a, int primary) {
      GuiStyle.text(c, tr(), name + ": ", x + 8, y + 4, a << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr(), value, x + 8 + tr().getWidth(name + ": "), y + 4, a << 24 | primary);
      int tw = Math.min(260, w - 16);
      GuiStyle.slider(c, x + 8, y + 19, tw, Math.max(0.0F, Math.min(1.0F, ratio)), primary, a / 255.0F, GuiStyle.inRect(mouseX, mouseY, x + 8, y + 14, tw, 14));
      this.sliderHits.add(new SliderHit(x + 8, y + 14, tw, set));
      return y + 32;
   }

   private void renderStage(DrawContext c, int mouseX, int mouseY, int a, int primary, float time, float dt) {
      int x = this.stageX, y = this.stageY, w = this.stageW, h = this.stageH;
      if (this.cat == CAT_KILL) {
         // Kill Effects: the stage plays the effect you're hovering (or the one you have on), on a loop
         int kind = this.hoverPreview >= 0 ? this.hoverPreview : KillEffects.effect;
         GuiStyle.text(c, tr(), this.hoverPreview >= 0 ? "Preview" : "Your Kill Effect", x + 10, y + 8, a << 24 | 0xFFFFFF);
         KillFxPreview.draw(c, Math.max(0, Math.min(KillEffects.EFFECTS.length - 1, kind)), x, y + 22, w, h - 22, a / 255.0F, GuiScaleManager.renderScale());
         return;
      }
      GuiStyle.roundedRect(c, x, y, w, h, 10, (int)(a * 0.55F) << 24 | GuiStyle.pal(0x0D0A14));
      c.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, (int)(a * 0.0F) << 24 | primary, (int)(a * 0.22F) << 24 | primary);
      GuiStyle.roundedOutline(c, x, y, w, h, 10, (int)(a * 0.3F) << 24 | primary);
      GuiStyle.text(c, tr(), "Wardrobe Stage", x + 10, y + 8, a << 24 | 0xFFFFFF);

      if (this.spin) this.yawTarget += dt * 60.0F;
      this.yaw += (this.yawTarget - this.yaw) * (this.spin ? 1.0F : 1.0F - (float)Math.exp(-dt * 9.0F));

      int btnH = 18, btnY = y + h - btnH - 8;
      boolean anim = this.cat == CAT_ANIM;
      int modeY = btnY - btnH - 4;
      boolean sets = this.cat == CAT_SETS || this.cat == CAT_MYSETS || this.cat == CAT_ANIME || this.cat == CAT_SPOOKY;
      int floorY = (anim || sets ? modeY : btnY) - 14;
      if (sets) {
         // Transform into the set you have on (or the last one), or back out of it
         String act = com.voidcyan.client.cosmetic.Transform.action();
         boolean busy = com.voidcyan.client.cosmetic.Transform.active();
         boolean ok = act != null && !busy;
         String kn = this.listenTransformKey ? "Press a key" : com.voidcyan.client.cosmetic.Transform.keyName();
         int kw = Math.max(22, tr().getWidth(kn) + 10);
         int tw = w - 16 - kw - 4;
         boolean hov = ok && GuiStyle.inRect(mouseX, mouseY, x + 8, modeY, tw, btnH);
         GuiStyle.roundedRect(c, x + 8, modeY, tw, btnH, 7, (int)(a * (ok ? hov ? 1.0F : 0.8F : 0.18F)) << 24 | (ok ? primary : 0xFFFFFF));
         String label = busy ? com.voidcyan.client.cosmetic.Transform.reversing() ? "Changing back..." : "Transforming..." : act != null ? act : "Wear a set";
         if (tr().getWidth(label) > tw - 8) label = tr().trimToWidth(label, tw - 8 - tr().getWidth("..")).stripTrailing() + "..";
         GuiStyle.textCentered(c, tr(), label, x + 8 + tw / 2, modeY + 5, (int)(a * (ok || busy ? 1.0F : 0.5F)) << 24 | 0xFFFFFF);
         if (ok) this.hits.add(0, new Hit(x + 8, modeY, tw, btnH, () -> com.voidcyan.client.cosmetic.Transform.press(false)));
         // The keybind: click it, then press a key
         int kx = x + 8 + tw + 4;
         boolean hovKey = GuiStyle.inRect(mouseX, mouseY, kx, modeY, kw, btnH);
         GuiStyle.roundedRect(c, kx, modeY, kw, btnH, 7, (int)(a * (this.listenTransformKey ? 0.9F : hovKey ? 0.35F : 0.18F)) << 24 | (this.listenTransformKey ? primary : 0xFFFFFF));
         GuiStyle.textCentered(c, tr(), kn, kx + kw / 2, modeY + 5, a << 24 | 0xFFFFFF);
         this.hits.add(0, new Hit(kx, modeY, kw, btnH, () -> this.listenTransformKey = !this.listenTransformKey));
      }
      if (anim) {
         com.voidcyan.client.cosmetic.Animations.stagePack = this.hoverPreview >= 1 ? this.hoverPreview - 1 : this.hoverPreview == 0 ? -2 : -1;
         int mw = (w - 16 - 12) / 4;
         for (int i = 0; i < 4; i++) {
            int bx = x + 8 + i * (mw + 4);
            boolean sel = com.voidcyan.client.cosmetic.Animations.stageMode == i;
            boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, modeY, mw, btnH);
            GuiStyle.roundedRect(c, bx, modeY, mw, btnH, 7, (int)(a * (sel ? 0.9F : hov ? 0.35F : 0.18F)) << 24 | (sel ? primary : 0xFFFFFF));
            GuiStyle.textCentered(c, tr(), com.voidcyan.client.cosmetic.Animations.MODES[i], bx + mw / 2, modeY + 5, a << 24 | 0xFFFFFF);
            final int mode = i;
            this.hits.add(0, new Hit(bx, modeY, mw, btnH, () -> com.voidcyan.client.cosmetic.Animations.stageMode = mode));
         }
      }
      int cx = x + w / 2;
      // Floor glow
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, floorY);
      c.getMatrices().scale(1.0F, 0.28F);
      int fr = Math.min(w / 2 - 8, 70);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), -fr, -fr, 0, 0, fr * 2, fr * 2, 64, 64, 64, 64, (int)(a * 0.75F) << 24 | primary);
      c.getMatrices().popMatrix();

      ClientPlayerEntity player = this.client.player;
      int modelTop = y + 24;
      // Pixels per block: room for 2.45 blocks over the floor (the model plus a halo or tall hat over its head)
      int s = Math.max(20, Math.min((floorY - modelTop) * 20 / 49, w / 2 - 4));
      if (player == null) {
         GuiStyle.textCentered(c, tr(), "Join a world to preview", cx, (modelTop + floorY) / 2, (int)(a * 0.6F) << 24 | 0xFFFFFF);
      } else {
         float rad = (float)Math.toRadians(this.yaw);
         float facing = (float)Math.cos(rad);
         // Hats, horns, halo, tail and wings are on the model itself (CosmeticFeatureRenderer); the aura and companion are drawn here.

         if (Cosmetics.companionEnabled) {
            float bob = (float)Math.sin(time * 2.0) * 3.0F;
            int px = cx - Math.round((float)Math.cos(rad) * 0.85F * s * (facing >= 0 ? 1 : 1)), py = floorY - Math.round(2.05F * s + bob);
            if (CosmeticTextures.isPet(Cosmetics.companionStyle) && Cosmetics.petSpot == 1) {
               // On the shoulder it's drawn on the model itself
            } else if (CosmeticTextures.isPet(Cosmetics.companionStyle)) {
               // Pets: walkers stand on the floor beside you, flyers float by your shoulder
               int sz = Math.round(0.85F * s);
               boolean flies = CosmeticTextures.petFlies(Cosmetics.companionStyle);
               int top = flies ? floorY - Math.round(0.5F * s) - sz : floorY - sz + 2;
               c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.petIcon(Cosmetics.companionStyle), px - sz / 2, top, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
            } else {
               drawCompanion(c, Cosmetics.companionStyle, px, py, a, time);
            }
         }
         // The model is centered in this box (0.9 blocks over the floor, so the feet land on it); it reaches 2.4 blocks up
         // so halos and tall hats aren't cut off
         this.drawModel(c, player, x + 4, floorY - Math.round(2.4F * s), x + w - 4, floorY + Math.round(0.6F * s), s, this.yaw);
         // The aura: a glowing ring at the feet with particles rising around the model
         if (Cosmetics.auraEnabled) {
            int aw = Math.max(40, s * 2);
            drawAura(c, Cosmetics.auraStyle, cx - aw / 2, floorY - Math.round(2.2F * s), aw, Math.round(2.2F * s) + 10, a, time);
         }
      }
      // Drag anywhere on the stage to turn the model.
      this.hits.add(new Hit(x, y + 20, w, btnY - 4 - (y + 20), () -> {
         this.dragStage = true;
         this.spin = false;
      }));

      String[] labels = {"Front", "Back", "Spin"};
      int bw = (w - 16 - 8) / 3;
      for (int i = 0; i < 3; i++) {
         int bx = x + 8 + i * (bw + 4);
         boolean sel = i == 2 ? this.spin : !this.spin && Math.abs(((this.yawTarget % 360 + 360) % 360) - (i == 0 ? 0 : 180)) < 1.0F;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, btnY, bw, btnH);
         GuiStyle.roundedRect(c, bx, btnY, bw, btnH, 7, (int)(a * (sel ? 0.9F : hov ? 0.35F : 0.18F)) << 24 | (sel ? primary : 0xFFFFFF));
         GuiStyle.textCentered(c, tr(), labels[i], bx + bw / 2, btnY + 5, a << 24 | 0xFFFFFF);
         final int idx = i;
         this.hits.add(0, new Hit(bx, btnY, bw, btnH, () -> {
            if (idx == 2) {
               this.spin = !this.spin;
               return;
            }
            this.spin = false;
            // Turn the short way to the front / back.
            float want = idx == 0 ? 0.0F : 180.0F;
            float cur = this.yaw;
            float base = (float)Math.floor(cur / 360.0F) * 360.0F + want;
            if (base - cur > 180.0F) base -= 360.0F;
            if (cur - base > 180.0F) base += 360.0F;
            this.yawTarget = base;
         }));
      }
   }

   /** Player model at a fixed yaw (0 = facing you), like the inventory preview but turnable. */
   private void drawModel(DrawContext c, ClientPlayerEntity player, int x1, int y1, int x2, int y2, int size, float yawDeg) {
      try {
         // The Emotes tab: the stage plays the emote you point at (or the picked slot's)
         if (this.cat == CAT_EMOTES && this.stageEmote >= 0) {
            this.emoteStage = EmoteWheel.model(c, this.emoteStage, this.stageEmote, x1, y1, x2, y2, size, yawDeg, com.voidcyan.client.VoidCyanClient.tiltedGuis ? -0.28F : 0.0F, GuiScaleManager.renderScale());
            return;
         }
         EntityRenderer<? super ClientPlayerEntity, ?> renderer = this.client.getEntityRenderDispatcher().getRenderer(player);
         EntityRenderState state = renderer.getAndUpdateRenderState(player, 1.0F);
         state.light = 15728880;
         state.shadowPieces.clear();
         state.outlineColor = 0;
         if (state instanceof LivingEntityRenderState l) {
            l.bodyYaw = 180.0F + yawDeg;
            l.relativeHeadYaw = 0.0F;
            l.pitch = 0.0F;
            l.width /= l.baseScale;
            l.height /= l.baseScale;
            l.baseScale = 1.0F;
         }
         // The Animations tab plays the chosen move on the stage
         com.voidcyan.client.cosmetic.Animations.stageState = null;
         if (this.cat == CAT_ANIM && state instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState ps) {
            com.voidcyan.client.cosmetic.Animations.stageState = ps;
            int mode = com.voidcyan.client.cosmetic.Animations.stageMode;
            float tt = (float)((System.nanoTime() / 1.0E9) % 1000.0);
            ps.limbSwingAnimationProgress = mode == com.voidcyan.client.cosmetic.Animations.IDLE ? 0.0F : tt * (mode == com.voidcyan.client.cosmetic.Animations.RUN ? 15.0F : mode == com.voidcyan.client.cosmetic.Animations.SWIM ? 7.0F : 10.0F);
            ps.limbSwingAmplitude = mode == com.voidcyan.client.cosmetic.Animations.IDLE ? 0.0F : mode == com.voidcyan.client.cosmetic.Animations.RUN ? 1.0F : 0.8F;
            ps.handSwingProgress = 0.0F;
            ps.isUsingItem = false;
            ps.isInSneakingPose = false;
            ps.sneaking = false;
            if (mode == com.voidcyan.client.cosmetic.Animations.SWIM) {
               ps.isSwimming = true;
               ps.leaningPitch = 1.0F;
               ps.pose = net.minecraft.entity.EntityPose.SWIMMING;
            }
         }
         float ek = GuiScaleManager.renderScale();
         // A swimmer lies along the floor: center on the body, not on where the head would be standing
         boolean swim = this.cat == CAT_ANIM && com.voidcyan.client.cosmetic.Animations.stageMode == com.voidcyan.client.cosmetic.Animations.SWIM;
         Vector3f t = new Vector3f(0.0F, swim ? 0.5F : state.height / 2.0F + 0.0625F, 0.0F);
         // Seen a little from above (like the inventory model with the mouse below it), so halos read as rings, not edge-on lines
         Quaternionf tilt = new Quaternionf().rotateX(com.voidcyan.client.VoidCyanClient.tiltedGuis ? -0.28F : 0.0F);
         c.addEntity(state, Math.max(1, Math.round(size * ek)), t, new Quaternionf().rotateZ((float)Math.PI).mul(tilt), tilt,
            Math.round(x1 * ek), Math.round(y1 * ek), Math.round(x2 * ek), Math.round(y2 * ek));
      } catch (Exception ignored) {
      }
   }

   private void renderWearing(DrawContext c, int x, int y, int w, int h, int mouseX, int mouseY, int a, int primary) {
      GuiStyle.roundedRect(c, x, y, w, h, 9, (int)(a * 0.5F) << 24 | GuiStyle.pal(0x110D18));
      GuiStyle.roundedOutline(c, x, y, w, h, 9, (int)(a * 0.2F) << 24 | primary);
      GuiStyle.text(c, tr(), "WEARING", x + 10, y + h / 2 - 4, (int)(a * 0.55F) << 24 | 0xFFFFFF);
      List<String> names = new ArrayList<>();
      List<Runnable> offs = new ArrayList<>();
      if (Cosmetics.capeEnabled) {
         names.add(Cosmetics.CAPES[Cosmetics.capeStyle] + " Cape");
         offs.add(() -> Cosmetics.capeEnabled = false);
      }
      if (Cosmetics.haloEnabled) {
         names.add(Cosmetics.haloName(Cosmetics.haloStyle));
         offs.add(() -> Cosmetics.haloEnabled = false);
      }
      if (Cosmetics.wingsEnabled) {
         names.add(Cosmetics.WINGS[Cosmetics.wingStyle] + " Wings");
         offs.add(() -> Cosmetics.wingsEnabled = false);
      }
      if (Cosmetics.backEnabled) {
         names.add(Cosmetics.BACKS[Cosmetics.backStyle]);
         offs.add(() -> Cosmetics.backEnabled = false);
      }
      if (Cosmetics.hatEnabled) {
         names.add(Cosmetics.HATS[Cosmetics.hatStyle]);
         offs.add(() -> Cosmetics.hatEnabled = false);
      }
      if (Cosmetics.hornsEnabled) {
         names.add(Cosmetics.HORNS[Cosmetics.hornStyle] + " Horns");
         offs.add(() -> Cosmetics.hornsEnabled = false);
      }
      if (Cosmetics.tailEnabled) {
         names.add(Cosmetics.tailStyle == Cosmetics.TAIL_NINE ? "Nine Tails" : Cosmetics.TAILS[Cosmetics.tailStyle] + " Tail");
         offs.add(() -> Cosmetics.tailEnabled = false);
      }
      if (Cosmetics.auraEnabled) {
         names.add(Cosmetics.AURAS[Cosmetics.auraStyle] + " Aura");
         offs.add(() -> Cosmetics.auraEnabled = false);
      }
      if (Cosmetics.forceEnabled) {
         names.add(com.voidcyan.client.cosmetic.ForceAura.STYLES[Cosmetics.forceStyle]);
         offs.add(() -> Cosmetics.forceEnabled = false);
      }
      if (Cosmetics.helmetEnabled) {
         names.add(com.voidcyan.client.cosmetic.ArmorParts.HELMETS[Cosmetics.helmetStyle]);
         offs.add(() -> Cosmetics.helmetEnabled = false);
      }
      if (Cosmetics.chestEnabled) {
         names.add(com.voidcyan.client.cosmetic.ArmorParts.CHESTS[Cosmetics.chestStyle]);
         offs.add(() -> Cosmetics.chestEnabled = false);
      }
      if (Cosmetics.legsEnabled) {
         names.add(com.voidcyan.client.cosmetic.ArmorParts.LEGGINGS[Cosmetics.legsStyle]);
         offs.add(() -> Cosmetics.legsEnabled = false);
      }
      if (Cosmetics.handsEnabled) {
         names.add(com.voidcyan.client.cosmetic.LimbParts.HANDS[Cosmetics.handsStyle]);
         offs.add(() -> Cosmetics.handsEnabled = false);
      }
      if (Cosmetics.bootsEnabled) {
         names.add(com.voidcyan.client.cosmetic.LimbParts.BOOTS[Cosmetics.bootsStyle]);
         offs.add(() -> Cosmetics.bootsEnabled = false);
      }
      if (Cosmetics.companionEnabled) {
         names.add(Cosmetics.COMPANIONS[Cosmetics.companionStyle]);
         offs.add(() -> Cosmetics.companionEnabled = false);
      }
      if (VoidCyanClient.isChinaHatEnabled) {
         names.add("China Hat");
         offs.add(() -> this.setModule("China Hat", false));
      }
      if (VoidCyanClient.isBigHeadEnabled) {
         names.add("Big Head");
         offs.add(() -> this.setModule("Big Head", false));
      }
      if (VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.playerEffectGround) {
         names.add(EffectStyles.circle(VoidCyanClient.playerEffectStyle).name() + " Circle");
         offs.add(() -> VoidCyanClient.playerEffectGround = false);
      }
      if (VoidCyanClient.isPlayerEffectEnabled && VoidCyanClient.jumpEffectEnabled) {
         names.add(EffectStyles.jump(VoidCyanClient.jumpEffectStyle).name() + " Jump");
         offs.add(() -> VoidCyanClient.jumpEffectEnabled = false);
      }
      if (VoidCyanClient.isPlayerTrailEnabled) {
         names.add("Trail");
         offs.add(() -> this.setModule("Player Trail", false));
      }
      if (Drugs.enabled) {
         if (Drugs.theme > 0) {
            names.add(Drugs.THEMES[Drugs.theme]);
            offs.add(() -> Drugs.theme = 0);
         }
         if (Drugs.trippy()) {
            names.add("Trippy Screen");
            offs.add(() -> Drugs.setTrippy(false));
         }
         if (FlowerField.enabled) {
            names.add("Flower Field");
            offs.add(() -> FlowerField.setEnabled(false));
         }
      }
      if (CustomSky.enabled) {
         names.add(CustomSky.SKIES[CustomSky.sky] + " Sky");
         offs.add(() -> CustomSky.enabled = false);
      }
      if (VoidCyanClient.isWorldEnvEnabled) {
         names.add(com.voidcyan.client.module.WorldEnvironment.TYPES[Math.max(0, Math.min(com.voidcyan.client.module.WorldEnvironment.TYPES.length - 1, VoidCyanClient.worldEnvType))]);
         offs.add(() -> this.setModule("World Environment", false));
      }
      int chipX = x + 62;
      if (names.isEmpty()) {
         GuiStyle.text(c, tr(), "Nothing yet - pick something above", chipX, y + h / 2 - 4, (int)(a * 0.4F) << 24 | 0xFFFFFF);
         return;
      }
      for (int i = 0; i < names.size(); i++) {
         String n = names.get(i);
         int cw = tr().getWidth(n) + 24;
         if (chipX + cw > x + w - 8) {
            GuiStyle.text(c, tr(), "+" + (names.size() - i), chipX, y + h / 2 - 4, (int)(a * 0.6F) << 24 | 0xFFFFFF);
            break;
         }
         boolean hov = GuiStyle.inRect(mouseX, mouseY, chipX, y + 6, cw, h - 12);
         GuiStyle.roundedRect(c, chipX, y + 6, cw, h - 12, (h - 12) / 2, (int)(a * (hov ? 0.5F : 0.28F)) << 24 | primary);
         GuiStyle.text(c, tr(), n, chipX + 8, y + h / 2 - 4, a << 24 | 0xFFFFFF);
         GuiStyle.text(c, tr(), "×", chipX + cw - 12, y + h / 2 - 4, (int)(a * (hov ? 1.0F : 0.6F)) << 24 | 0xFFFFFF);
         Runnable off = offs.get(i);
         this.hits.add(new Hit(chipX, y + 6, cw, h - 12, off));
         chipX += cw + 5;
      }
   }

   // ---- art ----

   private static void drawCape(DrawContext c, int style, int x, int y, int w, int h, int a) {
      // Front face of the cape: 10x16 texels at (1, 1) in the 64x32 layout.
      int ch = h - 6, cw = ch * 10 / 16;
      if (cw > w - 6) {
         cw = w - 6;
         ch = cw * 16 / 10;
      }
      int cx = x + (w - cw) / 2, cy = y + (h - ch) / 2;
      Identifier id = CosmeticTextures.cape(style);
      int s = CosmeticTextures.CS;
      c.drawTexture(RenderPipelines.GUI_TEXTURED, id, cx, cy, s, s, cw, ch, 10 * s, 16 * s, CosmeticTextures.CAPE_W, CosmeticTextures.CAPE_H, a << 24 | 0xFFFFFF);
   }

   /** The halo's pixel ring (same model as in game), bobbing. */
   private static void drawHalo(DrawContext c, int style, int cx, int cy, int size, int a, float time) {
      int y = Math.round(cy - size / 2.0F + (float)Math.sin(time * 1.6F) * 2.0F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.haloIcon(style), cx - size / 2, y, 0, 0, size, size, 96, 96, 96, 96, a << 24 | Cosmetics.haloTintFor(style));
   }

   /** Both wings from a shared spine at (cx, cy); `squash` narrows them when the stage model turns sideways. */
   private static void drawWings(DrawContext c, int style, int cx, int cy, int size, float squash, int a, float time) {
      Identifier id = CosmeticTextures.wing(style);
      float flap = 0.88F + 0.12F * (float)Math.sin(time * 2.0F * Math.max(0.2F, Cosmetics.wingFlap));
      int color = a << 24 | (style == 4 ? accent() : 0xFFFFFF);
      for (int side = -1; side <= 1; side += 2) {
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(cx + side * 2, cy);
         c.getMatrices().scale(squash * flap, 1.0F);
         // The left wing flips its texture instead of scaling by -1: mirrored quads get culled in the GUI.
         if (side < 0) c.drawTexture(RenderPipelines.GUI_TEXTURED, id, -size, -Math.round(size * 0.3F), CosmeticTextures.WING_RES, 0, size, size, -CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, color);
         else c.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, -Math.round(size * 0.3F), 0, 0, size, size, CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, CosmeticTextures.WING_RES, color);
         c.getMatrices().popMatrix();
      }
   }

   /** A wardrobe card for one piece in any slot (the theme tabs). */
   /** A set's card: click to wear it, right-click (or the gear) to transform into it. */
   private static Item setItem(int s) {
      com.voidcyan.client.cosmetic.SetParts.Set set = com.voidcyan.client.cosmetic.SetParts.SETS[s];
      return new Item(set.name(), set.sub(), (c, x, y, w, h, a, t) -> {
         int sz = Math.min(w, h) - 2;
         c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.setIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
      }, () -> com.voidcyan.client.cosmetic.SetParts.worn(set), () -> com.voidcyan.client.cosmetic.SetParts.toggle(set),
         com.voidcyan.client.cosmetic.Transform.has(s) ? () -> com.voidcyan.client.cosmetic.Transform.toggle(com.voidcyan.client.cosmetic.Transform.setTarget(s), false) : null);
   }

   private Item pieceItem(int slot, int style) {
      return this.pieceItem(slot, style, null);
   }

   /** Same, with its own line under the name (null: the slot, like "Hat"). */
   private Item pieceItem(int slot, int style, String sub) {
      boolean isNew = slot == com.voidcyan.client.cosmetic.Outfit.AURA && style >= Cosmetics.AURA_STARDUST;
      return new Item(com.voidcyan.client.cosmetic.Outfit.name(slot, style), sub != null ? sub : isNew ? "New aura" : com.voidcyan.client.cosmetic.Outfit.LABELS[slot], (c, x, y, w, h, a, t) -> drawPiece(c, slot, style, x, y, w, h, a, t),
         () -> com.voidcyan.client.cosmetic.Outfit.get(slot) == style, () -> com.voidcyan.client.cosmetic.Outfit.set(slot, com.voidcyan.client.cosmetic.Outfit.get(slot) == style ? -1 : style), null);
   }

   /** The art of one piece in a box, as on its own card. */
   private static void drawPiece(DrawContext c, int slot, int s, int x, int y, int w, int h, int a, float t) {
      net.minecraft.util.Identifier tex = switch (slot) {
         case com.voidcyan.client.cosmetic.Outfit.HAT -> CosmeticTextures.hatIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.HELMET -> CosmeticTextures.helmetIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.CHEST -> CosmeticTextures.chestIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.LEGS -> CosmeticTextures.legsIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.HANDS -> CosmeticTextures.handIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.BOOTS -> CosmeticTextures.bootIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.BACK -> CosmeticTextures.backIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.HORNS -> CosmeticTextures.hornIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.TAIL -> s == Cosmetics.TAIL_NINE ? CosmeticTextures.nineTailsIcon() : CosmeticTextures.tailIcon(s);
         case com.voidcyan.client.cosmetic.Outfit.PET -> CosmeticTextures.isPet(s) ? CosmeticTextures.petIcon(s) : null;
         default -> null;
      };
      if (tex != null) {
         int sz = Math.min(w, h) - (slot == com.voidcyan.client.cosmetic.Outfit.TAIL ? 6 : slot == com.voidcyan.client.cosmetic.Outfit.HORNS ? 4 : 2);
         c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
         return;
      }
      switch (slot) {
         case com.voidcyan.client.cosmetic.Outfit.HALO -> drawHalo(c, s, x + w / 2, y + h / 2, Math.min(w, h) - 10, a, t);
         case com.voidcyan.client.cosmetic.Outfit.CAPE -> drawCape(c, s, x, y, w, h, a);
         case com.voidcyan.client.cosmetic.Outfit.WINGS -> drawWings(c, s, x + w / 2, y + h / 2 - (int)(h * 0.12F), Math.min(w / 2 - 2, h - 8), 1.0F, a, t);
         case com.voidcyan.client.cosmetic.Outfit.AURA -> drawAura(c, s, x, y, w, h, a, t);
         case com.voidcyan.client.cosmetic.Outfit.PET -> drawCompanion(c, s, x + w / 2, y + h / 2, a, t);
         default -> {
         }
      }
   }

   /** A saved set's card: its main pieces side by side (up to four). */
   private static final int[] MOSAIC_ORDER = {com.voidcyan.client.cosmetic.Outfit.CHEST, com.voidcyan.client.cosmetic.Outfit.HELMET, com.voidcyan.client.cosmetic.Outfit.HAT, com.voidcyan.client.cosmetic.Outfit.WINGS, com.voidcyan.client.cosmetic.Outfit.CAPE, com.voidcyan.client.cosmetic.Outfit.LEGS, com.voidcyan.client.cosmetic.Outfit.PET, com.voidcyan.client.cosmetic.Outfit.BOOTS, com.voidcyan.client.cosmetic.Outfit.HANDS, com.voidcyan.client.cosmetic.Outfit.BACK,
      com.voidcyan.client.cosmetic.Outfit.HALO, com.voidcyan.client.cosmetic.Outfit.AURA, com.voidcyan.client.cosmetic.Outfit.HORNS, com.voidcyan.client.cosmetic.Outfit.TAIL};

   private static void drawOutfit(DrawContext c, int[] o, int x, int y, int w, int h, int a, float t) {
      int[] slots = new int[4];
      int n = 0;
      for (int s : MOSAIC_ORDER) {
         if (n < 4 && o[s] >= 0) slots[n++] = s;
      }
      if (n == 0) return;
      if (n == 1) {
         drawPiece(c, slots[0], o[slots[0]], x, y, w, h, a, t);
         return;
      }
      int cols = 2, rows = n > 2 ? 2 : 1;
      int cw = w / cols, ch = h / rows;
      for (int i = 0; i < n; i++) {
         int bx = x + i % cols * cw, by = y + i / cols * ch;
         drawPiece(c, slots[i], o[slots[i]], bx + 1, by + 1, cw - 2, ch - 2, a, t);
      }
   }

   /** The Save Outfit card: a big plus in a dashed box. */
   private static void drawPlus(DrawContext c, int x, int y, int w, int h, int a) {
      int col = (int)(a * 0.55F) << 24 | 0xFFFFFF;
      for (int i = x + 8; i < x + w - 8; i += 6) {
         c.fill(i, y + 6, Math.min(i + 3, x + w - 8), y + 7, col);
         c.fill(i, y + h - 7, Math.min(i + 3, x + w - 8), y + h - 6, col);
      }
      for (int j = y + 6; j < y + h - 6; j += 6) {
         c.fill(x + 8, j, x + 9, Math.min(j + 3, y + h - 6), col);
         c.fill(x + w - 9, j, x + w - 8, Math.min(j + 3, y + h - 6), col);
      }
      int cx = x + w / 2, cy = y + h / 2, arm = Math.min(w, h) / 5;
      c.fill(cx - arm, cy - 1, cx + arm, cy + 2, a << 24 | accent());
      c.fill(cx - 1, cy - arm, cx + 2, cy + arm, a << 24 | accent());
   }

   private void say(String s) {
      this.notice = s;
      this.noticeAt = System.currentTimeMillis();
   }

   /** Save Outfit: what you have on becomes a new set, named right away (type a name, Enter). */
   private void saveOutfit() {
      com.voidcyan.client.cosmetic.SavedSets.Saved sv = com.voidcyan.client.cosmetic.SavedSets.saveCurrent();
      if (sv == null) {
         this.say(com.voidcyan.client.cosmetic.SavedSets.LIST.size() >= com.voidcyan.client.cosmetic.SavedSets.MAX ? "You have the most sets you can save: delete one first" : "Put some cosmetics on first, then save them as a set");
         return;
      }
      this.items = null;
      this.renamingId = sv.id;
      this.renameFresh = true;
      this.say("Saved! Type a name for it and press Enter");
   }

   private void startRename(com.voidcyan.client.cosmetic.SavedSets.Saved sv) {
      this.renamingId = sv.id;
      this.renameFresh = true;
   }

   private void finishRename() {
      com.voidcyan.client.cosmetic.SavedSets.Saved sv = com.voidcyan.client.cosmetic.SavedSets.byId(this.renamingId);
      this.renamingId = -1;
      if (sv == null) return;
      sv.name = com.voidcyan.client.cosmetic.SavedSets.clean(sv.name);
      if (sv.name.isEmpty()) sv.name = "My Set";
      this.items = null;
      VoidCyanClient.saveConfig();
   }

   private void deleteClick(com.voidcyan.client.cosmetic.SavedSets.Saved sv) {
      if (this.prevArm == sv.id) {
         com.voidcyan.client.cosmetic.SavedSets.delete(sv);
         if (this.renamingId == sv.id) this.renamingId = -1;
         this.say("Deleted " + sv.name);
         return;
      }
      this.deleteArm = sv.id;
      this.say("Click x again to delete " + sv.name);
   }

   private void overwriteClick(com.voidcyan.client.cosmetic.SavedSets.Saved sv) {
      if (this.prevOverArm == sv.id) {
         if (!com.voidcyan.client.cosmetic.SavedSets.overwrite(sv)) {
            this.say("Put some cosmetics on first");
            return;
         }
         this.items = null;
         VoidCyanClient.saveConfig();
         this.say("Saved your look over " + sv.name);
         return;
      }
      this.overArm = sv.id;
      this.say("Click ↻ again to save what you have on over " + sv.name);
   }

   /** Typing a saved set's name. */
   public boolean charTyped(int cp) {
      if (this.renamingId < 0) return false;
      com.voidcyan.client.cosmetic.SavedSets.Saved sv = com.voidcyan.client.cosmetic.SavedSets.byId(this.renamingId);
      if (sv == null) {
         this.renamingId = -1;
         return false;
      }
      if (cp < 32 || cp == '|') return true;
      if (this.renameFresh) {
         sv.name = "";
         this.renameFresh = false;
      }
      if (sv.name.length() < 24) sv.name += Character.toString(cp);
      return true;
   }

   private Item hornItem(int i) {
      final int s = i;
      return new Item(Cosmetics.HORNS[i] + " Horns", "Horns", (c, x, y, w, h, a, t) -> {
         int sz = Math.min(w, h) - 4;
         c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.hornIcon(s), x + (w - sz) / 2, y + (h - sz) / 2, 0, 0, sz, sz, 96, 96, 96, 96, a << 24 | 0xFFFFFF);
      }, () -> Cosmetics.hornsEnabled && Cosmetics.hornStyle == s, () -> {
         boolean on = Cosmetics.hornsEnabled && Cosmetics.hornStyle == s;
         Cosmetics.hornsEnabled = !on;
         Cosmetics.hornStyle = s;
      }, null);
   }

   private static final int[][] AURA_COLORS = {{0xFF6A1A, 0xFFD24A, 0x3A3A3A}, {0x3AD8E8, 0x9AF8FF, 0x1A4A5A}, {0x9A0A0A, 0xD0201A, 0x3A0204}, {0x1A1028, 0x4A2A6A, 0x08060C},
      {0xFFD24A, 0xFFFFFF, 0xFFE8A0}, {0xF8F8FF, 0xFFFFFF, 0xC8C8D8}, {0xBFF4F4, 0xFFFFFF, 0x6AC8D0}, {0xC838E8, 0xFF9AF8, 0x3A1A5A}, {0x7FD8FF, 0xFFFFFF, 0xB48CFF},
      {0x8A3AC8, 0xFF8A1A, 0x3A3A3A}, {0xC8FF5A, 0xFFF4A0, 0x5A8A2A}, {0xFFD028, 0xFFF4A0, 0xFFFFFF}, {0x3A9AFF, 0xC8E8FF, 0x1A3A6A},
      {0xFFFFFF, 0xE0D4FF, 0xB8B0D0}, {0xC8D8FF, 0xFFFFFF, 0x7A8AFF}, {0xFF6A1A, 0xFFD24A, 0xD02020}, {0x4AD83A, 0xB8FF8A, 0x1A4A1A}};

   /** Particles rising from a glowing ring, in the aura's colors. */
   private static void drawAura(DrawContext c, int style, int x, int y, int w, int h, int a, float time) {
      int[] col = AURA_COLORS[style];
      int cx = x + w / 2, cy = y + h - 10;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().scale(1.0F, 0.3F);
      int r = Math.min(w / 2 - 4, 26);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), -r, -r, 0, 0, r * 2, r * 2, 64, 64, 64, 64, (int)(a * 0.8F) << 24 | col[0]);
      c.getMatrices().popMatrix();
      for (int i = 0; i < 14; i++) {
         float ph = (time * 0.6F + i * 0.6180339F) % 1.0F;
         float ang = i * 2.39996F;
         int px = cx + Math.round((float)Math.cos(ang) * r * 0.8F + (float)Math.sin(time * 2.0F + i) * 2.0F);
         int py = cy - Math.round(ph * (h - 18));
         int al = (int)(a * (1.0F - ph) * 0.95F);
         int sz = style == 3 ? 4 : 2 + (i % 2);
         int cc = ph < 0.35F ? col[1] : ph < 0.75F ? col[0] : col[2];
         c.fill(px - sz / 2, py - sz / 2, px - sz / 2 + sz, py - sz / 2 + sz, al << 24 | cc);
      }
   }

   /** Wardrobe card for a Force Aura: a glow in its color with a little animation of what it does. */
   private static void drawForce(DrawContext c, int style, int x, int y, int w, int h, int a, float time) {
      int col = com.voidcyan.client.cosmetic.ForceAura.NATURAL[style];
      int cx = x + w / 2, cy = y + h / 2, r = Math.min(w, h) / 2 - 6;
      drawGlow(c, cx, cy, r, a / 2, style == 11 ? 0x40104A : col);
      switch (style) {
         case 0, 1, 2 -> {
            // A sphere outline
            for (int i = 0; i < 40; i++) {
               float ang = (float)(i * Math.PI * 2.0 / 40);
               int px = cx + Math.round((float)Math.cos(ang) * r * 0.8F), py = cy + Math.round((float)Math.sin(ang) * r * 0.8F);
               int cc = style == 0 ? java.awt.Color.HSBtoRGB(i / 40.0F + time * 0.1F, 0.5F, 1.0F) & 0xFFFFFF : col;
               c.fill(px, py, px + 2, py + 2, a << 24 | cc);
            }
            if (style == 2) {
               for (int i = 0; i < 6; i++) {
                  float ph = (time * 0.3F + i / 6.0F) % 1.0F;
                  int px = cx + Math.round((float)Math.cos(i * 2.4F) * r * 0.55F), py = cy + Math.round((1.0F - ph * 2.0F) * r * 0.6F);
                  c.fill(px - 1, py - 1, px + 2, py + 2, (int)(a * (1.0F - ph)) << 24 | 0xFFFFFF);
               }
            }
         }
         case 3, 9 -> {
            for (int i = 0; i < 16; i++) {
               float ph = (time * 0.7F + i * 0.618F) % 1.0F;
               int px = cx + Math.round((float)Math.cos(i * 2.4F) * r * 0.7F), py = cy + r - Math.round(ph * r * 1.8F);
               int cc = ph < 0.4F ? 0xFFD24A : 0xFF5A14;
               c.fill(px - 1, py - 2, px + 2, py + 2, (int)(a * (1.0F - ph)) << 24 | cc);
            }
         }
         case 4 -> {
            for (int i = 0; i < 40; i++) {
               float d = (i % 20) / 20.0F;
               float ang = (i < 20 ? 0.0F : (float)Math.PI) + d * 3.2F + time * 0.6F;
               int px = cx + Math.round((float)Math.cos(ang) * d * r), py = cy + Math.round((float)Math.sin(ang) * d * r * 0.45F);
               int sz = i % 3 == 0 ? 2 : 1;
               c.fill(px, py, px + sz, py + sz, a << 24 | (i % 4 == 0 ? 0xFFFFFF : i < 20 ? 0x6FA8FF : 0xFF6AD5));
            }
         }
         case 10 -> {
            for (int i = 0; i < 5; i++) {
               int px = cx - r + 6 + i * (2 * r - 12) / 4, hgt = 8 + (i * 7) % 12;
               for (int k = 0; k < hgt; k++) c.fill(px - (hgt - k) / 4, cy + r / 2 - k, px + (hgt - k) / 4 + 1, cy + r / 2 - k + 1, a << 24 | (k > hgt - 3 ? 0xFFFFFF : col));
            }
         }
         case 11 -> {
            for (int i = 0; i < 24; i++) {
               float ang = (float)(i * Math.PI * 2.0 / 24) - time * 1.5F, d = (i % 8) / 8.0F;
               int px = cx + Math.round((float)Math.cos(ang + d * 3.0F) * r * (0.2F + 0.7F * d)), py = cy + Math.round((float)Math.sin(ang + d * 3.0F) * r * (0.2F + 0.7F * d) * 0.5F);
               c.fill(px, py, px + 2, py + 2, a << 24 | (i % 2 == 0 ? 0x8A2CFF : 0x1A0828));
            }
         }
         case 12 -> {
            drawGlow(c, cx, cy - r / 2, r / 2, a, 0x5A606E);
            for (int i = 0; i < 10; i++) {
               float ph = (time * 1.2F + i * 0.37F) % 1.0F;
               int px = cx - r / 2 + (i * 7) % Math.max(1, r), py = cy - r / 3 + Math.round(ph * r);
               c.fill(px, py, px + 1, py + 4, (int)(a * 0.8F) << 24 | 0xA8C8FF);
            }
         }
         case 23 -> {
            // Sigil: a seal with a turning eight-point star
            cardOval(c, cx, cy + r / 3, r * 0.85F, r * 0.32F, 44, a << 24 | col);
            for (int q = 0; q < 2; q++) {
               for (int k = 0; k < 4; k++) {
                  float a1 = time * 0.4F + q * (float)Math.PI / 4.0F + k * (float)Math.PI / 2.0F, a2 = a1 + (float)Math.PI / 2.0F;
                  cardLine(c, cx + (float)Math.cos(a1) * r * 0.62F, cy + r / 3 + (float)Math.sin(a1) * r * 0.24F, cx + (float)Math.cos(a2) * r * 0.62F,
                     cy + r / 3 + (float)Math.sin(a2) * r * 0.24F, 14, a << 24 | col);
               }
            }
            cardOval(c, cx, cy - r / 2, r * 0.42F, r * 0.16F, 26, (int)(a * 0.8F) << 24 | col);
         }
         case 24 -> {
            // Crown: spikes standing on a band
            int by = cy + r / 4;
            cardOval(c, cx, by, r * 0.62F, r * 0.18F, 36, a << 24 | col);
            for (int k = 0; k < 8; k++) {
               float ang = time * 0.6F + k * (float)Math.PI / 4.0F, d = (float)Math.sin(ang);
               if (d < -0.2F) continue;
               int px = cx + Math.round((float)Math.cos(ang) * r * 0.62F), py = by + Math.round(d * r * 0.18F);
               int hgt = Math.round(r * (k % 2 == 0 ? 0.62F : 0.38F));
               for (int yy = 0; yy < hgt; yy++) {
                  int hw = Math.round(3.0F * (1.0F - yy / (float)hgt));
                  c.fill(px - hw, py - yy - 1, px + hw + 1, py - yy, a << 24 | col);
               }
               if (k % 2 == 0) c.fill(px - 1, py - hgt - 2, px + 2, py - hgt + 1, a << 24 | 0xFFFFFF);
            }
         }
         case 25 -> {
            // Cage: bars between two rings, a light running up each
            cardOval(c, cx, cy - r * 3 / 4, r * 0.7F, r * 0.18F, 36, a << 24 | col);
            cardOval(c, cx, cy + r * 3 / 4, r * 0.7F, r * 0.18F, 36, a << 24 | col);
            for (int k = 0; k < 8; k++) {
               float ang = time * 0.4F + k * (float)Math.PI / 4.0F, d = (float)Math.sin(ang);
               int px = cx + Math.round((float)Math.cos(ang) * r * 0.7F), off = Math.round(d * r * 0.18F);
               int top = cy - r * 3 / 4 + off, bot = cy + r * 3 / 4 + off;
               c.fill(px, top, px + 1, bot, (int)(a * (d > 0 ? 0.7F : 0.35F)) << 24 | col);
               float u = ((time * 0.8F - k / 8.0F) % 1.0F + 1.0F) % 1.0F;
               int ly = bot - Math.round(u * (bot - top));
               c.fill(px - 1, ly, px + 2, ly + 4, a << 24 | 0xFFFFFF);
            }
         }
         case 26 -> {
            // Vortex: three arms whirling up, opening toward the top
            for (int arm = 0; arm < 3; arm++) {
               for (int i = 0; i < 30; i++) {
                  float u = i / 30.0F, ang = u * 8.8F + time * 2.4F + arm * 2.094F, rr = r * (0.2F + 0.65F * u);
                  int px = cx + Math.round((float)Math.cos(ang) * rr), py = cy + r * 3 / 4 - Math.round(u * r * 1.5F) + Math.round((float)Math.sin(ang) * rr * 0.3F);
                  c.fill(px, py, px + 2, py + 2, (int)(a * (0.35F + 0.65F * u)) << 24 | col);
               }
            }
         }
         case 27 -> {
            // Pulse: rings rippling out
            for (int i = 0; i < 3; i++) {
               float p = (time / 1.2F + i / 3.0F) % 1.0F;
               cardOval(c, cx, cy + r / 3, r * (0.2F + 0.8F * p), r * (0.08F + 0.3F * p), 40, (int)(a * (1.0F - p)) << 24 | col);
            }
            float q = time / 1.2F % 1.0F;
            cardOval(c, cx, cy + r / 3 - Math.round(q * r), r * 0.4F, r * 0.13F, 30, (int)(a * (float)Math.sin(q * Math.PI)) << 24 | 0xFFFFFF);
         }
         case 28 -> {
            // Fireflies: lights drifting and blinking
            for (int i = 0; i < 12; i++) {
               int px = cx + Math.round((float)Math.sin(time * 0.5F + i * 2.3F) * r * 0.75F), py = cy + Math.round((float)Math.cos(time * 0.4F + i * 1.7F) * r * 0.6F);
               float b = (float)Math.sin(time * 1.6F + i * 4.1F), l = b > 0.0F ? b * b : 0.0F;
               drawGlow(c, px, py, 5, Math.round(a * l), col);
               c.fill(px, py, px + 2, py + 2, Math.round(a * (0.2F + 0.8F * l)) << 24 | 0xFFFFFF);
            }
         }
         case 29 -> {
            // Aurora: a waving curtain, bright at the bottom
            for (int i = 0; i < 26; i++) {
               int px = cx - r + i * 2 * r / 25;
               int base = cy + r / 3 + Math.round((float)Math.sin(i * 0.5F + time) * r * 0.18F);
               int hgt = Math.round(r * (0.6F + 0.3F * (float)Math.sin(i * 0.9F + time * 1.3F)));
               for (int k = 0; k < hgt; k += 2) {
                  float u = k / (float)hgt;
                  int cc = java.awt.Color.HSBtoRGB(0.42F + 0.33F * u, 0.65F, 1.0F) & 0xFFFFFF;
                  c.fill(px, base - k - 2, px + 2, base - k, (int)(a * (1.0F - u) * 0.85F) << 24 | cc);
               }
            }
         }
         case 30 -> {
            // Petals swirling up
            for (int i = 0; i < 12; i++) {
               float ph = (time * 0.25F + i / 12.0F) % 1.0F, ang = i * 2.4F + time * 0.9F + ph * 2.5F;
               int px = cx + Math.round((float)Math.cos(ang) * r * 0.7F), py = cy + r * 3 / 4 - Math.round(ph * r * 1.5F);
               int al = (int)(a * (float)Math.sin(ph * Math.PI));
               c.fill(px - 2, py, px + 3, py + 1, al << 24 | col);
               c.fill(px - 1, py - 1, px + 2, py + 2, al << 24 | 0xFFE6F0);
            }
         }
         default -> {
            // Spirit orbs circling
            for (int i = 0; i < 5; i++) {
               float ang = (float)(i * Math.PI * 2.0 / 5) + time * 1.4F;
               int px = cx + Math.round((float)Math.cos(ang) * r * 0.7F), py = cy + Math.round((float)Math.sin(ang) * r * 0.35F);
               if (style == 6 || style == 7) c.fill(px, py - 5, px + 2, py + 5, a << 24 | 0xE8F4FF);
               else c.fill(px - 2, py - 2, px + 3, py + 3, a << 24 | col);
            }
         }
      }
   }

   /** A flat ellipse of little dots for the wardrobe cards. */
   private static void cardOval(DrawContext c, float cx, float cy, float rx, float ry, int n, int argb) {
      for (int i = 0; i < n; i++) {
         float ang = (float)(i * Math.PI * 2.0 / n);
         int px = Math.round(cx + (float)Math.cos(ang) * rx), py = Math.round(cy + (float)Math.sin(ang) * ry);
         c.fill(px, py, px + 2, py + 1, argb);
      }
   }

   /** A dotted line for the wardrobe cards. */
   private static void cardLine(DrawContext c, float x1, float y1, float x2, float y2, int n, int argb) {
      for (int i = 0; i <= n; i++) {
         int px = Math.round(x1 + (x2 - x1) * i / n), py = Math.round(y1 + (y2 - y1) * i / n);
         c.fill(px, py, px + 1, py + 1, argb);
      }
   }

   private static void drawGlow(DrawContext c, int cx, int cy, int size, int a, int rgb) {
      c.drawTexture(RenderPipelines.GUI_TEXTURED, CosmeticTextures.glow(), cx - size, cy - size, 0, 0, size * 2, size * 2, 64, 64, 64, 64, (int)(a * 0.8F) << 24 | rgb);
   }

   /** Card art for the newer kill effects (KillFxExtra). */
   private static void drawKillIconExtra(DrawContext c, int kind, int cx, int cy, int a, float loop, float time) {
      switch (kind) {
         case com.voidcyan.client.module.KillFxExtra.FIREWORK -> {
            if (loop < 0.4F) {
               int py = cy + 14 - Math.round(loop / 0.4F * 26);
               c.fill(cx - 1, py, cx + 2, py + 5, a << 24 | 0xFFC860);
               drawGlow(c, cx, py + 6, 6, a, 0xFFC860);
            } else {
               float d = (loop - 0.4F) / 0.6F;
               for (int i = 0; i < 14; i++) {
                  double ang = i * Math.PI * 2 / 14;
                  int px = cx + (int)(Math.cos(ang) * d * 22), py = cy - 12 + (int)(Math.sin(ang) * d * 22 + d * d * 8);
                  c.fill(px - 1, py - 1, px + 2, py + 2, Math.round(a * (1.0F - d)) << 24 | (java.awt.Color.HSBtoRGB(i / 14.0F, 0.6F, 1.0F) & 0xFFFFFF));
               }
            }
         }
         case com.voidcyan.client.module.KillFxExtra.LIGHTNING -> {
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 2, 16, a << 24 | (loop > 0.3F ? 0x2A2420 : 0xE0E0E0));
            if (loop > 0.15F && loop < 0.4F) {
               int[] xs = {2, -3, 3, -2, 1};
               for (int i = 0; i < xs.length; i++) c.fill(cx + xs[i] - 1, cy - 26 + i * 5, cx + xs[i] + 2, cy - 21 + i * 5, a << 24 | 0xFFF4A0);
               drawGlow(c, cx, cy + 4, 18, a, 0xC8DCFF);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.MATRIX -> {
            for (int col = 0; col < 6; col++) {
               for (int k = 0; k < 4; k++) {
                  float yy = ((loop + col * 0.17F + k * 0.25F) % 1.0F);
                  c.fill(cx - 15 + col * 6, cy - 18 + Math.round(yy * 36), cx - 13 + col * 6, cy - 15 + Math.round(yy * 36),
                     Math.round(a * (1.0F - yy * 0.6F)) << 24 | (k == 0 ? 0xC8FFD8 : 0x2AFF6A));
               }
            }
         }
         case com.voidcyan.client.module.KillFxExtra.TORNADO -> {
            for (int i = 0; i < 4; i++) {
               int r = 6 + i * 4;
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(cx + (float)Math.sin(time * 5.0F + i) * 2.0F, cy + 12 - i * 8);
               c.getMatrices().scale(1.0F, 0.3F);
               GuiStyle.roundedOutline(c, -r, -r, r * 2, r * 2, r, a << 24 | 0xC8BCA8);
               c.getMatrices().popMatrix();
            }
         }
         case com.voidcyan.client.module.KillFxExtra.MELT -> {
            int sink = Math.round(Math.min(1.0F, loop * 1.6F) * 14);
            c.enableScissor(cx - 30, cy - 30, cx + 30, cy + 12);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 8 + sink, 16, a << 24 | 0xFF8A3A);
            c.disableScissor();
            int pw = 6 + Math.round(Math.min(1.0F, loop * 1.6F) * 14);
            GuiStyle.roundedRect(c, cx - pw, cy + 10, pw * 2, 5, 2, a << 24 | 0xFF6A10);
            drawGlow(c, cx, cy + 12, pw + 6, a, 0xFF6A10);
         }
         case com.voidcyan.client.module.KillFxExtra.CONFETTI -> {
            int[] cols = {0xFF3A5A, 0xFFD23A, 0x3AD8FF, 0x7AFF5A, 0xC85AFF, 0xFF8A2A};
            for (int i = 0; i < 16; i++) {
               float yy = (loop + i * 0.063F) % 1.0F;
               int px = cx - 18 + (i * 7) % 36 + Math.round((float)Math.sin(time * 4.0F + i) * 2.0F), py = cy - 18 + Math.round(yy * 34);
               c.fill(px, py, px + 3, py + 2, a << 24 | cols[i % cols.length]);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.EXPLOSION -> {
            float d = loop;
            drawGlow(c, cx, cy, Math.round(10 + d * 22), Math.round(a * (1.0F - d)), 0xFF8A20);
            for (int i = 0; i < 10; i++) {
               double ang = i * 0.63 + 0.3;
               int px = cx + (int)(Math.cos(ang) * d * 24), py = cy + (int)(Math.sin(ang) * d * 18 + d * d * 8);
               c.fill(px - 2, py - 2, px + 2, py + 2, Math.round(a * (1.0F - d)) << 24 | 0x3A3A3A);
            }
         }
         case com.voidcyan.client.module.KillFxExtra.GLITCH -> {
            boolean on = (int)(time * 14.0F) % 3 == 0;
            int off = on ? 3 : 1;
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8 - off, cy - 8, 16, (int)(a * 0.7F) << 24 | 0xFF2A5A);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8 + off, cy - 8, 16, (int)(a * 0.7F) << 24 | 0x2AF4FF);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 8, 16, a << 24 | 0xF0F0F0);
            if (on) c.fill(cx - 14, cy - 2 + (int)(time * 40) % 10, cx + 14, cy + (int)(time * 40) % 10, a << 24 | 0x0B0912);
         }
         case com.voidcyan.client.module.KillFxExtra.INFERNO -> {
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 6, 16, a << 24 | 0x5A3A2A);
            for (int i = 0; i < 8; i++) {
               float yy = (loop + i * 0.125F) % 1.0F;
               drawGlow(c, cx - 8 + (i * 5) % 16, cy + 12 - Math.round(yy * 28), Math.round(6 * (1.0F - yy)) + 2, Math.round(a * (1.0F - yy)), yy < 0.4F ? 0xFFC040 : 0xFF5A10);
            }
         }
         default -> {
            for (int i = 0; i < 7; i++) {
               float yy = (loop + i * 0.143F) % 1.0F;
               int r = 3 + i % 3;
               int px = cx - 14 + (i * 9) % 28 + Math.round((float)Math.sin(time * 3.0F + i) * 2.0F), py = cy + 14 - Math.round(yy * 32);
               GuiStyle.roundedOutline(c, px - r, py - r, r * 2, r * 2, r, Math.round(a * (1.0F - yy * 0.5F)) << 24 | 0xBFF0FF);
            }
         }
      }
   }

   private static void drawCompanion(DrawContext c, int style, int cx, int cy, int a, float time) {
      int acc = accent();
      drawGlow(c, cx, cy, 22, a, acc);
      drawGlow(c, cx, cy, 7, a, 0xFFFFFF);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      switch (style) {
         case 1 -> {
            c.getMatrices().rotate(time * 1.2F);
            GuiStyle.roundedOutline(c, -7, -7, 14, 14, 1, a << 24 | acc);
            GuiStyle.roundedOutline(c, -4, -4, 8, 8, 1, (int)(a * 0.6F) << 24 | acc);
         }
         case 2 -> {
            c.getMatrices().rotate((float)Math.PI / 4 + (float)Math.sin(time) * 0.4F);
            GuiStyle.roundedOutline(c, -6, -6, 12, 12, 0, a << 24 | acc);
         }
         case 3 -> {
            c.getMatrices().scale(1.0F, 0.35F);
            c.getMatrices().rotate(time);
            GuiStyle.roundedOutline(c, -12, -12, 24, 24, 12, a << 24 | acc);
         }
         default -> {
            for (int i = 0; i < 3; i++) {
               double ang = time * 2.4 + i * Math.PI * 2 / 3;
               int sx = (int)(Math.cos(ang) * 13), sy = (int)(Math.sin(ang) * 5);
               c.fill(sx - 1, sy - 1, sx + 2, sy + 2, a << 24 | acc);
            }
         }
      }
      c.getMatrices().popMatrix();
   }

   private static void drawSpin(DrawContext c, Identifier tex, int cx, int cy, int size, int a, float time, float speed) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().rotate(time * 0.6F * speed);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, -size / 2, -size / 2, 0, 0, size, size, 256, 256, 256, 256, a << 24 | accent());
      c.getMatrices().popMatrix();
   }

   private static void drawJump(DrawContext c, int style, int cx, int cy, int size, int a, float time) {
      EffectStyles.Style st = EffectStyles.jump(style);
      for (int i = 0; i < 3; i++) {
         float t = ((time * 0.7F + i / 3.0F) % 1.0F);
         int s = Math.max(4, Math.round(size * (0.25F + 0.75F * t)));
         int al = Math.round(a * (1.0F - t));
         c.drawTexture(RenderPipelines.GUI_TEXTURED, st.texture(), cx - s / 2, cy - s / 2, 0, 0, s, s, st.width(), st.height(), st.width(), st.height(), al << 24 | accent());
      }
   }

   private static void drawChinaHat(DrawContext c, int cx, int cy, int a) {
      int col = a << 24 | accent();
      for (int i = 0; i < 12; i++) {
         int half = 2 + i * 2;
         c.fill(cx - half, cy - 8 + i, cx + half, cy - 7 + i, col);
      }
      c.fill(cx - 26, cy + 4, cx + 26, cy + 6, (int)(a * 0.6F) << 24 | accent());
   }

   private static void drawTrail(DrawContext c, int x, int y, int w, int h, int a, float time) {
      int acc = accent();
      for (int i = 0; i < 18; i++) {
         float t = i / 17.0F;
         int px = x + 6 + Math.round((w - 12) * t);
         int py = y + h / 2 + Math.round((float)Math.sin(t * 6.0F + time * 3.0F) * (h * 0.22F));
         int s = 1 + Math.round(3 * t);
         c.fill(px - s, py - s, px + s, py + s, Math.round(a * t) << 24 | acc);
      }
   }

   /** Little animated weather scenes for the World Environment cards. */
   private static void drawEnv(DrawContext c, int type, int x, int y, int w, int h, int a, float time) {
      EnvTextures.ensure();
      if (type == 5) {
         drawThemeIcon(c, type, x, y, w, h, a, time);
         return;
      }
      int[][] sky = {{0x1E3A26, 0x3C6A3E}, {0x8FC3EA, 0xF4E4EC}, {0x46505E, 0x77828F}, {0x7FA9CC, 0xF0D6AE}, {0x6F8BA8, 0xD2DEEA},
         {0, 0}, {0x141A26, 0x353D4C}, {0x9AA6B4, 0xE4EAF0}, {0x070D1C, 0x17283A}, {0x140C0A, 0x52200E}};
      int t0 = Math.max(0, Math.min(sky.length - 1, type));
      c.fillGradient(x, y, x + w, y + h, a << 24 | sky[t0][0], a << 24 | sky[t0][1]);
      c.enableScissor(x, y, x + w, y + h);
      int span = Math.max(1, w - 16);
      switch (type) {
         case 0 -> {
            // Bills flip and sway down, coins drop faster and spin
            for (int i = 0; i < 8; i++) {
               boolean coin = i % 3 == 2;
               float t = (time * (coin ? 0.42F : 0.24F) + i * 0.173F) % 1.0F;
               float px = x + 8 + (i * 37) % span + (float)Math.sin(time * 1.6F + i) * 5.0F;
               float py = y - 12 + t * (h + 24);
               envPiece(c, coin ? EnvTextures.COIN : EnvTextures.BILL, px, py, coin ? 9 : 18, coin ? 9 : 8,
                  coin ? 0.0F : (float)Math.sin(time * 1.9F + i) * 0.5F, (float)Math.cos(time * (coin ? 6.0F : 2.4F) + i), a, 0xFFFFFF);
            }
         }
         case 1 -> {
            // Single petals with a few whole blossoms, fluttering
            for (int i = 0; i < 10; i++) {
               boolean blossom = i % 4 == 3;
               float t = (time * (blossom ? 0.2F : 0.16F) + i * 0.131F) % 1.0F;
               float px = x + 6 + (i * 41) % span + (float)Math.sin(time * 1.4F + i * 1.3F) * 8.0F;
               float py = y - 12 + t * (h + 24);
               envPiece(c, blossom ? EnvTextures.SAKURA : EnvTextures.PETAL, px, py, blossom ? 12 : 7, blossom ? 12 : 9,
                  (float)Math.sin(time * 2.0F + i) * 0.8F, (float)Math.cos(time * 1.7F + i), a, 0xFFFFFF);
            }
         }
         case 2 -> {
            envRain(c, x, y, w, h, a, time, 34, 0xB8CCE6, 1.5F, 0.25F);
            envSplashes(c, x, y, w, h, a, time);
         }
         case 3 -> {
            // Maple, oak and birch leaves
            Identifier[] leaves = {EnvTextures.MAPLE, EnvTextures.OAK, EnvTextures.BIRCH};
            int[][] dims = {{13, 13}, {10, 13}, {8, 10}};
            for (int i = 0; i < 9; i++) {
               int k = i % 3;
               float t = (time * (0.17F + k * 0.03F) + i * 0.149F) % 1.0F;
               float px = x + 8 + (i * 37) % span + (float)Math.sin(time * 1.3F + i * 1.1F) * 9.0F;
               float py = y - 14 + t * (h + 28);
               envPiece(c, leaves[k], px, py, dims[k][0], dims[k][1], (float)Math.sin(time * 1.6F + i) * 0.9F, (float)Math.cos(time * 1.5F + i * 0.7F), a, 0xFFFFFF);
            }
         }
         case 4 -> {
            c.fill(x, y + h - 6, x + w, y + h, a << 24 | 0xF2F6FA);
            for (int i = 0; i < 24; i++) {
               float t = (time * (0.12F + i % 4 * 0.02F) + i * 0.071F) % 1.0F;
               int px = x + 4 + (i * 29) % Math.max(1, w - 8) + Math.round((float)Math.sin(time * 1.1F + i) * 4.0F);
               int py = y - 4 + Math.round(t * (h + 4));
               int s = 1 + i % 2;
               c.fill(px, py, px + s, py + s, Math.round(a * 0.9F) << 24 | 0xFFFFFF);
            }
            for (int i = 0; i < 4; i++) {
               float t = (time * 0.1F + i * 0.25F) % 1.0F;
               float px = x + 12 + (i * 53) % Math.max(1, w - 24) + (float)Math.sin(time + i * 2.0F) * 6.0F;
               envPiece(c, EnvTextures.CRYSTAL, px, y - 8 + t * (h + 16), 11, 11, time * 0.6F + i, 1.0F, a, 0xFFFFFF);
            }
         }
         case 6 -> {
            // Storm: driving rain, and now and then lightning lights up the sky
            float fl = (time * 0.42F) % 1.0F;
            float flash = fl < 0.06F ? 1.0F - fl / 0.06F : fl > 0.1F && fl < 0.15F ? 0.6F * (1.0F - (fl - 0.1F) / 0.05F) : 0.0F;
            if (flash > 0.0F) {
               c.fill(x, y, x + w, y + h, Math.round(a * flash * 0.35F) << 24 | 0xE6EEFF);
               int px = x + w * 2 / 3, py = y;
               int[] zig = {-5, 6, -7, 5, -4, 6, -3};
               for (int s = 0; s < zig.length && py < y + h - 8; s++) {
                  int nx = px + zig[s], ny = py + 8;
                  for (int k = 0; k <= 8; k++) {
                     int lx = px + (nx - px) * k / 8;
                     c.fill(lx - 1, py + k, lx + 1, py + k + 1, Math.round(a * Math.min(1.0F, flash * 1.5F)) << 24 | 0xDDEBFF);
                  }
                  px = nx;
                  py = ny;
               }
            }
            envRain(c, x, y, w, h, a, time, 48, 0x9FB0C8, 2.0F, 0.45F);
            envSplashes(c, x, y, w, h, a, time);
         }
         case 7 -> {
            // Blizzard: snow flying sideways, wind streaks and a white ground
            c.fill(x, y + h - 7, x + w, y + h, a << 24 | 0xF4F7FA);
            for (int i = 0; i < 4; i++) {
               float t = (time * 0.9F + i * 0.31F) % 1.0F;
               int lx = x - 30 + Math.round(t * (w + 60)), ly = y + 10 + (i * 23) % Math.max(1, h - 20);
               c.fill(lx, ly, lx + 22, ly + 1, Math.round(a * 0.35F) << 24 | 0xFFFFFF);
            }
            for (int i = 0; i < 44; i++) {
               float t = (time * (0.5F + i % 5 * 0.07F) + i * 0.083F) % 1.0F;
               int px = x - 10 + Math.round((i * 53 + t * (w + 30)) % (w + 20));
               int py = y - 5 + Math.round((i * 31 + t * h * 0.55F) % (h + 10));
               int s = 1 + i % 3 / 2;
               c.fill(px, py, px + s, py + s, Math.round(a * (0.6F + i % 3 * 0.15F)) << 24 | 0xFFFFFF);
            }
         }
         case 8 -> {
            // Fireflies: a night meadow with soft blinking lights
            for (int i = 0; i < w; i += 2) {
               int gh = 6 + Math.round((float)Math.sin(i * 0.7F) * 2.0F + (float)Math.sin(i * 0.23F) * 3.0F);
               c.fill(x + i, y + h - gh, x + i + 2, y + h, a << 24 | 0x08120C);
            }
            for (int i = 0; i < 12; i++) {
               int px = x + Math.round(w * (0.5F + 0.42F * (float)Math.sin(time * 0.31F * (1.0F + i % 3 * 0.2F) + i * 1.7F)));
               int py = y + Math.round(h * (0.55F + 0.3F * (float)Math.sin(time * 0.43F + i * 2.3F)));
               float blink = Math.max(0.0F, (float)Math.sin(time * (1.6F + i % 4 * 0.35F) + i * 1.3F));
               blink *= blink;
               int ga = Math.round(a * (0.12F + 0.88F * blink));
               drawGlow(c, px, py, 5 + Math.round(blink * 3.0F), ga, i % 3 == 0 ? 0xFFE46A : 0xC6FF5A);
               c.fill(px, py, px + 1, py + 1, ga << 24 | 0xF4FFC8);
            }
         }
         case 9 -> {
            // Embers: sparks rising and cooling, a little ash drifting down
            drawGlow(c, x + w / 2, y + h + 6, Math.max(20, w / 2), Math.round(a * 0.5F), 0xFF5A1E);
            for (int i = 0; i < 16; i++) {
               float t = (time * (0.22F + i % 4 * 0.05F) + i * 0.137F) % 1.0F;
               int px = x + 4 + (i * 41) % Math.max(1, w - 8) + Math.round((float)Math.sin(t * 6.0F + i) * 4.0F);
               int py = y + h + 4 - Math.round(t * (h + 10));
               int col = envMix(0xFFD27A, 0xC0280A, t);
               int ea = Math.round(a * (1.0F - t * t));
               drawGlow(c, px, py, 4, ea, col);
               c.fill(px, py, px + 2, py + 2, ea << 24 | col);
            }
            for (int i = 0; i < 5; i++) {
               float t = (time * 0.12F + i * 0.2F) % 1.0F;
               int px = x + 10 + (i * 47) % Math.max(1, w - 20) + Math.round((float)Math.sin(time + i) * 5.0F);
               c.fill(px, y - 4 + Math.round(t * (h + 8)), px + 2, y - 2 + Math.round(t * (h + 8)), Math.round(a * 0.7F) << 24 | 0x8A8580);
            }
         }
         default -> {
         }
      }
      c.disableScissor();
   }

   /** One falling piece on a weather card, centered on px,py: turned by rot and squashed sideways by flip to look like it tumbles. */
   private static void envPiece(DrawContext c, Identifier tex, float px, float py, int pw, int ph, float rot, float flip, int a, int rgb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(px, py);
      c.getMatrices().rotate(rot);
      c.getMatrices().scale(Math.max(0.15F, Math.abs(flip)), 1.0F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, -pw / 2, -ph / 2, 0, 0, pw, ph, 64, 64, 64, 64, a << 24 | rgb);
      c.getMatrices().popMatrix();
   }

   /** Slanted rain streaks. */
   private static void envRain(DrawContext c, int x, int y, int w, int h, int a, float time, int n, int rgb, float speed, float slant) {
      for (int i = 0; i < n; i++) {
         float t = (time * speed * (0.85F + i % 3 * 0.1F) + i * 0.091F) % 1.0F;
         float px = x - 10 + (i * 29) % (w + 20) + t * slant * h;
         float py = y - 10 + t * (h + 14);
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(px, py);
         c.getMatrices().rotate(-slant * 0.9F);
         c.fill(0, 0, 1, 8, Math.round(a * 0.75F) << 24 | rgb);
         c.getMatrices().popMatrix();
      }
   }

   /** Splash rings spreading on the ground. */
   private static void envSplashes(DrawContext c, int x, int y, int w, int h, int a, float time) {
      for (int i = 0; i < 5; i++) {
         float t = (time * 1.3F + i * 0.23F) % 1.0F;
         int s = 2 + Math.round(t * 10.0F);
         int rx = x + 10 + (i * 47) % Math.max(1, w - 20), ry = y + h - 5;
         c.drawTexture(RenderPipelines.GUI_TEXTURED, EnvTextures.RING, rx - s, ry - s / 3, 0, 0, s * 2, Math.max(2, s * 2 / 3), 64, 64, 64, 64, Math.round(a * (1.0F - t) * 0.8F) << 24 | 0xDCE8FF);
      }
   }

   private static int envMix(int p, int q, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((p >> 16 & 255) + ((q >> 16 & 255) - (p >> 16 & 255)) * t);
      int g = (int)((p >> 8 & 255) + ((q >> 8 & 255) - (p >> 8 & 255)) * t);
      int b = (int)((p & 255) + ((q & 255) - (p & 255)) * t);
      return r << 16 | g << 8 | b;
   }

   /** Grass blades swaying with little flowers popping up and down. */
   private static void drawMeadow(DrawContext c, int x, int y, int w, int h, int a, float time) {
      c.fillGradient(x, y, x + w, y + h, a << 24 | 0x8CCBF0, a << 24 | 0xD8F0FF);
      c.fill(x, y + h - 16, x + w, y + h, a << 24 | 0x4E9A34);
      int[] cols = {0xFFFFFF, 0xF9B8D0, 0xF27BAE, 0xD9327E, 0xE8442E, 0xF5D33C};
      for (int i = 0; i < 26; i++) {
         int bx = x + 2 + (i * 37) % Math.max(1, w - 4);
         int bh = 8 + (i * 13) % 10;
         int sway = Math.round((float)Math.sin(time * 2.0F + i) * 2.0F);
         for (int k = 0; k < bh; k++) {
            int ox = sway * k / bh;
            c.fill(bx + ox, y + h - 6 - k, bx + ox + 1, y + h - 5 - k, a << 24 | (k < bh / 2 ? 0x3E8A2A : 0x6CC24A));
         }
      }
      for (int i = 0; i < 7; i++) {
         float pop = (float)Math.sin(time * 1.5F + i * 0.9F) * 0.5F + 0.5F;
         int fx = x + 6 + (i * 29) % Math.max(1, w - 12), fy = y + h - 14 - (i % 3) * 5;
         int r = 2 + Math.round(pop * 2.0F);
         GuiStyle.roundedRect(c, fx - r, fy - r, r * 2, r * 2, r, a << 24 | cols[i % cols.length]);
         c.fill(fx, fy, fx + 1, fy + 1, a << 24 | 0xF5C430);
      }
   }

   /** Little animated scenes for the kill effect cards. */
   private static void drawKillIcon(DrawContext c, int kind, int x, int y, int w, int h, int a, float time) {
      int cx = x + w / 2, cy = y + h / 2;
      float loop = (time * 0.6F) % 1.0F;
      if (kind >= com.voidcyan.client.module.KillFxExtra.FIRST) {
         drawKillIconExtra(c, kind, cx, cy, a, loop, time);
         return;
      }
      switch (kind) {
         case KillEffects.PORTAL -> {
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(cx, cy + 12);
            c.getMatrices().scale(1.0F, 0.35F);
            drawGlow(c, 0, 0, 32, a, 0x8A3CFF);
            GuiStyle.roundedRect(c, -21, -21, 42, 42, 21, a << 24 | 0xB46CFF);
            GuiStyle.roundedRect(c, -18, -18, 36, 36, 18, a << 24 | 0x050208);
            c.getMatrices().popMatrix();
            int sink = Math.round(Math.max(0.0F, loop - 0.3F) / 0.7F * 22);
            c.enableScissor(x, y, x + w, cy + 12);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 14 + sink, 16, a << 24 | 0xE0E0E0);
            // Two ringed tentacles hooked onto the figure
            for (int side = -1; side <= 1; side += 2) {
               for (int i = 0; i < 9; i++) {
                  float u = i / 8.0F;
                  int px = cx + side * Math.round(20 - 14 * u - (float)Math.sin(u * 3.0F) * 4);
                  int py = cy + 12 - Math.round(u * 20) + sink;
                  int col = i % 3 == 2 ? 0xE0883A : 0x5E38A0;
                  c.fill(px - 2, py - 2, px + 2, py + 2, a << 24 | col);
               }
            }
            c.disableScissor();
         }
         case KillEffects.DUST -> {
            for (int i = 0; i < 18; i++) {
               float d = (loop + i * 0.055F) % 1.0F;
               int px = cx - 6 + (i % 4) * 4 + Math.round(d * 30), py = cy - 14 + (i / 4) * 5 - Math.round(d * 6);
               int s = Math.max(1, 3 - Math.round(d * 3));
               c.fill(px, py, px + s, py + s, Math.round(a * (1.0F - d)) << 24 | (i % 3 == 0 ? 0x3A3028 : 0xC89A6A));
            }
         }
         case KillEffects.SWORDS -> {
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 9, cy - 12, 18, a << 24 | 0xE0E0E0);
            for (int i = 0; i < 3; i++) {
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(cx - 6 + i * 6, cy - 4 + i * 2);
               c.getMatrices().rotate(-0.7F + i * 0.25F);
               c.fill(-1, -16, 1, 2, a << 24 | 0xB8D4EC);
               c.fill(-4, 2, 4, 3, a << 24 | 0xE6B84A);
               c.fill(-1, 3, 1, 7, a << 24 | 0x6A4026);
               c.getMatrices().popMatrix();
            }
         }
         case KillEffects.ICE -> {
            if (loop < 0.5F) {
               GuiStyle.roundedRect(c, cx - 10, cy - 16, 20, 32, 2, Math.round(a * 0.55F) << 24 | 0xBFE6FF);
               GuiStyle.roundedOutline(c, cx - 10, cy - 16, 20, 32, 2, a << 24 | 0xFFFFFF);
               GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 7, cy - 12, 14, a << 24 | 0x9FC8E8);
            } else {
               float d = (loop - 0.5F) * 2.0F;
               for (int i = 0; i < 10; i++) {
                  double ang = i * 0.63;
                  int px = cx + (int)(Math.cos(ang) * d * 26), py = cy + (int)(Math.sin(ang) * d * 16 + d * d * 10);
                  c.fill(px - 2, py - 2, px + 2, py + 2, Math.round(a * (1.0F - d)) << 24 | 0xD6F0FF);
               }
            }
         }
         case KillEffects.SHATTER -> {
            if (loop < 0.35F) {
               GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 9, cy - 12, 18, a << 24 | 0x9FF4FF);
            } else {
               float d = (loop - 0.35F) / 0.65F;
               for (int i = 0; i < 14; i++) {
                  int px = cx - 8 + (i % 4) * 5 + (int)((i % 4 - 1.5F) * d * 8), py = cy - 12 + (i / 4) * 6 + (int)(d * d * 20);
                  c.fill(px, py, px + 4, py + 2, Math.round(a * (1.0F - d)) << 24 | (i % 2 == 0 ? 0x6FF4FF : 0xC8FFFF));
               }
            }
         }
         case KillEffects.RIFT -> {
            float open = loop < 0.15F ? loop / 0.15F : loop > 0.7F ? Math.max(0.0F, 1.0F - (loop - 0.7F) / 0.2F) : 1.0F;
            int hw = Math.max(1, Math.round(5 * open));
            drawGlow(c, cx, cy, Math.round(20 * open) + 1, a, 0x2CE0FF);
            for (int i = 0; i < 12; i++) {
               int py = cy - 22 + i * 4, jx = (i % 2 == 0 ? 2 : -2);
               int sw = Math.max(1, Math.round(hw * (float)Math.sin(Math.PI * (i + 0.5F) / 12)));
               c.fill(cx + jx - sw - 1, py, cx + jx + sw + 1, py + 4, a << 24 | 0x5FF0FF);
               c.fill(cx + jx - sw, py, cx + jx + sw, py + 4, a << 24 | 0x020407);
            }
         }
         case KillEffects.GHOST -> {
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 6, 16, a << 24 | 0x707070);
            int rise = Math.round(loop * 18);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 10 - rise, 16, Math.round(a * 0.6F * (1.0F - loop)) << 24 | 0x5FF0FF);
         }
         case KillEffects.WAVE -> {
            for (int ring = 0; ring < 2; ring++) {
               float d = (loop + ring * 0.3F) % 1.0F;
               int r = 4 + Math.round(d * 28);
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(cx, cy + 10);
               c.getMatrices().scale(1.0F, 0.35F);
               GuiStyle.roundedOutline(c, -r, -r, r * 2, r * 2, r, Math.round(a * (1.0F - d)) << 24 | 0x5FF0FF);
               c.getMatrices().popMatrix();
            }
         }
         case KillEffects.CHICKEN -> {
            int run = Math.round(loop * 34) - 10;
            // A little chicken: white body, red comb, orange beak and legs
            int bx = cx + run, by = cy + 2 + (int)(Math.abs(Math.sin(time * 14)) * 2);
            c.fill(bx - 5, by - 6, bx + 5, by + 2, a << 24 | 0xF4F4F4);
            c.fill(bx + 3, by - 11, bx + 8, by - 5, a << 24 | 0xF4F4F4);
            c.fill(bx + 5, by - 13, bx + 7, by - 11, a << 24 | 0xD8202A);
            c.fill(bx + 8, by - 9, bx + 10, by - 7, a << 24 | 0xF2A030);
            c.fill(bx - 2, by + 2, bx - 1, by + 6, a << 24 | 0xF2A030);
            c.fill(bx + 1, by + 2, bx + 2, by + 6, a << 24 | 0xF2A030);
         }
         case KillEffects.GRAVE -> {
            int rise = Math.round(Math.min(1.0F, loop * 3.0F) * 22);
            c.enableScissor(x, y, x + w, cy + 14);
            int gy = cy + 14 - rise;
            GuiStyle.roundedRect(c, cx - 10, gy, 20, 26, 8, a << 24 | 0x8C8C90);
            c.fill(cx - 1, gy + 4, cx + 1, gy + 12, a << 24 | 0x5A5A60);
            c.fill(cx - 4, gy + 6, cx + 4, gy + 8, a << 24 | 0x5A5A60);
            c.disableScissor();
            c.fill(cx - 16, cy + 14, cx + 16, cy + 16, a << 24 | 0x4E8A2A);
         }
         case KillEffects.BEAM -> {
            c.fillGradient(cx - 9, y, cx + 9, cy + 14, 0x00FFD878, a << 24 | 0xFFD878);
            c.fillGradient(cx - 3, y, cx + 3, cy + 14, 0x40FFFFFF, a << 24 | 0xFFFFFF);
            int lift = Math.round(loop * 26);
            GuiStyle.sidebarIcon(c, VcIcons.PERSON, cx - 8, cy - 6 - lift, 16, Math.round(a * (1.0F - loop * 0.6F)) << 24 | 0xFFFFFF);
            drawGlow(c, cx, cy + 14, 14, a, 0xFFD878);
         }
         default -> {
            drawGlow(c, cx, cy, 26, a, 0x8A3CFF);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(cx, cy);
            c.getMatrices().scale(1.0F, 0.35F);
            c.getMatrices().rotate(time * 2.0F);
            GuiStyle.roundedOutline(c, -18, -18, 36, 36, 18, a << 24 | 0xB46CFF);
            c.getMatrices().popMatrix();
            GuiStyle.roundedRect(c, cx - 7, cy - 7, 14, 14, 7, a << 24 | 0x050208);
            for (int i = 0; i < 6; i++) {
               double ang = time * 3.0 + i * 1.05;
               float r = 22.0F * (1.0F - (loop + i / 6.0F) % 1.0F);
               c.fill(cx + (int)(Math.cos(ang) * r), cy + (int)(Math.sin(ang) * r * 0.5F), cx + (int)(Math.cos(ang) * r) + 2, cy + (int)(Math.sin(ang) * r * 0.5F) + 2, a << 24 | 0xD8C0FF);
            }
         }
      }
   }

   private static void falling(DrawContext c, Identifier tex, int x, int y, int w, int h, int a, float time, int size, int tint) {
      for (int i = 0; i < 5; i++) {
         float t = (time * 0.22F + i * 0.2F) % 1.0F;
         int px = x + 6 + (i * 41) % Math.max(1, w - 20) + Math.round((float)Math.sin(time + i) * 4.0F);
         int py = y - size + Math.round(t * (h + size));
         c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, px, py, 0, 0, size, size, 64, 64, 64, 64, a << 24 | tint);
      }
   }

   /** Little animated scenes for Lightning, Orbs and the world themes. */
   private static void drawThemeIcon(DrawContext c, int type, int x, int y, int w, int h, int a, float time) {
      int[][] sky = {{0x0E1020, 0x24203A}, {0x080C18, 0x141A2E}, {0x7EC8F0, 0xCDEBFF}, {0x46525E, 0x7A8794}, {0xE7A35A, 0xF6D29A},
         {0xA8C8DC, 0xE8F2F8}, {0xFFC6DC, 0xFFEAF2}, {0x070B1C, 0x14243A}};
      int idx = Math.max(0, Math.min(sky.length - 1, type - 5));
      c.fillGradient(x, y, x + w, y + h, a << 24 | sky[idx][0], a << 24 | sky[idx][1]);
      EnvTextures.ensure();
      switch (type) {
         case 5 -> {
            float flash = (time % 2.2F) < 0.12F ? 1.0F : 0.0F;
            if (flash > 0) c.fill(x, y, x + w, y + h, (int)(a * 0.25F) << 24 | 0xFFFFFF);
            int px = x + w / 2, py = y + 2;
            int[] zig = {6, -5, 7, -6, 5, -4};
            for (int s = 0; s < zig.length; s++) {
               int nx = px + zig[s], ny = py + 9;
               for (int k = 0; k <= 9; k++) {
                  int lx = px + (nx - px) * k / 9;
                  c.fill(lx - 1, py + k, lx + 1, py + k + 1, a << 24 | 0xBFD8FF);
               }
               px = nx;
               py = ny;
            }
         }
         case 6 -> {
            int[] cols = {0xFF8A2A, 0x5CFF7A, 0x3CD8FF};
            for (int i = 0; i < 3; i++) {
               int ox = x + w / 4 + i * w / 4, oy = y + h / 2 + Math.round((float)Math.sin(time * 1.4F + i * 2) * 6.0F);
               drawGlow(c, ox, oy, 14, a, cols[i]);
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(ox, oy);
               c.getMatrices().rotate(time * (0.8F + i * 0.3F));
               GuiStyle.roundedOutline(c, -6, -6, 12, 12, 0, a << 24 | cols[i]);
               GuiStyle.roundedOutline(c, -3, -3, 6, 6, 0, (int)(a * 0.6F) << 24 | cols[i]);
               c.getMatrices().popMatrix();
            }
         }
         case 7 -> {
            c.fill(x, y + h - 14, x + w, y + h, a << 24 | 0x5DB338);
            for (int i = 0; i < 3; i++) {
               int fx = x + w / 6 + i * w / 3, fy = y + h - 30 + (i % 2) * 6;
               c.fill(fx - 1, fy, fx + 1, y + h - 6, a << 24 | 0x3E8A2A);
               float sway = (float)Math.sin(time * 1.5F + i) * 1.5F;
               int hx = fx + Math.round(sway);
               GuiStyle.roundedRect(c, hx - 8, fy - 8, 16, 16, 8, a << 24 | 0xFFC928);
               GuiStyle.roundedRect(c, hx - 4, fy - 4, 8, 8, 4, a << 24 | 0x6B3A12);
            }
         }
         case 8 -> {
            GuiStyle.roundedRect(c, x + w / 2 - 22, y + h - 12, 44, 7, 3, (int)(a * 0.8F) << 24 | 0x9FB4C8);
            for (int i = 0; i < 14; i++) {
               float t = (time * 1.6F + i * 0.071F) % 1.0F;
               int px = x + 4 + (i * 29) % Math.max(1, w - 8);
               int py = y + Math.round(t * (h - 12)) - 4;
               c.fill(px, py, px + 1, py + 5, (int)(a * 0.8F) << 24 | 0xCFE2F5);
            }
            float rt = (time * 1.2F) % 1.0F;
            int rr = 2 + Math.round(rt * 10);
            GuiStyle.roundedOutline(c, x + w / 2 - rr, y + h - 9 - rr / 3, rr * 2, Math.max(2, rr * 2 / 3), Math.max(1, rr / 3), Math.round(a * (1.0F - rt)) << 24 | 0xFFFFFF);
         }
         case 9 -> falling(c, EnvTextures.MAPLE, x, y, w, h, a, time, 14, 0xFFFFFF);
         case 10 -> falling(c, EnvTextures.FLAKE, x, y, w, h, a, time, 10, 0xFFFFFF);
         case 11 -> falling(c, EnvTextures.SAKURA, x, y, w, h, a, time, 12, 0xFFFFFF);
         default -> {
            for (int i = 0; i < 9; i++) {
               float blink = (float)Math.pow(Math.max(0.0, Math.sin(time * 1.3 + i * 1.7)), 2.0);
               int fx = x + 6 + (i * 37) % Math.max(1, w - 12), fy = y + 10 + (i * 23) % Math.max(1, h - 20) + Math.round((float)Math.sin(time + i) * 3.0F);
               drawGlow(c, fx, fy, 6, Math.round(a * blink), 0xD6FF5A);
            }
         }
      }
   }

   // ---- input ----

   public boolean click(double mx, double my, int button) {
      if (this.renamingId >= 0) this.finishRename();
      this.prevArm = this.deleteArm;
      this.deleteArm = -1;
      this.prevOverArm = this.overArm;
      this.overArm = -1;
      if (button == 1) {
         for (Hit h : this.rightHits) {
            if (GuiStyle.inRect(mx, my, h.x(), h.y(), h.w(), h.h())) {
               h.action().run();
               return true;
            }
         }
         return false;
      }
      if (button != 0) return false;
      for (SliderHit s : this.sliderHits) {
         if (mx >= s.x() - 4 && mx <= s.x() + s.w() + 4 && my >= s.y() && my <= s.y() + 14) {
            this.dragSlider = s.set();
            this.dragSliderX = s.x();
            this.dragSliderW = s.w();
            s.set().accept(Math.max(0.0, Math.min(1.0, (mx - s.x()) / Math.max(1, s.w()))));
            return true;
         }
      }
      for (Hit h : this.hits) {
         if (GuiStyle.inRect(mx, my, h.x(), h.y(), h.w(), h.h())) {
            this.dragLastX = mx;
            h.action().run();
            this.items = null;
            VoidCyanClient.saveConfig();
            return true;
         }
      }
      return false;
   }

   public boolean drag(double mx) {
      if (this.dragSlider != null) {
         this.dragSlider.accept(Math.max(0.0, Math.min(1.0, (mx - this.dragSliderX) / Math.max(1, this.dragSliderW))));
         return true;
      }
      if (this.dragStage) {
         this.yawTarget += (float)(mx - this.dragLastX) * 1.4F;
         this.yaw = this.yawTarget;
         this.dragLastX = mx;
         return true;
      }
      return false;
   }

   public boolean release() {
      boolean was = this.dragSlider != null || this.dragStage;
      this.dragSlider = null;
      this.dragStage = false;
      return was;
   }

   public boolean scroll(double mx, double my, double amount) {
      if (!GuiStyle.inRect(mx, my, this.gridX, this.gridY, this.gridW, this.gridH) || this.cat == CAT_SETTINGS || this.cat == CAT_EMOTES) return false;
      this.gridScrollTarget = Math.max(0, Math.min(this.gridMax, this.gridScrollTarget - (float)amount * 30.0F));
      return true;
   }
}
