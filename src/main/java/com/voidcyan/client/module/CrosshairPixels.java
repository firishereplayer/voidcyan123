package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;

/** The hand-drawn crosshair: a 15x15 grid (same size as the vanilla crosshair) stored as a string of 0/1. */
public final class CrosshairPixels {
   public static final int SIZE = 15;
   private static String parsedFrom = null;
   private static boolean[] parsed = new boolean[SIZE * SIZE];

   private CrosshairPixels() {
   }

   /** Default drawing: a small plus with a gap in the middle. */
   public static String defaultPattern() {
      char[] c = new char[SIZE * SIZE];
      java.util.Arrays.fill(c, '0');
      int mid = SIZE / 2;
      for (int i = 2; i < SIZE - 2; i++) {
         if (Math.abs(i - mid) < 2) continue;
         c[mid * SIZE + i] = '1';
         c[i * SIZE + mid] = '1';
      }
      c[mid * SIZE + mid] = '1';
      return new String(c);
   }

   /** Current pixels (parsed once per config change). */
   public static boolean[] pixels() {
      String s = VoidCyanClient.crosshairPixels;
      if (s == null || s.length() != SIZE * SIZE) {
         s = defaultPattern();
         VoidCyanClient.crosshairPixels = s;
      }
      if (!s.equals(parsedFrom)) {
         boolean[] p = new boolean[SIZE * SIZE];
         for (int i = 0; i < p.length; i++) p[i] = s.charAt(i) == '1';
         parsed = p;
         parsedFrom = s;
      }
      return parsed;
   }

   public static void set(int col, int row, boolean on) {
      if (col < 0 || row < 0 || col >= SIZE || row >= SIZE) return;
      char[] c = (VoidCyanClient.crosshairPixels == null || VoidCyanClient.crosshairPixels.length() != SIZE * SIZE
         ? defaultPattern() : VoidCyanClient.crosshairPixels).toCharArray();
      c[row * SIZE + col] = on ? '1' : '0';
      VoidCyanClient.crosshairPixels = new String(c);
   }

   public static void clear() {
      VoidCyanClient.crosshairPixels = "0".repeat(SIZE * SIZE);
   }

   private static final java.util.Map<String, boolean[]> PARSED = new java.util.HashMap<>();

   /** Pixels of any drawing string (the target crosshairs keep their own); cached. */
   public static boolean[] parse(String s) {
      if (s == null || s.length() != SIZE * SIZE) s = defaultPattern();
      return PARSED.computeIfAbsent(s, k -> {
         if (PARSED.size() > 32) PARSED.clear();
         boolean[] p = new boolean[SIZE * SIZE];
         for (int i = 0; i < p.length; i++) p[i] = k.charAt(i) == '1';
         return p;
      });
   }

   /** A drawing string with one pixel changed. */
   public static String with(String s, int col, int row, boolean on) {
      if (s == null || s.length() != SIZE * SIZE) s = defaultPattern();
      if (col < 0 || row < 0 || col >= SIZE || row >= SIZE) return s;
      char[] c = s.toCharArray();
      c[row * SIZE + col] = on ? '1' : '0';
      return new String(c);
   }
}
