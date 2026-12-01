package com.voidcyan.client.more;

import static com.voidcyan.client.more.MoreModules.*;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Combat: Kill Cam, Totem Reminder, Screen Shake, Hurt Cam Changer, Armor Break Alert, Fight Recap, Bow Charge Meter. */
public final class MoreCombat {
   private MoreCombat() {
   }

   private static final String[] COLOR_MODES = {"Theme", "Custom", "Charge (red to green)"};

   // ---- Kill Cam
   static final Opt KC_TIME = Opt.dec(KILL_CAM, "kc.time", "Length (seconds)", 2.0F, 8.0F, 3.5F);
   static final Opt KC_DIST = Opt.dec(KILL_CAM, "kc.dist", "Distance", 2.0F, 10.0F, 4.5F);
   static final Opt KC_SPEED = Opt.num(KILL_CAM, "kc.speed", "Orbit speed", 10, 180, 40).fmt(v -> v + "°/s");
   static final Opt KC_HEIGHT = Opt.dec(KILL_CAM, "kc.height", "Camera height", 0.0F, 4.0F, 1.6F);
   static final Opt KC_BARS = Opt.bool(KILL_CAM, "kc.bars", "Cinema bars", true);
   static final Opt KC_TEXT = Opt.bool(KILL_CAM, "kc.text", "Show name", true);
   static final Opt KC_MOBS = Opt.bool(KILL_CAM, "kc.mobs", "Mobs too", false).desc("Also play it when a mob you hit dies.");
   static final Opt KC_SKIP = Opt.bool(KILL_CAM, "kc.skip", "Skip with sneak, attack or use", true)
      .desc("Pressing sneak, attack or use ends it early. Holding a key from before it started doesn't count.");
   static final Opt KC_NEAR = Opt.bool(KILL_CAM, "kc.near", "Don't play when players are near", true)
      .desc("Skips it while another player is within 16 blocks, so it never gets in the way of a fight.");
   static final Opt KC_HURT = Opt.bool(KILL_CAM, "kc.hurt", "End when you get hit", true);

   // ---- Totem Reminder
   static final Opt TR_CARRY = Opt.bool(TOTEM_REMINDER, "tr.carry", "Only if you carry totems", true)
      .desc("Only warns while there is a totem somewhere in your inventory you could put in your hand.");
   static final Opt TR_BORDER = Opt.bool(TOTEM_REMINDER, "tr.border", "Pulse the screen edges", true);
   static final Opt TR_TEXT = Opt.bool(TOTEM_REMINDER, "tr.text", "Show text", true);
   static final Opt TR_COUNT = Opt.bool(TOTEM_REMINDER, "tr.count", "Show how many you carry", true);
   static final Opt TR_PING = Opt.num(TOTEM_REMINDER, "tr.ping", "Ping every", 0, 30, 5).fmt(v -> v == 0 ? "Off" : v + "s");
   static final Opt TR_LOW = Opt.num(TOTEM_REMINDER, "tr.low", "Urgent below", 0, 20, 8).fmt(v -> v == 0 ? "Off" : v / 2.0F + " hearts")
      .desc("Below this health the warning gets faster and redder.");
   static final Opt TR_POP = Opt.bool(TOTEM_REMINDER, "tr.pop", "Alert when your totem pops", true);
   static final Opt TR_CREATIVE = Opt.bool(TOTEM_REMINDER, "tr.creative", "Off in creative and spectator", true);
   static final Opt TR_COLOR = Opt.color(TOTEM_REMINDER, "tr.color", "Warning color", 0xFF4A4A);

   // ---- Screen Shake
   static final Opt SS_HIT = Opt.num(SCREEN_SHAKE, "ss.hit", "When you hit", 0, 100, 25).fmt(v -> v == 0 ? "Off" : v + "%");
   static final Opt SS_HURT = Opt.num(SCREEN_SHAKE, "ss.hurt", "When you get hit", 0, 100, 45).fmt(v -> v == 0 ? "Off" : v + "%");
   static final Opt SS_TIME = Opt.num(SCREEN_SHAKE, "ss.time", "Length", 100, 1000, 250).fmt(v -> v + " ms");
   static final Opt SS_STYLE = Opt.pick(SCREEN_SHAKE, "ss.style", "Style", new String[]{"Rotate", "Move", "Both"}, 2);
   static final Opt SS_CHARGED = Opt.bool(SCREEN_SHAKE, "ss.charged", "Only fully charged hits", false)
      .desc("Spam clicks won't shake the screen, only hits with a full attack charge.");

   // ---- Hurt Cam Changer
   static final Opt HC_STRENGTH = Opt.num(HURT_CAM, "hc.strength", "Strength", 0, 200, 50).fmt(v -> v + "%");
   static final Opt HC_STYLE = Opt.pick(HURT_CAM, "hc.style", "Style", new String[]{"Tilt", "Shake", "Kick up", "None"}, 0)
      .desc("Tilt is the normal roll, Shake jitters, Kick up nods the view upward, None removes it.");
   static final Opt HC_DIR = Opt.bool(HURT_CAM, "hc.dir", "Tilt away from the hit", true);
   static final Opt HC_DEATH = Opt.bool(HURT_CAM, "hc.death", "Roll when you die", true);

   // ---- Armor Break Alert
   static final Opt AB_ENEMY = Opt.bool(ARMOR_BREAK, "ab.enemy", "Other players' armor", true);
   static final Opt AB_SELF = Opt.bool(ARMOR_BREAK, "ab.self", "Your armor", true);
   static final Opt AB_HANDS = Opt.bool(ARMOR_BREAK, "ab.hands", "Held items too", false);
   static final Opt AB_MOBS = Opt.bool(ARMOR_BREAK, "ab.mobs", "Mobs too", false);
   static final Opt AB_LOW = Opt.num(ARMOR_BREAK, "ab.low", "Warn when yours is below", 0, 50, 10).fmt(v -> v == 0 ? "Off" : v + "%")
      .desc("A heads-up when one of your armor pieces is almost broken.");
   static final Opt AB_TIME = Opt.num(ARMOR_BREAK, "ab.time", "Show for", 1, 8, 3).fmt(v -> v + "s");
   static final Opt AB_SOUND = Opt.bool(ARMOR_BREAK, "ab.sound", "Sound", true);

