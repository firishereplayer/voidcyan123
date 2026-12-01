package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.HitParticleManager;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.MinecraftClient;

public class HitParticlesSettingsScreen extends BaseSettingsScreen {
   public HitParticlesSettingsScreen(Screen parent) {
      super(parent, "Player Effect - Hit Particles");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Preview");
      this.addCustom(EffectPreview.row(EffectPreview.HITS));
      this.addSection("Hit Particles");
      this.addBoolean("Enabled", () -> VoidCyanClient.hitParticlesEnabled, val -> VoidCyanClient.hitParticlesEnabled = val);
      this.addButton("Particle", EffectStyles.hit(VoidCyanClient.hitParticleStyle).name(), () -> this.client.setScreen(
         new ImagePickerScreen(this, "Hit Particle", EffectStyles.HIT,
            () -> VoidCyanClient.hitParticleStyle, val -> VoidCyanClient.hitParticleStyle = val, null)
            .withCustomColor(HitParticleManager.SHARD, () -> VoidCyanClient.hitParticleShardColor, val -> VoidCyanClient.hitParticleShardColor = val)));
      this.addIntSlider("Amount", 1, 30, () -> VoidCyanClient.hitParticleCount, val -> VoidCyanClient.hitParticleCount = val);
      this.addSlider("Size", 0.3F, 3.0F, () -> VoidCyanClient.hitParticleSize, val -> VoidCyanClient.hitParticleSize = val);
      this.addButton("Preview", "Spawn", () -> {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.player != null) {
            var look = mc.player.getRotationVec(1.0F);
            HitParticleManager.spawn(VoidCyanClient.hitParticleStyle, mc.player.getX() + look.x * 2.5, mc.player.getEyeY() - 0.2, mc.player.getZ() + look.z * 2.5, 0.6F);
         }
      });
   }
}
