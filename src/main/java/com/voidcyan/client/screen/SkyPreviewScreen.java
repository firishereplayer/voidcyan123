package com.voidcyan.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CustomSky;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * 360 Sky Preview: look all the way around every Custom Sky before picking one. Drag to look around, scroll to zoom,
 * arrows (or the arrow keys) to flip through the skies. It slowly turns by itself until you grab it.
 */
public class SkyPreviewScreen extends Screen {
   private static final int VIEW_W = 640;
   /** Painted sky boxes, the last few looked at (each is ~6 MB). */
   private static final Map<Integer, int[]> CUBES = new LinkedHashMap<>(8, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Integer, int[]> eldest) {
         return this.size() > 4;
      }
   };
   private static int cubesTheme;

   private final Screen parent;
   private int sky;
   private CompletableFuture<int[]> painting;
   private int paintingSky = -1;
   private int shown = -1;

   private NativeImageBackedTexture tex;
   private Identifier texId;
   private int texW, texH;

   private float yaw = 0.0F, pitch = 12.0F, fov = 75.0F;
   private boolean dragging;
   private long lastTouch = 0L, lastFrame = 0L;
   private int vx, vy, vw, vh;

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_sky_360", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   public SkyPreviewScreen(Screen parent) {
      super(Text.literal("360 Sky Preview"));
      this.parent = parent;
      this.sky = Math.max(0, Math.min(CustomSky.SKIES.length - 1, CustomSky.dayNight ? CustomSky.daySky : CustomSky.sky));
   }

   @Override
   protected void init() {
      this.vx = 16;
      this.vy = 30;
      this.vw = Math.max(40, this.width - 32);
      this.vh = Math.max(40, this.height - 30 - 58);
      int w = VIEW_W, h = Math.max(90, Math.min(480, Math.round(VIEW_W * this.vh / (float)this.vw)));
      if (this.tex == null || w != this.texW || h != this.texH) {
         this.freeTexture();
         this.texW = w;
         this.texH = h;
         this.tex = new Smooth(new NativeImage(w, h, true));
         this.texId = Identifier.of("voidcyan", "sky/preview360_" + (System.nanoTime() & 0xFFFF));
         MinecraftClient.getInstance().getTextureManager().registerTexture(this.texId, this.tex);
         this.shown = -1;
      }
   }

   private void freeTexture() {
      if (this.tex != null) {
         MinecraftClient.getInstance().getTextureManager().destroyTexture(this.texId);
         this.tex = null;
      }
   }

   @Override
   public void removed() {
      this.freeTexture();
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void close() {
      this.client.setScreen(this.parent);
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fillGradient(0, 0, this.width, this.height, 0xF0070812, 0xF80B0D18);
   }

   // ---- painting the sky boxes in the background ----

   private int[] cube(int s) {
      int th = CustomSky.themeColor();
      if (th != cubesTheme) {
         CUBES.remove(7);
         cubesTheme = th;
      }
      int[] have = CUBES.get(s);
      if (have != null) return have;
      if (this.painting == null) {
         this.paintingSky = s;
         this.painting = CompletableFuture.supplyAsync(() -> CustomSky.cubePixels(s, th));
      }
      return null;
   }

   private void pollPainting() {
      if (this.painting != null && this.painting.isDone()) {
         int[] px = this.painting.getNow(null);
         if (px != null) CUBES.put(this.paintingSky, px);
         this.painting = null;
      }
   }

   // ---- drawing ----

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      super.render(c, mouseX, mouseY, delta);
      long now = System.currentTimeMillis();
      float dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
      this.lastFrame = now;
      // Turns slowly on its own, a few seconds after you let go
      if (!this.dragging && now - this.lastTouch > 2500L) this.yaw = wrap(this.yaw + dt * 7.0F);

      this.pollPainting();
      int[] cube = this.cube(this.sky);
      if (cube == null && this.painting == null) cube = this.cube(this.sky);
      if (cube != null) {
         this.project(cube);
         this.shown = this.sky;
         // Paint the next sky ahead of time, so flipping forward is instant
         int next = (this.sky + 1) % CustomSky.SKIES.length;
         if (this.painting == null && !CUBES.containsKey(next)) this.cube(next);
      }

      int accent = 0xFF000000 | VoidCyanClient.getPrimaryColor();
      // Frame
      c.fill(this.vx - 1, this.vy - 1, this.vx + this.vw + 1, this.vy + this.vh + 1, accent);
      c.fill(this.vx, this.vy, this.vx + this.vw, this.vy + this.vh, 0xFF000000);
      if (this.shown >= 0) {
         c.drawTexture(RenderPipelines.GUI_TEXTURED, this.texId, this.vx, this.vy, 0.0F, 0.0F, this.vw, this.vh, this.texW, this.texH, this.texW, this.texH, 0xFFFFFFFF);
      }
      if (this.shown != this.sky) {
         String dots = ".".repeat((int)(now / 300L % 4L));
         c.drawCenteredTextWithShadow(this.textRenderer, "Painting " + CustomSky.SKIES[this.sky] + dots, this.vx + this.vw / 2, this.vy + this.vh / 2 - 4, 0xFFFFFFFF);
      }
      this.drawCompass(c);

      // Title and sky name
      c.drawCenteredTextWithShadow(this.textRenderer, "360 Sky Preview", this.width / 2, 8, accent);
      c.drawCenteredTextWithShadow(this.textRenderer, "Drag to look around  -  Scroll to zoom  -  Arrow keys to switch", this.width / 2, 18, 0xFF9AA0B4);

      // Bottom bar: < name >   [use]   [done]
      int by = this.vy + this.vh + 8;
      int cx = this.width / 2;
      String name = CustomSky.SKIES[this.sky] + "  (" + (this.sky + 1) + "/" + CustomSky.SKIES.length + ")";
      int nw = Math.max(150, this.textRenderer.getWidth(name) + 20);
      this.button(c, mouseX, mouseY, cx - nw / 2 - 24, by, 20, 20, "<", accent);
      c.fill(cx - nw / 2, by, cx + nw / 2, by + 20, 0xC0141826);
      c.drawCenteredTextWithShadow(this.textRenderer, name, cx, by + 6, 0xFFFFFFFF);
      this.button(c, mouseX, mouseY, cx + nw / 2 + 4, by, 20, 20, ">", accent);

      int ay = by + 25;
      if (CustomSky.dayNight) {
         this.button(c, mouseX, mouseY, cx - 154, ay, 100, 20, CustomSky.enabled && CustomSky.daySky == this.sky ? "Day Sky ✔" : "Set Day Sky", accent);
         this.button(c, mouseX, mouseY, cx - 50, ay, 100, 20, CustomSky.enabled && CustomSky.nightSky == this.sky ? "Night Sky ✔" : "Set Night Sky", accent);
      } else {
         this.button(c, mouseX, mouseY, cx - 154, ay, 204, 20, CustomSky.enabled && CustomSky.sky == this.sky ? "In Use ✔" : "Use This Sky", accent);
      }
      this.button(c, mouseX, mouseY, cx + 54, ay, 100, 20, "Done", accent);
   }

   private void button(DrawContext c, int mx, int my, int x, int y, int w, int h, String label, int accent) {
      boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
      c.fill(x, y, x + w, y + h, hover ? 0xE0283048 : 0xC0141826);
      c.fill(x, y + h - 1, x + w, y + h, hover ? accent : 0x60FFFFFF & accent | 0x60000000);
      c.drawCenteredTextWithShadow(this.textRenderer, label, x + w / 2, y + (h - 8) / 2, hover ? 0xFFFFFFFF : 0xFFD8DCE8);
   }

   /** N / E / S / W along the bottom of the view, where those directions are. */
   private void drawCompass(DrawContext c) {
      float tanH = (float)Math.tan(Math.toRadians(this.fov) / 2.0) * this.vw / this.vh;
      String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
      int y = this.vy + this.vh - 12;
      for (int i = 0; i < 8; i++) {
         float d = wrap(i * 45.0F - this.yaw);
         if (d > 180.0F) d -= 360.0F;
         if (Math.abs(d) >= 80.0F) continue;
         float t = (float)Math.tan(Math.toRadians(d)) / tanH;
         if (Math.abs(t) > 0.97F) continue;
         int x = this.vx + this.vw / 2 + Math.round(t * this.vw / 2.0F);
         c.drawCenteredTextWithShadow(this.textRenderer, names[i], x, y, i % 2 == 0 ? 0xFFFFFFFF : 0xA0C8CCD8);
      }
   }

   /** Draws the camera's view of the sky box into the preview texture, like the game would. */
   private void project(int[] cube) {
      NativeImage ni = this.tex.getImage();
      if (ni == null) return;
      int face = CustomSky.faceSize(), rowW = face * 6, w = this.texW, h = this.texH;
      double yr = Math.toRadians(this.yaw), pr = Math.toRadians(this.pitch);
      float sy = (float)Math.sin(yr), cy = (float)Math.cos(yr), sp = (float)Math.sin(pr), cp = (float)Math.cos(pr);
      // Forward, right and up of the camera (yaw 0 looks north, -Z)
      float fx = sy * cp, fy = sp, fz = -cy * cp;
      float rx = cy, rz = sy;
      float ux = -sp * sy, uy = cp, uz = sp * cy;
      float th = (float)Math.tan(Math.toRadians(this.fov) / 2.0), ta = th * w / h;
      for (int py = 0; py < h; py++) {
         float v = (1.0F - 2.0F * (py + 0.5F) / h) * th;
         for (int px = 0; px < w; px++) {
            float u = (2.0F * (px + 0.5F) / w - 1.0F) * ta;
            float dx = fx + u * rx + v * ux, dy = fy + v * uy, dz = fz + u * rz + v * uz;
            float ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
            int f;
            float a, b;
            if (ax >= ay && ax >= az) {
               if (dx > 0.0F) { f = 0; a = -dz / ax; } else { f = 1; a = dz / ax; }
               b = -dy / ax;
            } else if (ay >= az) {
               a = dx / ay;
               if (dy > 0.0F) { f = 2; b = dz / ay; } else { f = 3; b = -dz / ay; }
            } else {
               if (dz > 0.0F) { f = 4; a = dx / az; } else { f = 5; a = -dx / az; }
               b = -dy / az;
            }
            int i = Math.min(face - 1, Math.max(0, (int)((a + 1.0F) * 0.5F * face)));
            int j = Math.min(face - 1, Math.max(0, (int)((b + 1.0F) * 0.5F * face)));
            ni.setColorArgb(px, py, cube[j * rowW + f * face + i]);
         }
      }
      this.tex.upload();
   }

   private static float wrap(float deg) {
      deg %= 360.0F;
      return deg < 0.0F ? deg + 360.0F : deg;
   }

   // ---- input ----

   private void switchSky(int by) {
      int n = CustomSky.SKIES.length;
      this.sky = ((this.sky + by) % n + n) % n;
   }

   private boolean in(double mx, double my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private void apply(int which) {
      CustomSky.enabled = true;
      if (which == 0) CustomSky.sky = this.sky;
      else if (which == 1) CustomSky.daySky = this.sky;
      else CustomSky.nightSky = this.sky;
      VoidCyanClient.saveConfig();
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      double mx = click.x(), my = click.y();
      if (click.button() == 0) {
         int cx = this.width / 2, by = this.vy + this.vh + 8, ay = by + 25;
         String name = CustomSky.SKIES[this.sky] + "  (" + (this.sky + 1) + "/" + CustomSky.SKIES.length + ")";
         int nw = Math.max(150, this.textRenderer.getWidth(name) + 20);
         if (this.in(mx, my, cx - nw / 2 - 24, by, 20, 20)) { this.switchSky(-1); return true; }
         if (this.in(mx, my, cx + nw / 2 + 4, by, 20, 20)) { this.switchSky(1); return true; }
         if (CustomSky.dayNight) {
            if (this.in(mx, my, cx - 154, ay, 100, 20)) { this.apply(1); return true; }
            if (this.in(mx, my, cx - 50, ay, 100, 20)) { this.apply(2); return true; }
         } else if (this.in(mx, my, cx - 154, ay, 204, 20)) {
            this.apply(0);
            return true;
         }
         if (this.in(mx, my, cx + 54, ay, 100, 20)) { this.close(); return true; }
         if (this.in(mx, my, this.vx, this.vy, this.vw, this.vh)) {
            this.dragging = true;
            this.lastTouch = System.currentTimeMillis();
            return true;
         }
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseDragged(Click click, double dx, double dy) {
      if (this.dragging) {
         // Grab the sky: it moves with the mouse
         float perPx = this.fov / this.vh;
         this.yaw = wrap(this.yaw - (float)dx * perPx);
         this.pitch = Math.max(-89.0F, Math.min(89.0F, this.pitch + (float)dy * perPx));
         this.lastTouch = System.currentTimeMillis();
         return true;
      }
      return super.mouseDragged(click, dx, dy);
   }

   @Override
   public boolean mouseReleased(Click click) {
      if (this.dragging) {
         this.dragging = false;
         this.lastTouch = System.currentTimeMillis();
         return true;
      }
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.fov = Math.max(30.0F, Math.min(115.0F, this.fov - (float)v * 6.0F));
      this.lastTouch = System.currentTimeMillis();
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int k = input.key();
      if (k == GLFW.GLFW_KEY_LEFT) { this.switchSky(-1); return true; }
      if (k == GLFW.GLFW_KEY_RIGHT) { this.switchSky(1); return true; }
      return super.keyPressed(input);
   }
}
