package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** Attack Aura settings: the marker on your attack target (style, marker / orbs) and its look. */
public class TargetIndicatorSettingsScreen extends BaseSettingsScreen {
   private static final String[] STYLE_OPTIONS = new String[]{"CLASSIC", "LOCKON", "ORBS", "SPIRAL", "HOLOGRAM", "PLUS", "HELIX", "ATOM", "SIGIL", "CROWN", "CAGE",
      "VORTEX", "PULSE", "SCOPE"};
   private static final String[] MARKER_OPTIONS = new String[]{"MARKER", "CLASSIC", "RETICLE", "SIMPLE", "TECH", "START", "WEIRD"};
   private static final String[] ORB_OPTIONS = new String[]{"ORBS", "AMETHYST", "RINGS", "RUNES"};
   private static final String[] POSITION_OPTIONS = new String[]{"ABOVE", "MIDDLE", "UNDER"};
   private static final String[] COLOR_MODE_OPTIONS = new String[]{"1 COLOR", "2 COLORS", "RAINBOW", "HEALTH"};

   public TargetIndicatorSettingsScreen(Screen parent) {
      super(parent, "Attack Aura Settings");
   }

   /** Display name of a saved option (older configs use other names for some). */
   private static String label(String id) {
      if (id == null) return "";
      return switch (id.toUpperCase()) {
         case "LEGACY", "CLASSIC" -> "Classic";
         case "SOUL", "ORBS" -> "Orbs";
         case "SPIRAL" -> "Spiral";
         case "TOPKA", "LINES", "HOLOGRAM", "SCANNER" -> "Hologram";
         case "PLUS" -> "Plus";
         case "HELIX" -> "Helix";
         case "ATOM" -> "Atom";
         case "SIGIL" -> "Sigil";
         case "CROWN" -> "Crown";
         case "CAGE" -> "Cage";
         case "VORTEX" -> "Vortex";
         case "PULSE" -> "Pulse";
         case "SCOPE" -> "Scope";
         case "LOCKON", "LOCK-ON", "BRACKETS" -> "Lock-On";
         case "HEALTH" -> "Health";
         case "MARKER" -> "Marker";
         case "BO", "RETICLE" -> "Reticle";
         case "SIMPLE" -> "Simple";
         case "SCIFI", "TECH" -> "Tech";
         case "JEKA", "START", "STAR", "BADGE" -> "Start";
         case "VEGAS", "WEIRD", "NEON" -> "Weird";
         case "AMETHYST", "SHARDS" -> "Amethyst";
         case "RINGS" -> "Rings";
         case "RUNES" -> "Runes";
         case "ABOVE" -> "Above";
         case "MIDDLE" -> "Middle";
         case "UNDER" -> "Under";
         case "1 COLOR", "ONE COLOR" -> "1 Color";
         case "2 COLORS", "TWO COLORS" -> "2 Colors";
         case "RAINBOW" -> "Rainbow";
         default -> id;
      };
   }

   private static String[] labels(String[] ids) {
      String[] out = new String[ids.length];
      for (int i = 0; i < ids.length; i++) out[i] = label(ids[i]);
      return out;
   }

   /** The saved id for a picked display name. */
   private static String id(String[] ids, String picked) {
      for (String id : ids) if (label(id).equals(picked)) return id;
      return ids[0];
   }

   private static boolean styleIs(String... names) {
      String s = label(VoidCyanClient.attackIndicatorStyle == null ? "CLASSIC" : VoidCyanClient.attackIndicatorStyle);
      for (String n : names) if (s.equals(n)) return true;
      return false;
   }

   private static boolean isAmethyst() {
      return "Amethyst".equals(label(VoidCyanClient.targetIndicatorOrbType));
   }

