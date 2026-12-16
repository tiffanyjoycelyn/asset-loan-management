# Office Asset Loan App (Aplikasi Peminjaman Aset Kantor)

A web app for managing office asset loans (laptops, projectors, cameras, and so on). Employees submit loan requests and admins approve or reject them.

| Layer    | Technology |
|----------|------------|
| Frontend | React 18 + Vite, Ant Design 5, React Router |
| Backend  | Spring Boot 3.5 (Java 21), Spring Security, Spring Data JPA, Flyway |
| Database | MySQL 8 |
| Auth     | Username + password, JWT in an **HttpOnly cookie**, CSRF protection |

The UI is in Bahasa Indonesia, matching the brief. Loan statuses are *Menunggu*, *Disetujui*, *Ditolak* and *Dikembalikan*.

---

## Features

**Login and roles**
- Login and logout with username and password. There are two roles: **Admin** and **User**.
- Pages and API endpoints are restricted by role. A user cannot open the admin page or call admin endpoints (the API returns `403`).

**Admin page** (`/admin`)
- Asset table with add, edit and delete through a pop-up form (name, asset code, category, availability status), plus search and filters.
- Table of all loan requests, with pending requests listed first and a status filter.
- **Setujui / Tolak** (approve / reject) buttons with a note. The note is required when rejecting.
- **Tandai Dikembalikan** button to mark an asset as returned.
- Summary cards: total assets, currently borrowed, pending, overdue.

**User page** (`/user`)
- List of available assets, showing which dates are already booked.
- **Ajukan** (request) button opens a pop-up form: borrow date, return date, purpose.
- History table of the user's own requests and their status.

---

## Demo accounts

Accounts are created automatically on the first start, when the database is empty. Passwords are **not hardcoded**. They are read from `.env`:

| Username | Role  | Password (from `.env`)  |
|----------|-------|-------------------------|
| `admin`  | Admin | `SEED_ADMIN_PASSWORD`   |
| `budi`   | User  | `SEED_USER_PASSWORD`    |
| `siti`   | User  | `SEED_USER_PASSWORD`    |

With the values from `.env.example`, these are `Admin@Demo2026` and `User@Demo2026`. If a seed password is left empty, a random one is generated and printed **once** in the backend log.

---

## How to run

### Option A — Docker (easiest: one command)

