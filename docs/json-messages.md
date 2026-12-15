# NSW watch ↔ phone JSON messages

Every message between the phone and the watch is one JSON object on one line, ended by `\n`. The `type` field says what it is. The phone sends 7 types and the watch sends 5. How the app builds and routes these lines is described in [architecture.md](architecture.md).

## Transport

| Item | Value |
| --- | --- |
| Service | Nordic UART, `6E400001-B5A3-F393-E0A9-E50E24DCCA9E` |
| Phone → watch | write to RX `6E400002-B5A3-F393-E0A9-E50E24DCCA9E` |
| Watch → phone | notify on TX `6E400003-B5A3-F393-E0A9-E50E24DCCA9E` (CCCD `00002902`, set to `01 00` by the phone) |
| MTU | phone requests 131 → 128-byte writes; 23 → 20-byte writes if refused |
| Framing | UTF-8 JSON + `\n`; no `GB(...)` wrapper |

- A line longer than one write arrives in several chunks. The receiver joins bytes until `\n`. The phone does this in `LineBuffer`; the watch must do the same.
- A receiver ignores lines that are not valid JSON and `type` values it does not know.
- `type`, `status`, `state` and `act` values are compared case-insensitively. Senders use the case shown here.

## Message index

| Direction | `type` | Sent when | Phone code |
| --- | --- | --- | --- |
| Phone → watch | `notify` | an enabled app posts a notification | `notifyJson()` in `notify/Notify.kt` |
| Phone → watch | `call` | phone call state changes; resent on reconnect | `callJson()` in `call/Calls.kt` |
| Phone → watch | `weather` | reply to the watch's `weather` request | `weatherJson()` in `weather/Weather.kt` |
| Phone → watch | `music` | player track or state changes; resent on reconnect | `musicJson()` in `music/Music.kt` |
| Phone → watch | `alarm` | reply to `sync`; any alarm edit while connected | `alarmsJson()` in `alarm/Alarms.kt` |
| Phone → watch | `wifi` | user taps Save in Watch Wi-Fi | `wifiJson()` in `wifi/Wifi.kt` |
| Phone → watch | `nav` | Google Maps navigation step changes; resent on reconnect | `navJson()` in `nav/Nav.kt` |
| Watch → phone | `status` | watch battery reading | `Battery.onWatch()` |
| Watch → phone | `alarm` | watch asks for the alarm list | `Alarms.onWatch()` |
| Watch → phone | `weather` | watch asks for the weather | `Weather.onWatch()` |
| Watch → phone | `call` | user accepts or ends a call on the watch | `Calls.onWatch()` |
| Watch → phone | `music` | user presses a music control on the watch | `Music.onWatch()` |

Request / reply pairs: watch `weather` → phone `weather`; watch `alarm` `sync` → phone `alarm`. Watch `call` and `music` commands are answered indirectly: the phone's state changes and it sends a normal `call` / `music` line. Volume changes and `status` get no reply.

## Phone → watch

### `notify`: app notification

```json
{"type":"notify","id":123,"src":"WhatsApp","title":"Alice","body":"Hi","group_name":"Messages"}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | int | Hash of the Android notification key. The same id again = the same notification, updated. |
| `src` | string, ≤ 32 chars | App name. Work-profile apps end in ` (Work)`. |
| `title` | string, ≤ 64 chars | Notification title, may be empty. |
| `body` | string, ≤ 200 chars | Notification text, may be empty (never both empty). |
| `group_name` | string | `Office`, `Messages`, `Calls` or `Others`. The watch treats unknown or missing values as `Others`. |

- Sent only for apps switched on in the Apps screen, with the group chosen there.
- Not sent: group summaries, ongoing notifications (music players, downloads), the companion app's own.
- Missed calls arrive this way too, from the dialer app, if it is switched on (group `Calls`).
- The length limits are guesses until the firmware buffer size is known (`SRC_MAX`, `TITLE_MAX`, `BODY_MAX`).

### `call`: call status changed

```json
{"type":"call","status":"INCOMING","name":"Alice","number":"+491234"}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `status` | string | `INCOMING`, `ACCEPT`, `OUTGOING` or `END` (below). |
| `name` | string, ≤ 32 chars | Contact name. Empty if not a contact or without Contacts permission. |
| `number` | string | Caller number. Empty for hidden numbers or without Call log permission. |

