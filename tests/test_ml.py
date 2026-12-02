import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from ml.features import FEATURE_COLUMNS, build_feature_dict
from ml.predictor import FallbackBaselinePredictor, XGBoostAqiPredictor, load_predictor


def _sample_features() -> dict:
    return build_feature_dict(
        timestamp=datetime(2026, 12, 2, 10, 0, tzinfo=timezone.utc),
        current_aqi=245.0,
        pm25=104.0,
        pm10=210.0,
        no2=62.0,
        so2=15.0,
        co=1.8,
        o3=42.0,
        temperature_c=21.0,
        humidity_pct=62.0,
        wind_speed_kmh=6.5,
        wind_direction_deg=290.0,
        pressure_hpa=1014.0,
        aqi_lag_3h=230.0,
        aqi_lag_6h=220.0,
        aqi_lag_24h=250.0,
        aqi_rolling_mean_24h=235.0,
        latitude=28.6286,
        longitude=77.2410,
    )


def test_trained_xgboost_artifact_loads_and_predicts():
    artifact_path = ROOT / "ml" / "artifacts" / "xgboost_aqi_model.joblib"
    predictor = load_predictor(str(artifact_path))
    assert isinstance(predictor, XGBoostAqiPredictor)

    feats = _sample_features()
    assert set(feats.keys()) == set(FEATURE_COLUMNS)

    bundle = predictor.predict_horizons(feats)
    assert len(bundle.forecasts) == 3
    assert [f.horizon_hours for f in bundle.forecasts] == [24, 48, 72]
    for fc in bundle.forecasts:
        assert 0.0 <= fc.confidence_low <= fc.predicted_aqi <= fc.confidence_high <= 500.0
    assert bundle.model_version == "1.0.0"
    assert bundle.last_trained_at != "unknown"


def test_missing_artifact_falls_back_to_labeled_placeholder():
    predictor = load_predictor(str(ROOT / "ml" / "artifacts" / "does_not_exist.joblib"))
    assert isinstance(predictor, FallbackBaselinePredictor)
    bundle = predictor.predict_horizons(_sample_features())
    assert bundle.is_placeholder_baseline is True
    assert len(bundle.forecasts) == 3
