package com.voidcyan.client.module;

import com.voidcyan.client.screen.GuiStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * Shield Status colors, Low Shield tint / opacity, and the Shield Fixes module (raise delay shown honestly, missing
 * block and disable sounds played locally).
 */
public final class ShieldTweaks {
   private ShieldTweaks() {
   }

   /** Ticks left before a locally owed block / disable sound plays (0 = none owed). */
   private static int owedBlock, owedDisable;
   private static boolean wasCooling;

   public static boolean isShield(ItemStack stack) {
      return stack != null && !stack.isEmpty() && stack.contains(DataComponentTypes.BLOCKS_ATTACKS);
   }

   /** The shield the local player holds (main hand first), or null. */
   private static ItemStack heldShield(ClientPlayerEntity p) {
      if (isShield(p.getMainHandStack())) return p.getMainHandStack();
      return isShield(p.getOffHandStack()) ? p.getOffHandStack() : null;
   }

   // ---------------- Shield Fixes: the raise delay ----------------

   /**
    * True while this entity is holding its shield up but it doesn't block yet (shields block 0.25 s after being
    * raised). With the fix on, the shield and arm keep their lowered look until it really blocks.
    */
   public static boolean hideUntilBlocking(LivingEntity entity, ItemStack stack) {
      if (!VisualTweaks.shieldFixes || !VisualTweaks.fixBlockDelay || entity == null || !isShield(stack)) return false;
      if (entity != MinecraftClient.getInstance().player && !VisualTweaks.fixOthers) return false;
      return entity.isUsingItem() && entity.getActiveItem() == stack && !entity.isBlocking();
   }

   // ---------------- Colors ----------------

   /** Status color (RGB) of the local player's shield right now. */
   public static int statusColor(float tickDelta) {
      ClientPlayerEntity p = MinecraftClient.getInstance().player;
      if (p == null) return VisualTweaks.statusReadyColor;
      ItemStack shield = heldShield(p);
      if (shield != null && p.getItemCooldownManager().isCoolingDown(shield)) {
         if (!VisualTweaks.statusSmooth) return VisualTweaks.statusDisabledColor;
         float left = p.getItemCooldownManager().getCooldownProgress(shield, tickDelta);
         return GuiStyle.blend(VisualTweaks.statusReadyColor, VisualTweaks.statusDisabledColor, Math.max(0.0F, Math.min(1.0F, left)));
      }

      if (p.isBlocking()) return VisualTweaks.statusBlockingColor;
      if (VisualTweaks.statusShowRaising && p.isUsingItem() && isShield(p.getActiveItem())) return VisualTweaks.statusRaisingColor;
      return VisualTweaks.statusReadyColor;
   }

   /** Vertex color for the local player's shield in first person (Low Shield tint / opacity, Shield Status). */
   public static int firstPersonColor(int vanilla) {
      int a = vanilla >>> 24, rgb = vanilla & 0xFFFFFF;
      if (VisualTweaks.lowShield) {
         a = a * Math.max(5, Math.min(100, VisualTweaks.shieldOpacity)) / 100;
         if (VisualTweaks.shieldTint) rgb = mul(rgb, VisualTweaks.shieldTintColor);
      }

      if (VisualTweaks.shieldStatus) {
         float k = Math.max(0, Math.min(100, VisualTweaks.statusStrength)) / 100.0F;
         int status = GuiStyle.blend(0xFFFFFF, statusColor(MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true)), k);
         rgb = mul(rgb, status);
      }

      return a << 24 | rgb;
   }

   /** Channel-wise multiply, like a texture tint. */
   private static int mul(int a, int b) {
      int r = (a >> 16 & 255) * (b >> 16 & 255) / 255;
      int g = (a >> 8 & 255) * (b >> 8 & 255) / 255;
      int bl = (a & 255) * (b & 255) / 255;
      return r << 16 | g << 8 | bl;
   }

   // ---------------- Shield Fixes: sounds ----------------

   /** The local player took a hit (damage packet). If the shield was up, a block sound is owed unless the server sends one. */
   public static void onOwnDamage() {
      ClientPlayerEntity p = MinecraftClient.getInstance().player;
      if (VisualTweaks.shieldFixes && VisualTweaks.fixBlockSound && p != null && p.isBlocking()) owedBlock = 3;
   }

   /** A sound from the server near the local player: a shield sound there settles what is owed. */
   public static void onServerSound(RegistryEntry<SoundEvent> sound, double x, double y, double z) {
      ClientPlayerEntity p = MinecraftClient.getInstance().player;
      if (p == null || p.squaredDistanceTo(x, y, z) > 16.0) return;
      if (sound.matchesKey(SoundEvents.ITEM_SHIELD_BLOCK.registryKey())) owedBlock = 0;
      if (sound.matchesKey(SoundEvents.ITEM_SHIELD_BREAK.registryKey())) owedDisable = 0;
      // A shield with its own sounds (data pack / modded) counts too
      ItemStack shield = heldShield(p);
      BlocksAttacksComponent c = shield == null ? null : shield.get(DataComponentTypes.BLOCKS_ATTACKS);
      if (c != null) {
         if (c.blockSound().isPresent() && c.blockSound().get().equals(sound)) owedBlock = 0;
         if (c.disableSound().isPresent() && c.disableSound().get().equals(sound)) owedDisable = 0;
      }
   }

   public static void onServerSound(RegistryEntry<SoundEvent> sound, int entityId) {
      ClientPlayerEntity p = MinecraftClient.getInstance().player;
      if (p != null && p.getId() == entityId) onServerSound(sound, p.getX(), p.getY(), p.getZ());
   }

   public static void tick(MinecraftClient mc) {
      ClientPlayerEntity p = mc.player;
      if (p == null || mc.world == null) {
         owedBlock = owedDisable = 0;
         wasCooling = false;
         return;
      }

      ItemStack shield = heldShield(p);
      boolean cooling = shield != null && p.getItemCooldownManager().isCoolingDown(shield);
      if (cooling && !wasCooling && VisualTweaks.shieldFixes && VisualTweaks.fixDisableSound) owedDisable = 3;
      wasCooling = cooling;
      if (owedBlock > 0 && --owedBlock == 0) play(mc, shield, false);
      if (owedDisable > 0 && --owedDisable == 0) play(mc, shield, true);
   }

   private static void play(MinecraftClient mc, ItemStack shield, boolean disable) {
      ClientPlayerEntity p = mc.player;
      RegistryEntry<SoundEvent> sound = disable ? SoundEvents.ITEM_SHIELD_BREAK : SoundEvents.ITEM_SHIELD_BLOCK;
      BlocksAttacksComponent c = shield == null ? null : shield.get(DataComponentTypes.BLOCKS_ATTACKS);
      if (c != null) {
         var own = disable ? c.disableSound() : c.blockSound();
         if (own.isPresent()) sound = own.get();
      }

      float pitch = 0.8F + p.getRandom().nextFloat() * 0.4F;
      mc.world.playSoundClient(p.getX(), p.getY(), p.getZ(), sound.value(), SoundCategory.PLAYERS, 1.0F, pitch, false);
   }
}
