package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import net.minecraft.util.math.MathHelper;

/**
 * Every look option of the Orbit GUI: colors, the ring, tiles, the hub, the side panel and its rows, the particles
 * behind it and motion. Saved with the client config under "orbitLook."; -1 colors follow the look automatically.
 */
public final class OrbitLook {
   public static final String[] ACCENT_MODES = {"Theme Color", "Custom", "Rainbow"};
   public static final String[] RING_STYLES = {"Dashed", "Dotted", "Solid", "Double", "Off"};
   public static final String[] TILE_SHAPES = {"Circle", "Rounded Square", "Outline Only"};
   public static final String[] OPEN_STYLES = {"Fly Out", "Fade", "Spin In", "Pop", "Drop"};
   public static final String[] LABEL_MODES = {"Under Tiles", "On Hover", "Off"};
   public static final String[] PANEL_SIDES = {"Left", "Right"};
   public static final String[] TOGGLES = {"Switch", "Dot", "Check", "Text"};

   // ---- Colors ----
   public static int accentMode = 0;
   public static int accent = 0xFF7EB6;
   public static int backdrop = 0x070510;
   public static int backdropOpacity = 78;
   public static int backdrop2 = -1;
   public static int edgeShade = 35;
   public static int backGlow = 19;
   public static int backGlowSize = 100;
   public static int textColor = 0xFFFFFF;
   public static int labelColor = -1;
   public static int iconColor = -1;
   public static int descColor = -1;

   // ---- Ring ----
   public static int ringStyle = 0;
   public static int ringOpacity = 35;
   public static int ringSpin = 5;
   public static int ringSize = 100;
   public static int ringWidth = 100;

   // ---- Tiles ----
   public static int tileShape = 0;
   public static int tileColor = 0x140E1E;
   public static int tileTint = 10;
   public static int tileSize = 100;
   public static int tileRim = 45;
   public static int hoverGrow = 14;
   public static int tileGlow = 45;
   public static int labelMode = 0;
   public static int labelSize = 68;
   public static int openStyle = 0;

   // ---- Hub ----
   public static int hubSize = 100;
   public static int hubColor = -1;
   public static String hubText = "VOIDCYAN";
   public static boolean showLogo = true;
   public static boolean hubRings = true;

   // ---- Panel ----
   public static int panelSide = 0;
   public static int panelWidth = 34;
   public static int panelColor = 0x0E0A16;
   public static int panelOpacity = 92;
   public static int panelBorder = 30;
   public static int panelRadius = 10;
   public static boolean panelGlow = true;
   public static int panelSheen = 14;
   public static String brandText = "V O I D C Y A N";
   public static String subText = "ORBIT";
   public static boolean showCounts = true;

   // ---- Rows ----
   public static int rowColor = 0x17111F;
   public static int rowOpacity = 85;
   public static int rowHeight = 28;
   public static int rowGap = 4;
   public static int rowRadius = 7;
   public static boolean rowDesc = true;
   public static boolean enabledBar = true;
   public static int toggleStyle = 0;

   // ---- Particles ----
   public static int particles = 1;
   public static int particleCount = 34;
   public static int particleSpeed = 100;
   public static int particleSize = 100;
   public static int particleColor = -1;
   public static int particleOpacity = 100;
   public static int wind = 6;

   // ---- Extras and motion ----
   public static boolean showSearchPill = true;
   public static boolean showHint = true;
   public static int animSpeed = 100;
   public static int uiScale = 100;
   public static int lookVersion = 1;

   public static final String[] PRESETS = {"Default", "Frost", "Ember", "Starfield", "Bubblegum", "Minimal", "Blocky", "Mono"};

   /** Order of the options inside a share code. Never reorder or remove: new options go at the end. */
   private static final String[] CODE_ORDER = {
      "accentMode", "accent", "backdrop", "backdropOpacity", "backdrop2", "edgeShade", "backGlow", "backGlowSize", "textColor",
      "labelColor", "iconColor", "descColor", "ringStyle", "ringOpacity", "ringSpin", "ringSize", "ringWidth", "tileShape",
      "tileColor", "tileTint", "tileSize", "tileRim", "hoverGrow", "tileGlow", "labelMode", "labelSize", "openStyle", "hubSize",
      "hubColor", "hubText", "showLogo", "hubRings", "panelSide", "panelWidth", "panelColor", "panelOpacity", "panelBorder",
      "panelRadius", "panelGlow", "panelSheen", "brandText", "subText", "showCounts", "rowColor", "rowOpacity", "rowHeight",
      "rowGap", "rowRadius", "rowDesc", "enabledBar", "toggleStyle", "particles", "particleCount", "particleSpeed", "particleSize",
      "particleColor", "particleOpacity", "wind", "showSearchPill", "showHint", "animSpeed", "uiScale"
   };

