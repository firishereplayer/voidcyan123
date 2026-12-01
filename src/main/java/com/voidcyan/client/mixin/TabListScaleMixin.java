package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tab List Size: the player list (Tab) drawn smaller or bigger. It's laid out for the screen width divided by the size,
 * so a smaller list keeps its columns and fits in less of the screen.
 */
@Mixin(PlayerListHud.class)
public class TabListScaleMixin {
   @Unique
   private boolean voidcyan$scaled;

   @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private int voidcyan$tabWidth(int width) {
      float s = VoidCyanClient.tabListScale;
      return Math.abs(s - 1.0F) < 0.01F ? width : Math.round(width / s);
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void voidcyan$tabScale(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
      float s = VoidCyanClient.tabListScale;
      this.voidcyan$scaled = Math.abs(s - 1.0F) >= 0.01F;
      if (this.voidcyan$scaled) {
         context.getMatrices().pushMatrix();
         context.getMatrices().scale(s, s);
      }
   }

   @Inject(method = "render", at = @At("RETURN"))
   private void voidcyan$tabScaleEnd(DrawContext context, int width, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
      if (this.voidcyan$scaled) {
         this.voidcyan$scaled = false;
         context.getMatrices().popMatrix();
      }
   }
}
