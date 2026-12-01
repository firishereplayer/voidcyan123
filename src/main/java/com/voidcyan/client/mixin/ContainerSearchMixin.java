package com.voidcyan.client.mixin;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ContainerSearch;
import com.voidcyan.client.screen.GuiStyle;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Container Search: a search bar above every container; slots that don't match the search are darkened. */
@Mixin(HandledScreen.class)
public abstract class ContainerSearchMixin extends Screen {
   @Shadow protected int x;
   @Shadow protected int y;
   @Shadow protected int backgroundWidth;
   @Shadow @Final protected ScreenHandler handler;

   protected ContainerSearchMixin(Text title) {
      super(title);
   }

   @Unique
   private boolean voidcyan$searchOn() {
      return VoidCyanClient.isContainerSearchEnabled && !((Object)this instanceof CreativeInventoryScreen);
   }

   @Unique
   private boolean voidcyan$inBox(double mx, double my) {
      return mx >= this.x && mx <= this.x + this.backgroundWidth && my >= this.y - 16 && my <= this.y - 2;
   }

   @Inject(method = "init", at = @At("TAIL"))
   private void voidcyan$resetSearch(CallbackInfo ci) {
      ContainerSearch.onOpen();
   }

   @Inject(method = "render", at = @At("TAIL"))
   private void voidcyan$drawSearch(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (!this.voidcyan$searchOn()) return;
      context.createNewRootLayer();
      if (ContainerSearch.active()) {
         int shade = Math.max(0, Math.min(100, VoidCyanClient.containerSearchDarkness)) * 255 / 100 << 24;
         for (Slot slot : this.handler.slots) {
            if (!slot.isEnabled()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !ContainerSearch.matches(stack)) {
               context.fill(this.x + slot.x, this.y + slot.y, this.x + slot.x + 16, this.y + slot.y + 16, shade);
            }
         }
      }

      int bx = this.x, by = this.y - 16, bw = this.backgroundWidth, bh = 14;
      boolean hover = this.voidcyan$inBox(mouseX, mouseY);
      int accent = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      GuiStyle.roundedRect(context, bx, by, bw, bh, 3, ContainerSearch.focused ? 0xE0101016 : hover ? 0xD0181820 : 0xB0101016);
      GuiStyle.roundedOutline(context, bx, by, bw, bh, 3, ContainerSearch.focused ? 0xFF000000 | accent : 0x60FFFFFF);
      String q = ContainerSearch.query;
      boolean caret = ContainerSearch.focused && System.currentTimeMillis() / 500 % 2 == 0;
      if (q.isEmpty() && !ContainerSearch.focused) {
         context.drawTextWithShadow(this.textRenderer, Text.literal("Search name, lore, enchants..."), bx + 5, by + 3, 0xFF7A8090);
      } else {
         String shown = q + (caret ? "_" : "");
         while (this.textRenderer.getWidth(shown) > bw - 10 && shown.length() > 1) shown = shown.substring(1);
         context.drawTextWithShadow(this.textRenderer, Text.literal(shown), bx + 5, by + 3, 0xFFF0F3F8);
      }
   }

   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void voidcyan$clickSearch(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      if (!this.voidcyan$searchOn()) return;
      if (this.voidcyan$inBox(click.x(), click.y())) {
         if (click.button() == 1) ContainerSearch.query = "";
         ContainerSearch.focused = true;
         cir.setReturnValue(true);
      } else {
         ContainerSearch.focused = false;
      }
   }

   @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
   private void voidcyan$typeSearch(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
      if (!this.voidcyan$searchOn() || !ContainerSearch.focused) return;
      int key = input.key();
      if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
         ContainerSearch.focused = false;
      } else if (key == GLFW.GLFW_KEY_BACKSPACE && !ContainerSearch.query.isEmpty()) {
         ContainerSearch.query = ContainerSearch.query.substring(0, ContainerSearch.query.length() - 1);
      } else if (key == GLFW.GLFW_KEY_V && input.hasCtrlOrCmd() && this.client != null) {
         String paste = this.client.keyboard.getClipboard().replace("\n", " ");
         ContainerSearch.query = (ContainerSearch.query + paste).substring(0, Math.min(40, ContainerSearch.query.length() + paste.length()));
      }
      // Every key is consumed while typing so E / number keys don't close the screen or move items
      cir.setReturnValue(true);
   }

   @Override
   public boolean charTyped(CharInput input) {
      if (this.voidcyan$searchOn() && ContainerSearch.focused) {
         if (input.isValidChar() && ContainerSearch.query.length() < 40) ContainerSearch.query += input.asString();
         return true;
      }
      return super.charTyped(input);
   }
}
