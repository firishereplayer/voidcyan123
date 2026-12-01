package com.voidcyan.client.mixin;

import com.voidcyan.client.util.ClientFonts;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client Font in VoidCyan menus only: the world (name tags, 3D lyrics) drawn behind a menu counts as outside it. The count
 * starts over each frame, so a frame cut short can't leave the font switched off.
 */
@Mixin(GameRenderer.class)
public class ClientFontScopeMixin {
   @Inject(method = "render", at = @At("HEAD"))
   private void voidcyan$fontFrame(RenderTickCounter counter, boolean tick, CallbackInfo ci) {
      ClientFonts.outside = 0;
   }

   @Inject(method = "renderWorld", at = @At("HEAD"))
   private void voidcyan$fontWorldStart(RenderTickCounter counter, CallbackInfo ci) {
      ClientFonts.outside++;
   }

   @Inject(method = "renderWorld", at = @At("RETURN"))
   private void voidcyan$fontWorldEnd(RenderTickCounter counter, CallbackInfo ci) {
      if (ClientFonts.outside > 0) ClientFonts.outside--;
   }
}
