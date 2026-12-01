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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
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
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.libc.LibCStdlib;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * Short sounds from your own files (.wav / .mp3 / .ogg in a folder under .minecraft/voidcyan): decoded once, then
 * played with Java's audio, so they work without a resource pack. Used by Click Sounds and Hit Sounds.
 */
public final class CustomSound {
   private static final String[] EXTENSIONS = {".wav", ".mp3", ".ogg"};
   private static final ExecutorService AUDIO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "VoidCyan-CustomSound");
      t.setDaemon(true);
      return t;
   });

   private final String folderName;
   private final String pickTitle;
   private String[] cachedFiles;
   private long cachedFilesAt;
   /** Decoded sound (16-bit PCM) and which file / version it came from. */
   private byte[] pcm;
   private AudioFormat pcmFormat;
   private String pcmKey;
   private final AtomicInteger playing = new AtomicInteger();

   /** folderName: under .minecraft/voidcyan; pickTitle: title of the file picker. */
   public CustomSound(String folderName, String pickTitle) {
      this.folderName = folderName;
      this.pickTitle = pickTitle;
   }

   public File folder() {
      File runDir = MinecraftClient.getInstance().runDirectory;
      File dir = new File(runDir != null ? runDir : new File("."), "voidcyan/" + this.folderName);
      if (!dir.exists()) dir.mkdirs();
      return dir;
   }

   public static boolean supported(String name) {
      String lower = name.toLowerCase();
      for (String ext : EXTENSIONS) if (lower.endsWith(ext)) return true;
      return false;
   }

   /** Sound files in the folder, sorted (rescanned at most once a second; dropdowns ask every frame). */
   public String[] files() {
      long now = System.currentTimeMillis();
      if (this.cachedFiles != null && now - this.cachedFilesAt < 1000L) return this.cachedFiles;
      List<String> list = new ArrayList<>();
      File[] files = this.folder().listFiles();
      if (files != null) {
         java.util.Arrays.sort(files);
         for (File f : files) {
            if (f.isFile() && supported(f.getName())) list.add(f.getName());
         }
      }
      this.cachedFiles = list.toArray(new String[0]);
      this.cachedFilesAt = now;
      return this.cachedFiles;
   }

   /** The file of a sound name, or null when it isn't one of the folder's files. */
   public File file(String name) {
      if (name == null || !supported(name)) return null;
      File f = new File(this.folder(), name);
      return f.isFile() ? f : null;
   }

   public void openFolder() {
      Util.getOperatingSystem().open(this.folder());
   }

   /** Pick a sound file, copy it into the folder, then hand its name to onAdded (on the game thread). */
   public void pick(Consumer<String> onAdded) {
      AUDIO.execute(() -> {
         String picked;
         try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.mallocPointer(3);
            filters.put(stack.UTF8("*.wav")).put(stack.UTF8("*.mp3")).put(stack.UTF8("*.ogg")).flip();
            picked = TinyFileDialogs.tinyfd_openFileDialog(this.pickTitle, "", filters, "Sounds (wav, mp3, ogg)", false);
         }
         if (picked == null) return;
         try {
            File src = new File(picked);
            if (!supported(src.getName())) return;
            File dst = new File(this.folder(), src.getName());
            if (!src.getCanonicalFile().equals(dst.getCanonicalFile())) Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            MinecraftClient.getInstance().execute(() -> {
               this.cachedFiles = null;
               this.pcmKey = null;
               onAdded.accept(dst.getName());
            });
         } catch (Exception ignored) {
         }
      });
   }

   /** Plays a file; gain 1 = as recorded (it's multiplied in by the caller with any game volume), pitch 1 = normal. */
   public void play(File f, float gain, float pitch) {
      String key = f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length();
      AUDIO.execute(() -> this.playNow(f, key, gain, pitch));
   }

   private void playNow(File f, String key, float gain, float pitch) {
      try {
         if (!key.equals(this.pcmKey)) {
            this.pcm = null;
            this.decode(f);
            this.pcmKey = key;
         }
         if (this.pcm == null || this.playing.get() > 6) return;
         AudioFormat fmt = new AudioFormat(this.pcmFormat.getSampleRate() * pitch, 16, this.pcmFormat.getChannels(), true, false);
         Clip clip = AudioSystem.getClip();
         clip.open(fmt, this.pcm, 0, this.pcm.length);
         if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl c = (FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = gain <= 0.0001F ? c.getMinimum() : 20.0F * (float)Math.log10(gain);
            c.setValue(MathHelper.clamp(db, c.getMinimum(), c.getMaximum()));
         }
         this.playing.incrementAndGet();
         clip.addLineListener(e -> {
            if (e.getType() == LineEvent.Type.STOP) {
               clip.close();
               this.playing.decrementAndGet();
            }
         });
         clip.start();
      } catch (Throwable ignored) {
      }
   }

   /** To 16-bit little-endian PCM: WAV with Java's own reader, OGG with stb_vorbis, MP3 with JLayer. */
   private void decode(File f) throws Exception {
      String name = f.getName().toLowerCase();
      if (name.endsWith(".wav")) {
         try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
            AudioFormat src = in.getFormat();
            AudioFormat target = new AudioFormat(src.getSampleRate(), 16, src.getChannels(), true, false);
            try (AudioInputStream conv = AudioSystem.getAudioInputStream(target, in)) {
               this.pcm = conv.readAllBytes();
               this.pcmFormat = target;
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
               this.pcm = toBytes(s, s.length);
            } finally {
               LibCStdlib.free(decoded);
            }
            this.pcmFormat = new AudioFormat(sr.get(0), 16, ch.get(0), true, false);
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
               // These are short sounds; don't decode minutes of a song by mistake
               if (out.size() > 4 * 44100 * 2 * 2) break;
            }
            bits.close();
            this.pcm = out.toByteArray();
            this.pcmFormat = new AudioFormat(rate, 16, channels, true, false);
         }
      }
   }

   private static byte[] toBytes(short[] samples, int count) {
      byte[] bytes = new byte[count * 2];
      ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, 0, count);
      return bytes;
   }
}
