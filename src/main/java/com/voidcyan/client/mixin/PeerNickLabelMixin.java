package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.NameProtect;
import com.voidcyan.client.util.NameReplacer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Peer Nick and Nick Hider on player name tags (players draw their own label, so EntityRendererMixin never sees them). */
@Mixin(PlayerEntityRenderer.class)
public class PeerNickLabelMixin {
   @Inject(
      method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
      at = @At("HEAD")
   )
   private void voidcyan$peerNick(PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      this.voidcyan$names(state, mc);
      // Pop Tags (Totem Counter): the totem pop count after the name, added after any name swap above
      if (state.displayName != null && mc.world != null && mc.world.getEntityById(state.id) instanceof net.minecraft.entity.player.PlayerEntity p) {
         state.displayName = com.voidcyan.client.module.PopTags.decorate(state.displayName, p, state.id == mc.player.getId());
      }
   }

   @Unique
   private void voidcyan$names(PlayerEntityRenderState state, MinecraftClient mc) {
      if (state.id == mc.player.getId()) {
         // Your own name tag (Freelook can show it): Nick Hider swaps your name
         if (VoidCyanClient.isNickHiderEnabled) {
            if (state.playerName != null) state.playerName = NameReplacer.replaceInText(NameProtect.processText(state.playerName));
            if (state.displayName != null) state.displayName = NameReplacer.replaceInText(NameProtect.processText(state.displayName));
         }
         return;
      }
      if (!VoidCyanClient.isPeerNickEnabled) return;
      if (mc.world == null || !(mc.world.getEntityById(state.id) instanceof net.minecraft.entity.player.PlayerEntity p)) return;
      String real = p.getGameProfile().name();
      String nick = VoidCyanClient.peerNickFor(real);
      if (nick == null) return;
      // The labels can carry a team prefix, a rank or the score line: only the name part changes
      if (state.playerName != null) state.playerName = NameReplacer.replaceName(state.playerName, real, nick);
      if (state.displayName != null) state.displayName = NameReplacer.replaceName(state.displayName, real, nick);
   }
}
