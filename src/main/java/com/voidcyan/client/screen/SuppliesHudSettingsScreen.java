package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudCards;
import com.voidcyan.client.module.SuppliesHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class SuppliesHudSettingsScreen extends BaseSettingsScreen {
   public SuppliesHudSettingsScreen(Screen parent) {
      super(parent, "Supplies HUD Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return SuppliesHud.lastH + 16;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            if (MinecraftClient.getInstance().player == null) {
               ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, "Join a world to see the preview", x + w / 2, y + 8, 0xFF8A8F98);
               return;
            }
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + (w - SuppliesHud.lastW) / 2.0F, y + 8.0F);
            SuppliesHud.render(ctx, true);
            ctx.getMatrices().popMatrix();
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addSection("Items");
      this.addBoolean("Ender Pearls", () -> SuppliesHud.pearls, v -> SuppliesHud.pearls = v);
      this.addBoolean("Golden Apples", () -> SuppliesHud.gapples, v -> SuppliesHud.gapples = v);
      this.desc("Counts normal and enchanted golden apples together.");
      this.addBoolean("XP Bottles", () -> SuppliesHud.xp, v -> SuppliesHud.xp = v);
      this.addBoolean("End Crystals", () -> SuppliesHud.crystals, v -> SuppliesHud.crystals = v);
      this.addBoolean("Totems", () -> SuppliesHud.totems, v -> SuppliesHud.totems = v);
      this.addBoolean("Arrows", () -> SuppliesHud.arrows, v -> SuppliesHud.arrows = v);
      this.desc("Normal, spectral and tipped arrows.");

      this.addSection("Look");
      this.addBoolean("Vertical", () -> SuppliesHud.vertical, v -> SuppliesHud.vertical = v);
      this.desc("Stacks the items in a column instead of a row.");
      this.addBoolean("Hide When Empty", () -> SuppliesHud.hideEmpty, v -> SuppliesHud.hideEmpty = v);
      this.addBoolean("Low Warning", () -> SuppliesHud.lowWarn, v -> SuppliesHud.lowWarn = v);
      this.desc("The count turns yellow when you are running low and red when you are out.");
      this.addEnum("Theme", HudCards.THEMES, () -> SuppliesHud.theme, v -> SuppliesHud.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> SuppliesHud.opacity, v -> SuppliesHud.opacity = v);
      this.addButton("Position", "Reset", () -> {
         SuppliesHud.x = 10;
         SuppliesHud.y = 260;
         SuppliesHud.scale = 1.0F;
      });
      this.desc("Drag it in Edit HUD.");
   }
}
