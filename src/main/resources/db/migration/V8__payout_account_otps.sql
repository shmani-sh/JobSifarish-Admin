-- =====================================================================================
-- JobSifarish-Admin: one-time codes staff send to a mentor to confirm a new payout account by phone.
-- Admin-owned table (the user backend never reads it). Only a BCrypt hash of each code is stored.
-- Idempotent.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS public.payout_account_otps (
    id                BIGSERIAL     PRIMARY KEY,
    account_id        BIGINT        NOT NULL,
    mentor_user_id    BIGINT        NOT NULL,
    code_hash         VARCHAR(100)  NOT NULL,
    status            VARCHAR(20)   NOT NULL,
    attempts          INTEGER       NOT NULL DEFAULT 0,
    comment           VARCHAR(500),
    sent_by_admin_id  BIGINT,
    sent_by_email     VARCHAR(255),
    created_at        BIGINT        NOT NULL,
    expires_at        BIGINT        NOT NULL,
    closed_at         BIGINT,
    verified_by_email VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_pao_mentor_created ON public.payout_account_otps (mentor_user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_pao_account ON public.payout_account_otps (account_id);
