package com.voidcyan.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.voidcyan.client.module.ThreeDUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D UI: the HUD is drawn on its own first, then the container screen goes through ThreeDUi. */
@Mixin(GameRenderer.class)
public class ThreeDUiGameRendererMixin {
   @Shadow
   @Final
   private MinecraftClient client;
   @Shadow
   @Final
   private GuiRenderer guiRenderer;
   @Shadow
   @Final
   private FogRenderer fogRenderer;
   @Shadow
   @Final
   GuiRenderState guiState;

   @Inject(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V"),
      require = 0
   )
   private void voidcyan$hudFirst(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      if (ThreeDUi.begin(this.client)) this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
   }

   @Redirect(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"),
      require = 0
   )
   private void voidcyan$screen3d(GuiRenderer gui, GpuBufferSlice fog) {
      if (ThreeDUi.frameActive && ThreeDUi.wanted(this.client)) ThreeDUi.render(this.client, gui, fog, this.guiState);
      else gui.render(fog);
   }
}
