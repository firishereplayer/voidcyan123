package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * The "Deck" layout of the Cards GUI: brand, search and round buttons along the top, the category name on the left, a
 * fanned row of cards in the middle (the front one is the one you act on), arrows with a progress bar under it and a
 * dock of category buttons at the bottom. Everything is laid out on a 690 x 381 canvas that is scaled to the screen.
 */
final class CardsDeck {
   private static final float BASE_W = 690.0F, BASE_H = 381.0F;
   private static final int CW = 107, CH = 145, CR = 9;
   /** Center distance, size and dimming of the card 0, 1, 2, 3 and 4 places away from the front one. */
   private static final float[] OFF = {0.0F, 108.0F, 178.0F, 243.0F, 300.0F};
   private static final float[] SIZE = {1.0F, 0.84F, 0.75F, 0.72F, 0.7F};
   private static final float[] DIM = {0.0F, 0.2F, 0.42F, 0.6F, 0.75F};
   private static final String[] TAGS = {"every module · one deck", "combat · fights and pvp", "items · inventory and gear",
      "world · look and feel", "hud · on-screen info", "player · you and your moves"};
   static final String HINT = "Esc closes · arrows browse · Space toggles · Enter opens settings";

   private final CardsGuiScreen g;
   private final DrawContext c;
   private final float k, w, h, op;
   private final int acc, deep, onDeep, bg, surf, txt;
   /** Where local drawing sits: canvas = o + local * os. */
   private float ox, oy, os = 1.0F;

   private CardsDeck(CardsGuiScreen g, DrawContext c) {
      this.g = g;
      this.c = c;
      int vw = Math.max(1, g.viewW()), vh = Math.max(1, g.vh);
      this.k = MathHelper.clamp(Math.min(vw / BASE_W, vh / BASE_H), 0.55F, 1.8F);
      this.w = vw / this.k;
      this.h = vh / this.k;
      this.op = g.open;
      this.acc = g.accent();
      this.deep = AltGuiScreen.mix(this.acc, 0x000000, 0.22F);
      this.onDeep = lum(this.deep) > 0.66F ? 0x111317 : 0xFFFFFF;
      this.bg = CardsLook.background & 0xFFFFFF;
      this.surf = g.surface();
      this.txt = g.textRgb();
   }

   static void draw(CardsGuiScreen g, DrawContext c, List<AltGuiScreen.Row> list) {
      new CardsDeck(g, c).run(list);
   }

   private static float lum(int rgb) {
      return (0.299F * (rgb >> 16 & 0xFF) + 0.587F * (rgb >> 8 & 0xFF) + 0.114F * (rgb & 0xFF)) / 255.0F;
   }

   private static int a(int rgb, float alpha) {
      return AltGuiScreen.a(rgb, alpha);
   }

   private static int mix(int x, int y, float t) {
      return AltGuiScreen.mix(x, y, t);
   }

   private static int r(float v) {
      return Math.round(v);
   }

   // ---- Canvas to screen ----
   private int vx(float lx) {
      return Math.round((this.ox + lx * this.os) * this.k);
   }

   private int vy(float ly) {
      return Math.round((this.oy + ly * this.os) * this.k);
   }

   private int vs(float l) {
      return Math.max(1, Math.round(l * this.os * this.k));
   }

   private void zone(float x, float y, float zw, float zh, Runnable left, Runnable right) {
      this.g.zone(this.vx(x), this.vy(y), this.vs(zw), this.vs(zh), left, right);
   }

   private boolean hover(float x, float y, float zw, float zh) {
      return this.g.hover(this.vx(x), this.vy(y), this.vs(zw), this.vs(zh));
   }

   private void canvas() {
      this.ox = 0.0F;
      this.oy = 0.0F;
      this.os = 1.0F;
   }

   /** Text at a size, x is its left edge. */
   private void text(String s, float x, float y, float sc, int argb) {
      this.g.textS(this.c, s, x, y, sc, argb);
   }

   private void textC(String s, float cx, float y, float sc, int argb) {
      this.g.textS(this.c, s, cx - this.g.tw(s) * sc / 2.0F, y, sc, argb);
   }

