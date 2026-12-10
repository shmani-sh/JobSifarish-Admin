-- =====================================================================================
-- JobSifarish-Admin: portal testimonials (moderation, edit approval, sentiment)
--
-- The user backend (JobSifarish, Hibernate ddl-auto=update) owns this table and may create it first. This admin
-- app runs with ddl-auto=validate, so it would refuse to start if the table or a column were missing. This
-- migration therefore creates the table and every column if they do not exist yet, whichever app deploys first.
-- Column names and types match com.jobSifarish.review.entity.PortalReviewDO in the user backend; keep in step.
-- Idempotent: safe to run on a database where the user backend already created everything.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS public.portal_review (
    review_id   BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    rating      INTEGER       NOT NULL,
    title       VARCHAR(100),
    comment     VARCHAR(1000) NOT NULL,
    visible     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  BIGINT        NOT NULL,
    CONSTRAINT uk_portal_review_user UNIQUE (user_id)
);

ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS updated_at          BIGINT;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_status         VARCHAR(20);
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_request_reason VARCHAR(300);
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_requested_at   BIGINT;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_reviewed_at    BIGINT;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_admin_remarks  VARCHAR(300);
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS edit_count          INTEGER;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS hidden_reason       VARCHAR(300);
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS hidden_at           BIGINT;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS sentiment_score     DOUBLE PRECISION;
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS sentiment_label     VARCHAR(20);
ALTER TABLE public.portal_review ADD COLUMN IF NOT EXISTS sentiment_mismatch  BOOLEAN;

-- Link to the author, only if the users table exists and no foreign key on user_id is there yet
-- (the user backend adds its own when it creates the table).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'userdo')
       AND NOT EXISTS (
           SELECT 1
           FROM information_schema.table_constraints tc
           JOIN information_schema.key_column_usage kcu
             ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
           WHERE tc.table_schema = 'public' AND tc.table_name = 'portal_review'
             AND tc.constraint_type = 'FOREIGN KEY' AND kcu.column_name = 'user_id') THEN
        ALTER TABLE public.portal_review
            ADD CONSTRAINT fk_portal_review_user FOREIGN KEY (user_id) REFERENCES public.userdo (user_id);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_portal_review_public_order ON public.portal_review (visible, rating, created_at);
CREATE INDEX IF NOT EXISTS idx_portal_review_edit_status  ON public.portal_review (edit_status, edit_requested_at);
