package com.voidcyan.client.more;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * One setting of one of the {@link MoreModules}. Every option registers itself here, so the settings screen, loading and
 * saving are all built from this list: a module only declares its options.
 */
public final class Opt {
   public static final int BOOL = 0, INT = 1, FLOAT = 2, COLOR = 3, ENUM = 4, TEXT = 5, SECTION = 6, BUTTON = 7;
   static final List<Opt> ALL = new ArrayList<>();

   public final int module;
   public final String key;
   public final String label;
   public final int type;
   final float min, max;
   final String[] choices;
   private final double def;
   private final String defText;
   double v;
   String text;
   String desc;
   Supplier<Boolean> shown;
   Runnable action;
   /** Shows the slider value its own way (seconds, percent). */
   java.util.function.IntFunction<String> format;

   private Opt(int module, String key, String label, int type, float min, float max, String[] choices, double def, String defText) {
      this.module = module;
      this.key = key;
      this.label = label;
      this.type = type;
      this.min = min;
      this.max = max;
      this.choices = choices;
      this.def = def;
      this.defText = defText;
      this.v = def;
      this.text = defText;
      ALL.add(this);
   }

   public static Opt bool(int m, String key, String label, boolean def) {
      return new Opt(m, key, label, BOOL, 0, 1, null, def ? 1 : 0, null);
   }

   public static Opt num(int m, String key, String label, int min, int max, int def) {
      return new Opt(m, key, label, INT, min, max, null, def, null);
   }

   public static Opt dec(int m, String key, String label, float min, float max, float def) {
      return new Opt(m, key, label, FLOAT, min, max, null, def, null);
   }

   /** An RGB color (no alpha). */
   public static Opt color(int m, String key, String label, int def) {
      return new Opt(m, key, label, COLOR, 0, 0, null, def & 0xFFFFFF, null);
   }

   public static Opt pick(int m, String key, String label, String[] choices, int def) {
      return new Opt(m, key, label, ENUM, 0, choices.length - 1, choices, def, null);
   }

   public static Opt text(int m, String key, String label, String def) {
      return new Opt(m, key, label, TEXT, 0, 0, null, 0, def);
   }

   public static Opt section(int m, String title) {
      return new Opt(m, "", title, SECTION, 0, 0, null, 0, null);
   }

   public static Opt button(int m, String label, String button, Runnable action) {
      Opt o = new Opt(m, "", label, BUTTON, 0, 0, null, 0, button);
      o.action = action;
      return o;
   }

   public Opt desc(String d) {
      this.desc = d;
      return this;
   }

   public Opt when(Supplier<Boolean> cond) {
      this.shown = cond;
      return this;
   }

   public Opt fmt(java.util.function.IntFunction<String> f) {
      this.format = f;
      return this;
   }

   public boolean b() {
      return this.v != 0;
   }

   public int i() {
      return (int)Math.round(this.v);
   }

   public float f() {
      return (float)this.v;
   }

   public String s() {
      return this.text == null ? "" : this.text;
   }

   /** The color with full alpha. */
   public int argb() {
      return 0xFF000000 | this.i();
   }

   void set(double nv) {
      if (this.type == INT || this.type == FLOAT || this.type == ENUM) nv = Math.max(this.min, Math.min(this.max, nv));
      this.v = nv;
   }

   void reset() {
      this.v = this.def;
      this.text = this.defText;
   }

   boolean saved() {
      return this.type != SECTION && this.type != BUTTON && !this.key.isEmpty();
   }

   void load(Properties p) {
      if (!this.saved()) return;
      String s = p.getProperty("mm." + this.key);
      if (s == null) return;
      if (this.type == TEXT) {
         this.text = s;
         return;
      }
      try {
         this.set(this.type == BOOL ? (Boolean.parseBoolean(s) ? 1 : 0) : Double.parseDouble(s));
      } catch (NumberFormatException ignored) {
      }
   }

   void save(Properties p) {
      if (!this.saved()) return;
      String s = switch (this.type) {
         case BOOL -> String.valueOf(this.b());
         case FLOAT -> String.valueOf(this.f());
         case TEXT -> this.s();
         default -> String.valueOf(this.i());
      };
      p.setProperty("mm." + this.key, s);
   }
}
