"""Shared feature engineering contract for training and serving Delhi-NCR AQI predictions."""

import math
from datetime import datetime, timezone
from typing import Dict, List

FEATURE_COLUMNS: List[str] = [
    "current_aqi",
    "pm25",
    "pm10",
    "no2",
    "so2",
    "co",
    "o3",
    "temperature_c",
    "humidity_pct",
    "wind_speed_kmh",
    "wind_dir_sin",
    "wind_dir_cos",
    "pressure_hpa",
    "aqi_lag_3h",
    "aqi_lag_6h",
    "aqi_lag_24h",
    "aqi_rolling_mean_24h",
    "pm25_pm10_ratio",
    "hour_sin",
    "hour_cos",
    "month_sin",
    "month_cos",
    "latitude",
    "longitude",
]


def build_feature_dict(
    *,
    timestamp: datetime,
    current_aqi: float,
    pm25: float,
    pm10: float,
    no2: float,
    so2: float,
    co: float,
    o3: float,
    temperature_c: float,
    humidity_pct: float,
    wind_speed_kmh: float,
    wind_direction_deg: float,
    pressure_hpa: float,
    aqi_lag_3h: float,
    aqi_lag_6h: float,
    aqi_lag_24h: float,
    aqi_rolling_mean_24h: float,
    latitude: float,
    longitude: float,
) -> Dict[str, float]:
    ts = timestamp.astimezone(timezone.utc) if timestamp.tzinfo else timestamp.replace(tzinfo=timezone.utc)
    hour_rad = 2.0 * math.pi * (ts.hour / 24.0)
    month_rad = 2.0 * math.pi * ((ts.month - 1) / 12.0)
    wind_rad = math.radians(wind_direction_deg)

    return {
        "current_aqi": float(current_aqi),
        "pm25": float(pm25),
        "pm10": float(pm10),
        "no2": float(no2),
        "so2": float(so2),
        "co": float(co),
        "o3": float(o3),
        "temperature_c": float(temperature_c),
        "humidity_pct": float(humidity_pct),
        "wind_speed_kmh": float(wind_speed_kmh),
        "wind_dir_sin": math.sin(wind_rad),
        "wind_dir_cos": math.cos(wind_rad),
        "pressure_hpa": float(pressure_hpa),
        "aqi_lag_3h": float(aqi_lag_3h),
        "aqi_lag_6h": float(aqi_lag_6h),
        "aqi_lag_24h": float(aqi_lag_24h),
        "aqi_rolling_mean_24h": float(aqi_rolling_mean_24h),
        "pm25_pm10_ratio": float(pm25) / max(float(pm10), 1.0),
        "hour_sin": math.sin(hour_rad),
        "hour_cos": math.cos(hour_rad),
        "month_sin": math.sin(month_rad),
        "month_cos": math.cos(month_rad),
        "latitude": float(latitude),
        "longitude": float(longitude),
    }
