CREATE TABLE public.bookings
(
    id                  uuid PRIMARY KEY     DEFAULT gen_random_uuid(),
    box_id              uuid        NOT NULL REFERENCES public.boxes (id),
    location_id         uuid        NOT NULL REFERENCES public.locations (id),
    user_id             uuid        NOT NULL,
    mode                text        NOT NULL CHECK (mode IN ('normal', 'cooling')),
    start_time          timestamptz NOT NULL,
    end_time            timestamptz NOT NULL,
    time_range          tstzrange GENERATED ALWAYS AS (tstzrange(start_time, end_time, '[)')) stored,
    status              text        NOT NULL DEFAULT 'booked'
        CHECK (status IN ('booked', 'in_use', 'delivered', 'picked_up', 'overdue', 'completed', 'cancelled')),
    delivery_pin_issued boolean     NOT NULL DEFAULT FALSE,
    delivery_pin_used   boolean     NOT NULL DEFAULT FALSE,
    cooler_suppressed   boolean     NOT NULL DEFAULT FALSE,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CHECK (end_time >= start_time),
    constraint          bookings_no_overlap EXCLUDE USING gist (box_id WITH =, time_range WITH &&)
        WHERE (status <> 'cancelled')
);

CREATE INDEX bookings_location_status_start_idx ON public.bookings (location_id, status, start_time);
CREATE INDEX bookings_user_id_idx ON public.bookings (user_id);
CREATE INDEX bookings_box_id_idx ON public.bookings (box_id);

ALTER TABLE public.bookings enable ROW LEVEL SECURITY;
