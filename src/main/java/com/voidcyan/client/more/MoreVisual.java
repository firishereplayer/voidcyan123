package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.voidcyan.client.mixin.accessor.MoreBreakingAccessor;
import com.voidcyan.client.social.FriendManager;
import java.io.InputStream;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** Visual: Custom Clouds, Break Progress, Enchant Glint, Armor Hider. */
public final class MoreVisual {
   private MoreVisual() {
   }

   private static final String[] COLOR3 = {"Theme", "Custom", "Progress (red to green)"};

   static void init() {
   }

   static void tick(MinecraftClient mc) {
      tickBreak(mc);
      tickGlint(mc);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
      if (on[BREAK_PROGRESS] && !editor) renderBreak(ctx, mc, mc.getRenderTickCounter().getTickProgress(true));
   }

   static int previewHeight(int module) {
      return switch (module) {
         case CLOUDS -> 64;
         case BREAK_PROGRESS -> 60;
         case GLINT -> 40;
         case ARMOR_HIDER -> 62;
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      switch (module) {
         case CLOUDS -> previewClouds(ctx, mc, x, y, w, h);
         case BREAK_PROGRESS -> {
            float p = Math.min(1.0F, (now() % 2200L) / 1600.0F);
            float cx = x + w / 2.0F, cy = y + h / 2.0F - 10.0F;
            int icx = Math.round(cx), icy = Math.round(cy);
            ctx.fill(icx, icy - 3, icx + 1, icy + 4, 0xC0FFFFFF);
            ctx.fill(icx - 3, icy, icx + 4, icy + 1, 0xC0FFFFFF);
            drawBreak(ctx, mc, cx, cy, p, (1.0F - p) * 1.6F, 1.0F, new ItemStack(Items.DEEPSLATE_IRON_ORE));
         }
         case GLINT -> {
            ItemStack[] items = {
               new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.BOW),
               new ItemStack(Items.TRIDENT), new ItemStack(Items.DIAMOND_PICKAXE)
            };
            float s = 1.5F;
            int gap = 30, total = gap * (items.length - 1) + Math.round(16 * s);
            int sx = x + (w - total) / 2, sy = y + (h - Math.round(16 * s)) / 2;
            for (int i = 0; i < items.length; i++) {
               items[i].set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
               ctx.getMatrices().pushMatrix();
               ctx.getMatrices().translate(sx + i * gap, sy);
               ctx.getMatrices().scale(s, s);
               ctx.drawItem(items[i], 0, 0);
               ctx.getMatrices().popMatrix();
            }
         }
         case ARMOR_HIDER -> previewArmor(ctx, mc, x, y, w, h);
         default -> {
         }
      }
   }

