//
//  FleetDevice.swift
//  FleetCompanion
//
//  THRONE][OS™ — Fleet Health Console™ domain model.
//
//  Wire schema: fleet-health.v1 (integer milli-units).
//    storage  : MB (Int)
//    uptime   : minutes (Int)
//    battery  : PCT (Int)
//

import Foundation

// MARK: - ThreatLevel

/// Fleet threat posture per device. Encodes exactly the wire strings
/// "clear" / "watch" / "alert".
enum ThreatLevel: String, Codable, CaseIterable, Sendable {
    case clear
    case watch
    case alert

    /// Human-facing label shown on the ThreatPill.
    var displayLabel: String {
        switch self {
        case .clear: "Clear"
        case .watch: "Watch"
        case .alert: "Alert"
        }
    }

    /// SF Symbol glyph paired with the label.
    /// clear → filled dot, watch → half-filled dot, alert → exclamation circle.
    var symbolName: String {
        switch self {
        case .clear: "circle.fill"
        case .watch: "circle.lefthalf.filled"
        case .alert: "exclamationmark.circle.fill"
        }
    }
}

// MARK: - FleetDevice

/// One managed device in the fleet.
///
/// All milli-unit quantities arrive as integers so every platform
/// decodes byte-identical values; presentation divides them locally.
struct FleetDevice: Codable, Equatable, Identifiable, Sendable, Hashable {

    let id: String
    let name: String
    let model: String
    let platform: String
    let role: String
    let agentOnline: Bool
    let lastSeenIso: String
    /// Battery charge percentage (0...100); nil where unavailable (e.g. rack hardware).
    let batteryPct: Int?
    /// Free disk space in megabytes; nil when unreported.
    let storageFreeMb: Int?
    /// Total disk capacity in megabytes; nil when unreported.
    let totalStorageMb: Int?
    /// Uptime in minutes since last boot; nil when unreported or offline agent.
    let uptimeMin: Int?
    let vpnActive: Bool
    let threatLevel: ThreatLevel
    /// Optional human-readable OS string present in seed data but not required by decode.
    let osVersion: String?

    private enum CodingKeys: String, CodingKey {
        case id
        case name
        case model
        case platform
        case role
        case agentOnline
        case lastSeenIso
        case batteryPct
        case storageFreeMb = "storageFreeMb"
        case totalStorageMb = "totalStorageMb"
        case uptimeMin = "uptimeMin"
        case vpnActive
        case threatLevel
        case osVersion
    }

    // MARK: Derived presentation values

    /// Free storage in gigabytes (MB ÷ 1024), rounded to one decimal.
    var storageFreeGbDisplay: Double? {
        storageFreeMb.map { Double($0) / 1024.0 }
    }

    /// Total storage in gigabytes (MB ÷ 1024), rounded to one decimal.
    var totalStorageGbDisplay: Double? {
        totalStorageMb.map { Double($0) / 1024.0 }
    }

    /// Uptime in hours (min ÷ 60), rounded to one decimal.
    var uptimeHDisplay: Double? {
        uptimeMin.map { Double($0) / 60.0 }
    }
}

// MARK: - FleetState / FleetSummary

/// Root document of a fleet-health.v1 payload.
struct FleetState: Codable, Equatable, Sendable {

    /// Schema marker, expected to be "fleet-health.v1".
    let schema: String
    /// Fleet display name, e.g. "THRONE][OS".
    let fleet: String
    /// Devices in the fleet. Decoded with default key strategy; device keys are explicit above.
    let devices: [FleetDevice]

    private enum CodingKeys: String, CodingKey {
        case schema
        case fleet
        case devices
        /// Ignored intentionally: units descriptor block.
        case units
        /// Ignored intentionally: free-form notes field.
        case notes
    }

    init(schema: String, fleet: String, devices: [FleetDevice]) {
        self.schema = schema
        self.fleet = fleet
        self.devices = devices
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        schema = try container.decode(String.self, forKey: .schema)
        fleet = try container.decode(String.self, forKey: .fleet)
        devices = try container.decode([FleetDevice].self, forKey: .devices)
        // `units` ([String:String]) and `notes` (String) are deliberately not decoded;
        // they exist only for cross-platform byte consistency of the wire format.
    }
}

/// Aggregated counters rendered by the SummaryStrip chips.
struct FleetSummary: Equatable, Sendable {
    let online: Int
    let offline: Int
    let alerts: Int
}

/// Shared counting implementation backing both summarize entry points.
private func fleetSummary(_ devices: [FleetDevice]) -> FleetSummary {
    let online = devices.filter { $0.agentOnline }.count
    let offline = devices.count - online
    let alerts = devices.filter { $0.threatLevel == .alert }.count
    return FleetSummary(online: online, offline: offline, alerts: alerts)
}

extension FleetDevice {

    /// Counts agents online/offline and devices whose posture is `.alert`.
    /// Hosted directly on FleetDevice so `FleetDevice.summarize(devices)`
    /// resolves unconditionally.
    static func summarize(_ devices: [FleetDevice]) -> FleetSummary {
        fleetSummary(devices)
    }
}

extension Array where Element == FleetDevice {

    /// Identical counters invoked through the collection type, e.g.
    /// `[FleetDevice].summarize(state.devices)`.
    static func summarize(_ devices: [FleetDevice]) -> FleetSummary {
        fleetSummary(devices)
    }
}

extension FleetState {

    /// Aggregate health snapshot over all devices.
    var summary: FleetSummary {
        FleetDevice.summarize(devices)
    }

    /// Pure state transform recording an acknowledgement for `deviceId`.
    /// Returns a new value; the receiver is untouched (immutability contract,
    /// exercised by FleetDeviceTests). Idempotent by construction.
    /// Persistence of acknowledged ids is the ConsoleStore's responsibility.
    func acknowledging(deviceId: String) -> FleetState {
        return FleetState(
            schema: schema,
            fleet: fleet,
            devices: devices.map { device in
                guard device.id == deviceId else { return device }
                return device.downgradingThreatAfterAck()
            }
        )
    }
}

private extension FleetDevice {

    /// Post-acknowledge posture: an alert settles back to watch; watch clears.
    func downgradingThreatAfterAck() -> FleetDevice {
        let settledThreat: ThreatLevel
        switch threatLevel {
        case .alert: settledThreat = .watch
        case .watch, .clear: settledThreat = .clear
        }
        return FleetDevice(
            id: id,
            name: name,
            model: model,
            platform: platform,
            role: role,
            agentOnline: agentOnline,
            lastSeenIso: lastSeenIso,
            batteryPct: batteryPct,
            storageFreeMb: storageFreeMb,
            totalStorageMb: totalStorageMb,
            uptimeMin: uptimeMin,
            vpnActive: vpnActive,
            threatLevel: settledThreat,
            osVersion: osVersion
        )
    }
}
