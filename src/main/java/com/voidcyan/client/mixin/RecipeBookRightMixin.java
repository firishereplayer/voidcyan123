package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.recipebook.RecipeBookWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Inventory "Recipe Book On Right": mirrors the recipe book layout. The book offset becomes -86 instead of 86
 * (book right of the container), the container moves left by the same amount and the category tabs sit on the book's right edge.
 */
@Mixin(RecipeBookWidget.class)
public abstract class RecipeBookRightMixin {
   @Shadow private int leftOffset;
   @Shadow private boolean narrow;

   @Shadow
   public abstract boolean isOpen();

   @ModifyConstant(method = "reset", constant = @Constant(intValue = 86))
   private int voidcyan$mirrorOffset(int original) {
      return VoidCyanClient.inventoryRecipeRight ? -original : original;
   }

   /** Container x: mirror vanilla's "shift right to make room on the left" around the screen centre. */
   @Inject(method = "findLeftEdge", at = @At("RETURN"), cancellable = true)
   private void voidcyan$mirrorContainer(int width, int backgroundWidth, CallbackInfoReturnable<Integer> cir) {
      if (this.leftOffset < 0 && this.isOpen() && !this.narrow) cir.setReturnValue(width - cir.getReturnValue() - backgroundWidth);
   }

   /** Category tabs: right edge of the book instead of its left edge (which now touches the container). */
   @ModifyConstant(method = "refreshTabButtons", constant = @Constant(intValue = 30))
   private int voidcyan$tabsOnRight(int original) {
      return this.leftOffset < 0 ? -149 : original;
   }

   /** The mirrored book is still the wide layout for click/key handling. */
   @Inject(method = "isWide", at = @At("RETURN"), cancellable = true)
   private void voidcyan$stillWide(CallbackInfoReturnable<Boolean> cir) {
      if (this.leftOffset < 0) cir.setReturnValue(true);
   }
}
