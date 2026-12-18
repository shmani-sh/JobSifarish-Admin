# JobSifarish Admin – Remaining Work & Future Roadmap

_Last updated: 18 Dec 2026 (first version 28 Nov 2026)_

## Urgency levels

| Level | Meaning |
|---|---|
| **P0 – Blocker** | Must be done before the admin panel handles real money or real users. |
| **P1 – Soon** | Do within the first few weeks after go-live. It closes a real risk or a daily pain. |
| **P2 – Planned** | Worth building once the platform has steady traffic. |
| **P3 – Nice to have** | Only when there is time or a clear business need. |

Effort: **S** = up to 1 day, **M** = 2–5 days, **L** = 1–3 weeks.

Status: ✅ **Done** · 🟡 **Partly done / to confirm** · ⬜ **Open**

**Where we are (18 Dec 2026):** Cashfree is the only payment gateway (sandbox for now). The admin panel handles
Cashfree payout checks, refunds and refund status; payouts are released by hand with a bank UTR / UPI reference,
and mentor bank/UPI accounts are not checked at all: the mentor is responsible for them, is e-mailed when one is added, and it becomes active after 24 hours unless someone objects (staff can reject or confirm early). What still blocks real money is mostly
checking and configuration on the server (A1, A2, A5, A7) and the admin frontend (A6).

---

## Part A – Left to do in the admin section (finishing the current scope)

### P0 – Before go-live

| # | Task | Why | Effort | Status |
|---|---|---|---|---|
| A1 | **Run the app against the production Postgres database** with `ADMIN_DDL_AUTO=validate`, and the Flyway migrations (`V1`–`V7`). Fix any mismatches it reports. | All automated tests run on H2 (in-memory). The real schema is written by the user app. | S–M | 🟡 The admin service already runs on the server database; confirm it starts with `validate` and that `admin_flyway_schema_history` shows V1–V7 applied. |
| A2 | **Cashfree sandbox run-through:** refund (pending → processed / failed), the 10-minute reconciliation, `GET /payouts/{id}/verify`, and `POST /payouts/{id}/disburse` with a UTR. | Gateway calls are only mocked in the tests. A wrong field name here means money states that don't match Cashfree. | S | ⬜ |
| A3 | **Move the JWT signing key out of `JwtUtils`** into an env variable (`ADMIN_JWT_SECRET`), different from the user app's key. | A hard-coded key lets anyone with repo access mint an admin token. | S | ✅ `jwt.secret=${ADMIN_JWT_SECRET}`; keys shorter than 64 bytes are refused. |
| A4 | **Check the user backend** for anything that still auto-pays mentors or overwrites `paymentReceivingStatus`, and confirm it understands `REFUND_PENDING`, `REFUND_FAILED` and the `job_reportdo.status` values. | Every payout must need admin approval. | S | 🟡 Payouts: done (18 Dec 2026 the user backend has no payout provider and holds every payout for an admin to release). The status-value check is still to do. |
| A5 | **Seed the first ADMIN** with the SQL template in the README, then create staff through `POST /api/admin/auth/signup`. | Public signup is closed, so there is no other way in. | S | 🟡 Confirm the staff accounts that exist on the server. |
| A6 | **Update the admin frontend** to the current API: Cashfree payments, payout accounts (24-hour rule), settings screen (incl. escrow hold hours), staff roles; `payoutMethod` is only `BANK_TRANSFER` or `UPI`. | Several endpoints and response shapes changed, so the current frontend will break on them. | M | ⬜ Frontend work; see `docs/FRONTEND_API_GUIDE.md`. |
| A7 | **Production configuration:** `SWAGGER_ENABLED=false`, `ADMIN_CORS_ALLOWED_ORIGINS`, `ADMIN_TRUSTED_PROXIES` (must match nginx), Redis reachable from the app, `CASHFREE_APP_ID` / `CASHFREE_SECRET_KEY` / `CASHFREE_ENVIRONMENT`. | Without Redis, rate limits and login lockout fall back to per-instance memory. A wrong proxy list means wrong client IPs in the audit log and rate limiter. | S | 🟡 Confirm in `/etc/jobsifarish-admin.env`; switch Cashfree to production keys at go-live. |

