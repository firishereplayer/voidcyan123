package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Ground Distance: how many blocks you are above the first solid block straight below you. */
public final class GroundDistance {
   private GroundDistance() {
   }

   /** Distance from the feet to the top of the block below, or -1 when there is only void below. */
   public static double distance() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return -1.0;
      Vec3d feet = mc.player.getEntityPos();
      Vec3d end = new Vec3d(feet.x, mc.world.getBottomY() - 1, feet.z);
      BlockHitResult hit = mc.world.raycast(new RaycastContext(feet.add(0.0, 0.01, 0.0), end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
      if (hit.getType() == HitResult.Type.MISS) return -1.0;
      return Math.max(0.0, feet.y - hit.getPos().y);
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      double d = distance();
      if (!preview && VoidCyanClient.groundDistOnlyInAir && mc.player.isOnGround()) return;
      String num = d < 0.0 ? "Void" : String.format("%." + Math.max(0, Math.min(2, VoidCyanClient.groundDistDecimals)) + "f", d);
      String text = (VoidCyanClient.groundDistLabel ? "Ground: " : "") + num + (d < 0.0 ? "" : " blocks");
      int rgb = 0xFFFFFF;
      if (VoidCyanClient.groundDistColors) {
         // Fall damage starts after 3 blocks: green safe, yellow hurts, red dangerous / void
         rgb = d < 0.0 || d > 20.0 ? 0xFF5555 : d > 3.0 ? 0xFFFF55 : 0x55FF55;
      }
      TextRenderer tr = mc.textRenderer;
      int w = tr.getWidth(text) + 12;
      HudCards.card(c, 0, 0, w, 18, VoidCyanClient.groundDistTheme, VoidCyanClient.groundDistOpacity, 1.0F);
      c.drawTextWithShadow(tr, text, 6, 5, 0xFF000000 | rgb);
   }
}
