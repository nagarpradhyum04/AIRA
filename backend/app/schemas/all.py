from datetime import datetime
from typing import Any, Dict, List, Literal, Optional

from pydantic import BaseModel, EmailStr, Field


# ---------- Auth & Profile ----------
class RegisterRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=6, max_length=128)
    full_name: str = Field(min_length=2, max_length=120)
    role: Literal["citizen", "authority"] = "citizen"
    preferred_location_id: Optional[int] = None


class LoginRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1, max_length=128)


class UserProfileResponse(BaseModel):
    id: int
    email: str
    full_name: str
    role: str
    preferred_location_id: Optional[int] = None
    preferred_units: str
    theme_mode: str
    created_at: datetime


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserProfileResponse


class UpdateProfileRequest(BaseModel):
    full_name: Optional[str] = Field(default=None, min_length=2, max_length=120)
    preferred_location_id: Optional[int] = None
    preferred_units: Optional[Literal["metric", "imperial"]] = None
    theme_mode: Optional[Literal["light", "dark", "system"]] = None


class HealthProfileRequest(BaseModel):
    age_group: Literal["child", "youth", "adult", "senior"] = "adult"
    has_asthma: bool = False
    has_respiratory_condition: bool = False
    has_heart_condition: bool = False
    is_outdoor_worker: bool = False
    has_child_or_elderly_at_home: bool = False
    notes: Optional[str] = Field(default=None, max_length=500)


class HealthProfileResponse(HealthProfileRequest):
    id: int
    user_id: int
    sensitivity_level: str
    effective_aqi_threshold: int
    updated_at: datetime


# ---------- Stations & Live AQI ----------
class WeatherSummary(BaseModel):
    temperature_c: Optional[float] = None
    humidity_pct: Optional[float] = None
    wind_speed_kmh: Optional[float] = None
    wind_direction_deg: Optional[float] = None
    pressure_hpa: Optional[float] = None
    measured_at: Optional[datetime] = None
    data_label: str = "ESTIMATED"


class StationAqiItem(BaseModel):
    station_id: int
    station_code: str
    station_name: str
    area: str
    city: str
    zone: str
    latitude: float
    longitude: float
    agency: str
    aqi_value: int
    aqi_category: str
    color_hex: str
    health_advisory: str
    dominant_pollutant: str
    pm25: Optional[float] = None
    pm10: Optional[float] = None
    no2: Optional[float] = None
    so2: Optional[float] = None
    co: Optional[float] = None
    o3: Optional[float] = None
    sub_indices: Dict[str, int]
    is_cpcb_valid: bool
    measured_at: datetime
    data_age_minutes: int
    is_stale: bool
    data_label: str
    source_name: str
    is_demo: bool
    weather: Optional[WeatherSummary] = None


class LiveAqiResponse(BaseModel):
    generated_at: datetime
    station_count: int
    stations: List[StationAqiItem]


class DashboardResponse(BaseModel):
    primary_station: StationAqiItem
    cleanest_station: Optional[StationAqiItem] = None
    worst_station: Optional[StationAqiItem] = None
    active_alert_count: int
    unread_notification_count: int
    forecast_24h_aqi: Optional[float] = None
    forecast_24h_trend: Optional[str] = None
    personalized_advisory: str


# ---------- Predictions ----------
class PredictionPoint(BaseModel):
    horizon_hours: int
    target_timestamp: datetime
    predicted_aqi: float
    predicted_category: str
    color_hex: str
    confidence_low: float
    confidence_high: float
    trend: str
    actual_aqi: Optional[int] = None
    absolute_error: Optional[float] = None


class PredictionResponse(BaseModel):
    station_id: int
    station_name: str
    current_aqi: int
    input_timestamp: datetime
    model_name: str
    model_version: str
    last_trained_at: str
    trained_on: str
    is_placeholder_baseline: bool
    data_label: str = "MODEL-PREDICTED"
    validation_metrics: Dict[str, Any] = {}
    forecasts: List[PredictionPoint]


# ---------- Source Analysis ----------
class SourceShareItem(BaseModel):
    source: str
    percentage: float
    data_label: str = "ESTIMATED"


class SourceAnalysisResponse(BaseModel):
    station_id: int
    station_name: str
    computed_at: datetime
    data_label: str = "ESTIMATED"
    fire_hotspot_count: int
    methodology_note: str
    shares: List[SourceShareItem]


# ---------- Alerts & Notifications ----------
class AlertItem(BaseModel):
    id: int
    station_id: Optional[int] = None
    station_name: Optional[str] = None
    alert_type: str
    severity: str
    title: str
    message: str
    precaution_text: str
    aqi_value: Optional[int] = None
    data_label: str
    is_active: bool
    created_at: datetime


class AlertSettingsRequest(BaseModel):
    aqi_threshold: int = Field(ge=50, le=500)
    enable_forecast_warnings: bool = True
    enable_location_alerts: bool = True
    enable_local_notifications: bool = True
    enable_push_notifications: bool = False


class AlertSettingsResponse(AlertSettingsRequest):
    effective_threshold: int
    updated_at: datetime


class NotificationItem(BaseModel):
    id: int
    alert_id: Optional[int] = None
    title: str
    body: str
    is_read: bool
    created_at: datetime


class DeviceTokenRequest(BaseModel):
    token: str = Field(min_length=8, max_length=255)
    platform: Literal["android", "ios", "web"] = "android"


# ---------- Reports ----------
class ReportStatusHistoryItem(BaseModel):
    status: str
    remark: Optional[str] = None
    changed_at: datetime


class ReportItem(BaseModel):
    id: int
    user_id: int
    reporter_name: str
    location_id: Optional[int] = None
    category: str
    description: str
    latitude: float
    longitude: float
    address_text: Optional[str] = None
    status: str
    image_urls: List[str]
    status_history: List[ReportStatusHistoryItem]
    created_at: datetime
    updated_at: datetime


class UpdateReportStatusRequest(BaseModel):
    status: Literal["Submitted", "Under review", "Resolved"]
    remark: Optional[str] = Field(default=None, max_length=400)


# ---------- History ----------
class HistoryPoint(BaseModel):
    measured_at: datetime
    aqi_value: int
    aqi_category: str
    pm25: Optional[float] = None
    pm10: Optional[float] = None
    no2: Optional[float] = None
    so2: Optional[float] = None
    co: Optional[float] = None
    o3: Optional[float] = None
    data_label: str


class HistoryResponse(BaseModel):
    station_id: int
    station_name: str
    range_type: str
    points: List[HistoryPoint]
    comparison_station_id: Optional[int] = None
    comparison_station_name: Optional[str] = None
    comparison_points: List[HistoryPoint] = []


# ---------- Authority / What-If ----------
class WhatIfRequest(BaseModel):
    station_id: int
    vehicle_reduction_pct: float = Field(default=0.0, ge=0.0, le=100.0)
    construction_dust_reduction_pct: float = Field(default=0.0, ge=0.0, le=100.0)
    industry_reduction_pct: float = Field(default=0.0, ge=0.0, le=100.0)
    biomass_reduction_pct: float = Field(default=0.0, ge=0.0, le=100.0)
