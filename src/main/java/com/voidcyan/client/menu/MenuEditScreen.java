package com.voidcyan.client.menu;

import com.voidcyan.client.screen.GuiStyle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * The layout editor: the main menu over the whole window, where every part can be picked, dragged somewhere else and made
 * bigger or smaller. Each layout keeps its own moves (MainMenuConfig.layoutEdits, through MenuEdits).
 */
public final class MenuEditScreen extends Screen {
   private static final String HINT = "Click a part to pick it  -  drag to move  -  drag a corner or scroll to resize";
   private static final String KEYS = "Arrows move  -  +/- size  -  Del resets  -  H hides  -  Ctrl+Z undo";
   private static final int HANDLE = 5, SNAP = 5, MAX_UNDO = 60;
   private final Screen parent;
   private final MainMenu.State st = new MainMenu.State();
   private final List<Item> items = new ArrayList<>();
   private final ArrayDeque<Snap> undo = new ArrayDeque<>();
   private final ArrayDeque<Snap> redo = new ArrayDeque<>();
   private int sel = -1;
   private int hover = -1;
   /** 0 nothing, 1 moving the picked part, 2 resizing it. */
   private int drag;
   private double dragX, dragY, startDist;
   private int startDx, startDy, startS;
   /** The state from before a drag, kept until the drag really changes something. */
   private Snap pending;
   private boolean changed;
   private float guideX = Float.NaN, guideY = Float.NaN;
   /** Where the toolbar's top edge was put, kept until another spot hides clearly less (-1 before the first layout). */
   private int barPick = -1;
   private int barX, barY, barW, barH;
   private int mergeKind;
   private long mergeAt;
   private String say = "";
   private long sayAt;

   public MenuEditScreen(Screen parent) {
      super(Text.literal("Edit Main Menu Layout"));
      this.parent = parent;
      this.st.realBackground = true;
      this.st.settle();
      MainMenuConfig.ensureLoaded();
   }

   // ---- geometry ------------------------------------------------------------------------

   /** GUI pixels per design unit. */
   private float f() {
      float ppu = (float)this.client.getWindow().getScaleFactor();
      return this.st.K / Math.max(0.01F, ppu);
   }

   /** Where a part is on screen in GUI pixels (x0, y0, x1, y1), moved and resized, or null when it isn't drawn. */
   private float[] box(int p) {
      if (p < 0 || !this.st.partSeen[p]) return null;
      int l = MainMenuConfig.layout;
      if (!MenuEdits.has(l, p) || MenuEdits.isHidden(l, p)) return null;
      int[] e = MenuEdits.get(l, p);
      float[] b = this.st.partBox[p];
      float f = this.f(), s = e[2] / 100.0F;
      float cx = (b[0] + b[2]) / 2.0F + e[0], cy = (b[1] + b[3]) / 2.0F + e[1];
      float hw = (b[2] - b[0]) / 2.0F * s, hh = (b[3] - b[1]) / 2.0F * s;
      return new float[]{(cx - hw) * f - 2.0F, (cy - hh) * f - 2.0F, (cx + hw) * f + 2.0F, (cy + hh) * f + 2.0F};
   }

   /** The smallest part under the mouse. */
   private int partAt(double mx, double my) {
      int best = -1;
      float area = Float.MAX_VALUE;
      for (int p = 0; p < MenuEdits.PARTS; p++) {
         float[] b = this.box(p);
         if (b == null || mx < b[0] || mx > b[2] || my < b[1] || my > b[3]) continue;
         float a = (b[2] - b[0]) * (b[3] - b[1]);
         if (a < area) {
            area = a;
            best = p;
         }
      }
      return best;
   }

   /** Which corner handle of the picked part is under the mouse, or -1. */
   private int handleAt(double mx, double my) {
      float[] b = this.box(this.sel);
      if (b == null) return -1;
      for (int k = 0; k < 4; k++) {
         float hx = (k & 1) == 0 ? b[0] : b[2], hy = k < 2 ? b[1] : b[3];
         if (Math.abs(mx - hx) <= HANDLE + 1 && Math.abs(my - hy) <= HANDLE + 1) return k;
      }
      return -1;
   }

