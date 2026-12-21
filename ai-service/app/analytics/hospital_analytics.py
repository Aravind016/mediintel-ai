from typing import Any
import pandas as pd

from app.database.ro_db import execute_ro_query
from app.security.auth import AuthenticatedActor


def _summarize_workload(rows: list[dict[str, Any]]) -> list[str]:
    if not rows:
        return ["No doctor workload records available yet."]
    df = pd.DataFrame(rows)
    avg_total = float(df["total_appointments"].mean())
    insights = [
        f"Average scheduled volume is {avg_total:.1f} appointments per clinician across {len(df)} doctor(s) (operational load only; not a clinical quality score)."
    ]
    top = df.sort_values("total_appointments", ascending=False).iloc[0]
    low = df.sort_values("total_appointments", ascending=True).iloc[0]
    if len(df) > 1 and int(top["total_appointments"]) > int(low["total_appointments"]) + 2:
        insights.append(
            f"Scheduling spread detected: {top['doctor_name']} ({int(top['total_appointments'])} total) vs. "
            f"{low['doctor_name']} ({int(low['total_appointments'])} total). Consider balancing routine slots in {top['department_name']}."
        )
    near_cap = df[df["upcoming_appointments"] >= df["max_daily_appointments"] * 0.8]
    for _, row in near_cap.iterrows():
        insights.append(
            f"{row['doctor_name']} has {int(row['upcoming_appointments'])} upcoming bookings against a daily capacity of {int(row['max_daily_appointments'])}."
        )
    return insights


def _financial_insights(bills: list[dict[str, Any]]) -> list[str]:
    if not bills:
        return ["No billing records available for financial analysis."]
    df = pd.DataFrame(bills)
    active = df[df["payment_status"] != "CANCELLED"]
    if active.empty:
        return ["Only cancelled bills exist in the current ledger."]
    total_billed = float(active["total_amount"].sum())
    collected = float(active["paid_amount"].sum())
    pending = float(active["pending_amount"].sum())
    rate = (collected / total_billed * 100.0) if total_billed > 0 else 0.0
    insights = [
        f"Overall collection rate stands at {rate:.1f}% (₹{collected:,.2f} collected of ₹{total_billed:,.2f} billed).",
        f"Outstanding receivables total ₹{pending:,.2f} across {int((active['pending_amount'] > 0).sum())} open invoice(s).",
    ]
    dept_rev = active.groupby("department_name")["total_amount"].sum().sort_values(ascending=False)
    if not dept_rev.empty:
        top_dept = dept_rev.index[0]
        insights.append(f"Highest billing volume originates from {top_dept} (₹{float(dept_rev.iloc[0]):,.2f}).")
    return insights


