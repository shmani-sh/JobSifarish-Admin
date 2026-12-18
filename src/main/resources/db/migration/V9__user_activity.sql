-- =====================================================================================
-- JobSifarish-Admin: user activity for the user analytics reports.
--
-- The user backend (JobSifarish, Hibernate ddl-auto=update) writes both: userdo.last_active_at on signed-in
-- requests, and user_daily_activity from the website's once-a-minute signal. It may create them first. This admin
-- app validates the schema at start-up, so the column and table are created here too if they do not exist yet,
-- whichever app deploys first. Types match com.jobSifarish.user.activity.UserDailyActivityDO. Idempotent.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS public.user_daily_activity (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT    NOT NULL,
    activity_date  DATE      NOT NULL,
    active_minutes INTEGER   NOT NULL,
    first_seen_at  BIGINT,
    last_seen_at   BIGINT
);

CREATE INDEX IF NOT EXISTS idx_user_daily_activity_date ON public.user_daily_activity (activity_date);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_user_daily_activity_user_date') THEN
        ALTER TABLE public.user_daily_activity
            ADD CONSTRAINT uk_user_daily_activity_user_date UNIQUE (user_id, activity_date);
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'userdo') THEN
        ALTER TABLE public.userdo ADD COLUMN IF NOT EXISTS last_active_at BIGINT;

        -- Rows go away with their user (the user backend adds no foreign key of its own).
        IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_user_daily_activity_user') THEN
            DELETE FROM public.user_daily_activity a
             WHERE NOT EXISTS (SELECT 1 FROM public.userdo u WHERE u.user_id = a.user_id);
            ALTER TABLE public.user_daily_activity
                ADD CONSTRAINT fk_user_daily_activity_user FOREIGN KEY (user_id) REFERENCES public.userdo (user_id) ON DELETE CASCADE;
        END IF;
    END IF;
END $$;
