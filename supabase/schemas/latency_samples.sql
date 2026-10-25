CREATE TABLE public.latency_samples
(
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    location_id uuid        NOT NULL REFERENCES public.locations (id) ON DELETE CASCADE,
    ts          timestamptz NOT NULL,
    rtt_ms      integer     NOT NULL
);

CREATE INDEX latency_samples_location_ts_idx ON public.latency_samples (location_id, ts);
CREATE INDEX latency_samples_ts_idx ON public.latency_samples (ts);

ALTER TABLE public.box_samples enable ROW LEVEL SECURITY;
ALTER TABLE public.command_log enable ROW LEVEL SECURITY;
ALTER TABLE public.latency_samples enable ROW LEVEL SECURITY;
