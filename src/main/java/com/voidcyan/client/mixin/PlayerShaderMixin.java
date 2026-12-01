package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.PlayerShaderFill;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player Shader: marks the players that get the shader (in range, not invisible, yourself only if Self is on). The
 * outline and fill styles are drawn by PlayerShaderFill on the model itself, depth tested, so walls hide them: a look,
 * not an ESP. (The vanilla glow outline is not used: it always draws through blocks.)
 */
@Mixin(EntityRenderer.class)
public class PlayerShaderMixin {
   @Inject(method = "updateRenderState", at = @At("TAIL"))
   private void voidcyan$playerOutline(Entity entity, EntityRenderState state, float tickProgress, CallbackInfo ci) {
      if (!(entity instanceof PlayerEntity)) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean on = VoidCyanClient.isPlayerShaderEnabled && mc.player != null && !entity.isInvisibleTo(mc.player)
         && (VoidCyanClient.playerShaderSelf || entity != mc.player) && inRange(mc, entity);
      PlayerShaderFill.mark(entity.getId(), on);
   }

   /** Within the Range setting of you (its last step means any distance). */
   private static boolean inRange(MinecraftClient mc, Entity entity) {
      int r = VoidCyanClient.playerShaderRange;
      return r >= VoidCyanClient.PLAYER_SHADER_ANY || mc.player == null || mc.player.squaredDistanceTo(entity) <= (double)r * r;
   }
}
