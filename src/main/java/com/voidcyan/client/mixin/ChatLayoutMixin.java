package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidcyan.client.module.ChatLayout;
import java.util.function.Consumer;
import net.minecraft.client.gui.hud.ChatHud;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Edit HUD Chat: moves and resizes the chat. Done inside the shared chat layout, so drawing and clicking on chat
 * (links, hover text) both use the new position.
 */
@Mixin(ChatHud.class)
public abstract class ChatLayoutMixin {
   @Unique
   private int voidcyan$lastWidth = -1;

   @Inject(method = "getWidth()I", at = @At("RETURN"), cancellable = true)
   private void voidcyan$width(CallbackInfoReturnable<Integer> cir) {
      // The chat's background reaches 8 past its text width; take that off so the background fills the box exactly
      if (ChatLayout.active()) cir.setReturnValue(Math.max(32, ChatLayout.widthPx() - 8));
   }

   @Inject(method = "getHeight()I", at = @At("RETURN"), cancellable = true)
   private void voidcyan$height(CallbackInfoReturnable<Integer> cir) {
      if (com.voidcyan.client.module.ChatPeek.peeking()) {
         // Chat Peek shows more history, like the open chat does (with Edit HUD Chat: twice the box, growing upward)
         net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
         int tall = ChatLayout.active() ? voidcyan$unscaled(Math.min(ChatLayout.heightPx() * 2, ChatLayout.anchorHeight() - 50))
            : ChatHud.getHeight(mc.options.getChatHeightFocused().getValue());
         cir.setReturnValue(Math.max(cir.getReturnValue(), tall));
         return;
      }
      if (ChatLayout.active()) cir.setReturnValue(voidcyan$unscaled(ChatLayout.heightPx()));
   }

   /**
    * Vanilla counts the visible lines as getHeight() / line height and then draws them at the Chat Text Size, so the
    * box would shrink with a small chat size (0.6 = 60% of the box). Undo that so the chat fills the box exactly.
    */
   @Unique
   private static int voidcyan$unscaled(int px) {
      double f = net.minecraft.client.MinecraftClient.getInstance().options.getChatScale().getValue();
      return f > 0.05 ? (int)Math.round(px / f) : px;
   }

   /** Width changed (resized, or the setting toggled): re-wrap the lines to the new width. */
   @Inject(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"))
   private void voidcyan$rewrap(CallbackInfo ci) {
      int w = ChatLayout.active() ? ChatLayout.widthPx() : -1;
      if (w != this.voidcyan$lastWidth) {
         boolean first = this.voidcyan$lastWidth == -1 && w == -1;
         this.voidcyan$lastWidth = w;
         if (!first) ((ChatHud)(Object)this).reset();
      }
   }

   /** Bottom of the chat (vanilla: window height - 40). */
   @ModifyVariable(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private int voidcyan$anchor(int windowHeight) {
      return ChatLayout.active() ? ChatLayout.anchorHeight() : windowHeight;
   }

   /** Left edge: shift the whole chat pose sideways. */
   @WrapOperation(
      method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHud$Backend;updatePose(Ljava/util/function/Consumer;)V")
   )
   private void voidcyan$shift(ChatHud.Backend backend, Consumer<Matrix3x2f> pose, Operation<Void> original) {
      if (!ChatLayout.active() || ChatLayout.xPx() == 0) {
         original.call(backend, pose);
         return;
      }
      original.call(backend, (Consumer<Matrix3x2f>)m -> {
         m.translate(ChatLayout.xPx(), 0.0F);
         pose.accept(m);
      });
   }
}
