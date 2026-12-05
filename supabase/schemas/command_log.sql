CREATE TABLE public.command_log
(
    id           uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    box_id       uuid        NOT NULL REFERENCES public.boxes (id),
    location_id  uuid        NOT NULL REFERENCES public.locations (id),
    user_id      uuid        NOT NULL,
    type         text        NOT NULL
        CHECK (type IN
               ('unlock', 'deactivate', 'activate', 'maintenance_on', 'maintenance_off', 'cooler_off', 'cooler_on',
                'reset')),
    params       jsonb,
    state        text        NOT NULL DEFAULT 'pending'
        CHECK (state IN ('pending', 'success', 'failed')),
    error        text,
    created_at   timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz
);

CREATE INDEX command_log_box_created_idx ON public.command_log (box_id, created_at);
CREATE INDEX command_log_user_id_idx ON public.command_log (user_id);
