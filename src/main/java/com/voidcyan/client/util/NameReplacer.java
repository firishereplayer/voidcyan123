package com.voidcyan.client.util;

import com.voidcyan.client.VoidCyanClient;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

public class NameReplacer {
   /** Compiled name patterns by name: several names (yours, other VoidCyan users' nicks) get swapped every frame. */
   private static final java.util.concurrent.ConcurrentHashMap<String, Pattern> PATTERNS = new java.util.concurrent.ConcurrentHashMap<>();

   private static Pattern targetPattern(String target) {
      Pattern p = PATTERNS.get(target);
      if (p == null) {
         if (PATTERNS.size() > 256) PATTERNS.clear();
         // A whole name: not part of a longer name, but straight after a color code like §b is fine
         p = Pattern.compile("(?i)(?:(?<=§[0-9a-fk-or])|(?<![A-Za-z0-9_]))" + Pattern.quote(target) + "(?![A-Za-z0-9_])");
         PATTERNS.put(target, p);
      }
      return p;
   }

   public static String getTargetName() {
      if (VoidCyanClient.nickHiderTargetName != null && !VoidCyanClient.nickHiderTargetName.trim().isEmpty()) {
         return VoidCyanClient.nickHiderTargetName.trim();
      }
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.getSession() != null && client.getSession().getUsername() != null && !client.getSession().getUsername().isEmpty()) {
         return client.getSession().getUsername();
      }
      if (client.player != null) {
         return client.player.getName().getString();
      }
      return "";
   }

   public static String getReplacementName() {
      if (VoidCyanClient.nickHiderReplacementName != null && !VoidCyanClient.nickHiderReplacementName.isEmpty()) {
         return VoidCyanClient.nickHiderReplacementName;
      }
      return "Hidden";
   }

   public static String getDisplayName(String original) {
      if (!VoidCyanClient.isNickHiderEnabled || original == null) {
         return original;
      }
      String targetName = getTargetName();
      String replacementName = getReplacementName();
      if (targetName.isEmpty()) {
         return original;
      }
      if (shouldHide(original, targetName)) {
         return replacementName;
      }
      if (original.contains(targetName)) {
         return targetPattern(targetName).matcher(original).replaceAll(Matcher.quoteReplacement(replacementName));
      }
      return original;
   }

   private static boolean shouldHide(String name, String targetName) {
      return name.equalsIgnoreCase(targetName);
   }

   public static Text replaceName(Text text, String target, String replacement) {
      if (target.isEmpty() || !mentions(text, target)) return text;
      Text out = rebuildText(text, target, replacement, null);
      // A name split into pieces (a color per letter, gradients, § codes inside it) isn't found piece by piece
      return acrossPieces(out, target, replacement);
   }

   /** Swaps the name letter by letter over the whole text, keeping every letter's style; the nick takes the style of the name's first letter. */
   private static Text acrossPieces(Text text, String target, String replacement) {
      StringBuilder flat = new StringBuilder();
      java.util.List<net.minecraft.text.Style> styles = new java.util.ArrayList<>();
      text.asOrderedText().accept((index, style, cp) -> {
         int before = flat.length();
         flat.appendCodePoint(cp);
         for (int i = before; i < flat.length(); i++) styles.add(style);
         return true;
      });
      Matcher m = targetPattern(target).matcher(flat);
      if (!m.find()) return text;
      MutableText out = Text.empty();
      StringBuilder run = new StringBuilder();
      net.minecraft.text.Style[] runStyle = {null};
      java.util.function.BiConsumer<String, net.minecraft.text.Style> put = (str, st) -> {
         if (runStyle[0] != null && !st.equals(runStyle[0])) {
            out.append(Text.literal(run.toString()).setStyle(runStyle[0]));
            run.setLength(0);
         }
         runStyle[0] = st;
         run.append(str);
      };
      int i = 0;
      do {
         for (; i < m.start(); i++) put.accept(String.valueOf(flat.charAt(i)), styles.get(i));
         put.accept(replacement, styles.get(m.start()));
         i = m.end();
      } while (m.find());
      for (; i < flat.length(); i++) put.accept(String.valueOf(flat.charAt(i)), styles.get(i));
      if (run.length() > 0) out.append(Text.literal(run.toString()).setStyle(runStyle[0]));
      return out;
   }

   public static Text replaceInText(Text text) {
      if (!VoidCyanClient.isNickHiderEnabled || text == null) {
         return text;
      }
      String targetName = getTargetName();
      String replacementName = getReplacementName();
      if (targetName.isEmpty()) {
         return text;
      }
      if (!mentions(text, targetName)) return text;
      return rebuildText(text, targetName, replacementName, NameProtect.nameColor());
   }

   /** Quick check before rebuilding a text: does the name appear in it at all (any case)? */
   private static boolean mentions(Text text, String target) {
      String s = text.getString();
      // Old § color codes can sit between the letters of a name
      if (s.indexOf('§') >= 0) s = s.replaceAll("§.", "");
      int n = target.length();
      for (int i = 0; i + n <= s.length(); i++) {
         if (s.regionMatches(true, i, target, 0, n)) return true;
      }
      return false;
   }

   /** color: the swapped-in names in that color (null keeps the text's own). */
   private static Text rebuildText(Text text, String target, String replacement, Integer color) {
      String quotedReplacement = Matcher.quoteReplacement(replacement);
      Pattern pattern = targetPattern(target);
      MutableText newText;
      if (text.getContent() instanceof PlainTextContent plain) {
         String originalStr = plain.string();
         Matcher hits = pattern.matcher(originalStr);
         if (color != null && hits.find()) {
            // The names their own pieces in the color, the rest as it was
            newText = Text.empty();
            int from = 0;
            do {
               if (hits.start() > from) newText.append(Text.literal(originalStr.substring(from, hits.start())));
               newText.append(Text.literal(replacement).styled(st -> st.withColor(color)));
               from = hits.end();
            } while (hits.find());
            if (from < originalStr.length()) newText.append(Text.literal(originalStr.substring(from)));
         } else {
            newText = Text.literal(hits.replaceAll(quotedReplacement));
         }
      } else if (text.getContent() instanceof TranslatableTextContent trans) {
         Object[] args = trans.getArgs();
         Object[] newArgs = new Object[args.length];

         for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Text t) {
               newArgs[i] = rebuildText(t, target, replacement, color);
            } else if (args[i] instanceof String s) {
               newArgs[i] = pattern.matcher(s).replaceAll(quotedReplacement);
            } else {
               newArgs[i] = args[i];
            }
         }

         newText = Text.translatable(trans.getKey(), newArgs);
      } else {
         newText = MutableText.of(text.getContent());
      }

      newText.setStyle(text.getStyle());

      for (Text sibling : text.getSiblings()) {
         newText.append(rebuildText(sibling, target, replacement, color));
      }

      return newText;
   }
}
