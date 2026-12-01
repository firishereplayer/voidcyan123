package com.voidcyan.client.mixin.accessor;

import java.util.List;
import java.util.Map;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** World Change: the block atlas's sprites, animations and size, so the module can repaint it in place. */
@Mixin(SpriteAtlasTexture.class)
public interface SpriteAtlasAccessor {
   @Accessor("sprites")
   Map<Identifier, Sprite> voidcyan$sprites();

   @Accessor("animators")
   List<SpriteContents.Animator> voidcyan$animators();

   @Accessor("width")
   int voidcyan$atlasWidth();

   @Accessor("height")
   int voidcyan$atlasHeight();
}
