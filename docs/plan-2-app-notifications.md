# Plan 2: Forward app notifications to the watch

Goal: the user picks which apps' notifications go to the watch, and optionally gives each app a group. The group travels in the JSON as `group_name`.

## User flow
1. First run: app asks the user to grant **Notification access** (system settings screen; not a normal runtime permission).
2. **Apps screen**: list of installed launcher apps, each with an on/off switch. All start **off** (opt-in).
3. For an app that is on, the user may pick a group: `Office`, `Messages`, `Calls`, `Others`. Default `Others`.
4. Only enabled apps are forwarded. Everything else is ignored.

Grouping is a per-app setting (app -> group), not a separate grouping object. Multiple apps share a group by picking the same name.

## Fixed group list (must match on watch)
`Office`, `Messages`, `Calls`, `Others`. Same list hard-coded in the app and the watch firmware. The watch treats any unknown or missing `group_name` as `Others`, so adding a group later does not break an older watch.

## Phone side
- `NotificationListenerService` (new, declared in manifest with `BIND_NOTIFICATION_LISTENER_SERVICE`). On `onNotificationPosted`:
  - skip if package not enabled, if it is our own app, or if it is an ongoing/group-summary notification;
  - build the message and write it to `6E400002` through the existing `BleConnection`;
  - if the watch is not connected, drop it (no queue).
- Settings: SharedPreferences, same style as `BleService` (`enabled` package set, `package -> group` map).
- App list: `PackageManager` launcher query (declare `<queries>` for the LAUNCHER intent instead of `QUERY_ALL_PACKAGES`).
- Log the sent line as a `P` line in LogStore, like other traffic.

## Debug screen (mock notification)
Opened from a "Debug" button on the home screen. Lets the user test the watch without waiting for a real notification.
- Fields: app name (`src`, free text or picked from the app list), title, body, group (dropdown, default `Others`), and a **Send** button.
- Send goes through the same build-JSON-and-write function as the real listener, so it tests the real path from that point on. It skips only the Android listener and the enabled-app filter.
- Needs the watch connected; otherwise it shows "Not connected" and sends nothing.
- The sent line shows up in the log screen as a `P` line.
- Scope: mocks **app notifications only** in this phase. Other message types (calls, etc.) are not mocked yet.

## Message to the watch
```
{"type":"notify","id":123,"src":"WhatsApp","title":"Alice","body":"Hi","group_name":"Messages"}
```
(plain JSON followed by one newline, no `GB(...)` wrapper)
- Same plain JSON line and `"type"` key as Plan 1; `group_name` is the only addition.
- Truncate title and body so one line fits the watch buffer (MTU 131, chunk the write if longer). Exact limits to be taken from the firmware.

## Watch side
- Parse `type:"notify"` with ArduinoJson (already in `lib/`), read `group_name`, fall back to `Others`.
- Show/store by group. UI design is outside this plan.

## Steps
1. **Debug screen** (with the build-JSON and BLE write function it sends through). App name is free text at this point. Verify on hardware with the log screen.
2. Settings store + Apps screen (switch + group picker). (Debug screen keeps free-text app name.)
3. **Notification listener + permission prompt**, calling the same send function for enabled apps.
4. Watch firmware: parse and display with group (can be developed in parallel from step 1, since the debug screen already produces the messages).

## Status
Steps 1-3 implemented in `android/` (package `notify`): `DebugActivity`, `AppsActivity`, `NotifyListener`, `notifyJson`, `BleConnection.send` (chunked to MTU-3 per write, so the watch must join writes until the newline). Unit tests pass and the debug APK builds; **not yet tried on the watch**. Step 4 (firmware) is not in this branch.
Limits are guesses until the firmware buffer is known: src 32, title 64, body 200 chars (constants in `Notify.kt`).

Work profile: the Apps screen lists personal and work apps (work ones marked "(Work)") and settings are keyed by package + profile, so a work copy of an app is switched separately. The listener adds " (Work)" to `src` for work notifications. A work admin can still block cross-profile notification access.

## Open points
- Dismiss sync (phone removes a notification, watch removes it too): not planned, add if wanted.
- Phone-call notifications come from the dialer app, so `Calls` is only a label here; real call state would be a separate `type:"call"` message, not in this plan.
- Message content leaves the phone only over the BLE link to the paired watch.

Full message list: [protocol.md](protocol.md).