   static int scaleRgb(int rgb, float k) {
      int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * k));
      int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * k));
      int b = Math.min(255, Math.round((rgb & 0xFF) * k));
      return r << 16 | g << 8 | b;
   }

   static int hue(long periodMs, float sat) {
      return java.awt.Color.HSBtoRGB((now() % periodMs) / (float)periodMs, sat, 1.0F) & 0xFFFFFF;
   }

   // ================================================================ Custom Clouds

   static final Opt CC_HEIGHT_ON = Opt.bool(CLOUDS, "cc.heighton", "Change the height", true);
   static final Opt CC_HEIGHT = Opt.num(CLOUDS, "cc.height", "Height", 64, 320, 192).fmt(v -> "Y " + v).when(CC_HEIGHT_ON::b);
   static final Opt CC_SPEED = Opt.num(CLOUDS, "cc.speed", "Speed", 0, 500, 100).fmt(v -> v == 0 ? "Still" : v + "%");
   static final Opt CC_MODE = Opt.pick(CLOUDS, "cc.mode", "Color", new String[]{"World", "Custom", "Theme", "Rainbow", "Sunset"}, 1);
   static final Opt CC_COLOR = Opt.color(CLOUDS, "cc.color", "Custom color", 0xE8F6FF).when(() -> CC_MODE.i() == 1);
   static final Opt CC_SHADE = Opt.bool(CLOUDS, "cc.shade", "Darker at night", true)
      .desc("Keeps the day and night light on your color.")
      .when(() -> CC_MODE.i() != 0);
   static final Opt CC_OPACITY = Opt.num(CLOUDS, "cc.opacity", "Opacity", 0, 100, 80).fmt(v -> v + "%");
   static final Opt CC_STYLE = Opt.pick(CLOUDS, "cc.style", "Style", new String[]{"Game setting", "Flat", "3D"}, 0)
      .desc("Clouds turned off in video settings (or by Optimize) stay off.");

   /** The arguments the cloud renderer is called with after this module changes them. */
   public static final class CloudArgs {
      public int color;
      public CloudRenderMode mode;
      public float height;
      public long ticks;
      public float tickProgress;
   }

   private static final CloudArgs CLOUD = new CloudArgs();
   private static double cloudClock = Double.NaN, cloudLast;

   static CloudArgs clouds(int color, CloudRenderMode mode, float height, long ticks, float tickProgress) {
      if (!on[CLOUDS]) {
         cloudClock = Double.NaN;
         return null;
      }
      // Its own clock, so a speed change carries on smoothly instead of jumping the clouds somewhere else
      double t = ticks + (double)tickProgress;
      if (Double.isNaN(cloudClock) || t < cloudLast || t - cloudLast > 200.0) cloudClock = t;
      else cloudClock += (t - cloudLast) * CC_SPEED.i() / 100.0;
      cloudLast = t;
      CloudArgs a = CLOUD;
      a.color = cloudColor(color);
      a.mode = switch (CC_STYLE.i()) {
         case 1 -> CloudRenderMode.FAST;
         case 2 -> CloudRenderMode.FANCY;
         default -> mode;
      };
      a.height = CC_HEIGHT_ON.b() ? CC_HEIGHT.i() + 0.33F : height;
      long whole = (long)Math.floor(cloudClock);
      a.ticks = whole;
      a.tickProgress = (float)(cloudClock - whole);
      return a;
   }

   static int cloudColor(int vanilla) {
      int rgb = switch (CC_MODE.i()) {
         case 0 -> vanilla & 0xFFFFFF;
         case 1 -> CC_COLOR.i();
         case 2 -> theme() & 0xFFFFFF;
         case 3 -> hue(24000L, 0.32F);
         default -> mix(0xFFFFB38A, 0xFFFF94C6, 0.5F + 0.5F * (float)Math.sin(now() / 5000.0)) & 0xFFFFFF;
      };
      if (CC_MODE.i() != 0 && CC_SHADE.b()) {
         float light = Math.max(vanilla >> 16 & 0xFF, Math.max(vanilla >> 8 & 0xFF, vanilla & 0xFF)) / 255.0F;
         rgb = scaleRgb(rgb, light);
      }
      return Math.round(CC_OPACITY.i() * 2.55F) << 24 | rgb;
   }

   private static double previewDrift;
   private static long previewLast;

   private static void previewClouds(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      int fw = Math.min(w - 20, 240), fx = x + (w - fw) / 2, top = y + 2, bot = y + h - 2;
      long n = now();
      if (previewLast != 0L && n - previewLast < 500L) previewDrift += (n - previewLast) / 1000.0 * 14.0 * CC_SPEED.i() / 100.0;
      previewLast = n;
      ctx.enableScissor(fx, top, fx + fw, bot);
      ctx.fillGradient(fx, top, fx + fw, bot, 0xFF5B8ED6, 0xFF9CC4EC);
      ctx.fill(fx, bot - 9, fx + fw, bot, 0xFF4F8A3C);
      ctx.fill(fx, bot - 9, fx + fw, bot - 8, 0xFF6BAA50);
      int col = cloudColor(0xFFFFFFFF);
      float hh = CC_HEIGHT_ON.b() ? CC_HEIGHT.i() : 192.0F;
      int cy = Math.round(bot - 16 - (hh - 64.0F) / 256.0F * (bot - top - 30));
      boolean fancy = CC_STYLE.i() == 2 || CC_STYLE.i() == 0 && mc.options.getCloudRenderModeValue() == CloudRenderMode.FANCY;
      int step = 52, off = (int)(previewDrift % step);
      int shade = MoreModules.alpha(0xFF000000 | scaleRgb(col & 0xFFFFFF, 0.72F), (col >>> 24) / 255.0F);
      for (int i = -1; i <= fw / step + 1; i++) {
         int bx = fx + i * step + off;
         int len = 26 + Math.floorMod(i * 7, 3) * 6;
         ctx.fill(bx, cy - 3, bx + len, cy + 3, col);
         ctx.fill(bx + 5, cy - 7, bx + len - 8, cy - 3, col);
         if (fancy) ctx.fill(bx, cy + 3, bx + len, cy + 5, shade);
      }
      String info = (CC_HEIGHT_ON.b() ? "Y " + CC_HEIGHT.i() : "Normal height") + "  ·  " + (CC_SPEED.i() == 0 ? "still" : CC_SPEED.i() + "% speed");
      ctx.drawTextWithShadow(mc.textRenderer, info, fx + 4, top + 3, 0xFFFFFFFF);
      ctx.disableScissor();
   }

   // ================================================================ Break Progress

   static final Opt BP_STYLE = Opt.pick(BREAK_PROGRESS, "bp.style", "Style", new String[]{"Ring", "Bar", "Text only"}, 0);
   static final Opt BP_SIZE = Opt.num(BREAK_PROGRESS, "bp.size", "Ring size", 6, 30, 11).when(() -> BP_STYLE.i() == 0);
   static final Opt BP_PCT = Opt.bool(BREAK_PROGRESS, "bp.pct", "Show percent", true);
   static final Opt BP_TIME = Opt.bool(BREAK_PROGRESS, "bp.time", "Show time left", true);
   static final Opt BP_BLOCK = Opt.bool(BREAK_PROGRESS, "bp.block", "Show the block", false);
   static final Opt BP_MODE = Opt.pick(BREAK_PROGRESS, "bp.mode", "Color", COLOR3, 2);
   static final Opt BP_COLOR = Opt.color(BREAK_PROGRESS, "bp.color", "Custom color", 0x55FFFF).when(() -> BP_MODE.i() == 1);
   static final Opt BP_X = Opt.num(BREAK_PROGRESS, "bp.x", "Move sideways", -150, 150, 0);
   static final Opt BP_Y = Opt.num(BREAK_PROGRESS, "bp.y", "Move up or down", -120, 120, 0);
   static final Opt BP_PING = Opt.bool(BREAK_PROGRESS, "bp.ping", "Click when the block breaks", false);

   private static boolean bpActive;
   private static float bpProgress, bpDelta, bpLast;
   private static long bpEnd;
   private static BlockPos bpPos;
   private static ItemStack bpStack = ItemStack.EMPTY;

   private static void tickBreak(MinecraftClient mc) {
      if (!on[BREAK_PROGRESS] || mc.interactionManager == null || mc.world == null || mc.player == null) {
         bpActive = false;
         return;
      }
      MoreBreakingAccessor acc = (MoreBreakingAccessor)mc.interactionManager;
      BlockPos pos = acc.voidcyan$breakingPos();
      if (acc.voidcyan$breaking() && pos != null) {
         BlockState st = mc.world.getBlockState(pos);
         if (!bpActive || !pos.equals(bpPos)) {
            bpPos = pos.toImmutable();
            bpStack = new ItemStack(st.getBlock().asItem());
         }
         bpActive = true;
         bpProgress = acc.voidcyan$breakingProgress();
         bpDelta = st.calcBlockBreakingDelta(mc.player, mc.world, pos);
      } else if (bpActive) {
         bpActive = false;
         bpEnd = now();
         boolean broke = bpPos != null && mc.world.getBlockState(bpPos).isAir();
         bpLast = broke ? 1.0F : bpProgress;
         if (broke && BP_PING.b()) sound("minecraft:block.note_block.hat", 1.7F, 0.45F);
      }
   }

   private static void renderBreak(DrawContext ctx, MinecraftClient mc, float delta) {
      float p, left, a = 1.0F;
      if (bpActive) {
         p = Math.min(1.0F, bpProgress + bpDelta * delta);
         left = bpDelta > 0.0F ? (1.0F - p) / bpDelta / 20.0F : -1.0F;
      } else {
         long since = now() - bpEnd;
         if (bpEnd == 0L || since > 350L) return;
         a = 1.0F - since / 350.0F;
         p = bpLast;
         left = 0.0F;
      }
      float cx = ctx.getScaledWindowWidth() / 2.0F + BP_X.i(), cy = ctx.getScaledWindowHeight() / 2.0F + BP_Y.i();
      drawBreak(ctx, mc, cx, cy, p, left, a, bpStack);
   }

   private static int breakColor(float p) {
      return switch (BP_MODE.i()) {
         case 0 -> theme();
         case 1 -> BP_COLOR.argb();
         default -> p < 0.5F ? mix(0xFFE04848, 0xFFF0D040, p * 2.0F) : mix(0xFFF0D040, 0xFF5BE05B, (p - 0.5F) * 2.0F);
      };
   }

   private static void drawBreak(DrawContext ctx, MinecraftClient mc, float cx, float cy, float p, float left, float a, ItemStack stack) {
      int col = MoreModules.alpha(breakColor(p), a);
      String label = BP_PCT.b() ? Math.round(p * 100.0F) + "%" : "";
      if (BP_TIME.b() && left >= 0.0F) {
         String t = left <= 0.05F ? "done" : String.format(Locale.ROOT, "%.1fs", left);
         label = label.isEmpty() ? t : label + "  " + t;
      }
      int icx = Math.round(cx), icy = Math.round(cy);
      int textY;
      float iconX, iconY;
      switch (BP_STYLE.i()) {
         case 0 -> {
            float r = BP_SIZE.i();
            ring(ctx, cx + 0.5F, cy + 0.5F, r, 1.8F, 0.0F, 1.0F, MoreModules.alpha(0x60000000, a));
            ring(ctx, cx + 0.5F, cy + 0.5F, r, 1.8F, 0.0F, p, col);
            textY = Math.round(cy + r + 4.0F);
            iconX = cx - r - 16.0F;
            iconY = cy - 6.0F;
         }
         case 1 -> {
            int bw = 46, bx = icx - bw / 2, by = icy + 9;
            ctx.fill(bx - 1, by - 1, bx + bw + 1, by + 4, MoreModules.alpha(0xA0000000, a));
            ctx.fill(bx, by, bx + Math.round(bw * p), by + 3, col);
            textY = by + 7;
            iconX = bx - 15.0F;
            iconY = by - 5.0F;
         }
         default -> {
            textY = icy + 9;
            iconX = cx - mc.textRenderer.getWidth(label) / 2.0F - 15.0F;
            iconY = textY - 2.0F;
         }
      }
      if (!label.isEmpty()) {
         int lc = BP_STYLE.i() == 2 ? MoreModules.alpha(0xFF000000 | col & 0xFFFFFF, Math.max(0.05F, a)) : MoreModules.alpha(0xFFFFFFFF, Math.max(0.05F, a));
         ctx.drawCenteredTextWithShadow(mc.textRenderer, label, icx, textY, lc);
      }
      if (BP_BLOCK.b() && stack != null && !stack.isEmpty() && a > 0.5F) {
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(iconX, iconY);
         ctx.getMatrices().scale(0.75F, 0.75F);
         ctx.drawItem(stack, 0, 0);
         ctx.getMatrices().popMatrix();
      }
   }

   // ================================================================ Enchant Glint

   static final Opt GL_MODE = Opt.pick(GLINT, "gl.mode", "Color", new String[]{"Custom", "Theme", "Rainbow", "Fade between two"}, 0);
   static final Opt GL_COLOR = Opt.color(GLINT, "gl.color", "Color", 0x4DE8FF).when(() -> GL_MODE.i() == 0 || GL_MODE.i() == 3);
   static final Opt GL_COLOR2 = Opt.color(GLINT, "gl.color2", "Second color", 0xFF4DD2).when(() -> GL_MODE.i() == 3);
   static final Opt GL_CYCLE = Opt.num(GLINT, "gl.cycle", "Color change time", 1, 30, 6).fmt(v -> v + "s").when(() -> GL_MODE.i() >= 2);
   static final Opt GL_BRIGHT = Opt.num(GLINT, "gl.bright", "Brightness", 30, 250, 120).fmt(v -> v + "%");
   static final Opt GL_SPEED = Opt.num(GLINT, "gl.speed", "Speed", 0, 500, 100).fmt(v -> v == 0 ? "Still" : v + "%");
   static final Opt GL_SIZE = Opt.num(GLINT, "gl.size", "Pattern size", 25, 400, 100).fmt(v -> v + "%");
   static final Opt GL_ITEMS = Opt.bool(GLINT, "gl.items", "Recolor items", true);
   static final Opt GL_ARMOR = Opt.bool(GLINT, "gl.armor", "Recolor worn armor and tridents", true);

   private static final Identifier[] GLINT_IDS = {ItemRenderer.ITEM_ENCHANTMENT_GLINT, ItemRenderer.ENTITY_ENCHANTMENT_GLINT};
   private static final int[][] glintOrig = new int[2][];
   private static final int[] glintW = new int[2], glintH = new int[2], glintLastColor = {-1, -1};
   private static final float[] glintMax = new float[2];
   private static final GpuTexture[] glintGpu = new GpuTexture[2];
   private static final boolean[] glintTinted = new boolean[2];
   private static final NativeImage[] glintImg = new NativeImage[2];
   private static double glintClock = -1.0;
   private static long glintReal;

   private static int glintColor() {
      return switch (GL_MODE.i()) {
         case 1 -> theme() & 0xFFFFFF;
         case 2 -> hue(GL_CYCLE.i() * 1000L, 0.75F);
         case 3 -> {
            float t = 0.5F + 0.5F * (float)Math.sin(now() / (GL_CYCLE.i() * 1000.0 / (Math.PI * 2.0)));
            yield mix(0xFF000000 | GL_COLOR.i(), 0xFF000000 | GL_COLOR2.i(), t) & 0xFFFFFF;
         }
         default -> GL_COLOR.i();
      };
   }

   private static GpuTexture glintTexture(MinecraftClient mc, int i) {
      try {
         return mc.getTextureManager().getTexture(GLINT_IDS[i]).getGlTexture();
      } catch (Throwable t) {
         return null;
      }
   }

   private static void tickGlint(MinecraftClient mc) {
      for (int i = 0; i < 2; i++) {
         boolean want = on[GLINT] && (i == 0 ? GL_ITEMS.b() : GL_ARMOR.b());
         if (!want && !glintTinted[i]) continue;
         GpuTexture tex = glintTexture(mc, i);
         if (tex == null || tex.isClosed()) continue;
         if (tex != glintGpu[i]) {
            // A resource reload made a fresh texture: start over from its own pixels
            glintGpu[i] = tex;
            glintTinted[i] = false;
            glintOrig[i] = null;
            glintLastColor[i] = -1;
         }
         if (glintOrig[i] == null && !readGlint(mc, i, tex)) continue;
         if (want) {
            int rgb = glintColor();
            int key = rgb ^ GL_BRIGHT.i() << 24;
            if (key != glintLastColor[i] || !glintTinted[i]) {
               writeGlint(i, tex, rgb, GL_BRIGHT.i() / 100.0F);
               glintLastColor[i] = key;
               glintTinted[i] = true;
            }
         } else {
            writeGlint(i, tex, -1, 1.0F);
            glintTinted[i] = false;
            glintLastColor[i] = -1;
         }
      }
   }

   private static boolean readGlint(MinecraftClient mc, int i, GpuTexture tex) {
      Optional<Resource> res = mc.getResourceManager().getResource(GLINT_IDS[i]);
      if (res.isEmpty()) return false;
      try (InputStream in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
         int w = img.getWidth(), h = img.getHeight();
         if (w != tex.getWidth(0) || h != tex.getHeight(0)) return false;
         int[] px = new int[w * h];
         float max = 0.01F;
         for (int yy = 0; yy < h; yy++) {
            for (int xx = 0; xx < w; xx++) {
               int c = img.getColorArgb(xx, yy);
               px[yy * w + xx] = c;
               max = Math.max(max, Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)) / 255.0F);
            }
         }
         glintOrig[i] = px;
         glintW[i] = w;
         glintH[i] = h;
         glintMax[i] = max;
         if (glintImg[i] != null) glintImg[i].close();
         glintImg[i] = new NativeImage(w, h, false);
         return true;
      } catch (Throwable t) {
         return false;
      }
   }

   /** Writes the glint texture tinted to rgb, or its own pixels when rgb is -1. */
   private static void writeGlint(int i, GpuTexture tex, int rgb, float bright) {
      int[] px = glintOrig[i];
      NativeImage img = glintImg[i];
      if (px == null || img == null) return;
      int w = glintW[i], h = glintH[i];
      float cr = (rgb >> 16 & 0xFF) / 255.0F, cg = (rgb >> 8 & 0xFF) / 255.0F, cb = (rgb & 0xFF) / 255.0F;
      for (int yy = 0; yy < h; yy++) {
         for (int xx = 0; xx < w; xx++) {
            int c = px[yy * w + xx];
            if (rgb == -1) {
               img.setColorArgb(xx, yy, c);
               continue;
            }
            float l = Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)) / 255.0F / glintMax[i] * bright;
            int r = Math.min(255, Math.round(cr * l * 255.0F)), g = Math.min(255, Math.round(cg * l * 255.0F)), b = Math.min(255, Math.round(cb * l * 255.0F));
            img.setColorArgb(xx, yy, c & 0xFF000000 | r << 16 | g << 8 | b);
         }
      }
      try {
         RenderSystem.getDevice().createCommandEncoder().writeToTexture(tex, img);
      } catch (Throwable t) {
         glintOrig[i] = null;
      }
   }

   /** The clock the glint scrolls by, slowed down or sped up. */
   static long glintTime(long real) {
      if (!on[GLINT]) {
         glintClock = -1.0;
         return real;
      }
      if (glintClock < 0.0) {
         glintClock = real;
         glintReal = real;
      }
      long d = real - glintReal;
      glintReal = real;
      if (d > 0L && d < 2000L) glintClock += d * GL_SPEED.i() / 100.0;
      return (long)glintClock;
   }

   static float glintScale(float scale) {
      return on[GLINT] ? scale * 100.0F / GL_SIZE.i() : scale;
   }

   // ================================================================ Armor Hider

   static final Opt AH_SELF = Opt.bool(ARMOR_HIDER, "ah.self", "On you", true);
   static final Opt AH_OTHERS = Opt.pick(ARMOR_HIDER, "ah.others", "On other players", new String[]{"Nobody", "Friends", "Everyone"}, 0);
   static final Opt AH_MOBS = Opt.bool(ARMOR_HIDER, "ah.mobs", "On mobs and armor stands", false);
   static final Opt AH_SEC = Opt.section(ARMOR_HIDER, "Pieces to hide");
   static final Opt AH_HEAD = Opt.bool(ARMOR_HIDER, "ah.head", "Helmet", true);
   static final Opt AH_CHEST = Opt.bool(ARMOR_HIDER, "ah.chest", "Chestplate", true);
   static final Opt AH_LEGS = Opt.bool(ARMOR_HIDER, "ah.legs", "Leggings", true);
   static final Opt AH_FEET = Opt.bool(ARMOR_HIDER, "ah.feet", "Boots", true);

   private static boolean pieceHidden(EquipmentSlot slot) {
      return switch (slot) {
         case HEAD -> AH_HEAD.b();
         case CHEST -> AH_CHEST.b();
         case LEGS -> AH_LEGS.b();
         case FEET -> AH_FEET.b();
         default -> false;
      };
   }

   static boolean hideArmor(BipedEntityRenderState state, EquipmentSlot slot) {
      if (!on[ARMOR_HIDER] || !pieceHidden(slot)) return false;
      if (state instanceof PlayerEntityRenderState ps) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.player != null && ps.id == mc.player.getId()) return AH_SELF.b();
         int who = AH_OTHERS.i();
         if (who == 2) return true;
         if (who == 1 && mc.world != null && mc.world.getEntityById(ps.id) instanceof PlayerEntity p) return FriendManager.isFriend(p.getGameProfile().name());
         return false;
      }
      return AH_MOBS.b();
   }

   private static void previewArmor(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
      ItemStack[] fallback = {
         new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)
      };
      int gap = 40, total = gap * 3 + 16, sx = x + (w - total) / 2, sy = y + 5;
      for (int i = 0; i < 4; i++) {
         ItemStack worn = mc.player.getEquippedStack(slots[i]);
         ItemStack st = worn.isEmpty() ? fallback[i] : worn;
         int ix = sx + i * gap;
         boolean hid = pieceHidden(slots[i]);
         ctx.fill(ix - 3, sy - 3, ix + 19, sy + 19, hid ? 0x40E04848 : 0x405BE05B);
         ctx.drawItem(st, ix, sy);
         if (hid) {
            for (int k = 0; k < 18; k++) ctx.fill(ix - 1 + k, sy + 16 - k, ix + k + 1, sy + 18 - k, 0xD0E04848);
         }
         ctx.drawCenteredTextWithShadow(mc.textRenderer, hid ? "Hidden" : "Shown", ix + 8, sy + 22, hid ? 0xFFFF8A8A : 0xFF9AF0A0);
      }
      String who = (AH_SELF.b() ? "You" : "Not you") + "  ·  others: " + AH_OTHERS.choices[AH_OTHERS.i()].toLowerCase(Locale.ROOT) + (AH_MOBS.b() ? "  ·  mobs" : "");
      ctx.drawCenteredTextWithShadow(mc.textRenderer, who, x + w / 2, y + h - 10, 0xFFB8C4D0);
   }
}
