package com.voidcyan.client.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;
import org.joml.Vector2f;

/**
 * A live, interactive copy of the main menu drawn into a box of any screen (settings rows, the tour, the client GUI).
 * The box is mapped to real screen pixels, so the copy is exactly what the title screen draws, only smaller.
 */
public final class MenuPreview {
   public final MainMenu.State state = new MainMenu.State();
   /** Draw with this layout instead of the chosen one (the layout cards), or -1. */
   public int layout = -1;
   private int x0, y0, x1, y1;
   private long drawnAt;

   public MenuPreview() {
      this.state.settle();
   }

   /**
    * Draws the menu filling x, y, w, h of the current GUI matrix space. hover lets the mouse light up buttons.
    * Returns false when the box is too small to draw.
    */
   public boolean draw(DrawContext ctx, int x, int y, int w, int h, boolean hover) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      float ppu = (float)win.getScaleFactor();
      var m = ctx.getMatrices();
      Vector2f a = m.transformPosition(x, y, new Vector2f());
      Vector2f b = m.transformPosition(x + w, y + h, new Vector2f());
      int px0 = Math.round(a.x * ppu), py0 = Math.round(a.y * ppu), px1 = Math.round(b.x * ppu), py1 = Math.round(b.y * ppu);
      if (px1 - px0 < 16 || py1 - py0 < 9) return false;
      this.x0 = px0;
      this.y0 = py0;
      this.x1 = px1;
      this.y1 = py1;
      this.drawnAt = Util.getMeasuringTimeMs();
      float mx = -1.0F, my = -1.0F;
      if (hover && this.contains()) {
         mx = mouseX() - px0;
         my = mouseY() - py0;
      }

      int keep = MainMenuConfig.layout;
      if (this.layout >= 0) MainMenuConfig.layout = this.layout;
      ctx.enableScissor(x, y, x + w, y + h);
      m.pushMatrix();
      m.identity();
      m.scale(1.0F / ppu, 1.0F / ppu);
      m.translate(px0, py0);
      try {
         MainMenu.render(ctx, this.state, px1 - px0, py1 - py0, mx, my, false);
      } finally {
         m.popMatrix();
         ctx.disableScissor();
         MainMenuConfig.layout = keep;
      }
      return true;
   }

   /** True while the mouse is over the box drawn last frame. */
   public boolean contains() {
      if (Util.getMeasuringTimeMs() - this.drawnAt > 250L) return false;
      float px = mouseX(), py = mouseY();
      return px >= this.x0 && px < this.x1 && py >= this.y0 && py < this.y1;
   }

   /** The menu button under the mouse, or null. */
   public MainMenu.Action hovered() {
      return this.contains() ? MainMenu.hitAt(this.state, mouseX() - this.x0, mouseY() - this.y0) : null;
   }

   /**
    * A click: 0 when it missed the box, 1 when the preview used it (the news button opens and closes its list),
    * 2 when it hit the box and the caller can do something with it (open the full screen preview).
    */
   public int click() {
      if (!this.contains()) return 0;
      MainMenu.Action a = this.hovered();
      if (a == MainMenu.Action.NEWS) {
         this.state.newsOpen = !this.state.newsOpen;
         return 1;
      }
      if (this.state.newsOpen) {
         this.state.newsOpen = false;
         return 1;
      }
      return 2;
   }

   /** Plays the intro again in this preview. */
   public void replay() {
      this.state.replay();
   }

   static float mouseX() {
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      return (float)(mc.mouse.getX() * win.getFramebufferWidth() / Math.max(1, win.getWidth()));
   }

   static float mouseY() {
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      return (float)(mc.mouse.getY() * win.getFramebufferHeight() / Math.max(1, win.getHeight()));
   }

   /** Opens the menu over the whole window as a preview; Esc goes back to parent. */
   public static void openFull(Screen parent) {
      MinecraftClient.getInstance().setScreen(new MenuPreviewScreen(parent));
   }
}
