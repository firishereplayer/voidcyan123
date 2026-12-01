package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.Round;
import com.voidcyan.client.screen.StyleFields;
import com.voidcyan.client.util.WaypointManager;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/**
 * Death Info. Every death is logged (where, when, what killed you, on which server) and kept across restarts in
 * config/voidcyan/deaths.txt; the settings screen lists them with their coordinates (add a waypoint, copy, share,
 * delete). The HUD panel shows your last death on this server with the distance and direction to it, the death screen
 * shows where you died, and chat gets a line with clickable [+ Waypoint] / [Copy].
 */
public final class DeathInfoManager {
   /** One death. guessed: the cause was worked out by us (no death message arrived). */
   public record Death(long time, String server, String serverLabel, String dimension, int x, int y, int z, String cause, boolean guessed) {
   }

   // ---- options (saved with the config, prefix "di.") ----
   public static boolean hudDistance = true;
   public static boolean deathScreenPanel = true;
   public static boolean chatMessage = true;
   public static boolean autoWaypoint = false;
   public static boolean removeReached = true;
   public static boolean thisServerOnly = true;
   public static int keep = 50;
   /** From a death until you've been alive a couple of seconds (kept across restarts, see record). */
   public static boolean pendingRespawn = false;

   private static final List<Death> DEATHS = new ArrayList<>();
   private static final File FILE = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("voidcyan/deaths.txt").toFile();
   private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d");
   private static final String WAYPOINT_ICON = "minecraft:skeleton_skull";
   private static final int RED = 0xFF5A5A;
   private static boolean loaded;
   /** The last death config entry of the old module (one death only), moved into the log once. */
   private static String legacyCause = "";

   private DeathInfoManager() {
   }

   // ---------------- the log ----------------

   /** Every logged death, newest first (a copy). */
   public static List<Death> deaths() {
      ensureLoaded();
      return new ArrayList<>(DEATHS);
   }

