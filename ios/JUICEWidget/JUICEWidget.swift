import WidgetKit
import SwiftUI
import UIKit

struct JuiceWidgetEntry: TimelineEntry {
    let date: Date
    let batteryLevel: Float
    let chargingState: ChargingState
    let liquidColor: Color

    var percentageInt: Int {
        Int((max(0, min(1, batteryLevel)) * 100).rounded())
    }
}

struct JuiceWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> JuiceWidgetEntry {
        JuiceWidgetEntry(
            date: Date(),
            batteryLevel: 0.74,
            chargingState: .unplugged,
            liquidColor: JuicePreferences.default.liquidColor.swiftUIColor
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (JuiceWidgetEntry) -> Void) {
        completion(currentEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<JuiceWidgetEntry>) -> Void) {
        let entry = currentEntry()
        // Refresh every 15 minutes (or immediately when app calls WidgetCenter.reloadAllTimelines)
        let nextUpdate = Calendar.current.date(byAdding: .minute, value: 15, to: Date()) ?? Date().addingTimeInterval(900)
        completion(Timeline(entries: [entry], policy: .after(nextUpdate)))
    }

    private func currentEntry() -> JuiceWidgetEntry {
        let prefs = JuicePreferencesStore.loadSharedPreferences()
        UIDevice.current.isBatteryMonitoringEnabled = true
        let deviceLevel = UIDevice.current.batteryLevel
        let shared = JuicePreferencesStore.loadSharedBatterySnapshot()

        let level: Float = deviceLevel >= 0 ? deviceLevel : (shared?.level ?? 0.72)
        let state: ChargingState
        switch UIDevice.current.batteryState {
        case .charging: state = .activelyCharging
        case .full: state = .connectedFull
        case .unplugged: state = .unplugged
        default: state = shared?.chargingState ?? .unplugged
        }

        return JuiceWidgetEntry(
            date: Date(),
            batteryLevel: level,
            chargingState: state,
            liquidColor: prefs.liquidColor.swiftUIColor
        )
    }
}

struct JuiceWidgetEntryView: View {
    var entry: JuiceWidgetEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        HStack(spacing: 14) {
            BatteryVesselGraphic(
                fillFraction: CGFloat(entry.batteryLevel),
                liquidColor: entry.liquidColor,
                isCharging: entry.chargingState.isActivelyCharging
            )
            .frame(width: family == .systemSmall ? 48 : 58, height: family == .systemSmall ? 92 : 104)

            VStack(alignment: .leading, spacing: 4) {
                Text("\(entry.percentageInt)%")
                    .font(.system(size: family == .systemSmall ? 28 : 38, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.white)

                if family != .systemSmall {
                    HStack(spacing: 4) {
                        if entry.chargingState.isActivelyCharging {
                            Image(systemName: "bolt.fill")
                                .foregroundStyle(.yellow)
                        }
                        Text(entry.chargingState.statusLabel)
                            .font(.caption.weight(.medium))
                            .foregroundStyle(.white.opacity(0.8))
                    }
                } else if entry.chargingState.isActivelyCharging {
                    Label("Charging", systemImage: "bolt.fill")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.yellow)
                }
            }
            if family != .systemSmall {
                Spacer(minLength: 0)
            }
        }
        .padding(12)
        .containerBackground(for: .widget) {
            LinearGradient(
                colors: [Color(red: 0.05, green: 0.06, blue: 0.10), Color(red: 0.09, green: 0.11, blue: 0.16)],
                startPoint: .top,
                endPoint: .bottom
            )
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Battery \(entry.percentageInt) percent, \(entry.chargingState.statusLabel)")
    }
}

struct BatteryVesselGraphic: View {
    let fillFraction: CGFloat
    let liquidColor: Color
    let isCharging: Bool

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            let capH = h * 0.06
            let bodyH = h - capH - 2
            let clamped = max(0, min(1, fillFraction))

            VStack(spacing: 2) {
                RoundedRectangle(cornerRadius: 3)
                    .fill(Color.white.opacity(0.45))
                    .frame(width: w * 0.34, height: capH)

                ZStack(alignment: .bottom) {
                    RoundedRectangle(cornerRadius: w * 0.24)
                        .fill(Color.white.opacity(0.08))

                    RoundedRectangle(cornerRadius: w * 0.20)
                        .fill(
                            LinearGradient(
                                colors: [liquidColor.opacity(0.95), liquidColor.opacity(0.65)],
                                startPoint: .top,
                                endPoint: .bottom
                            )
                        )
                        .frame(height: max(0, (bodyH - 6) * clamped))
                        .padding(3)

                    RoundedRectangle(cornerRadius: w * 0.24)
                        .strokeBorder(Color.white.opacity(0.45), lineWidth: 1.5)

                    if isCharging {
                        Image(systemName: "bolt.fill")
                            .font(.system(size: w * 0.34, weight: .bold))
                            .foregroundStyle(.white.opacity(0.9))
                            .shadow(color: .black.opacity(0.4), radius: 2)
                            .frame(maxHeight: .infinity)
                    }
                }
                .frame(width: w, height: bodyH)
            }
        }
    }
}

struct JUICEWidget: Widget {
    let kind: String = "JUICEWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: JuiceWidgetProvider()) { entry in
            JuiceWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("JUICE Battery")
        .description("Shows your battery charge inside a transparent liquid vessel.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
