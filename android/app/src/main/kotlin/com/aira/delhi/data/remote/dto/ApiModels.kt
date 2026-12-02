package com.aira.delhi.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ErrorBodyDto(
    val error: ErrorDetailDto? = null,
)

@Serializable
data class ErrorDetailDto(
    val code: String = "UNKNOWN",
    val message: String = "Unexpected error",
)

@Serializable
data class RegisterRequestDto(
    val email: String,
    val password: String,
    @SerialName("full_name") val fullName: String,
    val role: String = "citizen",
    @SerialName("preferred_location_id") val preferredLocationId: Int? = null,
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class UserProfileDto(
    val id: Int,
    val email: String,
    @SerialName("full_name") val fullName: String,
    val role: String,
    @SerialName("preferred_location_id") val preferredLocationId: Int? = null,
    @SerialName("preferred_units") val preferredUnits: String = "metric",
    @SerialName("theme_mode") val themeMode: String = "light",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class AuthResponseDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    val user: UserProfileDto,
)

@Serializable
data class UpdateProfileRequestDto(
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("preferred_location_id") val preferredLocationId: Int? = null,
    @SerialName("preferred_units") val preferredUnits: String? = null,
    @SerialName("theme_mode") val themeMode: String? = null,
)

@Serializable
data class LocationDto(
    val id: Int,
    val name: String,
    val city: String,
    val zone: String,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class HealthProfileDto(
    val id: Int = 0,
    @SerialName("user_id") val userId: Int = 0,
    @SerialName("age_group") val ageGroup: String = "adult",
    @SerialName("has_asthma") val hasAsthma: Boolean = false,
    @SerialName("has_respiratory_condition") val hasRespiratoryCondition: Boolean = false,
    @SerialName("has_heart_condition") val hasHeartCondition: Boolean = false,
    @SerialName("is_outdoor_worker") val isOutdoorWorker: Boolean = false,
    @SerialName("has_child_or_elderly_at_home") val hasChildOrElderlyAtHome: Boolean = false,
    @SerialName("sensitivity_level") val sensitivityLevel: String = "standard",
    @SerialName("effective_aqi_threshold") val effectiveAqiThreshold: Int = 200,
    val notes: String? = null,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class HealthProfileRequestDto(
    @SerialName("age_group") val ageGroup: String,
    @SerialName("has_asthma") val hasAsthma: Boolean,
    @SerialName("has_respiratory_condition") val hasRespiratoryCondition: Boolean,
    @SerialName("has_heart_condition") val hasHeartCondition: Boolean,
    @SerialName("is_outdoor_worker") val isOutdoorWorker: Boolean,
    @SerialName("has_child_or_elderly_at_home") val hasChildOrElderlyAtHome: Boolean,
    val notes: String? = null,
)

@Serializable
data class WeatherSummaryDto(
    @SerialName("temperature_c") val temperatureC: Double? = null,
    @SerialName("humidity_pct") val humidityPct: Double? = null,
    @SerialName("wind_speed_kmh") val windSpeedKmh: Double? = null,
    @SerialName("wind_direction_deg") val windDirectionDeg: Double? = null,
    @SerialName("pressure_hpa") val pressureHpa: Double? = null,
    @SerialName("measured_at") val measuredAt: String? = null,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
)

@Serializable
data class StationAqiDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_code") val stationCode: String,
    @SerialName("station_name") val stationName: String,
    val area: String,
    val city: String,
    val zone: String,
    val latitude: Double,
    val longitude: Double,
    val agency: String,
    @SerialName("aqi_value") val aqiValue: Int,
    @SerialName("aqi_category") val aqiCategory: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("health_advisory") val healthAdvisory: String,
    @SerialName("dominant_pollutant") val dominantPollutant: String,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val no2: Double? = null,
    val so2: Double? = null,
    val co: Double? = null,
    val o3: Double? = null,
    @SerialName("sub_indices") val subIndices: Map<String, Int> = emptyMap(),
    @SerialName("is_cpcb_valid") val isCpcbValid: Boolean = true,
    @SerialName("measured_at") val measuredAt: String,
    @SerialName("data_age_minutes") val dataAgeMinutes: Int = 0,
    @SerialName("is_stale") val isStale: Boolean = false,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
    @SerialName("source_name") val sourceName: String = "",
    @SerialName("is_demo") val isDemo: Boolean = false,
    val weather: WeatherSummaryDto? = null,
)

@Serializable
data class LiveAqiResponseDto(
    @SerialName("generated_at") val generatedAt: String,
    @SerialName("station_count") val stationCount: Int,
    val stations: List<StationAqiDto>,
)

@Serializable
data class DashboardResponseDto(
    @SerialName("primary_station") val primaryStation: StationAqiDto,
    @SerialName("cleanest_station") val cleanestStation: StationAqiDto? = null,
    @SerialName("worst_station") val worstStation: StationAqiDto? = null,
    @SerialName("active_alert_count") val activeAlertCount: Int = 0,
    @SerialName("unread_notification_count") val unreadNotificationCount: Int = 0,
    @SerialName("forecast_24h_aqi") val forecast24hAqi: Double? = null,
    @SerialName("forecast_24h_trend") val forecast24hTrend: String? = null,
    @SerialName("personalized_advisory") val personalizedAdvisory: String = "",
)

@Serializable
data class FireHotspotDto(
    val latitude: Double,
    val longitude: Double,
    @SerialName("frp_mw") val frpMw: Double = 0.0,
    @SerialName("acq_date") val acqDate: String = "",
    @SerialName("data_label") val dataLabel: String = "MEASURED",
)

@Serializable
data class FireHotspotsResponseDto(
    val status: String,
    @SerialName("data_label") val dataLabel: String,
    val note: String,
    val hotspots: List<FireHotspotDto> = emptyList(),
)

@Serializable
data class PredictionPointDto(
    @SerialName("horizon_hours") val horizonHours: Int,
    @SerialName("target_timestamp") val targetTimestamp: String,
    @SerialName("predicted_aqi") val predictedAqi: Double,
    @SerialName("predicted_category") val predictedCategory: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("confidence_low") val confidenceLow: Double,
    @SerialName("confidence_high") val confidenceHigh: Double,
    val trend: String,
    @SerialName("actual_aqi") val actualAqi: Int? = null,
    @SerialName("absolute_error") val absoluteError: Double? = null,
)

@Serializable
data class HorizonMetricDto(
    val mae: Double = 0.0,
    val rmse: Double = 0.0,
)

@Serializable
data class PredictionResponseDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_name") val stationName: String,
    @SerialName("current_aqi") val currentAqi: Int,
    @SerialName("input_timestamp") val inputTimestamp: String,
    @SerialName("model_name") val modelName: String,
    @SerialName("model_version") val modelVersion: String,
    @SerialName("last_trained_at") val lastTrainedAt: String,
    @SerialName("trained_on") val trainedOn: String = "",
    @SerialName("is_placeholder_baseline") val isPlaceholderBaseline: Boolean = false,
    @SerialName("data_label") val dataLabel: String = "MODEL-PREDICTED",
    @SerialName("validation_metrics") val validationMetrics: Map<String, HorizonMetricDto> = emptyMap(),
    val forecasts: List<PredictionPointDto> = emptyList(),
)

@Serializable
data class SourceShareItemDto(
    val source: String,
    val percentage: Double,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
)

@Serializable
data class SourceAnalysisResponseDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_name") val stationName: String,
    @SerialName("computed_at") val computedAt: String,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
    @SerialName("fire_hotspot_count") val fireHotspotCount: Int = 0,
    @SerialName("methodology_note") val methodologyNote: String,
    val shares: List<SourceShareItemDto>,
)

