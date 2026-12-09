-- =====================================================================================
-- JobSifarish-Admin v2.3.0: JWT Token Version Revocation & FINANCE Staff Role Support
-- =====================================================================================

ALTER TABLE IF EXISTS public.admin_user_model
    ADD COLUMN IF NOT EXISTS token_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS public.admin_user_model
    DROP CONSTRAINT IF EXISTS chk_admin_user_role;

ALTER TABLE IF EXISTS public.admin_user_model
    ADD CONSTRAINT chk_admin_user_role CHECK (role IN ('ADMIN', 'MODERATOR', 'FINANCE'));
