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

## Watch → phone

### `call`: act on the current call
```json
{"type":"call","act":"ACCEPT"}
```
| `act` | Phone does |
|---|---|
| `ACCEPT` | Answers the ringing call. |
| `END` | Rejects the ringing call, or hangs up the ongoing one. |

Anything else is written to the phone's log and ignored. The phone reports the result as a normal `call` status (`ACCEPT` or `END`).
