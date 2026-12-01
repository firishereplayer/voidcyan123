package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.util.Identifier;
import org.jcodec.api.FrameGrab;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.io.FileChannelWrapper;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.jcodec.scale.ColorUtil;
import org.jcodec.scale.Transform;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * Background texture that can be a still image, an animated GIF or an MP4/MOV (H.264) video.
 * Everything is decoded in pure Java (JDK ImageIO for GIFs, jcodec for video) on a background thread;
 * frames are uploaded on the render thread.
 */
public final class AnimatedTexture {
   /** Longest side of decoded video/GIF frames; larger sources are downscaled while converting. */
   private static final int MAX_SIDE = 1280;

   private record Frame(int[] abgr, int width, int height) {
   }

   @NotNull private final String path;
   @NotNull private final String namespace;
   @NotNull private final String idPrefix;
   @Nullable private NativeImageBackedTexture texture;
   @Nullable private Identifier textureId;
   private volatile boolean error;
   @NotNull private final AtomicBoolean running = new AtomicBoolean(false);
   @NotNull private final LinkedBlockingQueue<Frame> frameQueue = new LinkedBlockingQueue<>(3);
   @Nullable private Thread decodeThread;

   /** True when the file could not be decoded (e.g. a video that is not H.264). */
   public boolean failed() {
      return this.error && this.textureId == null;
   }

