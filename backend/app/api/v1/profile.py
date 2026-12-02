from fastapi import APIRouter, Depends, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.api.v1.auth import _to_user_response
from app.core.database import get_db
from app.core.errors import AppException
from app.models.entities import HealthProfile, Location, User, UserAlertSetting
from app.schemas.all import (
    HealthProfileRequest,
    HealthProfileResponse,
    UpdateProfileRequest,
    UserProfileResponse,
)
from app.services.alert_engine import get_effective_threshold

router = APIRouter(tags=["Profile & Locations"])


def _compute_sensitivity(payload: HealthProfileRequest) -> str:
    if payload.has_asthma or payload.has_respiratory_condition or payload.has_heart_condition:
        return "high"
    if payload.is_outdoor_worker or payload.has_child_or_elderly_at_home or payload.age_group in ("child", "senior"):
        return "moderate"
    return "standard"


@router.get("/locations")
def list_locations(db: Session = Depends(get_db)):
    locs = db.scalars(select(Location).order_by(Location.city, Location.name)).all()
    return [
        {
            "id": loc.id,
            "name": loc.name,
            "city": loc.city,
            "zone": loc.zone,
            "latitude": loc.latitude,
            "longitude": loc.longitude,
        }
        for loc in locs
    ]


@router.get("/profile", response_model=UserProfileResponse)
def get_profile(current_user: User = Depends(get_current_user)):
    return _to_user_response(current_user)


@router.put("/profile", response_model=UserProfileResponse)
def update_profile(
    payload: UpdateProfileRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if payload.full_name is not None:
        current_user.full_name = payload.full_name.strip()
    if payload.preferred_location_id is not None:
        loc = db.get(Location, payload.preferred_location_id)
        if loc is None:
            raise AppException(status.HTTP_404_NOT_FOUND, "LOCATION_NOT_FOUND", "Preferred location not found")
        current_user.preferred_location_id = loc.id
    if payload.preferred_units is not None:
        current_user.preferred_units = payload.preferred_units
    if payload.theme_mode is not None:
        current_user.theme_mode = payload.theme_mode

    db.commit()
    db.refresh(current_user)
    return _to_user_response(current_user)


@router.get("/profile/health", response_model=HealthProfileResponse)
def get_health_profile(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    hp = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
    if hp is None:
        raise AppException(status.HTTP_404_NOT_FOUND, "HEALTH_PROFILE_NOT_SET", "Health profile not configured")
    alert_setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == current_user.id))
    return HealthProfileResponse(
        id=hp.id,
        user_id=hp.user_id,
        age_group=hp.age_group,
        has_asthma=hp.has_asthma,
        has_respiratory_condition=hp.has_respiratory_condition,
        has_heart_condition=hp.has_heart_condition,
        is_outdoor_worker=hp.is_outdoor_worker,
        has_child_or_elderly_at_home=hp.has_child_or_elderly_at_home,
        notes=hp.notes,
        sensitivity_level=hp.sensitivity_level,
        effective_aqi_threshold=get_effective_threshold(current_user, alert_setting, hp),
        updated_at=hp.updated_at,
    )


@router.put("/profile/health", response_model=HealthProfileResponse)
def upsert_health_profile(
    payload: HealthProfileRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    hp = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
    sensitivity = _compute_sensitivity(payload)
    if hp is None:
        hp = HealthProfile(
            user_id=current_user.id,
            age_group=payload.age_group,
            has_asthma=payload.has_asthma,
            has_respiratory_condition=payload.has_respiratory_condition,
            has_heart_condition=payload.has_heart_condition,
            is_outdoor_worker=payload.is_outdoor_worker,
            has_child_or_elderly_at_home=payload.has_child_or_elderly_at_home,
            sensitivity_level=sensitivity,
            notes=payload.notes,
        )
        db.add(hp)
    else:
        hp.age_group = payload.age_group
        hp.has_asthma = payload.has_asthma
        hp.has_respiratory_condition = payload.has_respiratory_condition
        hp.has_heart_condition = payload.has_heart_condition
        hp.is_outdoor_worker = payload.is_outdoor_worker
        hp.has_child_or_elderly_at_home = payload.has_child_or_elderly_at_home
        hp.sensitivity_level = sensitivity
        hp.notes = payload.notes

    db.commit()
    db.refresh(hp)
    alert_setting = db.scalar(select(UserAlertSetting).where(UserAlertSetting.user_id == current_user.id))
    return HealthProfileResponse(
        id=hp.id,
        user_id=hp.user_id,
        age_group=hp.age_group,
        has_asthma=hp.has_asthma,
        has_respiratory_condition=hp.has_respiratory_condition,
        has_heart_condition=hp.has_heart_condition,
        is_outdoor_worker=hp.is_outdoor_worker,
        has_child_or_elderly_at_home=hp.has_child_or_elderly_at_home,
        notes=hp.notes,
        sensitivity_level=hp.sensitivity_level,
        effective_aqi_threshold=get_effective_threshold(current_user, alert_setting, hp),
        updated_at=hp.updated_at,
    )


@router.delete("/profile/health", status_code=status.HTTP_204_NO_CONTENT)
def delete_health_profile(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    hp = db.scalar(select(HealthProfile).where(HealthProfile.user_id == current_user.id))
    if hp is not None:
        db.delete(hp)
        db.commit()
