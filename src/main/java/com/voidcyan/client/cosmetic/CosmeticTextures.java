package com.voidcyan.client.cosmetic;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Generated art for the wardrobe: capes (vanilla 64x32 cape layout at 4x), wings, halos and a soft glow.
 * Everything is painted once on first use; the Theme and Cape Maker capes repaint only when their colors change.
 */
public final class CosmeticTextures {
   /** Cape texture scale over the vanilla 64x32 layout. */
   public static final int CS = 4;
   public static final int CAPE_W = 64 * CS, CAPE_H = 32 * CS;

   private static final Identifier[] CAPE_IDS = new Identifier[Cosmetics.CAPES.length];
   private static final Identifier[] WING_IDS = new Identifier[Cosmetics.WINGS.length];
   private static final Identifier[] HALO_IDS = new Identifier[Cosmetics.HALOS.length];
   private static Identifier glow;
   private static NativeImageBackedTexture dynCape;
   private static Identifier dynCapeId;
   private static long dynKey = Long.MIN_VALUE;

   private CosmeticTextures() {
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "voidcyan_cosmetic", image);
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }

   private static Identifier register(String name, NativeImage img, boolean smooth) {
      Identifier id = Identifier.of("voidcyan", "cosmetic/" + name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, smooth ? new Smooth(img) : new NativeImageBackedTexture(() -> "voidcyan_cape", img));
      return id;
   }

   // ---- public getters ----

   public static Identifier cape(int style) {
      if (style == Cosmetics.CAPE_THEME || style == Cosmetics.CAPE_CUSTOM) return dynamicCape(style);
      if (CAPE_IDS[style] == null) CAPE_IDS[style] = register("cape" + style, paintCape(style, 0, 0, 0, true), false);
      return CAPE_IDS[style];
   }

   /** Other players' Theme and Cape Maker capes, one texture per design (the least recently used are freed past 24). */
   private static final java.util.LinkedHashMap<Long, Identifier> PEER_CAPES = new java.util.LinkedHashMap<>(16, 0.75F, true);
   private static int peerCapeSeq;

   /**
    * Another player's Theme or Cape Maker cape in their colors. Without colors from them (older VoidCyan, or only the
    * skin-layer bit reached us), a Theme cape uses yours and a Cape Maker cape shows as the VoidCyan cape.
    */
   public static Identifier capeFor(Loadout l) {
      boolean theme = l.cape == Cosmetics.CAPE_THEME;
      if (theme && l.color < 0) return cape(Cosmetics.CAPE_THEME);
      if (!theme && (l.capeA < 0 || l.capePattern < 0)) return cape(0);
      // A rainbow theme is drawn at its current hue, in 48 steps so the cached textures stay few
      int a = theme ? (l.color & Loadout.RAINBOW) != 0 ? java.awt.Color.HSBtoRGB(Math.round(Cosmetics.rainbowHue() * 48.0F) / 48.0F, 0.85F, 1.0F) & 0xFFFFFF
         : l.color & 0xFFFFFF : l.capeA;
      int b = theme ? 0 : l.capeB;
      int pattern = theme ? -1 : l.capePattern;
      boolean logo = theme || l.capeLogo;
      int style = theme ? Cosmetics.CAPE_THEME : Cosmetics.CAPE_CUSTOM;
      long key = ((long)a << 32) ^ ((long)b << 8) ^ (pattern + 2L) * 0x9E3779B1L ^ (logo ? 1L : 0L) ^ (long)style << 60;
      Identifier id = PEER_CAPES.get(key);
      if (id == null) {
         id = register("cape_peer" + peerCapeSeq++, paintCape(style, a, b, pattern, logo), false);
         PEER_CAPES.put(key, id);
         if (PEER_CAPES.size() > 24) {
            var eldest = PEER_CAPES.entrySet().iterator().next();
            MinecraftClient.getInstance().getTextureManager().destroyTexture(eldest.getValue());
            PEER_CAPES.remove(eldest.getKey());
         }
      }
      return id;
   }

   /** Theme and Cape Maker share one texture that is repainted only when its inputs change. */
   private static Identifier dynamicCape(int style) {
      int a = style == Cosmetics.CAPE_THEME ? com.voidcyan.client.VoidCyanClient.getPrimaryColor() & 0xFFFFFF : Cosmetics.capeColorA;
      int b = style == Cosmetics.CAPE_THEME ? 0 : Cosmetics.capeColorB;
      int pattern = style == Cosmetics.CAPE_THEME ? -1 : Cosmetics.capePattern;
      boolean logo = style == Cosmetics.CAPE_THEME || Cosmetics.capeLogo;
      long key = ((long)a << 32) ^ ((long)b << 8) ^ (pattern + 2L) * 0x9E3779B1L ^ (logo ? 1L : 0L) ^ (long)style << 60;
      if (dynCape == null) {
         dynCape = new NativeImageBackedTexture(() -> "voidcyan_cape_dyn", new NativeImage(CAPE_W, CAPE_H, true));
         dynCapeId = Identifier.of("voidcyan", "cosmetic/cape_dynamic");
         MinecraftClient.getInstance().getTextureManager().registerTexture(dynCapeId, dynCape);
      }
      if (key != dynKey) {
         dynKey = key;
         NativeImage img = paintCape(style, a, b, pattern, logo);
         NativeImage dst = dynCape.getImage();
         if (dst != null) {
            dst.copyFrom(img);
            dynCape.upload();
         }
         img.close();
      }
      return dynCapeId;
   }

   private static final Identifier[] TINTED_WING_IDS = new Identifier[Cosmetics.WINGS.length];
   private static final int[] TINTED_WING_VERSION = new int[Cosmetics.WINGS.length];

   public static Identifier wing(int style) {
      if (Tints.on && Tints.has(Tints.WINGS, style)) {
         if (TINTED_WING_IDS[style] == null || TINTED_WING_VERSION[style] != Tints.version) {
            int n = WING_RES;
            int[] px = Tints.wingPixels(style, wingPixels(style));
            NativeImage img = new NativeImage(n, n, true);
            for (int i = 0; i < px.length; i++) img.setColorArgb(i % n, i / n, px[i]);
            TINTED_WING_IDS[style] = register("wingtint" + style, img, false);
            TINTED_WING_VERSION[style] = Tints.version;
         }
         return TINTED_WING_IDS[style];
      }
      if (WING_IDS[style] == null) WING_IDS[style] = register("wing" + style, paintWing(style), false);
      return WING_IDS[style];
   }

   /** The wing sprite as it's drawn (in your colors when you picked some). */
   public static int[] wingSprite(int style) {
      return Tints.wingPixels(style, wingPixels(style));
   }

   /** Mesh icons are rebuilt (in the new colors) the next time they're shown. */
   static void forgetMeshIcons() {
      for (Identifier[] a : new Identifier[][]{HAT_ICONS, BACK_ICONS, HAND_ICONS, BOOT_ICONS, HELMET_ICONS, CHEST_ICONS, LEGS_ICONS, SET_ICONS, PACK_ICONS, PET_ICONS}) {
         java.util.Arrays.fill(a, null);
      }
   }

   public static Identifier halo(int style) {
      if (HALO_IDS[style] == null) HALO_IDS[style] = register("halo" + style, paintHalo(style), true);
      return HALO_IDS[style];
   }

   private static Identifier white;
   private static final Identifier[] HORN_ICONS = new Identifier[Cosmetics.HORNS.length];
   private static final Identifier[] TAIL_ICONS = new Identifier[Cosmetics.TAILS.length];

   /** Plain white, for solid colored geometry (horns, tail). */
   public static Identifier white() {
      if (white == null) {
         NativeImage img = new NativeImage(4, 4, true);
         for (int i = 0; i < 16; i++) img.setColorArgb(i & 3, i >> 2, 0xFFFFFFFF);
         white = register("white", img, false);
      }
      return white;
   }

   private static final Identifier[] HAT_ICONS = new Identifier[Cosmetics.HATS.length];

   private static java.util.List<float[]> headQuads;

   /** A plain 8x8x8 head under hats and horns in the card art, for scale. */
   private static void head(HatParts.Sink sink) {
      if (headQuads == null) {
         Voxels v = new Voxels();
         v.box(-4, -8, -4, 4, 0, 4, (x, y, z, t) -> 0xFF6A8AB0);
         headQuads = new java.util.ArrayList<>();
         v.mesh(headQuads, null);
      }
      for (float[] q : headQuads) HatParts.emit(q, sink);
   }

   private static final Identifier[] BACK_ICONS = new Identifier[Cosmetics.BACKS.length];
   private static java.util.List<float[]> bodyQuads;

   /** Wardrobe card art: the back item on a plain body, seen from behind. */
   public static Identifier backIcon(int style) {
      if (BACK_ICONS[style] == null) BACK_ICONS[style] = meshIcon("back" + style, BackParts.front(style) ? -28.0 : 152.0, sink -> {
         if (bodyQuads == null) {
            Voxels v = new Voxels();
            v.box(-4, 0, -2, 4, 12, 2, (x, y, z, t) -> 0xFF6A8AB0);
            v.box(-4, -8, -4, 4, 0, 4, (x, y, z, t) -> 0xFF5A7AA0);
            bodyQuads = new java.util.ArrayList<>();
            v.mesh(bodyQuads, null);
         }
         for (float[] q : bodyQuads) HatParts.emit(q, sink);
         BackParts.emit(style, sink);
      });
      return BACK_ICONS[style];
   }

   private static final Identifier[] HALO_ICONS = new Identifier[Cosmetics.HALOS.length];

   /** Wardrobe card art: the halo's pixel ring (white ones get tinted when drawn); the smooth Holo Ring as a glowing ellipse. */
   public static Identifier haloIcon(int style) {
      if (HALO_ICONS[style] == null) {
         HALO_ICONS[style] = style == Cosmetics.HALO_HOLO ? register("haloicon" + style, paintHoloIcon(), true)
            : meshIcon("haloicon" + style, sink -> HaloParts.emit(style, sink));
      }
      return HALO_ICONS[style];
   }

   /** The smooth ring seen from a little above (an ellipse), with its soft glow, a faint stacked slice and a bright front edge. */
   private static NativeImage paintHoloIcon() {
      return raster(96, 96, (x, y) -> {
         float a = 0.0F;
         for (int slice = -1; slice <= 1; slice++) {
            float dx = (x - 0.5F) / 0.42F, dy = (y - 0.5F - slice * 0.035F) / (0.42F * 0.42F);
            float ring = Math.abs((float)Math.sqrt(dx * dx + dy * dy) - 1.0F) * 0.42F;
            float core = ring < 0.018F ? 1.0F : 0.0F;
            float glow = (float)Math.exp(-ring * ring / 0.002F) * 0.55F;
            a = Math.max(a, (core + glow) * (slice == 0 ? 1.0F : 0.35F));
         }
         return (int)(Math.min(1.0F, a) * 255) << 24 | 0xFFFFFF;
      });
   }

   private static final Identifier[] HAND_ICONS = new Identifier[LimbParts.HANDS.length];
   private static final Identifier[] BOOT_ICONS = new Identifier[LimbParts.BOOTS.length];

   public static Identifier handIcon(int style) {
      if (HAND_ICONS[style] == null) HAND_ICONS[style] = meshIcon("hand" + style, -40.0, sink -> LimbParts.emitHand(style, sink));
      return HAND_ICONS[style];
   }

   private static final Identifier[] HELMET_ICONS = new Identifier[ArmorParts.HELMETS.length];
   private static final Identifier[] CHEST_ICONS = new Identifier[ArmorParts.CHESTS.length];
   private static final Identifier[] LEGS_ICONS = new Identifier[ArmorParts.LEGGINGS.length];

   private static final Identifier[] SET_ICONS = new Identifier[SetParts.SETS.length];
   private static Identifier nineTailsIcon;

   private static final Identifier[] PACK_ICONS = new Identifier[SchoolPacks.PACKS.length];

   public static Identifier packIcon(int pack) {
      if (PACK_ICONS[pack] == null) PACK_ICONS[pack] = meshIcon("pack" + pack, -28.0, sink -> SchoolPacks.emit(SchoolPacks.PACKS[pack], sink));
      return PACK_ICONS[pack];
   }

   public static Identifier setIcon(int set) {
      if (SET_ICONS[set] == null) SET_ICONS[set] = meshIcon("set" + set, -28.0, sink -> SetParts.emit(SetParts.SETS[set], sink));
      return SET_ICONS[set];
   }

   public static Identifier nineTailsIcon() {
      if (nineTailsIcon == null) nineTailsIcon = meshIcon("ninetails", 152.0, SetParts::emitNineTails);
      return nineTailsIcon;
   }

   public static Identifier helmetIcon(int style) {
      if (HELMET_ICONS[style] == null) HELMET_ICONS[style] = meshIcon("helmet" + style, sink -> ArmorParts.emitHelmet(style, sink));
      return HELMET_ICONS[style];
   }

   public static Identifier chestIcon(int style) {
      if (CHEST_ICONS[style] == null) CHEST_ICONS[style] = meshIcon("chest" + style, sink -> ArmorParts.emitChest(style, sink));
      return CHEST_ICONS[style];
   }

   public static Identifier legsIcon(int style) {
      if (LEGS_ICONS[style] == null) LEGS_ICONS[style] = meshIcon("legs" + style, sink -> ArmorParts.emitLegs(style, sink));
      return LEGS_ICONS[style];
   }

   public static Identifier bootIcon(int style) {
      if (BOOT_ICONS[style] == null) BOOT_ICONS[style] = meshIcon("boot" + style, -60.0, sink -> LimbParts.emitBoot(style, sink));
      return BOOT_ICONS[style];
   }

   private static final Identifier[] PET_ICONS = new Identifier[Cosmetics.COMPANIONS.length];

   /** Card art for a pet companion (style counts from the first companion). */
   public static Identifier petIcon(int style) {
      if (PET_ICONS[style] == null) PET_ICONS[style] = meshIcon("pet" + style, -35.0, sink -> PetParts.emit(style - PetParts.FIRST, sink));
      return PET_ICONS[style];
   }

   /** The companion is one of the pets. */
   public static boolean isPet(int style) {
      return style >= PetParts.FIRST;
   }

   /** The pet companion floats (Shulker Box, Lil Angel, Lil Demon, Bee) instead of walking. */
   public static boolean petFlies(int style) {
      return isPet(style) && PetParts.flies(style - PetParts.FIRST);
   }

   public static Identifier hatIcon(int style) {
      if (HAT_ICONS[style] == null) HAT_ICONS[style] = meshIcon("hat" + style, sink -> {
         head(sink);
         HatParts.emit(style, sink);
      });
      return HAT_ICONS[style];
   }

   /**
    * Card art from 3D quads: seen from the front-left and a bit above, flat shaded with a depth buffer, rendered at 2x
    * and averaged down.
    */
   /** UI tests: where to also write each mesh icon as a PNG (null = don't). */
   public static java.nio.file.Path iconDump;

   private static Identifier meshIcon(String name, java.util.function.Consumer<HatParts.Sink> build) {
      return meshIcon(name, -28.0, build);
   }

   private static Identifier meshIcon(String name, double yawDeg, java.util.function.Consumer<HatParts.Sink> build) {
      java.util.List<float[]> quads = new java.util.ArrayList<>();
      HatParts.Sink sink = (a, b, c, d, argb, nx, ny, nz) -> quads.add(new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2],
         Float.intBitsToFloat(argb), nx, ny, nz});
      build.accept(sink);
      double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(22);
      float cy = (float)Math.cos(yaw), sy = (float)Math.sin(yaw), cp = (float)Math.cos(pitch), sp = (float)Math.sin(pitch);
      // view: rotate around y then x; screen x right, y down, depth z (bigger = farther)
      java.util.function.Function<float[], float[]> view = p -> {
         float x = p[0] * cy - p[2] * sy, z = p[0] * sy + p[2] * cy;
         float y = p[1] * cp - z * sp, zz = p[1] * sp + z * cp;
         return new float[]{x, y, zz};
      };
      float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
      java.util.List<float[]> proj = new java.util.ArrayList<>();
      for (float[] q : quads) {
         float[] o = new float[12];
         float depth = 0;
         for (int i = 0; i < 4; i++) {
            float[] v = view.apply(new float[]{q[i * 3], q[i * 3 + 1], q[i * 3 + 2]});
            o[i * 3] = v[0];
            o[i * 3 + 1] = v[1];
            o[i * 3 + 2] = v[2];
            depth += v[2];
            minX = Math.min(minX, v[0]);
            maxX = Math.max(maxX, v[0]);
            minY = Math.min(minY, v[1]);
            maxY = Math.max(maxY, v[1]);
         }
         float[] n = view.apply(new float[]{q[13], q[14], q[15]});
         // Light from the upper left, toward the viewer; faces turned away still get some light
         float lit = 0.5F + 0.5F * Math.max(0.0F, Math.abs(-0.45F * n[0] - 0.65F * n[1] - 0.6F * n[2]));
         proj.add(new float[]{o[0], o[1], o[2], o[3], o[4], o[5], o[6], o[7], o[8], o[9], o[10], o[11], q[12], lit, depth});
      }
      proj.sort((p, q) -> Float.compare(q[14], p[14]));
      int S = 192;
      float span = Math.max(maxX - minX, maxY - minY) * 1.08F;
      float scale = S / span, offX = S / 2.0F - (minX + maxX) / 2.0F * scale, offY = S / 2.0F - (minY + maxY) / 2.0F * scale;
      int[] buf = new int[S * S];
      float[] zbuf = new float[S * S];
      java.util.Arrays.fill(zbuf, Float.MAX_VALUE);
      for (float[] p : proj) {
         int base = Float.floatToRawIntBits(p[12]);
         int col = (base >>> 24) << 24 | shade(base & 0xFFFFFF, p[13]);
         float[] xs = new float[4], ys = new float[4], zs = new float[4];
         for (int i = 0; i < 4; i++) {
            xs[i] = p[i * 3] * scale + offX;
            ys[i] = p[i * 3 + 1] * scale + offY;
            zs[i] = p[i * 3 + 2];
         }
         fillTri(buf, zbuf, S, xs[0], ys[0], zs[0], xs[1], ys[1], zs[1], xs[2], ys[2], zs[2], col);
         fillTri(buf, zbuf, S, xs[0], ys[0], zs[0], xs[2], ys[2], zs[2], xs[3], ys[3], zs[3], col);
      }
      NativeImage img = new NativeImage(96, 96, true);
      for (int y = 0; y < 96; y++) {
         for (int x = 0; x < 96; x++) {
            long r = 0, g = 0, b = 0, al = 0;
            for (int k = 0; k < 4; k++) {
               int c = buf[(y * 2 + (k >> 1)) * S + x * 2 + (k & 1)];
               int ca = c >>> 24;
               r += (long)(c >> 16 & 255) * ca;
               g += (long)(c >> 8 & 255) * ca;
               b += (long)(c & 255) * ca;
               al += ca;
            }
            img.setColorArgb(x, y, al == 0 ? 0 : (int)(al / 4) << 24 | (int)(r / al) << 16 | (int)(g / al) << 8 | (int)(b / al));
         }
      }
      if (iconDump != null) {
         try {
            img.writeTo(iconDump.resolve(name + ".png"));
         } catch (java.io.IOException ignored) {
         }
      }
      return register(name, img, true);
   }

   /** Triangle with a depth test (smaller z = closer). */
   private static void fillTri(int[] buf, float[] zbuf, int s, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, int col) {
      int minX = Math.max(0, (int)Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(s - 1, (int)Math.ceil(Math.max(x0, Math.max(x1, x2))));
      int minY = Math.max(0, (int)Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(s - 1, (int)Math.ceil(Math.max(y0, Math.max(y1, y2))));
      float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
      if (Math.abs(area) < 1.0E-6F) return;
      for (int y = minY; y <= maxY; y++) {
         for (int x = minX; x <= maxX; x++) {
            float px = x + 0.5F, py = y + 0.5F;
            float w0 = ((x1 - px) * (y2 - py) - (x2 - px) * (y1 - py)) / area;
            float w1 = ((x2 - px) * (y0 - py) - (x0 - px) * (y2 - py)) / area;
            float w2 = 1.0F - w0 - w1;
            if (w0 < -0.001F || w1 < -0.001F || w2 < -0.001F) continue;
            float z = w0 * z0 + w1 * z1 + w2 * z2;
            if (z < zbuf[y * s + x]) {
               zbuf[y * s + x] = z;
               buf[y * s + x] = col;
            }
         }
      }
   }

   /** Wardrobe card art: the horns' pixel model on a head. */
   public static Identifier hornIcon(int style) {
      if (HORN_ICONS[style] == null) HORN_ICONS[style] = meshIcon("horns" + style, sink -> {
         head(sink);
         for (float[] q : DemonParts.hornModel(style)) HatParts.emit(q, sink);
      });
      return HORN_ICONS[style];
   }

   /** Wardrobe card art: the tail from the side. */
   public static Identifier tailIcon(int style) {
      if (TAIL_ICONS[style] == null) TAIL_ICONS[style] = register("tail" + style, raster(96, 96, (x, y) -> {
         // Side view: z across (back to the right), y down; body edge on the left
         float wz = x * 1.1F - 0.05F, wy = y * 1.1F + 0.15F;
         if (wz < 0.125F && wz > -0.125F && wy > 0.2F && wy < 0.75F) return 0xFF000000 | 0x2A3A5A;
         float[] prev = DemonParts.tail(0.0F, 0.0F, 0.0F);
         float[] last = prev;
         float bestD = 9.0F;
         int best = 0;
         for (int k = 1; k <= DemonParts.SEG; k++) {
            float t = k / (float)DemonParts.SEG;
            float[] p = DemonParts.tail(t, 0.0F, 0.0F);
            float d = segDist(wz, wy, prev[2], prev[1], p[2], p[1]) - (prev[3] + p[3]) * 0.6F;
            if (d < bestD) {
               bestD = d;
               best = style == 2 && t > 0.7F ? mix(0xFF4A10, 0xFFC040, (t - 0.7F) / 0.3F) : DemonParts.tailColor(style, t);
            }
            if (style == 1 && k % 3 == 0 && k < DemonParts.SEG) {
               float ds = segDist(wz, wy, p[2], p[1], p[2] + 0.025F, p[1] - 0.07F) - 0.01F;
               if (ds < bestD) {
                  bestD = ds;
                  best = 0x8A1A1A;
               }
            }
            last = prev;
            prev = p;
         }
         // Spade: arrowhead pointing along the tail's end
         float dz = prev[2] - last[2], dy = prev[1] - last[1], l = (float)Math.sqrt(dz * dz + dy * dy);
         dz /= l;
         dy /= l;
         float a = (wz - prev[2]) * dz + (wy - prev[1]) * dy, b = -(wz - prev[2]) * dy + (wy - prev[1]) * dz;
         if (a > -0.01F && a < 0.15F && Math.abs(b) < 0.085F * (1.0F - Math.max(0.0F, a - 0.02F) / 0.13F) - (a < 0.03F ? (0.03F - a) * 1.5F : 0.0F)) {
            return 0xFF000000 | (style == 2 ? 0xFF7A1A : DemonParts.spadeColor(style));
         }
         return bestD < 0.0F ? 0xFF000000 | best : 0;
      }), true);
      return TAIL_ICONS[style];
   }

   public static Identifier glow() {
      if (glow == null) {
         NativeImage img = new NativeImage(64, 64, true);
         for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
               float dx = (x + 0.5F) / 32.0F - 1.0F, dy = (y + 0.5F) / 32.0F - 1.0F;
               float d = (float)Math.sqrt(dx * dx + dy * dy);
               float al = d >= 1.0F ? 0.0F : (float)Math.pow(1.0F - d, 2.2F);
               img.setColorArgb(x, y, (int)(al * 255) << 24 | 0xFFFFFF);
            }
         }
         glow = register("glow", img, true);
      }
      return glow;
   }

   // ---- helpers ----

   public static int mixRgb(int a, int b, float t) {
      return mix(a, b, t);
   }

   public static int shadeRgb(int rgb, float k) {
      return shade(rgb, k);
   }

   static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   static int shade(int rgb, float k) {
      return Math.min(255, (int)((rgb >> 16 & 255) * k)) << 16 | Math.min(255, (int)((rgb >> 8 & 255) * k)) << 8 | Math.min(255, (int)((rgb & 255) * k));
   }

   static float hash(float x, float y) {
      double s = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
      return (float)(s - Math.floor(s));
   }

   static float noise(float x, float y) {
      int ix = (int)Math.floor(x), iy = (int)Math.floor(y);
      float fx = x - ix, fy = y - iy;
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
      return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
   }

   private static float fbm(float x, float y) {
      return noise(x, y) * 0.55F + noise(x * 2.1F, y * 2.1F) * 0.3F + noise(x * 4.3F, y * 4.3F) * 0.15F;
   }

   static float segDist(float px, float py, float ax, float ay, float bx, float by) {
      float dx = bx - ax, dy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)));
      float ex = ax + dx * t - px, ey = ay + dy * t - py;
      return (float)Math.sqrt(ex * ex + ey * ey);
   }

   /** segDist for other painters in this package (cape pixels). */
   static float segDistPx(float px, float py, float ax, float ay, float bx, float by) {
      return segDist(px, py, ax, ay, bx, by);
   }

   /** Distance to the "V" emblem, in face units (u across, v down). */
   private static float logoDist(float u, float v) {
      float d1 = segDist(u, v * 1.6F, 0.27F, 0.30F, 0.5F, 0.66F);
      float d2 = segDist(u, v * 1.6F, 0.73F, 0.30F, 0.5F, 0.66F);
      return Math.min(d1, d2);
   }

   // ---- capes ----

   /** Front-face color for style at (u, v): u across 0..1, v from the shoulders (0) down (1). */
   private static int capeColor(int style, float u, float v, int ca, int cb, int pattern, boolean logo) {
      if (WorldCapes.has(style)) return WorldCapes.color(style, u, v);
      int c;
      switch (style) {
         case 0 -> {
            c = mix(0x0A1A2A, 0x02060C, v);
            float grid = Math.abs(((u + v * 0.6F) * 7.0F) % 1.0F - 0.5F);
            if (grid < 0.04F) c = mix(c, 0x00E5FF, 0.18F);
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0x00C8E8;
            ca = 0x00E5FF;
         }
         case 1 -> {
            c = mix(0x0B0420, 0x1A0B3D, v);
            float n = fbm(u * 3.0F + 7.0F, v * 4.0F);
            c = mix(c, 0x6B2FD0, Math.max(0.0F, n - 0.45F) * 1.8F);
            c = mix(c, 0xE34BA0, Math.max(0.0F, fbm(u * 5.0F, v * 6.0F + 3.0F) - 0.62F) * 2.2F);
            if (hash((int)(u * 40), (int)(v * 64)) > 0.965F) c = 0xFFFFFF;
         }
         case 2 -> {
            c = v < 0.5F ? mix(0xFFB347, 0xFF5E62, v * 2.0F) : mix(0xFF5E62, 0x4A1F5C, (v - 0.5F) * 2.0F);
            float dx = u - 0.5F, dy = (v - 0.58F) * 0.62F;
            if (dx * dx + dy * dy < 0.045F && !(v > 0.6F && (int)(v * 30) % 3 == 0)) c = mix(0xFFF07A, 0xFF9A3C, (v - 0.4F) * 2.5F);
            if (v > 0.84F + 0.03F * (float)Math.sin(u * 14.0F)) c = 0x1A0A20;
         }
         case 3 -> {
            c = v < 0.35F ? mix(0x6FE7F0, 0x1C8CC4, v / 0.35F) : mix(0x1C8CC4, 0x041A3A, (v - 0.35F) / 0.65F);
            float wave = (float)Math.sin(u * 18.0F + v * 10.0F) * 0.012F;
            if (Math.abs(((v + wave) * 9.0F) % 1.0F - 0.5F) < 0.05F) c = mix(c, 0xFFFFFF, 0.35F * (1.0F - v));
         }
         case 4 -> {
            c = mix(0xFFD6E6, 0xFF86B4, v);
            float gx = u * 4.0F, gy = v * 6.0F;
            float cx = (float)Math.floor(gx) + 0.3F + hash((float)Math.floor(gx), (float)Math.floor(gy)) * 0.4F;
            float cy = (float)Math.floor(gy) + 0.3F + hash((float)Math.floor(gy), (float)Math.floor(gx) + 9) * 0.4F;
            float dx = gx - cx, dy = gy - cy;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            double ang = Math.atan2(dy, dx);
            float petal = 0.24F + 0.1F * (float)Math.cos(ang * 5.0);
            if (r < petal) c = r < 0.07F ? 0xFFE27A : mix(0xFFFFFF, 0xFFB0CC, r / petal);
         }
         case 5 -> {
            float n = fbm(u * 4.0F, v * 3.0F + 11.0F);
            float heat = v * 1.25F - 0.35F + n * 0.7F;
            c = heat < 0.35F ? mix(0x0A0202, 0x5A0606, heat / 0.35F) : heat < 0.7F ? mix(0x5A0606, 0xE0400C, (heat - 0.35F) / 0.35F) : mix(0xE0400C, 0xFFD34A, (heat - 0.7F) / 0.4F);
         }
         case 6 -> {
            c = 0x020804;
            int col = (int)(u * 10.0F);
            float head = hash(col, 3.0F);
            float trail = (head - v + 1.0F) % 1.0F;
            int row = (int)(v * 22.0F);
            boolean glyph = hash(col * 7 + row, row * 3 + col) > 0.35F && ((int)(u * 40.0F) % 4 != 3);
            if (glyph && trail < 0.55F) c = mix(0x00FF66, 0x02200C, trail / 0.55F);
            if (glyph && trail < 0.04F) c = 0xC8FFD8;
         }
         case 7 -> {
            c = mix(0x071A2E, 0x020814, v);
            int[] cols = {0x3CFFB4, 0x37D6E8, 0xA05CFF};
            for (int k = 0; k < 3; k++) {
               float center = 0.22F + 0.16F * k + 0.06F * (float)Math.sin(u * 6.0F + k * 2.0F);
               float band = (float)Math.exp(-Math.pow((v - center) / 0.055F, 2.0)) * (0.6F + 0.4F * noise(u * 30.0F, k));
               c = mix(c, cols[k], band * 0.9F);
            }
            if (hash((int)(u * 30), (int)(v * 50)) > 0.98F && v > 0.6F) c = 0xFFFFFF;
         }
         case 10 -> {
            // Hellfire: black at the shoulders, flames licking up from the hem, embers drifting
            float n = fbm(u * 5.0F, v * 2.5F + 4.0F);
            float tongue = (float)Math.abs(Math.sin(u * 9.0F + n * 3.0F)) * 0.18F;
            float heat = (v - 0.35F) * 1.6F + n * 0.55F + tongue;
            c = heat < 0.3F ? mix(0x050101, 0x2A0303, Math.max(0.0F, heat) / 0.3F) : heat < 0.65F ? mix(0x2A0303, 0xB4200A, (heat - 0.3F) / 0.35F)
               : heat < 0.95F ? mix(0xB4200A, 0xFF8A1A, (heat - 0.65F) / 0.3F) : mix(0xFF8A1A, 0xFFE27A, Math.min(1.0F, (heat - 0.95F) / 0.3F));
            if (v < 0.6F && hash((int)(u * 40), (int)(v * 64)) > 0.985F) c = 0xFF9A3A;
         }
         case 11 -> {
            // Abyss: near-black with a glowing red sigil (ring and five-pointed star)
            c = mix(0x0B0307, 0x1C0509, v);
            c = mix(c, 0x3A0612, Math.max(0.0F, fbm(u * 4.0F, v * 5.0F + 2.0F) - 0.5F) * 1.4F);
            float cx = 0.5F, cy = 0.42F, rr = 0.3F;
            float dx = u - cx, dy = (v - cy) * 1.6F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            float d = Math.min(Math.abs(r - rr), Math.abs(r - rr * 0.86F) + 0.006F);
            float[] px = new float[5], py = new float[5];
            for (int k = 0; k < 5; k++) {
               double ang = -Math.PI / 2 + k * Math.PI * 2 / 5;
               px[k] = (float)Math.cos(ang) * rr * 0.86F;
               py[k] = (float)Math.sin(ang) * rr * 0.86F;
            }
            for (int k = 0; k < 5; k++) d = Math.min(d, segDist(dx, dy, px[k], py[k], px[(k + 2) % 5], py[(k + 2) % 5]));
            if (d < 0.012F) c = 0xFF2A1A;
            else if (d < 0.05F) c = mix(c, 0xC0100A, (0.05F - d) / 0.038F * 0.55F);
            if (u < 0.04F || u > 0.96F) c = 0x2A0408;
         }
         case 12 -> {
            // Blood Moon: a huge red moon over black spikes, red dripping from the collar
            c = mix(0x2A0406, 0x070102, v);
            float dx = u - 0.5F, dy = (v - 0.3F) * 1.6F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            if (r < 0.3F) {
               c = mix(0xE0281A, 0x8A0C0C, r / 0.3F);
               if (fbm(u * 9.0F, v * 14.0F) > 0.62F) c = shade(c, 0.7F);
            } else if (r < 0.42F) {
               c = mix(c, 0xA0140E, (0.42F - r) / 0.12F * 0.5F);
            }
            float spikes = 0.8F - (float)Math.abs(((u * 7.0F) % 1.0F) - 0.5F) * 0.5F - hash((int)(u * 7.0F), 3.0F) * 0.12F;
            if (v > spikes) c = 0x030001;
            float drip = 0.05F + hash((int)(u * 24.0F), 7.0F) * 0.18F;
            if (v < drip && Math.abs((u * 24.0F) % 1.0F - 0.5F) < 0.22F * (1.0F - v / drip) + 0.06F) c = 0x8A0606;
            if (v < 0.035F) c = 0x8A0606;
         }
         case 13 -> {
            // Demon Eye: one slit-pupil eye glaring out of the dark
            c = mix(0x0E0405, 0x050102, v);
            float dx = (u - 0.5F) / 0.42F, dy = (v - 0.42F) / 0.16F;
            float lid = dx * dx + dy * dy * (1.0F + dx * dx);
            if (lid < 1.0F) {
               float ir = (float)Math.sqrt((u - 0.5F) * (u - 0.5F) + (v - 0.42F) * (v - 0.42F) * 0.8F);
               c = ir < 0.15F ? mix(0xFFD24A, 0xE0400C, ir / 0.15F) : mix(0xE8C8B0, 0x8A2A1A, (ir - 0.15F) / 0.25F);
               if (ir > 0.15F && Math.abs(noise(u * 30.0F, v * 30.0F) - 0.5F) < 0.03F) c = 0xA0100A;
               if (Math.abs(u - 0.5F) < 0.025F * (1.0F - Math.min(1.0F, Math.abs(v - 0.42F) / 0.15F)) + 0.004F && Math.abs(v - 0.42F) < 0.15F) c = 0x050000;
               if (lid > 0.88F) c = 0x1A0404;
            } else if (lid < 1.6F) {
               c = mix(c, 0x6A0A0A, (1.6F - lid) / 0.6F * 0.6F);
            }
         }
         case 14 -> {
            // Heaven: blue sky, soft clouds, rays from the top, gold edge
            c = mix(0x8ACCFF, 0xF4FAFF, v * 1.1F);
            float n = fbm(u * 3.5F + 2.0F, v * 4.0F);
            if (v > 0.35F) c = mix(c, 0xFFFFFF, Math.max(0.0F, n - 0.45F) * 2.2F);
            double ang = Math.atan2(v + 0.15, u - 0.5);
            if (Math.abs(Math.sin(ang * 9.0)) > 0.86 && v < 0.75F) c = mix(c, 0xFFF4C8, 0.35F * (1.0F - v));
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0xFFD24A;
         }
         case 15 -> {
            // Seraph: white with gold trim and a gold winged emblem
            c = mix(0xFAF8F2, 0xE8E2D4, v);
            if (Math.abs((u * 8.0F + v * 3.0F) % 1.0F - 0.5F) < 0.04F) c = mix(c, 0xD8D0BC, 0.6F);
            float dx = u - 0.5F, dy = (v - 0.4F) * 1.6F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            if (r < 0.07F) c = 0xFFD24A;
            for (int side = -1; side <= 1; side += 2) {
               float wx = (u - 0.5F) * side, wy = v - 0.4F;
               if (wx > 0.06F && wx < 0.36F && Math.abs(wy + wx * 0.35F - 0.02F) < 0.035F + (0.36F - wx) * 0.12F && ((int)(wx * 30) & 1) == 0) c = 0xE0B030;
            }
            if (u < 0.06F || u > 0.94F || v > 0.95F || v < 0.03F) c = 0xD4A82A;
         }
         case 16 -> {
            // Sunset Peaks: warm sky, a low sun, layered purple mountains
            c = v < 0.55F ? mix(0xFF9A4A, 0xFF5A7A, v / 0.55F) : mix(0xFF5A7A, 0x6A2A7A, (v - 0.55F) / 0.45F);
            float sdx = u - 0.5F, sdy = (v - 0.48F) * 1.6F;
            if (sdx * sdx + sdy * sdy < 0.03F) c = mix(0xFFF0A0, 0xFFC860, (v - 0.35F) * 4.0F);
            float r1 = 0.62F + 0.1F * (float)Math.abs(Math.sin(u * 5.0F + 1.0F)) - 0.06F * noise(u * 9.0F, 1.0F);
            float r2 = 0.74F + 0.08F * (float)Math.abs(Math.sin(u * 7.0F + 4.0F)) - 0.05F * noise(u * 12.0F, 5.0F);
            float r3 = 0.86F + 0.05F * (float)Math.sin(u * 9.0F + 2.0F);
            if (v > r1) c = 0x7A3A8A;
            if (v > r2) c = 0x4A2266;
            if (v > r3) c = 0x24123A;
         }
         case 17 -> {
            // Wave: deep blue water with curling white crests
            c = mix(0x2A6AB8, 0x0A1E4A, v);
            for (int k = 0; k < 4; k++) {
               float base = 0.2F + k * 0.22F;
               float crest = base + 0.05F * (float)Math.sin(u * 9.0F + k * 1.7F);
               float d = v - crest;
               if (d > 0.0F && d < 0.05F) c = mix(0xFFFFFF, 0x8AC8F0, d / 0.05F);
               else if (d > -0.025F && d <= 0.0F && Math.sin(u * 40.0F + k) > 0.3) c = 0xE8F6FF;
            }
         }
         case 18 -> {
            // Starry Night: swirling blues, bright yellow stars and a moon
            float n = fbm(u * 4.0F + (float)Math.sin(v * 6.0F) * 0.6F, v * 4.0F + (float)Math.cos(u * 6.0F) * 0.6F);
            c = mix(0x0E2A6A, 0x3A6ACC, n);
            float sw = (float)Math.sin((u * 10.0F + n * 6.0F)) * (float)Math.cos(v * 8.0F);
            if (Math.abs(sw) < 0.08F) c = mix(c, 0x9AC8F0, 0.6F);
            float[][] stars = {{0.2F, 0.18F}, {0.72F, 0.12F}, {0.45F, 0.4F}, {0.85F, 0.55F}, {0.15F, 0.62F}};
            for (float[] st : stars) {
               float d = (float)Math.sqrt((u - st[0]) * (u - st[0]) + (v - st[1]) * (v - st[1]) * 0.6F);
               if (d < 0.035F) c = 0xFFF070;
               else if (d < 0.08F) c = mix(c, 0xFFD84A, (0.08F - d) / 0.045F * 0.5F);
            }
            float mdx = u - 0.8F, mdy = (v - 0.26F) * 0.8F;
            if (mdx * mdx + mdy * mdy < 0.008F && (u - 0.83F) * (u - 0.83F) + (v - 0.24F) * (v - 0.24F) * 0.64F > 0.005F) c = 0xFFE04A;
            if (v > 0.82F + 0.05F * (float)Math.sin(u * 6.0F)) c = 0x0A1430;
         }
         case 19 -> {
            // Lava Lamp: purple glass with pink and orange blobs
            c = mix(0x3A0A5A, 0x1A0432, v);
            float field = 0.0F;
            float[][] blobs = {{0.3F, 0.2F, 0.12F}, {0.65F, 0.38F, 0.15F}, {0.4F, 0.62F, 0.13F}, {0.7F, 0.82F, 0.11F}, {0.2F, 0.88F, 0.09F}};
            for (float[] b : blobs) {
               float dx = u - b[0], dy = (v - b[1]) * 0.7F;
               field += b[2] * b[2] / (dx * dx + dy * dy + 0.0005F);
            }
            if (field > 1.0F) c = mix(0xFF4AA0, 0xFF9A3A, Math.min(1.0F, (field - 1.0F) * 0.5F));
            else if (field > 0.7F) c = mix(c, 0xFF4AA0, (field - 0.7F) / 0.3F * 0.5F);
            if (u < 0.05F || u > 0.95F) c = 0x8A8A9A;
         }
         case 20 -> {
            // Ender Eye: dark void with drifting purple particles and a green eye
            c = mix(0x0A0614, 0x14081E, v);
            if (hash((int)(u * 40), (int)(v * 64)) > 0.95F) c = mix(0xC85AFF, 0x6A2AA0, hash((int)(v * 64), (int)(u * 40)));
            float dx = u - 0.5F, dy = (v - 0.42F) * 1.6F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            if (r < 0.2F) c = mix(0x2AC8A0, 0x0A5A4A, r / 0.2F);
            if (r < 0.1F) c = mix(0x3AF0C0, 0x1A8A70, r / 0.1F);
            if (Math.abs(dx) < 0.03F && Math.abs(dy) < 0.12F) c = 0x041210;
            if (r > 0.2F && r < 0.26F) c = mix(c, 0x2AC8A0, (0.26F - r) / 0.06F * 0.5F);
         }
         case 21 -> {
            // Creeper: mottled green with the face
            float px = u * 8.0F, py = v * 12.8F;
            int ix = (int)px, iy = (int)py;
            c = new int[]{0x4AB84A, 0x3A9A3A, 0x6AD06A, 0x2E8A2E}[(int)(hash(ix, iy) * 4.0F) % 4];
            boolean eye = iy >= 2 && iy < 4 && (ix == 1 || ix == 2 || ix == 5 || ix == 6);
            boolean mouth = (iy >= 4 && iy < 7 && (ix == 3 || ix == 4)) || (iy >= 5 && iy < 8 && (ix == 2 || ix == 5));
            if (eye || mouth) c = 0x101010;
         }
         case 22 -> {
            // Racing Flag: checkered with a red stripe
            c = (((int)(u * 5.0F) + (int)(v * 8.0F)) & 1) == 0 ? 0xF4F4F4 : 0x141414;
            if (Math.abs(v - 0.62F) < 0.05F) c = 0xD8202A;
            if (Math.abs(v - 0.62F) < 0.065F && Math.abs(v - 0.62F) >= 0.05F) c = 0xF4F4F4;
         }
         case 23 -> {
            // Rainbow: soft stripes across
            c = java.awt.Color.HSBtoRGB(v * 0.85F, 0.65F, 1.0F) & 0xFFFFFF;
            if (Math.abs((v * 7.0F) % 1.0F - 0.5F) > 0.47F) c = shade(c, 0.85F);
         }
         case 24 -> {
            // Synthwave: dark purple sky, striped sun, neon grid floor
            c = mix(0x1A0A3A, 0x3A0A5A, v);
            float sdx = u - 0.5F, sdy = (v - 0.42F) * 1.5F;
            if (sdx * sdx + sdy * sdy < 0.06F && v < 0.55F && !(v > 0.42F && (int)(v * 40) % 3 == 0)) c = mix(0xFFE04A, 0xFF3A8A, (v - 0.2F) * 2.8F);
            if (v > 0.55F) {
               float depth = (v - 0.55F) / 0.45F;
               c = 0x12041E;
               float rows = (float)Math.abs(((1.0F / (depth + 0.08F)) * 0.6F) % 1.0F - 0.5F);
               float cols = (float)Math.abs((((u - 0.5F) / (depth + 0.15F)) * 2.0F) % 1.0F);
               if (rows > 0.44F || cols < 0.06F || cols > 0.94F) c = mix(0xFF3ACC, 0x3AE8FF, depth);
               if (Math.abs(v - 0.55F) < 0.008F) c = 0xFF3ACC;
            }
         }
         case 25 -> {
            // Camo: blotches of forest greens and browns
            float n1 = fbm(u * 4.0F + 3.0F, v * 4.0F), n2 = fbm(u * 5.0F + 9.0F, v * 5.0F + 2.0F);
            c = 0x5A6A3A;
            if (n1 > 0.55F) c = 0x3A4A26;
            if (n2 > 0.6F) c = 0x7A6A48;
            if (n1 < 0.38F) c = 0x2A2A1E;
         }
         case 26 -> {
            // Snowfall: icy blue fading to white, snowflakes
            c = mix(0x4A8ACC, 0xE8F4FF, v);
            float gx = u * 5.0F, gy = v * 8.0F;
            float cx = (float)Math.floor(gx) + 0.5F + (hash((float)Math.floor(gx), (float)Math.floor(gy)) - 0.5F) * 0.5F;
            float cy = (float)Math.floor(gy) + 0.5F;
            float dx = gx - cx, dy = gy - cy;
            double ang = Math.atan2(dy, dx);
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            if (r < 0.28F && Math.abs(Math.sin(ang * 3.0)) < 0.18) c = 0xFFFFFF;
            if (r < 0.06F) c = 0xFFFFFF;
            if (v > 0.9F + 0.03F * (float)Math.sin(u * 11.0F)) c = 0xF8FCFF;
         }
         case 27 -> {
            // Thunderstorm: dark clouds, rain streaks, a bright bolt
            c = mix(0x3A4050, 0x14161E, v);
            c = mix(c, 0x5A6070, Math.max(0.0F, fbm(u * 4.0F, v * 3.0F + 6.0F) - 0.45F) * 1.6F * (1.0F - v));
            if (Math.abs(((u * 14.0F + v * 3.0F) % 1.0F) - 0.5F) < 0.04F && v > 0.35F && hash((int)(u * 14.0F), (int)(v * 6.0F)) > 0.4F) c = mix(c, 0x8AA0C8, 0.5F);
            float[][] bolt = {{0.58F, 0.12F}, {0.42F, 0.42F}, {0.56F, 0.44F}, {0.38F, 0.86F}};
            float bd = 1.0F;
            for (int k = 0; k < bolt.length - 1; k++) bd = Math.min(bd, segDist(u, v, bolt[k][0], bolt[k][1], bolt[k + 1][0], bolt[k + 1][1]));
            if (bd < 0.02F) c = 0xFFF8C0;
            else if (bd < 0.07F) c = mix(c, 0xFFE04A, (0.07F - bd) / 0.05F * 0.5F);
         }
         case 28 -> {
            // Royal: deep red velvet, gold border, a gold crown
            c = mix(0x8A0C1E, 0x4A0410, v);
            if (Math.abs((u * 6.0F + v * 6.0F) % 1.0F - 0.5F) < 0.03F || Math.abs((u * 6.0F - v * 6.0F + 10.0F) % 1.0F - 0.5F) < 0.03F) c = mix(c, 0xC8961E, 0.3F);
            float cu = (u - 0.5F) / 0.28F, cv = (v - 0.4F) / 0.14F;
            if (Math.abs(cu) < 1.0F && cv > -0.2F && cv < 0.8F) c = 0xFFC830;
            if (Math.abs(cu) < 1.0F && cv <= -0.2F && cv > -1.2F && Math.abs(((cu + 1.0F) * 2.0F) % 1.0F - 0.5F) < 0.25F + (cv + 1.2F) * 0.25F) c = 0xFFC830;
            if (Math.abs(cu) < 0.15F && Math.abs(cv - 0.3F) < 0.25F) c = 0x2A6AE0;
            if (u < 0.06F || u > 0.94F || v > 0.95F || v < 0.03F) c = 0xE8B830;
         }
         case 29 -> {
            // Toxic: black with glowing green slime dripping from the collar and a hazard ring
            c = mix(0x0E140A, 0x050805, v);
            float drip = 0.1F + hash((int)(u * 12.0F), 3.0F) * 0.35F;
            if (v < drip && Math.abs((u * 12.0F) % 1.0F - 0.5F) < 0.3F * (1.0F - v / drip) + 0.12F) c = mix(0x8AFF3A, 0x3AC81A, v / drip);
            if (v < 0.06F) c = 0x6AE82A;
            float dx = u - 0.5F, dy = (v - 0.6F) * 1.6F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            double ang = Math.atan2(dy, dx);
            if (r < 0.06F) c = 0x8AFF3A;
            else if (r > 0.1F && r < 0.28F && Math.cos(ang * 3.0 + Math.PI / 2) > 0.5) c = 0x8AFF3A;
         }
         case 30 -> {
            // Hearts: pink with rows of pixel hearts
            c = mix(0xFFB0D0, 0xFF6AA0, v);
            float gx = (u * 4.0F + ((int)(v * 6.0F) % 2) * 0.5F) % 1.0F - 0.5F, gy = (v * 6.0F) % 1.0F - 0.5F;
            float hx = Math.abs(gx) * 2.2F, hy = -gy * 2.2F + 0.15F;
            float heart = (hx * hx + hy * hy - 0.25F);
            if (heart * heart * heart - hx * hx * hy * hy * hy < 0.0F) c = 0xE0204A;
         }
         case 31 -> {
            // Honeycomb: golden hexagon cells with darker walls
            float hx = u * 6.0F, hy = v * 6.0F * 1.15F;
            float ax = (hx % 1.0F) - 0.5F, ay = ((hy % 1.732F) + 1.732F) % 1.732F - 0.866F;
            float bx = ((hx - 0.5F) % 1.0F + 1.0F) % 1.0F - 0.5F, by = (((hy - 0.866F) % 1.732F) + 1.732F) % 1.732F - 0.866F;
            boolean useA = ax * ax + ay * ay < bx * bx + by * by;
            float gx = Math.abs(useA ? ax : bx), gy = Math.abs(useA ? ay : by);
            float edge = 0.5F - Math.max(gx * 0.5F + gy * 0.866F, gx);
            c = edge < 0.06F ? 0x8A5A0A : mix(0xFFD040, 0xF0A020, Math.min(1.0F, edge * 2.5F));
         }
         case 32 -> {
            // Coral Reef: sea gradient, bubbles, little fish and coral at the hem
            c = mix(0x3AC8D8, 0x0A3A6A, v);
            if (hash((int)(u * 30), (int)(v * 48)) > 0.975F && v < 0.7F) c = 0xC8F4FF;
            float[][] fish = {{0.3F, 0.3F, 0xFFA040}, {0.68F, 0.5F, 0xFFE04A}, {0.42F, 0.62F, 0xFF6A8A}};
            for (float[] f : fish) {
               float dx = (u - f[0]) / 0.08F, dy = (v - f[1]) / 0.03F;
               if (dx * dx + dy * dy < 1.0F) c = (int)f[2];
               if (dx > 0.9F && dx < 1.6F && Math.abs(dy) < (dx - 0.9F) * 1.4F) c = (int)f[2];
            }
            float coral = 0.82F - 0.1F * (float)Math.abs(Math.sin(u * 12.0F)) - 0.06F * noise(u * 20.0F, 2.0F);
            if (v > coral) c = mix(0xFF5A6A, 0xC8306A, (v - coral) * 4.0F);
         }
         case 33 -> {
            // Autumn: warm brown with falling orange and red leaves
            c = mix(0x6A3A1A, 0x3A1E0E, v);
            float gx = u * 4.0F, gy = v * 6.0F;
            float cx = (float)Math.floor(gx) + 0.5F + (hash((float)Math.floor(gx), (float)Math.floor(gy) + 3) - 0.5F) * 0.4F;
            float cy = (float)Math.floor(gy) + 0.5F;
            float dx = gx - cx, dy = gy - cy;
            double ang = Math.atan2(dy, dx);
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            float leaf = 0.3F * (0.6F + 0.4F * (float)Math.abs(Math.cos(ang * 2.5)));
            if (r < leaf) c = hash((float)Math.floor(gx), (float)Math.floor(gy)) > 0.5F ? 0xE8641A : 0xC8281A;
            if (r < leaf && Math.abs(dx - dy) < 0.03F) c = 0x6A2A0A;
         }
         case 34 -> {
            // Dragon Scales: overlapping dark purple scales with glowing edges
            float sx = u * 6.0F + ((int)(v * 9.0F) % 2) * 0.5F, sy = v * 9.0F;
            float fx = (sx % 1.0F) - 0.5F, fy = (sy % 1.0F);
            float d = (float)Math.sqrt(fx * fx + fy * fy);
            c = mix(0x2A0A4A, 0x12041E, d);
            if (Math.abs(d - 0.55F) < 0.06F) c = 0x9A3AFF;
            if (d > 0.62F) c = 0x0A0212;
         }
         case 35 -> {
            // Diamond Ore: stone with blue diamond specks
            float px = u * 8.0F, py = v * 12.8F;
            int ix = (int)px, iy = (int)py;
            c = new int[]{0x7A7A7A, 0x6A6A6A, 0x8A8A8A, 0x747474}[(int)(hash(ix * 3, iy) * 4.0F) % 4];
            float ore = noise(u * 6.0F + 1.0F, v * 9.0F);
            if (ore > 0.62F) c = hash(ix, iy * 7) > 0.4F ? 0x5AE8E0 : 0xB8FFF4;
            else if (ore > 0.56F) c = 0x2A8A8A;
         }
         case 36 -> {
            // Sculk: deep teal with branching glowing veins and sensor spots
            c = mix(0x0E3640, 0x04161A, v);
            float vein = Math.abs(noise(u * 7.0F, v * 7.0F) - 0.5F);
            if (vein < 0.03F) c = mix(0x7AF8FF, 0x30D8E0, vein / 0.03F);
            else if (vein < 0.06F) c = mix(c, 0x1E7A84, 0.5F);
            if (hash(u * 40.0F, v * 40.0F) > 0.97F) c = 0x1E5A64;
            float sdx = u - 0.5F, sdy = (v - 0.3F) * 0.7F;
            float r = (float)Math.sqrt(sdx * sdx + sdy * sdy);
            if (r < 0.06F) c = 0x30E8F0;
            else if (r < 0.1F) c = 0x0A2A30;
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0x1E5A64;
         }
         case 37 -> {
            // Kitsune: white silk, a red fox-fire swirl, red flames rising from the hem, a gold border
            c = mix(0xFAF8F4, 0xEAE4DA, v);
            float dx = u - 0.5F, dy = (v - 0.34F) * 0.75F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            double ang = Math.atan2(dy, dx) + r * 18.0;
            if (r < 0.2F && Math.abs(Math.sin(ang * 1.5)) < 0.32 && r > 0.04F) c = 0xC81C2A;
            if (r < 0.04F) c = 0xFFD24A;
            float flame = 0.74F + 0.06F * (float)Math.sin(u * 22.0F) + 0.05F * (float)Math.sin(u * 9.0F + 1.0F);
            if (v > flame) c = mix(0xE0302A, 0x8A0E18, (v - flame) / 0.25F);
            if (v > flame - 0.03F && v <= flame) c = 0xFF8A3A;
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0xE8B830;
         }
         case 38 -> {
            // Arcane: deep purple night with stars and a gold magic circle
            c = mix(0x2E1258, 0x10061E, v);
            if (hash(u * 53.0F, v * 61.0F) > 0.975F) c = 0xF4ECFF;
            float dx = u - 0.5F, dy = (v - 0.42F) * 0.66F;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            double ang = Math.atan2(dy, dx);
            if (Math.abs(r - 0.26F) < 0.012F || Math.abs(r - 0.19F) < 0.008F) c = 0xE8B830;
            if (r > 0.19F && r < 0.26F && Math.abs(Math.sin(ang * 8.0)) < 0.12) c = 0xD8A0FF;
            // A star (two triangles) in the middle
            float tx = Math.abs(dx), ty = dy;
            boolean up = ty > -0.12F && ty < 0.06F && tx < (ty + 0.12F) * 0.58F;
            boolean down = ty < 0.12F && ty > -0.06F && tx < (0.12F - ty) * 0.58F;
            if (up ^ down) c = 0xB070FF;
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0xE8B830;
         }
         case 39 -> {
            // Dragon: rows of emerald scales with a golden spine and border
            float sv = v * 14.0F, su = u * 7.0F + ((int)sv % 2) * 0.5F;
            float fy = sv % 1.0F, fx = su % 1.0F - 0.5F;
            boolean edge = fx * fx * 1.6F + (1.0F - fy) * (1.0F - fy) * 0.9F > 0.42F;
            c = edge ? 0x0E3A22 : mix(0x5ABA6A, 0x1E6A3A, fy);
            c = shade(c, 1.0F - v * 0.35F);
            if (Math.abs(u - 0.5F) < 0.03F) c = (int)(v * 30.0F) % 2 == 0 ? 0xE8B830 : 0xB08420;
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = 0xC8961E;
         }
         case 40 -> {
            // Wendigo: matted dark fur in hanging streaks, a pale ribcage on the back
            float n = fbm(u * 18.0F, v * 3.0F);
            c = mix(0x4A3424, 0x1E140E, n);
            if (Math.abs(noise(u * 30.0F, v * 2.0F) - 0.5F) < 0.04F) c = 0x140C08;
            if (v > 0.18F && v < 0.55F && Math.abs(u - 0.5F) < 0.28F) {
               float row = (v - 0.18F) / 0.37F * 5.0F;
               float bend = (float)Math.abs(u - 0.5F) * 0.35F;
               if (Math.abs((row + bend) % 1.0F - 0.5F) > 0.36F && Math.abs(u - 0.5F) > 0.03F) c = 0xCFC3B4;
               if (Math.abs(u - 0.5F) < 0.03F) c = 0xB8AC9C;
            }
            if (v > 0.9F + 0.08F * hash(u * 20.0F, 1.0F)) c = 0x0E0806;
         }
         case Cosmetics.CAPE_THEME -> {
            c = mix(shade(ca, 0.95F), shade(ca, 0.12F), (float)Math.pow(v, 0.8));
            if (u < 0.05F || u > 0.95F || v > 0.96F) c = shade(ca, 1.15F);
            ca = 0xFFFFFF;
         }
         default -> {
            c = switch (pattern) {
               case 1 -> ((int)Math.floor((u + v * 0.6F) * 6.0F) & 1) == 0 ? ca : cb;
               case 2 -> Math.abs(u - 0.5F) < 0.015F ? 0xFFFFFF : u < 0.5F ? ca : cb;
               case 3 -> hash((int)(u * 40), (int)(v * 64)) > 0.96F ? 0xFFFFFF : mix(ca, cb, v);
               case 4 -> (((int)(u * 4.0F) + (int)(v * 6.0F)) & 1) == 0 ? ca : cb;
               case 5 -> Math.abs((u * 3.0F) % 1.0F - 0.5F) + Math.abs((v * 4.0F) % 1.0F - 0.5F) < 0.33F ? ca : cb;
               default -> mix(ca, cb, v);
            };
            ca = 0xFFFFFF;
         }
      }
      if (logo && style != 6) {
         float d = logoDist(u, v);
         if (d < 0.055F) c = ca;
         else if (d < 0.12F) c = mix(c, ca, (0.12F - d) / 0.065F * 0.45F);
      }
      return c;
   }

   private static NativeImage paintCape(int style, int ca, int cb, int pattern, boolean logo) {
      NativeImage img = new NativeImage(CAPE_W, CAPE_H, true);
      boolean drawLogo = style == 0 || style == Cosmetics.CAPE_THEME || style == Cosmetics.CAPE_CUSTOM && logo;
      for (int py = 0; py < CAPE_H; py++) {
         for (int px = 0; px < CAPE_W; px++) {
            float gx = (px + 0.5F) / CS, gy = (py + 0.5F) / CS;
            int argb = 0;
            if (gy >= 1 && gy < 17 && gx >= 1 && gx < 11) {
               argb = 0xFF000000 | capeColor(style, (gx - 1) / 10.0F, (gy - 1) / 16.0F, ca, cb, pattern, drawLogo);
            } else if (gy >= 1 && gy < 17 && gx >= 12 && gx < 22) {
               // Inside of the cape: same art, mirrored and darker.
               argb = 0xFF000000 | shade(capeColor(style, 1.0F - (gx - 12) / 10.0F, (gy - 1) / 16.0F, ca, cb, pattern, false), 0.55F);
            } else if (gy >= 1 && gy < 17 && (gx >= 0 && gx < 1 || gx >= 11 && gx < 12)) {
               argb = 0xFF000000 | shade(capeColor(style, 0.02F, (gy - 1) / 16.0F, ca, cb, pattern, false), 0.7F);
            } else if (gy < 1 && gx >= 1 && gx < 21) {
               argb = 0xFF000000 | shade(capeColor(style, ((gx - 1) % 10) / 10.0F, 0.0F, ca, cb, pattern, false), 0.7F);
            } else if (gx >= 22 && gx < 46 && gy < 22) {
               // Elytra uses the cape art too.
               argb = 0xFF000000 | capeColor(style, (gx - 22) / 24.0F, gy / 22.0F, ca, cb, pattern, false);
            }
            img.setColorArgb(px, py, argb);
         }
      }
      return img;
   }

   // ---- raster with supersampling (wings, halos) ----

   private interface Shader {
      /** ARGB; alpha 0 = empty. */
      int sample(float x, float y);
   }

   private static NativeImage raster(int w, int h, Shader s) {
      NativeImage img = new NativeImage(w, h, true);
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            long r = 0, g = 0, b = 0, a = 0;
            for (int sy = 0; sy < 3; sy++) {
               for (int sx = 0; sx < 3; sx++) {
                  int c = s.sample((x + (sx + 0.5F) / 3.0F) / w, (y + (sy + 0.5F) / 3.0F) / h);
                  int al = c >>> 24;
                  if (al == 0) continue;
                  r += (long)(c >> 16 & 255) * al;
                  g += (long)(c >> 8 & 255) * al;
                  b += (long)(c & 255) * al;
                  a += al;
               }
            }
            img.setColorArgb(x, y, a == 0 ? 0 : (int)(a / 9) << 24 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a));
         }
      }
      return img;
   }

   // ---- wings: x from the spine (0) to the tip (1), y from the top (0) down; the spine joint sits at (0, 0.3) ----

   /** Leading edge: rises from the shoulder to the wrist at x = 0.52, then stays level. */
   static float edgeY(float x) {
      return 0.30F - 0.22F * (float)Math.sin(Math.PI * 0.5 * Math.max(0.0F, Math.min(1.0F, (x - 0.02F) / 0.5F)));
   }

   /** Feathered wing; returns {feather index or -1 for coverts, edge distance, position along the feather, distance to the shaft} or null. */
   static float[] feather(float x, float y) {
      float[] hit = null;
      int n = 11;
      for (int k = 0; k < n; k++) {
         float f = k / (float)(n - 1);
         float bx = 0.04F + 0.48F * f, by = edgeY(bx) + 0.06F;
         double ang = Math.toRadians(8.0 + 62.0 * f);
         float len = 0.55F - 0.08F * f;
         float ex = bx + (float)Math.sin(ang) * len, ey = by + (float)Math.cos(ang) * len;
         float dx = ex - bx, dy = ey - by;
         float s = Math.max(0.0F, Math.min(1.0F, ((x - bx) * dx + (y - by) * dy) / (dx * dx + dy * dy)));
         float qx = bx + dx * s - x, qy = by + dy * s - y;
         float d = (float)Math.sqrt(qx * qx + qy * qy);
         float rad = 0.055F * (1.0F - 0.35F * s) * (s > 0.85F ? (float)Math.sqrt(Math.max(0.0F, 1.0F - (s - 0.85F) / 0.15F)) * 0.6F + 0.4F : 1.0F);
         if (d < rad) hit = new float[]{k, rad - d, s, d};
      }
      if (x >= 0.02F && x <= 0.56F) {
         float top = edgeY(x);
         float bottom = top + 0.16F - 0.05F * x + 0.012F * (float)Math.sin(x * 70.0F);
         if (y >= top && y <= bottom) hit = new float[]{-1, Math.min(y - top, bottom - y), (y - top) / (bottom - top), 0};
      }
      return hit;
   }

   private static int featherColor(int style, float[] f, float x, float y) {
      boolean covert = f[0] < 0;
      float edge = f[1], s = f[2];
      int base, line;
      switch (style) {
         case 3 -> {
            base = covert ? mix(0xFFC24A, 0xFF8A2A, s) : s < 0.5F ? mix(0xFFD54A, 0xFF7A1A, s * 2.0F) : mix(0xFF7A1A, 0xC81E1E, (s - 0.5F) * 2.0F);
            line = 0x6A0E0E;
         }
         case 4 -> {
            base = 0xFFFFFF;
            line = 0xFFFFFF;
         }
         case 7 -> {
            // Seraph: white feathers, gold along the edges and at the tips
            base = s > 0.78F ? mix(0xFFF4D8, 0xFFD24A, (s - 0.78F) / 0.22F) : covert ? mix(0xFFFFFF, 0xFFF6E2, s) : mix(0xFFFFFF, 0xF2EEE4, s);
            line = 0xD4A82A;
         }
         case 8 -> {
            // Holy Light: warm white fading to gold, bright rim
            base = mix(0xFFFBEA, 0xFFD86A, s * 0.9F);
            line = 0xFFFFFF;
         }
         case 12 -> {
            // Frost: icy white to blue, blue rim, frost sparkles
            base = covert ? mix(0xF4FCFF, 0xD6F0FF, s) : mix(0xE8F8FF, 0x7CC8F4, s);
            if (hash(x * 37.0F, y * 41.0F) > 0.94F) base = 0xFFFFFF;
            line = 0x3A8AD0;
         }
         case 13 -> {
            // Mechanical: steel plates, copper rivets, a glowing cyan core along each feather
            base = covert ? mix(0x6E7580, 0x5A606A, s) : mix(0xB4BCC8, 0x7A828E, s);
            if (!covert && Math.abs((s * 5.0F) % 1.0F - 0.5F) > 0.46F) base = 0xC87A3A;
            if (!covert && f[3] < 0.006F && s > 0.04F && s < 0.88F) return 0xFF30E0FF;
            line = 0x2E3238;
         }
         case 14 -> {
            // Galaxy: deep space with purple and blue clouds and stars
            float n = noise(x * 7.0F, y * 7.0F);
            base = mix(mix(0x120830, 0x3A1A80, s), 0x2A6CFF, Math.max(0.0F, n - 0.55F) * 2.0F);
            if (hash(x * 53.0F, y * 47.0F) > 0.965F) base = 0xFFFFFF;
            line = 0x9A6AFF;
         }
         case 16 -> {
            // Leaf: green leaves, yellow-green veins, autumn tips
            base = s > 0.82F && !covert ? mix(0x5AA83A, 0xD8A02A, (s - 0.82F) / 0.18F) : covert ? mix(0x8AD05A, 0x5AA83A, s) : mix(0x7ACB4A, 0x2E7A2A, s);
            line = 0x1E4A1A;
            if (!covert && f[3] < 0.004F && s > 0.04F && s < 0.9F) return 0xFFC8E87A;
         }
         case 20 -> {
            // Foxfire: cream feathers burning to orange and red at the tips
            base = covert ? mix(0xFFFFFF, 0xFFF0E0, s) : s < 0.55F ? mix(0xFFF6EC, 0xFFC070, s / 0.55F) : mix(0xFFC070, 0xFF5A1A, (s - 0.55F) / 0.45F);
            line = 0xC83A1A;
         }
         case 21 -> {
            // Arcane: violet fading to deep purple, gold rim, starry sparkles
            base = covert ? mix(0x7A4ACC, 0x5A30A8, s) : mix(0x8A5ADC, 0x2A1060, s);
            if (hash(x * 43.0F, y * 47.0F) > 0.95F) base = 0xFFF0C0;
            line = 0xE8B830;
         }
         case 23 -> {
            // Cyber: gunmetal blades edged in cyan light, a circuit line down each one with magenta nodes
            base = covert ? mix(0x22283A, 0x161A26, s) : mix(0x1E2432, 0x0C0E16, s);
            if (!covert && f[3] < 0.007F && s > 0.04F && s < 0.9F) return Math.abs((s * 6.0F) % 1.0F - 0.5F) > 0.42F ? 0xFFFF3AD0 : 0xFF30E0FF;
            if (covert && Math.abs((x * 40.0F) % 1.0F - 0.5F) > 0.44F) base = 0x30E0FF;
            line = 0x30E0FF;
         }
         case 24 -> {
            // Wind: airy white feathers fading to pale teal, gusts swirling through them
            base = covert ? mix(0xFFFFFF, 0xE8FAFA, s) : mix(0xF4FFFF, 0x9ADCE0, s);
            if (Math.abs(noise(x * 9.0F + y * 4.0F, y * 9.0F) - 0.5F) < 0.03F) base = 0x5AC0C8;
            line = 0x5AA8B0;
         }
         case 17 -> {
            // Rainbow: each feather its own color
            float hue = covert ? 0.0F : f[0] / 11.0F;
            base = covert ? mix(0xFFFFFF, 0xF2F2F8, s) : java.awt.Color.HSBtoRGB(hue, 0.62F, 1.0F) & 0xFFFFFF;
            line = covert ? 0xB0B0C0 : java.awt.Color.HSBtoRGB(hue, 0.75F, 0.6F) & 0xFFFFFF;
         }
         default -> {
            base = covert ? mix(0xFFFFFF, 0xEEF1FA, s) : mix(0xF6F8FF, 0xCFD6E6, s);
            line = 0x8F98AE;
         }
      }
      if (style == 4) {
         // Energy: bright rim, faint body (tinted and added on top of the world by the renderer).
         int a = edge < 0.008F ? 255 : (int)(60 + 60 * (1.0F - s));
         return a << 24 | base;
      }
      int c = base;
      if (edge < 0.006F) c = line;
      else if (!covert && f[3] < 0.004F && s > 0.04F && s < 0.9F) c = mix(base, line, 0.55F);
      else if (covert && Math.abs((s * 3.0F) % 1.0F - 0.5F) > 0.45F) c = mix(base, line, 0.3F);
      return 0xFF000000 | c;
   }

   /** Wings are pixel art at this size (nearest filtering), extruded in game by WingModel. */
   public static final int WING_RES = 32;
   private static final int[][] WING_PIXELS = new int[Cosmetics.WINGS.length][];

   private static Shader wingShader(int style) {
      if (style >= Cosmetics.WING_MORE) return (x, y) -> MoreWings.sample(style - Cosmetics.WING_MORE, x, y);
      if (style == 1 || style == 5 || style == 6 || style == 9 || style == 10 || style == 18 || style == 19 || style == Cosmetics.WING_ENDER) {
         return (x, y) -> batWing(x, y, style);
      }
      if (style == 2) return CosmeticTextures::butterflyWing;
      if (style == 11) return CosmeticTextures::fairyWing;
      if (style == 15) return CosmeticTextures::beeWing;
      return (x, y) -> {
         float[] f = feather(x, y);
         return f == null ? 0 : featherColor(style, f, x, y);
      };
   }

   /**
    * The wing's pixels (WING_RES square, ARGB): 4x4 samples of the painted design per pixel, kept where at least half
    * are covered, a darker outline on the edge pixels and a little per-pixel variation, like a Minecraft texture.
    */
   public static int[] wingPixels(int style) {
      if (WING_PIXELS[style] != null) return WING_PIXELS[style];
      int n = WING_RES;
      Shader sh = wingShader(style);
      boolean energy = style == 4;
      int[] px = new int[n * n];
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            long r = 0, g = 0, b = 0, aSum = 0;
            int cov = 0;
            for (int sy = 0; sy < 4; sy++) {
               for (int sx = 0; sx < 4; sx++) {
                  int c = sh.sample((x + (sx + 0.5F) / 4.0F) / n, (y + (sy + 0.5F) / 4.0F) / n);
                  int al = c >>> 24;
                  if (al == 0) continue;
                  cov++;
                  r += (long)(c >> 16 & 255) * al;
                  g += (long)(c >> 8 & 255) * al;
                  b += (long)(c & 255) * al;
                  aSum += al;
               }
            }
            if (cov < 8 || aSum == 0) continue;
            int rgb = (int)(r / aSum) << 16 | (int)(g / aSum) << 8 | (int)(b / aSum);
            rgb = shade(rgb, 0.94F + hash(x * 1.7F, y * 2.3F) * 0.1F);
            px[y * n + x] = energy ? 0xFF000000 | shade(0xFFFFFF, 0.35F + 0.65F * Math.min(255, aSum / cov) / 255.0F) : 0xFF000000 | rgb;
         }
      }
      if (!energy) {
         int[] out = px.clone();
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               int c = px[y * n + x];
               if (c == 0) continue;
               boolean edge = x == 0 || y == 0 || x == n - 1 || y == n - 1 || px[y * n + x - 1] == 0 || px[y * n + x + 1] == 0 || px[(y - 1) * n + x] == 0
                  || px[(y + 1) * n + x] == 0;
               // The spine (x = 0) joins the back, so no outline there; Ender and Cyber wings are edged in light
               if (edge && x > 0) {
                  out[y * n + x] = style == Cosmetics.WING_ENDER ? 0xFFFF60E8 : style == Cosmetics.WING_CYBER ? 0xFF30E0FF : 0xFF000000 | shade(c & 0xFFFFFF, 0.62F);
               }
            }
         }
         px = out;
      }
      WING_PIXELS[style] = px;
      return px;
   }

   private static NativeImage paintWing(int style) {
      int n = WING_RES;
      int[] px = wingPixels(style);
      NativeImage img = new NativeImage(n, n, true);
      for (int i = 0; i < px.length; i++) img.setColorArgb(i % n, i / n, px[i]);
      return img;
   }

   private static final float[][] BAT_TIPS = {{0.40F, 0.03F}, {0.98F, 0.14F}, {0.86F, 0.56F}, {0.60F, 0.82F}, {0.28F, 0.76F}};

   /** Bat-style wing: Demon (1), Hellfire with glowing cracks (5), tattered Shadow (6), Dragon (9), Bat (10), Bone (18: only the bones). */
   static int batWing(float x, float y, int style) {
      float rx = 0.03F, ry = 0.32F;
      // Bones from the wrist joint to each finger tip.
      float wx = 0.36F, wy = 0.14F;
      float bone = segDist(x, y, rx, ry, wx, wy);
      for (int i = 1; i < BAT_TIPS.length; i++) bone = Math.min(bone, segDist(x, y, wx, wy, BAT_TIPS[i][0], BAT_TIPS[i][1]));
      bone = Math.min(bone, segDist(x, y, wx, wy, BAT_TIPS[0][0], BAT_TIPS[0][1]));
      if (style == 18) {
         // Bone: thick white finger bones and knuckles, no membrane
         float knuckle = (x - wx) * (x - wx) + (y - wy) * (y - wy);
         if (knuckle < 0.004F) return 0xFFF2EEE2;
         return bone < 0.022F ? 0xFFF2EEE2 : bone < 0.04F ? 0xFFD0C8B2 : 0;
      }
      if (bone < 0.016F) {
         if (style == Cosmetics.WING_ENDER) return 0xFF000000 | (bone < 0.007F ? 0xFFE0FF : 0xFF60E8);
         if (style == 19) return 0xFF000000 | (bone < 0.007F ? 0x40E8F0 : 0x0A3A40);
         if (style == 9) return 0xFF000000 | (bone < 0.007F ? 0x3A6A30 : 0x16301A);
         if (style == 10) return 0xFF000000 | (bone < 0.007F ? 0x3A2A22 : 0x140C0A);
         if (style == 5) return 0xFF000000 | (bone < 0.007F ? 0x2A0A08 : 0x0A0202);
         if (style == 6) return 0xFF000000 | (bone < 0.007F ? 0x2A2236 : 0x07060C);
         return 0xFF000000 | (bone < 0.007F ? 0x4A0E16 : 0x1A0306);
      }
      // Membrane: polygon through the tips with scalloped edges pulled toward the wrist.
      float[] poly = new float[(BAT_TIPS.length * 2 + 2) * 2];
      int p = 0;
      poly[p++] = rx;
      poly[p++] = ry - 0.04F;
      for (int i = 0; i < BAT_TIPS.length; i++) {
         poly[p++] = BAT_TIPS[i][0];
         poly[p++] = BAT_TIPS[i][1];
         if (i + 1 < BAT_TIPS.length) {
            float mx = (BAT_TIPS[i][0] + BAT_TIPS[i + 1][0]) / 2.0F, my = (BAT_TIPS[i][1] + BAT_TIPS[i + 1][1]) / 2.0F;
            poly[p++] = mx + (wx - mx) * (i == 0 ? 0.05F : 0.28F);
            poly[p++] = my + (wy - my) * (i == 0 ? 0.05F : 0.28F);
         }
      }
      poly[p++] = rx;
      poly[p++] = ry + 0.16F;
      boolean in = false;
      int count = p / 2;
      for (int i = 0, j = count - 1; i < count; j = i++) {
         float xi = poly[i * 2], yi = poly[i * 2 + 1], xj = poly[j * 2], yj = poly[j * 2 + 1];
         if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
      }
      if (!in) return 0;
      float dist = (float)Math.sqrt((x - wx) * (x - wx) + (y - wy) * (y - wy));
      if (style == Cosmetics.WING_ENDER) {
         // Ender: a black-violet membrane veined with magenta light, sparks here and there
         int c = mix(0x0A0612, 0x2A1240, dist / 0.8F);
         if (Math.abs(noise(x * 13.0F, y * 13.0F) - 0.5F) < 0.03F) c = 0xC838E8;
         else if (hash(x * 67.0F, y * 61.0F) > 0.97F) c = 0xFF9AF8;
         return 0xF6000000 | c;
      }
      if (style == 19) {
         // Sculk: dark teal membrane with glowing veins and specks
         int c = mix(0x061A20, 0x0E3A44, dist / 0.8F);
         if (Math.abs(noise(x * 14.0F, y * 14.0F) - 0.5F) < 0.035F) c = 0x2AD0D8;
         else if (hash(x * 61.0F, y * 59.0F) > 0.96F) c = 0x1E7A84;
         return 0xF4000000 | c;
      }
      if (style == 9) {
         // Dragon: green membrane, lighter toward the edge, with a scale pattern
         int c = mix(0x1F5A2A, 0x7CC24E, dist / 0.8F);
         if (Math.sin(x * 70.0F) * Math.sin(y * 70.0F) > 0.55F) c = shade(c, 1.15F);
         return 0xF6000000 | c;
      }
      if (style == 10) {
         int c = mix(0x24160F, 0x5A3E2E, dist / 0.8F);
         if (Math.abs(noise(x * 16.0F, y * 16.0F) - 0.5F) < 0.03F) c = mix(c, 0x7A5640, 0.4F);
         return 0xF4000000 | c;
      }
      if (style == 5) {
         int c = mix(0x0E0303, 0x2A0606, dist / 0.8F);
         float crack = Math.abs(noise(x * 14.0F, y * 14.0F) - 0.5F);
         if (crack < 0.045F) c = mix(0xFFD24A, 0xE0400C, crack / 0.045F);
         else if (crack < 0.09F) c = mix(c, 0xB4200A, (0.09F - crack) / 0.045F * 0.6F);
         return 0xF4000000 | c;
      }
      if (style == 6) {
         // Torn holes, worse toward the edges
         if (dist > 0.3F && noise(x * 9.0F + 3.0F, y * 9.0F) > 0.78F - (dist - 0.3F) * 0.25F) return 0;
         int c = mix(0x0A0810, 0x241634, dist / 0.8F);
         if (Math.abs(noise(x * 18.0F, y * 18.0F) - 0.5F) < 0.025F) c = mix(c, 0x6A3AA0, 0.35F);
         return 0xE6000000 | c;
      }
      int c = mix(0x2A040C, 0x8A1424, dist / 0.8F);
      if (Math.abs(noise(x * 18.0F, y * 18.0F) - 0.5F) < 0.03F) c = mix(c, 0xC03040, 0.4F);
      return 0xEE000000 | c;
   }

   static float ellipse(float x, float y, float cx, float cy, float rx, float ry, double rot) {
      float dx = x - cx, dy = y - cy;
      float c = (float)Math.cos(rot), s = (float)Math.sin(rot);
      float ex = (dx * c + dy * s) / rx, ey = (-dx * s + dy * c) / ry;
      return ex * ex + ey * ey;
   }

   private static int butterflyWing(float x, float y) {
      float up = ellipse(x, y, 0.44F, 0.30F, 0.44F, 0.27F, Math.toRadians(-18));
      float low = ellipse(x, y, 0.32F, 0.68F, 0.29F, 0.22F, Math.toRadians(28));
      float e = Math.min(up, low);
      if (e > 1.0F || x < 0.015F) return 0;
      float d = (float)Math.sqrt(x * x + (y - 0.45F) * (y - 0.45F));
      int c = mix(0x3CC8FF, 0x7B3CFF, d / 0.9F);
      if (e > 0.72F) {
         c = 0x120A1E;
         // White spots along the border band.
         double ang = up < low ? Math.atan2(y - 0.30F, x - 0.44F) : Math.atan2(y - 0.68F, x - 0.32F);
         if (Math.abs(Math.sin(ang * 7.0)) > 0.92 && e > 0.8F && e < 0.93F) c = 0xFFFFFF;
      }
      float eye = (x - 0.62F) * (x - 0.62F) + (y - 0.24F) * (y - 0.24F);
      if (eye < 0.0045F) c = eye < 0.0016F ? 0x101018 : 0xFFD24A;
      if (Math.abs(up - low) < 0.05F && e < 0.72F) c = shade(c, 0.6F);
      return 0xF2000000 | c;
   }

   /** Fairy: round pastel lobes fading pink to lilac to mint, white veins and sparkles. */
   private static int fairyWing(float x, float y) {
      float up = ellipse(x, y, 0.42F, 0.30F, 0.42F, 0.25F, Math.toRadians(-24));
      float low = ellipse(x, y, 0.30F, 0.66F, 0.24F, 0.22F, Math.toRadians(32));
      float e = Math.min(up, low);
      if (e > 1.0F || x < 0.015F) return 0;
      float d = (float)Math.sqrt(x * x + (y - 0.45F) * (y - 0.45F));
      int c = d < 0.45F ? mix(0xFFB8E0, 0xC8A8FF, d / 0.45F) : mix(0xC8A8FF, 0xA8FFE0, (d - 0.45F) / 0.45F);
      if (e > 0.85F) c = 0xFFFFFF;
      double ang = up < low ? Math.atan2(y - 0.30F, x - 0.04F) : Math.atan2(y - 0.66F, x - 0.04F);
      if (Math.abs(Math.sin(ang * 9.0)) < 0.06 && e < 0.85F) c = mix(c, 0xFFFFFF, 0.7F);
      if (hash(x * 31.0F, y * 29.0F) > 0.985F) c = 0xFFFFFF;
      return 0xEE000000 | c;
   }

   /** Bee: two long see-through lobes with dark veins. */
   private static int beeWing(float x, float y) {
      float up = ellipse(x, y, 0.46F, 0.26F, 0.46F, 0.17F, Math.toRadians(-14));
      float low = ellipse(x, y, 0.32F, 0.50F, 0.30F, 0.12F, Math.toRadians(14));
      float e = Math.min(up, low);
      if (e > 1.0F || x < 0.015F) return 0;
      int c = mix(0xF0F8FF, 0xC8DCEC, x);
      if (e > 0.82F) c = 0x4A5058;
      else if (Math.abs(Math.sin((up < low ? y - 0.26F : y - 0.50F) * 40.0F + x * 6.0F)) < 0.08F || Math.abs(Math.sin(x * 26.0F)) < 0.05F) c = 0x6A7480;
      return 0xD8000000 | c;
   }

   // ---- halos: white so the renderer can tint them ----

   private static NativeImage paintHalo(int style) {
      return raster(96, 96, (x, y) -> {
         float dx = x - 0.5F, dy = y - 0.5F;
         float r = (float)Math.sqrt(dx * dx + dy * dy);
         double ang = Math.atan2(dy, dx);
         float ring;
         switch (style) {
            case 1 -> ring = Math.min(Math.abs(r - 0.40F), Math.abs(r - 0.30F) + 0.006F);
            case 2 -> {
               float spike = (float)Math.abs(((ang / (Math.PI * 2) * 14.0) % 1.0 + 1.0) % 1.0 - 0.5) * 2.0F;
               ring = Math.min(Math.abs(r - 0.36F), r > 0.36F && r < 0.36F + 0.1F * (1.0F - spike) ? 0.0F : 1.0F);
            }
            case 3 -> {
               ring = Math.abs(r - 0.37F);
               for (int k = 0; k < 8; k++) {
                  double a = k * Math.PI / 4;
                  float sx = 0.5F + (float)Math.cos(a) * 0.37F - x, sy = 0.5F + (float)Math.sin(a) * 0.37F - y;
                  float star = Math.abs(sx) * Math.abs(sy) * 900.0F + (sx * sx + sy * sy) * 60.0F;
                  if (star < 0.5F) ring = Math.min(ring, 0.0F);
               }
            }
            case 4 -> {
               // Demon: jagged spikes out and fangs in
               float out = (float)Math.abs(((ang / (Math.PI * 2) * 10.0) % 1.0 + 1.0) % 1.0 - 0.5) * 2.0F;
               float in = (float)Math.abs(((ang / (Math.PI * 2) * 10.0 + 0.5) % 1.0 + 1.0) % 1.0 - 0.5) * 2.0F;
               ring = Math.abs(r - 0.33F);
               if (r > 0.33F && r < 0.33F + 0.15F * (1.0F - out)) ring = 0.0F;
               if (r < 0.33F && r > 0.33F - 0.07F * (1.0F - in)) ring = 0.0F;
            }
            // Holo Ring: the original ring, a little bolder, with a faint inner ring
            case Cosmetics.HALO_HOLO -> ring = Math.min(Math.abs(r - 0.38F), Math.abs(r - 0.31F) + 0.014F);
            default -> ring = Math.abs(r - 0.38F);
         }
         boolean holo = style == Cosmetics.HALO_HOLO;
         float core = ring < (holo ? 0.03F : 0.022F) ? 1.0F : 0.0F;
         float glowA = (float)Math.exp(-ring * ring / (holo ? 0.0035F : 0.0025F)) * (holo ? 0.7F : 0.55F);
         int a = (int)(Math.min(1.0F, core + glowA) * 255);
         return a << 24 | (core > 0.0F ? 0xFFFFFF : 0xFFFFFF);
      });
   }
}
