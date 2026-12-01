package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticSync;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Peer Nick and the V badge in the tab list too (you, and VoidCyan players near you). */
@Mixin(PlayerListHud.class)
public class VoidCyanTabBadgeMixin {
   @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
   private void voidcyan$badge(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
      // By the names in the row, not the entry's own name: servers with a custom tab layout show players on made-up entries
      if (VoidCyanClient.isPeerNickEnabled && cir.getReturnValue() != null) cir.setReturnValue(VoidCyanClient.peerNickText(cir.getReturnValue()));
      if (CosmeticSync.showBadges && CosmeticSync.isVoidCyan(entry.getProfile().id(), entry.getProfile().name())) cir.setReturnValue(CosmeticSync.withBadge(cir.getReturnValue()));
   }
}
