# PLAN — Office Asset Loan App

Implementation plan for the *Aplikasi Peminjaman Aset Kantor* technical test.
This document explains **what** is built, **how** it is structured, and **why** key decisions were made.

---

## 1. Goal & scope

Build a simple web app where **employees request to borrow office assets** (laptops, projectors, cameras, …) and **admins approve or reject** the requests.

| Constraint (from brief) | Decision |
|---|---|
| Frontend: React | React 18 + Vite, Ant Design 5 as UI library |
| Backend: Spring Boot REST API | Spring Boot 3.5 (Java 21) |
| Database: MySQL | MySQL 8, schema managed by Flyway |
| Auth: username + password | Spring Security, BCrypt, JWT in HttpOnly cookie + CSRF token |
| One page per role + login page | `/login`, `/admin`, `/user` |
| Runs locally, no deploy | Docker Compose (one command) **or** manual run |
| Time: 2 working days | See timeline in §8 |

**Out of scope:** user registration / user management UI, email notifications, file uploads, deployment.

---

## 2. Requirements checklist

### 2.1 Authentication & roles
- [x] Login and logout
- [x] Two roles: **Admin** and **User**
- [x] Pages restricted by role (frontend route guard)
- [x] Endpoints restricted by role (backend — URL rules **and** `@PreAuthorize`), user gets `403` on admin APIs

### 2.2 Admin page (1 page)
- [x] Asset table: add / edit / delete via pop-up form (name, asset code, category, availability status)
- [x] Table of all loan requests
- [x] Approve / reject buttons with a note
- [x] Button to mark an asset as returned

### 2.3 User page (1 page)
- [x] List of available assets
- [x] "Ajukan" button opens a pop-up form (borrow date, return date, purpose)
- [x] History table of own requests with status: Menunggu, Disetujui, Ditolak, Dikembalikan

### 2.4 Business rules
- [x] A borrowed asset cannot be requested again for clashing date ranges
- [x] Return date cannot be earlier than borrow date
- [x] Input validation on **both** frontend and backend

---

## 3. Architecture

```
 Browser
   │  http://localhost:5173 (dev)  or  :3000 (Docker)
   ▼
 ┌─────────────────────────┐
 │ Frontend (React + Vite) │  dev: Vite proxy  /  Docker: nginx
 │  - static UI            │  /api/*  ──────────────┐
 └─────────────────────────┘                        │ same origin
                                                    ▼
                                    ┌──────────────────────────────┐
                                    │ Backend (Spring Boot :8080)  │
                                    │  Security filter chain       │
                                    │   → Controllers → Services   │
                                    │   → JPA Repositories         │
                                    └──────────────┬───────────────┘
                                                   ▼
                                    ┌──────────────────────────────┐
                                    │ MySQL 8 (Flyway migrations)  │
                                    └──────────────────────────────┘
```

**Why a proxy (same origin)?** The browser only talks to one origin, so auth cookies can be `SameSite=Strict` and CORS never needs to be opened.

### Backend layering (package by feature)
| Package | Responsibility |
|---|---|
| `auth` | login, logout, current user, CSRF bootstrap |
| `security` | JWT issuing/validation, cookie handling, brute-force guard, JSON 401/403 |
| `config` | `SecurityConfig`, typed properties, clock, data seeder |
| `asset` | asset entity, CRUD service, admin & user controllers |
| `loan` | loan entity (state machine), business rules, admin & user controllers |
| `user` | user entity & repository |
| `common` | unified error format & exception handler |

### Frontend structure
| Folder | Responsibility |
|---|---|
| `api/` | `fetch` wrapper (CSRF-aware, 401 handling) + endpoint functions |
| `auth/` | `AuthContext` (user in memory only) + `RequireRole` guard |
| `pages/` | `LoginPage`, `AdminPage`, `UserPage` |
| `components/` | pop-up forms, layout, status tags |
| `utils/` | labels, date formatting, clash check, form error mapping |

---

## 4. Data model

