package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

/**
 * Kill Feed: a corner list of who killed whom and with what, read from the death messages in chat (the vanilla
 * ones, and plain text ones that name players on the tab list). Your own kills are added even when the server
 * hides death messages.
 */
public final class KillFeed {
   public static boolean enabled = false;
   public static int x = 10;
   public static int y = 120;
   public static float scale = 1.0F;
   public static int maxEntries = 5;
   public static int seconds = 8;
   public static boolean onlyPlayers = false;
   public static boolean highlightYou = true;
   public static boolean icons = true;
   public static int animation = 0;
   public static int theme = 0;
   public static int opacity = 60;
   public static int lastW = 120;
   public static int lastH = 40;

   private static final long OUT_MS = 300L;
   private static final int ROW_H = 14;
   private static final int GAP = 2;
   private static final Pattern DEATH_WORDS = Pattern.compile(
      "\\b(slain|killed|shot|blown up|died|fell|burn(?:ed|t)|drowned|pummeled|fireballed|squashed|impaled|withered|froze|frozen|doomed|struck|eliminated|murdered|exploded|suffocated|starved)\\b",
      Pattern.CASE_INSENSITIVE
   );

   private record Entry(String killer, String victim, ItemStack icon, long time, boolean you) {
   }

   private static final List<Entry> ENTRIES = new ArrayList<>();

   private KillFeed() {
   }

