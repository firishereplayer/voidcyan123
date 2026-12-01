package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.voidcyan.client.mixin.accessor.RenderLayerInvoker;
import com.voidcyan.client.mixin.accessor.RenderPipelinesAccessor;
import com.voidcyan.client.mixin.accessor.SpriteAtlasAccessor;
import com.voidcyan.client.mixin.accessor.SpriteContentsMipAccessor;
import com.voidcyan.client.mixin.accessor.SpritePaddingAccessor;
import com.voidcyan.client.module.WaypointRenderer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.FoliageColors;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * World Change: turns the whole world into a theme. The block atlas is repainted in place from each texture's own
 * pixels (so turning it off puts the exact original back), animated textures (water, lava, fire) get every frame
 * repainted too, and the sky, fog, a screen effect and some floating decor follow the theme. The repaint runs on a
 * worker thread; only the upload happens on the render thread.
 */
public final class WorldChange {
   private WorldChange() {
   }

   // New themes go at the end: the saved choice is an index
   public static final String[] THEMES = {
      "Sunflower Field", "Error", "Cyber", "Blueprint", "Candy", "Frost", "Ink Sketch", "Retro Terminal", "Golden", "Modern",
      "Firestorm", "Rainstorm"
   };
   static final int SUNFLOWER = 0, ERROR = 1, CYBER = 2, BLUEPRINT = 3, CANDY = 4, FROST = 5, INK = 6, TERMINAL = 7, GOLDEN = 8, MODERN = 9,
      FIRESTORM = 10, RAINSTORM = 11;

   static final Opt WC_THEME = Opt.pick(WORLD_CHANGE, "wc.theme", "Theme", THEMES, 0);
   static final Opt WC_STRENGTH = Opt.num(WORLD_CHANGE, "wc.strength", "Strength", 10, 100, 100).fmt(v -> v + "%")
      .desc("How far the blocks move from their normal look toward the theme");
   static final Opt WC_LOOK = Opt.section(WORLD_CHANGE, "Look");
   static final Opt WC_BLOCKS = Opt.bool(WORLD_CHANGE, "wc.blocks", "Repaint blocks", true);
   static final Opt WC_SUNFLOWERS = Opt.bool(WORLD_CHANGE, "wc.sunflowers", "Grass becomes sunflowers", true).when(() -> WC_THEME.i() == SUNFLOWER);
   static final Opt WC_GLOW = Opt.bool(WORLD_CHANGE, "wc.glow", "Glowing blocks", true).when(() -> th() == CYBER || th() == FIRESTORM)
      .desc("Blocks light themselves, so the glowing lines and lava stay bright at night and in caves");
   static final Opt WC_GROUND = Opt.bool(WORLD_CHANGE, "wc.ground", "Ground effects", true)
      .when(() -> th() == CYBER || th() == FIRESTORM || th() == RAINSTORM)
      .desc("Flowing lava, a glowing circuit board or rain puddles drawn smoothly over the ground around you");
   static final Opt WC_SKY = Opt.bool(WORLD_CHANGE, "wc.sky", "Themed sky", true);
   static final Opt WC_NIGHT = Opt.bool(WORLD_CHANGE, "wc.night", "Darker at night", true).when(WC_SKY::b);
   static final Opt WC_FOG = Opt.bool(WORLD_CHANGE, "wc.fog", "Themed fog", true);
   static final Opt WC_OVERLAY = Opt.bool(WORLD_CHANGE, "wc.overlay", "Screen effect", true);
   static final Opt WC_OVERLAY_AMT = Opt.num(WORLD_CHANGE, "wc.overlayAmt", "Screen effect amount", 0, 100, 60).fmt(v -> v + "%").when(WC_OVERLAY::b);
   static final Opt WC_DECOR = Opt.bool(WORLD_CHANGE, "wc.decor", "Floating decor", true)
      .desc("Petals, snowflakes, sparkles and the like drifting around you");
   static final Opt WC_DECOR_AMT = Opt.num(WORLD_CHANGE, "wc.decorAmt", "Decor amount", 10, 200, 100).fmt(v -> v + "%").when(WC_DECOR::b);

   /** Read by the tint mixins: grass, leaves and water carry their color in the repainted texture, so no biome tint. */
   public static volatile boolean neutralTint;
   /** Read by the model mixin: small plants show as sunflowers. */
   public static volatile boolean sunflowerGrass;
   /** Read by the lightmap mixin: the glowing themes light every block fully. */
   public static volatile boolean glowLit;

   /** Read by the cloud mixin: the space, fire and storm skies have their own clouds (or none). */
   public static boolean hidesClouds() {
      if (!on[WORLD_CHANGE] || !WC_SKY.b()) return false;
      int t = th();
      return t == CYBER || t == FIRESTORM || t == RAINSTORM;
   }

   private static int th() {
      return Math.max(0, Math.min(THEMES.length - 1, WC_THEME.i()));
   }

