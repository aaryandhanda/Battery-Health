package com.cellhealth.pixel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val BgDeep = Color(0xFF1E2A2D)
private val CardSurface = Color(0xFF28373B)
private val CardElevated = Color(0xFF344648)
private val TextPrimary = Color(0xFFFBE0C3)
private val AccentPeach = Color(0xFFFFBB9B)
private val TextMuted = Color(0xFF9EB0B7)
private val BorderSubtle = Color(0xFF42575B)
private val GoodEmerald = Color(0xFF7ED9A4)
private val WarnAmber = Color(0xFFF5C97B)
private val AlertCoral = Color(0xFFF08A7E)

private val CellHealthColorScheme = darkColorScheme(
    primary = AccentPeach,
    onPrimary = BgDeep,
    background = BgDeep,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    secondary = TextMuted
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val reader = BatteryTelemetryReader(applicationContext)
        val storage = HealthStorage(applicationContext)

        setContent {
            MaterialTheme(colorScheme = CellHealthColorScheme) {
                CellHealthApp(reader = reader, storage = storage)
            }
        }
    }
}

@Composable
fun CellHealthApp(
    reader: BatteryTelemetryReader,
    storage: HealthStorage
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var useRatedCapacity by remember { mutableStateOf(storage.getUseRatedCapacity()) }
    var snapshot by remember { mutableStateOf(reader.readSnapshot(useRatedCapacity)) }
    var calibratedAvgMah by remember { mutableStateOf(storage.getCalibratedAverageMah()) }
    var calibratedSampleCount by remember { mutableIntStateOf(storage.getCalibratedSamples().size) }
    var history by remember { mutableStateOf(storage.getHistory()) }
    var session by remember { mutableStateOf(ChargeSessionState()) }

    // Live 15-second on-demand battery test state
    var isTesting by remember { mutableStateOf(false) }
    var testProgress by remember { mutableFloatStateOf(0f) }
    var testStageLabel by remember { mutableStateOf("Ready to scan") }
    var liveTestResult by remember { mutableStateOf<LiveTestResult?>(null) }

    val wattHistory = remember { mutableStateListOf<Float>() }

    LaunchedEffect(useRatedCapacity, session.isActive) {
        while (true) {
            val latest = reader.readSnapshot(useRatedCapacity)
            snapshot = latest

            wattHistory.add(latest.powerWatts)
            if (wattHistory.size > 30) wattHistory.removeAt(0)

            if (session.isActive) {
                session = session.copy(
                    currentLevelPercent = latest.levelPercent,
                    currentChargeMah = latest.chargeCounterMah,
                    peakWatts = max(session.peakWatts, latest.powerWatts),
                    peakTempC = max(session.peakTempC, latest.temperatureC)
                )
            }
            delay(2000L)
        }
    }

    fun startLiveHealthTest() {
        if (isTesting) return
        scope.launch {
            isTesting = true
            testProgress = 0f
            val totalSamples = 30 // 30 samples x 500ms = 15 seconds
            val samples = ArrayList<BatterySnapshot>(totalSamples)

            for (i in 1..totalSamples) {
                val sample = reader.readSnapshot(useRatedCapacity)
                samples.add(sample)
                snapshot = sample
                testProgress = i.toFloat() / totalSamples.toFloat()
                testStageLabel = when {
                    i <= 8 -> "Sampling coulomb counter (${i}/${totalSamples})..."
                    i <= 16 -> "Analyzing voltage curve & load sag..."
                    i <= 23 -> "Reading kernel cycle count & current..."
                    else -> "Checking thermal stability & computing health..."
                }
                delay(500L)
            }

            val result = LiveBatteryAnalyzer.analyze(
                samples = samples,
                calibratedAvgMah = calibratedAvgMah
            )
            liveTestResult = result
            storage.addHistoryEntry(
                HealthHistoryEntry(
                    timestampMs = result.timestampMs,
                    healthPercent = result.finalHealthPercent,
                    estimatedFullMah = result.estimatedFullMah,
                    cycleCount = result.cycleCount,
                    temperatureC = result.avgTempC,
                    source = "Live 15s Test"
                )
            )
            history = storage.getHistory()
            isTesting = false
            testStageLabel = "Test complete"
            snackbarHostState.showSnackbar(
                "Live Test Result: ${result.finalHealthPercent.roundToInt()}% (${result.estimatedFullMah} mAh)"
            )
        }
    }

    val effectiveFullMah = liveTestResult?.estimatedFullMah
        ?: calibratedAvgMah
        ?: snapshot.instantEstimatedFullMah
    val effectiveHealthPct = liveTestResult?.finalHealthPercent
        ?: effectiveFullMah?.let {
            ((it.toFloat() / snapshot.designCapacityMah.toFloat()) * 100f).coerceIn(1f, 105f)
        }
    val healthSourceLabel = when {
        liveTestResult != null -> "Live 15s Multi-Parameter Test"
        calibratedAvgMah != null -> "Calibrated ($calibratedSampleCount session${if (calibratedSampleCount == 1) "" else "s"})"
        else -> "Live Coulomb Estimate"
    }

    Scaffold(
        containerColor = BgDeep,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CellHealth",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "${snapshot.deviceModel} • ${snapshot.androidVersion}",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                StatusPill(
                    text = snapshot.chargeSpeedTier,
                    accent = if (snapshot.isCharging) GoodEmerald else AccentPeach
                )
            }

            // Segmented Tab Switcher
            TabSwitcher(
                selectedTab = selectedTab,
                sessionActive = session.isActive,
                onSelect = { selectedTab = it }
            )

            if (selectedTab == 0) {
                OverviewTab(
                    snapshot = snapshot,
                    effectiveHealthPct = effectiveHealthPct,
                    effectiveFullMah = effectiveFullMah,
                    healthSourceLabel = healthSourceLabel,
                    useRatedCapacity = useRatedCapacity,
                    wattHistory = wattHistory,
                    isTesting = isTesting,
                    testProgress = testProgress,
                    testStageLabel = testStageLabel,
                    liveTestResult = liveTestResult,
                    onRunLiveTest = { startLiveHealthTest() },
                    onToggleDesignBasis = {
                        val next = !useRatedCapacity
                        useRatedCapacity = next
                        liveTestResult = null
                        storage.saveUseRatedCapacity(next)
                        snapshot = reader.readSnapshot(next)
                    }
                )
            } else {
                CalibrateAndLogTab(
                    session = session,
                    history = history,
                    onStartSession = {
                        session = ChargeSessionState(
                            isActive = true,
                            startLevelPercent = snapshot.levelPercent,
                            startChargeMah = snapshot.chargeCounterMah,
                            currentLevelPercent = snapshot.levelPercent,
                            currentChargeMah = snapshot.chargeCounterMah,
                            peakWatts = snapshot.powerWatts,
                            peakTempC = snapshot.temperatureC,
                            startTimeMs = System.currentTimeMillis()
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar("Calibration started. Charge +10% or more with screen on.")
                        }
                    },
                    onFinishSession = {
                        val resultMah = session.estimatedFullMah
                        if (resultMah != null) {
                            storage.saveCalibratedCapacityMah(resultMah)
                            val pct = (resultMah.toFloat() / snapshot.designCapacityMah.toFloat()) * 100f
                            storage.addHistoryEntry(
                                HealthHistoryEntry(
                                    timestampMs = System.currentTimeMillis(),
                                    healthPercent = pct,
                                    estimatedFullMah = resultMah,
                                    cycleCount = snapshot.cycleCount,
                                    temperatureC = snapshot.temperatureC,
                                    source = "Calibration (+${session.deltaPercent}%)"
                                )
                            )
                            calibratedAvgMah = storage.getCalibratedAverageMah()
                            calibratedSampleCount = storage.getCalibratedSamples().size
                            history = storage.getHistory()
                            scope.launch {
                                snackbarHostState.showSnackbar("Calibrated capacity saved: $resultMah mAh")
                            }
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("Session stopped (needs at least +10% gain to save).")
                            }
                        }
                        session = ChargeSessionState()
                    },
                    onClearHistory = {
                        storage.clearHistory()
                        history = emptyList()
                        calibratedAvgMah = null
                        calibratedSampleCount = 0
                        liveTestResult = null
                        scope.launch {
                            snackbarHostState.showSnackbar("History & calibration samples cleared.")
                        }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TabSwitcher(
    selectedTab: Int,
    sessionActive: Boolean,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val tabs = listOf(
            "Live Test",
            if (sessionActive) "Calibrate • Live" else "Calibrate & Log"
        )
        tabs.forEachIndexed { index, title ->
            val selected = selectedTab == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) CardElevated else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) TextPrimary else TextMuted
                )
            }
        }
    }
}

