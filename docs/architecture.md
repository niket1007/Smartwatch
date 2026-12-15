# NSW Companion: how the app works

NSW Companion is the Android app (`com.nsw.companion`, minSdk 31, targetSdk 36) that pairs with the NSW watch over BLE and keeps one link to it open in the background. Over that link the phone pushes notifications, call state, weather, music, alarms and Wi-Fi credentials. The watch sends back control commands and battery readings.

The app has no runtime dependencies and no XML layouts. Every screen is built in code from plain framework views. Every message is one JSON line built with `org.json`. The messages themselves are described in [json-messages.md](json-messages.md).

## Packages

| Package | Files | Role |
| --- | --- | --- |
| `bluetooth` | `BleConnection`, `BleService`, `BootReceiver` | The GATT link, the foreground service that owns it, auto-connect after reboot |
| `home` | `MainActivity`, `PairActivity` | Home: status ring, connect / forget, feature tiles, Wi-Fi dialog. Pair: scan and bond |
| `notify` | `Notify`, `NotifyListener`, `AppsActivity`, `DebugActivity` | App notifications to the watch, per-app settings, mock senders for testing |
| `call` | `Calls` | Phone call state to the watch, ACCEPT / END from the watch |
| `weather` | `Weather` | Location + Open-Meteo forecast, on the watch's request |
| `music` | `Music` | Media session state to the watch, playback controls from it |
| `alarm` | `Alarms`, `AlarmsActivity` | The alarm list, kept on the phone and synced to the watch |
| `battery` | `Battery`, `BatteryActivity` | Watch battery history and graph |
| `wifi` | `Wifi` | Builds and validates the Wi-Fi line (network + GMT offset) |
| `log` | `LogStore`, `LogActivity` | BLE traffic log, in memory and on disk |
| `ui` | `Ui` | The dark "Orbit" palette (`Orbit`), view helpers shared by all screens (`label`, `card`, `stack`, `toast`, ...) and the bottom tab bar (`tabScreen`) |

## Architecture

```mermaid
flowchart LR
    subgraph Screens
        MA[MainActivity]
        PA[PairActivity]
        AA[AlarmsActivity]
        DA[DebugActivity]
        BA[BatteryActivity]
        LA[LogActivity]
        APA[AppsActivity]
    end

    subgraph Sources["Android sources"]
        NL[NotifyListener<br/>notification access]
        PS[Phone state broadcast]
        MS[Media sessions]
        LOC[Location + Open-Meteo]
    end

    subgraph Features
        N[Notify]
        C[Calls]
        W[Weather]
        M[Music]
        AL[Alarms]
        B[Battery]
    end

    BS[BleService<br/>foreground service]
    BC[BleConnection<br/>GATT link]
    LS[(LogStore)]
    WATCH(((Watch)))

    MA -- connect / disconnect / send wifi --> BS
    PA -- save paired watch --> BS
    NL --> N --> BS
    PS --> C --> BS
    MS --> M --> BS
    W --> LOC
    W --> BS
    AA --> AL --> BS
    DA --> BS
    BS -- send --> BC -- write 6E400002 --> WATCH
    WATCH -- notify 6E400003 --> BC -- onLine --> BS
    BS -- onWatchLine dispatch --> C & W & M & AL & B
    B --> BA
    BC & BS --> LS --> LA
    APA -. settings .-> N
```

- **`BleService`** owns everything that must outlive the screens. Its companion object is the app's single entry point for talking to the watch: `send()`, `connect()`, `disconnect()`, `forget()`, plus the latest `state` / `status`.
- **`BleConnection`** knows only GATT: connect, retry, chunked writes, joining received chunks into lines. It reports through two callbacks, `onStatus` and `onLine`.
- **Feature objects** (`Calls`, `Weather`, `Music`, `Alarms`, `Battery`) are Kotlin `object`s. Each has a pure top-level function that builds its JSON (unit-tested on the JVM) and an `onWatch(...)` entry point for commands from the watch.
- **Screens** never hold the connection. They call `BleService` and read singletons (`LogStore`, `Battery`) that notify them through one `onChange` / `onStatus` callback while visible.

## Pairing and connection

### Scan and pair (`PairActivity`)

Home opens `PairActivity` when no watch is saved (or from its menu); the scan starts on open.

