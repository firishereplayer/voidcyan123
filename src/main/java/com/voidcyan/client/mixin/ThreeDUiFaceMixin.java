package com.voidcyan.client.mixin;

import com.voidcyan.client.module.ThreeDUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D UI, Beside You: while a container is open your player turns to face the camera and looks right at you. Only the
 * drawn model turns; where you are really looking (and what the server sees) doesn't change.
 */
@Mixin(ArmedEntityRenderState.class)
public class ThreeDUiFaceMixin {
   @Inject(method = "updateRenderState", at = @At("RETURN"))
   private static void voidcyan$faceCamera(LivingEntity entity, ArmedEntityRenderState state, ItemModelManager itemModelManager, float tickDelta, CallbackInfo ci) {
      if (!(state instanceof PlayerEntityRenderState)) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || entity != mc.player) return;
      float k = ThreeDUi.faceAmount();
      if (k <= 0.0F) return;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      Vec3d eye = entity.getLerpedPos(tickDelta).add(0.0, entity.getStandingEyeHeight(), 0.0);
      double dx = cam.x - eye.x, dy = cam.y - eye.y, dz = cam.z - eye.z;
      double flat = Math.sqrt(dx * dx + dz * dz);
      if (flat < 1.0E-4 && Math.abs(dy) < 1.0E-4) return;
      float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float pitch = MathHelper.clamp((float)-Math.toDegrees(Math.atan2(dy, flat)), -60.0F, 60.0F);
      // Eases round from where you were facing as the menu opens
      float head = state.bodyYaw + state.relativeHeadYaw;
      state.bodyYaw = state.bodyYaw + MathHelper.wrapDegrees(yaw - state.bodyYaw) * k;
      state.relativeHeadYaw = MathHelper.wrapDegrees(head + MathHelper.wrapDegrees(yaw - head) * k - state.bodyYaw);
      state.pitch = state.pitch + (pitch - state.pitch) * k;
   }
}
