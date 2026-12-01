package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.HudAnim;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD Animations: tab list, title, action bar, boss bar and held item name animate in (and the tab list out). */
@Mixin(InGameHud.class)
public abstract class HudAnimMixin {
   @Shadow private Text title;
   @Shadow private int titleRemainTicks;
   @Shadow private int titleFadeOutTicks;
   @Shadow private int overlayRemaining;
   @Shadow private int heldItemTooltipFade;
   @Shadow @Final private PlayerListHud playerListHud;
   @Shadow @Final private BossBarHud bossBarHud;

   @Unique private static Scoreboard voidcyan$tabBoard;
   @Unique private static ScoreboardObjective voidcyan$tabObjective;

   @Inject(method = "setTitle", at = @At("HEAD"))
   private void voidcyan$titleStart(Text t, CallbackInfo ci) {
      HudAnim.titleStart = HudAnim.now();
   }

   // ---------------------------------------------------------------- tab list

   @WrapOperation(
      method = "renderPlayerList",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V")
   )
   private void voidcyan$tabIn(PlayerListHud hud, DrawContext ctx, int width, Scoreboard board, ScoreboardObjective obj, Operation<Void> original) {
      HudAnim.tabDrawnThisFrame = true;
      voidcyan$tabBoard = board;
      voidcyan$tabObjective = obj;
      int st = HudAnim.style(HudAnim.TAB);
      if (st == 0) {
         HudAnim.tabP = 1.0F;
         original.call(hud, ctx, width, board, obj);
         return;
      }
      HudAnim.tabP = HudAnim.stepToward(HudAnim.tabP, true, HudAnim.TAB);
      HudAnim.push(ctx, HudAnim.panelXf(st, HudAnim.tabP, width / 2.0F, 10.0F, 1));
      try {
         original.call(hud, ctx, width, board, obj);
      } finally {
         HudAnim.pop(ctx);
      }
   }

