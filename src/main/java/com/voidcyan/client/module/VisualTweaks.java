package com.voidcyan.client.module;

import com.voidcyan.client.screen.StyleFields;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Options of the Overlays and Visual screens: Low Shield, Shield Status, Shield Fixes, Low Fire, the Custom FOV extras
 * and the per-particle switches. Every public static field is saved with the config (prefix "vt.").
 */
public final class VisualTweaks {
   private VisualTweaks() {
   }

   // ---- Low Shield (first person) ----
   public static boolean lowShield = false;
   /** Up / down, in hundredths of the shield's height (negative = lower). */
   public static int shieldHeight = -35;
   /** Toward the screen edge (positive) or the middle (negative). */
   public static int shieldSide = 0;
   public static int shieldScale = 100;
   public static int shieldOpacity = 100;
   public static boolean shieldTint = false;
   public static int shieldTintColor = 0x9AD7FF;

   // ---- Shield Status: color the shield by what it can do right now ----
   public static boolean shieldStatus = false;
   public static int statusReadyColor = 0x7CFF8A;
   public static boolean statusShowRaising = true;
   public static int statusRaisingColor = 0xFFD966;
   public static int statusBlockingColor = 0x66D9FF;
   public static int statusDisabledColor = 0xFF5A5A;
   /** Fade from the disabled color back to ready while the cooldown runs out. */
   public static boolean statusSmooth = true;
   /** How strongly the status color tints the shield texture. */
   public static int statusStrength = 75;

   // ---- Shield Fixes ----
   public static boolean shieldFixes = false;
   /** The shield only looks raised once it really blocks (after its 0.25 s raise delay). */
   public static boolean fixBlockDelay = true;
   /** Same for other players' shields (third person arm pose and model). */
   public static boolean fixOthers = true;
   /** Play the block sound when a hit lands on your raised shield but the server sent none. */
   public static boolean fixBlockSound = true;
   /** Play the shield-disabled sound when an axe disables your shield but the server sent none. */
   public static boolean fixDisableSound = true;

   // ---- Low Fire ----
   public static boolean lowFire = false;
   /** How far the flames sit lower, in GUI pixels. */
   public static int fireLower = 40;
   public static int fireOpacity = 90;
   public static int fireScale = 100;
   public static boolean fireTint = false;
   public static int fireTintColor = 0xFF8A3D;

   // ---- Custom FOV extras ----
   /** Sprinting, speed effects and bows still change a custom FOV. */
   public static boolean dynamicFov = true;
   public static int dynamicFovStrength = 100;
   /** Keep the underwater / death FOV effects on top of a custom FOV. */
   public static boolean fovEffects = true;
   public static boolean handFov = false;
   public static int handFovValue = 70;

   // ---- Particles ----
   /** Particle ids switched off, comma separated. */
   public static String hiddenParticles = "";
   private static Set<ParticleType<?>> hiddenTypes = Collections.emptySet();
   private static String hiddenFor = null;

   public static void save(java.util.Properties props) {
      StyleFields.save(VisualTweaks.class, "vt.", props);
   }

   public static void load(java.util.Properties props) {
      StyleFields.load(VisualTweaks.class, "vt.", props);
   }

   // ---- particle switches ----

   /** True when this particle type is switched off. */
   public static boolean particleHidden(ParticleType<?> type) {
      if (hiddenParticles.isEmpty()) return false;
      if (!hiddenParticles.equals(hiddenFor)) {
         Set<ParticleType<?>> set = Collections.newSetFromMap(new IdentityHashMap<>());
         for (String s : hiddenParticles.split(",")) {
            Identifier id = Identifier.tryParse(s.trim());
            if (id != null && Registries.PARTICLE_TYPE.containsId(id)) set.add(Registries.PARTICLE_TYPE.get(id));
         }

         hiddenTypes = set;
         hiddenFor = hiddenParticles;
      }

      return hiddenTypes.contains(type);
   }

   public static boolean particleHidden(Identifier id) {
      return ("," + hiddenParticles + ",").contains("," + id + ",");
   }

   public static void setParticleHidden(Identifier id, boolean hidden) {
      Set<String> ids = new TreeSet<>();
      for (String s : hiddenParticles.split(",")) {
         if (!s.isBlank()) ids.add(s.trim());
      }

      if (hidden) ids.add(id.toString());
      else ids.remove(id.toString());
      hiddenParticles = String.join(",", ids);
   }

   public static int hiddenParticleCount() {
      return hiddenParticles.isEmpty() ? 0 : hiddenParticles.split(",").length;
   }
}
