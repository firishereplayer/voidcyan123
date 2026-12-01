package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.CrosshairEditorScreen;
import net.minecraft.client.gui.DrawContext;

/** Custom Crosshair's own drawing (Cross, Dot, Circle, Custom), centered on cx, cy; shared by the HUD and the settings preview. */
public final class CrosshairStyle {
   private CrosshairStyle() {
   }

   public static int color() {
      return VoidCyanClient.crosshairAlpha << 24 | VoidCyanClient.crosshairRed << 16 | VoidCyanClient.crosshairGreen << 8 | VoidCyanClient.crosshairBlue;
   }

   /** The chosen style. */
   public static void draw(DrawContext context, int cx, int cy) {
      int color = color();
      int size = VoidCyanClient.crosshairSize;
      int thick = Math.max(1, VoidCyanClient.crosshairThickness);
      switch (VoidCyanClient.crosshairStyle) {
         case 0:
            context.fill(cx - size, cy - thick / 2, cx + size + 1, cy + thick / 2 + 1, color);
            context.fill(cx - thick / 2, cy - size, cx + thick / 2 + 1, cy + size + 1, color);
            if (VoidCyanClient.crosshairDot) {
               context.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
            }
            break;
         case 1:
            context.fill(cx - thick, cy - thick, cx + thick + 1, cy + thick + 1, color);
            break;
         case 2:
            for (int angle = 0; angle < 360; angle += 5) {
               double rad = Math.toRadians(angle);
               int px = cx + (int)(Math.cos(rad) * size);
               int py = cy + (int)(Math.sin(rad) * size);
               context.fill(px - thick, py - thick, px + thick + 1, py + thick + 1, color);
            }

            if (VoidCyanClient.crosshairDot) {
               context.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
            }
            break;
         case 3:
            // Custom: the hand-drawn 15x15 crosshair, each pixel Thickness pixels big
            int half = CrosshairPixels.SIZE * thick / 2;
            CrosshairEditorScreen.drawPixels(context, cx - half, cy - half, thick, CrosshairPixels.pixels(), color);
      }
   }

   /** A target group's own crosshair (aiming at a player, crystal, mob...). */
   public static void drawTarget(DrawContext context, int cx, int cy, CrosshairTargets.Group target) {
      int thick = Math.max(1, VoidCyanClient.crosshairThickness);
      int half = CrosshairPixels.SIZE * thick / 2;
      CrosshairEditorScreen.drawPixels(context, cx - half, cy - half, thick, CrosshairPixels.parse(target.pixels),
         VoidCyanClient.crosshairAlpha << 24 | target.color & 0xFFFFFF);
   }
}
