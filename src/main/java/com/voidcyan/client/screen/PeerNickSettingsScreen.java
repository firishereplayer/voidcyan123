package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import net.minecraft.client.gui.screen.Screen;

public class PeerNickSettingsScreen extends BaseSettingsScreen {
   public PeerNickSettingsScreen(Screen parent) {
      super(parent, "Peer Nick Settings");
   }

   @Override
   protected void buildSettings() {
      this.addEnum("Nick", new String[]{"Players", "Everyone"}, () -> VoidCyanClient.peerNickMode, val -> VoidCyanClient.peerNickMode = val);
      this.desc("Players: your own nick for each player you list. Everyone: one nick for every other player.");
      this.addInputField("Nicknames (name=nick, name=nick)", () -> VoidCyanClient.peerNicknames, val -> VoidCyanClient.peerNicknames = val);
      this.shownIf(() -> VoidCyanClient.peerNickMode == 0);
      this.addInputField("Nick For Everyone", () -> VoidCyanClient.peerNickEveryone, val -> VoidCyanClient.peerNickEveryone = val);
      this.shownIf(() -> VoidCyanClient.peerNickMode == 1);
   }
}
