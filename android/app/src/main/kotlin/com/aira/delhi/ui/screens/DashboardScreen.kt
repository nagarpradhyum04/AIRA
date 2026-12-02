package com.aira.delhi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aira.delhi.core.theme.BlueAccent
import com.aira.delhi.core.theme.GreenAccent
import com.aira.delhi.core.theme.NavyPrimary
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.DashboardResponseDto
import com.aira.delhi.ui.viewmodel.DashboardMonitoringViewModel
import com.aira.delhi.ui.viewmodel.SessionViewModel
import com.aira.delhi.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardMonitoringViewModel,
    sessionViewModel: SessionViewModel,
    onNavigate: (String) -> Unit,
) {
    val state by viewModel.dashboardState.collectAsState()
    val units by sessionViewModel.units.collectAsState()
    val userRole by sessionViewModel.userRole.collectAsState()
    val isLoggedIn by sessionViewModel.isLoggedIn.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("AIRA Delhi-NCR", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Pollution Intelligence & Control Support",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                IconButton(onClick = { onNavigate("alerts") }) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Alerts")
                }
                IconButton(onClick = { onNavigate("settings") }) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            },
        )

        when (val s = state) {
            is UiState.Loading -> LoadingState()
            is UiState.Error -> ErrorState(s.message, onRetry = { viewModel.loadDashboard() })
            is UiState.Success -> {
                val dash: DashboardResponseDto = s.data
                val st = dash.primaryStation
                val aqiColor = AqiUtils.colorForAqi(st.aqiValue)

                PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = { viewModel.loadDashboard() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (s.isOfflineCache) {
                            OfflineBanner(s.cacheAgeMinutes)
                        }
                        if (st.isStale) {
                            StaleDataBanner(st.dataAgeMinutes)
                        }

                        // Primary AQI Hero Card
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${st.area}, ${st.city}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = "Nearest Station: ${st.stationName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DataLabelBadge(label = st.dataLabel, isDemo = st.isDemo)
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "${st.aqiValue}",
                                        style = MaterialTheme.typography.displayLarge,
                                        color = aqiColor,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(aqiColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "${st.aqiCategory} · Indian CPCB AQI",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = aqiColor,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Dominant: ${st.dominantPollutant}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "PM2.5: ${st.pm25?.let { "%.1f".format(it) } ?: "--"} µg/m³",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = "PM10: ${st.pm10?.let { "%.1f".format(it) } ?: "--"} µg/m³",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = "Temp: ${AqiUtils.formatTemperature(st.weather?.temperatureC, units)} · RH: ${st.weather?.humidityPct?.toInt() ?: "--"}%",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(10.dp))

                            Text(
                                text = dash.personalizedAdvisory,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Updated ${AqiUtils.formatTimestampIst(st.measuredAt)} (${AqiUtils.formatDataAge(st.dataAgeMinutes)}) · Source: ${st.sourceName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Forecast & Alerts Strip
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate("prediction") },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.AutoGraph, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(18.dp))
                                    Text("24h ML Forecast", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = dash.forecast24hAqi?.let { "AQI ${it.toInt()}" } ?: "--",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary,
                                )
                                Text(
                                    text = "Trend: ${dash.forecast24hTrend ?: "Stable"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            SectionCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate("alerts") },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                                    Text("Active Alerts", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${dash.activeAlertCount} NCR",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isLoggedIn) "${dash.unreadNotificationCount} unread" else "Tap to inspect",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Cleanest vs Worst NCR Station Comparison
                        if (dash.cleanestStation != null && dash.worstStation != null) {
                            SectionCard {
                                Text("Delhi-NCR Spatial Spread", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Cleanest Area", style = MaterialTheme.typography.labelMedium, color = GreenAccent)
                                        Text(dash.cleanestStation.area, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("AQI ${dash.cleanestStation.aqiValue} (${dash.cleanestStation.aqiCategory})", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Worst Hotspot", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC62828))
                                        Text(dash.worstStation.area, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("AQI ${dash.worstStation.aqiValue} (${dash.worstStation.aqiCategory})", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        // Feature Hub Grid (Quick access to all control-support modules)
                        Text("Pollution Intelligence Modules", style = MaterialTheme.typography.titleMedium)
                        val modules = buildList {
                            add(Triple("AI Forecast", Icons.Outlined.Timeline, "prediction"))
                            add(Triple("Source Analysis", Icons.Outlined.PieChart, "sources"))
                            add(Triple("Recommendations", Icons.Outlined.Shield, "recommendations"))
                            add(Triple("Health Profile", Icons.Outlined.FavoriteBorder, "health_profile"))
                            add(Triple("Historical Trends", Icons.Outlined.History, "history"))
                            add(Triple("Alerts & Thresholds", Icons.Outlined.NotificationsActive, "alerts"))
                            if (userRole == "authority") {
                                add(Triple("Authority Control", Icons.Outlined.Policy, "authority"))
                            }
                        }
                        modules.chunked(2).forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowItems.forEach { (title, icon, route) ->
                                    DashboardModuleTile(
                                        title = title,
                                        icon = icon,
                                        onClick = { onNavigate(route) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardModuleTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
