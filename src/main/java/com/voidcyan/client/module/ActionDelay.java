package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

/**
 * Action Delay: how long after switching to an item you used it (place / break / attack / use),
 * optionally with your ping. Shown as a short history of cards.
 */
public final class ActionDelay {
   public static final String[] MODES = {"Switch Delay", "Ping", "Combined"};
   private static final String[] LABELS = {"Place", "Break", "Attack", "Use"};
   private static final int[] LABEL_COLORS = {0x55FF55, 0xFFAA00, 0xFF5555, 0x55FFFF};
   private static final int PLACE = 0, BREAK = 1, ATTACK = 2, USE = 3;

   private record Action(int type, ItemStack stack, long delay, int ping, long time) {
   }

   private static final List<Action> HISTORY = new ArrayList<>();
   private static int lastSlot = -1;
   private static long switchTime = 0L;
   private static boolean switchedSinceAction = false;
   private static BlockPos lastBreakPos = null;
   private static long lastBreakTime = 0L;

   private ActionDelay() {
   }

   public static void init() {
      ClientTickEvents.START_CLIENT_TICK.register(mc -> pollSlot());
      UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
         if (world.isClient() && hand == Hand.MAIN_HAND) {
            // Only block placement here; other right clicks are counted once by UseItemCallback
            ItemStack held = player.getStackInHand(hand);
            if (held.getItem() instanceof BlockItem) record(PLACE, held);
         }
         return ActionResult.PASS;
      });
      UseItemCallback.EVENT.register((player, world, hand) -> {
         if (world.isClient() && hand == Hand.MAIN_HAND && !player.getStackInHand(hand).isEmpty()) record(USE, player.getStackInHand(hand));
         return ActionResult.PASS;
      });
      AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
         if (world.isClient()) record(ATTACK, player.getMainHandStack());
         return ActionResult.PASS;
      });
      AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
         // Fires once when you start mining a block; ignore repeats on the same block
         long now = System.currentTimeMillis();
         if (world.isClient() && (!pos.equals(lastBreakPos) || now - lastBreakTime > 1000L)) {
            lastBreakPos = pos.toImmutable();
            lastBreakTime = now;
            record(BREAK, player.getMainHandStack());
         }
         return ActionResult.PASS;
      });
   }

   /** Tracks hotbar switches; checked at the start of each tick and again when an action happens. */
   private static void pollSlot() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) {
         lastSlot = -1;
         return;
      }
      int slot = mc.player.getInventory().getSelectedSlot();
      if (slot != lastSlot) {
         if (lastSlot != -1) {
            switchTime = System.currentTimeMillis();
            switchedSinceAction = true;
         }
         lastSlot = slot;
      }
   }

   private static boolean tracked(int type) {
      return switch (type) {
         case PLACE -> VoidCyanClient.actionDelayPlace;
         case BREAK -> VoidCyanClient.actionDelayBreak;
         case ATTACK -> VoidCyanClient.actionDelayAttack;
         default -> VoidCyanClient.actionDelayUse;
      };
   }

   private static int ping() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.getNetworkHandler() == null) return 0;
      PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
      return e != null ? Math.max(0, e.getLatency()) : 0;
   }

   private static void record(int type, ItemStack held) {
      if (!VoidCyanClient.isActionDelayEnabled || !tracked(type)) return;
      pollSlot();
      long now = System.currentTimeMillis();
      long delay = switchedSinceAction ? now - switchTime : 0L;
      switchedSinceAction = false;
      HISTORY.add(new Action(type, held.copy(), delay, ping(), now));
      while (HISTORY.size() > Math.max(1, VoidCyanClient.actionDelayMaxHistory)) HISTORY.removeFirst();
   }

   private static String valueText(Action a) {
      return switch (VoidCyanClient.actionDelayMode) {
         case 1 -> a.ping() + "ms";
         case 2 -> a.delay() + "ms (" + a.ping() + "ms)";
         default -> a.delay() + "ms";
      };
   }

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      long now = System.currentTimeMillis();
      long life = Math.max(1, VoidCyanClient.actionDelayFadeDelay) * 1000L;
      HISTORY.removeIf(a -> now - a.time() > life);
      List<Action> list = HISTORY;
      if (list.isEmpty() && preview) {
         list = List.of(new Action(PLACE, new ItemStack(net.minecraft.item.Items.OBSIDIAN), 51L, ping(), now - 1000L),
            new Action(ATTACK, new ItemStack(net.minecraft.item.Items.END_CRYSTAL), 120L, ping(), now - 1000L));
      }
      if (list.isEmpty()) return;
      TextRenderer tr = mc.textRenderer;
      boolean icons = VoidCyanClient.actionDelayIcons;
      boolean labels = VoidCyanClient.actionDelayLabels;
      int y = 0;

      for (int i = list.size() - 1; i >= 0; i--) {
         Action a = list.get(i);
         float[] an = preview && HISTORY.isEmpty() ? new float[]{0.0F, 1.0F, 1.0F} : HudCards.anim(VoidCyanClient.actionDelayAnimation, now - a.time(), life - (now - a.time()));
         float fade = an[2];
         if (fade <= 0.01F) continue;
         String value = valueText(a);
         String label = LABELS[a.type()];
         int textX = icons ? 24 : 6;
         int tw = Math.max(tr.getWidth(value), labels ? tr.getWidth(label) : 0);
         int w = Math.max(70, textX + tw + 8);
         int h = labels ? 24 : (icons ? 20 : 14);

         var m = c.getMatrices();
         m.pushMatrix();
         m.translate(an[0], y);
         if (an[1] != 1.0F) {
            m.translate(w / 2.0F, h / 2.0F);
            m.scale(an[1], an[1]);
            m.translate(-w / 2.0F, -h / 2.0F);
         }
         HudCards.card(c, 0, 0, w, h, VoidCyanClient.actionDelayTheme, VoidCyanClient.actionDelayOpacity, fade);
         if (icons && !a.stack().isEmpty()) c.drawItem(a.stack(), 4, (h - 16) / 2);
         int valueRgb = VoidCyanClient.actionDelayDynamicColors
            ? HudCards.latencyColor(VoidCyanClient.actionDelayMode == 1 ? a.ping() : a.delay())
            : 0xFFFFFF;
         if (labels) {
            c.drawTextWithShadow(tr, label, textX, 3, HudCards.text(LABEL_COLORS[a.type()], fade));
            c.drawTextWithShadow(tr, value, textX, 13, HudCards.text(valueRgb, fade));
         } else {
            c.drawTextWithShadow(tr, value, textX, (h - 8) / 2, HudCards.text(valueRgb, fade));
         }
         m.popMatrix();
         y += (int)((h + 3) * Math.max(0.35F, fade));
      }
   }
}