1. `startScan()` → `btReady()` checks BLUETOOTH_SCAN / CONNECT and that Bluetooth is on.
2. `bluetoothLeScanner.startScan()` with a `ScanFilter` on the Nordic UART service UUID, low-latency mode. A 10 s timer calls `onScanTimeout()`.
3. `scanCallback.onScanResult()` adds one card per new address (`deviceRow()`).
4. Tapping a card → `pick(device, name)`:
    - already bonded → `saved()` straight away;
    - not bonded → `device.createBond()`, and the user types the passkey shown on the watch.
5. `bondReceiver` gets `ACTION_BOND_STATE_CHANGED`: `BOND_BONDED` → `saved()`, `BOND_NONE` → "Pairing failed".
6. `saved()` → `BleService.save(address, name)` into SharedPreferences `ble` → `RESULT_OK`; `MainActivity.onActivityResult()` → `connect()`.

### Starting the service

```mermaid
sequenceDiagram
    participant UI as MainActivity
    participant S as BleService
    participant C as BleConnection
    UI->>UI: connect() → askBatteryExemption()
    UI->>S: BleService.connect(ctx)<br/>auto_connect = true, startForegroundService()
    S->>S: onCreate(): LogStore.init, new BleConnection,<br/>notification channel, startForegroundTypes(),<br/>register Bluetooth on/off + phone-state receivers
    S->>C: onStartCommand(): connection.start(savedAddress)
    C-->>S: onStatus(CONNECTING / CONNECTED / FAILED, text)
    S-->>UI: publish() → onStatus → showStatus()
```

- `startForegroundTypes()` asks for `connectedDevice | location`. Android refuses `location` without the permission or when started from the background (boot), so it falls back to `connectedDevice` alone. Weather then works only while the app is open, until the next Connect tap upgrades the type.
- `onStartCommand()` returns `START_STICKY`, so Android restarts the service if it is killed.
- **Disconnect** → `BleService.disconnect()`: `auto_connect = false`, `stopService()`. **Forget** also removes the saved address and name.
- After a reboot, `BootReceiver` starts the service if `shouldAutoConnect()` is true (auto-connect on and an address saved).

### One connection attempt (`BleConnection`)

Each step runs only after the previous step's GATT callback succeeds:

1. `connectNext()` → `attempt++`, status "Connecting (attempt n/10)", a 15 s timeout, `device.connectGatt(TRANSPORT_LE)`.
2. `onConnectionStateChange(CONNECTED)` → `discoverServices()`.
3. `onServicesDiscovered()` → finds TX `6E400003` and its CCCD, keeps RX `6E400002`, writes `01 00` to the CCCD to turn notifications on.
4. `onDescriptorWrite()` → `requestMtu(131)`.
5. `onMtuChanged()` → stores the MTU (stays 23 if refused) → `onReady()`: status CONNECTED, `attempt = 0`.

Any failed step, or the 15 s timeout, calls `fail(reason)`:

- `reset()` always `close()`s the GATT, otherwise Android leaks clients and starts failing with status 133.
- The next `connectNext()` runs after `min(1 s << attempt, 30 s)`: 2, 4, 8, 16, 30, 30 ... seconds.
- After the 10th failure the status is FAILED and retrying stops until Connect is pressed.
- A drop of a live link resets the counter: 10 fresh attempts, the first after 1 s.

Phone Bluetooth off → `onBluetoothOff()` drops the link without using an attempt. Bluetooth on → `onBluetoothOn()` → `start()` again.

### Status to the UI

`BleConnection.onStatus` → `BleService.setStatus()`:

- `publish()` stores `state` / `status` and calls `BleService.onStatus` (set by `MainActivity` in `onStart`, cleared in `onStop`).
- refreshes the foreground notification text;
- on CONNECTED calls `Calls.resend()`, `Music.resend()` and `Nav.resend()`, so the watch catches up on a ringing call, the current song and the current nav step.

## Sending and receiving

Every feature sends through one function, `BleService.send(json)`. Every incoming line is routed by one `when` on its `type` in `BleService.onWatchLine()`.

### Phone → watch

1. A feature builds its line with a pure function (`notifyJson`, `callJson`, `weatherJson`, `musicJson`, `alarmsJson`, `wifiJson`) and calls `BleService.send(json, logAs)`.
2. `BleService.send()` forwards to the live `BleConnection`, or returns "Watch service not running". It logs the line with `LogStore.phone()`; `logAs` replaces it when the line holds a secret (the Wi-Fi password is logged as `***`).
3. `BleConnection.send(text)` returns "Not connected" if the link is not ready. Otherwise it appends `\n`, encodes UTF-8 and cuts the bytes into `mtu - 3` chunks (128 bytes at MTU 131, 20 at the default 23) into `outQueue`.
4. `pump()` writes one chunk to RX `6E400002` and sets `writing = true`. Android allows only one GATT write in flight. The write type is "with response" when the characteristic supports it.
5. `onCharacteristicWrite()` clears `writing` and calls `pump()` for the next chunk. A failed write clears the whole queue.

