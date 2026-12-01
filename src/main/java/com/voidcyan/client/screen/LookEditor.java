package com.voidcyan.client.screen;

import java.util.List;

/**
 * What the look editor needs from one GUI type: its options, built-in looks, share codes and Random. The Cool,
 * Orbit, Cards and Standard Client GUIs each give one, so they all get the same editor and live preview.
 */
interface LookEditor {
   /** "Orbit", "Cards", ... */
   String name();

   /** The GUI type it belongs to (VoidCyanClient.guiType): 1 Cool, 2 Orbit, 4 Cards, 5 Standard Client. */
   int kind();

   List<AltGuiScreen.Opt> options();

   String[] presets();

   /** A built-in look; the UI scale you picked stays. */
   void applyPreset(int i);

   /** Every option back to its default (the UI scale stays). */
   void reset();

   /** A short code someone else can paste to get this look. */
   String code();

   /** False when the text is not a code for this GUI. */
   boolean applyCode(String code);

   /** A new random look. */
   void randomize();

   /** Puts every slider and choice back inside its range. */
   default void sanitize() {
      AltGuiScreen.sanitizeOptions(this.options());
   }
}
