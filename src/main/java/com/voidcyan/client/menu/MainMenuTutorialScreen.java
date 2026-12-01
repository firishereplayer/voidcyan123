package com.voidcyan.client.menu;

import com.voidcyan.client.screen.GuiLook;
import com.voidcyan.client.screen.GuiStyle;
import com.voidcyan.client.screen.SettingsStyle;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/**
 * A short guided tour of the custom main menu: turn it on, pick a layout, pick a background, add your own picture,
 * a few quick looks, then where the full editor lives. A live copy of the menu on the right shows every change.
 */
public final class MainMenuTutorialScreen extends Screen {
   private static final int STEPS = 6;
   private static final String[] TITLES = {
      "Your own main menu", "Pick a layout", "Pick a background", "Use your own picture", "Make it yours", "All set"
   };
   private static final String[] BODIES = {
      "VoidCyan can swap Minecraft's title screen for its own menu: 8 layouts, 30 animated scenes, your own pictures and a lot of options. The box on the right is a live copy, so move your mouse over it.",
      "This decides where the buttons sit. Click one and the copy on the right switches to it.",
      "Thirty animated scenes, Minecraft's panorama, a gradient, or a random scene every time you open the game.",
      "Upload PNG, JPG, GIF or MP4 files. They are copied into VoidCyan's backgrounds folder. Click one to use it, or add a few and turn on the slideshow later.",
      "A few quick picks. Left click goes forward, right click goes back. The full editor has a lot more.",
      "Change anything later in the Main Menu Style editor: the Menu Style button in the title screen's corner, or VoidCyan GUI > Settings > Customizability > Main Menu."
   };

   private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {
      boolean in(double mx, double my) {
         return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
      }
   }

   private final Screen parent;
   private final MenuPreview preview = new MenuPreview();
   private final List<Hit> hits = new ArrayList<>();
   private int step;
   private long stepAt = Util.getMeasuringTimeMs();
   private final long openedAt = Util.getMeasuringTimeMs();
   private int hoverBg = -1;

   public MainMenuTutorialScreen(Screen parent) {
      super(Text.literal("Main Menu Tour"));
      this.parent = parent;
      MainMenuConfig.ensureLoaded();
      this.preview.replay();
   }

   // ---------------------------------------------------------------- small helpers

   private int accent() {
      return MainMenuConfig.accent() & 0xFFFFFF;
   }

   private static int fg(float a) {
      return MenuDraw.rgba(SettingsStyle.textColor, a);
   }

   private static int muted(float a) {
      return MenuDraw.rgba(SettingsStyle.mutedColor, a);
   }

   private static int chipH() {
      return Math.max(10, GuiLook.chipHeight);
   }

   private void sound() {
      if (this.client != null) this.client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
   }

   private void changed() {
      MainMenuConfig.save();
   }

   private void go(int to) {
      to = Math.max(0, Math.min(STEPS - 1, to));
      if (to == this.step) return;
      this.step = to;
      this.stepAt = Util.getMeasuringTimeMs();
      this.sound();
   }

   /** Dev visual test: jumps straight to a step with its fade already done. */
   public void uiTestStep(int to) {
      this.go(to);
      this.stepAt = 0L;
   }

   private void finish() {
      MainMenuConfig.tutorialSeen = true;
      MainMenuConfig.save();
      this.client.setScreen(this.parent);
   }

