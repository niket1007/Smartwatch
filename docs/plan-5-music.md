# Plan 5: Music on the watch

## Flow
Phone player changes → `music` line (track, artist, `PLAYING`/`PAUSED`/`STOPPED`) → watch.
Watch sends `{"type":"music","act":"..."}` (`PLAY`, `PAUSE`, `NEXT`, `PREV`, `VOLUP`, `VOLDOWN`) → phone acts on the player. Message fields: [protocol.md](protocol.md).

## Phone side
`music/Music.kt`:
- Players: `MediaSessionManager.getActiveSessions` + its change listener, with a `MediaController.Callback` on every session. The current player is the one playing, else the most recent.
- Only sends when the line changes (position updates are ignored). The last line is resent on reconnect.
- Controls: `MediaController.transportControls`. Volume: the player's `adjustVolume` (right for Cast too), else `AudioManager` media volume. No volume UI pops up on the phone.

Permissions: none new. Reading other apps' sessions needs Notification access, so `NotifyListener` starts music in `onListenerConnected` and stops it in `onListenerDisconnected`.

## Debug screen
Home > Debug > "Debug: mock music": track, artist, one button per state. Watch controls show in Logs and act on the real player.

## Status
Implemented in `android/`. Unit tests pass and the debug APK builds; **not yet tried on the watch**.
