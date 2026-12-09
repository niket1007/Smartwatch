# Phone ↔ watch protocol

The single list of every message the phone and the watch exchange. Update this file in the same change that adds or changes a message.

## Transport
- BLE, Nordic UART service `6E400001-B5A3-F393-E0A9-E50E24DCCA9E`.
  - Phone → watch: write to `6E400002`.
  - Watch → phone: notify on `6E400003`.
- One plain JSON object per line, ended by `\n`. No `GB(...)` wrapper.
- Lines longer than one BLE write (up to 128 bytes with MTU 131, 20 if the MTU request is refused) arrive in several pieces. Join them until the `\n`. Both sides must do this.
- `type` selects the message. A receiver ignores lines it can't parse and `type` values it doesn't know.
- Values are compared case-insensitively. Senders use the case shown here.

## Phone → watch

### `notify`: app notification
```json
{"type":"notify","id":123,"src":"WhatsApp","title":"Alice","body":"Hi","group_name":"Messages"}
```
| Field | Meaning |
|---|---|
| `id` | Number for this notification. The same id again means the same notification, updated. |
| `src` | App name, max 32 chars. Work-profile apps end in ` (Work)`. |
| `title` | Max 64 chars. |
| `body` | Max 200 chars. |
| `group_name` | `Office`, `Messages`, `Calls` or `Others`. Treat unknown or missing values as `Others`. |

Sent for apps switched on in the app's Apps screen. Missed calls arrive this way too, from the phone's dialer app, if it's switched on (use group `Calls`).

### `call`: call status changed
```json
{"type":"call","status":"INCOMING","name":"Alice","number":"+491234"}
```
| `status` | When |
|---|---|
| `INCOMING` | The phone starts ringing. |
| `ACCEPT` | A ringing call was answered, on the phone or from the watch. |
| `OUTGOING` | The user started a call from the phone. |
| `END` | The call is over: declined, missed or hung up. |

- `name`: contact name, max 32 chars. Empty if the caller isn't a contact or Contacts permission is off.
- `number`: empty for hidden numbers or without Call log permission.
- Possible sequences:
  - `INCOMING` → `ACCEPT` → `END`
  - `INCOMING` → `END`
  - `OUTGOING` → `END`
- When the watch connects during a ringing or ongoing call, the phone resends the last status. A call that ended while the watch was disconnected sends nothing, so the watch should close its call screen when the link drops.

### `weather`: current weather, the reply to the watch's `weather` request
```json
{"type":"weather","temp":24.3,"hi":29.1,"lo":18.6,"hum":62,"rain":40,"wind":11.2,"txt":"Partly cloudy","loc":"Pune"}
```
| Field | Meaning |
|---|---|
| `temp` | Current temperature, °C. |
| `hi` / `lo` | Today's highest / lowest temperature, °C. |
| `hum` | Current relative humidity, %. |
| `rain` | Today's highest chance of precipitation, %. `0` where it isn't available. |
| `wind` | Current wind speed at 10 m, km/h. |
| `txt` | Condition text, e.g. `Clear`, `Partly cloudy`, `Rain`, `Thunderstorm`. |
| `loc` | Town or city name, max 32 chars. Empty if it can't be looked up. |

Numbers may have decimals. If the phone can't get a location or the weather, it sends nothing and writes the reason to its log.

### `music`: the phone's media player changed
```json
{"type":"music","state":"PLAYING","track":"Song","artist":"Band"}
```
| Field | Meaning |
|---|---|
| `state` | `PLAYING`, `PAUSED` or `STOPPED` (no player, or the player stopped). |
| `track` | Song title, max 64 chars. Empty if the player doesn't say. |
| `artist` | Max 64 chars. Empty if the player doesn't say. |

- Sent when the track or state changes, from whichever app is playing (else the most recent player). Needs Notification access.
- `STOPPED` always means no song: `track` and `artist` are empty. `PAUSED` means a song is loaded but not playing.
- When the watch connects, the phone resends the last line.

### `alarm`: the alarm list, the reply to the watch's `alarm` `sync`
```json
{"type":"alarm","list":[{"h":7,"m":30,"days":31,"label":"Work"},{"h":9,"m":0,"days":0,"label":""}]}
```
| Field | Meaning |
|---|---|
| `h` / `m` | Hour 0–23, minute 0–59, watch local time. |
| `days` | Repeat days as bits: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64. `0` = once: rings the next time `h:m` comes round, then the watch drops it from its list. |
| `label` | Max 20 chars, may be empty. |

- Only enabled alarms, at most 5. Every alarm in `list` rings. An empty `list` clears the watch's alarms.
- The watch replaces its whole list each time. No ids, no merging.
- Sent as the reply to `sync`, and whenever the user changes any alarm in the app while the watch is connected. Not sent on connect: the watch asks.
- The phone switches a once alarm off itself when its time passes, so it isn't sent again after the watch dropped it.

### `wifi`: the watch's Wi-Fi network
```json
{"type":"wifi","ssid":"Home","pass":"secret123"}
```
| Field | Meaning |
|---|---|
| `ssid` | Network name, 1–32 bytes. |
| `pass` | Password, 8–63 chars, or empty for an open network. |

- Sent only when the user taps Save in the app (after confirming) while the watch is connected. Not resent on connect.
- The watch saves it, replacing any earlier network, and restarts.
- The phone doesn't keep it, and its log shows `pass` as `***`.

## Watch → phone

### `status`: watch battery
```json
{"type":"status","bat":87,"chg":1}
```
| Field | Meaning |
|---|---|
| `bat` | Battery, 0–100 %. Lines without it, or outside 0–100, are ignored. |
| `chg` | `1` charging, `0` not. |

The phone stamps each line with its own time and plots it in Home > Watch battery (kept across restarts until the user taps Clear). No reply. Send it as often as a point on the graph is wanted, e.g. on connect and every few minutes.

### `alarm`: ask for the alarm list
```json
{"type":"alarm","act":"sync"}
```
The phone answers with an `alarm` line straight away. Any other `act` is written to the phone's log and ignored.

### `weather`: ask for the current weather
```json
{"type":"weather"}
```
The phone answers with a `weather` line, usually within a few seconds.

### `call`: act on the current call
```json
{"type":"call","act":"ACCEPT"}
```
| `act` | Phone does |
|---|---|
| `ACCEPT` | Answers the ringing call. |
| `END` | Rejects the ringing call, or hangs up the ongoing one. |

Anything else is written to the phone's log and ignored. The phone reports the result as a normal `call` status (`ACCEPT` or `END`).

### `music`: control the phone's media player
```json
{"type":"music","act":"PLAY"}
```
| `act` | Phone does |
|---|---|
| `PLAY` / `PAUSE` | Plays / pauses the current player. |
| `NEXT` / `PREV` | Next / previous track. |
| `VOLUP` / `VOLDOWN` | Media volume one step up / down (also without a player). |

Anything else is written to the phone's log and ignored. Play/pause/track changes come back as a normal `music` line; volume changes send nothing.
