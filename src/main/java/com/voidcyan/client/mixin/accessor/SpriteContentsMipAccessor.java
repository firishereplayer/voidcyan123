package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** World Change: a sprite's own pixels at every mip level (never changed; the atlas copy is repainted from them). */
@Mixin(SpriteContents.class)
public interface SpriteContentsMipAccessor {
   @Accessor("mipmapLevelsImages")
   NativeImage[] voidcyan$mips();
}
