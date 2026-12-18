# 🛡️ JobSifarish-Admin — Dedicated Governance & Moderation Microservice

> **Architecture:** Standalone Spring Boot 3.3.4 (Java 21) Microservice  
> **Default Port:** 8080 (`SERVER_PORT`)  
> **Database:** PostgreSQL shared with the user app (production: on the server only; development: a local `jobsifarish_dev`)  
> **API Gateway:** Nginx Reverse Proxy routing `/api/admin/**` -> Port 8080

---

## 📌 Overview
JobSifarish-Admin is the dedicated administrative, governance, trust & safety, and financial operations engine for the **JobSifarish** platform. Separated from the public-facing candidate/recruiter monolith, it ensures:
1. **Zero Attack Surface on Public Gateway**: /api/admin/** routes are isolated from public traffic and can be locked down behind IP whitelists or VPNs.
2. **Independent Deployments**: Admin fixes and reporting features can be released without restarting or risking candidate/mentor live sessions.
3. **Dedicated Performance**: Heavy analytical queries and report generations run on their own JVM without impacting user-facing latency.

---

## 🚀 Port & Routing Configuration (Serial Port Plan)
- **Admin Microservice (`JobSifarish-Admin`):** Runs on Port `8080` (configurable via `SERVER_PORT`)
- **Core User Application (`JobSifarish` REST + WebSocket `/jobsifarish/ws`):** Runs on Port `8081` (configurable via `SERVER_PORT`)
- **Future Extracted Services:** `8082` (Job), `8083` (Message + WS), `8084` (Payment)
- **Swagger / OpenAPI Documentation:** http://localhost:8080/swagger-ui.html

---

## 🛠️ Build & Run Commands

### 1. Build Executable JAR
```bash
mvn clean package -DskipTests
```
*Produces `target/jobsifarish-admin.jar`.*

### 2. Run Locally
```bash
java -jar target/jobsifarish-admin.jar
```

### 3. Local development database
Development and tests never use the production database: outside the `prod` profile the service refuses to start
against a database that is not on this computer (`LocalDatabaseGuard`). Tests use in-memory H2.

1. Create `jobsifarish_dev` in your local PostgreSQL and start the **user app (JobSifarish) first**: it creates the
   shared tables. See its README.
2. Copy `.env.example` to `.env` (never committed) and set `DB_PASSWORD` to your local postgres password.
3. Start this service: Flyway adds the admin tables, Hibernate checks the rest (`ADMIN_DDL_AUTO=validate`).
4. Create your first admin account with the SQL under "First administrator" below.

On the server, `/etc/jobsifarish-admin.env` must set `SPRING_PROFILES_ACTIVE=prod,postgres` and
`SPRING_DATASOURCE_URL` (localhost on the server), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`:
there are no production defaults in the code.

---

## 🌐 Nginx Traffic Routing (API Gateway Integration)
To route traffic on your production Linux server, configure `/etc/nginx/sites-available/jobsifarish`:

```nginx
# Route all admin requests to the dedicated Admin Microservice (Port 8080)
location /api/admin/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
}
```

---

## 📚 Core Admin Subsystems
- **User Governance:** /api/admin/platform-users/**
- **Mentor Verification:** /api/admin/mentor/verifications/**
- **Financials & Escrow:** /api/admin/payment/**
- **Disputes & Reports:** /api/admin/reports/**

---

## 🔐 Security model (v2)
- Only `POST /api/admin/auth/login` and `POST /api/admin/auth/refresh` are public. Everything else needs an **admin-scoped** JWT
  (tokens issued by the user application are rejected by both independent signing keys and audience/scope claims).
- Roles: **ADMIN** = everything. **MODERATOR** = users (view/block regular users), mentor verification (approve/reject),
  reports, job reports, jobs, sessions (view), dispute queue, dashboard without money figures.
  Payments, refunds, payouts, commission, session cancel/complete, role edits, delete/restore, staff creation,
  private-message audit and the audit log are **ADMIN only**.
- Login lockout: 5 wrong passwords → account locked for 15 minutes. Rate limits are per real client IP
  (forwarding headers are trusted only from `ADMIN_TRUSTED_PROXIES`, default: nginx on localhost).
- Every admin action is written to `admin_audit_log` (`GET /api/admin/audit-logs`).

### First administrator (DB script)
Staff accounts can only be created by a logged-in ADMIN (`POST /api/admin/auth/signup`). Seed the first one directly:
```sql
-- password hash: BCrypt (cost 10+), e.g. generate with `htpasswd -bnBC 12 "" 'YourStrongPassword' | tr -d ':\n'`
INSERT INTO userdo (email_address, full_name, password, user_role, is_email_verified, is_user_blocked,
                    is_deleted, available_for_session, mentor_verified, user_status, over_all_rating, otp)
VALUES ('admin@yourdomain.com', 'Platform Admin', '$2a$12$REPLACE_WITH_BCRYPT_HASH', 'ADMIN', true, false,
        false, false, false, 'OFFLINE', 0, 0);
```
Use a **lower-case** email (login normalises to lower case). Check the column list against your `userdo` table before running.

## ⚙️ Server environment variables (new)
| Variable | Purpose | Default |
|---|---|---|
| `SERVER_PORT` | HTTP listen port for Admin microservice | `8080` |
| `ADMIN_JWT_SECRET` | Required HS512 signing secret (>= 64 bytes; generate via `openssl rand -hex 64`) | dev-only fallback (dev profile) |
| `ADMIN_CORS_ALLOWED_ORIGINS` | Admin web panel origin(s), comma separated | localhost dev ports |
| `ADMIN_TRUSTED_PROXIES` | Reverse proxies allowed to set `X-Real-IP` / `X-Forwarded-For` | `127.0.0.1,::1` |
| `SWAGGER_ENABLED` | Set `false` in production | `true` |
| `ADMIN_DDL_AUTO` | Hibernate schema mode (`validate` recommended; `none` to skip the check) | `validate` |

### Layered Systemd Environment Setup (Recommended)
Common infrastructure (`SPRING_PROFILES_ACTIVE`, PostgreSQL, Redis, SMTP, AWS S3) lives once in `/etc/jobsifarish-shared.env`, while service-specific values (`SERVER_PORT`, `ADMIN_JWT_SECRET`, CORS, Swagger, Cashfree) live in `/etc/jobsifarish-admin.env`:

```ini
# /etc/systemd/system/jobsifarish-admin.service
[Service]
EnvironmentFile=/etc/jobsifarish-shared.env
EnvironmentFile=/etc/jobsifarish-admin.env
ExecStart=/usr/bin/java -jar /var/www/jobsifarish/admin/jobsifarish-admin.jar
```
Schema changes owned by this service are applied by Flyway from `src/main/resources/db/migration`
(history table `admin_flyway_schema_history`). Hibernate no longer alters the shared database.

## 💸 Money flow
1. Learner pays (user app) → `HELD_IN_ESCROW`.
2. Session completed → `PAYOUT_HOLD` with `expectedPayoutDate = completion + escrow hold hours` (72 by default; admins change it with `PUT /api/admin/payment/settings`, no deploy needed).
3. `GET /api/admin/payment/payouts/eligible` lists payouts whose hold ended. Nothing is paid automatically.
4. `GET /api/admin/payment/payouts/{id}/verify` checks the live Cashfree payment (paid, amount, no refunds).
5. Admin transfers the money, then `POST /api/admin/payment/payouts/{id}/disburse` with the real UTR / UPI reference.
6. Refunds (`/transactions/{id}/refund`, dispute `REFUND_TO_LEARNER`, admin session cancel, account suspension) are
   issued through Cashfree → `REFUND_PENDING` → `REFUNDED` when Cashfree confirms (reconciled every 10 minutes).

## 🔁 API changes for the admin frontend
| Old | New |
|---|---|
| `POST /api/admin/payment/list` (raw JSON) | `GET /api/admin/payment/transactions?escrowStatus=&disputeStatus=&query=&pageNo=&noOfRecords=` |
| `POST /api/admin/payment/save`, `/update/status` | **Removed** (payments only come from the gateway) |
| `POST /api/admin/payment/payouts/process-eligible` | **Removed** → `GET /payouts/eligible` + `GET /payouts/{id}/verify` + `POST /payouts/{id}/disburse` (body: `payoutReference`, `payoutMethod`, `remarks`) |
| `POST /disputes/{id}/resolve` | Same path; `adminNotes` now required; returns the payment item |
| — | `POST /api/admin/payment/transactions/{id}/refund` (body: `reason`) |
| `POST /api/admin/messages/list` (raw JSON) | `GET /api/admin/messages?conversationId=` or `?userA=&userB=`, plus required `reason` |
| `GET/PATCH /api/admin/mentor/verifications/{identifier}` | `{requestId}` only (the id returned by the list); `GET /by-user/{userIdOrEmail}`; `POST /{requestId}/revoke` |
| `PATCH /api/admin/sessions/{id}/status` | Only `CANCELLED` / `COMPLETED`; `remarks` required |
| `PATCH /api/admin/jobs/{id}/status` | Statuses `ACTIVE, CLOSED, ARCHIVED, DELETED`; `remarks` required |
| `PATCH /api/admin/platform-users/{id}/status` | `remarks` required; delete/restore flags ADMIN only |
| `DELETE /api/admin/platform-users/{id}` | `remarks` query param required |
| `PATCH /api/admin/platform-users/{id}/restore` | Body `{ "remarks": "..." }` |
| `POST /api/admin/auth/signup` | Requires ADMIN token; `role` (ADMIN/MODERATOR) required; strong password |
| — | `POST /api/admin/auth/refresh`, `POST /api/admin/auth/logout` |
| — | `GET /api/admin/disputes?type=&status=`, `GET /api/admin/disputes/counts` |
| — | `GET /api/admin/job-reports`, `GET /api/admin/job-reports/{id}`, `PATCH /api/admin/job-reports/{id}/decision` |
| — | `GET /api/admin/audit-logs` |
| Unknown filter values silently returned everything | Now `400 Bad Request` |
| `GET /disputes/counts` → `{ "USER_REPORT": n, ... }` | `{ "userReports": n, "jobReports": n, "sessionPayments": n, "total": n }` |
| Dashboard `openDisputesByType` (map) | `openDisputes` (same object as `/disputes/counts`) |
| Search text `%` / `_` acted as wildcards | Matched literally |

## 🧱 Code conventions
- **Responses:** every endpoint returns `ApiResponse<SomeDTO>` (or `ApiResponse<List<SomeDTO>>` plus a `page` block).
  No `Map`, `JSONObject` or entity is ever serialised. Services return DTOs / `Page<DTO>`; only controllers
  wrap them with `ApiResponse.success(...)` / `ApiResponse.page(...)`.
- **Queries:** services never build predicates. Search filters are parsed into a criteria record
  (`specification/criteria/*Criteria`), and the matching `specification/*Specifications` class turns it into a
  JPA `Specification`. Fixed queries stay as `@Query` methods on the DAO.
- **Aggregates:** `@Query` aggregates return typed projections (`IdCount`, `PaymentStatusTotals`, `RefundTotals`,
  `CountAndAmount`), never `Object[]`.
- **Paging:** `Paging.of(pageNo, noOfRecords, defaultSize, sort)`; `pageNo` is 1-based, page size is capped at 100.
