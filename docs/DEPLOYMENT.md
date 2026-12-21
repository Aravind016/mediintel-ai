# Cloud Hosting & Deployment Guide (Vercel + Railway / Render + MySQL)

This guide walks through hosting **MediIntel AI** using:
- **MySQL 8 Database** on **Railway** (or **Aiven Free MySQL**)
- **Spring Boot Backend** (`backend/`) and **FastAPI AI Service** (`ai-service/`) on **Render** (via [render.yaml](../render.yaml)) or **Railway** (via `Dockerfile`s)
- **React + Vite Frontend** (`frontend/`) on **Vercel** (via [vercel.json](../frontend/vercel.json))

> **Security Note**: Never commit `.env` files, database passwords, `JWT_SECRET`, or `GEMINI_API_KEY` to GitHub. Enter all secrets directly in the hosting dashboard's **Environment Variables** section.

---

## Step 1: Push Project to a Private GitHub Repository

Ensure `.env` files are excluded (check `.gitignore`), then push `d:\SHAIPRO` to your GitHub repository.
Deployment files already included in this repository:
- `frontend/vercel.json` — React Router SPA fallback (`/*` → `/index.html`)
- `backend/Dockerfile` & `backend/.dockerignore` — Java 21 Spring Boot container
- `ai-service/Dockerfile` & `ai-service/.dockerignore` — Python 3.12 FastAPI container
- `render.yaml` — One-click Render Blueprint for `mediintel-backend` and `mediintel-ai-service`

---

## Step 2: Provision Cloud MySQL (`hospital_db`)

1. Create a MySQL 8 database on **Railway** (Add Service → Database → MySQL) or **Aiven** (Free MySQL service).
2. Note your cloud database connection details: `DB_HOST`, `DB_PORT` (often non-3306 on Aiven/Railway public proxy), `DB_NAME` (create or use `hospital_db`), `DB_USERNAME`, `DB_PASSWORD`, and whether TLS/SSL is required (`DB_SSL=true`).
3. Connect from **MySQL Workbench** or CLI to the cloud MySQL instance and run scripts in order:
   1. `database/schema.sql` (inside your target database)
   2. `database/views_ai.sql`
   3. `database/seed.sql` *(optional — includes the 5 quick-fill demo accounts with password `Password@123`)*
   4. `database/ai_readonly_user.sql` *(after replacing `CHANGE_ME_RO_PASSWORD` with a strong password — if your managed MySQL host restricts `CREATE USER`, create a read-only user with `SELECT` on `v_ai_*` from the cloud console or temporarily grant `DB_RO_USER`)*

---

## Step 3: Deploy Spring Boot & FastAPI (Render or Railway)

### Option A: Render (using `render.yaml`)
1. Open [Render Dashboard](https://dashboard.render.com) → **New +** → **Blueprint**, connect your GitHub repo (`render.yaml` is detected automatically).
2. Fill in the prompted environment variables:
   - **`mediintel-backend`**:
     - `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`
     - `DB_AUTO_CREATE=false`, `DB_SSL=true` *(set `false` only if your host disables SSL)*
     - `CORS_ALLOWED_ORIGINS` = `https://your-app.vercel.app` *(update right after Vercel deploy)*
     - `AI_SERVICE_URL` = your deployed `mediintel-ai-service` HTTPS URL (e.g. `https://mediintel-ai-service.onrender.com`)
     - `NOTIFICATION_PROVIDER=mock` *(or add `TWILIO_*` keys for live SMS)*
   - **`mediintel-ai-service`**:
     - `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_RO_USER`, `DB_RO_PASSWORD`, `DB_SSL=true`
     - `BACKEND_BASE_URL` = your deployed `mediintel-backend` HTTPS URL (e.g. `https://mediintel-backend.onrender.com`)
     - `CORS_ALLOWED_ORIGINS` = `https://your-app.vercel.app,https://mediintel-backend.onrender.com`
     - `GEMINI_API_KEY` = your Google Gemini API key
     - `AI_INTERNAL_KEY` = copy the exact same value generated/set on `mediintel-backend`

### Option B: Railway
1. In the same Railway project as your MySQL database, click **+ New** → **GitHub Repo** twice:
   - Service 1: set **Root Directory** = `backend` (uses `backend/Dockerfile`)
   - Service 2: set **Root Directory** = `ai-service` (uses `ai-service/Dockerfile`)
2. Set the same environment variables listed above (Railway provides internal host/port variables or reference syntax like `${{MySQL.MYSQLHOST}}`).
3. Verify live health endpoints in browser:
   - `https://<your-backend-url>/api/health`
   - `https://<your-ai-url>/health`

---

## Step 4: Deploy Frontend (`frontend/`) to Vercel

1. Open [Vercel Dashboard](https://vercel.com) → **Add New…** → **Project** → import your GitHub repository.
2. Configure **Build & Development Settings**:
   - **Framework Preset**: `Vite`
   - **Root Directory**: `frontend`
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
3. Add **Environment Variables**:
   - `VITE_API_BASE_URL` = `https://<your-backend-url>` *(no trailing slash)*
   - `VITE_AI_SERVICE_URL` = `https://<your-ai-url>` *(no trailing slash)*
4. Click **Deploy**. Vercel builds the site and assigns your `.vercel.app` URL (e.g. `https://mediintel-ai.vercel.app`).

---

## Step 5: Final Wiring & Verification Checklist

1. Copy your final Vercel URL (`https://your-app.vercel.app`) into `CORS_ALLOWED_ORIGINS` on **both** `mediintel-backend` and `mediintel-ai-service`, then redeploy/restart those two services so CORS picks up the live domain.
2. Visit `https://your-app.vercel.app/login`:
   - Confirm sign-in works for `admin@mediintel.local` / `Password@123`.
   - Open `/ai-intelligence` and verify the assistant badge shows **Online** and answers `"Show a pie chart of available beds by ward"`.
   - Refresh directly on `/dashboard` or `/patients` to confirm `frontend/vercel.json` handles SPA routes cleanly without `404`.
