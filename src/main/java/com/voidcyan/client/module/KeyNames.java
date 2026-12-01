package com.voidcyan.client.module;

import org.lwjgl.glfw.GLFW;

/** Readable names for GLFW key codes, shared by the keybind buttons and the Keybinds HUD. */
public final class KeyNames {
   private KeyNames() {
   }

   /** Codes below Space aren't real keys; the client uses -1 (and some old settings 0) for "not bound". */
   public static boolean unbound(int keyCode) {
      return keyCode < GLFW.GLFW_KEY_SPACE;
   }

   /** The key's name in capitals ("R", "LSHIFT", "F5", "NUM 4"), or {@code none} when it isn't bound. */
   public static String name(int keyCode, String none) {
      if (unbound(keyCode)) return none;
      if (keyCode >= GLFW.GLFW_KEY_F1 && keyCode <= GLFW.GLFW_KEY_F25) return "F" + (keyCode - GLFW.GLFW_KEY_F1 + 1);
      if (keyCode >= GLFW.GLFW_KEY_KP_0 && keyCode <= GLFW.GLFW_KEY_KP_9) return "NUM " + (keyCode - GLFW.GLFW_KEY_KP_0);
      String fixed = switch (keyCode) {
         case GLFW.GLFW_KEY_SPACE -> "SPACE";
         case GLFW.GLFW_KEY_ESCAPE -> "ESC";
         case GLFW.GLFW_KEY_ENTER -> "ENTER";
         case GLFW.GLFW_KEY_TAB -> "TAB";
         case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
         case GLFW.GLFW_KEY_INSERT -> "INSERT";
         case GLFW.GLFW_KEY_DELETE -> "DELETE";
         case GLFW.GLFW_KEY_RIGHT -> "RIGHT";
         case GLFW.GLFW_KEY_LEFT -> "LEFT";
         case GLFW.GLFW_KEY_DOWN -> "DOWN";
         case GLFW.GLFW_KEY_UP -> "UP";
         case GLFW.GLFW_KEY_PAGE_UP -> "PAGE UP";
         case GLFW.GLFW_KEY_PAGE_DOWN -> "PAGE DOWN";
         case GLFW.GLFW_KEY_HOME -> "HOME";
         case GLFW.GLFW_KEY_END -> "END";
         case GLFW.GLFW_KEY_CAPS_LOCK -> "CAPS LOCK";
         case GLFW.GLFW_KEY_SCROLL_LOCK -> "SCROLL LOCK";
         case GLFW.GLFW_KEY_NUM_LOCK -> "NUM LOCK";
         case GLFW.GLFW_KEY_PRINT_SCREEN -> "PRINT SCREEN";
         case GLFW.GLFW_KEY_PAUSE -> "PAUSE";
         case GLFW.GLFW_KEY_KP_DECIMAL -> "NUM .";
         case GLFW.GLFW_KEY_KP_DIVIDE -> "NUM /";
         case GLFW.GLFW_KEY_KP_MULTIPLY -> "NUM *";
         case GLFW.GLFW_KEY_KP_SUBTRACT -> "NUM -";
         case GLFW.GLFW_KEY_KP_ADD -> "NUM +";
         case GLFW.GLFW_KEY_KP_ENTER -> "NUM ENTER";
         case GLFW.GLFW_KEY_KP_EQUAL -> "NUM =";
         case GLFW.GLFW_KEY_LEFT_SHIFT -> "LSHIFT";
         case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCTRL";
         case GLFW.GLFW_KEY_LEFT_ALT -> "LALT";
         case GLFW.GLFW_KEY_LEFT_SUPER -> "LWIN";
         case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RSHIFT";
         case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCTRL";
         case GLFW.GLFW_KEY_RIGHT_ALT -> "RALT";
         case GLFW.GLFW_KEY_RIGHT_SUPER -> "RWIN";
         case GLFW.GLFW_KEY_MENU -> "MENU";
         default -> null;
      };
      if (fixed != null) return fixed;
      // Letters, digits and symbols, as printed on the player's keyboard layout
      String name = GLFW.glfwGetKeyName(keyCode, 0);
      if (name != null && !name.isBlank()) return name.toUpperCase();
      return "KEY " + keyCode;
   }
}
