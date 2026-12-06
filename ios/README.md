# THRONE][OS™ — Fleet Health Console™ · iOS Companion

**THRONE Fleet Companion** — SwiftUI console for the THRONE][OS device fleet
(Infinitum Corporation®). Offline-first: state ships from
`FleetCompanion/Resources/FleetSeed.json` (`fleet-health.v1`, integer
milli-units — storage MB, uptime minutes), acknowledgements persist locally.

Wire contract: see [docs/FLEET-CONSOLE.md](../docs/FLEET-CONSOLE.md); the seed is
byte-identical across Android, Windows and iOS.

## Layout

```
ios/
├── project.yml                      # XcodeGen manifest (iOS 17.0)
├── README.md
└── FleetCompanion/
    ├── Sources/
    │   ├── FleetCompanionApp.swift  # @main entry point
    │   ├── Models/FleetDevice.swift # schema model + ThreatLevel + summary/ack
    │   ├── State/ConsoleStore.swift # @Observable store, seed loader, ack persistence
    │   ├── Views/ConsoleView.swift  # NavigationStack, SummaryStrip chips
    │   ├── Views/DeviceCardView.swift # hydrated white tile, ThreatPill, ACK button
    │   └── Support/Color+Hex.swift  # Color(hex:) initializer
    ├── Tests/
    │   └── FleetDeviceTests.swift   # XCTest domain suite
    └── Resources/
        ├── FleetSeed.json           # fleet-health.v1 demo payload
        └── Assets.xcassets          # AccentColor (light/dark) + AppIcon placeholder
```

## Building

```bash
brew install xcodegen            # once
cd ios
xcodegen generate                # emits FleetCompanion.xcodeproj
open FleetCompanion.xcodeproj
```

Requirements: macOS with Xcode 15+ (Swift 5.9, iOS 17 SDK). No CocoaPods, no
external dependencies. `swiftlint`-free by construction.

## Testing

```bash
xcodebuild test \
  -project FleetCompanion.xcodeproj \
  -scheme FleetCompanion \
  -destination 'platform=iOS Simulator,name=iPhone 15'
```

CI runs exactly this on `macos-14` — workflow:
[`.github/workflows/ios-build.yml`](../.github/workflows/ios-build.yml),
manual `workflow_dispatch` only, uploads DerivedData logs as artifact.

## Domain contract

- Schema `fleet-health.v1`: `units` descriptor decodes-and-ignores
  (`[String:String]?` semantics); all quantities integral for byte-consistent
  cross-platform decode.
- Derived presentation units: GB = MB ÷ 1024, hours = min ÷ 60 (`%.1f`).
- Threat posture: `clear` → `circle.fill`,
  `watch` → `circle.lefthalf.filled`,
  `alert` → `exclamationmark.circle.fill`.
- ACK lifecycle: pure transform `FleetState.acknowledging(deviceId:)`
  settles `alert → watch → clear`; ids persist in UserDefaults suite
  `throne.fleet.acks`; restored acks replay onto each load.

## UX notes

Dynamic Type throughout (`title2/headline/caption` semantic fonts); reduced
motion strips implicit animations via transaction override; VoiceOver labels
on cards, chips, pills, ack button; trust-line
“AI-powered. Blockchain-governed™.” renders once below the last card.

---
*AI-powered. Blockchain-governed™.*