`send()` returns `null` on success or a reason string, which screens show to the user (DebugActivity, the Wi-Fi Save dialog).

### Watch → phone

1. The watch notifies on TX `6E400003`. `onCharacteristicChanged()` copies the bytes (the API 33+ overload, or the deprecated one on Android 12) and calls `received()`.
2. `received()` hops to the main thread through `onMain()`, which drops callbacks from an old, closed GATT. It logs the raw chunk with `LogStore.watch()`.
3. `LineBuffer.feed(bytes)` joins chunks byte by byte and returns each complete line at `\n`. Working in bytes keeps a UTF-8 character that is split across two chunks intact. A buffer past 4096 bytes with no newline is reset.
4. Each line goes to `BleService.onWatchLine()`. It parses the JSON (bad lines are dropped) and dispatches on `type`:

| `type` | Handler |
| --- | --- |
| `call` | `Calls.onWatch(ctx, act)` |
| `weather` | `Weather.onWatch(ctx)` |
| `music` | `Music.onWatch(ctx, act)` |
| `alarm` | `Alarms.onWatch(ctx, act)` |
| `status` | `Battery.onWatch(ctx, json)` |

Any other `type` is ignored.

## Feature flows

### Notifications

```
Android posts a notification
→ NotifyListener.onNotificationPosted(sbn)
   skip: our own app, group summaries, ongoing notifications, apps not enabled
   (NotifySettings.isEnabled(appKey)), empty title and body
→ app label from PackageManager (package name for work-profile apps, + " (Work)")
→ notifyJson(sbn.key.hashCode(), app, title, body, NotifySettings.group(appKey))
→ BleService.send()
```

- `NotifyListener` runs only while the user has granted Notification access (Home → Access).
- `AppsActivity` lists launcher apps of every profile through `LauncherApps`. Each switch and group spinner writes to SharedPreferences `notify` through `NotifySettings`. Keys are `package#profileSerial`, so the same app in the personal and work profile has separate settings.
- `onListenerConnected()` also starts `Music`, and `onListenerDisconnected()` stops it, because reading other apps' media sessions needs the same access.

### Calls

```
TelephonyManager.ACTION_PHONE_STATE_CHANGED (receiver registered by BleService)
→ Calls.receiver.onReceive()
   with READ_CALL_LOG, Android sends each change twice; keep the one with the number
→ callStatus(lastState, state): RINGING → INCOMING, OFFHOOK after RINGING → ACCEPT,
   OFFHOOK otherwise → OUTGOING, IDLE → END
→ contactName(number) through ContactsContract.PhoneLookup (needs READ_CONTACTS)
→ callJson(status, number, name) → BleService.send()
   the line is kept in `current` until END, and resent by Calls.resend() on reconnect
```

Watch → phone: `{"type":"call","act":"ACCEPT"|"END"}` → `Calls.onWatch()` → `TelecomManager.acceptRingingCall()` / `endCall()` (needs ANSWER_PHONE_CALLS). The resulting state change comes back through the receiver as a normal status line.

### Weather

```
watch sends {"type":"weather"}
→ Weather.onWatch(ctx) → Weather.fetch(ctx, done)
   check ACCESS_COARSE_LOCATION
→ LocationManager.getCurrentLocation(FUSED, or NETWORK if no fused provider)
   no fresh fix → getLastKnownLocation(provider)
→ worker thread: download() → GET api.open-meteo.com/v1/forecast?... (10 s timeouts)
   placeName() through Geocoder (town, else district, else region)
→ weatherJson(response, place) → back on the main thread → BleService.send()
```

Failures (no permission, no location, network error) are written to the log; nothing is sent. `DebugActivity` calls the same `fetch()` to fill its weather form.

### Music

```
NotifyListener connected → Music.start()
→ MediaSessionManager.getActiveSessions() + addOnActiveSessionsChangedListener
→ watch(list): register a MediaController.Callback on every session
→ any playback-state or metadata change → update()
   current() = the session that is playing, else the first one
   musicState(PlaybackState) → PLAYING / PAUSED / STOPPED
→ musicJson(state, title, artist); sent only if it differs from the last line
   (position updates fire often and change nothing the watch shows)
```

