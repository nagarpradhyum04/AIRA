package com.aira.delhi.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aira.delhi.ui.screens.*
import com.aira.delhi.ui.viewmodel.*

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AiraAppRoot(
    sessionVm: SessionViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val dashboardVm: DashboardMonitoringViewModel = hiltViewModel()
    val insightsVm: InsightsViewModel = hiltViewModel()
    val careVm: CareAndAlertsViewModel = hiltViewModel()
    val reportVm: ReportsAndAuthorityViewModel = hiltViewModel()

    val selectedStationId by dashboardVm.selectedStationId.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val bottomTabs = remember {
        listOf(
            BottomTab("dashboard", "Home", Icons.Outlined.Home),
            BottomTab("monitoring", "Live", Icons.Outlined.Sensors),
            BottomTab("map", "Map", Icons.Outlined.Map),
            BottomTab("prediction", "AI Forecast", Icons.Outlined.AutoGraph),
            BottomTab("report", "Report", Icons.Outlined.ReportProblem),
        )
    }
    val bottomRoutes = remember { bottomTabs.map { it.route }.toSet() }
    val showBottomBar = currentDestination?.route in bottomRoutes

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("splash") {
                SplashScreen(
                    onFinished = {
                        val dest = when {
                            !sessionVm.tokenManager.isOnboardingDone() -> "onboarding"
                            sessionVm.tokenManager.isLoggedIn() -> "dashboard"
                            else -> "auth"
                        }
                        navController.navigate(dest) {
                            popUpTo("splash") { inclusive = true }
                        }
                    },
                )
            }

            composable("onboarding") {
                OnboardingScreen(
                    onComplete = {
                        sessionVm.tokenManager.setOnboardingDone(true)
                        val next = if (sessionVm.tokenManager.isLoggedIn()) "dashboard" else "auth"
                        navController.navigate(next) {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    },
                )
            }

            composable("auth") {
                AuthScreen(
                    sessionViewModel = sessionVm,
                    onAuthenticated = {
                        dashboardVm.refreshAll()
                        navController.navigate("dashboard") {
                            popUpTo("auth") { inclusive = true }
                        }
                    },
                    onContinueGuest = {
                        dashboardVm.refreshAll()
                        navController.navigate("dashboard") {
                            popUpTo("auth") { inclusive = true }
                        }
                    },
                )
            }

            composable("dashboard") {
                LaunchedEffect(Unit) {
                    dashboardVm.loadDashboardIfNeeded()
                    dashboardVm.loadStationsIfNeeded()
                }
                DashboardScreen(
                    viewModel = dashboardVm,
                    sessionViewModel = sessionVm,
                    onNavigate = { route ->
                        if (route in bottomRoutes) navigateTopTab(route)
                        else navController.navigate(route)
                    },
                )
            }

            composable("monitoring") {
                LaunchedEffect(Unit) { dashboardVm.loadStationsIfNeeded() }
                MonitoringScreen(
                    viewModel = dashboardVm,
                    onSelectStationForPrediction = { stId ->
                        dashboardVm.selectStation(stId)
                        navigateTopTab("prediction")
                    },
                    onSelectStationForSources = { stId ->
                        dashboardVm.selectStation(stId)
                        navController.navigate("sources")
                    },
                )
            }

            composable("map") {
                LaunchedEffect(Unit) { dashboardVm.loadStationsIfNeeded() }
                PollutionMapScreen(
                    viewModel = dashboardVm,
                    onOpenForecast = { stId ->
                        dashboardVm.selectStation(stId)
                        navigateTopTab("prediction")
                    },
                )
            }

            composable("prediction") {
                PredictionScreen(
                    stationId = selectedStationId,
                    monitoringVm = dashboardVm,
                    insightsVm = insightsVm,
                    onBack = { navigateTopTab("dashboard") },
                )
            }

            composable("sources") {
                SourceAnalysisScreen(
                    stationId = selectedStationId,
                    monitoringVm = dashboardVm,
                    insightsVm = insightsVm,
                    onBack = { navController.popBackStack() },
                )
            }

            composable("history") {
                HistoryScreen(
                    stationId = selectedStationId,
                    monitoringVm = dashboardVm,
                    insightsVm = insightsVm,
                    onBack = { navController.popBackStack() },
                )
            }

            composable("alerts") {
                AlertsScreen(
                    careVm = careVm,
                    sessionVm = sessionVm,
                    onBack = { navController.popBackStack() },
                )
            }

            composable("recommendations") {
                RecommendationsScreen(
                    stationId = selectedStationId,
                    careVm = careVm,
                    onBack = { navController.popBackStack() },
                    onOpenHealthProfile = { navController.navigate("health_profile") },
                )
            }

            composable("health_profile") {
                HealthProfileScreen(
                    careVm = careVm,
                    sessionVm = sessionVm,
                    onBack = { navController.popBackStack() },
                    onRequireAuth = { navController.navigate("auth") },
                )
            }

            composable("report") {
                ReportScreen(
                    vm = reportVm,
                    sessionVm = sessionVm,
                    onRequireAuth = { navController.navigate("auth") },
                )
            }

            composable("authority") {
                AuthorityScreen(
                    vm = reportVm,
                    sessionVm = sessionVm,
                    onBack = { navController.popBackStack() },
                )
            }

            composable("settings") {
                SettingsScreen(
                    sessionVm = sessionVm,
                    onBack = { navController.popBackStack() },
                    onOpenAuth = { navController.navigate("auth") },
                    onOpenHealthProfile = { navController.navigate("health_profile") },
                    onOpenAlerts = { navController.navigate("alerts") },
                    onOpenAuthority = { navController.navigate("authority") },
                    onLoggedOut = {
                        navController.navigate("auth") {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }
        }
    }
}
