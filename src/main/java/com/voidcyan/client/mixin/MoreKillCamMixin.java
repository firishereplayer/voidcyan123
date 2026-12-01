package com.voidcyan.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kill Cam: the camera orbits the spot where your opponent went down. */
@Mixin(Camera.class)
public abstract class MoreKillCamMixin {
   @Shadow
   protected abstract void setPos(double x, double y, double z);

   @Shadow
   protected abstract void setRotation(float yaw, float pitch);

   @Inject(method = "update", at = @At("TAIL"), require = 0)
   private void vc$killCam(World area, Entity focused, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      if (MinecraftClient.getInstance().gameRenderer.getCamera() != (Object)this) return;
      double[] cam = com.voidcyan.client.more.MoreModules.cameraOverride(tickProgress);
      if (cam == null) return;
      this.setRotation((float)cam[3], (float)cam[4]);
      this.setPos(cam[0], cam[1], cam[2]);
   }
}
