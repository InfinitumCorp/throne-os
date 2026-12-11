//
//  FleetDeviceTests.swift
//  FleetCompanionTests
//
//  THRONE][OS™ — Fleet Health Console™ domain tests.
//
//  Covers: fleet-health.v1 decoding (integer milli-units), summary counts,
//  acknowledgement immutability, threat display mapping, unit conversions.
//

import XCTest

@testable import FleetCompanion

final class FleetDeviceTests: XCTestCase {

    // MARK: Fixture

    /// Mirrors Resources/FleetSeed.json byte-for-byte in semantics.
    private static let seedJSON = """
    {"schema":"fleet-health.v1","units":{"battery":"PCT","storage":"MB","uptime":"MIN"},"fleet":"THRONE][OS","devices":[{"id":"throne-phone-km4","name":"THRONE PHONE","model":"TECNO KM4","platform":"android","role":"phone","agentOnline":true,"lastSeenIso":"2026-12-06T21:35:00+03:00","batteryPct":82,"storageFreeMb":42189,"totalStorageMb":131072,"uptimeMin":2250,"vpnActive":true,"threatLevel":"clear","osVersion":"Android 15 / HiOS 15"},{"id":"throne-book","name":"#THRONE Book","model":"Book 14","platform":"windows","role":"book","agentOnline":true,"lastSeenIso":"2026-12-06T21:33:00+03:00","batteryPct":64,"storageFreeMb":326349,"totalStorageMb":1048576,"uptimeMin":6732,"vpnActive":true,"threatLevel":"clear","osVersion":"Windows 11 Pro"},{"id":"throne-tower","name":"#THRONE Tower","model":"Tower X","platform":"windows","role":"tower","agentOnline":false,"lastSeenIso":"2026-12-06T19:58:00+03:00","storageFreeMb":1949696,"totalStorageMb":4194304,"vpnActive":false,"threatLevel":"watch","osVersion":"Linux 6.9"},{"id":"throne-rack","name":"#THRONE Rack","model":"Rack R2","platform":"linux","role":"rack","agentOnline":true,"lastSeenIso":"2026-12-06T21:34:00+03:00","storageFreeMb":8407552,"totalStorageMb":16777216,"uptimeMin":128448,"vpnActive":true,"threatLevel":"alert","osVersion":"Linux 6.9"}],"notes":"Seeded offline-first demo fleet."}
    """

    private func decodedSeed() throws -> FleetState {
        try JSONDecoder().decode(FleetState.self, from: Data(Self.seedJSON.utf8))
    }

    // MARK: Decoding

    func testSeedDecodesWithMilliUnitSchema() throws {
        let state = try decodedSeed()

        XCTAssertEqual(state.schema, "fleet-health.v1")
        XCTAssertEqual(state.fleet, "THRONE][OS")
        XCTAssertEqual(state.devices.count, 4)

        let phone = try XCTUnwrap(state.devices.first { $0.id == "throne-phone-km4" })
        XCTAssertEqual(phone.name, "THRONE PHONE")
        XCTAssertEqual(phone.platform, "android")
        XCTAssertTrue(phone.agentOnline)
        XCTAssertEqual(phone.batteryPct, 82)
        XCTAssertEqual(phone.storageFreeMb, 42_189)
        XCTAssertEqual(phone.totalStorageMb, 131_072)
        XCTAssertEqual(phone.uptimeMin, 2_250)
        XCTAssertTrue(phone.vpnActive)
        XCTAssertEqual(phone.threatLevel, .clear)
        XCTAssertEqual(phone.lastSeenIso, "2026-12-06T21:35:00+03:00")

        let tower = try XCTUnwrap(state.devices.first { $0.id == "throne-tower" })
        XCTAssertFalse(tower.agentOnline)
        XCTAssertNil(tower.batteryPct, "Tower reports no battery (desktop hardware)")
        XCTAssertNil(tower.uptimeMin, "Tower omits uptime while agent offline")
        XCTAssertEqual(tower.storageFreeMb, 1_949_696)
        XCTAssertFalse(tower.vpnActive)
        XCTAssertEqual(tower.threatLevel, .watch)
    }

    // MARK: Derived units

