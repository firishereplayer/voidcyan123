package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

/** Big Items: which items are drawn bigger (picked in the item grid) and how much bigger. */
public class BigItemsSettingsScreen extends BaseSettingsScreen {
   public BigItemsSettingsScreen(Screen parent) {
      super(parent, "Big Items Settings");
   }

   private static int count() {
      String raw = VoidCyanClient.bigItemsItemIds;
      if (raw == null || raw.isBlank()) return 0;
      int n = 0;
      for (String s : raw.split(",")) if (!s.isBlank()) n++;
      return n;
   }

   @Override
   protected void buildSettings() {
      this.addSlider("Size", 1.0F, 20.0F, () -> VoidCyanClient.bigItemsScale, v -> VoidCyanClient.bigItemsScale = v);
      this.addButton("Items", "Pick Items", () -> this.client.setScreen(new BigItemsPickerScreen(this)));
      this.desc("Opens the item grid: click items to make them big, type to search.");
      this.addButton("Picked Items", "Clear All", () -> {
         VoidCyanClient.bigItemsItemIds = "";
         VoidCyanClient.saveConfig();
      });
      this.desc("Removes every item from the list.");
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return 22;
         }

         @Override
         public void render(net.minecraft.client.gui.DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int n = count();
            GuiStyle.text(ctx, BigItemsSettingsScreen.this.textRenderer, n == 0 ? "No items picked yet" : n + (n == 1 ? " item is big" : " items are big"), x, y + 7, 0xFF8A93A6);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });
   }
}