   private static boolean ctrl() {
      long h = MinecraftClient.getInstance().getWindow().getHandle();
      return GLFW.glfwGetKey(h, 341) == 1 || GLFW.glfwGetKey(h, 345) == 1;
   }

   // ---- undo ------------------------------------------------------------------------------

   /** Everything the editor can change, so undo can put it back. */
   private record Snap(String edits, int layout, boolean title, int splash, boolean version, boolean news, boolean profile, int clock,
      boolean copyright, boolean corner) {
      static Snap now() {
         return new Snap(MainMenuConfig.layoutEdits, MainMenuConfig.layout, MainMenuConfig.showTitle, MainMenuConfig.splashMode,
            MainMenuConfig.showVersion, MainMenuConfig.showNews, MainMenuConfig.showProfile, MainMenuConfig.clock, MainMenuConfig.showCopyright,
            MainMenuConfig.showCorner);
      }

      void apply() {
         MainMenuConfig.layoutEdits = this.edits;
         MainMenuConfig.layout = this.layout;
         MainMenuConfig.showTitle = this.title;
         MainMenuConfig.splashMode = this.splash;
         MainMenuConfig.showVersion = this.version;
         MainMenuConfig.showNews = this.news;
         MainMenuConfig.showProfile = this.profile;
         MainMenuConfig.clock = this.clock;
         MainMenuConfig.showCopyright = this.copyright;
         MainMenuConfig.showCorner = this.corner;
      }
   }

   private void push(Snap s) {
      this.mergeKind = 0;
      if (!this.undo.isEmpty() && this.undo.peek().equals(s)) return;
      this.undo.push(s);
      while (this.undo.size() > MAX_UNDO) this.undo.removeLast();
      this.redo.clear();
   }

   /** One undo step for a run of nudges or scrolls of the same kind. */
   private void pushMerged(int kind) {
      long now = Util.getMeasuringTimeMs();
      boolean fresh = kind != this.mergeKind || now - this.mergeAt > 800L;
      if (fresh) this.push(Snap.now());
      this.mergeKind = kind;
      this.mergeAt = now;
   }

   private void undo() {
      if (this.undo.isEmpty()) {
         this.say("Nothing to undo");
         return;
      }
      this.redo.push(Snap.now());
      this.restore(this.undo.pop());
      this.say("Undone");
   }

   private void redo() {
      if (this.redo.isEmpty()) {
         this.say("Nothing to redo");
         return;
      }
      this.undo.push(Snap.now());
      this.restore(this.redo.pop());
      this.say("Redone");
   }

   private void restore(Snap s) {
      if (s.layout() != MainMenuConfig.layout) this.sel = -1;
      s.apply();
      this.mergeKind = 0;
      MainMenuConfig.save();
   }

   private void say(String s) {
      this.say = s;
      this.sayAt = Util.getMeasuringTimeMs();
   }

   // ---- actions ---------------------------------------------------------------------------

   private void nudge(int dx, int dy) {
      if (this.sel < 0) return;
      int l = MainMenuConfig.layout;
      int[] e = MenuEdits.get(l, this.sel);
      this.pushMerged(1);
      MenuEdits.set(l, this.sel, e[0] + dx, e[1] + dy, e[2]);
      MainMenuConfig.save();
   }

   private void resize(int by) {
      if (this.sel < 0) return;
      int l = MainMenuConfig.layout;
      int[] e = MenuEdits.get(l, this.sel);
      this.pushMerged(2);
      MenuEdits.set(l, this.sel, e[0], e[1], e[2] + by);
      MainMenuConfig.save();
   }

   private void resetPart() {
      if (this.sel < 0) {
         this.say("Pick a part first");
         return;
      }
      this.push(Snap.now());
      MenuEdits.resetPart(MainMenuConfig.layout, this.sel);
      MainMenuConfig.save();
      this.say(MenuEdits.NAMES[this.sel] + " is back in its place");
   }

