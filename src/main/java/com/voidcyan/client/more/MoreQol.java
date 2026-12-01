package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.social.FriendManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.MapRenderState;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.MapIdComponent;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapState;
import net.minecraft.item.tooltip.TooltipData;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.lwjgl.glfw.GLFW;

/** Quality of life: Chat Highlights, Map Preview, Friend Alerts, Playtime Tracker. */
public final class MoreQol {
   private MoreQol() {
   }

   static void init() {
      try {
         TooltipComponentCallback.EVENT.register(d -> d instanceof MapTip t ? new MapTipComponent(t.id()) : null);
      } catch (Throwable t) {
         System.err.println("[voidcyan] map tooltip hook unavailable: " + t);
      }
   }

   static void tick(MinecraftClient mc) {
      tickFriends(mc);
      tickPlaytime(mc);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
      if (on[FRIEND_ALERTS]) drawFriends(ctx, mc, editor);
      if (on[PLAYTIME]) drawPlay(ctx, mc, editor);
   }

   static void renderOverlay(DrawContext ctx, MinecraftClient mc) {
      if (on[PLAYTIME]) drawBreakBanner(ctx, mc);
   }

   static int previewHeight(int module) {
      return switch (module) {
         case CHAT_HIGHLIGHTS -> 50;
         case MAP_PREVIEW -> 90;
         case FRIEND_ALERTS -> 74;
         case PLAYTIME -> Math.max(56, playH() + 18);
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      switch (module) {
         case CHAT_HIGHLIGHTS -> previewChat(ctx, mc, x, y, w, h);
         case MAP_PREVIEW -> previewMap(ctx, mc, x, y, w, h);
         case FRIEND_ALERTS -> {
            previewScale = 1.0F;
            previewX = x + (w - 130) / 2.0F;
            previewY = y + 6;
            drawFriendCards(ctx, mc, sampleAlerts(mc, true));
         }
         case PLAYTIME -> {
            int pw = playW(), ph = playH();
            int bars = Math.min(140, w - pw - 40);
            int total = pw + (bars > 40 ? 14 + bars : 0);
            previewScale = 1.0F;
            previewX = x + (w - total) / 2.0F;
            previewY = y + (h - ph) / 2.0F;
            drawPlay(ctx, mc, true);
            if (bars > 40) drawWeekBars(ctx, mc, Math.round(previewX) + pw + 14, y + 8, bars, h - 16);
         }
         default -> {
         }
      }
   }

   // ================================================================ Chat Highlights

   private static final String[] SOUNDS = {"Ping", "Bell", "Chime", "Pop"};
   private static final String[] SOUND_IDS = {
      "minecraft:block.note_block.pling", "minecraft:block.bell.use", "minecraft:block.note_block.chime", "minecraft:entity.item.pickup"
   };

   static final Opt CH_WORDS = Opt.text(CHAT_HIGHLIGHTS, "ch.words", "Words", "")
      .desc("Separate words with commas, like: trade, party, base");
   static final Opt CH_NAME = Opt.bool(CHAT_HIGHLIGHTS, "ch.name", "Your name", true);
   static final Opt CH_COLOR = Opt.color(CHAT_HIGHLIGHTS, "ch.color", "Highlight color", 0xFFE14D);
   static final Opt CH_BOLD = Opt.bool(CHAT_HIGHLIGHTS, "ch.bold", "Bold", true);
   static final Opt CH_UNDER = Opt.bool(CHAT_HIGHLIGHTS, "ch.underline", "Underline", false);
   static final Opt CH_LINE = Opt.bool(CHAT_HIGHLIGHTS, "ch.line", "Color the whole message", false);
   static final Opt CH_CASE = Opt.bool(CHAT_HIGHLIGHTS, "ch.case", "Match case", false);
   static final Opt CH_WHOLE = Opt.bool(CHAT_HIGHLIGHTS, "ch.whole", "Whole words only", true)
      .desc("When on, \"art\" won't light up inside \"party\".");
   static final Opt CH_SELF = Opt.bool(CHAT_HIGHLIGHTS, "ch.self", "Skip your own messages", true);
   static final Opt CH_SOUND = Opt.bool(CHAT_HIGHLIGHTS, "ch.sound", "Play a sound", true);
   static final Opt CH_SND = Opt.pick(CHAT_HIGHLIGHTS, "ch.snd", "Sound", SOUNDS, 0).when(CH_SOUND::b);
   static final Opt CH_TEST = Opt.button(CHAT_HIGHLIGHTS, "Hear the sound", "Play", () -> sound(SOUND_IDS[CH_SND.i()], 1.4F, 0.8F))
      .when(CH_SOUND::b);

   private static String patKey;
   private static Pattern pat;
   private static long lastPing;

   private static Pattern pattern(MinecraftClient mc) {
      List<String> words = new ArrayList<>();
      for (String s : CH_WORDS.s().split(",")) {
         s = s.trim();
         if (!s.isEmpty()) words.add(s);
      }
      if (CH_NAME.b() && mc.player != null) words.add(mc.player.getGameProfile().name());
      String key = String.join("\u0001", words) + "|" + CH_CASE.b() + "|" + CH_WHOLE.b();
      if (!key.equals(patKey)) {
         patKey = key;
         if (words.isEmpty()) {
            pat = null;
         } else {
            StringBuilder sb = new StringBuilder();
            for (String word : words) {
               if (sb.length() > 0) sb.append('|');
               sb.append(Pattern.quote(word));
            }
            String body = "(?:" + sb + ")";
            if (CH_WHOLE.b()) body = "(?<![\\p{L}\\p{N}_])" + body + "(?![\\p{L}\\p{N}_])";
            pat = Pattern.compile(body, CH_CASE.b() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
         }
      }
      return pat;
   }

   /** True when the message starts with a sender tag that holds your name ("<you> hi", "[Rank] you: hi"). */
   private static boolean ownMessage(String plain, String name) {
      int cut = -1;
      for (int i = 0; i < Math.min(plain.length(), 48); i++) {
         char c = plain.charAt(i);
         if (c == ':' || c == '>') {
            cut = i;
            break;
         }
      }
      return cut > 0 && plain.substring(0, cut).toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
   }

   static Text chatHighlight(Text text) {
      if (!on[CHAT_HIGHLIGHTS] || text == null) return text;
      MinecraftClient mc = MinecraftClient.getInstance();
      Pattern p = pattern(mc);
      if (p == null) return text;
      String plain = text.getString();
      if (!p.matcher(plain).find()) return text;
      if (CH_SELF.b() && mc.player != null && ownMessage(plain, mc.player.getGameProfile().name())) return text;
      Text out = highlight(text, p);
      if (CH_SOUND.b() && now() - lastPing > 300L) {
         lastPing = now();
         sound(SOUND_IDS[CH_SND.i()], 1.4F, 0.8F);
      }
      return out;
   }

   private static Text highlight(Text text, Pattern p) {
      int hl = CH_COLOR.i();
      MutableText out = Text.empty();
      text.visit((style, str) -> {
         Matcher m = p.matcher(str);
         int last = 0;
         Style base = CH_LINE.b() ? style.withColor(TextColor.fromRgb(hl)) : style;
         while (m.find()) {
            if (m.start() > last) out.append(Text.literal(str.substring(last, m.start())).setStyle(base));
            Style s = style.withColor(TextColor.fromRgb(hl));
            if (CH_BOLD.b()) s = s.withBold(true);
            if (CH_UNDER.b()) s = s.withUnderline(true);
            out.append(Text.literal(m.group()).setStyle(s));
            last = m.end();
         }
         if (last < str.length()) out.append(Text.literal(str.substring(last)).setStyle(base));
         return Optional.empty();
      }, Style.EMPTY);
      return out;
   }

   private static void previewChat(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      String name = mc.player.getGameProfile().name();
      String first = "trade";
      for (String s : CH_WORDS.s().split(",")) {
         if (!s.trim().isEmpty()) {
            first = s.trim();
            break;
         }
      }
      String[] lines = {
         "<Kestrel> hey " + name + ", want to " + first + "?",
         "<Moth> anyone up for a " + first + " at spawn",
         "<Wren> just got back from the nether"
      };
      Pattern p = pattern(mc);
      int lw = 0;
      for (String l : lines) lw = Math.max(lw, mc.textRenderer.getWidth(l));
      int bx = x + (w - lw - 8) / 2, by = y + 4;
      ctx.fill(bx, by, bx + lw + 8, by + lines.length * 12 + 4, 0x80000000);
      for (int i = 0; i < lines.length; i++) {
         Text t = Text.literal(lines[i]);
         if (p != null) t = highlight(t, p);
         ctx.drawTextWithShadow(mc.textRenderer, t, bx + 4, by + 3 + i * 12, 0xFFFFFFFF);
      }
      if (p == null) ctx.drawCenteredTextWithShadow(mc.textRenderer, "Add words or turn on Your name", x + w / 2, by + lines.length * 12 + 6, 0xFF9AA4B0);
   }

   // ================================================================ Map Preview

   static final Opt MP_SIZE = Opt.num(MAP_PREVIEW, "mp.size", "Size", 48, 192, 96).fmt(v -> v + " px");
   static final Opt MP_FRAME = Opt.pick(MAP_PREVIEW, "mp.frame", "Frame", new String[]{"None", "Thin", "Paper"}, 1);
   static final Opt MP_SHIFT = Opt.bool(MAP_PREVIEW, "mp.shift", "Only while holding Shift", false);
   static final Opt MP_INFO = Opt.bool(MAP_PREVIEW, "mp.info", "Show scale and lock", true);

   /** Tooltip data for a filled map. */
   record MapTip(MapIdComponent id) implements TooltipData {
   }

   private static boolean shiftDown() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
   }

   /** The tooltip data for this stack, or null to keep the game's. */
   static Optional<TooltipData> mapTip(ItemStack stack, Optional<TooltipData> orig) {
      if (!on[MAP_PREVIEW] || stack == null || orig.isPresent()) return null;
      MapIdComponent id = stack.get(DataComponentTypes.MAP_ID);
      if (id == null) return null;
      if (MP_SHIFT.b() && !shiftDown()) return null;
      return Optional.of(new MapTip(id));
   }

   private static int pad() {
      return switch (MP_FRAME.i()) {
         case 1 -> 1;
         case 2 -> 4;
         default -> 0;
      };
   }

   private static String mapInfo(MapState st) {
      if (st == null) return "Map not loaded yet";
      return "Scale 1:" + (1 << st.scale) + (st.locked ? "  ·  Locked" : "");
   }

   /** Draws the map (frame, picture, info line) with its top-left at x, y and the picture size s. */
   private static void drawMapCard(DrawContext ctx, TextRenderer tr, MapIdComponent id, MapState st, MapRenderState rs, int x, int y, int s) {
      MinecraftClient mc = MinecraftClient.getInstance();
      int pad = pad();
      drawFrame(ctx, x, y, s);
      int px = x + pad, py = y + pad;
      if (st == null || id == null) {
         ctx.fill(px, py, px + s, py + s, 0xFF2A2F36);
         ctx.drawCenteredTextWithShadow(tr, "?", px + s / 2, py + s / 2 - 4, 0xFF9AA4B0);
      } else {
         mc.getMapRenderer().update(id, st, rs);
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(px, py);
         ctx.getMatrices().scale(s / 128.0F, s / 128.0F);
         ctx.drawMap(rs);
         ctx.getMatrices().popMatrix();
      }
      if (MP_INFO.b() || st == null) ctx.drawTextWithShadow(tr, mapInfo(st), x, y + s + pad * 2 + 3, 0xFFAAAAAA);
   }

   private static void drawFrame(DrawContext ctx, int x, int y, int s) {
      if (MP_FRAME.i() == 1) {
         int c = alpha(theme(), 0.9F);
         ctx.fill(x, y, x + s + 2, y + 1, c);
         ctx.fill(x, y + s + 1, x + s + 2, y + s + 2, c);
         ctx.fill(x, y, x + 1, y + s + 2, c);
         ctx.fill(x + s + 1, y, x + s + 2, y + s + 2, c);
      } else if (MP_FRAME.i() == 2) {
         ctx.fill(x, y, x + s + 8, y + s + 8, 0xFFD9C9A3);
         ctx.fill(x + 1, y + 1, x + s + 7, y + s + 7, 0xFFE8DBBB);
         ctx.fill(x + 3, y + 3, x + s + 5, y + s + 5, 0xFFB8A57E);
      }
   }

   static final class MapTipComponent implements TooltipComponent {
      private final MapIdComponent id;
      private final MapRenderState rs = new MapRenderState();

      MapTipComponent(MapIdComponent id) {
         this.id = id;
      }

      private MapState state() {
         MinecraftClient mc = MinecraftClient.getInstance();
         return mc.world == null ? null : FilledMapItem.getMapState(this.id, mc.world);
      }

      @Override
      public int getHeight(TextRenderer tr) {
         MapState st = this.state();
         return MP_SIZE.i() + pad() * 2 + 4 + (MP_INFO.b() || st == null ? 11 : 0);
      }

      @Override
      public int getWidth(TextRenderer tr) {
         MapState st = this.state();
         int w = MP_SIZE.i() + pad() * 2;
         if (MP_INFO.b() || st == null) w = Math.max(w, tr.getWidth(mapInfo(st)));
         return w;
      }

      @Override
      public void drawItems(TextRenderer tr, int x, int y, int width, int height, DrawContext ctx) {
         drawMapCard(ctx, tr, this.id, this.state(), this.rs, x, y + 2, MP_SIZE.i());
      }
   }

   private static final MapRenderState PREVIEW_RS = new MapRenderState();

   private static void previewMap(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      // Uses a map from your inventory when you carry one, else a made-up one
      MapIdComponent id = null;
      MapState st = null;
      for (int i = 0; i < mc.player.getInventory().size(); i++) {
         ItemStack s = mc.player.getInventory().getStack(i);
         MapIdComponent m = s.get(DataComponentTypes.MAP_ID);
         if (m != null) {
            MapState ms = FilledMapItem.getMapState(m, mc.world);
            if (ms != null) {
               id = m;
               st = ms;
               break;
            }
         }
      }
      int pad = pad();
      int s = Math.min(MP_SIZE.i(), h - 12 - pad * 2 - (MP_INFO.b() ? 11 : 0));
      int cw = s + pad * 2, cx = x + (w - cw) / 2, cy = y + 4;
      // Tooltip background like the game's
      ctx.fill(cx - 4, cy - 3, cx + cw + 4, cy + cw + (MP_INFO.b() ? 14 : 4), 0xF0100010);
      if (st != null) {
         drawMapCard(ctx, mc.textRenderer, id, st, PREVIEW_RS, cx, cy, s);
         return;
      }
      drawFrame(ctx, cx, cy, s);
      // A made-up landscape while you carry no map
      int px = cx + pad, py = cy + pad, cell = Math.max(2, s / 24);
      for (int gy = 0; gy < s; gy += cell) {
         for (int gx = 0; gx < s; gx += cell) {
            double n = Math.sin(gx * 0.09 + 1.3) + Math.cos(gy * 0.08 - 0.4) + Math.sin((gx + gy) * 0.05);
            int c = n < -0.6 ? 0xFF3F6FD8 : n < -0.3 ? 0xFFD8CB8A : n < 1.1 ? 0xFF6E9E3E : 0xFF4F7A2C;
            ctx.fill(px + gx, py + gy, Math.min(px + s, px + gx + cell), Math.min(py + s, py + gy + cell), c);
         }
      }
      if (MP_INFO.b()) ctx.drawTextWithShadow(mc.textRenderer, "Scale 1:2  ·  Example", cx, cy + s + pad * 2 + 3, 0xFFAAAAAA);
   }

   // ================================================================ Friend Alerts

   static final Opt FA_WHO = Opt.pick(FRIEND_ALERTS, "fa.who", "Who", new String[]{"Friends", "Everyone"}, 0);
   static final Opt FA_JOIN = Opt.bool(FRIEND_ALERTS, "fa.join", "When someone joins", true);
   static final Opt FA_LEAVE = Opt.bool(FRIEND_ALERTS, "fa.leave", "When someone leaves", true);
   static final Opt FA_STYLE = Opt.pick(FRIEND_ALERTS, "fa.style", "Style", new String[]{"Card", "Slim", "Glow"}, 0);
   static final Opt FA_HEAD = Opt.bool(FRIEND_ALERTS, "fa.head", "Show their head", true);
   static final Opt FA_TIME = Opt.num(FRIEND_ALERTS, "fa.time", "Show for", 2, 10, 4).fmt(v -> v + "s");
   static final Opt FA_MAX = Opt.num(FRIEND_ALERTS, "fa.max", "Cards at once", 1, 6, 3);
   static final Opt FA_SOUND = Opt.bool(FRIEND_ALERTS, "fa.sound", "Sound", true);

   static final Pos P_FRIENDS = pos("Friend Alerts", FRIEND_ALERTS, -6, -48, () -> 130, MoreQol::friendsH).popup();

   private static final class Alert {
      final String name;
      final SkinTextures skin;
      final boolean join;
      final long t;

      Alert(String name, SkinTextures skin, boolean join, long t) {
         this.name = name;
         this.skin = skin;
         this.join = join;
         this.t = t;
      }
   }

   private static final class Seen {
      final String name;
      final SkinTextures skin;

      Seen(String name, SkinTextures skin) {
         this.name = name;
         this.skin = skin;
      }
   }

   private static final List<Alert> alerts = new ArrayList<>();
   private static Map<UUID, Seen> seen = new HashMap<>();
   private static Object faWorld;
   private static int faTick, faWait;
   private static final Pattern NAME_OK = Pattern.compile("[A-Za-z0-9_]{1,16}");

   private static int cardH() {
      return FA_STYLE.i() == 1 ? 16 : 26;
   }

   private static int friendsH() {
      int n = Math.max(1, Math.min(FA_MAX.i(), alerts.size()));
      return n * (cardH() + 4) - 4;
   }

   private static void tickFriends(MinecraftClient mc) {
      if (mc.world != faWorld) {
         faWorld = mc.world;
         faWait = 100;
         seen = new HashMap<>();
         alerts.clear();
      }
      if (!on[FRIEND_ALERTS] || mc.getNetworkHandler() == null || mc.player == null) {
         seen = new HashMap<>();
         faWait = 20;
         return;
      }
      long t = now();
      alerts.removeIf(a -> t - a.t > FA_TIME.i() * 1000L + 400L);
      if (++faTick % 10 != 0) return;
      Map<UUID, Seen> cur = new HashMap<>();
      for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
         String n = e.getProfile().name();
         if (n == null || !NAME_OK.matcher(n).matches()) continue;
         cur.put(e.getProfile().id(), new Seen(n, e.getSkinTextures()));
      }
      if (faWait > 0) {
         faWait -= 10;
         seen = cur;
         return;
      }
      List<Alert> found = new ArrayList<>();
      UUID self = mc.player.getUuid();
      if (FA_JOIN.b()) for (Map.Entry<UUID, Seen> e : cur.entrySet()) {
         if (!seen.containsKey(e.getKey()) && !e.getKey().equals(self) && wanted(e.getValue().name)) found.add(new Alert(e.getValue().name, e.getValue().skin, true, t));
      }
      if (FA_LEAVE.b()) for (Map.Entry<UUID, Seen> e : seen.entrySet()) {
         if (!cur.containsKey(e.getKey()) && !e.getKey().equals(self) && wanted(e.getValue().name)) found.add(new Alert(e.getValue().name, e.getValue().skin, false, t));
      }
      seen = cur;
      // A whole tab list swapping at once is a server refresh, not people coming and going
      if (found.isEmpty() || found.size() > 8) return;
      for (Alert a : found) alerts.add(0, a);
      while (alerts.size() > 12) alerts.remove(alerts.size() - 1);
      if (FA_SOUND.b()) sound("minecraft:block.note_block.bell", found.get(0).join ? 1.5F : 0.8F, 0.6F);
   }

