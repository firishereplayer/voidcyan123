package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.client.toast.AdvancementToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Celebrations: an advancement toast means you just earned one. */
@Mixin(AdvancementToast.class)
public class MoreAdvancementToastMixin {
   @Inject(method = "<init>", at = @At("TAIL"), require = 0)
   private void voidcyan$celebrate(AdvancementEntry advancement, CallbackInfo ci) {
      MoreModules.onAdvancement(advancement);
   }
}
