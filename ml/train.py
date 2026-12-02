"""Train multi-horizon (24h, 48h, 72h) XGBoost AQI forecasting models for Delhi-NCR."""

import json
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Dict, List, Tuple

import httpx
import joblib
import numpy as np
import pandas as pd
from sklearn.metrics import mean_absolute_error, root_mean_squared_error
from xgboost import XGBRegressor

ROOT_DIR = Path(__file__).resolve().parents[1]
if str(ROOT_DIR) not in sys.path:
    sys.path.insert(0, str(ROOT_DIR))
BACKEND_DIR = ROOT_DIR / "backend"
if str(BACKEND_DIR) not in sys.path:
    sys.path.insert(0, str(BACKEND_DIR))

from app.services.aqi_calculator import calculate_cpcb_aqi
from ml.features import FEATURE_COLUMNS, build_feature_dict

TRAIN_STATIONS = [
    ("DL_ANAND_VIHAR", 28.6469, 77.3160),
    ("DL_ITO", 28.6286, 77.2410),
    ("UP_NOIDA_SEC62", 28.6245, 77.3577),
    ("HR_GURUGRAM_SEC51", 28.4227, 77.0667),
]


def _fetch_historical_open_meteo(days: int = 85) -> pd.DataFrame:
    end_date = datetime.now(timezone.utc).date() - timedelta(days=1)
    start_date = end_date - timedelta(days=days)

    lats = ",".join(f"{lat:.4f}" for _, lat, _ in TRAIN_STATIONS)
    lons = ",".join(f"{lon:.4f}" for _, _, lon in TRAIN_STATIONS)

    with httpx.Client(timeout=25.0) as client:
        aq_resp = client.get(
            "https://air-quality-api.open-meteo.com/v1/air-quality",
            params={
                "latitude": lats,
                "longitude": lons,
                "hourly": "pm2_5,pm10,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide,ozone",
                "start_date": start_date.isoformat(),
                "end_date": end_date.isoformat(),
                "timezone": "GMT",
            },
        )
        aq_resp.raise_for_status()
        aq_list = aq_resp.json()

        wx_resp = client.get(
            "https://archive-api.open-meteo.com/v1/archive",
            params={
                "latitude": lats,
                "longitude": lons,
                "hourly": "temperature_2m,relative_humidity_2m,wind_speed_10m,wind_direction_10m,surface_pressure",
                "start_date": start_date.isoformat(),
                "end_date": end_date.isoformat(),
                "timezone": "GMT",
            },
        )
        wx_resp.raise_for_status()
        wx_list = wx_resp.json()

    frames: List[pd.DataFrame] = []
    for idx, (code, lat, lon) in enumerate(TRAIN_STATIONS):
        aq_h = aq_list[idx]["hourly"]
        wx_h = wx_list[idx]["hourly"]
        df = pd.DataFrame(
            {
                "timestamp": pd.to_datetime(aq_h["time"], utc=True),
                "station_code": code,
                "latitude": lat,
                "longitude": lon,
                "pm25": aq_h["pm2_5"],
                "pm10": aq_h["pm10"],
                "no2": aq_h["nitrogen_dioxide"],
                "so2": aq_h["sulphur_dioxide"],
                "co": [c / 1000.0 if c is not None else None for c in aq_h["carbon_monoxide"]],
                "o3": aq_h["ozone"],
                "temperature_c": wx_h["temperature_2m"],
                "humidity_pct": wx_h["relative_humidity_2m"],
                "wind_speed_kmh": wx_h["wind_speed_10m"],
                "wind_direction_deg": wx_h["wind_direction_10m"],
                "pressure_hpa": wx_h["surface_pressure"],
            }
        )
        df = df.ffill().bfill()
        df["current_aqi"] = [
            calculate_cpcb_aqi(
                pm25=row.pm25, pm10=row.pm10, no2=row.no2, so2=row.so2, co_mg_m3=row.co, o3=row.o3
            ).aqi
            for row in df.itertuples()
        ]
        frames.append(df)

    return pd.concat(frames, ignore_index=True)


