package com.voidcyan.client;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

/**
 * With VulkanMod the world is drawn into VulkanMod's own main pass (its swapchain images), not Minecraft's main
 * framebuffer, so effects that read or write the screen (motion blur) have to use VulkanMod's target instead.
 * Reached by reflection so VoidCyan doesn't need VulkanMod to run.
 */
public final class VulkanTarget {
   private VulkanTarget() {
   }

   private static Boolean present;
   private static Method getInstance;
   private static Method getMainPass;
   private static Method getColor;
   private static Method getView;
   private static Method rebind;
   private static Method bindAsTexture;

   /** True when VulkanMod is loaded and its main pass could be reached. */
   public static boolean active() {
      if (present == null) {
         present = false;
         if (FabricLoader.getInstance().isModLoaded("vulkanmod")) {
            try {
               Class<?> renderer = Class.forName("net.vulkanmod.vulkan.Renderer");
               Class<?> pass = Class.forName("net.vulkanmod.vulkan.pass.MainPass");
               getInstance = renderer.getMethod("getInstance");
               getMainPass = renderer.getMethod("getMainPass");
               getColor = pass.getMethod("getColorAttachment");
               getView = pass.getMethod("getColorAttachmentView");
               rebind = pass.getMethod("rebindMainTarget");
               bindAsTexture = pass.getMethod("bindAsTexture");
               present = true;
            } catch (Throwable t) {
               System.err.println("[VoidCyan] VulkanMod found but its main pass isn't reachable: " + t);
            }
         }
      }

      return present;
   }

   private static Object mainPass() throws Exception {
      return getMainPass.invoke(getInstance.invoke(null));
   }

   /** The image VulkanMod is drawing this frame into. */
   public static GpuTexture color() throws Exception {
      return (GpuTexture)getColor.invoke(mainPass());
   }

   public static GpuTextureView view() throws Exception {
      return (GpuTextureView)getView.invoke(mainPass());
   }

   /** Lets the main image be sampled as a texture (ends VulkanMod's main pass for it). */
   public static void bindAsTexture() throws Exception {
      bindAsTexture.invoke(mainPass());
   }

   /** Hands the screen back to VulkanMod's main pass after drawing into it ourselves. */
   public static void rebind() throws Exception {
      rebind.invoke(mainPass());
   }
}
