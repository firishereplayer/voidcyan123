package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.mixin.accessor.DrawContextAccessor;
import com.voidcyan.client.module.HudFrameCache;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * HUD FPS Limit: wraps the whole HUD draw (vanilla and every mod's HUD callbacks). On frames between HUD updates
 * the last HUD frame is replayed instead, so it never disappears for a frame.
 */
@Mixin(GameRenderer.class)
public class HudFpsLimitMixin {
   @WrapOperation(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
   )
   private void voidcyan$limitHudFps(InGameHud hud, DrawContext context, RenderTickCounter tick, Operation<Void> original) {
      var state = ((DrawContextAccessor)context).voidcyan$getState();
      if (HudFrameCache.shouldReplay() && HudFrameCache.replay(state)) {
         // Things that must still happen every real frame (FPS graph, click counting)
         VoidCyanClient.onHudFrameSkipped();
         VoidCyanClient.renderLiveHud(context);
         return;
      }

      HudFrameCache.beginRecord(state);
      try {
         original.call(hud, context, tick);
      } finally {
         HudFrameCache.endRecord();
      }
      // World-pinned markers are never cached: they'd lag behind the camera at the HUD frame rate
      VoidCyanClient.renderLiveHud(context);
   }
}
