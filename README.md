# voidcyan client

Client-side Fabric mod for Minecraft 1.21.11: a PvP/HUD/visuals client with ~100 modules (HUDs, effects, custom GUI, waypoints and more). Requires Fabric API.

## Privacy
- No network access, no telemetry, no auto-updater, no remote code.
- The only external link is the Discord invite in the GUI, opened in your browser when you click it.

## Files the mod creates
- `config/voidcyan*` (settings, named configs, waypoints per server address, F3 layout, streaks, notes, crit effects, player model)
- `voidcyan/alarms`, `voidcyan/background` in the game folder (your own audio / images / videos)
- `voidcyan_logout_spots.json` (names and coordinates of players you saw disconnect), `voidcyan_friends.txt`

## Server rules / fairness
No packets are modified except that outgoing item-drop packets are cancelled when Drop Prevention is on. Some modules may still be disallowed on some servers; check the rules before using: Fullbright, Freelook, Auto Sprint, Auto Reconnect, Totem Trace, Logout Spots, Trajectories, Chunk Borders, Pixel Look, Name Tag Items, Target HUD. Use at your own risk.

## Compatibility / notes
- Audio (mp3/ogg/flac/...) and video backgrounds use bundled FFmpeg natives, **Windows x86_64 only**. Other platforms: use .wav alarms and image backgrounds.
- Optimize modules (items/chests/signs/players) overlap with Sodium / Entity Culling; Optimize Players is off by default and may hide players in edge cases.
- A fix for a vanilla scoreboard-team removal crash is always active.

## Third-party software
JavaCV / JavaCPP / FFmpeg (JavaCPP Presets). See their licenses.
