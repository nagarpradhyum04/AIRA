import math
from datetime import datetime, timezone
from typing import List, Optional

from fastapi import APIRouter, Depends, Query, status
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.api.deps import get_optional_user
from app.core.config import get_settings
from app.core.database import get_db
from app.core.errors import AppException
from app.models.entities import (
    Alert,
    AqiReading,
    HealthProfile,
    Location,
    Notification,
    Station,
    User,
    WeatherReading,
)
from app.schemas.all import DashboardResponse, LiveAqiResponse, StationAqiItem, WeatherSummary
from app.services.alert_engine import evaluate_station_alerts
from app.services.aqi_calculator import calculate_cpcb_aqi, classify_aqi
from app.services.ingestion import fetch_fire_hotspots, ingest_latest_data
from app.services.ml_service import generate_station_predictions

router = APIRouter(tags=["Stations & Live AQI"])


def _haversine_km(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    r = 6371.0
    d_lat = math.radians(lat2 - lat1)
    d_lon = math.radians(lon2 - lon1)
    a = (
        math.sin(d_lat / 2) ** 2
        + math.cos(math.radians(lat1)) * math.cos(math.radians(lat2)) * math.sin(d_lon / 2) ** 2
    )
    return 2 * r * math.asin(math.sqrt(a))


def build_station_aqi_item(db: Session, station: Station) -> Optional[StationAqiItem]:
    reading = db.scalar(
        select(AqiReading)
        .where(AqiReading.station_id == station.id)
        .order_by(AqiReading.measured_at.desc())
        .limit(1)
    )
    if reading is None:
        return None

    loc = db.get(Location, station.location_id)
    wx = db.scalar(
        select(WeatherReading)
        .where(WeatherReading.station_id == station.id)
        .order_by(WeatherReading.measured_at.desc())
        .limit(1)
    )

    measured_at = reading.measured_at
    if measured_at.tzinfo is None:
        measured_at = measured_at.replace(tzinfo=timezone.utc)
    now = datetime.now(timezone.utc)
    age_minutes = max(0, int((now - measured_at).total_seconds() // 60))
    settings = get_settings()

    calc = calculate_cpcb_aqi(
        pm25=reading.pm25,
        pm10=reading.pm10,
        no2=reading.no2,
        so2=reading.so2,
        co_mg_m3=reading.co,
        o3=reading.o3,
    )
    category, color_hex, advisory = classify_aqi(reading.aqi_value)

    weather_summary = None
    if wx is not None:
        weather_summary = WeatherSummary(
            temperature_c=wx.temperature_c,
            humidity_pct=wx.humidity_pct,
            wind_speed_kmh=wx.wind_speed_kmh,
            wind_direction_deg=wx.wind_direction_deg,
            pressure_hpa=wx.pressure_hpa,
            measured_at=wx.measured_at,
            data_label=wx.data_label,
        )

    return StationAqiItem(
        station_id=station.id,
        station_code=station.station_code,
        station_name=station.name,
        area=loc.name if loc else station.name,
        city=loc.city if loc else "Delhi-NCR",
        zone=loc.zone if loc else "NCR",
        latitude=station.latitude,
        longitude=station.longitude,
        agency=station.agency,
        aqi_value=reading.aqi_value,
        aqi_category=category,
        color_hex=color_hex,
        health_advisory=advisory,
        dominant_pollutant=reading.dominant_pollutant,
        pm25=reading.pm25,
        pm10=reading.pm10,
        no2=reading.no2,
        so2=reading.so2,
        co=reading.co,
        o3=reading.o3,
        sub_indices=calc.sub_indices,
        is_cpcb_valid=reading.is_cpcb_valid,
        measured_at=measured_at,
        data_age_minutes=age_minutes,
        is_stale=age_minutes > settings.stale_after_minutes,
        data_label=reading.data_label,
        source_name=reading.source_name,
        is_demo=reading.is_demo,
        weather=weather_summary,
    )


def get_all_station_items(db: Session, search: Optional[str] = None, city: Optional[str] = None) -> List[StationAqiItem]:
    stations = db.scalars(select(Station).where(Station.is_active.is_(True)).order_by(Station.name)).all()
    items: List[StationAqiItem] = []
    for st in stations:
        item = build_station_aqi_item(db, st)
        if item is None:
            continue
        if city and item.city.lower() != city.strip().lower():
            continue
        if search:
            q = search.strip().lower()
            if q not in item.station_name.lower() and q not in item.area.lower() and q not in item.city.lower():
                continue
        items.append(item)
    return items


@router.get("/stations", response_model=List[StationAqiItem])
def list_stations(
    search: Optional[str] = Query(default=None),
    city: Optional[str] = Query(default=None),
    db: Session = Depends(get_db),
):
    return get_all_station_items(db, search=search, city=city)


@router.get("/aqi/live", response_model=LiveAqiResponse)
def get_live_aqi(
    search: Optional[str] = Query(default=None),
    city: Optional[str] = Query(default=None),
    db: Session = Depends(get_db),
):
    items = get_all_station_items(db, search=search, city=city)
    return LiveAqiResponse(generated_at=datetime.now(timezone.utc), station_count=len(items), stations=items)


@router.get("/aqi/stations/{station_id}", response_model=StationAqiItem)
def get_station_aqi(station_id: int, db: Session = Depends(get_db)):
    st = db.get(Station, station_id)
    if st is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "STATION_NOT_FOUND", "Monitoring station not found")
    item = build_station_aqi_item(db, st)
    if item is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "NO_READINGS", "No readings recorded for this station")
    return item


@router.get("/aqi/dashboard", response_model=DashboardResponse)
def get_dashboard(
    lat: Optional[float] = Query(default=None),
    lon: Optional[float] = Query(default=None),
    station_id: Optional[int] = Query(default=None),
    current_user: Optional[User] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    items = get_all_station_items(db)
    if not items:
        raise AppException(status.HTTP_503_SERVICE_UNAVAILABLE, "NO_AQI_DATA", "No AQI readings available yet")

    primary: Optional[StationAqiItem] = None
    if station_id is not None:
        primary = next((s for s in items if s.station_id == station_id), None)
    elif lat is not None and lon is not None:
        primary = min(items, key=lambda s: _haversine_km(lat, lon, s.latitude, s.longitude))
    elif current_user and current_user.preferred_location_id:
        loc = db.get(Location, current_user.preferred_location_id)
        if loc:
            primary = min(items, key=lambda s: _haversine_km(loc.latitude, loc.longitude, s.latitude, s.longitude))

    if primary is None:
        primary = next((s for s in items if s.station_code == "DL_ITO"), items[0])

    cleanest = min(items, key=lambda s: s.aqi_value)
    worst = max(items, key=lambda s: s.aqi_value)

    st_obj = db.get(Station, primary.station_id)
    preds = generate_station_predictions(db, st_obj) if st_obj else []
    fc24 = next((p for p in preds if p.horizon_hours == 24), None)

    active_alert_count = db.scalar(select(func.count(Alert.id)).where(Alert.is_active.is_(True))) or 0
    unread_notif_count = 0
    advisory = primary.health_advisory
    if current_user:
        unread_notif_count = (
            db.scalar(
                select(func.count(Notification.id)).where(
                    Notification.user_id == current_user.id,
                    Notification.is_read.is_(False),
                )
            )
            or 0
        )
        hp = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
        if hp and (hp.has_asthma or hp.has_respiratory_condition or hp.has_heart_condition):
            if primary.aqi_value > 100:
                advisory = f"Sensitive Health Advisory: Limit outdoor exertion and carry an N95 mask ({primary.aqi_category} air)."

    return DashboardResponse(
        primary_station=primary,
        cleanest_station=cleanest,
        worst_station=worst,
        active_alert_count=int(active_alert_count),
        unread_notification_count=int(unread_notif_count),
        forecast_24h_aqi=fc24.predicted_aqi if fc24 else None,
        forecast_24h_trend=fc24.trend if fc24 else None,
        personalized_advisory=advisory,
    )


@router.post("/aqi/refresh")
def trigger_refresh(db: Session = Depends(get_db)):
    summary = ingest_latest_data(db)
    stations = db.scalars(select(Station).where(Station.is_active.is_(True))).all()
    for st in stations:
        generate_station_predictions(db, st, force_refresh=True)
    new_alerts = evaluate_station_alerts(db)
    return {**summary, "new_alerts_created": len(new_alerts)}


@router.get("/aqi/fire-hotspots")
def get_fire_hotspots():
    return fetch_fire_hotspots()
