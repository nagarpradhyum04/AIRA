package com.aira.delhi.data.repository

import com.aira.delhi.data.local.AiraDao
import com.aira.delhi.data.local.CachedAlertEntity
import com.aira.delhi.data.local.CachedStationEntity
import com.aira.delhi.data.local.PendingReportEntity
import com.aira.delhi.data.local.TokenManager
import com.aira.delhi.data.remote.AiraApiService
import com.aira.delhi.data.remote.dto.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class CachedResult<T>(
    val data: T,
    val isFromCache: Boolean,
    val cacheAgeMinutes: Int = 0,
)

@Singleton
class AiraRepository @Inject constructor(
    private val api: AiraApiService,
    private val dao: AiraDao,
    private val tokenManager: TokenManager,
    private val json: Json,
) {
    fun parseError(t: Throwable): String {
        if (t is HttpException) {
            val raw = t.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()) {
                try {
                    val parsed = json.decodeFromString<ErrorBodyDto>(raw)
                    if (parsed.error != null) return parsed.error.message
                } catch (_: Exception) {
                }
            }
            return "Server returned HTTP ${t.code()}"
        }
        return t.localizedMessage ?: "Network unavailable. Showing offline state if cached."
    }

    suspend fun login(email: String, password: String): AuthResponseDto {
        val resp = api.login(LoginRequestDto(email.trim(), password))
        tokenManager.saveSession(
            token = resp.accessToken,
            userId = resp.user.id,
            email = resp.user.email,
            fullName = resp.user.fullName,
            role = resp.user.role,
        )
        tokenManager.setDarkTheme(resp.user.themeMode == "dark")
        tokenManager.setUnits(resp.user.preferredUnits)
        return resp
    }

    suspend fun register(email: String, password: String, fullName: String, role: String): AuthResponseDto {
        val resp = api.register(RegisterRequestDto(email.trim(), password, fullName.trim(), role))
        tokenManager.saveSession(
            token = resp.accessToken,
            userId = resp.user.id,
            email = resp.user.email,
            fullName = resp.user.fullName,
            role = resp.user.role,
        )
        return resp
    }

    suspend fun logout() {
        runCatching { api.logout() }
        tokenManager.clearSession()
    }

    suspend fun getProfile(): UserProfileDto = api.getProfile()

    suspend fun updateProfile(req: UpdateProfileRequestDto): UserProfileDto {
        val updated = api.updateProfile(req)
        tokenManager.saveSession(
            token = tokenManager.getToken().orEmpty(),
            userId = updated.id,
            email = updated.email,
            fullName = updated.fullName,
            role = updated.role,
        )
        tokenManager.setDarkTheme(updated.themeMode == "dark")
        tokenManager.setUnits(updated.preferredUnits)
        return updated
    }

    suspend fun getLocations(): List<LocationDto> = api.getLocations()

    suspend fun getDashboard(stationId: Int? = null): CachedResult<DashboardResponseDto> {
        val resolvedStationId = stationId ?: tokenManager.getPreferredStationId()
        return try {
            val fresh = api.getDashboard(stationId = resolvedStationId)
            // Also cache station list in background if empty
            val nowMs = System.currentTimeMillis()
            dao.upsertStations(
                listOf(
                    CachedStationEntity(
                        stationId = fresh.primaryStation.stationId,
                        payloadJson = json.encodeToString(fresh.primaryStation),
                        cachedAtEpochMs = nowMs,
                    )
                )
            )
            CachedResult(fresh, isFromCache = false)
        } catch (exc: Exception) {
            val cached = dao.getAllStations()
            if (cached.isNotEmpty()) {
                val stations = cached.mapNotNull {
                    runCatching { json.decodeFromString<StationAqiDto>(it.payloadJson) }.getOrNull()
                }
                if (stations.isNotEmpty()) {
                    val primary = stations.firstOrNull { it.stationId == resolvedStationId } ?: stations.first()
                    val cleanest = stations.minByOrNull { it.aqiValue }
                    val worst = stations.maxByOrNull { it.aqiValue }
                    val ageMin = ((System.currentTimeMillis() - cached.first().cachedAtEpochMs) / 60000L).toInt()
                    return CachedResult(
                        DashboardResponseDto(
                            primaryStation = primary.copy(isStale = true),
                            cleanestStation = cleanest,
                            worstStation = worst,
                            personalizedAdvisory = "${primary.healthAdvisory} (Offline cached snapshot)",
                        ),
                        isFromCache = true,
                        cacheAgeMinutes = ageMin.coerceAtLeast(1),
                    )
                }
            }
            throw exc
        }
    }

    suspend fun getLiveStations(search: String? = null, city: String? = null): CachedResult<List<StationAqiDto>> {
        return try {
            val resp = api.getLiveAqi(search = search, city = city)
            if (search.isNullOrBlank() && city.isNullOrBlank()) {
                val now = System.currentTimeMillis()
                dao.upsertStations(
                    resp.stations.map {
                        CachedStationEntity(it.stationId, json.encodeToString(it), now)
                    }
                )
            }
            CachedResult(resp.stations, isFromCache = false)
        } catch (exc: Exception) {
            val cached = dao.getAllStations()
            if (cached.isNotEmpty()) {
                var items = cached.mapNotNull {
                    runCatching { json.decodeFromString<StationAqiDto>(it.payloadJson) }.getOrNull()
                }
                if (!city.isNullOrBlank()) {
                    items = items.filter { it.city.equals(city, ignoreCase = true) }
                }
                if (!search.isNullOrBlank()) {
                    val q = search.trim().lowercase()
                    items = items.filter {
                        it.stationName.lowercase().contains(q) ||
                            it.area.lowercase().contains(q) ||
                            it.city.lowercase().contains(q)
                    }
                }
                val ageMin = ((System.currentTimeMillis() - cached.first().cachedAtEpochMs) / 60000L).toInt()
                return CachedResult(items, isFromCache = true, cacheAgeMinutes = ageMin.coerceAtLeast(1))
            }
            throw exc
        }
    }

    suspend fun getFireHotspots(): FireHotspotsResponseDto = api.getFireHotspots()
    suspend fun getPredictions(stationId: Int, refresh: Boolean = false): PredictionResponseDto =
        api.getPredictions(stationId, refresh)

    suspend fun getSources(stationId: Int): SourceAnalysisResponseDto = api.getSources(stationId)

    suspend fun getHistory(
        stationId: Int,
        rangeType: String,
        comparisonStationId: Int? = null,
        startDate: String? = null,
        endDate: String? = null,
    ): HistoryResponseDto = api.getHistory(stationId, rangeType, comparisonStationId, startDate, endDate)

    suspend fun getAlerts(activeOnly: Boolean = false): CachedResult<List<AlertItemDto>> {
        return try {
            val fresh = api.getAlerts(activeOnly)
            val now = System.currentTimeMillis()
            dao.upsertAlerts(fresh.map { CachedAlertEntity(it.id, json.encodeToString(it), now) })
            CachedResult(fresh, isFromCache = false)
        } catch (exc: Exception) {
            val cached = dao.getAllAlerts()
            if (cached.isNotEmpty()) {
                val list = cached.mapNotNull {
                    runCatching { json.decodeFromString<AlertItemDto>(it.payloadJson) }.getOrNull()
                }
                return CachedResult(list, isFromCache = true)
            }
            throw exc
        }
    }

    suspend fun getAlertSettings(): AlertSettingsDto = api.getAlertSettings()
    suspend fun updateAlertSettings(req: AlertSettingsRequestDto): AlertSettingsDto = api.updateAlertSettings(req)

    suspend fun getHealthProfile(): HealthProfileDto? {
        return try {
            api.getHealthProfile()
        } catch (e: HttpException) {
            if (e.code() == 404) null else throw e
        }
    }

    suspend fun saveHealthProfile(req: HealthProfileRequestDto): HealthProfileDto = api.upsertHealthProfile(req)
    suspend fun deleteHealthProfile() {
        api.deleteHealthProfile()
    }

    suspend fun getRecommendations(stationId: Int? = null): RecommendationsResponseDto =
        api.getRecommendations(stationId)

    fun observePendingReports(): Flow<List<PendingReportEntity>> = dao.observePendingReports()

    suspend fun getReports(scope: String = "mine"): List<ReportItemDto> = api.getReports(scope)

    suspend fun submitReportOrQueue(
        category: String,
        description: String,
        latitude: Double,
        longitude: Double,
        addressText: String?,
        localImagePath: String?,
    ): Result<ReportItemDto> {
        return try {
            val created = uploadReportToApi(category, description, latitude, longitude, addressText, localImagePath)
            Result.success(created)
        } catch (exc: Exception) {
            dao.insertPendingReport(
                PendingReportEntity(
                    category = category,
                    description = description,
                    latitude = latitude,
                    longitude = longitude,
                    addressText = addressText,
                    localImagePath = localImagePath,
                    createdAtEpochMs = System.currentTimeMillis(),
                    lastError = parseError(exc),
                )
            )
            Result.failure(exc)
        }
    }

    suspend fun syncPendingReports(): Int {
        val pending = dao.getPendingReports()
        var synced = 0
        for (item in pending) {
            try {
                uploadReportToApi(
                    category = item.category,
                    description = item.description,
                    latitude = item.latitude,
                    longitude = item.longitude,
                    addressText = item.addressText,
                    localImagePath = item.localImagePath,
                )
                dao.deletePendingReport(item.localId)
                synced++
            } catch (exc: Exception) {
                dao.markReportRetryFailed(item.localId, parseError(exc))
            }
        }
        return synced
    }

    private suspend fun uploadReportToApi(
        category: String,
        description: String,
        latitude: Double,
        longitude: Double,
        addressText: String?,
        localImagePath: String?,
    ): ReportItemDto {
        val textType = "text/plain".toMediaTypeOrNull()
        val imgPart = localImagePath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                val reqFile = f.asRequestBody("image/jpeg".toMediaTypeOrNull())
                MultipartBody.Part.createFormData("image", f.name, reqFile)
            } else {
                null
            }
        }
        return api.createReport(
            category = category.toRequestBody(textType),
            description = description.toRequestBody(textType),
            latitude = latitude.toString().toRequestBody(textType),
            longitude = longitude.toString().toRequestBody(textType),
            addressText = addressText?.takeIf { it.isNotBlank() }?.toRequestBody(textType),
            image = imgPart,
        )
    }

    suspend fun updateReportStatus(reportId: Int, status: String, remark: String?): ReportItemDto =
        api.updateReportStatus(reportId, UpdateReportStatusRequestDto(status, remark))

    suspend fun getAuthorityHotspots(): AuthorityHotspotsResponseDto = api.getAuthorityHotspots()

    suspend fun simulateWhatIf(req: WhatIfRequestDto): WhatIfResponseDto = api.simulateWhatIf(req)
}
