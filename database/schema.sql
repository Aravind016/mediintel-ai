-- ============================================================================
-- MediIntel AI - Smart Hospital Management & Intelligence System
-- Phase 2: Normalized MySQL 8.0 Database Schema (26 Tables)
-- Database: hospital_db
-- ============================================================================

CREATE DATABASE IF NOT EXISTS hospital_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE hospital_db;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS system_settings;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS bill_items;
DROP TABLE IF EXISTS bills;
DROP TABLE IF EXISTS inventory_transactions;
DROP TABLE IF EXISTS inventory_items;
DROP TABLE IF EXISTS equipment_allocations;
DROP TABLE IF EXISTS equipment;
DROP TABLE IF EXISTS lab_reports;
DROP TABLE IF EXISTS diagnostic_tests;
DROP TABLE IF EXISTS prescriptions;
DROP TABLE IF EXISTS medical_records;
DROP TABLE IF EXISTS bed_allocations;
DROP TABLE IF EXISTS admissions;
DROP TABLE IF EXISTS appointments;
DROP TABLE IF EXISTS doctor_leaves;
DROP TABLE IF EXISTS doctor_schedules;
DROP TABLE IF EXISTS beds;
DROP TABLE IF EXISTS wards;
DROP TABLE IF EXISTS staff;
DROP TABLE IF EXISTS doctors;
DROP TABLE IF EXISTS patients;
DROP TABLE IF EXISTS departments;
DROP TABLE IF EXISTS users;

SET FOREIGN_KEY_CHECKS = 1;

-- 1. Users
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(25) NULL,
    role VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    token_version INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED'))
) ENGINE=InnoDB;

CREATE INDEX idx_users_role_status ON users (role, status);

-- 2. Departments
CREATE TABLE departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(20) NOT NULL,
    description VARCHAR(500) NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_departments_name UNIQUE (name),
    CONSTRAINT uk_departments_code UNIQUE (code)
) ENGINE=InnoDB;

-- 3. Patients
CREATE TABLE patients (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    patient_code VARCHAR(30) NOT NULL,
    date_of_birth DATE NULL,
    age INT NULL,
    gender VARCHAR(20) NOT NULL,
    blood_group VARCHAR(10) NULL,
    address VARCHAR(300) NULL,
    emergency_contact_name VARCHAR(120) NULL,
    emergency_contact_phone VARCHAR(25) NULL,
    allergies VARCHAR(500) NULL,
    chronic_conditions VARCHAR(500) NULL,
    medical_history_summary TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_patients_user UNIQUE (user_id),
    CONSTRAINT uk_patients_code UNIQUE (patient_code),
    CONSTRAINT fk_patients_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_patients_age CHECK (age IS NULL OR (age >= 0 AND age <= 130)),
    CONSTRAINT chk_patients_gender CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT chk_patients_blood CHECK (blood_group IS NULL OR blood_group IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'))
) ENGINE=InnoDB;

CREATE INDEX idx_patients_blood_gender ON patients (blood_group, gender);

-- 4. Doctors
CREATE TABLE doctors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    doctor_code VARCHAR(30) NOT NULL,
    license_number VARCHAR(60) NOT NULL,
    specialization VARCHAR(120) NOT NULL,
    qualifications VARCHAR(255) NOT NULL,
    experience_years INT NOT NULL DEFAULT 0,
    consultation_fee DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    is_available TINYINT(1) NOT NULL DEFAULT 1,
    max_daily_appointments INT NOT NULL DEFAULT 20,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_doctors_user UNIQUE (user_id),
    CONSTRAINT uk_doctors_code UNIQUE (doctor_code),
    CONSTRAINT uk_doctors_license UNIQUE (license_number),
    CONSTRAINT fk_doctors_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_doctors_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT chk_doctors_exp CHECK (experience_years >= 0),
    CONSTRAINT chk_doctors_fee CHECK (consultation_fee >= 0),
    CONSTRAINT chk_doctors_max_appts CHECK (max_daily_appointments > 0)
) ENGINE=InnoDB;

CREATE INDEX idx_doctors_dept_avail ON doctors (department_id, is_available);

