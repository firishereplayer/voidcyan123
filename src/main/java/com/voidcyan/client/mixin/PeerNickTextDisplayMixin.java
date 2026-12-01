package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Peer Nick on floating text (servers often draw their own name tags as text displays above players). */
@Mixin(DisplayEntity.TextDisplayEntity.class)
public class PeerNickTextDisplayMixin {
   @Shadow
   private DisplayEntity.TextDisplayEntity.TextLines textLines;
   @Unique
   private int voidcyan$nickVersion;

   /** The lines are worked out once and kept: work them out again when the nicks change. */
   @Inject(method = "splitLines", at = @At("HEAD"))
   private void voidcyan$refresh(DisplayEntity.TextDisplayEntity.LineSplitter splitter, CallbackInfoReturnable<DisplayEntity.TextDisplayEntity.TextLines> cir) {
      int v = VoidCyanClient.peerNickVersion();
      if (v != this.voidcyan$nickVersion) {
         this.voidcyan$nickVersion = v;
         this.textLines = null;
      }
   }

   @ModifyArg(
      method = "splitLines",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/decoration/DisplayEntity$TextDisplayEntity$LineSplitter;split(Lnet/minecraft/text/Text;I)Lnet/minecraft/entity/decoration/DisplayEntity$TextDisplayEntity$TextLines;"),
      index = 0
   )
   private Text voidcyan$nick(Text text) {
      return VoidCyanClient.peerNickText(text);
   }
}
