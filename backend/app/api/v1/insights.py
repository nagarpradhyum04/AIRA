from datetime import datetime, timedelta, timezone
from typing import List, Optional

from fastapi import APIRouter, Depends, Query, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.deps import get_optional_user
from app.api.v1.aqi import get_all_station_items
from app.core.database import get_db
from app.core.errors import AppException
from app.models.entities import (
    AqiReading,
    HealthProfile,
    SourceContribution,
    Station,
    User,
    WeatherReading,
)
from app.schemas.all import (
    HistoryPoint,
    HistoryResponse,
    PredictionPoint,
    PredictionResponse,
    SourceAnalysisResponse,
    SourceShareItem,
)
from app.services.aqi_calculator import classify_aqi
from app.services.ingestion import fetch_fire_hotspots
from app.services.ml_service import generate_station_predictions, get_predictor
from app.services.recommendations import build_recommendations
from app.services.source_analyzer import compute_source_contribution

router = APIRouter(tags=["Predictions, Sources, History & Recommendations"])


@router.get("/predictions/{station_id}", response_model=PredictionResponse)
def get_station_predictions(
    station_id: int,
    refresh: bool = Query(default=False),
    db: Session = Depends(get_db),
):
    station = db.get(Station, station_id)
    if station is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "STATION_NOT_FOUND", "Station not found")

    latest = db.scalar(
        select(AqiReading)
        .where(AqiReading.station_id == station.id)
        .order_by(AqiReading.measured_at.desc())
        .limit(1)
    )
    if latest is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "NO_READINGS", "No readings available for prediction")

    preds = generate_station_predictions(db, station, force_refresh=refresh)
    predictor = get_predictor()
    trained_on = getattr(predictor, "trained_on", "Unknown")
    metrics = getattr(predictor, "metrics", {})

    points: List[PredictionPoint] = []
    for p in sorted(preds, key=lambda x: x.horizon_hours):
        cat, color_hex, _adv = classify_aqi(int(round(p.predicted_aqi)))
        points.append(
            PredictionPoint(
                horizon_hours=p.horizon_hours,
                target_timestamp=p.target_timestamp,
                predicted_aqi=p.predicted_aqi,
                predicted_category=cat,
                color_hex=color_hex,
                confidence_low=p.confidence_low,
                confidence_high=p.confidence_high,
                trend=p.trend,
                actual_aqi=p.actual_aqi,
                absolute_error=p.absolute_error,
            )
        )

    first = preds[0] if preds else None
    return PredictionResponse(
        station_id=station.id,
        station_name=station.name,
        current_aqi=latest.aqi_value,
        input_timestamp=first.input_timestamp if first else latest.measured_at,
        model_name=first.model_name if first else "XGBoost Multi-Horizon Regressor",
        model_version=first.model_version if first else "1.0.0",
        last_trained_at=first.last_trained_at if first else "unknown",
        trained_on=trained_on,
        is_placeholder_baseline=first.is_placeholder_baseline if first else True,
        data_label="MODEL-PREDICTED",
        validation_metrics=metrics,
        forecasts=points,
    )


@router.get("/sources/{station_id}", response_model=SourceAnalysisResponse)
def get_source_analysis(station_id: int, db: Session = Depends(get_db)):
    station = db.get(Station, station_id)
    if station is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "STATION_NOT_FOUND", "Station not found")

    latest_aqi = db.scalar(
        select(AqiReading)
        .where(AqiReading.station_id == station.id)
        .order_by(AqiReading.measured_at.desc())
        .limit(1)
    )
    latest_wx = db.scalar(
        select(WeatherReading)
        .where(WeatherReading.station_id == station.id)
        .order_by(WeatherReading.measured_at.desc())
        .limit(1)
    )

    # Reuse recent computation (< 30 mins) if present
    now = datetime.now(timezone.utc)
    recent = db.scalar(
        select(SourceContribution)
        .where(
            SourceContribution.station_id == station.id,
            SourceContribution.computed_at >= now - timedelta(minutes=30),
        )
        .order_by(SourceContribution.computed_at.desc())
        .limit(1)
    )
    if recent is None:
        fire_data = fetch_fire_hotspots()
        fire_count = len(fire_data.get("hotspots", []))
        recent = compute_source_contribution(db, station, latest_aqi, latest_wx, fire_hotspot_count=fire_count)
        db.commit()
        db.refresh(recent)

    shares = [
        SourceShareItem(source="Vehicles", percentage=recent.vehicles_pct, data_label="ESTIMATED"),
        SourceShareItem(source="Construction & Road Dust", percentage=recent.construction_dust_pct, data_label="ESTIMATED"),
        SourceShareItem(source="Industry", percentage=recent.industry_pct, data_label="ESTIMATED"),
        SourceShareItem(source="Biomass & Stubble Burning", percentage=recent.biomass_stubble_pct, data_label="ESTIMATED"),
        SourceShareItem(source="Others", percentage=recent.others_pct, data_label="ESTIMATED"),
    ]
    return SourceAnalysisResponse(
        station_id=station.id,
        station_name=station.name,
        computed_at=recent.computed_at,
        data_label=recent.data_label,
        fire_hotspot_count=recent.fire_hotspot_count,
        methodology_note=recent.methodology_note,
        shares=shares,
    )


