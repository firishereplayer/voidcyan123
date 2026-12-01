package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.cosmetic.CosmeticRelay;
import com.voidcyan.client.cosmetic.SkinChanger;
import com.voidcyan.client.social.FriendManager;
import com.voidcyan.client.social.FriendManager.Status;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Friends tab: your friends with who's online, a chat with each one, friend requests (sent through the online relay),
 * adding players from your server, and settings. Click areas are recorded while drawing.
 */
public final class FriendsPanel {
   private record Hit(int x, int y, int w, int h, Runnable action) {
   }

   /** A one-line text box. */
   private static final class Field {
      String text = "";
      final int max;
      final String hint;
      final boolean nameOnly;

      Field(int max, String hint, boolean nameOnly) {
         this.max = max;
         this.hint = hint;
         this.nameOnly = nameOnly;
      }

      void type(String s) {
         for (int i = 0; i < s.length() && this.text.length() < this.max; i++) {
            char ch = s.charAt(i);
            if (ch < 32 || ch == '§') continue;
            if (this.nameOnly && !(Character.isLetterOrDigit(ch) && ch < 128 || ch == '_' || ch == '.')) continue;
            this.text += ch;
         }
      }
   }

   /** Smooth scrolling for one area. */
   private static final class Scroll {
      float pos, target;
      int max, x, y, w, h;

      void set(int x, int y, int w, int h, int content) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.max = Math.max(0, content - h);
         this.target = Math.max(0, Math.min(this.max, this.target));
         this.pos += (this.target - this.pos) * 0.35F;
         if (Math.abs(this.target - this.pos) < 0.5F) this.pos = this.target;
         this.pos = Math.max(0, Math.min(this.max, this.pos));
      }

