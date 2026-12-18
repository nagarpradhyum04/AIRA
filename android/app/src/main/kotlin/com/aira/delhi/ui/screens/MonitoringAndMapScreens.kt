package com.aira.delhi.ui.screens

import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aira.delhi.core.theme.BlueAccent
import com.aira.delhi.core.theme.GreenAccent
import com.aira.delhi.core.theme.NavyPrimary
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.StationAqiDto
import com.aira.delhi.ui.viewmodel.DashboardMonitoringViewModel
import com.aira.delhi.ui.viewmodel.UiState
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringScreen(
    viewModel: DashboardMonitoringViewModel,
    onSelectStationForPrediction: (Int) -> Unit,
    onSelectStationForSources: (Int) -> Unit,
) {
    val state by viewModel.stationsState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf("All") }
    var selectedStation by remember { mutableStateOf<StationAqiDto?>(null) }

    val cities = listOf("All", "New Delhi", "Noida", "Gurugram", "Faridabad", "Ghaziabad")

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Live NCR Monitoring", fontWeight = FontWeight.Bold) },
            actions = {
                IconButton(onClick = {
                    viewModel.loadStations(
                        search = searchQuery.takeIf { it.isNotBlank() },
                        city = selectedCity.takeIf { it != "All" },
                    )
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
            },
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                viewModel.loadStations(
                    search = it.takeIf { q -> q.isNotBlank() },
                    city = selectedCity.takeIf { c -> c != "All" },
                )
            },
            placeholder = { Text("Search station, area, or city...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cities.forEach { city ->
                FilterChip(
                    selected = selectedCity == city,
                    onClick = {
                        selectedCity = city
                        viewModel.loadStations(
                            search = searchQuery.takeIf { it.isNotBlank() },
                            city = city.takeIf { it != "All" },
                        )
                    },
                    label = { Text(city) },
                )
            }
        }

        when (val s = state) {
            is UiState.Loading -> LoadingState()
            is UiState.Error -> ErrorState(s.message) { viewModel.loadStations() }
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    EmptyState(
                        title = "No matching stations",
                        subtitle = "Try clearing your search or city filter.",
                        actionLabel = "Reset Filters",
                        onAction = {
                            searchQuery = ""
                            selectedCity = "All"
                            viewModel.loadStations()
                        },
                    )
                } else {
                    if (s.isOfflineCache) {
                        OfflineBanner(
                            cacheAgeMinutes = s.cacheAgeMinutes,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            viewModel.loadStations(
                                search = searchQuery.takeIf { it.isNotBlank() },
                                city = selectedCity.takeIf { it != "All" },
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(s.data, key = { it.stationId }) { station ->
                                StationRowCard(station = station, onClick = { selectedStation = station })
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedStation != null) {
        ModalBottomSheet(onDismissRequest = { selectedStation = null }) {
            StationDetailSheetContent(
                station = selectedStation!!,
                onSetHomeStation = {
                    viewModel.selectStation(selectedStation!!.stationId)
                    selectedStation = null
                },
                onOpenForecast = {
                    val id = selectedStation!!.stationId
                    selectedStation = null
                    onSelectStationForPrediction(id)
                },
                onOpenSources = {
                    val id = selectedStation!!.stationId
                    selectedStation = null
                    onSelectStationForSources(id)
                },
            )
        }
    }
}

@Composable
private fun StationRowCard(station: StationAqiDto, onClick: () -> Unit) {
    val color = AqiUtils.colorForAqi(station.aqiValue)
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(station.stationName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${station.area}, ${station.city} · ${station.agency}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    DataLabelBadge(label = station.dataLabel, isDemo = station.isDemo)
                    Text(
                        AqiUtils.formatDataAge(station.dataAgeMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(color.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${station.aqiValue}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = color,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    station.aqiCategory,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun StationDetailSheetContent(
    station: StationAqiDto,
    onSetHomeStation: () -> Unit,
    onOpenForecast: () -> Unit,
    onOpenSources: () -> Unit,
) {
    val color = AqiUtils.colorForAqi(station.aqiValue)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(station.stationName, style = MaterialTheme.typography.titleLarge)
                Text("${station.area}, ${station.city} (${station.zone})", style = MaterialTheme.typography.bodySmall)
            }
            Text("${station.aqiValue}", style = MaterialTheme.typography.headlineMedium, color = color)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DataLabelBadge(station.dataLabel, station.isDemo)
            Text("Dominant: ${station.dominantPollutant}", style = MaterialTheme.typography.labelMedium)
            if (!station.isCpcbValid) {
                Text("(Partial CPCB sub-index)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB45309))
            }
        }

        Text("Pollutant Concentrations & CPCB Sub-Indices", style = MaterialTheme.typography.titleMedium)
        val pollutants = listOf(
            Triple("PM2.5", station.pm25?.let { "%.1f µg/m³".format(it) } ?: "--", station.subIndices["PM2.5"]),
            Triple("PM10", station.pm10?.let { "%.1f µg/m³".format(it) } ?: "--", station.subIndices["PM10"]),
            Triple("NO2", station.no2?.let { "%.1f µg/m³".format(it) } ?: "--", station.subIndices["NO2"]),
            Triple("SO2", station.so2?.let { "%.1f µg/m³".format(it) } ?: "--", station.subIndices["SO2"]),
            Triple("CO", station.co?.let { "%.2f mg/m³".format(it) } ?: "--", station.subIndices["CO"]),
            Triple("O3", station.o3?.let { "%.1f µg/m³".format(it) } ?: "--", station.subIndices["O3"]),
        )
        pollutants.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (name, valStr, subIdx) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(name, style = MaterialTheme.typography.labelMedium)
                            Text(valStr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Sub-index: ${subIdx ?: "--"}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenForecast, modifier = Modifier.weight(1f)) {
                Text("AI Forecast")
            }
            OutlinedButton(onClick = onOpenSources, modifier = Modifier.weight(1f)) {
                Text("Sources")
            }
        }
        Button(onClick = onSetHomeStation, modifier = Modifier.fillMaxWidth()) {
            Text("Set as Primary Home Station")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollutionMapScreen(
    viewModel: DashboardMonitoringViewModel,
    onOpenForecast: (Int) -> Unit,
) {
    val state by viewModel.stationsState.collectAsState()
    val fireState by viewModel.fireHotspots.collectAsState()
    var showFireLayer by remember { mutableStateOf(false) }
    var tappedStation by remember { mutableStateOf<StationAqiDto?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadFireHotspots()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Delhi-NCR Pollution Map", fontWeight = FontWeight.Bold) },
            actions = {
                FilterChip(
                    selected = showFireLayer,
                    onClick = { showFireLayer = !showFireLayer },
                    label = { Text("Fire Layer") },
                    leadingIcon = { Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            },
        )

        when (val s = state) {
            is UiState.Loading -> LoadingState()
            is UiState.Error -> ErrorState(s.message) { viewModel.loadStations() }
            is UiState.Success -> {
                val stations = s.data
                val cleanest = stations.minByOrNull { it.aqiValue }
                val worst = stations.maxByOrNull { it.aqiValue }

                // Cleaner vs Worse bar
                if (cleanest != null && worst != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                "Cleaner: ${cleanest.area} (${cleanest.aqiValue})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                        Surface(
                            color = Color(0xFF3E1C1C),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                "Hotspot: ${worst.area} (${worst.aqiValue})",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFCA5A5),
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }

                if (showFireLayer && fireState != null) {
                    Surface(
                        color = Color(0xFFFFF4E5),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "Fire/Stubble Layer (${fireState!!.dataLabel}): ${fireState!!.hotspots.size} detections. ${fireState!!.note}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7A4700),
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(10.8)
                                controller.setCenter(GeoPoint(28.6139, 77.2090))
                            }
                        },
                        update = { mapView ->
                            mapView.overlays.clear()

                            stations.forEach { st ->
                                val pt = GeoPoint(st.latitude, st.longitude)
                                val markerColor = AqiUtils.colorForAqi(st.aqiValue).toArgb()

                                // Hotspot highlight ring for Poor/Very Poor/Severe
                                if (st.aqiValue >= 201) {
                                    val circlePoints = Polygon.pointsAsCircle(pt, 2200.0)
                                    val poly = Polygon().apply {
                                        points = circlePoints
                                        fillPaint.color = android.graphics.Color.argb(42, android.graphics.Color.red(markerColor), android.graphics.Color.green(markerColor), android.graphics.Color.blue(markerColor))
                                        outlinePaint.color = markerColor
                                        outlinePaint.strokeWidth = 2f
                                    }
                                    mapView.overlays.add(poly)
                                }

                                val marker = Marker(mapView).apply {
                                    position = pt
                                    title = "${st.area}: AQI ${st.aqiValue} (${st.aqiCategory})"
                                    snippet = "PM2.5: ${st.pm25 ?: "--"} | Dominant: ${st.dominantPollutant}"
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    icon = GradientDrawable().apply {
                                        shape = GradientDrawable.OVAL
                                        setSize(42, 42)
                                        setColor(markerColor)
                                        setStroke(4, android.graphics.Color.WHITE)
                                    }
                                    setOnMarkerClickListener { _, _ ->
                                        tappedStation = st
                                        true
                                    }
                                }
                                mapView.overlays.add(marker)
                            }

                            if (showFireLayer) {
                                fireState?.hotspots?.forEach { fire ->
                                    val fm = Marker(mapView).apply {
                                        position = GeoPoint(fire.latitude, fire.longitude)
                                        title = "NASA FIRMS Fire Hotspot (${fire.acqDate})"
                                        snippet = "FRP: ${fire.frpMw} MW"
                                        icon = GradientDrawable().apply {
                                            shape = GradientDrawable.OVAL
                                            setSize(26, 26)
                                            setColor(android.graphics.Color.rgb(220, 38, 38))
                                            setStroke(3, android.graphics.Color.YELLOW)
                                        }
                                    }
                                    mapView.overlays.add(fm)
                                }
                            }
                            mapView.invalidate()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (tappedStation != null) {
                        val ts = tappedStation!!
                        SectionCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ts.stationName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "AQI ${ts.aqiValue} (${ts.aqiCategory}) · Dominant: ${ts.dominantPollutant}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AqiUtils.colorForAqi(ts.aqiValue),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                TextButton(onClick = { onOpenForecast(ts.stationId) }) {
                                    Text("Forecast")
                                }
                                IconButton(onClick = { tappedStation = null }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
