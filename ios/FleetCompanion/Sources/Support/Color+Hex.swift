//
//  Color+Hex.swift
//  FleetCompanion
//
//  THRONE][OS™ — hex color conveniences for the brand palette.
//

import SwiftUI

extension Color {

    /// Creates a color from a packed RGB literal, e.g. `Color(hex: 0x2454DD)`.
    ///
    /// The high byte (bits 24–31) is intentionally ignored so callers may use
    /// either `0xRRGGBB` or `0xAARRGGBB` literals interchangeably; alpha is
    /// supplied separately through `opacity`.
    init(hex: UInt32, opacity: Double = 1.0) {
        let red = Double((hex >> 16) & 0xFF) / 255.0
        let green = Double((hex >> 8) & 0xFF) / 255.0
        let blue = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: red, green: green, blue: blue, opacity: opacity)
    }

    // MARK: Fleet Health Console™ palette

    /// Brand accent — interactive elements and the online StatusDot (#2454DD).
    /// An override appearance is provided in Assets (dark-mode variant);
    /// this constant is the canonical light value.
    static let brandAccent = Color(hex: 0x2454DD)

    /// Hairline stroke surrounding DeviceCardView (#D6DCE1).
    static let cardHairline = Color(hex: 0xD6DCE1)

    /// Cool canvas behind the white cards.
    static let consoleCanvas = Color(hex: 0xF3F5F7)

    /// Neutral dot/tag grays.
    static let inkSecondary = Color(hex: 0x5B6570)
    static let tagBackground = Color(hex: 0xEFF1F4)
    static let dotIdle = Color(hex: 0xAEB6BE)
}
