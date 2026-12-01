package com.voidcyan.client.mixin;

import com.voidcyan.client.cosmetic.CosmeticSync;
import com.voidcyan.client.cosmetic.CosmeticTextures;
import com.voidcyan.client.cosmetic.Cosmetics;
import com.voidcyan.client.cosmetic.Loadout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wardrobe cape: swaps the cape (and elytra) texture of your player, and of other VoidCyan players wearing one. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class CosmeticCapeMixin {
   @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
   private void voidcyan$cosmeticCape(CallbackInfoReturnable<SkinTextures> cir) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (!client.isOnThread()) return;
      AbstractClientPlayerEntity self = (AbstractClientPlayerEntity)(Object)this;
      Loadout l = CosmeticSync.loadoutFor(self);
      if (l == null || l.cape < 0) return;
      SkinTextures skin = cir.getReturnValue();
      if (skin == null) return;
      // Someone else's Theme / Cape Maker cape is painted in their colors (sent through the relay)
      Identifier tex = self != client.player && (l.cape == Cosmetics.CAPE_CUSTOM || l.cape == Cosmetics.CAPE_THEME)
         ? CosmeticTextures.capeFor(l) : CosmeticTextures.cape(l.cape);
      AssetInfo.TextureAssetInfo cape = new AssetInfo.TextureAssetInfo(tex, tex);
      cir.setReturnValue(new SkinTextures(skin.body(), cape, cape, skin.model(), skin.secure()));
   }
}
