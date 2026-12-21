from datetime import datetime, timezone
from io import BytesIO
from typing import Any
from fastapi import HTTPException, status
from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4, landscape
from reportlab.lib.styles import getSampleStyleSheet
from reportlab.platypus import Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

from app.database.ro_db import execute_ro_query
from app.security.auth import AuthenticatedActor

REPORT_PERMISSIONS: dict[str, frozenset[str]] = {
    "OPERATIONAL_SUMMARY": frozenset({"ADMIN", "STAFF"}),
    "BED_UTILIZATION": frozenset({"ADMIN", "STAFF"}),
    "APPOINTMENTS": frozenset({"ADMIN", "STAFF", "DOCTOR"}),
    "DOCTOR_WORKLOAD": frozenset({"ADMIN", "STAFF", "DOCTOR"}),
    "INVENTORY": frozenset({"ADMIN", "STAFF"}),
    "FINANCIAL": frozenset({"ADMIN", "BILLING"}),
    "PATIENT_STATS": frozenset({"ADMIN"}),
}


def _period_clause(column_name: str, period: str) -> tuple[str, str]:
    p = period.upper()
    if p == "DAILY":
        return f"DATE({column_name}) = CURDATE()", "Daily (Today)"
    if p == "WEEKLY":
        return f"DATE({column_name}) >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)", "Weekly (Last 7 days)"
    return f"DATE({column_name}) >= DATE_SUB(CURDATE(), INTERVAL 29 DAY)", "Monthly (Last 30 days)"


def _collect_report_dataset(report_type: str, period: str, actor: AuthenticatedActor) -> tuple[str, str, str, list[dict[str, Any]]]:
    rt = report_type.upper()
    allowed = REPORT_PERMISSIONS.get(rt)
    if not allowed:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail=f"Unknown report_type: {report_type}")
    if actor.role not in allowed:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail=f"Role {actor.role} cannot generate {rt} reports.",
        )

    if rt == "BED_UTILIZATION":
        rows = execute_ro_query("SELECT ward_name, ward_type, total_beds, available_beds, occupied_beds, maintenance_beds FROM v_ai_bed_inventory ORDER BY ward_name")
        return "Ward Bed Utilization Report", f"Live snapshot ({period.upper()} schedule)", "hospital_db.v_ai_bed_inventory", rows

    if rt == "OPERATIONAL_SUMMARY":
        rows = execute_ro_query(
            """
            SELECT ward_name, total_beds, available_beds, occupied_beds, maintenance_beds
            FROM v_ai_bed_inventory
            ORDER BY ward_name
            """
        )
        return "Hospital Operational Bed & Resource Summary", f"{period.upper()} snapshot", "hospital_db.v_ai_bed_inventory", rows

    if rt == "APPOINTMENTS":
        cond, period_label = _period_clause("appointment_date", period)
        if actor.role == "DOCTOR" and actor.doctor_id is not None:
            rows = execute_ro_query(
                f"SELECT appointment_code, doctor_name, department_name, appointment_date, start_time, status FROM v_ai_appointments WHERE doctor_id = %s AND {cond} ORDER BY appointment_date DESC",
                (actor.doctor_id,),
            )
        else:
            rows = execute_ro_query(
                f"SELECT appointment_code, doctor_name, department_name, appointment_date, start_time, status FROM v_ai_appointments WHERE {cond} ORDER BY appointment_date DESC"
            )
        return "Appointment Statistics Report", period_label, "hospital_db.v_ai_appointments", rows

    if rt == "DOCTOR_WORKLOAD":
        if actor.role == "DOCTOR" and actor.doctor_id is not None:
            rows = execute_ro_query(
                "SELECT doctor_code, doctor_name, department_name, total_appointments, completed_appointments, cancelled_appointments, upcoming_appointments, max_daily_appointments FROM v_ai_doctor_workload WHERE doctor_id = %s",
                (actor.doctor_id,),
            )
        else:
            rows = execute_ro_query(
                "SELECT doctor_code, doctor_name, department_name, total_appointments, completed_appointments, cancelled_appointments, upcoming_appointments, max_daily_appointments FROM v_ai_doctor_workload ORDER BY total_appointments DESC"
            )
        return "Doctor Workload Analysis Report", f"Current cumulative ({period.upper()} review)", "hospital_db.v_ai_doctor_workload", rows

    if rt == "INVENTORY":
        rows = execute_ro_query(
            "SELECT sku, item_name, category, quantity_available, min_stock_level, unit, unit_price, expiry_date, is_low_stock FROM v_ai_inventory_status ORDER BY is_low_stock DESC, item_name ASC"
        )
        return "Hospital Inventory Status Report", f"Live stock threshold ({period.upper()} review)", "hospital_db.v_ai_inventory_status", rows

    if rt == "FINANCIAL":
        cond, period_label = _period_clause("bill_date", period)
        rows = execute_ro_query(
            f"SELECT bill_number, department_name, bill_date, total_amount, paid_amount, pending_amount, payment_status FROM v_ai_billing_summary WHERE {cond} ORDER BY bill_date DESC"
        )
        return "Financial Billing & Collections Report", period_label, "hospital_db.v_ai_billing_summary", rows

    # PATIENT_STATS (ADMIN only)
    cond, period_label = _period_clause("registered_date", period)
    rows = execute_ro_query(
        f"SELECT patient_code, age, gender, blood_group, registered_date FROM v_ai_patient_stats WHERE {cond} ORDER BY registered_date DESC"
    )
    return "Patient Registration Statistics Report", period_label, "hospital_db.v_ai_patient_stats", rows