   private static final Properties DEFAULTS = new Properties();

   static {
      StyleFields.save(OrbitLook.class, "", DEFAULTS);
   }

   private static List<AltGuiScreen.Opt> opts;

   private OrbitLook() {
   }

   // ---- Colors the GUI draws with (RGB) ----
   public static int accent() {
      return switch (accentMode) {
         case 1 -> accent & 0xFFFFFF;
         case 2 -> MathHelper.hsvToRgb((System.currentTimeMillis() % 7000L) / 7000.0F, 0.55F, 1.0F) & 0xFFFFFF;
         default -> VoidCyanClient.getPrimaryColor() & 0xFFFFFF;
      };
   }

   public static int labels() {
      return labelColor >= 0 ? labelColor & 0xFFFFFF : GuiStyle.blend(panelColor, textColor, 0.8F);
   }

   public static int desc() {
      return descColor >= 0 ? descColor & 0xFFFFFF : GuiStyle.blend(panelColor, textColor, 0.6F);
   }

   public static int icons() {
      return iconColor >= 0 ? iconColor & 0xFFFFFF : GuiStyle.blend(GuiStyle.blend(panelColor, textColor, 0.85F), accent(), 0.35F);
   }

   public static int hub() {
      return hubColor >= 0 ? hubColor & 0xFFFFFF : GuiStyle.blend(tileColor, 0x000000, 0.12F);
   }

   public static int backdropBottom() {
      return backdrop2 >= 0 ? backdrop2 & 0xFFFFFF : backdrop & 0xFFFFFF;
   }

   // ---- Saving, presets and codes ----
   public static void reset() {
      int scale = uiScale;
      StyleFields.load(OrbitLook.class, "", DEFAULTS);
      uiScale = scale;
   }

   /** A built-in look. Your UI scale stays. */
   public static void applyPreset(int i) {
      reset();
      switch (i) {
         case 1 -> {
            accentMode = 1;
            accent = 0x8FD8FF;
            backdrop = 0x040912;
            backdrop2 = 0x0A1A2C;
            backdropOpacity = 84;
            tileColor = 0x0D1622;
            panelColor = 0x0A121C;
            rowColor = 0x111C28;
            backGlow = 24;
            ringStyle = 1;
            ringOpacity = 45;
            particles = 2;
            particleCount = 80;
            particleOpacity = 90;
            wind = 4;
         }
         case 2 -> {
            accentMode = 1;
            accent = 0xFF8A3D;
            backdrop = 0x0C0604;
            backdrop2 = 0x220C04;
            backdropOpacity = 86;
            tileColor = 0x1A0E08;
            panelColor = 0x140A06;
            rowColor = 0x20130C;
            backGlow = 32;
            ringStyle = 2;
            ringOpacity = 30;
            ringSpin = 2;
            tileGlow = 60;
            particles = 4;
            particleCount = 70;
            wind = 0;
         }
         case 3 -> {
            accentMode = 1;
            accent = 0xA58BFF;
            backdrop = 0x030210;
            backdrop2 = 0x0E0826;
            backdropOpacity = 92;
            edgeShade = 55;
            tileColor = 0x100C20;
            panelColor = 0x0B0818;
            rowColor = 0x151028;
            ringStyle = 3;
            ringSpin = 2;
            ringOpacity = 40;
            particles = 3;
            particleCount = 120;
            wind = 2;
         }
         case 4 -> {
            accentMode = 1;
            accent = 0xFF8FCF;
            backdrop = 0x14061A;
            backdrop2 = 0x260A2A;
            tileColor = 0x24102A;
            tileTint = 16;
            panelColor = 0x1C0B22;
            rowColor = 0x2A1430;
            panelRadius = 16;
            rowRadius = 12;
            rowHeight = 30;
            toggleStyle = 1;
            tileGlow = 60;
            hoverGrow = 20;
            openStyle = 3;
            particles = 5;
            particleCount = 28;
            particleSize = 120;
         }
         case 5 -> {
            backGlow = 0;
            edgeShade = 0;
            tileGlow = 0;
            panelGlow = false;
            panelSheen = 0;
            hubRings = false;
            ringStyle = 2;
            ringOpacity = 16;
            ringSpin = 0;
            particles = 0;
            showHint = false;
            rowDesc = false;
            rowHeight = 24;
            openStyle = 1;
         }
         case 6 -> {
            tileShape = 1;
            panelRadius = 2;
            rowRadius = 2;
            toggleStyle = 2;
            openStyle = 3;
            ringStyle = 2;
            ringSpin = 0;
            tileRim = 70;
            hoverGrow = 8;
            panelSheen = 0;
            particles = 0;
         }
         case 7 -> {
            accentMode = 1;
            accent = 0xE6E6EA;
            backdrop = 0x070709;
            backdrop2 = 0x111114;
            tileColor = 0x141417;
            tileTint = 4;
            panelColor = 0x0F0F12;
            rowColor = 0x19191D;
            ringStyle = 1;
            particles = 3;
            particleColor = 0xFFFFFF;
            particleCount = 70;
            tileGlow = 25;
            toggleStyle = 3;
         }
         default -> {}
      }
   }

