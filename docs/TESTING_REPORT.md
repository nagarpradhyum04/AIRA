# AIRA Testing Report

This report documents all automated unit/integration tests and live emulator validations executed on AIRA, including real defects discovered and fixed during the Build → Test → Fix loop.

---

## 1. Backend, CPCB AQI & ML Test Suite (`pytest`)
Command: `pytest -v tests/`

| Suite & Test | Scope | Result |
|---|---|---|
| `tests/test_aqi.py::test_cpcb_pm25_breakpoints` | Official CPCB PM2.5 linear interpolation breakpoints (0–500) | **PASS** |
| `tests/test_aqi.py::test_cpcb_other_pollutant_breakpoints` | PM10, NO2, SO2, CO (mg/m³), O3 sub-index breakpoints | **PASS** |
| `tests/test_aqi.py::test_overall_aqi_dominant_and_validity` | Max sub-index selection, dominant pollutant, >=3-pollutant validity rule | **PASS** |
| `tests/test_aqi.py::test_category_classification_colors` | Good / Satisfactory / Moderate / Poor / Very Poor / Severe hex colors | **PASS** |
| `tests/test_ml.py::test_trained_xgboost_artifact_loads_and_predicts` | Loads `ml/artifacts/xgboost_aqi_model.joblib`, verifies 24 features & 24/48/72h confidence bounds | **PASS** |
| `tests/test_ml.py::test_missing_artifact_falls_back_to_labeled_placeholder` | Verifies `FallbackBaselinePredictor` sets `is_placeholder_baseline=True` | **PASS** |
| `tests/test_api_e2e.py::test_health_and_live_dashboard` | FastAPI lifespan ingestion, `/health`, `/aqi/live`, `/aqi/dashboard` | **PASS** |
| `tests/test_api_e2e.py::test_auth_profile_health_and_recommendations_flow` | Argon2 registration, duplicate 409 check, HealthProfile upsert/delete, stricter threshold <=120 | **PASS** |
| `tests/test_api_e2e.py::test_predictions_sources_history_and_alerts` | `/predictions/{id}`, `/sources/{id}` (100% sum + `ESTIMATED`), `/history`, `/alerts` | **PASS** |
| `tests/test_api_e2e.py::test_report_upload_and_authority_rbac_and_what_if` | Multipart PNG report upload, citizen 403 RBAC check, authority status update, What-If ESTIMATE | **PASS** |

**ML Training Evaluation (`python ml/train.py`)**:
- Dataset: **8,256 hourly rows** across 4 Delhi-NCR coordinates from Open-Meteo CAMS + Weather Historical Archive (85 days), chronological 80/20 split.
- **24h Horizon**: MAE = `65.27`, RMSE = `85.33`, Residual Std = `80.44`
- **48h Horizon**: MAE = `66.06`, RMSE = `87.46`, Residual Std = `80.16`
- **72h Horizon**: MAE = `64.73`, RMSE = `82.18`, Residual Std = `80.93`

---

## 2. Android Build & Unit Tests (`Gradle`)
Command: `.\gradlew.bat testDebugUnitTest assembleDebug`

| Check | Result | Notes |
|---|---|---|
| `:app:assembleDebug` | **PASS** | Produces `android/app/build/outputs/apk/debug/app-debug.apk` |
| `AqiUtilsTest` | **PASS** | Verifies Indian CPCB categories/colors and metric/imperial formatting |
| `DtoSerializationTest` | **PASS** | Verifies Kotlinx Serialization parsing of real FastAPI dashboard & prediction JSON |

---

## 3. Live Emulator & Two-Screen-Size Validation
Tested against live FastAPI backend (`uvicorn` on port `8000` serving live Open-Meteo Delhi-NCR readings: e.g., ITO AQI `384 Very Poor`, Dwarka Sector 8 `419 Severe`).

| Device Profile | Resolution | Verified Flows |
|---|---|---|
| **`medium_phone`** (Android 36) | `1080 × 2400` | Onboarding, Auth (Citizen Demo & Authority Demo), Home Dashboard, Live Monitoring + Station Detail sheet, OSMDroid Pollution Map, AI Prediction (24/48/72h), Source Analysis, Alerts, Smart Recommendations, Health Profile, Report Pollution, Historical Trends, Authority Control + What-If Simulator, Profile & Settings. |
| **`medium_tablet`** (Android 35) | `2560 × 1600` | Onboarding, Auth, Home Dashboard, OSMDroid Pollution Map, Live Monitoring, Room Offline Cache fallback when backend is stopped. |

---

## 4. Issues Discovered & Fixed During Testing
1. **AAR Metadata Compatibility Error (`checkDebugAarMetadata`)**: Initial AndroidX dependencies (`hilt-navigation-compose:1.4.0`, `navigation-compose:2.10.2`) required `compileSdk 37` + AGP `9.1.0`. **Fix**: Pinned stable API-36 compatible versions (`compileSdk = 36`, `hiltAndroidX = 1.2.0`, `navigationCompose = 2.9.0`, `room = 2.7.1`, `workManager = 2.10.1`); build succeeded cleanly.
2. **Cold-Start Network Race on Dashboard**: `DashboardMonitoringViewModel` eagerly triggered `loadDashboard()` during `SplashScreen` before user login/network readiness. **Fix**: Removed eager `init` network calls and moved loading into `LaunchedEffect` + post-login `refreshAll()`.
3. **Missing Confidence Band on AI Forecast Chart**: `ForecastConfidenceChart` required non-null `low`/`high` on every point, so the `"Now"` anchor skipped rendering the ~80% confidence cone. **Fix**: Anchored `"Now"` with `low = currentAqi, high = currentAqi`; verified shaded cone in `docs/screenshots/07_prediction.png`.
4. **UTC-to-IST Timestamp Fallback**: Naive ISO timestamps without trailing `Z` fell back to raw text in `AqiUtils.formatTimestampIst`. **Fix**: Added fallback parsing for `OffsetDateTime` and `LocalDateTime` in UTC -> `Asia/Kolkata` IST.
5. **Offline Banner Scroll Placement (`18_offline_cache.png`)**: `OfflineBanner` inside `LazyColumn` item 0 scrolled just above the visible top edge on refresh. **Fix**: Moved `OfflineBanner` above `PullToRefreshBox` in `MonitoringScreen` so it remains pinned whenever offline cache is active.
6. **Tablet Emulator Wi-Fi Gateway (`medium_tablet` Android 35)**: Fresh boot left `wlan0` unvalidated until `svc wifi disable/enable` refreshed connectivity; once validated, `10.0.2.2:8000` connected cleanly.
7. **Remaining Known Gaps**: Live CPCB/OpenAQ/NASA FIRMS ingestion with real API keys and live FCM remote push could not be tested in this environment because external API keys and `google-services.json` were not provided (see [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md)).
