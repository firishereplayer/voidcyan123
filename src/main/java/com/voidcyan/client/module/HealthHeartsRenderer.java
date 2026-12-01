package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Health Indicators (hearts mode): the vanilla HUD hearts over players and mobs. Each heart is the game's own
 * container sprite with the full / half / golden / poisoned / withered / frozen heart on top (so resource packs
 * apply), laid out like the HUD: 8px apart, rows stacking upward, blinking when hit and shaking at low health.
 */
public class HealthHeartsRenderer {
   private static final Identifier OLD_FULL = Identifier.of("voidcyan", "textures/gui/heart_full.png");
   private static final Identifier OLD_HALF = Identifier.of("voidcyan", "textures/gui/heart_half.png");
   private static final Identifier OLD_EMPTY = Identifier.of("voidcyan", "textures/gui/heart_empty.png");
   private static final Identifier OLD_GOLD_FULL = Identifier.of("voidcyan", "textures/gui/heart_gold_full.png");
   private static final Identifier OLD_GOLD_HALF = Identifier.of("voidcyan", "textures/gui/heart_gold_half.png");

   /** One heart = 9 HUD pixels; this is the world size of one pixel. */
   private static final float PX = 0.15F / 9.0F;
   private static final Map<String, Identifier> COMPOSED = new HashMap<>();

