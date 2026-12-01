package com.voidcyan.client.menu;

import com.voidcyan.client.screen.GuiStyle;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** The main menu over the whole window, exactly as the title screen shows it, without the buttons doing anything. */
public final class MenuPreviewScreen extends Screen {
   private static final String HINT = "Preview  -  R replays the intro  -  Esc or right click to go back";
   private final Screen parent;
   private final MainMenu.State st = new MainMenu.State();
   private long hintAt = Util.getMeasuringTimeMs();

   public MenuPreviewScreen(Screen parent) {
      super(Text.literal("Main Menu Preview"));
      this.parent = parent;
      this.st.realBackground = true;
   }

   @Override
   public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      var win = this.client.getWindow();
      int W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
      float ppu = (float)win.getScaleFactor();
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.scale(1.0F / ppu, 1.0F / ppu);
      MainMenu.render(ctx, this.st, W, H, MenuPreview.mouseX(), MenuPreview.mouseY(), false);
      m.popMatrix();

      // A small chip at the top that says how to leave; it fades after a few seconds and comes back on clicks
      float age = (Util.getMeasuringTimeMs() - this.hintAt) / 1000.0F;
      float a = age < 2.6F ? Math.min(1.0F, age * 5.0F) : Math.max(0.0F, 1.0F - (age - 2.6F) / 0.5F);
      if (a > 0.02F) {
         ctx.createNewRootLayer();
         int tw = this.textRenderer.getWidth(HINT);
         int w = tw + 20, h = 18, x = (this.width - w) / 2, y = 8;
         GuiStyle.roundedRect(ctx, x, y, w, h, 9, MenuDraw.rgba(0x0A0C12, 0.82F * a));
         GuiStyle.roundedOutline(ctx, x, y, w, h, 9, MenuDraw.rgba(MainMenuConfig.accent() & 0xFFFFFF, 0.6F * a));
         GuiStyle.text(ctx, this.textRenderer, HINT, x + 10, y + 5, MenuDraw.rgba(0xFFFFFF, a));
      }
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 1) {
         this.close();
         return true;
      }
      float ppu = (float)this.client.getWindow().getScaleFactor();
      float px = (float)(click.x() * ppu), py = (float)(click.y() * ppu);
      MainMenu.Action a = MainMenu.hitAt(this.st, px, py);
      if (a == MainMenu.Action.NEWS) {
         this.st.newsOpen = !this.st.newsOpen;
      } else if (this.st.newsOpen) {
         this.st.newsOpen = false;
      } else {
         this.hintAt = Util.getMeasuringTimeMs() - 200L;
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (input.key() == 82) {
         // R plays the intro again
         this.st.replay();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }
}
