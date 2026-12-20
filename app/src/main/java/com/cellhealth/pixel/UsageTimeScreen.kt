package com.cellhealth.pixel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

private val UBgDeep = Color(0xFF1E2A2D)
private val UCardSurface = Color(0xFF28373B)
private val UCardElevated = Color(0xFF344648)
private val UTextPrimary = Color(0xFFFBE0C3)
private val UAccentPeach = Color(0xFFFFBB9B)
private val UTextMuted = Color(0xFF9EB0B7)
private val UBorderSubtle = Color(0xFF42575B)
private val UGoodEmerald = Color(0xFF7ED9A4)
private val UWarnAmber = Color(0xFFF5C97B)

@Composable
fun UsageTimeTab(
    snapshot: BatterySnapshot,
    effectiveFullMah: Int,
    effectiveHealthPct: Float
) {
    var conditions by remember { mutableStateOf(UsageConditions()) }
    var selectedCategory by remember { mutableStateOf(AppCategory.ALL) }
    var subMode by remember { mutableStateOf(0) } // 0 = Single Apps, 1 = Multi-App Combos
    val customSelectedIds = remember { mutableStateListOf("tradingview", "exness_xm") }

    val remainingMah = (effectiveFullMah * (snapshot.levelPercent / 100f)).roundToInt()
    val remainingWh = (remainingMah * Pixel6ProSpecs.NOMINAL_VOLTAGE_V) / 1000f

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Active Energy Summary Banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = UCardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, UBorderSubtle, RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "USABLE ENERGY RIGHT NOW",
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = UAccentPeach
                    )
                    Text(
                        text = "${snapshot.levelPercent}% left • $remainingMah mAh (${String.format(Locale.US, "%.1f", remainingWh)} Wh)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = UTextPrimary
                    )
                    Text(
                        text = "Scaled to ${effectiveHealthPct.roundToInt()}% health ($effectiveFullMah mAh) • ${String.format(Locale.US, "%.1f°C", snapshot.temperatureC)}",
                        fontSize = 11.sp,
                        color = UTextMuted
                    )
                }
            }
        }

        // Conditions Control Panel (Quality, Volume, Bluetooth, Network, Brightness)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = UCardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, UBorderSubtle, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Live Usage Conditions",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = UTextPrimary
                )

                // Video Quality
                ConditionChipRow(
                    label = "Video Quality",
                    options = VideoQuality.entries.map { it.label },
                    selectedIndex = VideoQuality.entries.indexOf(conditions.videoQuality),
                    onSelect = { idx -> conditions = conditions.copy(videoQuality = VideoQuality.entries[idx]) }
                )

                // Audio Output (Speakers vs Bluetooth)
                ConditionChipRow(
                    label = "Audio Output",
                    options = AudioOutputMode.entries.map { it.label },
                    selectedIndex = AudioOutputMode.entries.indexOf(conditions.audioOutput),
                    onSelect = { idx -> conditions = conditions.copy(audioOutput = AudioOutputMode.entries[idx]) }
                )

                // Volume (shown when Speakers active; informative note when Bluetooth active)
                if (conditions.audioOutput == AudioOutputMode.SPEAKERS) {
                    ConditionChipRow(
                        label = "Speaker Volume",
                        options = VolumePreset.entries.map { it.label },
                        selectedIndex = VolumePreset.entries.indexOf(conditions.volume),
                        onSelect = { idx -> conditions = conditions.copy(volume = VolumePreset.entries[idx]) }
                    )
                } else {
                    Text(
                        text = "Bluetooth active: Phone speaker amp is off (~0.16 W steady BT draw — saves power vs. high speaker volume).",
                        fontSize = 11.sp,
                        color = UGoodEmerald,
                        lineHeight = 15.sp
                    )
                }

                // Network & Brightness
                ConditionChipRow(
                    label = "Network",
                    options = NetworkMode.entries.map { it.label },
                    selectedIndex = NetworkMode.entries.indexOf(conditions.network),
                    onSelect = { idx -> conditions = conditions.copy(network = NetworkMode.entries[idx]) }
                )

                ConditionChipRow(
                    label = "Screen Brightness",
                    options = BrightnessPreset.entries.map { it.label },
                    selectedIndex = BrightnessPreset.entries.indexOf(conditions.brightness),
                    onSelect = { idx -> conditions = conditions.copy(brightness = BrightnessPreset.entries[idx]) }
                )
            }
        }

        // Single Apps vs Multi-App Combinations Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(UCardSurface)
                .border(1.dp, UBorderSubtle, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Single Apps (${Pixel6ProUsageModel.apps.size})", "Multi-App Combos").forEachIndexed { idx, title ->
                val selected = subMode == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) UCardElevated else Color.Transparent)
                        .clickable { subMode = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) UTextPrimary else UTextMuted
                    )
                }
            }
        }

        if (subMode == 0) {
            // Category Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) UAccentPeach else UCardSurface)
                            .border(
                                1.dp,
                                if (selected) UAccentPeach else UBorderSubtle,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) UBgDeep else UTextMuted
                        )
                    }
                }
            }

            val filteredApps = if (selectedCategory == AppCategory.ALL) {
                Pixel6ProUsageModel.apps
            } else {
                Pixel6ProUsageModel.apps.filter { it.category == selectedCategory }
            }

            filteredApps.forEach { app ->
                val est = Pixel6ProUsageModel.estimateSingleApp(
                    profile = app,
                    conditions = conditions,
                    effectiveFullMah = effectiveFullMah,
                    levelPercent = snapshot.levelPercent,
                    temperatureC = snapshot.temperatureC
                )
                UsageResultCard(
                    title = app.name,
                    subtitle = app.subtitle,
                    badge = if (app.supportsVideoQuality) conditions.videoQuality.label else app.category.label,
                    estimate = est
                )
            }
        } else {
            // Custom Combination Builder
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = UCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, UAccentPeach.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Build Your Own Combination (Pick 2–4 Apps)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = UTextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Pixel6ProUsageModel.apps.forEach { app ->
                            val picked = customSelectedIds.contains(app.id)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (picked) UGoodEmerald.copy(alpha = 0.2f) else UCardElevated)
                                    .border(
                                        1.dp,
                                        if (picked) UGoodEmerald else UBorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        if (picked && customSelectedIds.size > 2) {
                                            customSelectedIds.remove(app.id)
                                        } else if (!picked && customSelectedIds.size < 4) {
                                            customSelectedIds.add(app.id)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = app.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (picked) UGoodEmerald else UTextMuted
                                )
                            }
                        }
                    }

                    val customWeights = customSelectedIds.map { it to (1f / customSelectedIds.size.toFloat()) }
                    val customEst = Pixel6ProUsageModel.estimateCombo(
                        appWeights = customWeights,
                        multitaskOverhead = 1.07f,
                        conditions = conditions,
                        effectiveFullMah = effectiveFullMah,
                        levelPercent = snapshot.levelPercent,
                        temperatureC = snapshot.temperatureC
                    )
                    val pickedNames = customSelectedIds.mapNotNull { Pixel6ProUsageModel.appById[it]?.name }.joinToString(" + ")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(UCardElevated)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pickedNames,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = UTextPrimary
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.2f W • %.1f%%/hr • Full 100%%: %s",
                                    customEst.totalWatts,
                                    customEst.drainPercentPerHour,
                                    formatHoursMinutes(customEst.fullChargeMinutes)
                                ),
                                fontSize = 11.sp,
                                color = UTextMuted
                            )
                        }
                        Text(
                            text = formatHoursMinutes(customEst.remainingMinutes),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = UGoodEmerald
                        )
                    }
                }
            }

            // Curated Real-World Combinations
            Pixel6ProUsageModel.combos.forEach { combo ->
                val est = Pixel6ProUsageModel.estimateCombo(
                    appWeights = combo.appWeights,
                    multitaskOverhead = combo.multitaskOverhead,
                    conditions = conditions,
                    effectiveFullMah = effectiveFullMah,
                    levelPercent = snapshot.levelPercent,
                    temperatureC = snapshot.temperatureC
                )
                UsageResultCard(
                    title = combo.title,
                    subtitle = combo.subtitle,
                    badge = combo.tag,
                    estimate = est
                )
            }
        }
    }
}

@Composable
private fun ConditionChipRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = UTextMuted,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { idx, text ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) UAccentPeach else UCardElevated)
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = text,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) UBgDeep else UTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageResultCard(
    title: String,
    subtitle: String,
    badge: String,
    estimate: RuntimeEstimate
) {
    val runtimeColor = when {
        estimate.remainingMinutes >= 180 -> UGoodEmerald
        estimate.remainingMinutes >= 75 -> UWarnAmber
        else -> UAccentPeach
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = UCardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, UBorderSubtle, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = UTextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(UCardElevated)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = UAccentPeach
                        )
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = UTextMuted
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%.2f W • %.1f%%/hr • From 100%%: %s",
                        estimate.totalWatts,
                        estimate.drainPercentPerHour,
                        formatHoursMinutes(estimate.fullChargeMinutes)
                    ),
                    fontSize = 10.sp,
                    color = UTextMuted
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatHoursMinutes(estimate.remainingMinutes),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = runtimeColor
                )
                Text(
                    text = "left now",
                    fontSize = 10.sp,
                    color = UTextMuted
                )
            }
        }
    }
}

private fun formatHoursMinutes(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
