-- =====================================================================================
-- JobSifarish-Admin schema changes (applied by Flyway, history in admin_flyway_schema_history)
-- Idempotent: safe on a database where Hibernate "update" already created some of these.
-- Only ADDS objects; never drops or rewrites tables owned by the user application.
-- =====================================================================================

-- 1. Immutable audit trail of every administrative action ------------------------------
CREATE TABLE IF NOT EXISTS admin_audit_log (
    id              BIGSERIAL PRIMARY KEY,
    admin_user_id   BIGINT,
    admin_email     VARCHAR(255) NOT NULL,
    admin_role      VARCHAR(30),
    action          VARCHAR(80)  NOT NULL,
    target_type     VARCHAR(50)  NOT NULL,
    target_id       VARCHAR(100),
    before_state    TEXT,
    after_state     TEXT,
    remarks         VARCHAR(2000),
    ip_address      VARCHAR(64),
    created_at      BIGINT       NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_target  ON admin_audit_log (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_audit_admin   ON admin_audit_log (admin_email);
CREATE INDEX IF NOT EXISTS idx_audit_created ON admin_audit_log (created_at);

-- 2. Gateway refund + verified payout bookkeeping on payments -------------------------------
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_id            VARCHAR(100);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_amount        DOUBLE PRECISION;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refund_requested_at  BIGINT;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS refunded_at          BIGINT;
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_method        VARCHAR(30);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_approved_by   VARCHAR(255);
ALTER TABLE IF EXISTS paymentdo ADD COLUMN IF NOT EXISTS payout_remarks       VARCHAR(1000);

-- 3. Moderation state for job reports (previously not reviewable at all) --------------------
ALTER TABLE IF EXISTS job_reportdo ADD COLUMN IF NOT EXISTS status             VARCHAR(30) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE IF EXISTS job_reportdo ADD COLUMN IF NOT EXISTS resolution_action  VARCHAR(50);
ALTER TABLE IF EXISTS job_reportdo ADD COLUMN IF NOT EXISTS resolution_remarks VARCHAR(2000);
ALTER TABLE IF EXISTS job_reportdo ADD COLUMN IF NOT EXISTS resolved_by        VARCHAR(255);
ALTER TABLE IF EXISTS job_reportdo ADD COLUMN IF NOT EXISTS resolved_time      BIGINT;

-- 4. Indexes for the admin queues (only when the shared tables already exist) ---------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'paymentdo') THEN
        CREATE INDEX IF NOT EXISTS idx_payment_receiving_status ON paymentdo (payment_receiving_status);
        CREATE INDEX IF NOT EXISTS idx_payment_dispute_status   ON paymentdo (dispute_status);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'job_reportdo') THEN
        CREATE INDEX IF NOT EXISTS idx_job_report_status ON job_reportdo (status);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'report_userdo') THEN
        CREATE INDEX IF NOT EXISTS idx_report_user_status ON report_userdo (status);
    END IF;
END $$;
