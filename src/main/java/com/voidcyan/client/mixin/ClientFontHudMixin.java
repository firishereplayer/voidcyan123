package com.voidcyan.client.mixin;

import com.voidcyan.client.util.ClientFonts;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client Font in VoidCyan menus only: the HUD and chat drawn behind a menu keep Minecraft's font. */
@Mixin(InGameHud.class)
public class ClientFontHudMixin {
   @Inject(method = "render", at = @At("HEAD"))
   private void voidcyan$fontHudStart(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
      ClientFonts.outside++;
   }

   @Inject(method = "render", at = @At("RETURN"))
   private void voidcyan$fontHudEnd(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
      if (ClientFonts.outside > 0) ClientFonts.outside--;
   }
}
