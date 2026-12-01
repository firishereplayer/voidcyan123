package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ThreeDUi;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D UI: no dark full-screen tint behind a turned container (it would turn with the panel). */
@Mixin(Screen.class)
public class ThreeDUiScreenMixin {
   @Inject(method = "renderInGameBackground", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$noDim(DrawContext context, CallbackInfo ci) {
      if ((Object)this instanceof HandledScreen<?> && ThreeDUi.mapsMouse()) ci.cancel();
   }
}
