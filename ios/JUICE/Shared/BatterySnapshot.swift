import Foundation

/// Represents the exact OS-reported charging state.
/// Sustained bubbling is ONLY permitted when `isActivelyCharging` is true.
enum ChargingState: String, Codable, Equatable {
    case unplugged
    case connectedNotCharging
    case connectedFull
    case activelyCharging

    var isActivelyCharging: Bool {
        self == .activelyCharging
    }

    var isExternalPowerConnected: Bool {
        self != .unplugged
    }

    var statusLabel: String {
        switch self {
        case .unplugged: return "On Battery"
        case .connectedNotCharging: return "Connected (Not Charging)"
        case .connectedFull: return "Fully Charged"
        case .activelyCharging: return "Charging"
        }
    }
}

struct BatterySnapshot: Codable, Equatable {
    /// Battery charge fraction in [0.0, 1.0].
    let level: Float
    let chargingState: ChargingState
    let timestamp: Date

    var percentageInt: Int {
        Int((max(0, min(1, level)) * 100).rounded())
    }
}
