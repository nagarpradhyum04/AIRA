"""Authority / Policy control-support analytics and What-If ESTIMATE simulator."""

from typing import Any, Dict, List

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.models.entities import AqiReading, Location, PollutionReport, SourceContribution, Station
from app.services.aqi_calculator import classify_aqi
from app.services.source_analyzer import compute_source_contribution


def get_ranked_hotspots(db: Session) -> List[Dict[str, Any]]:
    stations = db.scalars(select(Station).where(Station.is_active.is_(True))).all()
    hotspots: List[Dict[str, Any]] = []

    for station in stations:
        latest_aqi = db.scalar(
            select(AqiReading)
            .where(AqiReading.station_id == station.id)
            .order_by(AqiReading.measured_at.desc())
            .limit(1)
        )
        if latest_aqi is None:
            continue

        loc = db.get(Location, station.location_id)
        latest_src = db.scalar(
            select(SourceContribution)
            .where(SourceContribution.station_id == station.id)
            .order_by(SourceContribution.computed_at.desc())
            .limit(1)
        )
        if latest_src is None:
            latest_src = compute_source_contribution(db, station, latest_aqi, None)

        report_count = db.scalar(
            select(func.count(PollutionReport.id)).where(PollutionReport.location_id == station.location_id)
        ) or 0

        shares = {
            "Vehicles": latest_src.vehicles_pct,
            "Industry": latest_src.industry_pct,
            "Construction & Road Dust": latest_src.construction_dust_pct,
            "Biomass & Stubble Burning": latest_src.biomass_stubble_pct,
            "Others": latest_src.others_pct,
        }
        top_source = max(shares, key=lambda k: shares[k])

        hotspots.append(
            {
                "station_id": station.id,
                "station_code": station.station_code,
                "station_name": station.name,
                "area": loc.name if loc else station.name,
                "city": loc.city if loc else "Delhi-NCR",
                "aqi_value": latest_aqi.aqi_value,
                "aqi_category": latest_aqi.aqi_category,
                "dominant_pollutant": latest_aqi.dominant_pollutant,
                "top_estimated_source": top_source,
                "top_source_pct": shares[top_source],
                "source_shares": shares,
                "citizen_report_count": int(report_count),
                "data_label": latest_aqi.data_label,
                "source_data_label": "ESTIMATED",
            }
        )

    hotspots.sort(key=lambda item: (item["aqi_value"], item["citizen_report_count"]), reverse=True)
    for rank, item in enumerate(hotspots, start=1):
        item["rank"] = rank
    return hotspots


def simulate_what_if(
    db: Session,
    *,
    station_id: int,
    vehicle_reduction_pct: float,
    construction_dust_reduction_pct: float,
    industry_reduction_pct: float,
    biomass_reduction_pct: float,
) -> Dict[str, Any]:
    station = db.get(Station, station_id)
    if station is None:
        raise ValueError("Station not found")

    latest_aqi = db.scalar(
        select(AqiReading)
        .where(AqiReading.station_id == station.id)
        .order_by(AqiReading.measured_at.desc())
        .limit(1)
    )
    baseline_aqi = float(latest_aqi.aqi_value if latest_aqi else 220.0)

    latest_src = db.scalar(
        select(SourceContribution)
        .where(SourceContribution.station_id == station.id)
        .order_by(SourceContribution.computed_at.desc())
        .limit(1)
    )
    if latest_src is None:
        latest_src = compute_source_contribution(db, station, latest_aqi, None)

    # Linear sensitivity estimate: fractional reduction in each source's weighted contribution
    weighted_reduction_pct = (
        (latest_src.vehicles_pct / 100.0) * (vehicle_reduction_pct / 100.0)
        + (latest_src.construction_dust_pct / 100.0) * (construction_dust_reduction_pct / 100.0)
        + (latest_src.industry_pct / 100.0) * (industry_reduction_pct / 100.0)
        + (latest_src.biomass_stubble_pct / 100.0) * (biomass_reduction_pct / 100.0)
    )
    # Apply 0.85 regional background dampening (transboundary pollution persists even with local curbs)
    effective_drop_ratio = min(0.75, weighted_reduction_pct * 0.85)
    projected_aqi = max(20.0, round(baseline_aqi * (1.0 - effective_drop_ratio), 1))
    projected_cat, color_hex, _adv = classify_aqi(int(round(projected_aqi)))

    return {
        "station_id": station.id,
        "station_name": station.name,
        "baseline_aqi": int(round(baseline_aqi)),
        "baseline_category": latest_aqi.aqi_category if latest_aqi else classify_aqi(int(round(baseline_aqi)))[0],
        "estimated_projected_aqi": projected_aqi,
        "estimated_projected_category": projected_cat,
        "estimated_color_hex": color_hex,
        "estimated_aqi_reduction": round(baseline_aqi - projected_aqi, 1),
        "estimated_reduction_pct": round(effective_drop_ratio * 100.0, 1),
        "data_label": "ESTIMATED",
        "disclaimer": (
            "ESTIMATE ONLY (Linear Source-Weighted Sensitivity Model with 15% transboundary background floor). "
            "Actual atmospheric response depends on meteorology and regional NCR compliance."
        ),
    }
