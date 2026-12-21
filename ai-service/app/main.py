from datetime import datetime, timezone
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api.routes import router as ai_router
from app.core.config import get_settings

settings = get_settings()
allowed_origins = [
    origin.strip().rstrip("/")
    for origin in settings.cors_allowed_origins.split(",")
    if origin.strip()
]

app = FastAPI(
    title="MediIntel AI Service",
    version="1.0.0",
    description="Role-governed Hospital Intelligence, Analytics, Scikit-learn Predictions & PDF/Excel Reporting",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=allowed_origins,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health_check():
    return {
        "service": "mediintel-ai-service",
        "status": "UP",
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }


app.include_router(ai_router)
