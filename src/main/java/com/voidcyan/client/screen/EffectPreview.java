package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.module.EffectStyles;
import com.voidcyan.client.module.HitParticleManager;
import com.voidcyan.client.module.PlayerEffectRenderer;
import com.voidcyan.client.module.PlayerTrailManager;
import com.voidcyan.client.module.indicator.AttackIndicator;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

/**
 * Live previews of the Player Effect and the Attack Aura, played on your own skin. Works on the menus too (no world
 * needed): the model comes from the skin widget renderer and the effects are flat GUI drawings of what the world
 * versions do. Used as a row at the top of those settings and by the first-launch tour.
 */
public final class EffectPreview {
   /** What a preview shows: all of the Player Effect, the Attack Aura, or one Player Effect part forced on. */
   public static final int PLAYER_EFFECT = 0, ATTACK_AURA = 1, GROUND = 2, JUMP = 3, HITS = 4, TRAIL = 5;
   /** The Attack Aura styles in the order the settings list them. */
   public static final String[] AURA_STYLES = {"CLASSIC", "LOCKON", "ORBS", "SPIRAL", "HOLOGRAM", "PLUS", "HELIX", "ATOM", "SIGIL", "CROWN", "CAGE", "VORTEX", "PULSE",
      "SCOPE"};
   private static final float PI = (float)Math.PI, TAU = PI * 2.0F, SQUASH = 0.3F;
   private static final long START = System.currentTimeMillis();
   private static PlayerEntityModel wideModel, slimModel;
   private static Supplier<SkinTextures> menuSkin;
   // Drag to turn: hold the left button on a preview and move the mouse; right-click puts it back
   private static boolean dragging, manual, wasLeft, wasRight, hovering;
   private static double lastMx, lastMy;
   private static float grabYaw, dragYaw, pitch = -5.0F;
   /** How flat the ground looks (negative = seen from below) and how tall things stand, for the current tilt. */
   private static float squash = SQUASH, tall = 1.0F;

   private EffectPreview() {
   }