| `status` | When |
| --- | --- |
| `INCOMING` | The phone starts ringing. |
| `ACCEPT` | A ringing call was answered, on the phone or from the watch. |
| `OUTGOING` | The user started a call on the phone. |
| `END` | The call is over: declined, missed or hung up. |

- Possible sequences: `INCOMING → ACCEPT → END`, `INCOMING → END`, `OUTGOING → END`.
- When the watch connects during a ringing or ongoing call, the phone resends the last status.
- A call that ends while the watch is disconnected sends nothing, so the watch should close its call screen when the link drops.

### `weather`: current weather

```json
{"type":"weather","temp":24.3,"hi":29.1,"lo":18.6,"hum":62,"rain":40,"wind":11.2,"txt":"Partly cloudy","loc":"Pune"}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `temp` | number, °C | Current temperature. |
| `hi` / `lo` | number, °C | Today's highest / lowest temperature. |
| `hum` | number, % | Current relative humidity. |
| `rain` | number, % | Today's highest chance of precipitation; `0` where not available. |
| `wind` | number, km/h | Current wind speed at 10 m. |
| `txt` | string | Condition text (below). |
| `loc` | string, ≤ 32 chars | Town or city. Empty if it can't be looked up. |

`txt` is mapped from the Open-Meteo WMO weather code by `wmoText()`:

| WMO code | `txt` |
| --- | --- |
| 0 | `Clear` |
| 1 | `Mostly clear` |
| 2 | `Partly cloudy` |
| 3 | `Overcast` |
| 45, 48 | `Fog` |
| 51–57 | `Drizzle` |
| 61–67 | `Rain` |
| 71–77, 85, 86 | `Snow` |
| 80–82 | `Showers` |
| 95–99 | `Thunderstorm` |
| other | `Unknown` |

- Numbers may have decimals.
- If the phone cannot get a location or the forecast, it sends nothing and writes the reason to its log.

### `music`: phone media player changed

```json
{"type":"music","state":"PLAYING","track":"Song","artist":"Band"}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `state` | string | `PLAYING`, `PAUSED` or `STOPPED`. |
| `track` | string, ≤ 64 chars | Song title. Empty if the player doesn't say. |
| `artist` | string, ≤ 64 chars | Artist, else album artist. Empty if the player doesn't say. |

| Android `PlaybackState` | `state` |
| --- | --- |
| `PLAYING`, `BUFFERING`, `CONNECTING` | `PLAYING` |
| `PAUSED` | `PAUSED` |
| anything else, or no player | `STOPPED` |

- `STOPPED` always means no song: `track` and `artist` are sent empty. `PAUSED` means a song is loaded but not playing.
- Taken from the player that is playing, else the most recent one. Needs Notification access.
- Sent only when the line differs from the last one sent. Resent when the watch connects.

### `alarm`: the alarm list

```json
{"type":"alarm","list":[{"h":7,"m":30,"days":31,"label":"Work"},{"h":9,"m":0,"days":0,"label":""}]}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `list` | array | The enabled alarms, 0–5 entries. |
| `list[].h` | int 0–23 | Hour, watch local time. |
| `list[].m` | int 0–59 | Minute. |
| `list[].days` | int 0–127 | Repeat days as bits (below). `0` = once. |
| `list[].label` | string, ≤ 20 chars | May be empty. |

| Day | Mon | Tue | Wed | Thu | Fri | Sat | Sun |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Bit | 1 | 2 | 4 | 8 | 16 | 32 | 64 |

Examples: `31` = weekdays, `96` = weekends, `127` = every day.

- Every alarm in `list` rings. An empty `list` clears the watch's alarms.
- The watch replaces its whole list each time: no ids, no merging.
- A once alarm (`days: 0`) rings the next time `h:m` comes round, then the watch drops it. The phone switches it off at the same moment, so it is not sent again.
- Sent as the reply to `sync`, and whenever the user changes any alarm while the watch is connected. Not sent on connect: the watch asks.

### `wifi`: the watch's Wi-Fi network

```json
{"type":"wifi","ssid":"Home","pass":"secret123","gmt_offset_sec":19800}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `ssid` | string, 1–32 bytes | Network name. |
| `pass` | string, 8–63 chars | Password. Required: open networks are not supported. |
| `gmt_offset_sec` | int, -43200…50400 | Phone's current UTC offset in seconds, DST included (19800 = GMT+05:30). |

