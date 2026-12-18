package com.aira.delhi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aira.delhi.core.theme.*
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.DashboardResponseDto
import com.aira.delhi.ui.viewmodel.DashboardMonitoringViewModel
import com.aira.delhi.ui.viewmodel.SessionViewModel
import com.aira.delhi.ui.viewmodel.UiState
import kotlinx.coroutines.launch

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
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (val s = state) {
            is UiState.Loading -> LoadingState()
            is UiState.Error -> ErrorState(s.message, onRetry = { viewModel.loadDashboard() })
            is UiState.Success -> {
                val dash: DashboardResponseDto = s.data
                val st = dash.primaryStation
                val aqiColor = AqiUtils.colorForAqi(st.aqiValue)
                val accentAmber = MaterialTheme.colorScheme.primary
                val skylineTint = when {
                    st.aqiValue >= 401 -> Color(0xFFB33929)
                    st.aqiValue >= 301 -> Color(0xFF1A6FA8)
                    st.aqiValue >= 201 -> Color(0xFFC46D28)
                    else -> Color(0xFF2B8C5E)
                }

                // Reference-style uppercase city/station top bar with copper icons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (pagerState.currentPage == 0) "${st.area.uppercase()} · ${st.city.uppercase()}" else "DELHI-NCR ACTIONS",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = st.stationName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onNavigate("monitoring") }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Switch Station", tint = accentAmber)
                        }
                        IconButton(onClick = { onNavigate("alerts") }) {
                            Icon(Icons.Outlined.Notifications, contentDescription = "Alerts", tint = accentAmber)
                        }
                        IconButton(onClick = { onNavigate("settings") }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = accentAmber)
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                PullToRefreshBox(
                    isRefreshing = false,
                    onRefresh = { viewModel.loadDashboard() },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (s.isOfflineCache) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                OfflineBanner(s.cacheAgeMinutes)
                            }
                        }
                        if (st.isStale) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                StaleDataBanner(st.dataAgeMinutes)
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) { page ->
                            if (page == 0) {
                                // PAGE 1: Hero Air Quality + Category Ribbon + 6-Pollutant Grid + Skyline
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        // AIR QUALITY header + Giant AQI readout
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "AIR QUALITY",
                                                    fontSize = 13.sp,
                                                    letterSpacing = 2.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                )
                                                Text(
                                                    text = AqiUtils.formatDataAge(st.dataAgeMinutes).uppercase(),
                                                    fontSize = 11.sp,
                                                    letterSpacing = 1.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                DataLabelBadge(label = st.dataLabel, isDemo = st.isDemo)
                                            }

                                            Text(
                                                text = "${st.aqiValue}",
                                                fontSize = 58.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = WarmSand,
                                                lineHeight = 60.sp,
                                            )
                                        }

                                        // Full-width Category Banner (Indian CPCB)
                                        CategoryBannerBar(
                                            category = "${st.aqiCategory} · CPCB NAQI",
                                            color = aqiColor,
                                        )

                                        // 2-Column Pollutant Sub-Index Grid (matching reference PM25 AQI / PM10 AQI / NO2 AQI...)
                                        val subPairs = listOf(
                                            ("PM2.5 AQI" to (st.subIndices["PM2.5"]?.toString() ?: "--")) to
                                                ("PM10 AQI" to (st.subIndices["PM10"]?.toString() ?: "--")),
                                            ("NO2 AQI" to (st.subIndices["NO2"]?.toString() ?: "--")) to
                                                ("SO2 AQI" to (st.subIndices["SO2"]?.toString() ?: "--")),
                                            ("CO AQI" to (st.subIndices["CO"]?.toString() ?: "--")) to
                                                ("O3 AQI" to (st.subIndices["O3"]?.toString() ?: "--")),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            subPairs.forEach { (left, right) ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    PollutantGridCell(left.first, left.second, Modifier.weight(1f))
                                                    Spacer(Modifier.width(20.dp))
                                                    PollutantGridCell(right.first, right.second, Modifier.weight(1f))
                                                }
                                            }
                                        }

                                        // Compact Live Metrics & Advisory
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        "Dominant: ${st.dominantPollutant}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = accentAmber,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        "Temp ${AqiUtils.formatTemperature(st.weather?.temperatureC, units)} · RH ${st.weather?.humidityPct?.toInt() ?: "--"}%",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = dash.personalizedAdvisory,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "Source: ${st.sourceName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = "Actions & Modules →",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = accentAmber,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.clickable {
                                                            scope.launch { pagerState.animateScrollToPage(1) }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Pager dots + Dynamic Delhi-NCR Skyline above white cloud dock
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        PagerDotsIndicator(current = pagerState.currentPage, count = 2)
                                        Spacer(Modifier.height(4.dp))
                                        CitySkylineIllustration(
                                            accentColor = skylineTint,
                                            stationCode = st.stationCode,
                                        )
                                    }
                                }
                            } else {
                                // PAGE 2: Action Banners (Share a Cab / Keep Out Pollutants) + All Modules
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    // Reference-inspired Green Eco-Commute Banner
                                    ActionFeatureBanner(
                                        title = "Share a cab",
                                        subtitle = "Cut vehicular NO2 & PM2.5 · View clean commute tips",
                                        icon = Icons.Outlined.DirectionsCar,
                                        gradient = listOf(EcoCabGreen, EcoCabGreenDark),
                                        textColor = CharcoalBg,
                                        onClick = { onNavigate("recommendations") },
                                    )

                                    // Reference-inspired Blue Mask/Purifier Banner
                                    ActionFeatureBanner(
                                        title = "Keep out the pollutants!",
                                        subtitle = "N95 masks, HEPA purifiers & safe outdoor windows",
                                        icon = Icons.Outlined.Masks,
                                        gradient = listOf(ShieldBlue, ShieldBlueDark),
                                        textColor = Color.White,
                                        onClick = { onNavigate("recommendations") },
                                    )

                                    // 24h Forecast & Active Alerts strip
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SectionCard(
                                            modifier = Modifier.weight(1f).clickable { onNavigate("prediction") },
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Outlined.AutoGraph, contentDescription = null, tint = accentAmber, modifier = Modifier.size(18.dp))
                                                Text("24h ML Forecast", style = MaterialTheme.typography.labelMedium)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = dash.forecast24hAqi?.let { "AQI ${it.toInt()}" } ?: "--",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = accentAmber,
                                            )
                                            Text(
                                                text = "Trend: ${dash.forecast24hTrend ?: "Stable"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        SectionCard(
                                            modifier = Modifier.weight(1f).clickable { onNavigate("alerts") },
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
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

                                    // Cleanest vs Worst NCR Spread
                                    if (dash.cleanestStation != null && dash.worstStation != null) {
                                        SectionCard {
                                            Text("Delhi-NCR Spatial Spread", style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(8.dp))
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Cleanest Area", style = MaterialTheme.typography.labelMedium, color = EcoCabGreen)
                                                    Text(dash.cleanestStation.area, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                    Text("AQI ${dash.cleanestStation.aqiValue} (${dash.cleanestStation.aqiCategory})", style = MaterialTheme.typography.bodySmall)
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Worst Hotspot", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF87171))
                                                    Text(dash.worstStation.area, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                    Text("AQI ${dash.worstStation.aqiValue} (${dash.worstStation.aqiCategory})", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }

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
                                                    accent = accentAmber,
                                                    onClick = { onNavigate(route) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }

                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        PagerDotsIndicator(current = pagerState.currentPage, count = 2)
                                    }
                                    Spacer(Modifier.height(24.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PollutantGridCell(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.6.sp,
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = WarmSand,
        )
    }
}

@Composable
private fun PagerDotsIndicator(current: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { idx ->
            Box(
                modifier = Modifier
                    .size(if (idx == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (idx == current) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    ),
            )
        }
    }
}

@Composable
private fun ActionFeatureBanner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    textColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(gradient))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = textColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.88f))
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Explore", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = textColor, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
private fun DashboardModuleTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