def generate_report_bytes(report_type: str, period: str, fmt: str, actor: AuthenticatedActor) -> tuple[bytes, str, str]:
    title, period_label, data_source, rows = _collect_report_dataset(report_type, period, actor)
    generated_at = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    fmt_clean = fmt.lower()

    if fmt_clean == "excel":
        wb = Workbook()
        ws = wb.active
        ws.title = report_type[:31]

        ws["A1"] = f"MediIntel — {title}"
        ws["A1"].font = Font(size=14, bold=True, color="0F5C6E")
        ws["A2"] = f"Reporting Period: {period_label} | Data Source: {data_source}"
        ws["A3"] = f"Generated At: {generated_at} | Authorized Role: {actor.role}"

        start_row = 5
        if rows:
            headers = list(rows[0].keys())
            header_fill = PatternFill(start_color="0F5C6E", end_color="0F5C6E", fill_type="solid")
            header_font = Font(bold=True, color="FFFFFF")
            for col_idx, h in enumerate(headers, start=1):
                cell = ws.cell(row=start_row, column=col_idx, value=h.replace("_", " ").title())
                cell.fill = header_fill
                cell.font = header_font
                cell.alignment = Alignment(horizontal="left")

            for r_idx, row in enumerate(rows, start=start_row + 1):
                for c_idx, key in enumerate(headers, start=1):
                    ws.cell(row=r_idx, column=c_idx, value=row.get(key))

            for col in ws.columns:
                max_len = max(len(str(c.value or "")) for c in col)
                ws.column_dimensions[col[0].column_letter].width = min(max(max_len + 4, 14), 38)
        else:
            ws.cell(row=start_row, column=1, value="No records matched this reporting period.")

        buf = BytesIO()
        wb.save(buf)
        buf.seek(0)
        filename = f"mediintel-{report_type.lower()}-{period.lower()}.xlsx"
        return buf.getvalue(), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", filename

    # PDF via ReportLab
    buf = BytesIO()
    doc = SimpleDocTemplate(buf, pagesize=landscape(A4), leftMargin=28, rightMargin=28, topMargin=28, bottomMargin=28)
    styles = getSampleStyleSheet()
    elements = [
        Paragraph(f"<b>MediIntel — {title}</b>", styles["Title"]),
        Paragraph(
            f"<b>Reporting Period:</b> {period_label} &nbsp;|&nbsp; "
            f"<b>Data Source:</b> {data_source} &nbsp;|&nbsp; "
            f"<b>Generated:</b> {generated_at} &nbsp;|&nbsp; "
            f"<b>Role Scope:</b> {actor.role}",
            styles["Normal"],
        ),
        Spacer(1, 14),
    ]

    if rows:
        headers = list(rows[0].keys())
        table_data = [[h.replace("_", " ").title() for h in headers]]
        for row in rows[:200]:
            table_data.append([str(row.get(k) if row.get(k) is not None else "—") for k in headers])

        table = Table(table_data, repeatRows=1)
        table.setStyle(
            TableStyle(
                [
                    ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#0F5C6E")),
                    ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
                    ("FONTNAME", (0, 0), (-1, 0), "Helvetica-Bold"),
                    ("FONTSIZE", (0, 0), (-1, -1), 8),
                    ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, colors.HexColor("#F6F8FA")]),
                    ("GRID", (0, 0), (-1, -1), 0.4, colors.HexColor("#CBD5E1")),
                    ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
                    ("TOPPADDING", (0, 0), (-1, -1), 5),
                    ("BOTTOMPADDING", (0, 0), (-1, -1), 5),
                ]
            )
        )
        elements.append(table)
    else:
        elements.append(Paragraph("No records matched this reporting period.", styles["Normal"]))

    doc.build(elements)
    buf.seek(0)
    filename = f"mediintel-{report_type.lower()}-{period.lower()}.pdf"
    return buf.getvalue(), "application/pdf", filename
