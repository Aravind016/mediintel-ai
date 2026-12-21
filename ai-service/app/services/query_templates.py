from dataclasses import dataclass
from typing import Any, Callable
from fastapi import HTTPException, status

from app.database.ro_db import execute_ro_query
from app.security.auth import AuthenticatedActor


@dataclass(frozen=True)
class QueryTemplate:
    intent: str
    description: str
    allowed_roles: frozenset[str]
    data_source: str
    handler: Callable[[AuthenticatedActor], tuple[str, list[dict[str, Any]]]]


def _admissions_this_month(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            COUNT(*) AS total_admissions_this_month,
            SUM(CASE WHEN admission_status = 'ADMITTED' THEN 1 ELSE 0 END) AS currently_admitted,
            SUM(CASE WHEN admission_status = 'DISCHARGED' THEN 1 ELSE 0 END) AS discharged_this_month
        FROM v_ai_admissions_beds
        WHERE YEAR(admission_date) = YEAR(CURDATE())
          AND MONTH(admission_date) = MONTH(CURDATE())
        """
    )
    return "Current calendar month (to date)", rows


def _admission_trend_6m(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            DATE_FORMAT(admission_date, '%Y-%m') AS month,
            COUNT(*) AS admissions_count,
            SUM(CASE WHEN severity IN ('HIGH', 'CRITICAL') THEN 1 ELSE 0 END) AS high_critical_cases
        FROM v_ai_admissions_beds
        WHERE admission_date >= DATE_SUB(DATE_FORMAT(CURDATE(), '%Y-%m-01'), INTERVAL 5 MONTH)
        GROUP BY DATE_FORMAT(admission_date, '%Y-%m')
        ORDER BY month ASC
        """
    )
    return "Last 6 calendar months (rolling)", rows


