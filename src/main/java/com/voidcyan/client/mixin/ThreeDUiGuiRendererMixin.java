package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ThreeDUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 3D UI: while capturing, the GUI draws into the offscreen picture instead of the screen. */
@Mixin(GuiRenderer.class)
public class ThreeDUiGuiRendererMixin {
   @Redirect(
      method = "renderPreparedDraws",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getFramebuffer()Lnet/minecraft/client/gl/Framebuffer;"),
      require = 0
   )
   private Framebuffer voidcyan$target(MinecraftClient mc) {
      return ThreeDUi.capturing && ThreeDUi.target() != null ? ThreeDUi.target() : mc.getFramebuffer();
   }
}
