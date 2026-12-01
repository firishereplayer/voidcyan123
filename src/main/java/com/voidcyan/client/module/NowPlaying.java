package com.voidcyan.client.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.EditHudScreen;
import com.voidcyan.client.screen.GuiStyle;
import com.voidcyan.client.screen.Round;
import com.voidcyan.client.screen.StyleFields;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

/**
 * Now Playing: what Spotify (or any app in Windows' media controls) is playing, as a HUD card with the cover, song,
 * artist and a progress bar, plus the song's synced lyrics written across the sky. A small PowerShell helper reads the
 * media controls (the same info as the volume flyout); it stops by itself when the game closes. Lyrics come from
 * lrclib.net, a free lyrics database: only the song name, artist, album and length are sent.
 */
public final class NowPlaying {
   public static boolean enabled = false;
   /** HUD card position, size and parts. */
   public static int x = 6, y = 80, width = 180;
   public static float scale = 1.0F;
   public static boolean spotifyOnly = false, hideWhenIdle = true, cover = true, progress = true, hudLyric = true;
   /** Lyrics across the sky. */
   public static boolean skyLyrics = true, skyNextLine = true, skySongIntro = true, skyShadow = true;
   /** Size in percent, height above the horizon in degrees. */
   public static int skySize = 100, skyHeight = 30, skyColor = 0xFFFFFF;
   public static boolean skyThemeColor = true;
   /** Off: blocks and players in front cover the lyrics, like anything else in the sky. */
   public static boolean skyThroughBlocks = false;
   /** Sky lyrics as thick block letters with depth, and a slow float up and down (with a little 3D sway). */
   public static boolean sky3D = false, skyFloat = true;
   /** Karaoke: sung words in the lyric color, the one being sung bright and lifted, the rest dim white. */
   public static boolean skyHighlight = true;
   /** Every word a little up or down, tilted and sized its own way, like hand-placed lyric videos. */
   public static boolean skyScatter = true;
   /** 0 = one line at a time, 1 = the next line shown full size under it too. */
   public static int skyLines = 0;
   public static final String[] LYRIC_LINES = {"One", "Two"};
   /**
    * Where the lyrics are: 0 Moving (in the sky, drifting after where you look), 1 Sky (fixed in one spot in the sky, like
    * the sun), 2 World (3D text standing in the world a few blocks out, staying put while you walk around it).
    */
   public static int skyPlace = 0;
   public static final String[] LYRIC_PLACES = {"Moving", "Sky", "World"};
   /** How a new line comes in: see LYRIC_ANIMS. */
   public static int skyAnim = 0;
   public static final String[] LYRIC_ANIMS = {"Slide Up", "Slide Down", "Pop", "Flip", "Side Words"};
   /** Moves the lyrics earlier (+) or later (-), in milliseconds. */
   public static int lyricsOffset = 0;
   /** Keys for play/pause, next and previous song (-1 = none). */
   public static int keyToggle = -1, keyNext = -1, keyPrev = -1;

   /** What the media controls report. status 4 = playing, 5 = paused (Windows' numbers). */
   private record Track(String app, String title, String artist, String album, int status, long pos, long end, long updated, String art, long received) {
      String key() {
         return this.artist + "|" + this.title;
      }

      boolean playing() {
         return this.status == 4;
      }
   }

   private record Line(long time, String text) {
   }

   private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
   private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("voidcyan/nowplaying");
   private static final Path CMD = DIR.resolve("cmd.txt");
   private static volatile Track track;
   private static volatile long lastLine;
   private static Process helper;
   private static boolean helperSpotifyOnly;
   private static long helperStartedAt;
   private static String trackKey = "";
   private static long songAt;
   private static boolean keyToggleWas, keyNextWas, keyPrevWas;

   // Cover art
   private static String artPath = "";
   private static NativeImageBackedTexture artTex;
   private static Identifier artId;
   private static int artSeq;

