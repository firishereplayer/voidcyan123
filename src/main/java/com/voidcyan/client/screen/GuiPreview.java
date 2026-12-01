package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.GuiScaleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

/**
 * A live copy of a client GUI (Cool, Orbit, Cards or Standard Client) drawn into a box of any screen. It is the real
 * GUI drawn at the window's size and shrunk into the box, so it changes the moment an option does.
 */
final class GuiPreview {
   private GuiPreview() {
   }

   /** One GUI kept per type (VoidCyanClient.guiType), so its animations run on between frames. */
   private static final Screen[] CACHE = new Screen[6];
   private static final float[][] BOX = new float[6][4];
   private static final long[] DRAWN_AT = new long[6];
   private static int depth = 0;
   private static boolean warned = false;

   static String name(int kind) {
      return switch (kind) {
         case 0 -> "Square";
         case 1 -> "Cool";
         case 2 -> "Orbit";
         case 3 -> "3D";
         case 4 -> "Cards";
         default -> "Standard Client";
      };
   }

   private static boolean classic(int kind) {
      return kind == 0 || kind == 1 || kind == 3;
   }

   /** The GUI drawn for a kind; classic GUIs build without touching the GUI that is open. */
   private static Screen screen(int kind) {
      Screen s = CACHE[kind];
      if (s != null) return s;
      if (classic(kind)) {
         boolean skin = GuiStyle.orbitSkin;
         int tint = GuiStyle.hostTint;
         String label = GuiStyle.hostLabel;
         int tab = ClickGuiScreen.startTab, sub = ClickGuiScreen.startSubTab;
         ClickGuiScreen.startTab = -1;
         ClickGuiScreen.startSubTab = -1;
         try {
            s = new ClickGuiScreen(null);
         } finally {
            GuiStyle.orbitSkin = skin;
            GuiStyle.hostTint = tint;
            GuiStyle.hostLabel = label;
            ClickGuiScreen.startTab = tab;
            ClickGuiScreen.startSubTab = sub;
         }
      } else {
         s = switch (kind) {
            case 2 -> new OrbitGuiScreen(true);
            case 4 -> new CardsGuiScreen();
            default -> new StandardGuiScreen();
         };
      }
      CACHE[kind] = s;
      return s;
   }

   /** Plays the GUI's opening animation again. */
   static void replay(int kind) {
      Screen s = CACHE[kind];
      if (s instanceof AltGuiScreen alt) alt.replayOpen();
      else if (s instanceof OrbitGuiScreen o) o.replayOpen();
      else if (s instanceof ClickGuiScreen c) c.replayOpen();
   }

   /** The GUI type a classic preview draws as: the one in use when it is a classic one, otherwise the given kind. */
   private static int classicType(int kind) {
      int t = VoidCyanClient.guiType;
      return kind == 1 && classic(t) ? t : kind;
   }

   /** Mouse in vanilla GUI units. */
   static float mouseX() {
      MinecraftClient mc = MinecraftClient.getInstance();
      var w = mc.getWindow();
      return (float)(mc.mouse.getX() * w.getScaledWidth() / Math.max(1, w.getWidth()));
   }

   static float mouseY() {
      MinecraftClient mc = MinecraftClient.getInstance();
      var w = mc.getWindow();
      return (float)(mc.mouse.getY() * w.getScaledHeight() / Math.max(1, w.getHeight()));
   }

   /** True while the mouse is over the box this kind was drawn in last frame. */
   static boolean contains(int kind) {
      if (Util.getMeasuringTimeMs() - DRAWN_AT[kind] > 250L) return false;
      float[] b = BOX[kind];
      float x = mouseX(), y = mouseY();
      return x >= b[0] && x < b[2] && y >= b[1] && y < b[3];
   }

   /** A sky and ground, standing in for the game world behind the GUI. */
   private static void world(DrawContext c, int x, int y, int w, int h) {
      int horizon = y + h * 62 / 100;
      c.fillGradient(x, y, x + w, horizon, 0xFF2D4A6E, 0xFF8CA9C6);
      c.fillGradient(x, horizon, x + w, y + h, 0xFF4A6B3A, 0xFF22331C);
      c.fill(x, horizon, x + w, horizon + 1, 0x40FFFFFF);
   }

   /**
    * Draws the GUI of a kind filling x, y, w, h of the current matrix space (letterboxed to the window's shape).
    * hover lets the mouse light things up. Returns false when nothing could be drawn.
    */
   static boolean draw(DrawContext ctx, int kind, int x, int y, int w, int h, boolean hover, float delta) {
      kind = Math.max(0, Math.min(5, kind));
      if (depth > 0 || w < 16 || h < 9) return false;
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      int sw = Math.max(1, win.getScaledWidth()), sh = Math.max(1, win.getScaledHeight());
      Screen s = screen(kind);
      if (s.width != sw || s.height != sh) s.init(sw, sh);

      float k = Math.min(w / (float)sw, h / (float)sh);
      float ox = x + (w - sw * k) / 2.0F, oy = y + (h - sh * k) / 2.0F;
      var m = ctx.getMatrices();
      Vector2f a = m.transformPosition(ox, oy, new Vector2f());
      Vector2f b = m.transformPosition(ox + sw * k, oy + sh * k, new Vector2f());
      Vector2f ba = m.transformPosition(x, y, new Vector2f());
      Vector2f bb = m.transformPosition(x + w, y + h, new Vector2f());
      BOX[kind][0] = ba.x;
      BOX[kind][1] = ba.y;
      BOX[kind][2] = bb.x;
      BOX[kind][3] = bb.y;
      DRAWN_AT[kind] = Util.getMeasuringTimeMs();
      float kk = Math.max(0.0001F, (b.x - a.x) / sw);
      int pmx = -9999, pmy = -9999;
      if (hover && contains(kind)) {
         pmx = Math.round((mouseX() - a.x) / kk);
         pmy = Math.round((mouseY() - a.y) / kk);
      }

      ctx.enableScissor(x, y, x + w, y + h);
      world(ctx, x, y, w, h);
      m.pushMatrix();
      m.translate(ox, oy);
      m.scale(k, k);
      paint(ctx, kind, s, pmx, pmy, delta);
      m.popMatrix();
      ctx.disableScissor();
      return true;
   }

