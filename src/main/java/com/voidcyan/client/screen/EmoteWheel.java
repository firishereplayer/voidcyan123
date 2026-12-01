package com.voidcyan.client.screen;

import com.voidcyan.client.cosmetic.Emotes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The emote wheel: eight slots in a ring, each showing your own model playing its emote. Drawn by the wheel screen
 * (the emote key) and by the wardrobe's Emotes tab, which shows the same wheel so you see what you are setting up.
 */
public final class EmoteWheel {
   private final EntityRenderState[] states = new EntityRenderState[Emotes.SLOTS];
   private final float[] hover = new float[Emotes.SLOTS];

   /** The slot the mouse points at (by direction from the middle), or -1 over the hub or far outside. */
   public static int slotAt(double mx, double my, int cx, int cy, int r) {
      double dx = mx - cx, dy = my - cy, d = Math.sqrt(dx * dx + dy * dy);
      if (d < r * 0.3 || d > r + 16) return -1;
      int s = (int)Math.round(Math.atan2(dx, -dy) / (Math.PI / 4.0));
      return (s % Emotes.SLOTS + Emotes.SLOTS) % Emotes.SLOTS;
   }

   /**
    * Draws the wheel. selected = a slot to mark (the wardrobe's picked slot), or -1; ek = GUI pixels per unit of the
    * space this is drawn in (models ignore the GUI matrix). Returns the slot under the mouse, or -1.
    */
   public int draw(DrawContext c, TextRenderer tr, int cx, int cy, int r, double mx, double my, int a, int primary, int selected, float ek, float dt) {
      primary &= 0xFFFFFF;
      int hovered = slotAt(mx, my, cx, cy, r);
      GuiStyle.roundedRect(c, cx - r - 6, cy - r - 6, r * 2 + 12, r * 2 + 12, r + 6, (int)(a * 0.45F) << 24 | GuiStyle.pal(0x0B0810));
      GuiStyle.roundedOutline(c, cx - r - 6, cy - r - 6, r * 2 + 12, r * 2 + 12, r + 6, (int)(a * 0.35F) << 24 | primary);
      int p = Math.max(24, Math.round(0.553F * r - 2.0F));
      float d = r - p / 2.0F;
      for (int i = 0; i < Emotes.SLOTS; i++) {
         double th = i * Math.PI / 4.0;
         boolean hov = i == hovered;
         this.hover[i] += ((hov ? 1.0F : 0.0F) - this.hover[i]) * (1.0F - (float)Math.exp(-dt * 18.0F));
         float hv = this.hover[i];
         int grow = Math.round(hv * 3.0F), q = p + grow * 2;
         int x0 = Math.round(cx + (float)Math.sin(th) * (d + hv * 3.0F) - q / 2.0F), y0 = Math.round(cy - (float)Math.cos(th) * (d + hv * 3.0F) - q / 2.0F);
         GuiStyle.roundedRect(c, x0, y0, q, q, 9, (int)(a * (0.7F + hv * 0.1F)) << 24 | GuiStyle.blend(GuiStyle.pal(0x16111F), primary, hv * 0.35F));
         boolean sel = i == selected;
         GuiStyle.roundedOutline(c, x0, y0, q, q, 9, sel ? a << 24 | 0xFFFFFF : (int)(a * (0.16F + hv * 0.84F)) << 24 | (hv > 0.02F ? primary : 0xFFFFFF));
         if (sel) GuiStyle.roundedOutline(c, x0 - 1, y0 - 1, q + 2, q + 2, 10, (int)(a * 0.6F) << 24 | primary);
         // The slot's number, small, in its corner
         small(c, tr, String.valueOf(i + 1), x0 + 5, y0 + 4, Math.max(0.6F, Math.min(0.85F, q / 80.0F)), false, (int)(a * 0.5F) << 24 | 0xFFFFFF);
         int emote = Emotes.wheel[i];
         if (emote < 0 || emote >= Emotes.NAMES.length) {
            GuiStyle.textCentered(c, tr, "+", x0 + q / 2, y0 + q / 2 - 4, (int)(a * 0.3F) << 24 | 0xFFFFFF);
            continue;
         }
         // Bigger slots get bigger names (and room for them under the model)
         float ls = Math.max(0.62F, Math.min(0.9F, q / 72.0F));
         String name = Emotes.NAMES[emote], l1 = name, l2 = null;
         float sc = Math.min(ls, (q - 6) / (float)Math.max(1, tr.getWidth(name)));
         // Too long for one line: split at the space nearest the middle if that reads bigger
         int mid = name.length() / 2, sp = -1;
         for (int k = 0; k < name.length(); k++) if (name.charAt(k) == ' ' && (sp < 0 || Math.abs(k - mid) < Math.abs(sp - mid))) sp = k;
         if (sp > 0 && sc < ls * 0.9F) {
            String a1 = name.substring(0, sp), a2 = name.substring(sp + 1);
            float sc2 = Math.min(ls, (q - 6) / (float)Math.max(1, Math.max(tr.getWidth(a1), tr.getWidth(a2))));
            if (sc2 > sc) {
               l1 = a1;
               l2 = a2;
               sc = sc2;
            }
         }
         int line = Math.round(8 * sc) + 1, lh = (l2 != null ? line * 2 : line) + 1;
         this.states[i] = model(c, this.states[i], emote, x0 + 2, y0 + 2, x0 + q - 2, y0 + q - lh - 2, (q - lh - 8) / 2.35F, 28.0F, com.voidcyan.client.VoidCyanClient.tiltedGuis ? -0.2F : 0.0F, ek);
         small(c, tr, l1, x0 + q / 2, y0 + q - lh, sc, true, a << 24 | 0xFFFFFF);
         if (l2 != null) small(c, tr, l2, x0 + q / 2, y0 + q - lh + line, sc, true, a << 24 | 0xFFFFFF);
      }
      // The hub: what you are pointing at
      int hr = Math.round(r * 0.27F);
      GuiStyle.roundedRect(c, cx - hr, cy - hr, hr * 2, hr * 2, hr, (int)(a * 0.8F) << 24 | GuiStyle.pal(0x16111F));
      GuiStyle.roundedOutline(c, cx - hr, cy - hr, hr * 2, hr * 2, hr, (int)(a * 0.5F) << 24 | primary);
      int he = hovered >= 0 ? Emotes.wheel[hovered] : -1;
      String label = hovered < 0 ? "Emotes" : he < 0 || he >= Emotes.NAMES.length ? "Empty" : Emotes.NAMES[he];
      int sp = label.indexOf(' ');
      float fit = hr * 2 - 8, hs = Math.max(0.75F, Math.min(1.0F, hr / 30.0F));
      if (sp > 0 && tr.getWidth(label) * hs > fit) {
         String l1 = label.substring(0, sp), l2 = label.substring(sp + 1);
         float sc = Math.min(hs, fit / Math.max(tr.getWidth(l1), tr.getWidth(l2)));
         small(c, tr, l1, cx, cy - Math.round(9 * sc), sc, true, a << 24 | 0xFFFFFF);
         small(c, tr, l2, cx, cy + 1, sc, true, a << 24 | 0xFFFFFF);
      } else {
         float sc = Math.min(hs, fit / Math.max(1, tr.getWidth(label)));
         small(c, tr, label, cx, cy - Math.round(4 * sc), sc, true, hovered < 0 ? (int)(a * 0.6F) << 24 | 0xFFFFFF : a << 24 | 0xFFFFFF);
      }
      return hovered;
   }

