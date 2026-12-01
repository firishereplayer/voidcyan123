package com.voidcyan.client.module;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * /fakeplayer: client-side players to test things on (cosmetics, Attack Indicator, hit colors, crosshairs, totem pops...).
 * They only exist on your screen: the server never hears about them, hitting one never sends a packet, and they're
 * gone when you leave the world. They wear your skin, armor, held items and cosmetics, take damage from your hits
 * (with crits and knockback-free hurt flashes) and pop a totem instead of dying.
 */
public final class FakePlayers {
   /** The fake itself: your skin and skin layers, and an entity id far from anything a server hands out. */
   private static final class FakeEntity extends OtherClientPlayerEntity {
      FakeEntity(ClientWorld world, GameProfile profile) {
         super(world, profile);
         this.setId(-1_000_000 - counter);
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.player != null) {
            // Hat, jacket, sleeves... the same layers you have on
            this.getDataTracker().set(PLAYER_MODE_CUSTOMIZATION_ID, mc.player.getDataTracker().get(PLAYER_MODE_CUSTOMIZATION_ID));
            this.getDataTracker().set(MAIN_ARM_ID, mc.player.getMainArm());
         }
      }

      @Override
      public SkinTextures getSkin() {
         MinecraftClient mc = MinecraftClient.getInstance();
         return copySkin && mc.player != null ? mc.player.getSkin() : super.getSkin();
      }
   }

   private static final class Fake {
      static final float RADIUS = 2.5F;
      final FakeEntity entity;
      /** Middle of the walking circle, picked so the circle passes through where the fake stood. */
      Vec3d center;
      boolean moving;
      float angle;
      float radius = RADIUS;
      /** Blocks walked per tick. */
      float speed = 0.045F * RADIUS;

      Fake(FakeEntity entity, float angle) {
         this.entity = entity;
         this.angle = angle;
      }

      void startWalking() {
         this.center = this.entity.getEntityPos().subtract(MathHelper.cos(this.angle) * this.radius, 0.0, MathHelper.sin(this.angle) * this.radius);
         this.moving = true;
      }
   }

   private static final List<Fake> FAKES = new ArrayList<>();
   /** Fakes wear your skin and your cosmetics. */
   public static boolean copySkin = true;
   public static boolean copyCosmetics = true;
   private static int counter;

   private FakePlayers() {
   }

   public static boolean isFake(Entity e) {
      return e instanceof FakeEntity;
   }

   private static Fake fakeOf(Entity e) {
      for (Fake f : FAKES) if (f.entity == e) return f;
      return null;
   }

   private static Text msg(String s) {
      return Text.literal("[Fake Player] ").formatted(Formatting.AQUA).append(Text.literal(s).formatted(Formatting.GRAY));
   }

   /** A fake player 2.5 blocks in front of you, facing you, dressed like you. */
   public static Text spawn(String name) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return msg("Join a world first.");
      if (name == null || name.isBlank()) name = "FakePlayer" + (counter == 0 ? "" : String.valueOf(counter + 1));
      counter++;
      FakeEntity p = new FakeEntity(mc.world, new GameProfile(UUID.randomUUID(), name.length() > 16 ? name.substring(0, 16) : name));
      Vec3d look = Vec3d.fromPolar(0.0F, mc.player.getYaw());
      Vec3d pos = mc.player.getEntityPos().add(look.x * 2.5, 0.0, look.z * 2.5);
      float yaw = mc.player.getYaw() + 180.0F;
      p.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
      p.setHeadYaw(yaw);
      p.setBodyYaw(yaw);
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) p.equipStack(slot, mc.player.getEquippedStack(slot).copy());
      }
      mc.world.addEntity(p);
      // Each one starts at a different point of its circle, so several walking fakes don't overlap
      FAKES.add(new Fake(p, counter * 2.4F));
      return msg("Spawned " + name + ". Hit it, walk it around with /fakeplayer move, remove with /fakeplayer clear.");
   }

   /** A fake at an exact spot (the benchmark's crowd), dressed like you; returned so it can be removed on its own. */
   public static Entity spawnAt(String name, double x, double y, double z, float yaw) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return null;
      counter++;
      FakeEntity p = new FakeEntity(mc.world, new GameProfile(UUID.randomUUID(), name.length() > 16 ? name.substring(0, 16) : name));
      p.refreshPositionAndAngles(x, y, z, yaw, 0.0F);
      p.setHeadYaw(yaw);
      p.setBodyYaw(yaw);
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) p.equipStack(slot, mc.player.getEquippedStack(slot).copy());
      }
      mc.world.addEntity(p);
      FAKES.add(new Fake(p, counter * 2.4F));
      return p;
   }

   /** Sends this fake running around a circle (the benchmark's arena): angle in radians, speed in blocks per tick. */
   public static void orbit(Entity e, double cx, double cz, float radius, float angle, float speed) {
      Fake f = fakeOf(e);
      if (f == null) return;
      f.center = new Vec3d(cx, e.getY(), cz);
      f.radius = radius;
      f.angle = angle;
      f.speed = speed;
      f.moving = true;
   }

   /** The hurt flash and crit sparks on a fake, as if something hit it (no damage, no sound). */
   public static void hurt(Entity e) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!(e instanceof FakeEntity p) || mc.world == null) return;
      p.onDamaged(mc.world.getDamageSources().generic());
      mc.particleManager.addEmitter(p, ParticleTypes.CRIT);
   }

   /** Removes this one fake (leaves the ones you spawned yourself alone). */
   public static void removeFake(Entity e) {
      Fake f = fakeOf(e);
      if (f == null) return;
      f.entity.discard();
      FAKES.remove(f);
   }

   /** Removes the fake you're looking at, or else the newest one. */
   public static Text remove() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (FAKES.isEmpty()) return msg("No fake players.");
      Fake f = null;
      if (mc.targetedEntity != null) f = fakeOf(mc.targetedEntity);
      if (f == null) f = FAKES.get(FAKES.size() - 1);
      f.entity.discard();
      FAKES.remove(f);
      return msg("Removed " + f.entity.getName().getString() + ".");
   }

   public static Text clear() {
      int n = FAKES.size();
      for (Fake f : FAKES) f.entity.discard();
      FAKES.clear();
      return msg(n == 0 ? "No fake players." : "Removed " + n + (n == 1 ? " fake player." : " fake players."));
   }

   /** Fakes walk in a circle around where they were spawned (again: they stand still). */
   public static Text toggleMove() {
      if (FAKES.isEmpty()) return msg("No fake players. Spawn one with /fakeplayer.");
      boolean on = !FAKES.get(0).moving;
      for (Fake f : FAKES) {
         if (on) f.startWalking();
         else f.moving = false;
      }
      return msg(on ? "Walking in a circle." : "Standing still.");
   }

   public static Text toggleSneak() {
      if (FAKES.isEmpty()) return msg("No fake players. Spawn one with /fakeplayer.");
      boolean on = !FAKES.get(0).entity.isSneaking();
      for (Fake f : FAKES) {
         f.entity.setSneaking(on);
         f.entity.setPose(on ? EntityPose.CROUCHING : EntityPose.STANDING);
      }
      return msg(on ? "Sneaking." : "Standing up.");
   }

   public static Text toggleCosmetics() {
      copyCosmetics = !copyCosmetics;
      return msg(copyCosmetics ? "Fakes wear your cosmetics." : "Fakes wear no cosmetics.");
   }

   public static Text toggleSkin() {
      copySkin = !copySkin;
      return msg(copySkin ? "Fakes use your skin." : "Fakes use a default skin.");
   }

   /** Gives every fake your current armor and held items again. */
   public static Text copyGear() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (FAKES.isEmpty() || mc.player == null) return msg("No fake players. Spawn one with /fakeplayer.");
      for (Fake f : FAKES) {
         for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) f.entity.equipStack(slot, mc.player.getEquippedStack(slot).copy());
         }
      }
      return msg("Copied your armor and items.");
   }

   public static Text help() {
      return msg("/fakeplayer [name] spawns one in front of you. Also: remove, clear, move, sneak, gear, skin, cosmetics.");
   }

   /** Every client tick: walking, turning to face you, dropping fakes that left with the world. */
   public static void tick(MinecraftClient mc) {
      if (FAKES.isEmpty()) return;
      if (mc.world == null || mc.player == null) {
         FAKES.clear();
         return;
      }
      FAKES.removeIf(f -> f.entity.isRemoved() || f.entity.getEntityWorld() != mc.world);
      for (Fake f : FAKES) {
         FakeEntity p = f.entity;
         if (f.moving) {
            // A slow circle (about walking speed), facing the way it walks
            f.angle += f.speed / f.radius;
            Vec3d to = f.center.add(MathHelper.cos(f.angle) * f.radius, 0.0, MathHelper.sin(f.angle) * f.radius);
            float yaw = (float)Math.toDegrees(f.angle);
            p.updateTrackedPositionAndAngles(to, yaw, 0.0F);
            p.setHeadYaw(yaw);
            p.setBodyYaw(yaw);
         } else {
            // Turned toward you
            double dx = mc.player.getX() - p.getX(), dz = mc.player.getZ() - p.getZ();
            float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            p.setYaw(yaw);
            p.setHeadYaw(yaw);
            p.setBodyYaw(yaw);
         }
      }
   }

   /** The flat bonus the items in these slots give to an attribute (the client doesn't track e.g. attack damage itself). */
   private static double itemBonus(LivingEntity e, RegistryEntry<EntityAttribute> attribute, EquipmentSlot... slots) {
      double[] sum = {0.0};
      for (EquipmentSlot slot : slots) {
         e.getEquippedStack(slot).applyAttributeModifiers(slot, (a, mod) -> {
            if (a.equals(attribute) && mod.operation() == EntityAttributeModifier.Operation.ADD_VALUE) sum[0] += mod.value();
         });
      }
      return sum[0];
   }

   /** Your melee damage like the server works it out: weapon, Strength/Weakness, swing charge, Sharpness. */
   private static float attackDamage(MinecraftClient mc, PlayerEntity attacker, float charge) {
      double base = 1.0 + itemBonus(attacker, EntityAttributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
      StatusEffectInstance strength = attacker.getStatusEffect(StatusEffects.STRENGTH), weakness = attacker.getStatusEffect(StatusEffects.WEAKNESS);
      if (strength != null) base += 3.0 * (strength.getAmplifier() + 1);
      if (weakness != null) base -= 4.0 * (weakness.getAmplifier() + 1);
      float dmg = (float)Math.max(0.0, base) * (0.2F + charge * charge * 0.8F);
      int sharp = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.SHARPNESS)
         .map(e -> EnchantmentHelper.getLevel(e, attacker.getMainHandStack())).orElse(0);
      if (sharp > 0) dmg += (0.5F * sharp + 0.5F) * charge;
      return dmg;
   }

   /**
    * You hit a fake (the attack never reaches the server): damage from your weapon and swing charge, crits when
    * falling, cut down by the fake's armor, the hurt flash, sounds, and a totem pop with full health instead of dying.
    */
   public static void onHit(PlayerEntity attacker, Entity target) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!(target instanceof FakeEntity p) || mc.world == null || mc.getNetworkHandler() == null) return;
      float charge = attacker.getAttackCooldownProgress(0.5F);
      boolean crit = charge > 0.9F && attacker.fallDistance > 0.0F && !attacker.isOnGround() && !attacker.isClimbing() && !attacker.isTouchingWater()
         && !attacker.hasVehicle() && !attacker.isSprinting();
      float dmg = attackDamage(mc, attacker, charge) * (crit ? 1.5F : 1.0F);
      attacker.resetTicksSince();
      if (p.hurtTime > 0 && p.timeUntilRegen > 10) return;
      DamageSource source = mc.world.getDamageSources().playerAttack(attacker);
      EquipmentSlot[] armor = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
      dmg = DamageUtil.getDamageLeft(p, dmg, source, (float)itemBonus(p, EntityAttributes.ARMOR, armor), (float)itemBonus(p, EntityAttributes.ARMOR_TOUGHNESS, armor));
      p.timeUntilRegen = 20;
      p.onDamaged(source);
      mc.world.playSoundClient(p.getX(), p.getY(), p.getZ(), crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : charge > 0.9F ? SoundEvents.ENTITY_PLAYER_ATTACK_STRONG
         : SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, SoundCategory.PLAYERS, 1.0F, 1.0F, false);
      if (crit) mc.particleManager.addEmitter(p, ParticleTypes.CRIT);
      float health = p.getHealth() - dmg;
      if (health <= 0.0F) {
         // Pops a totem like a real player would (VoidCyan's totem tracking sees it too), then back to full health
         p.setHealth(p.getMaxHealth());
         mc.getNetworkHandler().onEntityStatus(new EntityStatusS2CPacket(p, (byte)35));
      } else {
         p.setHealth(health);
      }
   }
}
