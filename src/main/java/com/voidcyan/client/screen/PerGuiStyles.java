package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.Properties;

/**
 * Keeps the Settings Style and the classic GUI Look separately for every GUI type. The live values in
 * {@link SettingsStyle} / {@link GuiLook} always belong to the GUI type that is active; switching the type puts the
 * old type's values away and brings back what the new type had (or keeps the current ones the first time).
 */
public final class PerGuiStyles {
   private PerGuiStyles() {}

   public static final int TYPES = 6;
   private static final Properties[] SETTINGS = new Properties[TYPES];
   private static final Properties[] LOOK = new Properties[TYPES];
   /** The GUI type the live values belong to; -1 until the config is loaded. */
   private static int current = -1;

   private static int type() {
      return Math.max(0, Math.min(TYPES - 1, VoidCyanClient.guiType));
   }

   private static void stash(int t) {
      SETTINGS[t] = new Properties();
      StyleFields.save(SettingsStyle.class, "", SETTINGS[t]);
      LOOK[t] = new Properties();
      StyleFields.save(GuiLook.class, "", LOOK[t]);
   }

   /** Call before the GUI opens and before saving: swaps the styles when the GUI type changed since last time. */
   public static void sync() {
      int t = type();
      if (current == t) return;
      if (current >= 0) {
         stash(current);
         if (SETTINGS[t] != null) StyleFields.load(SettingsStyle.class, "", SETTINGS[t]);
         if (LOOK[t] != null) StyleFields.load(GuiLook.class, "", LOOK[t]);
      }
      current = t;
   }

   /** The live values are meant for the GUI type that is set right now (after importing a share code). */
   public static void adopt() {
      current = type();
   }

   public static void save(Properties props) {
      sync();
      stash(current);
      for (int t = 0; t < TYPES; t++) {
         if (SETTINGS[t] != null) for (String k : SETTINGS[t].stringPropertyNames()) props.setProperty("ss.g" + t + "." + k, SETTINGS[t].getProperty(k));
         if (LOOK[t] != null) for (String k : LOOK[t].stringPropertyNames()) props.setProperty("gl.g" + t + "." + k, LOOK[t].getProperty(k));
      }
   }

   /** After SettingsStyle.load / GuiLook.load: the live values are the saved GUI type's. */
   public static void load(Properties props) {
      for (int t = 0; t < TYPES; t++) {
         SETTINGS[t] = sub(props, "ss.g" + t + ".");
         LOOK[t] = sub(props, "gl.g" + t + ".");
      }
      current = type();
   }

   private static Properties sub(Properties props, String prefix) {
      Properties out = null;
      for (String k : props.stringPropertyNames()) {
         if (!k.startsWith(prefix)) continue;
         if (out == null) out = new Properties();
         out.setProperty(k.substring(prefix.length()), props.getProperty(k));
      }
      return out;
   }
}
