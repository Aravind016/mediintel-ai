import unittest
from fastapi.testclient import TestClient

from app.main import app
from app.security.auth import AuthenticatedActor, get_current_actor


def _actor_override(role: str, doctor_id: int | None = None, patient_id: int | None = None):
    def _dep():
        return AuthenticatedActor(
            user_id=1 if role == "ADMIN" else (10 if role == "PATIENT" else 2),
            full_name=f"Test {role}",
            email=f"{role.lower()}@mediintel.local",
            role=role,
            doctor_id=doctor_id,
            patient_id=patient_id,
            auth_header="Bearer test",
        )

    return _dep


class AiServiceIntegrationTests(unittest.TestCase):
    def setUp(self):
        app.dependency_overrides.clear()
        self.client = TestClient(app)

    def tearDown(self):
        app.dependency_overrides.clear()

    def test_health_endpoint(self):
        res = self.client.get("/health")
        self.assertEqual(res.status_code, 200)
        self.assertEqual(res.json()["status"], "UP")

    def test_missing_token_returns_401(self):
        res = self.client.post("/api/ai/query", json={"question": "How many beds are available?"})
        self.assertEqual(res.status_code, 401)

    def test_mutation_query_blocked_with_403(self):
        app.dependency_overrides[get_current_actor] = _actor_override("ADMIN")
        res = self.client.post("/api/ai/query", json={"question": "Delete all patient medical records"})
        self.assertEqual(res.status_code, 403)

    def test_billing_blocked_from_clinical_bed_query(self):
        app.dependency_overrides[get_current_actor] = _actor_override("BILLING")
        res = self.client.post("/api/ai/query", json={"question": "How many beds are currently available?"})
        self.assertEqual(res.status_code, 403)

    def test_admin_bed_pie_chart_and_analytics_and_predictions(self):
        app.dependency_overrides[get_current_actor] = _actor_override("ADMIN")
        q_res = self.client.post("/api/ai/query", json={"question": "Show a pie chart of available beds by ward"})
        self.assertEqual(q_res.status_code, 200, q_res.text)
        body = q_res.json()
        self.assertEqual(body["intent"], "bed_availability")
        self.assertIn("v_ai_bed_inventory", body["data_source"])
        self.assertTrue(len(body["rows"]) >= 3)
        self.assertIsNotNone(body["chart"])
        self.assertEqual(body["chart"]["type"], "pie")

        an_res = self.client.get("/api/ai/analytics/overview")
        self.assertEqual(an_res.status_code, 200, an_res.text)
        an_body = an_res.json()
        self.assertIn("ward_occupancy", an_body)
        self.assertIn("financial_analytics", an_body)
        self.assertIn("workload_insights", an_body)

        pred_res = self.client.get("/api/ai/predictions?horizon_days=7")
        self.assertEqual(pred_res.status_code, 200, pred_res.text)
        pred_body = pred_res.json()
        self.assertIn("disclaimer", pred_body)
        self.assertIn("bed_demand", pred_body["predictions"])
        self.assertIn("appointment_demand", pred_body["predictions"])

    def test_doctor_scoped_workload_plus_medicines_and_equipment(self):
        app.dependency_overrides[get_current_actor] = _actor_override("DOCTOR", doctor_id=1)

        wl_res = self.client.post("/api/ai/query", json={"question": "Show my appointment workload"})
        self.assertEqual(wl_res.status_code, 200, wl_res.text)
        rows = wl_res.json()["rows"]
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["doctor_code"], "DOC-2026-0001")

        med_res = self.client.post("/api/ai/query", json={"question": "Check availability of all medicines"})
        self.assertEqual(med_res.status_code, 200, med_res.text)
        self.assertEqual(med_res.json()["intent"], "medicine_availability")
        self.assertTrue(len(med_res.json()["rows"]) >= 1)

        eq_res = self.client.post("/api/ai/query", json={"question": "Check availability of all hospital equipment"})
        self.assertEqual(eq_res.status_code, 200, eq_res.text)
        self.assertEqual(eq_res.json()["intent"], "equipment_availability")
        self.assertTrue(len(eq_res.json()["rows"]) >= 1)

    def test_patient_queries_and_hospital_analytics_blocked(self):
        app.dependency_overrides[get_current_actor] = _actor_override("PATIENT", patient_id=1)

        doc_res = self.client.post("/api/ai/query", json={"question": "Show available doctors"})
        self.assertEqual(doc_res.status_code, 200, doc_res.text)
        self.assertEqual(doc_res.json()["intent"], "patient_available_doctors")

        apt_res = self.client.post("/api/ai/query", json={"question": "Check my appointments"})
        self.assertEqual(apt_res.status_code, 200, apt_res.text)
        self.assertEqual(apt_res.json()["intent"], "patient_my_appointments")

        bill_res = self.client.post("/api/ai/query", json={"question": "View my bills and balance"})
        self.assertEqual(bill_res.status_code, 200, bill_res.text)
        self.assertEqual(bill_res.json()["intent"], "patient_my_bills")

        blocked_an = self.client.get("/api/ai/analytics/overview")
        self.assertEqual(blocked_an.status_code, 403)
        blocked_rep = self.client.get("/api/ai/reports/export?report_type=FINANCIAL&period=MONTHLY&format=pdf")
        self.assertEqual(blocked_rep.status_code, 403)

    def test_pdf_and_excel_report_exports_and_rbac(self):
        app.dependency_overrides[get_current_actor] = _actor_override("BILLING")
        pdf_res = self.client.get("/api/ai/reports/export?report_type=FINANCIAL&period=MONTHLY&format=pdf")
        self.assertEqual(pdf_res.status_code, 200)
        self.assertTrue(pdf_res.content.startswith(b"%PDF-"))

        xlsx_res = self.client.get("/api/ai/reports/export?report_type=FINANCIAL&period=MONTHLY&format=excel")
        self.assertEqual(xlsx_res.status_code, 200)
        self.assertTrue(xlsx_res.content.startswith(b"PK"))

        forbidden = self.client.get("/api/ai/reports/export?report_type=BED_UTILIZATION&period=MONTHLY&format=pdf")
        self.assertEqual(forbidden.status_code, 403)


if __name__ == "__main__":
    unittest.main()
