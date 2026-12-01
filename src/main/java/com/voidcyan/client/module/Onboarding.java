package com.voidcyan.client.module;

import com.voidcyan.client.screen.OnboardingScreen;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * The first-launch tour: shown once on the title screen, remembered in its own small file (so the main config is not
 * touched), and replayable from GUI Look.
 */
public final class Onboarding {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("voidcyan-onboarding.properties");
   private static boolean loaded;
   private static boolean shownThisSession;
   public static boolean done;
   public static int playerType = -1;
   public static int interest = -1;

   private Onboarding() {
   }

   private static void load() {
      if (loaded) return;
      loaded = true;
      if (!Files.exists(FILE)) return;
      Properties p = new Properties();
      try (InputStream in = Files.newInputStream(FILE)) {
         p.load(in);
         done = Boolean.parseBoolean(p.getProperty("done", "false"));
         playerType = Integer.parseInt(p.getProperty("playerType", "-1"));
         interest = Integer.parseInt(p.getProperty("interest", "-1"));
      } catch (Exception ignored) {
      }
   }

   public static void save() {
      Properties p = new Properties();
      p.setProperty("done", Boolean.toString(done));
      p.setProperty("playerType", Integer.toString(playerType));
      p.setProperty("interest", Integer.toString(interest));
      try (OutputStream out = Files.newOutputStream(FILE)) {
         p.store(out, "VoidCyan first-launch tour");
      } catch (Exception ignored) {
      }
   }

   /** Called when the title screen opens: shows the tour the first time only. */
   public static void onTitle(MinecraftClient client, Screen title) {
      load();
      if (done || shownThisSession) return;
      // Not over the dev tests, which wait on the title screen
      java.io.File dir = client.runDirectory;
      if (new java.io.File(dir, "voidcyan-uitest").exists() || new java.io.File(dir, "voidcyan-perftest").exists()) return;
      shownThisSession = true;
      client.send(() -> {
         if (client.currentScreen == title) client.setScreen(new OnboardingScreen(title));
      });
   }

   /** Marks the tour as seen (finished or skipped) and saves the answers. */
   public static void finish(int type, int likes) {
      load();
      done = true;
      if (type >= 0) playerType = type;
      if (likes >= 0) interest = likes;
      save();
   }

   public static void replay(Screen parent) {
      load();
      shownThisSession = true;
      MinecraftClient.getInstance().setScreen(new OnboardingScreen(parent));
   }
}
