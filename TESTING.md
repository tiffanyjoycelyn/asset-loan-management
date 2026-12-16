# TESTING — Manual End-to-End Test Cases

Manual test cases for the Office Asset Loan App. Work through them in order: later sections reuse data created earlier.
Tick the **Result** column (✅ pass / ❌ fail) and write anything unexpected in **Notes** at the end.

Automated unit tests: `cd backend && mvn test` (19 tests: loan rules, brute-force guard, JWT).

---

## 0. Setup

### 0.1 Environment
| Item | Value |
|---|---|
| App URL | **http://localhost:5173** (manual run) or **http://localhost:3000** (Docker) |
| Backend | `http://localhost:8080` (or `8081` if `SERVER_PORT=8081`). Always test **through the app URL**, not the backend port. |
| Browser | Chrome or Edge recommended. Use a normal window for one account and an **Incognito** window for a second account at the same time. |
| Tools | Browser DevTools (`F12`), `curl` (built into Windows 10/11), MySQL client (optional) |

### 0.2 Accounts (seeded on first start)
| Username | Role | Password |
|---|---|---|
| `admin` | Admin | `SEED_ADMIN_PASSWORD` (default `Admin@Demo2026`) |
| `budi` | User | `SEED_USER_PASSWORD` (default `User@Demo2026`) |
| `siti` | User | `SEED_USER_PASSWORD` (default `User@Demo2026`) |

### 0.3 Seed assets
| ID | Code | Name | Status |
|---|---|---|---|
| 1 | LPT-001 | Laptop Lenovo ThinkPad T14 | Tersedia |
| 2 | LPT-002 | Laptop Dell Latitude 5440 | Tersedia |
| 3 | LPT-003 | MacBook Air M2 | Tersedia |
| 4 | PRJ-001 | Proyektor Epson EB-X51 | Tersedia |
| 5 | PRJ-002 | Proyektor BenQ MW560 | **Perbaikan** |
| 6 | CAM-001 | Kamera Sony Alpha A6400 | Tersedia |
| 7 | CAM-002 | Kamera Canon EOS M50 | Tersedia |
| 8 | MON-001 | Monitor LG 27 inci | Tersedia |
| 9 | AUD-001 | Speaker Portable JBL Charge | Tersedia |

### 0.4 Conventions
- **D** = today, **D+1** = tomorrow, **D+3** = three days from today, etc.
- "Valid purpose" = any text of **10+ characters**, e.g. `Presentasi ke klien PT ABC`.
- Start from a **fresh database** for a clean run (see §10 Reset).

---

