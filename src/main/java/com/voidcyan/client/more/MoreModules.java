package com.voidcyan.client.more;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * The 29-module batch: HUD readouts, combat helpers, visuals, quality of life, survival and fun. Each area has its own
 * class; this one holds the names, on/off state, categories, saving and the hooks the rest of the client calls.
 * Settings are declared as {@link Opt}s and HUD panels as {@link Pos}es, and the settings screen is built from them.
 */
public final class MoreModules {
   public static final String[] NAMES = {
      // HUD 0-6
      "Cooldown Ring", "Item Cooldowns", "Combat Timer", "Lag Spike Meter", "Nether Coords", "Weather HUD", "Hunger Timer",
      // Combat 7-13
      "Kill Cam", "Totem Reminder", "Screen Shake", "Hurt Cam Changer", "Armor Break Alert", "Fight Recap", "Bow Charge Meter",
      // Visual 14-17
      "Custom Clouds", "Break Progress", "Enchant Glint", "Armor Hider",
      // Quality of life 18-21
      "Chat Highlights", "Map Preview", "Friend Alerts", "Playtime Tracker",
      // Survival 22-23
      "Beacon Range", "Sleep Reminder",
      // Fun 24-27
      "Footprints", "Celebrations", "Name Gradient", "AFK Screensaver",
      // World 28
      "World Change"
   };
   public static final int COOLDOWN_RING = 0, ITEM_COOLDOWNS = 1, COMBAT_TIMER = 2, LAG_METER = 3, NETHER_COORDS = 4, WEATHER = 5,
      HUNGER = 6, KILL_CAM = 7, TOTEM_REMINDER = 8, SCREEN_SHAKE = 9, HURT_CAM = 10, ARMOR_BREAK = 11, FIGHT_RECAP = 12, BOW_CHARGE = 13,
      CLOUDS = 14, BREAK_PROGRESS = 15, GLINT = 16, ARMOR_HIDER = 17, CHAT_HIGHLIGHTS = 18, MAP_PREVIEW = 19, FRIEND_ALERTS = 20,
      PLAYTIME = 21, BEACON_RANGE = 22, SLEEP_REMINDER = 23, FOOTPRINTS = 24, CELEBRATIONS = 25, NAME_GRADIENT = 26, AFK = 27, WORLD_CHANGE = 28;

   public static final String[] DESC = {
      "Your attack charge as a ring around the crosshair",
      "Timers for ender pearls, chorus fruit, wind charges and other items on cooldown",
      "Seconds since you last hit someone or got hit",
      "Your ping, ping spikes and server freezes, with a graph",
      "Where you would be in the other dimension (nether or overworld)",
      "Rain, thunder and the moon phase",
      "Estimates how long until your next hunger point drops",
      "A slow-motion orbit around the player you just eliminated",
      "Flashes a warning while your offhand has no totem",
      "Adjustable camera kick when you hit or get hit",
      "How strongly the camera tilts when you take damage, or turn it off",
      "Pops up when an enemy's armor piece breaks",
      "A card after each fight with hits, damage, totems popped and more",
      "A charge bar by the crosshair for bows, crossbows and tridents, with a ping at full draw",
      "Cloud height, color, speed, style and transparency",
      "How far along you are mining a block, with the time left",
      "Changes the enchantment glint color and speed",
      "Hides armor pieces on you or on other players",
      "Colors chosen words in chat and plays a ping",
      "Shows the map inside the tooltip when you hover a filled map",
      "A toast when a friend joins or leaves the server",
      "Today's, this session's and this week's playtime, with break reminders",
      "Outlines the area a beacon covers",
      "Tells you when you can sleep",
      "Fading footsteps behind you and other players",
      "Confetti on level-ups and advancements",
      "Animated gradient colors on nametags (only you see them)",
      "A calm scene fades in after you have been idle for a while",
      "Turns the whole world into a theme: sunflower field, error, cyber, blueprint, candy and more"
   };

