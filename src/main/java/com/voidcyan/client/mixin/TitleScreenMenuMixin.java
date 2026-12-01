package com.voidcyan.client.mixin;

import com.voidcyan.client.menu.MainMenu;
import com.voidcyan.client.mixin.accessor.SplashTextAccessor;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Custom Main Menu: the title screen draws VoidCyan's menu instead of its own. Minecraft's buttons stay in place
 * but hidden, and the menu presses them, so other mods hooked onto them still work.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMenuMixin extends Screen {
   @Shadow
   private SplashTextRenderer splashText;

   protected TitleScreenMenuMixin(Text title) {
      super(title);
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void voidcyan$menuInit(CallbackInfo ci) {
      if (MainMenu.active()) MainMenu.onInit((Screen)(Object)this);
   }

   @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
   private void voidcyan$menuBackground(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (MainMenu.active()) ci.cancel();
   }

   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void voidcyan$menuRender(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (!MainMenu.active()) return;
      ci.cancel();
      try {
         Text t = this.splashText == null ? null : ((SplashTextAccessor)this.splashText).voidcyan$getText();
         MainMenu.vanillaSplash = t == null ? "" : t.getString();
      } catch (Throwable ignored) {
         MainMenu.vanillaSplash = "";
      }
      MainMenu.renderScreen(ctx, (Screen)(Object)this);
   }

   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void voidcyan$menuClick(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      if (MainMenu.active()) cir.setReturnValue(MainMenu.clickScreen((Screen)(Object)this, click.x(), click.y()));
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      // Tab, arrows, Enter and Space would move through and press the hidden buttons
      if (MainMenu.active()) {
         int k = input.key();
         if (k == 258 || k == 257 || k == 335 || k == 32 || k >= 262 && k <= 265) return false;
      }
      return super.keyPressed(input);
   }
}
