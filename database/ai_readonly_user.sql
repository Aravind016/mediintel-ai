-- ============================================================================
-- MediIntel AI - Optional Read-Only MySQL User for Python FastAPI AI Service
-- Run this as a MySQL admin user if you want a dedicated read-only account
-- restricted solely to the v_ai_* views in hospital_db.
-- Replace 'CHANGE_ME_RO_PASSWORD' before running and match ai-service/.env.
-- ============================================================================

CREATE USER IF NOT EXISTS 'mediintel_ai_ro'@'localhost' IDENTIFIED BY 'CHANGE_ME_RO_PASSWORD';
CREATE USER IF NOT EXISTS 'mediintel_ai_ro'@'127.0.0.1' IDENTIFIED BY 'CHANGE_ME_RO_PASSWORD';

GRANT SELECT ON hospital_db.v_ai_patient_stats TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_appointments TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_admissions_beds TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_bed_inventory TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_doctor_workload TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_diagnostics TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_equipment_status TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_inventory_status TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';
GRANT SELECT ON hospital_db.v_ai_billing_summary TO 'mediintel_ai_ro'@'localhost', 'mediintel_ai_ro'@'127.0.0.1';

FLUSH PRIVILEGES;
