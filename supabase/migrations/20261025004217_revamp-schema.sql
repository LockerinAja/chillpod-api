SET local check_function_bodies = off;

ALTER TABLE "public"."credentials"
  DROP CONSTRAINT "fk_credentials_package";

ALTER TABLE "public"."locker_compartments"
  DROP CONSTRAINT "fk_compartments_device";

ALTER TABLE "public"."packages"
  DROP CONSTRAINT "fk_packages_compartment";

ALTER TABLE "public"."packages"
  DROP CONSTRAINT "fk_packages_user";

DROP TABLE "public"."credentials";

DROP TABLE "public"."devices";

DROP TABLE "public"."locker_compartments";

DROP TABLE "public"."packages";

DROP TABLE "public"."users";

CREATE EXTENSION "btree_gist" SCHEMA "extensions";

CREATE TABLE "public"."bookings" (
  "id"                  uuid                     NOT NULL DEFAULT gen_random_uuid(),
  "box_id"              uuid                     NOT NULL,
  "location_id"         uuid                     NOT NULL,
  "user_id"             uuid                     NOT NULL,
  "mode"                text                     NOT NULL,
  "start_time"          timestamp with time zone NOT NULL,
  "end_time"            timestamp with time zone NOT NULL,
  "time_range"          tstzrange                GENERATED ALWAYS AS (tstzrange(start_time, end_time, '[)'::text)) STORED,
  "status"              text                     NOT NULL DEFAULT 'BOOKED'::text,
  "delivery_pin_issued" boolean                  NOT NULL DEFAULT false,
  "delivery_pin_used"   boolean                  NOT NULL DEFAULT false,
  "created_at"          timestamp with time zone NOT NULL DEFAULT now(),
  "updated_at"          timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "bookings_check" CHECK ((end_time > start_time)),
  CONSTRAINT "bookings_mode_check" CHECK ((mode = ANY (ARRAY['NORMAL'::text, 'COOLING'::text]))),
  CONSTRAINT "bookings_pkey" PRIMARY KEY (id),
  CONSTRAINT "bookings_status_check"
    CHECK ((status = ANY (ARRAY['BOOKED'::text, 'IN_USE'::text, 'DELIVERED'::text, 'PICKED_UP'::text, 'OVERDUE'::text, 'COMPLETED'::text, 'CANCELLED'::text])))
);

ALTER TABLE "public"."bookings"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."box_samples" (
  "id"             bigint                   GENERATED ALWAYS AS IDENTITY NOT NULL,
  "box_id"         uuid                     NOT NULL,
  "ts"             timestamp with time zone NOT NULL,
  "temperature_c"  real,
  "humidity_pct"   real,
  "object_present" boolean                  NOT NULL,
  "door_open"      boolean                  NOT NULL,
  "locked"         boolean                  NOT NULL,
  "cooler_on"      boolean                  NOT NULL,
  CONSTRAINT "box_samples_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."box_samples"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."boxes" (
  "id"          uuid                     NOT NULL DEFAULT gen_random_uuid(),
  "location_id" uuid                     NOT NULL,
  "label"       text                     NOT NULL,
  "has_cooler"  boolean                  NOT NULL DEFAULT true,
  "admin_state" text                     NOT NULL DEFAULT 'AVAILABLE'::text,
  "created_at"  timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "boxes_admin_state_check" CHECK ((admin_state = ANY (ARRAY['AVAILABLE'::text, 'DEACTIVATED'::text, 'MAINTENANCE'::text]))),
  CONSTRAINT "boxes_location_id_label_key" UNIQUE (location_id, label),
  CONSTRAINT "boxes_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."boxes"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."command_log" (
  "id"           uuid                     NOT NULL DEFAULT gen_random_uuid(),
  "box_id"       uuid                     NOT NULL,
  "location_id"  uuid                     NOT NULL,
  "user_id"      uuid                     NOT NULL,
  "type"         text                     NOT NULL,
  "params"       jsonb,
  "state"        text                     NOT NULL DEFAULT 'PENDING'::text,
  "error"        text,
  "created_at"   timestamp with time zone NOT NULL DEFAULT now(),
  "completed_at" timestamp with time zone,
  CONSTRAINT "command_log_pkey" PRIMARY KEY (id),
  CONSTRAINT "command_log_state_check" CHECK ((state = ANY (ARRAY['PENDING'::text, 'SUCCESS'::text, 'FAILED'::text]))),
  CONSTRAINT "command_log_type_check" CHECK ((type = ANY (ARRAY['UNLOCK'::text, 'DEACTIVATE'::text, 'ACTIVATE'::text, 'MAINTENANCE'::text, 'COOLER_OFF'::text, 'RESET'::text])))
);