- All fields are required; the phone refuses to send until the user taps Calculate for the offset.
- Sent only when the user taps Save and confirms, while the watch is connected. Not resent on connect.
- The watch saves it, replacing any earlier network, and restarts.
- The phone does not keep it, and its log shows `pass` as `***`.

### `nav`: Google Maps navigation

```json
{"type":"nav","instr":"High St towards Null St","distance":966,"action":"continue","eta":"08:39"}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `instr` | string, ≤ 64 chars | Instruction text from Maps. |
| `distance` | int, metres | Distance to the next step; `0` if Maps doesn't show one. |
| `action` | string | `continue`, `left`, `left_slight`, `left_sharp`, `right`, `right_slight`, `right_sharp`, `keep_left`, `keep_right`, `uturn_left`, `uturn_right`, `offroute`, `roundabout_left`, `roundabout_right`, `roundabout_straight`, `roundabout_uturn`, `finish`. The watch shows a generic icon for anything else. |
| `eta` | string `HH:MM`, 24 h | Arrival time; empty if Maps doesn't show one. |

- Read from Maps' ongoing navigation notification; needs Notification access. Not affected by the Apps screen.
- `action` is guessed from English keywords in `instr` (`navAction()`).
- Sent only when the line differs from the last one sent. Resent when the watch connects.
- When navigation ends the phone sends `{"type":"nav"}` with no other fields: the watch closes its nav screen.
- The phone log shows Maps' raw title/text/subtext for each change, to tune the parsing.

## Watch → phone

### `status`: watch battery

```json
{"type":"status","bat":87,"chg":1}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `bat` | int 0–100 | Battery %. Lines without it, or outside 0–100, are ignored. |
| `chg` | int | `1` charging, `0` not. |

The phone stamps each line with its own time and plots it in Home → Watch battery, kept across restarts until the user taps Clear. No reply. Send it as often as a point on the graph is wanted, for example on connect and every few minutes.

### `alarm`: ask for the alarm list

```json
{"type":"alarm","act":"sync"}
```

The phone replies at once with an `alarm` line. Any other `act` is logged and ignored.

### `weather`: ask for the weather

```json
{"type":"weather"}
```

The phone replies with a `weather` line, usually within a few seconds (location fix + HTTP request).

### `call`: act on the current call

```json
{"type":"call","act":"ACCEPT"}
```

| `act` | Phone does |
| --- | --- |
| `ACCEPT` | Answers the ringing call. |
| `END` | Rejects the ringing call, or hangs up the ongoing one. |

Needs the phone's ANSWER_PHONE_CALLS permission. Any other `act` is logged and ignored. The result comes back as a normal `call` status (`ACCEPT` or `END`).

### `music`: control the phone's player

```json
{"type":"music","act":"PLAY"}
```

| `act` | Phone does |
| --- | --- |
| `PLAY` / `PAUSE` | Plays / pauses the current player. |
| `NEXT` / `PREV` | Next / previous track. |
| `VOLUP` / `VOLDOWN` | Volume one step up / down: the player's own volume (also right for Cast), else the phone's media volume. Works without a player. |

Any other `act` is logged and ignored. Play, pause and track changes come back as a normal `music` line; volume changes send nothing.