   private void toggleHide() {
      if (this.sel < 0) {
         this.say("Pick a part first");
         return;
      }
      if (!MenuEdits.canHide(this.sel)) {
         this.say("The buttons always stay");
         return;
      }
      int l = MainMenuConfig.layout;
      this.push(Snap.now());
      MenuEdits.toggleHidden(l, this.sel);
      MainMenuConfig.save();
      this.say(MenuEdits.NAMES[this.sel] + (MenuEdits.isHidden(l, this.sel) ? " hidden" : " shown"));
   }

   private void show(int p) {
      this.push(Snap.now());
      MenuEdits.toggleHidden(MainMenuConfig.layout, p);
      MainMenuConfig.save();
      this.sel = p;
      this.say(MenuEdits.NAMES[p] + " shown");
   }

   private void resetLayout() {
      int l = MainMenuConfig.layout;
      if (!MenuEdits.edited(l)) {
         this.say("Nothing was moved in this layout");
         return;
      }
      this.push(Snap.now());
      MenuEdits.resetLayout(l);
      MainMenuConfig.save();
      this.say("Every part of " + MainMenuConfig.LAYOUTS[Math.floorMod(l, MainMenuConfig.LAYOUTS.length)] + " is back where it started");
   }

   private void layout(int by) {
      MainMenuConfig.layout = Math.floorMod(MainMenuConfig.layout + by, MainMenuConfig.LAYOUTS.length);
      MainMenuConfig.save();
      this.sel = -1;
      this.mergeKind = 0;
   }

   private void pickNext(int dir) {
      for (int i = 1; i <= MenuEdits.PARTS; i++) {
         int p = Math.floorMod((this.sel < 0 ? (dir > 0 ? -1 : 0) : this.sel) + i * dir, MenuEdits.PARTS);
         if (this.box(p) != null) {
            this.sel = p;
            return;
         }
      }
   }

   // ---- toolbar ---------------------------------------------------------------------------

   /** One thing on the toolbar: a button (run set), or a line of text. */
   private static final class Item {
      final String label;
      final Runnable run;
      final boolean on, primary, newRow;
      int x, y, w;

      Item(String label, Runnable run, boolean on, boolean primary, boolean newRow) {
         this.label = label;
         this.run = run;
         this.on = on;
         this.primary = primary;
         this.newRow = newRow;
      }
   }

   private void buildBar() {
      this.items.clear();
      int l = MainMenuConfig.layout;
      String name = MainMenuConfig.LAYOUTS[Math.floorMod(l, MainMenuConfig.LAYOUTS.length)];
      boolean picked = this.sel >= 0;
      this.items.add(new Item("<", () -> this.layout(-1), true, false, false));
      this.items.add(new Item(name + "  " + (Math.floorMod(l, MainMenuConfig.LAYOUTS.length) + 1) + "/" + MainMenuConfig.LAYOUTS.length, null, true, false, false));
      this.items.add(new Item(">", () -> this.layout(1), true, false, false));
      this.items.add(new Item("Undo", this::undo, !this.undo.isEmpty(), false, false));
      this.items.add(new Item("Redo", this::redo, !this.redo.isEmpty(), false, false));
      this.items.add(new Item("Reset Part", this::resetPart, picked, false, false));
      boolean hid = picked && MenuEdits.isHidden(l, this.sel);
      this.items.add(new Item(hid ? "Show" : "Hide", this::toggleHide, picked && MenuEdits.canHide(this.sel), false, false));
      this.items.add(new Item("Reset Layout", this::resetLayout, MenuEdits.edited(l), false, false));
      this.items.add(new Item("Done", this::close, true, true, false));

      String info;
      if (Util.getMeasuringTimeMs() - this.sayAt < 1800L && !this.say.isEmpty()) {
         info = this.say;
      } else if (picked) {
         int[] e = MenuEdits.get(l, this.sel);
         info = MenuEdits.NAMES[this.sel] + (hid ? " (hidden)" : "") + "   x " + signed(e[0]) + "   y " + signed(e[1]) + "   size " + e[2] + "%";
         String more = info + "      " + KEYS;
         if (this.textRenderer.getWidth(more) + 16 <= this.width - 28) info = more;
      } else {
         info = HINT;
      }
      this.items.add(new Item(info, null, true, false, true));

      boolean first = true;
      for (int p = 0; p < MenuEdits.PARTS; p++) {
         if (!MenuEdits.has(l, p) || !MenuEdits.canHide(p) || !MenuEdits.isHidden(l, p)) continue;
         if (first) this.items.add(new Item("Hidden:", null, false, false, true));
         first = false;
         int part = p;
         this.items.add(new Item("+ " + MenuEdits.NAMES[p], () -> this.show(part), true, false, false));
      }
   }