def _department_appointments(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.role == "DOCTOR" and actor.doctor_id is not None:
        rows = execute_ro_query(
            """
            SELECT
                department_name,
                COUNT(*) AS total_appointments,
                SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed,
                SUM(CASE WHEN status IN ('SCHEDULED', 'CONFIRMED') THEN 1 ELSE 0 END) AS upcoming,
                SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled
            FROM v_ai_appointments
            WHERE doctor_id = %s
            GROUP BY department_name
            ORDER BY total_appointments DESC
            """,
            (actor.doctor_id,),
        )
        return "All recorded appointments (scoped to signed-in doctor)", rows

    rows = execute_ro_query(
        """
        SELECT
            department_name,
            COUNT(*) AS total_appointments,
            SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed,
            SUM(CASE WHEN status IN ('SCHEDULED', 'CONFIRMED') THEN 1 ELSE 0 END) AS upcoming,
            SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled
        FROM v_ai_appointments
        GROUP BY department_name
        ORDER BY total_appointments DESC
        """
    )
    return "All recorded hospital appointments", rows


def _bed_availability(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            ward_name,
            ward_type,
            total_beds,
            available_beds,
            occupied_beds,
            maintenance_beds
        FROM v_ai_bed_inventory
        ORDER BY ward_name ASC
        """
    )
    return "Live current bed snapshot", rows


def _doctor_workload(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.role == "DOCTOR" and actor.doctor_id is not None:
        rows = execute_ro_query(
            """
            SELECT
                doctor_code,
                doctor_name,
                department_name,
                total_appointments,
                completed_appointments,
                cancelled_appointments,
                upcoming_appointments,
                max_daily_appointments,
                is_available
            FROM v_ai_doctor_workload
            WHERE doctor_id = %s
            """,
            (actor.doctor_id,),
        )
        return "Current cumulative schedule load (signed-in doctor only)", rows

    rows = execute_ro_query(
        """
        SELECT
            doctor_code,
            doctor_name,
            department_name,
            total_appointments,
            completed_appointments,
            cancelled_appointments,
            upcoming_appointments,
            max_daily_appointments,
            is_available
        FROM v_ai_doctor_workload
        ORDER BY total_appointments DESC, upcoming_appointments DESC
        """
    )
    return "Current cumulative hospital appointment workload", rows


def _revenue_summary(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            DATE_FORMAT(bill_date, '%Y-%m') AS billing_month,
            COUNT(*) AS invoice_count,
            ROUND(COALESCE(SUM(total_amount), 0), 2) AS total_billed,
            ROUND(COALESCE(SUM(paid_amount), 0), 2) AS collected_revenue,
            ROUND(COALESCE(SUM(pending_amount), 0), 2) AS pending_balance
        FROM v_ai_billing_summary
        WHERE payment_status <> 'CANCELLED'
        GROUP BY DATE_FORMAT(bill_date, '%Y-%m')
        ORDER BY billing_month DESC
        LIMIT 6
        """
    )
    return "Last 6 billing months (active invoices)", rows


def _pending_invoices(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            bill_number,
            department_name,
            bill_date,
            due_date,
            ROUND(total_amount, 2) AS total_amount,
            ROUND(paid_amount, 2) AS paid_amount,
            ROUND(pending_amount, 2) AS pending_amount,
            payment_status
        FROM v_ai_billing_summary
        WHERE payment_status IN ('PENDING', 'PARTIAL', 'FAILED')
          AND pending_amount > 0
        ORDER BY bill_date DESC
        LIMIT 20
        """
    )
    return "Current unpaid / partial billing ledger", rows


def _low_stock_inventory(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            sku,
            item_name,
            category,
            quantity_available,
            min_stock_level,
            unit,
            expiry_date
        FROM v_ai_inventory_status
        WHERE is_low_stock = 1
        ORDER BY (min_stock_level - quantity_available) DESC, item_name ASC
        """
    )
    return "Live inventory threshold snapshot", rows


def _medicine_availability(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            sku,
            item_name,
            category,
            quantity_available,
            min_stock_level,
            unit,
            expiry_date,
            CASE
                WHEN quantity_available <= 0 THEN 'OUT_OF_STOCK'
                WHEN is_low_stock = 1 THEN 'LOW_STOCK'
                ELSE 'AVAILABLE'
            END AS availability_status
        FROM v_ai_inventory_status
        ORDER BY FIELD(category, 'MEDICATION', 'SURGICAL', 'CONSUMABLE', 'LAB_SUPPLY', 'OTHER'), item_name ASC
        """
    )
    return "Live pharmacy & medical inventory availability", rows


def _pending_diagnostics(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.role == "DOCTOR" and actor.doctor_id is not None:
        rows = execute_ro_query(
            """
            SELECT
                test_category,
                priority,
                status,
                COUNT(*) AS test_count
            FROM v_ai_diagnostics
            WHERE status IN ('ORDERED', 'SAMPLE_COLLECTED', 'IN_PROGRESS')
              AND ordered_by_doctor_id = %s
            GROUP BY test_category, priority, status
            ORDER BY test_count DESC
            """,
            (actor.doctor_id,),
        )
        return "Live pending lab orders (signed-in doctor only)", rows

    rows = execute_ro_query(
        """
        SELECT
            test_category,
            priority,
            status,
            COUNT(*) AS test_count
        FROM v_ai_diagnostics
        WHERE status IN ('ORDERED', 'SAMPLE_COLLECTED', 'IN_PROGRESS')
        GROUP BY test_category, priority, status
        ORDER BY test_count DESC
        """
    )
    return "Live pending diagnostic test queue", rows


def _equipment_status(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            status,
            COUNT(*) AS asset_count
        FROM v_ai_equipment_status
        GROUP BY status
        ORDER BY asset_count DESC
        """
    )
    return "Live biomedical equipment registry", rows


def _equipment_availability(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            asset_code,
            equipment_name,
            category,
            department_name,
            status,
            next_maintenance_date
        FROM v_ai_equipment_status
        ORDER BY FIELD(status, 'AVAILABLE', 'IN_USE', 'MAINTENANCE', 'RETIRED'), equipment_name ASC
        """
    )
    return "Live individual biomedical equipment availability", rows


def _patient_registration_trend(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            DATE_FORMAT(registered_date, '%Y-%m') AS month,
            COUNT(*) AS registrations,
            SUM(CASE WHEN gender = 'MALE' THEN 1 ELSE 0 END) AS male_count,
            SUM(CASE WHEN gender = 'FEMALE' THEN 1 ELSE 0 END) AS female_count
        FROM v_ai_patient_stats
        GROUP BY DATE_FORMAT(registered_date, '%Y-%m')
        ORDER BY month DESC
        LIMIT 6
        """
    )
    return "Last 6 months aggregate registration summary (de-identified)", rows


def _patient_available_doctors(_: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    rows = execute_ro_query(
        """
        SELECT
            doctor_code,
            doctor_name,
            department_name,
            specialization,
            CASE WHEN is_available = 1 THEN 'AVAILABLE' ELSE 'UNAVAILABLE' END AS status
        FROM v_ai_doctor_workload
        ORDER BY is_available DESC, department_name ASC, doctor_name ASC
        """
    )
    return "Current hospital specialist directory", rows


def _patient_my_appointments(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.patient_id is None:
        return "Patient portal profile", []
    rows = execute_ro_query(
        """
        SELECT
            appointment_code,
            doctor_name,
            department_name,
            appointment_date,
            start_time,
            status
        FROM v_ai_appointments
        WHERE patient_id = %s
        ORDER BY appointment_date DESC, start_time DESC
        LIMIT 15
        """,
        (actor.patient_id,),
    )
    return "Your personal appointments", rows


def _patient_my_diagnostics(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.patient_id is None:
        return "Patient portal diagnostics", []
    rows = execute_ro_query(
        """
        SELECT
            test_code,
            test_name,
            test_category,
            priority,
            status,
            ordered_at
        FROM v_ai_diagnostics
        WHERE patient_id = %s
        ORDER BY ordered_at DESC
        LIMIT 15
        """,
        (actor.patient_id,),
    )
    return "Your laboratory test orders", rows


def _patient_my_bills(actor: AuthenticatedActor) -> tuple[str, list[dict[str, Any]]]:
    if actor.patient_id is None:
        return "Patient billing ledger", []
    rows = execute_ro_query(
        """
        SELECT
            bill_number,
            bill_date,
            ROUND(total_amount, 2) AS total_amount,
            ROUND(paid_amount, 2) AS paid_amount,
            ROUND(pending_amount, 2) AS balance_due,
            payment_status
        FROM v_ai_billing_summary
        WHERE patient_id = %s
        ORDER BY bill_date DESC
        LIMIT 15
        """,
        (actor.patient_id,),
    )
    return "Your personal invoices and payment status", rows


TEMPLATES: dict[str, QueryTemplate] = {
    "admissions_this_month": QueryTemplate(
        intent="admissions_this_month",
        description="Count patients admitted during the current calendar month and currently admitted inpatients.",
        allowed_roles=frozenset({"ADMIN", "STAFF"}),
        data_source="hospital_db.v_ai_admissions_beds",
        handler=_admissions_this_month,
    ),
    "admission_trend_6m": QueryTemplate(
        intent="admission_trend_6m",
        description="Monthly inpatient admission trend over the last six months.",
        allowed_roles=frozenset({"ADMIN", "STAFF"}),
        data_source="hospital_db.v_ai_admissions_beds",
        handler=_admission_trend_6m,
    ),
    "department_appointment_volume": QueryTemplate(
        intent="department_appointment_volume",
        description="Appointment volume and status breakdown grouped by department.",
        allowed_roles=frozenset({"ADMIN", "STAFF", "DOCTOR", "BILLING"}),
        data_source="hospital_db.v_ai_appointments",
        handler=_department_appointments,
    ),
    "bed_availability": QueryTemplate(
        intent="bed_availability",
        description="Current available, occupied, and maintenance beds across hospital wards.",
        allowed_roles=frozenset({"ADMIN", "DOCTOR", "STAFF"}),
        data_source="hospital_db.v_ai_bed_inventory",
        handler=_bed_availability,
    ),
    "doctor_workload": QueryTemplate(
        intent="doctor_workload",
        description="Appointments per doctor (upcoming, completed, cancelled, capacity).",
        allowed_roles=frozenset({"ADMIN", "STAFF", "DOCTOR"}),
        data_source="hospital_db.v_ai_doctor_workload",
        handler=_doctor_workload,
    ),
    "revenue_summary": QueryTemplate(
        intent="revenue_summary",
        description="Monthly hospital billed revenue, collected payments, and pending balance including previous month.",
        allowed_roles=frozenset({"ADMIN", "BILLING"}),
        data_source="hospital_db.v_ai_billing_summary",
        handler=_revenue_summary,
    ),
    "pending_invoices": QueryTemplate(
        intent="pending_invoices",
        description="Unpaid, partial, or failed invoices with pending balance amounts.",
        allowed_roles=frozenset({"ADMIN", "BILLING"}),
        data_source="hospital_db.v_ai_billing_summary",
        handler=_pending_invoices,
    ),
    "low_stock_inventory": QueryTemplate(
        intent="low_stock_inventory",
        description="Inventory supplies and medications currently at or below minimum stock levels.",
        allowed_roles=frozenset({"ADMIN", "DOCTOR", "STAFF"}),
        data_source="hospital_db.v_ai_inventory_status",
        handler=_low_stock_inventory,
    ),
    "medicine_availability": QueryTemplate(
        intent="medicine_availability",
        description="Check current stock and availability of all hospital medicines, pharmacy items, and medical supplies.",
        allowed_roles=frozenset({"ADMIN", "DOCTOR", "STAFF"}),
        data_source="hospital_db.v_ai_inventory_status",
        handler=_medicine_availability,
    ),
    "pending_diagnostics": QueryTemplate(
        intent="pending_diagnostics",
        description="Pending diagnostic and laboratory tests by category, priority, and status.",
        allowed_roles=frozenset({"ADMIN", "STAFF", "DOCTOR"}),
        data_source="hospital_db.v_ai_diagnostics",
        handler=_pending_diagnostics,
    ),
    "equipment_status": QueryTemplate(
        intent="equipment_status",
        description="Summary counts of hospital biomedical equipment by operational status.",
        allowed_roles=frozenset({"ADMIN", "DOCTOR", "STAFF"}),
        data_source="hospital_db.v_ai_equipment_status",
        handler=_equipment_status,
    ),
    "equipment_availability": QueryTemplate(
        intent="equipment_availability",
        description="Detailed availability list of all hospital equipment assets by department and maintenance schedule.",
        allowed_roles=frozenset({"ADMIN", "DOCTOR", "STAFF"}),
        data_source="hospital_db.v_ai_equipment_status",
        handler=_equipment_availability,
    ),
    "patient_registration_trend": QueryTemplate(
        intent="patient_registration_trend",
        description="De-identified monthly patient registration totals and gender counts.",
        allowed_roles=frozenset({"ADMIN"}),
        data_source="hospital_db.v_ai_patient_stats",
        handler=_patient_registration_trend,
    ),
    "patient_available_doctors": QueryTemplate(
        intent="patient_available_doctors",
        description="List available doctors, departments, and specializations for patient care.",
        allowed_roles=frozenset({"PATIENT", "ADMIN", "STAFF", "DOCTOR"}),
        data_source="hospital_db.v_ai_doctor_workload",
        handler=_patient_available_doctors,
    ),
    "patient_my_appointments": QueryTemplate(
        intent="patient_my_appointments",
        description="Show the signed-in patient's own scheduled, completed, and cancelled appointments.",
        allowed_roles=frozenset({"PATIENT"}),
        data_source="hospital_db.v_ai_appointments",
        handler=_patient_my_appointments,
    ),
    "patient_my_diagnostics": QueryTemplate(
        intent="patient_my_diagnostics",
        description="Show the signed-in patient's own laboratory test orders and statuses.",
        allowed_roles=frozenset({"PATIENT"}),
        data_source="hospital_db.v_ai_diagnostics",
        handler=_patient_my_diagnostics,
    ),
    "patient_my_bills": QueryTemplate(
        intent="patient_my_bills",
        description="Show the signed-in patient's own bills, paid amounts, and balance due.",
        allowed_roles=frozenset({"PATIENT"}),
        data_source="hospital_db.v_ai_billing_summary",
        handler=_patient_my_bills,
    ),
}


def execute_template(intent: str, actor: AuthenticatedActor) -> tuple[QueryTemplate, str, list[dict[str, Any]]]:
    tpl = TEMPLATES.get(intent)
    if not tpl:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Unsupported or unrecognized analytical query intent: {intent}",
        )
    if actor.role not in tpl.allowed_roles:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail=(
                f"Role {actor.role} is not authorized to access '{tpl.intent}' "
                f"(allowed: {', '.join(sorted(tpl.allowed_roles))})."
            ),
        )
    period, rows = tpl.handler(actor)
    return tpl, period, rows
