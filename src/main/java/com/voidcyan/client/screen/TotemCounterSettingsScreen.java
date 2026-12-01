package com.voidcyan.client.screen;

import com.voidcyan.client.module.PopTags;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class TotemCounterSettingsScreen extends BaseSettingsScreen {
   private static final int[] SAMPLE = {1, 2, 5};

   public TotemCounterSettingsScreen(Screen parent) {
      super(parent, "TotemCounter Settings");
   }

   @Override
   protected void buildSettings() {
      this.addSection("Pop Tags");
      this.addBoolean("Pop Tags", () -> PopTags.enabled, v -> PopTags.enabled = v);
      this.desc("Shows how many totems each player has popped, after the name above their head.");
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return 28;
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            var tr = MinecraftClient.getInstance().textRenderer;
            Text[] tags = new Text[SAMPLE.length];
            int total = 0;
            for (int i = 0; i < SAMPLE.length; i++) {
               tags[i] = Text.empty().append(Text.literal("Rival")).append(Text.literal(" ")).append(PopTags.suffix(SAMPLE[i]));
               total += tr.getWidth(tags[i]) + 4;
            }
            total += (SAMPLE.length - 1) * 10;
            int tx = x + (w - total) / 2;
            int ty = y + 8;
            for (Text t : tags) {
               int tw = tr.getWidth(t);
               ctx.fill(tx, ty - 1, tx + tw + 4, ty + 9, 0x40000000);
               ctx.drawText(tr, t, tx + 2, ty, 0xFFFFFFFF, false);
               tx += tw + 4 + 10;
            }
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });
      this.shownIf(() -> PopTags.enabled);
      this.addEnum("Style", PopTags.STYLES, () -> PopTags.style, v -> PopTags.style = v);
      this.shownIf(() -> PopTags.enabled);
      this.addEnum("Color", PopTags.COLORS, () -> PopTags.colorMode, v -> PopTags.colorMode = v);
      this.shownIf(() -> PopTags.enabled);
      this.desc("By Count goes from yellow to red as the count climbs.");
      this.addColorPicker("Custom Color", () -> PopTags.color & 0xFFFFFF, v -> PopTags.color = 0xFF000000 | v & 0xFFFFFF);
      this.shownIf(() -> PopTags.enabled && PopTags.colorMode == 1);
      this.addBoolean("Show On Yourself", () -> PopTags.showSelf, v -> PopTags.showSelf = v);
      this.shownIf(() -> PopTags.enabled);
      this.desc("Your own tag, seen in third person or Freelook.");
      this.addIntSliderFormatted("Clear After", 0, 300, () -> PopTags.resetAfter, v -> PopTags.resetAfter = v, v -> v == 0 ? "On death" : v + "s");
      this.shownIf(() -> PopTags.enabled);
      this.desc("How long a count stays with no new pops. Counts always clear when that player dies.");
   }
}
