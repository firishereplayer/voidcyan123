package com.voidcyan.client.screen;

import com.voidcyan.client.module.BlockIndicatorManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Block Info HUD: the panel with the name (and icon) of the block you look at. A live preview is on top. */
public class BlockIndicatorSettingsScreen extends BaseSettingsScreen {
   private static final String[] ICON_MODES = {"Off", "Looked-at Block", "Custom Item"};
   private static final String[] ICON_PRESETS = {
      "minecraft:grass_block", "minecraft:diamond", "minecraft:compass", "minecraft:diamond_pickaxe", "minecraft:ender_pearl", "minecraft:tnt"
   };

   public BlockIndicatorSettingsScreen(Screen parent) {
      super(parent, "Block Info HUD Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return BlockIndicatorManager.getHeight() + 14;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int pw = BlockIndicatorManager.getPreviewWidth(MinecraftClient.getInstance());
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + (w - pw) / 2.0F, y + 7.0F);
            BlockIndicatorManager.renderPreview(ctx);
            ctx.getMatrices().popMatrix();
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addSection("Panel");
      this.addIntSliderFormatted("Panel Width", 80, 320, () -> BlockIndicatorManager.maxWidth, v -> BlockIndicatorManager.maxWidth = v, v -> v + "px");
      this.desc("Longer names are trimmed to fit.");
      this.addTransparency("Fill Transparency", 0, 255, () -> BlockIndicatorManager.fillColor >>> 24,
         v -> BlockIndicatorManager.fillColor = (v & 255) << 24 | BlockIndicatorManager.fillColor & 0xFFFFFF);
      this.addColorPicker("Fill Color", () -> BlockIndicatorManager.fillColor & 0xFFFFFF,
         v -> BlockIndicatorManager.fillColor = BlockIndicatorManager.fillColor & 0xFF000000 | v & 0xFFFFFF);
      this.addBoolean("Blur Fill", () -> BlockIndicatorManager.blurFill, v -> BlockIndicatorManager.blurFill = v);
      this.desc("Frosted glass behind the panel.");
      this.addColorPicker("Border Color", () -> BlockIndicatorManager.borderColor & 0xFFFFFF,
         v -> BlockIndicatorManager.borderColor = 0xFF000000 | v & 0xFFFFFF);

      this.addSection("Icon");
      this.addEnum("Icon", ICON_MODES, () -> BlockIndicatorManager.iconMode.ordinal(), v -> BlockIndicatorManager.iconMode = BlockIndicatorManager.IconMode.values()[v]);
      this.addInputField("Custom Icon Item", () -> BlockIndicatorManager.customIconItem,
         v -> BlockIndicatorManager.customIconItem = v.trim().isEmpty() ? "minecraft:grass_block" : v.trim());
      this.shownIf(() -> BlockIndicatorManager.iconMode == BlockIndicatorManager.IconMode.CUSTOM);
      this.addDropdown("Quick Pick", () -> ICON_PRESETS, () -> BlockIndicatorManager.customIconItem, v -> BlockIndicatorManager.customIconItem = v);
      this.shownIf(() -> BlockIndicatorManager.iconMode == BlockIndicatorManager.IconMode.CUSTOM);
      this.desc("Drag the panel in Edit HUD.");
   }
}
