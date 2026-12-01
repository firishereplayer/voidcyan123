package com.voidcyan.client.mixin.accessor;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The vanilla shader snippets, so waypoint pipelines can reuse them with depth testing turned off. */
@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
   @Accessor("RENDERTYPE_LINES_SNIPPET")
   static RenderPipeline.Snippet voidcyan$linesSnippet() {
      throw new AssertionError();
   }

   @Accessor("POSITION_TEX_COLOR_SNIPPET")
   static RenderPipeline.Snippet voidcyan$positionTexColorSnippet() {
      throw new AssertionError();
   }

   @Accessor("POSITION_COLOR_SNIPPET")
   static RenderPipeline.Snippet voidcyan$positionColorSnippet() {
      throw new AssertionError();
   }
}
