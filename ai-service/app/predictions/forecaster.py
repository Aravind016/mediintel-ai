from datetime import date, timedelta
from typing import Any
import numpy as np
import pandas as pd
from sklearn.linear_model import Ridge
from sklearn.metrics import mean_absolute_error, root_mean_squared_error

from app.database.ro_db import execute_ro_query
from app.security.auth import AuthenticatedActor

DISCLAIMER = (
    "Predictions are statistical estimates derived from historical hospital records and should "
    "not be treated as guaranteed clinical or operational outcomes."
)


def _forecast_daily_series(
    dates: list[str],
    horizon_days: int = 7,
    series_label: str = "Daily demand",
) -> dict[str, Any]:
    if not dates:
        return {
            "model_name": "Insufficient Data",
            "historical_days": 0,
            "data_coverage": "No historical records available",
            "evaluation_metrics": None,
            "model_limitations": f"No historical records exist for {series_label}; prediction unavailable.",
            "forecast": [],
        }

    s = pd.Series(pd.to_datetime(dates)).dt.date.value_counts().sort_index()
    full_idx = pd.date_range(start=min(s.index), end=max(date.today(), max(s.index)), freq="D").date
    daily = s.reindex(full_idx, fill_value=0).astype(float)

    n_days = len(daily)
    coverage = f"{full_idx[0].isoformat()} to {full_idx[-1].isoformat()} ({int(s.sum())} event(s) across {n_days} day(s))"

    start_forecast = date.today() + timedelta(days=1)
    future_dates = [start_forecast + timedelta(days=i) for i in range(horizon_days)]

    if n_days >= 6 and int(s.sum()) >= 4:
        X = np.array([[i, d.weekday()] for i, d in enumerate(full_idx)], dtype=float)
        y = daily.values
        split = max(3, int(n_days * 0.75))
        if split < n_days:
            eval_model = Ridge(alpha=1.0).fit(X[:split], y[:split])
            y_pred_val = np.clip(eval_model.predict(X[split:]), 0, None)
            mae = round(float(mean_absolute_error(y[split:], y_pred_val)), 3)
            rmse = round(float(root_mean_squared_error(y[split:], y_pred_val)), 3)
            metrics = {"mae": mae, "rmse": rmse, "validation_days": int(n_days - split)}
        else:
            metrics = {"mae": None, "rmse": None, "note": "Insufficient holdout days"}

        model = Ridge(alpha=1.0).fit(X, y)
        X_fut = np.array([[n_days + i, d.weekday()] for i, d in enumerate(future_dates)], dtype=float)
        preds = np.clip(model.predict(X_fut), 0, None)
        model_name = "Scikit-learn Ridge Regression (Trend + Weekday)"
        limitations = (
            "Synthetic/early operational dataset; linear trend assumes stable scheduling without sudden epidemic surges."
        )
    else:
        baseline = float(daily.mean()) if n_days > 0 else 0.0
        preds = np.full(horizon_days, baseline)
        metrics = {"note": "Fewer than 6 historical days available; baseline moving average applied instead of ML fit."}
        model_name = "Baseline Mean Estimator (Pre-ML Fallback)"
        limitations = "Requires at least 6 distinct historical days for trained Ridge regression evaluation."

    forecast_points = [
        {"date": d.isoformat(), "weekday": d.strftime("%a"), "predicted_count": round(float(val), 2)}
        for d, val in zip(future_dates, preds)
    ]

    return {
        "model_name": model_name,
        "historical_days": int(n_days),
        "data_coverage": coverage,
        "evaluation_metrics": metrics,
        "model_limitations": limitations,
        "forecast": forecast_points,
    }


