package com.cellhealth.pixel

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HealthStorage(context: Context) {

    private val prefs = context.getSharedPreferences("cellhealth_prefs", Context.MODE_PRIVATE)

    fun saveUseRatedCapacity(useRated: Boolean) {
        prefs.edit().putBoolean(KEY_USE_RATED, useRated).apply()
    }

    fun getUseRatedCapacity(): Boolean = prefs.getBoolean(KEY_USE_RATED, false)

    fun saveCalibratedCapacityMah(capacityMah: Int) {
        val currentList = getCalibratedSamples().toMutableList()
        currentList.add(capacityMah)
        val trimmed = currentList.takeLast(10)
        prefs.edit().putString(KEY_CALIBRATED_SAMPLES, trimmed.joinToString(",")).apply()
    }

    fun getCalibratedSamples(): List<Int> {
        val raw = prefs.getString(KEY_CALIBRATED_SAMPLES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun getCalibratedAverageMah(): Int? {
        val samples = getCalibratedSamples()
        if (samples.isEmpty()) return null
        return samples.average().toInt()
    }

    fun addHistoryEntry(entry: HealthHistoryEntry) {
        val existing = getHistory().toMutableList()
        existing.add(0, entry)
        val trimmed = existing.take(30)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("ts", item.timestampMs)
                    put("health", item.healthPercent.toDouble())
                    put("mah", item.estimatedFullMah)
                    put("cycles", item.cycleCount ?: -1)
                    put("temp", item.temperatureC.toDouble())
                    put("src", item.source)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun getHistory(): List<HealthHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val cycles = obj.optInt("cycles", -1).takeIf { it >= 0 }
                    add(
                        HealthHistoryEntry(
                            timestampMs = obj.optLong("ts", 0L),
                            healthPercent = obj.optDouble("health", 0.0).toFloat(),
                            estimatedFullMah = obj.optInt("mah", 0),
                            cycleCount = cycles,
                            temperatureC = obj.optDouble("temp", 0.0).toFloat(),
                            source = obj.optString("src", "Snapshot")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearHistory() {
        prefs.edit()
            .remove(KEY_HISTORY)
            .remove(KEY_CALIBRATED_SAMPLES)
            .apply()
    }

    companion object {
        private const val KEY_USE_RATED = "use_rated_capacity"
        private const val KEY_CALIBRATED_SAMPLES = "calibrated_samples"
        private const val KEY_HISTORY = "health_history"
    }
}
