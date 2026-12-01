package com.voidcyan.client.module;

import com.voidcyan.client.util.WaypointManager;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.StringHelper;

/**
 * Waypoints shared through chat. Sharing puts a plain line like "[Waypoint] Base @ 120 64 -340 overworld #22D3EE" in
 * the chat box (anyone can read it, VoidCyan or not). Any chat line holding one, ours or Xaero's
 * ("xaero-waypoint:Base:B:120:64:-340:11:false:0:Internal-overworld-waypoints"), gets a clickable [+ Add] that
 * saves it to your waypoints for the current server.
 */
public final class WaypointShare {
   private WaypointShare() {
   }

   private static final Pattern OURS = Pattern.compile(
      "\\[Waypoint] (.{1,40}?) @ (-?\\d{1,8}) (-?\\d{1,4}) (-?\\d{1,8})(?: ([a-z0-9_.-]{1,40}))?(?: #([0-9A-Fa-f]{6}))?"
   );
   private static final Pattern XAERO = Pattern.compile(
      "xaero-waypoint:([^:]{1,40}):[^:]*:(-?\\d{1,8}):(-?\\d{1,4}|~):(-?\\d{1,8}):(\\d{1,2}):(?:true|false):-?\\d+:?(\\S*)"
   );
   /** Xaero's 16 color indexes (the chat formatting colors). */
   private static final int[] XAERO_COLORS = {
      0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
      0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
   };

   /** A waypoint read from chat, plus where in the line it was. */
   public record Shared(String name, int x, int y, int z, String dimension, int color, int start, int end) {
   }

   /** The chat line for a waypoint. */
   public static String encode(WaypointManager.Waypoint wp) {
      String name = StringHelper.stripInvalidChars(wp.name == null ? "" : wp.name).replace("@", "").trim();
      if (name.isEmpty()) name = "Waypoint";
      if (name.length() > 40) name = name.substring(0, 40).trim();
      String dim = wp.dimension == null || wp.dimension.isEmpty() ? "overworld" : wp.dimension.toLowerCase(Locale.ROOT);
      return String.format("[Waypoint] %s @ %d %d %d %s #%06X", name, wp.x, wp.y, wp.z, dim, wp.color & 0xFFFFFF);
   }

   /** Opens the chat box with the waypoint typed in: Enter sends it, or put "/msg name " in front to send it privately. */
   public static void openInChat(WaypointManager.Waypoint wp) {
      MinecraftClient mc = MinecraftClient.getInstance();
      mc.setScreen(new ChatScreen(encode(wp), false));
   }

   /** The first shared waypoint in a line of chat, or null. */
   public static Shared find(String line) {
      if (line == null || line.isEmpty()) return null;
      Matcher m = OURS.matcher(line);
      if (m.find()) {
         try {
            String dim = m.group(5) == null ? "overworld" : m.group(5);
            int color = m.group(6) == null ? 0x22D3EE : Integer.parseInt(m.group(6), 16);
            return new Shared(m.group(1).trim(), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), dim, color,
               m.start(), m.end());
         } catch (NumberFormatException ignored) {
         }
      }

      m = XAERO.matcher(line);
      if (m.find()) {
         try {
            String world = m.group(6).toLowerCase(Locale.ROOT);
            String dim = world.contains("nether") ? "the_nether" : world.contains("the-end") || world.contains("the_end") ? "the_end" : "overworld";
            int y = m.group(3).equals("~") ? 64 : Integer.parseInt(m.group(3));
            int color = XAERO_COLORS[Math.min(15, Integer.parseInt(m.group(5)))];
            String name = m.group(1).replace("§§", ":").trim();
            return new Shared(name, Integer.parseInt(m.group(2)), y, Integer.parseInt(m.group(4)), dim, color, m.start(), m.end());
         } catch (NumberFormatException ignored) {
         }
      }

      return null;
   }

   /** Chat lines holding a shared waypoint get a clickable [+ Add] at the end. */
   public static Text decorate(Text message) {
      String line = message.getString();
      Shared s = find(line);
      if (s == null) return message;
      String raw = line.substring(s.start(), s.end());
      boolean have = has(s);
      MutableText add = Text.literal(have ? "[Saved]" : "[+ Add]").styled(st -> st
         .withColor(have ? Formatting.GRAY : Formatting.GREEN)
         .withBold(!have)
         .withClickEvent(new ClickEvent.RunCommand("/vcwaypoint add " + raw))
         .withHoverEvent(new HoverEvent.ShowText(Text.literal(have ? "You already have this waypoint" : "Add \"" + s.name() + "\" to your waypoints\n")
            .append(Text.literal(s.x() + ", " + s.y() + ", " + s.z() + "  " + WaypointManager.dimensionLabel(s.dimension())).formatted(Formatting.GRAY)))));
      return message.copy().append(Text.literal(" ")).append(add);
   }

   /** True when a waypoint at the same spot in the same dimension is already saved. */
   private static boolean has(Shared s) {
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (wp.x == s.x() && wp.y == s.y() && wp.z == s.z() && s.dimension().equals(wp.dimension)) return true;
      }

      return false;
   }

   /** Saves a shared waypoint (from the [+ Add] click) and says what happened. */
   public static Text add(String raw) {
      Shared s = find(raw);
      if (s == null) return Text.literal("That isn't a waypoint").formatted(Formatting.RED);
      if (has(s)) return Text.literal("You already have \"" + s.name() + "\"").formatted(Formatting.GRAY);
      String name = s.name();
      // Keep names unique: "Base", "Base (2)", ...
      for (int n = 2; nameTaken(name); n++) name = s.name() + " (" + n + ")";
      WaypointManager.addWaypoint(name, s.x(), s.y(), s.z(), s.dimension(), s.color());
      return Text.literal("Added waypoint ").formatted(Formatting.GREEN)
         .append(Text.literal(name).withColor(s.color()))
         .append(Text.literal(" (" + s.x() + ", " + s.y() + ", " + s.z() + ", " + WaypointManager.dimensionLabel(s.dimension()) + ")").formatted(Formatting.GRAY));
   }

   private static boolean nameTaken(String name) {
      for (WaypointManager.Waypoint wp : WaypointManager.waypoints) {
         if (name.equalsIgnoreCase(wp.name)) return true;
      }

      return false;
   }
}