def _generate_bootstrap_data(hours: int = 24 * 60) -> pd.DataFrame:
    rng = np.random.default_rng(42)
    base_time = datetime.now(timezone.utc) - timedelta(hours=hours)
    frames: List[pd.DataFrame] = []
    for code, lat, lon in TRAIN_STATIONS:
        rows = []
        aqi_series = []
        prev = 180.0
        for h in range(hours):
            ts = base_time + timedelta(hours=h)
            diurnal = 24.0 * np.sin(2.0 * np.pi * (h - 6) / 24.0)
            wind = max(1.5, 8.0 + 4.0 * np.sin(2.0 * np.pi * h / 48.0) + rng.normal(0, 1.5))
            humidity = np.clip(60.0 - 15.0 * np.sin(2.0 * np.pi * (h - 4) / 24.0) + rng.normal(0, 4), 20, 95)
            temp = 22.0 + 7.0 * np.sin(2.0 * np.pi * (h - 9) / 24.0) + rng.normal(0, 1)
            prev = float(np.clip(0.88 * prev + 0.12 * (190.0 + diurnal - 3.5 * wind) + rng.normal(0, 8), 45, 450))
            aqi_series.append(prev)
            pm25 = prev * 0.55
            pm10 = prev * 0.95
            rows.append(
                {
                    "timestamp": ts,
                    "station_code": code,
                    "latitude": lat,
                    "longitude": lon,
                    "pm25": pm25,
                    "pm10": pm10,
                    "no2": 52.0 + rng.normal(0, 8),
                    "so2": 15.0 + rng.normal(0, 3),
                    "co": 1.6 + rng.normal(0, 0.3),
                    "o3": 42.0 + rng.normal(0, 6),
                    "temperature_c": temp,
                    "humidity_pct": humidity,
                    "wind_speed_kmh": wind,
                    "wind_direction_deg": float(rng.uniform(0, 360)),
                    "pressure_hpa": 1013.0,
                    "current_aqi": round(prev),
                }
            )
        frames.append(pd.DataFrame(rows))
    return pd.concat(frames, ignore_index=True)


def _prepare_supervised_dataset(raw_df: pd.DataFrame) -> pd.DataFrame:
    records: List[Dict[str, float]] = []
    for _code, group in raw_df.groupby("station_code"):
        g = group.sort_values("timestamp").reset_index(drop=True)
        g["aqi_lag_3h"] = g["current_aqi"].shift(3)
        g["aqi_lag_6h"] = g["current_aqi"].shift(6)
        g["aqi_lag_24h"] = g["current_aqi"].shift(24)
        g["aqi_rolling_mean_24h"] = g["current_aqi"].rolling(24).mean()
        g["target_24h"] = g["current_aqi"].shift(-24)
        g["target_48h"] = g["current_aqi"].shift(-48)
        g["target_72h"] = g["current_aqi"].shift(-72)
        g = g.dropna().reset_index(drop=True)

        for row in g.itertuples():
            feat = build_feature_dict(
                timestamp=row.timestamp.to_pydatetime() if hasattr(row.timestamp, "to_pydatetime") else row.timestamp,
                current_aqi=row.current_aqi,
                pm25=row.pm25,
                pm10=row.pm10,
                no2=row.no2,
                so2=row.so2,
                co=row.co,
                o3=row.o3,
                temperature_c=row.temperature_c,
                humidity_pct=row.humidity_pct,
                wind_speed_kmh=row.wind_speed_kmh,
                wind_direction_deg=row.wind_direction_deg,
                pressure_hpa=row.pressure_hpa,
                aqi_lag_3h=row.aqi_lag_3h,
                aqi_lag_6h=row.aqi_lag_6h,
                aqi_lag_24h=row.aqi_lag_24h,
                aqi_rolling_mean_24h=row.aqi_rolling_mean_24h,
                latitude=row.latitude,
                longitude=row.longitude,
            )
            feat["target_24h"] = float(row.target_24h)
            feat["target_48h"] = float(row.target_48h)
            feat["target_72h"] = float(row.target_72h)
            feat["timestamp"] = row.timestamp.isoformat()
            records.append(feat)

    sup = pd.DataFrame(records).sort_values("timestamp").reset_index(drop=True)
    return sup


