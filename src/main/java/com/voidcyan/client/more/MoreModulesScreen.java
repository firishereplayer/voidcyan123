package com.voidcyan.client.more;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.screen.BaseSettingsScreen;
import com.voidcyan.client.screen.EditHudScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** The settings page of one of the {@link MoreModules}, built from its declared options. */
public final class MoreModulesScreen extends BaseSettingsScreen {
   private final int module;

   public MoreModulesScreen(Screen parent, int module) {
      super(parent, MoreModules.NAMES[module] + " Settings");
      this.module = module;
   }

   @Override
   protected void buildSettings() {
      int m = this.module;
      if (MoreModules.previewHeight(m) > 0) {
         this.addCustom(new BaseSettingsScreen.CustomRow() {
            @Override
            public int height() {
               return Math.max(30, MoreModules.previewHeight(m));
            }

            @Override
            public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
               MoreModules.preview(ctx, m, x, y, w, this.height() - 4);
            }

            @Override
            public boolean click(double mx, double my, int x, int y, int w) {
               return false;
            }
         });
      }

      for (Opt o : Opt.ALL) {
         if (o.module != m) continue;
         switch (o.type) {
            case Opt.BOOL -> this.addBoolean(o.label, o::b, v -> o.set(v ? 1 : 0));
            case Opt.INT -> {
               if (o.format != null) this.addIntSliderFormatted(o.label, (int)o.min, (int)o.max, o::i, v -> o.set(v), o.format);
               else this.addIntSlider(o.label, (int)o.min, (int)o.max, o::i, v -> o.set(v));
            }
            case Opt.FLOAT -> this.addSlider(o.label, o.min, o.max, o::f, v -> o.set(v));
            case Opt.COLOR -> this.addColorPicker(o.label, o::i, v -> o.v = v & 0xFFFFFF);
            case Opt.ENUM -> this.addEnum(o.label, o.choices, o::i, v -> o.set(v));
            case Opt.TEXT -> this.addInputField(o.label, o::s, v -> o.text = v);
            case Opt.SECTION -> this.addSection(o.label);
            case Opt.BUTTON -> this.addButton(o.label, o.s(), () -> {
               if (o.action != null) o.action.run();
            });
            default -> {
               continue;
            }
         }
         if (o.desc != null) this.desc(o.desc);
         if (o.shown != null) this.shownIf(o.shown);
      }

      Pos p = MoreModules.posOf(m);
      if (p != null) {
         this.addSection("Position & Size");
         this.addSlider("Size", 0.3F, 4.0F, p::scale, v -> p.setScale(v));
         this.addButton("Move it on screen", "Edit HUD", () -> this.client.setScreen(new EditHudScreen(this)));
         this.addButton("Position", "Reset", () -> {
            p.reset();
            VoidCyanClient.saveConfig();
         });
      }
      this.addSection("Reset");
      this.addButton("Every setting of this module", "Reset", () -> {
         MoreModules.resetOptions(m);
         VoidCyanClient.saveConfig();
         this.clearAndInit();
      });
   }
}
