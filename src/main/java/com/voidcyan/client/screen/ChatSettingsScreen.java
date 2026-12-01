package com.voidcyan.client.screen;

import com.voidcyan.client.VoidCyanClient;
import com.voidcyan.client.module.ChatPlus;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public class ChatSettingsScreen extends BaseSettingsScreen {
   public ChatSettingsScreen(Screen parent) {
      super(parent, "Chat Settings");
   }

   @Override
   protected void buildSettings() {
      this.addCustom(new CustomRow() {
         @Override
         public int height() {
            return ChatPlus.previewHeight();
         }

         @Override
         public void render(DrawContext ctx, int x, int y, int w, int mx, int my, int accent) {
            ChatPlus.renderPreview(ctx, x, y, w, mx, my);
         }

         @Override
         public boolean click(double mx, double my, int x, int y, int w) {
            return false;
         }
      });
      this.addBoolean("Enabled", () -> VoidCyanClient.isChatModuleEnabled, val -> VoidCyanClient.isChatModuleEnabled = val);
      this.addBoolean(
         "Unlimited History", () -> VoidCyanClient.isChatUnlimitedHistoryEnabled, val -> VoidCyanClient.isChatUnlimitedHistoryEnabled = val
      );
      this.addBoolean("Range Filter", () -> VoidCyanClient.isChatRangeFilterEnabled, val -> VoidCyanClient.isChatRangeFilterEnabled = val);
      this.desc("Only shows chat from players within the distance below (your own messages always show).");
      this.addIntSliderFormatted(
         "Range Filter Distance", 1, 256, () -> VoidCyanClient.chatRangeFilterDistance, val -> VoidCyanClient.chatRangeFilterDistance = val, v -> v + " blocks"
      );
      this.addBoolean("Chat Bubbles", () -> VoidCyanClient.isChatBubblesEnabled, val -> VoidCyanClient.isChatBubblesEnabled = val);
      this.addBoolean("Edit HUD Chat", () -> VoidCyanClient.chatEditHud, val -> VoidCyanClient.chatEditHud = val);
      this.desc("Move and resize the chat in Edit HUD: drag it to move, drag a corner to make it bigger or smaller.");
      this.addButton("Chat Position", "Reset", () -> {
         VoidCyanClient.chatHudX = 2;
         VoidCyanClient.chatHudY = -1;
         VoidCyanClient.chatHudScale = 1.6F;
      });
      this.addBoolean("Chat Heads", () -> VoidCyanClient.isChatMessageHeadsEnabled, val -> {
         VoidCyanClient.isChatMessageHeadsEnabled = val;
         // Re-wrap the chat lines so they make room for the heads
         if (this.client != null) this.client.inGameHud.getChatHud().reset();
      });
      this.desc("Shows the sender's head before player messages.");
      this.addKeybind("Chat Peek Key", () -> VoidCyanClient.chatPeekKey, val -> VoidCyanClient.chatPeekKey = val);
      this.addEnum("Chat Peek Mode", com.voidcyan.client.module.ChatPeek.MODES, () -> VoidCyanClient.chatPeekMode, val -> VoidCyanClient.chatPeekMode = val);
      this.desc("Hold the key, or press it to toggle, to see the whole chat.");
      this.addIntSlider("Chat Peek Transparency", 5, 100, () -> VoidCyanClient.chatPeekOpacity, val -> VoidCyanClient.chatPeekOpacity = val);
      this.addBoolean("Compact Repeats", () -> VoidCyanClient.isChatRepeatCompactEnabled, val -> VoidCyanClient.isChatRepeatCompactEnabled = val);
      this.addColorPicker("Repeat Count Color", () -> VoidCyanClient.chatRepeatCountColor, val -> VoidCyanClient.chatRepeatCountColor = val);
      this.addBoolean("Block Harmful Words", () -> VoidCyanClient.isHarmfulWordFilterEnabled, val -> VoidCyanClient.isHarmfulWordFilterEnabled = val);
      this.addInputField("Blocked Words (comma separated)", () -> VoidCyanClient.harmfulWordsList, val -> VoidCyanClient.harmfulWordsList = val);

      this.addSection("Timestamps");
      this.addBoolean("Timestamps", () -> ChatPlus.timestamps, v -> ChatPlus.timestamps = v);
      this.desc("Shows the time each message arrived.");
      this.addEnum("Time Format", ChatPlus.FORMATS, () -> ChatPlus.timeFormat, v -> ChatPlus.timeFormat = v);
      this.shownIf(() -> ChatPlus.timestamps);
      this.addColorPicker("Time Color", () -> ChatPlus.timeColor, v -> ChatPlus.timeColor = v & 0xFFFFFF);
      this.shownIf(() -> ChatPlus.timestamps);

      this.addSection("Mentions");
      this.addBoolean("Highlight Mentions", () -> ChatPlus.mentions, v -> ChatPlus.mentions = v);
      this.desc("Lights up messages that say your name or one of your keywords. Your own messages never count.");
      this.addBoolean("Include My Name", () -> ChatPlus.mentionMyName, v -> ChatPlus.mentionMyName = v);
      this.shownIf(() -> ChatPlus.mentions);
      this.addInputField("Keywords (comma separated)", () -> ChatPlus.mentionWords, v -> ChatPlus.mentionWords = v);
      this.shownIf(() -> ChatPlus.mentions);
      this.addColorPicker("Highlight Color", () -> ChatPlus.mentionColor, v -> ChatPlus.mentionColor = v & 0xFFFFFF);
      this.shownIf(() -> ChatPlus.mentions);
      this.addBoolean("Side Bar", () -> ChatPlus.mentionBar, v -> ChatPlus.mentionBar = v);
      this.desc("A coloured bar next to the message.");
      this.shownIf(() -> ChatPlus.mentions);
      this.addBoolean("Ping Sound", () -> ChatPlus.mentionSound, v -> ChatPlus.mentionSound = v);
      this.shownIf(() -> ChatPlus.mentions);
      this.addEnum("Sound", ChatPlus.SOUNDS, () -> ChatPlus.mentionSoundType, v -> {
         ChatPlus.mentionSoundType = v;
         ChatPlus.ping(true);
      });
      this.shownIf(() -> ChatPlus.mentions && ChatPlus.mentionSound);
      this.addIntSliderFormatted("Ping Volume", 0, 100, () -> ChatPlus.mentionVolume, v -> ChatPlus.mentionVolume = v, v -> v + "%");
      this.shownIf(() -> ChatPlus.mentions && ChatPlus.mentionSound);
      this.addButton("Test Ping", "Play", () -> ChatPlus.ping(true));
      this.shownIf(() -> ChatPlus.mentions && ChatPlus.mentionSound);

      this.addSection("Copy");
      this.addBoolean("Click To Copy", () -> ChatPlus.clickToCopy, v -> ChatPlus.clickToCopy = v);
      this.desc("Open chat and click a message to copy its text. Links and buttons in messages still work as before.");
   }
}
