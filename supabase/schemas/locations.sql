CREATE TABLE public.locations
(
    id              uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    partner_user_id uuid        NOT NULL REFERENCES auth.users (id) ON DELETE RESTRICT,
    name            text        NOT NULL,
    address         text        NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX locations_partner_user_id_idx ON public.locations (partner_user_id);

ALTER TABLE public.locations enable ROW LEVEL SECURITY;
