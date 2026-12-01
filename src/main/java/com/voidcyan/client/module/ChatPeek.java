package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.OrderedText;
import net.minecraft.util.math.ColorHelper;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

/**
 * Chat Peek: a hold/toggle key that shows the whole chat (as if it were open) at a set transparency.
 * Chat Heads: the sender's head before the first line of every player message.
 */
public final class ChatPeek {
   public static final String[] MODES = {"Hold", "Toggle"};
   /** Space the head takes before the text. */
   public static final int HEAD_SHIFT = 10;

   private static boolean peeking;
   private static boolean toggled;
   private static boolean wasDown;
   /** Set while ChatHud renders through a DrawContext, so heads can be drawn next to the text. */
   public static DrawContext context;
   /** First line of each player message -> that player's tab entry (weak: lines vanish when chat refreshes). */
   private static final Map<OrderedText, PlayerListEntry> HEADS = new WeakHashMap<>();

   private ChatPeek() {
   }

   /** Dev UI test: turn the peek on or off as if the toggle key was pressed. */
   public static void uiTestPeek(boolean on) {
      VoidCyanClient.chatPeekMode = 1;
      toggled = on;
   }

   public static void tick(MinecraftClient mc) {
      if (mc.player == null) {
         peeking = toggled = wasDown = false;
         return;
      }
      int key = VoidCyanClient.chatPeekKey;
      boolean down = mc.currentScreen == null && key > 0 && GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
      if (VoidCyanClient.chatPeekMode == 1) {
         if (down && !wasDown) toggled = !toggled;
         peeking = toggled;
      } else {
         peeking = down;
      }
      wasDown = down;
   }

   /** True while the peek key shows the chat (only in game, the open chat screen already shows everything). */
   public static boolean peeking() {
      return peeking && MinecraftClient.getInstance().currentScreen == null;
   }

   public static boolean headsOn() {
      return VoidCyanClient.isChatMessageHeadsEnabled;
   }

   public static void rememberHead(OrderedText firstLine, String sender) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.getNetworkHandler() == null || sender == null) return;
      PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(sender);
      if (entry != null) HEADS.put(firstLine, entry);
   }

   /** Wraps the chat backend when peeking (opacity) or when chat heads are on (head + text offset). */
   public static ChatHud.Backend wrap(ChatHud.Backend backend) {
      boolean peek = peeking();
      if (!peek && !headsOn()) return backend;
      float alpha = peek ? Math.max(0.05F, Math.min(1.0F, VoidCyanClient.chatPeekOpacity / 100.0F)) : 1.0F;
      return new Wrapped(backend, alpha, headsOn());
   }

   private record Wrapped(ChatHud.Backend d, float alpha, boolean heads) implements ChatHud.Backend {
      @Override
      public void updatePose(Consumer<Matrix3x2f> consumer) {
         this.d.updatePose(consumer);
      }

      @Override
      public void fill(int x1, int y1, int x2, int y2, int color) {
         int a = (int)((color >>> 24) * this.alpha);
         this.d.fill(x1, y1, x2, y2, a << 24 | color & 0xFFFFFF);
      }

      @Override
      public boolean text(int y, float opacity, OrderedText text) {
         float o = opacity * this.alpha;
         if (!this.heads) return this.d.text(y, o, text);
         PlayerListEntry entry = HEADS.get(text);
         if (entry != null && context != null) {
            PlayerSkinDrawer.draw(context, entry.getSkinTextures(), 0, y, 8, ColorHelper.withAlpha(o, 0xFFFFFFFF));
         }
         this.d.updatePose(m -> m.translate(HEAD_SHIFT, 0.0F));
         boolean r = this.d.text(y, o, text);
         this.d.updatePose(m -> m.translate(-HEAD_SHIFT, 0.0F));
         return r;
      }

      @Override
      public void indicator(int x1, int y1, int x2, int y2, float opacity, MessageIndicator indicator) {
         this.d.indicator(x1, y1, x2, y2, opacity * this.alpha, indicator);
      }

      @Override
      public void indicatorIcon(int x, int y, boolean forceDraw, MessageIndicator indicator, MessageIndicator.Icon icon) {
         this.d.indicatorIcon(x, y, forceDraw, indicator, icon);
      }
   }
}
