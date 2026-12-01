package com.voidcyan.client.mixin;

import com.voidcyan.client.module.PersistentChunks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.UnloadChunkS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Don't Unload My Chunks: ignore the server's chunk unloads (on the main thread pass, after vanilla re-queued the packet). */
@Mixin(ClientPlayNetworkHandler.class)
public class PersistentChunksMixin {
   @Inject(method = "onUnloadChunk", at = @At("HEAD"), cancellable = true)
   private void voidcyan$keepChunk(UnloadChunkS2CPacket packet, CallbackInfo ci) {
      if (PersistentChunks.on() && MinecraftClient.getInstance().isOnThread()) ci.cancel();
   }
}
