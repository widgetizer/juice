import Foundation
import SwiftUI

struct JuiceColor: Codable, Equatable {
    var red: Double
    var green: Double
    var blue: Double

    static let presets: [(name: String, color: JuiceColor)] = [
        ("Electric Lime", JuiceColor(red: 0.22, green: 0.92, blue: 0.42)),
        ("Tangerine", JuiceColor(red: 1.00, green: 0.52, blue: 0.14)),
        ("Berry", JuiceColor(red: 0.95, green: 0.22, blue: 0.48)),
        ("Ocean", JuiceColor(red: 0.12, green: 0.72, blue: 0.98)),
        ("Grape", JuiceColor(red: 0.64, green: 0.34, blue: 0.98)),
        ("Gold", JuiceColor(red: 0.98, green: 0.80, blue: 0.16))
    ]

    var swiftUIColor: Color {
        Color(red: red, green: green, blue: blue)
    }
}

struct JuicePreferences: Codable, Equatable {
    var liquidColor: JuiceColor
    /// 0.0 (watery, fast slosh) -> 1.0 (thick syrup, slow settling)
    var viscosity: Float
    /// 0.0 (calm) -> 1.0 (lively waves)
    var waveIntensity: Float
    /// 0.0 (sparse) -> 1.0 (dense)
    var bubbleDensity: Float
    /// 0.0 (tiny) -> 1.0 (large)
    var bubbleSize: Float
    /// Optional audio, OFF by default.
    var audioEnabled: Bool

    static let `default` = JuicePreferences(
        liquidColor: JuiceColor.presets[0].color,
        viscosity: 0.30,
        waveIntensity: 0.65,
        bubbleDensity: 0.55,
        bubbleSize: 0.50,
        audioEnabled: false
    )
}

final class JuicePreferencesStore: ObservableObject {
    static let appGroupID = "group.com.juice.battery"
    private static let prefsKey = "juice_preferences_v1"
    private static let batteryKey = "juice_battery_snapshot_v1"

    @Published var preferences: JuicePreferences {
        didSet {
            savePreferences()
        }
    }

    private let defaults: UserDefaults

    init(defaults: UserDefaults? = nil) {
        self.defaults = defaults ?? UserDefaults(suiteName: Self.appGroupID) ?? .standard
        if let data = self.defaults.data(forKey: Self.prefsKey),
           let decoded = try? JSONDecoder().decode(JuicePreferences.self, from: data) {
            self.preferences = decoded
        } else {
            self.preferences = .default
        }
    }

    private func savePreferences() {
        if let data = try? JSONEncoder().encode(preferences) {
            defaults.set(data, forKey: Self.prefsKey)
        }
    }

    func saveBatterySnapshot(_ snapshot: BatterySnapshot) {
        if let data = try? JSONEncoder().encode(snapshot) {
            defaults.set(data, forKey: Self.batteryKey)
        }
    }

    static func loadSharedPreferences() -> JuicePreferences {
        let defaults = UserDefaults(suiteName: appGroupID) ?? .standard
        if let data = defaults.data(forKey: prefsKey),
           let decoded = try? JSONDecoder().decode(JuicePreferences.self, from: data) {
            return decoded
        }
        return .default
    }

    static func loadSharedBatterySnapshot() -> BatterySnapshot? {
        let defaults = UserDefaults(suiteName: appGroupID) ?? .standard
        if let data = defaults.data(forKey: batteryKey),
           let decoded = try? JSONDecoder().decode(BatterySnapshot.self, from: data) {
            return decoded
        }
        return nil
    }
}
