"""External air quality, weather, and fire-hotspot ingestion service for Delhi-NCR."""

import logging
from datetime import datetime, timedelta, timezone
from typing import Any, Dict, List, Optional, Tuple

import httpx
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.models.entities import AqiReading, Prediction, Station, WeatherReading
from app.services.aqi_calculator import calculate_cpcb_aqi

logger = logging.getLogger(__name__)

# Fallback deterministic profiles (only used when offline/external APIs unreachable)
_DEMO_STATION_PROFILES: Dict[str, Dict[str, float]] = {
    "DL_ANAND_VIHAR": {"pm25": 168.0, "pm10": 310.0, "no2": 78.0, "so2": 18.0, "co": 2.4, "o3": 36.0},
    "DL_RK_PURAM": {"pm25": 118.0, "pm10": 215.0, "no2": 58.0, "so2": 14.0, "co": 1.6, "o3": 44.0},
    "DL_PUNJABI_BAGH": {"pm25": 142.0, "pm10": 258.0, "no2": 64.0, "so2": 16.0, "co": 1.9, "o3": 38.0},
    "DL_ITO": {"pm25": 135.0, "pm10": 244.0, "no2": 72.0, "so2": 17.0, "co": 2.1, "o3": 41.0},
    "DL_ROHINI": {"pm25": 152.0, "pm10": 274.0, "no2": 61.0, "so2": 15.0, "co": 1.8, "o3": 39.0},
    "DL_DWARKA_SEC8": {"pm25": 108.0, "pm10": 198.0, "no2": 49.0, "so2": 12.0, "co": 1.3, "o3": 47.0},
    "DL_IGI_T3": {"pm25": 96.0, "pm10": 184.0, "no2": 54.0, "so2": 11.0, "co": 1.2, "o3": 49.0},
    "DL_BAWANA": {"pm25": 161.0, "pm10": 292.0, "no2": 55.0, "so2": 19.0, "co": 2.0, "o3": 35.0},
    "UP_NOIDA_SEC62": {"pm25": 126.0, "pm10": 228.0, "no2": 56.0, "so2": 15.0, "co": 1.7, "o3": 42.0},
    "HR_GURUGRAM_SEC51": {"pm25": 102.0, "pm10": 192.0, "no2": 46.0, "so2": 12.0, "co": 1.3, "o3": 46.0},
    "HR_FARIDABAD_SEC16A": {"pm25": 129.0, "pm10": 236.0, "no2": 53.0, "so2": 16.0, "co": 1.6, "o3": 40.0},
    "UP_GHAZIABAD_VASUNDHARA": {"pm25": 154.0, "pm10": 284.0, "no2": 66.0, "so2": 20.0, "co": 2.2, "o3": 37.0},
}


def _parse_iso_utc(raw: str) -> datetime:
    dt = datetime.fromisoformat(raw.replace("Z", "+00:00"))
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


def _fetch_openaq_measurements(stations: List[Station], api_key: str) -> Dict[int, Dict[str, Any]]:
    """Optional OpenAQ v3 lookup when OPENAQ_API_KEY is configured."""
    if not api_key:
        return {}
    results: Dict[int, Dict[str, Any]] = {}
    headers = {"X-API-Key": api_key}
    try:
        with httpx.Client(timeout=10.0, headers=headers) as client:
            resp = client.get(
                "https://api.openaq.org/v3/locations",
                params={"coordinates": "28.6139,77.2090", "radius": 25000, "limit": 25},
            )
            if resp.status_code != 200:
                logger.warning("OpenAQ returned status %s", resp.status_code)
                return {}
            # Mapping external locations by proximity can be added here when key is active
            logger.info("OpenAQ reachable (%s locations found)", len(resp.json().get("results", [])))
    except Exception as exc:
        logger.warning("OpenAQ fetch failed: %s", exc)
    return results