   /** A straight stroke of thickness t from one point to another. */
   private void line(float x1, float y1, float x2, float y2, float t, int argb) {
      float dx = x2 - x1, dy = y2 - y1, len = (float)Math.sqrt(dx * dx + dy * dy);
      this.c.getMatrices().pushMatrix();
      this.c.getMatrices().translate(x1, y1);
      this.c.getMatrices().rotate((float)Math.atan2(dy, dx));
      this.c.getMatrices().scale(0.25F, 0.25F);
      int th = Math.max(1, r(t * 2.0F));
      this.c.fill(-th, -th, r(len * 4.0F) + th, th, argb);
      this.c.getMatrices().popMatrix();
   }

   // ---- Whole screen ----
   private void run(List<AltGuiScreen.Row> list) {
      int n = list.size();
      this.c.getMatrices().pushMatrix();
      this.c.getMatrices().scale(this.k, this.k);
      this.canvas();

      // Accent light in the corners on top of the backdrop
      GuiParticles.glow(this.c, 0.0F, 0.0F, 260.0F, a(this.acc, 0.09F * this.op));
      GuiParticles.glow(this.c, this.w, this.h, 280.0F, a(this.acc, 0.06F * this.op));

      this.topBar();
      boolean head = this.header(n);

      float rise = (1.0F - this.op) * 12.0F;
      float dockTop = this.h - 8.5F - 36.0F;
      float hintY = dockTop - 44.0F;
      float arrowsCy = hintY - 15.5F;
      float cardBottom = arrowsCy - 23.0F;
      float areaTop = head ? 98.0F : 44.0F;
      float fit = MathHelper.clamp((cardBottom - areaTop) / CH, 0.55F, 1.0F);
      float cy = cardBottom - CH * fit / 2.0F + rise;

      if (n == 0) {
         String q = this.g.fit(this.g.search.trim(), 200);
         this.textC("No modules match \"" + q + "\"", this.w / 2.0F, cy - 10.0F, 1.0F, a(this.txt, this.op));
         this.textC("Press Esc to clear the search", this.w / 2.0F, cy + 4.0F, 0.8F, a(mix(this.bg, this.txt, 0.5F), this.op));
      } else {
         // How far the side cards may spread before leaving the screen
         float spread = Math.min(1.0F, (this.w / 2.0F - 16.0F) / ((OFF[3] + CW * SIZE[3] / 2.0F) * fit));
         float pos = this.g.pos;
         List<Integer> order = new ArrayList<>();
         for (int i = Math.max(0, (int)Math.floor(pos) - 4); i <= Math.min(n - 1, (int)Math.ceil(pos) + 4); i++) order.add(i);
         order.sort((p, q) -> Float.compare(Math.abs(q - pos), Math.abs(p - pos)));
         for (int i : order) this.card(list.get(i), i, i - pos, this.w / 2.0F, cy, fit, spread);
         this.canvas();
         this.footer(n, arrowsCy + rise, hintY + rise);
      }
      this.canvas();
      this.dock(dockTop + rise);
      this.canvas();
      this.c.getMatrices().popMatrix();
   }

