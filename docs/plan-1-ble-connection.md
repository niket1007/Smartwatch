# Plan 1: BLE connection (done, commit c4b4c4e)

Goal: the Android app pairs with the watch and keeps a BLE link alive. Nothing is sent to the watch yet.

## What was built (`android/`)
- **Pairing**: Scan (10 s) lists nearby devices, tap the watch, pair with the passkey shown on the watch. Saved address/name in SharedPreferences. Forget clears it.
- **BleService** (foreground service, type `connectedDevice`): owns the connection so it survives the app being closed. Started by Connect, by `BootReceiver` after reboot, and by `START_STICKY` restarts. Disconnect turns auto-connect off, also across reboots.
- **BleConnection**: one GATT link to the watch's Nordic UART service.
  - Attempt = connect, discover services, enable notifications on `6E400003`, request MTU 131.
  - A failed step or an attempt over 15 s counts as one failure.
  - Up to 10 attempts, backoff 2, 4, 8 ... capped at 30 s, then "Failed". The counter resets after each successful connection.
  - Phone Bluetooth off drops the link without burning attempts; Bluetooth on restarts the cycle.
- **LogStore / LogActivity**: BLE traffic log, `W` lines from watch and `P` lines sent by phone, one file, 10 MB cap (trimmed to 8 MB), screen shows the newest 500 per side.
- **MainActivity**: status dot, Connect / Disconnect / Forget, Scan, Logs.

## Protocol
Nordic UART, one plain stringified JSON per line (no `GB(...)` wrapper), terminated by a newline character. Key `"type"` is the message type (loosely modelled on the Bangle.js protocol, reference only, AGPL, no code copied). Phone to watch writes go to `6E400002`; first used in Plan 2.

## Not in Plan 1
Sending anything to the watch, notifications, settings screens.
