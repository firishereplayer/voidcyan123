package com.voidcyan.client.mixin;

import com.voidcyan.client.module.CustomSky;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Sky: far terrain fades into the custom sky's horizon color instead of vanilla's. */
@Mixin(FogRenderer.class)
public abstract class CustomSkyFogMixin {
   @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
   private void voidcyan$skyFog(Camera camera, float tickDelta, ClientWorld world, int viewDistance, float skyDarkness, CallbackInfoReturnable<Vector4f> cir) {
      Vector4f c = com.voidcyan.client.module.Drugs.fogColor(cir.getReturnValue());
      if (c == null) c = com.voidcyan.client.more.WorldChange.fogColor(camera, cir.getReturnValue());
      if (c == null) c = CustomSky.fogColor(camera, cir.getReturnValue());
      if (c == null) c = com.voidcyan.client.module.WorldThemes.fogColor(camera, cir.getReturnValue());
      if (c != null) cir.setReturnValue(c);
   }
}
