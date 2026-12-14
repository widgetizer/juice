package com.juice.battery.prefs

import android.content.Context
import android.graphics.Color
import com.juice.battery.sensors.ChargingState

data class JuicePreferences(
    val liquidColorArgb: Int = DEFAULT_COLOR_ARGB,
    val viscosity: Float = 0.30f,
    val waveIntensity: Float = 0.65f,
    val bubbleDensity: Float = 0.55f,
    val bubbleSize: Float = 0.50f,
    val audioEnabled: Boolean = false
) {
    val red: Float get() = Color.red(liquidColorArgb) / 255f
    val green: Float get() = Color.green(liquidColorArgb) / 255f
    val blue: Float get() = Color.blue(liquidColorArgb) / 255f

    companion object {
        val DEFAULT_COLOR_ARGB: Int = Color.rgb(56, 235, 107)

        val PRESETS: List<Pair<String, Int>> = listOf(
            "Electric Lime" to Color.rgb(56, 235, 107),
            "Tangerine" to Color.rgb(255, 133, 36),
            "Berry" to Color.rgb(242, 56, 122),
            "Ocean" to Color.rgb(31, 184, 250),
            "Grape" to Color.rgb(163, 87, 250),
            "Gold" to Color.rgb(250, 204, 41)
        )
    }
}

class JuicePreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): JuicePreferences {
        return JuicePreferences(
            liquidColorArgb = prefs.getInt(KEY_COLOR, JuicePreferences.DEFAULT_COLOR_ARGB),
            viscosity = prefs.getFloat(KEY_VISCOSITY, 0.30f),
            waveIntensity = prefs.getFloat(KEY_WAVE, 0.65f),
            bubbleDensity = prefs.getFloat(KEY_DENSITY, 0.55f),
            bubbleSize = prefs.getFloat(KEY_SIZE, 0.50f),
            audioEnabled = prefs.getBoolean(KEY_AUDIO, false)
        )
    }

    fun save(value: JuicePreferences) {
        prefs.edit()
            .putInt(KEY_COLOR, value.liquidColorArgb)
            .putFloat(KEY_VISCOSITY, value.viscosity)
            .putFloat(KEY_WAVE, value.waveIntensity)
            .putFloat(KEY_DENSITY, value.bubbleDensity)
            .putFloat(KEY_SIZE, value.bubbleSize)
            .putBoolean(KEY_AUDIO, value.audioEnabled)
            .apply()
    }

    fun saveBatterySnapshot(level: Float, state: ChargingState) {
        prefs.edit()
            .putFloat(KEY_BATTERY_LEVEL, level)
            .putString(KEY_CHARGING_STATE, state.name)
            .apply()
    }

    fun loadBatterySnapshot(): Pair<Float, ChargingState> {
        val level = prefs.getFloat(KEY_BATTERY_LEVEL, 0.72f)
        val stateName = prefs.getString(KEY_CHARGING_STATE, ChargingState.UNPLUGGED.name)
        val state = runCatching { ChargingState.valueOf(stateName ?: "") }.getOrDefault(ChargingState.UNPLUGGED)
        return level to state
    }

    companion object {
        private const val PREFS_NAME = "juice_prefs_v1"
        private const val KEY_COLOR = "liquid_color"
        private const val KEY_VISCOSITY = "viscosity"
        private const val KEY_WAVE = "wave_intensity"
        private const val KEY_DENSITY = "bubble_density"
        private const val KEY_SIZE = "bubble_size"
        private const val KEY_AUDIO = "audio_enabled"
        private const val KEY_BATTERY_LEVEL = "battery_level"
        private const val KEY_CHARGING_STATE = "charging_state"
    }
}
