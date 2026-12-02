"""Seed canonical Delhi-NCR locations, monitoring stations, and demo accounts."""

from datetime import datetime, timedelta, timezone
from typing import Dict, List

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.security import hash_password
from app.models.entities import (
    Location,
    PollutionReport,
    ReportStatusHistory,
    Station,
    User,
    UserAlertSetting,
)

DELHI_NCR_STATIONS: List[Dict] = [
    {
        "station_code": "DL_ANAND_VIHAR",
        "station_name": "Anand Vihar DPCC",
        "area": "Anand Vihar",
        "city": "New Delhi",
        "zone": "East Delhi",
        "latitude": 28.6469,
        "longitude": 77.3160,
        "agency": "DPCC",
    },
    {
        "station_code": "DL_RK_PURAM",
        "station_name": "R.K. Puram DPCC",
        "area": "R.K. Puram",
        "city": "New Delhi",
        "zone": "South Delhi",
        "latitude": 28.5633,
        "longitude": 77.1869,
        "agency": "DPCC",
    },
    {
        "station_code": "DL_PUNJABI_BAGH",
        "station_name": "Punjabi Bagh DPCC",
        "area": "Punjabi Bagh",
        "city": "New Delhi",
        "zone": "West Delhi",
        "latitude": 28.6740,
        "longitude": 77.1310,
        "agency": "DPCC",
    },
    {
        "station_code": "DL_ITO",
        "station_name": "ITO CPCB",
        "area": "ITO",
        "city": "New Delhi",
        "zone": "Central Delhi",
        "latitude": 28.6286,
        "longitude": 77.2410,
        "agency": "CPCB",
    },
    {
        "station_code": "DL_ROHINI",
        "station_name": "Rohini DPCC",
        "area": "Rohini",
        "city": "New Delhi",
        "zone": "North West Delhi",
        "latitude": 28.7325,
        "longitude": 77.1199,
        "agency": "DPCC",
    },
    {
        "station_code": "DL_DWARKA_SEC8",
        "station_name": "Dwarka Sector 8 DPCC",
        "area": "Dwarka Sector 8",
        "city": "New Delhi",
        "zone": "South West Delhi",
        "latitude": 28.5710,
        "longitude": 77.0719,
        "agency": "DPCC",
    },
    {
        "station_code": "DL_IGI_T3",
        "station_name": "IGI Airport (T3) IMD",
        "area": "IGI Airport T3",
        "city": "New Delhi",
        "zone": "South West Delhi",
        "latitude": 28.5628,
        "longitude": 77.1180,
        "agency": "IMD",
    },
    {
        "station_code": "DL_BAWANA",
        "station_name": "Bawana DPCC",
        "area": "Bawana",
        "city": "New Delhi",
        "zone": "North Delhi",
        "latitude": 28.7762,
        "longitude": 77.0511,
        "agency": "DPCC",
    },
    {
        "station_code": "UP_NOIDA_SEC62",
        "station_name": "Noida Sector 62 IMD",
        "area": "Sector 62",
        "city": "Noida",
        "zone": "Gautam Buddha Nagar",
        "latitude": 28.6245,
        "longitude": 77.3577,
        "agency": "IMD",
    },
    {
        "station_code": "HR_GURUGRAM_SEC51",
        "station_name": "Sector 51 Gurugram HSPCB",
        "area": "Sector 51",
        "city": "Gurugram",
        "zone": "Gurugram NCR",
        "latitude": 28.4227,
        "longitude": 77.0667,
        "agency": "HSPCB",
    },
    {
        "station_code": "HR_FARIDABAD_SEC16A",
        "station_name": "Sector 16A Faridabad HSPCB",
        "area": "Sector 16A",
        "city": "Faridabad",
        "zone": "Faridabad NCR",
        "latitude": 28.4088,
        "longitude": 77.3099,
        "agency": "HSPCB",
    },
    {
        "station_code": "UP_GHAZIABAD_VASUNDHARA",
        "station_name": "Vasundhara Ghaziabad UPPCB",
        "area": "Vasundhara",
        "city": "Ghaziabad",
        "zone": "Ghaziabad NCR",
        "latitude": 28.6603,
        "longitude": 77.3573,
        "agency": "UPPCB",
    },
]