def build_analytics_overview(actor: AuthenticatedActor) -> dict[str, Any]:
    role = actor.role
    payload: dict[str, Any] = {
        "role_scope": role,
        "data_source": "hospital_db read-only v_ai_* views",
        "reporting_period": "All recorded operational data (live snapshot)",
    }

    if role == "DOCTOR" and actor.doctor_id is not None:
        appts = execute_ro_query(
            "SELECT * FROM v_ai_appointments WHERE doctor_id = %s",
            (actor.doctor_id,),
        )
        wl = execute_ro_query(
            "SELECT * FROM v_ai_doctor_workload WHERE doctor_id = %s",
            (actor.doctor_id,),
        )
        diags = execute_ro_query(
            "SELECT test_category, priority, status, cost FROM v_ai_diagnostics WHERE ordered_by_doctor_id = %s",
            (actor.doctor_id,),
        )
        appt_df = pd.DataFrame(appts) if appts else pd.DataFrame(columns=["status", "department_name"])
        status_counts = appt_df["status"].value_counts().to_dict() if not appt_df.empty else {}
        payload.update(
            {
                "appointment_statuses": [{"status": k, "count": int(v)} for k, v in status_counts.items()],
                "doctor_workload": wl,
                "workload_insights": _summarize_workload(wl),
                "diagnostics_summary": {
                    "total_orders": len(diags),
                    "pending_orders": sum(1 for d in diags if d["status"] in ("ORDERED", "SAMPLE_COLLECTED", "IN_PROGRESS")),
                    "completed_orders": sum(1 for d in diags if d["status"] == "COMPLETED"),
                },
            }
        )
        return payload

    if role in ("ADMIN", "STAFF"):
        wards = execute_ro_query("SELECT * FROM v_ai_bed_inventory ORDER BY ward_name ASC")
        appts = execute_ro_query("SELECT * FROM v_ai_appointments")
        adms = execute_ro_query("SELECT severity, admission_status, ward_name, admission_date FROM v_ai_admissions_beds")
        diags = execute_ro_query("SELECT test_category, priority, status FROM v_ai_diagnostics")
        equip = execute_ro_query("SELECT status, category FROM v_ai_equipment_status")
        inv = execute_ro_query("SELECT category, quantity_available, min_stock_level, is_low_stock FROM v_ai_inventory_status")
        wl = execute_ro_query("SELECT * FROM v_ai_doctor_workload ORDER BY total_appointments DESC")

        appt_df = pd.DataFrame(appts) if appts else pd.DataFrame(columns=["department_name", "status"])
        dept_demand = (
            appt_df.groupby("department_name").size().reset_index(name="appointments").sort_values("appointments", ascending=False).to_dict("records")
            if not appt_df.empty
            else []
        )
        appt_statuses = (
            appt_df["status"].value_counts().reset_index(name="count").rename(columns={"index": "status"}).to_dict("records")
            if not appt_df.empty
            else []
        )
        # Normalize Pandas >=2.0 value_counts column naming
        for row in appt_statuses:
            if "status" not in row and len(row) >= 2:
                keys = [k for k in row.keys() if k != "count"]
                row["status"] = row.pop(keys[0])

        payload.update(
            {
                "ward_occupancy": wards,
                "department_demand": dept_demand,
                "appointment_statuses": appt_statuses,
                "doctor_workload": wl,
                "workload_insights": _summarize_workload(wl),
                "admissions_summary": {
                    "total": len(adms),
                    "active": sum(1 for a in adms if a["admission_status"] == "ADMITTED"),
                    "critical_high": sum(1 for a in adms if a["severity"] in ("HIGH", "CRITICAL")),
                },
                "diagnostics_summary": {
                    "total_orders": len(diags),
                    "pending_orders": sum(1 for d in diags if d["status"] in ("ORDERED", "SAMPLE_COLLECTED", "IN_PROGRESS")),
                    "completed_orders": sum(1 for d in diags if d["status"] == "COMPLETED"),
                },
                "equipment_summary": {
                    "total": len(equip),
                    "available": sum(1 for e in equip if e["status"] == "AVAILABLE"),
                    "in_use": sum(1 for e in equip if e["status"] == "IN_USE"),
                    "maintenance": sum(1 for e in equip if e["status"] == "MAINTENANCE"),
                },
                "inventory_summary": {
                    "total_items": len(inv),
                    "low_stock_count": sum(1 for i in inv if int(i["is_low_stock"]) == 1),
                },
            }
        )

    if role == "ADMIN":
        pats = execute_ro_query(
            "SELECT DATE_FORMAT(registered_date, '%Y-%m') AS month, COUNT(*) AS count FROM v_ai_patient_stats GROUP BY DATE_FORMAT(registered_date, '%Y-%m') ORDER BY month ASC"
        )
        payload["patient_registration_trend"] = pats

    if role in ("ADMIN", "BILLING"):
        bills = execute_ro_query("SELECT * FROM v_ai_billing_summary")
        bill_df = pd.DataFrame(bills) if bills else pd.DataFrame()
        if not bill_df.empty:
            active_df = bill_df[bill_df["payment_status"] != "CANCELLED"]
            dept_rev = (
                active_df.groupby("department_name")[["total_amount", "paid_amount", "pending_amount"]]
                .sum()
                .reset_index()
                .to_dict("records")
            )
            monthly_rev = (
                active_df.assign(month=active_df["bill_date"].astype(str).str.slice(0, 7))
                .groupby("month")[["total_amount", "paid_amount", "pending_amount"]]
                .sum()
                .reset_index()
                .sort_values("month")
                .to_dict("records")
            )
        else:
            dept_rev, monthly_rev = [], []

        payload["financial_analytics"] = {
            "department_revenue": dept_rev,
            "monthly_revenue": monthly_rev,
            "insights": _financial_insights(bills),
        }

    return payload