   /** A settings row holding the preview. */
   static BaseSettingsScreen.CustomRow row(int kind) {
      return new BaseSettingsScreen.CustomRow() {
         @Override
         public int height() {
            return 158;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            draw(ctx, kind, x + 4, y + 6, w - 8, 146);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      };
   }

   public static void draw(DrawContext c, int kind, int x, int y, int w, int h) {
      if (kind == ATTACK_AURA) attackAura(c, x, y, w, h);
      else if (kind == TRAIL) trail(c, x, y, w, h);
      else playerEffect(c, x, y, w, h, kind);
   }

   // ---- Turning the view ----------------------------------------------------------------------------------------

   /** Reads the mouse over the box and turns the view while the left button is held on it; right-click resets. */
   private static void input(DrawContext c, int x, int y, int w, int h, float autoYaw) {
      MinecraftClient mc = MinecraftClient.getInstance();
      hovering = false;
      if (mc.currentScreen == null) {
         dragging = false;
         return;
      }
      Matrix3x2fStack m = c.getMatrices();
      Vector2f a = m.transformPosition(x, y, new Vector2f()), b = m.transformPosition(x + w, y + h, new Vector2f());
      double mx = mc.mouse.getScaledX(mc.getWindow()), my = mc.mouse.getScaledY(mc.getWindow());
      hovering = mx >= Math.min(a.x, b.x) && mx < Math.max(a.x, b.x) && my >= Math.min(a.y, b.y) && my < Math.max(a.y, b.y);
      long win = mc.getWindow().getHandle();
      boolean left = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
      boolean right = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
      if (left && !wasLeft && hovering) {
         dragging = true;
         if (!manual) {
            manual = true;
            grabYaw = autoYaw;
            dragYaw = 0.0F;
         }
         lastMx = mx;
         lastMy = my;
      }
      if (!left) dragging = false;
      if (dragging) {
         dragYaw += (float)(mx - lastMx) * 2.0F;
         pitch = MathHelper.clamp(pitch - (float)(my - lastMy) * 2.0F, -50.0F, 50.0F);
         lastMx = mx;
         lastMy = my;
      }
      if (right && !wasRight && hovering) {
         manual = false;
         dragging = false;
         dragYaw = 0.0F;
         pitch = -5.0F;
      }
      wasLeft = left;
      wasRight = right;
      // Seen from higher up the ground opens up and things look shorter; the default keeps the old look
      float e = -pitch;
      float eff = (e + 12.5F * Math.max(0.0F, 1.0F - Math.abs(e - 5.0F) / 45.0F)) * PI / 180.0F;
      squash = MathHelper.sin(eff);
      tall = MathHelper.cos(eff) / MathHelper.cos(17.5F * PI / 180.0F);
   }

   /** Done drawing a preview: the shared helpers go back to the plain view for anyone else using them. */
   private static void endView() {
      squash = SQUASH;
      tall = 1.0F;
   }

   /** The model's turn: its own slow sway until you grab it, then wherever you left it. */
   private static float yaw(float autoYaw) {
      return manual ? grabYaw + dragYaw : autoYaw;
   }

   /** Extra turn (radians) for things circling the player, so they turn with the model when you drag. */
   private static float spin() {
      return manual ? -dragYaw * PI / 180.0F : 0.0F;
   }

   /** Where feet placed at feetY show up once the view tilts (the model turns about the middle of its box). */
   private static float tiltedFeet(float feetY, float modelPx) {
      float half = modelPx / 0.913F * 0.5F;
      return feetY - half + half * MathHelper.cos(pitch * PI / 180.0F) / MathHelper.cos(5.0F * PI / 180.0F);
   }

   /** A faint how-to line at the bottom while the mouse is over a preview. */
   private static void hint(DrawContext c, TextRenderer tr, int x, int y, int w, int h) {
      if (!hovering || dragging) return;
      String s = manual ? "Drag to turn \u00b7 Right-click to reset" : "Hold and drag to turn";
      if (tr.getWidth(s) > w - 12) s = "Drag to turn";
      c.drawText(tr, s, x + (w - tr.getWidth(s)) / 2, y + h - 11, 0x99B4BAC6, false);
   }

   // ---- Player Effect -------------------------------------------------------------------------------------------

   public static void playerEffect(DrawContext c, int x, int y, int w, int h) {
      playerEffect(c, x, y, w, h, PLAYER_EFFECT);
   }

   /** focus GROUND / JUMP / HITS shows that part even while it is off (its own settings page); PLAYER_EFFECT shows what is on. */
   public static void playerEffect(DrawContext c, int x, int y, int w, int h, int focus) {
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      int prgb = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      stage(c, x, y, w, h);
      float t = secs();
      float autoYaw = 25.0F + 30.0F * MathHelper.sin(t * 0.55F);
      input(c, x, y, w, h, autoYaw);
      float cx = x + w / 2.0F, feetY = y + h - 20;
      // Room for the hop too, so the head never leaves the box
      float modelPx = Math.min((h - 28) / 1.16F, w * 0.9F), bp = modelPx / 1.9F;
      float floorY = tiltedFeet(feetY, modelPx);
      float maxR = w * 0.46F, sq = Math.abs(squash);
      boolean ground = VoidCyanClient.playerEffectGround || focus == GROUND;
      boolean jump = VoidCyanClient.jumpEffectEnabled || focus == JUMP;
      boolean hits = VoidCyanClient.hitParticlesEnabled || focus == HITS;
      // Nothing on: a dim circle so the stage still shows what the module does
      boolean faint = focus == PLAYER_EFFECT && !ground && !jump && !hits;
      if (faint) ground = true;
      // One loop: hop (and its ring), then a hit (and its particles)
      float cycle = 3.2F, ct = t % cycle, hopDur = 0.5F, hitAt = 1.35F;
      float hop = jump && ct < hopDur ? MathHelper.sin(PI * ct / hopDur) : 0.0F;
      float lift = hop * bp * 0.3F;

      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      floor(c, cx, floorY, w, bp, prgb, 1.0F - hop * 0.6F);
      if (ground) {
         int col = PlayerEffectRenderer.pickColor(VoidCyanClient.playerEffectUseTheme, VoidCyanClient.playerEffectRed, VoidCyanClient.playerEffectGreen, VoidCyanClient.playerEffectBlue);
         float pulse = 0.88F + 0.12F * MathHelper.sin(t * 2.4F);
         float r = Math.min(maxR, VoidCyanClient.playerEffectSize * 0.5F * bp * pulse);
         float op = MathHelper.clamp(VoidCyanClient.playerEffectOpacity, 0.0F, 1.0F) * (faint ? 0.35F : 1.0F);
         sprite(c, CosmeticTextures.glow(), cx, floorY, r * 1.15F, r * 1.15F * sq, 0.0F, argb(col, op * 0.22F));
         disc(c, EffectStyles.circle(VoidCyanClient.playerEffectStyle).texture(), cx, floorY, r, t * VoidCyanClient.playerEffectSpin * 0.9F + spin(), argb(col, op));
      }
      if (jump) {
         float jt = ct / Math.max(0.2F, VoidCyanClient.jumpEffectDuration);
         if (jt < 1.0F) {
            int col = PlayerEffectRenderer.pickColor(VoidCyanClient.jumpEffectUseTheme, VoidCyanClient.jumpEffectRed, VoidCyanClient.jumpEffectGreen, VoidCyanClient.jumpEffectBlue);
            float ease = 1.0F - (1.0F - jt) * (1.0F - jt);
            float r = Math.min(w * 0.48F, VoidCyanClient.jumpEffectSize * 0.5F * bp * (0.12F + 0.88F * ease));
            float al = (float)Math.pow(1.0F - jt, 1.4F) * Math.min(1.0F, jt * 8.0F) * 0.95F;
            Identifier tex = EffectStyles.jump(VoidCyanClient.jumpEffectStyle).texture();
            if (EffectStyles.jumpGlows(VoidCyanClient.jumpEffectStyle)) sprite(c, CosmeticTextures.glow(), cx, floorY, r * 1.1F, r * 1.1F * sq, 0.0F, argb(col, al * 0.35F));
            disc(c, tex, cx, floorY, r, jt * 2.2F + spin(), argb(col, al));
            disc(c, tex, cx, floorY, r * 0.62F, -jt * 2.2F + spin(), argb(col, al * 0.6F));
         }
      }
      c.createNewRootLayer();
      model(c, cx, feetY - lift, modelPx, yaw(autoYaw), pitch);
      c.createNewRootLayer();
      if (hits) hitParticles(c, cx, floorY - bp * 1.1F * tall, bp, ct - hitAt, (long)(t / cycle));
      c.disableScissor();
      hint(c, tr, x, y, w, h);
      endView();

      String name;
      boolean on = VoidCyanClient.isPlayerEffectEnabled;
      switch (focus) {
         case GROUND -> {
            name = EffectStyles.circle(VoidCyanClient.playerEffectStyle).name();
            on &= VoidCyanClient.playerEffectGround;
         }
         case JUMP -> {
            name = EffectStyles.jump(VoidCyanClient.jumpEffectStyle).name();
            on &= VoidCyanClient.jumpEffectEnabled;
         }
         case HITS -> {
            name = EffectStyles.hit(VoidCyanClient.hitParticleStyle).name();
            on &= VoidCyanClient.hitParticlesEnabled;
         }
         default -> name = VoidCyanClient.playerEffectGround ? EffectStyles.circle(VoidCyanClient.playerEffectStyle).name() : "Player Effect";
      }
      header(c, tr, x, y, w, name, on, prgb);
   }

   private static void hitParticles(DrawContext c, float ox, float oy, float bp, float since, long seed) {
      if (since < 0.0F) return;
      int style = Math.floorMod(VoidCyanClient.hitParticleStyle, EffectStyles.HIT.length);
      EffectStyles.Style st = EffectStyles.hit(style);
      int tint = style == HitParticleManager.SHARD ? 0xFF000000 | VoidCyanClient.hitParticleShardColor : 0xFFFFFFFF;
      Random rnd = new Random(seed * 31L + 7L);
      int n = Math.max(1, Math.min(14, VoidCyanClient.hitParticleCount));
      float base = bp * 0.15F * Math.max(0.3F, VoidCyanClient.hitParticleSize);
      float aspect = (float)st.width() / Math.max(1, st.height());
      float hw = aspect >= 1.0F ? base : base * aspect, hh = aspect >= 1.0F ? base / aspect : base;
      for (int i = 0; i < n; i++) {
         float life = 1.0F + rnd.nextFloat() * 0.5F;
         float vx = (rnd.nextFloat() * 2.0F - 1.0F) * 1.5F, vy = 2.0F + rnd.nextFloat() * 1.5F;
         float spin = (rnd.nextFloat() * 2.0F - 1.0F) * 3.0F;
         float jx = (rnd.nextFloat() - 0.5F) * 0.3F, jy = (rnd.nextFloat() - 0.5F) * 0.3F;
         if (since > life) continue;
         float px = ox + (jx + vx * since) * bp;
         float py = oy + (jy - vy * since + 3.5F * since * since) * bp;
         float k = since / life;
         float a = k < 0.7F ? 1.0F : 1.0F - (k - 0.7F) / 0.3F;
         float grow = Math.min(1.0F, since * 10.0F);
         sprite(c, st.texture(), px, py, hw * grow, hh * grow, spin * since, (int)(a * (tint >>> 24)) << 24 | tint & 0xFFFFFF);
      }
   }

   // ---- Attack Aura ---------------------------------------------------------------------------------------------

   public static void attackAura(DrawContext c, int x, int y, int w, int h) {
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      int prgb = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      stage(c, x, y, w, h);
      Aura a = new Aura();
      a.t = secs();
      float autoYaw = 20.0F + 25.0F * MathHelper.sin(a.t * 0.45F);
      input(c, x, y, w, h, autoYaw);
      a.cx = x + w / 2.0F;
      a.style = styleKey(VoidCyanClient.attackIndicatorStyle);
      float feetY = y + h - 20;
      float modelPx = Math.min(h - 40, w * 0.9F) * ("CROWN".equals(a.style) || "SIGIL".equals(a.style) ? 0.84F : 1.0F);
      a.floorY = tiltedFeet(feetY, modelPx);
      a.bp = modelPx / 1.9F;
      a.sq = squash;
      a.vk = tall;
      a.spin = spin();
      a.op = MathHelper.clamp(VoidCyanClient.targetIndicatorOpacity, 0.08F, 1.0F);
      a.glow = VoidCyanClient.attackIndicatorGlow;
      float since = a.t % 2.2F;
      a.flash = VoidCyanClient.attackIndicatorHitFlash ? (float)Math.exp(-since * 7.0F) : 0.0F;
      a.pop = 1.0F + 0.14F * a.flash;
      String pos = VoidCyanClient.targetIndicatorPosition == null ? "MIDDLE" : VoidCyanClient.targetIndicatorPosition.toUpperCase();
      a.posY = switch (pos) {
         case "ABOVE" -> a.floorY - a.bp * 2.15F * a.vk;
         case "UNDER" -> a.floorY - a.bp * 0.06F * a.vk;
         default -> a.floorY - a.bp * 0.95F * a.vk;
      };

      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      floor(c, a.cx, a.floorY, w, a.bp, prgb, 1.0F);
      a.draw(c, false);
      c.createNewRootLayer();
      model(c, a.cx, feetY, modelPx, yaw(autoYaw), pitch);
      c.createNewRootLayer();
      a.draw(c, true);
      if (a.flash > 0.03F) glow(c, a.cx, a.floorY - a.bp * a.vk, a.bp * 0.6F, 0xFFFFFF, a.flash * 0.3F);
      c.disableScissor();
      hint(c, tr, x, y, w, h);
      endView();

      header(c, tr, x, y, w, styleLabel(a.style), VoidCyanClient.attackIndicatorEnabled, prgb);
   }

   /** Folds the saved style ids (old names included) into the ones the settings offer. */
   public static String styleKey(String s) {
      if (s == null) return "CLASSIC";
      return switch (s.toUpperCase()) {
         case "LEGACY", "CLASSIC" -> "CLASSIC";
         case "SOUL", "ORBS" -> "ORBS";
         case "TOPKA", "LINES", "HOLOGRAM", "SCANNER" -> "HOLOGRAM";
         case "LOCKON", "LOCK-ON", "BRACKETS" -> "LOCKON";
         case "SPIRAL", "PLUS", "HELIX", "ATOM", "SIGIL", "CROWN", "CAGE", "VORTEX", "PULSE", "SCOPE" -> s.toUpperCase();
         default -> "CLASSIC";
      };
   }

   public static String styleLabel(String key) {
      return switch (styleKey(key)) {
         case "LOCKON" -> "Lock-On";
         case "ORBS" -> "Orbs";
         case "SPIRAL" -> "Spiral";
         case "HOLOGRAM" -> "Hologram";
         case "PLUS" -> "Plus";
         case "HELIX" -> "Helix";
         case "ATOM" -> "Atom";
         case "SIGIL" -> "Sigil";
         case "CROWN" -> "Crown";
         case "CAGE" -> "Cage";
         case "VORTEX" -> "Vortex";
         case "PULSE" -> "Pulse";
         case "SCOPE" -> "Scope";
         default -> "Classic";
      };
   }

   /** The aura color at a spot along the effect (0..1), following the chosen color mode. */
   static int auraColor(float pos, float t) {
      String mode = VoidCyanClient.targetIndicatorColorMode == null ? "RAINBOW" : VoidCyanClient.targetIndicatorColorMode.toUpperCase();
      int c1 = VoidCyanClient.targetIndicatorColor1 & 0xFFFFFF, c2 = VoidCyanClient.targetIndicatorColor2 & 0xFFFFFF;
      return switch (mode) {
         case "1 COLOR", "ONE COLOR" -> c1;
         case "2 COLORS", "TWO COLORS" -> GuiStyle.blend(c1, c2, 0.5F + 0.5F * MathHelper.sin((pos + t * 0.3F) * TAU));
         case "HEALTH" -> {
            float hp = 0.5F + 0.5F * MathHelper.sin(t * 0.7F);
            yield hp > 0.5F ? GuiStyle.blend(0xFFD23B, 0x3BFF6A, (hp - 0.5F) * 2.0F) : GuiStyle.blend(0xFF3B3B, 0xFFD23B, hp * 2.0F);
         }
         default -> MathHelper.hsvToRgb(((pos + t * 0.15F) % 1.0F + 1.0F) % 1.0F, 0.7F, 1.0F) & 0xFFFFFF;
      };
   }

   /** One frame of the aura: the parts behind the body, then (front = true) the parts in front of it. */
   private static final class Aura {
      float t, cx, floorY, bp, posY, op, pop, flash;
      /** Ground squash, height factor and extra turn from the view. */
      float sq = SQUASH, vk = 1.0F, spin;
      boolean glow;
      String style;

      int col(float pos) {
         return auraColor(pos, this.t);
      }

      void draw(DrawContext c, boolean front) {
         switch (this.style) {
            case "LOCKON" -> { if (front) this.lockOn(c); }
            case "ORBS" -> this.orbs(c, front);
            case "SPIRAL" -> this.spiral(c, front);
            case "HOLOGRAM" -> { if (front) this.hologram(c); }
            case "PLUS" -> { if (front) this.plus(c); }
            case "HELIX" -> this.helix(c, front);
            case "ATOM" -> this.atom(c, front);
            case "SIGIL" -> this.sigil(c, front);
            case "CROWN" -> this.crown(c, front);
            case "CAGE" -> this.cage(c, front);
            case "VORTEX" -> this.vortex(c, front);
            case "PULSE" -> this.pulse(c, front);
            case "SCOPE" -> { if (front) this.scope(c); }
            default -> { if (front) this.classic(c); }
         }
      }

      void classic(DrawContext c) {
         float half = this.bp * 0.42F * Math.max(20, VoidCyanClient.attackIndicatorLegacyScale) / 60.0F * this.pop;
         float ang = this.t * VoidCyanClient.attackIndicatorLegacyRollSpeed / 70.0F * 1.4F;
         int col = this.col(this.t * 0.25F);
         if (this.glow) glow(c, this.cx, this.posY, half * 1.35F, col, this.op * 0.35F);
         sprite(c, AttackIndicator.getTargetRenderTexture(), this.cx, this.posY, half, half, ang, argb(col, this.op));
      }

      void lockOn(DrawContext c) {
         float breathe = 2.0F * MathHelper.sin(this.t * 3.0F) + (this.pop - 1.0F) * 30.0F;
         float hw = this.bp * 0.48F + breathe, top = this.floorY - this.bp * 1.98F * this.vk - breathe, bot = this.floorY + 2.0F + breathe;
         float l = this.bp * 0.32F * MathHelper.clamp(VoidCyanClient.targetIndicatorLineLength, 0.3F, 3.0F);
         float th = Math.max(1.0F, VoidCyanClient.targetIndicatorLineThickness * 0.75F);
         float[][] corners = {{this.cx - hw, top, 1, 1}, {this.cx + hw, top, -1, 1}, {this.cx + hw, bot, -1, -1}, {this.cx - hw, bot, 1, -1}};
         for (int i = 0; i < 4; i++) {
            float px = corners[i][0], py = corners[i][1], dx = corners[i][2], dy = corners[i][3];
            int col = this.col(i * 0.25F + this.t * 0.2F);
            if (this.glow) glow(c, px, py, l * 0.9F, col, this.op * 0.25F);
            rectF(c, dx > 0 ? px : px - l, dy > 0 ? py : py - th, l, th, argb(col, this.op));
            rectF(c, dx > 0 ? px : px - th, dy > 0 ? py : py - l, th, l, argb(col, this.op));
         }
      }

      void orbs(DrawContext c, boolean front) {
         String type = VoidCyanClient.targetIndicatorOrbType == null ? "ORBS" : VoidCyanClient.targetIndicatorOrbType.toUpperCase();
         if (type.equals("RINGS")) {
            for (int i = 0; i < 3; i++) {
               float f = (this.t * 0.35F + i / 3.0F) % 1.0F;
               float ry = this.floorY - f * this.bp * 1.95F * this.vk;
               float rad = this.bp * 0.62F;
               ring(c, this.cx, ry, rad, rad * this.sq, this.col(f), this.op * MathHelper.sin(f * PI), front, Math.max(1.0F, this.bp * 0.035F));
            }
            return;
         }
         boolean amethyst = type.equals("AMETHYST") || type.equals("SHARDS");
         boolean runes = type.equals("RUNES");
         int n = Math.max(1, Math.min(12, amethyst ? VoidCyanClient.amethystFloatCount : VoidCyanClient.orbCount));
         float rad = this.bp * 0.72F;
         for (int i = 0; i < n; i++) {
            float ang = this.t * 1.8F + i * TAU / n + this.spin;
            float depth = MathHelper.sin(ang);
            if (depth >= 0.0F != front) continue;
            float near = 0.8F + 0.2F * depth;
            float sx = this.cx + MathHelper.cos(ang) * rad;
            float sy = this.posY + depth * rad * this.sq + MathHelper.sin(this.t * 2.2F + i) * this.bp * 0.06F;
            int col = this.col(i / (float)n);
            if (amethyst) {
               if (this.glow) glow(c, sx, sy, this.bp * 0.2F * near, 0xB070FF, this.op * 0.45F);
               diamond(c, sx, sy, this.bp * 0.06F * near, this.bp * 0.14F * near, MathHelper.sin(this.t + i) * 0.3F, argb(GuiStyle.blend(0xC08CFF, col, 0.25F), this.op));
            } else if (runes) {
               if (this.glow) glow(c, sx, sy, this.bp * 0.2F * near, col, this.op * 0.4F);
               square(c, sx, sy, this.bp * 0.09F * near, this.t * 2.0F + i, Math.max(1.0F, this.bp * 0.025F), argb(col, this.op));
            } else {
               for (int k = 4; k >= 1; k--) {
                  float pa = ang - k * 0.13F;
                  glow(c, this.cx + MathHelper.cos(pa) * rad, this.posY + MathHelper.sin(pa) * rad * this.sq, this.bp * 0.07F * near * (1.0F - k * 0.15F), col, this.op * (0.5F - k * 0.1F));
               }
               if (this.glow) glow(c, sx, sy, this.bp * 0.24F * near, col, this.op * 0.55F);
               glow(c, sx, sy, this.bp * 0.09F * near, GuiStyle.blend(col, 0xFFFFFF, 0.55F), this.op);
            }
         }
      }

      void spiral(DrawContext c, boolean front) {
         int n = 46;
         float rad = this.bp * 0.62F, s = Math.max(1.2F, this.bp * 0.05F);
         for (int k = 0; k < n; k++) {
            float f = k / (n - 1.0F);
            float ang = f * TAU * 2.2F + this.t * 2.6F + this.spin;
            float depth = MathHelper.sin(ang);
            if (depth >= 0.0F != front) continue;
            float wave = ((f - this.t * 0.45F) % 1.0F + 1.0F) % 1.0F;
            float bright = 0.25F + 0.75F * (float)Math.pow(1.0F - wave, 3.0F);
            float sx = this.cx + MathHelper.cos(ang) * rad;
            float sy = this.floorY - (this.bp * 0.05F + f * this.bp * 1.9F) * this.vk + depth * rad * this.sq;
            int col = this.col(f);
            if (this.glow && bright > 0.7F) glow(c, sx, sy, s * 3.5F, col, this.op * 0.35F * bright);
            dot(c, sx, sy, s * (0.85F + 0.15F * depth), col, this.op * bright);
         }
      }

      void helix(DrawContext c, boolean front) {
         int n = 36;
         float rad = this.bp * 0.5F, s = Math.max(1.2F, this.bp * 0.05F);
         for (int k = 0; k < n; k++) {
            float f = k / (n - 1.0F);
            float y = this.floorY - f * this.bp * 1.95F * this.vk;
            float tilt = this.sq * 0.83F;
            float[] xs = new float[2], ds = new float[2];
            for (int strand = 0; strand < 2; strand++) {
               float ang = f * TAU * 1.5F + this.t * 2.2F + strand * PI + this.spin;
               ds[strand] = MathHelper.sin(ang);
               xs[strand] = this.cx + MathHelper.cos(ang) * rad;
               if (ds[strand] >= 0.0F != front) continue;
               int col = this.col(f + strand * 0.5F);
               if (this.glow) glow(c, xs[strand], y + ds[strand] * rad * tilt, s * 3.0F, col, this.op * 0.25F);
               dot(c, xs[strand], y + ds[strand] * rad * tilt, s, col, this.op);
            }
            if (k % 5 == 2) {
               for (int r = 1; r < 6; r++) {
                  float u = r / 6.0F, d = ds[0] + (ds[1] - ds[0]) * u;
                  if (d >= 0.0F != front) continue;
                  dot(c, xs[0] + (xs[1] - xs[0]) * u, y + d * rad * tilt, s * 0.6F, this.col(f), this.op * 0.45F);
               }
            }
         }
      }

      void atom(DrawContext c, boolean front) {
         float rx = this.bp * 0.8F, ry = this.bp * 0.26F, s = Math.max(1.0F, this.bp * 0.03F);
         for (int o = 0; o < 3; o++) {
            float tilt = o * PI / 3.0F + this.t * 0.15F;
            float ct = MathHelper.cos(tilt), st = MathHelper.sin(tilt);
            int col = this.col(o / 3.0F);
            for (int k = 0; k < 48; k++) {
               float p = k * TAU / 48.0F, d = MathHelper.sin(p);
               if (d >= 0.0F != front) continue;
               float lx = MathHelper.cos(p) * rx, ly = d * ry;
               dot(c, this.cx + lx * ct - ly * st, this.posY + lx * st + ly * ct, s, col, this.op * 0.35F);
            }
            float pe = this.t * 2.4F * (1.0F + o * 0.15F) + o * 2.0F + this.spin, de = MathHelper.sin(pe);
            if (de >= 0.0F != front) continue;
            float lx = MathHelper.cos(pe) * rx, ly = de * ry;
            float ex = this.cx + lx * ct - ly * st, ey = this.posY + lx * st + ly * ct;
            if (this.glow) glow(c, ex, ey, this.bp * 0.2F, col, this.op * 0.5F);
            glow(c, ex, ey, this.bp * 0.08F, GuiStyle.blend(col, 0xFFFFFF, 0.5F), this.op);
         }
         if (front) glow(c, this.cx, this.posY, this.bp * 0.14F * this.pop, GuiStyle.blend(this.col(0.0F), 0xFFFFFF, 0.4F), this.op * 0.8F);
      }

      void hologram(DrawContext c) {
         float hw = this.bp * 0.42F, top = this.floorY - this.bp * 1.98F * this.vk, bot = this.floorY;
         int col = this.col(this.t * 0.2F);
         rectF(c, this.cx - hw, top, hw * 2.0F, bot - top, argb(col, this.op * 0.1F));
         float gap = Math.max(2.0F, this.bp * 0.08F), lh = Math.max(0.6F, this.bp * 0.012F);
         for (float yy = top; yy < bot; yy += gap) rectF(c, this.cx - hw, yy, hw * 2.0F, lh, argb(col, this.op * 0.14F));
         float f = 0.5F - 0.5F * MathHelper.cos(this.t * 1.6F), sy = bot - f * (bot - top);
         if (this.glow) sprite(c, CosmeticTextures.glow(), this.cx, sy, hw * 1.4F, this.bp * 0.12F, 0.0F, argb(col, this.op * 0.5F));
         rectF(c, this.cx - hw - 3.0F, sy - 0.75F, hw * 2.0F + 6.0F, 1.5F, argb(GuiStyle.blend(col, 0xFFFFFF, 0.4F), this.op));
         float l = this.bp * 0.14F, th = 1.0F;
         rectF(c, this.cx - hw, top, l, th, argb(col, this.op));
         rectF(c, this.cx - hw, top, th, l, argb(col, this.op));
         rectF(c, this.cx + hw - l, top, l, th, argb(col, this.op));
         rectF(c, this.cx + hw - th, top, th, l, argb(col, this.op));
         rectF(c, this.cx - hw, bot - th, l, th, argb(col, this.op));
         rectF(c, this.cx - hw, bot - l, th, l, argb(col, this.op));
         rectF(c, this.cx + hw - l, bot - th, l, th, argb(col, this.op));
         rectF(c, this.cx + hw - th, bot - l, th, l, argb(col, this.op));
      }

      void plus(DrawContext c) {
         float half = this.bp * 0.55F * MathHelper.clamp(VoidCyanClient.targetIndicatorLineLength, 0.3F, 3.0F) * this.pop;
         float th = Math.max(1.2F, this.bp * 0.05F * VoidCyanClient.targetIndicatorLineThickness);
         float sweep = this.t * 0.25F;
         int c0 = this.col(sweep), c2 = this.col(sweep + 0.5F);
         if (this.glow) glow(c, this.cx, this.posY, half * 1.5F, GuiStyle.blend(c0, c2, 0.5F), this.op * 0.35F);
         rectF(c, this.cx - half, this.posY - th / 2.0F, half * 2.0F, th, argb(c0, this.op));
         rectF(c, this.cx - th / 2.0F, this.posY - half, th, half * 2.0F, argb(c2, this.op));
         float core = Math.max(0.6F, th * 0.35F);
         rectF(c, this.cx - half, this.posY - core / 2.0F, half * 2.0F, core, argb(0xFFFFFF, this.op * 0.7F));
         rectF(c, this.cx - core / 2.0F, this.posY - half, core, half * 2.0F, argb(0xFFFFFF, this.op * 0.7F));
      }

      /** A straight line lying flat at baseY (x right, z toward the viewer, in pixels): only the part on the asked side. */
      void flatLine(DrawContext c, float x1, float z1, float x2, float z2, float baseY, boolean front, float th, int argb) {
         if (z1 >= 0.0F != z2 >= 0.0F) {
            float u = z1 / (z1 - z2), mx = x1 + (x2 - x1) * u;
            if (z1 >= 0.0F == front) {
               x2 = mx;
               z2 = 0.0F;
            } else {
               x1 = mx;
               z1 = 0.0F;
            }
         } else if (z1 >= 0.0F != front) {
            return;
         }
         seg(c, this.cx + x1, baseY + z1 * this.sq, this.cx + x2, baseY + z2 * this.sq, th, argb);
      }

      /** A regular polygon lying flat at baseY, n corners on radius r turned by rot. */
      void flatPolygon(DrawContext c, float r, int n, float rot, float baseY, boolean front, float th, float al, float shift) {
         for (int k = 0; k < n; k++) {
            float a1 = rot + k * TAU / n, a2 = rot + (k + 1) * TAU / n;
            this.flatLine(c, MathHelper.cos(a1) * r, MathHelper.sin(a1) * r, MathHelper.cos(a2) * r, MathHelper.sin(a2) * r, baseY, front, th,
               argb(this.col(k / (float)n + shift + this.t * 0.2F), al));
         }
      }

      void sigil(DrawContext c, boolean front) {
         float rad = this.bp * 0.95F * this.pop, s = Math.max(1.0F, this.bp * 0.03F);
         float spin = this.t * 0.38F + this.spin, g = this.floorY;
         oval(c, this.cx, g, rad, rad * this.sq, this.col(this.t * 0.15F), this.op, front, s * 1.2F);
         oval(c, this.cx, g, rad * 0.74F, rad * 0.74F * this.sq, this.col(this.t * 0.15F + 0.4F), this.op * 0.7F, front, s);
         this.flatPolygon(c, rad * 0.74F, 4, spin, g, front, s, this.op * 0.9F, 0.0F);
         this.flatPolygon(c, rad * 0.74F, 4, spin + PI / 4.0F, g, front, s, this.op * 0.9F, 0.5F);
         // The small seal over the head, turning the other way
         float top = this.floorY - this.bp * 2.2F * this.vk, rt = rad * 0.5F;
         oval(c, this.cx, top, rt, rt * this.sq, this.col(this.t * 0.15F + 0.2F), this.op * 0.9F, front, s);
         this.flatPolygon(c, rt * 0.92F, 3, -spin * 1.6F, top, front, s, this.op * 0.8F, 0.2F);
         // Four beams joining them, a spark running up each
         for (int k = 0; k < 4; k++) {
            float ang = spin + k * PI / 2.0F, d = MathHelper.sin(ang);
            if (d >= 0.0F != front) continue;
            float bx = this.cx + MathHelper.cos(ang) * rad * 0.74F, by = g + d * rad * 0.74F * this.sq;
            float tx = this.cx + MathHelper.cos(ang) * rt, ty = top + d * rt * this.sq;
            int col = this.col(k / 4.0F + this.t * 0.15F);
            seg(c, bx, by, tx, ty, s * 0.8F, argb(col, this.op * 0.35F));
            float u = (this.t * 0.6F + k / 4.0F) % 1.0F;
            float px = bx + (tx - bx) * u, py = by + (ty - by) * u, al = MathHelper.sin(u * PI);
            if (this.glow) glow(c, px, py, s * 4.0F, col, this.op * 0.5F * al);
            dot(c, px, py, s * 1.4F, GuiStyle.blend(col, 0xFFFFFF, 0.5F), this.op * al);
         }
      }

      void crown(DrawContext c, boolean front) {
         float r = this.bp * 0.36F * this.pop, s = Math.max(1.0F, this.bp * 0.03F);
         float y0 = this.floorY - (this.bp * 2.12F + this.bp * 0.05F * MathHelper.sin(this.t * 2.2F)) * this.vk;
         float spin = this.t * 0.6F + this.spin;
         oval(c, this.cx, y0, r, r * this.sq, this.col(this.t * 0.15F), this.op, front, s * 1.5F);
         for (int k = 0; k < 8; k++) {
            float ang = spin + k * TAU / 8.0F, d = MathHelper.sin(ang);
            if (d >= 0.0F != front) continue;
            float bx = this.cx + MathHelper.cos(ang) * r, by = y0 + d * r * this.sq;
            float sh = this.bp * (k % 2 == 0 ? 0.26F : 0.15F) * this.pop;
            float half = Math.max(1.0F, r * 0.28F * (0.35F + 0.65F * Math.abs(d)));
            int col = this.col(k / 8.0F + this.t * 0.15F);
            for (float yy = 0.0F; yy < sh; yy += 1.0F) {
               float wv = half * (1.0F - yy / sh);
               rectF(c, bx - wv, by - yy - 1.0F, wv * 2.0F, 1.0F, argb(GuiStyle.blend(col, 0xFFFFFF, 0.6F * yy / sh), this.op * (0.85F + 0.15F * yy / sh)));
            }
            if (this.glow) glow(c, bx, by - sh, s * (k % 2 == 0 ? 4.5F : 3.0F), col, this.op * 0.6F);
            if (k % 2 == 0) dot(c, bx, by - sh, s * 1.5F, 0xFFFFFF, this.op);
         }
      }

      void cage(DrawContext c, boolean front) {
         float r = this.bp * 0.66F * this.pop, s = Math.max(1.0F, this.bp * 0.025F);
         float bot = this.floorY, top = this.floorY - this.bp * 2.05F * this.vk;
         oval(c, this.cx, bot, r, r * this.sq, this.col(this.t * 0.15F), this.op, front, s * 1.4F);
         oval(c, this.cx, top, r, r * this.sq, this.col(this.t * 0.15F + 0.3F), this.op, front, s * 1.4F);
         oval(c, this.cx, (bot + top) / 2.0F, r, r * this.sq, this.col(this.t * 0.15F + 0.6F), this.op * 0.3F, front, s);
         int n = 10;
         for (int k = 0; k < n; k++) {
            float ang = this.t * 0.35F + this.spin + k * TAU / n, d = MathHelper.sin(ang);
            if (d >= 0.0F != front) continue;
            float x = this.cx + MathHelper.cos(ang) * r, b = bot + d * r * this.sq, tp = top + d * r * this.sq;
            int col = this.col(k / (float)n + this.t * 0.15F);
            rectF(c, x - s / 2.0F, tp, s, b - tp, argb(col, this.op * 0.45F));
            float u = ((this.t * 0.8F - k / (float)n) % 1.0F + 1.0F) % 1.0F;
            float ly = b + (tp - b) * u, tail = (b - tp) * 0.2F;
            for (int j = 0; j < 6; j++) {
               rectF(c, x - s * 0.8F, ly + j * tail / 6.0F, s * 1.6F, tail / 6.0F + 0.5F, argb(GuiStyle.blend(col, 0xFFFFFF, 0.5F), this.op * (1.0F - j / 6.0F)));
            }
            if (this.glow) glow(c, x, ly, s * 5.0F, col, this.op * 0.55F * MathHelper.sin(u * PI));
         }
      }

      void vortex(DrawContext c, boolean front) {
         float r0 = this.bp * 0.62F * this.pop, s = Math.max(1.0F, this.bp * 0.035F), hh = this.bp * 2.25F * this.vk;
         oval(c, this.cx, this.floorY, r0 * 0.55F, r0 * 0.55F * this.sq, this.col(this.t * 0.12F), this.op * 0.5F, front, s);
         int n = 14, steps = 14;
         for (int k = 0; k < n; k++) {
            float seed = k * TAU / n, head = (this.t * 0.42F + k * 0.618034F) % 1.0F;
            int col = this.col(k / (float)n + this.t * 0.12F);
            float ends = MathHelper.sin(head * PI);
            float px = 0.0F, py = 0.0F;
            boolean pon = false;
            for (int j = 0; j <= steps; j++) {
               float u = head - j * 0.013F;
               if (u < 0.0F) break;
               float rr = r0 * (0.55F + 0.85F * u), ang = seed + this.t * 2.4F - (head - u) * 5.7F + this.spin, d = MathHelper.sin(ang);
               float x = this.cx + MathHelper.cos(ang) * rr, y = this.floorY - u * hh + d * rr * this.sq;
               boolean on = d >= 0.0F == front;
               float f = 1.0F - j / (float)steps;
               if (j == 0 && on) {
                  if (this.glow) glow(c, x, y, s * 4.0F, col, this.op * 0.5F * ends);
                  dot(c, x, y, s * 1.3F, GuiStyle.blend(col, 0xFFFFFF, 0.5F), this.op * ends);
               } else if (j > 0 && on && pon) {
                  seg(c, px, py, x, y, s * (0.5F + 0.5F * f), argb(col, this.op * f * ends));
               }
               px = x;
               py = y;
               pon = on;
            }
         }
      }

      void pulse(DrawContext c, boolean front) {
         float r = this.bp * 0.58F, s = Math.max(1.0F, this.bp * 0.035F);
         float q = this.t / 1.2F % 1.0F;
         for (int i = 0; i < 3; i++) {
            float p = (q + i / 3.0F) % 1.0F, rad = r * (0.6F + 1.6F * p);
            oval(c, this.cx, this.floorY, rad, rad * this.sq, this.col(i / 3.0F + this.t * 0.1F), this.op * (float)Math.pow(1.0F - p, 1.6F), front, s * (1.5F - p));
         }
         float rise = 1.0F - (1.0F - q) * (1.0F - q) * (1.0F - q), rr = r * this.pop;
         float y = this.floorY - rise * this.bp * 1.95F * this.vk;
         oval(c, this.cx, y, rr, rr * this.sq, this.col(this.t * 0.1F + 0.5F), this.op * 0.9F * MathHelper.sin(q * PI), front, s * 1.3F);
         oval(c, this.cx, this.floorY, rr, rr * this.sq, this.col(this.t * 0.1F), this.op * 0.35F, front, s);
         if (front && this.glow) {
            float flash = (1.0F - q) * (1.0F - q) * (1.0F - q);
            glow(c, this.cx, this.floorY - this.bp * 0.95F * this.vk, this.bp * (0.5F + 0.4F * flash), this.col(this.t * 0.1F), this.op * 0.3F * flash);
         }
      }

      void scope(DrawContext c) {
         float rad = this.bp * 0.62F * MathHelper.clamp(VoidCyanClient.targetIndicatorLineLength, 0.3F, 3.0F) * this.pop;
         float th = Math.max(1.0F, this.bp * 0.022F * VoidCyanClient.targetIndicatorLineThickness);
         float x = this.cx, y = this.posY;
         int c0 = this.col(this.t * 0.15F), c1 = this.col(this.t * 0.15F + 0.5F);
         if (this.glow) glow(c, x, y, rad * 1.5F, GuiStyle.blend(c0, c1, 0.5F), this.op * 0.22F);
         float rot = this.t * 0.9F;
         for (int q = 0; q < 4; q++) {
            float a0 = rot + q * PI / 2.0F + 0.18F, a1 = rot + (q + 1) * PI / 2.0F - 0.18F;
            for (int k = 0; k < 10; k++) {
               float b0 = a0 + (a1 - a0) * k / 10.0F, b1 = a0 + (a1 - a0) * (k + 1) / 10.0F;
               seg(c, x + MathHelper.cos(b0) * rad, y + MathHelper.sin(b0) * rad, x + MathHelper.cos(b1) * rad, y + MathHelper.sin(b1) * rad, th,
                  argb(this.col(q / 4.0F + k / 40.0F + this.t * 0.15F), this.op));
            }
         }
         float rot2 = -this.t * 1.4F;
         for (int k = 0; k < 12; k++) {
            float a = rot2 + k * TAU / 12.0F, out = rad * (k % 3 == 0 ? 0.8F : 0.72F);
            seg(c, x + MathHelper.cos(a) * rad * 0.62F, y + MathHelper.sin(a) * rad * 0.62F, x + MathHelper.cos(a) * out, y + MathHelper.sin(a) * out,
               Math.max(1.0F, th * 0.7F), argb(this.col(k / 12.0F + this.t * 0.15F), this.op * 0.85F));
         }
         float in = rad * 0.18F, out = rad * 1.18F;
         int cw = argb(GuiStyle.blend(c0, 0xFFFFFF, 0.4F), this.op);
         seg(c, x - out, y, x - in, y, th * 0.8F, cw);
         seg(c, x + in, y, x + out, y, th * 0.8F, cw);
         seg(c, x, y - out, x, y - in, th * 0.8F, cw);
         seg(c, x, y + in, x, y + out, th * 0.8F, cw);
         float beat = 0.5F + 0.5F * MathHelper.sin(this.t * 6.0F);
         if (this.glow) glow(c, x, y, rad * 0.2F * (1.0F + 0.3F * beat), c0, this.op * 0.6F);
         dot(c, x, y, Math.max(1.5F, th * 1.6F), 0xFFFFFF, this.op * (0.6F + 0.4F * beat));
      }
   }

   // ---- Player Trail --------------------------------------------------------------------------------------------

   /** The Player Trail streaming out behind you as you run, in the chosen look and color. */
   public static void trail(DrawContext c, int x, int y, int w, int h) {
      TextRenderer tr = MinecraftClient.getInstance().textRenderer;
      int prgb = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      stage(c, x, y, w, h);
      Trail tl = new Trail();
      tl.t = secs();
      float autoYaw = 20.0F + 25.0F * MathHelper.sin(tl.t * 0.45F);
      input(c, x, y, w, h, autoYaw);
      // A little right of the middle so the trail has room to stream out to the left
      tl.cx = x + w / 2.0F + Math.min(w * 0.14F, 40.0F);
      float feetY = y + h - 20;
      float modelPx = Math.min(h - 40, w * 0.9F);
      tl.floorY = tiltedFeet(feetY, modelPx);
      tl.bp = modelPx / 1.9F;
      tl.sq = squash;
      tl.vk = tall;
      tl.spin = spin();
      tl.style = Math.floorMod(VoidCyanClient.playerTrailStyle, PlayerTrailManager.STYLES.length);
      tl.col = VoidCyanClient.playerTrailColor & 0xFFFFFF;
      tl.build();

      c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
      floor(c, tl.cx, tl.floorY, w, tl.bp, prgb, 1.0F);
      tl.draw(c, false);
      c.createNewRootLayer();
      model(c, tl.cx, feetY, modelPx, yaw(autoYaw), pitch);
      c.createNewRootLayer();
      tl.draw(c, true);
      c.disableScissor();
      hint(c, tr, x, y, w, h);
      endView();
      header(c, tr, x, y, w, PlayerTrailManager.styleName(tl.style), VoidCyanClient.isPlayerTrailEnabled, prgb);
   }

   /**
    * One frame of the trail. Points run from the player (0) back to the oldest end; x is to the right, y up and d toward
    * you, all in blocks. Patterns follow "travel" (how far you had walked there) so they slide away as you run, like in
    * the world.
    */
   private static final class Trail {
      static final int N = 64;
      float t, cx, floorY, bp, sq = SQUASH, vk = 1.0F, spin, len;
      int style, col;
      /** Across the trail, level with the ground. */
      float nx, nd;
      final float[] x = new float[N + 1], y = new float[N + 1], d = new float[N + 1], a = new float[N + 1], tr = new float[N + 1], s = new float[N + 1];
      DrawContext c;
      boolean front;

      void build() {
         this.len = MathHelper.clamp(1.2F + VoidCyanClient.playerTrailDuration * 0.28F, 1.4F, 3.0F);
         float h = switch (VoidCyanClient.playerTrailAnchor) {
            case 0 -> 1.58F;
            case 2 -> 0.12F;
            default -> 0.9F;
         };
         float ang = 208.0F * PI / 180.0F + this.spin, dx = MathHelper.cos(ang), dd = MathHelper.sin(ang);
         this.nx = -dd;
         this.nd = dx;
         for (int i = 0; i <= N; i++) {
            float si = i * this.len / N, lat = 0.35F * MathHelper.sin(si * 1.6F - this.t * 2.2F) * Math.min(1.0F, si * 1.5F);
            this.s[i] = si;
            this.x[i] = dx * si + this.nx * lat;
            this.d[i] = dd * si + this.nd * lat;
            this.y[i] = h + 0.03F * MathHelper.sin(si * 3.0F - this.t * 7.0F) * Math.min(1.0F, si * 2.0F);
            this.a[i] = 1.0F - si / this.len;
            this.tr[i] = this.t * 3.2F - si;
         }
      }

      float sx(float x, float d) {
         return this.cx + x * this.bp;
      }

      float sy(float y, float d) {
         return this.floorY - y * this.bp * this.vk + d * this.bp * this.sq;
      }

      float pinch(int i) {
         return MathHelper.clamp(this.s[i] * 2.5F, 0.0F, 1.0F);
      }

      int[] cols(int rgb, float alpha) {
         int[] o = new int[N + 1];
         for (int i = 0; i <= N; i++) o[i] = argb(rgb, this.a[i] * alpha);
         return o;
      }

      static int[] fade(int[] cs, float k) {
         int[] o = new int[cs.length];
         for (int i = 0; i < cs.length; i++) o[i] = argb(cs[i] & 0xFFFFFF, (cs[i] >>> 24) / 255.0F * k);
         return o;
      }

      static float[] fill(int n, float v) {
         float[] o = new float[n];
         java.util.Arrays.fill(o, v);
         return o;
      }

      /** Strokes from each point to the next, skipping those marked; only the half on this pass's side of the player. */
      void line(float[] x, float[] y, float[] d, float[] th, int[] cs, boolean[] skip) {
         for (int i = 1; i < x.length; i++) {
            if (skip != null && skip[i]) continue;
            if ((d[i - 1] + d[i] >= 0.0F) != this.front) continue;
            seg(this.c, this.sx(x[i - 1], d[i - 1]), this.sy(y[i - 1], d[i - 1]), this.sx(x[i], d[i]), this.sy(y[i], d[i]), (th[i - 1] + th[i]) * 0.5F, cs[i]);
         }
      }

      /** A soft band: a wide faint stroke, a medium one and a narrow bright one on top. */
      void soft(float[] x, float[] y, float[] d, float[] th, int[] cs, boolean[] skip) {
         float[] t2 = new float[th.length], t3 = new float[th.length];
         for (int i = 0; i < th.length; i++) {
            t2[i] = th[i] * 0.55F;
            t3[i] = th[i] * 0.22F;
         }
         this.line(x, y, d, th, fade(cs, 0.28F), skip);
         this.line(x, y, d, t2, fade(cs, 0.4F), skip);
         this.line(x, y, d, t3, fade(cs, 0.6F), skip);
      }

      void glowAt(float x, float y, float d, float r, int rgb, float al) {
         if ((d >= 0.0F) != this.front) return;
         glow(this.c, this.sx(x, d), this.sy(y, d), r, rgb, al);
      }

      /** Like glowAt for the player's own spot: always behind the body. */
      void headGlow(float r, int rgb, float al) {
         if (!this.front) glow(this.c, this.sx(this.x[0], 0.0F), this.sy(this.y[0], 0.0F), r, rgb, al);
      }

      void star(float x, float y, float d, float r, int argb) {
         if ((d >= 0.0F) != this.front || (argb >>> 24) < 2) return;
         float px = this.sx(x, d), py = this.sy(y, d), th = Math.max(1.0F, r * 0.28F);
         rectF(this.c, px - r, py - th / 2.0F, r * 2.0F, th, argb);
         rectF(this.c, px - th / 2.0F, py - r, th, r * 2.0F, argb);
      }

      static float rnd(long seed, int k) {
         float v = MathHelper.sin((seed % 100000L) * 12.9898F + k * 78.233F) * 43758.547F;
         return v - (float)Math.floor(v);
      }

      void draw(DrawContext c, boolean front) {
         this.c = c;
         this.front = front;
         int n = N + 1, col = this.col, bright = GuiStyle.blend(col, 0xFFFFFF, 0.5F);
         float b = this.bp;
         switch (this.style) {
            case PlayerTrailManager.RIBBON -> {
               this.soft(this.x, this.y, this.d, fill(n, 0.2F * b), this.cols(col, 0.85F), null);
               this.line(this.x, this.y, this.d, fill(n, 0.07F * b), this.cols(bright, 0.9F), null);
            }
            case PlayerTrailManager.GLOW -> {
               this.headGlow(0.4F * b, col, 0.4F);
               this.soft(this.x, this.y, this.d, fill(n, 0.68F * b), this.cols(col, 0.32F), null);
               this.soft(this.x, this.y, this.d, fill(n, 0.14F * b), this.cols(bright, 0.9F), null);
            }
            case PlayerTrailManager.RAINBOW -> {
               int[] cs = new int[n], core = new int[n];
               for (int i = 0; i < n; i++) {
                  int hue = MathHelper.hsvToRgb(((this.tr[i] * 0.12F - this.t * 0.35F) % 1.0F + 1.0F) % 1.0F, 0.78F, 1.0F) & 0xFFFFFF;
                  cs[i] = argb(hue, this.a[i] * 0.9F);
                  core[i] = argb(GuiStyle.blend(hue, 0xFFFFFF, 0.6F), this.a[i] * 0.8F);
               }
               this.soft(this.x, this.y, this.d, fill(n, 0.26F * b), cs, null);
               this.line(this.x, this.y, this.d, fill(n, 0.06F * b), core, null);
            }
            case PlayerTrailManager.COMET -> {
               this.headGlow(0.5F * b, col, 0.55F);
               this.headGlow(0.18F * b, bright, 0.9F);
               float[] ws = new float[n], wc = new float[n];
               int[] cs = new int[n], core = new int[n];
               for (int i = 0; i < n; i++) {
                  float k = this.a[i] * this.a[i];
                  ws[i] = (0.08F + 0.52F * k) * b;
                  wc[i] = (0.02F + 0.12F * k) * b;
                  cs[i] = argb(GuiStyle.blend(col, 0xFFFFFF, k * 0.35F), this.a[i]);
                  core[i] = argb(0xFFFFFF, this.a[i] * k);
               }
               this.soft(this.x, this.y, this.d, ws, cs, null);
               this.soft(this.x, this.y, this.d, wc, core, null);
            }
            case PlayerTrailManager.ORBS -> {
               this.line(this.x, this.y, this.d, fill(n, 1.0F), this.cols(col, 0.35F), null);
               for (int i = 1; i < n; i++) {
                  if (Math.floor(this.tr[i] / 0.5F) == Math.floor(this.tr[i - 1] / 0.5F)) continue;
                  float m = (float)Math.floor(this.tr[i - 1] / 0.5F) * 0.5F, al = this.a[i];
                  float bob = MathHelper.sin(this.t * 3.0F + m * 2.0F) * 0.05F;
                  this.glowAt(this.x[i], this.y[i] + bob, this.d[i], (0.14F + 0.14F * al) * b, col, al * 0.75F);
                  this.glowAt(this.x[i], this.y[i] + bob, this.d[i], (0.06F + 0.03F * al) * b, bright, al);
               }
            }
            case PlayerTrailManager.HELIX -> {
               this.line(this.x, this.y, this.d, fill(n, 1.0F), this.cols(col, 0.3F), null);
               for (int st = 0; st < 2; st++) {
                  float[] hx = new float[n], hy = new float[n], hd = new float[n];
                  for (int i = 0; i < n; i++) {
                     float ang = this.tr[i] * 4.2F - this.t * 4.0F + st * PI, r = 0.22F * this.pinch(i);
                     float u = MathHelper.cos(ang) * r, v = MathHelper.sin(ang) * r;
                     hx[i] = this.x[i] + this.nx * u;
                     hd[i] = this.d[i] + this.nd * u;
                     hy[i] = this.y[i] + v;
                  }
                  this.soft(hx, hy, hd, fill(n, 0.09F * b), this.cols(st == 0 ? col : bright, 1.0F), null);
               }
               for (int i = 1; i < n; i++) {
                  if (Math.floor(this.tr[i] / 0.6F) != Math.floor(this.tr[i - 1] / 0.6F)) this.glowAt(this.x[i], this.y[i], this.d[i], 0.12F * b, col, this.a[i] * 0.5F);
               }
            }
            case PlayerTrailManager.SPARKLE -> {
               this.soft(this.x, this.y, this.d, fill(n, 0.1F * b), this.cols(col, 0.45F), null);
               for (int i = 1; i < n; i++) {
                  if (Math.floor(this.tr[i] / 0.12F) == Math.floor(this.tr[i - 1] / 0.12F)) continue;
                  long seed = (long)Math.floor(this.tr[i - 1] / 0.12F) * 31L;
                  if (rnd(seed, 0) > 0.3F) continue;
                  float rise = (1.0F - this.a[i]) * 0.45F;
                  float ox = (rnd(seed, 1) - 0.5F) * 0.55F, oy = (rnd(seed, 2) - 0.5F) * 0.55F + rise, od = (rnd(seed, 3) - 0.5F) * 0.55F;
                  float tw = 0.3F + 0.7F * Math.abs(MathHelper.sin(this.t * 5.0F + rnd(seed, 4) * 20.0F)), size = 0.6F + 0.8F * rnd(seed, 5);
                  this.glowAt(this.x[i] + ox, this.y[i] + oy, this.d[i] + od, 0.1F * size * b, col, this.a[i] * tw * 0.8F);
                  this.star(this.x[i] + ox, this.y[i] + oy, this.d[i] + od, 0.11F * size * b, argb(bright, this.a[i] * tw));
               }
            }
            case PlayerTrailManager.LIGHTNING -> {
               int[] keys = new int[n];
               int k = 0;
               for (int i = 0; i < n; i++) {
                  if (i == 0 || i == n - 1 || Math.floor(this.tr[i] / 0.45F) != Math.floor(this.tr[keys[k - 1]] / 0.45F)) keys[k++] = i;
               }
               long bucket = (long)(this.t * 1000.0F / 70.0F);
               float[] lx = new float[k], ly = new float[k], ld = new float[k];
               int[] cs = new int[k], gs = new int[k];
               for (int j = 0; j < k; j++) {
                  int i = keys[j];
                  long key = bucket * 7919L + (long)Math.floor(this.tr[i] / 0.45F);
                  float amp = 0.32F * this.pinch(i), u = (rnd(key, 1) - 0.5F) * amp, v = (rnd(key, 2) - 0.5F) * amp;
                  lx[j] = this.x[i] + this.nx * u;
                  ld[j] = this.d[i] + this.nd * u;
                  ly[j] = this.y[i] + v;
                  cs[j] = argb(GuiStyle.blend(col, 0xFFFFFF, 0.65F), this.a[i]);
                  gs[j] = argb(col, this.a[i] * 0.45F);
               }
               this.soft(lx, ly, ld, fill(k, 0.32F * b), gs, null);
               this.line(lx, ly, ld, fill(k, Math.max(1.2F, 0.06F * b)), cs, null);
            }
            case PlayerTrailManager.DASHED -> {
               boolean[] skip = new boolean[n];
               for (int i = 1; i < n; i++) {
                  float mid = (this.tr[i] + this.tr[i - 1]) * 0.5F;
                  skip[i] = ((mid * 1.6F - this.t * 1.2F) % 1.0F + 1.0F) % 1.0F > 0.55F;
               }
               this.soft(this.x, this.y, this.d, fill(n, 0.18F * b), this.cols(col, 0.9F), skip);
               this.line(this.x, this.y, this.d, fill(n, 0.06F * b), this.cols(bright, 0.95F), skip);
            }
            case PlayerTrailManager.TWIN -> {
               this.soft(this.x, this.y, this.d, fill(n, 0.4F * b), this.cols(col, 0.16F), null);
               for (int sd = -1; sd <= 1; sd += 2) {
                  float[] hx = new float[n], hd = new float[n];
                  for (int i = 0; i < n; i++) {
                     float off = 0.16F * sd * (0.25F + 0.75F * this.pinch(i));
                     hx[i] = this.x[i] + this.nx * off;
                     hd[i] = this.d[i] + this.nd * off;
                  }
                  this.soft(hx, this.y, hd, fill(n, 0.08F * b), this.cols(bright, 1.0F), null);
               }
            }
            case PlayerTrailManager.WAVE -> {
               float[] hy = new float[n];
               for (int i = 0; i < n; i++) hy[i] = this.y[i] + MathHelper.sin(this.tr[i] * 4.5F - this.t * 5.0F) * 0.18F * this.pinch(i);
               this.soft(this.x, hy, this.d, fill(n, 0.18F * b), this.cols(col, 0.9F), null);
               this.line(this.x, hy, this.d, fill(n, 0.05F * b), this.cols(bright, 1.0F), null);
            }
            default -> this.line(this.x, this.y, this.d, fill(n, 1.6F), this.cols(col, 1.0F), null);
         }
      }
   }

   // ---- Shared drawing ------------------------------------------------------------------------------------------

   static float secs() {
      return (System.currentTimeMillis() - START) / 1000.0F;
   }

   static int argb(int rgb, float a) {
      return (int)(MathHelper.clamp(a, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   /** The dark rounded stage the previews stand on. */
   static void stage(DrawContext c, int x, int y, int w, int h) {
      GuiStyle.roundedRect(c, x, y, w, h, 8, 0xE60B0D12);
      GuiStyle.roundedOutline(c, x, y, w, h, 8, 0x1FFFFFFF);
   }

   /** A soft floor light and the contact shadow under the feet. */
   static void floor(DrawContext c, float cx, float floorY, int w, float bp, int prgb, float shadow) {
      float k = Math.abs(squash) / SQUASH;
      sprite(c, CosmeticTextures.glow(), cx, floorY, w * 0.45F, 7.0F * k, 0.0F, argb(prgb, 0.16F));
      sprite(c, CosmeticTextures.glow(), cx, floorY, bp * 0.5F, bp * 0.12F * k, 0.0F, argb(0x000000, 0.7F * shadow));
   }

   /** The effect's name on the left and an On / Off tag on the right. */
   static void header(DrawContext c, TextRenderer tr, int x, int y, int w, String name, boolean on, int prgb) {
      c.drawText(tr, name, x + 9, y + 8, 0xFFE9ECF2, false);
      String s = on ? "On" : "Off";
      int sw = tr.getWidth(s) + 12, px = x + w - sw - 7;
      GuiStyle.roundedRect(c, px, y + 6, sw, 12, 6, on ? 0x40000000 | prgb : 0x1AFFFFFF);
      c.drawText(tr, s, px + 6, y + 8, on ? 0xFF000000 | GuiStyle.blend(prgb, 0xFFFFFF, 0.35F) : 0xFF8B909A, false);
   }

   /** Your skin: the live one in a world, the account's own on the menus, the default while it loads. */
   static SkinTextures skin() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) return mc.player.getSkin();
      try {
         if (menuSkin == null) menuSkin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
         SkinTextures s = menuSkin.get();
         if (s != null) return s;
      } catch (Throwable ignored) {
      }
      return DefaultSkinHelper.getSteve();
   }

   /**
    * Your character standing with its feet at (cx, feetY), about modelPx tall, turned yRot degrees. The model is
    * placed in screen space, so the box goes through the current GUI transform first (the settings windows are scaled).
    */
   static void model(DrawContext c, float cx, float feetY, float modelPx, float yRot) {
      model(c, cx, feetY, modelPx, yRot, -5.0F);
   }

   /** Same, tipped xRot degrees toward you (negative shows more of the top). */
   static void model(DrawContext c, float cx, float feetY, float modelPx, float yRot, float xRot) {
      MinecraftClient mc = MinecraftClient.getInstance();
      SkinTextures s = skin();
      try {
         if (wideModel == null) {
            wideModel = new PlayerEntityModel(mc.getLoadedEntityModels().getModelPart(EntityModelLayers.PLAYER), false);
            slimModel = new PlayerEntityModel(mc.getLoadedEntityModels().getModelPart(new net.minecraft.client.render.entity.model.EntityModelLayer(Identifier.ofVanilla("player_slim"), "main")), true);
         }
      } catch (Throwable e) {
         return;
      }
      float boxH = modelPx / 0.913F, boxW = boxH * 0.7F, bottom = feetY + boxH * 0.015F;
      Matrix3x2fStack m = c.getMatrices();
      Vector2f a = m.transformPosition(cx - boxW / 2.0F, bottom - boxH, new Vector2f());
      Vector2f b = m.transformPosition(cx + boxW / 2.0F, bottom, new Vector2f());
      int x1 = Math.round(a.x), y1 = Math.round(a.y), x2 = Math.round(b.x), y2 = Math.round(b.y);
      if (y2 - y1 < 10 || x2 - x1 < 6) return;
      c.addPlayerSkin(s.model() == PlayerSkinType.SLIM ? slimModel : wideModel, s.body().texturePath(), 0.97F * (y2 - y1) / 2.125F, xRot, yRot, -1.0625F, x1, y1, x2, y2);
   }

   static void sprite(DrawContext c, Identifier id, float cx, float cy, float hw, float hh, float angle, int argb) {
      if ((argb >>> 24) < 3 || hw < 0.3F || hh < 0.3F) return;
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(cx, cy);
      if (angle != 0.0F) m.rotate(angle);
      m.scale(hw / 32.0F, hh / 32.0F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, id, -32, -32, 0.0F, 0.0F, 64, 64, 64, 64, 64, 64, argb);
      m.popMatrix();
   }

   /** A flat ring image lying on the ground: spun first, then squashed into the floor. */
   static void disc(DrawContext c, Identifier id, float cx, float cy, float r, float angle, int argb) {
      if ((argb >>> 24) < 3 || r < 0.5F || Math.abs(squash) < 0.01F) return;
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(cx, cy);
      m.scale(1.0F, squash);
      m.rotate(angle);
      m.scale(r / 32.0F, r / 32.0F);
      c.drawTexture(RenderPipelines.GUI_TEXTURED, id, -32, -32, 0.0F, 0.0F, 64, 64, 64, 64, 64, 64, argb);
      m.popMatrix();
   }

   static void glow(DrawContext c, float cx, float cy, float r, int rgb, float a) {
      sprite(c, CosmeticTextures.glow(), cx, cy, r, r, 0.0F, argb(rgb, a));
   }

   static void rectF(DrawContext c, float x, float y, float w, float h, int argb) {
      if ((argb >>> 24) < 2 || w <= 0.0F || h <= 0.0F) return;
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      m.scale(w, h);
      c.fill(0, 0, 1, 1, argb);
      m.popMatrix();
   }

   /** A straight stroke th pixels thick from (ax, ay) to (bx, by). */
   static void seg(DrawContext c, float ax, float ay, float bx, float by, float th, int argb) {
      if ((argb >>> 24) < 2) return;
      float dx = bx - ax, dy = by - ay, len = MathHelper.sqrt(dx * dx + dy * dy);
      if (len < 0.01F) return;
      th = Math.max(1.0F, th);
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(ax, ay);
      m.rotate((float)Math.atan2(dy, dx));
      rectF(c, -0.3F, -th / 2.0F, len + 0.6F, th, argb);
      m.popMatrix();
   }

   static void dot(DrawContext c, float x, float y, float s, int rgb, float a) {
      rectF(c, x - s / 2.0F, y - s / 2.0F, s, s, argb(rgb, a));
   }

   static void diamond(DrawContext c, float x, float y, float hw, float hh, float tilt, int argb) {
      if ((argb >>> 24) < 2) return;
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      m.rotate(tilt);
      m.scale(hw, hh);
      m.rotate(PI / 4.0F);
      c.fill(-1, -1, 1, 1, argb);
      m.popMatrix();
   }

   static void square(DrawContext c, float x, float y, float half, float angle, float th, int argb) {
      if ((argb >>> 24) < 2) return;
      Matrix3x2fStack m = c.getMatrices();
      m.pushMatrix();
      m.translate(x, y);
      m.rotate(angle);
      rectF(c, -half, -half, half * 2.0F, th, argb);
      rectF(c, -half, half - th, half * 2.0F, th, argb);
      rectF(c, -half, -half, th, half * 2.0F, argb);
      rectF(c, half - th, -half, th, half * 2.0F, argb);
      m.popMatrix();
   }

   /** The near (front) or far half of a flat ellipse as a smooth line th pixels thick. */
   static void oval(DrawContext c, float cx, float cy, float rx, float ry, int rgb, float a, boolean front, float th) {
      if (a <= 0.01F || rx <= 0.0F) return;
      int n = Math.max(32, (int)(rx * 0.6F));
      float px = 0.0F, py = 0.0F, pd = 0.0F;
      for (int k = 0; k <= n; k++) {
         float p = k * TAU / n, d = MathHelper.sin(p);
         float x = cx + MathHelper.cos(p) * rx, y = cy + d * ry;
         if (k > 0 && (pd + d) / 2.0F >= 0.0F == front) seg(c, px, py, x, y, th, argb(rgb, a));
         px = x;
         py = y;
         pd = d;
      }
   }

   /** The near (front) or far half of a flat ellipse, as dots. */
   static void ring(DrawContext c, float cx, float cy, float rx, float ry, int rgb, float a, boolean front, float s) {
      int n = Math.max(24, (int)(rx * 0.9F));
      for (int k = 0; k < n; k++) {
         float p = k * TAU / n, d = MathHelper.sin(p);
         if (d >= 0.0F != front) continue;
         dot(c, cx + MathHelper.cos(p) * rx, cy + d * ry, s, rgb, a);
      }
   }
}
