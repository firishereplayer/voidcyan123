package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.WaypointRenderer;
import com.voidcyan.client.module.WaypointShare;
import com.voidcyan.client.util.WaypointManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Waypoint manager: searchable list (sorted by distance) on the left, editor on the right.
 * Every clickable thing registers its rectangle while it's drawn, so clicks always match what's on screen.
 */
public class WaypointsScreen extends Screen {
   private static final int[] COLORS = new int[]{
      0xFFFFFF, 0xFF5555, 0xFFAA33, 0xFFE14D, 0x7CFF4D, 0x22C55E, 0x22D3EE, 0x3B82F6, 0xA855F7, 0xF472B6, 0x9CA3AF, 0x1A1A1A
   };
   private static final String[] DIMS = new String[]{"overworld", "the_nether", "the_end"};
   private static final int ROW_H = 30;
   private static final Pattern NUMBER = Pattern.compile("-?\\d+");

   private final Screen parent;

   // Layout
   private int winX, winY, winW, winH;
   private int listX, listY, listW, listH;
   private int edX, edY, edW, edH;

   // List
   private String search = "";
   private boolean onlyHere = false;
   private int listScroll = 0;
   private int listMax = 0;

   // Editor (editing == null means a new waypoint)
   private WaypointManager.Waypoint editing = null;
   private String name = "";
   private String xIn = "";
   private String yIn = "";
   private String zIn = "";
   private String dim = "overworld";
   private int color = 0x22D3EE;
   private String icon = "minecraft:compass";
   private int radius = 0;
   private int fillOpacity = 15;
   private int outlineOpacity = 100;
   private boolean showMarker = true;
   private boolean showDistance = true;
   private boolean showBeam = true;
   private boolean showBox = true;
   private boolean throughWalls = true;
   private int edScroll = 0;
   private int edMax = 0;

   private String focus = "";
   private long deleteArmedAt = 0L;
   private String status = "";
   private long statusAt = 0L;
   private ColorPickerModal colorModal;
   /** Settings view (shared display options) instead of the editor on the right. */
   private boolean settingsOpen = false;
   private int setScroll = 0;
   private int setMax = 0;

   // Click targets, rebuilt every frame
   private record Hit(int x, int y, int w, int h, Runnable action) {}

   private record Slider(int x, int y, int w, int min, int max, IntConsumer set) {}

   private final List<Hit> hits = new ArrayList<>();
   private final List<Slider> sliders = new ArrayList<>();
   private Slider dragging = null;
   private int clipTop = Integer.MIN_VALUE;
   private int clipBottom = Integer.MAX_VALUE;

   public WaypointsScreen(Screen parent) {
      super(Text.literal("Waypoints"));
      this.parent = parent;
      this.newWaypoint();
   }

   // ---- Form state -----------------------------------------------------------------

   private String currentDim() {
      return this.client != null && this.client.world != null ? this.client.world.getRegistryKey().getValue().getPath() : "overworld";
   }

   private void newWaypoint() {
      net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
      this.editing = null;
      this.settingsOpen = false;
      this.name = "";
      if (mc.player != null) {
         BlockPos p = mc.player.getBlockPos();
         this.xIn = String.valueOf(p.getX());
         this.yIn = String.valueOf(p.getY());
         this.zIn = String.valueOf(p.getZ());
      } else {
         this.xIn = "0";
         this.yIn = "64";
         this.zIn = "0";
      }
      this.dim = mc.world != null ? mc.world.getRegistryKey().getValue().getPath() : "overworld";
      this.color = COLORS[(WaypointManager.waypoints.size() + 6) % (COLORS.length - 1)];
      this.icon = "minecraft:compass";
      this.radius = 0;
      this.fillOpacity = 15;
      this.outlineOpacity = 100;
      this.showMarker = true;
      this.showDistance = true;
      this.showBeam = true;
      this.showBox = true;
      this.throughWalls = true;
      this.focus = "";
      this.deleteArmedAt = 0L;
      this.edScroll = 0;
   }

   private void load(WaypointManager.Waypoint wp) {
      this.editing = wp;
      this.settingsOpen = false;
      this.name = wp.name;
      this.xIn = String.valueOf(wp.x);
      this.yIn = String.valueOf(wp.y);
      this.zIn = String.valueOf(wp.z);
      this.dim = wp.dimension;
      this.color = wp.color & 0xFFFFFF;
      this.icon = wp.iconItem;
      this.radius = wp.radius;
      this.fillOpacity = wp.fillOpacity;
      this.outlineOpacity = wp.outlineOpacity;
      this.showMarker = wp.showLabel;
      this.showDistance = wp.showDistance;
      this.showBeam = wp.showBeam;
      this.showBox = wp.showBlockDisplay;
      this.throughWalls = wp.renderThroughWalls;
      this.focus = "";
      this.deleteArmedAt = 0L;
      this.edScroll = 0;
   }

   private static int parseInt(String s, int fallback) {
      try {
         return Integer.parseInt(s.trim());
      } catch (NumberFormatException e) {
         return fallback;
      }
   }

   private void save() {
      BlockPos here = this.client != null && this.client.player != null ? this.client.player.getBlockPos() : BlockPos.ORIGIN;
      String n = this.name.trim().isEmpty() ? "Waypoint " + (WaypointManager.waypoints.size() + (this.editing == null ? 1 : 0)) : this.name.trim();
      int x = parseInt(this.xIn, here.getX());
      int y = parseInt(this.yIn, here.getY());
      int z = parseInt(this.zIn, here.getZ());
      WaypointManager.Waypoint wp = this.editing;
      if (wp == null) {
         wp = new WaypointManager.Waypoint(n, x, y, z, this.dim, this.color, true, this.throughWalls, this.fillOpacity, this.outlineOpacity, this.showMarker, this.showBox, this.icon, this.radius);
         wp.showBeam = this.showBeam;
         wp.showDistance = this.showDistance;
         WaypointManager.addWaypoint(wp);
         this.flash("Created " + n);
      } else {
         wp.name = n;
         wp.x = x;
         wp.y = y;
         wp.z = z;
         wp.dimension = this.dim;
         wp.color = this.color;
         wp.iconItem = this.icon;
         wp.radius = this.radius;
         wp.fillOpacity = this.fillOpacity;
         wp.outlineOpacity = this.outlineOpacity;
         wp.showLabel = this.showMarker;
         wp.showDistance = this.showDistance;
         wp.showBeam = this.showBeam;
         wp.showBlockDisplay = this.showBox;
         wp.renderThroughWalls = this.throughWalls;
         WaypointManager.saveWaypoints();
         this.flash("Saved " + n);
      }
      // Waypoints you make here should show up, so switch the module on
      if (!VoidCyanClient.isWaypointsEnabled) {
         VoidCyanClient.isWaypointsEnabled = true;
         VoidCyanClient.saveConfig();
      }
      this.load(wp);
   }

