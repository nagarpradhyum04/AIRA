import uuid
from pathlib import Path
from typing import List, Optional

from fastapi import APIRouter, Depends, File, Form, Query, UploadFile, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user, get_optional_user, require_authority_user
from app.core.config import get_settings
from app.core.database import get_db
from app.core.errors import AppException
from app.models.entities import (
    Alert,
    DeviceToken,
    HealthProfile,
    Location,
    Notification,
    PollutionReport,
    ReportImage,
    ReportStatusHistory,
    Station,
    User,
    UserAlertSetting,
)
from app.schemas.all import (
    AlertItem,
    AlertSettingsRequest,
    AlertSettingsResponse,
    DeviceTokenRequest,
    NotificationItem,
    ReportItem,
    ReportStatusHistoryItem,
    UpdateReportStatusRequest,
    WhatIfRequest,
)
from app.services.alert_engine import evaluate_station_alerts, get_effective_threshold
from app.services.authority_service import get_ranked_hotspots, simulate_what_if

router = APIRouter(tags=["Alerts, Notifications, Reports & Authority"])

ALLOWED_IMAGE_TYPES = {"image/jpeg", "image/jpg", "image/png", "image/webp"}
VALID_CATEGORIES = {"waste_burning", "industrial_smoke", "construction_dust", "road_dust", "other"}


def _to_report_item(db: Session, report: PollutionReport) -> ReportItem:
    reporter = db.get(User, report.user_id)
    return ReportItem(
        id=report.id,
        user_id=report.user_id,
        reporter_name=reporter.full_name if reporter else "Citizen",
        location_id=report.location_id,
        category=report.category,
        description=report.description,
        latitude=report.latitude,
        longitude=report.longitude,
        address_text=report.address_text,
        status=report.status,
        image_urls=[f"/uploads/{Path(img.file_path).name}" for img in report.images],
        status_history=[
            ReportStatusHistoryItem(status=h.status, remark=h.remark, changed_at=h.changed_at)
            for h in report.status_history
        ],
        created_at=report.created_at,
        updated_at=report.updated_at,
    )


# ---------- Alerts ----------
@router.get("/alerts", response_model=List[AlertItem])
def list_alerts(
    active_only: bool = Query(default=False),
    current_user: Optional[User] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    stmt = select(Alert).order_by(Alert.created_at.desc()).limit(50)
    if active_only:
        stmt = select(Alert).where(Alert.is_active.is_(True)).order_by(Alert.created_at.desc()).limit(50)
    alerts = db.scalars(stmt).all()
    if not alerts:
        evaluate_station_alerts(db)
        alerts = db.scalars(stmt).all()

    threshold = 0
    if current_user is not None and active_only:
        setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == current_user.id))
        health = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
        threshold = get_effective_threshold(current_user, setting, health)

    result: List[AlertItem] = []
    for a in alerts:
        if active_only and threshold > 0 and a.aqi_value is not None and a.aqi_value < threshold:
            continue
        st = db.get(Station, a.station_id) if a.station_id else None
        result.append(
            AlertItem(
                id=a.id,
                station_id=a.station_id,
                station_name=st.name if st else "Delhi-NCR",
                alert_type=a.alert_type,
                severity=a.severity,
                title=a.title,
                message=a.message,
                precaution_text=a.precaution_text,
                aqi_value=a.aqi_value,
                data_label=a.data_label,
                is_active=a.is_active,
                created_at=a.created_at,
            )
        )
    return result


@router.get("/alerts/settings", response_model=AlertSettingsResponse)
def get_alert_settings(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == current_user.id))
    if setting is None:
        setting = UserAlertSetting(user_id=current_user.id, aqi_threshold=200)
        db.add(setting)
        db.commit()
        db.refresh(setting)
    health = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
    return AlertSettingsResponse(
        aqi_threshold=setting.aqi_threshold,
        enable_forecast_warnings=setting.enable_forecast_warnings,
        enable_location_alerts=setting.enable_location_alerts,
        enable_local_notifications=setting.enable_local_notifications,
        enable_push_notifications=setting.enable_push_notifications,
        effective_threshold=get_effective_threshold(current_user, setting, health),
        updated_at=setting.updated_at,
    )


