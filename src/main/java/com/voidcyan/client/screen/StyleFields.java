package com.voidcyan.client.screen;

import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Properties;
import java.util.function.IntConsumer;

/**
 * Saves, loads and shares every public static non-final int/boolean/String field of a style class (SettingsStyle, GuiLook)
 * under a key prefix, so adding an option is just adding a field.
 */
public final class StyleFields {
   private StyleFields() {
   }

   private static boolean saved(Field f) {
      int m = f.getModifiers();
      return Modifier.isStatic(m) && Modifier.isPublic(m) && !Modifier.isFinal(m) && (f.getType() == int.class || f.getType() == boolean.class || f.getType() == String.class);
   }

   public static void save(Class<?> c, String prefix, Properties props) {
      for (Field f : c.getDeclaredFields()) {
         if (!saved(f)) continue;
         try {
            props.setProperty(prefix + f.getName(), String.valueOf(f.get(null)));
         } catch (IllegalAccessException ignored) {
         }
      }
   }

   public static void load(Class<?> c, String prefix, Properties props) {
      for (Field f : c.getDeclaredFields()) {
         if (!saved(f)) continue;
         String v = props.getProperty(prefix + f.getName());
         if (v == null) continue;
         try {
            if (f.getType() == int.class) f.setInt(null, Integer.parseInt(v.trim()));
            else if (f.getType() == String.class) f.set(null, v);
            else f.setBoolean(null, Boolean.parseBoolean(v.trim()));
         } catch (Exception ignored) {
         }
      }
   }

   /**
    * A saved look made with older defaults: every option still at its old default (pairs of option name, old value)
    * takes the current default; anything that was changed stays as it is.
    */
   static void upgrade(Class<?> c, Properties defaults, Object... old) {
      Properties now = new Properties();
      save(c, "", now);
      Properties put = new Properties();
      for (int i = 0; i + 1 < old.length; i += 2) {
         String k = (String)old[i], d = defaults.getProperty(k);
         if (d != null && String.valueOf(old[i + 1]).equals(now.getProperty(k))) put.setProperty(k, d);
      }
      load(c, "", put);
   }

   // ---- Short codes: the closest built-in theme plus only what differs from it, packed as bytes ----

   /**
    * Short share code. Byte 0 is the built-in theme it starts from (the one needing the fewest changes); then for each
    * option that differs: how many places further down `order` it is, then its value (ints as zigzag varints,
    * strings as length + UTF-8, booleans just flip). Base64url without padding after `tag`.
    */
   static String shortCode(Class<?> c, String tag, String[] order, int presets, IntConsumer applyPreset) {
      Properties now = new Properties();
      save(c, "", now);
      int bestP = 0;
      byte[] best = null;
      for (int p = 0; p < presets; p++) {
         applyPreset.accept(p);
         byte[] d = diff(c, order, now);
         if (best == null || d.length < best.length) {
            best = d;
            bestP = p;
         }
      }

      load(c, "", now);
      byte[] out = new byte[best.length + 1];
      out[0] = (byte)bestP;
      System.arraycopy(best, 0, out, 1, best.length);
      return tag + Base64.getUrlEncoder().withoutPadding().encodeToString(out);
   }

   private static byte[] diff(Class<?> c, String[] order, Properties now) {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      int prev = -1;
      for (int i = 0; i < order.length; i++) {
         try {
            Field f = c.getField(order[i]);
            String want = now.getProperty(order[i]);
            if (want == null || want.equals(String.valueOf(f.get(null)))) continue;
            varint(o, i - prev - 1);
            prev = i;
            if (f.getType() == int.class) {
               int v = Integer.parseInt(want);
               varint(o, v << 1 ^ v >> 31);
            } else if (f.getType() == String.class) {
               byte[] b = want.getBytes(StandardCharsets.UTF_8);
               varint(o, b.length);
               o.write(b, 0, b.length);
            }
         } catch (Exception ignored) {
         }
      }

      return o.toByteArray();
   }

   /** Applies a short code; returns -2 when it isn't one, the theme index when it is exactly that theme, else -1. */
   static int applyShortCode(Class<?> c, String tag, String[] order, int presets, IntConsumer applyPreset, String code) {
      if (code == null || !code.trim().startsWith(tag)) return -2;
      Properties keep = new Properties();
      save(c, "", keep);
      try {
         byte[] b = Base64.getUrlDecoder().decode(code.trim().substring(tag.length()));
         int p = b[0] & 0xFF;
         if (p >= presets) return -2;
         applyPreset.accept(p);
         int[] pos = {1};
         int idx = -1;
         boolean changed = false;
         while (pos[0] < b.length) {
            idx += readVarint(b, pos) + 1;
            Field f = c.getField(order[idx]);
            if (f.getType() == int.class) {
               int z = readVarint(b, pos);
               f.setInt(null, z >>> 1 ^ -(z & 1));
            } else if (f.getType() == String.class) {
               int len = readVarint(b, pos);
               f.set(null, new String(b, pos[0], len, StandardCharsets.UTF_8));
               pos[0] += len;
            } else {
               f.setBoolean(null, !f.getBoolean(null));
            }

            changed = true;
         }

         return changed ? -1 : p;
      } catch (Exception e) {
         load(c, "", keep);
         return -2;
      }
   }

   private static void varint(ByteArrayOutputStream o, int v) {
      while ((v & ~0x7F) != 0) {
         o.write(v & 0x7F | 0x80);
         v >>>= 7;
      }

      o.write(v);
   }

   private static int readVarint(byte[] b, int[] pos) {
      int v = 0;
      for (int shift = 0; shift < 35; shift += 7) {
         int x = b[pos[0]++] & 0xFF;
         v |= (x & 0x7F) << shift;
         if ((x & 0x80) == 0) return v;
      }

      throw new IllegalArgumentException("bad varint");
   }

   /** Long code from earlier versions: tag + Base64 of the saved fields. */
   static String export(Class<?> c, String prefix, String tag) {
      Properties p = new Properties();
      save(c, prefix, p);
      StringWriter w = new StringWriter();
      try {
         p.store(w, null);
      } catch (Exception ignored) {
      }
      return tag + Base64.getEncoder().encodeToString(w.toString().getBytes(StandardCharsets.UTF_8));
   }

   /** Applies a code from export(); false when the text is not one with this tag. */
   static boolean importCode(Class<?> c, String prefix, String tag, String code) {
      if (code == null) return false;
      code = code.trim();
      if (!code.startsWith(tag)) return false;
      try {
         Properties p = new Properties();
         p.load(new StringReader(new String(Base64.getDecoder().decode(code.substring(tag.length())), StandardCharsets.UTF_8)));
         load(c, prefix, p);
         return true;
      } catch (Exception e) {
         return false;
      }
   }
}
