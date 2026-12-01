package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The lightmap is built on the GPU from a uniform block written in update():
// ambient, sky, block, night vision, darkness, sky darkness, brightness (in that order), then the sky light color and
// the ambient color. Drugs tints those two colors so the whole world is lit in shifting rainbow colors.
@Mixin({LightmapTextureManager.class})
public class MixinLightmapTextureManager {
   @Shadow
   private boolean dirty;
   @Unique
   private boolean voidcyan$lastFullbright;
   @Unique
   private int voidcyan$rebuilds;

   /**
    * The lightmap is only rebuilt when it's marked dirty. Some performance mods (BadOptimizations) only mark it when the
    * time of day, gamma or night vision changes, so toggling Fullbright (or Drugs' shifting colors) would never show.
    * A single rebuild isn't always enough (the new values can show a frame late), so it's rebuilt a few frames in a row.
    */
   @Inject(method = "update", at = @At("HEAD"))
   private void voidcyan$forceRebuild(float tickProgress, CallbackInfo ci) {
      if (voidcyan$bright() != this.voidcyan$lastFullbright) {
         this.voidcyan$lastFullbright = voidcyan$bright();
         this.voidcyan$rebuilds = 10;
      }

      if (this.voidcyan$rebuilds > 0 || com.voidcyan.client.module.Drugs.tintsLightmap()) {
         if (this.voidcyan$rebuilds > 0) this.voidcyan$rebuilds--;
         this.dirty = true;
      }
   }

   /** Fullbright, or a World Change theme whose blocks glow by themselves. */
   @Unique
   private static boolean voidcyan$bright() {
      return VoidCyanClient.isFullbrightEnabled || com.voidcyan.client.more.WorldChange.glowLit;
   }

   private static final String PUT_FLOAT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;";
   private static final String PUT_VEC3 = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;";

   // Fullbright: the whole lightmap is lit with a white ambient light, so every block is as bright as in full daylight
   // (night vision alone only scales the moonlight up, which still looks dim at night in 1.21.11)
   private static final org.joml.Vector3fc WHITE = new org.joml.Vector3f(1.0F, 1.0F, 1.0F);

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 0))
   private float drugsAmbientFactor(float value) {
      if (voidcyan$bright()) return 1.0F;
      return com.voidcyan.client.module.Drugs.ambientFactor(value);
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_VEC3, ordinal = 0))
   private org.joml.Vector3fc drugsSkyLight(org.joml.Vector3fc value) {
      return com.voidcyan.client.module.Drugs.skyLight(value);
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_VEC3, ordinal = 1))
   private org.joml.Vector3fc drugsAmbientColor(org.joml.Vector3fc value) {
      if (voidcyan$bright()) return WHITE;
      return com.voidcyan.client.module.Drugs.ambientColor(value);
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 3))
   private float fullbrightNightVision(float value) {
      return voidcyan$bright() ? 1.0F : value;
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 4))
   private float fullbrightNoDarkness(float value) {
      return voidcyan$bright() ? 0.0F : value;
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 6))
   private float fullbrightBrightness(float value) {
      return voidcyan$bright() ? Math.max(value, 1.0F) : value;
   }
}
