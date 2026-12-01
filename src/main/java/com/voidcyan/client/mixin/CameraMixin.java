package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.Benchmark;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Camera.class})
public abstract class CameraMixin {
   @Shadow
   protected abstract void setPos(double x, double y, double z);

   @Shadow
   protected abstract void setRotation(float yaw, float pitch);

   /** The benchmark flies the camera along its own path; the player stays where it is. */
   @Inject(method = "update", at = @At("TAIL"))
   private void vc$benchmarkCamera(World area, Entity focused, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      if (MinecraftClient.getInstance().gameRenderer.getCamera() != (Object)this) return;
      double[] cam = Benchmark.camera();
      if (cam == null) return;
      this.setRotation((float)cam[3], (float)cam[4]);
      this.setPos(cam[0], cam[1], cam[2]);
   }

   @ModifyVariable(
      method = {"setRotation"},
      at = @At("HEAD"),
      ordinal = 0,
      argsOnly = true
   )
   private float modifyYaw(float yaw) {
      if (!(VoidCyanClient.isFreelookEnabled && VoidCyanClient.freelookActive || com.voidcyan.client.cosmetic.Emotes.freeCam())) return yaw;
      // Front view looks back at you: turn the freelook angle round the same way vanilla does
      return frontView() ? VoidCyanClient.freelookYaw + 180.0F : VoidCyanClient.freelookYaw;
   }

   private static boolean frontView() {
      return MinecraftClient.getInstance().options.getPerspective() == net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT;
   }

   @ModifyVariable(
      method = {"setRotation"},
      at = @At("HEAD"),
      ordinal = 1,
      argsOnly = true
   )
   private float modifyPitch(float pitch) {
      if (!(VoidCyanClient.isFreelookEnabled && VoidCyanClient.freelookActive || com.voidcyan.client.cosmetic.Emotes.freeCam())) return pitch;
      return frontView() ? -VoidCyanClient.freelookPitch : VoidCyanClient.freelookPitch;
   }
}
