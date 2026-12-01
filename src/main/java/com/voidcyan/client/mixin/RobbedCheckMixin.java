package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ItemNotifications;
import com.voidcyan.client.module.RobbedCheck;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Did I Get Robbed: compare a container with last time once its contents arrive. */
@Mixin(ClientPlayNetworkHandler.class)
public class RobbedCheckMixin {
   @Inject(method = "onInventory", at = @At("TAIL"))
   private void voidcyan$compareContainer(InventoryS2CPacket packet, CallbackInfo ci) {
      if (MinecraftClient.getInstance().isOnThread()) RobbedCheck.onContents(packet.syncId());
   }
}
