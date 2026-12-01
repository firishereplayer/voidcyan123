package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.Map;
import net.minecraft.client.gui.screen.Screen;

/** Position, rotation and scale for one item in one hand (starts from that hand's normal View Model values). */
public class ViewModelItemSettingsScreen extends BaseSettingsScreen {
   private final boolean mainHand;
   private final String itemId;

   public ViewModelItemSettingsScreen(Screen parent, boolean mainHand, String itemId, String itemName) {
      super(parent, itemName + " (" + (mainHand ? "Main Hand" : "Off Hand") + ")");
      this.mainHand = mainHand;
      this.itemId = itemId;
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   private Map<String, VoidCyanClient.ViewModelSettings> overrides() {
      return this.mainHand ? VoidCyanClient.mainHandItemOverrides : VoidCyanClient.offHandItemOverrides;
   }

   private VoidCyanClient.ViewModelSettings global() {
      return this.mainHand ? VoidCyanClient.mainHandGlobal : VoidCyanClient.offHandGlobal;
   }

   /** The item's override, created from the hand's current values the first time it is edited. */
   private VoidCyanClient.ViewModelSettings item() {
      return this.overrides().computeIfAbsent(this.itemId, k -> VoidCyanClient.ViewModelSettings.deserialize(this.global().serialize()));
   }

   /** What the sliders show: the override if the item has one, otherwise the hand values (nothing is created just by looking). */
   private VoidCyanClient.ViewModelSettings view() {
      VoidCyanClient.ViewModelSettings o = this.overrides().get(this.itemId);
      return o != null ? o : this.global();
   }

   @Override
   protected void buildSettings() {
      this.addBoolean("Override", () -> this.overrides().containsKey(this.itemId) && this.item().enabled, v -> this.item().enabled = v);
      this.desc("Use this item's own position instead of the hand's.");
      this.addSlider("X", -1.0F, 1.0F, () -> this.view().x, v -> this.item().x = v);
      this.addSlider("Y", -1.0F, 1.0F, () -> this.view().y, v -> this.item().y = v);
      this.addSlider("Z", -1.0F, 1.0F, () -> this.view().z, v -> this.item().z = v);
      this.addSlider("Rot X", -180.0F, 180.0F, () -> this.view().rotX, v -> this.item().rotX = v);
      this.addSlider("Rot Y", -180.0F, 180.0F, () -> this.view().rotY, v -> this.item().rotY = v);
      this.addSlider("Rot Z", -180.0F, 180.0F, () -> this.view().rotZ, v -> this.item().rotZ = v);
      this.addSlider("Scale", 0.05F, 3.0F, () -> this.view().scale, v -> this.item().scale = v);
      this.addButton("Copy Hand Values", "Reset", () -> {
         this.overrides().put(this.itemId, VoidCyanClient.ViewModelSettings.deserialize(this.global().serialize()));
         VoidCyanClient.saveConfig();
      });
      this.addButton("Remove Override", "Remove", () -> {
         this.overrides().remove(this.itemId);
         VoidCyanClient.saveConfig();
         this.client.setScreen(this.parent);
      });
   }
}