def _fetch_open_meteo_batch(stations: List[Station], include_past_days: int = 3) -> Tuple[List[Dict], List[Dict]]:
    lats = ",".join(f"{s.latitude:.4f}" for s in stations)
    lons = ",".join(f"{s.longitude:.4f}" for s in stations)

    aq_url = "https://air-quality-api.open-meteo.com/v1/air-quality"
    wx_url = "https://api.open-meteo.com/v1/forecast"

    with httpx.Client(timeout=15.0) as client:
        aq_resp = client.get(
            aq_url,
            params={
                "latitude": lats,
                "longitude": lons,
                "current": "pm2_5,pm10,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide,ozone",
                "hourly": "pm2_5,pm10,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide,ozone",
                "past_days": include_past_days,
                "forecast_days": 1,
                "timezone": "GMT",
            },
        )
        aq_resp.raise_for_status()
        aq_payload = aq_resp.json()

        wx_resp = client.get(
            wx_url,
            params={
                "latitude": lats,
                "longitude": lons,
                "current": "temperature_2m,relative_humidity_2m,wind_speed_10m,wind_direction_10m,surface_pressure",
                "hourly": "temperature_2m,relative_humidity_2m,wind_speed_10m,wind_direction_10m,surface_pressure",
                "past_days": include_past_days,
                "forecast_days": 1,
                "timezone": "GMT",
            },
        )
        wx_resp.raise_for_status()
        wx_payload = wx_resp.json()

    aq_list = aq_payload if isinstance(aq_payload, list) else [aq_payload]
    wx_list = wx_payload if isinstance(wx_payload, list) else [wx_payload]
    return aq_list, wx_list


def _insert_aqi_reading(
    db: Session,
    station_id: int,
    measured_at: datetime,
    pm25: Optional[float],
    pm10: Optional[float],
    no2: Optional[float],
    so2: Optional[float],
    co_mg_m3: Optional[float],
    o3: Optional[float],
    data_label: str,
    source_name: str,
    is_demo: bool,
) -> Optional[AqiReading]:
    existing = db.scalar(
        select(AqiReading).where(
            AqiReading.station_id == station_id,
            AqiReading.measured_at == measured_at,
        )
    )
    if existing is not None:
        return None

    res = calculate_cpcb_aqi(
        pm25=pm25,
        pm10=pm10,
        no2=no2,
        so2=so2,
        co_mg_m3=co_mg_m3,
        o3=o3,
    )
    reading = AqiReading(
        station_id=station_id,
        measured_at=measured_at,
        ingested_at=datetime.now(timezone.utc),
        aqi_value=res.aqi,
        aqi_category=res.category,
        dominant_pollutant=res.dominant_pollutant,
        pm25=pm25,
        pm10=pm10,
        no2=no2,
        so2=so2,
        co=co_mg_m3,
        o3=o3,
        is_cpcb_valid=res.is_cpcb_valid,
        data_label=data_label,
        source_name=source_name,
        is_demo=is_demo,
    )
    db.add(reading)
    return reading


def _insert_weather_reading(
    db: Session,
    station_id: int,
    measured_at: datetime,
    temp_c: Optional[float],
    humidity_pct: Optional[float],
    wind_speed: Optional[float],
    wind_dir: Optional[float],
    pressure: Optional[float],
    data_label: str,
    source_name: str,
) -> Optional[WeatherReading]:
    existing = db.scalar(
        select(WeatherReading).where(
            WeatherReading.station_id == station_id,
            WeatherReading.measured_at == measured_at,
        )
    )
    if existing is not None:
        return None
    wx = WeatherReading(
        station_id=station_id,
        measured_at=measured_at,
        temperature_c=temp_c,
        humidity_pct=humidity_pct,
        wind_speed_kmh=wind_speed,
        wind_direction_deg=wind_dir,
        pressure_hpa=pressure,
        data_label=data_label,
        source_name=source_name,
    )
    db.add(wx)
    return wx


def _backfill_prediction_errors(db: Session) -> int:
    """Compare past predictions against observed station readings to track actual error."""
    now = datetime.now(timezone.utc)
    pending = db.scalars(
        select(Prediction).where(Prediction.actual_aqi.is_(None), Prediction.target_timestamp <= now)
    ).all()
    updated = 0
    for pred in pending:
        window_start = pred.target_timestamp - timedelta(hours=2)
        window_end = pred.target_timestamp + timedelta(hours=2)
        actual = db.scalar(
            select(AqiReading)
            .where(
                AqiReading.station_id == pred.station_id,
                AqiReading.measured_at >= window_start,
                AqiReading.measured_at <= window_end,
            )
            .order_by(AqiReading.measured_at.desc())
            .limit(1)
        )
        if actual is not None:
            pred.actual_aqi = actual.aqi_value
            pred.absolute_error = round(abs(pred.predicted_aqi - float(actual.aqi_value)), 2)
            updated += 1
    return updated


