package com.voidcyan.client.cosmetic;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;

/**
 * Hats, horns, halo, back items, tail and wings, attached to the player model's head and body: they turn, bob and sneak with it,
 * show in third person and on the wardrobe stage, and on other VoidCyan players (whatever they sent, see CosmeticSync).
 */
public class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   @Override
   public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      if (state.invisible) return;
      MinecraftClient client = MinecraftClient.getInstance();
      Emotes.render(matrices, queue, light, state, this.getContextModel());
      // Your picked colors are only for your own cosmetics
      Tints.on = client.player != null && state.id == client.player.getId();
      try {
         this.renderAll(matrices, queue, light, state, limbAngle, limbDistance);
      } finally {
         Tints.on = true;
      }
   }

   private void renderAll(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      Loadout l = CosmeticSync.loadoutForId(state.id);
      if (l == null || !l.any()) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      boolean self = mc.player != null && state.id == mc.player.getId();
      float time = (float)((System.currentTimeMillis() % 3_600_000L) / 1000.0);
      // Transforming: the set's pieces appear one by one
      Transform.Theme transform = self ? Transform.current() : null;
      float transformAt = self ? Transform.progress() : -1.0F;
      if (transform != null && transformAt >= 0.0F) l = Transform.mask(l);
      RenderLayer solid = RenderLayers.entityCutoutNoCull(CosmeticTextures.white());
      boolean upright = !state.isGliding && !state.isSwimming && state.sleepingDirection == null;

      boolean realHelmet = state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty();
      boolean realChest = state.equippedChestStack != null && !state.equippedChestStack.isEmpty();
      boolean realLegs = state.equippedLegsStack != null && !state.equippedLegsStack.isEmpty();
      if (l.helmet >= 0) {
         ArmorParts.drawHelmet(matrices, queue, solid, light, l.helmet, realHelmet && !Cosmetics.overArmor, this.getContextModel().head, time);
      }
      if (l.hat >= 0 || l.horns >= 0 || l.halo >= 0) {
         matrices.push();
         this.getContextModel().head.applyTransform(matrices);
         boolean helmet = realHelmet || l.helmet >= 0;
         if (l.horns >= 0) {
            int style = l.horns;
            // Glowing cubes are drawn full bright in the same pass (the additive glow layer doesn't show everywhere, e.g. VulkanMod)
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(DemonParts.hornModel(style), vc, e, light, false));
         }
         if (l.hat >= 0) {
            int style = l.hat;
            matrices.push();
            // On top of a helmet instead of inside it
            if (helmet) {
               matrices.translate(0.0F, -0.07F, 0.0F);
               matrices.scale(1.14F, 1.14F, 1.14F);
            }
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(HatParts.model(style), vc, e, light, false));
            List<float[]> spin = HatParts.spin(style);
            if (spin != null) {
               float[] pv = HatParts.SPIN_PIVOT;
               matrices.translate(pv[0], pv[1], pv[2]);
               matrices.multiply(new Quaternionf().rotationY(time * 14.0F));
               matrices.translate(-pv[0], -pv[1], -pv[2]);
               queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(spin, vc, e, light, false));
            }
            matrices.pop();
         }
         if (l.halo >= 0) {
            // A pixel ring floating over the head, slowly turning and bobbing, always full bright
            int style = l.halo;
            int tint = Cosmetics.haloTintFor(style, l.tint());
            matrices.push();
            matrices.translate(0.0F, -(helmet ? 0.06F : 0.0F) + MathHelper.sin(time * 1.6F) * 0.025F, 0.0F);
            matrices.multiply(new Quaternionf().rotationY(time * 0.5F));
            if (style == Cosmetics.HALO_HOLO) {
               // The smooth glowing ring of the first halos, now in the see-through layer (shows on VulkanMod too):
               // three stacked slices like a hologram, pulsing and flickering now and then
               RenderLayer holo = RenderLayers.entityTranslucent(CosmeticTextures.halo(style));
               float pulse = (0.8F + 0.2F * MathHelper.sin(time * 3.1F)) * HaloParts.holoFlicker(time);
               matrices.translate(0.0F, -12.5F / 16.0F, 0.0F);
               for (int slice = -1; slice <= 1; slice++) {
                  float alpha = (slice == 0 ? 0.95F : 0.3F) * pulse;
                  int argb = (int)(alpha * 255) << 24 | tint;
                  matrices.push();
                  matrices.translate(0.0F, slice * 0.035F, 0.0F);
                  matrices.multiply(new Quaternionf().rotationX((float)(Math.PI / 2)));
                  queue.submitCustom(matrices, holo, (e, vc) -> GlowShapes.quad(vc, e, 0.4F, 0.4F, argb, GlowShapes.FULL_BRIGHT));
                  // A white pass on the middle slice gives it a bright core like the old halo
                  if (slice == 0) {
                     int core = (int)(0.45F * pulse * 255) << 24 | 0xFFFFFF;
                     queue.submitCustom(matrices, holo, (e, vc) -> GlowShapes.quad(vc, e, 0.4F, 0.4F, core, GlowShapes.FULL_BRIGHT));
                  }
                  matrices.pop();
               }
            } else if (style == Cosmetics.HALO_PIXEL_HOLO) {
               RenderLayer holo = RenderLayers.entityTranslucent(CosmeticTextures.white());
               queue.submitCustom(matrices, holo, (e, vc) -> HaloParts.drawHolo(HaloParts.model(style), vc, e, tint, time));
            } else {
               queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(HaloParts.model(style), vc, e, light, tint, true));
            }
            matrices.pop();
         }
         matrices.pop();
      }

      boolean chestArmor = realChest || l.chest >= 0;
      boolean slim = state.skinTextures != null && state.skinTextures.model() == net.minecraft.entity.player.PlayerSkinType.SLIM;
      if (l.legs >= 0) {
         ArmorParts.drawLegs(matrices, queue, solid, light, l.legs, realLegs && !Cosmetics.overArmor, this.getContextModel().body, this.getContextModel().rightLeg,
            this.getContextModel().leftLeg, time);
      }
      if (l.chest >= 0) {
         ArmorParts.drawChest(matrices, queue, solid, light, l.chest, realChest && !Cosmetics.overArmor, slim, this.getContextModel().body,
            this.getContextModel().rightArm, this.getContextModel().leftArm, time);
         if (l.chest == ArmorParts.MAGE) SetParts.drawRunes(matrices, queue, solid, light, time, state.id);
         SetParts.drawSetFx(matrices, queue, solid, light, time, l.chest, state.id, this.getContextModel().body, upright,
            MathHelper.sin(limbAngle * 0.6662F) * 0.18F * Math.min(1.0F, limbDistance));
      }
      if (l.aura == Cosmetics.AURA_WIND || l.aura == Cosmetics.AURA_ENDER || l.aura >= Cosmetics.AURA_POWER) SetParts.drawAuraFx(matrices, queue, solid, light, time, l.aura, upright);
      if (transform != null && transformAt >= 0.0F) SetParts.drawTransformFx(matrices, queue, solid, time, transform, transformAt);
      boolean capeOn = state.capeVisible && (l.cape >= 0 || state.skinTextures != null && state.skinTextures.cape() != null);
      if (l.back >= 0 && state.sleepingDirection == null) {
         int style = l.back;
         BackParts.Part part = BackParts.model(style);
         matrices.push();
         this.getContextModel().body.applyTransform(matrices);
         if (BackParts.front(style)) {
            // Neck and belt items: grown a little round the body so they sit over a chestplate
            if (chestArmor) {
               matrices.translate(0.0F, 0.375F, 0.0F);
               matrices.scale(1.12F, 1.0F, 1.3F);
               matrices.translate(0.0F, -0.375F, 0.0F);
            }
         } else {
            // Clear of a chestplate and a cape
            matrices.translate(0.0F, 0.0F, (chestArmor ? 0.07F : 0.0F) + (capeOn ? 0.065F : 0.0F));
         }
         if (!part.quads().isEmpty()) queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(part.quads(), vc, e, light, false));
         for (int k = 0; k < BackParts.anims(style); k++) {
            BackParts.Part ap = BackParts.anim(style, k);
            if (ap.quads().isEmpty()) continue;
            int fl = BackParts.animFlags(style, k);
            float[] pv = BackParts.animPivot(style, k);
            float ph = (state.id & 63) * 0.37F + k * 1.3F;
            int tint = 0xFFFFFF;
            if ((fl & MoreBacks.PULSE) != 0) {
               int g = Math.round(255.0F * (0.72F + 0.28F * MathHelper.sin(time * 3.0F + ph)));
               tint = g << 16 | g << 8 | g;
            }
            if ((fl & MoreBacks.FLICKER) != 0) {
               float n = MathHelper.sin(time * 17.0F + ph) * MathHelper.sin(time * 7.3F + ph * 2.0F);
               int g = Math.round(255.0F * MathHelper.clamp(0.8F + 0.2F * n, 0.0F, 1.0F));
               tint = g << 16 | g << 8 | g;
            }
            matrices.push();
            if ((fl & MoreBacks.BOB) != 0) matrices.translate(0.0F, MathHelper.sin(time * 2.2F + ph) * 0.04F, 0.0F);
            if ((fl & MoreBacks.GLITCHY) != 0 && MathHelper.sin(time * 5.0F + ph) > 0.85F) matrices.translate(MathHelper.sin(time * 40.0F) * 0.03F, 0.0F, 0.0F);
            matrices.translate(pv[0], pv[1], pv[2]);
            if ((fl & MoreBacks.SPIN_Z) != 0) matrices.multiply(new Quaternionf().rotationZ(time * 1.6F));
            if ((fl & MoreBacks.SPIN_Y) != 0) matrices.multiply(new Quaternionf().rotationY(time * 4.0F));
            if ((fl & MoreBacks.SWAY) != 0) matrices.multiply(new Quaternionf().rotationY(MathHelper.sin(time * 2.4F + ph) * 0.35F));
            if ((fl & MoreBacks.BOB) != 0) matrices.multiply(new Quaternionf().rotationZ(MathHelper.sin(time * 1.7F + ph) * 0.08F));
            matrices.translate(-pv[0], -pv[1], -pv[2]);
            int tn = tint;
            queue.submitCustom(matrices, solid, (e, vc) -> Voxels.draw(ap.quads(), vc, e, light, tn, false));
            matrices.pop();
         }
         matrices.pop();
      }

      if (l.hands >= 0) {
         LimbParts.drawHands(matrices, queue, solid, light, l.hands, slim, this.getContextModel().rightArm, this.getContextModel().leftArm, time, state.id);
      }
      if (l.companion >= PetParts.FIRST && l.petSpot == 1 && state.sleepingDirection == null) {
         int pet = l.companion - PetParts.FIRST;
         boolean chest = chestArmor;
         matrices.push();
         this.getContextModel().body.applyTransform(matrices);
         queue.submitCustom(matrices, solid, (e, vc) -> PetParts.drawOnShoulder(e, vc, pet, light, time, state.id, chest));
         matrices.pop();
      }
      if (l.boots >= 0) {
         boolean leggings = realLegs || l.legs >= 0;
         LimbParts.drawBoots(matrices, queue, solid, light, l.boots, leggings, this.getContextModel().rightLeg, this.getContextModel().leftLeg, time, state.id);
      }

      if (l.tail >= 0 && upright) {
         int style = l.tail;
         // Walking swings it side to side in step with the legs
         float swing = MathHelper.sin(limbAngle * 0.6662F) * 0.18F * Math.min(1.0F, limbDistance);
         matrices.push();
         this.getContextModel().body.applyTransform(matrices);
         if (style == Cosmetics.TAIL_NINE) {
            SetParts.drawNineTails(matrices, queue, solid, light, time, swing, capeOn);
         } else {
            queue.submitCustom(matrices, solid, (e, vc) -> DemonParts.drawTail(vc, e, style, time, swing, light, false));
            if (style == 2) queue.submitCustom(matrices, solid, (e, vc) -> DemonParts.drawTail(vc, e, style, time, swing, light, true));
         }
         matrices.pop();
      }

      if (l.wings >= 0 && upright) {
         int style = l.wings;
         Entity ent = mc.world != null ? mc.world.getEntityById(state.id) : null;
         boolean airborne = ent != null && !ent.isOnGround();
         float flapSetting = self ? Cosmetics.wingFlap : 1.0F;
         float size = 1.05F * (self ? Cosmetics.wingScale * Transform.wingScale() : 1.0F);
         float amp = flapSetting <= 0.0F ? 0.0F : airborne ? 30.0F : 16.0F;
         float speed = (airborne ? 9.0F : 3.4F) * Math.max(0.2F, flapSetting);
         float ph = time * speed + state.id;
         boolean angelExt = style == Cosmetics.WING_ANGEL_EXT;
         // The extended angel wings open out wide to the sides; the rest fold back
         float spread = (float)Math.toRadians(angelExt ? 10.0 + amp * 0.4 * (0.5 + 0.5 * Math.sin(ph)) : 24.0 + amp * (0.5 + 0.5 * Math.sin(ph)));
         // The beat: tips sweep up and down (a quicker downstroke), much harder in the air
         float beat = flapSetting <= 0.0F ? 0.0F : (float)Math.sin(ph + 0.4 * Math.sin(ph)) * (airborne ? 0.7F : 0.3F);
         boolean energy = style == 4;
         Identifier tex = CosmeticTextures.wing(style);
         RenderLayer layer = RenderLayers.entityCutoutNoCull(tex);
         int color = energy ? 0xFF000000 | l.tint() : 0xFFFFFFFF;
         int lit = energy || Cosmetics.wingGlows(style) ? GlowShapes.FULL_BRIGHT : light;
         matrices.push();
         this.getContextModel().body.applyTransform(matrices);
         // Behind the back, clear of a chestplate, a cape and a back item
         matrices.translate(0.0F, 0.16F, 0.16F + (chestArmor ? 0.07F : 0.0F) + (capeOn ? 0.06F : 0.0F) + (l.back >= 0 ? 0.3F : 0.0F));
         for (int side = -1; side <= 1; side += 2) {
            int s = side;
            matrices.push();
            matrices.translate(side * 0.03F, 0.0F, 0.0F);
            // Fold back (tip toward +z, behind), tips raised a little
            matrices.multiply(new Quaternionf().rotationY(-side * spread));
            matrices.multiply(new Quaternionf().rotationZ(-side * (0.12F + beat)));
            if (angelExt) {
               queue.submitCustom(matrices, solid, (e, vc) -> AngelWings.draw(vc, e, s, size, time));
               queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(CosmeticTextures.glow()), (e, vc) -> AngelWings.drawGlow(vc, e, s, size, time));
            } else {
               int[] px = CosmeticTextures.wingSprite(style);
               queue.submitCustom(matrices, layer, (e, vc) -> WingModel.draw(vc, e, px, s, size, color, lit, false));
            }
            matrices.pop();
         }
         matrices.pop();
      }
   }
}
