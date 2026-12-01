package com.voidcyan.client.mixin;

import com.voidcyan.client.util.ClientFonts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.StyleSpriteSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Client Font: text in the default font is drawn (and measured) with the chosen modern font instead. */
@Mixin(TextRenderer.class)
public class ClientFontMixin {
   @ModifyVariable(method = "getGlyphs", at = @At("HEAD"), argsOnly = true)
   private StyleSpriteSource voidcyan$clientFont(StyleSpriteSource source) {
      if (source != StyleSpriteSource.DEFAULT && !StyleSpriteSource.DEFAULT.equals(source)) return source;
      StyleSpriteSource r = ClientFonts.replacement();
      return r != null ? r : source;
   }
}
