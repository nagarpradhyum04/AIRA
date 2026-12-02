from fastapi import APIRouter

from app.api.v1 import alerts_reports, aqi, auth, insights, profile

api_router = APIRouter()
api_router.include_router(auth.router)
api_router.include_router(profile.router)
api_router.include_router(aqi.router)
api_router.include_router(insights.router)
api_router.include_router(alerts_reports.router)
