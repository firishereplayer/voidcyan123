package com.voidcyan.client.module;

import com.voidcyan.client.OptimizeManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;

/**
 * HUD FPS Limit: the HUD is only really drawn N times a second. On the frames in between the last HUD is put back
 * as it was, so it is on screen every single frame (no flicker) but costs a fraction of the CPU at high FPS.
 *
 * <p>Putting it back: after a real HUD draw the GUI's layer tree (which element went in which layer) is copied, and
 * the frames in between rebuild that tree directly. Adding the elements one by one again would redo vanilla's search
 * for each element's layer, which checks it against every element already there: with a busy HUD (and more so with
 * players around) that search was most of the frame. The recorded list of adds stays as the fallback for a GUI state
 * that wasn't freshly cleared when the HUD started.
 */
public final class HudFrameCache {
   private enum Kind { ROOT_LAYER, BLUR, UP_LAYER, ITEM, TEXT, SPECIAL, SIMPLE, SIMPLE_CURRENT, PREPARED_TEXT }

   private record Op(Kind kind, Object element) {
   }

   /** One layer's elements at the end of the HUD draw. */
   private record LayerCopy(List<SimpleGuiElementRenderState> simple, List<SimpleGuiElementRenderState> prepared,
                            List<ItemGuiElementRenderState> items, List<TextGuiElementRenderState> texts,
                            List<SpecialGuiElementRenderState> specials) {
   }

   private static final List<Op> OPS = new ArrayList<>();
   private static GuiRenderState recording = null;
   private static boolean valid = false;
   private static long recordedAt = 0L;
   private static int recordedW, recordedH;
   private static double recordedScale;

   /** The layer tree after the last real HUD draw: per root layer, its layers bottom to top (null: not usable). */
   private static List<List<LayerCopy>> tree;
   private static int treeRoot, treeDepth, treeBlur;
   private static ScreenRect treeBounds;
   private static final Set<Object> treeItemKeys = new HashSet<>();
   private static boolean freshAtStart;

   /** Dev (PerfTest): count which code adds the HUD's elements. */
   public static boolean trace;
   public static final Map<String, int[]> CALLERS = new HashMap<>();
   public static int tracedFrames;

   private HudFrameCache() {
   }

   /** True when this frame can reuse the last recorded HUD instead of drawing it again. */
   public static boolean shouldReplay() {
      int fps = OptimizeManager.hudFpsLimit;
      if (fps <= 0 || !valid) return false;
      MinecraftClient mc = MinecraftClient.getInstance();
      var win = mc.getWindow();
      // GUI size / scale changed: the old frame would be in the wrong place
      if (win.getScaledWidth() != recordedW || win.getScaledHeight() != recordedH || win.getScaleFactor() != recordedScale) return false;
      return System.nanoTime() - recordedAt < 1_000_000_000L / fps;
   }

   public static void beginRecord(GuiRenderState state) {
      OPS.clear();
      valid = false;
      tree = null;
      if (trace) tracedFrames++;
      recording = OptimizeManager.hudFpsLimit > 0 || trace ? state : null;
      freshAtStart = recording != null && isFresh(state);
   }

   public static void endRecord() {
      if (recording == null) return;
      GuiRenderState state = recording;
      recording = null;
      if (OptimizeManager.hudFpsLimit <= 0) return;
      MinecraftClient mc = MinecraftClient.getInstance();
      recordedW = mc.getWindow().getScaledWidth();
      recordedH = mc.getWindow().getScaledHeight();
      recordedScale = mc.getWindow().getScaleFactor();
      recordedAt = System.nanoTime();
      if (freshAtStart) copyTree(state);
      valid = true;
   }

   /** Just cleared: one empty root layer, nothing above it, no blur, no items. */
   private static boolean isFresh(GuiRenderState s) {
      if (s.rootLayers.size() != 1 || s.blurLayer != Integer.MAX_VALUE || !s.itemModelKeys.isEmpty()) return false;
      GuiRenderState.Layer l = s.rootLayers.get(0);
      return s.currentLayer == l && l.up == null && empty(l.simpleElementRenderStates) && empty(l.preparedTextElementRenderStates)
         && empty(l.itemElementRenderStates) && empty(l.textElementRenderStates) && empty(l.specialElementRenderStates);
   }

   private static boolean empty(List<?> l) {
      return l == null || l.isEmpty();
   }

   private static <T> List<T> copy(List<T> l) {
      return l == null || l.isEmpty() ? null : new ArrayList<>(l);
   }

   private static void copyTree(GuiRenderState s) {
      List<List<LayerCopy>> t = new ArrayList<>(s.rootLayers.size());
      treeRoot = -1;
      for (int r = 0; r < s.rootLayers.size(); r++) {
         List<LayerCopy> chain = new ArrayList<>();
         for (GuiRenderState.Layer l = s.rootLayers.get(r); l != null; l = l.up) {
            if (l == s.currentLayer) {
               treeRoot = r;
               treeDepth = chain.size();
            }
            chain.add(new LayerCopy(copy(l.simpleElementRenderStates), copy(l.preparedTextElementRenderStates), copy(l.itemElementRenderStates),
               copy(l.textElementRenderStates), copy(l.specialElementRenderStates)));
         }
         t.add(chain);
      }
      if (treeRoot < 0) return;
      treeBounds = s.currentLayerBounds;
      treeBlur = s.blurLayer;
      treeItemKeys.clear();
      treeItemKeys.addAll(s.itemModelKeys);
      tree = t;
   }

