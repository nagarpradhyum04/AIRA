# AIRA REST API Guide (`/api/v1`)

Base URL (local dev): `http://127.0.0.1:8000/api/v1` (Android emulator uses `http://10.0.2.2:8000/api/v1`).  
Interactive OpenAPI / Swagger UI: `http://127.0.0.1:8000/docs`.

## Error Format
All errors return a consistent JSON structure:
```json
{
  "error": {
    "code": "INVALID_CREDENTIALS",
    "message": "Invalid email or password",
    "details": null
  }
}
```

## Endpoints Overview

| Group | Method & Path | Auth | Purpose |
|-------|---------------|------|---------|
| Health | `GET /health` | None | Liveness probe |
| Auth | `POST /api/v1/auth/register` | None | Register `citizen` or `authority` account |
| Auth | `POST /api/v1/auth/login` | None | Obtain JWT bearer token |
| Auth | `POST /api/v1/auth/logout` | Bearer | Confirm session termination |
| Profile | `GET /api/v1/profile` | Bearer | Current user profile |
| Profile | `PUT /api/v1/profile` | Bearer | Update name, preferred location, units, theme |
| Health Profile | `GET / PUT / DELETE /api/v1/profile/health` | Bearer | Optional vulnerability profile & stricter threshold |
| Locations | `GET /api/v1/locations` | None | Canonical Delhi-NCR areas |
| Live AQI | `GET /api/v1/aqi/live` | None | All stations with CPCB sub-indices, weather, data age, `data_label` |
| Dashboard | `GET /api/v1/aqi/dashboard` | Optional | Primary/nearest station, cleanest/worst spread, 24h forecast preview |
| Refresh | `POST /api/v1/aqi/refresh` | None | Trigger external ingestion + ML prediction + alert evaluation |
| Fire Layer | `GET /api/v1/aqi/fire-hotspots` | None | NASA FIRMS VIIRS hotspots (when `NASA_FIRMS_MAP_KEY` set) |
| Predictions | `GET /api/v1/predictions/{station_id}` | None | 24h/48h/72h XGBoost forecast + confidence intervals + model metadata |
| Sources | `GET /api/v1/sources/{station_id}` | None | Sector breakdown (`ESTIMATED`) + methodology note |
| History | `GET /api/v1/history` | None | Daily/weekly/monthly/custom trends + station comparison |
| Alerts | `GET /api/v1/alerts` | Optional | Active & historical severity/forecast early warnings |
| Alert Settings | `GET / PUT /api/v1/alerts/settings` | Bearer | Per-user AQI threshold (50–500) and toggles |
| Recommendations | `GET /api/v1/recommendations` | Optional | Health-profile-personalized exposure & commute advice |
| Reports | `POST /api/v1/reports` | Bearer | Multipart form + image upload for citizen pollution reports |
| Reports | `GET /api/v1/reports` | Bearer | List user reports (`scope=mine`) or all (`scope=all` for authority) |
| Reports | `PATCH /api/v1/reports/{id}/status` | Authority | Update report status (`Submitted` -> `Under review` -> `Resolved`) |
| Notifications | `GET /api/v1/notifications`, `POST /api/v1/notifications/{id}/read`, `POST /api/v1/notifications/device-token` | Bearer | Alert inbox & FCM-ready device token registration |
| Authority | `GET /api/v1/authority/hotspots` | Authority | Ranked NCR hotspots, top sources, and report counts |
| Authority | `POST /api/v1/authority/what-if` | Authority | Linear sensitivity policy What-If estimator (`ESTIMATED`) |
