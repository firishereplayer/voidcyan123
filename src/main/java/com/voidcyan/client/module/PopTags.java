package com.voidcyan.client.module;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.world.World;

/**
 * Pop Tags (Totem Counter settings): each player's totem pop count after their name tag. A player's count clears
 * when they die, when you switch worlds or servers, and (if set) after a while with no pops.
 */
public final class PopTags {
   public static final String[] STYLES = {"-2", "[2]", "2 Pops", "Totem x2"};
   public static final String[] COLORS = {"By Count", "Custom"};
   public static boolean enabled = true;
   public static int style = 0;
   public static int colorMode = 0;
   public static int color = 0xFFFFAA00;
   public static boolean showSelf = true;
   /** Seconds with no pops before a count clears; 0 = only on death. */
   public static int resetAfter = 0;

   private record Count(int pops, long last) {
   }

   private static final Map<UUID, Count> COUNTS = new HashMap<>();
   private static World world;

   private PopTags() {
   }

   private static void checkWorld() {
      World w = MinecraftClient.getInstance().world;
      if (w != world) {
         world = w;
         COUNTS.clear();
      }
   }

   public static void onPop(PlayerEntity p) {
      checkWorld();
      long now = System.currentTimeMillis();
      Count c = current(p.getUuid(), now);
      COUNTS.put(p.getUuid(), new Count((c == null ? 0 : c.pops) + 1, now));
   }

   public static void onDeath(PlayerEntity p) {
      COUNTS.remove(p.getUuid());
   }

   private static Count current(UUID id, long now) {
      Count c = COUNTS.get(id);
      if (c != null && resetAfter > 0 && now - c.last > resetAfter * 1000L) {
         COUNTS.remove(id);
         return null;
      }
      return c;
   }

   public static int pops(UUID id) {
      checkWorld();
      Count c = current(id, System.currentTimeMillis());
      return c == null ? 0 : c.pops;
   }

   /** Yellow, orange, red, deep red as the count climbs. */
   public static int colorFor(int pops) {
      if (colorMode == 1) return color | 0xFF000000;
      return pops <= 1 ? 0xFFFFFF55 : pops == 2 ? 0xFFFFAA00 : pops <= 4 ? 0xFFFF5555 : 0xFFAA0000;
   }

   public static String label(int pops) {
      return switch (style) {
         case 1 -> "[" + pops + "]";
         case 2 -> pops + (pops == 1 ? " Pop" : " Pops");
         case 3 -> "Totem x" + pops;
         default -> "-" + pops;
      };
   }

   public static Text suffix(int pops) {
      return Text.literal(label(pops)).styled(s -> s.withColor(colorFor(pops) & 0xFFFFFF).withBold(style == 0));
   }

   /** The name tag with the pop count after it, or the tag as it was. */
   public static Text decorate(Text name, PlayerEntity p, boolean self) {
      if (!enabled || name == null || p == null) return name;
      if (self && !showSelf) return name;
      int n = pops(p.getUuid());
      if (n <= 0) return name;
      MutableText out = Text.empty().append(name).append(Text.literal(" ")).append(suffix(n));
      return out;
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "popTagsEnabled", true);
      style = Math.max(0, Math.min(STYLES.length - 1, SuppliesHud.i(p, "popTagsStyle", 0)));
      colorMode = Math.max(0, Math.min(COLORS.length - 1, SuppliesHud.i(p, "popTagsColorMode", 0)));
      color = SuppliesHud.i(p, "popTagsColor", 0xFFFFAA00);
      showSelf = SuppliesHud.b(p, "popTagsShowSelf", true);
      resetAfter = Math.max(0, Math.min(300, SuppliesHud.i(p, "popTagsResetAfter", 0)));
   }

   public static void save(Properties p) {
      p.setProperty("popTagsEnabled", String.valueOf(enabled));
      p.setProperty("popTagsStyle", String.valueOf(style));
      p.setProperty("popTagsColorMode", String.valueOf(colorMode));
      p.setProperty("popTagsColor", String.valueOf(color));
      p.setProperty("popTagsShowSelf", String.valueOf(showSelf));
      p.setProperty("popTagsResetAfter", String.valueOf(resetAfter));
   }
}
