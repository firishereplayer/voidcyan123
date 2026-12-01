package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.WorldMap;
import com.voidcyan.client.util.WaypointManager;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import org.lwjgl.glfw.GLFW;

/**
 * The world map: everything you've explored on this server in this dimension. Drag to move, scroll to zoom around the
 * cursor, right-click to put a waypoint there, C or Space to jump back to yourself, the World Map key or Esc to close.
 */
public class WorldMapScreen extends Screen {
   /** GUI pixels per block (kept while the game runs). */
   private static double zoom = 2.0;
   private double viewX, viewZ;
   private int mouseX, mouseY;
   private String status = "";
   private long statusAt;

   /** Dev visual test: zoom level for the next map opened. */
   static void uiTestZoom(double z) {
      zoom = z;
   }

   public WorldMapScreen() {
      super(Text.literal("World Map"));
      var mc = net.minecraft.client.MinecraftClient.getInstance();
      if (mc.player != null) {
         this.viewX = mc.player.getX();
         this.viewZ = mc.player.getZ();
      }
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   private double blockX(double sx) {
      return this.viewX + (sx - this.width / 2.0) / zoom;
   }

   private double blockZ(double sy) {
      return this.viewZ + (sy - this.height / 2.0) / zoom;
   }

   private float screenX(double bx) {
      return (float)(this.width / 2.0 + (bx - this.viewX) * zoom);
   }

   private float screenY(double bz) {
      return (float)(this.height / 2.0 + (bz - this.viewZ) * zoom);
   }

   private void say(String s) {
      this.status = s;
      this.statusAt = System.currentTimeMillis();
   }

   @Override
   public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
      c.fill(0, 0, this.width, this.height, 0xFF0B0D12);
   }

   @Override
   public void render(DrawContext c, int mouseX, int mouseY, float delta) {
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      super.render(c, mouseX, mouseY, delta);
      if (this.client == null || this.client.world == null || this.client.player == null) return;
      int accent = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;

      // ---- explored regions (a couple more are read from disk each frame while you look around)
      int rs = WorldMap.RS;
      int rx0 = Math.floorDiv(MathHelper.floor(this.blockX(0)), rs), rx1 = Math.floorDiv(MathHelper.floor(this.blockX(this.width)), rs);
      int rz0 = Math.floorDiv(MathHelper.floor(this.blockZ(0)), rs), rz1 = Math.floorDiv(MathHelper.floor(this.blockZ(this.height)), rs);
      int loads = 0;
      for (int rz = rz0; rz <= rz1; rz++) {
         for (int rx = rx0; rx <= rx1; rx++) {
            if (!WorldMap.loaded(rx, rz)) {
               if (!WorldMap.known(rx, rz) || loads >= 2) continue;
               loads++;
            }
            WorldMap.Region r = WorldMap.region(rx, rz, false);
            if (r == null) continue;
            Identifier id = WorldMap.texture(r);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(this.screenX((double)rx * rs), this.screenY((double)rz * rs));
            c.getMatrices().scale((float)zoom, (float)zoom);
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, rs, rs, rs, rs);
            c.getMatrices().popMatrix();
         }
      }

      // ---- chunk grid when zoomed in
      if (zoom >= 3.0) {
         int line = 0x18FFFFFF;
         for (int bx = MathHelper.floor(this.blockX(0)) >> 4 << 4; bx <= this.blockX(this.width); bx += 16) {
            int sx = Math.round(this.screenX(bx));
            c.fill(sx, 0, sx + 1, this.height, line);
         }
         for (int bz = MathHelper.floor(this.blockZ(0)) >> 4 << 4; bz <= this.blockZ(this.height); bz += 16) {
            int sy = Math.round(this.screenY(bz));
            c.fill(0, sy, this.width, sy + 1, line);
         }
      }

