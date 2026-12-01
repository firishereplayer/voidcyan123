package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Image particles (money, hearts, lightning, skulls, feathers) that burst out of a target you hit. */
public final class HitParticleManager {
   private static final int MAX_PARTICLES = 320;
   private static final Random RNG = new Random();
   public static final int MONEY = 0, HEART = 1, BOLT_PURPLE = 2, BOLT_CYAN = 3, SKULL = 4, FEATHER = 5, SHARD = 6;

   private static final class Particle {
      double x, y, z;
      float vx, vy, vz;
      float gravity;
      float life;
      float size;
      float rot, rotSpeed;
      float sway, swayPhase;
      long born;
      int style;
   }

   private static final List<Particle> PARTICLES = new ArrayList<>();

   private HitParticleManager() {
   }

   public static void onAttack(PlayerEntity attacker, World world, Entity target) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!VoidCyanClient.isPlayerEffectEnabled || !VoidCyanClient.hitParticlesEnabled || target == null) return;
      if (mc.player == null || attacker != mc.player || world == null || !world.isClient()) return;
      spawn(VoidCyanClient.hitParticleStyle, target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(), target.getWidth());
   }

   public static void spawn(int style, double cx, double cy, double cz, float spread) {
      int count = Math.max(1, VoidCyanClient.hitParticleCount);
      float sizeMul = Math.max(0.3F, VoidCyanClient.hitParticleSize);
      boolean bolt = style == BOLT_PURPLE || style == BOLT_CYAN;
      if (bolt) count = Math.max(1, count / 3);
      long now = System.currentTimeMillis();
      for (int i = 0; i < count; i++) {
         Particle p = new Particle();
         p.style = style;
         p.born = now;
         double ang = RNG.nextDouble() * Math.PI * 2.0;
         float out;
         switch (style) {
            case MONEY -> {
               out = 1.1F + RNG.nextFloat() * 1.3F;
               p.vy = 2.0F + RNG.nextFloat() * 1.6F;
               p.gravity = -9.0F;
               p.life = 1.1F + RNG.nextFloat() * 0.5F;
               p.size = 0.55F;
               p.rotSpeed = (RNG.nextFloat() - 0.5F) * 9.0F;
            }
            case HEART -> {
               out = 0.4F + RNG.nextFloat() * 0.7F;
               p.vy = 1.0F + RNG.nextFloat() * 0.8F;
               p.gravity = 0.0F;
               p.life = 1.0F + RNG.nextFloat() * 0.4F;
               p.size = 0.3F;
               p.rotSpeed = (RNG.nextFloat() - 0.5F) * 1.4F;
            }
            case SKULL -> {
               out = 0.4F + RNG.nextFloat() * 0.8F;
               p.vy = 0.9F + RNG.nextFloat() * 0.7F;
               p.gravity = 0.0F;
               p.life = 1.1F + RNG.nextFloat() * 0.4F;
               p.size = 0.32F;
               p.rotSpeed = (RNG.nextFloat() - 0.5F) * 2.0F;
            }
            case FEATHER -> {
               out = 0.5F + RNG.nextFloat() * 0.8F;
               p.vy = 1.1F + RNG.nextFloat() * 1.0F;
               p.gravity = -2.4F;
               p.life = 1.7F + RNG.nextFloat() * 0.6F;
               p.size = 0.45F;
               p.rotSpeed = (RNG.nextFloat() - 0.5F) * 3.0F;
               p.sway = 0.25F + RNG.nextFloat() * 0.25F;
               p.swayPhase = RNG.nextFloat() * 6.28F;
            }
            case SHARD -> {
               out = 0.8F + RNG.nextFloat() * 1.6F;
               p.vy = 1.4F + RNG.nextFloat() * 2.0F;
               p.gravity = -7.0F;
               p.life = 0.9F + RNG.nextFloat() * 0.5F;
               p.size = 0.22F + RNG.nextFloat() * 0.14F;
               p.rotSpeed = (RNG.nextFloat() - 0.5F) * 10.0F;
            }
            default -> { // lightning: short flashes around the target
               out = 0.0F;
               p.life = 0.25F + RNG.nextFloat() * 0.15F;
               p.size = 1.1F + RNG.nextFloat() * 0.6F;
               p.rot = RNG.nextFloat() * 6.28F;
            }
         }

         p.size *= sizeMul;
         if (bolt) {
            p.x = cx + (RNG.nextDouble() - 0.5) * spread;
            p.y = cy + (RNG.nextDouble() - 0.5) * 0.7;
            p.z = cz + (RNG.nextDouble() - 0.5) * spread;
         } else {
            p.x = cx;
            p.y = cy;
            p.z = cz;
            p.vx = (float)Math.cos(ang) * out;
            p.vz = (float)Math.sin(ang) * out;
            p.rot = RNG.nextFloat() * 6.28F;
         }

         PARTICLES.add(p);
      }

      while (PARTICLES.size() > MAX_PARTICLES) PARTICLES.remove(0);
   }

   public static void render(WorldRenderContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      VertexConsumerProvider consumers = context.consumers();
      if (PARTICLES.isEmpty() || client.world == null || consumers == null) {
         if (client.world == null) PARTICLES.clear();
         return;
      }

      long now = System.currentTimeMillis();
      PARTICLES.removeIf(p -> (now - p.born) / 1000.0F > p.life);
      Camera camera = client.gameRenderer.getCamera();
      Vec3d cam = camera.getCameraPos();
      Quaternionf camRot = camera.getRotation();
      MatrixStack matrices = context.matrices();

      for (Particle p : PARTICLES) {
         float t = (now - p.born) / 1000.0F;
         float k = t / p.life;
         EffectStyles.Style style = EffectStyles.hit(p.style);
         VertexConsumer vc = consumers.getBuffer(RenderLayers.entityTranslucent(style.texture()));
         double px = p.x + p.vx * t + (p.sway > 0 ? Math.sin(t * 4.0F + p.swayPhase) * p.sway : 0.0);
         double py = p.y + p.vy * t + 0.5 * p.gravity * t * t;
         double pz = p.z + p.vz * t + (p.sway > 0 ? Math.cos(t * 3.3F + p.swayPhase) * p.sway * 0.6 : 0.0);
         float alpha = Math.min(1.0F, Math.min(t / 0.08F, (1.0F - k) / 0.35F));
         float size = p.size;
         if (p.style == BOLT_PURPLE || p.style == BOLT_CYAN) {
            size *= 0.7F + 0.5F * k;
            alpha *= 0.55F + 0.45F * (float)Math.sin(t * 60.0F + p.rot) * (float)Math.sin(t * 60.0F + p.rot) + 0.0F;
         } else if (p.style == HEART) {
            size *= 0.85F + 0.15F * (float)Math.sin(t * 9.0F + p.rot);
         }

         float w = size;
         float h = size * style.height() / style.width();
         matrices.push();
         matrices.translate(px - cam.x, py - cam.y, pz - cam.z);
         matrices.multiply(camRot);
         matrices.multiply(new Quaternionf().rotationZ(p.rot + p.rotSpeed * t));
         Matrix4f mat = matrices.peek().getPositionMatrix();
         MatrixStack.Entry entry = matrices.peek();
         float a = Math.max(0.0F, alpha);
         int tint = p.style == SHARD ? VoidCyanClient.hitParticleShardColor : 0xFFFFFF;
         billboard(vc, mat, entry, w * 0.5F, h * 0.5F, a, false, tint);
         billboard(vc, mat, entry, w * 0.5F, h * 0.5F, a, true, tint);
         matrices.pop();
      }
   }

   private static void billboard(VertexConsumer vc, Matrix4f mat, MatrixStack.Entry entry, float hw, float hh, float a, boolean back, int tint) {
      float nz = back ? -1.0F : 1.0F;
      float tr = (tint >> 16 & 255) / 255.0F, tg = (tint >> 8 & 255) / 255.0F, tb = (tint & 255) / 255.0F;
      float[] xs = {-hw, hw, hw, -hw};
      float[] ys = {-hh, -hh, hh, hh};
      float[] us = {0.0F, 1.0F, 1.0F, 0.0F};
      float[] vs = {1.0F, 1.0F, 0.0F, 0.0F};
      for (int n = 0; n < 4; n++) {
         int i = back ? 3 - n : n;
         vc.vertex(mat, xs[i], ys[i], 0.0F).color(tr, tg, tb, a).texture(us[i], vs[i]).overlay(0, 10).light(PlayerEffectRenderer.FULL_BRIGHT).normal(entry, 0.0F, 0.0F, nz);
      }
   }
}