   // ---- Fight Recap
   static final Opt FR_END = Opt.num(FIGHT_RECAP, "fr.end", "Fight ends after", 3, 30, 8).fmt(v -> v + "s")
      .desc("Seconds without a hit before a fight counts as over (a death ends it right away).");
   static final Opt FR_SHOW = Opt.num(FIGHT_RECAP, "fr.show", "Card shows for", 3, 20, 8).fmt(v -> v + "s");
   static final Opt FR_PLAYERS = Opt.bool(FIGHT_RECAP, "fr.players", "Players only", true);
   static final Opt FR_MIN = Opt.num(FIGHT_RECAP, "fr.min", "Skip fights under", 1, 10, 3).fmt(v -> v + " hits");
   static final Opt FR_DETAIL = Opt.bool(FIGHT_RECAP, "fr.detail", "Crits, combo and totems", true);

   // ---- Bow Charge Meter
   static final Opt BC_STYLE = Opt.pick(BOW_CHARGE, "bc.style", "Style", new String[]{"Arcs", "Bar", "Number"}, 0);
   static final Opt BC_SIZE = Opt.num(BOW_CHARGE, "bc.size", "Size", 6, 30, 13);
   static final Opt BC_PCT = Opt.bool(BOW_CHARGE, "bc.pct", "Show percent", true).when(() -> BC_STYLE.i() != 2);
   static final Opt BC_PING = Opt.bool(BOW_CHARGE, "bc.ping", "Ping at full draw", true);
   static final Opt BC_TRIDENT = Opt.bool(BOW_CHARGE, "bc.trident", "Tridents too", true);
   static final Opt BC_LOADED = Opt.bool(BOW_CHARGE, "bc.loaded", "Mark a loaded crossbow", true);
   static final Opt BC_MODE = Opt.pick(BOW_CHARGE, "bc.mode", "Color", COLOR_MODES, 2);
   static final Opt BC_COLOR = Opt.color(BOW_CHARGE, "bc.color", "Custom color", 0xFFC040).when(() -> BC_MODE.i() == 1);

   static final Pos P_TOTEM = pos("Totem Reminder", TOTEM_REMINDER, Pos.CENTER, -66, MoreCombat::totemW, () -> 18).popup();
   static final Pos P_ARMOR = pos("Armor Break Alert", ARMOR_BREAK, Pos.CENTER, 34, MoreCombat::armorW, MoreCombat::armorH).popup();
   static final Pos P_RECAP = pos("Fight Recap", FIGHT_RECAP, -6, Pos.CENTER, () -> 150, MoreCombat::recapH).popup();

   static void init() {
   }

   private static int prevHurt;

   static void tick(MinecraftClient mc) {
      if (mc.player == null || mc.world == null) {
         endCam(mc);
         fight = null;
         recent.clear();
         gear.clear();
         toasts.clear();
         return;
      }
      int ht = mc.player.hurtTime;
      boolean hurt = ht > prevHurt && ht > 0;
      prevHurt = ht;
      if (hurt) onHurt(mc);
      tickCam(mc);
      // the recap card waits for the kill cam, so it gets its full time on screen afterwards
      if (camOn && card != null) card.shownAt = now();
      if (on[TOTEM_REMINDER]) tickTotem(mc);
      if (on[ARMOR_BREAK]) tickArmor(mc);
      if (on[FIGHT_RECAP]) tickFight(mc);
      if (on[BOW_CHARGE]) tickBow(mc);
      long t = now();
      recent.values().removeIf(at -> t - at > 3000L);
   }

   private static void onHurt(MinecraftClient mc) {
      if (on[SCREEN_SHAKE] && SS_HURT.i() > 0) addShake(SS_HURT.i() / 100.0F);
      if (camOn && KC_HURT.b()) endCam(mc);
      if (on[FIGHT_RECAP]) fightHurt(mc);
   }

   /** Mobs (and players) you hit recently, so their death can count as yours. */
   private static final Map<Integer, Long> recent = new HashMap<>();