   public static void init() {
      net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            try {
               onMessage(message);
            } catch (RuntimeException ignored) {
               // A message we can't read is just not in the feed
            }
         }
      });
   }

   // ---- reading death messages ----

   private static TranslatableTextContent deathContent(Text t, int depth) {
      if (t == null || depth > 3) return null;
      if (t.getContent() instanceof TranslatableTextContent tc && tc.getKey().startsWith("death.")) return tc;
      for (Text s : t.getSiblings()) {
         TranslatableTextContent f = deathContent(s, depth + 1);
         if (f != null) return f;
      }
      return null;
   }

   /** The player's real name for a death message argument (its hover names the entity), else its text. */
   private static String nameOf(Object arg) {
      if (arg instanceof Text t) {
         if (t.getStyle().getHoverEvent() instanceof HoverEvent.ShowEntity se && se.entity().entityType == EntityType.PLAYER) {
            var nh = MinecraftClient.getInstance().getNetworkHandler();
            PlayerListEntry e = nh == null ? null : nh.getPlayerListEntry(se.entity().uuid);
            if (e != null) return e.getProfile().name();
         }
         return t.getString().replaceAll("§.", "").trim();
      }
      return arg == null ? null : String.valueOf(arg).trim();
   }

   private static boolean isPlayerArg(Object arg, String name) {
      if (arg instanceof Text t && t.getStyle().getHoverEvent() instanceof HoverEvent.ShowEntity se) return se.entity().entityType == EntityType.PLAYER;
      return isPlayerName(name);
   }

   private static boolean isPlayerName(String name) {
      var nh = MinecraftClient.getInstance().getNetworkHandler();
      return name != null && nh != null && nh.getPlayerListEntry(name) != null;
   }

   private static ItemStack itemOf(Object arg) {
      if (!(arg instanceof Text t)) return null;
      if (t.getStyle().getHoverEvent() instanceof HoverEvent.ShowItem si) return si.item().copy();
      for (Text s : t.getSiblings()) {
         if (s.getStyle().getHoverEvent() instanceof HoverEvent.ShowItem si) return si.item().copy();
      }
      return null;
   }

   /** What the killer is holding now: most likely what did it. */
   private static ItemStack heldBy(String killer) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (killer == null || mc.world == null) return null;
      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p.getName().getString().equalsIgnoreCase(killer)) {
            ItemStack s = p.getMainHandStack();
            return s.isEmpty() ? null : s.copy();
         }
      }
      return null;
   }

   private static Item iconFor(String key) {
      String k = key.toLowerCase(Locale.ROOT);
      if (k.contains("badrespawnpoint")) return Items.RESPAWN_ANCHOR;
      if (k.contains("explosion")) return Items.END_CRYSTAL;
      if (k.contains("arrow")) return Items.BOW;
      if (k.contains("trident")) return Items.TRIDENT;
      if (k.contains("fireworks")) return Items.FIREWORK_ROCKET;
      if (k.contains("mace")) return Items.MACE;
      if (k.contains("fireball")) return Items.FIRE_CHARGE;
      if (k.contains("lava")) return Items.LAVA_BUCKET;
      if (k.contains("hotfloor")) return Items.MAGMA_BLOCK;
      if (k.contains("fire") || k.contains("campfire")) return Items.FLINT_AND_STEEL;
      if (k.contains("fall") || k.contains("fell")) return Items.FEATHER;
      if (k.contains("drown")) return Items.WATER_BUCKET;
      if (k.contains("outofworld") || k.contains("outsideborder")) return Items.ENDER_EYE;
      if (k.contains("magic")) return Items.SPLASH_POTION;
      if (k.contains("wither")) return Items.WITHER_ROSE;
      if (k.contains("starve")) return Items.ROTTEN_FLESH;
      if (k.contains("freeze")) return Items.POWDER_SNOW_BUCKET;
      if (k.contains("lightning")) return Items.LIGHTNING_ROD;
      if (k.contains("anvil")) return Items.ANVIL;
      if (k.contains("cactus")) return Items.CACTUS;
      if (k.contains("sweetberry")) return Items.SWEET_BERRIES;
      if (k.contains("stalag") || k.contains("stalactite")) return Items.POINTED_DRIPSTONE;
      if (k.contains("dragonbreath")) return Items.DRAGON_BREATH;
      if (k.contains("sonic_boom")) return Items.ECHO_SHARD;
      if (k.contains("player") || k.contains("mob") || k.contains("sting") || k.contains("thorns")) return Items.IRON_SWORD;
      return Items.SKELETON_SKULL;
   }

   public static void onMessage(Text message) {
      if (!enabled || message == null) return;
      TranslatableTextContent tc = deathContent(message, 0);
      if (tc != null) {
         Object[] args = tc.getArgs();
         if (args.length == 0) return;
         String victim = nameOf(args[0]);
         String killer = args.length > 1 ? nameOf(args[1]) : null;
         boolean killerPlayer = killer != null && isPlayerArg(args[1], killer);
         ItemStack item = args.length > 2 ? itemOf(args[2]) : null;
         String key = tc.getKey();
         if (item == null) {
            Item i = iconFor(key);
            // Melee: show what the killer is swinging (vanilla only names a weapon that was renamed)
            if (i == Items.IRON_SWORD && killerPlayer) item = heldBy(killer);
            if (item == null) item = new ItemStack(i);
         }
         if (onlyPlayers && !killerPlayer) return;
         add(killer, victim, item);
         return;
      }
      parsePlain(message.getString());
   }

   /** Servers with their own death messages: plain text naming players on the tab list. */
   private static void parsePlain(String raw) {
      if (raw == null) return;
      String s = raw.replaceAll("§.", "").trim();
      if (s.isEmpty() || s.length() > 160 || s.contains("<") || s.contains(": ") || s.indexOf('\u00BB') >= 0) return;
      Matcher dw = DEATH_WORDS.matcher(s);
      if (!dw.find()) return;
      String word = dw.group(1).toLowerCase(Locale.ROOT);
      record Hit(String name, int at) {
      }
      List<Hit> hits = new ArrayList<>();
      Matcher m = Pattern.compile("[A-Za-z0-9_]{3,16}").matcher(s);
      while (m.find() && hits.size() < 3) {
         if (isPlayerName(m.group())) hits.add(new Hit(m.group(), m.start()));
      }
      if (hits.isEmpty()) return;
      String victim, killer = null;
      if (hits.size() == 1) {
         victim = hits.get(0).name;
         if (hits.get(0).at > dw.start() && !s.substring(0, dw.start()).toLowerCase(Locale.ROOT).contains("was")) {
            // "Killed by X" with no one else named: not a death line we can read
            return;
         }
      } else {
         Hit a = hits.get(0), b = hits.get(1);
         String between = s.substring(a.at + a.name.length(), b.at).toLowerCase(Locale.ROOT);
         boolean passive = between.contains(" by ") || between.contains(" was ") || between.contains("fighting") || between.contains("escape");
         if (!passive && dw.start() > a.at && dw.start() < b.at && !between.contains("was")) {
            killer = a.name;
            victim = b.name;
         } else {
            victim = a.name;
            killer = b.name;
         }
      }
      if (onlyPlayers && killer == null) return;
      ItemStack icon = null;
      String lower = s.toLowerCase(Locale.ROOT);
      if (lower.contains("anchor") || lower.contains("intentional game design")) icon = new ItemStack(Items.RESPAWN_ANCHOR);
      else if (lower.contains("crystal") || word.equals("blown up") || word.equals("exploded")) icon = new ItemStack(Items.END_CRYSTAL);
      else if (word.equals("shot")) icon = new ItemStack(Items.BOW);
      else if (word.equals("fell")) icon = new ItemStack(Items.FEATHER);
      else if (word.startsWith("burn")) icon = new ItemStack(Items.FLINT_AND_STEEL);
      else if (word.equals("drowned")) icon = new ItemStack(Items.WATER_BUCKET);
      else if (killer != null) icon = heldBy(killer);
      if (icon == null) icon = new ItemStack(killer != null ? Items.IRON_SWORD : Items.SKELETON_SKULL);
      add(killer, victim, icon);
   }

   /** KillTracker saw you kill someone (also works where the server hides death messages). */
   public static void onOwnKill(String victim, String type) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!enabled || mc.player == null) return;
      ItemStack icon = switch (type) {
         case "crystal" -> new ItemStack(Items.END_CRYSTAL);
         case "anchor" -> new ItemStack(Items.RESPAWN_ANCHOR);
         default -> mc.player.getMainHandStack().isEmpty() ? new ItemStack(Items.IRON_SWORD) : mc.player.getMainHandStack().copy();
      };
      add(mc.player.getName().getString(), victim, icon);
   }

   private static void add(String killer, String victim, ItemStack icon) {
      if (victim == null || victim.isEmpty()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      long now = System.currentTimeMillis();
      // The same death from two places (chat and KillTracker): keep the first, or the one that names a killer
      for (int i = ENTRIES.size() - 1; i >= 0; i--) {
         Entry e = ENTRIES.get(i);
         if (now - e.time < 3000L && e.victim.equalsIgnoreCase(victim)) {
            if (e.killer == null && killer != null) {
               ENTRIES.set(i, new Entry(killer, e.victim, icon, e.time, e.you || isMe(killer)));
            }
            return;
         }
      }
      boolean you = isMe(killer) || isMe(victim);
      ENTRIES.add(new Entry(killer, victim, icon, now, you));
      while (ENTRIES.size() > 20) ENTRIES.remove(0);
   }

   private static boolean isMe(String name) {
      MinecraftClient mc = MinecraftClient.getInstance();
      return name != null && mc.player != null && name.equalsIgnoreCase(mc.player.getName().getString());
   }

   /** The name as you see it elsewhere: Nick Hider and Peer Nick apply. */
   private static String shown(String name) {
      if (name == null) return null;
      if (isMe(name)) {
         if (VoidCyanClient.isNickHiderEnabled) {
            return com.voidcyan.client.util.NameReplacer.replaceInText(com.voidcyan.client.util.NameProtect.processText(Text.literal(name))).getString();
         }
         return name;
      }
      String nick = VoidCyanClient.isPeerNickEnabled ? VoidCyanClient.peerNickFor(name) : null;
      return nick != null ? nick : name;
   }

   // ---- drawing ----

   public static void render(DrawContext c, boolean preview) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;
      long now = System.currentTimeMillis();
      long life = seconds * 1000L;
      ENTRIES.removeIf(e -> now - e.time > life + OUT_MS);
      List<Entry> rows = new ArrayList<>();
      for (int i = ENTRIES.size() - 1; i >= 0 && rows.size() < maxEntries; i--) rows.add(ENTRIES.get(i));
      boolean sample = false;
      if (rows.isEmpty()) {
         if (!preview) return;
         sample = true;
         String me = mc.player.getName().getString();
         rows.add(new Entry(me, "Rival", new ItemStack(Items.END_CRYSTAL), now - 400L, true));
         rows.add(new Entry("Rival", "Bystander", new ItemStack(Items.NETHERITE_SWORD), now - 400L, false));
         rows.add(new Entry(null, "Bystander", new ItemStack(Items.FEATHER), now - 400L, false));
      }

      var tr = mc.textRenderer;
      int pad = 6, icon = 12;
      int[] widths = new int[rows.size()];
      int maxW = 0;
      for (int i = 0; i < rows.size(); i++) {
         Entry e = rows.get(i);
         int w = pad + (e.killer != null ? tr.getWidth(shown(e.killer)) + 4 : 0) + (icons ? icon + 4 : tr.getWidth(">") + 4) + tr.getWidth(shown(e.victim)) + pad;
         widths[i] = w;
         maxW = Math.max(maxW, w);
      }
      lastW = maxW;
      lastH = rows.size() * (ROW_H + GAP) - GAP;
      int align = HudAlign.resolved("Kill Feed");
      int primary = VoidCyanClient.getPrimaryColor() & 0xFFFFFF;

      int ry = 0;
      for (int i = 0; i < rows.size(); i++) {
         Entry e = rows.get(i);
         long age = sample ? 1000L : now - e.time;
         long left = sample ? life : life - age;
         float[] an = HudCards.anim(animation, age, left);
         float fade = an[2];
         if (fade <= 0.01F) {
            ry += ROW_H + GAP;
            continue;
         }
         int w = widths[i];
         int rx = align == 2 ? maxW - w : align == 1 ? (maxW - w) / 2 : 0;
         float off = align == 2 ? -an[0] : an[0];
         c.getMatrices().pushMatrix();
         c.getMatrices().translate(rx + off + w / 2.0F, ry + ROW_H / 2.0F);
         c.getMatrices().scale(an[1], an[1]);
         c.getMatrices().translate(-w / 2.0F, -ROW_H / 2.0F);
         HudCards.card(c, 0, 0, w, ROW_H, theme, opacity, fade);
         if (highlightYou && e.you) c.fill(1, 1, w - 1, ROW_H - 1, (int)(0x30 * fade) << 24 | primary);
         int tx = pad;
         int ty = (ROW_H - 8) / 2;
         if (e.killer != null) {
            int col = highlightYou && isMe(e.killer) ? primary : 0xFFFFFF;
            c.drawTextWithShadow(tr, shown(e.killer), tx, ty, HudCards.text(col, fade));
            tx += tr.getWidth(shown(e.killer)) + 4;
         }
         if (icons) {
            if (fade > 0.35F && e.icon != null) {
               c.getMatrices().pushMatrix();
               c.getMatrices().translate(tx, (ROW_H - icon) / 2.0F);
               c.getMatrices().scale(icon / 16.0F, icon / 16.0F);
               c.drawItem(e.icon, 0, 0);
               c.getMatrices().popMatrix();
            }
            tx += icon + 4;
         } else {
            c.drawTextWithShadow(tr, ">", tx, ty, HudCards.text(0x9AA0A8, fade));
            tx += tr.getWidth(">") + 4;
         }
         int vcol = highlightYou && isMe(e.victim) ? primary : 0xFF7A7A;
         c.drawTextWithShadow(tr, shown(e.victim), tx, ty, HudCards.text(vcol, fade));
         c.getMatrices().popMatrix();
         ry += ROW_H + GAP;
      }
   }

   public static void load(Properties p) {
      enabled = SuppliesHud.b(p, "killFeedEnabled", false);
      x = SuppliesHud.i(p, "killFeedX", 10);
      y = SuppliesHud.i(p, "killFeedY", 120);
      try {
         scale = Float.parseFloat(p.getProperty("killFeedScale", "1.0"));
      } catch (Exception ignored) {
         scale = 1.0F;
      }
      maxEntries = Math.max(1, Math.min(10, SuppliesHud.i(p, "killFeedMax", 5)));
      seconds = Math.max(2, Math.min(60, SuppliesHud.i(p, "killFeedSeconds", 8)));
      onlyPlayers = SuppliesHud.b(p, "killFeedOnlyPlayers", false);
      highlightYou = SuppliesHud.b(p, "killFeedHighlightYou", true);
      icons = SuppliesHud.b(p, "killFeedIcons", true);
      animation = Math.max(0, Math.min(HudCards.ANIMATIONS.length - 1, SuppliesHud.i(p, "killFeedAnimation", 0)));
      theme = Math.max(0, Math.min(HudCards.THEMES.length - 1, SuppliesHud.i(p, "killFeedTheme", 0)));
      opacity = Math.max(0, Math.min(100, SuppliesHud.i(p, "killFeedOpacity", 60)));
   }

   public static void save(Properties p) {
      p.setProperty("killFeedEnabled", String.valueOf(enabled));
      p.setProperty("killFeedX", String.valueOf(x));
      p.setProperty("killFeedY", String.valueOf(y));
      p.setProperty("killFeedScale", String.valueOf(scale));
      p.setProperty("killFeedMax", String.valueOf(maxEntries));
      p.setProperty("killFeedSeconds", String.valueOf(seconds));
      p.setProperty("killFeedOnlyPlayers", String.valueOf(onlyPlayers));
      p.setProperty("killFeedHighlightYou", String.valueOf(highlightYou));
      p.setProperty("killFeedIcons", String.valueOf(icons));
      p.setProperty("killFeedAnimation", String.valueOf(animation));
      p.setProperty("killFeedTheme", String.valueOf(theme));
      p.setProperty("killFeedOpacity", String.valueOf(opacity));
   }
}
