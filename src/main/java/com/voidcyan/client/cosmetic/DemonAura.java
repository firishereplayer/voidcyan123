package com.voidcyan.client.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;

/**
 * Auras: flames, soul fire, blood mist, shadow smoke, holy light or drifting feathers around your feet (and other
 * VoidCyan players'), as client-side particles.
 */
public final class DemonAura {
   private static final DustParticleEffect BLOOD = new DustParticleEffect(0x9A0A0A, 1.4F);
   private static final DustParticleEffect BLOOD_DARK = new DustParticleEffect(0x3A0204, 1.8F);
   private static final DustParticleEffect SHADOW = new DustParticleEffect(0x120A1A, 2.2F);
   private static final DustParticleEffect GOLD = new DustParticleEffect(0xFFD24A, 1.0F);
   private static final DustParticleEffect FEATHER = new DustParticleEffect(0xF8F8FF, 1.5F);
   private static final DustParticleEffect[] STARS = {new DustParticleEffect(0xFFFFFF, 0.7F), new DustParticleEffect(0x7FD8FF, 0.8F),
      new DustParticleEffect(0xB48CFF, 0.8F)};
   private static final DustParticleEffect PUMPKIN = new DustParticleEffect(0xFF8A1A, 1.0F);
   private static final DustParticleEffect[] KI_GOLD = {new DustParticleEffect(0xFFD830, 1.3F), new DustParticleEffect(0xFFF4A0, 1.0F)};
   private static final DustParticleEffect[] KI_BLUE = {new DustParticleEffect(0x3A9AFF, 1.3F), new DustParticleEffect(0xC8E8FF, 1.0F)};
   private static final DustParticleEffect[] KI_SILVER = {new DustParticleEffect(0xC8D8FF, 1.0F), new DustParticleEffect(0xFFFFFF, 0.8F)};
   private static final DustParticleEffect[] KI_EMBER = {new DustParticleEffect(0xFF7A1A, 1.3F), new DustParticleEffect(0xFFD24A, 1.0F)};
   private static final DustParticleEffect[] KI_WITCH = {new DustParticleEffect(0x5AE04A, 1.2F), new DustParticleEffect(0xB8FF8A, 0.9F)};
   private static final DustParticleEffect EMBER_ORB = new DustParticleEffect(0xFF3A2A, 2.0F);
   private static final DustParticleEffect CLOUD_DUST = new DustParticleEffect(0xF4F2FF, 1.6F);

   private DemonAura() {
   }

   /**
    * True while an aura spawns its particles: the particle switches (All Particles, per-particle, the Optimize cap)
    * are for the world's particles, not a cosmetic you turned on, so they let these through.
    */
   public static boolean spawning;

