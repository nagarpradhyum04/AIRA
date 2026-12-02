from datetime import datetime, timezone
from typing import List, Optional

from sqlalchemy import (
    Boolean,
    CheckConstraint,
    DateTime,
    Float,
    ForeignKey,
    Index,
    Integer,
    String,
    Text,
    UniqueConstraint,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.core.database import Base


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class User(Base):
    __tablename__ = "users"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    email: Mapped[str] = mapped_column(String(255), unique=True, nullable=False, index=True)
    password_hash: Mapped[str] = mapped_column(String(255), nullable=False)
    full_name: Mapped[str] = mapped_column(String(120), nullable=False)
    role: Mapped[str] = mapped_column(String(20), nullable=False, default="citizen")
    preferred_location_id: Mapped[Optional[int]] = mapped_column(
        ForeignKey("locations.id", ondelete="SET NULL"), nullable=True
    )
    preferred_units: Mapped[str] = mapped_column(String(16), nullable=False, default="metric")
    theme_mode: Mapped[str] = mapped_column(String(16), nullable=False, default="light")
    is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow
    )

    __table_args__ = (
        CheckConstraint("role IN ('citizen', 'authority')", name="ck_users_role"),
        CheckConstraint("theme_mode IN ('light', 'dark', 'system')", name="ck_users_theme"),
    )

    health_profile: Mapped[Optional["HealthProfile"]] = relationship(
        back_populates="user", uselist=False, cascade="all, delete-orphan"
    )
    alert_settings: Mapped[Optional["UserAlertSetting"]] = relationship(
        back_populates="user", uselist=False, cascade="all, delete-orphan"
    )
    reports: Mapped[List["PollutionReport"]] = relationship(back_populates="user")
    notifications: Mapped[List["Notification"]] = relationship(
        back_populates="user", cascade="all, delete-orphan"
    )
    device_tokens: Mapped[List["DeviceToken"]] = relationship(
        back_populates="user", cascade="all, delete-orphan"
    )


class HealthProfile(Base):
    __tablename__ = "health_profiles"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[int] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), unique=True, nullable=False
    )
    age_group: Mapped[str] = mapped_column(String(32), nullable=False, default="adult")
    has_asthma: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    has_respiratory_condition: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    has_heart_condition: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    is_outdoor_worker: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    has_child_or_elderly_at_home: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    sensitivity_level: Mapped[str] = mapped_column(String(20), nullable=False, default="standard")
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow
    )

    __table_args__ = (
        CheckConstraint(
            "age_group IN ('child', 'youth', 'adult', 'senior')",
            name="ck_health_age_group",
        ),
        CheckConstraint(
            "sensitivity_level IN ('standard', 'moderate', 'high')",
            name="ck_health_sensitivity",
        ),
    )

    user: Mapped["User"] = relationship(back_populates="health_profile")


class Location(Base):
    __tablename__ = "locations"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    name: Mapped[str] = mapped_column(String(120), nullable=False)
    city: Mapped[str] = mapped_column(String(80), nullable=False)
    zone: Mapped[str] = mapped_column(String(80), nullable=False)
    latitude: Mapped[float] = mapped_column(Float, nullable=False)
    longitude: Mapped[float] = mapped_column(Float, nullable=False)

    __table_args__ = (UniqueConstraint("name", "city", name="uq_locations_name_city"),)

    stations: Mapped[List["Station"]] = relationship(back_populates="location")


class Station(Base):
    __tablename__ = "stations"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_code: Mapped[str] = mapped_column(String(64), unique=True, nullable=False, index=True)
    name: Mapped[str] = mapped_column(String(160), nullable=False)
    location_id: Mapped[int] = mapped_column(ForeignKey("locations.id", ondelete="RESTRICT"), nullable=False)
    latitude: Mapped[float] = mapped_column(Float, nullable=False)
    longitude: Mapped[float] = mapped_column(Float, nullable=False)
    agency: Mapped[str] = mapped_column(String(64), nullable=False, default="CPCB")
    is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)

    location: Mapped["Location"] = relationship(back_populates="stations")
    aqi_readings: Mapped[List["AqiReading"]] = relationship(
        back_populates="station", cascade="all, delete-orphan"
    )
    weather_readings: Mapped[List["WeatherReading"]] = relationship(
        back_populates="station", cascade="all, delete-orphan"
    )
    predictions: Mapped[List["Prediction"]] = relationship(
        back_populates="station", cascade="all, delete-orphan"
    )
    source_contributions: Mapped[List["SourceContribution"]] = relationship(
        back_populates="station", cascade="all, delete-orphan"
    )


