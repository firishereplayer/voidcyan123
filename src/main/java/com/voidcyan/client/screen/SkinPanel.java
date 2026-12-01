package com.voidcyan.client.screen;

import com.voidcyan.client.cosmetic.SkinChanger;
import com.voidcyan.client.util.GuiScaleManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** Extras > Skins: the Skin Changer. A live 3D preview on the left, the ways to pick a skin on the right. */
public final class SkinPanel {
   private record Hit(int x, int y, int w, int h, Runnable run) {
   }

   private static final int FACE = 24, GAP = 6;

   private final List<Hit> hits = new ArrayList<>();
   private String input = "";
   private boolean focused;
   private List<String> files = List.of();
   private long filesAt;
   /** A saved skin whose delete button was clicked once (click again to delete). */
   private String armedDelete;

   public boolean typing() {
      return this.focused;
   }

   private void refreshFiles(boolean now) {
      if (now || System.currentTimeMillis() - this.filesAt > 3000L) {
         this.files = SkinChanger.files();
         this.filesAt = System.currentTimeMillis();
      }
   }

   public void render(DrawContext c, TextRenderer tr, int x, int y, int w, int bottom, int mouseX, int mouseY, float alpha) {
      this.hits.clear();
      int a = (int)(alpha * 255.0F);
      if (a < 12) return;
      int primary = GuiLook.accent() & 0xFFFFFF;
      MinecraftClient mc = MinecraftClient.getInstance();
      this.refreshFiles(false);

      GuiStyle.text(c, tr, "Skin Changer", x, y + 2, a << 24 | 0xFFFFFF);
      small(c, tr, "Wear any skin. Only you see it.", x + tr.getWidth("Skin Changer") + 8, y + 4, (int)(a * 0.45F) << 24 | 0xFFFFFF);
      int top = y + 18, h = Math.max(230, bottom - top - 6);

      // ---- the preview ----
      int pw = Math.min(150, w / 3);
      GuiStyle.roundedRect(c, x, top, pw, h, 8, (int)(a * 0.55F) << 24 | GuiStyle.pal(0x0D0A14));
      c.fillGradient(x + 2, top + 2, x + pw - 2, top + h - 2, 0, (int)(a * 0.22F) << 24 | primary);
      GuiStyle.roundedOutline(c, x, top, pw, h, 8, (int)(a * 0.3F) << 24 | primary);
      int pillY = top + h - 26;
      if (mc.player != null) {
         float ek = GuiScaleManager.renderScale();
         int size = Math.min(88, Math.round((pillY - top - 16) / 2.4F));
         c.enableScissor(x + 1, top + 1, x + pw - 1, pillY - 2);
         InventoryScreen.drawEntity(c, Math.round((x + 6) * ek), Math.round((top + 8) * ek), Math.round((x + pw - 6) * ek), Math.round((pillY - 6) * ek),
            Math.max(1, Math.round(size * ek)), 0.0625F, mouseX * ek, mouseY * ek, mc.player);
         c.disableScissor();
      }
      // Arms: classic or slim
      int bw = (pw - 20) / 2;
      for (int i = 0; i < 2; i++) {
         boolean sel = (i == 1) == SkinChanger.slim;
         int bx = x + 8 + i * (bw + 4);
         boolean hov = GuiStyle.inRect(mouseX, mouseY, bx, pillY, bw, 18);
         GuiStyle.roundedRect(c, bx, pillY, bw, 18, 7, (int)(a * (sel ? 0.9F : hov ? 0.35F : 0.18F)) << 24 | (sel ? primary : 0xFFFFFF));
         GuiStyle.textCentered(c, tr, i == 0 ? "Classic" : "Slim", bx + bw / 2, pillY + 5, a << 24 | 0xFFFFFF);
         boolean s = i == 1;
         this.hits.add(new Hit(bx, pillY, bw, 18, () -> SkinChanger.setSlim(s)));
      }

      // ---- the controls ----
      int rx = x + pw + 12, rw = w - pw - 12, ry = top;
      boolean hovRow = GuiStyle.inRect(mouseX, mouseY, rx, ry, rw, 24);
      GuiStyle.roundedRect(c, rx, ry, rw, 24, 6, (int)(a * (hovRow ? 0.12F : 0.06F)) << 24 | 0xFFFFFF);
      GuiStyle.text(c, tr, "Use Skin Changer", rx + 8, ry + 8, a << 24 | 0xFFFFFF);
      GuiStyle.toggleSwitch(c, rx + rw - 44, ry + 4, 36, 16, SkinChanger.enabled, SkinChanger.enabled ? 1.0F : 0.0F, 0xFF000000 | primary, alpha);
      this.hits.add(new Hit(rx, ry, rw, 24, () -> {
         SkinChanger.enabled = !SkinChanger.enabled;
         com.voidcyan.client.VoidCyanClient.saveConfig();
      }));
      ry += 28;
      String st = !SkinChanger.status.isEmpty() ? SkinChanger.status
         : SkinChanger.enabled && !SkinChanger.source.isEmpty() ? "Wearing " + describe(SkinChanger.source) : "Wearing your own skin";
      small(c, tr, st, rx + 2, ry, (int)(a * 0.6F) << 24 | 0xFFFFFF);
      // A skin loaded by name can be saved for good
      if (SkinChanger.canSaveCurrent()) {
         int sw = tr.getWidth("Save to My Skins") + 12;
         boolean hovSave = GuiStyle.inRect(mouseX, mouseY, rx + rw - sw, ry - 3, sw, 14);
         GuiStyle.roundedRect(c, rx + rw - sw, ry - 3, sw, 14, 5, (int)(a * (hovSave ? 1.0F : 0.8F)) << 24 | primary);
         small(c, tr, "Save to My Skins", rx + rw - sw + 6, ry, a << 24 | 0xFFFFFF);
         this.hits.add(new Hit(rx + rw - sw, ry - 3, sw, 14, () -> {
            SkinChanger.saveCurrent();
            this.refreshFiles(true);
         }));
      }
      ry += 12;

      // A player's name
      label(c, tr, "Load a player's skin", rx, ry, a);
      ry += 12;
      int fw = rw - 60;
      GuiStyle.roundedRect(c, rx, ry, fw, 20, 6, (int)(a * 0.5F) << 24 | GuiStyle.pal(0x0B0810));
      GuiStyle.roundedOutline(c, rx, ry, fw, 20, 6, (int)(a * (this.focused ? 0.8F : 0.25F)) << 24 | (this.focused ? primary : 0xFFFFFF));
      boolean caret = this.focused && System.currentTimeMillis() / 500L % 2L == 0L;
      if (this.input.isEmpty() && !this.focused) GuiStyle.text(c, tr, "Type a name...", rx + 7, ry + 6, (int)(a * 0.35F) << 24 | 0xFFFFFF);
      else GuiStyle.text(c, tr, this.input + (caret ? "_" : ""), rx + 7, ry + 6, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(rx, ry, fw, 20, () -> this.focused = true));
      boolean busy = SkinChanger.loading(this.input);
      boolean hovLoad = GuiStyle.inRect(mouseX, mouseY, rx + fw + 6, ry, 54, 20);
      GuiStyle.roundedRect(c, rx + fw + 6, ry, 54, 20, 6, (int)(a * (hovLoad ? 1.0F : 0.8F)) << 24 | primary);
      GuiStyle.textCentered(c, tr, busy ? "..." : "Load", rx + fw + 33, ry + 6, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(rx + fw + 6, ry, 54, 20, this::load));
      ry += 28;

      // Recent names
      String hovered = null;
      int perRow = Math.max(1, (rw + GAP) / (FACE + GAP));
      if (!SkinChanger.RECENT.isEmpty()) {
         label(c, tr, "Recent", rx, ry, a);
         ry += 12;
         for (int i = 0; i < Math.min(perRow, SkinChanger.RECENT.size()); i++) {
            String n = SkinChanger.RECENT.get(i);
            int fx = rx + i * (FACE + GAP);
            String h2 = this.face(c, tr, SkinChanger.texture("user:" + n), fx, ry, "user:" + n, n, mouseX, mouseY, a, primary, () -> SkinChanger.fetch(n, true));
            if (h2 != null) hovered = h2;
         }
         ry += FACE + 10;
      }

      // The default skins
      label(c, tr, "Default skins", rx, ry, a);
      ry += 12;
      for (int i = 0; i < SkinChanger.DEFAULTS.length; i++) {
         String d = SkinChanger.DEFAULTS[i];
         int col = i % perRow, row = i / perRow;
         int fx = rx + col * (FACE + GAP), fy = ry + row * (FACE + GAP);
         String name = Character.toUpperCase(d.charAt(0)) + d.substring(1);
         String h2 = this.face(c, tr, SkinChanger.texture("default:" + d), fx, fy, "default:" + d, name, mouseX, mouseY, a, primary,
            () -> SkinChanger.wear("default:" + d));
         if (h2 != null) hovered = h2;
      }
      ry += ((SkinChanger.DEFAULTS.length - 1) / perRow + 1) * (FACE + GAP) + 4;

      // Saved skins: uploaded ones and ones saved from a name, kept for good
      label(c, tr, "My skins (" + this.files.size() + ")", rx, ry, a);
      int obw = tr.getWidth("Folder") + 12, ubw = tr.getWidth(SkinChanger.picking() ? "Picking..." : "+ Upload") + 14;
      int ux = rx + rw - obw - 4 - ubw;
      boolean hovUp = GuiStyle.inRect(mouseX, mouseY, ux, ry - 3, ubw, 14);
      GuiStyle.roundedRect(c, ux, ry - 3, ubw, 14, 5, (int)(a * (hovUp ? 1.0F : 0.8F)) << 24 | primary);
      small(c, tr, SkinChanger.picking() ? "Picking..." : "+ Upload", ux + 7, ry, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(ux, ry - 3, ubw, 14, SkinChanger::upload));
      boolean hovOpen = GuiStyle.inRect(mouseX, mouseY, rx + rw - obw, ry - 3, obw, 14);
      GuiStyle.roundedRect(c, rx + rw - obw, ry - 3, obw, 14, 5, (int)(a * (hovOpen ? 0.35F : 0.18F)) << 24 | 0xFFFFFF);
      small(c, tr, "Folder", rx + rw - obw + 6, ry, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(rx + rw - obw, ry - 3, obw, 14, () -> {
         this.refreshFiles(true);
         Util.getOperatingSystem().open(SkinChanger.folder().toFile());
      }));
      ry += 14;
      if (this.files.isEmpty()) {
         small(c, tr, "No saved skins yet: press + Upload to add some", rx + 2, ry + 2, (int)(a * 0.45F) << 24 | 0xFFFFFF);
         ry += 16;
      } else {
         int rows = Math.max(1, Math.min(3, (bottom - 30 - ry) / (FACE + GAP)));
         int shown = Math.min(this.files.size(), perRow * rows);
         for (int i = 0; i < shown; i++) {
            String f = this.files.get(i);
            int fx = rx + i % perRow * (FACE + GAP), fy = ry + i / perRow * (FACE + GAP);
            // The little x on a hovered skin deletes it (click twice)
            boolean hovFace = GuiStyle.inRect(mouseX, mouseY, fx - 2, fy - 2, FACE + 4, FACE + 4);
            boolean armed = f.equals(this.armedDelete);
            if (hovFace || armed) this.hits.add(0, new Hit(fx + FACE - 7, fy - 3, 10, 10, () -> {
               if (f.equals(this.armedDelete)) {
                  SkinChanger.delete(f);
                  this.armedDelete = null;
                  this.refreshFiles(true);
               } else {
                  this.armedDelete = f;
               }
            }));
            String h2 = this.face(c, tr, SkinChanger.texture("file:" + f), fx, fy, "file:" + f, armed ? "Click x again to delete" : SkinChanger.display(f),
               mouseX, mouseY, a, primary, () -> {
                  this.armedDelete = null;
                  SkinChanger.wear("file:" + f);
               });
            if (h2 != null) hovered = h2;
            if (hovFace || armed) {
               GuiStyle.roundedRect(c, fx + FACE - 7, fy - 3, 10, 10, 4, a << 24 | (armed ? 0xE0303A : 0x303040));
               GuiStyle.textCentered(c, tr, "x", fx + FACE - 2, fy - 2, a << 24 | 0xFFFFFF);
            }
         }
         if (this.files.size() > shown) small(c, tr, "+" + (this.files.size() - shown) + " more in the folder", rx + 2, ry + rows * (FACE + GAP), (int)(a * 0.45F) << 24 | 0xFFFFFF);
         ry += ((shown - 1) / perRow + 1) * (FACE + GAP) + (this.files.size() > shown ? 12 : 4);
      }

      // Back to your own skin
      boolean hovReset = GuiStyle.inRect(mouseX, mouseY, rx, ry, rw, 18);
      GuiStyle.roundedRect(c, rx, ry, rw, 18, 6, (int)(a * (hovReset ? 0.3F : 0.14F)) << 24 | 0xFFFFFF);
      GuiStyle.textCentered(c, tr, "Use My Own Skin", rx + rw / 2, ry + 5, a << 24 | 0xFFFFFF);
      this.hits.add(new Hit(rx, ry, rw, 18, () -> {
         SkinChanger.enabled = false;
         SkinChanger.status = "";
         com.voidcyan.client.VoidCyanClient.saveConfig();
      }));

      if (hovered != null) {
         int tw = tr.getWidth(hovered) + 10;
         int tx = Math.min(mouseX + 8, x + w - tw), ty = mouseY - 16;
         GuiStyle.roundedRect(c, tx, ty, tw, 13, 5, (int)(a * 0.9F) << 24 | 0x111111);
         GuiStyle.text(c, tr, hovered, tx + 5, ty + 3, a << 24 | 0xFFFFFF);
      }
   }