   private void delete() {
      if (this.editing == null) return;
      if (System.currentTimeMillis() - this.deleteArmedAt > 3000L) {
         this.deleteArmedAt = System.currentTimeMillis();
         return;
      }
      String n = this.editing.name;
      WaypointManager.removeWaypoint(this.editing);
      this.newWaypoint();
      this.flash("Deleted " + n);
   }

   private void duplicate() {
      if (this.editing == null) return;
      this.editing = null;
      this.name = this.name + " copy";
      this.save();
   }

   private void flash(String s) {
      this.status = s;
      this.statusAt = System.currentTimeMillis();
   }

   private void useHere() {
      if (this.client == null || this.client.player == null) return;
      BlockPos p = this.client.player.getBlockPos();
      this.xIn = String.valueOf(p.getX());
      this.yIn = String.valueOf(p.getY());
      this.zIn = String.valueOf(p.getZ());
      this.dim = this.currentDim();
   }

   private void pasteCoords(String clip) {
      List<String> nums = new ArrayList<>();
      Matcher m = NUMBER.matcher(clip == null ? "" : clip);
      while (m.find() && nums.size() < 3) nums.add(m.group());
      if (nums.size() >= 3) {
         this.xIn = nums.get(0);
         this.yIn = nums.get(1);
         this.zIn = nums.get(2);
      } else if (nums.size() == 2) {
         this.xIn = nums.get(0);
         this.zIn = nums.get(1);
      } else {
         return;
      }
      this.flash("Pasted coordinates");
   }

   /** Converts the coordinates between the Overworld and the Nether (1 : 8) and switches the dimension. */
   private void convertDim() {
      int x = parseInt(this.xIn, 0);
      int z = parseInt(this.zIn, 0);
      if (this.dim.equals("overworld")) {
         this.xIn = String.valueOf(Math.floorDiv(x, 8));
         this.zIn = String.valueOf(Math.floorDiv(z, 8));
         this.dim = "the_nether";
      } else if (this.dim.equals("the_nether")) {
         this.xIn = String.valueOf(x * 8);
         this.zIn = String.valueOf(z * 8);
         this.dim = "overworld";
      }
   }

   // ---- Layout ---------------------------------------------------------------------

   private void layout() {
      this.winW = Math.min(this.width - 24, 780);
      this.winH = Math.min(this.height - 46, 470);
      this.winX = (this.width - this.winW) / 2;
      // At least 34px from the top so the corner watermark never covers the header
      this.winY = Math.max(34, (this.height - this.winH) / 2 + 6);
      this.winH = Math.min(this.winH, this.height - this.winY - 8);
      int pad = 10;
      int top = this.winY + 34;
      this.listW = MathHelper.clamp((int)(this.winW * 0.38), 150, 280);
      this.listX = this.winX + pad;
      this.listY = top;
      this.listH = this.winY + this.winH - pad - top;
      this.edX = this.listX + this.listW + pad;
      this.edY = top;
      this.edW = this.winX + this.winW - pad - this.edX;
      this.edH = this.listH;
   }

   @Override
   protected void init() {
      super.init();
      this.layout();
   }

   // ---- Drawing helpers ------------------------------------------------------------

   private int primary() {
      return VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
   }

   private void hit(int x, int y, int w, int h, Runnable action) {
      int top = Math.max(y, this.clipTop);
      int bottom = Math.min(y + h, this.clipBottom);
      if (bottom > top) this.hits.add(new Hit(x, top, w, bottom - top, action));
   }

   private boolean hover(int mx, int my, int x, int y, int w, int h) {
      return my >= this.clipTop && my <= this.clipBottom && GuiStyle.inRect(mx, my, x, y, w, h);
   }

   private void panel(DrawContext c, int x, int y, int w, int h) {
      GuiStyle.roundedBordered(c, x, y, w, h, 6, 0x40000000, 0x18FFFFFF);
   }

   /** Button styles: 0 normal, 1 primary, 2 danger. */
   private void button(DrawContext c, int mx, int my, String label, int x, int y, int w, int h, int style, Runnable action) {
      boolean hov = this.hover(mx, my, x, y, w, h);
      int bg;
      int fg = 0xFFFFFFFF;
      if (style == 1) {
         bg = (hov ? 0xFF : 0xD8) << 24 | GuiStyle.blend(this.primary(), 0xFFFFFF, hov ? 0.12F : 0.0F);
         // Dark text on bright theme colors, white on dark ones
         fg = luma(this.primary()) > 170 ? 0xFF15161C : 0xFFFFFFFF;
      } else if (style == 2) {
         bg = hov ? 0xE0C2333D : 0xA0862229;
      } else {
         bg = hov ? 0x40FFFFFF : 0x22FFFFFF;
      }
      GuiStyle.roundedBordered(c, x, y, w, h, 4, bg, style == 0 ? 0x22FFFFFF : bg);
      GuiStyle.textCentered(c, this.textRenderer, label, x + w / 2, y + (h - 8) / 2, fg);
      this.hit(x, y, w, h, action);
   }

   private static int luma(int rgb) {
      return ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10;
   }