   public static String exportCode() {
      return StyleFields.shortCode(OrbitLook.class, "VCO-", CODE_ORDER, PRESETS.length, OrbitLook::applyPreset);
   }

   public static boolean importCode(String code) {
      int scale = uiScale;
      boolean ok = StyleFields.applyShortCode(OrbitLook.class, "VCO-", CODE_ORDER, PRESETS.length, OrbitLook::applyPreset, code) != -2;
      if (ok) uiScale = scale;
      AltGuiScreen.sanitizeOptions(options());
      return ok;
   }

   public static void save(Properties props) {
      StyleFields.save(OrbitLook.class, "orbitLook.", props);
   }

   public static void load(Properties props) {
      StyleFields.load(OrbitLook.class, "orbitLook.", props);
      lookVersion = 1;
      uiScale = Math.max(60, Math.min(160, uiScale));
      animSpeed = Math.max(25, Math.min(300, animSpeed));
      if (hubText == null) hubText = "";
      if (brandText == null) brandText = "";
      if (subText == null) subText = "";
      AltGuiScreen.sanitizeOptions(options());
   }

   static void randomPalette(Random r) {
      float h = r.nextFloat();
      accentMode = 1;
      accent = AltGuiScreen.hsb(h, 0.35F + r.nextFloat() * 0.45F, 1.0F);
      float bh = h + (r.nextFloat() - 0.5F) * 0.2F;
      float sat = 0.25F + r.nextFloat() * 0.45F;
      backdrop = AltGuiScreen.hsb(bh, sat, 0.03F + r.nextFloat() * 0.04F);
      backdrop2 = r.nextBoolean() ? -1 : AltGuiScreen.hsb(bh + 0.04F, sat, 0.1F + r.nextFloat() * 0.06F);
      tileColor = AltGuiScreen.hsb(bh, sat, 0.09F + r.nextFloat() * 0.05F);
      panelColor = AltGuiScreen.hsb(bh, sat, 0.06F + r.nextFloat() * 0.04F);
      rowColor = AltGuiScreen.hsb(bh, sat * 0.9F, 0.11F + r.nextFloat() * 0.05F);
      textColor = 0xFFFFFF;
      labelColor = iconColor = descColor = hubColor = particleColor = -1;
      particles = 1 + r.nextInt(GuiParticles.KINDS.length - 1);
   }

   static void randomize() {
      Random r = new Random();
      reset();
      AltGuiScreen.randomizeOptions(options(), Set.of("UI scale", "Animation speed", "Particles"), r);
      randomPalette(r);
      AltGuiScreen.sanitizeOptions(options());
   }

