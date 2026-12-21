-- ============================================================================
-- MediIntel AI - Synthetic Development Seed Data
-- Phase 2: Development & Testing Dataset (All data is synthetic)
-- Default password for all seeded accounts: Password@123
-- ============================================================================

USE hospital_db;

SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE system_settings;
TRUNCATE TABLE audit_logs;
TRUNCATE TABLE notifications;
TRUNCATE TABLE payments;
TRUNCATE TABLE bill_items;
TRUNCATE TABLE bills;
TRUNCATE TABLE inventory_transactions;
TRUNCATE TABLE inventory_items;
TRUNCATE TABLE equipment_allocations;
TRUNCATE TABLE equipment;
TRUNCATE TABLE lab_reports;
TRUNCATE TABLE diagnostic_tests;
TRUNCATE TABLE prescriptions;
TRUNCATE TABLE medical_records;
TRUNCATE TABLE bed_allocations;
TRUNCATE TABLE admissions;
TRUNCATE TABLE appointments;
TRUNCATE TABLE doctor_leaves;
TRUNCATE TABLE doctor_schedules;
TRUNCATE TABLE beds;
TRUNCATE TABLE wards;
TRUNCATE TABLE staff;
TRUNCATE TABLE doctors;
TRUNCATE TABLE patients;
TRUNCATE TABLE departments;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Users (BCrypt hash for 'Password@123')
INSERT INTO users (id, full_name, email, password_hash, phone, role, status) VALUES
(1, 'Kavita Rao (Admin)', 'admin@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000001', 'ADMIN', 'ACTIVE'),
(2, 'Dr. Aarav Sharma', 'dr.sharma@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000002', 'DOCTOR', 'ACTIVE'),
(3, 'Dr. Neha Patel', 'dr.patel@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000003', 'DOCTOR', 'ACTIVE'),
(4, 'Dr. Vikram Nair', 'dr.nair@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000004', 'DOCTOR', 'ACTIVE'),
(5, 'Dr. Sanya Iyer', 'dr.iyer@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000005', 'DOCTOR', 'ACTIVE'),
(6, 'Anita Menon', 'nurse.anita@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000006', 'STAFF', 'ACTIVE'),
(7, 'Rohan Verma', 'lab.rohan@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000007', 'STAFF', 'ACTIVE'),
(8, 'Deepak Joshi', 'staff.deepak@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000008', 'STAFF', 'ACTIVE'),
(9, 'Meera Krishnan', 'billing.meera@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000009', 'BILLING', 'ACTIVE'),
(10, 'Arjun Mehta', 'patient.arjun@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000010', 'PATIENT', 'ACTIVE'),
(11, 'Priya Deshmukh', 'patient.priya@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000011', 'PATIENT', 'ACTIVE'),
(12, 'Karthik Subramanian', 'patient.karthik@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000012', 'PATIENT', 'ACTIVE'),
(13, 'Fatima Sheikh', 'patient.fatima@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000013', 'PATIENT', 'ACTIVE'),
(14, 'Siddharth Roy', 'patient.siddharth@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000014', 'PATIENT', 'ACTIVE'),
(15, 'Lakshmi Narayanan', 'patient.lakshmi@mediintel.local', '$2a$10$3P82jlKfrOYYOTh/HAHZ8enRvWwrtyFUDcq3JpQ/Pii/U2xdtPAF.', '+91-9000000015', 'PATIENT', 'ACTIVE');

-- 2. Departments
INSERT INTO departments (id, name, code, description, is_active) VALUES
(1, 'Cardiology', 'CARD', 'Cardiac care, diagnostics, and interventional cardiology', 1),
(2, 'General Medicine', 'GMED', 'Internal medicine, primary care, and chronic disease management', 1),
(3, 'Emergency & Trauma', 'EMER', '24x7 emergency resuscitation and acute trauma care', 1),
(4, 'Orthopedics', 'ORTH', 'Musculoskeletal, fracture, and joint care', 1),
(5, 'Diagnostics & Lab', 'DIAG', 'Clinical pathology, biochemistry, and imaging services', 1);

