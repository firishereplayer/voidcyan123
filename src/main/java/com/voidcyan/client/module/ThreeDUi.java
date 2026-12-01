package com.voidcyan.client.module;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.util.Window;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

/**
 * 3D UI: chests, your inventory, furnaces, shulkers and every other container open as a panel turned in 3D, with real
 * perspective (the near side bigger, the far side smaller).
 *
 * How: the HUD is drawn first as usual, then the container screen is drawn into its own offscreen picture, and that
 * picture is drawn back onto the screen in thin vertical slices, each one scaled for how far away it is. The mouse is
 * run back through the same projection, so hovering and clicking hit the slot you see under the cursor.
 */
public final class ThreeDUi {
   private ThreeDUi() {
   }

   private static final Identifier TEX_ID = Identifier.of("voidcyan", "three_d_ui");
   private static SimpleFramebuffer target;
   private static FramebufferTexture texture;

   /** This frame draws the container screen in 3D (decided just before the screen draws). */
   public static boolean frameActive;
   /** The GUI is being drawn into the offscreen picture right now. */
   public static boolean capturing;

   private static Screen lastScreen;
   private static long openMs;
   /** The turn used this frame, in degrees: above 0 the right side goes away from you. */
   private static float angle;
   private static float depth = 1.6F;
   /** Beside You: how far the panel is pushed right (GUI px) and shrunk this frame; 0 / 1 for Centered. */
   private static float shift, zoom = 1.0F;
   /** The camera view to go back to when the container closes (Beside You turns on third person). */
   private static Perspective savedView;

   /** Style names, in the order of VoidCyanClient.threeDUiStyle. */
   public static final String[] STYLES = {"Beside You", "Centered"};

   /** Facing You: the front camera, so your player looks straight at you (the crosshair). */
   private static Perspective besideView() {
      return VoidCyanClient.threeDUiFacing ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK;
   }

   private static boolean beside() {
      return VoidCyanClient.threeDUiStyle == 0;
   }

   /** Shows a framebuffer's color picture as a texture the GUI can draw. */
   private static final class FramebufferTexture extends AbstractTexture {
      void set(Framebuffer fb) {
         this.glTexture = fb.getColorAttachment();
         this.glTextureView = fb.getColorAttachmentView();
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }

      @Override
      public void close() {
         // The framebuffer owns the picture
      }
   }

   /** The module is on and a container screen is open in a world. */
   public static boolean wanted(MinecraftClient mc) {
      return VoidCyanClient.is3dUiEnabled && mc.world != null && mc.currentScreen instanceof HandledScreen<?>;
   }

   /** The mouse should be mapped onto the turned panel. */
   public static boolean mapsMouse() {
      return frameActive && wanted(MinecraftClient.getInstance());
   }

   /** Called just before the screen draws: works out this frame's turn. True when the screen should go 3D. */
   public static boolean begin(MinecraftClient mc) {
      if (!wanted(mc)) {
         frameActive = false;
         lastScreen = null;
         restoreView(mc);
         return false;
      }
      long now = System.currentTimeMillis();
      if (mc.currentScreen != lastScreen) {
         lastScreen = mc.currentScreen;
         openMs = now;
      }
      if (beside() && VoidCyanClient.threeDUiThirdPerson) {
         // Your player stands next to the menu: swing the camera out (in front of you, or behind) while it's open
         if (savedView == null) savedView = mc.options.getPerspective();
         if (mc.options.getPerspective() != besideView()) mc.options.setPerspective(besideView());
      } else {
         restoreView(mc);
      }
      float target = VoidCyanClient.threeDUiAngle;
      Window win = mc.getWindow();
      if (VoidCyanClient.threeDUiFollowMouse) {
         // Leans a little toward where the mouse is, like tilting a card
         double mx = Mouse.scaleX(win, mc.mouse.getX()) / Math.max(1, win.getScaledWidth());
         target += (float)(mx - 0.5) * 14.0F;
      }
      float a = target;
      if (VoidCyanClient.threeDUiAnimate) {
         // Swings in from further round when it opens
         float t = Math.min(1.0F, (now - openMs) / 380.0F);
         float e = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
         float from = target == 0.0F ? -40.0F : Math.max(-70.0F, Math.min(70.0F, target * 2.6F));
         a = from + (target - from) * e;
      }
      // Tilted 3D GUIs off: the panel faces you flat
      angle = VoidCyanClient.tiltedGuis ? Math.max(-75.0F, Math.min(75.0F, a)) : 0.0F;
      if (beside()) {
         // Smaller and off to the right, so you see yourself on the left; slides in from the edge when it opens
         float t = VoidCyanClient.threeDUiAnimate ? Math.min(1.0F, (now - openMs) / 380.0F) : 1.0F;
         float e = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
         zoom = 0.8F;
         shift = win.getScaledWidth() * (0.2F + 0.35F * (1.0F - e));
      } else {
         zoom = 1.0F;
         shift = 0.0F;
      }
      depth = VoidCyanClient.threeDUiDepth / 100.0F;
      frameActive = true;
      return true;
   }

