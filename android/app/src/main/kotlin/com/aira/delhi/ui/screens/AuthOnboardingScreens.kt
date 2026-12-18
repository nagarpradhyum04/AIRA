package com.aira.delhi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aira.delhi.core.theme.CharcoalBg
import com.aira.delhi.core.theme.CharcoalCard
import com.aira.delhi.core.theme.CopperAmber
import com.aira.delhi.core.theme.EcoCabGreen
import com.aira.delhi.core.theme.ShieldBlue
import com.aira.delhi.core.theme.WarmSand
import com.aira.delhi.core.ui.CitySkylineIllustration
import com.aira.delhi.core.ui.SectionCard
import com.aira.delhi.ui.viewmodel.SessionViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
) {
    LaunchedEffect(Unit) {
        delay(900)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(CharcoalBg, CharcoalCard))
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(CopperAmber.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Air,
                    contentDescription = "AIRA Logo",
                    tint = CopperAmber,
                    modifier = Modifier.size(48.dp),
                )
            }
            Text(
                text = "AIRA",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
            )
            Text(
                text = "AI-Powered Air Pollution Monitoring,\nPrediction & Control-Support · Delhi-NCR",
                style = MaterialTheme.typography.bodyMedium,
                color = WarmSand,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(
                color = CopperAmber,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp),
            )
        }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            CitySkylineIllustration(accentColor = CopperAmber, stationCode = "DL_ITO")
        }
    }
}

private data class OnboardingPage(
    val title: String,
    val body: String,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
) {
    val pages = remember {
        listOf(
            OnboardingPage(
                title = "Real-Time Delhi-NCR Monitoring",
                body = "Track official Indian CPCB NAQI scores, PM2.5, PM10, NO2, SO2, CO, and O3 across Delhi, Noida, Gurugram, Faridabad, and Ghaziabad with transparent data provenance.",
                icon = Icons.Outlined.Sensors,
                accent = EcoCabGreen,
            ),
            OnboardingPage(
                title = "XGBoost 24h–72h AI Forecasting",
                body = "View multi-horizon pollution forecasts with confidence intervals, estimated source apportionment, and cleaner vs. hotspot zones on an interactive NCR map.",
                icon = Icons.Outlined.AutoGraph,
                accent = ShieldBlue,
            ),
            OnboardingPage(
                title = "Personalized Protection & Policy Action",
                body = "Get early-warning alerts tailored to your Health Profile, report local pollution incidents with offline sync, and explore control-support What-If estimates.",
                icon = Icons.Outlined.HealthAndSafety,
                accent = CopperAmber,
            ),
        )
    }
    var pageIndex by remember { mutableIntStateOf(0) }
    val page = pages[pageIndex]

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onComplete) {
                    Text("Skip")
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(page.accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(page.icon, contentDescription = null, tint = page.accent, modifier = Modifier.size(54.dp))
                }
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = page.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    pages.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (idx == pageIndex) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == pageIndex) CopperAmber else MaterialTheme.colorScheme.outline
                                ),
                        )
                    }
                }
                Button(
                    onClick = {
                        if (pageIndex < pages.lastIndex) pageIndex++ else onComplete()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (pageIndex < pages.lastIndex) "Next" else "Get Started")
                }
            }
        }
    }
}

@Composable
fun AuthScreen(
    sessionViewModel: SessionViewModel,
    onAuthenticated: () -> Unit,
    onContinueGuest: () -> Unit,
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("citizen") }

    val loading by sessionViewModel.authLoading.collectAsState()
    val error by sessionViewModel.authError.collectAsState()

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Air, contentDescription = null, tint = CopperAmber, modifier = Modifier.size(34.dp))
                Column {
                    Text("AIRA Delhi-NCR", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Environmental Monitoring & Control Support",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionCard {
                TabRow(selectedTabIndex = if (isRegisterMode) 1 else 0) {
                    Tab(selected = !isRegisterMode, onClick = {
                        isRegisterMode = false
                        sessionViewModel.clearMessages()
                    }, text = { Text("Sign In") })
                    Tab(selected = isRegisterMode, onClick = {
                        isRegisterMode = true
                        sessionViewModel.clearMessages()
                    }, text = { Text("Register") })
                }

                Spacer(Modifier.height(16.dp))

                if (isRegisterMode) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isRegisterMode) {
                    Spacer(Modifier.height(12.dp))
                    Text("Account Role", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedRole == "citizen",
                            onClick = { selectedRole = "citizen" },
                            label = { Text("Citizen") },
                        )
                        FilterChip(
                            selected = selectedRole == "authority",
                            onClick = { selectedRole = "authority" },
                            label = { Text("Authority / Policy") },
                        )
                    }
                }

                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (isRegisterMode) {
                            sessionViewModel.register(email, password, fullName, selectedRole, onAuthenticated)
                        } else {
                            sessionViewModel.login(email, password, onAuthenticated)
                        }
                    },
                    enabled = !loading && email.isNotBlank() && password.length >= 6 && (!isRegisterMode || fullName.length >= 2),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(if (isRegisterMode) "Create Account" else "Sign In")
                    }
                }
            }

            SectionCard {
                Text("Demo Accounts (for Viva & Evaluation)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pre-seeded demo accounts for testing Citizen vs Authority/Policy workflows:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            isRegisterMode = false
                            email = "citizen@aira-ncr.in"
                            password = "Citizen@123"
                            sessionViewModel.login(email, password, onAuthenticated)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Citizen Demo")
                    }
                    OutlinedButton(
                        onClick = {
                            isRegisterMode = false
                            email = "authority@aira-ncr.in"
                            password = "Authority@123"
                            sessionViewModel.login(email, password, onAuthenticated)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Authority Demo")
                    }
                }
            }

            TextButton(onClick = onContinueGuest, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Explore Live Monitoring Without Signing In")
            }
        }
    }
}