def build_predictions(actor: AuthenticatedActor, horizon_days: int = 7) -> dict[str, Any]:
    role = actor.role
    period_label = f"Next {horizon_days} days ({(date.today() + timedelta(days=1)).isoformat()} to {(date.today() + timedelta(days=horizon_days)).isoformat()})"

    result: dict[str, Any] = {
        "role_scope": role,
        "prediction_period": period_label,
        "disclaimer": DISCLAIMER,
        "predictions": {},
    }

    if role in ("ADMIN", "STAFF"):
        adm_rows = execute_ro_query("SELECT admission_date FROM v_ai_admissions_beds WHERE admission_date IS NOT NULL")
        adm_dates = [str(r["admission_date"])[:10] for r in adm_rows]
        result["predictions"]["bed_demand"] = _forecast_daily_series(
            adm_dates, horizon_days=horizon_days, series_label="Inpatient Bed Demand"
        )

        inv_rows = execute_ro_query(
            "SELECT sku, item_name, category, quantity_available, min_stock_level, unit FROM v_ai_inventory_status"
        )
        inv_risks = []
        for row in inv_rows:
            qty = float(row["quantity_available"])
            min_lvl = max(float(row["min_stock_level"]), 1.0)
            ratio = qty / min_lvl
            risk = "CRITICAL" if qty <= min_lvl else ("WARNING" if ratio <= 1.35 else "NORMAL")
            if risk != "NORMAL":
                inv_risks.append(
                    {
                        "sku": row["sku"],
                        "item_name": row["item_name"],
                        "quantity_available": int(qty),
                        "min_stock_level": int(min_lvl),
                        "suggested_reorder_qty": max(int(min_lvl * 2 - qty), 10),
                        "risk_level": risk,
                    }
                )
        result["predictions"]["inventory_requirements"] = {
            "model_name": "Threshold & Safety-Buffer Heuristic (Rule-Based)",
            "data_coverage": f"{len(inv_rows)} inventory SKU(s)",
            "model_limitations": "Static safety-buffer forecast used until multi-month stock-out transaction velocity accumulates.",
            "items_needing_restock": inv_risks,
        }

        eq_rows = execute_ro_query(
            "SELECT asset_code, equipment_name, status, next_maintenance_date FROM v_ai_equipment_status"
        )
        cutoff = (date.today() + timedelta(days=30)).isoformat()
        due_soon = [
            e
            for e in eq_rows
            if e["status"] == "MAINTENANCE" or (e.get("next_maintenance_date") and str(e["next_maintenance_date"]) <= cutoff)
        ]
        result["predictions"]["equipment_maintenance"] = {
            "model_name": "Maintenance Window Schedule Estimator",
            "data_coverage": f"{len(eq_rows)} biomedical equipment record(s)",
            "model_limitations": "Based on registered next_maintenance_date and current MAINTENANCE status; usage-hour telemetry is not recorded.",
            "due_within_30_days": due_soon,
        }

    if role in ("ADMIN", "STAFF", "DOCTOR"):
        if role == "DOCTOR" and actor.doctor_id is not None:
            appt_rows = execute_ro_query(
                "SELECT appointment_date FROM v_ai_appointments WHERE doctor_id = %s",
                (actor.doctor_id,),
            )
        else:
            appt_rows = execute_ro_query("SELECT appointment_date FROM v_ai_appointments")
        appt_dates = [str(r["appointment_date"])[:10] for r in appt_rows if r.get("appointment_date")]
        result["predictions"]["appointment_demand"] = _forecast_daily_series(
            appt_dates, horizon_days=horizon_days, series_label="Appointment Demand"
        )

    if role == "BILLING":
        bill_rows = execute_ro_query("SELECT bill_date, total_amount, paid_amount FROM v_ai_billing_summary WHERE payment_status <> 'CANCELLED'")
        bill_dates = [str(r["bill_date"])[:10] for r in bill_rows if r.get("bill_date")]
        result["predictions"]["billing_volume"] = _forecast_daily_series(
            bill_dates, horizon_days=horizon_days, series_label="Daily Invoice Count"
        )

    return result
