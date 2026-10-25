CREATE TABLE public.command_log
(
    id           uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    box_id       uuid        NOT NULL REFERENCES public.boxes (id),
    location_id  uuid        NOT NULL REFERENCES public.locations (id),
    user_id      uuid        NOT NULL,
    type         text        NOT NULL
        CHECK (type IN ('UNLOCK', 'DEACTIVATE', 'ACTIVATE', 'MAINTENANCE', 'COOLER_OFF', 'RESET')),
    params       jsonb,
    state        text        NOT NULL DEFAULT 'PENDING'
        CHECK (state IN ('PENDING', 'SUCCESS', 'FAILED')),
    error        text,
    created_at   timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz
);

CREATE INDEX command_log_box_created_idx ON public.command_log (box_id, created_at);
CREATE INDEX command_log_user_id_idx ON public.command_log (user_id);