   public static boolean isVideo(String name) {
      String lower = name.toLowerCase(Locale.ROOT);
      return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".m4v");
   }

   /** Files that play as animations (decoded on a thread) instead of loading as a single image. */
   public static boolean isAnimated(String name) {
      return isVideo(name) || name.toLowerCase(Locale.ROOT).endsWith(".gif");
   }

   public AnimatedTexture(@NotNull String path, @NotNull String namespace, @NotNull String idPrefix) {
      this.path = path;
      this.namespace = namespace;
      this.idPrefix = idPrefix;

      try {
         File file = new File(this.path);
         if (!file.exists()) {
            this.error = true;
         } else if (isAnimated(file.getName())) {
            this.running.set(true);
            boolean video = isVideo(file.getName());
            this.decodeThread = new Thread(() -> {
               try {
                  if (video) this.decodeVideoLoop(file);
                  else this.decodeGifLoop(file);
               } catch (Throwable t) {
                  System.err.println("[VoidCyan] Could not play " + file.getName() + ": " + t);
                  this.error = true;
               }
            }, "voidcyan-anim-decoder");
            this.decodeThread.setDaemon(true);
            this.decodeThread.start();
         } else {
            this.loadStatic();
         }
      } catch (Throwable t) {
         System.err.println("[VoidCyan] Error initializing AnimatedTexture: " + t);
         this.error = true;
      }
   }

   public AnimatedTexture(@NotNull String path, @NotNull String namespace) {
      this(path, namespace, "anim");
   }

   public AnimatedTexture(@NotNull String path) {
      this(path, "minecraft", "anim");
   }

   private void loadStatic() throws Exception {
      NativeImage img = VoidCyanClient.loadAnyImage(this.path);
      this.texture = new NativeImageBackedTexture(null, img);
      this.textureId = Identifier.of(this.namespace, this.idPrefix + "_" + System.currentTimeMillis());
      MinecraftClient.getInstance().getTextureManager().registerTexture(this.textureId, this.texture);
   }

   /** Hands a frame to the render thread, dropping the oldest if it is falling behind. */
   private void publish(Frame f) {
      while (!this.frameQueue.offer(f)) this.frameQueue.poll();
   }

   private boolean sleepUntil(long deadlineNanos) {
      long ms = (deadlineNanos - System.nanoTime()) / 1_000_000L;
      if (ms <= 0L) return this.running.get();
      try {
         Thread.sleep(ms);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         return false;
      }
      return this.running.get();
   }

   // ---- MP4 / MOV (H.264) via jcodec ----

   private void decodeVideoLoop(File file) throws Exception {
      while (this.running.get()) {
         try (FileChannelWrapper ch = NIOUtils.readableChannel(file)) {
            FrameGrab grab = FrameGrab.createFrameGrab(ch);
            DemuxerTrackMeta meta = grab.getVideoTrack().getMeta();
            double fps = meta != null && meta.getTotalDuration() > 0.0 && meta.getTotalFrames() > 0 ? meta.getTotalFrames() / meta.getTotalDuration() : 30.0;
            long frameNanos = (long)(1.0E9 / Math.max(1.0, Math.min(120.0, fps)));
            Transform toRgb = null;
            Picture rgb = null;
            long next = System.nanoTime();
            int frames = 0;
            Picture pic;
            while (this.running.get() && (pic = grab.getNativeFrame()) != null) {
               if (toRgb == null || rgb == null || rgb.getWidth() != pic.getWidth() || rgb.getHeight() != pic.getHeight()) {
                  toRgb = ColorUtil.getTransform(pic.getColor(), ColorSpace.RGB);
                  rgb = Picture.create(pic.getWidth(), pic.getHeight(), ColorSpace.RGB);
               }
               toRgb.transform(pic, rgb);
               this.publish(rgbToFrame(rgb, pic.getCroppedWidth(), pic.getCroppedHeight()));
               frames++;
               next += frameNanos;
               if (!this.sleepUntil(next)) return;
               // If decoding cannot keep up, do not try to catch up with a burst of frames
               if (System.nanoTime() - next > 250_000_000L) next = System.nanoTime();
            }
            if (frames == 0) throw new IllegalStateException("no decodable H.264 frames");
         }
      }
   }

   /** jcodec RGB pictures store interleaved R,G,B bytes offset by -128. */
   private static Frame rgbToFrame(Picture rgb, int srcW, int srcH) {
      byte[] d = rgb.getPlaneData(0);
      int stride = rgb.getWidth() * 3;
      int step = Math.max(1, (Math.max(srcW, srcH) + MAX_SIDE - 1) / MAX_SIDE);
      int w = srcW / step, h = srcH / step;
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         int row = y * step * stride;
         int o = y * w;
         for (int x = 0; x < w; x++) {
            int i = row + x * step * 3;
            int r = d[i] + 128, g = d[i + 1] + 128, b = d[i + 2] + 128;
            out[o + x] = 0xFF000000 | b << 16 | g << 8 | r;
         }
      }
      return new Frame(out, w, h);
   }

   // ---- GIF via the JDK ----

   private void decodeGifLoop(File file) throws Exception {
      try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
         Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
         if (!readers.hasNext()) throw new IllegalStateException("no GIF reader");
         ImageReader reader = readers.next();
         try {
            reader.setInput(in, false);
            int count = reader.getNumImages(true);
            if (count <= 0) throw new IllegalStateException("empty GIF");
            int cw = reader.getWidth(0), ch = reader.getHeight(0);
            // Logical screen size, when present, can be larger than the first frame
            IIOMetadata sm = reader.getStreamMetadata();
            if (sm != null) {
               IIOMetadataNode root = (IIOMetadataNode)sm.getAsTree("javax_imageio_gif_stream_1.0");
               IIOMetadataNode lsd = child(root, "LogicalScreenDescriptor");
               if (lsd != null) {
                  cw = Math.max(cw, Integer.parseInt(lsd.getAttribute("logicalScreenWidth")));
                  ch = Math.max(ch, Integer.parseInt(lsd.getAttribute("logicalScreenHeight")));
               }
            }
            BufferedImage canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            long next = System.nanoTime();
            while (this.running.get()) {
               Graphics2D g = canvas.createGraphics();
               g.setComposite(java.awt.AlphaComposite.Clear);
               g.fillRect(0, 0, cw, ch);
               g.setComposite(java.awt.AlphaComposite.SrcOver);
               for (int i = 0; i < count && this.running.get(); i++) {
                  BufferedImage frame = reader.read(i);
                  IIOMetadataNode root = (IIOMetadataNode)reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                  IIOMetadataNode desc = child(root, "ImageDescriptor");
                  IIOMetadataNode gce = child(root, "GraphicControlExtension");
                  int fx = desc != null ? Integer.parseInt(desc.getAttribute("imageLeftPosition")) : 0;
                  int fy = desc != null ? Integer.parseInt(desc.getAttribute("imageTopPosition")) : 0;
                  int delayCs = gce != null ? Integer.parseInt(gce.getAttribute("delayTime")) : 10;
                  String disposal = gce != null ? gce.getAttribute("disposalMethod") : "none";
                  BufferedImage before = "restoreToPrevious".equals(disposal) ? copy(canvas) : null;

                  g.drawImage(frame, fx, fy, null);
                  this.publish(argbToFrame(canvas));
                  // Browsers treat delays under 20ms as 100ms; do the same so fast GIFs do not spin
                  next += (delayCs < 2 ? 100L : delayCs * 10L) * 1_000_000L;
                  if (!this.sleepUntil(next)) {
                     g.dispose();
                     return;
                  }
                  if (System.nanoTime() - next > 250_000_000L) next = System.nanoTime();

                  if ("restoreToBackgroundColor".equals(disposal)) {
                     g.setComposite(java.awt.AlphaComposite.Clear);
                     g.fillRect(fx, fy, frame.getWidth(), frame.getHeight());
                     g.setComposite(java.awt.AlphaComposite.SrcOver);
                  } else if (before != null) {
                     g.setComposite(java.awt.AlphaComposite.Src);
                     g.drawImage(before, 0, 0, null);
                     g.setComposite(java.awt.AlphaComposite.SrcOver);
                  }
               }
               g.dispose();
               if (count == 1) return; // single frame GIF: nothing to animate
            }
         } finally {
            reader.dispose();
         }
      }
   }

   private static IIOMetadataNode child(IIOMetadataNode root, String name) {
      for (int i = 0; i < root.getLength(); i++) {
         if (root.item(i) instanceof IIOMetadataNode n && n.getNodeName().equals(name)) return n;
      }
      return null;
   }

   private static BufferedImage copy(BufferedImage src) {
      BufferedImage c = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
      c.setData(src.getData());
      return c;
   }

   private static Frame argbToFrame(BufferedImage canvas) {
      int sw = canvas.getWidth(), sh = canvas.getHeight();
      int step = Math.max(1, (Math.max(sw, sh) + MAX_SIDE - 1) / MAX_SIDE);
      int w = sw / step, h = sh / step;
      int[] src = canvas.getRGB(0, 0, sw, sh, null, 0, sw);
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int c = src[y * step * sw + x * step];
            out[y * w + x] = c & 0xFF00FF00 | (c & 0xFF0000) >> 16 | (c & 0xFF) << 16; // ARGB -> ABGR
         }
      }
      return new Frame(out, w, h);
   }

   // ---- render thread ----

   @Nullable
   public Identifier updateAndGetId() {
      if (this.error && this.textureId == null) return null;
      Frame f = null;
      for (Frame n; (n = this.frameQueue.poll()) != null; ) f = n;
      if (f != null) {
         try {
            NativeImage image = this.texture != null ? this.texture.getImage() : null;
            if (image == null || image.getWidth() != f.width() || image.getHeight() != f.height()) {
               if (this.textureId != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(this.textureId);
               image = new NativeImage(Format.RGBA, f.width(), f.height(), false);
               this.texture = new NativeImageBackedTexture(null, image);
               this.textureId = Identifier.of(this.namespace, this.idPrefix);
               MinecraftClient.getInstance().getTextureManager().registerTexture(this.textureId, this.texture);
            }
            // RGBA bytes in memory read as little-endian ABGR ints: copy the whole frame in one go
            MemoryUtil.memIntBuffer(image.imageId(), f.width() * f.height()).put(f.abgr());
            this.texture.upload();
         } catch (Exception e) {
            System.err.println("[VoidCyan] Error updating animated texture: " + e);
         }
      }
      return this.textureId;
   }

   /** Size of the current frame (0 until the first one is decoded). */
   public int width() {
      NativeImage i = this.texture != null ? this.texture.getImage() : null;
      return i == null ? 0 : i.getWidth();
   }

   public int height() {
      NativeImage i = this.texture != null ? this.texture.getImage() : null;
      return i == null ? 0 : i.getHeight();
   }

   public void close() {
      this.running.set(false);
      if (this.decodeThread != null) {
         this.decodeThread.interrupt();
         try {
            this.decodeThread.join(1000L);
         } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
         }
         this.decodeThread = null;
      }
      this.frameQueue.clear();

      if (this.textureId != null) {
         try {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(this.textureId);
         } catch (Exception e) {
            System.err.println("[VoidCyan] Error destroying texture: " + e);
         }
         this.textureId = null;
         this.texture = null;
      } else if (this.texture != null) {
         this.texture.close();
         this.texture = null;
      }
   }
}
