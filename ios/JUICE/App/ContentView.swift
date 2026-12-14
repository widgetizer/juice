import SwiftUI

struct ContentView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    @StateObject private var preferencesStore: JuicePreferencesStore
    @StateObject private var batteryService: BatteryService
    @StateObject private var motionService = MotionService()
    private let audioEngine = JuiceAudioEngine()

    @State private var showingSettings = false

    init() {
        let store = JuicePreferencesStore()
        _preferencesStore = StateObject(wrappedValue: store)
        _batteryService = StateObject(wrappedValue: BatteryService(preferencesStore: store))
    }

    var body: some View {
        ZStack {
            LiquidMetalView(
                preferencesStore: preferencesStore,
                batteryService: batteryService,
                motionService: motionService,
                audioEngine: audioEngine,
                reduceMotion: reduceMotion
            )
            .ignoresSafeArea()

            // Prominent, always-readable battery percentage & status
            VStack(spacing: 6) {
                Text("\(batteryService.snapshot.percentageInt)%")
                    .font(.system(size: 64, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.45), radius: 8, x: 0, y: 2)

                HStack(spacing: 6) {
                    if batteryService.snapshot.chargingState.isActivelyCharging {
                        Image(systemName: "bolt.fill")
                            .foregroundStyle(.yellow)
                    } else if batteryService.snapshot.chargingState == .connectedFull {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                    } else if batteryService.snapshot.chargingState == .connectedNotCharging {
                        Image(systemName: "powerplug.fill")
                            .foregroundStyle(.white.opacity(0.75))
                    }
                    Text(batteryService.snapshot.chargingState.statusLabel)
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(.white.opacity(0.85))
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 5)
                .background(.black.opacity(0.28), in: Capsule())
            }
            .accessibilityElement(children: .combine)
            .accessibilityLabel("Battery \(batteryService.snapshot.percentageInt) percent, \(batteryService.snapshot.chargingState.statusLabel)")
            .accessibilityHint("Tap anywhere to open JUICE settings")
            .allowsHitTesting(false)
        }
        .contentShape(Rectangle())
        .onTapGesture {
            showingSettings = true
        }
        .sheet(isPresented: $showingSettings) {
            SettingsSheet(preferencesStore: preferencesStore)
                .presentationDetents([.medium, .large])
                .presentationBackgroundInteraction(.enabled)
        }
        .onAppear {
            if !reduceMotion {
                motionService.start()
            }
            batteryService.refresh()
        }
        .onChange(of: scenePhase) { _, phase in
            switch phase {
            case .active:
                batteryService.refresh()
                if !reduceMotion {
                    motionService.start()
                }
            case .inactive, .background:
                motionService.stop()
            @unknown default:
                break
            }
        }
        .onChange(of: reduceMotion) { _, isReduced in
            if isReduced {
                motionService.stop()
            } else if scenePhase == .active {
                motionService.start()
            }
        }
    }
}
