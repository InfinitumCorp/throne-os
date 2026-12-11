# Fleet Health Console™

*Infinitum Corporation® · THRONE][OS™*

Fleet Health Console™ shows the state of every device in a THRONE fleet — phones,
books, towers and racks — with each device's agent connection and threat posture.
The console itself derives nothing: an on-device agent reports, the console carries
and renders the report, and the device owner acknowledges what they have seen.

## Wire format — `fleet-health.v1`

One JSON document describes the whole fleet. Quantities travel as **integer
milli-units** so every platform decodes identical bytes; conversion happens only at
render time.

```json
{
  "schema": "fleet-health.v1",
  "units": { "battery": "PCT", "storage": "MB", "uptime": "MIN" },
  "fleet": "THRONE][OS",
  "devices": [
    {
      "id": "throne-phone-km4",
      "name": "THRONE PHONE",
      "model": "TECNO KM4",
      "platform": "android | ios | windows | linux",
      "role": "phone | book | tower | rack",
      "agentOnline": true,
      "lastSeenIso": "2026-12-06T21:35:00+03:00",
      "batteryPct": 82,
      "storageFreeMb": 42189,
      "totalStorageMb": 131072,
      "uptimeMin": 2250,
      "vpnActive": true,
      "threatLevel": "clear | watch | alert",
      "osVersion": "Android 15 / HiOS 15"
    }
  ]
}
```

Validation rules shared by all platforms (enforced in each parser):

- `schema` must be exactly `fleet-health.v1`; `units` must be exactly PCT / MB / MIN.
- Device ids match `[a-z0-9-]+` and are unique; names/models ≤ 80 chars.
- `platform` ∈ android|ios|windows|linux; `role` ∈ phone|book|tower|rack.
- `batteryPct` ∈ 0…100 when present; storage figures ≥ 0 and free ≤ total.
- `threatLevel` parses case-insensitively; unknown levels fail loudly.

## Where it ships

| Platform | Surface | Code |
|---|---|---|
| Android | Cumulus://Suite → "Fleet" section, `FleetConsoleActivity` | `libs/throne-core` (`core/fleet`), `libs/throne-ui` (`FleetUi.kt`), `apps/throne-suite` |
| Windows | THRONE Fleet Console (Electron) with Chat + Terminal | `windows/fleet-console/`, CI `.github/workflows/windows-fleet-console.yml` |
| iOS | THRONE Fleet Companion (SwiftUI) | `ios/FleetCompanion/`, CI `.github/workflows/ios-build.yml` |
| Design | Design system, DTCG tokens, Figma-ready frames | `design/fleet-console/` |

The bundled demo document (`fleet-seed.json`) is byte-identical across all three
platforms; a canonical copy lives at
`apps/throne-suite/src/main/assets/fleet-seed.json`.

## Threat language

Threat is glyph-first and never colour-only:

- `CLEAR` — outlined circle. Nothing owed.
- `WATCH` — half-filled circle. Device owed attention when last seen.
- `ALERT` — filled ring with core dot, ink hairline around the pill, ACKNOWLEDGE action.

Colour appears only as small dots/pills echoing the label (watch amber `#E0A83A`,
alert red `#B3261E`); surfaces stay monochrome per house brand law.

## Acknowledgements

An acknowledgement means "a human on this device saw this alert." Acks are local to
the device that made them (SharedPreferences on Android, `acks.json` in userData on
Windows, UserDefaults suite `throne.fleet.acks` on iOS) because they carry no secret
material and no cross-device sync exists yet.

## What this console does not claim

It is not certification evidence and not a security control. It renders whatever its
agents published most recently; nothing more. Military-grade is not a claim this
project prints unless a named lab evaluates a named module, device and configuration.
