package com.voidcyan.client.module;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.voidcyan.client.VoidCyanClient;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Player Shader fill styles: players drawn as a shell of crystals, galaxy, hex panels, lava... over their skin.
 * 3D maps the pattern onto the body (it moves with them); 2D keeps it still on screen while they move through it.
 * The shell is depth tested like any model, so walls hide it: a look, not an ESP.
 */
public final class PlayerShaderFill {
   public static final String[] STYLES = {"Glow", "Diamonds", "Galaxy", "Hex", "Lava", "Ice", "Void", "Holo", "Rainbow",
      "Liquid Glass", "Glass", "Frost Glass", "Plasma", "Circuit", "Aurora"};
   public static final String[] MODES = {"3D", "2D"};
   public static final int DIAMONDS = 1, GALAXY = 2, HEX = 3, LAVA = 4, ICE = 5, VOID = 6, HOLO = 7, RAINBOW = 8, LIQUID = 9, GLASS = 10, FROST = 11,
      PLASMA = 12, CIRCUIT = 13, AURORA = 14;
   /** 0 = Glow (outline only). */
   public static int style = 0;
   public static int mode = 0;
   /** Percent. */
   public static int patternSize = 100;
   public static int transparency = 10;
   public static boolean fade = true;
   public static boolean animated = true;
   /** The glow outline on top of a fill style. */
   public static boolean outline = true;
   /** Fill in the Color setting instead of each style's own colors. */
   public static boolean ownColor = false;

   /** Players whose render state this frame passed the shader's checks (in range, not invisible...). */
   private static final IntSet SHADED = new IntOpenHashSet();
   /** Set during the world's main pass, so player previews in menus (inventory, wardrobe) stay plain. */
   private static boolean inWorld;

   private static final Identifier[] NATURAL = new Identifier[STYLES.length];
   private static final Identifier[] GRAY = new Identifier[STYLES.length];
   private static final int SIZE = 128;
   private static final Vector3f P = new Vector3f();

   private PlayerShaderFill() {
   }

   /** Called at the start and end of the world's main render pass. */
   public static void setInWorld(boolean on) {
      inWorld = on;
   }

   /** True while the world's main pass is drawn (a real camera point, not a GUI preview). */
   public static boolean inWorld() {
      return inWorld;
   }

   public static boolean fills() {
      return style > 0 && style < STYLES.length;
   }

   /** Whether this player gets the outline on top (Glow is only the outline). */
   public static boolean wantsOutline() {
      return !fills() || outline;
   }

   public static void mark(int id, boolean on) {
      if (on) {
         if (SHADED.size() > 512) SHADED.clear();
         SHADED.add(id);
      } else {
         SHADED.remove(id);
      }
   }

