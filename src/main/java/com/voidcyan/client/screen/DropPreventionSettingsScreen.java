package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.screen.Screen;

/**
 * Drop Prevention settings: a searchable picker of every item in the game.
 * Left-click an item to protect/unprotect it (green border = protected).
 */
public class DropPreventionSettingsScreen extends ItemGridScreen {
   /** Ids of protected items (parsed from the saved comma list). */
   private final Set<String> protectedIds = new HashSet<>();

   public DropPreventionSettingsScreen(Screen parent) {
      super(parent, "Drop Prevention");
   }

   @Override
   protected void onOpen() {
      this.protectedIds.clear();
      String raw = VoidCyanClient.dropPreventionItems == null ? "" : VoidCyanClient.dropPreventionItems;
      for (String part : raw.split("[,;]+")) {
         String t = part.trim().toLowerCase(Locale.ROOT);
         if (!t.isEmpty()) this.protectedIds.add(t);
      }
   }

   private void saveProtected() {
      VoidCyanClient.dropPreventionItems = String.join(",", this.protectedIds);
      VoidCyanClient.saveConfig();
   }

   @Override
   protected String headerTitle() {
      return "Drop Prevention";
   }

   @Override
   protected String headerSubtitle() {
      return this.protectedIds.size() + " item(s) protected · click to toggle · type to search";
   }

   @Override
   protected boolean isMarked(Entry e) {
      return this.protectedIds.contains(e.fullId()) || this.protectedIds.contains(e.path());
   }

   @Override
   protected void onPick(Entry e, int button) {
      if (button != 0) return;
      // Stored without the "minecraft:" prefix to keep the list compact/compatible
      String key = e.fullId().startsWith("minecraft:") ? e.fullId().substring("minecraft:".length()) : e.fullId();
      if (this.protectedIds.contains(key) || this.protectedIds.contains(e.fullId())) {
         this.protectedIds.remove(key);
         this.protectedIds.remove(e.fullId());
         this.status("Allowed to drop: " + e.name());
      } else {
         this.protectedIds.add(key);
         this.status("Protected: " + e.name());
      }
      this.saveProtected();
   }

   @Override
   protected String leftButtonLabel() {
      return "Clear All";
   }

   @Override
   protected void onLeftButton() {
      this.protectedIds.clear();
      this.saveProtected();
      this.status("Cleared all protected items");
   }
}
