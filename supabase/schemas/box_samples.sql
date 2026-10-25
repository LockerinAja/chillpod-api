CREATE TABLE public.box_samples
(
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    box_id         uuid        NOT NULL REFERENCES public.boxes (id) ON DELETE CASCADE,
    ts             timestamptz NOT NULL,
    temperature_c  real,
    humidity_pct   real,
    object_present boolean     NOT NULL,
    door_open      boolean     NOT NULL,
    locked         boolean     NOT NULL,
    cooler_on      boolean     NOT NULL
);

CREATE INDEX box_samples_box_ts_idx ON public.box_samples (box_id, ts);
CREATE INDEX box_samples_ts_idx ON public.box_samples (ts);