   /** Puts the camera back how it was once the container closes. Runs every tick too, since no screen means no begin(). */
   public static void restoreView(MinecraftClient mc) {
      if (savedView == null) return;
      if (mc.options.getPerspective() == Perspective.THIRD_PERSON_BACK || mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) mc.options.setPerspective(savedView);
      savedView = null;
   }

   public static void tick(MinecraftClient mc) {
      if (savedView != null && !(VoidCyanClient.is3dUiEnabled && mc.currentScreen instanceof HandledScreen<?>)) {
         frameActive = false;
         lastScreen = null;
         restoreView(mc);
      }
   }

   /** How far your player is turned to face the camera (0..1): Beside You with Player Faces You, easing in as the menu opens. */
   public static float faceAmount() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!frameActive || !beside() || !VoidCyanClient.threeDUiThirdPerson || !VoidCyanClient.threeDUiFacing || !wanted(mc)) return 0.0F;
      float t = Math.min(1.0F, (System.currentTimeMillis() - openMs) / 300.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** The offscreen picture the GUI draws into while capturing. */
   public static Framebuffer target() {
      return target;
   }

   /**
    * Draws the container screen (already collected in the GUI state) into the offscreen picture, then draws that
    * picture turned in 3D onto the real screen.
    */
   public static void render(MinecraftClient mc, GuiRenderer gui, GpuBufferSlice fog, GuiRenderState state) {
      Window win = mc.getWindow();
      int fw = win.getFramebufferWidth(), fh = win.getFramebufferHeight();
      if (target == null) target = new SimpleFramebuffer("voidcyan 3D UI", fw, fh, true);
      else if (target.textureWidth != fw || target.textureHeight != fh) target.resize(fw, fh);
      RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);

      capturing = true;
      try {
         gui.render(fog);
      } finally {
         capturing = false;
      }

      if (texture == null) {
         texture = new FramebufferTexture();
         texture.set(target);
         mc.getTextureManager().registerTexture(TEX_ID, texture);
      }
      texture.set(target);

      DrawContext c = new DrawContext(mc, state, 0, 0);
      drawTurned(c, win.getScaledWidth(), win.getScaledHeight());
      gui.render(fog);
   }

   /** The picture in one-GUI-pixel wide slices, each moved and scaled by its distance. */
   private static void drawTurned(DrawContext c, int w, int h) {
      float cx = w / 2.0F, cy = h / 2.0F, d = h * depth;
      double rad = Math.toRadians(angle);
      float ca = (float)Math.cos(rad), sa = (float)Math.sin(rad);
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      // Beside You: the whole turned panel moved right and shrunk around the screen center
      m.translate(cx + shift, cy);
      m.scale(zoom, zoom);
      m.translate(-cx, -cy);
      for (int k = 0; k < w; k++) {
         float u0 = k - cx, u1 = k + 1 - cx, um = k + 0.5F - cx;
         float z0 = d + u0 * sa, z1 = d + u1 * sa, zm = d + um * sa;
         if (z0 < d * 0.15F || z1 < d * 0.15F) continue;
         float x0 = cx + u0 * ca * d / z0, x1 = cx + u1 * ca * d / z1;
         float s = d / zm;
         float top = cy - cy * s, bottom = cy + (h - cy) * s;
         m.pushMatrix();
         m.translate(x0, top);
         m.scale(x1 - x0, (bottom - top) / h);
         // The framebuffer picture is stored bottom-up: read it from the bottom (a negative scale would turn the quad away and cull it)
         c.drawTexture(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, TEX_ID, 0, 0, k, h, 1, h, 1, -h, w, h, 0xFFFFFFFF);
         m.popMatrix();
      }
      m.popMatrix();
   }

   // ---- mouse: from where you see it on the turned panel back to the flat screen ----

   private static float[] frame() {
      MinecraftClient mc = MinecraftClient.getInstance();
      Window win = mc.getWindow();
      float w = win.getScaledWidth(), h = win.getScaledHeight();
      return new float[]{w / 2.0F, h / 2.0F, h * depth};
   }

   private static double flatU(double gx, float cx, float d) {
      double rad = Math.toRadians(angle);
      double ca = Math.cos(rad), sa = Math.sin(rad);
      double p = gx - cx;
      double den = d * ca - p * sa;
      if (Math.abs(den) < 1.0E-4) den = den < 0 ? -1.0E-4 : 1.0E-4;
      return p * d / den;
   }

   /** Undoes the Beside You move and shrink. */
   private static double unshiftX(double gx, float cx) {
      return (gx - cx - shift) / zoom + cx;
   }

   public static double flatX(double gx) {
      float[] f = frame();
      return f[0] + flatU(unshiftX(gx, f[0]), f[0], f[2]);
   }

   public static double flatY(double gx, double gy) {
      float[] f = frame();
      double u = flatU(unshiftX(gx, f[0]), f[0], f[2]);
      double s = f[2] / (f[2] + u * Math.sin(Math.toRadians(angle)));
      double y = (gy - f[1]) / zoom + f[1];
      return f[1] + (y - f[1]) / s;
   }
}
