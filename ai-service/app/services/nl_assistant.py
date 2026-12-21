from concurrent.futures import ThreadPoolExecutor, TimeoutError as FuturesTimeoutError
import json
import re
from typing import Any
from fastapi import HTTPException, status
from google import genai

_GEMINI_POOL = ThreadPoolExecutor(max_workers=4)

from app.core.config import get_settings
from app.schemas.ai_schemas import AiChartSpec, AiQueryResponse
from app.security.auth import AuthenticatedActor
from app.services.patient_booking_ai import handle_patient_booking_chat
from app.services.query_templates import TEMPLATES, execute_template

MUTATION_KEYWORDS = re.compile(
    r"\b(delete|drop|update|alter|insert|modify|change|edit|erase|truncate|overwrite|cancel\s+all|pay\s+all)\b",
    re.IGNORECASE,
)


def _detect_requested_chart(question: str, intent: str) -> str | None:
    q = question.lower()
    if any(w in q for w in ("pie chart", "pie graph", "donut", "pie diagram", "pie")):
        return "pie"
    if any(w in q for w in ("line chart", "line graph", "trend chart", "trend graph")):
        return "line"
    if any(w in q for w in ("bar chart", "bar graph", "histogram", "column chart")):
        return "bar"
    if any(w in q for w in ("chart", "graph", "plot", "visual", "visualize", "visualise")):
        if intent in ("admission_trend_6m", "patient_registration_trend"):
            return "line"
        return "bar"
    return None


def _build_chart_spec(
    requested_type: str | None,
    intent: str,
    rows: list[dict[str, Any]],
) -> AiChartSpec | None:
    if not requested_type or not rows:
        return None

    title_map = {
        "bed_availability": "Bed Availability by Ward",
        "department_appointment_volume": "Appointments by Department",
        "doctor_workload": "Appointments per Doctor",
        "revenue_summary": "Monthly Revenue & Pending Balance",
        "pending_invoices": "Pending Invoices Amount",
        "low_stock_inventory": "Low-Stock Supplies vs Minimum Level",
        "medicine_availability": "Hospital Medicines & Stock Availability",
        "pending_diagnostics": "Pending Diagnostic Tests",
        "equipment_status": "Equipment Asset Status",
        "equipment_availability": "Equipment Availability",
        "admission_trend_6m": "6-Month Admission Trend",
        "admissions_this_month": "Current Month Admissions Breakdown",
        "patient_registration_trend": "Patient Registrations by Month",
    }
    title = title_map.get(intent, intent.replace("_", " ").title())

    if intent == "bed_availability":
        if requested_type == "pie":
            pie_data = [{"label": r["ward_name"], "value": int(r.get("available_beds") or 0)} for r in rows]
            if sum(d["value"] for d in pie_data) == 0:
                pie_data = [{"label": r["ward_name"], "value": int(r.get("total_beds") or 0)} for r in rows]
            return AiChartSpec(
                type="pie",
                title="Available Beds by Ward",
                label_key="label",
                value_keys=["value"],
                data=pie_data,
            )
        return AiChartSpec(
            type=requested_type,
            title=title,
            label_key="ward_name",
            value_keys=["available_beds", "occupied_beds", "maintenance_beds"],
            data=rows,
        )

    if len(rows) == 1:
        row = rows[0]
        numeric_items = [
            {"label": k.replace("_", " ").title(), "value": float(v)}
            for k, v in row.items()
            if isinstance(v, (int, float)) and not k.startswith("total_")
        ]
        if not numeric_items:
            numeric_items = [
                {"label": k.replace("_", " ").title(), "value": float(v)}
                for k, v in row.items()
                if isinstance(v, (int, float))
            ]
        if numeric_items:
            return AiChartSpec(
                type=requested_type if requested_type != "line" else "bar",
                title=title,
                label_key="label",
                value_keys=["value"],
                data=numeric_items,
            )

    sample = rows[0]
    str_keys = [k for k, v in sample.items() if isinstance(v, str) and not k.endswith("_code")]
    if not str_keys:
        str_keys = [k for k, v in sample.items() if isinstance(v, str)]
    num_keys = [
        k
        for k, v in sample.items()
        if isinstance(v, (int, float)) and k not in ("is_available", "max_daily_appointments")
    ]
    if not str_keys or not num_keys:
        return None

    label_key = str_keys[0]
    if requested_type == "pie":
        value_key = num_keys[0]
        pie_data = [
            {"label": str(r.get(label_key) or "Other"), "value": float(r.get(value_key) or 0)}
            for r in rows[:10]
        ]
        return AiChartSpec(
            type="pie",
            title=f"{title} ({value_key.replace('_', ' ').title()})",
            label_key="label",
            value_keys=["value"],
            data=pie_data,
        )

    return AiChartSpec(
        type=requested_type,
        title=title,
        label_key=label_key,
        value_keys=num_keys[:3],
        data=rows[:12],
    )