   // ---- Top bar ----
   private void topBar() {
      float top = 16.5F;
      float leftEnd = 16.0F;
      if (CardsLook.showBrand) {
         GuiStyle.drawLogo(this.c, 17, 17, 16, this.acc, this.op);
         String brand = (CardsLook.brandText == null ? "" : CardsLook.brandText).toUpperCase(Locale.ROOT);
         float x = 39.0F;
         for (int i = 0; i < brand.length(); i++) {
            String ch = brand.substring(i, i + 1);
            this.text(ch, x, 18.5F, 0.85F, a(this.txt, this.op));
            x += this.g.tw(ch) * 0.85F + 1.8F;
         }
         float sx = 39.0F;
         for (char ch : "CLIENT".toCharArray()) {
            String s = String.valueOf(ch);
            this.text(s, sx, 28.5F, 0.55F, a(mix(this.bg, this.acc, 0.8F), this.op));
            sx += this.g.tw(s) * 0.55F + 1.2F;
         }
         leftEnd = Math.max(x, sx) + 10.0F;
      }

      // Round buttons on the right: layers (GUI type), profile (pages), Edit HUD, close
      float closeX = this.w - 15.0F - 18.0F;
      float editW = Math.max(46.0F, this.g.tw("Edit HUD") * 0.8F + 14.0F);
      float editX = closeX - 4.5F - editW;
      float profX = editX - 4.5F - 18.0F;
      float layX = profX - 4.5F - 18.0F;

      if (CardsLook.showSearch) {
         float room = Math.min(layX - 12.0F - this.w / 2.0F, this.w / 2.0F - leftEnd) * 2.0F;
         float sw = Math.min(CardsLook.searchWidth - 12.0F, room);
         if (sw >= 70.0F) this.search(this.w / 2.0F - sw / 2.0F, top, sw, 17.0F);
      }

      this.roundButton(layX, top, "deckLayers", () -> {
         MinecraftClient mc = MinecraftClient.getInstance();
         this.g.openMenu(Math.min(this.vx(layX), this.g.vw - 114), this.vy(top + 22.0F), 110, GuiTypeDropdown.TYPES, VoidCyanClient.guiType, i -> {
            if (i == VoidCyanClient.guiType) return;
            VoidCyanClient.guiType = i;
            VoidCyanClient.saveConfig();
            VoidCyanClient.openMainGui(mc, null);
         });
      });
      int ink = mix(this.bg, this.txt, 0.85F);
      // Layers: a flat diamond with a second layer under it
      float lx = layX + 9.0F, ly = top + 8.0F;
      int li = a(ink, this.op);
      this.line(lx - 5.0F, ly, lx, ly - 2.6F, 0.55F, li);
      this.line(lx, ly - 2.6F, lx + 5.0F, ly, 0.55F, li);
      this.line(lx + 5.0F, ly, lx, ly + 2.6F, 0.55F, li);
      this.line(lx, ly + 2.6F, lx - 5.0F, ly, 0.55F, li);
      this.line(lx - 5.0F, ly + 2.6F, lx, ly + 5.2F, 0.55F, li);
      this.line(lx, ly + 5.2F, lx + 5.0F, ly + 2.6F, 0.55F, li);

      this.roundButton(profX, top, "deckProfile", () -> this.g.openMenu(Math.min(this.vx(profX), this.g.vw - 114), this.vy(top + 22.0F), 110,
         AltGuiScreen.PAGES, -1, this.g::openPage));
      this.g.icon(this.c, VcIcons.PERSON, r(profX + 4.5F), r(top + 4.5F), 9, li);

      float ev = this.g.anim("deckEdit", this.hover(editX, top, editW, 18.0F) ? 1.0F : 0.0F, 18.0F);
      Round.rect(this.c, r(editX), r(top), r(editW), 18, 9, a(mix(this.bg, this.txt, 0.12F + 0.08F * ev), 0.95F * this.op));
      this.textC("Edit HUD", editX + editW / 2.0F, top + 6.2F, 0.8F, a(mix(this.bg, this.txt, 0.9F + 0.1F * ev), this.op));
      this.zone(editX, top, editW, 18.0F, () -> this.g.openPage(8), null);

      this.roundButton(closeX, top, "deckClose", this.g::close);
      float cx = closeX + 9.0F, cyy = top + 9.0F;
      this.line(cx - 3.8F, cyy - 3.8F, cx + 3.8F, cyy + 3.8F, 0.6F, li);
      this.line(cx - 3.8F, cyy + 3.8F, cx + 3.8F, cyy - 3.8F, 0.6F, li);
   }

   private void roundButton(float x, float y, String key, Runnable click) {
      float hv = this.g.anim(key, this.hover(x, y, 18.0F, 18.0F) ? 1.0F : 0.0F, 18.0F);
      Round.circle(this.c, r(x), r(y), 18, a(mix(this.bg, this.txt, 0.07F + 0.08F * hv), 0.95F * this.op));
      Round.outline(this.c, r(x), r(y), 18, 18, 9, a(mix(this.bg, this.txt, 0.13F + 0.06F * hv), this.op));
      this.zone(x, y, 18.0F, 18.0F, click, null);
   }