@router.get("/history", response_model=HistoryResponse)
def get_history(
    station_id: int = Query(...),
    range_type: str = Query(default="weekly", pattern="^(daily|weekly|monthly|custom)$"),
    comparison_station_id: Optional[int] = Query(default=None),
    start_date: Optional[str] = Query(default=None),
    end_date: Optional[str] = Query(default=None),
    db: Session = Depends(get_db),
):
    station = db.get(Station, station_id)
    if station is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "STATION_NOT_FOUND", "Station not found")

    now = datetime.now(timezone.utc)
    if range_type == "custom" and start_date and end_date:
        start_dt = datetime.fromisoformat(start_date).replace(tzinfo=timezone.utc)
        end_dt = datetime.fromisoformat(end_date).replace(hour=23, minute=59, second=59, tzinfo=timezone.utc)
    else:
        days = {"daily": 1, "weekly": 7, "monthly": 30}.get(range_type, 7)
        start_dt = now - timedelta(days=days)
        end_dt = now

    def _load_points(st_id: int) -> List[HistoryPoint]:
        rows = db.scalars(
            select(AqiReading)
            .where(
                AqiReading.station_id == st_id,
                AqiReading.measured_at >= start_dt,
                AqiReading.measured_at <= end_dt,
            )
            .order_by(AqiReading.measured_at.asc())
        ).all()
        return [
            HistoryPoint(
                measured_at=r.measured_at,
                aqi_value=r.aqi_value,
                aqi_category=r.aqi_category,
                pm25=r.pm25,
                pm10=r.pm10,
                no2=r.no2,
                so2=r.so2,
                co=r.co,
                o3=r.o3,
                data_label=r.data_label,
            )
            for r in rows
        ]

    comp_station = db.get(Station, comparison_station_id) if comparison_station_id else None
    comp_points = _load_points(comp_station.id) if comp_station else []

    return HistoryResponse(
        station_id=station.id,
        station_name=station.name,
        range_type=range_type,
        points=_load_points(station.id),
        comparison_station_id=comp_station.id if comp_station else None,
        comparison_station_name=comp_station.name if comp_station else None,
        comparison_points=comp_points,
    )


@router.get("/recommendations")
def get_recommendations(
    station_id: Optional[int] = Query(default=None),
    current_user: Optional[User] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    items = get_all_station_items(db)
    if not items:
        raise AppException(status.HTTP_503_SERVICE_UNAVAILABLE, "NO_AQI_DATA", "No AQI data available")

    primary = next((s for s in items if station_id and s.station_id == station_id), None)
    if primary is None:
        primary = next((s for s in items if s.station_code == "DL_ITO"), items[0])

    sorted_items = sorted(items, key=lambda x: x.aqi_value, reverse=True)
    worst_areas = [{"area": s.area, "city": s.city, "aqi": s.aqi_value, "category": s.aqi_category} for s in sorted_items[:3]]
    cleanest_areas = [{"area": s.area, "city": s.city, "aqi": s.aqi_value, "category": s.aqi_category} for s in reversed(sorted_items[-3:])]

    st_obj = db.get(Station, primary.station_id)
    preds = generate_station_predictions(db, st_obj) if st_obj else []
    health = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id)) if current_user else None

    result = build_recommendations(
        current_aqi=primary.aqi_value,
        dominant_pollutant=primary.dominant_pollutant,
        predictions=preds,
        worst_areas=worst_areas,
        cleanest_areas=cleanest_areas,
        health=health,
    )
    result["station_id"] = primary.station_id
    result["station_name"] = primary.station_name
    result["current_aqi"] = primary.aqi_value
    return result
