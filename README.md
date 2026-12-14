# JUICE — The Living Battery

A native iOS and Android battery monitor disguised as a tactile, gravity-driven liquid toy, complete with native home-screen widgets.

## Architecture

### iOS (`ios/`)
- **Physics & Simulation** (`JUICE/Physics/`):
  - `VolumeSolver.swift`: Constant-volume bisection solver ensuring exact battery fill area across any tilt angle.
  - `LiquidSimulation.swift`: Spring-damper slosh, inertia, damping, viscosity, and smooth 2.5D side-view ↔ top-down simmering-pot blending (`flatness`).
  - `BubbleEngine.swift`: Strict charging-only bubble engine (sustained bubbles ONLY when actively charging), charging-port eruption on connect, brief farewell flurry on disconnect, orientation-dependent rising vs. surface-bursting ripples, and lava-lamp merge/divide.
- **GPU Rendering** (`JUICE/Rendering/`): `LiquidMetalView.swift` + `LiquidShaders.metal` (60 FPS Metal fragment shader).
- **Sensors & Battery** (`JUICE/Sensors/`): `MotionService.swift` (`CMMotionManager`), `BatteryService.swift` (`UIDevice.batteryLevel` / `batteryState`).
- **Audio** (`JUICE/Audio/`): `JuiceAudioEngine.swift` (procedural `AVAudioEngine` chimes/bloops, OFF by default, respects Silent Mode via `.ambient` session).
- **UI & Customization** (`JUICE/App/`): `ContentView.swift` (tap anywhere to open settings; no liquid poking/dragging), `SettingsSheet.swift` (color presets + custom picker, viscosity, wave intensity, bubble density/size, audio toggle, live preview).
- **Home-Screen Widget** (`JUICEWidget/`): Native `WidgetKit` Small & Medium widgets synced via App Group `group.com.juice.battery`.

### Android (`android/`)
- **Physics & Simulation** (`app/src/main/java/com/juice/battery/physics/`): `VolumeSolver.kt`, `LiquidSimulation.kt`, `BubbleEngine.kt`.
- **GPU Rendering** (`app/src/main/java/com/juice/battery/rendering/`): `LiquidGLSurfaceView.kt`, `LiquidGLRenderer.kt`, `LiquidShaders.kt` (60 FPS OpenGL ES 2.0 fragment shader).
- **Sensors & Battery** (`app/src/main/java/com/juice/battery/sensors/`): `MotionService.kt` (`SensorManager` `TYPE_GRAVITY` / `TYPE_ACCELEROMETER` + `TYPE_LINEAR_ACCELERATION`), `BatteryService.kt` (`BatteryManager` / `ACTION_BATTERY_CHANGED`).
- **Audio** (`app/src/main/java/com/juice/battery/audio/`): `JuiceAudioEngine.kt` (procedural `AudioTrack`, OFF by default, respects silent/vibrate ringer mode).
- **UI & Customization** (`MainActivity.kt`, `ui/SettingsSheet.kt`): Full-screen vessel, prominent percentage + charging badge, tap-for-settings bottom sheet with live preview.
- **Home-Screen Widget** (`widget/JuiceWidgetProvider.kt`, `widget/JuiceWidgetRenderer.kt`): Resizable native `AppWidgetProvider` rendering the transparent battery vessel bitmap with custom liquid color and live battery status.

## Running on Devices
- **iOS**: Open `ios/JUICE.xcodeproj` in Xcode, select your development team for `JUICE` and `JUICEWidgetExtension`, and run on a physical iPhone (recommended for CoreMotion gravity & real battery state).
- **Android**: Open `android/` in Android Studio or run `./gradlew installDebug` with a physical Android device connected via USB.