## A. Authentication & session

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| A1 | Admin login | Login as `admin` | Redirected to `/admin`; header shows "Administrator" + **Admin** tag | ☐ |
| A2 | User login | Logout → login as `budi` | Redirected to `/user`; header shows "Budi Santoso" + **User** tag | ☐ |
| A3 | Wrong password | Login `budi` / `salah123` | Red alert **"Username atau password salah."**; password field cleared | ☐ |
| A4 | Unknown username | Login `tidakada` / `apaSaja123` | **Same** message as A3 (does not reveal the username doesn't exist) | ☐ |
| A5 | Username is case-insensitive | Login `BUDI` / correct password | Login succeeds | ☐ |
| A6 | Empty fields | Click **Masuk** with empty form | Inline "Username wajib diisi" / "Password wajib diisi"; no request sent | ☐ |
| A7 | Brute-force lock | Use username `siti`: enter wrong password **5×**, then a 6th time (wrong **or** correct) | Attempts 1–5: "Username atau password salah." Attempt 6: **"Terlalu banyak percobaan login yang gagal. Silakan coba lagi dalam 15 menit."** | ☐ |
| A8 | Lock is per username | While `siti` is locked, login as `budi` | `budi` logs in normally | ☐ |
| A9 | Lock expires | Wait 15 minutes (or restart the backend — the counter is in memory) → login `siti` correctly | Login succeeds | ☐ |
| A10 | Session survives refresh | Logged in as `budi`, press `F5` | Still logged in on `/user` | ☐ |
| A11 | Logout | Click **Keluar** | Redirected to `/login`; pressing browser **Back** or opening `/user` returns to `/login` | ☐ |
| A12 | Already logged in → /login | Logged in as admin, open `/login` | Redirected to `/admin` | ☐ |
| A13 | Session expiry | Set `JWT_TTL=1m` in `.env`, restart backend, login, wait > 1 minute, click **Muat Ulang** | Warning "Sesi Anda telah berakhir…" and redirected to `/login`. **Set `JWT_TTL` back to `60m` afterwards.** | ☐ |

> **Note A7–A9:** the lock key is *IP + username*, so a different username or a different machine isn't affected. This prevents an attacker from locking other people out.

---

## B. Authorization (roles)

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| B1 | Not logged in → protected page | Logout, open `/admin` and `/user` directly | Both redirect to `/login` | ☐ |
| B2 | User opens admin page | Login as `budi`, type `/admin` in the address bar | Redirected to `/user` | ☐ |
| B3 | Admin opens user page | Login as `admin`, open `/user` | Redirected to `/admin` | ☐ |
| B4 | User calls admin API | Logged in as `budi`, open `http://localhost:5173/api/admin/assets` in the browser | JSON with `"status": 403`, `"code": "ACCESS_DENIED"` | ☐ |
| B5 | Admin calls user API | Logged in as `admin`, open `/api/user/loans` | `403 ACCESS_DENIED` | ☐ |
| B6 | Not logged in calls API | Logout, open `/api/admin/assets` | `401 UNAUTHENTICATED` | ☐ |
| B7 | Unregistered API path | Logged in, open `/api/internal/test` | `403` (default deny for anything not explicitly allowed), no stack trace | ☐ |
| B8 | User sees only own data | `budi` and `siti` each submit one request (see E1). Check each user's **Riwayat Pengajuan Saya** | Each user only sees their own requests | ☐ |

---

## C. Security controls

Helper snippets are in §9.

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| C1 | Auth cookie is protected | Logged in → DevTools → **Application → Cookies** | `ACCESS_TOKEN`: **HttpOnly ✓**, **Secure ✓**, **SameSite Strict**, Path `/api`. `XSRF-TOKEN`: *not* HttpOnly (the SPA must read it) | ☐ |
| C2 | JavaScript can't read the token | DevTools Console: `document.cookie` | Shows `XSRF-TOKEN=…` only, **no** `ACCESS_TOKEN` | ☐ |
| C3 | Nothing in browser storage | DevTools → Application → Local Storage / Session Storage | Empty (no token or user data) | ☐ |
| C4 | Logout revokes token server-side | Before logout, copy the `ACCESS_TOKEN` value (C1). Run §9.2 curl → `200`. Click **Keluar**. Run the same curl again | First call `200` with user JSON; after logout **`401`** even though the token hasn't expired | ☐ |
| C5 | CSRF protection | Logged in as `budi`, run §9.3 (request **without** CSRF header) | `403`, `"code": "CSRF_INVALID"`; no loan created | ☐ |
| C6 | Unknown fields rejected (mass assignment) | Run §9.4 (adds `"borrowerId": 3` / `"status": "APPROVED"`) | `400`, `"code": "MALFORMED_REQUEST"`; no loan created | ☐ |
| C7 | Passwords hashed | §9.5 SQL: `SELECT username, password_hash FROM users;` | Values start with `$2a$12$…` (BCrypt), never plain text | ☐ |
| C8 | Security headers | DevTools → **Network** → click any `/api/...` request → Response Headers | `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `Cache-Control: no-cache, no-store…` | ☐ |
| C9 | XSS is rendered as text | Submit a request with purpose `<script>alert(1)</script> test xss` | Shown literally as text in tables; **no alert pops up** | ☐ |
| C10 | No error details leak | As admin, open `/api/admin/assets/abc` in the browser (GET isn't supported on that path) | `405 METHOD_NOT_ALLOWED` with a friendly JSON message; no stack trace / class names | ☐ |

---

## D. Admin — asset management

Login as `admin` → tab **Aset**.

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| D1 | List assets | Open tab **Aset** | 9 seed assets, sorted by name; PRJ-002 shows **Perbaikan** | ☐ |
| D2 | Add asset | **Tambah Aset** → Name `Tablet Samsung Tab S9`, Code `tab-001`, Category Lainnya, Status Tersedia → save | Success message; row appears with code **TAB-001** (auto uppercase) | ☐ |
| D3 | Required fields | **Tambah Aset** → save empty | Inline errors on name, code, category | ☐ |
| D4 | Invalid code format | Code `AB` (too short), then `LPT 010` (space), then `@@@` | Inline: "Kode aset 3–30 karakter, hanya huruf, angka, dan tanda hubung (-)" | ☐ |
| D5 | Duplicate code | Add asset with code `LPT-001` | Error **under the Kode Aset field**: "Kode aset sudah digunakan oleh aset lain." | ☐ |
| D6 | Edit asset | Edit TAB-001 → name `Tablet Samsung Tab S9 FE` → save | Row updated | ☐ |
| D7 | Edit keeps own code | Edit LPT-002 and save without changing the code | Saves successfully (own code isn't a duplicate) | ☐ |
| D8 | Delete asset without history | Delete **TAB-001** → confirm | Removed from table | ☐ |
| D9 | Delete asset with history | After E1, try deleting **LPT-001** | Refused: "Aset tidak dapat dihapus karena sudah memiliki riwayat peminjaman. Ubah statusnya menjadi "Tidak Aktif"…" | ☐ |
| D10 | Hide asset from users | Edit CAM-002 → status **Tidak Aktif**. Check as `budi` | CAM-002 not in **Aset Tersedia**. Set back to **Tersedia** → visible again | ☐ |
| D11 | Search & filter | Type `laptop` in search; use Kategori / Status column filters | Table filters correctly | ☐ |

---

## E. User — loan requests

Login as `budi`.

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| E1 | Submit valid request | LPT-001 → **Ajukan** → D+1 to D+3, valid purpose → **Kirim Pengajuan** | Success message; history shows the request as **Menunggu** | ☐ |
| E2 | Only available assets shown | Look at **Aset Tersedia** | PRJ-002 (Perbaikan) is **not** listed | ☐ |
| E3 | Past dates disabled | Open the Tanggal Pinjam picker | Dates before today are greyed out | ☐ |
| E4 | Return before borrow — form | Borrow D+5, then return date: dates before D+5 are greyed out. Pick D+5 first, then change borrow to D+7 | Return field shows "Tanggal kembali tidak boleh lebih awal dari tanggal pinjam." | ☐ |
| E5 | Return before borrow — API | Run §9.1 with `startDate` D+5, `endDate` D+3 | `400`, `fieldErrors.endDate` = "Tanggal kembali tidak boleh lebih awal dari tanggal pinjam." | ☐ |
| E6 | Same day loan | Borrow D, return D | Accepted (1-day loan is valid) | ☐ |
| E7 | Max 90 days | Borrow D+1; try return D+91 | Disabled in picker; via API (§9.1) → `400` "Lama peminjaman maksimal 90 hari." | ☐ |
| E8 | Purpose validation | Empty purpose; then `rapat` (5 chars); then 10 spaces | "Keperluan wajib diisi" / "Keperluan minimal 10 karakter." | ☐ |
| E9 | Unavailable asset via API | Run §9.1 with `assetId: 5` (PRJ-002, Perbaikan) | `409` "Aset sedang tidak tersedia untuk dipinjam." | ☐ |
| E10 | Non-existent asset via API | Run §9.1 with `assetId: 9999` | `404` "Aset tidak ditemukan." | ☐ |
| E11 | Duplicate pending request | `budi` requests LPT-001 again for D+2 to D+4 (overlaps E1, still pending) | `409` "Anda sudah memiliki pengajuan yang masih menunggu untuk aset ini…" | ☐ |
| E12 | Visible in admin | Login as admin → tab **Pengajuan** | E1 request listed at the top with **Menunggu**, Badge on tab shows pending count | ☐ |

---

## F. Admin — processing requests

Login as `admin` → tab **Pengajuan**.

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| F1 | Approve with note | Request from E1 → **Setujui** → note `Ambil di ruang IT lt. 2` → confirm | Status **Disetujui**, note shown | ☐ |
| F2 | User sees approval | Login as `budi` | History: **Disetujui** + admin note | ☐ |
| F3 | Asset shows as borrowed | Admin → tab **Aset**; user → **Aset Tersedia** | If the loan started (start ≤ D): admin "Sedang Dipinjam" column shows *Budi Santoso s/d …*, user sees **Sedang dipinjam** tag. Booked range D+1–D+3 appears under **Jadwal Terpakai** | ☐ |
| F4 | Approve without note | Approve another pending request leaving note empty | Allowed (note optional on approve) | ☐ |
| F5 | Reject without note | `siti` requests CAM-001 D+1–D+2. Admin → **Tolak** → empty note → confirm | Blocked: "Catatan wajib diisi saat menolak" | ☐ |
| F6 | Reject with note | Same request → note `Kamera dipakai untuk acara kantor` → **Tolak** | Status **Ditolak**; `siti` sees **Ditolak** + note | ☐ |
| F7 | Mark returned | Approved request → **Tandai Dikembalikan** → confirm | Status **Dikembalikan**; `budi` sees **Dikembalikan** | ☐ |
| F8 | Dates freed after return | After F7, `siti` requests LPT-001 for the same dates as E1 | Accepted (returned loans no longer block) | ☐ |
| F9 | No actions on finished requests | Look at Ditolak / Dikembalikan rows | Aksi column shows `-` | ☐ |
| F10 | Approve when asset under maintenance | `budi` requests MON-001 D+1–D+2. Admin sets MON-001 to **Perbaikan**, then tries to approve | `409` "Aset sedang tidak tersedia (perbaikan / tidak aktif)…". Reject it, set MON-001 back to **Tersedia** | ☐ |
| F11 | Two admins, same request | Open admin in 2 tabs. Approve a request in tab 1, then click **Setujui** on the same (stale) row in tab 2 | Tab 2: error "Hanya pengajuan berstatus Menunggu yang dapat disetujui." and table reloads | ☐ |
| F12 | Status filter | Use the Segmented filter (Semua / Menunggu / Disetujui / Ditolak / Dikembalikan) | Counts and rows match | ☐ |

---

## G. Date clash rules (core business rule)

Setup: admin approves a loan for **LPT-003** from **D+5 to D+8** (requested by `budi`).

| ID | `siti` requests LPT-003 | Overlap? | Expected | Result |
|---|---|---|---|---|
| G1 | D+5 → D+8 (same range) | Yes | Refused (form shows clash; API `409` "Aset sudah dipinjam pada rentang tanggal tersebut…") | ☐ |
| G2 | D+3 → D+5 (ends on first day) | Yes (inclusive) | Refused | ☐ |
| G3 | D+8 → D+10 (starts on last day) | Yes (inclusive) | Refused | ☐ |
| G4 | D+6 → D+7 (inside) | Yes | Refused | ☐ |
| G5 | D+3 → D+10 (covers whole range) | Yes | Refused | ☐ |
| G6 | D+1 → D+4 (before) | No | **Accepted** | ☐ |
| G7 | D+9 → D+12 (after) | No | **Accepted** | ☐ |
| G8 | Auto-reject on approval | `budi` submits LPT-002 D+10–D+12 and `siti` submits LPT-002 D+11–D+13 (both pending — allowed). Admin clicks **Setujui** on budi's request | Pop-up shows warning "1 pengajuan lain … akan otomatis ditolak" listing Siti. After confirming: message "Pengajuan disetujui. 1 pengajuan lain yang bentrok otomatis ditolak." Budi = **Disetujui**; Siti = **Ditolak** with note "Ditolak otomatis: aset sudah disetujui untuk peminjam lain pada tanggal …" | ☐ |
| G8b | Non-clashing pending stays | Same as G8 but `siti` submits LPT-002 D+14–D+15 | No warning; after approving budi, Siti's request stays **Menunggu** | ☐ |
| G8c | Other assets unaffected | `budi` LPT-002 and `siti` CAM-001 on the same dates; approve budi | Siti's CAM-001 request stays **Menunggu** | ☐ |
| G9 | Clash bypassing the form | As `siti`, run §9.1 with LPT-003 D+6–D+7 | `409` from the backend (the backend is the real guard) | ☐ |
| G10 | Overdue blocks the asset | Make an approved loan overdue with §9.5 SQL, reload pages | Admin & user see **Terlambat**; "Terlambat Dikembalikan" card = 1; any new request for that asset is refused until admin clicks **Tandai Dikembalikan** | ☐ |

> **Note:** pending requests from *other* users do not block a new request (G8). When the admin approves one, the overlapping pending requests for the same asset are rejected automatically in the same database transaction. Approval also re-checks clashes under a row lock, so double booking is impossible even if two admins approve at the same moment.

---

## H. UI / error handling

| ID | Scenario | Steps | Expected | Result |
|---|---|---|---|---|
| H1 | Backend down | Stop the backend (`Ctrl+C`), click **Muat Ulang** or log in | A friendly error message appears (e.g. "Terjadi kesalahan pada server…" or "Tidak dapat terhubung ke server…"); no white screen or crash | ☐ |
| H2 | Backend back | Start backend again, reload page | Works; session still valid if within TTL | ☐ |
| H3 | Double-click submit | Click **Kirim Pengajuan** twice quickly | Only one request created (button shows loading; second identical request gets `409`) | ☐ |
| H4 | Mobile layout | DevTools → device toolbar (e.g. iPhone 12) | Tables scroll horizontally; header and modals remain usable | ☐ |
| H5 | Long text | Purpose with 500 characters | Counter shows 500/500, input stops; table cell truncated with ellipsis | ☐ |
| H6 | Dates & language | Check date display | Indonesian format, e.g. `18 Des 2026`; statuses Menunggu / Disetujui / Ditolak / Dikembalikan | ☐ |

---

## 9. Helper snippets

### 9.1 Send a loan request directly to the API (bypasses the form)
Login as a **user**, open DevTools **Console** on the app page, edit the values, and paste:

```js
fetch('/api/user/loans', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'X-XSRF-TOKEN': decodeURIComponent(document.cookie.match(/XSRF-TOKEN=([^;]+)/)[1]),
  },
  body: JSON.stringify({
    assetId: 1,
    startDate: '2026-12-21',   // YYYY-MM-DD
    endDate: '2026-12-19',
    purpose: 'Uji validasi tanggal lewat API',
  }),
}).then(async (r) => console.log(r.status, await r.json()));
```

### 9.2 Reuse a token with curl (C4)
```cmd
curl -i http://localhost:5173/api/auth/me -H "Cookie: ACCESS_TOKEN=PASTE_TOKEN_HERE"
```

### 9.3 Request without CSRF header (C5)
```js
fetch('/api/user/loans', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ assetId: 1, startDate: '2026-12-21', endDate: '2026-12-22', purpose: 'Uji tanpa token CSRF' }),
}).then(async (r) => console.log(r.status, await r.json()));
```

### 9.4 Extra fields (C6)
Same as 9.1 but add `borrowerId: 3, status: 'APPROVED'` inside `JSON.stringify({...})`.

### 9.5 Database access (MySQL in Docker)
```cmd
docker compose exec mysql mysql -uasset_loan -p asset_loan
```
Enter `DB_PASSWORD` from `.env`, then for example:

```sql
-- C7: password hashes
SELECT id, username, role, LEFT(password_hash, 7) AS hash_prefix FROM users;