def _keyword_fallback_intent(question: str, role: str) -> str:
    q = question.lower()
    if role == "PATIENT":
        if any(w in q for w in ("book", "schedule", "slot", "reserve", "new appointment")):
            return "patient_book_appointment"
        if any(w in q for w in ("doctor", "specialist", "cardiolog", "orthoped", "available doctor")):
            return "patient_available_doctors"
        if any(w in q for w in ("bill", "invoice", "payment", "due", "paid", "balance")):
            return "patient_my_bills"
        if any(w in q for w in ("lab", "test", "diagnostic", "report")):
            return "patient_my_diagnostics"
        if any(w in q for w in ("appointment", "visit", "booking", "status")):
            return "patient_my_appointments"
        return "OUT_OF_SCOPE"

    if any(w in q for w in ("6 month", "six month", "admission trend", "admissions trend")):
        return "admission_trend_6m"
    if any(w in q for w in ("admitted", "admission", "inpatient")):
        return "admissions_this_month"
    if any(w in q for w in ("bed", "ward", "icu", "occupancy")):
        return "bed_availability"
    if any(w in q for w in ("workload", "busy", "appointments per doctor")):
        return "doctor_workload"
    if any(w in q for w in ("available doctor", "doctor list", "specialist")):
        return "patient_available_doctors"
    if any(w in q for w in ("department", "appointment", "appointments", "completed vs", "upcoming")):
        return "department_appointment_volume"
    if any(w in q for w in ("unpaid", "pending invoice", "partial invoice", "follow-up", "overdue")):
        return "pending_invoices"
    if any(w in q for w in ("revenue", "billing", "collected", "payment", "financial", "income")):
        return "revenue_summary"
    if any(w in q for w in ("low stock", "below minimum", "minimum stock", "shortage")):
        return "low_stock_inventory"
    if any(w in q for w in ("medicine", "medication", "drug", "pharmacy", "inventory", "stock", "supply", "supplies")):
        return "medicine_availability"
    if any(w in q for w in ("diagnostic", "lab", "test", "pending test")):
        return "pending_diagnostics"
    if any(w in q for w in ("equipment", "machine", "device", "asset", "ecg", "ventilator")):
        if any(w in q for w in ("available", "availability", "list", "all", "check", "status")):
            return "equipment_availability"
        return "equipment_status"
    if any(w in q for w in ("patient", "registration", "registered")):
        return "patient_registration_trend"
    return "OUT_OF_SCOPE"


def _classify_intent_with_gemini(question: str, actor: AuthenticatedActor) -> tuple[str, str]:
    settings = get_settings()
    if not settings.gemini_api_key or "your_gemini" in settings.gemini_api_key:
        return _keyword_fallback_intent(question, actor.role), "rule-fallback"

    if actor.role == "PATIENT":
        patient_intents = {
            k: v for k, v in TEMPLATES.items() if "PATIENT" in v.allowed_roles
        }
        intent_lines = [f"- {k}: {v.description}" for k, v in patient_intents.items()]
        intent_lines.append(
            "- patient_book_appointment: The patient wants to book or schedule a new appointment or check available time slots for booking."
        )
    else:
        intent_lines = [f"- {k}: {v.description}" for k, v in TEMPLATES.items() if not k.startswith("patient_my_")]
    intent_menu = "\n".join(intent_lines)

    prompt = (
        f"You are an intent router for MediIntel Hospital Assistant for a user with role {actor.role}.\n"
        "Map the user's question (ignoring visual chart formatting words like 'pie chart', 'bar chart', 'graph') "
        "to EXACTLY ONE intent ID from the list below, OR:\n"
        "- 'MUTATION_BLOCKED' if asking to delete, update, alter, or tamper with medical, billing, or hospital records (NOT normal patient appointment booking).\n"
        "- 'OUT_OF_SCOPE' if the question asks for forbidden data for this role or cannot be answered by the listed intents.\n\n"
        f"Available intents for {actor.role}:\n{intent_menu}\n\n"
        f"User question: {question}\n\n"
        'Return strict JSON only: {"intent": "<INTENT_ID>"}'
    )
    try:
        client = genai.Client(api_key=settings.gemini_api_key)
        fut = _GEMINI_POOL.submit(
            client.models.generate_content,
            model=settings.gemini_model,
            contents=prompt,
        )
        res = fut.result(timeout=8)
        text = (res.text or "").strip()
        match = re.search(r"\{.*\}", text, re.DOTALL)
        if match:
            parsed = json.loads(match.group(0))
            intent = str(parsed.get("intent") or "").strip()
            if (
                intent in TEMPLATES
                or (actor.role == "PATIENT" and intent == "patient_book_appointment")
                or intent in ("MUTATION_BLOCKED", "OUT_OF_SCOPE")
            ):
                return intent, settings.gemini_model
    except (FuturesTimeoutError, Exception):
        pass

    return _keyword_fallback_intent(question, actor.role), "rule-fallback"