   private static String signed(int v) {
      return v > 0 ? "+" + v : String.valueOf(v);
   }

   private int itemW(Item it) {
      return this.textRenderer.getWidth(it.label) + (it.run != null ? 12 : 4);
   }

   /** Places the toolbar items in rows and works out where the bar goes. */
   private void layoutBar() {
      int pad = 6, gap = 4, rowH = 16, maxW = Math.max(120, this.width - 16 - pad * 2);
      List<List<Item>> rows = new ArrayList<>();
      List<Item> cur = new ArrayList<>();
      int curW = 0;
      for (Item it : this.items) {
         it.w = this.itemW(it);
         if (!cur.isEmpty() && (it.newRow || curW + gap + it.w > maxW)) {
            rows.add(cur);
            cur = new ArrayList<>();
            curW = 0;
         }
         curW += (cur.isEmpty() ? 0 : gap) + it.w;
         cur.add(it);
      }
      if (!cur.isEmpty()) rows.add(cur);
      int widest = 0;
      for (List<Item> r : rows) widest = Math.max(widest, rowWidth(r, gap));
      this.barW = Math.min(this.width - 8, widest + pad * 2);
      this.barH = rows.size() * rowH + (rows.size() - 1) * gap + pad * 2;
      this.barX = (this.width - this.barW) / 2;
      int lo = 6, hi = Math.max(6, this.height - 6 - this.barH);
      if (this.drag == 0 || this.barPick < 0) {
         // The spot that hides the least of the menu (the picked part counts far more than the rest); on a tie the one
         // nearer the top or bottom edge. It only moves when the new spot hides clearly less, so it doesn't jump around.
         int bestY = lo;
         float best = Float.MAX_VALUE;
         for (int step = lo; step <= hi + 1; step += 2) {
            int y = Math.min(step, hi);
            float c = this.cover(y);
            if (c < best - 1.0F || c <= best + 1.0F && Math.min(y - lo, hi - y) < Math.min(bestY - lo, hi - bestY)) {
               best = Math.min(best, c);
               bestY = y;
            }
         }
         int keep = Math.max(lo, Math.min(hi, this.barPick));
         if (this.barPick < 0 || this.cover(keep) - this.cover(bestY) > 1.0F) this.barPick = bestY;
      }
      this.barY = Math.max(lo, Math.min(hi, this.barPick));
      int y = this.barY + pad;
      for (List<Item> r : rows) {
         int x = this.barX + (this.barW - rowWidth(r, gap)) / 2;
         for (Item it : r) {
            it.x = x;
            it.y = y;
            x += it.w + gap;
         }
         y += rowH + gap;
      }
   }

   /** How much of the parts the bar would hide with its top edge at y. */
   private float cover(int y) {
      float sum = 0.0F;
      for (int p = 0; p < MenuEdits.PARTS; p++) {
         float[] b = this.box(p);
         if (b == null) continue;
         if (p == this.sel) {
            // the picked part's name tag sits just above it (or below, at the top edge); keep that in view too
            b = b.clone();
            if (b[1] - 15.0F >= 2.0F) b[1] -= 15.0F;
            else b[3] += 15.0F;
         }
         float w = Math.min(b[2], this.barX + this.barW) - Math.max(b[0], this.barX);
         float h = Math.min(b[3], y + this.barH) - Math.max(b[1], y);
         if (w > 0.0F && h > 0.0F) sum += w * h * (p == this.sel ? 50.0F : 1.0F);
      }
      return sum;
   }

   private static int rowWidth(List<Item> r, int gap) {
      int w = 0;
      for (Item it : r) w += it.w;
      return w + Math.max(0, r.size() - 1) * gap;
   }