   /** Word-wrapped text; returns the height used. */
   private int para(DrawContext ctx, String s, int x, int y, int w, int argb) {
      var tr = this.textRenderer;
      StringBuilder line = new StringBuilder();
      int yy = y;
      for (String word : s.split(" ")) {
         String next = line.length() == 0 ? word : line + " " + word;
         if (tr.getWidth(next) > w && line.length() > 0) {
            GuiStyle.text(ctx, tr, line.toString(), x, yy, argb);
            yy += 11;
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }
      if (line.length() > 0) {
         GuiStyle.text(ctx, tr, line.toString(), x, yy, argb);
         yy += 11;
      }
      return yy - y;
   }

   /** A chip that registers its own hit box; returns its width. */
   private int chip(DrawContext ctx, String label, int x, int y, boolean active, int mx, int my, float a, Runnable left, Runnable right) {
      int w = GuiStyle.chipWidth(this.textRenderer, label);
      boolean hov = GuiStyle.inRect(mx, my, x, y, w, chipH());
      GuiStyle.chip(ctx, this.textRenderer, label, x, y, active, hov ? 1.0F : 0.0F, this.accent(), a);
      this.hits.add(new Hit(x, y, w, chipH(), left, right));
      return w;
   }

   /** Chips laid out left to right, wrapping at w; returns the height used. */
   private int chipFlow(DrawContext ctx, String[] labels, int x, int y, int w, int picked, int mx, int my, float a, java.util.function.IntConsumer pick) {
      int cx = x, cy = y;
      for (int i = 0; i < labels.length; i++) {
         int cw = GuiStyle.chipWidth(this.textRenderer, labels[i]);
         if (cx + cw > x + w && cx > x) {
            cx = x;
            cy += chipH() + 4;
         }
         final int idx = i;
         this.chip(ctx, labels[i], cx, cy, i == picked, mx, my, a, () -> pick.accept(idx), null);
         cx += cw + 4;
      }
      return cy + chipH() - y;
   }

   // ---------------------------------------------------------------- drawing

   @Override
   public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
      var win = this.client.getWindow();
      int W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
      float ppu = (float)win.getScaleFactor();
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.scale(1.0F / ppu, 1.0F / ppu);
      try {
         MenuBackgrounds.render(ctx, W, H, MenuPreview.mouseX(), MenuPreview.mouseY(), true);
      } finally {
         m.popMatrix();
      }
      ctx.fill(0, 0, this.width, this.height, 0xA0060810);
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      super.render(ctx, mouseX, mouseY, delta);
      this.hits.clear();
      long now = Util.getMeasuringTimeMs();
      float open = MenuDraw.clamp01((now - this.openedAt) / 220.0F);
      float oe = 1.0F - (1.0F - open) * (1.0F - open);
      float sa = MenuDraw.clamp01((now - this.stepAt) / 180.0F);
      int acc = this.accent();
      var tr = this.textRenderer;

      int cw = Math.min(this.width - 24, 620), ch = Math.min(this.height - 24, 330);
      int x = (this.width - cw) / 2, y = (this.height - ch) / 2 + Math.round((1.0F - oe) * 12.0F);
      GuiStyle.roundedRect(ctx, x + 2, y + 5, cw, ch, 12, MenuDraw.rgba(0, 0.35F * oe));
      GuiStyle.roundedRect(ctx, x, y, cw, ch, 12, MenuDraw.rgba(0x0D0F15, 0.96F * oe));
      GuiStyle.roundedOutline(ctx, x, y, cw, ch, 12, MenuDraw.rgba(acc, 0.35F * oe));

      int pad = 14, lw = Math.max(150, Math.round(cw * 0.45F)) - pad;
      int lx = x + pad, top = y + pad;

      // Header: tour label, step count and a skip link
      GuiStyle.text(ctx, tr, "MAIN MENU TOUR", lx, top, MenuDraw.rgba(acc, oe));
      String count = (this.step + 1) + " / " + STEPS;
      GuiStyle.text(ctx, tr, count, lx + tr.getWidth("MAIN MENU TOUR") + 8, top, muted(oe));
      String skip = this.step == STEPS - 1 ? "Close" : "Skip tour";
      int skw = tr.getWidth(skip);
      boolean skHov = GuiStyle.inRect(mouseX, mouseY, x + cw - pad - skw - 4, top - 3, skw + 8, 14);
      GuiStyle.text(ctx, tr, skip, x + cw - pad - skw, top, skHov ? fg(oe) : muted(oe));
      this.hits.add(new Hit(x + cw - pad - skw - 4, top - 3, skw + 8, 14, this::finish, null));

      // Live preview on the right, as big as fits
      int rx = lx + lw + pad, rw = x + cw - pad - rx;
      int pw = rw, ph = pw * 9 / 16;
      int maxPh = ch - pad * 2 - 14 - 40;
      if (ph > maxPh) {
         ph = maxPh;
         pw = ph * 16 / 9;
      }
      int px = rx + (rw - pw) / 2, py = top + 16;
      GuiStyle.roundedRect(ctx, px - 3, py - 3, pw + 6, ph + 6, 6, MenuDraw.rgba(0, 0.5F * oe));
      this.preview.draw(ctx, px, py, pw, ph, true);
      GuiStyle.roundedOutline(ctx, px - 1, py - 1, pw + 2, ph + 2, 3, MenuDraw.rgba(0xFFFFFF, 0.3F * oe));
      MainMenu.Action hov = this.preview.hovered();
      String under = hov != null ? hov.label + (hov.sub.isEmpty() ? "" : "  -  " + hov.sub) : "Live preview - click it for full screen";
      GuiStyle.textCentered(ctx, tr, tr.trimToWidth(under, pw), px + pw / 2, py + ph + 6, hov != null ? MenuDraw.rgba(acc, oe) : muted(oe));

      // Left: step title, text and the step's controls
      float a = oe * sa;
      int ty = top + 16 + Math.round((1.0F - sa) * 6.0F);
      var m = ctx.getMatrices();
      m.pushMatrix();
      m.translate(lx, ty);
      m.scale(1.5F, 1.5F);
      GuiStyle.text(ctx, tr, TITLES[this.step], 0, 0, fg(a));
      m.popMatrix();
      ty += 18;
      ty += this.para(ctx, BODIES[this.step], lx, ty, lw, muted(a)) + 8;
      this.controls(ctx, lx, ty, lw, mouseX, mouseY, a);

      // Footer: dots, back and next
      int fy = y + ch - pad - 20;
      int dx = lx;
      for (int i = 0; i < STEPS; i++) {
         int dw = i == this.step ? 14 : 6;
         GuiStyle.roundedRect(ctx, dx, fy + 7, dw, 6, 3, i == this.step ? MenuDraw.rgba(acc, oe) : MenuDraw.rgba(0xFFFFFF, (i < this.step ? 0.45F : 0.15F) * oe));
         final int to = i;
         this.hits.add(new Hit(dx - 2, fy + 3, dw + 4, 14, () -> this.go(to), null));
         dx += dw + 4;
      }
      String next = this.step == STEPS - 1 ? "Finish" : "Next";
      int nw = Math.max(64, tr.getWidth(next) + 24), nx = x + cw - pad - nw;
      boolean nHov = GuiStyle.inRect(mouseX, mouseY, nx, fy, nw, 20);
      GuiStyle.roundedRect(ctx, nx, fy, nw, 20, 6, MenuDraw.rgba(nHov ? GuiStyle.blend(acc, 0xFFFFFF, 0.2F) : acc, oe));
      GuiStyle.textCentered(ctx, tr, next, nx + nw / 2, fy + 6, MenuDraw.rgba(0x10131A, oe));
      this.hits.add(new Hit(nx, fy, nw, 20, () -> {
         if (this.step == STEPS - 1) this.finish();
         else this.go(this.step + 1);
      }, null));
      if (this.step > 0) {
         int bw = Math.max(56, tr.getWidth("Back") + 24), bx = nx - bw - 6;
         boolean bHov = GuiStyle.inRect(mouseX, mouseY, bx, fy, bw, 20);
         GuiStyle.roundedRect(ctx, bx, fy, bw, 20, 6, MenuDraw.rgba(0xFFFFFF, (bHov ? 0.14F : 0.07F) * oe));
         GuiStyle.textCentered(ctx, tr, "Back", bx + bw / 2, fy + 6, fg(oe));
         this.hits.add(new Hit(bx, fy, bw, 20, () -> this.go(this.step - 1), null));
      }
   }

