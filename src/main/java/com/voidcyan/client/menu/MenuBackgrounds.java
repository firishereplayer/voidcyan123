package com.voidcyan.client.menu;

import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.screen.AnimatedTexture;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.system.MemoryUtil;

/**
 * Backgrounds for the custom main menu: thirty bundled scenes, your own images (PNG, JPG, BMP, GIF, MP4) with a
 * slideshow, the Minecraft panorama and a gradient. Images are decoded on a background thread at a few sizes
 * (a thumbnail, a blurred copy for glass panels, and medium/full sizes for big screens) and drawn as one quad with
 * moving UVs, so motion and parallax stay smooth without any clipping.
 */
public final class MenuBackgrounds {
   public static final String[] KEYS = {"nebula", "aurora", "grid", "sea", "rift", "isles", "cavern", "city", "lake", "galaxy",
      "dunes", "tundra", "cliffs", "alley", "forest", "ember", "reef", "clouds", "orbit", "rings",
      "mirror", "blossom", "drive", "valley", "lunar", "falls", "meteor", "dawn", "lagoon", "storm"};
   public static final String[] NAMES = {"Nebula", "Aurora Peaks", "Neon Grid", "Deep Sea", "Void Rift", "Floating Isles", "Crystal Cavern",
      "Neon City", "Moonlit Lake", "Galaxy Ridge",
      "Starlit Dunes", "Frost Tundra", "Dusk Cliffs", "Rain Alley", "Firefly Woods", "Ember Peak", "Coral Reef", "Cloud Sea", "Orbit Window",
      "Ringed Giant", "Mirror Flats", "Blossom Hill", "Night Drive", "Misty Valley", "Lunar Plains", "Star Falls", "Meteor Night",
      "Skyline Dawn", "Glow Lagoon", "Storm Coast"};
   public static final int SCENES = 30, YOUR_IMAGES = 30, PANORAMA = 31, GRADIENT = 32, RANDOM = 33, CHOICES = 34;
   /** Scene count before the extra scenes; saved choices past it are moved up when an old config loads. */
   public static final int OLD_SCENES = 10;
   public static final String[] CHOICE_NAMES = choiceNames();
   /** Particle style each scene uses on Auto (index into MainMenuConfig.PARTICLES). */
   private static final int[] AUTO = {2, 5, 3, 7, 8, 4, 9, 6, 4, 3,
      3, 5, 2, 6, 4, 8, 7, 9, 2, 3,
      9, 4, 2, 4, 2, 9, 3, 2, 4, 6};
   private static final int[] SCENE_COLOR = {0xD9B8FF, 0xA8FFE6, 0xFF7AE8, 0x8FEFFF, 0xC88CFF, 0xFFE7A6, 0x9FF0FF, 0xFF8AD8, 0xFFF1BF, 0xC4D6FF,
      0xB8D8FF, 0xFFA8E8, 0xFFC2A0, 0xFF7AD8, 0xC8FF9A, 0xFFA070, 0x8FF5FF, 0xFFC4DC, 0x9FE8FF, 0xFFD8A8,
      0xD0B0FF, 0xFFB0DC, 0xFF8AC8, 0xB0C8FF, 0xA8D8FF, 0x9FF0FF, 0xC8D8FF, 0xFFC8A0, 0x7AF5FF, 0xC8C0FF};

   private static String[] choiceNames() {
      String[] out = java.util.Arrays.copyOf(NAMES, CHOICES);
      out[YOUR_IMAGES] = "Your Images";
      out[PANORAMA] = "Minecraft Panorama";
      out[GRADIENT] = "Gradient";
      out[RANDOM] = "Random Scene";
      return out;
   }
   private static final int[] BASE_COUNT = {0, 0, 110, 7, 45, 140, 170, 40, 70, 55};
   private static final String[] IMAGE_EXT = {".png", ".jpg", ".jpeg", ".bmp", ".gif", ".mp4", ".mov", ".m4v"};