@router.put("/alerts/settings", response_model=AlertSettingsResponse)
def update_alert_settings(
    payload: AlertSettingsRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == current_user.id))
    if setting is None:
        setting = UserAlertSetting(user_id=current_user.id)
        db.add(setting)
    setting.aqi_threshold = payload.aqi_threshold
    setting.enable_forecast_warnings = payload.enable_forecast_warnings
    setting.enable_location_alerts = payload.enable_location_alerts
    setting.enable_local_notifications = payload.enable_local_notifications
    setting.enable_push_notifications = payload.enable_push_notifications
    db.commit()
    db.refresh(setting)

    health = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
    return AlertSettingsResponse(
        aqi_threshold=setting.aqi_threshold,
        enable_forecast_warnings=setting.enable_forecast_warnings,
        enable_location_alerts=setting.enable_location_alerts,
        enable_local_notifications=setting.enable_local_notifications,
        enable_push_notifications=setting.enable_push_notifications,
        effective_threshold=get_effective_threshold(current_user, setting, health),
        updated_at=setting.updated_at,
    )


# ---------- Notifications & Device Tokens ----------
@router.get("/notifications", response_model=List[NotificationItem])
def list_notifications(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    items = db.scalars(
        select(Notification)
        .where(Notification.user_id == current_user.id)
        .order_by(Notification.created_at.desc())
        .limit(50)
    ).all()
    return [
        NotificationItem(
            id=n.id,
            alert_id=n.alert_id,
            title=n.title,
            body=n.body,
            is_read=n.is_read,
            created_at=n.created_at,
        )
        for n in items
    ]


@router.post("/notifications/{notification_id}/read")
def mark_notification_read(
    notification_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    n = db.get(Notification, notification_id)
    if n is None or n.user_id != current_user.id:
        raise AppException(status.HTTP_404_NOT_FOUND, "NOTIFICATION_NOT_FOUND", "Notification not found")
    n.is_read = True
    db.commit()
    return {"status": "read"}


@router.post("/notifications/device-token")
def register_device_token(
    payload: DeviceTokenRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    existing = db.scalar(select(DeviceToken).where(DeviceToken.token == payload.token))
    if existing is None:
        db.add(DeviceToken(user_id=current_user.id, token=payload.token, platform=payload.platform))
    else:
        existing.user_id = current_user.id
        existing.platform = payload.platform
        existing.is_active = True
    db.commit()
    return {"status": "registered"}


# ---------- Pollution Reports ----------
@router.post("/reports", response_model=ReportItem, status_code=status.HTTP_201_CREATED)
async def create_report(
    category: str = Form(...),
    description: str = Form(...),
    latitude: float = Form(...),
    longitude: float = Form(...),
    address_text: Optional[str] = Form(default=None),
    location_id: Optional[int] = Form(default=None),
    image: Optional[UploadFile] = File(default=None),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if category not in VALID_CATEGORIES:
        raise AppException(
            status.HTTP_422_UNPROCESSABLE_ENTITY,
            "INVALID_CATEGORY",
            f"Category must be one of {sorted(VALID_CATEGORIES)}",
        )
    if len(description.strip()) < 5:
        raise AppException(
            status.HTTP_422_UNPROCESSABLE_ENTITY,
            "DESCRIPTION_TOO_SHORT",
            "Description must be at least 5 characters.",
        )

    # Match nearest seeded NCR location if location_id omitted
    resolved_loc_id = location_id
    if resolved_loc_id is None:
        locs = db.scalars(select(Location)).all()
        if locs:
            nearest = min(locs, key=lambda l: (l.latitude - latitude) ** 2 + (l.longitude - longitude) ** 2)
            resolved_loc_id = nearest.id

    report = PollutionReport(
        user_id=current_user.id,
        location_id=resolved_loc_id,
        category=category,
        description=description.strip(),
        latitude=latitude,
        longitude=longitude,
        address_text=address_text.strip() if address_text else None,
        status="Submitted",
    )
    db.add(report)
    db.flush()

    db.add(
        ReportStatusHistory(
            report_id=report.id,
            status="Submitted",
            remark="Submitted by citizen",
            changed_by_user_id=current_user.id,
        )
    )

    if image is not None and image.filename:
        content_type = (image.content_type or "image/jpeg").lower()
        if content_type not in ALLOWED_IMAGE_TYPES:
            raise AppException(
                status.HTTP_422_UNPROCESSABLE_ENTITY,
                "UNSUPPORTED_IMAGE_TYPE",
                "Only JPEG, PNG, and WEBP images are supported.",
            )
        settings = get_settings()
        upload_dir = Path(settings.upload_dir)
        upload_dir.mkdir(parents=True, exist_ok=True)
        ext = Path(image.filename).suffix or ".jpg"
        safe_name = f"report_{report.id}_{uuid.uuid4().hex[:10]}{ext}"
        dest = upload_dir / safe_name
        raw_bytes = await image.read()
        if len(raw_bytes) > 8 * 1024 * 1024:
            raise AppException(status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, "FILE_TOO_LARGE", "Image exceeds 8 MB")
        dest.write_bytes(raw_bytes)
        db.add(ReportImage(report_id=report.id, file_path=str(dest), mime_type=content_type))

    db.commit()
    db.refresh(report)
    return _to_report_item(db, report)


@router.get("/reports", response_model=List[ReportItem])
def list_reports(
    scope: str = Query(default="mine", pattern="^(mine|all)$"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    stmt = select(PollutionReport).order_by(PollutionReport.created_at.desc()).limit(100)
    if scope == "mine" or current_user.role != "authority":
        stmt = (
            select(PollutionReport)
            .where(PollutionReport.user_id == current_user.id)
            .order_by(PollutionReport.created_at.desc())
            .limit(100)
        )
    reports = db.scalars(stmt).all()
    return [_to_report_item(db, r) for r in reports]


@router.get("/reports/{report_id}", response_model=ReportItem)
def get_report(
    report_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    report = db.get(PollutionReport, report_id)
    if report is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "REPORT_NOT_FOUND", "Pollution report not found")
    if report.user_id != current_user.id and current_user.role != "authority":
        raise AppException(status.HTTP_403_FORBIDDEN, "FORBIDDEN", "Access denied to this report")
    return _to_report_item(db, report)


@router.patch("/reports/{report_id}/status", response_model=ReportItem)
def update_report_status(
    report_id: int,
    payload: UpdateReportStatusRequest,
    authority_user: User = Depends(require_authority_user),
    db: Session = Depends(get_db),
):
    report = db.get(PollutionReport, report_id)
    if report is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "REPORT_NOT_FOUND", "Pollution report not found")
    report.status = payload.status
    db.add(
        ReportStatusHistory(
            report_id=report.id,
            status=payload.status,
            remark=payload.remark or f"Status updated to {payload.status} by {authority_user.full_name}",
            changed_by_user_id=authority_user.id,
        )
    )
    db.add(
        Notification(
            user_id=report.user_id,
            title=f"Report #{report.id} status: {payload.status}",
            body=payload.remark or f"Your pollution report status is now {payload.status}.",
        )
    )
    db.commit()
    db.refresh(report)
    return _to_report_item(db, report)


# ---------- Authority / Policy Control Support ----------
@router.get("/authority/hotspots")
def authority_hotspots(
    _authority_user: User = Depends(require_authority_user),
    db: Session = Depends(get_db),
):
    hotspots = get_ranked_hotspots(db)
    all_reports = db.scalars(select(PollutionReport).order_by(PollutionReport.created_at.desc()).limit(50)).all()
    return {
        "ranked_hotspots": hotspots,
        "recent_reports": [_to_report_item(db, r) for r in all_reports],
        "data_label": "ESTIMATED",
    }


@router.post("/authority/what-if")
def authority_what_if(
    payload: WhatIfRequest,
    _authority_user: User = Depends(require_authority_user),
    db: Session = Depends(get_db),
):
    try:
        return simulate_what_if(
            db,
            station_id=payload.station_id,
            vehicle_reduction_pct=payload.vehicle_reduction_pct,
            construction_dust_reduction_pct=payload.construction_dust_reduction_pct,
            industry_reduction_pct=payload.industry_reduction_pct,
            biomass_reduction_pct=payload.biomass_reduction_pct,
        )
    except ValueError as exc:
        raise AppException(status.HTTP_404_NOT_FOUND, "STATION_NOT_FOUND", str(exc))
