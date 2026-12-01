# JobSifarish Admin – Remaining Work & Future Roadmap

_Last updated: 28 Nov 2026_

## Urgency levels

| Level | Meaning |
|---|---|
| **P0 – Blocker** | Must be done before the admin panel handles real money or real users. |
| **P1 – Soon** | Do within the first few weeks after go-live. It closes a real risk or a daily pain. |
| **P2 – Planned** | Worth building once the platform has steady traffic. |
| **P3 – Nice to have** | Only when there is time or a clear business need. |

Effort: **S** = up to 1 day, **M** = 2–5 days, **L** = 1–3 weeks.

**Short answer to "is all of this urgent?"** No. Only the **7 P0 items** block go-live, and most of them are checks and configuration, not new code. P1 items close the remaining security and operations gaps. Everything else depends on growth.

---

## Part A – Left to do in the admin section (finishing the current scope)

### P0 – Before go-live

| # | Task | Why | Effort |
|---|---|---|---|
| A1 | **Run the app against a copy of the production Postgres database** with `ADMIN_DDL_AUTO=validate`, and run the Flyway `V1__…` migration there. Fix any mismatches it reports (for example `skill_setdo.job_do_job_id`). | All automated tests run on H2 (in-memory). The real schema, written by the user app, has never been checked against these entities and queries. | S–M |
| A2 | **Razorpay test-mode run-through:** refund (pending → processed / failed), the 10-minute reconciliation, `GET /payouts/{id}/verify`, and `POST /payouts/{id}/disburse` with a UTR. | Gateway calls are only mocked in the tests. A wrong field name here means money states that don't match Razorpay. | S |
| A3 | **Move the JWT signing key out of `JwtUtils`** into an env variable (for example `ADMIN_JWT_SECRET`), and preferably use a different key from the user app. | The key is hard-coded in the source, so anyone with repo access can mint an admin token. The env file does not control it today. | S |
| A4 | **Check the user monolith** for anything that still auto-pays mentors or overwrites `paymentReceivingStatus`, and confirm it understands `REFUND_PENDING`, `REFUND_FAILED` and the `job_reportdo.status` values. | The admin auto-payout job was removed so that every payout needs admin approval. If the monolith still has its own version, that approval is bypassed. | S |
| A5 | **Seed the first ADMIN** with the SQL template in the README, then create moderators through `POST /api/admin/auth/signup`. | Public signup is closed, so there is no other way in. | S |
| A6 | **Update the admin frontend** to the new API (see the "API changes" table in the README). | Several endpoints and response shapes changed, so the current frontend will break on them. | M |
| A7 | **Production configuration:** `SWAGGER_ENABLED=false`, `ADMIN_CORS_ALLOWED_ORIGINS`, `ADMIN_TRUSTED_PROXIES` (must match nginx), and Redis reachable from the app. | Without Redis, rate limits and login lockout fall back to per-instance memory. A wrong proxy list means wrong client IPs in the audit log and rate limiter. | S |

### P1 – Soon after go-live

| # | Task | Why | Effort |
|---|---|---|---|
| A8 | **2FA (TOTP) for ADMIN accounts.** Needs an enrolment screen in the frontend. | ADMIN accounts approve payouts and refunds. A stolen password is enough today. | M |
| A9 | **Razorpay webhooks** (`refund.processed`, `refund.failed`, `payment.captured`, `payment.dispute.*`) with signature verification. | Removes the up-to-10-minute polling delay, and catches chargebacks raised at the bank or Razorpay, which the admin panel cannot see today. | M |
| A10 | **Staff management screen:** list staff, change role, deactivate staff, force logout (revoke all refresh tokens). | Today staff can only be created. ADMIN accounts are hidden from the user directory, so there is no screen to manage them. | M |
| A11 | **Admin password change and reset flow.** | There is no endpoint for this. The only way today is a manual DB update. | S–M |
| A12 | **Admin reply inside report / dispute threads**, notifying both parties. | Admins can read report discussions but cannot reply. Every clarification happens outside the platform. | M |
| A13 | **Tests on real PostgreSQL (Testcontainers)** for the specifications, projections and Flyway migration. Add unit tests for job moderation, the dispute queue merge and account moderation. | H2 accepts some SQL that Postgres rejects, and the reverse. These three services have no dedicated unit tests yet. | M |
| A14 | **Remove the last user-app leftovers:** `NotificationPreferenceService` and its DTOs, `MessageDAO.getUserListFromAdvFilter`, the raw `Object[]` queries in `NotificationDAO`, and `UserFriendDAO` if unused. | Dead code that still compiles against the shared tables and confuses readers. | S |

