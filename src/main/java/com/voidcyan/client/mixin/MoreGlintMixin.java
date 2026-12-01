package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchant Glint: the speed and pattern size of the glint scroll. */
@Mixin(TextureTransform.class)
public class MoreGlintMixin {
   @Redirect(method = "getGlintTransformation", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMeasuringTimeMs()J"), require = 0)
   private static long voidcyan$glintClock() {
      return MoreModules.glintTime(Util.getMeasuringTimeMs());
   }

   @ModifyVariable(method = "getGlintTransformation", at = @At("HEAD"), argsOnly = true, require = 0)
   private static float voidcyan$glintSize(float scale) {
      return MoreModules.glintScale(scale);
   }
}