   @WrapOperation(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderPlayerList(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
   )
   private void voidcyan$tabOut(InGameHud self, DrawContext ctx, RenderTickCounter tc, Operation<Void> original) {
      HudAnim.tabDrawnThisFrame = false;
      original.call(self, ctx, tc);
      int st = HudAnim.style(HudAnim.TAB);
      if (HudAnim.tabDrawnThisFrame) return;
      if (st == 0 || HudAnim.tabP <= 0.0F || voidcyan$tabBoard == null) {
         HudAnim.tabP = 0.0F;
         HudAnim.tabLast = 0L;
         return;
      }
      // Key let go: keep drawing the list while it animates away
      HudAnim.tabP = HudAnim.stepToward(HudAnim.tabP, false, HudAnim.TAB);
      if (HudAnim.tabP <= 0.0F) {
         HudAnim.tabLast = 0L;
         return;
      }
      int width = ctx.getScaledWindowWidth();
      ctx.createNewRootLayer();
      HudAnim.push(ctx, HudAnim.panelXf(st, HudAnim.tabP, width / 2.0F, 10.0F, 1));
      try {
         this.playerListHud.render(ctx, width, voidcyan$tabBoard, voidcyan$tabObjective);
      } catch (RuntimeException ignored) {
         HudAnim.tabP = 0.0F;
      } finally {
         HudAnim.pop(ctx);
      }
   }

   // ---------------------------------------------------------------- title

   @WrapOperation(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderTitleAndSubtitle(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
   )
   private void voidcyan$title(InGameHud self, DrawContext ctx, RenderTickCounter tc, Operation<Void> original) {
      int st = HudAnim.style(HudAnim.TITLE);
      if (st == 0 || this.title == null || this.titleRemainTicks <= 0) {
         original.call(self, ctx, tc);
         return;
      }
      float in = HudAnim.since(HudAnim.titleStart, HudAnim.TITLE);
      float out = HudAnim.clamp01((this.titleRemainTicks - tc.getTickProgress(false)) / Math.max(1, this.titleFadeOutTicks));
      float p = Math.min(in, out);
      HudAnim.push(ctx, HudAnim.panelXf(st, p, ctx.getScaledWindowWidth() / 2.0F, ctx.getScaledWindowHeight() / 2.0F, 1));
      try {
         original.call(self, ctx, tc);
      } finally {
         HudAnim.pop(ctx);
      }
   }

   // ---------------------------------------------------------------- action bar

   @WrapOperation(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderOverlayMessage(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
   )
   private void voidcyan$actionBar(InGameHud self, DrawContext ctx, RenderTickCounter tc, Operation<Void> original) {
      int remain = this.overlayRemaining;
      // Servers resend the action bar every second: only animate when it shows up after being gone
      if (remain > 0 && HudAnim.lastOverlayRemaining <= 0) HudAnim.actionStart = HudAnim.now();
      HudAnim.lastOverlayRemaining = remain;
      int st = HudAnim.style(HudAnim.ACTION);
      if (st == 0 || remain <= 0) {
         original.call(self, ctx, tc);
         return;
      }
      float in = HudAnim.since(HudAnim.actionStart, HudAnim.ACTION);
      float out = HudAnim.clamp01((remain - tc.getTickProgress(false)) / 20.0F);
      float px = ctx.getScaledWindowWidth() / 2.0F;
      float py = ctx.getScaledWindowHeight() - 68.0F;
      if (VoidCyanClient.isActionBarEnabled) {
         px = VoidCyanClient.actionBarX + VoidCyanClient.actionBarWidth / 2.0F;
         py = VoidCyanClient.actionBarY + 4.0F;
      }
      HudAnim.push(ctx, HudAnim.panelXf(st, Math.min(in, out), px, py, -1));
      try {
         original.call(self, ctx, tc);
      } finally {
         HudAnim.pop(ctx);
      }
   }

   // ---------------------------------------------------------------- boss bar

   @WrapOperation(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderBossBarHud(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
   )
   private void voidcyan$boss(InGameHud self, DrawContext ctx, RenderTickCounter tc, Operation<Void> original) {
      boolean shown = !((BossBarHudAccessor)this.bossBarHud).voidcyan$bossBars().isEmpty();
      if (shown && !HudAnim.bossWasShown) HudAnim.bossStart = HudAnim.now();
      HudAnim.bossWasShown = shown;
      int st = HudAnim.style(HudAnim.BOSS);
      if (st == 0 || !shown) {
         original.call(self, ctx, tc);
         return;
      }
      HudAnim.push(ctx, HudAnim.panelXf(st, HudAnim.since(HudAnim.bossStart, HudAnim.BOSS), ctx.getScaledWindowWidth() / 2.0F, 12.0F, 1));
      try {
         original.call(self, ctx, tc);
      } finally {
         HudAnim.pop(ctx);
      }
   }

   // ---------------------------------------------------------------- held item name

   @WrapOperation(
      method = "renderMainHud",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderHeldItemTooltip(Lnet/minecraft/client/gui/DrawContext;)V")
   )
   private void voidcyan$itemName(InGameHud self, DrawContext ctx, Operation<Void> original) {
      int fade = this.heldItemTooltipFade;
      if (fade > HudAnim.lastItemFade) HudAnim.itemStart = HudAnim.now();
      HudAnim.lastItemFade = fade;
      int st = HudAnim.style(HudAnim.ITEM);
      if (st == 0 || fade <= 0) {
         original.call(self, ctx);
         return;
      }
      float in = HudAnim.since(HudAnim.itemStart, HudAnim.ITEM);
      float out = HudAnim.clamp01(fade / 10.0F);
      HudAnim.push(ctx, HudAnim.panelXf(st, Math.min(in, out), ctx.getScaledWindowWidth() / 2.0F, ctx.getScaledWindowHeight() - 55.0F, -1));
      try {
         original.call(self, ctx);
      } finally {
         HudAnim.pop(ctx);
      }
   }
}
