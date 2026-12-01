package com.voidcyan.client.mixin.accessor;

import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The line a splash renderer shows (the custom main menu draws Minecraft's pick itself). */
@Mixin(SplashTextRenderer.class)
public interface SplashTextAccessor {
   @Accessor("text")
   Text voidcyan$getText();
}
