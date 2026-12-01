package com.voidcyan.client.screen;

import com.voidcyan.client.ModuleDescriptions;
import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * "Orbit" GUI profile: round icon tiles orbit a center hub, the module list sits in a side panel, particles drift
 * behind it and CTRL+F searches every module. Module categories fill the panel; the other pages (Screenshots,
 * Settings, Cosmetics, ...) open the classic window on that tab. Every color, size and effect comes from
 * {@link OrbitLook}. Circles are small anti-aliased textures painted once and tinted per draw.
 */
public class OrbitGuiScreen extends Screen {
   private record Seg(String label, int tab, String category, int icon, String desc) {
   }

   private record Row(String label, String desc, String category, Runnable click, BooleanSupplier on, Runnable settings) {
   }

   private record RowHit(int x, int y, int w, int h, int gearX, Row row) {
   }

   private static final Seg[] MAIN = {
      new Seg("Modules", -2, null, 0, "Toggle and set up every module."),
      new Seg("Screenshots", 1, null, 1, "Browse, rename, copy and delete your screenshots."),
      new Seg("Backgrounds", 2, null, 2, "Menu backgrounds and the background editor."),
      new Seg("Settings", 3, null, 3, "Theme, animations and looks, display options and performance."),
      new Seg("Friends", 4, null, 4, "Add and remove friends."),
      new Seg("Config", 5, null, 5, "Save, load and share configs."),
      new Seg("Stats", 6, null, 6, "Kills, deaths, streaks and your PvP history."),
      new Seg("Extras", 7, null, VcIcons.WINDOW, "Calculator, farm profits, player model, chess, arcade and skins."),
      new Seg("Cosmetics", 8, null, 12, "Capes, halos, wings, companions, trails and world themes.")
   };
   private static final Seg[] CATS = {
      new Seg("Combat", -1, "Combat", 1, "PvP helpers and combat visuals."),
      new Seg("Visual", -1, "Visual", 7, "World, render and effect modules."),
      new Seg("HUD", -1, "HUD", 4, "Everything drawn on your screen."),
      new Seg("Player", -1, "Player", 5, "Movement, utility and player tweaks.")
   };
   private static final String PILL = "⌕  CTRL+F  SEARCH";
   private static final String CUSTOMIZE = "Customize";
   private Seg[] segs = MAIN;

   private final boolean preview;
   private final List<List<Row>> rows = new ArrayList<>();
   private final List<RowHit> rowHits = new ArrayList<>();
   private final Map<String, Float> toggleAnim = new HashMap<>();
   private final Map<String, Float> rowHover = new HashMap<>();
   // Search / category animation: how "present" each row is (fading in or out) and its animated y
   private final Map<String, Float> rowPresence = new HashMap<>();
   private final Map<String, Float> rowYAnim = new HashMap<>();
   private final Map<String, Row> rowCache = new HashMap<>();
   private float[] segHover = new float[MAIN.length];
   private float[] selAnim = new float[MAIN.length];
   private int selected = 0;
   private float scrollPos = 0.0F;
   private float scrollTarget = 0.0F;
   private int scrollMax = 0;
   private String search = "";
   private boolean searchFocused = false;
   private long openedAt = 0L;
   private long switchedAt = 0L;
   private long lastFrame = 0L;
   /** Frame time (seconds) with the animation speed applied, and without it. */
   private float dt = 0.0F, realDt = 0.0F;
   private float hubAnim = 0.0F;
   private float customizeHover = 0.0F;
   private int hubSeg = 0;
   private final GuiParticles particles = new GuiParticles();

   // Layout, in the GUI's own (UI scaled) coordinates; worked out every frame
   private float scale = 1.0F;
   private int vw, vh;
   private int cx, cy, ringR, tileR, hubR;
   private int panelX, panelY, panelW, panelH;
   private int accent;

   private static final Identifier DISC_ID = Identifier.of("voidcyan", "orbit_disc");
   private static final Identifier RIM_ID = Identifier.of("voidcyan", "orbit_rim");
   private static final int TEX = 128;
   private static boolean shapesBuilt;
   private final Identifier ringId;
   private int ringDim, ringBuiltP = -1, ringBuiltStyle = -1, ringBuiltWidth = -1;
   private long ringBuiltAt;

   public OrbitGuiScreen() {
      this(false);
   }

   /** preview: drawn inside the look editor (its own ring texture, no saving). */
   OrbitGuiScreen(boolean preview) {
      super(Text.literal("VoidCyan"));
      this.preview = preview;
      this.ringId = Identifier.of("voidcyan", preview ? "orbit_ring_pv" : "orbit_ring");
   }

   /** Plays the opening animation again (look editor's Replay). */
   void replayOpen() {
      this.openedAt = System.currentTimeMillis();
      this.switchedAt = this.openedAt;
   }

   // ---- Textures (painted once, tinted when drawn) ---------------------------------------

   @Override
   public void removed() {
      // The ring depends on the screen size, so it is painted per screen and freed when Orbit closes
      this.client.getTextureManager().destroyTexture(this.ringId);
      this.ringBuiltP = -1;
   }

   /** Anti-aliased disc and rim (white masks), shared by every Orbit screen. */
   private static void buildShapes() {
      if (shapesBuilt) return;
      shapesBuilt = true;
      NativeImage disc = new NativeImage(TEX, TEX, true);
      NativeImage rim = new NativeImage(TEX, TEX, true);
      double c = TEX / 2.0, r = TEX / 2.0 - 1.5;
      for (int y = 0; y < TEX; y++) {
         for (int x = 0; x < TEX; x++) {
            double d = Math.sqrt((x + 0.5 - c) * (x + 0.5 - c) + (y + 0.5 - c) * (y + 0.5 - c));
            double cover = MathHelper.clamp(r - d + 0.5, 0.0, 1.0);
            // Disc gets a soft top highlight so tiles look slightly domed
            double shade = 0.86 + 0.14 * MathHelper.clamp((c - (y + 0.5)) / c, -1.0, 1.0);
            int g = (int)(255 * shade);
            disc.setColorArgb(x, y, (int)(cover * 255) << 24 | g << 16 | g << 8 | g);
            double edge = Math.abs(d - (r - 2.0));
            double rimA = MathHelper.clamp(2.2 - edge, 0.0, 1.0);
            rim.setColorArgb(x, y, (int)(rimA * 255) << 24 | 0xFFFFFF);
         }
      }
      GuiParticles.register(DISC_ID, "voidcyan_orbit_disc", disc);
      GuiParticles.register(RIM_ID, "voidcyan_orbit_rim", rim);
   }

