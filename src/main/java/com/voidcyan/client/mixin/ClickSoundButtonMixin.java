package com.voidcyan.client.mixin;

import com.voidcyan.client.util.ClickSounds;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.sound.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Click Sounds: vanilla buttons skip their own click where ours already plays (no double sound). */
@Mixin(ClickableWidget.class)
public class ClickSoundButtonMixin {
   @Inject(method = "playDownSound", at = @At("HEAD"), cancellable = true)
   private void voidcyan$replaceClick(SoundManager soundManager, CallbackInfo ci) {
      if (ClickSounds.replacesVanillaButton()) ci.cancel();
   }
}
