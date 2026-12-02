from functools import lru_cache
from pathlib import Path
from typing import List

from pydantic_settings import BaseSettings, SettingsConfigDict


ROOT_DIR = Path(__file__).resolve().parents[3]
BACKEND_DIR = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=str(ROOT_DIR / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    app_name: str = "AIRA Delhi-NCR Pollution Control-Support API"
    app_version: str = "1.0.0"
    app_env: str = "development"
    api_v1_prefix: str = "/api/v1"

    database_url: str = f"sqlite:///{(BACKEND_DIR / 'aira.db').as_posix()}"

    jwt_secret_key: str = "aira-dev-only-secret-change-in-production-9f8e7d6c5b4a"
    jwt_algorithm: str = "HS256"
    jwt_access_token_expire_minutes: int = 1440

    # Optional external API keys (never hardcoded)
    data_gov_in_api_key: str = ""
    openaq_api_key: str = ""
    openweather_api_key: str = ""
    nasa_firms_map_key: str = ""
    fcm_server_key: str = ""

    # ML model path (swap-in interface)
    model_artifact_path: str = str(ROOT_DIR / "ml" / "artifacts" / "xgboost_aqi_model.joblib")

    # Storage & runtime
    upload_dir: str = str(BACKEND_DIR / "uploads")
    ingestion_interval_minutes: int = 30
    enable_background_ingestion: bool = True
    cors_origins: str = "*"
    rate_limit_per_minute: int = 120
    stale_after_minutes: int = 90

    @property
    def cors_origin_list(self) -> List[str]:
        if self.cors_origins.strip() == "*":
            return ["*"]
        return [o.strip() for o in self.cors_origins.split(",") if o.strip()]


@lru_cache
def get_settings() -> Settings:
    return Settings()
