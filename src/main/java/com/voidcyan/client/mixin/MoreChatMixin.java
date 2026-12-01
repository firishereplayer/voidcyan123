package com.voidcyan.client.mixin;

import com.voidcyan.client.more.MoreModules;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Chat Highlights: colors your name and chosen words in new chat lines. */
@Mixin(ChatHud.class)
public class MoreChatMixin {
   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private Text voidcyan$highlight(Text message) {
      return MoreModules.chatHighlight(message);
   }
}