   /** Draws the patterned shell around the posed model. */
   public static final class Feature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
      public Feature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
         super(context);
      }

      @Override
      public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
         // The Hologram and Liquid Glass player auras are this same shell, on whoever wears them
         com.voidcyan.client.cosmetic.Loadout l = state.invisible ? null : com.voidcyan.client.cosmetic.CosmeticSync.loadoutForId(state.id);
         if (l != null && (l.force == com.voidcyan.client.cosmetic.ForceAura.HOLOGRAM || l.force == com.voidcyan.client.cosmetic.ForceAura.LIQUID_GLASS)) {
            float a = 1.0F - MathHelper.clamp(com.voidcyan.client.cosmetic.Cosmetics.forceTransparency, 0, 95) / 100.0F;
            draw(matrices, queue, this.getContextModel(), l.force == com.voidcyan.client.cosmetic.ForceAura.HOLOGRAM ? HOLO : LIQUID,
               com.voidcyan.client.cosmetic.Cosmetics.forceCosmeticColor, a, false);
            return;
         }
         if (!VoidCyanClient.isPlayerShaderEnabled || !inWorld || state.invisible || !SHADED.contains(state.id)) return;
         if (fills()) draw(matrices, queue, this.getContextModel(), style, ownColor, (100 - MathHelper.clamp(transparency, 0, 90)) / 100.0F, fade);
         if (wantsOutline()) drawOutline(matrices, queue, this.getContextModel(), state);
      }
   }

   private static Identifier white;

   private static boolean has(net.minecraft.item.ItemStack stack) {
      return stack != null && !stack.isEmpty();
   }

   /**
    * The outline: each body part's box grown just past the skin (and any armor) and drawn inside out, so only its back
    * faces show, as a rim around the model. Depth tested and written like the model itself, so walls hide it (the old
    * vanilla glow outline showed through blocks). Sized from the camera distance so the line stays a couple of pixels wide.
    */
   public static void drawOutline(MatrixStack matrices, OrderedRenderCommandQueue queue, PlayerEntityModel model, PlayerEntityRenderState state) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (white == null) {
         int[] px = new int[SIZE * SIZE];
         java.util.Arrays.fill(px, 0xFFFFFFFF);
         white = register("player_shader/white", px);
      }
      int rgb = ShaderFx.playerOutline() & 0xFFFFFF;
      boolean helmet = has(state.equippedHeadStack), chest = has(state.equippedChestStack), legs = has(state.equippedLegsStack), boots = has(state.equippedFeetStack);
      Matrix4f top = matrices.peek().getPositionMatrix();
      float dist = Math.max(0.5F, (float)Math.sqrt(top.m30() * top.m30() + top.m31() * top.m31() + top.m32() * top.m32()));
      double fov = Math.toRadians(MathHelper.clamp(mc.options.getFov().getValue(), 30, 110));
      int sh = Math.max(240, mc.getWindow().getFramebufferHeight());
      // One screen pixel at this distance, in model units (1/16 block)
      float pixel = 2.0F * (float)Math.tan(fov / 2.0) * dist / sh * 16.0F;
      float line = MathHelper.clamp(pixel * 2.0F, 0.16F, 3.0F);
      float glow = MathHelper.clamp(pixel * 4.5F, 0.4F, 6.0F);
      ModelPart root = model.getRootPart();
      ModelPart[] parts = {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
      float[] base = new float[6];
      base[0] = helmet ? 1.08F : 0.6F;
      base[1] = chest ? 1.08F : legs ? 0.58F : 0.3F;
      base[2] = base[3] = chest ? 1.08F : 0.3F;
      base[4] = base[5] = boots ? 1.08F : legs ? 0.58F : 0.3F;
      queue.submitCustom(matrices, RenderLayers.itemEntityTranslucentCull(white), (entry, vc) -> hull(entry, root, parts, base, glow, 0x48000000 | rgb, vc));
      queue.submitCustom(matrices, RenderLayers.entitySolid(white), (entry, vc) -> hull(entry, root, parts, base, line, 0xFF000000 | rgb, vc));
   }

   /** The grown boxes with their quads wound backwards, so culling keeps only the far sides. */
   private static void hull(MatrixStack.Entry entry, ModelPart root, ModelPart[] parts, float[] base, float extra, int argb, VertexConsumer vc) {
      MatrixStack ms = new MatrixStack();
      ms.peek().getPositionMatrix().set(entry.getPositionMatrix());
      ms.peek().getNormalMatrix().set(entry.getNormalMatrix());
      ms.push();
      root.applyTransform(ms);
      for (int i = 0; i < parts.length; i++) {
         ModelPart part = parts[i];
         if (!part.visible || part.hidden) continue;
         float grow = base[i] + extra;
         part.forEachCuboid(ms, (e, path, index, cuboid) -> {
            if (!path.isEmpty()) return;
            float cx = (cuboid.minX + cuboid.maxX) * 0.5F, cy = (cuboid.minY + cuboid.maxY) * 0.5F, cz = (cuboid.minZ + cuboid.maxZ) * 0.5F;
            for (ModelPart.Quad side : cuboid.sides) {
               ModelPart.Vertex[] vs = side.vertices();
               for (int j = vs.length - 1; j >= 0; j--) {
                  ModelPart.Vertex v = vs[j];
                  float x = (v.x() + (v.x() < cx ? -grow : grow)) / 16.0F;
                  float y = (v.y() + (v.y() < cy ? -grow : grow)) / 16.0F;
                  float z = (v.z() + (v.z() < cz ? -grow : grow)) / 16.0F;
                  // Lit as if facing up, so the rim is one even color all the way round
                  vc.vertex(e, x, y, z).color(argb).texture(0.5F, 0.5F).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(e, 0.0F, -1.0F, 0.0F);
               }
            }
         });
      }
      ms.pop();
   }

   /** The shell in any fill style (also the Hologram and Liquid Glass player auras). */
   public static void draw(MatrixStack matrices, OrderedRenderCommandQueue queue, PlayerEntityModel model, int s, boolean useOwn, float alphaIn, boolean fadeIn) {
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean fade = fadeIn;
      boolean own = useOwn && s != RAINBOW;
      Identifier tex = texture(s, own);
      int rgb = own ? ShaderFx.playerOutline() & 0xFFFFFF : 0xFFFFFF;
      float alpha = alphaIn;
      float time = (float)(System.currentTimeMillis() % 3_600_000L / 1000.0);
      boolean flat = mode == 1;
      float k = (flat ? 2.2F : 4.0F) * 100.0F / MathHelper.clamp(patternSize, 50, 200);
      float su = animated ? time * scrollU(s) : 0.0F, sv = animated ? time * scrollV(s) : 0.0F;
      // A band of light running up the body (crystal styles)
      boolean shine = animated && (s == DIAMONDS || s == ICE || s == HEX || s == VOID || s == GLASS || s == FROST || s == LIQUID);
      float shineAt = (time * 0.45F) % 1.8F - 0.4F;

      // Camera basis, for the on-screen (2D) mapping
      Camera cam = mc.gameRenderer.getCamera();
      float yaw = cam.getYaw() * MathHelper.RADIANS_PER_DEGREE, pitch = cam.getPitch() * MathHelper.RADIANS_PER_DEGREE;
      float fx = -MathHelper.sin(yaw) * MathHelper.cos(pitch), fy = -MathHelper.sin(pitch), fz = MathHelper.cos(yaw) * MathHelper.cos(pitch);
      float rx = -MathHelper.cos(yaw), rz = -MathHelper.sin(yaw);
      float ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;

      ModelPart root = model.getRootPart();
      ModelPart[] parts = {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
      queue.submitCustom(matrices, RenderLayers.entityTranslucent(tex), (entry, vc) -> {
         // Height range first, for the fade toward the feet and the shine
         float[] range = {Float.MAX_VALUE, -Float.MAX_VALUE};
         each(entry, root, parts, (e, cuboid, head) -> {
            Matrix4f m = e.getPositionMatrix();
            for (ModelPart.Quad side : cuboid.sides) {
               for (ModelPart.Vertex v : side.vertices()) {
                  float y = m.transformPosition(v.worldX(), v.worldY(), v.worldZ(), P).y;
                  range[0] = Math.min(range[0], y);
                  range[1] = Math.max(range[1], y);
               }
            }
         });
         float span = Math.max(1.0E-4F, range[1] - range[0]);
         each(entry, root, parts, (e, cuboid, head) -> {
            Matrix4f m = e.getPositionMatrix();
            // Just outside the skin's outer layer (and inside armor), so neither one pokes through
            float grow = head ? 0.62F : 0.36F;
            float cx = (cuboid.minX + cuboid.maxX) * 0.5F, cy = (cuboid.minY + cuboid.maxY) * 0.5F, cz = (cuboid.minZ + cuboid.maxZ) * 0.5F;
            for (ModelPart.Quad side : cuboid.sides) {
               Vector3fc n = side.direction();
               for (ModelPart.Vertex v : side.vertices()) {
                  float x = (v.x() + (v.x() < cx ? -grow : grow)) / 16.0F;
                  float y = (v.y() + (v.y() < cy ? -grow : grow)) / 16.0F;
                  float z = (v.z() + (v.z() < cz ? -grow : grow)) / 16.0F;
                  m.transformPosition(x, y, z, P);
                  float t = (P.y - range[0]) / span;
                  float u, w;
                  if (flat) {
                     float depth = Math.max(0.05F, P.x * fx + P.y * fy + P.z * fz);
                     u = (P.x * rx + P.z * rz) / depth * k;
                     w = -(P.x * ux + P.y * uy + P.z * uz) / depth * k;
                  } else {
                     u = v.u() * k;
                     w = v.v() * k;
                  }
                  float a = alpha;
                  if (fade) a *= (float)Math.pow(MathHelper.clamp(t / 0.4F, 0.0F, 1.0F), 1.2);
                  float bright = 1.0F;
                  if (shine) {
                     float d = t - shineAt;
                     bright = 0.86F + 0.14F * (float)Math.exp(-d * d / 0.008F);
                  }
                  int c = (int)((rgb >> 16 & 255) * bright) << 16 | (int)((rgb >> 8 & 255) * bright) << 8 | (int)((rgb & 255) * bright);
                  vc.vertex(e, x, y, z).color((int)(a * 255.0F) << 24 | c).texture(u + su, w + sv).overlay(OverlayTexture.DEFAULT_UV)
                     .light(0xF000F0).normal(e, n.x(), n.y(), n.z());
               }
            }
         });
      });
   }

   private interface CuboidVisitor {
      void visit(MatrixStack.Entry entry, ModelPart.Cuboid cuboid, boolean head);
   }

   /** The six body parts' own boxes (not the hat / jacket / sleeve layers, the shell covers those). */
   private static void each(MatrixStack.Entry entry, ModelPart root, ModelPart[] parts, CuboidVisitor visitor) {
      MatrixStack ms = new MatrixStack();
      ms.peek().getPositionMatrix().set(entry.getPositionMatrix());
      ms.peek().getNormalMatrix().set(entry.getNormalMatrix());
      ms.push();
      root.applyTransform(ms);
      for (int i = 0; i < parts.length; i++) {
         ModelPart part = parts[i];
         if (!part.visible || part.hidden) continue;
         boolean head = i == 0;
         part.forEachCuboid(ms, (e, path, index, cuboid) -> {
            if (path.isEmpty()) visitor.visit(e, cuboid, head);
         });
      }
      ms.pop();
   }

   static float scrollU(int s) {
      return switch (s) {
         case GALAXY -> 0.025F;
         case LAVA -> 0.03F;
         case VOID -> 0.04F;
         case RAINBOW -> 0.3F;
         case LIQUID -> 0.02F;
         case PLASMA -> 0.05F;
         case AURORA -> 0.03F;
         default -> 0.0F;
      };
   }

   static float scrollV(int s) {
      return switch (s) {
         case LAVA -> -0.05F;
         case VOID -> 0.02F;
         case HOLO -> -0.18F;
         case LIQUID -> -0.035F;
         case PLASMA -> 0.03F;
         case CIRCUIT -> -0.04F;
         default -> 0.0F;
      };
   }

   // ---------------- textures ----------------

   private static final class Repeating extends NativeImageBackedTexture {
      Repeating(NativeImage image) {
         super(() -> "voidcyan_player_shader", image);
         this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
      }
   }

   /** The style's pattern: its own colors, or a gray version for tinting with your color. */
   public static Identifier texture(int s, boolean gray) {
      if (NATURAL[s] == null) {
         int[] px = paint(s);
         NATURAL[s] = register("player_shader/" + STYLES[s].toLowerCase().replace(' ', '_'), px);
         // Gray: brightness only, stretched so the brightest part is white
         int max = 1;
         int[] g = new int[px.length];
         for (int c : px) max = Math.max(max, lum(c));
         for (int i = 0; i < px.length; i++) {
            int l = Math.min(255, lum(px[i]) * 255 / max);
            g[i] = px[i] & 0xFF000000 | l << 16 | l << 8 | l;
         }
         GRAY[s] = register("player_shader/" + STYLES[s].toLowerCase().replace(' ', '_') + "_gray", g);
      }
      return gray ? GRAY[s] : NATURAL[s];
   }

   private static int lum(int c) {
      return ((c >> 16 & 255) * 30 + (c >> 8 & 255) * 59 + (c & 255) * 11) / 100;
   }

   private static Identifier register(String name, int[] px) {
      NativeImage img = new NativeImage(SIZE, SIZE, true);
      for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) img.setColorArgb(x, y, px[y * SIZE + x]);
      Identifier id = Identifier.of("voidcyan", name);
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, new Repeating(img));
      return id;
   }

   private static int[] paint(int s) {
      int[] px = new int[SIZE * SIZE];
      for (int y = 0; y < SIZE; y++) {
         for (int x = 0; x < SIZE; x++) {
            px[y * SIZE + x] = switch (s) {
               case DIAMONDS -> diamonds(x, y);
               case GALAXY -> galaxy(x, y);
               case HEX -> hex(x, y);
               case LAVA -> lava(x, y);
               case ICE -> ice(x, y);
               case VOID -> voidPx(x, y);
               case HOLO -> holo(x, y);
               case LIQUID -> liquidGlass(x, y);
               case GLASS -> glass(x, y);
               case FROST -> frost(x, y);
               case PLASMA -> plasma(x, y);
               case CIRCUIT -> circuit(x, y);
               case AURORA -> aurora(x, y);
               default -> rainbow(x, y);
            };
         }
      }
      return px;
   }

   /** Gold crystal facets: each cell lit from its own angle, thin seams with a bright bevel, a few glints. */
   private static int diamonds(int x, int y) {
      Cell c = voronoi(x, y, 10, 11);
      float ang = hash(c.id, 3, 11) * MathHelper.TAU;
      float shade = 0.5F + 0.5F * ((c.dx * MathHelper.cos(ang) + c.dy * MathHelper.sin(ang)) / (SIZE / 10.0F));
      shade = MathHelper.clamp(shade * 0.75F + hash(c.id, 5, 11) * 0.35F, 0.0F, 1.0F);
      int col = mix(0xE9B43A, 0xFFF4B8, shade);
      if (c.edge < 0.8F) col = mix(0xB07C1E, col, c.edge / 0.8F * 0.5F);
      else if (c.edge < 2.2F) col = mix(0xFFFFF2, col, (c.edge - 0.8F) / 1.4F);
      if (glint(x, y, 11)) col = 0xFFFFFF;
      return 0xFF000000 | col;
   }

   /** Deep space: purple and blue clouds and stars. */
   private static int galaxy(int x, int y) {
      float a = fbm(x, y, 21), b = fbm(x + 40, y + 70, 22);
      int col = mix(0x070316, 0x5A22B8, smooth(0.42F, 0.85F, a));
      col = mix(col, 0x1E5CFF, smooth(0.5F, 0.9F, b) * 0.7F);
      col = mix(col, 0xFF6AD5, smooth(0.72F, 0.95F, a * b * 1.6F) * 0.5F);
      float st = hash(x, y, 23);
      if (st > 0.992F) col = mix(col, 0xFFFFFF, 0.6F + 0.4F * hash(x, y, 24));
      else if (st > 0.985F) col = mix(col, 0xBFD8FF, 0.45F);
      return 0xFF000000 | col;
   }

   /** Tech shield: dark panels that brighten toward glowing edges. */
   private static int hex(int x, int y) {
      float px = (x + 0.5F) / SIZE * 9.0F, py = (y + 0.5F) / SIZE * 6.0F * 1.7320508F;
      float ax = mod(px, 1.0F) - 0.5F, ay = mod(py, 1.7320508F) - 0.8660254F;
      float bx = mod(px - 0.5F, 1.0F) - 0.5F, by = mod(py - 0.8660254F, 1.7320508F) - 0.8660254F;
      boolean useA = ax * ax + ay * ay < bx * bx + by * by;
      float gx = Math.abs(useA ? ax : bx), gy = Math.abs(useA ? ay : by);
      float d = Math.max(gx * 0.5F + gy * 0.8660254F, gx);
      float edge = 0.5F - d;
      int col = mix(0x0C3C4A, 0x22A6BC, smooth(0.25F, 0.04F, edge));
      if (edge < 0.05F) col = mix(0xEFFFFF, 0x7FF6FF, edge / 0.05F);
      return 0xFF000000 | col;
   }

   /** Dark rock split by glowing cracks, hotter in the middle of each crack. */
   private static int lava(int x, int y) {
      Cell c = voronoi(x, y, 8, 31);
      float n = fbm(x, y, 32);
      int col = mix(0x1C0905, 0x40150A, n);
      float heat = smooth(5.0F, 0.0F, c.edge);
      col = mix(col, 0xC02A05, heat * 0.6F);
      if (c.edge < 2.0F) col = mix(0xFFE27A, 0xFF5A0A, c.edge / 2.0F);
      return 0xFF000000 | col;
   }

   /** Frosted pale blue with white cracks and sparkles. */
   private static int ice(int x, int y) {
      Cell c = voronoi(x, y, 7, 41);
      float n = fbm(x, y, 42);
      int col = mix(0x3E9BE0, 0xBDE9FF, 0.25F + 0.75F * n);
      col = mix(col, 0x1F6FC0, smooth(3.5F, 0.0F, c.edge) * 0.55F);
      if (c.edge < 0.9F) col = 0xF4FCFF;
      if (glint(x, y, 43)) col = 0xFFFFFF;
      return 0xFF000000 | col;
   }

   /** Near-black with violet swirls and thin glowing seams. */
   private static int voidPx(int x, int y) {
      Cell c = voronoi(x, y, 8, 51);
      float n = fbm(x, y, 52);
      int col = mix(0x07020E, 0x4A1488, smooth(0.5F, 0.9F, n));
      if (c.edge < 1.6F) col = mix(0xD9A0FF, 0x9A3CFF, c.edge / 1.6F);
      else col = mix(col, 0x5A1A9A, smooth(4.0F, 1.6F, c.edge) * 0.6F);
      return 0xFF000000 | col;
   }

   /** Hologram: bright scanlines over a see-through glow, with a few brighter bands. */
   private static int holo(int x, int y) {
      float line = (y % 4) < 2 ? 1.0F : 0.35F;
      float band = smooth(0.55F, 1.0F, valueNoise(0, y, 8, 61));
      int col = mix(0x18C8F0, 0xD8FFFF, Math.max(band, line > 0.5F ? 0.35F : 0.0F));
      int a = (int)(255.0F * MathHelper.clamp(0.5F * line + 0.35F * band + 0.15F + 0.1F * hash(x / 8, y, 62), 0.0F, 1.0F));
      return a << 24 | col;
   }

   /** Liquid glass: a clear bluish body with bright flowing caustic lines and soft highlights. */
   private static int liquidGlass(int x, int y) {
      float n = fbm(x, y, 71);
      float caustic = smooth(0.8F, 1.0F, 1.0F - Math.abs(2.0F * n - 1.0F));
      float blob = smooth(0.58F, 0.95F, fbm(x + 50, y + 20, 73));
      int col = mix(0xB4DCF6, 0xFFFFFF, Math.max(caustic, blob * 0.8F));
      int a = (int)(255.0F * MathHelper.clamp(0.5F + 0.45F * caustic + 0.25F * blob, 0.0F, 0.97F));
      return a << 24 | col;
   }

   /** Glass: almost clear, with white reflection streaks running diagonally. */
   private static int glass(int x, int y) {
      float d = mod((x + y) / (float)SIZE * 3.0F, 1.0F);
      float wide = smooth(0.0F, 0.05F, d) * smooth(0.24F, 0.14F, d);
      float thin = smooth(0.5F, 0.52F, d) * smooth(0.57F, 0.55F, d);
      float streak = Math.max(wide, thin * 0.7F);
      int col = mix(0xCBE6F4, 0xFFFFFF, streak);
      int a = (int)(255.0F * MathHelper.clamp(0.13F + 0.55F * streak, 0.0F, 1.0F));
      return a << 24 | col;
   }

   /** Frosted glass: milky white-blue grain with ice veins and sparkles. */
   private static int frost(int x, int y) {
      Cell c = voronoi(x, y, 9, 81);
      float n = fbm(x, y, 82), grain = hash(x, y, 83);
      int col = mix(0xCFE6F5, 0xFFFFFF, 0.45F * n + 0.3F * grain);
      float a = 0.6F + 0.2F * n;
      if (c.edge < 1.0F) {
         col = 0xFFFFFF;
         a = 0.95F;
      } else {
         a += smooth(3.5F, 1.0F, c.edge) * 0.2F;
      }
      if (glint(x, y, 84)) {
         col = 0xFFFFFF;
         a = 1.0F;
      }
      return (int)(255.0F * MathHelper.clamp(a, 0.0F, 1.0F)) << 24 | col;
   }

   /** Plasma: dark violet with pink and white electric filaments. */
   private static int plasma(int x, int y) {
      float a = fbm(x, y, 91), b = fbm(x + 64, y + 32, 93);
      float ridge = 1.0F - Math.abs(2.0F * a - 1.0F);
      int col = mix(0x1A0638, 0x8A2CFF, smooth(0.3F, 0.8F, b));
      col = mix(col, 0xFF4ADE, smooth(0.78F, 0.95F, ridge));
      col = mix(col, 0xFFFFFF, smooth(0.95F, 1.0F, ridge) * 0.85F);
      return 0xFF000000 | col;
   }

   /** Circuit board: dark green with glowing traces and solder points. */
   private static int circuit(int x, int y) {
      int cell = 16, cx = x / cell, cy = y / cell, gx = x % cell, gy = y % cell;
      boolean h = hash(cx, cy, 101) > 0.35F, v = hash(cx, cy, 102) > 0.45F;
      int dh = Math.abs(gy - 8), dv = Math.abs(gx - 8);
      int col = mix(0x03120A, 0x0A2A18, hash(cx, cy, 103));
      int dist = Math.min(h ? dh : 99, v ? dv : 99);
      if (dist == 0) col = 0x2CFF8A;
      else if (dist == 1) col = 0x128A4C;
      else if (dist == 2) col = mix(col, 0x128A4C, 0.35F);
      if ((h || v) && dh <= 1 && dv <= 1) col = 0xD8FFE8;
      return 0xFF000000 | col;
   }

   /** Aurora: green and violet curtains of light over a night sky. */
   private static int aurora(int x, int y) {
      float w = valueNoise(x, 0, 6, 111), w2 = fbm(x, y, 112);
      int col = mix(0x04121E, 0x22F0A0, smooth(0.35F, 0.85F, w * 0.7F + w2 * 0.3F));
      col = mix(col, 0x8A5CFF, smooth(0.55F, 0.95F, w2) * 0.6F);
      if (hash(x, y, 114) > 0.994F) col = mix(col, 0xFFFFFF, 0.7F);
      return 0xFF000000 | col;
   }

   private static int rainbow(int x, int y) {
      float hue = ((x + y * 0.5F) / SIZE) % 1.0F;
      return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.62F, 1.0F) & 0xFFFFFF;
   }

   // ---- pattern helpers (all wrap at SIZE, so the textures tile) ----

   private static final class Cell {
      int id;
      float dx, dy;
      /** Distance to the nearest border with another cell, in pixels. */
      float edge;
   }

   private static Cell voronoi(int x, int y, int grid, int seed) {
      float cs = (float)SIZE / grid;
      float px = x + 0.5F, py = y + 0.5F;
      int gx = (int)(px / cs), gy = (int)(py / cs);
      float d1 = Float.MAX_VALUE, d2 = Float.MAX_VALUE;
      Cell c = new Cell();
      for (int oy = -1; oy <= 1; oy++) {
         for (int ox = -1; ox <= 1; ox++) {
            int cx = gx + ox, cy = gy + oy;
            int wx = Math.floorMod(cx, grid), wy = Math.floorMod(cy, grid);
            int id = wx + wy * grid;
            float sx = (cx + 0.15F + 0.7F * hash(id, 1, seed)) * cs, sy = (cy + 0.15F + 0.7F * hash(id, 2, seed)) * cs;
            float dx = px - sx, dy = py - sy;
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            if (d < d1) {
               d2 = d1;
               d1 = d;
               c.id = id;
               c.dx = dx;
               c.dy = dy;
            } else if (d < d2) {
               d2 = d;
            }
         }
      }
      c.edge = (d2 - d1) * 0.5F;
      return c;
   }

   private static boolean glint(int x, int y, int seed) {
      // A small plus-shaped sparkle on a few spots
      for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         int gx = Math.floorMod(x + o[0], SIZE), gy = Math.floorMod(y + o[1], SIZE);
         if (hash(gx, gy, seed) > 0.9985F) return true;
      }
      return false;
   }

   private static float hash(int a, int b, int seed) {
      int h = a * 374761393 + b * 668265263 + seed * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / (float)0x1000000;
   }

   private static float valueNoise(int x, int y, int cells, int seed) {
      float cs = (float)SIZE / cells;
      float fx = x / cs, fy = y / cs;
      int x0 = (int)Math.floor(fx), y0 = (int)Math.floor(fy);
      float tx = fx - x0, ty = fy - y0;
      tx = tx * tx * (3.0F - 2.0F * tx);
      ty = ty * ty * (3.0F - 2.0F * ty);
      float a = hash(Math.floorMod(x0, cells), Math.floorMod(y0, cells), seed), b = hash(Math.floorMod(x0 + 1, cells), Math.floorMod(y0, cells), seed);
      float c = hash(Math.floorMod(x0, cells), Math.floorMod(y0 + 1, cells), seed), d = hash(Math.floorMod(x0 + 1, cells), Math.floorMod(y0 + 1, cells), seed);
      return MathHelper.lerp(ty, MathHelper.lerp(tx, a, b), MathHelper.lerp(tx, c, d));
   }

   private static float fbm(int x, int y, int seed) {
      int wx = Math.floorMod(x, SIZE), wy = Math.floorMod(y, SIZE);
      return valueNoise(wx, wy, 4, seed) * 0.5F + valueNoise(wx, wy, 8, seed + 1) * 0.3F + valueNoise(wx, wy, 16, seed + 2) * 0.2F;
   }

   private static float mod(float a, float b) {
      return a - b * (float)Math.floor(a / b);
   }

   private static float smooth(float a, float b, float x) {
      float t = MathHelper.clamp((x - a) / (b - a), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static int mix(int a, int b, float t) {
      t = MathHelper.clamp(t, 0.0F, 1.0F);
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   // ---------------- config ----------------

   public static void load(Properties p) {
      com.voidcyan.client.screen.StyleFields.load(PlayerShaderFill.class, "pshader.", p);
      style = MathHelper.clamp(style, 0, STYLES.length - 1);
      mode = MathHelper.clamp(mode, 0, MODES.length - 1);
      patternSize = MathHelper.clamp(patternSize, 50, 200);
      transparency = MathHelper.clamp(transparency, 0, 90);
   }

   public static void save(Properties p) {
      com.voidcyan.client.screen.StyleFields.save(PlayerShaderFill.class, "pshader.", p);
   }
}