@Serializable
data class AlertItemDto(
    val id: Int,
    @SerialName("station_id") val stationId: Int? = null,
    @SerialName("station_name") val stationName: String? = null,
    @SerialName("alert_type") val alertType: String,
    val severity: String,
    val title: String,
    val message: String,
    @SerialName("precaution_text") val precautionText: String,
    @SerialName("aqi_value") val aqiValue: Int? = null,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class AlertSettingsDto(
    @SerialName("aqi_threshold") val aqiThreshold: Int = 200,
    @SerialName("enable_forecast_warnings") val enableForecastWarnings: Boolean = true,
    @SerialName("enable_location_alerts") val enableLocationAlerts: Boolean = true,
    @SerialName("enable_local_notifications") val enableLocalNotifications: Boolean = true,
    @SerialName("enable_push_notifications") val enablePushNotifications: Boolean = false,
    @SerialName("effective_threshold") val effectiveThreshold: Int = 200,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class AlertSettingsRequestDto(
    @SerialName("aqi_threshold") val aqiThreshold: Int,
    @SerialName("enable_forecast_warnings") val enableForecastWarnings: Boolean,
    @SerialName("enable_location_alerts") val enableLocationAlerts: Boolean,
    @SerialName("enable_local_notifications") val enableLocalNotifications: Boolean,
    @SerialName("enable_push_notifications") val enablePushNotifications: Boolean,
)

@Serializable
data class AreaBriefDto(
    val area: String,
    val city: String,
    val aqi: Int,
    val category: String,
)

@Serializable
data class RecommendationsResponseDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_name") val stationName: String,
    @SerialName("current_aqi") val currentAqi: Int,
    @SerialName("personalized_for_health_profile") val personalizedForHealthProfile: Boolean,
    @SerialName("vulnerability_factors") val vulnerabilityFactors: List<String> = emptyList(),
    @SerialName("risk_tier") val riskTier: String,
    @SerialName("mask_guidance") val maskGuidance: String,
    @SerialName("indoor_air_guidance") val indoorAirGuidance: String,
    @SerialName("best_time_window") val bestTimeWindow: String,
    @SerialName("commute_suggestions") val commuteSuggestions: List<String> = emptyList(),
    @SerialName("areas_to_avoid") val areasToAvoid: List<AreaBriefDto> = emptyList(),
    @SerialName("cleaner_areas") val cleanerAreas: List<AreaBriefDto> = emptyList(),
    @SerialName("personal_emission_tips") val personalEmissionTips: List<String> = emptyList(),
    @SerialName("awareness_notes") val awarenessNotes: List<String> = emptyList(),
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
)

@Serializable
data class ReportStatusHistoryDto(
    val status: String,
    val remark: String? = null,
    @SerialName("changed_at") val changedAt: String,
)

@Serializable
data class ReportItemDto(
    val id: Int,
    @SerialName("user_id") val userId: Int,
    @SerialName("reporter_name") val reporterName: String,
    @SerialName("location_id") val locationId: Int? = null,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("address_text") val addressText: String? = null,
    val status: String,
    @SerialName("image_urls") val imageUrls: List<String> = emptyList(),
    @SerialName("status_history") val statusHistory: List<ReportStatusHistoryDto> = emptyList(),
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class UpdateReportStatusRequestDto(
    val status: String,
    val remark: String? = null,
)

@Serializable
data class HistoryPointDto(
    @SerialName("measured_at") val measuredAt: String,
    @SerialName("aqi_value") val aqiValue: Int,
    @SerialName("aqi_category") val aqiCategory: String,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val no2: Double? = null,
    val so2: Double? = null,
    val co: Double? = null,
    val o3: Double? = null,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
)

@Serializable
data class HistoryResponseDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_name") val stationName: String,
    @SerialName("range_type") val rangeType: String,
    val points: List<HistoryPointDto> = emptyList(),
    @SerialName("comparison_station_id") val comparisonStationId: Int? = null,
    @SerialName("comparison_station_name") val comparisonStationName: String? = null,
    @SerialName("comparison_points") val comparisonPoints: List<HistoryPointDto> = emptyList(),
)

@Serializable
data class RankedHotspotDto(
    val rank: Int,
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_code") val stationCode: String,
    @SerialName("station_name") val stationName: String,
    val area: String,
    val city: String,
    @SerialName("aqi_value") val aqiValue: Int,
    @SerialName("aqi_category") val aqiCategory: String,
    @SerialName("dominant_pollutant") val dominantPollutant: String,
    @SerialName("top_estimated_source") val topEstimatedSource: String,
    @SerialName("top_source_pct") val topSourcePct: Double,
    @SerialName("source_shares") val sourceShares: Map<String, Double> = emptyMap(),
    @SerialName("citizen_report_count") val citizenReportCount: Int,
    @SerialName("data_label") val dataLabel: String,
    @SerialName("source_data_label") val sourceDataLabel: String = "ESTIMATED",
)

@Serializable
data class AuthorityHotspotsResponseDto(
    @SerialName("ranked_hotspots") val rankedHotspots: List<RankedHotspotDto>,
    @SerialName("recent_reports") val recentReports: List<ReportItemDto>,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
)

@Serializable
data class WhatIfRequestDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("vehicle_reduction_pct") val vehicleReductionPct: Double,
    @SerialName("construction_dust_reduction_pct") val constructionDustReductionPct: Double,
    @SerialName("industry_reduction_pct") val industryReductionPct: Double,
    @SerialName("biomass_reduction_pct") val biomassReductionPct: Double,
)

@Serializable
data class WhatIfResponseDto(
    @SerialName("station_id") val stationId: Int,
    @SerialName("station_name") val stationName: String,
    @SerialName("baseline_aqi") val baselineAqi: Int,
    @SerialName("baseline_category") val baselineCategory: String,
    @SerialName("estimated_projected_aqi") val estimatedProjectedAqi: Double,
    @SerialName("estimated_projected_category") val estimatedProjectedCategory: String,
    @SerialName("estimated_color_hex") val estimatedColorHex: String,
    @SerialName("estimated_aqi_reduction") val estimatedAqiReduction: Double,
    @SerialName("estimated_reduction_pct") val estimatedReductionPct: Double,
    @SerialName("data_label") val dataLabel: String = "ESTIMATED",
    val disclaimer: String,
)
