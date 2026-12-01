package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.FeatureModules;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.entry.RegistryEntry;
import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.joml.Vector4f;

/** Fog changer: remove fog or set a custom fog distance. Float params are env start/end, render start/end, sky end, cloud end. */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
   private static final String TARGET = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";

   private static float voidcyan$adjust(int idx, float value) {
      // World Environment fog (Auto per weather type, or Custom) blends in over everything else.
      return com.voidcyan.client.module.WorldEnvironment.fogDistance(idx, voidcyan$base(idx, value));
   }

   private static float voidcyan$base(int idx, float value) {
      // Rainy Day: low storm fog (environment fog only, so the render distance fog is untouched)
      if (com.voidcyan.client.module.WorldThemes.active == com.voidcyan.client.module.WorldThemes.RAINY && !com.voidcyan.client.module.WorldEnvironment.fogActive()) {
         if (idx == 0) return Math.min(value, 6.0F);
         if (idx == 1) return Math.min(value, 120.0F);
      }

      if (!FeatureModules.on[FeatureModules.FOG] || FeatureModules.fogMode == 0) return value;
      if (FeatureModules.fogMode == 1) return 1.0E7F;
      float end = FeatureModules.fogDistance;
      return switch (idx) {
         case 0, 2 -> end * 0.5F;
         // Clouds and the sky fade at the same distance, instead of floating sharp above the fog
         case 1, 3, 5 -> end;
         case 4 -> Math.min(value, end * 2.0F);
         default -> value;
      };
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private float voidcyan$f0(float v) {
      return voidcyan$adjust(0, v);
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 1)
   private float voidcyan$f1(float v) {
      return voidcyan$adjust(1, v);
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 2)
   private float voidcyan$f2(float v) {
      return voidcyan$adjust(2, v);
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 3)
   private float voidcyan$f3(float v) {
      return voidcyan$adjust(3, v);
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 4)
   private float voidcyan$f4(float v) {
      return voidcyan$adjust(4, v);
   }

   @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 5)
   private float voidcyan$f5(float v) {
      return voidcyan$adjust(5, v);
   }

   /**
    * Fog Changer color, then the World Environment fog color blended over it: the fog and the sky color it blends into
    * (the clear color comes from here too).
    */
   @org.spongepowered.asm.mixin.injection.Inject(method = FOG_COLOR, at = @At("RETURN"), cancellable = true)
   private void voidcyan$fogColor(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Vector4f> cir) {
      Vector4f color = cir.getReturnValue();
      if (FeatureModules.on[FeatureModules.FOG] && FeatureModules.fogColorOn) {
         int c = FeatureModules.fogColor;
         color = new Vector4f((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, color.w);
      }
      cir.setReturnValue(com.voidcyan.client.module.WorldEnvironment.fogColor(color));
   }

   // Fullbright: the fog brightens like it does with night vision, otherwise far terrain fades into the dark night fog

   private static final String FOG_COLOR = "getFogColor(Lnet/minecraft/client/render/Camera;FLnet/minecraft/client/world/ClientWorld;IF)Lorg/joml/Vector4f;";
   private static final String HAS_EFFECT = "Lnet/minecraft/entity/LivingEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z";

   @WrapOperation(method = FOG_COLOR, at = @At(value = "INVOKE", target = HAS_EFFECT, ordinal = 0))
   private boolean voidcyan$fullbrightNightVision(LivingEntity entity, RegistryEntry<StatusEffect> effect, Operation<Boolean> original) {
      return VoidCyanClient.isFullbrightEnabled || original.call(entity, effect);
   }

   @WrapOperation(method = FOG_COLOR, at = @At(value = "INVOKE", target = HAS_EFFECT, ordinal = 1))
   private boolean voidcyan$fullbrightNoDarkness(LivingEntity entity, RegistryEntry<StatusEffect> effect, Operation<Boolean> original) {
      return !VoidCyanClient.isFullbrightEnabled && original.call(entity, effect);
   }

   @WrapOperation(
      method = FOG_COLOR,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;getNightVisionStrength(Lnet/minecraft/entity/LivingEntity;F)F")
   )
   private float voidcyan$fullbrightStrength(LivingEntity entity, float tickProgress, Operation<Float> original) {
      return VoidCyanClient.isFullbrightEnabled ? 1.0F : original.call(entity, tickProgress);
   }
}
