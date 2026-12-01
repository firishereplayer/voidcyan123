package com.voidcyan.client.screen;

import com.voidcyan.client.module.ElytraHud;
import com.voidcyan.client.module.HudCards;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class ElytraHudSettingsScreen extends BaseSettingsScreen {
   public ElytraHudSettingsScreen(Screen parent) {
      super(parent, "Elytra HUD Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return ElytraHud.lastH + 16;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            if (MinecraftClient.getInstance().player == null) {
               ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, "Join a world to see the preview", x + w / 2, y + 8, 0xFF8A8F98);
               return;
            }
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + (w - ElytraHud.lastW) / 2.0F, y + 8.0F);
            ElytraHud.render(ctx, true);
            ctx.getMatrices().popMatrix();
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addBoolean("Only While Flying", () -> ElytraHud.onlyFlying, v -> ElytraHud.onlyFlying = v);
      this.desc("Hides the HUD while you are not gliding.");
      this.addSection("Show");
      this.addBoolean("Speed", () -> ElytraHud.speed, v -> ElytraHud.speed = v);
      this.addEnum("Speed Unit", ElytraHud.UNITS, () -> ElytraHud.speedUnit, v -> ElytraHud.speedUnit = v);
      this.shownIf(() -> ElytraHud.speed);
      this.addBoolean("Height", () -> ElytraHud.height, v -> ElytraHud.height = v);
      this.addBoolean("Elytra Durability", () -> ElytraHud.durability, v -> ElytraHud.durability = v);
      this.addBoolean("Rockets Left", () -> ElytraHud.rockets, v -> ElytraHud.rockets = v);

      this.addSection("Look");
      this.addEnum("Theme", HudCards.THEMES, () -> ElytraHud.theme, v -> ElytraHud.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> ElytraHud.opacity, v -> ElytraHud.opacity = v);
      this.addButton("Position", "Reset", () -> {
         ElytraHud.x = 10;
         ElytraHud.y = 300;
         ElytraHud.scale = 1.0F;
      });
      this.desc("Drag it in Edit HUD.");
   }
}
