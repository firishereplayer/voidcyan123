package com.voidcyan.client.screen;

import com.voidcyan.client.util.ItemDrops;
import com.voidcyan.client.util.RecipeIndex;
import com.voidcyan.client.util.RecipeIndex.Recipe;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/**
 * Extras > Recipes: every item in the game, searchable. Pick one to see how it's made (a real crafting grid, the furnaces,
 * smithing and the stonecutter) and everything it's used in. Click any ingredient to follow it, right-click for its uses,
 * and step back through where you've been.
 */
public final class RecipeViewer {
   private record Hit(int x, int y, int w, int h, IntConsumer run) {
   }

   /** What a click did, for the screen that owns the search text. */
   public static final int NONE = 0, HANDLED = 1, FOCUS_SEARCH = 2;
   private static final int CELL = 18, CARD = 76, GAP = 6;
   private static final Item[] SUGGEST = {Items.DIAMOND_PICKAXE, Items.BEACON, Items.CAKE, Items.PISTON, Items.ENCHANTING_TABLE, Items.NETHERITE_SWORD,
      Items.CROSSBOW, Items.REDSTONE_LAMP, Items.HOPPER, Items.GOLDEN_APPLE, Items.LODESTONE, Items.CONDUIT};

   private static List<Item> everything;
   private static final Map<Item, String> NAMES = new HashMap<>();

   private final List<Hit> hits = new ArrayList<>();
   private final Deque<Item> history = new ArrayDeque<>();
   private List<Item> shown = List.of();
   private String lastQuery;
   private boolean lastCraftable;
   private boolean craftableOnly;
   private float scroll, scrollTarget;
   private int maxScroll;
   private Item selected;
   private boolean uses;
   private List<Recipe> making = List.of(), usedIn = List.of();
   private int page, pages = 1;
   // Where things were last drawn, for clicks and the wheel
   private int gx, gy, gw, gh, cols, ox;
   private int rx, ry, rw, rh;
   // The tooltip for whatever the mouse is over, drawn last
   private Item tip;
   private String tipExtra;
   private int tipX, tipY;

   private static List<Item> everything() {
      if (everything == null) {
         List<Item> out = new ArrayList<>();
         for (Item it : Registries.ITEM) if (it != Items.AIR) out.add(it);
         everything = out;
      }
      return everything;
   }

   private static String name(Item it) {
      return NAMES.computeIfAbsent(it, i -> new ItemStack(i).getName().getString());
   }

   private void filter(String query) {
      String q = query.trim().toLowerCase(Locale.ROOT);
      if (q.equals(this.lastQuery) && this.craftableOnly == this.lastCraftable) return;
      this.lastQuery = q;
      this.lastCraftable = this.craftableOnly;
      List<Item> out = new ArrayList<>();
      for (Item it : everything()) {
         if (this.craftableOnly && !RecipeIndex.craftable(it)) continue;
         if (q.isEmpty() || name(it).toLowerCase(Locale.ROOT).contains(q) || Registries.ITEM.getId(it).getPath().contains(q.replace(' ', '_'))) out.add(it);
      }
      this.shown = out;
      this.scrollTarget = 0.0F;
   }

   /** Shows an item: its recipes, or what it's used in. Remembers where you were so Back can return. */
   public void select(Item item, boolean showUses) {
      if (item == null || item == Items.AIR) return;
      if (this.selected != null && this.selected != item) {
         this.history.push(this.selected);
         while (this.history.size() > 40) this.history.removeLast();
      }
      this.open(item, showUses);
   }

   private void open(Item item, boolean showUses) {
      this.selected = item;
      this.making = RecipeIndex.making(item);
      this.usedIn = RecipeIndex.using(item);
      this.uses = showUses ? !this.usedIn.isEmpty() || this.making.isEmpty() : this.making.isEmpty() && !this.usedIn.isEmpty();
      this.page = 0;
   }

   private void back() {
      if (!this.history.isEmpty()) this.open(this.history.pop(), false);
   }

   // =====================================================================================
   // Drawing
   // =====================================================================================

