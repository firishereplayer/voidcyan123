package com.voidcyan.client.mixin;

import com.voidcyan.client.module.PersistentChunks;
import net.minecraft.client.world.ClientChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Don't Unload My Chunks: the client chunk area follows your render distance instead of the server's view distance.
 * Both the constructor (sized from the join packet) and updateLoadDistance go through getChunkMapRadius.
 */
@Mixin(ClientChunkManager.class)
public class PersistentChunkRadiusMixin {
   @ModifyVariable(method = "getChunkMapRadius", at = @At("HEAD"), argsOnly = true)
   private static int voidcyan$widen(int loadDistance) {
      return PersistentChunks.widenLoadDistance(loadDistance);
   }
}
