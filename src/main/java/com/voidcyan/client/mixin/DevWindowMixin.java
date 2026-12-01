package com.voidcyan.client.mixin;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dev launches only: the game window is created straight on the rectangle saved in run/voidcyan-uitest-window.txt
 * ("x y w h", visible frame, screen pixels), so it never pops up on the main screen first. UiShotTest.placeWindow
 * then sets the exact size once the game is up.
 */
@Mixin(Window.class)
public abstract class DevWindowMixin {
   @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
   private void voidcyan$devWindowSpot(CallbackInfo ci) {
      if (!FabricLoader.getInstance().isDevelopmentEnvironment()) return;
      try {
         java.nio.file.Path f = FabricLoader.getInstance().getGameDir().resolve("voidcyan-uitest-window.txt");
         if (!java.nio.file.Files.exists(f)) return;
         String[] p = java.nio.file.Files.readString(f).trim().split("\\s+");
         int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]);
         // GLFW_POSITION_X / GLFW_POSITION_Y (GLFW 3.4): where the client area goes; leave room for the title bar
         GLFW.glfwWindowHint(0x0002000E, x + 1);
         GLFW.glfwWindowHint(0x0002000F, y + 31);
      } catch (Exception ignored) {
      }
   }

   /** The saved rectangle, or null outside dev launches or without the file. */
   private static int[] voidcyan$devRect() {
      if (!FabricLoader.getInstance().isDevelopmentEnvironment()) return null;
      try {
         java.nio.file.Path f = FabricLoader.getInstance().getGameDir().resolve("voidcyan-uitest-window.txt");
         if (!java.nio.file.Files.exists(f)) return null;
         String[] p = java.nio.file.Files.readString(f).trim().split("\\s+");
         return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])};
      } catch (Exception ignored) {
         return null;
      }
   }

   /** Created at the saved size too (client area: the frame less the borders and title bar). */
   @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false), index = 0)
   private int voidcyan$devWidth(int w) {
      int[] r = voidcyan$devRect();
      return r == null ? w : Math.max(320, r[2] - 2);
   }

   @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false), index = 1)
   private int voidcyan$devHeight(int h) {
      int[] r = voidcyan$devRect();
      return r == null ? h : Math.max(240, r[3] - 32);
   }
}
