# Plan 3: Phone calls on the watch

## Phone -> watch (every call state change)
```
{"type":"call","status":"INCOMING","name":"Alice","number":"+491234"}
```
| Android change | `status` |
|---|---|
| idle -> ringing | `INCOMING` |
| ringing -> in call | `ACCEPT` |
| idle -> in call (dialing) | `OUTGOING` |
| ringing or in call -> idle | `END` (declined, missed or hung up) |

Flows the watch sees:
- `INCOMING` -> `ACCEPT` -> `END`
- `INCOMING` -> `END`
- `OUTGOING` -> `END` (no `ACCEPT`: when the other side answers is not reported)

- `number` is empty without the Call log permission or for hidden numbers; `name` is empty without Contacts permission or if not a contact (max 32 chars).

## Watch -> phone
```
{"type":"call","act":"ACCEPT"}
```
| `act` | Phone does |
|---|---|
| `ACCEPT` | answers the ringing call |
| `END` | rejects the ringing call / hangs up the ongoing one |

## Missed calls
Not sent by this code: the dialer app posts its own missed-call notification. Switch the dialer on in the Apps screen with group `Calls` to forward it.

One JSON per line, newline-terminated; the phone joins MTU chunks until the newline.

## Phone side
`call/Calls.kt`: `ACTION_PHONE_STATE_CHANGED` receiver registered by `BleService` while it runs; actions via `TelecomManager.acceptRingingCall()` / `endCall()`.
Permissions (asked on app start, all optional): Phone (`READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`), Call log (number), Contacts (name).

## Debug screen
Home > Debug has a "Mock call" section: caller name, number, and one button per status (`INCOMING`, `ACCEPT`, `OUTGOING`, `END`), sent through the same `callJson` + `BleService.send` path as real calls. The watch's ACCEPT / END replies show in Logs; with no real call, END only logs "no call to end".

## Reconnect
If the watch (re)connects while a call is ringing or ongoing, the phone resends the last status line (`INCOMING`, `ACCEPT` or `OUTGOING`), so the watch's call screen matches the phone. A call that ended while disconnected sends nothing.

## Status
Implemented in `android/` (`call/Calls.kt`, Debug screen). Unit tests pass and the debug APK builds; **not yet tried on the watch**.

Full message list: [protocol.md](protocol.md).
