package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.DeathInfoManager;
import com.voidcyan.client.module.LogoutSpotsManager;
import com.voidcyan.client.module.TargetHudRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public class MixinClientPlayNetworkHandler {
   /** The server moved you (ender pearl, /tp...): the player trail leaves a gap instead of a line across it. */
   @Inject(method = "onPlayerPositionLook", at = @At("TAIL"), require = 0)
   private void voidcyan$teleported(net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) com.voidcyan.client.module.PlayerTrailManager.onTeleport(mc.player.getUuid());
   }

   /** Shield Fixes: a hit on the local player while the shield is up may owe a block sound. */
   @Inject(method = "onEntityDamage", at = @At("TAIL"), require = 0)
   private void voidcyan$shieldHit(net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket packet, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && packet.entityId() == mc.player.getId()) com.voidcyan.client.module.ShieldTweaks.onOwnDamage();
   }

   /** Shield Fixes: shield sounds the server did send, so they aren't played twice. */
   @Inject(method = "onPlaySound", at = @At("TAIL"), require = 0)
   private void voidcyan$serverSound(net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket packet, CallbackInfo ci) {
      com.voidcyan.client.module.ShieldTweaks.onServerSound(packet.getSound(), packet.getX(), packet.getY(), packet.getZ());
      com.voidcyan.client.module.ShieldTimer.onSound(packet.getSound(), packet.getX(), packet.getY(), packet.getZ());
   }

   @Inject(method = "onPlaySoundFromEntity", at = @At("TAIL"), require = 0)
   private void voidcyan$serverEntitySound(net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket packet, CallbackInfo ci) {
      com.voidcyan.client.module.ShieldTweaks.onServerSound(packet.getSound(), packet.getEntityId());
      com.voidcyan.client.module.ShieldTimer.onSound(packet.getSound(), packet.getEntityId());
   }

   /** Shield Timer: your own shield's cooldown after someone disables it. */
   @Inject(method = "onCooldownUpdate", at = @At("TAIL"), require = 0)
   private void voidcyan$shieldCooldown(net.minecraft.network.packet.s2c.play.CooldownUpdateS2CPacket packet, CallbackInfo ci) {
      com.voidcyan.client.module.ShieldTimer.onCooldown(packet.cooldownGroup(), packet.cooldown());
   }

   @Redirect(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/DebugHud;shouldShowPacketSizeAndPingCharts()Z")
   )
   private boolean voidcyan$keepPingSampling(net.minecraft.client.gui.hud.DebugHud hud) {
      return hud.shouldShowPacketSizeAndPingCharts() || VoidCyanClient.isPingDisplayEnabled;
   }

   @Inject(
      method = {"onDeathMessage"},
      at = {@At("TAIL")}
   )
   private void voidcyan$captureDeathMessage(DeathMessageS2CPacket packet, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) {
         boolean isOwnDeath = packet.playerId() == mc.player.getId();
         if (isOwnDeath) {
            VoidCyanClient.sessionDeaths++;
            com.voidcyan.client.module.KillStreak.onDeath();
            VoidCyanClient.allTimeDeaths++;
            String deathType = VoidCyanClient.getKillType(mc.player);
            if (deathType.equals("crystal")) {
               VoidCyanClient.sessionCrystalDeaths++;
               VoidCyanClient.allTimeCrystalDeaths++;
            }

            TargetHudRenderer.resetItemTracker();
            VoidCyanClient.saveConfig();
            if (VoidCyanClient.isDeathInfoEnabled) {
               DeathInfoManager.recordDeathLocation(mc);
            }

            DeathInfoManager.recordDeathMessage(packet, mc);
         }
         // Kills are counted by KillTracker (this packet only ever describes your own death)
      }
   }

   @Inject(
      method = {"onItemPickupAnimation"},
      at = {@At("HEAD")}
   )
   private void voidcyan$onItemPickupAnimation(net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket packet, CallbackInfo ci) {
      // Effects module: fire "xp" trigger effects when the local player
      // collects an XP orb (orbs ride the same pickup-animation packet).
      MinecraftClient mc = MinecraftClient.getInstance();
      // HEAD also runs once on the network thread before the handler re-queues itself; only act on the main thread
      if (mc.isOnThread()) {
         com.voidcyan.client.module.ItemNotifications.onPickup(packet.getEntityId(), packet.getCollectorEntityId(), packet.getStackAmount());
      }
      if (mc.player != null && mc.world != null
         && packet.getCollectorEntityId() == mc.player.getId()
         && mc.world.getEntityById(packet.getEntityId()) instanceof net.minecraft.entity.ExperienceOrbEntity) {
         net.minecraft.entity.Entity orb = mc.world.getEntityById(packet.getEntityId());
         com.voidcyan.client.CritEffectsManager.fire("xp", mc.world, orb.getX(), orb.getY() + 0.2, orb.getZ());
      }
   }

   @Inject(
      method = {"onPlayerRemove"},
      at = {@At("TAIL")}
   )
   private void voidcyan$onPlayerRemove(PlayerRemoveS2CPacket packet, CallbackInfo ci) {
      // Removal from the player list = a real disconnect (uses the last seen position if the entity is already gone)
      if (MinecraftClient.getInstance().isOnThread()) LogoutSpotsManager.onPlayersRemoved(packet.profileIds());
   }

   @Inject(
      method = {"onEntitySpawn"},
      at = {@At("TAIL")}
   )
   private void voidcyan$onEntitySpawn(EntitySpawnS2CPacket packet, CallbackInfo ci) {
      if (packet.getEntityType() == EntityType.ENDER_PEARL) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null) {
            TargetHudRenderer.onPearlThrown(packet.getX(), packet.getY(), packet.getZ());
         }
      }
   }
}
