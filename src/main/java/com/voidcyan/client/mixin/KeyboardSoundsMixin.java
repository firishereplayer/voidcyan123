package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keyboard Sounds "Every Key": a sound on each key press (not while a key is held down and repeating). */
@Mixin(Keyboard.class)
public class KeyboardSoundsMixin {
   @Inject(method = "onKey", at = @At("HEAD"))
   private void voidcyan$keySound(long window, int action, KeyInput input, CallbackInfo ci) {
      if (action == 1) VoidCyanClient.onAnyKeyPressed();
      com.voidcyan.client.module.ShulkerPreviewManager.onKey(input.key(), action);
   }
}
