"""Alert evaluation and early-warning generation engine."""

from datetime import datetime, timedelta, timezone
from typing import List, Optional

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models.entities import Alert, AqiReading, HealthProfile, Notification, Prediction, Station, User, UserAlertSetting
from app.services.aqi_calculator import classify_aqi


def get_effective_threshold(user: Optional[User], settings: Optional[UserAlertSetting], health: Optional[HealthProfile]) -> int:
    base = settings.aqi_threshold if settings else 200
    if health is None:
        return base
    # Stricter automatic safety threshold for sensitive groups
    if health.has_asthma or health.has_respiratory_condition or health.has_heart_condition:
        return min(base, 120)
    if health.is_outdoor_worker or health.has_child_or_elderly_at_home or health.age_group in ("child", "senior"):
        return min(base, 150)
    return base


def evaluate_station_alerts(db: Session) -> List[Alert]:
    """Generate active severity and forecast early-warning alerts from latest readings and ML predictions."""
    now = datetime.now(timezone.utc)
    stations = db.scalars(select(Station).where(Station.is_active.is_(True))).all()
    created_alerts: List[Alert] = []

    for station in stations:
        latest = db.scalar(
            select(AqiReading)
            .where(AqiReading.station_id == station.id)
            .order_by(AqiReading.measured_at.desc())
            .limit(1)
        )
        if latest and latest.aqi_value >= 250:
            existing = db.scalar(
                select(Alert).where(
                    Alert.station_id == station.id,
                    Alert.alert_type == "severity_spike",
                    Alert.created_at >= now - timedelta(hours=6),
                )
            )
            if existing is None:
                cat, _c, advisory = classify_aqi(latest.aqi_value)
                severity = "critical" if latest.aqi_value >= 350 else "high"
                alert = Alert(
                    station_id=station.id,
                    alert_type="severity_spike",
                    severity=severity,
                    title=f"{cat} Air Quality Alert — {station.name}",
                    message=f"Current AQI at {station.name} is {latest.aqi_value} ({cat}), driven by {latest.dominant_pollutant}.",
                    precaution_text=f"{advisory} Wear a certified N95/FFP2 mask outdoors and keep windows closed.",
                    aqi_value=latest.aqi_value,
                    data_label=latest.data_label,
                    is_active=True,
                    expires_at=now + timedelta(hours=12),
                )
                db.add(alert)
                created_alerts.append(alert)

        pred_24 = db.scalar(
            select(Prediction)
            .where(Prediction.station_id == station.id, Prediction.horizon_hours == 24)
            .order_by(Prediction.created_at.desc())
            .limit(1)
        )
        if pred_24 and pred_24.predicted_aqi >= 280:
            existing_fc = db.scalar(
                select(Alert).where(
                    Alert.station_id == station.id,
                    Alert.alert_type == "forecast_early_warning",
                    Alert.created_at >= now - timedelta(hours=12),
                )
            )
            if existing_fc is None:
                pred_cat, _c, _adv = classify_aqi(int(round(pred_24.predicted_aqi)))
                alert = Alert(
                    station_id=station.id,
                    alert_type="forecast_early_warning",
                    severity="high" if pred_24.predicted_aqi < 380 else "critical",
                    title=f"Early Warning: AQI expected to turn {pred_cat} tomorrow",
                    message=(
                        f"ML forecast for {station.name} projects AQI {int(round(pred_24.predicted_aqi))} "
                        f"({pred_cat}) in 24h (trend: {pred_24.trend})."
                    ),
                    precaution_text="Reschedule morning outdoor exercise, check air purifier filters, and plan indoor commute alternatives.",
                    aqi_value=int(round(pred_24.predicted_aqi)),
                    data_label="MODEL-PREDICTED",
                    is_active=True,
                    expires_at=now + timedelta(hours=24),
                )
                db.add(alert)
                created_alerts.append(alert)

    if created_alerts:
        db.flush()
        # Dispatch user notifications respecting each user's threshold
        users = db.scalars(select(User).where(User.is_active.is_(True))).all()
        for user in users:
            setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == user.id))
            health = db.scalar(select(HealthProfile).where(HealthProfile.user_id == user.id))
            threshold = get_effective_threshold(user, setting, health)
            for alert in created_alerts:
                if alert.aqi_value is not None and alert.aqi_value >= threshold:
                    db.add(
                        Notification(
                            user_id=user.id,
                            alert_id=alert.id,
                            title=alert.title,
                            body=alert.message,
                        )
                    )
        db.commit()
    return created_alerts
