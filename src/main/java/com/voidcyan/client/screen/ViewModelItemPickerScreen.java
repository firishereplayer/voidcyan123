package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.Map;
import net.minecraft.client.gui.screen.Screen;

/** View Model per-item overrides: pick an item to give it its own position (green = has an override, right-click removes it). */
public class ViewModelItemPickerScreen extends ItemGridScreen {
   private boolean mainHand = true;

   public ViewModelItemPickerScreen(Screen parent) {
      super(parent, "View Model Items");
   }

   private Map<String, VoidCyanClient.ViewModelSettings> overrides() {
      return this.mainHand ? VoidCyanClient.mainHandItemOverrides : VoidCyanClient.offHandItemOverrides;
   }

   @Override
   protected String headerTitle() {
      return "View Model · " + (this.mainHand ? "Main Hand" : "Off Hand");
   }

   @Override
   protected String headerSubtitle() {
      return this.overrides().size() + " item(s) with their own position · click to edit · right-click to remove";
   }

   @Override
   protected boolean isMarked(Entry e) {
      return this.overrides().containsKey(e.fullId());
   }

   @Override
   protected void onPick(Entry e, int button) {
      if (button == 1) {
         if (this.overrides().remove(e.fullId()) != null) {
            VoidCyanClient.saveConfig();
            this.status("Removed override: " + e.name());
         }
         return;
      }
      this.client.setScreen(new ViewModelItemSettingsScreen(this, this.mainHand, e.fullId(), e.name()));
   }

   @Override
   protected String leftButtonLabel() {
      return this.mainHand ? "Hand: Main" : "Hand: Off";
   }

   @Override
   protected void onLeftButton() {
      this.mainHand = !this.mainHand;
   }
}