```
users                     assets                     loans
──────────────            ──────────────             ─────────────────────
id (PK)                   id (PK)                    id (PK)
username (unique)         name                       asset_id     → assets.id
password_hash (BCrypt)    asset_code (unique)        borrower_id  → users.id
full_name                 category                   start_date
role  ADMIN|USER          status                     end_date     (CHECK ≥ start_date)
enabled                     AVAILABLE                purpose
token_version               MAINTENANCE              status  PENDING|APPROVED|
created_at                  RETIRED                          REJECTED|RETURNED
                          created_at / updated_at    admin_note
                                                     decided_by → users.id
                                                     decided_at / returned_at
                                                     created_at
                                                     version (optimistic lock)
```

**Loan status flow**

```
PENDING ──approve──▶ APPROVED ──mark returned──▶ RETURNED
   │
   └────reject─────▶ REJECTED
```
Any other transition is rejected with `409 Conflict`.

**Design decision:** "currently borrowed" is **derived** from `APPROVED` loans instead of being stored as an asset status. This avoids two sources of truth contradicting each other (e.g. asset says "borrowed" but all loans are returned).

---

## 5. API design

| Method | Endpoint | Role | Purpose |
|---|---|---|---|
| GET | `/api/auth/csrf` | public | Issue CSRF cookie |
| POST | `/api/auth/login` | public | Login → HttpOnly cookie |
| POST | `/api/auth/logout` | public | Revoke token + clear cookie |
| GET | `/api/auth/me` | logged in | Current user |
| GET/POST | `/api/admin/assets` | ADMIN | List / create assets |
| PUT/DELETE | `/api/admin/assets/{id}` | ADMIN | Update / delete asset |
| GET | `/api/admin/loans` | ADMIN | All loan requests |
| POST | `/api/admin/loans/{id}/approve` | ADMIN | Approve (optional note) |
| POST | `/api/admin/loans/{id}/reject` | ADMIN | Reject (note required) |
| POST | `/api/admin/loans/{id}/return` | ADMIN | Mark returned |
| GET | `/api/user/assets` | USER | Available assets + booked ranges |
| GET/POST | `/api/user/loans` | USER | Own history / submit request |

Uniform error body: `{ status, error, code, message, fieldErrors?, path, timestamp }`.

---

## 6. Security plan

| Threat | Mitigation |
|---|---|
| Password leak | BCrypt (cost 12); passwords never logged; no hardcoded credentials (seeded from `.env`) |
| Token theft via XSS | JWT in **HttpOnly** cookie (never in `localStorage`); React escaping; CSP headers |
| CSRF | `SameSite=Strict` + double-submit CSRF token, rotated on login/logout |
| Brute force | 5 failures per IP+username → 15-min lock (`429`) |
| Username enumeration | Generic error message; constant-time behaviour from Spring Security |
| Token reuse after logout | Server-side revocation via `token_version`; token re-checked against DB on every request |
| JWT forgery | HS256 only, ≥256-bit secret enforced, issuer + expiry validated, 60-min TTL |
| Privilege escalation | Role checked at URL **and** method level; default-deny; role read from DB, not token |
| IDOR | User endpoints have no user-ID parameter; borrower = logged-in user |
| Mass assignment | Request DTOs only; unknown JSON fields rejected |
| Injection | Parameterized JPA queries, Bean Validation, log sanitization |
| Double booking (race) | `SELECT … FOR UPDATE` on asset + `READ COMMITTED`; `@Version` on loans; DB `CHECK` constraints |
| Info leakage | No stack traces to client; generic 500 message |
| Network exposure | Docker ports bound to `127.0.0.1`; backend not published; non-root container |

---

## 7. Business rules (detailed)

| Rule | Where enforced |
|---|---|
| Only `AVAILABLE` assets can be requested / approved | Service |
| Borrow date ≥ today, ≤ today + 365 days | Frontend date picker + service |
| Return date ≥ borrow date | Frontend + service + DB `CHECK` |
| Max loan length 90 days | Frontend + service |
| Purpose 10–500 characters | Frontend + DTO + service |
| Request clashes with an **approved** loan (inclusive ranges) → rejected | Frontend (warning) + service (authoritative) |
| Overdue approved loan blocks the asset until returned | Service query + frontend check |
| Same user cannot submit duplicate overlapping **pending** requests for one asset | Service |
| Approval re-checks clashes (another request may have been approved meanwhile) | Service, under row lock |
| Approving a request **automatically rejects** all other pending requests for the same asset with overlapping dates (note: "Ditolak otomatis: …"); admin is warned before confirming | Service (same transaction & lock) + approve pop-up warning |
| Reject requires a note; approve note optional | Frontend + service |
| Only `APPROVED` loans can be marked returned | Entity state machine |
| Assets with loan history cannot be deleted → set *Tidak Aktif* instead | Service |

