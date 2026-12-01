package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.Emotes;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The emote wheel. Hold the emote key, point at an emote and let go to play it; or tap the key and click one
 * (or press its number). Which emotes are on the wheel is set in the wardrobe's Emotes tab.
 */
public class EmoteScreen extends Screen {
   private final EmoteWheel wheel = new EmoteWheel();
   /** True while the key that opened the wheel is still down: letting go over a slot plays it. */
   private boolean held = true;
   private int hovered = -1;
   private long last = System.nanoTime();

   public EmoteScreen() {
      super(Text.literal("Emotes"));
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fill(0, 0, this.width, this.height, 0x70060610);
   }

   private int radius() {
      return Math.max(60, Math.min(150, Math.min(this.width, this.height - 40) * 44 / 100));
   }

   @Override
   public void render(DrawContext c, int mx, int my, float delta) {
      super.render(c, mx, my, delta);
      long now = System.nanoTime();
      float dt = Math.min(0.1F, (now - this.last) / 1.0E9F);
      this.last = now;
      int cx = this.width / 2, cy = this.height / 2 - 6, r = this.radius();
      this.hovered = this.wheel.draw(c, this.textRenderer, cx, cy, r, mx, my, 255, VoidCyanClient.getPrimaryColor(), -1, 1.0F, dt);
      String hint = (this.held ? "Let go of " + Emotes.keyName() + " over an emote" : "Click an emote or press its number") + "  -  moving ends it";
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy + r + 14);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.textCentered(c, this.textRenderer, hint, 0, 0, 0xFFB4B9C6);
      c.getMatrices().popMatrix();
      // Letting go of the key: plays what you point at, or leaves the wheel open for a click
      if (this.held && this.client != null
         && (Emotes.key <= 0 || GLFW.glfwGetKey(this.client.getWindow().getHandle(), Emotes.key) != GLFW.GLFW_PRESS)) {
         this.held = false;
         if (this.hovered >= 0 && Emotes.wheel[this.hovered] >= 0) this.playSlot(this.hovered);
      }
   }

   private void playSlot(int slot) {
      int emote = Emotes.wheel[slot];
      if (emote < 0 || this.client == null) return;
      this.client.setScreen(null);
      String err = Emotes.play(emote);
      if (err != null && this.client.inGameHud != null) this.client.inGameHud.setOverlayMessage(Text.literal(err), false);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0) {
         int slot = EmoteWheel.slotAt(click.x(), click.y(), this.width / 2, this.height / 2 - 6, this.radius());
         if (slot >= 0 && Emotes.wheel[slot] >= 0) {
            this.playSlot(slot);
            return true;
         }
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int n = input.key() - GLFW.GLFW_KEY_1;
      if (n >= 0 && n < Emotes.SLOTS && Emotes.wheel[n] >= 0) {
         this.playSlot(n);
         return true;
      }
      return super.keyPressed(input);
   }
}