   /** The orbit ring at the size it shows on screen, in the chosen style (dashed, dotted, solid or double). */
   private void buildRing(int ringP, int style, int width) {
      float sf = (float)this.client.getWindow().getScaleFactor();
      double half = Math.max(0.8, 0.6 * sf) * width / 100.0;
      double gap = style == 3 ? Math.max(2.5, 2.2 * sf) + half : 0.0;
      double dotR = Math.max(1.2, 1.1 * sf) * width / 100.0;
      int pad = (int)Math.ceil(gap + Math.max(half, dotR) + 3);
      this.ringDim = (ringP + pad) * 2 + 1;
      int rc = ringP + pad;
      int dots = Math.max(12, (int)Math.round(2.0 * Math.PI * ringP / Math.max(5.0, 4.5 * sf * width / 100.0 + 4.0 * sf)));
      NativeImage ring = new NativeImage(this.ringDim, this.ringDim, true);
      for (int y = 0; y < this.ringDim; y++) {
         for (int x = 0; x < this.ringDim; x++) {
            double dx = x - rc, dy = y - rc;
            double dist = Math.sqrt(dx * dx + dy * dy);
            double aa = 0.0;
            switch (style) {
               case 1 -> {
                  double d = Math.abs(dist - ringP);
                  if (d < dotR + 1.5) {
                     double step = 2.0 * Math.PI / dots;
                     double ang = Math.atan2(dy, dx) + Math.PI;
                     double along = (ang - Math.round(ang / step) * step) * ringP;
                     aa = MathHelper.clamp(dotR + 0.5 - Math.sqrt(along * along + d * d), 0.0, 1.0);
                  }
               }
               case 2 -> aa = MathHelper.clamp(half + 0.5 - Math.abs(dist - ringP), 0.0, 1.0);
               case 3 -> {
                  double h2 = half * 0.8;
                  aa = Math.max(MathHelper.clamp(h2 + 0.5 - Math.abs(dist - (ringP - gap)), 0.0, 1.0),
                     MathHelper.clamp(h2 + 0.5 - Math.abs(dist - (ringP + gap)), 0.0, 1.0) * 0.6);
               }
               default -> {
                  double d = Math.abs(dist - ringP);
                  if (d < half + 1.0) {
                     double ang = Math.toDegrees(Math.atan2(dy, dx)) + 180.0;
                     if (((int)(ang / 3.0)) % 3 != 0) aa = MathHelper.clamp(half + 0.5 - d, 0.0, 1.0);
                  }
               }
            }
            ring.setColorArgb(x, y, aa > 0.0 ? (int)(aa * 255.0) << 24 | 0xFFFFFF : 0);
         }
      }
      GuiParticles.register(this.ringId, this.preview ? "voidcyan_orbit_ring_pv" : "voidcyan_orbit_ring", ring);
      this.ringBuiltP = ringP;
      this.ringBuiltStyle = style;
      this.ringBuiltWidth = width;
      this.ringBuiltAt = System.currentTimeMillis();
   }

   @Override
   protected void init() {
      this.rows.clear();
      Map<String, List<DropdownGuiScreen.Module>> cats = DropdownGuiScreen.orbitCategories();
      for (Seg seg : CATS) {
         List<Row> list = new ArrayList<>();
         for (DropdownGuiScreen.Module m : cats.getOrDefault(seg.category(), new ArrayList<>())) {
            String d = ModuleDescriptions.of(m.name);
            list.add(new Row(m.name, d == null ? "" : d, seg.label(), m.toggle, m.enabled, m.openSettings));
         }
         this.rows.add(list);
      }
      if (this.openedAt == 0L) this.openedAt = System.currentTimeMillis();
      this.ringBuiltP = -1;
      buildShapes();
      this.particles.reset();
      this.layout();
      this.layoutTiles();
   }

   /** Where everything goes for the current size and look. */
   private void layout() {
      this.scale = MathHelper.clamp(OrbitLook.uiScale / 100.0F, 0.6F, 1.6F);
      this.vw = MathHelper.ceil(this.width / this.scale);
      this.vh = MathHelper.ceil(this.height / this.scale);
      float pct = MathHelper.clamp(OrbitLook.panelWidth, 24, 45) / 100.0F;
      this.panelW = Math.max(170, Math.min(Math.round(270 * pct / 0.34F), (int)(this.vw * pct)));
      this.panelH = this.vh - 64;
      this.panelY = 30;
      boolean right = OrbitLook.panelSide == 1;
      this.panelX = right ? this.vw - 14 - this.panelW : 14;
      int left = right ? 0 : this.panelX + this.panelW;
      int end = right ? this.panelX : this.vw;
      int room = Math.max(80, end - left);
      this.cx = left + room / 2;
      this.cy = this.vh / 2 - 2;
      float base = Math.max(60, Math.min(this.vh * 0.33F, room * 0.36F));
      this.ringR = (int)Math.max(40, Math.min(base * OrbitLook.ringSize / 100.0F, Math.min(this.vh * 0.42F, room * 0.45F)));
      int n = this.segs.length;
      double fit = this.ringR * Math.sin(Math.PI / n);
      float t = (float)MathHelper.clamp(fit * 0.74, 14, 30) * OrbitLook.tileSize / 100.0F;
      this.tileR = (int)Math.max(8, Math.min(t, fit * 0.98));
      float hub = Math.max(22, Math.min(this.ringR * 0.42F, this.ringR - this.tileR - 10)) * OrbitLook.hubSize / 100.0F;
      this.hubR = (int)Math.max(14, Math.min(hub, this.ringR - this.tileR - 4));
   }

   private void layoutTiles() {
      int n = this.segs.length;
      if (this.segHover.length != n) {
         this.segHover = new float[n];
         this.selAnim = new float[n];
      }
      this.switchedAt = System.currentTimeMillis();
   }

   private double tileAngle(int i) {
      return -Math.PI / 2 + Math.PI * 2 * i / this.segs.length;
   }

