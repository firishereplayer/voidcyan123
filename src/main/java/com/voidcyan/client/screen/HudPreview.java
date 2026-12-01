package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ActionDelay;
import com.voidcyan.client.module.ArrayListManager;
import com.voidcyan.client.module.DonutRegionsHud;
import com.voidcyan.client.module.FpsGraphManager;
import com.voidcyan.client.module.GroundDistance;
import com.voidcyan.client.module.HealCounter;
import com.voidcyan.client.module.HudPaint;
import com.voidcyan.client.module.Minimap;
import com.voidcyan.client.module.MouseStrokesRenderer;
import com.voidcyan.client.module.NowPlaying;
import com.voidcyan.client.module.PotionStatusRenderer;
import com.voidcyan.client.module.ServerInfoManager;
import com.voidcyan.client.module.TextHudRenderer;
import com.voidcyan.client.module.WatermarkManager;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Live previews at the top of HUD modules' settings: the module's own HUD drawing with your real values (a sample where
 * it would show nothing, like no combo yet), so every change shows right away. The module draws as if no menu were
 * open and as if it were on. Modules that play sounds while they draw (Low Health, Pot Warning) get none.
 */
public final class HudPreview {
   /** True while a preview draws: modules show a sample instead of nothing. */
   public static boolean active;

   /** hidden: the HUD skips it while any menu is open, so the HUD editor draws it itself. */
   private record Entry(String element, BooleanSupplier on, Consumer<Boolean> set, Consumer<DrawContext> draw, boolean hidden) {
   }

   private static final Map<String, Entry> MAP = new HashMap<>();
   /** The same entries by their HUD editor name. */
   private static final Map<String, Entry> BY_ELEMENT = new HashMap<>();
   private static final int MAX_H = 110;

   private HudPreview() {
   }

   private static void add(String module, String element, BooleanSupplier on, Consumer<Boolean> set, Consumer<DrawContext> draw) {
      put(module, new Entry(element, on, set, draw, false));
   }

   private static void hidden(String module, String element, BooleanSupplier on, Consumer<Boolean> set, Consumer<DrawContext> draw) {
      put(module, new Entry(element, on, set, draw, true));
   }

   private static void put(String module, Entry e) {
      MAP.put(module, e);
      BY_ELEMENT.put(e.element, e);
   }

