-- =====================================================================================
-- JobSifarish-Admin v2.1.0 schema alignment with JobSifarish v2.1.0
-- Idempotent: safe on databases where Hibernate "update" or user-app migrations already created them.
-- Only ADDS columns, tables, and indexes; never drops or mutates user-app tables destructively.
-- =====================================================================================

-- 1. PaymentDO v2.1.0 itemized checkout, multi-gateway, retry & refund tracking columns
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS session_base_amount            DOUBLE PRECISION;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS learner_gateway_charge         DOUBLE PRECISION DEFAULT 0.0;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS gateway_fee_percentage         DOUBLE PRECISION DEFAULT 2.36;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS mentor_gateway_charge_deduction DOUBLE PRECISION DEFAULT 0.0;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payment_gateway                VARCHAR(30) DEFAULT 'RAZORPAY';
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_attempt_count           INTEGER DEFAULT 0;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_failure_reason          VARCHAR(500);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_idempotency_key         VARCHAR(100);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_status                  VARCHAR(30) DEFAULT 'NONE';
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_reason                  VARCHAR(500);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_initiated_at            BIGINT;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_completed_at            BIGINT;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS platform_cancellation_fee      DOUBLE PRECISION DEFAULT 0.0;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS mentor_compensation_amount     DOUBLE PRECISION DEFAULT 0.0;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS cancelled_by_role              VARCHAR(30);

-- 2. LiveSessionDO v2.1.0 reschedule lock, attendance & cancellation columns
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS original_scheduled_start_time BIGINT;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS reschedule_count              INTEGER DEFAULT 0;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS cancelled_by_user_id          BIGINT;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS cancelled_at                  BIGINT;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS effective_cancel_penalty_pct  DOUBLE PRECISION;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS payment_order_created_at      BIGINT;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS mentor_joined_at              BIGINT;
ALTER TABLE IF EXISTS live_session_list ADD COLUMN IF NOT EXISTS learner_joined_at             BIGINT;

-- 3. UserDO v2.1.0 strike cooldown & mentor wallet pending dues
ALTER TABLE IF EXISTS userdo ADD COLUMN IF NOT EXISTS booking_cooldown_until BIGINT;
ALTER TABLE IF EXISTS userdo ADD COLUMN IF NOT EXISTS pending_dues_amount    DOUBLE PRECISION DEFAULT 0.0;

-- 4. ReportUserDO session linkage for automatic escrow freeze
ALTER TABLE IF EXISTS report_userdo ADD COLUMN IF NOT EXISTS live_session_id BIGINT;

-- 5. Mentor Payout Accounts (KYC + encrypted bank / UPI details)
CREATE TABLE IF NOT EXISTS mentor_payout_accounts (
    id                            BIGSERIAL PRIMARY KEY,
    user_id                       BIGINT       NOT NULL,
    account_holder_name           VARCHAR(200) NOT NULL,
    payout_mode                   VARCHAR(30)  NOT NULL,
    bank_account_number_encrypted VARCHAR(500),
    masked_account_number         VARCHAR(50),
    ifsc_code                     VARCHAR(20),
    upi_id                        VARCHAR(150),
    pan_number                    VARCHAR(20),
    razorpay_contact_id           VARCHAR(100),
    razorpay_fund_account_id      VARCHAR(100),
    paytm_beneficiary_id          VARCHAR(100),
    verification_status           VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    is_primary                    BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at                    BIGINT       NOT NULL,
    updated_at                    BIGINT
);
CREATE INDEX IF NOT EXISTS idx_mpa_user   ON mentor_payout_accounts (user_id);
CREATE INDEX IF NOT EXISTS idx_mpa_status ON mentor_payout_accounts (verification_status);

-- 6. Mentor Wallet Ledger (penalties, gateway fee recovery, compensation credits, waivers)
CREATE TABLE IF NOT EXISTS mentor_wallet_ledger (
    id              BIGSERIAL PRIMARY KEY,
    mentor_user_id  BIGINT           NOT NULL,
    session_id      BIGINT,
    payment_id      BIGINT,
    entry_type      VARCHAR(50)      NOT NULL,
    signed_amount   DOUBLE PRECISION NOT NULL,
    description     VARCHAR(500),
    settled         BOOLEAN          NOT NULL DEFAULT FALSE,
    created_at      BIGINT           NOT NULL,
    settled_at      BIGINT
);
CREATE INDEX IF NOT EXISTS idx_mwl_mentor  ON mentor_wallet_ledger (mentor_user_id);
CREATE INDEX IF NOT EXISTS idx_mwl_session ON mentor_wallet_ledger (session_id);
CREATE INDEX IF NOT EXISTS idx_mwl_settled ON mentor_wallet_ledger (settled);

-- 7. Cancellation Strike Logs (rolling 30-day strike / cooldown governance)
CREATE TABLE IF NOT EXISTS cancellation_strike_logs (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT       NOT NULL,
    session_id     BIGINT,
    actor_role     VARCHAR(30)  NOT NULL,
    strike_reason  VARCHAR(100) NOT NULL,
    strike_weight  INTEGER      NOT NULL DEFAULT 1,
    penalty_amount DOUBLE PRECISION,
    action_taken   VARCHAR(200),
    created_at     BIGINT       NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_csl_user_time ON cancellation_strike_logs (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_csl_session   ON cancellation_strike_logs (session_id);

-- 8. Payment Audit Logs (append-only money lifecycle forensic timeline)
CREATE TABLE IF NOT EXISTS payment_audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    payment_id      BIGINT,
    session_id      BIGINT,
    order_id        VARCHAR(100),
    actor_user_id   BIGINT,
    actor_role      VARCHAR(30),
    event_type      VARCHAR(80) NOT NULL,
    previous_status VARCHAR(60),
    new_status      VARCHAR(60),
    amount          DOUBLE PRECISION,
    details         VARCHAR(1000),
    created_at      BIGINT      NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_pal_payment ON payment_audit_logs (payment_id);
CREATE INDEX IF NOT EXISTS idx_pal_session ON payment_audit_logs (session_id);
CREATE INDEX IF NOT EXISTS idx_pal_order   ON payment_audit_logs (order_id);

-- 9. Conditional indexes on shared tables
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'paymentdo') THEN
        CREATE INDEX IF NOT EXISTS idx_payment_gateway ON paymentdo (payment_gateway);
        CREATE INDEX IF NOT EXISTS idx_payment_refund_status ON paymentdo (refund_status);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'report_userdo') THEN
        CREATE INDEX IF NOT EXISTS idx_report_user_session ON report_userdo (live_session_id);
    END IF;
END $$;