   // ---- The option list (shared by the editor and Settings > Customizability) ----
   static List<AltGuiScreen.Opt> options() {
      if (opts != null) return opts;
      List<AltGuiScreen.Opt> o = new ArrayList<>();
      o.add(new AltGuiScreen.Head("Colors"));
      o.add(new AltGuiScreen.Pick("Accent", ACCENT_MODES, () -> accentMode, v -> accentMode = v));
      o.add(new AltGuiScreen.Col("Accent color", () -> accent, v -> accent = v));
      o.add(new AltGuiScreen.Col("Backdrop", () -> backdrop, v -> backdrop = v));
      o.add(new AltGuiScreen.Col("Backdrop bottom", () -> backdrop2, v -> backdrop2 = v, () -> backdrop));
      o.add(new AltGuiScreen.Slide("Backdrop opacity", 0, 100, 1, "%", () -> backdropOpacity, v -> backdropOpacity = v));
      o.add(new AltGuiScreen.Slide("Edge shade", 0, 100, 1, "%", () -> edgeShade, v -> edgeShade = v));
      o.add(new AltGuiScreen.Slide("Center glow", 0, 100, 1, "%", () -> backGlow, v -> backGlow = v));
      o.add(new AltGuiScreen.Slide("Glow size", 40, 200, 5, "%", () -> backGlowSize, v -> backGlowSize = v));
      o.add(new AltGuiScreen.Col("Text", () -> textColor, v -> textColor = v));
      o.add(new AltGuiScreen.Col("Label color", () -> labelColor, v -> labelColor = v, OrbitLook::labels));
      o.add(new AltGuiScreen.Col("Icon color", () -> iconColor, v -> iconColor = v, OrbitLook::icons));
      o.add(new AltGuiScreen.Col("Description color", () -> descColor, v -> descColor = v, OrbitLook::desc));

      o.add(new AltGuiScreen.Head("Ring"));
      o.add(new AltGuiScreen.Pick("Ring style", RING_STYLES, () -> ringStyle, v -> ringStyle = v));
      o.add(new AltGuiScreen.Slide("Ring opacity", 0, 100, 1, "%", () -> ringOpacity, v -> ringOpacity = v));
      o.add(new AltGuiScreen.Slide("Ring spin", -30, 30, 1, "", () -> ringSpin, v -> ringSpin = v));
      o.add(new AltGuiScreen.Slide("Ring size", 70, 130, 1, "%", () -> ringSize, v -> ringSize = v));
      o.add(new AltGuiScreen.Slide("Ring thickness", 50, 300, 10, "%", () -> ringWidth, v -> ringWidth = v));

      o.add(new AltGuiScreen.Head("Tiles"));
      o.add(new AltGuiScreen.Pick("Tile shape", TILE_SHAPES, () -> tileShape, v -> tileShape = v));
      o.add(new AltGuiScreen.Col("Tile color", () -> tileColor, v -> tileColor = v));
      o.add(new AltGuiScreen.Slide("Accent tint", 0, 60, 1, "%", () -> tileTint, v -> tileTint = v));
      o.add(new AltGuiScreen.Slide("Tile size", 60, 160, 1, "%", () -> tileSize, v -> tileSize = v));
      o.add(new AltGuiScreen.Slide("Tile rim", 0, 100, 1, "%", () -> tileRim, v -> tileRim = v));
      o.add(new AltGuiScreen.Slide("Hover grow", 0, 40, 1, "%", () -> hoverGrow, v -> hoverGrow = v));
      o.add(new AltGuiScreen.Slide("Tile glow", 0, 100, 1, "%", () -> tileGlow, v -> tileGlow = v));
      o.add(new AltGuiScreen.Pick("Tile labels", LABEL_MODES, () -> labelMode, v -> labelMode = v));
      o.add(new AltGuiScreen.Slide("Label size", 40, 120, 1, "%", () -> labelSize, v -> labelSize = v));
      o.add(new AltGuiScreen.Pick("Open animation", OPEN_STYLES, () -> openStyle, v -> openStyle = v));

      o.add(new AltGuiScreen.Head("Hub"));
      o.add(new AltGuiScreen.Slide("Hub size", 60, 150, 1, "%", () -> hubSize, v -> hubSize = v));
      o.add(new AltGuiScreen.Col("Hub color", () -> hubColor, v -> hubColor = v, OrbitLook::hub));
      o.add(new AltGuiScreen.Txt("Hub text", 14, () -> hubText, v -> hubText = v));
      o.add(new AltGuiScreen.Tog("Logo in the hub", () -> showLogo, () -> showLogo = !showLogo));
      o.add(new AltGuiScreen.Tog("Hub rings", () -> hubRings, () -> hubRings = !hubRings));

      o.add(new AltGuiScreen.Head("Panel"));
      o.add(new AltGuiScreen.Pick("Panel side", PANEL_SIDES, () -> panelSide, v -> panelSide = v));
      o.add(new AltGuiScreen.Slide("Panel width", 24, 45, 1, "%", () -> panelWidth, v -> panelWidth = v));
      o.add(new AltGuiScreen.Col("Panel color", () -> panelColor, v -> panelColor = v));
      o.add(new AltGuiScreen.Slide("Panel opacity", 30, 100, 1, "%", () -> panelOpacity, v -> panelOpacity = v));
      o.add(new AltGuiScreen.Slide("Panel border", 0, 100, 1, "%", () -> panelBorder, v -> panelBorder = v));
      o.add(new AltGuiScreen.Slide("Panel roundness", 0, 20, 1, "px", () -> panelRadius, v -> panelRadius = v));
      o.add(new AltGuiScreen.Tog("Panel glow", () -> panelGlow, () -> panelGlow = !panelGlow));
      o.add(new AltGuiScreen.Slide("Panel sheen", 0, 40, 1, "%", () -> panelSheen, v -> panelSheen = v));
      o.add(new AltGuiScreen.Txt("Brand text", 20, () -> brandText, v -> brandText = v));
      o.add(new AltGuiScreen.Txt("Small text", 16, () -> subText, v -> subText = v));
      o.add(new AltGuiScreen.Tog("Module counts", () -> showCounts, () -> showCounts = !showCounts));

      o.add(new AltGuiScreen.Head("Module rows"));
      o.add(new AltGuiScreen.Col("Row color", () -> rowColor, v -> rowColor = v));
      o.add(new AltGuiScreen.Slide("Row opacity", 30, 100, 1, "%", () -> rowOpacity, v -> rowOpacity = v));
      o.add(new AltGuiScreen.Slide("Row height", 22, 40, 1, "px", () -> rowHeight, v -> rowHeight = v));
      o.add(new AltGuiScreen.Slide("Row gap", 0, 10, 1, "px", () -> rowGap, v -> rowGap = v));
      o.add(new AltGuiScreen.Slide("Row roundness", 0, 14, 1, "px", () -> rowRadius, v -> rowRadius = v));
      o.add(new AltGuiScreen.Tog("Descriptions", () -> rowDesc, () -> rowDesc = !rowDesc));
      o.add(new AltGuiScreen.Tog("Enabled bar", () -> enabledBar, () -> enabledBar = !enabledBar));
      o.add(new AltGuiScreen.Pick("Toggle style", TOGGLES, () -> toggleStyle, v -> toggleStyle = v));

      o.add(new AltGuiScreen.Head("Particles"));
      o.add(new AltGuiScreen.Pick("Particles", GuiParticles.KINDS, () -> particles, v -> particles = v));
      o.add(new AltGuiScreen.Slide("Particle amount", 0, GuiParticles.MAX, 2, "", () -> particleCount, v -> particleCount = v));
      o.add(new AltGuiScreen.Slide("Particle speed", 0, 300, 5, "%", () -> particleSpeed, v -> particleSpeed = v));
      o.add(new AltGuiScreen.Slide("Particle size", 30, 300, 5, "%", () -> particleSize, v -> particleSize = v));
      o.add(new AltGuiScreen.Col("Particle color", () -> particleColor, v -> particleColor = v, () -> GuiParticles.autoColor(particles, accent())));
      o.add(new AltGuiScreen.Slide("Particle opacity", 0, 100, 1, "%", () -> particleOpacity, v -> particleOpacity = v));
      o.add(new AltGuiScreen.Slide("Wind", -40, 40, 1, "", () -> wind, v -> wind = v));

      o.add(new AltGuiScreen.Head("Extras"));
      o.add(new AltGuiScreen.Tog("Search pill", () -> showSearchPill, () -> showSearchPill = !showSearchPill));
      o.add(new AltGuiScreen.Tog("Hints at the bottom", () -> showHint, () -> showHint = !showHint));

      o.add(new AltGuiScreen.Head("Motion and size"));
      o.add(new AltGuiScreen.Slide("Animation speed", 25, 300, 5, "%", () -> animSpeed, v -> animSpeed = v));
      o.add(new AltGuiScreen.Slide("UI scale", 60, 160, 5, "%", () -> uiScale, v -> uiScale = v));
      opts = o;
      return o;
   }

   /** The look editor's view of Orbit. */
   static LookEditor editor() {
      return new LookEditor() {
         @Override
         public String name() {
            return "Orbit";
         }

         @Override
         public int kind() {
            return 2;
         }

         @Override
         public List<AltGuiScreen.Opt> options() {
            return OrbitLook.options();
         }

         @Override
         public String[] presets() {
            return PRESETS;
         }

         @Override
         public void applyPreset(int i) {
            OrbitLook.applyPreset(i);
         }

         @Override
         public void reset() {
            OrbitLook.reset();
         }

         @Override
         public String code() {
            return exportCode();
         }

         @Override
         public boolean applyCode(String code) {
            return importCode(code);
         }

         @Override
         public void randomize() {
            OrbitLook.randomize();
         }
      };
   }
}
