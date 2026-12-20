package com.cellhealth.pixel

import kotlin.math.roundToInt

enum class VideoQuality(val label: String, val decodeDeltaW: Float, val netDeltaW: Float) {
    Q1080P("1080p", 0.0f, 0.0f),
    Q720P("720p", -0.20f, -0.08f),
    Q480P("480p", -0.34f, -0.14f)
}

enum class VolumePreset(val label: String, val speakerWatts: Float) {
    V100("100%", 1.15f),
    V80("80%", 0.78f),
    V75("75%", 0.65f),
    V70("70%", 0.55f),
    V50("50%", 0.32f),
    V20("20%", 0.12f)
}

enum class AudioOutputMode(val label: String) {
    SPEAKERS("Phone Speakers"),
    BLUETOOTH("Bluetooth Earphones")
}

enum class NetworkMode(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR_5G("5G / Cellular")
}

enum class BrightnessPreset(val label: String, val oledWatts: Float) {
    LOW("Low 30%", 0.45f),
    MEDIUM("Med 55%", 0.95f),
    HIGH("High 85%", 1.65f)
}

enum class AppCategory(val label: String) {
    ALL("All"),
    SOCIAL_VIDEO("Social & Video"),
    TRADING_WORK("Trading & Work"),
    AUDIO_UTILITY("Audio & Daily"),
    HEAVY_LOAD("Heavy Load")
}

data class UsageConditions(
    val videoQuality: VideoQuality = VideoQuality.Q1080P,
    val volume: VolumePreset = VolumePreset.V70,
    val audioOutput: AudioOutputMode = AudioOutputMode.SPEAKERS,
    val network: NetworkMode = NetworkMode.WIFI,
    val brightness: BrightnessPreset = BrightnessPreset.MEDIUM
)

/**
 * Hardware-calibrated power model for Google Pixel 6 Pro:
 * - Google Tensor G1 SoC + 6.7" QHD+ LTPO OLED + Exynos 5123b 5G modem.
 */
data class AppPowerProfile(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: AppCategory,
    val baseSocWatts: Float,
    val oledScale: Float,
    val wifiRadioWatts: Float,
    val cellular5gExtraWatts: Float,
    val audioScale: Float,
    val supportsVideoQuality: Boolean
)

data class AppComboPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val appWeights: List<Pair<String, Float>>,
    val multitaskOverhead: Float = 1.07f
)

data class RuntimeEstimate(
    val remainingMinutes: Int,
    val fullChargeMinutes: Int,
    val totalWatts: Float,
    val drainPercentPerHour: Float
)

object Pixel6ProUsageModel {