   /** The controls of the current step, under its text. */
   private void controls(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
      var tr = this.textRenderer;
      int acc = this.accent();
      switch (this.step) {
         case 0 -> {
            boolean on = MainMenuConfig.enabled;
            this.chip(ctx, on ? "Custom Main Menu: On" : "Custom Main Menu: Off", x, y, on, mx, my, a, () -> {
               MainMenuConfig.enabled = !MainMenuConfig.enabled;
               this.changed();
            }, null);
            if (!on) this.para(ctx, "It's off, so Minecraft's own title screen shows. Turn it on to use everything in this tour.", x, y + chipH() + 6, w, MenuDraw.rgba(0xFFB45A, a));
         }
         case 1 -> {
            int h = this.chipFlow(ctx, MainMenuConfig.LAYOUTS, x, y, w, MainMenuConfig.layout, mx, my, a, i -> {
               MainMenuConfig.layout = i;
               this.preview.replay();
               this.changed();
            });
            this.para(ctx, MainMenuConfig.LAYOUT_DESCS[MainMenuConfig.layout], x, y + h + 8, w, fg(a * 0.85F));
         }
         case 2 -> {
            int cols = w >= 230 ? 7 : 6, gap = 3, tw = (w - gap * (cols - 1)) / cols, th = tw * 9 / 16;
            this.hoverBg = -1;
            for (int i = 0; i < MenuBackgrounds.CHOICES; i++) {
               int cx = x + i % cols * (tw + gap), cy = y + i / cols * (th + gap);
               boolean picked = MainMenuConfig.background == i, hov = GuiStyle.inRect(mx, my, cx, cy, tw, th);
               if (hov) this.hoverBg = i;
               ctx.enableScissor(cx, cy, cx + tw, cy + th);
               MenuBackgrounds.drawChoiceThumb(ctx, i, cx, cy, tw, th);
               ctx.disableScissor();
               if (i == MenuBackgrounds.RANDOM) GuiStyle.textCentered(ctx, tr, "?", cx + tw / 2, cy + th / 2 - 4, 0xFFFFFFFF);
               if (i == MenuBackgrounds.YOUR_IMAGES && MenuBackgrounds.userImages().isEmpty()) GuiStyle.textCentered(ctx, tr, "+", cx + tw / 2, cy + th / 2 - 4, 0xFFFFFFFF);
               if (picked) {
                  GuiStyle.roundedOutline(ctx, cx - 1, cy - 1, tw + 2, th + 2, 3, MenuDraw.rgba(acc, a));
                  GuiStyle.roundedOutline(ctx, cx - 2, cy - 2, tw + 4, th + 4, 4, MenuDraw.rgba(acc, a * 0.6F));
               } else {
                  GuiStyle.roundedOutline(ctx, cx - 1, cy - 1, tw + 2, th + 2, 3, MenuDraw.rgba(0xFFFFFF, (hov ? 0.6F : 0.15F) * a));
               }
               final int idx = i;
               this.hits.add(new Hit(cx, cy, tw, th, () -> {
                  MainMenuConfig.background = idx;
                  if (idx == MenuBackgrounds.RANDOM) MenuBackgrounds.onTitleOpened();
                  this.changed();
               }, null));
            }
            int rows = (MenuBackgrounds.CHOICES + cols - 1) / cols;
            int show = this.hoverBg >= 0 ? this.hoverBg : MainMenuConfig.background;
            GuiStyle.text(ctx, tr, MenuBackgrounds.CHOICE_NAMES[show], x, y + rows * (th + gap) + 4, MenuDraw.rgba(this.hoverBg >= 0 ? 0xFFFFFF : acc, a));
         }
         case 3 -> {
            int cx = x;
            cx += this.chip(ctx, "+ Upload Files", cx, y, false, mx, my, a, MenuBackgrounds::upload, null) + 4;
            this.chip(ctx, "Open Folder", cx, y, false, mx, my, a, MenuBackgrounds::openFolder, null);
            List<Path> imgs = MenuBackgrounds.userImages();
            int ty = y + chipH() + 6;
            int cols = 4, gap = 4, tw = (w - gap * (cols - 1)) / cols, th = tw * 9 / 16;
            int n = Math.min(imgs.size(), cols * 2);
            for (int i = 0; i < n; i++) {
               Path p = imgs.get(i);
               int ix = x + i % cols * (tw + gap), iy = ty + i / cols * (th + gap);
               boolean picked = MainMenuConfig.background == MenuBackgrounds.YOUR_IMAGES && p.getFileName().toString().equals(MainMenuConfig.imageName);
               boolean hov = GuiStyle.inRect(mx, my, ix, iy, tw, th);
               ctx.enableScissor(ix, iy, ix + tw, iy + th);
               if (!MenuBackgrounds.drawUserThumb(ctx, p, ix, iy, tw, th)) {
                  ctx.fill(ix, iy, ix + tw, iy + th, 0xFF15171F);
                  GuiStyle.textCentered(ctx, tr, MenuBackgrounds.isVideo(p) ? "VIDEO" : "...", ix + tw / 2, iy + th / 2 - 4, muted(a));
               }
               ctx.disableScissor();
               GuiStyle.roundedOutline(ctx, ix - 1, iy - 1, tw + 2, th + 2, 3, picked ? MenuDraw.rgba(acc, a) : MenuDraw.rgba(0xFFFFFF, (hov ? 0.6F : 0.15F) * a));
               this.hits.add(new Hit(ix, iy, tw, th, () -> {
                  MenuBackgrounds.selectImage(p.getFileName().toString());
                  this.changed();
               }, null));
            }
            int rows = (n + cols - 1) / cols;
            int sy = ty + rows * (th + gap) + (n > 0 ? 2 : 0);
            String st = MenuBackgrounds.status;
            if (st == null || st.isEmpty()) {
               st = imgs.isEmpty() ? "No pictures yet." : imgs.size() > n ? (imgs.size() - n) + " more in the full editor." : "Click a picture to use it.";
            }
            this.para(ctx, st, x, sy, w, fg(a * 0.8F));
         }
         case 4 -> {
            int ry = y;
            ry += this.cycleChip(ctx, "Accent", MainMenuConfig.ACCENT_MODES, MainMenuConfig.accentMode, v -> MainMenuConfig.accentMode = v, x, ry, mx, my, a);
            ry += this.cycleChip(ctx, "Hover", MainMenuConfig.HOVERS, MainMenuConfig.hoverStyle, v -> MainMenuConfig.hoverStyle = v, x, ry, mx, my, a);
            ry += this.cycleChip(ctx, "Intro", MainMenuConfig.INTROS, MainMenuConfig.intro, v -> {
               MainMenuConfig.intro = v;
               this.preview.replay();
            }, x, ry, mx, my, a);
            ry += this.cycleChip(ctx, "Particles", MainMenuConfig.PARTICLES, MainMenuConfig.particles, v -> MainMenuConfig.particles = v, x, ry, mx, my, a);
            ry += this.cycleChip(ctx, "Motion", MainMenuConfig.MOTIONS, MainMenuConfig.motion, v -> MainMenuConfig.motion = v, x, ry, mx, my, a);
            this.cycleChip(ctx, "Labels", MainMenuConfig.LABELS, MainMenuConfig.labels, v -> MainMenuConfig.labels = v, x, ry, mx, my, a);
         }
         default -> {
            int cx = x;
            cx += this.chip(ctx, "Open Full Editor", cx, y, true, mx, my, a, () -> {
               MainMenuConfig.tutorialSeen = true;
               MainMenuConfig.save();
               this.client.setScreen(new MainMenuSettingsScreen(this.parent));
            }, null) + 4;
            this.chip(ctx, "Full Screen Preview", cx, y, false, mx, my, a, () -> MenuPreview.openFull(this), null);
         }
      }
   }

   /** "Name: Value" chip that steps through opts; returns the height used. */
   private int cycleChip(DrawContext ctx, String name, String[] opts, int cur, java.util.function.IntConsumer set, int x, int y, int mx, int my, float a) {
      int n = opts.length;
      this.chip(ctx, name + ": " + opts[Math.floorMod(cur, n)], x, y, false, mx, my, a, () -> {
         set.accept(Math.floorMod(cur + 1, n));
         this.changed();
      }, () -> {
         set.accept(Math.floorMod(cur - 1, n));
         this.changed();
      });
      return chipH() + 4;
   }

   // ---------------------------------------------------------------- input

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      int r = this.preview.click();
      if (r == 1) return true;
      if (r == 2) {
         MenuPreview.openFull(this);
         return true;
      }
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (!h.in(click.x(), click.y())) continue;
         Runnable run = click.button() == 1 && h.right != null ? h.right : h.left;
         if (run != null) {
            this.sound();
            run.run();
         }
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int k = input.key();
      if (k == 262 || k == 257 || k == 335) {
         if (this.step == STEPS - 1) this.finish();
         else this.go(this.step + 1);
         return true;
      }
      if (k == 263) {
         this.go(this.step - 1);
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }
}
