package com.voidcyan.client.util;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.libc.LibCStdlib;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * Click Sounds: a sound on every mouse click, in VoidCyan's menus, in every menu, or everywhere. Four built-in
 * sounds go through Minecraft's sound system; your own (.wav / .mp3 / .ogg in .minecraft/voidcyan/clicksounds)
 * are decoded once and played with Java's audio, so they work without a resource pack.
 */
public final class ClickSounds {
   public static final String[] BUILT_IN = {"Mouse Click", "UI Select", "UI Click", "Bubble Click"};
   private static final String[] BUILT_IN_IDS = {"click_mouse", "click_select", "click_ui", "click_bubble"};
   public static final String[] SCOPES = {"VoidCyan Menus", "All Menus", "Everywhere"};
   private static final String[] EXTENSIONS = {".wav", ".mp3", ".ogg"};

   public static boolean enabled = true;
   /** A built-in name or a file name in the folder. */
   public static String sound = "UI Click";
   public static int volume = 70;
   public static int scope = 0;
   public static boolean randomPitch = true;
   public static boolean replaceVanilla = true;

   private static final ExecutorService AUDIO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "VoidCyan-ClickSounds");
      t.setDaemon(true);
      return t;
   });
   private static String[] cachedOptions;
   private static long cachedOptionsAt;
   /** Decoded custom sound (16-bit PCM) and which file / version it came from. */
   private static byte[] pcm;
   private static AudioFormat pcmFormat;
   private static String pcmKey;
   private static final java.util.concurrent.atomic.AtomicInteger PLAYING = new java.util.concurrent.atomic.AtomicInteger();

   private ClickSounds() {
   }

   public static File folder() {
      File runDir = MinecraftClient.getInstance().runDirectory;
      File dir = new File(runDir != null ? runDir : new File("."), "voidcyan/clicksounds");
      if (!dir.exists()) dir.mkdirs();
      return dir;
   }

   /** Built-in sounds, then your files (rescanned at most once a second). */
   public static String[] options() {
      long now = System.currentTimeMillis();
      if (cachedOptions != null && now - cachedOptionsAt < 1000L) return cachedOptions;
      List<String> list = new ArrayList<>(List.of(BUILT_IN));
      File[] files = folder().listFiles();
      if (files != null) {
         java.util.Arrays.sort(files);
         for (File f : files) {
            if (f.isFile() && supported(f.getName())) list.add(f.getName());
         }
      }
      cachedOptions = list.toArray(new String[0]);
      cachedOptionsAt = now;
      return cachedOptions;
   }

   private static boolean supported(String name) {
      String lower = name.toLowerCase();
      for (String ext : EXTENSIONS) if (lower.endsWith(ext)) return true;
      return false;
   }

   public static void step(int dir) {
      String[] opts = options();
      int i = 0;
      for (int k = 0; k < opts.length; k++) if (opts[k].equals(sound)) i = k;
      sound = opts[(i + dir + opts.length) % opts.length];
      play();
   }

   /** Display name: built-ins as is, files without their extension. */
   public static String label() {
      int dot = sound.lastIndexOf('.');
      return builtIn(sound) >= 0 || dot <= 0 ? sound : sound.substring(0, dot);
   }

   private static int builtIn(String name) {
      for (int i = 0; i < BUILT_IN.length; i++) if (BUILT_IN[i].equals(name)) return i;
      return -1;
   }

   public static void openFolder() {
      Util.getOperatingSystem().open(folder());
   }

   /** Pick a sound file, copy it into the folder and use it. */
   public static void upload() {
      AUDIO.execute(() -> {
         String picked;
         try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.mallocPointer(3);
            filters.put(stack.UTF8("*.wav")).put(stack.UTF8("*.mp3")).put(stack.UTF8("*.ogg")).flip();
            picked = TinyFileDialogs.tinyfd_openFileDialog("Pick a click sound", "", filters, "Sounds (wav, mp3, ogg)", false);
         }
         if (picked == null) return;
         try {
            File src = new File(picked);
            if (!supported(src.getName())) return;
            File dst = new File(folder(), src.getName());
            if (!src.getCanonicalFile().equals(dst.getCanonicalFile())) Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            MinecraftClient.getInstance().execute(() -> {
               cachedOptions = null;
               sound = dst.getName();
               pcmKey = null;
               com.voidcyan.client.VoidCyanClient.markConfigDirty();
               play();
            });
         } catch (Exception ignored) {
         }
      });
   }

   // ---- triggers ----

   private static boolean ours(Screen s) {
      return s != null && s.getClass().getName().startsWith("com.voidcyan");
   }

   /** A mouse button went down while a screen is open. */
   public static void onScreenClick(Screen screen) {
      if (!enabled) return;
      if (scope == 0 && !ours(screen)) return;
      play();
   }

   /** A mouse button went down in game (no screen open). */
   public static void onGameClick() {
      if (enabled && scope == 2) play();
   }

   /** Vanilla buttons' own click is skipped where ours already plays. */
   public static boolean replacesVanillaButton() {
      return enabled && replaceVanilla && (scope >= 1 || ours(MinecraftClient.getInstance().currentScreen));
   }

   // ---- playback ----

   public static void play() {
      MinecraftClient mc = MinecraftClient.getInstance();
      float vol = volume / 100.0F;
      if (vol <= 0.0F) return;
      float pitch = randomPitch ? 0.94F + (float)Math.random() * 0.12F : 1.0F;
      int b = builtIn(sound);
      if (b >= 0) {
         SoundEvent ev = SoundEvent.of(Identifier.of("voidcyan", BUILT_IN_IDS[b]));
         mc.getSoundManager().play(PositionedSoundInstance.ui(ev, pitch, vol));
         return;
      }
      File f = new File(folder(), sound);
      if (!f.isFile()) {
         sound = BUILT_IN[2];
         play();
         return;
      }
      // Follows Minecraft's Master and "Music & Sounds" volume like the built-ins do
      float game = mc.options.getSoundVolume(SoundCategory.MASTER);
      float gain = vol * game;
      String key = f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
      AUDIO.execute(() -> playCustom(f, key, gain, pitch));
   }

   private static void playCustom(File f, String key, float gain, float pitch) {
      try {
         if (!key.equals(pcmKey)) {
            pcm = null;
            decode(f);
            pcmKey = key;
         }
         if (pcm == null || PLAYING.get() > 6) return;
         AudioFormat fmt = new AudioFormat(pcmFormat.getSampleRate() * pitch, 16, pcmFormat.getChannels(), true, false);
         Clip clip = AudioSystem.getClip();
         clip.open(fmt, pcm, 0, pcm.length);
         if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl c = (FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = gain <= 0.0001F ? c.getMinimum() : 20.0F * (float)Math.log10(gain);
            c.setValue(MathHelper.clamp(db, c.getMinimum(), c.getMaximum()));
         }
         PLAYING.incrementAndGet();
         clip.addLineListener(e -> {
            if (e.getType() == LineEvent.Type.STOP) {
               clip.close();
               PLAYING.decrementAndGet();
            }
         });
         clip.start();
      } catch (Throwable ignored) {
      }
   }

   /** To 16-bit little-endian PCM: WAV with Java's own reader, OGG with stb_vorbis, MP3 with JLayer. */
   private static void decode(File f) throws Exception {
      String name = f.getName().toLowerCase();
      if (name.endsWith(".wav")) {
         try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
            AudioFormat src = in.getFormat();
            AudioFormat target = new AudioFormat(src.getSampleRate(), 16, src.getChannels(), true, false);
            try (AudioInputStream conv = AudioSystem.getAudioInputStream(target, in)) {
               pcm = conv.readAllBytes();
               pcmFormat = target;
            }
         }
      } else if (name.endsWith(".ogg")) {
         try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer ch = stack.mallocInt(1);
            IntBuffer sr = stack.mallocInt(1);
            ShortBuffer decoded = STBVorbis.stb_vorbis_decode_filename(f.getAbsolutePath(), ch, sr);
            if (decoded == null) throw new IllegalStateException("not a vorbis file");
            try {
               short[] s = new short[decoded.remaining()];
               decoded.get(s);
               pcm = toBytes(s, s.length);
            } finally {
               LibCStdlib.free(decoded);
            }
            pcmFormat = new AudioFormat(sr.get(0), 16, ch.get(0), true, false);
         }
      } else if (name.endsWith(".mp3")) {
         try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            Bitstream bits = new Bitstream(in);
            Decoder decoder = new Decoder();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Header h;
            int rate = 44100, channels = 2;
            while ((h = bits.readFrame()) != null) {
               SampleBuffer buf = (SampleBuffer)decoder.decodeFrame(h, bits);
               rate = buf.getSampleFrequency();
               channels = buf.getChannelCount();
               out.write(toBytes(buf.getBuffer(), buf.getBufferLength()));
               bits.closeFrame();
               // Clicks are short; don't decode minutes of a song by mistake
               if (out.size() > 4 * 44100 * 2 * 2) break;
            }
            bits.close();
            pcm = out.toByteArray();
            pcmFormat = new AudioFormat(rate, 16, channels, true, false);
         }
      }
   }

   private static byte[] toBytes(short[] samples, int count) {
      byte[] bytes = new byte[count * 2];
      ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, 0, count);
      return bytes;
   }

   // ---- config ----

   public static void load(Properties p) {
      enabled = Boolean.parseBoolean(p.getProperty("clickSounds", "true"));
      sound = p.getProperty("clickSound", "UI Click");
      try {
         volume = MathHelper.clamp(Integer.parseInt(p.getProperty("clickSoundVolume", "70").trim()), 0, 100);
         scope = MathHelper.clamp(Integer.parseInt(p.getProperty("clickSoundScopeV2", "0").trim()), 0, SCOPES.length - 1);
      } catch (Exception ignored) {
      }
      randomPitch = Boolean.parseBoolean(p.getProperty("clickSoundRandomPitch", "true"));
      replaceVanilla = Boolean.parseBoolean(p.getProperty("clickSoundReplaceVanilla", "true"));
   }

   public static void save(Properties p) {
      p.setProperty("clickSounds", String.valueOf(enabled));
      p.setProperty("clickSound", sound);
      p.setProperty("clickSoundVolume", String.valueOf(volume));
      p.setProperty("clickSoundScopeV2", String.valueOf(scope));
      p.setProperty("clickSoundRandomPitch", String.valueOf(randomPitch));
      p.setProperty("clickSoundReplaceVanilla", String.valueOf(replaceVanilla));
   }
}
