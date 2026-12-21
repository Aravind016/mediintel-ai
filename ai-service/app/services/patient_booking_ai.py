from concurrent.futures import ThreadPoolExecutor, TimeoutError as FuturesTimeoutError
from datetime import date, timedelta
import json
import re
from typing import Any
from google import genai
import httpx

_GEMINI_POOL = ThreadPoolExecutor(max_workers=2)

from app.core.config import get_settings
from app.schemas.ai_schemas import AiQueryResponse, PatientAiBookRequest
from app.security.auth import AuthenticatedActor


def _extract_booking_params(question: str, doctors: list[dict[str, Any]]) -> dict[str, Any]:
    settings = get_settings()
    doc_names = [f"{d['fullName']} ({d['departmentName']})" for d in doctors]
    today_iso = date.today().isoformat()

    if settings.gemini_api_key and "your_gemini" not in settings.gemini_api_key:
        prompt = (
            f"Today's date is {today_iso}.\n"
            f"Available hospital doctors: {json.dumps(doc_names)}\n"
            f"Patient message: {question}\n"
            "Extract appointment booking fields as strict JSON:\n"
            '{"doctor_name": "<matched doctor name or null>", '
            '"department": "<department/specialty or null>", '
            '"preferred_date": "<YYYY-MM-DD or null>", '
            '"preferred_time": "<HH:MM 24h or null>", '
            '"reason": "<brief visit reason or null>"}\n'
            "If the patient says tomorrow, compute the exact YYYY-MM-DD. Return JSON only."
        )
        try:
            client = genai.Client(api_key=settings.gemini_api_key)
            fut = _GEMINI_POOL.submit(
                client.models.generate_content,
                model=settings.gemini_model,
                contents=prompt,
            )
            res = fut.result(timeout=8)
            m = re.search(r"\{.*\}", (res.text or ""), re.DOTALL)
            if m:
                return json.loads(m.group(0))
        except (FuturesTimeoutError, Exception):
            pass

    q_lower = question.lower()
    matched_doc = None
    for d in doctors:
        parts = [p for p in str(d.get("fullName", "")).lower().replace("dr.", "").split() if len(p) >= 3]
        if any(p in q_lower for p in parts):
            matched_doc = d["fullName"]
            break

    pref_date = None
    dm = re.search(r"\b(20\d{2}-\d{2}-\d{2})\b", q_lower)
    if dm:
        pref_date = dm.group(1)
    elif "tomorrow" in q_lower:
        pref_date = (date.today() + timedelta(days=1)).isoformat()

    pref_time = None
    tm = re.search(r"\b([01]?\d|2[0-3]):([0-5]\d)\b", q_lower)
    if tm:
        pref_time = f"{int(tm.group(1)):02d}:{tm.group(2)}"

    return {
        "doctor_name": matched_doc,
        "department": None,
        "preferred_date": pref_date,
        "preferred_time": pref_time,
        "reason": None,
    }


def _select_doctor(doctors: list[dict[str, Any]], extracted: dict[str, Any]) -> dict[str, Any] | None:
    if not doctors:
        return None
    doc_q = str(extracted.get("doctor_name") or "").lower().strip()
    dept_q = str(extracted.get("department") or "").lower().strip()
    if doc_q:
        for d in doctors:
            if doc_q in str(d.get("fullName", "")).lower():
                return d
    if dept_q:
        for d in doctors:
            if dept_q in str(d.get("departmentName", "")).lower() or dept_q in str(d.get("specialization", "")).lower():
                return d
    return doctors[0]