    val apps: List<AppPowerProfile> = listOf(
        AppPowerProfile(
            id = "youtube",
            name = "YouTube",
            subtitle = "Continuous video streaming",
            category = AppCategory.SOCIAL_VIDEO,
            baseSocWatts = 1.05f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.25f,
            cellular5gExtraWatts = 0.62f,
            audioScale = 1.0f,
            supportsVideoQuality = true
        ),
        AppPowerProfile(
            id = "instagram",
            name = "Instagram",
            subtitle = "Continuous Reels & Feed scrolling",
            category = AppCategory.SOCIAL_VIDEO,
            baseSocWatts = 1.55f,
            oledScale = 1.05f,
            wifiRadioWatts = 0.38f,
            cellular5gExtraWatts = 0.68f,
            audioScale = 0.90f,
            supportsVideoQuality = true
        ),
        AppPowerProfile(
            id = "tiktok",
            name = "TikTok / Shorts",
            subtitle = "Continuous vertical HD video stream",
            category = AppCategory.SOCIAL_VIDEO,
            baseSocWatts = 1.70f,
            oledScale = 1.05f,
            wifiRadioWatts = 0.42f,
            cellular5gExtraWatts = 0.72f,
            audioScale = 1.0f,
            supportsVideoQuality = true
        ),
        AppPowerProfile(
            id = "tradingview",
            name = "TradingView",
            subtitle = "Live multi-timeframe charts & indicators",
            category = AppCategory.TRADING_WORK,
            baseSocWatts = 1.65f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.35f,
            cellular5gExtraWatts = 0.65f,
            audioScale = 0.10f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "exness_xm",
            name = "Exness / XM Trading",
            subtitle = "Live quotes, tick charts & order execution",
            category = AppCategory.TRADING_WORK,
            baseSocWatts = 1.45f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.32f,
            cellular5gExtraWatts = 0.62f,
            audioScale = 0.10f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "whatsapp_chat",
            name = "WhatsApp (Chats)",
            subtitle = "Active messaging, groups & voice notes",
            category = AppCategory.AUDIO_UTILITY,
            baseSocWatts = 0.65f,
            oledScale = 0.95f,
            wifiRadioWatts = 0.18f,
            cellular5gExtraWatts = 0.42f,
            audioScale = 0.18f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "whatsapp_video",
            name = "WhatsApp Video Call",
            subtitle = "Front camera + live audio/video codec",
            category = AppCategory.HEAVY_LOAD,
            baseSocWatts = 2.35f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.55f,
            cellular5gExtraWatts = 0.88f,
            audioScale = 0.95f,
            supportsVideoQuality = true
        ),
        AppPowerProfile(
            id = "netflix",
            name = "Netflix / Prime Video",
            subtitle = "Long-form HD streaming playback",
            category = AppCategory.SOCIAL_VIDEO,
            baseSocWatts = 1.10f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.26f,
            cellular5gExtraWatts = 0.60f,
            audioScale = 1.0f,
            supportsVideoQuality = true
        ),
        AppPowerProfile(
            id = "spotify_ytm",
            name = "YouTube Music / Spotify",
            subtitle = "Audio streaming (mostly screen-off)",
            category = AppCategory.AUDIO_UTILITY,
            baseSocWatts = 0.26f,
            oledScale = 0.08f,
            wifiRadioWatts = 0.16f,
            cellular5gExtraWatts = 0.38f,
            audioScale = 1.0f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "chrome",
            name = "Chrome / Web Reading",
            subtitle = "Articles, news & research browsing",
            category = AppCategory.TRADING_WORK,
            baseSocWatts = 0.95f,
            oledScale = 1.0f,
            wifiRadioWatts = 0.25f,
            cellular5gExtraWatts = 0.50f,
            audioScale = 0.05f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "maps",
            name = "Google Maps Navigation",
            subtitle = "Live GPS + 3D route + voice prompts",
            category = AppCategory.HEAVY_LOAD,
            baseSocWatts = 1.85f,
            oledScale = 1.25f,
            wifiRadioWatts = 0.35f,
            cellular5gExtraWatts = 0.72f,
            audioScale = 0.45f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "gaming",
            name = "Heavy Gaming (BGMI / CODM)",
            subtitle = "High-FPS Tensor G1 GPU + network",
            category = AppCategory.HEAVY_LOAD,
            baseSocWatts = 3.95f,
            oledScale = 1.10f,
            wifiRadioWatts = 0.45f,
            cellular5gExtraWatts = 0.75f,
            audioScale = 0.90f,
            supportsVideoQuality = false
        ),
        AppPowerProfile(
            id = "camera_4k",
            name = "Camera (4K Recording)",
            subtitle = "Main sensor + ISP + OIS stabilization",
            category = AppCategory.HEAVY_LOAD,
            baseSocWatts = 4.60f,
            oledScale = 1.20f,
            wifiRadioWatts = 0.05f,
            cellular5gExtraWatts = 0.10f,
            audioScale = 0.0f,
            supportsVideoQuality = false
        )
    )

    val appById: Map<String, AppPowerProfile> = apps.associateBy { it.id }

    val combos: List<AppComboPreset> = listOf(
        AppComboPreset(
            id = "yt_ig",
            title = "YouTube + Instagram",
            subtitle = "50% YouTube videos + 50% Instagram Reels/Feed",
            tag = "Popular Mix",
            appWeights = listOf("youtube" to 0.50f, "instagram" to 0.50f),
            multitaskOverhead = 1.06f
        ),
        AppComboPreset(
            id = "tv_broker",
            title = "TradingView + Exness / XM",
            subtitle = "Active charting + live order execution",
            tag = "Active Trader",
            appWeights = listOf("tradingview" to 0.55f, "exness_xm" to 0.45f),
            multitaskOverhead = 1.08f
        ),
        AppComboPreset(
            id = "tv_yt",
            title = "TradingView + YouTube",
            subtitle = "Live market analysis streams + chart tracking",
            tag = "Market Study",
            appWeights = listOf("tradingview" to 0.55f, "youtube" to 0.45f),
            multitaskOverhead = 1.08f
        ),
        AppComboPreset(
            id = "full_trading_desk",
            title = "TradingView + Exness/XM + WhatsApp",
            subtitle = "Charts, broker execution & trading groups",
            tag = "Pro Desk",
            appWeights = listOf("tradingview" to 0.45f, "exness_xm" to 0.35f, "whatsapp_chat" to 0.20f),
            multitaskOverhead = 1.09f
        ),
        AppComboPreset(
            id = "social_binge",
            title = "Instagram + TikTok + WhatsApp",
            subtitle = "Short-form scrolling with active chats",
            tag = "Social Binge",
            appWeights = listOf("instagram" to 0.40f, "tiktok" to 0.40f, "whatsapp_chat" to 0.20f),
            multitaskOverhead = 1.07f
        ),
        AppComboPreset(
            id = "music_scroll",
            title = "YT Music/Spotify + Instagram + WhatsApp",
            subtitle = "Background music while scrolling & chatting",
            tag = "Chill Session",
            appWeights = listOf("spotify_ytm" to 0.40f, "instagram" to 0.35f, "whatsapp_chat" to 0.25f),
            multitaskOverhead = 1.06f
        ),
        AppComboPreset(
            id = "study_research",
            title = "YouTube + Chrome Research",
            subtitle = "Lectures, tutorials & reading articles",
            tag = "Study Mode",
            appWeights = listOf("youtube" to 0.55f, "chrome" to 0.45f),
            multitaskOverhead = 1.05f
        ),
        AppComboPreset(
            id = "entertainment_mix",
            title = "YouTube + Netflix + WhatsApp",
            subtitle = "Long-form streaming with occasional replies",
            tag = "Entertainment",
            appWeights = listOf("youtube" to 0.40f, "netflix" to 0.45f, "whatsapp_chat" to 0.15f),
            multitaskOverhead = 1.05f
        ),
        AppComboPreset(
            id = "heavy_gamer_mix",
            title = "Heavy Gaming + YouTube + WhatsApp",
            subtitle = "High-load gaming with video & chat breaks",
            tag = "Heavy Load",
            appWeights = listOf("gaming" to 0.60f, "youtube" to 0.25f, "whatsapp_chat" to 0.15f),
            multitaskOverhead = 1.08f
        )
    )