-- 3. Patients
INSERT INTO patients (id, user_id, patient_code, date_of_birth, age, gender, blood_group, address, emergency_contact_name, emergency_contact_phone, allergies, chronic_conditions, medical_history_summary, created_at) VALUES
(1, 10, 'PAT-2026-0001', '1986-04-12', 40, 'MALE', 'O+', '14 MG Road, Bengaluru', 'Sunita Mehta', '+91-9800000001', 'Penicillin', 'Mild Hypertension', 'Managed hypertension on lifestyle and low-dose ACE inhibitor.', DATE_SUB(NOW(), INTERVAL 150 DAY)),
(2, 11, 'PAT-2026-0002', '1993-09-23', 33, 'FEMALE', 'A+', '22 Anna Nagar, Chennai', 'Rajesh Deshmukh', '+91-9800000002', 'None', 'None', 'No major chronic conditions.', DATE_SUB(NOW(), INTERVAL 120 DAY)),
(3, 12, 'PAT-2026-0003', '1970-11-05', 56, 'MALE', 'B+', '8 Jubilee Hills, Hyderabad', 'Meenakshi S', '+91-9800000003', 'Sulfa drugs', 'Type 2 Diabetes', 'Routine glycemic monitoring and cardiac screening.', DATE_SUB(NOW(), INTERVAL 90 DAY)),
(4, 13, 'PAT-2026-0004', '1998-01-19', 28, 'FEMALE', 'AB+', '45 Baner Road, Pune', 'Imran Sheikh', '+91-9800000004', 'None', 'Asthma', 'Mild seasonal asthma, carries inhaler.', DATE_SUB(NOW(), INTERVAL 60 DAY)),
(5, 14, 'PAT-2026-0005', '1962-07-30', 64, 'MALE', 'O-', '19 Salt Lake, Kolkata', 'Ananya Roy', '+91-9800000005', 'Aspirin', 'Coronary Artery Disease', 'Prior angioplasty (2023), regular cardiology follow-up.', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(6, 15, 'PAT-2026-0006', '2001-03-14', 25, 'FEMALE', 'B-', '7 Adyar, Chennai', 'Narayanan V', '+91-9800000006', 'None', 'None', 'Sports knee sprain evaluation.', DATE_SUB(NOW(), INTERVAL 10 DAY));

-- 4. Doctors
INSERT INTO doctors (id, user_id, department_id, doctor_code, license_number, specialization, qualifications, experience_years, consultation_fee, is_available, max_daily_appointments) VALUES
(1, 2, 1, 'DOC-2026-0001', 'MED-LIC-1001', 'Interventional Cardiology', 'MBBS, MD, DM (Cardiology)', 14, 1200.00, 1, 16),
(2, 3, 2, 'DOC-2026-0002', 'MED-LIC-1002', 'Internal Medicine', 'MBBS, MD (General Medicine)', 10, 700.00, 1, 20),
(3, 4, 3, 'DOC-2026-0003', 'MED-LIC-1003', 'Emergency Medicine', 'MBBS, MD (Emergency Medicine)', 9, 900.00, 1, 18),
(4, 5, 4, 'DOC-2026-0004', 'MED-LIC-1004', 'Orthopedic Surgery', 'MBBS, MS (Orthopedics)', 12, 1000.00, 1, 15);

-- 5. Staff
INSERT INTO staff (id, user_id, department_id, staff_code, staff_type, shift, qualifications) VALUES
(1, 6, 3, 'STF-2026-0001', 'NURSE', 'MORNING', 'B.Sc Nursing, ICU Certified'),
(2, 7, 5, 'STF-2026-0002', 'LAB_TECHNICIAN', 'MORNING', 'B.Sc MLT, Clinical Pathology'),
(3, 8, 2, 'STF-2026-0003', 'GENERAL', 'EVENING', 'Diploma in Hospital Operations');

-- 6. Wards (3 Core Wards: ICU, General Ward, Emergency Ward)
INSERT INTO wards (id, department_id, name, ward_type, floor_number, total_capacity, daily_rate, description) VALUES
(1, 1, 'ICU', 'ICU', 3, 10, 6500.00, 'Intensive Care Unit with continuous monitoring and ventilator support'),
(2, 2, 'General Ward', 'GENERAL', 2, 10, 1800.00, 'Standard inpatient recovery ward'),
(3, 3, 'Emergency Ward', 'EMERGENCY', 1, 10, 3200.00, 'Acute emergency observation and trauma stabilization ward');

-- 7. Beds (30 Beds total: 10 ICU, 10 General Ward, 10 Emergency Ward)
INSERT INTO beds (id, ward_id, bed_number, status, notes) VALUES
-- ICU (1..10)
(1, 1, 'ICU-01', 'OCCUPIED', 'Ventilator bay 1'),
(2, 1, 'ICU-02', 'OCCUPIED', 'Cardiac telemetry bay 2'),
(3, 1, 'ICU-03', 'AVAILABLE', NULL),
(4, 1, 'ICU-04', 'AVAILABLE', NULL),
(5, 1, 'ICU-05', 'AVAILABLE', NULL),
(6, 1, 'ICU-06', 'AVAILABLE', NULL),
(7, 1, 'ICU-07', 'AVAILABLE', NULL),
(8, 1, 'ICU-08', 'AVAILABLE', NULL),
(9, 1, 'ICU-09', 'AVAILABLE', NULL),
(10, 1, 'ICU-10', 'AVAILABLE', NULL),
-- General Ward (11..20)
(11, 2, 'GEN-01', 'OCCUPIED', 'Post-op monitoring'),
(12, 2, 'GEN-02', 'OCCUPIED', 'Diabetes stabilization'),
(13, 2, 'GEN-03', 'AVAILABLE', NULL),
(14, 2, 'GEN-04', 'AVAILABLE', NULL),
(15, 2, 'GEN-05', 'AVAILABLE', NULL),
(16, 2, 'GEN-06', 'AVAILABLE', NULL),
(17, 2, 'GEN-07', 'AVAILABLE', NULL),
(18, 2, 'GEN-08', 'AVAILABLE', NULL),
(19, 2, 'GEN-09', 'AVAILABLE', NULL),
(20, 2, 'GEN-10', 'AVAILABLE', NULL),
-- Emergency Ward (21..30)
(21, 3, 'EMG-01', 'OCCUPIED', 'Trauma bay 1'),
(22, 3, 'EMG-02', 'MAINTENANCE', 'Monitor calibration in progress'),
(23, 3, 'EMG-03', 'AVAILABLE', NULL),
(24, 3, 'EMG-04', 'AVAILABLE', NULL),
(25, 3, 'EMG-05', 'AVAILABLE', NULL),
(26, 3, 'EMG-06', 'AVAILABLE', NULL),
(27, 3, 'EMG-07', 'AVAILABLE', NULL),
(28, 3, 'EMG-08', 'AVAILABLE', NULL),
(29, 3, 'EMG-09', 'AVAILABLE', NULL),
(30, 3, 'EMG-10', 'AVAILABLE', NULL);

-- 8. Doctor Schedules
INSERT INTO doctor_schedules (doctor_id, day_of_week, start_time, end_time, slot_duration_minutes, is_active) VALUES
(1, 'MONDAY', '09:00:00', '13:00:00', 30, 1),
(1, 'WEDNESDAY', '09:00:00', '13:00:00', 30, 1),
(1, 'FRIDAY', '14:00:00', '18:00:00', 30, 1),
(2, 'MONDAY', '09:00:00', '17:00:00', 30, 1),
(2, 'TUESDAY', '09:00:00', '17:00:00', 30, 1),
(2, 'THURSDAY', '09:00:00', '17:00:00', 30, 1),
(3, 'TUESDAY', '08:00:00', '16:00:00', 30, 1),
(3, 'THURSDAY', '08:00:00', '16:00:00', 30, 1),
(3, 'SATURDAY', '09:00:00', '14:00:00', 30, 1),
(4, 'MONDAY', '10:00:00', '16:00:00', 30, 1),
(4, 'WEDNESDAY', '10:00:00', '16:00:00', 30, 1),
(4, 'FRIDAY', '10:00:00', '15:00:00', 30, 1);

-- 9. Doctor Leaves
INSERT INTO doctor_leaves (doctor_id, leave_date, reason, status) VALUES
(4, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'Orthopedic CME Conference', 'APPROVED');

-- 10. Appointments (Spanning past 6 months + upcoming for AI trends & scheduling)
INSERT INTO appointments (id, appointment_code, patient_id, doctor_id, department_id, appointment_date, start_time, end_time, status, reason, booked_by_user_id, active_slot_flag) VALUES
(1, 'APT-2026-0001', 1, 1, 1, DATE_SUB(CURDATE(), INTERVAL 140 DAY), '09:00:00', '09:30:00', 'COMPLETED', 'Hypertension follow-up', 10, NULL),
(2, 'APT-2026-0002', 2, 2, 2, DATE_SUB(CURDATE(), INTERVAL 110 DAY), '10:00:00', '10:30:00', 'COMPLETED', 'Seasonal fever & fatigue', 11, NULL),
(3, 'APT-2026-0003', 3, 2, 2, DATE_SUB(CURDATE(), INTERVAL 85 DAY), '11:00:00', '11:30:00', 'COMPLETED', 'Diabetes HbA1c review', 12, NULL),
(4, 'APT-2026-0004', 5, 1, 1, DATE_SUB(CURDATE(), INTERVAL 55 DAY), '09:30:00', '10:00:00', 'COMPLETED', 'Post-angioplasty checkup', 14, NULL),
(5, 'APT-2026-0005', 4, 2, 2, DATE_SUB(CURDATE(), INTERVAL 35 DAY), '14:00:00', '14:30:00', 'CANCELLED', 'Mild wheezing consultation', 13, NULL),
(6, 'APT-2026-0006', 1, 1, 1, DATE_SUB(CURDATE(), INTERVAL 20 DAY), '10:00:00', '10:30:00', 'COMPLETED', 'ECG and BP review', 10, NULL),
(7, 'APT-2026-0007', 6, 4, 4, DATE_SUB(CURDATE(), INTERVAL 7 DAY), '10:30:00', '11:00:00', 'COMPLETED', 'Right knee sprain assessment', 15, NULL),
(8, 'APT-2026-0008', 2, 2, 2, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '09:30:00', '10:00:00', 'SCHEDULED', 'Annual wellness check', 11, 1),
(9, 'APT-2026-0009', 3, 1, 1, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '10:00:00', '10:30:00', 'CONFIRMED', 'Cardiac risk evaluation', 12, 1),
(10, 'APT-2026-0010', 6, 4, 4, DATE_ADD(CURDATE(), INTERVAL 5 DAY), '11:00:00', '11:30:00', 'SCHEDULED', 'Physiotherapy progress check', 15, 1);

-- 11. Admissions (4 active + 2 historical discharged)
INSERT INTO admissions (id, admission_code, patient_id, admitting_doctor_id, ward_id, bed_id, severity, admission_date, discharge_date, reason, discharge_summary, status, admitted_by_user_id, discharged_by_user_id) VALUES
(1, 'ADM-2026-0001', 2, 2, 2, 13, 'LOW', DATE_SUB(NOW(), INTERVAL 90 DAY), DATE_SUB(NOW(), INTERVAL 87 DAY), 'Acute viral gastroenteritis & dehydration', 'Rehydrated and discharged in stable condition.', 'DISCHARGED', 6, 6),
(2, 'ADM-2026-0002', 1, 1, 1, 3, 'HIGH', DATE_SUB(NOW(), INTERVAL 45 DAY), DATE_SUB(NOW(), INTERVAL 41 DAY), 'Hypertensive urgency observation', 'BP stabilized on adjusted medication.', 'DISCHARGED', 6, 6),
(3, 'ADM-2026-0003', 5, 1, 1, 1, 'CRITICAL', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL, 'Acute chest discomfort & ST-segment monitoring', NULL, 'ADMITTED', 6, NULL),
(4, 'ADM-2026-0004', 3, 2, 1, 2, 'HIGH', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, 'Diabetic ketoacidosis stabilization', NULL, 'ADMITTED', 6, NULL),
(5, 'ADM-2026-0005', 4, 2, 2, 11, 'MEDIUM', DATE_SUB(NOW(), INTERVAL 4 DAY), NULL, 'Acute asthma exacerbation monitoring', NULL, 'ADMITTED', 6, NULL),
(6, 'ADM-2026-0006', 6, 4, 2, 12, 'MEDIUM', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 'Post-arthroscopy observation', NULL, 'ADMITTED', 6, NULL),
(7, 'ADM-2026-0007', 1, 3, 3, 21, 'HIGH', NOW(), NULL, 'Emergency arrhythmia triage', NULL, 'ADMITTED', 6, NULL);

-- 12. Bed Allocations
INSERT INTO bed_allocations (id, bed_id, patient_id, admission_id, allocated_by_user_id, allocated_at, released_at, priority_level, status, active_lock_flag, notes) VALUES
(1, 13, 2, 1, 6, DATE_SUB(NOW(), INTERVAL 90 DAY), DATE_SUB(NOW(), INTERVAL 87 DAY), 'LOW', 'RELEASED', NULL, 'Discharged'),
(2, 3, 1, 2, 6, DATE_SUB(NOW(), INTERVAL 45 DAY), DATE_SUB(NOW(), INTERVAL 41 DAY), 'HIGH', 'RELEASED', NULL, 'Discharged'),
(3, 1, 5, 3, 6, DATE_SUB(NOW(), INTERVAL 3 DAY), NULL, 'CRITICAL', 'ACTIVE', 1, 'ICU Bay 1 active'),
(4, 2, 3, 4, 6, DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, 'HIGH', 'ACTIVE', 1, 'ICU Bay 2 active'),
(5, 11, 4, 5, 6, DATE_SUB(NOW(), INTERVAL 4 DAY), NULL, 'MEDIUM', 'ACTIVE', 1, 'General Ward active'),
(6, 12, 6, 6, 6, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 'MEDIUM', 'ACTIVE', 1, 'General Ward active'),
(7, 21, 1, 7, 6, NOW(), NULL, 'HIGH', 'ACTIVE', 1, 'Emergency Ward active');

-- 13. Medical Records
INSERT INTO medical_records (id, record_code, patient_id, doctor_id, appointment_id, admission_id, visit_date, symptoms, diagnosis, treatment_plan, clinical_notes, vitals_summary, follow_up_date) VALUES
(1, 'REC-2026-0001', 1, 1, 6, NULL, DATE_SUB(NOW(), INTERVAL 20 DAY), 'Occasional morning headache', 'Essential Hypertension (Controlled)', 'Continue antihypertensive therapy and low-sodium diet', 'ECG normal sinus rhythm.', 'BP: 132/84 mmHg, HR: 74 bpm', DATE_ADD(CURDATE(), INTERVAL 30 DAY)),
(2, 'REC-2026-0002', 3, 2, 3, NULL, DATE_SUB(NOW(), INTERVAL 85 DAY), 'Fatigue, polyuria', 'Type 2 Diabetes Mellitus', 'Metformin dosage adjustment & diet counseling', 'Advised quarterly HbA1c.', 'BP: 128/80 mmHg, FBS: 146 mg/dL', DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
(3, 'REC-2026-0003', 6, 4, 7, NULL, DATE_SUB(NOW(), INTERVAL 7 DAY), 'Right knee pain after run', 'Grade II Medial Collateral Ligament Sprain', 'Knee brace, RICE protocol, physiotherapy', 'No ligament tear on clinical exam.', 'BP: 118/76 mmHg, SpO2: 99%', DATE_ADD(CURDATE(), INTERVAL 5 DAY));

-- 14. Prescriptions
INSERT INTO prescriptions (medical_record_id, patient_id, doctor_id, medication_name, dosage, frequency, duration_days, instructions) VALUES
(1, 1, 1, 'Amlodipine', '5 mg', 'Once daily', 30, 'Take after breakfast'),
(2, 3, 2, 'Metformin SR', '500 mg', 'Twice daily', 60, 'Take with meals'),
(3, 6, 4, 'Ibuprofen', '400 mg', 'Twice daily', 5, 'Take after food if pain persists');

-- 15. Diagnostic Tests
INSERT INTO diagnostic_tests (id, test_code, patient_id, ordered_by_doctor_id, assigned_staff_id, test_name, test_category, priority, status, ordered_at, completed_at, notes, cost) VALUES
(1, 'TST-2026-0001', 1, 1, 2, '12-Lead ECG & Lipid Profile', 'Cardiology', 'ROUTINE', 'COMPLETED', DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 19 DAY), 'Routine hypertension panel', 1200.00),
(2, 'TST-2026-0002', 5, 1, 2, 'Troponin-I & Cardiac Enzymes', 'Biochemistry', 'STAT', 'COMPLETED', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 'Urgent chest pain workup', 1800.00),
(3, 'TST-2026-0003', 3, 2, 2, 'HbA1c & Arterial Blood Gas', 'Pathology', 'URGENT', 'IN_PROGRESS', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, 'DKA monitoring', 950.00),
(4, 'TST-2026-0004', 6, 4, 2, 'Right Knee MRI', 'Radiology', 'ROUTINE', 'ORDERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 'Rule out meniscal injury', 4500.00);

-- 16. Lab Reports
INSERT INTO lab_reports (diagnostic_test_id, uploaded_by_staff_id, report_title, result_summary, findings, reference_range, is_abnormal, reported_at) VALUES
(1, 2, 'Lipid Profile & ECG Report', 'Borderline LDL cholesterol; normal sinus rhythm.', 'Total Cholesterol: 205 mg/dL, LDL: 132 mg/dL, HDL: 46 mg/dL', 'LDL < 100 mg/dL', 1, DATE_SUB(NOW(), INTERVAL 19 DAY)),
(2, 2, 'Cardiac Troponin-I Assay', 'Mildly elevated Troponin-I; repeat serial draw advised.', 'Troponin-I: 0.09 ng/mL', '< 0.04 ng/mL', 1, DATE_SUB(NOW(), INTERVAL 3 DAY));

-- 17. Equipment
INSERT INTO equipment (id, asset_code, name, category, department_id, serial_number, status, purchase_date, last_maintenance_date, next_maintenance_date, notes) VALUES
(1, 'EQP-001', 'Philips IntelliVue ICU Monitor', 'Patient Monitoring', 1, 'SN-PH-8821', 'IN_USE', '2024-02-10', '2026-08-01', DATE_ADD(CURDATE(), INTERVAL 45 DAY), 'Assigned to ICU-01'),
(2, 'EQP-002', 'Drager Evita Ventilator', 'Life Support', 1, 'SN-DR-4410', 'AVAILABLE', '2023-11-15', '2026-09-15', DATE_ADD(CURDATE(), INTERVAL 15 DAY), 'Ready for ICU deployment'),
(3, 'EQP-003', 'GE MAC 2000 ECG Machine', 'Diagnostics', 1, 'SN-GE-1193', 'AVAILABLE', '2024-06-20', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 60 DAY), 'Cardiology OPD'),
(4, 'EQP-004', 'Portable Defibrillator Zoll R-Series', 'Emergency', 3, 'SN-ZL-3029', 'MAINTENANCE', '2022-09-01', '2026-05-10', DATE_SUB(CURDATE(), INTERVAL 5 DAY), 'Battery pack replacement due');

-- 18. Equipment Allocations
INSERT INTO equipment_allocations (equipment_id, patient_id, department_id, allocated_by_user_id, allocated_at, status, active_lock_flag, purpose) VALUES
(1, 5, 1, 6, DATE_SUB(NOW(), INTERVAL 3 DAY), 'ACTIVE', 1, 'Continuous cardiac telemetry in ICU-01');

-- 19. Inventory Items (includes low-stock items for alert testing)
INSERT INTO inventory_items (id, sku, name, category, quantity_available, unit, min_stock_level, unit_price, supplier_name, supplier_contact, expiry_date, last_restocked_at) VALUES
(1, 'INV-MED-001', 'Paracetamol 500mg Tablets', 'MEDICATION', 450, 'STRIPS', 100, 25.00, 'MedCore Pharma', '+91-80-40001111', DATE_ADD(CURDATE(), INTERVAL 365 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY)),
(2, 'INV-MED-002', 'Epinephrine 1mg/mL Ampoules', 'MEDICATION', 12, 'AMPOULES', 25, 85.00, 'LifeLine Biologics', '+91-80-40002222', DATE_ADD(CURDATE(), INTERVAL 180 DAY), DATE_SUB(NOW(), INTERVAL 40 DAY)),
(3, 'INV-CON-001', 'Sterile Nitrile Gloves (Box of 100)', 'CONSUMABLE', 18, 'BOXES', 20, 320.00, 'SurgiSafe Supplies', '+91-44-30003333', DATE_ADD(CURDATE(), INTERVAL 540 DAY), DATE_SUB(NOW(), INTERVAL 15 DAY)),
(4, 'INV-SUR-001', 'IV Cannula 20G', 'SURGICAL', 220, 'UNITS', 50, 45.00, 'SurgiSafe Supplies', '+91-44-30003333', DATE_ADD(CURDATE(), INTERVAL 400 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(5, 'INV-LAB-001', 'Vacutainer EDTA Tubes (Pack of 100)', 'LAB_SUPPLY', 60, 'PACKS', 15, 480.00, 'DiagnoChem Ltd', '+91-22-50004444', DATE_ADD(CURDATE(), INTERVAL 300 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY));

-- 20. Inventory Transactions
INSERT INTO inventory_transactions (item_id, transaction_type, quantity, previous_quantity, new_quantity, reference_note, performed_by_user_id, transaction_date) VALUES
(1, 'STOCK_IN', 500, 0, 500, 'Initial monthly pharmacy restock', 8, DATE_SUB(NOW(), INTERVAL 20 DAY)),
(1, 'STOCK_OUT', 50, 500, 450, 'Ward dispensing', 6, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(2, 'STOCK_OUT', 18, 30, 12, 'Emergency & ICU usage', 6, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 'STOCK_OUT', 12, 30, 18, 'OPD & Lab consumption', 7, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- 21. Bills
INSERT INTO bills (id, bill_number, patient_id, admission_id, appointment_id, generated_by_user_id, bill_date, due_date, subtotal, tax_amount, discount_amount, total_amount, paid_amount, payment_status, notes) VALUES
(1, 'BILL-2026-0001', 1, NULL, 6, 9, DATE_SUB(CURDATE(), INTERVAL 19 DAY), DATE_SUB(CURDATE(), INTERVAL 12 DAY), 2400.00, 0.00, 0.00, 2400.00, 2400.00, 'PAID', 'Cardiology consultation + ECG & Lipid panel'),
(2, 'BILL-2026-0002', 2, 1, NULL, 9, DATE_SUB(CURDATE(), INTERVAL 87 DAY), DATE_SUB(CURDATE(), INTERVAL 80 DAY), 6100.00, 0.00, 500.00, 5600.00, 5600.00, 'PAID', '3-day General Ward stay & treatment'),
(3, 'BILL-2026-0003', 5, 3, NULL, 9, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 7 DAY), 22500.00, 0.00, 0.00, 22500.00, 10000.00, 'PARTIAL', 'ICU charges & Troponin-I diagnostics (advance paid)'),
(4, 'BILL-2026-0004', 6, NULL, 7, 9, DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 6 DAY), 5500.00, 0.00, 0.00, 5500.00, 0.00, 'PENDING', 'Orthopedic consult + Right Knee MRI');

-- 22. Bill Items
INSERT INTO bill_items (bill_id, item_type, description, quantity, unit_price, line_total) VALUES
(1, 'CONSULTATION', 'Cardiology Consultation - Dr. Aarav Sharma', 1, 1200.00, 1200.00),
(1, 'DIAGNOSTIC', '12-Lead ECG & Lipid Profile', 1, 1200.00, 1200.00),
(2, 'BED_CHARGE', 'General Ward Stay (3 days)', 3, 1800.00, 5400.00),
(2, 'CONSULTATION', 'Internal Medicine Consultation', 1, 700.00, 700.00),
(3, 'BED_CHARGE', 'ICU Stay (3 days)', 3, 6500.00, 19500.00),
(3, 'DIAGNOSTIC', 'Troponin-I & Cardiac Enzymes', 1, 1800.00, 1800.00),
(3, 'CONSULTATION', 'Cardiology Critical Care Review', 1, 1200.00, 1200.00),
(4, 'CONSULTATION', 'Orthopedics Consultation - Dr. Sanya Iyer', 1, 1000.00, 1000.00),
(4, 'DIAGNOSTIC', 'Right Knee MRI', 1, 4500.00, 4500.00);

-- 23. Payments
INSERT INTO payments (payment_reference, bill_id, patient_id, received_by_user_id, amount, payment_method, status, payment_date, transaction_notes) VALUES
('PAY-2026-0001', 1, 1, 9, 2400.00, 'UPI', 'PAID', DATE_SUB(NOW(), INTERVAL 19 DAY), 'Settled at billing counter'),
('PAY-2026-0002', 2, 2, 9, 5600.00, 'CARD', 'PAID', DATE_SUB(NOW(), INTERVAL 87 DAY), 'Discharge settlement'),
('PAY-2026-0003', 3, 5, 9, 10000.00, 'BANK_TRANSFER', 'PAID', DATE_SUB(NOW(), INTERVAL 2 DAY), 'ICU admission deposit');

-- 24. Notifications
INSERT INTO notifications (recipient_user_id, recipient_role, title, message, alert_type, channel, delivery_status, is_read, dedup_key, sent_at) VALUES
(1, 'ADMIN', 'Low Inventory Alert: Epinephrine', 'Epinephrine 1mg/mL Ampoules stock (12) is below minimum threshold (25).', 'LOW_INVENTORY', 'IN_APP', 'SENT', 0, 'LOW_INV_2', NOW()),
(1, 'ADMIN', 'Equipment Maintenance Overdue', 'Portable Defibrillator Zoll R-Series (EQP-004) is past scheduled maintenance date.', 'EQUIPMENT_MAINTENANCE', 'IN_APP', 'SENT', 0, 'EQUIP_MAINT_4', NOW()),
(2, 'DOCTOR', 'Critical Patient Alert', 'Patient Siddharth Roy (ICU-01) has elevated Troponin-I (0.09 ng/mL).', 'CRITICAL_PATIENT', 'IN_APP', 'SENT', 0, 'CRIT_PAT_5', NOW()),
(11, 'PATIENT', 'Upcoming Appointment Reminder', 'Reminder: Appointment with Dr. Neha Patel in 2 days at 09:30.', 'APPOINTMENT_REMINDER', 'IN_APP', 'SENT', 0, 'APT_REM_8', NOW());

-- 25. Audit Logs
INSERT INTO audit_logs (user_id, user_email, user_role, action, entity_type, entity_id, details, ip_address) VALUES
(1, 'admin@mediintel.local', 'ADMIN', 'SEED_DATABASE', 'SYSTEM', '0', 'Initialized Phase 2 synthetic development data', '127.0.0.1'),
(6, 'nurse.anita@mediintel.local', 'STAFF', 'ALLOCATE_BED', 'BED_ALLOCATION', '3', 'Allocated ICU-01 to PAT-2026-0005 (CRITICAL)', '127.0.0.1'),
(9, 'billing.meera@mediintel.local', 'BILLING', 'RECORD_PAYMENT', 'PAYMENT', '3', 'Recorded ICU advance payment of 10000.00 for BILL-2026-0003', '127.0.0.1');

-- 26. System Settings
INSERT INTO system_settings (setting_key, setting_value, description, updated_by_user_id) VALUES
('MAX_ACTIVE_APPOINTMENTS_PER_PATIENT', '4', 'Maximum concurrent active appointments allowed per patient', 1),
('BED_SHORTAGE_THRESHOLD_PERCENT', '20', 'Trigger bed shortage alert when available beds in a ward drop to or below this percentage', 1),
('DEFAULT_APPOINTMENT_SLOT_MINUTES', '30', 'Default duration in minutes for doctor appointment slots', 1),
('LOW_STOCK_ALERT_ENABLED', 'true', 'Enable scheduled low inventory threshold notifications', 1),
('HOSPITAL_NAME', 'MediIntel Multispecialty Hospital', 'Display name used on invoices and AI reports', 1);
