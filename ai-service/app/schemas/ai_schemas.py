from typing import Any
from pydantic import BaseModel, Field


class AiChartSpec(BaseModel):
    type: str  # "pie" | "bar" | "line"
    title: str
    label_key: str
    value_keys: list[str]
    data: list[dict[str, Any]]


class AiQueryRequest(BaseModel):
    question: str = Field(..., min_length=2, max_length=600)


class PatientAiBookRequest(BaseModel):
    doctor_id: int
    appointment_date: str
    start_time: str
    end_time: str | None = None
    reason: str = "Booked via MediIntel AI Care Assistant"


class AiQueryResponse(BaseModel):
    intent: str
    answer: str
    data_source: str
    reporting_period: str
    rows: list[dict[str, Any]] = []
    chart: AiChartSpec | None = None
    booking_options: dict[str, Any] | None = None
    role_scope: str
    model_used: str
