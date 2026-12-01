package com.voidcyan.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.screen.Screen;

/** Pick one item from the searchable grid; the current choice is marked and clicking an item selects it and goes back. */
public class ItemSelectScreen extends ItemGridScreen {
   private final String title;
   private final String defaultId;
   private String currentId;
   private final Consumer<String> onSelect;

   public ItemSelectScreen(Screen parent, String title, String currentId, String defaultId, Consumer<String> onSelect) {
      super(parent, title);
      this.title = title;
      this.currentId = currentId == null ? "" : currentId;
      this.defaultId = defaultId;
      this.onSelect = onSelect;
   }

   private boolean isCurrent(String fullId) {
      return fullId.equals(this.currentId) || fullId.equals("minecraft:" + this.currentId);
   }

   @Override
   protected String headerTitle() {
      return this.title;
   }

   @Override
   protected String headerSubtitle() {
      return "Click an item to choose it · type to search";
   }

   @Override
   protected boolean isMarked(Entry e) {
      return this.isCurrent(e.fullId());
   }

   @Override
   protected void onPick(Entry e, int button) {
      if (button != 0) return;
      this.currentId = e.fullId();
      this.onSelect.accept(e.fullId());
      this.goBack();
   }

   @Override
   protected String leftButtonLabel() {
      return "Default";
   }

   @Override
   protected void onLeftButton() {
      this.currentId = this.defaultId;
      this.onSelect.accept(this.defaultId);
      this.goBack();
   }
}
