package com.voidcyan.client.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;

/**
 * Client-side name replacement used by Nick Hider. Every occurrence of a configured name in rendered text is
 * swapped for its replacement; legacy section-sign colour codes inside a name are ignored when matching.
 */
public final class NameProtect {
   public static final NameProtect INSTANCE = new NameProtect();
   private static final int CACHE_SIZE = 512;

   private final Map<String, String> cache = new LinkedHashMap<>();
   /** Names to hide, longest first so "Steve_2" wins over "Steve". */
   private List<Map.Entry<String, String>> replacements = List.of();
   private boolean enabled;

   private NameProtect() {
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   /** Replaces names in {@code name -> replacement} form; {@code target} is always included. */
   public synchronized void updateMappings(String targetName, String replacementName, Map<String, String> extra) {
      Map<String, String> all = new LinkedHashMap<>();
      if (extra != null) {
         all.putAll(extra);
      }
      if (targetName != null && !targetName.isEmpty()) {
         all.put(targetName, replacementName);
      }
      all.keySet().removeIf(String::isEmpty);
      List<Map.Entry<String, String>> sorted = new ArrayList<>(all.entrySet());
      sorted.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
      this.replacements = List.copyOf(sorted.stream().map(e -> Map.entry(e.getKey(), e.getValue())).toList());
      this.cache.clear();
   }

   public synchronized String replace(String original) {
      if (!this.enabled || original == null || original.isEmpty()) {
         return original;
      }
      String cached = this.cache.get(original);
      if (cached == null) {
         cached = this.uncachedReplace(original);
         if (this.cache.size() >= CACHE_SIZE) {
            this.cache.clear();
         }
         this.cache.put(original, cached);
      }
      return cached;
   }

   private String uncachedReplace(String original) {
      return this.replaceCore(original, false);
   }

   /** Marks around a swapped-in name, so it can be colored (characters that never turn up in names). */
   private static final char MARK_START = '\uE000', MARK_END = '\uE001';

   /** mark: put MARK_START / MARK_END around each name that was swapped in. */
   private String replaceCore(String original, boolean mark) {
      List<Map.Entry<String, String>> names = this.replacements;
      if (names.isEmpty()) {
         return original;
      }

      // Strip formatting codes, remembering where each remaining char came from.
      StringBuilder plain = new StringBuilder(original.length());
      int[] origIndex = new int[original.length() + 1];
      int o = 0;
      while (o < original.length()) {
         if (original.charAt(o) == '§' && o + 1 < original.length()) {
            o += 2;
         } else {
            origIndex[plain.length()] = o;
            plain.append(original.charAt(o));
            o++;
         }
      }
      origIndex[plain.length()] = o;

      String flat = plain.toString();
      StringBuilder out = null;
      int copiedUpTo = 0;
      int p = 0;
      while (p < flat.length()) {
         Map.Entry<String, String> hit = null;
         for (Map.Entry<String, String> e : names) {
            if (flat.startsWith(e.getKey(), p)) {
               hit = e;
               break;
            }
         }
         if (hit == null) {
            p++;
            continue;
         }
         int start = origIndex[p];
         int endPlain = p + hit.getKey().length();
         int end = origIndex[endPlain - 1] + 1;
         if (out == null) {
            out = new StringBuilder(original.length());
         }
         out.append(original, copiedUpTo, start);
         if (mark) out.append(MARK_START).append(hit.getValue()).append(MARK_END);
         else out.append(hit.getValue());
         copiedUpTo = end;
         p = endPlain;
      }
      if (out == null) {
         return original;
      }
      return out.append(original, copiedUpTo, original.length()).toString();
   }

   /** The Nick Hider color for swapped-in names, or null to keep the text's own color. */
   public static Integer nameColor() {
      return com.voidcyan.client.VoidCyanClient.nickHiderUseCustomColor ? com.voidcyan.client.VoidCyanClient.nickHiderColor & 0xFFFFFF : null;
   }

   /**
    * s with the names swapped, as text: with a custom color the swapped-in names are their own pieces in that color
    * (the rest keeps its § color codes going after the name).
    */
   public static MutableText colored(String s, Integer color) {
      if (color == null) return Text.literal(INSTANCE.replace(s));
      String marked;
      synchronized (INSTANCE) {
         marked = INSTANCE.replaceCore(s, true);
      }
      MutableText out = Text.empty();
      StringBuilder codes = new StringBuilder();
      int i = 0;
      while (i < marked.length()) {
         int a = marked.indexOf(MARK_START, i);
         if (a < 0) a = marked.length();
         String before = marked.substring(i, a);
         if (!before.isEmpty()) out.append(Text.literal(codes + before));
         for (int k = 0; k + 1 < before.length(); k++) {
            if (before.charAt(k) == '§') codes.append('§').append(before.charAt(k + 1));
         }
         if (a >= marked.length()) break;
         int b = marked.indexOf(MARK_END, a);
         if (b < 0) b = marked.length();
         out.append(Text.literal(marked.substring(a + 1, b)).styled(st -> st.withColor(color)));
         i = b + 1;
      }
      return out;
   }

   public static Text processText(Text text) {
      if (text == null || !INSTANCE.enabled) {
         return text;
      }

      MutableText result;
      boolean changed = false;
      if (text.getContent() instanceof PlainTextContent plain) {
         String replaced = INSTANCE.replace(plain.string());
         if (!replaced.equals(plain.string())) {
            Integer color = nameColor();
            result = color == null ? Text.literal(replaced) : Text.empty().append(colored(plain.string(), color));
            changed = true;
         } else {
            result = text.copyContentOnly();
         }
      } else {
         result = text.copyContentOnly();
      }
      result.setStyle(text.getStyle());

      for (Text sibling : text.getSiblings()) {
         Text processed = processText(sibling);
         result.append(processed);
         if (processed != sibling) {
            changed = true;
         }
      }

      if (changed) {
         return result;
      }
      // A name may be split across siblings; fall back to matching the flattened string.
      String flat = text.getString();
      String replaced = INSTANCE.replace(flat);
      return replaced.equals(flat) ? text : Text.empty().setStyle(text.getStyle()).append(colored(flat, nameColor()));
   }

   public static Text processTextFlat(Text text) {
      if (text == null || !INSTANCE.enabled) {
         return text;
      }
      String flat = text.getString();
      String replaced = INSTANCE.replace(flat);
      return replaced.equals(flat) ? text : Text.empty().setStyle(text.getStyle()).append(colored(flat, nameColor()));
   }
}