ALTER TABLE "public"."command_log"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."latency_samples" (
  "id"          bigint                   GENERATED ALWAYS AS IDENTITY NOT NULL,
  "location_id" uuid                     NOT NULL,
  "ts"          timestamp with time zone NOT NULL,
  "rtt_ms"      integer                  NOT NULL,
  CONSTRAINT "latency_samples_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."latency_samples"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."locations" (
  "id"              uuid                     NOT NULL DEFAULT gen_random_uuid(),
  "partner_user_id" uuid                     NOT NULL,
  "name"            text                     NOT NULL,
  "address"         text                     NOT NULL,
  "created_at"      timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "locations_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."locations"
  ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."pins" (
  "id"          uuid                     NOT NULL DEFAULT gen_random_uuid(),
  "booking_id"  uuid                     NOT NULL,
  "box_id"      uuid                     NOT NULL,
  "location_id" uuid                     NOT NULL,
  "type"        text                     NOT NULL,
  "salt"        text                     NOT NULL,
  "hash"        text                     NOT NULL,
  "valid_from"  timestamp with time zone NOT NULL,
  "valid_to"    timestamp with time zone NOT NULL,
  "used_at"     timestamp with time zone,
  "revoked_at"  timestamp with time zone,
  "created_at"  timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "pins_check" CHECK ((valid_to > valid_from)),
  CONSTRAINT "pins_pkey" PRIMARY KEY (id),
  CONSTRAINT "pins_type_check" CHECK ((type = ANY (ARRAY['CUSTOMER'::text, 'DELIVERY'::text])))
);

ALTER TABLE "public"."pins"
  ENABLE ROW LEVEL SECURITY;

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_no_overlap" EXCLUDE USING gist (box_id WITH =, time_range WITH &&) WHERE ((status <> 'CANCELLED'::text));

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_box_id_fkey" FOREIGN KEY (box_id) REFERENCES public.boxes(id);

ALTER TABLE "public"."box_samples"
  ADD CONSTRAINT "box_samples_box_id_fkey" FOREIGN KEY (box_id) REFERENCES public.boxes(id) ON DELETE CASCADE;

ALTER TABLE "public"."command_log"
  ADD CONSTRAINT "command_log_box_id_fkey" FOREIGN KEY (box_id) REFERENCES public.boxes(id);

ALTER TABLE "public"."locations"
  ADD CONSTRAINT "locations_partner_user_id_fkey" FOREIGN KEY (partner_user_id) REFERENCES auth.users(id) ON DELETE RESTRICT;

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_location_id_fkey" FOREIGN KEY (location_id) REFERENCES public.locations(id);

ALTER TABLE "public"."boxes"
  ADD CONSTRAINT "boxes_location_id_fkey" FOREIGN KEY (location_id) REFERENCES public.locations(id) ON DELETE CASCADE;

ALTER TABLE "public"."command_log"
  ADD CONSTRAINT "command_log_location_id_fkey" FOREIGN KEY (location_id) REFERENCES public.locations(id);

ALTER TABLE "public"."latency_samples"
  ADD CONSTRAINT "latency_samples_location_id_fkey" FOREIGN KEY (location_id) REFERENCES public.locations(id) ON DELETE CASCADE;

ALTER TABLE "public"."pins"
  ADD CONSTRAINT "pins_booking_id_fkey" FOREIGN KEY (booking_id) REFERENCES public.bookings(id) ON DELETE CASCADE;

ALTER TABLE "public"."pins"
  ADD CONSTRAINT "pins_box_id_fkey" FOREIGN KEY (box_id) REFERENCES public.boxes(id);

ALTER TABLE "public"."pins"
  ADD CONSTRAINT "pins_location_id_fkey" FOREIGN KEY (location_id) REFERENCES public.locations(id);

CREATE INDEX bookings_box_id_idx ON public.bookings USING btree (box_id);

CREATE INDEX bookings_location_status_start_idx ON public.bookings USING btree (location_id, status, start_time);

CREATE INDEX bookings_user_id_idx ON public.bookings USING btree (user_id);

CREATE INDEX box_samples_box_ts_idx ON public.box_samples USING btree (box_id, ts);

CREATE INDEX box_samples_ts_idx ON public.box_samples USING btree (ts);

CREATE INDEX boxes_location_id_idx ON public.boxes USING btree (location_id);

CREATE INDEX command_log_box_created_idx ON public.command_log USING btree (box_id, created_at);

CREATE INDEX command_log_user_id_idx ON public.command_log USING btree (user_id);

CREATE INDEX latency_samples_location_ts_idx ON public.latency_samples USING btree (location_id, ts);

CREATE INDEX latency_samples_ts_idx ON public.latency_samples USING btree (ts);

CREATE INDEX locations_partner_user_id_idx ON public.locations USING btree (partner_user_id);

CREATE INDEX pins_booking_id_idx ON public.pins USING btree (booking_id);

CREATE INDEX pins_location_valid_to_idx ON public.pins USING btree (location_id, valid_to);

COMMENT ON EXTENSION "btree_gist" IS 'support for indexing common datatypes in GiST';

REVOKE ALL ON SEQUENCE "public"."box_samples_id_seq" FROM "anon";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."box_samples_id_seq" TO "anon";

REVOKE ALL ON SEQUENCE "public"."box_samples_id_seq" FROM "authenticated";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."box_samples_id_seq" TO "authenticated";

REVOKE ALL ON SEQUENCE "public"."box_samples_id_seq" FROM "postgres";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."box_samples_id_seq" TO "postgres";

REVOKE ALL ON SEQUENCE "public"."box_samples_id_seq" FROM "service_role";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."box_samples_id_seq" TO "service_role";

REVOKE ALL ON SEQUENCE "public"."latency_samples_id_seq" FROM "anon";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."latency_samples_id_seq" TO "anon";

REVOKE ALL ON SEQUENCE "public"."latency_samples_id_seq" FROM "authenticated";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."latency_samples_id_seq" TO "authenticated";

REVOKE ALL ON SEQUENCE "public"."latency_samples_id_seq" FROM "postgres";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."latency_samples_id_seq" TO "postgres";

REVOKE ALL ON SEQUENCE "public"."latency_samples_id_seq" FROM "service_role";

GRANT SELECT, UPDATE, USAGE ON SEQUENCE "public"."latency_samples_id_seq" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."bookings" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."bookings" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."bookings" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."bookings" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."box_samples" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."box_samples" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."box_samples" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."box_samples" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."boxes" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."boxes" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."boxes" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."boxes" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."command_log" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."command_log" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."command_log" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."command_log" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."latency_samples" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."latency_samples" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."latency_samples" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."latency_samples" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."locations" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."locations" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."locations" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."locations" TO "service_role";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."pins" TO "anon", "authenticated";

REVOKE ALL ON TABLE "public"."pins" FROM "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."pins" TO "postgres";

GRANT DELETE, INSERT, MAINTAIN, REFERENCES, SELECT, TRIGGER, TRUNCATE, UPDATE ON TABLE "public"."pins" TO "service_role";