   /** Category in the Square/Cool/Orbit/Cards/Standard GUIs ("All", "Combat", "Items", "World", "HUD", "Player"). */
   private static final String[] CLICK_CAT = {
      "HUD", "HUD", "HUD", "HUD", "HUD", "HUD", "HUD",
      "Combat", "Combat", "Combat", "Combat", "Combat", "Combat", "Combat",
      "World", "World", "Items", "Player",
      "HUD", "Items", "HUD", "HUD",
      "World", "World",
      "Player", "HUD", "Player", "HUD", "World"
   };
   /** Category in the Dropdown GUI ("HUD", "Combat", "Visual", "Player"). */
   private static final String[] DROP_CAT = {
      "HUD", "HUD", "HUD", "HUD", "HUD", "HUD", "HUD",
      "Combat", "Combat", "Combat", "Combat", "Combat", "Combat", "Combat",
      "Visual", "Visual", "Visual", "Visual",
      "HUD", "Visual", "HUD", "HUD",
      "Visual", "HUD",
      "Player", "Visual", "Player", "Visual", "Visual"
   };

   public static final boolean[] on = new boolean[NAMES.length];
   private static boolean broken;

   static {
      // Loads every area so all options and HUD panels are registered before a config is read
      MoreHud.init();
      MoreCombat.init();
      MoreVisual.init();
      MoreQol.init();
      MoreWorld.init();
      MoreFun.init();
      WorldChange.init();
   }

   private MoreModules() {
   }

   public static int indexOf(String name) {
      for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
      return -1;
   }

   public static boolean isOn(int i) {
      return on[i];
   }

   /** Toggles by module name; true when the name is one of these modules. */
   public static boolean toggle(String name) {
      int i = indexOf(name);
      if (i < 0) return false;
      toggle(i);
      return true;
   }

   public static void toggle(int i) {
      on[i] = !on[i];
      if (on[i]) placeNew(i);
      VoidCyanClient.markConfigDirty();
   }

   /** A module's panel that still sits on its default spot moves to the nearest empty one when it is turned on. */
   public static void placeNew(int i) {
      Pos q = posOf(i);
      if (q == null) return;
      try {
         q.autoPlace();
      } catch (Throwable t) {
         // the default spot is fine too
      }
   }

   /** Category for the module lists, or null when the name isn't one of these. */
   public static String categoryOf(String name) {
      int i = indexOf(name);
      return i < 0 ? null : CLICK_CAT[i];
   }

   public static String dropdownCategory(int i) {
      return DROP_CAT[i];
   }

   /** The HUD panel of a module, or null when it has none. */
   public static Pos posOf(int module) {
      for (Pos p : Pos.ALL) if (p.module == module) return p;
      return null;
   }

   public static java.util.List<Pos> positions() {
      return Pos.ALL;
   }

   /** The HUD editor shows these panels as they really look. */
   public static boolean liveInEditor(String element) {
      for (Pos p : Pos.ALL) if (p.name.equals(element)) return true;
      return false;
   }

   static Pos pos(String name, int module, int x, int y, java.util.function.Supplier<Integer> w, java.util.function.Supplier<Integer> h) {
      return new Pos(name, module, x, y, w, h);
   }

   // ---------------------------------------------------------------- config

   public static void load(Properties p) {
      for (int i = 0; i < NAMES.length; i++) on[i] = Boolean.parseBoolean(p.getProperty("mm.on." + key(NAMES[i]), "false"));
      for (Opt o : Opt.ALL) o.load(p);
      for (Pos q : Pos.ALL) q.load(p);
      MoreQol.load(p);
   }

   public static void save(Properties p) {
      for (int i = 0; i < NAMES.length; i++) p.setProperty("mm.on." + key(NAMES[i]), String.valueOf(on[i]));
      for (Opt o : Opt.ALL) o.save(p);
      for (Pos q : Pos.ALL) q.save(p);
      MoreQol.save(p);
   }

   /** Every option of a module back to its default. */
   public static void resetOptions(int module) {
      for (Opt o : Opt.ALL) if (o.module == module) o.reset();
      Pos q = posOf(module);
      if (q != null) q.reset();
      VoidCyanClient.markConfigDirty();
   }

