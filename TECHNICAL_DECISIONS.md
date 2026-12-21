# MediIntel AI — Technical Decisions

This document explains key architectural and tooling decisions in clear, beginner-friendly language.

---

## 1. Monorepo Project Layout (`d:\SHAIPRO`)
- **Decision**: Keep `frontend/`, `backend/`, `ai-service/`, `database/`, and `docs/` in one root repository.
- **Why**: It keeps shared database scripts, environment templates, and progress docs synchronized while still letting React (`:5173`), Spring Boot (`:8080`), and FastAPI (`:8000`) run as three independent services.

## 2. Database Access & AI Service Isolation
- **Decision**: Spring Boot owns all writes to `hospital_db`. FastAPI connects using a dedicated read-only MySQL user (`mediintel_ai_ro`) granted `SELECT` only on curated views (`v_ai_*`), plus requests are authorized through Spring Boot using JWT + RBAC and forwarded with an internal service key.
- **Why**: Even if an AI prompt tries to trick the assistant, the AI service physically cannot modify patient, medical, or billing records, and cannot read password hashes or private tokens.

## 3. Natural-Language Database Assistant Safety
- **Decision**: Use Google Gemini for **intent classification and parameter extraction** mapped to **whitelisted, parameterized Python query templates**—never AI-generated raw SQL.
- **Why**: Executing LLM-generated SQL directly on a hospital database risks SQL injection and unauthorized data exposure. Template-bound queries guarantee strict role filtering and reproducible numbers.

## 4. Staff Sub-Types Under the `STAFF` Role
- **Decision**: Keep the 5 required security roles (`ADMIN`, `DOCTOR`, `STAFF`, `BILLING`, `PATIENT`) and add a `staff_type` column (`NURSE`, `LAB_TECHNICIAN`, `GENERAL`) on the `staff` profile table.
- **Why**: Nurses and lab technicians share operational staff privileges while still having distinct day-to-day workflows (bed allocation vs. lab report uploads).

## 5. Additional Tables (`doctor_leaves`, `system_settings`)
- **Decision**: Expand the 24 core tables to 26 by adding `doctor_leaves` and `system_settings`.
- **Why**: Module 5 requires tracking doctor leaves/unavailable dates, and the `ADMIN` role requires configuring hospital settings (like max active appointments per patient) without editing code.

## 6. Maven Wrapper (`mvnw`) & Java 26 Compatibility
- **Decision**: Include Maven Wrapper (`mvnw` / `mvnw.cmd`) in `backend/` and target Java 21 bytecode (`<java.version>21</java.version>`) on Spring Boot `3.5.3` running on the installed JDK 26.0.2.
- **Why**: Maven is not installed globally on `PATH`, and compiling to LTS Java 21 bytecode ensures full compatibility with Spring Boot, Hibernate, and ByteBuddy while running cleanly on JDK 26. (Verified in Phase 1.)

## 7. Notification Provider Abstraction
- **Decision**: Persist all notifications in the `notifications` table and route external delivery through a configurable provider (`mock`, `smtp`, `twilio`) controlled by environment variables.
- **Why**: Local development works immediately via the in-app notification center without requiring paid Twilio or SMTP credentials upfront.

## 8. Python 3.14 AI Dependencies
- **Decision**: Use `ai-service\.venv` with Python 3.14.7 `cp314` binary wheels (`fastapi`, `pandas`, `numpy`, `scikit-learn`, `google-genai`, `reportlab`, `openpyxl`, `pymysql`).
- **Why**: All required ML, data, and report libraries installed from pre-built wheels without requiring native C++ compilation. (Verified in Phase 1.)

## 9. Database-Level Active Lock Flags (`active_lock_flag`, `active_slot_flag`)
- **Decision**: Add nullable `active_lock_flag` (`1` when active, `NULL` when released/cancelled) inside composite `UNIQUE` keys on `bed_allocations(bed_id, active_lock_flag)`, `equipment_allocations(equipment_id, active_lock_flag)`, and `appointments(doctor_id, appointment_date, start_time, active_slot_flag)`.
- **Why**: In MySQL, `UNIQUE` constraints allow multiple `NULL` rows (for historical released/cancelled records) while strictly blocking two concurrent `ACTIVE` rows at the database level—adding a hard safety net alongside Spring Boot transactions.

