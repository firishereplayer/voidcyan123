package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.CrosshairPixels;
import com.voidcyan.client.module.CrosshairTargets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class CustomCrosshairSettingsScreen extends BaseSettingsScreen {
   public static final String[] STYLES = {"Cross", "Dot", "Circle", "Custom"};

   public CustomCrosshairSettingsScreen(Screen parent) {
      super(parent, "Custom Crosshair Settings");
   }

   private static final int PREVIEW_H = 84;

   /** Live preview: your crosshair on a sky backdrop (twice its size), plus each on-target crosshair that is on. */
   private static void preview(DrawContext ctx, int x, int y, int w) {
      var tr = MinecraftClient.getInstance().textRenderer;
      java.util.List<CrosshairTargets.Group> groups = new java.util.ArrayList<>();
      groups.add(null);
      for (CrosshairTargets.Group g : new CrosshairTargets.Group[]{CrosshairTargets.PLAYERS, CrosshairTargets.OBJECTS, CrosshairTargets.MOBS}) {
         if (g.enabled) groups.add(g);
      }
      int sx = x + 8, sy = y + 4, sw = w - 16, sh = PREVIEW_H - 8;
      int cellW = sw / groups.size();
      for (int i = 0; i < groups.size(); i++) {
         CrosshairTargets.Group g = groups.get(i);
         int cx0 = sx + i * cellW, cw = i == groups.size() - 1 ? sw - i * cellW : cellW - 4;
         com.voidcyan.client.module.HudPaint.rect(ctx, cx0, sy, cw, sh - 12, 8, 0xFF7F9FCC);
         int thick = Math.max(1, VoidCyanClient.crosshairThickness);
         int extent = g != null || VoidCyanClient.crosshairStyle == 3 ? CrosshairPixels.SIZE * thick
            : VoidCyanClient.crosshairStyle == 1 ? thick * 2 + 1 : VoidCyanClient.crosshairSize * 2 + thick * 2 + 1;
         float k = Math.max(1.0F, Math.min(2.0F, Math.min(cw - 12.0F, sh - 24.0F) / Math.max(1, extent)));
         float mx = cx0 + cw / 2.0F, my = sy + (sh - 12) / 2.0F;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(mx, my);
         ctx.getMatrices().scale(k, k);
         if (g == null) com.voidcyan.client.module.CrosshairStyle.draw(ctx, 0, 0);
         else com.voidcyan.client.module.CrosshairStyle.drawTarget(ctx, 0, 0, g);
         ctx.getMatrices().popMatrix();
         String label = g == null ? STYLES[Math.max(0, Math.min(STYLES.length - 1, VoidCyanClient.crosshairStyle))] : g.name;
         if (tr.getWidth(label) > cw - 4) label = tr.trimToWidth(label, Math.max(0, cw - 4 - tr.getWidth("..."))).trim() + "...";
         com.voidcyan.client.module.HudPaint.text(ctx, tr, label, cx0 + (cw - tr.getWidth(label)) / 2, sy + sh - 9,
            com.voidcyan.client.module.HudPaint.muted(), true);
      }
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return PREVIEW_H;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            preview(ctx, x, y, w);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });
      this.addEnum("Crosshair Style", STYLES, () -> Math.max(0, Math.min(STYLES.length - 1, VoidCyanClient.crosshairStyle)), val -> VoidCyanClient.crosshairStyle = val);
      this.addButton("Draw Crosshair", "Draw", () -> this.client.setScreen(new CrosshairEditorScreen(this)));
      this.desc("Draw your own crosshair pixel by pixel (used by the Custom style).");
      this.addColorPicker("Color", () -> VoidCyanClient.crosshairRed << 16 | VoidCyanClient.crosshairGreen << 8 | VoidCyanClient.crosshairBlue, rgb -> {
         VoidCyanClient.crosshairRed = rgb >> 16 & 255;
         VoidCyanClient.crosshairGreen = rgb >> 8 & 255;
         VoidCyanClient.crosshairBlue = rgb & 255;
      });
      this.addTransparency("Transparency", 0, 255, () -> VoidCyanClient.crosshairAlpha, val -> VoidCyanClient.crosshairAlpha = val);
      this.addIntSlider("Size", 1, 20, () -> VoidCyanClient.crosshairSize, val -> VoidCyanClient.crosshairSize = val);
      this.addIntSlider("Crosshair Thickness", 1, 5, () -> VoidCyanClient.crosshairThickness, val -> VoidCyanClient.crosshairThickness = val);
      this.addBoolean("Crosshair Dot", () -> VoidCyanClient.crosshairDot, val -> VoidCyanClient.crosshairDot = val);

      this.addSection("On Targets");
      this.addBoolean("Players", () -> CrosshairTargets.PLAYERS.enabled, val -> CrosshairTargets.PLAYERS.enabled = val);
      this.desc("Its own crosshair while you aim at a player (within reach, not invisible ones).");
      this.target(CrosshairTargets.PLAYERS);
      this.addBoolean("Crystals, Carts & Anchors", () -> CrosshairTargets.OBJECTS.enabled, val -> CrosshairTargets.OBJECTS.enabled = val);
      this.desc("End crystals, minecarts, and respawn anchors with at least one glowstone in them.");
      this.target(CrosshairTargets.OBJECTS);
      this.addBoolean("Mobs", () -> CrosshairTargets.MOBS.enabled, val -> CrosshairTargets.MOBS.enabled = val);
      this.addMultiSelect("Which Mobs", CrosshairTargets.mobNames(), CrosshairTargets::mobPicks, CrosshairTargets::setMobPicks);
      this.shownIf(() -> CrosshairTargets.MOBS.enabled);
      this.target(CrosshairTargets.MOBS);

      this.addSection("Elytra");
      this.addBoolean("Elytra Indicator", () -> VoidCyanClient.crosshairElytra, val -> VoidCyanClient.crosshairElytra = val);
      this.desc("While gliding: your elytra and how much durability it has left, under the crosshair.");
   }

   /** Draw button and color of a target group (shown while it's on). */
   private void target(CrosshairTargets.Group g) {
      this.addButton("Draw " + g.name + " Crosshair", "Draw", () -> this.client.setScreen(
         new CrosshairEditorScreen(this, "Draw " + g.name + " Crosshair", () -> g.pixels, v -> g.pixels = v, () -> g.color, g.defaultPixels())));
      this.shownIf(() -> g.enabled);
      this.addColorPicker(g.name + " Color", () -> g.color, v -> g.color = v & 0xFFFFFF);
      this.shownIf(() -> g.enabled);
   }
}