   static String key(String name) {
      return name.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
   }

   // ---------------------------------------------------------------- hooks

   public static void tick(MinecraftClient mc) {
      if (broken) return;
      try {
         MoreHud.tick(mc);
         MoreCombat.tick(mc);
         MoreVisual.tick(mc);
         MoreQol.tick(mc);
         MoreWorld.tick(mc);
         MoreFun.tick(mc);
         WorldChange.tick(mc);
      } catch (Throwable t) {
         fail("tick", t);
      }
   }

   public static void renderHud(DrawContext ctx) {
      if (broken) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return;
      if (mc.options.hudHidden) return;
      boolean editor = mc.currentScreen instanceof com.voidcyan.client.screen.EditHudScreen;
      if (mc.currentScreen != null && !editor && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) return;
      try {
         MoreHud.render(ctx, mc, editor);
         MoreCombat.render(ctx, mc, editor);
         MoreVisual.render(ctx, mc, editor);
         MoreQol.render(ctx, mc, editor);
         MoreWorld.render(ctx, mc, editor);
         MoreFun.render(ctx, mc, editor);
      } catch (Throwable t) {
         fail("hud", t);
      }
   }

   /** Called when you attack an entity. */
   public static void onAttack(Entity target) {
      if (broken) return;
      try {
         MoreHud.onAttack(target);
         MoreCombat.onAttack(target);
      } catch (Throwable t) {
         fail("attack", t);
      }
   }

   /** A player you eliminated (from the kill tracker). */
   public static void onKill(Entity victim) {
      if (broken) return;
      try {
         MoreCombat.onKill(victim);
      } catch (Throwable t) {
         fail("kill", t);
      }
   }

   /** An entity status from the server (death, totem pop, equipment break), on the client thread. */
   public static void onEntityStatus(Entity e, int status) {
      if (broken) return;
      try {
         MoreCombat.onEntityStatus(e, status);
      } catch (Throwable t) {
         fail("status", t);
      }
   }

   /** {x, y, z, yaw, pitch} for the game camera, or null to leave it alone. */
   public static double[] cameraOverride(float tickProgress) {
      if (broken) return null;
      try {
         return MoreCombat.cameraOverride(tickProgress);
      } catch (Throwable t) {
         fail("camera", t);
         return null;
      }
   }

   /** Screen shake, in the camera's hurt-tilt step. */
   public static void shake(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta) {
      if (broken) return;
      try {
         MoreCombat.shake(matrices, tickDelta);
      } catch (Throwable t) {
         fail("shake", t);
      }
   }

   /** The changed hurt tilt; true when the normal one should be skipped. */
   public static boolean hurtCam(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta) {
      if (broken) return false;
      try {
         return MoreCombat.hurtCam(matrices, tickDelta);
      } catch (Throwable t) {
         fail("hurtcam", t);
         return false;
      }
   }

   /** Drawn after every HUD panel: celebrations. */
   public static void renderTop(DrawContext ctx) {
      if (broken) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
      try {
         MoreFun.renderTop(ctx, mc);
      } catch (Throwable t) {
         fail("top", t);
      }
   }

   /** For the screenshot test. */
   public static String uiTestFootprints() {
      return MoreFun.debugPrints();
   }

   /** True while a full-screen layer (the AFK screen, the kill cam) hides the HUD, so HUD panels skip drawing. */
   public static boolean hudCovered() {
      if (broken) return false;
      try {
         return MoreFun.afkCovering() || MoreCombat.camShowing();
      } catch (Throwable t) {
         return false;
      }
   }

   /** Drawn after the whole HUD, over the hotbar and chat. */
   public static void renderOverlay(DrawContext ctx) {
      if (broken) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return;
      try {
         MoreCombat.renderOverlay(ctx, mc);
         MoreQol.renderOverlay(ctx, mc);
         // Last, so the AFK screen covers everything
         MoreFun.renderOverlay(ctx, mc);
      } catch (Throwable t) {
         fail("overlay", t);
      }
   }