   static void init() {
      try {
         HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, Identifier.of("voidcyan", "world_change_overlay"),
            (context, tickCounter) -> renderOverlay(context));
      } catch (Throwable t) {
         System.err.println("[voidcyan] World Change screen effect unavailable: " + t);
      }
   }

   static void tick(MinecraftClient mc) {
      int theme = th();
      glowLit = on[WORLD_CHANGE] && (theme == CYBER || theme == FIRESTORM) && WC_GLOW.b();
      try {
         tickAtlas(mc);
      } catch (Throwable t) {
         atlasFailed(mc, "repaint", t);
      }
   }

   static void renderWorld(WorldRenderContext ctx, MinecraftClient mc) {
      if (!on[WORLD_CHANGE] || mc.world == null) {
         bits.clear();
         freeSky();
         WorldChangeFx.clear();
         WorldChangeGround.clear();
         return;
      }
      if (WC_GROUND.b()) WorldChangeGround.render(ctx, mc, th(), dimming(mc));
      else WorldChangeGround.clear();
      if (!skyBroken) {
         try {
            renderSky(ctx, mc);
         } catch (Throwable t) {
            skyBroken = true;
            System.err.println("[voidcyan] World Change sky stopped: " + t);
         }
      }
      if (!decorBroken) {
         try {
            renderDecor(ctx, mc);
         } catch (Throwable t) {
            decorBroken = true;
            System.err.println("[voidcyan] World Change decor stopped: " + t);
         }
      }
   }

   /** For the screenshot test. */
   public static String debug() {
      Snap s = snap;
      return "applied=" + applied + " want=" + lastWant + " tint=" + neutralTint + " sunflowers=" + sunflowerGrass
         + (s == null ? " no snapshot" : " sprites=" + s.sprites.size() + " frames=" + s.frames.size() + " atlas=" + s.mw[0] + "x" + s.mh[0] + " mips=" + s.levels)
         + (atlasBroken ? " BROKEN" : "");
   }

   // ================================================================ which blocks lose their biome tint

   private static volatile Set<Block> baked;

   public static boolean bakedBlock(Block b) {
      Set<Block> s = baked;
      if (s == null) {
         s = Collections.newSetFromMap(new IdentityHashMap<>());
         Collections.addAll(s, Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.POTTED_FERN,
            Blocks.BUSH, Blocks.SUGAR_CANE, Blocks.OAK_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES,
            Blocks.BIRCH_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.MANGROVE_LEAVES, Blocks.VINE, Blocks.LILY_PAD, Blocks.WATER_CAULDRON);
         baked = s;
      }
      return s.contains(b);
   }

   /** The color the game would tint a grayscale texture with on a plain day, painted in before theming. */
   private static int bakedTint(String path) {
      return switch (path) {
         case "grass_block_top", "grass_block_side_overlay", "short_grass", "tall_grass_top", "tall_grass_bottom", "fern", "large_fern_top",
            "large_fern_bottom", "sugar_cane", "bush" -> 0x91BD59;
         case "oak_leaves", "jungle_leaves", "acacia_leaves", "dark_oak_leaves", "vine" -> FoliageColors.DEFAULT & 0xFFFFFF;
         case "birch_leaves" -> FoliageColors.BIRCH & 0xFFFFFF;
         case "spruce_leaves" -> FoliageColors.SPRUCE & 0xFFFFFF;
         case "mangrove_leaves" -> FoliageColors.MANGROVE & 0xFFFFFF;
         case "lily_pad" -> 0x208030;
         case "water_still", "water_flow", "water_overlay" -> 0x3F76E4;
         default -> 0;
      };
   }

   // ================================================================ texture categories

   static final int WATER = 0, LAVA = 1, LIGHT = 2, ORE = 3, GLASS = 4, FOLIAGE = 5, FLOWER = 6, GRASS = 7, WOOD = 8, METAL = 9, DIRT = 10,
      STONE = 11, OTHER = 12;

   private static boolean has(String p, String... keys) {
      for (String k : keys) {
         if (p.contains(k)) return true;
      }
      return false;
   }

   static int category(String p) {
      if (p.contains("water")) return WATER;
      if (has(p, "lava", "magma", "soul_fire", "campfire_fire") || p.startsWith("fire_")) return LAVA;
      if (has(p, "flower", "dandelion", "poppy", "orchid", "allium", "bluet", "tulip", "daisy", "lily_of_the_valley", "wither_rose", "lilac",
         "rose_bush", "peony", "pitcher", "petals", "blossom")) return FLOWER;
      if (has(p, "glowstone", "sea_lantern", "lantern", "torch", "shroomlight", "froglight", "end_rod", "beacon", "_lit", "lit_") || p.endsWith("_on")) return LIGHT;
      if (p.contains("_ore") || p.startsWith("ancient_debris")) return ORE;
      if (has(p, "glass", "ice")) return GLASS;
      if (has(p, "leaves", "vine", "lichen")) return FOLIAGE;
      if (has(p, "grass", "fern", "bush", "cane", "lily_pad", "moss_block", "moss_carpet", "kelp", "sapling", "wheat", "carrots", "potatoes",
         "beetroots", "dripleaf", "sprouts", "roots")) return GRASS;
      if (has(p, "iron", "gold", "copper", "netherite", "anvil", "chain", "rail", "hopper", "cauldron", "lightning_rod")) return METAL;
      if (has(p, "log", "planks", "wood", "stem", "hyphae", "door", "crafting_table", "bookshelf", "barrel", "bamboo", "composter", "lectern",
         "loom", "ladder", "scaffolding", "note_block", "jukebox")) return WOOD;
      if (has(p, "stone", "cobble", "deepslate", "brick", "andesite", "diorite", "granite", "tuff", "basalt", "netherrack", "obsidian", "bedrock",
         "calcite", "prismarine", "purpur", "quartz", "terracotta", "concrete", "furnace", "smoker")) return STONE;
      if (has(p, "dirt", "sand", "gravel", "mud", "clay", "farmland", "podzol", "mycelium", "soul_soil", "snow", "path", "nylium")) return DIRT;
      return OTHER;
   }

   // ================================================================ atlas snapshot / repaint / upload

   private static final int OFF = -1;

   private static final class Spr {
      String path;
      int x, y, w, h, pad, cat, seed, tint;
      int[][] sheet;
      int[] sw, sh;
   }

   private static final class Frame {
      Spr spr;
      GpuTexture tex;
      int fx, fy;
   }

   private static final class Snap {
      GpuTexture tex;
      int levels;
      int[] mw, mh;
      final List<Spr> sprites = new ArrayList<>();
      final List<Frame> frames = new ArrayList<>();
      final Map<String, Spr> byPath = new HashMap<>();
   }

   private static final class Result {
      int[][] atlas;
      int[][][] frames;
   }

   private static Snap snap;
   private static GpuTexture appliedTex;
   private static Map<Identifier, Sprite> appliedMap;
   private static int applied = OFF, lastWant = OFF, jobKey = OFF;
   private static long wantSince;
   private static CompletableFuture<Result> job;
   private static Snap jobSnap;
   private static boolean atlasBroken, skyBroken, decorBroken, overlayBroken, previewBroken;
   private static final List<NativeImage> toClose = new ArrayList<>();
   private static int closeIn;

   private static void atlasFailed(MinecraftClient mc, String where, Throwable t) {
      if (!atlasBroken) {
         System.err.println("[voidcyan] World Change block " + where + " stopped: " + t);
         t.printStackTrace();
      }
      atlasBroken = true;
      job = null;
      snap = null;
      if (neutralTint) {
         neutralTint = false;
         if (mc.world != null && mc.worldRenderer != null) mc.worldRenderer.reload();
      }
   }

   private static void tickAtlas(MinecraftClient mc) {
      if (closeIn > 0 && --closeIn == 0) {
         for (NativeImage img : toClose) img.close();
         toClose.clear();
      }
      boolean sun = on[WORLD_CHANGE] && th() == SUNFLOWER && WC_SUNFLOWERS.b();
      if (atlasBroken || mc.getOverlay() != null) {
         setFlags(mc, neutralTint && !atlasBroken, sun);
         return;
      }
      if (!(mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE) instanceof SpriteAtlasTexture atlas)) return;
      GpuTexture tex = atlas.getGlTexture();
      if (tex == null || tex.isClosed()) return;
      Map<Identifier, Sprite> map = ((SpriteAtlasAccessor) atlas).voidcyan$sprites();
      if (map == null || map.isEmpty()) return;
      if (tex != appliedTex || map != appliedMap) {
         // A resource reload built a fresh atlas with the normal look
         appliedTex = tex;
         appliedMap = map;
         applied = OFF;
         snap = null;
         job = null;
      }
      int want = on[WORLD_CHANGE] && WC_BLOCKS.b() ? th() * 1000 + WC_STRENGTH.i() : OFF;
      long t = now();
      if (want != lastWant) {
         lastWant = want;
         wantSince = t;
      }
      if (want == applied && job == null) {
         if (want == OFF) snap = null;
      } else if (want != applied && (job == null || jobKey != want) && (want == OFF || applied == OFF || t - wantSince >= 300L)) {
         if (snap == null) snap = snapshot(atlas, tex, map);
         Snap s = snap;
         int k = want;
         job = CompletableFuture.supplyAsync(() -> compute(s, k));
         jobKey = k;
         jobSnap = s;
      }
      if (job != null && job.isDone()) {
         CompletableFuture<Result> j = job;
         job = null;
         Result r = j.join();
         if (jobSnap == snap && snap != null && snap.tex == tex && !tex.isClosed()) {
            upload(snap, r);
            applied = jobKey;
         }
      }
      setFlags(mc, applied != OFF, sun);
   }

   private static void setFlags(MinecraftClient mc, boolean tint, boolean sun) {
      if (tint == neutralTint && sun == sunflowerGrass) return;
      neutralTint = tint;
      sunflowerGrass = sun;
      if (mc.world != null && mc.worldRenderer != null) mc.worldRenderer.reload();
   }

   private static Field fAnim, fViews, fContents;
   private static boolean reflectTried;

   /** Animated textures keep each frame in its own small texture; finds those through the animator's fields (by type). */
   private static boolean reflect() {
      if (!reflectTried) {
         reflectTried = true;
         try {
            for (Field f : SpriteContents.Animator.class.getDeclaredFields()) {
               Class<?> type = f.getType();
               if (type.getEnclosingClass() == SpriteContents.class && type != SpriteContents.Animator.class) {
                  f.setAccessible(true);
                  fAnim = f;
               } else if (Int2ObjectMap.class.isAssignableFrom(type)) {
                  f.setAccessible(true);
                  fViews = f;
               }
            }
            if (fAnim != null) {
               for (Field f : fAnim.getType().getDeclaredFields()) {
                  if (f.getType() == SpriteContents.class) {
                     f.setAccessible(true);
                     fContents = f;
                  }
               }
            }
         } catch (Throwable t) {
            System.err.println("[voidcyan] World Change: animated textures will not be repainted: " + t);
         }
      }
      return fAnim != null && fViews != null && fContents != null;
   }

   private static Snap snapshot(SpriteAtlasTexture atlas, GpuTexture tex, Map<Identifier, Sprite> map) {
      Snap s = new Snap();
      s.tex = tex;
      s.levels = Math.max(1, tex.getMipLevels());
      s.mw = new int[s.levels];
      s.mh = new int[s.levels];
      for (int m = 0; m < s.levels; m++) {
         s.mw[m] = tex.getWidth(m);
         s.mh[m] = tex.getHeight(m);
      }
      if ((long)s.mw[0] * s.mh[0] > 4096L * 4096L) throw new IllegalStateException("block atlas too large to repaint: " + s.mw[0] + "x" + s.mh[0]);
      Map<SpriteContents, Spr> byContents = new IdentityHashMap<>();
      for (Sprite sp : map.values()) {
         SpriteContents c = sp.getContents();
         NativeImage[] im = ((SpriteContentsMipAccessor)c).voidcyan$mips();
         if (im == null || im.length == 0 || im[0] == null) throw new IllegalStateException("no pixels for " + c.getId());
         Spr r = new Spr();
         String path = c.getId().getPath();
         r.path = path.startsWith("block/") ? path.substring(6) : path;
         r.x = sp.getX();
         r.y = sp.getY();
         r.w = Math.max(1, c.getWidth());
         r.h = Math.max(1, c.getHeight());
         r.pad = ((SpritePaddingAccessor)sp).voidcyan$padding();
         int lv = 0;
         while (lv < Math.min(im.length, s.levels) && im[lv] != null) lv++;
         r.sheet = new int[lv][];
         r.sw = new int[lv];
         r.sh = new int[lv];
         for (int m = 0; m < lv; m++) {
            r.sheet[m] = im[m].copyPixelsArgb();
            r.sw[m] = im[m].getWidth();
            r.sh[m] = im[m].getHeight();
         }
         r.cat = category(r.path);
         r.seed = r.path.hashCode();
         r.tint = bakedTint(r.path);
         s.sprites.add(r);
         byContents.put(c, r);
         s.byPath.putIfAbsent(r.path, r);
      }
      if (reflect()) {
         for (SpriteContents.Animator an : ((SpriteAtlasAccessor)atlas).voidcyan$animators()) {
            try {
               Object anim = fAnim.get(an);
               Spr r = anim == null ? null : byContents.get(fContents.get(anim));
               Object views = fViews.get(an);
               if (r == null || !(views instanceof Int2ObjectMap<?> vm)) continue;
               int cols = Math.max(1, r.sw[0] / r.w);
               for (Int2ObjectMap.Entry<?> e : vm.int2ObjectEntrySet()) {
                  if (!(e.getValue() instanceof GpuTextureView v)) continue;
                  Frame f = new Frame();
                  f.spr = r;
                  f.tex = v.texture();
                  f.fx = e.getIntKey() % cols;
                  f.fy = e.getIntKey() / cols;
                  s.frames.add(f);
               }
            } catch (ReflectiveOperationException ignored) {
            }
         }
      }
      return s;
   }

   /** Worker thread: the whole atlas (every mip level) and every animation frame for a theme key, or the originals for OFF. */
   private static Result compute(Snap s, int key) {
      int theme = key < 0 ? -1 : key / 1000;
      float str = key < 0 ? 0.0F : (key % 1000) / 100.0F;
      Result r = new Result();
      r.atlas = new int[s.levels][];
      for (int m = 0; m < s.levels; m++) r.atlas[m] = new int[s.mw[m] * s.mh[m]];
      for (Spr sp : s.sprites) {
         int[][] c = frameMips(sp, 0, 0, theme, str, s.levels);
         for (int m = 0; m < s.levels; m++) blit(r.atlas[m], s.mw[m], s.mh[m], sp, m, c[m]);
      }
      r.frames = new int[s.frames.size()][][];
      for (int i = 0; i < s.frames.size(); i++) {
         Frame f = s.frames.get(i);
         r.frames[i] = frameMips(f.spr, f.fx, f.fy, theme, str, s.levels);
      }
      return r;
   }

   /** One frame of a sprite at every mip level: the original, or themed at level 0 and averaged down from there. */
   private static int[][] frameMips(Spr sp, int fx, int fy, int theme, float str, int levels) {
      int[][] orig = new int[levels][];
      for (int m = 0; m < levels; m++) {
         int w = Math.max(1, sp.w >> m), h = Math.max(1, sp.h >> m);
         if (m < sp.sheet.length) orig[m] = crop(sp.sheet[m], sp.sw[m], sp.sh[m], (fx * sp.w) >> m, (fy * sp.h) >> m, w, h);
         else orig[m] = down(orig[m - 1], Math.max(1, sp.w >> m - 1), Math.max(1, sp.h >> m - 1), w, h, null);
      }
      if (theme < 0) return orig;
      int[] base = sp.tint != 0 ? tinted(orig[0], sp.tint) : orig[0];
      int[] painted = paint(theme, base, sp.w, sp.h, sp.path, sp.cat, sp.seed);
      int[][] out = new int[levels][];
      int[] o0 = new int[base.length];
      boolean alphaChanged = false;
      for (int i = 0; i < o0.length; i++) {
         int oa = orig[0][i] >>> 24, a = blendAlpha(oa, painted[i] >>> 24, str);
         if (a != oa) alphaChanged = true;
         o0[i] = a << 24 | lerp(base[i], painted[i], str);
      }
      out[0] = o0;
      // Cyber keeps its thin glowing lines solid and bright far away; other cut-out repaints keep their shape
      int mode = theme == CYBER ? (WorldChangeTextures.glowMips(sp.path, sp.cat) ? 2 : 1) : alphaChanged ? 1 : 0;
      for (int m = 1; m < levels; m++) {
         int pw = Math.max(1, sp.w >> m - 1), ph = Math.max(1, sp.h >> m - 1), w = Math.max(1, sp.w >> m), h = Math.max(1, sp.h >> m);
         out[m] = mode > 0 ? down(out[m - 1], pw, ph, w, h, null, mode) : down(out[m - 1], pw, ph, w, h, orig[m]);
      }
      return out;
   }

   private static int[] crop(int[] src, int sw, int sh, int ox, int oy, int w, int h) {
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         int sy = Math.min(sh - 1, Math.max(0, oy + y));
         for (int x = 0; x < w; x++) out[y * w + x] = src[sy * sw + Math.min(sw - 1, Math.max(0, ox + x))];
      }
      return out;
   }

   /** Half size: colors averaged by their alpha; the alpha comes from the original's own mip when there is one. */
   private static int blendAlpha(int oa, int pa, float str) {
      return pa == oa ? oa : Math.round(oa + (pa - oa) * str);
   }

   private static int[] down(int[] prev, int pw, int ph, int w, int h, int[] alphaFrom) {
      return down(prev, pw, ph, w, h, alphaFrom, 0);
   }

   /** mode 1: each pixel keeps the most solid of its four; mode 2 also leans toward the brightest (glowing lines stay lit). */
   private static int[] down(int[] prev, int pw, int ph, int w, int h, int[] alphaFrom, int mode) {
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            float r = 0, g = 0, b = 0, wa = 0, sa = 0, pr = 0, pg = 0, pb = 0, hl = -1;
            int ma = 0, hi = 0;
            for (int k = 0; k < 4; k++) {
               int c = prev[Math.min(ph - 1, y * 2 + (k >> 1)) * pw + Math.min(pw - 1, x * 2 + (k & 1))];
               ma = Math.max(ma, c >>> 24);
               if ((c >>> 24) > 0 && lum(c) > hl) {
                  hl = lum(c);
                  hi = c;
               }
               float a = (c >>> 24) / 255.0F;
               r += cr(c) * a;
               g += cg(c) * a;
               b += cb(c) * a;
               wa += a;
               sa += c >>> 24;
               pr += cr(c);
               pg += cg(c);
               pb += cb(c);
            }
            int rgb = wa > 0.001F ? rgb(r / wa, g / wa, b / wa) : rgb(pr / 4.0F, pg / 4.0F, pb / 4.0F);
            if (mode == 2 && hl >= 0) rgb = lerp(rgb, hi, 0.55F);
            int a = mode > 0 ? ma : alphaFrom != null && alphaFrom.length == out.length ? alphaFrom[y * w + x] >>> 24 : Math.round(sa / 4.0F);
            out[y * w + x] = a << 24 | rgb;
         }
      }
      return out;
   }

   /** Copies a sprite's mip into the atlas mip, with its border filled from the nearest edge pixel like the game does. */
   private static void blit(int[] dst, int dw, int dh, Spr sp, int m, int[] c) {
      int cw = Math.max(1, sp.w >> m), ch = Math.max(1, sp.h >> m), pm = sp.pad >> m;
      int rx = sp.x >> m, ry = sp.y >> m, rw = Math.max(1, (sp.w + 2 * sp.pad) >> m), rh = Math.max(1, (sp.h + 2 * sp.pad) >> m);
      for (int j = 0; j < rh; j++) {
         int ay = ry + j;
         if (ay < 0 || ay >= dh) continue;
         int sy = Math.min(ch - 1, Math.max(0, j - pm));
         for (int i = 0; i < rw; i++) {
            int ax = rx + i;
            if (ax < 0 || ax >= dw) continue;
            dst[ay * dw + ax] = c[sy * cw + Math.min(cw - 1, Math.max(0, i - pm))];
         }
      }
   }

   private static int[] tinted(int[] src, int tint) {
      int[] out = new int[src.length];
      float tr = cr(tint) / 255.0F, tg = cg(tint) / 255.0F, tb = cb(tint) / 255.0F;
      for (int i = 0; i < src.length; i++) {
         int c = src[i];
         out[i] = c & 0xFF000000 | rgb(cr(c) * tr, cg(c) * tg, cb(c) * tb);
      }
      return out;
   }

   private static NativeImage image(int[] px, int w, int h) {
      NativeImage img = new NativeImage(w, h, false);
      for (int y = 0; y < h; y++) {
         int row = y * w;
         for (int x = 0; x < w; x++) img.setColorArgb(x, y, px[row + x]);
      }
      return img;
   }

   private static void upload(Snap s, Result r) {
      CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
      int levels = Math.min(r.atlas.length, s.tex.getMipLevels());
      for (int m = 0; m < levels; m++) {
         NativeImage img = image(r.atlas[m], s.mw[m], s.mh[m]);
         enc.writeToTexture(s.tex, img, m, 0, 0, 0, s.mw[m], s.mh[m], 0, 0);
         toClose.add(img);
      }
      for (int i = 0; i < s.frames.size(); i++) {
         Frame f = s.frames.get(i);
         int[][] px = r.frames[i];
         if (px == null || f.tex == null || f.tex.isClosed()) continue;
         int lv = Math.min(px.length, f.tex.getMipLevels());
         for (int m = 0; m < lv; m++) {
            int w = Math.min(f.tex.getWidth(m), Math.max(1, f.spr.w >> m)), h = Math.min(f.tex.getHeight(m), Math.max(1, f.spr.h >> m));
            int fw = Math.max(1, f.spr.w >> m);
            NativeImage img = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) img.setColorArgb(x, y, px[m][y * fw + x]);
            }
            enc.writeToTexture(f.tex, img, m, 0, 0, 0, w, h, 0, 0);
            toClose.add(img);
         }
      }
      // Freed a few ticks later, once the copies are surely done
      closeIn = 3;
   }

   // ================================================================ color helpers

   private static int cr(int c) {
      return c >> 16 & 0xFF;
   }

   private static int cg(int c) {
      return c >> 8 & 0xFF;
   }

   private static int cb(int c) {
      return c & 0xFF;
   }

   private static int c255(float v) {
      return v <= 0.0F ? 0 : v >= 255.0F ? 255 : (int)(v + 0.5F);
   }

   /** RGB only (no alpha). */
   private static int rgb(float r, float g, float b) {
      return c255(r) << 16 | c255(g) << 8 | c255(b);
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : v > 1.0F ? 1.0F : v;
   }

   /** RGB blend, no alpha in the result. */
   private static int lerp(int a, int b, float t) {
      t = clamp01(t);
      return rgb(cr(a) + (cr(b) - cr(a)) * t, cg(a) + (cg(b) - cg(a)) * t, cb(a) + (cb(b) - cb(a)) * t);
   }

   private static int mul(int c, float f) {
      return rgb(cr(c) * f, cg(c) * f, cb(c) * f);
   }

   private static int ramp(float t, int... cs) {
      t = clamp01(t);
      float p = t * (cs.length - 1);
      int i = Math.min((int)p, cs.length - 2);
      return lerp(cs[i], cs[i + 1], p - i);
   }

   private static float lum(int c) {
      return (0.299F * cr(c) + 0.587F * cg(c) + 0.114F * cb(c)) / 255.0F;
   }

   private static float sat(int c) {
      int mx = Math.max(cr(c), Math.max(cg(c), cb(c))), mn = Math.min(cr(c), Math.min(cg(c), cb(c)));
      return mx == 0 ? 0.0F : (mx - mn) / (float)mx;
   }

   private static int dist(int a, int b) {
      return Math.abs(cr(a) - cr(b)) + Math.abs(cg(a) - cg(b)) + Math.abs(cb(a) - cb(b));
   }

   private static boolean greenish(int c) {
      return cg(c) > cr(c) + 6 && cg(c) > cb(c);
   }

   private static int gray(int c) {
      int l = c255(lum(c) * 255.0F);
      return l << 16 | l << 8 | l;
   }

   /** Bright and saturated: ore gems stay recognizable in every theme. */
   private static int vivid(int c) {
      float r = cr(c), g = cg(c), b = cb(c), mx = Math.max(r, Math.max(g, b));
      if (mx < 1.0F) return 0xFF3BF0;
      float k = 235.0F / mx;
      r *= k;
      g *= k;
      b *= k;
      float l = (r + g + b) / 3.0F;
      return rgb(l + (r - l) * 1.5F, l + (g - l) * 1.5F, l + (b - l) * 1.5F);
   }

   private static int hash(int x, int y, int s) {
      int h = x * 374761393 + y * 668265263 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      return h ^ h >>> 16;
   }

   private static float fract(float v) {
      return v - (float)Math.floor(v);
   }

   // ================================================================ the themes, per texture

   private static final int[] NEON = {
      0x00A8FF, 0xFF7A1A, 0xFFE65C, 0xFF3BF0, 0x7FE8FF, 0x00FFC6, 0xFF4FD8, 0x3CFF7A, 0xFF2BD6, 0xC0D0FF, 0x8A5CFF, 0x00E5FF, 0x00E5FF
   };
   private static final int[] CANDY_BASE = {
      0x9AD8FF, 0xFF9AB0, 0xFFF4A8, 0xF5B8D0, 0xDDF4FF, 0xFFB3DA, 0xFF8FC8, 0x9EE8B8, 0xE8B07A, 0xD8D8F8, 0xF0C8A0, 0xF5B8D0, -1
   };
   private static final int[] SPRINKLES = {0xFF5FA8, 0x5FD0FF, 0xFFE05F, 0x8FFF8F, 0xB98CFF};
   private static final int[] INK_WASH = {
      0x5A8FC0, 0xE0703A, 0xE8C050, 0, 0x9AC0D8, 0x5A9050, 0xD05A7A, 0x6FA05A, 0xA07850, 0x8090A0, 0x9A7A5A, 0, 0
   };

   /** What a texture looks like: brightness range, average color, whether it has see-through parts. */
   private static final class P {
      final int[] s;
      final int w, h, cat, seed, px;
      final String path;
      final float[] l;
      float minL = 1.0F, maxL = 0.0F, span;
      boolean full = true;
      int avg = 0x808080, avgA = -1, avgB = -1;

      P(int[] s, int w, int h, String path, int cat, int seed) {
         this.s = s;
         this.w = w;
         this.h = h;
         this.path = path;
         this.cat = cat;
         this.seed = seed;
         this.px = Math.max(1, w / 16);
         this.l = new float[w * h];
         float r = 0, g = 0, b = 0;
         int n = 0;
         for (int i = 0; i < s.length; i++) {
            int c = s[i];
            if ((c >>> 24) < 8) {
               full = false;
               continue;
            }
            float v = lum(c);
            l[i] = v;
            minL = Math.min(minL, v);
            maxL = Math.max(maxL, v);
            r += cr(c);
            g += cg(c);
            b += cb(c);
            n++;
         }
         if (n > 0) avg = rgb(r / n, g / n, b / n);
         else {
            minL = 0.0F;
            maxL = 1.0F;
         }
         span = Math.max(0.08F, maxL - minL);
         // Two-tone textures (a grass fringe over dirt): averages of the top quarter and of the rest
         if (full && h >= 4) {
            int a = average(0, h / 4), z = average(h / 4, h);
            if (dist(a, z) > 60) {
               avgA = a;
               avgB = z;
            }
         }
      }

      private int average(int y0, int y1) {
         float r = 0, g = 0, b = 0;
         int n = 0;
         for (int i = y0 * w; i < y1 * w; i++) {
            r += cr(s[i]);
            g += cg(s[i]);
            b += cb(s[i]);
            n++;
         }
         return n == 0 ? avg : rgb(r / n, g / n, b / n);
      }

      float nl(int i) {
         return clamp01((l[i] - minL) / span);
      }

      boolean hole(int x, int y) {
         return x >= 0 && y >= 0 && x < w && y < h && (s[y * w + x] >>> 24) < 8;
      }

      boolean solid(int x, int y) {
         return x >= 0 && y >= 0 && x < w && y < h && (s[y * w + x] >>> 24) >= 8;
      }

      /** The frame of a full block face. */
      boolean border(int x, int y) {
         return full && (x < px || y < px || x >= w - px || y >= h - px);
      }

      /** The outline of a cut-out shape (plants, torches, rails). */
      boolean aEdge(int x, int y) {
         return !full && (hole(x - 1, y) || hole(x + 1, y) || hole(x, y - 1) || hole(x, y + 1));
      }

      /** Where the brightness jumps: the lines that make a texture readable. */
      boolean gEdge(int x, int y, float t) {
         int i = y * w + x;
         return solid(x + 1, y) && Math.abs(l[i + 1] - l[i]) > t || solid(x, y + 1) && Math.abs(l[i + w] - l[i]) > t;
      }

      /** Ore gems and other spots far from the texture's average color. */
      boolean speck(int c) {
         return dist(c, avg) > 90;
      }

      /** Grass block sides are dirt below the fringe. */
      int pixelCat(int c) {
         return cat == GRASS && full && !greenish(c) ? DIRT : cat;
      }
   }

   private static int[] paint(int theme, int[] src, int w, int h, String path, int cat, int seed) {
      if (path.startsWith("destroy_stage")) return src.clone();
      int[] custom = WorldChangeTextures.make(theme, src, w, h, path, cat, seed);
      if (custom != null) return custom;
      P p = new P(src, w, h, path, cat, seed);
      int[] out = new int[w * h];
      boolean checker = theme == ERROR && Math.floorMod(hash(seed, 7, 99), 100) < 55;
      boolean swap = theme == ERROR && Math.floorMod(hash(seed, 8, 99), 2) == 0;
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int i = y * w + x, c = src[i];
            if ((c >>> 24) < 8) {
               out[i] = c;
               continue;
            }
            int o = switch (theme) {
               case SUNFLOWER -> sunflower(p, x, y, i, c);
               case ERROR -> checker ? errorChecker(p, x, y) : errorGlitch(p, x, y, i, swap);
               case CYBER -> cyber(p, x, y, i, c);
               case BLUEPRINT -> blueprint(p, x, y, i);
               case CANDY -> candy(p, x, y, i, c);
               case FROST -> frost(p, x, y, i, c);
               case INK -> ink(p, x, y, i, c);
               case TERMINAL -> terminal(p, x, y, i, c);
               case GOLDEN -> golden(p, x, y, i, c);
               case MODERN -> modern(p, x, y, c);
               default -> c;
            };
            out[i] = c & 0xFF000000 | o & 0xFFFFFF;
         }
      }
      return out;
   }

   private static int sunflower(P p, int x, int y, int i, int c) {
      int o = rgb(cr(c) * 1.08F + 6.0F, cg(c) * 1.02F + 2.0F, cb(c) * 0.82F);
      switch (p.pixelCat(c)) {
         case GRASS -> {
            if (greenish(c) || !p.full) o = lerp(o, mul(0xC9D24A, 0.45F + 0.8F * p.l[i]), 0.4F);
         }
         case FOLIAGE -> o = lerp(o, mul(0xD8B23A, 0.45F + 0.8F * p.nl(i)), 0.45F);
         case FLOWER -> {
            if (sat(c) > 0.25F) o = lerp(o, mul(0xFFC818, 0.55F + 0.6F * p.nl(i)), 0.55F);
         }
         case WATER -> o = lerp(o, mul(0x58B8D0, 0.6F + 0.6F * p.nl(i)), 0.3F);
         default -> {
         }
      }
      if (p.path.equals("grass_block_top")) {
         // Tiny sunflowers dotted over the grass
         int u = x / p.px, v = y / p.px;
         for (int k = 0; k < 2; k++) {
            int cx = 3 + Math.floorMod(hash(k, 1, p.seed), 10), cy = 3 + Math.floorMod(hash(k, 2, p.seed), 10);
            int dx = Math.abs(u - cx), dy = Math.abs(v - cy);
            if (dx == 0 && dy == 0) return 0x6B3A12;
            if (dx + dy == 1) return 0xFFC818;
         }
      }
      return o;
   }

   private static int errorChecker(P p, int x, int y) {
      int cell = Math.max(1, p.w / 8);
      return (x / cell + y / cell & 1) == 0 ? 0xF800F8 : 0x000000;
   }

   private static int errorGlitch(P p, int x, int y, int i, boolean swap) {
      int band = y / Math.max(1, p.h / 8);
      int shift = Math.floorMod(hash(band, 3, p.seed), 3) == 0 ? (Math.floorMod(hash(band, 4, p.seed), 5) - 2) * p.px : 0;
      int j = y * p.w + Math.floorMod(x + shift, p.w);
      int c = (p.s[j] >>> 24) >= 8 ? p.s[j] : p.s[i];
      if (swap) c = cb(c) << 16 | cr(c) << 8 | cg(c);
      if (Math.floorMod(hash(band, 5, p.seed), 4) == 0) c = ~c & 0xFFFFFF;
      int n = Math.floorMod(hash(x / p.px, y / p.px, p.seed + 13), 100);
      if (n < 4) c = 0xF800F8;
      else if (n < 6) c = 0x00F8F8;
      return c;
   }

   private static int cyber(P p, int x, int y, int i, int c) {
      int pc = p.pixelCat(c);
      float nl = p.nl(i);
      int neon = NEON[pc];
      int o = ramp(nl, 0x0A0F24, 0x1C2850);
      switch (pc) {
         case WATER -> {
            o = mul(0x081A3A, 0.8F + 0.5F * nl);
            int g = Math.max(2, p.w / 4);
            return x % g == 0 || y % g == 0 ? lerp(o, 0x00E5FF, 0.55F) : o;
         }
         case LAVA -> o = ramp(nl, 0x1A0610, 0xFF3A6A, 0xFF9A3A);
         case LIGHT -> o = lerp(o, 0xFFE65C, 0.3F + 0.7F * nl);
         case ORE -> {
            if (p.speck(c)) return sat(c) > 0.25F ? vivid(c) : 0xFF3BF0;
         }
         default -> {
         }
      }
      if (nl > 0.85F && pc != LAVA && pc != LIGHT) o = lerp(o, neon, 0.6F);
      if (p.border(x, y) || p.aEdge(x, y)) o = neon;
      return o;
   }

   private static int blueprint(P p, int x, int y, int i) {
      int o = ramp(p.nl(i), 0x1A4688, 0x2A62B0);
      int g = Math.max(2, p.w / 4);
      if (p.full && (x % g == 0 || y % g == 0)) o = 0x3A6FB8;
      if (p.gEdge(x, y, 0.12F)) o = 0x9CC4F0;
      if (p.cat != WATER && (p.border(x, y) || p.aEdge(x, y))) o = 0xE8F2FF;
      return o;
   }

   private static int candy(P p, int x, int y, int i, int c) {
      int pc = p.pixelCat(c);
      int base = CANDY_BASE[pc] < 0 ? lerp(p.avg, 0xFFFFFF, 0.45F) : CANDY_BASE[pc];
      int o = mul(base, 0.72F + 0.45F * p.nl(i));
      if (pc == ORE && p.speck(c)) return SPRINKLES[Math.floorMod(hash(x / p.px, y / p.px, p.seed), SPRINKLES.length)];
      if (p.full && (pc == GRASS || pc == DIRT || pc == STONE)) {
         int hh = hash(x / p.px, y / p.px, p.seed + 5);
         if ((hh & 0xFF) < 9) o = SPRINKLES[Math.floorMod(hh >>> 8, SPRINKLES.length)];
      }
      return o;
   }

   private static int frost(P p, int x, int y, int i, int c) {
      int pc = p.pixelCat(c);
      float nl = p.nl(i);
      int o = lerp(ramp(0.15F + 0.85F * nl, 0x3A5F86, 0x9CCDEB, 0xF2FAFF), c, 0.12F);
      switch (pc) {
         case WATER -> o = mul(0xBFE7F7, 0.85F + 0.15F * nl);
         case LAVA -> o = ramp(nl, 0x1E6FA8, 0x7FD8FF, 0xE8FBFF);
         case FOLIAGE, GRASS -> o = lerp(o, ramp(nl, 0x2F6A6A, 0x9FE0D8), 0.35F);
         default -> {
         }
      }
      if (p.full && p.path.endsWith("_side")) {
         // Snow settled along the top of block sides
         int cap = p.h * (2 + (hash(x / p.px, 1, p.seed) & 1)) / 16;
         if (y < cap) o = lerp(0xF4FAFF, 0xDCEAF6, (hash(x, y, p.seed) & 0xFF) / 512.0F);
      }
      if ((hash(x, y, p.seed + 77) & 1023) < 18) o = 0xFFFFFF;
      return o;
   }

   private static int ink(P p, int x, int y, int i, int c) {
      int pc = p.pixelCat(c);
      float nl = p.nl(i);
      int o = lerp(0xF3EEE2, 0xD8D0C0, (1.0F - nl) * 0.35F);
      int wash = INK_WASH[pc];
      if (pc == WATER) o = lerp(o, wash, 0.35F);
      else if (wash != 0) o = lerp(o, wash, 0.12F);
      if (pc == ORE && p.speck(c)) o = lerp(o, vivid(c), 0.45F);
      int u = x / p.px, v = y / p.px;
      if (nl < 0.3F && Math.floorMod(u + v, 3) == 0) o = 0x2A2622;
      else if (nl < 0.5F && Math.floorMod(u - v, 4) == 0) o = 0x6A645C;
      if (p.gEdge(x, y, 0.14F) || p.aEdge(x, y)) o = 0x2A2622;
      if (p.full && pc != WATER && (x < p.px || y < p.px)) o = lerp(o, 0x8A8478, 0.7F);
      return o;
   }

   private static int terminal(P p, int x, int y, int i, int c) {
      float v = p.nl(i) * 0.7F + p.l[i] * 0.3F;
      int o = v < 0.25F ? 0x041A08 : v < 0.5F ? 0x0E5A1E : v < 0.78F ? 0x2FB34A : 0x9CFF9C;
      if (p.cat == ORE && p.speck(c)) o = 0x9CFF9C;
      if (p.aEdge(x, y)) o = 0x2FB34A;
      if ((y / p.px & 1) == 1) o = mul(o, 0.7F);
      return o;
   }

   private static int golden(P p, int x, int y, int i, int c) {
      float nl = p.nl(i);
      int o = p.cat == WATER ? ramp(nl, 0x8A5A10, 0xE8B040, 0xFFE8A0) : ramp(nl, 0x5A3A08, 0xC8901E, 0xFFE27A, 0xFFFBE0);
      if (p.cat != WATER && p.border(x, y)) o = mul(o, 0.62F);
      if (p.cat == ORE && p.speck(c)) o = vivid(c);
      if ((hash(x, y, p.seed + 31) & 1023) < 14) o = 0xFFFFFF;
      return o;
   }

   private static int modern(P p, int x, int y, int c) {
      int flat = p.avgA >= 0 ? (dist(c, p.avgA) < dist(c, p.avgB) ? p.avgA : p.avgB) : p.avg;
      flat = lerp(lerp(flat, gray(flat), 0.3F), 0xFFFFFF, 0.15F);
      switch (p.cat) {
         case WATER -> flat = 0x4FA3E0;
         case LAVA -> flat = 0xFF6A1A;
         case GLASS -> flat = 0xDDEEFA;
         default -> {
         }
      }
      if (p.cat == ORE && p.speck(c)) flat = vivid(c);
      int o = lerp(flat, c, 0.12F);
      if (p.full && p.cat != WATER && p.cat != LAVA) {
         if (x < p.px || y < p.px) o = lerp(o, 0xFFFFFF, 0.18F);
         else if (x >= p.w - p.px || y >= p.h - p.px) o = lerp(o, 0x000000, 0.18F);
      }
      return o;
   }

   // ================================================================ sky

   private static final int FACE = 256;
   private static final int[] FOG = {0xF5D58A, 0x2A0030, 0x02060A, 0x24589E, 0xFFD6EC, 0xDCEBF5, 0xEEE8DA, 0x031205, 0xE8B860, 0xBCD3EA, 0xF0923A, 0x14363E};
   private static final float[] SUN_A = norm(0.55F, 0.35F, -0.75F), CYBER_SUN = norm(0.0F, 0.16F, -1.0F), GOLD_SUN = norm(-0.4F, 0.22F, -0.85F),
      INK_SUN = norm(0.3F, 0.3F, -0.9F);
   private static RenderPipeline skyPipeline;
   private static boolean skyLayerFailed;
   private static Identifier skyId;
   private static int skyTheme = -1, skyJobTheme = -1;
   private static RenderLayer skyLayer;
   private static CompletableFuture<NativeImage> skyJob;

   private static float[] norm(float x, float y, float z) {
      float l = (float)Math.sqrt(x * x + y * y + z * z);
      return new float[]{x / l, y / l, z / l};
   }

   private static float dot(float x, float y, float z, float[] d) {
      return x * d[0] + y * d[1] + z * d[2];
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(String name, NativeImage image) {
         super(() -> name, image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static RenderLayer skyLayer(Identifier tex) {
      if (skyLayerFailed) return null;
      try {
         if (skyPipeline == null) {
            skyPipeline = RenderPipeline.builder(RenderPipelinesAccessor.voidcyan$positionTexColorSnippet())
               .withLocation(Identifier.of("voidcyan", "pipeline/world_change_sky"))
               .withCull(false)
               .withDepthWrite(false)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .build();
         }
         return RenderLayerInvoker.voidcyan$of("voidcyan_world_change_sky", RenderSetup.builder(skyPipeline).texture("Sampler0", tex).build());
      } catch (Throwable t) {
         skyLayerFailed = true;
         System.err.println("[voidcyan] World Change sky layer unavailable: " + t);
         return null;
      }
   }

   private static void freeSky() {
      if (skyId != null) {
         MinecraftClient.getInstance().getTextureManager().destroyTexture(skyId);
         skyId = null;
         skyLayer = null;
         skyTheme = -1;
      }
   }

   private static void updateSky(int th) {
      if (skyTheme != th && (skyJob == null || skyJobTheme != th)) {
         if (skyJob != null) skyJob.thenAccept(NativeImage::close);
         skyJobTheme = th;
         skyJob = CompletableFuture.supplyAsync(() -> paintSky(th));
      }
      if (skyJob != null && skyJob.isDone()) {
         CompletableFuture<NativeImage> j = skyJob;
         skyJob = null;
         NativeImage img = j.join();
         var tm = MinecraftClient.getInstance().getTextureManager();
         Identifier id = Identifier.of("voidcyan", "world_change/sky_" + skyJobTheme + "_" + (System.nanoTime() & 0xFFFF));
         tm.registerTexture(id, new Smooth("voidcyan_world_change_sky", img));
         if (skyId != null) tm.destroyTexture(skyId);
         skyId = id;
         skyTheme = skyJobTheme;
         skyLayer = skyLayer(id);
      }
   }

   /** 0 by day, 1 at night, eased over sunset and sunrise. */
   private static float night(MinecraftClient mc) {
      if (mc.world == null) return 0.0F;
      float t = (float)Math.floorMod(mc.world.getTimeOfDay(), 24000L) + mc.getRenderTickCounter().getTickProgress(false);
      float n;
      if (t < 12000.0F) n = 0.0F;
      else if (t < 13800.0F) n = (t - 12000.0F) / 1800.0F;
      else if (t < 22200.0F) n = 1.0F;
      else n = 1.0F - (t - 22200.0F) / 1800.0F;
      n = clamp01(n);
      return n * n * (3.0F - 2.0F * n);
   }

   private static float dimming(MinecraftClient mc) {
      return WC_NIGHT.b() ? 1.0F - 0.78F * night(mc) : 1.0F;
   }

   private static void renderSky(WorldRenderContext ctx, MinecraftClient mc) {
      if (!WC_SKY.b() || !mc.world.getDimension().hasSkyLight()) return;
      updateSky(th());
      if (skyLayer == null || ctx.consumers() == null || ctx.matrices() == null) return;
      Camera camera = mc.gameRenderer.getCamera();
      if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
      float h = Math.min(mc.gameRenderer.getViewDistanceBlocks() * 2.0F, mc.gameRenderer.getFarPlaneDistance() * 0.55F);
      int g = c255(dimming(mc) * 255.0F);
      int argb = 0xFF000000 | g << 16 | g << 8 | g;
      MatrixStack.Entry e = ctx.matrices().peek();
      VertexConsumer vc = ctx.consumers().getBuffer(skyLayer);
      for (int f = 0; f < 6; f++) {
         float u0 = (f * FACE + 0.5F) / (FACE * 6.0F), u1 = ((f + 1) * FACE - 0.5F) / (FACE * 6.0F);
         float v0 = 0.5F / FACE, v1 = 1.0F - 0.5F / FACE;
         float[] a = dir(f, -1, -1), b = dir(f, 1, -1), c = dir(f, 1, 1), d = dir(f, -1, 1);
         vc.vertex(e, a[0] * h, a[1] * h, a[2] * h).texture(u0, v0).color(argb);
         vc.vertex(e, b[0] * h, b[1] * h, b[2] * h).texture(u1, v0).color(argb);
         vc.vertex(e, c[0] * h, c[1] * h, c[2] * h).texture(u1, v1).color(argb);
         vc.vertex(e, d[0] * h, d[1] * h, d[2] * h).texture(u0, v1).color(argb);
      }
      WorldChangeFx.dome(ctx, mc, th(), h, dimming(mc));
   }

   /** Cube face direction for face f at (a, b) in -1..1 (a across, b down). */
   private static float[] dir(int f, float a, float b) {
      return switch (f) {
         case 0 -> new float[]{1, -b, -a};
         case 1 -> new float[]{-1, -b, a};
         case 2 -> new float[]{a, 1, b};
         case 3 -> new float[]{a, -1, -b};
         case 4 -> new float[]{a, -b, 1};
         default -> new float[]{-a, -b, -1};
      };
   }

   private static NativeImage paintSky(int th) {
      NativeImage img = new NativeImage(FACE * 6, FACE, true);
      for (int f = 0; f < 6; f++) {
         for (int j = 0; j < FACE; j++) {
            for (int i = 0; i < FACE; i++) {
               float[] d = dir(f, (i + 0.5F) / FACE * 2.0F - 1.0F, (j + 0.5F) / FACE * 2.0F - 1.0F);
               float l = (float)Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
               img.setColorArgb(f * FACE + i, j, 0xFF000000 | skyColor(th, d[0] / l, d[1] / l, d[2] / l));
            }
         }
      }
      return img;
   }

   private static float h3(int x, int y, int z, int s) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177 + s * 1442695041;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / 16777215.0F;
   }

   /** Sparse round stars with a glow: one in a few cells of a grid over the sky, at a random spot in its cell. */
   private static float glowStar(float x, float y, float z, float cells, float density, int s) {
      float px = x * cells, py = y * cells, pz = z * cells, best = 0.0F;
      int ix = (int)Math.floor(px), iy = (int)Math.floor(py), iz = (int)Math.floor(pz);
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               int cx = ix + dx, cy = iy + dy, cz = iz + dz;
               if (h3(cx, cy, cz, s) > density) continue;
               // The star sits on the sky sphere right where its cell's random point points, so every one shows a full core
               float sx = cx + 0.2F + 0.6F * h3(cx, cy, cz, s + 1), sy = cy + 0.2F + 0.6F * h3(cx, cy, cz, s + 2), sz = cz + 0.2F + 0.6F * h3(cx, cy, cz, s + 3);
               float sl = (float)Math.sqrt(sx * sx + sy * sy + sz * sz) / cells;
               if (sl < 1.0E-4F) continue;
               float ex = px - sx / sl, ey = py - sy / sl, ez = pz - sz / sl;
               float d2 = ex * ex + ey * ey + ez * ez, b = 0.6F + 0.4F * h3(cx, cy, cz, s + 4);
               best = Math.max(best, b * ((float)Math.exp(-d2 * 90.0F) + 0.4F * (float)Math.exp(-d2 * 12.0F)));
            }
         }
      }
      return Math.min(1.0F, best);
   }

   private static float vnoise(float x, float y, float z, int s) {
      int xi = (int)Math.floor(x), yi = (int)Math.floor(y), zi = (int)Math.floor(z);
      float xf = x - xi, yf = y - yi, zf = z - zi;
      float u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf), w = zf * zf * (3 - 2 * zf);
      float a = h3(xi, yi, zi, s) + (h3(xi + 1, yi, zi, s) - h3(xi, yi, zi, s)) * u;
      float b = h3(xi, yi + 1, zi, s) + (h3(xi + 1, yi + 1, zi, s) - h3(xi, yi + 1, zi, s)) * u;
      float c = h3(xi, yi, zi + 1, s) + (h3(xi + 1, yi, zi + 1, s) - h3(xi, yi, zi + 1, s)) * u;
      float d = h3(xi, yi + 1, zi + 1, s) + (h3(xi + 1, yi + 1, zi + 1, s) - h3(xi, yi + 1, zi + 1, s)) * u;
      float ab = a + (b - a) * v, cd = c + (d - c) * v;
      return ab + (cd - ab) * w;
   }

   private static float sstep(float a, float b, float v) {
      float t = clamp01((v - a) / (b - a));
      return t * t * (3.0F - 2.0F * t);
   }

   private static float fbm(float x, float y, float z, int s) {
      return (vnoise(x, y, z, s) * 0.5F + vnoise(x * 2, y * 2, z * 2, s + 1) * 0.3F + vnoise(x * 4, y * 4, z * 4, s + 2) * 0.2F);
   }

   private static boolean star(float x, float y, float z, int density, int s) {
      return (hash((int)Math.floor(x * 160) * 31 + (int)Math.floor(z * 160), (int)Math.floor(y * 160), s) & 1023) < density;
   }

   private static float sin(float v) {
      return (float)Math.sin(v);
   }

   /** The theme's sky color in direction (x, y, z), y up. */
   static int skyColor(int th, float x, float y, float z) {
      switch (th) {
         case SUNFLOWER: {
            int c = y >= 0 ? ramp((float)Math.sqrt(y), 0xFBE3A6, 0xBFD9E8, 0x7FB2E0) : lerp(0xFBE3A6, 0xE0B868, -y * 4.0F);
            if (y > 0.02F) {
               float cl = clamp01((fbm(x * 3, y * 3, z * 3, 11) - 0.55F) * 4.0F) * clamp01(y * 6.0F) * (1.0F - clamp01((y - 0.7F) * 3.0F));
               c = lerp(c, 0xFFF6E0, cl * 0.8F);
            }
            float d = Math.max(0.0F, dot(x, y, z, SUN_A));
            c = lerp(c, 0xFFF0B0, (float)Math.pow(d, 8) * 0.35F + (float)Math.pow(d, 200) * 0.9F);
            return d > 0.9992F ? 0xFFFBE6 : c;
         }
         case ERROR: {
            float az = (float)Math.atan2(z, x), el = (float)Math.asin(Math.max(-1.0F, Math.min(1.0F, y)));
            int band = (int)Math.floor(el * 12.0F);
            float shift = Math.floorMod(hash(band, 3, 5), 4) == 0 ? (Math.floorMod(hash(band, 4, 5), 7) - 3) * 0.05F : 0.0F;
            int u = (int)Math.floor((az + shift) / (2.0F * (float)Math.PI) * 40.0F + 40.0F), v = (int)Math.floor(el / ((float)Math.PI / 2.0F) * 10.0F + 20.0F);
            int c = (u + v & 1) == 0 ? 0xA800A8 : 0x0A000C;
            if (Math.floorMod(hash((int)Math.floor(el * 300.0F), 9, 5), 29) == 0) c = 0x00C8C8;
            return y < -0.05F ? mul(c, 0.5F) : c;
         }
         case CYBER: {
            // Deep space: near black with stars, a faint nebula and a thin cyan glow on the horizon
            if (y >= 0) {
               int c = ramp((float)Math.sqrt(y), 0x06121A, 0x03080E, 0x010204);
               c = lerp(c, 0x2EF2FF, (float)Math.exp(-y * 22.0F) * 0.55F);
               float n = fbm(x * 2.0F + 5.0F, y * 2.0F, z * 2.0F, 31);
               c = lerp(c, n > 0.5F ? 0x123A52 : 0x1A0E2E, clamp01((Math.abs(n - 0.5F) - 0.08F) * 2.5F) * 0.35F * clamp01(y * 3.0F));
               // A few bright stars with a soft cyan halo, and a faint dust of tiny ones behind them
               float st = glowStar(x, y, z, 18.0F, 0.012F, 21) * clamp01(y * 8.0F);
               if (st > 0.004F) {
                  c = lerp(c, 0x6FF4FF, Math.min(1.0F, st * 1.5F) * 0.75F);
                  c = lerp(c, 0xFFFFFF, sstep(0.45F, 1.0F, st));
               }
               if (star(x, y, z, 1, 22)) c = lerp(c, 0x9FF8FF, 0.32F);
               return c;
            }
            float ny = -y;
            return lerp(lerp(0x03080C, 0x010203, ny * 3.0F), 0x2EF2FF, (float)Math.exp(-ny * 30.0F) * 0.4F);
         }
         case BLUEPRINT: {
            float el = (float)Math.toDegrees(Math.asin(Math.max(-1.0F, Math.min(1.0F, y)))), az = (float)Math.toDegrees(Math.atan2(z, x));
            float cos = (float)Math.cos(Math.toRadians(el));
            int c = ramp(Math.abs(y), 0x2A62B0, 0x1E4C92, 0x163E7A);
            float le = Math.abs(el - Math.round(el / 10.0F) * 10.0F), la = Math.abs(az - Math.round(az / 10.0F) * 10.0F) * cos;
            if (le < 0.3F || la < 0.3F && Math.abs(el) < 80.0F) c = lerp(c, 0x6A9AD8, 0.55F);
            float me = Math.abs(el - Math.round(el / 30.0F) * 30.0F), ma = Math.abs(az - Math.round(az / 30.0F) * 30.0F) * cos;
            if (me < 0.45F || ma < 0.45F && Math.abs(el) < 80.0F) c = lerp(c, 0xBCD8F4, 0.6F);
            return c;
         }
         case CANDY: {
            int c = y >= 0 ? ramp(y * 1.3F, 0xFFC4E1, 0xE4C8F4, 0xA8D8FF) : lerp(0xFFC4E1, 0xFFB0D4, -y * 4.0F);
            if (y > -0.02F) {
               float cl = clamp01((fbm(x * 2.5F, y * 4.0F, z * 2.5F, 7) - 0.52F) * 5.0F) * clamp01((y + 0.02F) * 8.0F) * (1.0F - clamp01((y - 0.55F) * 4.0F));
               c = lerp(c, 0xFFFFFF, cl * 0.9F);
            }
            return c;
         }
         case FROST: {
            if (y < 0) return lerp(0x2A4A7A, 0x1E3358, -y * 4.0F);
            int c = ramp((float)Math.pow(y, 0.7), 0x2A4A7A, 0x14244A, 0x070E24);
            if (star(x, y, z, 4, 33)) c = lerp(c, 0xFFFFFF, 0.8F);
            float az = (float)Math.atan2(z, x);
            float e0 = 0.38F + 0.1F * sin(az * 2.0F) + 0.04F * sin(az * 7.0F);
            float d = y - e0;
            float curtain = (float)Math.exp(-d * d * (d < 0 ? 160.0F : 40.0F));
            float rays = 0.65F + 0.35F * sin(az * 90.0F + sin(az * 13.0F) * 2.0F);
            float k = curtain * rays * (0.55F + 0.45F * sin(az + 1.0F));
            return lerp(c, lerp(0x5CFFB0, 0x6CD8FF, (sin(az * 2.0F) + 1.0F) / 2.0F), clamp01(k) * 0.85F);
         }
         case INK: {
            int c = y >= 0 ? lerp(0xE9E1CE, 0xF5F0E4, y * 1.5F) : lerp(0xE9E1CE, 0xDCD2BC, -y * 4.0F);
            if (Math.abs(y) < 0.003F) return 0x2A2622;
            if (Math.abs(dot(x, y, z, INK_SUN) - 0.9975F) < 0.0006F) return 0x2A2622;
            if (y > 0.04F) {
               float n = fbm(x * 2.2F, y * 3.5F, z * 2.2F, 5);
               if (Math.abs(n - 0.58F) < 0.006F) return 0x2A2622;
               if (n > 0.58F && fract((x + z) * 60.0F + y * 60.0F) < 0.18F) c = 0x8A8478;
            }
            return c;
         }
         case TERMINAL: {
            int c = y >= 0 ? lerp(0x03200A, 0x010A03, y * 1.5F) : 0x020C04;
            float el = (float)Math.asin(Math.max(-1.0F, Math.min(1.0F, y)));
            if (y > 0.05F) {
               float az = (float)Math.atan2(z, x);
               float gu = (az + (float)Math.PI) / (2.0F * (float)Math.PI) * 160.0F, gv = el * 40.0F;
               int hc = hash((int)Math.floor(gu), (int)Math.floor(gv), 17);
               if ((hc & 15) == 0) {
                  int gx = (int)(fract(gu) * 4.0F), gy = (int)(fract(gv) * 6.0F);
                  if (gx < 3 && gy < 5 && (hc >>> 4 + gy * 3 + gx & 1) == 1) c = lerp(c, 0x2FB34A, 0.5F + 0.5F * (hc >>> 24 & 1));
               }
            }
            if (Math.floorMod((int)Math.floor(Math.toDegrees(el) * 1.4F), 3) == 0) c = mul(c, 0.55F);
            return c;
         }
         case GOLDEN: {
            int c = y >= 0 ? ramp((float)Math.pow(y, 0.8), 0xFFE0A0, 0xF0B860, 0xC87A28) : lerp(0xFFD890, 0xC88A40, -y * 3.0F);
            float d = Math.max(0.0F, dot(x, y, z, GOLD_SUN));
            c = lerp(c, 0xFFF4C0, (float)Math.pow(d, 6) * 0.45F + (float)Math.pow(d, 120) * 0.8F);
            if (d > 0.9985F) return 0xFFFBE0;
            if (y > 0.08F && star(x, y, z, 3, 41)) c = lerp(c, 0xFFFBE0, 0.9F);
            if (y > 0) c = lerp(c, 0xFFD27A, clamp01((fbm(x * 1.5F, y * 8.0F, z * 1.5F, 9) - 0.55F) * 4.0F) * 0.5F * clamp01(1.0F - y * 1.5F));
            return c;
         }
         case FIRESTORM: {
            // A painted burning sky: domain-warped turbulence streaked sideways and swirling around the zenith
            if (y < -0.02F) return lerp(0xB84010, 0x5A1406, (-y - 0.02F) * 3.0F);
            float a = (1.0F - y) * 1.4F, cs = (float)Math.cos(a), sn = (float)Math.sin(a);
            float px = (x * cs - z * sn) * 1.6F, py = y * 2.4F, pz = (x * sn + z * cs) * 1.6F;
            float qx = fbm(px + 1.7F, py, pz, 71), qy = fbm(px, py + 5.2F, pz, 72), qz = fbm(px, py, pz + 9.1F, 73);
            float n = fbm(px * 1.4F + qx * 2.2F, py * 1.4F + qy * 2.2F, pz * 1.4F + qz * 2.2F, 74);
            float r = fbm(px * 3.0F + qx * 3.0F, py * 3.0F, pz * 3.0F + qz * 3.0F, 75);
            // Strong contrast: white-hot swirls next to deep crimson, with dark smoke ribbons winding through
            float heat = 0.5F + (n - 0.5F) * 2.7F + (r - 0.5F) * 0.55F + (1.0F - y) * 0.14F;
            int c = ramp(heat, 0x2A0604, 0x6A1006, 0xB0280A, 0xE8500E, 0xFF7E1A, 0xFFAA34, 0xFFD268, 0xFFF0B4);
            float m = fbm(px * 2.2F + qy * 2.0F, py * 2.2F, pz * 2.2F + qx * 2.0F, 76);
            float smoke = (float)Math.exp(-Math.abs(m - 0.5F) * 26.0F) * sstep(-0.02F, 0.1F, y);
            return lerp(c, 0x48080A, smoke * 0.55F);
         }
         case RAINSTORM: {
            // Dark teal storm clouds with thin glowing wisps winding through them
            if (y < -0.02F) return lerp(0x0E2A30, 0x061418, (-y - 0.02F) * 4.0F);
            int c = ramp((float)Math.sqrt(Math.max(0.0F, y)), 0x1E5A62, 0x12404A, 0x0A2A32);
            float a = (1.0F - y) * 1.6F, cs = (float)Math.cos(a), sn = (float)Math.sin(a);
            float px = (x * cs - z * sn) * 1.5F, py = y * 2.0F, pz = (x * sn + z * cs) * 1.5F;
            float qx = fbm(px + 1.7F, py, pz, 81), qz = fbm(px, py, pz + 9.1F, 83);
            float cl = fbm(px * 1.6F + qx, py * 1.6F, pz * 1.6F + qz, 84);
            c = lerp(c, cl > 0.5F ? 0x2C6E78 : 0x061C22, Math.min(1.0F, Math.abs(cl - 0.5F) * 2.6F) * 0.6F);
            float n = fbm(px * 1.2F + qx * 1.6F, py * 1.2F, pz * 1.2F + qz * 1.6F, 85);
            float rib = (float)Math.exp(-Math.abs(n - 0.5F) * 55.0F), glow = (float)Math.exp(-Math.abs(n - 0.5F) * 12.0F);
            float lit = sstep(0.5F, 0.68F, fbm(px * 0.8F + 4.0F, py * 0.8F, pz * 0.8F, 86)) * sstep(-0.02F, 0.12F, y);
            c = lerp(c, 0x58C8D8, glow * lit * 0.45F);
            return lerp(c, 0xE4FCFF, rib * lit * 0.9F);
         }
         default: {
            if (y < 0) return lerp(0xBCD3EA, 0xA9BDD2, -y * 4.0F);
            return ramp((float)Math.pow(y, 0.6), 0xBCD3EA, 0x8DB6E2, 0x5A93D2);
         }
      }
   }

   /** Fog and clear color while World Change is on, or null for the normal one. */
   public static Vector4f fogColor(Camera camera, Vector4f vanilla) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!on[WORLD_CHANGE] || !WC_FOG.b() || mc.world == null || camera.getSubmersionType() != CameraSubmersionType.NONE) return null;
      int c = FOG[th()];
      float d = mc.world.getDimension().hasSkyLight() ? dimming(mc) : 1.0F;
      return new Vector4f(cr(c) / 255.0F * d, cg(c) / 255.0F * d, cb(c) / 255.0F * d, vanilla.w);
   }

   // ================================================================ screen effect

   public static void renderOverlay(DrawContext ctx) {
      if (overlayBroken) return;
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (!on[WORLD_CHANGE] || !WC_OVERLAY.b() || mc.world == null) return;
         float a = WC_OVERLAY_AMT.i() / 100.0F;
         if (a <= 0.0F) return;
         drawOverlay(ctx, th(), ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), a);
      } catch (Throwable t) {
         overlayBroken = true;
         System.err.println("[voidcyan] World Change screen effect stopped: " + t);
      }
   }

   private static int ac(int rgb, float a) {
      return c255(a * 255.0F) << 24 | rgb & 0xFFFFFF;
   }

   /** Soft colored edges: bands at the top and bottom, stripes down the sides. */
   private static void vignette(DrawContext ctx, int w, int h, int rgb, float a) {
      int depth = Math.max(8, Math.min(w, h) / 5);
      ctx.fillGradient(0, 0, w, depth, ac(rgb, a), ac(rgb, 0.0F));
      ctx.fillGradient(0, h - depth, w, h, ac(rgb, 0.0F), ac(rgb, a));
      int steps = 12, sw = Math.max(1, depth / steps);
      for (int s = 0; s < steps; s++) {
         float k = 1.0F - s / (float)steps;
         int col = ac(rgb, a * k * k * 0.5F);
         ctx.fill(s * sw, 0, (s + 1) * sw, h, col);
         ctx.fill(w - (s + 1) * sw, 0, w - s * sw, h, col);
      }
   }

   private static void scanlines(DrawContext ctx, int w, int h, int every, float a) {
      int col = ac(0x000000, a);
      for (int y = 0; y < h; y += every) ctx.fill(0, y, w, y + 1, col);
   }

   private static void drawOverlay(DrawContext ctx, int th, int w, int h, float a) {
      switch (th) {
         case SUNFLOWER -> {
            ctx.fillGradient(0, 0, w, h / 2, ac(0xFFE08A, 0.22F * a), ac(0xFFE08A, 0.0F));
            vignette(ctx, w, h, 0xC88A2A, 0.35F * a);
         }
         case ERROR -> {
            long slot = now() / 90L;
            Random r = new Random(slot * 31L + 7L);
            int bars = r.nextInt(4);
            for (int k = 0; k < bars; k++) {
               int y = r.nextInt(Math.max(1, h)), bh = 1 + r.nextInt(6);
               ctx.fill(0, y, w, y + bh, ac(r.nextBoolean() ? 0xF800F8 : 0x00F8F8, 0.25F * a));
            }
            if (slot % 33L < 3L) {
               // A short screen tear every few seconds
               int y = r.nextInt(Math.max(1, h)), bh = 8 + r.nextInt(24);
               ctx.fill(0, y, w, y + bh, ac(0x000000, 0.35F * a));
               ctx.fill(0, y, w, y + 1, ac(0xF800F8, 0.6F * a));
               ctx.fill(0, y + bh - 1, w, y + bh, ac(0x00F8F8, 0.6F * a));
            }
            vignette(ctx, w, h, 0x400040, 0.3F * a);
         }
         case CYBER -> {
            scanlines(ctx, w, h, 3, 0.08F * a);
            vignette(ctx, w, h, 0x00131A, 0.5F * a);
         }
         case FIRESTORM -> {
            ctx.fillGradient(0, h / 2, w, h, ac(0xFF5A10, 0.0F), ac(0xFF5A10, 0.12F * a));
            vignette(ctx, w, h, 0x3A0800, 0.55F * a);
         }
         case RAINSTORM -> {
            vignette(ctx, w, h, 0x02080C, 0.6F * a);
            // Rain running past the lens
            long t = now();
            int col = ac(0xBFE0F0, 0.12F * a);
            for (int k = 0; k < 40; k++) {
               int len = 12 + Math.floorMod(hash(k, 2, 77), 18), speed = 500 + Math.floorMod(hash(k, 3, 77), 500);
               int sx = Math.floorMod(hash(k, 1, 77), Math.max(1, w));
               int sy = (int)Math.floorMod(t * speed / 1000L + Math.floorMod(hash(k, 4, 77), 1000), (long)(h + len)) - len;
               ctx.fill(sx, sy, sx + 1, sy + len, col);
            }
            float f = WorldChangeFx.flash();
            if (f > 0.01F) ctx.fill(0, 0, w, h, ac(0xDDF4FF, 0.35F * f * a));
         }
         case BLUEPRINT -> {
            int col = ac(0xFFFFFF, 0.06F * a);
            for (int x = 0; x < w; x += 32) ctx.fill(x, 0, x + 1, h, col);
            for (int y = 0; y < h; y += 32) ctx.fill(0, y, w, y + 1, col);
            vignette(ctx, w, h, 0x0A2A5A, 0.4F * a);
         }
         case CANDY -> vignette(ctx, w, h, 0xFF9AD0, 0.35F * a);
         case FROST -> vignette(ctx, w, h, 0xE8F6FF, 0.5F * a);
         case INK -> vignette(ctx, w, h, 0x6A5A40, 0.35F * a);
         case TERMINAL -> {
            ctx.fill(0, 0, w, h, ac(0x00FF40, 0.04F * a));
            scanlines(ctx, w, h, 2, 0.22F * a);
            vignette(ctx, w, h, 0x000000, 0.5F * a);
         }
         case GOLDEN -> {
            ctx.fillGradient(0, 0, w, h / 2, ac(0xFFD27A, 0.2F * a), ac(0xFFD27A, 0.0F));
            vignette(ctx, w, h, 0xB8761A, 0.35F * a);
         }
         default -> {
         }
      }
   }

   // ================================================================ floating decor

   private static final class Bit {
      double x, y, z;
      float vx, vy, vz, size, phase, spin;
      int color;
   }

   private static final List<Bit> bits = new ArrayList<>();
   private static final Random RNG = new Random();
   private static final int[] DECOR_BASE = {110, 60, 120, 60, 80, 160, 60, 120, 90, 50, 140, 0};
   private static final float RANGE = 22.0F;
   private static int bitsTheme = -1;
   private static long lastDecor;

   private static boolean falls(int th) {
      return th == SUNFLOWER || th == FROST || th == INK || th == TERMINAL;
   }

   private static boolean rises(int th) {
      return th == CYBER || th == CANDY;
   }

   private static Bit spawn(int th, Vec3d cam, boolean anywhere) {
      Bit b = new Bit();
      Random r = RNG;
      b.x = cam.x + (r.nextFloat() * 2.0F - 1.0F) * RANGE;
      b.z = cam.z + (r.nextFloat() * 2.0F - 1.0F) * RANGE;
      if (anywhere || !falls(th) && !rises(th)) b.y = cam.y - 8.0 + r.nextFloat() * 22.0F;
      else b.y = falls(th) ? cam.y + 14.0 : cam.y - 8.0;
      b.phase = r.nextFloat() * 6.2832F;
      b.spin = (r.nextFloat() * 2.0F - 1.0F) * 2.0F;
      switch (th) {
         case SUNFLOWER -> {
            b.size = 0.08F + r.nextFloat() * 0.06F;
            b.vy = -(0.6F + r.nextFloat() * 0.4F);
            b.vx = 0.3F;
            b.color = new int[]{0xFFC818, 0xFFD84A, 0xF0A818}[r.nextInt(3)];
         }
         case ERROR -> {
            b.size = 0.12F + r.nextFloat() * 0.13F;
            b.color = 0xF800F8;
         }
         case CYBER -> {
            b.size = 0.05F + r.nextFloat() * 0.05F;
            b.vy = 0.5F + r.nextFloat() * 0.9F;
            b.color = new int[]{0x2EF2FF, 0xBFFFFF, 0x34FFD2}[r.nextInt(3)];
         }
         case BLUEPRINT -> {
            b.size = 0.12F + r.nextFloat() * 0.08F;
            b.vx = (r.nextFloat() - 0.5F) * 0.3F;
            b.vz = (r.nextFloat() - 0.5F) * 0.3F;
            b.vy = (r.nextFloat() - 0.5F) * 0.1F;
            b.color = 0xE8F2FF;
         }
         case CANDY -> {
            b.size = 0.1F + r.nextFloat() * 0.15F;
            b.vy = 0.3F + r.nextFloat() * 0.3F;
            b.color = SPRINKLES[r.nextInt(SPRINKLES.length)];
         }
         case FROST -> {
            b.size = 0.06F + r.nextFloat() * 0.06F;
            b.vy = -(0.8F + r.nextFloat() * 0.6F);
            b.vx = 0.2F;
            b.color = 0xFFFFFF;
         }
         case INK -> {
            b.size = 0.04F + r.nextFloat() * 0.04F;
            b.vy = -(0.25F + r.nextFloat() * 0.15F);
            b.color = 0x2A2622;
         }
         case TERMINAL -> {
            b.size = 0.12F + r.nextFloat() * 0.06F;
            b.vy = -(3.0F + r.nextFloat() * 3.0F);
            b.color = 0x2FB34A;
         }
         case GOLDEN -> {
            b.size = 0.08F + r.nextFloat() * 0.08F;
            b.vy = 0.1F;
            b.color = 0xFFF4C0;
         }
         default -> {
            b.size = 0.03F + r.nextFloat() * 0.02F;
            b.vx = (r.nextFloat() - 0.5F) * 0.2F;
            b.vy = (r.nextFloat() - 0.5F) * 0.1F;
            b.vz = (r.nextFloat() - 0.5F) * 0.2F;
            b.color = 0xFFFFFF;
         }
      }
      return b;
   }

   private static void renderDecor(WorldRenderContext ctx, MinecraftClient mc) {
      if (!WC_DECOR.b() || ctx.consumers() == null || ctx.matrices() == null) {
         bits.clear();
         WorldChangeFx.clear();
         return;
      }
      int th = th();
      if (th != bitsTheme) {
         bits.clear();
         bitsTheme = th;
      }
      // Embers, rain and wire cubes; true when they replace the simple floating bits
      if (WorldChangeFx.decor(ctx, mc, th, WC_DECOR_AMT.i() / 100.0F)) {
         bits.clear();
         return;
      }
      Camera camera = mc.gameRenderer.getCamera();
      Vec3d cam = camera.getCameraPos();
      long now = now();
      float dt = lastDecor == 0L ? 0.0F : Math.min(0.1F, (now - lastDecor) / 1000.0F);
      lastDecor = now;
      float t = (now % 3_600_000L) / 1000.0F;
      int want = Math.round(DECOR_BASE[th] * WC_DECOR_AMT.i() / 100.0F);
      while (bits.size() < want) bits.add(spawn(th, cam, true));
      while (bits.size() > want) bits.remove(bits.size() - 1);
      for (int i = 0; i < bits.size(); i++) {
         Bit b = bits.get(i);
         float sway = falls(th) && th != TERMINAL ? sin(t * 1.3F + b.phase) * 0.4F : 0.0F;
         b.x += (b.vx + sway) * dt;
         b.y += b.vy * dt;
         b.z += (b.vz + sway * 0.5F) * dt;
         boolean away = Math.abs(b.x - cam.x) > RANGE + 2.0F || Math.abs(b.z - cam.z) > RANGE + 2.0F;
         if (away || b.y < cam.y - 10.0 || b.y > cam.y + 16.0) bits.set(i, spawn(th, cam, away));
      }
      Matrix4f m = ctx.matrices().peek().getPositionMatrix();
      VertexConsumer vc = ctx.consumers().getBuffer(WaypointRenderer.quadLayer(false));
      Quaternionf q = camera.getRotation();
      Vector3f rv = q.transform(new Vector3f(1.0F, 0.0F, 0.0F)), uv = q.transform(new Vector3f(0.0F, 1.0F, 0.0F));
      for (int i = 0; i < bits.size(); i++) {
         Bit b = bits.get(i);
         float cx = (float)(b.x - cam.x), cy = (float)(b.y - cam.y), cz = (float)(b.z - cam.z);
         float s = b.size, rot = b.phase + t * b.spin;
         switch (th) {
            case SUNFLOWER -> bill(vc, m, cx, cy, cz, rv, uv, s, s * 0.55F, rot, ac(b.color, 0.88F));
            case ERROR -> {
               if ((hash((int)(t * 6.0F), i, 3) & 3) == 0) continue;
               float j = ((hash((int)(t * 8.0F), i, 4) & 3) - 1.5F) * 0.04F;
               float hs = s / 2.0F;
               for (int k = 0; k < 4; k++) {
                  float ox = (k & 1) == 0 ? -hs : hs, oy = k < 2 ? -hs : hs;
                  int col = (k == 0 || k == 3) ? 0xF800F8 : 0x000000;
                  bill(vc, m, cx + rv.x * (ox + j) + uv.x * oy, cy + rv.y * (ox + j) + uv.y * oy, cz + rv.z * (ox + j) + uv.z * oy, rv, uv, hs, hs, 0.0F,
                     ac(col, 0.95F));
               }
            }
            case CYBER -> {
               bill(vc, m, cx - uv.x * s * 1.8F, cy - uv.y * s * 1.8F, cz - uv.z * s * 1.8F, rv, uv, s * 0.5F, s * 2.0F, 0.0F, ac(b.color, 0.25F));
               bill(vc, m, cx, cy, cz, rv, uv, s, s, 0.0F, ac(b.color, 0.85F));
            }
            case BLUEPRINT -> {
               bill(vc, m, cx, cy, cz, rv, uv, s, s * 0.18F, 0.0F, ac(b.color, 0.75F));
               bill(vc, m, cx, cy, cz, rv, uv, s * 0.18F, s, 0.0F, ac(b.color, 0.75F));
            }
            case CANDY -> {
               bill(vc, m, cx, cy, cz, rv, uv, s, s, 0.0F, ac(b.color, 0.45F));
               bill(vc, m, cx, cy, cz, rv, uv, s, s, 0.7854F, ac(b.color, 0.45F));
            }
            case FROST -> {
               for (int k = 0; k < 3; k++) bill(vc, m, cx, cy, cz, rv, uv, s, s * 0.22F, rot + k * 1.0472F, ac(b.color, 0.85F));
            }
            case INK -> bill(vc, m, cx, cy, cz, rv, uv, s, s, rot, ac(b.color, 0.75F));
            case TERMINAL -> {
               bill(vc, m, cx + uv.x * s * 2.5F, cy + uv.y * s * 2.5F, cz + uv.z * s * 2.5F, rv, uv, s * 0.3F, s * 2.5F, 0.0F, ac(b.color, 0.5F));
               bill(vc, m, cx, cy, cz, rv, uv, s * 0.3F, s * 0.3F, 0.0F, ac(0x9CFF9C, 0.9F));
            }
            case GOLDEN -> {
               float a = sin(t * 3.0F + b.phase);
               a *= a;
               if (a < 0.05F) continue;
               bill(vc, m, cx, cy, cz, rv, uv, s, s * 0.15F, 0.0F, ac(b.color, 0.95F * a));
               bill(vc, m, cx, cy, cz, rv, uv, s * 0.15F, s, 0.0F, ac(b.color, 0.95F * a));
            }
            default -> bill(vc, m, cx, cy, cz, rv, uv, s, s, 0.0F, ac(b.color, 0.38F));
         }
      }
   }

   /** A camera-facing rectangle, turned by rot, drawn from both sides. */
   private static void bill(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, Vector3f r, Vector3f u, float hw, float hh, float rot, int c) {
      float cs = (float)Math.cos(rot), sn = (float)Math.sin(rot);
      float[] xs = {-hw, hw, hw, -hw}, ys = {-hh, -hh, hh, hh};
      float[] px = new float[4], py = new float[4], pz = new float[4];
      for (int k = 0; k < 4; k++) {
         float a = xs[k] * cs - ys[k] * sn, b = xs[k] * sn + ys[k] * cs;
         px[k] = cx + r.x * a + u.x * b;
         py[k] = cy + r.y * a + u.y * b;
         pz[k] = cz + r.z * a + u.z * b;
      }
      for (int k = 0; k < 4; k++) vc.vertex(m, px[k], py[k], pz[k]).color(c);
      for (int k = 3; k >= 0; k--) vc.vertex(m, px[k], py[k], pz[k]).color(c);
   }

   // ================================================================ settings preview

   private static final String[] PREVIEW_TILES = {"grass_block_side", "oak_log", "stone", "oak_leaves", "water_still", "diamond_ore"};
   private static int[][] pvTiles;
   private static int[] pvW, pvH;
   private static int pvKey = Integer.MIN_VALUE, pvSkyKey = Integer.MIN_VALUE;
   private static int[] pvSky;
   private static final int PV_COLS = 64, PV_ROWS = 17;

   static int previewHeight(int module) {
      return module == WORLD_CHANGE ? 96 : 0;
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      if (module != WORLD_CHANGE || previewBroken) return;
      try {
         drawPreview(ctx, mc, x, y, w);
      } catch (Throwable t) {
         previewBroken = true;
         System.err.println("[voidcyan] World Change preview stopped: " + t);
      }
   }

   private static void drawPreview(DrawContext ctx, MinecraftClient mc, int x, int y, int w) {
      int th = th();
      // Sky strip, looking toward the sun
      if (pvSkyKey != th || pvSky == null) {
         pvSky = new int[PV_COLS * PV_ROWS];
         for (int r = 0; r < PV_ROWS; r++) {
            float el = 0.55F - r / (float)(PV_ROWS - 1) * 0.65F;
            for (int c = 0; c < PV_COLS; c++) {
               float az = (c / (float)(PV_COLS - 1) - 0.5F) * 1.4F;
               float cos = (float)Math.cos(el);
               pvSky[r * PV_COLS + c] = skyColor(th, cos * (float)Math.sin(az), (float)Math.sin(el), -cos * (float)Math.cos(az));
            }
         }
         pvSkyKey = th;
      }
      int skyH = 34;
      for (int r = 0; r < PV_ROWS; r++) {
         int y0 = y + r * skyH / PV_ROWS, y1 = y + (r + 1) * skyH / PV_ROWS;
         for (int c = 0; c < PV_COLS; c++) {
            int x0 = x + c * w / PV_COLS, x1 = x + (c + 1) * w / PV_COLS;
            ctx.fill(x0, y0, x1, y1, 0xFF000000 | pvSky[r * PV_COLS + c]);
         }
      }
      ctx.drawTextWithShadow(mc.textRenderer, THEMES[th], x + 4, y + 4, 0xFFFFFFFF);
      // Sample blocks
      int key = th * 1000 + WC_STRENGTH.i();
      if (pvKey != key || pvTiles == null) {
         pvTiles = new int[PREVIEW_TILES.length][];
         pvW = new int[PREVIEW_TILES.length];
         pvH = new int[PREVIEW_TILES.length];
         for (int k = 0; k < PREVIEW_TILES.length; k++) previewTile(mc, k, th, WC_STRENGTH.i() / 100.0F);
         pvKey = key;
      }
      int ps = w - 8 >= 6 * 32 + 5 * 4 ? 2 : 1, tile = 16 * ps, gap = 4;
      int total = PREVIEW_TILES.length * tile + (PREVIEW_TILES.length - 1) * gap;
      int tx = x + Math.max(0, (w - total) / 2), ty = y + skyH + 6;
      for (int k = 0; k < PREVIEW_TILES.length; k++) {
         int ox = tx + k * (tile + gap);
         ctx.fill(ox, ty, ox + tile, ty + tile, 0x59000000);
         int[] px = pvTiles[k];
         if (px == null) continue;
         int sw = pvW[k], sh = pvH[k];
         for (int v = 0; v < 16; v++) {
            for (int u = 0; u < 16; u++) {
               int c = px[(v * sh / 16) * sw + u * sw / 16];
               if ((c >>> 24) < 8) continue;
               ctx.fill(ox + u * ps, ty + v * ps, ox + (u + 1) * ps, ty + (v + 1) * ps, c);
            }
         }
      }
      ctx.drawTextWithShadow(mc.textRenderer, "Blocks, sky, fog and decor all change", x + 4, ty + tile + 5, 0xFFB8C0CC);
   }

   private static void previewTile(MinecraftClient mc, int k, int th, float str) {
      String name = PREVIEW_TILES[k];
      Snap s = snap;
      Spr sp = s == null ? null : s.byPath.get(name);
      int[] orig;
      int w, h;
      if (sp != null) {
         w = sp.w;
         h = sp.h;
         orig = crop(sp.sheet[0], sp.sw[0], sp.sh[0], 0, 0, w, h);
      } else {
         AbstractTexture tex = mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
         if (!(tex instanceof SpriteAtlasTexture atlas)) return;
         Sprite sprite = atlas.getSprite(Identifier.ofVanilla("block/" + name));
         if (sprite == null) return;
         SpriteContents c = sprite.getContents();
         NativeImage[] im = ((SpriteContentsMipAccessor)c).voidcyan$mips();
         if (im == null || im.length == 0 || im[0] == null) return;
         w = Math.max(1, c.getWidth());
         h = Math.max(1, c.getHeight());
         orig = crop(im[0].copyPixelsArgb(), im[0].getWidth(), im[0].getHeight(), 0, 0, w, h);
      }
      int tint = bakedTint(name);
      int[] base = tint != 0 ? tinted(orig, tint) : orig;
      int[] painted = paint(th, base, w, h, name, category(name), name.hashCode());
      int[] out = new int[w * h];
      for (int i = 0; i < out.length; i++) out[i] = blendAlpha(orig[i] >>> 24, painted[i] >>> 24, str) << 24 | lerp(base[i], painted[i], str);
      pvTiles[k] = out;
      pvW[k] = w;
      pvH[k] = h;
   }
}