   private boolean overBar(double mx, double my) {
      return mx >= this.barX && mx < this.barX + this.barW && my >= this.barY && my < this.barY + this.barH;
   }

   // ---- drawing ---------------------------------------------------------------------------

   @Override
   public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      var win = this.client.getWindow();
      int W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
      float ppu = (float)win.getScaleFactor();
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.scale(1.0F / ppu, 1.0F / ppu);
      MainMenu.render(ctx, this.st, W, H, -1.0F, -1.0F, false);
      m.popMatrix();

      ctx.createNewRootLayer();
      int accent = MainMenuConfig.accent() & 0xFFFFFF;
      this.buildBar();
      this.layoutBar();
      boolean onBar = this.overBar(mouseX, mouseY);
      this.hover = this.drag != 0 || onBar ? -1 : this.partAt(mouseX, mouseY);

      // Every part gets a faint outline so it's clear what can be picked
      for (int p = 0; p < MenuEdits.PARTS; p++) {
         float[] b = this.box(p);
         if (b == null || p == this.sel) continue;
         int x = (int)b[0], y = (int)b[1], w = Math.max(2, (int)(b[2] - b[0])), h = Math.max(2, (int)(b[3] - b[1]));
         boolean hv = p == this.hover;
         GuiStyle.roundedOutline(ctx, x, y, w, h, 3, MenuDraw.rgba(0xFFFFFF, hv ? 0.7F : 0.22F));
         if (hv) {
            GuiStyle.roundedRect(ctx, x, y, w, h, 3, MenuDraw.rgba(0xFFFFFF, 0.06F));
            this.tag(ctx, MenuEdits.NAMES[p], x, y, h, 0xFFFFFF, 0.8F);
         }
      }

      // Snap guides while moving
      if (!Float.isNaN(this.guideX)) ctx.fill((int)this.guideX, 0, (int)this.guideX + 1, this.height, MenuDraw.rgba(accent, 0.8F));
      if (!Float.isNaN(this.guideY)) ctx.fill(0, (int)this.guideY, this.width, (int)this.guideY + 1, MenuDraw.rgba(accent, 0.8F));

      // The picked part: an accent frame, corner handles and its name
      float[] sb = this.box(this.sel);
      if (sb != null) {
         int x = (int)sb[0], y = (int)sb[1], w = Math.max(2, (int)(sb[2] - sb[0])), h = Math.max(2, (int)(sb[3] - sb[1]));
         GuiStyle.roundedRect(ctx, x, y, w, h, 3, MenuDraw.rgba(accent, 0.08F));
         GuiStyle.roundedOutline(ctx, x, y, w, h, 3, MenuDraw.rgba(accent, 1.0F));
         GuiStyle.roundedOutline(ctx, x + 1, y + 1, w - 2, h - 2, 3, MenuDraw.rgba(accent, 0.6F));
         int hk = this.drag == 0 ? this.handleAt(mouseX, mouseY) : -1;
         for (int k = 0; k < 4; k++) {
            int hx = (k & 1) == 0 ? x : x + w, hy = k < 2 ? y : y + h;
            int s = k == hk || this.drag == 2 ? HANDLE + 2 : HANDLE;
            GuiStyle.roundedRect(ctx, hx - s / 2 - 1, hy - s / 2 - 1, s + 2, s + 2, 2, MenuDraw.rgba(accent, 1.0F));
            GuiStyle.roundedRect(ctx, hx - s / 2, hy - s / 2, s, s, 1, MenuDraw.rgba(0xFFFFFF, 1.0F));
         }
         int[] e = MenuEdits.get(MainMenuConfig.layout, this.sel);
         this.tag(ctx, MenuEdits.NAMES[this.sel] + "  " + e[2] + "%", x, y, h, accent, 1.0F);
      }