      // ---- waypoints in this dimension
      String dim = this.client.world.getRegistryKey().getValue().getPath();
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (!wp.enabled || !dim.equals(wp.dimension)) continue;
         int sx = Math.round(this.screenX(wp.x + 0.5)), sy = Math.round(this.screenY(wp.z + 0.5));
         if (sx < -40 || sy < -20 || sx > this.width + 40 || sy > this.height + 20) continue;
         Round.circle(c, sx - 4, sy - 4, 8, 0xFF000000);
         Round.circle(c, sx - 3, sy - 3, 6, 0xFF000000 | wp.color & 0xFFFFFF);
         if (zoom >= 0.5) GuiStyle.textCentered(c, this.textRenderer, wp.name, sx, sy - 13, 0xFFFFFFFF);
      }

      // ---- other players we can see
      for (PlayerEntity pl : this.client.world.getPlayers()) {
         if (pl == this.client.player) continue;
         int sx = Math.round(this.screenX(pl.getX())), sy = Math.round(this.screenY(pl.getZ()));
         Round.circle(c, sx - 3, sy - 3, 6, 0xFFFFFFFF);
         if (zoom >= 1.0) GuiStyle.textCentered(c, this.textRenderer, pl.getName().getString(), sx, sy - 12, 0xFFD8DCE6);
      }

      // ---- you: an arrow pointing where you look
      var p = this.client.player;
      this.arrow(c, this.screenX(p.getX()), this.screenY(p.getZ()), p.getYaw(), accent);

      // ---- top bar: title, map, hints; Center button
      Round.rect(c, 8, 8, this.width - 16, 24, 8, 0xD0101218);
      // Title in the middle (the HUD watermark sits in the top-left corner)
      String where = this.textRenderer.trimToWidth(WorldMap.label(), Math.max(40, this.width - 260));
      int tw = this.textRenderer.getWidth("World Map") + 10 + this.textRenderer.getWidth(where);
      int tx = (this.width - tw) / 2;
      GuiStyle.text(c, this.textRenderer, "World Map", tx, 16, 0xFF000000 | accent);
      GuiStyle.text(c, this.textRenderer, where, tx + this.textRenderer.getWidth("World Map") + 10, 16, 0xFFD8DCE6);
      int bw = this.textRenderer.getWidth("Center") + 16, bx = this.width - 16 - bw;
      boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, 11, bw, 18);
      Round.rect(c, bx, 11, bw, 18, 6, hov ? 0xFF2A3040 : 0xFF1C2130);
      GuiStyle.text(c, this.textRenderer, "Center", bx + 8, 16, 0xFFFFFFFF);

      // ---- bottom bar: block under the cursor, zoom, controls
      int cbx = MathHelper.floor(this.blockX(mouseX)), cbz = MathHelper.floor(this.blockZ(mouseY));
      String info = "X " + cbx + "   Z " + cbz + "   ·   " + (zoom >= 1.0 ? String.format("%.0f px per block", zoom) : String.format("%.0f blocks per px", 1.0 / zoom));
      String help = WorldMap.record ? "Drag: move · Scroll: zoom · Right-click: waypoint · C: center" : "Recording is off (Minimap settings)";
      Round.rect(c, 8, this.height - 30, this.width - 16, 22, 8, 0xD0101218);
      GuiStyle.text(c, this.textRenderer, info, 18, this.height - 23, 0xFFFFFFFF);
      String right = !this.status.isEmpty() && System.currentTimeMillis() - this.statusAt < 2500L ? this.status : help;
      GuiStyle.text(c, this.textRenderer, right, this.width - 18 - this.textRenderer.getWidth(right), this.height - 23, 0xFF9AA0AE);
   }

   /** Arrow at (x, y) facing yaw (0 = south, down on the map). */
   private void arrow(DrawContext c, float x, float y, float yaw, int accent) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().rotate((float)Math.toRadians(yaw + 180.0F));
      for (int pass = 0; pass < 2; pass++) {
         int col = pass == 0 ? 0xFF000000 : 0xFF000000 | accent;
         int grow = pass == 0 ? 1 : 0;
         // A chevron: wide at the back, a point at the front (up before turning)
         for (int row = 0; row < 8; row++) {
            int half = row / 2 + grow;
            c.fill(-half, -5 + row - grow, half + 1, -4 + row + grow, col);
         }
      }
      c.fill(-1, 0, 2, 3, 0xFF000000 | accent);
      c.getMatrices().popMatrix();
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      int bw = this.textRenderer.getWidth("Center") + 16, bx = this.width - 16 - bw;
      if (click.button() == 0 && GuiStyle.inRect(click.x(), click.y(), bx, 11, bw, 18)) {
         this.center();
         return true;
      }
      if (click.button() == 1 && this.client != null && this.client.world != null && this.client.player != null) {
         // A waypoint where you right-clicked (at the ground there when it's loaded, else at your height)
         int x = MathHelper.floor(this.blockX(click.x())), z = MathHelper.floor(this.blockZ(click.y()));
         boolean loaded = this.client.world.getChunkManager().isChunkLoaded(x >> 4, z >> 4);
         int y = loaded ? this.client.world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) : MathHelper.floor(this.client.player.getY());
         String name = "Marker " + (WaypointManager.waypoints.size() + 1);
         WaypointManager.addWaypoint(name, x, y, z, this.client.world.getRegistryKey().getValue().getPath(), VoidCyanClient.getPrimaryColor() & 0xFFFFFF);
         this.say("Added waypoint \"" + name + "\" at " + x + ", " + y + ", " + z);
         return true;
      }
      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (click.button() == 0) {
         this.viewX -= offsetX / zoom;
         this.viewZ -= offsetY / zoom;
         return true;
      }
      return super.mouseDragged(click, offsetX, offsetY);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
      if (vertical == 0.0) return false;
      // Zoom around the cursor: the block under it stays put
      double bx = this.blockX(mx), bz = this.blockZ(my);
      zoom = MathHelper.clamp(zoom * (vertical > 0 ? 1.25 : 0.8), 0.125, 16.0);
      this.viewX = bx - (mx - this.width / 2.0) / zoom;
      this.viewZ = bz - (my - this.height / 2.0) / zoom;
      return true;
   }

   private void center() {
      if (this.client != null && this.client.player != null) {
         this.viewX = this.client.player.getX();
         this.viewZ = this.client.player.getZ();
      }
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (input.key() == WorldMap.key) {
         this.close();
         return true;
      }
      if (input.key() == GLFW.GLFW_KEY_C || input.key() == GLFW.GLFW_KEY_SPACE) {
         this.center();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public void close() {
      WorldMap.saveAll();
      super.close();
   }
}