   private static final int THUMB = 0, SOFT = 1, MID = 2, SHARP = 3;
   private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "voidcyan-menu-images");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   private static final class Img {
      final String source;
      final String slug;
      final int scene;
      volatile int iw = 16, ih = 9;
      final Identifier[] ids = new Identifier[4];
      final NativeImage[] pending = new NativeImage[4];
      final boolean[] busy = new boolean[4];
      final long[] used = new long[4];
      volatile boolean failed;
      AnimatedTexture anim;

      Img(String source, String slug, int scene) {
         this.source = source;
         this.slug = slug;
         this.scene = scene;
      }

      boolean animated() {
         return this.scene < 0 && AnimatedTexture.isAnimated(this.source);
      }

      boolean video() {
         return this.scene < 0 && AnimatedTexture.isVideo(this.source);
      }
   }

   /** Where the current frame's background sits, so glass panels can show the blurred copy under them. */
   public static final class View {
      public Identifier soft;
      public float u0, v0, uw, vh;
      public int W, H;
      public int sceneColor = 0xFFFFFF;
      float smX, smY;
      long lastFrame;
   }

   private static final Img[] SCENE_IMGS = new Img[SCENES];
   private static final LinkedHashMap<String, Img> USER = new LinkedHashMap<>(16, 0.75F, true);
   private static final View VIEW = new View();
   private static int userSeq;
   private static int randomScene = -1;
   private static long lastEvict;
   private static AnimatedTexture activeAnim;
   private static Img activeAnimOwner;

   // slideshow
   private static List<Path> userList = List.of();
   private static long userListTime;
   private static long shownSince;
   private static Path prevImage;
   private static long transStart;

   /** Feedback from the last upload, shown by the settings screen. */
   public static volatile String status = "";
   private static volatile boolean picking;

   private MenuBackgrounds() {
   }

   // ---- choices ----

   /** Called when the title screen opens: Random Scene picks again. */
   public static void onTitleOpened() {
      int prev = randomScene;
      do {
         randomScene = (int)(Math.random() * SCENES);
      } while (randomScene == prev && SCENES > 1);
   }

   /** The scene shown for a choice (0..29), or -1 when it isn't a scene. */
   public static int sceneOf(int choice) {
      if (choice >= 0 && choice < SCENES) return choice;
      if (choice == RANDOM) {
         if (randomScene < 0) onTitleOpened();
         return randomScene;
      }
      return -1;
   }

   private static Img scene(int i) {
      if (SCENE_IMGS[i] == null) SCENE_IMGS[i] = new Img(KEYS[i], "scene_" + KEYS[i], i);
      return SCENE_IMGS[i];
   }

   private static Img user(Path p) {
      String key = p.toAbsolutePath().toString();
      Img im = USER.get(key);
      if (im == null) {
         im = new Img(key, "user_" + userSeq++, -1);
         USER.put(key, im);
         while (USER.size() > 32) {
            Iterator<Map.Entry<String, Img>> it = USER.entrySet().iterator();
            Img old = it.next().getValue();
            it.remove();
            free(old);
         }
      }
      return im;
   }

   private static void free(Img im) {
      for (int l = 0; l < 4; l++) {
         if (im.ids[l] != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(im.ids[l]);
            im.ids[l] = null;
         }
         synchronized (im) {
            if (im.pending[l] != null) {
               im.pending[l].close();
               im.pending[l] = null;
            }
         }
      }
      if (im.anim != null) {
         im.anim.close();
         im.anim = null;
      }
      if (activeAnimOwner == im) {
         activeAnim = null;
         activeAnimOwner = null;
      }
   }

   // ---- your images ----

   public static Path folder() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan").resolve("backgrounds");
   }

   public static boolean supported(String name) {
      String l = name.toLowerCase(Locale.ROOT);
      for (String e : IMAGE_EXT) if (l.endsWith(e)) return true;
      return false;
   }

   /** Your uploaded images, sorted by name (re-read from disk at most every 1.5 seconds). */
   public static List<Path> userImages() {
      long now = Util.getMeasuringTimeMs();
      if (now - userListTime > 1500L) {
         userListTime = now;
         List<Path> out = new ArrayList<>();
         Path dir = folder();
         if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.list(dir)) {
               s.filter(p -> Files.isRegularFile(p) && supported(p.getFileName().toString())).sorted().forEach(out::add);
            } catch (IOException ignored) {
            }
         }
         userList = out;
      }
      return userList;
   }

   public static void refreshList() {
      userListTime = 0L;
   }

   private static Path currentUserImage() {
      List<Path> list = userImages();
      if (list.isEmpty()) return null;
      int idx = 0;
      for (int i = 0; i < list.size(); i++) {
         if (list.get(i).getFileName().toString().equals(MainMenuConfig.imageName)) {
            idx = i;
            break;
         }
      }
      long now = Util.getMeasuringTimeMs();
      if (shownSince == 0L) shownSince = now;
      if (MainMenuConfig.slideshow > 0 && list.size() > 1 && now - shownSince > MainMenuConfig.slideshow * 1000L) {
         int next;
         if (MainMenuConfig.shuffle) {
            next = (int)(Math.random() * (list.size() - 1));
            if (next >= idx) next++;
         } else {
            next = (idx + 1) % list.size();
         }
         Img ni = user(list.get(next));
         // wait for the next picture to be ready so the transition never shows a gap
         if (ni.animated() || get(ni, THUMB) != null || ni.failed) {
            prevImage = list.get(idx);
            transStart = now;
            shownSince = now;
            MainMenuConfig.imageName = list.get(next).getFileName().toString();
            idx = next;
         }
      }
      return list.get(idx);
   }

   /** Shows a picked image right away (no transition). */
   public static void selectImage(String name) {
      MainMenuConfig.imageName = name;
      MainMenuConfig.background = YOUR_IMAGES;
      prevImage = null;
      shownSince = Util.getMeasuringTimeMs();
   }

   /** Opens a file picker; the files you pick are copied into the backgrounds folder and shown. */
   public static void upload() {
      if (picking) return;
      picking = true;
      status = "Pick images or videos...";
      Thread t = new Thread(() -> {
         try {
            String result;
            try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
               org.lwjgl.PointerBuffer filter = stack.mallocPointer(IMAGE_EXT.length);
               for (String e : IMAGE_EXT) filter.put(stack.UTF8("*" + e));
               filter.flip();
               result = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Add Main Menu Backgrounds", "", filter,
                  "Images and videos (png, jpg, gif, mp4)", true);
            }
            if (result == null || result.isBlank()) {
               status = "";
               return;
            }
            Files.createDirectories(folder());
            List<String> added = new ArrayList<>();
            int skipped = 0;
            for (String p : result.split(java.util.regex.Pattern.quote("|"))) {
               Path src = Path.of(p);
               String name = src.getFileName().toString();
               if (!supported(name) || Files.size(src) > 300L * 1024L * 1024L) {
                  skipped++;
                  continue;
               }
               String clean = name.replaceAll("[^A-Za-z0-9 ._()-]", "_");
               int dot = clean.lastIndexOf('.');
               String base = clean.substring(0, dot), ext = clean.substring(dot);
               String out = clean;
               for (int i = 2; Files.exists(folder().resolve(out)); i++) out = base + " " + i + ext;
               Files.copy(src, folder().resolve(out));
               added.add(out);
            }
            int skip = skipped;
            MinecraftClient.getInstance().execute(() -> {
               refreshList();
               if (!added.isEmpty()) {
                  selectImage(added.get(0));
                  MainMenuConfig.save();
               }
               status = added.isEmpty() ? "That file type isn't supported" : "Added " + added.size() + (added.size() == 1 ? " background" : " backgrounds")
                  + (skip > 0 ? " (" + skip + " skipped)" : "");
            });
         } catch (Exception e) {
            status = "Couldn't add that file";
         } finally {
            picking = false;
         }
      }, "voidcyan-menu-upload");
      t.setDaemon(true);
      t.start();
   }

   public static void openFolder() {
      try {
         Files.createDirectories(folder());
         Util.getOperatingSystem().open(folder().toFile());
      } catch (IOException e) {
         status = "Couldn't open the folder";
      }
   }

   /** Removes one of your uploaded copies (the original file you picked is not touched). */
   public static void remove(Path p) {
      Img im = USER.remove(p.toAbsolutePath().toString());
      if (im != null) free(im);
      try {
         Files.deleteIfExists(p);
         status = "Removed " + p.getFileName();
      } catch (IOException e) {
         status = "Couldn't remove that file";
      }
      refreshList();
   }

   // ---- loading ----

   private static Identifier get(Img im, int level) {
      upload(im);
      long now = Util.getMeasuringTimeMs();
      im.used[level] = now;
      if (im.ids[level] == null) request(im, level);
      return im.ids[level];
   }

   private static void request(Img im, int level) {
      if (im.failed || im.video()) return;
      int job = level <= SOFT ? THUMB : level;
      if (im.busy[job]) return;
      if (job == THUMB) {
         if (im.ids[THUMB] != null && im.ids[SOFT] != null) return;
         im.busy[THUMB] = im.busy[SOFT] = true;
      } else {
         im.busy[job] = true;
      }
      POOL.submit(() -> decode(im, job));
   }

   private static void upload(Img im) {
      synchronized (im) {
         for (int l = 0; l < 4; l++) {
            NativeImage p = im.pending[l];
            if (p == null) continue;
            im.pending[l] = null;
            im.ids[l] = MenuDraw.register(im.slug + "_" + l, p);
            im.busy[l] = false;
         }
      }
   }

   private static void decode(Img im, int job) {
      try {
         BufferedImage src = read(im);
         im.iw = src.getWidth();
         im.ih = src.getHeight();
         if (job == THUMB) {
            int[] t = fit(im.iw, im.ih, 320);
            BufferedImage thumb = scale(src, t[0], t[1]);
            int[] s = fit(im.iw, im.ih, 160);
            BufferedImage soft = scale(thumb, s[0], s[1]);
            int[] px = soft.getRGB(0, 0, s[0], s[1], null, 0, s[0]);
            blur(px, s[0], s[1], 3, 3);
            NativeImage a = toNative(thumb.getRGB(0, 0, t[0], t[1], null, 0, t[0]), t[0], t[1]);
            NativeImage b = toNative(px, s[0], s[1]);
            synchronized (im) {
               im.pending[THUMB] = a;
               im.pending[SOFT] = b;
            }
         } else {
            int[] t = fit(im.iw, im.ih, job == MID ? 960 : 2560);
            BufferedImage out = t[0] == im.iw && t[1] == im.ih ? argb(src) : scale(src, t[0], t[1]);
            NativeImage a = toNative(out.getRGB(0, 0, t[0], t[1], null, 0, t[0]), t[0], t[1]);
            synchronized (im) {
               im.pending[job] = a;
            }
         }
      } catch (Throwable e) {
         im.failed = true;
         System.err.println("[VoidCyan] Could not load menu background " + im.source + ": " + e);
         MinecraftClient.getInstance().execute(() -> {
            im.busy[THUMB] = im.busy[SOFT] = im.busy[MID] = im.busy[SHARP] = false;
         });
      }
   }

   private static BufferedImage read(Img im) throws IOException {
      BufferedImage b;
      if (im.scene >= 0) {
         try (InputStream in = MenuBackgrounds.class.getResourceAsStream("/assets/voidcyan/textures/menu/" + KEYS[im.scene] + ".jpg")) {
            if (in == null) throw new IOException("missing scene " + KEYS[im.scene]);
            b = ImageIO.read(in);
         }
      } else {
         b = ImageIO.read(new File(im.source));
      }
      if (b == null) throw new IOException("unsupported image");
      return b;
   }

   private static int[] fit(int w, int h, int max) {
      float s = Math.min(1.0F, max / (float)Math.max(w, h));
      return new int[]{Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s))};
   }

   private static BufferedImage argb(BufferedImage src) {
      if (src.getType() == BufferedImage.TYPE_INT_ARGB) return src;
      return draw(src, src.getWidth(), src.getHeight());
   }

   /** Downscales in halving steps first so small sizes stay smooth instead of grainy. */
   private static BufferedImage scale(BufferedImage src, int w, int h) {
      BufferedImage cur = src;
      int cw = src.getWidth(), ch = src.getHeight();
      while (cw / 2 >= w && ch / 2 >= h) {
         cw /= 2;
         ch /= 2;
         cur = draw(cur, cw, ch);
      }
      return draw(cur, w, h);
   }

   private static BufferedImage draw(BufferedImage src, int w, int h) {
      BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.drawImage(src, 0, 0, w, h, null);
      g.dispose();
      return out;
   }

   private static void blur(int[] px, int w, int h, int r, int passes) {
      int[] tmp = new int[px.length];
      for (int p = 0; p < passes; p++) {
         blurPass(px, tmp, w, h, r, true);
         blurPass(tmp, px, w, h, r, false);
      }
   }

   private static void blurPass(int[] in, int[] out, int w, int h, int r, boolean horiz) {
      int len = horiz ? w : h, lines = horiz ? h : w, div = 2 * r + 1;
      for (int line = 0; line < lines; line++) {
         int sa = 0, sr = 0, sg = 0, sb = 0;
         for (int i = -r; i <= r; i++) {
            int c = in[idx(line, Math.max(0, Math.min(len - 1, i)), w, horiz)];
            sa += c >>> 24;
            sr += c >> 16 & 0xFF;
            sg += c >> 8 & 0xFF;
            sb += c & 0xFF;
         }
         for (int i = 0; i < len; i++) {
            out[idx(line, i, w, horiz)] = sa / div << 24 | sr / div << 16 | sg / div << 8 | sb / div;
            int co = in[idx(line, Math.max(0, i - r), w, horiz)], ci = in[idx(line, Math.min(len - 1, i + r + 1), w, horiz)];
            sa += (ci >>> 24) - (co >>> 24);
            sr += (ci >> 16 & 0xFF) - (co >> 16 & 0xFF);
            sg += (ci >> 8 & 0xFF) - (co >> 8 & 0xFF);
            sb += (ci & 0xFF) - (co & 0xFF);
         }
      }
   }

   private static int idx(int line, int i, int w, boolean horiz) {
      return horiz ? line * w + i : i * w + line;
   }

   private static NativeImage toNative(int[] argb, int w, int h) {
      for (int i = 0; i < argb.length; i++) {
         int c = argb[i];
         argb[i] = c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
      }
      NativeImage img = new NativeImage(Format.RGBA, w, h, false);
      MemoryUtil.memIntBuffer(img.imageId(), w * h).put(argb);
      return img;
   }

   /** Frees the big copies nobody has drawn for a while. */
   private static void evict(long now) {
      if (now - lastEvict < 2000L) return;
      lastEvict = now;
      for (Img im : SCENE_IMGS) if (im != null) evictBig(im, now);
      for (Img im : USER.values()) evictBig(im, now);
      if (activeAnim != null && activeAnimOwner != null && now - activeAnimOwner.used[SHARP] > 8000L) {
         activeAnim.close();
         activeAnimOwner.anim = null;
         activeAnim = null;
         activeAnimOwner = null;
      }
   }

   private static void evictBig(Img im, long now) {
      for (int l = MID; l <= SHARP; l++) {
         if (im.ids[l] != null && now - im.used[l] > 20000L) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(im.ids[l]);
            im.ids[l] = null;
         }
      }
   }

   /** The sharpest copy that's ready for a view W pixels wide (asks for a better one in the background). */
   private static Identifier best(Img im, int W) {
      Identifier thumb = get(im, THUMB);
      get(im, SOFT);
      if (W <= 420) return thumb;
      if (W <= 1100) {
         Identifier mid = get(im, MID);
         if (mid != null) return mid;
         return im.ids[SHARP] != null ? im.ids[SHARP] : thumb;
      }
      Identifier sharp = get(im, SHARP);
      if (sharp != null) return sharp;
      return im.ids[MID] != null ? im.ids[MID] : thumb;
   }

   // ---- drawing ----

   private static float hash(int i, int salt) {
      int x = i * 374761393 + salt * 668265263;
      x = (x ^ x >>> 13) * 1274126177;
      x ^= x >>> 16;
      return (x & 0xFFFFFF) / 16777216.0F;
   }

   private static float sin(float a) {
      return (float)Math.sin(a);
   }

   private static float frac(float f) {
      return f - (float)Math.floor(f);
   }

   /** Seconds for animations, shared by the real menu and every preview so they move together. */
   public static float time() {
      return (Util.getMeasuringTimeMs() % 3_600_000L) / 1000.0F;
   }

   /**
    * Draws the chosen background over 0..W x 0..H (the matrix is already in screen pixels; previews scissor
    * themselves). mx/my are the mouse in the same space, or negative when it isn't over the view.
    */
   public static View render(DrawContext ctx, int W, int H, float mx, float my, boolean full) {
      return render(ctx, VIEW, W, H, mx, my, full);
   }

   /** Same, into a View of the caller's own (a preview keeps its own mouse smoothing). */
   public static View render(DrawContext ctx, View v, int W, int H, float mx, float my, boolean full) {
      MainMenuConfig.ensureLoaded();
      long now = Util.getMeasuringTimeMs();
      evict(now);
      float dt = v.lastFrame == 0L ? 0.016F : Math.min(0.1F, (now - v.lastFrame) / 1000.0F);
      v.lastFrame = now;
      float t = time();
      boolean in = mx >= 0.0F && my >= 0.0F && mx <= W && my <= H;
      float tx = in ? -(mx / W * 2.0F - 1.0F) : 0.0F, ty = in ? -(my / H * 2.0F - 1.0F) : 0.0F;
      float lerp = 1.0F - (float)Math.exp(-dt * 3.5F);
      v.smX += (tx - v.smX) * lerp;
      v.smY += (ty - v.smY) * lerp;

      v.W = W;
      v.H = H;
      v.soft = null;
      int accent = MainMenuConfig.accent();
      v.sceneColor = accent & 0xFFFFFF;
      ctx.fill(0, 0, W, H, 0xFF05060A);

      int choice = MainMenuConfig.background;
      int scene = sceneOf(choice);
      if (scene >= 0) {
         v.sceneColor = SCENE_COLOR[scene];
         if (!drawImage(ctx, v, scene(scene), W, H, t, 1.0F, 1.0F, 0, W, 0)) gradient(ctx, W, H, t, 0xFF0B0820, 0xFF00303A, false);
      } else if (choice == YOUR_IMAGES) {
         Path cur = currentUserImage();
         if (cur == null) {
            gradient(ctx, W, H, t, 0xFF000000 | MainMenuConfig.gradTop, 0xFF000000 | MainMenuConfig.gradBottom, MainMenuConfig.gradAnimate);
         } else {
            drawUser(ctx, v, cur, W, H, t);
         }
      } else if (choice == PANORAMA) {
         if (full) {
            MinecraftClient.getInstance().gameRenderer.getRotatingPanoramaRenderer().render(ctx, W, H, true);
         } else {
            panoramaStandIn(ctx, W, H, t);
         }
      } else {
         gradient(ctx, W, H, t, 0xFF000000 | MainMenuConfig.gradTop, 0xFF000000 | MainMenuConfig.gradBottom, MainMenuConfig.gradAnimate);
      }

      if (MainMenuConfig.tintStrength > 0) ctx.fill(0, 0, W, H, MenuDraw.rgba(MainMenuConfig.tintColor, MainMenuConfig.tintStrength / 100.0F * 0.6F));
      int b = MainMenuConfig.brightness;
      if (b < 100) ctx.fill(0, 0, W, H, MenuDraw.rgba(0, (100 - b) / 100.0F * 0.92F));
      else if (b > 100) ctx.fill(0, 0, W, H, MenuDraw.rgba(0xFFFFFF, (b - 100) / 100.0F * 0.35F));
      if (MainMenuConfig.vignette > 0) MenuDraw.quad(ctx, MenuDraw.vignette(), 0, 0, W, H, 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.rgba(0, MainMenuConfig.vignette / 100.0F));

      particles(ctx, v, W, H, t, mx, my, scene, choice);
      return v;
   }

   private static void drawUser(DrawContext ctx, View v, Path cur, int W, int H, float t) {
      Img im = user(cur);
      long now = Util.getMeasuringTimeMs();
      float dur = 900.0F * 100.0F / Math.max(20, MainMenuConfig.animSpeed);
      float p = prevImage == null || prevImage.equals(cur) ? 1.0F : MenuDraw.clamp01((now - transStart) / dur);
      if (p >= 1.0F) prevImage = null;
      if (p >= 1.0F || MainMenuConfig.transition == 3) {
         drawImage(ctx, v, im, W, H, t, 1.0F, 1.0F, 0, W, 0);
         return;
      }
      Img old = user(prevImage);
      float e = p * p * (3.0F - 2.0F * p);
      switch (MainMenuConfig.transition) {
         case 1 -> {
            int s = Math.round(W * (1.0F - e));
            if (s > 0) drawImage(ctx, v, old, W, H, t, 1.0F, 1.0F, 0, s, W - s);
            drawImage(ctx, v, im, W, H, t, 1.0F, 1.0F, s, W, -s);
         }
         case 2 -> {
            drawImage(ctx, v, old, W, H, t, 1.0F, 1.0F, 0, W, 0);
            drawImage(ctx, v, im, W, H, t, e, 1.0F + 0.15F * (1.0F - e), 0, W, 0);
         }
         default -> {
            drawImage(ctx, v, old, W, H, t, 1.0F, 1.0F, 0, W, 0);
            drawImage(ctx, v, im, W, H, t, e, 1.0F, 0, W, 0);
         }
      }
   }

   /**
    * Draws one image cover-fit with motion and parallax. Only the columns x0..x1 are drawn, showing the picture as if
    * it were moved right by shift pixels (used by the Slide transition). Returns false while nothing is loaded yet.
    */
   private static boolean drawImage(DrawContext ctx, View v, Img im, int W, int H, float t, float alpha, float zoomMul, int x0, int x1, int shift) {
      Identifier tex;
      int iw, ih;
      if (im.animated() && !im.failed || im.video()) {
         if (im.anim == null) {
            if (activeAnim != null && activeAnimOwner != im) {
               activeAnim.close();
               if (activeAnimOwner != null) activeAnimOwner.anim = null;
            }
            im.anim = new AnimatedTexture(im.source, "voidcyan", "menu/anim_" + im.slug);
            activeAnim = im.anim;
            activeAnimOwner = im;
         }
         im.used[SHARP] = Util.getMeasuringTimeMs();
         tex = im.anim.updateAndGetId();
         iw = im.anim.width();
         ih = im.anim.height();
         if (tex == null || iw <= 0) {
            tex = im.video() ? null : get(im, THUMB);
            iw = im.iw;
            ih = im.ih;
         }
         if (!im.video()) get(im, SOFT);
      } else {
         tex = best(im, W);
         iw = im.iw;
         ih = im.ih;
      }
      if (tex == null) return false;

      float ia = iw / (float)ih, sa = W / (float)H;
      float uw = 1.0F, vh = 1.0F;
      if (sa > ia) vh = ia / sa;
      else uw = sa / ia;
      float sp = MainMenuConfig.motionSpeed / 100.0F, tt = t * sp;
      float zm = 1.0F, px = 0.0F, py = 0.0F;
      switch (MainMenuConfig.motion) {
         case 1 -> {
            zm = 1.12F;
            px = sin(tt * 0.11F);
            py = sin(tt * 0.083F + 1.3F) * 0.8F;
         }
         case 2 -> {
            zm = 1.05F + 0.13F * (0.5F - 0.5F * (float)Math.cos(tt * 0.22F));
            px = sin(tt * 0.05F) * 0.3F;
         }
         case 3 -> {
            zm = 1.2F;
            px = sin(tt * 0.045F);
         }
         case 4 -> {
            zm = 1.08F;
            px = sin(tt * 0.33F) * 0.55F;
            py = sin(tt * 0.47F) * 0.35F;
         }
         default -> {
         }
      }
      float zp = 1.0F + 0.07F * MainMenuConfig.parallax / 100.0F;
      float z = zm * zp * zoomMul;
      float q = z > 1.0001F ? (zp - 1.0F) / (zm * zp - 1.0F + 1.0E-4F) : 0.0F;
      q = MenuDraw.clamp01(q);
      float fx = Math.max(-1.0F, Math.min(1.0F, px * (1.0F - q) + v.smX * q));
      float fy = Math.max(-1.0F, Math.min(1.0F, py * (1.0F - q) + v.smY * q));
      uw /= z;
      vh /= z;
      float cx = 0.5F + fx * (1.0F - uw) / 2.0F, cy = 0.5F + fy * (1.0F - vh) / 2.0F;
      float u0 = cx - uw / 2.0F, v0 = cy - vh / 2.0F;

      // columns x0..x1 of the screen show picture columns (x0 - shift)..(x1 - shift)
      float ua = u0 + (x0 - shift) / (float)W * uw, ub = u0 + (x1 - shift) / (float)W * uw;
      int b = Math.max(0, Math.min(100, MainMenuConfig.brightness));
      int color = MenuDraw.rgba(0xFFFFFF, alpha);
      MenuDraw.quad(ctx, tex, x0, 0, x1 - x0, H, ua, v0, ub, v0 + vh, color);
      Identifier soft = im.video() ? null : im.ids[SOFT];
      float blur = MainMenuConfig.blur / 100.0F;
      if (blur > 0.0F && soft != null) MenuDraw.quad(ctx, soft, x0, 0, x1 - x0, H, ua, v0, ub, v0 + vh, MenuDraw.rgba(0xFFFFFF, alpha * blur));
      if (alpha >= 0.5F && x1 - x0 >= W / 2) {
         v.soft = soft;
         v.u0 = u0 - shift / (float)W * uw;
         v.v0 = v0;
         v.uw = uw;
         v.vh = vh;
      }
      return true;
   }

   private static void gradient(DrawContext ctx, int W, int H, float t, int top, int bottom, boolean animate) {
      ctx.fillGradient(0, 0, W, H, top, bottom);
      if (!animate) return;
      Identifier g = CosmeticTextures.glow();
      int accent = MainMenuConfig.accent() & 0xFFFFFF;
      float s = Math.max(W, H) * 1.1F;
      float ax = W * (0.28F + 0.16F * sin(t * 0.13F)), ay = H * (0.32F + 0.14F * sin(t * 0.17F + 1.0F));
      float bx = W * (0.72F + 0.16F * sin(t * 0.11F + 2.0F)), by = H * (0.7F + 0.12F * sin(t * 0.15F + 4.0F));
      MenuDraw.quad(ctx, g, Math.round(ax - s / 2), Math.round(ay - s / 2), Math.round(s), Math.round(s), 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.rgba(accent, 0.22F));
      MenuDraw.quad(ctx, g, Math.round(bx - s / 2), Math.round(by - s / 2), Math.round(s), Math.round(s), 0.0F, 0.0F, 1.0F, 1.0F,
         MenuDraw.rgba(MenuDraw.lerp(0xFF000000 | top, 0xFFFFFFFF, 0.35F), 0.18F));
   }

   /** What the panorama choice looks like in small previews (the real panorama can only fill the whole screen). */
   private static void panoramaStandIn(DrawContext ctx, int W, int H, float t) {
      ctx.fillGradient(0, 0, W, H, 0xFF6FA8DC, 0xFFC9E3F5);
      int ground = Math.round(H * 0.66F);
      int bw = Math.max(2, W / 24);
      for (int x = 0, i = 0; x < W; x += bw, i++) {
         int hh = Math.round(H * (0.05F + 0.06F * hash(i, 7) + 0.03F * sin(i * 0.7F)));
         ctx.fill(x, ground - hh, Math.min(W, x + bw), ground, 0xFF5E9E4A);
         ctx.fill(x, ground - hh, Math.min(W, x + bw), ground - hh + Math.max(1, bw / 4), 0xFF79C25E);
      }
      ctx.fill(0, ground, W, H, 0xFF7A5634);
      int cloud = Math.round(frac(t * 0.01F) * (W + W / 3)) - W / 6;
      ctx.fill(cloud, H / 6, cloud + W / 6, H / 6 + Math.max(2, H / 30), 0xD0FFFFFF);
      ctx.fill(cloud + W / 3, H / 4, cloud + W / 3 + W / 8, H / 4 + Math.max(2, H / 34), 0xC0FFFFFF);
   }

   /** Glass panel: the blurred background under it (when there is one) and a see-through fill. */
   public static void glass(DrawContext ctx, View v, int x0, int y0, int x1, int y1, float r, int fill) {
      glass(ctx, v, x0, y0, x1, y1, r, fill, 1.0F);
   }

   /** glass() with the blurred backdrop faded to alpha (for intro animations). */
   public static void glass(DrawContext ctx, View v, int x0, int y0, int x1, int y1, float r, int fill, float alpha) {
      int w = x1 - x0, h = y1 - y0;
      int tint = MenuDraw.rgba(0xFFFFFF, alpha);
      if (w <= 0 || h <= 0) return;
      if (v != null && v.soft != null && MainMenuConfig.glassBlur && v.W > 0 && v.H > 0) {
         float rr = Math.max(0.0F, Math.min(r, Math.min(w, h) / 2.0F));
         int cr = (int)Math.ceil(rr);
         for (int i = 0; i < cr; i++) {
            int top = y0 + i, bot = y1 - 1 - i;
            if (top > bot) break;
            int in = Math.round(MenuDraw.inset(rr, i));
            softStrip(ctx, v, x0 + in, top, x1 - in, top + 1, tint);
            if (bot != top) softStrip(ctx, v, x0 + in, bot, x1 - in, bot + 1, tint);
         }
         if (y1 - cr > y0 + cr) softStrip(ctx, v, x0, y0 + cr, x1, y1 - cr, tint);
      }
      MenuDraw.rrect(ctx, x0, y0, x1, y1, r, fill);
   }

   private static void softStrip(DrawContext ctx, View v, int x0, int y0, int x1, int y1, int tint) {
      if (x1 <= x0 || y1 <= y0) return;
      float ua = v.u0 + x0 / (float)v.W * v.uw, ub = v.u0 + x1 / (float)v.W * v.uw;
      float va = v.v0 + y0 / (float)v.H * v.vh, vb = v.v0 + y1 / (float)v.H * v.vh;
      MenuDraw.quad(ctx, v.soft, x0, y0, x1 - x0, y1 - y0, ua, va, ub, vb, tint);
   }

   // ---- particles ----

   private static int autoStyle(int choice, int scene) {
      if (scene >= 0) return AUTO[scene];
      return choice == GRADIENT ? 2 : 1;
   }

   private static void particles(DrawContext ctx, View v, int W, int H, float t, float mx, float my, int scene, int choice) {
      int style = MainMenuConfig.particles;
      if (style == 0) style = autoStyle(choice, scene);
      if (style <= 1 || style >= BASE_COUNT.length) return;
      int n = Math.round(BASE_COUNT[style] * MainMenuConfig.particleAmount / 100.0F);
      if (n <= 0) return;
      float k = Math.min(W / 640.0F, H / 360.0F);
      float sz = MainMenuConfig.particleSize / 100.0F * k;
      float tt = t * MainMenuConfig.particleSpeed / 100.0F;
      int rgb = switch (MainMenuConfig.particleColorMode) {
         case 1 -> MainMenuConfig.accent() & 0xFFFFFF;
         case 2 -> MainMenuConfig.particleColor & 0xFFFFFF;
         default -> v.sceneColor;
      };
      boolean push = MainMenuConfig.particleMouse && mx >= 0.0F && my >= 0.0F && mx <= W && my <= H;
      float R = 80.0F * k, P = 26.0F * k;
      Identifier glow = CosmeticTextures.glow();
      var m = ctx.getMatrices();
      final float TAU = 6.2831855F;
      for (int i = 0; i < n; i++) {
         float h1 = hash(i, 1), h2 = hash(i, 2), h3 = hash(i, 3), h4 = hash(i, 4), h5 = hash(i, 5), h6 = hash(i, 6), h7 = hash(i, 7), h8 = hash(i, 8);
         float x, y, d, a;
         int c;
         switch (style) {
            case 2 -> { // twinkling stars
               x = h1 * W;
               y = (float)Math.pow(h2, 1.3) * H;
               float base = 0.6F + h3 * 1.2F;
               float tw = 0.5F + 0.5F * sin(tt * (0.7F + h4 * 2.2F) + h5 * TAU);
               a = 0.15F + 0.85F * tw * tw;
               d = Math.max(3.0F, base * 6.0F * sz);
               c = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.35F);
               if (base > 1.55F) {
                  float s = d * 2.2F;
                  float[] pp = pushed(x, y, push, mx, my, R, P);
                  MenuDraw.quad(ctx, MenuDraw.star(), Math.round(pp[0] - s / 2), Math.round(pp[1] - s / 2), Math.round(s), Math.round(s), 0.0F, 0.0F, 1.0F, 1.0F,
                     MenuDraw.alpha(c, a * 0.55F));
               }
            }
            case 3 -> { // shooting stars
               float per = 5.0F + h1 * 9.0F, dur = 1.0F + h3 * 0.6F;
               float local = (tt + h2 * per) % per;
               if (local > dur) continue;
               float p = local / dur, fade = sin(p * (float)Math.PI);
               float ang = (float)Math.toRadians(140.0F + h4 * 22.0F);
               float dx = (float)Math.cos(ang), dy = (float)Math.sin(ang);
               float travel = W * 0.38F * (0.8F + h7 * 0.4F);
               float hx = (0.35F + h5 * 0.75F) * W + dx * travel * p, hy = h6 * 0.42F * H + dy * travel * p;
               float len = (50.0F + h8 * 50.0F) * k * MainMenuConfig.particleSize / 100.0F * (0.4F + 0.6F * fade);
               float th = Math.max(1.5F, 2.4F * sz);
               int sc = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.4F);
               m.pushMatrix();
               m.translate(hx, hy);
               m.rotate(ang);
               m.scale(len / 64.0F, th / 8.0F);
               MenuDraw.quad(ctx, MenuDraw.streak(), -64, -4, 64, 8, 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(sc, fade));
               m.popMatrix();
               float g = 8.0F * sz;
               MenuDraw.quad(ctx, glow, Math.round(hx - g / 2), Math.round(hy - g / 2), Math.round(g), Math.round(g), 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(sc, fade));
               continue;
            }
            case 4 -> { // fireflies
               x = (h1 + 0.05F * sin(tt * (0.23F + h3 * 0.3F) + h4 * TAU)) * W;
               y = (0.3F + h2 * 0.7F + 0.04F * (float)Math.cos(tt * (0.19F + h5 * 0.3F) + h6 * TAU)) * H;
               float pulse = Math.max(0.0F, sin(tt * (0.5F + h7 * 0.9F) + h8 * TAU));
               a = 0.12F + 0.88F * pulse * pulse;
               d = (5.0F + hash(i, 9) * 4.0F) * sz;
               c = 0xFF000000 | rgb;
               float[] pp = pushed(x, y, push, mx, my, R, P);
               float halo = d * 3.0F;
               MenuDraw.quad(ctx, glow, Math.round(pp[0] - halo / 2), Math.round(pp[1] - halo / 2), Math.round(halo), Math.round(halo), 0.0F, 0.0F, 1.0F, 1.0F,
                  MenuDraw.alpha(c, a * 0.3F));
            }
            case 5 -> { // snow
               float vy = 0.025F + h3 * 0.045F;
               y = ((h2 + tt * vy) % 1.1F - 0.05F) * H;
               x = frac(h1 + 0.025F * sin(tt * (0.4F + h4 * 0.6F) + h5 * TAU) + tt * 0.004F) * W;
               d = Math.max(2.0F, (2.0F + h6 * 3.5F) * sz * 1.4F);
               a = 0.4F + 0.5F * h7;
               c = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.2F);
            }
            case 6 -> { // rain
               float vy = 0.9F + h3 * 0.7F;
               float yn = (h2 + tt * vy) % 1.25F - 0.15F;
               float rx = frac(h1 + yn * 0.08F) * W, ry = yn * H;
               float len = (14.0F + h4 * 14.0F) * sz, th = Math.max(1.0F, 1.3F * sz);
               int rc = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.5F);
               m.pushMatrix();
               m.translate(rx, ry);
               m.rotate(1.49F);
               m.scale(len / 64.0F, th / 8.0F);
               MenuDraw.quad(ctx, MenuDraw.streak(), -64, -4, 64, 8, 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(rc, 0.25F + 0.3F * h5));
               m.popMatrix();
               continue;
            }
            case 7 -> { // bubbles
               float vy = 0.035F + h3 * 0.05F;
               y = (1.1F - (h2 + tt * vy) % 1.25F) * H;
               x = (h1 + 0.02F * sin(tt * (0.8F + h4) + h5 * TAU)) * W;
               d = (6.0F + h6 * 14.0F) * sz;
               a = 0.35F + 0.35F * h7;
               c = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.5F);
               float[] pp = pushed(x, y, push, mx, my, R, P);
               MenuDraw.quad(ctx, MenuDraw.bubble(), Math.round(pp[0] - d / 2), Math.round(pp[1] - d / 2), Math.round(d), Math.round(d), 0.0F, 0.0F, 1.0F, 1.0F,
                  MenuDraw.alpha(c, a));
               continue;
            }
            case 8 -> { // embers
               float vy = 0.04F + h3 * 0.07F;
               float life = (h2 + tt * vy) % 1.15F;
               y = (1.05F - life) * H;
               x = (h1 + 0.03F * sin(tt * (0.6F + h4) + h5 * TAU) + life * 0.05F * (h6 - 0.5F)) * W;
               float flick = 0.45F + 0.55F * Math.abs(sin(tt * (2.5F + h7 * 4.0F) + h8 * TAU));
               a = flick * MenuDraw.clamp01(life * 4.0F) * MenuDraw.clamp01((1.15F - life) * 2.5F);
               d = (3.0F + hash(i, 9) * 4.0F) * sz * 1.6F;
               c = MainMenuConfig.particleColorMode == 0 ? MenuDraw.lerp(0xFF000000 | rgb, 0xFFFF9A3C, 0.6F) : 0xFF000000 | rgb;
            }
            default -> { // sparkles
               float per = 2.2F + h3 * 3.0F;
               float local = (tt + h4 * per) % per / per;
               float sc = sin(local * (float)Math.PI);
               sc *= sc;
               x = h1 * W;
               y = h2 * H;
               float s = (10.0F + h5 * 16.0F) * sz * sc;
               if (s < 1.0F) continue;
               float[] pp = pushed(x, y, push, mx, my, R, P);
               int kc = MenuDraw.lerp(0xFFFFFFFF, 0xFF000000 | rgb, 0.5F);
               m.pushMatrix();
               m.translate(pp[0], pp[1]);
               m.rotate(tt * 0.6F * (h6 - 0.5F));
               m.scale(s / 48.0F, s / 48.0F);
               MenuDraw.quad(ctx, MenuDraw.star(), -24, -24, 48, 48, 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(kc, sc * 0.9F));
               m.popMatrix();
               continue;
            }
         }
         float[] pp = pushed(x, y, push, mx, my, R, P);
         MenuDraw.quad(ctx, glow, Math.round(pp[0] - d / 2), Math.round(pp[1] - d / 2), Math.round(d), Math.round(d), 0.0F, 0.0F, 1.0F, 1.0F, MenuDraw.alpha(c, a));
      }
   }

   private static final float[] PUSH = new float[2];

   /** Moves a particle away from the mouse when it's close. */
   private static float[] pushed(float x, float y, boolean push, float mx, float my, float R, float P) {
      PUSH[0] = x;
      PUSH[1] = y;
      if (!push) return PUSH;
      float dx = x - mx, dy = y - my;
      float dist = (float)Math.sqrt(dx * dx + dy * dy);
      if (dist < R && dist > 0.01F) {
         float f = 1.0F - dist / R;
         f = f * f * P;
         PUSH[0] = x + dx / dist * f;
         PUSH[1] = y + dy / dist * f;
      }
      return PUSH;
   }

   // ---- thumbnails for pickers ----

   /** Draws a still, cover-fit thumbnail of a background choice in whatever space the matrix is in. */
   public static void drawChoiceThumb(DrawContext ctx, int choice, int x, int y, int w, int h) {
      if (w <= 0 || h <= 0) return;
      int scene = choice == RANDOM ? (int)(Util.getMeasuringTimeMs() / 1400L % SCENES) : sceneOf(choice);
      if (scene >= 0) {
         Img im = scene(scene);
         Identifier id = get(im, THUMB);
         get(im, SOFT);
         if (id == null) {
            ctx.fillGradient(x, y, x + w, y + h, 0xFF141024, 0xFF0A1A22);
            return;
         }
         cover(ctx, id, im.iw, im.ih, x, y, w, h, choice == RANDOM ? 0xFFB0B0B0 : 0xFFFFFFFF);
      } else if (choice == YOUR_IMAGES) {
         List<Path> l = userImages();
         Path p = null;
         for (Path q : l) if (q.getFileName().toString().equals(MainMenuConfig.imageName)) p = q;
         if (p == null && !l.isEmpty()) p = l.get(0);
         if (p == null || !drawUserThumb(ctx, p, x, y, w, h)) ctx.fillGradient(x, y, x + w, y + h, 0xFF1A1A24, 0xFF101018);
      } else if (choice == PANORAMA) {
         var m = ctx.getMatrices();
         m.pushMatrix();
         m.translate(x, y);
         panoramaStandIn(ctx, w, h, time());
         m.popMatrix();
      } else {
         ctx.fillGradient(x, y, x + w, y + h, 0xFF000000 | MainMenuConfig.gradTop, 0xFF000000 | MainMenuConfig.gradBottom);
      }
   }

   /** Thumbnail of one of your images; false while it isn't ready (or for videos, which have no still). */
   public static boolean drawUserThumb(DrawContext ctx, Path p, int x, int y, int w, int h) {
      Img im = user(p);
      if (im.video() || im.failed) return false;
      Identifier id = get(im, THUMB);
      if (id == null) return false;
      cover(ctx, id, im.iw, im.ih, x, y, w, h, 0xFFFFFFFF);
      return true;
   }

   public static boolean isVideo(Path p) {
      return AnimatedTexture.isVideo(p.getFileName().toString());
   }

   private static void cover(DrawContext ctx, Identifier id, int iw, int ih, int x, int y, int w, int h, int argb) {
      float ia = iw / (float)ih, sa = w / (float)h;
      float uw = 1.0F, vh = 1.0F;
      if (sa > ia) vh = ia / sa;
      else uw = sa / ia;
      float u0 = 0.5F - uw / 2.0F, v0 = 0.5F - vh / 2.0F;
      MenuDraw.quad(ctx, id, x, y, w, h, u0, v0, u0 + uw, v0 + vh, argb);
   }

   /** The color particles use for a scene on "Scene" color mode. */
   public static int sceneColor(int scene) {
      return scene >= 0 && scene < SCENES ? SCENE_COLOR[scene] : MainMenuConfig.accent() & 0xFFFFFF;
   }

   /** Name of the particle style Auto picks for the current background. */
   public static String autoParticleName() {
      int choice = MainMenuConfig.background;
      return MainMenuConfig.PARTICLES[autoStyle(choice, sceneOf(choice))];
   }
}
