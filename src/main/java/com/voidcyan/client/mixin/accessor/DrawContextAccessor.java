package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The GUI render state a DrawContext writes into (HUD FPS Limit records and replays it). */
@Mixin(DrawContext.class)
public interface DrawContextAccessor {
   @Accessor("state")
   GuiRenderState voidcyan$getState();
}