   private static boolean wanted(String name) {
      return FA_WHO.i() == 1 || FriendManager.isFriend(name);
   }

   private static List<Alert> sampleAlerts(MinecraftClient mc, boolean two) {
      SkinTextures skin = null;
      if (mc.getNetworkHandler() != null) {
         PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
         if (e != null) skin = e.getSkinTextures();
      }
      long base = now() - 900L;
      List<Alert> l = new ArrayList<>();
      l.add(new Alert(mc.player.getGameProfile().name(), skin, true, base));
      if (two && FA_MAX.i() > 1) l.add(new Alert("Kestrel", skin, false, base));
      return l;
   }

   private static void drawFriends(DrawContext ctx, MinecraftClient mc, boolean editor) {
      List<Alert> l = alerts;
      if (l.isEmpty()) {
         if (!editor) return;
         l = sampleAlerts(mc, true);
      }
      drawFriendCards(ctx, mc, l);
   }

   private static void drawFriendCards(DrawContext ctx, MinecraftClient mc, List<Alert> l) {
      at(ctx, P_FRIENDS);
      long t = now();
      int ch = cardH(), style = FA_STYLE.i();
      int shown = Math.min(FA_MAX.i(), l.size());
      for (int i = 0; i < shown; i++) {
         Alert a = l.get(i);
         long age = previewing ? 900L : t - a.t;
         long life = FA_TIME.i() * 1000L;
         float in = Math.min(1.0F, age / 250.0F);
         float out = age > life ? Math.max(0.0F, 1.0F - (age - life) / 400.0F) : 1.0F;
         float k = in * out;
         if (k <= 0.02F) continue;
         float ease = 1.0F - (1.0F - in) * (1.0F - in);
         int slide = Math.round((1.0F - ease) * 40.0F);
         int cy = i * (ch + 4);
         int accent = a.join ? 0xFF6BE38A : 0xFFFF6A6A;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(slide, cy);
         int w = 130;
         if (style == 2) {
            ctx.fill(-2, -2, w + 2, ch + 2, alpha(accent, 0.12F * k));
            ctx.fill(-1, -1, w + 1, ch + 1, alpha(accent, 0.22F * k));
         }
         ctx.fill(0, 0, w, ch, alpha(0xD0101418, k));
         if (style == 0) ctx.fill(0, 0, 2, ch, alpha(accent, k));
         else ctx.fill(0, ch - 1, w, ch, alpha(accent, k));
         int tx = 6;
         if (FA_HEAD.b()) {
            int hs = style == 1 ? 10 : 16;
            int hy = (ch - hs) / 2;
            if (a.skin != null) PlayerSkinDrawer.draw(ctx, a.skin, 5, hy, hs, alpha(0xFFFFFFFF, k));
            else ctx.fill(5, hy, 5 + hs, hy + hs, alpha(0xFF555555, k));
            tx = 5 + hs + 5;
         }
         String verb = a.join ? "joined" : "left";
         if (style == 1) {
            ctx.drawTextWithShadow(mc.textRenderer, a.name, tx, 4, alpha(0xFFFFFFFF, k));
            ctx.drawTextWithShadow(mc.textRenderer, verb, tx + mc.textRenderer.getWidth(a.name) + 4, 4, alpha(accent, k));
         } else {
            ctx.drawTextWithShadow(mc.textRenderer, a.name, tx, 5, alpha(0xFFFFFFFF, k));
            ctx.drawTextWithShadow(mc.textRenderer, verb + " the server", tx, 15, alpha(accent, k));
         }
         ctx.getMatrices().popMatrix();
      }
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Playtime Tracker

   static final Opt PT_TODAY = Opt.bool(PLAYTIME, "pt.today", "Today", true);
   static final Opt PT_SESSION = Opt.bool(PLAYTIME, "pt.session", "This session", true);
   static final Opt PT_WEEK = Opt.bool(PLAYTIME, "pt.week", "Last 7 days", false);
   static final Opt PT_COMPACT = Opt.bool(PLAYTIME, "pt.compact", "All on one line", false);
   static final Opt PT_BREAK = Opt.num(PLAYTIME, "pt.break", "Break reminder every", 0, 180, 60).fmt(v -> v == 0 ? "Off" : v + " min");

   static final Pos P_PLAY = pos("Playtime Tracker", PLAYTIME, 6, Pos.CENTER, MoreQol::playW, MoreQol::playH);

   /** Seconds played per day, by date (yyyy-mm-dd). */
   private static final Map<String, Integer> days = new HashMap<>();
   private static long lastTickMs, sessionMs, sinceBreakMs, bannerAt = -1L;
   private static int dirtyMs;
   private static final String DATA = "mm.data.pt.";

   static void load(Properties p) {
      days.clear();
      for (String k : p.stringPropertyNames()) {
         if (!k.startsWith(DATA)) continue;
         try {
            days.put(k.substring(DATA.length()), Integer.parseInt(p.getProperty(k)));
         } catch (NumberFormatException ignored) {
         }
      }
   }

   static void save(Properties p) {
      LocalDate keep = LocalDate.now().minusDays(14);
      for (Map.Entry<String, Integer> e : days.entrySet()) {
         try {
            if (LocalDate.parse(e.getKey()).isBefore(keep)) continue;
         } catch (Exception ex) {
            continue;
         }
         p.setProperty(DATA + e.getKey(), String.valueOf(e.getValue()));
      }
   }

   private static void tickPlaytime(MinecraftClient mc) {
      long t = now();
      long dt = lastTickMs == 0L ? 0L : Math.min(1000L, Math.max(0L, t - lastTickMs));
      lastTickMs = t;
      if (mc.world == null || mc.player == null) {
         if (sessionMs > 0L) VoidCyanClient.markConfigDirty();
         sessionMs = 0L;
         sinceBreakMs = 0L;
         return;
      }
      sessionMs += dt;
      sinceBreakMs += dt;
      String today = LocalDate.now().toString();
      // Whole seconds go into the day; the rest carries over
      dirtyMs += (int)dt;
      if (dirtyMs >= 1000) {
         int s = dirtyMs / 1000;
         dirtyMs -= s * 1000;
         days.merge(today, s, Integer::sum);
         if (on[PLAYTIME] && days.get(today) % 60 < s) VoidCyanClient.markConfigDirty();
      }
      if (on[PLAYTIME] && PT_BREAK.i() > 0 && sinceBreakMs >= PT_BREAK.i() * 60000L) {
         sinceBreakMs = 0L;
         bannerAt = t;
         sound("minecraft:block.note_block.chime", 0.9F, 0.7F);
      }
   }

   private static int todaySecs() {
      return days.getOrDefault(LocalDate.now().toString(), 0);
   }

   private static int weekSecs() {
      int s = 0;
      LocalDate d = LocalDate.now();
      for (int i = 0; i < 7; i++) s += days.getOrDefault(d.minusDays(i).toString(), 0);
      return s;
   }

   private static String dur(long secs) {
      long h = secs / 3600L, m = secs / 60L % 60L;
      if (h > 0L) return h + "h " + m + "m";
      if (m > 0L) return m + "m";
      return secs + "s";
   }

   private static List<String[]> playLines() {
      List<String[]> l = new ArrayList<>();
      if (PT_TODAY.b()) l.add(new String[]{"Today", dur(todaySecs())});
      if (PT_SESSION.b()) l.add(new String[]{"Session", dur(sessionMs / 1000L)});
      if (PT_WEEK.b()) l.add(new String[]{"7 days", dur(weekSecs())});
      if (l.isEmpty()) l.add(new String[]{"Playtime", dur(todaySecs())});
      return l;
   }

   private static String compactLine(List<String[]> l) {
      StringBuilder sb = new StringBuilder();
      for (String[] s : l) {
         if (sb.length() > 0) sb.append("  ·  ");
         sb.append(s[0]).append(' ').append(s[1]);
      }
      return sb.toString();
   }

   private static int playW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      List<String[]> l = playLines();
      if (PT_COMPACT.b()) return mc.textRenderer.getWidth(compactLine(l)) + 10;
      int lw = 0, vw = 0;
      for (String[] s : l) {
         lw = Math.max(lw, mc.textRenderer.getWidth(s[0]));
         vw = Math.max(vw, mc.textRenderer.getWidth(s[1]));
      }
      return lw + vw + 22;
   }

