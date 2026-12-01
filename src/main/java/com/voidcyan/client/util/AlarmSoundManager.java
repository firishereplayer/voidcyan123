package com.voidcyan.client.util;

import java.awt.Desktop;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.libc.LibCStdlib;

public class AlarmSoundManager {
   public static final String DEFAULT_SOUND = "Default Beep";
   private static final String[] SUPPORTED_EXTENSIONS = new String[]{".mp3", ".wav", ".ogg"};

   public static File getAlarmsDirectory() {
      File runDir = MinecraftClient.getInstance().runDirectory;
      if (runDir == null) {
         runDir = new File(".");
      }
      File dir = new File(runDir, "voidcyan/alarms");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      return dir;
   }

   public static void openFolder() {
      File dir = getAlarmsDirectory();
      try {
         if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(dir);
            return;
         }
      } catch (Exception ignored) {
      }
      try {
         Util.getOperatingSystem().open(dir.toURI());
      } catch (Exception ignored) {
      }
   }

   private static String[] cachedOptions;
   private static long cachedOptionsAt;

   // Settings dropdowns call this several times per frame; rescan the folders at most once a second.
   public static String[] getAlarmOptions() {
      long now = System.currentTimeMillis();
      if (cachedOptions == null || now - cachedOptionsAt > 1000L) {
         cachedOptions = scanAlarmOptions();
         cachedOptionsAt = now;
      }
      return cachedOptions;
   }

   private static String[] scanAlarmOptions() {
      List<String> list = new ArrayList<>();
      list.add(DEFAULT_SOUND);

      scanDirectory(getAlarmsDirectory(), list);
      return list.toArray(new String[0]);
   }

   private static void scanDirectory(File dir, List<String> result) {
      if (dir == null || !dir.exists() || !dir.isDirectory()) return;
      File[] files = dir.listFiles();
      if (files == null) return;
      for (File f : files) {
         if (f.isFile()) {
            String name = f.getName();
            String lower = name.toLowerCase();
            for (String ext : SUPPORTED_EXTENSIONS) {
               if (lower.endsWith(ext)) {
                  if (!result.contains(name)) {
                     result.add(name);
                  }
                  break;
               }
            }
         }
      }
   }

   public static File findAlarmFile(String soundName) {
      if (soundName == null || soundName.isEmpty() || soundName.equalsIgnoreCase(DEFAULT_SOUND)) {
         return null;
      }
      File f = new File(getAlarmsDirectory(), soundName);
      return f.exists() && f.isFile() ? f : null;
   }

   public static void playAlarm(String soundName) {
      File file = findAlarmFile(soundName);
      if (file == null) {
         playDefaultBeep();
         return;
      }

      new Thread(() -> {
         String name = file.getName().toLowerCase();
         // Fast path for standard WAV
         if (name.endsWith(".wav")) {
            try {
               AudioInputStream ais = AudioSystem.getAudioInputStream(file);
               Clip clip = AudioSystem.getClip();
               clip.open(ais);
               clip.start();
               return;
            } catch (Exception ignored) {
            }
         }

         // Pure-Java/bundled decoders: OGG via Minecraft's own stb_vorbis, MP3 via JLayer
         try {
            if (name.endsWith(".ogg")) {
               playOgg(file);
            } else if (name.endsWith(".mp3")) {
               playMp3(file);
            } else {
               throw new IllegalArgumentException("unsupported format");
            }
         } catch (Throwable t) {
            // Could not decode the file: fall back to the built-in beep (rendered on the client thread).
            MinecraftClient.getInstance().execute(AlarmSoundManager::playDefaultBeep);
         }
      }, "VoidCyan-AlarmPlayer").start();
   }

   private static SourceDataLine openLine(int sampleRate, int channels) throws Exception {
      AudioFormat format = new AudioFormat((float)sampleRate, 16, channels, true, false);
      SourceDataLine line = (SourceDataLine)AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, format));
      line.open(format);
      line.start();
      return line;
   }

   private static void writeShorts(SourceDataLine line, short[] samples, int count) {
      byte[] bytes = new byte[count * 2];
      ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, 0, count);
      line.write(bytes, 0, bytes.length);
   }

   private static void playOgg(File file) throws Exception {
      short[] pcm;
      int rate, channels;
      try (MemoryStack stack = MemoryStack.stackPush()) {
         IntBuffer ch = stack.mallocInt(1);
         IntBuffer sr = stack.mallocInt(1);
         ShortBuffer decoded = STBVorbis.stb_vorbis_decode_filename(file.getAbsolutePath(), ch, sr);
         if (decoded == null) throw new IllegalStateException("not a vorbis file");
         try {
            pcm = new short[decoded.remaining()];
            decoded.get(pcm);
         } finally {
            LibCStdlib.free(decoded);
         }
         channels = ch.get(0);
         rate = sr.get(0);
      }
      try (SourceDataLine line = openLine(rate, channels)) {
         writeShorts(line, pcm, pcm.length);
         line.drain();
      }
   }

   private static void playMp3(File file) throws Exception {
      try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
         Bitstream bits = new Bitstream(in);
         Decoder decoder = new Decoder();
         SourceDataLine line = null;
         try {
            Header h;
            while ((h = bits.readFrame()) != null) {
               SampleBuffer out = (SampleBuffer)decoder.decodeFrame(h, bits);
               if (line == null) line = openLine(out.getSampleFrequency(), out.getChannelCount());
               writeShorts(line, out.getBuffer(), out.getBufferLength());
               bits.closeFrame();
            }
            if (line == null) throw new IllegalStateException("no mp3 frames");
            line.drain();
         } finally {
            if (line != null) line.close();
            bits.close();
         }
      }
   }

   public static void playDefaultBeep() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null) {
         SoundEvent sound = (SoundEvent)Registries.SOUND_EVENT.get(Identifier.of("voidcyan", "armor_warning"));
         if (sound != null) {
            client.player.playSound(sound, 1.0F, 1.0F);
         }
      }
   }
}
