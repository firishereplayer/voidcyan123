package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Searchable grid of every item in the game (type to search, scroll, click an item).
 * Subclasses decide which items are marked (green border + check) and what a click does.
 */
public abstract class ItemGridScreen extends Screen {
   private static final int CELL = 26;
   private static final int GAP = 6;

   /** One pickable entry: the item, its id and display name. */
   protected record Entry(ItemStack stack, String fullId, String path, String name) {
   }

   private static List<Entry> ALL_ITEMS = null;

   protected final Screen parent;
   private String query = "";
   private float scrollOffset = 0.0F;
   private float scrollTarget = 0.0F;
   private int maxScroll = 0;
   private final List<Entry> filtered = new ArrayList<>();
   private String statusMsg = "";
   private long statusUntil = 0L;
   protected int primaryColor = 0xFF00F5FF;
   private long openTime = 0L;
   private int gridTop = 64;
   private int gridBottom = 0;
   private int gridX = 0;
   private int cols = 8;

   protected ItemGridScreen(Screen parent, String title) {
      super(Text.literal(title));
      this.parent = parent;
   }

   protected abstract String headerTitle();

   protected abstract String headerSubtitle();

   /** Marked items get a green border and check. */
   protected abstract boolean isMarked(Entry e);

   /** Left (button 0) or right (button 1) click on an item. */
   protected abstract void onPick(Entry e, int button);

   protected abstract String leftButtonLabel();

   protected abstract void onLeftButton();

   /** Called from init(), e.g. to reload saved state. */
   protected void onOpen() {
   }

   protected void status(String msg) {
      this.statusMsg = msg;
      this.statusUntil = System.currentTimeMillis() + 2400L;
   }

   private static void buildCatalog() {
      if (ALL_ITEMS != null) return;
      List<Entry> list = new ArrayList<>();
      for (Item item : Registries.ITEM) {
         if (item == net.minecraft.item.Items.AIR) continue;
         Identifier id = Registries.ITEM.getId(item);
         list.add(new Entry(new ItemStack(item), id.toString(), id.getPath(), item.getName().getString()));
      }
      list.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
      ALL_ITEMS = list;
   }

   private void updateFilter() {
      String q = this.query.trim().toLowerCase(Locale.ROOT);
      this.filtered.clear();
      if (ALL_ITEMS == null) return;
      if (q.isEmpty()) {
         this.filtered.addAll(ALL_ITEMS);
      } else {
         for (Entry e : ALL_ITEMS) {
            if (e.name().toLowerCase(Locale.ROOT).contains(q) || e.path().contains(q) || e.fullId().contains(q)) {
               this.filtered.add(e);
            }
         }
      }
   }

   @Override
   protected void init() {
      this.openTime = System.currentTimeMillis();
      buildCatalog();
      this.onOpen();
      this.updateFilter();
   }

