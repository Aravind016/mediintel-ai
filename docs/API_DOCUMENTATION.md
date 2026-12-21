# MediIntel AI — API Documentation

## 1. Spring Boot Primary Backend (`http://localhost:8080`)

All protected endpoints expect header:
```http
Authorization: Bearer <JWT_TOKEN>
```
Standard JSON envelope (`ApiResponse<T>`):
```json
{
  "success": true,
  "message": "Success",
  "data": {},
  "timestamp": "2026-12-21T10:00:00Z"
}
```

### Health & Authentication (`/api/health`, `/api/auth/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | Backend health status |
| `POST` | `/api/auth/register` | Public | Patient self-registration (creates User + Patient profile) |
| `POST` | `/api/auth/login` | Public | Authenticate user and issue JWT |
| `POST` | `/api/auth/logout` | Authenticated | Increment `token_version` to revoke active JWTs |
| `GET` | `/api/auth/me` | Authenticated | Return current authenticated user summary |
| `GET` | `/api/auth/admin-check` | `ADMIN` | Verify admin authorization |

### Users & Self Profile (`/api/users/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/users` | `ADMIN` | Paginated user search (`role`, `status`, `search`) |
| `GET` | `/api/users/{id}` | `ADMIN` | User details by ID |
| `POST` | `/api/users` | `ADMIN` | Create user account for any role |
| `PUT` | `/api/users/{id}` | `ADMIN` | Update user profile details |
| `PATCH` | `/api/users/{id}/status` | `ADMIN` | Activate, deactivate, or lock account |
| `GET` | `/api/users/me` | Authenticated | View own user profile |
| `PUT` | `/api/users/me` | Authenticated | Update own full name and phone |
| `PATCH` | `/api/users/me/password` | Authenticated | Change own password |

### Patients (`/api/patients/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/patients` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Search/filter patients (`assignedOnly=true` scopes to signed-in doctor's patients) |
| `GET` | `/api/patients/{id}` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING`, `PATIENT` (self) | Patient profile by ID |
| `POST` | `/api/patients` | `ADMIN`, `STAFF` | Register patient (`PAT-YYYY-XXXX`) |
| `PUT` | `/api/patients/{id}` | `ADMIN`, `STAFF` | Update patient clinical/emergency details |
| `GET` | `/api/patients/me` | `PATIENT` | Signed-in patient profile |
| `PUT` | `/api/patients/me` | `PATIENT` | Update personal patient details |

### Departments, Doctors & Schedules (`/api/departments`, `/api/doctors`, `/api/doctor-schedules`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/departments` | Authenticated | List hospital departments (`activeOnly`) |
| `POST` / `PUT` | `/api/departments`, `/api/departments/{id}` | `ADMIN` | Create or update department |
| `GET` | `/api/doctors` | Authenticated | Filter/search doctors (`departmentId`, `available`, `specialization`, `search`) |
| `GET` | `/api/doctors/{id}` | Authenticated | Doctor profile by ID |
| `GET` / `PUT` | `/api/doctors/me` | `DOCTOR` | View/update signed-in doctor profile |
| `POST` / `PUT` | `/api/doctors`, `/api/doctors/{id}` | `ADMIN` | Register/update doctor |
| `PATCH` | `/api/doctors/{id}/availability` | `ADMIN`, `DOCTOR` | Toggle availability status |
| `GET` | `/api/doctors/{id}/workload` | `ADMIN`, `DOCTOR`, `STAFF` | Upcoming, completed, cancelled, and daily cap summary |
| `GET` | `/api/doctor-schedules/doctor/{doctorId}` | Authenticated | Weekly shift configuration |
| `POST` / `PUT` / `DELETE` | `/api/doctor-schedules` | `ADMIN`, `DOCTOR` | Manage shifts with overlap detection |
| `GET` / `POST` / `PATCH` | `/api/doctor-schedules/doctor/{id}/leaves`, `/leaves`, `/leaves/{id}/cancel` | `ADMIN`, `DOCTOR` (POST/PATCH) | Manage leave dates |
| `GET` | `/api/doctor-schedules/doctor/{doctorId}/slots?date=YYYY-MM-DD` | Authenticated | Available time slots excluding approved leaves & booked visits |

### Appointments (`/api/appointments/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/appointments` | `ADMIN`, `DOCTOR` (self), `STAFF`, `BILLING`, `PATIENT` (self) | Paginated appointment list |
| `GET` | `/api/appointments/{id}` | Role-scoped | Single appointment detail |
| `POST` | `/api/appointments`, `/api/appointments/book` | `ADMIN`, `STAFF`, `PATIENT` | Book slot (enforces shifts, leaves, overlaps, max 4 active rule) |
| `PATCH` | `/api/appointments/{id}/cancel` | `ADMIN`, `DOCTOR` (self), `STAFF`, `PATIENT` (self) | Cancel appointment & release time slot |
| `PATCH` | `/api/appointments/{id}/status` | `ADMIN`, `DOCTOR` (self), `STAFF` | Transition status (`CONFIRMED`, `COMPLETED`, `NO_SHOW`) |

