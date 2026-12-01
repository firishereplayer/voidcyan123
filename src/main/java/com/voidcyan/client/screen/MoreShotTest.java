package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.more.MoreModules;
import com.voidcyan.client.more.MoreModulesScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

/**
 * Dev visual test ("moretest" in the trigger file): every page of the newer modules with its live preview, then the
 * in-world ones (beacon range, footprints, name colors, clouds, chat, kill cam, celebrations, screensaver).
 */
final class MoreShotTest {
   private static int wait;

   private MoreShotTest() {
   }

   private static void scene(String name, Runnable setup, int ticks) {
      UiShotTest.addScene(name, () -> {
         setup.run();
         wait = 0;
      }, () -> ++wait > ticks);
   }

   /** Third person with the camera turned on its own (the player keeps facing where it walks), HUD on. */
   private static void look(MinecraftClient mc, float yaw, float pitch) {
      mc.setScreen(null);
      mc.options.hudHidden = false;
      mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
      VoidCyanClient.freelookYaw = yaw;
      VoidCyanClient.freelookPitch = pitch;
      VoidCyanClient.freelookActive = true;
   }

   private static net.minecraft.entity.mob.HuskEntity husk(MinecraftClient mc) {
      for (Entity e : mc.world.getEntities()) {
         if (e instanceof net.minecraft.entity.mob.HuskEntity h && e.distanceTo(mc.player) < 8.0F) return h;
      }
      return null;
   }

   /** A scene that waits real time instead of frames (the test world can run at ~10 FPS). */
   private static void timed(String name, Runnable setup, long ms) {
      final long[] at = new long[1];
      UiShotTest.addScene(name, () -> {
         at[0] = System.currentTimeMillis();
         setup.run();
      }, () -> System.currentTimeMillis() - at[0] >= ms);
   }

