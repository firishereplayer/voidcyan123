package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ShulkerPreviewManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
   @Shadow
   protected Slot focusedSlot;

   @Inject(method = "removed", at = @At("HEAD"))
   private void onRemoved(CallbackInfo ci) {
      ShulkerPreviewManager.clearLock();
   }

   /** Every container screen draws its tooltip last (the player inventory skips render(), so the preview goes here). */
   @Inject(method = "drawMouseoverTooltip", at = @At("HEAD"), cancellable = true)
   private void voidcyan$hideTooltipUnderLockedPreview(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
      ShulkerPreviewManager.render(context, this.focusedSlot == null ? null : this.focusedSlot.getStack(), mouseX, mouseY);
      if (ShulkerPreviewManager.isOverLockedPreview(mouseX, mouseY)) {
         ci.cancel();
      } else if (this.focusedSlot != null && ShulkerPreviewManager.replacesTooltip(this.focusedSlot.getStack())) {
         ci.cancel();
      }
   }

}
