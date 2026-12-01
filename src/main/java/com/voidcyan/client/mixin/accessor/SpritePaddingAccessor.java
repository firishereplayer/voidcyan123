package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.texture.Sprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** World Change: the border a sprite keeps around itself in the atlas. */
@Mixin(Sprite.class)
public interface SpritePaddingAccessor {
   @Accessor("padding")
   int voidcyan$padding();
}