   /** Renders the GUI in the current matrix, keeping the shared drawing state of the screen that is open. */
   private static void paint(DrawContext ctx, int kind, Screen s, int mx, int my, float delta) {
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean cls = classic(kind);
      int keepType = VoidCyanClient.guiType;
      boolean skin = GuiStyle.orbitSkin, wasPreviewing = ClickGuiScreen.previewing;
      int radius = GuiStyle.WINDOW_RADIUS, sidebar = GuiStyle.SIDEBAR_W, part = GuiParts.cur;
      depth++;
      try {
         if (cls) {
            VoidCyanClient.guiType = classicType(kind);
            GuiStyle.orbitSkin = false;
            ClickGuiScreen.previewing = true;
            GuiScaleManager.update(mc);
         }
         s.render(ctx, mx, my, delta);
      } catch (RuntimeException e) {
         if (!warned) {
            warned = true;
            System.err.println("[VoidCyan] GUI preview failed: " + e);
         }
      } finally {
         depth--;
         if (cls) {
            VoidCyanClient.guiType = keepType;
            ClickGuiScreen.previewing = wasPreviewing;
            GuiScaleManager.update(mc);
         }
         GuiStyle.orbitSkin = skin;
         GuiStyle.WINDOW_RADIUS = radius;
         GuiStyle.SIDEBAR_W = sidebar;
         GuiParts.cur = part;
      }
   }

   /** The look editor of a non-classic GUI (Orbit, Cards, Standard Client). */
   static LookEditor editor(int kind) {
      if (kind == 2) return OrbitLook.editor();
      return ((AltGuiScreen)screen(kind == 5 ? 5 : 4)).editor();
   }

   /** The style editor of any GUI type. */
   static Screen editorScreen(Screen parent, int kind) {
      return classic(kind) ? new GuiLookScreen(parent) : new LookEditorScreen(parent, editor(kind));
   }

   static void openFull(Screen parent, int kind) {
      MinecraftClient.getInstance().setScreen(new Full(parent, kind));
   }

   /** The GUI over the whole window, to look at; Esc or a right click goes back, R plays the opening again. */
   static final class Full extends Screen {
      private static final String HINT = "Preview  -  R replays the opening  -  Esc or right click to go back";
      private final Screen parent;
      private final int kind;
      private long hintAt = Util.getMeasuringTimeMs();

      Full(Screen parent, int kind) {
         super(Text.literal("GUI Preview"));
         this.parent = parent;
         this.kind = Math.max(0, Math.min(5, kind));
         replay(this.kind);
      }

      @Override
      public boolean shouldPause() {
         return false;
      }

      @Override
      public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
         com.voidcyan.client.menu.MainMenu.drawBehindGui(ctx, () -> this.renderPanoramaBackground(ctx, delta));
      }

      @Override
      public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
         if (depth > 0) return;
         Screen s = screen(this.kind);
         if (s.width != this.width || s.height != this.height) s.init(this.width, this.height);
         paint(ctx, this.kind, s, mouseX, mouseY, delta);

         float age = (Util.getMeasuringTimeMs() - this.hintAt) / 1000.0F;
         float a = age < 2.6F ? Math.min(1.0F, age * 5.0F) : Math.max(0.0F, 1.0F - (age - 2.6F) / 0.5F);
         if (a > 0.02F) {
            ctx.createNewRootLayer();
            int tw = this.textRenderer.getWidth(HINT);
            int w = tw + 20, h = 18, x = (this.width - w) / 2, y = this.height - h - 10;
            GuiStyle.roundedRect(ctx, x, y, w, h, 9, (int)(0xD1 * a) << 24 | 0x0A0C12);
            GuiStyle.roundedOutline(ctx, x, y, w, h, 9, (int)(0x99 * a) << 24 | GuiLook.accent() & 0xFFFFFF);
            GuiStyle.text(ctx, this.textRenderer, HINT, x + 10, y + 5, (int)(255 * a) << 24 | 0xFFFFFF);
         }
      }

      @Override
      public boolean mouseClicked(Click click, boolean doubled) {
         if (click.button() == 1) {
            this.close();
         } else {
            this.hintAt = Util.getMeasuringTimeMs() - 200L;
         }
         return true;
      }

      @Override
      public boolean keyPressed(KeyInput input) {
         int key = input.key();
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.close();
            return true;
         }
         if (key == GLFW.GLFW_KEY_R) {
            replay(this.kind);
            this.hintAt = Util.getMeasuringTimeMs() - 200L;
            return true;
         }
         return true;
      }

      @Override
      public void close() {
         this.client.setScreen(this.parent);
      }
   }
}
