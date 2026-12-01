package com.voidcyan.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.util.Window;

/**
 * For screens laid out for a minimum size in GUI pixels (chess): when the game's GUI scale leaves less room than that,
 * the screen draws at the largest whole GUI scale that does fit, so nothing overlaps and text stays crisp. At GUI
 * scale 4 on a 1080p window, for example, chess draws as if at scale 3.
 */
public final class FitScale {
   private FitScale() {
   }

   /** Factor to draw with (1 = the real GUI scale); the screen then lays out in width / k by height / k. */
   public static float of(int minW, int minH) {
      Window win = MinecraftClient.getInstance().getWindow();
      int gs = Math.max(1, win.getScaleFactor());
      int e = gs;
      while (e > 1 && (win.getFramebufferWidth() / e < minW || win.getFramebufferHeight() / e < minH)) e--;
      return e / (float)gs;
   }

   /** A click moved into the screen's own (scaled) space. */
   public static Click click(Click c, float k) {
      return k == 1.0F ? c : new Click(c.x() / k, c.y() / k, c.buttonInfo());
   }
}
