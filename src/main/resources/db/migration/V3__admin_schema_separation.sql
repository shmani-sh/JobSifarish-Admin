-- =====================================================================================
-- JobSifarish-Admin v2.2.0: Admin Tables in Public Schema & Account Timestamps
-- Idempotent migration for PostgreSQL:
--   1. Adds created_at & last_login_at to public.userdo
--   2. Creates public.admin_user_model, public.admin_education_details,
--      public.admin_professional_details, and public.admin_refresh_tokens
--      (public.admin_audit_log already lives in the public schema)
--   3. Copies existing ADMIN / MODERATOR rows from public.userdo
-- =====================================================================================

-- 1. Platform customer timestamps in public.userdo
ALTER TABLE IF EXISTS public.userdo ADD COLUMN IF NOT EXISTS created_at BIGINT;
ALTER TABLE IF EXISTS public.userdo ADD COLUMN IF NOT EXISTS last_login_at BIGINT;

-- 2. Internal admin / employee accounts
CREATE TABLE IF NOT EXISTS public.admin_user_model (
    admin_id                BIGSERIAL PRIMARY KEY,
    employee_code           VARCHAR(50) UNIQUE,
    email_address           VARCHAR(300) NOT NULL UNIQUE,
    full_name               VARCHAR(255) NOT NULL,
    mobile_number           VARCHAR(30) UNIQUE,
    password                VARCHAR(255) NOT NULL,
    role                    VARCHAR(30)  NOT NULL,
    department              VARCHAR(100),
    designation             VARCHAR(150),
    employment_type         VARCHAR(50),
    employment_status       VARCHAR(50)  DEFAULT 'ACTIVE',
    work_location           VARCHAR(150),
    joining_date            BIGINT,
    exit_date               BIGINT,
    reporting_manager_id    BIGINT,
    emergency_contact_name  VARCHAR(150),
    emergency_contact_phone VARCHAR(30),
    profile_image_url       VARCHAR(1000),
    is_active               BOOLEAN      NOT NULL DEFAULT TRUE,
    is_user_blocked         BOOLEAN      NOT NULL DEFAULT FALSE,
    is_deleted              BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at              BIGINT,
    last_login_at           BIGINT,
    created_by_admin_id     BIGINT,
    created_at              BIGINT       NOT NULL,
    updated_by_admin_id     BIGINT,
    updated_at              BIGINT,
    CONSTRAINT chk_admin_user_role CHECK (role IN ('ADMIN', 'MODERATOR'))
);

CREATE INDEX IF NOT EXISTS idx_admin_users_role   ON public.admin_user_model (role);
CREATE INDEX IF NOT EXISTS idx_admin_users_active ON public.admin_user_model (is_active, is_user_blocked, is_deleted);
CREATE INDEX IF NOT EXISTS idx_admin_users_dept   ON public.admin_user_model (department);

-- 3. Admin employee education details
CREATE TABLE IF NOT EXISTS public.admin_education_details (
    education_id          BIGSERIAL PRIMARY KEY,
    admin_id              BIGINT       NOT NULL REFERENCES public.admin_user_model (admin_id) ON DELETE CASCADE,
    education_type        VARCHAR(100),
    school_name           VARCHAR(255),
    scored_marks          VARCHAR(50),
    total_marks           VARCHAR(50),
    board_name            VARCHAR(255),
    location              VARCHAR(255),
    education_type_stream VARCHAR(255),
    session_start         BIGINT,
    session_end           BIGINT,
    created_at            BIGINT       NOT NULL,
    updated_at            BIGINT
);
CREATE INDEX IF NOT EXISTS idx_admin_edu_admin ON public.admin_education_details (admin_id);

-- 4. Admin employee prior professional details
CREATE TABLE IF NOT EXISTS public.admin_professional_details (
    professional_id BIGSERIAL PRIMARY KEY,
    admin_id        BIGINT       NOT NULL REFERENCES public.admin_user_model (admin_id) ON DELETE CASCADE,
    company_name    VARCHAR(255),
    designation     VARCHAR(255),
    joined_from     BIGINT,
    to_date         BIGINT,
    joining_type    VARCHAR(100),
    location        VARCHAR(255),
    description     VARCHAR(3000),
    created_at      BIGINT       NOT NULL,
    updated_at      BIGINT
);
CREATE INDEX IF NOT EXISTS idx_admin_prof_admin ON public.admin_professional_details (admin_id);

