package com.voidcyan.client.module;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Supplier;

/**
 * HUD alignment: which side of a HUD element stays in place when its content gets wider or narrower (longer text,
 * more effects...). Left = grows to the right (the old behavior), Right = grows to the left, Center = both ways.
 * The element's width when it was last moved is the reference; the drawn x shifts by the difference.
 */
public final class HudAlign {
   /** Auto (3): Left, Center or Right, whichever part of the screen the element sits in. */
   public static final String[] NAMES = {"Left", "Center", "Right", "Auto"};
   public static final int AUTO = 3;
   /** Edit HUD elements whose render goes through VoidCyanClient.applyScale(context, name, ...). */
   private static final Set<String> SUPPORTED = Set.of(
      "inventory", "fpscounter", "fpsgraph", "coordinates", "customtext", "cps", "keystrokes", "compass", "armorstatus",
      "potionstatus", "targethud", "enemyinfo", "mmoarmordisplay", "statshud", "combocounter", "pingdisplay", "serverinfo",
      "arraylist", "lowhealth", "deathinfo", "potwarning", "tpsdisplay", "irlclock", "notifications", "itemnotifications",
      "actiondelay", "grounddistance", "healcounter", "biomedisplay", "donutregions", "nowplaying", "entitycounter",
      "arrowcounter", "speeddisplay", "reachdisplay", "totemcounter", "mousestrokes", "watermark",
      "killfeed", "killstreak", "shieldtimer"
   );
   /** Elements left out are Auto (the default). */
   private static final Map<String, Integer> ALIGN = new HashMap<>();
   private static final Map<String, Integer> REF_W = new HashMap<>();
   /** What Auto picked last for each element. */
   private static final Map<String, Integer> RESOLVED = new HashMap<>();
   private static final Map<String, Supplier<Integer>> WIDTH = new HashMap<>();
   private static boolean registered;

   private HudAlign() {
   }

   public static String key(String name) {
      return name == null ? "" : name.replace(" ", "").toLowerCase(Locale.ROOT);
   }

   public static boolean supported(String name) {
      return SUPPORTED.contains(key(name));
   }

   public static int get(String name) {
      return ALIGN.getOrDefault(key(name), AUTO);
   }

   /** Changing the alignment keeps the element where it is now. */
   public static void set(String name, int align) {
      ALIGN.put(key(name), Math.max(0, Math.min(AUTO, align)));
      mark(name);
   }

   /** Edit HUD elements hand in how wide they are (in their own units). */
   public static void register(String name, Supplier<Integer> width) {
      WIDTH.putIfAbsent(key(name), width);
   }

   private static int width(String k) {
      if (!registered) {
         registered = true;
         try {
            // Builds the element list once, which registers every element's width
            new com.voidcyan.client.screen.EditHudScreen(null);
         } catch (Throwable ignored) {
         }
      }
      Supplier<Integer> w = WIDTH.get(k);
      if (w == null) return -1;
      try {
         Integer v = w.get();
         return v == null ? -1 : v;
      } catch (Throwable t) {
         return -1;
      }
   }

   /** The element was moved or resized: its current width is the new reference. */
   public static void mark(String name) {
      String k = key(name);
      if (ALIGN.getOrDefault(k, AUTO) == 0) return;
      int w = width(k);
      if (w > 0) REF_W.put(k, w);
   }

   /** The alignment in use: Auto turned into Left, Center or Right. */
   public static int resolved(String name) {
      String k = key(name);
      int a = ALIGN.getOrDefault(k, AUTO);
      return a == AUTO ? RESOLVED.getOrDefault(k, 0) : a;
   }

   /** How far to shift the element's x (HUD units, its scale applied) so the chosen side stays put. */
   private static int dx(String name, int x, float scale) {
      String k = key(name);
      int a = ALIGN.getOrDefault(k, AUTO);
      if (a == 0) return 0;
      int w = width(k);
      if (w <= 0) return 0;
      Integer ref = REF_W.get(k);
      if (ref == null) {
         REF_W.put(k, w);
         ref = w;
      }
      if (a == AUTO) {
         // The side of the screen the element's box (as placed) is closest to: left third, middle, right third
         float center = x + ref * scale / 2.0F;
         int lw = com.voidcyan.client.util.HudScale.logicalWidth();
         a = center < lw / 3.0F ? 0 : center > lw * 2.0F / 3.0F ? 2 : 1;
         RESOLVED.put(k, a);
         if (a == 0) return 0;
      }
      float d = ref - w;
      return Math.round((a == 1 ? d / 2.0F : d) * scale);
   }

   /** Where to draw the element: x shifted by its alignment, and kept from running off the right edge. */
   public static int x(String name, int x, float scale) {
      // Elements drawn some other way (chat, minimap...) keep their plain x so Edit HUD matches them
      if (!supported(name)) return x;
      x += dx(name, x, scale);
      int w = width(key(name));
      if (w > 0) x = Math.min(x, com.voidcyan.client.util.HudScale.logicalWidth() - Math.round(w * scale));
      return Math.max(0, x);
   }

   // ---- config ----

   public static void load(Properties p) {
      ALIGN.clear();
      REF_W.clear();
      for (String name : p.stringPropertyNames()) {
         try {
            if (name.startsWith("hudAlign.")) ALIGN.put(name.substring(9), Math.max(0, Math.min(AUTO, Integer.parseInt(p.getProperty(name).trim()))));
            else if (name.startsWith("hudAlignW.")) REF_W.put(name.substring(10), Integer.parseInt(p.getProperty(name).trim()));
         } catch (NumberFormatException ignored) {
         }
      }
   }

   public static void save(Properties p) {
      for (Map.Entry<String, Integer> e : ALIGN.entrySet()) {
         if (e.getValue() != AUTO) p.setProperty("hudAlign." + e.getKey(), String.valueOf(e.getValue()));
      }
      // Reference widths for everything not on Left (Auto, the default, included)
      for (Map.Entry<String, Integer> e : REF_W.entrySet()) {
         if (ALIGN.getOrDefault(e.getKey(), AUTO) != 0) p.setProperty("hudAlignW." + e.getKey(), String.valueOf(e.getValue()));
      }
   }
}