   private void field(DrawContext c, int mx, int my, String id, String prefix, String value, String placeholder, int x, int y, int w, int h) {
      boolean focused = this.focus.equals(id);
      boolean hov = this.hover(mx, my, x, y, w, h);
      int border = focused ? 0xFF000000 | this.primary() : hov ? 0x50FFFFFF : 0x26FFFFFF;
      GuiStyle.roundedBordered(c, x, y, w, h, 4, 0x70000000, border);
      int tx = x + 6;
      if (!prefix.isEmpty()) {
         GuiStyle.text(c, this.textRenderer, prefix, tx, y + (h - 8) / 2, focused ? 0xFF000000 | this.primary() : 0xFF8A90A0);
         tx += this.textRenderer.getWidth(prefix) + 4;
      }
      int room = x + w - 5 - tx;
      String shown = value;
      while (!shown.isEmpty() && this.textRenderer.getWidth(shown) > room) shown = shown.substring(1);
      if (value.isEmpty() && !focused) {
         GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(placeholder, room), tx, y + (h - 8) / 2, 0xFF6B7080);
      } else {
         GuiStyle.text(c, this.textRenderer, shown, tx, y + (h - 8) / 2, 0xFFFFFFFF);
         if (focused && System.currentTimeMillis() / 500L % 2L == 0L) {
            int cx = tx + this.textRenderer.getWidth(shown);
            c.fill(cx, y + 4, cx + 1, y + h - 4, 0xFFFFFFFF);
         }
      }
      this.hit(x, y, w, h, () -> this.focus = id);
   }

   private void toggle(DrawContext c, int mx, int my, String label, int x, int y, int w, boolean on, Runnable flip) {
      boolean hov = this.hover(mx, my, x, y - 2, w, 14);
      GuiStyle.text(c, this.textRenderer, label, x, y + 1, hov ? 0xFFFFFFFF : 0xFFC8CDD8);
      GuiStyle.toggleSwitch(c, x + w - 22, y, 22, 11, on, on ? 1.0F : 0.0F, this.primary(), 1.0F);
      this.hit(x, y - 2, w, 14, flip);
   }

   private void slider(DrawContext c, int mx, int my, String label, String valueText, int x, int y, int w, int value, int min, int max, IntConsumer set) {
      GuiStyle.text(c, this.textRenderer, label, x, y, 0xFFC8CDD8);
      int vw = this.textRenderer.getWidth(valueText);
      GuiStyle.text(c, this.textRenderer, valueText, x + w - vw, y, 0xFF000000 | this.primary());
      int ty = y + 12;
      boolean hov = this.hover(mx, my, x, ty - 4, w, 14) || this.dragging != null && this.dragging.y == ty - 4;
      GuiStyle.slider(c, x + 3, ty, w - 6, (value - min) / (float)Math.max(1, max - min), this.primary(), 1.0F, hov);
      if (ty - 4 >= this.clipTop && ty + 10 <= this.clipBottom) this.sliders.add(new Slider(x + 3, ty - 4, w - 6, min, max, set));
   }

   // ---- Render ---------------------------------------------------------------------

   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      // Solid dim instead of blur: the HUD behind doesn't bleed through and it's cheaper
      context.fill(0, 0, this.width, this.height, 0xC8050508);
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      this.layout();
      this.hits.clear();
      this.sliders.clear();
      this.clipTop = Integer.MIN_VALUE;
      this.clipBottom = Integer.MAX_VALUE;
      if (this.dragging != null) this.drag(mouseX);
      super.render(context, mouseX, mouseY, deltaTicks);
      int mx = this.colorModal != null && this.colorModal.isOpen() ? -9999 : mouseX;
      int my = this.colorModal != null && this.colorModal.isOpen() ? -9999 : mouseY;

      GuiStyle.drawWindow(context, this.winX, this.winY, this.winW, this.winH, this.primary(), 1.0F);
      this.renderHeader(context, mx, my);
      this.renderList(context, mx, my);
      if (this.settingsOpen) {
         this.renderSettings(context, mx, my);
      } else {
         this.renderEditor(context, mx, my);
      }

      if (this.colorModal != null) {
         if (this.colorModal.isOpen()) {
            this.colorModal.render(context, mouseX, mouseY, this.width, this.height);
         } else {
            this.colorModal = null;
         }
      }
   }

   private void renderHeader(DrawContext c, int mx, int my) {
      int x = this.winX + 12;
      int y = this.winY + 9;
      GuiStyle.text(c, this.textRenderer, "Waypoints", x, y, 0xFF000000 | this.primary());
      String sub = WaypointManager.getCurrentServerLabel(this.client) + "  •  " + WaypointManager.waypoints.size() + " saved  •  "
         + WaypointManager.dimensionLabel(this.currentDim());
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(sub, this.winW / 2), x + this.textRenderer.getWidth("Waypoints") + 10, y, 0xFF7C8494);

      // Close button and the module switch (waypoints only draw in the world while it's on)
      int cx = this.winX + this.winW - 26;
      this.button(c, mx, my, "✕", cx, this.winY + 6, 18, 16, 0, () -> this.client.setScreen(this.parent));
      String lbl = "Show in world";
      int tw = this.textRenderer.getWidth(lbl);
      int tx = cx - 10 - 22 - 8 - tw;
      this.toggle(c, mx, my, lbl, tx, this.winY + 9, tw + 8 + 22, VoidCyanClient.isWaypointsEnabled, () -> {
         VoidCyanClient.isWaypointsEnabled = !VoidCyanClient.isWaypointsEnabled;
         VoidCyanClient.saveConfig();
      });
      // Settings: beams, highlight, markers... for every waypoint at once
      String set = "⚙ Settings";
      int setW = this.textRenderer.getWidth(set) + 14;
      this.button(c, mx, my, set, tx - 10 - setW, this.winY + 6, setW, 16, this.settingsOpen ? 1 : 0, () -> {
         this.settingsOpen = !this.settingsOpen;
         this.focus = "";
         this.setScroll = 0;
      });
      c.fill(this.winX + 10, this.winY + 26, this.winX + this.winW - 10, this.winY + 27, 0x18FFFFFF);
   }

   // ---- Settings view --------------------------------------------------------------

   private void section(DrawContext c, String title, int x, int y, int w) {
      GuiStyle.text(c, this.textRenderer, title, x, y, 0xFF000000 | this.primary());
      int tw = this.textRenderer.getWidth(title);
      c.fill(x + tw + 6, y + 4, x + w, y + 5, 0x16FFFFFF);
   }

   private void hint(DrawContext c, String text, int x, int y, int w) {
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(text, w), x, y, 0xFF6B7080);
   }

   /** Distance limit slider steps: 0 = never, then 100m steps up to 1km and 500m steps up to 10km. */
   private static final int[] MAX_DIST = {0, 100, 200, 300, 400, 500, 750, 1000, 1500, 2000, 2500, 3000, 4000, 5000, 7500, 10000};

   private static int distStep(int blocks) {
      int best = 0;
      for (int i = 0; i < MAX_DIST.length; i++) {
         if (Math.abs(MAX_DIST[i] - blocks) < Math.abs(MAX_DIST[best] - blocks)) best = i;
      }
      return best;
   }

   /** Dev visual test: open or close the settings view. */
   void uiTestSettings(boolean open) {
      if (!open && !WaypointManager.waypoints.isEmpty()) this.load(WaypointManager.waypoints.get(0));
      this.settingsOpen = open;
   }

   void uiTestScrollSettings() {
      this.setScroll = 9999;
   }

   private void setAllHere(boolean on) {
      String here = this.currentDim();
      int n = 0;
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (here.equals(wp.dimension) && wp.enabled != on) {
            wp.enabled = on;
            n++;
         }
      }
      WaypointManager.saveWaypoints();
      this.flash((on ? "Showing " : "Hid ") + n + " waypoint" + (n == 1 ? "" : "s"));
   }

   private void renderSettings(DrawContext c, int mx, int my) {
      int x = this.edX, y = this.edY, w = this.edW, h = this.edH;
      this.panel(c, x, y, w, h);
      int top = y + 6;
      int bottom = y + h - 6;
      c.enableScissor(x + 1, top, x + w - 1, bottom);
      this.clipTop = top;
      this.clipBottom = bottom;

      int px = x + 10;
      int pw = w - 20;
      int colW = (pw - 16) / 2;
      int c2 = px + colW + 16;
      int cy = top + 4 - this.setScroll;
      int start = cy;

      GuiStyle.text(c, this.textRenderer, "Waypoint settings", px, cy, 0xFFFFFFFF);
      String back = "◂ Back to editor";
      int bw = this.textRenderer.getWidth(back);
      boolean hovBack = this.hover(mx, my, px + pw - bw - 2, cy - 2, bw + 4, 12);
      GuiStyle.text(c, this.textRenderer, back, px + pw - bw, cy, hovBack ? 0xFFFFFFFF : 0xFF8A90A0);
      this.hit(px + pw - bw - 2, cy - 2, bw + 4, 12, () -> this.settingsOpen = false);
      cy += 12;
      this.hint(c, "Applies to every waypoint.", px, cy, pw);
      cy += 18;

      // Live preview of the HUD marker with the current settings
      int prevH = 70;
      GuiStyle.roundedBordered(c, px, cy, pw, prevH, 5, 0x60000000, 0x1AFFFFFF);
      WaypointManager.Waypoint sample = this.editing;
      if (sample == null) {
         sample = new WaypointManager.Waypoint(this.name.isBlank() ? "Base" : this.name.trim(), parseInt(this.xIn, 120), parseInt(this.yIn, 72), parseInt(this.zIn, -340),
            this.dim, this.color, true, true, 15, 100, true, true, this.icon, 0);
      }
      c.enableScissor(px + 1, Math.max(cy + 1, top), px + pw - 1, Math.min(cy + prevH - 1, bottom));
      WaypointRenderer.drawPreview(c, sample, px + pw / 4, cy + prevH - 10, 248.0, 18, false);
      WaypointRenderer.drawPreview(c, sample, px + pw * 3 / 4 - 6, cy + prevH - 10, 37.0, -9, true);
      c.disableScissor();
      GuiStyle.text(c, this.textRenderer, "Normal", px + 6, cy + 4, 0xFF6B7080);
      GuiStyle.text(c, this.textRenderer, "Looking at it", px + pw / 2 + 6, cy + 4, 0xFF6B7080);
      cy += prevH + 10;

      // In the world
      this.section(c, "In the world", px, cy, pw);
      cy += 16;
      this.toggle(c, mx, my, "Light beams", px, cy, colW, VoidCyanClient.waypointBeams, () -> {
         VoidCyanClient.waypointBeams = !VoidCyanClient.waypointBeams;
         VoidCyanClient.markConfigDirty();
      });
      this.toggle(c, mx, my, "Block highlight", c2, cy, colW, VoidCyanClient.waypointHighlight, () -> {
         VoidCyanClient.waypointHighlight = !VoidCyanClient.waypointHighlight;
         VoidCyanClient.markConfigDirty();
      });
      cy += 18;
      this.toggle(c, mx, my, "Pulse animation", px, cy, colW, VoidCyanClient.waypointAnimate, () -> {
         VoidCyanClient.waypointAnimate = !VoidCyanClient.waypointAnimate;
         VoidCyanClient.markConfigDirty();
      });
      this.toggle(c, mx, my, "Waypoint on death", c2, cy, colW, com.voidcyan.client.module.DeathInfoManager.autoWaypoint, () -> {
         com.voidcyan.client.module.DeathInfoManager.autoWaypoint = !com.voidcyan.client.module.DeathInfoManager.autoWaypoint;
         VoidCyanClient.markConfigDirty();
      });
      cy += 22;
      this.slider(c, mx, my, "Beam width", VoidCyanClient.waypointBeamWidth + "%", px, cy, colW, VoidCyanClient.waypointBeamWidth, 50, 300, v -> {
         VoidCyanClient.waypointBeamWidth = Math.round(v / 10.0F) * 10;
         VoidCyanClient.markConfigDirty();
      });
      cy += 34;

      // On the HUD
      this.section(c, "On the HUD", px, cy, pw);
      cy += 16;
      this.toggle(c, mx, my, "Markers", px, cy, colW, VoidCyanClient.waypointMarkers, () -> {
         VoidCyanClient.waypointMarkers = !VoidCyanClient.waypointMarkers;
         VoidCyanClient.markConfigDirty();
      });
      this.toggle(c, mx, my, "Off-screen arrows", c2, cy, colW, VoidCyanClient.waypointArrows, () -> {
         VoidCyanClient.waypointArrows = !VoidCyanClient.waypointArrows;
         VoidCyanClient.markConfigDirty();
      });
      cy += 18;
      this.toggle(c, mx, my, "Names", px, cy, colW, VoidCyanClient.waypointNames, () -> {
         VoidCyanClient.waypointNames = !VoidCyanClient.waypointNames;
         VoidCyanClient.markConfigDirty();
      });
      this.toggle(c, mx, my, "Coords when looking", c2, cy, colW, VoidCyanClient.waypointCoordsOnLook, () -> {
         VoidCyanClient.waypointCoordsOnLook = !VoidCyanClient.waypointCoordsOnLook;
         VoidCyanClient.markConfigDirty();
      });
      cy += 18;
      this.toggle(c, mx, my, "Only when looking", px, cy, colW, VoidCyanClient.waypointOnlyLook, () -> {
         VoidCyanClient.waypointOnlyLook = !VoidCyanClient.waypointOnlyLook;
         VoidCyanClient.markConfigDirty();
      });
      cy += 22;
      this.slider(c, mx, my, "Marker size", VoidCyanClient.waypointMarkerScale + "%", px, cy, colW, VoidCyanClient.waypointMarkerScale, 50, 200, v -> {
         VoidCyanClient.waypointMarkerScale = Math.round(v / 5.0F) * 5;
         VoidCyanClient.markConfigDirty();
      });
      int md = VoidCyanClient.waypointMaxDistance;
      String mdText = md <= 0 ? "Never" : WaypointRenderer.formatDistance(md);
      this.slider(c, mx, my, "Hide beyond", mdText, c2, cy, colW, distStep(md), 0, MAX_DIST.length - 1, v -> {
         VoidCyanClient.waypointMaxDistance = MAX_DIST[MathHelper.clamp(v, 0, MAX_DIST.length - 1)];
         VoidCyanClient.markConfigDirty();
      });
      cy += 34;

      // Quick actions
      this.section(c, "Quick actions", px, cy, pw);
      cy += 16;
      int qw = (pw - 12) / 3;
      this.button(c, mx, my, "Show all here", px, cy, qw, 18, 0, () -> this.setAllHere(true));
      this.button(c, mx, my, "Hide all here", px + qw + 6, cy, qw, 18, 0, () -> this.setAllHere(false));
      this.button(c, mx, my, "Reset settings", px + (qw + 6) * 2, cy, pw - (qw + 6) * 2, 18, 0, () -> {
         VoidCyanClient.waypointBeams = true;
         VoidCyanClient.waypointHighlight = true;
         VoidCyanClient.waypointAnimate = true;
         VoidCyanClient.waypointMarkers = true;
         VoidCyanClient.waypointArrows = true;
         VoidCyanClient.waypointNames = true;
         VoidCyanClient.waypointCoordsOnLook = true;
         VoidCyanClient.waypointMarkerScale = 100;
         VoidCyanClient.waypointBeamWidth = 100;
         VoidCyanClient.waypointMaxDistance = 0;
         VoidCyanClient.markConfigDirty();
         this.flash("Settings reset");
      });
      cy += 26;
      this.hint(c, "Keys: N new waypoint  •  Enter save  •  Delete remove  •  Esc back", px, cy, pw);
      cy += 14;

      // Status line
      long age = System.currentTimeMillis() - this.statusAt;
      if (!this.status.isEmpty() && age < 2500L) {
         int a = (int)(255 * Math.min(1.0, (2500L - age) / 600.0));
         if (a > 8) GuiStyle.text(c, this.textRenderer, this.status, px, cy, a << 24 | 0x9AFFB0);
      }
      cy += 14;

      this.setMax = Math.max(0, cy - start - (bottom - top) + 6);
      this.setScroll = MathHelper.clamp(this.setScroll, 0, this.setMax);
      c.disableScissor();
      this.clipTop = Integer.MIN_VALUE;
      this.clipBottom = Integer.MAX_VALUE;
      GuiStyle.scrollbar(c, x + w - 6, top, bottom - top, this.setScroll, this.setMax, this.primary(), 1.0F);
   }

   private List<WaypointManager.Waypoint> sortedList() {
      String here = this.currentDim();
      Vec3d pos = this.client != null && this.client.player != null ? this.client.player.getEntityPos() : Vec3d.ZERO;
      String q = this.search.trim().toLowerCase(Locale.ROOT);
      List<WaypointManager.Waypoint> out = new ArrayList<>();
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (this.onlyHere && !here.equals(wp.dimension)) continue;
         if (!q.isEmpty()) {
            String hay = (wp.name + " " + wp.x + " " + wp.y + " " + wp.z + " " + WaypointManager.dimensionLabel(wp.dimension)).toLowerCase(Locale.ROOT);
            if (!hay.contains(q)) continue;
         }
         out.add(wp);
      }
      // This dimension first, nearest first; the rest by name
      out.sort((a, b) -> {
         boolean ah = here.equals(a.dimension), bh = here.equals(b.dimension);
         if (ah != bh) return ah ? -1 : 1;
         if (ah) return Double.compare(pos.squaredDistanceTo(a.x + 0.5, a.y, a.z + 0.5), pos.squaredDistanceTo(b.x + 0.5, b.y, b.z + 0.5));
         return a.name.compareToIgnoreCase(b.name);
      });
      return out;
   }

   private void renderList(DrawContext c, int mx, int my) {
      int x = this.listX, y = this.listY, w = this.listW, h = this.listH;
      this.panel(c, x, y, w, h);
      this.field(c, mx, my, "search", "⌕", this.search, "Search name or coords...", x + 6, y + 6, w - 12, 18);

      // Filter chips
      int fy = y + 29;
      String all = "All";
      String hereLbl = "This dimension";
      int aw = GuiStyle.chipWidth(this.textRenderer, all);
      GuiStyle.chip(c, this.textRenderer, all, x + 6, fy, !this.onlyHere, this.hover(mx, my, x + 6, fy, aw, 18) ? 1.0F : 0.0F, this.primary(), 1.0F);
      this.hit(x + 6, fy, aw, 18, () -> { this.onlyHere = false; this.listScroll = 0; });
      int hw = GuiStyle.chipWidth(this.textRenderer, hereLbl);
      GuiStyle.chip(c, this.textRenderer, hereLbl, x + 10 + aw, fy, this.onlyHere, this.hover(mx, my, x + 10 + aw, fy, hw, 18) ? 1.0F : 0.0F, this.primary(), 1.0F);
      this.hit(x + 10 + aw, fy, hw, 18, () -> { this.onlyHere = true; this.listScroll = 0; });

      int ly = fy + 24;
      int lh = y + h - 32 - ly;
      List<WaypointManager.Waypoint> list = this.sortedList();
      this.listMax = Math.max(0, list.size() * ROW_H - lh);
      this.listScroll = MathHelper.clamp(this.listScroll, 0, this.listMax);

      c.enableScissor(x + 1, ly, x + w - 1, ly + lh);
      this.clipTop = ly;
      this.clipBottom = ly + lh;
      if (list.isEmpty()) {
         String msg = WaypointManager.waypoints.isEmpty() ? "No waypoints yet" : "Nothing matches";
         GuiStyle.textCentered(c, this.textRenderer, msg, x + w / 2, ly + 16, 0xFF9AA0AE);
         if (WaypointManager.waypoints.isEmpty()) {
            GuiStyle.textCentered(c, this.textRenderer, "Fill in the editor and press Create", x + w / 2, ly + 30, 0xFF6B7080);
         }
      }
      String here = this.currentDim();
      Vec3d pos = this.client != null && this.client.player != null ? this.client.player.getEntityPos() : Vec3d.ZERO;
      for (int i = 0; i < list.size(); i++) {
         WaypointManager.Waypoint wp = list.get(i);
         int ry = ly + i * ROW_H - this.listScroll;
         if (ry + ROW_H < ly || ry > ly + lh) continue;
         int rx = x + 4;
         int rw = w - 8 - (this.listMax > 0 ? 6 : 0);
         boolean sel = wp == this.editing;
         boolean hov = this.hover(mx, my, rx, ry, rw, ROW_H - 2);
         int bg = sel ? 0x38000000 | this.primary() : hov ? 0x1CFFFFFF : 0x0CFFFFFF;
         GuiStyle.roundedRect(c, rx, ry, rw, ROW_H - 2, 4, bg);
         int stripe = (wp.enabled ? 0xFF000000 : 0x60000000) | wp.color & 0xFFFFFF;
         c.fill(rx, ry + 3, rx + 3, ry + ROW_H - 5, stripe);
         c.drawItemWithoutEntity(WaypointManager.getIconStack(wp.iconItem), rx + 7, ry + 6);

         // Eye switch on the right
         int tgx = rx + rw - 28;
         GuiStyle.toggleSwitch(c, tgx, ry + 9, 22, 11, wp.enabled, wp.enabled ? 1.0F : 0.0F, wp.color & 0xFFFFFF, 1.0F);

         boolean sameDim = here.equals(wp.dimension);
         String right = sameDim ? WaypointRenderer.formatDistance(Math.sqrt(pos.squaredDistanceTo(wp.x + 0.5, wp.y + 0.5, wp.z + 0.5))) : WaypointManager.dimensionLabel(wp.dimension);
         int rightW = this.textRenderer.getWidth(right);
         GuiStyle.text(c, this.textRenderer, right, tgx - 6 - rightW, ry + 5, sameDim ? 0xFF000000 | wp.color & 0xFFFFFF : 0xFF8A90A0);
         int textX = rx + 28;
         int nameRoom = tgx - 10 - rightW - textX;
         GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(wp.name, nameRoom), textX, ry + 5, wp.enabled ? 0xFFFFFFFF : 0xFF808592);
         String coords = wp.x + ", " + wp.y + ", " + wp.z;
         GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(coords, tgx - 6 - textX), textX, ry + 16, 0xFF7C8494);

         this.hit(rx, ry, tgx - rx - 2, ROW_H - 2, () -> this.load(wp));
         this.hit(tgx - 2, ry + 5, 28, 18, () -> {
            wp.enabled = !wp.enabled;
            WaypointManager.saveWaypoints();
         });
      }
      c.disableScissor();
      this.clipTop = Integer.MIN_VALUE;
      this.clipBottom = Integer.MAX_VALUE;
      GuiStyle.scrollbar(c, x + w - 7, ly, lh, this.listScroll, this.listMax, this.primary(), 1.0F);

      this.button(c, mx, my, "+  New Waypoint", x + 6, y + h - 26, w - 12, 20, 1, () -> {
         this.newWaypoint();
         this.focus = "name";
      });
   }

   private void renderEditor(DrawContext c, int mx, int my) {
      int x = this.edX, y = this.edY, w = this.edW, h = this.edH;
      this.panel(c, x, y, w, h);
      int footer = 30;
      int top = y + 6;
      int bottom = y + h - footer;
      c.enableScissor(x + 1, top, x + w - 1, bottom);
      this.clipTop = top;
      this.clipBottom = bottom;

      int px = x + 10;
      int pw = w - 20;
      int cy = top + 4 - this.edScroll;
      int start = cy;

      // Title
      String title = this.editing == null ? "New waypoint" : "Edit waypoint";
      GuiStyle.text(c, this.textRenderer, title, px, cy, 0xFFFFFFFF);
      if (this.editing != null && this.client != null && this.client.player != null && this.currentDim().equals(this.editing.dimension)) {
         String d = WaypointRenderer.formatDistance(Math.sqrt(this.client.player.getEntityPos().squaredDistanceTo(this.editing.x + 0.5, this.editing.y + 0.5, this.editing.z + 0.5))) + " away";
         GuiStyle.text(c, this.textRenderer, d, px + pw - this.textRenderer.getWidth(d), cy, 0xFF7C8494);
      }
      cy += 16;

      // Name
      this.field(c, mx, my, "name", "", this.name, "Name (e.g. Base, Farm, Portal)", px, cy, pw, 20);
      cy += 26;

      // Coordinates
      int gap = 6;
      int fw = (pw - gap * 2) / 3;
      this.field(c, mx, my, "x", "X", this.xIn, "0", px, cy, fw, 20);
      this.field(c, mx, my, "y", "Y", this.yIn, "64", px + fw + gap, cy, fw, 20);
      this.field(c, mx, my, "z", "Z", this.zIn, "0", px + (fw + gap) * 2, cy, pw - (fw + gap) * 2, 20);
      cy += 24;
      int bw = Math.min(64, (pw - gap * 2) / 3);
      this.button(c, mx, my, "Here", px, cy, bw, 16, 0, this::useHere);
      this.button(c, mx, my, "Copy", px + bw + gap, cy, bw, 16, 0, () -> {
         this.client.keyboard.setClipboard(this.xIn + " " + this.yIn + " " + this.zIn);
         this.flash("Copied " + this.xIn + " " + this.yIn + " " + this.zIn);
      });
      this.button(c, mx, my, "Paste", px + (bw + gap) * 2, cy, bw, 16, 0, () -> this.pasteCoords(this.client.keyboard.getClipboard()));
      // Overworld <-> Nether conversion (8:1)
      int convX = px + (bw + gap) * 3;
      int convW = px + pw - convX;
      if (convW > 60 && (this.dim.equals("overworld") || this.dim.equals("the_nether"))) {
         int x8 = parseInt(this.xIn, 0), z8 = parseInt(this.zIn, 0);
         String conv = this.dim.equals("overworld")
            ? "→ Nether " + Math.floorDiv(x8, 8) + ", " + Math.floorDiv(z8, 8)
            : "→ Overworld " + x8 * 8 + ", " + z8 * 8;
         boolean hov = this.hover(mx, my, convX, cy, convW, 16);
         GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(conv, convW), convX + 2, cy + 4, hov ? 0xFF000000 | this.primary() : 0xFF8A90A0);
         this.hit(convX, cy, convW, 16, this::convertDim);
      }
      cy += 24;

      // Dimension
      GuiStyle.text(c, this.textRenderer, "Dimension", px, cy, 0xFF8A90A0);
      cy += 12;
      List<String> dims = new ArrayList<>(List.of(DIMS));
      if (!dims.contains(this.currentDim())) dims.add(this.currentDim());
      if (!dims.contains(this.dim)) dims.add(this.dim);
      int chx = px;
      for (String d : dims) {
         String lbl = WaypointManager.dimensionLabel(d);
         int cw = GuiStyle.chipWidth(this.textRenderer, lbl);
         if (chx + cw > px + pw && chx > px) {
            chx = px;
            cy += 22;
         }
         GuiStyle.chip(c, this.textRenderer, lbl, chx, cy, d.equals(this.dim), this.hover(mx, my, chx, cy, cw, 18) ? 1.0F : 0.0F, this.primary(), 1.0F);
         this.hit(chx, cy, cw, 18, () -> this.dim = d);
         chx += cw + 4;
      }
      cy += 26;

      // Color
      GuiStyle.text(c, this.textRenderer, "Color", px, cy, 0xFF8A90A0);
      cy += 12;
      int sw = MathHelper.clamp((pw - 4 * COLORS.length) / (COLORS.length + 1), 10, 16);
      int sx = px;
      boolean custom = true;
      for (int col : COLORS) {
         if (col == this.color) custom = false;
         boolean hov = this.hover(mx, my, sx, cy, sw, sw);
         if (col == this.color) GuiStyle.roundedRect(c, sx - 2, cy - 2, sw + 4, sw + 4, 4, 0xFFFFFFFF);
         GuiStyle.roundedRect(c, sx, cy, sw, sw, 3, 0xFF000000 | col);
         if (hov && col != this.color) GuiStyle.roundedOutline(c, sx - 1, cy - 1, sw + 2, sw + 2, 4, 0xA0FFFFFF);
         this.hit(sx, cy, sw, sw, () -> this.color = col);
         sx += sw + 4;
      }
      // Custom color: opens the full picker
      boolean hovC = this.hover(mx, my, sx, cy, sw, sw);
      if (custom) GuiStyle.roundedRect(c, sx - 2, cy - 2, sw + 4, sw + 4, 4, 0xFFFFFFFF);
      GuiStyle.roundedRect(c, sx, cy, sw, sw, 3, custom ? 0xFF000000 | this.color : hovC ? 0x50FFFFFF : 0x30FFFFFF);
      if (!custom) GuiStyle.textCentered(c, this.textRenderer, "+", sx + sw / 2 + 1, cy + (sw - 8) / 2, 0xFFFFFFFF);
      this.hit(sx, cy, sw, sw, () -> this.colorModal = new ColorPickerModal(
         this.width / 2, this.height / 2, 0xFF000000 | this.color, "Waypoint Color", this.name.isEmpty() ? "Custom color" : this.name, argb -> this.color = argb & 0xFFFFFF
      ));
      cy += sw + 10;

      // Icon
      GuiStyle.text(c, this.textRenderer, "Icon", px, cy, 0xFF8A90A0);
      cy += 12;
      boolean hovI = this.hover(mx, my, px, cy, pw, 22);
      GuiStyle.roundedBordered(c, px, cy, pw, 22, 4, hovI ? 0x30FFFFFF : 0x18FFFFFF, hovI ? 0xFF000000 | this.primary() : 0x22FFFFFF);
      ItemStack iconStack = WaypointManager.getIconStack(this.icon);
      c.drawItemWithoutEntity(iconStack, px + 4, cy + 3);
      GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(iconStack.getName().getString(), pw - 80), px + 26, cy + 7, 0xFFFFFFFF);
      String change = "Change ▸";
      GuiStyle.text(c, this.textRenderer, change, px + pw - 6 - this.textRenderer.getWidth(change), cy + 7, 0xFF000000 | this.primary());
      this.hit(px, cy, pw, 22, () -> {
         this.focus = "";
         this.client.setScreen(new ItemSelectScreen(this, "Waypoint Icon", this.icon, "minecraft:compass", id -> this.icon = id));
      });
      cy += 30;

      // Display options: two columns of switches
      GuiStyle.text(c, this.textRenderer, "Display", px, cy, 0xFF8A90A0);
      cy += 14;
      int colW = (pw - 16) / 2;
      int c2 = px + colW + 16;
      this.toggle(c, mx, my, "Marker on HUD", px, cy, colW, this.showMarker, () -> this.showMarker = !this.showMarker);
      this.toggle(c, mx, my, "Show distance", c2, cy, colW, this.showDistance, () -> this.showDistance = !this.showDistance);
      cy += 18;
      this.toggle(c, mx, my, "Beam", px, cy, colW, this.showBeam, () -> this.showBeam = !this.showBeam);
      this.toggle(c, mx, my, "Box", c2, cy, colW, this.showBox, () -> this.showBox = !this.showBox);
      cy += 18;
      this.toggle(c, mx, my, "Through walls", px, cy, colW, this.throughWalls, () -> this.throughWalls = !this.throughWalls);
      cy += 24;

      // Box sliders
      this.slider(c, mx, my, "Box size", this.radius == 0 ? "1 block" : (this.radius * 2 + 1) + "×" + (this.radius * 2 + 1), px, cy, colW, this.radius, 0, 16, v -> this.radius = v);
      this.slider(c, mx, my, "Fill", this.fillOpacity + "%", c2, cy, colW, this.fillOpacity, 0, 100, v -> this.fillOpacity = v);
      cy += 30;
      this.slider(c, mx, my, "Outline", this.outlineOpacity + "%", px, cy, colW, this.outlineOpacity, 0, 100, v -> this.outlineOpacity = v);
      cy += 30;

      // Content height (cy - start) minus the visible height
      this.edMax = Math.max(0, cy - start - (bottom - top) + 8);
      this.edScroll = MathHelper.clamp(this.edScroll, 0, this.edMax);
      c.disableScissor();
      this.clipTop = Integer.MIN_VALUE;
      this.clipBottom = Integer.MAX_VALUE;
      GuiStyle.scrollbar(c, x + w - 6, top, bottom - top, this.edScroll, this.edMax, this.primary(), 1.0F);

      // Footer
      int fy = y + h - 26;
      c.fill(x + 6, fy - 5, x + w - 6, fy - 4, 0x14FFFFFF);
      int bx = x + 8;
      if (this.editing != null) {
         boolean armed = System.currentTimeMillis() - this.deleteArmedAt < 3000L;
         this.button(c, mx, my, armed ? "Sure?" : "Delete", bx, fy, 56, 20, 2, this::delete);
         int shareX = bx + 62;
         if (w >= 340) {
            this.button(c, mx, my, "Duplicate", bx + 62, fy, 64, 20, 0, this::duplicate);
            shareX = bx + 132;
         }

         // Share: types the waypoint into the chat box (Enter sends it, "/msg name " in front sends it privately)
         WaypointManager.Waypoint sharing = this.editing;
         this.button(c, mx, my, "Share", shareX, fy, 50, 20, 0, () -> WaypointShare.openInChat(sharing));
      }
      int saveW = 92;
      int sx2 = x + w - 8 - saveW;
      this.button(c, mx, my, this.editing == null ? "Create" : "Save", sx2, fy, saveW, 20, 1, this::save);
      // Reset clears a new one; Revert throws away unsaved edits
      this.button(c, mx, my, this.editing == null ? "Reset" : "Revert", sx2 - 6 - 56, fy, 56, 20, 0, () -> {
         if (this.editing == null) this.newWaypoint();
         else this.load(this.editing);
      });

      // Status line (fades after 2.5s)
      long age = System.currentTimeMillis() - this.statusAt;
      if (!this.status.isEmpty() && age < 2500L) {
         int a = (int)(255 * Math.min(1.0, (2500L - age) / 600.0));
         int left = this.editing != null ? bx + (w >= 340 ? 188 : 118) : bx;
         int room = sx2 - 70 - left;
         if (room > 30 && a > 8) GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth(this.status, room), left, fy + 6, a << 24 | 0x9AFFB0);
      }
   }

   // ---- Input ----------------------------------------------------------------------

   private void drag(double mouseX) {
      Slider s = this.dragging;
      float t = (float)MathHelper.clamp((mouseX - s.x) / Math.max(1, s.w), 0.0, 1.0);
      s.set.accept(Math.round(s.min + t * (s.max - s.min)));
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.colorModal != null && this.colorModal.isOpen()) {
         this.colorModal.mouseClicked(click);
         if (!this.colorModal.isOpen()) this.colorModal = null;
         return true;
      }
      double mx = click.x(), my = click.y();
      if (click.button() != 0) return super.mouseClicked(click, doubled);
      // Any click drops the text focus; clicking a text field sets it again
      this.focus = "";
      for (Slider s : this.sliders) {
         if (GuiStyle.inRect(mx, my, s.x - 4, s.y, s.w + 8, 14)) {
            this.dragging = s;
            this.drag(mx);
            return true;
         }
      }
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (GuiStyle.inRect(mx, my, h.x, h.y, h.w, h.h)) {
            h.action.run();
            return true;
         }
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.colorModal != null && this.colorModal.isOpen()) {
         this.colorModal.mouseDragged(click);
         return true;
      }
      if (this.dragging != null) {
         this.drag(click.x());
         return true;
      }
      return super.mouseDragged(click, offsetX, offsetY);
   }

   @Override
   public boolean mouseReleased(Click click) {
      if (this.colorModal != null) this.colorModal.mouseReleased();
      this.dragging = null;
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      int step = (int)Math.round(-MathHelper.clamp(verticalAmount, -3.0, 3.0) * 18.0);
      if (GuiStyle.inRect(mouseX, mouseY, this.listX, this.listY, this.listW, this.listH)) {
         this.listScroll = MathHelper.clamp(this.listScroll + step, 0, this.listMax);
         return true;
      }
      if (this.settingsOpen && GuiStyle.inRect(mouseX, mouseY, this.edX, this.edY, this.edW, this.edH)) {
         this.setScroll = MathHelper.clamp(this.setScroll + step, 0, this.setMax);
         return true;
      }
      if (GuiStyle.inRect(mouseX, mouseY, this.edX, this.edY, this.edW, this.edH)) {
         this.edScroll = MathHelper.clamp(this.edScroll + step, 0, this.edMax);
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   private String focusedText() {
      return switch (this.focus) {
         case "search" -> this.search;
         case "name" -> this.name;
         case "x" -> this.xIn;
         case "y" -> this.yIn;
         case "z" -> this.zIn;
         default -> "";
      };
   }

   private void setFocusedText(String v) {
      switch (this.focus) {
         case "search" -> {
            this.search = v;
            this.listScroll = 0;
         }
         case "name" -> this.name = v;
         case "x" -> this.xIn = v;
         case "y" -> this.yIn = v;
         case "z" -> this.zIn = v;
         default -> {
         }
      }
   }

   private boolean accepts(char ch) {
      return switch (this.focus) {
         case "x", "y", "z" -> Character.isDigit(ch) || ch == '-' && this.focusedText().isEmpty();
         case "search", "name" -> ch >= ' ' && ch != '\u007f';
         default -> false;
      };
   }

   private int maxLen() {
      return switch (this.focus) {
         case "x", "y", "z" -> 9;
         case "search" -> 40;
         default -> 32;
      };
   }

   @Override
   public boolean charTyped(CharInput input) {
      if (this.colorModal != null && this.colorModal.isOpen()) {
         this.colorModal.charTyped(input);
         return true;
      }
      if (this.focus.isEmpty()) return super.charTyped(input);
      String typed = new String(Character.toChars(input.codepoint()));
      StringBuilder cur = new StringBuilder(this.focusedText());
      for (char ch : typed.toCharArray()) {
         if (this.accepts(ch) && cur.length() < this.maxLen()) {
            cur.append(ch);
            this.setFocusedText(cur.toString());
         }
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (this.colorModal != null && this.colorModal.isOpen()) {
         this.colorModal.keyPressed(input);
         if (!this.colorModal.isOpen()) this.colorModal = null;
         return true;
      }
      int key = input.key();
      long window = this.client.getWindow().getHandle();
      boolean ctrl = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == 1 || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == 1;
      boolean shift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == 1 || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == 1;
      if (key == GLFW.GLFW_KEY_ESCAPE) {
         if (!this.focus.isEmpty()) {
            this.focus = "";
         } else if (this.settingsOpen) {
            this.settingsOpen = false;
         } else {
            this.client.setScreen(this.parent);
         }
         return true;
      }
      if (this.focus.isEmpty()) {
         // Quick keys when not typing: N = new, Delete = delete selected
         if (key == GLFW.GLFW_KEY_N) {
            this.newWaypoint();
            this.focus = "name";
            return true;
         }
         if (this.settingsOpen && (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            return true;
         }
         if (key == GLFW.GLFW_KEY_DELETE && this.editing != null) {
            this.delete();
            return true;
         }
         if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            this.save();
            return true;
         }
         return super.keyPressed(input);
      }
      switch (key) {
         case GLFW.GLFW_KEY_BACKSPACE -> {
            String v = this.focusedText();
            if (!v.isEmpty()) this.setFocusedText(ctrl ? "" : v.substring(0, v.length() - 1));
            return true;
         }
         case GLFW.GLFW_KEY_TAB -> {
            String[] order = new String[]{"name", "x", "y", "z"};
            int idx = java.util.Arrays.asList(order).indexOf(this.focus);
            this.focus = idx < 0 ? "name" : order[Math.floorMod(idx + (shift ? -1 : 1), order.length)];
            return true;
         }
         case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
            if (this.focus.equals("search")) {
               this.focus = "";
            } else {
               this.focus = "";
               this.save();
            }
            return true;
         }
         default -> {
         }
      }
      if (ctrl && key == GLFW.GLFW_KEY_V) {
         String clip = this.client.keyboard.getClipboard();
         if (clip == null) return true;
         if ((this.focus.equals("x") || this.focus.equals("y") || this.focus.equals("z")) && NUMBER.matcher(clip).results().count() >= 2) {
            this.pasteCoords(clip);
         } else {
            StringBuilder cur = new StringBuilder(this.focusedText());
            for (char ch : clip.toCharArray()) {
               if (this.accepts(ch) && cur.length() < this.maxLen()) cur.append(ch);
            }
            this.setFocusedText(cur.toString());
         }
         return true;
      }
      if (ctrl && key == GLFW.GLFW_KEY_C) {
         this.client.keyboard.setClipboard(this.focusedText());
         return true;
      }
      // Swallow other keys while typing so E/inventory keys don't close the screen
      return true;
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }
}
