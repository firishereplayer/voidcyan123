package com.voidcyan.client.mixin;

import com.voidcyan.client.menu.MainMenu;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Main Menu: menus outside a world (worlds, servers, options) show the main menu's background. */
@Mixin(Screen.class)
public class MenuBackgroundScreenMixin {
   @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$menuBackground(DrawContext ctx, float delta, CallbackInfo ci) {
      if (MainMenu.drawMenuBackground(ctx)) ci.cancel();
   }
}