   /** Every client tick. */
   public static void tick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientWorld world = mc.world;
      if (mc.player == null || world == null || mc.isPaused()) return;
      for (PlayerEntity p : world.getPlayers()) {
         Loadout l = CosmeticSync.loadoutFor(p);
         if (l == null || l.aura < 0 || p.isInvisible() || p.isSpectator() || p.squaredDistanceTo(mc.player) > 48.0 * 48.0) continue;
         // Mid-transformation the aura hasn't appeared yet
         if (p == mc.player && Transform.hidesAura()) continue;
         spawning = true;
         try {
            spawn(world, p, l.aura);
         } finally {
            spawning = false;
         }
      }
   }

   private static void spawn(ClientWorld world, PlayerEntity p, int style) {
      Random r = world.random;
      switch (style) {
         case 1 -> {
            ring(world, p, r, ParticleTypes.SOUL_FIRE_FLAME, 2, 0.02, 0.05);
            if (r.nextFloat() < 0.12F) ring(world, p, r, ParticleTypes.SOUL, 1, 0.03, 0.06);
         }
         case 2 -> {
            ring(world, p, r, BLOOD, 3, 0.01, 0.04);
            if (r.nextFloat() < 0.4F) ring(world, p, r, BLOOD_DARK, 1, 0.0, 0.02);
            if (r.nextFloat() < 0.25F) ring(world, p, r, ParticleTypes.CRIMSON_SPORE, 1, 0.0, 0.02);
         }
         case 3 -> {
            ring(world, p, r, SHADOW, 3, 0.01, 0.03);
            if (r.nextFloat() < 0.35F) ring(world, p, r, ParticleTypes.LARGE_SMOKE, 1, 0.01, 0.03);
            if (r.nextFloat() < 0.06F) ring(world, p, r, ParticleTypes.SCULK_SOUL, 1, 0.02, 0.04);
         }
         case 4 -> {
            // Holy Light: golden sparkles rising slowly
            if (r.nextFloat() < 0.6F) ring(world, p, r, ParticleTypes.END_ROD, 1, 0.01, 0.03);
            ring(world, p, r, GOLD, 2, 0.02, 0.05);
         }
         case Cosmetics.AURA_WIND -> {
            // Wind: puffs of air whirling round you, a little gust now and then
            if (r.nextFloat() < 0.6F) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.6 + r.nextDouble() * 0.3;
               double x = p.getX() + Math.cos(ang) * rad, z = p.getZ() + Math.sin(ang) * rad;
               world.addImportantParticleClient(ParticleTypes.WHITE_ASH, x, p.getY() + r.nextDouble() * 2.0, z, -Math.sin(ang) * 0.1, 0.03, Math.cos(ang) * 0.1);
            }
         }
         case Cosmetics.AURA_STARDUST -> {
            // Stardust: tiny stars twinkling all round you, a falling star now and then
            for (int i = 0; i < 2; i++) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.5 + r.nextDouble() * 0.5;
               world.addImportantParticleClient(STARS[r.nextInt(STARS.length)], p.getX() + Math.cos(ang) * rad, p.getY() + r.nextDouble() * 2.1,
                  p.getZ() + Math.sin(ang) * rad, 0.0, 0.005, 0.0);
            }
            if (r.nextFloat() < 0.12F) ring(world, p, r, ParticleTypes.END_ROD, 1, 0.01, 0.03);
         }
         case Cosmetics.AURA_HAUNTED -> {
            // Haunted: low smoke, purple witch sparks, pumpkin embers and a little soul now and then
            ring(world, p, r, ParticleTypes.SMOKE, 1, 0.0, 0.02);
            if (r.nextFloat() < 0.35F) ring(world, p, r, ParticleTypes.WITCH, 1, 0.0, 0.0);
            if (r.nextFloat() < 0.3F) ring(world, p, r, PUMPKIN, 1, 0.01, 0.04);
            if (r.nextFloat() < 0.07F) ring(world, p, r, ParticleTypes.SOUL, 1, 0.02, 0.05);
         }
         case Cosmetics.AURA_FIREFLIES -> {
            // Fireflies drifting round you, a petal falling from above now and then
            if (r.nextFloat() < 0.5F) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.6 + r.nextDouble() * 0.6;
               world.addImportantParticleClient(ParticleTypes.FIREFLY, p.getX() + Math.cos(ang) * rad, p.getY() + 0.3 + r.nextDouble() * 1.8,
                  p.getZ() + Math.sin(ang) * rad, 0.0, 0.0, 0.0);
            }
            if (r.nextFloat() < 0.1F) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = r.nextDouble() * 0.8;
               world.addImportantParticleClient(ParticleTypes.CHERRY_LEAVES, p.getX() + Math.cos(ang) * rad, p.getY() + 2.3, p.getZ() + Math.sin(ang) * rad,
                  0.0, 0.0, 0.0);
            }
         }
         case Cosmetics.AURA_CLOUD -> {
            // Cloud Swirl: soft clouds drifting round you and puffs of white
            if (r.nextFloat() < 0.25F) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.6 + r.nextDouble() * 0.3;
               world.addImportantParticleClient(ParticleTypes.CLOUD, p.getX() + Math.cos(ang) * rad, p.getY() + 0.2 + r.nextDouble() * 1.6,
                  p.getZ() + Math.sin(ang) * rad, -Math.sin(ang) * 0.04, 0.01, Math.cos(ang) * 0.04);
            }
            if (r.nextFloat() < 0.5F) ring(world, p, r, CLOUD_DUST, 1, 0.02, 0.05);
         }
         case Cosmetics.AURA_SILVER -> {
            // Silver Flow: calm silver light drifting up, a slow sparkle now and then
            for (int i = 0; i < 2; i++) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.45 + r.nextDouble() * 0.2;
               world.addImportantParticleClient(KI_SILVER[r.nextInt(2)], p.getX() + Math.cos(ang) * rad, p.getY() + r.nextDouble() * 1.8, p.getZ() + Math.sin(ang) * rad,
                  0.0, 0.06, 0.0);
            }
            if (r.nextFloat() < 0.3F) ring(world, p, r, ParticleTypes.END_ROD, 1, 0.01, 0.03);
         }
         case Cosmetics.AURA_EMBER, Cosmetics.AURA_WITCHFIRE -> {
            // Ember Storm / Witchfire: flames racing up round you, glowing orbs (or witch sparks) floating off
            DustParticleEffect[] ki = style == Cosmetics.AURA_EMBER ? KI_EMBER : KI_WITCH;
            for (int i = 0; i < 2; i++) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.45 + r.nextDouble() * 0.25;
               world.addImportantParticleClient(ki[r.nextInt(2)], p.getX() + Math.cos(ang) * rad, p.getY() + r.nextDouble() * 1.4, p.getZ() + Math.sin(ang) * rad,
                  0.0, 0.14 + r.nextDouble() * 0.12, 0.0);
            }
            if (style == Cosmetics.AURA_EMBER) {
               if (r.nextFloat() < 0.5F) ring(world, p, r, ParticleTypes.FLAME, 1, 0.04, 0.08);
               if (r.nextFloat() < 0.12F) {
                  double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.9 + r.nextDouble() * 0.4;
                  world.addImportantParticleClient(EMBER_ORB, p.getX() + Math.cos(ang) * rad, p.getY() + 0.5 + r.nextDouble() * 1.4, p.getZ() + Math.sin(ang) * rad,
                     0.0, 0.01, 0.0);
               }
            } else if (r.nextFloat() < 0.35F) {
               ring(world, p, r, ParticleTypes.WITCH, 1, 0.0, 0.0);
            }
         }
         case Cosmetics.AURA_POWER, Cosmetics.AURA_SPIRIT -> {
            // Power Up / Spirit Flame: energy shooting up round you, crackling with sparks now and then
            DustParticleEffect[] ki = style == Cosmetics.AURA_POWER ? KI_GOLD : KI_BLUE;
            for (int i = 0; i < 2; i++) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.45 + r.nextDouble() * 0.25;
               world.addImportantParticleClient(ki[r.nextInt(ki.length)], p.getX() + Math.cos(ang) * rad, p.getY() + r.nextDouble() * 1.4,
                  p.getZ() + Math.sin(ang) * rad, 0.0, 0.15 + r.nextDouble() * 0.15, 0.0);
            }
            if (r.nextFloat() < (style == Cosmetics.AURA_POWER ? 0.35F : 0.15F)) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.4 + r.nextDouble() * 0.3;
               world.addImportantParticleClient(ParticleTypes.ELECTRIC_SPARK, p.getX() + Math.cos(ang) * rad, p.getY() + 0.3 + r.nextDouble() * 1.6,
                  p.getZ() + Math.sin(ang) * rad, (r.nextDouble() - 0.5) * 0.2, 0.05, (r.nextDouble() - 0.5) * 0.2);
            }
            if (r.nextFloat() < 0.1F) ring(world, p, r, ParticleTypes.END_ROD, 1, 0.05, 0.1);
         }
         case Cosmetics.AURA_ENDER -> {
            // Ender: portal sparks pulled in to you, purple motes drifting up
            ring(world, p, r, ParticleTypes.PORTAL, 2, 0.0, 0.3);
            if (r.nextFloat() < 0.5F) ring(world, p, r, ParticleTypes.REVERSE_PORTAL, 1, 0.01, 0.04);
         }
         case 5 -> {
            // Feathers drifting down from above your head
            for (int i = 0; i < 2; i++) {
               double ang = r.nextDouble() * Math.PI * 2.0, rad = 0.3 + r.nextDouble() * 0.6;
               world.addImportantParticleClient(r.nextFloat() < 0.5F ? FEATHER : ParticleTypes.WHITE_ASH, p.getX() + Math.cos(ang) * rad, p.getY() + 2.1 + r.nextDouble() * 0.4,
                  p.getZ() + Math.sin(ang) * rad, 0.0, -0.02, 0.0);
            }
         }
         default -> {
            ring(world, p, r, ParticleTypes.FLAME, 2, 0.02, 0.05);
            if (r.nextFloat() < 0.3F) ring(world, p, r, ParticleTypes.LARGE_SMOKE, 1, 0.02, 0.05);
            if (r.nextFloat() < 0.05F) ring(world, p, r, ParticleTypes.LAVA, 1, 0.0, 0.0);
         }
      }
   }

   private static void ring(ClientWorld world, PlayerEntity p, Random r, ParticleEffect fx, int n, double vMin, double vMax) {
      // Twice the count asked for: one or two short-lived particles a tick were easy to miss
      for (int i = 0; i < n * 2; i++) {
         double ang = r.nextDouble() * Math.PI * 2.0;
         double rad = 0.45 + r.nextDouble() * 0.3;
         double x = p.getX() + Math.cos(ang) * rad, z = p.getZ() + Math.sin(ang) * rad;
         double y = p.getY() + 0.05 + r.nextDouble() * 0.2;
         world.addImportantParticleClient(fx, x, y, z, 0.0, vMin + r.nextDouble() * (vMax - vMin), 0.0);
      }
   }
}
