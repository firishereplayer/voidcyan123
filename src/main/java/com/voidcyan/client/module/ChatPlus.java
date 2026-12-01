package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

/** Chat+: timestamps, mention highlight + ping, click to copy. Part of the Chat module. */
public final class ChatPlus {
   public static final String[] FORMATS = {"12:30", "12:30:45", "12:30 PM"};
   private static final DateTimeFormatter[] FORMATTERS = {
      DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
   };
   public static final String[] SOUNDS = {"Ping", "Bell", "Chime", "Orb"};
   private static final Pattern STAMP = Pattern.compile("^\\[\\d{1,2}:\\d{2}(?::\\d{2})?(?: [AP]M)?\\] ");

   public static boolean timestamps = false;
   public static int timeFormat = 0;
   public static int timeColor = 0x8A8F98;
   public static boolean mentions = false;
   public static boolean mentionMyName = true;
   public static String mentionWords = "";
   public static int mentionColor = 0xFFC94A;
   public static boolean mentionBar = true;
   public static boolean mentionSound = true;
   public static int mentionSoundType = 0;
   public static int mentionVolume = 80;
   public static boolean clickToCopy = false;

   private static Pattern cached;
   private static String cachedKey;
   private static Text lastMention;
   private static long lastPing;

   private ChatPlus() {
   }

   /** Removes a leading "[12:30] " so sender detection (heads, bubbles) still works. */
   public static String stripStamp(String plain) {
      if (plain == null || plain.isEmpty() || plain.charAt(0) != '[') return plain;
      Matcher m = STAMP.matcher(plain);
      return m.find() ? plain.substring(m.end()) : plain;
   }