def train_and_save() -> Tuple[Path, Dict]:
    is_placeholder = False
    try:
        raw_df = _fetch_historical_open_meteo(days=85)
        trained_on = "Open-Meteo CAMS + Weather Historical Archive (Delhi-NCR, 85 days)"
        print(f"Fetched {len(raw_df)} historical hourly rows from Open-Meteo.")
    except Exception as exc:
        print(f"Open-Meteo historical fetch failed ({exc}); using synthetic bootstrap dataset.")
        raw_df = _generate_bootstrap_data()
        trained_on = "Seasonal Delhi-NCR Synthetic Bootstrap (Offline Fallback)"
        is_placeholder = True

    sup = _prepare_supervised_dataset(raw_df)
    split_idx = int(len(sup) * 0.8)
    train_df = sup.iloc[:split_idx]
    val_df = sup.iloc[split_idx:]

    X_train = train_df[FEATURE_COLUMNS]
    X_val = val_df[FEATURE_COLUMNS]

    models: Dict[int, XGBRegressor] = {}
    residual_stds: Dict[int, float] = {}
    metrics: Dict[str, Dict[str, float]] = {}

    for horizon in (24, 48, 72):
        target_col = f"target_{horizon}h"
        y_train = train_df[target_col]
        y_val = val_df[target_col]

        model = XGBRegressor(
            n_estimators=220,
            max_depth=5,
            learning_rate=0.05,
            subsample=0.85,
            colsample_bytree=0.85,
            random_state=42,
            n_jobs=4,
        )
        model.fit(X_train, y_train)
        preds = model.predict(X_val)
        mae = float(mean_absolute_error(y_val, preds))
        rmse = float(root_mean_squared_error(y_val, preds))
        res_std = float(np.std(y_val.to_numpy() - preds))

        models[horizon] = model
        residual_stds[horizon] = round(max(res_std, 8.0), 2)
        metrics[f"{horizon}h"] = {"mae": round(mae, 2), "rmse": round(rmse, 2)}
        print(f"Horizon {horizon}h -> MAE: {mae:.2f}, RMSE: {rmse:.2f}, ResidualStd: {res_std:.2f}")

    now_iso = datetime.now(timezone.utc).replace(microsecond=0).isoformat()
    artifacts_dir = ROOT_DIR / "ml" / "artifacts"
    artifacts_dir.mkdir(parents=True, exist_ok=True)
    artifact_path = artifacts_dir / "xgboost_aqi_model.joblib"
    metadata_path = artifacts_dir / "model_metadata.json"

    artifact = {
        "models": models,
        "residual_stds": residual_stds,
        "feature_columns": FEATURE_COLUMNS,
        "model_name": "XGBoost Multi-Horizon AQI Regressor",
        "model_version": "1.0.0",
        "last_trained_at": now_iso,
        "trained_on": trained_on,
        "is_placeholder_baseline": is_placeholder,
        "metrics": metrics,
        "train_rows": len(train_df),
        "val_rows": len(val_df),
    }
    joblib.dump(artifact, artifact_path)

    meta_json = {k: v for k, v in artifact.items() if k != "models"}
    metadata_path.write_text(json.dumps(meta_json, indent=2), encoding="utf-8")
    print(f"Saved model artifact to {artifact_path}")
    return artifact_path, meta_json


if __name__ == "__main__":
    train_and_save()
