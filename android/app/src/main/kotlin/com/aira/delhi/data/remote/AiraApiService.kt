package com.aira.delhi.data.remote

import com.aira.delhi.data.remote.dto.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface AiraApiService {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @POST("auth/logout")
    suspend fun logout(): Response<Unit>

    @GET("locations")
    suspend fun getLocations(): List<LocationDto>

    @GET("profile")
    suspend fun getProfile(): UserProfileDto

    @PUT("profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequestDto): UserProfileDto

    @GET("profile/health")
    suspend fun getHealthProfile(): HealthProfileDto

    @PUT("profile/health")
    suspend fun upsertHealthProfile(@Body request: HealthProfileRequestDto): HealthProfileDto

    @DELETE("profile/health")
    suspend fun deleteHealthProfile(): Response<Unit>

    @GET("aqi/live")
    suspend fun getLiveAqi(
        @Query("search") search: String? = null,
        @Query("city") city: String? = null,
    ): LiveAqiResponseDto

    @GET("aqi/dashboard")
    suspend fun getDashboard(
        @Query("station_id") stationId: Int? = null,
        @Query("lat") lat: Double? = null,
        @Query("lon") lon: Double? = null,
    ): DashboardResponseDto

    @GET("aqi/stations/{stationId}")
    suspend fun getStationDetail(@Path("stationId") stationId: Int): StationAqiDto

    @POST("aqi/refresh")
    suspend fun refreshAqi(): Map<String, Int>

    @GET("aqi/fire-hotspots")
    suspend fun getFireHotspots(): FireHotspotsResponseDto

    @GET("predictions/{stationId}")
    suspend fun getPredictions(
        @Path("stationId") stationId: Int,
        @Query("refresh") refresh: Boolean = false,
    ): PredictionResponseDto

    @GET("sources/{stationId}")
    suspend fun getSources(@Path("stationId") stationId: Int): SourceAnalysisResponseDto

    @GET("history")
    suspend fun getHistory(
        @Query("station_id") stationId: Int,
        @Query("range_type") rangeType: String,
        @Query("comparison_station_id") comparisonStationId: Int? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null,
    ): HistoryResponseDto

    @GET("alerts")
    suspend fun getAlerts(@Query("active_only") activeOnly: Boolean = false): List<AlertItemDto>

    @GET("alerts/settings")
    suspend fun getAlertSettings(): AlertSettingsDto

    @PUT("alerts/settings")
    suspend fun updateAlertSettings(@Body request: AlertSettingsRequestDto): AlertSettingsDto

    @GET("recommendations")
    suspend fun getRecommendations(@Query("station_id") stationId: Int? = null): RecommendationsResponseDto

    @Multipart
    @POST("reports")
    suspend fun createReport(
        @Part("category") category: RequestBody,
        @Part("description") description: RequestBody,
        @Part("latitude") latitude: RequestBody,
        @Part("longitude") longitude: RequestBody,
        @Part("address_text") addressText: RequestBody?,
        @Part image: MultipartBody.Part?,
    ): ReportItemDto

    @GET("reports")
    suspend fun getReports(@Query("scope") scope: String = "mine"): List<ReportItemDto>

    @PATCH("reports/{reportId}/status")
    suspend fun updateReportStatus(
        @Path("reportId") reportId: Int,
        @Body request: UpdateReportStatusRequestDto,
    ): ReportItemDto

    @GET("authority/hotspots")
    suspend fun getAuthorityHotspots(): AuthorityHotspotsResponseDto

    @POST("authority/what-if")
    suspend fun simulateWhatIf(@Body request: WhatIfRequestDto): WhatIfResponseDto
}
