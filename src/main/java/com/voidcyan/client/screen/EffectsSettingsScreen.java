package com.voidcyan.client.screen;

import com.voidcyan.client.CritEffectsManager;
import net.minecraft.client.gui.screen.Screen;

/** Effects: the particle effects that play on your hits (chosen in the effects gallery, files in the effects folder). */
public class EffectsSettingsScreen extends BaseSettingsScreen {
   public EffectsSettingsScreen(Screen parent) {
      super(parent, "Effects Settings");
   }

   @Override
   protected void buildSettings() {
      this.addButton("Effects", "Choose", () -> this.client.setScreen(new EffectsGalleryScreen(this)));
      this.desc("The effects gallery: click a card to turn that effect on for your hits.");
      this.addButton("Effects Folder", "Open Folder", () -> {
         CritEffectsManager.reload();
         net.minecraft.util.Util.getOperatingSystem().open(CritEffectsManager.getEffectsDir());
      });
      this.desc("Your own effect files (.json) go here.");
      this.addButton("Reload Effects", "Reload", CritEffectsManager::reload);
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return 22;
         }

         @Override
         public void render(net.minecraft.client.gui.DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            int n = CritEffectsManager.getEffectCount();
            GuiStyle.text(ctx, EffectsSettingsScreen.this.textRenderer, n + (n == 1 ? " effect file loaded" : " effect files loaded"), x, y + 7, 0xFF8A93A6);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });
   }
}