-- 5. Admin refresh tokens
CREATE TABLE IF NOT EXISTS public.admin_refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    token       VARCHAR(128) NOT NULL UNIQUE,
    admin_id    BIGINT       NOT NULL REFERENCES public.admin_user_model (admin_id) ON DELETE CASCADE,
    expiry_date TIMESTAMPTZ  NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_admin_refresh_admin ON public.admin_refresh_tokens (admin_id);

-- 6. Copy legacy ADMIN / MODERATOR rows from public.userdo if present
DO $$
DECLARE
    v_seq TEXT;
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'userdo') THEN
        v_seq := pg_get_serial_sequence('public.admin_user_model', 'admin_id');
        IF v_seq IS NOT NULL THEN
            PERFORM setval(
                v_seq,
                GREATEST(
                    COALESCE((SELECT MAX(admin_id) FROM public.admin_user_model), 1),
                    COALESCE((SELECT MAX(user_id) FROM public.userdo), 1)
                ),
                TRUE
            );
        END IF;

        WITH unique_emails AS (
            SELECT DISTINCT ON (LOWER(TRIM(u.email_address)))
                u.user_id,
                LOWER(TRIM(u.email_address)) AS email_address,
                COALESCE(NULLIF(TRIM(u.full_name), ''), TRIM(u.email_address)) AS full_name,
                NULLIF(TRIM(u.mobile_number), '') AS raw_mobile,
                COALESCE(u.password, '') AS password,
                CASE
                    WHEN UPPER(REPLACE(u.user_role, 'ROLE_', '')) = 'MODERATOR' THEN 'MODERATOR'
                    ELSE 'ADMIN'
                END AS role,
                u.job_profile_name AS designation,
                u.profile_image_url,
                COALESCE(u.is_email_verified, TRUE) AS is_active,
                COALESCE(u.is_user_blocked, FALSE) AS is_user_blocked,
                COALESCE(u.is_deleted, FALSE) AS is_deleted,
                u.deleted_at,
                u.last_login_at,
                COALESCE(u.created_at, (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT) AS created_at
            FROM public.userdo u
            WHERE UPPER(REPLACE(u.user_role, 'ROLE_', '')) IN ('ADMIN', 'MODERATOR')
              AND u.email_address IS NOT NULL
              AND TRIM(u.email_address) <> ''
            ORDER BY LOWER(TRIM(u.email_address)), u.user_id
        ),
        deduped AS (
            SELECT
                ue.*,
                CASE
                    WHEN ue.raw_mobile IS NULL THEN NULL
                    WHEN ROW_NUMBER() OVER (PARTITION BY ue.raw_mobile ORDER BY ue.user_id) > 1 THEN NULL
                    WHEN EXISTS (
                        SELECT 1 FROM public.admin_user_model existing
                        WHERE existing.mobile_number = ue.raw_mobile
                    ) THEN NULL
                    ELSE ue.raw_mobile
                END AS safe_mobile
            FROM unique_emails ue
        )
        INSERT INTO public.admin_user_model (
            admin_id, email_address, full_name, mobile_number, password, role,
            designation, profile_image_url, is_active, is_user_blocked, is_deleted,
            deleted_at, last_login_at, created_at
        )
        SELECT
            CASE
                WHEN EXISTS (SELECT 1 FROM public.admin_user_model existing WHERE existing.admin_id = d.user_id)
                     AND v_seq IS NOT NULL
                THEN nextval(v_seq)
                ELSE d.user_id
            END,
            d.email_address,
            d.full_name,
            d.safe_mobile,
            d.password,
            d.role,
            d.designation,
            d.profile_image_url,
            d.is_active,
            d.is_user_blocked,
            d.is_deleted,
            d.deleted_at,
            d.last_login_at,
            d.created_at
        FROM deduped d
        WHERE NOT EXISTS (
            SELECT 1 FROM public.admin_user_model existing
            WHERE LOWER(existing.email_address) = d.email_address
        )
        ON CONFLICT DO NOTHING;

        IF v_seq IS NOT NULL THEN
            PERFORM setval(
                v_seq,
                COALESCE((SELECT MAX(admin_id) FROM public.admin_user_model), 1),
                EXISTS (SELECT 1 FROM public.admin_user_model)
            );
        END IF;
    END IF;
END $$;