   // Lyrics
   private static final String NONE = "none", LOADING = "loading", SYNCED = "synced", PLAIN = "plain", INSTRUMENTAL = "instrumental", FAILED = "failed";
   private static volatile List<Line> lyrics = List.of();
   private static volatile String lyricState = NONE;
   private static volatile String lyricsFor = "";
   /** A failed lookup (no internet for a moment) is tried again a few times. */
   private static volatile long failedAt;
   private static int retries;
   private static final Map<String, Object[]> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Object[]> e) {
         return this.size() > 40;
      }
   };
   private static final ExecutorService NET = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "VoidCyan Lyrics");
      t.setDaemon(true);
      return t;
   });
   private static HttpClient http;

   // Sky lyrics animation
   private static float anchorYaw = Float.NaN;
   /** Sky and World spots, picked in front of you when a song starts (or when you switch to them). */
   private static float fixedYaw = Float.NaN;
   private static Vec3d worldSpot;
   /** World: where the lyrics are gliding to (moved in front of you every new line, or every 2 with two lines). */
   private static Vec3d worldTarget;
   private static int linesSincePlaced;
   private static long placedFor = -1L;
   private static int placedMode = -1;
   private static net.minecraft.registry.RegistryKey<net.minecraft.world.World> placedWorld;
   private static long lastSkyFrame;
   private static int shownIdx = -1, prevIdx = -1;
   private static long idxChangedAt;

   private NowPlaying() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(NowPlaying::tick);
      ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopHelper());
   }

   // ---------------- the media helper ----------------

   private static void tick(MinecraftClient mc) {
      boolean want = enabled && WINDOWS;
      if (want && (helper == null || !helper.isAlive() || helperSpotifyOnly != spotifyOnly)) {
         // Start it, restart it after the Spotify Only switch, or try again a few seconds after it quit
         if (helper == null || helperSpotifyOnly != spotifyOnly || System.currentTimeMillis() - helperStartedAt > 8000L) startHelper();
      } else if (!want && helper != null) {
         stopHelper();
         track = null;
      }
      // Nothing heard for a while: the helper is stuck or gone
      Track t = track;
      if (t != null && System.currentTimeMillis() - lastLine > 5000L) track = null;

      t = track;
      String key = t == null ? "" : t.key();
      if (!key.equals(trackKey)) {
         trackKey = key;
         songAt = System.currentTimeMillis();
         shownIdx = prevIdx = -1;
         retries = 0;
         if (!key.isEmpty() && !t.title().isEmpty()) fetchLyrics(t);
         else {
            lyrics = List.of();
            lyricState = NONE;
            lyricsFor = "";
         }
      }
      // The lyrics site is sometimes down for a while (HTTP 503): keep trying, a little slower each time
      if (t != null && lyricState.equals(FAILED) && System.currentTimeMillis() - failedAt > 10_000L * Math.min(6, retries + 1)) {
         retries++;
         fetchLyrics(t);
      }
      updateCover(mc, t);

      // Media keys
      if (mc.currentScreen == null) {
         long win = mc.getWindow().getHandle();
         boolean a = down(win, keyToggle), b = down(win, keyNext), c = down(win, keyPrev);
         if (a && !keyToggleWas) command("toggle");
         if (b && !keyNextWas) command("next");
         if (c && !keyPrevWas) command("prev");
         keyToggleWas = a;
         keyNextWas = b;
         keyPrevWas = c;
      } else {
         keyToggleWas = keyNextWas = keyPrevWas = false;
      }
   }

   private static boolean down(long win, int key) {
      return key > 0 && GLFW.glfwGetKey(win, key) == GLFW.GLFW_PRESS;
   }

   private static void startHelper() {
      stopHelper();
      helperStartedAt = System.currentTimeMillis();
      helperSpotifyOnly = spotifyOnly;
      try {
         Files.createDirectories(DIR);
         Path script = DIR.resolve("nowplaying.ps1");
         try (InputStream in = NowPlaying.class.getResourceAsStream("/assets/voidcyan/nowplaying.ps1")) {
            if (in == null) return;
            Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
         }
         Files.deleteIfExists(CMD);
         ProcessBuilder pb = new ProcessBuilder(
            "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", script.toString(),
            String.valueOf(ProcessHandle.current().pid()), CMD.toString(), DIR.resolve("art").toString(), spotifyOnly ? "1" : "0"
         );
         pb.redirectErrorStream(false);
         pb.redirectError(ProcessBuilder.Redirect.DISCARD);
         Process p = pb.start();
         helper = p;
         Thread reader = new Thread(() -> read(p), "VoidCyan Now Playing");
         reader.setDaemon(true);
         reader.start();
      } catch (Exception e) {
         helper = null;
      }
   }

   private static void read(Process p) {
      try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
         String line;
         while ((line = r.readLine()) != null) {
            line = line.trim();
            if (!line.startsWith("{")) continue;
            lastLine = System.currentTimeMillis();
            try {
               JsonObject o = JsonParser.parseString(line).getAsJsonObject();
               if (!o.has("status")) {
                  track = null;
                  continue;
               }
               track = new Track(
                  str(o, "app"), str(o, "title"), str(o, "artist"), str(o, "album"), o.get("status").getAsInt(), o.get("pos").getAsLong(),
                  o.get("end").getAsLong(), o.get("updated").getAsLong(), str(o, "art"), System.currentTimeMillis()
               );
            } catch (Exception ignored) {
            }
         }
      } catch (Exception ignored) {
      }
   }

   private static String str(JsonObject o, String k) {
      JsonElement e = o.get(k);
      return e == null || e.isJsonNull() ? "" : e.getAsString();
   }

   private static void stopHelper() {
      if (helper != null) {
         helper.destroy();
         helper = null;
      }
   }

   /** Play/pause, next or previous song in the app that's playing. */
   public static void command(String cmd) {
      if (helper == null) return;
      try {
         Files.writeString(CMD, cmd);
      } catch (Exception ignored) {
      }
      Track t = track;
      // Show the change right away instead of on the next report
      if (t != null && cmd.equals("toggle")) {
         track = new Track(t.app(), t.title(), t.artist(), t.album(), t.playing() ? 5 : 4, position(t), t.end(), System.currentTimeMillis(), t.art(), t.received());
      }
   }

   /** Where the song is now, in ms (the report is up to half a second old and the time keeps running while playing). */
   private static long position(Track t) {
      long now = System.currentTimeMillis();
      long base = t.updated() > 0 && t.updated() <= now + 5000L ? t.updated() : t.received();
      long p = t.pos() + (t.playing() ? Math.max(0L, now - base) : 0L);
      return t.end() > 0 ? MathHelper.clamp(p, 0L, t.end()) : Math.max(0L, p);
   }

   private static void updateCover(MinecraftClient mc, Track t) {
      String want = t == null ? "" : t.art();
      if (want.equals(artPath)) return;
      artPath = want;
      if (artId != null) {
         mc.getTextureManager().destroyTexture(artId);
         artId = null;
         artTex = null;
      }
      if (want.isEmpty()) return;
      try (FileInputStream in = new FileInputStream(new File(want))) {
         NativeImage img = NativeImage.read(in);
         artTex = new NativeImageBackedTexture(() -> "voidcyan_nowplaying_cover", img);
         artId = Identifier.of("voidcyan", "nowplaying_cover_" + artSeq++);
         mc.getTextureManager().registerTexture(artId, artTex);
      } catch (Exception e) {
         artId = null;
         artTex = null;
      }
   }

   // ---------------- lyrics (lrclib.net) ----------------

   private static void fetchLyrics(Track t) {
      String key = t.key();
      lyricsFor = key;
      synchronized (CACHE) {
         Object[] hit = CACHE.get(key);
         if (hit != null) {
            setLyrics(key, (String)hit[0], castLines(hit[1]));
            return;
         }
      }
      lyrics = List.of();
      lyricState = LOADING;
      NET.submit(() -> {
         String state = FAILED;
         List<Line> found = List.of();
         try {
            JsonObject best = findLyrics(t);
            if (best == null) state = NONE;
            else if (best.has("instrumental") && best.get("instrumental").getAsBoolean()) state = INSTRUMENTAL;
            else {
               String synced = str(best, "syncedLyrics");
               if (!synced.isBlank()) {
                  found = parseLrc(synced);
                  state = found.isEmpty() ? PLAIN : SYNCED;
               } else state = str(best, "plainLyrics").isBlank() ? NONE : PLAIN;
            }
            synchronized (CACHE) {
               CACHE.put(key, new Object[]{state, found});
            }
         } catch (Exception e) {
            org.apache.logging.log4j.LogManager.getLogger("VoidCyan").warn("Now Playing: lyrics lookup failed: {}", e.toString());
         }
         setLyrics(key, state, found);
      });
   }

   @SuppressWarnings("unchecked")
   private static List<Line> castLines(Object o) {
      return (List<Line>)o;
   }

   private static void setLyrics(String key, String state, List<Line> lines) {
      if (!key.equals(lyricsFor)) return;
      if (state.equals(FAILED)) failedAt = System.currentTimeMillis();
      lyrics = lines;
      lyricState = state;
   }

   /** Tries the exact song first, then a cleaned-up name ("- Remastered 2011", "(feat. ...)" removed), then a search. */
   private static JsonObject findLyrics(Track t) throws Exception {
      long secs = t.end() / 1000L;
      String title = clean(t.title()), artist = firstArtist(t.artist());
      if (secs > 0) {
         JsonObject o = get(t.title(), t.artist(), t.album(), secs);
         if (usable(o)) return o;
         if (!title.equals(t.title()) || !artist.equals(t.artist())) {
            o = get(title, artist, t.album(), secs);
            if (usable(o)) return o;
         }
      }
      JsonObject o = search("track_name=" + enc(title) + (artist.isEmpty() ? "" : "&artist_name=" + enc(artist)), secs);
      if (o == null) o = search("q=" + enc((title + " " + artist).trim()), secs);
      return o;
   }

   private static boolean usable(JsonObject o) {
      return o != null && (!str(o, "syncedLyrics").isBlank() || o.has("instrumental") && o.get("instrumental").getAsBoolean());
   }

   private static JsonObject get(String title, String artist, String album, long secs) throws Exception {
      String body = httpGet(
         "https://lrclib.net/api/get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + "&album_name=" + enc(album) + "&duration=" + secs
      );
      return body == null ? null : JsonParser.parseString(body).getAsJsonObject();
   }

   /** The search result with synced lyrics whose length is closest to the song's. */
   private static JsonObject search(String query, long secs) throws Exception {
      String body = httpGet("https://lrclib.net/api/search?" + query);
      if (body == null) return null;
      JsonArray arr = JsonParser.parseString(body).getAsJsonArray();
      JsonObject best = null, plain = null;
      double bestDiff = Double.MAX_VALUE;
      for (JsonElement e : arr) {
         JsonObject o = e.getAsJsonObject();
         if (str(o, "syncedLyrics").isBlank()) {
            if (plain == null) plain = o;
            continue;
         }
         double d = secs > 0 && o.has("duration") && !o.get("duration").isJsonNull() ? Math.abs(o.get("duration").getAsDouble() - secs) : 0.0;
         if (d < bestDiff) {
            bestDiff = d;
            best = o;
         }
      }
      return best != null ? best : plain;
   }

   private static String httpGet(String url) throws Exception {
      if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
      HttpRequest req = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(10))
         .header("User-Agent", "VoidCyan/1.0 (Minecraft mod, Now Playing lyrics)")
         .GET()
         .build();
      HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (res.statusCode() == 404) return null;
      if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
      return res.body();
   }

   private static String enc(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   private static final Pattern SUFFIX = Pattern.compile(
      "\\s+[-\u2013]\\s+(\\d{4}\\s+)?(remaster|live|radio edit|mono|stereo|single|version|edit|mix|from|bonus|acoustic|demo|explicit).*$", Pattern.CASE_INSENSITIVE
   );
   private static final Pattern FEAT = Pattern.compile("\\s*[(\\[](feat\\.?|ft\\.?|with|prod\\.?)\\s[^)\\]]*[)\\]]", Pattern.CASE_INSENSITIVE);

   static String clean(String title) {
      String s = FEAT.matcher(title).replaceAll("");
      s = SUFFIX.matcher(s).replaceAll("");
      return s.trim().isEmpty() ? title : s.trim();
   }

   static String firstArtist(String artist) {
      String s = artist.split("(?i),|;|\\s&\\s|\\sfeat\\.?\\s|\\sft\\.?\\s|\\sx\\s")[0].trim();
      return s.isEmpty() ? artist : s;
   }

   private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");

   /** "[01:23.45] words" lines, several stamps on one line allowed; sorted by time. */
   static List<Line> parseLrc(String lrc) {
      List<Line> out = new ArrayList<>();
      for (String raw : lrc.split("\\r?\\n")) {
         Matcher m = STAMP.matcher(raw);
         List<Long> times = new ArrayList<>();
         int end = 0;
         while (m.find() && m.start() == end) {
            String frac = m.group(3) == null ? "0" : m.group(3);
            long ms = frac.length() == 1 ? Long.parseLong(frac) * 100 : frac.length() == 2 ? Long.parseLong(frac) * 10 : Long.parseLong(frac);
            times.add(Long.parseLong(m.group(1)) * 60_000L + Long.parseLong(m.group(2)) * 1000L + ms);
            end = m.end();
         }
         if (times.isEmpty()) continue;
         String text = raw.substring(end).trim();
         for (long time : times) out.add(new Line(time, text));
      }
      out.sort((a, b) -> Long.compare(a.time(), b.time()));
      return out;
   }

   /** Index of the lyric line being sung now, -1 before the first one. */
   private static int lineIndex(List<Line> lines, long time) {
      int lo = 0, hi = lines.size() - 1, idx = -1;
      while (lo <= hi) {
         int mid = (lo + hi) >>> 1;
         if (lines.get(mid).time() <= time) {
            idx = mid;
            lo = mid + 1;
         } else hi = mid - 1;
      }
      return idx;
   }

   // ---------------- HUD ----------------

   private static boolean preview() {
      return MinecraftClient.getInstance().currentScreen instanceof EditHudScreen || com.voidcyan.client.screen.HudPreview.active;
   }

   private static boolean showLyricRow() {
      return hudLyric && (lyricState.equals(SYNCED) || preview());
   }

   public static int width() {
      return width;
   }

   public static int height() {
      int h = progress ? 62 : 50;
      if (!cover) h -= 6;
      return h + (showLyricRow() ? 13 : 0);
   }

   /** False when the card has nothing to show (hidden while idle). */
   public static boolean visible() {
      return enabled && (track != null || !hideWhenIdle || preview());
   }

   public static void render(DrawContext c) {
      if (!visible()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      TextRenderer tr = mc.textRenderer;
      Track t = track;
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      int w = width(), h = height();
      GuiStyle.roundedRect(c, 0, 0, w, h, 8, 0xD80C0B12);
      GuiStyle.roundedOutline(c, 0, 0, w, h, 8, 0x50000000 | primary);

      String title, artist;
      if (t != null) {
         title = t.title().isEmpty() ? "Unknown song" : t.title();
         artist = t.artist().isEmpty() ? appName(t.app()) : t.artist();
      } else if (!WINDOWS) {
         title = "Windows only";
         artist = "Reads Windows' media controls";
      } else {
         title = "Nothing playing";
         artist = "Play a song in Spotify or any music app";
      }

      int tx = 8;
      if (cover) {
         int cs = 38;
         if (artId != null && t != null) {
            c.drawTexture(RenderPipelines.GUI_TEXTURED, artId, 6, 6, 0, 0, cs, cs, 128, 128, 128, 128);
         } else {
            Round.rect(c, 6, 6, cs, cs, 5, 0xFF000000 | GuiStyle.blend(primary, 0x101018, 0.75F));
            note(c, 6 + cs / 2, 6 + cs / 2, 0xFF000000 | primary);
         }
         tx = 6 + cs + 7;
      }
      int textW = w - tx - 8;
      marquee(c, tr, title, tx, cover ? 9 : 7, textW, 0xFFFFFFFF);
      marquee(c, tr, artist, tx, cover ? 20 : 18, textW, 0xFFA8A8B8);

      // Playing/paused and which app
      int sy = cover ? 32 : 30;
      boolean playing = t != null && t.playing();
      if (t != null) {
         if (playing) {
            // Play triangle
            for (int i = 0; i < 4; i++) c.fill(tx + i, sy + i, tx + i + 1, sy + 7 - i, 0xFF000000 | primary);
         } else {
            c.fill(tx, sy, tx + 2, sy + 7, 0xFFA8A8B8);
            c.fill(tx + 4, sy, tx + 6, sy + 7, 0xFFA8A8B8);
         }
         small(c, tr, playing ? appName(t.app()) : "Paused · " + appName(t.app()), tx + 10, sy, 0xFF8A8A9A);
      }

      if (progress) {
         int by = cover ? 50 : 42;
         long pos = t == null ? 0 : position(t), end = t == null ? 0 : t.end();
         String l = time(pos), r = end > 0 ? time(end) : "--:--";
         int lw = Math.round(tr.getWidth(l) * 0.75F), rw = Math.round(tr.getWidth(r) * 0.75F);
         small(c, tr, l, 8, by, 0xFFB8B8C8);
         small(c, tr, r, w - 8 - rw, by, 0xFFB8B8C8);
         int bx = 8 + lw + 5, bw = w - 16 - lw - rw - 10;
         Round.pill(c, bx, by + 1, bw, 4, 0x40FFFFFF);
         if (end > 0 && bw > 0) {
            int fw = (int)Math.round(bw * Math.min(1.0, (double)pos / end));
            if (fw >= 4) Round.pill(c, bx, by + 1, fw, 4, 0xFF000000 | primary);
            Round.circle(c, bx + fw - 3, by, 6, 0xFFFFFFFF);
         }
      }

      if (showLyricRow()) {
         String line;
         if (t == null || !lyricState.equals(SYNCED)) line = "♪ Lyrics show here ♪";
         else {
            int i = lineIndex(lyrics, position(t) + lyricsOffset);
            line = i < 0 ? "♪" : lyrics.get(i).text().isEmpty() ? "♪" : lyrics.get(i).text();
         }
         int ly = h - 13;
         c.fill(8, ly - 2, w - 8, ly - 1, 0x18FFFFFF);
         line = ellipsis(tr, line, w - 16);
         c.drawText(tr, line, (w - tr.getWidth(line)) / 2, ly + 1, 0xFF000000 | GuiStyle.blend(primary, 0xFFFFFF, 0.35F), true);
      }
   }

   /** A little music note. */
   private static void note(DrawContext c, int cx, int cy, int argb) {
      c.fill(cx + 1, cy - 9, cx + 3, cy + 4, argb);
      c.fill(cx + 3, cy - 9, cx + 7, cy - 7, argb);
      c.fill(cx + 5, cy - 7, cx + 7, cy - 5, argb);
      Round.circle(c, cx - 4, cy + 1, 7, argb);
   }

   private static void small(DrawContext c, TextRenderer tr, String s, int x, int y, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.75F, 0.75F);
      c.drawText(tr, s, 0, 0, argb, false);
      c.getMatrices().popMatrix();
   }

   /** Text that slides sideways when it doesn't fit. */
   private static void marquee(DrawContext c, TextRenderer tr, String s, int x, int y, int w, int argb) {
      int tw = tr.getWidth(s);
      if (tw <= w) {
         c.drawText(tr, s, x, y, argb, true);
         return;
      }
      int gap = 30, loop = tw + gap;
      // Wait a moment at the start of every pass
      long cycle = (long)loop * 35L + 2000L, t = System.currentTimeMillis() % cycle;
      int off = t < 2000L ? 0 : (int)((t - 2000L) / 35L);
      c.enableScissor(x, y - 1, x + w, y + 10);
      c.drawText(tr, s, x - off, y, argb, true);
      c.drawText(tr, s, x - off + loop, y, argb, true);
      c.disableScissor();
   }

   private static String ellipsis(TextRenderer tr, String s, int w) {
      if (tr.getWidth(s) <= w) return s;
      return tr.trimToWidth(s, Math.max(0, w - tr.getWidth("…"))) + "…";
   }

   private static String time(long ms) {
      long s = ms / 1000L;
      return s / 60L + ":" + String.format(Locale.ROOT, "%02d", s % 60L);
   }

   /** "Spotify.exe" / "SpotifyAB.SpotifyMusic_zpdnekdrzrea0!Spotify" → "Spotify". */
   static String appName(String app) {
      if (app == null || app.isEmpty()) return "Media";
      String a = app;
      int bang = a.lastIndexOf('!');
      if (bang >= 0) a = a.substring(bang + 1);
      if (a.toLowerCase(Locale.ROOT).endsWith(".exe")) a = a.substring(0, a.length() - 4);
      int dot = a.lastIndexOf('.');
      if (dot >= 0 && dot < a.length() - 1) a = a.substring(dot + 1);
      String low = a.toLowerCase(Locale.ROOT);
      if (low.contains("spotify")) return "Spotify";
      if (low.equals("chrome")) return "Chrome";
      if (low.equals("msedge")) return "Edge";
      if (low.equals("firefox")) return "Firefox";
      if (low.contains("zunemusic") || low.equals("music")) return "Media Player";
      return a.isEmpty() ? "Media" : Character.toUpperCase(a.charAt(0)) + a.substring(1);
   }

   // ---------------- lyrics in the sky ----------------

   public static void renderSky(WorldRenderContext ctx) {
      if (!enabled || !skyLyrics) return;
      Track t = track;
      MinecraftClient mc = MinecraftClient.getInstance();
      Camera camera = mc.gameRenderer.getCamera();
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (t == null || camera == null || matrices == null || consumers == null) return;

      long now = System.currentTimeMillis();
      // The lyrics drift after where you look, so they stay in view without being stuck to the screen
      float dt = lastSkyFrame == 0 ? 0.0F : Math.min(0.25F, (now - lastSkyFrame) / 1000.0F);
      lastSkyFrame = now;
      if (Float.isNaN(anchorYaw)) anchorYaw = camera.getYaw();
      float diff = MathHelper.wrapDegrees(camera.getYaw() - anchorYaw);
      anchorYaw += diff * Math.min(1.0F, dt * (Math.abs(diff) > 70.0F ? 2.5F : 1.2F));

      int color = skyThemeColor ? VoidCyanClient.getPrimaryColor() & 0xFFFFFF : skyColor & 0xFFFFFF;
      float base = 0.55F * skySize / 100.0F;
      List<Line> lines = lyrics;
      boolean synced = lyricState.equals(SYNCED) && !lines.isEmpty();
      long pos = position(t) + lyricsOffset;

      Vec3d cam = camera.getCameraPos();
      // A new song, a new mode or another world: pick the Sky / World spot again, in front of you
      var worldKey = mc.world != null ? mc.world.getRegistryKey() : null;
      if (placedFor != songAt || placedMode != skyPlace || placedWorld != worldKey || worldSpot != null && worldSpot.squaredDistanceTo(cam) > 64.0 * 64.0) {
         placedFor = songAt;
         placedMode = skyPlace;
         placedWorld = worldKey;
         fixedYaw = camera.getYaw();
         float y = camera.getYaw() * MathHelper.RADIANS_PER_DEGREE;
         worldSpot = cam.add(-MathHelper.sin(y) * 7.0, 2.0, MathHelper.cos(y) * 7.0);
         worldTarget = worldSpot;
         linesSincePlaced = 0;
      }
      if (worldTarget != null && worldSpot != null) worldSpot = worldSpot.lerp(worldTarget, Math.min(1.0F, dt * 3.0F));
      double dx, dy, dz;
      float yawR, elev;
      if (skyPlace == 2) {
         // Standing in the world: turns to face you (upright), real size, blocks in front cover it
         dx = worldSpot.x - cam.x;
         dy = worldSpot.y - cam.y;
         dz = worldSpot.z - cam.z;
         yawR = (float)Math.atan2(-dx, dz);
         elev = 0.0F;
         base *= 7.0F / 50.0F;
      } else {
         yawR = (skyPlace == 1 ? fixedYaw : anchorYaw) * MathHelper.RADIANS_PER_DEGREE;
         elev = skyHeight * MathHelper.RADIANS_PER_DEGREE;
         float dist = 50.0F;
         dx = -MathHelper.sin(yawR) * MathHelper.cos(elev) * dist;
         dy = MathHelper.sin(elev) * dist;
         dz = MathHelper.cos(yawR) * MathHelper.cos(elev) * dist;
      }
      matrices.push();
      matrices.translate(dx, dy, dz);
      // Upright, facing you from where the lyrics hang
      matrices.multiply(new Quaternionf().rotationYXZ((float)Math.PI - yawR, elev, 0.0F));
      matrices.scale(base, -base, base);
      // Center the first line on the spot instead of hanging below it
      matrices.translate(0.0F, -5.0F, 0.0F);
      TextRenderer tr = mc.textRenderer;

      // The song's name when it starts (and the whole time if it has no synced lyrics)
      long since = now - songAt;
      boolean intro = skySongIntro && since < 5000L;
      if (intro || !synced) {
         float a;
         if (intro) {
            float out = Math.min(1.0F, (5000L - since) / 600.0F);
            // Without synced lyrics it only dims down instead of going away
            a = Math.min(1.0F, since / 400.0F) * (synced || lyricState.equals(LOADING) ? out : Math.max(0.4F, out));
         } else {
            a = !skySongIntro || lyricState.equals(LOADING) ? 0.0F : 0.4F;
         }
         if (a > 0.02F) {
            String title = t.title().isEmpty() ? appName(t.app()) : t.title();
            drawCentered(tr, "♪ " + title + " ♪", 0.0F, -6.0F, 1.0F, color, a, matrices, consumers);
            if (!t.artist().isEmpty()) drawCentered(tr, t.artist(), 0.0F, 7.0F, 0.6F, 0xFFFFFF, a * 0.8F, matrices, consumers);
         }
         matrices.pop();
         return;
      }

      if (skyFloat) {
         float s = (now % 600000L) / 1000.0F;
         matrices.translate(0.0F, MathHelper.sin(s * 1.4F) * 2.0F, 0.0F);
         if (sky3D) matrices.multiply(new Quaternionf().rotationYXZ(MathHelper.sin(s * 0.6F) * 0.22F, MathHelper.sin(s * 0.9F) * 0.08F, 0.0F));
      }
      int idx = lineIndex(lines, pos);
      // The player's position can jump back a little: don't flick back to the last line over that
      if (idx < shownIdx && shownIdx < lines.size() && pos > lines.get(shownIdx).time() - 1500L) idx = shownIdx;
      if (idx != shownIdx) {
         prevIdx = shownIdx;
         shownIdx = idx;
         idxChangedAt = now;
         // World: the next line(s) move up in front of where you are now
         if (skyPlace == 2 && ++linesSincePlaced >= (skyLines == 1 ? 2 : 1)) {
            linesSincePlaced = 0;
            float y = camera.getYaw() * MathHelper.RADIANS_PER_DEGREE;
            worldTarget = cam.add(-MathHelper.sin(y) * 7.0, 2.0, MathHelper.cos(y) * 7.0);
         }
      }
      float f = Math.min(1.0F, (now - idxChangedAt) / 350.0F);
      f = f * f * (3.0F - 2.0F * f);
      if (skyAnim == SIDE_WORDS) {
         // The old line floats up and away while the new one's words rise in one by one
         float up = Math.min(1.0F, (now - idxChangedAt) / 600.0F);
         if (up < 1.0F && prevIdx >= 0 && prevIdx < lines.size()) {
            sideWords(tr, lines, prevIdx, Long.MAX_VALUE, -40.0F * up, (1.0F - up) * (1.0F - up), color, matrices, consumers);
         }
         if (idx >= 0 && idx < lines.size()) {
            sungFrac = skyHighlight ? lineFrac(lines, idx, pos) : -1.0F;
            sideWords(tr, lines, idx, pos - lines.get(idx).time(), 0.0F, 1.0F, color, matrices, consumers);
            sungFrac = -1.0F;
         }
         int nextSide = nextLine(lines, idx);
         if (skyLines == 1 && nextSide >= 0) {
            // Rises up into its waiting spot and fades in
            float in = Math.min(1.0F, (now - idxChangedAt) / 500.0F);
            sideWords(tr, lines, nextSide, Long.MAX_VALUE, 26.0F + 14.0F * (1.0F - in), 0.45F * in, 0xFFFFFF, matrices, consumers);
         }
         matrices.pop();
         return;
      }
      // The line going away leaves (slides, grows or flips away) and fades while the new one comes in
      if (f < 1.0F && prevIdx >= 0 && prevIdx < lines.size()) {
         animLyric(tr, lines.get(prevIdx).text(), f, true, color, matrices, consumers);
      }
      if (idx >= 0 && idx < lines.size()) {
         sungFrac = skyHighlight ? lineFrac(lines, idx, pos) : -1.0F;
         animLyric(tr, lines.get(idx).text(), 1.0F - f, false, color, matrices, consumers);
         sungFrac = -1.0F;
      }
      // What comes next, smaller and dimmer
      if ((skyNextLine || skyLines == 1) && skyAnim != SIDE_WORDS) {
         int next = nextLine(lines, idx);
         if (next >= 0) {
            int lines1 = idx >= 0 && idx < lines.size() ? wrapCount(tr, lines.get(idx).text()) : 1;
            if (skyLines == 1) {
               // Two lines: the next one full size underneath, popping up into place and fading in
               drawLyric(tr, lines.get(next).text(), 4.0F + lines1 * 12.0F + 14.0F * (1.0F - f), 1.0F, 0xFFFFFF, 0.5F * f, matrices, consumers);
            } else {
               drawLyric(tr, lines.get(next).text(), 6.0F + lines1 * 10.0F + 12.0F * (1.0F - f), 0.62F, 0xFFFFFF, 0.38F * f, matrices, consumers);
            }
         }
      }
      matrices.pop();
   }

   private static final int WRAP = 260;
   private static final int SIDE_WORDS = 4;
   /** The next line with words after line i (within 3 lines), or -1. */
   private static int nextLine(List<Line> lines, int i) {
      int next = i + 1;
      while (next < lines.size() && lines.get(next).text().isEmpty()) next++;
      return next < lines.size() && next <= i + 3 ? next : -1;
   }

   /** How far through the current line's words the singing is (0..1); -1 while drawing anything else. */
   private static float sungFrac = -1.0F;

   /** Lyrics only time whole lines: the words are spread over most of the line, longer words taking longer. */
   private static float lineFrac(List<Line> lines, int i, long pos) {
      long gap = i + 1 < lines.size() ? lines.get(i + 1).time() - lines.get(i).time() : 4000L;
      float singing = MathHelper.clamp(gap, 400L, 8000L) * 0.85F;
      return MathHelper.clamp((pos - lines.get(i).time()) / singing, 0.0F, 1.0F);
   }

   /** Where each word starts in the line (0..1), weighted by length; one extra entry = 1. */
   private static float[] wordStarts(String[] words) {
      float[] at = new float[words.length + 1];
      float sum = 0.0F;
      for (int k = 0; k < words.length; k++) {
         at[k] = sum;
         sum += words[k].length() + 1.0F;
      }
      for (int k = 0; k < words.length; k++) at[k] /= sum;
      at[words.length] = 1.0F;
      return at;
   }

   /** 0 = sung, 1 = being sung, 2 = still to come. */
   private static int wordState(float[] at, int k, float frac) {
      return frac >= at[k + 1] ? 0 : frac >= at[k] ? 1 : 2;
   }

   private static int brighten(int rgb) {
      int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
      return (r + (255 - r) * 2 / 5) << 16 | (g + (255 - g) * 2 / 5) << 8 | b + (255 - b) * 2 / 5;
   }

   /** One word in its karaoke look, centered on x with its bottom on y. */
   /** seed: which word of which line, so a word keeps its scattered look for the whole line. */
   private static void karaokeWord(TextRenderer tr, String word, int seed, int state, float x, float y, float size, int color, float alpha, MatrixStack m,
                                   VertexConsumerProvider vc) {
      if (skyScatter) {
         float lift = (wordHash(seed, 1) - 0.5F) * 6.0F * size, tilt = (wordHash(seed, 2) - 0.5F) * 0.32F;
         size *= 0.88F + 0.3F * wordHash(seed, 3);
         m.push();
         m.translate(x, y + lift, 0.0F);
         m.multiply(new Quaternionf().rotationZ(tilt));
         plainKaraokeWord(tr, word, state, 0.0F, 0.0F, size, color, alpha, m, vc);
         m.pop();
         return;
      }
      plainKaraokeWord(tr, word, state, x, y, size, color, alpha, m, vc);
   }

   private static void plainKaraokeWord(TextRenderer tr, String word, int state, float x, float y, float size, int color, float alpha, MatrixStack m, VertexConsumerProvider vc) {
      if (state == 1) drawCentered(tr, word, x, y - 8.0F * size * 1.12F - 1.5F, size * 1.12F, brighten(color), alpha, m, vc);
      else if (state == 0) drawCentered(tr, word, x, y - 8.0F * size, size, color, alpha, m, vc);
      else drawCentered(tr, word, x, y - 8.0F * size, size, 0xFFFFFF, alpha * 0.55F, m, vc);
   }

   /** A stable 0..1 number for a word. */
   private static float wordHash(int a, int b) {
      int h = a * 0x27D4EB2D ^ b * 0x165667B1;
      h ^= h >>> 15;
      h *= 0x85EBCA6B;
      h ^= h >>> 13;
      return (h & 0xFFFFFF) / (float)0x1000000;
   }

   /** The line being sung, word by word, wrapped like drawLyric. */
   private static void karaokeLine(TextRenderer tr, String s, float y, float size, int color, float alpha, MatrixStack m, VertexConsumerProvider vc) {
      String[] words = s.trim().split("\s+");
      float[] at = wordStarts(words);
      float space = tr.getWidth(" ") * size;
      List<int[]> rows = new java.util.ArrayList<>();
      int from = 0;
      float rowW = 0.0F;
      for (int k = 0; k < words.length; k++) {
         float w = tr.getWidth(words[k]) * size;
         if (k > from && rowW + space + w > WRAP * size) {
            rows.add(new int[]{from, k});
            from = k;
            rowW = 0.0F;
         }
         rowW += (k > from ? space : 0.0F) + w;
      }
      rows.add(new int[]{from, words.length});
      float ly = y - (rows.size() - 1) * 5.0F;
      for (int[] row : rows) {
         float total = 0.0F;
         for (int k = row[0]; k < row[1]; k++) total += tr.getWidth(words[k]) * size + (k > row[0] ? space : 0.0F);
         float x = -total / 2.0F;
         for (int k = row[0]; k < row[1]; k++) {
            float w = tr.getWidth(words[k]) * size;
            karaokeWord(tr, words[k], s.hashCode() * 31 + k, sungFrac >= 0.0F ? wordState(at, k, sungFrac) : 0, x + w / 2.0F, ly + 8.0F * size, size, color, alpha, m,
               vc);
            x += w + space;
         }
         ly += 10.0F * size;
      }
   }

   /**
    * Side Words: the line turned sideways in 3D (every other line the other way), its words in bigger and smaller
    * groups, each rising up into place in turn over the first part of the line. elapsed = ms since the line started.
    */
   private static void sideWords(TextRenderer tr, List<Line> lines, int i, long elapsed, float dy, float alpha, int color, MatrixStack m, VertexConsumerProvider vc) {
      String s = lines.get(i).text().trim();
      if (s.isEmpty()) s = "♪ ♪ ♪";
      String[] words = s.split("\s+");
      int n = words.length;
      float[] size = new float[n], w = new float[n];
      float total = 0.0F, space = 4.0F;
      for (int k = 0; k < n; k++) {
         // Words go in groups of two, every other group big
         size[k] = ((k + i) / 2) % 2 == 0 ? 1.35F : 0.85F;
         w[k] = tr.getWidth(words[k]) * size[k];
         total += w[k] + (k > 0 ? space : 0.0F);
      }
      float fit = Math.min(1.0F, 320.0F / total);
      // Words come in over 60% of the line (at most 2.4 s)
      long next = i + 1 < lines.size() ? lines.get(i + 1).time() - lines.get(i).time() : 3000L;
      float span = MathHelper.clamp(next * 0.6F, 300.0F, 2400.0F);
      float side = i % 2 == 0 ? 1.0F : -1.0F;
      m.push();
      m.translate(-side * 10.0F, dy, 0.0F);
      m.multiply(new Quaternionf().rotationYXZ(side * 0.42F, 0.0F, side * 0.06F));
      m.scale(fit, fit, fit);
      float x = -total / 2.0F;
      float[] at = wordStarts(words);
      for (int k = 0; k < n; k++) {
         float p = elapsed == Long.MAX_VALUE ? 1.0F : MathHelper.clamp((elapsed - span * k / n) / 260.0F, 0.0F, 1.0F);
         float e = 1.0F - (1.0F - p) * (1.0F - p);
         if (sungFrac >= 0.0F) {
            // Karaoke: still rising in, colored by where the singing is
            karaokeWord(tr, words[k], s.hashCode() * 31 + k, wordState(at, k, sungFrac), x + w[k] / 2.0F, 6.0F + 9.0F * (1.0F - e), size[k], color, alpha * p, m, vc);
            x += w[k] + space;
            continue;
         }
         // Rises up from a little below into place, bottoms of all the words lined up
         karaokeWord(tr, words[k], s.hashCode() * 31 + k, 0, x + w[k] / 2.0F, 6.0F + 9.0F * (1.0F - e), size[k], color, alpha * p, m, vc);
         x += w[k] + space;
      }
      m.pop();
   }

   /** A lyric line part way through its change: p = 0 resting, 1 fully gone (leaving) or not in yet (coming). */
   private static void animLyric(TextRenderer tr, String s, float p, boolean leaving, int color, MatrixStack m, VertexConsumerProvider vc) {
      float alpha = 1.0F - p;
      switch (skyAnim) {
         case 1 -> drawLyric(tr, s, leaving ? 14.0F * p : -12.0F * p, 1.0F, color, alpha, m, vc);
         case 2 -> {
            // Leaving grows and fades, coming pops in from small with a little overshoot
            float size = leaving ? 1.0F + 0.35F * p : 1.0F - 0.45F * p + 0.12F * MathHelper.sin(p * (float)Math.PI);
            drawLyric(tr, s, 0.0F, size, color, alpha, m, vc);
         }
         case 3 -> {
            // Turns over on its middle like a flip board
            m.push();
            m.multiply(new Quaternionf().rotationX((leaving ? 1.0F : -1.0F) * p * (float)Math.PI / 2.0F));
            drawLyric(tr, s, 0.0F, 1.0F, color, alpha, m, vc);
            m.pop();
         }
         default -> drawLyric(tr, s, leaving ? -14.0F * p : 12.0F * p, 1.0F, color, alpha, m, vc);
      }
   }

   private static int wrapCount(TextRenderer tr, String s) {
      return Math.max(1, tr.wrapLines(Text.literal(s), WRAP).size());
   }

   /** A lyric line, wrapped into a few lines when it's long; an empty line is a music break. */
   private static void drawLyric(TextRenderer tr, String s, float y, float size, int rgb, float alpha, MatrixStack m, VertexConsumerProvider vc) {
      if (s.isEmpty()) s = "♪ ♪ ♪";
      if (sungFrac >= 0.0F || skyScatter) {
         karaokeLine(tr, s, y, size, rgb, alpha, m, vc);
         return;
      }
      List<OrderedText> parts = tr.wrapLines(Text.literal(s), WRAP);
      float ly = y - (parts.size() - 1) * 5.0F;
      for (OrderedText part : parts) {
         drawCentered(tr, part, 0.0F, ly, size, rgb, alpha, m, vc);
         ly += 10.0F * size;
      }
   }

   private static void drawCentered(TextRenderer tr, String s, float x, float y, float size, int rgb, float alpha, MatrixStack m, VertexConsumerProvider vc) {
      drawCentered(tr, Text.literal(s).asOrderedText(), x, y, size, rgb, alpha, m, vc);
   }

   private static void drawCentered(TextRenderer tr, OrderedText s, float x, float y, float size, int rgb, float alpha, MatrixStack m, VertexConsumerProvider vc) {
      int a = Math.round(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255.0F);
      // Text colors with almost no alpha are drawn fully opaque, so skip those frames
      if (a < 8) return;
      m.push();
      m.translate(x, y, 0.0F);
      m.scale(size, size, size);
      float w = tr.getWidth(s);
      if (sky3D) {
         // Block letters: copies stepping back and down, darker the deeper they go, drawn back to front
         var layer = skyThroughBlocks ? TextRenderer.TextLayerType.SEE_THROUGH : TextRenderer.TextLayerType.NORMAL;
         int depth = 7;
         for (int k = depth; k >= 1; k--) {
            float shade = 0.28F + 0.3F * (1.0F - k / (float)depth);
            int r = (int)((rgb >> 16 & 255) * shade), g = (int)((rgb >> 8 & 255) * shade), b = (int)((rgb & 255) * shade);
            m.push();
            m.translate(0.0F, 0.0F, -0.3F * k);
            tr.draw(s, -w / 2.0F + 0.16F * k, 0.16F * k, a << 24 | r << 16 | g << 8 | b, false, m.peek().getPositionMatrix(), vc, layer, 0, 0xF000F0);
            m.pop();
         }
         tr.draw(s, -w / 2.0F, 0.0F, a << 24 | rgb, false, m.peek().getPositionMatrix(), vc, layer, 0, 0xF000F0);
         if (skyThroughBlocks) tr.draw(s, -w / 2.0F, 0.0F, a << 24 | rgb, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
         m.pop();
         return;
      }
      if (!skyThroughBlocks) {
         // Depth tested: anything in front (blocks, players, items) covers it. The shadow sits just behind the text.
         if (skyShadow) {
            m.push();
            m.translate(0.0F, 0.0F, -0.6F);
            tr.draw(s, -w / 2.0F + 1.0F, 1.0F, a / 2 << 24, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
            m.pop();
         }
         tr.draw(s, -w / 2.0F, 0.0F, a << 24 | rgb, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
         m.pop();
         return;
      }
      if (skyShadow) {
         m.push();
         m.translate(0.0F, 0.0F, 0.6F);
         tr.draw(s, -w / 2.0F + 1.0F, 1.0F, a / 2 << 24, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.SEE_THROUGH, 0, 0xF000F0);
         m.pop();
      }
      tr.draw(s, -w / 2.0F, 0.0F, a << 24 | rgb, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.SEE_THROUGH, 0, 0xF000F0);
      // The see-through pass shows behind hills but comes out pale; a normal pass on top makes it solid in open sky
      tr.draw(s, -w / 2.0F, 0.0F, a << 24 | rgb, false, m.peek().getPositionMatrix(), vc, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
      m.pop();
   }

   // ---------------- settings screen info ----------------

   /** One line about what's playing and the lyrics, for the settings screen. */
   public static String status() {
      if (!WINDOWS) return "Only works on Windows.";
      if (!enabled) return "Turn the module on to start.";
      Track t = track;
      if (t == null) return helper != null && helper.isAlive() ? "Nothing playing." : "Starting...";
      String song = (t.title().isEmpty() ? "Unknown song" : t.title()) + (t.artist().isEmpty() ? "" : " - " + t.artist());
      String ly = switch (lyricState) {
         case LOADING -> "finding lyrics...";
         case SYNCED -> lyrics.size() + " lyric lines";
         case PLAIN -> "lyrics have no timing";
         case INSTRUMENTAL -> "instrumental";
         case FAILED -> "couldn't reach lrclib.net";
         default -> "no lyrics found";
      };
      return song + " · " + ly;
   }

   /** Looks the song's lyrics up again (after a "couldn't reach" or a wrong match). */
   public static void reloadLyrics() {
      Track t = track;
      if (t == null) return;
      synchronized (CACHE) {
         CACHE.remove(t.key());
      }
      fetchLyrics(t);
   }

   // ---------------- config ----------------

   public static void load(Properties p) {
      StyleFields.load(NowPlaying.class, "np.", p);
      try {
         scale = MathHelper.clamp(Float.parseFloat(p.getProperty("np.scale", "1.0").trim()), 0.4F, 3.0F);
      } catch (Exception ignored) {
      }
      width = MathHelper.clamp(width, 130, 300);
      skySize = MathHelper.clamp(skySize, 20, 300);
      skyHeight = MathHelper.clamp(skyHeight, 0, 70);
      lyricsOffset = MathHelper.clamp(lyricsOffset, -3000, 3000);
   }

   public static void save(Properties p) {
      StyleFields.save(NowPlaying.class, "np.", p);
      p.setProperty("np.scale", String.valueOf(scale));
   }
}