   private static void server(MinecraftClient mc, String... commands) {
      if (mc.getServer() == null) return;
      mc.getServer().execute(() -> {
         for (String c : commands) mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource(), c);
      });
   }

   /** "worldonly" in the trigger file as well: just the World Change scenes. */
   private static boolean worldOnly(MinecraftClient mc) {
      try {
         return java.nio.file.Files.readString(new java.io.File(mc.runDirectory, "voidcyan-uitest").toPath()).contains("worldonly");
      } catch (Exception e) {
         return false;
      }
   }

   static void build(MinecraftClient mc) {
      final boolean worldOnly = worldOnly(mc);
      final boolean[] keep = new boolean[4];
      final Object[] keepView = new Object[2];
      final int[] fov = {0};
      scene("mm00_enable", () -> {
         keep[0] = mc.options.hudHidden;
         keep[1] = VoidCyanClient.freelookShowOwnNametag;
         keep[2] = VoidCyanClient.isFreelookEnabled;
         keep[3] = VoidCyanClient.freelookActive;
         keepView[0] = mc.options.getPerspective();
         keepView[1] = mc.world.getDifficulty().getName();
         MoreModules.uiTestSnapshot();
         // one at a time, the way you'd turn them on, so each new panel finds its own free spot
         for (int i = 0; i < MoreModules.NAMES.length && !worldOnly; i++) {
            if (i == MoreModules.AFK || i == MoreModules.WORLD_CHANGE || MoreModules.on[i]) continue;
            MoreModules.on[i] = true;
            MoreModules.placeNew(i);
         }
         for (ClickGuiScreen.HudElement e : EditHudScreen.elements()) {
            try {
               if (Boolean.TRUE.equals(e.isEnabled.get())) {
                  float sc = e.getScale.get();
                  System.out.println("[uitest] panel " + e.name + " at " + e.getX.get() + "," + e.getY.get() + " size " + Math.round(e.getWidth.get() * sc) + "x" + Math.round(e.getHeight.get() * sc));
               }
            } catch (Throwable t) {
               // skip it
            }
         }
         MoreModules.uiTestSet("kc.mobs", 1);
         MoreModules.uiTestSet("be.show", 2);
         MoreModules.uiTestSet("fr.players", 0);
         MoreModules.uiTestSet("fr.min", 1);
         MoreModules.uiTestSet("fr.end", 3);
         // World-only runs judge the look of the world itself, so no HUD in the way
         mc.options.hudHidden = worldOnly;
      }, 10);
      if (!worldOnly) {
      for (int i = 0; i < MoreModules.NAMES.length; i++) {
         final int m = i;
         scene(String.format("mm1%02d_%s", m, MoreModules.NAMES[m].replace(' ', '_').toLowerCase()), () -> mc.setScreen(new MoreModulesScreen(null, m)), 25);
      }
      scene("mm200_hud", () -> {
         BlockPos p = mc.player.getBlockPos();
         server(mc, "time set 10000", "difficulty easy",
            String.format("fill %d %d %d %d %d %d air", p.getX() - 4, p.getY(), p.getZ() - 3, p.getX() + 4, p.getY() + 3, p.getZ() + 26),
            String.format("fill %d %d %d %d %d %d smooth_stone", p.getX() - 4, p.getY() - 1, p.getZ() - 3, p.getX() + 4, p.getY() - 1, p.getZ() + 26));
         mc.player.getAbilities().flying = false;
         mc.player.sendAbilitiesUpdate();
         mc.player.setYaw(0.0F);
         mc.player.setPitch(0.0F);
         VoidCyanClient.isFreelookEnabled = true;
         VoidCyanClient.freelookShowOwnNametag = true;
         look(mc, 0.0F, 20.0F);
      }, 40);
      final int[] steps = new int[1];
      UiShotTest.addScene("mm201_footprints_walking", () -> {
         // from behind, so the trail is on the floor between the camera and the player
         look(mc, 0.0F, 35.0F);
         steps[0] = 0;
         mc.options.forwardKey.setPressed(true);
      }, () -> {
         // a walk on the floor: creative flight leaves no prints
         mc.player.getAbilities().flying = false;
         if (steps[0] == 12) System.out.println("[uitest] walking, on ground " + mc.player.isOnGround() + ", flying " + mc.player.getAbilities().flying);
         if (steps[0] == 30) System.out.println("[uitest] footprints: " + MoreModules.uiTestFootprints());
         return ++steps[0] > 30;
      });
      scene("mm202_footprints_name_gradient", () -> mc.options.forwardKey.setPressed(false), 14);
      scene("mm210_beacon_range", () -> {
         BlockPos p = mc.player.getBlockPos();
         int x = p.getX() + 6, y = p.getY(), z = p.getZ() - 7;
         server(mc,
            String.format("fill %d %d %d %d %d %d air", x - 3, y, z - 3, x + 3, y + 6, z + 3),
            String.format("fill %d %d %d %d %d %d iron_block", x - 2, y, z - 2, x + 2, y, z + 2),
            String.format("fill %d %d %d %d %d %d iron_block", x - 1, y + 1, z - 1, x + 1, y + 1, z + 1),
            String.format("setblock %d %d %d beacon", x, y + 2, z));
         look(mc, 200.0F, 28.0F);
      }, 70);
      scene("mm220_clouds", () -> {
         server(mc, "time set 6000");
         MoreModules.uiTestSet("cc.height", 232);
         look(mc, 180.0F, -35.0F);
      }, 30);
      scene("mm230_chat_highlights", () -> {
         look(mc, 180.0F, 15.0F);
         String me = mc.player.getName().getString();
         mc.inGameHud.getChatHud().addMessage(Text.literal("<Wren> anyone up for a trip to the desert?"));
         mc.inGameHud.getChatHud().addMessage(Text.literal("<Moth> hey " + me + ", come look at this"));
      }, 12);
      scene("mm240_kill_cam_target", () -> {
         look(mc, 150.0F, 12.0F);
         BlockPos p = mc.player.getBlockPos();
         server(mc, String.format("summon husk %d.5 %d %d.5 {NoAI:1b,Health:1f,Silent:1b,PersistenceRequired:1b}", p.getX() + 1, p.getY(), p.getZ() + 2));
      }, 25);
      scene("mm241_kill_cam", () -> {
         net.minecraft.entity.mob.HuskEntity target = husk(mc);
         if (target != null) {
            mc.interactionManager.attackEntity(mc.player, target);
            mc.player.swingHand(Hand.MAIN_HAND);
            System.out.println("[uitest] hit husk, health " + target.getHealth() + " alive " + target.isAlive());
         } else {
            System.out.println("[uitest] no husk to hit");
         }
      }, 8);
      timed("mm242_kill_cam_orbit", () -> {
         net.minecraft.entity.mob.HuskEntity target = husk(mc);
         System.out.println("[uitest] husk after hit: " + (target == null ? "gone" : "health " + target.getHealth() + " alive " + target.isAlive()));
         // a fist hit can come in short of a kill; finish it so the kill cam still has a death to show
         if (target != null && target.isAlive()) server(mc, "kill " + target.getUuidAsString());
      }, 1300);
      timed("mm243_after_fight", () -> {}, 4500);
      timed("mm250_celebrate_cannons", () -> MoreModules.uiTestButton(MoreModules.CELEBRATIONS, "Celebrate"), 1300);
      timed("mm251_celebrate_fireworks", () -> {
         MoreModules.uiTestSet("ce.style", 2);
         MoreModules.uiTestButton(MoreModules.CELEBRATIONS, "Celebrate");
      }, 1150);
      timed("mm252_celebrate_confetti", () -> {
         MoreModules.uiTestSet("ce.style", 0);
         MoreModules.uiTestButton(MoreModules.CELEBRATIONS, "Celebrate");
      }, 1400);
      scene("mm260_afk_night_sky", () -> {
         MoreModules.on[MoreModules.AFK] = true;
         MoreModules.uiTestButton(MoreModules.AFK, "Show");
      }, 70);
      String[] scenes = {"aurora", "drift", "sunset_waves"};
      for (int s = 0; s < scenes.length; s++) {
         final int pick = s + 1;
         scene("mm26" + pick + "_afk_" + scenes[s], () -> MoreModules.uiTestSet("afk.scene", pick), 30);
      }
      }
      timed("mm270_world_setup", () -> {
         java.util.Arrays.fill(MoreModules.on, false);
         server(mc, "time set 6000", "weather clear");
         look(mc, 30.0F, 15.0F);
      }, 1500);
      String[] worlds = {"sunflower", "error", "cyber", "blueprint", "candy", "frost", "ink", "terminal", "golden", "modern", "firestorm", "rainstorm"};
      for (int s = 0; s < worlds.length; s++) {
         if (worldOnly && s != 2 && s != 10 && s != 11) continue;
         final int pick = s;
         timed("mm27" + (char)('a' + s) + "_world_" + worlds[s], () -> {
            MoreModules.on[MoreModules.WORLD_CHANGE] = true;
            MoreModules.uiTestSet("wc.theme", pick);
            look(mc, 30.0F, 15.0F);
         }, 4500);
      }
      timed("mm28z_world_debug", () -> System.out.println("[uitest] world change " + com.voidcyan.client.more.WorldChange.debug()), 300);
      // Down on real ground: grass, leaves and water lose their biome tint, small plants turn into sunflowers
      // The test world is a void platform, so a small garden is built in front of the player and the area is put back after
      timed("mm28a_ground_setup", () -> {
         MoreModules.on[MoreModules.WORLD_CHANGE] = false;
         server(mc,
            "execute at @p run clone ~-9 ~-1 ~-1 ~5 ~8 ~11 ~-9 ~-40 ~-1",
            "execute at @p run fill ~-9 ~-1 ~-1 ~5 ~-1 ~11 grass_block",
            "execute at @p run fill ~-9 ~ ~-1 ~5 ~ ~11 short_grass replace air",
            "execute at @p run fill ~-1 ~ ~2 ~0 ~ ~11 air",
            "execute at @p run fill ~-1 ~-1 ~2 ~0 ~-1 ~11 stone_bricks",
            "execute at @p run fill ~-2 ~ ~-1 ~2 ~ ~2 air",
            "execute at @p run fill ~-2 ~-1 ~-1 ~2 ~-1 ~2 stone_bricks",
            "execute at @p run setblock ~-2 ~ ~0 lantern",
            "execute at @p run setblock ~3 ~ ~3 cobblestone",
            "execute at @p run setblock ~4 ~ ~4 stone",
            "execute at @p run setblock ~4 ~ ~3 stone",
            "execute at @p run fill ~-8 ~ ~7 ~-5 ~ ~10 air",
            "execute at @p run fill ~-8 ~-1 ~7 ~-5 ~-1 ~10 water",
            "execute at @p run setblock ~-1 ~ ~3 poppy",
            "execute at @p run setblock ~-3 ~ ~5 dandelion",
            "execute at @p run setblock ~1 ~ ~5 cornflower",
            "execute at @p run setblock ~-4 ~ ~2 oxeye_daisy",
            "execute at @p run setblock ~-2 ~ ~8 fern",
            "execute at @p run setblock ~-3 ~ ~3 tall_grass[half=lower]",
            "execute at @p run setblock ~-3 ~1 ~3 tall_grass[half=upper]",
            "execute at @p run setblock ~1 ~ ~6 lantern",
            "execute at @p run setblock ~2 ~ ~8 air",
            "execute at @p run place feature minecraft:oak ~2 ~ ~8",
            "kill @e[type=item]");
         look(mc, 30.0F, 25.0F);
      }, 3500);
      int[] ground = {2, 10, 11, 0, 5, 4};
      String[] groundNames = {"cyber", "firestorm", "rainstorm", "sunflower", "frost", "candy"};
      for (int s = 0; s < ground.length; s++) {
         if (worldOnly && s > 2) continue;
         final int pick = ground[s];
         timed("mm28" + (char)('b' + s) + "_ground_" + groundNames[s], () -> {
            MoreModules.on[MoreModules.WORLD_CHANGE] = true;
            MoreModules.uiTestSet("wc.theme", pick);
            look(mc, 30.0F, 25.0F);
         }, 6000);
      }
      // Looking out over the garden to the horizon: the sky, the clouds and the falling rain or embers
      int[] skies = {2, 10, 11};
      for (int s = 0; s < skies.length; s++) {
         final int pick = skies[s];
         timed("mm28" + (char)('p' + s) + "_sky_" + groundNames[s], () -> {
            MoreModules.on[MoreModules.WORLD_CHANGE] = true;
            MoreModules.uiTestSet("wc.theme", pick);
            look(mc, 30.0F, -6.0F);
         }, 5000);
      }
      // From the front, the way you'd see yourself in F5: your reflection in the soaked bricks
      timed("mm28s_reflect_rainstorm", () -> {
         MoreModules.on[MoreModules.WORLD_CHANGE] = true;
         MoreModules.uiTestSet("wc.theme", 11);
         // A wide lens so the whole mirrored body fits on screen
         fov[0] = mc.options.getFov().getValue();
         mc.options.getFov().setValue(110);
         look(mc, 195.0F, 9.0F);
      }, 4000);
      timed("mm28y_world_off", () -> {
         if (fov[0] > 0) mc.options.getFov().setValue(fov[0]);
         MoreModules.on[MoreModules.WORLD_CHANGE] = false;
         server(mc,
            "execute at @p run clone ~-9 ~-40 ~-1 ~5 ~-31 ~11 ~-9 ~-1 ~-1",
            "execute at @p run fill ~-9 ~-40 ~-1 ~5 ~-31 ~11 air",
            "kill @e[type=item]");
      }, 3000);
      scene("mm299_restore", () -> {
         MoreModules.uiTestRestore();
         mc.options.forwardKey.setPressed(false);
         mc.options.hudHidden = keep[0];
         VoidCyanClient.freelookShowOwnNametag = keep[1];
         VoidCyanClient.isFreelookEnabled = keep[2];
         VoidCyanClient.freelookActive = keep[3];
         mc.options.setPerspective((net.minecraft.client.option.Perspective)keepView[0]);
         server(mc, "difficulty " + keepView[1]);
         mc.setScreen(null);
      }, 5);
   }
}
