package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.DeathInfoManager;
import com.voidcyan.client.module.DeathInfoManager.Death;
import com.voidcyan.client.module.WaypointShare;
import com.voidcyan.client.util.WaypointManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Death Info: the death log (each death with its coordinates, and Waypoint / Copy / Share / delete), then the HUD
 * panel and what happens when you die.
 */
public class DeathInfoSettingsScreen extends BaseSettingsScreen {
   private String status = "";
   private long statusAt;
   private long clearArmedAt;

   public DeathInfoSettingsScreen(Screen parent) {
      super(parent, "Death Info Settings");
   }

   private void say(String s) {
      this.status = s;
      this.statusAt = System.currentTimeMillis();
   }

   @Override
   protected String subtitleOverride() {
      if (!this.status.isEmpty() && System.currentTimeMillis() - this.statusAt < 2500L) return this.status;
      long shown = DeathInfoManager.deaths().stream().filter(DeathInfoManager::visible).count();
      return shown == 0 ? "No deaths logged" : shown + (shown == 1 ? " death" : " deaths") + (DeathInfoManager.thisServerOnly && this.client != null && this.client.world != null ? " on this server" : " logged");
   }

   private static boolean anyVisible() {
      return DeathInfoManager.deaths().stream().anyMatch(DeathInfoManager::visible);
   }

   @Override
   protected void buildSettings() {
      this.addSection("Death Log");
      this.addBoolean("This Server Only", () -> DeathInfoManager.thisServerOnly, val -> DeathInfoManager.thisServerOnly = val);
      this.desc("Only list deaths on the server or world you're in.");
      this.addCustom(new EmptyRow());
      this.shownIf(() -> !anyVisible());
      for (Death d : DeathInfoManager.deaths()) {
         this.addCustom(new DeathRow(d));
         this.shownIf(() -> DeathInfoManager.visible(d));
      }
      this.addCustom(new ClearRow());
      this.shownIf(DeathInfoSettingsScreen::anyVisible);

      this.addSection("HUD");
      this.addBoolean("Show On Screen", () -> VoidCyanClient.deathInfoShowOnScreen, val -> VoidCyanClient.deathInfoShowOnScreen = val);
      this.desc("Your last death on this server; move it in Edit HUD.");
      this.addBoolean("Distance & Direction", () -> DeathInfoManager.hudDistance, val -> DeathInfoManager.hudDistance = val);
      this.desc("How far away it is, with an arrow pointing there.");

      this.addSection("When You Die");
      this.addBoolean("Chat Message", () -> DeathInfoManager.chatMessage, val -> DeathInfoManager.chatMessage = val);
      this.desc("Where you died, with Waypoint and Copy buttons.");
      this.addBoolean("Panel On Death Screen", () -> DeathInfoManager.deathScreenPanel, val -> DeathInfoManager.deathScreenPanel = val);
      this.addBoolean("Auto Waypoint", () -> DeathInfoManager.autoWaypoint, val -> DeathInfoManager.autoWaypoint = val);
      this.desc("Adds a waypoint where you died.");
      this.addBoolean("Remove When Reached", () -> DeathInfoManager.removeReached, val -> DeathInfoManager.removeReached = val);
      this.desc("Death waypoints go away once you get back there.");
      this.addIntSlider("Deaths To Keep", 10, 200, () -> DeathInfoManager.keep, val -> DeathInfoManager.keep = val);
   }

   private static int dimColor(String dim) {
      return switch (dim) {
         case "overworld" -> 0x5BE37D;
         case "the_nether" -> 0xFF5A4A;
         case "the_end" -> 0xC07CFF;
         default -> 0x9AA0AE;
      };
   }

   /** "Nothing here yet." */
   private static final class EmptyRow implements CustomRow {
      @Override
      public int height() {
         return 40;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         String s = DeathInfoManager.thisServerOnly && !DeathInfoManager.currentServer().isEmpty() ? "No deaths on this server yet" : "No deaths logged yet";
         text(ctx, s, x + (w - tr().getWidth(s)) / 2, y + 16, muted());
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         return false;
      }
   }

   /** One death: what killed you, where, when; Waypoint / Copy / Share, and ✕ to delete it. */
   private final class DeathRow implements CustomRow {
      private final Death d;

      DeathRow(Death d) {
         this.d = d;
      }

      @Override
      public int height() {
         return 58;
      }

      private int[] deleteRect(int x, int y, int w) {
         return new int[]{x + w - 16, y + 7, 16, 16};
      }

