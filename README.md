# ClinicQueue

A clinic appointment system: patients book slots, staff and doctors see the day's queue, and AI can summarise each patient's notes (via Groq).

**Live demo:** https://clinic-queue-production-747457fa.up.railway.app
Spring Boot 3 (Java 17+), JPA/MySQL, and a React (Vite) frontend. One jar serves both the API and the website, so there is one link to deploy.

## Run locally (VS Code)

1. Install **JDK 17+**, **Maven**, **Node.js 18+** and **MySQL**, plus the VS Code **Extension Pack for Java**.
2. Create the database: `CREATE DATABASE clinic CHARACTER SET utf8mb4;`
3. Create `config/application.properties` (it is git-ignored) with your local MySQL login and first admin:
   ```properties
   spring.datasource.username=root
   spring.datasource.password=YOUR_PASSWORD
   admin.email=admin@yourclinic.com
   admin.password=YOUR_ADMIN_PASSWORD
   ```
4. Build the frontend once: `cd frontend`, `npm install`, `npm run build`.
5. From the project root run `mvn spring-boot:run` and open http://localhost:8080.

While developing the UI, run `npm run dev` in `frontend/` and open http://localhost:5173 (API calls are proxied to :8080).

## Who can do what

| Role | Created by | Can do |
|---|---|---|
| Patient | Self sign-up, or registered by staff | Book and cancel their own appointments |
| Doctor | Admin (created together with the doctor record) | Own queue only, start/finish own appointments, read and write notes for patients who have an appointment with them |
| Staff (receptionist) | Admin | Day queue for all doctors, status changes, notes and summaries, register walk-in patients |
| Admin | First admin from `ADMIN_EMAIL` / `ADMIN_PASSWORD` at startup | Everything staff can do, plus add/remove doctors (with their login) and staff accounts |

Public sign-up only ever creates patients. Staff, doctor and admin accounts cannot be self-created.

## Environment variables

| Variable | Purpose |
|---|---|
| `DB_URL` | e.g. `jdbc:mysql://HOST:3306/clinic?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata` |
| `DB_USER` / `DB_PASSWORD` | database credentials |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | creates the first admin at startup if none exists |
| `GROQ_API_KEY` | optional. Enables AI summaries (without it a basic summary is shown, labelled "Basic") |
| `GROQ_MODEL` | optional, default `openai/gpt-oss-120b` |
| `SEED_DEMO` | default `false`. Set `true` only to load fake demo data on an empty database. Demo accounts have known passwords, so never enable it on a public deployment |
| `PORT` | set by most hosts automatically |

## How double booking is prevented

`Appointment` has `UNIQUE (doctor_id, slot_start)`. `BookingService.book` does a friendly pre-check, then inserts;
if two requests race, the database rejects the loser and the API returns **409 "slot was just taken"**.
Cancelling deletes the row, which frees the slot.

Run the proof: `mvn test` (8 threads fight for one slot, exactly one wins). It needs a database with a doctor in it, so run it with `SEED_DEMO=true` on an empty test database.

## Deploy (live link)

Any host that runs Docker works (Railway, Render, Fly.io):

1. Push this folder to a GitHub repo.
2. Create a web service from the repo (it picks up the `Dockerfile`, which also builds the React app).
3. Add a MySQL database and set `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.
4. Open the URL it gives you and log in as the admin to add doctors and staff.

## API

| Method | Path | Who |
|---|---|---|
| POST | `/api/login`, `/api/register` | public |
| GET | `/api/doctors`, `/api/doctors/{id}/slots?date=YYYY-MM-DD` | logged in |
| POST/GET | `/api/patient/appointments` | patient |
| DELETE | `/api/patient/appointments/{id}` | patient |
| GET | `/api/staff/queue?date=` | staff, admin |
| PATCH | `/api/staff/appointments/{id}/status` | staff, admin |
| GET | `/api/staff/patients/{id}` | staff, admin |
| POST | `/api/staff/patients/{id}/notes`, `/summarize` | staff, admin |
| GET/PATCH | `/api/doctor/queue`, `/api/doctor/appointments/{id}/status` | doctor |
| GET/POST | `/api/doctor/patients/{id}`, `/api/doctor/patients/{id}/notes` | doctor |
| POST/DELETE | `/api/admin/doctors`, `/api/admin/staff` | admin |

## Known limitations

- Sessions are kept in memory, so users must log in again after a server restart.
- There is no change-password or forgot-password feature yet.
- One clinic per deployment (single tenant).
- Real patient data would need consent, encryption and compliance (for example India's DPDP Act).
- The AI call does not send the patient's name or email fields, but note text is sent to Groq as written.