"""ML prediction service connecting backend DB time-series to /ml XGBoost predictor."""

import sys
from datetime import datetime, timedelta, timezone
from functools import lru_cache
from pathlib import Path
from typing import List

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.models.entities import AqiReading, Prediction, Station, WeatherReading
from app.services.aqi_calculator import classify_aqi

ROOT_DIR = Path(__file__).resolve().parents[3]
if str(ROOT_DIR) not in sys.path:
    sys.path.insert(0, str(ROOT_DIR))

from ml.features import build_feature_dict
from ml.predictor import ForecastBundle, PredictorInterface, load_predictor


@lru_cache
def get_predictor() -> PredictorInterface:
    settings = get_settings()
    return load_predictor(settings.model_artifact_path)


def _compute_trend(current_aqi: float, predicted_aqi: float) -> str:
    delta = predicted_aqi - current_aqi
    if delta >= 15.0:
        return "Worsening"
    if delta <= -15.0:
        return "Improving"
    return "Stable"


def generate_station_predictions(db: Session, station: Station, force_refresh: bool = False) -> List[Prediction]:
    """Build exact feature vector from DB readings, run XGBoost model, and persist 24h/48h/72h forecasts."""
    now = datetime.now(timezone.utc)
    if not force_refresh:
        recent_preds = db.scalars(
            select(Prediction)
            .where(
                Prediction.station_id == station.id,
                Prediction.created_at >= now - timedelta(minutes=30),
            )
            .order_by(Prediction.horizon_hours.asc())
        ).all()
        if len(recent_preds) == 3:
            return list(recent_preds)

    readings = db.scalars(
        select(AqiReading)
        .where(AqiReading.station_id == station.id)
        .order_by(AqiReading.measured_at.desc())
        .limit(30)
    ).all()
    if not readings:
        return []

    latest = readings[0]
    latest_wx = db.scalar(
        select(WeatherReading)
        .where(WeatherReading.station_id == station.id)
        .order_by(WeatherReading.measured_at.desc())
        .limit(1)
    )

    def _lag_value(hours_back: int) -> float:
        target_ts = latest.measured_at - timedelta(hours=hours_back)
        best = min(readings, key=lambda r: abs((r.measured_at - target_ts).total_seconds()))
        return float(best.aqi_value)

    rolling_24h = sum(r.aqi_value for r in readings[:24]) / max(1, min(len(readings), 24))

    feature_row = build_feature_dict(
        timestamp=latest.measured_at,
        current_aqi=float(latest.aqi_value),
        pm25=float(latest.pm25 or 90.0),
        pm10=float(latest.pm10 or 180.0),
        no2=float(latest.no2 or 50.0),
        so2=float(latest.so2 or 14.0),
        co=float(latest.co or 1.5),
        o3=float(latest.o3 or 40.0),
        temperature_c=float(latest_wx.temperature_c if latest_wx and latest_wx.temperature_c is not None else 24.0),
        humidity_pct=float(latest_wx.humidity_pct if latest_wx and latest_wx.humidity_pct is not None else 58.0),
        wind_speed_kmh=float(latest_wx.wind_speed_kmh if latest_wx and latest_wx.wind_speed_kmh is not None else 7.5),
        wind_direction_deg=float(
            latest_wx.wind_direction_deg if latest_wx and latest_wx.wind_direction_deg is not None else 290.0
        ),
        pressure_hpa=float(latest_wx.pressure_hpa if latest_wx and latest_wx.pressure_hpa is not None else 1013.0),
        aqi_lag_3h=_lag_value(3),
        aqi_lag_6h=_lag_value(6),
        aqi_lag_24h=_lag_value(24),
        aqi_rolling_mean_24h=float(rolling_24h),
        latitude=station.latitude,
        longitude=station.longitude,
    )

    predictor = get_predictor()
    bundle: ForecastBundle = predictor.predict_horizons(feature_row)

    created: List[Prediction] = []
    for item in bundle.forecasts:
        cat, _color, _adv = classify_aqi(int(round(item.predicted_aqi)))
        pred_row = Prediction(
            station_id=station.id,
            input_timestamp=latest.measured_at,
            target_timestamp=latest.measured_at + timedelta(hours=item.horizon_hours),
            horizon_hours=item.horizon_hours,
            predicted_aqi=item.predicted_aqi,
            predicted_category=cat,
            confidence_low=item.confidence_low,
            confidence_high=item.confidence_high,
            trend=_compute_trend(float(latest.aqi_value), item.predicted_aqi),
            model_name=bundle.model_name,
            model_version=bundle.model_version,
            last_trained_at=bundle.last_trained_at,
            is_placeholder_baseline=bundle.is_placeholder_baseline,
            data_label="MODEL-PREDICTED",
        )
        db.add(pred_row)
        created.append(pred_row)

    db.commit()
    for p in created:
        db.refresh(p)
    return created
