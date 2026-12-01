package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** RenderLayer.of is package-private; used to build the waypoint through-walls layers. */
@Mixin(RenderLayer.class)
public interface RenderLayerInvoker {
   @Invoker("of")
   static RenderLayer voidcyan$of(String name, RenderSetup setup) {
      throw new AssertionError();
   }
}
