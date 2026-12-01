package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ChatPeek;
import java.util.List;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chat Peek (show the whole chat while the key is held/toggled) and Chat Heads (sender heads before player messages). */
@Mixin(ChatHud.class)
public class ChatPeekMixin {
   @Shadow
   private List<ChatHudLine.Visible> visibleMessages;

   @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V", at = @At("HEAD"))
   private void voidcyan$captureContext(DrawContext context, TextRenderer tr, int ticks, int mx, int my, boolean focused, boolean interactable, CallbackInfo ci) {
      ChatPeek.context = context;
   }

   @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V", at = @At("RETURN"))
   private void voidcyan$releaseContext(DrawContext context, TextRenderer tr, int ticks, int mx, int my, boolean focused, boolean interactable, CallbackInfo ci) {
      ChatPeek.context = null;
   }

   /** Peeking renders the chat in its "open" mode: every recent line, no fading. */
   @ModifyVariable(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"), argsOnly = true)
   private boolean voidcyan$peekFocused(boolean focused) {
      return focused || ChatPeek.peeking();
   }

   @ModifyVariable(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"), argsOnly = true)
   private ChatHud.Backend voidcyan$wrapBackend(ChatHud.Backend backend) {
      return ChatPeek.wrap(backend);
   }

   /** Leave room for the head so wrapped lines still fit the chat width. */
   @ModifyArg(
      method = "addVisibleMessage",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/ChatHudLine;breakLines(Lnet/minecraft/client/font/TextRenderer;I)Ljava/util/List;"),
      index = 1
   )
   private int voidcyan$narrowForHeads(int width) {
      return ChatPeek.headsOn() ? Math.max(40, width - ChatPeek.HEAD_SHIFT) : width;
   }

   /** Remember the first line of each player message so its head is drawn there. */
   @Inject(method = "addVisibleMessage", at = @At("TAIL"))
   private void voidcyan$tagHead(ChatHudLine message, CallbackInfo ci) {
      if (!ChatPeek.headsOn() || this.visibleMessages.isEmpty()) return;
      String sender = VoidCyanClient.extractChatSender(message.content().getString());
      if (sender == null) return;
      // Newest message is at index 0 (its last line); walk up to its first line.
      int j = 0;
      while (j + 1 < this.visibleMessages.size() && !this.visibleMessages.get(j + 1).endOfEntry()) j++;
      ChatPeek.rememberHead(this.visibleMessages.get(j).content(), sender);
   }
}
