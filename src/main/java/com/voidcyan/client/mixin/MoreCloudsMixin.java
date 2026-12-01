package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import com.voidcyan.client.more.MoreVisual;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.CloudRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Clouds: draws the clouds again with the changed color, height, speed and style. */
@Mixin(CloudRenderer.class)
public class MoreCloudsMixin {
   @Unique
   private static boolean voidcyan$inner;

   @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true, require = 0)
   private void voidcyan$clouds(int color, CloudRenderMode mode, float height, Vec3d cam, long ticks, float tickProgress, CallbackInfo ci) {
      if (voidcyan$inner) return;
      if (com.voidcyan.client.more.WorldChange.hidesClouds()) {
         ci.cancel();
         return;
      }
      MoreVisual.CloudArgs a = MoreModules.clouds(color, mode, height, ticks, tickProgress);
      if (a == null) return;
      voidcyan$inner = true;
      try {
         ((CloudRenderer)(Object)this).renderClouds(a.color, a.mode, a.height, cam, a.ticks, a.tickProgress);
      } finally {
         voidcyan$inner = false;
      }
      ci.cancel();
   }
}