   private static void small(DrawContext c, TextRenderer tr, String s, int x, int y, float scale, boolean centered, int argb) {
      c.getMatrices().pushMatrix();
      c.getMatrices().translate(x, y);
      c.getMatrices().scale(scale, scale);
      if (centered) GuiStyle.textCentered(c, tr, s, 0, 0, argb);
      else GuiStyle.text(c, tr, s, 0, 0, argb);
      c.getMatrices().popMatrix();
   }

   /**
    * Your model playing an emote on a loop, centered in a box (its feet 0.9 blocks under the middle). Each preview
    * needs its own render state, so pass back what this returns the next frame. size = pixels per block.
    */
   @SuppressWarnings({"unchecked", "rawtypes"})
   public static EntityRenderState model(DrawContext c, EntityRenderState st, int emote, int x1, int y1, int x2, int y2, float size, float yawDeg, float tiltRad, float ek) {
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         ClientPlayerEntity pl = mc.player;
         if (pl == null) return st;
         EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(pl);
         if (st == null) st = r.createRenderState();
         r.updateRenderState(pl, st, 1.0F);
         st.light = 15728880;
         st.shadowPieces.clear();
         st.outlineColor = 0;
         st.displayName = null;
         if (st instanceof LivingEntityRenderState l) {
            l.bodyYaw = 180.0F + yawDeg;
            l.relativeHeadYaw = 0.0F;
            l.pitch = 0.0F;
            l.deathTime = 0.0F;
            l.hurt = false;
            l.width /= l.baseScale;
            l.height /= l.baseScale;
            l.baseScale = 1.0F;
         }
         if (st instanceof PlayerEntityRenderState ps) {
            ps.limbSwingAmplitude = 0.0F;
            ps.handSwingProgress = 0.0F;
            ps.isUsingItem = false;
            ps.isInSneakingPose = false;
            ps.sneaking = false;
         }
         Emotes.preview(st, emote);
         Vector3f t = new Vector3f(0.0F, st.height / 2.0F + 0.0625F, 0.0F);
         Quaternionf tilt = new Quaternionf().rotateX(tiltRad);
         c.addEntity(st, Math.max(1, Math.round(size * ek)), t, new Quaternionf().rotateZ((float)Math.PI).mul(tilt), tilt,
            Math.round(x1 * ek), Math.round(y1 * ek), Math.round(x2 * ek), Math.round(y2 * ek));
      } catch (Throwable ignored) {
      }
      return st;
   }
}
