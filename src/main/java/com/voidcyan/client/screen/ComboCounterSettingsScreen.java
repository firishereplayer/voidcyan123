package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class ComboCounterSettingsScreen extends BaseSettingsScreen {
   public ComboCounterSettingsScreen(Screen parent) {
      super(parent, "Combo Counter Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Version", new String[]{"1.9", "1.8"}, () -> VoidCyanClient.comboVersion, val -> VoidCyanClient.comboVersion = val);
      this.addIntSliderFormatted("Timeout", 500, 10000, () -> VoidCyanClient.comboTimeout,
         val -> VoidCyanClient.comboTimeout = Math.round(val / 100.0F) * 100, v -> String.format(java.util.Locale.ROOT, "%.1f sec", v / 1000.0F));
      this.addKeybind("Reset Counter", () -> VoidCyanClient.comboResetKeybind, val -> VoidCyanClient.comboResetKeybind = val);
   }
}
