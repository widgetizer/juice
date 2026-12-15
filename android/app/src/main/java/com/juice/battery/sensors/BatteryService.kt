package com.juice.battery.sensors

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.roundToInt

enum class ChargingState(val statusLabel: String) {
    UNPLUGGED("On Battery"),
    CONNECTED_NOT_CHARGING("Connected (Not Charging)"),
    CONNECTED_FULL("Fully Charged"),
    ACTIVELY_CHARGING("Charging");

    val isActivelyCharging: Boolean get() = this == ACTIVELY_CHARGING
    val isExternalPowerConnected: Boolean get() = this != UNPLUGGED
}

data class BatterySnapshot(
    val level: Float,
    val chargingState: ChargingState
) {
    val percentageInt: Int get() = (level.coerceIn(0f, 1f) * 100f).roundToInt()
}

class BatteryService(
    private val context: Context,
    private val onUpdate: (BatterySnapshot) -> Unit
) {
    @Volatile
    var currentSnapshot: BatterySnapshot = readCurrent(context)
        private set

    private var receiver: BroadcastReceiver? = null

    fun start() {
        if (receiver != null) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        val rec = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val updated = if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                    parseIntent(intent)
                } else {
                    readCurrent(ctx)
                }
                if (updated != currentSnapshot) {
                    currentSnapshot = updated
                    onUpdate(updated)
                }
            }
        }
        receiver = rec
        val sticky = context.registerReceiver(rec, filter)
        if (sticky != null) {
            currentSnapshot = parseIntent(sticky)
            onUpdate(currentSnapshot)
        }
    }

    fun stop() {
        receiver?.let {
            runCatching { context.unregisterReceiver(it) }
        }
        receiver = null
    }

    companion object {
        fun readCurrent(context: Context): BatterySnapshot {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val base = if (sticky != null) parseIntent(sticky) else BatterySnapshot(0.72f, ChargingState.UNPLUGGED)

            if (bm != null) {
                val cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val level = if (cap in 0..100) cap / 100f else base.level
                val propStatus = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)

                val state = when {
                    !bm.isCharging && base.chargingState == ChargingState.ACTIVELY_CHARGING -> {
                        if (propStatus == BatteryManager.BATTERY_STATUS_FULL) {
                            ChargingState.CONNECTED_FULL
                        } else {
                            ChargingState.UNPLUGGED
                        }
                    }
                    propStatus == BatteryManager.BATTERY_STATUS_CHARGING -> ChargingState.ACTIVELY_CHARGING
                    propStatus == BatteryManager.BATTERY_STATUS_FULL && base.chargingState.isExternalPowerConnected -> ChargingState.CONNECTED_FULL
                    propStatus == BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargingState.UNPLUGGED
                    else -> base.chargingState
                }
                return BatterySnapshot(level = level, chargingState = state)
            }
            return base
        }

        fun parseIntent(intent: Intent): BatterySnapshot {
            val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val level = if (rawLevel >= 0) (rawLevel.toFloat() / scale.toFloat()).coerceIn(0f, 1f) else 0.72f

            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)

            val state = when {
                plugged == 0 -> ChargingState.UNPLUGGED
                status == BatteryManager.BATTERY_STATUS_CHARGING -> ChargingState.ACTIVELY_CHARGING
                status == BatteryManager.BATTERY_STATUS_FULL -> ChargingState.CONNECTED_FULL
                else -> ChargingState.CONNECTED_NOT_CHARGING
            }
            return BatterySnapshot(level = level, chargingState = state)
        }
    }
}
