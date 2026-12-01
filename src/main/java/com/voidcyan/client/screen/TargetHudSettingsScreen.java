package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.TargetHudRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Target HUD: the card, the version above the enemy's head, their armor and the Enemy Info item counts. */
public class TargetHudSettingsScreen extends BaseSettingsScreen {
   public TargetHudSettingsScreen(Screen parent) {
      super(parent, "Target HUD Settings");
   }

   @Override
   protected void buildSettings() {
      // Live preview with you as the target: follows every setting below (armor row, durability, above-head card and its scale)
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return TargetHudRenderer.previewHeight() + 14;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x, y + 7.0F);
            TargetHudRenderer.renderPreview(ctx, w);
            ctx.getMatrices().popMatrix();
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addSection("Card");
      this.addBoolean("Stay After Looking Away", () -> VoidCyanClient.targetHudStickyEnabled, val -> VoidCyanClient.targetHudStickyEnabled = val);
      this.addIntSliderFormatted("Stay Duration", 1, 15, () -> VoidCyanClient.targetHudStickyDuration, val -> VoidCyanClient.targetHudStickyDuration = val,
         v -> v == 1 ? "1 second" : v + " seconds");
      this.shownIf(() -> VoidCyanClient.targetHudStickyEnabled);
      this.desc("The card's health bar leaves a light trail when they take damage, and its outline flashes red on hits.");

      this.addSection("Above Head");
      this.addBoolean("Render Above Enemy Head", () -> VoidCyanClient.targetHudAboveHead, val -> VoidCyanClient.targetHudAboveHead = val);
      this.addSlider("Above Head Scale", 0.2F, 2.0F, () -> VoidCyanClient.targetHudAboveHeadScale, val -> VoidCyanClient.targetHudAboveHeadScale = val);
      this.shownIf(() -> VoidCyanClient.targetHudAboveHead);

      this.addSection("Enemy Armor");
      this.addBoolean("Show Armor", () -> VoidCyanClient.targetHudShowArmor, val -> VoidCyanClient.targetHudShowArmor = val);
      this.desc("Their armor and both hands under the health bar.");
      this.addBoolean("Show Armor Durability", () -> VoidCyanClient.targetHudShowArmorDurability, val -> VoidCyanClient.targetHudShowArmorDurability = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowArmor);
      this.addBoolean("Mmo Armor Display", () -> VoidCyanClient.targetHudMmoArmorDisplay, val -> VoidCyanClient.targetHudMmoArmorDisplay = val);

      this.addSection("Enemy Info");
      this.addBoolean("Show Enemy Info", () -> VoidCyanClient.targetHudShowEnemyCrucials, val -> VoidCyanClient.targetHudShowEnemyCrucials = val);
      this.desc("A second card counting what they carry.");
      this.addBoolean("Totems", () -> VoidCyanClient.targetHudShowEnemyTotems, val -> VoidCyanClient.targetHudShowEnemyTotems = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Totem Pops", () -> VoidCyanClient.targetHudShowEnemyPops, val -> VoidCyanClient.targetHudShowEnemyPops = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Gapples", () -> VoidCyanClient.targetHudShowEnemyGapples, val -> VoidCyanClient.targetHudShowEnemyGapples = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Pearls", () -> VoidCyanClient.targetHudShowEnemyPearls, val -> VoidCyanClient.targetHudShowEnemyPearls = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Wind Charges", () -> VoidCyanClient.targetHudShowEnemyWindCharges, val -> VoidCyanClient.targetHudShowEnemyWindCharges = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Wind Charges Used", () -> VoidCyanClient.targetHudShowEnemyWindChargesUsed, val -> VoidCyanClient.targetHudShowEnemyWindChargesUsed = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Cobwebs", () -> VoidCyanClient.targetHudShowEnemyCobwebs, val -> VoidCyanClient.targetHudShowEnemyCobwebs = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
      this.addBoolean("Health Pots", () -> VoidCyanClient.targetHudShowEnemyHealthPots, val -> VoidCyanClient.targetHudShowEnemyHealthPots = val);
      this.shownIf(() -> VoidCyanClient.targetHudShowEnemyCrucials);
   }
}
