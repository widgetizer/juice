import SwiftUI
import WidgetKit

struct SettingsSheet: View {
    @ObservedObject var preferencesStore: JuicePreferencesStore
    @Environment(\.dismiss) private var dismiss

    @State private var pickerColor: Color

    init(preferencesStore: JuicePreferencesStore) {
        self.preferencesStore = preferencesStore
        _pickerColor = State(initialValue: preferencesStore.preferences.liquidColor.swiftUIColor)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Liquid Color") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(JuiceColor.presets, id: \.name) { preset in
                                Button {
                                    preferencesStore.preferences.liquidColor = preset.color
                                    pickerColor = preset.color.swiftUIColor
                                    WidgetCenter.shared.reloadAllTimelines()
                                } label: {
                                    Circle()
                                        .fill(preset.color.swiftUIColor)
                                        .frame(width: 34, height: 34)
                                        .overlay(
                                            Circle()
                                                .strokeBorder(.white, lineWidth: preferencesStore.preferences.liquidColor == preset.color ? 3 : 0)
                                        )
                                }
                                .accessibilityLabel(preset.name)
                            }
                        }
                        .padding(.vertical, 4)
                    }

                    ColorPicker("Custom Color", selection: $pickerColor, supportsOpacity: false)
                        .onChange(of: pickerColor) { _, newColor in
                            let uiColor = UIColor(newColor)
                            var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
                            if uiColor.getRed(&r, green: &g, blue: &b, alpha: &a) {
                                preferencesStore.preferences.liquidColor = JuiceColor(
                                    red: Double(r),
                                    green: Double(g),
                                    blue: Double(b)
                                )
                                WidgetCenter.shared.reloadAllTimelines()
                            }
                        }
                }

                Section("Physics & Bubbles") {
                    sliderRow(
                        title: "Viscosity",
                        value: $preferencesStore.preferences.viscosity,
                        lowLabel: "Watery",
                        highLabel: "Syrup"
                    )
                    sliderRow(
                        title: "Wave Intensity",
                        value: $preferencesStore.preferences.waveIntensity,
                        lowLabel: "Calm",
                        highLabel: "Lively"
                    )
                    sliderRow(
                        title: "Bubble Density",
                        value: $preferencesStore.preferences.bubbleDensity,
                        lowLabel: "Sparse",
                        highLabel: "Dense"
                    )
                    sliderRow(
                        title: "Bubble Size",
                        value: $preferencesStore.preferences.bubbleSize,
                        lowLabel: "Fine",
                        highLabel: "Large"
                    )
                }

                Section("Audio") {
                    Toggle("Subtle Bubble Sounds", isOn: $preferencesStore.preferences.audioEnabled)
                    Text("Plays soft chimes when plugged in, bubbling while charging, and a gentle bloop when unplugged. Respects Silent Mode.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("JUICE Settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }

    private func sliderRow(title: String, value: Binding<Float>, lowLabel: String, highLabel: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(title)
                Spacer()
                Text("\(Int((value.wrappedValue * 100).rounded()))%")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .monospacedDigit()
            }
            Slider(value: value, in: 0...1)
            HStack {
                Text(lowLabel).font(.caption2).foregroundStyle(.secondary)
                Spacer()
                Text(highLabel).font(.caption2).foregroundStyle(.secondary)
            }
        }
    }
}
