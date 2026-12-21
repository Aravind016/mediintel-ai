# MediIntel AI — Smart Hospital Management & Intelligence System

MediIntel AI is a full-stack hospital operations and intelligence platform connecting **Hospital Administration**, **Doctors**, **Nursing & Lab Staff**, **Billing Personnel**, and **Patients** on top of a normalized MySQL database, Spring Boot REST API, React + Vite UI, and an isolated Python FastAPI AI microservice.

---

## System Architecture

```text
+--------------------------+        REST + JWT        +-------------------------------+
|  React + Vite Frontend   | -----------------------> |  Spring Boot Core Backend     |
|  http://localhost:5173   |                          |  http://localhost:8080        |
+--------------------------+                          +---------------+---------------+
             |                                                        | JPA / Hibernate
             | JWT Bearer (validated via /api/users/me)               v
             v                                        +-------------------------------+
+--------------------------+   Read-Only v_ai_* Views |  MySQL Database: hospital_db  |
|  FastAPI AI Service      | -----------------------> |  26 Tables + 9 v_ai_* Views   |
|  http://localhost:8000   |   (mediintel_ai_ro)      +-------------------------------+
+--------------------------+
```

### Design Principles
- **Single Source of Truth**: Spring Boot owns all writes to `hospital_db`. FastAPI connects through a restricted read-only MySQL user (`mediintel_ai_ro`) granted `SELECT` exclusively on 9 `v_ai_*` views.
- **Role-Enforced Security**: Five distinct roles (`ADMIN`, `DOCTOR`, `STAFF`, `BILLING`, `PATIENT`) enforced via Spring Security (`@PreAuthorize`), JWT (`token_version` immediate logout revocation), FastAPI endpoint guards, and React `ProtectedRoute`.
- **Safe Conversational AI**: Gemini (`gemini-3.5-flash-lite`) handles intent routing and answer formatting over whitelisted, parameterized read-only SQL templates—never executing AI-generated SQL. Patient AI appointment booking delegates directly through Spring Boot's `/api/appointments/book` API using the patient's own JWT.

---

## Repository Structure

```text
d:\SHAIPRO\
├── frontend/                   # React 18 + Vite + Tailwind CSS + Recharts
├── backend/                    # Spring Boot 3.5.3 + Spring Security + JPA + OpenPDF
├── ai-service/                 # Python 3.14 FastAPI + Pandas + Scikit-learn + Gemini + ReportLab + OpenPyXL
├── database/                   # MySQL schema, AI read-only views, RO user script, and synthetic seed data
│   ├── init_db.sql
│   ├── schema.sql
│   ├── views_ai.sql
│   ├── ai_readonly_user.sql
│   └── seed.sql
├── docs/
│   └── API_DOCUMENTATION.md    # Complete REST & AI API reference
├── PROJECT_PROGRESS.md
└── TECHNICAL_DECISIONS.md
```

---

## Prerequisites
- **Java 21+** (verified on JDK 26.0.2 with Maven Wrapper `mvnw` / `mvnw.cmd`)
- **Node.js 18+** and **npm**
- **Python 3.11+** (verified on Python 3.14.7)
- **MySQL 8.0+** (standalone MySQL or XAMPP)

---

## Setup & Installation

### 1. Database Setup (`hospital_db`)
1. Start MySQL on port `3306`.
2. Execute the scripts in order inside MySQL Workbench, phpMyAdmin, or CLI:
   - [init_db.sql](database/init_db.sql) — creates `hospital_db`
   - [schema.sql](database/schema.sql) — creates 26 normalized InnoDB tables & concurrency constraints
   - [views_ai.sql](database/views_ai.sql) — creates 9 read-only `v_ai_*` views
   - [seed.sql](database/seed.sql) — loads synthetic development users, departments, schedules, 30 beds (10 ICU, 10 General, 10 Emergency), sample appointments, diagnostics, equipment, inventory, and billing records
3. *(Recommended)* Run [ai_readonly_user.sql](database/ai_readonly_user.sql) after replacing `CHANGE_ME_RO_PASSWORD` to create `mediintel_ai_ro` with `SELECT` access solely on `v_ai_*` views.

---

### 2. Backend Setup (`http://localhost:8080`)
1. Copy the environment template:
   ```powershell
   cd d:\SHAIPRO\backend
   Copy-Item .env.example .env
   ```
