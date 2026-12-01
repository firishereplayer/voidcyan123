package com.voidcyan.client.mixin;

import com.voidcyan.client.OptimizeManager;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optimize Sound Spam: drops repeats of the same sound from one source past the 10 second limit. */
@Mixin(SoundSystem.class)
public class OptimizeSoundMixin {
   @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;", at = @At("HEAD"), cancellable = true)
   private void voidcyan$limitSoundSpam(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
      if (OptimizeManager.muteSound(sound)) cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
   }
}
