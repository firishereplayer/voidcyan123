package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.EditHudScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.MissingSprite;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class PotionStatusRenderer {
   private static final Identifier BG = Identifier.of("minecraft", "hud/effect_background");
   private static final Identifier BG_AMBIENT = Identifier.of("minecraft", "hud/effect_background_ambient");
   private static final Identifier ROW = Identifier.of("minecraft", "container/inventory/effect_background");
   private static final Identifier ROW_AMBIENT = Identifier.of("minecraft", "container/inventory/effect_background_ambient");
   private static boolean sample;

   // Custom vertical list
   private static final int ROW_H = 18;
   private static final int GAP = 4;
   private static final int PAD = 4;
   // Custom horizontal tiles
   private static final int TILE_W = 26;
   // Vanilla boxes
   private static final int VAN = 24;
   private static final int VAN_PITCH = 26;

   /** Effects to draw, sorted; a sample Speed II while editing the HUD with no active effects. */
   private static List<StatusEffectInstance> effects(MinecraftClient client) {
      List<StatusEffectInstance> list = new ArrayList<>();
      if (client.player == null) return list;
      list.addAll(client.player.getStatusEffects());
      sample = list.isEmpty() && (client.currentScreen instanceof EditHudScreen || com.voidcyan.client.screen.HudPreview.active);
      if (sample) {
         list.add(new StatusEffectInstance(StatusEffects.SPEED, 1200, 1));
         return list;
      }

      list.sort((a, b) -> {
         int catA = category(a);
         int catB = category(b);
         return catA != catB ? Integer.compare(catA, catB) : Integer.compare(b.getDuration(), a.getDuration());
      });
      return list;
   }

   private static boolean horizontal() {
      return VoidCyanClient.potionStatusOrientation == 0;
   }

   private static boolean vanilla() {
      return VoidCyanClient.potionStatusStyle == 1;
   }

   private static boolean showText() {
      return VoidCyanClient.potionStatusShowAmplifier || VoidCyanClient.potionStatusShowDuration;
   }

   public static void render(DrawContext context) {
      if (!VoidCyanClient.isPotionStatusEnabled) return;
      MinecraftClient client = MinecraftClient.getInstance();
      List<StatusEffectInstance> list = effects(client);
      if (list.isEmpty()) return;
      if (vanilla()) {
         renderVanilla(context, client, list);
      } else if (horizontal()) {
         renderTiles(context, client, list);
      } else {
         renderCards(context, client, list);
      }
   }

   // ---- shared ----

   private static final int LOW = 0xFFE5534B;

   private static Identifier icon(RegistryEntry<StatusEffect> effect) {
      return effect.getKey().map(key -> key.getValue().withPrefixedPath("mob_effect/")).orElse(MissingSprite.getMissingSpriteId());
   }

   /** Muted timer; red only in the last 10 seconds. */
   private static int timeColor(StatusEffectInstance inst) {
      int d = inst.getDuration();
      return !inst.isInfinite() && d != Integer.MAX_VALUE && d < 200 ? LOW : HudPaint.muted();
   }

   private static String level(StatusEffectInstance inst) {
      return VoidCyanClient.potionStatusShowAmplifier && inst.getAmplifier() > 0 ? romanNumeral(inst.getAmplifier() + 1) : "";
   }

   private static void scaledText(DrawContext c, TextRenderer tr, String s, float x, float y, float scale, int color) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(scale, scale);
      c.drawTextWithShadow(tr, s, 0, 0, color);
      c.getMatrices().popMatrix();
   }

   // ---- Custom: vertical list ----

   private static final String BOX = "Potion Status";
   private static final int ICON = 16;

   private static boolean rightAligned() {
      return HudAlign.resolved(BOX) == 2;
   }

   private static int listWidth(TextRenderer tr, List<StatusEffectInstance> list) {
      if (!showText()) return PAD * 2 + ICON;
      int names = 0, times = 0;
      for (StatusEffectInstance inst : list) {
         int w = tr.getWidth(getEffectName(inst.getEffectType()));
         String lv = level(inst);
         if (!lv.isEmpty()) w += 4 + tr.getWidth(lv);
         names = Math.max(names, w);
         if (VoidCyanClient.potionStatusShowDuration) times = Math.max(times, tr.getWidth(clock(inst.getDuration())));
      }

      return PAD + ICON + 5 + names + (times > 0 ? 10 + times : 0) + PAD;
   }

   private static int listHeight(int n) {
      return PAD * 2 + n * ROW_H - (ROW_H - ICON);
   }

   /** One panel, one row per effect: icon, name + level, timer. Right alignment mirrors the row. */
   private static void renderCards(DrawContext context, MinecraftClient client, List<StatusEffectInstance> list) {
      TextRenderer tr = client.textRenderer;
      int w = listWidth(tr, list);
      boolean dur = VoidCyanClient.potionStatusShowDuration;
      boolean right = rightAligned();
      boolean solid = HudBox.solid(BOX);
      HudBox.draw(context, BOX, 0, 0, w, listHeight(list.size()));
      for (int i = 0; i < list.size(); i++) {
         StatusEffectInstance inst = list.get(i);
         int y = PAD + i * ROW_H;
         int ix = right ? w - PAD - ICON : PAD;
         context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, icon(inst.getEffectType()), ix, y, ICON, ICON);
         if (!showText()) continue;
         int ty = y + 4;
         String name = getEffectName(inst.getEffectType());
         String lv = level(inst);
         int nameW = tr.getWidth(name) + (lv.isEmpty() ? 0 : 4 + tr.getWidth(lv));
         int nx = right ? w - PAD - ICON - 5 - nameW : PAD + ICON + 5;
         HudPaint.text(context, tr, name, nx, ty, HudPaint.text(), solid);
         if (!lv.isEmpty()) HudPaint.text(context, tr, lv, nx + tr.getWidth(name) + 4, ty, HudPaint.muted(), solid);
         if (dur) {
            String t = clock(inst.getDuration());
            HudPaint.text(context, tr, t, right ? PAD : w - PAD - tr.getWidth(t), ty, timeColor(inst), solid);
         }
      }
   }

   // ---- Custom: horizontal tiles ----

   private static int tileHeight() {
      return VoidCyanClient.potionStatusShowDuration ? PAD + ICON + 3 + 8 + PAD : PAD * 2 + ICON;
   }

   /** Compact timer for the narrow tiles: m:ss under 10 minutes, then whole minutes. */
   private static String shortClock(int ticks) {
      if (ticks == Integer.MAX_VALUE || ticks < 0) return "∞";
      int secs = ticks / 20;
      return secs >= 600 ? secs / 60 + "m" : clock(ticks);
   }

   /** One panel, a slot per effect: icon, level in the corner, timer under it. */
   private static void renderTiles(DrawContext context, MinecraftClient client, List<StatusEffectInstance> list) {
      TextRenderer tr = client.textRenderer;
      int h = tileHeight();
      boolean dur = VoidCyanClient.potionStatusShowDuration;
      boolean solid = HudBox.solid(BOX);
      HudBox.draw(context, BOX, 0, 0, tilesWidth(list.size()), h);
      for (int i = 0; i < list.size(); i++) {
         StatusEffectInstance inst = list.get(i);
         int x = PAD + i * TILE_W;
         int ix = x + (TILE_W - GAP - ICON) / 2;
         context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, icon(inst.getEffectType()), ix, PAD, ICON, ICON);
         if (VoidCyanClient.potionStatusShowAmplifier && inst.getAmplifier() > 0) {
            String amp = String.valueOf(inst.getAmplifier() + 1);
            scaledText(context, tr, amp, ix + ICON - tr.getWidth(amp) * 0.75F + 1.0F, PAD - 1.0F, 0.75F, HudPaint.text());
         }

         if (dur) {
            String t = shortClock(inst.getDuration());
            float tw = tr.getWidth(t) * 0.85F;
            scaledText(context, tr, t, ix + (ICON - tw) / 2.0F, PAD + ICON + 3, 0.85F, timeColor(inst));
         }
      }
   }

   private static int tilesWidth(int n) {
      return PAD * 2 + n * TILE_W - GAP;
   }

   // ---- Vanilla style ----

   private static String vanillaName(StatusEffectInstance inst) {
      String name = getEffectName(inst.getEffectType());
      String amp = amplifierStr(inst);
      return VoidCyanClient.potionStatusShowAmplifier && !amp.isEmpty() ? name + " " + amp : name;
   }

   private static int vanillaWidth(TextRenderer tr, List<StatusEffectInstance> list) {
      if (horizontal()) return Math.max(1, list.size()) * VAN_PITCH - 2;
      if (!showText()) return VAN;
      int text = 0;
      for (StatusEffectInstance inst : list) {
         text = Math.max(text, tr.getWidth(vanillaName(inst)));
         text = Math.max(text, (int)Math.ceil(tr.getWidth(formatDuration(inst.getDuration())) * 0.85F));
      }

      return VAN + 4 + text + 7;
   }

   /** Vanilla-style boxes (like the in-game effect HUD) with name / duration text. */
   private static void renderVanilla(DrawContext context, MinecraftClient client, List<StatusEffectInstance> list) {
      TextRenderer tr = client.textRenderer;
      boolean horizontal = horizontal();
      for (int i = 0; i < list.size(); i++) {
         StatusEffectInstance inst = list.get(i);
         int bx = horizontal ? i * VAN_PITCH : 0;
         int by = horizontal ? 0 : i * VAN_PITCH;
         if (!horizontal && showText()) {
            // Vanilla inventory-style wide row so the text sits on a backing.
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, inst.isAmbient() ? ROW_AMBIENT : ROW, bx, by, vanillaWidth(tr, list), VAN);
         } else {
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, inst.isAmbient() ? BG_AMBIENT : BG, bx, by, VAN, VAN);
         }

         context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, icon(inst.getEffectType()), bx + 3, by + 3, 18, 18);
         String durationStr = formatDuration(inst.getDuration());
         int durCol = isLowDuration(inst) ? -43691 : -1;
         if (horizontal) {
            if (VoidCyanClient.potionStatusShowDuration) {
               float w = tr.getWidth(durationStr) * 0.75F;
               scaledText(context, tr, durationStr, bx + (VAN - w) / 2.0F, by + 26.0F, 0.75F, durCol);
            }

            if (VoidCyanClient.potionStatusShowAmplifier && inst.getAmplifier() > 0) {
               String amp = romanNumeral(inst.getAmplifier() + 1);
               scaledText(context, tr, amp, bx + 22.0F - tr.getWidth(amp) * 0.6F, by + 2.0F, 0.6F, -256);
            }
         } else if (showText()) {
            context.drawTextWithShadow(tr, vanillaName(inst), bx + 28, by + (VoidCyanClient.potionStatusShowDuration ? 4 : 8), -1);
            if (VoidCyanClient.potionStatusShowDuration) {
               scaledText(context, tr, durationStr, bx + 28.0F, by + 14.0F, 0.85F, durCol == -1 ? 0xFFDDDDDD : durCol);
            }
         }
      }
   }

   // ---- bounds (Edit HUD uses exactly what render draws) ----

   public static int getWidth(int count) {
      MinecraftClient client = MinecraftClient.getInstance();
      List<StatusEffectInstance> list = effects(client);
      if (list.isEmpty()) list.add(new StatusEffectInstance(StatusEffects.SPEED, 1200, 1));
      if (vanilla()) return vanillaWidth(client.textRenderer, list);
      if (horizontal()) return tilesWidth(list.size());
      return listWidth(client.textRenderer, list);
   }

   public static int getHeight(int count) {
      int n = Math.max(1, effects(MinecraftClient.getInstance()).size());
      if (vanilla()) return horizontal() ? VAN + (VoidCyanClient.potionStatusShowDuration ? 10 : 0) : n * VAN_PITCH - 2;
      return horizontal() ? tileHeight() : listHeight(n);
   }

   // ---- text helpers ----

   private static int category(StatusEffectInstance inst) {
      int ordinal = inst.getEffectType().value().getCategory().ordinal();
      return ordinal == 0 ? 0 : ordinal == 2 ? 2 : 1;
   }

   private static String clock(int ticks) {
      if (ticks == Integer.MAX_VALUE || ticks < 0) return "∞";
      int secs = ticks / 20;
      return secs / 60 + ":" + String.format("%02d", secs % 60);
   }

   private static String formatDuration(int ticks) {
      if (ticks == Integer.MAX_VALUE || ticks < 0) return "∞";
      int secs = ticks / 20;
      int mins = secs / 60;
      secs %= 60;
      return mins > 0 ? mins + ":" + String.format("%02d", secs) : secs + "s";
   }

   private static boolean isLowDuration(StatusEffectInstance inst) {
      return inst.getDuration() < 600 && inst.getDuration() != Integer.MAX_VALUE && !inst.isInfinite();
   }

   private static String amplifierStr(StatusEffectInstance inst) {
      return inst.getAmplifier() == 0 ? "" : romanNumeral(inst.getAmplifier() + 1);
   }

   private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

   private static String romanNumeral(int n) {
      return n >= 1 && n <= 10 ? ROMAN[n - 1] : String.valueOf(n);
   }

   private static String getEffectName(RegistryEntry<StatusEffect> entry) {
      return Text.translatable(entry.value().getTranslationKey()).getString();
   }
}
