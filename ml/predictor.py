"""Swap-in prediction interface and XGBoost model loader for AIRA."""

from abc import ABC, abstractmethod
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Dict, List

import joblib
import numpy as np
import pandas as pd

from ml.features import FEATURE_COLUMNS


@dataclass(frozen=True)
class HorizonForecast:
    horizon_hours: int
    predicted_aqi: float
    confidence_low: float
    confidence_high: float


@dataclass(frozen=True)
class ForecastBundle:
    forecasts: List[HorizonForecast]
    model_name: str
    model_version: str
    last_trained_at: str
    trained_on: str
    is_placeholder_baseline: bool
    metrics: Dict[str, Any]


class PredictorInterface(ABC):
    """Abstract swap-in interface: replace with any externally trained CPCB XGBoost artifact."""

    @abstractmethod
    def predict_horizons(self, feature_row: Dict[str, float]) -> ForecastBundle:
        raise NotImplementedError


class XGBoostAqiPredictor(PredictorInterface):
    def __init__(self, artifact: Dict[str, Any]):
        self.models: Dict[int, Any] = artifact["models"]
        self.residual_stds: Dict[int, float] = artifact["residual_stds"]
        self.feature_columns: List[str] = artifact.get("feature_columns", FEATURE_COLUMNS)
        self.model_name: str = artifact.get("model_name", "XGBoost Multi-Horizon Regressor")
        self.model_version: str = artifact.get("model_version", "1.0.0")
        self.last_trained_at: str = artifact.get("last_trained_at", "unknown")
        self.trained_on: str = artifact.get("trained_on", "unknown")
        self.is_placeholder_baseline: bool = bool(artifact.get("is_placeholder_baseline", False))
        self.metrics: Dict[str, Any] = artifact.get("metrics", {})

    def predict_horizons(self, feature_row: Dict[str, float]) -> ForecastBundle:
        df = pd.DataFrame([[feature_row[col] for col in self.feature_columns]], columns=self.feature_columns)
        forecasts: List[HorizonForecast] = []
        for horizon in (24, 48, 72):
            model = self.models[horizon]
            pred = float(np.clip(model.predict(df)[0], 10.0, 500.0))
            sigma = float(self.residual_stds.get(horizon, 25.0))
            margin = 1.28 * sigma  # ~80% prediction interval
            forecasts.append(
                HorizonForecast(
                    horizon_hours=horizon,
                    predicted_aqi=round(pred, 1),
                    confidence_low=round(max(0.0, pred - margin), 1),
                    confidence_high=round(min(500.0, pred + margin), 1),
                )
            )
        return ForecastBundle(
            forecasts=forecasts,
            model_name=self.model_name,
            model_version=self.model_version,
            last_trained_at=self.last_trained_at,
            trained_on=self.trained_on,
            is_placeholder_baseline=self.is_placeholder_baseline,
            metrics=self.metrics,
        )


class FallbackBaselinePredictor(PredictorInterface):
    """Clearly labelled fallback used ONLY if no trained artifact exists at MODEL_ARTIFACT_PATH."""

    def predict_horizons(self, feature_row: Dict[str, float]) -> ForecastBundle:
        cur = float(feature_row.get("current_aqi", 150.0))
        mean24 = float(feature_row.get("aqi_rolling_mean_24h", cur))
        wind = float(feature_row.get("wind_speed_kmh", 7.0))
        dispersion_factor = -0.04 * max(0.0, wind - 8.0)
        forecasts: List[HorizonForecast] = []
        for idx, horizon in enumerate((24, 48, 72), start=1):
            drift = (mean24 - cur) * (0.25 * idx) + cur * dispersion_factor * idx
            pred = float(np.clip(cur + drift, 15.0, 500.0))
            margin = 22.0 + 10.0 * idx
            forecasts.append(
                HorizonForecast(
                    horizon_hours=horizon,
                    predicted_aqi=round(pred, 1),
                    confidence_low=round(max(0.0, pred - margin), 1),
                    confidence_high=round(min(500.0, pred + margin), 1),
                )
            )
        return ForecastBundle(
            forecasts=forecasts,
            model_name="Persistence-Dispersion Placeholder",
            model_version="0.0.0-placeholder",
            last_trained_at="Not trained (artifact missing)",
            trained_on="Heuristic fallback (no model file found)",
            is_placeholder_baseline=True,
            metrics={},
        )


def load_predictor(artifact_path: str) -> PredictorInterface:
    path = Path(artifact_path)
    if path.exists():
        artifact = joblib.load(path)
        return XGBoostAqiPredictor(artifact)
    return FallbackBaselinePredictor()
