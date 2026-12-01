package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class ItemAnimationsSettingsScreen extends BaseSettingsScreen {
   // Shown in this order; IDS keeps the saved mode numbers the same as before (new modes were added at the end)
   private static final String[] MODES = new String[]{
      "Vanilla", "Swipe", "Spin", "Hook", "Dash", "Tap", "Inject", "Slap", "Akrien", "Smooth", "Power", "Feast", "Down", "Custom"
   };
   private static final int[] IDS = new int[]{0, 1, 7, 8, 9, 10, 11, 12, 13, 3, 4, 5, 2, 6};

   public ItemAnimationsSettingsScreen(Screen parent) {
      super(parent, "Item Animations");
   }

   private static int toIndex(int id) {
      for (int i = 0; i < IDS.length; i++) if (IDS[i] == id) return i;
      return 0;
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Enabled", () -> VoidCyanClient.isItemAnimationsEnabled, val -> VoidCyanClient.isItemAnimationsEnabled = val);
      this.addEnum("Animation Mode", MODES, () -> toIndex(VoidCyanClient.itemAnimationMode), val -> VoidCyanClient.itemAnimationMode = IDS[Math.max(0, Math.min(IDS.length - 1, val))]);
      this.addIntSlider("Swing Duration %", 25, 300, () -> VoidCyanClient.itemAnimationSwingDuration, val -> VoidCyanClient.itemAnimationSwingDuration = val);
      this.desc("100 = vanilla speed. Higher = slower swing, lower = faster. Only changes how it looks.");
      this.addButton("Resting Pos:", "Use View Model", () -> this.client.setScreen(new ViewModelSettingsScreen(this.parent)));
      this.addSlider("Custom Swing Pitch", -180.0F, 180.0F, () -> VoidCyanClient.customSwingPitch, val -> VoidCyanClient.customSwingPitch = val);
      this.addSlider("Custom Swing Yaw", -180.0F, 180.0F, () -> VoidCyanClient.customSwingYaw, val -> VoidCyanClient.customSwingYaw = val);
      this.addSlider("Custom Swing Roll", -180.0F, 180.0F, () -> VoidCyanClient.customSwingRoll, val -> VoidCyanClient.customSwingRoll = val);
   }
}