    fun computeAppWatts(profile: AppPowerProfile, conditions: UsageConditions): Float {
        val soc = (profile.baseSocWatts + if (profile.supportsVideoQuality) conditions.videoQuality.decodeDeltaW else 0f)
            .coerceAtLeast(0.18f)

        val oled = conditions.brightness.oledWatts * profile.oledScale

        val baseNet = (profile.wifiRadioWatts + if (profile.supportsVideoQuality) conditions.videoQuality.netDeltaW else 0f)
            .coerceAtLeast(0.05f)
        val radio = if (conditions.network == NetworkMode.CELLULAR_5G) {
            baseNet + profile.cellular5gExtraWatts
        } else {
            baseNet
        }

        // Bluetooth earphones turn off internal stereo speaker amp (~0W) and draw steady ~0.16W radio
        val rawAudioWatts = when (conditions.audioOutput) {
            AudioOutputMode.SPEAKERS -> conditions.volume.speakerWatts
            AudioOutputMode.BLUETOOTH -> 0.16f
        }
        val audio = rawAudioWatts * profile.audioScale

        // System idle/OS floor (~0.18W)
        return (0.18f + soc + oled + radio + audio).coerceAtLeast(0.45f)
    }

    fun estimateSingleApp(
        profile: AppPowerProfile,
        conditions: UsageConditions,
        effectiveFullMah: Int,
        levelPercent: Int,
        temperatureC: Float
    ): RuntimeEstimate {
        val watts = computeAppWatts(profile, conditions)
        return wattsToRuntime(watts, effectiveFullMah, levelPercent, temperatureC)
    }

    fun estimateCombo(
        appWeights: List<Pair<String, Float>>,
        multitaskOverhead: Float,
        conditions: UsageConditions,
        effectiveFullMah: Int,
        levelPercent: Int,
        temperatureC: Float
    ): RuntimeEstimate {
        val totalWeight = appWeights.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0.01f)
        var weightedWatts = 0f
        appWeights.forEach { (id, weight) ->
            val profile = appById[id]
            if (profile != null) {
                weightedWatts += computeAppWatts(profile, conditions) * (weight / totalWeight)
            }
        }
        val finalWatts = (weightedWatts * multitaskOverhead).coerceAtLeast(0.50f)
        return wattsToRuntime(finalWatts, effectiveFullMah, levelPercent, temperatureC)
    }

    private fun wattsToRuntime(
        watts: Float,
        effectiveFullMah: Int,
        levelPercent: Int,
        temperatureC: Float
    ): RuntimeEstimate {
        val thermalEfficiency = when {
            temperatureC >= 39f -> 0.91f
            temperatureC >= 35f -> 0.96f
            temperatureC in 1f..14.9f -> 0.93f
            else -> 1.00f
        }
        val fullWh = (effectiveFullMah.toFloat() * Pixel6ProSpecs.NOMINAL_VOLTAGE_V) / 1000f
        val usableFullWh = fullWh * thermalEfficiency
        val usableRemainingWh = usableFullWh * (levelPercent.coerceIn(0, 100) / 100f)

        val fullHours = (usableFullWh / watts).coerceIn(0.1f, 72f)
        val remHours = (usableRemainingWh / watts).coerceIn(0f, 72f)
        val drainPctPerHr = if (fullHours > 0f) (100f / fullHours) else 0f

        return RuntimeEstimate(
            remainingMinutes = (remHours * 60f).roundToInt(),
            fullChargeMinutes = (fullHours * 60f).roundToInt(),
            totalWatts = watts,
            drainPercentPerHour = drainPctPerHr
        )
    }
}