def ingest_latest_data(db: Session, backfill_history: bool = False) -> Dict[str, Any]:
    """Ingest live readings from Open-Meteo (and optional CPCB/OpenAQ), falling back to labeled demo only if offline."""
    settings = get_settings()
    stations = db.scalars(select(Station).where(Station.is_active.is_(True)).order_by(Station.id)).all()
    if not stations:
        return {"ingested_aqi": 0, "ingested_weather": 0, "mode": "no_stations"}

    reading_count = db.scalar(select(func.count(AqiReading.id))) or 0
    need_history = backfill_history or reading_count < len(stations) * 12

    ingested_aqi = 0
    ingested_weather = 0
    mode = "open_meteo_live"

    # Optional OpenAQ probe if key set
    _fetch_openaq_measurements(stations, settings.openaq_api_key)

    try:
        aq_list, wx_list = _fetch_open_meteo_batch(stations, include_past_days=3 if need_history else 0)
        now = datetime.now(timezone.utc)

        for idx, station in enumerate(stations):
            aq_item = aq_list[idx] if idx < len(aq_list) else {}
            wx_item = wx_list[idx] if idx < len(wx_list) else {}

            cur_aq = aq_item.get("current", {})
            cur_wx = wx_item.get("current", {})

            if cur_aq and cur_aq.get("time"):
                ts = _parse_iso_utc(cur_aq["time"])
                co_ug = cur_aq.get("carbon_monoxide")
                co_mg = round(co_ug / 1000.0, 3) if co_ug is not None else None
                if _insert_aqi_reading(
                    db=db,
                    station_id=station.id,
                    measured_at=ts,
                    pm25=cur_aq.get("pm2_5"),
                    pm10=cur_aq.get("pm10"),
                    no2=cur_aq.get("nitrogen_dioxide"),
                    so2=cur_aq.get("sulphur_dioxide"),
                    co_mg_m3=co_mg,
                    o3=cur_aq.get("ozone"),
                    data_label="ESTIMATED",
                    source_name="Open-Meteo CAMS",
                    is_demo=False,
                ):
                    ingested_aqi += 1

            if cur_wx and cur_wx.get("time"):
                wx_ts = _parse_iso_utc(cur_wx["time"])
                if _insert_weather_reading(
                    db=db,
                    station_id=station.id,
                    measured_at=wx_ts,
                    temp_c=cur_wx.get("temperature_2m"),
                    humidity_pct=cur_wx.get("relative_humidity_2m"),
                    wind_speed=cur_wx.get("wind_speed_10m"),
                    wind_dir=cur_wx.get("wind_direction_10m"),
                    pressure=cur_wx.get("surface_pressure"),
                    data_label="ESTIMATED",
                    source_name="Open-Meteo Weather",
                ):
                    ingested_weather += 1

            if need_history:
                hourly_aq = aq_item.get("hourly", {})
                hourly_wx = wx_item.get("hourly", {})
                times = hourly_aq.get("time", [])
                for h_idx, raw_t in enumerate(times):
                    h_ts = _parse_iso_utc(raw_t)
                    if h_ts > now:
                        continue
                    # Store every 3 hours for compact 72h backfill + last 6 hours hourly
                    if h_ts < now - timedelta(hours=6) and h_ts.hour % 3 != 0:
                        continue
                    co_ug_h = hourly_aq.get("carbon_monoxide", [None])[h_idx]
                    co_mg_h = round(co_ug_h / 1000.0, 3) if co_ug_h is not None else None
                    if _insert_aqi_reading(
                        db=db,
                        station_id=station.id,
                        measured_at=h_ts,
                        pm25=hourly_aq.get("pm2_5", [None])[h_idx],
                        pm10=hourly_aq.get("pm10", [None])[h_idx],
                        no2=hourly_aq.get("nitrogen_dioxide", [None])[h_idx],
                        so2=hourly_aq.get("sulphur_dioxide", [None])[h_idx],
                        co_mg_m3=co_mg_h,
                        o3=hourly_aq.get("ozone", [None])[h_idx],
                        data_label="ESTIMATED",
                        source_name="Open-Meteo CAMS",
                        is_demo=False,
                    ):
                        ingested_aqi += 1

                wx_times = hourly_wx.get("time", [])
                for w_idx, raw_wt in enumerate(wx_times):
                    w_ts = _parse_iso_utc(raw_wt)
                    if w_ts > now:
                        continue
                    if w_ts < now - timedelta(hours=6) and w_ts.hour % 3 != 0:
                        continue
                    if _insert_weather_reading(
                        db=db,
                        station_id=station.id,
                        measured_at=w_ts,
                        temp_c=hourly_wx.get("temperature_2m", [None])[w_idx],
                        humidity_pct=hourly_wx.get("relative_humidity_2m", [None])[w_idx],
                        wind_speed=hourly_wx.get("wind_speed_10m", [None])[w_idx],
                        wind_dir=hourly_wx.get("wind_direction_10m", [None])[w_idx],
                        pressure=hourly_wx.get("surface_pressure", [None])[w_idx],
                        data_label="ESTIMATED",
                        source_name="Open-Meteo Weather",
                    ):
                        ingested_weather += 1

        db.flush()
        _backfill_prediction_errors(db)
        db.commit()
        return {"ingested_aqi": ingested_aqi, "ingested_weather": ingested_weather, "mode": mode}

    except Exception as exc:
        logger.warning("External live ingestion unavailable (%s). Using labeled DEMO fallback.", exc)
        db.rollback()
        mode = "demo_fallback"
        now = datetime.now(timezone.utc).replace(minute=0, second=0, microsecond=0)

        for station in stations:
            base = _DEMO_STATION_PROFILES.get(
                station.station_code,
                {"pm25": 120.0, "pm10": 220.0, "no2": 55.0, "so2": 14.0, "co": 1.6, "o3": 40.0},
            )
            offsets = [0, -3, -6, -12, -24, -48] if need_history else [0]
            for h_off in offsets:
                ts = now + timedelta(hours=h_off)
                diurnal = 1.0 + (0.12 if ts.hour in (7, 8, 9, 20, 21, 22) else -0.06)
                if _insert_aqi_reading(
                    db=db,
                    station_id=station.id,
                    measured_at=ts,
                    pm25=round(base["pm25"] * diurnal, 1),
                    pm10=round(base["pm10"] * diurnal, 1),
                    no2=round(base["no2"] * diurnal, 1),
                    so2=round(base["so2"], 1),
                    co_mg_m3=round(base["co"] * diurnal, 2),
                    o3=round(base["o3"], 1),
                    data_label="ESTIMATED",
                    source_name="Offline Demo Fallback",
                    is_demo=True,
                ):
                    ingested_aqi += 1
                if _insert_weather_reading(
                    db=db,
                    station_id=station.id,
                    measured_at=ts,
                    temp_c=23.5,
                    humidity_pct=62.0,
                    wind_speed=6.5,
                    wind_dir=295.0,
                    pressure=1014.0,
                    data_label="ESTIMATED",
                    source_name="Offline Demo Fallback",
                ):
                    ingested_weather += 1

        db.commit()
        return {"ingested_aqi": ingested_aqi, "ingested_weather": ingested_weather, "mode": mode}


