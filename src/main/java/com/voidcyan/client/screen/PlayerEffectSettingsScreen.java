package com.voidcyan.client.screen;

import com.voidcyan.client.CritEffectsManager;
import net.minecraft.client.gui.screen.Screen;

/** Player Effect hub: each sub category opens its own settings page. */
public class PlayerEffectSettingsScreen extends BaseSettingsScreen {
   public PlayerEffectSettingsScreen(Screen parent) {
      super(parent, "Player Effect");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.PLAYER_EFFECT));
      this.addSection("Parts");
      this.addButton("Ground Circle", "Open", () -> this.client.setScreen(new GroundCircleSettingsScreen(this.parent)));
      this.addButton("Jump Effect", "Open", () -> this.client.setScreen(new JumpEffectSettingsScreen(this.parent)));
      this.addButton("Hit Particles", "Open", () -> this.client.setScreen(new HitParticlesSettingsScreen(this.parent)));
      this.addBoolean("Hit Effects", () -> CritEffectsManager.enabled, val -> CritEffectsManager.enabled = val);
      this.addButton("Hit Effects Presets", "Open", () -> this.client.setScreen(new EffectsGalleryScreen(this)));
   }
}
