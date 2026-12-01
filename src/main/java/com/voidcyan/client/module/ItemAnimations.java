package com.voidcyan.client.module;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class ItemAnimations {
   public static boolean applyAnimation(MatrixStack matrix, int armIndex, float swingProgress) {
      if (!VoidCyanClient.isItemAnimationsEnabled) {
         return false;
      } else {
         int style = VoidCyanClient.itemAnimationMode;
         if (style == 0) {
            return false;
         } else {
            float squaredProgress = swingProgress * swingProgress;
            float easeInOut = MathHelper.sin(squaredProgress * (float) Math.PI);
            float easeOut = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
            float smoothPhase = (float)(Math.sin(swingProgress * Math.PI) * 0.5);
            float sideMultiplier = armIndex;
            switch (style) {
               case 1:
                  transformSwipe(matrix, sideMultiplier, easeInOut, easeOut);
                  break;
               case 2:
                  transformDownward(matrix, sideMultiplier, easeOut);
                  break;
               case 3:
                  transformSmooth(matrix, sideMultiplier, easeInOut, easeOut);
                  break;
               case 4:
                  transformPower(matrix, sideMultiplier, easeInOut, easeOut, smoothPhase);
                  break;
               case 5:
                  transformFeast(matrix, sideMultiplier, easeOut);
                  break;
               case 6:
                  transformCustom(matrix, sideMultiplier, easeOut);
                  break;
               case 7:
                  transformSpin(matrix, sideMultiplier, swingProgress);
                  break;
               case 8:
                  transformHook(matrix, sideMultiplier, easeInOut, easeOut);
                  break;
               case 9:
                  transformDash(matrix, sideMultiplier, easeOut);
                  break;
               case 10:
                  transformTap(matrix, sideMultiplier, easeOut);
                  break;
               case 11:
                  transformInject(matrix, sideMultiplier, easeOut);
                  break;
               case 12:
                  transformSlap(matrix, sideMultiplier, easeInOut, easeOut);
                  break;
               case 13:
                  transformAkrien(matrix, sideMultiplier, easeOut);
                  break;
               default:
                  return false;
            }

            return true;
         }
      }
   }

   private static void transformSwipe(MatrixStack stack, float side, float easeInOut, float easeOut) {
      stack.translate(0.56F * side, -0.32F, -0.72F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F * side));
      float combinedEase = easeOut * easeInOut;
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(combinedEase * -5.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(combinedEase * -120.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
   }

   private static void transformDownward(MatrixStack stack, float side, float easeOut) {
      stack.translate(side * 0.56F, -0.32F, -0.72F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(76.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(easeOut * -5.0F));
      stack.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(easeOut * -100.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(easeOut * -155.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100.0F));
   }

   private static void transformSmooth(MatrixStack stack, float side, float easeInOut, float easeOut) {
      stack.translate(side * 0.56F, -0.42F, -0.72F);
      float yawOffset = 45.0F + easeInOut * -20.0F;
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yawOffset));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * easeOut * -20.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(easeOut * -80.0F));
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45.0F));
      stack.translate(0.0, -0.1, 0.0);
   }

   private static void transformPower(MatrixStack stack, float side, float easeInOut, float easeOut, float smoothPhase) {
      stack.translate(side * 0.56F, -0.32F, -0.72F);
      float shift = -smoothPhase * smoothPhase * easeInOut * side;
      stack.translate(shift, 0.0F, 0.0F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(61.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(easeOut));
      float combo = easeOut * easeInOut;
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(combo * -5.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(combo * -30.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(smoothPhase * -60.0F));
   }

   private static void transformFeast(MatrixStack stack, float side, float easeOut) {
      stack.translate(side * 0.56F, -0.32F, -0.72F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(easeOut * 75.0F * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(easeOut * -45.0F));
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30.0F * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35.0F * side));
   }

   /** Blocking-style resting pose shared by the newer modes (blade angled across the screen). */
   private static void blockPose(MatrixStack stack, float side) {
      stack.translate(0.56F * side, -0.32F, -0.72F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F * side));
   }

   /** Spin: the item does a full spin forward on every swing (eases out so it settles smoothly). */
   private static void transformSpin(MatrixStack stack, float side, float progress) {
      blockPose(stack, side);
      float t = 1.0F - (1.0F - progress) * (1.0F - progress) * (1.0F - progress);
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F - t * 360.0F));
   }

   /** Hook: swings inward across the body and pulls back, like a hook punch. */
   private static void transformHook(MatrixStack stack, float side, float easeInOut, float easeOut) {
      stack.translate(0.56F * side - easeOut * 0.12F * side, -0.32F, -0.72F + easeOut * 0.12F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((45.0F - easeOut * 70.0F) * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((-60.0F + easeInOut * 30.0F) * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F - easeInOut * 40.0F));
   }

   /** Dash: a quick straight thrust forward. */
   private static void transformDash(MatrixStack stack, float side, float easeOut) {
      stack.translate(0.56F * side - easeOut * 0.08F * side, -0.32F + easeOut * 0.06F, -0.72F - easeOut * 0.38F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45.0F * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-30.0F * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F + easeOut * 25.0F));
   }

   /** Tap: a small, fast downward tap from the blocking pose. */
   private static void transformTap(MatrixStack stack, float side, float easeOut) {
      stack.translate(0.0F, -easeOut * 0.08F, 0.0F);
      blockPose(stack, side);
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F - easeOut * 28.0F));
   }

   /** Inject: points forward and stabs in and out, like a syringe. */
   private static void transformInject(MatrixStack stack, float side, float easeOut) {
      stack.translate(0.5F * side, -0.36F - easeOut * 0.12F, -0.72F - easeOut * 0.28F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(40.0F * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100.0F + easeOut * 15.0F));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-easeOut * 20.0F * side));
   }

   /** Slap: the blade whips sideways flat across the screen. */
   private static void transformSlap(MatrixStack stack, float side, float easeInOut, float easeOut) {
      stack.translate(0.56F * side - easeInOut * 0.2F * side, -0.32F, -0.72F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((60.0F - easeOut * 95.0F) * side));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((-60.0F + easeOut * 50.0F) * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F - easeInOut * 15.0F));
   }

   /** Akrien: blocking pose with a twisting wobble on each swing (the classic 1.8 PvP animation). */
   private static void transformAkrien(MatrixStack stack, float side, float easeOut) {
      blockPose(stack, side);
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-60.0F));
      org.joml.Vector3f axis = new org.joml.Vector3f(easeOut / 2.0F, 1.0F, 4.0F).normalize();
      stack.multiply(RotationAxis.of(axis).rotationDegrees(-easeOut * 20.0F * side));
      stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-easeOut * 30.0F));
      stack.translate(-0.05F * easeOut * side, 0.0F, 0.0F);
   }

   private static void transformCustom(MatrixStack stack, float side, float progressEase) {
      float pAngle = VoidCyanClient.customSwingPitch * progressEase;
      float yAngle = VoidCyanClient.customSwingYaw * progressEase * side;
      float rAngle = VoidCyanClient.customSwingRoll * progressEase;
      stack.translate(side * 0.56F, -0.32F, -0.72F);
      if (pAngle != 0.0F) {
         stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pAngle));
      }

      if (yAngle != 0.0F) {
         stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yAngle));
      }

      if (rAngle != 0.0F) {
         stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rAngle));
      }
   }
}
