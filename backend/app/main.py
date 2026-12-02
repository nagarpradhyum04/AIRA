import asyncio
import logging
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from sqlalchemy import select

from app.api.v1.router import api_router
from app.core.config import get_settings
from app.core.database import Base, SessionLocal, engine
from app.core.errors import register_exception_handlers
from app.core.logging_config import setup_logging
from app.core.rate_limit import InMemoryRateLimiterMiddleware
from app.models.entities import Station
from app.services.alert_engine import evaluate_station_alerts
from app.services.ingestion import ingest_latest_data
from app.services.ml_service import generate_station_predictions
from app.services.seed import ensure_seed_data

setup_logging()
logger = logging.getLogger(__name__)


def _bootstrap_initial_state() -> None:
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        ensure_seed_data(db)
        ingest_latest_data(db)
        stations = db.scalars(select(Station).where(Station.is_active.is_(True))).all()
        for st in stations:
            generate_station_predictions(db, st)
        evaluate_station_alerts(db)


async def _scheduled_ingestion_loop(interval_minutes: int) -> None:
    while True:
        await asyncio.sleep(max(60, interval_minutes * 60))
        try:
            with SessionLocal() as db:
                ingest_latest_data(db)
                stations = db.scalars(select(Station).where(Station.is_active.is_(True))).all()
                for st in stations:
                    generate_station_predictions(db, st, force_refresh=True)
                evaluate_station_alerts(db)
                logger.info("Scheduled ingestion & prediction cycle completed.")
        except Exception as exc:
            logger.error("Scheduled ingestion cycle failed: %s", exc)


@asynccontextmanager
async def lifespan(_app: FastAPI):
    settings = get_settings()
    Path(settings.upload_dir).mkdir(parents=True, exist_ok=True)
    _bootstrap_initial_state()

    task = None
    if settings.enable_background_ingestion:
        task = asyncio.create_task(_scheduled_ingestion_loop(settings.ingestion_interval_minutes))
    try:
        yield
    finally:
        if task is not None:
            task.cancel()


def create_app() -> FastAPI:
    settings = get_settings()
    app = FastAPI(
        title=settings.app_name,
        version=settings.app_version,
        lifespan=lifespan,
        docs_url="/docs",
        redoc_url="/redoc",
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origin_list,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )
    app.add_middleware(InMemoryRateLimiterMiddleware)
    register_exception_handlers(app)

    Path(settings.upload_dir).mkdir(parents=True, exist_ok=True)
    app.mount("/uploads", StaticFiles(directory=settings.upload_dir), name="uploads")

    @app.get("/health", tags=["Health"])
    def health():
        return {"status": "ok", "service": "aira-backend", "version": settings.app_version}

    app.include_router(api_router, prefix=settings.api_v1_prefix)
    return app


app = create_app()