   static {
      hidden("FPS Counter", "FPS Counter", () -> VoidCyanClient.isFpsCounterEnabled, v -> VoidCyanClient.isFpsCounterEnabled = v, VoidCyanClient::renderFpsCounter);
      hidden("Coordinates", "Coordinates", () -> VoidCyanClient.isCoordinatesEnabled, v -> VoidCyanClient.isCoordinatesEnabled = v, VoidCyanClient::renderCoordinates);
      hidden("CPS", "CPS", () -> VoidCyanClient.isCpsEnabled, v -> VoidCyanClient.isCpsEnabled = v, VoidCyanClient::renderCps);
      hidden("Keystrokes", "Keystrokes", () -> VoidCyanClient.isKeystrokesEnabled, v -> VoidCyanClient.isKeystrokesEnabled = v, VoidCyanClient::renderKeystrokes);
      hidden("Compass", "Compass", () -> VoidCyanClient.isCompassEnabled, v -> VoidCyanClient.isCompassEnabled = v, VoidCyanClient::renderCompass);
      hidden("Armor Status", "Armor Status", () -> VoidCyanClient.isArmorStatusEnabled, v -> VoidCyanClient.isArmorStatusEnabled = v, VoidCyanClient::renderArmorStatus);
      hidden("Inventory", "Inventory", () -> VoidCyanClient.isInvHudEnabled, v -> VoidCyanClient.isInvHudEnabled = v, VoidCyanClient::renderInvHud);
      hidden("Stats HUD", "Stats HUD", () -> VoidCyanClient.isStatsHudEnabled, v -> VoidCyanClient.isStatsHudEnabled = v, VoidCyanClient::renderStatsHud);
      add("Potion Status", "Potion Status", () -> VoidCyanClient.isPotionStatusEnabled, v -> VoidCyanClient.isPotionStatusEnabled = v, PotionStatusRenderer::render);
      hidden("Combo Counter", "Combo Counter", () -> VoidCyanClient.isComboCounterEnabled, v -> VoidCyanClient.isComboCounterEnabled = v, HudPreview::combo);
      hidden("Ping Display", "Ping Display", () -> VoidCyanClient.isPingDisplayEnabled, v -> VoidCyanClient.isPingDisplayEnabled = v, VoidCyanClient::renderPingDisplay);
      hidden("ReachDisplay", "Reach Display", () -> VoidCyanClient.isReachDisplayEnabled, v -> VoidCyanClient.isReachDisplayEnabled = v, HudPreview::reach);
      hidden("SpeedDisplay", "Speed Display", () -> VoidCyanClient.isSpeedDisplayEnabled, v -> VoidCyanClient.isSpeedDisplayEnabled = v, VoidCyanClient::renderSpeedDisplay);
      hidden("BiomeDisplay", "Biome Display", () -> VoidCyanClient.isBiomeDisplayEnabled, v -> VoidCyanClient.isBiomeDisplayEnabled = v, VoidCyanClient::renderBiomeDisplay);
      add("EntityCounter", "Entity Counter", () -> VoidCyanClient.isEntityCounterEnabled, v -> VoidCyanClient.isEntityCounterEnabled = v, VoidCyanClient::renderEntityCounter);
      hidden("IRL Clock", "IRL Clock", () -> VoidCyanClient.isIrlClockEnabled, v -> VoidCyanClient.isIrlClockEnabled = v, VoidCyanClient::renderIrlClock);
      hidden("TotemCounter", "Totem Counter", () -> VoidCyanClient.isTotemCounterEnabled, v -> VoidCyanClient.isTotemCounterEnabled = v, VoidCyanClient::renderTotemCounter);
      hidden("ArrowCounter", "Arrow Counter", () -> VoidCyanClient.isArrowCounterEnabled, v -> VoidCyanClient.isArrowCounterEnabled = v, VoidCyanClient::renderArrowCounter);
      hidden("TPS Display", "TPS Display", () -> VoidCyanClient.isTpsDisplayEnabled, v -> VoidCyanClient.isTpsDisplayEnabled = v, VoidCyanClient::renderTpsDisplay);
      add("FPS Graph", "FPS Graph", () -> VoidCyanClient.isFpsGraphEnabled, v -> VoidCyanClient.isFpsGraphEnabled = v, FpsGraphManager::render);
      hidden("Server Info", "Server Info", () -> VoidCyanClient.isServerInfoEnabled, v -> VoidCyanClient.isServerInfoEnabled = v, ServerInfoManager::render);
      add("Mouse Strokes", "Mouse Strokes", () -> VoidCyanClient.isMouseStrokesEnabled, v -> VoidCyanClient.isMouseStrokesEnabled = v, MouseStrokesRenderer::render);
      add("Custom Text", "Custom Text", () -> VoidCyanClient.isTextHudEnabled, v -> VoidCyanClient.isTextHudEnabled = v, c -> TextHudRenderer.render(c, 0, 0));
      add("Watermark", "Watermark", () -> VoidCyanClient.isWatermarkEnabled, v -> VoidCyanClient.isWatermarkEnabled = v, WatermarkManager::render);
      add("ArrayList", "Array List", () -> VoidCyanClient.isArrayListEnabled, v -> VoidCyanClient.isArrayListEnabled = v, ArrayListManager::render);
      add("Action Delay", "Action Delay", () -> VoidCyanClient.isActionDelayEnabled, v -> VoidCyanClient.isActionDelayEnabled = v, c -> ActionDelay.render(c, true));
      add("Heal Counter", "Heal Counter", () -> VoidCyanClient.isHealCounterEnabled, v -> VoidCyanClient.isHealCounterEnabled = v, c -> HealCounter.render(c, true));
      add("Supplies HUD", "Supplies HUD", () -> com.voidcyan.client.module.SuppliesHud.enabled, v -> com.voidcyan.client.module.SuppliesHud.enabled = v, c -> com.voidcyan.client.module.SuppliesHud.render(c, true));
      add("Elytra HUD", "Elytra HUD", () -> com.voidcyan.client.module.ElytraHud.enabled, v -> com.voidcyan.client.module.ElytraHud.enabled = v, c -> com.voidcyan.client.module.ElytraHud.render(c, true));
      add("Shield Timer", "Shield Timer", () -> com.voidcyan.client.module.ShieldTimer.enabled, v -> com.voidcyan.client.module.ShieldTimer.enabled = v, c -> com.voidcyan.client.module.ShieldTimer.render(c, true));
      add("Kill Feed", "Kill Feed", () -> com.voidcyan.client.module.KillFeed.enabled, v -> com.voidcyan.client.module.KillFeed.enabled = v, c -> com.voidcyan.client.module.KillFeed.render(c, true));
      add("Kill Streak", "Kill Streak", () -> com.voidcyan.client.module.KillStreak.enabled, v -> com.voidcyan.client.module.KillStreak.enabled = v, c -> com.voidcyan.client.module.KillStreak.render(c, true));
      add("Ground Distance", "Ground Distance", () -> VoidCyanClient.isGroundDistEnabled, v -> VoidCyanClient.isGroundDistEnabled = v, c -> GroundDistance.render(c, true));
      add("DonutRegions", "Donut Regions", () -> VoidCyanClient.isDonutRegionsEnabled, v -> VoidCyanClient.isDonutRegionsEnabled = v, DonutRegionsHud::render);
      add("Minimap", "Minimap", () -> Minimap.enabled, v -> Minimap.enabled = v, Minimap::render);
      add("Now Playing", "Now Playing", () -> NowPlaying.enabled, v -> NowPlaying.enabled = v, NowPlaying::render);
   }

