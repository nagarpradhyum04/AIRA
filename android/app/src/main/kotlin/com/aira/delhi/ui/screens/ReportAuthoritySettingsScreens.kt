package com.aira.delhi.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.aira.delhi.core.theme.BlueAccent
import com.aira.delhi.core.theme.GreenAccent
import com.aira.delhi.core.ui.*
import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.core.util.ServerConfig
import com.aira.delhi.data.remote.dto.WhatIfRequestDto
import com.aira.delhi.ui.viewmodel.ReportsAndAuthorityViewModel
import com.aira.delhi.ui.viewmodel.SessionViewModel
import com.aira.delhi.ui.viewmodel.UiState
import java.io.File

private fun copyUriToCacheFile(context: Context, uri: Uri): String? {
    return try {
        val outFile = File(context.cacheDir, "report_upload_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    vm: ReportsAndAuthorityViewModel,
    sessionVm: SessionViewModel,
    onRequireAuth: () -> Unit,
) {
    val isLoggedIn by sessionVm.isLoggedIn.collectAsState()
    val reportsState by vm.reportsState.collectAsState()
    val pending by vm.pendingReports.collectAsState()
    val submitMsg by vm.submitMessage.collectAsState()
    val context = LocalContext.current

    var category by remember { mutableStateOf("waste_burning") }
    var description by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("28.6286") }
    var longitude by remember { mutableStateOf("77.2410") }
    var addressText by remember { mutableStateOf("ITO Corridor, New Delhi") }
    var selectedImagePath by remember { mutableStateOf<String?>(null) }
    var cameraTempFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) selectedImagePath = copyUriToCacheFile(context, uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && cameraTempFile != null) selectedImagePath = cameraTempFile!!.absolutePath
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) vm.loadReports("mine")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Report Pollution", fontWeight = FontWeight.Bold) },
            actions = {
                if (isLoggedIn) {
                    IconButton(onClick = { vm.loadReports("mine") }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Reports")
                    }
                }
            },
        )

        if (!isLoggedIn) {
            EmptyState(
                title = "Sign in to report pollution incidents",
                subtitle = "Citizen reports are geo-tagged, photo-backed, and tracked from Submitted to Resolved.",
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
            if (!submitMsg.isNullOrBlank()) {
                Surface(color = BlueAccent.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(submitMsg!!, color = BlueAccent, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            if (pending.isNotEmpty()) {
                SectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pending.size} Offline Queued Report(s)", style = MaterialTheme.typography.titleMedium, color = Color(0xFF9A5B00))
                            Text("Waiting for network sync or tap Retry.", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { vm.retryQueuedReports() }) { Text("Retry Now") }
                    }
                }
            }

            SectionCard {
                Text("Submit New Incident", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val categories = listOf(
                    "waste_burning" to "Waste Burning",
                    "industrial_smoke" to "Industrial Smoke",
                    "construction_dust" to "Construction Dust",
                    "road_dust" to "Road Dust",
                    "other" to "Other",
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { (key, label) ->
                        FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe the pollution incident") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    label = { Text("Location / Landmark (editable)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                    OutlinedButton(
                        onClick = {
                            val tmp = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                            cameraTempFile = tmp
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                }

                if (selectedImagePath != null) {
                    Spacer(Modifier.height(8.dp))
                    AsyncImage(
                        model = File(selectedImagePath!!),
                        contentDescription = "Selected evidence",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(10.dp)),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val latVal = latitude.toDoubleOrNull() ?: 28.6286
                        val lonVal = longitude.toDoubleOrNull() ?: 77.2410
                        vm.submitReport(category, description, latVal, lonVal, addressText, selectedImagePath)
                        description = ""
                        selectedImagePath = null
                    },
                    enabled = description.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Submit Pollution Report")
                }
            }

            Text("My Submitted Reports & Status", style = MaterialTheme.typography.titleMedium)
            when (val s = reportsState) {
                is UiState.Loading -> LoadingState("Loading your reports...")
                is UiState.Error -> ErrorState(s.message) { vm.loadReports("mine") }
                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        EmptyState("No reports submitted yet", "Submit an incident above to track enforcement progress.")
                    } else {
                        s.data.forEach { rep ->
                            SectionCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("#${rep.id} · ${AqiUtils.categoryTitle(rep.category)}", style = MaterialTheme.typography.titleMedium)
                                    val statusColor = when (rep.status) {
                                        "Resolved" -> GreenAccent
                                        "Under review" -> BlueAccent
                                        else -> Color(0xFFD97706)
                                    }
                                    Box(
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(statusColor.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(rep.status, style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(rep.description, style = MaterialTheme.typography.bodyMedium)
                                rep.addressText?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (rep.imageUrls.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    AsyncImage(
                                        model = ServerConfig.serverRootUrl + rep.imageUrls.first(),
                                        contentDescription = "Report image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                if (rep.statusHistory.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    rep.statusHistory.forEach { h ->
                                        Text(
                                            "• ${h.status} (${AqiUtils.formatTimestampIst(h.changedAt)}): ${h.remark ?: ""}",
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorityScreen(
    vm: ReportsAndAuthorityViewModel,
    sessionVm: SessionViewModel,
    onBack: () -> Unit,
) {
    val userRole by sessionVm.userRole.collectAsState()
    val state by vm.authorityState.collectAsState()
    val whatIfResult by vm.whatIfResult.collectAsState()
    val msg by vm.submitMessage.collectAsState()

    var selectedStationId by remember { mutableStateOf<Int?>(null) }
    var vehicleRed by remember { mutableFloatStateOf(30f) }
    var dustRed by remember { mutableFloatStateOf(40f) }
    var industryRed by remember { mutableFloatStateOf(20f) }
    var biomassRed by remember { mutableFloatStateOf(35f) }

    LaunchedEffect(userRole) {
        if (userRole == "authority") vm.loadAuthorityDashboard()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Authority Control Support", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
        )

        if (userRole != "authority") {
            EmptyState(
                title = "Authority Role Required",
                subtitle = "This policy control-support screen is restricted to authority accounts. Sign in with the Authority Demo account to evaluate.",
            )
            return
        }

        when (val s = state) {
            is UiState.Loading -> LoadingState("Loading hotspot rankings & policy simulator...")
            is UiState.Error -> ErrorState(s.message) { vm.loadAuthorityDashboard() }
            is UiState.Success -> {
                val data = s.data
                val defaultStId = selectedStationId ?: data.rankedHotspots.firstOrNull()?.stationId ?: 1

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

                    // Interactive What-If Simulator (ESTIMATE)
                    SectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("What-If Control Simulator", style = MaterialTheme.typography.titleMedium)
                            DataLabelBadge("ESTIMATED")
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            data.rankedHotspots.take(6).forEach { hs ->
                                FilterChip(
                                    selected = defaultStId == hs.stationId,
                                    onClick = { selectedStationId = hs.stationId },
                                    label = { Text("${hs.area} (${hs.aqiValue})") },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Vehicle Emissions Curb: ${vehicleRed.toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(value = vehicleRed, onValueChange = { vehicleRed = it }, valueRange = 0f..80f)
                        Text("Construction & Road Dust Suppression: ${dustRed.toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(value = dustRed, onValueChange = { dustRed = it }, valueRange = 0f..80f)
                        Text("Industrial Stack Control: ${industryRed.toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(value = industryRed, onValueChange = { industryRed = it }, valueRange = 0f..80f)
                        Text("Biomass / Waste Burning Enforcement: ${biomassRed.toInt()}%", style = MaterialTheme.typography.labelMedium)
                        Slider(value = biomassRed, onValueChange = { biomassRed = it }, valueRange = 0f..80f)

                        Button(
                            onClick = {
                                vm.runWhatIf(
                                    WhatIfRequestDto(
                                        stationId = defaultStId,
                                        vehicleReductionPct = vehicleRed.toDouble(),
                                        constructionDustReductionPct = dustRed.toDouble(),
                                        industryReductionPct = industryRed.toDouble(),
                                        biomassReductionPct = biomassRed.toDouble(),
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Run What-If Estimate")
                        }

                        if (whatIfResult != null) {
                            val wi = whatIfResult!!
                            Spacer(Modifier.height(10.dp))
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${wi.stationName} (${wi.dataLabel})", style = MaterialTheme.typography.titleSmall)
                                    Text("Baseline AQI: ${wi.baselineAqi} (${wi.baselineCategory}) -> Estimated AQI: ${wi.estimatedProjectedAqi.toInt()} (${wi.estimatedProjectedCategory})", fontWeight = FontWeight.Bold)
                                    Text("Estimated Drop: -${wi.estimatedAqiReduction} AQI (${wi.estimatedReductionPct}%)", color = GreenAccent)
                                    Text(wi.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // Ranked Hotspots
                    Text("Ranked NCR Hotspots", style = MaterialTheme.typography.titleMedium)
                    data.rankedHotspots.forEach { hs ->
                        SectionCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("#${hs.rank} ${hs.stationName}", style = MaterialTheme.typography.titleMedium)
                                    Text("Top Source (${hs.sourceDataLabel}): ${hs.topEstimatedSource} (${hs.topSourcePct}%)", style = MaterialTheme.typography.bodySmall)
                                    Text("Citizen Reports: ${hs.citizenReportCount} · Dominant: ${hs.dominantPollutant}", style = MaterialTheme.typography.labelMedium)
                                }
                                Text("${hs.aqiValue}", style = MaterialTheme.typography.headlineMedium, color = AqiUtils.colorForAqi(hs.aqiValue))
                            }
                        }
                    }

                    // Enforcement Queue
                    Text("Citizen Reports Queue", style = MaterialTheme.typography.titleMedium)
                    data.recentReports.forEach { rep ->
                        SectionCard {
                            Text("#${rep.id} · ${AqiUtils.categoryTitle(rep.category)} (${rep.status})", style = MaterialTheme.typography.titleSmall)
                            Text(rep.description, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { vm.updateReportStatus(rep.id, "Under review", "Inspection squad dispatched") }) {
                                    Text("Under review")
                                }
                                Button(onClick = { vm.updateReportStatus(rep.id, "Resolved", "Enforcement action completed") }) {
                                    Text("Resolve")
                                }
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
fun SettingsScreen(
    sessionVm: SessionViewModel,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenHealthProfile: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenAuthority: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val isLoggedIn by sessionVm.isLoggedIn.collectAsState()
    val profile by sessionVm.profileState.collectAsState()
    val locations by sessionVm.locations.collectAsState()
    val isDark by sessionVm.isDarkTheme.collectAsState()
    val units by sessionVm.units.collectAsState()
    val statusMsg by sessionVm.statusMessage.collectAsState()
    val role by sessionVm.userRole.collectAsState()

    var editName by remember(profile) { mutableStateOf(profile?.fullName ?: sessionVm.tokenManager.getFullName()) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        sessionVm.loadProfileAndLocations()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Profile & Settings", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!statusMsg.isNullOrBlank()) {
                Surface(color = GreenAccent.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(statusMsg!!, color = GreenAccent, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionCard {
                if (isLoggedIn) {
                    Text("Account Profile (${role.uppercase()})", style = MaterialTheme.typography.titleMedium)
                    Text(profile?.email ?: sessionVm.tokenManager.getEmail(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { sessionVm.updateProfile(editName, null, null, null) }) {
                        Text("Save Name")
                    }

                    if (locations.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Preferred NCR Location", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            locations.forEach { loc ->
                                FilterChip(
                                    selected = profile?.preferredLocationId == loc.id,
                                    onClick = { sessionVm.updateProfile(null, loc.id, null, null) },
                                    label = { Text(loc.name) },
                                )
                            }
                        }
                    }
                } else {
                    Text("Guest Mode", style = MaterialTheme.typography.titleMedium)
                    Text("Sign in to sync health profile, preferred location, alerts, and reports.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) { Text("Sign In / Register") }
                }
            }

            SectionCard {
                Text("Preferences", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Charcoal Dark Theme", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isDark, onCheckedChange = { sessionVm.toggleDarkTheme(it) })
                }
                Spacer(Modifier.height(6.dp))
                Text("Temperature & Wind Units", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = units == "metric", onClick = { sessionVm.changeUnits("metric") }, label = { Text("Metric (°C, km/h)") })
                    FilterChip(selected = units == "imperial", onClick = { sessionVm.changeUnits("imperial") }, label = { Text("Imperial (°F, mph)") })
                }
            }

            SectionCard {
                Text("Shortcuts", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenHealthProfile) { Text("Health Sensitivity Profile") }
                TextButton(onClick = onOpenAlerts) { Text("Notification & Threshold Settings") }
                if (role == "authority") {
                    TextButton(onClick = onOpenAuthority) { Text("Authority Control-Support View") }
                }
                TextButton(onClick = { showPrivacyDialog = true }) { Text("Data Provenance, Privacy & About AIRA") }
            }

            if (isLoggedIn) {
                OutlinedButton(
                    onClick = { sessionVm.logout(onLoggedOut) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Logout")
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } },
            title = { Text("About AIRA & Data Privacy") },
            text = {
                Text(
                    "AIRA (v1.0.0) is an AI-powered Delhi-NCR air pollution monitoring, prediction & control-support system.\n\n" +
                        "• Provenance: Readings are explicitly tagged MEASURED, MODEL-PREDICTED, or ESTIMATED.\n" +
                        "• Privacy: JWT tokens are encrypted on-device using Android Keystore. Health profiles remain strictly tied to your account and can be deleted anytime.\n" +
                        "• ML Engine: XGBoost multi-horizon regressor (24h/48h/72h) via FastAPI.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
        )
    }
}
