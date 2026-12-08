# Plan 4: Weather on the watch

## Flow
Watch sends `{"type":"weather"}` → phone gets its location → asks Open-Meteo → sends one `weather` line back. Message fields: [protocol.md](protocol.md).

## Phone side
`weather/Weather.kt`:
- Location: `LocationManager.getCurrentLocation` (fused provider, network if there isn't one), city-level (`ACCESS_COARSE_LOCATION`). Falls back to the last location this run, then Android's last known one.
- Weather: `https://api.open-meteo.com/v1/forecast` (free, no API key). °C and km/h are its defaults. `timezone=auto` makes high/low/rain the local day.
- Condition: Open-Meteo's WMO `weather_code` → `txt` on the phone (`wmoText`).
- Place name: Android `Geocoder` (town, else district, else state).
- No caching: one request per watch ask.

Permissions (asked on app start, optional): Location ("While using the app" is enough).

## Background
`BleService` runs as `connectedDevice|location`, so weather works with the app closed. Android refuses the location type without the permission or when the service starts from the background (after a reboot). Then it runs as `connectedDevice` only, and weather works only while the app is open. Tapping Connect adds the location type again.

## Debug screen
Home > Debug > "Debug: weather": eight editable fields, **Fetch** (fills them from the real location + Open-Meteo, shows the line) and **Send** (sends the fields through `BleService.send`).

## Status
Implemented in `android/`. Unit tests pass and the debug APK builds; **not yet tried on the watch**.