def ensure_seed_data(db: Session) -> None:
    """Idempotently seed Delhi-NCR locations, stations, and demo accounts."""
    default_location_id = None

    for item in DELHI_NCR_STATIONS:
        loc = db.scalar(
            select(Location).where(Location.name == item["area"], Location.city == item["city"])
        )
        if loc is None:
            loc = Location(
                name=item["area"],
                city=item["city"],
                zone=item["zone"],
                latitude=item["latitude"],
                longitude=item["longitude"],
            )
            db.add(loc)
            db.flush()

        if item["station_code"] == "DL_ITO":
            default_location_id = loc.id

        station = db.scalar(select(Station).where(Station.station_code == item["station_code"]))
        if station is None:
            station = Station(
                station_code=item["station_code"],
                name=item["station_name"],
                location_id=loc.id,
                latitude=item["latitude"],
                longitude=item["longitude"],
                agency=item["agency"],
                is_active=True,
            )
            db.add(station)

    db.flush()

    # Demo Citizen & Authority accounts for evaluation/viva
    citizen = db.scalar(select(User).where(User.email == "citizen@aira-ncr.in"))
    if citizen is None:
        citizen = User(
            email="citizen@aira-ncr.in",
            password_hash=hash_password("Citizen@123"),
            full_name="Aarav Sharma (Citizen Demo)",
            role="citizen",
            preferred_location_id=default_location_id,
            theme_mode="light",
        )
        db.add(citizen)
        db.flush()
        db.add(UserAlertSetting(user_id=citizen.id, aqi_threshold=200))

    authority = db.scalar(select(User).where(User.email == "authority@aira-ncr.in"))
    if authority is None:
        authority = User(
            email="authority@aira-ncr.in",
            password_hash=hash_password("Authority@123"),
            full_name="DPCC Control Officer (Authority Demo)",
            role="authority",
            preferred_location_id=default_location_id,
            theme_mode="light",
        )
        db.add(authority)
        db.flush()
        db.add(UserAlertSetting(user_id=authority.id, aqi_threshold=150))

    # Seed 2 sample citizen reports if none exist so Authority & Reporting trackers aren't empty on first boot
    existing_report = db.scalar(select(PollutionReport.id).limit(1))
    if existing_report is None:
        anand_loc = db.scalar(select(Location).where(Location.name == "Anand Vihar"))
        rohini_loc = db.scalar(select(Location).where(Location.name == "Rohini"))
        now = datetime.now(timezone.utc)

        r1 = PollutionReport(
            user_id=citizen.id,
            location_id=anand_loc.id if anand_loc else default_location_id,
            category="construction_dust",
            description="[DEMO SEED] Uncovered construction material & heavy truck dust near Anand Vihar ISBT corridor.",
            latitude=28.6475,
            longitude=77.3148,
            address_text="Near Anand Vihar ISBT, East Delhi",
            status="Under review",
            created_at=now - timedelta(hours=14),
            updated_at=now - timedelta(hours=6),
        )
        db.add(r1)
        db.flush()
        db.add(
            ReportStatusHistory(
                report_id=r1.id,
                status="Submitted",
                remark="Submitted via citizen app (Demo seed)",
                changed_by_user_id=citizen.id,
                changed_at=now - timedelta(hours=14),
            )
        )
        db.add(
            ReportStatusHistory(
                report_id=r1.id,
                status="Under review",
                remark="Assigned to East Delhi DPCC enforcement squad",
                changed_by_user_id=authority.id,
                changed_at=now - timedelta(hours=6),
            )
        )

        r2 = PollutionReport(
            user_id=citizen.id,
            location_id=rohini_loc.id if rohini_loc else default_location_id,
            category="waste_burning",
            description="[DEMO SEED] Open municipal waste burning reported alongside outer ring road service lane.",
            latitude=28.7311,
            longitude=77.1214,
            address_text="Rohini Sector 7 Service Lane, North West Delhi",
            status="Submitted",
            created_at=now - timedelta(hours=5),
            updated_at=now - timedelta(hours=5),
        )
        db.add(r2)
        db.flush()
        db.add(
            ReportStatusHistory(
                report_id=r2.id,
                status="Submitted",
                remark="Submitted via citizen app (Demo seed)",
                changed_by_user_id=citizen.id,
                changed_at=now - timedelta(hours=5),
            )
        )

    db.commit()
