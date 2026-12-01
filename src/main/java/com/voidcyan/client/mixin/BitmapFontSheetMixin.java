package com.voidcyan.client.mixin;

import com.voidcyan.client.util.FontSheets;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.font.BitmapFont;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Skips a resource pack's font sheet that was drawn for another version's character grid (see FontSheets). */
@Mixin(BitmapFont.Loader.class)
public abstract class BitmapFontSheetMixin {
   @Shadow
   @Final
   private int[][] codepointGrid;

   @Redirect(
      method = "load",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/resource/ResourceManager;open(Lnet/minecraft/util/Identifier;)Ljava/io/InputStream;")
   )
   private InputStream voidcyan$fittingSheet(ResourceManager manager, Identifier id) throws IOException {
      int rows = this.codepointGrid.length;
      return FontSheets.open(manager, id, rows, rows == 0 ? 0 : this.codepointGrid[0].length);
   }
}
