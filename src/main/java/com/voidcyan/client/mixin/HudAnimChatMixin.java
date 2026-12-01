package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.module.ChatLayout;
import com.voidcyan.client.module.HudAnim;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD Animations: each new chat line slides / fades / pops / types itself in. */
@Mixin(ChatHud.class)
public class HudAnimChatMixin {
   @Shadow @Final private List<ChatHudLine.Visible> visibleMessages;

   @Shadow
   private double getChatScale() {
      throw new AssertionError();
   }

   @Shadow
   private int getLineHeight() {
      throw new AssertionError();
   }

   @Unique private boolean voidcyan$onHud;
   @Unique private boolean voidcyan$refreshing;
   @Unique private ChatHud.Backend voidcyan$backend;
   @Unique private int voidcyan$bottom;
   @Unique private int voidcyan$lineHeight;
   @Unique private ChatHudLine.Visible voidcyan$headBefore;

   @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V", at = @At("HEAD"))
   private void voidcyan$hudStart(DrawContext ctx, TextRenderer tr, int a, int b, int c, boolean d, boolean e, CallbackInfo ci) {
      this.voidcyan$onHud = true;
   }

   @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V", at = @At("RETURN"))
   private void voidcyan$hudEnd(DrawContext ctx, TextRenderer tr, int a, int b, int c, boolean d, boolean e, CallbackInfo ci) {
      this.voidcyan$onHud = false;
      this.voidcyan$backend = null;
   }

   @Inject(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"))
   private void voidcyan$capture(ChatHud.Backend backend, int windowHeight, int tick, boolean expanded, CallbackInfo ci) {
      this.voidcyan$backend = this.voidcyan$onHud ? backend : null;
      if (this.voidcyan$backend == null) return;
      int wh = ChatLayout.active() ? ChatLayout.anchorHeight() : windowHeight;
      float scale = (float)this.getChatScale();
      this.voidcyan$bottom = MathHelper.floor((wh - 40) / scale);
      this.voidcyan$lineHeight = this.getLineHeight();
   }

   @Inject(method = "refresh", at = @At("HEAD"))
   private void voidcyan$refreshStart(CallbackInfo ci) {
      this.voidcyan$refreshing = true;
   }

   @Inject(method = "refresh", at = @At("RETURN"))
   private void voidcyan$refreshEnd(CallbackInfo ci) {
      this.voidcyan$refreshing = false;
   }

   @Inject(method = "addVisibleMessage", at = @At("HEAD"))
   private void voidcyan$addHead(ChatHudLine line, CallbackInfo ci) {
      this.voidcyan$headBefore = this.visibleMessages.isEmpty() ? null : this.visibleMessages.get(0);
   }

   @Inject(method = "addVisibleMessage", at = @At("TAIL"))
   private void voidcyan$addTail(ChatHudLine line, CallbackInfo ci) {
      if (this.voidcyan$refreshing || !HudAnim.enabled) return;
      // New lines go in at the front; stamp each one up to where the old newest line now sits
      for (int i = 0; i < this.visibleMessages.size() && i < 50; i++) {
         ChatHudLine.Visible v = this.visibleMessages.get(i);
         if (v == this.voidcyan$headBefore) break;
         HudAnim.chatLineAdded(v);
      }
   }

   @WrapOperation(
      method = "forEachVisibleLine",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud$LineConsumer;accept(Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;IF)V")
   )
   private void voidcyan$animateLine(ChatHud.LineConsumer consumer, ChatHudLine.Visible line, int idx, float opacity, Operation<Void> original) {
      ChatHud.Backend backend = this.voidcyan$backend;
      int st = HudAnim.style(HudAnim.CHAT);
      Long born = st == 0 || backend == null ? null : HudAnim.CHAT_BIRTH.get(line);
      if (born == null) {
         original.call(consumer, line, idx, opacity);
         return;
      }
      float age = HudAnim.now() - born;
      int chars = st == 5 ? HudAnim.length(line.content()) : 0;
      if (!HudAnim.chatAnimating(st, age, chars)) {
         original.call(consumer, line, idx, opacity);
         return;
      }
      int lh = this.voidcyan$lineHeight;
      float py = this.voidcyan$bottom - idx * lh - lh / 2.0F;
      HudAnim.Xf xf = HudAnim.chatXf(st, age, 0.0F, py, lh, chars);
      ChatHudLine.Visible drawn = line;
      if (xf.reveal < 1.0F) {
         drawn = new ChatHudLine.Visible(line.addedTime(), HudAnim.truncate(line.content(), (int)(xf.reveal * chars)), line.indicator(), line.endOfEntry());
      }
      boolean moved = !xf.identity();
      if (moved) {
         backend.updatePose((Consumer<Matrix3x2f>)m -> {
            if (m instanceof Matrix3x2fStack s) s.pushMatrix();
            xf.apply(m);
         });
      }
      try {
         original.call(consumer, drawn, idx, opacity * HudAnim.clamp01(xf.alpha));
      } finally {
         if (moved) {
            backend.updatePose((Consumer<Matrix3x2f>)m -> {
               if (m instanceof Matrix3x2fStack s) s.popMatrix();
            });
         }
      }
   }
}