   /** No combo going: a 3 hit combo, past its pop. */
   private static void combo(DrawContext c) {
      int keep = VoidCyanClient.currentCombo;
      long keepT = VoidCyanClient.lastComboHitTime;
      if (keep <= 0 || System.currentTimeMillis() - keepT > VoidCyanClient.comboTimeout) {
         VoidCyanClient.currentCombo = 3;
         VoidCyanClient.lastComboHitTime = System.currentTimeMillis() - 400L;
      }
      try {
         VoidCyanClient.renderComboCounter(c);
      } finally {
         VoidCyanClient.currentCombo = keep;
         VoidCyanClient.lastComboHitTime = keepT;
      }
   }

   /** No recent hit: a 2.94 block hit. */
   private static void reach(DrawContext c) {
      float keep = VoidCyanClient.lastReachDistance;
      long keepT = VoidCyanClient.lastReachTime;
      if (System.currentTimeMillis() - keepT > 3000L) {
         VoidCyanClient.lastReachDistance = 2.94F;
         VoidCyanClient.lastReachTime = System.currentTimeMillis();
      }
      try {
         VoidCyanClient.renderReachDisplay(c);
      } finally {
         VoidCyanClient.lastReachDistance = keep;
         VoidCyanClient.lastReachTime = keepT;
      }
   }

   /** The module has a preview. */
   public static boolean has(String module) {
      Entry e = module == null ? null : MAP.get(module);
      return e != null && EditHudScreen.element(e.element) != null;
   }

   private static ClickGuiScreen.HudElement element(String module) {
      return EditHudScreen.element(MAP.get(module).element);
   }

   /** Height of the preview row. */
   public static int height(String module) {
      ClickGuiScreen.HudElement el = element(module);
      int h = Math.max(10, el.getHeight.get());
      return Math.min(MAX_H, h) + 24;
   }

   /** The preview row: a faint stage with the module drawn in its middle, shrunk to fit. */
   public static void render(DrawContext ctx, String module, int x, int y, int w) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Entry e = MAP.get(module);
      ClickGuiScreen.HudElement el = element(module);
      int sx = x + 8, sy = y + 4, sw = w - 16, sh = height(module) - 8;
      HudPaint.rect(ctx, sx, sy, sw, sh, 8, HudPaint.field(1.0F));
      var tr = mc.textRenderer;
      if (mc.player == null || mc.world == null) {
         String s = "Join a world to see the preview";
         HudPaint.text(ctx, tr, s, sx + (sw - tr.getWidth(s)) / 2, sy + sh / 2 - 4, HudPaint.muted(), true);
         return;
      }
      int ew = Math.max(1, el.getWidth.get()), eh = Math.max(1, el.getHeight.get());
      float s = Math.min(1.0F, Math.min((sw - 16.0F) / ew, (sh - 12.0F) / eh));
      ctx.enableScissor(sx, sy, sx + sw, sy + sh);
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(sx + (sw - ew * s) / 2.0F, sy + (sh - eh * s) / 2.0F);
      ctx.getMatrices().scale(s, s);
      draw(ctx, e);
      ctx.getMatrices().popMatrix();
      ctx.disableScissor();
   }

   /** The module's own HUD drawing at 0, 0 of the current matrices, as if no menu were open and the module were on. */
   private static void draw(DrawContext ctx, Entry e) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return;
      boolean was = e.on.getAsBoolean();
      Screen keep = mc.currentScreen;
      active = true;
      try {
         mc.currentScreen = null;
         if (!was) e.set.accept(true);
         e.draw.accept(ctx);
      } catch (RuntimeException ex) {
         // A module that can't draw outside the game just shows no preview
      } finally {
         mc.currentScreen = keep;
         if (!was) e.set.accept(false);
         active = false;
      }
   }

   /** The HUD editor element shows its real look there (drawn by the HUD itself, or by drawInEditor). */
   public static boolean liveInEditor(String element) {
      return BY_ELEMENT.containsKey(element);
   }

   /** For the HUD editor: draws an element the HUD hides while a menu is open, at its spot and size. */
   public static void drawInEditor(DrawContext ctx, String element, int x, int y, float scale) {
      Entry e = BY_ELEMENT.get(element);
      if (e == null || !e.hidden) return;
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x, y);
      ctx.getMatrices().scale(scale, scale);
      draw(ctx, e);
      ctx.getMatrices().popMatrix();
   }
}
