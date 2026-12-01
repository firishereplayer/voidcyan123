package com.voidcyan.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Single source of truth for module descriptions, shared by the Click GUI and
 * the dropdown GUI so search matches on what a module does, not just its name.
 */
public final class ModuleDescriptions {
   private static final Map<String, String> MAP = new HashMap<>();

   static {
         MAP.put("Inventory", "Shows your inventory on the HUD");
         MAP.put("FPS Counter", "Displays current frames per second");
         MAP.put("Coordinates", "Shows your XYZ position and facing");
         MAP.put("CPS Counter", "Tracks left and right clicks per second");
         MAP.put("Keystrokes", "Displays WASD and click key inputs");
         MAP.put("Compass", "Shows a directional compass on the HUD");
         MAP.put("Target HUD", "Displays targeted player info and health");
         MAP.put("Effects", "Crit/fight hit effects — previews in settings");
         MAP.put("Stats HUD", "Tracks kills, deaths, pops and more");
         MAP.put("Armor Status", "Shows armor durability and icons");
         MAP.put("Potion Status", "Displays active potion effects and timers");
         MAP.put("Combo Counter", "Counts consecutive hits on a target");
         MAP.put("Ping Display", "Shows your current server ping");
         MAP.put("Server Info", "Displays server address and version");
         MAP.put("Keybinds Display", "Lists your active module keybinds");
         MAP.put("FreeLook", "Rotate the camera without moving");
         MAP.put("Zoom", "Hold a key to zoom the view in");
         MAP.put("Fullbright", "Removes all darkness from the world");
         MAP.put("Big Items", "Makes selected items on the ground bigger");
         MAP.put("Item Physics", "Dropped items tumble and rotate");
         MAP.put("Low Health Alarm", "Plays a sound when health is critical");
         MAP.put("Pot Warning", "Warns when pots or effects are low");
         MAP.put("Drop Prevention", "Blocks accidental item drops");
         MAP.put("Hit Color", "Flashes a color on hit entities");
         MAP.put("Hurt Time", "Tints entities a color during their hurt time");
         MAP.put("Hotbar Keys", "Shows the key for each hotbar slot");
         MAP.put("Did I Get Robbed", "Shows what went missing from a chest since you last closed it");
         MAP.put("Custom Hotbar", "Stats panel for health, food, armor and XP above a restyled hotbar");
         MAP.put("Heal Counter", "Shows how many healing potions and soups you have left");
         MAP.put("Supplies HUD", "Pearls, golden apples, XP bottles, crystals and totems left, in one row");
         MAP.put("Elytra HUD", "Speed, height, elytra durability and rockets left while you fly");
         MAP.put("Shield Timer", "After you axe someone's shield, shows how long it stays disabled");
         MAP.put("Kill Feed", "A corner list of who killed whom and with what, from the death messages");
         MAP.put("Kill Streak", "Kills since your last death, with a pop on each new kill");
         MAP.put("Light Level Overlay", "Marks the blocks around you where mobs can spawn");
         MAP.put("Session Recap", "A summary card of your session when you leave a server");
         MAP.put("Item Notifications", "Shows a card for items you pick up");
         MAP.put("Action Delay", "Shows your item switch delay and ping per action");
         MAP.put("Ground Distance", "Shows how many blocks you are above the ground");
         MAP.put("World Environment", "Weather around you: money, sakura, rain, leaves, snow, storms, blizzards, fireflies or embers, with wind, fog and rain puddles");
         MAP.put("Hand Shader", "Tinted, see-through first-person hand and items");
         MAP.put("Player Shader", "Colored glow outline around players");
         MAP.put("Totem Pop Color", "Highlights players who pop a totem");
         MAP.put("Damage Color", "Tints entities when they take damage");
         MAP.put("Custom Hitbox", "Draws colored outlines around players");
         MAP.put("Hit Marker", "Floating hearts and damage numbers when you hit something");
         MAP.put("Health Indicators", "Renders health bars above entities");
         MAP.put("Custom Crosshair", "Replaces the default crosshair style");
         MAP.put("Waypoints", "Place and display world waypoints");
         MAP.put("Attack Aura", "Glowing effect around your attack target");
         MAP.put("Custom F3", "Customises which F3 lines are shown");
         MAP.put("Totem Trace", "Draws a line to nearby totems");
         MAP.put("Name Tag Items", "Shows held items, offhand, armor, and totem pops above player nametags");
         MAP.put("Nick Hider", "Hides your username from the tab list");
         MAP.put("Peer Nick", "Assigns nicknames to other players");
         MAP.put("Notifications", "Toast pop-ups for module events");
         MAP.put("Saturation", "Shows food saturation on the HUD");
         MAP.put("Player Trail", "Leaves a fading trail behind you");
         MAP.put("Stopwatch", "In-game stopwatch with HUD display");
         MAP.put("TPS Display", "Shows server ticks per second");
         MAP.put("Watermark", "Displays the VoidCyan logo on screen");
         MAP.put("Main Menu", "Your own title screen: 8 layouts, animated scenes, your own pictures and a live preview");
         MAP.put("Kill Effects", "Portal, disintegrate, swords, ice shatter or black hole on players you kill");
         MAP.put("Drugs", "Sunflower fields, a wobbling screen and rainbow colors everywhere");
         MAP.put("Custom Sky", "Replaces the sky: sunset, galaxy, aurora, cotton candy, deep space and more");
         MAP.put("Meteor Shower", "Shooting stars streak across any sky, custom or not");
         MAP.put("Flower Field", "Covers the ground in a meadow of grass and flowers that pops up around you");
         MAP.put("Dynamic Island", "Pill at the top: time, ping, FPS, modules, CPS, RAM, server; pops up on toggles");
         MAP.put("ArrayList", "Lists all currently enabled modules");
         MAP.put("FPS Graph", "Real-time graph of frame rate history");
         MAP.put("Speed Display", "Shows your current movement speed");
         MAP.put("Biome Display", "Shows the biome you are standing in");
         MAP.put("Minimap", "Live map of the land around you with players, mobs, waypoints and a cave view");
         MAP.put("Now Playing", "Spotify or any music: song, cover and progress on your HUD, synced lyrics in the sky");
         MAP.put("Donut Regions", "Shows which DonutSMP region you are in on a 9x9 map");
         MAP.put("Entity Counter", "Counts loaded entities around you");
         MAP.put("IRL Clock", "Shows your real-world time in-game");
         MAP.put("Bossbar", "Hide, scale and move the boss bars");
         MAP.put("Day Counter", "Shows the world day and time of day");
         MAP.put("Direction HUD", "Shows facing direction, yaw and pitch");
         MAP.put("Height Limit", "Blocks left to the build limit and bedrock");
         MAP.put("Chunk Borders", "Draws chunk and sub-chunk borders");
         MAP.put("Block Overlay", "Custom outline and fill for the targeted block");
         MAP.put("Block Hit", "Sword blocking pose while you swing (1.7 style)");
         MAP.put("Crit Multiplier", "Multiplies crit particles on critical hits");
         MAP.put("Hit Sounds", "Plays a custom sound when you hit something");
         MAP.put("Trajectories", "Preview the path of bows, pearls and tridents");
         MAP.put("Fog Changer", "Remove fog or set a custom fog distance");
         MAP.put("Motion Blur", "Frame-blending motion blur (trails on movement)");
         MAP.put("Menu Blur", "Turn off to remove the blur behind menus");
         MAP.put("Tooltip+", "Durability %, components and scrollable tooltips");
         MAP.put("Pixel Look", "Shows which texture pixel of a block you are looking at");
         MAP.put("Auto Sprint", "Sprints automatically while moving forward");
         MAP.put("Auto Reconnect", "Reconnect button (or auto) after being kicked");
         MAP.put("Totem Counter", "Totems left in your inventory, plus Pop Tags: each player's pop count over their head");
         MAP.put("Arrow Counter", "Counts arrows in your inventory");
         MAP.put("Reach Display", "Shows the distance of your last hit");
         MAP.put("Pack Display", "Shows active resource pack names");
         MAP.put("Block Info HUD", "Info about the block you are looking at");
         MAP.put("Death Info", "Records cause and location of death");
         MAP.put("Toggle Sprint", "Hold sprint key to sprint indefinitely");
         MAP.put("Toggle Sneak", "Press sneak once to stay crouched");
         MAP.put("Time Changer", "Changes the visual sky time client-side");
         MAP.put("TNT Timer", "Counts down time until TNT explodes");
         MAP.put("Custom Text", "Displays a custom text string on the HUD");
         MAP.put("Big Head", "Enlarges player head models");
         MAP.put("Item Animations", "Old-style item swing animations");
         MAP.put("View Model", "Adjusts hand and item view model");
         MAP.put("China Hat", "Renders a conical hat on players");
         MAP.put("3D UI", "Chests, your inventory and every container open as a panel turned in 3D");
         MAP.put("Player Effect", "Ground circle, jump rings, hit particles and hit effects");
         MAP.put("HUD Animations", "Animates scoreboard numbers, chat, tab list, titles, action bar, boss bars and item names");
         MAP.put("Emotes", "An emote wheel on a key; pick its emotes in the wardrobe");
         MAP.put("Force Aura", "A 3D aura around you: bubble, shields, flames, galaxy, spirit orbs, elements");
         MAP.put("Inv Highlight", "Highlights important items in inventory");
         MAP.put("Mouse Strokes", "Visualises left and right mouse clicks");
         MAP.put("Totem Pop Notifier", "Plays a sound when a totem is used");
         MAP.put("Logout Spots", "Marks where players disconnected");
         MAP.put("Transparent Shield", "Makes the held shield transparent");
   }

   private ModuleDescriptions() {
   }

   /** Description for a module name, or "" when unknown. */
   public static String of(String moduleName) {
      if (moduleName == null) return "";
      String d = MAP.get(moduleName);
      if (d == null) {
         int more = com.voidcyan.client.more.MoreModules.indexOf(moduleName);
         return more < 0 ? "" : com.voidcyan.client.more.MoreModules.DESC[more];
      }
      return d;
   }

   /** Case-insensitive match of name or description against the query. */
   public static boolean matches(String moduleName, String query) {
      String q = query == null ? "" : query.trim().toLowerCase();
      if (q.isEmpty()) return true;
      if (moduleName != null && moduleName.toLowerCase().contains(q)) return true;
      return of(moduleName).toLowerCase().contains(q);
   }
}
