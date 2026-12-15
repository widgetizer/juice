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
        ZStack {
            HorizontalBatteryVesselGraphic(
                fillFraction: CGFloat(entry.batteryLevel),
                liquidColor: entry.liquidColor
            )

            HStack(spacing: 5) {
                if entry.chargingState.isActivelyCharging {
                    Image(systemName: "bolt.fill")
                        .font(.system(size: family == .systemSmall ? 18 : 24, weight: .bold))
                        .foregroundStyle(.yellow)
                        .shadow(color: .black.opacity(0.65), radius: 3, x: 0, y: 1)
                }
                Text("\(entry.percentageInt)%")
                    .font(.system(size: family == .systemSmall ? 24 : 34, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.65), radius: 4, x: 0, y: 1)
            }
        }
        .padding(family == .systemSmall ? 12 : 16)
        .containerBackground(for: .widget) {
            Color.clear
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Battery \(entry.percentageInt) percent, \(entry.chargingState.statusLabel)")
    }
}

struct HorizontalBatteryVesselGraphic: View {
    let fillFraction: CGFloat
    let liquidColor: Color

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            let capW = max(5, w * 0.045)
            let bodyW = w - capW - 4
            let corner = h * 0.24
            let clamped = max(0, min(1, fillFraction))

            HStack(spacing: 4) {
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: corner)
                        .fill(Color.black.opacity(0.22))

                    RoundedRectangle(cornerRadius: corner * 0.85)
                        .fill(
                            LinearGradient(
                                colors: [liquidColor.opacity(0.65), liquidColor.opacity(0.95)],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                        )
                        .frame(width: max(0, (bodyW - 8) * clamped))
                        .padding(4)

                    RoundedRectangle(cornerRadius: corner)
                        .strokeBorder(Color.white.opacity(0.55), lineWidth: 1.5)
                }
                .frame(width: bodyW, height: h)

                RoundedRectangle(cornerRadius: 3)
                    .fill(Color.white.opacity(0.5))
                    .frame(width: capW, height: h * 0.34)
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
