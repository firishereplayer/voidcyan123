package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ChatBubbleRenderer;
import com.voidcyan.client.util.NameReplacer;
import java.util.List;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChatHud.class})
public class ChatHudMixin {
   @Shadow
   private List<ChatHudLine> messages;
   @Shadow
   private List<ChatHudLine.Visible> visibleMessages;
   private static String lastMessage = "";
   private static int repeatCount = 1;

   @Inject(
      method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void onAddMessage(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
      if (!VoidCyanClient.isChatModuleEnabled) return;
      String plain = message.getString();
      String sender = VoidCyanClient.extractChatSender(plain);
      if (sender != null) {
         if (VoidCyanClient.isChatBubblesEnabled) {
            ChatBubbleRenderer.addMessage(sender, VoidCyanClient.chatBody(plain, sender));
         }

         if (VoidCyanClient.isChatRangeFilterEnabled && !VoidCyanClient.isSenderInRange(sender)) {
            ci.cancel();
         }
      }
   }

   @ModifyConstant(method = {"addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", "addVisibleMessage"}, constant = @Constant(intValue = 100))
   private int modifyMaxMessages(int original) {
      return VoidCyanClient.isChatModuleEnabled && VoidCyanClient.isChatUnlimitedHistoryEnabled ? 100000 : original;
   }

   /** Shared waypoints in chat get a clickable [+ Add] (every message passes through this overload once). */
   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
      at = @At("HEAD"),
      argsOnly = true
   )
   private Text voidcyan$waypointButton(Text message) {
      return com.voidcyan.client.module.WaypointShare.decorate(message);
   }

   @ModifyVariable(
      method = {"addMessage"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private Text modifyChatMessage(Text message) {
      if (VoidCyanClient.isChatModuleEnabled) {
         String plain = message.getString();
         String blocked = VoidCyanClient.filterHarmfulPlain(plain);
         if (!blocked.equals(plain)) {
            return Text.literal(blocked);
         }

         if (VoidCyanClient.isChatRepeatCompactEnabled) {
            if (plain.equals(lastMessage)) {
               repeatCount++;
               if (!this.messages.isEmpty()) this.messages.removeFirst();
               if (!this.visibleMessages.isEmpty()) {
                  this.visibleMessages.removeFirst();
                  while (!this.visibleMessages.isEmpty() && !this.visibleMessages.get(0).endOfEntry()) this.visibleMessages.removeFirst();
               }

               message = message.copy().append(Text.literal(" " + repeatCount + "x").withColor(VoidCyanClient.chatRepeatCountColor));
            } else {
               lastMessage = plain;
               repeatCount = 1;
            }
         }
      }

      for (String[] pair : VoidCyanClient.peerNickPairs()) message = NameReplacer.replaceName(message, pair[0], pair[1]);

      return NameReplacer.replaceInText(message);
   }

   /** Chat+: timestamp, mention highlight and click to copy. Declared after modifyChatMessage so repeat stacking compares the bare text. */
   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
      at = @At("HEAD"),
      argsOnly = true
   )
   private Text voidcyan$chatPlus(Text message) {
      return com.voidcyan.client.module.ChatPlus.decorate(message);
   }

   /** Chat+: the side bar on lines that mention you (set on the stored line, so it survives the chat re-wrapping). */
   @ModifyVariable(
      method = {"addVisibleMessage", "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ChatHudLine voidcyan$mentionBar(ChatHudLine line) {
      return com.voidcyan.client.module.ChatPlus.markLine(line);
   }
}