   private void search(float x, float y, float sw, float sh) {
      boolean focus = this.g.searchFocused;
      float hv = this.g.anim("deckSearch", this.hover(x, y, sw, sh) ? 1.0F : 0.0F, 18.0F);
      Round.rect(this.c, r(x), r(y), r(sw), r(sh), r(sh / 2.0F), a(mix(this.bg, this.txt, 0.05F + 0.03F * hv), 0.92F * this.op));
      Round.outline(this.c, r(x), r(y), r(sw), r(sh), r(sh / 2.0F), a(focus ? mix(this.bg, this.acc, 0.7F) : mix(this.bg, this.txt, 0.14F + 0.06F * hv), this.op));
      this.g.icon(this.c, VcIcons.SEARCH, r(x + 8.0F), r(y + 4.5F), 8, a(mix(this.bg, this.txt, focus ? 0.8F : 0.55F), this.op));
      float sc = 0.78F, tx = x + 21.0F, ty = y + (sh - 8.0F * sc) / 2.0F + 0.5F;
      int room = (int)((sw - 30.0F) / sc);
      String q = this.g.search;
      if (q.isEmpty() && !focus) {
         this.text(this.g.fit("Search modules · just start typing", room), tx, ty, sc, a(mix(this.bg, this.txt, 0.5F), this.op));
      } else {
         String shown = q;
         while (!shown.isEmpty() && this.g.tw(shown) > room - 6) shown = shown.substring(1);
         String caret = focus && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : "";
         this.text(shown + caret, tx, ty, sc, a(this.txt, this.op));
      }
      this.zone(x, y, sw, sh, () -> this.g.searchFocused = true, null);
   }

   // ---- Category name on the left ----
   /** Returns whether anything was drawn. */
   private boolean header(int n) {
      float x = 28.0F;
      boolean any = false;
      boolean searching = this.g.searching();
      if (CardsLook.showTitle) {
         String title = searching ? "Search" : AltGuiScreen.CATS[this.g.category];
         this.text(title, x, 50.5F, 1.45F, a(AltGuiScreen.or(CardsLook.headingColor, this.txt), this.op));
         String tag = searching ? "matching \"" + this.g.fit(this.g.search.trim(), 140) + "\"" : TAGS[Math.min(TAGS.length - 1, this.g.category)];
         this.text(tag, x, 66.5F, 0.8F, a(mix(this.bg, this.txt, 0.55F), this.op));
         any = true;
      }
      if (CardsLook.showSubtitle) {
         String line = searching ? n + (n == 1 ? " result" : " results") : n + " modules  ·  " + this.g.countIn(this.g.category, true) + " on";
         this.text(line, x, CardsLook.showTitle ? 77.5F : 50.5F, 0.7F, a(AltGuiScreen.or(CardsLook.subColor, mix(this.bg, this.txt, 0.86F)), this.op));
         any = true;
      }
      return any;
   }

