package com.gameboost.thermal

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock

data class HeatReading(
    val batteryTempC: Float?,
    val thermalStatus: Int?,
    val headroom: Float?,
    val readAt: Long = SystemClock.elapsedRealtime(),
)

/**
 * Reads battery temperature, platform thermal status (API 29+) and thermal
 * headroom (API 30+). Every source can be unavailable on some devices, so all
 * fields are nullable.
 */
object HeatReader {

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun read(context: Context): HeatReading {
        val temp = runCatching {
            val intent: Intent? = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                ?: Int.MIN_VALUE
            if (tenths == Int.MIN_VALUE) null else tenths / 10f
        }.getOrNull()

        val power = context.getSystemService(PowerManager::class.java)

        val status = if (Build.VERSION.SDK_INT >= 29 && power != null) {
            runCatching { power.currentThermalStatus }.getOrNull()
        } else {
            null
        }

        val headroom = if (Build.VERSION.SDK_INT >= 30 && power != null) {
            runCatching { power.getThermalHeadroom(10) }
                .getOrNull()
                ?.takeUnless { it.isNaN() || it.isInfinite() }
        } else {
            null
        }

        return HeatReading(batteryTempC = temp, thermalStatus = status, headroom = headroom)
    }

    fun thermalLabel(status: Int?): String = when (status) {
        null -> "Unavailable"
        0 -> "None"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutdown"
        else -> "Unknown"
    }

    fun isHot(reading: HeatReading): Boolean {
        val temp = reading.batteryTempC
        val status = reading.thermalStatus
        val headroom = reading.headroom
        return (temp != null && temp >= 43f) ||
            (status != null && status >= 2) ||
            (headroom != null && headroom >= 0.85f)
    }

    fun advice(reading: HeatReading): String? {
        if (!isHot(reading)) return null
        return "The device is getting hot. Lower the game's graphics preset and FPS cap, " +
            "reduce screen brightness, stop charging while playing and remove the case. " +
            "If it stays hot, take a break and let the phone cool down."
    }
}
