from fastapi import APIRouter, Depends, HTTPException, Query, status
from fastapi.responses import Response

from app.analytics.hospital_analytics import build_analytics_overview
from app.predictions.forecaster import build_predictions
from app.reports.generator import generate_report_bytes
from app.schemas.ai_schemas import AiQueryRequest, AiQueryResponse, PatientAiBookRequest
from app.security.auth import AuthenticatedActor, get_current_actor
from app.services.nl_assistant import handle_natural_language_query
from app.services.patient_booking_ai import confirm_patient_booking

router = APIRouter(prefix="/api/ai", tags=["Hospital AI Intelligence"])


@router.post("/query", response_model=AiQueryResponse)
async def query_hospital_ai(
    payload: AiQueryRequest,
    actor: AuthenticatedActor = Depends(get_current_actor),
):
    return await handle_natural_language_query(payload.question, actor)


@router.post("/patient/book")
async def patient_book_appointment_via_ai(
    payload: PatientAiBookRequest,
    actor: AuthenticatedActor = Depends(get_current_actor),
):
    if actor.role != "PATIENT":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This conversational booking endpoint is exclusively for signed-in patients.",
        )
    result = await confirm_patient_booking(payload, actor)
    if not result.get("ok"):
        raise HTTPException(
            status_code=int(result.get("status") or 400),
            detail=result.get("message") or "Appointment booking failed",
        )
    return result["appointment"]


@router.get("/analytics/overview")
def analytics_overview(actor: AuthenticatedActor = Depends(get_current_actor)):
    if actor.role == "PATIENT":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Hospital operational analytics are restricted to clinical and administrative staff.",
        )
    return build_analytics_overview(actor)


@router.get("/predictions")
def predictions_overview(
    horizon_days: int = Query(default=7, ge=1, le=30),
    actor: AuthenticatedActor = Depends(get_current_actor),
):
    if actor.role == "PATIENT":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Hospital predictive forecasts are restricted to clinical and administrative staff.",
        )
    return build_predictions(actor, horizon_days=horizon_days)


@router.get("/reports/export")
def export_report(
    report_type: str = Query(default="OPERATIONAL_SUMMARY"),
    period: str = Query(default="MONTHLY"),
    format: str = Query(default="pdf"),
    actor: AuthenticatedActor = Depends(get_current_actor),
):
    if actor.role == "PATIENT":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Operational PDF/Excel reports are restricted to clinical and administrative staff.",
        )
    content, media_type, filename = generate_report_bytes(
        report_type=report_type,
        period=period,
        fmt=format,
        actor=actor,
    )
    return Response(
        content=content,
        media_type=media_type,
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )
