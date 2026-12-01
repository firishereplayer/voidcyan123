package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/**
 * Every look option of one client GUI (Orbit, Cards or Standard Client) as a settings list, with the real GUI live
 * beside it: themes, a random look, share codes, and a full screen view.
 */
final class LookEditorScreen extends BaseSettingsScreen {
   private final LookEditor ed;
   private int picked = -1;
   private String flash;
   private long flashAt;
   private boolean dirty;
   private long dirtyAt;
   private final SidePreview side;

   LookEditorScreen(Screen parent, LookEditor ed) {
      super(parent, ed.name() + " GUI Style");
      this.ed = ed;
      this.side = new SidePreview(this, ed::kind, () -> VoidCyanClient.guiType != ed.kind(), this::useIt, () -> ed.name() + " GUI - click it for full screen");
   }

   @Override
   protected boolean includeAutoToggleKeybind() {
      return false;
   }

   @Override
   protected String subtitleOverride() {
      if (this.flash != null && Util.getMeasuringTimeMs() - this.flashAt < 2500L) return this.flash;
      return VoidCyanClient.guiType == this.ed.kind()
         ? "Your GUI right now - changes show live in the preview"
         : "Not your GUI right now - Use This GUI switches to it";
   }

   private void flash(String msg) {
      this.flash = msg;
      this.flashAt = Util.getMeasuringTimeMs();
   }

   private void changed() {
      this.dirty = true;
      this.dirtyAt = Util.getMeasuringTimeMs();
   }

   private void saveNow() {
      if (this.dirty) {
         this.dirty = false;
         VoidCyanClient.saveConfig();
      }
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      super.render(ctx, mouseX, mouseY, delta);
      if (this.dirty && Util.getMeasuringTimeMs() - this.dirtyAt > 400L) this.saveNow();
   }

   @Override
   public void removed() {
      this.saveNow();
      super.removed();
   }

   @Override
   public void close() {
      this.saveNow();
      super.close();
   }

   private void useIt() {
      VoidCyanClient.guiType = this.ed.kind();
      VoidCyanClient.saveConfig();
      VoidCyanClient.openMainGui(this.client, null);
   }

   // ---------------------------------------------------------------- rows

   @Override
   protected void buildSettings() {
      this.addCustom(this.side.row());
      this.shownIf(() -> !this.side.on());

      this.addSection("Themes");
      this.addCustom(new ThemeGrid());
      this.addButton("Random look", "Roll", () -> {
         this.ed.randomize();
         this.picked = -1;
         this.changed();
         this.flash("Rolled a random look");
      });
      this.desc("Moves every option a little from where it is");
      this.addButton("Share code", "Copy", () -> {
         this.client.keyboard.setClipboard(this.ed.code());
         this.flash("Copied the look code - paste it to a friend");
      });
      this.addButton("Use a code", "Paste", () -> {
         boolean ok = this.ed.applyCode(this.client.keyboard.getClipboard());
         this.flash(ok ? "Look loaded from the clipboard" : "No look code in the clipboard");
         if (ok) {
            this.picked = -1;
            this.changed();
         }
      });
      this.addButton("Reset look", "Reset", () -> {
         this.ed.reset();
         this.picked = -1;
         this.changed();
         this.flash("Look reset");
      });
      this.addButton("Use this GUI", "Use", this::useIt);
      this.shownIf(() -> VoidCyanClient.guiType != this.ed.kind());

      List<AltGuiScreen.Opt> opts = this.ed.options();
      if (!opts.isEmpty() && !(opts.get(0) instanceof AltGuiScreen.Head)) this.addSection("Look");
      for (AltGuiScreen.Opt o : opts) this.row(o);
   }

   private static int snap(AltGuiScreen.Slide s, int v) {
      int step = Math.max(1, s.step());
      v = s.min() + Math.round((v - s.min()) / (float)step) * step;
      return Math.max(s.min(), Math.min(s.max(), v));
   }

   private static String lower(String s) {
      return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
   }