## 10. Stateless JWT with `token_version` Revocation & `@JdbcTypeCode(SqlTypes.VARCHAR)`
- **Decision**: Store an integer `token_version` on `users` and embed `tv` inside each JWT; increment `token_version` on logout or account deactivation. Also annotate JPA enum fields with `@JdbcTypeCode(SqlTypes.VARCHAR)`.
- **Why**: `token_version` lets us keep fast stateless JWT authentication while still invalidating tokens immediately on logout. `@JdbcTypeCode(SqlTypes.VARCHAR)` ensures Hibernate 6 `ddl-auto=validate` matches MySQL `VARCHAR` columns cleanly instead of expecting MySQL `ENUM` columns.

## 11. Pessimistic Locking & PDF Invoice Generation
- **Decision**: Use `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) for bed allocations, equipment allocations, inventory stock transactions, and bill payment updates, and OpenPDF (`com.github.librepdf:openpdf`) for server-side PDF invoice generation.
- **Why**: Pessimistic row locks prevent concurrent double-allocation or negative stock races, while OpenPDF generates clean binary PDF invoices directly from Spring Boot without external tools.

## 12. Frontend Auth, Role Routing & Real-Data Dashboards
- **Decision**: Centralize Axios configuration with JWT request/401-response interceptors in `src/services/api.js`, separate endpoint modules in `src/services/hospitalApi.js`, enforce route-level role guards via `ProtectedRoute`, and render five distinct role dashboards (`Admin`, `Doctor`, `Staff`, `Billing`, `Patient`) using live Spring Boot endpoints and Recharts.
- **Why**: Keeping API clients, auth context, and role routes modular avoids putting application logic inside `App.jsx` and prevents displaying hardcoded placeholder metrics in production dashboards.

## 13. Enterprise Clinical Design System
- **Decision**: Standardize the React frontend around a calm light clinical palette (`#F6F8FA` canvas, `#FFFFFF` structured surfaces, `#0F5C6E` medical teal-navy brand accent), `Inter` + `JetBrains Mono` typography with `tabular-nums`, and shared primitives (`PageHeader`, `SectionCard`, `StatCard`, `StatusBadge`, `Modal`, `ConfirmModal`, `PaginationBar`, `index.css` form/table tokens).
- **Why**: Eliminates generic dark SaaS/AI-template styling across all 5 role dashboards, auth screens, and 14 module pages while keeping 100% of Spring Boot API contracts intact.

## 14. FastAPI JWT Validation via Spring Boot & `gemini-3.5-flash-lite`
- **Decision**: Validate incoming Bearer JWTs in FastAPI by forwarding to Spring Boot `/api/users/me` (and `/api/doctors/me` for `DOCTOR` role scoping), execute queries strictly via `mediintel_ai_ro` on `v_ai_*` views, and use `gemini-3.5-flash-lite` with deterministic fallback formatting.
- **Why**: Immediate logout/revocation enforcement (`token_version`), authoritative role & `doctor_id` scoping without duplicating `JWT_SECRET`, and full offline/fallback resilience.

## 15. Rule-Based Resource Optimization & Deduplicated Schedulers
- **Decision**: Implement explainable rule-based bed routing by admission `SeverityLevel` (`CRITICAL` -> ICU, `HIGH` -> Emergency, `MEDIUM`/`LOW` -> General), workload-aware doctor ranking by daily utilization %, and `@Scheduled` alert jobs backed by deterministic `dedupKey` checks (`NotificationService.createAlertIfNotDuplicate`).
- **Why**: Keeps resource allocation predictable and safe under concurrency (`PESSIMISTIC_WRITE` + `active_lock_flag`), preserves ICU beds for critical cases, and guarantees repeated scheduler runs never flood users with duplicate notifications.

## 16. Bounded Gemini Timeout & Cross-Service Resilience
- **Decision**: Execute `google-genai` intent classification, parameter extraction, and summary synthesis inside a shared non-blocking thread pool with an 8-second timeout and deterministic fallback handlers.
- **Why**: Prevents external LLM network latency spikes from stalling FastAPI endpoints while keeping conversational Q&A and appointment slot extraction responsive.