   private static int playH() {
      return PT_COMPACT.b() ? 18 : playLines().size() * 11 + 8;
   }

   private static void drawPlay(DrawContext ctx, MinecraftClient mc, boolean editor) {
      List<String[]> l = playLines();
      at(ctx, P_PLAY);
      int w = playW(), h = playH();
      panel(ctx, w, h);
      if (PT_COMPACT.b()) {
         ctx.drawTextWithShadow(mc.textRenderer, compactLine(l), 5, 5, 0xFFFFFFFF);
      } else {
         for (int i = 0; i < l.size(); i++) {
            int y = 5 + i * 11;
            ctx.drawTextWithShadow(mc.textRenderer, l.get(i)[0], 5, y, 0xFF9AA4B0);
            String v = l.get(i)[1];
            ctx.drawTextWithShadow(mc.textRenderer, v, w - 5 - mc.textRenderer.getWidth(v), y, 0xFFFFFFFF);
         }
      }
      VoidCyanClient.resetScale(ctx);
   }

   /** The last seven days as bars, today on the right. */
   private static void drawWeekBars(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      LocalDate d = LocalDate.now();
      int[] v = new int[7];
      int max = 60;
      for (int i = 0; i < 7; i++) {
         v[i] = days.getOrDefault(d.minusDays(6 - i).toString(), 0);
         max = Math.max(max, v[i]);
      }
      int bw = Math.max(4, (w - 6 * 4) / 7), barTop = y + 2, barBottom = y + h - 11;
      for (int i = 0; i < 7; i++) {
         int bx = x + i * (bw + 4);
         int bh = Math.round((barBottom - barTop) * v[i] / (float)max);
         ctx.fill(bx, barTop, bx + bw, barBottom, 0x20FFFFFF);
         if (bh > 0) ctx.fill(bx, barBottom - bh, bx + bw, barBottom, i == 6 ? theme() : alpha(theme(), 0.55F));
         String day = d.minusDays(6 - i).getDayOfWeek().getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH);
         ctx.drawCenteredTextWithShadow(mc.textRenderer, day, bx + bw / 2, barBottom + 2, i == 6 ? 0xFFFFFFFF : 0xFF9AA4B0);
      }
   }

   private static void drawBreakBanner(DrawContext ctx, MinecraftClient mc) {
      if (bannerAt < 0L) return;
      long age = now() - bannerAt;
      if (age > 8000L) {
         bannerAt = -1L;
         return;
      }
      float k = Math.min(1.0F, age / 300.0F) * Math.min(1.0F, (8000L - age) / 500.0F);
      String a = "You've been playing for " + dur(PT_BREAK.i() * 60L);
      String b = "A short break is a good idea";
      int w = Math.max(mc.textRenderer.getWidth(a), mc.textRenderer.getWidth(b)) + 20;
      int x = (ctx.getScaledWindowWidth() - w) / 2, y = 14 - Math.round((1.0F - k) * 10.0F);
      ctx.fill(x, y, x + w, y + 30, alpha(0xE0101418, k));
      ctx.fill(x, y, x + w, y + 1, alpha(theme(), k));
      ctx.fill(x, y + 29, x + w, y + 30, alpha(theme(), k));
      ctx.drawCenteredTextWithShadow(mc.textRenderer, a, x + w / 2, y + 6, alpha(0xFFFFFFFF, k));
      ctx.drawCenteredTextWithShadow(mc.textRenderer, b, x + w / 2, y + 17, alpha(0xFF9AA4B0, k));
   }
}
