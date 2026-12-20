package com.cellhealth.pixel

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Verified Google Pixel 6 Pro battery specifications.
 * Typical capacity: 5003 mAh | Rated minimum capacity: 4905 mAh.
 */
object Pixel6ProSpecs {
    const val TYPICAL_CAPACITY_MAH = 5003
    const val RATED_CAPACITY_MAH = 4905
    const val MODEL_LABEL = "Google Pixel 6 Pro"
    const val EXTRA_CYCLE_COUNT_KEY = "android.os.extra.CYCLE_COUNT"
    const val PLUGGED_DOCK = 8
}

data class BatterySnapshot(
    val levelPercent: Int = 0,
    val statusLabel: String = "Unknown",
    val isCharging: Boolean = false,
    val powerSourceLabel: String = "On Battery",
    val chargeSpeedTier: String = "Discharging",
    val systemHealthLabel: String = "Unknown",
    val temperatureC: Float = 0f,
    val voltageMv: Int = 0,
    val currentNowMa: Float = 0f,
    val currentAvgMa: Float = 0f,
    val powerWatts: Float = 0f,
    val chargeCounterMah: Float = 0f,
    val designCapacityMah: Int = Pixel6ProSpecs.TYPICAL_CAPACITY_MAH,
    val instantEstimatedFullMah: Int? = null,
    val instantHealthPercent: Float? = null,
    val etaTo80Minutes: Int? = null,
    val etaToFullMinutes: Int? = null,
    val cycleCount: Int? = null,
    val technology: String = "Li-ion",
    val deviceModel: String = Build.MODEL ?: Pixel6ProSpecs.MODEL_LABEL,
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
)

data class LiveTestResult(
    val finalHealthPercent: Float,
    val estimatedFullMah: Int,
    val designCapacityMah: Int,
    val capacityScorePct: Float,
    val voltageScorePct: Float,
    val avgVoltageMv: Int,
    val voltageSpreadMv: Int,
    val cycleScorePct: Float?,
    val cycleCount: Int?,
    val thermalScorePct: Float,
    val avgTempC: Float,
    val tempDeltaC: Float,
    val avgCurrentMa: Float,
    val sampleCount: Int,
    val timestampMs: Long
)

data class ChargeSessionState(
    val isActive: Boolean = false,
    val startLevelPercent: Int = 0,
    val startChargeMah: Float = 0f,
    val currentLevelPercent: Int = 0,
    val currentChargeMah: Float = 0f,
    val peakWatts: Float = 0f,
    val peakTempC: Float = 0f,
    val startTimeMs: Long = 0L
) {
    val deltaPercent: Int get() = (currentLevelPercent - startLevelPercent).coerceAtLeast(0)
    val deltaMah: Float get() = (currentChargeMah - startChargeMah).coerceAtLeast(0f)

    val estimatedFullMah: Int?
        get() {
            if (deltaPercent < 10 || deltaMah <= 0f) return null
            val projected = (deltaMah / (deltaPercent / 100f)).roundToInt()
            return projected.takeIf { it in 2000..6500 }
        }
}

data class HealthHistoryEntry(
    val timestampMs: Long,
    val healthPercent: Float,
    val estimatedFullMah: Int,
    val cycleCount: Int?,
    val temperatureC: Float,
    val source: String
)

/**
 * Computes an on-the-spot multi-parameter battery health score from a burst of
 * 30 live hardware samples collected over 15 seconds.
 */
object LiveBatteryAnalyzer {