Requirements: [Docker Desktop](https://www.docker.com/products/docker-desktop/) (or Docker Engine with Compose v2).

```bash
# 1. Create your local config
cp .env.example .env            # Windows (cmd): copy .env.example .env

# 2. Edit .env and set at least JWT_SECRET to a random value:
#    openssl rand -base64 48

# 3. Build and start MySQL + backend + frontend
docker compose up --build
```

Open **http://localhost:3000** and log in with one of the demo accounts.

The first build downloads Maven and npm dependencies, so it takes a few minutes. To stop, press `Ctrl+C` or run `docker compose down`. Add `-v` to also delete the database.

### Option B — Run manually (for development)

Requirements:
- **JDK 21**
- **Maven 3.9+**
- **Node.js 20 or 22** (18.18+ also works)
- **MySQL 8**, either via Docker or installed locally

**1. Config**

```bash
cp .env.example .env
```

Spring Boot reads the same `.env` file automatically, so you don't need to export variables.

**2. Database** — choose one:

- *MySQL via Docker* (recommended, listens on port `3307` so it won't clash with a local MySQL):
  ```bash
  docker compose up -d mysql
  ```
- *Locally installed MySQL*: set `DB_PORT=3306` in `.env`, then create the database and user:
  ```sql
  CREATE DATABASE asset_loan CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER 'asset_loan'@'localhost' IDENTIFIED BY 'same-as-DB_PASSWORD-in-.env';
  GRANT ALL PRIVILEGES ON asset_loan.* TO 'asset_loan'@'localhost';
  ```

You don't need to create tables. Flyway creates the schema and sample assets on startup.

**3. Backend** (terminal 1)

```bash
cd backend
mvn spring-boot:run
```

The API runs on `http://localhost:8080`. Wait until the log shows `Started AssetLoanApplication`.

**4. Frontend** (terminal 2)

```bash
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173**. Always use the frontend URL, not port 8080. Vite proxies `/api` to the backend so the browser sees a single origin, which the secure cookie setup relies on.

### Running the tests

```bash
cd backend
mvn test
```

The unit tests cover the loan business rules (date validation, clash detection, status transitions), the brute-force lockout, and JWT signing and tamper rejection.

---

## Security design

| Risk | Mitigation |
|------|------------|
| Password leak from the database | Passwords stored as **BCrypt** hashes (cost 12). Passwords are never logged (`toString()` of DTOs masks them). |
| Token theft via XSS | The JWT lives in an **HttpOnly** cookie, so JavaScript can't read it (no `localStorage`). React escapes all output. nginx sends a strict **Content-Security-Policy**. |
| CSRF (cookie-based auth) | Cookies are `SameSite=Strict`, **and** there is a CSRF double-submit token (`XSRF-TOKEN` cookie → `X-XSRF-TOKEN` header). The token is rotated on login and logout. |
| Brute-force login | 5 failed attempts per IP + username → locked for 15 minutes (`429` + `Retry-After`). |
| Username enumeration | The same error message for every failure. Spring Security also hashes a dummy password for unknown users, so response timing doesn't reveal whether a username exists. |
| Token still valid after logout | Logout **revokes the token server-side** by incrementing `users.token_version`. Every request re-checks the token against the database (user exists, account enabled, version matches). |
| JWT forgery / tampering | HS256 only (no `alg: none` or algorithm confusion). Secret must be ≥ 256 bits, or the app refuses to start. Issuer and expiry are validated. Tokens are short-lived (60 minutes by default). |
| Privilege escalation | Roles are enforced at **two layers**: URL rules in `SecurityConfig` and `@PreAuthorize` on every controller. Unknown endpoints are **denied by default**. The role is read from the database, never trusted from the token. |
| IDOR (seeing other people's data) | User endpoints never accept a user ID. The borrower is always the logged-in user, and users only get their own history. Booked dates shown to users don't include other borrowers' names. |
| Mass assignment | Dedicated request DTOs (entities are never bound directly). Unknown JSON fields are rejected (`400`). |
| Injection | JPA parameterized queries only. Bean Validation on every input. User input is sanitized before logging (no log forging). |
| Double booking (race condition) | Requests and approvals lock the asset row (`SELECT … FOR UPDATE`) with `READ COMMITTED` isolation, and loans use optimistic locking (`@Version`). The database also enforces `CHECK` constraints. |
| Information leakage | Generic `500` messages with no stack traces. Security headers: CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy: no-referrer`. |
| Secrets in the repository | All secrets come from `.env`, which is git-ignored. No hardcoded passwords. |
| Network exposure (Docker) | Ports are bound to `127.0.0.1` only. The backend isn't exposed (only reachable through nginx). The backend container runs as a non-root user. |

**Before going to production:** serve over HTTPS (keep `COOKIE_SECURE=true`; HSTS is sent automatically over HTTPS), use a fresh `JWT_SECRET`, and move the login rate limiter to shared storage (for example Redis) if running more than one backend instance.

---

## Business rules and design decisions

- **Asset availability status** is set by the admin: *Tersedia* (available), *Perbaikan* (under maintenance) or *Tidak Aktif* (retired). Only *Tersedia* assets can be requested.
- **"Sedang dipinjam" (currently borrowed) is derived**, not stored. It's computed from approved loans, so it can never contradict the loan data. An asset that is currently borrowed can still be requested for **dates that don't clash**, and the user sees which dates are taken.
- **Clash rule:** a request is refused if its date range (inclusive) overlaps an **approved** loan of the same asset. An **overdue** loan (approved, past its return date, not yet returned) blocks the asset until it's marked returned, because the asset is physically still out.
- Pending requests from other users don't block a new request; the admin decides. **When the admin approves one request, every other pending request for the same asset with overlapping dates is rejected automatically**, with a note saying which dates were taken. The admin sees a warning listing them before confirming. Approval also re-checks for clashes. A user can't submit duplicate overlapping pending requests for the same asset.
- **Dates:** return date ≥ borrow date (required by the brief). Borrow date ≥ today, at most 365 days ahead. Maximum loan length is 90 days. Purpose must be 10–500 characters. All of this is validated in both the frontend and the backend.
- **Statuses:** `PENDING → APPROVED → RETURNED` or `PENDING → REJECTED`. Invalid transitions are rejected (`409`).
- A rejection **requires a note**. A note on approval is optional.
- **Deleting an asset** that already has loan history is refused, to keep the history intact. Set its status to *Tidak Aktif* instead. Assets with no history can be deleted.
- Dates and times use the `Asia/Jakarta` timezone (configurable with `APP_TIMEZONE`).

---

## API reference

All endpoints are under `/api`. Errors share one JSON format:
`{ status, error, code, message, fieldErrors?, path, timestamp }`.

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| GET  | `/api/auth/csrf` | public | Issue the CSRF cookie |
| POST | `/api/auth/login` | public | Log in `{ username, password }` → sets the HttpOnly cookie |
| POST | `/api/auth/logout` | public | Revoke the token and clear the cookie |
| GET  | `/api/auth/me` | logged in | Current user |
| GET  | `/api/admin/assets` | ADMIN | All assets (+ current borrower) |
| POST | `/api/admin/assets` | ADMIN | Create an asset |
| PUT  | `/api/admin/assets/{id}` | ADMIN | Update an asset |
| DELETE | `/api/admin/assets/{id}` | ADMIN | Delete an asset (only if it has no loan history) |
| GET  | `/api/admin/loans` | ADMIN | All loan requests |
| POST | `/api/admin/loans/{id}/approve` | ADMIN | Approve `{ note? }` → `{ loan, autoRejected[] }` (clashing pending requests rejected automatically) |
| POST | `/api/admin/loans/{id}/reject` | ADMIN | Reject `{ note }` |
| POST | `/api/admin/loans/{id}/return` | ADMIN | Mark as returned |
| GET  | `/api/user/assets` | USER | Available assets + booked date ranges |
| GET  | `/api/user/loans` | USER | My loan requests |
| POST | `/api/user/loans` | USER | Submit a request `{ assetId, startDate, endDate, purpose }` |

Every `POST`/`PUT`/`DELETE` request must include the `X-XSRF-TOKEN` header. The frontend handles this automatically.

---

## Project structure

```
.
├── backend/                         Spring Boot REST API
│   ├── src/main/java/com/assetloan/
│   │   ├── auth/                    login / logout / me
│   │   ├── security/                JWT cookie, CSRF, brute-force guard, error handlers
│   │   ├── config/                  SecurityConfig, properties, seeder
│   │   ├── asset/                   asset entity, service, admin & user controllers
│   │   ├── loan/                    loan entity (state machine), business rules, controllers
│   │   ├── user/                    user entity & repository
│   │   └── common/                  error format & exceptions
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration/            Flyway schema + sample assets
│   └── src/test/                    unit tests
├── frontend/                        React + Vite app
│   ├── src/api/                     fetch client (CSRF-aware) & endpoints
│   ├── src/auth/                    auth context & role guard
│   ├── src/pages/                   LoginPage, AdminPage, UserPage
│   ├── src/components/              pop-up forms, layout, status tags
│   └── nginx.conf                   production server + security headers
├── docker-compose.yml
└── .env.example
```

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `Public Key Retrieval is not allowed` (local MySQL without SSL) | Add `DB_URL_PARAMS=?allowPublicKeyRetrieval=true&useSSL=false` to `.env` (local only). |
| `Access denied for user 'asset_loan'` | `DB_USERNAME` / `DB_PASSWORD` in `.env` must match the MySQL user. With Docker, if you changed the password after the first start, run `docker compose down -v` to recreate the database. |
| Port 3307, 3000, 5173 or 8080 already in use | Change `DB_PORT` / `WEB_PORT` in `.env`, or stop the other program. |
| Login succeeds but you're sent straight back to the login page (Safari on `http://localhost`) | Set `COOKIE_SECURE=false` in `.env` (local only) and restart the backend. |
| "Token keamanan (CSRF) tidak valid" | Reload the page. A new token is issued automatically. |
| Forgot the generated seed password | Set `SEED_*_PASSWORD` in `.env`, then reset the database (`docker compose down -v`, or drop and recreate the `asset_loan` database). |
| `JWT_SECRET terlalu pendek` at startup | Use at least 32 characters, for example the output of `openssl rand -base64 48`. |
