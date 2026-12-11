//
//  FleetCompanionApp.swift
//  FleetCompanion
//
//  THRONE][OS™ — Infinitum Corporation®
//  iOS companion entry point: boots the Fleet Health Console™ against the
//  bundled offline-first fleet seed.
//

import SwiftUI

@main
struct FleetCompanionApp: App {

    // One console store per process; survives scene reinstantiation.
    @State private var store = ConsoleStore()

    var body: some Scene {
        WindowGroup {
            ConsoleView(store: store)
                .tint(Color.brandAccent)
        }
    }
}