    fun analyze(
        samples: List<BatterySnapshot>,
        calibratedAvgMah: Int?
    ): LiveTestResult {
        val valid = samples.ifEmpty { listOf(BatterySnapshot()) }
        val designMah = valid.last().designCapacityMah

        // 1. Smoothed coulomb-counter full capacity estimate
        val capacityEstimates = valid.mapNotNull { it.instantEstimatedFullMah }
        val liveAvgFullMah = if (capacityEstimates.isNotEmpty()) {
            capacityEstimates.average().roundToInt()
        } else {
            calibratedAvgMah ?: designMah
        }
        val blendedFullMah = if (calibratedAvgMah != null && capacityEstimates.isNotEmpty()) {
            ((liveAvgFullMah * 0.65) + (calibratedAvgMah * 0.35)).roundToInt()
        } else {
            liveAvgFullMah
        }
        val capacityScorePct = ((blendedFullMah.toFloat() / designMah.toFloat()) * 100f)
            .coerceIn(40f, 100f)

        // 2. Voltage curve vs SoC + voltage sag stability
        val voltages = valid.map { it.voltageMv }.filter { it > 2500 }
        val avgVoltageMv = if (voltages.isNotEmpty()) voltages.average().roundToInt() else 3900
        val voltageSpreadMv = if (voltages.size >= 2) {
            (voltages.maxOrNull() ?: avgVoltageMv) - (voltages.minOrNull() ?: avgVoltageMv)
        } else {
            0
        }
        val avgLevel = valid.map { it.levelPercent }.average().toFloat().coerceIn(0f, 100f)
        val expectedMv = expectedHealthyVoltageMv(avgLevel, valid.last().isCharging)
        val voltageDeficitMv = (expectedMv - avgVoltageMv).coerceAtLeast(0f)
        val sagPenalty = ((voltageSpreadMv - 35).coerceAtLeast(0) * 0.12f).coerceAtMost(15f)
        val deficitPenalty = (voltageDeficitMv * 0.06f).coerceAtMost(25f)
        val voltageScorePct = (100f - deficitPenalty - sagPenalty).coerceIn(55f, 100f)

        // 3. Kernel cycle count retention curve (Pixel rated ~80% at 800 cycles)
        val cycleCount = valid.lastNotNullOrNull { it.cycleCount }
        val cycleScorePct = cycleCount?.let { cycles ->
            (100f - (cycles * 0.025f)).coerceIn(55f, 100f)
        }

        // 4. Thermal & OS health status check
        val temps = valid.map { it.temperatureC }
        val avgTempC = temps.average().toFloat()
        val tempDeltaC = (temps.last() - temps.first())
        val systemHealthy = valid.last().systemHealthLabel.equals("Good", ignoreCase = true)
        var thermalScore = 100f
        if (!systemHealthy) thermalScore -= 25f
        if (avgTempC > 36f) thermalScore -= ((avgTempC - 36f) * 3.5f)
        if (tempDeltaC > 1.5f) thermalScore -= ((tempDeltaC - 1.5f) * 5f)
        val thermalScorePct = thermalScore.coerceIn(50f, 100f)

        // Weighted fusion (redistribute cycle weight if kernel counter unavailable)
        val finalHealthPct = if (cycleScorePct != null) {
            (capacityScorePct * 0.55f) +
                (voltageScorePct * 0.20f) +
                (cycleScorePct * 0.15f) +
                (thermalScorePct * 0.10f)
        } else {
            (capacityScorePct * 0.65f) +
                (voltageScorePct * 0.23f) +
                (thermalScorePct * 0.12f)
        }.coerceIn(40f, 100f)

        val avgCurrentMa = valid.map { it.currentNowMa }.average().toFloat()

        return LiveTestResult(
            finalHealthPercent = finalHealthPct,
            estimatedFullMah = blendedFullMah,
            designCapacityMah = designMah,
            capacityScorePct = capacityScorePct,
            voltageScorePct = voltageScorePct,
            avgVoltageMv = avgVoltageMv,
            voltageSpreadMv = voltageSpreadMv,
            cycleScorePct = cycleScorePct,
            cycleCount = cycleCount,
            thermalScorePct = thermalScorePct,
            avgTempC = avgTempC,
            tempDeltaC = tempDeltaC,
            avgCurrentMa = avgCurrentMa,
            sampleCount = valid.size,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun expectedHealthyVoltageMv(levelPct: Float, isCharging: Boolean): Float {
        // Standard 4.4V high-voltage Li-ion nominal curve for Pixel 6 Pro
        val baseMv = 3550f + (levelPct / 100f) * 760f
        return if (isCharging) baseMv + 90f else baseMv
    }

    private inline fun <T, R> List<T>.lastNotNullOrNull(selector: (T) -> R?): R? {
        for (i in lastIndex downTo 0) {
            val v = selector(this[i])
            if (v != null) return v
        }
        return null
    }
}

class BatteryTelemetryReader(private val context: Context) {

    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    fun readSnapshot(useRatedCapacity: Boolean = false): BatterySnapshot {
        val intent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val powerSourceLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            Pixel6ProSpecs.PLUGGED_DOCK -> "Dock"
            else -> "On Battery"
        }

        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val systemHealthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            else -> "Unknown"
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        val rawCurrentNowUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val rawCurrentAvgUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)

        val absNowMa = if (rawCurrentNowUa != Int.MIN_VALUE) abs(rawCurrentNowUa) / 1000f else 0f
        val absAvgMa = if (rawCurrentAvgUa != Int.MIN_VALUE) abs(rawCurrentAvgUa) / 1000f else 0f
        val signedNowMa = if (isCharging) absNowMa else -absNowMa
        val signedAvgMa = if (isCharging) absAvgMa else -absAvgMa

        val watts = (voltageMv / 1000f) * (absNowMa / 1000f)

        val chargeSpeedTier = when {
            status == BatteryManager.BATTERY_STATUS_FULL -> "Fully Charged"
            !isCharging -> "Discharging"
            watts >= 15f -> "USB-PD Rapid"
            watts >= 6f -> "Standard Charge"
            else -> "Trickle / Slow"
        }

        val rawChargeCounterUah =
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = if (rawChargeCounterUah > 0) rawChargeCounterUah / 1000f else 0f

        val designMah = if (useRatedCapacity) {
            Pixel6ProSpecs.RATED_CAPACITY_MAH
        } else {
            detectDesignCapacityMah()
        }

        val instantFullMah = if (chargeCounterMah > 0f && levelPct >= 5) {
            val projected = (chargeCounterMah / (levelPct / 100f)).roundToInt()
            projected.takeIf { it in 2000..6500 }
        } else {
            null
        }

        val instantHealthPct = instantFullMah?.let {
            ((it.toFloat() / designMah.toFloat()) * 100f).coerceIn(1f, 110f)
        }

        val effectiveFull = (instantFullMah ?: designMah).toFloat()
        val rateMa = if (absAvgMa > 120f) absAvgMa else absNowMa
        val etaTo80 = if (isCharging && levelPct < 80 && rateMa > 120f) {
            val neededMah = ((0.80f - levelPct / 100f) * effectiveFull).coerceAtLeast(0f)
            ((neededMah / rateMa) * 60f).roundToInt().coerceIn(1, 600)
        } else {
            null
        }
        val etaToFull = if (isCharging && levelPct < 100 && rateMa > 120f) {
            val neededMah = ((1.0f - levelPct / 100f) * effectiveFull).coerceAtLeast(0f)
            ((neededMah / rateMa) * 72f).roundToInt().coerceIn(1, 720)
        } else {
            null
        }

        val cycleCount = if (Build.VERSION.SDK_INT >= 34) {
            val rawCycle = intent?.getIntExtra(Pixel6ProSpecs.EXTRA_CYCLE_COUNT_KEY, -1) ?: -1
            rawCycle.takeIf { it >= 0 }
        } else {
            null
        }

        return BatterySnapshot(
            levelPercent = levelPct,
            statusLabel = statusLabel,
            isCharging = isCharging,
            powerSourceLabel = powerSourceLabel,
            chargeSpeedTier = chargeSpeedTier,
            systemHealthLabel = systemHealthLabel,
            temperatureC = tempC,
            voltageMv = voltageMv,
            currentNowMa = signedNowMa,
            currentAvgMa = signedAvgMa,
            powerWatts = watts,
            chargeCounterMah = chargeCounterMah,
            designCapacityMah = designMah,
            instantEstimatedFullMah = instantFullMah,
            instantHealthPercent = instantHealthPct,
            etaTo80Minutes = etaTo80,
            etaToFullMinutes = etaToFull,
            cycleCount = cycleCount,
            technology = technology
        )
    }

    private fun detectDesignCapacityMah(): Int {
        val model = Build.MODEL.orEmpty()
        if (model.contains("Pixel 6 Pro", ignoreCase = true)) {
            return Pixel6ProSpecs.TYPICAL_CAPACITY_MAH
        }
        return try {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val constructor = powerProfileClass.getConstructor(Context::class.java)
            val powerProfile = constructor.newInstance(context)
            val method = powerProfileClass.getMethod("getBatteryCapacity")
            val capacity = (method.invoke(powerProfile) as? Double)?.roundToInt()
            if (capacity != null && capacity in 1500..10000) capacity else Pixel6ProSpecs.TYPICAL_CAPACITY_MAH
        } catch (_: Exception) {
            Pixel6ProSpecs.TYPICAL_CAPACITY_MAH
        }
    }
}
