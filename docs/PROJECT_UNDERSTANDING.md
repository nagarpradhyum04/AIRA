# Project Understanding: AIRA (AI-Powered Air Pollution Monitoring, Prediction & Control-Support System for Delhi-NCR)

## 1. Workspace Audit
An initial inspection of the repository workspace (`c:\Users\wowpr\OneDrive\Desktop\aira`) confirmed that **no pre-existing project files** (SIH problem statement document, literature review, dataset CSVs, or trained ML artifacts) were present in the directory. All specifications below are synthesized directly from the project brief and standard Indian CPCB (Central Pollution Control Board) National Air Quality Index (NAQI) guidelines. Where project artifacts or API keys are absent, assumptions are explicitly recorded in [ASSUMPTIONS.md](file:///c:/Users/wowpr/OneDrive/Desktop/aira/docs/ASSUMPTIONS.md).

---

## 2. Product Vision & End-to-End Loop
**AIRA** is a full-stack environmental-technology decision-support product for **Delhi-NCR** (B.Tech Minor Project, SIH-aligned)—not a generic weather or static AQI viewer. It implements a closed operational loop:

1. **Monitor**: Continuously ingest pollutant concentrations (`PM2.5`, `PM10`, `NO2`, `SO2`, `CO`, `O3`) and meteorology (`temperature`, `humidity`, `wind_speed`, `wind_direction`) across Delhi-NCR monitoring stations, compute official Indian CPCB sub-indices and overall AQI, and expose station-level status with data age and provenance.
2. **Predict**: Serve 24h, 48h, and 72h AQI forecasts using an XGBoost regression pipeline through a versioned backend prediction service, storing predictions and tracking actual-vs-predicted error over time.
3. **Identify Sources**: Quantify sector contributions (Vehicles, Industry, Construction & Road Dust, Biomass & Stubble Burning, Others) with transparent `MEASURED` vs `ESTIMATED` provenance and methodology notes.
4. **Alert**: Trigger early warnings (current Severe/Very Poor spikes, forecast deterioration such as "AQI expected to turn Severe tomorrow", and location-specific alerts) customized by user thresholds and health vulnerability, delivered via WorkManager local notifications (plus FCM-ready device token backend support).
5. **Recommend**: Generate actionable, personalized exposure-reduction guidance (mask grade, indoor/outdoor windows based on forecast, purifier guidance, cleaner commute corridors, areas to avoid, and personal emission tips) driven by the user's Health Profile.
6. **Report**: Empower citizens to submit geo-tagged, photo-backed pollution incidents (waste burning, industrial smoke, construction dust, road dust, other) with offline queueing, retry sync, and lifecycle tracking (`Submitted` -> `Under Review` -> `Resolved`).
7. **Support Policy Action**: Provide an Authority / Policy role-based view ranking hotspots, dominant contributing sources per area, citizen report counts per zone, and an interactive **What-If Control Simulator** (explicitly labelled as `ESTIMATED`).

---

## 3. Core Architecture & Technology Stack

### 3.1 Repository Layout
- `/android` — Kotlin, Jetpack Compose, Material 3, MVVM + Clean Architecture, Hilt DI, Retrofit + OkHttp, Room offline cache, Navigation Compose, WorkManager, OSMDroid maps, custom/Vico charts, Coil image loading.
- `/backend` — Python 3.12, FastAPI (`/api/v1`), SQLAlchemy 2.x, Alembic migrations, SQLite (local dev) / PostgreSQL (production via `DATABASE_URL`), JWT auth with bcrypt/argon2 password hashing, Pydantic v2 validation, rate limiting, CORS, scheduled ingestion loop.
- `/ml` — XGBoost multi-horizon (24h, 48h, 72h) forecasting training/evaluation scripts, feature engineering pipeline, model artifact storage, and a clean swap-in `PredictorInterface`.
- `/docs` — Architecture, DB ER & schema docs, API guide, testing report, demo script, known limitations, future enhancements.
- `/tests` — End-to-end, backend integration, CPCB AQI unit tests, and ML pipeline verification tests.

### 3.2 Data Provenance & Honesty Policy
Every data point exposed in APIs and rendered in the Android UI carries explicit provenance metadata:
- **`MEASURED`**: Directly observed from an external monitoring API (e.g., CPCB/data.gov.in, OpenAQ) or official sensor feed.
- **`MODEL-PREDICTED`**: Output by the XGBoost forecasting pipeline (including `model_version`, `last_trained`, `input_timestamp`, and confidence intervals).
- **`ESTIMATED`**: Computed via documented heuristic/assimilated models (e.g., Open-Meteo regional assimilation, source-apportionment estimator, What-If policy impact simulator).
- **`DEMO`**: Seeded demonstration data used only when external feeds are offline or unconfigured, strictly marked in both API payloads and UI badges.

### 3.3 Indian CPCB NAQI Standard
AQI is computed from the maximum of individual pollutant sub-indices across available pollutants (requiring at least 3 pollutants with one being `PM2.5` or `PM10` for an official index, with graceful fallback labelled when fewer pollutants are reported):
- **0–50**: Good (`#00B050`)
- **51–100**: Satisfactory (`#92D050`)
- **101–200**: Moderate (`#FFFF00` / accessible amber)
- **201–300**: Poor (`#FF9900`)
- **301–400**: Very Poor (`#FF0000`)
- **401–500**: Severe (`#7E0023`)

---

## 4. Scope of Screens (15) & Database Entities (15)
- **15 Android Screens**: Splash, Onboarding, Auth (Login/Register/Profile Edit), Home Dashboard, Live Monitoring, Pollution Map, AI Prediction, Source Analysis, Alerts, Smart Recommendations, Health Profile, Report Pollution, Historical Analysis, Policy / Authority View (role-based), Profile & Settings.
- **15 Database Tables**: `users`, `health_profiles`, `locations`, `stations`, `aqi_readings`, `weather_readings`, `predictions`, `source_contributions`, `alerts`, `user_alert_settings`, `pollution_reports`, `report_images`, `report_status_history`, `notifications`, `device_tokens`.