   /** Animated tile: x, y, size and alpha multipliers for the chosen opening animation. */
   private float[] tilePos(int i, float open) {
      float k = ease(MathHelper.clamp(open * 1.25F - i * 0.035F, 0.0F, 1.0F));
      double a = this.tileAngle(i);
      float r = this.ringR, sm = 1.0F, am = 1.0F, dy = 0.0F;
      switch (OrbitLook.openStyle) {
         case 1 -> am = k;
         case 2 -> {
            a -= (1.0F - k) * 2.4F;
            r = this.ringR * (0.35F + 0.65F * k);
            am = k;
         }
         case 3 -> {
            float raw = MathHelper.clamp(open * 1.25F - i * 0.05F, 0.0F, 1.0F);
            sm = backOut(raw);
            am = Math.min(1.0F, raw * 2.5F);
         }
         case 4 -> {
            dy = -(1.0F - k) * 46.0F;
            am = k;
         }
         default -> {
            a -= (1.0F - k) * 0.6F;
            r = this.ringR * k;
         }
      }
      return new float[]{this.cx + (float)Math.cos(a) * r, this.cy + (float)Math.sin(a) * r + dy, sm, am};
   }

   /** Tile under a mouse position, or -1. */
   private int segmentAt(double mx, double my) {
      for (int i = 0; i < this.segs.length; i++) {
         double a = this.tileAngle(i);
         double tx = this.cx + Math.cos(a) * this.ringR, ty = this.cy + Math.sin(a) * this.ringR;
         double dx = mx - tx, dy = my - ty;
         if (dx * dx + dy * dy <= (this.tileR + 3) * (this.tileR + 3)) return i;
      }
      return -1;
   }

   private static float ease(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private static float backOut(float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F) - 1.0F;
      return 1.0F + t * t * (2.7F * t + 1.7F);
   }

   private float approach(float cur, float target, float rate) {
      return cur + (target - cur) * (1.0F - (float)Math.exp(-rate * this.dt));
   }

   private static int al(float a) {
      return MathHelper.clamp((int)(a * 255.0F), 0, 255) << 24;
   }

   private void circle(DrawContext context, Identifier tex, float x, float y, float r, int argb) {
      if ((argb >>> 24) < 2) return;
      int d = Math.max(2, Math.round(r * 2));
      context.drawTexture(RenderPipelines.GUI_TEXTURED, tex, Math.round(x - r), Math.round(y - r), 0.0F, 0.0F, d, d, TEX, TEX, TEX, TEX, argb);
   }

   private int customizeW() {
      return this.textRenderer.getWidth(CUSTOMIZE) + 30;
   }

   // ---- Render -------------------------------------------------------------------------

   @Override
   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      // The backdrop, glow and particles are drawn in render(), so the look editor's preview shows them too
      com.voidcyan.client.menu.MainMenu.drawBehindGui(context, () -> this.renderPanoramaBackground(context, deltaTicks));
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      long now = System.currentTimeMillis();
      float speed = MathHelper.clamp(OrbitLook.animSpeed / 100.0F, 0.25F, 3.0F);
      this.realDt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
      this.dt = this.realDt * speed;
      this.lastFrame = now;
      if (this.openedAt == 0L) this.openedAt = now;
      this.layout();
      this.accent = OrbitLook.accent();
      int primary = this.accent;
      float open = ease((now - this.openedAt) / 360.0F * speed);

      // Backdrop, edge shade and particles over the whole screen
      int bTop = OrbitLook.backdrop & 0xFFFFFF, bBot = OrbitLook.backdropBottom();
      float bA = MathHelper.clamp(OrbitLook.backdropOpacity / 100.0F, 0.0F, 1.0F) * Math.min(1.0F, 0.35F + open);
      if (bTop == bBot) context.fill(0, 0, this.width, this.height, al(bA) | bTop);
      else context.fillGradient(0, 0, this.width, this.height, al(bA) | bTop, al(bA) | bBot);
      float shade = OrbitLook.edgeShade / 35.0F;
      if (shade > 0.01F) {
         context.fillGradient(0, 0, this.width, this.height / 3, al(Math.min(0.9F, 0.31F * shade)), 0);
         context.fillGradient(0, this.height * 2 / 3, this.width, this.height, 0, al(Math.min(0.9F, 0.38F * shade)));
      }

      context.getMatrices().pushMatrix();
      context.getMatrices().scale(this.scale, this.scale);
      if (OrbitLook.backGlow > 0) {
         GuiParticles.glow(context, this.cx, this.cy, this.ringR * 2.1F * OrbitLook.backGlowSize / 100.0F, al(OrbitLook.backGlow / 100.0F * open) | primary);
      }
      context.getMatrices().popMatrix();
      this.particles.draw(context, this.width, this.height, this.realDt, OrbitLook.particles, OrbitLook.particleCount, OrbitLook.particleSpeed,
         OrbitLook.particleSize, OrbitLook.particleColor, OrbitLook.particleOpacity, OrbitLook.wind, primary, open);

