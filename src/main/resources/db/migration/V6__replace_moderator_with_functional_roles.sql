-- =====================================================================================
-- JobSifarish-Admin v2.4.0: Replace generic MODERATOR role with functional working roles
-- (ADMIN, FINANCE, OPERATIONS, SUPPORT, COMPLIANCE)
-- =====================================================================================

ALTER TABLE IF EXISTS public.admin_user_model
    DROP CONSTRAINT IF EXISTS chk_admin_user_role;

UPDATE public.admin_user_model
SET role = 'OPERATIONS'
WHERE UPPER(TRIM(role)) IN ('MODERATOR', 'ROLE_MODERATOR');

ALTER TABLE IF EXISTS public.admin_user_model
    ADD CONSTRAINT chk_admin_user_role
    CHECK (role IN ('ADMIN', 'FINANCE', 'OPERATIONS', 'SUPPORT', 'COMPLIANCE'));