-- 5. Staff (Nurses, Lab Technicians, General Staff)
CREATE TABLE staff (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    department_id BIGINT NULL,
    staff_code VARCHAR(30) NOT NULL,
    staff_type VARCHAR(30) NOT NULL,
    shift VARCHAR(20) NOT NULL DEFAULT 'MORNING',
    qualifications VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_staff_user UNIQUE (user_id),
    CONSTRAINT uk_staff_code UNIQUE (staff_code),
    CONSTRAINT fk_staff_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_staff_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE SET NULL,
    CONSTRAINT chk_staff_type CHECK (staff_type IN ('NURSE', 'LAB_TECHNICIAN', 'RECEPTIONIST', 'GENERAL')),
    CONSTRAINT chk_staff_shift CHECK (shift IN ('MORNING', 'EVENING', 'NIGHT'))
) ENGINE=InnoDB;

CREATE INDEX idx_staff_type_dept ON staff (staff_type, department_id);

-- 6. Wards
CREATE TABLE wards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    department_id BIGINT NULL,
    name VARCHAR(80) NOT NULL,
    ward_type VARCHAR(30) NOT NULL,
    floor_number INT NOT NULL DEFAULT 1,
    total_capacity INT NOT NULL,
    daily_rate DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    description VARCHAR(300) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_wards_name UNIQUE (name),
    CONSTRAINT fk_wards_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE SET NULL,
    CONSTRAINT chk_wards_type CHECK (ward_type IN ('ICU', 'GENERAL', 'EMERGENCY', 'PRIVATE', 'MATERNITY')),
    CONSTRAINT chk_wards_capacity CHECK (total_capacity > 0),
    CONSTRAINT chk_wards_rate CHECK (daily_rate >= 0)
) ENGINE=InnoDB;

-- 7. Beds
CREATE TABLE beds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ward_id BIGINT NOT NULL,
    bed_number VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    notes VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_beds_ward_number UNIQUE (ward_id, bed_number),
    CONSTRAINT fk_beds_ward FOREIGN KEY (ward_id) REFERENCES wards (id) ON DELETE RESTRICT,
    CONSTRAINT chk_beds_status CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'MAINTENANCE', 'RESERVED'))
) ENGINE=InnoDB;

CREATE INDEX idx_beds_ward_status ON beds (ward_id, status);

-- 8. Doctor Schedules
CREATE TABLE doctor_schedules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    doctor_id BIGINT NOT NULL,
    day_of_week VARCHAR(15) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    slot_duration_minutes INT NOT NULL DEFAULT 30,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_schedules_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE CASCADE,
    CONSTRAINT chk_schedules_day CHECK (day_of_week IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT chk_schedules_times CHECK (end_time > start_time),
    CONSTRAINT chk_schedules_slot CHECK (slot_duration_minutes BETWEEN 10 AND 120)
) ENGINE=InnoDB;

CREATE INDEX idx_schedules_doctor_day ON doctor_schedules (doctor_id, day_of_week, is_active);

-- 9. Doctor Leaves
CREATE TABLE doctor_leaves (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    doctor_id BIGINT NOT NULL,
    leave_date DATE NOT NULL,
    reason VARCHAR(255) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_doctor_leave_date UNIQUE (doctor_id, leave_date),
    CONSTRAINT fk_leaves_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE CASCADE,
    CONSTRAINT chk_leaves_status CHECK (status IN ('APPROVED', 'CANCELLED'))
) ENGINE=InnoDB;

