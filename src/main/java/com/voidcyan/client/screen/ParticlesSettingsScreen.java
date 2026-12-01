package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.VisualTweaks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public class ParticlesSettingsScreen extends BaseSettingsScreen {
   /** Search text of the Every Particle list (kept while the game runs). */
   private static String query = "";

   /** Dev visual test: types into the search box. */
   static void uiTestQuery(String q) {
      query = q;
   }

   public ParticlesSettingsScreen(Screen parent) {
      super(parent, "Particles");
   }

   /** "angry_villager" -> "Angry Villager", with the mod name for particles that aren't vanilla. */
   private static String niceName(Identifier id) {
      StringBuilder sb = new StringBuilder();
      for (String w : id.getPath().split("[_/]")) {
         if (w.isEmpty()) continue;
         if (!sb.isEmpty()) sb.append(' ');
         sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
      }

      return id.getNamespace().equals("minecraft") ? sb.toString() : sb + " (" + id.getNamespace() + ")";
   }

   private static boolean matches(Identifier id, String name) {
      String q = query.trim().toLowerCase(Locale.ROOT);
      return q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q) || id.toString().contains(q.replace(' ', '_'));
   }

   private static List<Identifier> allIds() {
      List<Identifier> ids = new ArrayList<>(Registries.PARTICLE_TYPE.getIds());
      ids.sort(Comparator.comparing(ParticlesSettingsScreen::niceName));
      return ids;
   }

   @Override
   protected String subtitleOverride() {
      int n = VisualTweaks.hiddenParticleCount();
      return n == 0 ? null : n + (n == 1 ? " particle" : " particles") + " switched off";
   }

   @Override
   protected void buildSettings() {
      this.addSection("Quick Toggles");
      this.addBoolean("Critical Hit Particles", () -> VoidCyanClient.isCriticalParticlesEnabled, val -> VoidCyanClient.isCriticalParticlesEnabled = val);
      this.addBoolean("Damage Particles", () -> VoidCyanClient.isDamageParticlesEnabled, val -> VoidCyanClient.isDamageParticlesEnabled = val);
      this.addBoolean("Explosion Particles", () -> VoidCyanClient.isExplosionParticlesEnabled, val -> VoidCyanClient.isExplosionParticlesEnabled = val);
      this.addBoolean("Potion Particles", () -> VoidCyanClient.isPotionParticlesEnabled, val -> VoidCyanClient.isPotionParticlesEnabled = val);
      this.addBoolean("All Particles", () -> VoidCyanClient.isParticlesEnabled, val -> VoidCyanClient.isParticlesEnabled = val);

      this.addSection("Every Particle");
      this.addInputField("Search", () -> query, val -> query = val);
      this.desc("Type part of a particle's name.");
      List<Identifier> ids = allIds();
      this.addButton("Matching Particles", "Enable All", () -> {
         for (Identifier id : ids) {
            if (matches(id, niceName(id))) VisualTweaks.setParticleHidden(id, false);
         }
      });
      this.addButton("", "Disable All", () -> {
         for (Identifier id : ids) {
            if (matches(id, niceName(id))) VisualTweaks.setParticleHidden(id, true);
         }
      });

      for (Identifier id : ids) {
         String name = niceName(id);
         this.addBoolean(name, () -> !VisualTweaks.particleHidden(id), val -> VisualTweaks.setParticleHidden(id, !val));
         this.desc(id.toString());
         this.shownIf(() -> matches(id, name));
      }
   }
}
