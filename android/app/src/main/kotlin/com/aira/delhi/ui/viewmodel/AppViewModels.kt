package com.aira.delhi.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.aira.delhi.data.local.PendingReportEntity
import com.aira.delhi.data.local.TokenManager
import com.aira.delhi.data.remote.dto.*
import com.aira.delhi.data.repository.AiraRepository
import com.aira.delhi.worker.ReportSyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(
        val data: T,
        val isOfflineCache: Boolean = false,
        val cacheAgeMinutes: Int = 0,
    ) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val repository: AiraRepository,
    val tokenManager: TokenManager,
) : ViewModel() {

    val isDarkTheme: StateFlow<Boolean> = tokenManager.darkThemeFlow
    val units: StateFlow<String> = tokenManager.unitsFlow

    private val _isLoggedIn = MutableStateFlow(tokenManager.isLoggedIn())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userRole = MutableStateFlow(tokenManager.getRole())
    val userRole: StateFlow<String> = _userRole.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _profileState = MutableStateFlow<UserProfileDto?>(null)
    val profileState: StateFlow<UserProfileDto?> = _profileState.asStateFlow()

    private val _locations = MutableStateFlow<List<LocationDto>>(emptyList())
    val locations: StateFlow<List<LocationDto>> = _locations.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearMessages() {
        _authError.value = null
        _statusMessage.value = null
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            runCatching { repository.login(email, password) }
                .onSuccess {
                    _isLoggedIn.value = true
                    _userRole.value = it.user.role
                    _profileState.value = it.user
                    onSuccess()
                }
                .onFailure { _authError.value = repository.parseError(it) }
            _authLoading.value = false
        }
    }

    fun register(email: String, password: String, fullName: String, role: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            runCatching { repository.register(email, password, fullName, role) }
                .onSuccess {
                    _isLoggedIn.value = true
                    _userRole.value = it.user.role
                    _profileState.value = it.user
                    onSuccess()
                }
                .onFailure { _authError.value = repository.parseError(it) }
            _authLoading.value = false
        }
    }

    fun loadProfileAndLocations() {
        viewModelScope.launch {
            runCatching { repository.getLocations() }.onSuccess { _locations.value = it }
            if (tokenManager.isLoggedIn()) {
                runCatching { repository.getProfile() }.onSuccess {
                    _profileState.value = it
                    _userRole.value = it.role
                }
            }
        }
    }

    fun updateProfile(fullName: String?, preferredLocationId: Int?, units: String?, themeMode: String?) {
        viewModelScope.launch {
            runCatching {
                repository.updateProfile(
                    UpdateProfileRequestDto(
                        fullName = fullName,
                        preferredLocationId = preferredLocationId,
                        preferredUnits = units,
                        themeMode = themeMode,
                    )
                )
            }.onSuccess {
                _profileState.value = it
                _statusMessage.value = "Profile updated"
            }.onFailure {
                _statusMessage.value = repository.parseError(it)
            }
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        tokenManager.setDarkTheme(enabled)
        if (tokenManager.isLoggedIn()) {
            updateProfile(null, null, null, if (enabled) "dark" else "light")
        }
    }

    fun changeUnits(newUnits: String) {
        tokenManager.setUnits(newUnits)
        if (tokenManager.isLoggedIn()) {
            updateProfile(null, null, newUnits, null)
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            _isLoggedIn.value = false
            _userRole.value = "citizen"
            _profileState.value = null
            onLoggedOut()
        }
    }
}