### P2 – Planned

| # | Task | Why | Effort |
|---|---|---|---|
| A15 | **Partial refunds** (add an `amount` to `RefundRequestDTO`; Razorpay supports it). | For example, refunding half when a session is cut short. Only full refunds are possible today. | S–M |
| A16 | **Automated mentor payouts through RazorpayX Payouts**, confirmed by webhook, keeping the admin approval step. | Removes manual bank transfers and UTR typing, and the mistakes that come with them. | L |
| A17 | **Two-person approval (maker–checker)** for payouts and refunds above a set amount. | One compromised or careless ADMIN cannot move large sums alone. | M |
| A18 | **CSV export** for payments, payouts and the audit log. | For accounting, tax filing and reconciliation. | S–M |
| A19 | **Daily settlement reconciliation:** compare Razorpay settlements with DB records and flag differences. | Catches money that is in one system but not the other. | M |
| A20 | **Shared entity module** used by both the user app and the admin app. | The two apps keep separate copies of the same entities, which drift apart over time. That drift is how the `SkillSetDO` startup bug happened. | L |

---

## Part B – Future features (new capabilities)

| # | Feature | What it gives | Urgency | Effort |
|---|---|---|---|---|
| B1 | **Monitoring and alerts** (Micrometer + Prometheus/Grafana or similar): refund failures, gateway errors, scheduler health, 5xx rate. | You learn about failed refunds before the learner complains. | **P1** | M |
| B2 | **Mentor bank / KYC verification** (PAN, bank account check through RazorpayX) before the first payout. Confirm tax requirements (TDS/GST) with your accountant. | Stops payouts going to wrong or fraudulent accounts. Becomes a blocker once A16 automates payouts. | P1 if A16, else P2 | M |
| B3 | **Dispute SLA and assignment:** age of each open item, "assigned to" moderator, escalation after X days. | Keeps the queue under control as volume grows. | P2 | M |
| B4 | **Internal case notes** on users, sessions and payments (visible only to staff). | Moderators stop losing context between shifts. | P2 | S–M |
| B5 | **Fine-grained roles:** separate FINANCE (money only), SUPPORT (read-only) and MODERATOR. | Least privilege, so not every finance person needs full ADMIN. | P2 | M |
| B6 | **Trend analytics:** daily or weekly charts of revenue, signups, sessions, disputes and refund rate (today the dashboard only shows current totals). | Lets you see growth and problem trends, not just today's numbers. | P2 | M |
| B7 | **Batch payout runs** (for example weekly), with a summary to approve in one go. | Fewer clicks once session volume grows. | P2 | M |
| B8 | **Invoices and receipts:** learner payment receipts, commission invoices for mentors. | Trust and tax compliance. | P2 | M |
| B9 | **Tamper-evident audit log** (hash chain or an append-only DB role) and a retention policy. | Proves the audit trail was not edited, which is useful in disputes and audits. | P2 | M |
| B10 | **User data requests:** export or erase a user's data on request. Check your obligations under India's DPDP Act with legal. | Privacy compliance. | P2 | M |
| B11 | **Session quality signals:** no-show detection, sessions the mentor never joined (needs join logs from the user app). | Finds bad mentors before learners raise disputes. | P2 | M–L |
| B12 | **Job posting auto-moderation:** spam keywords, duplicate postings, suspicious recruiters. | Less manual job review. | P3 | M |
| B13 | **Broadcast announcements** to all users, mentors only or learners only. | Product updates and policy notices. | P3 | S–M |
| B14 | **Configurable platform settings screen:** report types, commission tiers by mentor level, hold-period days. | Removes the need to redeploy to change business rules. | P3 | M |
| B15 | **Fraud signals:** many accounts from one device or card, repeated refunds, rapid booking and cancellation. | Early warning for abuse. | P3 | L |

---

## Suggested order

1. **This week:** A1–A7 (go-live blockers).
2. **First month:** A8 (2FA), A9 (webhooks), B1 (alerts), A10–A11 (staff and passwords), A13 (Postgres tests).
3. **Next:** A12, A14, A15, A18, then decide between manual payouts and A16 + B2 (automated payouts with KYC).
4. **With growth:** remaining P2 items, then P3.