      context.getMatrices().pushMatrix();
      context.getMatrices().scale(this.scale, this.scale);
      int mx = (int)(mouseX / this.scale), my = (int)(mouseY / this.scale);
      this.drawOrbit(context, mx, my, now, open);
      context.getMatrices().popMatrix();
   }

   private void drawOrbit(DrawContext context, int mouseX, int mouseY, long now, float open) {
      int primary = this.accent;
      int text = OrbitLook.textColor & 0xFFFFFF;
      int n = this.segs.length;
      float sw = ease((now - this.switchedAt) / 420.0F * MathHelper.clamp(OrbitLook.animSpeed / 100.0F, 0.25F, 3.0F));
      float appear = Math.min(open, sw);
      int hover = open > 0.6F ? this.segmentAt(mouseX, mouseY) : -1;
      float time = (now % 1_000_000L) / 1000.0F;

      // Orbit ring through the tile centers, slowly turning
      if (OrbitLook.ringStyle != 4 && OrbitLook.ringOpacity > 0) {
         float sf = (float)this.client.getWindow().getScaleFactor();
         int want = Math.max(20, Math.round(this.ringR * this.scale * sf));
         int style = OrbitLook.ringStyle, width = OrbitLook.ringWidth;
         boolean stale = this.ringBuiltP < 0 || style != this.ringBuiltStyle || width != this.ringBuiltWidth;
         if (stale || Math.abs(want - this.ringBuiltP) > 1 && now - this.ringBuiltAt > 200L) this.buildRing(want, style, width);
         float k = appear * this.ringR / (float)this.ringBuiltP;
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(this.cx, this.cy);
         context.getMatrices().rotate(time * OrbitLook.ringSpin * 0.01F);
         context.getMatrices().scale(k, k);
         int rc = this.ringDim / 2;
         context.drawTexture(RenderPipelines.GUI_TEXTURED, this.ringId, -rc, -rc, 0.0F, 0.0F, this.ringDim, this.ringDim, this.ringDim, this.ringDim,
            al(open * OrbitLook.ringOpacity / 100.0F) | primary);
         context.getMatrices().popMatrix();
      }

      for (int i = 0; i < n; i++) {
         this.segHover[i] = this.approach(this.segHover[i], i == hover ? 1.0F : 0.0F, 14.0F);
         this.selAnim[i] = this.approach(this.selAnim[i], this.segs == CATS && i == this.selected ? 1.0F : 0.0F, 10.0F);
      }

      // Center hub: logo, or the hovered tile's icon and name (cross-fades)
      if (hover >= 0) this.hubSeg = hover;
      this.hubAnim = this.approach(this.hubAnim, hover >= 0 ? 1.0F : 0.0F, 12.0F);
      float hubScale = 0.7F + 0.3F * open;
      float hr = this.hubR * hubScale;
      float glowK = OrbitLook.tileGlow / 45.0F;
      if (glowK > 0.01F) GuiParticles.glow(context, this.cx, this.cy, hr * 1.8F, al(open * 0.35F * Math.min(2.0F, glowK)) | primary);
      this.circle(context, DISC_ID, this.cx, this.cy, hr, al(open) | GuiStyle.blend(OrbitLook.hub(), primary, 0.12F));
      this.circle(context, RIM_ID, this.cx, this.cy, hr, al(open * 0.85F) | primary);
      if (OrbitLook.hubRings) this.circle(context, RIM_ID, this.cx, this.cy, hr - 5, al(open * 0.2F) | primary);
      if (open > 0.3F) {
         float logoA = open * (1.0F - this.hubAnim);
         String hubText = this.segs == CATS ? "MODULES" : OrbitLook.hubText;
         if (logoA > 0.02F) {
            int ls = OrbitLook.showLogo ? Math.round(hr * 0.9F) : 0;
            if (ls > 0) GuiStyle.drawLogo(context, this.cx - ls / 2, this.cy - ls / 2 - 4, ls, primary, logoA);
            if (hubText != null && !hubText.isBlank()) {
               context.getMatrices().pushMatrix();
               float ts = ls > 0 ? 0.62F : Math.min(1.0F, hr * 1.6F / Math.max(1, this.textRenderer.getWidth(hubText)));
               context.getMatrices().translate(this.cx, ls > 0 ? this.cy + ls / 2.0F - 1.0F : this.cy - 4.0F * ts);
               context.getMatrices().scale(ts, ts);
               GuiStyle.textCentered(context, this.textRenderer, hubText, 0, 0, al(logoA * 0.8F) | text);
               context.getMatrices().popMatrix();
            }
         }
         float ha = open * this.hubAnim;
         if (ha > 0.03F && this.hubSeg < n) {
            int isz = Math.max(12, Math.round(hr * 0.62F));
            this.drawSegIcon(context, this.segs[this.hubSeg], this.cx - isz / 2, this.cy - isz / 2 - 6, isz, al(ha) | text);
            String hl = this.segs[this.hubSeg].label().toUpperCase(Locale.ROOT);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(this.cx, this.cy + isz / 2.0F);
            float lsz = Math.min(0.75F, (hr * 1.6F) / Math.max(1, this.textRenderer.getWidth(hl)));
            context.getMatrices().scale(lsz, lsz);
            GuiStyle.textCentered(context, this.textRenderer, hl, 0, 0, al(ha) | primary);
            context.getMatrices().popMatrix();
         }
      }

      // Tiles
      float rimBase = OrbitLook.tileRim / 100.0F;
      float tint = OrbitLook.tileTint / 100.0F;
      for (int i = 0; i < n; i++) {
         float[] p = this.tilePos(i, appear);
         float h = this.segHover[i];
         float sel = this.selAnim[i];
         float hs = Math.max(h, sel);
         float r = this.tileR * p[2] * (1.0F + OrbitLook.hoverGrow / 100.0F * h) * (0.6F + 0.4F * appear);
         float ta = appear * p[3];
         if (ta < 0.025F || r < 1.0F) continue;
         if (hs > 0.02F && OrbitLook.tileGlow > 0) {
            GuiParticles.glow(context, p[0], p[1], r * 2.3F, al(ta * OrbitLook.tileGlow / 100.0F * hs) | primary);
         }
         int fill = GuiStyle.blend(OrbitLook.tileColor, primary, Math.min(1.0F, tint + 0.22F * h + 0.55F * sel));
         int rimA = al(ta * (rimBase + (1.0F - rimBase) * hs));
         switch (OrbitLook.tileShape) {
            case 1 -> {
               int ri = Math.round(r), x0 = Math.round(p[0]) - ri, y0 = Math.round(p[1]) - ri;
               int rad = Math.max(2, Math.round(r * 0.35F));
               Round.rect(context, x0, y0, ri * 2, ri * 2, rad, al(ta) | fill);
               Round.outline(context, x0, y0, ri * 2, ri * 2, rad, rimA | primary);
            }
            case 2 -> {
               this.circle(context, DISC_ID, p[0], p[1], r, al(ta * (0.18F + 0.5F * hs)) | fill);
               this.circle(context, RIM_ID, p[0], p[1], r, al(ta * (0.55F + 0.45F * hs)) | primary);
            }
            default -> {
               this.circle(context, DISC_ID, p[0], p[1], r, al(ta) | fill);
               this.circle(context, RIM_ID, p[0], p[1], r, rimA | primary);
            }
         }
         int isz = Math.max(10, Math.round(r * 0.78F));
         int icol = sel > 0.5F || h > 0.5F ? text : OrbitLook.icons();
         this.drawSegIcon(context, this.segs[i], Math.round(p[0] - isz / 2.0F), Math.round(p[1] - isz / 2.0F), isz, al(ta) | icol);
         float la = switch (OrbitLook.labelMode) {
            case 1 -> hs;
            case 2 -> 0.0F;
            default -> 0.7F + 0.3F * h;
         };
         if (la > 0.02F) {
            String label = this.segs[i].label().toUpperCase(Locale.ROOT);
            float ls = MathHelper.clamp(OrbitLook.labelSize, 40, 120) / 100.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(p[0], p[1] + r + 4);
            context.getMatrices().scale(ls, ls);
            GuiStyle.textCentered(context, this.textRenderer, label, 0, 0, al(ta * la) | (h > 0.5F || sel > 0.5F ? text : OrbitLook.labels()));
            context.getMatrices().popMatrix();
         }
      }

      // Back button under the ring (category ring only)
      if (this.segs == CATS) {
         int bx = this.cx - 32, by = this.backY();
         boolean hovBack = GuiStyle.inRect(mouseX, mouseY, bx, by, 64, 18);
         Round.rect(context, bx, by, 64, 18, 9, al(hovBack ? 0.88F : 0.7F) | GuiStyle.blend(OrbitLook.tileColor, primary, hovBack ? 0.45F : 0.18F));
         Round.outline(context, bx, by, 64, 18, 9, al(hovBack ? 0.75F : 0.32F) | primary);
         GuiStyle.textCentered(context, this.textRenderer, "← Back", this.cx, by + 5, 0xFF000000 | text);
         this.renderPanel(context, mouseX, mouseY, primary, open);
      } else {
         this.renderInfo(context, hover, primary, open);
      }

      // CTRL+F search pill at the bottom
      if (OrbitLook.showSearchPill) {
         int pw = this.textRenderer.getWidth(PILL) + 26;
         int px = this.cx - pw / 2, py = this.vh - 26;
         boolean pHov = GuiStyle.inRect(mouseX, mouseY, px, py, pw, 18);
         Round.rect(context, px, py, pw, 18, 9, al(open * (pHov ? 0.9F : 0.7F)) | GuiStyle.blend(OrbitLook.tileColor, primary, pHov ? 0.35F : 0.12F));
         Round.outline(context, px, py, pw, 18, 9, al(open * (pHov ? 0.8F : 0.4F)) | primary);
         GuiStyle.textCentered(context, this.textRenderer, PILL, this.cx, py + 5, al(open) | text);
      }

      // Customize, top right
      {
         int w = this.customizeW(), x = this.vw - w - 10, y = 8;
         boolean hov = !this.preview && GuiStyle.inRect(mouseX, mouseY, x, y, w, 16);
         this.customizeHover = this.approach(this.customizeHover, hov ? 1.0F : 0.0F, 16.0F);
         float ch = this.customizeHover;
         Round.rect(context, x, y, w, 16, 8, al(open * (0.55F + 0.35F * ch)) | GuiStyle.blend(OrbitLook.panelColor, primary, 0.1F + 0.3F * ch));
         Round.outline(context, x, y, w, 16, 8, al(open * (0.3F + 0.5F * ch)) | primary);
         GuiStyle.sidebarIcon(context, 3, x + 7, y + 3, 10, al(open) | (ch > 0.5F ? text : primary));
         GuiStyle.text(context, this.textRenderer, CUSTOMIZE, x + 21, y + 4, al(open * (0.75F + 0.25F * ch)) | text);
      }

      if (OrbitLook.showHint) {
         String hint = this.segs == CATS ? "Click: toggle  •  Right-click / ⚙: settings  •  ESC: close" : "Click a tile  •  ESC: close";
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(this.panelX + this.panelW / 2.0F, this.vh - 20.0F);
         context.getMatrices().scale(0.7F, 0.7F);
         GuiStyle.textCentered(context, this.textRenderer, hint, 0, 0, al(0.43F * open) | text);
         context.getMatrices().popMatrix();
      }
   }

   private int backY() {
      return this.cy + this.ringR + this.tileR + 14;
   }

   private void drawSegIcon(DrawContext context, Seg seg, int x, int y, int size, int argb) {
      if (seg.category() != null) {
         GuiStyle.categoryIcon(context, seg.icon(), x, y, size, argb);
      } else if (seg.tab() == 3 || seg.tab() == 8 || !GuiStyle.tabIcon(context, seg.tab(), x, y, size, argb)) {
         // Settings uses the gear and Cosmetics the shirt; the rest have their page images
         GuiStyle.sidebarIcon(context, seg.icon(), x, y, size, argb);
      }
   }

   /** Rounded panel with a soft accent glow and sheen (the module list and the info card share it). */
   private void card(DrawContext context, int x, int y, int w, int h, int primary, float a) {
      int r = MathHelper.clamp(OrbitLook.panelRadius, 0, 20);
      if (OrbitLook.panelGlow) {
         Round.shadow(context, x, y, w, h, r, 6, al(a * 0.16F) | primary);
         Round.shadow(context, x, y, w, h, r, 2, al(a * 0.12F) | primary);
      }
      Round.rect(context, x, y, w, h, r, al(a * OrbitLook.panelOpacity / 100.0F) | OrbitLook.panelColor & 0xFFFFFF);
      if (OrbitLook.panelSheen > 0) {
         int in = Math.max(r, 4);
         context.fillGradient(x + in, y + 1, x + w - in, y + 40, al(a * OrbitLook.panelSheen / 100.0F) | primary, 0);
      }
      if (OrbitLook.panelBorder > 0) Round.outline(context, x, y, w, h, r, al(a * OrbitLook.panelBorder / 100.0F) | primary);
   }

   /** Main ring: what the hovered tile does, plus a quick overview, in the side panel. */
   private void renderInfo(DrawContext context, int hover, int primary, float open) {
      Seg seg = this.segs[Math.max(0, Math.min(this.segs.length - 1, hover >= 0 ? hover : this.hubSeg))];
      int text = OrbitLook.textColor & 0xFFFFFF;
      int pw = this.panelW;
      int slideDir = OrbitLook.panelSide == 1 ? 1 : -1;
      int px = this.panelX + slideDir * (int)((1.0F - open) * 30.0F);
      int py = this.panelY;
      int ph = this.panelH;
      this.card(context, px, py, pw, ph, primary, open);
      int y0 = py + 12;
      if (OrbitLook.brandText != null && !OrbitLook.brandText.isBlank()) {
         GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(OrbitLook.brandText, pw - 28), px + 14, y0, al(open) | primary);
      }
      if (OrbitLook.subText != null && !OrbitLook.subText.isBlank()) {
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(px + 14, py + 24);
         context.getMatrices().scale(0.7F, 0.7F);
         GuiStyle.text(context, this.textRenderer, OrbitLook.subText, 0, 0, al(open * 0.55F) | text);
         context.getMatrices().popMatrix();
      }

      int iy = py + 44;
      Round.rect(context, px + 14, iy, 34, 34, OrbitLook.tileShape == 1 ? 9 : 17, al(open * 0.25F) | primary);
      this.drawSegIcon(context, seg, px + 21, iy + 7, 20, al(open) | text);
      GuiStyle.text(context, this.textRenderer, seg.label(), px + 58, iy + 6, al(open) | text);
      GuiStyle.text(context, this.textRenderer, hover >= 0 ? "Click to open" : "Hover a tile", px + 58, iy + 18, al(open) | OrbitLook.desc());
      int y = iy + 46;
      for (OrderedText line : this.textRenderer.wrapLines(StringVisitable.plain(seg.desc()), pw - 28)) {
         context.drawTextWithShadow(this.textRenderer, line, px + 14, y, al(open * 0.9F) | GuiStyle.blend(OrbitLook.desc(), text, 0.4F));
         y += 11;
      }

      // Per-category counts
      y += 10;
      int total = 0, on = 0;
      int rr = MathHelper.clamp(OrbitLook.rowRadius, 0, 10);
      for (int c = 0; c < CATS.length && c < this.rows.size(); c++) {
         int cOn = 0;
         for (Row r : this.rows.get(c)) if (r.on().getAsBoolean()) cOn++;
         total += this.rows.get(c).size();
         on += cOn;
         if (!OrbitLook.showCounts || y + 22 > py + ph - 30) continue;
         Round.rect(context, px + 12, y, pw - 24, 20, rr, al(open * OrbitLook.rowOpacity / 170.0F) | GuiStyle.blend(OrbitLook.rowColor, primary, 0.06F));
         GuiStyle.categoryIcon(context, CATS[c].icon(), px + 18, y + 5, 10, al(open * 0.8F) | primary);
         GuiStyle.text(context, this.textRenderer, CATS[c].label(), px + 34, y + 6, al(open) | text);
         String cnt = cOn + " / " + this.rows.get(c).size();
         GuiStyle.text(context, this.textRenderer, cnt, px + pw - 18 - this.textRenderer.getWidth(cnt), y + 6, al(open * 0.7F) | text);
         y += 24;
      }
      String stat = on + " / " + total + " modules on";
      GuiStyle.text(context, this.textRenderer, stat, px + 14, py + ph - 18, al(open) | primary);
   }

   private List<Row> visibleRows() {
      String q = this.search.trim();
      if (q.isEmpty()) return this.rows.isEmpty() ? List.of() : this.rows.get(Math.min(this.selected, this.rows.size() - 1));
      // Searching looks through every category
      List<Row> out = new ArrayList<>();
      for (List<Row> list : this.rows) {
         for (Row r : list) {
            if (ModuleDescriptions.matches(r.label(), q) || r.label().toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) out.add(r);
         }
      }
      return out;
   }

   private int searchW() {
      return Math.min(100, this.panelW / 2 - 10);
   }

   private int searchX() {
      return this.panelX + this.panelW - this.searchW() - 10;
   }

   /** The on / off control at the end of a row, in the chosen style. */
   private void toggle(DrawContext context, int tx, int y, int rowH, boolean on, float t, int primary, float a) {
      int ty = y + (rowH - 12) / 2;
      int text = OrbitLook.textColor & 0xFFFFFF;
      switch (OrbitLook.toggleStyle) {
         case 1 -> {
            float c = tx + 18, cyy = ty + 6;
            this.circle(context, RIM_ID, c, cyy, 6.5F, al(a * (0.45F + 0.55F * t)) | (t > 0.5F ? primary : text));
            if (t > 0.02F) this.circle(context, DISC_ID, c, cyy, 3.5F * t + 0.5F, al(a * t) | primary);
         }
         case 2 -> {
            int bx = tx + 12;
            Round.rect(context, bx, ty, 12, 12, 3, al(a * (0.18F + 0.72F * t)) | GuiStyle.blend(OrbitLook.rowColor, primary, t));
            Round.outline(context, bx, ty, 12, 12, 3, al(a * (0.45F + 0.4F * t)) | (t > 0.5F ? primary : text));
            if (t > 0.5F) {
               // A small tick
               int c = al(a * (t - 0.5F) * 2.0F) | GuiStyle.blend(primary, 0xFFFFFF, 0.85F);
               context.fill(bx + 3, ty + 6, bx + 5, ty + 8, c);
               context.fill(bx + 5, ty + 7, bx + 6, ty + 9, c);
               context.fill(bx + 6, ty + 5, bx + 7, ty + 8, c);
               context.fill(bx + 7, ty + 4, bx + 8, ty + 6, c);
               context.fill(bx + 8, ty + 3, bx + 9, ty + 5, c);
            }
         }
         case 3 -> {
            String s = on ? "ON" : "OFF";
            GuiStyle.text(context, this.textRenderer, s, tx + 24 - this.textRenderer.getWidth(s), ty + 2, al(a) | (on ? primary : OrbitLook.desc()));
         }
         default -> GuiStyle.toggleSwitch(context, tx, ty, 24, 12, on, t, primary, a);
      }
   }

   private void renderPanel(DrawContext context, int mouseX, int mouseY, int primary, float open) {
      float speed = MathHelper.clamp(OrbitLook.animSpeed / 100.0F, 0.25F, 3.0F);
      float slide = ease((System.currentTimeMillis() - this.switchedAt) / 260.0F * speed) * open;
      int text = OrbitLook.textColor & 0xFFFFFF;
      int pw = this.panelW;
      int ph = this.panelH;
      int slideDir = OrbitLook.panelSide == 1 ? 1 : -1;
      int px = this.panelX + slideDir * (int)((1.0F - slide) * 26.0F);
      int py = this.panelY;
      this.card(context, px, py, pw, ph, primary, slide);
      if (slide < 0.03F) return;

      // Header: icon, name, count and search
      Seg seg = this.segs[Math.min(this.selected, this.segs.length - 1)];
      List<Row> list = this.visibleRows();
      boolean searching = !this.search.trim().isEmpty();
      this.drawSegIcon(context, searching ? MAIN[0] : seg, px + 12, py + 10, 12, al(slide) | primary);
      GuiStyle.text(context, this.textRenderer, searching ? "Search" : seg.label(), px + 30, py + 9, al(slide) | text);
      int onCount = 0;
      for (Row r : list) if (r.on().getAsBoolean()) onCount++;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(px + 30, py + 20);
      context.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(context, this.textRenderer, list.size() + " modules  •  " + onCount + " on", 0, 0, al(slide * 0.85F) | OrbitLook.desc());
      context.getMatrices().popMatrix();

      int sw = this.searchW();
      int sx = px + pw - sw - 10;
      int sy = py + 9;
      boolean sHov = GuiStyle.inRect(mouseX, mouseY, sx, sy, sw, 16);
      Round.rect(context, sx, sy, sw, 16, 8, al(slide * (sHov || this.searchFocused ? 0.32F : 0.19F)));
      Round.outline(context, sx, sy, sw, 16, 8, this.searchFocused ? al(slide) | primary : al(slide * 0.19F) | text);
      String shown = this.search;
      while (!shown.isEmpty() && this.textRenderer.getWidth(shown) > sw - 22) shown = shown.substring(1);
      if (shown.isEmpty() && !this.searchFocused) {
         GuiStyle.text(context, this.textRenderer, "⌕ Search", sx + 7, sy + 4, al(slide * 0.5F) | text);
      } else {
         GuiStyle.text(context, this.textRenderer, shown + (this.searchFocused && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : ""), sx + 7, sy + 4, al(slide) | text);
      }

      // Rows
      int listY = py + 34;
      int listH = ph - 42;
      int rowH = MathHelper.clamp(OrbitLook.rowHeight, 22, 40);
      int gap = MathHelper.clamp(OrbitLook.rowGap, 0, 10);
      int rr = MathHelper.clamp(OrbitLook.rowRadius, 0, 14);
      boolean showDesc = OrbitLook.rowDesc;
      this.scrollMax = Math.max(0, list.size() * (rowH + gap) - gap - listH);
      this.scrollTarget = MathHelper.clamp(this.scrollTarget, 0.0F, this.scrollMax);
      this.scrollPos = this.approach(this.scrollPos, this.scrollTarget, 16.0F);
      this.rowHits.clear();
      context.enableScissor(px + 1, listY, px + pw - 1, listY + listH);
      int rx = px + 8;
      int rw = pw - 16 - (this.scrollMax > 0 ? 6 : 0);
      if (list.isEmpty()) {
         GuiStyle.textCentered(context, this.textRenderer, searching ? "No modules match" : "No modules", px + pw / 2, listY + 20, al(slide * 0.56F) | text);
      }
      // Animated list: rows glide to their new slot; rows that stop matching (search, category switch) fade and shrink out
      float glide = 1.0F - (float)Math.exp(-14.0F * this.dt);
      float fadeStep = this.dt / 0.2F;
      java.util.Set<String> keep = new java.util.HashSet<>();
      List<Row> draw = new ArrayList<>(list);
      for (int i = 0; i < list.size(); i++) {
         Row r = list.get(i);
         keep.add(r.label());
         float target = i * (rowH + gap);
         float pres = this.rowPresence.getOrDefault(r.label(), 0.0F);
         Float cur = this.rowYAnim.get(r.label());
         if (cur == null || pres <= 0.01F) cur = target;
         this.rowYAnim.put(r.label(), cur + (target - cur) * glide);
         this.rowPresence.put(r.label(), Math.min(1.0F, pres + fadeStep));
         this.rowCache.put(r.label(), r);
      }
      for (String key : new ArrayList<>(this.rowPresence.keySet())) {
         if (keep.contains(key)) continue;
         float p = this.rowPresence.get(key) - fadeStep;
         if (p <= 0.0F) {
            this.rowPresence.remove(key);
            this.rowYAnim.remove(key);
            continue;
         }
         this.rowPresence.put(key, p);
         Row r = this.rowCache.get(key);
         if (r != null) draw.add(r);
      }
      float rowA = MathHelper.clamp(OrbitLook.rowOpacity / 100.0F, 0.0F, 1.0F);
      for (Row row : draw) {
         boolean live = keep.contains(row.label());
         float pres = this.rowPresence.getOrDefault(row.label(), 1.0F);
         float ra = slide * pres;
         int y = listY + Math.round(this.rowYAnim.getOrDefault(row.label(), 0.0F)) - Math.round(this.scrollPos);
         if (y + rowH < listY || y > listY + listH || ra < 0.025F) continue;
         boolean popped = pres < 0.999F;
         if (popped) {
            float sc = 0.92F + 0.08F * pres;
            float ccx = rx + rw / 2.0F, ccy = y + rowH / 2.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(ccx, ccy);
            context.getMatrices().scale(sc, sc);
            context.getMatrices().translate(-ccx, -ccy);
         }
         boolean inList = live && mouseY >= listY && mouseY <= listY + listH;
         boolean hov = inList && GuiStyle.inRect(mouseX, mouseY, rx, y, rw, rowH);
         boolean on = row.on().getAsBoolean();
         float h = this.approach(this.rowHover.getOrDefault(row.label(), 0.0F), hov ? 1.0F : 0.0F, 18.0F);
         this.rowHover.put(row.label(), h);
         float t = this.approach(this.toggleAnim.getOrDefault(row.label(), on ? 1.0F : 0.0F), on ? 1.0F : 0.0F, 16.0F);
         this.toggleAnim.put(row.label(), t);

         int bg = GuiStyle.blend(OrbitLook.rowColor, primary, 0.06F + 0.10F * t + 0.06F * h);
         Round.rect(context, rx, y, rw, rowH, rr, al(ra * Math.min(1.0F, rowA + 0.1F * h)) | bg);
         if (OrbitLook.enabledBar && t > 0.02F) Round.rect(context, rx + 3, y + 6, 2, rowH - 12, 1, al(ra * t) | primary);
         if (h > 0.02F) Round.outline(context, rx, y, rw, rowH, rr, al(ra * 0.35F * h) | primary);

         int textRight = rx + rw - 64;
         String sub = !showDesc ? "" : searching ? row.category() + (row.desc().isEmpty() ? "" : "  •  " + row.desc()) : row.desc();
         int nameY = sub.isEmpty() ? y + (rowH - 8) / 2 : y + rowH / 2 - 9;
         int nameRgb = on ? text : GuiStyle.blend(OrbitLook.panelColor, text, 0.88F);
         GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(row.label(), textRight - rx - 12), rx + 10, nameY, al(ra) | nameRgb);
         if (!sub.isEmpty()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(rx + 10, y + rowH / 2.0F + 3.0F);
            context.getMatrices().scale(0.72F, 0.72F);
            GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(sub, (int)((textRight - rx - 12) / 0.72F)), 0, 0, al(ra * 0.9F) | OrbitLook.desc());
            context.getMatrices().popMatrix();
         }

         int tx = rx + rw - 32;
         this.toggle(context, tx, y, rowH, on, t, primary, ra);
         int gearX = -1;
         if (row.settings() != null) {
            gearX = tx - 22;
            int gy = y + (rowH - 16) / 2;
            boolean gHov = inList && GuiStyle.inRect(mouseX, mouseY, gearX - 2, gy, 16, 16);
            if (gHov) Round.rect(context, gearX - 2, gy, 16, 16, 5, al(ra * 0.25F) | primary);
            GuiStyle.sidebarIcon(context, 3, gearX + 1, gy + 3, 10, al(ra * (gHov ? 1.0F : 0.55F)) | text);
         }

         if (inList) this.rowHits.add(new RowHit(rx, Math.max(y, listY), rw, Math.min(y + rowH, listY + listH) - Math.max(y, listY), gearX, row));
         if (popped) context.getMatrices().popMatrix();
      }

      context.disableScissor();
      GuiStyle.scrollbar(context, px + pw - 10, listY, listH, Math.round(this.scrollPos), this.scrollMax, primary, slide);
   }

   // ---- Input --------------------------------------------------------------------------

   /** Ctrl+F / the search pill: show the module list and start typing. */
   private void startSearch() {
      if (this.segs != CATS) {
         this.segs = CATS;
         this.selected = 0;
         this.layoutTiles();
      }
      this.searchFocused = true;
      this.scrollPos = this.scrollTarget = 0.0F;
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.preview) return true;
      double mx = click.x() / this.scale;
      double my = click.y() / this.scale;
      int cw = this.customizeW();
      if (GuiStyle.inRect(mx, my, this.vw - cw - 10, 8, cw, 16)) {
         this.client.setScreen(new LookEditorScreen(this, OrbitLook.editor()));
         return true;
      }
      int pw0 = this.textRenderer.getWidth(PILL) + 26;
      if (OrbitLook.showSearchPill && GuiStyle.inRect(mx, my, this.cx - pw0 / 2, this.vh - 26, pw0, 18)) {
         this.startSearch();
         return true;
      }
      if (this.segs == CATS) {
         if (GuiStyle.inRect(mx, my, this.cx - 32, this.backY(), 64, 18)) {
            this.segs = MAIN;
            this.search = "";
            this.searchFocused = false;
            this.layoutTiles();
            return true;
         }

         if (GuiStyle.inRect(mx, my, this.searchX(), this.panelY + 9, this.searchW(), 16)) {
            this.searchFocused = true;
            return true;
         }

         this.searchFocused = false;
         for (RowHit hit : this.rowHits) {
            if (GuiStyle.inRect(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) {
               Row row = hit.row();
               boolean gear = hit.gearX() >= 0 && mx >= hit.gearX() - 3 && mx < hit.gearX() + 15;
               if (click.button() == 1 || gear) {
                  if (row.settings() != null) row.settings().run();
               } else {
                  row.click().run();
                  com.voidcyan.client.module.IslandHud.moduleToggled(row.label(), row.on().getAsBoolean());
                  VoidCyanClient.saveConfig();
               }

               return true;
            }
         }
      }

      int seg = this.segmentAt(mx, my);
      if (seg >= 0) {
         if (this.segs == CATS) {
            this.selected = seg;
            this.scrollPos = this.scrollTarget = 0.0F;
            this.search = "";
            this.switchedAt = System.currentTimeMillis();
         } else if (this.segs[seg].tab() == -2) {
            this.segs = CATS;
            this.selected = 0;
            this.scrollPos = this.scrollTarget = 0.0F;
            this.layoutTiles();
         } else {
            ClickGuiScreen.startTab = this.segs[seg].tab();
            this.client.setScreen(new ClickGuiScreen(this));
         }

         return true;
      }

      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.segs != CATS) return true;
      this.scrollTarget = MathHelper.clamp(this.scrollTarget - (float)(MathHelper.clamp(verticalAmount, -3.0, 3.0) * 32.0), 0.0F, this.scrollMax);
      return true;
   }

   @Override
   public boolean charTyped(CharInput input) {
      if (this.segs != CATS) return super.charTyped(input);
      int cp = input.codepoint();
      if (cp < 32 || cp == 127) return true;
      // Typing anywhere starts a search
      this.searchFocused = true;
      if (this.search.length() < 24) {
         this.search += new String(Character.toChars(cp));
         this.scrollPos = this.scrollTarget = 0.0F;
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (key == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
         this.startSearch();
         return true;
      }
      if (key == GLFW.GLFW_KEY_ESCAPE) {
         if (this.searchFocused || !this.search.isEmpty()) {
            this.search = "";
            this.searchFocused = false;
         } else {
            this.close();
         }
         return true;
      }

      if (this.segs == CATS && key == GLFW.GLFW_KEY_BACKSPACE && !this.search.isEmpty()) {
         this.search = this.search.substring(0, this.search.length() - 1);
         return true;
      }

      return super.keyPressed(input);
   }

   @Override
   public boolean shouldPause() {
      return false;
   }
}
