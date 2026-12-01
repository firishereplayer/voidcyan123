package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.mixin.InGameHudInvoker;
import com.voidcyan.client.screen.GuiStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;

/**
 * Custom Hotbar: a stats panel (Health, Food, Armor/Air, XP) above the hotbar that replaces the vanilla
 * hearts, food, armor, air and XP bar, plus an optional restyled hotbar.
 *
 * Extras: sliding selection, total item counts, low durability warning, a damage trail on the health bar,
 * status-effect colours (poison, wither, freezing, hunger) and the lowest armor durability.
 */
public final class CustomHotbar {
   private static final Identifier HEART = Identifier.ofVanilla("hud/heart/full");
   private static final Identifier FOOD = Identifier.ofVanilla("hud/food_full");
   private static final Identifier ARMOR = Identifier.ofVanilla("hud/armor_full");
   private static final Identifier AIR = Identifier.ofVanilla("hud/air");
   private static final Identifier ATTACK_BG = Identifier.ofVanilla("hud/hotbar_attack_indicator_background");
   private static final Identifier ATTACK_PROGRESS = Identifier.ofVanilla("hud/hotbar_attack_indicator_progress");
   public static final int PANEL_H = 31;

   // Animation state
   private static long lastNanos = 0L;
   private static float frameDt = 0.0F;
   private static float selPos = -1.0F;
   private static float lift = 0.0F;
   private static float ghostHp = -1.0F;
   private static float lastHp = -1.0F;
   private static long ghostHoldUntil = 0L;

   private CustomHotbar() {
   }

   public static boolean on() {
      return VoidCyanClient.isCustomHotbarEnabled;
   }

   /** How much text above the hotbar (held item name, action bar) moves up to clear the panel. */
   public static int textLift() {
      if (circle()) return CIRCLE_R * 2 + 6 - 22 + 2;
      return on() ? PANEL_H - 22 : 0;
   }

   private static boolean circle() {
      return on() && VoidCyanClient.customHotbarStyle == CIRCLE;
   }

   private static int accent() {
      return VoidCyanClient.getPrimaryColor() | 0xFF000000;
   }

   /**
    * Rounded box drawn with Round (four cached corner textures and three fills, whatever the radius) instead of
    * GuiStyle.roundedRect's row-by-row strips: every strip is its own GUI element, and the hotbar draws dozens of
    * boxes each frame. Square when the GUI profile has no rounding, like GuiStyle.
    */
   private static void box(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      if (GuiStyle.rounded()) com.voidcyan.client.screen.Round.rect(c, x, y, w, h, r, argb);
      else if (w > 0 && h > 0) c.fill(x, y, x + w, y + h, argb);
   }

   private static void ring(DrawContext c, int x, int y, int w, int h, int r, int argb) {
      com.voidcyan.client.screen.Round.outline(c, x, y, w, h, GuiStyle.rounded() ? r : 0, argb);
   }

   // ---- per-tick caches (the HUD draws every frame; these only change once a tick or less) ----
   private static long cacheTick = Long.MIN_VALUE;
   private static final int[] TOTALS = new int[9];
   private static final String[] KEY_LABELS = new String[9];
   private static long keyLabelsAt;

   /** Recounts each hotbar item's total across the inventory once per client tick. */
   private static int[] totals(PlayerEntity p) {
      long t = p.getEntityWorld().getTime();
      if (t == cacheTick) return TOTALS;
      cacheTick = t;
      var inv = p.getInventory();
      ItemStack off = p.getOffHandStack();
      for (int i = 0; i < 9; i++) {
         ItemStack s = inv.getStack(i);
         int total = 0;
         if (!s.isEmpty() && s.isStackable()) {
            for (int j = 0; j < 36; j++) {
               ItemStack o = inv.getStack(j);
               if (!o.isEmpty() && ItemStack.areItemsAndComponentsEqual(o, s)) total += o.getCount();
            }
            if (!off.isEmpty() && ItemStack.areItemsAndComponentsEqual(off, s)) total += off.getCount();
         }
         TOTALS[i] = total;
      }
      return TOTALS;
   }

   /** Hotbar key names (first three letters), looked up once a second. */
   private static String keyLabel(MinecraftClient mc, int i) {
      long now = System.currentTimeMillis();
      if (now - keyLabelsAt > 1000L || KEY_LABELS[i] == null) {
         keyLabelsAt = now;
         var keys = mc.options.hotbarKeys;
         for (int k = 0; k < 9; k++) {
            String label = k < keys.length ? keys[k].getBoundKeyLocalizedText().getString() : "";
            KEY_LABELS[k] = label.length() > 3 ? label.substring(0, 3) : label;
         }
      }
      return KEY_LABELS[i];
   }

   private static int dim(int argb, float f) {
      int r = Math.min(255, (int)((argb >> 16 & 255) * f)), g = Math.min(255, (int)((argb >> 8 & 255) * f)), b = Math.min(255, (int)((argb & 255) * f));
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int mix(int a, int b, float t) {
      return 0xFF000000 | GuiStyle.blend(a & 0xFFFFFF, b & 0xFFFFFF, Math.max(0.0F, Math.min(1.0F, t)));
   }

   /** 0..1..0 wave for pulsing warnings. */
   private static float pulse(float speed) {
      return (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 1000.0 * speed * Math.PI * 2.0));
   }

   /** Seconds since the last frame (shared by the hotbar and the panel, measured once per frame). */
   private static void tickTime() {
      long now = System.nanoTime();
      // Already measured this frame (hotbar and panel both call this)
      if (lastNanos != 0L && now - lastNanos < 2_000_000L) return;
      frameDt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
   }

   /** Frame-rate independent smoothing towards a target. */
   private static float approach(float cur, float target, float rate) {
      return cur + (target - cur) * (1.0F - (float)Math.exp(-rate * frameDt));
   }

   private static final ItemStack XP_ICON = new ItemStack(net.minecraft.item.Items.EXPERIENCE_BOTTLE);
   private static final int XP_GREEN = 0xFF7FD62E;
   private static final int SATURATION = 0xFFF2C14E;

