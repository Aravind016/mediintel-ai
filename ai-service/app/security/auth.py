from dataclasses import dataclass
from fastapi import Header, HTTPException, status
import httpx

from app.core.config import get_settings

ALLOWED_AI_ROLES = {"ADMIN", "DOCTOR", "STAFF", "BILLING", "PATIENT"}


@dataclass(frozen=True)
class AuthenticatedActor:
    user_id: int
    full_name: str
    email: str
    role: str
    doctor_id: int | None = None
    patient_id: int | None = None
    auth_header: str = ""


async def get_current_actor(authorization: str | None = Header(default=None)) -> AuthenticatedActor:
    """Validate caller JWT against Spring Boot /api/users/me and resolve role-scoped profile IDs."""
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid Bearer token.",
        )

    settings = get_settings()
    base = settings.backend_base_url.rstrip("/")

    async with httpx.AsyncClient(timeout=6.0) as client:
        try:
            me_res = await client.get(f"{base}/api/users/me", headers={"Authorization": authorization})
        except httpx.HTTPError as exc:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail=f"Primary backend auth check unavailable: {exc}",
            ) from exc

        if me_res.status_code == 401:
            raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Session expired or invalid.")
        if me_res.status_code >= 400:
            raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Authorization check failed.")

        user_data = (me_res.json() or {}).get("data") or {}
        role = str(user_data.get("role") or "").upper()
        if role not in ALLOWED_AI_ROLES:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Role {role or 'UNKNOWN'} is not authorized for AI Assistant.",
            )

        doctor_id = None
        patient_id = None
        if role == "DOCTOR":
            doc_res = await client.get(f"{base}/api/doctors/me", headers={"Authorization": authorization})
            if doc_res.status_code == 200:
                doctor_id = ((doc_res.json() or {}).get("data") or {}).get("id")
        elif role == "PATIENT":
            pat_res = await client.get(f"{base}/api/patients/me", headers={"Authorization": authorization})
            if pat_res.status_code == 200:
                patient_id = ((pat_res.json() or {}).get("data") or {}).get("id")

    return AuthenticatedActor(
        user_id=int(user_data["id"]),
        full_name=str(user_data.get("fullName") or ""),
        email=str(user_data.get("email") or ""),
        role=role,
        doctor_id=doctor_id,
        patient_id=patient_id,
        auth_header=authorization,
    )
