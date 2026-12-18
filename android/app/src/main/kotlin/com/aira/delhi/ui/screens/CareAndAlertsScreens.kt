package com.aira.delhi.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.aira.delhi.core.theme.*
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.AlertSettingsRequestDto
import com.aira.delhi.data.remote.dto.HealthProfileRequestDto
import com.aira.delhi.ui.viewmodel.CareAndAlertsViewModel
import com.aira.delhi.ui.viewmodel.SessionViewModel
import com.aira.delhi.ui.viewmodel.UiState
import com.aira.delhi.worker.AlertSyncWorker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    careVm: CareAndAlertsViewModel,
    sessionVm: SessionViewModel,
    onBack: () -> Unit,
) {
    val alertsState by careVm.alertsState.collectAsState()
    val settings by careVm.alertSettings.collectAsState()
    val actionMsg by careVm.actionMessage.collectAsState()
    val isLoggedIn by sessionVm.isLoggedIn.collectAsState()
    val context = LocalContext.current

    var threshold by remember(settings) { mutableFloatStateOf((settings?.aqiThreshold ?: 200).toFloat()) }
    var forecastWarnings by remember(settings) { mutableStateOf(settings?.enableForecastWarnings ?: true) }
    var locationAlerts by remember(settings) { mutableStateOf(settings?.enableLocationAlerts ?: true) }
    var localNotifs by remember(settings) { mutableStateOf(settings?.enableLocalNotifications ?: true) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(Unit) {
        careVm.loadAlerts()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Alerts & Early Warnings", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
            actions = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<AlertSyncWorker>().build())
                }) {
                    Text("Notify Now")
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!actionMsg.isNullOrBlank()) {
                Surface(color = GreenAccent.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(actionMsg!!, color = GreenAccent, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            if (isLoggedIn) {
                SectionCard {
                    Text("Personal Alert Thresholds", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Trigger alerts when AQI reaches ${threshold.toInt()}" +
                            (settings?.let { " (Effective with Health Profile: ${it.effectiveThreshold})" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = threshold,
                        onValueChange = { threshold = it },
                        valueRange = 50f..500f,
                        steps = 8,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Forecast early warnings (24h)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = forecastWarnings, onCheckedChange = { forecastWarnings = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Location-based warnings", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = locationAlerts, onCheckedChange = { locationAlerts = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("WorkManager local notifications", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = localNotifs, onCheckedChange = { localNotifs = it })
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            careVm.saveAlertSettings(
                                AlertSettingsRequestDto(
                                    aqiThreshold = threshold.toInt(),
                                    enableForecastWarnings = forecastWarnings,
                                    enableLocationAlerts = locationAlerts,
                                    enableLocalNotifications = localNotifs,
                                    enablePushNotifications = false,
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Alert Preferences")
                    }
                }
            }

            Text("Active & Historical Alerts", style = MaterialTheme.typography.titleMedium)
            when (val s = alertsState) {
                is UiState.Loading -> LoadingState("Loading alerts...")
                is UiState.Error -> ErrorState(s.message) { careVm.loadAlerts() }
                is UiState.Success -> {
                    if (s.isOfflineCache) OfflineBanner(s.cacheAgeMinutes)
                    if (s.data.isEmpty()) {
                        EmptyState("No alerts recorded", "Air quality is currently within safe thresholds.")
                    } else {
                        s.data.forEach { alert ->
                            val sevColor = if (alert.severity == "critical") Color(0xFFF87171) else CopperAmber
                            SectionCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(alert.title, style = MaterialTheme.typography.titleMedium, color = sevColor, modifier = Modifier.weight(1f))
                                    DataLabelBadge(alert.dataLabel)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(alert.message, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "Precaution: ${alert.precautionText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    AqiUtils.formatTimestampIst(alert.createdAt),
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecommendationsScreen(
    stationId: Int,
    careVm: CareAndAlertsViewModel,
    onBack: () -> Unit,
    onOpenHealthProfile: () -> Unit,
) {
    val state by careVm.recommendationsState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(stationId) {
        careVm.loadRecommendations(stationId)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("PROTECTION & ADVICE", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
            },
            actions = {
                TextButton(onClick = onOpenHealthProfile) { Text("Health Profile") }
            },
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillTabs(
                options = listOf("Daily Guidance", "Purifiers & Masks"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
            )
        }

        when (val s = state) {
            is UiState.Loading -> LoadingState("Personalizing guidance...")
            is UiState.Error -> ErrorState(s.message) { careVm.loadRecommendations(stationId) }
            is UiState.Success -> {
                val r = s.data
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (selectedTab == 0) {
                        SectionCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.stationName} · AQI ${r.currentAqi}", style = MaterialTheme.typography.titleMedium)
                                    Text("Risk Tier: ${r.riskTier}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                                DataLabelBadge(r.dataLabel)
                            }
                            if (r.personalizedForHealthProfile) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Tailored for Health Profile: ${r.vulnerabilityFactors.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }

                        SectionCard {
                            Text("Exposure Reduction", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text("Mask: ${r.maskGuidance}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text("Indoor & Purifier: ${r.indoorAirGuidance}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text("Best Outdoor Window: ${r.bestTimeWindow}", style = MaterialTheme.typography.bodyMedium)
                        }

                        SectionCard {
                            Text("Cleaner Commute & Areas", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            r.commuteSuggestions.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                            if (r.areasToAvoid.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Areas to Avoid Now: " + r.areasToAvoid.joinToString { "${it.area} (${it.aqi})" }, style = MaterialTheme.typography.labelMedium, color = Color(0xFFF87171))
                            }
                            if (r.cleanerAreas.isNotEmpty()) {
                                Text("Cleaner NCR Pockets: " + r.cleanerAreas.joinToString { "${it.area} (${it.aqi})" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }

                        SectionCard {
                            Text("Personal Emission Reduction & Awareness", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            r.personalEmissionTips.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            r.awarenessNotes.forEach { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        // Reference-inspired Air Purifiers & Masks specification cards with warm sand bottom strip
                        Text("Recommended Protection Gear (for AQI ${r.currentAqi})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Informational filtration specifications matched to current Delhi-NCR particulate levels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        ProtectionGearCard(
                            title = "True HEPA H13 Room Purifier",
                            specTitle = "CADR >= 320 m³/h · 99.97% @ 0.3µm",
                            description = "Captures ultra-fine PM2.5 & indoor smoke in closed bedrooms up to 400 sq ft.",
                            footerLabel = "Recommended for AQI > 200 · Indoor",
                            icon = Icons.Outlined.Air,
                        )
                        ProtectionGearCard(
                            title = "Certified N95 / FFP2 Respirator",
                            specTitle = ">= 95% Non-Oil Particulate Filtration",
                            description = "Tight nasal-bridge seal prevents PM2.5 bypass during Ring Road & Metro commutes.",
                            footerLabel = "Essential for AQI > 150 · Commute",
                            icon = Icons.Outlined.Masks,
                        )
                        ProtectionGearCard(
                            title = "Activated Carbon + HEPA Cabin Filter",
                            specTitle = "Adsorbs NO2, VOCs & Exhaust Odors",
                            description = "Pair with vehicle AC recirculation mode on congested arterial corridors.",
                            footerLabel = "Traffic & Dust Corridors",
                            icon = Icons.Outlined.FilterAlt,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectionGearCard(
    title: String,
    specTitle: String,
    description: String,
    footerLabel: String,
    icon: ImageVector,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(specTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = WarmSand, modifier = Modifier.size(32.dp))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(WarmSand)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = footerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = CharcoalBg,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthProfileScreen(
    careVm: CareAndAlertsViewModel,
    sessionVm: SessionViewModel,
    onBack: () -> Unit,
    onRequireAuth: () -> Unit,
) {
    val isLoggedIn by sessionVm.isLoggedIn.collectAsState()
    val existing by careVm.healthProfile.collectAsState()
    val msg by careVm.actionMessage.collectAsState()

    var ageGroup by remember(existing) { mutableStateOf(existing?.ageGroup ?: "adult") }
    var asthma by remember(existing) { mutableStateOf(existing?.hasAsthma ?: false) }
    var respiratory by remember(existing) { mutableStateOf(existing?.hasRespiratoryCondition ?: false) }
    var heart by remember(existing) { mutableStateOf(existing?.hasHeartCondition ?: false) }
    var outdoorWorker by remember(existing) { mutableStateOf(existing?.isOutdoorWorker ?: false) }
    var childElderly by remember(existing) { mutableStateOf(existing?.hasChildOrElderlyAtHome ?: false) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) careVm.loadHealthProfile()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Health Profile (Optional)", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
        )

        if (!isLoggedIn) {
            EmptyState(
                title = "Sign in to save your Health Profile",
                subtitle = "Health sensitivity data is stored privately on your account and can be deleted anytime.",
                actionLabel = "Sign In / Register",
                onAction = onRequireAuth,
            )
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!msg.isNullOrBlank()) {
                Surface(color = GreenAccent.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(msg!!, color = GreenAccent, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionCard {
                Text("Sensitivity & Vulnerability", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Enables stricter alert thresholds and tailored exposure advice. Stored only on your account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text("Age Group", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("child", "youth", "adult", "senior").forEach { ag ->
                        FilterChip(
                            selected = ageGroup == ag,
                            onClick = { ageGroup = ag },
                            label = { Text(ag.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                HealthToggleRow("Asthma", asthma) { asthma = it }
                HealthToggleRow("Other respiratory condition (COPD/bronchitis)", respiratory) { respiratory = it }
                HealthToggleRow("Heart / cardiovascular condition", heart) { heart = it }
                HealthToggleRow("Outdoor worker / high daily outdoor exposure", outdoorWorker) { outdoorWorker = it }
                HealthToggleRow("Child or elderly member at home", childElderly) { childElderly = it }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional notes") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        careVm.saveHealthProfile(
                            HealthProfileRequestDto(
                                ageGroup = ageGroup,
                                hasAsthma = asthma,
                                hasRespiratoryCondition = respiratory,
                                hasHeartCondition = heart,
                                isOutdoorWorker = outdoorWorker,
                                hasChildOrElderlyAtHome = childElderly,
                                notes = notes.takeIf { it.isNotBlank() },
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save Health Profile")
                }

                if (existing != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { careVm.deleteHealthProfile() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Delete Health Profile")
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