Watch → phone: `{"type":"music","act":...}` → `Music.onWatch()` → `transportControls.play/pause/skipToNext/skipToPrevious`. `VOLUP` / `VOLDOWN` adjust the player's own volume, or the phone's media stream when there is no player.

### Alarms

The phone holds the master list in SharedPreferences `alarms` as JSON (`toStore` / `fromStore`).

```
AlarmsActivity: add / edit (TimePickerDialog → days + label dialog) / toggle / long-press delete
→ armed(now): a once alarm (days = 0) that is on gets dueAt = next time h:m comes round
→ update(list) → Alarms.save(): write prefs, and if CONNECTED → send alarmsJson(list)

watch sends {"type":"alarm","act":"sync"}
→ Alarms.onWatch() → Alarms.load() → BleService.send(alarmsJson(list))
```

- `alarmsJson()` sends only alarms that are on. At most 5 (`MAX_ON`) can be on; the screen refuses a sixth.
- `load()` calls `expire()`: a once alarm whose `dueAt` has passed is switched off, because the watch already rang it and dropped it.

### Battery

```
watch sends {"type":"status","bat":87,"chg":1}
→ Battery.onWatch() → parseStatus(): ignored without a bat of 0–100
→ stamped with the phone's time, appended to filesDir/battery.csv ("at,bat,chg")
   over 20,000 samples: drop the oldest and rewrite the file
→ onChange → BatteryActivity.render() → BatteryGraph.invalidate()
```

`BatteryGraph` is a custom `View` that draws the percentage line over the picked range (24 h / 7 days / 30 days), tinted bands while charging, and a tooltip for the reading nearest the finger.

### Wi-Fi

```
MainActivity Wi-Fi tile → wifiDialog() → Calculate → localGmtOffsetSec() (phone time zone, DST included) → Save
→ wifiError(ssid, pass, offset): SSID 1–32 bytes, not blank; password 8–63 chars; offset calculated
→ invalid: toast, dialog reopens with what was typed → must be CONNECTED
→ BleService.send(wifiJson(ssid, pass, offset), logAs = wifiJson(ssid, "***", offset))
→ the watch saves the network and restarts
```

The phone never stores the Wi-Fi credentials.

### Debug screen

`DebugActivity` sends mock `notify`, `call`, `weather` and `music` lines through the same `BleService.send()` path as real events, so the watch can be tested without a real call or player. Results show under each button and in Logs.

## Logging, storage and threading

### Log

- `LogStore.watch(text)` logs what came from the watch; `LogStore.phone(text)` logs what the phone sent or did.
- Each entry is timestamped and kept in two in-memory deques of the newest 500 lines, shown by `LogActivity` in two tabs.
- Every entry is also appended to `filesDir/ble_log.txt`, prefixed `W ` or `P `. Past 10 MB, `dropOldest()` cuts it to the newest 8 MB at a line boundary. Rewrites go through a temp file and a rename, so a crash never leaves a half-written log.
- `LogStore.init()` is called by every entry point (service, listener, each screen) because Android can start any of them first. It is safe to call more than once.

### Stored data

| Where | What | Owner |
| --- | --- | --- |
| SharedPreferences `ble` | watch address, name, `auto_connect` | `BleService` |
| SharedPreferences `notify` | enabled app keys, group per app | `NotifySettings` |
| SharedPreferences `alarms` | alarm list as JSON | `Alarms` |
| `filesDir/ble_log.txt` | BLE traffic log, max 10 MB | `LogStore` |
| `filesDir/battery.csv` | battery samples, max 20,000 | `Battery` |

### Threads

- Everything runs on the main thread: GATT callbacks are posted there by `onMain()`, broadcast receivers and media callbacks already arrive there.
- Two exceptions: `LogStore` writes the file on one background executor, in order; `Weather` downloads on a short-lived worker thread and posts the result back.

### Permissions

| Permission | Used for | Required |
| --- | --- | --- |
| BLUETOOTH_SCAN, BLUETOOTH_CONNECT | scan, pair, connect | yes |
| POST_NOTIFICATIONS | showing the foreground notification | no |
| READ_PHONE_STATE | call state | for calls |
| READ_CALL_LOG | caller number | no |
| READ_CONTACTS | caller name | no |
| ANSWER_PHONE_CALLS | ACCEPT / END from the watch | for call control |
| ACCESS_COARSE_LOCATION | weather | for weather |
| Notification access (Settings) | notifications and music | for those features |
| Battery optimisation exemption | staying connected in Doze | recommended |