@Composable
private fun OverviewTab(
    snapshot: BatterySnapshot,
    effectiveHealthPct: Float?,
    effectiveFullMah: Int?,
    healthSourceLabel: String,
    useRatedCapacity: Boolean,
    wattHistory: List<Float>,
    isTesting: Boolean,
    testProgress: Float,
    testStageLabel: String,
    liveTestResult: LiveTestResult?,
    onRunLiveTest: () -> Unit,
    onToggleDesignBasis: () -> Unit
) {
    // Primary On-Demand Live Test Card
    LiveTestActionCard(
        isTesting = isTesting,
        testProgress = testProgress,
        testStageLabel = testStageLabel,
        result = liveTestResult,
        onRunLiveTest = onRunLiveTest
    )

    HeroHealthCard(
        snapshot = snapshot,
        effectiveHealthPct = effectiveHealthPct,
        effectiveFullMah = effectiveFullMah,
        healthSourceLabel = healthSourceLabel,
        useRatedCapacity = useRatedCapacity,
        onToggleDesignBasis = onToggleDesignBasis
    )

    // Charging ETA banner when charging
    if (snapshot.isCharging && (snapshot.etaTo80Minutes != null || snapshot.etaToFullMinutes != null)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GoodEmerald.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Estimated Charge Time",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                    Text(
                        text = buildString {
                            snapshot.etaTo80Minutes?.let { append("~${formatDuration(it)} to 80%") }
                            if (snapshot.etaTo80Minutes != null && snapshot.etaToFullMinutes != null) append("  •  ")
                            snapshot.etaToFullMinutes?.let { append("~${formatDuration(it)} to 100%") }
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GoodEmerald
                    )
                }
                Text(
                    text = "${snapshot.levelPercent}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
        }
    }

    // 2x2 Telemetry Grid
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricTile(
            modifier = Modifier.weight(1f),
            tag = "THERMAL",
            value = String.format(Locale.US, "%.1f °C", snapshot.temperatureC),
            sublabel = thermalStatus(snapshot.temperatureC),
            accent = thermalColor(snapshot.temperatureC)
        )
        MetricTile(
            modifier = Modifier.weight(1f),
            tag = if (snapshot.isCharging) "CHARGE POWER" else "LIVE DRAW",
            value = String.format(Locale.US, "%.1f W", snapshot.powerWatts),
            sublabel = String.format(
                Locale.US,
                "%+.0f mA • %.3f V",
                snapshot.currentNowMa,
                snapshot.voltageMv / 1000f
            ),
            accent = if (snapshot.isCharging) GoodEmerald else AccentPeach
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricTile(
            modifier = Modifier.weight(1f),
            tag = "CYCLE COUNT",
            value = snapshot.cycleCount?.toString() ?: "N/A",
            sublabel = if (snapshot.cycleCount != null) "Kernel Counter" else "Android 14+ Only",
            accent = TextPrimary
        )
        MetricTile(
            modifier = Modifier.weight(1f),
            tag = "REMAINING",
            value = if (snapshot.chargeCounterMah > 0f) {
                "${snapshot.chargeCounterMah.roundToInt()} mAh"
            } else {
                "Unavailable"
            },
            sublabel = "${snapshot.levelPercent}% • ${snapshot.powerSourceLabel}",
            accent = TextPrimary
        )
    }

    // Live Wattage Sparkline
    LivePowerChartCard(
        samples = wattHistory,
        isCharging = snapshot.isCharging,
        currentWatts = snapshot.powerWatts
    )

    // Pixel 6 Pro Diagnostics
    InsightsCard(snapshot = snapshot, effectiveHealthPct = effectiveHealthPct)
}

