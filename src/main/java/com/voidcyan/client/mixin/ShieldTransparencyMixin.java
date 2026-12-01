package com.voidcyan.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ShieldTweaks;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.ShieldModelRenderer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Priority below the default so the check at the start of render runs before other mods' (Shield Status) callbacks
@Mixin(value = ShieldModelRenderer.class, priority = 500)
public class ShieldTransparencyMixin {
   private static final String RENDER = "render(Lnet/minecraft/component/ComponentMap;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IIZI)V";
   @Unique
   private static java.lang.reflect.Field voidcyan$shieldStatus;
   @Unique
   private static boolean voidcyan$lookedUp;
   @Unique
   private static final ThreadLocal<Boolean> voidcyan$paused = new ThreadLocal<>();

   /** The field of the Shield Status mod that turns its own shield drawing on, or null when it isn't installed. */
   @Unique
   private static java.lang.reflect.Field voidcyan$shieldStatusField() {
      if (!voidcyan$lookedUp) {
         voidcyan$lookedUp = true;
         try {
            voidcyan$shieldStatus = Class.forName("walksy.shieldstatus.config.ShieldStatusConfig").getField("modEnabled");
         } catch (Throwable ignored) {
         }
      }

      return voidcyan$shieldStatus;
   }

   /**
    * The Shield Status mod draws held shields itself and skips this renderer, so nothing here would make them see-through.
    * While Transparent Shield is on, it's paused for held shields so the shield is drawn here instead.
    */
   @Inject(method = RENDER, at = @At("HEAD"))
   private void voidcyan$pauseShieldStatus(CallbackInfo ci, @Local(argsOnly = true) ItemDisplayContext context) {
      if (!VoidCyanClient.isTransparentShieldEnabled || !voidcyan$held(context)) return;
      java.lang.reflect.Field f = voidcyan$shieldStatusField();
      if (f == null) return;
      try {
         if (f.getBoolean(null)) {
            f.setBoolean(null, false);
            voidcyan$paused.set(Boolean.TRUE);
         }
      } catch (Throwable ignored) {
      }
   }

   @Inject(method = RENDER, at = @At("RETURN"))
   private void voidcyan$resumeShieldStatus(CallbackInfo ci) {
      if (voidcyan$paused.get() == null) return;
      voidcyan$paused.remove();
      try {
         voidcyan$shieldStatus.setBoolean(null, true);
      } catch (Throwable ignored) {
      }
   }

   @Unique
   private static boolean voidcyan$held(ItemDisplayContext context) {
      return context != ItemDisplayContext.GUI && context != ItemDisplayContext.FIXED && context != ItemDisplayContext.GROUND;
   }

   @WrapOperation(
      method = RENDER,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;ZZILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;I)V"
      )
   )
   private void voidcyan$translucent(
      OrderedRenderCommandQueue queue,
      ModelPart part,
      MatrixStack matrices,
      RenderLayer layer,
      int light,
      int overlay,
      Sprite sprite,
      boolean sheeted,
      boolean hasGlint,
      int color,
      ModelCommandRenderer.CrumblingOverlayCommand crumbling,
      int outline,
      Operation<Void> original,
      @Local(argsOnly = true) ItemDisplayContext context
   ) {
      if (VoidCyanClient.isTransparentShieldEnabled && voidcyan$held(context)) {
         color = (VoidCyanClient.transparentShieldOpacity * 255 / 100) << 24 | color & 0xFFFFFF;
      }

      // Low Shield (tint, opacity) and Shield Status colors only touch your own shield in first person
      if (context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
         color = ShieldTweaks.firstPersonColor(color);
      }

      if (color >>> 24 < 255) layer = RenderLayers.entityTranslucent(sprite.getAtlasId());

      original.call(queue, part, matrices, layer, light, overlay, sprite, sheeted, hasGlint, color, crumbling, outline);
   }
}