### P1 – Soon after go-live

| # | Task | Why | Effort | Status |
|---|---|---|---|---|
| A8 | **2FA (TOTP) for ADMIN accounts.** Needs an enrolment screen in the frontend. | ADMIN accounts approve payouts and refunds. A stolen password is enough today. | M | ⬜ |
| A9 | **Gateway webhooks in admin** (refund status, payment captured, disputes/chargebacks) with signature verification. | Removes the up-to-10-minute polling delay, and catches chargebacks raised at the bank or the gateway, which the admin panel cannot see today. | M | ⬜ |
| A10 | **Staff management screen:** list staff, change role, deactivate staff, force logout (revoke all refresh tokens). | Staff could only be created. | M | ✅ `/api/admin/staff`: list, view, change role, block/delete; role and status changes revoke the staff member's tokens. |
| A11 | **Admin password change and reset flow.** | Without it the only way is a manual DB update. | S–M | 🟡 Change own password done (`POST /api/admin/auth/change-password`). A "forgot password" reset is still open. |
| A12 | **Admin reply inside report / dispute threads**, notifying both parties. | Admins can read report discussions but cannot reply. | M | 🟡 Contact Us replies done (`POST /api/admin/contact-us/{id}/reply`). Replies in report/dispute threads still open. |
| A13 | **Tests on real PostgreSQL (Testcontainers)** for the specifications, projections and Flyway migrations. Add unit tests for job moderation, the dispute queue merge and account moderation. | H2 accepts some SQL that Postgres rejects, and the reverse. | M | ⬜ |
| A14 | **Remove the last user-app leftovers:** `NotificationPreferenceService` and its DTOs, `MessageDAO.getUserListFromAdvFilter`, the raw `Object[]` queries in `NotificationDAO`, and `UserFriendDAO` if unused. | Dead code that still compiles against the shared tables and confuses readers. | S | ⬜ Still present. |

### P2 – Planned

| # | Task | Why | Effort | Status |
|---|---|---|---|---|
| A15 | **Partial refunds** (add an `amount` to `RefundRequestDTO`; Cashfree supports it). | For example, refunding half when a session is cut short. Only full refunds are possible from admin today. | S–M | ⬜ |
| A16 | **Automated mentor payouts through a payout provider**, confirmed by webhook, keeping the admin approval step. | Removes manual bank transfers and UTR typing, and the mistakes that come with them. | L | ⬜ No provider chosen yet. |
| A17 | **Two-person approval (maker–checker)** for payouts and refunds above a set amount. | One compromised or careless ADMIN cannot move large sums alone. | M | ⬜ |
| A18 | **CSV export** for payments, payouts and the audit log. | For accounting, tax filing and reconciliation. | S–M | 🟡 Payments and payouts done (`/api/admin/payment/export/transactions.csv`, `payouts.csv`, audited). Users done (`/api/admin/analytics/users/export.csv`, ADMIN only, audited). Audit log export still open. |
| A19 | **Daily settlement reconciliation:** compare Cashfree settlements with DB records and flag differences. | Catches money that is in one system but not the other. | M | ⬜ |
| A20 | **Shared entity module** used by both the user app and the admin app. | The two apps keep separate copies of the same entities, which drift apart over time. That drift is how the `SkillSetDO` startup bug happened. | L | ⬜ |

---

## Part B – Future features (new capabilities)