   // ---- One card ----
   private void card(AltGuiScreen.Row row, int index, float d, float cx, float cy, float fit, float spread) {
      float ad = Math.abs(d);
      if (ad > 3.95F) return;
      int i0 = Math.min(3, (int)ad);
      float t = ad - i0;
      float off = MathHelper.lerp(t, OFF[i0], OFF[i0 + 1]);
      float size = MathHelper.lerp(t, SIZE[i0], SIZE[i0 + 1]);
      float dim = MathHelper.lerp(t, DIM[i0], DIM[i0 + 1]);
      float fade = ad <= 2.0F ? 1.0F : ad <= 3.0F ? 1.0F - 0.45F * (ad - 2.0F) : 0.55F * (4.0F - ad) / 1.0F;
      float al = this.op * MathHelper.clamp(fade, 0.0F, 1.0F);
      if (al <= 0.03F) return;
      float s = size * fit;
      float x = cx + Math.signum(d) * off * fit * spread;
      boolean front = index == this.g.sel && ad < 0.5F;
      float focus = MathHelper.clamp(1.0F - ad * 2.5F, 0.0F, 1.0F);
      boolean on = row.on().getAsBoolean();
      float onT = this.g.anim("on:" + row.label(), on ? 1.0F : 0.0F, 14.0F);

      this.ox = x - CW * s / 2.0F;
      this.oy = cy - CH * s / 2.0F;
      this.os = s;
      float lift = this.g.anim("deckLift:" + row.label(), front && this.hover(0.0F, 0.0F, CW, CH) ? 1.0F : 0.0F, 16.0F);
      this.oy -= lift * 2.0F;
      if (front) {
         this.zone(0.0F, 0.0F, CW, CH, CardsLook.clickToggles ? () -> this.g.toggle(row) : null, () -> this.g.settings(row));
      } else {
         this.zone(0.0F, 0.0F, CW, CH, () -> this.g.sel = index, () -> this.g.sel = index);
      }

      // Colors: side cards sink into the background instead of turning see-through, so they still hide the ones behind
      int base = mix(mix(this.surf, this.txt, 0.02F), mix(this.surf, this.acc, 0.13F), onT);
      int fill = mix(base, this.bg, dim);
      int ink = mix(this.txt, this.bg, dim * 0.85F);
      int soft = mix(fill, ink, 0.5F);
      int edge = mix(mix(mix(fill, this.txt, 0.15F), mix(fill, this.acc, 0.55F), onT), this.acc, focus);
      edge = mix(edge, this.bg, dim * 0.5F);

      this.c.getMatrices().pushMatrix();
      this.c.getMatrices().translate(this.ox, this.oy);
      this.c.getMatrices().scale(s, s);

      Round.shadow(this.c, 0, 0, CW, CH, CR, 12, a(0x000000, 0.55F * al));
      if (focus > 0.01F) Round.shadow(this.c, -1, -1, CW + 2, CH + 2, CR + 1, 13, a(this.acc, (0.3F + 0.25F * onT) * focus * al));
      Round.rect(this.c, 0, 0, CW, CH, CR, a(fill, al));
      // Warm light from the top on enabled cards
      int warm = mix(fill, this.acc, 0.45F);
      this.c.fillGradient(4, 4, CW - 4, 74, a(warm, (0.05F + 0.13F * onT) * (1.0F - dim) * al), 0);
      Round.outline(this.c, 0, 0, CW, CH, CR, a(edge, al));
      if (focus > 0.01F) Round.outline(this.c, -1, -1, CW + 2, CH + 2, CR + 1, a(this.acc, 0.35F * focus * al));
      Round.outline(this.c, 4, 4, CW - 8, CH - 8, CR - 3, a(mix(fill, edge, 0.42F), 0.9F * al));
      // Light catching the top edge
      this.c.fill(r(CW * 0.2F), 0, r(CW * 0.8F), 1, a(mix(edge, 0xFFFFFF, 0.55F), (0.35F + 0.45F * focus) * al));

      // Icon
      int ib = 33, bx = (CW - ib) / 2, by = 16;
      int box = mix(mix(fill, this.txt, 0.09F), mix(this.deep, this.bg, dim), onT);
      Round.rect(this.c, bx, by, ib, ib, 7, a(box, al));
      this.c.fillGradient(bx + 2, by + 2, bx + ib - 2, by + ib / 2, a(0xFFFFFF, 0.08F * onT * al), 0);
      Round.outline(this.c, bx, by, ib, ib, 7, a(mix(box, 0xFFFFFF, 0.2F), 0.7F * al));
      int glyph = mix(mix(fill, ink, 0.72F), mix(this.onDeep, this.bg, dim * 0.7F), onT);
      this.g.moduleIcon(this.c, row, bx + 9, by + 9, 15, a(glyph, al));

      // Name and one line of what it does
      String name = this.g.fit(row.label(), CW - 14);
      this.g.text(this.c, name, (CW - this.g.tw(name)) / 2, 57, a(ink, al));
      if (!row.desc().isEmpty()) {
         float ds = 0.72F;
         String desc = this.g.fit(row.desc(), (int)((CW - 14) / ds));
         this.g.textS(this.c, desc, (CW - this.g.tw(desc) * ds) / 2.0F, 70.0F, ds, a(mix(fill, ink, 0.55F), al));
      }

      // Bottom row: switch with On / Off, Settings button
      this.c.fill(5, CH - 27, CW - 5, CH - 26, a(mix(fill, ink, 0.1F), al));
      int track = mix(mix(fill, ink, 0.2F), mix(AltGuiScreen.onTrack(this.acc), this.bg, dim), onT);
      Round.pill(this.c, 9, CH - 20, 19, 10, a(track, al));
      Round.circle(this.c, 10 + r(onT * 9.0F), CH - 19, 8, a(mix(mix(0xC9CBD1, 0xFFFFFF, onT), this.bg, dim * 0.6F), al));
      this.g.textS(this.c, on ? "On" : "Off", 32.0F, CH - 17.6F, 0.72F, a(mix(fill, ink, 0.62F), al));
      if (front) this.zone(5.0F, CH - 23.0F, 42.0F, 16.0F, () -> this.g.toggle(row), null);

      if (row.settings() != null && CardsLook.buttonStyle != 3) {
         int bw = 39, bh = 13, sx = CW - 6 - bw, sy = CH - 21;
         float hv = front ? this.g.anim("deckSet:" + row.label(), this.hover(sx, sy, bw, bh) ? 1.0F : 0.0F, 18.0F) : 0.0F;
         Round.rect(this.c, sx, sy, bw, bh, 6, a(mix(fill, ink, 0.1F + 0.1F * hv), al));
         this.g.textS(this.c, "Settings", sx + (bw - this.g.tw("Settings") * 0.72F) / 2.0F, sy + 3.8F, 0.72F, a(mix(fill, ink, 0.86F + 0.14F * hv), al));
         if (front) this.zone(sx, sy, bw, bh, () -> this.g.settings(row), null);
      }

      // Small marks in two corners
      int mark = a(mix(mix(fill, this.txt, 0.3F), mix(this.acc, this.bg, dim), onT), 0.75F * al);
      this.diamond(8.0F, 8.0F, mark);
      this.diamond(CW - 8.0F, CH - 6.0F, mark);

      this.c.getMatrices().popMatrix();
      this.canvas();
   }

