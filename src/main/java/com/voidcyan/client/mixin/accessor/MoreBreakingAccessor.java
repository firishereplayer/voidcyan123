package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Mining progress for Break Progress. */
@Mixin(ClientPlayerInteractionManager.class)
public interface MoreBreakingAccessor {
   @Accessor("breakingBlock")
   boolean voidcyan$breaking();

   @Accessor("currentBreakingProgress")
   float voidcyan$breakingProgress();

   @Accessor("currentBreakingPos")
   BlockPos voidcyan$breakingPos();
}
