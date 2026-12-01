package com.voidcyan.client.mixin.accessor;

import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.data.TrackedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerLikeEntity.class)
public interface PlayerLikeEntityAccessor {
   @Accessor("PLAYER_MODE_CUSTOMIZATION_ID")
   static TrackedData<Byte> voidcyan$partsId() {
      throw new AssertionError();
   }
}