   /** World-space drawing (beacon ranges, footprints), after entities. */
   public static void renderWorld(net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext ctx) {
      if (broken) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null) return;
      try {
         MoreWorld.renderWorld(ctx, mc);
         MoreFun.renderWorld(ctx, mc);
         WorldChange.renderWorld(ctx, mc);
      } catch (Throwable t) {
         fail("world", t);
      }
   }

   // ---------------------------------------------------------------- bridges for the mixins

   public static MoreVisual.CloudArgs clouds(int color, net.minecraft.client.option.CloudRenderMode mode, float height, long ticks, float tickProgress) {
      if (broken) return null;
      try {
         return MoreVisual.clouds(color, mode, height, ticks, tickProgress);
      } catch (Throwable t) {
         fail("clouds", t);
         return null;
      }
   }

   public static long glintTime(long real) {
      if (broken) return real;
      try {
         return MoreVisual.glintTime(real);
      } catch (Throwable t) {
         fail("glint", t);
         return real;
      }
   }

   public static float glintScale(float scale) {
      if (broken) return scale;
      try {
         return MoreVisual.glintScale(scale);
      } catch (Throwable t) {
         fail("glint", t);
         return scale;
      }
   }

   public static boolean hideArmor(net.minecraft.client.render.entity.state.BipedEntityRenderState state, net.minecraft.entity.EquipmentSlot slot) {
      if (broken) return false;
      try {
         return MoreVisual.hideArmor(state, slot);
      } catch (Throwable t) {
         fail("armor", t);
         return false;
      }
   }

   public static net.minecraft.text.Text chatHighlight(net.minecraft.text.Text text) {
      if (broken || text == null) return text;
      try {
         return MoreQol.chatHighlight(text);
      } catch (Throwable t) {
         fail("chat", t);
         return text;
      }
   }

   /** The tooltip data to use instead, or null to keep the item's own. */
   public static java.util.Optional<net.minecraft.item.tooltip.TooltipData> mapTip(net.minecraft.item.ItemStack stack,
      java.util.Optional<net.minecraft.item.tooltip.TooltipData> orig) {
      if (broken) return null;
      try {
         return MoreQol.mapTip(stack, orig);
      } catch (Throwable t) {
         fail("map", t);
         return null;
      }
   }

   public static void onAdvancement(net.minecraft.advancement.AdvancementEntry entry) {
      if (broken) return;
      try {
         MoreFun.onAdvancement(entry);
      } catch (Throwable t) {
         fail("advancement", t);
      }
   }

   public static net.minecraft.text.Text nameGradient(net.minecraft.text.Text text, int id, net.minecraft.text.Text shownName) {
      if (broken || text == null) return text;
      try {
         return MoreFun.nameGradient(text, id, shownName);
      } catch (Throwable t) {
         fail("names", t);
         return text;
      }
   }

   private static void fail(String where, Throwable t) {
      broken = true;
      System.err.println("[voidcyan] modules batch stopped after an error in " + where + ": " + t);
      t.printStackTrace();
   }

   // ---------------------------------------------------------------- shared drawing

   static int theme() {
      return VoidCyanClient.getPrimaryColor();
   }

   static int alpha(int argb, float a) {
      int al = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * a)));
      return al << 24 | argb & 0xFFFFFF;
   }

   static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF, aa = a >>> 24;
      int br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF, ba = b >>> 24;
      return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8
         | Math.round(ab + (bb - ab) * t);
   }

   /** The client's panel: dark fill with a 1px border in the theme color. */
   static void panel(DrawContext ctx, int w, int h) {
      int col = theme();
      ctx.fill(0, 0, w, h, Integer.MIN_VALUE);
      ctx.fill(0, 0, w, 1, col);
      ctx.fill(0, h - 1, w, h, col);
      ctx.fill(0, 0, 1, h, col);
      ctx.fill(w - 1, 0, w, h, col);
   }

   /** A one-line text box like the other HUD readouts. */
   static void box(DrawContext ctx, MinecraftClient mc, String text, int color) {
      int w = mc.textRenderer.getWidth(text) + 10;
      panel(ctx, w, 18);
      ctx.drawTextWithShadow(mc.textRenderer, text, 5, 5, color);
   }

   static int boxWidth(String text) {
      return MinecraftClient.getInstance().textRenderer.getWidth(text) + 10;
   }

   /** Pushes the panel's HUD transform (position and size); pair with VoidCyanClient.resetScale. */
   static void at(DrawContext ctx, Pos p) {
      if (previewing) {
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(previewX, previewY);
         ctx.getMatrices().scale(previewScale, previewScale);
         return;
      }
      VoidCyanClient.applyScale(ctx, p.x(), p.y(), p.scale());
   }

   /** While set, panels draw at the settings preview spot instead of their HUD spot. */
   static boolean previewing;
   static float previewX, previewY, previewScale = 1.0F;

   /** Height of the live preview row on the module's settings page; 0 when it has none. */
   public static int previewHeight(int module) {
      try {
         int h = MoreHud.previewHeight(module);
         if (h <= 0) h = MoreCombat.previewHeight(module);
         if (h <= 0) h = MoreVisual.previewHeight(module);
         if (h <= 0) h = MoreQol.previewHeight(module);
         if (h <= 0) h = MoreWorld.previewHeight(module);
         if (h <= 0) h = MoreFun.previewHeight(module);
         if (h <= 0) h = WorldChange.previewHeight(module);
         return h;
      } catch (Throwable t) {
         return 0;
      }
   }

   /** Draws the module's panel (or effect) centred in a settings row, as it looks right now. */
   public static void preview(DrawContext ctx, int module, int x, int y, int w, int h) {
      MinecraftClient mc = MinecraftClient.getInstance();
      ctx.fill(x, y, x + w, y + h, 0x30000000);
      if (mc.player == null || mc.world == null) {
         String t = "Join a world to see the preview";
         ctx.drawCenteredTextWithShadow(mc.textRenderer, t, x + w / 2, y + h / 2 - 4, 0xFF9AA4B0);
         return;
      }
      ctx.enableScissor(x, y, x + w, y + h);
      previewing = true;
      try {
         if (MoreHud.previewHeight(module) > 0) MoreHud.preview(ctx, mc, module, x, y, w, h);
         else if (MoreCombat.previewHeight(module) > 0) MoreCombat.preview(ctx, mc, module, x, y, w, h);
         else if (MoreVisual.previewHeight(module) > 0) MoreVisual.preview(ctx, mc, module, x, y, w, h);
         else if (MoreQol.previewHeight(module) > 0) MoreQol.preview(ctx, mc, module, x, y, w, h);
         else if (MoreWorld.previewHeight(module) > 0) MoreWorld.preview(ctx, mc, module, x, y, w, h);
         else if (WorldChange.previewHeight(module) > 0) WorldChange.preview(ctx, mc, module, x, y, w, h);
         else MoreFun.preview(ctx, mc, module, x, y, w, h);
      } catch (Throwable t) {
         System.err.println("[voidcyan] preview of " + NAMES[module] + " failed: " + t);
      } finally {
         previewing = false;
         ctx.disableScissor();
      }
   }

   /**
    * A ring (or part of one) at the given scaled-pixel center, drawn in real pixels so it stays smooth at any GUI scale.
    * from/to are in turns (0 = top, clockwise).
    */
   static void ring(DrawContext ctx, float cx, float cy, float radius, float thick, float from, float to, int argb) {
      if (to <= from) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      float sf = (float)mc.getWindow().getScaleFactor();
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().scale(1.0F / sf, 1.0F / sf);
      float r = radius * sf, t = Math.max(1.0F, thick * sf);
      float x0 = cx * sf, y0 = cy * sf;
      int steps = Math.max(8, Math.round(r * 6.2832F * (to - from) / 1.5F));
      for (int s = 0; s <= steps; s++) {
         double a = (from + (to - from) * s / (double)steps) * Math.PI * 2.0;
         float px = x0 + (float)Math.sin(a) * r, py = y0 - (float)Math.cos(a) * r;
         int ix = Math.round(px - t / 2.0F), iy = Math.round(py - t / 2.0F), it = Math.round(t);
         ctx.fill(ix, iy, ix + it, iy + it, argb);
      }
      ctx.getMatrices().popMatrix();
   }

   /** A filled circle in scaled pixels, drawn line by line in real pixels. */
   static void disc(DrawContext ctx, float cx, float cy, float radius, int argb) {
      MinecraftClient mc = MinecraftClient.getInstance();
      float sf = (float)mc.getWindow().getScaleFactor();
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().scale(1.0F / sf, 1.0F / sf);
      float r = radius * sf, x0 = cx * sf, y0 = cy * sf;
      for (int dy = (int)-r; dy <= (int)r; dy++) {
         int half = (int)Math.sqrt(Math.max(0.0F, r * r - dy * dy));
         ctx.fill(Math.round(x0) - half, Math.round(y0) + dy, Math.round(x0) + half + 1, Math.round(y0) + dy + 1, argb);
      }
      ctx.getMatrices().popMatrix();
   }

   static String secs(double s) {
      if (s >= 60.0) {
         int t = (int)Math.round(s);
         return t / 60 + "m " + t % 60 + "s";
      }
      return String.format(java.util.Locale.ROOT, "%.1fs", Math.max(0.0, s));
   }

   static void sound(String id, float pitch, float volume) {
      try {
         SoundEvent e = Registries.SOUND_EVENT.get(Identifier.of(id));
         if (e != null) MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, volume));
      } catch (Throwable ignored) {
      }
   }

   static long now() {
      return System.currentTimeMillis();
   }

   /** Dev visual test: presses the settings button of a module that shows this text. */
   public static void uiTestButton(int module, String button) {
      for (Opt o : Opt.ALL) {
         if (o.module == module && o.type == Opt.BUTTON && button.equals(o.s()) && o.action != null) {
            o.action.run();
            return;
         }
      }
      System.out.println("[uitest] no button " + button + " on " + NAMES[module]);
   }

   /** Dev visual test: sets an option by its key. */
   public static void uiTestSet(String key, double v) {
      for (Opt o : Opt.ALL) {
         if (key.equals(o.key)) {
            o.set(v);
            return;
         }
      }
      System.out.println("[uitest] no option " + key);
   }

   private static double[] testValues;
   private static String[] testTexts;
   private static boolean[] testOn;
   private static float[][] testPos;

   /** Dev visual test: remembers every option and on/off state, so a test can put them back after. */
   public static void uiTestSnapshot() {
      testValues = new double[Opt.ALL.size()];
      testTexts = new String[Opt.ALL.size()];
      for (int i = 0; i < Opt.ALL.size(); i++) {
         testValues[i] = Opt.ALL.get(i).v;
         testTexts[i] = Opt.ALL.get(i).text;
      }
      testOn = on.clone();
      testPos = new float[Pos.ALL.size()][];
      for (int i = 0; i < Pos.ALL.size(); i++) testPos[i] = new float[]{Pos.ALL.get(i).x, Pos.ALL.get(i).y, Pos.ALL.get(i).scale};
   }

   public static void uiTestRestore() {
      if (testValues == null) return;
      for (int i = 0; i < Opt.ALL.size() && i < testValues.length; i++) {
         Opt.ALL.get(i).v = testValues[i];
         Opt.ALL.get(i).text = testTexts[i];
      }
      System.arraycopy(testOn, 0, on, 0, on.length);
      for (int i = 0; i < Pos.ALL.size() && i < testPos.length; i++) {
         Pos.ALL.get(i).x = Math.round(testPos[i][0]);
         Pos.ALL.get(i).y = Math.round(testPos[i][1]);
         Pos.ALL.get(i).scale = testPos[i][2];
      }
      testValues = null;
   }
}