def fetch_fire_hotspots() -> Dict[str, Any]:
    """Fetch NASA FIRMS active fire hotspots around NCR/Punjab/Haryana upwind corridor if key is configured."""
    settings = get_settings()
    if not settings.nasa_firms_map_key:
        return {
            "status": "KEY_NOT_CONFIGURED",
            "data_label": "ESTIMATED",
            "note": "NASA_FIRMS_MAP_KEY is not configured. Showing 0 live satellite hotspots; set NASA_FIRMS_MAP_KEY to enable VIIRS NRT fire detection.",
            "hotspots": [],
        }

    # Bounding box covering Delhi-NCR + Haryana/Punjab upwind stubble corridor
    url = (
        f"https://firms.modaps.eosdis.nasa.gov/api/area/csv/"
        f"{settings.nasa_firms_map_key}/VIIRS_SNPP_NRT/74.0,27.5,78.5,31.8/2"
    )
    try:
        with httpx.Client(timeout=12.0) as client:
            resp = client.get(url)
            resp.raise_for_status()
            lines = [line.strip() for line in resp.text.splitlines() if line.strip()]
            if len(lines) <= 1:
                return {
                    "status": "OK",
                    "data_label": "MEASURED",
                    "note": "Live NASA FIRMS VIIRS_SNPP_NRT feed (last 48h).",
                    "hotspots": [],
                }
            headers = lines[0].split(",")
            lat_i = headers.index("latitude")
            lon_i = headers.index("longitude")
            frp_i = headers.index("frp") if "frp" in headers else -1
            date_i = headers.index("acq_date") if "acq_date" in headers else -1
            hotspots = []
            for row in lines[1:80]:
                cols = row.split(",")
                hotspots.append(
                    {
                        "latitude": float(cols[lat_i]),
                        "longitude": float(cols[lon_i]),
                        "frp_mw": float(cols[frp_i]) if frp_i >= 0 and cols[frp_i] else 0.0,
                        "acq_date": cols[date_i] if date_i >= 0 else "",
                        "data_label": "MEASURED",
                    }
                )
            return {
                "status": "OK",
                "data_label": "MEASURED",
                "note": "Live NASA FIRMS VIIRS_SNPP_NRT satellite detections (last 48h).",
                "hotspots": hotspots,
            }
    except Exception as exc:
        logger.warning("NASA FIRMS request failed: %s", exc)
        return {
            "status": "UNAVAILABLE",
            "data_label": "ESTIMATED",
            "note": f"NASA FIRMS feed temporarily unavailable ({exc}).",
            "hotspots": [],
        }