   private static String colorMode() {
      return label(VoidCyanClient.targetIndicatorColorMode == null ? "RAINBOW" : VoidCyanClient.targetIndicatorColorMode);
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.ATTACK_AURA));
      this.addSection("Marker");
      this.addBoolean("Marker Enabled", () -> VoidCyanClient.attackIndicatorEnabled, v -> VoidCyanClient.attackIndicatorEnabled = v);
      this.addDropdown("Style", () -> labels(STYLE_OPTIONS), () -> label(VoidCyanClient.attackIndicatorStyle == null ? "CLASSIC" : VoidCyanClient.attackIndicatorStyle),
         v -> VoidCyanClient.attackIndicatorStyle = id(STYLE_OPTIONS, v));
      this.desc("Helix and Atom wrap glowing ribbons and orbits around your target. Sigil: seals under it and over its head. Crown: spikes over its head. "
         + "Cage: bars of light. Vortex: a whirlwind. Pulse: heartbeat ripples. Scope: a reticle.");
      this.addDropdown("Marker", () -> labels(MARKER_OPTIONS), () -> label(VoidCyanClient.attackIndicatorLegacyTexture == null ? "MARKER" : VoidCyanClient.attackIndicatorLegacyTexture),
         v -> VoidCyanClient.attackIndicatorLegacyTexture = id(MARKER_OPTIONS, v));
      this.shownIf(() -> styleIs("Classic"));
      this.addDropdown("Orb Type", () -> labels(ORB_OPTIONS), () -> label(VoidCyanClient.targetIndicatorOrbType == null ? "ORBS" : VoidCyanClient.targetIndicatorOrbType),
         v -> VoidCyanClient.targetIndicatorOrbType = id(ORB_OPTIONS, v));
      this.shownIf(() -> styleIs("Orbs"));
      this.addBoolean("Floating", () -> isAmethyst() ? VoidCyanClient.amethystFloating : VoidCyanClient.orbFloating, v -> {
         if (isAmethyst()) VoidCyanClient.amethystFloating = v;
         else VoidCyanClient.orbFloating = v;
      });
      this.shownIf(() -> styleIs("Orbs") && ("Orbs".equals(label(VoidCyanClient.targetIndicatorOrbType)) || isAmethyst()));
      this.addIntSlider("Amount", 1, 20, () -> isAmethyst() ? VoidCyanClient.amethystFloatCount : VoidCyanClient.orbCount, v -> {
         if (isAmethyst()) VoidCyanClient.amethystFloatCount = v;
         else VoidCyanClient.orbCount = v;
      });
      this.shownIf(() -> styleIs("Orbs") && ("Orbs".equals(label(VoidCyanClient.targetIndicatorOrbType)) || isAmethyst()));
      this.addBoolean("All Entities", () -> VoidCyanClient.attackIndicatorAllowNonLiving, v -> VoidCyanClient.attackIndicatorAllowNonLiving = v);
      this.addBoolean("Always Active", () -> VoidCyanClient.attackIndicatorAlwaysActive, v -> VoidCyanClient.attackIndicatorAlwaysActive = v);
      this.addSlider("Live Time (s)", 0.5F, 10.0F, () -> VoidCyanClient.attackIndicatorLiveTime, v -> VoidCyanClient.attackIndicatorLiveTime = v);

      this.addSection("Look");
      this.addDropdown("Position", () -> labels(POSITION_OPTIONS), () -> label(VoidCyanClient.targetIndicatorPosition == null ? "MIDDLE" : VoidCyanClient.targetIndicatorPosition),
         v -> VoidCyanClient.targetIndicatorPosition = id(POSITION_OPTIONS, v));
      this.addSlider("Line Thickness", 0.5F, 5.0F, () -> VoidCyanClient.targetIndicatorLineThickness, v -> VoidCyanClient.targetIndicatorLineThickness = v);
      this.addSlider("Line Length", 0.2F, 2.5F, () -> VoidCyanClient.targetIndicatorLineLength, v -> VoidCyanClient.targetIndicatorLineLength = v);
      this.addTransparency("Transparency", 0.1F, 1.0F, () -> VoidCyanClient.targetIndicatorOpacity, v -> VoidCyanClient.targetIndicatorOpacity = v);
      this.addDropdown("Color Mode", () -> labels(COLOR_MODE_OPTIONS), TargetIndicatorSettingsScreen::colorMode,
         v -> VoidCyanClient.targetIndicatorColorMode = id(COLOR_MODE_OPTIONS, v));
      this.addColorPicker("Color", () -> VoidCyanClient.targetIndicatorColor1 & 0xFFFFFF, v -> VoidCyanClient.targetIndicatorColor1 = 0xFF000000 | v);
      this.shownIf(() -> !colorMode().equals("Rainbow") && !colorMode().equals("Health"));
      this.addColorPicker("Second Color", () -> VoidCyanClient.targetIndicatorColor2 & 0xFFFFFF, v -> VoidCyanClient.targetIndicatorColor2 = 0xFF000000 | v);
      this.shownIf(() -> colorMode().equals("2 Colors"));
      this.desc("Health: green at full health, turning red as your target gets low.");

      this.addSection("Effects");
      this.addBoolean("Glow", () -> VoidCyanClient.attackIndicatorGlow, v -> VoidCyanClient.attackIndicatorGlow = v);
      this.desc("A soft neon glow around the marker.");
      this.addBoolean("Hit Flash", () -> VoidCyanClient.attackIndicatorHitFlash, v -> VoidCyanClient.attackIndicatorHitFlash = v);
      this.desc("The marker pops and flashes red when your target takes damage.");
      this.addBoolean("Smooth Animations", () -> VoidCyanClient.attackIndicatorSmooth, v -> VoidCyanClient.attackIndicatorSmooth = v);
      this.desc("Locks on with a spin, glides between targets, fades out when lost.");
   }
}
