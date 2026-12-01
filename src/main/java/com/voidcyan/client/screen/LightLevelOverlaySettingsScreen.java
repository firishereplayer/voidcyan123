package com.voidcyan.client.screen;

import com.voidcyan.client.module.LightLevelOverlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class LightLevelOverlaySettingsScreen extends BaseSettingsScreen {
   public LightLevelOverlaySettingsScreen(Screen parent) {
      super(parent, "Light Level Overlay Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return 46;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            var tr = MinecraftClient.getInstance().textRenderer;
            int a = Math.max(26, LightLevelOverlay.opacity * 255 / 100) << 24;
            int tile = 26, gap = 64;
            int total = tile * 2 + gap + tr.getWidth("Night only");
            int sx = x + (w - total) / 2, sy = y + 10;
            tile(ctx, sx, sy, tile, a | LightLevelOverlay.dangerColor & 0xFFFFFF);
            ctx.drawTextWithShadow(tr, "Any time", sx + tile + 6, sy + 9, 0xFFCCCCCC);
            if (LightLevelOverlay.showNight) {
               int nx = sx + tile + gap;
               tile(ctx, nx, sy, tile, a | LightLevelOverlay.nightColor & 0xFFFFFF);
               ctx.drawTextWithShadow(tr, "Night only", nx + tile + 6, sy + 9, 0xFFCCCCCC);
            }
         }

         /** A grass-ish block top with the mark in the chosen style. */
         private void tile(DrawContext ctx, int x, int y, int s, int col) {
            ctx.fill(x, y, x + s, y + s, 0xFF3B5E2B);
            ctx.fill(x, y, x + s, y + 1, 0xFF4E7A38);
            switch (LightLevelOverlay.style) {
               case 1 -> ctx.fill(x + 3, y + 3, x + s - 3, y + s - 3, col);
               case 2 -> {
                  ctx.fill(x + 2, y + 2, x + s - 2, y + 4, col);
                  ctx.fill(x + 2, y + s - 4, x + s - 2, y + s - 2, col);
                  ctx.fill(x + 2, y + 4, x + 4, y + s - 4, col);
                  ctx.fill(x + s - 4, y + 4, x + s - 2, y + s - 4, col);
               }
               default -> {
                  for (int i = 4; i < s - 4; i++) {
                     ctx.fill(x + i, y + i - 1, x + i + 1, y + i + 2, col);
                     ctx.fill(x + s - 1 - i, y + i - 1, x + s - i, y + i + 2, col);
                  }
               }
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addIntSliderFormatted("Radius", 4, 32, () -> LightLevelOverlay.radius, v -> LightLevelOverlay.radius = v, v -> v + " blocks");
      this.desc("Marks spots up to this far away and 8 blocks up or down.");
      this.addEnum("Style", LightLevelOverlay.STYLES, () -> LightLevelOverlay.style, v -> LightLevelOverlay.style = v);
      this.addBoolean("Show Night Spots", () -> LightLevelOverlay.showNight, v -> LightLevelOverlay.showNight = v);
      this.desc("Spots that are only dark enough for mobs at night.");
      this.addColorPicker("Any Time Color", () -> LightLevelOverlay.dangerColor, v -> LightLevelOverlay.dangerColor = v & 0xFFFFFF);
      this.addColorPicker("Night Color", () -> LightLevelOverlay.nightColor, v -> LightLevelOverlay.nightColor = v & 0xFFFFFF);
      this.shownIf(() -> LightLevelOverlay.showNight);
      this.addTransparency("Mark Transparency", 10, 100, () -> LightLevelOverlay.opacity, v -> LightLevelOverlay.opacity = v);
   }
}
