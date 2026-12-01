package com.voidcyan.client.menu;

/**
 * Where the layout editor moved each part of each main menu layout and how big it made it. Kept in
 * MainMenuConfig.layoutEdits as "layout:part,dx,dy,scale,hidden/part,...;layout:..." so it saves with the other options.
 * dx and dy are on the 1280x720 design grid, scale is in percent.
 */
public final class MenuEdits {
   public static final int TITLE = 0, SPLASH = 1, VERSION = 2, BUTTONS = 3, NEWS = 4, PROFILE = 5, CLOCK = 6, ICONS_L = 7, ICONS_R = 8,
      COPYRIGHT = 9, PARTS = 10;
   public static final String[] NAMES = {"Title", "Splash", "Version Line", "Buttons", "News", "Profile", "Clock", "Left Icons", "Right Icons",
      "Copyright"};
   public static final int MIN_SCALE = 30, MAX_SCALE = 300, MAX_OFFSET = 2000;

   private static final int[][][] E = new int[MainMenuConfig.LAYOUTS.length][PARTS][4];
   private static String parsed;
   private static int lastSplash = 0, lastClock = 1;

   static {
      clearAll();
   }

   private MenuEdits() {
   }

   private static void clearAll() {
      for (int[][] l : E) {
         for (int[] p : l) clear(p);
      }
   }

   private static void clear(int[] p) {
      p[0] = 0;
      p[1] = 0;
      p[2] = 100;
      p[3] = 0;
   }

   private static int lay(int l) {
      return Math.floorMod(l, E.length);
   }

   /** Reads layoutEdits again when it changed (a reset, a loaded config, an undo). */
   static void sync() {
      String s = MainMenuConfig.layoutEdits == null ? "" : MainMenuConfig.layoutEdits;
      if (s.equals(parsed)) return;
      parsed = s;
      clearAll();
      for (String block : s.split(";")) {
         int c = block.indexOf(':');
         if (c <= 0) continue;
         int l;
         try {
            l = Integer.parseInt(block.substring(0, c).trim());
         } catch (NumberFormatException e) {
            continue;
         }
         if (l < 0 || l >= E.length) continue;
         for (String part : block.substring(c + 1).split("/")) {
            String[] f = part.split(",");
            if (f.length < 5) continue;
            try {
               int p = Integer.parseInt(f[0].trim());
               if (p < 0 || p >= PARTS) continue;
               int[] e = E[l][p];
               e[0] = clampOffset(Integer.parseInt(f[1].trim()));
               e[1] = clampOffset(Integer.parseInt(f[2].trim()));
               e[2] = clampScale(Integer.parseInt(f[3].trim()));
               e[3] = Integer.parseInt(f[4].trim()) != 0 ? 1 : 0;
            } catch (NumberFormatException ignored) {
            }
         }
      }
   }

   /** Puts the edits back into the config string (saving is the caller's job). */
   private static void write() {
      StringBuilder sb = new StringBuilder();
      for (int l = 0; l < E.length; l++) {
         StringBuilder parts = new StringBuilder();
         for (int p = 0; p < PARTS; p++) {
            int[] e = E[l][p];
            if (isDefault(e)) continue;
            if (parts.length() > 0) parts.append('/');
            parts.append(p).append(',').append(e[0]).append(',').append(e[1]).append(',').append(e[2]).append(',').append(e[3]);
         }
         if (parts.length() == 0) continue;
         if (sb.length() > 0) sb.append(';');
         sb.append(l).append(':').append(parts);
      }
      MainMenuConfig.layoutEdits = sb.toString();
      parsed = MainMenuConfig.layoutEdits;
   }

   private static boolean isDefault(int[] e) {
      return e[0] == 0 && e[1] == 0 && e[2] == 100 && e[3] == 0;
   }

