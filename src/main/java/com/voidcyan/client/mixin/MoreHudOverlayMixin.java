package com.voidcyan.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Full-screen layers drawn over the rest of the HUD (Kill Cam bars, AFK Screensaver). */
@Mixin(InGameHud.class)
public class MoreHudOverlayMixin {
   @Inject(method = "render", at = @At("TAIL"), require = 0)
   private void vc$moreOverlay(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      com.voidcyan.client.more.MoreModules.renderOverlay(context);
   }
}