2. Edit `backend\.env` with your MySQL credentials (`DB_USERNAME`, `DB_PASSWORD`), a strong 256-bit `JWT_SECRET`, and `NOTIFICATION_PROVIDER` (`mock` by default, or configure `TWILIO_*` variables for SMS).
3. Load `.env` variables into your shell or IDE run configuration and start Spring Boot:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
   Verify health: `GET http://localhost:8080/api/health`

---

### 3. AI Service Setup (`http://localhost:8000`)
1. Copy the environment template:
   ```powershell
   cd d:\SHAIPRO\ai-service
   Copy-Item .env.example .env
   ```
2. Edit `ai-service\.env` with `DB_RO_USER`, `DB_RO_PASSWORD`, and your `GEMINI_API_KEY`.
3. Create/activate the virtual environment and install dependencies:
   ```powershell
   python -m venv .venv
   .\.venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   ```
4. Start FastAPI:
   ```powershell
   .\.venv\Scripts\python.exe -m uvicorn app.main:app --port 8000
   ```
   Interactive API Docs: `http://localhost:8000/docs`

---

### 4. Frontend Setup (`http://localhost:5173`)
1. Copy the environment template:
   ```powershell
   cd d:\SHAIPRO\frontend
   Copy-Item .env.example .env
   ```
2. Install packages and start Vite:
   ```powershell
   npm install
   npm run dev
   ```
3. Open **http://localhost:5173**.

---

## Seeded Development Accounts
All seeded synthetic users in [seed.sql](database/seed.sql) share password **`Password@123`** (also available as quick-fill buttons on `/login`):

| Role | Email | Notes |
|---|---|---|
| `ADMIN` | `admin@mediintel.local` | Full hospital dashboard, users, audit logs, AI analytics & reports |
| `DOCTOR` | `dr.sharma@mediintel.local` | Scoped to own schedule, assigned patients, consultations, lab orders, plus medicine/equipment/bed AI lookup |
| `STAFF` | `nurse.anita@mediintel.local` | Patient intake, bed allocation, admissions, lab reports, equipment & inventory |
| `BILLING` | `billing.meera@mediintel.local` | Invoices, payments, OpenPDF downloads, financial analytics & AI financial queries |
| `PATIENT` | `patient.arjun@mediintel.local` | Self-service portal + conversational AI Care Assistant with appointment booking |

---

## Environment Variable Reference

Never commit `.env` files containing real credentials.

- **`backend/.env.example`**: `BACKEND_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `AI_SERVICE_URL`, `AI_INTERNAL_KEY`, `NOTIFICATION_PROVIDER`
- **`ai-service/.env.example`**: `AI_SERVICE_PORT`, `BACKEND_BASE_URL`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_RO_USER`, `DB_RO_PASSWORD`, `GEMINI_API_KEY`, `GEMINI_MODEL`, `AI_INTERNAL_KEY`
- **`frontend/.env.example`**: `VITE_API_BASE_URL`, `VITE_AI_SERVICE_URL`

---

## Running Automated Tests

### Backend Integration Tests (JUnit 5 + MockMvc + H2)
```powershell
cd d:\SHAIPRO\backend
.\mvnw.cmd test
```
Covers authentication, JWT logout revocation, RBAC matrix, patient/doctor management, schedule conflicts, concurrent bed & equipment allocations, admissions/discharges, diagnostics & medical record isolation, inventory transactions, billing/payments, resource optimization, and deduplicated schedulers.

### AI Service Integration Tests (FastAPI TestClient)
```powershell
cd d:\SHAIPRO\ai-service
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```
Covers `/health`, JWT/role enforcement, mutation-query blocking (`403`), Pie-chart generation, Doctor medicine/equipment queries, Patient scoped queries, Pandas analytics, Scikit-learn forecasts, and ReportLab PDF / OpenPyXL Excel exports.

### Frontend Production Build Verification
```powershell
cd d:\SHAIPRO\frontend
npm run build
```

---

## Documentation Links
- [API Documentation](docs/API_DOCUMENTATION.md)
- [Project Progress](PROJECT_PROGRESS.md)
- [Technical Decisions](TECHNICAL_DECISIONS.md)
