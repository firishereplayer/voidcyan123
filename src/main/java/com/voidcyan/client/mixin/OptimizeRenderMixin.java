package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.texture.SpriteAtlasTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optimize tab: freeze texture animations (water, lava, fire, portals...): no texture uploads every tick. */
@Mixin(SpriteAtlasTexture.class)
public class OptimizeRenderMixin {
   @Inject(method = "tickAnimatedSprites", at = @At("HEAD"), cancellable = true)
   private void voidcyan$freezeAnimations(CallbackInfo ci) {
      if (OptimizeManager.freezeTextureAnimations) ci.cancel();
   }
}