async def handle_patient_booking_chat(question: str, actor: AuthenticatedActor) -> AiQueryResponse:
    base = get_settings().backend_base_url.rstrip("/")
    headers = {"Authorization": actor.auth_header}

    async with httpx.AsyncClient(timeout=8.0) as client:
        doc_res = await client.get(f"{base}/api/doctors?available=true&page=0&size=50", headers=headers)
        if doc_res.status_code != 200:
            return AiQueryResponse(
                intent="patient_book_appointment",
                answer="Unable to retrieve available doctors right now. Please try the Appointments page.",
                data_source="Spring Boot /api/doctors",
                reporting_period="Live availability",
                role_scope=actor.role,
                model_used="care-assistant",
            )
        doctors = ((doc_res.json() or {}).get("data") or {}).get("content") or []
        if not doctors:
            return AiQueryResponse(
                intent="patient_book_appointment",
                answer="There are currently no doctors marked available for online booking.",
                data_source="Spring Boot /api/doctors",
                reporting_period="Live availability",
                role_scope=actor.role,
                model_used="care-assistant",
            )

        extracted = _extract_booking_params(question, doctors)
        selected_doc = _select_doctor(doctors, extracted)

        sch_res = await client.get(f"{base}/api/doctor-schedules/doctor/{selected_doc['id']}", headers=headers)
        schedules = ((sch_res.json() or {}).get("data") or []) if sch_res.status_code == 200 else []
        working_days = sorted({s["dayOfWeek"] for s in schedules if s.get("isActive", True)})

        target_date = extracted.get("preferred_date")
        today_d = date.today()
        if not target_date:
            for offset in range(0, 14):
                cand = today_d + timedelta(days=offset)
                if not working_days or cand.strftime("%A").upper() in working_days:
                    target_date = cand.isoformat()
                    break
            target_date = target_date or today_d.isoformat()

        slots_res = await client.get(
            f"{base}/api/doctor-schedules/doctor/{selected_doc['id']}/slots?date={target_date}",
            headers=headers,
        )
        slots_data = ((slots_res.json() or {}).get("data") or {}) if slots_res.status_code == 200 else {}
        slots = [s for s in (slots_data.get("slots") or []) if s.get("available")]

        # If patient explicitly named a time that matches an available slot and also named the doctor/date, book directly!
        pref_time = extracted.get("preferred_time")
        if pref_time and extracted.get("doctor_name") and extracted.get("preferred_date"):
            matched_slot = next(
                (s for s in slots if str(s.get("startTime", "")).startswith(pref_time)),
                None,
            )
            if matched_slot:
                book_payload = {
                    "patientId": None,
                    "doctorId": selected_doc["id"],
                    "appointmentDate": target_date,
                    "startTime": matched_slot["startTime"],
                    "endTime": matched_slot["endTime"],
                    "reason": extracted.get("reason") or "Booked via AI Care Assistant",
                }
                b_res = await client.post(f"{base}/api/appointments/book", headers=headers, json=book_payload)
                if b_res.status_code in (200, 201):
                    apt = (b_res.json() or {}).get("data") or {}
                    return AiQueryResponse(
                        intent="patient_book_appointment",
                        answer=(
                            f"Your appointment has been booked cleanly! Confirmation Code: {apt.get('appointmentCode')} "
                            f"with {apt.get('doctorName')} ({apt.get('departmentName')}) on {apt.get('appointmentDate')} "
                            f"at {str(apt.get('startTime', ''))[:5]}."
                        ),
                        data_source="Spring Boot AppointmentService (/api/appointments/book)",
                        reporting_period=target_date,
                        rows=[apt],
                        role_scope=actor.role,
                        model_used="care-assistant+spring-boot",
                    )
                err_msg = (b_res.json() or {}).get("message") or "Could not complete automatic booking."
                return AiQueryResponse(
                    intent="patient_book_appointment",
                    answer=f"I checked that slot, but booking could not be completed: {err_msg}",
                    data_source="Spring Boot AppointmentService",
                    reporting_period=target_date,
                    booking_options={
                        "doctors": [
                            {"id": d["id"], "fullName": d["fullName"], "departmentName": d["departmentName"]}
                            for d in doctors
                        ],
                        "selectedDoctorId": selected_doc["id"],
                        "selectedDoctorName": selected_doc["fullName"],
                        "departmentName": selected_doc["departmentName"],
                        "date": target_date,
                        "workingDays": working_days,
                        "slots": slots,
                        "reason": extracted.get("reason") or "",
                    },
                    role_scope=actor.role,
                    model_used="care-assistant",
                )

        slot_summary = (
            f"I found {len(slots)} open slot(s) for {selected_doc['fullName']} ({selected_doc['departmentName']}) on {target_date}."
            if slots
            else f"No open slots are available for {selected_doc['fullName']} on {target_date}. You can switch doctor or date below."
        )
        return AiQueryResponse(
            intent="patient_book_appointment",
            answer=f"{slot_summary} Select a time slot below and click Confirm Booking.",
            data_source="Spring Boot /api/doctors & /api/doctor-schedules",
            reporting_period=f"Working days: {', '.join(working_days) or 'Not configured'}",
            booking_options={
                "doctors": [
                    {"id": d["id"], "fullName": d["fullName"], "departmentName": d["departmentName"]}
                    for d in doctors
                ],
                "selectedDoctorId": selected_doc["id"],
                "selectedDoctorName": selected_doc["fullName"],
                "departmentName": selected_doc["departmentName"],
                "date": target_date,
                "workingDays": working_days,
                "slots": slots,
                "reason": extracted.get("reason") or "",
            },
            role_scope=actor.role,
            model_used="care-assistant",
        )


async def confirm_patient_booking(payload: PatientAiBookRequest, actor: AuthenticatedActor) -> dict[str, Any]:
    base = get_settings().backend_base_url.rstrip("/")
    headers = {"Authorization": actor.auth_header}
    async with httpx.AsyncClient(timeout=8.0) as client:
        res = await client.post(
            f"{base}/api/appointments/book",
            headers=headers,
            json={
                "patientId": None,
                "doctorId": payload.doctor_id,
                "appointmentDate": payload.appointment_date,
                "startTime": payload.start_time,
                "endTime": payload.end_time,
                "reason": payload.reason,
            },
        )
        body = res.json() if res.content else {}
        if res.status_code not in (200, 201):
            return {"ok": False, "status": res.status_code, "message": body.get("message") or "Booking failed"}
        return {"ok": True, "appointment": body.get("data")}