      boolean scroll(double mx, double my, double amount) {
         if (this.max <= 0 || !GuiStyle.inRect(mx, my, this.x, this.y, this.w, this.h)) return false;
         this.target = Math.max(0, Math.min(this.max, this.target - (float)amount * 24.0F));
         return true;
      }
   }

   private static final String[] VIEWS = {"Friends", "Invites", "Add Friend", "Settings"};
   private static final int V_FRIENDS = 0, V_REQUESTS = 1, V_ADD = 2, V_SETTINGS = 3;
   private static final int GREEN = 0x5BE37D, GRAY = 0x8A8F9C, RED = 0xFF5A5A, GOLD = 0xFFC94A;
   private static final Identifier STEVE = Identifier.ofVanilla("textures/entity/player/wide/steve.png");

   private final List<Hit> hits = new ArrayList<>();
   private final Field search = new Field(20, "Search friends...", false);
   private final Field addName = new Field(20, "Player name", true);
   private final Field chatInput = new Field(FriendManager.MAX_MESSAGE, "Message...", false);
   private Field focus = null;
   private final Scroll listScroll = new Scroll(), chatScroll = new Scroll(), mainScroll = new Scroll();
   private int view = V_FRIENDS;
   private String selected = null;
   private String notice = "";
   private boolean noticeBad = false;
   private long noticeAt = 0L;
   private String removeArm = null;
   private long removeArmAt = 0L;
   private float viewAnim = 0.0F;
   private long lastNanos = 0L;
   /** Chat scrolled up from the bottom by this much (0 = newest messages showing). */
   private float chatUp = 0.0F, chatUpTarget = 0.0F;
   private int chatMax = 0, chatX, chatY, chatW, chatH;

   private TextRenderer tr() {
      return MinecraftClient.getInstance().textRenderer;
   }

   private void say(String s, boolean bad) {
      this.notice = s == null ? "" : s;
      this.noticeBad = bad;
      this.noticeAt = System.currentTimeMillis();
   }

   private boolean noticing() {
      return !this.notice.isEmpty() && System.currentTimeMillis() - this.noticeAt < 5000L;
   }

   /** Opens the requests list (from the chat button or a command). */
   public void showRequests() {
      this.view = V_REQUESTS;
   }

   // ---------------- rendering ----------------

   public void render(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, float alpha) {
      this.hits.clear();
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.min(0.1F, (now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      this.viewAnim = Math.min(1.0F, this.viewAnim + dt * 6.0F);
      int a = (int)(alpha * 255.0F);
      if (a <= 8) return;
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      if (this.removeArm != null && System.currentTimeMillis() - this.removeArmAt > 3000L) this.removeArm = null;

      // Next to the title: how many are online, and the relay
      int online = FriendManager.onlineCount();
      String count = online + " / " + FriendManager.friends.size() + " online";
      int cw = tr().getWidth(count) + 20;
      GuiStyle.roundedRect(c, x + w - cw, y - 22, cw, 16, 8, (int)(a * 0.22F) << 24 | primary);
      dot(c, x + w - cw + 7, y - 17, online > 0 ? GREEN : GRAY, a);
      GuiStyle.text(c, tr(), count, x + w - cw + 13, y - 18, a << 24 | 0xFFFFFF);
      boolean up = FriendManager.relayUp();
      String relay = !CosmeticRelay.enabled ? "Relay off" : up ? "Relay connected" : "Connecting...";
      int rw = tr().getWidth(relay) + 20;
      int rx = x + w - cw - 6 - rw;
      GuiStyle.roundedRect(c, rx, y - 22, rw, 16, 8, (int)(a * 0.10F) << 24 | 0xFFFFFF);
      dot(c, rx + 7, y - 17, !CosmeticRelay.enabled ? RED : up ? GREEN : GOLD, a);
      GuiStyle.text(c, tr(), relay, rx + 13, y - 18, (int)(a * 0.8F) << 24 | 0xFFFFFF);
      if (!CosmeticRelay.enabled) this.hits.add(new Hit(rx, y - 22, rw, 16, () -> this.view = V_SETTINGS));

      // View tabs
      int tx = x;
      for (int i = 0; i < VIEWS.length; i++) {
         String label = VIEWS[i];
         int badge = i == V_REQUESTS ? inviteCount() : i == V_FRIENDS ? FriendManager.unreadTotal() : 0;
         int tw = tr().getWidth(label) + 18 + (badge > 0 ? tr().getWidth(String.valueOf(badge)) + 10 : 0);
         boolean sel = i == this.view;
         boolean hov = !sel && GuiStyle.inRect(mouseX, mouseY, tx, y, tw, 18);
         GuiStyle.roundedRect(c, tx, y, tw, 18, 9, sel ? (int)(a * 0.9F) << 24 | primary : (int)(a * (hov ? 0.22F : 0.10F)) << 24 | 0xFFFFFF);
         int fg = sel ? a << 24 | dark(primary) : (int)(a * (hov ? 0.95F : 0.7F)) << 24 | 0xFFFFFF;
         c.drawText(tr(), Text.literal(label), tx + 9, y + 5, fg, !sel && GuiLook.textShadow);
         if (badge > 0) {
            String b = String.valueOf(badge);
            int bw = tr().getWidth(b) + 6;
            int bx = tx + tw - bw - 5;
            GuiStyle.roundedRect(c, bx, y + 4, bw, 10, 5, a << 24 | (sel ? 0xFFFFFF : RED));
            c.drawText(tr(), Text.literal(b), bx + 3, y + 5, a << 24 | (sel ? dark(primary) : 0xFFFFFF), false);
         }
         final int v = i;
         this.hits.add(new Hit(tx, y, tw, 18, () -> {
            if (this.view != v) this.viewAnim = 0.0F;
            this.view = v;
            this.focus = null;
            this.mainScroll.target = this.mainScroll.pos = 0;
         }));
         tx += tw + 5;
      }

      int top = y + 26;
      float k = 1.0F - (1.0F - this.viewAnim) * (1.0F - this.viewAnim);
      int va = (int)(a * k);
      if (va <= 8) return;
      switch (this.view) {
         case V_FRIENDS -> this.renderFriends(c, x, top, w, bottom, mouseX, mouseY, va, primary);
         case V_REQUESTS -> this.renderRequests(c, x, top, w, bottom, mouseX, mouseY, va, primary);
         case V_ADD -> this.renderAdd(c, x, top, w, bottom, mouseX, mouseY, va, primary);
         default -> this.renderSettings(c, x, top, w, bottom, mouseX, mouseY, va, primary);
      }
   }

   // ---- Friends: the list on the left, the selected friend and your chat on the right ----

   private List<String> sortedFriends() {
      List<String> list = new ArrayList<>();
      String q = this.search.text.trim().toLowerCase();
      for (String f : FriendManager.friends) {
         if (f.isBlank()) continue;
         if (q.isEmpty() || f.toLowerCase().contains(q)) list.add(f);
      }
      list.sort(Comparator.<String>comparingInt(f -> FriendManager.meta(f).fav ? 0 : 1)
         .thenComparingInt(f -> FriendManager.status(f).ordinal())
         .thenComparing(String.CASE_INSENSITIVE_ORDER));
      return list;
   }

   private void renderFriends(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, int a, int primary) {
      int listW = Math.max(150, Math.min(230, (int)(w * 0.4F)));
      this.area(x, listW);
      List<String> list = this.sortedFriends();
      if (this.selected != null && !FriendManager.isFriend(this.selected)) this.selected = null;
      if (this.selected == null && !list.isEmpty()) this.selected = list.get(0);

      // Left: search and the list
      panel(c, x, y, listW, bottom - y, a, primary);
      this.field(c, this.search, x + 6, y + 6, listW - 12, 18, mouseX, mouseY, a, primary, true);
      int ly = y + 30;
      int rowH = 30;
      this.listScroll.set(x, ly, listW, bottom - 4 - ly, list.size() * (rowH + 2));
      c.enableScissor(x, ly, x + listW, bottom - 4);
      int ry = ly - Math.round(this.listScroll.pos);
      for (String f : list) {
         if (ry + rowH > ly && ry < bottom) this.friendRow(c, f, x + 4, ry, listW - 8, rowH, mouseX, mouseY, a, primary, ly, bottom - 4);
         ry += rowH + 2;
      }
      c.disableScissor();
      if (list.isEmpty()) {
         String msg = FriendManager.friends.isEmpty() ? "No friends yet" : "No one matches";
         GuiStyle.textCentered(c, tr(), msg, x + listW / 2, ly + 14, (int)(a * 0.55F) << 24 | 0xFFFFFF);
         if (FriendManager.friends.isEmpty()) {
            this.button(c, "Add a friend", x + listW / 2 - 40, ly + 30, 80, 18, true, true, mouseX, mouseY, a, primary, () -> this.view = V_ADD);
         }
      }
      GuiStyle.scrollbar(c, x + listW - 5, ly, bottom - 4 - ly, Math.round(this.listScroll.pos), this.listScroll.max, primary, a / 255.0F);

      // Right: the selected friend
      int dx = x + listW + 8, dw = w - listW - 8;
      panel(c, dx, y, dw, bottom - y, a, primary);
      this.area(dx, dw);
      if (this.selected == null) {
         int cy = y + (bottom - y) / 2 - 30;
         VcIcons.draw(c, VcIcons.PEOPLE, dx + dw / 2 - 12, cy, 24, (int)(a * 0.6F) << 24 | primary);
         GuiStyle.textCentered(c, tr(), "Your friends show up here", dx + dw / 2, cy + 32, a << 24 | 0xFFFFFF);
         this.small(c, "See when they're online, chat and play chess with them", dx + dw / 2, cy + 46, (int)(a * 0.55F) << 24 | 0xFFFFFF, true);
         this.button(c, "Add Friend", dx + dw / 2 - 45, cy + 62, 90, 20, true, true, mouseX, mouseY, a, primary, () -> this.view = V_ADD);
         return;
      }
      this.renderDetail(c, this.selected, dx, y, dw, bottom, mouseX, mouseY, a, primary);
   }

   private void friendRow(DrawContext c, String f, int x, int y, int w, int h, int mouseX, int mouseY, int a, int primary, int clipTop, int clipBottom) {
      boolean sel = f.equalsIgnoreCase(this.selected);
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, h) && mouseY >= clipTop && mouseY < clipBottom;
      Status st = FriendManager.status(f);
      if (sel) {
         GuiStyle.roundedRect(c, x, y, w, h, 6, (int)(a * 0.22F) << 24 | primary);
         GuiStyle.roundedRect(c, x, y + 6, 2, h - 12, 1, a << 24 | primary);
      } else if (hov) {
         GuiStyle.roundedRect(c, x, y, w, h, 6, (int)(a * 0.07F) << 24 | 0xFFFFFF);
      }
      head(c, f, x + 6, y + 6, 18, a, st == Status.OFFLINE);
      dot(c, x + 21, y + 21, statusColor(st), a, true);
      boolean fav = FriendManager.meta(f).fav;
      int nx = x + 30;
      if (fav) {
         GuiStyle.text(c, tr(), "★", nx, y + 5, a << 24 | GOLD);
         nx += tr().getWidth("★") + 3;
      }
      int unread = FriendManager.unread(f);
      int badgeW = unread > 0 ? tr().getWidth(String.valueOf(unread)) + 8 : 0;
      String name = tr().trimToWidth(f, w - (nx - x) - 6 - badgeW);
      GuiStyle.text(c, tr(), name, nx, y + 5, (int)(a * (st == Status.OFFLINE ? 0.75F : 1.0F)) << 24 | 0xFFFFFF);
      this.small(c, statusText(f, st), x + 30, y + 17, (int)(a * 0.85F) << 24 | (st == Status.OFFLINE ? GRAY : statusColor(st)), false);
      if (unread > 0) {
         String b = String.valueOf(unread);
         GuiStyle.roundedRect(c, x + w - badgeW - 5, y + 9, badgeW, 11, 5, a << 24 | primary);
         c.drawText(tr(), Text.literal(b), x + w - badgeW - 1, y + 11, a << 24 | dark(primary), false);
      }
      if (mouseY >= clipTop && mouseY < clipBottom) {
         this.hits.add(new Hit(x, Math.max(y, clipTop), w, Math.min(y + h, clipBottom) - Math.max(y, clipTop), () -> {
            if (!f.equalsIgnoreCase(this.selected)) {
               this.selected = f;
               this.chatUp = this.chatUpTarget = 0.0F;
               this.removeArm = null;
            }
         }));
      }
   }

   private void renderDetail(DrawContext c, String f, int x, int y, int w, int bottom, int mouseX, int mouseY, int a, int primary) {
      this.area(x, w);
      Status st = FriendManager.status(f);
      boolean vc = FriendManager.onVoidCyan(f);
      FriendManager.Meta meta = FriendManager.meta(f);
      FriendManager.viewingChat(f);

      // Header: head, name, status, since
      int hx = x + 10, hy = y + 10;
      GuiStyle.roundedRect(c, hx - 2, hy - 2, 36, 36, 6, (int)(a * 0.35F) << 24 | (st == Status.OFFLINE ? 0x30303A : primary));
      head(c, f, hx, hy, 32, a, false);
      int nx = hx + 42;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(nx, hy + 1);
      c.getMatrices().scale(1.25F, 1.25F);
      GuiStyle.text(c, tr(), f, 0, 0, a << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
      if (meta.fav) GuiStyle.text(c, tr(), "★", nx + Math.round(tr().getWidth(f) * 1.25F) + 4, hy + 2, a << 24 | GOLD);
      dot(c, nx + 3, hy + 18, statusColor(st), a);
      String line = switch (st) {
         case IN_SERVER -> vc ? "In your server, using VoidCyan" : "In your server";
         case ONLINE -> "Online with VoidCyan";
         case OFFLINE -> "Offline";
      };
      GuiStyle.text(c, tr(), line, nx + 9, hy + 14, a << 24 | (st == Status.OFFLINE ? GRAY : statusColor(st)));
      String since = FriendManager.since(meta.since);
      if (!since.isEmpty()) this.small(c, "Friends since " + since, nx, hy + 26, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
      PlayerListEntry entry = FriendManager.serverEntry(f);
      if (entry != null) {
         String ping = entry.getLatency() + " ms";
         this.small(c, ping, x + w - 10 - this.smallWidth(c, ping), hy + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
      }

      // Actions
      int by = hy + 42;
      int bx = hx;
      bx += this.button(c, "Chess", bx, by, 0, 18, vc, true, mouseX, mouseY, a, primary, () -> {
         com.voidcyan.client.chess.ChessNet.invite(f, 0, 3);
         MinecraftClient.getInstance().setScreen(new ChessScreen(MinecraftClient.getInstance().currentScreen));
      }) + 4;
      bx += this.button(c, meta.fav ? "★ Favorite" : "☆ Favorite", bx, by, 0, 18, true, false, mouseX, mouseY, a, primary, () -> FriendManager.toggleFavorite(f)) + 4;
      boolean armed = f.equalsIgnoreCase(this.removeArm);
      this.dangerButton(c, armed ? "Click again to remove" : "Remove", bx, by, armed, mouseX, mouseY, a, () -> {
         if (f.equalsIgnoreCase(this.removeArm)) {
            FriendManager.remove(f);
            this.say("Removed " + f, false);
            this.removeArm = null;
            this.selected = null;
         } else {
            this.removeArm = f;
            this.removeArmAt = System.currentTimeMillis();
         }
      });

      // Chat
      int cx = x + 8, cy = by + 26, cwid = w - 16;
      int inputH = 20;
      int chatBottom = bottom - 8 - inputH - 6;
      GuiStyle.roundedRect(c, cx, cy, cwid, chatBottom - cy, 6, (int)(a * 0.35F) << 24 | GuiStyle.pal(0x0A0810));
      this.renderChat(c, f, cx, cy, cwid, chatBottom - cy, a, primary, st, vc);

      // Message box
      int iy = bottom - 8 - inputH;
      int sendW = 46;
      boolean canSend = vc && FriendManager.relayUp();
      this.field(c, this.chatInput, cx, iy, cwid - sendW - 4, inputH, mouseX, mouseY, canSend ? a : (int)(a * 0.5F), primary, canSend);
      this.button(c, "Send", cx + cwid - sendW, iy, sendW, inputH, canSend && !this.chatInput.text.isBlank(), true, mouseX, mouseY, a, primary, this::sendChat);
      if (this.noticing() && this.view == V_FRIENDS) {
         int nw = tr().getWidth(this.notice) + 12;
         GuiStyle.roundedRect(c, cx + cwid / 2 - nw / 2, iy - 18, nw, 14, 7, (int)(a * 0.85F) << 24 | (this.noticeBad ? 0x5A1E24 : 0x1E3A2A));
         GuiStyle.textCentered(c, tr(), this.notice, cx + cwid / 2, iy - 15, a << 24 | 0xFFFFFF);
      }
   }

   private void renderChat(DrawContext c, String f, int x, int y, int w, int h, int a, int primary, Status st, boolean vc) {
      List<FriendManager.Message> msgs = FriendManager.chat(f);
      this.chatX = x;
      this.chatY = y;
      this.chatW = w;
      this.chatH = h;
      if (msgs.isEmpty()) {
         int my = y + h / 2 - 10;
         String top, sub;
         if (vc) {
            top = "Say hi to " + f + "!";
            sub = "Messages go through the online relay and aren't saved";
         } else if (st == Status.IN_SERVER) {
            top = f + " isn't using VoidCyan";
            sub = "Messages and chess only reach friends who have VoidCyan";
         } else {
            top = f + " is offline";
            sub = "You can message them when they're online with VoidCyan";
         }
         GuiStyle.textCentered(c, tr(), top, x + w / 2, my, (int)(a * 0.75F) << 24 | 0xFFFFFF);
         this.small(c, sub, x + w / 2, my + 13, (int)(a * 0.45F) << 24 | 0xFFFFFF, true);
         this.chatMax = 0;
         return;
      }
      // Lay the bubbles out from the bottom up
      int bubbleMax = Math.max(60, (int)(w * 0.72F));
      List<List<OrderedText>> wrapped = new ArrayList<>();
      int total = 6;
      for (FriendManager.Message m : msgs) {
         List<OrderedText> lines = tr().wrapLines(Text.literal(m.text()), bubbleMax - 12);
         wrapped.add(lines);
         total += lines.size() * 10 + 8 + 4;
      }
      this.chatMax = Math.max(0, total - h);
      this.chatUpTarget = Math.max(0, Math.min(this.chatMax, this.chatUpTarget));
      this.chatUp += (this.chatUpTarget - this.chatUp) * 0.35F;
      c.enableScissor(x, y + 2, x + w, y + h - 2);
      int by = y + h - 6 + Math.round(this.chatUp);
      for (int i = msgs.size() - 1; i >= 0; i--) {
         FriendManager.Message m = msgs.get(i);
         List<OrderedText> lines = wrapped.get(i);
         int bh = lines.size() * 10 + 8;
         by -= bh;
         if (by < y + h && by + bh > y) {
            int tw = 0;
            for (OrderedText t : lines) tw = Math.max(tw, tr().getWidth(t));
            int bw = tw + 12;
            int bx = m.mine() ? x + w - 6 - bw : x + 6;
            GuiStyle.roundedRect(c, bx, by, bw, bh, 7, m.mine() ? (int)(a * 0.85F) << 24 | primary : (int)(a * 0.9F) << 24 | GuiStyle.pal(0x2A2633));
            int ty = by + 4;
            for (OrderedText t : lines) {
               c.drawText(tr(), t, bx + 6, ty, a << 24 | (m.mine() ? dark(primary) : 0xFFFFFF), false);
               ty += 10;
            }
         }
         by -= 4;
      }
      c.disableScissor();
      if (this.chatMax > 0) GuiStyle.scrollbar(c, x + w - 4, y + 2, h - 4, this.chatMax - Math.round(this.chatUp), this.chatMax, primary, a / 255.0F);
   }

   private void sendChat() {
      if (this.selected == null) return;
      String err = FriendManager.message(this.selected, this.chatInput.text);
      if (err != null) {
         this.say(err, true);
      } else {
         this.chatInput.text = "";
         this.chatUp = this.chatUpTarget = 0.0F;
      }
      this.focus = this.chatInput;
   }

   // ---- Requests ----

   private void renderRequests(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, int a, int primary) {
      this.area(x, w);
      int content = 0;
      this.mainScroll.set(x, y, w, bottom - y, this.requestsHeight());
      c.enableScissor(x, y, x + w + 4, bottom);
      int ry = y - Math.round(this.mainScroll.pos);
      int top = ry;

      if (!CosmeticRelay.enabled) {
         ry = this.relayBanner(c, x, ry, w, mouseX, mouseY, a, primary) + 8;
      }
      ry = this.renderChessInvites(c, x, ry, w, mouseX, mouseY, a, primary);
      ry += 10;
      ry = this.sectionTitle(c, "Friend requests", FriendManager.incoming.size(), x, ry, a, primary);
      if (FriendManager.incoming.isEmpty()) {
         this.small(c, FriendManager.allowRequests ? "No requests right now. When a VoidCyan player adds you, it shows up here." : "Friend requests are turned off (Settings).",
            x + 4, ry + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
         ry += 18;
      }
      for (FriendManager.Request r : new ArrayList<>(FriendManager.incoming)) {
         this.card(c, x, ry, w, 34, mouseX, mouseY, a, primary);
         head(c, r.name, x + 8, ry + 7, 20, a, false);
         GuiStyle.text(c, tr(), r.name, x + 36, ry + 7, a << 24 | 0xFFFFFF);
         this.small(c, "wants to be your friend · " + FriendManager.ago(r.at), x + 36, ry + 19, (int)(a * 0.55F) << 24 | 0xFFFFFF, false);
         int bx = x + w - 8;
         int bw = tr().getWidth("Block") + 12;
         bx -= bw;
         this.button(c, "Block", bx, ry + 8, bw, 18, true, false, mouseX, mouseY, a, primary, () -> {
            FriendManager.block(r.name);
            this.say("Blocked " + r.name, false);
         });
         bw = tr().getWidth("Decline") + 14;
         bx -= bw + 4;
         this.button(c, "Decline", bx, ry + 8, bw, 18, true, false, mouseX, mouseY, a, primary, () -> FriendManager.decline(r.name));
         bw = tr().getWidth("Accept") + 16;
         bx -= bw + 4;
         this.button(c, "Accept", bx, ry + 8, bw, 18, true, true, mouseX, mouseY, a, primary, () -> {
            FriendManager.accept(r.name);
            this.selected = r.name;
            this.say("You and " + r.name + " are now friends", false);
         });
         ry += 38;
      }
      ry += 10;
      ry = this.sectionTitle(c, "Sent", FriendManager.outgoing.size(), x, ry, a, primary);
      if (FriendManager.outgoing.isEmpty()) {
         this.small(c, "Requests you send wait here until they're accepted.", x + 4, ry + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
         ry += 18;
      }
      for (FriendManager.Request r : new ArrayList<>(FriendManager.outgoing)) {
         this.card(c, x, ry, w, 34, mouseX, mouseY, a, primary);
         boolean vc = FriendManager.onVoidCyan(r.name);
         head(c, r.name, x + 8, ry + 7, 20, a, !vc);
         GuiStyle.text(c, tr(), r.name, x + 36, ry + 7, a << 24 | 0xFFFFFF);
         String st = vc ? "Delivered, waiting for them to accept" : "Sends when " + r.name + " is online with VoidCyan";
         dot(c, x + 39, ry + 22, vc ? GREEN : GOLD, a);
         this.small(c, st + " · sent " + FriendManager.ago(r.at), x + 45, ry + 19, (int)(a * 0.55F) << 24 | 0xFFFFFF, false);
         int bw = tr().getWidth("Cancel") + 14;
         this.button(c, "Cancel", x + w - 8 - bw, ry + 8, bw, 18, true, false, mouseX, mouseY, a, primary, () -> FriendManager.cancel(r.name));
         ry += 38;
      }
      content = ry - top;
      c.disableScissor();
      GuiStyle.scrollbar(c, x + w + 2, y, bottom - y, Math.round(this.mainScroll.pos), this.mainScroll.max, primary, a / 255.0F);
      if (this.noticing()) this.noticeBar(c, x, w, bottom, a);
   }

   /** Everything waiting on you: friend requests and chess invites (the Invites badge). */
   public static int inviteCount() {
      return FriendManager.incoming.size() + com.voidcyan.client.chess.ChessNet.INVITES.size();
   }

   private static String timeLabel(long ms, long inc) {
      if (ms <= 0L) return "No clock";
      String base = ms % 60_000L == 0L ? ms / 60_000L + " min" : ms / 1000L + "s";
      return inc > 0L ? ms / 60_000L + " | " + inc / 1000L : base;
   }

   private int chessInvitesHeight() {
      int n = com.voidcyan.client.chess.ChessNet.INVITES.size();
      int h = 18 + (n == 0 ? 18 : n * 38);
      if (com.voidcyan.client.chess.ChessNet.pendingTo != null) h += 38;
      return h + 10;
   }

   /** Chess invites you got (Play / Decline) and the one you sent (Cancel). Returns the y below them. */
   private int renderChessInvites(DrawContext c, int x, int ry, int w, int mouseX, int mouseY, int a, int primary) {
      List<com.voidcyan.client.chess.ChessNet.Invite> invites = new ArrayList<>(com.voidcyan.client.chess.ChessNet.INVITES);
      ry = this.sectionTitle(c, "Chess invites", invites.size(), x, ry, a, primary);
      if (invites.isEmpty() && com.voidcyan.client.chess.ChessNet.pendingTo == null) {
         this.small(c, com.voidcyan.client.chess.ChessNet.acceptInvites ? "No chess invites. Challenge a friend with the Chess button on their profile."
            : "Chess invites are turned off in the Chess settings.", x + 4, ry + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
         ry += 18;
      }
      long now = System.currentTimeMillis();
      for (com.voidcyan.client.chess.ChessNet.Invite inv : invites) {
         this.card(c, x, ry, w, 34, mouseX, mouseY, a, primary);
         head(c, inv.from(), x + 8, ry + 7, 20, a, false);
         GuiStyle.text(c, tr(), inv.from(), x + 36, ry + 7, a << 24 | 0xFFFFFF);
         // Their color is what the inviter plays; you get the other one
         String you = -inv.theirColor() == com.voidcyan.client.chess.ChessGame.WHITE ? "White" : "Black";
         long left = Math.max(0L, 90L - (now - inv.at()) / 1000L);
         dot(c, x + 39, ry + 22, you.equals("White") ? 0xF2F2F2 : 0x3A3A44, a, true);
         this.small(c, "chess · you play " + you + " · " + timeLabel(inv.timeMs(), inv.incMs()) + " · expires in " + left + "s", x + 45, ry + 19,
            (int)(a * 0.55F) << 24 | 0xFFFFFF, false);
         int bx = x + w - 8;
         int bw = tr().getWidth("Decline") + 14;
         bx -= bw;
         this.button(c, "Decline", bx, ry + 8, bw, 18, true, false, mouseX, mouseY, a, primary, () -> {
            com.voidcyan.client.chess.ChessNet.decline(inv);
            this.say("Declined " + inv.from() + "'s chess game", false);
         });
         bw = tr().getWidth("Play") + 18;
         bx -= bw + 4;
         this.button(c, "Play", bx, ry + 8, bw, 18, true, true, mouseX, mouseY, a, primary, () -> {
            com.voidcyan.client.chess.ChessNet.accept(inv);
            MinecraftClient.getInstance().setScreen(new ChessScreen(MinecraftClient.getInstance().currentScreen));
         });
         ry += 38;
      }
      String to = com.voidcyan.client.chess.ChessNet.pendingTo;
      if (to != null) {
         this.card(c, x, ry, w, 34, mouseX, mouseY, a, primary);
         head(c, to, x + 8, ry + 7, 20, a, false);
         GuiStyle.text(c, tr(), to, x + 36, ry + 7, a << 24 | 0xFFFFFF);
         dot(c, x + 39, ry + 22, GOLD, a);
         this.small(c, "Your chess invite · waiting for them to answer", x + 45, ry + 19, (int)(a * 0.55F) << 24 | 0xFFFFFF, false);
         int bw = tr().getWidth("Cancel") + 14;
         this.button(c, "Cancel", x + w - 8 - bw, ry + 8, bw, 18, true, false, mouseX, mouseY, a, primary, com.voidcyan.client.chess.ChessNet::cancelInvite);
         int ow = tr().getWidth("Open Board") + 14;
         this.button(c, "Open Board", x + w - 12 - bw - ow, ry + 8, ow, 18, true, false, mouseX, mouseY, a, primary,
            () -> MinecraftClient.getInstance().setScreen(new ChessScreen(MinecraftClient.getInstance().currentScreen)));
         ry += 38;
      }
      return ry;
   }

   private int requestsHeight() {
      int h = this.chessInvitesHeight() + (CosmeticRelay.enabled ? 0 : 48) + 18 + (FriendManager.incoming.isEmpty() ? 18 : FriendManager.incoming.size() * 38) + 10 + 18
         + (FriendManager.outgoing.isEmpty() ? 18 : FriendManager.outgoing.size() * 38);
      return h + 8;
   }

   // ---- Add Friend ----

   private void renderAdd(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, int a, int primary) {
      this.area(x, w);
      List<String> players = FriendManager.serverPlayerNames();
      int cols = w >= 420 ? 3 : w >= 270 ? 2 : 1;
      int rows = (players.size() + cols - 1) / cols;
      this.mainScroll.set(x, y, w, bottom - y, 130 + Math.max(1, rows) * 32 + (CosmeticRelay.enabled ? 0 : 48));
      c.enableScissor(x, y, x + w + 4, bottom);
      int ry = y - Math.round(this.mainScroll.pos);
      if (!CosmeticRelay.enabled) ry = this.relayBanner(c, x, ry, w, mouseX, mouseY, a, primary) + 8;

      // Send a request by name
      panel(c, x, ry, w, 86, a, primary);
      GuiStyle.text(c, tr(), "Send a friend request", x + 10, ry + 9, a << 24 | 0xFFFFFF);
      this.small(c, "They get it right away if they're online with VoidCyan, otherwise as soon as they come online.", x + 10, ry + 21,
         (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
      int fy = ry + 34;
      int sendW = tr().getWidth("Send Request") + 18;
      int directW = tr().getWidth("Add Without Request") + 16;
      int fw = Math.max(80, w - 20 - sendW - directW - 8);
      this.field(c, this.addName, x + 10, fy, fw, 20, mouseX, mouseY, a, primary, true);
      this.button(c, "Send Request", x + 10 + fw + 4, fy, sendW, 20, !this.addName.text.isBlank(), true, mouseX, mouseY, a, primary, this::sendRequest);
      this.button(c, "Add Without Request", x + 10 + fw + 8 + sendW, fy, directW, 20, !this.addName.text.isBlank(), false, mouseX, mouseY, a, primary, () -> {
         String out = FriendManager.addDirect(this.addName.text);
         this.say(out, !out.startsWith("Added"));
         if (out.startsWith("Added")) this.addName.text = "";
      });
      if (this.noticing()) {
         this.small(c, this.notice, x + 10, fy + 27, a << 24 | (this.noticeBad ? 0xFF8080 : GREEN), false);
      } else {
         this.small(c, "\"Add Without Request\" is for players who don't use VoidCyan (no request, only you see it).", x + 10, fy + 27,
            (int)(a * 0.4F) << 24 | 0xFFFFFF, false);
      }
      ry += 96;

      // Players on this server
      ry = this.sectionTitle(c, "Players on this server", players.size(), x, ry, a, primary);
      if (players.isEmpty()) {
         this.small(c, MinecraftClient.getInstance().getNetworkHandler() == null ? "Join a server to see players you can add here." : "Nobody else is here right now.",
            x + 4, ry + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
      }
      int cardW = (w - (cols - 1) * 6) / cols;
      for (int i = 0; i < players.size(); i++) {
         String p = players.get(i);
         int px = x + i % cols * (cardW + 6);
         int py = ry + i / cols * 32;
         if (py + 28 < y || py > bottom) continue;
         this.card(c, px, py, cardW, 28, mouseX, mouseY, a, primary);
         head(c, p, px + 6, py + 6, 16, a, false);
         boolean vc = FriendManager.onVoidCyan(p);
         String label;
         boolean primaryBtn = true, enabled = true;
         Runnable act;
         if (FriendManager.isFriend(p)) {
            label = "Friends";
            enabled = false;
            act = () -> {
            };
         } else if (FriendManager.incomingFrom(p) != null) {
            label = "Accept";
            act = () -> {
               FriendManager.accept(p);
               this.say("You and " + p + " are now friends", false);
            };
         } else if (FriendManager.outgoingTo(p) != null) {
            label = "Sent";
            enabled = false;
            act = () -> {
            };
         } else if (vc) {
            label = "Request";
            act = () -> this.say(FriendManager.request(p), false);
         } else {
            label = "Add";
            primaryBtn = false;
            act = () -> this.say(FriendManager.addDirect(p), false);
         }
         int bw = tr().getWidth(label) + 14;
         int nameW = cardW - 30 - bw - 10;
         GuiStyle.text(c, tr(), tr().trimToWidth(p, nameW), px + 28, py + 5, a << 24 | 0xFFFFFF);
         this.small(c, vc ? "VoidCyan" : "Player", px + 28, py + 16, (int)(a * (vc ? 0.9F : 0.4F)) << 24 | (vc ? primary : 0xFFFFFF), false);
         this.button(c, label, px + cardW - bw - 5, py + 5, bw, 18, enabled, primaryBtn, mouseX, mouseY, a, primary, act);
      }
      c.disableScissor();
      GuiStyle.scrollbar(c, x + w + 2, y, bottom - y, Math.round(this.mainScroll.pos), this.mainScroll.max, primary, a / 255.0F);
   }

   private void sendRequest() {
      String out = FriendManager.request(this.addName.text);
      boolean ok = out.startsWith("Friend request sent") || out.startsWith("Request saved") || out.startsWith("You and") || out.startsWith("Already waiting");
      this.say(out, !ok);
      if (ok) this.addName.text = "";
   }

   // ---- Settings ----

   private void renderSettings(DrawContext c, int x, int y, int w, int bottom, int mouseX, int mouseY, int a, int primary) {
      this.area(x, w);
      int blockedH = FriendManager.blocked.isEmpty() ? 18 : FriendManager.blocked.size() * 28;
      this.mainScroll.set(x, y, w, bottom - y, 7 * 26 + 30 + blockedH + 50);
      c.enableScissor(x, y, x + w + 4, bottom);
      int ry = y - Math.round(this.mainScroll.pos);
      ry = this.toggleRow(c, x, ry, w, "Friend requests", "Let VoidCyan players send you requests", FriendManager.allowRequests,
         () -> FriendManager.allowRequests = !FriendManager.allowRequests, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Online alerts", "Pop-up when a friend comes online", FriendManager.onlineAlerts,
         () -> FriendManager.onlineAlerts = !FriendManager.onlineAlerts, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Join alerts", "Pop-up when a friend joins your server", FriendManager.joinAlerts,
         () -> FriendManager.joinAlerts = !FriendManager.joinAlerts, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Chat notifications", "Requests and messages also show in chat", FriendManager.chatNotify,
         () -> FriendManager.chatNotify = !FriendManager.chatNotify, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Green name tags", "Friends' names show in green above their heads", VoidCyanClient.isFriendGreenNameTagsEnabled,
         () -> VoidCyanClient.isFriendGreenNameTagsEnabled = !VoidCyanClient.isFriendGreenNameTagsEnabled, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Online Relay", "Needed for requests and messages; shares only your name and outfit", CosmeticRelay.enabled,
         () -> CosmeticRelay.enabled = !CosmeticRelay.enabled, mouseX, mouseY, a, primary);
      ry = this.toggleRow(c, x, ry, w, "Chess from friends only", "Only friends can challenge you to chess", com.voidcyan.client.chess.ChessNet.friendsOnly,
         () -> com.voidcyan.client.chess.ChessNet.friendsOnly = !com.voidcyan.client.chess.ChessNet.friendsOnly, mouseX, mouseY, a, primary);
      ry += 8;
      ry = this.sectionTitle(c, "Blocked players", FriendManager.blocked.size(), x, ry, a, primary);
      if (FriendManager.blocked.isEmpty()) {
         this.small(c, "Nobody. Blocked players can't send you requests or messages.", x + 4, ry + 2, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
         ry += 18;
      }
      for (String b : new ArrayList<>(FriendManager.blocked)) {
         this.card(c, x, ry, w, 24, mouseX, mouseY, a, primary);
         head(c, b, x + 6, ry + 4, 16, a, true);
         GuiStyle.text(c, tr(), b, x + 28, ry + 8, (int)(a * 0.8F) << 24 | 0xFFFFFF);
         int bw = tr().getWidth("Unblock") + 14;
         this.button(c, "Unblock", x + w - 6 - bw, ry + 3, bw, 18, true, false, mouseX, mouseY, a, primary, () -> FriendManager.unblock(b));
         ry += 28;
      }
      ry += 10;
      this.small(c, "In chat: /vcfriend add <name>, /vcfriend msg <name> <text>, /vcfriend list", x + 4, ry, (int)(a * 0.4F) << 24 | 0xFFFFFF, false);
      c.disableScissor();
      GuiStyle.scrollbar(c, x + w + 2, y, bottom - y, Math.round(this.mainScroll.pos), this.mainScroll.max, primary, a / 255.0F);
   }

   private int toggleRow(DrawContext c, int x, int y, int w, String name, String desc, boolean on, Runnable flip, int mouseX, int mouseY, int a, int primary) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, 24);
      GuiStyle.roundedRect(c, x, y, w, 24, 6, (int)(a * (hov ? 0.10F : 0.05F)) << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr(), name, x + 8, y + 8, a << 24 | 0xFFFFFF);
      int nw = tr().getWidth(name);
      float k = smallScale(c);
      int room = (int)Math.max(0, (w - 64 - nw) / k);
      String d = tr().getWidth(desc) > room ? tr().trimToWidth(desc, Math.max(0, room - tr().getWidth("…"))) + "…" : desc;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x + 14 + nw, y + 8 + (8 - 8 * k) / 2.0F);
      c.getMatrices().scale(k, k);
      GuiStyle.text(c, tr(), d, 0, 0, (int)(a * 0.55F) << 24 | 0xFFFFFF);
      c.getMatrices().popMatrix();
      GuiStyle.toggleSwitch(c, x + w - 44, y + 5, 36, 14, on, on ? 1.0F : 0.0F, primary, a / 255.0F);
      this.hits.add(new Hit(x, y, w, 24, () -> {
         flip.run();
         FriendManager.save();
      }));
      return y + 26;
   }

   // ---------------- pieces ----------------

   private int relayBanner(DrawContext c, int x, int y, int w, int mouseX, int mouseY, int a, int primary) {
      GuiStyle.roundedRect(c, x, y, w, 40, 7, (int)(a * 0.55F) << 24 | 0x3A1A20);
      GuiStyle.roundedOutline(c, x, y, w, 40, 7, (int)(a * 0.6F) << 24 | RED);
      GuiStyle.text(c, tr(), "The Online Relay is off", x + 10, y + 8, a << 24 | 0xFFFFFF);
      this.small(c, "Friend requests and messages travel through it. It only shares your name and outfit.", x + 10, y + 21, (int)(a * 0.6F) << 24 | 0xFFFFFF, false);
      int bw = tr().getWidth("Turn On") + 18;
      this.button(c, "Turn On", x + w - 10 - bw, y + 11, bw, 18, true, true, mouseX, mouseY, a, primary, () -> {
         CosmeticRelay.enabled = true;
         VoidCyanClient.saveConfig();
      });
      return y + 40;
   }

   private int sectionTitle(DrawContext c, String title, int n, int x, int y, int a, int primary) {
      GuiStyle.text(c, tr(), title, x + 2, y + 2, a << 24 | 0xFFFFFF);
      String cnt = String.valueOf(n);
      int tw = tr().getWidth(title);
      int bw = tr().getWidth(cnt) + 8;
      GuiStyle.roundedRect(c, x + tw + 8, y + 1, bw, 11, 5, (int)(a * 0.3F) << 24 | primary);
      c.drawText(tr(), Text.literal(cnt), x + tw + 12, y + 3, a << 24 | 0xFFFFFF, false);
      return y + 16;
   }

   private static void panel(DrawContext c, int x, int y, int w, int h, int a, int primary) {
      GuiStyle.roundedRect(c, x, y, w, h, 8, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x110D18));
      GuiStyle.roundedOutline(c, x, y, w, h, 8, (int)(a * 0.16F) << 24 | primary);
   }

   private void card(DrawContext c, int x, int y, int w, int h, int mouseX, int mouseY, int a, int primary) {
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 7, (int)(a * 0.5F) << 24 | GuiStyle.pal(hov ? 0x1A1524 : 0x130F1B));
      GuiStyle.roundedOutline(c, x, y, w, h, 7, (int)(a * (hov ? 0.35F : 0.14F)) << 24 | primary);
   }

   /** A button; width 0 = fit the label. Returns its width. */
   private int button(DrawContext c, String label, int x, int y, int w, int h, boolean enabled, boolean filled, int mouseX, int mouseY, int a, int primary, Runnable action) {
      if (w <= 0) w = tr().getWidth(label) + 16;
      boolean hov = enabled && GuiStyle.inRect(mouseX, mouseY, x, y, w, h);
      int bg, fg;
      if (!enabled) {
         bg = (int)(a * 0.08F) << 24 | 0xFFFFFF;
         fg = (int)(a * 0.35F) << 24 | 0xFFFFFF;
      } else if (filled) {
         bg = (int)(a * (hov ? 1.0F : 0.85F)) << 24 | (hov ? GuiStyle.blend(primary, 0xFFFFFF, 0.15F) : primary);
         fg = a << 24 | dark(primary);
      } else {
         bg = (int)(a * (hov ? 0.24F : 0.12F)) << 24 | 0xFFFFFF;
         fg = (int)(a * (hov ? 1.0F : 0.85F)) << 24 | 0xFFFFFF;
      }
      GuiStyle.roundedRect(c, x, y, w, h, Math.min(h / 2, 7), bg);
      c.drawText(tr(), Text.literal(label), x + (w - tr().getWidth(label)) / 2, y + (h - 8) / 2, fg, !filled && GuiLook.textShadow);
      if (enabled) this.hits.add(new Hit(x, y, w, h, action));
      return w;
   }

   private void dangerButton(DrawContext c, String label, int x, int y, boolean armed, int mouseX, int mouseY, int a, Runnable action) {
      int w = tr().getWidth(label) + 16, h = 18;
      boolean hov = GuiStyle.inRect(mouseX, mouseY, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, 7, armed ? (int)(a * 0.9F) << 24 | 0xD03A3A : (int)(a * (hov ? 0.35F : 0.15F)) << 24 | RED);
      c.drawText(tr(), Text.literal(label), x + 8, y + 5, a << 24 | (armed ? 0xFFFFFF : hov ? 0xFFFFFF : 0xFFB0B0), false);
      this.hits.add(new Hit(x, y, w, h, action));
   }

   private void field(DrawContext c, Field f, int x, int y, int w, int h, int mouseX, int mouseY, int a, int primary, boolean enabled) {
      boolean focused = this.focus == f && enabled;
      boolean hov = enabled && GuiStyle.inRect(mouseX, mouseY, x, y, w, h);
      GuiStyle.roundedRect(c, x, y, w, h, Math.min(h / 2, 7), (int)(a * 0.6F) << 24 | GuiStyle.pal(0x08060C));
      GuiStyle.roundedOutline(c, x, y, w, h, Math.min(h / 2, 7), focused ? a << 24 | primary : (int)(a * (hov ? 0.3F : 0.14F)) << 24 | 0xFFFFFF);
      int ty = y + (h - 8) / 2;
      int room = w - 14;
      if (f.text.isEmpty()) {
         if (f == this.search) VcIcons.draw(c, VcIcons.SEARCH, x + w - 14, y + (h - 9) / 2, 9, (int)(a * 0.4F) << 24 | 0xFFFFFF);
         if (!focused) GuiStyle.text(c, tr(), tr().trimToWidth(f.hint, room), x + 7, ty, (int)(a * 0.4F) << 24 | 0xFFFFFF);
      } else {
         String shown = f.text;
         // Long text shows its end, where you're typing
         while (tr().getWidth(shown) > room - 2 && shown.length() > 1) shown = shown.substring(1);
         GuiStyle.text(c, tr(), shown, x + 7, ty, a << 24 | 0xFFFFFF);
         if (focused && System.currentTimeMillis() % 1000L < 500L) {
            int cx = x + 7 + tr().getWidth(shown);
            c.fill(cx, ty - 1, cx + 1, ty + 9, a << 24 | 0xFFFFFF);
         }
      }
      if (focused && f.text.isEmpty() && System.currentTimeMillis() % 1000L < 500L) c.fill(x + 7, ty - 1, x + 8, ty + 9, a << 24 | 0xFFFFFF);
      if (f == this.chatInput && focused) {
         String left = String.valueOf(f.max - f.text.length());
         if (f.text.length() > f.max - 40) this.small(c, left, x + w - 6 - this.smallWidth(c, left), y - 9, (int)(a * 0.5F) << 24 | 0xFFFFFF, false);
      }
      if (enabled) this.hits.add(new Hit(x, y, w, h, () -> this.focus = f));
   }

   private void noticeBar(DrawContext c, int x, int w, int bottom, int a) {
      int nw = tr().getWidth(this.notice) + 14;
      GuiStyle.roundedRect(c, x + w / 2 - nw / 2, bottom - 22, nw, 16, 8, (int)(a * 0.9F) << 24 | (this.noticeBad ? 0x5A1E24 : 0x1E3A2A));
      GuiStyle.textCentered(c, tr(), this.notice, x + w / 2, bottom - 18, a << 24 | 0xFFFFFF);
   }

   /** Left/right edge of the area being drawn; secondary text is cut to fit inside it. */
   private int areaL = 0, areaR = Integer.MAX_VALUE;

   private void area(int x, int w) {
      this.areaL = x;
      this.areaR = x + w - 6;
   }

   /**
    * Size for secondary text: about 3/4 of normal, snapped so every font pixel covers a whole number of screen pixels
    * (a plain 0.75 scale smears the font at most GUI scales), and never bigger than normal text.
    */
   private static float smallScale(DrawContext c) {
      double dev = MinecraftClient.getInstance().getWindow().getScaleFactor() * c.getMatrices().m00();
      if (!(dev > 0.0)) return 0.75F;
      double px = Math.max(1L, Math.round(dev * 0.75));
      return (float)Math.min(1.0, px / dev);
   }

   private void small(DrawContext c, String s, int x, int y, int argb, boolean centered) {
      float k = smallScale(c);
      int room = centered ? this.areaR - this.areaL : this.areaR - x;
      if (room > 0 && tr().getWidth(s) * k > room) s = tr().trimToWidth(s, Math.max(0, (int)(room / k) - tr().getWidth("…"))) + "…";
      // Dim hints get a little brighter so they stay readable
      int al = argb >>> 24;
      if (al < 150) al = al + (255 - al) / 6;
      argb = al << 24 | argb & 0xFFFFFF;
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(centered ? x - tr().getWidth(s) * k / 2.0F : x, y);
      c.getMatrices().scale(k, k);
      c.drawText(tr(), Text.literal(s), 0, 0, argb, false);
      c.getMatrices().popMatrix();
   }

   private int smallWidth(DrawContext c, String s) {
      return Math.round(tr().getWidth(s) * smallScale(c));
   }

   private static void dot(DrawContext c, int cx, int cy, int rgb, int a) {
      dot(c, cx, cy, rgb, a, false);
   }

   private static void dot(DrawContext c, int cx, int cy, int rgb, int a, boolean ring) {
      if (ring) GuiStyle.roundedRect(c, cx - 4, cy - 4, 8, 8, 4, a << 24 | GuiStyle.pal(0x110D18));
      GuiStyle.roundedRect(c, cx - 3, cy - 3, 6, 6, 3, a << 24 | rgb);
   }

   private static int statusColor(Status st) {
      return st == Status.OFFLINE ? GRAY : GREEN;
   }

   private static String statusText(String f, Status st) {
      return switch (st) {
         case IN_SERVER -> "In your server";
         case ONLINE -> "Online";
         case OFFLINE -> "Offline";
      };
   }

   /** Dark text that reads on the theme color. */
   private static int dark(int primary) {
      return GuiStyle.blend(primary, 0x101018, 0.82F);
   }

   /** A player's face: from the server when they're here, otherwise their skin from Mojang (Steve until it loads). */
   static void head(DrawContext c, String name, int x, int y, int size, int a, boolean dim) {
      int tint = a << 24 | (dim ? 0x8C8C8C : 0xFFFFFF);
      PlayerListEntry e = FriendManager.serverEntry(name);
      if (e != null) {
         PlayerSkinDrawer.draw(c, e.getSkinTextures(), x, y, size, tint);
         return;
      }
      Identifier id = SkinChanger.validName(name) ? SkinChanger.texture("user:" + name) : null;
      PlayerSkinDrawer.draw(c, id != null ? id : STEVE, x, y, size, true, false, tint);
   }

   // ---------------- input ----------------

   public boolean click(double mx, double my, int button) {
      if (button != 0) return false;
      Field before = this.focus;
      this.focus = null;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (GuiStyle.inRect(mx, my, h.x(), h.y(), h.w(), h.h())) {
            h.action().run();
            return true;
         }
      }
      return before != null;
   }

   /** True while one of the text boxes has focus (so the GUI's own shortcuts leave keys alone). */
   public boolean typing() {
      return this.focus != null;
   }

   public boolean keyPressed(int key, int modifiers) {
      if (this.focus == null) return false;
      Field f = this.focus;
      boolean ctrl = (modifiers & 2) != 0 || (modifiers & 8) != 0;
      if (key == 256) {
         this.focus = null;
      } else if (key == 259) {
         if (!f.text.isEmpty()) {
            if (ctrl) {
               String t = f.text.stripTrailing();
               int cut = t.lastIndexOf(' ');
               f.text = cut < 0 ? "" : t.substring(0, cut + 1);
            } else {
               f.text = f.text.substring(0, f.text.length() - 1);
            }
         }
      } else if (key == 257 || key == 335) {
         if (f == this.addName) this.sendRequest();
         else if (f == this.chatInput) this.sendChat();
         else this.focus = null;
      } else if (ctrl && key == 86) {
         String clip = MinecraftClient.getInstance().keyboard.getClipboard();
         if (clip != null) f.type(clip.replace('\n', ' ').trim());
      } else if (ctrl && key == 65) {
         f.text = "";
      }
      if (f == this.search) this.listScroll.target = 0;
      return true;
   }

   public boolean charTyped(int cp) {
      if (this.focus == null) return false;
      this.focus.type(Character.toString(cp));
      if (this.focus == this.search) this.listScroll.target = 0;
      return true;
   }

   public boolean scroll(double mx, double my, double amount) {
      if (this.view == V_FRIENDS) {
         if (this.listScroll.scroll(mx, my, amount)) return true;
         if (this.chatMax > 0 && GuiStyle.inRect(mx, my, this.chatX, this.chatY, this.chatW, this.chatH)) {
            this.chatUpTarget = Math.max(0, Math.min(this.chatMax, this.chatUpTarget + (float)amount * 24.0F));
            return true;
         }
         return GuiStyle.inRect(mx, my, this.listScroll.x, this.listScroll.y - 30, this.listScroll.w, this.listScroll.h + 30);
      }
      return this.mainScroll.scroll(mx, my, amount);
   }

   /** Dev screenshots: open a view and pick a friend. */
   public void uiTest(int view, String select) {
      this.view = view;
      this.viewAnim = 1.0F;
      this.selected = select;
   }
}