   public void render(DrawContext c, TextRenderer tr, int x, int y, int w, int bottom, int mx, int my, float alpha, String search, boolean focused) {
      this.hits.clear();
      this.tip = null;
      int a = (int)(alpha * 255.0F);
      if (a < 12) return;
      int primary = GuiLook.accent() & 0xFFFFFF;
      this.filter(search);
      int leftW = MathHelper.clamp(w * 2 / 5, 132, 236);

      // ---- search ----
      box(c, x, y, leftW, 18, 5, (int)(a * 0.8F) << 24 | GuiStyle.pal(0x0B0D12), focused ? a << 24 | primary : (int)(a * 0.3F) << 24 | 0xFFFFFF);
      String count = this.shown.size() + "";
      boolean blink = focused && Util.getMeasuringTimeMs() / 500L % 2L == 0L;
      String text = search.isEmpty() && !focused ? "Search items..." : trim(tr, search, leftW - 16 - tr.getWidth(count)) + (blink ? "_" : "");
      GuiStyle.text(c, tr, text, x + 5, y + 5, search.isEmpty() && !focused ? (int)(a * 0.45F) << 24 | 0xFFFFFF : a << 24 | 0xFFFFFF);
      small(c, tr, count, x + leftW - 5 - (int)(tr.getWidth(count) * 0.75F), y + 6, (int)(a * 0.4F) << 24 | 0xFFFFFF);
      this.hits.add(new Hit(x, y, leftW, 18, b -> {
      }));

      // ---- craftable filter ----
      int fy = y + 22;
      boolean fHov = GuiStyle.inRect(mx, my, x, fy, leftW, 12);
      box(c, x, fy + 1, 10, 10, 3, (int)(a * 0.6F) << 24 | 0x000000, this.craftableOnly ? a << 24 | primary : (int)(a * (fHov ? 0.6F : 0.3F)) << 24 | 0xFFFFFF);
      if (this.craftableOnly) c.fill(x + 3, fy + 4, x + 7, fy + 8, a << 24 | primary);
      small(c, tr, "Only items with a recipe", x + 14, fy + 3, (int)(a * (fHov ? 0.9F : 0.6F)) << 24 | 0xFFFFFF);
      this.hits.add(new Hit(x, fy, leftW, 12, b -> this.craftableOnly = !this.craftableOnly));

      // ---- the item grid ----
      this.gx = x;
      this.gy = y + 38;
      this.gw = leftW;
      this.gh = Math.max(60, bottom - this.gy - 2);
      box(c, this.gx, this.gy, this.gw, this.gh, 6, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x07080C), (int)(a * 0.12F) << 24 | 0xFFFFFF);
      this.cols = Math.max(1, (this.gw - 12) / CELL);
      this.ox = this.gx + (this.gw - 6 - this.cols * CELL) / 2;
      int rows = (this.shown.size() + this.cols - 1) / this.cols;
      this.maxScroll = Math.max(0, rows * CELL - (this.gh - 8));
      this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, this.maxScroll);
      this.scroll += (this.scrollTarget - this.scroll) * 0.35F;
      if (Math.abs(this.scrollTarget - this.scroll) < 0.5F) this.scroll = this.scrollTarget;
      int top = this.gy + 4;
      c.enableScissor(this.gx + 1, this.gy + 1, this.gx + this.gw - 1, this.gy + this.gh - 1);
      int first = Math.max(0, (int)(this.scroll / CELL));
      int last = Math.min(rows, first + this.gh / CELL + 2);
      for (int r = first; r < last; r++) {
         for (int col = 0; col < this.cols; col++) {
            int i = r * this.cols + col;
            if (i >= this.shown.size()) break;
            Item it = this.shown.get(i);
            int cx = this.ox + col * CELL, cy = top + r * CELL - (int)this.scroll;
            boolean hov = GuiStyle.inRect(mx, my, cx, cy, CELL - 1, CELL - 1) && GuiStyle.inRect(mx, my, this.gx, this.gy, this.gw, this.gh);
            if (it == this.selected) box(c, cx, cy, CELL, CELL, 3, (int)(a * 0.35F) << 24 | primary, a << 24 | primary);
            else if (hov) box(c, cx, cy, CELL, CELL, 3, (int)(a * 0.18F) << 24 | 0xFFFFFF, (int)(a * 0.35F) << 24 | 0xFFFFFF);
            c.drawItem(new ItemStack(it), cx + 1, cy + 1);
            if (hov) this.tip(it, null, mx, my);
         }
      }
      if (this.shown.isEmpty()) {
         GuiStyle.textCentered(c, tr, "Nothing matches", this.gx + this.gw / 2, this.gy + 20, (int)(a * 0.5F) << 24 | 0xFFFFFF);
      }
      c.disableScissor();
      GuiStyle.scrollbar(c, this.gx + this.gw - 6, this.gy + 4, this.gh - 8, (int)this.scroll, this.maxScroll, primary, alpha);

      // ---- the selected item ----
      this.rx = x + leftW + 10;
      this.ry = y;
      this.rw = w - leftW - 10;
      this.rh = bottom - y;
      if (this.selected == null) this.renderWelcome(c, tr, mx, my, a, primary);
      else this.renderItem(c, tr, mx, my, a, primary);

      if (this.tip != null) this.renderTip(c, tr, x, y, w, bottom, a, primary);
   }

   private void renderWelcome(DrawContext c, TextRenderer tr, int mx, int my, int a, int primary) {
      box(c, this.rx, this.ry, this.rw, Math.min(this.rh, 132), 8, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x07080C), (int)(a * 0.25F) << 24 | primary);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(this.rx + 12, this.ry + 12);
      c.getMatrices().scale(1.5F, 1.5F);
      c.drawItem(new ItemStack(Items.CRAFTING_TABLE), 0, 0);
      c.getMatrices().popMatrix();
      GuiStyle.text(c, tr, "Recipe Book", this.rx + 42, this.ry + 13, a << 24 | 0xFFFFFF);
      small(c, tr, "Every recipe in the game, no unlocking needed", this.rx + 42, this.ry + 25, (int)(a * 0.55F) << 24 | 0xFFFFFF);
      int ty = this.ry + 46;
      for (String line : new String[]{"Pick an item to see how it's made.", "Click an ingredient to follow it, right-click for its uses."}) {
         small(c, tr, line, this.rx + 12, ty, (int)(a * 0.7F) << 24 | 0xFFFFFF);
         ty += 10;
      }
      small(c, tr, "Try one:", this.rx + 12, ty + 6, (int)(a * 0.5F) << 24 | primary);
      int sx = this.rx + 12, sy = ty + 18;
      for (Item it : SUGGEST) {
         if (sx + CELL > this.rx + this.rw - 8) break;
         boolean hov = GuiStyle.inRect(mx, my, sx, sy, CELL, CELL);
         box(c, sx, sy, CELL, CELL, 3, (int)(a * (hov ? 0.25F : 0.5F)) << 24 | (hov ? 0xFFFFFF : 0), (int)(a * (hov ? 0.6F : 0.2F)) << 24 | primary);
         c.drawItem(new ItemStack(it), sx + 1, sy + 1);
         if (hov) this.tip(it, null, mx, my);
         this.hits.add(new Hit(sx, sy, CELL, CELL, b -> this.select(it, b == 1)));
         sx += CELL + 4;
      }
   }

   private void renderItem(DrawContext c, TextRenderer tr, int mx, int my, int a, int primary) {
      int x = this.rx, y = this.ry;
      // Header: back, the item (big), its name and id
      int hx = x;
      if (!this.history.isEmpty()) {
         boolean hov = GuiStyle.inRect(mx, my, x, y + 4, 16, 20);
         box(c, x, y + 4, 16, 20, 4, (int)(a * (hov ? 0.3F : 0.5F)) << 24 | (hov ? primary : 0), (int)(a * (hov ? 0.9F : 0.3F)) << 24 | (hov ? primary : 0xFFFFFF));
         GuiStyle.textCentered(c, tr, "<", x + 8, y + 10, a << 24 | 0xFFFFFF);
         this.hits.add(new Hit(x, y + 4, 16, 20, b -> this.back()));
         hx += 22;
      }
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(hx, y + 2);
      c.getMatrices().scale(1.5F, 1.5F);
      c.drawItem(new ItemStack(this.selected), 0, 0);
      c.getMatrices().popMatrix();
      int nx = hx + 30;
      GuiStyle.text(c, tr, trim(tr, name(this.selected), x + this.rw - nx), nx, y + 4, a << 24 | 0xFFFFFF);
      Identifier id = Registries.ITEM.getId(this.selected);
      small(c, tr, id.toString(), nx, y + 16, (int)(a * 0.45F) << 24 | 0xFFFFFF);

      // Tabs: how it's made / what it's used in, and the page arrows
      int ty = y + 30;
      int tx = x;
      String[] labels = {"Recipes " + this.making.size(), "Used in " + this.usedIn.size()};
      for (int i = 0; i < 2; i++) {
         boolean on = this.uses == (i == 1);
         int tw = tr.getWidth(labels[i]) + 14;
         boolean hov = GuiStyle.inRect(mx, my, tx, ty, tw, 16);
         box(c, tx, ty, tw, 16, 8, on ? a << 24 | primary : (int)(a * (hov ? 0.3F : 0.15F)) << 24 | 0xFFFFFF, on ? a << 24 | primary : (int)(a * 0.25F) << 24 | 0xFFFFFF);
         GuiStyle.textCentered(c, tr, labels[i], tx + tw / 2, ty + 4, on ? a << 24 | contrast(primary) : a << 24 | 0xFFFFFF);
         final boolean u = i == 1;
         this.hits.add(new Hit(tx, ty, tw, 16, b -> {
            this.uses = u;
            this.page = 0;
         }));
         tx += tw + 4;
      }

      List<Recipe> list = this.uses ? this.usedIn : this.making;
      String drops = ItemDrops.get(id.getPath());
      int listTop = ty + 22, listBottom = y + this.rh - (drops != null ? 14 : 2);
      int per = Math.max(1, (listBottom - listTop + GAP) / (CARD + GAP));
      this.pages = Math.max(1, (list.size() + per - 1) / per);
      this.page = MathHelper.clamp(this.page, 0, this.pages - 1);
      if (this.pages > 1) {
         String pg = (this.page + 1) + " / " + this.pages;
         int pw = tr.getWidth(pg);
         int px = x + this.rw - pw - 34;
         this.arrow(c, tr, "<", px, ty, mx, my, a, primary, this.page > 0, () -> this.page--);
         GuiStyle.text(c, tr, pg, px + 17, ty + 4, (int)(a * 0.8F) << 24 | 0xFFFFFF);
         this.arrow(c, tr, ">", px + pw + 20, ty, mx, my, a, primary, this.page < this.pages - 1, () -> this.page++);
      }

      if (list.isEmpty()) {
         box(c, x, listTop, this.rw, 40, 6, (int)(a * 0.35F) << 24 | GuiStyle.pal(0x07080C), (int)(a * 0.12F) << 24 | 0xFFFFFF);
         String msg = this.uses ? "Not used in any recipe." : "No recipe: it's found, mined, traded or dropped.";
         small(c, tr, msg, x + 10, listTop + 16, (int)(a * 0.6F) << 24 | 0xFFFFFF);
      }
      int cy = listTop;
      for (int i = this.page * per; i < list.size() && i < (this.page + 1) * per; i++) {
         this.card(c, tr, list.get(i), x, cy, this.rw, mx, my, a, primary);
         cy += CARD + GAP;
      }
      if (drops != null) small(c, tr, trim(tr, "Dropped by: " + drops, (int)(this.rw / 0.75F)), x, y + this.rh - 10, (int)(a * 0.6F) << 24 | 0xFFFFFF);
   }

   private void arrow(DrawContext c, TextRenderer tr, String s, int x, int y, int mx, int my, int a, int primary, boolean on, Runnable run) {
      boolean hov = on && GuiStyle.inRect(mx, my, x, y, 14, 16);
      box(c, x, y, 14, 16, 4, (int)(a * (hov ? 0.35F : 0.15F)) << 24 | (hov ? primary : 0xFFFFFF), (int)(a * (on ? 0.4F : 0.12F)) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(c, tr, s, x + 7, y + 4, (int)(a * (on ? 1.0F : 0.3F)) << 24 | 0xFFFFFF);
      if (on) this.hits.add(new Hit(x, y, 14, 16, b -> run.run()));
   }

   /** One recipe: the station and its name on top, then the ingredients laid out the way that station takes them. */
   private void card(DrawContext c, TextRenderer tr, Recipe r, int x, int y, int w, int mx, int my, int a, int primary) {
      box(c, x, y, w, CARD, 6, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x07080C), (int)(a * 0.14F) << 24 | 0xFFFFFF);
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 5, y + 4);
      c.getMatrices().scale(0.625F, 0.625F);
      c.drawItem(new ItemStack(RecipeIndex.station(r.type())), 0, 0);
      c.getMatrices().popMatrix();
      small(c, tr, RecipeIndex.typeLabel(r.type()), x + 17, y + 6, (int)(a * 0.75F) << 24 | primary);
      String note = switch (r.type()) {
         case "crafting_shapeless" -> "Any arrangement";
         case "crafting_transmute" -> "Keeps the item's contents";
         case "smelting", "blasting", "smoking", "campfire_cooking" -> fmt(r.xp()) + " xp  ·  " + fmt(r.time() / 20.0F) + "s";
         default -> "";
      };
      if (!note.isEmpty()) small(c, tr, note, x + w - 6 - (int)(tr.getWidth(note) * 0.75F), y + 6, (int)(a * 0.45F) << 24 | 0xFFFFFF);

      List<List<String>> s = r.slots();
      int by = y + 17;
      float t = Util.getMeasuringTimeMs() / 1000.0F;
      switch (r.type()) {
         case "crafting_shaped", "crafting_shapeless", "crafting_transmute" -> {
            int bx = x + (w - (3 * CELL + 30 + 26)) / 2;
            for (int row = 0; row < 3; row++) {
               for (int col = 0; col < 3; col++) {
                  List<String> slot = List.of();
                  if (r.shaped()) {
                     if (row < r.height() && col < r.width()) slot = s.get(row * r.width() + col);
                  } else if (row * 3 + col < s.size()) {
                     slot = s.get(row * 3 + col);
                  }
                  this.slot(c, slot, bx + col * CELL, by + row * CELL, CELL, mx, my, a, primary);
               }
            }
            int ax = bx + 3 * CELL + 5;
            this.drawArrow(c, ax, by + 27, 20, -1.0F, a, primary);
            this.result(c, tr, r, ax + 25, by + 14, mx, my, a, primary);
         }
         case "smelting", "blasting", "smoking", "campfire_cooking" -> {
            int bx = x + (w - (CELL + 8 + 30 + 26)) / 2;
            this.slot(c, s.get(0), bx, by + 6, CELL, mx, my, a, primary);
            this.flame(c, bx + 4, by + 28, t, a);
            float cook = r.time() > 0 ? (t * 20.0F % r.time()) / r.time() : 0.0F;
            this.drawArrow(c, bx + CELL + 6, by + 27, 26, cook, a, primary);
            this.result(c, tr, r, bx + CELL + 38, by + 14, mx, my, a, primary);
         }
         case "smithing_transform" -> {
            int bx = x + (w - (3 * CELL + 6 + 30 + 26)) / 2;
            for (int i = 0; i < 3 && i < s.size(); i++) this.slot(c, s.get(i), bx + i * (CELL + 3), by + 18, CELL, mx, my, a, primary);
            small(c, tr, "Template", bx - 1, by + 8, (int)(a * 0.35F) << 24 | 0xFFFFFF);
            int ax = bx + 3 * CELL + 6 + 5;
            this.drawArrow(c, ax, by + 27, 20, -1.0F, a, primary);
            this.result(c, tr, r, ax + 25, by + 14, mx, my, a, primary);
         }
         default -> {
            int bx = x + (w - (CELL + 30 + 26)) / 2;
            this.slot(c, s.get(0), bx, by + 18, CELL, mx, my, a, primary);
            this.drawArrow(c, bx + CELL + 5, by + 27, 20, -1.0F, a, primary);
            this.result(c, tr, r, bx + CELL + 30, by + 14, mx, my, a, primary);
         }
      }
   }

   /** An ingredient slot. A slot that takes several items cycles through them and gets a corner dot. */
   private void slot(DrawContext c, List<String> alts, int x, int y, int size, int mx, int my, int a, int primary) {
      List<Item> items = RecipeIndex.items(alts);
      boolean mine = this.uses && items.contains(this.selected);
      boolean hov = !items.isEmpty() && GuiStyle.inRect(mx, my, x, y, size - 1, size - 1);
      box(c, x, y, size - 1, size - 1, 3, (int)(a * (hov ? 0.7F : 0.55F)) << 24 | (hov ? 0x1E2430 : 0x000000),
         mine ? a << 24 | primary : (int)(a * (hov ? 0.5F : 0.16F)) << 24 | 0xFFFFFF);
      if (items.isEmpty()) return;
      Item it = items.size() == 1 ? items.get(0) : items.get((int)(Util.getMeasuringTimeMs() / 1000L % items.size()));
      if (mine) it = this.selected;
      c.drawItem(new ItemStack(it), x + (size - 1 - 16) / 2, y + (size - 1 - 16) / 2);
      if (items.size() > 1) c.fill(x + size - 4, y + 1, x + size - 2, y + 3, a << 24 | primary);
      if (hov) this.tip(it, items.size() > 1 ? RecipeIndex.slotLabel(alts) + " (" + items.size() + ")" : null, mx, my);
      final Item go = it;
      this.hits.add(new Hit(x, y, size - 1, size - 1, b -> this.select(go, b == 1)));
   }

   private void result(DrawContext c, TextRenderer tr, Recipe r, int x, int y, int mx, int my, int a, int primary) {
      Item it = Registries.ITEM.get(Identifier.of(r.result()));
      boolean self = it == this.selected;
      boolean hov = GuiStyle.inRect(mx, my, x, y, 26, 26);
      box(c, x, y, 26, 26, 5, (int)(a * (hov ? 0.75F : 0.6F)) << 24 | (hov ? 0x1E2430 : 0x000000), (int)(a * (self ? 0.9F : hov ? 0.6F : 0.35F)) << 24 | primary);
      ItemStack st = new ItemStack(it, Math.max(1, r.count()));
      c.drawItem(st, x + 5, y + 5);
      c.drawStackOverlay(tr, st, x + 5, y + 5);
      if (hov) this.tip(it, r.count() > 1 ? "Makes " + r.count() : null, mx, my);
      if (!self) this.hits.add(new Hit(x, y, 26, 26, b -> this.select(it, b == 1)));
   }

   /** A right-pointing arrow; fill >= 0 draws it filling up left to right (the furnace's progress). */
   private void drawArrow(DrawContext c, int x, int cy, int len, float fill, int a, int primary) {
      int body = (int)(a * 0.35F) << 24 | 0xFFFFFF;
      c.fill(x, cy - 1, x + len - 5, cy + 1, body);
      for (int i = 0; i < 5; i++) c.fill(x + len - 5 + i, cy - 4 + i, x + len - 4 + i, cy + 4 - i, body);
      if (fill >= 0.0F) {
         int f = (int)((len - 1) * fill);
         int on = a << 24 | primary;
         c.fill(x, cy - 1, x + Math.min(f, len - 5), cy + 1, on);
         for (int i = 0; i < 5 && x + len - 5 + i < x + f; i++) c.fill(x + len - 5 + i, cy - 4 + i, x + len - 4 + i, cy + 4 - i, on);
      }
   }

   /** The little lit fire under a furnace's input. */
   private void flame(DrawContext c, int x, int y, float t, int a) {
      for (int i = 0; i < 4; i++) {
         float f = 0.6F + 0.4F * MathHelper.sin(t * 9.0F + i * 1.7F);
         int h = (int)(4 + 6 * f * (i == 1 || i == 2 ? 1.0F : 0.6F));
         c.fill(x + i * 3, y + 10 - h, x + i * 3 + 3, y + 10, a << 24 | 0xFF7A1A);
         c.fill(x + i * 3 + 1, y + 10 - h / 2, x + i * 3 + 2, y + 10, a << 24 | 0xFFD94A);
      }
   }

   private void tip(Item it, String extra, int mx, int my) {
      this.tip = it;
      this.tipExtra = extra;
      this.tipX = mx;
      this.tipY = my;
   }

   private void renderTip(DrawContext c, TextRenderer tr, int x, int y, int w, int bottom, int a, int primary) {
      c.createNewRootLayer();
      String n = name(this.tip);
      String hint = this.tip == this.selected ? null : "Click: recipes  ·  Right-click: uses";
      int tw = Math.max(tr.getWidth(n), this.tipExtra == null ? 0 : (int)(tr.getWidth(this.tipExtra) * 0.75F));
      if (hint != null) tw = Math.max(tw, (int)(tr.getWidth(hint) * 0.75F));
      int th = 12 + (this.tipExtra == null ? 0 : 9) + (hint != null ? 9 : 0);
      int bx = MathHelper.clamp(this.tipX + 10, x, x + w - tw - 10);
      int by = MathHelper.clamp(this.tipY - th - 4, y, bottom - th - 4);
      box(c, bx, by, tw + 10, th + 4, 4, a << 24 | GuiStyle.pal(0x0C0E14), (int)(a * 0.6F) << 24 | primary);
      GuiStyle.text(c, tr, n, bx + 5, by + 4, a << 24 | 0xFFFFFF);
      int ly = by + 15;
      if (this.tipExtra != null) {
         small(c, tr, this.tipExtra, bx + 5, ly, (int)(a * 0.8F) << 24 | primary);
         ly += 9;
      }
      if (hint != null) small(c, tr, hint, bx + 5, ly, (int)(a * 0.45F) << 24 | 0xFFFFFF);
   }

   // =====================================================================================
   // Input
   // =====================================================================================

   /** A click at (mx, my) with a mouse button: NONE, HANDLED, or FOCUS_SEARCH when it landed on the search box. */
   public int click(double mx, double my, int button) {
      if (button == 3) {
         this.back();
         return HANDLED;
      }
      if (!this.hits.isEmpty() && GuiStyle.inRect(mx, my, this.hits.get(0).x(), this.hits.get(0).y(), this.hits.get(0).w(), this.hits.get(0).h())) {
         return button == 0 ? FOCUS_SEARCH : HANDLED;
      }
      for (int i = this.hits.size() - 1; i >= 1; i--) {
         Hit h = this.hits.get(i);
         if (GuiStyle.inRect(mx, my, h.x(), h.y(), h.w(), h.h())) {
            h.run().accept(button);
            return HANDLED;
         }
      }
      if (GuiStyle.inRect(mx, my, this.gx, this.gy, this.gw - 6, this.gh)) {
         int col = (int)((mx - this.ox) / CELL), row = (int)((my - this.gy - 4 + this.scroll) / CELL);
         int i = row * this.cols + col;
         if (mx >= this.ox && col < this.cols && row >= 0 && i < this.shown.size()) {
            this.select(this.shown.get(i), button == 1);
            return HANDLED;
         }
         return HANDLED;
      }
      return NONE;
   }

   /** The wheel scrolls the item grid, or flips recipe pages over the right side. */
   public boolean scroll(double mx, double my, double amount) {
      if (GuiStyle.inRect(mx, my, this.gx, this.gy, this.gw, this.gh)) {
         this.scrollTarget = MathHelper.clamp(this.scrollTarget - (float)amount * CELL * 2.0F, 0.0F, this.maxScroll);
         return true;
      }
      if (this.selected != null && GuiStyle.inRect(mx, my, this.rx, this.ry, this.rw, this.rh)) {
         this.page = MathHelper.clamp(this.page + (amount < 0 ? 1 : -1), 0, this.pages - 1);
         return true;
      }
      return false;
   }

   // =====================================================================================
   // Helpers
   // =====================================================================================

   private static void box(DrawContext c, int x, int y, int w, int h, int r, int fill, int border) {
      if (GuiStyle.square()) {
         c.fill(x, y, x + w, y + h, border);
         c.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
      } else {
         GuiStyle.roundedBordered(c, x, y, w, h, Math.min(r, Math.min(w, h) / 2), fill, border);
      }
   }

   private static void small(DrawContext c, TextRenderer tr, String s, int x, int y, int col) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(c, tr, s, 0, 0, col);
      c.getMatrices().popMatrix();
   }

   private static String trim(TextRenderer tr, String s, int w) {
      if (tr.getWidth(s) <= w) return s;
      while (!s.isEmpty() && tr.getWidth(s + "...") > w) s = s.substring(0, s.length() - 1);
      return s + "...";
   }

   private static String fmt(float v) {
      return v == (int)v ? String.valueOf((int)v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
   }

   /** Black or white, whichever reads on this color. */
   private static int contrast(int rgb) {
      int l = ((rgb >> 16 & 255) * 299 + (rgb >> 8 & 255) * 587 + (rgb & 255) * 114) / 1000;
      return l > 150 ? 0x000000 : 0xFFFFFF;
   }
}