@HiltViewModel
class DashboardMonitoringViewModel @Inject constructor(
    private val repository: AiraRepository,
    private val tokenManager: TokenManager,
) : ViewModel() {

    private val _dashboardState = MutableStateFlow<UiState<DashboardResponseDto>>(UiState.Loading)
    val dashboardState: StateFlow<UiState<DashboardResponseDto>> = _dashboardState.asStateFlow()

    private val _stationsState = MutableStateFlow<UiState<List<StationAqiDto>>>(UiState.Loading)
    val stationsState: StateFlow<UiState<List<StationAqiDto>>> = _stationsState.asStateFlow()

    private val _fireHotspots = MutableStateFlow<FireHotspotsResponseDto?>(null)
    val fireHotspots: StateFlow<FireHotspotsResponseDto?> = _fireHotspots.asStateFlow()

    private val _selectedStationId = MutableStateFlow(tokenManager.getPreferredStationId() ?: 4)
    val selectedStationId: StateFlow<Int> = _selectedStationId.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun loadDashboardIfNeeded() {
        if (_dashboardState.value !is UiState.Success) {
            loadDashboard()
        }
    }

    fun loadStationsIfNeeded() {
        if (_stationsState.value !is UiState.Success) {
            loadStations()
        }
    }

    fun refreshAll() {
        loadDashboard()
        loadStations()
    }

    fun selectStation(stationId: Int) {
        _selectedStationId.value = stationId
        tokenManager.setPreferredStationId(stationId)
        loadDashboard(stationId)
    }

    fun loadDashboard(stationId: Int? = _selectedStationId.value) {
        viewModelScope.launch {
            _dashboardState.value = UiState.Loading
            runCatching { repository.getDashboard(stationId) }
                .onSuccess {
                    _selectedStationId.value = it.data.primaryStation.stationId
                    _dashboardState.value = UiState.Success(it.data, it.isFromCache, it.cacheAgeMinutes)
                }
                .onFailure { _dashboardState.value = UiState.Error(repository.parseError(it)) }
        }
    }

    fun loadStations(search: String? = null, city: String? = null) {
        viewModelScope.launch {
            if (_stationsState.value !is UiState.Success) {
                _stationsState.value = UiState.Loading
            }
            _isRefreshing.value = true
            runCatching { repository.getLiveStations(search, city) }
                .onSuccess { _stationsState.value = UiState.Success(it.data, it.isFromCache, it.cacheAgeMinutes) }
                .onFailure { _stationsState.value = UiState.Error(repository.parseError(it)) }
            _isRefreshing.value = false
        }
    }

    fun loadFireHotspots() {
        viewModelScope.launch {
            runCatching { repository.getFireHotspots() }.onSuccess { _fireHotspots.value = it }
        }
    }
}

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val repository: AiraRepository,
) : ViewModel() {

    private val _predictionState = MutableStateFlow<UiState<PredictionResponseDto>>(UiState.Loading)
    val predictionState: StateFlow<UiState<PredictionResponseDto>> = _predictionState.asStateFlow()

    private val _sourceState = MutableStateFlow<UiState<SourceAnalysisResponseDto>>(UiState.Loading)
    val sourceState: StateFlow<UiState<SourceAnalysisResponseDto>> = _sourceState.asStateFlow()

    private val _historyState = MutableStateFlow<UiState<HistoryResponseDto>>(UiState.Loading)
    val historyState: StateFlow<UiState<HistoryResponseDto>> = _historyState.asStateFlow()

    fun loadPredictions(stationId: Int, refresh: Boolean = false) {
        viewModelScope.launch {
            _predictionState.value = UiState.Loading
            runCatching { repository.getPredictions(stationId, refresh) }
                .onSuccess { _predictionState.value = UiState.Success(it) }
                .onFailure { _predictionState.value = UiState.Error(repository.parseError(it)) }
        }
    }

    fun loadSources(stationId: Int) {
        viewModelScope.launch {
            _sourceState.value = UiState.Loading
            runCatching { repository.getSources(stationId) }
                .onSuccess { _sourceState.value = UiState.Success(it) }
                .onFailure { _sourceState.value = UiState.Error(repository.parseError(it)) }
        }
    }

    fun loadHistory(
        stationId: Int,
        rangeType: String,
        comparisonStationId: Int? = null,
        startDate: String? = null,
        endDate: String? = null,
    ) {
        viewModelScope.launch {
            _historyState.value = UiState.Loading
            runCatching { repository.getHistory(stationId, rangeType, comparisonStationId, startDate, endDate) }
                .onSuccess { _historyState.value = UiState.Success(it) }
                .onFailure { _historyState.value = UiState.Error(repository.parseError(it)) }
        }
    }
}

@HiltViewModel
class CareAndAlertsViewModel @Inject constructor(
    private val repository: AiraRepository,
) : ViewModel() {

    private val _alertsState = MutableStateFlow<UiState<List<AlertItemDto>>>(UiState.Loading)
    val alertsState: StateFlow<UiState<List<AlertItemDto>>> = _alertsState.asStateFlow()

    private val _alertSettings = MutableStateFlow<AlertSettingsDto?>(null)
    val alertSettings: StateFlow<AlertSettingsDto?> = _alertSettings.asStateFlow()

    private val _healthProfile = MutableStateFlow<HealthProfileDto?>(null)
    val healthProfile: StateFlow<HealthProfileDto?> = _healthProfile.asStateFlow()

    private val _recommendationsState = MutableStateFlow<UiState<RecommendationsResponseDto>>(UiState.Loading)
    val recommendationsState: StateFlow<UiState<RecommendationsResponseDto>> = _recommendationsState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun loadAlerts() {
        viewModelScope.launch {
            _alertsState.value = UiState.Loading
            runCatching { repository.getAlerts(activeOnly = false) }
                .onSuccess { _alertsState.value = UiState.Success(it.data, it.isFromCache, it.cacheAgeMinutes) }
                .onFailure { _alertsState.value = UiState.Error(repository.parseError(it)) }
            runCatching { repository.getAlertSettings() }.onSuccess { _alertSettings.value = it }
        }
    }

    fun saveAlertSettings(req: AlertSettingsRequestDto) {
        viewModelScope.launch {
            runCatching { repository.updateAlertSettings(req) }
                .onSuccess {
                    _alertSettings.value = it
                    _actionMessage.value = "Alert threshold saved (effective: AQI ${it.effectiveThreshold})"
                }
                .onFailure { _actionMessage.value = repository.parseError(it) }
        }
    }

    fun loadHealthProfile() {
        viewModelScope.launch {
            runCatching { repository.getHealthProfile() }
                .onSuccess { _healthProfile.value = it }
                .onFailure { _actionMessage.value = repository.parseError(it) }
        }
    }

    fun saveHealthProfile(req: HealthProfileRequestDto) {
        viewModelScope.launch {
            runCatching { repository.saveHealthProfile(req) }
                .onSuccess {
                    _healthProfile.value = it
                    _actionMessage.value = "Health profile saved (${it.sensitivityLevel} sensitivity)"
                }
                .onFailure { _actionMessage.value = repository.parseError(it) }
        }
    }

    fun deleteHealthProfile() {
        viewModelScope.launch {
            runCatching { repository.deleteHealthProfile() }
                .onSuccess {
                    _healthProfile.value = null
                    _actionMessage.value = "Health profile deleted"
                }
                .onFailure { _actionMessage.value = repository.parseError(it) }
        }
    }

    fun loadRecommendations(stationId: Int? = null) {
        viewModelScope.launch {
            _recommendationsState.value = UiState.Loading
            runCatching { repository.getRecommendations(stationId) }
                .onSuccess { _recommendationsState.value = UiState.Success(it) }
                .onFailure { _recommendationsState.value = UiState.Error(repository.parseError(it)) }
        }
    }
}