   /** Panel style follows the Hotbar Style (Vanilla uses the Modern panel, the new styles use their closest panel). */
   private static int style() {
      int s = VoidCyanClient.customHotbarStyle;
      // The vanilla hotbar pairs with the vanilla-sprite panel
      if (s <= 0) return 5;
      return s > 7 ? 1 : s;
   }

   // ---- Stats panel ------------------------------------------------------------------

   private static final int PILL_H = 13;
   private static final int PILL_GAP = 2;
   // Classic bar colours (Theme Bar Colors uses the client theme for all of them instead)
   private static final int HEALTH_RED = 0xFFE5484D;
   private static final int FOOD_AMBER = 0xFFF0A63A;
   private static final int ARMOR_STEEL = 0xFF9FB3CC;
   private static final int AIR_BLUE = 0xFF5BB8FF;
   private static final int GOLD = 0xFFFFC93C;

   private enum Kind { HEALTH, FOOD, ARMOR, AIR, XP }

   /** Everything one stat needs to be drawn in any style. */
   private static final class Stat {
      Kind kind;
      Identifier icon;
      ItemStack iconItem;
      float value, max, trail, over;
      int color;
      boolean segmented;
      String valueText;
      int valueColor = 0xFFFFFFFF;
      String extra;
      int extraColor;
      // Vanilla sprite variants
      String heartType = "";
      boolean hunger;
   }

   private static int bgAlpha() {
      return (int)(Math.max(0, Math.min(100, VoidCyanClient.customHotbarOpacity)) * 2.4F);
   }

   private static int statColor(int classic) {
      return VoidCyanClient.customHotbarThemeBars ? accent() : classic;
   }

   /**
    * Drawn where vanilla draws its status bars (survival / adventure only): four stats in two columns,
    * exactly as wide as the hotbar, drawn in the hotbar style's own look.
    */
   public static void renderPanel(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      PlayerEntity p = mc.player;
      if (p == null) return;
      tickTime();
      TextRenderer tr = mc.textRenderer;
      int style = style();
      int left = c.getScaledWindowWidth() / 2 - 91;
      int colW = 89;
      int rx = left + colW + 4;
      int y2 = c.getScaledWindowHeight() - 22 - 3 - PILL_H;
      int y1 = y2 - PILL_H - PILL_GAP;
      boolean beside = VoidCyanClient.customHotbarStyle == CIRCLE;
      if (beside) {
         // Circle hotbar: Health / Armor to the left of the wheel, Food / XP to the right
         int cx = c.getScaledWindowWidth() / 2;
         left = cx - CIRCLE_R - 8 - colW;
         rx = cx + CIRCLE_R + 8;
         y2 = c.getScaledWindowHeight() - 6 - PILL_H;
         y1 = y2 - PILL_H - PILL_GAP;
      }

      // Health
      float hp = p.getHealth(), max = Math.max(1.0F, p.getMaxHealth());
      float abs = p.getAbsorptionAmount();
      if (ghostHp < 0.0F || hp > lastHp || !VoidCyanClient.customHotbarDamageTrail) {
         ghostHp = hp;
      } else if (hp < lastHp) {
         ghostHoldUntil = System.currentTimeMillis() + 450L;
      } else if (System.currentTimeMillis() > ghostHoldUntil) {
         ghostHp = Math.max(hp, approach(ghostHp, hp, 6.0F) - 0.02F);
      }
      lastHp = hp;
      Stat health = new Stat();
      health.kind = Kind.HEALTH;
      health.icon = HEART;
      health.value = hp;
      health.max = max;
      health.trail = ghostHp;
      health.over = abs;
      health.segmented = true;
      health.color = statColor(HEALTH_RED);
      if (p.hasStatusEffect(StatusEffects.POISON)) {
         health.color = 0xFF7DBE3C;
         health.heartType = "poisoned_";
      } else if (p.hasStatusEffect(StatusEffects.WITHER)) {
         health.color = 0xFF4A4A52;
         health.heartType = "withered_";
      } else if (p.getFrozenTicks() > 0) {
         health.color = 0xFF8FD3FF;
         health.heartType = "frozen_";
      }
      boolean low = hp <= max * 0.3F;
      if (low) health.color = mix(health.color, 0xFFFF2F2F, 0.35F + 0.65F * pulse(1.6F));
      health.valueText = String.valueOf((int)Math.ceil(hp + abs));
      health.valueColor = low ? 0xFFFFD0D0 : abs > 0.0F ? 0xFFFFE27A : 0xFFFFFFFF;

      // Food
      Stat food = new Stat();
      food.kind = Kind.FOOD;
      food.icon = FOOD;
      food.value = food.trail = p.getHungerManager().getFoodLevel();
      food.max = 20.0F;
      food.segmented = true;
      food.hunger = p.hasStatusEffect(StatusEffects.HUNGER);
      food.color = food.hunger ? 0xFF8FA34A : statColor(FOOD_AMBER);
      food.valueText = String.valueOf((int)food.value);
      float sat = p.getHungerManager().getSaturationLevel();

      // Armor, or Air while under water
      Stat third = new Stat();
      if (p.getAir() < p.getMaxAir()) {
         third.kind = Kind.AIR;
         third.icon = AIR;
         third.value = third.trail = Math.max(0, p.getAir());
         third.max = p.getMaxAir();
         third.color = AIR_BLUE;
         third.valueText = String.valueOf(Math.round(third.value / third.max * 10.0F));
      } else {
         third.kind = Kind.ARMOR;
         third.icon = ARMOR;
         third.value = third.trail = p.getArmor();
         third.max = 20.0F;
         third.color = statColor(ARMOR_STEEL);
         third.valueText = String.valueOf(p.getArmor());
         int lowest = lowestArmorPercent(p);
         if (lowest >= 0) {
            third.extra = lowest + "%";
            third.extraColor = lowest < 25 ? mix(0xFFFF5050, 0xFFFFFFFF, pulse(1.2F) * 0.4F) : lowest < 50 ? 0xFFFFC040 : 0xFFAEB8C8;
         }
      }

      // XP
      Stat xp = new Stat();
      xp.kind = Kind.XP;
      xp.iconItem = XP_ICON;
      xp.value = xp.trail = p.experienceProgress;
      xp.max = 1.0F;
      xp.color = statColor(XP_GREEN);
      xp.valueText = "Lv " + p.experienceLevel;
      xp.valueColor = 0xFFE8FFD0;

      drawStat(c, tr, style, left, y1, colW, health);
      drawStat(c, tr, style, rx, y1, colW, food);
      drawStat(c, tr, style, left, y2, colW, third);
      drawStat(c, tr, style, rx, y2, colW, xp);

      // Saturation: thin gold line under the food bar (not in the vanilla-sprite style)
      if (sat > 0.0F && style != 5) {
         int bx0 = rx + BAR_PAD_L, bx1 = rx + colW - valueAreaW(tr, food);
         int ly = style == 2 ? y1 + 10 : y1 + PILL_H - 2;
         c.fill(bx0, ly, bx0 + Math.round((bx1 - bx0) * Math.min(1.0F, sat / 20.0F)), ly + 1, 0xFFFFD866);
      }
   }

