# JobSifarish Admin — Frontend Developer API Integration & Testing Guide

> **Service:** `JobSifarish-Admin` (`v2.1.0`)  
> **Default Base URL (Local):** `http://localhost:8080`  
> **Production Base URL (via Nginx):** `https://<your-domain>` (Nginx proxies `/api/admin/**` → `127.0.0.1:8080`)  
> **Interactive Swagger UI (Dev / When `SWAGGER_ENABLED=true`):**  
> - Swagger UI: `http://localhost:8080/admin/swagger` (redirects to `/swagger-ui/index.html?url=/v3/api-docs/admin`)  
> - OpenAPI JSON Spec: `http://localhost:8080/v3/api-docs/admin`  
> - *Tip:* Swagger UI automatically captures `authorizationToken` from `/api/admin/auth/login` and `/api/admin/auth/refresh` into `localStorage` and attaches it to requests.

---

## Table of Contents

1. [Architecture & Core Conventions](#1-architecture--core-conventions)
   - [Response Envelope & Pagination](#11-response-envelope--pagination)
   - [Identifier Rules (HashID vs Numeric Long vs Email)](#12-identifier-rules-hashid-vs-numeric-long-vs-email)
   - [HTTP Status Codes & Error Format](#13-http-status-codes--error-format)
   - [CORS, Rate Limiting & Account Lockout](#14-cors-rate-limiting--account-lockout)
2. [Authentication & Token Lifecycle](#2-authentication--token-lifecycle)
3. [Role-Based Access Control (RBAC) Matrix](#3-role-based-access-control-rbac-matrix)
4. [Endpoint Reference (All 12 Controllers / 75 Operations)](#4-endpoint-reference)
   - [Module A: Authentication & Self-Profile (`UserController`)](#module-a-authentication--self-profile)
   - [Module B: Dashboard KPIs (`DashboardController`)](#module-b-dashboard-kpis)
   - [Module C: Internal Staff Governance (`StaffController`)](#module-c-internal-staff-governance)
   - [Module D: Platform User Directory, Moderation & Strikes (`UserController`)](#module-d-platform-user-directory-moderation--strikes)
   - [Module E: Mentor Verifications (`MentorVerificationController`)](#module-e-mentor-verifications)
   - [Module F: User Abuse Reports (`ReportController`)](#module-f-user-abuse-reports)
   - [Module G: Jobs, Platform Applications & Job Reports (`JobController`)](#module-g-jobs-platform-applications--job-reports)
   - [Module H: Live Mentorship Sessions (`SessionController`)](#module-h-live-mentorship-sessions)
   - [Module I: Unified Dispute Queue (`DisputeController`)](#module-i-unified-dispute-queue)
   - [Module J: Investigative Chat Audit (`MessageController`)](#module-j-investigative-chat-audit)
   - [Module K: Financials, Escrow, Payouts, KYC, Settings & Wallet Dues (`PaymentController`)](#module-k-financials-escrow-payouts-kyc-settings--wallet-dues)
   - [Module L: Admin Audit Logs (`AuditLogController`)](#module-l-admin-audit-logs)
   - [Module M: Contact Us Support Inquiries (`ContactUsController`)](#module-m-contact-us-support-inquiries)
   - [Module N: Portal Testimonials (`TestimonialController`)](#module-n-portal-testimonials)
5. [End-to-End Frontend Workflows](#5-end-to-end-frontend-workflows)
6. [Frontend Implementation & QA Testing Checklist](#6-frontend-implementation--qa-testing-checklist)

---

## 1. Architecture & Core Conventions

- All REST endpoints are under **`/api/admin/**`**.
- **Stateless Bearer JWT** only (no cookies; `allowCredentials = false`).
- **Timestamps** across all requests/responses are **epoch milliseconds (`Long`)**, except `GET /api/admin/payment/gateway-fees` query params (`YYYY-MM-DD` IST dates).
- **Null fields** are omitted from JSON (`JsonInclude.Include.NON_NULL`). Always guard optional properties cleanly in TypeScript.
- **Currency** is `"INR"` (`Double` amounts rounded to 2 decimal places).

### 1.1 Response Envelope & Pagination

Every API response uses [`ApiResponse<T>`](file:///C:/Users/smrAi/Documents/My%20Own%20Project/JobSifarish-Admin/src/main/java/com/jobSifarish/dto/response/ApiResponse.java):

**Single Object / Action Response:**
```json
{
  "code": 200,
  "status": "SUCCESS",
  "message": "Profile retrieved",
  "data": { ... }
}
```

**Paginated List Response:**
```json
{
  "code": 200,
  "status": "SUCCESS",
  "message": "Users retrieved successfully",
  "data": [ ... ],
  "page": {
    "pageNo": 1,
    "noOfRecords": 10,
    "totalPages": 5,
    "totalRecords": 48
  }
}
```

> **Pagination Rules (`Paging.java`):**
> - `pageNo` is **1-based** (`pageNo >= 1`; `0` returns `400 Bad Request`).
> - `noOfRecords` must be **`1` to `100`** (`> 100` returns `400 Bad Request`).

### 1.2 Identifier Rules (HashID vs Numeric Long vs Email)

Pay close attention to which ID format each endpoint expects:

| Domain | ID Field in List/Detail DTO | What Path Param Accepts |
|---|---|---|
| **Platform Users** (`/platform-users/{userId}`) | `userId` (36-char HashID) & `numericId` | Encrypted HashID, numeric ID, or email |
| **Internal Staff** (`/staff/{staffId}`) | `userId` (36-char HashID) & `numericId` | Encrypted HashID, numeric ID, or email |
| **Mentor Verifications** (`/mentor/verifications/{requestId}`) | `requestId` (HashID) — **NOT `userId`**! | `requestId` (HashID or numeric). Use `/by-user/{userIdOrEmail}` to look up by user! |
| **User Reports** (`/reports/{reportId}`) | `reportId` (HashID) | HashID or numeric |
| **Jobs, Applications & Job Reports** (`/jobs/{jobId}`, `/job-reports/{reportId}`) | `jobId` / `applyId` / `jobReportId` (HashID) | HashID or numeric |
| **Live Sessions** (`/sessions/{sessionId}`) | `sessionId` (HashID) | HashID or numeric |
| **Messages** (`/messages?userA=...&userB=...`) | `conversationId`, `senderId`, `receiverId` | `conversationId` OR `userA` & `userB` (HashID, numeric, or email) |
| **Payments & Payouts** (`/payment/transactions/{paymentId}`, `/payment/payouts/{paymentId}/...`) | `paymentId` (**Numeric `Long`**) | **Strict Numeric `Long` only** (e.g., `1042`) |
| **Payout KYC Accounts** (`/payment/payout-accounts/{accountId}`) | `id` (**Numeric `Long`**) | **Strict Numeric `Long` only** |
| **Mentor Financial Endpoints** (`/payment/mentor/{mentorUserId}/...`) | `mentorUserId` (HashID) | Encrypted HashID, numeric ID, or email |
| **Contact Us Inquiries** (`/contact-us/{id}`) | `inquiryId` (**Numeric `Long`**) | **Strict Numeric `Long` only** |
| **Testimonials** (`/testimonial/{reviewId}`) | `reviewId` (HashID) | HashID or numeric ID |

### 1.3 HTTP Status Codes & Error Format

Errors always return:
```json
{
  "code": 400,
  "status": "ERROR",
  "message": "Human-readable explanation"
}
```

| HTTP Code | Meaning | Frontend Handling |
|---|---|---|
| `200` | Success | Parse `data` (and `page` if list). |
| `201` | Created (`POST /auth/signup`) | Parse `data`. |
| `400` | Validation error, invalid enum/filter, bad param (`pageNo < 1`), missing remarks | Show `message` inline / toast. |
| `401` | Missing/malformed/expired JWT, token version invalidated (password changed/logged out/role changed/blocked), or invalid login/refresh | Attempt **one** `/auth/refresh`; if that fails with `401`, clear local auth state & redirect to `/login`. |
| `403` | Authenticated staff lacks role permission (e.g. `SUPPORT` calling `PATCH` moderation or `/payment/**`) | Show "Access Denied" / hide unauthorized controls per RBAC matrix. |
| `404` | Record not found | Show empty/not-found state. |
| `405` | Wrong HTTP method | Check route/method (`PATCH` vs `POST` vs `PUT`). |
| `409` | State transition conflict (e.g., deciding already-closed report, duplicate UTR/payout reference, duplicate email/phone) or optimistic/pessimistic lock | Show `message` toast and refresh current record state. |
| `429` | IP rate limit exceeded OR account locked (5 failed logins → 15 min lock) | Read `Retry-After` header (if rate limit) and display `message` countdown. |
| `500` | Unexpected server error | Display `"Something went wrong. Reference: <8-char-ref>"` for bug reports. |
| `503` | Payment gateway (Cashfree) not configured or unreachable during live check/refund, or the payment came from a gateway that is not enabled | Inform finance operator to retry or verify gateway config. |

### 1.4 CORS, Rate Limiting & Account Lockout

- **Allowed Dev Origins (default):** `http://localhost:3000`, `http://localhost:4200`, `http://localhost:5173` (overridden in prod via `ADMIN_CORS_ALLOWED_ORIGINS`).
- **Allowed Headers:** `Authorization`, `Content-Type`, `Accept`, `X-Requested-With`.
- **Exposed Response Headers:** `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `Retry-After`.
- **Rate Limits (per client IP, per minute):**
  - `AUTH` (`/api/admin/auth/**`): **10 requests / minute**
  - `GENERAL` (all other `/api/admin/**`): **300 requests / minute**
- **Brute-Force Lockout:** 5 failed `POST /api/admin/auth/login` attempts on the same email lock that account for **15 minutes** (`429 Too Many Requests`).

---

## 2. Authentication & Token Lifecycle

1. **Public Endpoints (no `Authorization` header):** Only `POST /api/admin/auth/login` and `POST /api/admin/auth/refresh`.
2. **Access Token (`authorizationToken`):**
   - Signed HS512 JWT scoped exclusively to `aud = "jobsifarish-admin"`, `scope = "admin"`.
   - **Validity:** **30 minutes**.
   - Must be sent on every protected request:
     ```http
     Authorization: Bearer <authorizationToken>
     ```
3. **Refresh Token (`refreshToken`):**
   - **Validity:** **7 days**.
   - **Strict Rotation:** Calling `POST /api/admin/auth/refresh` **replaces** the old refresh token with a new one. Always save both `authorizationToken` and `refreshToken` from the refresh response. Reusing an old refresh token returns `401`.
   - In Axios/Fetch interceptors, **queue concurrent `401` retries behind a single in-flight refresh promise** so two parallel requests don't race on token rotation!
4. **Immediate Session Invalidation (`tokenVersion`):**
   - Calling `POST /auth/logout`, `POST /auth/change-password`, or an `ADMIN` blocking/deleting/changing the role of a staff member increments `tokenVersion` and deletes refresh tokens — active access tokens fail immediately with `401`.

---

## 3. Role-Based Access Control (RBAC) Matrix

Internal staff live in `public.admin_user_model` and have **one of 5 roles**:

| Role | Description | Primary Modules |
|---|---|---|
| `ADMIN` | System Administrator | Full access to everything (Users, Staff, Money, Audit Log, Settings, Messages, Sessions, Moderation) |
| `FINANCE` | Finance Manager | Payments, Escrow, Payout Verification & Disbursement, Refunds, Payment Disputes, Commission, Policy Settings, Bank KYC Review, Mentor Wallet Dues, Dashboard money KPIs |
| `OPERATIONS` | Operations Manager | Moderate (block/unblock) platform users, approve/reject mentor verifications, decide user & job reports, moderate jobs, read sessions & disputes |
| `COMPLIANCE` | Compliance & Safety Officer | Everything `OPERATIONS` has **PLUS** audited investigative reading of private chat messages (`GET /api/admin/messages`) |
| `SUPPORT` | Customer Support | Read-only inspection of Dashboard (non-money KPIs), User Directory & Strikes, Mentor Verifications, Reports, Jobs & Applicants, Sessions, Unified Dispute Queue |

### Complete UI Permission Matrix

| Feature / Action | `ADMIN` | `FINANCE` | `OPERATIONS` | `COMPLIANCE` | `SUPPORT` |
|---|:---:|:---:|:---:|:---:|:---:|
| Login, Refresh, Logout, Self-Profile, Change Password | ✅ | ✅ | ✅ | ✅ | ✅ |
| Dashboard KPIs (Non-Financial) | ✅ | ✅ | ✅ | ✅ | ✅ |
| Dashboard KPIs (Financial fields) | ✅ | ✅ | ❌ *(null)* | ❌ *(null)* | ❌ *(null)* |
| Platform Users: List, 360° Detail, Strikes | ✅ | ❌ | ✅ | ✅ | ✅ |
| Platform Users: Block / Unblock (`isBlocked`) | ✅ | ❌ | ✅ | ✅ | ❌ |
| Platform Users: Soft Delete, Restore, Edit Profile/Role, Clear Cooldown | ✅ | ❌ | ❌ | ❌ | ❌ |
| Staff Governance: Create (`signup`), List, Detail, Block/Delete/Role Change | ✅ | ❌ | ❌ | ❌ | ❌ |
| Mentor Verifications: List, Get, Lookup by User | ✅ | ❌ | ✅ | ✅ | ✅ |
| Mentor Verifications: Approve / Reject | ✅ | ❌ | ✅ | ✅ | ❌ |
| Mentor Verifications: Revoke Approved Mentor | ✅ | ❌ | ❌ | ❌ | ❌ |
| User Reports & Job Reports: List, Detail | ✅ | ❌ | ✅ | ✅ | ✅ |
| User Reports & Job Reports: Decide | ✅ | ❌ | ✅ | ✅ | ❌ |
| Jobs: List, Detail, Applicants, Platform Applications | ✅ | ❌ | ✅ | ✅ | ✅ |
| Jobs: Update Status (`ACTIVE`/`CLOSED`/`ARCHIVED`/`DELETED`) | ✅ | ❌ | ✅ | ✅ | ❌ |
| Live Sessions: List, Detail | ✅ | ❌ | ✅ | ✅ | ✅ |
| Live Sessions: Cancel (w/ Refund) or Mark Completed | ✅ | ❌ | ❌ | ❌ | ❌ |
| Unified Dispute Queue & Counts (`GET /disputes`, `/counts`) | ✅ | ❌ | ✅ | ✅ | ✅ |
| Investigative Chat Messages (`GET /messages`) | ✅ | ❌ | ❌ | ✅ | ❌ |
| Contact Us Inquiries: List, Detail (`GET /contact-us/**`) | ✅ | ❌ | ✅ | ✅ | ✅ |
| Contact Us Inquiries: Reply (`POST /contact-us/{id}/reply`) | ✅ | ❌ | ✅ | ✅ | ✅ |
| Testimonials: List, Detail (`GET /testimonial/**`) | ✅ | ❌ | ✅ | ✅ | ✅ |
| Testimonials: Hide/Show, Approve/Reject Edit (`PATCH /testimonial/{reviewId}/**`) | ✅ | ❌ | ✅ | ✅ | ❌ |
| Testimonials: Delete (`DELETE /testimonial/{reviewId}`) | ✅ | ❌ | ❌ | ❌ | ❌ |
| Audit Logs (`GET /audit-logs`) | ✅ | ❌ | ❌ | ❌ | ❌ |
| **All Payment, Payout, Refund, KYC, Commission, Settings & Dues (`/payment/**`)** | ✅ | ✅ | ❌ | ❌ | ❌ |

> **Frontend Routing Rule:** Use `loginResponse.role` (or `GET /api/admin/profile` → `data.role`) to dynamically filter sidebar navigation, dashboard money cards, and action buttons!

---

## 4. Endpoint Reference

---

### Module A: Authentication & Self-Profile

#### 1. Staff Login
- **Endpoint:** `POST /api/admin/auth/login`
- **Access:** Public (`AUTH` rate limit: 10 req/min/IP; 5 wrong passwords → 15 min lock → `429`)
- **Request Body:**
  ```json
  {
    "emailAddress": "jobsifarish@gmail.com",
    "password": "YourStrongPassword@123"
  }
  ```
  - `emailAddress` (`@NotBlank`, `@Email`, trims whitespace, accepts aliases `"email"` / `"username"`)
  - `password` (`@NotBlank`)
- **Response `200 OK` (`LoginResponse`):**
  ```json
  {
    "code": 200,
    "status": "SUCCESS",
    "message": "Login successful",
    "data": {
      "authorizationToken": "eyJhbGciOiJIUzUxMiJ9...",
      "refreshToken": "a1b2c3d4e5f6...",
      "email": "jobsifarish@gmail.com",
      "fullName": "JobSifarish Admin",
      "role": "ADMIN"
    }
  }
  ```
- **Errors:** `401` (wrong credentials / non-staff / blocked / deleted — uniform message), `429` (locked or rate-limited).

#### 2. Refresh Access Token
- **Endpoint:** `POST /api/admin/auth/refresh`
- **Access:** Public (`AUTH` rate limit)
- **Request Body:**
  ```json
  {
    "refreshToken": "a1b2c3d4e5f6..."
  }
  ```
- **Response `200 OK`:** Same `LoginResponse` shape with **both** a fresh `authorizationToken` and a **rotated** `refreshToken`.
- **Errors:** `401` (invalid, already rotated, or expired refresh token; or staff account blocked/deleted).

#### 3. Logout
- **Endpoint:** `POST /api/admin/auth/logout`
- **Access:** All Staff (`@IsAnyStaff`)
- **Request Body:** None
- **Response `200 OK`:** `{ "code": 200, "status": "SUCCESS", "message": "Logged out" }`
- **Side Effects:** Increments `tokenVersion` & deletes refresh tokens; clear local storage immediately.

#### 4. Change My Password
- **Endpoint:** `POST /api/admin/auth/change-password`
- **Access:** All Staff (`@IsAnyStaff`)
- **Request Body:**
  ```json
  {
    "currentPassword": "OldPassword@123",
    "newPassword": "NewStrongPassword@456"
  }
  ```
  - `newPassword`: **12–128 chars**, must include uppercase, lowercase, digit, and special character (`^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).+$`), and differ from `currentPassword`.
- **Response `200 OK`:** `{ "code": 200, "status": "SUCCESS", "message": "Password updated successfully" }`
- **Important:** Changing password increments `tokenVersion` and revokes refresh tokens — **force the user to re-login (or redirect to `/login`) on `200`**.

#### 5. Create Staff Account
- **Endpoint:** `POST /api/admin/auth/signup`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Request Body (`SignupRequestDTO`):**
  ```json
  {
    "fullName": "Priya Nair",
    "email": "priya.nair@jobsifarish.com",
    "password": "TempStrongPassword@123",
    "phoneNumber": "+91 9876501234",
    "role": "OPERATIONS",
    "employeeCode": "JS-EMP-014",
    "department": "Trust & Safety",
    "designation": "Operations Lead",
    "employmentType": "FULL_TIME",
    "workLocation": "Bengaluru"
  }
  ```
  - Required: `fullName` (max 150), `email`, `password` (12–128 chars, strong pattern), `role` (`ADMIN`, `FINANCE`, `OPERATIONS`, `SUPPORT`, or `COMPLIANCE`).
  - Optional: `phoneNumber` (max 20, unique), `employeeCode` (max 50, unique case-insensitive), `department` (max 100), `designation` (max 150), `employmentType` (max 50), `workLocation` (max 150).
- **Response `201 Created` (`UserSummaryDTO`):** Returns newly created staff summary (`userId`, `numericId`, `role`, `headline`, etc.).
- **Errors:** `400` (invalid role e.g. `USER`/`RECRUITER`, weak password), `409` (duplicate email, phone, or `employeeCode`).

#### 6. Get My Profile
- **Endpoint:** `GET /api/admin/profile`
- **Access:** All Staff (`@IsAnyStaff`)
- **Response `200 OK` (`UserDetailDTO`):** Returns `userId`, `numericId`, `fullName`, `email`, `phoneNumber`, `role`, `employeeCode`, `department`, `designation`, `employmentType`, `employmentStatus`, `workLocation`, `joiningDate`, `profileImageUrl`, `headline`, `city`, `isEmailVerified`, `isBlocked`, `isDeleted`, `educations`, `experiences`, `createdAt`, `lastLoginAt`.

#### 7. Update My Profile
- **Endpoint:** `PUT /api/admin/profile`
- **Access:** All Staff (`@IsAnyStaff`)
- **Request Body (`UserProfileUpdateRequestDTO` — editable subset):**
  ```json
  {
    "fullName": "JobSifarish Admin",
    "phoneNumber": "+91 9876543210",
    "headline": "Principal Platform Admin",
    "city": "Mumbai"
  }
  ```
  - **Do NOT send** `role`, `isBlocked`, or `isMentorVerified` — backend throws `403 Forbidden` if included!
- **Response `200 OK` (`UserDetailDTO`)**

---

### Module B: Dashboard KPIs

#### 8. Get Platform Overview Metrics
- **Endpoint:** `GET /api/admin/dashboard/metrics`
- **Access:** All Staff (`@IsAnyStaff`)
- **Response `200 OK` (`PlatformMetricsDTO`):**
  ```json
  {
    "code": 200,
    "status": "SUCCESS",
    "message": "Platform metrics retrieved",
    "data": {
      "totalUsers": 1250,
      "activeUsers": 1180,
      "verifiedMentors": 45,
      "pendingMentorApprovals": 8,
      "blockedUsers": 12,
      "totalJobs": 320,
      "activeJobs": 210,
      "totalApplications": 1540,
      "totalSessions": 180,
      "completedSessions": 142,
      "cancelledSessions": 15,
      "pendingReports": 7,
      "resolvedReports": 0,
      "grossTransactionVolume": 152000.0,
      "fundsInEscrow": 24000.0,
      "totalDisbursedPayouts": 115000.0,
      "platformRevenue": 13000.0,
      "totalMentorPendingDues": 1250.0,
      "mentorsWithPendingDues": 3,
      "openDisputes": {
        "userReports": 4,
        "jobReports": 2,
        "sessionPayments": 1,
        "total": 7
      }
    }
  }
  ```
- **Role Note:** For `OPERATIONS`, `SUPPORT`, and `COMPLIANCE`, the 6 financial fields (`grossTransactionVolume`, `fundsInEscrow`, `totalDisbursedPayouts`, `platformRevenue`, `totalMentorPendingDues`, `mentorsWithPendingDues`) are `null`/omitted.

---

### Module C: Internal Staff Governance

> All endpoints in this module require **`ADMIN`** (`@IsAdmin`).

#### 9. List Internal Staff Accounts
- **Endpoint:** `GET /api/admin/staff`
- **Query Params:**
  - `query` (optional) — matches `fullName`, `emailAddress`, `employeeCode`, `department`
  - `role` (default `ALL`) — `ALL`, `ADMIN`, `FINANCE`, `OPERATIONS`, `SUPPORT`, `COMPLIANCE` (invalid → `400`)
  - `status` (default `ALL`) — `ALL`, `ACTIVE`, `BLOCKED`, `INACTIVE`, `DELETED` (invalid → `400`)
  - `sortBy` (default `adminId`) — `adminId`, `fullName`, `email`, `role`
  - `sortDir` (default `DESC`) — `ASC`, `DESC`
  - **Analysis filters** (all optional; same on `/api/admin/analytics/users/summary` and `/users/export.csv`, see Module O):
    - `joinedFrom` / `joinedTo` — joined between (date or `yyyy-MM-ddTHH:mm`, Indian time)
    - `activeFrom` / `activeTo` — last seen between
    - `activity` — `ALL`, `ACTIVE` (seen in the last `activeWithinDays` days), `INACTIVE` (not seen in them), `NEVER_RETURNED` (never seen more than 24 h after sign-up)
    - `activeWithinDays` (default `30`, 1–3650)
    - `city`, `state`, `country`, `gender` — exact, any letter case
    - `userType` — `ALL`, `MENTOR` (verified mentors), `LEARNER` (everyone else)
    - `hasPaid`, `hasBookedSession`, `googleAccount` (booleans)
    - `memberForMinDays` / `memberForMaxDays` — member for at least / at most N days
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<UserSummaryDTO>`. Each user also has `lastActiveAt` (last time they used the site; the last login when nothing was recorded yet), `daysSinceActive`, `memberForDays` and `memberFor` (`"1 year 2 months"`). The 360° profile (14) has the same four fields.

#### 10. Get Staff Account Detail
- **Endpoint:** `GET /api/admin/staff/{staffId}`
- **Path Param:** `staffId` — encrypted HashID, numeric `adminId`, or staff email.
- **Response `200 OK`:** `UserDetailDTO` (includes `employeeCode`, `department`, `designation`, `employmentType`, `employmentStatus`, `workLocation`, `joiningDate`, `educations`, `experiences`).

#### 11. Block / Unblock or Soft Delete / Restore Staff Account
- **Endpoint:** `PATCH /api/admin/staff/{staffId}/status`
- **Request Body (`UserStatusUpdateRequestDTO`):**
  ```json
  {
    "isBlocked": true,
    "isDeleted": false,
    "remarks": "Employee offboarded on 2026-12-09"
  }
  ```
  - Must provide at least one of `isBlocked` or `isDeleted`.
  - `remarks` (`@NotBlank`, max 2000).
- **Rules & Side Effects:**
  - Blocking or soft-deleting immediately revokes access tokens (`tokenVersion++`) and deletes refresh tokens.
  - Self-moderation and removing/blocking the last active `ADMIN` return `403`/`409`.
- **Response `200 OK`:** `UserSummaryDTO`.

#### 12. Change Staff Role
- **Endpoint:** `PATCH /api/admin/staff/{staffId}/role`
- **Request Body (`StaffRoleUpdateRequestDTO`):**
  ```json
  {
    "role": "FINANCE",
    "remarks": "Transferred to finance team"
  }
  ```
  - `role` (`@NotNull`): `ADMIN`, `FINANCE`, `OPERATIONS`, `SUPPORT`, `COMPLIANCE`.
  - `remarks` (`@NotBlank`, max 2000).
- **Side Effects:** Immediately revokes target staff's active access & refresh tokens. Self-edit, setting same role (`409`), or demoting the last active `ADMIN` are blocked.
- **Response `200 OK`:** `UserDetailDTO`.

---

### Module D: Platform User Directory, Moderation & Strikes

#### 13. Search Platform Users
- **Endpoint:** `GET /api/admin/platform-users`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE`, `SUPPORT` (`@IsSupport`)
- **Query Params:**
  - `query` (optional) — keyword search
  - `role` (default `ALL`) — `ALL`, `USER`, `RECRUITER`, `FINANCE`, `OPERATIONS`, `SUPPORT`, `COMPLIANCE`, `ADMIN`
  - `status` (default `ALL`) — `ALL`, `ACTIVE`, `BLOCKED`, `REPORTED`, `DELETED` (invalid → `400`)
  - `mentorVerified` (optional boolean)
  - `emailVerified` (optional boolean)
  - `sortBy` (default `userId`) — `userId`, `fullName` (`name`), `email`, `rating` (`overallRating`), `joined`, `memberFor` (longest members first with `DESC`), `lastActive`, `lastLogin`
  - `sortDir` (default `DESC`) — `ASC`, `DESC`
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<UserSummaryDTO>`.

#### 14. Get Platform User 360° Profile
- **Endpoint:** `GET /api/admin/platform-users/{userId}`
- **Access:** `@IsSupport`
- **Path Param:** `userId` (HashID, numeric, or email)
- **Response `200 OK` (`UserDetailDTO`):** Full 360° dossier including `profileCompleteness`, `skills`, `educations`, `experiences`, `achievements`, `ratings`, `reports`, `hostedSessionsCount`, `bookedSessionsCount`, `jobsPostedCount`, `jobsAppliedCount`, `totalConnections`, `bookingCooldownUntil`, `cooldownActive`, `pendingDuesAmount`.

#### 15. Block / Unblock / Delete / Restore Platform User
- **Endpoint:** `PATCH /api/admin/platform-users/{userId}/status`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE` (`@IsStaff`) — **Note:** setting `isDeleted` requires `ADMIN` (`403` otherwise).
- **Request Body (`UserStatusUpdateRequestDTO`):**
  ```json
  {
    "isBlocked": true,
    "remarks": "Multiple spam complaints verified by moderation team"
  }
  ```
- **Side Effects:** Blocking or soft-deleting revokes user's refresh tokens and **automatically cancels & refunds** upcoming open sessions.
- **Response `200 OK`:** `UserSummaryDTO`.

#### 16. Soft Delete Platform User
- **Endpoint:** `DELETE /api/admin/platform-users/{userId}?remarks=<required-reason>`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Query Param:** `remarks` (required non-blank string)
- **Response `200 OK`:** `UserSummaryDTO` (`409` if already deleted).

#### 17. Restore Soft-Deleted Platform User
- **Endpoint:** `PATCH /api/admin/platform-users/{userId}/restore`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Request Body (`RemarksRequestDTO`):** `{ "remarks": "Verified identity via appeal ticket #441" }`
- **Response `200 OK`:** `UserSummaryDTO` (`409` if not deleted).

#### 18. Update Platform User Profile or Role
- **Endpoint:** `PUT /api/admin/platform-users/{userId}/profile`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Request Body (`UserProfileUpdateRequestDTO`):** Optional `fullName`, `phoneNumber`, `headline`, `aboutMe`, `city`, `state`, `country`, `address`, `linkedinUrl`, `githubUrl`, `portfolioUrl`, `twitterUrl`, `role` (**only `USER` or `RECRUITER`** allowed; setting staff roles returns `400`).
  - **Do NOT send** `isBlocked` or change `isMentorVerified` here (`400 Bad Request`).
- **Response `200 OK`:** `UserDetailDTO`.

#### 19. View User Cancellation Strikes & Active Cooldown
- **Endpoint:** `GET /api/admin/platform-users/{userId}/strikes`
- **Access:** `@IsSupport`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `20`)
- **Response `200 OK` (`UserStrikeSummaryDTO`):**
  ```json
  {
    "userId": "413e1144-8846-52bb-b1da-58479ba54321",
    "fullName": "Aarav Sharma",
    "email": "aarav@example.com",
    "bookingCooldownUntil": 1730900000000,
    "cooldownActive": true,
    "strikesLast30Days": 3,
    "totalStrikes": 4,
    "strikes": [
      {
        "id": 19,
        "sessionId": 412,
        "actorRole": "LEARNER",
        "strikeReason": "Cancelled < 2 hours before start",
        "strikeWeight": 1,
        "penaltyAmount": 100.0,
        "actionTaken": "COOLDOWN_7D",
        "createdAt": 1730295200000
      }
    ]
  }
  ```

#### 20. Clear User Booking Cooldown
- **Endpoint:** `POST /api/admin/platform-users/{userId}/clear-cooldown`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Request Body (`RemarksRequestDTO`):** `{ "remarks": "Medical emergency documentation verified" }`
- **Response `200 OK`:** `UserSummaryDTO`.

---

### Module E: Mentor Verifications

> **Important ID Rule:** List returns both `requestId` and `userId`. Endpoints `GET /{requestId}`, `PATCH /{requestId}`, and `POST /{requestId}/revoke` take **`requestId`**!

#### 21. List Mentor Verification Requests
- **Endpoint:** `GET /api/admin/mentor/verifications`
- **Access:** `@IsSupport`
- **Query Params:**
  - `query` (optional) — matches name, email, phone, headline, or city
  - `status` (default `ALL`) — `ALL`, `PENDING`, `APPROVED`, `REJECTED`, `REVOKED` (invalid → `400`)
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<MentorVerificationItemDTO>`.

#### 22. Get Verification Request by `requestId`
- **Endpoint:** `GET /api/admin/mentor/verifications/{requestId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `MentorVerificationItemDTO` (includes `skills`, `experiences`, `educations`, `achievements`, `linkedinUrl`, `githubUrl`, `portfolioUrl`, `sessionRatePerMinute`, `customCommissionPercentage`).

#### 23. Find Verification Request by User ID or Email
- **Endpoint:** `GET /api/admin/mentor/verifications/by-user/{userIdOrEmail}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `MentorVerificationItemDTO` (`404` if user never applied).

#### 24. Approve or Reject a `PENDING` Request
- **Endpoint:** `PATCH /api/admin/mentor/verifications/{requestId}`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE` (`@IsStaff`)
- **Request Body (`MentorVerificationDecisionRequestDTO`):**
  ```json
  {
    "isApproved": true,
    "remarks": "LinkedIn and senior experience verified.",
    "customCommissionPercentage": 8.0
  }
  ```
  - `isApproved` (`@NotNull`)
  - `remarks` — **required when `isApproved=false`** (shown to applicant; `400` if omitted on reject).
  - `customCommissionPercentage` (optional, `0.0`–`50.0`; only applied when approving).
- **Rules:** Only `PENDING` requests can be decided (`409` otherwise). Blocked/deleted users cannot be approved (`409`).
- **Response `200 OK`:** `MentorVerificationItemDTO`.

#### 25. Revoke an `APPROVED` Mentor
- **Endpoint:** `POST /api/admin/mentor/verifications/{requestId}/revoke`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Request Body (`RemarksRequestDTO`):** `{ "remarks": "Repeated session no-shows" }`
- **Side Effects:** Disables mentor badge/hosting and **cancels + refunds** upcoming sessions hosted by this mentor.
- **Response `200 OK`:** `MentorVerificationItemDTO` (`409` if current status is not `APPROVED`).

---

### Module F: User Abuse Reports

#### 26. List User Reports
- **Endpoint:** `GET /api/admin/reports`
- **Access:** `@IsSupport`
- **Query Params:**
  - `query` (optional) — matches reporter/reported names, emails, comment, or type
  - `status` (default `ALL`) — `ALL`, `ACTIVE`, `OPEN`, `UNDER_REVIEW`, `RESOLVED`, `WITHDRAWN`, `DISMISSED`
  - `reportType` (default `ALL`) — free-text report category code or `ALL`
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<ReportSummaryDTO>`.

#### 27. Get Report Dossier (with Discussion Transcript)
- **Endpoint:** `GET /api/admin/reports/{reportId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `ReportDetailDTO` (includes `reportedUserTotalReportsReceived`, `reportedUserRating`, `reportedUserStatus`, `withdrawn*` info, `resolution*` info, and chronological `discussionMessages`).

#### 28. Decide an Open User Report
- **Endpoint:** `PATCH /api/admin/reports/{reportId}/decision`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE` (`@IsStaff`)
- **Request Body (`ReportDecisionRequestDTO`):**
  ```json
  {
    "decision": "WARN_USER",
    "adminRemarks": "Warned mentor regarding tardiness."
  }
  ```
  - `decision` (`@NotBlank`): `DISMISS`, `RESOLVE`, `WARN_USER`, or `SUSPEND_USER` (blocks reported user, revokes sessions & tokens, refunds upcoming sessions).
  - `adminRemarks` (`@NotBlank`, max 2000).
- **Rules:** Only open statuses (`ACTIVE`, `OPEN`, `UNDER_REVIEW`) can be decided (`409` otherwise).
- **Response `200 OK`:** `ReportDetailDTO`.

---

### Module G: Jobs, Platform Applications & Job Reports

#### 29. List Platform Jobs
- **Endpoint:** `GET /api/admin/jobs`
- **Access:** `@IsSupport`
- **Query Params:**
  - `query` (optional) — keyword matching title, company, or location
  - `status` (default `ALL`) — `ALL`, `ACTIVE`, `CLOSED`, `ARCHIVED`, `DELETED` (aliases `OPEN`/`REOPEN`/`CLOSE`/`ARCHIVE`/`DELETE` supported; invalid → `400`)
  - `location` (optional)
  - `company` (optional)
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<JobSummaryDTO>` (`applicationsCount`, `reportsCount`, `flaggedReason`, poster info).

#### 30. Get Full Job Details
- **Endpoint:** `GET /api/admin/jobs/{jobId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `JobDetailDTO` (includes `description`, `roleAndResponsibility`, `skills`, `jobTypes`, `flaggedReason`, `flaggedTime`).

#### 31. Get Applicants for a Job
- **Endpoint:** `GET /api/admin/jobs/{jobId}/applicants`
- **Access:** `@IsSupport`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<JobApplicantItemDTO>` (`applyId`, `candidateUserId`, `candidateFullName`, `candidateEmail`, `candidatePhone`, `candidateHeadline`, `currentStage`, `appliedDate`, `resumeUrl`, `recruiterNotes`).

#### 31a. List All Platform Job Applications
- **Endpoint:** `GET /api/admin/jobs/applications`
- **Access:** `@IsSupport`
- **Query Params:**
  - `query` (optional) — keyword matching candidate name/email, job title, or company name
  - `stage` (default `ALL`) — `ALL`, `APPLIED`, `REVIEWING`, `SHORTLISTED`, `REFERRED`, `INTERVIEW_SCHEDULED`, `OFFERED`, `HIRED`, `REJECTED`, `WITHDRAWN` (invalid → `400`)
  - `pageNo` (default `1`), `noOfRecords` (default `20`)
- **Response `200 OK`:** Paginated `List<PlatformJobApplicationDTO>` (`applyId`, `jobId`, `jobTitle`, `companyName`, `location`, `jobStatus`, `candidateUserId`, `candidateFullName`, `candidateEmail`, `candidatePhone`, `candidateHeadline`, `currentStage`, `appliedDate`, `updatedAt`, `resumeUrl`, `coverMessage`, `recruiterNotes`), sorted newest first.

#### 32. Moderate Job Status
- **Endpoint:** `PATCH /api/admin/jobs/{jobId}/status`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE` (`@IsStaff`)
- **Request Body (`JobStatusUpdateDTO`):**
  ```json
  {
    "status": "CLOSED",
    "remarks": "Misleading compensation details; closing pending recruiter edit."
  }
  ```
  - `status` (`@NotBlank`): `ACTIVE`, `CLOSED`, `ARCHIVED`, `DELETED`
  - `remarks` (`@NotBlank`, max 1000; shown to poster when closing/deleting)
- **Response `200 OK`:** `JobDetailDTO` (`409` if job already has target status).

#### 33. List Job Reports
- **Endpoint:** `GET /api/admin/job-reports`
- **Access:** `@IsSupport`
- **Query Params:**
  - `status` (default `ACTIVE`) — `ALL`, `ACTIVE`, `RESOLVED`, `DISMISSED`
  - `jobId` (optional) — HashID or numeric
  - `query` (optional)
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<JobReportItemDTO>`.

#### 34. Get Single Job Report
- **Endpoint:** `GET /api/admin/job-reports/{reportId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `JobReportItemDTO`.

#### 35. Decide an `ACTIVE` Job Report
- **Endpoint:** `PATCH /api/admin/job-reports/{reportId}/decision`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE` (`@IsStaff`)
- **Request Body (`JobReportDecisionRequestDTO`):**
  ```json
  {
    "decision": "REMOVE_JOB",
    "adminRemarks": "Confirmed spam / fake recruitment listing."
  }
  ```
  - `decision` (`@NotBlank`): `DISMISS`, `RESOLVE`, `CLOSE_JOB`, `REMOVE_JOB`.
  - `adminRemarks` (`@NotBlank`, max 2000).
- **Side Effects:** `CLOSE_JOB` or `REMOVE_JOB` updates the job and **automatically resolves all other `ACTIVE` reports** on that same job.
- **Response `200 OK`:** `JobReportItemDTO` (`409` if report not `ACTIVE`).

---

### Module H: Live Mentorship Sessions

#### 36. List Platform Sessions
- **Endpoint:** `GET /api/admin/sessions`
- **Access:** `@IsSupport`
- **Query Params:**
  - `query` (optional) — topic, mentor or learner name/email
  - `status` (default `ALL`) — `ALL`, `DISPUTED`, `REQUESTED`, `ACCEPTED`, `REJECTED`, `CONFIRMED`, `RESCHEDULE_REQUESTED`, `COMPLETED`, `CANCELLED`, `EXPIRED` (invalid → `400`)
  - `pageNo` (default `1`), `noOfRecords` (default `10`)
- **Response `200 OK`:** Paginated `List<PlatformSessionSummaryDTO>` (includes schedule times, `rescheduleCount`, `meetingUrl`, `paymentId`, `escrowStatus`, `disputeStatus`, `disputed`, `mentorJoinedAt`, `learnerJoinedAt`, ratings).

#### 37. Get Session Details
- **Endpoint:** `GET /api/admin/sessions/{sessionId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `PlatformSessionSummaryDTO`.

#### 38. Cancel or Complete a Session
- **Endpoint:** `PATCH /api/admin/sessions/{sessionId}/status`
- **Access:** `ADMIN` only (`@IsAdmin` — modifies money/escrow state)
- **Request Body (`SessionStatusUpdateDTO`):**
  ```json
  {
    "status": "CANCELLED",
    "remarks": "Mentor failed to join after 20 minutes; confirmed with learner."
  }
  ```
  - `status`: `CANCELLED` (`CANCEL`) or `COMPLETED` (`COMPLETE`)
  - `remarks` (`@NotBlank`, max 500)
- **Rules:**
  - `CANCELLED`: allowed only from open states (`REQUESTED`, `ACCEPTED`, `CONFIRMED`, `RESCHEDULE_REQUESTED`). Automatically refunds captured payment via gateway (fails with `409` if payout already `DISBURSED`).
  - `COMPLETED`: allowed only from `CONFIRMED` after `scheduledStartTime` has passed and payment is captured; starts the escrow payout hold (`PAYOUT_HOLD`).
- **Response `200 OK`:** `PlatformSessionSummaryDTO`.

---

### Module I: Unified Dispute Queue

Combines `USER_REPORT`, `JOB_REPORT`, and `SESSION_PAYMENT` disputes into one chronological queue, with embedded action links so the UI can deep-link or resolve directly.

#### 39. List Unified Disputes
- **Endpoint:** `GET /api/admin/disputes`
- **Access:** `@IsSupport`
- **Query Params:**
  - `type` (default `ALL`) — `ALL`, `USER_REPORT`, `JOB_REPORT`, `SESSION_PAYMENT`
  - `status` (default `OPEN`) — `OPEN`, `CLOSED`, `ALL`
  - `pageNo` (default `1`), `noOfRecords` (default `20`) — *Note:* combined window max is `pageNo * noOfRecords <= 1000`; filter by `type` to paginate deeper.
- **Response `200 OK`:** Paginated `List<DisputeItemDTO>`:
  ```json
  {
    "type": "SESSION_PAYMENT",
    "id": "1042",
    "title": "Session payment dispute",
    "raisedByName": "Rohan Verma",
    "raisedByEmail": "rohan@example.com",
    "againstName": "Aarav Sharma",
    "againstEmail": "aarav@example.com",
    "reason": "Mentor joined 25 mins late",
    "queueStatus": "OPEN",
    "sourceStatus": "RAISED",
    "raisedAt": 1730280000000,
    "amount": 1535.4,
    "detailEndpoint": "/api/admin/payment/transactions/1042",
    "decisionEndpoint": "/api/admin/payment/disputes/1042/resolve"
  }
  ```
- **UI Tip:** Remember `SESSION_PAYMENT` items link to `/api/admin/payment/**`, which only `ADMIN` & `FINANCE` can open/resolve (`403` for `OPERATIONS`/`SUPPORT`).

#### 40. Get Open Dispute Counts
- **Endpoint:** `GET /api/admin/disputes/counts`
- **Access:** `@IsSupport`
- **Response `200 OK` (`DisputeCountsDTO`):**
  ```json
  {
    "userReports": 4,
    "jobReports": 2,
    "sessionPayments": 1,
    "total": 7
  }
  ```

---

### Module J: Investigative Chat Audit

#### 41. Read One Private Conversation (Audited)
- **Endpoint:** `GET /api/admin/messages`
- **Access:** `ADMIN` and `COMPLIANCE` only (`@IsCompliance`)
- **Query Params:**
  - Either **`conversationId`** OR **both `userA` and `userB`** (HashID, numeric, or email) — missing returns `400`.
  - **`reason`** (**Required**, minimum **10 characters**) — justification logged in `admin_audit_log`.
  - `caseReference` (optional) — e.g. report/dispute ID.
  - `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Response `200 OK`:** Paginated `List<AdminMessageDTO>` (`messageId`, `conversationId`, `senderId`, `senderName`, `senderEmail`, `receiverId`, `receiverName`, `receiverEmail`, `message`, `messageType`, `sentTime`, `read`, `deleted`, `deletedBySender`, `deletedByReceiver`).
- **UI Guidance:** Always show a modal prompt requiring a reason (≥ 10 chars) + optional case reference before calling this endpoint, and remind the officer that access is permanently audited.

---

### Module K: Financials, Escrow, Payouts, KYC, Settings & Wallet Dues

> **Access:** **`ADMIN`** and **`FINANCE`** ONLY (`@IsFinance`). Returns `403` for `OPERATIONS`, `SUPPORT`, `COMPLIANCE`.  
> **ID Reminder:** `{paymentId}` and `{accountId}` are **numeric `Long`** IDs; `{mentorUserId}` accepts HashID, numeric ID, or email.

#### Escrow & Dispute Enum Reference
- **`escrowStatus` Filter Values:** `ALL`, `PENDING`, `FAILED`, `EXPIRED`, `HELD_IN_ESCROW`, `PAYOUT_HOLD`, `CANCEL_COMPENSATION_PROCESSING`, `PAYOUT_INITIATED`, `PAYOUT_FAILED`, `PAYOUT_REVERSED`, `DISPUTED_ON_HOLD`, `REFUND_PENDING`, `REFUND_FAILED`, `REFUNDED`, `DISBURSED`
- **`disputeStatus` Filter Values:** `ALL`, `NONE`, `RAISED`, `RESOLVED`, `RESOLVED_REFUNDED`

#### 42. List Payment Transactions
- **Endpoint:** `GET /api/admin/payment/transactions`
- **Query Params:** `escrowStatus` (default `ALL`), `disputeStatus` (default `ALL`), `query` (orderId, gatewayPaymentId, learner/mentor email), `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Optional filters (since 18 Dec 2026):** payment date as `period` (see 45.1) or `from` + `to` (date or `yyyy-MM-ddTHH:mm`, IST, both ends included); `mentorUserId` (one mentor's payments); `learnerUserId` (one learner's payments); `gateway` (e.g. `CASHFREE`); `outcome` (cancelled, refunded..., see 45.1). User ids are the `userId` values this API returns (numeric ids also work). Without a date filter, all dates are listed. Newest first.
- **Response `200 OK`:** Paginated `List<AdminPaymentItemDTO>`.

#### 43. Get Single Payment Transaction
- **Endpoint:** `GET /api/admin/payment/transactions/{paymentId}`
- **Response `200 OK`:** `AdminPaymentItemDTO` (`paymentId`, `orderId`, `gatewayPaymentId`, `paymentPurpose`, `referenceId`, `learner`, `mentor`, `sessionBaseAmount`, `learnerGatewayCharge`, `gatewayFeePercentage`, `mentorGatewayChargeDeduction`, `paymentGateway`, `grossAmount`, `commissionPercentage`, `commissionAmount`, `netPayoutAmount`, `currency`, `paymentStatus`, `escrowStatus`, `disputeStatus`, `disputeReason`, `paymentTime`, `expectedPayoutDate`, `disbursedAt`, `payoutReference`, `payoutMethod`, `payoutApprovedBy`, `payoutAttemptCount`, `payoutFailureReason`, `refundId`, `refundAmount`, `refundStatus`, `refundReason`, `refundRequestedAt`, `refundedAt`, `platformCancellationFee`, `mentorCompensationAmount`, `cancelledByRole`).

#### 44. Get Financial Overview
- **Endpoint:** `GET /api/admin/payment/overview` *(alias: `GET /api/admin/payment/summary`)*
- **Response `200 OK` (`AdminPaymentOverviewDTO`):** Returns stage breakdown cards (`paymentReceived`, `paymentProcessed`, `paymentCompleted`, `paymentPending`, `paymentDisputed`, `refundPending`, `refunded`, `refundFailed` — each `{ amount, count, description }`) plus flat totals (`totalGrossVolume`, `totalPlatformCommissionEarned`, `totalPlatformCommissionPending`, `totalNetDisbursed`, `totalGatewayChargesCollected`, `totalMentorPendingDues`, `mentorsWithPendingDuesCount`, `currency`).
- **Optional `period` or `from` + `to` (since 18 Dec 2026):** the response also gets `periodSummary` = the same object as 45.2 (money that moved in that period; `outcome` narrows it). Without them, the response is unchanged. The cards above always stay all-time / right now.

#### 45. Gateway Fee Reconciliation Report
- **Endpoint:** `GET /api/admin/payment/gateway-fees`
- **Query Params:** `from` (`YYYY-MM-DD`, optional; defaults to 1st of current IST month), `to` (`YYYY-MM-DD`, optional; defaults to today IST; must be `>= from`).
- **Response `200 OK` (`GatewayFeeReportDTO`):** `from`, `to`, `payments`, `paymentsWithFeeData`, `collectedFromLearners`, `actualGatewayFees`, `actualGatewayTax`, `netDifference`, `paymentsWhereFeeExceededCharge`, `byMethod` (`method`, `payments`, `amountPaid`, `collectedFromLearners`, `actualGatewayFees`, `actualFeePercent`, `difference`), `largestShortfalls` (top 20 shortfalls).

#### 45.1 Payment Reports: Periods, Outcomes and Dates
All report endpoints (45.2 – 45.8) are read-only, **`ADMIN` and `FINANCE` only**, and take the same filters:
- **`period`:** `TODAY`, `YESTERDAY`, `WEEK` (Monday to today), `LAST_WEEK` (Monday to Sunday), `MONTH` (1st to today), `LAST_MONTH`, `YEAR` (1 Jan to today), `LAST_7_DAYS`, `LAST_30_DAYS`, `ALL`, `CUSTOM`.
- **`from` + `to`**: any range; giving them without `period` means `CUSTOM`. Each is a date (`2026-12-01`, whole day) or a date with a time (`2026-12-01T10:30`, Indian time; a space instead of `T` works too). A `to` with a time includes that whole minute. Both ends are included. `to` before `from`, or a bad date → `400`.
- **`outcome`** (optional): only payments with one of these outcomes. Comma-separated (`outcome=REFUNDED,CANCELLED_BY_LEARNER`) or repeated (`outcome=REFUNDED&outcome=DISPUTED`). Empty = all payments. Unknown value → `400`.

| `outcome` | Meaning |
|---|---|
| `PAID_OUT` | session done, mentor paid |
| `AWAITING_PAYOUT` | session done (or cancellation compensation due), mentor not paid yet |
| `UPCOMING` | paid, session has not happened yet |
| `CANCELLED_BY_LEARNER` | learner cancelled |
| `CANCELLED_BY_MENTOR` | mentor cancelled or did not show up |
| `REFUNDED` | a refund was completed |
| `REFUND_IN_PROGRESS` | a refund was started and has not completed, or it failed |
| `DISPUTED` | open dispute |
| `UNPAID` | order created, never paid (lists and CSV; reports count it only in `byOutcome`) |

A payment can have more than one outcome: a refunded learner cancellation is `CANCELLED_BY_LEARNER` **and** `REFUNDED`.

- All dates are **Indian time (IST)**.
- **Each figure counts on the day it happened:** a payment on the day the learner paid; a refund on the day it was completed; a mentor payout on the day an admin released it (commission is earned then too). Orders that were never paid are not counted in the money totals.

Shared object **`totals`** (`PeriodTotalsDTO`), amounts in INR:

| Field | Meaning |
|---|---|
| `received` `{count, amount}` | learner payments received |
| `refunded` `{count, amount}` | refunds completed |
| `netReceived` | `received - refunded` |
| `paidToMentors` `{count, amount}` | payouts released to mentors |
| `commissionEarned` `{count, amount}` | our commission on those payouts (cancelled sessions earn none) |
| `cancellationFeesKept` `{count, amount}` | fee kept when a learner cancelled |
| `mentorPenalties` `{count, amount}` | penalty charged to a mentor who cancelled / did not show up (collected through mentor dues) |
| `platformEarnings` | `commissionEarned + cancellationFeesKept + mentorPenalties` |
| `gatewayFeesCollected` | gateway charge collected from learners on the payments received |
| `gatewayFeesActual` | fee + tax Cashfree really charged on them (where known) |

Shared object **`byOutcome`**: the payments **made in the period**, by what has happened to them so far: one `{count, amount}` per outcome (all 9 keys, zeros included; amount = what the learner paid). Example: `"CANCELLED_BY_LEARNER": {"count": 5, "amount": 4000.0}`.

Shared object **`period`**: `{ "period": "MONTH", "from": "2026-12-01", "to": "2026-12-18" }` (`from` is empty for `ALL`). When the range was asked with a time, `from` / `to` come back as `2026-12-01T10:30`. Responses also echo `outcomes` (the filter used; empty = all).

#### 45.2 Payment Totals for a Period
- **Endpoint:** `GET /api/admin/payment/reports/summary?period=MONTH` (default: `MONTH`), optional `outcome`.
- **Response `200 OK`:** `{ "period", "outcomes", "totals", "byOutcome" }`
- Example: "how much did learners cancel this month?" → `?period=MONTH&outcome=CANCELLED_BY_LEARNER`.

#### 45.3 Earnings Chart Data (per day, week, month or year)
- **Endpoint:** `GET /api/admin/payment/reports/earnings?period=MONTH&groupBy=DAY`
- **Query Params:** period / `from` + `to` (default `MONTH`), `groupBy` = `HOUR`, `DAY` (default), `WEEK` (Monday to Sunday), `MONTH` or `YEAR`, optional `outcome`. At most 400 rows (`400` otherwise: pick a shorter period or a bigger group). With `period=ALL` the chart starts at the first payment ever.
- **Response `200 OK`:** `{ "period", "groupBy", "outcomes", "buckets": [ { "label", "from", "to", "totals" } ], "total" }`. Oldest first. Empty days / weeks / months / years are included with zeros, so a chart has no gaps. The first and last bucket are cut to the period. Labels: `2026-12-18 10:00` (hour), `2026-12-18` (day), `2026-12-14 to 2026-12-20` (week), `2026-12` (month), `2026` (year). Bucket `from` / `to` are dates for whole days and `yyyy-MM-ddTHH:mm` for hours or a range with a time.

#### 45.4 Mentor-wise Report
- **Endpoint:** `GET /api/admin/payment/reports/mentors?period=MONTH`
- **Query Params:** period / `from` + `to` (default `MONTH`), optional `outcome`, `query` (name or email contains), `sortBy` = `LEARNERS_PAID` (default), `PAID_TO_MENTOR`, `COMMISSION`, `REFUNDED`, `AWAITING_PAYOUT`, `SESSIONS`, `NAME`; `pageNo`, `noOfRecords` (max 100).
- **Response `200 OK`:** paginated list of mentors who had activity in the period: `mentorUserId`, `name`, `email`, `paidSessions`, `learnersPaid`, `refunded`, `commissionEarned`, `cancellationFeesKept`, `mentorPenalties`, `paidToMentor`, `payoutsReleased`, and **right now**: `awaitingPayoutNow`, `heldForUpcomingSessionsNow`, `pendingDuesNow`.

#### 45.5 Learner-wise Report
- **Endpoint:** `GET /api/admin/payment/reports/learners?period=MONTH`
- **Query Params:** as 45.4; `sortBy` = `PAID` (default), `REFUNDED`, `NET_SPENT`, `PAYMENTS`, `CANCELLATIONS`, `NAME`.
- **Response `200 OK`:** paginated list of learners who paid or got a refund in the period: `learnerUserId`, `name`, `email`, `payments`, `paid`, `refunds`, `refunded`, `netSpent`, `cancelledByLearner`, `heldForUpcomingSessionsNow`.

#### 45.6 One Mentor / One Learner (user id in the path)
Use the `userId` this API returns (`mentorUserId` / `learnerUserId` in 45.4 / 45.5, or `mentor.userId` / `learner.userId` on a payment); a numeric id also works. Unknown user → `404`. Every endpoint takes period / `from` + `to` and `outcome`.

| Endpoint | What | Default period |
|---|---|---|
| `GET /api/admin/payment/reports/mentors/{mentorUserId}` | summary: `{ role, userId, name, email, period, outcomes, totals, byOutcome, now, pendingDuesNow }` | `ALL` |
| `GET /api/admin/payment/reports/mentors/{mentorUserId}/earnings` | chart, as 45.3 (`groupBy`), with `userId` | `MONTH` |
| `GET /api/admin/payment/reports/mentors/{mentorUserId}/transactions` | their payments, newest first, paginated; also `escrowStatus`, `disputeStatus`, `query`, `gateway` | any date |
| `GET /api/admin/payment/reports/mentors/{mentorUserId}/export/transactions.csv` | their payments as CSV (45.7) | `ALL` |
| `GET /api/admin/payment/reports/mentors/{mentorUserId}/export/payouts.csv` | their payouts as CSV (45.8) | `ALL` |
| `GET /api/admin/payment/reports/learners/{learnerUserId}` | summary (no `pendingDuesNow`) | `ALL` |
| `GET /api/admin/payment/reports/learners/{learnerUserId}/earnings` | chart | `MONTH` |
| `GET /api/admin/payment/reports/learners/{learnerUserId}/transactions` | their payments | any date |
| `GET /api/admin/payment/reports/learners/{learnerUserId}/export/transactions.csv` | their payments as CSV | `ALL` |

`now` = money waiting right now: `heldForUpcomingSessions`, `awaitingPayout`, `disputed`, `refundsInProgress` (each `{count, amount}`).

#### 45.7 Download Payments as CSV
- **Endpoint:** `GET /api/admin/payment/export/transactions.csv`
- **Query Params:** period / `from` + `to` (payment date; default `MONTH`), `outcome`, and the same filters as 42: `escrowStatus`, `disputeStatus`, `query`, `mentorUserId`, `learnerUserId`, `gateway`.
- **Response `200 OK`:** a file (`text/csv`, `Content-Disposition: attachment; filename="jobsifarish-payments_2026-12-01_to_2026-12-18.csv"`), one row per payment, oldest first. Columns: Payment ID, Order ID, Gateway payment ID, Gateway, Paid on (IST), Learner, Learner email, Mentor, Mentor email, Amount paid, Gateway charge, Session amount, Commission, Mentor share, Payment status, Escrow status, Dispute status, Refund amount, Refund status, Refund completed on (IST), Cancelled by, Cancellation fee, Payout released on (IST), Payout reference, **Outcome** (e.g. `Cancelled by learner; Refunded`).
- Opens directly in Excel. At most 50,000 rows (`400` otherwise). Each download is recorded in the admin audit log (`PAYMENT_REPORT_EXPORTED`, with the filters and row count).
- **Frontend:** call with the `Authorization` header and save the response as a file (e.g. `fetch` → `blob()` → download link); a plain `<a href>` will not send the token.

#### 45.8 Download Mentor Payouts as CSV
- **Endpoint:** `GET /api/admin/payment/export/payouts.csv`
- **Query Params:** period / `from` + `to` (release date; default `MONTH`), `mentorUserId` (optional), `outcome` (optional).
- **Response `200 OK`:** CSV, one row per payout released in the period: Payment ID, Released on (IST), Mentor, Mentor email, Mentor share, Commission, Learner paid, Learner, Payout method, Payout reference (UTR / UPI), Released by, Remarks, Order ID. No bank or UPI numbers. Audited like 45.7.

#### 46. Get Global Platform Commission Rate
- **Endpoint:** `GET /api/admin/payment/commission`
- **Response `200 OK` (`CommissionRateDTO`):** `{ "commissionPercentage": 10.0, "description": "...", "updatedAt": ..., "updatedBy": "..." }`.

#### 47. Update Global Platform Commission Rate
- **Endpoint:** `PUT /api/admin/payment/commission`
- **Request Body (`CommissionRateDTO`):** `{ "commissionPercentage": 12.0, "description": "Updated Q4 rate" }` (`0.0` to `50.0` required).
- **Response `200 OK`:** Updated `CommissionRateDTO`.

#### 48. Get Mentor Custom Commission
- **Endpoint:** `GET /api/admin/payment/mentor/{mentorUserId}/commission`
- **Response `200 OK` (`MentorCommissionDTO`):** `{ "mentorUserId", "mentorFullName", "mentorEmail", "commissionPercentage" }` (falls back to global rate if unset).

#### 49. Set or Clear Mentor Custom Commission
- **Endpoint:** `PUT /api/admin/payment/mentor/{mentorUserId}/commission`
- **Request Body (`UpdateMentorCommissionRequestDTO`):**
  ```json
  { "commissionPercentage": 7.5 }
  ```
  - Pass `0.0`–`50.0`, or `{ "commissionPercentage": null }` / `{}` to reset to platform default.
- **Response `200 OK`:** `MentorCommissionDTO`.

#### 50. List Payouts Ready for Release
- **Endpoint:** `GET /api/admin/payment/payouts/eligible`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Description:** Sessions whose hold period has elapsed, payment captured, and no open dispute. Nothing is paid automatically.
- **Response `200 OK`:** Paginated `List<AdminPaymentItemDTO>`.

#### 51. Verify Payment at Gateway Before Payout (Read-Only Pre-Check)
- **Endpoint:** `GET /api/admin/payment/payouts/{paymentId}/verify`
- **Response `200 OK` (`GatewayVerificationDTO`):**
  ```json
  {
    "paymentId": 1042,
    "paymentGateway": "Cashfree",
    "orderId": "JS1797481492abc...",
    "gatewayPaymentId": "1486946027836537344",
    "gatewayStatus": "captured",
    "gatewayAmount": 1535.4,
    "gatewayAmountRefunded": 0.0,
    "recordedAmount": 1535.4,
    "expectedNetPayout": 1350.0,
    "amountMatches": true,
    "eligibleForPayout": true,
    "blockers": []
  }
  ```
- **UI Rule:** Disable the "Disburse Payout" submit button if `eligibleForPayout === false`, and render `blockers` list!

#### 52. Record Disbursed Mentor Payout
- **Endpoint:** `POST /api/admin/payment/payouts/{paymentId}/disburse`
- **Request Body (`PayoutDisbursementRequestDTO`):**
  ```json
  {
    "payoutReference": "UTIBR52024112800123456",
    "payoutMethod": "BANK_TRANSFER",
    "remarks": "NEFT transferred to primary HDFC account"
  }
  ```
  - `payoutReference`: required, 6–100 chars, regex `[A-Za-z0-9_\-]+`, **globally unique** across all payouts (`409` if reused).
  - `payoutMethod`: required, exact enum `BANK_TRANSFER` or `UPI`.
  - `remarks`: optional, max 1000.
- **Response `200 OK`:** Updated `AdminPaymentItemDTO` (`409` if blockers remain or gateway verification fails).

#### 53. Requeue a Failed or Reversed Payout
- **Endpoint:** `POST /api/admin/payment/payouts/{paymentId}/requeue`
- **Request Body (`RemarksRequestDTO`):** `{ "remarks": "Mentor updated bank IFSC; retrying payout" }`
- **Rules:** Allowed only from `PAYOUT_FAILED` or `PAYOUT_REVERSED` (`409` otherwise). Moves back to `PAYOUT_HOLD`.
- **Response `200 OK`:** `AdminPaymentItemDTO`.

#### 54. Issue Learner Refund (Full Refund via Cashfree)
- **Endpoint:** `POST /api/admin/payment/transactions/{paymentId}/refund`
- **Request Body (`RefundRequestDTO`):** `{ "reason": "Mentor failed to attend rescheduled session" }` (`@NotBlank`, max 1000)
- **Rules:** Refundable states: `HELD_IN_ESCROW`, `PAYOUT_HOLD`, `DISPUTED_ON_HOLD`, `REFUND_FAILED`, `PAYOUT_FAILED`, `PAYOUT_REVERSED`. (`409` if already `DISBURSED`, `REFUNDED`, or `REFUND_PENDING`).
- **Response `200 OK`:** `AdminPaymentItemDTO` (status becomes `REFUND_PENDING`, `REFUNDED`, or `REFUND_FAILED` depending on gateway response).

#### 55. Reconcile Pending Refund Now
- **Endpoint:** `POST /api/admin/payment/transactions/{paymentId}/reconcile-refund`
- **Request Body:** None
- **Description:** Polls Cashfree immediately for `REFUND_PENDING` payments instead of waiting for the 10-minute background scheduler.
- **Response `200 OK`:** `AdminPaymentItemDTO`.

#### 56. View Payment Lifecycle Audit Logs
- **Endpoint:** `GET /api/admin/payment/transactions/{paymentId}/audit-logs`
- **Response `200 OK`:** `List<PaymentAuditLogDTO>` (`id`, `paymentId`, `sessionId`, `orderId`, `actorUserId`, `actorRole`, `eventType`, `previousStatus`, `newStatus`, `amount`, `details`, `createdAt`).

#### 57. List Disputed Session Payments
- **Endpoint:** `GET /api/admin/payment/disputes`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Response `200 OK`:** Paginated `List<DisputedPaymentItemDTO>`.

#### 58. Resolve a Session Payment Dispute
- **Endpoint:** `POST /api/admin/payment/disputes/{paymentId}/resolve`
- **Request Body (`DisputeResolutionRequestDTO`):**
  ```json
  {
    "decision": "RELEASE_TO_MENTOR",
    "adminNotes": "Meeting logs confirm mentor waited 45 mins; learner did not join."
  }
  ```
  - `decision` (`@NotBlank`): `RELEASE_TO_MENTOR` (returns to `PAYOUT_HOLD` for later `/disburse`) or `REFUND_TO_LEARNER` (triggers gateway refund).
  - `adminNotes` (`@NotBlank`, max 1000).
- **Response `200 OK`:** `AdminPaymentItemDTO` (`409` if no open dispute).

#### 59. Get Platform Policy Settings
- **Endpoint:** `GET /api/admin/payment/settings`
- **Response `200 OK` (`PlatformSettingsDTO`):**
  ```json
  {
    "commissionPercentage": 10.0,
    "gatewayFeePercentage": 2.36,
    "escrowHoldHours": 72,
    "cancelGraceMinutes": 15,
    "maxReschedules": 1,
    "maxActiveUnpaidSessions": 3,
    "maxStrikes30Days": 3,
    "updatedAt": 1730282400000,
    "updatedBy": "jobsifarish@gmail.com"
  }
  ```

#### 60. Update Platform Policy Settings
- **Endpoint:** `PUT /api/admin/payment/settings`
- **Request Body (`PlatformSettingsDTO` — send any subset of ≥ 1 field):**
  - `commissionPercentage`: `0.0` – `50.0`
  - `gatewayFeePercentage`: `0.0` – `25.0`
  - `escrowHoldHours`: `1` – `720`
  - `cancelGraceMinutes`: `0` – `120`
  - `maxReschedules`: `0` – `10`
  - `maxActiveUnpaidSessions`: `1` – `20`
  - `maxStrikes30Days`: `1` – `20`
- **Response `200 OK`:** Updated `PlatformSettingsDTO` (`400` if empty object or out of range).

#### 61. Inspect Mentor's Primary Masked Payout Account
- **Endpoint:** `GET /api/admin/payment/mentor/{mentorUserId}/payout-account`
- **Response `200 OK` (`MentorPayoutAccountAdminDTO`):** Masked account summary (`maskedAccountNumber`, `ifscCode`, `upiId`, `maskedPanNumber`, `verificationStatus`, `isPrimary`, gateway IDs).

#### 62. List Payout Accounts Still Inside Their 24 Hours
- **Endpoint:** `GET /api/admin/payment/payout-accounts/pending`
- **Response `200 OK`:** `List<AdminPayoutAccountDTO>` (all numbers masked). There is no bank check, so `bankRegisteredName` and `bankNameMatchesProfile` are empty. A new account is `PENDING` for 24 hours after the mentor adds it (they are e-mailed) and then becomes `VERIFIED` by itself.

#### 63. List Payout Accounts by Verification Status
- **Endpoint:** `GET /api/admin/payment/payout-accounts`
- **Query Param:** `status` (default `PENDING`) — `PENDING`, `VERIFIED`, or `FAILED` (`400` otherwise).
- **Response `200 OK`:** `List<AdminPayoutAccountDTO>` (numbers masked).

#### 64. Inspect Single Payout Account for Approval (Unmasked if Pending/Failed)
- **Endpoint:** `GET /api/admin/payment/payout-accounts/{accountId}`
- **Response Headers:** `Cache-Control: no-store`, `Pragma: no-cache`.
- **Behavior:**
  - If status is `PENDING` or `FAILED`: **`fullDetails`** is populated with decrypted `bankAccountNumber`, `ifscCode`, `upiId`, `panNumber` and automatically logged to `payment_audit_logs`.
  - If status is `VERIFIED`: `fullDetails` is omitted (staying masked); use `/reveal` if support needs to inspect it.
- **Response `200 OK`:** `AdminPayoutAccountDTO`.

#### 65. Reveal Unmasked Payout Account Details (Any Status, Audited)
- **Endpoint:** `POST /api/admin/payment/payout-accounts/{accountId}/reveal`
- **Response Headers:** `Cache-Control: no-store`, `Pragma: no-cache`.
- **Request Body (`RevealPayoutDetailsRequestDTO`):**
  ```json
  {
    "reason": "Ticket #8821: verifying IFSC mismatch reported by mentor"
  }
  ```
  - `reason`: `@NotBlank`, **10 to 500 characters**.
- **Response `200 OK`:** `PayoutAccountDetailsDTO` (do NOT persist unmasked bank/PAN numbers in Redux/localStorage!).

#### 66. Verify a Payout Account Manually
- **Endpoint:** `POST /api/admin/payment/payout-accounts/{accountId}/verify`
- **Request Body (optional `VerifyPayoutAccountRequestDTO`):** `{ "adminNotes": "Cancelled cheque & PAN matched" }` (max 500 chars)
- **Side Effects:** Approves the account at once: marks it `VERIFIED`, ends the 24-hour wait (payouts can start now) and sets it as the mentor's primary payout destination. No second "account added" e-mail. Recorded in the audit log with `adminNotes`.
- **Response `200 OK`:** `AdminPayoutAccountDTO`.

#### 66b. Confirm a Payout Account by Phone with a One-Time Code (ADMIN, FINANCE)
For when staff want the mentor's own confirmation before activating early: staff send a code to the mentor's e-mail, call the mentor, the mentor reads the code out, staff enter it, and the account is `VERIFIED` at once. The path uses the **mentor's user id** (the encoded `mentorUserId` the admin API returns, a plain number, or e-mail); it always works on the mentor's **current** payout account, so a code can never activate an old or replaced account.

**Rules:** 6-digit code, valid **10 minutes**, **3 wrong tries** then the code is blocked. At most **3 codes per mentor in 30 minutes** (then wait for the cooldown) and **one per minute**. A new code cancels the previous one. Only a hash of the code is stored; staff never see it. The account must be `PENDING` (`409` otherwise).

- **Status:** `GET /api/admin/payment/mentor/{mentorUserId}/payout-account/otp`
  - **Response `200 OK` (`PayoutAccountOtpStatusDTO`):**
    ```json
    {
      "mentorUserId": "aB3xK9", "mentorName": "Asha Rao", "mentorPhone": "9876543210", "sentTo": "as***@gmail.com",
      "accountId": 42, "account": "XXXX4321", "accountStatus": "PENDING",
      "codeStatus": "ACTIVE", "codeSentAt": 1797487403123, "codeExpiresAt": 1797488003123, "triesLeft": 3,
      "sentBy": "finance@jobsifarish.com", "comment": "Mentor called support, wants payouts today",
      "codesSentRecently": 1, "maxCodes": 3, "cooldownMinutes": 30, "nextCodeAllowedAt": 1797487463123
    }
    ```
  - `codeStatus`: `NONE`, `ACTIVE`, `VERIFIED`, `EXPIRED`, `LOCKED` (3 wrong tries) or `REPLACED` (a newer code was sent, or the account changed). `triesLeft` only while `ACTIVE`. `nextCodeAllowedAt` is `null` when a code can be sent now; otherwise disable **Send code** until then.
- **Send a code:** `POST /api/admin/payment/mentor/{mentorUserId}/payout-account/otp`
  - **Body:** `{ "comment": "Mentor called support, wants payouts today" }` (required, 5–500 chars, kept in the audit log).
  - **Response `200 OK`:** the status above; `message` is "Code sent to the mentor's e-mail as***@gmail.com".
  - **Errors:** `409` account not `PENDING` / no account / no e-mail; `429` too soon or 3 codes already sent (message says when the next is allowed); `503` the e-mail could not be sent (does not count towards the limit).
- **Enter the code:** `POST /api/admin/payment/mentor/{mentorUserId}/payout-account/otp/verify`
  - **Body:** `{ "otp": "482913" }`
  - **Response `200 OK`:** `AdminPayoutAccountDTO` with `verificationStatus: "VERIFIED"`; payouts can start at once. The mentor gets the usual in-app "account verified" notice.
  - **Errors (`400`):** "Wrong code. 2 tries left." / "...1 try left." / "Wrong code. Too many wrong tries: this code is now blocked. Send a new code." / "This code has expired. Send a new code." / "There is no active code for this mentor. Send a new code." **`409`** when the mentor changed the account after the code was sent.
- **Audit log:** `PAYOUT_ACCOUNT_OTP_SENT` (with the comment), `PAYOUT_ACCOUNT_VERIFIED_BY_OTP`, `PAYOUT_ACCOUNT_OTP_LOCKED`.

#### 66a. Reject a Payout Account Manually
- **Endpoint:** `POST /api/admin/payment/payout-accounts/{accountId}/reject`
- **Request Body (`RejectPayoutAccountRequestDTO`):**
  ```json
  {
    "reason": "Account holder name does not match PAN or JobSifarish profile"
  }
  ```
  - `reason`: `@NotBlank`, max `300` characters.
- **Side Effects:** Rejects a `PENDING` account (`409` if already `VERIFIED` or `FAILED`), sets `verificationStatus = "FAILED"`, `isPrimary = false`, records `PaymentAuditLogDO` & `AdminAuditLogDO`, and triggers mentor in-app notification + failure email.
- **Response `200 OK`:** `AdminPayoutAccountDTO`.

#### 67. List Mentors with Pending Dues
- **Endpoint:** `GET /api/admin/payment/dues`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Response `200 OK`:** Paginated `List<MentorDueItemDTO>` (`mentorUserId`, `numericId`, `fullName`, `email`, `pendingDuesAmount`, `bookingCooldownUntil`, `cooldownActive`).

#### 68. Get Mentor Wallet Dues & Ledger History
- **Endpoint:** `GET /api/admin/payment/mentor/{mentorUserId}/wallet`
- **Query Params:** `pageNo` (default `1`), `noOfRecords` (default `20`).
- **Response `200 OK` (`MentorWalletSummaryDTO`):** Includes `pendingDuesAmount`, `cooldownActive`, `payoutAccountVerificationStatus`, and `ledgerEntries` (`id`, `sessionId`, `paymentId`, `entryType`, `signedAmount`, `description`, `settled`, `createdAt`, `settledAt`).

#### 69. Waive Mentor Pending Dues (Full or Partial)
- **Endpoint:** `POST /api/admin/payment/mentor/{mentorUserId}/waive-dues`
- **Request Body (`WaiveDuesRequestDTO`):**
  ```json
  {
    "amount": 250.0,
    "remarks": "First-time late cancellation courtesy waiver"
  }
  ```
  - `amount`: optional (`>= 0.01`); **pass `null` or omit to waive full outstanding dues**.
  - `remarks`: `@NotBlank`, max 500.
- **Response `200 OK`:** Updated `MentorWalletSummaryDTO` (`409` if mentor has 0 dues).

---

### Module L: Admin Audit Logs

#### 70. Search Admin Audit Trail
- **Endpoint:** `GET /api/admin/audit-logs`
- **Access:** `ADMIN` only (`@IsAdmin`)
- **Query Params:**
  - `targetType` (optional) — `USER`, `ADMIN_ACCOUNT`, `MENTOR_VERIFICATION`, `SESSION`, `PAYMENT`, `PLATFORM_SETTING`, `USER_REPORT`, `MENTOR_WALLET`, `CANCELLATION_STRIKE`, `JOB`, `JOB_REPORT`, `CONVERSATION`, `CONTACT_US`
  - `targetId` (optional) — exact target ID string
  - `adminEmail` (optional) — actor email
  - `action` (optional) — e.g. `PAYOUT_DISBURSED`, `PAYOUT_ACCOUNT_REJECTED_MANUALLY`, `CONTACT_US_REPLIED`, `STAFF_ROLE_CHANGED`, `PRIVATE_MESSAGES_VIEWED`, `MENTOR_APPROVED`
  - `pageNo` (default `1`), `noOfRecords` (default `20`)
- **Response `200 OK`:** Paginated `List<AuditLogItemDTO>` (`id`, `adminUserId`, `adminEmail`, `adminRole`, `action`, `targetType`, `targetId`, `beforeState`, `afterState`, `remarks`, `ipAddress`, `createdAt`), sorted newest first.

---

### Module M: Contact Us Support Inquiries

#### 71. List Contact Us Inquiries
- **Endpoint:** `GET /api/admin/contact-us`
- **Access:** `@IsSupport` (`ADMIN`, `OPERATIONS`, `COMPLIANCE`, `SUPPORT`)
- **Query Params:**
  - `query` (optional) — keyword matching submitter `fullName`, `emailAddress`, `contactNo`, `subject`, or `query`
  - `replied` (optional) — `true` (has ≥ 1 reply) or `false` (unreplied)
  - `pageNo` (default `1`), `noOfRecords` (default `20`)
- **Response `200 OK`:** Paginated `List<ContactUsSummaryDTO>` (`inquiryId`, `fullName`, `emailAddress`, `contactNo`, `subject`, `query`, `createTime`, `replied`, `replyCount`, `latestReplyTime`), ordered newest first.

#### 72. Get Contact Us Inquiry Detail & Replies
- **Endpoint:** `GET /api/admin/contact-us/{id}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `ContactUsDetailDTO` (all inquiry fields plus chronological `replies[]` with `replyId`, `replyMessage`, `replyTime`). Returns `404` if missing.

#### 73. Reply to a Contact Us Inquiry
- **Endpoint:** `POST /api/admin/contact-us/{id}/reply`
- **Access:** `@IsSupport` (`ADMIN`, `OPERATIONS`, `COMPLIANCE`, `SUPPORT`; `FINANCE` receives `403`)
- **Request Body (`ContactUsReplyRequestDTO`):**
  ```json
  {
    "subject": "Re: Enterprise Mentorship Partnership",
    "replyMessage": "Hi Aarav, our partnerships team has scheduled a call for tomorrow at 3 PM IST."
  }
  ```
  - `subject`: optional (max `200` chars; defaults to `"Re: <inquiry subject>"`).
  - `replyMessage`: `@NotBlank`, max `2000` chars.
- **Side Effects:** Persists `ContactUsReplyDO`, dispatches HTML email from `contactus.jobsifarish@gmail.com` when SMTP is configured, and records `CONTACT_US_REPLIED` in `AdminAuditLogDO`.
- **Response `200 OK`:** Updated `ContactUsDetailDTO` plus `emailSent` (`true`/`false`, only on this response). The reply is saved even when the email fails. `message` is `"Reply saved and emailed"` or `"Reply saved, but the email could not be sent. Please contact the person another way"`: when `emailSent` is `false`, show a warning, not a success toast. `404` if the inquiry is not found.

### Module N: Portal Testimonials

Users post one testimonial of the portal each (user backend, `/api/testimonial`). They cannot change it freely: they
send an edit request, staff approve or reject it here, and one approval allows one edit. The user backend calculates
a sentiment score on every post and edit; it is shown only here.

`{reviewId}` accepts the hashed `reviewId` returned by these endpoints (the same one the public user API shows) or the
raw numeric ID.

**`TestimonialAdminDTO`** (returned by every endpoint below except delete):
```json
{
  "reviewId": "…", "rating": 1, "title": "Changed my mind", "comment": "Worst experience, total waste of time",
  "createdAt": 1765350000000, "updatedAt": 1765400000000,
  "authorUserId": "…", "authorFullName": "Asha Rao", "authorEmail": "asha@example.com", "authorBlocked": false,
  "visible": true, "hiddenReason": null, "hiddenAt": null,
  "editStatus": "REQUESTED", "editRequestReason": "Fix a typo", "editRequestedAt": 1765360000000,
  "editAdminRemarks": null, "editReviewedAt": null, "editCount": 1,
  "sentimentScore": -0.84, "sentimentLabel": "NEGATIVE", "sentimentMismatch": false
}
```
- `editStatus`: `NONE` (locked), `REQUESTED` (waiting for staff), `APPROVED` (author may edit once), `REJECTED`.
- `sentimentScore`: `-1.0` (very negative) to `+1.0` (very positive); `sentimentLabel`: `NEGATIVE`, `NEUTRAL`, `POSITIVE`.
  Older rows may have no sentiment (`null`).
- `sentimentMismatch: true`: stars and text disagree (e.g. 5 stars with negative text). Often spam or sarcasm: worth a look.
- `authorUserId` works with the platform-user endpoints (Module C), e.g. to block an abusive author.

#### 74. List Testimonials
- **Endpoint:** `GET /api/admin/testimonial`
- **Access:** `@IsSupport` (`ADMIN`, `OPERATIONS`, `COMPLIANCE`, `SUPPORT`)
- **Query Params (all optional):**
  - `query`: keyword in title, text, author name or email
  - `visible`: `true` / `false`
  - `editStatus`: `NONE`, `REQUESTED`, `APPROVED`, `REJECTED`
  - `sentiment`: `NEGATIVE`, `NEUTRAL`, `POSITIVE`
  - `rating`: `1` to `5` (`400` otherwise)
  - `mismatch`: `true` = stars and text disagree
  - `pageNo` (default `1`), `noOfRecords` (default `20`)
- **Order:** newest first. With `editStatus=REQUESTED`, the **oldest request first**, so none waits forever.
- **Response `200 OK`:** paginated `List<TestimonialAdminDTO>`.
- **Suggested tabs:** "Edit requests" (`editStatus=REQUESTED`), "Negative" (`sentiment=NEGATIVE`), "Suspicious" (`mismatch=true`), "Hidden" (`visible=false`).

#### 75. Get a Testimonial
- **Endpoint:** `GET /api/admin/testimonial/{reviewId}`
- **Access:** `@IsSupport`
- **Response `200 OK`:** `TestimonialAdminDTO`; `404` if not found.

#### 76. Hide or Show a Testimonial
- **Endpoint:** `PATCH /api/admin/testimonial/{reviewId}/visibility`
- **Access:** `@IsStaff` (`ADMIN`, `OPERATIONS`, `COMPLIANCE`; `SUPPORT` gets `403`)
- **Request Body:**
  ```json
  { "visible": false, "reason": "Contains a phone number" }
  ```
  - `visible`: required. `false` hides it from the public dashboard; `true` shows it again.
  - `reason`: required when hiding (max `300` chars). **The author sees it** in their app.
- **Responses:** `200` updated DTO; `400` missing `visible` or hiding without a reason; `409` already in that state; `404` not found.
- **Audit:** `TESTIMONIAL_HIDDEN` / `TESTIMONIAL_SHOWN`.
- Hiding keeps the testimonial, so the author cannot post another one.

#### 77. Approve or Reject an Edit Request
- **Endpoint:** `PATCH /api/admin/testimonial/{reviewId}/edit-request`
- **Access:** `@IsStaff`
- **Request Body:**
  ```json
  { "approve": false, "remarks": "Changing a rating after a session dispute is not allowed" }
  ```
  - `approve`: required.
  - `remarks`: max `300` chars; **required when rejecting**. The author sees it.
- **Effect:** approve → `APPROVED` (the author may edit once; after the edit it locks again as `NONE`). Reject → `REJECTED` (the author may ask again).
- **Responses:** `200` updated DTO; `400` reject without remarks; `409` no pending request (`editStatus` is not `REQUESTED`); `404` not found.
- **Audit:** `TESTIMONIAL_EDIT_APPROVED` / `TESTIMONIAL_EDIT_REJECTED`.

#### 78. Delete a Testimonial
- **Endpoint:** `DELETE /api/admin/testimonial/{reviewId}?reason=Spam`
- **Access:** `@IsAdmin` (`ADMIN` only)
- **Query Param:** `reason` (required, audit log).
- **Effect:** removes it permanently; the author may then post a new one (block the author for repeated abuse). The audit entry keeps the deleted content.
- **Responses:** `200` `"Testimonial deleted"`; `400` missing or blank reason; `404` not found.
- **Audit:** `TESTIMONIAL_DELETED`.

---

### Module O: User Analytics (who joined, who is active, how long they stay)
All under `/api/admin/analytics`, read-only. Periods work like the payment reports (45.1): `period` (`TODAY` … `ALL`, `CUSTOM`) or `from` + `to` as a date or `yyyy-MM-ddTHH:mm` (Indian time). Chart `buckets` are oldest first, with zeros for empty points; `groupBy` = `HOUR`, `DAY`, `WEEK`, `MONTH`, `YEAR` (at most 400 points).

**Where the data comes from**
- **Joined:** the sign-up time of the account.
- **Last seen (`lastActiveAt`):** the user backend updates it on any signed-in request, at most every 5 minutes. For users with nothing recorded yet (before this release), the last login is used.
- **Time on site:** the website sends a signal once a minute while a page is open and visible (see the user backend guide). Each signal adds one minute, kept per user per day (Indian time). So it exists only **from the day this release is live**, and a range with a time is widened to whole days. `HOUR` charts are not available for it.
- **Active / inactive:** active = seen in the last `activeWithinDays` days (default 30). `NEVER_RETURNED` = never seen more than 24 hours after signing up (also counted as inactive).

#### O1. Platform Overview of Any Period
- **Endpoint:** `GET /api/admin/analytics/overview?period=MONTH` (default `MONTH`; e.g. `?from=2026-12-01T09:00&to=2026-12-01T18:00`)
- **Access:** any staff (`@IsAnyStaff`); `payments` only for `ADMIN` and `FINANCE` (left out for others).
- **Response `200 OK` (`PlatformOverviewDTO`):**
  ```json
  {
    "period": { "period": "MONTH", "from": "2026-12-01", "to": "2026-12-18" },
    "users": { "newUsers": 42, "activeUsers": 310, "minutesOnSite": 18450, "timeOnSite": "307 h 30 min", "mentorRequests": 6, "mentorsApproved": 4 },
    "jobs": { "jobsPosted": 18, "applications": 95 },
    "sessions": { "booked": 30, "completed": 21, "cancelled": 3 },
    "safety": { "userReports": 2, "jobReports": 1, "paymentDisputes": 0, "contactRequests": 7, "testimonials": 5 },
    "payments": { "period": {}, "outcomes": [], "totals": {}, "byOutcome": {} }
  }
  ```
  - `sessions.booked` = requests created in the period; `completed` = completed sessions scheduled in it; `cancelled` = cancelled in it. `mentorsApproved` = approved in the period. `payments` = the same object as 45.2.

#### O2. User Counts (with all the list filters)
- **Endpoint:** `GET /api/admin/analytics/users/summary`
- **Access:** any staff.
- **Query Params:** the same as `GET /api/admin/platform-users` (13): `query`, `role`, `status`, `mentorVerified`, `emailVerified` and all the analysis filters (`joinedFrom`, `activity`, `city`, `userType`, `memberForMinDays`, …).
- **Response `200 OK` (`UserCountsDTO`):**
  ```json
  {
    "total": 1250, "active": 610, "inactive": 640, "neverReturned": 180, "activeWithinDays": 30,
    "blocked": 4, "deleted": 11, "mentors": 85, "learners": 1165, "emailVerified": 1190, "googleAccounts": 700,
    "paid": 230, "bookedSession": 260,
    "memberFor": { "UNDER_1_MONTH": 42, "1_TO_3_MONTHS": 110, "3_TO_6_MONTHS": 200, "6_TO_12_MONTHS": 380, "OVER_1_YEAR": 518 }
  }
  ```
  Example: "how many mentors from Maharashtra joined this year and are still active?" → `?userType=MENTOR&state=Maharashtra&joinedFrom=2026-01-01&activity=ACTIVE`. Click a number to open the list (13) with the same filters.

#### O3. New Users (sign-ups)
- **Endpoint:** `GET /api/admin/analytics/users/signups?period=LAST_30_DAYS&groupBy=DAY` (default: last 30 days by day; `groupBy=HOUR` for one day, e.g. `?period=TODAY&groupBy=HOUR`)
- **Access:** any staff.
- **Response `200 OK` (`SignupReportDTO`):** `{ "period", "groupBy", "newUsers", "emailVerified", "googleAccounts", "becameMentors", "activeNow", "neverReturned", "byState": {"Maharashtra": 12, "Not given": 3}, "byCity": {...}, "buckets": [ { "label", "from", "to", "count" } ] }`. `becameMentors` / `activeNow` (seen in the last 30 days) / `neverReturned` describe the new users of the period as they are today. `byState` / `byCity`: top 10.

#### O4. Time on Site, Whole Platform
- **Endpoint:** `GET /api/admin/analytics/usage?period=LAST_30_DAYS&groupBy=DAY` (`DAY`, `WEEK`, `MONTH`, `YEAR`; `HOUR` → `400`)
- **Access:** any staff.
- **Response `200 OK` (`UsageReportDTO`):** `{ "period", "groupBy", "totalMinutes": 18450, "totalTime": "307 h 30 min", "activeUsers": 310, "activeUserDays": 1900, "avgMinutesPerUser": 59.5, "avgMinutesPerActiveDay": 9.7, "buckets": [ { "label", "from", "to", "minutes", "time", "activeUsers" } ] }`. `activeUsers` = different users who used the site (per point and in total). `avgMinutesPerActiveDay` = average time per user on a day they came.

#### O5. Users by Time on Site
- **Endpoint:** `GET /api/admin/analytics/usage/users?period=LAST_30_DAYS&sortBy=MINUTES&pageNo=1&noOfRecords=20`
- **Access:** `ADMIN`, `OPERATIONS`, `COMPLIANCE`, `SUPPORT` (`@IsSupport`, shows names and e-mails).
- **Query Params:** period / `from` + `to`; `sortBy` = `MINUTES` (default), `DAYS`, `AVG_PER_DAY`, `LAST_ACTIVE` (most first); `query` searches name and e-mail.
- **Response `200 OK`:** paginated `UserUsageRowDTO`: `{ "userId", "numericId", "fullName", "email", "mentor", "minutes": 260, "time": "4 h 20 min", "daysActive": 12, "avgMinutesPerActiveDay": 21.7, "firstSeenAt", "lastActiveAt", "joinedAt", "memberFor": "1 year 2 months" }`. Only users who used the site in the period.

#### O6. One User's Time on Site
- **Endpoint:** `GET /api/admin/analytics/users/{userId}/usage?period=LAST_30_DAYS&groupBy=DAY`
- **Access:** `@IsSupport`. **Path:** `userId` (HashID, numeric or e-mail; unknown → `404`).
- **Response `200 OK`:** `UsageReportDTO` (as O4) with `userId` set. Show it on the 360° profile next to `memberFor` and `lastActiveAt`.

#### O7. Download Users as CSV
- **Endpoint:** `GET /api/admin/analytics/users/export.csv` (same filters as O2)
- **Access:** **`ADMIN` only** (contains e-mails and phone numbers). Audited as `USER_REPORT_EXPORTED`. Up to 50,000 rows (`400` otherwise: add filters).
- **File:** `jobsifarish-users_2026-12-18.csv`, UTF-8 with BOM (opens correctly in Excel). Columns: User ID, Name, Email, Phone, Role, City, State, Country, Gender, Mentor, Email verified, Google account, Joined on (IST), Member for, Last active (IST), Days since active, Activity (last N days: Active / Inactive / Never returned), Time on site, last N days (minutes), Blocked, Deleted. N = `activeWithinDays` (default 30).

---

## 5. End-to-End Frontend Workflows

### Workflow 1: Releasing a Mentor Payout
1. Load `GET /api/admin/payment/payouts/eligible` → render payout queue table.
2. Admin clicks **Verify & Pay** on row (`paymentId` numeric):
   - Call `GET /api/admin/payment/payouts/{paymentId}/verify`.
   - Show `gatewayStatus`, `gatewayAmount`, `recordedAmount`, `expectedNetPayout`, `amountMatches`, and `blockers[]`.
   - If `eligibleForPayout === false`, block disbursement and display `blockers`.
3. Finance operator transfers money via bank/UPI externally, enters transfer reference & method (`BANK_TRANSFER` | `UPI`), and submits `POST /api/admin/payment/payouts/{paymentId}/disburse`.
4. Refresh queue (`eligible`) and optionally show `GET /api/admin/payment/transactions/{paymentId}/audit-logs`.

### Workflow 2: Payout Account Problems (no bank check)
0. Nothing is required: a mentor's new bank/UPI account becomes `VERIFIED` by itself 24 hours after it is added, unless staff reject it. The mentor is responsible for correct details. Use this flow only when a mentor reports a problem (for example "I didn't add this account").
1. Load `GET /api/admin/payment/payout-accounts?status=PENDING` (or `/payout-accounts/pending`).
2. (`bankNameMatchesProfile` is empty: there is no bank check.)
3. Operator clicks **Inspect KYC**:
   - Call `GET /api/admin/payment/payout-accounts/{accountId}` (stores no cache; returns `fullDetails` automatically if `PENDING`/`FAILED`).
   - Display unmasked bank account, IFSC, UPI, PAN strictly in transient component state (clear on modal unmount!).
4. If already `VERIFIED` and support needs to re-check bank details, prompt for a ≥10-char reason modal → call `POST /api/admin/payment/payout-accounts/{accountId}/reveal`.
5. Click **Confirm now** (ends the 24-hour wait; payouts can start at once) → `POST /api/admin/payment/payout-accounts/{accountId}/verify`, OR **Reject Account** with mandatory reason (≤300 chars) → `POST /api/admin/payment/payout-accounts/{accountId}/reject`.
6. Or **Confirm by phone** (section 66b): show `mentorPhone` from `GET .../mentor/{mentorUserId}/payout-account/otp`, ask for a comment, **Send code**, call the mentor, type the code they read out → **Verify**. Show `triesLeft`, the expiry countdown and `nextCodeAllowedAt`.

### Workflow 3: Unified Dispute Triage
1. Dashboard/badge calls `GET /api/admin/disputes/counts`.
2. Staff opens Dispute Queue → `GET /api/admin/disputes?type=ALL&status=OPEN`.
3. Depending on `item.type`:
   - `USER_REPORT` → open `item.detailEndpoint` (`/reports/{id}`), decide via `item.decisionEndpoint` (`PATCH /reports/{id}/decision`).
   - `JOB_REPORT` → open `item.detailEndpoint` (`/job-reports/{id}`), decide via `item.decisionEndpoint` (`PATCH /job-reports/{id}/decision`).
   - `SESSION_PAYMENT` → visible to `ADMIN`/`FINANCE`; open `item.detailEndpoint` (`/payment/transactions/{id}`), decide via `item.decisionEndpoint` (`POST /payment/disputes/{id}/resolve`).

---

## 6. Frontend Implementation & QA Testing Checklist

Use this checklist to verify that **every backend endpoint is wired in the UI** and tested against a running backend (`mvn spring-boot:run` on port `8080`):

### Auth, Profile & RBAC
- [ ] `POST /api/admin/auth/login` — saves `authorizationToken`, `refreshToken`, `role`; handles `401` & `429` lockout message
- [ ] `POST /api/admin/auth/refresh` — automatic 401 interceptor with single-flight lock + **saves rotated `refreshToken`**
- [ ] `POST /api/admin/auth/logout` — clears local session even if backend returns `401`
- [ ] `POST /api/admin/auth/change-password` — enforces 12+ char complexity client-side; forces re-login on success
- [ ] `GET /api/admin/profile` & `PUT /api/admin/profile` — never sends `role`/`isBlocked`/`isMentorVerified`
- [ ] Role-based route guards & navigation hiding for `ADMIN`, `FINANCE`, `OPERATIONS`, `SUPPORT`, `COMPLIANCE`

### Dashboard & Audit
- [ ] `GET /api/admin/dashboard/metrics` — gracefully hides money KPI cards when `FINANCE`/`ADMIN` fields are `null`
- [ ] `GET /api/admin/audit-logs` (`ADMIN` only) — filterable by `targetType`, `targetId`, `adminEmail`, `action`

### Staff Governance (`ADMIN` only)
- [ ] `POST /api/admin/auth/signup` — role dropdown has all 5 internal roles (`ADMIN`, `FINANCE`, `OPERATIONS`, `SUPPORT`, `COMPLIANCE`)
- [ ] `GET /api/admin/staff` — filters by `role`, `status`, `sortBy`, `sortDir`
- [ ] `GET /api/admin/staff/{staffId}` — full staff profile (department, designation, employeeCode, educations, experiences)
- [ ] `PATCH /api/admin/staff/{staffId}/status` — block/unblock/delete/restore with mandatory `remarks`
- [ ] `PATCH /api/admin/staff/{staffId}/role` — role switch modal with mandatory `remarks`

### Platform Users, Strikes & Moderation
- [ ] `GET /api/admin/platform-users` — search + `role`/`status`/`mentorVerified`/`emailVerified` filters
- [ ] `GET /api/admin/platform-users/{userId}` — 360° profile modal/page
- [ ] `PATCH /api/admin/platform-users/{userId}/status` — block/unblock (`@IsStaff`), delete/restore (`ADMIN` only)
- [ ] `DELETE /api/admin/platform-users/{userId}?remarks=...` & `PATCH .../restore` (`ADMIN` only)
- [ ] `PUT /api/admin/platform-users/{userId}/profile` (`ADMIN` only)
- [ ] `GET /api/admin/platform-users/{userId}/strikes` & `POST .../clear-cooldown` (`ADMIN` only for clear)

### Mentor Verifications
- [ ] `GET /api/admin/mentor/verifications` & `GET .../by-user/{userIdOrEmail}`
- [ ] `GET /api/admin/mentor/verifications/{requestId}` — uses `requestId`, NOT `userId`
- [ ] `PATCH /api/admin/mentor/verifications/{requestId}` — approve (with optional custom commission `0–50%`) or reject (remarks mandatory)
- [ ] `POST /api/admin/mentor/verifications/{requestId}/revoke` (`ADMIN` only)

### Reports, Jobs & Sessions
- [ ] `GET /api/admin/reports`, `GET /api/admin/reports/{reportId}`, `PATCH /api/admin/reports/{reportId}/decision`
- [ ] `GET /api/admin/jobs`, `GET /api/admin/jobs/{jobId}`, `GET /api/admin/jobs/{jobId}/applicants`, `GET /api/admin/jobs/applications`, `PATCH /api/admin/jobs/{jobId}/status`
- [ ] `GET /api/admin/job-reports`, `GET /api/admin/job-reports/{reportId}`, `PATCH /api/admin/job-reports/{reportId}/decision`
- [ ] `GET /api/admin/sessions`, `GET /api/admin/sessions/{sessionId}`, `PATCH /api/admin/sessions/{sessionId}/status` (`ADMIN` only)

### Contact Us Support, Unified Disputes & Investigative Chat
- [ ] `GET /api/admin/contact-us`, `GET /api/admin/contact-us/{id}` (`@IsSupport`), `POST /api/admin/contact-us/{id}/reply` (`@IsSupport`); warn when `data.emailSent` is `false`
- [ ] Testimonials: list with each filter (`editStatus=REQUESTED`, `sentiment`, `mismatch`, `visible`); hide needs a reason; approve and reject (reject needs remarks); delete is `ADMIN` only and needs a reason; `SUPPORT` gets `403` on changes
- [ ] `GET /api/admin/disputes` & `GET /api/admin/disputes/counts`
- [ ] `GET /api/admin/messages` (`ADMIN` & `COMPLIANCE` only) — requires `conversationId` OR `userA`+`userB`, plus `reason` (≥ 10 chars)

### Payments, Payouts, KYC, Settings & Dues (`ADMIN` & `FINANCE` only)
- [ ] `GET /api/admin/payment/overview` (or `/summary`)
- [ ] `GET /api/admin/payment/transactions` & `GET .../transactions/{paymentId}`
- [ ] `GET /api/admin/payment/transactions/{paymentId}/audit-logs`
- [ ] `POST /api/admin/payment/transactions/{paymentId}/refund` & `POST .../reconcile-refund`
- [ ] `GET /api/admin/payment/payouts/eligible`, `GET .../verify`, `POST .../disburse`, `POST .../requeue`
- [ ] `GET /api/admin/payment/disputes` & `POST .../disputes/{paymentId}/resolve`
- [ ] `GET /api/admin/payment/gateway-fees?from=YYYY-MM-DD&to=YYYY-MM-DD`
- [ ] `GET` & `PUT /api/admin/payment/commission` + `GET` & `PUT /api/admin/payment/mentor/{mentorUserId}/commission`
- [ ] `GET` & `PUT /api/admin/payment/settings`
- [ ] `GET /api/admin/payment/payout-accounts/pending`, `GET /payout-accounts?status=...`, `GET /mentor/{mentorUserId}/payout-account`
- [ ] `GET /api/admin/payment/payout-accounts/{accountId}`, `POST .../reveal` (min 10-char reason; no local caching!), `POST .../verify`, `POST .../reject`
- [ ] `GET /api/admin/payment/dues`, `GET /mentor/{mentorUserId}/wallet`, `POST /mentor/{mentorUserId}/waive-dues`