-- G10: make an approved loan overdue (replace 1 with the loan id)
UPDATE loans
SET start_date = CURDATE() - INTERVAL 5 DAY,
    end_date   = CURDATE() - INTERVAL 2 DAY
WHERE id = 1 AND status = 'APPROVED';

-- Inspect loans
SELECT id, asset_id, borrower_id, start_date, end_date, status, admin_note FROM loans;
```

---

## 10. Reset to a clean state

**MySQL in Docker** (deletes all data):
```cmd
docker compose down -v
docker compose up -d mysql
```
Then restart the backend: Flyway recreates the tables + sample assets and the seeder recreates the 3 accounts.

**Local MySQL:**
```sql
DROP DATABASE asset_loan;
CREATE DATABASE asset_loan CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Then restart the backend.

**Brute-force lock only:** restarting the backend clears it (kept in memory).

---

## 11. Notes & results

| Date tested | Tester | Browser | Pass | Fail |
|---|---|---|---|---|
| | | | | |

**Known limitations (by design):**
- No registration / user management UI — accounts are seeded (not required by the brief).
- Login lock counter is in memory: it resets when the backend restarts and isn't shared across multiple backend instances.
- "Today" follows `APP_TIMEZONE` (default `Asia/Jakarta`); the browser date picker uses the PC's local date.
- Over plain `http://` in Safari, secure cookies may be refused → set `COOKIE_SECURE=false` locally.

**Issues found:**

| ID | Description | Severity | Status |
|---|---|---|---|
| | | | |