      /** Waypoint, Copy and Share buttons, right-aligned on the bottom line: {x, y, w} each. */
      private int[][] chips(int x, int y, int w) {
         String[] labels = {"Waypoint", "Copy", "Share"};
         int[][] out = new int[3][];
         int bx = x + w;
         for (int i = labels.length - 1; i >= 0; i--) {
            int bw = tr().getWidth(labels[i]) + 14;
            bx -= bw;
            out[i] = new int[]{bx, y + 33, bw};
            bx -= 4;
         }
         return out;
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         boolean hov = GuiStyle.inRect(mx, my, x - 8, y + 3, w + 16, 52);
         Round.rect(ctx, x - 8, y + 3, w + 16, 52, Math.min(9, cr() + 3), SettingsStyle.overlay(hov ? 0x12 : 0x08));
         // Dimension dot, cause, delete
         Round.circle(ctx, x, y + 11, 7, 0xFF000000 | dimColor(this.d.dimension()));
         int[] del = this.deleteRect(x, y, w);
         boolean delHov = GuiStyle.inRect(mx, my, del[0], del[1], del[2], del[3]);
         if (delHov) Round.circle(ctx, del[0], del[1], 16, 0x40FF5A5A);
         text(ctx, "✕", del[0] + (16 - tr().getWidth("✕")) / 2, del[1] + 4, delHov ? 0xFFFF7070 : muted());
         text(ctx, ellipsis(this.d.cause(), w - 12 - 22), x + 12, y + 9, fg());
         // Coordinates and dimension
         String coords = DeathInfoManager.coords(this.d);
         text(ctx, coords, x + 12, y + 21, soft());
         text(ctx, " · " + WaypointManager.dimensionLabel(this.d.dimension()), x + 12 + tr().getWidth(coords), y + 21, muted());
         // When (and where, when listing every server), then the buttons
         int[][] chips = this.chips(x, y, w);
         String when = DeathInfoManager.when(this.d.time()) + " · " + DeathInfoManager.ago(this.d.time());
         if (!DeathInfoManager.thisServerOnly && !this.d.serverLabel().isBlank()) when += " · " + this.d.serverLabel();
         text(ctx, ellipsis(when, chips[0][0] - 6 - (x + 12)), x + 12, y + 38, muted());
         String[] labels = {"Waypoint", "Copy", "Share"};
         for (int i = 0; i < 3; i++) {
            int[] c = chips[i];
            button(ctx, c[0], c[1], c[2], labels[i], GuiStyle.inRect(mx, my, c[0], c[1], c[2], 18), accent & 0xFFFFFF);
         }
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         int[] del = this.deleteRect(x, y, w);
         if (GuiStyle.inRect(mx, my, del[0], del[1], del[2], del[3])) {
            DeathInfoManager.remove(this.d);
            DeathInfoSettingsScreen.this.say("Death at " + DeathInfoManager.coords(this.d) + " deleted");
            DeathInfoSettingsScreen.this.rebuild();
            return true;
         }
         int[][] chips = this.chips(x, y, w);
         for (int i = 0; i < 3; i++) {
            if (!GuiStyle.inRect(mx, my, chips[i][0], chips[i][1], chips[i][2], 18)) continue;
            MinecraftClient mc = MinecraftClient.getInstance();
            switch (i) {
               case 0 -> {
                  if (mc.world == null) DeathInfoSettingsScreen.this.say("Join a world to add waypoints");
                  else DeathInfoSettingsScreen.this.say(DeathInfoManager.addWaypoint(this.d) ? "Waypoint added" : "There's a waypoint there already");
               }
               case 1 -> {
                  mc.keyboard.setClipboard(this.d.x() + " " + this.d.y() + " " + this.d.z());
                  DeathInfoSettingsScreen.this.say("Copied " + DeathInfoManager.coords(this.d));
               }
               default -> {
                  if (mc.world == null) DeathInfoSettingsScreen.this.say("Join a world to share in chat");
                  else WaypointShare.openInChat(DeathInfoManager.waypointOf(this.d));
               }
            }
            return true;
         }
         return false;
      }
   }

   /** "Clear All" under the list (press twice). */
   private final class ClearRow implements CustomRow {
      @Override
      public int height() {
         return 30;
      }

      private boolean armed() {
         return System.currentTimeMillis() - DeathInfoSettingsScreen.this.clearArmedAt < 3000L;
      }

      private String label() {
         return this.armed() ? "Sure? Click again" : DeathInfoManager.thisServerOnly && !DeathInfoManager.currentServer().isEmpty() ? "Clear This Server" : "Clear All";
      }

      @Override
      public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
         String l = this.label();
         int bw = tr().getWidth(l) + 16, bx = x + w - bw;
         button(ctx, bx, y + 7, bw, l, GuiStyle.inRect(mx, my, bx, y + 7, bw, 18), this.armed() ? 0xFF5A5A : accent & 0xFFFFFF);
      }

      @Override
      public boolean click(double mx, double my, int x, int y, int w) {
         String l = this.label();
         int bw = tr().getWidth(l) + 16, bx = x + w - bw;
         if (!GuiStyle.inRect(mx, my, bx, y + 7, bw, 18)) return false;
         if (!this.armed()) {
            DeathInfoSettingsScreen.this.clearArmedAt = System.currentTimeMillis();
            return true;
         }
         DeathInfoSettingsScreen.this.clearArmedAt = 0L;
         DeathInfoManager.clear(DeathInfoManager.thisServerOnly);
         DeathInfoSettingsScreen.this.say("Death log cleared");
         DeathInfoSettingsScreen.this.rebuild();
         return true;
      }
   }
}