   private void diamond(float x, float y, int argb) {
      this.c.getMatrices().pushMatrix();
      this.c.getMatrices().translate(x, y);
      this.c.getMatrices().rotate((float)(Math.PI / 4.0));
      this.c.getMatrices().scale(0.5F, 0.5F);
      this.c.fill(-2, -2, 2, 2, argb);
      this.c.getMatrices().popMatrix();
   }

   // ---- Arrows, progress and hint ----
   private void footer(int n, float cy, float hintY) {
      float mid = this.w / 2.0F;
      int sel = this.g.sel;
      boolean back = CardsLook.loop && n > 1 || sel > 0, forward = CardsLook.loop && n > 1 || sel < n - 1;
      if (CardsLook.arrows) {
         this.arrow(mid - 55.0F, cy, -1, back);
         this.arrow(mid + 55.0F, cy, 1, forward);
         float bw = 79.0F, bx = mid - bw / 2.0F;
         Round.pill(this.c, r(bx), r(cy - 1.0F), r(bw), 2, a(mix(this.bg, this.txt, 0.16F), this.op));
         float prog = n <= 1 ? 1.0F : MathHelper.clamp((this.g.pos + 1.0F) / n, 0.0F, 1.0F);
         Round.pill(this.c, r(bx), r(cy - 1.0F), Math.max(2, r(bw * prog)), 2, a(this.acc, this.op));
      }
      if (CardsLook.counter) this.textC(sel + 1 + " / " + n, mid, cy + 4.5F, 0.72F, a(mix(this.bg, this.txt, 0.62F), this.op));
      this.textC(HINT, mid, hintY, 0.72F, a(mix(this.bg, this.txt, 0.5F), this.op));
   }