@Composable
private fun LiveTestActionCard(
    isTesting: Boolean,
    testProgress: Float,
    testStageLabel: String,
    result: LiveTestResult?,
    onRunLiveTest: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isTesting) AccentPeach else BorderSubtle,
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Instant Battery Health Test",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "15-second live scan across capacity, voltage sag, cycles & thermals",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
            }

            if (isTesting) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { testProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = AccentPeach,
                        trackColor = CardElevated
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = testStageLabel,
                            fontSize = 12.sp,
                            color = AccentPeach,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(testProgress * 100).roundToInt()}%",
                            fontSize = 12.sp,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Button(
                    onClick = onRunLiveTest,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentPeach,
                        contentColor = BgDeep
                    )
                ) {
                    Text(
                        text = if (result == null) "Run Live Health Test (15s)" else "Re-Run Live Health Test (15s)",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            if (result != null && !isTesting) {
                val resultColor = when {
                    result.finalHealthPercent >= 85f -> GoodEmerald
                    result.finalHealthPercent >= 75f -> WarnAmber
                    else -> AlertCoral
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardElevated)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE TEST VERDICT",
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextMuted
                        )
                        Text(
                            text = "${result.finalHealthPercent.roundToInt()}% • ${healthRatingLabel(result.finalHealthPercent)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = resultColor
                        )
                    }

                    ParameterRow(
                        label = "Capacity Retention",
                        detail = "${result.estimatedFullMah} / ${result.designCapacityMah} mAh",
                        score = "${result.capacityScorePct.roundToInt()}%"
                    )
                    ParameterRow(
                        label = "Voltage & Stability",
                        detail = String.format(
                            Locale.US,
                            "%.3f V (±%d mV sag)",
                            result.avgVoltageMv / 1000f,
                            result.voltageSpreadMv
                        ),
                        score = "${result.voltageScorePct.roundToInt()}%"
                    )
                    ParameterRow(
                        label = "Cycle Wear",
                        detail = result.cycleCount?.let { "$it cycles recorded" } ?: "Not exposed by OS",
                        score = result.cycleScorePct?.let { "${it.roundToInt()}%" } ?: "N/A"
                    )
                    ParameterRow(
                        label = "Thermal Health",
                        detail = String.format(
                            Locale.US,
                            "%.1f °C (%+.1f °C drift)",
                            result.avgTempC,
                            result.tempDeltaC
                        ),
                        score = "${result.thermalScorePct.roundToInt()}%"
                    )
                }
            }
        }
    }
}