class AqiReading(Base):
    __tablename__ = "aqi_readings"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_id: Mapped[int] = mapped_column(ForeignKey("stations.id", ondelete="CASCADE"), nullable=False)
    measured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    ingested_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    aqi_value: Mapped[int] = mapped_column(Integer, nullable=False)
    aqi_category: Mapped[str] = mapped_column(String(32), nullable=False)
    dominant_pollutant: Mapped[str] = mapped_column(String(16), nullable=False)
    pm25: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    pm10: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    no2: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    so2: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    co: Mapped[Optional[float]] = mapped_column(Float, nullable=True)  # mg/m3 per CPCB NAQI
    o3: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    is_cpcb_valid: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    data_label: Mapped[str] = mapped_column(String(24), nullable=False, default="ESTIMATED")
    source_name: Mapped[str] = mapped_column(String(64), nullable=False, default="Open-Meteo CAMS")
    is_demo: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)

    __table_args__ = (
        CheckConstraint("aqi_value >= 0 AND aqi_value <= 1000", name="ck_aqi_range"),
        CheckConstraint("data_label IN ('MEASURED', 'MODEL-PREDICTED', 'ESTIMATED')", name="ck_aqi_label"),
        Index("ix_aqi_station_measured", "station_id", "measured_at"),
    )

    station: Mapped["Station"] = relationship(back_populates="aqi_readings")


class WeatherReading(Base):
    __tablename__ = "weather_readings"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_id: Mapped[int] = mapped_column(ForeignKey("stations.id", ondelete="CASCADE"), nullable=False)
    measured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    temperature_c: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    humidity_pct: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    wind_speed_kmh: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    wind_direction_deg: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    pressure_hpa: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    data_label: Mapped[str] = mapped_column(String(24), nullable=False, default="ESTIMATED")
    source_name: Mapped[str] = mapped_column(String(64), nullable=False, default="Open-Meteo")

    __table_args__ = (Index("ix_weather_station_measured", "station_id", "measured_at"),)

    station: Mapped["Station"] = relationship(back_populates="weather_readings")


class Prediction(Base):
    __tablename__ = "predictions"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_id: Mapped[int] = mapped_column(ForeignKey("stations.id", ondelete="CASCADE"), nullable=False)
    input_timestamp: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    target_timestamp: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    horizon_hours: Mapped[int] = mapped_column(Integer, nullable=False)
    predicted_aqi: Mapped[float] = mapped_column(Float, nullable=False)
    predicted_category: Mapped[str] = mapped_column(String(32), nullable=False)
    confidence_low: Mapped[float] = mapped_column(Float, nullable=False)
    confidence_high: Mapped[float] = mapped_column(Float, nullable=False)
    trend: Mapped[str] = mapped_column(String(24), nullable=False)
    model_name: Mapped[str] = mapped_column(String(64), nullable=False)
    model_version: Mapped[str] = mapped_column(String(32), nullable=False)
    last_trained_at: Mapped[str] = mapped_column(String(64), nullable=False)
    is_placeholder_baseline: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    data_label: Mapped[str] = mapped_column(String(24), nullable=False, default="MODEL-PREDICTED")
    actual_aqi: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    absolute_error: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)

    __table_args__ = (
        CheckConstraint("horizon_hours IN (24, 48, 72)", name="ck_pred_horizon"),
        Index("ix_pred_station_target", "station_id", "target_timestamp"),
    )

    station: Mapped["Station"] = relationship(back_populates="predictions")


class SourceContribution(Base):
    __tablename__ = "source_contributions"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_id: Mapped[int] = mapped_column(ForeignKey("stations.id", ondelete="CASCADE"), nullable=False)
    computed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    vehicles_pct: Mapped[float] = mapped_column(Float, nullable=False)
    industry_pct: Mapped[float] = mapped_column(Float, nullable=False)
    construction_dust_pct: Mapped[float] = mapped_column(Float, nullable=False)
    biomass_stubble_pct: Mapped[float] = mapped_column(Float, nullable=False)
    others_pct: Mapped[float] = mapped_column(Float, nullable=False)
    data_label: Mapped[str] = mapped_column(String(24), nullable=False, default="ESTIMATED")
    methodology_note: Mapped[str] = mapped_column(Text, nullable=False)
    fire_hotspot_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)

    __table_args__ = (Index("ix_source_station_time", "station_id", "computed_at"),)

    station: Mapped["Station"] = relationship(back_populates="source_contributions")


