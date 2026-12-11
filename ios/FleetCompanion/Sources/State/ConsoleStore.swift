//
//  ConsoleStore.swift
//  FleetCompanion
//
//  THRONE][OS™ — observable backing store for the Fleet Health Console™.
//
//  Offline-first: state comes exclusively from the bundled
//  Resources/FleetSeed.json; acknowledged device ids persist locally in a
//  dedicated UserDefaults suite ("throne.fleet.acks") so acknowledgements
//  survive relaunches without any network dependency.
//

import Foundation
import Observation

/// Loads, holds and mutates fleet state; surfaces error states to the UI.
@Observable
@MainActor
final class ConsoleStore {

    // MARK: Persistence constants

    /// Dedicated defaults suite so acks never leak into `.standard`.
    static let acksSuiteName = "throne.fleet.acks"
    private static let acksKey = "acknowledgedDeviceIds"

    // MARK: State

    /// Decoded fleet snapshot; nil only before/without a successful load.
    private(set) var state: FleetState?

    /// Human-readable load/decode failure surfaced by the UI when non-nil.
    private(set) var loadErrorMessage: String?

    /// Device ids whose alert has been acknowledged this install lifetime+.
    private(set) var acknowledgedDeviceIds: Set<String> = []

    /// Convenience mirror of `state?.summary`; all zeros while unloaded.
    var summary: FleetSummary {
        state.map { $0.summary } ?? FleetSummary(online: 0, offline: 0, alerts: 0)
    }

    /// True once a payload decoded successfully.
    var hasLoaded: Bool { state != nil }

    // MARK: Dependencies

    private let bundle: Bundle
    private let ackDefaults: UserDefaults?

    // MARK: Init

    /// Production entry point: reads seed data from the main bundle and
    /// acks from the dedicated persistence suite.
    convenience init() {
        self.init(
            bundle: .main,
            ackDefaults: UserDefaults(suiteName: ConsoleStore.acksSuiteName)
        )
    }

    /// Injectable initializer used by previews and unit tests.
    init(bundle: Bundle, ackDefaults: UserDefaults?) {
        self.bundle = bundle
        self.ackDefaults = ackDefaults
        restoreAcknowledgements()
        loadSeed()
    }

    // MARK: Loading

    /// Decodes FleetSeed.json from the bundle; failures surface in
    /// `loadErrorMessage` instead of crashing the console.
    private func loadSeed() {
        do {
            guard let url = bundle.url(forResource: "FleetSeed", withExtension: "json") else {
                throw SeedError.seedFileMissing
            }
            let data = try Data(contentsOf: url)
            let decoded = try JSONDecoder().decode(FleetState.self, from: data)
            // Replay persisted acknowledgements onto the freshly decoded
            // snapshot so acked alerts stay settled across relaunches.
            state = acknowledgedDeviceIds.reduce(decoded) {
                $0.acknowledging(deviceId: $1)
            }
            loadErrorMessage = nil
        } catch {
            state = nil
            loadErrorMessage = describe(error)
        }
    }

    private func describe(_ error: Error) -> String {
        switch error {
        case SeedError.seedFileMissing:
            return "FleetSeed.json is not present in the app bundle."
        case let error as DecodingError:
            return "Fleet seed failed validation (\(error.failureReason ?? "malformed"))."
        default:
            return "Fleet seed could not be read: \(error.localizedDescription)"
        }
    }

    private enum SeedError: LocalizedError {
        case seedFileMissing

        var errorDescription: String? {
            switch self {
            case .seedFileMissing: return "Seed file missing."
            }
        }
    }

    // MARK: Acknowledgement

    /// Acknowledges `device`: records its id durably, then applies the pure
    /// `FleetState.acknowledging(deviceId:)` transform to live state.
    ///
    /// - Idempotent: repeated acks of the same device are cheap no-ops.
    /// - Unknown ids update nothing in `state` but are still recorded,
    ///   mirroring ack-first behavior across agent refreshes.
    func ack(_ device: FleetDevice) {
        ackDevice(with: device.id)
    }

    func ackDevice(with deviceId: String) {
        guard !acknowledgedDeviceIds.contains(deviceId) else { return }

        acknowledgedDeviceIds.insert(deviceId)

        // Persist first so an unlikely mid-update crash cannot lose the ack;
        // state transforms below are pure and always safe to replay.
        if let ackDefaults {
            ackDefaults.set(Array(acknowledgedDeviceIds).sorted(), forKey: Self.acksKey)
        }

        guard let currentState = state else { return }
        state = currentState.acknowledging(deviceId: deviceId)
    }

    /// Reload hook for pull-to-refresh. The fleet source is bundled/offline,
    /// so this intentionally performs no work (no-op per console contract);
    /// callers simply get the suspension point they expect.
    func refresh() async {
        // Intentionally empty: offline-first demo fleet.
    }

    // MARK: Restore

    private func restoreAcknowledgements() {
        guard let stored = ackDefaults?.stringArray(forKey: Self.acksKey) else { return }
        acknowledgedDeviceIds = Set(stored)
    }
}