@Composable
private fun ParameterRow(
    label: String,
    detail: String,
    score: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(text = detail, fontSize = 11.sp, color = TextMuted)
        }
        Text(
            text = score,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AccentPeach
        )
    }
}

@Composable
private fun CalibrateAndLogTab(
    session: ChargeSessionState,
    history: List<HealthHistoryEntry>,
    onStartSession: () -> Unit,
    onFinishSession: () -> Unit,
    onClearHistory: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Precision Charge Calibration",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )

            if (!session.isActive) {
                Text(
                    text = "For long-term lab-grade accuracy, plug in your Pixel 6 Pro and let it gain at least +10% (20% → 85% ideal). Saved calibrations also refine your Live 15s Test score.",
                    fontSize = 13.sp,
                    color = TextMuted,
                    lineHeight = 18.sp
                )
                OutlinedButton(
                    onClick = onStartSession,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start Calibration Charge",
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Charge Gained", fontSize = 11.sp, color = TextMuted)
                        Text(
                            text = "${session.startLevelPercent}% → ${session.currentLevelPercent}% (+${session.deltaPercent}%)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoodEmerald
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Added Charge", fontSize = 11.sp, color = TextMuted)
                        Text(
                            text = "${session.deltaMah.roundToInt()} mAh",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                }

                Text(
                    text = String.format(
                        Locale.US,
                        "Peak Power: %.1f W  •  Peak Temp: %.1f °C",
                        session.peakWatts,
                        session.peakTempC
                    ),
                    fontSize = 12.sp,
                    color = TextMuted
                )

                val projected = session.estimatedFullMah
                Text(
                    text = if (projected != null) {
                        "Projected full capacity: $projected mAh — ready to save!"
                    } else {
                        "Keep charging until +10% gained (${(10 - session.deltaPercent).coerceAtLeast(0)}% to go)..."
                    },
                    fontSize = 13.sp,
                    color = if (projected != null) AccentPeach else TextMuted,
                    fontWeight = FontWeight.Medium
                )

                Button(
                    onClick = onFinishSession,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (projected != null) GoodEmerald else CardElevated,
                        contentColor = if (projected != null) BgDeep else TextPrimary
                    )
                ) {
                    Text(
                        text = if (projected != null) "Finish & Save Calibration" else "Cancel Session",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }

    val formatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Health Log (${history.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                if (history.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AlertCoral,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onClearHistory() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (history.isEmpty()) {
                Text(
                    text = "No tests logged yet. Run a Live 15s Health Test or finish a calibration charge to track degradation over time.",
                    fontSize = 12.sp,
                    color = TextMuted,
                    lineHeight = 17.sp
                )
            } else {
                history.take(12).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${entry.healthPercent.roundToInt()}% (${entry.estimatedFullMah} mAh)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${entry.source} • ${formatter.format(Date(entry.timestampMs))}",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = buildString {
                                entry.cycleCount?.let { append("${it} cyc • ") }
                                append(String.format(Locale.US, "%.1f°C", entry.temperatureC))
                            },
                            fontSize = 11.sp,
                            color = AccentPeach
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroHealthCard(
    snapshot: BatterySnapshot,
    effectiveHealthPct: Float?,
    effectiveFullMah: Int?,
    healthSourceLabel: String,
    useRatedCapacity: Boolean,
    onToggleDesignBasis: () -> Unit
) {
    val displayPct = (effectiveHealthPct ?: 0f).coerceIn(0f, 100f)
    val animatedSweep by animateFloatAsState(
        targetValue = (displayPct / 100f) * 360f,
        animationSpec = tween(durationMillis = 700),
        label = "healthRing"
    )
    val ringColor = when {
        effectiveHealthPct == null -> TextMuted
        effectiveHealthPct >= 85f -> GoodEmerald
        effectiveHealthPct >= 75f -> WarnAmber
        else -> AlertCoral
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(118.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = CardElevated,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = effectiveHealthPct?.let { "${it.roundToInt()}%" } ?: "--",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "HEALTH",
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = TextMuted
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = healthRatingLabel(effectiveHealthPct),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ringColor
                    )
                    Text(
                        text = effectiveFullMah?.let {
                            "$it mAh / ${snapshot.designCapacityMah} mAh"
                        } ?: "Design: ${snapshot.designCapacityMah} mAh",
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "System: ${snapshot.systemHealthLabel} • ${snapshot.technology}",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                    Text(
                        text = healthSourceLabel,
                        fontSize = 11.sp,
                        color = AccentPeach
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Usable Capacity vs. 80% Threshold", fontSize = 11.sp, color = TextMuted)
                    Text(
                        text = if (effectiveHealthPct != null && effectiveHealthPct >= 80f) "Above 80%" else "Service Zone",
                        fontSize = 11.sp,
                        color = ringColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(CardElevated)
                ) {
                    val fillW = size.width * (displayPct / 100f)
                    drawRect(color = ringColor, size = size.copy(width = fillW))
                    val markerX = size.width * 0.80f
                    drawLine(
                        color = TextPrimary,
                        start = Offset(markerX, 0f),
                        end = Offset(markerX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardElevated)
                    .clickable { onToggleDesignBasis() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pixel 6 Pro Design Baseline (Tap to Switch)",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Text(
                    text = if (useRatedCapacity) "4905 mAh" else "5003 mAh",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun LivePowerChartCard(
    samples: List<Float>,
    isCharging: Boolean,
    currentWatts: Float
) {
    val lineColor = if (isCharging) GoodEmerald else AccentPeach
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Power Curve (Last 60s)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = String.format(Locale.US, "%.2f W", currentWatts),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = lineColor
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BgDeep.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                if (samples.size >= 2) {
                    val maxVal = (samples.maxOrNull() ?: 5f).coerceAtLeast(3f)
                    val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                    val path = Path()
                    samples.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val y = size.height - ((v / maxVal) * size.height)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier = Modifier,
    tag: String,
    value: String,
    sublabel: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        modifier = modifier.border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = tag,
                fontSize = 10.sp,
                letterSpacing = 0.9.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = sublabel,
                fontSize = 11.sp,
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InsightsCard(
    snapshot: BatterySnapshot,
    effectiveHealthPct: Float?
) {
    val notes = buildList {
        if (snapshot.temperatureC >= 39f) {
            add("Battery is running warm (${String.format(Locale.US, "%.1f", snapshot.temperatureC)} °C). Pause heavy load or fast charging until it cools below 35 °C.")
        } else {
            add("Thermal state is healthy (${String.format(Locale.US, "%.1f", snapshot.temperatureC)} °C). Keeping daily temps under 35 °C minimizes chemical aging.")
        }

        val cycles = snapshot.cycleCount
        if (cycles != null) {
            when {
                cycles < 300 -> add("Cycle count ($cycles) is low — cell degradation should be minimal.")
                cycles < 600 -> add("Cycle count ($cycles) is moderate — typical Pixel 6 Pro capacity range is ~82–90%.")
                else -> add("Cycle count ($cycles) is high — consider a replacement cell if screen-on time drops noticeably.")
            }
        }

        if (effectiveHealthPct != null && effectiveHealthPct < 80f) {
            add("Estimated capacity is below 80%. Google recommends battery service once usable capacity falls under 80%.")
        } else {
            add("Tip: Enable Adaptive Charging or the 80% Charging Optimization limit in Pixel Settings → Battery.")
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Pixel 6 Pro Diagnostics",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            notes.forEach { note ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AccentPeach)
                    )
                    Text(
                        text = note,
                        fontSize = 12.sp,
                        color = TextMuted,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

private fun formatDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

private fun healthRatingLabel(pct: Float?): String = when {
    pct == null -> "Reading Sensor..."
    pct >= 90f -> "Excellent Condition"
    pct >= 80f -> "Healthy Battery"
    pct >= 70f -> "Moderate Wear"
    else -> "Service Recommended"
}

private fun thermalStatus(tempC: Float): String = when {
    tempC < 15f -> "Cold"
    tempC < 34f -> "Optimal"
    tempC < 39f -> "Warm"
    else -> "Hot"
}

private fun thermalColor(tempC: Float): Color = when {
    tempC < 34f -> GoodEmerald
    tempC < 39f -> WarnAmber
    else -> AlertCoral
}
