-- =====================================================================================
-- JobSifarish-Admin v2.4.0: Gateway Fees Reconciliation, Payout KYC Review & Stale Dispute Escalation
-- Idempotent PostgreSQL migration for shared public tables.
-- =====================================================================================

ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS dispute_raised_at BIGINT;
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS dispute_escalated_at BIGINT;
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS gateway_fee_actual DOUBLE PRECISION;
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS gateway_tax_actual DOUBLE PRECISION;
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS payment_method VARCHAR(30);
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS international_payment BOOLEAN;
ALTER TABLE IF EXISTS public.paymentdo ADD COLUMN IF NOT EXISTS gateway_fee_checked_at BIGINT;

ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS upi_id_enc VARCHAR(600);
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS pan_number_enc VARCHAR(200);
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS bank_registered_name VARCHAR(200);
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS validation_id VARCHAR(100);
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS verification_note VARCHAR(300);
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS verified_at BIGINT;
ALTER TABLE IF EXISTS public.mentor_payout_accounts ADD COLUMN IF NOT EXISTS payouts_allowed_after BIGINT;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'paymentdo') THEN
        CREATE INDEX IF NOT EXISTS idx_payment_dispute_status ON public.paymentdo (dispute_status);
        CREATE INDEX IF NOT EXISTS idx_payment_fee_checked ON public.paymentdo (gateway_fee_checked_at);
    END IF;
END $$;
