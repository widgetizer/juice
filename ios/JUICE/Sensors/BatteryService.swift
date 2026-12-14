import Foundation
import UIKit
import WidgetKit

/// Monitors real iOS battery level and charging state via UIDevice.
final class BatteryService: ObservableObject {
    @Published private(set) var snapshot: BatterySnapshot

    private let preferencesStore: JuicePreferencesStore
    private var observers: [NSObjectProtocol] = []

    init(preferencesStore: JuicePreferencesStore) {
        self.preferencesStore = preferencesStore
        UIDevice.current.isBatteryMonitoringEnabled = true
        self.snapshot = Self.readCurrentSnapshot()
        self.preferencesStore.saveBatterySnapshot(self.snapshot)
        registerObservers()
    }

    deinit {
        observers.forEach { NotificationCenter.default.removeObserver($0) }
    }

    func refresh() {
        let updated = Self.readCurrentSnapshot()
        if updated.level != snapshot.level || updated.chargingState != snapshot.chargingState {
            snapshot = updated
            preferencesStore.saveBatterySnapshot(updated)
            WidgetCenter.shared.reloadAllTimelines()
        }
    }

    private func registerObservers() {
        let nc = NotificationCenter.default
        observers.append(
            nc.addObserver(forName: UIDevice.batteryLevelDidChangeNotification, object: nil, queue: .main) { [weak self] _ in
                self?.refresh()
            }
        )
        observers.append(
            nc.addObserver(forName: UIDevice.batteryStateDidChangeNotification, object: nil, queue: .main) { [weak self] _ in
                self?.refresh()
            }
        )
    }

    static func readCurrentSnapshot() -> BatterySnapshot {
        let device = UIDevice.current
        device.isBatteryMonitoringEnabled = true

        // UIDevice returns -1.0 when battery level is unknown (e.g. Simulator)
        let rawLevel = device.batteryLevel
        let level: Float = rawLevel >= 0 ? rawLevel : 0.72

        let state: ChargingState
        switch device.batteryState {
        case .charging:
            state = .activelyCharging
        case .full:
            state = .connectedFull
        case .unplugged:
            state = .unplugged
        case .unknown:
            state = .unplugged
        @unknown default:
            state = .unplugged
        }

        return BatterySnapshot(level: level, chargingState: state, timestamp: Date())
    }
}