    func testMilliUnitConversionsMatchDocumentedDisplayValues() throws {
        let state = try decodedSeed()

        let rack = try XCTUnwrap(state.devices.first { $0.id == "throne-rack" })
        XCTAssertEqual(rack.storageFreeGbDisplay ?? -1, 8_210.5, accuracy: 0.001,
                       "8407552 MB must render as 8210.5 GB")
        XCTAssertEqual(rack.totalStorageGbDisplay ?? -1, 16_384.0, accuracy: 0.001)
        XCTAssertEqual(rack.uptimeHDisplay ?? -1, 2_140.8, accuracy: 0.001,
                       "128448 min must render as 2140.8 h")

        let phone = try XCTUnwrap(state.devices.first { $0.id == "throne-phone-km4" })
        XCTAssertEqual(phone.storageFreeGbDisplay ?? -1, 41.2, accuracy: 0.001,
                       "42189 MB must render as ~41.2 GB")
        XCTAssertEqual(phone.uptimeHDisplay ?? -1, 37.5, accuracy: 0.001)

        let tower = try XCTUnwrap(state.devices.first { $0.id == "throne-tower" })
        XCTAssertNil(tower.uptimeHDisplay)
    }

    // MARK: Summary counts

    func testSummaryCountsOnlineOfflineAlerts() throws {
        let state = try decodedSeed()
        let summary = state.summary

        XCTAssertEqual(summary.online, 3, "phone + book + rack agents report online")
        XCTAssertEqual(summary.offline, 1, "tower agent is offline")
        XCTAssertEqual(summary.alerts, 1, "only the rack sits at alert posture")

        // Same result through the static entry point.
        let direct = [FleetDevice].summarize(state.devices)
        XCTAssertEqual(direct, summary)
    }

    // MARK: Acknowledgement

    func testAcknowledgingReturnsNewStateWithoutMutatingReceiver() throws {
        let original = try decodedSeed()

        let acknowledged = original.acknowledging(deviceId: "throne-rack")

        // Immutability: receiver untouched.
        XCTAssertEqual(original.devices.first { $0.id == "throne-rack" }?.threatLevel, .alert)

        // Downgrade applied on the copy: alert settles to watch…
        XCTAssertEqual(acknowledged.devices.first { $0.id == "throne-rack" }?.threatLevel, .watch)

        // …and an unrelated device is unaffected.
        XCTAssertEqual(acknowledged.devices.first { $0.id == "throne-tower" }?.threatLevel, .watch)

        // Watch devices clear on their own ack cycle.
        let doubleAcked = acknowledged.acknowledging(deviceId: "throne-tower")
        XCTAssertEqual(doubleAcked.devices.first { $0.id == "throne-tower" }?.threatLevel, .clear)

        // Idempotency: repeated acks do not keep degrading below clear.
        let tripleAcked = doubleAcked.acknowledging(deviceId: "throne-tower")
        XCTAssertEqual(tripleAcked.devices.first { $0.id == "throne-tower" }?.threatLevel, .clear)
    }

    func testAcknowledgingUnknownDeviceIsIdentityTransform() throws {
        let original = try decodedSeed()
        let acknowledged = original.acknowledging(deviceId: "no-such-device")

        XCTAssertEqual(acknowledged, original, "unknown ids must leave every device untouched")
    }

    // MARK: Threat mapping

    func testThreatLevelDisplayAndSymbolMapping() {
        XCTAssertEqual(ThreatLevel.clear.displayLabel, "Clear")
        XCTAssertEqual(ThreatLevel.watch.displayLabel, "Watch")
        XCTAssertEqual(ThreatLevel.alert.displayLabel, "Alert")

        XCTAssertEqual(ThreatLevel.clear.symbolName, "circle.fill")
        XCTAssertEqual(ThreatLevel.watch.symbolName, "circle.lefthalf.filled")
        XCTAssertEqual(ThreatLevel.alert.symbolName, "exclamationmark.circle.fill")
    }

    func testThreatLevelRoundTripsWireStrings() {
        for level in ThreatLevel.allCases {
            XCTAssertEqual(ThreatLevel(rawValue: level.rawValue), level)
            XCTAssertNoThrow(try JSONEncoder().encode(level))
        }
    }
}