   /** A face button; returns its name when hovered. */
   private String face(DrawContext c, TextRenderer tr, Identifier tex, int fx, int fy, String src, String name, int mouseX, int mouseY, int a, int primary,
                       Runnable pick) {
      boolean worn = SkinChanger.enabled && SkinChanger.source.equalsIgnoreCase(src);
      boolean hov = GuiStyle.inRect(mouseX, mouseY, fx - 2, fy - 2, FACE + 4, FACE + 4);
      GuiStyle.roundedRect(c, fx - 2, fy - 2, FACE + 4, FACE + 4, 5, (int)(a * (worn ? 0.9F : hov ? 0.35F : 0.12F)) << 24 | (worn ? primary : 0xFFFFFF));
      if (tex != null) PlayerSkinDrawer.draw(c, tex, fx, fy, FACE, true, false, a << 24 | 0xFFFFFF);
      else GuiStyle.textCentered(c, tr, "...", fx + FACE / 2, fy + 8, (int)(a * 0.6F) << 24 | 0xFFFFFF);
      this.hits.add(new Hit(fx - 2, fy - 2, FACE + 4, FACE + 4, pick));
      return hov ? name : null;
   }

   private static void label(DrawContext c, TextRenderer tr, String s, int x, int y, int a) {
      small(c, tr, s.toUpperCase(), x + 2, y, (int)(a * 0.55F) << 24 | 0xFFFFFF);
   }

