//
//  DeviceCardView.swift
//  FleetCompanion
//
//  THRONE][OS™ — one managed device rendered as a hydrated white tile.
//

import SwiftUI

struct DeviceCardView: View {

    // MARK: Model

    let device: FleetDevice
    var store: ConsoleStore

    // MARK: Body

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {

            headerRow

            Divider()

            metricsBlock

            ThreatPill(threat: device.threatLevel)

            if device.threatLevel != .clear {
                acknowledgeButton
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(Color.white)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .strokeBorder(Color.cardHairline, lineWidth: 1)
        )
        .accessibilityElement(children: .contain)
        .accessibilityLabel(accessibilitySummary)
    }

    // MARK: Header

    private var headerRow: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 3) {
                Text(device.name)
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(.primary)
                Text(device.model)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer(minLength: 8)

            RoleTag(role: device.role, platform: device.platform)
        }
        .accessibilityElement(children: .combine)
    }

    private var accessibilitySummary: String {
        let connectivity = device.agentOnline ? "Online" : "Offline"
        return "\(device.name), \(device.model), role \(device.role), \(connectivity), threat \(device.threatLevel.displayLabel)"
    }

    // MARK: Metrics

    private var metricsBlock: some View {
        VStack(alignment: .leading, spacing: 6) {
            MetricRow(caption: "Battery",
                      detail: formattedBattery,
                      symbol: "battery.75percent")
            MetricRow(caption: "Storage",
                      detail: formattedStorage,
                      symbol: "internaldrive.fill")
            MetricRow(caption: "Uptime",
                      detail: formattedUptime,
                      symbol: "clock.arrow.circlepath")
            HStack(spacing: 8) {
                StatusDot(isOnline: device.agentOnline)
                MetricValueText(value: device.agentOnline ? "VPN \(device.vpnActive ? "Active" : "Off")"
                                                          : "Agent Offline")
                Spacer()
            }
        }
    }

    private var formattedBattery: String {
        guard let pct = device.batteryPct else { return "—" }
        return "\(pct)%"
    }

    private var formattedStorage: String {
        guard
            let freeGb = device.storageFreeGbDisplay,
            let totalGb = device.totalStorageGbDisplay
        else { return "—" }
        return String(format: "%.1f GB free of %.1f GB", freeGb, totalGb)
    }

    private var formattedUptime: String {
        guard let hours = device.uptimeHDisplay else { return "—" }
        return String(format: "%.1f h", hours)
    }

    // MARK: Acknowledgement

    private var acknowledgeButton: some View {
        Button {
            store.ack(device)
        } label: {
            Label("ACK", systemImage: "checkmark.circle")
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .tint(Color.brandAccent)
        .accessibilityLabel("Acknowledge \(device.threatLevel.displayLabel) status for \(device.name)")
        .accessibilityHint("Records your acknowledgement of this device's reported status.")
        .accessibilityAddTraits(.isButton)
    }
}

// MARK: - RoleTag

struct RoleTag: View {

    let role: String
    let platform: String

    var body: some View {
        Text("\(role.uppercased()) · \(platform.uppercased())")
            .font(.caption2.weight(.medium))
            .monospaced()
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(Capsule().fill(Color.tagBackground))
            .foregroundStyle(Color.inkSecondary)
            .accessibilityLabel("Role \(role), platform \(platform)")
    }
}

// MARK: - StatusDot

/// Online indicator. Accent blue while the agent is reachable.
struct StatusDot: View {

    let isOnline: Bool

    var body: some View {
        Circle()
            .fill(isOnline ? Color.brandAccent : Color.dotIdle)
            .frame(width: 9, height: 9)
            .accessibilityHidden(true)
    }
}

// MARK: - MetricRow

private struct MetricRow: View {

    let caption: String
    let detail: String
    let symbol: String

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: symbol)
                .font(.caption)
                .foregroundStyle(Color.inkSecondary)
                .accessibilityHidden(true)
            Text(caption)
                .font(.caption)
                .foregroundStyle(.secondary)
            Spacer(minLength: 8)
            MetricValueText(value: detail)
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(caption): \(detail)")
    }
}

// MARK: - MetricValueText

private struct MetricValueText: View {

    let value: String

    var body: some View {
        Text(value)
            .font(.caption.weight(.semibold).monospacedDigit())
            .foregroundStyle(.primary)
    }
}

// MARK: - ThreatPill

/// Posture badge: Clear / Watch / Alert with matching SF Symbol glyph.
struct ThreatPill: View {

    let threat: ThreatLevel

    private var tint: Color {
        switch threat {
        case .clear: Color.dotIdle
        case .watch: .orange
        case .alert: .red
        }
    }

    var body: some View {
        HStack(spacing: 5) {
            Image(systemName: threat.symbolName)
                .imageScale(.small)
            Text(threat.displayLabel.uppercased())
                .font(.caption2.weight(.bold))
                .monospaced()
        }
        .foregroundStyle(tint)
        .padding(.horizontal, 9)
        .padding(.vertical, 5)
        .background(Capsule().strokeBorder(tint.opacity(0.35), lineWidth: 1))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Threat level \(threat.displayLabel)")
    }
}

// MARK: - Previews

#Preview("Device — alert") {
    DeviceCardView(
        device: FleetDevice(
            id: "throne-rack",
            name: "#THRONE Rack",
            model: "Rack R2",
            platform: "linux",
            role: "rack",
            agentOnline: true,
            lastSeenIso: "2026-12-06T21:34:00+03:00",
            batteryPct: nil,
            storageFreeMb: 8_407_552,
            totalStorageMb: 16_777_216,
            uptimeMin: 128_448,
            vpnActive: true,
            threatLevel: .alert,
            osVersion: "Linux 6.9"
        ),
        store: ConsoleStore()
    )
    .padding()
    .background(Color.consoleCanvas)
}