   private void row(AltGuiScreen.Opt o) {
      if (o instanceof AltGuiScreen.Head h) {
         this.addSection(h.name());
      } else if (o instanceof AltGuiScreen.Slide s) {
         this.addIntSliderFormatted(s.name(), s.min(), s.max(), () -> s.get().getAsInt(), v -> {
            int c = snap(s, v);
            if (c != s.get().getAsInt()) {
               s.set().accept(c);
               this.changed();
            }
         }, v -> snap(s, v) + s.unit());
      } else if (o instanceof AltGuiScreen.Tog t) {
         this.addBoolean(t.name(), () -> t.get().getAsBoolean(), v -> {
            if (v != t.get().getAsBoolean()) {
               t.flip().run();
               this.changed();
            }
         });
      } else if (o instanceof AltGuiScreen.Pick p) {
         String[] ch = p.choices();
         this.addEnum(p.name(), ch, () -> Math.max(0, Math.min(ch.length - 1, p.get().getAsInt())), v -> {
            p.set().accept(Math.max(0, Math.min(ch.length - 1, v)));
            this.changed();
         });
      } else if (o instanceof AltGuiScreen.Col c) {
         if (c.auto() != null) {
            this.addBoolean("Custom " + lower(c.name()), () -> c.get().getAsInt() != -1, v -> {
               c.set().accept(v ? c.auto().getAsInt() & 0xFFFFFF : -1);
               this.changed();
            });
            this.desc("Off follows the look's own color");
         }
         this.addColorPicker(c.name(), () -> {
            int v = c.get().getAsInt();
            if (v == -1 && c.auto() != null) v = c.auto().getAsInt();
            return 0xFF000000 | v & 0xFFFFFF;
         }, v -> {
            c.set().accept(v & 0xFFFFFF);
            this.changed();
         });
         if (c.auto() != null) this.shownIf(() -> c.get().getAsInt() != -1);
      } else if (o instanceof AltGuiScreen.Txt t) {
         this.addInputField(t.name(), () -> t.get().get(), v -> {
            String s = v == null ? "" : v.length() > t.max() ? v.substring(0, t.max()) : v;
            t.set().accept(s);
            this.changed();
         });
      } else if (o instanceof AltGuiScreen.Act a) {
         this.addButton(a.name(), "Go", () -> {
            a.run().run();
            this.changed();
         });
      }
   }

   // ---------------------------------------------------------------- themes

   private final class ThemeGrid implements CustomRow {
      int lastW;

      private int rows(int w, boolean draw, DrawContext ctx, int x, int y, double mx, double my, int accent, int[] hit) {
         var tr = LookEditorScreen.this.textRenderer;
         String[] names = LookEditorScreen.this.ed.presets();
         int cx = x, cy = y, n = 1, h = chipH();
         for (int i = 0; i < names.length; i++) {
            int cw = GuiStyle.chipWidth(tr, names[i]);
            if (cx > x && cx + cw > x + w) {
               cx = x;
               cy += h + 4;
               n++;
            }
            boolean hov = GuiStyle.inRect(mx, my, cx, cy, cw, h);
            if (hov && hit != null) hit[0] = i;
            if (draw) GuiStyle.chip(ctx, tr, names[i], cx, cy, i == LookEditorScreen.this.picked, hov ? 1.0F : 0.0F, accent, 1.0F);
            cx += cw + 4;
         }
         return n;
      }

      @Override
      public int height() {
         int w = LookEditorScreen.this.rowWidth(this.lastW);
         int n = this.rows(w, false, null, 0, 0, -1, -1, 0, null);
         return 4 + n * (chipH() + 4) + 2;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         this.lastW = w;
         this.rows(w, true, ctx, x, y + 4, mx, my, accent, null);
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         int[] hit = {-1};
         this.rows(w, false, null, x, y + 4, mx, my, 0, hit);
         if (hit[0] < 0) return false;
         LookEditorScreen s = LookEditorScreen.this;
         s.ed.applyPreset(hit[0]);
         s.picked = hit[0];
         s.changed();
         s.flash(s.ed.presets()[hit[0]] + " theme");
         return true;
      }
   }

   // ---------------------------------------------------------------- live preview beside the window

   private static int chipH() {
      return SidePreview.chipH();
   }

   private int rowWidth(int last) {
      if (last > 0) return last;
      float k = sizeK();
      return Math.max(200, panelWidth(Math.round(Math.max(1, this.width) / k)) - 36);
   }

   @Override
   protected int besideWidth(int sw, int sh) {
      return this.side.besideWidth(sw, sh);
   }

   @Override
   protected void renderBeside(DrawContext ctx, int x, int mx, int my, int accent) {
      this.side.render(ctx, x, mx, my, accent);
   }

   @Override
   protected boolean clickBeside(double mx, double my, int x) {
      return this.side.click(mx, my, x);
   }
}
