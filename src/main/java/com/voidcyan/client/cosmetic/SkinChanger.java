package com.voidcyan.client.cosmetic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

/**
 * Skin Changer (Extras > Skins): wear another skin, only on your side. Pick one of the default skins, load any
 * player's skin by name, or drop PNG files into config/voidcyan/skins.
 */
public final class SkinChanger {
   public static final String[] DEFAULTS = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};

   public static boolean enabled;
   public static boolean slim;
   /** "default:steve", "user:Notch", "file:skin.png", or "" for none. */
   public static String source = "";
   /** Names loaded before, newest first. */
   public static final List<String> RECENT = new ArrayList<>();
   public static volatile String status = "";

   private static final Map<String, Identifier> USERS = new HashMap<>();
   private static final Map<String, Boolean> USER_SLIM = new HashMap<>();
   /** The PNG of each skin loaded by name, for saving it. */
   private static final Map<String, byte[]> USER_PNG = new HashMap<>();
   /** Classic or slim arms for each saved skin (skins.properties in the skins folder). */
   private static Properties meta;
   private static volatile boolean picking;
   private static final Set<String> LOADING = new HashSet<>();
   /** Names whose skin couldn't be loaded, so drawing their head doesn't ask Mojang again every frame. */
   private static final Set<String> FAILED = new HashSet<>();
   private static final Map<String, Identifier> FILES = new HashMap<>();
   private static final Map<String, Long> FILE_TIME = new HashMap<>();
   /** When each file's time was last looked at: the disk is checked for a changed file at most once a second. */
   private static final Map<String, Long> FILE_CHECKED = new HashMap<>();
   private static int counter;
   private static HttpClient http;

   private SkinChanger() {
   }

   public static Path folder() {
      return FabricLoader.getInstance().getConfigDir().resolve("voidcyan").resolve("skins");
   }

   /** The PNG files in the skins folder. */
   public static List<String> files() {
      List<String> out = new ArrayList<>();
      try {
         Files.createDirectories(folder());
         try (var s = Files.list(folder())) {
            s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png")).map(p -> p.getFileName().toString()).sorted().forEach(out::add);
         }
      } catch (Exception ignored) {
      }
      return out;
   }

   /** Your skin with the changer's in its place. */
   public static SkinTextures apply(SkinTextures orig) {
      if (!enabled || source.isEmpty() || orig == null) return orig;
      Identifier tex = texture(source);
      if (tex == null) return orig;
      AssetInfo.TextureAssetInfo body = new AssetInfo.TextureAssetInfo(tex, tex);
      return new SkinTextures(body, orig.cape(), orig.elytra(), slim ? PlayerSkinType.SLIM : PlayerSkinType.WIDE, orig.secure());
   }

   /** A source's texture, or null while it's loading (or when it couldn't be loaded). Render thread only. */
   public static Identifier texture(String src) {
      if (src.startsWith("default:")) {
         return Identifier.ofVanilla("textures/entity/player/" + (slim ? "slim" : "wide") + "/" + src.substring(8) + ".png");
      }
      if (src.startsWith("user:")) {
         String name = src.substring(5);
         Identifier id = USERS.get(name.toLowerCase());
         if (id == null) fetch(name, false);
         return id;
      }
      if (src.startsWith("file:")) return fileTexture(src.substring(5));
      return null;
   }

   /** Wear a source (and save). */
   public static void wear(String src) {
      source = src;
      enabled = true;
      if (src.startsWith("user:")) {
         Boolean s = USER_SLIM.get(src.substring(5).toLowerCase());
         if (s != null) slim = s;
      }
      if (src.startsWith("file:")) {
         String v = meta().getProperty(src.substring(5));
         if (v != null) slim = v.equals("slim");
      }
      com.voidcyan.client.VoidCyanClient.saveConfig();
   }

   /** Classic / slim arms; a saved skin remembers it. */
   public static void setSlim(boolean s) {
      slim = s;
      if (source.startsWith("file:")) setMeta(source.substring(5), s);
      com.voidcyan.client.VoidCyanClient.saveConfig();
   }

   // ---------------- saved skins ----------------

   private static Properties meta() {
      if (meta == null) {
         meta = new Properties();
         try (var in = Files.newInputStream(folder().resolve("skins.properties"))) {
            meta.load(in);
         } catch (Exception ignored) {
         }
      }
      return meta;
   }

   private static synchronized void setMeta(String file, Boolean isSlim) {
      if (isSlim == null) meta().remove(file);
      else meta().setProperty(file, isSlim ? "slim" : "classic");
      try {
         Files.createDirectories(folder());
         try (var out = Files.newOutputStream(folder().resolve("skins.properties"))) {
            meta().store(out, "VoidCyan saved skins: classic or slim arms");
         }
      } catch (Exception ignored) {
      }
   }

   /** A saved skin's name for showing (the file name without .png). */
   public static String display(String file) {
      return file.toLowerCase().endsWith(".png") ? file.substring(0, file.length() - 4) : file;
   }

   public static boolean picking() {
      return picking;
   }

   /** Slim skins leave the outer columns of the arms empty. */
   private static boolean looksSlim(NativeImage img) {
      if (img.getHeight() != 64) return false;
      for (int y = 20; y < 32; y++) for (int x = 54; x < 56; x++) if (img.getColorArgb(x, y) >>> 24 != 0) return false;
      return true;
   }

   private static String freeName(String base) {
      String clean = base.replaceAll("[^A-Za-z0-9_ .-]", "").trim();
      if (clean.isEmpty()) clean = "skin";
      String name = clean + ".png";
      for (int i = 2; Files.exists(folder().resolve(name)); i++) name = clean + " " + i + ".png";
      return name;
   }

   /** Opens a file picker; the skins you pick are copied into your saved skins (kept for good) and the first one is put on. */
   public static void upload() {
      if (picking) return;
      picking = true;
      status = "Pick skins to upload...";
      Thread t = new Thread(() -> {
         try {
            String result;
            try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
               org.lwjgl.PointerBuffer filter = stack.pointers(stack.UTF8("*.png"));
               result = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Upload Skins", "", filter, "Minecraft skins (*.png)", true);
            }
            if (result == null || result.isBlank()) {
               status = "";
               return;
            }
            Files.createDirectories(folder());
            List<String> added = new ArrayList<>();
            String bad = null;
            // Several files come back separated by |
            for (String p : result.split(java.util.regex.Pattern.quote("|"))) {
               Path path = Path.of(p);
               String base = display(path.getFileName().toString());
               byte[] data = Files.readAllBytes(path);
               boolean isSlim;
               try (NativeImage img = NativeImage.read(data)) {
                  if (img.getWidth() != 64 || img.getHeight() != 64 && img.getHeight() != 32) {
                     bad = base;
                     continue;
                  }
                  isSlim = looksSlim(img);
               }
               String name = freeName(base);
               Files.write(folder().resolve(name), data);
               setMeta(name, isSlim);
               added.add(name);
            }
            String err = bad;
            MinecraftClient.getInstance().execute(() -> {
               if (!added.isEmpty()) wear("file:" + added.get(0));
               status = added.isEmpty() ? err + " isn't a skin (needs 64x64)" : added.size() == 1 ? "Saved " + display(added.get(0)) + " to your skins"
                  : "Saved " + added.size() + " skins";
            });
         } catch (Exception e) {
            status = "Couldn't upload that file";
         } finally {
            picking = false;
         }
      }, "voidcyan-skin-upload");
      t.setDaemon(true);
      t.start();
   }

   /** The skin you have on came from a name and isn't saved yet. */
   public static boolean canSaveCurrent() {
      return enabled && source.startsWith("user:") && USER_PNG.containsKey(source.substring(5).toLowerCase())
         && !Files.exists(folder().resolve(source.substring(5) + ".png"));
   }

   /** Saves the skin you loaded by name into your saved skins, so it's there for good (even offline). */
   public static void saveCurrent() {
      if (!canSaveCurrent()) return;
      String n = source.substring(5);
      try {
         Files.createDirectories(folder());
         String name = freeName(n);
         Files.write(folder().resolve(name), USER_PNG.get(n.toLowerCase()));
         setMeta(name, slim);
         source = "file:" + name;
         com.voidcyan.client.VoidCyanClient.saveConfig();
         status = "Saved " + n + " to your skins";
      } catch (Exception e) {
         status = "Couldn't save " + n;
      }
   }

   /** Removes a saved skin for good. */
   public static void delete(String file) {
      try {
         Files.deleteIfExists(folder().resolve(file));
      } catch (Exception ignored) {
      }
      setMeta(file, null);
      Identifier id = FILES.remove(file);
      FILE_TIME.remove(file);
      FILE_CHECKED.remove(file);
      if (id != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
      if (source.equals("file:" + file)) {
         enabled = false;
         source = "";
         com.voidcyan.client.VoidCyanClient.saveConfig();
      }
      status = "Deleted " + display(file);
   }

   // ---------------- skin files ----------------

   private static Identifier fileTexture(String name) {
      Identifier known = FILES.get(name);
      long nowMs = System.currentTimeMillis();
      if (known != null && nowMs - FILE_CHECKED.getOrDefault(name, 0L) < 1000L) return known;
      FILE_CHECKED.put(name, nowMs);
      Path p = folder().resolve(name);
      long time;
      try {
         time = Files.getLastModifiedTime(p).toMillis();
      } catch (Exception e) {
         return null;
      }
      Identifier id = FILES.get(name);
      if (id != null && FILE_TIME.getOrDefault(name, 0L) == time) return id;
      try {
         NativeImage img = fix(NativeImage.read(Files.readAllBytes(p)));
         if (img == null) return null;
         id = register(img);
         FILES.put(name, id);
         FILE_TIME.put(name, time);
         return id;
      } catch (Exception e) {
         return null;
      }
   }

   private static Identifier register(NativeImage img) {
      Identifier id = Identifier.of("voidcyan", "skinchanger/" + counter++);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "VoidCyan skin", img));
      return id;
   }

   /** Old 64x32 skins get the newer layout (the left arm and leg copied from the right); other sizes are refused. */
   private static NativeImage fix(NativeImage img) {
      if (img.getWidth() == 64 && img.getHeight() == 64) return img;
      if (img.getWidth() != 64 || img.getHeight() != 32) {
         img.close();
         return null;
      }
      NativeImage out = new NativeImage(64, 64, true);
      for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) out.setColorArgb(x, y, img.getColorArgb(x, y));
      // Right leg (0,16) -> left leg (16,48); right arm (40,16) -> left arm (32,48)
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            out.setColorArgb(16 + x, 48 + y, img.getColorArgb(x, 16 + y));
            out.setColorArgb(32 + x, 48 + y, img.getColorArgb(40 + x, 16 + y));
         }
      }
      img.close();
      return out;
   }

   // ---------------- skins by player name ----------------

   public static boolean validName(String n) {
      return n != null && n.matches("[A-Za-z0-9_]{1,16}");
   }

   /** Loads a player's skin from Mojang by name; wear = put it on once it's in. */
   public static void fetch(String name, boolean wear) {
      String n = name.trim();
      if (!validName(n)) {
         if (wear) status = "That's not a Minecraft name";
         return;
      }
      String key = n.toLowerCase();
      if (USERS.containsKey(key)) {
         if (wear) {
            wear("user:" + n);
            remember(n);
            status = "Wearing " + n + "'s skin";
         }
         return;
      }
      if (wear) FAILED.remove(key);
      else if (FAILED.contains(key)) return;
      if (!LOADING.add(key)) return;
      if (wear) status = "Loading " + n + "...";
      CompletableFuture.runAsync(() -> {
         try {
            if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpResponse<String> prof = http.send(HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + n))
               .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (prof.statusCode() != 200 || prof.body().isBlank()) {
               done(key, wear ? "No player called " + n : null);
               return;
            }
            JsonObject o = JsonParser.parseString(prof.body()).getAsJsonObject();
            String uuid = o.get("id").getAsString(), real = o.get("name").getAsString();
            HttpResponse<String> sess = http.send(HttpRequest.newBuilder(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid))
               .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
            JsonObject textures = null;
            for (var e : JsonParser.parseString(sess.body()).getAsJsonObject().getAsJsonArray("properties")) {
               JsonObject prop = e.getAsJsonObject();
               if (!"textures".equals(prop.get("name").getAsString())) continue;
               String json = new String(Base64.getDecoder().decode(prop.get("value").getAsString()), StandardCharsets.UTF_8);
               textures = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");
            }
            if (textures == null || !textures.has("SKIN")) {
               done(key, wear ? real + " has no custom skin" : null);
               return;
            }
            JsonObject skin = textures.getAsJsonObject("SKIN");
            boolean isSlim = skin.has("metadata") && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
            HttpResponse<byte[]> png = http.send(HttpRequest.newBuilder(URI.create(skin.get("url").getAsString().replace("http://", "https://")))
               .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            NativeImage img = fix(NativeImage.read(new ByteArrayInputStream(png.body())));
            if (img == null) {
               done(key, wear ? "Couldn't read " + real + "'s skin" : null);
               return;
            }
            byte[] bytes = png.body();
            MinecraftClient.getInstance().execute(() -> {
               USER_PNG.put(key, bytes);
               USERS.put(key, register(img));
               USER_SLIM.put(key, isSlim);
               LOADING.remove(key);
               if (wear) {
                  wear("user:" + real);
                  remember(real);
                  status = "Wearing " + real + "'s skin";
               }
            });
         } catch (Exception e) {
            done(key, wear ? "Couldn't load " + n + " (offline?)" : null);
         }
      });
   }

   private static void done(String key, String msg) {
      MinecraftClient.getInstance().execute(() -> {
         LOADING.remove(key);
         FAILED.add(key);
         if (msg != null) status = msg;
      });
   }

   public static boolean loading(String name) {
      return LOADING.contains(name.toLowerCase());
   }

   private static void remember(String name) {
      RECENT.removeIf(r -> r.equalsIgnoreCase(name));
      RECENT.add(0, name);
      while (RECENT.size() > 8) RECENT.remove(RECENT.size() - 1);
      com.voidcyan.client.VoidCyanClient.saveConfig();
   }

   // ---------------- config ----------------

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("skinChanger", "false"));
      slim = Boolean.parseBoolean(p.getProperty("skinChangerSlim", "false"));
      source = p.getProperty("skinChangerSource", "");
      RECENT.clear();
      for (String r : p.getProperty("skinChangerRecent", "").split(",")) if (validName(r)) RECENT.add(r);
   }

   public static void save(Properties p) {
      p.setProperty("skinChanger", String.valueOf(enabled));
      p.setProperty("skinChangerSlim", String.valueOf(slim));
      p.setProperty("skinChangerSource", source);
      p.setProperty("skinChangerRecent", String.join(",", RECENT));
   }
}
