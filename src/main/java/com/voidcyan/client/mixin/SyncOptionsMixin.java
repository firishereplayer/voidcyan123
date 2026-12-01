package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.CosmeticSync;
import net.minecraft.client.option.GameOptions;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** VoidCyan's bit in the skin-layer byte (unused by any layer): the "I use VoidCyan" flag and the cosmetic sync channel. */
@Mixin(GameOptions.class)
public class SyncOptionsMixin {
   @Inject(method = "getSyncedOptions", at = @At("RETURN"), cancellable = true)
   private void voidcyan$flag(CallbackInfoReturnable<SyncedClientOptions> cir) {
      SyncedClientOptions o = cir.getReturnValue();
      int parts = o.playerModelParts() & 0x7F | (CosmeticSync.bit() ? 0x80 : 0);
      if (parts == o.playerModelParts()) return;
      cir.setReturnValue(new SyncedClientOptions(o.language(), o.viewDistance(), o.chatVisibility(), o.chatColorsEnabled(), parts, o.mainArm(),
         o.filtersText(), o.allowsServerListing(), o.particleStatus()));
   }
}
