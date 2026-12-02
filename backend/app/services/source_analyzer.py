"""Transparent ESTIMATED source-apportionment analyzer for Delhi-NCR."""

from datetime import datetime, timezone
from typing import Optional

from sqlalchemy.orm import Session

from app.models.entities import AqiReading, SourceContribution, Station, WeatherReading

METHODOLOGY_NOTE = (
    "ESTIMATED using multi-pollutant ratio heuristics (PM2.5/PM10 fine-to-coarse fraction, "
    "NO2 & CO combustion signature, SO2 industrial signature), meteorological dispersion "
    "(wind speed & seasonal inversion/stubble window), and NASA FIRMS hotspot count when active. "
    "True receptor speciation (CMB/PMF) requires lab filter chemical composition."
)


def compute_source_contribution(
    db: Session,
    station: Station,
    reading: Optional[AqiReading],
    weather: Optional[WeatherReading],
    fire_hotspot_count: int = 0,
) -> SourceContribution:
    """Estimate sector shares summing cleanly to 100.0% based on observed pollutant ratios."""
    pm25 = reading.pm25 if reading and reading.pm25 is not None else 110.0
    pm10 = reading.pm10 if reading and reading.pm10 is not None else 210.0
    no2 = reading.no2 if reading and reading.no2 is not None else 52.0
    so2 = reading.so2 if reading and reading.so2 is not None else 14.0
    co = reading.co if reading and reading.co is not None else 1.5
    wind_speed = weather.wind_speed_kmh if weather and weather.wind_speed_kmh is not None else 8.0

    # Coarse dust dominance -> higher PM10 relative to PM2.5
    coarse_ratio = max(0.0, (pm10 - pm25) / max(pm10, 1.0))
    fine_ratio = min(1.0, pm25 / max(pm10, 1.0))

    # Vehicle score driven by NO2 + CO
    vehicle_score = 22.0 + min(20.0, no2 * 0.22 + co * 3.5)

    # Construction & road dust score driven by coarse fraction & wind resuspension
    dust_score = 16.0 + min(24.0, coarse_ratio * 34.0 + max(0.0, wind_speed - 8.0) * 0.6)

    # Industry score driven by SO2 & industrial corridor proxy (Bawana, Faridabad, Ghaziabad, Anand Vihar)
    industrial_bonus = 6.0 if station.station_code in {
        "DL_BAWANA",
        "HR_FARIDABAD_SEC16A",
        "UP_GHAZIABAD_VASUNDHARA",
        "DL_ANAND_VIHAR",
    } else 0.0
    industry_score = 11.0 + min(18.0, so2 * 0.55) + industrial_bonus

    # Biomass & stubble burning: seasonal Oct-Dec + fine PM2.5/PM10 ratio + FIRMS hotspot count
    month = datetime.now(timezone.utc).month
    stubble_season_boost = 10.0 if month in (10, 11, 12, 1) else 2.0
    fire_boost = min(16.0, fire_hotspot_count * 0.5)
    biomass_score = 8.0 + stubble_season_boost + min(12.0, fine_ratio * 14.0) + fire_boost

    others_score = 8.0

    total = vehicle_score + dust_score + industry_score + biomass_score + others_score
    vehicles_pct = round(vehicle_score / total * 100.0, 1)
    industry_pct = round(industry_score / total * 100.0, 1)
    dust_pct = round(dust_score / total * 100.0, 1)
    biomass_pct = round(biomass_score / total * 100.0, 1)
    others_pct = round(100.0 - (vehicles_pct + industry_pct + dust_pct + biomass_pct), 1)

    record = SourceContribution(
        station_id=station.id,
        computed_at=datetime.now(timezone.utc),
        vehicles_pct=vehicles_pct,
        industry_pct=industry_pct,
        construction_dust_pct=dust_pct,
        biomass_stubble_pct=biomass_pct,
        others_pct=max(0.0, others_pct),
        data_label="ESTIMATED",
        methodology_note=METHODOLOGY_NOTE,
        fire_hotspot_count=fire_hotspot_count,
    )
    db.add(record)
    db.flush()
    return record
