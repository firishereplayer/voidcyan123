package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import java.util.Optional;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Map Preview: gives filled maps a picture in their tooltip. */
@Mixin(ItemStack.class)
public class MoreMapTooltipMixin {
   @Inject(method = "getTooltipData", at = @At("RETURN"), cancellable = true, require = 0)
   private void voidcyan$mapTip(CallbackInfoReturnable<Optional<TooltipData>> cir) {
      Optional<TooltipData> tip = MoreModules.mapTip((ItemStack)(Object)this, cir.getReturnValue());
      if (tip != null) cir.setReturnValue(tip);
   }
}
