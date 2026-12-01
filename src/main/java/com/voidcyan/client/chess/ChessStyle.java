package com.voidcyan.client.chess;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.Sprite;

/**
 * Board looks: smooth color boards (Void, Classic) and boards made of Minecraft blocks (Wood: birch and dark oak
 * planks; Quartz: quartz and polished blackstone; Ocean: prismarine; Desert: sandstone and terracotta). Plus the
 * bots' pixel faces (a pebble, a creeper, a villager, an enderman and a wither).
 */
public final class ChessStyle {
   public static final String[] THEMES = {"Void", "Classic", "Wood", "Quartz", "Ocean", "Desert"};
   public static int theme = 0;
   private static final int[][] FLAT = {{0xB9CBE2, 0x4E6690}, {0xEEEED2, 0x769656}};
   private static final Block[][] BLOCKS = {{Blocks.BIRCH_PLANKS, Blocks.DARK_OAK_PLANKS}, {Blocks.QUARTZ_BLOCK, Blocks.POLISHED_BLACKSTONE},
      {Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE}, {Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA}};
   private static final int[] FRAMES = {0x101624, 0x23301C, 0x2E1D10, 0x1C1C22, 0x0F2A2A, 0x4A2E1A};

   private ChessStyle() {
   }

   public static int frame() {
      return FRAMES[theme];
   }

   /** Light and dark square colors in this theme (for flat themes; an average guess for block ones). */
   public static int squareColor(boolean light) {
      return switch (theme) {
         case 0, 1 -> FLAT[theme][light ? 0 : 1];
         case 2 -> light ? 0xD7C185 : 0x4A3220;
         case 3 -> light ? 0xEDE6DF : 0x2E2B33;
         case 4 -> light ? 0x6FB8A5 : 0x335B4C;
         default -> light ? 0xE0D5A8 : 0x985E43;
      };
   }

   public static void square(DrawContext c, boolean light, int x, int y, int size) {
      if (theme < 2) {
         int col = FLAT[theme][light ? 0 : 1];
         // A soft top-to-bottom shade on each square
         int top = 0xFF000000 | shade(col, 1.06F), bottom = 0xFF000000 | shade(col, 0.93F);
         c.fillGradient(x, y, x + size, y + size, top, bottom);
         return;
      }
      Block b = BLOCKS[theme - 2][light ? 0 : 1];
      Sprite s = MinecraftClient.getInstance().getBakedModelManager().getBlockModels().getModelParticleSprite(b.getDefaultState());
      c.drawSpriteStretched(RenderPipelines.GUI_TEXTURED, s, x, y, size, size);
      if (!light) c.fill(x, y, x + size, y + size, 0x22000000);
   }

   public static int shade(int rgb, float k) {
      int r = Math.min(255, (int)((rgb >> 16 & 255) * k)), g = Math.min(255, (int)((rgb >> 8 & 255) * k)), b = Math.min(255, (int)((rgb & 255) * k));
      return r << 16 | g << 8 | b;
   }

   // ---- bot faces (8x8) ----

   private static final String[][] FACES = {
      {"aabaabaa", "abaabaab", "awwaawwa", "akwaakwa", "abaabaab", "aabkkbaa", "abaabaab", "aabaabaa"},
      {"gGgggGgg", "ggGgggGg", "gkkggkkg", "gkkggkkg", "gggkkggg", "ggkkkkgg", "ggkkkkgg", "ggkggkgg"},
      {"ssssssss", "suuuuuus", "swgnngws", "sssnnsss", "sssnnsss", "ssmnnmss", "ssssssss", "ssssssss"},
      {"bbbbbbbb", "bbbbbbbb", "bbbbbbbb", "bbbbbbbb", "pPpbbpPp", "bbbbbbbb", "bbbbbbbb", "bbbbbbbb"},
      {"dDddddDd", "dddddddd", "deeddeed", "deeddeed", "dddddddd", "ddkkkkdd", "dkdkdkdd", "dddddddd"}
   };

   private static int faceColor(char ch) {
      return switch (ch) {
         case 'a' -> 0x8C8C8C;
         case 'b' -> 0x6A6A6A;
         case 'w' -> 0xF2F2F2;
         case 'k' -> 0x111111;
         case 'g' -> 0x5DB33A;
         case 'G' -> 0x3E8A26;
         case 's' -> 0xBD8B72;
         case 'u' -> 0x3A2416;
         case 'n' -> 0xA06A50;
         case 'm' -> 0x5A3A2A;
         case 'p' -> 0xE079FA;
         case 'P' -> 0xCC00FA;
         case 'd' -> 0x2C2C2C;
         case 'D' -> 0x3C3C3C;
         case 'e' -> 0x9AF0FF;
         default -> 0x161616;
      };
   }

   /** Bot `level`'s face at (x, y), `size` px square (Enderman's background is its own black). */
   public static void face(DrawContext c, int level, int x, int y, int size) {
      String[] f = FACES[Math.max(0, Math.min(FACES.length - 1, level))];
      for (int r = 0; r < 8; r++) {
         for (int col = 0; col < 8; col++) {
            char ch = f[r].charAt(col);
            int rgb = level == 3 && ch == 'b' ? 0x161616 : faceColor(ch);
            int x0 = x + col * size / 8, x1 = x + (col + 1) * size / 8, y0 = y + r * size / 8, y1 = y + (r + 1) * size / 8;
            c.fill(x0, y0, x1, y1, 0xFF000000 | rgb);
         }
      }
   }

   /** A round letter avatar for a player we don't have a skin for. */
   public static int avatarColor(String name) {
      int h = name.toLowerCase().hashCode();
      float hue = (h & 0xFFFF) / 65535.0F;
      return java.awt.Color.HSBtoRGB(hue, 0.55F, 0.85F) & 0xFFFFFF;
   }
}
