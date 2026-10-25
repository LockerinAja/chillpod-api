CREATE TABLE public.boxes
(
    id          uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    location_id uuid        NOT NULL REFERENCES public.locations (id) ON DELETE CASCADE,
    label       text        NOT NULL,
    has_cooler  boolean     NOT NULL DEFAULT TRUE,
    admin_state text        NOT NULL DEFAULT 'available'
        CHECK (admin_state IN ('available', 'deactivated', 'maintenance')),
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (location_id, label)
);

CREATE INDEX boxes_location_id_idx ON public.boxes (location_id);

ALTER TABLE public.boxes enable ROW LEVEL SECURITY;