   private static void drawStat(DrawContext c, TextRenderer tr, int style, int x, int y, int w, Stat s) {
      switch (style) {
         case 2 -> drawMinimal(c, tr, x, y, w, s);
         case 3 -> drawBoxed(c, tr, x, y, w, s);
         case 4 -> drawGlow(c, tr, x, y, w, s);
         case 5 -> drawVanilla(c, tr, x, y, w, s);
         case 6 -> drawFloating(c, tr, x, y, w, s);
         case 7 -> drawNeon(c, tr, x, y, w, s);
         default -> drawModern(c, tr, x, y, w, s);
      }
   }

   /** Left padding before the bar (room for the icon). */
   private static final int BAR_PAD_L = 14;

   /** Width kept free on the right for the value (and the small extra text before it). */
   private static int valueAreaW(TextRenderer tr, Stat s) {
      int w = tr.getWidth(s.valueText) + 8;
      if (s.extra != null) w += Math.round(tr.getWidth(s.extra) * 0.75F) + 3;
      return w;
   }

   private static void drawIcon(DrawContext c, int x, int y, Stat s) {
      if (s.icon != null) {
         c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, s.icon, x, y, 9, 9);
      } else if (s.iconItem != null) {
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(x, y);
         c.getMatrices().scale(0.5625F, 0.5625F);
         c.drawItem(s.iconItem, 0, 0);
         c.getMatrices().popMatrix();
      }
   }

   /** Value on the right edge, the small extra (armor %) just before it. */
   private static void drawValue(DrawContext c, TextRenderer tr, int right, int y, Stat s, int valueColor) {
      c.drawText(tr, s.valueText, right - tr.getWidth(s.valueText), y, valueColor, true);
      if (s.extra != null) {
         int r2 = right - tr.getWidth(s.valueText) - 3;
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(r2 - tr.getWidth(s.extra) * 0.75F, y + 1.0F);
         c.getMatrices().scale(0.75F, 0.75F);
         c.drawText(tr, s.extra, 0, 0, s.extraColor, true);
         c.getMatrices().popMatrix();
      }
   }

   /**
    * The bar itself. Segmented stats (health, food) get one cell per 2 points like vanilla's hearts and shanks;
    * absorption adds golden cells after the normal ones and recent damage shows white.
    * glowRgb >= 0 adds a soft halo around filled parts (Glow / Neon).
    */
   private static void drawBar(DrawContext c, Stat s, int bx0, int by0, int bx1, int by1, int empty, boolean gloss, int radius, int glowRgb) {
      int bw = bx1 - bx0;
      if (bw <= 8) return;
      float max = Math.max(0.001F, s.max);
      float value = Math.max(0.0F, Math.min(max, s.value));
      float trail = Math.max(value, Math.min(max, s.trail));
      float over = Math.max(0.0F, s.over);
      float total = max + over;
      int cells = s.segmented ? (int)Math.ceil(total / 2.0F) : 0;
      int cellW = cells > 0 ? (bw - (cells - 1)) / cells : 0;
      if (s.segmented && cells > 0 && cellW >= 2) {
         int used = cells * cellW + (cells - 1);
         int cx0 = bx0 + (bw - used) / 2;
         for (int i = 0; i < cells; i++) {
            int x0 = cx0 + i * (cellW + 1);
            float u0 = i * 2.0F, u1 = u0 + 2.0F;
            c.fill(x0, by0, x0 + cellW, by1, empty);
            if (glowRgb >= 0 && u0 < value) c.fill(x0 - 1, by0 - 1, x0 + cellW + 1, by1 + 1, 0x40000000 | glowRgb);
            cellPart(c, x0, cellW, by0, by1, u0, u1, 0.0F, value, s.color, gloss);
            cellPart(c, x0, cellW, by0, by1, u0, u1, value, trail, 0xFFF4F4F4, gloss);
            cellPart(c, x0, cellW, by0, by1, u0, u1, max, max + over, GOLD, gloss);
         }
      } else {
         box(c, bx0, by0, bw, by1 - by0, radius, empty);
         float scale = bw / total;
         int tw = Math.round(trail * scale), fw = Math.round(value * scale);
         if (glowRgb >= 0 && fw > 0) box(c, bx0 - 1, by0 - 1, fw + 2, by1 - by0 + 2, radius + 1, 0x40000000 | glowRgb);
         if (tw > fw) c.fill(bx0 + fw, by0, bx0 + tw, by1, 0xFFF4F4F4);
         if (fw > 0) {
            box(c, bx0, by0, fw, by1 - by0, radius, s.color);
            if (gloss && fw > 2) c.fill(bx0 + 1, by0, bx0 + fw - 1, by0 + 1, 0x50FFFFFF);
         }
         if (over > 0.0F) c.fill(bx0 + Math.round(max * scale), by0, bx0 + Math.round(total * scale), by1, GOLD);
      }
   }

   /** Fills the part of one cell (covering units u0..u1) that lies between a and b. */
   private static void cellPart(DrawContext c, int x0, int cellW, int y0, int y1, float u0, float u1, float a, float b, int color, boolean gloss) {
      float lo = Math.max(u0, a), hi = Math.min(u1, b);
      if (hi <= lo) return;
      int px0 = x0 + Math.round((lo - u0) / (u1 - u0) * cellW);
      int px1 = x0 + Math.round((hi - u0) / (u1 - u0) * cellW);
      if (px1 <= px0) return;
      c.fill(px0, y0, px1, y1, color);
      if (gloss) c.fill(px0, y0, px1, y0 + 1, 0x50FFFFFF);
   }

   // ---- The styles --------------------------------------------------------------------

   /** Modern: dark rounded box tinted with the stat colour. */
   private static void drawModern(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int rgb = s.color & 0xFFFFFF;
      box(c, x, y, w, PILL_H, 4, Math.max(0x80, bgAlpha()) << 24 | 0x0D0F15);
      box(c, x, y, w, PILL_H, 4, 0x1C000000 | rgb);
      ring(c, x, y, w, PILL_H, 4, 0x50000000 | rgb);
      drawIcon(c, x + 3, y + 2, s);
      drawBar(c, s, x + BAR_PAD_L, y + 3, x + w - valueAreaW(tr, s), y + PILL_H - 3, 0x38FFFFFF, true, 2, -1);
      drawValue(c, tr, x + w - 4, y + 3, s, s.valueColor);
   }

   /** Minimal: no box at all, just the icon, a thin bar and the number. */
   private static void drawMinimal(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      drawIcon(c, x + 1, y + 2, s);
      drawBar(c, s, x + 13, y + 6, x + w - valueAreaW(tr, s) + 2, y + 9, 0x40FFFFFF, false, 1, -1);
      drawValue(c, tr, x + w - 1, y + 3, s, s.valueColor);
   }

   /** Boxed: square, solid and chunky, with a coloured edge on the left and a hard drop shadow. */
   private static void drawBoxed(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int h = PILL_H;
      c.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x70000000);
      c.fill(x, y, x + w, y + h, Math.max(0xC0, bgAlpha()) << 24 | 0x181B23);
      // 1px frame
      c.fill(x, y, x + w, y + 1, 0xFF3C4250);
      c.fill(x, y + h - 1, x + w, y + h, 0xFF0B0C10);
      c.fill(x, y, x + 1, y + h, 0xFF3C4250);
      c.fill(x + w - 1, y, x + w, y + h, 0xFF0B0C10);
      c.fill(x + 1, y + 1, x + 3, y + h - 1, s.color);
      drawIcon(c, x + 5, y + 2, s);
      int bx0 = x + 16, bx1 = x + w - valueAreaW(tr, s);
      // Inset well around the bar
      c.fill(bx0 - 1, y + 3, bx1 + 1, y + h - 3, 0xFF0A0B0F);
      drawBar(c, s, bx0, y + 4, bx1, y + h - 4, 0xFF2A2E38, false, 0, -1);
      drawValue(c, tr, x + w - 4, y + 3, s, s.valueColor);
   }

   /** Glow: near-black box, coloured outline with a halo, glowing bars and tinted numbers. */
   private static void drawGlow(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int rgb = s.color & 0xFFFFFF;
      box(c, x - 2, y - 2, w + 4, PILL_H + 4, 6, 0x14000000 | rgb);
      box(c, x - 1, y - 1, w + 2, PILL_H + 2, 5, 0x26000000 | rgb);
      box(c, x, y, w, PILL_H, 4, Math.max(0xC8, bgAlpha()) << 24 | 0x07080C);
      c.fillGradient(x + 2, y + 1, x + w - 2, y + PILL_H / 2, 0x30000000 | rgb, 0x00000000);
      ring(c, x, y, w, PILL_H, 4, 0xC0000000 | rgb);
      drawIcon(c, x + 3, y + 2, s);
      drawBar(c, s, x + BAR_PAD_L, y + 4, x + w - valueAreaW(tr, s), y + PILL_H - 4, 0x22FFFFFF, true, 2, rgb);
      drawValue(c, tr, x + w - 4, y + 3, s, s.valueColor == 0xFFFFFFFF ? mix(s.color, 0xFFFFFFFF, 0.65F) : s.valueColor);
   }

   /** Vanilla+: Minecraft tooltip frame with the real heart, food and armor icons and the real XP bar. */
   private static void drawVanilla(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int h = PILL_H;
      int bg = Math.max(0xD0, bgAlpha()) << 24 | 0x100010;
      c.fill(x + 1, y, x + w - 1, y + h, bg);
      c.fill(x, y + 1, x + w, y + h - 1, bg);
      c.fillGradient(x + 1, y + 1, x + 2, y + h - 1, 0x505000FF, 0x5028007F);
      c.fillGradient(x + w - 2, y + 1, x + w - 1, y + h - 1, 0x505000FF, 0x5028007F);
      c.fill(x + 1, y + 1, x + w - 1, y + 2, 0x505000FF);
      c.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x5028007F);

      int right = x + w - 4;
      int areaX0 = x + 4, areaX1 = x + w - valueAreaW(tr, s) + 2;
      switch (s.kind) {
         case HEALTH -> {
            int n = (int)Math.ceil((s.max + s.over) / 2.0F);
            int step = n > 1 ? Math.max(2, Math.min(8, (areaX1 - areaX0 - 9) / (n - 1))) : 8;
            int hpUnits = (int)Math.ceil(s.value);
            int maxHearts = (int)Math.ceil(s.max / 2.0F);
            for (int i = 0; i < n; i++) {
               int hx = areaX0 + i * step;
               c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/heart/container"), hx, y + 2, 9, 9);
               if (i < maxHearts) {
                  int u = hpUnits - i * 2;
                  if (u >= 2) heart(c, hx, y + 2, s.heartType + "full");
                  else if (u == 1) heart(c, hx, y + 2, s.heartType + "half");
               } else {
                  int a = (int)Math.ceil(s.over) - (i - maxHearts) * 2;
                  if (a >= 2) heart(c, hx, y + 2, "absorbing_full");
                  else if (a == 1) heart(c, hx, y + 2, "absorbing_half");
               }
            }
         }
         case FOOD, ARMOR -> {
            int step = Math.max(2, Math.min(8, (areaX1 - areaX0 - 9) / 9));
            int v = (int)s.value;
            String suffix = s.kind == Kind.FOOD && s.hunger ? "_hunger" : "";
            String base = s.kind == Kind.FOOD ? "hud/food_" : "hud/armor_";
            for (int i = 0; i < 10; i++) {
               int ix = areaX0 + i * step;
               int u = v - i * 2;
               String st = u >= 2 ? "full" : u == 1 ? "half" : "empty";
               c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla(base + st + suffix), ix, y + 2, 9, 9);
            }
         }
         case AIR -> {
            int step = Math.max(2, Math.min(8, (areaX1 - areaX0 - 9) / 9));
            int bubbles = Math.round(s.value / s.max * 10.0F);
            for (int i = 0; i < 10; i++) {
               c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla(i < bubbles ? "hud/air" : "hud/air_empty"), areaX0 + i * step, y + 2, 9, 9);
            }
         }
         case XP -> {
            // The real XP bar, squeezed to fit
            int bw = areaX1 - areaX0;
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(areaX0, y + 4);
            c.getMatrices().scale(bw / 182.0F, 1.0F);
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/experience_bar_background"), 0, 0, 182, 5);
            int prog = (int)(s.value * 183.0F);
            if (prog > 0) {
               c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/experience_bar_progress"), 182, 5, 0, 0, 0, 0, prog, 5);
            }
            c.getMatrices().popMatrix();
         }
      }
      drawValue(c, tr, right, y + 3, s, s.kind == Kind.XP ? 0xFF80FF20 : s.valueColor);
   }

   private static void heart(DrawContext c, int x, int y, String type) {
      c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/heart/" + type), x, y, 9, 9);
   }

   /** Floating: rounded glassy pills that hover above a soft shadow. */
   private static void drawFloating(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int h = PILL_H;
      int r = h / 2;
      box(c, x + 1, y + 3, w, h, r, 0x28000000);
      box(c, x, y + 2, w, h, r, 0x30000000);
      int yy = y - 1;
      box(c, x, yy, w, h, r, Math.max(0xA8, bgAlpha()) << 24 | 0x272B37);
      c.fill(x + r, yy + 1, x + w - r, yy + 2, 0x30FFFFFF);
      ring(c, x, yy, w, h, r, 0x2EFFFFFF);
      drawIcon(c, x + 4, yy + 2, s);
      drawBar(c, s, x + BAR_PAD_L + 1, yy + 4, x + w - valueAreaW(tr, s) - 1, yy + h - 4, 0x30FFFFFF, true, 2, -1);
      drawValue(c, tr, x + w - r, yy + 3, s, s.valueColor);
   }

   /** Neon: black box with a colour-cycling edge; bars glow in their stat colour. */
   private static void drawNeon(DrawContext c, TextRenderer tr, int x, int y, int w, Stat s) {
      int h = PILL_H;
      float t = (System.currentTimeMillis() % 3000L) / 3000.0F;
      int n1 = java.awt.Color.HSBtoRGB(t, 0.75F, 1.0F) & 0xFFFFFF;
      int n2 = java.awt.Color.HSBtoRGB((t + 0.33F) % 1.0F, 0.75F, 1.0F) & 0xFFFFFF;
      box(c, x - 1, y - 1, w + 2, h + 2, 4, 0x30000000 | n1);
      box(c, x, y, w, h, 3, Math.max(0xD8, bgAlpha()) << 24 | 0x040406);
      c.fillGradient(x + 1, y, x + w - 1, y + 1, 0xFF000000 | n1, 0xFF000000 | n2);
      c.fillGradient(x + 1, y + h - 1, x + w - 1, y + h, 0xFF000000 | n2, 0xFF000000 | n1);
      c.fillGradient(x, y + 1, x + 1, y + h - 1, 0xFF000000 | n1, 0xFF000000 | n2);
      c.fillGradient(x + w - 1, y + 1, x + w, y + h - 1, 0xFF000000 | n2, 0xFF000000 | n1);
      drawIcon(c, x + 3, y + 2, s);
      drawBar(c, s, x + BAR_PAD_L, y + 4, x + w - valueAreaW(tr, s), y + h - 4, 0x18FFFFFF, false, 1, s.color & 0xFFFFFF);
      drawValue(c, tr, x + w - 4, y + 3, s, mix(s.color, 0xFFFFFFFF, 0.55F));
   }

   /** Durability % of the most worn armor piece, or -1 when wearing nothing that can break. */
   private static int lowestArmorPercent(PlayerEntity p) {
      int lowest = -1;
      for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         ItemStack s = p.getEquippedStack(slot);
         if (s.isEmpty() || !s.isDamageable()) continue;
         int pct = Math.round(100.0F * (s.getMaxDamage() - s.getDamage()) / Math.max(1, s.getMaxDamage()));
         if (lowest < 0 || pct < lowest) lowest = pct;
      }
      return lowest;
   }


   // ---- Hotbar -----------------------------------------------------------------------

   public static final String[] HOTBAR_STYLES = {"Vanilla", "Modern", "Minimal", "Boxed", "Glow", "Vanilla+", "Floating", "Neon", "Circle"};
   public static final int CIRCLE = 8;
   private static final Identifier VANILLA_HOTBAR = Identifier.ofVanilla("hud/hotbar");

   /** Restyled hotbar; items use the vanilla slot drawing (pop animation, durability, counts, cooldowns). */
   public static void renderHotbar(InGameHud hud, DrawContext c, RenderTickCounter tick) {
      MinecraftClient mc = MinecraftClient.getInstance();
      PlayerEntity p = mc.player;
      if (p == null) return;
      tickTime();
      int cx = c.getScaledWindowWidth() / 2;
      int left = cx - 91;
      int top = c.getScaledWindowHeight() - 22;
      int a = Math.max(0, Math.min(100, VoidCyanClient.customHotbarOpacity)) * 24 / 10;
      int bg = a << 24 | 0x12141C;
      int acc = accent();
      int sel = p.getInventory().getSelectedSlot();
      int style = VoidCyanClient.customHotbarStyle;
      if (style == CIRCLE) {
         renderCircle(hud, c, tick, mc, p, sel, acc, a);
         return;
      }

      // Selection slides between slots instead of jumping
      if (selPos < 0.0F || !VoidCyanClient.customHotbarSmooth) selPos = sel;
      else selPos = approach(selPos, sel, 22.0F);
      if (Math.abs(selPos - sel) < 0.01F) selPos = sel;
      int sx = left + Math.round(selPos * 20.0F) + 1;
      // Floating: the selected slot rises a little
      lift = approach(lift, 1.0F, 18.0F);
      int raise = style == 6 ? 3 : 0;

      switch (style) {
         case 2 -> { // Minimal: faint slot outlines and an accent bar under the selected slot
            for (int i = 0; i < 9; i++) ring(c, left + i * 20 + 2, top + 2, 18, 18, 3, 0x22FFFFFF);
            c.fill(sx + 2, top + 20, sx + 18, top + 22, acc);
         }
         case 3 -> { // Boxed: every slot its own rounded box (18x18, centred on the 16px item) with a soft shadow
            int slotBg = Math.max(0x48, a) << 24 | 0x12141C;
            for (int i = 0; i < 9; i++) {
               int bx = left + i * 20 + 2;
               box(c, bx + 1, top + 3, 18, 18, 4, 0x30000000);
               box(c, bx, top + 2, 18, 18, 4, slotBg);
               c.fill(bx + 3, top + 3, bx + 15, top + 4, 0x14FFFFFF);
               ring(c, bx, top + 2, 18, 18, 4, 0x2AFFFFFF);
            }
            selection(c, sx + 1, top + 2, 18, 18, acc);
         }
         case 4 -> { // Glow: dark bar, the selected slot lights up from the bottom
            box(c, left, top, 182, 22, 5, bg);
            c.fillGradient(sx, top + 2, sx + 20, top + 21, 0x00000000, 0xA0000000 | acc & 0xFFFFFF);
            c.fill(sx + 1, top + 20, sx + 19, top + 21, acc);
            c.fill(left + 4, top, left + 178, top + 1, 0x40000000 | acc & 0xFFFFFF);
         }
         case 5 -> { // Vanilla+: the vanilla bar with a theme coloured selection
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, VANILLA_HOTBAR, left, top, 182, 22);
            box(c, sx, top + 1, 20, 20, 3, 0x40000000 | acc & 0xFFFFFF);
            ring(c, sx - 1, top, 22, 22, 3, acc);
         }
         case 6 -> { // Floating: separate 18x18 slots (centred on the item) with a soft shadow; the selected one rises
            for (int i = 0; i < 9; i++) {
               if (i == sel) continue;
               int bx = left + i * 20 + 2;
               box(c, bx + 1, top + 4, 18, 18, 4, 0x40000000);
               box(c, bx, top + 2, 18, 18, 4, Math.max(0x60, a) << 24 | 0x12141C);
               ring(c, bx, top + 2, 18, 18, 4, 0x28FFFFFF);
            }
            int up = Math.round(raise * lift);
            box(c, sx + 2, top + 5, 18, 18, 4, 0x60000000);
            box(c, sx + 1, top + 2 - up, 18, 18, 4, 0xE0000000 | GuiStyle.blend(0x12141C, acc & 0xFFFFFF, 0.35F));
            ring(c, sx + 1, top + 2 - up, 18, 18, 4, acc);
         }
         case 7 -> { // Neon: dark bar, colour-cycling glowing selection
            box(c, left, top, 182, 22, 5, bg);
            ring(c, left, top, 182, 22, 5, 0x30000000 | acc & 0xFFFFFF);
            float t = (System.currentTimeMillis() % 3000L) / 3000.0F;
            int n1 = 0xFF000000 | java.awt.Color.HSBtoRGB(t, 0.75F, 1.0F) & 0xFFFFFF;
            int n2 = 0xFF000000 | java.awt.Color.HSBtoRGB((t + 0.33F) % 1.0F, 0.75F, 1.0F) & 0xFFFFFF;
            box(c, sx - 2, top - 1, 24, 24, 6, 0x30000000 | n1 & 0xFFFFFF);
            box(c, sx, top + 1, 20, 20, 4, 0x40000000 | n2 & 0xFFFFFF);
            c.fillGradient(sx + 1, top + 1, sx + 19, top + 2, n1, n2);
            c.fillGradient(sx + 1, top + 20, sx + 19, top + 21, n2, n1);
            c.fillGradient(sx, top + 2, sx + 1, top + 20, n1, n2);
            c.fillGradient(sx + 19, top + 2, sx + 20, top + 20, n2, n1);
         }
         default -> { // Modern: one rounded panel, rounded accent selection
            box(c, left + 1, top + 2, 182, 22, 5, 0x30000000);
            box(c, left, top, 182, 22, 5, Math.max(0x48, a) << 24 | 0x12141C);
            c.fill(left + 5, top + 1, left + 177, top + 2, 0x14FFFFFF);
            ring(c, left, top, 182, 22, 5, 0x2AFFFFFF);
            selection(c, sx, top + 1, 20, 20, acc);
         }
      }

      int seed = 1;
      for (int i = 0; i < 9; i++) {
         int iy = top + 3 - (i == sel ? Math.round(raise * lift) : 0);
         ((InGameHudInvoker)hud).voidcyan$renderHotbarItem(c, left + 3 + i * 20, iy, tick, p, p.getInventory().getStack(i), seed++);
      }
      drawSlotExtras(c, mc, p, left, top, sel, raise);
      if (VoidCyanClient.customHotbarKeybinds) drawKeybinds(c, mc, left, top);

      ItemStack off = p.getOffHandStack();
      boolean offLeft = p.getMainArm().getOpposite() == Arm.LEFT;
      if (!off.isEmpty() || VoidCyanClient.customHotbarShowOffhand) {
         int ox = offLeft ? left - 26 : left + 182 + 4;
         if (style != 2) {
            box(c, ox, top, 22, 22, 5, style == 6 ? Math.max(0x60, a) << 24 | 0x12141C : bg);
            ring(c, ox, top, 22, 22, 5, 0x30FFFFFF);
         } else {
            ring(c, ox + 2, top + 2, 18, 18, 3, 0x22FFFFFF);
         }
         if (!off.isEmpty()) ((InGameHudInvoker)hud).voidcyan$renderHotbarItem(c, ox + 3, top + 3, tick, p, off, seed);
      }

      drawAttackIndicator(c, mc, cx, offLeft);
   }

   // ---- Circle hotbar ----

   public static final int CIRCLE_R = 54;
   private static final int ITEM_R = 39;
   private static float wheelPos = Float.NaN;
   private static Identifier glassTex, sheenTex, ringTex;

   private static final class Smooth extends net.minecraft.client.texture.NativeImageBackedTexture {
      Smooth(net.minecraft.client.texture.NativeImage image) {
         super(() -> "voidcyan_circle_hotbar", image);
         this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.LINEAR);
      }
   }

   /** Glass body (white, tinted when drawn), a sheen + rim overlay, and a thin ring for the selection. */
   private static void circleTextures() {
      if (glassTex != null) return;
      int n = 128;
      net.minecraft.client.texture.NativeImage glass = new net.minecraft.client.texture.NativeImage(n, n, true);
      net.minecraft.client.texture.NativeImage sheen = new net.minecraft.client.texture.NativeImage(n, n, true);
      net.minecraft.client.texture.NativeImage ring = new net.minecraft.client.texture.NativeImage(n, n, true);
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            float dx = (x + 0.5F) / n * 2 - 1, dy = (y + 0.5F) / n * 2 - 1;
            float r = (float)Math.sqrt(dx * dx + dy * dy);
            float cover = Math.max(0.0F, Math.min(1.0F, (0.985F - r) * n / 2.0F));
            // Glass: clearer in the middle, denser toward the edge
            float ga = (0.55F + 0.45F * r * r) * cover;
            glass.setColorArgb(x, y, (int)(ga * 255) << 24 | 0xFFFFFF);
            // Sheen: a bright rim plus a soft highlight across the upper-left
            float rim = Math.max(0.0F, 1.0F - Math.abs(r - 0.965F) * n / 2.2F);
            float hl = r < 0.93F ? Math.max(0.0F, -(dx * 0.6F + dy * 0.8F) - 0.25F) * (float)Math.pow(r, 2.0) * 0.55F : 0.0F;
            sheen.setColorArgb(x, y, (int)(Math.min(1.0F, rim * 0.75F + hl) * cover * 255) << 24 | 0xFFFFFF);
            float rr = Math.max(0.0F, 1.0F - Math.abs(r - 0.9F) * n / 3.0F);
            ring.setColorArgb(x, y, (int)(rr * 255) << 24 | 0xFFFFFF);
         }
      }
      var tm = MinecraftClient.getInstance().getTextureManager();
      glassTex = Identifier.of("voidcyan", "hotbar/circle_glass");
      sheenTex = Identifier.of("voidcyan", "hotbar/circle_sheen");
      ringTex = Identifier.of("voidcyan", "hotbar/circle_ring");
      tm.registerTexture(glassTex, new Smooth(glass));
      tm.registerTexture(sheenTex, new Smooth(sheen));
      tm.registerTexture(ringTex, new Smooth(ring));
   }

   private static void disc(DrawContext c, Identifier tex, float x, float y, float r, int argb) {
      int d = Math.max(2, Math.round(r * 2));
      c.drawTexture(RenderPipelines.GUI_TEXTURED, tex, Math.round(x - r), Math.round(y - r), 0.0F, 0.0F, d, d, 128, 128, 128, 128, argb);
   }

   /** Items around a glass disc; the wheel turns so the selected slot is always on top. */
   private static void renderCircle(InGameHud hud, DrawContext c, RenderTickCounter tick, MinecraftClient mc, PlayerEntity p, int sel, int acc, int a) {
      circleTextures();
      int cx = c.getScaledWindowWidth() / 2;
      int cy = c.getScaledWindowHeight() - CIRCLE_R - 6;
      // Turn the short way round (8 -> 0 is one step, not eight)
      if (Float.isNaN(wheelPos) || !VoidCyanClient.customHotbarSmooth) wheelPos = sel;
      float diff = ((sel - wheelPos) % 9 + 13.5F) % 9 - 4.5F;
      wheelPos += diff * (1.0F - (float)Math.exp(-16.0F * frameDt));
      if (Math.abs(diff) < 0.005F) wheelPos = sel;
      int alpha = Math.max(0x40, a);

      disc(c, glassTex, cx + 1, cy + 2, CIRCLE_R, 0x30000000);
      disc(c, glassTex, cx, cy, CIRCLE_R, alpha << 24 | 0x12141C);
      disc(c, sheenTex, cx, cy, CIRCLE_R, 0x90FFFFFF);
      // Faint guide ring the items ride on
      disc(c, ringTex, cx, cy, ITEM_R / 0.9F, 0x14FFFFFF);

      // Selection ring at the top
      int topX = cx, topY = cy - ITEM_R;
      disc(c, glassTex, topX, topY, 12.5F, 0x40000000 | acc & 0xFFFFFF);
      // Ring texture sits at 0.9 of its half size: radius 15 draws a ring of ~13.5
      disc(c, ringTex, topX, topY, 15.0F, 0xFF000000 | GuiStyle.blend(0xFFFFFF, acc & 0xFFFFFF, 0.35F));

      int[] xs = new int[9], ys = new int[9];
      int seed = 1;
      for (int i = 0; i < 9; i++) {
         float rel = ((i - wheelPos) % 9 + 9) % 9;
         double ang = -Math.PI / 2 + rel * Math.PI * 2 / 9;
         int ix = Math.round(cx + (float)Math.cos(ang) * ITEM_R) - 8, iy = Math.round(cy + (float)Math.sin(ang) * ITEM_R) - 8;
         xs[i] = ix - 2;
         ys[i] = iy - 2;
         ((InGameHudInvoker)hud).voidcyan$renderHotbarItem(c, ix, iy, tick, p, p.getInventory().getStack(i), seed++);
      }
      drawSlotExtrasAt(c, mc, p, xs, ys);
      if (VoidCyanClient.customHotbarKeybinds) {
         for (int i = 0; i < 9; i++) {
            String label = keyLabel(mc, i);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(xs[i] + 20 - mc.textRenderer.getWidth(label) * 0.6F, ys[i] + 1.5F);
            c.getMatrices().scale(0.6F, 0.6F);
            c.drawText(mc.textRenderer, label, 0, 0, 0xFFE6EAF2, true);
            c.getMatrices().popMatrix();
         }
      }

      // Offhand: its own small glass disc beside the wheel
      ItemStack off = p.getOffHandStack();
      boolean offLeft = p.getMainArm().getOpposite() == Arm.LEFT;
      if (!off.isEmpty() || VoidCyanClient.customHotbarShowOffhand) {
         int ox = offLeft ? cx - CIRCLE_R - 4 - 12 : cx + CIRCLE_R + 4 + 12, oy = c.getScaledWindowHeight() - 18;
         disc(c, glassTex, ox, oy, 12, alpha << 24 | 0x12141C);
         disc(c, sheenTex, ox, oy, 12, 0x70FFFFFF);
         if (!off.isEmpty()) ((InGameHudInvoker)hud).voidcyan$renderHotbarItem(c, ox - 8, oy - 8, tick, p, off, seed);
      }
      // Attack indicator on the other side of the wheel
      if (mc.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
         float f = p.getAttackCooldownProgress(0.0F);
         if (f < 1.0F) {
            int x = offLeft ? cx + CIRCLE_R + 6 : cx - CIRCLE_R - 24, y = c.getScaledWindowHeight() - 26;
            int h = (int)(f * 19.0F);
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, ATTACK_BG, x, y, 18, 18);
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, ATTACK_PROGRESS, 18, 18, 0, 18 - h, x, y + 18 - h, 18, h);
         }
      }
   }

   /** Selected slot: soft glow, gradient fill (brighter at the bottom), a light top edge and the accent outline. */
   private static void selection(DrawContext c, int x, int y, int w, int h, int acc) {
      int rgb = acc & 0xFFFFFF;
      box(c, x - 1, y - 1, w + 2, h + 2, 5, 0x28000000 | rgb);
      box(c, x, y, w, h, 4, 0x30000000 | rgb);
      c.fillGradient(x + 1, y + 2, x + w - 1, y + h - 1, 0x10000000 | rgb, 0x70000000 | rgb);
      c.fill(x + 3, y + 1, x + w - 3, y + 2, 0x60FFFFFF);
      ring(c, x, y, w, h, 4, acc);
   }

   /** Total item counts and low durability warnings on top of the hotbar items. */
   private static void drawSlotExtras(DrawContext c, MinecraftClient mc, PlayerEntity p, int left, int top, int sel, int raise) {
      int[] xs = new int[9], ys = new int[9];
      for (int i = 0; i < 9; i++) {
         xs[i] = left + i * 20 + 1;
         ys[i] = top + 1 - (i == sel ? Math.round(raise * lift) : 0);
      }
      drawSlotExtrasAt(c, mc, p, xs, ys);
   }

   /** Same extras, with each slot's 20x20 box given by its top-left corner. */
   private static void drawSlotExtrasAt(DrawContext c, MinecraftClient mc, PlayerEntity p, int[] xs, int[] ys) {
      for (int i = 0; i < 9; i++) {
         ItemStack s = p.getInventory().getStack(i);
         if (s.isEmpty()) continue;
         int bx = xs[i];
         int by = ys[i];

         // Low durability: the slot flashes red under 10%
         if (VoidCyanClient.customHotbarDurabilityWarn && s.isDamageable() && s.getMaxDamage() > 0) {
            float left01 = (s.getMaxDamage() - s.getDamage()) / (float)s.getMaxDamage();
            if (left01 < 0.10F) {
               int alpha = (int)(90 + 140 * pulse(1.8F));
               ring(c, bx, by, 20, 20, 4, alpha << 24 | 0xFF3B3B);
               box(c, bx + 1, by + 1, 18, 18, 3, (alpha / 5) << 24 | 0xFF3B3B);
            }
         }

         // Total of this item across the whole inventory, when there's more than this stack
         if (VoidCyanClient.customHotbarTotals && s.isStackable()) {
            int total = totals(p)[i];
            if (total > s.getCount()) {
               String t = total > 9999 ? "9k+" : String.valueOf(total);
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(bx + 1.5F, by + 1.5F);
               c.getMatrices().scale(0.55F, 0.55F);
               int tw = mc.textRenderer.getWidth(t);
               c.fill(-1, -1, tw + 1, 8, 0xA0000000);
               c.drawText(mc.textRenderer, t, 0, 0, 0xFF000000 | VoidCyanClient.getPrimaryColor() & 0xFFFFFF, false);
               c.getMatrices().popMatrix();
            }
         }
      }
   }

   /** Vanilla draws the "hotbar" attack indicator inside its own hotbar, so the restyled one has to draw it too. */
   private static void drawAttackIndicator(DrawContext c, MinecraftClient mc, int cx, boolean offLeft) {
      if (mc.player == null || mc.options.getAttackIndicator().getValue() != AttackIndicator.HOTBAR) return;
      float f = mc.player.getAttackCooldownProgress(0.0F);
      if (f >= 1.0F) return;
      int y = c.getScaledWindowHeight() - 20;
      // Opposite side of the offhand slot, like vanilla
      int x = offLeft ? cx + 91 + 6 : cx - 91 - 22;
      int h = (int)(f * 19.0F);
      c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, ATTACK_BG, x, y, 18, 18);
      c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, ATTACK_PROGRESS, 18, 18, 0, 18 - h, x, y + 18 - h, 18, h);
   }

   /** Key labels over the vanilla hotbar (used when the style is Vanilla). */
   public static void drawVanillaKeybinds(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.player.isSpectator()) return;
      drawKeybinds(c, mc, c.getScaledWindowWidth() / 2 - 91, c.getScaledWindowHeight() - 22);
   }

   /** Extras (totals, durability warning) on the vanilla hotbar too. */
   public static void drawVanillaExtras(DrawContext c) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.player.isSpectator()) return;
      tickTime();
      drawSlotExtras(c, mc, mc.player, c.getScaledWindowWidth() / 2 - 91, c.getScaledWindowHeight() - 22, mc.player.getInventory().getSelectedSlot(), 0);
   }

   /** The key bound to each slot, small in the slot's top-right corner. */
   private static void drawKeybinds(DrawContext c, MinecraftClient mc, int left, int top) {
      for (int i = 0; i < 9; i++) {
         String label = keyLabel(mc, i);
         float w = mc.textRenderer.getWidth(label) * 0.6F;
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(left + i * 20 + 20 - w, top + 2.5F);
         c.getMatrices().scale(0.6F, 0.6F);
         c.drawText(mc.textRenderer, label, 0, 0, 0xFFE6EAF2, true);
         c.getMatrices().popMatrix();
      }
   }
}
