package com.voidcyan.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the Custom Hotbar draw slots with vanilla's item drawing (pop animation, durability, counts). */
@Mixin(InGameHud.class)
public interface InGameHudInvoker {
   @Invoker("renderHotbarItem")
   void voidcyan$renderHotbarItem(DrawContext context, int x, int y, RenderTickCounter tickCounter, PlayerEntity player, ItemStack stack, int seed);
}