class Alert(Base):
    __tablename__ = "alerts"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    station_id: Mapped[Optional[int]] = mapped_column(
        ForeignKey("stations.id", ondelete="SET NULL"), nullable=True
    )
    alert_type: Mapped[str] = mapped_column(String(32), nullable=False)
    severity: Mapped[str] = mapped_column(String(24), nullable=False)
    title: Mapped[str] = mapped_column(String(160), nullable=False)
    message: Mapped[str] = mapped_column(Text, nullable=False)
    precaution_text: Mapped[str] = mapped_column(Text, nullable=False)
    aqi_value: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    data_label: Mapped[str] = mapped_column(String(24), nullable=False, default="ESTIMATED")
    is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    expires_at: Mapped[Optional[datetime]] = mapped_column(DateTime(timezone=True), nullable=True)


class UserAlertSetting(Base):
    __tablename__ = "user_alert_settings"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[int] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), unique=True, nullable=False
    )
    aqi_threshold: Mapped[int] = mapped_column(Integer, nullable=False, default=200)
    enable_forecast_warnings: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    enable_location_alerts: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    enable_local_notifications: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    enable_push_notifications: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow
    )

    __table_args__ = (CheckConstraint("aqi_threshold >= 50 AND aqi_threshold <= 500", name="ck_alert_threshold"),)

    user: Mapped["User"] = relationship(back_populates="alert_settings")


class PollutionReport(Base):
    __tablename__ = "pollution_reports"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    location_id: Mapped[Optional[int]] = mapped_column(
        ForeignKey("locations.id", ondelete="SET NULL"), nullable=True
    )
    category: Mapped[str] = mapped_column(String(48), nullable=False)
    description: Mapped[str] = mapped_column(Text, nullable=False)
    latitude: Mapped[float] = mapped_column(Float, nullable=False)
    longitude: Mapped[float] = mapped_column(Float, nullable=False)
    address_text: Mapped[Optional[str]] = mapped_column(String(255), nullable=True)
    status: Mapped[str] = mapped_column(String(24), nullable=False, default="Submitted")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow
    )

    __table_args__ = (
        CheckConstraint(
            "category IN ('waste_burning', 'industrial_smoke', 'construction_dust', 'road_dust', 'other')",
            name="ck_report_category",
        ),
        CheckConstraint(
            "status IN ('Submitted', 'Under review', 'Resolved')",
            name="ck_report_status",
        ),
    )

    user: Mapped["User"] = relationship(back_populates="reports")
    images: Mapped[List["ReportImage"]] = relationship(
        back_populates="report", cascade="all, delete-orphan"
    )
    status_history: Mapped[List["ReportStatusHistory"]] = relationship(
        back_populates="report", cascade="all, delete-orphan", order_by="ReportStatusHistory.changed_at"
    )


class ReportImage(Base):
    __tablename__ = "report_images"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    report_id: Mapped[int] = mapped_column(
        ForeignKey("pollution_reports.id", ondelete="CASCADE"), nullable=False
    )
    file_path: Mapped[str] = mapped_column(String(255), nullable=False)
    mime_type: Mapped[str] = mapped_column(String(64), nullable=False, default="image/jpeg")
    uploaded_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)

    report: Mapped["PollutionReport"] = relationship(back_populates="images")


class ReportStatusHistory(Base):
    __tablename__ = "report_status_history"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    report_id: Mapped[int] = mapped_column(
        ForeignKey("pollution_reports.id", ondelete="CASCADE"), nullable=False
    )
    status: Mapped[str] = mapped_column(String(24), nullable=False)
    remark: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    changed_by_user_id: Mapped[Optional[int]] = mapped_column(
        ForeignKey("users.id", ondelete="SET NULL"), nullable=True
    )
    changed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)

    report: Mapped["PollutionReport"] = relationship(back_populates="status_history")


class Notification(Base):
    __tablename__ = "notifications"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    alert_id: Mapped[Optional[int]] = mapped_column(
        ForeignKey("alerts.id", ondelete="SET NULL"), nullable=True
    )
    title: Mapped[str] = mapped_column(String(160), nullable=False)
    body: Mapped[str] = mapped_column(Text, nullable=False)
    is_read: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utcnow)

    user: Mapped["User"] = relationship(back_populates="notifications")


class DeviceToken(Base):
    __tablename__ = "device_tokens"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    token: Mapped[str] = mapped_column(String(255), unique=True, nullable=False)
    platform: Mapped[str] = mapped_column(String(24), nullable=False, default="android")
    is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utcnow, onupdate=utcnow
    )

    user: Mapped["User"] = relationship(back_populates="device_tokens")
