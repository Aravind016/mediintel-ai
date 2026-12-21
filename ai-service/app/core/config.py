from functools import lru_cache
from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict


ENV_FILE = Path(__file__).resolve().parents[2] / ".env"


class Settings(BaseSettings):
    ai_service_port: int = 8000
    backend_base_url: str = "http://localhost:8080"
    db_host: str = "127.0.0.1"
    db_port: int = 3306
    db_name: str = "hospital_db"
    db_ro_user: str = "mediintel_ai_ro"
    db_ro_password: str = ""
    db_ssl: bool = False
    cors_allowed_origins: str = "http://localhost:5173,http://127.0.0.1:5173,http://localhost:8080"
    gemini_api_key: str = ""
    gemini_model: str = "gemini-3.5-flash-lite"
    ai_internal_key: str = ""

    model_config = SettingsConfigDict(
        env_file=str(ENV_FILE),
        env_file_encoding="utf-8",
        extra="ignore",
    )


@lru_cache
def get_settings() -> Settings:
    return Settings()
