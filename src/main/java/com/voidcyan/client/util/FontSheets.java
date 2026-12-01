package com.voidcyan.client.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Resource packs made for older versions sometimes ship a font sheet drawn for an older character grid (an accented.png
 * with 26 rows where 1.21 expects 75): every glyph on it is then cut from the wrong spot, so letters like Ü, é or ñ come
 * out as random bars and boxes. A sheet whose size doesn't fit the grid is skipped for the next pack's (or vanilla's) copy.
 */
public final class FontSheets {
   private static final Logger LOGGER = LogManager.getLogger("VoidCyan");

   private FontSheets() {
   }

   public static InputStream open(ResourceManager manager, Identifier id, int rows, int cols) throws IOException {
      if (rows <= 0 || cols <= 0) return manager.open(id);
      // Lowest priority first, so the top pack's copy is last
      List<Resource> all = manager.getAllResources(id);
      if (all.size() < 2) return manager.open(id);
      for (int i = all.size() - 1; i >= 0; i--) {
         Resource r = all.get(i);
         byte[] data;
         try (InputStream in = r.getInputStream()) {
            data = in.readAllBytes();
         } catch (IOException e) {
            continue;
         }
         int[] size = pngSize(data);
         if (size == null || size[0] % cols == 0 && size[1] % rows == 0) {
            if (i != all.size() - 1) {
               LOGGER.info("Font sheet {} in pack {} doesn't fit this version's layout; using the one from {}", id, all.get(all.size() - 1).getPackId(), r.getPackId());
            }
            return new ByteArrayInputStream(data);
         }
      }
      return manager.open(id);
   }

   /** Width and height from a PNG's header, or null if it isn't a PNG. */
   private static int[] pngSize(byte[] d) {
      if (d.length < 24 || (d[0] & 255) != 0x89 || d[1] != 'P' || d[2] != 'N' || d[3] != 'G') return null;
      return new int[]{int32(d, 16), int32(d, 20)};
   }

   private static int int32(byte[] d, int at) {
      return (d[at] & 255) << 24 | (d[at + 1] & 255) << 16 | (d[at + 2] & 255) << 8 | d[at + 3] & 255;
   }
}
