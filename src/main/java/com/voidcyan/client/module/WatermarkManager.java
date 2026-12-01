package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public class WatermarkManager {

   private static final Identifier LOGO = Identifier.of("voidcyan_client", "icon.png");
   private static final String NAME = "VoidCyan Client";
   private static final int LOGO_SIZE = 16;
   private static final int PAD = 4;

   public static int getWidth(MinecraftClient client) {
      return client != null && client.textRenderer != null ? LOGO_SIZE + 4 + client.textRenderer.getWidth(NAME) + PAD * 2 : 100;
   }

   public static int getHeight() {
      return LOGO_SIZE + PAD * 2;
   }

   /** The logo and name at 0, 0 (the custom, dragged spot; the caller sets up the position and scale). */
   public static void render(DrawContext context) {
      draw(context, 0, 0);
   }

   // corner: 1 = top left, 2 = top right, 3 = bottom left, 4 = bottom right
   public static void renderCorner(DrawContext context, int corner) {
      MinecraftClient client = MinecraftClient.getInstance();
      int x = corner == 2 || corner == 4 ? context.getScaledWindowWidth() - getWidth(client) - 2 : 2;
      int y = corner == 3 || corner == 4 ? context.getScaledWindowHeight() - getHeight() - 2 : 2;
      draw(context, x, y);
   }

   private static void draw(DrawContext context, int x, int y) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.textRenderer == null) return;
      int color;
      if (VoidCyanClient.watermarkUseThemeColor) {
         color = VoidCyanClient.watermarkAnimatedColor ? getAnimatedThemeColor(System.currentTimeMillis(), 0) : 0xFF000000 | VoidCyanClient.getPrimaryColor();
      } else {
         color = 0xFF000000 | VoidCyanClient.watermarkCustomColor;
      }

      context.fill(x, y, x + getWidth(client), y + getHeight(), 1610612736);
      context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x + PAD, y + PAD, 0.0F, 0.0F, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE);
      context.drawTextWithShadow(client.textRenderer, NAME, x + PAD + LOGO_SIZE + 4, y + PAD + (LOGO_SIZE - 8) / 2, color);
   }

   public static int getThemeColor(long time, int offset) {
      float speed = 2000.0F;
      float cycle = (float)((time + offset) % (long)speed) / speed;
      float wave = Math.abs(cycle * 2.0F - 1.0F);
      int primary = VoidCyanClient.getPrimaryColor() & 16777215;
      int baseR = primary >> 16 & 0xFF;
      int baseG = primary >> 8 & 0xFF;
      int baseB = primary & 0xFF;
      int r = (int)Math.min(255.0F, baseR + (255 - baseR) * wave);
      int g = (int)Math.min(255.0F, baseG + (255 - baseG) * wave);
      int b = (int)Math.min(255.0F, baseB + (255 - baseB) * wave);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   public static int getAnimatedThemeColor(long time, int offset) {
      return getThemeColor(time, offset);
   }
}