   public static void renderAll3D(WorldRenderContext ctx) {
      if (VoidCyanClient.isHealthIndicatorsEnabled) {
         if (VoidCyanClient.healthIndicatorsMode == 1) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && client.world != null) {
               Camera camera = client.gameRenderer.getCamera();
               if (camera != null) {
                  Vec3d cameraPos = camera.getCameraPos();
                  Quaternionf cameraRotation = camera.getRotation();
                  MatrixStack matrices = ctx.matrices();
                  VertexConsumerProvider consumers = ctx.consumers();
                  if (matrices != null && consumers != null) {
                     double maxDistSq = VoidCyanClient.healthIndicatorsRange * VoidCyanClient.healthIndicatorsRange;
                     boolean hardcore = client.world.getLevelProperties().isHardcore();

                     for (Entity entity : client.world.getEntities()) {
                        if (entity instanceof LivingEntity living
                           && !VoidCyanClient.isBotOrFloatingText(entity)
                           && (living != client.player || !client.options.getPerspective().isFirstPerson())) {
                           double dx = living.getX() - cameraPos.x;
                           double dy = living.getY() - cameraPos.y;
                           double dz = living.getZ() - cameraPos.z;
                           if (!(dx * dx + dy * dy + dz * dz > maxDistSq)) {
                              float entityHeight = living.getHeight();
                              float halfWidth = living.getWidth() / 2.0F;
                              if (VoidCyanClient.healthIndicatorsType == 0) {
                                 float barYWorld = entityHeight + 0.8F;
                                 double targetY = dy + barYWorld;
                                 double dist = Math.sqrt(dx * dx + targetY * targetY + dz * dz);
                                 float maxOffset = (float)Math.max(0.01, dist - 0.2);
                                 float offset = Math.min(halfWidth + 0.15F, maxOffset);
                                 double renderX = dx;
                                 double renderY = targetY;
                                 double renderZ = dz;
                                 float scale = 1.0F;
                                 if (dist > 0.001) {
                                    renderX = dx - dx / dist * offset;
                                    renderY = targetY - targetY / dist * offset;
                                    renderZ = dz - dz / dist * offset;
                                    scale = (float)((dist - offset) / dist);
                                 }

                                 matrices.push();
                                 matrices.translate(renderX, renderY, renderZ);
                                 matrices.multiply(cameraRotation);
                                 matrices.scale(scale, scale, scale);
                                 drawHearts(matrices.peek(), consumers, 0.0F, 0.0F, living, hardcore);
                                 matrices.pop();
                              } else {
                                 double distXZ = Math.sqrt(dx * dx + dz * dz);
                                 float maxOffset = (float)Math.max(0.01, distXZ - 0.2);
                                 float offset = Math.min(halfWidth + 0.15F, maxOffset);
                                 double renderX = dx;
                                 double renderZ = dz;
                                 float scale = 1.0F;
                                 if (distXZ > 0.001) {
                                    renderX = dx - dx / distXZ * offset;
                                    renderZ = dz - dz / distXZ * offset;
                                    scale = (float)((distXZ - offset) / distXZ);
                                 }

                                 matrices.push();
                                 matrices.translate(renderX, dy, renderZ);
                                 double toCamX = cameraPos.x - living.getX();
                                 double toCamZ = cameraPos.z - living.getZ();
                                 float yaw = (float)Math.atan2(toCamZ, toCamX) - (float) (Math.PI / 2);
                                 matrices.multiply(RotationAxis.NEGATIVE_Y.rotation(yaw));
                                 matrices.scale(scale, scale, scale);
                                 float offsetX = VoidCyanClient.healthIndicatorsType == 1 ? -(halfWidth + 0.6F) : halfWidth + 0.6F;
                                 float barY = entityHeight / 2.0F;
                                 drawHearts(matrices.peek(), consumers, offsetX, barY, living, hardcore);
                                 matrices.pop();
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   // ---- vanilla heart sprites, pre-composed (container + heart) so each heart is one quad ----

   private static NativeImage readSprite(String name) {
      try {
         var res = MinecraftClient.getInstance().getResourceManager().getResource(Identifier.ofVanilla("textures/gui/sprites/hud/heart/" + name + ".png"));
         if (res.isEmpty()) return null;
         try (var in = res.get().getInputStream()) {
            return NativeImage.read(in);
         }
      } catch (Exception e) {
         return null;
      }
   }

   /** Texture for the container sprite with the heart sprite drawn over it (heart may be null: empty slot). */
   private static Identifier composed(String container, String heart) {
      String key = container + "+" + (heart == null ? "none" : heart);
      if (COMPOSED.containsKey(key)) return COMPOSED.get(key);
      Identifier id = null;
      NativeImage base = readSprite(container);
      if (base != null) {
         NativeImage top = heart == null ? null : readSprite(heart);
         if (top != null) {
            int w = Math.min(base.getWidth(), top.getWidth()), h = Math.min(base.getHeight(), top.getHeight());
            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) {
                  int t = top.getColorArgb(x, y);
                  int ta = t >>> 24;
                  if (ta == 0) continue;
                  if (ta == 255) {
                     base.setColorArgb(x, y, t);
                     continue;
                  }
                  int b = base.getColorArgb(x, y);
                  float k = ta / 255.0F;
                  int r = (int)((t >> 16 & 255) * k + (b >> 16 & 255) * (1 - k));
                  int g = (int)((t >> 8 & 255) * k + (b >> 8 & 255) * (1 - k));
                  int bl = (int)((t & 255) * k + (b & 255) * (1 - k));
                  int a = Math.max(ta, b >>> 24);
                  base.setColorArgb(x, y, a << 24 | r << 16 | g << 8 | bl);
               }
            }
            top.close();
         }
         id = Identifier.of("voidcyan", "hearts/" + key.replace('+', '_'));
         MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "voidcyan_heart", base));
      }
      COMPOSED.put(key, id);
      return id;
   }

   /** Composed heart texture, falling back to the old built-in images if the vanilla sprites can't be read. */
   private static Identifier heart(String container, String heart, Identifier fallback) {
      Identifier id = composed(container, heart);
      return id != null ? id : fallback;
   }

   private static void drawHearts(Entry entry, VertexConsumerProvider consumers, float centerX, float y, LivingEntity living, boolean hardcore) {
      float health = living.getHealth();
      float abs = living.getAbsorptionAmount();
      float maxH = living.getMaxHealth();
      int baseSlots = Math.max(1, (int)Math.ceil(maxH / 2.0F));
      int absSlots = (int)Math.ceil(abs / 2.0F);
      // Same type rules as the HUD
      String type = living.hasStatusEffect(StatusEffects.POISON) ? "poisoned_" : living.hasStatusEffect(StatusEffects.WITHER) ? "withered_"
         : living.isFrozen() ? "frozen_" : "";
      String hc = hardcore ? "hardcore_" : "";
      // Hit: the containers flash white for a moment, like the HUD
      boolean blink = living.hurtTime > 0 && (living.hurtTime / 3) % 2 == 1;
      String container = "container" + (hardcore ? "_hardcore" : "") + (blink ? "_blinking" : "");
      boolean shake = health + abs <= 4.0F && health > 0.0F;
      long tick = living.age;

      int total = baseSlots + absSlots;
      boolean fuse = VoidCyanClient.healthIndicatorsFuseAbsorption;
      // Hearts per row like the HUD (10); absorption either continues the rows or starts its own row on top
      int healthRows = (baseSlots - 1) / 10 + 1;
      for (int slot = 0; slot < total; slot++) {
         boolean isAbs = slot >= baseSlots;
         int idx = fuse || !isAbs ? slot : slot - baseSlots;
         int row = fuse || !isAbs ? idx / 10 : healthRows + idx / 10;
         int col = idx % 10;
         int inRow = fuse || !isAbs ? Math.min(10, total - row * 10) : Math.min(10, absSlots - (row - healthRows) * 10);
         if (!fuse && !isAbs) inRow = Math.min(10, baseSlots - row * 10);
         // 8px apart, the 9px hearts overlap by one pixel like the HUD
         float rowW = (inRow - 1) * 8 + 9;
         float hx = centerX + (col * 8 - rowW / 2.0F) * PX;
         float hy = y + row * 10 * PX;
         if (shake) hy += ((int)((tick * 31L + slot * 17L) % 3L) - 1) * PX;

         Identifier tex;
         if (isAbs) {
            int a = slot - baseSlots;
            if (abs >= (a + 1) * 2) tex = heart(container, "absorbing_" + hc + "full", OLD_GOLD_FULL);
            else if (abs >= a * 2 + 1) tex = heart(container, "absorbing_" + hc + "half", OLD_GOLD_HALF);
            else tex = heart(container, null, OLD_EMPTY);
         } else if (health >= (slot + 1) * 2) {
            // Vanilla names: full, hardcore_full, poisoned_full, poisoned_hardcore_full, ...
            tex = heart(container, type + hc + "full", OLD_FULL);
         } else if (health >= slot * 2 + 1) {
            tex = heart(container, type + hc + "half", OLD_HALF);
         } else {
            tex = heart(container, null, OLD_EMPTY);
         }

         VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(tex));
         drawQuad(entry, vc, hx, hy, hx + 9 * PX, hy + 9 * PX);
      }
   }

   private static void drawQuad(Entry entry, VertexConsumer vc, float x1, float y1, float x2, float y2) {
      float z = 0.0F;
      vc.vertex(entry, x1, y1, z).color(1.0F, 1.0F, 1.0F, 1.0F).texture(0.0F, 1.0F).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0.0F, 1.0F, 0.0F);
      vc.vertex(entry, x2, y1, z).color(1.0F, 1.0F, 1.0F, 1.0F).texture(1.0F, 1.0F).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0.0F, 1.0F, 0.0F);
      vc.vertex(entry, x2, y2, z).color(1.0F, 1.0F, 1.0F, 1.0F).texture(1.0F, 0.0F).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0.0F, 1.0F, 0.0F);
      vc.vertex(entry, x1, y2, z).color(1.0F, 1.0F, 1.0F, 1.0F).texture(0.0F, 0.0F).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0.0F, 1.0F, 0.0F);
   }
}
