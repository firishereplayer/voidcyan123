package com.voidcyan.client.more;

/**
 * When the last packet came in from the server. Kept apart from the module classes on purpose: it is written from the
 * network thread, and this class loads nothing else, so it can never wait on the module classes being set up.
 */
public final class PacketClock {
   public static volatile long lastNanos;

   private PacketClock() {
   }
}
