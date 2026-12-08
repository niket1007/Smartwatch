# Plan 6: Alarms on the watch

## Flow
The user sets alarms in the app. The watch asks with `{"type":"alarm","act":"sync"}` → the phone answers with its **enabled** alarms as one `alarm` line → the watch replaces its list with it and rings the alarms on its own. Once the watch has the list it doesn't need the phone: alarms still ring when the link is down or BLE is off for low battery.

The phone holds the master list. The watch only stores a copy, shows it and rings it. In v1 the watch can't edit the list.

## Messages (add to [protocol.md](protocol.md))
Watch → phone, to ask for the list (same `type` for the request and the reply, like `weather`):
```json
{"type":"alarm","act":"sync"}
```
The watch decides when to ask, e.g. on connect, on boot, or when its Alarms screen opens. Any other `act` is written to the phone's log and ignored.

Phone → watch, the reply:
```json
{"type":"alarm","list":[{"h":7,"m":30,"days":31,"label":"Work"},{"h":9,"m":0,"days":0,"label":""}]}
```
| Field | Meaning |
|---|---|
| `h` / `m` | Hour 0–23, minute 0–59, watch local time. |
| `days` | Repeat days as bits: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64. `0` = once: rings the next time `h:m` comes round, then the watch drops it from its list. |
| `label` | Max 20 chars, may be empty. |

- Only enabled alarms are sent, so every alarm in `list` rings. Disabled alarms stay on the phone.
- At most 5 alarms: the app won't let the user switch on a 6th. An empty `list` clears the watch's alarms.
- Sent as the reply to `sync`, and pushed whenever any alarm is added, edited, deleted or switched on/off in the app while the watch is connected. The phone doesn't send it on connect: the watch's `sync` covers that.
- The watch replaces its whole list each time. No ids and no merging.
- 5 alarms come to about 250 bytes, so the line arrives in several BLE writes, joined as usual.

## Once alarms (`days: 0`)
The watch drops a once alarm after it rings, but the phone never hears about it. If the phone still had it enabled, the next send would put it back and it would ring again the next day. So the phone saves when the alarm is due (`dueAt`, epoch ms, worked out when it's saved or switched on). Before each send, and when the Alarms screen opens, any once alarm with `dueAt < now` is switched off on the phone. It then isn't sent, so both sides drop it without any message back.

## Phone side
`alarm/Alarms.kt`:
- `data class Alarm(h, m, days, on, label, dueAt)`, saved as a JSON array in SharedPreferences (`alarms`).
- `alarmsJson(list)` is a pure function, like `weatherJson`. It keeps only the enabled alarms.
- `Alarms.save(ctx, list)` expires old once alarms, saves the list and pushes it with `BleService.send`. Every change in the screen goes through it.
- `Alarms.onWatch(ctx, act)`: `sync` → expire once alarms, send the list. Wired in `BleService.onWatchLine` as `"alarm" -> Alarms.onWatch(this, json.optString("act"))`, next to `weather`.

`alarm/AlarmsActivity.kt`: a list of rows (time, days, label, on/off switch).
- **Add**: the system `TimePickerDialog`, then a small dialog with 7 day checkboxes and a label field.
- Tap a row to edit it, long-press to delete it.
- The 5-enabled limit: switching on a 6th is refused ("Max 5 alarms on. Turn one off first."). A new alarm starts on, or is saved off with a message when 5 are already on. Disabled alarms have no limit.
- Delete asks for confirmation.

Home gets an "Alarms" card that opens the screen. No new permissions. The phone itself never rings: the watch is the alarm.

## Watch side (firmware)
- Send `{"type":"alarm","act":"sync"}` after connecting (and whenever else it wants the latest list).
- Parse the `alarm` reply, keep the list in RAM and in flash, so it survives a reboot or a dead battery.
- Every minute, compare the clock against each alarm in the list. For repeating alarms check today's bit in `days`.
- Ring: vibrate and show a screen with **Dismiss** and **Snooze**. Snooze adds 10 minutes and happens only on the watch. If the user does nothing, stop after 1 minute.
- A once alarm is removed from the list after it rings (and from flash).
- Alarms screen: shows the list, read-only.

## Check
`AlarmTest.kt` checks the `alarmsJson` output (only enabled alarms, bits, label cut to 20 chars, empty list), that a once alarm whose `dueAt` has passed is left out, and that switching on a 6th alarm is refused.

## Later
- **Watch clock.** Alarms depend on the watch's clock being right, and no message sets it yet. A separate change will add that.

## Status
Phone side implemented in `android/` (`alarm/Alarms.kt`, `alarm/AlarmsActivity.kt`, Home > Alarms). Unit tests pass and the debug APK builds; **not yet tried on the watch**. Watch firmware not started.