Overlap formula: `existing.start ≤ requested.end AND existing.end ≥ requested.start`.

---

## 8. Timeline (2 working days)

### Day 1 — Backend
| Time | Task |
|---|---|
| 09:00–10:00 | Read brief, define scope, data model, API contract (this plan) |
| 10:00–11:00 | Project setup: Spring Boot, MySQL, Flyway schema + sample data, Docker Compose for DB |
| 11:00–13:00 | Security: user entity, BCrypt, login/logout, JWT cookie, CSRF, role rules, error handlers |
| 14:00–15:30 | Assets: entity, CRUD service, admin + user endpoints, validation |
| 15:30–17:00 | Loans: entity state machine, create/approve/reject/return, clash rule, locking |
| 17:00–18:00 | Unit tests (business rules, brute-force guard, JWT) + manual API testing |

### Day 2 — Frontend & polish
| Time | Task |
|---|---|
| 09:00–10:00 | Vite + React + Ant Design setup, API client (CSRF, 401 handling), auth context, routing & guards |
| 10:00–11:00 | Login page |
| 11:00–13:00 | Admin page: asset table + form pop-up, loan table + approve/reject pop-up, mark returned |
| 14:00–15:30 | User page: available assets, request pop-up with date validation & clash check, history table |
| 15:30–16:30 | End-to-end testing of all flows & edge cases (see §9) |
| 16:30–17:30 | Dockerfiles, nginx config, README, `.env.example` |
| 17:30–18:00 | Final review, push to GitHub, send email |

---

## 9. Testing plan

**Automated (backend unit tests — `mvn test`)**
- Loan creation: valid request, past borrow date, return < borrow, short purpose, clash with approved loan, unavailable asset
- Approval: success with note, refused on clash, auto-rejects overlapping pending requests (and nothing is auto-rejected if approval fails); rejection requires note; only approved loans can be returned
- Brute-force guard: lock after 5 failures, unlock after 15 minutes, reset on success
- JWT: valid token decodes, wrong key rejected, tampered token rejected

**Manual end-to-end checklist**
- [ ] Login as admin → lands on `/admin`; as user → lands on `/user`
- [ ] Wrong password shows generic error; 6th attempt shows lock message
- [ ] User opening `/admin` is redirected; user calling `/api/admin/assets` gets `403`
- [ ] Logout, then reuse old cookie → `401`
- [ ] Admin: add / edit / delete asset; duplicate asset code shows field error
- [ ] User: request asset → appears as *Menunggu* in history and in admin table
- [ ] Admin approves → user sees *Disetujui*; asset shows as borrowed
- [ ] Another user requests clashing dates → refused; non-clashing dates → accepted
- [ ] Admin rejects without note → blocked; with note → user sees *Ditolak* + note
- [ ] Admin marks returned → user sees *Dikembalikan*; dates become free again
- [ ] Return date earlier than borrow date → blocked in form and by API

---

## 10. Risks & assumptions

| Item | Note |
|---|---|
| Timezone | "Today" is computed in `Asia/Jakarta` (configurable via `APP_TIMEZONE`) |
| Single backend instance | Brute-force counter is in memory; use Redis for multiple instances |
| Secure cookies on `http://localhost` | Works in Chrome/Firefox; Safari may need `COOKIE_SECURE=false` locally |
| Users are seeded | No registration UI (not in brief); accounts `admin`, `budi`, `siti` created on first start |
| Pending requests don't block others | Admin decides; approving one auto-rejects the overlapping others |

---

## 11. Future improvements

- User management page (create users, reset passwords, disable accounts)
- Server-side pagination & search for large data
- Email / in-app notifications on approval or rejection
- User can cancel own pending request
- Audit log page (who approved/returned what, when)
- Integration tests with Testcontainers + CI pipeline (GitHub Actions)
- Refresh-token flow for longer sessions