   private static String myName() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.getSession() == null ? "" : mc.getSession().getUsername();
   }

   private static String shownName() {
      return VoidCyanClient.isNickHiderEnabled && VoidCyanClient.nickHiderReplacementName != null && !VoidCyanClient.nickHiderReplacementName.isBlank()
         ? VoidCyanClient.nickHiderReplacementName.trim()
         : myName();
   }

   /** Your name (and nick) plus the keywords, as one whole-word, case-insensitive pattern; null when there is nothing to look for. */
   private static Pattern pattern() {
      List<String> words = new ArrayList<>();
      if (mentionMyName) {
         String me = myName();
         if (!me.isBlank()) words.add(me);
         if (VoidCyanClient.isNickHiderEnabled && VoidCyanClient.nickHiderReplacementName != null && !VoidCyanClient.nickHiderReplacementName.isBlank()) {
            words.add(VoidCyanClient.nickHiderReplacementName.trim());
         }
      }
      for (String w : mentionWords.split(",")) {
         if (!w.isBlank()) words.add(w.trim());
      }
      String key = String.join("\n", words);
      if (key.equals(cachedKey)) return cached;
      cachedKey = key;
      if (words.isEmpty()) {
         cached = null;
         return null;
      }
      StringBuilder sb = new StringBuilder("(?<![\\p{L}\\p{N}_])(?:");
      for (int i = 0; i < words.size(); i++) {
         if (i > 0) sb.append('|');
         sb.append(Pattern.quote(words.get(i)));
      }
      sb.append(")(?![\\p{L}\\p{N}_])");
      cached = Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
      return cached;
   }

   /** Called for every chat message (after the filter and repeat stacking). */
   public static Text decorate(Text message) {
      if (message == null || !VoidCyanClient.isChatModuleEnabled || !timestamps && !mentions && !clickToCopy) return message;
      try {
         String plain = message.getString();
         Text out = message;
         boolean mentioned = false;
         if (mentions) {
            Pattern p = pattern();
            if (p != null) {
               String sender = VoidCyanClient.extractChatSender(plain);
               String me = myName();
               boolean own = sender != null && (sender.equalsIgnoreCase(me) || sender.equalsIgnoreCase(shownName()));
               // System lines about yourself ("You joined", "<name> was slain by ...") are not mentions
               boolean aboutMe = sender == null && (startsWith(plain, me) || startsWith(plain, shownName()));
               String body = sender != null ? VoidCyanClient.chatBody(plain, sender) : plain;
               if (!own && !aboutMe && p.matcher(body).find()) {
                  mentioned = true;
                  out = highlight(message, p, mentionColor);
                  ping(false);
               }
            }
         }

         if (timestamps || clickToCopy) {
            MutableText line = Text.empty();
            if (clickToCopy) {
               line.setStyle(Style.EMPTY
                  .withClickEvent(new ClickEvent.CopyToClipboard(plain))
                  .withHoverEvent(new HoverEvent.ShowText(Text.literal("Click to copy").withColor(0xAAAAAA))));
            }
            if (timestamps) line.append(Text.literal("[" + time() + "] ").withColor(timeColor & 0xFFFFFF));
            line.append(out);
            out = line;
         }

         if (mentioned) lastMention = out;
         return out;
      } catch (Throwable t) {
         return message;
      }
   }

   private static boolean startsWith(String s, String prefix) {
      return prefix != null && !prefix.isBlank() && s.regionMatches(true, 0, prefix, 0, prefix.length());
   }

   private static String time() {
      return LocalTime.now().format(FORMATTERS[Math.max(0, Math.min(FORMATTERS.length - 1, timeFormat))]);
   }

   /** Rebuilds the text with every match in the mention colour and bold, keeping the rest of each piece's style. */
   private static Text highlight(Text text, Pattern p, int rgb) {
      MutableText out = Text.empty();
      text.visit((style, str) -> {
         Matcher m = p.matcher(str);
         int last = 0;
         while (m.find()) {
            if (m.start() > last) out.append(Text.literal(str.substring(last, m.start())).setStyle(style));
            out.append(Text.literal(m.group()).setStyle(style.withColor(rgb & 0xFFFFFF).withBold(true)));
            last = m.end();
         }
         if (last < str.length()) out.append(Text.literal(str.substring(last)).setStyle(style));
         return Optional.empty();
      }, Style.EMPTY);
      return out;
   }

   /** Gives the line that mentioned you a coloured side bar (kept when the chat re-wraps). */
   public static ChatHudLine markLine(ChatHudLine line) {
      if (line == null || lastMention == null || !mentionBar || !mentions || line.content() != lastMention) return line;
      MessageIndicator ind = line.indicator();
      if (ind != null && "Mention".equals(ind.loggedName())) return line;
      return new ChatHudLine(line.creationTick(), line.content(), line.signature(),
         new MessageIndicator(mentionColor & 0xFFFFFF, null, Text.literal("Mentions you"), "Mention"));
   }

   public static void ping(boolean test) {
      if (!test && !mentionSound) return;
      long now = System.currentTimeMillis();
      if (!test && now - lastPing < 300L) return;
      lastPing = now;
      SoundEvent e = switch (mentionSoundType) {
         case 1 -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
         case 2 -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value();
         case 3 -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
         default -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
      };
      float pitch = mentionSoundType == 3 ? 1.0F : 1.4F;
      MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, Math.max(0, Math.min(100, mentionVolume)) / 100.0F));
   }

   // ---------------- settings preview ----------------

   public static int previewHeight() {
      return 50;
   }

   /** A small mock chat that follows the current settings. */
   public static void renderPreview(DrawContext c, int x, int y, int w, int mx, int my) {
      MinecraftClient mc = MinecraftClient.getInstance();
      var tr = mc.textRenderer;
      String name = shownName().isBlank() ? "You" : shownName();
      String[] times = timeFormat == 1 ? new String[]{"12:30:05", "12:31:12", "12:32:40"}
         : timeFormat == 2 ? new String[]{"12:30 PM", "12:31 PM", "12:32 PM"} : new String[]{"12:30", "12:31", "12:32"};
      boolean on = VoidCyanClient.isChatModuleEnabled;

      List<Text> lines = new ArrayList<>();
      lines.add(Text.literal("<Alex> anyone up for a duel?"));
      Text mentionLine = Text.literal("<Sam> gg " + name + ", rematch?");
      boolean showMention = on && mentions && mentionMyName;
      if (showMention) {
         Pattern p = Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE);
         mentionLine = highlight(mentionLine, p, mentionColor);
      }
      lines.add(mentionLine);
      MutableText last = Text.literal("Server restarting soon").withColor(0xFFFF55);
      if (on && VoidCyanClient.isChatRepeatCompactEnabled) last.append(Text.literal(" 3x").withColor(VoidCyanClient.chatRepeatCountColor & 0xFFFFFF));
      lines.add(last);

      int lh = 12;
      int top = y + (previewHeight() - lines.size() * lh) / 2;
      int boxW = Math.min(w, 300);
      int bx = x + (w - boxW) / 2;
      for (int i = 0; i < lines.size(); i++) {
         int ly = top + i * lh;
         boolean hover = on && clickToCopy && mx >= bx && mx < bx + boxW && my >= ly && my < ly + lh;
         c.fill(bx, ly, bx + boxW, ly + lh, hover ? 0xA0202228 : 0x80000000);
         if (i == 1 && showMention && mentionBar) c.fill(bx, ly, bx + 2, ly + lh, 0xFF000000 | mentionColor & 0xFFFFFF);
         int tx = bx + 5;
         if (on && timestamps) {
            String st = "[" + times[i] + "] ";
            c.drawTextWithShadow(tr, st, tx, ly + 2, 0xFF000000 | timeColor & 0xFFFFFF);
            tx += tr.getWidth(st);
         }
         c.drawTextWithShadow(tr, lines.get(i), tx, ly + 2, 0xFFFFFFFF);
         if (hover) {
            String hint = "Click to copy";
            c.drawTextWithShadow(tr, hint, bx + boxW - tr.getWidth(hint) - 4, ly + 2, 0xFF9AA0A8);
         }
      }
      if (!on) {
         String off = "Turn on Chat to use these";
         c.drawCenteredTextWithShadow(tr, off, x + w / 2, top + lines.size() * lh + 1, 0xFF8A8F98);
      }
   }

   // ---------------- config ----------------

   private static int i(Properties p, String k, int d) {
      try {
         return (int)Long.parseLong(p.getProperty(k, String.valueOf(d)).trim());
      } catch (Exception e) {
         return d;
      }
   }

   public static void load(Properties p) {
      timestamps = Boolean.parseBoolean(p.getProperty("chatPlusTimestamps", "false"));
      timeFormat = Math.max(0, Math.min(FORMATS.length - 1, i(p, "chatPlusTimeFormat", 0)));
      timeColor = i(p, "chatPlusTimeColor", 0x8A8F98);
      mentions = Boolean.parseBoolean(p.getProperty("chatPlusMentions", "false"));
      mentionMyName = Boolean.parseBoolean(p.getProperty("chatPlusMentionName", "true"));
      mentionWords = p.getProperty("chatPlusMentionWords", "");
      mentionColor = i(p, "chatPlusMentionColor", 0xFFC94A);
      mentionBar = Boolean.parseBoolean(p.getProperty("chatPlusMentionBar", "true"));
      mentionSound = Boolean.parseBoolean(p.getProperty("chatPlusMentionSound", "true"));
      mentionSoundType = Math.max(0, Math.min(SOUNDS.length - 1, i(p, "chatPlusMentionSoundType", 0)));
      mentionVolume = Math.max(0, Math.min(100, i(p, "chatPlusMentionVolume", 80)));
      clickToCopy = Boolean.parseBoolean(p.getProperty("chatPlusClickToCopy", "false"));
   }

   public static void save(Properties p) {
      p.setProperty("chatPlusTimestamps", String.valueOf(timestamps));
      p.setProperty("chatPlusTimeFormat", String.valueOf(timeFormat));
      p.setProperty("chatPlusTimeColor", String.valueOf(timeColor));
      p.setProperty("chatPlusMentions", String.valueOf(mentions));
      p.setProperty("chatPlusMentionName", String.valueOf(mentionMyName));
      p.setProperty("chatPlusMentionWords", mentionWords == null ? "" : mentionWords);
      p.setProperty("chatPlusMentionColor", String.valueOf(mentionColor));
      p.setProperty("chatPlusMentionBar", String.valueOf(mentionBar));
      p.setProperty("chatPlusMentionSound", String.valueOf(mentionSound));
      p.setProperty("chatPlusMentionSoundType", String.valueOf(mentionSoundType));
      p.setProperty("chatPlusMentionVolume", String.valueOf(mentionVolume));
      p.setProperty("chatPlusClickToCopy", String.valueOf(clickToCopy));
   }
}
