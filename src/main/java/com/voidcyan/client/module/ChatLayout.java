package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.util.HudScale;

/**
 * "Edit HUD Chat": the chat becomes an Edit HUD element you can drag and resize. Dragging moves it; the corner
 * handles change its size (so more or less text fits), the font stays the same. The box is kept in Edit HUD's layout
 * units (see HudScale) like every other element; the *Px methods turn it into the chat's own screen units.
 */
public final class ChatLayout {
   /** Base box; Edit HUD's scale multiplies it (1.6 = vanilla-ish 320 x 144). */
   public static final int BASE_W = 200;
   public static final int BASE_H = 90;

   private ChatLayout() {
   }

   public static boolean active() {
      return VoidCyanClient.isChatModuleEnabled && VoidCyanClient.chatEditHud;
   }

   public static int width() {
      return Math.max(80, Math.round(BASE_W * VoidCyanClient.chatHudScale));
   }

   public static int height() {
      return Math.max(30, Math.round(BASE_H * VoidCyanClient.chatHudScale));
   }

   public static int x() {
      return VoidCyanClient.chatHudX;
   }

   /** Top of the chat box; -1 means "where vanilla puts it" (bottom-left, above the hotbar). */
   public static int y() {
      if (VoidCyanClient.chatHudY >= 0) return VoidCyanClient.chatHudY;
      return Math.round(HudScale.logicalHeight() - 40.0F / HudScale.k()) - height();
   }

   // ---- the same box in the chat's screen units ----

   public static int xPx() {
      return Math.round(x() * HudScale.k());
   }

   public static int widthPx() {
      return Math.max(40, Math.round(width() * HudScale.k()));
   }

   public static int heightPx() {
      return Math.max(20, Math.round(height() * HudScale.k()));
   }

   /** Vanilla places the chat's bottom line at (window height - 40); this is the height to pass so it lands at our box. */
   public static int anchorHeight() {
      return Math.round((y() + height()) * HudScale.k()) + 40;
   }
}