      this.drawBar(ctx, mouseX, mouseY, accent, onBar);
   }

   /** A small name label above a box (under it when there's no room above). */
   private void tag(DrawContext ctx, String s, int x, int y, int h, int rgb, float a) {
      int tw = this.textRenderer.getWidth(s);
      int w = tw + 8, th = 12;
      int ty = y - th - 3 >= 2 ? y - th - 3 : y + h + 3;
      int tx = Math.max(2, Math.min(this.width - w - 2, x));
      GuiStyle.roundedRect(ctx, tx, ty, w, th, 4, MenuDraw.rgba(0x0A0C12, 0.85F * a));
      GuiStyle.roundedOutline(ctx, tx, ty, w, th, 4, MenuDraw.rgba(rgb, 0.7F * a));
      GuiStyle.text(ctx, this.textRenderer, s, tx + 4, ty + 2, MenuDraw.rgba(0xFFFFFF, a));
   }

   private void drawBar(DrawContext ctx, int mx, int my, int accent, boolean onBar) {
      float a = this.drag != 0 && !onBar ? 0.25F : 1.0F;
      GuiStyle.roundedRect(ctx, this.barX, this.barY, this.barW, this.barH, 8, MenuDraw.rgba(0x0A0C12, 0.86F * a));
      GuiStyle.roundedOutline(ctx, this.barX, this.barY, this.barW, this.barH, 8, MenuDraw.rgba(accent, 0.55F * a));
      for (Item it : this.items) {
         if (it.run == null) {
            int col = MenuDraw.rgba(0xFFFFFF, (it.on ? 0.8F : 0.5F) * a);
            GuiStyle.text(ctx, this.textRenderer, it.label, it.x + 2, it.y + 4, col);
            continue;
         }
         boolean hv = it.on && mx >= it.x && mx < it.x + it.w && my >= it.y && my < it.y + 16;
         int bg = it.primary ? MenuDraw.rgba(accent, (hv ? 1.0F : 0.85F) * a) : MenuDraw.rgba(0xFFFFFF, (hv ? 0.2F : it.on ? 0.08F : 0.03F) * a);
         GuiStyle.roundedRect(ctx, it.x, it.y, it.w, 16, 5, bg);
         if (!it.primary) GuiStyle.roundedOutline(ctx, it.x, it.y, it.w, 16, 5, MenuDraw.rgba(0xFFFFFF, (hv ? 0.35F : 0.12F) * a));
         int fg = it.primary ? MenuDraw.rgba(0x10131A, a) : MenuDraw.rgba(0xFFFFFF, (it.on ? 0.95F : 0.35F) * a);
         GuiStyle.text(ctx, this.textRenderer, it.label, it.x + 6, it.y + 4, fg);
      }
   }

   // ---- input -----------------------------------------------------------------------------

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double mx = click.x(), my = click.y();
      if (click.button() == 1) {
         // Right click lets go of the picked part, or leaves when nothing is picked
         if (this.sel >= 0) this.sel = -1;
         else this.close();
         return true;
      }
      if (click.button() != 0) return true;
      if (this.overBar(mx, my)) {
         for (Item it : this.items) {
            if (it.run != null && it.on && mx >= it.x && mx < it.x + it.w && my >= it.y && my < it.y + 16) {
               it.run.run();
               return true;
            }
         }
         return true;
      }
      int l = MainMenuConfig.layout;
      if (this.sel >= 0 && this.handleAt(mx, my) >= 0) {
         float[] c = this.centre(this.sel);
         this.startDist = Math.hypot(mx - c[0], my - c[1]);
         if (this.startDist >= 3.0) {
            this.startS = MenuEdits.get(l, this.sel)[2];
            this.pending = Snap.now();
            this.changed = false;
            this.drag = 2;
            return true;
         }
      }
      int p = this.partAt(mx, my);
      this.sel = p;
      if (p >= 0) {
         int[] e = MenuEdits.get(l, p);
         this.dragX = mx;
         this.dragY = my;
         this.startDx = e[0];
         this.startDy = e[1];
         this.pending = Snap.now();
         this.changed = false;
         this.drag = 1;
      }
      return true;
   }

   /** The middle of a part on screen in GUI pixels, after its move. */
   private float[] centre(int p) {
      float[] b = this.st.partBox[p];
      int[] e = MenuEdits.get(MainMenuConfig.layout, p);
      float f = this.f();
      return new float[]{((b[0] + b[2]) / 2.0F + e[0]) * f, ((b[1] + b[3]) / 2.0F + e[1]) * f};
   }

   private void commitPending() {
      if (this.pending != null) {
         this.push(this.pending);
         this.pending = null;
      }
      this.changed = true;
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.drag == 0 || this.sel < 0) return true;
      double mx = click.x(), my = click.y();
      int l = MainMenuConfig.layout;
      int[] e = MenuEdits.get(l, this.sel);
      float f = this.f();
      if (this.drag == 1) {
         int dx = this.startDx + (int)Math.round((mx - this.dragX) / f);
         int dy = this.startDy + (int)Math.round((my - this.dragY) / f);
         this.guideX = Float.NaN;
         this.guideY = Float.NaN;
         if (!ctrl()) {
            // Snaps to the middle of the screen, and back in line with where the part started
            float[] b = this.st.partBox[this.sel];
            float cx = (b[0] + b[2]) / 2.0F, cy = (b[1] + b[3]) / 2.0F, th = SNAP / f;
            float midX = this.st.MW / 2.0F, midY = this.st.MH / 2.0F;
            if (Math.abs(cx + dx - midX) < th) {
               dx = Math.round(midX - cx);
               this.guideX = midX * f;
            } else if (Math.abs(dx) < th) {
               dx = 0;
               this.guideX = cx * f;
            }
            if (Math.abs(cy + dy - midY) < th) {
               dy = Math.round(midY - cy);
               this.guideY = midY * f;
            } else if (Math.abs(dy) < th) {
               dy = 0;
               this.guideY = cy * f;
            }
         }
         if (dx != e[0] || dy != e[1]) {
            this.commitPending();
            MenuEdits.set(l, this.sel, dx, dy, e[2]);
         }
      } else {
         float[] c = this.centre(this.sel);
         double d = Math.hypot(mx - c[0], my - c[1]);
         int s = (int)Math.round(this.startS * d / Math.max(1.0, this.startDist));
         if (!ctrl() && Math.abs(s - 100) <= 4) s = 100;
         s = Math.max(MenuEdits.MIN_SCALE, Math.min(MenuEdits.MAX_SCALE, s));
         if (s != e[2]) {
            this.commitPending();
            MenuEdits.set(l, this.sel, e[0], e[1], s);
         }
      }
      return true;
   }

   @Override
   public boolean mouseReleased(Click click) {
      if (this.drag != 0) {
         this.drag = 0;
         this.pending = null;
         this.guideX = Float.NaN;
         this.guideY = Float.NaN;
         if (this.changed) MainMenuConfig.save();
         this.changed = false;
      }
      return true;
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.sel < 0 || verticalAmount == 0.0 || this.drag != 0) return true;
      int step = this.client.isShiftPressed() ? 1 : 5;
      this.resize(verticalAmount > 0.0 ? step : -step);
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int k = input.key();
      boolean shift = input.hasShift(), c = input.hasCtrlOrCmd();
      if (k == 256) {
         this.close();
         return true;
      }
      if (c && k == 90) {
         if (shift) this.redo();
         else this.undo();
         return true;
      }
      if (c && k == 89) {
         this.redo();
         return true;
      }
      if (k == 258) {
         this.pickNext(shift ? -1 : 1);
         return true;
      }
      if (this.drag != 0) return true;
      int step = shift ? 10 : 1;
      switch (k) {
         case 262 -> this.nudge(step, 0);
         case 263 -> this.nudge(-step, 0);
         case 264 -> this.nudge(0, step);
         case 265 -> this.nudge(0, -step);
         case 61, 334 -> this.resize(shift ? 1 : 5);
         case 45, 333 -> this.resize(shift ? -1 : -5);
         case 261, 259 -> this.resetPart();
         case 72 -> this.toggleHide();
         default -> {
            return super.keyPressed(input);
         }
      }
      return true;
   }

   /** For the UI test: picks a part. */
   public void uiTestPick(int p) {
      this.sel = p;
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      MainMenuConfig.save();
      this.client.setScreen(this.parent);
   }
}