@HiltViewModel
class ReportsAndAuthorityViewModel @Inject constructor(
    private val repository: AiraRepository,
    private val workManager: WorkManager,
) : ViewModel() {

    val pendingReports: StateFlow<List<PendingReportEntity>> = repository.observePendingReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _reportsState = MutableStateFlow<UiState<List<ReportItemDto>>>(UiState.Loading)
    val reportsState: StateFlow<UiState<List<ReportItemDto>>> = _reportsState.asStateFlow()

    private val _submitMessage = MutableStateFlow<String?>(null)
    val submitMessage: StateFlow<String?> = _submitMessage.asStateFlow()

    private val _authorityState = MutableStateFlow<UiState<AuthorityHotspotsResponseDto>>(UiState.Loading)
    val authorityState: StateFlow<UiState<AuthorityHotspotsResponseDto>> = _authorityState.asStateFlow()

    private val _whatIfResult = MutableStateFlow<WhatIfResponseDto?>(null)
    val whatIfResult: StateFlow<WhatIfResponseDto?> = _whatIfResult.asStateFlow()

    fun clearMessage() {
        _submitMessage.value = null
    }

    fun loadReports(scope: String = "mine") {
        viewModelScope.launch {
            _reportsState.value = UiState.Loading
            runCatching { repository.getReports(scope) }
                .onSuccess { _reportsState.value = UiState.Success(it) }
                .onFailure { _reportsState.value = UiState.Error(repository.parseError(it)) }
        }
    }

    fun submitReport(
        category: String,
        description: String,
        latitude: Double,
        longitude: Double,
        addressText: String?,
        localImagePath: String?,
    ) {
        viewModelScope.launch {
            val res = repository.submitReportOrQueue(category, description, latitude, longitude, addressText, localImagePath)
            if (res.isSuccess) {
                _submitMessage.value = "Report #${res.getOrThrow().id} submitted!"
                loadReports()
            } else {
                _submitMessage.value = "Offline/Error: saved to local queue and scheduled for auto-retry."
                val req = OneTimeWorkRequestBuilder<ReportSyncWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                workManager.enqueue(req)
            }
        }
    }

    fun retryQueuedReports() {
        viewModelScope.launch {
            val count = repository.syncPendingReports()
            _submitMessage.value = if (count > 0) "Synced $count queued report(s)!" else "Still unable to reach server."
            loadReports()
        }
    }

    fun loadAuthorityDashboard() {
        viewModelScope.launch {
            _authorityState.value = UiState.Loading
            runCatching { repository.getAuthorityHotspots() }
                .onSuccess { _authorityState.value = UiState.Success(it) }
                .onFailure { _authorityState.value = UiState.Error(repository.parseError(it)) }
        }
    }

    fun updateReportStatus(reportId: Int, status: String, remark: String?) {
        viewModelScope.launch {
            runCatching { repository.updateReportStatus(reportId, status, remark) }
                .onSuccess {
                    _submitMessage.value = "Report #$reportId marked as $status"
                    loadAuthorityDashboard()
                }
                .onFailure { _submitMessage.value = repository.parseError(it) }
        }
    }

    fun runWhatIf(req: WhatIfRequestDto) {
        viewModelScope.launch {
            runCatching { repository.simulateWhatIf(req) }
                .onSuccess { _whatIfResult.value = it }
                .onFailure { _submitMessage.value = repository.parseError(it) }
        }
    }
}
