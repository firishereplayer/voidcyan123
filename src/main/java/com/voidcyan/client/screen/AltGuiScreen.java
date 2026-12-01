package com.voidcyan.client.screen;

import com.voidcyan.client.ModuleDescriptions;
import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * Shared base of the Cards and Standard Client GUIs: the module list, search, the pages / GUI type menus, the
 * Customize panel, UI scale and click handling. A GUI only draws itself in {@link #drawGui} and lists its options.
 * Everything is drawn with plain rounded shapes: no ornaments.
 */
public abstract class AltGuiScreen extends Screen {
   protected record Row(String label, String desc, String category, int cat, Runnable click, BooleanSupplier on, Runnable settings) {
   }

   // ---- Customize panel option kinds ----
   protected interface Opt {
   }

   protected record Head(String name) implements Opt {
   }

   protected record Slide(String name, int min, int max, int step, String unit, IntSupplier get, IntConsumer set) implements Opt {
   }

   protected record Tog(String name, BooleanSupplier get, Runnable flip) implements Opt {
   }

   protected record Pick(String name, String[] choices, IntSupplier get, IntConsumer set) implements Opt {
   }

   /** Color. With auto set, the value -1 means "follow the look" and shows the color auto gives. */
   protected record Col(String name, IntSupplier get, IntConsumer set, IntSupplier auto) implements Opt {
      Col(String name, IntSupplier get, IntConsumer set) {
         this(name, get, set, null);
      }
   }

   protected record Act(String name, Runnable run) implements Opt {
   }

   /** A short text you type (the name in the corner, ...). */
   protected record Txt(String name, int max, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set) implements Opt {
   }

   private record Zone(int x, int y, int w, int h, Runnable left, Runnable right, DoubleConsumer drag) {
   }

   protected static final String[] CATS = {"All", "Combat", "Items", "World", "HUD", "Player"};
   private static final int[] CAT_ICONS = {0, 1, 2, 3, 4, 5};
   static final String[] PAGES = {"Screenshots", "Backgrounds", "Settings", "Friends", "Config", "Stats", "Extras", "Cosmetics", "Edit HUD", "Customize"};
   /** Remembered while the game runs, so coming back from a settings screen lands where you were. */
   protected static int savedCategory = 0;

   protected final List<Row> all = new ArrayList<>();
   protected int category = savedCategory;
   protected String search = "";
   protected boolean searchFocused = false;
   /** Frame time in seconds, already multiplied by the GUI's animation speed. */
   protected float dt = 0.0F;
   /** 0..1 while the GUI opens. */
   protected float open = 0.0F;
   /** Screen size and mouse in the GUI's own (UI scaled) coordinates. The mouse is far away while a menu covers the GUI. */
   protected int vw, vh, mx, my;
   private int rawMx, rawMy;
   private long lastFrame = 0L, openedAt = 0L;
   private float scale = 1.0F;
   private final Map<String, Float> anims = new HashMap<>();
   private List<Row> visibleCache;
   private final List<Zone> zones = new ArrayList<>();
   private int clipX, clipY, clipW = -1, clipH;
   private Zone dragging;
   private boolean dirty = false;
   private final GuiParticles particles = new GuiParticles();

   // Popup menu state (the look itself is changed in Settings > Customizability)
   private final Map<String, List<String>> wrapCache = new HashMap<>();
   private String[] menuItems;
   private IntConsumer menuPick;
   private int menuX, menuY, menuW, menuSel;

   protected AltGuiScreen() {
      super(Text.literal("VoidCyan"));
   }

   // ---- What a GUI provides ----
   protected abstract String guiName();

   protected abstract int uiScale();

   protected abstract int animSpeed();

   /** Accent, surface and text colors as RGB. */
   protected abstract int accent();

   protected abstract int surface();

   protected abstract int textRgb();

   /** ARGB laid over the game behind the GUI. */
   protected abstract int backdrop();

   protected abstract void drawGui(DrawContext c);

   protected abstract List<Opt> options();

   protected abstract String[] presets();

   protected abstract void applyPreset(int i);

   protected abstract void resetLook();

   /** Category or search changed. */
   protected void onListChanged() {
   }

   protected boolean onKey(int key) {
      return false;
   }

   protected void onScroll(double amount) {
   }

   /** The classic window opened from this GUI is tinted towards this color. */
   public int hostTint() {
      return this.surface();
   }

   // ---- Look of the shared pieces (buttons in the bar, search box); -1 = automatic ----
   protected int chipRadius() {
      return 99;
   }

   protected int chipColor() {
      return -1;
   }

   protected int chipTextColor() {
      return -1;
   }

   protected int searchColor() {
      return -1;
   }

   protected boolean buttonLabels() {
      return true;
   }

   /** Share code of this GUI's look, and applying one (false when the text is not a code for this GUI). */
   protected abstract String lookCode();

   protected abstract boolean applyLookCode(String code);

   /** Random colors for "Randomize" (the sliders and switches are shuffled by the base). */
   protected abstract void randomPalette(java.util.Random r);

   /** Options "Randomize" leaves alone, by name. */
   protected java.util.Set<String> randomSkip() {
      return java.util.Set.of();
   }

   /** Bottom color (ARGB) of the backdrop; the same as backdrop() for one flat color. */
   protected int backdropBottom() {
      return this.backdrop();
   }

   protected static int hsb(float h, float s, float b) {
      return java.awt.Color.HSBtoRGB(h - (float)Math.floor(h), MathHelper.clamp(s, 0.0F, 1.0F), MathHelper.clamp(b, 0.0F, 1.0F)) & 0xFFFFFF;
   }

   /** A custom color, or the fallback when it is -1 (automatic). */
   protected static int or(int custom, int fallback) {
      return custom < 0 ? fallback & 0xFFFFFF : custom & 0xFFFFFF;
   }

   /** Width the GUI lays itself out in. */
   protected int viewW() {
      return this.vw;
   }

   /** Puts every slider and choice back inside its range (after loading, pasting a code or randomizing). */
   protected void sanitize() {
      sanitizeOptions(this.options());
   }

   static void sanitizeOptions(List<Opt> opts) {
      for (Opt o : opts) {
         if (o instanceof Slide s) {
            int v = s.get().getAsInt(), c = Math.max(s.min(), Math.min(s.max(), v));
            if (c != v) s.set().accept(c);
         } else if (o instanceof Pick p) {
            int v = p.get().getAsInt(), c = Math.max(0, Math.min(p.choices().length - 1, v));
            if (c != v) p.set().accept(c);
         }
      }
   }

   /** Sliders moved a little from where they are, some choices picked again, some switches flipped. */
   static void randomizeOptions(List<Opt> opts, java.util.Set<String> skip, java.util.Random r) {
      for (Opt o : opts) {
         if (o instanceof Slide s && !skip.contains(s.name())) {
            int range = s.max() - s.min();
            int v = s.get().getAsInt() + (int)Math.round(r.nextGaussian() * range * 0.18);
            v = s.min() + Math.round((v - s.min()) / (float)Math.max(1, s.step())) * Math.max(1, s.step());
            s.set().accept(Math.max(s.min(), Math.min(s.max(), v)));
         } else if (o instanceof Pick p && !skip.contains(p.name())) {
            if (r.nextInt(100) < 45) p.set().accept(r.nextInt(p.choices().length));
         } else if (o instanceof Tog t && !skip.contains(t.name())) {
            if (r.nextInt(100) < 22) t.flip().run();
         }
      }
   }

   /** New random look: colors from randomPalette, sliders near their defaults, some switches flipped. */
   /** Used by Settings > Customizability. */
   void randomize() {
      java.util.Random r = new java.util.Random();
      int scale = this.uiScale();
      this.resetLook();
      randomizeOptions(this.options(), this.randomSkip(), r);
      this.randomPalette(r);
      this.restoreScale(scale);
      this.sanitize();
   }

   /** Randomize and presets keep the UI scale you picked. */
   protected void restoreScale(int scale) {
   }

   /** VoidCyanClient.guiType of this GUI. */
   protected int guiKind() {
      return 4;
   }

   /** Plays the opening animation again (the live preview's Replay). */
   void replayOpen() {
      this.openedAt = System.currentTimeMillis();
      this.particles.reset();
   }

   /** Particles, edge vignette and center glow behind the GUI. */
   protected record BackFx(int kind, int count, int speed, int size, int color, int opacity, int wind, int vignette, int glow) {
   }

   protected BackFx backFx() {
      return null;
   }

   /** This GUI's look, for the look editor. */
   LookEditor editor() {
      AltGuiScreen g = this;
      return new LookEditor() {
         public String name() {
            return g.guiName();
         }

         public int kind() {
            return g.guiKind();
         }

         public List<Opt> options() {
            return g.options();
         }

         public String[] presets() {
            return g.presets();
         }

         public void applyPreset(int i) {
            g.applyPreset(i);
            g.sanitize();
         }

         public void reset() {
            int scale = g.uiScale();
            g.resetLook();
            g.restoreScale(scale);
            g.sanitize();
         }

         public String code() {
            return g.lookCode();
         }

         public boolean applyCode(String code) {
            boolean ok = g.applyLookCode(code);
            if (ok) g.sanitize();
            return ok;
         }

         public void randomize() {
            g.randomize();
         }
      };
   }

   /** Word wraps to a pixel width, at most maxLines lines; the last line ends in "..." when text is left over. */
   protected List<String> wrapText(String s, int w, int maxLines) {
      String key = w + "|" + maxLines + "|" + s;
      List<String> hit = this.wrapCache.get(key);
      if (hit != null) return hit;
      if (this.wrapCache.size() > 600) this.wrapCache.clear();
      List<String> out = new ArrayList<>();
      String[] words = s.trim().split("\\s+");
      StringBuilder line = new StringBuilder();
      int i = 0;
      while (i < words.length && out.size() < maxLines) {
         String next = line.length() == 0 ? words[i] : line + " " + words[i];
         if (this.tw(next) <= w || line.length() == 0) {
            line.setLength(0);
            line.append(next);
            i++;
         } else if (out.size() == maxLines - 1) {
            break;
         } else {
            out.add(line.toString());
            line.setLength(0);
         }
      }
      if (line.length() > 0 && out.size() < maxLines) {
         String last = line.toString();
         if (i < words.length) last = this.fit(last + " " + words[i], w);
         else if (this.tw(last) > w) last = this.fit(last, w);
         out.add(last);
      }
      this.wrapCache.put(key, out);
      return out;
   }

   // ---- Modules ----
   @Override
   protected void init() {
      this.all.clear();
      // the full list of the default GUI, in its categories
      for (ClickGuiScreen.ExportedModule m : ClickGuiScreen.exportModules(this)) {
         int ci = 4;
         for (int i = 1; i < CATS.length; i++) if (CATS[i].equals(m.category())) ci = i;
         String d = m.description();
         if (d == null || d.isEmpty()) d = ModuleDescriptions.of(m.name());
         this.all.add(new Row(m.name(), d == null ? "" : d, CATS[ci], ci, m.toggle(), m.enabled(), m.openSettings()));
      }
      this.category = Math.max(0, Math.min(CATS.length - 1, this.category));
      this.visibleCache = null;
      this.sanitize();
   }

   protected boolean searching() {
      return !this.search.trim().isEmpty();
   }

   /** Modules of the open category, or every match while searching. */
   protected List<Row> visible() {
      if (this.visibleCache != null) return this.visibleCache;
      List<Row> out = new ArrayList<>();
      String q = this.search.trim();
      String ql = q.toLowerCase(Locale.ROOT);
      for (Row r : this.all) {
         if (q.isEmpty() ? this.category == 0 || r.cat() == this.category
            : ModuleDescriptions.matches(r.label(), q) || r.label().toLowerCase(Locale.ROOT).contains(ql)) out.add(r);
      }
      return this.visibleCache = out;
   }

   protected int countIn(int cat, boolean onOnly) {
      int n = 0;
      for (Row r : this.all) {
         if ((cat == 0 || r.cat() == cat) && (!onOnly || r.on().getAsBoolean())) n++;
      }
      return n;
   }

   protected void toggle(Row r) {
      if (VoidCyanClient.isSafeModeBlocked(r.label()) && !r.on().getAsBoolean()) {
         VoidCyanClient.showSafeModeBlockedNotification(r.label());
         return;
      }
      r.click().run();
      com.voidcyan.client.module.IslandHud.moduleToggled(r.label(), r.on().getAsBoolean());
      VoidCyanClient.saveConfig();
   }

   protected void settings(Row r) {
      if (r.settings() != null) r.settings().run();
   }

   protected void setCategory(int i) {
      this.category = savedCategory = Math.max(0, Math.min(CATS.length - 1, i));
      this.search = "";
      this.searchFocused = false;
      this.visibleCache = null;
      this.onListChanged();
   }

   // ---- Animation ----
   protected static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   protected float approach(float cur, float target, float rate) {
      float v = cur + (target - cur) * (1.0F - (float)Math.exp(-rate * this.dt));
      return Math.abs(target - v) < 0.002F ? target : v;
   }

   /** Animated value remembered under a key (hover, toggle state, ...). */
   protected float anim(String key, float target, float rate) {
      Float cur = this.anims.get(key);
      float v = cur == null ? target : this.approach(cur, target, rate);
      this.anims.put(key, v);
      return v;
   }

   // ---- Click zones (registered while drawing; the last one drawn wins) ----
   protected void clip(int x, int y, int w, int h) {
      this.clipX = x;
      this.clipY = y;
      this.clipW = Math.max(0, w);
      this.clipH = Math.max(0, h);
   }

   protected void unclip() {
      this.clipW = -1;
   }

   private void addZone(int x, int y, int w, int h, Runnable left, Runnable right, DoubleConsumer drag) {
      if (this.clipW >= 0 && drag == null) {
         int x2 = Math.min(x + w, this.clipX + this.clipW), y2 = Math.min(y + h, this.clipY + this.clipH);
         x = Math.max(x, this.clipX);
         y = Math.max(y, this.clipY);
         w = x2 - x;
         h = y2 - y;
      } else if (this.clipW >= 0) {
         int y2 = Math.min(y + h, this.clipY + this.clipH);
         y = Math.max(y, this.clipY);
         h = y2 - y;
      }
      if (w > 0 && h > 0) this.zones.add(new Zone(x, y, w, h, left, right, drag));
   }

   protected void zone(int x, int y, int w, int h, Runnable left, Runnable right) {
      this.addZone(x, y, w, h, left, right, null);
   }

   protected void zone(int x, int y, int w, int h, Runnable left) {
      this.addZone(x, y, w, h, left, null, null);
   }

   protected boolean hover(int x, int y, int w, int h) {
      if (this.mx < x || this.mx >= x + w || this.my < y || this.my >= y + h) return false;
      return this.clipW < 0 || this.mx >= this.clipX && this.mx < this.clipX + this.clipW && this.my >= this.clipY && this.my < this.clipY + this.clipH;
   }

   // ---- Drawing helpers ----
   protected static int a(int rgb, float alpha) {
      return MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
   }

   protected static int mix(int rgbA, int rgbB, float t) {
      return GuiStyle.blend(rgbA, rgbB, t) & 0xFFFFFF;
   }

   /** Perceived brightness, 0 to 255. */
   protected static int luma(int rgb) {
      return ((rgb >> 16 & 0xFF) * 299 + (rgb >> 8 & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
   }

   /** Black or white, whichever reads on the color. */
   protected static int contrast(int rgb) {
      return luma(rgb) > 150 ? 0x101216 : 0xFFFFFF;
   }

   /** The accent as the track of a switch that is on: very light ones (like bright cyan) are deepened so a white knob reads on them. */
   protected static int onTrack(int rgb) {
      int l = luma(rgb);
      return l <= 140 ? rgb & 0xFFFFFF : mix(rgb, 0x000000, Math.min(0.35F, (l - 140) / (float)l));
   }

   protected int tw(String s) {
      return this.textRenderer.getWidth(s);
   }

   protected void text(DrawContext c, String s, int x, int y, int argb) {
      if ((argb >>> 24) < 5 || s.isEmpty()) return;
      c.drawText(this.textRenderer, s, x, y, argb, false);
   }

   protected void textC(DrawContext c, String s, int cx, int y, int argb) {
      this.text(c, s, cx - this.tw(s) / 2, y, argb);
   }

   protected void textS(DrawContext c, String s, float x, float y, float sc, int argb) {
      if ((argb >>> 24) < 5 || s.isEmpty()) return;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(sc, sc);
      c.drawText(this.textRenderer, s, 0, 0, argb, false);
      c.getMatrices().popMatrix();
   }

   /** Shortens a string to a pixel width. */
   protected String fit(String s, int w) {
      if (this.tw(s) <= w) return s;
      return this.textRenderer.trimToWidth(s, Math.max(0, w - this.tw("..."))) + "...";
   }

   protected void icon(DrawContext c, int id, int x, int y, int size, int argb) {
      if ((argb >>> 24) >= 5) VcIcons.draw(c, id, x, y, size, argb);
   }

   protected void catIcon(DrawContext c, int cat, int x, int y, int size, int argb) {
      if ((argb >>> 24) >= 5) GuiStyle.categoryIcon(c, CAT_ICONS[Math.max(0, Math.min(CAT_ICONS.length - 1, cat))], x, y, size, argb);
   }

   private static final String[][] ICON_WORDS = {
      {"fps", "cps", "ping", "counter", "stats", "tps", "memory", "speed"}, {"sound", "music", "audio", "volume"},
      {"coord", "compass", "minimap", "waypoint", "direction"}, {"zoom", "camera", "freelook", "perspective", "screenshot", "replay"},
      {"chat", "message", "name", "tag", "text"}, {"item", "inventory", "armor", "hotbar", "tooltip", "durability"},
      {"sky", "weather", "fog", "time", "cloud", "rain"}, {"particle", "effect", "shader", "glow", "trail", "aura", "kill", "blur", "crit"},
      {"fullbright", "bright", "light", "gamma"}, {"hit", "totem", "damage", "health", "shield", "combat", "reach", "target"},
      {"cosmetic", "emote", "cape", "skin", "hat", "wing"}, {"crosshair", "gui", "hud", "scoreboard", "bossbar", "title"},
      {"optimi", "perf", "boost", "fast"}, {"keystroke", "key", "mouse", "click", "sprint", "toggle"}};
   private static final int[] ICON_FOR = {VcIcons.GAUGE, VcIcons.SPEAKER, VcIcons.CUBE_AXES, VcIcons.CAMERA, VcIcons.NOTES, VcIcons.BOXES,
      VcIcons.CLOUDS, VcIcons.SPARKLE, VcIcons.BOLT, VcIcons.SHIELD, VcIcons.SHIRT, VcIcons.MONITOR, VcIcons.CHIP, VcIcons.CALC};

   /** An icon that fits the module's name; the category icon when no word matches. */
   protected void moduleIcon(DrawContext c, Row r, int x, int y, int size, int argb) {
      if ((argb >>> 24) < 5) return;
      String n = r.label().toLowerCase(java.util.Locale.ROOT);
      for (int i = 0; i < ICON_WORDS.length; i++) {
         for (String w : ICON_WORDS[i]) {
            if (n.contains(w)) {
               VcIcons.draw(c, ICON_FOR[i], x, y, size, argb);
               return;
            }
         }
      }
      this.catIcon(c, r.cat(), x, y, size, argb);
   }

   /** Width of a toggle at 100 %: 0 switch, 1 ON / OFF button, 2 checkbox, 3 radio, 4 square switch. */
   protected static int toggleW(int style) {
      return style == 1 ? 32 : style == 2 || style == 3 ? 14 : 26;
   }

   protected static int toggleW(int style, int scalePct) {
      return Math.round(toggleW(style) * scalePct / 100.0F);
   }

   /** Toggle, 14 tall, in the GUI's own colors. t is the animated state. */
   protected void drawToggle(DrawContext c, int style, int x, int y, float t, float alpha) {
      this.drawToggle(c, style, x, y, t, alpha, 100, -1, -1, -1);
   }

   /** Toggle at a scale in percent (14 tall at 100) with its own on / off / knob colors, -1 = automatic. */
   protected void drawToggle(DrawContext c, int style, float x, float y, float t, float alpha, int scalePct, int onRgb, int offRgb, int knobRgb) {
      int surf = this.surface(), txt = this.textRgb();
      int acc = or(onRgb, this.accent());
      boolean scaled = scalePct != 100;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      if (scaled) c.getMatrices().scale(scalePct / 100.0F, scalePct / 100.0F);
      if (style == 1) {
         Round.rect(c, 0, 0, 32, 14, 4, a(mix(or(offRgb, mix(surf, txt, 0.14F)), acc, t), alpha));
         String s = t > 0.5F ? "ON" : "OFF";
         this.textC(c, s, 16, 3, a(t > 0.5F ? or(knobRgb, contrast(acc)) : mix(surf, txt, 0.7F), alpha));
      } else if (style == 2 || style == 3) {
         int r = style == 3 ? 7 : 4;
         Round.rect(c, 0, 0, 14, 14, r, a(or(offRgb, mix(surf, txt, 0.16F)), alpha));
         Round.outline(c, 0, 0, 14, 14, r, a(mix(mix(surf, txt, 0.4F), acc, t), alpha));
         if (style == 3) Round.circle(c, 3, 3, 8, a(acc, alpha * t));
         else Round.rect(c, 3, 3, 8, 8, 2, a(acc, alpha * t));
      } else {
         int on = onRgb >= 0 ? onRgb & 0xFFFFFF : onTrack(acc);
         int track = a(mix(or(offRgb, mix(surf, txt, 0.16F)), on, t), alpha);
         // A white knob when on; when off a soft one in the text color (white on light themes)
         int idleKnob = luma(surf) > 150 ? 0xFFFFFF : mix(surf, txt, 0.7F);
         int knob = a(knobRgb >= 0 ? knobRgb & 0xFFFFFF : mix(idleKnob, 0xFFFFFF, t), alpha);
         int kx = 2 + Math.round(12.0F * t);
         if (style == 4) {
            Round.rect(c, 0, 0, 26, 14, 3, track);
            Round.rect(c, kx, 2, 10, 10, 2, knob);
         } else {
            Round.pill(c, 0, 0, 26, 14, track);
            Round.circle(c, kx, 2, 10, knob);
         }
      }
      c.getMatrices().popMatrix();
   }

   protected int chipW(String label, int iconId) {
      if (label.isEmpty() && iconId >= 0) return 25;
      return this.tw(label) + 16 + (iconId >= 0 ? 13 : 0);
   }

   /** Button of the bar (a pill unless the GUI picks a corner radius). Returns its width. */
   protected int chip(DrawContext c, int x, int y, int h, String label, int iconId, boolean active, Runnable left) {
      int w = this.chipW(label, iconId);
      float hv = this.anim("chip:" + label + iconId + ":" + x + ":" + y, this.hover(x, y, w, h) ? 1.0F : 0.0F, 18.0F);
      int surf = this.surface(), txt = this.textRgb(), acc = this.accent();
      int base = this.chipColor() < 0 ? mix(surf, txt, 0.07F + 0.06F * hv) : mix(this.chipColor() & 0xFFFFFF, txt, 0.1F * hv);
      Round.rect(c, x, y, w, h, Math.max(0, Math.min(h / 2, this.chipRadius())), a(active ? acc : base, this.open));
      int idle = this.chipTextColor() < 0 ? mix(surf, txt, 0.72F + 0.28F * hv) : this.chipTextColor() & 0xFFFFFF;
      int col = a(active ? contrast(acc) : idle, this.open);
      int tx = x + 8;
      if (iconId >= 0) {
         this.icon(c, iconId, tx, y + (h - 9) / 2, 9, col);
         tx += 13;
      }
      this.text(c, label, tx, y + (h - 8) / 2, col);
      this.zone(x, y, w, h, left);
      return w;
   }

   /** Search box: click or just start typing. */
   protected void searchField(DrawContext c, int x, int y, int w, int h) {
      int surf = this.surface(), txt = this.textRgb();
      boolean hv = this.hover(x, y, w, h);
      int sr = Math.max(0, Math.min(h / 2, this.chipRadius()));
      float lift = hv || this.searchFocused ? 0.11F : 0.07F;
      int fill = this.searchColor() < 0 ? mix(surf, txt, lift) : mix(this.searchColor() & 0xFFFFFF, txt, lift - 0.07F);
      Round.rect(c, x, y, w, h, sr, a(fill, this.open));
      if (this.searchFocused) Round.outline(c, x, y, w, h, sr, a(mix(surf, txt, 0.3F), this.open));
      this.icon(c, VcIcons.SEARCH, x + 7, y + (h - 9) / 2, 9, a(mix(surf, txt, this.searchFocused ? 0.75F : 0.5F), this.open));
      int ty = y + (h - 8) / 2;
      if (this.search.isEmpty() && !this.searchFocused) {
         this.text(c, this.fit("Search modules", w - 28), x + 21, ty, a(mix(surf, txt, 0.45F), this.open));
      } else {
         String shown = this.search;
         while (!shown.isEmpty() && this.tw(shown) > w - 34) shown = shown.substring(1);
         this.text(c, shown + (this.searchFocused && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : ""), x + 21, ty, a(txt, this.open));
      }
      this.zone(x, y, w, h, () -> this.searchFocused = true);
   }

   /** Pages and GUI type buttons, right aligned. Returns the x where they start. */
   protected int barButtons(DrawContext c, int right, int y, int h) {
      boolean labels = this.buttonLabels();
      String type = labels ? GuiTypeDropdown.TYPES[Math.max(0, Math.min(GuiTypeDropdown.TYPES.length - 1, VoidCyanClient.guiType))] : "";
      String pages = labels ? "Pages" : "";
      int x = right + 5;
      int tx = x -= this.chipW(type, VcIcons.WINDOW) + 5;
      this.chip(c, tx, y, h, type, VcIcons.WINDOW, false, () -> this.openMenu(tx, y + h + 4, 110, GuiTypeDropdown.TYPES, VoidCyanClient.guiType, i -> {
         if (i == VoidCyanClient.guiType) return;
         VoidCyanClient.guiType = i;
         VoidCyanClient.saveConfig();
         VoidCyanClient.openMainGui(this.client, null);
      }));
      int px = x -= this.chipW(pages, VcIcons.BOXES) + 5;
      this.chip(c, px, y, h, pages, VcIcons.BOXES, false, () -> this.openMenu(px, y + h + 4, 110, PAGES, -1, this::openPage));
      return x;
   }

   /** Screenshots, Backgrounds, Settings, Friends, Config, Stats, Extras, Cosmetics (the classic window on that tab), Edit HUD. */
   protected void openPage(int i) {
      if (i == 9) {
         this.client.setScreen(new LookEditorScreen(this, this.editor()));
      } else if (i == 8) {
         this.client.setScreen(new EditHudScreen(this));
      } else if (i >= 0 && i < 8) {
         ClickGuiScreen.startTab = i + 1;
         this.client.setScreen(new ClickGuiScreen(this));
      }
   }

   protected void openMenu(int x, int y, int w, String[] items, int selected, IntConsumer pick) {
      this.menuItems = items;
      this.menuPick = pick;
      this.menuX = x;
      this.menuY = y;
      this.menuW = w;
      this.menuSel = selected;
   }

   // ---- Render ----
   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      // The GUI draws its own backdrop (no vanilla blur); from the title screen the menu's scene sits behind it
      com.voidcyan.client.menu.MainMenu.drawBehindGui(context, () -> this.renderPanoramaBackground(context, deltaTicks));
   }

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float deltaTicks) {
      long now = System.currentTimeMillis();
      float speed = MathHelper.clamp(this.animSpeed() / 100.0F, 0.25F, 3.0F);
      float rawDt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
      this.dt = rawDt * speed;
      this.lastFrame = now;
      if (this.openedAt == 0L) this.openedAt = now;
      this.open = ease((now - this.openedAt) / 260.0F * speed);
      this.scale = MathHelper.clamp(this.uiScale() / 100.0F, 0.6F, 1.6F);
      this.vw = MathHelper.ceil(this.width / this.scale);
      this.vh = MathHelper.ceil(this.height / this.scale);
      this.rawMx = (int)(mouseX / this.scale);
      this.rawMy = (int)(mouseY / this.scale);
      this.visibleCache = null;
      this.zones.clear();
      this.clipW = -1;

      int back = this.backdrop(), back2 = this.backdropBottom();
      if (back2 == back) c.fill(0, 0, this.width, this.height, a(back, (back >>> 24) / 255.0F * this.open));
      else c.fillGradient(0, 0, this.width, this.height, a(back, (back >>> 24) / 255.0F * this.open), a(back2, (back2 >>> 24) / 255.0F * this.open));
      BackFx fx = this.backFx();
      if (fx != null) {
         int acc = this.accent();
         if (fx.glow() > 0) GuiParticles.glow(c, this.width / 2.0F, this.height / 2.0F, Math.max(this.width, this.height) * 0.55F, a(acc, fx.glow() / 100.0F * this.open));
         if (fx.vignette() > 0) GuiParticles.vignette(c, this.width, this.height, fx.vignette(), this.open);
         if (fx.kind() > 0) {
            this.particles.draw(c, this.width, this.height, rawDt, fx.kind(), fx.count(), fx.speed(), fx.size(), fx.color(), fx.opacity(), fx.wind(), acc, this.open);
         }
      }
      c.getMatrices().pushMatrix();
      c.getMatrices().scale(this.scale, this.scale);
      boolean covered = this.menuItems != null;
      this.mx = covered ? -9999 : this.rawMx;
      this.my = covered ? -9999 : this.rawMy;
      this.drawGui(c);
      this.clipW = -1;
      this.mx = this.rawMx;
      this.my = this.rawMy;
      this.drawMenu(c);
      c.getMatrices().popMatrix();
   }

   // ---- Popup menu (pages, GUI type) ----
   private void drawMenu(DrawContext c) {
      if (this.menuItems == null) return;
      int surf = this.surface(), txt = this.textRgb(), acc = this.accent();
      Runnable shut = () -> this.menuItems = null;
      this.zone(0, 0, this.vw, this.vh, shut, shut);
      int n = this.menuItems.length, h = n * 18 + 8;
      int x = Math.max(4, Math.min(this.vw - this.menuW - 4, this.menuX));
      int y = Math.max(4, Math.min(this.vh - h - 4, this.menuY));
      Round.shadow(c, x, y, this.menuW, h, 8, 10, 0x66000000);
      Round.rect(c, x, y, this.menuW, h, 8, 0xFF000000 | mix(surf, txt, 0.06F));
      Round.outline(c, x, y, this.menuW, h, 8, a(txt, 0.12F));
      for (int i = 0; i < n; i++) {
         int ry = y + 4 + i * 18;
         boolean picked = i == this.menuSel;
         if (this.hover(x + 4, ry, this.menuW - 8, 18)) Round.rect(c, x + 4, ry, this.menuW - 8, 18, 5, 0xFF000000 | mix(surf, txt, 0.1F));
         this.text(c, this.menuItems[i], x + 12, ry + 5, 0xFF000000 | (picked ? txt : mix(surf, txt, 0.72F)));
         // The current one: a small dot on the right
         if (picked) Round.circle(c, x + this.menuW - 16, ry + 7, 4, 0xFF000000 | txt);
         int idx = i;
         this.zone(x + 4, ry, this.menuW - 8, 18, () -> {
            IntConsumer pick = this.menuPick;
            this.menuItems = null;
            pick.accept(idx);
         });
      }
   }

   // ---- Input ----
   private void drag(double x) {
      Zone z = this.dragging;
      z.drag().accept(MathHelper.clamp((x - z.x() - 5) / Math.max(1.0, z.w() - 10), 0.0, 1.0));
      this.dirty = true;
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double x = click.x() / this.scale, y = click.y() / this.scale;
      this.searchFocused = false;
      for (int i = this.zones.size() - 1; i >= 0; i--) {
         Zone z = this.zones.get(i);
         if (x < z.x() || x >= z.x() + z.w() || y < z.y() || y >= z.y() + z.h()) continue;
         if (z.drag() != null) {
            if (click.button() == 0) {
               this.dragging = z;
               this.drag(x);
            }
            return true;
         }
         Runnable r = click.button() == 0 ? z.left() : click.button() == 1 ? z.right() : null;
         if (r != null) r.run();
         return true;
      }
      return true;
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.dragging != null) this.drag(click.x() / this.scale);
      return true;
   }

   @Override
   public boolean mouseReleased(Click click) {
      this.dragging = null;
      this.flush();
      return true;
   }

   private void flush() {
      if (!this.dirty) return;
      this.dirty = false;
      VoidCyanClient.saveConfig();
   }

   @Override
   public void removed() {
      this.flush();
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      double amount = MathHelper.clamp(verticalAmount, -3.0, 3.0);
      if (this.menuItems != null) return true;
      this.onScroll(amount);
      return true;
   }

   @Override
   public boolean charTyped(CharInput input) {
      int cp = input.codepoint();
      if (cp < 32 || cp == 127 || this.menuItems != null) return true;
      // A space before any text is a key (the Deck uses it to switch the front card), not a search
      if (cp == 32 && this.search.isEmpty()) return true;
      // Typing anywhere starts a search
      this.searchFocused = true;
      if (this.search.length() < 24) {
         this.search += new String(Character.toChars(cp));
         this.visibleCache = null;
         this.onListChanged();
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (key == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
         this.searchFocused = true;
         return true;
      }
      if (key == GLFW.GLFW_KEY_ESCAPE) {
         if (this.menuItems != null) {
            this.menuItems = null;
         } else if (this.searchFocused || !this.search.isEmpty()) {
            this.search = "";
            this.searchFocused = false;
            this.visibleCache = null;
            this.onListChanged();
         } else {
            this.close();
         }
         return true;
      }
      if (key == GLFW.GLFW_KEY_BACKSPACE) {
         if (!this.search.isEmpty()) {
            this.search = this.search.substring(0, this.search.length() - 1);
            this.visibleCache = null;
            this.onListChanged();
         }
         return true;
      }
      if (this.menuItems == null && this.onKey(key)) return true;
      return super.keyPressed(input);
   }

   @Override
   public boolean shouldPause() {
      return false;
   }
}
