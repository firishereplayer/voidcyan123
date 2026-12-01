package com.voidcyan.client.mixin;

import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes when the last packet arrived, for the Lag Spike Meter's freeze detection. */
@Mixin(ClientConnection.class)
public class MorePacketTimeMixin {
   @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), require = 0)
   private void voidcyan$packetTime(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
      com.voidcyan.client.more.PacketClock.lastNanos = System.nanoTime();
   }
}