### Beds, Wards & Admissions (`/api/wards`, `/api/beds`, `/api/admissions`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/wards`, `/api/beds/availability` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Ward occupancy & shortage flags |
| `POST` | `/api/wards`, `/api/beds` | `ADMIN` | Create ward or register bed |
| `GET` | `/api/beds` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Filter beds by ward & status |
| `PATCH` | `/api/beds/{id}/status` | `ADMIN`, `STAFF` | Mark bed `AVAILABLE` or `MAINTENANCE` |
| `POST` | `/api/beds/allocate` | `ADMIN`, `STAFF` | Concurrent-safe pessimistic-lock bed allocation |
| `POST` | `/api/beds/{id}/release` | `ADMIN`, `STAFF` | Release bed allocation |
| `GET` | `/api/admissions`, `/api/admissions/{id}` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING`, `PATIENT` (self) | List/view admissions |
| `POST` | `/api/admissions` | `ADMIN`, `STAFF`, `DOCTOR` | Admit patient and allocate bed |
| `POST` | `/api/admissions/{id}/discharge` | `ADMIN`, `STAFF`, `DOCTOR` | Discharge patient and automatically release bed |

### Diagnostics & Laboratory (`/api/diagnostics/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/diagnostics/staff` | `ADMIN`, `DOCTOR`, `STAFF` | List lab technicians & operational staff |
| `GET` | `/api/diagnostics/tests` | `ADMIN`, `DOCTOR` (ordered by self), `STAFF`, `BILLING`, `PATIENT` (self) | Paginated diagnostic test orders |
| `POST` | `/api/diagnostics/tests` | `ADMIN`, `DOCTOR` | Order diagnostic test |
| `PATCH` | `/api/diagnostics/tests/{id}/assign`, `/status` | `ADMIN`, `STAFF` | Assign staff & update workflow status |
| `POST` | `/api/diagnostics/tests/{id}/report` | `ADMIN`, `STAFF` | Upload report & complete test |
| `GET` | `/api/diagnostics/tests/{id}/report` | `ADMIN`, `DOCTOR` (ordering only), `STAFF`, `PATIENT` (self) | Retrieve diagnostic lab report |

### Equipment & Inventory (`/api/equipment/*`, `/api/inventory/*`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/equipment` | `ADMIN`, `DOCTOR`, `STAFF` | Search biomedical equipment |
| `POST` / `PATCH` | `/api/equipment`, `/api/equipment/{id}/status` | `ADMIN`, `STAFF` | Register equipment & update maintenance status |
| `POST` | `/api/equipment/{id}/allocate`, `/return` | `ADMIN`, `STAFF` | Conflict-free equipment checkout & return |
| `GET` | `/api/equipment/{id}/allocations` | `ADMIN`, `STAFF` | Allocation history |
| `GET` | `/api/inventory`, `/api/inventory/low-stock` | `ADMIN`, `DOCTOR`, `STAFF` | Search medicines/supplies & list low-stock items |
| `POST` | `/api/inventory`, `/api/inventory/{id}/transactions` | `ADMIN`, `STAFF` | Add SKUs & record `STOCK_IN`/`STOCK_OUT`/`EXPIRED`/`ADJUSTMENT` |
| `GET` | `/api/inventory/{id}/transactions` | `ADMIN`, `STAFF` | Item stock transaction ledger |

### Medical Records, Billing, Notifications, Resources & Admin
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/medical-records`, `/api/medical-records/{id}` | `ADMIN`, `DOCTOR` (self), `PATIENT` (self) | View clinical records & prescriptions |
| `POST` / `PUT` | `/api/medical-records`, `/api/medical-records/{id}`, `/{id}/prescriptions` | `DOCTOR` | Create/update consultations & prescriptions |
| `GET` | `/api/billing`, `/api/billing/{id}`, `/api/payments/bill/{billId}` | `ADMIN`, `BILLING`, `PATIENT` (self) | View itemized bills & payment history |
| `POST` | `/api/billing`, `/api/billing/{id}/items`, `/api/payments` | `ADMIN`, `BILLING` | Generate bills, add charges, record payments |
| `GET` | `/api/billing/{id}/invoice` | `ADMIN`, `BILLING`, `PATIENT` (self) | Download OpenPDF invoice |
| `GET` / `PATCH` | `/api/notifications`, `/api/notifications/{id}/read` | Authenticated | View role/personal alerts & mark read |
| `POST` | `/api/notifications` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Dispatch notification |
| `POST` | `/api/resources/allocate` | `ADMIN`, `STAFF` | Unified priority bed or equipment allocation |
| `GET` | `/api/resources/recommend-bed` | `ADMIN`, `DOCTOR`, `STAFF` | Severity-based bed ward recommendation |
| `GET` | `/api/resources/recommend-doctor` | `ADMIN`, `DOCTOR`, `STAFF`, `PATIENT` | Workload-aware doctor ranking |
| `POST` | `/api/resources/run-alerts` | `ADMIN` | Manual trigger for deduplicated alert sweeps |
| `GET` / `PUT` | `/api/audit-logs`, `/api/settings` | `ADMIN` | Security audit logs & operational threshold settings |

---

## 2. Python FastAPI AI Service (`http://localhost:8000`)

All `/api/ai/*` endpoints validate the caller's `Authorization: Bearer <JWT>` against Spring Boot `/api/users/me`.

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/health` | Public | AI microservice liveness check |
| `POST` | `/api/ai/query` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING`, `PATIENT` | Gemini NL assistant over role-filtered `v_ai_*` templates; supports dynamic `pie`/`bar`/`line` chart specs & interactive Patient booking options |
| `POST` | `/api/ai/patient/book` | `PATIENT` | Confirms conversational appointment booking via Spring Boot `/api/appointments/book` |
| `GET` | `/api/ai/analytics/overview` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Pandas operational, workload, and financial analytics |
| `GET` | `/api/ai/predictions?horizon_days=7` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Scikit-learn baseline demand forecasts with coverage, MAE/RMSE, limitations & disclaimer |
| `GET` | `/api/ai/reports/export` | `ADMIN`, `DOCTOR`, `STAFF`, `BILLING` | Generates ReportLab `.pdf` or OpenPyXL `.xlsx` reports (`report_type`, `period`, `format`) |
