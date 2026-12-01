package com.voidcyan.client.screen;

import com.voidcyan.client.module.HudCards;
import com.voidcyan.client.module.SessionRecap;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class SessionRecapSettingsScreen extends BaseSettingsScreen {
   public SessionRecapSettingsScreen(Screen parent) {
      super(parent, "Session Recap Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return SessionRecap.H + 16;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            float t = (System.currentTimeMillis() % 6000L) / 6000.0F;
            SessionRecap.renderCard(ctx, x + (w - SessionRecap.W) / 2, y + 8, SessionRecap.current(), 1.0F - t);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });

      this.addIntSliderFormatted("Show For", 5, 60, () -> SessionRecap.showSeconds, v -> SessionRecap.showSeconds = v, v -> v + "s");
      this.desc("Click the card to close it sooner.");
      this.addEnum("Corner", SessionRecap.CORNERS, () -> SessionRecap.corner, v -> SessionRecap.corner = v);
      this.addBoolean("Skip Short Sessions", () -> SessionRecap.skipShort, v -> SessionRecap.skipShort = v);
      this.desc("No card when you were on for less than a minute.");
      this.addEnum("Theme", HudCards.THEMES, () -> SessionRecap.theme, v -> SessionRecap.theme = v);
      this.addTransparency("Background Transparency", 0, 100, () -> SessionRecap.opacity, v -> SessionRecap.opacity = v);
   }
}
