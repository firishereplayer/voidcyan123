package com.voidcyan.client.util;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Seals saved stats (all-time stats in the config, streaks in their own file) with an HMAC, so numbers edited by hand
 * in a text editor are noticed on load. It can't stop someone who digs the key out of the mod; it stops quick edits.
 */
public final class StatsSeal {
   // Assembled at runtime rather than one plain string, so it isn't sitting in the jar for a text search
   private static final byte[] KEY = mix(new byte[]{0x56, 0x43, 0x2d, 0x73, 0x74, 0x61, 0x74, 0x73}, "q7#Lw2!vT9@pZ4&xR1");

   private StatsSeal() {
   }

   private static byte[] mix(byte[] a, String b) {
      byte[] s = b.getBytes(StandardCharsets.UTF_8);
      byte[] out = new byte[a.length + s.length];
      for (int i = 0; i < out.length; i++) out[i] = (byte)((i < a.length ? a[i] : s[i - a.length]) ^ (0x5A + i * 7));
      return out;
   }

   /** The seal of a piece of text (hex), or "" if Java has no HMAC (then nothing is checked). */
   public static String of(String text) {
      try {
         Mac mac = Mac.getInstance("HmacSHA256");
         mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
         return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
      } catch (Exception e) {
         return "";
      }
   }

   /** True when there's no seal yet (stats saved by an older version) or it matches. */
   public static boolean ok(String text, String seal) {
      if (seal == null || seal.isEmpty()) return true;
      String expect = of(text);
      return expect.isEmpty() || java.security.MessageDigest.isEqual(expect.getBytes(StandardCharsets.UTF_8), seal.getBytes(StandardCharsets.UTF_8));
   }
}