   /** Rebuilds the saved layer tree in a freshly cleared state. */
   private static void restoreTree(GuiRenderState s) {
      GuiRenderState.Layer current = null;
      for (int r = 0; r < tree.size(); r++) {
         if (r > 0) s.createNewRootLayer();
         GuiRenderState.Layer layer = s.rootLayers.get(r);
         List<LayerCopy> chain = tree.get(r);
         for (int d = 0; d < chain.size(); d++) {
            if (d > 0) {
               GuiRenderState.Layer up = new GuiRenderState.Layer(layer);
               layer.up = up;
               layer = up;
            }
            LayerCopy c = chain.get(d);
            // Fresh lists: later GUI drawing this frame adds to them and the renderer sorts them
            layer.simpleElementRenderStates = copy(c.simple());
            layer.preparedTextElementRenderStates = copy(c.prepared());
            layer.itemElementRenderStates = copy(c.items());
            layer.textElementRenderStates = copy(c.texts());
            layer.specialElementRenderStates = copy(c.specials());
            if (r == treeRoot && d == treeDepth) current = layer;
         }
      }
      s.currentLayer = current;
      s.currentLayerBounds = treeBounds;
      s.blurLayer = treeBlur;
      s.itemModelKeys.addAll(treeItemKeys);
   }

   /** Called from the GUI render state's add methods while the HUD is being drawn. */
   private static void record(GuiRenderState state, Kind kind, Object element) {
      if (state != recording) return;
      OPS.add(new Op(kind, element));
      if (trace && element != null) traceCaller();
   }

   private static void traceCaller() {
      String who = StackWalker.getInstance().walk(frames -> {
         String first = null;
         for (var f : (Iterable<StackWalker.StackFrame>)frames::iterator) {
            String c = f.getClassName();
            if (c.startsWith("com.voidcyan.client.module.HudFrameCache") || c.contains(".mixin.")) continue;
            boolean ours = c.startsWith("com.voidcyan");
            boolean helper = c.endsWith("HudPaint") || c.contains(".util.") || c.endsWith("GuiStyle") || c.endsWith("SettingsStyle");
            String name = c.substring(c.lastIndexOf('.') + 1) + "." + f.getMethodName();
            if (ours && !helper) return first == null ? name : name + " > " + first;
            if (ours && first == null) first = name;
            if (!ours && c.startsWith("net.minecraft.client.gui.hud.") && first == null) return "vanilla " + name;
         }
         return first == null ? "other" : first;
      });
      CALLERS.computeIfAbsent(who, k -> new int[1])[0]++;
   }

   public static void onRootLayer(GuiRenderState s) { record(s, Kind.ROOT_LAYER, null); }
   public static void onBlur(GuiRenderState s) { record(s, Kind.BLUR, null); }
   public static void onUpLayer(GuiRenderState s) { record(s, Kind.UP_LAYER, null); }
   public static void onItem(GuiRenderState s, Object e) { record(s, Kind.ITEM, e); }
   public static void onText(GuiRenderState s, Object e) { record(s, Kind.TEXT, e); }
   public static void onSpecial(GuiRenderState s, Object e) { record(s, Kind.SPECIAL, e); }
   public static void onSimple(GuiRenderState s, Object e) { record(s, Kind.SIMPLE, e); }
   public static void onSimpleCurrent(GuiRenderState s, Object e) { record(s, Kind.SIMPLE_CURRENT, e); }
   public static void onPreparedText(GuiRenderState s, Object e) { record(s, Kind.PREPARED_TEXT, e); }

   /** Puts last frame's HUD back: the saved layer tree, or else its elements added again in the same order. */
   public static boolean replay(GuiRenderState state) {
      try {
         if (tree != null && isFresh(state)) {
            restoreTree(state);
            return true;
         }
         for (Op op : OPS) {
            switch (op.kind()) {
               case ROOT_LAYER -> state.createNewRootLayer();
               case BLUR -> state.applyBlur();
               case UP_LAYER -> state.goUpLayer();
               case ITEM -> state.addItem((ItemGuiElementRenderState)op.element());
               case TEXT -> state.addText((TextGuiElementRenderState)op.element());
               case SPECIAL -> state.addSpecialElement((SpecialGuiElementRenderState)op.element());
               case SIMPLE -> state.addSimpleElement((SimpleGuiElementRenderState)op.element());
               case SIMPLE_CURRENT -> state.addSimpleElementToCurrentLayer((TexturedQuadGuiElementRenderState)op.element());
               case PREPARED_TEXT -> state.addPreparedTextElement((SimpleGuiElementRenderState)op.element());
            }
         }
         return true;
      } catch (Throwable t) {
         // Anything odd: drop the cache and draw normally from now on
         valid = false;
         tree = null;
         OPS.clear();
         return false;
      }
   }

   public static void invalidate() {
      valid = false;
      tree = null;
   }
}
