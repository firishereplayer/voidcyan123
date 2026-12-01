package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.EditHudScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

public class TargetHudRenderer {
   private static final Map<UUID, Integer> totemPops = new HashMap<>();
   private static final Map<UUID, TargetHudRenderer.TrackedItems> trackedItems = new HashMap<>();
   private static final Map<UUID, Integer> totemOverrides = new HashMap<>();
   private static final Map<UUID, Integer> windChargesUsed = new HashMap<>();
   private static float animProgress = 0.0F;
   private static LivingEntity stickyTarget = null;
   private static long stickyLastSeen = 0L;

   public static void onPearlThrown(double x, double y, double z) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null && client.player != null) {
         PlayerEntity closest = null;
         double closestDist = 16.0;

         for (PlayerEntity player : client.world.getPlayers()) {
            double dx = player.getX() - x;
            double dy = player.getEyeY() - y;
            double dz = player.getZ() - z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < closestDist) {
               closestDist = distSq;
               closest = player;
            }
         }

         if (closest != null && closest != client.player) {
            TargetHudRenderer.TrackedItems tracked = trackedItems.get(closest.getUuid());
            if (tracked != null) {
               int current = tracked.knownCounts.getOrDefault(Items.ENDER_PEARL, 0);
               if (current > 0) {
                  tracked.knownCounts.put(Items.ENDER_PEARL, current - 1);
               }
            }
         }
      }
   }

   public static void render(DrawContext context) {
      render(context, VoidCyanClient.targetHudX, VoidCyanClient.targetHudY, VoidCyanClient.targetHudScale);
   }

   // ---- shared look (the settings windows': see HudPaint) ----

   private static final int RED = 0xFFFF5A5A;
   private static final int GOLD = 0xFFFFD166;
   private static final char[][] HEART = {
      ".##.##.".toCharArray(),
      "#######".toCharArray(),
      "#######".toCharArray(),
      ".#####.".toCharArray(),
      "..###..".toCharArray(),
      "...#...".toCharArray()
   };
   /** The last target, so the card can fade out instead of vanishing. */
   private static LivingEntity lastShown;

   // Health on the cards eases toward the real value; a lighter "trail" waits a moment after a hit, then drains after it
   private static int healthFor = Integer.MIN_VALUE;
   private static float shownHealth, lagHealth, prevHealth;
   private static long lagHoldUntil, lastHealthFrame;

   private static void updateHealth(LivingEntity t) {
      long now = System.currentTimeMillis();
      float dt = lastHealthFrame == 0L ? 0.0F : Math.min(0.1F, (now - lastHealthFrame) / 1000.0F);
      lastHealthFrame = now;
      float h = Math.max(0.0F, t.getHealth());
      if (t.getId() != healthFor) {
         healthFor = t.getId();
         shownHealth = lagHealth = prevHealth = h;
         return;
      }
      if (h < prevHealth - 0.01F) lagHoldUntil = now + 450L;
      prevHealth = h;
      shownHealth += (h - shownHealth) * (1.0F - (float)Math.exp(-dt * 14.0F));
      if (shownHealth > lagHealth) lagHealth = shownHealth;
      else if (now > lagHoldUntil) lagHealth = Math.max(shownHealth, lagHealth - dt * Math.max(5.0F, (lagHealth - shownHealth) * 3.0F));
   }

   /** Green when healthy, through yellow, to red when low (soft tones that sit well on the dark panel). */
   private static int healthColor(float pct) {
      return pct > 0.5F ? HudPaint.mix(0xFFFFD166, 0xFF7EE2A0, (pct - 0.5F) * 2.0F) : HudPaint.mix(RED, 0xFFFFD166, pct * 2.0F);
   }

   private static String hp(float v) {
      return Math.abs(v - Math.round(v)) < 0.05F ? String.valueOf(Math.round(v)) : String.format("%.1f", v);
   }

   /** Health bar: the health, then the damage trail, then the empty track, side by side. */
   private static void healthBar(DrawContext c, int x, int y, int w, int h, float max, float a) {
      float pct = Math.clamp(shownHealth / Math.max(1.0F, max), 0.0F, 1.0F);
      float lag = Math.max(pct, Math.clamp(lagHealth / Math.max(1.0F, max), 0.0F, 1.0F));
      HudPaint.bar(c, x, y, w, h, new float[]{pct, lag, 1.0F},
         new int[]{HudPaint.alpha(healthColor(pct), a), HudPaint.alpha(HudPaint.text(), a * 0.55F), HudPaint.alpha(HudPaint.track(), a)});
   }

   private static int winChance(MinecraftClient client, LivingEntity target) {
      float myScore = client.player.getHealth() + client.player.getArmor() * 4;
      int myGapples = 0;
      for (int i = 0; i < client.player.getInventory().size(); i++) {
         ItemStack stack = client.player.getInventory().getStack(i);
         if (stack.getItem() == Items.GOLDEN_APPLE || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE) myGapples += stack.getCount();
      }
      myScore += myGapples * 4;
      float targetScore = target.getHealth() + target.getArmor() * 4;
      int targetGapples = 0;
      for (ItemStack hand : new ItemStack[]{target.getMainHandStack(), target.getOffHandStack()}) {
         if (hand.getItem() == Items.GOLDEN_APPLE || hand.getItem() == Items.ENCHANTED_GOLDEN_APPLE) targetGapples += hand.getCount();
      }
      targetScore += targetGapples * 4;
      return myScore + targetScore > 0.0F ? Math.round(myScore / (myScore + targetScore) * 100.0F) : 50;
   }

   public static void renderAboveHead(DrawContext context) {
      if (!VoidCyanClient.isTargetHudEnabled) {
         return;
      }
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null) {
         return;
      }

      LivingEntity target = getCurrentTarget();
      if (target == null) {
         return;
      }

      // If in edit/menu screen, don't project onto player if camera is first person
      if (target == client.player && client.options.getPerspective().isFirstPerson()) {
         return;
      }

      double ex = target.getX();
      double ey = target.getY() + target.getHeight() + 0.35;
      double ez = target.getZ();

      Vec3d projected = client.gameRenderer.project(new Vec3d(ex, ey, ez));
      if (projected == null || projected.z <= 0.0 || projected.z > 1.0) {
         return;
      }

      int screenW = client.getWindow().getScaledWidth();
      int screenH = client.getWindow().getScaledHeight();
      int screenX = (int)((projected.x * 0.5 + 0.5) * screenW);
      int screenY = (int)((1.0 - (projected.y * 0.5 + 0.5)) * screenH);

      if (screenX < -100 || screenX > screenW + 100 || screenY < -100 || screenY > screenH + 100) {
         return;
      }

      double dx = ex - client.gameRenderer.getCamera().getCameraPos().x;
      double dy = ey - client.gameRenderer.getCamera().getCameraPos().y;
      double dz = ez - client.gameRenderer.getCamera().getCameraPos().z;
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      float baseScale = (float)Math.clamp(1.0 - (dist - 3.0) * 0.035, 0.45, 0.9);
      float scale = baseScale * VoidCyanClient.targetHudAboveHeadScale;
      updateHealth(target);

      String distStr = String.format("%.1fm", dist);
      int totalW = miniWidth(target, distStr);
      int totalH = MINI_H;

      int drawX = screenX - (int)(totalW * scale / 2f);
      int drawY = screenY - (int)(totalH * scale);

      context.getMatrices().pushMatrix();
      context.getMatrices().translate(drawX + totalW * scale / 2f, drawY + totalH * scale / 2f);
      context.getMatrices().scale(scale, scale);
      context.getMatrices().translate(-(totalW / 2f), -(totalH / 2f));
      drawMini(context, target, distStr);
      context.getMatrices().popMatrix();
   }

   private static final int MINI_H = 30;
   private static final int CARD_W = 160;

   /** Width of the small card above the enemy's head. */
   private static int miniWidth(LivingEntity target, String distStr) {
      var tr = MinecraftClient.getInstance().textRenderer;
      return Math.max(tr.getWidth(nicked(target.getName().getString())) + 8 + tr.getWidth(distStr), 72) + 12;
   }

   /** The small card above the enemy's head (name, distance, health), its top-left at 0, 0. */
   private static void drawMini(DrawContext context, LivingEntity target, String distStr) {
      var tr = MinecraftClient.getInstance().textRenderer;
      String name = nicked(target.getName().getString());
      String hpStr = hp(target.getHealth());
      int distW = tr.getWidth(distStr);
      int hpW = tr.getWidth(hpStr) + 10;
      int pad = 6;
      int totalW = miniWidth(target, distStr);

      float hurt = target.hurtTime > 0 ? target.hurtTime / 10.0F : 0.0F;
      HudPaint.panel(context, 0, 0, totalW, MINI_H, 6, HudPaint.panel(232), HudPaint.mix(HudPaint.hairline(1.0F), RED, hurt * 0.8F));
      HudPaint.text(context, tr, name, pad, 6, HudPaint.text(), true);
      HudPaint.text(context, tr, distStr, totalW - pad - distW, 6, HudPaint.muted(), true);

      int hc = healthColor(target.getHealth() / Math.max(1.0F, target.getMaxHealth()));
      healthBar(context, pad, 20, totalW - pad * 2 - hpW - 4, 4, target.getMaxHealth(), 1.0F);
      com.voidcyan.client.screen.GuiStyle.glyph(context, totalW - pad - hpW, 19, 1, HEART, hc);
      HudPaint.text(context, tr, hpStr, totalW - pad - hpW + 10, 18, HudPaint.text(), true);
   }

   // ---- preview (the settings screen draws the cards with you as the target) ----

   private static final float PREVIEW_GAP = 8.0F;

   /** Size the preview takes at full scale: the card, and the above-head card under it when that is on. */
   public static int previewHeight() {
      MinecraftClient client = MinecraftClient.getInstance();
      int h = getHudHeight();
      if (client.player != null && VoidCyanClient.targetHudAboveHead) h += (int)Math.ceil(PREVIEW_GAP + MINI_H * VoidCyanClient.targetHudAboveHeadScale);
      return h;
   }

   /** Draws the preview centered in a row w wide, top at 0 (in the current matrices). */
   public static void renderPreview(DrawContext context, int w) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null) {
         var tr = client.textRenderer;
         String s = "Join a world to see the preview";
         HudPaint.text(context, tr, s, (w - tr.getWidth(s)) / 2, getHudHeight() / 2 - 4, HudPaint.muted(), true);
         return;
      }
      LivingEntity t = client.player;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate((w - CARD_W) / 2.0F, 0.0F);
      drawCard(context, client, t, 1.0F, true, 0, 0, 1.0F, 1.0F);
      context.getMatrices().popMatrix();
      if (VoidCyanClient.targetHudAboveHead) {
         String distStr = "3.0m";
         float s = VoidCyanClient.targetHudAboveHeadScale;
         int mw = miniWidth(t, distStr);
         context.getMatrices().pushMatrix();
         context.getMatrices().translate((w - mw * s) / 2.0F, getHudHeight() + PREVIEW_GAP);
         context.getMatrices().scale(s, s);
         drawMini(context, t, distStr);
         context.getMatrices().popMatrix();
      }
   }

   public static void render(DrawContext context, int targetX, int targetY, float scale) {
      if (!VoidCyanClient.isTargetHudEnabled) {
         animProgress = 0.0F;
         lastShown = null;
         return;
      }
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null) return;
      LivingEntity target = getCurrentTarget();
      if (target != null) {
         lastShown = target;
         animProgress = animProgress + (1.0F - animProgress) * 0.18F;
         if (animProgress > 0.999F) animProgress = 1.0F;
      } else {
         animProgress = animProgress - animProgress * 0.1F;
         if (animProgress < 0.001F) animProgress = 0.0F;
      }
      LivingEntity t = target != null ? target : lastShown;
      if (animProgress <= 0.0F || t == null) {
         if (animProgress <= 0.0F) lastShown = null;
         return;
      }

      float popScale = Math.max(0.001F, easeOutBack(animProgress));
      float a = Math.clamp(animProgress, 0.0F, 1.0F);
      float cx = CARD_W / 2.0F;
      float cy = getHudHeight() / 2.0F;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(cx, cy);
      context.getMatrices().scale(popScale, popScale);
      context.getMatrices().translate(-cx, -cy);
      drawCard(context, client, t, a, false, targetX, targetY, scale, popScale);
      context.getMatrices().popMatrix();
   }

   /**
    * The card (panel, portrait, name, health, armor), top-left at 0, 0 of the current matrices. On the HUD the portrait
    * is placed from targetX/Y, scale and popScale; in the preview it is placed through the matrices.
    */
   private static void drawCard(DrawContext context, MinecraftClient client, LivingEntity t, float a, boolean preview, int targetX, int targetY,
      float scale, float popScale) {
      var tr = client.textRenderer;
      int width = CARD_W;
      int height = getHudHeight();
      float cx = width / 2.0F;
      float cy = height / 2.0F;

      // Panel like the settings windows; on a hit its hairline and the portrait blush red for a moment
      float hurt = t.hurtTime > 0 ? t.hurtTime / 10.0F : 0.0F;
      HudPaint.panel(context, 0, 0, width, height, 8, HudPaint.alpha(HudPaint.panel(240), a),
         HudPaint.alpha(HudPaint.mix(HudPaint.hairline(1.0F), RED, hurt * 0.8F), a));

      int px = 6, py = 6, pw = 34, ph = height - 12;
      HudPaint.rect(context, px, py, pw, ph, 6, HudPaint.alpha(HudPaint.mix(HudPaint.field(1.0F), 0x50FF4040, hurt), a));
      int modelSize = Math.round(ph * 0.46F);
      if (preview) {
         // In a menu the matrices hold the whole placement: map the portrait's corners through them
         var m = context.getMatrices();
         org.joml.Vector2f p0 = m.transformPosition(px, py, new org.joml.Vector2f());
         org.joml.Vector2f p1 = m.transformPosition(px + pw, py + ph, new org.joml.Vector2f());
         float k = (float)Math.hypot(m.m00(), m.m01());
         InventoryScreen.drawEntity(context, Math.round(p0.x), Math.round(p0.y), Math.round(p1.x), Math.round(p1.y),
            Math.max(1, Math.round(modelSize * k)), 0.0625F, 0.0F, 0.0F, t);
      } else {
         float hudScale = scale * popScale;
         int screenBaseX = (int)(targetX + cx * scale - cx * hudScale);
         int screenBaseY = (int)(targetY + cy * scale - cy * hudScale);
         // addEntity ignores the GUI matrix: convert from HUD space to vanilla GUI pixels.
         float hk = com.voidcyan.client.util.HudScale.k();
         InventoryScreen.drawEntity(
            context,
            Math.round((screenBaseX + px * hudScale) * hk), Math.round((screenBaseY + py * hudScale) * hk),
            Math.round((screenBaseX + (px + pw) * hudScale) * hk), Math.round((screenBaseY + (py + ph) * hudScale) * hk),
            Math.max(1, Math.round(modelSize * hk)), 0.0625F, 0.0F, 0.0F, t
         );
      }

      int tx = 47;
      int right = width - 8;
      // Name and distance
      String distStr = preview ? "3.0m" : String.format("%.1fm", client.player.distanceTo(t));
      int distW = tr.getWidth(distStr);
      String name = nicked(t.getName().getString());
      while (tr.getWidth(name) > right - tx - distW - 6 && name.length() > 1) name = name.substring(0, name.length() - 1);
      HudPaint.text(context, tr, name, tx, 7, HudPaint.alpha(HudPaint.text(), a), true);
      HudPaint.text(context, tr, distStr, right - distW, 7, HudPaint.alpha(HudPaint.muted(), a), true);

      // Health (heart, number, absorption) and the win chance
      updateHealth(t);
      float max = Math.max(1.0F, t.getMaxHealth());
      com.voidcyan.client.screen.GuiStyle.glyph(context, tx, 19, 1, HEART, HudPaint.alpha(healthColor(t.getHealth() / max), a));
      String hpStr = hp(t.getHealth());
      HudPaint.text(context, tr, hpStr, tx + 10, 18, HudPaint.alpha(HudPaint.text(), a), true);
      float absorb = t.getAbsorptionAmount();
      if (absorb > 0.0F) HudPaint.text(context, tr, "+" + hp(absorb), tx + 13 + tr.getWidth(hpStr), 18, HudPaint.alpha(GOLD, a), true);
      if (t != client.player || preview) {
         int win = winChance(client, t);
         int winCol = win < 40 ? RED : win < 60 ? GOLD : 0xFF7EE2A0;
         String winStr = win + "%";
         int ww = tr.getWidth(winStr);
         HudPaint.text(context, tr, winStr, right - ww, 18, HudPaint.alpha(winCol, a), true);
         HudPaint.text(context, tr, "Win", right - ww - 4 - tr.getWidth("Win"), 18, HudPaint.alpha(HudPaint.muted(), a), true);
      }

      int barW = right - tx;
      healthBar(context, tx, 30, barW, 4, max, a);
      if (absorb > 0.0F) {
         context.fill(tx + 2, 28, tx + 2 + Math.max(1, Math.round((barW - 4) * Math.min(1.0F, absorb / max))), 29, HudPaint.alpha(GOLD, a));
      }

      if (VoidCyanClient.targetHudShowArmor) {
         // Armor, a small gap, both hands; empty slots stay as faint fields so the row keeps its shape
         EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
         for (int i = 0; i < slots.length; i++) {
            int ix = tx + i * 17 + (i >= 4 ? 3 : 0);
            int iy = 42;
            HudPaint.rect(context, ix - 1, iy - 1, 18, 18, 4, HudPaint.field(a));
            ItemStack stack = t.getEquippedStack(slots[i]);
            if (stack.isEmpty()) continue;
            context.drawItem(stack, ix, iy);
            context.drawStackOverlay(tr, stack, ix, iy);
            if (VoidCyanClient.targetHudShowArmorDurability && stack.isDamageable() && i < 4) {
               float pct = (float)(stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
               int durColor = pct < 0.25F ? RED : pct < 0.5F ? 0xFFFFA45C : pct < 0.75F ? GOLD : HudPaint.muted();
               String pctText = (int)(pct * 100.0F) + "%";
               context.getMatrices().pushMatrix();
               context.getMatrices().translate(ix + 8, iy - 5);
               context.getMatrices().scale(0.5F, 0.5F);
               HudPaint.text(context, tr, pctText, -tr.getWidth(pctText) / 2, 0, HudPaint.alpha(durColor, a), true);
               context.getMatrices().popMatrix();
            }
         }
      }
   }

   private static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return 1.0F + c3 * (float)Math.pow(t - 1.0F, 3.0) + c1 * (float)Math.pow(t - 1.0F, 2.0);
   }

   private static int withAlpha(int rgb, int alpha) {
      alpha = Math.max(0, Math.min(255, alpha));
      return alpha << 24 | rgb & 16777215;
   }

   /** All of this item the player carries. The inventory's slots already include the armor and the offhand (slot 40), so nothing is added twice. */
   public static int countItem(PlayerEntity player, Item item) {
      int count = 0;

      for (int i = 0; i < player.getInventory().size(); i++) {
         ItemStack stack = player.getInventory().getStack(i);
         if (stack.isOf(item)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   public static int countHealthPots(PlayerEntity player) {
      int count = 0;

      // The inventory's slots include the offhand already
      for (int i = 0; i < player.getInventory().size(); i++) {
         if (isInstantHealthPotion(player.getInventory().getStack(i))) {
            count++;
         }
      }

      return count;
   }

   private static boolean isInstantHealthPotion(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else if (!stack.isOf(Items.SPLASH_POTION) && !stack.isOf(Items.LINGERING_POTION) && !stack.isOf(Items.POTION)) {
         return false;
      } else {
         PotionContentsComponent contents = (PotionContentsComponent)stack.get(DataComponentTypes.POTION_CONTENTS);
         return contents == null
            ? false
            : StreamSupport.<StatusEffectInstance>stream(contents.getEffects().spliterator(), false)
               .anyMatch(e -> e.getEffectType().equals(StatusEffects.INSTANT_HEALTH));
      }
   }

   public static void trackNearbyPlayers() {
      for (PlayerEntity player : getPlayersInTrackingRange()) {
         UUID id = player.getUuid();
         TargetHudRenderer.TrackedItems tracked = trackedItems.get(id);
         if (tracked == null) {
            trackedItems.put(id, new TargetHudRenderer.TrackedItems(player));
         } else {
            int oldWindCharges = tracked.count(Items.WIND_CHARGE);
            tracked.update(player);
            int newWindCharges = tracked.count(Items.WIND_CHARGE);
            if (newWindCharges < oldWindCharges) {
               windChargesUsed.merge(id, oldWindCharges - newWindCharges, Integer::sum);
            }
         }
      }
   }

   public static List<PlayerEntity> getPlayersInTrackingRange() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null && client.world != null) {
         if (!(client.currentScreen instanceof EditHudScreen)) {
            List<PlayerEntity> players = new ArrayList<>();

            for (PlayerEntity player : client.world.getPlayers()) {
               if (player != client.player && player.isAlive()) {
                  players.add(player);
               }
            }

            players.sort(Comparator.comparingDouble(client.player::distanceTo));
            return players;
         } else {
            return List.of(client.player);
         }
      } else {
         return List.of();
      }
   }

   public static int getTrackedItemCount(PlayerEntity player, Item item) {
      UUID id = player.getUuid();
      TargetHudRenderer.TrackedItems tracked = trackedItems.get(id);
      int currentTracked = tracked != null ? tracked.count(item) : countItem(player, item);
      if (item == Items.TOTEM_OF_UNDYING && totemOverrides.containsKey(id)) {
         int overrideCount = totemOverrides.get(id);
         if (currentTracked > overrideCount) {
            totemOverrides.remove(id);
            return currentTracked;
         } else {
            return overrideCount;
         }
      } else {
         return currentTracked;
      }
   }

   public static void recordTotemPop(PlayerEntity player) {
      if (player != null) {
         UUID id = player.getUuid();
         totemPops.merge(id, 1, Integer::sum);
         TargetHudRenderer.TrackedItems tracked = trackedItems.get(id);
         int current = totemOverrides.containsKey(id) ? totemOverrides.get(id) : (tracked != null ? tracked.count(Items.TOTEM_OF_UNDYING) : 0);
         totemOverrides.put(id, Math.max(0, current - 1));
         if (tracked != null) {
            int known = tracked.knownCounts.getOrDefault(Items.TOTEM_OF_UNDYING, 0);
            tracked.knownCounts.put(Items.TOTEM_OF_UNDYING, Math.max(0, known - 1));
         }
      }
   }

   public static int getTotemPops(PlayerEntity player) {
      return totemPops.getOrDefault(player.getUuid(), 0);
   }

   public static int getWindChargesUsed(PlayerEntity player) {
      return windChargesUsed.getOrDefault(player.getUuid(), 0);
   }

   public static void resetItemTracker() {
      trackedItems.clear();
      totemPops.clear();
      totemOverrides.clear();
      windChargesUsed.clear();
   }

   public static int getHudHeight() {
      return VoidCyanClient.targetHudShowArmor ? 64 : 42;
   }

   public static LivingEntity getCurrentTarget() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null) {
         return null;
      } else if (!(client.currentScreen instanceof EditHudScreen)) {
         LivingEntity direct = null;
         if (client.crosshairTarget instanceof EntityHitResult hitResult
            && hitResult.getEntity() instanceof PlayerEntity player
            && player.isAlive()
            && player != client.player) {
            direct = player;
         } else if (VoidCyanClient.lastAttackedEntity instanceof PlayerEntity player
            && player.isAlive()
            && player != client.player
            && System.currentTimeMillis() - VoidCyanClient.lastAttackTime < 500L) {
            direct = player;
         }

         if (direct == null) {
            Vec3d look = client.player.getRotationVec(1.0f);
            Vec3d eye = client.player.getEyePos();
            double bestScore = Double.MAX_VALUE;
            for (PlayerEntity player : client.world.getPlayers()) {
               if (player == client.player || !player.isAlive()) continue;
               Vec3d toTarget = player.getEyePos().subtract(eye);
               double dist = toTarget.length();
               if (dist <= 16.0) {
                  double dot = look.dotProduct(toTarget.normalize());
                  if (dot > 0.85) {
                     double score = dist * (1.0 - dot);
                     if (score < bestScore) {
                        bestScore = score;
                        direct = player;
                     }
                  }
               }
            }
         }

         if (direct != null) {
            stickyTarget = direct;
            stickyLastSeen = System.currentTimeMillis();
            return direct;
         } else {
            if (VoidCyanClient.targetHudStickyEnabled && stickyTarget != null) {
               long elapsed = System.currentTimeMillis() - stickyLastSeen;
               long limit = VoidCyanClient.targetHudStickyDuration * 1000L;
               if (elapsed < limit && stickyTarget.isAlive()) {
                  return stickyTarget;
               }

               stickyTarget = null;
            }

            return null;
         }
      } else {
         return client.player;
      }
   }

   private static final class TrackedItems {
      public final Map<Item, Integer> knownCounts = new HashMap<>();
      private final Map<Item, Integer> lastSeenCounts = new HashMap<>();
      private int knownHealthPots = 0;
      private int lastSeenHealthPots = 0;

      private TrackedItems(PlayerEntity player) {
         this.update(player);
      }

      private static final Item[] ITEMS_TO_TRACK = {
         Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.COBWEB, Items.TOTEM_OF_UNDYING,
         Items.WIND_CHARGE, Items.END_CRYSTAL, Items.RESPAWN_ANCHOR, Items.GLOWSTONE, Items.EXPERIENCE_BOTTLE
      };

      public void update(PlayerEntity player) {
         for (Item item : ITEMS_TO_TRACK) {
            int currentHandCount = TargetHudRenderer.countItem(player, item);
            int lastSeen = this.lastSeenCounts.getOrDefault(item, 0);
            int known = this.knownCounts.getOrDefault(item, 0);
            if (currentHandCount > known) {
               this.knownCounts.put(item, currentHandCount);
            } else if (currentHandCount < lastSeen && item != Items.TOTEM_OF_UNDYING && (currentHandCount != 0 || lastSeen <= 1)) {
               if (currentHandCount == 0 && lastSeen == 1) {
                  this.knownCounts.put(item, Math.max(0, known - 1));
               } else {
                  int consumed = lastSeen - currentHandCount;
                  this.knownCounts.put(item, Math.max(0, known - consumed));
               }
            }

            this.lastSeenCounts.put(item, currentHandCount);
         }

         int currentHealthPots = TargetHudRenderer.countHealthPots(player);
         if (currentHealthPots > this.knownHealthPots) {
            this.knownHealthPots = currentHealthPots;
         } else if (currentHealthPots < this.lastSeenHealthPots && (currentHealthPots != 0 || this.lastSeenHealthPots <= 1)) {
            if (currentHealthPots == 0 && this.lastSeenHealthPots == 1) {
               this.knownHealthPots = Math.max(0, this.knownHealthPots - 1);
            } else {
               int consumed = this.lastSeenHealthPots - currentHealthPots;
               this.knownHealthPots = Math.max(0, this.knownHealthPots - consumed);
            }
         }

         this.lastSeenHealthPots = currentHealthPots;
      }

      public int count(Item item) {
         return item == Items.SPLASH_POTION ? this.knownHealthPots : this.knownCounts.getOrDefault(item, 0);
      }
   }

   /** The name to show: a Peer Nick when one is set for this player. */
   private static String nicked(String name) {
      String nick = com.voidcyan.client.VoidCyanClient.peerNickFor(name);
      return nick != null ? nick : name;
   }
}
