package com.voidcyan.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deaths, totem pops and equipment breaks for the combat modules (before the game handles them). */
@Mixin(ClientPlayNetworkHandler.class)
public class MoreEntityStatusMixin {
   @Inject(method = "onEntityStatus", at = @At("HEAD"), require = 0)
   private void vc$moreStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      // The packet arrives on the network thread first and is handed to the game thread: only act there
      if (!mc.isOnThread() || mc.world == null) return;
      com.voidcyan.client.more.MoreModules.onEntityStatus(packet.getEntity(mc.world), packet.getStatus());
   }
}