   /** Server id of the world you're in ("" on the title screen). */
   public static String currentServer() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.world == null ? "" : WaypointManager.resolveServerId(mc);
   }

   /** Deaths the settings list and HUD show: this server's, or all of them. */
   public static boolean visible(Death d) {
      String here = currentServer();
      return !thisServerOnly || here.isEmpty() || d.server().equals(here);
   }

   /** Your last death in this world (or anywhere, outside one). */
   public static Death last() {
      ensureLoaded();
      String here = currentServer();
      for (Death d : DEATHS) if (here.isEmpty() || d.server().equals(here)) return d;
      return null;
   }

   public static void remove(Death d) {
      ensureLoaded();
      if (DEATHS.remove(d)) changed();
   }

   public static void clear(boolean thisServer) {
      ensureLoaded();
      String here = currentServer();
      DEATHS.removeIf(d -> !thisServer || here.isEmpty() || d.server().equals(here));
      changed();
   }

   private static void changed() {
      while (DEATHS.size() > Math.max(1, keep)) DEATHS.remove(DEATHS.size() - 1);
      VoidCyanClient.hasDeathInfo = !DEATHS.isEmpty();
      save();
   }

   private static void ensureLoaded() {
      if (loaded) return;
      loaded = true;
      try {
         if (FILE.exists()) {
            for (String line : Files.readAllLines(FILE.toPath(), StandardCharsets.UTF_8)) {
               String[] p = line.split("\t", -1);
               if (p.length < 9) continue;
               try {
                  DEATHS.add(new Death(Long.parseLong(p[0]), p[1], p[2], p[3], Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]), p[8],
                     p[7].equals("1")));
               } catch (NumberFormatException ignored) {
               }
            }
         } else if (VoidCyanClient.hasDeathInfo && VoidCyanClient.lastDeathTime > 0L) {
            // The old module kept only your last death: keep it as the first entry
            String dim = VoidCyanClient.lastDeathDimension == null || VoidCyanClient.lastDeathDimension.isBlank() ? "overworld" : VoidCyanClient.lastDeathDimension;
            DEATHS.add(new Death(VoidCyanClient.lastDeathTime, "", "Unknown server", dim, VoidCyanClient.lastDeathX, VoidCyanClient.lastDeathY,
               VoidCyanClient.lastDeathZ, legacyCause.isBlank() ? "Unknown cause" : legacyCause, legacyCause.isBlank()));
            save();
         }
      } catch (Exception e) {
         System.err.println("[VoidCyan] Couldn't read the death log: " + e);
      }
      VoidCyanClient.hasDeathInfo = !DEATHS.isEmpty();
   }

   private static void save() {
      try {
         FILE.getParentFile().mkdirs();
         StringBuilder sb = new StringBuilder();
         for (Death d : DEATHS) {
            sb.append(d.time()).append('\t').append(clean(d.server())).append('\t').append(clean(d.serverLabel())).append('\t').append(clean(d.dimension()))
               .append('\t').append(d.x()).append('\t').append(d.y()).append('\t').append(d.z()).append('\t').append(d.guessed() ? "1" : "0").append('\t')
               .append(clean(d.cause())).append('\n');
         }
         Files.writeString(FILE.toPath(), sb.toString(), StandardCharsets.UTF_8);
      } catch (Exception e) {
         System.err.println("[VoidCyan] Couldn't save the death log: " + e);
      }
   }

   private static String clean(String s) {
      return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
   }

   // ---------------- recording ----------------

   public static void recordDeathFromDeathScreen(Text deathMessage, ClientPlayerEntity player) {
      record(deathMessage != null ? deathMessage.getString() : "");
   }

   public static void recordDeathLocation(MinecraftClient client) {
      record("");
   }

   public static void recordDeathMessage(DeathMessageS2CPacket packet, MinecraftClient client) {
      if (client.player != null && packet.playerId() == client.player.getId()) record(packet.message().getString());
   }

   /**
    * Logs the death you just had. The death message packet and the death screen both report it, and joining a world
    * where you're still dead shows it again, so a report at the same spot before you've respawned only fills in the
    * cause.
    */
   private static void record(String cause) {
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayerEntity p = mc.player;
      if (!VoidCyanClient.isDeathInfoEnabled || p == null || mc.world == null) return;
      ensureLoaded();
      int x = MathHelper.floor(p.getX()), y = MathHelper.floor(p.getY()), z = MathHelper.floor(p.getZ());
      String dim = mc.world.getRegistryKey().getValue().getPath();
      String server = WaypointManager.resolveServerId(mc);
      long now = System.currentTimeMillis();
      boolean guessed = cause == null || cause.isBlank();
      if (!DEATHS.isEmpty()) {
         Death d = DEATHS.get(0);
         boolean same = d.server().equals(server) && d.dimension().equals(dim) && Math.abs(d.x() - x) <= 2 && Math.abs(d.z() - z) <= 2;
         if (same && (pendingRespawn || now - d.time() < 5000L)) {
            if (d.guessed() && !guessed) {
               DEATHS.set(0, new Death(d.time(), d.server(), d.serverLabel(), d.dimension(), d.x(), d.y(), d.z(), cause, false));
               changed();
            }
            return;
         }
      }
      Death d = new Death(now, server, WaypointManager.getCurrentServerLabel(mc), dim, x, y, z, guessed ? guessCause(mc) : cause, guessed);
      DEATHS.add(0, d);
      VoidCyanClient.lastDeathX = x;
      VoidCyanClient.lastDeathY = y;
      VoidCyanClient.lastDeathZ = z;
      VoidCyanClient.lastDeathDimension = dim;
      VoidCyanClient.lastDeathTime = now;
      pendingRespawn = true;
      VoidCyanClient.markConfigDirty();
      changed();
      if (autoWaypoint) addWaypoint(d);
      if (chatMessage) chat(d);
   }

   private static String guessCause(MinecraftClient client) {
      return switch (VoidCyanClient.getKillType(client.player)) {
         case "crystal" -> "Killed by an End Crystal";
         case "anchor" -> "Killed by a Respawn Anchor";
         case "melee" -> "Killed in combat";
         default -> "Unknown cause";
      };
   }

   /** "You died at 120, 64, -340 (Overworld) [+ Waypoint] [Copy]" in chat. */
   private static void chat(Death d) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      String coords = d.x() + ", " + d.y() + ", " + d.z();
      Text waypoint = Text.literal("[+ Waypoint]").styled(s -> s.withColor(Formatting.GREEN).withBold(true)
         .withClickEvent(new ClickEvent.RunCommand("/vcwaypoint add " + WaypointShare.encode(waypointOf(d))))
         .withHoverEvent(new HoverEvent.ShowText(Text.literal("Add a waypoint where you died"))));
      Text copy = Text.literal("[Copy]").styled(s -> s.withColor(Formatting.AQUA)
         .withClickEvent(new ClickEvent.CopyToClipboard(d.x() + " " + d.y() + " " + d.z()))
         .withHoverEvent(new HoverEvent.ShowText(Text.literal("Copy the coordinates"))));
      mc.player.sendMessage(Text.literal("☠ ").withColor(RED)
         .append(Text.literal("You died at ").formatted(Formatting.GRAY))
         .append(Text.literal(coords).formatted(Formatting.WHITE))
         .append(Text.literal(" (" + WaypointManager.dimensionLabel(d.dimension()) + ") ").formatted(Formatting.GRAY))
         .append(waypoint).append(Text.literal(" ")).append(copy), false);
   }

   // ---------------- waypoints ----------------

   /** A death as a waypoint: red, skull icon, named after the time. */
   public static WaypointManager.Waypoint waypointOf(Death d) {
      return new WaypointManager.Waypoint("Death " + clock(d.time()), d.x(), d.y(), d.z(), d.dimension(), RED, true, true, 10, 100, true, true, WAYPOINT_ICON, 0);
   }

   /** Adds a waypoint at this death unless one is there already; false when it was. */
   public static boolean addWaypoint(Death d) {
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (wp.x == d.x() && wp.y == d.y() && wp.z == d.z() && d.dimension().equals(wp.dimension)) return false;
      }
      WaypointManager.addWaypoint(waypointOf(d));
      return true;
   }

   /** Death waypoints you've been well away from since they were made (you stand on the spot when you die). */
   private static final java.util.Set<WaypointManager.Waypoint> LEFT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

   /** Every tick: death waypoints you've walked back to are removed (when that option is on). */
   public static void tick(MinecraftClient mc) {
      // Alive for two seconds: respawned (just after joining, health hasn't arrived yet, so wait a little)
      if (pendingRespawn && mc.player != null && mc.player.isAlive() && mc.player.age > 40) {
         pendingRespawn = false;
         VoidCyanClient.markConfigDirty();
      }
      if (!VoidCyanClient.isDeathInfoEnabled || !removeReached || mc.player == null || mc.world == null || mc.player.age % 10 != 0) return;
      if (!mc.player.isAlive()) return;
      String dim = mc.world.getRegistryKey().getValue().getPath();
      WaypointManager.Waypoint reached = null;
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (!WAYPOINT_ICON.equals(wp.iconItem) || wp.name == null || !wp.name.startsWith("Death ") || !dim.equals(wp.dimension)) continue;
         double dist2 = mc.player.squaredDistanceTo(wp.x + 0.5, wp.y + 0.5, wp.z + 0.5);
         if (dist2 > 24.0 * 24.0) LEFT.add(wp);
         else if (dist2 < 16.0 && LEFT.contains(wp)) {
            reached = wp;
            break;
         }
      }
      if (reached != null) {
         WaypointManager.removeWaypoint(reached);
         mc.player.sendMessage(Text.literal("☠ ").withColor(RED).append(Text.literal("You reached " + reached.name + ", waypoint removed").formatted(Formatting.GRAY)), false);
      }
   }

   // ---------------- config ----------------

   public static void load(Properties props) {
      StyleFields.load(DeathInfoManager.class, "di.", props);
      legacyCause = props.getProperty("lastDeathCause", "");
      loaded = false;
      DEATHS.clear();
      ensureLoaded();
   }

   public static void save(Properties props) {
      StyleFields.save(DeathInfoManager.class, "di.", props);
   }

   // ---------------- text helpers ----------------

   public static String clock(long t) {
      return t <= 0L ? "--:--" : Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(CLOCK);
   }

   /** "Today 14:32", "Yesterday 09:10", "Oct 21 18:02". */
   public static String when(long t) {
      ZonedDateTime z = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault());
      LocalDate today = LocalDate.now();
      String day = z.toLocalDate().equals(today) ? "Today" : z.toLocalDate().equals(today.minusDays(1)) ? "Yesterday" : z.format(DATE);
      return day + " " + z.format(CLOCK);
   }

   public static String ago(long t) {
      long s = Math.max(0L, (System.currentTimeMillis() - t) / 1000L);
      if (s < 60L) return s + "s ago";
      if (s < 3600L) return s / 60L + "m ago";
      return s < 86400L ? s / 3600L + "h ago" : s / 86400L + "d ago";
   }

   public static String coords(Death d) {
      return d.x() + ", " + d.y() + ", " + d.z();
   }

   // ---------------- HUD panel ----------------

   private static final int PAD = 6, LINE = 11;

   /** The panel's lines: cause, coordinates, and when (plus how far and which way, in the same dimension). */
   private static String[] lines(Death d) {
      String third = ago(d.time());
      MinecraftClient mc = MinecraftClient.getInstance();
      if (showsDistance(mc, d)) {
         double dx = d.x() + 0.5 - mc.player.getX(), dz = d.z() + 0.5 - mc.player.getZ();
         third += " · " + Math.round(Math.sqrt(dx * dx + dz * dz)) + "m";
      }
      return new String[]{d.cause(), coords(d) + " · " + WaypointManager.dimensionLabel(d.dimension()), third};
   }

   /** Distance and arrow: same dimension, alive (not on the death screen, where you're on the spot anyway). */
   private static boolean showsDistance(MinecraftClient mc, Death d) {
      return hudDistance && mc.player != null && mc.world != null && mc.player.isAlive() && d.dimension().equals(mc.world.getRegistryKey().getValue().getPath());
   }

   private static Death shown() {
      Death d = last();
      return d != null ? d : new Death(System.currentTimeMillis(), "", "", "overworld", 100, 64, -200, "Slain by Zombie", false);
   }

   public static int getWidth(MinecraftClient client) {
      TextRenderer tr = client.textRenderer;
      if (tr == null) return 150;
      int w = 0;
      String[] l = lines(shown());
      w = Math.max(w, Math.min(200, tr.getWidth(l[0])) + 14);
      w = Math.max(w, tr.getWidth(l[1]));
      w = Math.max(w, tr.getWidth(l[2]) + (showsDistance(client, shown()) ? 12 : 0));
      return w + PAD * 2 + 3;
   }

   public static int getHeight() {
      return PAD * 2 + LINE * 3 - 2;
   }

   public static void render(DrawContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      Death d = last();
      if (client.currentScreen == null && d != null) drawPanel(context, client, d);
   }

   public static void renderOnDeathScreen(DrawContext context, int screenWidth, int screenHeight) {
      MinecraftClient client = MinecraftClient.getInstance();
      Death d = last();
      if (!deathScreenPanel || d == null) return;
      context.getMatrices().pushMatrix();
      context.getMatrices().translate(10.0F, screenHeight / 4.0F + 8.0F);
      context.getMatrices().scale(VoidCyanClient.deathInfoScale, VoidCyanClient.deathInfoScale);
      drawPanel(context, client, d);
      context.getMatrices().popMatrix();
   }

   private static void drawPanel(DrawContext c, MinecraftClient client, Death d) {
      TextRenderer tr = client.textRenderer;
      int w = getWidth(client), h = getHeight();
      Round.rect(c, 0, 0, w, h, 6, 0xC0101016);
      Round.rect(c, 0, 0, 3, h, 1, 0xFF000000 | RED);
      String[] l = lines(d);
      int x = PAD + 3, y = PAD;
      c.drawText(tr, Text.literal("☠"), x, y, 0xFF000000 | RED, true);
      c.drawText(tr, Text.literal(tr.trimToWidth(l[0], 200)), x + 12, y, 0xFFFFFFFF, true);
      c.drawText(tr, Text.literal(l[1]), x, y + LINE, 0xFFD8DCE6, true);
      c.drawText(tr, Text.literal(l[2]), x, y + LINE * 2, 0xFF9AA0AE, true);
      if (showsDistance(client, d)) {
         // Arrow toward the death point, relative to where you're looking
         double dx = d.x() + 0.5 - client.player.getX(), dz = d.z() + 0.5 - client.player.getZ();
         float target = (float)Math.toDegrees(Math.atan2(-dx, dz));
         float rel = MathHelper.wrapDegrees(target - client.player.getYaw());
         arrow(c, x + tr.getWidth(l[2]) + 8, y + LINE * 2 + 4, (float)Math.toRadians(rel), 0xFF000000 | RED);
      }
   }

   /** A small arrow at (cx, cy) pointing up when angle is 0 (straight ahead), turning clockwise. */
   private static void arrow(DrawContext c, int cx, int cy, float angle, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(cx, cy);
      c.getMatrices().rotate(angle);
      c.fill(-1, -4, 0, -3, argb);
      c.fill(-2, -3, 1, -2, argb);
      c.fill(-3, -2, 2, -1, argb);
      c.fill(-1, -1, 0, 4, argb);
      c.getMatrices().popMatrix();
   }
}
