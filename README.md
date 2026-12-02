# AIRA — AI-Powered Air Pollution Monitoring, Prediction & Control-Support System (Delhi-NCR)

> **B.Tech Minor Project (SIH-Based)** · Android (Jetpack Compose) + FastAPI Backend + XGBoost ML Integration

AIRA is an end-to-end environmental intelligence platform for Delhi-NCR:  
**Monitor → Predict → Identify Sources → Alert → Recommend → Report → Support Policy Action**

## Repository Structure

```text
/android   Kotlin, Jetpack Compose (M3), Hilt, Retrofit/OkHttp, Room, WorkManager, OSMDroid, Coil
/backend   Python FastAPI (/api/v1), SQLAlchemy 2.x, Alembic, Argon2/JWT auth, CPCB NAQI engine
/ml        XGBoost multi-horizon (24h/48h/72h) training pipeline, feature contract & PredictorInterface
/docs      Architecture, DB ER schema, API guide, Testing Report, Assumptions, Limitations, Demo Script
/tests     Pytest suite covering Indian CPCB breakpoints, ML model swap-in, and full FastAPI E2E flows
```

## Quick Start

### 1. Environment Configuration
Copy `.env.example` to `.env` and set secrets/keys as needed (never commit `.env`):
```powershell
Copy-Item .env.example .env
```
Free **Open-Meteo Air Quality & Weather** feeds work out-of-the-box with no API keys. Optional keys:
- `DATA_GOV_IN_API_KEY` (CPCB India)
- `OPENAQ_API_KEY` (OpenAQ v3)
- `NASA_FIRMS_MAP_KEY` (VIIRS satellite fire/stubble hotspots)

### 2. ML Model Training (XGBoost 24h / 48h / 72h)
A pre-trained artifact is stored in `ml/artifacts/xgboost_aqi_model.joblib`. To retrain:
```powershell
python ml/train.py
```
To swap in an externally trained CPCB XGBoost artifact, set `MODEL_ARTIFACT_PATH` in `.env` following `ml/predictor.py` (`PredictorInterface`).

### 3. Backend & Database
```powershell
cd backend
pip install -r requirements.txt
alembic upgrade head
uvicorn app.main:app --host 0.0.0.0 --port 8000
```
- Swagger / OpenAPI docs: `http://127.0.0.1:8000/docs`
- Docker option:
  ```bash
  docker build -f backend/Dockerfile -t aira-backend .
  docker run -p 8000:8000 --env-file .env aira-backend
  ```

### 4. Android App
Open `/android` in Android Studio or build from CLI:
```powershell
cd android
.\gradlew.bat testDebugUnitTest assembleDebug
```
The debug APK connects to `http://10.0.2.2:8000/api/v1/` (Android Emulator host loopback).

### 5. Running Tests
```powershell
# Backend, CPCB AQI & ML tests
pytest -v tests/

# Android unit tests
cd android
.\gradlew.bat testDebugUnitTest
```

## Demo Credentials (Seeded)
- **Citizen Demo**: `citizen@aira-ncr.in` / `Citizen@123`
- **Authority Demo**: `authority@aira-ncr.in` / `Authority@123`

## Documentation Index
- [Project Understanding](docs/PROJECT_UNDERSTANDING.md)
- [Assumptions Log](docs/ASSUMPTIONS.md)
- [Implementation Plan](docs/IMPLEMENTATION_PLAN.md)
- [Database Schema & ER](docs/DB_SCHEMA.md)
- [System Architecture](docs/ARCHITECTURE.md)
- [REST API Guide](docs/API_GUIDE.md)
- [Testing Report](docs/TESTING_REPORT.md)
- [Known Limitations](docs/KNOWN_LIMITATIONS.md)
- [Future Enhancements](docs/FUTURE_ENHANCEMENTS.md)
- [Demo & Viva Script](docs/DEMO_SCRIPT.md)
