-- ============================================================================
-- MediIntel AI - Read-Only Views for the Python FastAPI AI Service
-- Phase 2: Controlled Read-Only Analytics & Query Layer
-- ============================================================================

USE hospital_db;

CREATE OR REPLACE VIEW v_ai_patient_stats AS
SELECT
    p.id AS patient_id,
    p.patient_code,
    p.age,
    p.gender,
    p.blood_group,
    DATE(p.created_at) AS registered_date,
    YEAR(p.created_at) AS registered_year,
    MONTH(p.created_at) AS registered_month
FROM patients p;

CREATE OR REPLACE VIEW v_ai_appointments AS
SELECT
    a.id AS appointment_id,
    a.appointment_code,
    a.patient_id,
    a.doctor_id,
    u.full_name AS doctor_name,
    d.name AS department_name,
    a.appointment_date,
    a.start_time,
    a.end_time,
    a.status,
    YEAR(a.appointment_date) AS appointment_year,
    MONTH(a.appointment_date) AS appointment_month
FROM appointments a
JOIN doctors doc ON doc.id = a.doctor_id
JOIN users u ON u.id = doc.user_id
JOIN departments d ON d.id = a.department_id;

CREATE OR REPLACE VIEW v_ai_admissions_beds AS
SELECT
    adm.id AS admission_id,
    adm.admission_code,
    adm.patient_id,
    adm.admitting_doctor_id,
    w.id AS ward_id,
    w.name AS ward_name,
    w.ward_type,
    b.id AS bed_id,
    b.bed_number,
    b.status AS bed_status,
    adm.severity,
    adm.status AS admission_status,
    adm.admission_date,
    adm.discharge_date
FROM admissions adm
JOIN wards w ON w.id = adm.ward_id
LEFT JOIN beds b ON b.id = adm.bed_id;

CREATE OR REPLACE VIEW v_ai_bed_inventory AS
SELECT
    w.id AS ward_id,
    w.name AS ward_name,
    w.ward_type,
    w.total_capacity,
    COUNT(b.id) AS total_beds,
    SUM(CASE WHEN b.status = 'AVAILABLE' THEN 1 ELSE 0 END) AS available_beds,
    SUM(CASE WHEN b.status = 'OCCUPIED' THEN 1 ELSE 0 END) AS occupied_beds,
    SUM(CASE WHEN b.status = 'MAINTENANCE' THEN 1 ELSE 0 END) AS maintenance_beds
FROM wards w
LEFT JOIN beds b ON b.ward_id = w.id
GROUP BY w.id, w.name, w.ward_type, w.total_capacity;

CREATE OR REPLACE VIEW v_ai_doctor_workload AS
SELECT
    doc.id AS doctor_id,
    doc.doctor_code,
    u.full_name AS doctor_name,
    d.name AS department_name,
    doc.specialization,
    doc.is_available,
    doc.max_daily_appointments,
    COUNT(a.id) AS total_appointments,
    SUM(CASE WHEN a.status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_appointments,
    SUM(CASE WHEN a.status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled_appointments,
    SUM(CASE WHEN a.status IN ('SCHEDULED', 'CONFIRMED') THEN 1 ELSE 0 END) AS upcoming_appointments
FROM doctors doc
JOIN users u ON u.id = doc.user_id
JOIN departments d ON d.id = doc.department_id
LEFT JOIN appointments a ON a.doctor_id = doc.id
GROUP BY doc.id, doc.doctor_code, u.full_name, d.name, doc.specialization, doc.is_available, doc.max_daily_appointments;

CREATE OR REPLACE VIEW v_ai_diagnostics AS
SELECT
    dt.id AS test_id,
    dt.test_code,
    dt.patient_id,
    dt.ordered_by_doctor_id,
    dt.test_name,
    dt.test_category,
    dt.priority,
    dt.status,
    dt.ordered_at,
    dt.completed_at,
    dt.cost,
    lr.is_abnormal
FROM diagnostic_tests dt
LEFT JOIN lab_reports lr ON lr.diagnostic_test_id = dt.id;

CREATE OR REPLACE VIEW v_ai_equipment_status AS
SELECT
    e.id AS equipment_id,
    e.asset_code,
    e.name AS equipment_name,
    e.category,
    d.name AS department_name,
    e.status,
    e.last_maintenance_date,
    e.next_maintenance_date
FROM equipment e
LEFT JOIN departments d ON d.id = e.department_id;

CREATE OR REPLACE VIEW v_ai_inventory_status AS
SELECT
    i.id AS item_id,
    i.sku,
    i.name AS item_name,
    i.category,
    i.quantity_available,
    i.unit,
    i.min_stock_level,
    i.unit_price,
    i.expiry_date,
    CASE WHEN i.quantity_available <= i.min_stock_level THEN 1 ELSE 0 END AS is_low_stock
FROM inventory_items i;

CREATE OR REPLACE VIEW v_ai_billing_summary AS
SELECT
    b.id AS bill_id,
    b.bill_number,
    b.patient_id,
    b.bill_date,
    b.due_date,
    b.subtotal,
    b.tax_amount,
    b.discount_amount,
    b.total_amount,
    b.paid_amount,
    (b.total_amount - b.paid_amount) AS pending_amount,
    b.payment_status,
    COALESCE(d.name, 'General') AS department_name
FROM bills b
LEFT JOIN appointments a ON a.id = b.appointment_id
LEFT JOIN departments d ON d.id = a.department_id;
