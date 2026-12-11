//
//  ConsoleView.swift
//  FleetCompanion
//
//  THRONE][OS™ — Fleet Health Console™ root screen.
//

import SwiftUI

/// Root console: summary strip, scrollable fleet roster, offline-first.
struct ConsoleView: View {

    // MARK: Dependencies

    var store: ConsoleStore

    // MARK: Environment

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    // MARK: Body

    var body: some View {
        NavigationStack {
            content
                .background(Color.consoleCanvas)
                .navigationTitle("THRONE][OS™")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar { toolbarContent }
        }
        // Reduced motion: strip all implicit animations from this subtree.
        .transaction { transaction in
            if reduceMotion { transaction.animation = nil }
        }
        .refreshable {
            await store.refresh()
        }
    }

    // MARK: Content states

    @ViewBuilder
    private var content: some View {
        if let state = store.state {
            fleetList(state)
        } else if let message = store.loadErrorMessage {
            failureState(message)
        } else {
            ProgressView("Loading fleet…")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    private func fleetList(_ state: FleetState) -> some View {
        List {
            Section {
                SummaryStrip(summary: state.summary)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
            }

            Section {
                ForEach(state.devices) { device in
                    DeviceCardView(device: device, store: store)
                        .listRowBackground(Color.clear)
                        .listRowSeparator(.hidden)
                        .listRowInsets(EdgeInsets(top: 4, leading: 16, bottom: 4, trailing: 16))
                }
            } footer: {
                // Rendered once, at scroll end beneath the final device card.
                Text("AI-powered. Blockchain-governed™.")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                    .accessibilityLabel("THRONE OS. AI-powered. Blockchain-governed.")
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Fleet health console listing \(state.devices.count) devices")
    }

    private func failureState(_ message: String) -> some View {
        VStack(spacing: 12) {
            Image(systemName: "exclamationmark.triangle")
                .font(.title2)
                .foregroundStyle(.secondary)
            Text("Console unavailable")
                .font(.headline)
            Text(message)
                .font(.caption)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding()
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .accessibilityElement(children: .combine)
    }

    // MARK: Toolbar

    @ToolbarContentBuilder
    private var toolbarContent: some ToolbarContent {
        ToolbarItem(placement: .principal) {
            VStack(spacing: 0) {
                Text("THRONE][OS™")
                    .font(.headline.monospaced())
                    .accessibilityLabel("THRONE OS title mark")
                Text("Fleet Health Console™")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
        ToolbarItem(placement: .topBarTrailing) {
            Image(systemName: "cpu")
                .font(.headline)
                .foregroundStyle(Color.brandAccent)
                .accessibilityLabel("Fleet agent status")
                .accessibilityValue("\(store.summary.online) of \(totalKnownDevices()) agents online")
        }
    }

    private func totalKnownDevices() -> Int {
        store.state?.devices.count ?? 0
    }
}

// MARK: - SummaryStrip

/// Monochrome count chips: ONLINE / OFFLINE / ALERT.
struct SummaryStrip: View {

    let summary: FleetSummary

    var body: some View {
        HStack(spacing: 8) {
            chip(count: summary.online, caption: "ONLINE", symbol: "antenna.radiowaves.left.and.right")
            chip(count: summary.offline, caption: "OFFLINE", symbol: "antenna.radiowaves.left.and.right.slash")
            chip(count: summary.alerts, caption: "ALERT", symbol: "exclamationmark.circle.fill")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 6)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Fleet summary")
        .accessibilityValue(
            "\(summary.online) online, \(summary.offline) offline, \(summary.alerts) alerts"
        )
    }

    private func chip(count: Int, caption: String, symbol: String) -> some View {
        HStack(spacing: 4) {
            Image(systemName: symbol)
                .font(.caption)
            Text("\(count)")
                .font(.headline.monospacedDigit())
                .monospacedDigit()
            Text(caption)
                .font(.caption2)
        }
        .foregroundStyle(.primary)
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .background(
            Capsule().fill(Color.tagBackground)
        )
        .overlay(
            Capsule().strokeBorder(Color.cardHairline, lineWidth: 1)
        )
    }
}

// MARK: - Previews

#Preview("Console") {
    ConsoleView(store: ConsoleStore())
}

#Preview("Console — Dark") {
    ConsoleView(store: ConsoleStore())
        .preferredColorScheme(.dark)
}
