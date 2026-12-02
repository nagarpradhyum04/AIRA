package com.aira.delhi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aira.delhi.core.theme.BlueAccent
import com.aira.delhi.core.theme.GreenAccent
import com.aira.delhi.core.theme.NavyPrimary
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.StationAqiDto
import com.aira.delhi.ui.viewmodel.DashboardMonitoringViewModel
import com.aira.delhi.ui.viewmodel.InsightsViewModel
import com.aira.delhi.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PredictionScreen(
    stationId: Int,
    monitoringVm: DashboardMonitoringViewModel,
    insightsVm: InsightsViewModel,
    onBack: () -> Unit,
) {
    val stationsState by monitoringVm.stationsState.collectAsState()
    val predState by insightsVm.predictionState.collectAsState()
    var activeStationId by remember(stationId) { mutableIntStateOf(stationId) }

    LaunchedEffect(activeStationId) {
        insightsVm.loadPredictions(activeStationId)
    }

    val stations = (stationsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("AI AQI Forecast (24h–72h)", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = { insightsVm.loadPredictions(activeStationId, refresh = true) }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Prediction")
                }
            },
        )

        if (stations.isNotEmpty()) {
            StationChipStrip(
                stations = stations,
                selectedId = activeStationId,
                onSelect = { activeStationId = it },
            )
        }

        when (val s = predState) {
            is UiState.Loading -> LoadingState("Running XGBoost forecast...")
            is UiState.Error -> ErrorState(s.message) { insightsVm.loadPredictions(activeStationId) }
            is UiState.Success -> {
                val p = s.data
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (p.isPlaceholderBaseline) {
                        Surface(
                            color = Color(0xFFFFF3CD),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Placeholder Baseline Active: replace MODEL_ARTIFACT_PATH with production CPCB-trained model when ready.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF7A4F01),
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    SectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.stationName, style = MaterialTheme.typography.titleMedium)
                                Text("Observed Current AQI: ${p.currentAqi}", style = MaterialTheme.typography.bodySmall)
                            }
                            DataLabelBadge(label = p.dataLabel, isDemo = p.isPlaceholderBaseline)
                        }
                        Spacer(Modifier.height(12.dp))

                        val chartPoints = buildList {
                            add(
                                ChartPoint(
                                    label = "Now",
                                    value = p.currentAqi.toFloat(),
                                    low = p.currentAqi.toFloat(),
                                    high = p.currentAqi.toFloat(),
                                )
                            )
                            p.forecasts.forEach { fc ->
                                add(
                                    ChartPoint(
                                        label = "+${fc.horizonHours}h",
                                        value = fc.predictedAqi.toFloat(),
                                        low = fc.confidenceLow.toFloat(),
                                        high = fc.confidenceHigh.toFloat(),
                                    )
                                )
                            }
                        }
                        ForecastConfidenceChart(points = chartPoints)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Shaded band indicates ~80% model residual confidence interval.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    p.forecasts.forEach { fc ->
                        val c = AqiUtils.colorForAqi(fc.predictedAqi.toInt())
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("${fc.horizonHours}-Hour Forecast", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Target: ${AqiUtils.formatTimestampIst(fc.targetTimestamp)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        "Range: ${fc.confidenceLow.toInt()} – ${fc.confidenceHigh.toInt()} · Trend: ${fc.trend}",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${fc.predictedAqi.toInt()}", style = MaterialTheme.typography.headlineMedium, color = c)
                                    Text(fc.predictedCategory, style = MaterialTheme.typography.labelMedium, color = c)
                                }
                            }
                        }
                    }

                    // Mandatory Model Metadata Card
                    SectionCard {
                        Text("ML Model Provenance", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("Model: ${p.modelName} (v${p.modelVersion})", style = MaterialTheme.typography.bodySmall)
                        Text("Last Trained: ${AqiUtils.formatTimestampIst(p.lastTrainedAt)}", style = MaterialTheme.typography.bodySmall)
                        Text("Input Timestamp: ${AqiUtils.formatTimestampIst(p.inputTimestamp)}", style = MaterialTheme.typography.bodySmall)
                        if (p.trainedOn.isNotBlank()) {
                            Text("Training Dataset: ${p.trainedOn}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (p.validationMetrics.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Validation MAE / RMSE: " + p.validationMetrics.entries.joinToString(" | ") {
                                    "${it.key}: ${it.value.mae}/${it.value.rmse}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceAnalysisScreen(
    stationId: Int,
    monitoringVm: DashboardMonitoringViewModel,
    insightsVm: InsightsViewModel,
    onBack: () -> Unit,
) {
    val stationsState by monitoringVm.stationsState.collectAsState()
    val sourceState by insightsVm.sourceState.collectAsState()
    var activeStationId by remember(stationId) { mutableIntStateOf(stationId) }

    LaunchedEffect(activeStationId) {
        insightsVm.loadSources(activeStationId)
    }

    val stations = (stationsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Pollution Source Analysis", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
        )

        if (stations.isNotEmpty()) {
            StationChipStrip(stations = stations, selectedId = activeStationId, onSelect = { activeStationId = it })
        }

        when (val s = sourceState) {
            is UiState.Loading -> LoadingState("Estimating sector contributions...")
            is UiState.Error -> ErrorState(s.message) { insightsVm.loadSources(activeStationId) }
            is UiState.Success -> {
                val src = s.data
                val colors = listOf(BlueAccent, Color(0xFFD97706), NavyPrimary, Color(0xFFDC2626), GreenAccent)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.stationName, style = MaterialTheme.typography.titleMedium)
                                Text("Fire hotspots tracked nearby: ${src.fireHotspotCount}", style = MaterialTheme.typography.bodySmall)
                            }
                            DataLabelBadge(label = src.dataLabel)
                        }

                        Spacer(Modifier.height(14.dp))
                        src.shares.forEachIndexed { idx, item ->
                            val barColor = colors[idx % colors.size]
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.source, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${item.percentage}% (${item.dataLabel})", style = MaterialTheme.typography.labelMedium, color = barColor, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((item.percentage / 100.0).toFloat().coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(barColor),
                                    )
                                }
                            }
                        }
                    }

                    SectionCard {
                        Text("Methodology Note", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            src.methodologyNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    stationId: Int,
    monitoringVm: DashboardMonitoringViewModel,
    insightsVm: InsightsViewModel,
    onBack: () -> Unit,
) {
    val stationsState by monitoringVm.stationsState.collectAsState()
    val historyState by insightsVm.historyState.collectAsState()

    var activeStationId by remember(stationId) { mutableIntStateOf(stationId) }
    var comparisonId by remember { mutableStateOf<Int?>(null) }
    var rangeType by remember { mutableStateOf("weekly") }
    var selectedPollutant by remember { mutableStateOf("AQI") }
    var startDateText by remember { mutableStateOf("") }
    var endDateText by remember { mutableStateOf("") }

    LaunchedEffect(activeStationId, rangeType, comparisonId) {
        if (rangeType != "custom") {
            insightsVm.loadHistory(activeStationId, rangeType, comparisonId)
        }
    }

    val stations = (stationsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Historical Analysis", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
        )

        if (stations.isNotEmpty()) {
            StationChipStrip(stations = stations, selectedId = activeStationId, onSelect = { activeStationId = it })
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Range & Pollutant controls
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("daily" to "24h Daily", "weekly" to "7d Weekly", "monthly" to "30d Monthly", "custom" to "Custom Dates").forEach { (key, label) ->
                    FilterChip(selected = rangeType == key, onClick = { rangeType = key }, label = { Text(label) })
                }
            }

            if (rangeType == "custom") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = startDateText,
                        onValueChange = { startDateText = it },
                        label = { Text("Start YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = endDateText,
                        onValueChange = { endDateText = it },
                        label = { Text("End YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (startDateText.length == 10 && endDateText.length == 10) {
                                insightsVm.loadHistory(activeStationId, "custom", comparisonId, startDateText, endDateText)
                            }
                        },
                    ) { Text("Go") }
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("AQI", "PM2.5", "PM10", "NO2", "SO2", "CO", "O3").forEach { pol ->
                    FilterChip(selected = selectedPollutant == pol, onClick = { selectedPollutant = pol }, label = { Text(pol) })
                }
            }

            // Comparison station picker
            if (stations.size > 1) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Compare:", style = MaterialTheme.typography.labelMedium)
                    FilterChip(selected = comparisonId == null, onClick = { comparisonId = null }, label = { Text("None") })
                    stations.filter { it.stationId != activeStationId }.take(5).forEach { st ->
                        FilterChip(selected = comparisonId == st.stationId, onClick = { comparisonId = st.stationId }, label = { Text(st.area) })
                    }
                }
            }

            when (val s = historyState) {
                is UiState.Loading -> LoadingState("Loading historical trends...")
                is UiState.Error -> ErrorState(s.message) { insightsVm.loadHistory(activeStationId, rangeType, comparisonId) }
                is UiState.Success -> {
                    val h = s.data
                    if (h.points.isEmpty()) {
                        EmptyState("No history in selected window", "Try expanding to Weekly or Monthly range.")
                    } else {
                        fun valueFor(pt: com.aira.delhi.data.remote.dto.HistoryPointDto): Float = when (selectedPollutant) {
                            "PM2.5" -> (pt.pm25 ?: 0.0).toFloat()
                            "PM10" -> (pt.pm10 ?: 0.0).toFloat()
                            "NO2" -> (pt.no2 ?: 0.0).toFloat()
                            "SO2" -> (pt.so2 ?: 0.0).toFloat()
                            "CO" -> (pt.co ?: 0.0).toFloat()
                            "O3" -> (pt.o3 ?: 0.0).toFloat()
                            else -> pt.aqiValue.toFloat()
                        }

                        val primaryPts = h.points.map {
                            ChartPoint(AqiUtils.formatTimestampIst(it.measuredAt).substringBefore(","), valueFor(it))
                        }
                        val compPts = h.comparisonPoints.map {
                            ChartPoint(AqiUtils.formatTimestampIst(it.measuredAt).substringBefore(","), valueFor(it))
                        }
                        val values = primaryPts.map { it.value }

                        SectionCard {
                            Text("${h.stationName} · $selectedPollutant Trend", style = MaterialTheme.typography.titleMedium)
                            if (h.comparisonStationName != null) {
                                Text(
                                    "Comparing against ${h.comparisonStationName} (green line)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GreenAccent,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ForecastConfidenceChart(points = primaryPts, comparisonPoints = compPts)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Min: ${values.minOrNull()?.toInt() ?: 0}", style = MaterialTheme.typography.labelMedium)
                                Text("Avg: ${values.average().toInt()}", style = MaterialTheme.typography.labelMedium)
                                Text("Max: ${values.maxOrNull()?.toInt() ?: 0}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StationChipStrip(
    stations: List<StationAqiDto>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        stations.forEach { st ->
            FilterChip(
                selected = st.stationId == selectedId,
                onClick = { onSelect(st.stationId) },
                label = { Text(st.area) },
            )
        }
    }
}
