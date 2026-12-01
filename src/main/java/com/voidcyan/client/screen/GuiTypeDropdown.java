package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** "GUI Type" picker shared by the click GUI and the dropdown GUI: a button that opens a list of types. */
public final class GuiTypeDropdown {
   public static final String[] TYPES = {"Square", "Cool", "Orbit", "3D", "Cards", "Standard Client"};
   private static final int ROW_H = 16;
   private static boolean open = false;
   // Where the button was last drawn; the list opens right under it.
   private static int bx = -1;
   private static int by;
   private static int bw;

   private GuiTypeDropdown() {
   }

   public static String label() {
      return "GUI Type: " + TYPES[VoidCyanClient.guiType] + (open ? "  ▲" : "  ▼");
   }

   /** Call wherever the GUI Type button is drawn. */
   public static void setButton(int x, int y, int w, int h) {
      bx = x;
      by = y + h;
      bw = w;
   }

   public static void toggle() {
      open = !open;
   }

   public static void close() {
      open = false;
   }

   /** Draws the open list; call after the rest of the content so it sits on top. */
   public static void renderList(DrawContext ctx, TextRenderer tr, int mx, int my, int accent) {
      if (!open || bx < 0) return;
      int h = TYPES.length * ROW_H;
      ctx.fill(bx - 1, by - 1, bx + bw + 1, by + h + 1, 0xFF000000 | accent & 0xFFFFFF);
      for (int i = 0; i < TYPES.length; i++) {
         int ry = by + i * ROW_H;
         boolean hov = mx >= bx && mx <= bx + bw && my >= ry && my < ry + ROW_H;
         boolean cur = i == VoidCyanClient.guiType;
         ctx.fill(bx, ry, bx + bw, ry + ROW_H, hov ? 0xFF2A2F3A : 0xFF14171E);
         if (cur) ctx.fill(bx, ry, bx + 2, ry + ROW_H, 0xFF000000 | accent & 0xFFFFFF);
         ctx.drawTextWithShadow(tr, Text.literal(TYPES[i]), bx + 8, ry + 4, cur ? 0xFF000000 | accent & 0xFFFFFF : 0xFFFFFFFF);
      }
   }

   /** Handles a click while the list is open. Returns true if the click was used (always, while open). */
   public static boolean handleClick(double mx, double my) {
      if (!open) return false;
      open = false;
      if (bx >= 0 && mx >= bx && mx <= bx + bw && my >= by && my < by + TYPES.length * ROW_H) {
         int pick = (int)((my - by) / ROW_H);
         if (pick != VoidCyanClient.guiType) {
            VoidCyanClient.guiType = pick;
            VoidCyanClient.saveConfig();
            VoidCyanClient.openMainGui(MinecraftClient.getInstance(), null);
         }
      }
      return true;
   }
}