   static int clampOffset(int v) {
      return Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, v));
   }

   static int clampScale(int v) {
      return Math.max(MIN_SCALE, Math.min(MAX_SCALE, v));
   }

   /** {dx, dy, scale %, hidden} of a part in a layout. Don't change the array. */
   static int[] get(int l, int p) {
      sync();
      return E[lay(l)][p];
   }

   /** Hidden in this layout only (the corner icon groups). */
   static boolean hidden(int l, int p) {
      return get(l, p)[3] != 0;
   }

   public static void set(int l, int p, int dx, int dy, int scale) {
      sync();
      int[] e = E[lay(l)][p];
      e[0] = clampOffset(dx);
      e[1] = clampOffset(dy);
      e[2] = clampScale(scale);
      write();
   }

   /** Back to its own place and size; whether it shows stays as it is. */
   public static void resetPart(int l, int p) {
      sync();
      int[] e = E[lay(l)][p];
      int h = e[3];
      clear(e);
      e[3] = h;
      write();
   }

   /** Every part of the layout back where it started. */
   public static void resetLayout(int l) {
      sync();
      for (int[] e : E[lay(l)]) clear(e);
      write();
   }

   /** Whether anything in this layout was moved, resized or hidden here. */
   public static boolean edited(int l) {
      sync();
      for (int[] e : E[lay(l)]) if (!isDefault(e)) return true;
      return false;
   }

   /** Whether the layout has this part at all (only some layouts have news). */
   public static boolean has(int l, int p) {
      if (p != NEWS) return true;
      int k = lay(l);
      return k == 0 || k == 2 || k == 4 || k == 6 || k == 7;
   }

   /** The buttons always stay, so the menu can never lose them. */
   public static boolean canHide(int p) {
      return p != BUTTONS;
   }

   /** Whether the part is hidden, by its own option in the settings or (corner icons) in this layout only. */
   public static boolean isHidden(int l, int p) {
      return switch (p) {
         case TITLE -> !MainMenuConfig.showTitle;
         case SPLASH -> MainMenuConfig.splashMode == 2;
         case VERSION -> !MainMenuConfig.showVersion;
         case NEWS -> !MainMenuConfig.showNews;
         case PROFILE -> !MainMenuConfig.showProfile;
         case CLOCK -> MainMenuConfig.clock == 0;
         case COPYRIGHT -> !MainMenuConfig.showCopyright;
         case ICONS_L, ICONS_R -> !MainMenuConfig.showCorner || hidden(l, p);
         default -> false;
      };
   }

   /** Hides or shows a part; the toggles are the same ones the settings list has. */
   public static void toggleHidden(int l, int p) {
      if (!canHide(p)) return;
      boolean hide = !isHidden(l, p);
      switch (p) {
         case TITLE -> MainMenuConfig.showTitle = !hide;
         case SPLASH -> {
            if (hide) {
               lastSplash = MainMenuConfig.splashMode;
               MainMenuConfig.splashMode = 2;
            } else {
               MainMenuConfig.splashMode = lastSplash == 2 ? 0 : lastSplash;
            }
         }
         case VERSION -> MainMenuConfig.showVersion = !hide;
         case NEWS -> MainMenuConfig.showNews = !hide;
         case PROFILE -> MainMenuConfig.showProfile = !hide;
         case CLOCK -> {
            if (hide) {
               lastClock = MainMenuConfig.clock;
               MainMenuConfig.clock = 0;
            } else {
               MainMenuConfig.clock = lastClock == 0 ? 1 : lastClock;
            }
         }
         case COPYRIGHT -> MainMenuConfig.showCopyright = !hide;
         case ICONS_L, ICONS_R -> {
            sync();
            int[][] l2 = E[lay(l)];
            if (hide) {
               l2[p][3] = 1;
            } else {
               if (!MainMenuConfig.showCorner) {
                  // Turning the corner icons back on for one group: the other group stays hidden here
                  MainMenuConfig.showCorner = true;
                  l2[p == ICONS_L ? ICONS_R : ICONS_L][3] = 1;
               }
               l2[p][3] = 0;
            }
            write();
         }
         default -> {
         }
      }
   }
}
