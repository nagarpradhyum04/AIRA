from fastapi import APIRouter, Depends, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.core.database import get_db
from app.core.errors import AppException
from app.core.security import create_access_token, hash_password, verify_password
from app.models.entities import User, UserAlertSetting
from app.schemas.all import AuthResponse, LoginRequest, RegisterRequest, UserProfileResponse

router = APIRouter(prefix="/auth", tags=["Authentication"])


def _to_user_response(user: User) -> UserProfileResponse:
    return UserProfileResponse(
        id=user.id,
        email=user.email,
        full_name=user.full_name,
        role=user.role,
        preferred_location_id=user.preferred_location_id,
        preferred_units=user.preferred_units,
        theme_mode=user.theme_mode,
        created_at=user.created_at,
    )


@router.post("/register", response_model=AuthResponse, status_code=status.HTTP_201_CREATED)
def register(payload: RegisterRequest, db: Session = Depends(get_db)):
    normalized_email = payload.email.strip().lower()
    existing = db.scalar(select(User).where(User.email == normalized_email))
    if existing is not None:
        raise AppException(status.HTTP_409_CONFLICT, "EMAIL_EXISTS", "An account with this email already exists")

    user = User(
        email=normalized_email,
        password_hash=hash_password(payload.password),
        full_name=payload.full_name.strip(),
        role=payload.role,
        preferred_location_id=payload.preferred_location_id,
    )
    db.add(user)
    db.flush()
    db.add(UserAlertSetting(user_id=user.id, aqi_threshold=200))
    db.commit()
    db.refresh(user)

    token = create_access_token(subject=str(user.id), role=user.role)
    return AuthResponse(access_token=token, user=_to_user_response(user))


@router.post("/login", response_model=AuthResponse)
def login(payload: LoginRequest, db: Session = Depends(get_db)):
    normalized_email = payload.email.strip().lower()
    user = db.scalar(select(User).where(User.email == normalized_email))
    if user is None or not verify_password(payload.password, user.password_hash):
        raise AppException(status.HTTP_401_UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password")

    token = create_access_token(subject=str(user.id), role=user.role)
    return AuthResponse(access_token=token, user=_to_user_response(user))


@router.post("/logout")
def logout(_current_user: User = Depends(get_current_user)):
    # Stateless JWT: client clears encrypted token store; endpoint confirms authenticated session close.
    return {"status": "logged_out"}