   private static void small(DrawContext c, TextRenderer tr, String s, int x, int y, int col) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(0.75F, 0.75F);
      GuiStyle.text(c, tr, s, 0, 0, col);
      c.getMatrices().popMatrix();
   }

   private static String describe(String src) {
      int i = src.indexOf(':');
      String v = i < 0 ? src : src.substring(i + 1);
      if (src.startsWith("default:")) return Character.toUpperCase(v.charAt(0)) + v.substring(1) + " (default skin)";
      if (src.startsWith("user:")) return v + "'s skin";
      return v;
   }

   private void load() {
      this.focused = false;
      if (!this.input.isBlank()) SkinChanger.fetch(this.input, true);
   }

   public boolean click(double mx, double my) {
      this.focused = false;
      for (Hit h : this.hits) {
         if (GuiStyle.inRect(mx, my, h.x(), h.y(), h.w(), h.h())) {
            h.run().run();
            return true;
         }
      }
      return false;
   }

   public boolean keyPressed(int key, int mods) {
      if (!this.focused) return false;
      switch (key) {
         case GLFW.GLFW_KEY_ESCAPE -> this.focused = false;
         case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> this.load();
         case GLFW.GLFW_KEY_BACKSPACE -> {
            if (!this.input.isEmpty()) this.input = (mods & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : this.input.substring(0, this.input.length() - 1);
         }
         case GLFW.GLFW_KEY_V -> {
            if ((mods & GLFW.GLFW_MOD_CONTROL) != 0) {
               for (char ch : MinecraftClient.getInstance().keyboard.getClipboard().trim().toCharArray()) this.type(ch);
            }
         }
         default -> {
         }
      }
      return true;
   }

   public boolean charTyped(int codepoint) {
      if (!this.focused) return false;
      this.type(codepoint);
      return true;
   }

   private void type(int ch) {
      if (this.input.length() < 16 && (Character.isLetterOrDigit(ch) && ch < 128 || ch == '_')) this.input += (char)ch;
   }

   /** Dev visual test. */
   void uiTestInput(String s) {
      this.input = s;
   }
}