   private int contentHeight() {
      return (this.filtered.size() + this.cols - 1) / this.cols * (CELL + GAP) + 8;
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      // No renderBackground(): vanilla blurs once per frame on 1.21.11 and a second call throws.
      context.fillGradient(0, 0, this.width, this.height, 0xE0100A18, 0xC0150F20);
      this.primaryColor = VoidCyanClient.getPrimaryColor();
      float anim = Math.min(1.0F, (float)(System.currentTimeMillis() - this.openTime) / 240.0F);
      anim = 1.0F - (float)Math.pow(1.0F - anim, 3.0);

      context.drawTextWithShadow(this.textRenderer, Text.literal(this.headerTitle()), 16, 14, this.primaryColor & 0xFFFFFF | 0xFF000000);
      context.drawTextWithShadow(this.textRenderer, Text.literal(this.headerSubtitle()), 16, 28, 0xFF8A93A6);

      // Search box (all typing goes here)
      int sbX = this.width - 236;
      int sbY = 12;
      int sbW = 220;
      boolean searchHov = mouseX >= sbX && mouseX <= sbX + sbW && mouseY >= sbY && mouseY <= sbY + 22;
      GuiStyle.roundedRect(context, sbX, sbY, sbW, 22, 5, (searchHov ? 0x50 : 0x38) << 24 | 0xFFFFFF);
      GuiStyle.roundedOutline(context, sbX, sbY, sbW, 22, 5, this.query.isEmpty() ? 0x50FFFFFF : this.primaryColor & 0xFFFFFF | 0xC0000000);
      boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
      if (this.query.isEmpty() && !caret) {
         context.drawTextWithShadow(this.textRenderer, Text.literal("Search items..."), sbX + 9, sbY + 7, 0xFF6A7386);
      } else {
         context.drawTextWithShadow(this.textRenderer, Text.literal(this.query + (caret ? "_" : "")), sbX + 9, sbY + 7, 0xFFF0F3F8);
      }

      this.gridTop = 48;
      this.gridBottom = this.height - 40;
      this.cols = Math.max(4, (this.width - 36) / (CELL + GAP));
      this.gridX = (this.width - (this.cols * (CELL + GAP) - GAP)) / 2;
      int contentH = this.contentHeight();
      this.maxScroll = Math.max(0, contentH - (this.gridBottom - this.gridTop));
      if (this.maxScroll == 0) {
         this.scrollOffset = 0.0F;
         this.scrollTarget = 0.0F;
      } else {
         this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget));
         this.scrollOffset += (this.scrollTarget - this.scrollOffset) * 0.3F;
      }

      context.enableScissor(0, this.gridTop, this.width, this.gridBottom);
      int hoveredIdx = -1;
      for (int i = 0; i < this.filtered.size(); i++) {
         int x = this.gridX + i % this.cols * (CELL + GAP);
         int y = this.gridTop + 4 + i / this.cols * (CELL + GAP) - (int)this.scrollOffset;
         if (y + CELL < this.gridTop || y > this.gridBottom) continue;
         Entry e = this.filtered.get(i);
         boolean hov = mouseX >= x && mouseX <= x + CELL && mouseY >= y && mouseY <= y + CELL;
         if (hov) hoveredIdx = i;
         boolean marked = this.isMarked(e);
         int border = marked ? 0xFF2FBF71 : hov ? this.primaryColor & 0xFFFFFF | 0xFF000000 : 0x50FFFFFF;
         GuiStyle.roundedRect(context, x, y, CELL, CELL, 5, (hov ? 0x58 : 0x34) << 24 | 0xFFFFFF);
         GuiStyle.roundedOutline(context, x, y, CELL, CELL, 5, (int)(anim * 255.0F) << 24 | border & 0xFFFFFF);
         context.drawItem(e.stack(), x + 5, y + 5);
         if (marked) {
            context.fill(x + CELL - 7, y + CELL - 7, x + CELL - 2, y + CELL - 2, 0xFF2FBF71);
            context.fill(x + CELL - 6, y + CELL - 5, x + CELL - 5, y + CELL - 3, 0xFF0E2A1A);
            context.fill(x + CELL - 5, y + CELL - 4, x + CELL - 3, y + CELL - 3, 0xFF0E2A1A);
         }
      }
      context.disableScissor();

      if (hoveredIdx >= 0) {
         Entry e = this.filtered.get(hoveredIdx);
         String label = e.name() + " · " + e.path();
         int tw = this.textRenderer.getWidth(label);
         int tx = Math.min(this.width - tw - 10, Math.max(6, mouseX - tw / 2));
         int ty = mouseY + 14;
         if (ty + 14 > this.height) ty = mouseY - 18;
         GuiStyle.roundedRect(context, tx - 5, ty - 3, tw + 10, 14, 4, 0xE8140E1E);
         context.drawTextWithShadow(this.textRenderer, Text.literal(label), tx, ty, 0xFFF0F3F8);
      }

      if (this.maxScroll > 0) {
         int trackX = this.width - 9;
         context.fill(trackX, this.gridTop, trackX + 3, this.gridBottom, 0x30FFFFFF);
         int barH = Math.max(24, (int)((this.gridBottom - this.gridTop) * ((float)(this.gridBottom - this.gridTop) / contentH)));
         int barY = this.gridTop + (int)((this.gridBottom - this.gridTop - barH) * (this.scrollOffset / this.maxScroll));
         context.fill(trackX, barY, trackX + 3, barY + barH, 0x90FFFFFF);
      }

      // Bottom bar: subclass button + Done
      int by = this.height - 30;
      int bw = 110;
      int bx1 = this.width / 2 - bw - 6;
      int bx2 = this.width / 2 + 6;
      boolean hov1 = mouseX >= bx1 && mouseX <= bx1 + bw && mouseY >= by && mouseY <= by + 20;
      boolean hov2 = mouseX >= bx2 && mouseX <= bx2 + bw && mouseY >= by && mouseY <= by + 20;
      GuiStyle.roundedRect(context, bx1, by, bw, 20, 5, (hov1 ? 0x60 : 0x38) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(context, this.textRenderer, this.leftButtonLabel(), bx1 + bw / 2, by + 6, hov1 ? 0xFFFFE3A0 : 0xFFFFFFFF);
      int accent = hov2 ? this.primaryColor : 0xFF2A2333;
      GuiStyle.roundedRect(context, bx2, by, bw, 20, 5, 0x66000000 | accent & 0xFFFFFF);
      GuiStyle.textCentered(context, this.textRenderer, "Done", bx2 + bw / 2, by + 6, 0xFFE8E4F0);

      if (System.currentTimeMillis() < this.statusUntil && !this.statusMsg.isEmpty()) {
         GuiStyle.textCentered(context, this.textRenderer, this.statusMsg, this.width / 2, this.height - 40, 0xFF9FE8FF);
      }
   }

   private Entry entryAt(double mouseX, double mouseY) {
      if (mouseY < this.gridTop || mouseY > this.gridBottom) return null;
      for (int i = 0; i < this.filtered.size(); i++) {
         int x = this.gridX + i % this.cols * (CELL + GAP);
         int y = this.gridTop + 4 + i / this.cols * (CELL + GAP) - (int)this.scrollOffset;
         if (mouseX >= x && mouseX <= x + CELL && mouseY >= y && mouseY <= y + CELL) return this.filtered.get(i);
      }
      return null;
   }

   protected void goBack() {
      this.client.setScreen(this.parent);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double mouseX = click.x();
      double mouseY = click.y();
      int button = click.button();
      int by = this.height - 30;
      int bw = 110;
      int bx1 = this.width / 2 - bw - 6;
      int bx2 = this.width / 2 + 6;
      if (button == 0 && mouseY >= by && mouseY <= by + 20) {
         if (mouseX >= bx1 && mouseX <= bx1 + bw) {
            this.onLeftButton();
            return true;
         }
         if (mouseX >= bx2 && mouseX <= bx2 + bw) {
            this.goBack();
            return true;
         }
      }

      Entry e = this.entryAt(mouseX, mouseY);
      if (e != null && (button == 0 || button == 1)) {
         this.onPick(e, button);
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (key == GLFW.GLFW_KEY_ESCAPE) {
         this.goBack();
         return true;
      }
      if (key == GLFW.GLFW_KEY_BACKSPACE && !this.query.isEmpty()) {
         this.query = this.query.substring(0, this.query.length() - 1);
         this.updateFilter();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(net.minecraft.client.input.CharInput input) {
      if (input.isValidChar() && this.query.length() < 48) {
         this.query += input.asString();
         this.updateFilter();
         return true;
      }
      return super.charTyped(input);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      if (this.maxScroll > 0) {
         this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget - (int)(vertical * 40.0)));
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
   }
}
