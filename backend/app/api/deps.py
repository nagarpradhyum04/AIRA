from typing import Optional

from fastapi import Depends, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.errors import AppException
from app.core.security import decode_access_token
from app.models.entities import User

bearer_scheme = HTTPBearer(auto_error=False)


def get_current_user(
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User:
    if credentials is None or not credentials.credentials:
        raise AppException(status.HTTP_401_UNAUTHORIZED, "AUTH_REQUIRED", "Authentication token required")

    try:
        payload = decode_access_token(credentials.credentials)
        user_id = int(payload["sub"])
    except Exception:
        raise AppException(status.HTTP_401_UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired authentication token")

    user = db.get(User, user_id)
    if user is None or not user.is_active:
        raise AppException(status.HTTP_401_UNAUTHORIZED, "USER_NOT_FOUND", "User account unavailable")
    return user


def get_optional_user(
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> Optional[User]:
    if credentials is None or not credentials.credentials:
        return None
    try:
        payload = decode_access_token(credentials.credentials)
        user_id = int(payload["sub"])
        user = db.get(User, user_id)
        return user if user and user.is_active else None
    except Exception:
        return None


def require_authority_user(current_user: User = Depends(get_current_user)) -> User:
    if current_user.role != "authority":
        raise AppException(
            status.HTTP_403_FORBIDDEN,
            "AUTHORITY_ROLE_REQUIRED",
            "This endpoint requires an authority/policy account role.",
        )
    return current_user
