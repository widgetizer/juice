package com.juice.battery

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.juice.battery.audio.JuiceAudioEngine
import com.juice.battery.prefs.JuicePreferences
import com.juice.battery.prefs.JuicePreferencesStore
import com.juice.battery.rendering.LiquidGLRenderer
import com.juice.battery.rendering.LiquidGLSurfaceView
import com.juice.battery.sensors.BatteryService
import com.juice.battery.sensors.BatterySnapshot
import com.juice.battery.sensors.MotionService
import com.juice.battery.ui.SettingsSheet
import com.juice.battery.widget.JuiceWidgetProvider

class MainActivity : AppCompatActivity() {

    private lateinit var preferencesStore: JuicePreferencesStore
    private lateinit var motionService: MotionService
    private lateinit var batteryService: BatteryService
    private lateinit var audioEngine: JuiceAudioEngine
    private lateinit var glView: LiquidGLSurfaceView

    private lateinit var percentText: TextView
    private lateinit var statusBadge: TextView

    @Volatile
    private var currentPrefs: JuicePreferences = JuicePreferences()

    @Volatile
    private var currentBattery: BatterySnapshot = BatterySnapshot(0.72f, com.juice.battery.sensors.ChargingState.UNPLUGGED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        preferencesStore = JuicePreferencesStore(this)
        currentPrefs = preferencesStore.load()

        motionService = MotionService(this)
        audioEngine = JuiceAudioEngine(this)
        batteryService = BatteryService(this) { snap ->
            currentBattery = snap
            preferencesStore.saveBatterySnapshot(snap.level, snap.chargingState)
            runOnUiThread { updateBatteryOverlay(snap) }
            JuiceWidgetProvider.requestUpdate(this)
        }
        currentBattery = batteryService.currentSnapshot

        val root = FrameLayout(this)

        val renderer = LiquidGLRenderer(
            motionService = motionService,
            audioEngine = audioEngine,
            preferencesProvider = { currentPrefs },
            batteryProvider = { currentBattery },
            reduceMotionProvider = { isReduceMotionEnabled() }
        )
        glView = LiquidGLSurfaceView(this, renderer)
        root.addView(
            glView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Prominent battery percentage + charging status overlay
        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        percentText = TextView(this).apply {
            textSize = 62f
            typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
            setTextColor(Color.WHITE)
            setShadowLayer(16f, 0f, 4f, Color.argb(140, 0, 0, 0))
            gravity = Gravity.CENTER
        }
        statusBadge = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.argb(225, 255, 255, 255))
            setPadding(34, 12, 34, 12)
            background = GradientDrawable().apply {
                cornerRadius = 60f
                setColor(Color.argb(85, 0, 0, 0))
            }
        }
        overlay.addView(percentText)
        overlay.addView(statusBadge)

        root.addView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        updateBatteryOverlay(currentBattery)

        // Tapping opens settings only (no poking/stirring/dragging the liquid)
        root.setOnClickListener {
            SettingsSheet.show(this, currentPrefs) { updated ->
                currentPrefs = updated
                preferencesStore.save(updated)
                JuiceWidgetProvider.requestUpdate(this)
            }
        }
        root.contentDescription = "Tap anywhere to open JUICE settings"

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        batteryService.start()
        if (!isReduceMotionEnabled()) {
            motionService.start()
        }
    }

    override fun onPause() {
        super.onPause()
        motionService.stop()
        batteryService.stop()
        glView.onPause()
    }

    private fun updateBatteryOverlay(snap: BatterySnapshot) {
        percentText.text = "${snap.percentageInt}%"
        val prefix = if (snap.chargingState.isActivelyCharging) "⚡ " else ""
        statusBadge.text = "$prefix${snap.chargingState.statusLabel}"
        percentText.contentDescription = "Battery ${snap.percentageInt} percent, ${snap.chargingState.statusLabel}"
    }

    private fun isReduceMotionEnabled(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return scale == 0f
    }
}
