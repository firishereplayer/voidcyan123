package com.voidcyan.client.screen;

import com.voidcyan.client.module.KillEffects;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Titled "... Settings" so the base screen adds the Toggle Keybind row. A looping preview sits beside it. */
public class KillEffectsSettingsScreen extends BaseSettingsScreen {
   public KillEffectsSettingsScreen(Screen parent) {
      super(parent, "Kill Effects Settings");
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> KillEffects.enabled, val -> KillEffects.enabled = val);
      this.addDropdown("Effect", () -> KillEffects.EFFECTS, () -> KillEffects.EFFECTS[Math.max(0, Math.min(KillEffects.EFFECTS.length - 1, KillEffects.effect))], v -> {
         for (int i = 0; i < KillEffects.EFFECTS.length; i++) if (KillEffects.EFFECTS[i].equals(v)) KillEffects.effect = i;
      });
      this.addBoolean("Any Player Death (not just your kills)", () -> KillEffects.anyDeath, val -> KillEffects.anyDeath = val);
      this.addBoolean("Sounds", () -> KillEffects.sounds, val -> KillEffects.sounds = val);
      this.addButton("Preview On Yourself", "Play", () -> {
         // Close the menus so you can watch it on a copy of you in front of you
         this.client.setScreen(null);
         KillEffects.preview();
      });
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      super.render(context, mouseX, mouseY, deltaTicks);
      // Side preview to the right of the settings window (below it when the screen is narrow)
      int pw = BaseSettingsScreen.panelScreenWidth(this.width);
      int right = (this.width + pw) / 2 + 10;
      int w = Math.min(180, this.width - right - 10);
      int h = Math.min(230, this.height - 40);
      if (w >= 110) {
         KillFxPreview.draw(context, KillEffects.effect, right, (this.height - h) / 2, w, h, 1.0F, 1.0F);
      } else if (this.height > 420) {
         int bw = Math.min(220, this.width - 20);
         KillFxPreview.draw(context, KillEffects.effect, (this.width - bw) / 2, this.height - 175, bw, 165, 1.0F, 1.0F);
      }
   }
}