   static void onAttack(Entity target) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || !(target instanceof LivingEntity le)) return;
      recent.put(target.getId(), now());
      float charge = mc.player.getAttackCooldownProgress(0.5F);
      if (on[SCREEN_SHAKE] && SS_HIT.i() > 0 && (!SS_CHARGED.b() || charge >= 0.9F)) addShake(SS_HIT.i() / 100.0F * Math.max(0.35F, charge));
      if (on[FIGHT_RECAP]) fightSwing(mc, le, charge);
   }

   /** A player you eliminated (from the kill tracker), or a mob you hit that died. */
   static void onKill(Entity victim) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || victim == null || victim == mc.player) return;
      if (fight != null && fight.has(victim)) endFight(mc, "WIN");
      if (on[KILL_CAM] && (victim instanceof PlayerEntity || KC_MOBS.b())) startCam(mc, victim);
   }

   private static long lastKillId = -1, lastKillAt;

   static void onEntityStatus(Entity e, int status) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || e == null) return;
      if (status == 3) {
         // Mobs aren't followed by the kill tracker: a mob you hit in the last 3 seconds that dies is your kill
         if (!(e instanceof PlayerEntity) && recent.containsKey(e.getId()) && (lastKillId != e.getId() || now() - lastKillAt > 2000L)) {
            lastKillId = e.getId();
            lastKillAt = now();
            onKill(e);
         }
         if (e == mc.player && fight != null) endFight(mc, "LOSS");
         return;
      }
      if (status == 35) {
         if (e == mc.player) {
            if (on[TOTEM_REMINDER] && TR_POP.b()) {
               popAt = now();
               sound("minecraft:block.note_block.bell", 0.8F, 1.0F);
            }
            if (fight != null) {
               fight.popsYou++;
               fight.last = now();
            }
         } else if (fight != null && fight.has(e)) {
            fight.popsThem++;
            fight.last = now();
         }
         return;
      }
      if (on[ARMOR_BREAK] && (status >= 47 && status <= 52 || status == 65)) armorBroke(mc, e, status);
   }

   static void render(DrawContext ctx, MinecraftClient mc, boolean editor) {
      float delta = mc.getRenderTickCounter().getTickProgress(true);
      if (on[TOTEM_REMINDER]) drawTotem(ctx, mc, editor);
      if (on[ARMOR_BREAK]) drawArmor(ctx, mc, editor);
      if (on[FIGHT_RECAP]) drawRecap(ctx, mc, editor);
      if (on[BOW_CHARGE] && !editor && !camOn && mc.options.getPerspective().isFirstPerson())
         drawBow(ctx, mc, delta, ctx.getScaledWindowWidth() / 2.0F, ctx.getScaledWindowHeight() / 2.0F, -1.0F);
   }

   /** Drawn after the whole HUD (over the hotbar and chat). */
   static void renderOverlay(DrawContext ctx, MinecraftClient mc) {
      if (camOn) drawCamOverlay(ctx, mc, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), camElapsed(), KC_TIME.f(), camName);
   }

   // ================================================================ previews

   static int previewHeight(int module) {
      return switch (module) {
         case KILL_CAM -> 92;
         case SCREEN_SHAKE, HURT_CAM -> 64;
         case BOW_CHARGE -> 64;
         case TOTEM_REMINDER, ARMOR_BREAK, FIGHT_RECAP -> {
            Pos p = posOf(module);
            yield p == null ? 0 : Math.max(36, p.height() + 18);
         }
         default -> 0;
      };
   }

   static void preview(DrawContext ctx, MinecraftClient mc, int module, int x, int y, int w, int h) {
      float delta = mc.getRenderTickCounter().getTickProgress(true);
      switch (module) {
         case KILL_CAM -> {
            int fw = Math.min(w - 20, 220), fx = x + (w - fw) / 2;
            float len = KC_TIME.f();
            float t = (now() % (long)((len + 0.8F) * 1000.0F)) / 1000.0F;
            ctx.enableScissor(fx, y + 2, fx + fw, y + h - 2);
            miniScene(ctx, fx, y + 2, fw, h - 4, 0.0F, 0.0F, 0.0F);
            // The camera's path around the spot, seen from above
            float cx = fx + fw / 2.0F, cy = y + 2 + Math.round((h - 4) * 0.12F) + 15.0F;
            double a = Math.toRadians(KC_SPEED.i() * t);
            float r = 6.0F + KC_DIST.f() * 2.2F;
            ring(ctx, cx, cy, r, 0.6F, 0.0F, 1.0F, 0x40FFFFFF);
            disc(ctx, cx, cy, 2.2F, 0xFFE04848);
            disc(ctx, cx + (float)Math.sin(a) * r, cy - (float)Math.cos(a) * r * 0.45F, 2.0F, theme());
            if (t <= len) drawCamOverlay(ctx, mc, 0, 0, t, len, "Opponent", fx, y + 2, fw, h - 4);
            ctx.disableScissor();
         }
         case SCREEN_SHAKE -> {
            int fw = Math.min(w - 20, 200), fx = x + (w - fw) / 2;
            long cycle = 1300L, t = now() % cycle;
            boolean hurtTurn = (now() / cycle) % 2L == 1L;
            float amp = (hurtTurn ? SS_HURT.i() : SS_HIT.i()) / 100.0F;
            float k = Math.max(0.0F, 1.0F - t / (float)SS_TIME.i());
            float a = amp * k * k;
            float[] s = shakeOffsets(a, t);
            ctx.enableScissor(fx, y + 2, fx + fw, y + h - 2);
            miniScene(ctx, fx, y + 2, fw, h - 4, s[0] * 1.6F, s[1] * 40.0F, s[2] * 40.0F);
            ctx.drawTextWithShadow(mc.textRenderer, hurtTurn ? "Getting hit" : "Hitting", fx + 4, y + 5, 0xFFFFFFFF);
            ctx.disableScissor();
         }
         case HURT_CAM -> {
            int fw = Math.min(w - 20, 200), fx = x + (w - fw) / 2;
            long t = now() % 1500L;
            float ht = Math.max(0.0F, 10.0F - t / 50.0F);
            float g = ht <= 0.0F ? 0.0F : (float)Math.sin(Math.pow(ht / 10.0F, 4) * Math.PI);
            float s = HC_STRENGTH.i() / 100.0F;
            float roll = 0.0F, dx = 0.0F, dy = 0.0F;
            switch (HC_STYLE.i()) {
               case 0 -> roll = -g * 14.0F * s;
               case 1 -> {
                  roll = g * 5.0F * s * (float)Math.sin(t * 0.09);
                  dx = g * 4.0F * s * (float)Math.sin(t * 0.13 + 1.0);
               }
               case 2 -> dy = g * 10.0F * s;
               default -> {
               }
            }
            ctx.enableScissor(fx, y + 2, fx + fw, y + h - 2);
            miniScene(ctx, fx, y + 2, fw, h - 4, roll, dx, dy);
            ctx.disableScissor();
         }
         case BOW_CHARGE -> {
            float p = Math.min(1.0F, (now() % 1900L) / 1400.0F);
            float cx = x + w / 2.0F, cy = y + h / 2.0F;
            ctx.fill(Math.round(cx), Math.round(cy) - 3, Math.round(cx) + 1, Math.round(cy) + 4, 0xC0FFFFFF);
            ctx.fill(Math.round(cx) - 3, Math.round(cy), Math.round(cx) + 4, Math.round(cy) + 1, 0xC0FFFFFF);
            drawBow(ctx, mc, delta, cx, cy, p);
         }
         case TOTEM_REMINDER, ARMOR_BREAK, FIGHT_RECAP -> {
            Pos p = posOf(module);
            if (p == null) return;
            previewScale = 1.0F;
            previewX = x + (w - p.width()) / 2.0F;
            previewY = y + (h - p.height()) / 2.0F;
            if (module == TOTEM_REMINDER) drawTotem(ctx, mc, true);
            else if (module == ARMOR_BREAK) drawArmor(ctx, mc, true);
            else drawRecap(ctx, mc, true);
         }
         default -> {
         }
      }
   }

   /** A tiny sky-and-ground view, rolled and moved the way a camera effect would move it. */
   private static void miniScene(DrawContext ctx, int x, int y, int w, int h, float rollDeg, float dx, float dy) {
      ctx.fill(x, y, x + w, y + h, 0xFF6F9FD8);
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x + w / 2.0F + dx, y + h / 2.0F + dy);
      ctx.getMatrices().rotate((float)Math.toRadians(rollDeg));
      int big = w + h;
      ctx.fill(-big, -big, big, 0, 0xFF6F9FD8);
      ctx.fill(-big, -h / 6, big, 0, 0xFF9CC2EA);
      ctx.fill(-big, 0, big, big, 0xFF4F8A3C);
      ctx.fill(-big, 0, big, 2, 0xFF6BAA50);
      for (int i = -6; i <= 6; i++) {
         int bx = i * 22, bh = 6 + Math.abs(i * 7 % 9);
         ctx.fill(bx - 5, -bh, bx + 5, 0, 0xFF3D5E35);
      }
      ctx.getMatrices().popMatrix();
      int cx = x + w / 2, cy = y + h / 2;
      ctx.fill(cx, cy - 3, cx + 1, cy + 4, 0xE0FFFFFF);
      ctx.fill(cx - 3, cy, cx + 4, cy + 1, 0xE0FFFFFF);
   }

   // ================================================================ Kill Cam

   private static boolean camOn;
   private static long camStart;
   private static Vec3d camTarget;
   private static double camAngle0;
   private static String camName = "";
   private static Perspective camSaved;
   private static boolean prevSneak, prevAttack, prevUse;

   /** The kill cam is playing (the HUD panels hide for it). */
   static boolean camShowing() {
      return camOn;
   }

   private static void startCam(MinecraftClient mc, Entity victim) {
      if (camOn) return;
      if (mc.player.isDead()) return;
      if (KC_NEAR.b()) {
         for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p == victim || p.isDead() || p.isSpectator()) continue;
            if (p.squaredDistanceTo(victim) < 16.0 * 16.0 || p.squaredDistanceTo(mc.player) < 16.0 * 16.0) return;
         }
      }
      Vec3d at = victim.getEntityPos();
      if (at.squaredDistanceTo(mc.player.getEntityPos()) > 64.0 * 64.0) return;
      camTarget = at.add(0.0, Math.min(1.8, victim.getHeight()) * 0.55, 0.0);
      Vec3d me = mc.player.getEntityPos();
      camAngle0 = Math.atan2(me.x - at.x, me.z - at.z);
      camName = victim.getName().getString();
      camSaved = mc.options.getPerspective();
      mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
      prevSneak = mc.options.sneakKey.isPressed();
      prevAttack = mc.options.attackKey.isPressed();
      prevUse = mc.options.useKey.isPressed();
      camStart = now();
      camOn = true;
   }

   private static void endCam(MinecraftClient mc) {
      if (!camOn) return;
      camOn = false;
      if (camSaved != null && mc.options.getPerspective() == Perspective.THIRD_PERSON_BACK) mc.options.setPerspective(camSaved);
      camSaved = null;
   }

   private static float camElapsed() {
      return (now() - camStart) / 1000.0F;
   }

   private static void tickCam(MinecraftClient mc) {
      if (!camOn) return;
      if (!on[KILL_CAM] || mc.player.isDead() || camElapsed() >= KC_TIME.f()) {
         endCam(mc);
         return;
      }
      boolean s = mc.options.sneakKey.isPressed(), a = mc.options.attackKey.isPressed(), u = mc.options.useKey.isPressed();
      if (KC_SKIP.b() && (s && !prevSneak || a && !prevAttack || u && !prevUse)) {
         endCam(mc);
         return;
      }
      prevSneak = s;
      prevAttack = a;
      prevUse = u;
   }

   /** {x, y, z, yaw, pitch} for the game camera while the kill cam plays, else null. */
   static double[] cameraOverride(float tickProgress) {
      if (!camOn || camTarget == null) return null;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world == null || mc.player == null) return null;
      float t = camElapsed();
      float in = Math.min(1.0F, t / 0.8F);
      in = 1.0F - (1.0F - in) * (1.0F - in);
      double dist = KC_DIST.f() * (0.55 + 0.45 * in);
      double ang = camAngle0 + Math.toRadians(KC_SPEED.i()) * t;
      Vec3d want = camTarget.add(Math.sin(ang) * dist, KC_HEIGHT.f() * (0.6 + 0.4 * in), Math.cos(ang) * dist);
      // Keep the camera out of walls: stop just short of whatever is between it and the spot
      HitResult hit = mc.world.raycast(new RaycastContext(camTarget, want, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
      Vec3d cam = want;
      if (hit != null && hit.getType() != HitResult.Type.MISS) {
         Vec3d h = hit.getPos();
         Vec3d back = camTarget.subtract(h);
         double len = back.length();
         cam = len < 1.0E-4 ? h : h.add(back.multiply(Math.min(0.3, len) / len));
      }
      double dx = camTarget.x - cam.x, dy = camTarget.y - cam.y, dz = camTarget.z - cam.z;
      double horiz = Math.sqrt(dx * dx + dz * dz);
      double yaw = Math.toDegrees(Math.atan2(-dx, dz));
      double pitch = -Math.toDegrees(Math.atan2(dy, Math.max(1.0E-4, horiz)));
      return new double[]{cam.x, cam.y, cam.z, yaw, pitch};
   }

   private static void drawCamOverlay(DrawContext ctx, MinecraftClient mc, int sw, int sh, float t, float len, String name) {
      drawCamOverlay(ctx, mc, sw, sh, t, len, name, 0, 0, sw, sh);
   }

   private static void drawCamOverlay(DrawContext ctx, MinecraftClient mc, int sw, int sh, float t, float len, String name, int x, int y, int w, int h) {
      float in = Math.min(1.0F, t / 0.35F), out = Math.min(1.0F, Math.max(0.0F, (len - t) / 0.45F));
      float k = Math.min(in, out);
      k = k * k * (3.0F - 2.0F * k);
      if (k <= 0.0F) return;
      if (KC_BARS.b()) {
         int bar = Math.round(h * 0.12F * k);
         ctx.fill(x, y, x + w, y + bar, 0xFF000000);
         ctx.fill(x, y + h - bar, x + w, y + h, 0xFF000000);
      }
      if (!KC_TEXT.b()) return;
      float ta = Math.min(1.0F, Math.max(0.0F, (t - 0.25F) / 0.4F)) * out;
      if (ta <= 0.02F) return;
      int accent = theme();
      int a8 = Math.max(5, Math.round(255 * ta));
      float big = h >= 160 ? 2.0F : 1.25F;
      int ty = y + h - Math.round(h * 0.12F) - (h >= 160 ? 46 : 26);
      String head = "ELIMINATED";
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(x + w / 2.0F, ty);
      ctx.getMatrices().scale(big, big);
      ctx.drawCenteredTextWithShadow(mc.textRenderer, head, 0, 0, a8 << 24 | 0xFFFFFF);
      ctx.getMatrices().popMatrix();
      int lw = Math.round(mc.textRenderer.getWidth(head) * big * Math.min(1.0F, (t - 0.25F) / 0.6F));
      int ly = ty + Math.round(10 * big) + 1;
      ctx.fill(x + w / 2 - lw / 2, ly, x + w / 2 + lw / 2, ly + 1, alpha(accent, ta));
      ctx.drawCenteredTextWithShadow(mc.textRenderer, name, x + w / 2, ly + 4, alpha(accent, ta));
   }

   // ================================================================ Screen Shake

   private static long shakeStart;
   private static float shakeAmp;

   private static void addShake(float amount) {
      float left = shakeLeft();
      shakeAmp = Math.min(1.0F, Math.max(left, amount));
      shakeStart = now();
   }

   private static float shakeLeft() {
      if (shakeAmp <= 0.0F) return 0.0F;
      float k = 1.0F - (now() - shakeStart) / (float)SS_TIME.i();
      if (k <= 0.0F) {
         shakeAmp = 0.0F;
         return 0.0F;
      }
      return shakeAmp * k * k;
   }

   /** {roll degrees, x, y} for a shake of strength a at time t (ms). */
   private static float[] shakeOffsets(float a, long t) {
      int style = SS_STYLE.i();
      float n1 = (float)(Math.sin(t * 0.071) + Math.sin(t * 0.173 + 1.3) * 0.5) / 1.5F;
      float n2 = (float)(Math.sin(t * 0.097 + 2.1) + Math.sin(t * 0.211) * 0.5) / 1.5F;
      float n3 = (float)(Math.sin(t * 0.083 + 4.0) + Math.sin(t * 0.191 + 0.7) * 0.5) / 1.5F;
      float roll = style == 1 ? 0.0F : a * 3.0F * n1;
      float mx = style == 0 ? 0.0F : a * 0.06F * n2, my = style == 0 ? 0.0F : a * 0.06F * n3;
      return new float[]{roll, mx, my};
   }

   /** Shakes the view; called from the hurt-tilt step of the camera. */
   static void shake(MatrixStack matrices, float tickDelta) {
      if (!on[SCREEN_SHAKE]) return;
      float a = shakeLeft();
      if (a <= 0.0F) return;
      float[] s = shakeOffsets(a, now());
      if (s[1] != 0.0F || s[2] != 0.0F) matrices.translate(s[1], s[2], 0.0F);
      if (s[0] != 0.0F) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s[0]));
   }

   // ================================================================ Hurt Cam Changer

   /** Draws the damage tilt our way; true when the normal tilt should be skipped. */
   static boolean hurtCam(MatrixStack matrices, float f) {
      if (!on[HURT_CAM]) return false;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!(mc.getCameraEntity() instanceof LivingEntity le)) return true;
      float s = HC_STRENGTH.i() / 100.0F * mc.options.getDamageTiltStrength().getValue().floatValue();
      if (le.deathTime > 0 || le.isDead()) {
         if (HC_DEATH.b()) {
            float d = Math.min(le.deathTime + f, 20.0F);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(40.0F - 8000.0F / (d + 200.0F)));
         }
         return true;
      }
      float g = le.hurtTime - f;
      if (g < 0.0F || le.maxHurtTime <= 0) return true;
      g /= le.maxHurtTime;
      g = (float)Math.sin(g * g * g * g * Math.PI);
      if (s <= 0.0F || g == 0.0F) return true;
      switch (HC_STYLE.i()) {
         case 0 -> {
            float yaw = HC_DIR.b() ? le.getDamageTiltYaw() : 0.0F;
            matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(yaw));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-g * 14.0F * s));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
         }
         case 1 -> {
            long t = now();
            matrices.translate(g * 0.05F * s * (float)Math.sin(t * 0.13 + 1.0), g * 0.04F * s * (float)Math.sin(t * 0.17), 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(g * 5.0F * s * (float)Math.sin(t * 0.09)));
         }
         case 2 -> matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(g * 7.0F * s));
         default -> {
         }
      }
      return true;
   }

   // ================================================================ Totem Reminder

   private static long popAt, lastPing;
   private static int totemCount;
   private static boolean totemWarn, totemUrgent;

   private static void tickTotem(MinecraftClient mc) {
      totemCount = 0;
      var inv = mc.player.getInventory();
      for (int i = 0; i < inv.size(); i++) {
         ItemStack st = inv.getStack(i);
         if (st.isOf(Items.TOTEM_OF_UNDYING)) totemCount += st.getCount();
      }
      boolean held = mc.player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING) || mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
      boolean creative = mc.player.isCreative() || mc.player.isSpectator();
      totemWarn = !held && !(TR_CREATIVE.b() && creative) && (!TR_CARRY.b() || totemCount > 0);
      totemUrgent = totemWarn && TR_LOW.i() > 0 && mc.player.getHealth() <= TR_LOW.i();
      if (totemWarn && TR_PING.i() > 0) {
         long gap = totemUrgent ? Math.min(1500L, TR_PING.i() * 1000L) : TR_PING.i() * 1000L;
         if (now() - lastPing >= gap) {
            lastPing = now();
            sound("minecraft:block.note_block.bass", totemUrgent ? 1.4F : 0.9F, 0.8F);
         }
      } else if (!totemWarn) {
         lastPing = 0L;
      }
   }

   private static String totemText(boolean editor) {
      if (now() - popAt < 2200L) return "Totem popped! " + totemCount + " left";
      if (!totemWarn && !editor) return null;
      String t = totemUrgent ? "LOW HEALTH - no totem!" : "No totem in hand";
      if (TR_COUNT.b()) t += "  (" + (editor && !totemWarn ? Math.max(totemCount, 3) : totemCount) + " carried)";
      return t;
   }

   private static int totemW() {
      String t = totemText(true);
      return boxWidth(t == null ? "No totem in hand  (3 carried)" : t);
   }

   private static void drawTotem(DrawContext ctx, MinecraftClient mc, boolean editor) {
      boolean popped = now() - popAt < 2200L;
      float speed = totemUrgent ? 260.0F : 520.0F;
      float pulse = 0.5F + 0.5F * (float)Math.sin(now() / speed * Math.PI);
      int col = TR_COLOR.argb();
      if (TR_BORDER.b() && totemWarn && !editor && !previewing) {
         int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
         float a = (totemUrgent ? 0.55F : 0.32F) * (0.35F + 0.65F * pulse);
         for (int i = 0; i < 6; i++) {
            int c = alpha(col, a * (1.0F - i / 6.0F));
            ctx.fill(i, i, sw - i, i + 1, c);
            ctx.fill(i, sh - i - 1, sw - i, sh - i, c);
            ctx.fill(i, i + 1, i + 1, sh - i - 1, c);
            ctx.fill(sw - i - 1, i + 1, sw - i, sh - i - 1, c);
         }
      }
      if (!TR_TEXT.b() && !popped && !editor) return;
      String t = totemText(editor);
      if (t == null) return;
      at(ctx, P_TOTEM);
      int w = boxWidth(t);
      panel(ctx, w, 18);
      int tc = popped ? 0xFFFFD860 : mix(0xFFFFFFFF, col, totemWarn ? pulse : 0.6F);
      ctx.drawTextWithShadow(mc.textRenderer, t, 5, 5, tc);
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Armor Break Alert

   private static final class Toast {
      final String text;
      final ItemStack icon;
      final int color;
      final long at;

      Toast(String text, ItemStack icon, int color) {
         this.text = text;
         this.icon = icon;
         this.color = color;
         this.at = now();
      }
   }

   private static final List<Toast> toasts = new ArrayList<>();
   /** The last gear seen on each nearby entity, so a broken piece still has its icon. */
   private static final Map<Integer, ItemStack[]> gear = new HashMap<>();
   private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
      EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final String[] SLOT_NAMES = {"Main hand item", "Offhand item", "Helmet", "Chestplate", "Leggings", "Boots"};
   private static final boolean[] lowWarned = new boolean[6];
   private static final ItemStack[] lowSeen = new ItemStack[6];
   private static int gearTick;

   private static void tickArmor(MinecraftClient mc) {
      if (++gearTick % 5 == 0) {
         Set<Integer> seen = new LinkedHashSet<>();
         for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity le) || e.squaredDistanceTo(mc.player) > 48.0 * 48.0) continue;
            if (!(e instanceof PlayerEntity) && !AB_MOBS.b()) continue;
            seen.add(e.getId());
            ItemStack[] g = gear.computeIfAbsent(e.getId(), k -> new ItemStack[6]);
            for (int i = 0; i < 6; i++) {
               ItemStack st = le.getEquippedStack(SLOTS[i]);
               if (!st.isEmpty()) g[i] = st;
            }
         }
         gear.keySet().retainAll(seen);
      }
      int low = AB_LOW.i();
      if (low > 0 && AB_SELF.b()) {
         for (int i = 2; i < 6; i++) {
            ItemStack st = mc.player.getEquippedStack(SLOTS[i]);
            if (st != lowSeen[i]) {
               lowSeen[i] = st;
               lowWarned[i] = false;
            }
            if (st.isEmpty() || !st.isDamageable() || st.getMaxDamage() <= 0) continue;
            int left = Math.round((st.getMaxDamage() - st.getDamage()) * 100.0F / st.getMaxDamage());
            if (left <= low && !lowWarned[i]) {
               lowWarned[i] = true;
               addToast(new Toast("Your " + SLOT_NAMES[i] + ": " + left + "% left", st, 0xFFFFC040));
            }
         }
      }
      long show = AB_TIME.i() * 1000L + 400L;
      toasts.removeIf(t -> now() - t.at > show);
   }

   private static void addToast(Toast t) {
      toasts.add(0, t);
      while (toasts.size() > 4) toasts.remove(toasts.size() - 1);
      if (AB_SOUND.b()) sound("minecraft:entity.item.break", 1.2F, 0.9F);
   }

   private static void armorBroke(MinecraftClient mc, Entity e, int status) {
      boolean self = e == mc.player;
      if (self && !AB_SELF.b() || !self && e instanceof PlayerEntity && !AB_ENEMY.b()) return;
      if (!(e instanceof PlayerEntity) && !AB_MOBS.b()) return;
      int slot = status == 65 ? 3 : status - 47;
      if (slot < 0 || slot > 5) return;
      if (slot < 2 && !AB_HANDS.b()) return;
      ItemStack icon = null;
      if (e instanceof LivingEntity le) {
         ItemStack now = le.getEquippedStack(SLOTS[slot]);
         if (!now.isEmpty()) icon = now;
      }
      ItemStack[] g = gear.get(e.getId());
      if (icon == null && g != null) icon = g[slot];
      String piece = status == 65 ? "Body armor" : SLOT_NAMES[slot];
      String who = self ? "Your " + piece : e.getName().getString() + "'s " + piece;
      addToast(new Toast(who + " broke!", icon, self ? 0xFFFF6060 : 0xFF70FF90));
   }

   private static final String ARMOR_SAMPLE = "Opponent's Chestplate broke!";

   /** Wide enough for the longest alert on screen (or the sample one), so the text never gets cut. */
   private static int armorW() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.textRenderer == null) return 168;
      int w = mc.textRenderer.getWidth(ARMOR_SAMPLE);
      for (Toast t : toasts) w = Math.max(w, mc.textRenderer.getWidth(t.text));
      return Math.min(300, Math.max(120, w + 32));
   }

   private static int armorH() {
      return Math.max(22, Math.max(1, toasts.size()) * 24 - 2);
   }

   private static void drawArmor(DrawContext ctx, MinecraftClient mc, boolean editor) {
      List<Toast> list = toasts;
      if (list.isEmpty()) {
         if (!editor) return;
         list = List.of(new Toast(ARMOR_SAMPLE, Items.DIAMOND_CHESTPLATE.getDefaultStack(), 0xFF70FF90));
      }
      at(ctx, P_ARMOR);
      int y = 0;
      long show = AB_TIME.i() * 1000L;
      int w = armorW();
      for (Toast t : list) {
         long age = now() - t.at;
         float k = editor && toasts.isEmpty() ? 1.0F : Math.min(1.0F, Math.min(age / 180.0F, Math.max(0.0F, (show + 400L - age) / 400.0F)));
         if (k <= 0.0F) continue;
         int off = Math.round((1.0F - k) * 16.0F);
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(0.0F, -off);
         ctx.fill(0, y, w, y + 22, alpha(0xE0101418, k));
         ctx.fill(0, y, 2, y + 22, alpha(t.color, k));
         ctx.fill(2, y + 21, w, y + 22, alpha(theme(), k * 0.6F));
         if (t.icon != null) ctx.drawItem(t.icon, 5, y + 3);
         else ctx.drawCenteredTextWithShadow(mc.textRenderer, "!", 13, y + 7, alpha(t.color, k));
         String s = mc.textRenderer.trimToWidth(t.text, w - 28);
         ctx.drawTextWithShadow(mc.textRenderer, s, 25, y + 7, alpha(0xFFFFFFFF, Math.max(0.05F, k)));
         ctx.getMatrices().popMatrix();
         y += 24;
      }
      VoidCyanClient.resetScale(ctx);
   }

   // ================================================================ Fight Recap

   private static final class Fight {
      final Set<Integer> ids = new LinkedHashSet<>();
      final List<String> names = new ArrayList<>();
      LivingEntity opp;
      float oppHp = -1.0F, myHp = -1.0F;
      int oppHurt;
      long start = now(), last = now(), swingAt;
      boolean pendingCrit;
      int hitsDealt, hitsTaken, crits, combo, bestCombo, popsThem, popsYou;
      float dmgDealt, dmgTaken;
      String result = "ENDED";
      long shownAt;
      long endedAt;

      boolean has(Entity e) {
         return e != null && this.ids.contains(e.getId());
      }

      void track(LivingEntity e) {
         if (this.ids.add(e.getId())) this.names.add(e.getName().getString());
         if (this.opp != e) {
            this.opp = e;
            this.oppHp = e.getHealth() + e.getAbsorptionAmount();
            this.oppHurt = e.hurtTime;
         }
      }
   }

   private static Fight fight, card;

   private static boolean fightable(LivingEntity e) {
      return e instanceof PlayerEntity || !FR_PLAYERS.b();
   }

   private static void fightSwing(MinecraftClient mc, LivingEntity target, float charge) {
      if (!fightable(target) || target.isDead()) return;
      if (fight == null) {
         fight = new Fight();
         fight.myHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
      }
      fight.track(target);
      fight.last = now();
      fight.swingAt = now();
      fight.pendingCrit = charge >= 0.9F && mc.player.fallDistance > 0.0F && !mc.player.isOnGround() && !mc.player.isClimbing()
         && !mc.player.isTouchingWater() && !mc.player.hasVehicle() && !mc.player.isSprinting()
         && !mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS);
   }

   private static void fightHurt(MinecraftClient mc) {
      if (fight == null) {
         // Got hit first: the nearest other player close enough to have done it starts the fight
         PlayerEntity near = null;
         double best = 6.0 * 6.0;
         for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isDead() || p.isSpectator()) continue;
            double d = p.squaredDistanceTo(mc.player);
            if (d < best) {
               best = d;
               near = p;
            }
         }
         if (near == null) return;
         fight = new Fight();
         fight.myHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
         fight.track(near);
      }
      fight.hitsTaken++;
      fight.combo = 0;
      fight.last = now();
   }

   private static void tickFight(MinecraftClient mc) {
      Fight f = fight;
      if (f == null) return;
      float my = mc.player.getHealth() + mc.player.getAbsorptionAmount();
      if (f.myHp >= 0.0F && my < f.myHp) f.dmgTaken += f.myHp - my;
      f.myHp = my;
      if (mc.player.isDead() || mc.player.getHealth() <= 0.0F) {
         endFight(mc, "LOSS");
         return;
      }
      LivingEntity o = f.opp;
      if (o != null && !o.isRemoved()) {
         float hp = o.getHealth() + o.getAbsorptionAmount();
         boolean mine = now() - f.swingAt < 1200L;
         if (f.oppHp >= 0.0F && hp < f.oppHp && mine) f.dmgDealt += f.oppHp - hp;
         f.oppHp = hp;
         int ht = o.hurtTime;
         if (ht > f.oppHurt && ht > 0 && now() - f.swingAt < 500L) {
            f.hitsDealt++;
            f.combo++;
            f.bestCombo = Math.max(f.bestCombo, f.combo);
            if (f.pendingCrit) f.crits++;
            f.pendingCrit = false;
            f.last = now();
         }
         f.oppHurt = ht;
         if (o.isDead() || o.getHealth() <= 0.0F) {
            endFight(mc, "WIN");
            return;
         }
      }
      if (now() - f.last > FR_END.i() * 1000L) endFight(mc, "ENDED");
   }

   private static void endFight(MinecraftClient mc, String result) {
      Fight f = fight;
      fight = null;
      if (f == null || !on[FIGHT_RECAP]) return;
      f.result = result;
      f.endedAt = "ENDED".equals(result) ? f.last : now();
      if (f.hitsDealt + f.hitsTaken < FR_MIN.i()) return;
      f.shownAt = now();
      card = f;
   }

   private static Fight sampleCard;

   private static Fight sample() {
      if (sampleCard == null) {
         Fight f = new Fight();
         f.names.add("Opponent");
         f.start = 0L;
         f.endedAt = 41000L;
         f.hitsDealt = 23;
         f.hitsTaken = 14;
         f.dmgDealt = 46.5F;
         f.dmgTaken = 28.0F;
         f.crits = 9;
         f.bestCombo = 5;
         f.popsThem = 2;
         f.popsYou = 1;
         f.result = "WIN";
         sampleCard = f;
      }
      return sampleCard;
   }

   private static int recapH() {
      return FR_DETAIL.b() ? 96 : 66;
   }

   private static void drawRecap(DrawContext ctx, MinecraftClient mc, boolean editor) {
      Fight f = card;
      float k = 1.0F;
      if (f != null) {
         long age = now() - f.shownAt, show = FR_SHOW.i() * 1000L;
         if (age > show + 400L) {
            card = null;
            f = null;
         } else {
            k = Math.min(1.0F, Math.min(age / 220.0F, (show + 400L - age) / 400.0F));
         }
      }
      if (f == null) {
         if (!editor) return;
         f = sample();
         k = 1.0F;
      }
      if (k <= 0.0F) return;
      at(ctx, P_RECAP);
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate((1.0F - k) * 24.0F, 0.0F);
      int w = 150, h = recapH();
      int accent = theme();
      ctx.fill(0, 0, w, h, alpha(0xE80C1014, k));
      ctx.fill(0, 0, w, 1, alpha(accent, k));
      ctx.fill(0, h - 1, w, h, alpha(accent, k * 0.5F));
      int rc = switch (f.result) {
         case "WIN" -> 0xFF5CFF8A;
         case "LOSS" -> 0xFFFF5C5C;
         default -> 0xFFB8C2CC;
      };
      String who = f.names.isEmpty() ? "?" : f.names.get(0) + (f.names.size() > 1 ? " +" + (f.names.size() - 1) : "");
      String title = mc.textRenderer.trimToWidth("vs " + who, w - 50);
      ctx.drawTextWithShadow(mc.textRenderer, title, 6, 6, alpha(0xFFFFFFFF, Math.max(0.05F, k)));
      int cw = mc.textRenderer.getWidth(f.result) + 8;
      ctx.fill(w - cw - 5, 4, w - 5, 16, alpha(rc, 0.25F * k));
      ctx.drawTextWithShadow(mc.textRenderer, f.result, w - cw - 1, 6, alpha(rc, Math.max(0.05F, k)));
      ctx.fill(6, 19, w - 6, 20, alpha(0xFFFFFFFF, 0.12F * k));
      int y = 24;
      y = recapRow(ctx, mc, "Time", secs(Math.max(0L, f.endedAt - f.start) / 1000.0), null, y, w, k);
      y = recapRow(ctx, mc, "Hits", String.valueOf(f.hitsDealt), String.valueOf(f.hitsTaken), y, w, k);
      y = recapRow(ctx, mc, "Damage", String.format(java.util.Locale.ROOT, "%.1f❤", f.dmgDealt / 2.0F),
         String.format(java.util.Locale.ROOT, "%.1f❤", f.dmgTaken / 2.0F), y, w, k);
      if (FR_DETAIL.b()) {
         y = recapRow(ctx, mc, "Crits", String.valueOf(f.crits), null, y, w, k);
         y = recapRow(ctx, mc, "Best combo", String.valueOf(f.bestCombo), null, y, w, k);
         y = recapRow(ctx, mc, "Totems", String.valueOf(f.popsThem), String.valueOf(f.popsYou), y, w, k);
      }
      // A bar of the damage split: yours on the left
      float total = f.dmgDealt + f.dmgTaken;
      int bx = 6, bw = w - 12, by = h - 6;
      ctx.fill(bx, by, bx + bw, by + 2, alpha(0xFFFF5C5C, 0.8F * k));
      ctx.fill(bx, by, bx + Math.round(bw * (total <= 0.0F ? 0.5F : f.dmgDealt / total)), by + 2, alpha(0xFF5CFF8A, 0.9F * k));
      ctx.getMatrices().popMatrix();
      VoidCyanClient.resetScale(ctx);
   }

   /** One stat line: yours, and theirs on you when given. */
   private static int recapRow(DrawContext ctx, MinecraftClient mc, String label, String mine, String theirs, int y, int w, float k) {
      int a = Math.max(5, Math.round(255 * k)) << 24;
      ctx.drawTextWithShadow(mc.textRenderer, label, 6, y, a | 0x9AA4B0);
      if (theirs == null) {
         ctx.drawTextWithShadow(mc.textRenderer, mine, w - 6 - mc.textRenderer.getWidth(mine), y, a | 0xFFFFFF);
      } else {
         String sep = " / ";
         int tw = mc.textRenderer.getWidth(theirs), sw = mc.textRenderer.getWidth(sep), mw = mc.textRenderer.getWidth(mine);
         int x = w - 6 - tw;
         ctx.drawTextWithShadow(mc.textRenderer, theirs, x, y, a | 0xFF8A8A);
         ctx.drawTextWithShadow(mc.textRenderer, sep, x - sw, y, a | 0x6A7480);
         ctx.drawTextWithShadow(mc.textRenderer, mine, x - sw - mw, y, a | 0x8AFFA8);
      }
      return y + 11;
   }

   // ================================================================ Bow Charge Meter

   private static boolean bowWasFull;
   private static long bowFullAt;

   /** Draw progress 0..1 of the bow, crossbow or trident being pulled, or -1. */
   private static float bowProgress(MinecraftClient mc, float delta) {
      if (!mc.player.isUsingItem()) return -1.0F;
      ItemStack st = mc.player.getActiveItem();
      float t = mc.player.getItemUseTime(delta);
      if (st.isOf(Items.BOW)) {
         float f = t / 20.0F;
         return Math.min(1.0F, (f * f + f * 2.0F) / 3.0F);
      }
      if (st.isOf(Items.CROSSBOW)) {
         int pull = Math.max(1, CrossbowItem.getPullTime(st, mc.player));
         return Math.min(1.0F, t / pull);
      }
      if (st.isOf(Items.TRIDENT) && BC_TRIDENT.b()) return Math.min(1.0F, t / 10.0F);
      return -1.0F;
   }

   private static void tickBow(MinecraftClient mc) {
      float p = bowProgress(mc, 1.0F);
      boolean full = p >= 1.0F;
      if (full && !bowWasFull) {
         bowFullAt = now();
         if (BC_PING.b()) sound("minecraft:block.note_block.pling", 1.7F, 0.6F);
      }
      bowWasFull = full;
   }

   private static boolean loadedCrossbow(MinecraftClient mc) {
      ItemStack m = mc.player.getMainHandStack(), o = mc.player.getOffHandStack();
      return m.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(m) || o.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(o);
   }

   private static void drawBow(DrawContext ctx, MinecraftClient mc, float delta, float cx, float cy, float forced) {
      float p = forced >= 0.0F ? forced : bowProgress(mc, delta);
      if (p < 0.0F) {
         if (forced < 0.0F && BC_LOADED.b() && loadedCrossbow(mc)) {
            int c = theme();
            int x = Math.round(cx), y = Math.round(cy) + BC_SIZE.i() + 2;
            ctx.fill(x - 1, y, x + 2, y + 3, c);
            ctx.fill(x - 3, y + 1, x + 4, y + 2, c);
         }
         return;
      }
      float flash = forced >= 0.0F ? (p >= 1.0F ? 0.6F : 0.0F) : Math.max(0.0F, 1.0F - (now() - bowFullAt) / 280.0F) * (p >= 1.0F ? 1.0F : 0.0F);
      int col = switch (BC_MODE.i()) {
         case 1 -> BC_COLOR.argb();
         case 2 -> mix(0xFFFF5040, 0xFF50FF80, p);
         default -> theme();
      };
      if (flash > 0.0F) col = mix(col, 0xFFFFFFFF, flash);
      int track = 0x70000000;
      float r = BC_SIZE.i();
      String pct = Math.round(p * 100.0F) + "%";
      switch (BC_STYLE.i()) {
         case 1 -> {
            int w = Math.round(r * 2.0F), x0 = Math.round(cx - r), y0 = Math.round(cy + r * 0.7F + 3.0F);
            ctx.fill(x0 - 1, y0 - 1, x0 + w + 1, y0 + 3, track);
            ctx.fill(x0, y0, x0 + Math.round(w * p), y0 + 2, col);
            if (BC_PCT.b()) ctx.drawCenteredTextWithShadow(mc.textRenderer, pct, Math.round(cx), y0 + 5, col);
         }
         case 2 -> ctx.drawCenteredTextWithShadow(mc.textRenderer, pct, Math.round(cx), Math.round(cy + 6.0F), col);
         default -> {
            // Two brackets either side of the crosshair, filling from the bottom up
            float span = 0.3F;
            ring(ctx, cx, cy, r, 1.5F, 0.5F + 0.1F, 0.5F + 0.1F + span, track);
            ring(ctx, cx, cy, r, 1.5F, 0.5F - 0.1F - span, 0.5F - 0.1F, track);
            ring(ctx, cx, cy, r, 1.5F, 0.5F + 0.1F, 0.5F + 0.1F + span * p, col);
            ring(ctx, cx, cy, r, 1.5F, 0.5F - 0.1F - span * p, 0.5F - 0.1F, col);
            if (BC_PCT.b()) ctx.drawCenteredTextWithShadow(mc.textRenderer, pct, Math.round(cx), Math.round(cy + r + 3.0F), col);
         }
      }
   }
}