-- 10. Appointments
CREATE TABLE appointments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    appointment_code VARCHAR(30) NOT NULL,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    appointment_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    reason VARCHAR(300) NULL,
    cancellation_reason VARCHAR(300) NULL,
    booked_by_user_id BIGINT NULL,
    active_slot_flag TINYINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_appointments_code UNIQUE (appointment_code),
    CONSTRAINT uk_appointments_active_slot UNIQUE (doctor_id, appointment_date, start_time, active_slot_flag),
    CONSTRAINT fk_appointments_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_booked_by FOREIGN KEY (booked_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_appointments_status CHECK (status IN ('SCHEDULED', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    CONSTRAINT chk_appointments_times CHECK (end_time > start_time)
) ENGINE=InnoDB;

CREATE INDEX idx_appointments_patient_status ON appointments (patient_id, status, appointment_date);
CREATE INDEX idx_appointments_doctor_date ON appointments (doctor_id, appointment_date, status);
CREATE INDEX idx_appointments_dept_date ON appointments (department_id, appointment_date);

-- 11. Admissions
CREATE TABLE admissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    admission_code VARCHAR(30) NOT NULL,
    patient_id BIGINT NOT NULL,
    admitting_doctor_id BIGINT NOT NULL,
    ward_id BIGINT NOT NULL,
    bed_id BIGINT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    admission_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    discharge_date DATETIME NULL,
    reason VARCHAR(500) NOT NULL,
    discharge_summary TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ADMITTED',
    admitted_by_user_id BIGINT NULL,
    discharged_by_user_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_admissions_code UNIQUE (admission_code),
    CONSTRAINT fk_admissions_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_admissions_doctor FOREIGN KEY (admitting_doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_admissions_ward FOREIGN KEY (ward_id) REFERENCES wards (id) ON DELETE RESTRICT,
    CONSTRAINT fk_admissions_bed FOREIGN KEY (bed_id) REFERENCES beds (id) ON DELETE SET NULL,
    CONSTRAINT fk_admissions_admitted_by FOREIGN KEY (admitted_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_admissions_discharged_by FOREIGN KEY (discharged_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_admissions_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_admissions_status CHECK (status IN ('ADMITTED', 'DISCHARGED', 'TRANSFERRED'))
) ENGINE=InnoDB;

CREATE INDEX idx_admissions_status_date ON admissions (status, admission_date);
CREATE INDEX idx_admissions_patient ON admissions (patient_id, status);

-- 12. Bed Allocations
CREATE TABLE bed_allocations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bed_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    admission_id BIGINT NOT NULL,
    allocated_by_user_id BIGINT NULL,
    allocated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at DATETIME NULL,
    priority_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    active_lock_flag TINYINT NULL,
    notes VARCHAR(300) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_bed_allocations_active UNIQUE (bed_id, active_lock_flag),
    CONSTRAINT fk_bed_alloc_bed FOREIGN KEY (bed_id) REFERENCES beds (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bed_alloc_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bed_alloc_admission FOREIGN KEY (admission_id) REFERENCES admissions (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bed_alloc_user FOREIGN KEY (allocated_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_bed_alloc_priority CHECK (priority_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_bed_alloc_status CHECK (status IN ('ACTIVE', 'RELEASED'))
) ENGINE=InnoDB;

CREATE INDEX idx_bed_alloc_patient_status ON bed_allocations (patient_id, status);

-- 13. Medical Records
CREATE TABLE medical_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_code VARCHAR(30) NOT NULL,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    appointment_id BIGINT NULL,
    admission_id BIGINT NULL,
    visit_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    symptoms TEXT NULL,
    diagnosis VARCHAR(500) NOT NULL,
    treatment_plan TEXT NULL,
    clinical_notes TEXT NULL,
    vitals_summary VARCHAR(500) NULL,
    follow_up_date DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_medical_records_code UNIQUE (record_code),
    CONSTRAINT fk_medrec_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medrec_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medrec_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE SET NULL,
    CONSTRAINT fk_medrec_admission FOREIGN KEY (admission_id) REFERENCES admissions (id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE INDEX idx_medrec_patient_date ON medical_records (patient_id, visit_date);
CREATE INDEX idx_medrec_doctor_date ON medical_records (doctor_id, visit_date);

-- 14. Prescriptions
CREATE TABLE prescriptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    medical_record_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    medication_name VARCHAR(150) NOT NULL,
    dosage VARCHAR(80) NOT NULL,
    frequency VARCHAR(80) NOT NULL,
    duration_days INT NOT NULL,
    instructions VARCHAR(300) NULL,
    prescribed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_rx_medrec FOREIGN KEY (medical_record_id) REFERENCES medical_records (id) ON DELETE CASCADE,
    CONSTRAINT fk_rx_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_rx_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT chk_rx_duration CHECK (duration_days > 0)
) ENGINE=InnoDB;

CREATE INDEX idx_rx_patient ON prescriptions (patient_id, prescribed_at);

-- 15. Diagnostic Tests
CREATE TABLE diagnostic_tests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    test_code VARCHAR(30) NOT NULL,
    patient_id BIGINT NOT NULL,
    ordered_by_doctor_id BIGINT NOT NULL,
    assigned_staff_id BIGINT NULL,
    test_name VARCHAR(150) NOT NULL,
    test_category VARCHAR(80) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'ROUTINE',
    status VARCHAR(25) NOT NULL DEFAULT 'ORDERED',
    ordered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at DATETIME NULL,
    notes VARCHAR(500) NULL,
    cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_diag_test_code UNIQUE (test_code),
    CONSTRAINT fk_diag_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_diag_doctor FOREIGN KEY (ordered_by_doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_diag_staff FOREIGN KEY (assigned_staff_id) REFERENCES staff (id) ON DELETE SET NULL,
    CONSTRAINT chk_diag_priority CHECK (priority IN ('ROUTINE', 'URGENT', 'STAT')),
    CONSTRAINT chk_diag_status CHECK (status IN ('ORDERED', 'SAMPLE_COLLECTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_diag_cost CHECK (cost >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_diag_status_date ON diagnostic_tests (status, ordered_at);
CREATE INDEX idx_diag_patient ON diagnostic_tests (patient_id);

-- 16. Lab Reports
CREATE TABLE lab_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    diagnostic_test_id BIGINT NOT NULL,
    uploaded_by_staff_id BIGINT NULL,
    report_title VARCHAR(150) NOT NULL,
    result_summary TEXT NOT NULL,
    findings TEXT NULL,
    reference_range VARCHAR(255) NULL,
    is_abnormal TINYINT(1) NOT NULL DEFAULT 0,
    file_path VARCHAR(500) NULL,
    reported_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_lab_report_test UNIQUE (diagnostic_test_id),
    CONSTRAINT fk_lab_report_test FOREIGN KEY (diagnostic_test_id) REFERENCES diagnostic_tests (id) ON DELETE CASCADE,
    CONSTRAINT fk_lab_report_staff FOREIGN KEY (uploaded_by_staff_id) REFERENCES staff (id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 17. Equipment
CREATE TABLE equipment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_code VARCHAR(40) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(80) NOT NULL,
    department_id BIGINT NULL,
    serial_number VARCHAR(100) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    purchase_date DATE NULL,
    last_maintenance_date DATE NULL,
    next_maintenance_date DATE NULL,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_equipment_asset_code UNIQUE (asset_code),
    CONSTRAINT fk_equipment_department FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE SET NULL,
    CONSTRAINT chk_equipment_status CHECK (status IN ('AVAILABLE', 'IN_USE', 'MAINTENANCE', 'RETIRED'))
) ENGINE=InnoDB;

CREATE INDEX idx_equipment_status_dept ON equipment (status, department_id);

-- 18. Equipment Allocations
CREATE TABLE equipment_allocations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT NOT NULL,
    patient_id BIGINT NULL,
    department_id BIGINT NULL,
    allocated_by_user_id BIGINT NULL,
    allocated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expected_return_at DATETIME NULL,
    returned_at DATETIME NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    active_lock_flag TINYINT NULL,
    purpose VARCHAR(300) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_equipment_alloc_active UNIQUE (equipment_id, active_lock_flag),
    CONSTRAINT fk_equip_alloc_equip FOREIGN KEY (equipment_id) REFERENCES equipment (id) ON DELETE RESTRICT,
    CONSTRAINT fk_equip_alloc_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE SET NULL,
    CONSTRAINT fk_equip_alloc_dept FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE SET NULL,
    CONSTRAINT fk_equip_alloc_user FOREIGN KEY (allocated_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_equip_alloc_status CHECK (status IN ('ACTIVE', 'RETURNED'))
) ENGINE=InnoDB;

-- 19. Inventory Items
CREATE TABLE inventory_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sku VARCHAR(40) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(40) NOT NULL,
    quantity_available INT NOT NULL DEFAULT 0,
    unit VARCHAR(30) NOT NULL DEFAULT 'UNITS',
    min_stock_level INT NOT NULL DEFAULT 10,
    unit_price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    supplier_name VARCHAR(150) NULL,
    supplier_contact VARCHAR(100) NULL,
    expiry_date DATE NULL,
    last_restocked_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_inventory_sku UNIQUE (sku),
    CONSTRAINT chk_inventory_cat CHECK (category IN ('MEDICATION', 'CONSUMABLE', 'SURGICAL', 'LAB_SUPPLY', 'OTHER')),
    CONSTRAINT chk_inventory_qty CHECK (quantity_available >= 0),
    CONSTRAINT chk_inventory_min CHECK (min_stock_level >= 0),
    CONSTRAINT chk_inventory_price CHECK (unit_price >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_inventory_cat_qty ON inventory_items (category, quantity_available, min_stock_level);

-- 20. Inventory Transactions
CREATE TABLE inventory_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_id BIGINT NOT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    quantity INT NOT NULL,
    previous_quantity INT NOT NULL,
    new_quantity INT NOT NULL,
    reference_note VARCHAR(300) NULL,
    performed_by_user_id BIGINT NULL,
    transaction_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_inv_tx_item FOREIGN KEY (item_id) REFERENCES inventory_items (id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_tx_user FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_inv_tx_type CHECK (transaction_type IN ('STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT', 'EXPIRED')),
    CONSTRAINT chk_inv_tx_qty CHECK (quantity > 0)
) ENGINE=InnoDB;

CREATE INDEX idx_inv_tx_item_date ON inventory_transactions (item_id, transaction_date);

-- 21. Bills
CREATE TABLE bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_number VARCHAR(30) NOT NULL,
    patient_id BIGINT NOT NULL,
    admission_id BIGINT NULL,
    appointment_id BIGINT NULL,
    generated_by_user_id BIGINT NULL,
    bill_date DATE NOT NULL,
    due_date DATE NULL,
    subtotal DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    tax_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    paid_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_bills_number UNIQUE (bill_number),
    CONSTRAINT fk_bills_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bills_admission FOREIGN KEY (admission_id) REFERENCES admissions (id) ON DELETE SET NULL,
    CONSTRAINT fk_bills_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE SET NULL,
    CONSTRAINT fk_bills_user FOREIGN KEY (generated_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_bills_status CHECK (payment_status IN ('PENDING', 'PARTIAL', 'PAID', 'FAILED', 'CANCELLED')),
    CONSTRAINT chk_bills_total CHECK (total_amount >= 0),
    CONSTRAINT chk_bills_paid CHECK (paid_amount >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_bills_patient_status ON bills (patient_id, payment_status, bill_date);

-- 22. Bill Items
CREATE TABLE bill_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_id BIGINT NOT NULL,
    item_type VARCHAR(30) NOT NULL,
    description VARCHAR(255) NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    unit_price DECIMAL(10, 2) NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bill_items_bill FOREIGN KEY (bill_id) REFERENCES bills (id) ON DELETE CASCADE,
    CONSTRAINT chk_bill_items_type CHECK (item_type IN ('CONSULTATION', 'TREATMENT', 'DIAGNOSTIC', 'BED_CHARGE', 'MEDICATION', 'OTHER')),
    CONSTRAINT chk_bill_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_bill_items_price CHECK (unit_price >= 0)
) ENGINE=InnoDB;

-- 23. Payments
CREATE TABLE payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_reference VARCHAR(50) NOT NULL,
    bill_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    received_by_user_id BIGINT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PAID',
    payment_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    transaction_notes VARCHAR(300) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_payments_ref UNIQUE (payment_reference),
    CONSTRAINT fk_payments_bill FOREIGN KEY (bill_id) REFERENCES bills (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_user FOREIGN KEY (received_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_payments_method CHECK (payment_method IN ('CASH', 'CARD', 'UPI', 'BANK_TRANSFER', 'INSURANCE')),
    CONSTRAINT chk_payments_status CHECK (status IN ('PENDING', 'PAID', 'FAILED')),
    CONSTRAINT chk_payments_amount CHECK (amount > 0)
) ENGINE=InnoDB;

CREATE INDEX idx_payments_bill_status ON payments (bill_id, status, payment_date);

-- 24. Notifications
CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_user_id BIGINT NULL,
    recipient_role VARCHAR(30) NULL,
    title VARCHAR(180) NOT NULL,
    message TEXT NOT NULL,
    alert_type VARCHAR(40) NOT NULL,
    channel VARCHAR(20) NOT NULL DEFAULT 'IN_APP',
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'SENT',
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    dedup_key VARCHAR(120) NULL,
    error_message VARCHAR(300) NULL,
    sent_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (recipient_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_notif_channel CHECK (channel IN ('IN_APP', 'EMAIL', 'SMS')),
    CONSTRAINT chk_notif_status CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED'))
) ENGINE=InnoDB;

CREATE INDEX idx_notifications_user_read ON notifications (recipient_user_id, is_read, created_at);
CREATE INDEX idx_notifications_dedup ON notifications (dedup_key);

-- 25. Audit Logs
CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    user_email VARCHAR(150) NULL,
    user_role VARCHAR(30) NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(60) NULL,
    details TEXT NULL,
    ip_address VARCHAR(45) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE INDEX idx_audit_entity_date ON audit_logs (entity_type, created_at);
CREATE INDEX idx_audit_user_date ON audit_logs (user_id, created_at);

-- 26. System Settings
CREATE TABLE system_settings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key VARCHAR(80) NOT NULL,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(300) NULL,
    updated_by_user_id BIGINT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_settings_user FOREIGN KEY (updated_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB;
