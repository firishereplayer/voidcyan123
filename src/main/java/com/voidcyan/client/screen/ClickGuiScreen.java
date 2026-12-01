package com.voidcyan.client.screen;

import com.voidcyan.client.OptimizeManager;
import com.voidcyan.client.FeatureModules;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.CritEffectsManager;
import com.voidcyan.client.menu.MainMenuConfig;
import com.voidcyan.client.menu.MainMenuSettingsScreen;
import com.voidcyan.client.menu.MainMenuTutorialScreen;
import com.voidcyan.client.menu.MenuBackgrounds;
import com.voidcyan.client.menu.MenuPreview;
import net.minecraft.util.Util;
import com.voidcyan.client.module.Notification;
import com.voidcyan.client.module.StreakManager;
import com.voidcyan.client.util.ClickSounds;
import com.voidcyan.client.util.ClientFonts;
import com.voidcyan.client.util.GuiScaleManager;
import com.voidcyan.client.util.NoteManager;
import com.voidcyan.client.util.PlayerModelManager;
import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ClickGuiScreen extends Screen {
   private final Screen parent;
   private final List<ClickGuiScreen.ModuleInfo> modules = new ArrayList<>();
   private final List<ClickGuiScreen.Screenshot> screenshots = new ArrayList<>();
   private final List<ClickGuiScreen.BackgroundFile> backgroundFiles = new ArrayList<>();
   public static int startTab = -1;
   /** Dev tests: which Global Settings page to open on (3 = Performance). */
   public static int startSubTab = -1;
   private int currentTab = 0;
   private int targetTab = 0;
   private int scrollOffset = 0;
   private int maxScrollOffset = 0;
   private int moduleCardW;
   private int moduleCardH = 44;
   private int moduleListBottom = Integer.MAX_VALUE;
   private int targetScrollOffset = 0;
   private boolean isDraggingScrollbar = false;
   private int dragStartY = 0;
   private int dragStartScroll = 0;
   private String moduleSearchInput = "";
   private String screenshotSearchInput = "";
   private boolean isModuleSearchFocused = false;
   private boolean isScreenshotSearchFocused = false;
   private String selectedModuleCategory = "All";
   private static final String[] MODULE_CATEGORIES = new String[]{
      "All", "Combat", "Items", "World", "HUD", "Player", "Active"
   };
   private final String[] tabNames = new String[]{
      "Modules", "Screenshots", "Backgrounds", "Settings", "Friends", "Config", "Statistics", "Extras", "Cosmetics"
   };
   private final String[] extrasSubTabs = new String[]{"Calculator", "Farms", "Model", "Recipes", "Notes", "Chess", "Arcade", "Skins"};
   private SkinPanel skinPanel;

   private SkinPanel skinPanel() {
      if (this.skinPanel == null) this.skinPanel = new SkinPanel();
      return this.skinPanel;
   }
   private int extrasSubTab = 0;
   /** The Extras sub tabs that are shown, in order (Notes is gone). */
   private static final int[] EXTRAS_SHOWN = {0, 1, 2, 3, 5, 6, 7};
   private String recipeSearch = "";
   private boolean isRecipeSearchFocused = false;
   private RecipeViewer recipeViewer;

   private RecipeViewer recipeViewer() {
      if (this.recipeViewer == null) this.recipeViewer = new RecipeViewer();
      return this.recipeViewer;
   }
   private boolean isConfigNameFocused = false;
   private int selectedNoteIndex = -1;
   private boolean isNoteTitleFocused = false;
   private boolean isNoteContentFocused = false;
   private int noteContentScrollOffset = 0;
   private String configNameInput = "";
   private String namedConfigStatus = "";
   private String calculatorInput = "";
   private String calculatorResult = "";
   private boolean isCalculatorInputFocused = false;
   // Extras > Farms: profit calculators. Inputs are static so they survive reopening the GUI.
   private static final String[] FARM_TYPES = new String[]{"Bone Block"};
   private static final String[] BONE_FIELD_LABELS = new String[]{"Bones from farm", "Bones ordered", "Bone price (each)", "Bone block price (each)"};
   private static final String[] boneInputs = new String[]{"", "", "", ""};
   private static final int FARM_ROW_H = 26;
   private int farmType = 0;
   private int farmFocus = -1;
   private Set<Integer> expandedStreaks = new HashSet<>();
   private int textCursor = 0;
   private float backgroundOpacity = VoidCyanClient.guiBgOpacity / 255.0F;
   private int selectedBackgroundIndex = -1;
   private long lastScreenshotClickTime = 0L;
   private int lastClickedScreenshotIndex = -1;
   private int colorPickerR = 0;
   private int colorPickerG = 255;
   private int colorPickerB = 255;
   private ColorPickerModal colorModal;
   /** True while a GuiCustomizerScreen draws this GUI as its live preview (no blur, no customizer panel). */
   public static boolean previewing;
   /** GUI Customizer, right-click mode: the panel on the right and its slide-in. */
   private GuiCustomizerPanel custPanel;
   private boolean custOpen;
   private float custAnim;
   private boolean showParticles = true;
   private String draggingSlider = null;
   private int sliderContentX = 0;
   private int sliderContentY = 0;
   private int sliderContentW = 0;
   private long openTime = 0L;

   /** Plays the opening animation again (the live preview's Replay). */
   void replayOpen() {
      this.openTime = System.currentTimeMillis();
      this.backParticles.reset();
   }

   /** Glow, vignette and particles behind the window (Main GUI Style > Effects). */
   private void renderBackEffects(DrawContext c, int primary, float open) {
      int acc = primary & 0xFFFFFF;
      if (GuiLook.bgGlow > 0) {
         int a = Math.round(Math.min(60, GuiLook.bgGlow) / 100.0F * open * 255.0F);
         GuiParticles.glow(c, this.width / 2.0F, this.height / 2.0F, Math.max(this.width, this.height) * 0.55F, a << 24 | acc);
      }
      if (GuiLook.bgVignette > 0) GuiParticles.vignette(c, this.width, this.height, GuiLook.bgVignette, open);
      if (GuiLook.bgParticles > 0) {
         float dt = Math.min(0.1F, this.frameScale / 60.0F);
         this.backParticles.draw(c, this.width, this.height, dt, GuiLook.bgParticles, GuiLook.bgParticleCount, GuiLook.bgParticleSpeed, GuiLook.bgParticleSize,
            GuiLook.bgParticleColor, GuiLook.bgParticleOpacity, GuiLook.bgParticleWind, acc, open);
      }
   }

   /** A point d along the edge of a rounded box (clockwise from the top left, after the corner). */
   private static float[] edgePoint(float d, int x, int y, int w, int h, int r) {
      float sx = Math.max(0, w - 2 * r), sy = Math.max(0, h - 2 * r), q = (float)(Math.PI * r / 2.0);
      float[] seg = {sx, q, sy, q, sx, q, sy, q};
      float per = 0;
      for (float v : seg) per += v;
      if (per <= 0) return new float[]{x, y};
      d = ((d % per) + per) % per;
      int i = 0;
      while (i < 7 && d > seg[i]) d -= seg[i++];
      float t = seg[i] <= 0 ? 0 : d / seg[i];
      return switch (i) {
         case 0 -> new float[]{x + r + sx * t, y};
         case 2 -> new float[]{x + w, y + r + sy * t};
         case 4 -> new float[]{x + w - r - sx * t, y + h};
         case 6 -> new float[]{x, y + h - r - sy * t};
         default -> {
            // corner arcs: 1 top right, 3 bottom right, 5 bottom left, 7 top left
            float cx = i == 1 || i == 3 ? x + w - r : x + r, cy = i == 1 || i == 7 ? y + r : y + h - r;
            double start = i == 1 ? -Math.PI / 2 : i == 3 ? 0 : i == 5 ? Math.PI / 2 : Math.PI;
            double ang = start + t * Math.PI / 2;
            yield new float[]{cx + (float)Math.cos(ang) * r, cy + (float)Math.sin(ang) * r};
         }
      };
   }

   /** The line around the window: solid, pulsing, rainbow, a light running around it, or corner brackets. */
   private void drawEdgeLine(DrawContext c, int x, int y, int w, int h, int primary, float open) {
      int style = Math.max(0, Math.min(GuiLook.EDGE_STYLES.length - 1, GuiLook.edgeLine));
      int t = Math.max(1, Math.min(6, GuiLook.edgeThickness));
      int r = GuiStyle.square() ? 0 : Math.max(0, GuiStyle.WINDOW_RADIUS);
      long now = Util.getMeasuringTimeMs();
      float a = Math.max(0, Math.min(100, GuiLook.edgeOpacity)) / 100.0F * open;
      int rgb = GuiLook.edgeColor == -1 ? primary & 0xFFFFFF : GuiLook.edgeColor & 0xFFFFFF;
      if (style == 2) a *= 0.35F + 0.65F * (0.5F + 0.5F * (float)Math.sin(now / 360.0));
      if (style == 3) rgb = java.awt.Color.HSBtoRGB(now % 5000L / 5000.0F, 0.65F, 1.0F) & 0xFFFFFF;
      if (a <= 0.01F) return;
      int argb = Math.round(a * 255.0F) << 24 | rgb;
      if (style == 5) {
         int len = Math.max(10, Math.min(w, h) / 7), g = 2, x0 = x - g - t, y0 = y - g - t, x1 = x + w + g, y1 = y + h + g;
         c.fill(x0, y0, x0 + len, y0 + t, argb);
         c.fill(x0, y0, x0 + t, y0 + len, argb);
         c.fill(x1 + t - len, y0, x1 + t, y0 + t, argb);
         c.fill(x1, y0, x1 + t, y0 + len, argb);
         c.fill(x0, y1, x0 + len, y1 + t, argb);
         c.fill(x0, y1 + t - len, x0 + t, y1 + t, argb);
         c.fill(x1 + t - len, y1, x1 + t, y1 + t, argb);
         c.fill(x1, y1 + t - len, x1 + t, y1 + t, argb);
         return;
      }
      int baseArgb = style == 4 ? Math.round(a * 0.35F * 255.0F) << 24 | rgb : argb;
      for (int i = 0; i < t; i++) {
         int o = i + 1;
         GuiStyle.roundedOutline(c, x - o, y - o, w + o * 2, h + o * 2, r > 0 ? r + o : 0, baseArgb);
      }
      if (style == 4) {
         // A light running around the window, fading behind it
         int bx = x - 1, by = y - 1, bw = w + 2, bh = h + 2, br = r > 0 ? r + 1 : 0;
         float per = 2 * Math.max(0, bw - 2 * br) + 2 * Math.max(0, bh - 2 * br) + (float)(2 * Math.PI * br);
         float head = now % 2600L / 2600.0F * per, trail = Math.max(40, per / 7);
         int steps = Math.max(8, Math.round(trail / 2));
         for (int k = 0; k < steps; k++) {
            float f = 1.0F - k / (float)steps;
            float[] p = edgePoint(head - k * trail / steps, bx, by, bw, bh, br);
            int pa = Math.round(a * f * f * 255.0F);
            int px = Math.round(p[0] - t / 2.0F - 0.5F), py = Math.round(p[1] - t / 2.0F - 0.5F);
            c.fill(px, py, px + t + 1, py + t + 1, pa << 24 | GuiStyle.blend(rgb, 0xFFFFFF, 0.45F * f) & 0xFFFFFF);
         }
      }
   }

   private long lastAnimationUpdateTime = 0L;
   /** Particles behind the window (Main GUI Style > Effects). */
   private final GuiParticles backParticles = new GuiParticles();
   // Frames worth of time since the last frame, at 60 FPS (per-frame animation steps are multiplied by this so they run at the same speed at any FPS)
   private float frameScale = 1.0F;
   private float sidebarAnimation = 0.0F;
   private float contentAnimation = 0.0F;
   private float[] cardAnimations = new float[0];
   private float tabTransition = 0.0F;
   private int lastModuleCount = 0;
   private int primaryColor = -16711681;
   private int secondaryColor = -16741493;
   private int accentColor = -16720419;
   private boolean sortAZ = false;
   private boolean filterEnabled = false;
   private float azChipHover = 0.0F;
   private float enabledChipHover = 0.0F;
   private float discordHover = 0.0F;
   private File deleteArmedFile = null;
   private long deleteArmedAt = 0L;
   private float[] catChipHover = new float[0];
   private float profileHover = 0.0F;
   private static final String DISCORD_INVITE = "discord.gg/dW6PuJ3kKE";
   private int windowX = 0;
   private int windowY = 0;
   private int windowW = 0;
   private int windowH = 0;
   private Map<String, Identifier> screenshotTextures = new HashMap<>();
   private boolean saveOnRelease;
   private Map<String, Identifier> backgroundTextures = new HashMap<>();
   private Map<String, Integer> backgroundDimensions = new HashMap<>();
   private Map<String, NativeImageBackedTexture> backgroundTextureObjects = new HashMap<>();
   private Map<String, AnimatedTexture> previewAnimatedTextures = new HashMap<>();
   private Map<String, Integer> screenshotDimensions = new HashMap<>();
   private String loadedBackgroundPath = "";
   private float lastScaleFactor = 0.0F;
   private float[] tabHoverProgress = new float[this.tabNames.length];
   private volatile boolean clickGuiPmPickerRunning = false;
   private String clickGuiPmStatus = "";

   protected void init() {
      if (this.exportProxy) {
         // a module settings screen closed back to this stand-in: go straight back to the GUI that owns it
         this.client.setScreen(this.parent);
         return;
      }
      super.init();
      GuiScaleManager.update(this.client);
      this.width = GuiScaleManager.logicalWidth(this.client);
      this.height = GuiScaleManager.logicalHeight(this.client);
   }

   private int sbw() {
      return GuiStyle.orbitSkin ? 0 : GuiStyle.SIDEBAR_W;
   }

   /** Square and 3D GUI types get the depth animations (flip in/out, sinking tab switches, floating shadow, card lift). */
   private static boolean threeD() {
      return GuiStyle.square() && !GuiStyle.orbitSkin;
   }

   // 3D animation state
   private boolean closing = false;
   private long closeAt = 0L;
   private long tabSwitchedAt = 0L;
   private float shadowX = 0.0F;
   private float shadowY = 10.0F;
   private long shadowNanos = 0L;

   /** Overshoots a little past 1 before settling (the window "pops" into place). */
   private static float easeOutBack(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      float c1 = 1.4F, c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   }

   /** Soft shadow under the window that moves away from the cursor, as if lit from it; sells the window floating. */
   private void drawFloatingShadow(DrawContext c, int x, int y, int w, int h, int mouseX, int mouseY, float a) {
      long now = System.nanoTime();
      float dt = this.shadowNanos == 0L ? 0.016F : Math.min(0.1F, (now - this.shadowNanos) / 1.0E9F);
      this.shadowNanos = now;
      float tx = Math.max(-1.0F, Math.min(1.0F, (mouseX - (x + w / 2.0F)) / (w / 2.0F)));
      float ty = Math.max(-1.0F, Math.min(1.0F, (mouseY - (y + h / 2.0F)) / (h / 2.0F)));
      float k = 1.0F - (float)Math.exp(-dt * 5.0F);
      this.shadowX += (-tx * 12.0F - this.shadowX) * k;
      this.shadowY += (10.0F - ty * 8.0F - this.shadowY) * k;
      int sx = Math.round(this.shadowX), sy = Math.round(this.shadowY);
      for (int i = 4; i >= 1; i--) {
         int pad = i * 5;
         int al = (int)(a * 255.0F * (0.13F - i * 0.025F));
         if (al > 2) GuiStyle.roundedRect(c, x - pad + sx, y - pad + sy, w + pad * 2, h + pad * 2, GuiStyle.WINDOW_RADIUS + pad, al << 24);
      }
   }

   @Override
   public void removed() {
      this.closeCustomizerPanel();
      this.custPanel = null;
      this.custAnim = 0.0F;
      GuiStyle.orbitSkin = false;
      this.releasePreviewTextures();
   }

   /** Shrinks an image to at most maxW wide (keeps the aspect ratio) and frees the original. */
   private static NativeImage downscaleForPreview(NativeImage src, int maxW) {
      if (src == null || src.getWidth() <= maxW) return src;
      int h = Math.max(1, Math.round(src.getHeight() * (maxW / (float)src.getWidth())));
      NativeImage dst = new NativeImage(maxW, h, false);
      src.resizeSubRectTo(0, 0, src.getWidth(), src.getHeight(), dst);
      src.close();
      return dst;
   }

   /** Frees the screenshot / background preview textures (full-size images) when the menu closes; they reload lazily. */
   private void releasePreviewTextures() {
      try {
         var tm = MinecraftClient.getInstance().getTextureManager();
         for (Identifier id : this.screenshotTextures.values()) {
            if (id != null) tm.destroyTexture(id);
         }

         for (Identifier id : this.backgroundTextures.values()) {
            if (id != null) tm.destroyTexture(id);
         }

         for (AnimatedTexture tex : this.previewAnimatedTextures.values()) {
            try {
               tex.close();
            } catch (Exception ignored) {
            }
         }
      } catch (Exception ignored) {
      }

      this.screenshotTextures.clear();
      this.screenshotDimensions.clear();
      this.previewAnimatedTextures.clear();
      this.backgroundTextures.clear();
      this.backgroundDimensions.clear();
      this.backgroundTextureObjects.clear();
   }

   @Override
   public void close() {
      // 3D: flip out first; render() calls finishClose() when the animation is done
      if (threeD() && !this.closing && this.client != null && this.client.currentScreen == this) {
         this.closing = true;
         this.closeAt = System.currentTimeMillis();
         return;
      }

      this.finishClose();
   }

   private void finishClose() {
      this.closing = false;
      if (this.parent instanceof OrbitGuiScreen || this.parent instanceof AltGuiScreen) {
         this.client.setScreen(this.parent);
      } else {
         super.close();
      }
   }

   public ClickGuiScreen(Screen parent) {
      super(Text.literal("Void Cyan Click GUI"));
      this.parent = parent;
      GuiStyle.orbitSkin = parent instanceof OrbitGuiScreen || parent instanceof AltGuiScreen;
      GuiStyle.hostTint = parent instanceof AltGuiScreen alt ? alt.hostTint() : 0x1E1236;
      GuiStyle.hostLabel = parent instanceof AltGuiScreen ? "< BACK" : "< ORBIT";
      if (startTab >= 0) {
         this.currentTab = startTab;
         this.targetTab = startTab;
         startTab = -1;
      }
      if (startSubTab >= 0) {
         this.globalSubTab = startSubTab;
         startSubTab = -1;
      }

      this.openTime = System.currentTimeMillis();
      this.initModules();
      this.initScreenshots();
      this.initBackgroundFiles();
      this.backgroundOpacity = VoidCyanClient.guiBgOpacity / 255.0F;
      this.updateThemeColors();
      this.cardAnimations = new float[this.modules.size()];
      this.catChipHover = new float[MODULE_CATEGORIES.length];

      for (int i = 0; i < this.cardAnimations.length; i++) {
         this.cardAnimations[i] = 0.0F;
      }
   }

   /** True for the stand-in made by exportModules: it only holds the module list and hands back to its parent. */
   private boolean exportProxy = false;

   private ClickGuiScreen(Screen parent, boolean exportProxy) {
      super(Text.literal("Void Cyan Click GUI"));
      this.parent = parent;
      this.exportProxy = exportProxy;
      // Screen already holds the game client
      this.initModules();
   }

   /** One module of the full list, for the other GUI types. */
   public record ExportedModule(String name, String description, String category, Runnable toggle, java.util.function.BooleanSupplier enabled, Runnable openSettings) {
   }

   /**
    * Every module the default GUI has (same names, descriptions, categories and settings screens).
    * Settings screens opened from here come back to {@code host} when closed.
    */
   public static List<ExportedModule> exportModules(Screen host) {
      ClickGuiScreen proxy = new ClickGuiScreen(host, true);
      List<ExportedModule> out = new ArrayList<>();
      for (ClickGuiScreen.ModuleInfo m : proxy.modules) {
         boolean[] on = {m.enabled};
         Runnable toggle = () -> {
            m.toggle.run();
            on[0] = !on[0];
            m.enabled = on[0];
         };
         Runnable settings = m.openSettings;
         if ("Emotes".equals(m.name)) {
            settings = () -> {
               ClickGuiScreen gui = new ClickGuiScreen(host);
               gui.uiTestCosmetics(27);
               MinecraftClient.getInstance().setScreen(gui);
            };
         }
         out.add(new ExportedModule(m.name, m.description == null ? "" : m.description, getCategoryForModule(m.name), toggle, () -> on[0], settings));
      }
      return out;
   }

   private void updateThemeColors() {
      this.primaryColor = 0xFF000000 | VoidCyanClient.primaryColorR << 16 | VoidCyanClient.primaryColorG << 8 | VoidCyanClient.primaryColorB;
      int r = VoidCyanClient.primaryColorR;
      int g = VoidCyanClient.primaryColorG;
      int b = VoidCyanClient.primaryColorB;
      this.secondaryColor = 0xFF000000 | r * 2 / 3 << 16 | g * 2 / 3 << 8 | b * 2 / 3;
      this.accentColor = 0xFF000000 | Math.min(255, r + 30) << 16 | Math.min(255, g + 30) << 8 | Math.min(255, b + 30);
      this.colorPickerR = VoidCyanClient.primaryColorR;
      this.colorPickerG = VoidCyanClient.primaryColorG;
      this.colorPickerB = VoidCyanClient.primaryColorB;
   }

   private void initModules() {
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Inventory",
                  () -> VoidCyanClient.isInvHudEnabled = !VoidCyanClient.isInvHudEnabled,
                  VoidCyanClient.isInvHudEnabled,
                  () -> this.client.setScreen(new InvHudSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.invHudX = 10;
                     VoidCyanClient.invHudY = 10;
                     VoidCyanClient.invHudScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your inventory on the HUD")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "FPS Counter",
                  () -> VoidCyanClient.isFpsCounterEnabled = !VoidCyanClient.isFpsCounterEnabled,
                  VoidCyanClient.isFpsCounterEnabled,
                  () -> this.client.setScreen(new FpsCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.fpsCounterX = 10;
                     VoidCyanClient.fpsCounterY = 35;
                     VoidCyanClient.fpsCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays current frames per second")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Coordinates",
                  () -> VoidCyanClient.isCoordinatesEnabled = !VoidCyanClient.isCoordinatesEnabled,
                  VoidCyanClient.isCoordinatesEnabled,
                  () -> this.client.setScreen(new CoordinatesSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.coordinatesX = 10;
                     VoidCyanClient.coordinatesY = 60;
                     VoidCyanClient.coordinatesScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your XYZ position and facing")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "CPS Counter",
                  () -> VoidCyanClient.isCpsEnabled = !VoidCyanClient.isCpsEnabled,
                  VoidCyanClient.isCpsEnabled,
                  () -> this.client.setScreen(new CpsSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.cpsX = 10;
                     VoidCyanClient.cpsY = 110;
                     VoidCyanClient.cpsScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Tracks left and right clicks per second")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Keystrokes",
                  () -> VoidCyanClient.isKeystrokesEnabled = !VoidCyanClient.isKeystrokesEnabled,
                  VoidCyanClient.isKeystrokesEnabled,
                  () -> this.client.setScreen(new KeystrokesSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.keystrokesX = 10;
                     VoidCyanClient.keystrokesY = 135;
                     VoidCyanClient.keystrokesScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays WASD and click key inputs")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Compass",
                  () -> VoidCyanClient.isCompassEnabled = !VoidCyanClient.isCompassEnabled,
                  VoidCyanClient.isCompassEnabled,
                  () -> this.client.setScreen(new CompassSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.compassX = 10;
                     VoidCyanClient.compassY = 165;
                     VoidCyanClient.compassScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows a directional compass on the HUD")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Target HUD",
                  () -> VoidCyanClient.isTargetHudEnabled = !VoidCyanClient.isTargetHudEnabled,
                  VoidCyanClient.isTargetHudEnabled,
                  () -> this.client.setScreen(new TargetHudSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.targetHudX = 150;
                     VoidCyanClient.targetHudY = 150;
                     VoidCyanClient.targetHudScale = 1.0F;
                     VoidCyanClient.targetHudMmoArmorX = 150;
                     VoidCyanClient.targetHudMmoArmorY = 215;
                     VoidCyanClient.targetHudMmoArmorScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays targeted player info and health")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Stats HUD",
                  () -> VoidCyanClient.isStatsHudEnabled = !VoidCyanClient.isStatsHudEnabled,
                  VoidCyanClient.isStatsHudEnabled,
                  () -> this.client.setScreen(new StatsHudSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.statsHudX = 10;
                     VoidCyanClient.statsHudY = 100;
                     VoidCyanClient.statsHudScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Tracks kills, deaths, pops and more")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Armor Status",
                  () -> VoidCyanClient.isArmorStatusEnabled = !VoidCyanClient.isArmorStatusEnabled,
                  VoidCyanClient.isArmorStatusEnabled,
                  () -> this.client.setScreen(new ArmorStatusSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.armorStatusX = 10;
                     VoidCyanClient.armorStatusY = 195;
                     VoidCyanClient.armorStatusScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows armor durability and icons")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Potion Status",
                  () -> VoidCyanClient.isPotionStatusEnabled = !VoidCyanClient.isPotionStatusEnabled,
                  VoidCyanClient.isPotionStatusEnabled,
                  () -> this.client.setScreen(new PotionStatusSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.potionStatusX = 10;
                     VoidCyanClient.potionStatusY = 230;
                     VoidCyanClient.potionStatusScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays active potion effects and timers")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Combo Counter",
                  () -> VoidCyanClient.isComboCounterEnabled = !VoidCyanClient.isComboCounterEnabled,
                  VoidCyanClient.isComboCounterEnabled,
                  () -> this.client.setScreen(new ComboCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.comboCounterX = 10;
                     VoidCyanClient.comboCounterY = 250;
                     VoidCyanClient.comboCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Counts consecutive hits on a target")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Ping Display",
                  () -> VoidCyanClient.isPingDisplayEnabled = !VoidCyanClient.isPingDisplayEnabled,
                  VoidCyanClient.isPingDisplayEnabled,
                  () -> this.client.setScreen(new PingDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.pingDisplayX = 10;
                     VoidCyanClient.pingDisplayY = 280;
                     VoidCyanClient.pingDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your current server ping")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Keyboard Sounds",
                  () -> VoidCyanClient.isKeyboardSoundsEnabled = !VoidCyanClient.isKeyboardSoundsEnabled,
                  VoidCyanClient.isKeyboardSoundsEnabled,
                  () -> this.client.setScreen(new KeyboardSoundsSettingsScreen(this))
               )
               .desc("Plays a chosen sound when you press a chosen key")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Scoreboard",
                  () -> VoidCyanClient.isScoreboardEnabled = !VoidCyanClient.isScoreboardEnabled,
                  VoidCyanClient.isScoreboardEnabled,
                  () -> this.client.setScreen(new ScoreboardSettingsScreen(this))
               )
               .desc("Reposition the scoreboard and set its default text color")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Shulker Preview",
                  () -> VoidCyanClient.isShulkerPreviewEnabled = !VoidCyanClient.isShulkerPreviewEnabled,
                  VoidCyanClient.isShulkerPreviewEnabled,
                  () -> this.client.setScreen(new ShulkerPreviewSettingsScreen(this))
               )
               .desc("Hold to preview, lock to inspect a shulker box's contents")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Did I Get Robbed",
                  () -> VoidCyanClient.isRobbedCheckEnabled = !VoidCyanClient.isRobbedCheckEnabled,
                  VoidCyanClient.isRobbedCheckEnabled,
                  () -> this.client.setScreen(new RobbedCheckSettingsScreen(this))
               )
               .desc("Shows what went missing from a chest since you last closed it")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom Hotbar",
                  () -> VoidCyanClient.isCustomHotbarEnabled = !VoidCyanClient.isCustomHotbarEnabled,
                  VoidCyanClient.isCustomHotbarEnabled,
                  () -> this.client.setScreen(new CustomHotbarSettingsScreen(this))
               )
               .desc("Stats panel for health, food, armor and XP above a restyled hotbar")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hotbar Keys",
                  () -> VoidCyanClient.isHotbarKeysEnabled = !VoidCyanClient.isHotbarKeysEnabled,
                  VoidCyanClient.isHotbarKeysEnabled,
                  () -> this.client.setScreen(new HotbarKeysSettingsScreen(this))
               )
               .desc("Shows the key for each hotbar slot")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Heal Counter",
                  () -> VoidCyanClient.isHealCounterEnabled = !VoidCyanClient.isHealCounterEnabled,
                  VoidCyanClient.isHealCounterEnabled,
                  () -> this.client.setScreen(new HealCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.healCounterX = 10;
                     VoidCyanClient.healCounterY = 200;
                     VoidCyanClient.healCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows how many healing potions and soups you have left")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Supplies HUD",
                  () -> com.voidcyan.client.module.SuppliesHud.enabled = !com.voidcyan.client.module.SuppliesHud.enabled,
                  com.voidcyan.client.module.SuppliesHud.enabled,
                  () -> this.client.setScreen(new SuppliesHudSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.SuppliesHud.x = 10;
                     com.voidcyan.client.module.SuppliesHud.y = 260;
                     com.voidcyan.client.module.SuppliesHud.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Pearls, golden apples, XP bottles, crystals and totems left, in one row")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Elytra HUD",
                  () -> com.voidcyan.client.module.ElytraHud.enabled = !com.voidcyan.client.module.ElytraHud.enabled,
                  com.voidcyan.client.module.ElytraHud.enabled,
                  () -> this.client.setScreen(new ElytraHudSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.ElytraHud.x = 10;
                     com.voidcyan.client.module.ElytraHud.y = 300;
                     com.voidcyan.client.module.ElytraHud.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Speed, height, elytra durability and rockets left while you fly")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Shield Timer",
                  () -> com.voidcyan.client.module.ShieldTimer.enabled = !com.voidcyan.client.module.ShieldTimer.enabled,
                  com.voidcyan.client.module.ShieldTimer.enabled,
                  () -> this.client.setScreen(new ShieldTimerSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.ShieldTimer.x = 10;
                     com.voidcyan.client.module.ShieldTimer.y = 220;
                     com.voidcyan.client.module.ShieldTimer.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("After you axe someone's shield, shows how long it stays disabled")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Kill Feed",
                  () -> com.voidcyan.client.module.KillFeed.enabled = !com.voidcyan.client.module.KillFeed.enabled,
                  com.voidcyan.client.module.KillFeed.enabled,
                  () -> this.client.setScreen(new KillFeedSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.KillFeed.x = 10;
                     com.voidcyan.client.module.KillFeed.y = 120;
                     com.voidcyan.client.module.KillFeed.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("A corner list of who killed whom and with what, from the death messages")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Kill Streak",
                  () -> com.voidcyan.client.module.KillStreak.enabled = !com.voidcyan.client.module.KillStreak.enabled,
                  com.voidcyan.client.module.KillStreak.enabled,
                  () -> this.client.setScreen(new KillStreakSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.KillStreak.x = 10;
                     com.voidcyan.client.module.KillStreak.y = 170;
                     com.voidcyan.client.module.KillStreak.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Kills since your last death, with a pop on each new kill")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Light Level Overlay",
                  () -> com.voidcyan.client.module.LightLevelOverlay.enabled = !com.voidcyan.client.module.LightLevelOverlay.enabled,
                  com.voidcyan.client.module.LightLevelOverlay.enabled,
                  () -> this.client.setScreen(new LightLevelOverlaySettingsScreen(this))
               )
               .desc("Marks the blocks around you where mobs can spawn")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Session Recap",
                  () -> com.voidcyan.client.module.SessionRecap.enabled = !com.voidcyan.client.module.SessionRecap.enabled,
                  com.voidcyan.client.module.SessionRecap.enabled,
                  () -> this.client.setScreen(new SessionRecapSettingsScreen(this))
               )
               .desc("A summary card of your session when you leave a server")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Chat",
                  () -> VoidCyanClient.isChatModuleEnabled = !VoidCyanClient.isChatModuleEnabled,
                  VoidCyanClient.isChatModuleEnabled,
                  () -> this.client.setScreen(new ChatSettingsScreen(this))
               )
               .desc("Timestamps, mentions, click to copy, history, range filter, bubbles, repeat stacking")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Action Bar",
                  () -> VoidCyanClient.isActionBarEnabled = !VoidCyanClient.isActionBarEnabled,
                  VoidCyanClient.isActionBarEnabled,
                  () -> this.client.setScreen(new ActionBarSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.actionBarX = 130;
                     VoidCyanClient.actionBarY = 310;
                     VoidCyanClient.actionBarScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Move and resize the action bar")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Server Info",
                  () -> VoidCyanClient.isServerInfoEnabled = !VoidCyanClient.isServerInfoEnabled,
                  VoidCyanClient.isServerInfoEnabled,
                  () -> this.client.setScreen(new ServerInfoSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.serverInfoX = 10;
                     VoidCyanClient.serverInfoY = 300;
                     VoidCyanClient.serverInfoScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays server address and version")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Keybinds Display",
                  () -> VoidCyanClient.isKeybindsDisplayEnabled = !VoidCyanClient.isKeybindsDisplayEnabled,
                  VoidCyanClient.isKeybindsDisplayEnabled,
                  () -> this.client.setScreen(new KeybindsSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.keybindsHudX = 10;
                     VoidCyanClient.keybindsHudY = 10;
                     VoidCyanClient.keybindsHudScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Lists your active module keybinds")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "FreeLook",
                  () -> VoidCyanClient.isFreelookEnabled = !VoidCyanClient.isFreelookEnabled,
                  VoidCyanClient.isFreelookEnabled,
                  () -> this.client.setScreen(new FreelookSettingsScreen(this))
               )
               .desc("Rotate the camera without moving")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Zoom",
                  () -> VoidCyanClient.isZoomEnabled = !VoidCyanClient.isZoomEnabled,
                  VoidCyanClient.isZoomEnabled,
                  () -> this.client.setScreen(new ZoomSettingsScreen(this))
               )
               .desc("Hold a key to zoom the view in")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Fullbright",
                  () -> VoidCyanClient.isFullbrightEnabled = !VoidCyanClient.isFullbrightEnabled,
                  VoidCyanClient.isFullbrightEnabled,
                  () -> this.client.setScreen(new FullbrightSettingsScreen(this))
               )
               .desc("Removes all darkness from the world")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Big Items",
                  () -> VoidCyanClient.isBigItemsEnabled = !VoidCyanClient.isBigItemsEnabled,
                  VoidCyanClient.isBigItemsEnabled,
                  () -> this.client.setScreen(new BigItemsSettingsScreen(this))
               )
               .desc("Makes selected items on the ground bigger")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Item Physics",
                  () -> VoidCyanClient.isItemPhysicsEnabled = !VoidCyanClient.isItemPhysicsEnabled,
                  VoidCyanClient.isItemPhysicsEnabled,
                  () -> this.client.setScreen(new ItemPhysicsSettingsScreen(this))
               )
               .desc("Dropped items tumble and rotate")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Low Health Alarm",
                  () -> VoidCyanClient.isLowHealthAlarmEnabled = !VoidCyanClient.isLowHealthAlarmEnabled,
                  VoidCyanClient.isLowHealthAlarmEnabled,
                  () -> this.client.setScreen(new LowHealthAlarmSettingsScreen(this))
               )
               .desc("Plays a sound when health is critical")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Pot Warning",
                  () -> VoidCyanClient.isPotWarningEnabled = !VoidCyanClient.isPotWarningEnabled,
                  VoidCyanClient.isPotWarningEnabled,
                  () -> this.client.setScreen(new PotWarningSettingsScreen(this))
               )
               .desc("Warns when pots or effects are low")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Drop Prevention",
                  () -> VoidCyanClient.isDropPreventionEnabled = !VoidCyanClient.isDropPreventionEnabled,
                  VoidCyanClient.isDropPreventionEnabled,
                  () -> this.client.setScreen(new DropPreventionSettingsScreen(this))
               )
               .desc("Blocks accidental item drops")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hit Color",
                  () -> VoidCyanClient.isHitColorEnabled = !VoidCyanClient.isHitColorEnabled,
                  VoidCyanClient.isHitColorEnabled,
                  () -> this.client.setScreen(new HitColorSettingsScreen(this))
               )
               .desc("Flashes a color on hit entities")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hurt Time",
                  () -> VoidCyanClient.isHurtTimeEnabled = !VoidCyanClient.isHurtTimeEnabled,
                  VoidCyanClient.isHurtTimeEnabled,
                  () -> this.client.setScreen(new HurtTimeSettingsScreen(this))
               )
               .desc("Tints entities a color during their hurt time")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hand Shader",
                  () -> VoidCyanClient.isHandShaderEnabled = !VoidCyanClient.isHandShaderEnabled,
                  VoidCyanClient.isHandShaderEnabled,
                  () -> this.client.setScreen(new HandShaderSettingsScreen(this))
               )
               .desc("Tinted, see-through first-person hand and items")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Player Shader",
                  () -> VoidCyanClient.isPlayerShaderEnabled = !VoidCyanClient.isPlayerShaderEnabled,
                  VoidCyanClient.isPlayerShaderEnabled,
                  () -> this.client.setScreen(new PlayerShaderSettingsScreen(this))
               )
               .desc("Colored glow outline around players")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Totem Pop Color",
                  () -> VoidCyanClient.isTotemPopColorEnabled = !VoidCyanClient.isTotemPopColorEnabled,
                  VoidCyanClient.isTotemPopColorEnabled,
                  () -> this.client.setScreen(new TotemPopColorSettingsScreen(this))
               )
               .desc("Highlights players who pop a totem")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Damage Color",
                  () -> VoidCyanClient.isDamageColorEnabled = !VoidCyanClient.isDamageColorEnabled,
                  VoidCyanClient.isDamageColorEnabled,
                  () -> this.client.setScreen(new DamageColorSettingsScreen(this))
               )
               .desc("Tints entities when they take damage")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom Hitbox",
                  () -> VoidCyanClient.isCustomHitboxEnabled = !VoidCyanClient.isCustomHitboxEnabled,
                  VoidCyanClient.isCustomHitboxEnabled,
                  () -> this.client.setScreen(new CustomHitboxSettingsScreen(this))
               )
               .desc("Draws colored outlines around players")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hit Marker",
                  () -> VoidCyanClient.isDamageHeartsEnabled = !VoidCyanClient.isDamageHeartsEnabled,
                  VoidCyanClient.isDamageHeartsEnabled,
                  () -> this.client.setScreen(new DamageHeartsSettingsScreen(this))
               )
               .desc("Floating hearts and damage numbers when you hit something")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Health Indicators",
                  () -> VoidCyanClient.isHealthIndicatorsEnabled = !VoidCyanClient.isHealthIndicatorsEnabled,
                  VoidCyanClient.isHealthIndicatorsEnabled,
                  () -> this.client.setScreen(new HealthIndicatorsSettingsScreen(this))
               )
               .desc("Renders health bars above entities")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom Crosshair",
                  () -> VoidCyanClient.isCustomCrosshairEnabled = !VoidCyanClient.isCustomCrosshairEnabled,
                  VoidCyanClient.isCustomCrosshairEnabled,
                  () -> this.client.setScreen(new CustomCrosshairSettingsScreen(this))
               )
               .desc("Replaces the default crosshair style")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Waypoints",
                  () -> VoidCyanClient.isWaypointsEnabled = !VoidCyanClient.isWaypointsEnabled,
                  VoidCyanClient.isWaypointsEnabled,
                  () -> this.client.setScreen(new WaypointsScreen(this))
               )
               .desc("Place and display world waypoints")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Attack Aura",
                  () -> VoidCyanClient.attackIndicatorEnabled = !VoidCyanClient.attackIndicatorEnabled,
                  VoidCyanClient.attackIndicatorEnabled,
                  () -> this.client.setScreen(new TargetIndicatorSettingsScreen(this))
               )
               .desc("Visual effect on your attack target")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom F3",
                  () -> VoidCyanClient.isCustomF3Enabled = !VoidCyanClient.isCustomF3Enabled,
                  VoidCyanClient.isCustomF3Enabled,
                  () -> this.client.setScreen(new CustomF3SettingsScreen(this))
               )
               .desc("Customises which F3 lines are shown")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Totem Trace",
                  () -> VoidCyanClient.isTotemTraceEnabled = !VoidCyanClient.isTotemTraceEnabled,
                  VoidCyanClient.isTotemTraceEnabled,
                  () -> this.client.setScreen(new TotemTraceSettingsScreen(this))
               )
               .desc("Draws a line to nearby totems")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Name Tag Items",
                  () -> VoidCyanClient.isNameTagItemsEnabled = !VoidCyanClient.isNameTagItemsEnabled,
                  VoidCyanClient.isNameTagItemsEnabled,
                  () -> this.client.setScreen(new NameTagItemsSettingsScreen(this))
               )
               .desc("Shows items, offhand, armor, and totem pops above player nametags")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Nick Hider",
                  () -> VoidCyanClient.isNickHiderEnabled = !VoidCyanClient.isNickHiderEnabled,
                  VoidCyanClient.isNickHiderEnabled,
                  () -> this.client.setScreen(new NickHiderSettingsScreen(this))
               )
               .desc("Hides your username from the tab list")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Peer Nick",
                  () -> VoidCyanClient.isPeerNickEnabled = !VoidCyanClient.isPeerNickEnabled,
                  VoidCyanClient.isPeerNickEnabled,
                  () -> this.client.setScreen(new PeerNickSettingsScreen(this))
               )
               .desc("Assigns nicknames to other players")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Notifications",
                  () -> VoidCyanClient.isNotificationsEnabled = !VoidCyanClient.isNotificationsEnabled,
                  VoidCyanClient.isNotificationsEnabled,
                  () -> this.client.setScreen(new NotificationsSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.notificationsX = 10;
                     VoidCyanClient.notificationsY = 100;
                     VoidCyanClient.notificationsScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Toast pop-ups for module events")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Item Notifications",
                  () -> VoidCyanClient.isItemNotifEnabled = !VoidCyanClient.isItemNotifEnabled,
                  VoidCyanClient.isItemNotifEnabled,
                  () -> this.client.setScreen(new ItemNotificationsSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.itemNotifX = 10;
                     VoidCyanClient.itemNotifY = 160;
                     VoidCyanClient.itemNotifScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows a card for items you pick up")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Action Delay",
                  () -> VoidCyanClient.isActionDelayEnabled = !VoidCyanClient.isActionDelayEnabled,
                  VoidCyanClient.isActionDelayEnabled,
                  () -> this.client.setScreen(new ActionDelaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.actionDelayX = 10;
                     VoidCyanClient.actionDelayY = 260;
                     VoidCyanClient.actionDelayScale = 0.8F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your item switch delay and ping per action")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Ground Distance",
                  () -> VoidCyanClient.isGroundDistEnabled = !VoidCyanClient.isGroundDistEnabled,
                  VoidCyanClient.isGroundDistEnabled,
                  () -> this.client.setScreen(new GroundDistanceSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.groundDistX = 10;
                     VoidCyanClient.groundDistY = 230;
                     VoidCyanClient.groundDistScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows how many blocks you are above the ground")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Saturation",
                  () -> VoidCyanClient.isAppleSkinEnabled = !VoidCyanClient.isAppleSkinEnabled,
                  VoidCyanClient.isAppleSkinEnabled,
                  () -> this.client.setScreen(new OverlaysSettingsScreen(this))
               )
               .desc("Shows food saturation on the HUD")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Player Trail",
                  () -> VoidCyanClient.isPlayerTrailEnabled = !VoidCyanClient.isPlayerTrailEnabled,
                  VoidCyanClient.isPlayerTrailEnabled,
                  () -> this.client.setScreen(new PlayerTrailSettingsScreen(this))
               )
               .desc("Leaves a fading trail behind you")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Stopwatch",
                  () -> VoidCyanClient.isStopwatchEnabled = !VoidCyanClient.isStopwatchEnabled,
                  VoidCyanClient.isStopwatchEnabled,
                  () -> this.client.setScreen(new StopwatchSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.stopwatchX = 10;
                     VoidCyanClient.stopwatchY = 50;
                     VoidCyanClient.stopwatchScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("In-game stopwatch with HUD display")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "TPS Display",
                  () -> VoidCyanClient.isTpsDisplayEnabled = !VoidCyanClient.isTpsDisplayEnabled,
                  VoidCyanClient.isTpsDisplayEnabled,
                  () -> this.client.setScreen(new TpsDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.tpsDisplayX = 10;
                     VoidCyanClient.tpsDisplayY = 400;
                     VoidCyanClient.tpsDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows server ticks per second")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Dynamic Island",
                  () -> com.voidcyan.client.module.IslandHud.enabled = !com.voidcyan.client.module.IslandHud.enabled,
                  com.voidcyan.client.module.IslandHud.enabled,
                  () -> this.client.setScreen(new IslandSettingsScreen(this))
               )
               .desc("Pill at the top: time, ping, FPS, modules, CPS, RAM, server; pops up on toggles")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Watermark",
                  () -> VoidCyanClient.isWatermarkEnabled = !VoidCyanClient.isWatermarkEnabled,
                  VoidCyanClient.isWatermarkEnabled,
                  () -> this.client.setScreen(new WatermarkSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.watermarkX = 10;
                     VoidCyanClient.watermarkY = 10;
                     VoidCyanClient.watermarkScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays the VoidCyan logo on screen")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "ArrayList",
                  () -> VoidCyanClient.isArrayListEnabled = !VoidCyanClient.isArrayListEnabled,
                  VoidCyanClient.isArrayListEnabled,
                  () -> this.client.setScreen(new ArrayListSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.arrayListX = 50;
                     VoidCyanClient.arrayListY = 10;
                     VoidCyanClient.arrayListScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Lists all currently enabled modules")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "FPS Graph",
                  () -> VoidCyanClient.isFpsGraphEnabled = !VoidCyanClient.isFpsGraphEnabled,
                  VoidCyanClient.isFpsGraphEnabled,
                  () -> this.client.setScreen(new FpsGraphSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.fpsGraphX = 10;
                     VoidCyanClient.fpsGraphY = 50;
                     VoidCyanClient.fpsGraphScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Real-time graph of frame rate history")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Speed Display",
                  () -> VoidCyanClient.isSpeedDisplayEnabled = !VoidCyanClient.isSpeedDisplayEnabled,
                  VoidCyanClient.isSpeedDisplayEnabled,
                  () -> this.client.setScreen(new SpeedDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.speedDisplayX = 10;
                     VoidCyanClient.speedDisplayY = 320;
                     VoidCyanClient.speedDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your current movement speed")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Biome Display",
                  () -> VoidCyanClient.isBiomeDisplayEnabled = !VoidCyanClient.isBiomeDisplayEnabled,
                  VoidCyanClient.isBiomeDisplayEnabled,
                  () -> this.client.setScreen(new BiomeDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.biomeDisplayX = 10;
                     VoidCyanClient.biomeDisplayY = 340;
                     VoidCyanClient.biomeDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows the biome you are standing in")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "World Environment",
                  () -> VoidCyanClient.isWorldEnvEnabled = !VoidCyanClient.isWorldEnvEnabled,
                  VoidCyanClient.isWorldEnvEnabled,
                  () -> this.client.setScreen(new WorldEnvironmentSettingsScreen(this))
               )
               .desc("Money, sakura petals, rain, leaves or snow falling around you")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Drugs",
                  () -> com.voidcyan.client.module.Drugs.enabled = !com.voidcyan.client.module.Drugs.enabled,
                  com.voidcyan.client.module.Drugs.enabled,
                  () -> this.client.setScreen(new DrugsSettingsScreen(this))
               )
               .desc("Sunflower fields, a wobbling screen and rainbow colors everywhere")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom Sky",
                  () -> com.voidcyan.client.module.CustomSky.enabled = !com.voidcyan.client.module.CustomSky.enabled,
                  com.voidcyan.client.module.CustomSky.enabled,
                  () -> this.client.setScreen(new CustomSkySettingsScreen(this))
               )
               .desc("Replaces the sky: sunset, galaxy, aurora, cotton candy, deep space and more")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Meteor Shower",
                  () -> com.voidcyan.client.module.CustomSky.meteors = !com.voidcyan.client.module.CustomSky.meteors,
                  com.voidcyan.client.module.CustomSky.meteors,
                  () -> this.client.setScreen(new MeteorShowerSettingsScreen(this))
               )
               .desc("Shooting stars streak across any sky, custom or not")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Donut Regions",
                  () -> VoidCyanClient.isDonutRegionsEnabled = !VoidCyanClient.isDonutRegionsEnabled,
                  VoidCyanClient.isDonutRegionsEnabled,
                  () -> this.client.setScreen(new DonutRegionsSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.donutRegionsX = 10;
                     VoidCyanClient.donutRegionsY = 10;
                     VoidCyanClient.donutRegionsScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows which DonutSMP region you are in on a 9x9 map")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Minimap",
                  () -> com.voidcyan.client.module.Minimap.enabled = !com.voidcyan.client.module.Minimap.enabled,
                  com.voidcyan.client.module.Minimap.enabled,
                  () -> this.client.setScreen(new MinimapSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.Minimap.x = -1;
                     com.voidcyan.client.module.Minimap.y = 6;
                     com.voidcyan.client.module.Minimap.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Live map of the land around you with players, mobs, waypoints and a cave view")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Now Playing",
                  () -> com.voidcyan.client.module.NowPlaying.enabled = !com.voidcyan.client.module.NowPlaying.enabled,
                  com.voidcyan.client.module.NowPlaying.enabled,
                  () -> this.client.setScreen(new NowPlayingSettingsScreen(this)),
                  () -> {
                     com.voidcyan.client.module.NowPlaying.x = 6;
                     com.voidcyan.client.module.NowPlaying.y = 80;
                     com.voidcyan.client.module.NowPlaying.scale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Spotify or any music: song, cover and progress on your HUD, synced lyrics in the sky")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Entity Counter",
                  () -> VoidCyanClient.isEntityCounterEnabled = !VoidCyanClient.isEntityCounterEnabled,
                  VoidCyanClient.isEntityCounterEnabled,
                  () -> this.client.setScreen(new EntityCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.entityCounterX = 10;
                     VoidCyanClient.entityCounterY = 360;
                     VoidCyanClient.entityCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Counts loaded entities around you")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "IRL Clock",
                  () -> VoidCyanClient.isIrlClockEnabled = !VoidCyanClient.isIrlClockEnabled,
                  VoidCyanClient.isIrlClockEnabled,
                  () -> this.client.setScreen(new IrlClockSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.irlClockX = 10;
                     VoidCyanClient.irlClockY = 360;
                     VoidCyanClient.irlClockScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows your real-world time in-game")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Bossbar",
                  () -> FeatureModules.toggle("Bossbar"),
                  FeatureModules.on[0],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Bossbar"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Bossbar"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Day Counter",
                  () -> FeatureModules.toggle("Day Counter"),
                  FeatureModules.on[1],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Day Counter")),
                  () -> {
                     FeatureModules.dayX = 10;
                     FeatureModules.dayY = 60;
                     FeatureModules.dayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Day Counter"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Direction HUD",
                  () -> FeatureModules.toggle("Direction HUD"),
                  FeatureModules.on[2],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Direction HUD")),
                  () -> {
                     FeatureModules.dirX = 10;
                     FeatureModules.dirY = 84;
                     FeatureModules.dirScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Direction HUD"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Height Limit",
                  () -> FeatureModules.toggle("Height Limit"),
                  FeatureModules.on[3],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Height Limit")),
                  () -> {
                     FeatureModules.hlX = 10;
                     FeatureModules.hlY = 108;
                     FeatureModules.hlScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Height Limit"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Chunk Borders",
                  () -> FeatureModules.toggle("Chunk Borders"),
                  FeatureModules.on[4],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Chunk Borders"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Chunk Borders"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Block Overlay",
                  () -> FeatureModules.toggle("Block Overlay"),
                  FeatureModules.on[5],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Block Overlay"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Block Overlay"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Block Hit",
                  () -> FeatureModules.toggle("Block Hit"),
                  FeatureModules.on[6],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Block Hit"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Block Hit"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Crit Multiplier",
                  () -> FeatureModules.toggle("Crit Multiplier"),
                  FeatureModules.on[7],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Crit Multiplier"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Crit Multiplier"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Hit Sounds",
                  () -> FeatureModules.toggle("Hit Sounds"),
                  FeatureModules.on[8],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Hit Sounds"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Hit Sounds"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Trajectories",
                  () -> FeatureModules.toggle("Trajectories"),
                  FeatureModules.on[9],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Trajectories"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Trajectories"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Fog Changer",
                  () -> FeatureModules.toggle("Fog Changer"),
                  FeatureModules.on[10],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Fog Changer"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Fog Changer"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Tooltip+",
                  () -> FeatureModules.toggle("Tooltip+"),
                  FeatureModules.on[13],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Tooltip+"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Tooltip+"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Auto Sprint",
                  () -> FeatureModules.toggle("Auto Sprint"),
                  FeatureModules.on[14],
                  null
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Auto Sprint"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Auto Reconnect",
                  () -> FeatureModules.toggle("Auto Reconnect"),
                  FeatureModules.on[15],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Auto Reconnect"))
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Auto Reconnect"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Pixel Look",
                  () -> FeatureModules.toggle("Pixel Look"),
                  FeatureModules.on[FeatureModules.PIXEL],
                  () -> this.client.setScreen(new FeatureSettingsScreen(this, "Pixel Look")),
                  () -> {
                     FeatureModules.plX = 10;
                     FeatureModules.plY = 132;
                     FeatureModules.plScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc(com.voidcyan.client.ModuleDescriptions.of("Pixel Look"))
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Totem Counter",
                  () -> VoidCyanClient.isTotemCounterEnabled = !VoidCyanClient.isTotemCounterEnabled,
                  VoidCyanClient.isTotemCounterEnabled,
                  () -> this.client.setScreen(new TotemCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.totemCounterX = 10;
                     VoidCyanClient.totemCounterY = 380;
                     VoidCyanClient.totemCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Totems left in your inventory, plus Pop Tags: each player's pop count over their head")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Arrow Counter",
                  () -> VoidCyanClient.isArrowCounterEnabled = !VoidCyanClient.isArrowCounterEnabled,
                  VoidCyanClient.isArrowCounterEnabled,
                  () -> this.client.setScreen(new ArrowCounterSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.arrowCounterX = 10;
                     VoidCyanClient.arrowCounterY = 400;
                     VoidCyanClient.arrowCounterScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Counts arrows in your inventory")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Reach Display",
                  () -> VoidCyanClient.isReachDisplayEnabled = !VoidCyanClient.isReachDisplayEnabled,
                  VoidCyanClient.isReachDisplayEnabled,
                  () -> this.client.setScreen(new ReachDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.reachDisplayX = 10;
                     VoidCyanClient.reachDisplayY = 420;
                     VoidCyanClient.reachDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows the distance of your last hit")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Pack Display",
                  () -> VoidCyanClient.isPackDisplayEnabled = !VoidCyanClient.isPackDisplayEnabled,
                  VoidCyanClient.isPackDisplayEnabled,
                  () -> this.client.setScreen(new PackDisplaySettingsScreen(this)),
                  () -> {
                     VoidCyanClient.packDisplayX = 10;
                     VoidCyanClient.packDisplayY = 310;
                     VoidCyanClient.packDisplayScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Shows active resource pack names")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Block Info HUD",
                  () -> VoidCyanClient.isBlockIndicatorEnabled = !VoidCyanClient.isBlockIndicatorEnabled,
                  VoidCyanClient.isBlockIndicatorEnabled,
                  () -> this.client.setScreen(new BlockIndicatorSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.blockIndicatorX = 10;
                     VoidCyanClient.blockIndicatorY = 340;
                     VoidCyanClient.blockIndicatorScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Info about the block you are looking at")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Death Info",
                  () -> VoidCyanClient.isDeathInfoEnabled = !VoidCyanClient.isDeathInfoEnabled,
                  VoidCyanClient.isDeathInfoEnabled,
                  () -> this.client.setScreen(new DeathInfoSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.deathInfoX = 10;
                     VoidCyanClient.deathInfoY = 370;
                     VoidCyanClient.deathInfoScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Records cause and location of death")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Toggle Sprint",
                  () -> VoidCyanClient.isToggleSprintEnabled = !VoidCyanClient.isToggleSprintEnabled,
                  VoidCyanClient.isToggleSprintEnabled,
                  () -> this.client.setScreen(new ToggleSprintSettingsScreen(this))
               )
               .desc("Hold sprint key to sprint indefinitely")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Toggle Sneak",
                  () -> VoidCyanClient.isToggleSneakEnabled = !VoidCyanClient.isToggleSneakEnabled,
                  VoidCyanClient.isToggleSneakEnabled,
                  () -> this.client.setScreen(new ToggleSneakSettingsScreen(this))
               )
               .desc("Press sneak once to stay crouched")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Time Changer",
                  () -> VoidCyanClient.isTimeChangerEnabled = !VoidCyanClient.isTimeChangerEnabled,
                  VoidCyanClient.isTimeChangerEnabled,
                  () -> this.client.setScreen(new TimeChangerSettingsScreen(this))
               )
               .desc("Changes the visual sky time client-side")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "TNT Timer",
                  () -> VoidCyanClient.isTntTimerEnabled = !VoidCyanClient.isTntTimerEnabled,
                  VoidCyanClient.isTntTimerEnabled,
                  () -> this.client.setScreen(new TntTimerSettingsScreen(this))
               )
               .desc("Counts down time until TNT explodes")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Custom Text",
                  () -> VoidCyanClient.isTextHudEnabled = !VoidCyanClient.isTextHudEnabled,
                  VoidCyanClient.isTextHudEnabled,
                  () -> this.client.setScreen(new TextHudSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.textHudX = 10;
                     VoidCyanClient.textHudY = 10;
                     VoidCyanClient.textHudScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Displays a custom text string on the HUD")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Big Head",
                  () -> VoidCyanClient.isBigHeadEnabled = !VoidCyanClient.isBigHeadEnabled,
                  VoidCyanClient.isBigHeadEnabled,
                  () -> this.client.setScreen(new BigHeadSettingsScreen(this))
               )
               .desc("Enlarges player head models")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Item Animations",
                  () -> VoidCyanClient.isItemAnimationsEnabled = !VoidCyanClient.isItemAnimationsEnabled,
                  VoidCyanClient.isItemAnimationsEnabled,
                  () -> this.client.setScreen(new ItemAnimationsSettingsScreen(this))
               )
               .desc("Old-style item swing animations")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "View Model",
                  () -> VoidCyanClient.isViewModelEnabled = !VoidCyanClient.isViewModelEnabled,
                  VoidCyanClient.isViewModelEnabled,
                  () -> this.client.setScreen(new ViewModelSettingsScreen(this))
               )
               .desc("Adjusts hand and item view model")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "China Hat",
                  () -> VoidCyanClient.isChinaHatEnabled = !VoidCyanClient.isChinaHatEnabled,
                  VoidCyanClient.isChinaHatEnabled,
                  () -> this.client.setScreen(new ChinaHatSettingsScreen(this))
               )
               .desc("Renders a conical hat on players")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "3D UI",
                  () -> VoidCyanClient.is3dUiEnabled = !VoidCyanClient.is3dUiEnabled,
                  VoidCyanClient.is3dUiEnabled,
                  () -> this.client.setScreen(new ThreeDUiSettingsScreen(this))
               )
               .desc("Chests, your inventory and every container open as a panel turned in 3D")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Player Effect",
                  () -> VoidCyanClient.isPlayerEffectEnabled = !VoidCyanClient.isPlayerEffectEnabled,
                  VoidCyanClient.isPlayerEffectEnabled,
                  () -> this.client.setScreen(new PlayerEffectSettingsScreen(this))
               )
               .desc("Ground circle, jump rings, hit particles and hit effects")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "HUD Animations",
                  () -> com.voidcyan.client.module.HudAnim.enabled = !com.voidcyan.client.module.HudAnim.enabled,
                  com.voidcyan.client.module.HudAnim.enabled,
                  () -> this.client.setScreen(new HudAnimSettingsScreen(this))
               )
               .desc("Animates scoreboard numbers, chat, tab list, titles, action bar, boss bars and item names")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Force Aura",
                  () -> com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = !com.voidcyan.client.cosmetic.Cosmetics.forceEnabled,
                  com.voidcyan.client.cosmetic.Cosmetics.forceEnabled,
                  () -> this.client.setScreen(new ForceAuraSettingsScreen(this))
               )
               .desc("A 3D aura around you: bubble, shields, flames, galaxy, spirit orbs, elements")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Emotes",
                  () -> com.voidcyan.client.cosmetic.Emotes.enabled = !com.voidcyan.client.cosmetic.Emotes.enabled,
                  com.voidcyan.client.cosmetic.Emotes.enabled,
                  () -> this.uiTestCosmetics(27)
               )
               .desc("An emote wheel on a key: AK Spray, Money Spread, Maybach Bounce and more. Set it up in Cosmetics > Animations > Emotes")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Inv Highlight",
                  () -> VoidCyanClient.isInvHighlightEnabled = !VoidCyanClient.isInvHighlightEnabled,
                  VoidCyanClient.isInvHighlightEnabled,
                  () -> this.client.setScreen(new InvHighlightSettingsScreen(this))
               )
               .desc("Highlights important items in inventory")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Mouse Strokes",
                  () -> VoidCyanClient.isMouseStrokesEnabled = !VoidCyanClient.isMouseStrokesEnabled,
                  VoidCyanClient.isMouseStrokesEnabled,
                  () -> this.client.setScreen(new MouseStrokesSettingsScreen(this)),
                  () -> {
                     VoidCyanClient.mouseStrokesX = 100;
                     VoidCyanClient.mouseStrokesY = 100;
                     VoidCyanClient.mouseStrokesScale = 1.0F;
                     VoidCyanClient.markConfigDirty();
                  }
               )
               .desc("Visualises left and right mouse clicks")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Totem Pop Notifier",
                  () -> VoidCyanClient.isTotemPopNotifierEnabled = !VoidCyanClient.isTotemPopNotifierEnabled,
                  VoidCyanClient.isTotemPopNotifierEnabled
               )
               .desc("Plays a sound when a totem is used")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Logout Spots",
                  () -> VoidCyanClient.isLogoutSpotsEnabled = !VoidCyanClient.isLogoutSpotsEnabled,
                  VoidCyanClient.isLogoutSpotsEnabled,
                  () -> this.client.setScreen(new LogoutSpotsSettingsScreen(this))
               )
               .desc("Marks where players disconnected")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Kill Effects",
                  () -> com.voidcyan.client.module.KillEffects.enabled = !com.voidcyan.client.module.KillEffects.enabled,
                  com.voidcyan.client.module.KillEffects.enabled,
                  () -> this.client.setScreen(new KillEffectsSettingsScreen(this))
               )
               .desc("Portal, disintegrate, swords, ice shatter or black hole on players you kill")
         );
      this.modules
         .add(
            new ClickGuiScreen.ModuleInfo(
                  "Transparent Shield",
                  () -> VoidCyanClient.isTransparentShieldEnabled = !VoidCyanClient.isTransparentShieldEnabled,
                  VoidCyanClient.isTransparentShieldEnabled,
                  () -> this.client.setScreen(new TransparentShieldSettingsScreen(this))
               )
               .desc("Makes the held shield transparent")
         );
      // The 28-module batch (com.voidcyan.client.more)
      for (int i = 0; i < com.voidcyan.client.more.MoreModules.NAMES.length; i++) {
         final int k = i;
         com.voidcyan.client.more.Pos pos = com.voidcyan.client.more.MoreModules.posOf(k);
         Runnable resetPos = pos == null ? null : () -> {
            pos.reset();
            VoidCyanClient.markConfigDirty();
         };
         ClickGuiScreen.ModuleInfo info = resetPos == null
            ? new ClickGuiScreen.ModuleInfo(com.voidcyan.client.more.MoreModules.NAMES[k], () -> com.voidcyan.client.more.MoreModules.toggle(k),
               com.voidcyan.client.more.MoreModules.on[k], () -> this.client.setScreen(new com.voidcyan.client.more.MoreModulesScreen(this, k)))
            : new ClickGuiScreen.ModuleInfo(com.voidcyan.client.more.MoreModules.NAMES[k], () -> com.voidcyan.client.more.MoreModules.toggle(k),
               com.voidcyan.client.more.MoreModules.on[k], () -> this.client.setScreen(new com.voidcyan.client.more.MoreModulesScreen(this, k)), resetPos);
         this.modules.add(info.desc(com.voidcyan.client.more.MoreModules.DESC[k]));
      }
   }

   private void initScreenshots() {
      File screenshotsDir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots").toFile();
      if (screenshotsDir.exists() && screenshotsDir.isDirectory()) {
         File[] files = screenshotsDir.listFiles();
         if (files != null) {
            for (File f : files) {
               if (f.getName().endsWith(".png") || f.getName().endsWith(".jpg") || f.getName().endsWith(".mp4")) {
                  this.screenshots.add(new ClickGuiScreen.Screenshot(f.getName()));
               }
            }
         }
      }
   }

   private void initBackgroundFiles() {
      this.backgroundFiles.clear();
      File dir = new File(MinecraftClient.getInstance().runDirectory, "voidcyan/background");
      if (!dir.exists()) {
         dir.mkdirs();
      }

      if (dir.exists() && dir.isDirectory()) {
         File[] files = dir.listFiles();
         if (files != null) {
            for (File f : files) {
               if (f.isDirectory() || f.getName().toLowerCase().matches(".*\\.(png|jpg|jpeg|gif|mp4|mov|m4v)$")) {
                  this.backgroundFiles.add(new ClickGuiScreen.BackgroundFile(f.getName(), f));
               }
            }
         }
      }
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      // Opened from the title screen: the menu's scene (or the panorama) behind the window instead of black
      com.voidcyan.client.menu.MainMenu.drawBehindGui(context, () -> {
         // the panorama fills this.width x this.height, which here is the GUI's own logical size, not the window's
         int lw = this.width, lh = this.height;
         this.width = this.client.getWindow().getScaledWidth();
         this.height = this.client.getWindow().getScaledHeight();
         this.renderPanoramaBackground(context, deltaTicks);
         this.width = lw;
         this.height = lh;
      });

      if (VoidCyanClient.clickGuiBgEnabled && VoidCyanClient.guiBackgroundImagePath != null && !VoidCyanClient.guiBackgroundImagePath.isEmpty()) {
         float scaleFactor = this.client != null ? this.client.getWindow().getScaleFactor() : 1.0F;
         if (!VoidCyanClient.guiBackgroundImagePath.equals(this.loadedBackgroundPath) || Math.abs(scaleFactor - this.lastScaleFactor) > 0.01F) {
            VoidCyanClient.updateMainBackground();
            this.loadedBackgroundPath = VoidCyanClient.guiBackgroundImagePath;
            this.lastScaleFactor = scaleFactor;
         }

         if (VoidCyanClient.mainBackground != null) {
            Identifier bgId = VoidCyanClient.mainBackground.updateAndGetId();
            if (bgId != null) {
               int opacityInt = VoidCyanClient.guiBgOpacity;
               int color = opacityInt << 24 | 16777215;
               context.drawTexture(RenderPipelines.GUI_TEXTURED, bgId, 0, 0, 0.0F, 0.0F, this.width, this.height, this.width, this.height, color);
            }
         }
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      GuiScaleManager.update(this.client);
      // Recompute the logical viewport every frame so slider/video-setting scale changes
      // resize the GUI live, without waiting for a window-resize init pass.
      this.width = GuiScaleManager.logicalWidth(this.client);
      this.height = GuiScaleManager.logicalHeight(this.client);
      float scaleRatio = GuiScaleManager.renderScale();
      context.getMatrices().pushMatrix();
      context.getMatrices().scale(scaleRatio, scaleRatio);
      double mx = GuiScaleManager.toLogical((double)mouseX);
      double my = GuiScaleManager.toLogical((double)mouseY);
      this.updateAnimations(deltaTicks);
      GuiParts.beginFrame();
      if (this.custPanel != null) {
         this.custAnim = this.custOpen ? Math.min(1.0F, this.custAnim + 0.12F * this.frameScale) : Math.max(0.0F, this.custAnim - 0.12F * this.frameScale);
         if (!this.custOpen && this.custAnim <= 0.0F) this.custPanel = null;
      }
      float rawOpen = Math.min(1.0F, (float)(System.currentTimeMillis() - this.openTime) / Math.max(1.0F, (float)VoidCyanClient.guiAnimationDurationMs));
      float openProgress = this.easeOutCubic(rawOpen);
      boolean depth = threeD();
      // 3D: the window flips in (overshooting a little) instead of growing; closing plays it backwards
      float flip = depth ? easeOutBack(rawOpen) : 1.0F;
      boolean finishClose = false;
      if (this.closing) {
         float cp = Math.min(1.0F, (System.currentTimeMillis() - this.closeAt) / 190.0F);
         openProgress = Math.min(openProgress, 1.0F - this.easeOutCubic(cp));
         flip = Math.min(flip, 1.0F - cp * cp);
         finishClose = cp >= 1.0F;
      }

      // Floating particles behind the window.
      if (this.showParticles) {
         this.renderFloatingParticles(context);
      }

      int primary = GuiLook.accent();
      // 3D keeps the layout full size and animates with a transform instead (so clicks line up once it's open)
      float grow = depth ? 1.0F : Math.min(1.0F, 0.55F + openProgress * 0.45F);
      GuiStyle.WINDOW_RADIUS = Math.max(0, Math.min(40, GuiLook.windowRadius));
      GuiStyle.SIDEBAR_W = Math.max(100, Math.min(280, GuiLook.sidebarWidth));
      float wk = GuiLook.windowWidth / 62.0F, hk = GuiLook.windowHeight / 72.0F;
      int winW = (int)(Math.min(this.width - 24, Math.max((GuiStyle.square() ? 560 : 640) * wk, this.width * GuiLook.windowWidth / 100.0F)) * grow);
      int winH = (int)(Math.min(this.height - 24, Math.max((GuiStyle.square() ? 340 : 360) * hk, this.height * (GuiStyle.square() ? GuiLook.windowHeight - 6 : GuiLook.windowHeight) / 100.0F)) * grow);
      int winX = (this.width - winW) / 2;
      int winY = (this.height - winH) / 2;
      if (this.custAnim > 0.0F) {
         // Make room for the customizer panel: the window slides left, and narrows when it would still sit under the panel
         float e = easeCust(this.custAnim);
         int room = this.width - GuiCustomizerPanel.W - 24;
         int fitW = Math.min(winW, Math.max(room - 12, GuiStyle.SIDEBAR_W + 300));
         winW = Math.round(winW + (fitW - winW) * e);
         int baseX = (this.width - winW) / 2;
         int shifted = Math.max(12, Math.min(baseX, room - winW));
         winX = Math.round(baseX + (shifted - baseX) * e);
      }
      this.windowX = winX;
      this.windowY = winY;
      this.windowW = winW;
      this.windowH = winH;
      if (GuiLook.backdropDim > 0) context.fill(0, 0, this.width, this.height, (int)(openProgress * GuiLook.backdropDim * 2.55F) << 24);
      if (GuiStyle.square()) {
         if (GuiLook.squareBlur && !previewing) this.applyBlur(context);
         context.fill(0, 0, this.width, this.height, (int)(openProgress * Math.min(100, GuiLook.squareDim) * 2.55F) << 24 | 0x05070B);
      }

      if (!GuiStyle.orbitSkin) this.renderBackEffects(context, primary, openProgress);

      int mix = (int)mx;
      int miy = (int)my;
      boolean flipPushed = false;
      if (depth) {
         if (Math.abs(flip - 1.0F) > 0.001F) {
            // Fake perspective: tilted, squashed and lower at the start, popping flat into place
            float wcx = winX + winW / 2.0F, wcy = winY + winH / 2.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(wcx, wcy + (1.0F - flip) * 30.0F);
            context.getMatrices().rotate((1.0F - flip) * -0.07F);
            context.getMatrices().scale(0.9F + 0.1F * flip, 0.45F + 0.55F * flip);
            context.getMatrices().translate(-wcx, -wcy);
            flipPushed = true;
         }

         this.drawFloatingShadow(context, winX, winY, winW, winH, mix, miy, openProgress);
      }

      GuiParts.mark(GuiParts.WINDOW, winX, winY, winW, winH);
      GuiParts.cur = GuiParts.WINDOW;
      GuiStyle.drawWindow(context, winX, winY, winW, winH, GuiAtmosphere.active() ? GuiAtmosphere.accent() : primary, openProgress);
      GuiParts.cur = -1;
      if (!GuiStyle.orbitSkin && GuiLook.edgeLine > 0) this.drawEdgeLine(context, winX, winY, winW, winH, primary, openProgress);
      GuiAtmosphere.render(context, winX, winY, winW, winH, mix, miy, openProgress);
      Environment.renderBackground(context, openProgress, mix, miy, winX, winY, winW, winH);
      context.enableScissor(winX + 1, winY + 1, winX + winW - 1, winY + winH - 1);

      if (!GuiStyle.orbitSkin) this.renderAnimatedSidebar(context, mix, miy, openProgress, winX, winY, winW, winH);
      this.renderAnimatedContent(context, mix, miy, openProgress, winX, winY, winW, winH);
      context.disableScissor();
      if (GuiStyle.orbitSkin) {
         boolean hov = GuiStyle.inRect(mix, miy, winX + winW - 66, winY + 8, 58, 16);
         boolean orbitHost = this.parent instanceof OrbitGuiScreen;
         int backFill = orbitHost ? (hov ? 0xFF3A2A5A : 0xFF241838) : 0xFF000000 | GuiStyle.blend(GuiStyle.hostTint, 0xFFFFFF, hov ? 0.24F : 0.12F);
         GuiStyle.roundedBordered(context, winX + winW - 66, winY + 8, 58, 16, 4, backFill, 0xFF000000 | (primary & 0xFFFFFF));
         GuiStyle.textCentered(context, this.textRenderer, GuiStyle.hostLabel, winX + winW - 37, winY + 12, 0xFFFFFFFF);
      }

      if (flipPushed) context.getMatrices().popMatrix();

      Environment.render(context, this.width, this.height, openProgress, mix, miy, winX, winY, winW, winH);
      if (this.inlineSettings != null && this.currentTab != 0) this.closeInlineSettings();
      if (this.currentTab == 3) {
         GuiTypeDropdown.renderList(context, this.textRenderer, mix, miy, primary);
      } else {
         GuiTypeDropdown.close();
      }

      if (this.custPanel != null && !previewing) this.renderCustomizerPanel(context, mix, miy);

      // Color picker modal draws above the window content, in logical space.
      if (this.colorModal != null) {
         if (!this.colorModal.isOpen()) {
            this.colorModal = null;
         } else {
            this.colorModal.render(
               context, (int)GuiScaleManager.toLogical((double)mouseX), (int)GuiScaleManager.toLogical((double)mouseY), this.width, this.height
            );
         }
      }

      context.getMatrices().popMatrix();
      // Flip-out finished: now actually close
      if (finishClose) this.finishClose();
   }

   private static float easeCust(float t) {
      float u = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
      return 1.0F - u * u * u;
   }

   /** GUI Customizer, right-click mode: outlines on the hovered and selected parts, and the panel sliding in on the right. */
   private void renderCustomizerPanel(DrawContext context, int mx, int my) {
      float e = easeCust(this.custAnim);
      int pw = GuiCustomizerPanel.W;
      int px = this.width - Math.round((pw + 12) * e);
      boolean modal = this.colorModal != null && this.colorModal.isOpen();
      if (this.custOpen) {
         int acc = GuiLook.accent() & 0xFFFFFF;
         int hov = modal || GuiStyle.inRect(mx, my, px, 12, pw, this.height - 24) ? -1 : GuiParts.at(mx, my);
         if (hov >= 0 && hov != this.custPanel.part) GuiParts.highlight(context, this.textRenderer, hov, (int)(e * 160.0F) << 24 | 0xFFFFFF, true);
         GuiParts.highlight(context, this.textRenderer, this.custPanel.part, (int)(e * 255.0F) << 24 | acc, true);
      }
      this.custPanel.render(context, this.textRenderer, modal ? -1000 : mx, modal ? -1000 : my, px, 12, pw, this.height - 24);
   }

   /** Opens the GUI Customizer on a part: its own screen with a live preview, or the panel on the right of this GUI. */
   void openCustomizer(int part) {
      if (GuiParts.editorMode == 0) {
         this.client.setScreen(new GuiCustomizerScreen(this, part));
         return;
      }
      if (this.custPanel == null) {
         this.custPanel = new GuiCustomizerPanel(new GuiCustomizerPanel.Host() {
            @Override
            public void openPicker(ColorPickerModal picker) {
               ClickGuiScreen.this.colorModal = picker;
            }

            @Override
            public void closeCustomizer() {
               ClickGuiScreen.this.closeCustomizerPanel();
            }

            @Override
            public void openFullEditor() {
               ClickGuiScreen.this.closeCustomizerPanel();
               ClickGuiScreen.this.client.setScreen(new GuiLookScreen(ClickGuiScreen.this));
            }
         }, part);
      } else {
         this.custPanel.select(part);
      }
      this.custOpen = true;
   }

   private void closeCustomizerPanel() {
      if (!this.custOpen) return;
      this.custOpen = false;
      VoidCyanClient.saveConfig();
   }

   /** Clicks on the customizer panel, and right-clicks on parts of the GUI that open it or pick another part. */
   private boolean handleCustomizerClick(double mx, double my, int button) {
      if (previewing) return false;
      if (this.custOpen && this.custPanel != null && this.custPanel.mouseClicked(mx, my, button)) return true;
      if (button != 1) return false;
      int p = GuiParts.at(mx, my);
      if (p < 0) return false;
      if (this.custOpen && this.custPanel != null) {
         this.custPanel.select(p);
         return true;
      }
      // Right-click on a module card still opens its settings. Side Preview mode opens the customizer screen on the part
      if (p == GuiParts.CARDS) return false;
      if (this.currentTab != 0 && p != GuiParts.BRAND && p != GuiParts.SIDEBAR && p != GuiParts.CATEGORIES && p != GuiParts.PROFILE && p != GuiParts.WINDOW) return false;
      this.openCustomizer(p);
      return true;
   }

   private void updateAnimations(float delta) {
      long now = System.currentTimeMillis();
      long elapsedMs = this.lastAnimationUpdateTime == 0L ? 16L : Math.max(1L, now - this.lastAnimationUpdateTime);
      this.frameScale = Math.max(0.0F, Math.min(4.0F, elapsedMs / 16.667F));
      this.lastAnimationUpdateTime = now;
      if (VoidCyanClient.rgbChromaEnabled || "Rainbow".equalsIgnoreCase(VoidCyanClient.colorTheme)) {
         this.primaryColor = GuiLook.accent();
         this.secondaryColor = VoidCyanClient.getSecondaryColor();
      }
      float durationMs = Math.max(50.0F, (float)VoidCyanClient.guiAnimationDurationMs);
      float animationSpeed = 1.0F - (float)Math.exp(-4.6F * (float)elapsedMs / durationMs);
      this.sidebarAnimation = this.sidebarAnimation + (1.0F - this.sidebarAnimation) * animationSpeed;
      this.contentAnimation = this.contentAnimation + (1.0F - this.contentAnimation) * animationSpeed * 0.8F;
      if (this.currentTab != this.targetTab) {
         // ~140ms to leave the old tab (it sinks back and fades), then the new one comes forward
         this.tabTransition += elapsedMs / 140.0F;
         if (this.tabTransition >= 1.0F) {
            this.currentTab = this.targetTab;
            this.tabTransition = 0.0F;
            this.tabSwitchedAt = System.currentTimeMillis();
            this.scrollOffset = 0;
            this.targetScrollOffset = 0;
         }
      }

      if (this.scrollOffset != this.targetScrollOffset) {
         float diff = this.targetScrollOffset - this.scrollOffset;
         // 3x the base rate, kept <= 1 so long frames can't overshoot and oscillate
         float rest = 1.0F - animationSpeed;
         float scrollStep = 1.0F - rest * rest * rest;
         int move = Math.round(diff * scrollStep);
         // Always move at least 1px so short frames can't leave it stuck just short of the target.
         if (move == 0 || Math.abs(diff) < 2.0F) {
            move = Math.abs(diff) < 2.0F ? (int)diff : (int)Math.signum(diff);
         }

         this.scrollOffset += move;
      }

      if (this.modules.size() != this.lastModuleCount) {
         this.cardAnimations = new float[this.modules.size()];
         this.lastModuleCount = this.modules.size();
      }

      for (int i = 0; i < this.cardAnimations.length && i < this.modules.size(); i++) {
         ClickGuiScreen.ModuleInfo module = this.modules.get(i);
         this.cardAnimations[i] = this.cardAnimations[i] + (1.0F - this.cardAnimations[i]) * animationSpeed;
         if (module.enabled) {
            module.animationProgress += animationSpeed * 4.0F;
            if (module.animationProgress > 1.0F) {
               module.animationProgress = 1.0F;
            }
         } else {
            module.animationProgress -= animationSpeed * 4.0F;
            if (module.animationProgress < 0.0F) {
               module.animationProgress = 0.0F;
            }
         }
      }

      for (ClickGuiScreen.Screenshot screenshot : this.screenshots) {
         screenshot.animationProgress = screenshot.animationProgress + (1.0F - screenshot.animationProgress) * animationSpeed;
      }
   }

   private float easeOutCubic(float t) {
      return 1.0F - (float)Math.pow(1.0F - t, 3.0);
   }

   /** Top of the first sidebar category button, below the brand row. */
   private static int sqCatTop() {
      return Math.max(20, GuiLook.catTop);
   }
   private static final int SQ_CAT_STEP = 27;

   private int sqCatStep(int winH) {
      int h = sqCatH();
      return Math.max(h + 1, Math.min(h + Math.max(0, GuiLook.catButtonSpacing), (winH - 12 - sqCardH() - 8 - sqCatTop()) / MODULE_CATEGORIES.length));
   }

   /** Height of a sidebar category button. */
   private static int sqCatH() {
      return Math.max(10, GuiLook.catButtonHeight);
   }

   /** Size of the page icon buttons in the profile card (Page Button Size). */
   private int sqBtnSize() {
      return Math.max(8, Math.min(24, GuiLook.pageButtonSize));
   }

   /** Page buttons that fit side by side in the card; bigger buttons wrap onto more rows. */
   private int sqBtnPerRow() {
      return Math.max(1, (GuiStyle.SIDEBAR_W - 26) / this.sqBtnSize());
   }

   private int sqBtnRows() {
      int pages = this.tabNames.length - 1;
      return (pages + this.sqBtnPerRow() - 1) / this.sqBtnPerRow();
   }

   /**
    * Height of the profile card at the bottom of the square sidebar: taller when the page buttons need more rows, and
    * with a line for the Discord invite (always shown).
    */
   private int sqCardH() {
      int base = Math.max(30, GuiLook.profileHeight);
      return base + (this.sqBtnRows() - 1) * this.sqBtnSize() + SQ_DISCORD_H;
   }

   private static final int SQ_DISCORD_H = 12;

   /** The Discord line in the square profile card: {x, y, w}, just above the page buttons. */
   private int[] sqDiscord(int winX, int winY, int winH) {
      int cardX = winX + 10, cardW = GuiStyle.SIDEBAR_W - 20;
      int w = Math.min(this.textRenderer.getWidth(DISCORD_INVITE), cardW - 12);
      return new int[]{cardX + (cardW - w) / 2, this.sqBtnY(winY, winH, 1) - SQ_DISCORD_H, w};
   }
   private final float[] sqCatHover = new float[8];
   private final float[] sqBtnHover = new float[16];

   /** Page button tab's left edge: rows centered in the 130px profile card. */
   private int sqBtnX(int winX, int tab) {
      int i = tab - 1, perRow = this.sqBtnPerRow(), row = i / perRow, pages = this.tabNames.length - 1;
      int inRow = Math.min(perRow, pages - row * perRow);
      int cardW = GuiStyle.SIDEBAR_W - 20;
      return winX + 10 + (cardW - inRow * this.sqBtnSize()) / 2 + i % perRow * this.sqBtnSize();
   }

   /** Page button tab's top: the last row sits at the bottom of the card, earlier rows above it. */
   private int sqBtnY(int winY, int winH, int tab) {
      int row = (tab - 1) / this.sqBtnPerRow();
      return winY + winH - 12 - 11 - this.sqBtnSize() - (this.sqBtnRows() - 1 - row) * this.sqBtnSize();
   }

   /** Square sidebar: category list on top, profile card with page icon buttons at the bottom. */
   private void renderSquareSidebar(DrawContext context, int mouseX, int mouseY, float anim, int winX, int winY, int winH) {
      int primary = GuiLook.accent();
      int a255 = (int)(anim * 255.0F);
      int sw = GuiStyle.SIDEBAR_W;
      int sbR = GuiLook.sidebarRadius >= 0 ? GuiLook.sidebarRadius : GuiStyle.WINDOW_RADIUS;
      int sbFill = (int)(anim * (GuiAtmosphere.active() ? 95.0F : 200.0F) * GuiLook.sidebarOpacity / 100.0F) << 24 | GuiLook.or(GuiLook.sidebarColor, 0x07090D);
      // Inset a little so the window's edge stays clickable as "Window" in the customizer
      GuiParts.mark(GuiParts.SIDEBAR, winX + 4, winY + 4, sw - 4, winH - 8);
      if (!GuiParts.bg(context, GuiParts.SIDEBAR, winX, winY, sw, winH, sbR, sbFill, 0, anim)) Round.rect(context, winX, winY, sw, winH, sbR, sbFill);
      int divA = GuiLook.sidebarDivider >= 0 ? (int)(GuiLook.sidebarDivider * 2.55F) : 40;
      if (divA > 0) context.fill(winX + sw - 1, winY + 10, winX + sw, winY + winH - 10, (int)(anim * divA) << 24 | 0x00FFFFFF);

      if (GuiLook.showBrand) {
         int ls = Math.max(8, Math.min(48, GuiLook.logoSize));
         int brandY = winY + 12 + (ls - 18) / 2;
         int bw = sw - 28 - ls;
         int bTop = Math.min(winY + 12, brandY) - 5, bBot = Math.max(winY + 12 + ls, brandY + 20) + 5;
         GuiParts.mark(GuiParts.BRAND, winX + 6, bTop, sw - 12, bBot - bTop);
         GuiParts.plate(context, GuiParts.BRAND, winX + 6, bTop, sw - 12, bBot - bTop, Math.max(0, GuiLook.brandRadius), anim);
         GuiStyle.drawLogo(context, winX + 12, winY + 12, ls, primary, anim);
         GuiParts.cur = GuiParts.BRAND;
         GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(GuiLook.brandName, bw), winX + 20 + ls, brandY, a255 << 24 | 0x00FFFFFF);
         GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(GuiLook.brandSub, bw), winX + 20 + ls, brandY + 11, (int)(anim * 110.0F) << 24 | 0x00FFFFFF);
         GuiParts.cur = -1;
      }

      {
         int top = winY + sqCatTop() - (GuiLook.catLabel ? 20 : 4);
         int bottom = winY + sqCatTop() + (MODULE_CATEGORIES.length - 1) * this.sqCatStep(winH) + sqCatH() + 4;
         GuiParts.mark(GuiParts.CATEGORIES, winX + 4, top, sw - 8, bottom - top);
      }
      GuiParts.cur = GuiParts.CATEGORIES;
      if (GuiLook.catLabel) {
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(winX + 14, winY + sqCatTop() - 16);
         context.getMatrices().scale(0.75F, 0.75F);
         GuiStyle.text(context, this.textRenderer, "CATEGORIES", 0, 0, (int)(anim * 100.0F) << 24 | 0x00FFFFFF);
         context.getMatrices().popMatrix();
      }

      for (int i = 0; i < MODULE_CATEGORIES.length; i++) {
         int ry = winY + sqCatTop() + i * this.sqCatStep(winH);
         int ch = sqCatH(), cr = Math.max(0, Math.min(GuiLook.catButtonRadius, ch / 2));
         float co = Math.max(0, GuiLook.catButtonOpacity) / 100.0F;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, winX + 8, ry, sw - 16, ch);
         this.sqCatHover[i] = hov ? Math.min(1.0F, this.sqCatHover[i] + 0.15F * this.frameScale) : Math.max(0.0F, this.sqCatHover[i] - 0.15F * this.frameScale);
         boolean active = this.currentTab == 0 && MODULE_CATEGORIES[i].equals(this.selectedModuleCategory);
         float hv = this.sqCatHover[i] * Math.max(0, GuiLook.catHover) / 100.0F;
         int x0 = winX + 8, bw = sw - 16, pa = primary & 0x00FFFFFF;
         if (GuiParts.bgCustom(GuiParts.CATEGORIES)) {
            // Restyled categories: every button gets the material (the selection style still draws on top)
            int base = active ? GuiStyle.blend(0x161922, primary, 0.30F) & 0xFFFFFF : hv > 0.01F ? 0x1C2030 : 0x161922;
            GuiParts.bg(context, GuiParts.CATEGORIES, x0, ry, bw, ch, cr, (int)(anim * 200.0F) << 24 | base, (int)(anim * (active ? 200.0F : 40.0F)) << 24 | (active ? pa : 0xFFFFFF), anim);
         }
         if (active) {
            switch (GuiLook.catSelectStyle) {
               case 1 -> Round.rect(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 70.0F * co) << 24 | pa);
               case 2 -> Round.outline(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 170.0F * co) << 24 | pa);
               case 3 -> {
                  Round.rect(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 22.0F * co) << 24 | pa);
                  Round.rect(context, x0, ry + 3, 3, Math.max(2, ch - 6), 1, a255 << 24 | pa);
               }
               case 4 -> {
               }
               case 5 -> Round.rect(context, x0 + 6, ry + ch - 2, bw - 12, 2, 1, a255 << 24 | pa);
               case 6 -> {
                  Round.shadow(context, x0, ry, bw, ch, cr, 7, (int)Math.min(255.0F, anim * 110.0F * co) << 24 | pa);
                  Round.rect(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 80.0F * co) << 24 | pa);
               }
               default -> {
                  Round.rect(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 60.0F * co) << 24 | pa);
                  Round.outline(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 120.0F * co) << 24 | pa);
               }
            }
         } else if (hv > 0.01F) {
            Round.rect(context, x0, ry, bw, ch, cr, (int)Math.min(255.0F, anim * 22.0F * hv * co) << 24 | 0x00FFFFFF);
         }

         int col = active ? a255 << 24 | pa : (int)((0.55F + Math.min(1.0F, hv) * 0.4F) * anim * 255.0F) << 24 | 0x00E6EAF2;
         int textX = winX + 17;
         if (GuiLook.catIcons) {
            int is = Math.max(6, Math.min(ch, GuiLook.catIconSize));
            GuiStyle.categoryIcon(context, i, winX + 17, ry + (ch - is) / 2, is, col);
            textX = winX + 21 + is;
         }

         GuiStyle.text(context, this.textRenderer, MODULE_CATEGORIES[i], textX, ry + (ch - 8) / 2, col);
      }

      GuiParts.cur = -1;

      // Profile card.
      int cardX = winX + 10;
      int cardW = sw - 20;
      int cardY = winY + winH - 12 - sqCardH();
      int pcR = Math.max(0, Math.min(GuiLook.profileRadius, sqCardH() / 2));
      int pcEdge = (int)Math.min(255.0F, anim * 50.0F * GuiLook.profileBorder / 100.0F) << 24 | 0x00FFFFFF;
      int pcFill = (int)Math.min(255.0F, anim * 150.0F * GuiLook.profileOpacity / 100.0F) << 24 | GuiLook.or(GuiLook.profileColor, 0x10131A);
      GuiParts.mark(GuiParts.PROFILE, cardX, cardY, cardW, sqCardH());
      if (!GuiParts.bg(context, GuiParts.PROFILE, cardX, cardY, cardW, sqCardH(), pcR, pcFill, pcEdge, anim)) {
         Round.rect(context, cardX, cardY, cardW, sqCardH(), pcR, pcEdge);
         Round.rect(context, cardX + 1, cardY + 1, cardW - 2, sqCardH() - 2, Math.max(0, pcR - 1), pcFill);
      }
      GuiParts.cur = GuiParts.PROFILE;
      String hint = "MC " + this.mcVersion();
      for (int t = 1; t < this.tabNames.length; t++) {
         int bx = this.sqBtnX(winX, t), btnY = this.sqBtnY(winY, winH, t);
         int bs = this.sqBtnSize();
         boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, btnY, bs, bs);
         this.sqBtnHover[t] = hov ? Math.min(1.0F, this.sqBtnHover[t] + 0.15F * this.frameScale) : Math.max(0.0F, this.sqBtnHover[t] - 0.15F * this.frameScale);
         boolean active = this.currentTab == t || this.targetTab == t;
         if (hov) hint = this.tabNames[t];
         Round.rect(context, bx, btnY, bs - 1, bs - 1, Math.max(0, Math.min(GuiLook.pageButtonRadius, bs / 2)), (int)(anim * (active ? 70 : 20 + 30 * this.sqBtnHover[t])) << 24 | (active ? primary & 0x00FFFFFF : 0x00FFFFFF));
         int ic = active ? a255 << 24 | (primary & 0x00FFFFFF) : (int)(anim * 200.0F) << 24 | 0x00E6EAF2;
         int isz = Math.max(4, bs - 5);
         if (!GuiStyle.tabIcon(context, t, bx + 2, btnY + 2, isz, ic)) GuiStyle.sidebarIcon(context, tabIconIndex(t), bx + 2, btnY + 2, isz, ic);
      }

      // Discord invite: always there, opens in the browser
      int[] dc = this.sqDiscord(winX, winY, winH);
      boolean dcHov = GuiStyle.inRect(mouseX, mouseY, dc[0], dc[1] - 1, dc[2], 11);
      this.discordHover = dcHov ? Math.min(1.0F, this.discordHover + 0.1F * this.frameScale) : Math.max(0.0F, this.discordHover - 0.1F * this.frameScale);
      int dcCol = (int)(anim * (190 + this.discordHover * 65.0F)) << 24 | (primary & 0x00FFFFFF);
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(DISCORD_INVITE, dc[2]), dc[0], dc[1], dcCol);
      if (dcHov) context.fill(dc[0], dc[1] + 9, dc[0] + dc[2], dc[1] + 10, dcCol);

      if (this.client != null) {
         int tx = cardX + 8;
         if (GuiLook.playerHead) {
            net.minecraft.client.gui.PlayerSkinDrawer.draw(context, EffectPreview.skin(), cardX + 8, cardY + 8, 28);
            tx = cardX + 42;
         }

         if (GuiLook.playerName) GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(this.playerName(), cardX + cardW - 8 - tx), tx, cardY + 12, (int)(anim * 240.0F) << 24 | 0x00FFFFFF);
         GuiStyle.text(context, this.textRenderer, hint, tx, cardY + (GuiLook.playerName ? 24 : 12), (int)(anim * 130.0F) << 24 | (hint.startsWith("MC ") ? 0x00FFFFFF : primary & 0x00FFFFFF));
      }
      GuiParts.cur = -1;
   }

   private int getSidebarTabStartY() {
      return 52;
   }

   private int getSidebarTabSpacing(int sidebarHeight) {
      int avail = sidebarHeight - this.getSidebarTabStartY() - 86;
      int calculated = avail / this.tabNames.length;
      return Math.max(16, Math.min(26, calculated));
   }

   private int getSidebarTabHeight(int sidebarHeight) {
      return Math.max(13, this.getSidebarTabSpacing(sidebarHeight) - 3);
   }

   private void renderAnimatedSidebar(DrawContext context, int mouseX, int mouseY, float openProgress, int winX, int winY, int winW, int winH) {
      int primary = GuiLook.accent();
      float anim = this.contentAnimation * openProgress;
      if (anim <= 0.01F) return;
      if (GuiStyle.square()) {
         this.renderSquareSidebar(context, mouseX, mouseY, anim, winX, winY, winH);
         return;
      }

      int a255 = (int)(anim * 255.0F);
      int sidebarW = GuiStyle.SIDEBAR_W;
      int sbX = winX;
      int sbY = winY;
      int sbH = winH;

      // Sidebar background: darker well + vertical divider tinted by theme.
      Round.rect(context, sbX, sbY, sidebarW, sbH, GuiLook.sidebarRadius >= 0 ? GuiLook.sidebarRadius : GuiStyle.WINDOW_RADIUS, (int)(anim * 235.0F * GuiLook.sidebarOpacity / 100.0F) << 24 | GuiLook.or(GuiLook.sidebarColor, GuiStyle.pal(0x0A0812)));
      int divA = GuiLook.sidebarDivider >= 0 ? (int)(GuiLook.sidebarDivider * 2.55F) : 70;
      if (divA > 0) context.fill(sbX + sidebarW - 1, sbY + 8, sbX + sidebarW, sbY + sbH - 8, (int)(anim * divA) << 24 | (primary & 0x00FFFFFF));

      // ---- Brand row: mod icon + name + version chip.
      int logoSize = 24;
      int brandY = sbY + 12;
      GuiStyle.drawLogo(context, sbX + 12, brandY, logoSize, primary, anim);
      int nameCol = (int)(a255) << 24 | 0x00FFFFFF;
      {
      GuiStyle.text(context, this.textRenderer, "VoidCyan", sbX + 12 + logoSize + 8, brandY + 3, nameCol);
      String verChip = "1.0.0";
      int chipW = this.textRenderer.getWidth(verChip) + 10;
      int chipH = 13;
      int chipX = sbX + 12 + logoSize + 8 + this.textRenderer.getWidth("VoidCyan") + 6;
      int chipY = brandY + 6;
      GuiStyle.roundedBordered(
         context, chipX, chipY, chipW, chipH, 4,
         (int)(anim * 0.18F) << 24 | (primary & 0x00FFFFFF),
         (int)(anim * 0.5F) << 24 | (primary & 0x00FFFFFF)
      );
      GuiStyle.text(context, this.textRenderer, verChip, chipX + 5, chipY + 3, (int)(anim * 200.0F) << 24 | (primary & 0x00FFFFFF));
      }

      // ---- Tab rows.
      int tabStartY = sbY + this.getSidebarTabStartY();
      int tabSpacing = this.getSidebarTabSpacing(sbH);
      int tabH = this.getSidebarTabHeight(sbH);
      int tabX = sbX + 10;
      int tabW = sidebarW - 20;
      int tabY = tabStartY;
      for (int i = 0; i < this.tabNames.length; i++) {
         boolean isHovered = GuiStyle.inRect(mouseX, mouseY, tabX, tabY, tabW, tabH);
         if (isHovered) {
            this.tabHoverProgress[i] = Math.min(1.0F, this.tabHoverProgress[i] + 0.1F * this.frameScale);
         } else {
            this.tabHoverProgress[i] = Math.max(0.0F, this.tabHoverProgress[i] - 0.1F * this.frameScale);
         }

         boolean isActive = i == this.targetTab || i == this.currentTab;
         if (!isActive) {
            if (this.tabHoverProgress[i] > 0.01F) {
               int bgCol = (int)(26.0F * this.tabHoverProgress[i] * anim) << 24 | 0x00FFFFFF;
               GuiStyle.roundedRect(context, tabX, tabY, tabW, tabH, 8, bgCol);
            }

            int txtA = (int)((0.5F + this.tabHoverProgress[i] * 0.45F) * anim * 255.0F);
            int iconY = tabY + (tabH - 12) / 2;
            GuiStyle.sidebarIcon(context, tabIconIndex(i), tabX + 9, iconY, 12, txtA << 24 | 0x00FFFFFF);
            GuiStyle.text(context, this.textRenderer, this.tabNames[i], tabX + 28, tabY + (tabH - 8) / 2, txtA << 24 | 0x00FFFFFF);
         } else {
            int bgCol = (int)(54.0F * anim) << 24 | (primary & 0x00FFFFFF);
            GuiStyle.roundedRect(context, tabX, tabY, tabW, tabH, 8, bgCol);
            GuiStyle.roundedOutline(context, tabX, tabY, tabW, tabH, 8, (int)(anim * 150.0F) << 24 | (primary & 0x00FFFFFF));
            int indH = Math.min(tabH - 8, 16);
            GuiStyle.roundedRect(context, tabX - 6, tabY + (tabH - indH) / 2, 3, indH, 2, (int)(a255) << 24 | (primary & 0x00FFFFFF));
            int iconY = tabY + (tabH - 12) / 2;
            GuiStyle.sidebarIcon(context, tabIconIndex(i), tabX + 9, iconY, 12, (int)(a255) << 24 | (primary & 0x00FFFFFF));
            GuiStyle.text(context, this.textRenderer, this.tabNames[i], tabX + 28, tabY + (tabH - 8) / 2, (int)(a255) << 24 | (primary & 0x00FFFFFF));
         }

         tabY += tabSpacing;
      }

      // ---- Profile card (3D player, name, version, discord).
      int cardH = 72;
      int cardY = sbY + sbH - cardH - 12;
      int cardX = sbX + 10;
      int cardW = sidebarW - 20;
      boolean profHover = GuiStyle.inRect(mouseX, mouseY, cardX, cardY, cardW, cardH);
      this.profileHover = profHover ? Math.min(1.0F, this.profileHover + 0.1F * this.frameScale) : Math.max(0.0F, this.profileHover - 0.1F * this.frameScale);
      int pCardBg = (int)(anim * (140 + this.profileHover * 40.0F)) << 24 | GuiStyle.pal(0x171122);
      int pCardBorder = (int)(anim * (60 + this.profileHover * 80.0F)) << 24 | (primary & 0x00FFFFFF);
      GuiStyle.roundedBordered(context, cardX, cardY, cardW, cardH, 6, pCardBg, pCardBorder);

      // Use the same vanilla entity renderer as the inventory screen instead of a flat skin crop.
      if (GuiStyle.square() && this.client != null) {
         context.fill(cardX + 8, cardY + 8, cardX + 48, cardY + 48, (int)(anim * 255.0F) << 24 | (primary & 0x00FFFFFF));
         net.minecraft.client.gui.PlayerSkinDrawer.draw(context, EffectPreview.skin(), cardX + 10, cardY + 10, 36);
         GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(this.playerName(), cardW - 62), cardX + 54, cardY + 12, (int)(anim * 240.0F) << 24 | 0x00FFFFFF);
         GuiStyle.text(context, this.textRenderer, "MC " + this.mcVersion(), cardX + 54, cardY + 24, (int)(anim * 110.0F) << 24 | 0x00FFFFFF);
      } else if (this.client != null && this.client.player != null) {
         int entityX = cardX + 5;
         int entityY = cardY + 3;
         // Static 3D model: passing the region center as the mouse position cancels rotation,
         // so the skin stands upright facing the viewer (no cursor tracking, no name tag).
         // DrawContext.addEntity ignores the GUI matrix, so convert from the Click GUI's logical space to vanilla GUI pixels here.
         float k = GuiScaleManager.renderScale();
         InventoryScreen.drawEntity(
            context, Math.round(entityX * k), Math.round(entityY * k), Math.round((entityX + 38) * k), Math.round((entityY + 68) * k),
            Math.max(1, Math.round(22 * k)), 0.0625F,
            (entityX + 19.0F) * k, (entityY + 34.0F) * k, this.client.player
         );
      } else if (this.client != null) {
         // No world (opened from the title screen): the account's skin on the same kind of model
         EffectPreview.model(context, cardX + 24.0F, cardY + 58.0F, 40.0F, 0.0F);
      }

      // Keep the profile card visual-only: static 3D model on the left, info stacked on the right.
      int textX = cardX + 48;
      String subLine = "MC " + this.mcVersion();
      if (!GuiStyle.square()) GuiStyle.text(context, this.textRenderer, subLine, textX, cardY + 16, (int)(anim * 150.0F) << 24 | 0x00FFFFFF);

      // Discord invite on its own row, right of the model so it never overlaps the skin.
      int dcY = cardY + (GuiStyle.square() ? 54 : 42);
      if (GuiStyle.square()) textX = cardX + 10;
      boolean dcHover = profHover && mouseX >= textX - 2 && mouseY >= dcY - 2 && mouseY <= dcY + 12;
      this.discordHover = dcHover ? Math.min(1.0F, this.discordHover + 0.1F * this.frameScale) : Math.max(0.0F, this.discordHover - 0.1F * this.frameScale);
      int dcCol = (int)(anim * (200 + this.discordHover * 55.0F)) << 24 | (primary & 0x00FFFFFF);
      String discordText = this.trimWithEllipsis(DISCORD_INVITE, Math.max(1, cardX + cardW - textX - 4));
      GuiStyle.text(context, this.textRenderer, discordText, textX, dcY, dcCol);
      int underlineW = Math.min(this.textRenderer.getWidth(discordText), cardX + cardW - textX - 4);
      if (underlineW > 0) {
         context.fill(textX, dcY + 10, textX + underlineW, dcY + 11, (int)(anim * (110 + this.discordHover * 90.0F)) << 24 | (primary & 0x00FFFFFF));
      }
   }

   /** Your name: the player's in a world, the signed-in account's on the menus. */
   private String playerName() {
      return this.client.player != null ? this.client.player.getName().getString() : this.client.getSession().getUsername();
   }

   private String trimWithEllipsis(String value, int maxWidth) {
      if (value == null || value.isEmpty() || this.textRenderer.getWidth(value) <= maxWidth) return value == null ? "" : value;
      String ellipsis = "…";
      int available = Math.max(1, maxWidth - this.textRenderer.getWidth(ellipsis));
      String trimmed = this.textRenderer.trimToWidth(value, available, false);
      return trimmed.isEmpty() ? ellipsis : trimmed + ellipsis;
   }

   private static String mcVersion;

   private String mcVersion() {
      if (mcVersion == null) {
         try {
            mcVersion = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft")
               .map(c -> c.getMetadata().getVersion().getFriendlyString())
               .orElse("?");
         } catch (Exception e) {
            mcVersion = "?";
         }
      }
      return mcVersion;
   }

   private void renderAnimatedContent(DrawContext context, int mouseX, int mouseY, float openProgress, int winX, int winY, int winW, int winH) {
      int primary = GuiLook.accent();
      float anim = this.contentAnimation * openProgress;
      int contentX = winX + this.sbw();
      int contentY = winY;
      int contentW = winW - this.sbw();
      if (contentW <= 0) return;

      // Content well background.
      int cwFill = (int)Math.min(255.0F, anim * 140.0F * GuiLook.contentOpacity / 100.0F) << 24 | GuiLook.or(GuiLook.contentColor, GuiStyle.pal(0x100C18));
      GuiParts.mark(GuiParts.CONTENT, contentX, contentY + 4, contentW - 4, winH - 8);
      if (!GuiParts.bg(context, GuiParts.CONTENT, contentX, contentY, contentW, winH, Math.max(0, GuiLook.contentRadius), cwFill, 0, anim)) Round.rect(context, contentX, contentY, contentW, winH, Math.max(0, GuiLook.contentRadius), cwFill);
      int sbX = contentX + 10;
      int sbY = contentY + 10;
      int sbW = contentW - 20;
      int sbH = winH - 20;
      GuiStyle.drawContentWell(context, sbX, sbY, sbW, sbH, primary, anim);

      float contentAlpha = anim;
      int innerX = sbX + 14;
      int innerY = sbY + 10;
      int innerW = sbW - 28;
      int innerBottom = sbY + sbH - 10;
      // 3D: switching tabs, the old page sinks back and fades, the new one comes forward
      boolean depthPushed = false;
      if (threeD()) {
         float depth;
         if (this.currentTab != this.targetTab) {
            depth = this.easeOutCubic(Math.min(1.0F, this.tabTransition));
         } else {
            depth = 1.0F - this.easeOutCubic(Math.min(1.0F, (System.currentTimeMillis() - this.tabSwitchedAt) / 240.0F));
         }
         if (depth > 0.001F) {
            float s = 1.0F - 0.06F * depth;
            float pcx = sbX + sbW / 2.0F, pcy = sbY + sbH / 2.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(pcx, pcy + depth * 6.0F);
            context.getMatrices().scale(s, s);
            context.getMatrices().translate(-pcx, -pcy);
            contentAlpha *= 1.0F - depth * 0.85F;
            depthPushed = true;
         }
      }
      this.renderTabContent(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha, innerBottom);
      if (depthPushed) context.getMatrices().popMatrix();
   }

   private void renderTabContent(DrawContext context, int mouseX, int mouseY, int innerX, int innerY, int innerW, float contentAlpha, int innerBottom) {
      switch (this.currentTab) {
         case 0:
            this.renderAnimatedModulesTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha, innerBottom);
            break;
         case 1:
            this.renderAnimatedScreenshotsTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 2:
            this.renderAnimatedBackgroundsTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 3:
            this.renderAnimatedGlobalSettingsTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 4:
            this.drawGlowText(context, "Friends", innerX, innerY, this.primaryColor, contentAlpha);
            this.friendsPanel().render(context, innerX, innerY + 22, innerW - 20, this.windowY + this.windowH - 14, mouseX, mouseY, contentAlpha);
            break;
         case 5:
            this.renderAnimatedConfigTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 6:
            this.renderAnimatedStatsTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 7:
            this.renderAnimatedExtrasTab(context, mouseX, mouseY, innerX, innerY, innerW, contentAlpha);
            break;
         case 8:
            this.drawGlowText(context, "Cosmetics", innerX, innerY, this.primaryColor, contentAlpha);
            this.cosmeticsPanel().render(context, innerX, innerY + 22, innerW - 20, this.windowY + this.windowH - 14, mouseX, mouseY, contentAlpha);
            break;
      }
   }

   /** Visible modules after search + category + enabled filter + optional A-Z sort. */
   private List<ClickGuiScreen.ModuleInfo> getVisibleModules() {
      List<ClickGuiScreen.ModuleInfo> out = new ArrayList<>();
      String q = this.moduleSearchInput == null ? "" : this.moduleSearchInput.toLowerCase();

      for (ClickGuiScreen.ModuleInfo m : this.modules) {
         if (this.filterEnabled && !m.enabled) continue;
         if ("Active".equals(this.selectedModuleCategory)) {
            // Active: only modules that are turned on, from every category
            if (!m.enabled) continue;
         } else if (!"All".equals(this.selectedModuleCategory) && !ClickGuiScreen.getCategoryForModule(m.name).equals(this.selectedModuleCategory)) continue;
         boolean searchMatch = com.voidcyan.client.ModuleDescriptions.matches(m.name, q)
            || m.description.toLowerCase().contains(q);
         if (!searchMatch) continue;
         out.add(m);
      }

      if (this.sortAZ) {
         out.sort((ma, mb) -> ma.name.compareToIgnoreCase(mb.name));
      }

      return out;
   }

   private void drawAnimatedCard(DrawContext context, int x, int y, int width, int height, int color, float intensity, float progress) {
      if (!(progress <= 0.0F)) {
         int scaledWidth = (int)(width * progress);
         int scaledHeight = (int)(height * progress);
         int offsetX = (width - scaledWidth) / 2;
         int offsetY = (height - scaledHeight) / 2;
         int ax = x + offsetX;
         int ay = y + offsetY;
         float fade = intensity * progress;
         if (GuiStyle.square()) {
            int ca = (int)(progress * 255.0F);
            GuiStyle.roundedBordered(context, ax, ay, scaledWidth, scaledHeight, 4, (int)(ca * 0.85F) << 24 | 0x10131A, (int)(ca * 0.22F) << 24 | 0x00FFFFFF);
            return;
         }

         int shadowA = (int)(fade * 50.0F);
         GuiStyle.roundedRect(context, ax + 2, ay + 3, scaledWidth, scaledHeight, 3, shadowA << 24);
         int bgCol = (int)(progress * 216.0F) << 24 | 0x171320;
         GuiStyle.roundedRect(context, ax, ay, scaledWidth, scaledHeight, 3, bgCol);
         int hiA = (int)(fade * 16.0F);
         if (hiA > 0) {
            GuiStyle.roundedRect(context, ax + 1, ay + 1, scaledWidth - 2, 4, 3, hiA << 24 | 0xFFFFFF);
         }

         int borderA = (int)(fade * (90 + intensity * 90.0F));
         int borderCol = Math.min(255, borderA) << 24 | (color & 0x00FFFFFF);
         GuiStyle.roundedOutline(context, ax, ay, scaledWidth, scaledHeight, 3, borderCol);
      }
   }

   private void drawGlowingBorder(DrawContext context, int x, int y, int width, int height, int color, float intensity) {
      this.drawRefinedBorder(context, x, y, width, height, color, intensity);
   }

   private void drawRefinedBorder(DrawContext context, int x, int y, int width, int height, int color, float intensity) {
      if (!(intensity <= 0.0F)) {
         // Clean 1px rounded outline + one soft outer ring; no hard fill lines.
         int borderA = (int)(intensity * 170.0F);
         GuiStyle.roundedOutline(context, x, y, width, height, 3, borderA << 24 | color & 16777215);
         int g1 = (int)(intensity * 45.0F);
         if (g1 > 3) {
            GuiStyle.roundedOutline(context, x - 1, y - 1, width + 2, height + 2, 4, g1 << 24 | color & 16777215);
         }
      }
   }

   public static String getCategoryForModule(String name) {
      String more = com.voidcyan.client.more.MoreModules.categoryOf(name);
      if (more != null) return more;
      switch (name) {
         case "Target HUD":
         case "Custom Hitbox":
         case "Totem Trace":
         case "Health Indicators":
         case "Hit Marker":
         case "Low Health Alarm":
         case "Pot Warning":
         case "Drop Prevention":
         case "Hit Color":
         case "Hurt Time":
         case "Hand Shader":
         case "Player Shader":
         case "Totem Pop Color":
         case "Damage Color":
         case "Totem Counter":
         case "Arrow Counter":
         case "Reach Display":
         case "Totem Pop Notifier":
         case "Logout Spots":
         case "Kill Effects":
         case "Effects":
         case "Shield Timer":
         case "Kill Feed":
         case "Kill Streak":
            return "Combat";
         case "Inventory":
         case "Item Physics":
         case "Big Items":
         case "Inv Highlight":
         case "Armor Status":
         case "Potion Status":
         case "Item Animations":
         case "View Model":
         case "Hotbar Keys":
         case "Heal Counter":
         case "Supplies HUD":
         case "Did I Get Robbed":
         case "Transparent Shield":
            return "Items";
         case "Block Info HUD":
         case "Waypoints":
         case "Fullbright":
         case "Time Changer":
         case "TNT Timer":
         case "Biome Display":
         case "Donut Regions":
         case "World Environment":
         case "Flower Field":
         case "Custom Sky":
         case "Meteor Shower":
         case "Drugs":
         case "Water Fog":
         case "Block Overlay":
         case "Light Level Overlay":
            return "World";
         case "Pixel Look":
            return "Player";
         case "Crit Multiplier":
         case "Hit Sounds":
         case "Block Hit":
            return "Combat";
         case "Tooltip+":
            return "Items";
         case "Chunk Borders":
         case "Fog Changer":
         case "Day Counter":
         case "Height Limit":
            return "World";
         case "Auto Sprint":
         case "Trajectories":
         case "Motion Blur":
            return "Player";
         case "FreeLook":
         case "Zoom":
         case "Saturation":
         case "Player Trail":
         case "Toggle Sprint":
         case "Toggle Sneak":
         case "Nick Hider":
         case "Peer Nick":
         case "Big Head":
         case "China Hat":
         case "Player Effect":
         case "Force Aura":
         case "Emotes":
         case "Chess":
         case "Session Recap":
            return "Player";
         default:
            return "HUD";
      }
   }

   private void renderAnimatedModulesTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha, int contentBottomIn) {
      if (alpha <= 0.0F) return;
      int primary = GuiLook.accent();
      int a255 = (int)(alpha * 255.0F);
      int contentBottom = contentBottomIn;
      this.moduleListBottom = contentBottom;

      // ---- Header: tab icon + title, then A-Z / Enabled chips + search pill on the right.
      int headerY = y - 2;
      String pageTitle = this.currentTab == 0 && !GuiLook.pageTitle.isBlank() ? GuiLook.pageTitle : this.tabNames[this.currentTab];
      {
         // Where the title ends up (its scale and the customizer's size), so it can be picked and get a plate
         float tsc = GuiStyle.cool() || GuiStyle.square() ? GuiLook.titleScale / 100.0F : 1.0F;
         float tk = GuiParts.textCustom(GuiParts.TITLE) ? Math.max(50, Math.min(250, GuiParts.textSize[GuiParts.TITLE])) / 100.0F : 1.0F;
         int tBase = GuiStyle.cool() || GuiStyle.square() ? headerY - 3 : headerY;
         int ttw = GuiParts.font[GuiParts.TITLE] >= 0 ? this.textRenderer.getWidth(ClientFonts.sample(GuiParts.font[GuiParts.TITLE], pageTitle)) : this.textRenderer.getWidth(pageTitle);
         int tTop = tBase + Math.round(tsc * (4 - 4 * tk)) - 3, tH = Math.round(tsc * 9 * tk) + 6, tW = Math.round(ttw * tk * tsc) + 10;
         GuiParts.mark(GuiParts.TITLE, x - 5, tTop, tW, tH);
         GuiParts.plate(context, GuiParts.TITLE, x - 5, tTop, tW, tH, 5, alpha);
      }
      GuiParts.cur = GuiParts.TITLE;
      if (GuiStyle.cool() || GuiStyle.square()) {
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x, headerY - 3);
         context.getMatrices().scale(GuiLook.titleScale / 100.0F, GuiLook.titleScale / 100.0F);
         GuiStyle.text(context, this.textRenderer, pageTitle, 0, 0, (int)(a255) << 24 | 0x00FFFFFF);
         context.getMatrices().popMatrix();
      } else {
         GuiStyle.text(context, this.textRenderer, pageTitle, x, headerY, (int)(a255) << 24 | (primary & 0x00FFFFFF));
      }
      GuiParts.cur = -1;

      int searchPillW = GuiLook.showSearch ? GuiLook.searchW(width) : 0;
      int searchPillH = Math.max(10, GuiLook.searchHeight);
      int searchPillX = x + width - searchPillW;
      int searchPillY = headerY - 3;
      int chipH = Math.max(10, GuiLook.chipHeight), chipY = searchPillY + (searchPillH - chipH) / 2;
      int searchIconX = searchPillX + 8;
      int searchInputX = searchIconX + 14;
      int clearX = searchPillX + searchPillW - 14;
      int azW = GuiStyle.chipWidth(this.textRenderer, "A-Z");
      int enW = GuiStyle.chipWidth(this.textRenderer, "Enabled");
      int azX = searchPillX - azW - 8;
      int enX = azX - enW - 6;

      boolean azHov = GuiStyle.inRect(mouseX, mouseY, azX, chipY, azW, chipH);
      this.azChipHover = azHov ? Math.min(1.0F, this.azChipHover + 0.15F * this.frameScale) : Math.max(0.0F, this.azChipHover - 0.15F * this.frameScale);
      boolean enHov = GuiStyle.inRect(mouseX, mouseY, enX, chipY, enW, chipH);
      this.enabledChipHover = enHov ? Math.min(1.0F, this.enabledChipHover + 0.15F * this.frameScale) : Math.max(0.0F, this.enabledChipHover - 0.15F * this.frameScale);
      if (GuiLook.showSortButtons) {
         GuiParts.mark(GuiParts.SORT, enX - 2, chipY - 2, azX + azW - enX + 4, chipH + 4);
         GuiParts.cur = GuiParts.SORT;
         GuiStyle.chip(context, this.textRenderer, "A-Z", azX, chipY, this.sortAZ, this.azChipHover, primary, alpha);
         GuiStyle.chip(context, this.textRenderer, "Enabled", enX, chipY, this.filterEnabled, this.enabledChipHover, primary, alpha);
         GuiParts.cur = -1;
      }

      if (GuiLook.showSearch) {
         int spBorder = this.isModuleSearchFocused ? (int)(a255) << 24 | (primary & 0x00FFFFFF) : (int)(alpha * (90 + (GuiStyle.inRect(mouseX, mouseY, searchPillX, searchPillY, searchPillW, searchPillH) ? 70 : 0))) << 24 | 0x00FFFFFF;
         int spBg = (int)Math.min(255.0F, alpha * 170.0F * GuiLook.searchOpacity / 100.0F) << 24 | GuiLook.or(GuiLook.searchColor, 0x14101C);
         spBorder = (int)Math.min(255.0F, ((spBorder >>> 24) & 0xFF) * GuiLook.searchBorder / 100.0F) << 24 | (spBorder & 0x00FFFFFF);
         int spR = Math.max(0, Math.min(GuiLook.searchRadius, searchPillH / 2));
         GuiParts.mark(GuiParts.SEARCH, searchPillX, searchPillY, searchPillW, searchPillH);
         if (!GuiParts.bg(context, GuiParts.SEARCH, searchPillX, searchPillY, searchPillW, searchPillH, spR, spBg, spBorder, alpha)) {
            Round.rect(context, searchPillX, searchPillY, searchPillW, searchPillH, spR, spBorder);
            Round.rect(context, searchPillX + 1, searchPillY + 1, searchPillW - 2, searchPillH - 2, Math.max(0, spR - 1), spBg);
         }
         GuiParts.cur = GuiParts.SEARCH;
         int stY = searchPillY + (searchPillH - 8) / 2;
         GuiStyle.glyph(context, searchIconX, stY, 2, GuiStyle.GLYPH_SEARCH, (int)(alpha * 150.0F) << 24 | 0x00FFFFFF);
         if (this.moduleSearchInput.isEmpty() && !this.isModuleSearchFocused) {
            GuiStyle.text(context, this.textRenderer, "Search", searchInputX, stY, (int)(alpha * 120.0F) << 24 | 0x00FFFFFF);
         } else {
            String displayTxt = this.moduleSearchInput;
            if (this.isModuleSearchFocused && System.currentTimeMillis() / 500L % 2L == 0L) {
               displayTxt = displayTxt + "_";
            }

            GuiStyle.text(context, this.textRenderer, displayTxt, searchInputX, stY, (int)(a255) << 24 | 0x00FFFFFF);
         }

         if (!this.moduleSearchInput.isEmpty()) {
            boolean clrHov = mouseX >= clearX && mouseX <= clearX + 10 && mouseY >= stY - 1 && mouseY <= stY + 9;
            GuiStyle.text(context, this.textRenderer, "✕", clearX, stY, (int)(alpha * (clrHov ? 255.0F : 150.0F)) << 24 | 0x00FFFFFF);
         }
      }

      GuiParts.cur = -1;

      // ---- Category chips row + count.
      int chipsY = searchPillY + searchPillH + 8;
      int chipsRowY = chipsY;
      if (this.catChipHover.length != MODULE_CATEGORIES.length) {
         this.catChipHover = new float[MODULE_CATEGORIES.length];
      }

      int chipCursor = x;
      for (int ci = 0; ci < MODULE_CATEGORIES.length && !GuiStyle.square(); ci++) {
         String cat = MODULE_CATEGORIES[ci];
         int cw = GuiStyle.chipWidth(this.textRenderer, cat);
         boolean hov = GuiStyle.inRect(mouseX, mouseY, chipCursor, chipsRowY, cw, Math.max(10, GuiLook.chipHeight));
         this.catChipHover[ci] = hov ? Math.min(1.0F, this.catChipHover[ci] + 0.15F * this.frameScale) : Math.max(0.0F, this.catChipHover[ci] - 0.15F * this.frameScale);
         GuiStyle.chip(context, this.textRenderer, cat, chipCursor, chipsRowY, cat.equals(this.selectedModuleCategory), this.catChipHover[ci], primary, alpha);
         chipCursor += cw + 6;
      }

      // ---- Module cards: single column, rounded, scroll-clipped.
      int listStartY = chipsRowY + Math.max(10, GuiLook.chipHeight) + 4;
      int cardGap = Math.max(0, GuiLook.cardGap);
      int autoH = GuiStyle.square() ? Math.max(34, (Math.max(60, contentBottom - listStartY) - 6 * cardGap) / 7) : 44;
      int cardH = GuiLook.cardHeight > 0 ? GuiLook.cardHeight : autoH;
      this.moduleCardH = cardH;
      List<ClickGuiScreen.ModuleInfo> visible = this.getVisibleModules();
      // Set lookups instead of List.contains inside loops (was ~150x150 checks every frame)
      java.util.Set<ClickGuiScreen.ModuleInfo> visibleSet = new java.util.HashSet<>(visible);
      int cols = GuiLook.columns > 0 ? GuiLook.columns : GuiStyle.cool() ? 2 : 1;
      int cardW = (width - (GuiStyle.square() ? 6 : 0) - (cols - 1) * cardGap) / cols;
      this.moduleCardW = cardW;

      // Position animation pass (slide into their ordered slots); an open settings dropdown pushes the rows below it down.
      int ownerIdx = this.inlineSettings != null ? visible.indexOf(this.inlineOwner) : -1;
      if (this.inlineSettings != null && ownerIdx < 0) this.closeInlineSettings();
      int ownerRow = ownerIdx >= 0 ? ownerIdx / cols : 0;
      int extra = ownerIdx >= 0 ? this.inlinePanelH() + 4 : 0;
      if (ownerIdx >= 0) {
         this.inlineX = x;
         this.inlineW = width;
         this.inlineY = listStartY - this.scrollOffset + ownerRow * (cardH + cardGap) + cardH + 4;
      }

      int idx = 0;
      // Time-based (same speed at any FPS): cards glide to their new slot, matches fade in, the rest fade out
      float posK = 1.0F - (float)Math.pow(0.8, this.frameScale);
      float fadeStep = 0.085F * this.frameScale;

      for (ClickGuiScreen.ModuleInfo m : visible) {
         m.searchAnimationProgress = Math.min(1.0F, m.searchAnimationProgress + fadeStep);
         float targetX = x + idx % cols * (cardW + cardGap);
         float targetY = listStartY - this.scrollOffset + idx / cols * (cardH + cardGap) + (ownerIdx >= 0 && idx / cols > ownerRow ? extra : 0);
         if (m.currentY == -1.0F) {
            m.currentX = targetX;
            m.currentY = targetY;
         }

         m.currentX = m.currentX + (targetX - m.currentX) * posK;
         m.currentY = m.currentY + (targetY - m.currentY) * posK;
         idx++;
      }

      // Decay animations of modules not currently visible.
      for (ClickGuiScreen.ModuleInfo m : this.modules) {
         if (!visibleSet.contains(m)) {
            m.searchAnimationProgress = Math.max(0.0F, m.searchAnimationProgress - fadeStep);
         }
      }

      if (visible.isEmpty()) {
         String msg = "No modules match.";
         GuiParts.cur = GuiParts.CONTENT;
         GuiStyle.textCentered(context, this.textRenderer, msg, x + width / 2, listStartY + 30, (int)(alpha * 120.0F) << 24 | 0x00FFFFFF);
         GuiParts.cur = -1;
      }

      int totalListH = (visible.size() + cols - 1) / cols * (cardH + cardGap) + extra;
      int visibleH = Math.max(60, contentBottom - listStartY);
      this.maxScrollOffset = Math.max(0, totalListH - visibleH);
      if (this.maxScrollOffset == 0) {
         this.scrollOffset = 0;
         this.targetScrollOffset = 0;
      } else {
         this.targetScrollOffset = Math.max(0, Math.min(this.maxScrollOffset, this.targetScrollOffset));
         this.scrollOffset = Math.max(0, Math.min(this.maxScrollOffset, this.scrollOffset));
      }

      List<ClickGuiScreen.ModuleInfo> drawList = new ArrayList<>(visible);
      for (ClickGuiScreen.ModuleInfo fm : this.modules) {
         if (!visibleSet.contains(fm) && fm.searchAnimationProgress > 0.01F && fm.currentY != -1.0F) drawList.add(fm);
      }

      context.enableScissor(x - 2, listStartY, x + width + 4, contentBottom);
      for (ClickGuiScreen.ModuleInfo module : drawList) {
         if (module.searchAnimationProgress <= 0.01F) continue;
         float modAlpha = alpha * module.searchAnimationProgress;
         int cX = (int)module.currentX;
         int cY = (int)module.currentY;
         if (cY + cardH <= listStartY || cY >= contentBottom) continue;
         boolean isHovered = mouseX >= cX && mouseX <= cX + cardW && mouseY >= Math.max(listStartY, cY) && mouseY <= Math.min(contentBottom, cY + cardH);
         module.hoverProgress = isHovered ? Math.min(1.0F, module.hoverProgress + 0.15F * this.frameScale) : Math.max(0.0F, module.hoverProgress - 0.15F * this.frameScale);
         int alphaInt = (int)(modAlpha * 255.0F);
         int lift = (int)(module.hoverProgress * (threeD() ? GuiLook.hoverLift * 2 : GuiLook.hoverLift));
         int drawY = cY - lift;
         // Cards that appear or disappear (search, category, filters) also grow from / shrink to 92%
         float pop = module.searchAnimationProgress;
         float sc = (0.92F + 0.08F * Math.min(1.0F, pop)) * (GuiLook.hoverStyle == GuiLook.HOVER_SCALE ? 1.0F + 0.035F * module.hoverProgress : 1.0F);
         boolean scaled = Math.abs(sc - 1.0F) > 0.001F;
         if (scaled) {
            float ccx = cX + cardW / 2.0F, ccy = drawY + cardH / 2.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(ccx, ccy);
            context.getMatrices().scale(sc, sc);
            context.getMatrices().translate(-ccx, -ccy);
         }
         // 3D: the hovered card lifts higher and leaves a shadow behind
         if (threeD() && module.hoverProgress > 0.01F) {
            GuiStyle.roundedRect(context, cX + 1, cY + 2, cardW, cardH, 6, (int)(modAlpha * 80.0F * module.hoverProgress) << 24);
         }

         int markTop = Math.max(listStartY, drawY), markBottom = Math.min(contentBottom, drawY + cardH);
         GuiParts.mark(GuiParts.CARDS, cX, markTop, cardW, markBottom - markTop);
         drawCardChrome(context, cX, drawY, cardW, cardH, module.enabled, isHovered, module.hoverProgress, modAlpha, primary, mouseX, mouseY);

         // Name + description (ellipsized so nothing sticks out of the card).
         int nameX = cX + Math.max(4, GuiLook.namePadding);
         boolean nameOn = module.enabled && GuiLook.accentNames;
         int nameCol = nameOn ? (int)(modAlpha * 255.0F) << 24 | GuiLook.nameOnRgb(primary, 0, 1) : (int)(modAlpha * 235.0F) << 24 | GuiLook.or(GuiLook.nameColor, 0xFFFFFF);
         boolean showDesc = GuiLook.cardDescriptions && cardH >= 32;
         boolean resetShown = module.resetHudPosition != null && (isHovered || (!GuiStyle.cool() && !GuiStyle.square()));
         int maxNameW = Math.max(1, cardW - Math.max(4, GuiLook.namePadding) - (resetShown ? resetOffset() + 50 : Math.round(40 * GuiLook.toggleWK()) + 34));
         String nameTxt = module.name;
         if (this.textRenderer.getWidth(nameTxt) > maxNameW) {
            while (this.textRenderer.getWidth(nameTxt + "…") > maxNameW && nameTxt.length() > 1) {
               nameTxt = nameTxt.substring(0, nameTxt.length() - 1);
            }

            nameTxt = nameTxt.trim() + "…";
         }

         GuiParts.cur = GuiParts.CARDS;
         int nameY = drawY + (!showDesc ? (cardH - 8) / 2 : GuiStyle.square() ? (cardH - 22) / 2 : (cardH - 28) / 2);
         if (nameOn && GuiLook.nameOnPerLetter()) {
            GuiStyle.textLetters(context, this.textRenderer, nameTxt, nameX, nameY, (int)(modAlpha * 255.0F), (i, n) -> GuiLook.nameOnRgb(primary, i, n));
         } else {
            GuiStyle.text(context, this.textRenderer, nameTxt, nameX, nameY, nameCol);
         }
         String subtitle = module.description.isEmpty() ? (module.openSettings != null ? "Right click to configure" : "Utility module") : module.description;
         int maxDescW = maxNameW;
         int descCol = (int)(modAlpha * Math.min(100, GuiLook.descOpacity) * 2.55F) << 24 | GuiLook.or(GuiLook.descColor, 0xFFFFFF);
         String desc = subtitle;

         while (this.textRenderer.getWidth(desc) > maxDescW && desc.length() > 2) {
            desc = desc.substring(0, desc.length() - 2);
         }

         if (desc.length() < subtitle.length() && !desc.isEmpty()) {
            desc = desc.substring(0, Math.max(1, desc.length() - 1)).trim() + "…";
         }

         if (showDesc) GuiStyle.text(context, this.textRenderer, desc, nameX, drawY + (GuiStyle.square() ? (cardH - 22) / 2 + 13 : (cardH - 28) / 2 + 12), descCol);

         // Reset pill (only for movable HUD modules; hover-only in Cool).
         if (module.resetHudPosition != null && (isHovered || (!GuiStyle.cool() && !GuiStyle.square()))) {
            int rW = 42;
            int rH = 16;
            int rX = cX + cardW - rW - resetOffset();
            int rY = drawY + (cardH - rH) / 2;
            boolean rHov = isHovered && mouseX >= rX && mouseX <= rX + rW && mouseY >= rY && mouseY <= rY + rH;
            GuiStyle.roundedBordered(
               context,
               rX,
               rY,
               rW,
               rH,
               5,
               (int)(modAlpha * (rHov ? 60.0F : 30.0F)) << 24 | 0x00FFFFFF,
               (int)(modAlpha * (rHov ? 110.0F : 50.0F)) << 24 | 0x00FFFFFF
            );
            GuiStyle.textCentered(context, this.textRenderer, "Reset", rX + rW / 2, rY + 4, (int)(modAlpha * (rHov ? 255.0F : 170.0F)) << 24 | 0x00FFFFFF);
         }

         // Toggle (knob position shows state; no ON/OFF text).
         GuiStyle.toggleSwitch(context, cX + cardW - 58, drawY + (cardH - 16) / 2, 40, 16, module.enabled, module.enabled ? 1.0F : 0.0F, primary, modAlpha);
         if (GuiStyle.square() && GuiLook.showChevron && module.openSettings != null) {
            boolean chHov = isHovered && mouseX >= cX + cardW - 18;
            GuiStyle.text(context, this.textRenderer, this.inlineOwner == module ? "‹" : "›", cX + cardW - 12, drawY + (cardH - 8) / 2, (int)(modAlpha * (chHov ? 255.0F : 150.0F)) << 24 | (chHov ? primary & 0x00FFFFFF : 0x00FFFFFF));
         }
         GuiParts.cur = -1;
         if (scaled) context.getMatrices().popMatrix();
      }

      context.disableScissor();
      this.renderInlineSettings(context, mouseX, mouseY, listStartY, contentBottom);

      // Scrollbar on the far right of the list.
      if (this.maxScrollOffset > 0) {
         GuiStyle.scrollbar(
            context,
            x + width - 2,
            listStartY,
            contentBottom - listStartY,
            this.scrollOffset,
            this.maxScrollOffset,
            primary,
            alpha
         );
      }
   }

   private static void drawModernRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
      if (width <= 0 || height <= 0) return;
      if (radius <= 0) {
         context.fill(x, y, x + width, y + height, color);
         return;
      }
      int maxRadius = Math.min(width / 2, height / 2);
      radius = Math.min(radius, maxRadius);

      // Top curved cap
      for (int i = 0; i < radius; i++) {
         int distY = radius - 1 - i;
         int w = radius - (int)Math.sqrt(radius * radius - distY * distY);
         context.fill(x + w, y + i, x + width - w, y + i + 1, color);
      }

      // Center solid body
      if (height > radius * 2) {
         context.fill(x, y + radius, x + width, y + height - radius, color);
      }

      // Bottom curved cap
      for (int i = 0; i < radius; i++) {
         int distY = radius - 1 - i;
         int w = radius - (int)Math.sqrt(radius * radius - distY * distY);
         context.fill(x + w, y + height - 1 - i, x + width - w, y + height - i, color);
      }
   }


   private static final java.util.Set<String> PAGE_TITLES = java.util.Set.of(
      "Global Settings", "Screenshots", "Backgrounds", "Friends", "Config", "Statistics", "Notes", "Calculator", "Player Model", "Configurations"
   );

   private void drawGlowText(DrawContext context, String text, int x, int y, int color, float alpha) {
      int a = (int)(alpha * 255.0F);
      if (GuiStyle.square() && PAGE_TITLES.contains(text)) {
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x, y - 3);
         context.getMatrices().scale(GuiLook.titleScale / 100.0F, GuiLook.titleScale / 100.0F);
         GuiStyle.text(context, this.textRenderer, text, 0, 0, a << 24 | 0x00FFFFFF);
         context.getMatrices().popMatrix();
         return;
      }

      int c = a << 24 | color & 16777215;
      context.drawTextWithShadow(this.textRenderer, Text.literal(text), x, y, c);
   }

   private void renderAnimatedScreenshotsTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.drawGlowText(context, "Screenshots", x, y, this.primaryColor, alpha);
      if (this.screenshots.isEmpty()) {
         if (alpha > 0.5F) {
            float textAlpha = (alpha - 0.5F) * 2.0F;
            int textColor = (int)(textAlpha * 128.0F) << 24 | 8421504;
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No screenshots found in screenshots folder"), x + width / 2, y + 60, textColor);
         }
      } else {
         int maxAvailableHeight = (GuiStyle.square() ? this.windowY + this.windowH : this.height) - y - 20;
         if (maxAvailableHeight < 150) {
            maxAvailableHeight = 150;
         }

         // Narrower list column (37.5%) so the preview gets the space; everything fits
         // inside the tab: preview panel + name bar + copy + delete end at the bottom edge.
         int listX = x + 20;
         int listY = y + 30;
         int listWidth = (width - 60) * 3 / 8;
         int listHeight = maxAvailableHeight - 30;
         int previewX = listX + listWidth + 16;
         int previewWidth = width - listWidth - 16 - 40;
         int searchBarHeight = 28;
         int buttonHeight = 28;
         int controlsTotalHeight = searchBarHeight + 8 + buttonHeight + 8 + buttonHeight;
         int previewHeight = Math.max(80, listHeight - controlsTotalHeight);
         int searchBarY = listY + previewHeight + 8;
         int copyButtonY = searchBarY + searchBarHeight + 8;
         int copyButtonHeight = buttonHeight;
         int deleteButtonY = copyButtonY + copyButtonHeight + 8;
         int deleteButtonHeight = buttonHeight;
         this.renderScreenshotVerticalList(context, mouseX, mouseY, listX, listY, listWidth, listHeight, alpha);
         this.renderScreenshotPreviewPanel(context, mouseX, mouseY, previewX, listY, previewWidth, previewHeight, this.getSelectedScreenshot(), alpha);
         this.renderScreenshotSearchBar(context, mouseX, mouseY, previewX, searchBarY, previewWidth, searchBarHeight, this.getSelectedScreenshot(), alpha);
         int copyColor = -11751600;
         if (mouseX >= previewX && mouseX <= previewX + previewWidth && mouseY >= copyButtonY && mouseY <= copyButtonY + copyButtonHeight) {
            copyColor = -10044566;
         }

         this.renderBackgroundButton(
            context,
            mouseX,
            mouseY,
            previewX,
            copyButtonY,
            previewWidth,
            copyButtonHeight,
            "Copy to Background",
            copyColor,
            alpha > 0.3F ? Math.min(1.0F, (alpha - 0.3F) / 0.7F) : 0.0F
         );
         int halfW = previewWidth / 2 - 3;
         this.renderScreenshotDeleteButton(
            context, mouseX, mouseY, previewX, deleteButtonY, halfW, deleteButtonHeight, this.getSelectedScreenshot(), alpha
         );
         boolean editHov = mouseX >= previewX + previewWidth - halfW && mouseX <= previewX + previewWidth && mouseY >= deleteButtonY && mouseY <= deleteButtonY + deleteButtonHeight;
         this.renderBackgroundButton(
            context, mouseX, mouseY, previewX + previewWidth - halfW, deleteButtonY, halfW, deleteButtonHeight, "Edit",
            editHov ? -12285185 : -13415446, alpha > 0.3F ? Math.min(1.0F, (alpha - 0.3F) / 0.7F) : 0.0F
         );
      }
   }

   private void renderAnimatedBackgroundsTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.drawGlowText(context, "Background Manager", x, y, this.primaryColor, alpha);
      int buttonY = y + 20;
      int buttonSpacing = 10;
      int buttonWidth = Math.min(120, (width - buttonSpacing) / 2);
      int buttonHeight = 25;
      if (alpha > 0.3F) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         int clickGuiColor = VoidCyanClient.clickGuiBgEnabled ? -11751600 : -10456992;
         int editGuiColor = VoidCyanClient.editGuiBgEnabled ? -14575885 : -13615008;
         this.renderBackgroundButton(
            context,
            mouseX,
            mouseY,
            x,
            buttonY,
            buttonWidth,
            buttonHeight,
            "Click GUI " + (VoidCyanClient.clickGuiBgEnabled ? "ON" : "OFF"),
            clickGuiColor,
            textAlpha
         );
         this.renderBackgroundButton(
            context,
            mouseX,
            mouseY,
            x + buttonWidth + buttonSpacing,
            buttonY,
            buttonWidth,
            buttonHeight,
            "Edit GUI " + (VoidCyanClient.editGuiBgEnabled ? "ON" : "OFF"),
            editGuiColor,
            textAlpha
         );
         this.renderBackgroundButton(
            context, mouseX, mouseY, x, buttonY + buttonHeight + buttonSpacing, buttonWidth, buttonHeight, "Open Folder", -6543440, textAlpha
         );
         this.renderBackgroundButton(
            context,
            mouseX,
            mouseY,
            x + buttonWidth + buttonSpacing,
            buttonY + buttonHeight + buttonSpacing,
            buttonWidth,
            buttonHeight,
            "Refresh",
            -26624,
            textAlpha
         );
         this.renderBackgroundButton(
            context, mouseX, mouseY, x + (buttonWidth + buttonSpacing) * 2, buttonY + buttonHeight + buttonSpacing, buttonWidth, buttonHeight, "Editor", -10185235, textAlpha
         );
      }

      if (this.backgroundFiles.isEmpty()) {
         if (alpha > 0.5F) {
            float textAlpha = (alpha - 0.5F) * 2.0F;
            int textColor = (int)(textAlpha * 128.0F) << 24 | 8421504;
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No background files found"), x + width / 2, y + 80, textColor);
         }
      } else {
         int maxAvailableHeight = (GuiStyle.square() ? this.windowY + this.windowH : this.height) - y - 20;
         if (maxAvailableHeight < 150) {
            maxAvailableHeight = 150;
         }

         int listX = x + 20;
         int listY = y + 90;
         int listWidth = (width - 60) / 2;
         int listHeight = maxAvailableHeight - 90;
         int previewX = listX + listWidth;
         int previewWidth = width - listWidth - 60;
         int controlsTotalHeight = 90;
         int previewHeight = listHeight - controlsTotalHeight - 10;
         if (previewHeight < 50) {
            previewHeight = 50;
         }

         int controlsY = listY + previewHeight + 10;
         this.renderBackgroundFileList(context, mouseX, mouseY, listX, listY, listWidth, listHeight, alpha);
         this.renderBackgroundPreview(context, mouseX, mouseY, previewX, listY, previewWidth, previewHeight, alpha);
         this.renderBackgroundControls(context, mouseX, mouseY, previewX, controlsY, previewWidth, alpha);
      }
   }

   private void renderScreenshotVerticalList(DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, float alpha) {
      this.drawAnimatedCard(context, x, y, width, height, this.secondaryColor, 0.4F, alpha);
      if (alpha > 0.3F) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         this.drawGlowText(context, "Select Screenshot", x + 10, y + 10, this.primaryColor, textAlpha);
         int itemHeight = 35;
         int itemY = y + 40;
         int itemSpacing = 5;

         for (int i = 0; i < this.screenshots.size() && i < 10; i++) {
            ClickGuiScreen.Screenshot screenshot = this.screenshots.get(i);
            boolean isSelected = i == 0;
            if (itemY + itemHeight <= y + height - 10) {
               this.renderScreenshotListItem(context, mouseX, mouseY, x + 10, itemY, width - 20, itemHeight, screenshot, textAlpha, isSelected);
            }

            itemY += itemHeight + itemSpacing;
         }
      }
   }

   private void renderScreenshotListItem(
      DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, ClickGuiScreen.Screenshot screenshot, float alpha, boolean isSelected
   ) {
      boolean isHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
      int baseColor = isSelected ? this.primaryColor : (isHovered ? this.accentColor : this.secondaryColor);
      float intensity = isSelected ? 0.8F : (isHovered ? 0.6F : 0.3F);
      this.drawAnimatedCard(context, x, y, width, height, baseColor, intensity, alpha);
      if (alpha > 0.5F) {
         float textAlpha = (alpha - 0.5F) * 2.0F;
         int textColor = (int)(textAlpha * 255.0F) << 24 | 16777215;
         int thumbSize = height - 6;
         int thumbX = x + 3;
         int thumbY = y + 3;
         Identifier texture = this.loadScreenshotTexture(screenshot);
         if (texture != null) {
            try {
               context.drawTexture(
                  RenderPipelines.GUI_TEXTURED,
                  texture,
                  thumbX,
                  thumbY,
                  0.0F,
                  0.0F,
                  thumbSize,
                  thumbSize,
                  thumbSize,
                  thumbSize,
                  (int)(textAlpha * 255.0F) << 24 | 16777215
               );
            } catch (Exception var24) {
               context.fill(thumbX, thumbY, thumbX + thumbSize, thumbY + thumbSize, (int)(textAlpha * 120.0F) << 24 | 4210752);
               String icon = "IMG";
               int iconX = thumbX + (thumbSize - this.textRenderer.getWidth(icon)) / 2;
               int iconY = thumbY + (thumbSize - 9) / 2;
               context.drawTextWithShadow(this.textRenderer, Text.literal(icon), iconX, iconY, textColor);
            }
         } else {
            context.fill(thumbX, thumbY, thumbX + thumbSize, thumbY + thumbSize, (int)(textAlpha * 120.0F) << 24 | 4210752);
            String icon = "IMG";
            int iconX = thumbX + (thumbSize - this.textRenderer.getWidth(icon)) / 2;
            int iconY = thumbY + (thumbSize - 9) / 2;
            context.drawTextWithShadow(this.textRenderer, Text.literal(icon), iconX, iconY, textColor);
         }

         this.drawGlowingBorder(context, thumbX, thumbY, thumbSize, thumbSize, baseColor, textAlpha * 0.3F);
         String displayName = screenshot.name;
         int maxNameWidth = width - thumbSize - 15;
         if (this.textRenderer.getWidth(displayName) > maxNameWidth) {
            while (this.textRenderer.getWidth(displayName + "...") > maxNameWidth && displayName.length() > 1) {
               displayName = displayName.substring(0, displayName.length() - 1);
            }

            displayName = displayName + "...";
         }

         context.drawTextWithShadow(this.textRenderer, Text.literal(displayName), thumbX + thumbSize + 8, y + (height - 9) / 2, textColor);
      }
   }

   private void renderScreenshotPreviewPanel(
      DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, ClickGuiScreen.Screenshot screenshot, float alpha
   ) {
      this.drawAnimatedCard(context, x, y, width, height, this.primaryColor, 0.6F, alpha);
      if (alpha > 0.3F && screenshot != null) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         this.drawGlowText(context, "Preview", x + 10, y + 10, this.primaryColor, textAlpha);
         int previewAreaX = x + 10;
         int previewAreaY = y + 35;
         int previewAreaWidth = width - 20;
         int previewAreaHeight = GuiStyle.square() ? height - 74 : height - 100;
         Identifier textureId = this.loadScreenshotTexture(screenshot);
         if (textureId != null) {
            try {
               context.fill(previewAreaX, previewAreaY, previewAreaX + previewAreaWidth, previewAreaY + previewAreaHeight, (int)(textAlpha * 255.0F) << 24 | 0);
               int[] dimensions = this.getScreenshotDimensions(screenshot);
               int imageWidth = dimensions[0];
               int imageHeight = dimensions[1];
               if (imageWidth > 0 && imageHeight > 0) {
                  int imageMargin = GuiStyle.square() ? 3 : 10;
                  int maxImageWidth = previewAreaWidth - imageMargin * 2;
                  int maxImageHeight = previewAreaHeight - imageMargin * 2;
                  float aspectRatio = (float)imageWidth / imageHeight;
                  int displayWidth = maxImageWidth;
                  int displayHeight = (int)(maxImageWidth / aspectRatio);
                  if (displayHeight > maxImageHeight) {
                     displayHeight = maxImageHeight;
                     displayWidth = (int)(maxImageHeight * aspectRatio);
                  }

                  int drawX = previewAreaX + (previewAreaWidth - displayWidth) / 2;
                  int drawY = previewAreaY + (previewAreaHeight - displayHeight) / 2;
                  context.drawTexturedQuad(textureId, drawX, drawY, drawX + displayWidth, drawY + displayHeight, 0.0F, 1.0F, 0.0F, 1.0F);
                  this.drawGlowingBorder(context, drawX - 1, drawY - 1, displayWidth + 2, displayHeight + 2, this.primaryColor, textAlpha * 0.2F);
               }
            } catch (Exception var32) {
               this.renderFallbackPreview(context, previewAreaX, previewAreaY, previewAreaWidth, previewAreaHeight, screenshot, textAlpha);
            }
         } else {
            this.renderFallbackPreview(context, previewAreaX, previewAreaY, previewAreaWidth, previewAreaHeight, screenshot, textAlpha);
         }

         this.drawGlowingBorder(context, previewAreaX, previewAreaY, previewAreaWidth, previewAreaHeight, this.secondaryColor, textAlpha * 0.5F);
         String fileInfo = screenshot.file.getName();
         long fileSize = screenshot.fileSize();
         String sizeInfo = String.format(" (%.1f KB)", fileSize / 1024.0);
         String fullInfo = fileInfo + sizeInfo;
         int infoColor = (int)(textAlpha * 180.0F) << 24 | 13421772;
         int infoX = previewAreaX + 10;
         int maxWidth = previewAreaWidth - 20;
         if (this.textRenderer.getWidth(fullInfo) > maxWidth) {
            if (this.textRenderer.getWidth(fileInfo) > maxWidth) {
               List<String> wrappedLines = new ArrayList<>();
               String[] words = fileInfo.split("(?<=[-_.])|(?=[-_.])");
               StringBuilder currentLine = new StringBuilder();

               for (String word : words) {
                  String testLine = currentLine + word;
                  if (this.textRenderer.getWidth(testLine) <= maxWidth) {
                     currentLine.append(word);
                  } else if (currentLine.length() > 0) {
                     wrappedLines.add(currentLine.toString());
                     currentLine = new StringBuilder(word);
                  } else {
                     wrappedLines.add(word);
                  }
               }

               if (currentLine.length() > 0) {
                  wrappedLines.add(currentLine.toString());
               }

               int lineY = y + height - 25 - (wrappedLines.size() - 1) * 10;

               for (String line : wrappedLines) {
                  context.drawTextWithShadow(this.textRenderer, Text.literal(line), infoX, lineY, infoColor);
                  lineY += 10;
               }

               context.drawTextWithShadow(this.textRenderer, Text.literal(sizeInfo), infoX, lineY, infoColor);
            } else {
               context.drawTextWithShadow(this.textRenderer, Text.literal(fileInfo), infoX, y + height - 25, infoColor);
               context.drawTextWithShadow(this.textRenderer, Text.literal(sizeInfo), infoX, y + height - 15, infoColor);
            }
         } else {
            context.drawTextWithShadow(this.textRenderer, Text.literal(fullInfo), infoX, y + height - 25, infoColor);
         }
      } else if (alpha > 0.3F) {
         float textAlphax = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         int textColor = (int)(textAlphax * 128.0F) << 24 | 8421504;
         String noSelection = "Select a screenshot to preview";
         int noSelectionX = x + (width - this.textRenderer.getWidth(noSelection)) / 2;
         int noSelectionY = y + (height - 9) / 2;
         context.drawTextWithShadow(this.textRenderer, Text.literal(noSelection), noSelectionX, noSelectionY, textColor);
      }
   }

   private void renderFallbackPreview(DrawContext context, int x, int y, int width, int height, ClickGuiScreen.Screenshot screenshot, float alpha) {
      int checkerSize = 16;

      for (int checkY = 0; checkY < height; checkY += checkerSize) {
         for (int checkX = 0; checkX < width; checkX += checkerSize) {
            boolean isEvenSquare = (checkX / checkerSize + checkY / checkerSize) % 2 == 0;
            int checkerColor = isEvenSquare ? (int)(alpha * 60.0F) << 24 | 2763306 : (int)(alpha * 80.0F) << 24 | 3815994;
            int squareWidth = Math.min(checkerSize, width - checkX);
            int squareHeight = Math.min(checkerSize, height - checkY);
            context.fill(x + checkX, y + checkY, x + checkX + squareWidth, y + checkY + squareHeight, checkerColor);
         }
      }

      int frameThickness = 3;
      int innerX = x + 25;
      int innerY = y + 25;
      int innerWidth = width - 50;
      int innerHeight = height - 50;
      if (innerWidth > 0 && innerHeight > 0) {
         context.fill(x + 20, y + 20, x + width - 20, y + 20 + frameThickness, (int)(alpha * 255.0F) << 24 | this.primaryColor);
         context.fill(x + 20, y + height - 20 - frameThickness, x + width - 20, y + height - 20, (int)(alpha * 255.0F) << 24 | this.primaryColor);
         context.fill(x + 20, y + 20, x + 20 + frameThickness, y + height - 20, (int)(alpha * 255.0F) << 24 | this.primaryColor);
         context.fill(x + width - 20 - frameThickness, y + 20, x + width - 20, y + height - 20, (int)(alpha * 255.0F) << 24 | this.primaryColor);
         int topColor = (int)(alpha * 180.0F) << 24 | 4886754;
         int bottomColor = (int)(alpha * 180.0F) << 24 | 2906784;

         for (int i = 0; i < innerHeight; i++) {
            float gradientRatio = (float)i / innerHeight;
            int currentColor = this.lerpColor(topColor, bottomColor, gradientRatio);
            context.fill(innerX, innerY + i, innerX + innerWidth, innerY + i + 1, currentColor);
         }

         int textColor = (int)(alpha * 255.0F) << 24 | 16777215;
         String imageText = " Could not load image";
         int imageTextX = innerX + (innerWidth - this.textRenderer.getWidth(imageText)) / 2;
         int imageTextY = innerY + (innerHeight - 9) / 2 - 10;
         context.drawTextWithShadow(this.textRenderer, Text.literal(imageText), imageTextX, imageTextY, textColor);
         String filename = screenshot.name;
         int filenameX = innerX + (innerWidth - this.textRenderer.getWidth(filename)) / 2;
         context.drawTextWithShadow(this.textRenderer, Text.literal(filename), filenameX, imageTextY + 20, textColor);
      }
   }

   private int lerpColor(int color1, int color2, float ratio) {
      int a1 = color1 >>> 24 & 0xFF;
      int r1 = color1 >>> 16 & 0xFF;
      int g1 = color1 >>> 8 & 0xFF;
      int b1 = color1 & 0xFF;
      int a2 = color2 >>> 24 & 0xFF;
      int r2 = color2 >>> 16 & 0xFF;
      int g2 = color2 >>> 8 & 0xFF;
      int b2 = color2 & 0xFF;
      int a = (int)(a1 + (a2 - a1) * ratio);
      int r = (int)(r1 + (r2 - r1) * ratio);
      int g = (int)(g1 + (g2 - g1) * ratio);
      int b = (int)(b1 + (b2 - b1) * ratio);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private ClickGuiScreen.Screenshot getSelectedScreenshot() {
      return this.screenshots.isEmpty() ? null : this.screenshots.get(0);
   }

   private Identifier loadScreenshotTexture(ClickGuiScreen.Screenshot screenshot) {
      if (this.screenshotTextures.containsKey(screenshot.name)) {
         return this.screenshotTextures.get(screenshot.name);
      } else {
         try {
            File imageFile = screenshot.file;
            if (imageFile.exists() && (imageFile.getName().endsWith(".png") || imageFile.getName().endsWith(".jpg"))) {
               FileInputStream fis = new FileInputStream(imageFile);
               NativeImage nativeImage = NativeImage.read(fis);
               // Previews only: keep at most 960px wide (a full 1080p/4K screenshot was 8-33MB of memory each)
               fis.close();
               nativeImage = downscaleForPreview(nativeImage, 960);
               int width = nativeImage.getWidth();
               int height = nativeImage.getHeight();
               this.screenshotDimensions.put(screenshot.name, width << 16 | height);
               NativeImageBackedTexture texture = new NativeImageBackedTexture(null, nativeImage);
               Identifier textureId = Identifier.of("voidcyan", "screenshot_" + screenshot.name.hashCode());
               this.client.getTextureManager().registerTexture(textureId, texture);
               this.screenshotTextures.put(screenshot.name, textureId);
               return textureId;
            }
         } catch (Exception var9) {
            System.err.println("Failed to load screenshot: " + screenshot.name + " - " + var9.getMessage());
         }

         // Remember the failure so the file isn't re-read every frame.
         this.screenshotTextures.put(screenshot.name, null);
         return null;
      }
   }

   private int[] getScreenshotDimensions(ClickGuiScreen.Screenshot screenshot) {
      if (this.screenshotDimensions.containsKey(screenshot.name)) {
         int packed = this.screenshotDimensions.get(screenshot.name);
         return new int[]{packed >> 16, packed & 65535};
      } else {
         return new int[]{0, 0};
      }
   }

   private void renderScreenshotSearchBar(
      DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, ClickGuiScreen.Screenshot screenshot, float alpha
   ) {
      if (!(alpha <= 0.3F) && screenshot != null) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         boolean isHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
         boolean isFocused = this.isScreenshotSearchFocused;
         float intensity = isFocused ? 1.0F : (isHovered ? 0.8F : 0.4F);
         int borderColor = isFocused ? this.accentColor : this.primaryColor;
         this.drawAnimatedCard(context, x, y, width, height, borderColor, intensity, textAlpha);
         if (textAlpha > 0.5F) {
            float searchTextAlpha = (textAlpha - 0.5F) * 2.0F;
            int textColor = (int)(searchTextAlpha * 255.0F) << 24 | (this.screenshotSearchInput.isEmpty() && !isFocused ? 8421504 : 16777215);
            String displayText;
            if (isFocused && this.screenshotSearchInput.isEmpty()) {
               displayText = "Enter new name...";
            } else if (this.screenshotSearchInput.isEmpty()) {
               displayText = screenshot.editableName;
            } else {
               displayText = this.screenshotSearchInput;
            }

            context.drawTextWithShadow(this.textRenderer, Text.literal(displayText), x + 12, y + (height - 9) / 2, textColor);
            if (isFocused) {
            }

            if (isFocused || !this.screenshotSearchInput.isEmpty()) {
               int extColor = (int)(searchTextAlpha * 180.0F) << 24 | 8421504;
               String currentText = this.screenshotSearchInput.isEmpty() ? "" : this.screenshotSearchInput;
               context.drawTextWithShadow(
                  this.textRenderer, Text.literal(".png"), x + 12 + this.textRenderer.getWidth(currentText) + 5, y + (height - 9) / 2, extColor
               );
            }
         }
      }
   }

   private void renderScreenshotDeleteButton(
      DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, ClickGuiScreen.Screenshot screenshot, float alpha
   ) {
      if (!(alpha <= 0.3F) && screenshot != null) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         boolean isHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
         float intensity = isHovered ? 1.0F : 0.7F;
         float scale = isHovered ? 1.02F : 1.0F;
         int deleteColor = -48060;
         int scaledWidth = (int)(width * scale);
         int scaledHeight = (int)(height * scale);
         int offsetX = (width - scaledWidth) / 2;
         int offsetY = (height - scaledHeight) / 2;
         this.drawAnimatedCard(context, x + offsetX, y + offsetY, scaledWidth, scaledHeight, deleteColor, intensity, textAlpha);
         if (textAlpha > 0.5F) {
            float buttonTextAlpha = (textAlpha - 0.5F) * 2.0F;
            int textColor = (int)(buttonTextAlpha * 255.0F) << 24 | 16777215;
            String deleteText = "Delete";
            int textX = x + (width - this.textRenderer.getWidth(deleteText)) / 2;
            int textY = y + (height - 9) / 2;
            context.drawTextWithShadow(this.textRenderer, Text.literal(deleteText), textX, textY, textColor);
         }

         if (isHovered) {
            this.drawGlowingBorder(context, x + offsetX - 2, y + offsetY - 2, scaledWidth + 4, scaledHeight + 4, deleteColor, textAlpha * 0.8F);
         }
      }
   }

   private void renderBackgroundFileList(DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, float alpha) {
      this.drawAnimatedCard(context, x, y, width, height, this.secondaryColor, 0.4F, alpha);
      if (alpha > 0.3F) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         this.drawGlowText(context, "Background Files", x + 10, y + 10, this.primaryColor, textAlpha);
         int itemHeight = 25;
         int itemY = y + 40;
         int itemSpacing = 2;

         for (int i = 0; i < this.backgroundFiles.size() && i < 15; i++) {
            ClickGuiScreen.BackgroundFile bgFile = this.backgroundFiles.get(i);
            boolean isSelected = i == this.selectedBackgroundIndex;
            if (itemY + itemHeight <= y + height - 10) {
               this.renderBackgroundFileItem(context, mouseX, mouseY, x + 10, itemY, width - 20, itemHeight, bgFile, textAlpha, isSelected, i);
            }

            itemY += itemHeight + itemSpacing;
         }
      }
   }

   private void renderBackgroundFileItem(
      DrawContext context,
      int mouseX,
      int mouseY,
      int x,
      int y,
      int width,
      int height,
      ClickGuiScreen.BackgroundFile bgFile,
      float alpha,
      boolean isSelected,
      int index
   ) {
      boolean isHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
      int baseColor = isSelected ? this.primaryColor : (isHovered ? this.accentColor : this.secondaryColor);
      float intensity = isSelected ? 0.8F : (isHovered ? 0.6F : 0.2F);
      this.drawAnimatedCard(context, x, y, width, height, baseColor, intensity, alpha);
      if (alpha > 0.5F) {
         float textAlpha = (alpha - 0.5F) * 2.0F;
         int textColor = (int)(textAlpha * 255.0F) << 24 | 16777215;
         context.drawTextWithShadow(this.textRenderer, Text.literal("name: " + bgFile.displayName), x + 8, y + 4, textColor);
         String sizeText = bgFile.size < 1048576L ? String.format("%.1f KB", bgFile.size / 1024.0) : String.format("%.1f MB", bgFile.size / 1048576.0);
         context.drawTextWithShadow(this.textRenderer, Text.literal("size: " + sizeText), x + 8, y + 14, -1426063361);
         if (isSelected) {
            context.fill(x + width - 8, y + height / 2 - 2, x + width - 3, y + height / 2 + 2, textColor);
         }
      }
   }

   private Identifier getOrLoadBackgroundTexture(ClickGuiScreen.BackgroundFile bg) {
      if (this.backgroundTextures.containsKey(bg.name)) {
         return this.backgroundTextures.get(bg.name);
      } else if (AnimatedTexture.isAnimated(bg.name)) {
         return null;
      } else {
         try {
            File imageFile = bg.file;
            if (!imageFile.exists()) {
               this.backgroundTextures.put(bg.name, null);
               return null;
            } else {
               NativeImage nativeImage;
               try {
                  FileInputStream fis = new FileInputStream(imageFile);
                  nativeImage = NativeImage.read(fis);
                  fis.close();
               } catch (Exception var8) {
                  BufferedImage bimg = ImageIO.read(imageFile);
                  if (bimg == null) {
                     this.backgroundTextures.put(bg.name, null);
                     return null;
                  }

                  ByteArrayOutputStream baos = new ByteArrayOutputStream();
                  ImageIO.write(bimg, "png", baos);
                  byte[] bytes = baos.toByteArray();
                  nativeImage = NativeImage.read(new ByteArrayInputStream(bytes));
               }

               // Previews only: keep at most 960px wide (a full 1080p/4K image was 8-33MB of memory each)
               nativeImage = downscaleForPreview(nativeImage, 960);
               int width = nativeImage.getWidth();
               int height = nativeImage.getHeight();
               this.backgroundDimensions.put(bg.name, width << 16 | height);
               NativeImageBackedTexture texture = new NativeImageBackedTexture(null, nativeImage);
               Identifier textureId = Identifier.of("voidcyan", "bg_preview_" + Math.abs(bg.name.hashCode()));
               this.client.getTextureManager().registerTexture(textureId, texture);
               this.backgroundTextures.put(bg.name, textureId);
               this.backgroundTextureObjects.put(bg.name, texture);
               return textureId;
            }
         } catch (Exception var9) {
            System.err.println("[VoidCyan] Error loading background preview: " + var9.getMessage());
            this.backgroundTextures.put(bg.name, null);
            return null;
         }
      }
   }

   private void renderBackgroundPreview(DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, float alpha) {
      this.drawAnimatedCard(context, x, y, width, height, this.primaryColor, 0.6F, alpha);
      if (alpha > 0.3F) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         this.drawGlowText(context, "Background Preview", x + 10, y + 10, this.primaryColor, textAlpha);
         int previewAreaX = x + 10;
         int previewAreaY = y + 35;
         int previewAreaWidth = width - 20;
         int previewAreaHeight = height - 50;
         context.fill(previewAreaX, previewAreaY, previewAreaX + previewAreaWidth, previewAreaY + previewAreaHeight, (int)(textAlpha * 200.0F) << 24 | 1118481);
         if (this.selectedBackgroundIndex >= 0 && this.selectedBackgroundIndex < this.backgroundFiles.size()) {
            ClickGuiScreen.BackgroundFile selected = this.backgroundFiles.get(this.selectedBackgroundIndex);
            if (AnimatedTexture.isAnimated(selected.name)) {
               AnimatedTexture animTex = this.previewAnimatedTextures.get(selected.name);
               if (animTex == null) {
                  animTex = new AnimatedTexture(selected.file.getAbsolutePath(), "voidcyan", "preview_" + selected.name.replaceAll("[^a-zA-Z0-9_]", "_"));
                  this.previewAnimatedTextures.put(selected.name, animTex);
               }

               Identifier previewTexId = animTex.updateAndGetId();
               if (previewTexId != null) {
                  context.drawTexturedQuad(
                     previewTexId, previewAreaX, previewAreaY, previewAreaX + previewAreaWidth, previewAreaY + previewAreaHeight, 0.0F, 1.0F, 0.0F, 1.0F
                  );
               } else if (textAlpha > 0.5F) {
                  String msg = animTex.failed() ? "Can't play this file (use an H.264 MP4 or a GIF)" : "Loading...";
                  int msgX = previewAreaX + (previewAreaWidth - this.textRenderer.getWidth(msg)) / 2;
                  int msgY = previewAreaY + previewAreaHeight / 2 - 5;
                  context.drawTextWithShadow(this.textRenderer, Text.literal(msg), msgX, msgY, (int)(textAlpha * 180.0F) << 24 | 8421504);
               }
            } else {
               Identifier textureId = this.getOrLoadBackgroundTexture(selected);
               if (textureId != null) {
                  int packed = this.backgroundDimensions.getOrDefault(selected.name, previewAreaWidth << 16 | previewAreaHeight);
                  int imageWidth = packed >> 16 & 65535;
                  int imageHeight = packed & 65535;
                  if (imageWidth > 0 && imageHeight > 0) {
                     float aspectRatio = (float)imageWidth / imageHeight;
                     int displayWidth = previewAreaWidth;
                     int displayHeight = (int)(previewAreaWidth / aspectRatio);
                     if (displayHeight > previewAreaHeight) {
                        displayHeight = previewAreaHeight;
                        displayWidth = (int)(previewAreaHeight * aspectRatio);
                     }

                     int drawX = previewAreaX + (previewAreaWidth - displayWidth) / 2;
                     int drawY = previewAreaY + (previewAreaHeight - displayHeight) / 2;
                     context.drawTexturedQuad(textureId, drawX, drawY, drawX + displayWidth, drawY + displayHeight, 0.0F, 1.0F, 0.0F, 1.0F);
                     this.drawGlowingBorder(context, drawX - 1, drawY - 1, displayWidth + 2, displayHeight + 2, this.primaryColor, textAlpha * 0.4F);
                  }
               } else if (textAlpha > 0.5F) {
                  String msg = "Loading preview...";
                  int msgX = previewAreaX + (previewAreaWidth - this.textRenderer.getWidth(msg)) / 2;
                  int msgY = previewAreaY + previewAreaHeight / 2 - 5;
                  context.drawTextWithShadow(this.textRenderer, Text.literal(msg), msgX, msgY, (int)(textAlpha * 180.0F) << 24 | 8421504);
               }
            }
         } else if (textAlpha > 0.5F) {
            String msg = "Select a background from the list";
            int msgX = previewAreaX + (previewAreaWidth - this.textRenderer.getWidth(msg)) / 2;
            int msgY = previewAreaY + previewAreaHeight / 2 - 5;
            context.drawTextWithShadow(this.textRenderer, Text.literal(msg), msgX, msgY, (int)(textAlpha * 180.0F) << 24 | 8421504);
         }

         this.drawGlowingBorder(context, previewAreaX, previewAreaY, previewAreaWidth, previewAreaHeight, this.secondaryColor, textAlpha * 0.5F);
      }
   }

   private void renderBackgroundControls(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (!(alpha <= 0.3F)) {
         float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
         this.renderOpacitySlider(context, mouseX, mouseY, x, y, width, textAlpha);
         int setBgY = y + 40;
         this.renderBackgroundButton(context, mouseX, mouseY, x, setBgY, width, 35, "Set as Background", this.primaryColor, textAlpha);
      }
   }

   private void renderOpacitySlider(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (!(alpha <= 0.0F)) {
         boolean isHovered = mouseX >= x + 80 && mouseX <= x + width && mouseY >= y && mouseY <= y + 25;
         int textColor = (int)(alpha * 255.0F) << 24 | 16777215;
         context.drawTextWithShadow(this.textRenderer, Text.literal("Transparency"), x, y + 8, textColor);
         int trackX = x + 80;
         int trackY = y + 10;
         int trackWidth = width - 80 - 50;
         int trackHeight = 8;
         context.fill(trackX, trackY, trackX + trackWidth, trackY + trackHeight, (int)(alpha * 100.0F) << 24 | 4210752);
         int fillWidth = (int)(trackWidth * (1.0F - this.backgroundOpacity));
         context.fill(trackX, trackY + 1, trackX + fillWidth, trackY + trackHeight - 1, (int)(alpha * 255.0F) << 24 | this.primaryColor & 16777215);
         int handleX = trackX + fillWidth - 4;
         int handleSize = 12;
         float handleScale = isHovered ? 1.2F : 1.0F;
         int scaledSize = (int)(handleSize * handleScale);
         context.fill(handleX, trackY - 2, handleX + scaledSize, trackY + trackHeight + 2, (int)(alpha * 255.0F) << 24 | 16777215);
         context.drawTextWithShadow(
            this.textRenderer, Text.literal(String.format("%.0f%%", (1.0F - this.backgroundOpacity) * 100.0F)), trackX + trackWidth + 10, y + 8, textColor
         );
      }
   }

   private void renderBackgroundButton(DrawContext context, int mouseX, int mouseY, int x, int y, int width, int height, String text, int color, float alpha) {
      boolean isHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
      float intensity = isHovered ? 1.0F : 0.7F;
      float scale = isHovered ? 1.02F : 1.0F;
      int scaledWidth = (int)(width * scale);
      int scaledHeight = (int)(height * scale);
      int offsetX = (width - scaledWidth) / 2;
      int offsetY = (height - scaledHeight) / 2;
      this.drawAnimatedCard(context, x + offsetX, y + offsetY, scaledWidth, scaledHeight, color, intensity, alpha);
      if (alpha > 0.5F) {
         float textAlpha = (alpha - 0.5F) * 2.0F;
         int textColor = (int)(textAlpha * 255.0F) << 24 | 16777215;
         int textX = x + (width - this.textRenderer.getWidth(text)) / 2;
         int textY = y + (height - 9) / 2;
         context.drawTextWithShadow(this.textRenderer, Text.literal(text), textX, textY, textColor);
      }

      if (isHovered) {
         this.drawGlowingBorder(context, x + offsetX - 1, y + offsetY - 1, scaledWidth + 2, scaledHeight + 2, color, alpha * 0.8F);
      }
   }

   private static final String[] VIS_TITLES = {"Container Search Bar", "Recipe Book On Right"};
   private static final String[] VIS_DESCS = {"Search bar above containers", "Crafting recipes on the right side"};

   private static final String[] OPT_TITLES = {
      "Optimize Items", "Optimize Chests", "Optimize Signs", "Optimize Players", "Sound Spam", "Pistons", "Chest Lids",
      "TNT", "XP Orbs", "Falling Blocks", "Fireworks", "Item Frames", "Entity Shadows", "Don't Unload My Chunks", "Glass Blocks View"
   };
   private static final String[] OPT_DESCS = {
      "Hide dropped items behind walls", "Hide chests hidden by solid blocks", "No sign text past distance", "Hide players behind walls",
      "Max 3 of a sound per source every 10s", "Don't render pistons while they move", "Chests don't play the opening animation",
      "Hide activated TNT", "Hide XP orbs", "Hide falling sand, gravel and powder", "Hide firework rockets and bursts",
      "Hide item frames past 16 blocks", "No shadows under entities", "Keep chunks, saved per server and dimension",
      "Things behind glass count as hidden (off = see through glass)"
   };

   private static boolean optValue(int i) {
      return switch (i) {
         case 0 -> OptimizeManager.optimizeItems;
         case 1 -> OptimizeManager.optimizeChests;
         case 2 -> OptimizeManager.optimizeSigns;
         case 3 -> OptimizeManager.optimizePlayers;
         case 4 -> OptimizeManager.optimizeSoundSpam;
         case 5 -> OptimizeManager.optimizePistons;
         case 6 -> OptimizeManager.optimizeChestLids;
         case 7 -> OptimizeManager.optimizeTnt;
         case 8 -> OptimizeManager.optimizeXpOrbs;
         case 9 -> OptimizeManager.optimizeFallingBlocks;
         case 10 -> OptimizeManager.optimizeFireworks;
         case 11 -> OptimizeManager.optimizeItemFrames;
         case 12 -> OptimizeManager.optimizeShadows;
         case 13 -> OptimizeManager.optimizePersistentChunks;
         default -> OptimizeManager.glassBlocksView;
      };
   }

   private static void optToggle(int i) {
      switch (i) {
         case 0 -> OptimizeManager.optimizeItems = !OptimizeManager.optimizeItems;
         case 1 -> OptimizeManager.optimizeChests = !OptimizeManager.optimizeChests;
         case 2 -> OptimizeManager.optimizeSigns = !OptimizeManager.optimizeSigns;
         case 3 -> OptimizeManager.optimizePlayers = !OptimizeManager.optimizePlayers;
         case 4 -> OptimizeManager.optimizeSoundSpam = !OptimizeManager.optimizeSoundSpam;
         case 5 -> OptimizeManager.optimizePistons = !OptimizeManager.optimizePistons;
         case 6 -> OptimizeManager.optimizeChestLids = !OptimizeManager.optimizeChestLids;
         case 7 -> OptimizeManager.optimizeTnt = !OptimizeManager.optimizeTnt;
         case 8 -> OptimizeManager.optimizeXpOrbs = !OptimizeManager.optimizeXpOrbs;
         case 9 -> OptimizeManager.optimizeFallingBlocks = !OptimizeManager.optimizeFallingBlocks;
         case 10 -> OptimizeManager.optimizeFireworks = !OptimizeManager.optimizeFireworks;
         case 11 -> OptimizeManager.optimizeItemFrames = !OptimizeManager.optimizeItemFrames;
         case 12 -> OptimizeManager.optimizeShadows = !OptimizeManager.optimizeShadows;
         case 14 -> OptimizeManager.glassBlocksView = !OptimizeManager.glassBlocksView;
         default -> {
            OptimizeManager.optimizePersistentChunks = !OptimizeManager.optimizePersistentChunks;
            com.voidcyan.client.module.PersistentChunks.onToggle();
         }
      }
   }

   /** Highest HUD FPS limit. */
   private static final int HUD_FPS_MAX = 360;

   /**
    * Slider position (0..1) to a HUD FPS limit: 0 at the far left means Off, then 1 to 360. The scale is squared so the
    * low numbers get most of the slider and every one of them can be picked.
    */
   private static int hudFpsFromSlider(double norm) {
      double n = Math.max(0.0, Math.min(1.0, norm));
      if (n < 0.01) return 0;
      return Math.max(1, Math.min(HUD_FPS_MAX, (int)Math.round(n * n * HUD_FPS_MAX)));
   }

   /** Where a HUD FPS limit sits on its slider (the inverse of hudFpsFromSlider). */
   private static double hudFpsToSlider(int fps) {
      return fps <= 0 ? 0.0 : Math.sqrt(Math.min(fps, HUD_FPS_MAX) / (double)HUD_FPS_MAX);
   }

   private boolean listeningForEditGuiKey = false;
   private CosmeticsPanel cosmetics;
   private FriendsPanel friendsTab;

   FriendsPanel friendsPanel() {
      if (this.friendsTab == null) this.friendsTab = new FriendsPanel();
      return this.friendsTab;
   }

   private CosmeticsPanel cosmeticsPanel() {
      if (this.cosmetics == null) {
         this.cosmetics = new CosmeticsPanel(new CosmeticsPanel.Host() {
            @Override
            public void openColor(String title, int rgb, java.util.function.IntConsumer apply) {
               ClickGuiScreen.this.clearTextFocus();
               ClickGuiScreen.this.colorModal = new ColorPickerModal(ClickGuiScreen.this.windowX + ClickGuiScreen.this.windowW / 2,
                  ClickGuiScreen.this.windowY + ClickGuiScreen.this.windowH / 2, 0xFF000000 | rgb, title, "Cosmetics", apply::accept);
            }

            @Override
            public boolean setModuleEnabled(String module, boolean on, boolean current) {
               for (ClickGuiScreen.ModuleInfo m : ClickGuiScreen.this.modules) {
                  if (m.name.equals(module)) {
                     if (current != on) m.toggle.run();
                     m.enabled = on;
                     return true;
                  }
               }
               return false;
            }

            @Override
            public Screen screen() {
               return ClickGuiScreen.this;
            }
         });
      }
      return this.cosmetics;
   }


   private void renderAnimatedConfigTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.drawGlowText(context, "Config", x, y, this.primaryColor, alpha);
      int cardY = y + 40;
      int cardWidth = Math.min(320, width - 20);
      List<String> namedConfigs = VoidCyanClient.getNamedConfigNames();
      int shownConfigs = Math.min(6, namedConfigs.size());
      int cardHeight = 108 + shownConfigs * 29;
      this.drawAnimatedCard(context, x, cardY, cardWidth, cardHeight, this.primaryColor, 0.6F, alpha);
      if (!(alpha < 0.3F)) {
         int textColor = (int)(alpha * 255.0F) << 24 | 16777215;
         int subduedTextColor = (int)(alpha * 255.0F) << 24 | 11184810;
         context.drawTextWithShadow(this.textRenderer, Text.literal("Named Configs"), x + 12, cardY + 12, textColor);
         context.drawTextWithShadow(this.textRenderer, Text.literal("Type a name, then save or load any preset."), x + 12, cardY + 25, subduedTextColor);
         int buttonX = x + 12;
         int fieldY = cardY + 42;
         int fieldWidth = 178;
         boolean fieldHovered = mouseX >= buttonX && mouseX <= buttonX + fieldWidth && mouseY >= fieldY && mouseY <= fieldY + 25;
         this.drawAnimatedCard(
            context,
            buttonX,
            fieldY,
            fieldWidth,
            25,
            this.isConfigNameFocused ? this.accentColor : this.primaryColor,
            this.isConfigNameFocused ? 1.0F : (fieldHovered ? 0.85F : 0.55F),
            alpha
         );
         String fieldText = this.configNameInput.isEmpty() && !this.isConfigNameFocused ? "Config name..." : this.configNameInput;
         int fieldColor = this.configNameInput.isEmpty() && !this.isConfigNameFocused ? subduedTextColor : textColor;
         context.drawTextWithShadow(this.textRenderer, Text.literal(fieldText), buttonX + 8, fieldY + 8, fieldColor);
         if (this.isConfigNameFocused && System.currentTimeMillis() % 1000L < 500L) {
            int cursorX = buttonX + 8 + this.textRenderer.getWidth(this.configNameInput.substring(0, Math.min(this.textCursor, this.configNameInput.length())));
            context.fill(cursorX, fieldY + 6, cursorX + 1, fieldY + 19, textColor);
         }

         int saveX = buttonX + fieldWidth + 8;
         int buttonWidth = cardWidth - (saveX - x) - 12;
         int buttonHeight = 25;
         boolean hovered = mouseX >= saveX && mouseX <= saveX + buttonWidth && mouseY >= fieldY && mouseY <= fieldY + buttonHeight;
         this.drawAnimatedCard(
            context, saveX, fieldY, buttonWidth, buttonHeight, hovered ? this.primaryColor : this.secondaryColor, hovered ? 1.0F : 0.7F, alpha
         );
         context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Save"), saveX + buttonWidth / 2, fieldY + 8, -1);
         context.drawTextWithShadow(this.textRenderer, Text.literal("Saved configs"), x + 12, cardY + 77, textColor);
         if (namedConfigs.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, Text.literal("No saved configs yet."), x + 12, cardY + 91, subduedTextColor);
         }

         for (int i = 0; i < shownConfigs; i++) {
            String name = namedConfigs.get(i);
            int rowY = cardY + 91 + i * 29;
            context.drawTextWithShadow(this.textRenderer, Text.literal(name), x + 14, rowY + 8, textColor);
            int loadX = x + cardWidth - 148;
            boolean loadHovered = mouseX >= loadX && mouseX <= loadX + 60 && mouseY >= rowY && mouseY <= rowY + 23;
            this.drawAnimatedCard(context, loadX, rowY, 60, 23, loadHovered ? this.primaryColor : this.secondaryColor, loadHovered ? 1.0F : 0.65F, alpha);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Load"), loadX + 30, rowY + 7, -1);
            int delX = loadX + 66;
            boolean delHovered = mouseX >= delX && mouseX <= delX + 60 && mouseY >= rowY && mouseY <= rowY + 23;
            this.drawAnimatedCard(context, delX, rowY, 60, 23, delHovered ? -6741470 : -12316399, delHovered ? 1.0F : 0.65F, alpha);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Delete"), delX + 30, rowY + 7, -21846);
         }

         if (!this.namedConfigStatus.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, Text.literal(this.namedConfigStatus), x + 12, cardY + cardHeight - 12, subduedTextColor);
         }
      }
   }

   private void renderFloatingParticles(DrawContext context) {
      if (this.showParticles) {
         long time = System.currentTimeMillis();

         for (int i = 0; i < 20; i++) {
            float offsetTime = (float)((time + i * 1000) % 15000L);
            float progress = offsetTime / 15000.0F;
            int x = (int)(Math.sin(progress * Math.PI * 2.0 + i) * 100.0 + this.width / 2);
            int y = (int)(Math.cos(progress * Math.PI * 1.5 + i * 0.7) * 50.0 + this.height / 2);
            float alpha = (float)(Math.sin(progress * Math.PI * 4.0) * 0.3 + 0.4);
            int particleAlpha = (int)(alpha * 100.0F);
            if (x >= 0 && x < this.width && y >= 0 && y < this.height) {
               int size = (int)(3.0 + Math.sin(progress * Math.PI * 6.0 + i) * 1.0);
               context.fill(x, y, x + size, y + size, particleAlpha << 24 | this.primaryColor & 16777215);
            }
         }
      }
   }

   private int getMaxScrollOffset() {
      int visibleHeight = this.height - 120;
      if (this.currentTab == 8) {
         // The wardrobe scrolls its own item grid.
         return 0;
      } else if (this.currentTab == 3) {
         return Math.max(0, this.optContentH - (this.windowH - 70));
      } else if (this.currentTab == 6) {
         int rowCount = 19;
         int rowHeight = 22;
         int headerHeight = 50;
         int resetButtonHeight = 40;
         int streaksSectionHeight = 60;
         int totalStreaksHeight = 0;
         List<StreakManager.Streak> streaks = StreakManager.streaks;
         if (!streaks.isEmpty()) {
            int streakCardGap = 12;

            for (StreakManager.Streak streak : streaks) {
               boolean isExpanded = this.expandedStreaks.contains(streak.streakNumber);
               int cardHeight = isExpanded ? 280 : 55;
               totalStreaksHeight += cardHeight + streakCardGap;
            }
         } else {
            totalStreaksHeight = 50;
         }

         int totalHeight = headerHeight + rowCount * rowHeight + resetButtonHeight + streaksSectionHeight + totalStreaksHeight;
         return Math.max(0, totalHeight - (this.height - 60));
      } else      if (this.currentTab != 0) {
         if (this.currentTab == 4) {
            // The friends panel scrolls its own lists
            return 0;
         } else if (this.currentTab == 7 && this.extrasSubTab == 0) {
            int inputFieldH = 40;
            int resultH = 45;
            int buttonRows = 5;
            int buttonSize = 60;
            int buttonGap = 8;
            int totalButtonsH = buttonRows * (buttonSize + buttonGap);
            int margins = 80;
            int totalHeight = margins + inputFieldH + resultH + totalButtonsH;
            return Math.max(0, totalHeight - (this.height - 60));
         } else if (this.currentTab == 7 && this.extrasSubTab == 1) {
            return 0; // Farms fits without scrolling
         } else {
            int totalHeight = (int)Math.ceil(this.modules.size() / 2.0) * 125;
            return Math.max(0, totalHeight - visibleHeight);
         }
      } else {
         // Modules tab scroll is computed live by renderAnimatedModulesTab into maxScrollOffset.
         return this.maxScrollOffset;
      }
   }


   public boolean charTyped(CharInput input) {
      if (this.colorModal != null && this.colorModal.charTyped(input)) {
         if (!this.colorModal.isOpen()) this.colorModal = null;
         return true;
      }
      if (this.currentTab == 7 && this.extrasSubTab == 7 && this.skinPanel().charTyped(input.codepoint())) return true;
      if (this.currentTab == 8 && this.cosmeticsPanel().charTyped(input.codepoint())) return true;
      if (this.currentTab == 4 && this.friendsPanel().charTyped(input.codepoint())) return true;
      int codePoint = input.codepoint();
      if (this.hasTextFocus() && !Character.isISOControl(codePoint)) {
         String typedText = new String(Character.toChars(codePoint));
         if (this.isModuleSearchFocused) {
            this.moduleSearchInput = this.insertString(this.moduleSearchInput, typedText, 64);
            this.scrollOffset = 0;
            this.targetScrollOffset = 0;
         } else if (this.isScreenshotSearchFocused) {
            this.screenshotSearchInput = this.insertString(this.screenshotSearchInput, typedText, 96);
         } else if (this.isConfigNameFocused) {
            this.configNameInput = this.insertString(this.configNameInput, typedText, 32);
         } else if (this.isCalculatorInputFocused) {
            if (typedText.matches("[0-9+\\-*/.()xX]")) {
               if (typedText.equalsIgnoreCase("x")) {
                  typedText = "*";
               }

               this.calculatorInput = this.insertString(this.calculatorInput, typedText, 128);
            }
         } else if (this.isRecipeSearchFocused) {
            this.recipeSearch = this.insertString(this.recipeSearch, typedText, 48);
         } else if (this.farmFocus >= 0) {
            if (typedText.matches("[0-9.,$kKmMbB]")) {
               boneInputs[this.farmFocus] = this.insertString(boneInputs[this.farmFocus], typedText, 16);
            }
         } else if (this.isNoteTitleFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
            NoteManager.notes.get(this.selectedNoteIndex).title = this.insertString(NoteManager.notes.get(this.selectedNoteIndex).title, typedText, 64);
         } else if (this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
            String cur = NoteManager.notes.get(this.selectedNoteIndex).content;
            NoteManager.notes.get(this.selectedNoteIndex).content = this.insertString(cur, typedText, 2000);
         }

         return true;
      } else {
         return super.charTyped(input);
      }
   }
   private BaseSettingsScreen inlineSettings;
   private ClickGuiScreen.ModuleInfo inlineOwner;
   private ClickGuiScreen.ModuleInfo suppressOpen;
   private int inlineX;
   private int inlineY;
   private int inlineW;

   /** Cool profile: a module's settings drop down under its card instead of opening a separate screen. */
   private void openModuleSettings(ClickGuiScreen.ModuleInfo m, int x, int y, int w, int h) {
      if (m == this.suppressOpen) {
         this.suppressOpen = null;
         return;
      }

      if (!GuiStyle.cool()) {
         m.openSettings.run();
         return;
      }

      BaseSettingsScreen.captureActive = true;
      BaseSettingsScreen.captured = null;
      try {
         m.openSettings.run();
      } finally {
         BaseSettingsScreen.captureActive = false;
      }

      BaseSettingsScreen b = BaseSettingsScreen.captured;
      BaseSettingsScreen.captured = null;
      if (b == null) return;
      b.init(this.width, this.height);
      this.inlineSettings = b;
      this.inlineOwner = m;
   }

   /**
    * Module button background in the chosen GUI style: body and border (card opacity applies to both), enabled look
    * (classic, outline, glow, side bar, solid, underline) and hover glow. Also drawn by the style editor preview.
    */
   /** Distance of the Reset pill's right edge from the button's right edge; keeps clear of a scaled-up toggle. */
   static int resetOffset() {
      return Math.max(GuiStyle.cool() ? 66 : GuiStyle.square() ? 70 : 154, Math.round(40 * GuiLook.toggleWK()) + 30);
   }

   static void drawCardChrome(DrawContext context, int cX, int drawY, int cardW, int cardH, boolean enabled, boolean isHovered, float hover, float modAlpha, int primary, int mouseX, int mouseY) {
      int alphaInt = (int)(modAlpha * 255.0F);
      int prgb = primary & 0x00FFFFFF;
      float cardOpacity = VoidCyanClient.guiCardOpacity / 100.0F;
      int autoR = GuiStyle.square() ? (GuiAtmosphere.active() ? 8 : 4) : 12;
      int rad = Math.max(0, Math.min(GuiLook.cardRadius >= 0 ? GuiLook.cardRadius : autoR, cardH / 2));
      int look = enabled ? GuiLook.enabledStyle : -1;
      int glow = GuiLook.glowRgb(primary);
      if (glow < 0) glow = prgb;
      // Glows sit outside the button
      if (look == 2) Round.shadow(context, cX, drawY, cardW, cardH, rad, 9, (int)(modAlpha * Math.min(255.0F, 120.0F * GuiLook.glowFactor())) << 24 | glow);
      if (GuiLook.hoverGlow && hover > 0.01F) Round.shadow(context, cX, drawY, cardW, cardH, rad, 7, (int)(modAlpha * 80.0F * hover) << 24 | (enabled ? glow : 0xFFFFFF));
      int hoverRgb = GuiLook.hoverRgb(primary);
      drawHoverFx(context, cX, drawY, cardW, cardH, rad, hover, modAlpha, hoverRgb, true);

      // Neutral body and border (the look of a disabled button)
      int bgCol;
      int borderCol;
      if (GuiStyle.square()) {
         bgCol = (int)(alphaInt * cardOpacity) << 24 | (isHovered ? 0x1A1E28 : 0x12151C);
         borderCol = (int)(modAlpha * (isHovered ? 90.0F : 34.0F) * cardOpacity) << 24 | 0x00FFFFFF;
      } else {
         bgCol = (int)(alphaInt * 0.9F * cardOpacity) << 24 | GuiStyle.pal(isHovered ? 0x1D1826 : 0x161220);
         borderCol = (int)(modAlpha * (isHovered ? 130.0F : 42.0F) * cardOpacity) << 24 | 0x00FFFFFF;
      }

      switch (look) {
         case 0, 2 -> {
            if (GuiStyle.square()) {
               bgCol = (int)(alphaInt * cardOpacity) << 24 | GuiStyle.blend(0x12151C, primary, 0.10F);
               borderCol = (int)(modAlpha * 150.0F * cardOpacity) << 24 | prgb;
            } else {
               bgCol = (int)(alphaInt * 0.9F * cardOpacity) << 24 | GuiStyle.blend(GuiStyle.pal(0x151020), primary, 0.10F);
               borderCol = (int)(modAlpha * ((GuiStyle.cool() ? 80 : 190) + hover * 65.0F) * cardOpacity) << 24 | prgb;
            }
         }
         case 1 -> borderCol = (int)(modAlpha * 235.0F * Math.max(0.5F, cardOpacity)) << 24 | prgb;
         case 4 -> {
            bgCol = (int)(alphaInt * 0.92F * Math.max(0.55F, cardOpacity)) << 24 | GuiStyle.blend(GuiStyle.pal(0x151020), primary, 0.42F);
            borderCol = (int)(modAlpha * 220.0F * Math.max(0.55F, cardOpacity)) << 24 | prgb;
         }
         default -> {
         }
      }

      if (GuiLook.cardColor >= 0 && look < 0) bgCol = bgCol & 0xFF000000 | GuiLook.cardColor & 0xFFFFFF;
      if (GuiLook.cardOnColor >= 0 && look >= 0) bgCol = bgCol & 0xFF000000 | GuiLook.cardOnColor & 0xFFFFFF;
      int bt = Math.max(0, Math.min(6, GuiLook.cardBorder));
      if (!GuiParts.bg(context, GuiParts.CARDS, cX, drawY, cardW, cardH, rad, bgCol, borderCol, modAlpha)) {
         if (bt > 0) Round.rect(context, cX, drawY, cardW, cardH, rad, borderCol);
         Round.rect(context, cX + bt, drawY + bt, cardW - bt * 2, cardH - bt * 2, Math.max(0, rad - bt), bgCol);
      }
      if (cardOpacity > 0.01F) GuiAtmosphere.cardLight(context, cX, drawY, cardW, cardH, rad, mouseX, mouseY, modAlpha * cardOpacity);
      if (look == 3 || look == 0 && GuiStyle.cool()) {
         int bh = Math.max(4, cardH - 24);
         Round.rect(context, cX + 5, drawY + (cardH - bh) / 2, 3, bh, 1, alphaInt << 24 | prgb);
      }

      if (look == 5) Round.rect(context, cX + 10, drawY + cardH - 4, cardW - 20, 2, 1, alphaInt << 24 | prgb);
      drawHoverFx(context, cX, drawY, cardW, cardH, rad, hover, modAlpha, hoverRgb, false);
   }

   /** The chosen hover effect (GuiLook.hoverStyle). The "under" parts go behind the button, the rest on top of it. */
   static void drawHoverFx(DrawContext c, int x, int y, int w, int h, int rad, float hover, float a, int rgb, boolean under) {
      int style = GuiLook.hoverStyle;
      if (style <= 0 || hover <= 0.01F || w <= 4 || h <= 4) return;
      float k = a * hover;
      long now = System.currentTimeMillis();
      if (under) {
         if (style == 9) Round.shadow(c, x, y, w, h, rad, 10, (int)(k * 170.0F) << 24 | rgb);
         else if (style == 12) Round.shadow(c, x + 1, y + 4, w, h, rad, 8, (int)(k * 150.0F) << 24);
         return;
      }
      switch (style) {
         case 1 -> Round.outline(c, x, y, w, h, rad, (int)(k * 235.0F) << 24 | rgb);
         case 2 -> {
            // Bar on the left that grows out from the middle
            int bh = Math.max(2, Math.round((h - 12) * hover));
            Round.rect(c, x + 4, y + (h - bh) / 2, 3, bh, 1, (int)(a * 255.0F) << 24 | rgb);
         }
         case 3 -> {
            // Line along the bottom that grows out from the middle
            int uw = Math.max(2, Math.round((w - 20) * hover));
            Round.rect(c, x + (w - uw) / 2, y + h - 4, uw, 2, 1, (int)(a * 255.0F) << 24 | rgb);
         }
         case 4 -> {
            // Tint that sweeps in from the left with a bright edge
            int fw = Math.round(w * hover);
            for (int sx = x; sx < x + fw; sx += 2) cardStrip(c, x, y, w, h, rad, sx, 2, (int)(a * 50.0F) << 24 | rgb);
            if (hover < 0.99F) cardStrip(c, x, y, w, h, rad, x + fw - 2, 2, (int)(k * 200.0F) << 24 | rgb);
         }
         case 5 -> {
            // Color fading from the left edge to the right
            for (int sx = x; sx < x + w; sx += 2) {
               float f = 1.0F - (sx - x) / (float)w;
               cardStrip(c, x, y, w, h, rad, sx, 2, (int)(k * 90.0F * f * f) << 24 | rgb);
            }
         }
         case 6 -> {
            // A band of light that keeps sliding across
            float phase = now % 1600L / 1600.0F;
            int band = 14, bx = Math.round(x - band * 2 + (w + band * 4) * phase);
            for (int sx = bx - band; sx < bx + band; sx += 2) {
               float f = 1.0F - Math.abs(sx + 1 - bx) / (float)band;
               cardStrip(c, x, y, w, h, rad, sx, 2, (int)(k * 75.0F * f) << 24 | GuiStyle.blend(rgb, 0xFFFFFF, 0.6F) & 0xFFFFFF);
            }
            Round.outline(c, x, y, w, h, rad, (int)(k * 90.0F) << 24 | rgb);
         }
         case 7 -> {
            // Brackets that slide in to the corners
            int len = Math.max(4, Math.min(12, h / 3)), off = 2 + Math.round((1.0F - hover) * 6.0F), col = (int)(k * 255.0F) << 24 | rgb;
            int l = x - off, t = y - off, r = x + w + off, b = y + h + off;
            c.fill(l, t, l + len, t + 2, col);
            c.fill(l, t, l + 2, t + len, col);
            c.fill(r - len, t, r, t + 2, col);
            c.fill(r - 2, t, r, t + len, col);
            c.fill(l, b - 2, l + len, b, col);
            c.fill(l, b - len, l + 2, b, col);
            c.fill(r - len, b - 2, r, b, col);
            c.fill(r - 2, b - len, r, b, col);
         }
         case 8 -> {
            // Outline with a ring that keeps pulsing out from it
            float p = now % 1100L / 1100.0F;
            Round.outline(c, x, y, w, h, rad, (int)(k * 220.0F) << 24 | rgb);
            int e = 1 + Math.round(p * 4.0F);
            Round.outline(c, x - e, y - e, w + e * 2, h + e * 2, rad + e, (int)(k * 160.0F * (1.0F - p)) << 24 | rgb);
         }
         case 9 -> {
            // Bright double edge (its glow is drawn underneath)
            Round.outline(c, x, y, w, h, rad, (int)(k * 255.0F) << 24 | GuiStyle.blend(rgb, 0xFFFFFF, 0.45F) & 0xFFFFFF);
            Round.outline(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, rad - 1), (int)(k * 170.0F) << 24 | rgb);
         }
         case 10 -> {
            // Two lights chasing each other around the edge
            Round.outline(c, x, y, w, h, rad, (int)(k * 60.0F) << 24 | rgb);
            float r0 = Math.max(0, Math.min(rad, Math.min(w, h) / 2) - 1);
            float x0 = x, y0 = y, x1 = x + w - 2, y1 = y + h - 2;
            float lw = Math.max(0, x1 - x0 - 2 * r0), lh = Math.max(0, y1 - y0 - 2 * r0);
            float per = 2 * lw + 2 * lh + (float)(2 * Math.PI * r0);
            float head = per * (now % 2400L / 2400.0F), trail = per * 0.2F;
            int steps = 26;
            for (int lap = 0; lap < 2; lap++) {
               for (int j = steps; j >= 0; j--) {
                  float[] pt = edgePoint(x0, y0, x1, y1, r0, head + lap * per / 2 - j * trail / steps);
                  int px = Math.round(pt[0]), py = Math.round(pt[1]);
                  float f = 1.0F - j / (float)steps;
                  c.fill(px, py, px + 2, py + 2, (int)(k * 255.0F * f) << 24 | (j == 0 ? GuiStyle.blend(rgb, 0xFFFFFF, 0.6F) & 0xFFFFFF : rgb));
               }
            }
         }
         case 11 -> Round.outline(c, x, y, w, h, rad, (int)(k * 110.0F) << 24 | rgb);
         default -> {
         }
      }
   }

   /** One 'sw' wide column of a rounded button, cut to its rounded corners. */
   private static void cardStrip(DrawContext c, int x, int y, int w, int h, int rad, int sx, int sw, int argb) {
      int x0 = Math.max(x, sx), x1 = Math.min(x + w, sx + sw);
      if (x1 <= x0 || (argb >>> 24) == 0) return;
      int r = Math.min(rad, Math.min(w, h) / 2);
      float mid = (x0 + x1) / 2.0F;
      float d = mid < x + r ? x + r - mid : mid > x + w - r ? mid - (x + w - r) : 0.0F;
      int inset = d > 0.0F ? Math.round(r - (float)Math.sqrt(Math.max(0.0F, r * r - d * d))) : 0;
      if (inset * 2 >= h) return;
      c.fill(x0, y + inset, x1, y + h - inset, argb);
   }

   /** The point 's' along the edge of a rounded box (clockwise from the top left), for lights that run around it. */
   private static float[] edgePoint(float x0, float y0, float x1, float y1, float r, float s) {
      float lw = Math.max(0, x1 - x0 - 2 * r), lh = Math.max(0, y1 - y0 - 2 * r), q = (float)(Math.PI * r / 2);
      float per = 2 * lw + 2 * lh + 4 * q;
      if (per <= 0.0F) return new float[]{x0, y0};
      s = (s % per + per) % per;
      if (s < lw) return new float[]{x0 + r + s, y0};
      s -= lw;
      if (s < q) return arc(x1 - r, y0 + r, r, -Math.PI / 2 + s / r);
      s -= q;
      if (s < lh) return new float[]{x1, y0 + r + s};
      s -= lh;
      if (s < q) return arc(x1 - r, y1 - r, r, s / r);
      s -= q;
      if (s < lw) return new float[]{x1 - r - s, y1};
      s -= lw;
      if (s < q) return arc(x0 + r, y1 - r, r, Math.PI / 2 + s / r);
      s -= q;
      if (s < lh) return new float[]{x0, y1 - r - s};
      s -= lh;
      return arc(x0 + r, y0 + r, r, Math.PI + Math.min(q, s) / Math.max(0.001F, r));
   }

   private static float[] arc(float cx, float cy, float r, double ang) {
      return new float[]{cx + r * (float)Math.cos(ang), cy + r * (float)Math.sin(ang)};
   }

   private int inlinePanelH() {
      return this.inlineSettings.inlineHeight() + 26;
   }

   private void closeInlineSettings() {
      if (this.inlineSettings != null) VoidCyanClient.saveConfig();
      this.inlineSettings = null;
      this.inlineOwner = null;
   }

   private void renderInlineSettings(DrawContext context, int mx, int my, int clipTop, int clipBottom) {
      if (this.inlineSettings == null) return;
      int primary = GuiLook.accent() & 0xFFFFFF;
      int x = this.inlineX;
      int y = this.inlineY;
      int w = this.inlineW;
      int h = this.inlinePanelH();
      context.enableScissor(x - 4, clipTop, x + w + 4, clipBottom);
      GuiStyle.roundedBordered(context, x, y, w, h, 8, 0xF2000000 | SettingsStyle.bgColor, 0xC8000000 | primary);
      GuiStyle.text(context, this.textRenderer, this.inlineOwner.name + " settings", x + 10, y + 7, 0xFF000000 | primary);
      GuiStyle.text(context, this.textRenderer, "\u2715", x + w - 16, y + 7, 0xFF000000 | SettingsStyle.textColor);
      this.inlineSettings.inlineClip(clipTop + 2, clipBottom - 2);
      this.inlineSettings.renderInline(context, x, y + 22, w, mx, my);
      context.disableScissor();
   }

   private boolean handleInlineClick(double mx, double my) {
      int h = this.inlinePanelH();
      if (!GuiStyle.inRect(mx, my, this.inlineX, this.inlineY, this.inlineW, h)
         && !this.inlineSettings.inlinePopupContains(mx, my, this.inlineX, this.inlineY + 22, this.inlineW)) {
         this.suppressOpen = this.inlineOwner;
         this.closeInlineSettings();
         return false;
      }

      if (my < this.inlineY + 22) {
         if (mx > this.inlineX + this.inlineW - 24) this.closeInlineSettings();
         return true;
      }

      this.inlineSettings.clickInline(mx, my, this.inlineX, this.inlineY + 22, this.inlineW);
      ColorPickerModal picker = this.inlineSettings.takeColorModal();
      if (picker != null) this.colorModal = picker;
      return true;
   }

   public boolean keyPressed(KeyInput input) {

      if (this.colorModal != null && this.colorModal.keyPressed(input)) {
         if (!this.colorModal.isOpen()) this.colorModal = null;
         return true;
      }
      // Escape closes the customizer panel first
      if (this.custOpen && input.key() == 256) {
         this.closeCustomizerPanel();
         return true;
      }
      // Picking the Transform key, typing a skin name
      if (this.currentTab == 8 && this.cosmeticsPanel().keyPressed(input.key())) return true;
      // Typing in the friends tab (search, a name, a message)
      if (this.currentTab == 4 && this.friendsPanel().keyPressed(input.key(), input.modifiers())) return true;
      if (this.currentTab == 7 && this.extrasSubTab == 7 && this.skinPanel().keyPressed(input.key(), input.modifiers())) return true;

      if (this.inlineSettings != null) {
         if (this.inlineSettings.wantsKeys()) {
            this.inlineSettings.keyPressed(input);
            return true;
         }

         if (input.key() == 256) {
            this.closeInlineSettings();
            return true;
         }
      }
      // Capture Edit GUI keybind
      if (this.listeningForEditGuiKey) {
         int k = input.key();
         if (k == 256) { // ESC cancels, set to NONE
            VoidCyanClient.editGuiKey = -1;
         } else {
            VoidCyanClient.editGuiKey = k;
         }
         VoidCyanClient.saveConfig();
         this.listeningForEditGuiKey = false;
         return true;
      }
      if (!this.hasTextFocus()) {
         return super.keyPressed(input);
      } else {
         int keyCode = input.key();
         if (keyCode == 256) {
            this.clearTextFocus();
            return true;
         } else if (keyCode == 257 && this.isCalculatorInputFocused) {
            try {
               this.calculatorResult = String.valueOf(this.evaluateExpression(this.calculatorInput));
            } catch (Exception var8) {
               this.calculatorResult = "Error";
            }

            return true;
         } else {
            long window = this.client.getWindow().getHandle();
            boolean ctrl = GLFW.glfwGetKey(window, 341) == 1 || GLFW.glfwGetKey(window, 345) == 1;
            if (ctrl) {
               if (keyCode == 65) {
                  this.textCursor = this.getFocusedText().length();
                  return true;
               }

               if (keyCode == 67) {
                  this.client.keyboard.setClipboard(this.getFocusedText());
                  return true;
               }

               if (keyCode == 86) {
                  String clipboard = this.client.keyboard.getClipboard();
                  if (clipboard != null) {
                     if (this.isModuleSearchFocused) {
                        this.moduleSearchInput = this.insertString(this.moduleSearchInput, clipboard, 64);
                     } else if (this.isScreenshotSearchFocused) {
                        this.screenshotSearchInput = this.insertString(this.screenshotSearchInput, clipboard, 96);
                     } else if (this.isConfigNameFocused) {
                        this.configNameInput = this.insertString(this.configNameInput, clipboard, 32);
                     } else if (this.isCalculatorInputFocused) {
                        this.calculatorInput = this.insertString(this.calculatorInput, clipboard, 128);
                     } else if (this.farmFocus >= 0) {
                        boneInputs[this.farmFocus] = this.insertString(boneInputs[this.farmFocus], clipboard.replaceAll("[^0-9.,$kKmMbB]", ""), 16);
                     } else if (this.isNoteTitleFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
                        NoteManager.notes.get(this.selectedNoteIndex).title = this.insertString(
                           NoteManager.notes.get(this.selectedNoteIndex).title, clipboard, 64
                        );
                     } else if (this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
                        NoteManager.notes.get(this.selectedNoteIndex).content = this.insertString(
                           NoteManager.notes.get(this.selectedNoteIndex).content, clipboard, 2000
                        );
                     }
                  }

                  return true;
               }

               if (keyCode == 88) {
                  this.client.keyboard.setClipboard(this.getFocusedText());
                  this.setFocusedText("");
                  this.textCursor = 0;
                  return true;
               }
            }

            if ((keyCode == 258 || keyCode == 257 || keyCode == 335) && this.farmFocus >= 0) {
               // Tab / Enter jumps to the next farm box (Shift+Tab goes back)
               boolean back = keyCode == 258 && (GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1);
               int next = this.farmFocus + (back ? -1 : 1);
               if (next < 0 || next >= boneInputs.length) {
                  this.clearTextFocus();
               } else {
                  this.farmFocus = next;
                  this.textCursor = boneInputs[next].length();
               }
               return true;
            }

            if (keyCode == 263) {
               this.textCursor = Math.max(0, this.textCursor - 1);
               return true;
            } else if (keyCode == 262) {
               this.textCursor = Math.min(this.getFocusedText().length(), this.textCursor + 1);
               return true;
            } else if (keyCode == 259) {
               if (this.isModuleSearchFocused) {
                  this.moduleSearchInput = this.removeLastCharacter(this.moduleSearchInput);
                  this.scrollOffset = 0;
                  this.targetScrollOffset = 0;
               } else if (this.isScreenshotSearchFocused) {
                  this.screenshotSearchInput = this.removeLastCharacter(this.screenshotSearchInput);
               } else if (this.isConfigNameFocused) {
                  this.configNameInput = this.removeLastCharacter(this.configNameInput);
               } else if (this.isCalculatorInputFocused) {
                  this.calculatorInput = this.removeLastCharacter(this.calculatorInput);
               } else if (this.isRecipeSearchFocused) {
                  this.recipeSearch = this.removeLastCharacter(this.recipeSearch);
               } else if (this.farmFocus >= 0) {
                  boneInputs[this.farmFocus] = this.removeLastCharacter(boneInputs[this.farmFocus]);
               } else if (this.isNoteTitleFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
                  NoteManager.notes.get(this.selectedNoteIndex).title = this.removeLastCharacter(NoteManager.notes.get(this.selectedNoteIndex).title);
               } else if (this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
                  NoteManager.notes.get(this.selectedNoteIndex).content = this.removeLastCharacter(NoteManager.notes.get(this.selectedNoteIndex).content);
               }

               return true;
            } else if (keyCode == 261) {
               String txt = this.getFocusedText();
               if (this.textCursor < txt.length()) {
                  String newStr = txt.substring(0, this.textCursor) + txt.substring(this.textCursor + 1);
                  this.setFocusedText(newStr);
               }

               return true;
            } else if (keyCode != 257 && keyCode != 335) {
               return true;
            } else {
               if (this.isScreenshotSearchFocused) {
                  this.commitScreenshotRename();
               } else if (this.isConfigNameFocused) {
                  this.saveNamedConfigFromInput();
               } else if (this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
                  String cur = NoteManager.notes.get(this.selectedNoteIndex).content;
                  NoteManager.notes.get(this.selectedNoteIndex).content = this.insertString(cur, "\n", 2000);
               } else {
                  this.clearTextFocus();
               }

               return true;
            }
         }
      }
   }

   private boolean hasTextFocus() {
      return this.isModuleSearchFocused
         || this.isScreenshotSearchFocused
         || this.isConfigNameFocused
         || this.isNoteTitleFocused
         || this.isNoteContentFocused
         || this.isCalculatorInputFocused
         || this.isRecipeSearchFocused
         || this.farmFocus >= 0;
   }

   private void clearTextFocus() {
      this.isModuleSearchFocused = false;
      this.isScreenshotSearchFocused = false;
      this.isConfigNameFocused = false;
      this.isNoteTitleFocused = false;
      this.isNoteContentFocused = false;
      this.isCalculatorInputFocused = false;
      this.isRecipeSearchFocused = false;
      this.farmFocus = -1;
      this.textCursor = 0;
   }

   private String insertString(String original, String insertion, int maxLen) {
      if (original == null) {
         original = "";
      }

      if (insertion == null) {
         return original;
      } else {
         String newStr = original.substring(0, this.textCursor) + insertion + original.substring(this.textCursor);
         if (newStr.length() > maxLen) {
            newStr = newStr.substring(0, maxLen);
         }

         this.textCursor = Math.min(newStr.length(), this.textCursor + insertion.length());
         return newStr;
      }
   }

   private String removeLastCharacter(String value) {
      if (value != null && !value.isEmpty() && this.textCursor > 0) {
         String newStr = value.substring(0, this.textCursor - 1) + value.substring(this.textCursor);
         this.textCursor--;
         return newStr;
      } else {
         return value;
      }
   }

   private String getFocusedText() {
      if (this.isModuleSearchFocused) {
         return this.moduleSearchInput;
      } else if (this.isScreenshotSearchFocused) {
         return this.screenshotSearchInput;
      } else if (this.isConfigNameFocused) {
         return this.configNameInput;
      } else if (this.isCalculatorInputFocused) {
         return this.calculatorInput;
      } else if (this.isRecipeSearchFocused) {
         return this.recipeSearch;
      } else if (this.farmFocus >= 0) {
         return boneInputs[this.farmFocus];
      } else if (this.isNoteTitleFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
         return NoteManager.notes.get(this.selectedNoteIndex).title;
      } else {
         return this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()
            ? NoteManager.notes.get(this.selectedNoteIndex).content
            : "";
      }
   }

   private void setFocusedText(String text) {
      if (text == null) {
         text = "";
      }

      if (this.isModuleSearchFocused) {
         this.moduleSearchInput = text;
      } else if (this.isScreenshotSearchFocused) {
         this.screenshotSearchInput = text;
      } else if (this.isConfigNameFocused) {
         this.configNameInput = text;
      } else if (this.isCalculatorInputFocused) {
         this.calculatorInput = text;
      } else if (this.isRecipeSearchFocused) {
         this.recipeSearch = text;
      } else if (this.farmFocus >= 0) {
         boneInputs[this.farmFocus] = text;
      } else if (this.isNoteTitleFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
         NoteManager.notes.get(this.selectedNoteIndex).title = text;
      } else if (this.isNoteContentFocused && this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
         NoteManager.notes.get(this.selectedNoteIndex).content = text;
      }
   }

   private void commitScreenshotRename() {
      ClickGuiScreen.Screenshot screenshot = this.getSelectedScreenshot();
      String requestedName = this.screenshotSearchInput.trim().replaceAll("[\\\\/:*?\"<>|]", "");
      if (screenshot != null && !requestedName.isEmpty()) {
         int extensionIndex = screenshot.originalName.lastIndexOf(46);
         String extension = extensionIndex >= 0 ? screenshot.originalName.substring(extensionIndex) : ".png";
         File renamedFile = new File(screenshot.file.getParentFile(), requestedName + extension);

         try {
            if (!screenshot.file.equals(renamedFile) && !renamedFile.exists()) {
               Files.move(screenshot.file.toPath(), renamedFile.toPath());
               screenshot.name = renamedFile.getName();
               screenshot.originalName = screenshot.name;
               screenshot.editableName = requestedName;
               screenshot.file = renamedFile;
            }

            this.screenshotSearchInput = "";
         } catch (IOException var7) {
         }

         this.isScreenshotSearchFocused = false;
      } else {
         this.isScreenshotSearchFocused = false;
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      // Window is flipping out
      if (this.closing) return true;
      GuiScaleManager.update(this.client);
      if (this.colorModal != null) {
         boolean consumed = this.colorModal.mouseClicked(GuiScaleManager.toLogical(click));
         if (!this.colorModal.isOpen()) this.colorModal = null;
         if (consumed) return true;
      }
      double mouseX = GuiScaleManager.toLogical((double)click.x());
      double mouseY = GuiScaleManager.toLogical((double)click.y());
      if (this.handleCustomizerClick(mouseX, mouseY, click.button())) return true;
      if (GuiTypeDropdown.handleClick(mouseX, mouseY)) return true;
      this.suppressOpen = null;
      if (this.inlineSettings != null && this.handleInlineClick(mouseX, mouseY)) {
         return true;
      }

      if (GuiStyle.orbitSkin && click.button() == 0 && GuiStyle.inRect(mouseX, mouseY, this.windowX + this.windowW - 66, this.windowY + 8, 58, 16)) {
         this.close();
         return true;
      }

      int button = click.button();
      if (button == 0 || button == 1) {
         int winX = this.windowX;
         int winY = this.windowY;
         int winW = this.windowW;
         int winH = this.windowH;

         // ---- Sidebar interactions (left click only).
         if (!GuiStyle.orbitSkin && button == 0 && mouseX >= winX && mouseX <= winX + GuiStyle.SIDEBAR_W && mouseY >= winY && mouseY <= winY + winH) {
            if (GuiStyle.square()) {
               for (int ci = 0; ci < MODULE_CATEGORIES.length; ci++) {
                  if (GuiStyle.inRect(mouseX, mouseY, winX + 8, winY + sqCatTop() + ci * this.sqCatStep(winH), GuiStyle.SIDEBAR_W - 16, sqCatH())) {
                     this.clearTextFocus();
                     this.selectedModuleCategory = MODULE_CATEGORIES[ci];
                     this.scrollOffset = 0;
                     this.targetScrollOffset = 0;
                     this.targetTab = 0;
                     return true;
                  }
               }

               int[] dc = this.sqDiscord(winX, winY, winH);
               if (GuiStyle.inRect(mouseX, mouseY, dc[0], dc[1] - 1, dc[2], 11)) {
                  this.openDiscord();
                  return true;
               }

               for (int ti = 1; ti < this.tabNames.length; ti++) {
                  if (GuiStyle.inRect(mouseX, mouseY, this.sqBtnX(winX, ti), this.sqBtnY(winY, winH, ti), this.sqBtnSize(), this.sqBtnSize())) {
                     this.clearTextFocus();
                     if (ti != 7) {
                        this.selectedNoteIndex = -1;
                        this.noteContentScrollOffset = 0;
                     }

                     this.targetTab = ti;
                     return true;
                  }
               }

               return true;
            }

            // Profile card discord link (right half of the card, below the MC line).
            int cardBottom = winY + winH - 12;
            int cardY = cardBottom - 72;
            int cardX = winX + 10;
            int dcTextX = cardX + 48;
            if (GuiStyle.inRect(mouseX, mouseY, dcTextX, cardY + 38, GuiStyle.SIDEBAR_W - 20 - 38, 26)) {
               this.openDiscord();
               return true;
            }

            if (GuiStyle.inRect(mouseX, mouseY, cardX, cardY, GuiStyle.SIDEBAR_W - 20, 72)) {
               return true; // absorb clicks on the rest of the player card
            }

            // Tab rows.
            int tabStartY = winY + this.getSidebarTabStartY();
            int tabSpacing = this.getSidebarTabSpacing(winH);
            int tabH = this.getSidebarTabHeight(winH);
            int tabX = winX + 10;
            if (mouseY >= tabStartY && mouseX >= tabX && mouseX <= tabX + GuiStyle.SIDEBAR_W - 20) {
               int tabIndex = (int)((mouseY - tabStartY) / tabSpacing);
               int relY = (int)((mouseY - tabStartY) % tabSpacing);
               if (tabIndex >= 0 && tabIndex < this.tabNames.length && relY <= tabH) {
                  this.clearTextFocus();
                  if (tabIndex != 7) {
                     this.selectedNoteIndex = -1;
                     this.noteContentScrollOffset = 0;
                  }

                  this.targetTab = tabIndex;
                  return true;
               }
            }

            return true; // clicks anywhere else in the sidebar are absorbed
         }

         // ---- Content interactions.
         int contentX = winX + this.sbw();
         int contentY = winY;
         int contentWidth = winW - this.sbw();
         if (mouseX < contentX || mouseX > winX + winW || mouseY < winY || mouseY > winY + winH) {
            return super.mouseClicked(GuiScaleManager.toLogical(click), doubled);
         }

         // Scrollbar drag (modules tab).
         if (button == 0 && this.currentTab == 0 && this.maxScrollOffset > 0) {
            int innerX = contentX + 10 + 14;
            int innerW = contentWidth - 20 - 28;
            int headerY = winY + 10 + 10 - 2;
            int searchPillW = GuiLook.searchW(innerW);
            int searchPillY = headerY - 3;
            int chipsY = searchPillY + 20 + 8;
            int countY = chipsY + 13;
            int chipsRowY = countY + 13;
            int listStartY = chipsRowY + Math.max(10, GuiLook.chipHeight) + 4;
            int sbX = innerX + innerW - 2;
            int trackH = winY + winH - 10 - 10 - listStartY;
            if (GuiStyle.inRect(mouseX, mouseY, sbX - 3, listStartY, 8, trackH)) {
               int maxS = this.maxScrollOffset;
               int thumbH = Math.max(24, trackH * trackH / (trackH + maxS));
               int thumbY0 = listStartY + (int)((float)this.scrollOffset / maxS * (trackH - thumbH));
               this.isDraggingScrollbar = true;
               this.dragStartY = (int)mouseY;
               this.dragStartScroll = this.scrollOffset;
               if (mouseY < thumbY0 || mouseY > thumbY0 + thumbH) {
                  int step = Math.max(30, trackH - 30);
                  this.targetScrollOffset = Math.max(0, Math.min(maxS,
                     mouseY < thumbY0 ? this.targetScrollOffset - step : this.targetScrollOffset + step));
                  this.scrollOffset = this.targetScrollOffset;
               }

               return true;
            }
         }

         int innerXc = contentX + 10 + 14;
         int innerYc = contentY + 10 + 10;
         int innerWc = contentWidth - 20 - 28;
         this.sliderContentX = innerXc;
         this.sliderContentY = innerYc;
         this.sliderContentW = innerWc;

         switch (this.currentTab) {
            case 0:
               if (button == 1) {
                  if (this.handleModulesClickRight(button, mouseX, mouseY, innerXc, innerYc, innerWc)) return true;
               } else if (this.handleModulesClick(mouseX, mouseY, innerXc, innerYc, innerWc)) {
                  return true;
               }

               break;
            case 1:
               if (button == 0 && this.handleScreenshotsClick(mouseX, mouseY, innerXc, innerYc, innerWc)) return true;
               break;
            case 2:
               if (button == 0 && this.handleBackgroundsClick(mouseX, mouseY, innerXc, innerYc, innerWc)) return true;
               break;
            case 3:
               if (this.handleSectionsClick(mouseX, mouseY, button)) return true;
               break;
            case 4:
               if (this.friendsPanel().click(mouseX, mouseY, button)) return true;
               break;
            case 5:
               if (button == 0 && this.handleConfigClick(mouseX, mouseY, innerXc, innerYc, innerWc)) return true;
               break;
            case 6:
               if (button == 0 && this.handleStatsClick(mouseX, mouseY, innerXc, innerYc, innerWc)) return true;
               break;
            case 7:
               // The recipe book also takes right-click (an item's uses) and the back mouse button
               if ((button == 0 || this.extrasSubTab == 3) && this.handleExtrasClick(mouseX, mouseY, innerXc, innerYc, innerWc, button)) return true;
               break;
            case 8:
               if (this.cosmeticsPanel().click(mouseX, mouseY, button)) return true;
               break;
         }
      }

      return super.mouseClicked(GuiScaleManager.toLogical(click), doubled);
   }

   /** Right-click on a module card opens its settings screen. */
   private boolean moduleRightClick;

   /** Right-click on a module card opens its settings (the same hit test as a left click). */
   private boolean handleModulesClickRight(int button, double mouseX, double mouseY, int x, int y, int width) {
      this.moduleRightClick = true;
      try {
         return this.handleModulesClick(mouseX, mouseY, x, y, width);
      } finally {
         this.moduleRightClick = false;
      }
   }

   private void openDiscord() {
      try {
         Util.getOperatingSystem().open("https://" + DISCORD_INVITE);
      } catch (Exception ignored) {
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.colorModal != null) return true;
      GuiScaleManager.update(this.client);
      double mouseXx = GuiScaleManager.toLogical(mouseX);
      double mouseYx = GuiScaleManager.toLogical(mouseY);
      if (this.custOpen && this.custPanel != null && this.custPanel.mouseScrolled(mouseXx, mouseYx, verticalAmount)) return true;
      if (this.currentTab == 7 && this.extrasSubTab == 4 && this.selectedNoteIndex >= 0) {
         this.noteContentScrollOffset = Math.max(0, this.noteContentScrollOffset - (int)(verticalAmount * 11.0));
         return true;
      } else if (this.client != null && !this.client.isWindowFocused()) {
         return false;
      } else {
      if (this.currentTab == 0) {
         // Only eat scroll events over the search pill; list scrolling handles the rest.
         int contentX = this.windowX + this.sbw();
         int innerX = contentX + 24;
         int innerW = this.windowW - this.sbw() - 20 - 28;
         int headerY = this.windowY + 20 - 2;
         int searchPillW = GuiLook.searchW(innerW);
         int searchPillX = innerX + innerW - searchPillW;
         int searchPillY = headerY - 3;
         if (mouseXx >= searchPillX && mouseXx <= searchPillX + searchPillW && mouseYx >= searchPillY && mouseYx <= searchPillY + Math.max(10, GuiLook.searchHeight)) {
            return false;
         }
      }

         if (this.currentTab == 8 && this.cosmeticsPanel().scroll(mouseXx, mouseYx, verticalAmount)) return true;
         if (this.currentTab == 7 && this.extrasSubTab == 3 && this.recipeViewer().scroll(mouseXx, mouseYx, verticalAmount)) return true;
         if (this.currentTab == 4 && this.friendsPanel().scroll(mouseXx, mouseYx, verticalAmount)) return true;
         // An open option list in the inline settings panel scrolls itself
         if (this.inlineSettings != null && this.inlineSettings.scrollInlinePopup(mouseXx, mouseYx, this.inlineX, this.inlineY + 22, this.inlineW, verticalAmount)) return true;
         int maxScroll = this.getMaxScrollOffset();
         if (maxScroll <= 0) {
            return super.mouseScrolled(mouseXx, mouseYx, horizontalAmount, verticalAmount);
         } else if (verticalAmount == 0.0) {
            return true;
         } else {
            // Scale by the real wheel amount: smooth/free-spin wheels send many fractional events,
            // and treating each as a full notch made the list race away on its own.
            double notches = Math.max(-3.0, Math.min(3.0, verticalAmount));
            int scrollAmount = (int)Math.round(-notches * 30.0);
            if (scrollAmount == 0) return true;
            this.targetScrollOffset = Math.max(0, Math.min(maxScroll, this.targetScrollOffset + scrollAmount));
            return true;
         }
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      GuiScaleManager.update(this.client);
      if (this.colorModal != null && this.colorModal.mouseDragged(GuiScaleManager.toLogical(click))) {
         return true;
      }
      if (this.custOpen && this.custPanel != null && this.custPanel.mouseDragged(GuiScaleManager.toLogical((double)click.x()), GuiScaleManager.toLogical((double)click.y()))) return true;

      if (this.inlineSettings != null && this.inlineSettings.isDraggingInline()) {
         this.inlineSettings.dragInline(GuiScaleManager.toLogical((double)click.x()), this.inlineX, this.inlineW);
         return true;
      }

      if (this.currentTab == 8 && this.cosmetics != null && this.cosmetics.drag(GuiScaleManager.toLogical((double)click.x()))) {
         this.saveOnRelease = true;
         return true;
      }

      // Global Settings section sliders
      if ("optsec".equals(this.draggingSlider) && this.optDragSet != null) {
         double omx = GuiScaleManager.toLogical((double)click.x());
         this.optDragSet.accept((omx - this.optDragX) / Math.max(1, this.optDragW));
         this.saveOnRelease = true;
         return true;
      }

      if (GuiAtmosphere.dragSlider(GuiScaleManager.toLogical((double)click.x()))) {
         this.saveOnRelease = true;
         return true;
      }

      double my = GuiScaleManager.toLogical((double)click.y());
      if (this.isDraggingScrollbar && this.currentTab == 0) {
         int contentX = this.windowX + this.sbw();
         int innerX = contentX + 24;
         int innerW = this.windowW - this.sbw() - 20 - 28;
         int headerY = this.windowY + 20 - 2;
         int searchPillY = headerY - 3;
         int chipsY = searchPillY + 20 + 8;
         int countY = chipsY + 13;
         int chipsRowY = countY + 13;
         int listStartY = chipsRowY + Math.max(10, GuiLook.chipHeight) + 4;
         int trackH = this.windowY + this.windowH - 20 - listStartY;
         int maxS = this.maxScrollOffset;
         if (maxS > 0 && trackH > 24) {
            int thumbH = Math.max(24, trackH * trackH / (trackH + maxS));
            int trackRange = trackH - thumbH;
            int delta = (int)my - this.dragStartY;
            int newScroll = this.dragStartScroll + delta * maxS / trackRange;
            newScroll = Math.max(0, Math.min(maxS, newScroll));
            this.targetScrollOffset = newScroll;
            this.scrollOffset = newScroll;
            return true;
         }
      }

      if (this.draggingSlider == null) {
         return super.mouseDragged(GuiScaleManager.toLogical(click), offsetX, offsetY);
      } else {
         double mx = GuiScaleManager.toLogical((double)click.x());
         int x = this.sliderContentX;
         int y = this.sliderContentY;
         int width = this.sliderContentW;
         String sbY = this.draggingSlider;
         switch (sbY) {
            case "opacity":
               int listWidth = (width - 60) / 2;
               int previewX = x + 20 + listWidth + 20;
               int controlsWidth = width - listWidth - 60;
               int trackX = previewX + 80;
               int trackWidth = controlsWidth - 80 - 50;
               this.backgroundOpacity = 1.0F - (float)(mx - trackX) / trackWidth;
               this.backgroundOpacity = Math.max(0.0F, Math.min(1.0F, this.backgroundOpacity));
               VoidCyanClient.guiBgOpacity = (int)(this.backgroundOpacity * 255.0F);
               this.saveOnRelease = true;
               break;
            case "rgbspeed": {
               int speedTrackX = x + 95;
               int speedTrackW = 165;
               float r = Math.max(0.0F, Math.min(1.0F, (float)(mx - speedTrackX) / speedTrackW));
               VoidCyanClient.rgbSpeed = 1 + Math.round(r * 9.0F);
               this.saveOnRelease = true;
               break;
            }
            case "red": {
               int cardY = y + 40 - this.scrollOffset;
               int sliderBaseX = x + 12 + 46;
               int sliderW = 180;
               this.colorPickerR = (int)((mx - sliderBaseX) / sliderW * 255.0);
               this.colorPickerR = Math.max(0, Math.min(255, this.colorPickerR));
               VoidCyanClient.primaryColorR = this.colorPickerR;
               this.updateThemeColors();
               break;
            }
            case "green": {
               int sliderBaseX = x + 12 + 46;
               int sliderW = 180;
               this.colorPickerG = (int)((mx - sliderBaseX) / sliderW * 255.0);
               this.colorPickerG = Math.max(0, Math.min(255, this.colorPickerG));
               VoidCyanClient.primaryColorG = this.colorPickerG;
               this.updateThemeColors();
               break;
            }
            case "blue": {
               int sliderBaseX = x + 12 + 46;
               int sliderW = 180;
               this.colorPickerB = (int)((mx - sliderBaseX) / sliderW * 255.0);
               this.colorPickerB = Math.max(0, Math.min(255, this.colorPickerB));
               VoidCyanClient.primaryColorB = this.colorPickerB;
               this.updateThemeColors();
               break;
            }
            case "anim": {
               int sliderBaseX = x + 12;
               int sliderW = 250;
               double norm = (mx - sliderBaseX) / sliderW;
               norm = Math.max(0.0, Math.min(1.0, norm));
               VoidCyanClient.guiAnimationDurationMs = (int)(norm * 2000.0);
               this.saveOnRelease = true;
               break;
            }
            case "scale": {
               int sliderBaseX = x + 12;
               int sliderW = 250;
               double norm = (mx - sliderBaseX) / sliderW;
               norm = Math.max(0.0, Math.min(1.0, norm));
               float newScale = 0.5F + (float)norm * 1.5F;
               newScale = Math.round(newScale * 10.0F) / 10.0F;
               VoidCyanClient.clickGuiScale = newScale * GuiScaleManager.CLICK_GUI_SCALE_BASE;
               this.saveOnRelease = true;
               break;
            }
            case "searchdark": {
               double norm = Math.max(0.0, Math.min(1.0, (mx - (x + 12)) / 250.0));
               VoidCyanClient.containerSearchDarkness = 10 + (int)Math.round(norm * 90.0);
               this.saveOnRelease = true;
               break;
            }
            case "hudfps": {
               OptimizeManager.hudFpsLimit = hudFpsFromSlider((mx - (x + 12)) / 250.0);
               com.voidcyan.client.module.HudFrameCache.invalidate();
               this.saveOnRelease = true;
               break;
            }
            case "signdist": {
               int sliderBaseX = x + 12;
               int sliderW = 250;
               double norm = (mx - sliderBaseX) / sliderW;
               norm = Math.max(0.0, Math.min(1.0, norm));
               OptimizeManager.signTextDistance = 1 + (int)Math.round(norm * 127.0);
               this.saveOnRelease = true;
            }
         }

         return true;
      }
   }

   public boolean mouseReleased(Click click) {
      if (this.colorModal != null) {
         this.colorModal.mouseReleased();
         if (!this.colorModal.isOpen()) this.colorModal = null;
      }
      if (this.custPanel != null) this.custPanel.mouseReleased();
      if (this.inlineSettings != null) this.inlineSettings.releaseInline();
      this.draggingSlider = null;
      GuiAtmosphere.releaseSlider();
      if (this.cosmetics != null && this.cosmetics.release()) this.saveOnRelease = true;
      if (this.pendingGuiScale > 0.0F) {
         VoidCyanClient.clickGuiScale = this.pendingGuiScale * GuiScaleManager.CLICK_GUI_SCALE_BASE;
         this.pendingGuiScale = -1.0F;
         this.saveOnRelease = true;
      }
      this.isDraggingScrollbar = false;
      // Slider drags used to write the config on every mouse move; persist once when the drag ends instead.
      if (this.saveOnRelease) {
         this.saveOnRelease = false;
         VoidCyanClient.saveConfig();
      }
      return super.mouseReleased(GuiScaleManager.toLogical(click));
   }

   private boolean handleModulesClick(double mouseX, double mouseY, int x, int y, int width) {
      // Header geometry must mirror renderAnimatedModulesTab exactly.
      int headerY = y - 2;
      int searchPillW = GuiLook.showSearch ? GuiLook.searchW(width) : 0;
      int searchPillH = Math.max(10, GuiLook.searchHeight);
      int searchPillX = x + width - searchPillW;
      int searchPillY = headerY - 3;
      int chipH = Math.max(10, GuiLook.chipHeight), chipY = searchPillY + (searchPillH - chipH) / 2;
      int clearX = searchPillX + searchPillW - 14;
      int azW = GuiStyle.chipWidth(this.textRenderer, "A-Z");
      int enW = GuiStyle.chipWidth(this.textRenderer, "Enabled");
      int azX = searchPillX - azW - 8;
      int enX = azX - enW - 6;

      // A-Z chip.
      if (!this.moduleRightClick && GuiLook.showSortButtons && GuiStyle.inRect(mouseX, mouseY, azX, chipY, azW, chipH)) {
         this.sortAZ = !this.sortAZ;
         this.scrollOffset = 0;
         this.targetScrollOffset = 0;
         return true;
      }

      // Enabled chip.
      if (!this.moduleRightClick && GuiLook.showSortButtons && GuiStyle.inRect(mouseX, mouseY, enX, chipY, enW, chipH)) {
         this.filterEnabled = !this.filterEnabled;
         this.scrollOffset = 0;
         this.targetScrollOffset = 0;
         return true;
      }

      // Search pill.
      if (!this.moduleRightClick && GuiLook.showSearch && GuiStyle.inRect(mouseX, mouseY, searchPillX, searchPillY, searchPillW, searchPillH)) {
         if (!this.moduleSearchInput.isEmpty()
               && mouseX >= clearX && mouseX <= clearX + 10 && mouseY >= searchPillY + 5 && mouseY <= searchPillY + 15) {
            this.moduleSearchInput = "";
            this.scrollOffset = 0;
            this.targetScrollOffset = 0;
            return true;
         }

         this.isModuleSearchFocused = true;
         this.textCursor = this.moduleSearchInput.length();
         return true;
      }

      this.isModuleSearchFocused = false;

      // Category chips row.
      int chipsY = searchPillY + searchPillH + 8;
      int chipsRowY = chipsY;
      int chipCursor = x;

      for (int ci = 0; ci < MODULE_CATEGORIES.length && !GuiStyle.square(); ci++) {
         String cat = MODULE_CATEGORIES[ci];
         int cw = GuiStyle.chipWidth(this.textRenderer, cat);
         if (!this.moduleRightClick && GuiStyle.inRect(mouseX, mouseY, chipCursor, chipsRowY, cw, Math.max(10, GuiLook.chipHeight))) {
            this.selectedModuleCategory = this.selectedModuleCategory.equals(cat) ? "All" : cat;
            this.scrollOffset = 0;
            this.targetScrollOffset = 0;
            return true;
         }

         chipCursor += cw + 6;
      }

      // Module cards.
      int listStartY = chipsRowY + Math.max(10, GuiLook.chipHeight) + 4;
      int cardGap = GuiStyle.square() ? 6 : 8;
      int cardH = this.moduleCardH;
      int cardW = this.moduleCardW;
      if (mouseY < listStartY || mouseY >= this.moduleListBottom) return false;

      for (ClickGuiScreen.ModuleInfo module : this.getVisibleModules()) {
         int cX = (int)module.currentX;
         int cY = (int)module.currentY;
         if (mouseX >= cX && mouseX <= cX + cardW && mouseY >= cY && mouseY <= cY + cardH) {
            if (this.moduleRightClick) {
               if (module.openSettings != null) this.openModuleSettings(module, cX, cY, cardW, cardH);
               return true;
            }
            // Reset pill.
            if (module.resetHudPosition != null) {
               int rW = 42;
               int rH = 16;
               int rX = cX + cardW - rW - resetOffset();
               int rY = cY + (cardH - rH) / 2;
               if (GuiStyle.inRect(mouseX, mouseY, rX, rY, rW, rH)) {
                  module.resetHudPosition.run();
                  return true;
               }
            }

            // Toggle switch region: only clicking the switch itself toggles.
            int tglW = Math.round(40 * GuiLook.toggleWK()), tglH = Math.max(16, Math.round(16 * GuiLook.toggleHK()));
            int tglX = cX + cardW - 18 - tglW;
            int tglY = cY + (cardH - tglH) / 2;
            boolean chevHit = GuiStyle.square() && module.openSettings != null && mouseX >= cX + cardW - 18;
            if (!chevHit && GuiStyle.inRect(mouseX, mouseY, tglX, tglY, tglW, tglH)) {
               if (VoidCyanClient.isSafeModeBlocked(module.name) && !module.enabled) {
                  VoidCyanClient.showSafeModeBlockedNotification(module.name);
                  return true;
               }

               module.toggle.run();
               module.enabled = !module.enabled;
               com.voidcyan.client.module.IslandHud.moduleToggled(module.name, module.enabled);
               VoidCyanClient.markConfigDirty();
               return true;
            }

            // Anywhere else on the card opens its settings (falls back to toggle
            // for modules without a settings screen).
            if (module.openSettings != null) {
               this.openModuleSettings(module, cX, cY, cardW, cardH);
            } else {
               if (VoidCyanClient.isSafeModeBlocked(module.name) && !module.enabled) {
                  VoidCyanClient.showSafeModeBlockedNotification(module.name);
               } else {
                  module.toggle.run();
                  module.enabled = !module.enabled;
                  com.voidcyan.client.module.IslandHud.moduleToggled(module.name, module.enabled);
                  VoidCyanClient.markConfigDirty();
               }
            }

            return true;
         }
      }

      return false;
   }

   private boolean handleScreenshotsClick(double mouseX, double mouseY, int x, int y, int width) {
      if (this.screenshots.isEmpty()) {
         return false;
      } else {
         ClickGuiScreen.Screenshot selectedScreenshot = this.getSelectedScreenshot();
         if (selectedScreenshot == null) {
            return false;
         } else {
            int maxAvailableHeight = (GuiStyle.square() ? this.windowY + this.windowH : this.height) - y - 20;
            if (maxAvailableHeight < 150) {
               maxAvailableHeight = 150;
            }

            // Must match renderAnimatedScreenshotsTab exactly.
            int listX = x + 20;
            int listY = y + 30;
            int listWidth = (width - 60) * 3 / 8;
            int listHeight = maxAvailableHeight - 30;
            int previewX = listX + listWidth + 16;
            int previewY = listY;
            int previewWidth = width - listWidth - 16 - 40;
            int searchBarHeight = 28;
            int buttonHeight = 28;
            int controlsTotalHeight = searchBarHeight + 8 + buttonHeight + 8 + buttonHeight;
            int previewHeight = Math.max(80, listHeight - controlsTotalHeight);
            int searchBarY = previewY + previewHeight + 8;
            int copyButtonY = searchBarY + searchBarHeight + 8;
            int deleteButtonY = copyButtonY + buttonHeight + 8;
            if (mouseX >= listX && mouseX <= listX + listWidth && mouseY >= listY && mouseY <= listY + listHeight) {
               int itemHeight = 35;
               int itemY = listY + 40;
               int itemSpacing = 5;

               for (int i = 0; i < this.screenshots.size() && i < 10; i++) {
                  if (itemY + itemHeight <= listY + listHeight - 10 && mouseY >= itemY && mouseY <= itemY + itemHeight) {
                     long currentTime = System.currentTimeMillis();
                     ClickGuiScreen.Screenshot clicked = this.screenshots.get(i);
                     if (i == this.lastClickedScreenshotIndex && currentTime - this.lastScreenshotClickTime < 500L) {
                        this.screenshotSearchInput = clicked.editableName;
                        this.isScreenshotSearchFocused = true;
                     } else if (i != this.lastClickedScreenshotIndex) {
                        this.screenshotSearchInput = clicked.editableName;
                     }

                     this.lastScreenshotClickTime = currentTime;
                     this.lastClickedScreenshotIndex = i;
                     this.screenshots.remove(i);
                     this.screenshots.add(0, clicked);
                     return true;
                  }

                  itemY += itemHeight + itemSpacing;
               }
            }

            if (mouseX >= previewX && mouseX <= previewX + previewWidth && mouseY >= searchBarY && mouseY <= searchBarY + searchBarHeight) {
               if (!this.isScreenshotSearchFocused && this.screenshotSearchInput.isEmpty()) {
                  this.screenshotSearchInput = selectedScreenshot.editableName;
               }

               this.isScreenshotSearchFocused = true;
               return true;
            } else {
               boolean clickingButtons = mouseX >= previewX
                  && mouseX <= previewX + previewWidth
                  && mouseY >= searchBarY
                  && mouseY <= deleteButtonY + buttonHeight;
               if (!clickingButtons) {
                  this.isScreenshotSearchFocused = false;
               }

               if (mouseX >= previewX && mouseX <= previewX + previewWidth && mouseY >= copyButtonY && mouseY <= copyButtonY + buttonHeight) {
                  try {
                     File bgFolder = new File(MinecraftClient.getInstance().runDirectory, "voidcyan/background");
                     if (!bgFolder.exists()) {
                        bgFolder.mkdirs();
                     }

                     Files.copy(
                        selectedScreenshot.file.toPath(), new File(bgFolder, selectedScreenshot.file.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING
                     );
                     VoidCyanClient.activeNotifications.add(new Notification("Copied " + selectedScreenshot.name + " to backgrounds!", 3000L));
                     this.screenshotSearchInput = "COPIED!";
                     this.isScreenshotSearchFocused = false;
                     this.initBackgroundFiles();
                  } catch (Exception var37) {
                     var37.printStackTrace();
                     this.screenshotSearchInput = "FAILED TO COPY!";
                  }

                  return true;
               } else if (mouseX >= previewX + previewWidth / 2 + 3 && mouseX <= previewX + previewWidth && mouseY >= deleteButtonY && mouseY <= deleteButtonY + buttonHeight) {
                  this.client.setScreen(new BackgroundEditorScreen(this, selectedScreenshot.file));
                  return true;
               } else if (mouseX >= previewX && mouseX <= previewX + previewWidth / 2 - 3 && mouseY >= deleteButtonY && mouseY <= deleteButtonY + buttonHeight) {
                  long nowMs = System.currentTimeMillis();
                  if (this.deleteArmedFile != selectedScreenshot.file || nowMs - this.deleteArmedAt > 3000L) {
                     this.deleteArmedFile = selectedScreenshot.file;
                     this.deleteArmedAt = nowMs;
                     VoidCyanClient.activeNotifications.add(new Notification("Click Delete again to permanently delete", 3000L));
                     return true;
                  }
                  this.deleteArmedFile = null;
                  if (selectedScreenshot.file.delete()) {
                     this.screenshots.remove(selectedScreenshot);
                     this.screenshotSearchInput = "";
                     this.isScreenshotSearchFocused = false;
                     VoidCyanClient.activeNotifications.add(new Notification("Deleted screenshot", 3000L));
                  }

                  return true;
               } else {
                  return false;
               }
            }
         }
      }
   }

   private boolean handleBackgroundsClick(double mouseX, double mouseY, int x, int y, int width) {
      int buttonY = y + 20;
      int buttonSpacing = 10;
      int buttonWidth = Math.min(120, (width - buttonSpacing) / 2);
      int buttonHeight = 25;
      if (mouseY >= buttonY && mouseY <= buttonY + buttonHeight) {
         if (mouseX >= x && mouseX <= x + buttonWidth) {
            VoidCyanClient.clickGuiBgEnabled = !VoidCyanClient.clickGuiBgEnabled;
            VoidCyanClient.saveConfig();
            return true;
         }

         if (mouseX >= x + buttonWidth + buttonSpacing && mouseX <= x + buttonWidth * 2 + buttonSpacing) {
            VoidCyanClient.editGuiBgEnabled = !VoidCyanClient.editGuiBgEnabled;
            VoidCyanClient.saveConfig();
            return true;
         }
      }

      int row2Y = buttonY + buttonHeight + buttonSpacing;
      if (mouseY >= row2Y && mouseY <= row2Y + buttonHeight) {
         if (mouseX >= x && mouseX <= x + buttonWidth) {
            try {
               Desktop.getDesktop().open(new File(MinecraftClient.getInstance().runDirectory, "voidcyan/background"));
            } catch (Exception var30) {
            }

            return true;
         }

         if (mouseX >= x + (buttonWidth + buttonSpacing) * 2 && mouseX <= x + (buttonWidth + buttonSpacing) * 2 + buttonWidth) {
            this.client.setScreen(new BackgroundEditorScreen(this));
            return true;
         }

         if (mouseX >= x + buttonWidth + buttonSpacing && mouseX <= x + buttonWidth * 2 + buttonSpacing) {
            this.initBackgroundFiles();

            for (NativeImageBackedTexture tex : this.backgroundTextureObjects.values()) {
               try {
                  tex.close();
               } catch (Exception var32) {
               }
            }

            for (AnimatedTexture tex : this.previewAnimatedTextures.values()) {
               try {
                  tex.close();
               } catch (Exception var31) {
               }
            }

            this.previewAnimatedTextures.clear();
            this.backgroundTextures.clear();
            this.backgroundDimensions.clear();
            this.backgroundTextureObjects.clear();
            this.selectedBackgroundIndex = -1;
            return true;
         }
      }

      if (this.backgroundFiles.isEmpty()) {
         return false;
      } else {
         int maxAvailableHeight = (GuiStyle.square() ? this.windowY + this.windowH : this.height) - y - 20;
         if (maxAvailableHeight < 150) {
            maxAvailableHeight = 150;
         }

         int listX = x + 20;
         int listY = y + 90;
         int listWidth = (width - 60) / 2;
         int listHeight = maxAvailableHeight - 90;
         int previewX = listX + listWidth + 20;
         int previewWidth = width - listWidth - 60;
         int controlsTotalHeight = 90;
         int previewHeight = listHeight - controlsTotalHeight - 10;
         if (previewHeight < 50) {
            previewHeight = 50;
         }

         int controlsY = listY + previewHeight + 10;
         if (mouseX >= listX && mouseX <= listX + listWidth && mouseY >= listY && mouseY <= listY + listHeight) {
            int itemHeight = 25;
            int itemY = listY + 40;
            int itemSpacing = 2;

            for (int i = 0; i < this.backgroundFiles.size() && i < 15; i++) {
               if (itemY + itemHeight <= listY + listHeight - 10 && mouseY >= itemY && mouseY <= itemY + itemHeight) {
                  this.selectedBackgroundIndex = i;
                  return true;
               }

               itemY += itemHeight + itemSpacing;
            }
         }

         if (mouseX >= previewX && mouseX <= previewX + previewWidth) {
            int trackX = previewX + 80;
            int trackWidth = previewWidth - 80 - 50;
            if (mouseY >= controlsY && mouseY <= controlsY + 25 && mouseX >= trackX && mouseX <= trackX + trackWidth) {
               this.draggingSlider = "opacity";
               this.backgroundOpacity = 1.0F - (float)(mouseX - trackX) / trackWidth;
               this.backgroundOpacity = Math.max(0.0F, Math.min(1.0F, this.backgroundOpacity));
               VoidCyanClient.guiBgOpacity = (int)(this.backgroundOpacity * 255.0F);
               VoidCyanClient.saveConfig();
               return true;
            }

            int setBgY = controlsY + 40;
            if (mouseX >= previewX && mouseX <= previewX + previewWidth && mouseY >= setBgY && mouseY <= setBgY + 35) {
               if (this.selectedBackgroundIndex >= 0 && this.selectedBackgroundIndex < this.backgroundFiles.size()) {
                  ClickGuiScreen.BackgroundFile selected = this.backgroundFiles.get(this.selectedBackgroundIndex);
                  VoidCyanClient.guiBackgroundImagePath = selected.file.getAbsolutePath();
                  VoidCyanClient.saveConfig();
                  VoidCyanClient.updateMainBackground();
               }

               return true;
            }
         }

         return false;
      }
   }

   private void openThemePicker() {
      int argb = 0xFF000000 | this.colorPickerR << 16 | this.colorPickerG << 8 | this.colorPickerB;
      this.clearTextFocus();
      this.colorModal = new ColorPickerModal(
         this.windowX + this.windowW / 2,
         this.windowY + this.windowH / 2,
         argb,
         "Theme & Colors",
         "Pick the client theme color",
         applied -> {
            this.colorPickerR = applied >> 16 & 0xFF;
            this.colorPickerG = applied >> 8 & 0xFF;
            this.colorPickerB = applied & 0xFF;
            VoidCyanClient.colorTheme = "Custom";
            VoidCyanClient.primaryColorR = this.colorPickerR;
            VoidCyanClient.primaryColorG = this.colorPickerG;
            VoidCyanClient.primaryColorB = this.colorPickerB;
            this.updateThemeColors();
            VoidCyanClient.saveConfig();
         }
      );
   }

   /** Sidebar / page icon for a tab (the Optimize tab has its own bolt icon). */
   private static int tabIconIndex(int tab) {
      return tab == 8 ? VcIcons.SHIRT : tab == 7 ? VcIcons.WINDOW : tab;
   }

   // ---- Optimize tab: collapsible sections (open like the Cool GUI's module dropdowns) ----

   private interface OptRow {
   }

   private record OptToggle(String name, String desc, java.util.function.BooleanSupplier get, Runnable flip) implements OptRow {
   }

   private record OptSlider(String name, Supplier<String> value, java.util.function.DoubleSupplier ratio, java.util.function.DoubleConsumer set) implements OptRow {
   }

   private record OptButton(String name, String desc, String label, Runnable action) implements OptRow {
   }

   private record OptMemory() implements OptRow {
   }

   /** "‹ value ›" picker: the left half steps back, the rest steps forward. */
   private record OptCycle(String name, String desc, Supplier<String> value, Runnable prev, Runnable next) implements OptRow {
   }

   @FunctionalInterface
   private interface OptDraw {
      void draw(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive);
   }

   /** Row that draws itself (and records its own click areas) for things that don't fit a toggle or slider. */
   private record OptCustom(java.util.function.IntSupplier height, OptDraw draw) implements OptRow {
   }

   private record OptSection(String title, String tag, String desc, int icon, List<OptRow> rows) {
   }

   private record OptHit(int x, int y, int w, int h, Runnable action, boolean anyButton) {
      OptHit(int x, int y, int w, int h, Runnable action) {
         this(x, y, w, h, action, false);
      }
   }

   private record OptSliderHit(int x, int y, int w, java.util.function.DoubleConsumer set) {
   }

   private List<OptSection> optSections;
   // Open state per section title, so every page keeps its own dropdowns.
   private final java.util.Map<String, Boolean> secOpen = new java.util.HashMap<>();
   private final java.util.Map<String, Float> secAnim = new java.util.HashMap<>();
   private double optClickX, optClickY;
   private int optClickButton;
   private float pendingGuiScale = -1.0F;
   private int optClipTop, optClipBottom;
   private int optSectionHitStart;
   private final List<OptHit> optHits = new ArrayList<>();
   private final List<OptSliderHit> optSliderHits = new ArrayList<>();
   private java.util.function.DoubleConsumer optDragSet;
   private int optDragX;
   private int optDragW;
   private int optContentH = 0;
   private String optStatus = "";
   private long optStatusAt = 0L;
   private long benchConfirmAt = 0L;

   /** Slider 0..1 -> value in `step`s up to `max`; below `min` means Off (0). */
   private static List<OptRow> concat(List<OptRow> a, List<OptRow> b) {
      List<OptRow> out = new ArrayList<>(a);
      out.addAll(b);
      return out;
   }

   private static int stepSlider(double norm, int step, int max, int min) {
      int v = (int)Math.round(Math.max(0.0, Math.min(1.0, norm)) * (max / (double)step)) * step;
      return v < min ? 0 : v;
   }

   private static OptToggle optOld(int i) {
      return new OptToggle(OPT_TITLES[i], OPT_DESCS[i], () -> optValue(i), () -> optToggle(i));
   }

   private static String offOr(int v, String unit) {
      return v <= 0 ? "Off" : v + unit;
   }

   private List<OptSection> optSections() {
      if (this.optSections != null) return this.optSections;
      List<OptSection> s = new ArrayList<>();
      s.add(new OptSection("Benchmark", "TEST", "A flythrough like in games: your FPS, slowest scene, what to change", VcIcons.CHART, List.of(
         new OptButton("Run Benchmark", "10 scenes in a test world, about 1.5 min", "Run", () -> {
            long now = System.currentTimeMillis();
            if (this.client.world != null && now - this.benchConfirmAt > 5000L) {
               // Leaving a server is a big step: one more click to be sure
               this.benchConfirmAt = now;
               this.optStatus = "Click Run again: leaves this world for about a minute and a half, then one click brings you back";
               this.optStatusAt = now;
               return;
            }
            this.benchConfirmAt = 0L;
            this.client.setScreen(null);
            com.voidcyan.client.module.Benchmark.start();
         }),
         new OptButton("Unoptimized vs Optimized", "Runs it twice and shows the gain, about 4 min", "Compare", () -> {
            long now = System.currentTimeMillis();
            if (this.client.world != null && now - this.benchConfirmAt > 5000L) {
               this.benchConfirmAt = now;
               this.optStatus = "Click Compare again: leaves this world for about four minutes, then one click brings you back";
               this.optStatusAt = now;
               return;
            }
            this.benchConfirmAt = 0L;
            this.client.setScreen(null);
            com.voidcyan.client.module.Benchmark.startCompare();
         }),
         new OptButton("Optimized Preset", "Turns on the recommended FPS settings (players and TNT stay visible)", "Apply", () -> {
            OptimizeManager.applyOptimized();
            VoidCyanClient.saveConfig();
            this.optStatus = "Optimized preset applied";
            this.optStatusAt = System.currentTimeMillis();
         }),
         new OptButton("Max FPS Preset", "Optimized plus an 8 chunk view cap, tighter distances, adaptive quality", "Apply", () -> {
            OptimizeManager.applyMaxFps();
            VoidCyanClient.saveConfig();
            this.optStatus = "Max FPS preset applied: view distance capped at " + OptimizeManager.renderDistanceCap + " chunks";
            this.optStatusAt = System.currentTimeMillis();
         }),
         new OptButton("Video Boost", "Cheap vanilla video settings: fast leaves, no smooth lighting, no VSync", "Apply", () -> {
            this.optStatus = com.voidcyan.client.OptimizeVideo.apply() ? "Video boost applied. Restore Video puts your settings back" : "Video boost needs the game running";
            this.optStatusAt = System.currentTimeMillis();
            VoidCyanClient.saveConfig();
         }),
         new OptButton("Restore Video", "Puts back the video settings from before the boost", "Restore", () -> {
            this.optStatus = com.voidcyan.client.OptimizeVideo.restore() ? "Video settings restored" : "Nothing to restore";
            this.optStatusAt = System.currentTimeMillis();
            VoidCyanClient.saveConfig();
         }),
         new OptButton("Results", "Your runs, slowest scenes and tips", "Open", () -> this.client.setScreen(new BenchmarkScreen(this)))
      )));
      s.add(new OptSection("Frame Rate", "CPU + GPU", "View distance, adaptive quality and FPS caps", VcIcons.GAUGE, List.of(
         new OptSlider("View Distance Cap", () -> offOr(OptimizeManager.renderDistanceCap, " chunks (overrides video settings)"), () -> OptimizeManager.renderDistanceCap / 32.0,
            v -> OptimizeManager.renderDistanceCap = stepSlider(v, 2, 32, 2)),
         new OptSlider("Adaptive Quality", () -> OptimizeManager.adaptiveTargetFps <= 0 ? "Off" : "Hold " + OptimizeManager.adaptiveTargetFps + " FPS (now "
               + Math.round(OptimizeManager.adaptiveScale * 100.0F) + "% detail)", () -> OptimizeManager.adaptiveTargetFps / 240.0,
            v -> OptimizeManager.adaptiveTargetFps = stepSlider(v, 10, 240, 30)),
         new OptSlider("HUD FPS Limit", () -> offOr(OptimizeManager.hudFpsLimit, " FPS"), () -> hudFpsToSlider(OptimizeManager.hudFpsLimit), v -> {
            OptimizeManager.hudFpsLimit = hudFpsFromSlider(v);
            com.voidcyan.client.module.HudFrameCache.invalidate();
         }),
         new OptSlider("Unfocused FPS", () -> offOr(OptimizeManager.unfocusedFps, " FPS when tabbed out"), () -> OptimizeManager.unfocusedFps / 60.0,
            v -> OptimizeManager.unfocusedFps = stepSlider(v, 5, 60, 5)),
         new OptSlider("AFK FPS", () -> offOr(OptimizeManager.afkFps, " FPS after 30s without input"), () -> OptimizeManager.afkFps / 60.0,
            v -> OptimizeManager.afkFps = stepSlider(v, 5, 60, 5))
      )));
      s.add(new OptSection("Entities", "CPU + GPU", "Skip entities you can't see or don't need", VcIcons.PEOPLE, List.of(
         optOld(3), new OptToggle("Cull Hidden Mobs", "Mobs and animals behind walls", () -> OptimizeManager.cullHiddenMobs, () -> OptimizeManager.cullHiddenMobs = !OptimizeManager.cullHiddenMobs),
         new OptToggle("Cull Hidden Entities", "Armor stands, boats, frames, arrows behind walls", () -> OptimizeManager.cullHiddenEntities, () -> OptimizeManager.cullHiddenEntities = !OptimizeManager.cullHiddenEntities),
         optOld(0),
         new OptSlider("Entity Distance", () -> offOr(OptimizeManager.entityDistance, " blocks (players always shown)"), () -> OptimizeManager.entityDistance / 256.0,
            v -> OptimizeManager.entityDistance = stepSlider(v, 8, 256, 16)),
         new OptSlider("Name Tag Distance", () -> OptimizeManager.nameTagDistance <= 0 ? "Vanilla" : OptimizeManager.nameTagDistance + " blocks", () -> OptimizeManager.nameTagDistance / 64.0,
            v -> OptimizeManager.nameTagDistance = stepSlider(v, 4, 64, 8)),
         optOld(12), optOld(11), optOld(7), optOld(8), optOld(9), optOld(10)
      )));
      List<OptRow> blocks = new ArrayList<>();
      if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("obe")) {
         // OBE bakes chests / signs / beds into the chunk mesh, so they never reach the block entity renderer we cull.
         blocks.add(new OptCustom(() -> 34, (c, x, y, w, mx, my, a, interactive) -> {
            GuiStyle.roundedRect(c, x + 6, y + 3, w - 12, 28, 6, (int)(a * 0.22F) << 24 | 0xF0C040);
            GuiStyle.text(c, this.textRenderer, "!", x + 13, y + 13, a << 24 | 0xF0C040);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x + 22, y + 8);
            c.getMatrices().scale(0.75F, 0.75F);
            GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth("Optimized Block Entities is installed: it draws chests and signs as terrain,", (int)((w - 34) / 0.75F)), 0, 0, a << 24 | 0xFFFFFF);
            GuiStyle.text(c, this.textRenderer, this.textRenderer.trimToWidth("so Optimize Chests / Block Entity Distance can't hide them (they're already cheap).", (int)((w - 34) / 0.75F)), 0, 11, (int)(a * 0.7F) << 24 | 0xFFFFFF);
            c.getMatrices().popMatrix();
         }));
      }
      blocks.addAll(List.of(optOld(1), optOld(6), optOld(5), optOld(2)));
      s.add(new OptSection("Blocks", "GPU", "Chests, signs and other block entities", VcIcons.CUBE_AXES, concat(blocks, List.of(
         new OptSlider("Sign Text Distance", () -> OptimizeManager.signTextDistance + " blocks", () -> (OptimizeManager.signTextDistance - 1) / 127.0,
            v -> OptimizeManager.signTextDistance = 1 + (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 127.0)),
         new OptSlider("Block Entity Distance", () -> OptimizeManager.blockEntityDistance <= 0 ? "Vanilla (64)" : OptimizeManager.blockEntityDistance + " blocks",
            () -> OptimizeManager.blockEntityDistance / 64.0, v -> OptimizeManager.blockEntityDistance = stepSlider(v, 4, 64, 8)),
         new OptToggle("Cull Hidden Block Entities", "Signs, heads, shulkers, beds behind walls", () -> OptimizeManager.cullHiddenBlockEntities, () -> {
            OptimizeManager.cullHiddenBlockEntities = !OptimizeManager.cullHiddenBlockEntities;
            OptimizeManager.clearCache();
         }),
         optOld(14)
      ))));
      s.add(new OptSection("Particles & Sky", "GPU", "Particles, weather, clouds, animated textures", VcIcons.CLOUDS, List.of(
         new OptSlider("Particle Limit", () -> offOr(OptimizeManager.particleCapPerTick, " new per tick"), () -> OptimizeManager.particleCapPerTick / 500.0,
            v -> OptimizeManager.particleCapPerTick = stepSlider(v, 20, 500, 20)),
         new OptSlider("Particle Distance", () -> offOr(OptimizeManager.particleDistance, " blocks"), () -> OptimizeManager.particleDistance / 64.0,
            v -> OptimizeManager.particleDistance = stepSlider(v, 4, 64, 8)),
         new OptToggle("Hide Block Particles", "No block breaking / mining particles", () -> OptimizeManager.hideBlockParticles, () -> OptimizeManager.hideBlockParticles = !OptimizeManager.hideBlockParticles),
         new OptToggle("Hide Explosion Particles", "No explosion smoke or debris", () -> OptimizeManager.hideExplosionParticles, () -> OptimizeManager.hideExplosionParticles = !OptimizeManager.hideExplosionParticles),
         new OptToggle("Hide Weather", "No rain or snow, no rain sounds", () -> OptimizeManager.hideWeather, () -> OptimizeManager.hideWeather = !OptimizeManager.hideWeather),
         new OptToggle("Hide Clouds", "Clouds off without changing video settings", () -> OptimizeManager.hideClouds, () -> OptimizeManager.hideClouds = !OptimizeManager.hideClouds),
         new OptToggle("Freeze Texture Animations", "Water, lava, fire stop animating", () -> OptimizeManager.freezeTextureAnimations, () -> OptimizeManager.freezeTextureAnimations = !OptimizeManager.freezeTextureAnimations)
      )));
      s.add(new OptSection("Memory", "RAM", "See and free memory", VcIcons.CHIP, List.of(
         new OptMemory(),
         new OptButton("Free Memory", "Runs the garbage collector now", "Free", () -> {
            long freed = OptimizeManager.freeMemory();
            this.optStatus = "Freed " + freed + " MB";
            this.optStatusAt = System.currentTimeMillis();
         }),
         new OptToggle("Clean On Leave", "Free memory when you leave a server", () -> OptimizeManager.cleanOnLeave, () -> OptimizeManager.cleanOnLeave = !OptimizeManager.cleanOnLeave),
         optOld(13)
      )));
      s.add(new OptSection("Sound", "CPU", "Fewer sounds when something spams them", VcIcons.SPEAKER, List.of(optOld(4))));
      this.optSections = s;
      return s;
   }

   private static int optRowH(OptRow r) {
      if (r instanceof OptCustom c) return c.height().getAsInt();
      if (r instanceof OptSlider) return 32;
      if (r instanceof OptMemory) return 34;
      if (r instanceof OptButton) return 26;
      return 24;
   }

   // ---- Global Settings: sub-tabs on top, each a list of dropdown sections ----

   private static final String[] GLOBAL_TABS = {"Theme", "Animations & Looks", "Display", "Performance", "Customizability"};
   private static final int[] GLOBAL_TAB_ICONS = {VcIcons.BRUSH, VcIcons.BOUNCE, VcIcons.MONITOR, VcIcons.GAUGE, VcIcons.SHIRT};
   private int globalSubTab = 0;
   private long globalSubSwitchedAt = 0L;
   private float globalPillX = -1.0F;
   private float globalPillW = 0.0F;
   @SuppressWarnings("unchecked")
   private final List<OptSection>[] globalSecs = new List[GLOBAL_TABS.length];

   private void renderAnimatedGlobalSettingsTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.drawGlowText(context, "Global Settings", x, y, this.primaryColor, alpha);
      this.optHits.clear();
      this.optSliderHits.clear();
      int a = (int)(alpha * 255.0F);
      int primary = this.primaryColor & 0xFFFFFF;

      // Sub-tab bar right under the title; the highlight slides between tabs.
      int barY = y + 16;
      int barH = 20;
      int[] tabX = new int[GLOBAL_TABS.length];
      int[] tabW = new int[GLOBAL_TABS.length];
      int textSum = 0;
      for (String t : GLOBAL_TABS) textSum += this.textRenderer.getWidth(t);
      int tabPad = Math.max(10, Math.min(30, (width - 6 - textSum - 4 * (GLOBAL_TABS.length - 1)) / GLOBAL_TABS.length));
      boolean tabIcons = tabPad >= 24;
      int bx = x;
      for (int i = 0; i < GLOBAL_TABS.length; i++) {
         tabX[i] = bx;
         tabW[i] = this.textRenderer.getWidth(GLOBAL_TABS[i]) + tabPad;
         bx += tabW[i] + 4;
      }
      int barW = bx - 4 - x;
      GuiStyle.roundedRect(context, x - 3, barY - 3, barW + 6, barH + 6, 9, (int)(a * 0.5F) << 24 | GuiStyle.pal(0x0E0B14));
      GuiStyle.roundedOutline(context, x - 3, barY - 3, barW + 6, barH + 6, 9, (int)(a * 0.22F) << 24 | primary);
      // frameScale is elapsed ms / 16.667, so this settles in ~150 ms at any FPS.
      float k = 1.0F - (float)Math.exp(-0.018F * this.frameScale * 16.667F);
      if (this.globalPillX < 0.0F) {
         this.globalPillX = tabX[this.globalSubTab];
         this.globalPillW = tabW[this.globalSubTab];
      }
      this.globalPillX += (tabX[this.globalSubTab] - this.globalPillX) * k;
      this.globalPillW += (tabW[this.globalSubTab] - this.globalPillW) * k;
      GuiStyle.roundedRect(context, Math.round(this.globalPillX), barY, Math.round(this.globalPillW), barH, 7, (int)(a * 0.85F) << 24 | primary);
      for (int i = 0; i < GLOBAL_TABS.length; i++) {
         boolean sel = i == this.globalSubTab;
         boolean hov = !sel && GuiStyle.inRect(mouseX, mouseY, tabX[i], barY, tabW[i], barH);
         if (hov) GuiStyle.roundedRect(context, tabX[i], barY, tabW[i], barH, 7, (int)(a * 0.1F) << 24 | 0xFFFFFF);
         int col = sel ? a << 24 | 0xFFFFFF : (int)(a * (hov ? 0.95F : 0.6F)) << 24 | 0xFFFFFF;
         if (tabIcons) {
            GuiStyle.sidebarIcon(context, GLOBAL_TAB_ICONS[i], tabX[i] + 8, barY + 5, 10, col);
            GuiStyle.text(context, this.textRenderer, GLOBAL_TABS[i], tabX[i] + 22, barY + 6, col);
         } else {
            GuiStyle.textCentered(context, this.textRenderer, GLOBAL_TABS[i], tabX[i] + tabW[i] / 2, barY + 6, col);
         }
         final int idx = i;
         this.optHits.add(new OptHit(tabX[i], barY, tabW[i], barH, () -> {
            if (this.globalSubTab != idx) {
               this.globalSubTab = idx;
               this.globalSubSwitchedAt = System.currentTimeMillis();
               this.scrollOffset = 0;
               this.targetScrollOffset = 0;
               GuiTypeDropdown.close();
            }
         }));
      }

      // Sections, sliding up and fading in when the sub-tab changes.
      float in = this.easeOutCubic(Math.min(1.0F, (System.currentTimeMillis() - this.globalSubSwitchedAt) / 220.0F));
      int top = barY + barH + 6;
      int bottom = this.windowY + this.windowH - 14;
      context.enableScissor(x - 8, top, x + width + 8, bottom);
      int start = top + 6 + Math.round((1.0F - in) * 12.0F) - this.scrollOffset;
      int end = this.renderSections(context, mouseX, mouseY, x, start, width - 20, alpha * (0.15F + 0.85F * in), top, bottom, this.globalSections(this.globalSubTab));
      this.optContentH = end + this.scrollOffset - y;
      context.disableScissor();
   }

   private List<OptSection> globalSections(int page) {
      if (this.globalSecs[page] != null) return this.globalSecs[page];
      List<OptSection> s = new ArrayList<>();
      switch (page) {
         case 0 -> {
            s.add(new OptSection("Theme & Colors", "LOOK", "Client color, presets and RGB mode", VcIcons.BRUSH, List.of(
               new OptCycle("Theme", "Built-in color themes", () -> VoidCyanClient.colorTheme, () -> this.stepTheme(-1), () -> this.stepTheme(1)),
               new OptCustom(() -> 70, this::drawThemeSwatches),
               new OptToggle("RGB Mode", "Theme color cycles through the rainbow", () -> VoidCyanClient.rgbChromaEnabled, () -> {
                  VoidCyanClient.rgbChromaEnabled = !VoidCyanClient.rgbChromaEnabled;
                  this.updateThemeColors();
               }),
               new OptSlider("RGB Speed", () -> String.valueOf(VoidCyanClient.rgbSpeed), () -> (VoidCyanClient.rgbSpeed - 1) / 9.0,
                  v -> VoidCyanClient.rgbSpeed = 1 + (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 9.0))
            )));
            s.add(new OptSection("Safe Mode", "SAFE", "For servers that don't allow info mods", VcIcons.SHIELD, List.of(
               new OptToggle("Safe Mode", "Locks Health Indicators, Name Tag Items and Target HUD off", () -> VoidCyanClient.safeModeEnabled,
                  () -> this.setSafeMode(!VoidCyanClient.safeModeEnabled))
            )));
         }
         case 1 -> {
            s.add(new OptSection("GUI", "LOOK", "Which GUI opens, its size and keys", VcIcons.WINDOW, List.of(
               new OptCustom(() -> 26, this::drawGuiTypeRow),
               new OptSlider("Click GUI Scale", () -> String.format("%.1fx", this.pendingGuiScale > 0.0F ? this.pendingGuiScale : VoidCyanClient.clickGuiScale / GuiScaleManager.CLICK_GUI_SCALE_BASE),
                  () -> ((this.pendingGuiScale > 0.0F ? this.pendingGuiScale : VoidCyanClient.clickGuiScale / GuiScaleManager.CLICK_GUI_SCALE_BASE) - 0.5) / 1.5,
                  // Applied when the mouse is released: changing the scale mid-drag moves the slider under the cursor.
                  v -> this.pendingGuiScale = Math.round((0.5F + (float)Math.max(0.0, Math.min(1.0, v)) * 1.5F) * 10.0F) / 10.0F),
               new OptCustom(() -> 26, this::drawEditKeyRow)
            )));
            s.add(new OptSection("Animations", "MOTION", "How fast the GUI opens and moves", VcIcons.BOUNCE, List.of(
               new OptSlider("GUI Animation Duration", () -> VoidCyanClient.guiAnimationDurationMs + " ms", () -> VoidCyanClient.guiAnimationDurationMs / 2000.0,
                  v -> VoidCyanClient.guiAnimationDurationMs = (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 200.0) * 10),
               new OptToggle("Notification Animations", "Notifications slide in and out", () -> VoidCyanClient.isNotificationsAnimEnabled,
                  () -> VoidCyanClient.isNotificationsAnimEnabled = !VoidCyanClient.isNotificationsAnimEnabled),
               new OptToggle("Smooth Zoom", "Zoom eases in instead of snapping", () -> VoidCyanClient.zoomSmoothAnimation,
                  () -> VoidCyanClient.zoomSmoothAnimation = !VoidCyanClient.zoomSmoothAnimation)
            )));
            s.add(new OptSection("Font", "TEXT", "A modern font for the whole game", VcIcons.NOTES, List.of(
               new OptCustom(ClickGuiScreen::fontChipsHeight, this::drawFontChips),
               new OptCycle("Font", ClientFonts.NAMES.length + " fonts for menus, chat, the HUD and the whole game", () -> ClientFonts.NAMES[ClientFonts.font],
                  () -> ClientFonts.step(-1), () -> ClientFonts.step(1)),
               new OptToggle("Font Outside VoidCyan", "Off: only VoidCyan's menus use the font; chat, the HUD and Minecraft's screens keep Minecraft's",
                  () -> ClientFonts.everywhere, () -> ClientFonts.everywhere = !ClientFonts.everywhere)
            )));
            s.add(new OptSection("Main GUI", "GUI", "Size, transparency, glow, buttons and toggles of this window", VcIcons.WINDOW, List.of(
               new OptCycle("Theme", "Default, Glow, Glass, Minimal, Compact, Big Buttons, Solid, Bubbly, Sharp, Neon Pulse",
                  () -> GuiLook.preset >= 0 ? GuiLook.PRESETS[GuiLook.preset] : "Custom",
                  () -> GuiLook.applyPreset((Math.max(0, GuiLook.preset) + GuiLook.PRESETS.length - 1) % GuiLook.PRESETS.length),
                  () -> GuiLook.applyPreset((GuiLook.preset + 1) % GuiLook.PRESETS.length)),
               new OptSlider("Window Transparency", () -> (100 - GuiLook.windowOpacity) + "%", () -> (100 - GuiLook.windowOpacity) / 85.0, v -> {
                  GuiLook.windowOpacity = 100 - (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 85.0);
                  GuiLook.preset = -1;
               }),
               new OptSlider("Glow Strength", () -> GuiLook.glowStrength + "%", () -> GuiLook.glowStrength / 250.0, v -> {
                  GuiLook.glowStrength = (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 250.0);
                  GuiLook.preset = -1;
               }),
               new OptSlider("Toggle Size", () -> GuiLook.toggleScale + "%", () -> (GuiLook.toggleScale - 60) / 100.0, v -> {
                  GuiLook.toggleScale = 60 + (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 100.0);
                  GuiLook.preset = -1;
               }),
               new OptButton("Customize", "Window size, glow, button height, spacing, roundness, toggles and more", "Open",
                  () -> this.client.setScreen(new GuiLookScreen(this))),
               new OptButton("GUI Customizer", "Restyle each part of the GUI: materials, colors, fonts and text size", "Open", () -> {
                  if (GuiParts.editorMode == 1) this.targetTab = 0;
                  this.openCustomizer(GuiParts.BRAND);
               }),
               new OptCycle("Customizer Mode", "Right-click any part of the GUI. Side Preview: its own screen with the GUI beside it. Right-Click Panel: a panel slides in",
                  () -> GuiParts.MODES[GuiParts.editorMode],
                  () -> GuiParts.editorMode = (GuiParts.editorMode + GuiParts.MODES.length - 1) % GuiParts.MODES.length,
                  () -> GuiParts.editorMode = (GuiParts.editorMode + 1) % GuiParts.MODES.length)
            )));
            s.add(new OptSection("Settings Windows", "STYLE", "16 themes and 60+ options for every module's settings window", VcIcons.BRUSH, List.of(
               new OptCycle("Theme", "VoidCyan, Midnight, OLED, Glass, Paper, Terminal, Sakura and more",
                  () -> SettingsStyle.preset >= 0 ? SettingsStyle.PRESETS[SettingsStyle.preset] : "Custom",
                  () -> SettingsStyle.applyPreset((Math.max(0, SettingsStyle.preset) + SettingsStyle.PRESETS.length - 1) % SettingsStyle.PRESETS.length),
                  () -> SettingsStyle.applyPreset((SettingsStyle.preset + 1) % SettingsStyle.PRESETS.length)),
               new OptButton("Customize", "Colors, corners, toggles, sliders, text, header, animations and more", "Open",
                  () -> this.client.setScreen(new SettingsStyleScreen(this)))
            )));
            s.add(new OptSection("Click Sounds", "SOUND", "A sound on every click; pick one or add your own", VcIcons.SPEAKER, List.of(
               new OptToggle("Click Sounds", "Play a sound when you click", () -> ClickSounds.enabled, () -> ClickSounds.enabled = !ClickSounds.enabled),
               new OptCycle("Sound", "Built-in sounds and your own files", ClickSounds::label, () -> ClickSounds.step(-1), () -> ClickSounds.step(1)),
               new OptSlider("Volume", () -> ClickSounds.volume + "%", () -> ClickSounds.volume / 100.0,
                  v -> ClickSounds.volume = (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 100.0)),
               new OptCycle("Plays In", "VoidCyan's menus, every menu, or also clicks in game", () -> ClickSounds.SCOPES[ClickSounds.scope],
                  () -> ClickSounds.scope = (ClickSounds.scope + ClickSounds.SCOPES.length - 1) % ClickSounds.SCOPES.length,
                  () -> ClickSounds.scope = (ClickSounds.scope + 1) % ClickSounds.SCOPES.length),
               new OptToggle("Random Pitch", "Each click sounds slightly different", () -> ClickSounds.randomPitch,
                  () -> ClickSounds.randomPitch = !ClickSounds.randomPitch),
               new OptToggle("Replace Button Sound", "Minecraft's buttons use your click instead of their own", () -> ClickSounds.replaceVanilla,
                  () -> ClickSounds.replaceVanilla = !ClickSounds.replaceVanilla),
               new OptButton("Upload Your Own", ".wav, .mp3 or .ogg; it's copied in and picked", "Upload", ClickSounds::upload),
               new OptButton("Sounds Folder", "Drop sound files here, they show up under Sound", "Open", ClickSounds::openFolder),
               new OptButton("Test", "Hear the current click", "Play", ClickSounds::play)
            )));
            if (GuiAtmosphere.available()) {
               s.add(new OptSection("3D Atmosphere", "3D", "Animated backgrounds, light and depth", VcIcons.CUBE_AXES, List.of(
                  new OptCustom(GuiAtmosphere::cardHeight, this::drawAtmosphereRow)
               )));
            }
         }
         case 2 -> {
            s.add(new OptSection("Display Options", "HUD", "Overlays, particles and visuals", VcIcons.MONITOR, List.of(
               new OptButton("Overlay Settings", "HUD overlays and screen effects", "Open", () -> this.client.setScreen(new OverlaysSettingsScreen(this))),
               new OptButton("Particle Settings", "Hit and world particles", "Open", () -> this.client.setScreen(new ParticlesSettingsScreen(this))),
               new OptButton("Visual Settings", "Fog, sky and world visuals", "Open", () -> this.client.setScreen(new VisualSettingsScreen(this)))
            )));
            s.add(new OptSection("Tab List", "HUD", "How big the player list is when you hold Tab", VcIcons.PEOPLE, List.of(
               new OptSlider("Tab List Size", () -> Math.round(VoidCyanClient.tabListScale * 100.0F) + "%", () -> (VoidCyanClient.tabListScale - 0.3) / 1.2,
                  v -> VoidCyanClient.tabListScale = Math.round((0.3F + (float)Math.max(0.0, Math.min(1.0, v)) * 1.2F) * 20.0F) / 20.0F)
            )));
            s.add(new OptSection("Inventory", "SCREEN", "Container search and recipe book", VcIcons.BOXES, List.of(
               new OptToggle(VIS_TITLES[0], VIS_DESCS[0], () -> VoidCyanClient.isContainerSearchEnabled,
                  () -> VoidCyanClient.isContainerSearchEnabled = !VoidCyanClient.isContainerSearchEnabled),
               new OptToggle(VIS_TITLES[1], VIS_DESCS[1], () -> VoidCyanClient.inventoryRecipeRight,
                  () -> VoidCyanClient.inventoryRecipeRight = !VoidCyanClient.inventoryRecipeRight),
               new OptSlider("Search Darkness", () -> VoidCyanClient.containerSearchDarkness + "%", () -> (VoidCyanClient.containerSearchDarkness - 10) / 90.0,
                  v -> VoidCyanClient.containerSearchDarkness = 10 + (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * 90.0))
            )));
         }
         case 4 -> s.addAll(this.customSections());
         default -> s.addAll(this.optSections());
      }
      this.globalSecs[page] = s;
      return s;
   }

   // ---- Global Settings > Customizability: every main GUI and settings window style option ----

   private static final Runnable GL_EDIT = () -> GuiLook.preset = -1;
   private static final Runnable SS_EDIT = () -> SettingsStyle.preset = -1;

   private static Runnable edited(Runnable r, Runnable mark) {
      return () -> {
         r.run();
         mark.run();
      };
   }

   private static OptSlider intRow(String name, int min, int max, String unit, java.util.function.IntSupplier get, java.util.function.IntConsumer set, Runnable mark) {
      return new OptSlider(name, () -> get.getAsInt() + unit, () -> (get.getAsInt() - min) / (double)(max - min), v -> {
         set.accept(min + (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * (max - min)));
         mark.run();
      });
   }

   /** Slider whose far-left position means Auto (stored as -1). */
   private static OptSlider autoRow(String name, int min, int max, java.util.function.IntSupplier get, java.util.function.IntConsumer set, Runnable mark) {
      int n = max - min + 1;
      return new OptSlider(name, () -> get.getAsInt() < 0 ? "Auto" : String.valueOf(get.getAsInt()),
         () -> get.getAsInt() < 0 ? 0.0 : (get.getAsInt() - min + 1) / (double)n, v -> {
            int i = (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * n);
            set.accept(i <= 0 ? -1 : min + i - 1);
            mark.run();
         });
   }

   /** Slider where 0 means Auto and anything below lo snaps to it. */
   private static OptSlider zeroAutoRow(String name, int lo, int max, java.util.function.IntSupplier get, java.util.function.IntConsumer set, Runnable mark) {
      return new OptSlider(name, () -> get.getAsInt() <= 0 ? "Auto" : String.valueOf(get.getAsInt()), () -> get.getAsInt() / (double)max, v -> {
         int x = (int)Math.round(Math.max(0.0, Math.min(1.0, v)) * max);
         set.accept(x < lo ? 0 : x);
         mark.run();
      });
   }

   private static OptToggle boolRow(String name, String desc, java.util.function.BooleanSupplier get, Runnable flip, Runnable mark) {
      return new OptToggle(name, desc, get, edited(flip, mark));
   }

   private static OptCycle cycleRow(String name, String desc, String[] opts, java.util.function.IntSupplier get, java.util.function.IntConsumer set, Runnable mark) {
      int n = opts.length;
      return new OptCycle(name, desc, () -> opts[Math.max(0, Math.min(n - 1, get.getAsInt()))],
         edited(() -> set.accept((Math.max(0, get.getAsInt()) + n - 1) % n), mark), edited(() -> set.accept((Math.max(0, get.getAsInt()) + 1) % n), mark));
   }

   /** Color swatch (opens the picker); with an Auto chip when the color can be left automatic (-1). */
   private OptCustom colorRow(String name, String desc, java.util.function.IntSupplier get, java.util.function.IntConsumer set, int fallback, boolean autoable, Runnable mark) {
      return new OptCustom(() -> 24, (context, x, y, w, mouseX, mouseY, a, interactive) -> {
         this.drawRowLabel(context, name, desc, x, y - 1, w, a);
         int cur = get.getAsInt();
         boolean auto = autoable && cur < 0;
         int rgb = auto ? fallback : cur & 0xFFFFFF;
         int sx = x + w - 10 - 34, sy = y + 5;
         boolean sh = interactive && GuiStyle.inRect(mouseX, mouseY, sx, sy, 34, 14);
         Round.rect(context, sx, sy, 34, 14, 5, (int)(a * (auto ? 0.45F : 1.0F)) << 24 | rgb);
         Round.outline(context, sx, sy, 34, 14, 5, (int)(a * (sh ? 0.9F : 0.35F)) << 24 | 0xFFFFFF);
         if (interactive) this.optHits.add(new OptHit(sx, sy, 34, 14, () -> this.openColorRow(name, rgb, v -> {
            set.accept(v & 0xFFFFFF);
            mark.run();
         })));
         if (autoable) {
            int tw = this.textRenderer.getWidth("Auto") + 12, ax = sx - 6 - tw;
            boolean ah = interactive && GuiStyle.inRect(mouseX, mouseY, ax, sy, tw, 14);
            Round.rect(context, ax, sy, tw, 14, 7, auto ? (int)(a * 0.85F) << 24 | this.primaryColor & 0xFFFFFF : (int)(a * (ah ? 0.22F : 0.12F)) << 24 | 0xFFFFFF);
            GuiStyle.textCentered(context, this.textRenderer, "Auto", ax + tw / 2, sy + 3, (int)(a * (auto || ah ? 1.0F : 0.6F)) << 24 | 0xFFFFFF);
            if (interactive) this.optHits.add(new OptHit(ax, sy, tw, 14, () -> {
               set.accept(auto ? fallback : -1);
               mark.run();
            }));
         }
      });
   }

   /** Every look option of the Cards / Standard Client GUI, one section per group, plus themes and share codes. */
   private List<OptSection> altGuiSections(String gui, String tag, int icon, AltGuiScreen alt) {
      Runnable m = VoidCyanClient::markConfigDirty;
      String[] presets = alt.presets();
      int[] picked = {-1};
      Runnable applyPicked = () -> {
         alt.applyPreset(picked[0]);
         alt.sanitize();
         m.run();
      };
      List<OptSection> out = new ArrayList<>();
      out.add(new OptSection(gui, tag, "Themes, random looks and share codes", icon, List.of(
         new OptCycle(gui + " Theme", "Ready-made looks", () -> picked[0] >= 0 ? presets[picked[0]] : "Custom", () -> {
            picked[0] = (Math.max(0, picked[0]) + presets.length - 1) % presets.length;
            applyPicked.run();
         }, () -> {
            picked[0] = (picked[0] + 1) % presets.length;
            applyPicked.run();
         }),
         new OptButton("Random " + gui + " Look", "Random colors and sizes", "Roll", () -> {
            alt.randomize();
            picked[0] = -1;
            m.run();
         }),
         new OptButton("Copy " + gui + " Code", "Share your exact look", "Copy", () -> {
            this.client.keyboard.setClipboard(alt.lookCode());
            this.optSay(gui + " code copied to the clipboard");
         }),
         new OptButton("Paste " + gui + " Code", "Use a code from a friend", "Paste", () -> {
            String code = this.client.keyboard.getClipboard();
            if (code != null && alt.applyLookCode(code.trim())) {
               alt.sanitize();
               picked[0] = -1;
               m.run();
               this.optSay(gui + " look applied");
            } else {
               this.optSay("No " + gui + " code in the clipboard");
            }
         }),
         new OptButton("Reset " + gui + " Look", "Back to the defaults", "Reset", () -> {
            alt.resetLook();
            picked[0] = 0;
            m.run();
         })
      )));
      String head = "Options";
      List<OptRow> rows = new ArrayList<>();
      for (AltGuiScreen.Opt o : alt.options()) {
         if (o instanceof AltGuiScreen.Head h) {
            if (!rows.isEmpty()) out.add(new OptSection(gui + ": " + head, tag, head + " of the " + gui, icon, rows));
            head = h.name();
            rows = new ArrayList<>();
         } else if (o instanceof AltGuiScreen.Slide sl) {
            int step = Math.max(1, sl.step());
            rows.add(intRow(sl.name(), sl.min(), sl.max(), sl.unit(), sl.get(), v -> {
               int snapped = sl.min() + Math.round((v - sl.min()) / (float)step) * step;
               sl.set().accept(Math.max(sl.min(), Math.min(sl.max(), snapped)));
            }, m));
         } else if (o instanceof AltGuiScreen.Tog t) {
            rows.add(boolRow(t.name(), "", t.get(), t.flip(), m));
         } else if (o instanceof AltGuiScreen.Pick p) {
            rows.add(cycleRow(p.name(), "", p.choices(), p.get(), p.set(), m));
         } else if (o instanceof AltGuiScreen.Col col) {
            boolean autoable = col.auto() != null;
            int fallback = autoable ? col.auto().getAsInt() & 0xFFFFFF : Math.max(0, col.get().getAsInt()) & 0xFFFFFF;
            rows.add(this.colorRow(col.name(), autoable ? "Auto follows the look" : "", col.get(), col.set(), fallback, autoable, m));
         } else if (o instanceof AltGuiScreen.Act act) {
            rows.add(new OptButton(act.name(), "", "Go", edited(act.run(), m)));
         } else if (o instanceof AltGuiScreen.Txt tx) {
            rows.add(new OptCustom(() -> 24, (context, x, y, w, mouseX, mouseY, a, interactive) -> {
               String cur = tx.get().get();
               this.drawRowLabel(context, tx.name(), cur == null || cur.isEmpty() ? "(empty)" : "\"" + cur + "\"", x, y - 1, w, a);
               String[] labels = {"Clear", "Paste"};
               int bx = x + w - 10;
               for (int i = labels.length - 1; i >= 0; i--) {
                  int bw = this.textRenderer.getWidth(labels[i]) + 14;
                  bx -= bw;
                  boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, bx, y + 4, bw, 16);
                  Round.rect(context, bx, y + 4, bw, 16, 6, (int)(a * (hov ? 0.4F : 0.22F)) << 24 | (this.primaryColor & 0xFFFFFF));
                  GuiStyle.textCentered(context, this.textRenderer, labels[i], bx + bw / 2, y + 8, a << 24 | 0xFFFFFF);
                  int k = i;
                  if (interactive) this.optHits.add(new OptHit(bx, y + 4, bw, 16, () -> {
                     if (k == 0) {
                        tx.set().accept("");
                     } else {
                        String clip = this.client.keyboard.getClipboard();
                        if (clip != null) {
                           clip = clip.replaceAll("\s+", " ").trim();
                           tx.set().accept(clip.length() > tx.max() ? clip.substring(0, tx.max()) : clip);
                        }
                     }
                     m.run();
                  }));
                  bx -= 6;
               }
            }));
         }
      }
      if (!rows.isEmpty()) out.add(new OptSection(gui + ": " + head, tag, head + " of the " + gui, icon, rows));
      return out;
   }

   private void openColorRow(String name, int rgb, java.util.function.IntConsumer apply) {
      this.clearTextFocus();
      this.colorModal = new ColorPickerModal(this.windowX + this.windowW / 2, this.windowY + this.windowH / 2, 0xFF000000 | rgb, name, "Customizability", applied -> {
         apply.accept(applied);
         VoidCyanClient.saveConfig();
      });
   }

   private void optSay(String message) {
      this.optStatus = message;
      this.optStatusAt = System.currentTimeMillis();
   }

   /** Dev visual test: the Cosmetics wardrobe on one category. */
   void uiTestStage(float yaw, boolean scrollDown) {
      this.cosmeticsPanel().uiTestStage(yaw, scrollDown);
   }

   void uiTestRecolor(int category, int item) {
      this.currentTab = 8;
      this.targetTab = 8;
      this.cosmeticsPanel().uiTestRecolor(category, item);
   }

   /** Dev visual test: open on one top tab (0 Modules .. 8 Cosmetics). */
   void uiTestTab(int tab) {
      this.currentTab = tab;
      this.targetTab = tab;
   }

   /** Dev visual test: Extras on one sub tab. */
   void uiTestExtras(int sub, String typed) {
      this.currentTab = 7;
      this.targetTab = 7;
      this.extrasSubTab = sub;
      if (typed != null) this.skinPanel().uiTestInput(typed);
   }

   /** Dev visual test: My Sets with this saved set's name being typed (-1 = none). */
   void uiTestRename(int id) {
      this.cosmeticsPanel().uiTestRename(id);
   }

   void uiTestCosmetics(int category) {
      this.currentTab = 8;
      this.targetTab = 8;
      this.cosmeticsPanel().uiTestCategory(category);
   }

   /** Dev visual test: Cosmetics > Emotes with the emote picker open for a slot. */
   void uiTestEmotePicker(int slot) {
      this.cosmeticsPanel().uiTestEmotePicker(slot);
   }

   /** Dev test: Global Settings > Performance with only `openSection` open (null = all closed), scrolled to the top. */
   void uiTestPerformance(String openSection) {
      this.currentTab = 3;
      this.targetTab = 3;
      this.globalSubTab = 3;
      this.secOpen.clear();
      for (String k : new String[]{"Benchmark", "Frame Rate", "Entities", "Blocks", "Particles & Sky", "Memory", "Sound"}) this.secOpen.put(k, k.equals(openSection));
      this.scrollOffset = 0;
      this.targetScrollOffset = 0;
   }

   /** Dev visual test: Global Settings > Customizability with one section open, scrolled down by the given amount. */
   void uiTestCustomizability(String openSection, int scroll) {
      this.currentTab = 3;
      this.targetTab = 3;
      this.globalSubTab = 4;
      this.globalPillX = -1.0F;
      if (openSection != null) {
         for (OptSection sec : this.customSections()) this.secOpen.put(sec.title(), false);
         this.secOpen.put(openSection, true);
         if (scroll < 0) {
            // Scroll so the opened section sits at the top: every closed card above it is 32 tall plus an 8 gap
            scroll = 0;
            for (OptSection sec : this.customSections()) {
               if (sec.title().equals(openSection)) break;
               scroll += 40;
            }
         }
      }

      this.scrollOffset = scroll;
      this.targetScrollOffset = scroll;
   }

   private List<OptSection> customSections() {
      Runnable g = GL_EDIT, w = SS_EDIT;
      List<OptSection> s = new ArrayList<>();
      Runnable mm = MainMenuConfig::save;
      s.add(new OptSection("Main Menu", "MENU", "Layouts, scenes and your own pictures, with a preview", VcIcons.IMAGE, List.of(
         new OptCustom(ClickGuiScreen::menuPreviewHeight, this::drawMenuPreview),
         boolRow("Custom Main Menu", "Replace Minecraft's title screen", () -> MainMenuConfig.enabled, () -> MainMenuConfig.enabled = !MainMenuConfig.enabled, mm),
         cycleRow("Layout", "Where the buttons sit", MainMenuConfig.LAYOUTS, () -> MainMenuConfig.layout, v -> {
            MainMenuConfig.layout = v;
            MENU_PREVIEW.replay();
         }, mm),
         cycleRow("Background", "Scenes, pictures or panorama", MenuBackgrounds.CHOICE_NAMES, () -> MainMenuConfig.background, v -> {
            MainMenuConfig.background = v;
            if (v == MenuBackgrounds.RANDOM) MenuBackgrounds.onTitleOpened();
         }, mm),
         cycleRow("Particles", "Floating bits over the background", MainMenuConfig.PARTICLES, () -> MainMenuConfig.particles, v -> MainMenuConfig.particles = v, mm),
         cycleRow("Intro", "Plays when the title screen opens", MainMenuConfig.INTROS, () -> MainMenuConfig.intro, v -> {
            MainMenuConfig.intro = v;
            MENU_PREVIEW.replay();
         }, mm),
         cycleRow("Hover Style", "Buttons under your mouse", MainMenuConfig.HOVERS, () -> MainMenuConfig.hoverStyle, v -> MainMenuConfig.hoverStyle = v, mm),
         cycleRow("Accent", "Color of highlights and glows", MainMenuConfig.ACCENT_MODES, () -> MainMenuConfig.accentMode, v -> MainMenuConfig.accentMode = v, mm),
         boolRow("Background On Other Menus", "Worlds, servers, options", () -> MainMenuConfig.bgOnMenus, () -> MainMenuConfig.bgOnMenus = !MainMenuConfig.bgOnMenus, mm),
         new OptButton("Main Menu Editor", "Every option, with a big live preview", "Open", () -> this.client.setScreen(new MainMenuSettingsScreen(this))),
         new OptButton("Upload Background", "PNG, JPG, GIF or MP4", "Upload", MenuBackgrounds::upload),
         new OptButton("Backgrounds Folder", "Where your pictures are kept", "Open", MenuBackgrounds::openFolder),
         new OptButton("Full Screen Preview", "See it over the whole window", "Open", () -> MenuPreview.openFull(this)),
         new OptButton("Main Menu Tour", "A quick guided walk through it", "Start", () -> this.client.setScreen(new MainMenuTutorialScreen(this)))
      )));
      s.add(new OptSection("GUI Styles", "GUIS", "Cool, Orbit, Cards and Standard Client, each with a live preview", VcIcons.WINDOW, List.of(
         new OptCustom(ClickGuiScreen::guiPreviewHeight, this::drawGuiPreview),
         new OptCycle("Theme", "Ready-made looks for the GUI shown", this::guiThemeName, () -> this.guiTheme(-1), () -> this.guiTheme(1)),
         new OptButton("Style Editor", "Every option, with the GUI live beside them", "Open",
            () -> this.client.setScreen(GuiPreview.editorScreen(this, guiPreviewKind()))),
         new OptButton("Full Screen Preview", "See the GUI shown over the whole window", "Open", () -> GuiPreview.openFull(this, guiPreviewKind())),
         new OptButton("Replay Opening", "Play its opening animation again", "Replay", () -> GuiPreview.replay(guiPreviewKind())),
         new OptButton("Random Look", "Roll a random look for the GUI shown", "Roll", () -> {
            int k = guiPreviewKind();
            if (classicKind(k)) GuiLook.randomize();
            else GuiPreview.editor(k).randomize();
            GUI_THEME[k] = -1;
            this.optSay("Rolled a random " + GuiPreview.name(k) + " look");
         }),
         new OptButton("Copy Look Code", "Share the look of the GUI shown", "Copy", () -> {
            int k = guiPreviewKind();
            this.client.keyboard.setClipboard(classicKind(k) ? GuiLook.exportCode() : GuiPreview.editor(k).code());
            this.optSay(GuiPreview.name(k) + " look code copied to the clipboard");
         }),
         new OptButton("Paste Look Code", "Use a code from a friend", "Paste", () -> {
            int k = guiPreviewKind();
            String code = this.client.keyboard.getClipboard();
            boolean ok = classicKind(k) ? GuiLook.importCode(code) : GuiPreview.editor(k).applyCode(code);
            if (ok) GUI_THEME[k] = -1;
            this.optSay(ok ? GuiPreview.name(k) + " look applied" : "No " + GuiPreview.name(k) + " look code in the clipboard");
         }),
         new OptButton("Reset Look", "Back to its defaults", "Reset", () -> {
            int k = guiPreviewKind();
            if (classicKind(k)) GuiLook.applyPreset(Math.max(0, GuiLook.preset));
            else GuiPreview.editor(k).reset();
            GUI_THEME[k] = -1;
            this.optSay(GuiPreview.name(k) + " look reset");
         }),
         new OptButton("Use This GUI", "Switch your GUI to the one shown", "Use", () -> {
            int k = guiPreviewKind();
            if (VoidCyanClient.guiType == k) {
               this.optSay(GuiPreview.name(k) + " is already your GUI");
               return;
            }
            VoidCyanClient.guiType = k;
            VoidCyanClient.saveConfig();
            VoidCyanClient.openMainGui(this.client, null);
         })
      )));
      s.add(new OptSection("Themes & Sharing", "THEMES", "Ready-made looks, random looks and share codes", VcIcons.BRUSH, List.of(
         new OptCycle("Main GUI Theme", "This window's look", () -> GuiLook.preset >= 0 ? GuiLook.PRESETS[GuiLook.preset] : "Custom",
            () -> GuiLook.applyPreset((Math.max(0, GuiLook.preset) + GuiLook.PRESETS.length - 1) % GuiLook.PRESETS.length),
            () -> GuiLook.applyPreset((GuiLook.preset + 1) % GuiLook.PRESETS.length)),
         new OptCycle("Settings Window Theme", "Every module's settings window", () -> SettingsStyle.preset >= 0 ? SettingsStyle.PRESETS[SettingsStyle.preset] : "Custom",
            () -> SettingsStyle.applyPreset((Math.max(0, SettingsStyle.preset) + SettingsStyle.PRESETS.length - 1) % SettingsStyle.PRESETS.length),
            () -> SettingsStyle.applyPreset((SettingsStyle.preset + 1) % SettingsStyle.PRESETS.length)),
         new OptButton("Random Main GUI", "Roll a random look", "Roll", GuiLook::randomize),
         new OptButton("Random Settings Windows", "Roll a random look", "Roll", SettingsStyle::randomize),
         new OptButton("Copy GUI Code", "Share your exact main GUI look", "Copy", () -> {
            this.client.keyboard.setClipboard(GuiLook.exportCode());
            this.optSay("GUI code copied to the clipboard");
         }),
         new OptButton("Paste GUI Code", "Use a code from a friend", "Paste", () ->
            this.optSay(GuiLook.importCode(this.client.keyboard.getClipboard()) ? "GUI look applied" : "No GUI code in the clipboard")),
         new OptButton("Copy Settings Window Code", "Share your settings window look", "Copy", () -> {
            this.client.keyboard.setClipboard(SettingsStyle.exportCode());
            this.optSay("Settings window code copied to the clipboard");
         }),
         new OptButton("Paste Settings Window Code", "Use a code from a friend", "Paste", () ->
            this.optSay(SettingsStyle.importCode(this.client.keyboard.getClipboard()) ? "Settings window look applied" : "No settings window code in the clipboard")),
         new OptButton("Reset Main GUI", "Back to the theme's defaults", "Reset", () -> GuiLook.applyPreset(Math.max(0, GuiLook.preset))),
         new OptButton("Reset Settings Windows", "Back to the theme's defaults", "Reset", () -> SettingsStyle.applyPreset(Math.max(0, SettingsStyle.preset))),
         new OptButton("Main GUI Editor", "These options with a live preview", "Open", () -> this.client.setScreen(new GuiLookScreen(this))),
         new OptButton("GUI Customizer", "Restyle each part of the GUI, with a live preview or a right-click panel", "Open", () -> {
            if (GuiParts.editorMode == 1) this.targetTab = 0;
            this.openCustomizer(GuiParts.BRAND);
         }),
         new OptButton("Settings Window Editor", "These options with a live preview", "Open", () -> this.client.setScreen(new SettingsStyleScreen(this)))
      )));
      s.add(new OptSection("Fonts", "TEXT", ClientFonts.NAMES.length + " fonts for the whole game: menus, chat and HUD", VcIcons.NOTES, List.of(
         new OptCustom(ClickGuiScreen::fontChipsHeight, this::drawFontChips),
         boolRow("Text Shadow", "Shadow under the GUI's text", () -> GuiLook.textShadow, () -> GuiLook.textShadow = !GuiLook.textShadow, g),
         intRow("Page Title Size", 60, 400, "%", () -> GuiLook.titleScale, v -> GuiLook.titleScale = v, g),
         new OptButton("Brand Name & Page Title", "Type your own client name, subtitle and title", "Edit", () -> this.client.setScreen(GuiLookScreen.onPage(this, 7)))
      )));
      s.add(new OptSection("Window", "WINDOW", "Size, roundness, transparency and color", VcIcons.WINDOW, List.of(
         new OptSlider("Click GUI Scale", () -> String.format("%.1fx", this.pendingGuiScale > 0.0F ? this.pendingGuiScale : VoidCyanClient.clickGuiScale / GuiScaleManager.CLICK_GUI_SCALE_BASE),
            () -> ((this.pendingGuiScale > 0.0F ? this.pendingGuiScale : VoidCyanClient.clickGuiScale / GuiScaleManager.CLICK_GUI_SCALE_BASE) - 0.5) / 1.5,
            // Applied when the mouse is released, like the one in Animations & Looks
            v -> this.pendingGuiScale = Math.round((0.5F + (float)Math.max(0.0, Math.min(1.0, v)) * 1.5F) * 10.0F) / 10.0F),
         intRow("Width", 30, 100, "% of screen", () -> GuiLook.windowWidth, v -> GuiLook.windowWidth = v, g),
         intRow("Height", 30, 100, "% of screen", () -> GuiLook.windowHeight, v -> GuiLook.windowHeight = v, g),
         intRow("Corner Roundness", 0, 40, "", () -> GuiLook.windowRadius, v -> GuiLook.windowRadius = v, g),
         intRow("Transparency", 0, 100, "%", () -> 0 + 100 - GuiLook.windowOpacity, v -> GuiLook.windowOpacity = 0 + 100 - v, g),
         this.colorRow("Window Color", "Body of the window", () -> GuiLook.windowColor, v -> GuiLook.windowColor = v, 0x0C0A12, true, g),
         intRow("Outline Strength", 0, 100, "%", () -> GuiLook.outlineOpacity, v -> GuiLook.outlineOpacity = v, g),
         intRow("Darken Behind GUI", 0, 100, "%", () -> GuiLook.backdropDim, v -> GuiLook.backdropDim = v, g),
         boolRow("Blur Behind GUI", "Square GUI: blur the game behind", () -> GuiLook.squareBlur, () -> GuiLook.squareBlur = !GuiLook.squareBlur, g),
         intRow("Square Dim", 0, 100, "%", () -> GuiLook.squareDim, v -> GuiLook.squareDim = v, g),
         intRow("Top Shine", 0, 300, "%", () -> GuiLook.topSheen, v -> GuiLook.topSheen = v, g),
         cycleRow("GUI Accent", "Theme color, a color just for the GUI, or rainbow", GuiLook.ACCENT_MODES, () -> GuiLook.accentMode, v -> GuiLook.accentMode = v, g),
         this.colorRow("Custom Accent", "Used when GUI Accent is Custom", () -> GuiLook.accentColor, v -> {
            GuiLook.accentColor = v;
            GuiLook.accentMode = 1;
         }, 0x3FD7E6, false, g)
      )));
      s.add(new OptSection("Glow", "GLOW", "Color, strength, size and pulse around the window", VcIcons.SPARKLE, List.of(
         cycleRow("Glow Color", "Theme color, custom, rainbow or off", GuiLook.GLOW_MODES, () -> GuiLook.glowMode, v -> GuiLook.glowMode = v, g),
         this.colorRow("Custom Glow Color", "Used when Glow Color is Custom", () -> GuiLook.glowColor, v -> GuiLook.glowColor = v, 0x5AA9FF, false, g),
         intRow("Glow Strength", 0, 400, "%", () -> GuiLook.glowStrength, v -> GuiLook.glowStrength = v, g),
         intRow("Glow Size", 0, 80, "", () -> GuiLook.glowSize, v -> GuiLook.glowSize = v, g),
         boolRow("Pulse", "The glow slowly breathes", () -> GuiLook.glowPulse, () -> GuiLook.glowPulse = !GuiLook.glowPulse, g)
      )));
      s.add(new OptSection("Sidebar", "SIDEBAR", "Width, colors, categories and logo", VcIcons.CUBES, List.of(
         intRow("Sidebar Width", 100, 280, "", () -> GuiLook.sidebarWidth, v -> GuiLook.sidebarWidth = v, g),
         autoRow("Sidebar Roundness", 0, 40, () -> GuiLook.sidebarRadius, v -> GuiLook.sidebarRadius = v, g),
         intRow("Sidebar Transparency", 0, 100, "%", () -> 0 + 100 - GuiLook.sidebarOpacity, v -> GuiLook.sidebarOpacity = 0 + 100 - v, g),
         this.colorRow("Sidebar Color", "Behind the categories", () -> GuiLook.sidebarColor, v -> GuiLook.sidebarColor = v, 0x07090D, true, g),
         autoRow("Divider Line", 0, 100, () -> GuiLook.sidebarDivider, v -> GuiLook.sidebarDivider = v, g),
         intRow("Category Height", 10, 48, "", () -> GuiLook.catButtonHeight, v -> GuiLook.catButtonHeight = v, g),
         intRow("Category Spacing", 0, 24, "", () -> GuiLook.catButtonSpacing, v -> GuiLook.catButtonSpacing = v, g),
         intRow("Category Roundness", 0, 24, "", () -> GuiLook.catButtonRadius, v -> GuiLook.catButtonRadius = v, g),
         intRow("Category Highlight", 0, 300, "%", () -> GuiLook.catButtonOpacity, v -> GuiLook.catButtonOpacity = v, g),
         cycleRow("Selected Category Look", "How the open category stands out", GuiLook.CAT_STYLES, () -> GuiLook.catSelectStyle, v -> GuiLook.catSelectStyle = v, g),
         intRow("Category Hover", 0, 300, "%", () -> GuiLook.catHover, v -> GuiLook.catHover = v, g),
         boolRow("Category Icons", "Little icons before the names", () -> GuiLook.catIcons, () -> GuiLook.catIcons = !GuiLook.catIcons, g),
         intRow("Category Icon Size", 6, 32, "", () -> GuiLook.catIconSize, v -> GuiLook.catIconSize = v, g),
         boolRow("CATEGORIES Label", "The small heading above them", () -> GuiLook.catLabel, () -> GuiLook.catLabel = !GuiLook.catLabel, g),
         intRow("Categories Start At", 20, 200, "", () -> GuiLook.catTop, v -> GuiLook.catTop = v, g),
         boolRow("Logo And Name", "The brand at the top left", () -> GuiLook.showBrand, () -> GuiLook.showBrand = !GuiLook.showBrand, g),
         intRow("Logo Size", 8, 48, "", () -> GuiLook.logoSize, v -> GuiLook.logoSize = v, g),
         autoRow("Logo Roundness", 0, 24, () -> GuiLook.logoRadius, v -> GuiLook.logoRadius = v, g),
         intRow("Brand Box Roundness", 0, 20, "", () -> GuiLook.brandRadius, v -> GuiLook.brandRadius = v, g)
      )));
      s.add(new OptSection("Profile Card", "PROFILE", "The card with your head and the page buttons", VcIcons.PEOPLE, List.of(
         intRow("Card Height", 30, 140, "", () -> GuiLook.profileHeight, v -> GuiLook.profileHeight = v, g),
         intRow("Card Roundness", 0, 38, "", () -> GuiLook.profileRadius, v -> GuiLook.profileRadius = v, g),
         intRow("Card Transparency", 0, 170, "%", () -> 0 + 170 - GuiLook.profileOpacity, v -> GuiLook.profileOpacity = 0 + 170 - v, g),
         intRow("Card Border", 0, 300, "%", () -> GuiLook.profileBorder, v -> GuiLook.profileBorder = v, g),
         this.colorRow("Card Color", "Profile card body", () -> GuiLook.profileColor, v -> GuiLook.profileColor = v, 0x10131A, true, g),
         boolRow("Player Head", "Your skin's face", () -> GuiLook.playerHead, () -> GuiLook.playerHead = !GuiLook.playerHead, g),
         boolRow("Player Name", "Your username", () -> GuiLook.playerName, () -> GuiLook.playerName = !GuiLook.playerName, g),
         intRow("Page Button Size", 8, 24, "", () -> GuiLook.pageButtonSize, v -> GuiLook.pageButtonSize = v, g),
         intRow("Page Button Roundness", 0, 12, "", () -> GuiLook.pageButtonRadius, v -> GuiLook.pageButtonRadius = v, g)
      )));
      s.add(new OptSection("Top Bar", "TOP BAR", "Title, search bar and the A-Z / Enabled buttons", VcIcons.SEARCH, List.of(
         boolRow("Search Bar", "Show the search box", () -> GuiLook.showSearch, () -> GuiLook.showSearch = !GuiLook.showSearch, g),
         zeroAutoRow("Search Width", 60, 400, () -> GuiLook.searchWidth, v -> GuiLook.searchWidth = v, g),
         intRow("Search Height", 10, 40, "", () -> GuiLook.searchHeight, v -> GuiLook.searchHeight = v, g),
         intRow("Search Roundness", 0, 20, "", () -> GuiLook.searchRadius, v -> GuiLook.searchRadius = v, g),
         intRow("Search Transparency", 0, 150, "%", () -> 0 + 150 - GuiLook.searchOpacity, v -> GuiLook.searchOpacity = 0 + 150 - v, g),
         intRow("Search Border", 0, 280, "%", () -> GuiLook.searchBorder, v -> GuiLook.searchBorder = v, g),
         this.colorRow("Search Color", "Search box body", () -> GuiLook.searchColor, v -> GuiLook.searchColor = v, 0x14101C, true, g),
         boolRow("A-Z And Enabled Buttons", "The sort and filter buttons", () -> GuiLook.showSortButtons, () -> GuiLook.showSortButtons = !GuiLook.showSortButtons, g),
         intRow("Button Height", 10, 40, "", () -> GuiLook.chipHeight, v -> GuiLook.chipHeight = v, g),
         intRow("Button Width", 4, 30, "", () -> GuiLook.buttonPadding, v -> GuiLook.buttonPadding = v, g),
         intRow("Button Roundness", 0, 20, "", () -> GuiLook.buttonRadius, v -> GuiLook.buttonRadius = v, g),
         intRow("Button Transparency", 0, 100, "%", () -> 0 + 100 - GuiLook.buttonOpacity, v -> GuiLook.buttonOpacity = 0 + 100 - v, g),
         this.colorRow("Button Color", "Unselected buttons", () -> GuiLook.chipColor, v -> GuiLook.chipColor = v, 0x1C1724, true, g)
      )));
      s.add(new OptSection("Module Buttons", "MODULES", "Size, shape, colors, text and hover", VcIcons.BOXES, List.of(
         zeroAutoRow("Button Height", 18, 120, () -> GuiLook.cardHeight, v -> GuiLook.cardHeight = v, g),
         intRow("Spacing", 0, 40, "", () -> GuiLook.cardGap, v -> GuiLook.cardGap = v, g),
         cycleRow("Columns", "How many side by side", new String[]{"Auto", "1", "2", "3", "4"}, () -> GuiLook.columns, v -> GuiLook.columns = v, g),
         autoRow("Roundness", 0, 60, () -> GuiLook.cardRadius, v -> GuiLook.cardRadius = v, g),
         intRow("Border Thickness", 0, 6, "", () -> GuiLook.cardBorder, v -> GuiLook.cardBorder = v, g),
         intRow("Transparency", 0, 100, "%", () -> 0 + 100 - VoidCyanClient.guiCardOpacity, v -> VoidCyanClient.guiCardOpacity = 0 + 100 - v, g),
         this.colorRow("Button Color", "Modules that are off", () -> GuiLook.cardColor, v -> GuiLook.cardColor = v, 0x161220, true, g),
         this.colorRow("Enabled Button Color", "Modules that are on", () -> GuiLook.cardOnColor, v -> GuiLook.cardOnColor = v, 0x1E2A40, true, g),
         cycleRow("Enabled Look", "How a turned-on module stands out", GuiLook.ENABLED_STYLES, () -> GuiLook.enabledStyle, v -> GuiLook.enabledStyle = v, g),
         intRow("Hover Lift", 0, 12, "", () -> GuiLook.hoverLift, v -> GuiLook.hoverLift = v, g),
         boolRow("Hover Glow", "A glow around the hovered module", () -> GuiLook.hoverGlow, () -> GuiLook.hoverGlow = !GuiLook.hoverGlow, g),
         cycleRow("Hover Style", "The effect on the module under the mouse", GuiLook.HOVER_STYLES, () -> GuiLook.hoverStyle, v -> GuiLook.hoverStyle = v, g),
         this.colorRow("Hover Color", "Color of the hover effect", () -> GuiLook.hoverColor, v -> GuiLook.hoverColor = v, GuiLook.hoverRgb(GuiLook.accent()), true, g),
         boolRow("Descriptions", "The grey line under each name", () -> GuiLook.cardDescriptions, () -> GuiLook.cardDescriptions = !GuiLook.cardDescriptions, g),
         boolRow("Colored Names When On", "Colored names for modules that are on", () -> GuiLook.accentNames, () -> GuiLook.accentNames = !GuiLook.accentNames, g),
         cycleRow("Name Color When On", "Theme, your color, rainbow, gradient or flowing", GuiLook.NAME_ON_MODES, () -> GuiLook.nameOnMode, v -> {
            GuiLook.nameOnMode = v;
            GuiLook.accentNames = true;
         }, g),
         this.colorRow("Name On Color", "For Custom, Gradient and Flow", () -> GuiLook.nameOnColor, v -> {
            GuiLook.nameOnColor = v & 0xFFFFFF;
            if (GuiLook.nameOnMode == 0) GuiLook.nameOnMode = 1;
            GuiLook.accentNames = true;
         }, 0xFFD35A, false, g),
         this.colorRow("Name On Color 2", "Second color for Gradient and Flow", () -> GuiLook.nameOnColor2, v -> GuiLook.nameOnColor2 = v & 0xFFFFFF, 0xFF5AD7, false, g),
         intRow("Text Indent", 4, 40, "", () -> GuiLook.namePadding, v -> GuiLook.namePadding = v, g),
         this.colorRow("Name Color", "Module names", () -> GuiLook.nameColor, v -> GuiLook.nameColor = v, 0xFFFFFF, true, g),
         intRow("Description Strength", 0, 100, "%", () -> GuiLook.descOpacity, v -> GuiLook.descOpacity = v, g),
         this.colorRow("Description Color", "The line under each name", () -> GuiLook.descColor, v -> GuiLook.descColor = v, 0xFFFFFF, true, g),
         boolRow("Settings Arrow", "The arrow on the right", () -> GuiLook.showChevron, () -> GuiLook.showChevron = !GuiLook.showChevron, g),
         intRow("Panel Roundness", 0, 40, "", () -> GuiLook.contentRadius, v -> GuiLook.contentRadius = v, g),
         intRow("Panel Transparency", 0, 180, "%", () -> 0 + 180 - GuiLook.contentOpacity, v -> GuiLook.contentOpacity = 0 + 180 - v, g),
         this.colorRow("Panel Color", "Behind the module list", () -> GuiLook.contentColor, v -> GuiLook.contentColor = v, 0x100C18, true, g)
      )));
      s.add(new OptSection("Toggles", "TOGGLES", "Style, size, roundness, knob and colors", VcIcons.POWER, List.of(
         cycleRow("Toggle Style", "Pill, square, checkbox or radio", GuiLook.TOGGLE_STYLES, () -> GuiLook.toggleStyle, v -> GuiLook.toggleStyle = v, g),
         intRow("Overall Size", 40, 250, "%", () -> GuiLook.toggleScale, v -> GuiLook.toggleScale = v, g),
         intRow("Toggle Width", 12, 100, "", () -> GuiLook.toggleWidth, v -> GuiLook.toggleWidth = v, g),
         intRow("Toggle Height", 6, 40, "", () -> GuiLook.toggleHeight, v -> GuiLook.toggleHeight = v, g),
         autoRow("Toggle Roundness", 0, 20, () -> GuiLook.toggleRadius, v -> GuiLook.toggleRadius = v, g),
         intRow("Knob Size", 20, 100, "%", () -> GuiLook.knobSize, v -> GuiLook.knobSize = v, g),
         this.colorRow("On Color", "Track when on", () -> GuiLook.toggleOnColor, v -> GuiLook.toggleOnColor = v, 0x3FD7E6, true, g),
         this.colorRow("Off Color", "Track when off", () -> GuiLook.toggleOffColor, v -> GuiLook.toggleOffColor = v, 0x232630, true, g),
         this.colorRow("Knob Color", "The sliding knob", () -> GuiLook.knobColor, v -> GuiLook.knobColor = v, 0xF5F2F8, true, g)
      )));
      s.add(new OptSection("Scrollbar & Motion", "EXTRAS", "Scrollbar look and the open animation", VcIcons.BOUNCE, List.of(
         intRow("Scrollbar Width", 1, 14, "", () -> GuiLook.scrollbarWidth, v -> GuiLook.scrollbarWidth = v, g),
         autoRow("Scrollbar Roundness", 0, 7, () -> GuiLook.scrollbarRadius, v -> GuiLook.scrollbarRadius = v, g),
         intRow("Scrollbar Transparency", 0, 130, "%", () -> 0 + 130 - GuiLook.scrollbarOpacity, v -> GuiLook.scrollbarOpacity = 0 + 130 - v, g),
         this.colorRow("Scrollbar Color", "The scroll thumb", () -> GuiLook.scrollbarColor, v -> GuiLook.scrollbarColor = v, 0xFFFFFF, true, g),
         intRow("Open Animation", 0, 1000, " ms", () -> VoidCyanClient.guiAnimationDurationMs, v -> VoidCyanClient.guiAnimationDurationMs = v / 10 * 10, () -> {})
      )));
      // Module settings windows
      s.add(new OptSection("Settings Windows: Colors", "WINDOWS", "Accent, background, text and controls", VcIcons.BRUSH, List.of(
         cycleRow("Accent", "Theme color, custom or rainbow", SettingsStyle.ACCENT_MODES, () -> SettingsStyle.accentMode, v -> SettingsStyle.accentMode = v, w),
         this.colorRow("Accent Color", "Used when Accent is Custom", () -> SettingsStyle.accentColor, v -> SettingsStyle.accentColor = v, 0x5AA9FF, false, w),
         intRow("Rainbow Speed", 1, 20, "", () -> SettingsStyle.rainbowSpeed, v -> SettingsStyle.rainbowSpeed = v, w),
         this.colorRow("Background", "Window body", () -> SettingsStyle.bgColor, v -> SettingsStyle.bgColor = v, 0x111216, false, w),
         intRow("Background Transparency", 20, 100, "%", () -> 20 + 100 - SettingsStyle.bgOpacity, v -> SettingsStyle.bgOpacity = 20 + 100 - v, w),
         this.colorRow("Text", "Labels and values", () -> SettingsStyle.textColor, v -> SettingsStyle.textColor = v, 0xE8EAF0, false, w),
         this.colorRow("Secondary Text", "Descriptions and hints", () -> SettingsStyle.mutedColor, v -> SettingsStyle.mutedColor = v, 0x7D8392, false, w),
         this.colorRow("Switch & Slider Track", "Empty part of switches and sliders", () -> SettingsStyle.trackColor, v -> SettingsStyle.trackColor = v, 0x2A2D36, false, w),
         this.colorRow("Knobs", "Switch and slider knobs", () -> SettingsStyle.knobColor, v -> SettingsStyle.knobColor = v, 0xF4F5F8, false, w),
         this.colorRow("Outline", "Window edge", () -> SettingsStyle.outlineColor, v -> SettingsStyle.outlineColor = v, 0xFFFFFF, false, w),
         intRow("Outline Transparency", 0, 100, "%", () -> 0 + 100 - SettingsStyle.outlineOpacity, v -> SettingsStyle.outlineOpacity = 0 + 100 - v, w),
         intRow("Divider Strength", 0, 30, "%", () -> SettingsStyle.dividerOpacity, v -> SettingsStyle.dividerOpacity = v, w),
         intRow("Hover Strength", 0, 30, "%", () -> SettingsStyle.hoverStrength, v -> SettingsStyle.hoverStrength = v, w),
         this.colorRow("Backdrop", "Behind the window", () -> SettingsStyle.backdropColor, v -> SettingsStyle.backdropColor = v, 0x05060A, false, w),
         intRow("Backdrop Dim", 0, 95, "%", () -> SettingsStyle.backdropDim, v -> SettingsStyle.backdropDim = v, w)
      )));
      s.add(new OptSection("Settings Windows: Shape", "WINDOWS", "Size, corners, rows and glow", VcIcons.WINDOW, List.of(
         intRow("Size", 40, 150, "% (snaps for sharp text)", () -> SettingsStyle.size, v -> SettingsStyle.size = v, w),
         intRow("Width", 260, 560, "", () -> SettingsStyle.windowWidth, v -> SettingsStyle.windowWidth = v, w),
         intRow("Max Height", 40, 100, "% of screen", () -> SettingsStyle.maxHeight, v -> SettingsStyle.maxHeight = v, w),
         cycleRow("Position", "Where the window sits", SettingsStyle.POSITIONS, () -> SettingsStyle.position, v -> SettingsStyle.position = v, w),
         intRow("Window Corners", 0, 24, "", () -> SettingsStyle.windowRadius, v -> SettingsStyle.windowRadius = v, w),
         intRow("Control Corners", 0, 9, "", () -> SettingsStyle.controlRadius, v -> SettingsStyle.controlRadius = v, w),
         intRow("Shadow", 0, 100, "%", () -> SettingsStyle.shadow, v -> SettingsStyle.shadow = v, w),
         boolRow("Outline", "A thin edge around the window", () -> SettingsStyle.outline, () -> SettingsStyle.outline = !SettingsStyle.outline, w),
         boolRow("Accent Line", "Accent strip along the top", () -> SettingsStyle.accentLine, () -> SettingsStyle.accentLine = !SettingsStyle.accentLine, w),
         boolRow("Accent Glow", "Accent halo around the window", () -> SettingsStyle.accentGlow, () -> SettingsStyle.accentGlow = !SettingsStyle.accentGlow, w),
         cycleRow("Density", "Row height", SettingsStyle.DENSITIES, () -> SettingsStyle.density, v -> SettingsStyle.density = v, w),
         cycleRow("Row Style", "Lines, cards, plain, zebra or boxed", SettingsStyle.ROW_STYLES, () -> SettingsStyle.rowStyle, v -> SettingsStyle.rowStyle = v, w),
         boolRow("Descriptions", "Help text under some settings", () -> SettingsStyle.rowDescriptions, () -> SettingsStyle.rowDescriptions = !SettingsStyle.rowDescriptions, w),
         boolRow("Click Anywhere To Toggle", "Off: only the switch flips it", () -> SettingsStyle.rowClickToggles, () -> SettingsStyle.rowClickToggles = !SettingsStyle.rowClickToggles, w)
      )));
      s.add(new OptSection("Settings Windows: Controls & Text", "WINDOWS", "Switches, sliders, dropdowns, labels and header", VcIcons.POWER, List.of(
         cycleRow("Toggle Style", "Six switch styles", SettingsStyle.TOGGLE_STYLES, () -> SettingsStyle.toggleStyle, v -> SettingsStyle.toggleStyle = v, w),
         cycleRow("Slider Style", "Line, thick, bar, thin or stepped", SettingsStyle.SLIDER_STYLES, () -> SettingsStyle.sliderStyle, v -> SettingsStyle.sliderStyle = v, w),
         cycleRow("Slider Knob", "Circle, square, ring or capsule", SettingsStyle.KNOB_STYLES, () -> SettingsStyle.knobStyle, v -> SettingsStyle.knobStyle = v, w),
         cycleRow("Slider Value", "Plain, badge, accent or hidden", SettingsStyle.VALUE_STYLES, () -> SettingsStyle.valueStyle, v -> SettingsStyle.valueStyle = v, w),
         intRow("Segmented Choices Up To", 0, 6, "", () -> SettingsStyle.segmentMax, v -> SettingsStyle.segmentMax = v, w),
         intRow("Dropdown Width", 100, 240, "", () -> SettingsStyle.dropdownWidth, v -> SettingsStyle.dropdownWidth = v, w),
         boolRow("Show Hex Codes", "#RRGGBB next to colors", () -> SettingsStyle.showHex, () -> SettingsStyle.showHex = !SettingsStyle.showHex, w),
         cycleRow("Label Case", "Normal, UPPERCASE or lowercase", SettingsStyle.LABEL_CASES, () -> SettingsStyle.labelCase, v -> SettingsStyle.labelCase = v, w),
         boolRow("Bold Labels", "Heavier setting names", () -> SettingsStyle.boldLabels, () -> SettingsStyle.boldLabels = !SettingsStyle.boldLabels, w),
         boolRow("Text Shadow", "Shadow under the text", () -> SettingsStyle.textShadow, () -> SettingsStyle.textShadow = !SettingsStyle.textShadow, w),
         cycleRow("Title", "Left or centered", SettingsStyle.ALIGNS, () -> SettingsStyle.titleAlign, v -> SettingsStyle.titleAlign = v, w),
         boolRow("Large Title", "Bigger window title", () -> SettingsStyle.largeTitle, () -> SettingsStyle.largeTitle = !SettingsStyle.largeTitle, w),
         boolRow("Title Icon", "Gear badge before the title", () -> SettingsStyle.titleIcon, () -> SettingsStyle.titleIcon = !SettingsStyle.titleIcon, w),
         boolRow("Module Description", "Summary under the title", () -> SettingsStyle.moduleDescription, () -> SettingsStyle.moduleDescription = !SettingsStyle.moduleDescription, w),
         boolRow("Header Line", "Line under the header", () -> SettingsStyle.headerLine, () -> SettingsStyle.headerLine = !SettingsStyle.headerLine, w),
         boolRow("Close Button", "The X in the corner", () -> SettingsStyle.closeButton, () -> SettingsStyle.closeButton = !SettingsStyle.closeButton, w),
         boolRow("Style Button", "The brush that opens the editor", () -> SettingsStyle.styleButton, () -> SettingsStyle.styleButton = !SettingsStyle.styleButton, w),
         boolRow("Footer", "The Esc hint at the bottom", () -> SettingsStyle.footer, () -> SettingsStyle.footer = !SettingsStyle.footer, w)
      )));
      s.add(new OptSection("Settings Windows: Motion", "WINDOWS", "Open animation, hover and scrolling", VcIcons.BOUNCE, List.of(
         cycleRow("Open Animation", "Slide up, fade, zoom, slide in, drop or none", SettingsStyle.OPEN_ANIMS, () -> SettingsStyle.openAnim, v -> SettingsStyle.openAnim = v, w),
         intRow("Animation Speed", 25, 300, "%", () -> SettingsStyle.animSpeed, v -> SettingsStyle.animSpeed = v, w),
         boolRow("Rows Slide In", "Rows arrive one after another", () -> SettingsStyle.stagger, () -> SettingsStyle.stagger = !SettingsStyle.stagger, w),
         boolRow("Hover Effects", "Rows light up under the mouse", () -> SettingsStyle.hoverEffects, () -> SettingsStyle.hoverEffects = !SettingsStyle.hoverEffects, w),
         intRow("Scroll Smoothness", 5, 100, "", () -> SettingsStyle.scrollSmooth, v -> SettingsStyle.scrollSmooth = v, w),
         boolRow("Fade At Edges", "Rows fade out at the top and bottom", () -> SettingsStyle.edgeFade, () -> SettingsStyle.edgeFade = !SettingsStyle.edgeFade, w),
         cycleRow("Scrollbar", "Hidden, thin or wide", SettingsStyle.SCROLLBARS, () -> SettingsStyle.scrollbar, v -> SettingsStyle.scrollbar = v, w)
      )));
      s.addAll(this.altGuiSections("Cards GUI", "CARDS", VcIcons.BOXES, new CardsGuiScreen()));
      s.addAll(this.altGuiSections("Standard Client GUI", "STANDARD", VcIcons.WINDOW, new StandardGuiScreen()));
      return s;
   }

   private void stepTheme(int dir) {
      int idx = 0;
      for (int ti = 0; ti < VoidCyanClient.THEMES.length; ti++) {
         if (VoidCyanClient.THEMES[ti].equalsIgnoreCase(VoidCyanClient.colorTheme)) {
            idx = ti;
            break;
         }
      }
      idx = (idx + dir + VoidCyanClient.THEMES.length) % VoidCyanClient.THEMES.length;
      VoidCyanClient.applyTheme(VoidCyanClient.THEMES[idx]);
      this.colorPickerR = VoidCyanClient.primaryColorR;
      this.colorPickerG = VoidCyanClient.primaryColorG;
      this.colorPickerB = VoidCyanClient.primaryColorB;
      this.updateThemeColors();
   }

   private void setSafeMode(boolean on) {
      VoidCyanClient.safeModeEnabled = on;
      if (on) {
         VoidCyanClient.isHealthIndicatorsEnabled = false;
         VoidCyanClient.isNameTagItemsEnabled = false;
         VoidCyanClient.isTargetHudEnabled = false;
      }
      // Keep cached card toggle states in sync with the force-disabled flags.
      for (ClickGuiScreen.ModuleInfo m : this.modules) {
         if (m.name.equals("Health Indicators")) m.enabled = VoidCyanClient.isHealthIndicatorsEnabled;
         else if (m.name.equals("Name Tag Items")) m.enabled = VoidCyanClient.isNameTagItemsEnabled;
         else if (m.name.equals("Target HUD")) m.enabled = VoidCyanClient.isTargetHudEnabled;
      }
   }

   /** The live main menu copy in Customizability > Main Menu. */
   private static final MenuPreview MENU_PREVIEW = new MenuPreview();
   private static final int MENU_PREVIEW_H = 150;

   private static int menuPreviewHeight() {
      return 4 + MENU_PREVIEW_H + 20;
   }

   private void drawMenuPreview(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      int ph = MENU_PREVIEW_H, pw = ph * 16 / 9;
      if (pw > w - 20) {
         pw = w - 20;
         ph = pw * 9 / 16;
      }
      int px = x + (w - pw) / 2, py = y + 4;
      GuiStyle.roundedRect(context, px - 3, py - 3, pw + 6, ph + 6, 6, (int)(a * 0.5F) << 24);
      if (a > 30) MENU_PREVIEW.draw(context, px, py, pw, ph, interactive);
      GuiStyle.roundedOutline(context, px - 1, py - 1, pw + 2, ph + 2, 3, (int)(a * 0.3F) << 24 | 0xFFFFFF);
      com.voidcyan.client.menu.MainMenu.Action hov = interactive ? MENU_PREVIEW.hovered() : null;
      String hint = hov != null ? hov.label : "Live preview - click it for full screen";
      GuiStyle.textCentered(context, this.textRenderer, hint, x + w / 2, py + ph + 6, (int)(a * (hov != null ? 0.9F : 0.55F)) << 24 | (hov != null ? this.primaryColor & 0xFFFFFF : 0xFFFFFF));
      if (interactive) this.optHits.add(new OptHit(px, py, pw, ph, () -> {
         if (MENU_PREVIEW.click() != 1) MenuPreview.openFull(this);
      }));
   }

   /** Customizability > GUI Styles: which GUI the preview shows, as an index into guiPreviewKinds(). */
   private static int guiPreviewPick = 0;

   /** Dev visual test: which GUI Customizability > GUI Styles shows. */
   static void uiTestGuiPreviewPick(int i) {
      guiPreviewPick = i;
   }
   private static final int GUI_PREVIEW_H = 150;
   /** Theme last picked in GUI Styles for each GUI type, -1 = none. */
   private static final int[] GUI_THEME = {-1, -1, -1, -1, -1, -1};

   private static boolean classicKind(int k) {
      return k == 0 || k == 1 || k == 3;
   }

   /** The GUIs GUI Styles can show: the classic one in use (Square, Cool or 3D), Orbit, Cards and Standard Client. */
   private static int[] guiPreviewKinds() {
      int t = VoidCyanClient.guiType;
      return new int[]{t == 0 || t == 3 ? t : 1, 2, 4, 5};
   }

   private static int guiPreviewKind() {
      int[] k = guiPreviewKinds();
      return k[Math.floorMod(guiPreviewPick, k.length)];
   }

   private String guiThemeName() {
      int k = guiPreviewKind();
      if (classicKind(k)) return GuiLook.preset >= 0 ? GuiLook.PRESETS[GuiLook.preset] : "Custom";
      String[] names = GuiPreview.editor(k).presets();
      int i = GUI_THEME[k];
      return i >= 0 && i < names.length ? names[i] : "Custom";
   }

   private void guiTheme(int step) {
      int k = guiPreviewKind();
      if (classicKind(k)) {
         int n = GuiLook.PRESETS.length;
         GuiLook.applyPreset(Math.floorMod((GuiLook.preset < 0 ? (step > 0 ? -1 : 0) : GuiLook.preset) + step, n));
         return;
      }
      LookEditor ed = GuiPreview.editor(k);
      int n = ed.presets().length;
      if (n == 0) return;
      int i = Math.floorMod((GUI_THEME[k] < 0 ? (step > 0 ? -1 : 0) : GUI_THEME[k]) + step, n);
      ed.applyPreset(i);
      GUI_THEME[k] = i;
   }

   private static int guiPreviewHeight() {
      return 4 + 18 + 8 + GUI_PREVIEW_H + 20;
   }

   /** A row of GUI chips, then the chosen GUI live; click it for full screen. */
   private void drawGuiPreview(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      int[] kinds = guiPreviewKinds();
      int sel = Math.floorMod(guiPreviewPick, kinds.length), primary = this.primaryColor & 0xFFFFFF;
      int gap = 6, ch = 18, total = -gap;
      int[] cw = new int[kinds.length];
      for (int i = 0; i < kinds.length; i++) {
         cw[i] = this.textRenderer.getWidth(GuiPreview.name(kinds[i])) + (kinds[i] == VoidCyanClient.guiType ? 30 : 22);
         total += cw[i] + gap;
      }
      int cx = x + Math.max(10, (w - total) / 2), cy = y + 4;
      for (int i = 0; i < kinds.length; i++) {
         boolean on = i == sel, hov = interactive && GuiStyle.inRect(mouseX, mouseY, cx, cy, cw[i], ch);
         GuiStyle.roundedRect(context, cx, cy, cw[i], ch, 9, (int)(a * (on ? 0.85F : hov ? 0.22F : 0.12F)) << 24 | (on ? primary : 0xFFFFFF));
         if (!on) GuiStyle.roundedOutline(context, cx, cy, cw[i], ch, 9, (int)(a * (hov ? 0.5F : 0.2F)) << 24 | 0xFFFFFF);
         int tx = cx + 11;
         if (kinds[i] == VoidCyanClient.guiType) {
            // A dot on the GUI in use
            GuiStyle.roundedRect(context, tx, cy + 7, 4, 4, 2, a << 24 | (on ? BaseSettingsScreen.onAccent(primary) & 0xFFFFFF : primary));
            tx += 8;
         }
         GuiStyle.text(context, this.textRenderer, GuiPreview.name(kinds[i]), tx, cy + 5, a << 24 | (on ? BaseSettingsScreen.onAccent(primary) & 0xFFFFFF : 0xFFFFFF));
         final int idx = i, kind = kinds[i];
         if (interactive) this.optHits.add(new OptHit(cx, cy, cw[i], ch, () -> {
            guiPreviewPick = idx;
            GuiPreview.replay(kind);
         }));
         cx += cw[i] + gap;
      }

      int kind = kinds[sel], ph = GUI_PREVIEW_H, pw = ph * 16 / 9;
      if (pw > w - 20) {
         pw = w - 20;
         ph = pw * 9 / 16;
      }
      int px = x + (w - pw) / 2, py = cy + ch + 8;
      GuiStyle.roundedRect(context, px - 3, py - 3, pw + 6, ph + 6, 6, (int)(a * 0.5F) << 24);
      if (a > 30) GuiPreview.draw(context, kind, px, py, pw, ph, interactive, 0.0F);
      GuiStyle.roundedOutline(context, px - 1, py - 1, pw + 2, ph + 2, 3, (int)(a * 0.3F) << 24 | 0xFFFFFF);
      String hint = (kind == VoidCyanClient.guiType ? "Your GUI, live" : GuiPreview.name(kind) + ", live") + " - click it for full screen";
      GuiStyle.textCentered(context, this.textRenderer, hint, x + w / 2, py + ph + 6, (int)(a * 0.55F) << 24 | 0xFFFFFF);
      if (interactive) this.optHits.add(new OptHit(px, py, pw, ph, () -> GuiPreview.openFull(this, kind)));
   }

   /** Font picker grid: five per row. */
   private static final int FONT_COLS = 5;

   private static int fontChipsHeight() {
      return (ClientFonts.NAMES.length + FONT_COLS - 1) / FONT_COLS * 32 + 4;
   }

   /** One chip per font, its name written in that font; click to use it. */
   private void drawFontChips(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      int n = ClientFonts.NAMES.length, gap = 6, cols = FONT_COLS;
      int cw = (w - 20 - gap * (cols - 1)) / cols, ch = 26;
      int primary = this.primaryColor & 0xFFFFFF;
      for (int i = 0; i < n; i++) {
         int cx = x + 10 + i % cols * (cw + gap), cy = y + 4 + i / cols * (ch + gap);
         boolean sel = ClientFonts.font == i;
         boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, cx, cy, cw, ch);
         GuiStyle.roundedRect(context, cx, cy, cw, ch, 6, (int)(a * (sel ? 0.85F : hov ? 0.22F : 0.12F)) << 24 | (sel ? primary : 0xFFFFFF));
         if (!sel) GuiStyle.roundedOutline(context, cx, cy, cw, ch, 6, (int)(a * (hov ? 0.5F : 0.2F)) << 24 | 0xFFFFFF);
         Text label = ClientFonts.sampleFit(this.textRenderer, i, ClientFonts.NAMES[i], cw - 8);
         int tw = this.textRenderer.getWidth(label);
         context.drawTextWithShadow(this.textRenderer, label, cx + (cw - tw) / 2, cy + (ch - 8) / 2, a << 24 | 0xFFFFFF);
         final int idx = i;
         if (interactive) this.optHits.add(new OptHit(cx, cy, cw, ch, () -> ClientFonts.font = idx));
      }
   }

   /** Big live swatch (opens the color picker) next to six quick presets. */
   private void drawThemeSwatches(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      int pickW = (w - 20) / 2 - 4;
      int px = x + 10, py = y + 4, ph = 58;
      int picked = this.colorPickerR << 16 | this.colorPickerG << 8 | this.colorPickerB;
      boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, px, py, pickW, ph);
      GuiStyle.roundedRect(context, px, py, pickW, ph, 7, a << 24 | picked);
      GuiStyle.roundedOutline(context, px, py, pickW, ph, 7, (int)(a * (hov ? 0.9F : 0.35F)) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(context, this.textRenderer, "Click to edit", px + pickW / 2, py + ph / 2 - 9, (int)(a * 0.9F) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(context, this.textRenderer, String.format("#%06X", picked), px + pickW / 2, py + ph / 2 + 3, (int)(a * 0.65F) << 24 | 0xFFFFFF);
      if (interactive) this.optHits.add(new OptHit(px, py, pickW, ph, this::openThemePicker));
      int sx = px + pickW + 8;
      int sw = x + w - 10 - sx;
      int chip = (sw - 5 * 6) / 6;
      for (int i = 0; i < 6; i++) {
         int pc = ColorPickerModal.PRESETS[i] & 0xFFFFFF;
         int cx = sx + i * (chip + 6);
         boolean ch = interactive && GuiStyle.inRect(mouseX, mouseY, cx, py, chip, ph);
         int lift = ch ? 2 : 0;
         GuiStyle.roundedRect(context, cx, py - lift, chip, ph, 6, a << 24 | pc);
         if (pc == picked) GuiStyle.roundedOutline(context, cx - 1, py - lift - 1, chip + 2, ph + 2, 7, a << 24 | 0xFFFFFF);
         else if (ch) GuiStyle.roundedOutline(context, cx, py - lift, chip, ph, 6, (int)(a * 0.6F) << 24 | 0xFFFFFF);
         if (interactive) this.optHits.add(new OptHit(cx, py, chip, ph, () -> {
            this.colorPickerR = pc >> 16 & 0xFF;
            this.colorPickerG = pc >> 8 & 0xFF;
            this.colorPickerB = pc & 0xFF;
            VoidCyanClient.colorTheme = "Custom";
            VoidCyanClient.primaryColorR = this.colorPickerR;
            VoidCyanClient.primaryColorG = this.colorPickerG;
            VoidCyanClient.primaryColorB = this.colorPickerB;
            this.updateThemeColors();
         }));
      }
   }

   private void drawRowLabel(DrawContext context, String name, String desc, int x, int y, int w, int a) {
      GuiStyle.text(context, this.textRenderer, name, x + 10, y + 9, a << 24 | 0xFFFFFF);
      int nameW = this.textRenderer.getWidth(name);
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(x + 16 + nameW, y + 10);
      context.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(desc, (int)Math.max(0, (w - 150 - nameW) / 0.75F)), 0, 0, (int)(a * 0.45F) << 24 | 0xFFFFFF);
      context.getMatrices().popMatrix();
   }

   private void drawGuiTypeRow(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      this.drawRowLabel(context, "GUI Type", "Square, Cool, Orbit or 3D", x, y, w, a);
      int bw = 120, bx = x + w - 10 - bw, by = y + 4;
      boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, bx, by, bw, 18);
      GuiStyle.roundedRect(context, bx, by, bw, 18, 6, (int)(a * (hov ? 0.4F : 0.25F)) << 24 | (this.primaryColor & 0xFFFFFF));
      GuiStyle.roundedOutline(context, bx, by, bw, 18, 6, (int)(a * 0.5F) << 24 | (this.primaryColor & 0xFFFFFF));
      GuiStyle.text(context, this.textRenderer, GuiTypeDropdown.TYPES[Math.max(0, Math.min(GuiTypeDropdown.TYPES.length - 1, VoidCyanClient.guiType))], bx + 8, by + 5, a << 24 | 0xFFFFFF);
      GuiStyle.text(context, this.textRenderer, "▾", bx + bw - 14, by + 5, a << 24 | 0xFFFFFF);
      GuiTypeDropdown.setButton(bx, by, bw, 18);
      if (interactive) this.optHits.add(new OptHit(bx, by, bw, 18, GuiTypeDropdown::toggle));
   }

   private void drawEditKeyRow(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      this.drawRowLabel(context, "Edit GUI Key", "Opens the HUD editor", x, y, w, a);
      String key = this.listeningForEditGuiKey ? "Press a key..." : com.voidcyan.client.module.KeyNames.name(VoidCyanClient.editGuiKey, "NONE");
      int bw = Math.max(70, this.textRenderer.getWidth(key) + 18), bx = x + w - 10 - bw, by = y + 4;
      boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, bx, by, bw, 18);
      int primary = this.primaryColor & 0xFFFFFF;
      GuiStyle.roundedRect(context, bx, by, bw, 18, 6, this.listeningForEditGuiKey ? (int)(a * 0.85F) << 24 | primary : (int)(a * (hov ? 0.4F : 0.25F)) << 24 | primary);
      GuiStyle.roundedOutline(context, bx, by, bw, 18, 6, (int)(a * 0.5F) << 24 | primary);
      GuiStyle.textCentered(context, this.textRenderer, key, bx + bw / 2, by + 5, a << 24 | 0xFFFFFF);
      if (interactive) this.optHits.add(new OptHit(bx, by, bw, 18, () -> this.listeningForEditGuiKey = !this.listeningForEditGuiKey));
   }

   private void drawAtmosphereRow(DrawContext context, int x, int y, int w, int mouseX, int mouseY, int a, boolean interactive) {
      GuiAtmosphere.drawPicker(context, this.textRenderer, x, y, w, interactive ? mouseX : -1000, interactive ? mouseY : -1000, a / 255.0F);
      if (interactive) this.optHits.add(new OptHit(x, y, w, GuiAtmosphere.cardHeight(), () -> {
         int res = GuiAtmosphere.clickPicker(this.textRenderer, this.optClickX, this.optClickY, this.optClickButton, x, y, w);
         if (res == GuiAtmosphere.PICK_CURSOR_COLOR) {
            this.clearTextFocus();
            this.colorModal = new ColorPickerModal(
               this.windowX + this.windowW / 2, this.windowY + this.windowH / 2, 0xFF000000 | GuiAtmosphere.cursorRgb(), "Cursor Light", "3D GUI",
               argb -> {
                  VoidCyanClient.guiCursorLightColor = argb & 0xFFFFFF;
                  VoidCyanClient.saveConfig();
               }
            );
         }
      }, true));
   }

   /** Draws collapsible section cards from `cy` down and records their click areas; returns the y below the last card. */
   private int renderSections(DrawContext context, int mouseX, int mouseY, int x, int cy, int w, float alpha, int top, int bottom, List<OptSection> secs) {
      int primary = this.primaryColor & 0xFFFFFF;
      int a = (int)(alpha * 255.0F);
      this.optSectionHitStart = this.optHits.size();
      for (int si = 0; si < secs.size(); si++) {
         OptSection sec = secs.get(si);
         final String key = sec.title();
         boolean open = this.secOpen.getOrDefault(key, si == 0);
         float target = open ? 1.0F : 0.0F;
         float an = this.secAnim.getOrDefault(key, target);
         an += (target - an) * (1.0F - (float)Math.pow(0.78, this.frameScale));
         if (Math.abs(an - target) < 0.002F) an = target;
         this.secAnim.put(key, an);
         int contentH = 4;
         for (OptRow r : sec.rows()) contentH += optRowH(r);
         int shownH = Math.round(contentH * an);
         int cardH = 32 + shownH;

         // Card + header
         boolean hHov = mouseY >= top && mouseY <= bottom && GuiStyle.inRect(mouseX, mouseY, x, cy, w, 32);
         GuiStyle.roundedRect(context, x, cy, w, cardH, 7, (int)(a * 0.55F) << 24 | GuiStyle.pal(0x14101C));
         GuiStyle.roundedOutline(context, x, cy, w, cardH, 7, (int)(a * (0.16F + 0.24F * an + (hHov ? 0.15F : 0.0F))) << 24 | primary);
         if (hHov) GuiStyle.roundedRect(context, x + 1, cy + 1, w - 2, 30, 6, (int)(a * 0.06F) << 24 | 0xFFFFFF);
         GuiStyle.roundedRect(context, x + 8, cy + 7, 18, 18, 5, (int)(a * (0.18F + 0.2F * an)) << 24 | primary);
         GuiStyle.sidebarIcon(context, sec.icon(), x + 11, cy + 10, 12, a << 24 | (an > 0.5F ? 0xFFFFFF : primary));
         GuiStyle.text(context, this.textRenderer, sec.title(), x + 33, cy + 7, a << 24 | 0xFFFFFF);
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x + 33, cy + 19);
         context.getMatrices().scale(0.75F, 0.75F);
         GuiStyle.text(context, this.textRenderer, sec.desc(), 0, 0, (int)(a * 0.5F) << 24 | 0xFFFFFF);
         context.getMatrices().popMatrix();
         int on = 0, toggles = 0;
         for (OptRow r : sec.rows()) {
            if (r instanceof OptToggle t) {
               toggles++;
               if (t.get().getAsBoolean()) on++;
            }
         }
         String chev = an > 0.5F ? "▾" : "▸";
         int rx = x + w - 12 - this.textRenderer.getWidth(chev);
         GuiStyle.text(context, this.textRenderer, chev, rx, cy + 12, a << 24 | (hHov ? 0xFFFFFF : primary));
         if (toggles > 0) {
            String cnt = on + "/" + toggles;
            rx -= this.textRenderer.getWidth(cnt) + 8;
            GuiStyle.text(context, this.textRenderer, cnt, rx, cy + 12, (int)(a * (on > 0 ? 0.9F : 0.45F)) << 24 | (on > 0 ? primary : 0xFFFFFF));
         }
         int tagW = this.textRenderer.getWidth(sec.tag()) + 10;
         rx -= tagW + 8;
         GuiStyle.roundedRect(context, rx, cy + 9, tagW, 14, 7, (int)(a * 0.22F) << 24 | primary);
         GuiStyle.textCentered(context, this.textRenderer, sec.tag(), rx + tagW / 2, cy + 12, (int)(a * 0.9F) << 24 | 0xFFFFFF);
         if (cy + 32 >= top && cy <= bottom) this.optHits.add(new OptHit(x, Math.max(cy, top), w, Math.min(cy + 32, bottom) - Math.max(cy, top), () -> this.secOpen.put(key, !open)));

         // Rows (slide open; clipped to the animated height)
         if (shownH > 0) {
            int clipTop = Math.max(top, cy + 32);
            int clipBottom = Math.min(bottom, cy + 32 + shownH);
            context.enableScissor(x, cy + 32, x + w, cy + 32 + shownH);
            int ry = cy + 32;
            float ra = Math.min(1.0F, an * 1.4F);
            int rowA = (int)(a * ra);
            for (OptRow r : sec.rows()) {
               int rh = optRowH(r);
               // Rows partly scrolled out stay usable; clicks outside the visible band are dropped in handleSectionsClick.
               boolean visible = an > 0.98F && ry + rh > clipTop && ry < clipBottom;
               if (ry + rh > clipTop - 40 && ry < clipBottom + 40) {
                  this.renderOptRow(context, r, x + 6, ry, w - 12, rh, mouseX, mouseY, rowA, visible && mouseY >= clipTop && mouseY <= clipBottom);
               }
               ry += rh;
            }
            context.disableScissor();
         }

         cy += cardH + 8;
      }

      this.optClipTop = top;
      this.optClipBottom = bottom;
      return cy;
   }

   private void renderOptRow(DrawContext context, OptRow r, int x, int y, int w, int h, int mouseX, int mouseY, int a, boolean interactive) {
      int primary = this.primaryColor & 0xFFFFFF;
      boolean hov = interactive && GuiStyle.inRect(mouseX, mouseY, x, y, w, h);
      if (hov && !(r instanceof OptMemory) && !(r instanceof OptCustom)) GuiStyle.roundedRect(context, x, y, w, h, 5, (int)(a * 0.06F) << 24 | 0xFFFFFF);
      if (r instanceof OptToggle t) {
         GuiStyle.text(context, this.textRenderer, t.name(), x + 10, y + 8, a << 24 | 0xFFFFFF);
         int nameW = this.textRenderer.getWidth(t.name());
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x + 16 + nameW, y + 9);
         context.getMatrices().scale(0.75F, 0.75F);
         GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(t.desc(), (int)((w - 70 - nameW) / 0.75F)), 0, 0, (int)(a * 0.45F) << 24 | 0xFFFFFF);
         context.getMatrices().popMatrix();
         boolean on = t.get().getAsBoolean();
         GuiStyle.toggleSwitch(context, x + w - 46, y + 5, 36, 14, on, on ? 1.0F : 0.0F, primary, a / 255.0F);
         if (interactive) this.optHits.add(new OptHit(x, y, w, h, () -> {
            t.flip().run();
            OptimizeManager.clearCache();
         }));
      } else if (r instanceof OptSlider s) {
         String label = s.name() + ": ";
         GuiStyle.text(context, this.textRenderer, label, x + 10, y + 4, a << 24 | 0xFFFFFF);
         GuiStyle.text(context, this.textRenderer, s.value().get(), x + 10 + this.textRenderer.getWidth(label), y + 4, a << 24 | primary);
         int tw = Math.min(280, w - 24);
         boolean sHov = interactive && GuiStyle.inRect(mouseX, mouseY, x + 10, y + 14, tw, 14);
         GuiStyle.slider(context, x + 10, y + 19, tw, (float)Math.max(0.0, Math.min(1.0, s.ratio().getAsDouble())), primary, a / 255.0F, sHov);
         if (interactive) this.optSliderHits.add(new OptSliderHit(x + 10, y + 14, tw, s.set()));
      } else if (r instanceof OptButton b) {
         GuiStyle.text(context, this.textRenderer, b.name(), x + 10, y + 9, a << 24 | 0xFFFFFF);
         boolean status = !this.optStatus.isEmpty() && System.currentTimeMillis() - this.optStatusAt < 3000L;
         String sub = status ? this.optStatus : b.desc();
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(x + 16 + this.textRenderer.getWidth(b.name()), y + 10);
         context.getMatrices().scale(0.75F, 0.75F);
         GuiStyle.text(context, this.textRenderer, sub, 0, 0, (int)(a * (status ? 0.95F : 0.45F)) << 24 | (status ? 0x9AFFB0 : 0xFFFFFF));
         context.getMatrices().popMatrix();
         int bw = this.textRenderer.getWidth(b.label()) + 20;
         int bx = x + w - 10 - bw;
         boolean bHov = interactive && GuiStyle.inRect(mouseX, mouseY, bx, y + 4, bw, 18);
         GuiStyle.roundedRect(context, bx, y + 4, bw, 18, 6, (int)(a * (bHov ? 0.85F : 0.55F)) << 24 | primary);
         GuiStyle.textCentered(context, this.textRenderer, b.label(), bx + bw / 2, y + 9, a << 24 | 0xFFFFFF);
         if (interactive) this.optHits.add(new OptHit(bx, y + 4, bw, 18, b.action()));
      } else if (r instanceof OptMemory) {
         long[] mem = OptimizeManager.memory();
         float pct = mem[1] > 0 ? mem[0] / (float)mem[1] : 0.0F;
         int col = pct < 0.6F ? 0x5BE37D : pct < 0.85F ? 0xF0C040 : 0xFF5050;
         String txt = "RAM in use: " + mem[0] + " / " + mem[1] + " MB";
         GuiStyle.text(context, this.textRenderer, txt, x + 10, y + 5, a << 24 | 0xFFFFFF);
         String p = Math.round(pct * 100.0F) + "%";
         GuiStyle.text(context, this.textRenderer, p, x + w - 10 - this.textRenderer.getWidth(p), y + 5, a << 24 | col);
         int bw = w - 20;
         GuiStyle.roundedRect(context, x + 10, y + 19, bw, 6, 3, (int)(a * 0.22F) << 24 | 0xFFFFFF);
         GuiStyle.roundedRect(context, x + 10, y + 19, Math.max(6, Math.round(bw * Math.min(1.0F, pct))), 6, 3, a << 24 | col);
      } else if (r instanceof OptCycle c) {
         this.drawRowLabel(context, c.name(), c.desc(), x, y - 1, w, a);
         String v = c.value().get();
         int bw = Math.max(110, this.textRenderer.getWidth(v) + 34), bx = x + w - 10 - bw, by = y + 3;
         boolean lh = interactive && GuiStyle.inRect(mouseX, mouseY, bx, by, 18, 18);
         boolean rh = interactive && GuiStyle.inRect(mouseX, mouseY, bx + 18, by, bw - 18, 18);
         GuiStyle.roundedRect(context, bx, by, bw, 18, 6, (int)(a * 0.25F) << 24 | primary);
         GuiStyle.roundedOutline(context, bx, by, bw, 18, 6, (int)(a * 0.5F) << 24 | primary);
         GuiStyle.text(context, this.textRenderer, "‹", bx + 6, by + 5, (int)(a * (lh ? 1.0F : 0.6F)) << 24 | 0xFFFFFF);
         GuiStyle.text(context, this.textRenderer, "›", bx + bw - 10, by + 5, (int)(a * (rh ? 1.0F : 0.6F)) << 24 | 0xFFFFFF);
         GuiStyle.textCentered(context, this.textRenderer, v, bx + bw / 2, by + 5, a << 24 | 0xFFFFFF);
         if (interactive) {
            this.optHits.add(new OptHit(bx, by, 18, 18, c.prev()));
            this.optHits.add(new OptHit(bx + 18, by, bw - 18, 18, c.next()));
         }
      } else if (r instanceof OptCustom c) {
         c.draw().draw(context, x, y, w, mouseX, mouseY, a, interactive);
      }
   }

   /** Clicks for the Global Settings page and its sections; areas were recorded while drawing. */
   private boolean handleSectionsClick(double mouseX, double mouseY, int button) {
      boolean inBand = mouseY >= this.optClipTop && mouseY <= this.optClipBottom;
      if (button == 0 && inBand) {
         for (OptSliderHit s : this.optSliderHits) {
            if (mouseX >= s.x() - 4 && mouseX <= s.x() + s.w() + 4 && mouseY >= s.y() && mouseY <= s.y() + 14) {
               this.optDragSet = s.set();
               this.optDragX = s.x();
               this.optDragW = s.w();
               this.draggingSlider = "optsec";
               s.set().accept((mouseX - s.x()) / Math.max(1, s.w()));
               this.saveOnRelease = true;
               return true;
            }
         }
      }

      this.optClickX = mouseX;
      this.optClickY = mouseY;
      this.optClickButton = button;
      for (int i = 0; i < this.optHits.size(); i++) {
         OptHit h = this.optHits.get(i);
         if (button != 0 && !h.anyButton()) continue;
         if (i >= this.optSectionHitStart && !inBand) continue;
         if (GuiStyle.inRect(mouseX, mouseY, h.x(), h.y(), h.w(), h.h())) {
            h.action().run();
            OptimizeManager.clearCache();
            VoidCyanClient.saveConfig();
            return true;
         }
      }

      return false;
   }

   private boolean handleConfigClick(double mouseX, double mouseY, int x, int y, int width) {
      int cardY = y + 40;
      int cardWidth = Math.min(320, width - 20);
      int buttonX = x + 12;
      int fieldY = cardY + 42;
      int fieldWidth = 178;
      if (mouseX >= buttonX && mouseX <= buttonX + fieldWidth && mouseY >= fieldY && mouseY <= fieldY + 25) {
         this.clearTextFocus();
         this.isConfigNameFocused = true;
         this.textCursor = this.configNameInput.length();
         return true;
      } else {
         int saveX = buttonX + fieldWidth + 8;
         int saveWidth = cardWidth - (saveX - x) - 12;
         if (mouseX >= saveX && mouseX <= saveX + saveWidth && mouseY >= fieldY && mouseY <= fieldY + 25) {
            this.saveNamedConfigFromInput();
            return true;
         } else {
            List<String> namedConfigs = VoidCyanClient.getNamedConfigNames();
            int loadX = x + cardWidth - 148;

            for (int i = 0; i < Math.min(6, namedConfigs.size()); i++) {
               int rowY = cardY + 91 + i * 29;
               String name = namedConfigs.get(i);
               if (mouseX >= loadX && mouseX <= loadX + 60 && mouseY >= rowY && mouseY <= rowY + 23) {
                  if (VoidCyanClient.loadNamedConfig(name)) {
                     this.client.setScreen(new ClickGuiScreen(this.parent));
                  } else {
                     this.namedConfigStatus = "Could not load config.";
                  }

                  return true;
               }

               int delX = loadX + 66;
               if (mouseX >= delX && mouseX <= delX + 60 && mouseY >= rowY && mouseY <= rowY + 23) {
                  if (VoidCyanClient.deleteNamedConfig(name)) {
                     this.namedConfigStatus = "Deleted \"" + name + "\".";
                  } else {
                     this.namedConfigStatus = "Could not delete config.";
                  }

                  return true;
               }
            }

            return false;
         }
      }
   }

   private void saveNamedConfigFromInput() {
      if (VoidCyanClient.saveNamedConfig(this.configNameInput)) {
         this.namedConfigStatus = "Saved \"" + this.configNameInput.trim() + "\".";
         this.configNameInput = "";
         this.clearTextFocus();
      } else {
         this.namedConfigStatus = "Enter a config name first.";
      }
   }

   private String formatTime(long ticks) {
      long sSecs = ticks / 20L;
      long d = sSecs / 86400L;
      long h = sSecs % 86400L / 3600L;
      long m = sSecs % 3600L / 60L;
      long s = sSecs % 60L;
      StringBuilder sb = new StringBuilder();
      if (d > 0L) {
         sb.append(d).append("d ");
      }

      if (h > 0L || d > 0L) {
         sb.append(h).append("h ");
      }

      if (m > 0L || h > 0L || d > 0L) {
         sb.append(m).append("m ");
      }

      sb.append(s).append("s");
      return sb.toString();
   }

   private String kd(int kills, int deaths) {
      return deaths > 0 ? String.format("%.2f", (double)kills / deaths) : kills + ".00";
   }

   private String accuracy(int hits, int clicks) {
      return clicks > 0 ? String.format("%.1f%%", (double)hits / clicks * 100.0) : "0.0%";
   }


   private void renderAnimatedStatsTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (!(alpha <= 0.01F)) {
         GuiStyle.text(context, this.textRenderer, "Statistics", x, y, (int)(alpha * 255.0F) << 24 | (GuiLook.accent() & 0x00FFFFFF));
         int off = Math.max(0, this.scrollOffset);
         int colAllTime = Math.max(x + 210, x + width - 220);
         int colSession = Math.max(colAllTime + 150, x + width - 80);
         int headerY = y + 24;
         int headerDrawY = headerY - off;
         int colLabel = x + 10;
         context.drawTextWithShadow(this.textRenderer, Text.literal("All-Time"), colAllTime, headerDrawY, GuiLook.accent());
         context.drawTextWithShadow(this.textRenderer, Text.literal("Session"), colSession, headerDrawY, -5592406);
         context.fill(x + 8, headerDrawY + 14, x + width - 12, headerDrawY + 15, 1090519039);
         // Row values: [label, allTime (main), session (reference)]
         String[][] rows = new String[][]{
            {"Kills", String.valueOf(VoidCyanClient.allTimeKills), String.valueOf(VoidCyanClient.sessionKills)},
            {"Deaths", String.valueOf(VoidCyanClient.allTimeDeaths), String.valueOf(VoidCyanClient.sessionDeaths)},
            {"K/D", this.kd(VoidCyanClient.allTimeKills, VoidCyanClient.allTimeDeaths), this.kd(VoidCyanClient.sessionKills, VoidCyanClient.sessionDeaths)},
            {"Totem Pops", String.valueOf(VoidCyanClient.allTimePops), String.valueOf(VoidCyanClient.sessionPops)},
            {"Anchors", String.valueOf(VoidCyanClient.allTimeAnchorKills), String.valueOf(VoidCyanClient.sessionAnchorKills)},
            {"Crystal Kills", String.valueOf(VoidCyanClient.allTimeCrystalKills), String.valueOf(VoidCyanClient.sessionCrystalKills)},
            {"Crystal Deaths", String.valueOf(VoidCyanClient.allTimeCrystalDeaths), String.valueOf(VoidCyanClient.sessionCrystalDeaths)},
            {"Clicks", String.valueOf(VoidCyanClient.allTimeClicks), String.valueOf(VoidCyanClient.sessionClicks)},
            {"Hits", String.valueOf(VoidCyanClient.allTimeHits), String.valueOf(VoidCyanClient.sessionHits)},
            {
                  "Accuracy",
                  this.accuracy(VoidCyanClient.allTimeHits, VoidCyanClient.allTimeClicks),
                  this.accuracy(VoidCyanClient.sessionHits, VoidCyanClient.sessionClicks)
            },
            {"Damage Dealt", String.format("%.1f", VoidCyanClient.allTimeDamage), String.format("%.1f", VoidCyanClient.sessionDamage)},
            {"Blocks Broken", String.valueOf(VoidCyanClient.allTimeBlocksBroken), String.valueOf(VoidCyanClient.sessionBlocksBroken)},
            {"Blocks Placed", String.valueOf(VoidCyanClient.allTimeBlocksPlaced), String.valueOf(VoidCyanClient.sessionBlocksPlaced)},
            {"Crystals Placed", String.valueOf(VoidCyanClient.allTimeCrystalsPlaced), String.valueOf(VoidCyanClient.sessionCrystalsPlaced)},
            {"Crystals Broken", String.valueOf(VoidCyanClient.allTimeCrystalsBroken), String.valueOf(VoidCyanClient.sessionCrystalsBroken)},
            {"Anchors Placed", String.valueOf(VoidCyanClient.allTimeAnchorsPlaced), String.valueOf(VoidCyanClient.sessionAnchorsPlaced)},
            {"Anchors Blown", String.valueOf(VoidCyanClient.allTimeAnchorsBlown), String.valueOf(VoidCyanClient.sessionAnchorsBlown)},
            {"Glowstone Used", String.valueOf(VoidCyanClient.allTimeAnchorsCharged), String.valueOf(VoidCyanClient.sessionAnchorsCharged)},
            {"Time Played", this.formatTime(VoidCyanClient.allTimePlayTimeTicks), this.formatTime(VoidCyanClient.sessionPlayTimeTicks)}
         };
         int rowY = headerY + 20;
         int rowHeight = 22;

         for (int i = 0; i < rows.length; i++) {
            int drawY = rowY - off;
            if (drawY + rowHeight >= y && drawY <= y + this.height) {
               boolean hover = mouseX >= x + 8 && mouseX <= x + width - 12 && mouseY >= drawY && mouseY <= drawY + rowHeight;
               if (hover) {
                  context.fill(x + 8, drawY, x + width - 12, drawY + rowHeight, 553648127);
               }

               context.drawTextWithShadow(this.textRenderer, Text.literal(rows[i][0]), colLabel, drawY + 6, -1);
               context.drawTextWithShadow(this.textRenderer, Text.literal(rows[i][1]), colAllTime, drawY + 6, GuiLook.accent());
               context.drawTextWithShadow(this.textRenderer, Text.literal(rows[i][2]), colSession, drawY + 6, -5592406);
            }

            rowY += rowHeight;
         }

         int resetY = rowY + 10;
         int resetDrawY = resetY - off;
         boolean resetHover = mouseX >= x + 10 && mouseX <= x + 120 && mouseY >= resetDrawY && mouseY <= resetDrawY + 22;
         context.fill(x + 10, resetDrawY, x + 120, resetDrawY + 22, resetHover ? -1426107051 : 1627346261);
         context.drawTextWithShadow(this.textRenderer, Text.literal("Reset Session"), x + 14, resetDrawY + 6, -1);
         int streaksY = resetY + 40;
         int streaksTitleY = streaksY - off;
         if (streaksTitleY + 12 >= y) {
            context.drawTextWithShadow(this.textRenderer, Text.literal("Login Streaks"), x + 10, streaksTitleY, GuiLook.accent());
         }

         int streaksHeaderY = streaksY + 25;
         int streaksHeaderDrawY = streaksHeaderY - off;
         context.fill(x + 8, streaksHeaderDrawY + 14, x + width - 12, streaksHeaderDrawY + 15, 1090519039);
         List<StreakManager.Streak> streaks = StreakManager.streaks;
         if (streaks.isEmpty()) {
            int noStreaksY = streaksHeaderY + 25 - off;
            if (noStreaksY + 12 >= y) {
               context.drawTextWithShadow(this.textRenderer, Text.literal("No streaks yet. Keep playing!"), x + 10, noStreaksY, -5592406);
            }
         } else {
            int streakRowY = streaksHeaderY + 25;
            int streakCardHeight = 95;
            int streakCardGap = 12;

            for (int i = streaks.size() - 1; i >= 0; i--) {
               StreakManager.Streak streak = streaks.get(i);
               boolean isExpanded = this.expandedStreaks.contains(streak.streakNumber);
               int compactHeight = 55;
               int expandedHeight = 280;
               int currentCardHeight = isExpanded ? expandedHeight : compactHeight;
               int cardDrawY = streakRowY - off;
               if (cardDrawY + currentCardHeight >= y && cardDrawY <= y + this.height) {
                  boolean streakHover = mouseX >= x + 8 && mouseX <= x + width - 12 && mouseY >= cardDrawY && mouseY <= cardDrawY + currentCardHeight;
                  int cardBg = streakHover ? 822083583 : 419430399;
                  context.fill(x + 8, cardDrawY, x + width - 12, cardDrawY + currentCardHeight, cardBg);
                  if (streak.isActive) {
                     context.fill(x + 8, cardDrawY, x + 11, cardDrawY + currentCardHeight, -13318311);
                  }

                  int textX = x + 15;
                  int textY = cardDrawY + 8;
                  String streakTitle = "Streak #" + streak.streakNumber + (streak.isActive ? " (Active)" : "") + (isExpanded ? " ▼" : " ►");
                  context.drawTextWithShadow(this.textRenderer, Text.literal(streakTitle), textX, textY, GuiLook.accent());
                  String dateRange = streak.startDate.toString() + " → " + streak.endDate.toString();
                  context.drawTextWithShadow(this.textRenderer, Text.literal(dateRange), textX, textY + 14, -3355444);
                  String daysInfo = "Days: " + streak.daysCount + " | Playtime: " + StreakManager.formatPlaytime(streak.totalPlaytimeMs);
                  context.drawTextWithShadow(this.textRenderer, Text.literal(daysInfo), textX, textY + 28, -5592406);
                  if (isExpanded) {
                     int statsStartY = textY + 45;
                     int statRowH = 16;
                     int labelX = textX;
                     int valueX = textX + 150;
                     context.drawTextWithShadow(this.textRenderer, Text.literal("Stats Gained"), textX, statsStartY, GuiLook.accent());
                     context.fill(x + 15, statsStartY + 12, x + width - 20, statsStartY + 13, 1090519039);
                     int statY = statsStartY + 18;
                     String[][] streakStats = new String[][]{
                        {"Kills", "+" + streak.gainedStats.kills},
                        {"Deaths", "+" + streak.gainedStats.deaths},
                        {"K/D", this.kd(streak.gainedStats.kills, streak.gainedStats.deaths)},
                        {"Hits", "+" + streak.gainedStats.hits},
                        {"Clicks", "+" + streak.gainedStats.clicks},
                        {"Accuracy", this.accuracy(streak.gainedStats.hits, streak.gainedStats.clicks)},
                        {"Blocks Broken", "+" + streak.gainedStats.blocksBroken},
                        {"Blocks Placed", "+" + streak.gainedStats.blocksPlaced},
                        {"Crystals Placed", "+" + streak.gainedStats.crystalsPlaced},
                        {"Crystals Broken", "+" + streak.gainedStats.crystalsBroken}
                     };

                     for (String[] stat : streakStats) {
                        context.drawTextWithShadow(this.textRenderer, Text.literal(stat[0]), labelX, statY, -3355444);
                        context.drawTextWithShadow(this.textRenderer, Text.literal(stat[1]), valueX, statY, -7798904);
                        statY += statRowH;
                     }
                  }
               }

               streakRowY += currentCardHeight + streakCardGap;
            }
         }
      }
   }

   private boolean handleStatsClick(double mouseX, double mouseY, int x, int y, int width) {
      int off = this.scrollOffset - 35;
      int headerY = y + 60;
      int rowHeight = 22;
      int rowsCount = 19;
      int rowY = headerY + 20 + rowsCount * rowHeight + 10;
      int resetDrawY = rowY - off;
      if (mouseX >= x + 10 && mouseX <= x + 120 && mouseY >= resetDrawY && mouseY <= resetDrawY + 22) {
         VoidCyanClient.sessionKills = 0;
         VoidCyanClient.sessionDeaths = 0;
         VoidCyanClient.sessionCrystalKills = 0;
         VoidCyanClient.sessionCrystalDeaths = 0;
         VoidCyanClient.sessionPops = 0;
         VoidCyanClient.sessionAnchorKills = 0;
         VoidCyanClient.sessionClicks = 0;
         VoidCyanClient.sessionHits = 0;
         VoidCyanClient.sessionDamage = 0.0;
         VoidCyanClient.sessionBlocksBroken = 0;
         VoidCyanClient.sessionBlocksPlaced = 0;
         VoidCyanClient.sessionCrystalsPlaced = 0;
         VoidCyanClient.sessionCrystalsBroken = 0;
         VoidCyanClient.sessionAnchorsPlaced = 0;
         VoidCyanClient.sessionAnchorsBlown = 0;
         VoidCyanClient.sessionAnchorsCharged = 0;
         VoidCyanClient.sessionPlayTimeTicks = 0L;
         VoidCyanClient.saveConfig();
         return true;
      } else {
         List<StreakManager.Streak> streaks = StreakManager.streaks;
         if (!streaks.isEmpty()) {
            int resetY = rowY + 10;
            int streaksY = resetY + 40;
            int streaksHeaderY = streaksY + 25;
            int streakRowY = streaksHeaderY + 25;
            int streakCardGap = 12;

            for (int i = streaks.size() - 1; i >= 0; i--) {
               StreakManager.Streak streak = streaks.get(i);
               boolean isExpanded = this.expandedStreaks.contains(streak.streakNumber);
               int compactHeight = 55;
               int expandedHeight = 280;
               int currentCardHeight = isExpanded ? expandedHeight : compactHeight;
               int cardDrawY = streakRowY - off;
               if (mouseX >= x + 8 && mouseX <= x + width - 12 && mouseY >= cardDrawY && mouseY <= cardDrawY + currentCardHeight) {
                  if (this.expandedStreaks.contains(streak.streakNumber)) {
                     this.expandedStreaks.remove(streak.streakNumber);
                  } else {
                     this.expandedStreaks.add(streak.streakNumber);
                  }

                  return true;
               }

               streakRowY += currentCardHeight + streakCardGap;
            }
         }

         return false;
      }
   }

   public static void drawModuleSwitchStatic(DrawContext context, int switchX, int switchY, boolean enabled) {
      int toggleWidth = 24;
      int toggleHeight = 12;
      int radius = 3;
      int centerY = switchY + 6;
      int toggleX = switchX + 16;
      int trackColor = enabled ? -13318311 : -1447446;
      drawModernRoundedRect(context, toggleX, centerY, toggleWidth, toggleHeight, radius, trackColor);
      int thumbSize = 8;
      int thumbX = enabled ? toggleX + toggleWidth - thumbSize - 2 : toggleX + 2;
      int thumbY = centerY + (toggleHeight - thumbSize) / 2;
      drawModernRoundedRect(context, thumbX, thumbY, thumbSize, thumbSize, 2, -1);
   }

   private void renderAnimatedNotesTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (!(alpha < 0.05F)) {
         int primaryColor = GuiLook.accent();
         int fullAlpha = (int)(alpha * 255.0F) << 24;
         this.drawGlowText(context, "Notes", x, y, primaryColor, alpha);
         int btnX = x + width - 100;
         int btnY = y - 2;
         boolean newHover = mouseX >= btnX && mouseX <= btnX + 96 && mouseY >= btnY && mouseY <= btnY + 18;
         int btnBg = newHover ? -872415232 | primaryColor & 16777215 : -2147483648 | primaryColor & 16777215;
         drawModernRoundedRect(context, btnX, btnY, 96, 18, 4, btnBg);
         context.drawTextWithShadow(this.textRenderer, Text.literal("+ New Note"), btnX + 8, btnY + 5, -1);
         if (this.selectedNoteIndex >= 0 && this.selectedNoteIndex < NoteManager.notes.size()) {
            this.renderNoteDetail(context, mouseX, mouseY, x, y + 30, width, alpha);
         } else {
            this.renderNotesList(context, mouseX, mouseY, x, y + 30, width, alpha);
         }
      }
   }

   private void renderNotesList(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      List<NoteManager.Note> notes = NoteManager.notes;
      int primaryColor = GuiLook.accent();
      int cardH = 62;
      int cardGap = 8;
      int cols = Math.max(1, width / 200);
      int cardW = (width - (cols - 1) * cardGap) / cols;
      int rowY = y - this.scrollOffset;
      if (notes.isEmpty()) {
         context.drawTextWithShadow(this.textRenderer, Text.literal("No notes yet. Click '+ New Note' to create one."), x, y + 20, -2130706433);
      } else {
         for (int i = 0; i < notes.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int cx = x + col * (cardW + cardGap);
            int cy = rowY + row * (cardH + cardGap);
            if (cy + cardH >= y - 40 && cy <= y + this.height + 40) {
               boolean hover = mouseX >= cx && mouseX <= cx + cardW && mouseY >= cy && mouseY <= cy + cardH;
               int cardBg = hover ? 822083583 : 419430399;
               if (hover) {
                  int var10000 = -2147483648 | primaryColor & 16777215;
               } else {
                  int var32 = 822083583;
               }

               drawModernRoundedRect(context, cx, cy, cardW, cardH, 6, cardBg);
               drawModernRoundedRect(context, cx, cy, 3, cardH, 3, 0xFF000000 | primaryColor & 16777215);
               String title = notes.get(i).title;
               if (title == null || title.isEmpty()) {
                  title = "(Untitled)";
               }

               context.drawTextWithShadow(this.textRenderer, Text.literal(title), cx + 10, cy + 8, -1);
               String content = notes.get(i).content;
               if (content == null) {
                  content = "";
               }

               String[] lines = content.split("\n", 4);
               int previewY = cy + 22;

               for (int li = 0; li < Math.min(2, lines.length) && previewY < cy + cardH - 8; li++) {
                  String line = lines[li];
                  if (line.length() > 28) {
                     line = line.substring(0, 28) + "…";
                  }

                  context.drawTextWithShadow(this.textRenderer, Text.literal(line), cx + 10, previewY, -1711276033);
                  previewY += 11;
               }

               int delX = cx + cardW - 16;
               int delY2 = cy + 4;
               boolean delHov = mouseX >= delX && mouseX <= delX + 12 && mouseY >= delY2 && mouseY <= delY2 + 12;
               drawModernRoundedRect(context, delX, delY2, 12, 12, 3, delHov ? -1426115789 : 1627337523);
               context.drawTextWithShadow(this.textRenderer, Text.literal("x"), delX + 3, delY2 + 2, -1);
            }
         }
      }
   }

   private void renderNoteDetail(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      NoteManager.Note note = NoteManager.notes.get(this.selectedNoteIndex);
      int primaryColor = GuiLook.accent();
      int aInt = (int)(alpha * 255.0F);
      boolean backHov = mouseX >= x && mouseX <= x + 60 && mouseY >= y && mouseY <= y + 16;
      drawModernRoundedRect(context, x, y, 60, 16, 4, backHov ? 1627389951 : 822083583);
      context.drawTextWithShadow(this.textRenderer, Text.literal("← Back"), x + 6, y + 4, -1);
      int copyX = x + 68;
      boolean copyHov = mouseX >= copyX && mouseX <= copyX + 70 && mouseY >= y && mouseY <= y + 16;
      drawModernRoundedRect(context, copyX, y, 70, 16, 4, copyHov ? -1879048192 | primaryColor & 16777215 : 1342177280 | primaryColor & 16777215);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Copy Content"), copyX + 6, y + 4, -1);
      int delBtnX = x + width - 72;
      boolean delBtnHov = mouseX >= delBtnX && mouseX <= delBtnX + 68 && mouseY >= y && mouseY <= y + 16;
      drawModernRoundedRect(context, delBtnX, y, 68, 16, 4, delBtnHov ? -1426115789 : 1627337523);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Delete Note"), delBtnX + 4, y + 4, -1);
      int saveBtnX = x + width / 2 - 40;
      boolean saveBtnHov = mouseX >= saveBtnX && mouseX <= saveBtnX + 80 && mouseY >= y && mouseY <= y + 16;
      drawModernRoundedRect(context, saveBtnX, y, 80, 16, 4, saveBtnHov ? -1879004672 : 1342220800);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Save Notes"), saveBtnX + 4, y + 4, -1);
      int fieldY = y + 26;
      boolean titleFoc = this.isNoteTitleFocused;
      drawModernRoundedRect(context, x, fieldY, width, 20, 4, titleFoc ? 1090519039 : 553648127);
      if (titleFoc) {
         drawModernRoundedRect(context, x, fieldY + 19, width, 1, 0, 0xFF000000 | primaryColor & 16777215);
      }

      String titleText = note.title == null ? "" : note.title;
      String titleDisplay = titleText;
      if (titleFoc) {
         int safeCursor = Math.min(this.textCursor, titleText.length());
         String beforeCursor = titleText.substring(0, safeCursor);
         String afterCursor = titleText.substring(safeCursor);
         long time = System.currentTimeMillis();
         boolean cursorVisible = time % 1000L < 500L;
         if (cursorVisible) {
            titleDisplay = beforeCursor + "|" + afterCursor;
         } else {
            titleDisplay = titleText;
         }
      }

      if (titleDisplay.isEmpty()) {
         titleDisplay = "Note title…";
      }

      context.drawTextWithShadow(this.textRenderer, Text.literal(titleDisplay), x + 8, fieldY + 6, titleFoc ? -1 : -1426063361);
      fieldY += 28;
      int contentAreaH = this.height - fieldY - 20;
      if (contentAreaH < 40) {
         contentAreaH = 40;
      }

      boolean contentFoc = this.isNoteContentFocused;
      drawModernRoundedRect(context, x, fieldY, width, contentAreaH, 4, contentFoc ? 905969663 : 419430399);
      if (contentFoc) {
         drawModernRoundedRect(context, x, fieldY, 2, contentAreaH, 2, 0xFF000000 | primaryColor & 16777215);
      }

      String rawContent = note.content == null ? "" : note.content;
      String displayContent = rawContent;
      if (contentFoc) {
         int safeCursor = Math.min(this.textCursor, rawContent.length());
         String beforeCursor = rawContent.substring(0, safeCursor);
         String afterCursor = rawContent.substring(safeCursor);
         long time = System.currentTimeMillis();
         boolean cursorVisible = time % 1000L < 500L;
         if (cursorVisible) {
            displayContent = beforeCursor + "|" + afterCursor;
         } else {
            displayContent = rawContent;
         }
      }

      String[] lines = displayContent.split("\n", -1);
      int lineH = 11;
      int textX = x + 8;
      int textY = fieldY + 6 - this.noteContentScrollOffset;

      for (String line : lines) {
         for (int maxChars = Math.max(1, (width - 16) / 6); line.length() > maxChars; textY += lineH) {
            String segment = line.substring(0, maxChars);
            if (textY >= fieldY && textY <= fieldY + contentAreaH) {
               context.drawTextWithShadow(this.textRenderer, Text.literal(segment), textX, textY, contentFoc ? -1 : -855638017);
            }

            line = line.substring(maxChars);
         }

         if (textY >= fieldY && textY <= fieldY + contentAreaH) {
            context.drawTextWithShadow(this.textRenderer, Text.literal(line), textX, textY, contentFoc ? -1 : -855638017);
         }

         textY += lineH;
      }

      if (!contentFoc && rawContent.isEmpty()) {
         context.drawTextWithShadow(this.textRenderer, Text.literal("Start typing your note here…"), textX, fieldY + 6, 1442840575);
      }
   }

   private boolean handleNotesClick(double mouseX, double mouseY, int x, int y, int width) {
      int innerX = x + 15;
      int innerY = y + 26;
      int innerW = width - 30;
      int btnX = innerX + innerW - 100;
      int btnY = innerY - 2;
      if (mouseX >= btnX && mouseX <= btnX + 96 && mouseY >= btnY && mouseY <= btnY + 18) {
         NoteManager.addNote("New Note", "");
         this.selectedNoteIndex = NoteManager.notes.size() - 1;
         this.isNoteTitleFocused = true;
         this.isNoteContentFocused = false;
         this.textCursor = 0;
         this.noteContentScrollOffset = 0;
         return true;
      } else {
         List<NoteManager.Note> notes = NoteManager.notes;
         if (this.selectedNoteIndex >= 0 && this.selectedNoteIndex < notes.size()) {
            int fieldY = innerY + 10;
            int saveBtnX = innerX + innerW / 2 - 40;
            if (mouseX >= saveBtnX && mouseX <= saveBtnX + 80 && mouseY >= innerY && mouseY <= innerY + 16) {
               NoteManager.saveNotes();
               return true;
            }

            if (mouseX >= innerX && mouseX <= innerX + 60 && mouseY >= fieldY && mouseY <= fieldY + 16) {
               NoteManager.saveNotes();
               this.selectedNoteIndex = -1;
               this.clearTextFocus();
               this.noteContentScrollOffset = 0;
               return true;
            }

            int copyX = innerX + 68;
            if (mouseX >= copyX && mouseX <= copyX + 70 && mouseY >= fieldY && mouseY <= fieldY + 16) {
               String content = notes.get(this.selectedNoteIndex).content;
               if (content != null && !content.isEmpty()) {
                  this.client.keyboard.setClipboard(content);
               }

               return true;
            }

            int delBtnX = innerX + innerW - 72;
            if (mouseX >= delBtnX && mouseX <= delBtnX + 68 && mouseY >= fieldY && mouseY <= fieldY + 16) {
               notes.remove(this.selectedNoteIndex);
               this.selectedNoteIndex = -1;
               this.clearTextFocus();
               return true;
            }

            fieldY += 26;
            if (mouseX >= innerX && mouseX <= innerX + innerW && mouseY >= fieldY && mouseY <= fieldY + 20) {
               this.isNoteTitleFocused = true;
               this.isNoteContentFocused = false;
               this.textCursor = notes.get(this.selectedNoteIndex).title == null ? 0 : notes.get(this.selectedNoteIndex).title.length();
               return true;
            }

            fieldY += 28;
            int contentAreaH = this.height - fieldY - 20;
            if (contentAreaH < 40) {
               contentAreaH = 40;
            }

            if (mouseX >= innerX && mouseX <= innerX + innerW && mouseY >= fieldY && mouseY <= fieldY + contentAreaH) {
               this.isNoteContentFocused = true;
               this.isNoteTitleFocused = false;
               this.textCursor = notes.get(this.selectedNoteIndex).content == null ? 0 : notes.get(this.selectedNoteIndex).content.length();
               return true;
            }
         } else {
            int listY = innerY + 30;
            int cardH = 62;
            int cardGap = 8;
            int cols = Math.max(1, innerW / 200);
            int cardW = (innerW - (cols - 1) * cardGap) / cols;
            int rowY = listY - this.scrollOffset;

            for (int i = 0; i < notes.size(); i++) {
               int col = i % cols;
               int row = i / cols;
               int cx = innerX + col * (cardW + cardGap);
               int cy = rowY + row * (cardH + cardGap);
               int delX = cx + cardW - 16;
               int delY2 = cy + 4;
               if (mouseX >= delX && mouseX <= delX + 12 && mouseY >= delY2 && mouseY <= delY2 + 12) {
                  notes.remove(i);
                  return true;
               }

               if (mouseX >= cx && mouseX <= cx + cardW && mouseY >= cy && mouseY <= cy + cardH) {
                  this.selectedNoteIndex = i;
                  this.isNoteTitleFocused = false;
                  this.isNoteContentFocused = false;
                  this.noteContentScrollOffset = 0;
                  this.textCursor = 0;
                  return true;
               }
            }
         }

         return false;
      }
   }

   private void renderAnimatedExtrasTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      int primary = GuiLook.accent();
      if (this.extrasSubTab == 4) this.extrasSubTab = 0;
      int bw = width / EXTRAS_SHOWN.length;
      for (int i = 0; i < EXTRAS_SHOWN.length; i++) {
         int sub = EXTRAS_SHOWN[i];
         boolean active = sub == this.extrasSubTab;
         if (GuiStyle.square()) {
            boolean hov = GuiStyle.inRect(mouseX, mouseY, x + i * bw, y, bw - 4, 20);
            context.fill(x + i * bw, y, x + i * bw + bw - 4, y + 20, 0xFF000000 | (active ? 0x171B24 : hov ? 0x141821 : 0x0F1218));
            context.fill(x + i * bw, y + 19, x + i * bw + bw - 4, y + 20, 0xFF000000 | (active ? primary & 0xFFFFFF : 0x1D212B));
            if (active) context.fill(x + i * bw, y + 18, x + i * bw + bw - 4, y + 20, 0xFF000000 | (primary & 0xFFFFFF));
            GuiStyle.textCentered(context, this.textRenderer, this.extrasSubTabs[sub], x + i * bw + (bw - 4) / 2, y + 6, active ? 0xFFFFFFFF : hov ? 0xFFD5DAE4 : 0xFF7C8494);
            continue;
         }

         GuiStyle.roundedRect(context, x + i * bw, y, bw - 4, 20, 4, active ? 0xFF000000 | primary & 0xFFFFFF : 0x33FFFFFF);
         GuiStyle.textCentered(context, this.textRenderer, this.extrasSubTabs[sub], x + i * bw + (bw - 4) / 2, y + 6, active ? 0xFF000000 : 0xFFFFFFFF);
      }

      int subY = y + 28;
      context.enableScissor(x - 8, subY - 4, x + width + 8, this.windowY + this.windowH - 8);
      switch (this.extrasSubTab) {
         case 0 -> this.renderAnimatedCalculatorTab(context, mouseX, mouseY, x, subY, width, alpha);
         case 1 -> this.renderAnimatedFarmsTab(context, mouseX, mouseY, x, subY, width, alpha);
         case 2 -> this.renderAnimatedPlayerModelTab(context, mouseX, mouseY, x, subY, width, alpha);
         case 3 -> this.recipeViewer().render(context, this.textRenderer, x, subY, width, this.windowY + this.windowH - 10, mouseX, mouseY, alpha,
            this.recipeSearch, this.isRecipeSearchFocused);
         case 5 -> this.renderChessLauncher(context, mouseX, mouseY, x, subY, width, alpha);
         case 6 -> this.renderArcadeLauncher(context, mouseX, mouseY, x, subY, width, alpha);
         case 7 -> this.skinPanel().render(context, this.textRenderer, x, subY, width, this.windowY + this.windowH - 8, mouseX, mouseY, alpha);
      }

      context.disableScissor();
   }

   private boolean handleExtrasClick(double mouseX, double mouseY, int x, int y, int width, int button) {
      int bw = width / EXTRAS_SHOWN.length;
      if (button == 0 && mouseY >= y && mouseY <= y + 20) {
         int slot = (int)((mouseX - x) / bw);
         if (mouseX >= x && slot >= 0 && slot < EXTRAS_SHOWN.length) {
            int i = EXTRAS_SHOWN[slot];
            this.clearTextFocus();
            if (i != this.extrasSubTab) {
               // Each sub tab starts at the top instead of inheriting the last one's scroll
               this.scrollOffset = 0;
               this.targetScrollOffset = 0;
            }
            this.extrasSubTab = i;

            return true;
         }
      }

      int subY = y + 28;
      return switch (this.extrasSubTab) {
         case 0 -> this.handleCalculatorClick(mouseX, mouseY, x, subY, width);
         case 1 -> this.handleFarmsClick(mouseX, mouseY, x, subY, width);
         case 2 -> this.handlePlayerModelClick(mouseX, mouseY, x, subY, width);
         case 3 -> {
            int r = this.recipeViewer().click(mouseX, mouseY, button);
            this.isRecipeSearchFocused = r == RecipeViewer.FOCUS_SEARCH;
            yield r != RecipeViewer.NONE;
         }
         case 5, 6 -> this.handleChessLauncherClick(mouseX, mouseY);
         case 7 -> this.skinPanel().click(mouseX, mouseY);
         default -> false;
      };
   }

   // ---- Extras > Arcade: Bee Dash launcher (shares the chess hit list) ----

   private net.minecraft.item.ItemStack arcadeComb;

   private void renderArcadeLauncher(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.chessHits.clear();
      BeeDashScreen.ensureLoaded();
      int a = (int)(alpha * 255.0F), primary = GuiLook.accent() & 0xFFFFFF;
      int h = 166;
      float time = (System.currentTimeMillis() % 1000000L) / 1000.0F;
      GuiStyle.roundedRect(context, x, y, width, h, 12, (int)(a * 0.9F) << 24 | 0x0E111B);
      // A live little run on the left: the zones you have reached take turns, flown by the bee you wear
      int sx = x + 6, sy = y + 6, sw = Math.min(176, Math.max(120, width / 2 - 20)), sh = h - 12;
      BeeDashScreen.drawPreview(context, sx, sy, sw, sh, time, alpha);
      GuiStyle.roundedOutline(context, x, y, width, h, 12, (int)(a * 0.6F) << 24 | primary);
      int tx = sx + sw + 14, lw = width - (tx - x) - 12;
      var m = context.getMatrices();
      m.pushMatrix();
      m.translate(tx, y + 12);
      m.scale(2.0F, 2.0F);
      context.drawText(this.textRenderer, net.minecraft.text.Text.literal("BEE DASH").formatted(net.minecraft.util.Formatting.BOLD), 0, 0, a << 24 | 0xF4C430, true);
      m.popMatrix();
      GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth("Five zones, power-ups, missions and bee skins.", lw), tx, y + 33,
         (int)(a * 0.7F) << 24 | 0xFFFFFF);
      // Coins, best score and how far you have flown
      if (this.arcadeComb == null) this.arcadeComb = new net.minecraft.item.ItemStack(net.minecraft.item.Items.HONEYCOMB);
      int cy = y + 47;
      m.pushMatrix();
      m.translate(tx, cy - 2);
      m.scale(0.75F, 0.75F);
      context.drawItem(this.arcadeComb, 0, 0);
      m.popMatrix();
      String coins = String.valueOf(BeeDashScreen.coins);
      GuiStyle.text(context, this.textRenderer, coins, tx + 14, cy + 1, a << 24 | 0xF4C430);
      int bx = tx + 14 + this.textRenderer.getWidth(coins) + 10;
      String bestS = "Best " + BeeDashScreen.best;
      GuiStyle.text(context, this.textRenderer, bestS, bx, cy + 1, a << 24 | 0xFFFFFF);
      int zx = bx + this.textRenderer.getWidth(bestS) + 10;
      for (int i = 0; i < 5; i++) {
         boolean reached = BeeDashScreen.furthest >= i;
         int zc = BeeDashScreen.ZONE_ACCENT[i];
         if (zx + i * 10 + 8 > tx + lw) break;
         context.fill(zx + i * 10, cy, zx + i * 10 + 8, cy + 8, (reached ? a : (int)(a * 0.18F)) << 24 | zc);
         if (!reached) GuiStyle.roundedOutline(context, zx + i * 10, cy, 8, 8, 1, (int)(a * 0.5F) << 24 | zc);
      }
      GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth("Furthest: " + BeeDashScreen.zoneLabel(BeeDashScreen.furthest)
         + "   Bees " + BeeDashScreen.skinCount() + "/9", lw), tx, cy + 14, (int)(a * 0.55F) << 24 | 0xFFFFFF);
      // Missions
      int my = y + 76;
      GuiStyle.text(context, this.textRenderer, "Missions", tx, my, a << 24 | primary);
      for (int i = 0; i < 3; i++) {
         int ry = my + 13 + i * 15;
         int prog = BeeDashScreen.missionProgress(i), target = BeeDashScreen.missionTarget(i);
         String ps = prog + "/" + target;
         int pw = this.textRenderer.getWidth(ps);
         boolean done = prog >= target;
         GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(BeeDashScreen.missionText(i), lw - pw - 8), tx, ry,
            (int)(a * 0.85F) << 24 | 0xFFFFFF);
         GuiStyle.text(context, this.textRenderer, ps, tx + lw - pw, ry, (int)(a * 0.7F) << 24 | (done ? 0x7ED957 : 0xB8C0D0));
         context.fill(tx, ry + 10, tx + lw, ry + 11, (int)(a * 0.12F) << 24 | 0xFFFFFF);
         context.fill(tx, ry + 10, tx + Math.round(lw * Math.min(1.0F, prog / (float)Math.max(1, target))), ry + 11, a << 24 | 0x7ED957);
      }
      int bw = Math.min(96, (lw - 6) / 2);
      this.chessButton(context, mouseX, mouseY, tx, y + h - 28, bw, "Play", true, a, primary, () -> this.client.setScreen(BeeDashScreen.play(this)));
      this.chessButton(context, mouseX, mouseY, tx + bw + 6, y + h - 28, bw, "Hive", false, a, primary, () -> this.client.setScreen(BeeDashScreen.hive(this)));
      y += h + 10;
      GuiStyle.text(context, this.textRenderer, "Tip: /beedash opens it anywhere. Space, W, Up or click to fly; P pauses.", x + 2, y, (int)(a * 0.45F) << 24 | 0xFFFFFF);
   }

   // ---- Extras > Chess: a launcher card into the chess screen ----

   private final List<Object[]> chessHits = new ArrayList<>();

   private void renderChessLauncher(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      this.chessHits.clear();
      int a = (int)(alpha * 255.0F), primary = GuiLook.accent() & 0xFFFFFF;
      int ts = com.voidcyan.client.chess.ChessPieces.size();
      // Hero card: big knight, title, a few pieces fanned out
      int h = 112;
      context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.cosmetic.CosmeticTextures.glow(), x - 20, y - 20, 0, 0, 200, h + 40,
         64, 64, 64, 64, (int)(a * 0.35F) << 24 | primary);
      GuiStyle.roundedRect(context, x, y, width, h, 12, (int)(a * 0.85F) << 24 | 0x0E111B);
      context.fillGradient(x + 2, y + 2, x + width - 2, y + h / 2, (int)(a * 0.22F) << 24 | primary, 0x00000000 | primary);
      GuiStyle.roundedOutline(context, x, y, width, h, 12, (int)(a * 0.6F) << 24 | primary);
      int[] fan = {-com.voidcyan.client.chess.ChessGame.QUEEN, com.voidcyan.client.chess.ChessGame.ROOK, com.voidcyan.client.chess.ChessGame.KNIGHT};
      for (int i = 0; i < fan.length; i++) {
         int s = i == 2 ? 84 : 56, px = x + 4 + i * 28, py = y + h - s - 4 + (i == 2 ? 0 : 6);
         context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.chess.ChessPieces.of(fan[i]), px + 3, py + 3, 0, 0, s, s, ts, ts, ts, ts,
            (int)(a * 0.4F) << 24);
         context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.chess.ChessPieces.of(fan[i]), px, py, 0, 0, s, s, ts, ts, ts, ts,
            a << 24 | 0xFFFFFF);
      }
      int tx = x + 130;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(tx, y + 16);
      context.getMatrices().scale(2.0F, 2.0F);
      context.drawText(this.textRenderer, net.minecraft.text.Text.literal("CHESS").formatted(net.minecraft.util.Formatting.BOLD), 0, 0, a << 24 | 0xFFFFFF, true);
      context.getMatrices().popMatrix();
      GuiStyle.text(context, this.textRenderer, "Play friends online, five bots, and review", tx, y + 40, (int)(a * 0.75F) << 24 | 0xFFFFFF);
      GuiStyle.text(context, this.textRenderer, "every move like on chess.com.", tx, y + 51, (int)(a * 0.75F) << 24 | 0xFFFFFF);
      var g = com.voidcyan.client.chess.ChessNet.game;
      int invites = com.voidcyan.client.chess.ChessNet.INVITES.size();
      String line = g != null ? (g.over ? "Last game: " + g.endText : "Game in progress vs " + g.opponent) : invites > 0 ? invites + " challenge(s) waiting!" : "Ready when you are";
      GuiStyle.text(context, this.textRenderer, this.textRenderer.trimToWidth(line, width - 140), tx, y + 70, a << 24 | (invites > 0 || g != null ? primary : 0x8C96AA));
      if (g != null) this.chessButton(context, mouseX, mouseY, tx, y + 84, 150, "Continue game", true, a, primary, () -> this.client.setScreen(new ChessScreen(this)));
      y += h + 10;
      // Three big tiles
      String[] titles = {"Play a Friend", "Play a Bot", "Saved Games"};
      String[] subs = {"Challenge anyone with VoidCyan", "Pebble 400 to Wither 2000", com.voidcyan.client.chess.ChessArchive.games().size() + " games to review"};
      int tw = (width - 16) / 3, th = 70;
      for (int i = 0; i < 3; i++) {
         final int tab = i;
         int bx = x + i * (tw + 8);
         boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, y, tw, th);
         int lift = hov ? 2 : 0;
         if (hov) context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.cosmetic.CosmeticTextures.glow(), bx - 12, y - 12, 0, 0, tw + 24, th + 24,
            64, 64, 64, 64, (int)(a * 0.45F) << 24 | primary);
         GuiStyle.roundedRect(context, bx, y - lift, tw, th, 10, (int)(a * 0.9F) << 24 | (hov ? 0x1A2030 : 0x131724));
         GuiStyle.roundedOutline(context, bx, y - lift, tw, th, 10, (hov ? a : (int)(a * 0.3F)) << 24 | (hov ? primary : 0xFFFFFF));
         int icon = 34;
         if (i == 1) {
            com.voidcyan.client.chess.ChessStyle.face(context, 1, bx + (tw - 28) / 2, y - lift + 8, 28);
         } else {
            int p = i == 0 ? com.voidcyan.client.chess.ChessGame.KING : -com.voidcyan.client.chess.ChessGame.ROOK;
            context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, com.voidcyan.client.chess.ChessPieces.of(p), bx + (tw - icon) / 2, y - lift + 4, 0, 0, icon, icon,
               ts, ts, ts, ts, a << 24 | 0xFFFFFF);
         }
         GuiStyle.textCentered(context, this.textRenderer, titles[i], bx + tw / 2, y - lift + 42, a << 24 | 0xFFFFFF);
         String sub = this.textRenderer.trimToWidth(subs[i], (int)((tw - 8) / 0.75F));
         context.getMatrices().pushMatrix();
         context.getMatrices().translate(bx + tw / 2.0F, y - lift + 55);
         context.getMatrices().scale(0.75F, 0.75F);
         context.drawText(this.textRenderer, sub, -this.textRenderer.getWidth(sub) / 2, 0, (int)(a * 0.6F) << 24 | 0xFFFFFF, false);
         context.getMatrices().popMatrix();
         if (i == 0 && invites > 0) {
            GuiStyle.roundedRect(context, bx + tw - 18, y - lift + 6, 12, 12, 6, a << 24 | 0xFF4A4A);
            GuiStyle.textCentered(context, this.textRenderer, String.valueOf(invites), bx + tw - 12, y - lift + 8, a << 24 | 0xFFFFFF);
         }
         this.chessHits.add(new Object[]{bx, y, tw, th, (Runnable)() -> this.client.setScreen(ChessScreen.onTab(this, tab))});
      }
      y += th + 10;
      GuiStyle.text(context, this.textRenderer, "Tip: /chess opens it anywhere, /chess <name> challenges someone.", x + 2, y, (int)(a * 0.45F) << 24 | 0xFFFFFF);
   }

   private void chessButton(DrawContext context, int mouseX, int mouseY, int x, int y, int w, String label, boolean accent, int a, int primary, Runnable action) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, 20);
      GuiStyle.roundedRect(context, x, y, w, 20, 7, a << 24 | (hov ? GuiStyle.blend(primary, 0xFFFFFF, 0.15F) : primary));
      GuiStyle.textCentered(context, this.textRenderer, label, x + w / 2, y + 6, a << 24 | 0x0B0E16);
      this.chessHits.add(new Object[]{x, y, w, 20, action});
   }

   private boolean handleChessLauncherClick(double mouseX, double mouseY) {
      for (Object[] h : new ArrayList<>(this.chessHits)) {
         if (GuiStyle.inRect(mouseX, mouseY, (int)h[0], (int)h[1], (int)h[2], (int)h[3])) {
            ((Runnable)h[4]).run();
            return true;
         }
      }
      return false;
   }

   private void renderAnimatedCalculatorTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (!(alpha < 0.05F)) {
         int primaryColor = GuiLook.accent();
         int off = this.scrollOffset - 30;
         this.drawGlowText(context, "Calculator", x, y, primaryColor, alpha);

         int fieldY = y + 30 - off;
         int fieldWidth = Math.min(400, width - 20);
         int fieldX = x + (width - fieldWidth) / 2;
         int inputFieldH = 40;
         boolean inputHover = mouseX >= fieldX && mouseX <= fieldX + fieldWidth && mouseY >= fieldY && mouseY <= fieldY + inputFieldH;
         int inputBg = this.isCalculatorInputFocused ? 1627389951 : (inputHover ? 822083583 : 553648127);
         if (GuiStyle.square()) {
            int ea = (int)(alpha * 255.0F) << 24;
            context.fill(fieldX, fieldY, fieldX + fieldWidth, fieldY + inputFieldH, ea | (this.isCalculatorInputFocused ? (primaryColor & 0xFFFFFF) : inputHover ? 0x323A4A : 0x1D212B));
            context.fill(fieldX + 1, fieldY + 1, fieldX + fieldWidth - 1, fieldY + inputFieldH - 1, ea | 0x0D0F14);
         } else {
            drawModernRoundedRect(context, fieldX, fieldY, fieldWidth, inputFieldH, 6, inputBg);
         }
         String displayText = this.calculatorInput.isEmpty() ? "Enter expression..." : this.calculatorInput;
         int textColor = this.calculatorInput.isEmpty() ? -2130706433 : -1;
         context.drawTextWithShadow(this.textRenderer, Text.literal(displayText), fieldX + 10, fieldY + 14, textColor);
         if (this.isCalculatorInputFocused && System.currentTimeMillis() / 500L % 2L == 0L) {
            String textBeforeCursor = this.calculatorInput.substring(0, Math.min(this.textCursor, this.calculatorInput.length()));
            int cursorX = fieldX + 10 + this.textRenderer.getWidth(textBeforeCursor);
            context.fill(cursorX, fieldY + 10, cursorX + 1, fieldY + 30, -1);
         }

         int resultY = fieldY + inputFieldH + 10;
         if (!this.calculatorResult.isEmpty()) {
            if (GuiStyle.square()) {
               context.fill(fieldX, resultY, fieldX + fieldWidth, resultY + 35, (int)(alpha * 255.0F) << 24 | 0x10131A);
               context.fill(fieldX, resultY, fieldX + 3, resultY + 35, (int)(alpha * 255.0F) << 24 | (primaryColor & 0xFFFFFF));
            } else {
               drawModernRoundedRect(context, fieldX, resultY, fieldWidth, 35, 6, 1073741824 | primaryColor & 16777215);
            }
            context.drawTextWithShadow(this.textRenderer, Text.literal("= " + this.calculatorResult), fieldX + 10, resultY + 12, primaryColor);
            resultY += 45;
         } else {
            resultY += 10;
         }

         int buttonSize = (GuiStyle.square() ? 38 : 60);
         int buttonGap = 8;
         int gridX = fieldX + (fieldWidth - (buttonSize * 4 + buttonGap * 3)) / 2;
         int gridY = resultY + 10;
         String[][] buttonLayout = new String[][]{{"7", "8", "9", "/"}, {"4", "5", "6", "*"}, {"1", "2", "3", "-"}, {"0", ".", "=", "+"}, {"C", "(", ")", "←"}};

         for (int row = 0; row < buttonLayout.length; row++) {
            for (int col = 0; col < buttonLayout[row].length; col++) {
               int btnX = gridX + col * (buttonSize + buttonGap);
               int btnY = gridY + row * (buttonSize + buttonGap);
               String btnLabel = buttonLayout[row][col];
               boolean btnHover = mouseX >= btnX && mouseX <= btnX + buttonSize && mouseY >= btnY && mouseY <= btnY + buttonSize;
               int btnTextColor = -1;
               int btnBg;
               if (btnLabel.equals("=")) {
                  btnBg = btnHover ? -872415232 | primaryColor & 16777215 : -2147483648 | primaryColor & 16777215;
               } else if (btnLabel.equals("C") || btnLabel.equals("←")) {
                  btnBg = btnHover ? -855681707 : -2130750123;
               } else if (btnLabel.matches("[+\\-*/()]")) {
                  btnBg = btnHover ? -867923713 : -2142992129;
               } else {
                  btnBg = btnHover ? 1358954495 : 822083583;
               }

               if (GuiStyle.square()) {
                  boolean isEq = btnLabel.equals("=");
                  boolean isClr = btnLabel.equals("C") || btnLabel.equals("\u2190");
                  boolean isOp = btnLabel.matches("[+\\-*/()]");
                  int rgb = isEq ? (btnHover ? GuiStyle.blend(primaryColor, 0xFFFFFF, 0.2F) : primaryColor & 0xFFFFFF)
                     : isClr ? (btnHover ? 0x3C1B20 : 0x2A1418)
                     : isOp ? GuiStyle.blend(btnHover ? 0x1B2634 : 0x131A24, primaryColor, btnHover ? 0.22F : 0.10F)
                     : (btnHover ? 0x212734 : 0x161A22);
                  int ba = (int)(alpha * 255.0F) << 24;
                  context.fill(btnX, btnY, btnX + buttonSize, btnY + buttonSize, ba | (btnHover ? 0x323A4A : 0x232833));
                  context.fill(btnX + 1, btnY + 1, btnX + buttonSize - 1, btnY + buttonSize - 1, ba | rgb);
                  btnTextColor = isEq ? ba | 0x0A0C10 : ba | 0xE6EAF2;
               } else {
                  context.fill(btnX, btnY, btnX + buttonSize, btnY + buttonSize, btnBg);
               }

               int textWidth = this.textRenderer.getWidth(btnLabel);
               int textX = btnX + (buttonSize - textWidth) / 2;
               int textY = btnY + (buttonSize - 8) / 2;
               context.drawTextWithShadow(this.textRenderer, Text.literal(btnLabel), textX, textY, btnTextColor);
            }
         }
      }
   }

   private boolean handleCalculatorClick(double mouseX, double mouseY, int x, int y, int width) {
      int off = this.scrollOffset - 30;
      int fieldY = y + 30 - off;
      int fieldWidth = Math.min(400, width - 20);
      int fieldX = x + (width - fieldWidth) / 2;
      int inputFieldH = 40;
      if (mouseX >= fieldX && mouseX <= fieldX + fieldWidth && mouseY >= fieldY && mouseY <= fieldY + inputFieldH) {
         this.isCalculatorInputFocused = true;
         this.textCursor = this.calculatorInput.length();
         return true;
      } else {
         int buttonSize = (GuiStyle.square() ? 38 : 60);
         int buttonGap = 8;
         int gridX = fieldX + (fieldWidth - (buttonSize * 4 + buttonGap * 3)) / 2;
         int resultY = fieldY + inputFieldH + (!this.calculatorResult.isEmpty() ? 55 : 10);
         int gridY = resultY + 10;
         String[][] buttonLayout = new String[][]{{"7", "8", "9", "/"}, {"4", "5", "6", "*"}, {"1", "2", "3", "-"}, {"0", ".", "=", "+"}, {"C", "(", ")", "←"}};

         for (int row = 0; row < buttonLayout.length; row++) {
            for (int col = 0; col < buttonLayout[row].length; col++) {
               int btnX = gridX + col * (buttonSize + buttonGap);
               int btnY = gridY + row * (buttonSize + buttonGap);
               if (mouseX >= btnX && mouseX <= btnX + buttonSize && mouseY >= btnY && mouseY <= btnY + buttonSize) {
                  this.handleCalculatorButton(buttonLayout[row][col]);
                  return true;
               }
            }
         }

         return false;
      }
   }

   private void renderAnimatedFarmsTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (alpha < 0.05F) return;
      int primary = GuiLook.accent();
      int a = (int)(alpha * 255.0F) << 24;
      this.drawGlowText(context, "Farm Calculator", x, y, primary, alpha);
      int boxW = Math.min(400, width - 20);
      int boxX = x + (width - boxW) / 2;

      // Farm picker (one pill per farm type)
      int pickY = y + 22;
      int pillW = 90;
      for (int i = 0; i < FARM_TYPES.length; i++) {
         int px = boxX + i * (pillW + 6);
         boolean active = i == this.farmType;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, px, pickY, pillW, 18);
         if (GuiStyle.square()) {
            context.fill(px, pickY, px + pillW, pickY + 18, a | (active ? primary & 0xFFFFFF : hov ? 0x323A4A : 0x1D212B));
            if (!active) context.fill(px + 1, pickY + 1, px + pillW - 1, pickY + 17, a | 0x0D0F14);
         } else {
            drawModernRoundedRect(context, px, pickY, pillW, 18, 5, active ? 0xFF000000 | primary & 0xFFFFFF : hov ? 0x50FFFFFF : 0x33FFFFFF);
         }
         GuiStyle.textCentered(context, this.textRenderer, FARM_TYPES[i], px + pillW / 2, pickY + 5, active ? (GuiStyle.square() ? 0xFF0A0C10 : 0xFF000000) : 0xFFFFFFFF);
      }

      // Input rows: label on the left, box on the right
      int rowY = pickY + 28;
      int fieldX = boxX + boxW / 2;
      int fieldW = boxW - boxW / 2;
      for (int i = 0; i < BONE_FIELD_LABELS.length; i++) {
         int fy = rowY + i * FARM_ROW_H;
         context.drawTextWithShadow(this.textRenderer, Text.literal(BONE_FIELD_LABELS[i]), boxX, fy + 6, 0xFFC8CDD8);
         boolean focused = this.farmFocus == i;
         boolean hov = GuiStyle.inRect(mouseX, mouseY, fieldX, fy, fieldW, 20);
         if (GuiStyle.square()) {
            context.fill(fieldX, fy, fieldX + fieldW, fy + 20, a | (focused ? primary & 0xFFFFFF : hov ? 0x323A4A : 0x1D212B));
            context.fill(fieldX + 1, fy + 1, fieldX + fieldW - 1, fy + 19, a | 0x0D0F14);
         } else {
            drawModernRoundedRect(context, fieldX, fy, fieldW, 20, 5, focused ? 1627389951 : hov ? 822083583 : 553648127);
         }
         String v = boneInputs[i];
         context.drawTextWithShadow(this.textRenderer, Text.literal(v.isEmpty() ? "0" : v), fieldX + 6, fy + 6, v.isEmpty() ? 0x80FFFFFF : 0xFFFFFFFF);
         if (focused && System.currentTimeMillis() / 500L % 2L == 0L) {
            int cx = fieldX + 6 + this.textRenderer.getWidth(v.substring(0, Math.min(this.textCursor, v.length())));
            context.fill(cx, fy + 4, cx + 1, fy + 16, 0xFFFFFFFF);
         }
      }

      // Result card
      long have = (long)parseFarmAmount(boneInputs[0]);
      long ordered = (long)parseFarmAmount(boneInputs[1]);
      double bonePrice = parseFarmAmount(boneInputs[2]);
      double blockPrice = parseFarmAmount(boneInputs[3]);
      long totalBones = have + ordered;
      long blocks = totalBones / 3L; // 3 bones = 1 bone block
      long leftover = totalBones % 3L;
      double sell = blocks * blockPrice;
      double cost = ordered * bonePrice;
      double profit = sell - cost;

      int cardY = rowY + BONE_FIELD_LABELS.length * FARM_ROW_H + 6;
      int cardH = 74;
      if (GuiStyle.square()) {
         context.fill(boxX, cardY, boxX + boxW, cardY + cardH, a | 0x10131A);
         context.fill(boxX, cardY, boxX + 3, cardY + cardH, a | (primary & 0xFFFFFF));
      } else {
         drawModernRoundedRect(context, boxX, cardY, boxW, cardH, 6, 1073741824 | primary & 16777215);
      }
      int tx = boxX + 10;
      context.drawTextWithShadow(this.textRenderer, Text.literal("Total bones: " + String.format("%,d", totalBones)), tx, cardY + 8, 0xFFFFFFFF);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Bone blocks: " + String.format("%,d", blocks) + (leftover > 0 ? "  (+" + leftover + " bones left)" : "")), tx, cardY + 20, 0xFFFFFFFF);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Sell value: $" + formatFarmMoney(sell)), tx, cardY + 32, 0xFFFFFFFF);
      context.drawTextWithShadow(this.textRenderer, Text.literal("Order cost: -$" + formatFarmMoney(cost)), tx, cardY + 44, 0xFFFFFFFF);
      String profitText = "Profit: " + (profit < 0 ? "-$" : "$") + formatFarmMoney(Math.abs(profit));
      context.drawTextWithShadow(this.textRenderer, Text.literal(profitText), tx, cardY + 58, profit < 0 ? 0xFFFF5555 : 0xFF55FF55);
      String hint = "3 bones = 1 bone block  |  1.5k, 2m work";
      context.drawTextWithShadow(this.textRenderer, Text.literal(hint), boxX, cardY + cardH + 8, 0xFF7C8494);
   }

   private boolean handleFarmsClick(double mouseX, double mouseY, int x, int y, int width) {
      int boxW = Math.min(400, width - 20);
      int boxX = x + (width - boxW) / 2;
      int pickY = y + 22;
      int pillW = 90;
      for (int i = 0; i < FARM_TYPES.length; i++) {
         if (GuiStyle.inRect(mouseX, mouseY, boxX + i * (pillW + 6), pickY, pillW, 18)) {
            this.farmType = i;
            return true;
         }
      }

      int rowY = pickY + 28;
      int fieldX = boxX + boxW / 2;
      int fieldW = boxW - boxW / 2;
      for (int i = 0; i < BONE_FIELD_LABELS.length; i++) {
         if (GuiStyle.inRect(mouseX, mouseY, fieldX, rowY + i * FARM_ROW_H, fieldW, 20)) {
            this.clearTextFocus();
            this.farmFocus = i;
            this.textCursor = boneInputs[i].length();
            return true;
         }
      }

      this.farmFocus = -1;
      return false;
   }

   /** Parses "1,500", "$9.6k", "2m" or "1b"; anything unreadable counts as 0. */
   private static double parseFarmAmount(String s) {
      if (s == null) return 0.0;
      String t = s.replace(",", "").replace("$", "").trim().toLowerCase();
      if (t.isEmpty()) return 0.0;
      double mult = 1.0;
      char last = t.charAt(t.length() - 1);
      if (last == 'k') mult = 1_000.0;
      else if (last == 'm') mult = 1_000_000.0;
      else if (last == 'b') mult = 1_000_000_000.0;
      if (mult != 1.0) t = t.substring(0, t.length() - 1);
      try {
         return Math.max(0.0, Double.parseDouble(t) * mult);
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   /** Server-style short money: 950, 9.6K, 1.25M, 3B. */
   private static String formatFarmMoney(double v) {
      String suffix = "";
      if (v >= 1e9) { v /= 1e9; suffix = "B"; }
      else if (v >= 1e6) { v /= 1e6; suffix = "M"; }
      else if (v >= 1e3) { v /= 1e3; suffix = "K"; }
      String n = String.format(java.util.Locale.ROOT, "%.2f", v);
      if (n.contains(".")) n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
      return n + suffix;
   }

   private void handleCalculatorButton(String button) {
      switch (button) {
         case "C":
            this.calculatorInput = "";
            this.calculatorResult = "";
            break;
         case "←":
            if (!this.calculatorInput.isEmpty()) {
               this.calculatorInput = this.calculatorInput.substring(0, this.calculatorInput.length() - 1);
            }
            break;
         case "=":
            try {
               this.calculatorResult = String.valueOf(this.evaluateExpression(this.calculatorInput));
            } catch (Exception var5) {
               this.calculatorResult = "Error";
            }
            break;
         default:
            this.calculatorInput = this.calculatorInput + button;
      }
   }

   private double evaluateExpression(String expression) throws Exception {
      expression = expression.replaceAll("\\s+", "");
      if (expression.isEmpty()) {
         throw new Exception("Empty expression");
      } else {
         return this.evaluateExpressionRecursive(expression);
      }
   }

   private double evaluateExpressionRecursive(String expr) throws Exception {
      while (expr.contains("(")) {
         int lastOpen = expr.lastIndexOf(40);
         int matchingClose = expr.indexOf(41, lastOpen);
         if (matchingClose == -1) {
            throw new Exception("Mismatched parentheses");
         }

         String subExpr = expr.substring(lastOpen + 1, matchingClose);
         double subResult = this.evaluateExpressionRecursive(subExpr);
         expr = expr.substring(0, lastOpen) + subResult + expr.substring(matchingClose + 1);
      }

      for (int i = expr.length() - 1; i >= 0; i--) {
         char c = expr.charAt(i);
         if ((c == '+' || c == '-') && i > 0) {
            String left = expr.substring(0, i);
            String right = expr.substring(i + 1);
            if (!left.isEmpty() && !right.isEmpty()) {
               double leftVal = this.evaluateExpressionRecursive(left);
               double rightVal = this.evaluateExpressionRecursive(right);
               return c == '+' ? leftVal + rightVal : leftVal - rightVal;
            }
         }
      }

      for (int ix = expr.length() - 1; ix >= 0; ix--) {
         char c = expr.charAt(ix);
         if ((c == '*' || c == '/') && ix > 0) {
            String left = expr.substring(0, ix);
            String right = expr.substring(ix + 1);
            if (!left.isEmpty() && !right.isEmpty()) {
               double leftVal = this.evaluateExpressionRecursive(left);
               double rightVal = this.evaluateExpressionRecursive(right);
               if (c == '/' && rightVal == 0.0) {
                  throw new Exception("Division by zero");
               }

               return c == '*' ? leftVal * rightVal : leftVal / rightVal;
            }
         }
      }

      try {
         return Double.parseDouble(expr);
      } catch (NumberFormatException var10) {
         throw new Exception("Invalid number: " + expr);
      }
   }

   private void renderAnimatedPlayerModelTab(DrawContext context, int mouseX, int mouseY, int x, int y, int width, float alpha) {
      if (alpha < 0.05F) return;
      int primary = GuiLook.accent();
      this.drawGlowText(context, "Player Model", x, y, primary, alpha);

      int cardY = y + 36 - this.scrollOffset;
      int cardH = 310;
      int cardW = width - 20;
      this.drawAnimatedCard(context, x, cardY, cardW, cardH, primary, 0.6F, alpha);
      if (alpha < 0.3F) return;

      float textAlpha = Math.min(1.0F, (alpha - 0.3F) / 0.7F);
      int textColor = (int)(textAlpha * 235.0F) << 24 | 0x00FFFFFF;
      int subColor = (int)(textAlpha * 130.0F) << 24 | 0x00FFFFFF;

      // Left Column: 3D Preview Box
      int previewW = 150;
      int previewH = cardH - 24;
      int previewX = x + 12;
      int previewY = cardY + 12;
      GuiStyle.roundedRect(context, previewX, previewY, previewW, previewH, 6, 0x30000000);
      GuiStyle.roundedOutline(context, previewX, previewY, previewW, previewH, 6, (int)(textAlpha * 50.0F) << 24 | (primary & 0xFFFFFF));

      if (this.client != null && this.client.player != null) {
         context.enableScissor(previewX + 1, previewY + 1, previewX + previewW - 1, previewY + previewH - 16);
         float ek = GuiScaleManager.renderScale();
         InventoryScreen.drawEntity(
            context, Math.round((previewX + 6) * ek), Math.round((previewY + 6) * ek), Math.round((previewX + previewW - 6) * ek), Math.round((previewY + previewH - 20) * ek),
            Math.max(1, Math.round(46 * ek)), 0.0625F, mouseX * ek, mouseY * ek, this.client.player
         );
         context.disableScissor();
      }
      String hint = "3D Interactive Preview";
      int hintW = this.textRenderer.getWidth(hint);
      GuiStyle.text(context, this.textRenderer, hint, previewX + (previewW - hintW) / 2, previewY + previewH - 14, subColor);

      // Right Column: Controls & Details
      int rightX = previewX + previewW + 16;
      int rightW = cardW - (rightX - x) - 14;

      // Header row with toggle switch
      this.drawGlowText(context, "Custom OBJ Model", rightX, cardY + 14, primary, textAlpha);
      int toggleW = 40;
      int toggleH = 16;
      int toggleX = rightX + rightW - toggleW;
      int toggleY = cardY + 14;
      GuiStyle.toggleSwitch(context, toggleX, toggleY, toggleW, toggleH, VoidCyanClient.isPlayerModelEnabled, VoidCyanClient.isPlayerModelEnabled ? 1.0F : 0.0F, primary, textAlpha);

      String activeStr = VoidCyanClient.isPlayerModelEnabled ? "● Custom model is ACTIVE" : "○ Disabled (vanilla skin)";
      int activeCol = VoidCyanClient.isPlayerModelEnabled ? 0xFF55FF99 : subColor;
      GuiStyle.text(context, this.textRenderer, activeStr, rightX, cardY + 30, activeCol);

      // Info Box
      int infoBoxY = cardY + 44;
      int infoBoxH = 64;
      GuiStyle.roundedRect(context, rightX, infoBoxY, rightW, infoBoxH, 4, 0x2214141E);
      GuiStyle.roundedOutline(context, rightX, infoBoxY, rightW, infoBoxH, 4, 0x25FFFFFF);

      boolean hasModel = PlayerModelManager.hasModel();
      boolean hasTex = PlayerModelManager.hasTexture();
      String modelInfo = hasModel
         ? "Model: model.obj (" + PlayerModelManager.getModel().tris.size() + " tris, bounds: "
            + String.format(java.util.Locale.ROOT, "%.1fx%.1fx%.1f", PlayerModelManager.getModel().widthX(), PlayerModelManager.getModel().heightY(), PlayerModelManager.getModel().depthZ()) + ")"
         : "Model: None loaded (vanilla player mesh)";
      String texInfo = hasTex ? "Texture: texture.png (loaded)" : (hasModel ? "Texture: Missing texture.png (white fallback)" : "Texture: Vanilla player skin");
      String statInfo = !this.clickGuiPmStatus.isEmpty() ? this.clickGuiPmStatus : (hasModel ? (VoidCyanClient.isPlayerModelEnabled ? "Model loaded and rendering in 3D" : "Model loaded (toggle switch ON to enable)") : "Click 'Import .obj' to load a 3D model");
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(modelInfo, rightW - 16), rightX + 8, infoBoxY + 8, hasModel ? textColor : subColor);
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(texInfo, rightW - 16), rightX + 8, infoBoxY + 24, hasTex ? 0xFF55FF99 : (hasModel ? 0xFFFFAA44 : subColor));
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis(statInfo, rightW - 16), rightX + 8, infoBoxY + 44, 0xFF00E5FF);

      // Buttons Row 1
      int btnGap = 8;
      int btnH = 20;
      int btnW = (rightW - btnGap) / 2;
      int row1Y = cardY + 118;
      this.drawClickGuiButton(context, mouseX, mouseY, rightX, row1Y, btnW, btnH, "Import .obj Model", primary, textAlpha);
      this.drawClickGuiButton(context, mouseX, mouseY, rightX + btnW + btnGap, row1Y, btnW, btnH, "Import Texture (.png)", primary, textAlpha);

      // Buttons Row 2
      int row2Y = row1Y + btnH + 6;
      this.drawClickGuiButton(context, mouseX, mouseY, rightX, row2Y, btnW, btnH, "Open Models Folder", primary, textAlpha);
      this.drawClickGuiButton(context, mouseX, mouseY, rightX + btnW + btnGap, row2Y, btnW, btnH, "Clear / Remove Model", primary, textAlpha);

      // Scale row: [-] Model Scale: 1.00x [+] [Reset]
      int row3Y = row2Y + btnH + 6;
      int smallW = 22;
      this.drawClickGuiButton(context, mouseX, mouseY, rightX, row3Y, smallW, btnH, "-", primary, textAlpha);
      String scaleLbl = String.format(java.util.Locale.ROOT, "Model Scale: %.2fx", VoidCyanClient.playerModelScale);
      GuiStyle.text(context, this.textRenderer, scaleLbl, rightX + smallW + 8, row3Y + 6, textColor);
      int plusX = rightX + smallW + 8 + this.textRenderer.getWidth(scaleLbl) + 8;
      this.drawClickGuiButton(context, mouseX, mouseY, plusX, row3Y, smallW, btnH, "+", primary, textAlpha);
      this.drawClickGuiButton(context, mouseX, mouseY, plusX + smallW + 6, row3Y, 44, btnH, "Reset", primary, textAlpha);

      // Footer
      int row4Y = row3Y + btnH + 6;
      this.drawClickGuiButton(context, mouseX, mouseY, rightX, row4Y, btnW, btnH, "Other Players: " + (VoidCyanClient.playerModelOthers ? "ON" : "OFF"), primary, textAlpha);
      this.drawClickGuiButton(context, mouseX, mouseY, rightX + btnW + btnGap, row4Y, btnW, btnH, "Hide Armor: " + (VoidCyanClient.playerModelHideArmor ? "ON" : "OFF"), primary, textAlpha);
      this.drawClickGuiButton(context, mouseX, mouseY, rightX, row4Y + btnH + 6, btnW, btnH, "Hide Held: " + (VoidCyanClient.playerModelHideHeld ? "ON" : "OFF"), primary, textAlpha);
      int footY = row4Y + 2 * (btnH + 6) + 4;
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis("• Place your Wavefront .obj file as model.obj and skin as texture.png", rightW), rightX, footY, subColor);
      GuiStyle.text(context, this.textRenderer, this.trimWithEllipsis("• Triangles & quads; dense models are simplified automatically. Auto-fits to player height.", rightW), rightX, footY + 12, subColor);
   }

   private void drawClickGuiButton(DrawContext context, int mouseX, int mouseY, int bx, int by, int bw, int bh, String label, int primaryColor, float textAlpha) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, by, bw, bh);
      GuiStyle.roundedRect(context, bx, by, bw, bh, 3, (int)(textAlpha * (hov ? 140 : 90)) << 24 | 0x2A2434);
      GuiStyle.roundedOutline(context, bx, by, bw, bh, 3, (int)(textAlpha * (hov ? 180 : 90)) << 24 | (primaryColor & 0xFFFFFF));
      int tw = this.textRenderer.getWidth(label);
      int col = (int)(textAlpha * 240.0F) << 24 | 0x00FFFFFF;
      float sc = tw > bw - 8 ? Math.max(0.5F, (bw - 8) / (float)tw) : 1.0F;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(bx + (bw - tw * sc) / 2.0F, by + (bh - 8 * sc) / 2.0F);
      context.getMatrices().scale(sc, sc);
      GuiStyle.text(context, this.textRenderer, label, 0, 0, col);
      context.getMatrices().popMatrix();
   }

   private boolean handlePlayerModelClick(double mouseX, double mouseY, int x, int y, int width) {
      int cardY = y + 36 - this.scrollOffset;
      int cardW = width - 20;
      int previewW = 150;
      int previewX = x + 12;
      int rightX = previewX + previewW + 16;
      int rightW = cardW - (rightX - x) - 14;

      // Toggle switch
      int toggleW = 40;
      int toggleH = 16;
      int toggleX = rightX + rightW - toggleW;
      int toggleY = cardY + 14;
      if (GuiStyle.inRect(mouseX, mouseY, toggleX, toggleY, toggleW, toggleH)) {
         VoidCyanClient.isPlayerModelEnabled = !VoidCyanClient.isPlayerModelEnabled;
         VoidCyanClient.saveConfig();
         return true;
      }

      int btnGap = 8;
      int btnH = 20;
      int btnW = (rightW - btnGap) / 2;
      int row1Y = cardY + 118;
      int row2Y = row1Y + btnH + 6;

      // Button 1: Import .obj
      if (GuiStyle.inRect(mouseX, mouseY, rightX, row1Y, btnW, btnH)) {
         this.openClickGuiObjPicker();
         return true;
      }

      // Button 2: Import Texture
      if (GuiStyle.inRect(mouseX, mouseY, rightX + btnW + btnGap, row1Y, btnW, btnH)) {
         this.openClickGuiTexturePicker();
         return true;
      }

      // Button 3: Open Models Folder
      if (GuiStyle.inRect(mouseX, mouseY, rightX, row2Y, btnW, btnH)) {
         try {
            Files.createDirectories(PlayerModelManager.MODEL_DIR);
            Util.getOperatingSystem().open(PlayerModelManager.MODEL_DIR.toFile());
         } catch (Exception ignored) {}
         return true;
      }

      // Button 4: Remove Model
      int row3Y = row2Y + btnH + 6;
      int smallW = 22;
      String scaleLbl = String.format(java.util.Locale.ROOT, "Model Scale: %.2fx", VoidCyanClient.playerModelScale);
      int plusX = rightX + smallW + 8 + this.textRenderer.getWidth(scaleLbl) + 8;
      if (GuiStyle.inRect(mouseX, mouseY, rightX, row3Y, smallW, btnH)) {
         VoidCyanClient.playerModelScale = Math.max(0.05F, Math.round(VoidCyanClient.playerModelScale / 1.1F * 100.0F) / 100.0F);
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, plusX, row3Y, smallW, btnH)) {
         VoidCyanClient.playerModelScale = Math.min(20.0F, Math.round(VoidCyanClient.playerModelScale * 1.1F * 100.0F) / 100.0F);
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, plusX + smallW + 6, row3Y, 44, btnH)) {
         VoidCyanClient.playerModelScale = 1.0F;
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, rightX, row3Y + btnH + 6, btnW, btnH)) {
         VoidCyanClient.playerModelOthers = !VoidCyanClient.playerModelOthers;
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, rightX, row3Y + 2 * (btnH + 6), btnW, btnH)) {
         VoidCyanClient.playerModelHideHeld = !VoidCyanClient.playerModelHideHeld;
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, rightX + btnW + btnGap, row3Y + btnH + 6, btnW, btnH)) {
         VoidCyanClient.playerModelHideArmor = !VoidCyanClient.playerModelHideArmor;
         VoidCyanClient.saveConfig();
         return true;
      }

      if (GuiStyle.inRect(mouseX, mouseY, rightX + btnW + btnGap, row2Y, btnW, btnH)) {
         PlayerModelManager.clearModel();
         this.clickGuiPmStatus = "Model removed";
         return true;
      }

      return false;
   }

   private void openClickGuiObjPicker() {
      if (this.clickGuiPmPickerRunning) return;
      this.clickGuiPmPickerRunning = true;
      this.clickGuiPmStatus = "Opening file dialog...";
      Thread t = new Thread(() -> {
         try {
            String result;
            try (MemoryStack stack = MemoryStack.stackPush()) {
               PointerBuffer filterPatterns = stack.pointers(stack.UTF8("*.obj"));
               result = TinyFileDialogs.tinyfd_openFileDialog(
                     "Import .obj Model", "", filterPatterns, "Wavefront OBJ (*.obj)", false);
            }
            if (result != null && !result.isBlank()) {
               try {
                  PlayerModelManager.importModel(Path.of(result));
                  this.clickGuiPmStatus = "Imported: " + Path.of(result).getFileName();
               } catch (Exception e) {
                  this.clickGuiPmStatus = "Error: " + e.getMessage();
               }
            } else {
               this.clickGuiPmStatus = "";
            }
         } finally {
            this.clickGuiPmPickerRunning = false;
         }
      }, "voidcyan-clickgui-obj-picker");
      t.setDaemon(true);
      t.start();
   }

   private void openClickGuiTexturePicker() {
      if (this.clickGuiPmPickerRunning) return;
      this.clickGuiPmPickerRunning = true;
      this.clickGuiPmStatus = "Opening file dialog...";
      Thread t = new Thread(() -> {
         try {
            String result;
            try (MemoryStack stack = MemoryStack.stackPush()) {
               PointerBuffer filterPatterns = stack.pointers(stack.UTF8("*.png"));
               result = TinyFileDialogs.tinyfd_openFileDialog(
                     "Import Texture", "", filterPatterns, "PNG Image (*.png)", false);
            }
            if (result != null && !result.isBlank()) {
               try {
                  Files.createDirectories(PlayerModelManager.MODEL_DIR);
                  Files.copy(Path.of(result), PlayerModelManager.TEXTURE_FILE, StandardCopyOption.REPLACE_EXISTING);
                  MinecraftClient.getInstance().execute(PlayerModelManager::reloadTexture);
                  this.clickGuiPmStatus = "Texture imported";
               } catch (Exception e) {
                  this.clickGuiPmStatus = "Error: " + e.getMessage();
               }
            } else {
               this.clickGuiPmStatus = "";
            }
         } finally {
            this.clickGuiPmPickerRunning = false;
         }
      }, "voidcyan-clickgui-tex-picker");
      t.setDaemon(true);
      t.start();
   }

   private static class BackgroundFile {
      String name;
      String displayName;
      float animationProgress = 0.0F;
      File file;
      boolean isDirectory;
      long size;

      BackgroundFile(String name, File file) {
         this.name = name;
         this.displayName = name.length() > 25 ? name.substring(0, 22) + "..." : name;
         this.file = file;
         this.isDirectory = file.isDirectory();
         this.size = file.length();
      }
   }

   public static class HudElement {
      public String name;
      public Supplier<Boolean> isEnabled;
      public Supplier<Integer> getX;
      public Supplier<Integer> getY;
      public Supplier<Float> getScale;
      public Consumer<Integer> setX;
      public Consumer<Integer> setY;
      public Consumer<Float> setScale;
      public Supplier<Integer> getWidth;
      public Supplier<Integer> getHeight;

      public HudElement(
         String name,
         Supplier<Boolean> isEnabled,
         Supplier<Integer> getX,
         Supplier<Integer> getY,
         Supplier<Float> getScale,
         Consumer<Integer> setX,
         Consumer<Integer> setY,
         Consumer<Float> setScale,
         Supplier<Integer> getWidth,
         Supplier<Integer> getHeight
      ) {
         this.name = name;
         this.isEnabled = isEnabled;
         // Alignment (HudAlign): drawn where the chosen side stays put; moving or resizing makes the current width the reference
         com.voidcyan.client.module.HudAlign.register(name, getWidth);
         this.getX = () -> com.voidcyan.client.module.HudAlign.x(name, getX.get(), getScale.get());
         this.getY = getY;
         this.getScale = getScale;
         this.setX = x -> {
            setX.accept(x);
            com.voidcyan.client.module.HudAlign.mark(name);
         };
         this.setY = setY;
         this.setScale = v -> {
            setScale.accept(v);
            com.voidcyan.client.module.HudAlign.mark(name);
         };
         this.getWidth = getWidth;
         this.getHeight = getHeight;
      }
   }

   private static class ModuleInfo {
      String name;
      String description = "";
      Runnable toggle;
      boolean enabled;
      float animationProgress = 0.0F;
      float hoverProgress = 0.0F;
      float searchAnimationProgress = 1.0F;
      float currentX = -1.0F;
      float currentY = -1.0F;
      boolean wasEnabled = false;
      Runnable openSettings = null;
      boolean settingsButtonOpensSettings = false;
      Runnable resetHudPosition = null;

      ModuleInfo(String name, Runnable toggle, boolean enabled) {
         this.name = name;
         this.toggle = toggle;
         this.enabled = enabled;
         this.wasEnabled = enabled;
      }

      ModuleInfo(String name, Runnable toggle, boolean enabled, Runnable openSettings) {
         this.name = name;
         this.toggle = toggle;
         this.enabled = enabled;
         this.wasEnabled = enabled;
         this.openSettings = openSettings;
      }

      ModuleInfo(String name, Runnable toggle, boolean enabled, Runnable openSettings, Runnable resetHudPosition) {
         this(name, toggle, enabled, openSettings);
         this.resetHudPosition = resetHudPosition;
      }

      ModuleInfo(String name, Runnable toggle, boolean enabled, Runnable openSettings, boolean settingsButtonOpensSettings) {
         this(name, toggle, enabled, openSettings);
         this.settingsButtonOpensSettings = settingsButtonOpensSettings;
      }

      ClickGuiScreen.ModuleInfo desc(String d) {
         this.description = d;
         return this;
      }
   }

   private static class Screenshot {
      String name;
      String originalName;
      String editableName;
      float animationProgress = 0.0F;
      boolean isEditing = false;
      File file;

      Screenshot(String name) {
         this.name = name;
         this.originalName = name;
         this.editableName = name.substring(0, name.lastIndexOf(46));
         this.file = new File(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots").toFile(), name);
      }

      private File sizeOf;
      private long size;

      long fileSize() {
         if (this.sizeOf != this.file) {
            this.sizeOf = this.file;
            this.size = this.file.exists() ? this.file.length() : 0L;
         }
         return this.size;
      }
   }
}