| # | Feature | What it gives | Urgency | Effort | Status |
|---|---|---|---|---|---|
| B1 | **Monitoring and alerts** (Micrometer + Prometheus/Grafana or similar): refund failures, gateway errors, scheduler health, 5xx rate. | You learn about failed refunds before the learner complains. | **P1** | M | ⬜ (only a few email alerts exist: dispute escalation and payout-account changes) |
| B2 | **Mentor bank / KYC verification** before the first payout. Confirm tax requirements (TDS/GST) with your accountant. | Stops payouts going to wrong or fraudulent accounts. | – | M | **Not planned (decided 18 Dec 2026):** no bank check; the mentor is responsible for correct details. Instead every new account is e-mailed to the mentor and becomes active after 24 hours unless someone objects; staff can reject or confirm early (`/api/admin/payment/payout-accounts`). Tax requirements (TDS/GST) still to confirm with the accountant. |
| B3 | **Dispute SLA and assignment:** age of each open item, "assigned to" staff member, escalation after X days. | Keeps the queue under control as volume grows. | P2 | M | 🟡 Escalation after X days done (`DisputeEscalationScheduler`, `app.dispute.escalate-after-days`); queue counts done. Assignment still open. |
| B4 | **Internal case notes** on users, sessions and payments (visible only to staff). | Staff stop losing context between shifts. | P2 | S–M | ⬜ |
| B5 | **Fine-grained roles.** | Least privilege, so not every finance person needs full ADMIN. | P2 | M | ✅ ADMIN, FINANCE, OPERATIONS, SUPPORT and COMPLIANCE. |
| B6 | **Trend analytics:** daily or weekly charts of revenue, signups, sessions, disputes and refund rate (the dashboard shows current totals). | Lets you see growth and problem trends, not just today's numbers. | P2 | M | 🟡 Done 18 Dec 2026: revenue (totals by period, charts per hour/day/week/month/year, mentor-wise and learner-wise), sign-up charts, active / inactive / never-returned users, time on site (platform, ranking, per user), and a platform overview of any date-time range (`/api/admin/analytics/...`). Time on site needs the website ping. Session and dispute charts over time still open (overview has their counts). |
| B7 | **Batch payout runs** (for example weekly), with a summary to approve in one go. | Fewer clicks once session volume grows. | P2 | M | ⬜ |
| B8 | **Invoices and receipts:** learner payment receipts, commission invoices for mentors. | Trust and tax compliance. | P2 | M | ⬜ |
| B9 | **Tamper-evident audit log** (hash chain or an append-only DB role) and a retention policy. | Proves the audit trail was not edited, which is useful in disputes and audits. | P2 | M | ⬜ (the audit log itself exists: `/api/admin/audit-logs`) |
| B10 | **User data requests:** export or erase a user's data on request. Check your obligations under India's DPDP Act with legal. | Privacy compliance. | P2 | M | ⬜ |
| B11 | **Session quality signals:** no-show detection, sessions the mentor never joined. | Finds bad mentors before learners raise disputes. | P2 | M–L | 🟡 The user backend records joins and handles mentor no-shows (refund, penalty, strike); strikes are visible per user in admin. A quality report screen is still open. |
| B12 | **Job posting auto-moderation:** spam keywords, duplicate postings, suspicious recruiters. | Less manual job review. | P3 | M | ⬜ |
| B13 | **Broadcast announcements** to all users, mentors only or learners only. | Product updates and policy notices. | P3 | S–M | ⬜ |
| B14 | **Configurable platform settings screen.** | Removes the need to redeploy to change business rules. | P3 | M | 🟡 Done for payment policy (`GET/PUT /api/admin/payment/settings`: commission, gateway fee %, escrow hold hours, cancellation grace, reschedule, unpaid-session and strike limits; per-mentor commission). Report types and commission tiers by mentor level still open. |
| B15 | **Fraud signals:** many accounts from one device or card, repeated refunds, rapid booking and cancellation. | Early warning for abuse. | P3 | L | ⬜ |

---

## Suggested order

1. **Before real money:** A1, A2, A5, A7 (server checks and config), A6 (admin frontend), the rest of A4.
2. **First month after go-live:** A8 (2FA), A9 (webhooks), B1 (alerts), A11 (password reset), A13 (Postgres tests).
3. **Next:** A12, A14, A15, A18, then decide on A16 (automatic payouts).
4. **With growth:** remaining P2 items, then P3.
