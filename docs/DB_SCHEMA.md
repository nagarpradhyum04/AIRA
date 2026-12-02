# Database Schema & Entity-Relationship Architecture

The AIRA database stores users, personalized health/alert preferences, Delhi-NCR spatial locations & monitoring stations, time-series AQI & meteorological readings, XGBoost predictions (with actual-vs-predicted error tracking), source apportionment estimates, alerts, citizen pollution reports with images and status audit trails, notifications, and FCM device tokens.

## Entity-Relationship Diagram

```mermaid
erDiagram
    locations ||--o{ stations : contains
    locations ||--o{ users : preferred_by
    locations ||--o{ pollution_reports : near
    users ||--o| health_profiles : has
    users ||--o| user_alert_settings : configures
    users ||--o{ pollution_reports : submits
    users ||--o{ notifications : receives
    users ||--o{ device_tokens : registers
    stations ||--o{ aqi_readings : records
    stations ||--o{ weather_readings : records
    stations ||--o{ predictions : forecasts
    stations ||--o{ source_contributions : apportions
    stations ||--o{ alerts : triggers
    alerts ||--o{ notifications : generates
    pollution_reports ||--o{ report_images : attaches
    pollution_reports ||--o{ report_status_history : tracks
```

## Table Summary (15 Core Tables)

1. **`users`**: Authenticated accounts (`citizen` or `authority`), Argon2id password hashes, preferred location FK, units, theme (`light`/`dark`/`system`).
2. **`health_profiles`**: Optional 1:1 user health sensitivity profile (age group, asthma, respiratory, heart condition, outdoor worker, child/elderly at home). Deleted cleanly via API or cascade.
3. **`locations`**: Canonical Delhi-NCR areas/cities/zones (`Delhi`, `Noida`, `Gurugram`, `Faridabad`, `Ghaziabad`) with `(name, city)` unique constraint.
4. **`stations`**: Monitoring stations (`station_code` unique) linked to `locations` with lat/lon and managing agency (`CPCB`, `DPCC`, `UPPCB`, `HSPCB`).
5. **`aqi_readings`**: Time-series pollutant concentrations (`pm25`, `pm10`, `no2`, `so2`, `co`, `o3`), computed CPCB AQI value, category, dominant pollutant, `is_cpcb_valid`, `data_label` (`MEASURED`/`ESTIMATED`), `source_name`, and `is_demo` flag. Indexed by `(station_id, measured_at)`.
6. **`weather_readings`**: Time-series meteorology (`temperature_c`, `humidity_pct`, `wind_speed_kmh`, `wind_direction_deg`, `pressure_hpa`) indexed by `(station_id, measured_at)`.
7. **`predictions`**: 24h, 48h, and 72h forecasts with confidence bounds, trend, `model_name`, `model_version`, `last_trained_at`, `input_timestamp`, `is_placeholder_baseline`, and backfill columns (`actual_aqi`, `absolute_error`) for ongoing model validation.
8. **`source_contributions`**: Estimated percentage breakdown (`vehicles_pct`, `industry_pct`, `construction_dust_pct`, `biomass_stubble_pct`, `others_pct`), `fire_hotspot_count`, `data_label`, and `methodology_note`.
9. **`alerts`**: Active and historical severity/forecast/location alerts with `precaution_text`.
10. **`user_alert_settings`**: Per-user AQI threshold (`50–500`), forecast warning toggle, location alert toggle, local/push notification toggles.
11. **`pollution_reports`**: Citizen-submitted incidents (`waste_burning`, `industrial_smoke`, `construction_dust`, `road_dust`, `other`), coordinates, description, and lifecycle status (`Submitted`, `Under review`, `Resolved`).
12. **`report_images`**: Uploaded photo metadata linked to `pollution_reports`.
13. **`report_status_history`**: Immutable audit trail of report status transitions (`Submitted` -> `Under review` -> `Resolved`) with remarks and acting authority user ID.
14. **`notifications`**: User-specific alert/status inbox with `is_read` state.
15. **`device_tokens`**: FCM-ready device push tokens per user/platform.

## Migrations & PostgreSQL Compatibility
- Managed via Alembic (`backend/alembic`).
- Local development defaults to SQLite (`PRAGMA foreign_keys=ON`); setting `DATABASE_URL=postgresql+psycopg://...` switches directly to PostgreSQL.
