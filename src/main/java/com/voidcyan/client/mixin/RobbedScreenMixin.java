package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ItemNotifications;
import com.voidcyan.client.module.RobbedCheck;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Did I Get Robbed: show the alerts on top of the open container and remember its contents when it closes. */
@Mixin(HandledScreen.class)
public abstract class RobbedScreenMixin {
   @Shadow @Final protected ScreenHandler handler;

   @Inject(method = "render", at = @At("TAIL"))
   private void voidcyan$drawAlerts(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (!ItemNotifications.hasAlerts()) return;
      context.createNewRootLayer();
      VoidCyanClient.applyScale(context, VoidCyanClient.itemNotifX, VoidCyanClient.itemNotifY, VoidCyanClient.itemNotifScale);
      ItemNotifications.render(context);
      VoidCyanClient.resetScale(context);
   }

   @Inject(method = "removed", at = @At("HEAD"))
   private void voidcyan$rememberContents(CallbackInfo ci) {
      RobbedCheck.onClose(this.handler);
   }
}