   private void arrow(float cx, float cy, int by, boolean usable) {
      float x = cx - 9.0F, y = cy - 9.0F;
      float hv = this.g.anim("deckArrow" + by, usable && this.hover(x, y, 18.0F, 18.0F) ? 1.0F : 0.0F, 18.0F);
      float al = this.op * (usable ? 1.0F : 0.45F);
      Round.circle(this.c, r(x), r(y), 18, a(mix(this.bg, this.txt, 0.07F + 0.09F * hv), 0.95F * al));
      Round.outline(this.c, r(x), r(y), 18, 18, 9, a(mix(this.bg, this.txt, 0.14F + 0.06F * hv), al));
      int ink = a(mix(this.bg, this.txt, 0.8F + 0.2F * hv), al);
      float tip = cx + by * 2.0F, tail = cx - by * 1.6F;
      this.line(tail, cy - 3.6F, tip, cy, 0.6F, ink);
      this.line(tip, cy, tail, cy + 3.6F, 0.6F, ink);
      if (usable) this.zone(x, y, 18.0F, 18.0F, () -> this.g.move(by), null);
   }

   // ---- Category dock ----
   private void dock(float top) {
      int count = AltGuiScreen.CATS.length;
      float bs = 26.0F, gap = 4.5F, pad = 5.0F;
      float dw = count * bs + (count - 1) * gap + pad * 2.0F, dh = bs + pad * 2.0F;
      float dx = this.w / 2.0F - dw / 2.0F;
      Round.shadow(this.c, r(dx), r(top), r(dw), r(dh), 11, 10, a(0x000000, 0.45F * this.op));
      Round.rect(this.c, r(dx), r(top), r(dw), r(dh), 11, a(mix(this.bg, this.surf, 0.6F), 0.92F * this.op));
      Round.outline(this.c, r(dx), r(top), r(dw), r(dh), 11, a(mix(this.bg, this.acc, 0.3F), this.op));
      int hovered = -1;
      for (int i = 0; i < count; i++) {
         int idx = i;
         float bx = dx + pad + i * (bs + gap), by = top + pad;
         boolean over = this.hover(bx, by, bs, bs);
         if (over) hovered = i;
         float on = this.g.anim("deckDock" + i, !this.g.searching() && this.g.category == i ? 1.0F : 0.0F, 16.0F);
         float hv = this.g.anim("deckDockHover" + i, over ? 1.0F : 0.0F, 18.0F);
         int idle = mix(this.bg, this.txt, 0.08F + 0.06F * hv);
         Round.rect(this.c, r(bx), r(by), r(bs), r(bs), 7, a(mix(idle, this.deep, on), this.op));
         if (on > 0.01F) this.c.fillGradient(r(bx) + 2, r(by) + 2, r(bx + bs) - 2, r(by + bs / 2.0F), a(0xFFFFFF, 0.08F * on * this.op), 0);
         int ink = mix(mix(this.bg, this.txt, 0.68F + 0.27F * hv), this.onDeep, on);
         this.g.catIcon(this.c, i, r(bx + 7.0F), r(by + 7.0F), 12, a(ink, this.op));
         this.zone(bx, by, bs, bs, () -> this.g.setCategory(idx), null);

         // Badge: how many of its modules are on
         int lit = i == 0 ? 0 : this.g.countIn(i, true);
         if (lit > 0 && on < 0.5F && CardsLook.dockCounts) {
            String s = lit > 99 ? "99+" : String.valueOf(lit);
            float sc = 0.55F, bw2 = Math.max(9.0F, this.g.tw(s) * sc + 5.0F);
            float px = bx + bs - bw2 + 3.5F, py = by - 3.5F;
            Round.pill(this.c, r(px), r(py), r(bw2), 9, a(this.acc, this.op));
            this.textC(s, px + bw2 / 2.0F, py + 2.3F, sc, a(AltGuiScreen.contrast(this.acc), this.op));
         }
      }
      if (hovered >= 0) {
         String name = AltGuiScreen.CATS[hovered];
         float sc = 0.75F, tw = this.g.tw(name) * sc + 10.0F;
         float bx = dx + pad + hovered * (bs + gap) + bs / 2.0F - tw / 2.0F, by = top - 15.0F;
         Round.rect(this.c, r(bx), r(by), r(tw), 11, 5, a(mix(this.bg, this.txt, 0.12F), 0.95F * this.op));
         this.textC(name, bx + tw / 2.0F, by + 2.8F, sc, a(this.txt, this.op));
      }
   }
}
