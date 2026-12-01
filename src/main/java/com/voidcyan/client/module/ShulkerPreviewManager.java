package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.GuiStyle;
import java.util.List;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class ShulkerPreviewManager {
   private static final int COLS = 9;
   private static final int SLOT = 18;
   private static final int TITLE_H = 12;
   private static ItemStack lockedStack = null;
   private static int lockedX;
   private static int lockedY;
   private static boolean lockKeyWasDown = false;
   private static int lockedW;
   private static int lockedH;
   /** Keys held, from the key presses themselves (asking the window can miss them, e.g. with Ixeris). */
   private static final boolean[] HELD = new boolean[GLFW.GLFW_KEY_LAST + 1];

   public static void onKey(int key, int action) {
      if (key >= 0 && key < HELD.length) HELD[key] = action != GLFW.GLFW_RELEASE;
   }

   private static boolean previewWanted() {
      return !VoidCyanClient.shulkerPreviewNeedKey || isDown(VoidCyanClient.shulkerPreviewKey);
   }

   // True while the cursor is over the locked preview; vanilla's slot tooltip is suppressed so the inner item tooltips show
   public static boolean isOverLockedPreview(int mouseX, int mouseY) {
      return lockedStack != null && mouseX >= lockedX - 4 && mouseX < lockedX + lockedW + 4 && mouseY >= lockedY - 4 && mouseY < lockedY + lockedH + 4;
   }

   /** True when the hovered stack is being previewed, so the vanilla tooltip is replaced (it used to cover the preview). */
   public static boolean replacesTooltip(ItemStack hovered) {
      return VoidCyanClient.isShulkerPreviewEnabled && lockedStack == null && isContainer(hovered) && previewWanted();
   }

   public static void clearLock() {
      lockedStack = null;
   }

   private static boolean isContainer(ItemStack stack) {
      if (stack == null || stack.isEmpty()) return false;
      // Empty shulkers have no container component, but should still preview (as empty).
      return stack.get(DataComponentTypes.CONTAINER) != null
         || stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock;
   }

   // Left and right Shift/Ctrl/Alt count as the same key, so either side works.
   private static boolean isDown(int key) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (key < GLFW.GLFW_KEY_SPACE || key >= HELD.length || client.getWindow() == null) return false;
      long window = client.getWindow().getHandle();
      if (HELD[key] || GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS) return true;
      int twin = switch (key) {
         case GLFW.GLFW_KEY_LEFT_SHIFT -> GLFW.GLFW_KEY_RIGHT_SHIFT;
         case GLFW.GLFW_KEY_RIGHT_SHIFT -> GLFW.GLFW_KEY_LEFT_SHIFT;
         case GLFW.GLFW_KEY_LEFT_CONTROL -> GLFW.GLFW_KEY_RIGHT_CONTROL;
         case GLFW.GLFW_KEY_RIGHT_CONTROL -> GLFW.GLFW_KEY_LEFT_CONTROL;
         case GLFW.GLFW_KEY_LEFT_ALT -> GLFW.GLFW_KEY_RIGHT_ALT;
         case GLFW.GLFW_KEY_RIGHT_ALT -> GLFW.GLFW_KEY_LEFT_ALT;
         default -> -1;
      };
      return twin > 0 && (HELD[twin] || GLFW.glfwGetKey(window, twin) == GLFW.GLFW_PRESS);
   }

   // Sits where the tooltip would, kept fully on screen.
   private static int[] previewPos(MinecraftClient client, int mouseX, int mouseY, int w, int h) {
      int sw = client.getWindow().getScaledWidth();
      int sh = client.getWindow().getScaledHeight();
      int x = mouseX + 12;
      int y = mouseY - 12;
      if (x + w + 4 > sw) x = mouseX - 16 - w;
      x = Math.max(4, Math.min(x, sw - w - 4));
      y = Math.max(4, Math.min(y, sh - h - 4));
      return new int[]{x, y};
   }

   public static void render(DrawContext context, ItemStack hovered, int mouseX, int mouseY) {
      if (!VoidCyanClient.isShulkerPreviewEnabled) return;
      MinecraftClient client = MinecraftClient.getInstance();
      boolean previewDown = previewWanted();
      boolean lockDown = isDown(VoidCyanClient.shulkerPreviewLockKey);
      boolean hoveredIsContainer = isContainer(hovered);

      if (lockDown && !lockKeyWasDown) {
         lockedStack = lockedStack != null ? null : (hoveredIsContainer ? hovered.copy() : null);
         if (lockedStack != null) {
            int[] pos = previewPos(client, mouseX, mouseY, COLS * SLOT, TITLE_H + 3 * SLOT);
            lockedX = pos[0];
            lockedY = pos[1];
         }
      }

      lockKeyWasDown = lockDown;

      ItemStack stack = lockedStack != null ? lockedStack : (previewDown && hoveredIsContainer ? hovered : null);
      if (stack == null) return;
      ContainerComponent cc = stack.get(DataComponentTypes.CONTAINER);
      List<ItemStack> items = cc == null ? List.of() : cc.stream().toList();

      int rows = Math.max(3, (items.size() + COLS - 1) / COLS);
      int w = COLS * SLOT;
      int h = TITLE_H + rows * SLOT;
      int[] pos = lockedStack != null ? new int[]{lockedX, lockedY} : previewPos(client, mouseX, mouseY, w, h);
      int x = pos[0];
      int y = pos[1];
      lockedW = w;
      lockedH = h;

      // New root layer: otherwise the inventory's own items (drawn in the same layer) render on top of the preview.
      context.createNewRootLayer();
      GuiStyle.roundedRect(context, x - 4, y - 4, w + 8, h + 8, 4, 0xF0100010);
      GuiStyle.roundedOutline(context, x - 4, y - 4, w + 8, h + 8, 4, 0xFFFFFFFF);
      Text name = stack.getName();
      context.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(name, w).getString(), x + 1, y + 1, 0xFFFFFFFF);

      int gridY = y + TITLE_H;
      for (int i = 0; i < rows * COLS; i++) {
         int sx = x + i % COLS * SLOT;
         int sy = gridY + i / COLS * SLOT;
         context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x30FFFFFF);
      }

      ItemStack tooltipStack = null;
      for (int i = 0; i < items.size(); i++) {
         ItemStack item = items.get(i);
         if (item.isEmpty()) continue;
         int sx = x + i % COLS * SLOT;
         int sy = gridY + i / COLS * SLOT;
         context.drawItem(item, sx + 1, sy + 1);
         context.drawStackOverlay(client.textRenderer, item, sx + 1, sy + 1);
         if (mouseX >= sx && mouseX < sx + SLOT && mouseY >= sy && mouseY < sy + SLOT) {
            tooltipStack = item;
         }
      }

      if (tooltipStack != null) {
         context.drawItemTooltip(client.textRenderer, tooltipStack, mouseX, mouseY);
      }
   }
}
