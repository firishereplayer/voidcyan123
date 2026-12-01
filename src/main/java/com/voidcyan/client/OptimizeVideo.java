package com.voidcyan.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.render.ChunkBuilderMode;
import net.minecraft.particle.ParticlesMode;

/**
 * Optimize tab: Video Boost. Sets the vanilla video options that cost the most frames to their cheap values and
 * remembers what they were, so Restore puts every one of them back.
 */
public final class OptimizeVideo {
   private OptimizeVideo() {}

   /** The video options as they were before the boost ("key=value;..."); empty = not boosted. Saved with the config. */
   public static String backup = "";

   public static boolean boosted() {
      return !backup.isEmpty();
   }

   private static String capture(GameOptions o) {
      return "ao=" + o.getAo().getValue()
         + ";leaves=" + o.getCutoutLeaves().getValue()
         + ";transparency=" + o.getImprovedTransparency().getValue()
         + ";blend=" + o.getBiomeBlendRadius().getValue()
         + ";shadows=" + o.getEntityShadows().getValue()
         + ";particles=" + o.getParticles().getValue().name()
         + ";clouds=" + o.getCloudRenderMode().getValue().name()
         + ";builder=" + o.getChunkBuilderMode().getValue().name()
         + ";vsync=" + o.getEnableVsync().getValue()
         + ";maxfps=" + o.getMaxFps().getValue()
         + ";blur=" + o.getMenuBackgroundBlurriness().getValue()
         + ";vignette=" + o.getVignette().getValue()
         + ";preset=" + o.getPreset().getValue().name();
   }

   /** Applies the cheap values. Returns false when there is no client to apply them to. */
   public static boolean apply() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.options == null) return false;
      GameOptions o = mc.options;
      if (backup.isEmpty()) backup = capture(o);
      try {
         o.getPreset().setValue(GraphicsMode.CUSTOM);
         o.getAo().setValue(false);
         o.getCutoutLeaves().setValue(false);
         o.getImprovedTransparency().setValue(false);
         o.getBiomeBlendRadius().setValue(0);
         o.getEntityShadows().setValue(false);
         if (o.getParticles().getValue() == ParticlesMode.ALL) o.getParticles().setValue(ParticlesMode.DECREASED);
         o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
         o.getChunkBuilderMode().setValue(ChunkBuilderMode.NONE);
         o.getEnableVsync().setValue(false);
         o.getMaxFps().setValue(260);
         o.getMenuBackgroundBlurriness().setValue(0);
         o.getVignette().setValue(false);
      } catch (RuntimeException ignored) {
         // an option another mod replaced: the rest still applied
      }
      finish(mc);
      return true;
   }

   /** Puts back what {@link #apply} changed. Returns false when there was nothing to restore. */
   public static boolean restore() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.options == null || backup.isEmpty()) return false;
      GameOptions o = mc.options;
      for (String part : backup.split(";")) {
         int eq = part.indexOf('=');
         if (eq <= 0) continue;
         String k = part.substring(0, eq);
         String v = part.substring(eq + 1);
         try {
            switch (k) {
               case "ao" -> o.getAo().setValue(Boolean.parseBoolean(v));
               case "leaves" -> o.getCutoutLeaves().setValue(Boolean.parseBoolean(v));
               case "transparency" -> o.getImprovedTransparency().setValue(Boolean.parseBoolean(v));
               case "blend" -> o.getBiomeBlendRadius().setValue(Integer.parseInt(v));
               case "shadows" -> o.getEntityShadows().setValue(Boolean.parseBoolean(v));
               case "particles" -> o.getParticles().setValue(ParticlesMode.valueOf(v));
               case "clouds" -> o.getCloudRenderMode().setValue(CloudRenderMode.valueOf(v));
               case "builder" -> o.getChunkBuilderMode().setValue(ChunkBuilderMode.valueOf(v));
               case "vsync" -> o.getEnableVsync().setValue(Boolean.parseBoolean(v));
               case "maxfps" -> o.getMaxFps().setValue(Integer.parseInt(v));
               case "blur" -> o.getMenuBackgroundBlurriness().setValue(Integer.parseInt(v));
               case "vignette" -> o.getVignette().setValue(Boolean.parseBoolean(v));
               case "preset" -> o.getPreset().setValue(GraphicsMode.valueOf(v));
               default -> {}
            }
         } catch (RuntimeException ignored) {
            // a value this version no longer knows: leave that option as it is
         }
      }
      backup = "";
      finish(mc);
      return true;
   }

   private static void finish(MinecraftClient mc) {
      mc.options.write();
      if (mc.world != null && mc.worldRenderer != null) mc.worldRenderer.reload();
   }
}
