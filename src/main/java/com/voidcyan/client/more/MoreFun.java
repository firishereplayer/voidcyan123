package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.voidcyan.client.module.WaypointRenderer;
import com.voidcyan.client.social.FriendManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.advancement.AdvancementDisplay;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementFrame;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Fun: Footprints, Celebrations, Name Gradient, AFK Screensaver. */
public final class MoreFun {
   private MoreFun() {
   }

   static void init() {
      // Celebrations go in a later HUD phase than the panels, so the banner and confetti are never under one
      net.minecraft.util.Identifier top = net.minecraft.util.Identifier.of("voidcyan", "celebrations");
      net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, top);
      net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(top, (ctx, tc) -> MoreModules.renderTop(ctx));
   }

   static void tick(MinecraftClient mc) {
      tickFootprints(mc);
      tickCelebrations(mc);
      tickAfk(mc);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
   }

   static void renderOverlay(DrawContext ctx, MinecraftClient mc) {
      if (on[AFK]) drawAfkOverlay(ctx, mc);
   }

   /** Over everything on the HUD, the panels included. */
   static void renderTop(DrawContext ctx, MinecraftClient mc) {
      boolean free = mc.currentScreen == null || mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen;
      if (on[CELEBRATIONS] && free && live != null && !afkCovering()) {
         live.update();
         live.draw(ctx, mc, 0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), 1.0F);
         if (!live.alive()) live = null;
      }
   }

   /** For the screenshot test: how many prints there are and where the trail starts and ends. */
   static String debugPrints() {
      if (prints.isEmpty()) return "no prints";
      Print a = prints.peekFirst(), b = prints.peekLast();
      MinecraftClient mc = MinecraftClient.getInstance();
      String at = mc.player == null ? "" : ", player at " + Math.round(mc.player.getX()) + "," + Math.round(mc.player.getZ());
      return prints.size() + " prints, first " + Math.round(a.x()) + "," + Math.round(a.z()) + " last " + Math.round(b.x()) + "," + Math.round(b.z()) + at;
   }

   static int previewHeight(int module) {
      return switch (module) {
         case FOOTPRINTS -> 60;
         case CELEBRATIONS -> 96;
         case NAME_GRADIENT -> 44;
         case AFK -> 92;
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      switch (module) {
         case FOOTPRINTS -> previewFootprints(ctx, x, y, w, h);
         case CELEBRATIONS -> previewCelebrations(ctx, mc, x, y, w, h);
         case NAME_GRADIENT -> previewGradient(ctx, mc, x, y, w, h);
         case AFK -> previewAfk(ctx, mc, x, y, w, h);
         default -> {
         }
      }
   }

   // ================================================================ Footprints

   static final Opt FP_WHO = Opt.pick(FOOTPRINTS, "fp.who", "Whose steps", new String[]{"Only you", "You and friends", "Everyone"}, 0);
   static final Opt FP_STYLE = Opt.pick(FOOTPRINTS, "fp.style", "Print", new String[]{"Shoe", "Paw", "Dots"}, 0);
   static final Opt FP_TIME = Opt.num(FOOTPRINTS, "fp.time", "Fade after", 2, 30, 8).fmt(v -> v + " s");
   static final Opt FP_MODE = Opt.pick(FOOTPRINTS, "fp.mode", "Color", new String[]{"Theme", "Custom", "Rainbow", "Mud"}, 0);
   static final Opt FP_COLOR = Opt.color(FOOTPRINTS, "fp.color", "Custom color", 0x7FE8FF).when(() -> FP_MODE.i() == 1);
   static final Opt FP_SIZE = Opt.num(FOOTPRINTS, "fp.size", "Size", 50, 200, 100).fmt(v -> v + "%");
   static final Opt FP_SNEAK = Opt.bool(FOOTPRINTS, "fp.sneak", "Leave prints while sneaking", true);

   /** Each print is a few rectangles, in hundredths of a block: {forward0, side0, forward1, side1}. */
   private static final int[][][] SHAPES = {
      {{-2, -5, 13, 5}, {-13, -4, -5, 4}},
      {{-6, -5, 2, 5}, {4, -8, 8, -4}, {6, -2, 10, 2}, {4, 4, 8, 8}},
      {{-3, -3, 3, 3}}
   };
   private static final float STEP = 0.62F, SIDE = 0.15F;
   /** The shapes are drawn this much bigger in the world than in the settings preview. */
   private static final float WORLD_SIZE = 1.6F;

   private record Print(double x, double y, double z, float angle, long born, int rgb) {
   }

   private static final ArrayDeque<Print> prints = new ArrayDeque<>();
   /** Per player: {lastX, lastZ, distance since the last print, side}. */
   private static final Map<Integer, double[]> walkers = new HashMap<>();
   private static Object fpWorld;

   private static boolean tracks(MinecraftClient mc, PlayerEntity p) {
      if (p == mc.player) return true;
      return switch (FP_WHO.i()) {
         case 1 -> FriendManager.isFriend(p.getName().getString());
         case 2 -> true;
         default -> false;
      };
   }

   private static int printColor(MinecraftClient mc, double x, double y, double z) {
      return switch (FP_MODE.i()) {
         case 1 -> FP_COLOR.argb() & 0xFFFFFF;
         case 2 -> MoreVisual.hue(4000L, 0.7F);
         case 3 -> {
            int light = mc.world.getLightLevel(BlockPos.ofFloored(x, y + 0.2, z));
            yield MoreVisual.scaleRgb(0x5A3E28, 0.35F + 0.65F * light / 15.0F);
         }
         default -> theme() & 0xFFFFFF;
      };
   }

   private static void tickFootprints(MinecraftClient mc) {
      if (!on[FOOTPRINTS] || mc.world == null || mc.player == null) {
         prints.clear();
         walkers.clear();
         fpWorld = null;
         return;
      }
      if (mc.world != fpWorld) {
         fpWorld = mc.world;
         prints.clear();
         walkers.clear();
      }
      long life = FP_TIME.i() * 1000L, t = now();
      while (!prints.isEmpty() && t - prints.peekFirst().born > life) prints.pollFirst();
      java.util.Set<Integer> seen = new java.util.HashSet<>();
      for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
         if (p.squaredDistanceTo(mc.player) > 32 * 32 || !tracks(mc, p)) continue;
         seen.add(p.getId());
         double[] s = walkers.get(p.getId());
         if (s == null) {
            walkers.put(p.getId(), new double[]{p.getX(), p.getZ(), 0.0, 0.0});
            continue;
         }
         double dx = p.getX() - s[0], dz = p.getZ() - s[1], len = Math.sqrt(dx * dx + dz * dz);
         s[0] = p.getX();
         s[1] = p.getZ();
         boolean skip = !p.isOnGround() || p.isTouchingWater() || p.isSpectator() || p.isInvisible() || p.isSneaking() && !FP_SNEAK.b();
         if (skip || len > 3.0 || len < 1.0E-4) {
            if (skip || len > 3.0) s[2] = 0.0;
            continue;
         }
         float angle = (float)Math.atan2(dz, dx);
         double need = STEP - s[2];
         while (need <= len) {
            double k = need / len;
            double px = p.getX() - dx + dx * k, pz = p.getZ() - dz + dz * k;
            double side = s[3] == 0.0 ? -SIDE : SIDE;
            s[3] = 1.0 - s[3];
            px += -Math.sin(angle) * side;
            pz += Math.cos(angle) * side;
            prints.addLast(new Print(px, p.getY(), pz, angle, t, printColor(mc, px, p.getY(), pz)));
            if (prints.size() > 600) prints.pollFirst();
            need += STEP;
         }
         s[2] = len - (need - STEP);
      }
      walkers.keySet().retainAll(seen);
   }

   private static void renderFootprints(WorldRenderContext ctx, MinecraftClient mc) {
      if (!on[FOOTPRINTS] || prints.isEmpty()) return;
      MatrixStack matrices = ctx.matrices();
      VertexConsumerProvider consumers = ctx.consumers();
      if (matrices == null || consumers == null) return;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      Matrix4f m = matrices.peek().getPositionMatrix();
      VertexConsumer vc = consumers.getBuffer(WaypointRenderer.quadLayer(false));
      long life = FP_TIME.i() * 1000L, t = now();
      float size = FP_SIZE.i() / 100.0F * WORLD_SIZE;
      int[][] shape = SHAPES[FP_STYLE.i()];
      for (Print p : prints) {
         float age = (t - p.born) / (float)life;
         if (age >= 1.0F) continue;
         float a = Math.min(1.0F, (1.0F - age) * 3.0F) * 0.8F;
         int c = Math.round(a * 255.0F) << 24 | p.rgb;
         float cos = (float)Math.cos(p.angle), sin = (float)Math.sin(p.angle);
         float cx = (float)(p.x - cam.x), cy = (float)(p.y + 0.015 - cam.y), cz = (float)(p.z - cam.z);
         for (int[] r : shape) {
            float u0 = r[0] / 100.0F * size, v0 = r[1] / 100.0F * size, u1 = r[2] / 100.0F * size, v1 = r[3] / 100.0F * size;
            flat(vc, m, cx, cy, cz, cos, sin, u0, v0, u1, v1, c);
         }
      }
   }

   /** A flat rectangle on the ground, turned to face the walking direction, drawn from both sides. */
   private static void flat(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float cos, float sin, float u0, float v0, float u1, float v1, int c) {
      float ax = cx + u0 * cos - v0 * sin, az = cz + u0 * sin + v0 * cos;
      float bx = cx + u1 * cos - v0 * sin, bz = cz + u1 * sin + v0 * cos;
      float dx = cx + u1 * cos - v1 * sin, dz = cz + u1 * sin + v1 * cos;
      float ex = cx + u0 * cos - v1 * sin, ez = cz + u0 * sin + v1 * cos;
      vc.vertex(m, ax, cy, az).color(c);
      vc.vertex(m, bx, cy, bz).color(c);
      vc.vertex(m, dx, cy, dz).color(c);
      vc.vertex(m, ex, cy, ez).color(c);
      vc.vertex(m, ex, cy, ez).color(c);
      vc.vertex(m, dx, cy, dz).color(c);
      vc.vertex(m, bx, cy, bz).color(c);
      vc.vertex(m, ax, cy, az).color(c);
   }

   private static void previewFootprints(DrawContext ctx, int x, int y, int w, int h) {
      // A walk across the row, seen from above
      ctx.fill(x, y, x + w, y + h, 0x40303A28);
      long t = now();
      long period = 330L;
      long k = t / period;
      float fade = Math.min(FP_TIME.i(), 6) * 1000.0F;
      float size = FP_SIZE.i() / 100.0F * 0.45F;
      int[][] shape = SHAPES[FP_STYLE.i()];
      int span = w + 40;
      for (int j = 0; j < 24; j++) {
         long idx = k - j;
         float age = (t - idx * period) / fade;
         if (age >= 1.0F) break;
         float a = Math.min(1.0F, (1.0F - age) * 3.0F) * 0.85F;
         float px = x - 20 + Math.floorMod(idx * 13L, span);
         float path = (float)Math.sin(idx * 0.21) * 7.0F;
         float slope = (float)Math.atan2(Math.cos(idx * 0.21) * 7.0 * 0.21, 13.0);
         float py = y + h / 2.0F + path + (idx % 2L == 0L ? -5.0F : 5.0F);
         int rgb = switch (FP_MODE.i()) {
            case 1 -> FP_COLOR.argb() & 0xFFFFFF;
            case 2 -> java.awt.Color.HSBtoRGB(idx * 0.05F % 1.0F, 0.7F, 1.0F) & 0xFFFFFF;
            case 3 -> 0x6A4A30;
            default -> theme() & 0xFFFFFF;
         };
         int c = Math.round(a * 255.0F) << 24 | rgb;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(px, py);
         ctx.getMatrices().rotate(slope);
         ctx.getMatrices().scale(size, size);
         for (int[] r : shape) ctx.fill(r[0], r[1], r[2], r[3], c);
         ctx.getMatrices().popMatrix();
      }
   }

   // ================================================================ Celebrations

   static final Opt CE_LEVEL = Opt.bool(CELEBRATIONS, "ce.level", "On level ups", true);
   static final Opt CE_EVERY = Opt.num(CELEBRATIONS, "ce.every", "Every", 1, 30, 5).fmt(v -> v == 1 ? "Every level" : "Every " + v + " levels").when(CE_LEVEL::b);
   static final Opt CE_ADV = Opt.bool(CELEBRATIONS, "ce.adv", "On advancements", true);
   static final Opt CE_STYLE = Opt.pick(CELEBRATIONS, "ce.style", "Style", new String[]{"Confetti rain", "Side cannons", "Fireworks burst"}, 1);
   static final Opt CE_AMOUNT = Opt.num(CELEBRATIONS, "ce.amount", "Amount", 20, 300, 120);
   static final Opt CE_COLORS = Opt.pick(CELEBRATIONS, "ce.colors", "Colors", new String[]{"Party", "Theme", "Gold", "Rainbow"}, 0);
   static final Opt CE_BANNER = Opt.bool(CELEBRATIONS, "ce.banner", "Big banner text", true);
   static final Opt CE_SOUND = Opt.bool(CELEBRATIONS, "ce.sound", "Sound", true);
   static final Opt CE_TIME = Opt.num(CELEBRATIONS, "ce.time", "Length", 2, 8, 4).fmt(v -> v + " s");
   static final Opt CE_TEST = Opt.button(CELEBRATIONS, "Try it", "Celebrate", () -> {
      MinecraftClient.getInstance().setScreen(null);
      celebrate("Nice!", "This is how it looks", false);
   }).desc("Closes the menu to show it");

   private static final int[] PARTY = {0xFF4D6D, 0xFFC24D, 0x4DE8FF, 0x7BFF6B, 0xB86BFF, 0xFF8AE0};
   private static final int[] GOLD = {0xFFD54A, 0xFFE98A, 0xE0A82E, 0xFFF4C2};

   private static Burst live, demo;
   private static int prevLevel = -1;
   private static Object ceWorld;
   private static long twinkleAt, blastAt;

   private static int pieceColor(Random r) {
      return switch (CE_COLORS.i()) {
         case 1 -> {
            int t = theme() & 0xFFFFFF;
            int[] set = {t, mix(0xFF000000 | t, 0xFFFFFFFF, 0.5F) & 0xFFFFFF, MoreVisual.scaleRgb(t, 0.7F), 0xFFFFFF};
            yield set[r.nextInt(set.length)];
         }
         case 2 -> GOLD[r.nextInt(GOLD.length)];
         case 3 -> java.awt.Color.HSBtoRGB(r.nextFloat(), 0.75F, 1.0F) & 0xFFFFFF;
         default -> PARTY[r.nextInt(PARTY.length)];
      };
   }

   private static void celebrate(String title, String sub, boolean big) {
      if (!on[CELEBRATIONS]) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      Burst b = new Burst();
      int amount = Math.round(CE_AMOUNT.i() * (big ? 1.6F : 1.0F));
      b.spawn(CE_STYLE.i(), amount, 0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 1.0F, new Random());
      b.life = CE_TIME.i() * (big ? 1.4F : 1.0F);
      if (CE_BANNER.b()) {
         b.title = title;
         b.sub = sub;
      }
      live = b;
      if (CE_SOUND.b()) {
         if (CE_STYLE.i() == 2) {
            sound("minecraft:entity.firework_rocket.launch", 1.0F, 0.7F);
            blastAt = now() + 450L;
            twinkleAt = now() + 1050L;
         } else {
            sound("minecraft:entity.firework_rocket.launch", 1.3F, 0.7F);
            if (big) sound("minecraft:ui.toast.challenge_complete", 1.0F, 0.5F);
         }
      }
   }

   private static void tickCelebrations(MinecraftClient mc) {
      if (blastAt > 0L && now() >= blastAt) {
         blastAt = 0L;
         sound("minecraft:entity.firework_rocket.blast", 1.0F, 0.8F);
      }
      if (twinkleAt > 0L && now() >= twinkleAt) {
         twinkleAt = 0L;
         sound("minecraft:entity.firework_rocket.twinkle", 1.0F, 0.7F);
      }
      if (!on[CELEBRATIONS] || mc.player == null || mc.world == null) {
         prevLevel = -1;
         ceWorld = null;
         return;
      }
      if (mc.world != ceWorld) {
         ceWorld = mc.world;
         prevLevel = -1;
      }
      int lvl = mc.player.experienceLevel;
      if (prevLevel >= 0 && lvl > prevLevel && CE_LEVEL.b()) {
         int n = CE_EVERY.i();
         if (lvl / n > prevLevel / n) celebrate("Level " + lvl + "!", lvl >= 30 ? "Ready for the best enchantments" : "Keep it up", lvl % 10 == 0);
      }
      prevLevel = lvl;
   }

   /** An advancement toast just showed up. */
   static void onAdvancement(AdvancementEntry entry) {
      if (!on[CELEBRATIONS] || !CE_ADV.b() || entry == null) return;
      Optional<AdvancementDisplay> d = entry.value().display();
      if (d.isEmpty()) return;
      boolean challenge = d.get().getFrame() == AdvancementFrame.CHALLENGE;
      celebrate(challenge ? "Challenge complete!" : "Advancement made!", d.get().getTitle().getString(), challenge);
   }

   private static final class Piece {
      float x, y, vx, vy, rot, vr, w, h, grav, drag, delay;
      /** Fastest fall (0 = no limit), so paper floats down like real confetti. */
      float term;
      /** Hidden from this time on (0 = never), for the rocket that turns into a burst. */
      float until;
      int rgb;
      boolean spark;
   }

   private static final class Burst {
      final List<Piece> pieces = new ArrayList<>();
      long start = now(), last = now();
      float life = 4.0F;
      String title, sub;
      int style = -1, colors = -1;

      void spawn(int style, int amount, float bx, float by, float bw, float bh, float s, Random r) {
         start = last = now();
         pieces.clear();
         switch (style) {
            case 0 -> {
               for (int i = 0; i < amount; i++) {
                  Piece p = confetti(r, s);
                  p.x = bx + r.nextFloat() * bw;
                  p.y = by - 6.0F * s - r.nextFloat() * bh * 0.7F;
                  p.vx = (r.nextFloat() - 0.5F) * 30.0F * s;
                  p.vy = (35.0F + r.nextFloat() * 55.0F) * s;
                  p.grav = 12.0F * s;
                  p.drag = 0.4F;
                  pieces.add(p);
               }
            }
            case 1 -> {
               float g = bh * 1.3F;
               for (int i = 0; i < amount; i++) {
                  Piece p = confetti(r, s);
                  boolean left = i % 2 == 0;
                  p.x = left ? bx : bx + bw;
                  p.y = by + bh;
                  float height = bh * (0.45F + r.nextFloat() * 0.5F);
                  p.vy = -(float)Math.sqrt(2.0F * g * height);
                  float reach = bw * (0.12F + r.nextFloat() * 0.38F);
                  p.vx = (left ? 1 : -1) * reach * 1.3F;
                  p.grav = g;
                  p.drag = 0.9F;
                  p.term = bh * (0.08F + r.nextFloat() * 0.07F);
                  p.delay = r.nextFloat() * 0.35F;
                  pieces.add(p);
               }
            }
            default -> {
               int centers = 3 + r.nextInt(3);
               float rise = 0.45F;
               for (int c = 0; c < centers; c++) {
                  float cx = bx + bw * (0.15F + r.nextFloat() * 0.7F), cy = by + bh * (0.15F + r.nextFloat() * 0.35F);
                  float delay = rise + c * 0.35F + r.nextFloat() * 0.15F;
                  int rgb = pieceColor(r);
                  // the rocket going up, gone the moment it bursts
                  Piece rk = new Piece();
                  rk.x = cx;
                  rk.y = by + bh;
                  rk.vy = -(by + bh - cy) / rise;
                  rk.delay = delay - rise;
                  rk.until = delay;
                  rk.w = rk.h = Math.max(1.5F, 2.0F * s);
                  rk.rgb = 0xFFF0C8;
                  rk.spark = true;
                  pieces.add(rk);
                  int n = Math.max(8, amount / centers);
                  for (int i = 0; i < n; i++) {
                     Piece p = new Piece();
                     double a = r.nextDouble() * Math.PI * 2.0;
                     float sp = bh * (0.14F + r.nextFloat() * 0.24F);
                     p.x = cx;
                     p.y = cy;
                     p.vx = (float)Math.cos(a) * sp;
                     p.vy = (float)Math.sin(a) * sp;
                     p.grav = bh * 0.12F;
                     p.drag = 1.4F;
                     p.delay = delay;
                     p.w = p.h = Math.max(1.5F, (1.5F + r.nextFloat() * 1.5F) * s);
                     p.rgb = r.nextInt(4) == 0 ? 0xFFFFFF : rgb;
                     p.spark = true;
                     pieces.add(p);
                  }
               }
            }
         }
      }

      private Piece confetti(Random r, float s) {
         Piece p = new Piece();
         p.w = (2.0F + r.nextFloat() * 2.0F) * s;
         p.h = (4.0F + r.nextFloat() * 3.0F) * s;
         p.rot = r.nextFloat() * 6.2832F;
         p.vr = (r.nextFloat() - 0.5F) * 10.0F;
         p.rgb = pieceColor(r);
         return p;
      }

      boolean alive() {
         return now() - start < life * 1000.0F;
      }

      void update() {
         long t = now();
         // small steps, so the pieces keep real time even when the game runs slowly
         float total = Math.max(0.0F, Math.min(1.0F, (t - last) / 1000.0F));
         float base = (last - start) / 1000.0F;
         last = t;
         int steps = Math.max(1, (int)Math.ceil(total / 0.03F));
         float dt = total / steps;
         for (int st = 1; st <= steps; st++) {
            float elapsed = base + dt * st;
            for (Piece p : pieces) {
               if (elapsed < p.delay) continue;
               p.vy += p.grav * dt;
               float k = Math.max(0.0F, 1.0F - p.drag * dt);
               p.vx *= k;
               p.vy *= p.spark ? k : Math.max(0.0F, 1.0F - p.drag * 0.3F * dt);
               if (p.term > 0.0F && p.vy > p.term) p.vy += (p.term - p.vy) * Math.min(1.0F, 6.0F * dt);
               p.x += p.vx * dt;
               p.y += p.vy * dt;
               p.rot += p.vr * dt;
            }
         }
      }

      void draw(DrawContext ctx, MinecraftClient mc, float bx, float by, float bw, float bh, float bannerScale) {
         float elapsed = (now() - start) / 1000.0F;
         float out = Math.min(1.0F, Math.max(0.0F, (life - elapsed) / (life * 0.3F)));
         for (Piece p : pieces) {
            if (elapsed < p.delay || p.until > 0.0F && elapsed >= p.until) continue;
            float a = out;
            if (p.spark) a *= Math.max(0.0F, 1.0F - (elapsed - p.delay) / 2.0F);
            if (a <= 0.02F || p.y > by + bh + 10.0F) continue;
            int c = Math.round(a * 255.0F) << 24 | p.rgb;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(p.x, p.y);
            if (p.spark) {
               int s = Math.max(1, Math.round(p.w));
               // a short streak behind it, along the way it flies
               for (int j = 4; j >= 1; j--) {
                  int tx = Math.round(-p.vx * 0.035F * j), ty = Math.round(-p.vy * 0.035F * j);
                  int ta = Math.round(a * (1.0F - j * 0.2F) * 255.0F);
                  if ((tx != 0 || ty != 0) && ta > 4) ctx.fill(tx, ty, tx + s, ty + s, ta << 24 | p.rgb);
               }
               int ga = Math.round(a * 0.28F * 255.0F);
               if (ga > 4) ctx.fill(-s, -s, s * 2, s * 2, ga << 24 | p.rgb);
               ctx.fill(0, 0, s, s, c);
               // a white-hot middle while it is new
               int wa = Math.round(a * Math.max(0.0F, 1.0F - (elapsed - p.delay) / 0.6F) * 255.0F);
               if (wa > 4 && s >= 2) ctx.fill(0, 0, s - 1, s - 1, wa << 24 | 0xFFFFFF);
            } else {
               ctx.getMatrices().rotate(p.rot);
               int hw = Math.max(1, Math.round(p.w * Math.abs((float)Math.cos(p.rot * 1.7F)))), hh = Math.max(1, Math.round(p.h));
               ctx.fill(-hw / 2, -hh / 2, -hw / 2 + hw, -hh / 2 + hh, c);
            }
            ctx.getMatrices().popMatrix();
         }
         if (title == null) return;
         float in = Math.min(1.0F, elapsed / 0.3F);
         float pop = 1.0F + 0.25F * (1.0F - in) * (1.0F - in);
         float a = in * out;
         if (a <= 0.03F) return;
         int col = Math.round(a * 255.0F) << 24 | theme() & 0xFFFFFF;
         int white = Math.round(a * 255.0F) << 24 | 0xFFFFFF;
         float s = bannerScale * 3.0F * pop;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(bx + bw / 2.0F, by + bh * 0.26F);
         ctx.getMatrices().scale(s, s);
         ctx.drawCenteredTextWithShadow(mc.textRenderer, title, 0, -4, col);
         ctx.getMatrices().popMatrix();
         if (sub != null && !sub.isEmpty()) {
            float ss = bannerScale * 1.3F;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(bx + bw / 2.0F, by + bh * 0.26F + 18.0F * bannerScale * pop);
            ctx.getMatrices().scale(ss, ss);
            ctx.drawCenteredTextWithShadow(mc.textRenderer, sub, 0, 0, white);
            ctx.getMatrices().popMatrix();
         }
      }
   }

   private static void previewCelebrations(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      long cycle = CE_TIME.i() * 1000L + 400L;
      if (demo == null || now() - demo.start > cycle || demo.style != CE_STYLE.i() || demo.colors != CE_COLORS.i()) {
         demo = new Burst();
         demo.style = CE_STYLE.i();
         demo.colors = CE_COLORS.i();
         demo.spawn(CE_STYLE.i(), Math.max(12, CE_AMOUNT.i() / 3), x, y, w, h, 0.7F, new Random());
         demo.life = CE_TIME.i();
         demo.title = CE_BANNER.b() ? "Level 30!" : null;
         demo.sub = "Keep it up";
      }
      demo.title = CE_BANNER.b() ? "Level 30!" : null;
      demo.update();
      demo.draw(ctx, mc, x, y, w, h, 0.55F);
   }

   // ================================================================ Name Gradient

   static final Opt NG_WHO = Opt.pick(NAME_GRADIENT, "ng.who", "Whose names", new String[]{"You and friends", "Everyone", "Only you"}, 0)
      .desc("Your own name tag only shows in third person");
   static final Opt NG_STYLE = Opt.pick(NAME_GRADIENT, "ng.style", "Colors", new String[]{"Two colors", "Theme", "Rainbow", "Fire", "Ocean", "Toxic"}, 0);
   static final Opt NG_C1 = Opt.color(NAME_GRADIENT, "ng.c1", "First color", 0x4DE8FF).when(() -> NG_STYLE.i() == 0);
   static final Opt NG_C2 = Opt.color(NAME_GRADIENT, "ng.c2", "Second color", 0xB86BFF).when(() -> NG_STYLE.i() == 0);
   static final Opt NG_SPEED = Opt.num(NAME_GRADIENT, "ng.speed", "Flow speed", 0, 100, 40).fmt(v -> v == 0 ? "Still" : v + "%");
   static final Opt NG_BOLD = Opt.bool(NAME_GRADIENT, "ng.bold", "Bold", false);

   private static final int[][] PALETTES = {
      {0xFF3A1A, 0xFF9A1A, 0xFFE04D},
      {0x1A6BFF, 0x29D3FF, 0x8AF7E4},
      {0x6BFF3A, 0xD8FF4D, 0x2BBF5A}
   };

   /** The color at t (0-1 along the name), with the flow added. */
   private static int gradientAt(float t) {
      float phase = NG_SPEED.i() == 0 ? 0.0F : (float)(now() * (NG_SPEED.i() / 100.0) / 1600.0 % 1.0);
      float u = ((t * 0.9F + phase) % 1.0F + 1.0F) % 1.0F;
      float k = u < 0.5F ? u * 2.0F : 2.0F - u * 2.0F;
      return switch (NG_STYLE.i()) {
         case 1 -> {
            int th = 0xFF000000 | theme();
            yield mix(th, mix(th, 0xFFFFFFFF, 0.65F), k) & 0xFFFFFF;
         }
         case 2 -> java.awt.Color.HSBtoRGB(u, 0.7F, 1.0F) & 0xFFFFFF;
         case 3, 4, 5 -> {
            int[] p = PALETTES[NG_STYLE.i() - 3];
            float f = k * (p.length - 1);
            int i = Math.min(p.length - 2, (int)f);
            yield mix(0xFF000000 | p[i], 0xFF000000 | p[i + 1], f - i) & 0xFFFFFF;
         }
         default -> mix(0xFF000000 | NG_C1.argb(), 0xFF000000 | NG_C2.argb(), k) & 0xFFFFFF;
      };
   }

   /** The text with the chars in [from, to) colored along the gradient; everything else keeps its style. */
   private static Text gradient(Text text, int from, int to) {
      MutableText out = Text.empty();
      int[] pos = {0};
      boolean bold = NG_BOLD.b();
      int span = Math.max(1, to - from - 1);
      text.visit((style, s) -> {
         int off = pos[0], end = off + s.length();
         int a = Math.max(off, Math.min(end, from)), b = Math.max(a, Math.min(end, to));
         if (a > off) out.append(Text.literal(s.substring(0, a - off)).setStyle(style));
         for (int i = a; i < b; i++) {
            Style st = style.withColor(gradientAt((i - from) / (float)span));
            if (bold) st = st.withBold(true);
            out.append(Text.literal(String.valueOf(s.charAt(i - off))).setStyle(st));
         }
         if (end > b) out.append(Text.literal(s.substring(b - off)).setStyle(style));
         pos[0] = end;
         return Optional.empty();
      }, Style.EMPTY);
      return out;
   }

   static Text nameGradient(Text text, int id, Text shownName) {
      if (!on[NAME_GRADIENT] || text == null) return text;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null || !(mc.world.getEntityById(id) instanceof PlayerEntity p)) return text;
      String real = p.getName().getString();
      boolean ok = switch (NG_WHO.i()) {
         case 1 -> true;
         case 2 -> p == mc.player;
         default -> p == mc.player || FriendManager.isFriend(real);
      };
      if (!ok) return text;
      String full = text.getString();
      String name = shownName != null ? shownName.getString() : real;
      int at = name.isEmpty() ? -1 : full.indexOf(name);
      if (at < 0 && !real.equals(name)) {
         name = real;
         at = full.indexOf(real);
      }
      return at < 0 ? gradient(text, 0, full.length()) : gradient(text, at, at + name.length());
   }

   private static void previewGradient(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      Text t = gradient(Text.literal("Kestrel"), 0, 7);
      int tw = mc.textRenderer.getWidth(t);
      float s = 2.0F;
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x + w / 2.0F, y + h / 2.0F);
      ctx.getMatrices().scale(s, s);
      ctx.fill(-tw / 2 - 2, -6, tw / 2 + 2, 4, 0x55000000);
      ctx.drawText(mc.textRenderer, t, -tw / 2, -5, 0xFFFFFFFF, false);
      ctx.getMatrices().popMatrix();
   }

   // ================================================================ AFK Screensaver

   static final Opt AFK_TIME = Opt.num(AFK, "afk.time", "Start after", 1, 30, 3).fmt(v -> v + " min idle");
   static final Opt AFK_SCENE = Opt.pick(AFK, "afk.scene", "Scene", new String[]{"Night sky", "Aurora", "Drift", "Sunset waves"}, 0);
   static final Opt AFK_CLOCK = Opt.bool(AFK, "afk.clock", "Big clock", true);
   static final Opt AFK_24 = Opt.bool(AFK, "afk.24", "24-hour clock", true).when(AFK_CLOCK::b);
   static final Opt AFK_STATS = Opt.bool(AFK, "afk.stats", "Health, food and time away", true);
   static final Opt AFK_DARK = Opt.num(AFK, "afk.dark", "Cover", 30, 100, 85).fmt(v -> v + "%");
   static final Opt AFK_FADE = Opt.num(AFK, "afk.fade", "Fade in", 0, 10, 2).fmt(v -> v == 0 ? "Instant" : v + " s");
   static final Opt AFK_TEST = Opt.button(AFK, "See it now", "Show", MoreFun::afkNow).desc("Closes the menu; move or press a key to come back");

   private static long idleSince = now();
   private static long shownAt;
   private static double lastMx, lastMy;
   private static float lastYaw, lastPitch;
   private static Screen lastScreen;
   private static int settle;
   private static float shown;

   private static void afkNow() {
      MinecraftClient mc = MinecraftClient.getInstance();
      mc.setScreen(null);
      lastScreen = null;
      settle = 3;
      idleSince = now() - AFK_TIME.i() * 60000L - 1L;
      shownAt = 0L;
   }

   private static boolean anyKey(MinecraftClient mc) {
      var o = mc.options;
      return o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed() || o.jumpKey.isPressed()
         || o.sneakKey.isPressed() || o.attackKey.isPressed() || o.useKey.isPressed() || o.sprintKey.isPressed();
   }

   private static void tickAfk(MinecraftClient mc) {
      if (!on[AFK] || mc.player == null) {
         idleSince = now();
         shown = 0.0F;
         return;
      }
      double mx = mc.mouse.getX(), my = mc.mouse.getY();
      float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
      boolean woke = false;
      if (settle > 0) {
         settle--;
      } else {
         woke = Math.abs(mx - lastMx) > 0.5 || Math.abs(my - lastMy) > 0.5 || Math.abs(yaw - lastYaw) > 0.01F || Math.abs(pitch - lastPitch) > 0.01F
            || anyKey(mc) || mc.player.handSwinging || mc.player.hurtTime > 0 || mc.currentScreen != lastScreen;
      }
      lastMx = mx;
      lastMy = my;
      lastYaw = yaw;
      lastPitch = pitch;
      lastScreen = mc.currentScreen;
      if (woke) {
         idleSince = now();
         shownAt = 0L;
      }
   }

   /** The AFK screen is (mostly) up, so the HUD panels stay hidden under it. */
   static boolean afkCovering() {
      return on[AFK] && shown >= 0.5F;
   }

   private static boolean afkActive(MinecraftClient mc) {
      return mc.currentScreen == null && now() - idleSince >= AFK_TIME.i() * 60000L;
   }

   private static void drawAfkOverlay(DrawContext ctx, MinecraftClient mc) {
      boolean active = afkActive(mc);
      if (active && shownAt == 0L) shownAt = now();
      float target;
      if (active) {
         float fade = AFK_FADE.i() * 1000.0F;
         target = fade <= 0.0F ? 1.0F : Math.min(1.0F, (now() - shownAt) / fade);
         shown = target;
      } else {
         // Leaving is quick
         shown = Math.max(0.0F, shown - 0.08F);
         target = shown;
      }
      if (target <= 0.0F) return;
      int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
      scene(ctx, 0, 0, w, h, target * AFK_DARK.i() / 100.0F, 1.0F);
      afkText(ctx, mc, 0, 0, w, h, target, 1.0F);
   }

   private static String clockText() {
      java.time.LocalTime t = java.time.LocalTime.now();
      if (AFK_24.b()) return String.format(java.util.Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
      int hr = t.getHour() % 12 == 0 ? 12 : t.getHour() % 12;
      return String.format(java.util.Locale.ROOT, "%d:%02d %s", hr, t.getMinute(), t.getHour() < 12 ? "AM" : "PM");
   }

   private static void afkText(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h, float a, float s) {
      int white = Math.round(a * 255.0F) << 24 | 0xFFFFFF;
      int soft = Math.round(a * 200.0F) << 24 | 0xC8D2DC;
      if (a < 0.05F) return;
      float cy = y + h * 0.42F;
      if (AFK_CLOCK.b()) {
         float cs = 5.0F * s;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(x + w / 2.0F, cy);
         ctx.getMatrices().scale(cs, cs);
         ctx.drawCenteredTextWithShadow(mc.textRenderer, clockText(), 0, -4, white);
         ctx.getMatrices().popMatrix();
         cy += 26.0F * s;
      }
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x + w / 2.0F, cy);
      float ts = Math.max(0.55F, s);
      ctx.getMatrices().scale(ts, ts);
      long away = Math.max(0L, now() - idleSince) / 60000L;
      ctx.drawCenteredTextWithShadow(mc.textRenderer, "Away for " + (away < 1L ? "under a minute" : away + " min"), 0, 0, soft);
      if (AFK_STATS.b() && mc.player != null) {
         String st = "Health " + Math.round(mc.player.getHealth()) + "  ·  Food " + mc.player.getHungerManager().getFoodLevel() + "  ·  Y "
            + mc.player.getBlockPos().getY();
         ctx.drawCenteredTextWithShadow(mc.textRenderer, st, 0, 12, soft);
      }
      ctx.getMatrices().popMatrix();
      if (s >= 1.0F) ctx.drawCenteredTextWithShadow(mc.textRenderer, "Move the mouse or press a key to come back", x + w / 2, y + h - 22, soft);
   }

   /** Rough 0-1 noise from an index, the same every frame. */
   private static float rnd(int i, int salt) {
      int v = i * 374761393 + salt * 668265263;
      v = (v ^ v >>> 13) * 1274126177;
      return ((v ^ v >>> 16) & 0xFFFFFF) / (float)0xFFFFFF;
   }

   private static int ac(float a, int rgb) {
      return Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | rgb & 0xFFFFFF;
   }

   /** The chosen scene inside the rectangle; a is how strongly it covers the game. */
   private static void scene(DrawContext ctx, int x, int y, int w, int h, float a, float s) {
      double t = now() / 1000.0;
      switch (AFK_SCENE.i()) {
         case 1 -> {
            ctx.fillGradient(x, y, x + w, y + h, ac(a, 0x03070D), ac(a, 0x0B1424));
            int[] cols = {0x3DFFB0, 0x29D3FF, 0xB86BFF};
            int step = Math.max(1, Math.round(2 * s));
            for (int b = 0; b < 3; b++) {
               for (int px = 0; px < w; px += step) {
                  double gx = px / (double)s;
                  float cy = y + h * 0.36F + (float)(Math.sin(gx * 0.011 + t * 0.35 + b * 1.7) * h * 0.08 + Math.sin(gx * 0.029 - t * 0.22 + b) * h * 0.035);
                  float hh = h * 0.2F * (0.55F + 0.45F * (float)Math.sin(gx * 0.017 + t * 0.6 + b * 2.1));
                  float glow = 0.35F + 0.25F * (float)Math.sin(gx * 0.05 + t * 1.3 + b);
                  ctx.fillGradient(x + px, Math.round(cy - hh), x + px + step, Math.round(cy), ac(0.0F, cols[b]), ac(a * glow, cols[b]));
                  ctx.fillGradient(x + px, Math.round(cy), x + px + step, Math.round(cy + hh * 0.25F), ac(a * glow, cols[b]), ac(0.0F, cols[b]));
               }
            }
            stars(ctx, x, y, w, Math.round(h * 0.7F), a * 0.6F, s, 70, t);
         }
         case 2 -> {
            ctx.fillGradient(x, y, x + w, y + h, ac(a, 0x05080E), ac(a, 0x101A28));
            int th = theme() & 0xFFFFFF;
            for (int i = 0; i < 38; i++) {
               float r = (3.0F + rnd(i, 3) * 11.0F) * s;
               float speed = (6.0F + rnd(i, 4) * 14.0F) * s;
               float px = x + rnd(i, 1) * w + (float)Math.sin(t * 0.2 + i) * 18.0F * s;
               float span = h + r * 4.0F;
               float py = y + h + r * 2.0F - (float)((rnd(i, 2) * span + t * speed) % span);
               int c = i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? th : mix(0xFF000000 | th, 0xFFB86BFF, 0.5F);
               disc(ctx, px, py, r, ac(a * (0.12F + rnd(i, 5) * 0.22F), c));
            }
         }
         case 3 -> {
            ctx.fillGradient(x, y, x + w, Math.round(y + h * 0.68F), ac(a, 0x24123C), ac(a, 0xFF7A45));
            ctx.fill(x, Math.round(y + h * 0.68F), x + w, y + h, ac(a, 0x170F30));
            disc(ctx, x + w / 2.0F, y + h * 0.63F, h * 0.12F, ac(a, 0xFFC24D));
            int[] cols = {0x3B2160, 0x27184A, 0x170F30};
            int step = Math.max(1, Math.round(2 * s));
            for (int l = 0; l < 3; l++) {
               for (int px = 0; px < w; px += step) {
                  double gx = px / (double)s;
                  float wy = y + h * (0.64F + l * 0.09F) + (float)Math.sin(gx * 0.02 + t * (0.5 + l * 0.3) + l * 1.3) * h * 0.018F;
                  ctx.fill(x + px, Math.round(wy), x + px + step, y + h, ac(a, cols[l]));
               }
            }
         }
         default -> {
            ctx.fillGradient(x, y, x + w, y + h, ac(a, 0x03050D), ac(a, 0x13203A));
            stars(ctx, x, y, w, h, a, s, 140, t);
            disc(ctx, x + w * 0.8F, y + h * 0.2F, 10.0F * s, ac(a, 0xEDF2FF));
            // Now and then a shooting star
            double cycle = t % 7.0;
            if (cycle < 0.9) {
               int n = (int)(t / 7.0);
               float sx = x + w * (0.15F + rnd(n, 7) * 0.5F), sy = y + h * (0.08F + rnd(n, 8) * 0.25F);
               float p = (float)(cycle / 0.9);
               for (int k = 0; k < 14; k++) {
                  float q = p - k * 0.02F;
                  if (q < 0.0F) break;
                  float px = sx + q * w * 0.25F, py = sy + q * h * 0.12F;
                  int sz = Math.max(1, Math.round(s));
                  ctx.fill(Math.round(px), Math.round(py), Math.round(px) + sz, Math.round(py) + sz, ac(a * (1.0F - k / 14.0F) * (1.0F - p), 0xFFFFFF));
               }
            }
         }
      }
   }

   private static void stars(DrawContext ctx, int x, int y, int w, int h, float a, float s, int count, double t) {
      for (int i = 0; i < count; i++) {
         float tw = 0.45F + 0.55F * (float)Math.sin(t * (0.6 + rnd(i, 9) * 1.4) + i);
         int px = x + Math.round(rnd(i, 10) * w), py = y + Math.round(rnd(i, 11) * h);
         int sz = rnd(i, 12) > 0.85F ? Math.max(1, Math.round(2 * s)) : 1;
         ctx.fill(px, py, px + sz, py + sz, ac(a * tw, 0xFFFFFF));
      }
   }

   private static void previewAfk(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h) {
      int ph = h - 16;
      int pw = Math.min(w - 8, Math.round(ph * 16 / 9.0F) + 30);
      int px = x + (w - pw) / 2;
      scene(ctx, px, y + 2, pw, ph, AFK_DARK.i() / 100.0F, 0.4F);
      afkText(ctx, mc, px, y + 2, pw, ph, 1.0F, 0.4F);
      long left = Math.max(0L, AFK_TIME.i() * 60000L - (now() - idleSince)) / 1000L;
      String note = afkActive(mc) ? "On now" : "Starts in " + left / 60L + ":" + String.format(java.util.Locale.ROOT, "%02d", left % 60L) + " of no input";
      ctx.drawCenteredTextWithShadow(mc.textRenderer, note, x + w / 2, y + h - 11, 0xFF6A7380);
   }

   // ================================================================ world

   static void renderWorld(WorldRenderContext ctx, MinecraftClient mc) {
      renderFootprints(ctx, mc);
   }
}
