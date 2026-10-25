CREATE TABLE public.pins
(
    id          uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    booking_id  uuid        NOT NULL REFERENCES public.bookings (id) ON DELETE CASCADE,
    box_id      uuid        NOT NULL REFERENCES public.boxes (id),
    location_id uuid        NOT NULL REFERENCES public.locations (id),
    type        text        NOT NULL CHECK (type IN ('customer', 'delivery')),
    salt        text        NOT NULL,
    hash        text        NOT NULL,
    valid_from  timestamptz NOT NULL,
    valid_to    timestamptz NOT NULL,
    used_at     timestamptz,
    revoked_at  timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now(),
    CHECK (valid_to > valid_from)
);

CREATE INDEX pins_booking_id_idx ON public.pins (booking_id);
CREATE INDEX pins_location_valid_to_idx ON public.pins (location_id, valid_to);

ALTER TABLE public.pins enable ROW LEVEL SECURITY;