def _format_fallback_answer(intent: str, rows: list[dict[str, Any]], period: str) -> str:
    if not rows:
        return f"No matching records were found for reporting period '{period}'."
    note = (
        " Note: appointment volume reflects operational scheduling load only, not clinical quality."
        if intent == "doctor_workload"
        else ""
    )
    if len(rows) == 1:
        summary = "; ".join(f"{k.replace('_', ' ')}: {v}" for k, v in rows[0].items())
        return f"Operational result ({period}): {summary}.{note}"
    return f"Retrieved {len(rows)} record(s) for reporting period '{period}'.{note}"


def _explain_with_gemini(
    question: str,
    intent: str,
    role: str,
    data_source: str,
    period: str,
    rows: list[dict[str, Any]],
    chart_type: str | None,
) -> tuple[str, str]:
    settings = get_settings()
    if not settings.gemini_api_key or "your_gemini" in settings.gemini_api_key:
        return _format_fallback_answer(intent, rows, period), "deterministic-formatter"

    if not rows:
        return (
            f"No records are available in {data_source} for '{period}'.",
            settings.gemini_model,
        )

    workload_rule = (
        "Explicitly state that appointment count reflects scheduling load only and is NOT a measure of clinical quality.\n"
        if intent == "doctor_workload"
        else ""
    )
    chart_rule = (
        f"The UI is already rendering an interactive {chart_type} chart from these rows, so do NOT say you cannot draw charts—concisely summarize the key numbers.\n"
        if chart_type
        else ""
    )
    tone = (
        "You are a helpful, calm Hospital Care Assistant speaking directly to a patient.\n"
        if role == "PATIENT"
        else "You are MediIntel Hospital Intelligence Assistant writing a clear, factual operational summary.\n"
    )

    prompt = (
        f"{tone}"
        "Strict rules:\n"
        "1. Use ONLY the exact facts and numbers present in the JSON data rows below. Do NOT invent numbers.\n"
        "2. Mention the reporting period naturally.\n"
        "3. Keep the answer concise (2-3 sentences).\n"
        f"{chart_rule}"
        f"{workload_rule}"
        f"User Role: {role}\n"
        f"Question: {question}\n"
        f"Data Source: {data_source}\n"
        f"Reporting Period: {period}\n"
        f"Rows JSON: {json.dumps(rows[:20], default=str)}"
    )
    try:
        client = genai.Client(api_key=settings.gemini_api_key)
        fut = _GEMINI_POOL.submit(
            client.models.generate_content,
            model=settings.gemini_model,
            contents=prompt,
        )
        res = fut.result(timeout=8)
        text = (res.text or "").strip()
        if text:
            return text, settings.gemini_model
    except (FuturesTimeoutError, Exception):
        pass

    return _format_fallback_answer(intent, rows, period), "deterministic-formatter"


async def handle_natural_language_query(question: str, actor: AuthenticatedActor) -> AiQueryResponse:
    cleaned_q = question.strip()
    if MUTATION_KEYWORDS.search(cleaned_q):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="AI Assistant cannot delete, modify, or overwrite medical, billing, or hospital records.",
        )

    intent, router_model = _classify_intent_with_gemini(cleaned_q, actor)
    if intent == "MUTATION_BLOCKED":
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="AI Assistant cannot delete, modify, or overwrite medical, billing, or hospital records.",
        )

    if actor.role == "PATIENT" and intent == "patient_book_appointment":
        return await handle_patient_booking_chat(cleaned_q, actor)

    if intent == "OUT_OF_SCOPE":
        allowed_descriptions = "; ".join(
            t.description for t in TEMPLATES.values() if actor.role in t.allowed_roles
        )
        if actor.role == "PATIENT":
            allowed_descriptions = (
                "Booking an appointment, viewing available doctors, checking your upcoming/past appointments, "
                "checking your lab test status, or viewing your bills and balance"
            )
        return AiQueryResponse(
            intent="OUT_OF_SCOPE",
            answer=(
                f"I could not match that question to an approved capability for your role ({actor.role}). "
                f"You can ask about: {allowed_descriptions}."
            ),
            data_source="None (no approved template matched)",
            reporting_period="N/A",
            rows=[],
            chart=None,
            role_scope=actor.role,
            model_used=router_model,
        )

    tpl, period, rows = execute_template(intent, actor)
    requested_chart = _detect_requested_chart(cleaned_q, intent) if actor.role != "PATIENT" else None
    chart_spec = _build_chart_spec(requested_chart, intent, rows)

    answer, answer_model = _explain_with_gemini(
        question=cleaned_q,
        intent=intent,
        role=actor.role,
        data_source=tpl.data_source,
        period=period,
        rows=rows,
        chart_type=chart_spec.type if chart_spec else None,
    )

    return AiQueryResponse(
        intent=intent,
        answer=answer,
        data_source=tpl.data_source,
        reporting_period=period,
        rows=rows,
        chart=chart_spec,
        role_scope=actor.role,
        model_used=answer_model,
    )
