# AIRA System Architecture (1-Page Viva Reference)

```mermaid
flowchart LR
    EXT["External Feeds\nOpen-Meteo CAMS & Weather\nOptional: CPCB / OpenAQ / NASA FIRMS"] --> ING["FastAPI Ingestion Job\n(30-min asyncio loop)"]
    ING --> AQI["Indian CPCB NAQI Engine\n(6-Pollutant Sub-Indices)"]
    AQI --> DB["SQLAlchemy + Alembic DB\n(15 Tables: SQLite / PostgreSQL)"]
    DB --> ML["XGBoost Multi-Horizon Predictor\n(24h, 48h, 72h + 80% CI)"]
    DB --> SRC["Source Analyzer\n(ESTIMATED Ratio Model)"]
    DB --> ALT["Alert & Notification Engine\n(Threshold + Forecast Warnings)"]
    ML --> API["FastAPI REST API (/api/v1)\nJWT Auth · RBAC · Rate Limit · CORS"]
    SRC --> API
    ALT --> API
    DB --> API
    API --> AND["Android App (Kotlin + Jetpack Compose)\nMVVM · Hilt · Retrofit · Room · WorkManager · OSMDroid"]
```

## Layer Breakdown
1. **Data Ingestion & CPCB NAQI Layer (`backend/app/services/`)**: Polls Open-Meteo Air Quality & Weather (plus optional CPCB/OpenAQ/NASA FIRMS keys via env vars), computes official Indian CPCB sub-indices (`PM2.5`, `PM10`, `NO2`, `SO2`, `CO`, `O3`), and stores time-series readings tagged `MEASURED` or `ESTIMATED`.
2. **ML Prediction Layer (`ml/` & `ml_service.py`)**: Uses a clean `PredictorInterface` serving 3 `XGBRegressor` models (24h, 48h, 72h) over a 24-feature meteorological + lagged-AQI contract, persisting predictions and backfilling `actual_aqi` and `absolute_error` when target hours arrive.
3. **Control-Support & Citizen Services**: Source apportionment (`ESTIMATED`), health-profile-tailored recommendations, early-warning alert evaluation, multipart citizen incident reporting with status audit logs, and role-gated Authority hotspots + What-If control simulator.
4. **Android Client (`android/`)**: Material 3 Jetpack Compose UI with Hilt DI, EncryptedSharedPreferences JWT storage, Room offline cache (stations, alerts, and pending offline pollution reports), WorkManager periodic notification sync, and OSMDroid interactive NCR map.
